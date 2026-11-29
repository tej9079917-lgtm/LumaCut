package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.AspectRatio
import com.example.model.TimelineDocument
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@JsonClass(generateAdapter = true)
data class ProjectBundleManifest(
    val schemaVersion: Int = 1,
    val projectTitle: String,
    val aspectRatioName: String,
    val timeline: TimelineDocument,
    val exportedAtEpochMs: Long = System.currentTimeMillis()
)

data class ProjectBundleExportResult(
    val bundleFile: File,
    val sizeKb: Int,
    val includedMediaCount: Int
)

/**
 * Exports and re-imports complete `.lumacut.zip` project backup bundles containing
 * `project.json` plus copies of referenced local media files so creators can archive
 * or move projects across devices.
 */
object ProjectBundleManager {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val manifestAdapter = moshi.adapter(ProjectBundleManifest::class.java)

    fun serializeManifest(manifest: ProjectBundleManifest): String =
        manifestAdapter.toJson(manifest)

    fun deserializeManifest(json: String): ProjectBundleManifest? =
        runCatching { manifestAdapter.fromJson(json) }.getOrNull()

    suspend fun exportProjectBundleZip(
        context: Context,
        projectTitle: String,
        aspectRatio: AspectRatio,
        timeline: TimelineDocument
    ): ProjectBundleExportResult = withContext(Dispatchers.IO) {
        val bundleDir = File(context.cacheDir, "project_bundles").apply { mkdirs() }
        val safeTitle = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "LumaCutProject" }
        val outFile = File(bundleDir, "${safeTitle}_${System.currentTimeMillis()}.lumacut.zip")

        var mediaCount = 0
        val uriToArchivePath = mutableMapOf<String, String>()

        fun registerMedia(uriStr: String?, prefix: String): String? {
            if (uriStr.isNullOrBlank()) return uriStr
            return uriToArchivePath.getOrPut(uriStr) {
                val ext = uriStr.substringAfterLast('.', "").take(4).ifBlank { "bin" }
                "media/${prefix}_${uriToArchivePath.size}.$ext"
            }
        }

        val remappedTimeline = timeline.copy(
            mainClips = timeline.mainClips.map { clip ->
                val rel = registerMedia(clip.uri, "clip")
                clip.copy(uri = rel ?: clip.uri)
            },
            audioClips = timeline.audioClips.map { clip ->
                val rel = registerMedia(clip.uri, "audio")
                clip.copy(uri = rel ?: clip.uri)
            },
            overlays = timeline.overlays.map { layer ->
                layer.copy(
                    imageUri = layer.imageUri?.let { registerMedia(it, "img") },
                    videoUri = layer.videoUri?.let { registerMedia(it, "vid") }
                )
            }
        )

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            val manifest = ProjectBundleManifest(
                projectTitle = projectTitle,
                aspectRatioName = aspectRatio.name,
                timeline = remappedTimeline
            )
            zos.putNextEntry(ZipEntry("project.json"))
            zos.write(serializeManifest(manifest).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            for ((origUriStr, archivePath) in uriToArchivePath) {
                val copied = runCatching {
                    val uri = Uri.parse(origUriStr)
                    val stream = if (uri.scheme == "file" || origUriStr.startsWith("/")) {
                        File(uri.path ?: origUriStr).takeIf { it.exists() }?.inputStream()
                    } else {
                        context.contentResolver.openInputStream(uri)
                    }
                    stream?.use { input ->
                        zos.putNextEntry(ZipEntry(archivePath))
                        input.copyTo(zos, bufferSize = 32 * 1024)
                        zos.closeEntry()
                        true
                    } ?: false
                }.getOrDefault(false)
                if (copied) mediaCount++
            }
        }

        val sizeKb = (outFile.length() / 1024L).toInt().coerceAtLeast(1)
        ProjectBundleExportResult(outFile, sizeKb, mediaCount)
    }

    suspend fun importProjectBundleZip(
        context: Context,
        bundleUri: Uri
    ): ProjectBundleManifest = withContext(Dispatchers.IO) {
        val importDir = File(context.filesDir, "imported_bundles/${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        var manifestJson: String? = null
        val extractedPaths = mutableMapOf<String, String>()

        context.contentResolver.openInputStream(bundleUri)?.use { input ->
            ZipInputStream(input).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    // Guard against Zip Slip path traversal
                    if (!name.contains("..") && !entry.isDirectory) {
                        if (name == "project.json") {
                            manifestJson = zis.bufferedReader(Charsets.UTF_8).readText()
                        } else if (name.startsWith("media/")) {
                            val outFile = File(importDir, name.substringAfter("media/"))
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                            extractedPaths[name] = Uri.fromFile(outFile).toString()
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: throw IllegalStateException("Could not open project bundle file.")

        val rawManifest = manifestJson?.let { deserializeManifest(it) }
            ?: throw IllegalStateException("Invalid LumaCut bundle: missing project.json.")

        val resolvedTimeline = rawManifest.timeline.copy(
            mainClips = rawManifest.timeline.mainClips.map { clip ->
                clip.copy(uri = extractedPaths[clip.uri] ?: clip.uri)
            },
            audioClips = rawManifest.timeline.audioClips.map { clip ->
                clip.copy(uri = extractedPaths[clip.uri] ?: clip.uri)
            },
            overlays = rawManifest.timeline.overlays.map { layer ->
                layer.copy(
                    imageUri = layer.imageUri?.let { extractedPaths[it] ?: it },
                    videoUri = layer.videoUri?.let { extractedPaths[it] ?: it }
                )
            }
        )
        rawManifest.copy(timeline = resolvedTimeline)
    }
}
