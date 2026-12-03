package com.example

import com.example.data.ProjectCheckpointDao
import com.example.data.ProjectCheckpointEntity
import com.example.data.ProjectHistoryDao
import com.example.data.ProjectHistoryEntity
import com.example.history.AddAudioClipCommand
import com.example.history.AddMainClipsCommand
import com.example.history.AddOverlayCommand
import com.example.history.AudioSettingsCommand
import com.example.history.CommandCategory
import com.example.history.DuplicateMainClipCommand
import com.example.history.EditorDocumentState
import com.example.history.GlobalCommandManager
import com.example.history.ProjectTitleCommand
import com.example.history.ReplaceMainClipsCommand
import com.example.history.ToggleMuteAllVideosCommand
import com.example.model.AspectRatio
import com.example.model.AudioClip
import com.example.model.AudioSettings
import com.example.model.MainClip
import com.example.model.MainMediaType
import com.example.model.OverlayLayer
import com.example.model.OverlayType
import com.example.model.TimelineDocument
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalCommandAndMuteTest {

    private class FakeHistoryDao : ProjectHistoryDao {
        private val rows = mutableListOf<ProjectHistoryEntity>()
        override suspend fun getHistoryForProject(projectId: String): List<ProjectHistoryEntity> =
            synchronized(rows) { rows.filter { it.projectId == projectId }.sortedBy { it.stepOrder } }

        override suspend fun insertAll(entries: List<ProjectHistoryEntity>) {
            synchronized(rows) {
                entries.forEach { entry ->
                    rows.removeAll { it.id == entry.id }
                    rows.add(entry)
                }
            }
        }

        override suspend fun clearProjectHistory(projectId: String) {
            synchronized(rows) { rows.removeAll { it.projectId == projectId } }
        }
    }

    private class FakeCheckpointDao : ProjectCheckpointDao {
        private val rows = mutableListOf<ProjectCheckpointEntity>()
        override suspend fun getCheckpointsForProject(projectId: String): List<ProjectCheckpointEntity> =
            synchronized(rows) { rows.filter { it.projectId == projectId }.sortedByDescending { it.createdAtMs } }

        override suspend fun getCheckpointById(id: String): ProjectCheckpointEntity? =
            synchronized(rows) { rows.firstOrNull { it.id == id } }

        override suspend fun upsertCheckpoint(checkpoint: ProjectCheckpointEntity) {
            synchronized(rows) {
                rows.removeAll { it.id == checkpoint.id }
                rows.add(checkpoint)
            }
        }

        override suspend fun deleteCheckpointById(id: String) {
            synchronized(rows) { rows.removeAll { it.id == id } }
        }

        override suspend fun deleteAllForProject(projectId: String) {
            synchronized(rows) { rows.removeAll { it.projectId == projectId } }
        }
    }

    private fun sampleVideoClip(id: String, name: String, muted: Boolean = false): MainClip = MainClip(
        id = id,
        uri = "file:///tmp/$id.mp4",
        displayName = name,
        mediaType = MainMediaType.VIDEO,
        sourceDurationMs = 5_000L,
        trimStartMs = 0L,
        trimEndMs = 5_000L,
        audio = AudioSettings(isMuted = muted, volume = 1f)
    )

    private fun sampleAudioTrack(id: String, name: String, muted: Boolean = false): AudioClip = AudioClip(
        id = id,
        uri = "file:///tmp/$id.m4a",
        displayName = name,
        sourceDurationMs = 10_000L,
        trimStartMs = 0L,
        trimEndMs = 10_000L,
        startTimeMs = 0L,
        audio = AudioSettings(isMuted = muted, volume = 0.85f)
    )

    private fun sampleVideoOverlay(id: String, muted: Boolean = false): OverlayLayer = OverlayLayer(
        id = id,
        type = OverlayType.VIDEO,
        zIndex = 1,
        startTimeMs = 0L,
        durationMs = 4_000L,
        videoUri = "file:///tmp/$id.mp4",
        displayName = "Overlay $id",
        isVideoMuted = muted
    )

    @Test
    fun toggleMuteAllVideos_mutesOnlyVideos_preservesAudioTracks_andRestoresPriorStates() {
        val manager = GlobalCommandManager()
        val initialDoc = EditorDocumentState(
            projectTitle = "Music Video Cut",
            aspectRatio = AspectRatio.PORTRAIT_9_16,
            timeline = TimelineDocument(
                mainClips = listOf(
                    sampleVideoClip("v1", "Clip A", muted = false),
                    sampleVideoClip("v2", "Clip B", muted = true),
                    MainClip(
                        id = "img1",
                        uri = "file:///tmp/photo.jpg",
                        displayName = "Still Photo",
                        mediaType = MainMediaType.IMAGE,
                        sourceDurationMs = 4_000L,
                        trimStartMs = 0L,
                        trimEndMs = 4_000L
                    )
                ),
                overlays = listOf(
                    sampleVideoOverlay("ov1", muted = false)
                ),
                audioClips = listOf(
                    sampleAudioTrack("bgm1", "Background Music", muted = false),
                    sampleAudioTrack("vo1", "Narration Voiceover", muted = false)
                )
            )
        )

        // 1. Toggle ON: Mute all imported videos
        val muteOn = manager.execute(ToggleMuteAllVideosCommand.from(initialDoc.timeline, targetMuted = true), initialDoc)
        assertNotNull(muteOn)
        val mutedTimeline = muteOn!!.newState.timeline
        assertTrue(mutedTimeline.muteAllImportedVideos)
        assertTrue(mutedTimeline.mainClips.first { it.id == "v1" }.audio.isMuted)
        assertTrue(mutedTimeline.mainClips.first { it.id == "v2" }.audio.isMuted)
        assertTrue(mutedTimeline.overlays.first { it.id == "ov1" }.isVideoMuted)
        // Dedicated music & voiceover audio tracks MUST remain unmuted
        assertFalse(mutedTimeline.audioClips.first { it.id == "bgm1" }.audio.isMuted)
        assertFalse(mutedTimeline.audioClips.first { it.id == "vo1" }.audio.isMuted)

        // 2. Toggle OFF: Restores exact mixed prior mute states (v1 unmuted, v2 stays muted, ov1 unmuted)
        val muteOff = manager.execute(ToggleMuteAllVideosCommand.from(muteOn.newState.timeline, targetMuted = false), muteOn.newState)
        assertNotNull(muteOff)
        val restoredTimeline = muteOff!!.newState.timeline
        assertFalse(restoredTimeline.muteAllImportedVideos)
        assertFalse(restoredTimeline.mainClips.first { it.id == "v1" }.audio.isMuted)
        assertTrue(restoredTimeline.mainClips.first { it.id == "v2" }.audio.isMuted)
        assertFalse(restoredTimeline.overlays.first { it.id == "ov1" }.isVideoMuted)
        assertFalse(restoredTimeline.audioClips.first { it.id == "bgm1" }.audio.isMuted)

        // 3. Undo toggle OFF -> back to all videos muted
        val undoneOff = manager.undo(muteOff.newState)
        assertNotNull(undoneOff)
        assertTrue(undoneOff!!.newState.timeline.muteAllImportedVideos)
        assertTrue(undoneOff.newState.timeline.mainClips.first { it.id == "v1" }.audio.isMuted)

        // 4. Undo toggle ON -> back to original mixed state
        val undoneOn = manager.undo(undoneOff.newState)
        assertNotNull(undoneOn)
        assertFalse(undoneOn!!.newState.timeline.muteAllImportedVideos)
        assertFalse(undoneOn.newState.timeline.mainClips.first { it.id == "v1" }.audio.isMuted)
        assertTrue(undoneOn.newState.timeline.mainClips.first { it.id == "v2" }.audio.isMuted)
    }

    @Test
    fun groupedTransaction_executesAndUndoesAtomicallyInOneStep() {
        val manager = GlobalCommandManager()
        val start = EditorDocumentState(
            projectTitle = "Starter",
            aspectRatio = AspectRatio.LANDSCAPE_16_9,
            timeline = TimelineDocument()
        )

        val clip = sampleVideoClip("v_group", "Intro Shot")
        val bgm = sampleAudioTrack("a_group", "Theme Song")
        val overlay = sampleVideoOverlay("ov_group", muted = true)

        val grouped = manager.executeGroupedTransaction(
            label = "Import Scene Bundle",
            category = CommandCategory.MEDIA,
            commands = listOf(
                AddMainClipsCommand(listOf(clip), "Add Clip"),
                AddAudioClipCommand(bgm, "Add Music"),
                AddOverlayCommand(overlay, "Add Video Overlay")
            ),
            currentState = start
        )
        assertNotNull(grouped)
        assertEquals(1, grouped!!.summary.appliedCount)
        assertEquals(3, grouped.summary.entries.first().groupedCount)
        assertEquals(1, grouped.newState.timeline.mainClips.size)
        assertEquals(1, grouped.newState.timeline.audioClips.size)
        assertEquals(1, grouped.newState.timeline.overlays.size)

        // Single undo reverts all 3 sub-commands together
        val undone = manager.undo(grouped.newState)
        assertNotNull(undone)
        assertEquals(0, undone!!.newState.timeline.mainClips.size)
        assertEquals(0, undone.newState.timeline.audioClips.size)
        assertEquals(0, undone.newState.timeline.overlays.size)
        assertTrue(undone.summary.canRedo)

        // Single redo re-applies all 3 sub-commands together
        val redone = manager.redo(undone.newState)
        assertNotNull(redone)
        assertEquals(1, redone!!.newState.timeline.mainClips.size)
        assertEquals(1, redone.newState.timeline.audioClips.size)
        assertEquals(1, redone.newState.timeline.overlays.size)
    }

    @Test
    fun crossSessionPersistence_andCheckpoints_surviveProjectReload() = runBlocking {
        val historyDao = FakeHistoryDao()
        val checkpointDao = FakeCheckpointDao()
        val projectId = "proj_cinema_1"

        val session1 = GlobalCommandManager(historyDao = historyDao, checkpointDao = checkpointDao)
        session1.attachProject(projectId)

        var doc = EditorDocumentState(
            projectTitle = "Draft 1",
            aspectRatio = AspectRatio.PORTRAIT_9_16,
            timeline = TimelineDocument()
        )

        val step1 = session1.execute(AddMainClipsCommand(listOf(sampleVideoClip("c1", "Clip 1")), "Add Clip 1"), doc)!!
        doc = step1.newState
        val (cp, afterCpSummary) = session1.saveCheckpoint("Rough Cut", "Before mute", doc)
        assertEquals(1, afterCpSummary.checkpoints.size)

        val step2 = session1.execute(ToggleMuteAllVideosCommand.from(doc.timeline, targetMuted = true), doc)!!
        doc = step2.newState
        val step3 = session1.execute(ProjectTitleCommand("Draft 1", "Final Reel"), doc)!!
        doc = step3.newState

        // Undo step 3 so we have 2 applied steps and 1 redo step persisted
        val afterUndo = session1.undo(doc)!!
        doc = afterUndo.newState

        // Flush all ordered Room DAO persistence writes deterministically
        session1.flushPendingPersistence()

        // Simulate app restart with a brand new GlobalCommandManager instance
        val session2 = GlobalCommandManager(historyDao = historyDao, checkpointDao = checkpointDao)
        val rehydrated = session2.attachProject(projectId)

        assertTrue(rehydrated.isPersistedCrossSession)
        assertEquals(2, rehydrated.appliedCount)
        assertEquals(3, rehydrated.totalCount)
        assertTrue(rehydrated.canUndo)
        assertTrue(rehydrated.canRedo)
        assertEquals("Mute All Videos", rehydrated.undoLabel)
        assertEquals("Rename Project", rehydrated.redoLabel)
        assertEquals(1, rehydrated.checkpoints.size)
        assertEquals("Rough Cut", rehydrated.checkpoints.first().name)

        // Restore checkpoint from session2 -> reverts muteAllImportedVideos back to false as a reversible step
        val restored = session2.restoreCheckpoint(cp.id, doc)
        assertNotNull(restored)
        assertFalse(restored!!.newState.timeline.muteAllImportedVideos)
        assertEquals(1, restored.newState.timeline.mainClips.size)

        // Undo the checkpoint restore -> back to muted state
        val undoRestore = session2.undo(restored.newState)
        assertNotNull(undoRestore)
        assertTrue(undoRestore!!.newState.timeline.muteAllImportedVideos)

        // Clearing action history keeps saved checkpoints intact
        val afterClear = session2.clearHistory()
        assertEquals(0, afterClear.totalCount)
        assertEquals(1, afterClear.checkpoints.size)

        // Deleting checkpoint removes it cleanly
        val afterDelete = session2.deleteCheckpoint(cp.id)
        assertEquals(0, afterDelete.checkpoints.size)
    }

    @Test
    fun documentSerialization_roundTripsMuteFlagsAndPriorStates() {
        val original = EditorDocumentState(
            projectTitle = "Vlog #42",
            aspectRatio = AspectRatio.SQUARE_1_1,
            timeline = TimelineDocument(
                mainClips = listOf(sampleVideoClip("v10", "A-Roll", muted = true)),
                muteAllImportedVideos = true,
                priorVideoMuteStates = mapOf("v10" to false)
            )
        )
        val json = GlobalCommandManager.serializeDocument(original)
        val restored = GlobalCommandManager.deserializeDocument(json)
        assertNotNull(restored)
        assertEquals(original.projectTitle, restored!!.projectTitle)
        assertEquals(original.aspectRatio, restored.aspectRatio)
        assertTrue(restored.timeline.muteAllImportedVideos)
        assertEquals(mapOf("v10" to false), restored.timeline.priorVideoMuteStates)
    }

    @Test
    fun muteAllClips_persistsAcrossNewClipAdditionsDuplicationsAndReplacements() {
        val manager = GlobalCommandManager()
        var doc = EditorDocumentState(
            projectTitle = "Reel",
            aspectRatio = AspectRatio.PORTRAIT_9_16,
            timeline = TimelineDocument(
                mainClips = listOf(sampleVideoClip("v1", "Existing Clip", muted = false)),
                audioClips = listOf(sampleAudioTrack("bgm", "Music Track", muted = false))
            )
        )

        // Enable Mute All Clips
        doc = manager.execute(ToggleMuteAllVideosCommand.from(doc.timeline, targetMuted = true), doc)!!.newState
        assertTrue(doc.timeline.muteAllImportedVideos)
        assertTrue(doc.timeline.mainClips.first { it.id == "v1" }.audio.isMuted)

        // Add a brand new video clip constructed with isMuted = false -> command MUST auto-mute it & preserve flag
        val newlyAddedClip = sampleVideoClip("v2", "Newly Imported Clip", muted = false)
        doc = manager.execute(AddMainClipsCommand(listOf(newlyAddedClip), "Import Video"), doc)!!.newState
        assertTrue(doc.timeline.muteAllImportedVideos)
        assertTrue(doc.timeline.mainClips.first { it.id == "v2" }.audio.isMuted)
        assertFalse(doc.timeline.audioClips.first { it.id == "bgm" }.audio.isMuted)

        // Add a new video overlay with isVideoMuted = false -> command MUST auto-mute it
        val newlyAddedOverlay = sampleVideoOverlay("ov_new", muted = false)
        doc = manager.execute(AddOverlayCommand(newlyAddedOverlay, "Add Video Overlay"), doc)!!.newState
        assertTrue(doc.timeline.overlays.first { it.id == "ov_new" }.isVideoMuted)

        // Duplicate a video clip -> duplicated clip MUST remain muted
        val dupClip = sampleVideoClip("v3_dup", "Duplicated Clip", muted = false)
        doc = manager.execute(DuplicateMainClipCommand(2, dupClip, "Duplicate Clip"), doc)!!.newState
        assertTrue(doc.timeline.mainClips.first { it.id == "v3_dup" }.audio.isMuted)

        // Replace clips (e.g., auto-silence / beat-sync cut) -> replaced video clips MUST stay muted
        val replaced = listOf(
            sampleVideoClip("v1", "Existing Clip", muted = false),
            sampleVideoClip("v2", "Newly Imported Clip", muted = false)
        )
        doc = manager.execute(ReplaceMainClipsCommand(doc.timeline.mainClips, replaced, "Beat Sync Cut"), doc)!!.newState
        assertTrue(doc.timeline.muteAllImportedVideos)
        assertTrue(doc.timeline.mainClips.all { it.audio.isMuted })

        // Toggle Mute All Clips OFF -> restores both original and newly added video clips to unmuted
        doc = manager.execute(ToggleMuteAllVideosCommand.from(doc.timeline, targetMuted = false), doc)!!.newState
        assertFalse(doc.timeline.muteAllImportedVideos)
        assertFalse(doc.timeline.mainClips.first { it.id == "v1" }.audio.isMuted)
        assertFalse(doc.timeline.mainClips.first { it.id == "v2" }.audio.isMuted)
    }

    @Test
    fun perClipUnmute_releasesGlobalMuteLock_keepsOtherClipsMuted_andReversesOnUndo() {
        val manager = GlobalCommandManager()
        var doc = EditorDocumentState(
            projectTitle = "Interview",
            aspectRatio = AspectRatio.LANDSCAPE_16_9,
            timeline = TimelineDocument(
                mainClips = listOf(
                    sampleVideoClip("v1", "A-Roll", muted = false),
                    sampleVideoClip("v2", "B-Roll", muted = false)
                )
            )
        )

        doc = manager.execute(ToggleMuteAllVideosCommand.from(doc.timeline, targetMuted = true), doc)!!.newState
        assertTrue(doc.timeline.muteAllImportedVideos)
        assertTrue(doc.timeline.mainClips.all { it.audio.isMuted })

        // Explicitly unmute only v1 while global mute was active
        val v1Before = doc.timeline.mainClips.first { it.id == "v1" }.audio
        val unmuteV1 = AudioSettingsCommand(
            targetId = "v1",
            isAudioTrack = false,
            before = v1Before,
            after = v1Before.copy(isMuted = false),
            previousGlobalVideoMute = true,
            nextGlobalVideoMute = false,
            label = "Unmute Video Clip"
        )
        doc = manager.execute(unmuteV1, doc)!!.newState
        assertFalse(doc.timeline.muteAllImportedVideos)
        assertFalse(doc.timeline.mainClips.first { it.id == "v1" }.audio.isMuted)
        assertTrue(doc.timeline.mainClips.first { it.id == "v2" }.audio.isMuted)

        // Undo restores global mute flag and re-mutes v1
        doc = manager.undo(doc)!!.newState
        assertTrue(doc.timeline.muteAllImportedVideos)
        assertTrue(doc.timeline.mainClips.first { it.id == "v1" }.audio.isMuted)
        assertTrue(doc.timeline.mainClips.first { it.id == "v2" }.audio.isMuted)
    }
}
