package com.example.history

import android.content.Context
import com.example.data.AppDatabase
import com.example.data.ProjectCheckpointDao
import com.example.data.ProjectCheckpointEntity
import com.example.data.ProjectHistoryDao
import com.example.data.ProjectHistoryEntity
import com.example.model.AspectRatio
import com.example.model.TimelineDocument
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@JsonClass(generateAdapter = true)
data class PersistedDocumentPayload(
    val projectTitle: String = "Untitled Edit",
    val aspectRatioName: String = AspectRatio.PORTRAIT_9_16.name,
    val timeline: TimelineDocument = TimelineDocument()
)

data class StoredCheckpoint(
    val id: String,
    val projectId: String,
    val name: String,
    val note: String,
    val clipCount: Int,
    val durationMs: Long,
    val document: EditorDocumentState,
    val createdAtMs: Long
) {
    fun toUi(): CheckpointUi = CheckpointUi(
        id = id,
        name = name,
        note = note,
        clipCount = clipCount,
        durationMs = durationMs,
        createdAtMs = createdAtMs
    )
}

/**
 * App-wide Global Command Manager governing Undo/Redo, grouped multi-step transactions,
 * time-windowed slider coalescing, named project Checkpoints, and Room-backed cross-session
 * persistence for all timeline editing actions.
 */
class GlobalCommandManager(
    private val historyDao: ProjectHistoryDao? = null,
    private val checkpointDao: ProjectCheckpointDao? = null,
    private val maxCapacity: Int = 80,
    private val coalesceWindowMs: Long = 900L
) {
    private data class ManagedStep(
        val id: String = UUID.randomUUID().toString(),
        val command: EditCommand,
        val beforeState: EditorDocumentState,
        val afterState: EditorDocumentState
    )

    private data class ActiveTransaction(
        val label: String,
        val category: CommandCategory,
        val startState: EditorDocumentState,
        val subCommands: MutableList<EditCommand> = mutableListOf(),
        var latestState: EditorDocumentState = startState
    )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val persistDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val ioScope = CoroutineScope(SupervisorJob() + persistDispatcher)
    private val undoStack = ArrayDeque<ManagedStep>()
    private val redoStack = ArrayDeque<ManagedStep>()
    private val checkpoints = mutableListOf<StoredCheckpoint>()

    private var activeProjectId: String? = null
    private var coalescingBroken: Boolean = false
    private var activeTransaction: ActiveTransaction? = null

    private val _globalHistoryState = MutableStateFlow(HistorySnapshotUi(isPersistedCrossSession = historyDao != null))
    val globalHistoryState: StateFlow<HistorySnapshotUi> = _globalHistoryState.asStateFlow()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val isInTransaction: Boolean get() = activeTransaction != null

    /**
     * Attaches the global manager to [projectId], hydrating any persisted Undo/Redo steps
     * and named Checkpoints from local Room storage so history survives across app sessions.
     */
    suspend fun attachProject(projectId: String): HistorySnapshotUi {
        activeProjectId = projectId
        activeTransaction = null
        coalescingBroken = true
        undoStack.clear()
        redoStack.clear()
        checkpoints.clear()

        if (historyDao != null && checkpointDao != null) {
            val (storedHistory, storedCheckpoints) = withContext(persistDispatcher) {
                val h = runCatching { historyDao.getHistoryForProject(projectId) }.getOrDefault(emptyList())
                val c = runCatching { checkpointDao.getCheckpointsForProject(projectId) }.getOrDefault(emptyList())
                h to c
            }

            val appliedEntries = storedHistory.filter { it.isApplied }.sortedBy { it.stepOrder }
            val redoEntries = storedHistory.filter { !it.isApplied }.sortedBy { it.stepOrder }

            appliedEntries.forEach { entity ->
                val beforeDoc = deserializeDocument(entity.beforeDocumentJson)
                val afterDoc = deserializeDocument(entity.afterDocumentJson)
                if (beforeDoc != null && afterDoc != null) {
                    val cat = CommandCategory.entries.firstOrNull { it.name == entity.categoryName } ?: CommandCategory.CUT
                    val cmd = TimelineSnapshotCommand(
                        beforeDocument = beforeDoc,
                        afterDocument = afterDoc,
                        label = entity.label,
                        category = cat,
                        groupedCount = entity.groupedCount.coerceAtLeast(1),
                        timestampMs = entity.timestampMs
                    )
                    undoStack.addLast(ManagedStep(entity.id, cmd, beforeDoc, afterDoc))
                }
            }

            // Redo stack is LIFO (last item is next to redo), whereas stored order is chronological future
            redoEntries.asReversed().forEach { entity ->
                val beforeDoc = deserializeDocument(entity.beforeDocumentJson)
                val afterDoc = deserializeDocument(entity.afterDocumentJson)
                if (beforeDoc != null && afterDoc != null) {
                    val cat = CommandCategory.entries.firstOrNull { it.name == entity.categoryName } ?: CommandCategory.CUT
                    val cmd = TimelineSnapshotCommand(
                        beforeDocument = beforeDoc,
                        afterDocument = afterDoc,
                        label = entity.label,
                        category = cat,
                        groupedCount = entity.groupedCount.coerceAtLeast(1),
                        timestampMs = entity.timestampMs
                    )
                    redoStack.addLast(ManagedStep(entity.id, cmd, beforeDoc, afterDoc))
                }
            }

            storedCheckpoints.forEach { cp ->
                val doc = deserializeDocument(cp.documentJson)
                if (doc != null) {
                    checkpoints.add(
                        StoredCheckpoint(
                            id = cp.id,
                            projectId = cp.projectId,
                            name = cp.name,
                            note = cp.note,
                            clipCount = cp.clipCount,
                            durationMs = cp.durationMs,
                            document = doc,
                            createdAtMs = cp.createdAtMs
                        )
                    )
                }
            }
        }

        return publishSnapshot()
    }

    /**
     * Executes a single [EditCommand] through the global command bus.
     * If a grouped transaction is currently open, the command is accumulated inside the
     * transaction and applied immediately without pushing a separate undo step until commit.
     */
    fun execute(
        command: EditCommand,
        currentState: EditorDocumentState
    ): HistoryStepResult? {
        val nextState = command.execute(currentState)
        if (nextState == currentState) return null

        val tx = activeTransaction
        if (tx != null) {
            tx.subCommands.add(command)
            tx.latestState = nextState
            return HistoryStepResult(
                newState = nextState,
                commandLabel = command.label,
                summary = publishSnapshot()
            )
        }

        val topStep = undoStack.lastOrNull()
        val canMerge = !coalescingBroken &&
            topStep != null &&
            command.mergeKey != null &&
            topStep.command.mergeKey == command.mergeKey &&
            (command.timestampMs - topStep.command.timestampMs) in 0L..coalesceWindowMs

        val mergedCmd = if (canMerge) topStep?.command?.mergeWith(command) else null
        if (mergedCmd != null && topStep != null) {
            undoStack.removeLast()
            undoStack.addLast(
                topStep.copy(
                    command = mergedCmd,
                    afterState = nextState
                )
            )
        } else {
            undoStack.addLast(
                ManagedStep(
                    command = command,
                    beforeState = currentState,
                    afterState = nextState
                )
            )
            while (undoStack.size > maxCapacity) {
                undoStack.removeFirst()
            }
        }

        coalescingBroken = false
        redoStack.clear()
        persistHistoryAsync()

        val summary = publishSnapshot()
        return HistoryStepResult(
            newState = nextState,
            commandLabel = (mergedCmd ?: command).label,
            summary = summary
        )
    }

    /**
     * Records an already-applied interactive gesture (such as live overlay dragging)
     * with its exact [beforeState] and [afterState] for cross-session persistence.
     */
    fun recordExecuted(
        command: EditCommand,
        beforeState: EditorDocumentState,
        afterState: EditorDocumentState
    ): HistorySnapshotUi {
        if (beforeState == afterState) return publishSnapshot()
        undoStack.addLast(
            ManagedStep(
                command = command,
                beforeState = beforeState,
                afterState = afterState
            )
        )
        while (undoStack.size > maxCapacity) {
            undoStack.removeFirst()
        }
        coalescingBroken = true
        redoStack.clear()
        persistHistoryAsync()
        return publishSnapshot()
    }

    /**
     * Begins an atomic multi-command transaction. Subsequent [execute] calls group
     * together until [commitTransaction] is called.
     */
    fun beginTransaction(
        label: String,
        category: CommandCategory = CommandCategory.CUT,
        startState: EditorDocumentState
    ) {
        if (activeTransaction != null) return
        activeTransaction = ActiveTransaction(
            label = label,
            category = category,
            startState = startState
        )
        publishSnapshot()
    }

    /**
     * Commits the open transaction into a single grouped [CompositeEditCommand] history entry.
     */
    fun commitTransaction(): HistoryStepResult? {
        val tx = activeTransaction ?: return null
        activeTransaction = null
        if (tx.subCommands.isEmpty() || tx.latestState == tx.startState) {
            publishSnapshot()
            return null
        }
        val composite = CompositeEditCommand(
            commands = tx.subCommands.toList(),
            label = tx.label,
            category = tx.category
        )
        undoStack.addLast(
            ManagedStep(
                command = composite,
                beforeState = tx.startState,
                afterState = tx.latestState
            )
        )
        while (undoStack.size > maxCapacity) {
            undoStack.removeFirst()
        }
        coalescingBroken = true
        redoStack.clear()
        persistHistoryAsync()
        val summary = publishSnapshot()
        return HistoryStepResult(
            newState = tx.latestState,
            commandLabel = composite.label,
            summary = summary
        )
    }

    /**
     * Convenience helper that executes a list of [commands] as one atomic grouped Undo/Redo step.
     */
    fun executeGroupedTransaction(
        label: String,
        category: CommandCategory,
        commands: List<EditCommand>,
        currentState: EditorDocumentState
    ): HistoryStepResult? {
        if (commands.isEmpty()) return null
        if (commands.size == 1) {
            return execute(commands.first(), currentState)
        }
        val composite = CompositeEditCommand(
            commands = commands,
            label = label,
            category = category
        )
        return execute(composite, currentState)
    }

    fun undo(currentState: EditorDocumentState): HistoryStepResult? {
        val step = undoStack.removeLastOrNull() ?: return null
        val restored = step.command.undo(currentState)
        redoStack.addLast(step)
        coalescingBroken = true
        persistHistoryAsync()
        return HistoryStepResult(
            newState = restored,
            commandLabel = step.command.label,
            summary = publishSnapshot()
        )
    }

    fun redo(currentState: EditorDocumentState): HistoryStepResult? {
        val step = redoStack.removeLastOrNull() ?: return null
        val reapplied = step.command.execute(currentState)
        undoStack.addLast(step)
        coalescingBroken = true
        persistHistoryAsync()
        return HistoryStepResult(
            newState = reapplied,
            commandLabel = step.command.label,
            summary = publishSnapshot()
        )
    }

    fun jumpTo(
        targetAppliedCount: Int,
        currentState: EditorDocumentState
    ): HistoryStepResult? {
        val total = undoStack.size + redoStack.size
        val clamped = targetAppliedCount.coerceIn(0, total)
        if (clamped == undoStack.size) return null

        var state = currentState
        var lastLabel = "Session Start"

        while (undoStack.size > clamped) {
            val step = undoStack.removeLast()
            state = step.command.undo(state)
            redoStack.addLast(step)
            lastLabel = step.command.label
        }
        while (undoStack.size < clamped) {
            val step = redoStack.removeLast()
            state = step.command.execute(state)
            undoStack.addLast(step)
            lastLabel = step.command.label
        }

        coalescingBroken = true
        persistHistoryAsync()
        return HistoryStepResult(
            newState = state,
            commandLabel = if (clamped == 0) "Session Start" else lastLabel,
            summary = publishSnapshot()
        )
    }

    fun breakCoalescing() {
        coalescingBroken = true
    }

    /**
     * Clears the rolling Undo/Redo action history for the active project while keeping
     * user-saved named Checkpoints safe.
     */
    fun clearHistory(): HistorySnapshotUi {
        undoStack.clear()
        redoStack.clear()
        activeTransaction = null
        coalescingBroken = false
        val pid = activeProjectId
        if (historyDao != null && pid != null) {
            ioScope.launch {
                runCatching { historyDao.clearProjectHistory(pid) }
            }
        }
        return publishSnapshot()
    }

    /**
     * Saves an immutable named Checkpoint of [currentState] that survives restarts and
     * is never evicted by the rolling undo history limit.
     */
    fun saveCheckpoint(
        name: String,
        note: String = "",
        currentState: EditorDocumentState
    ): Pair<CheckpointUi, HistorySnapshotUi> {
        val pid = activeProjectId ?: "default_project"
        val cleanName = name.trim().ifBlank { "Checkpoint #${checkpoints.size + 1}" }
        val now = System.currentTimeMillis()
        val record = StoredCheckpoint(
            id = UUID.randomUUID().toString(),
            projectId = pid,
            name = cleanName,
            note = note.trim(),
            clipCount = currentState.timeline.mainClips.size,
            durationMs = currentState.timeline.totalDurationMs,
            document = currentState,
            createdAtMs = now
        )
        checkpoints.add(0, record)

        if (checkpointDao != null) {
            val json = serializeDocument(currentState)
            ioScope.launch {
                runCatching {
                    checkpointDao.upsertCheckpoint(
                        ProjectCheckpointEntity(
                            id = record.id,
                            projectId = pid,
                            name = record.name,
                            note = record.note,
                            clipCount = record.clipCount,
                            durationMs = record.durationMs,
                            documentJson = json,
                            createdAtMs = record.createdAtMs
                        )
                    )
                }
            }
        }

        val summary = publishSnapshot()
        return record.toUi() to summary
    }

    /**
     * Restores a saved Checkpoint as a reversible [TimelineSnapshotCommand] so the user can
     * even Undo a checkpoint restore in one tap.
     */
    fun restoreCheckpoint(
        checkpointId: String,
        currentState: EditorDocumentState
    ): HistoryStepResult? {
        val cp = checkpoints.firstOrNull { it.id == checkpointId } ?: return null
        val restoreCmd = TimelineSnapshotCommand(
            beforeDocument = currentState,
            afterDocument = cp.document,
            label = "Restore: ${cp.name}",
            category = CommandCategory.CANVAS
        )
        coalescingBroken = true
        return execute(restoreCmd, currentState)
    }

    fun deleteCheckpoint(checkpointId: String): HistorySnapshotUi {
        checkpoints.removeAll { it.id == checkpointId }
        if (checkpointDao != null) {
            ioScope.launch {
                runCatching { checkpointDao.deleteCheckpointById(checkpointId) }
            }
        }
        return publishSnapshot()
    }

    /**
     * Suspends until all queued asynchronous history and checkpoint writes have completed in order.
     */
    suspend fun flushPendingPersistence() {
        withContext(persistDispatcher) { Unit }
    }

    fun snapshotUi(): HistorySnapshotUi {
        val applied = undoStack.toList()
        val future = redoStack.toList().reversed()
        val allEntries = buildList {
            applied.forEachIndexed { idx, step ->
                add(
                    HistoryEntryUi(
                        index = idx + 1,
                        label = step.command.label,
                        category = step.command.category,
                        isApplied = true,
                        isCurrent = idx == applied.lastIndex,
                        groupedCount = step.command.groupedCount,
                        timestampMs = step.command.timestampMs
                    )
                )
            }
            future.forEachIndexed { idx, step ->
                add(
                    HistoryEntryUi(
                        index = applied.size + idx + 1,
                        label = step.command.label,
                        category = step.command.category,
                        isApplied = false,
                        isCurrent = false,
                        groupedCount = step.command.groupedCount,
                        timestampMs = step.command.timestampMs
                    )
                )
            }
        }
        return HistorySnapshotUi(
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            undoLabel = undoStack.lastOrNull()?.command?.label,
            redoLabel = redoStack.lastOrNull()?.command?.label,
            appliedCount = applied.size,
            totalCount = allEntries.size,
            entries = allEntries,
            checkpoints = checkpoints.map { it.toUi() },
            isPersistedCrossSession = historyDao != null,
            activeTransactionLabel = activeTransaction?.label
        )
    }

    private fun publishSnapshot(): HistorySnapshotUi {
        val snap = snapshotUi()
        _globalHistoryState.value = snap
        return snap
    }

    private fun persistHistoryAsync() {
        val dao = historyDao ?: return
        val pid = activeProjectId ?: return
        val appliedSnapshot = undoStack.toList()
        val redoSnapshot = redoStack.toList().reversed()
        ioScope.launch {
            runCatching {
                val entities = buildList {
                    appliedSnapshot.forEachIndexed { idx, step ->
                        add(
                            ProjectHistoryEntity(
                                id = step.id,
                                projectId = pid,
                                stepOrder = idx,
                                isApplied = true,
                                label = step.command.label,
                                categoryName = step.command.category.name,
                                groupedCount = step.command.groupedCount,
                                beforeDocumentJson = serializeDocument(step.beforeState),
                                afterDocumentJson = serializeDocument(step.afterState),
                                timestampMs = step.command.timestampMs
                            )
                        )
                    }
                    redoSnapshot.forEachIndexed { idx, step ->
                        add(
                            ProjectHistoryEntity(
                                id = step.id,
                                projectId = pid,
                                stepOrder = appliedSnapshot.size + idx,
                                isApplied = false,
                                label = step.command.label,
                                categoryName = step.command.category.name,
                                groupedCount = step.command.groupedCount,
                                beforeDocumentJson = serializeDocument(step.beforeState),
                                afterDocumentJson = serializeDocument(step.afterState),
                                timestampMs = step.command.timestampMs
                            )
                        )
                    }
                }
                dao.clearProjectHistory(pid)
                if (entities.isNotEmpty()) {
                    dao.insertAll(entities)
                }
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: GlobalCommandManager? = null

        private val moshi: Moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        private val payloadAdapter = moshi.adapter(PersistedDocumentPayload::class.java)

        fun getInstance(context: Context): GlobalCommandManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val db = AppDatabase.getInstance(context.applicationContext)
                    GlobalCommandManager(
                        historyDao = db.projectHistoryDao(),
                        checkpointDao = db.projectCheckpointDao()
                    ).also { INSTANCE = it }
                }
            }
        }

        fun serializeDocument(state: EditorDocumentState): String =
            payloadAdapter.toJson(
                PersistedDocumentPayload(
                    projectTitle = state.projectTitle,
                    aspectRatioName = state.aspectRatio.name,
                    timeline = state.timeline
                )
            )

        fun deserializeDocument(json: String): EditorDocumentState? =
            runCatching {
                payloadAdapter.fromJson(json)?.let { payload ->
                    EditorDocumentState(
                        projectTitle = payload.projectTitle,
                        aspectRatio = AspectRatio.fromNameOrDefault(payload.aspectRatioName),
                        timeline = payload.timeline
                    )
                }
            }.getOrNull()
    }
}
