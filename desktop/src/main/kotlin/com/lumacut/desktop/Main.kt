package com.lumacut.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.lumacut.desktop.input.DesktopKeyEventHandler
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.theme.LumaCutDesktopTheme
import com.lumacut.desktop.ui.DesktopNleStudioScreen
import org.jetbrains.skia.Image
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File

fun main() = application {
    val controller = remember { DesktopEditorController() }
    val windowState = rememberWindowState(width = 1380.dp, height = 860.dp)
    val appIcon = remember {
        runCatching {
            val stream = object {}.javaClass.getResourceAsStream("/lumacut.png")
            val bytes = stream?.use { it.readBytes() }
            if (bytes != null && bytes.isNotEmpty()) {
                BitmapPainter(Image.makeFromEncoded(bytes).toComposeImageBitmap())
            } else {
                null
            }
        }.getOrNull()
    }

    val openSaveProjectDialog: () -> Unit = {
        val out = openSaveFileDialog(
            title = "Save LumaCut Project",
            defaultName = sanitizeFileName(controller.uiState.value.timeline.projectTitle),
            extension = ".lumacut.json"
        )
        if (out != null) controller.saveProjectJson(out)
    }

    val openLoadProjectDialog: () -> Unit = {
        val files = openNativeFileDialog(
            title = "Open LumaCut Project (.lumacut.json)",
            multiple = false,
            extensions = setOf("json")
        )
        files.firstOrNull()?.let { controller.loadProjectJson(it) }
    }

    val keyEventHandler = remember(controller) {
        DesktopKeyEventHandler { action ->
            controller.handleShortcut(
                action = action,
                onSaveProjectDialog = openSaveProjectDialog,
                onOpenProjectDialog = openLoadProjectDialog
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose { controller.dispose() }
    }

    Window(
        onCloseRequest = {
            controller.dispose()
            exitApplication()
        },
        state = windowState,
        title = "LumaCut Studio — Windows Video Editor",
        icon = appIcon,
        onPreviewKeyEvent = { event ->
            keyEventHandler.handleKeyEvent(
                event = event,
                isTextInputFocused = controller.uiState.value.isTextInputFocused
            )
        }
    ) {
        LumaCutDesktopTheme {
            DesktopNleStudioScreen(
                controller = controller,
                onPickVideoFiles = {
                    val files = openNativeFileDialog(
                        title = "Import Video Clips",
                        multiple = true,
                        extensions = setOf("mp4", "mov", "mkv", "webm", "avi", "m4v")
                    )
                    controller.importVideoFiles(files)
                },
                onPickAudioFiles = {
                    val files = openNativeFileDialog(
                        title = "Import Music / Audio Track",
                        multiple = true,
                        extensions = setOf("mp3", "wav", "aac", "m4a", "flac", "ogg")
                    )
                    controller.importAudioFiles(files)
                },
                onPickLogoFile = {
                    val files = openNativeFileDialog(
                        title = "Select Brand Logo Image (PNG / JPG)",
                        multiple = false,
                        extensions = setOf("png", "jpg", "jpeg", "webp")
                    )
                    files.firstOrNull()?.let { controller.setBrandLogoFile(it) }
                },
                onPickExportDestination = {
                    val out = openSaveFileDialog(
                        title = "Export MP4 Video",
                        defaultName = sanitizeFileName(controller.uiState.value.timeline.projectTitle),
                        extension = ".mp4"
                    )
                    if (out != null) controller.startExport(out)
                },
                onSaveProjectDialog = openSaveProjectDialog,
                onOpenProjectDialog = openLoadProjectDialog,
                onRevealInExplorer = { file ->
                    runCatching {
                        if (Desktop.isDesktopSupported()) {
                            Desktop.getDesktop().open(file.parentFile ?: file)
                        }
                    }
                },
                onCopyToClipboard = { text, _ ->
                    runCatching {
                        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
                    }
                }
            )
        }
    }
}

private fun sanitizeFileName(raw: String): String =
    raw.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "LumaCut_Project" }

private fun openNativeFileDialog(
    title: String,
    multiple: Boolean,
    extensions: Set<String>
): List<File> {
    val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD).apply {
        isMultipleMode = multiple
        setFilenameFilter { _, name ->
            val ext = name.substringAfterLast('.', "").lowercase()
            ext in extensions
        }
        isVisible = true
    }
    val selected = dialog.files?.toList().orEmpty()
    dialog.dispose()
    return selected.filter { it.exists() && it.isFile }
}

private fun openSaveFileDialog(
    title: String,
    defaultName: String,
    extension: String
): File? {
    val dialog = FileDialog(null as Frame?, title, FileDialog.SAVE).apply {
        file = if (defaultName.lowercase().endsWith(extension.lowercase())) defaultName else "$defaultName$extension"
        isVisible = true
    }
    val dir = dialog.directory
    val file = dialog.file
    dialog.dispose()
    if (dir == null || file == null) return null
    val finalName = if (file.lowercase().endsWith(extension.lowercase())) file else "$file$extension"
    return File(dir, finalName)
}
