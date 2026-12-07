package com.example.media

import android.content.Context
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.ReturnCode
import com.lumacut.shared.media.FfmpegExecutionBackend
import com.lumacut.shared.media.FfmpegKitCommandExecutor
import com.lumacut.shared.media.FfmpegKitMediaCommands
import com.lumacut.shared.media.FfmpegSessionResult
import com.lumacut.shared.media.LocalMediaAnalysisEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Android [FfmpegKitCommandExecutor] backed directly by native FFmpeg-kit (`FFmpegKit` / `FFprobeKit`).
 * Feeds the shared [LocalMediaAnalysisEngine] for local scene detection, audio waveform extraction,
 * silence detection, and codec metadata probing without any cloud round-trips.
 */
class AndroidFfmpegKitExecutor : FfmpegKitCommandExecutor {

    override val backend: FfmpegExecutionBackend = FfmpegExecutionBackend.FFMPEG_KIT

    override val isAvailable: Boolean = true

    override suspend fun executeFfmpeg(arguments: List<String>): FfmpegSessionResult =
        withContext(Dispatchers.IO) {
            val started = System.currentTimeMillis()
            val cmdLine = FfmpegKitMediaCommands.formatFfmpegKitCommand(arguments)
            runCatching {
                val session = FFmpegKit.executeWithArguments(arguments.toTypedArray())
                val rc = session.returnCode
                val logs = session.allLogsAsString.orEmpty()
                FfmpegSessionResult(
                    isSuccess = ReturnCode.isSuccess(rc),
                    returnCode = rc?.value ?: -1,
                    stdout = logs,
                    stderr = logs,
                    durationMs = System.currentTimeMillis() - started,
                    commandLine = cmdLine,
                    backend = backend
                )
            }.getOrElse { err ->
                FfmpegSessionResult(
                    isSuccess = false,
                    returnCode = -1,
                    stderr = err.message ?: "FFmpegKit session error",
                    durationMs = System.currentTimeMillis() - started,
                    commandLine = cmdLine,
                    backend = backend
                )
            }
        }

    override suspend fun executeFfprobe(arguments: List<String>): FfmpegSessionResult =
        withContext(Dispatchers.IO) {
            val started = System.currentTimeMillis()
            val cmdLine = FfmpegKitMediaCommands.formatFfmpegKitCommand(arguments)
            runCatching {
                val session = FFprobeKit.executeWithArguments(arguments.toTypedArray())
                val rc = session.returnCode
                val output = session.output.orEmpty()
                val logs = session.allLogsAsString.orEmpty()
                FfmpegSessionResult(
                    isSuccess = ReturnCode.isSuccess(rc),
                    returnCode = rc?.value ?: -1,
                    stdout = output.ifBlank { logs },
                    stderr = logs,
                    durationMs = System.currentTimeMillis() - started,
                    commandLine = cmdLine,
                    backend = backend
                )
            }.getOrElse { err ->
                FfmpegSessionResult(
                    isSuccess = false,
                    returnCode = -1,
                    stderr = err.message ?: "FFprobeKit session error",
                    durationMs = System.currentTimeMillis() - started,
                    commandLine = cmdLine,
                    backend = backend
                )
            }
        }
}

/**
 * Factory and Content-URI helper providing a shared [LocalMediaAnalysisEngine] instance
 * configured for Android's app cache directory and SAF `content://` URIs via `FFmpegKitConfig`.
 */
object AndroidLocalMediaAnalysisService {

    @Volatile
    private var cachedEngine: LocalMediaAnalysisEngine? = null

    fun getEngine(context: Context): LocalMediaAnalysisEngine {
        return cachedEngine ?: synchronized(this) {
            cachedEngine ?: LocalMediaAnalysisEngine(
                executor = AndroidFfmpegKitExecutor(),
                tempDirectory = File(context.applicationContext.cacheDir, "lumacut_ffmpeg_analysis")
            ).also { cachedEngine = it }
        }
    }

    /**
     * Resolves an Android `content://` or `file://` URI into an FFmpeg-kit readable path
     * using `FFmpegKitConfig.getSafParameterForRead` when needed.
     */
    fun resolveReadablePath(context: Context, uri: Uri): String {
        return when (uri.scheme) {
            "file" -> uri.path ?: uri.toString()
            "content" -> runCatching {
                FFmpegKitConfig.getSafParameterForRead(context.applicationContext, uri)
            }.getOrNull() ?: uri.toString()
            else -> uri.toString()
        }
    }
}
