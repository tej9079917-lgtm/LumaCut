package com.example.data

import android.content.Context
import com.example.security.SecureCredentialStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class AppStorageBreakdown(
    val cacheBytes: Long = 0L,
    val mediaAndProxyBytes: Long = 0L,
    val offlineModelsBytes: Long = 0L,
    val preferencesBytes: Long = 0L
) {
    val totalBytes: Long
        get() = cacheBytes + mediaAndProxyBytes + offlineModelsBytes + preferencesBytes
}

data class CleanResetSummary(
    val freedBytes: Long,
    val clearedDirectories: Int
)

/**
 * Calculates on-device LumaCut storage usage and performs an atomic in-app Clean Reset
 * (matching the Windows desktop Clean Reset / Clean Uninstall experience) by permanently
 * erasing saved AI API keys, model preferences, downloaded offline packs, proxies, thumbnails,
 * and caches.
 */
object CleanResetManager {

    suspend fun calculateStorageBreakdown(context: Context): AppStorageBreakdown =
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            val cacheBytes = directorySize(appCtx.cacheDir) +
                (appCtx.externalCacheDir?.let(::directorySize) ?: 0L)

            val filesDir = appCtx.filesDir
            val offlineDirNames = setOf("offline_models", "tts_models", "whisper", "speech_packs", "addons")
            var offlineBytes = 0L
            var mediaBytes = 0L

            filesDir.listFiles()?.forEach { child ->
                val sz = directorySize(child)
                if (child.name.lowercase(Locale.ROOT) in offlineDirNames) {
                    offlineBytes += sz
                } else {
                    mediaBytes += sz
                }
            }

            val sharedPrefsDir = File(appCtx.applicationInfo.dataDir, "shared_prefs")
            val prefBytes = directorySize(sharedPrefsDir)

            AppStorageBreakdown(
                cacheBytes = cacheBytes,
                mediaAndProxyBytes = mediaBytes,
                offlineModelsBytes = offlineBytes,
                preferencesBytes = prefBytes
            )
        }

    suspend fun performCleanReset(context: Context): CleanResetSummary =
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            val before = calculateStorageBreakdown(appCtx)

            // 1. Wipe encrypted AI keys, model IDs, per-feature routing, voice clone & YouTube tokens
            SecureCredentialStore.getInstance(appCtx).clearAllCredentialsAndPreferences()

            // 2. Wipe app preferences (editor settings, global mute, offline model toggles, add-ons)
            val sharedPrefsDir = File(appCtx.applicationInfo.dataDir, "shared_prefs")
            sharedPrefsDir.listFiles()?.forEach { file ->
                if (file.name.endsWith(".xml")) {
                    val prefName = file.name.removeSuffix(".xml")
                    // Preserve Firebase App Check debug store prefs so built-in attestation stays intact
                    if (!prefName.startsWith("com.google.firebase.appcheck")) {
                        appCtx.getSharedPreferences(prefName, Context.MODE_PRIVATE)
                            .edit()
                            .clear()
                            .commit()
                    }
                }
            }

            var clearedDirs = 0
            // 3. Purge internal & external caches (thumbnails, extracted audio, ExoPlayer cache)
            if (clearDirectoryContents(appCtx.cacheDir)) clearedDirs++
            appCtx.externalCacheDir?.let { extCache ->
                if (clearDirectoryContents(extCache)) clearedDirs++
            }

            // 4. Purge downloaded models, proxies, temp renders, and cached media under filesDir
            val purgeTargets = listOf(
                "proxies",
                "thumbnails",
                "temp",
                "offline_models",
                "tts_models",
                "whisper",
                "speech_packs",
                "addons",
                "voiceovers",
                "ai_cache"
            )
            purgeTargets.forEach { name ->
                val dir = File(appCtx.filesDir, name)
                if (dir.exists()) {
                    if (dir.deleteRecursively()) clearedDirs++
                }
            }

            val after = calculateStorageBreakdown(appCtx)
            val freed = (before.totalBytes - after.totalBytes).coerceAtLeast(0L)
            CleanResetSummary(freedBytes = freed, clearedDirectories = clearedDirs)
        }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }

    private fun directorySize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        var total = 0L
        file.listFiles()?.forEach { child ->
            total += directorySize(child)
        }
        return total
    }

    private fun clearDirectoryContents(dir: File?): Boolean {
        if (dir == null || !dir.exists() || !dir.isDirectory) return false
        var deletedAny = false
        dir.listFiles()?.forEach { child ->
            if (child.deleteRecursively()) deletedAny = true
        }
        return deletedAny
    }
}
