package com.lumacut.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.theme.LumaCutDesktopTheme
import com.lumacut.desktop.ui.DesktopNleStudioScreen
import org.jetbrains.skia.Image
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

fun main() = application {
    val controller = remember { DesktopEditorController() }
    val windowState = rememberWindowState(width = 1360.dp, height = 840.dp)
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
            if (event.type == KeyEventType.KeyDown) {
                when {
                    event.key == Key.Spacebar -> {
                        controller.togglePlayPause()
                        true
                    }
                    event.isCtrlPressed && event.isShiftPressed && event.key == Key.Z -> {
                        controller.redo()
                        true
                    }
                    event.isCtrlPressed && event.key == Key.Z -> {
                        controller.undo()
                        true
                    }
                    event.isCtrlPressed && event.key == Key.Y -> {
                        controller.redo()
                        true
                    }
                    !event.isCtrlPressed && event.key == Key.S -> {
                        controller.splitAtPlayhead()
                        true
                    }
                    !event.isCtrlPressed && event.key == Key.M -> {
                        controller.toggleMuteAllImportedVideos()
                        true
                    }
                    event.key == Key.Delete || event.key == Key.Backspace -> {
                        controller.deleteSelected()
                        true
                    }
                    event.key == Key.DirectionLeft -> {
                        controller.stepFrame(-100L)
                        true
                    }
                    event.key == Key.DirectionRight -> {
                        controller.stepFrame(100L)
                        true
                    }
                    else -> false
                }
            } else {
                false
            }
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
                onPickExportDestination = {
                    val out = openSaveMp4Dialog(controller.uiState.value.timeline.projectTitle)
                    if (out != null) {
                        controller.startExport(out)
                    }
                },
                onRevealInExplorer = { file ->
                    runCatching {
                        if (Desktop.isDesktopSupported()) {
                            Desktop.getDesktop().open(file.parentFile ?: file)
                        }
                    }
                }
            )
        }
    }
}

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

private fun openSaveMp4Dialog(projectTitle: String): File? {
    val safeName = projectTitle.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "LumaCut_Export" }
    val dialog = FileDialog(null as Frame?, "Export MP4 Video", FileDialog.SAVE).apply {
        file = "$safeName.mp4"
        isVisible = true
    }
    val dir = dialog.directory
    val file = dialog.file
    dialog.dispose()
    if (dir == null || file == null) return null
    val finalName = if (file.lowercase().endsWith(".mp4")) file else "$file.mp4"
    return File(dir, finalName)
}
