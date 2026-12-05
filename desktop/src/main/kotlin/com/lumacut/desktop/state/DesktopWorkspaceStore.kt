package com.lumacut.desktop.state

import com.lumacut.shared.SharedAiProvider
import com.lumacut.shared.SharedExportPreset
import com.lumacut.shared.SharedExportPresets
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Properties
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class RecentProjectEntry(
    val filePath: String,
    val title: String,
    val durationMs: Long,
    val resolutionLabel: String,
    val fps: Int,
    val updatedAtMs: Long,
    val firstVideoPath: String = "",
    val thumbnailPath: String = ""
)

data class DesktopAppSettings(
    val magneticTimeline: Boolean = true,
    val playheadSnapping: Boolean = true,
    val autoSaveDrafts: Boolean = true,
    val rememberLayout: Boolean = true,
    val gpuPreviewAccel: Boolean = true,
    val defaultExportHeight: Int = 1080,
    val defaultExportFps: Int = 30
)

data class DesktopAiCredentialsState(
    val activeCaptionProvider: SharedAiProvider = SharedAiProvider.GEMINI,
    val activeTtsProvider: SharedAiProvider = SharedAiProvider.ELEVENLABS,
    val hasGeminiKey: Boolean = false,
    val hasOpenAiKey: Boolean = false,
    val hasElevenLabsKey: Boolean = false,
    val maskedGeminiKey: String = "",
    val maskedOpenAiKey: String = "",
    val maskedElevenLabsKey: String = ""
) {
    fun hasKeyFor(provider: SharedAiProvider): Boolean = when (provider) {
        SharedAiProvider.GEMINI -> hasGeminiKey
        SharedAiProvider.OPENAI -> hasOpenAiKey
        SharedAiProvider.ELEVENLABS -> hasElevenLabsKey
    }

    fun maskedKeyFor(provider: SharedAiProvider): String = when (provider) {
        SharedAiProvider.GEMINI -> maskedGeminiKey
        SharedAiProvider.OPENAI -> maskedOpenAiKey
        SharedAiProvider.ELEVENLABS -> maskedElevenLabsKey
    }
}

/**
 * Lightweight zero-dependency persistence for Windows Desktop Welcome Hub
 * recent projects, Settings overlay preferences, and AES-256-GCM encrypted BYOK AI API keys
 * under ~/.lumacut/.
 */
object DesktopWorkspaceStore {
    private fun configDir(): File {
        val home = System.getProperty("user.home").orEmpty().ifBlank { "." }
        return File(home, ".lumacut").apply { mkdirs() }
    }

    private fun recentFile(): File = File(configDir(), "recent_projects.tsv")
    private fun settingsFile(): File = File(configDir(), "desktop_settings.properties")
    private fun aiCredsFile(): File = File(configDir(), "ai_credentials.properties")
    private fun exportPresetsFile(): File = File(configDir(), "export_presets.tsv")

    fun loadCustomExportPresets(targetFile: File = exportPresetsFile()): List<SharedExportPreset> = runCatching {
        if (!targetFile.exists()) return@runCatching emptyList()
        SharedExportPresets.decodeCustomPresets(targetFile.readText())
    }.getOrElse { emptyList() }

    fun saveCustomExportPresets(
        presets: List<SharedExportPreset>,
        targetFile: File = exportPresetsFile()
    ) {
        runCatching {
            targetFile.parentFile?.mkdirs()
            targetFile.writeText(SharedExportPresets.encodeCustomPresets(presets))
        }
    }

    fun loadRecentProjects(): List<RecentProjectEntry> = runCatching {
        val f = recentFile()
        if (!f.exists()) return@runCatching emptyList()
        f.readLines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size < 6) return@mapNotNull null
                RecentProjectEntry(
                    filePath = parts[0],
                    title = parts[1],
                    durationMs = parts[2].toLongOrNull() ?: 0L,
                    resolutionLabel = parts[3],
                    fps = parts[4].toIntOrNull() ?: 30,
                    updatedAtMs = parts[5].toLongOrNull() ?: 0L,
                    firstVideoPath = parts.getOrElse(6) { "" },
                    thumbnailPath = parts.getOrElse(7) { "" }
                )
            }
            .sortedByDescending { it.updatedAtMs }
            .take(12)
    }.getOrElse { emptyList() }

    fun saveRecentProjects(entries: List<RecentProjectEntry>) {
        runCatching {
            val content = entries
                .distinctBy { it.filePath }
                .sortedByDescending { it.updatedAtMs }
                .take(12)
                .joinToString("\n") { entry ->
                    listOf(
                        entry.filePath.replace('\t', ' '),
                        entry.title.replace('\t', ' ').replace('\n', ' '),
                        entry.durationMs.toString(),
                        entry.resolutionLabel.replace('\t', ' '),
                        entry.fps.toString(),
                        entry.updatedAtMs.toString(),
                        entry.firstVideoPath.replace('\t', ' '),
                        entry.thumbnailPath.replace('\t', ' ')
                    ).joinToString("\t")
                }
            recentFile().writeText(content)
        }
    }

    fun loadSettings(): DesktopAppSettings = runCatching {
        val f = settingsFile()
        if (!f.exists()) return@runCatching DesktopAppSettings()
        val props = Properties()
        f.inputStream().use { props.load(it) }
        DesktopAppSettings(
            magneticTimeline = props.getProperty("magneticTimeline", "true").toBoolean(),
            playheadSnapping = props.getProperty("playheadSnapping", "true").toBoolean(),
            autoSaveDrafts = props.getProperty("autoSaveDrafts", "true").toBoolean(),
            rememberLayout = props.getProperty("rememberLayout", "true").toBoolean(),
            gpuPreviewAccel = props.getProperty("gpuPreviewAccel", "true").toBoolean(),
            defaultExportHeight = props.getProperty("defaultExportHeight", "1080").toIntOrNull() ?: 1080,
            defaultExportFps = props.getProperty("defaultExportFps", "30").toIntOrNull() ?: 30
        )
    }.getOrElse { DesktopAppSettings() }

    fun saveSettings(settings: DesktopAppSettings) {
        runCatching {
            val props = Properties().apply {
                setProperty("magneticTimeline", settings.magneticTimeline.toString())
                setProperty("playheadSnapping", settings.playheadSnapping.toString())
                setProperty("autoSaveDrafts", settings.autoSaveDrafts.toString())
                setProperty("rememberLayout", settings.rememberLayout.toString())
                setProperty("gpuPreviewAccel", settings.gpuPreviewAccel.toString())
                setProperty("defaultExportHeight", settings.defaultExportHeight.toString())
                setProperty("defaultExportFps", settings.defaultExportFps.toString())
            }
            settingsFile().outputStream().use { props.store(it, "LumaCut Desktop Settings") }
        }
    }

    // ---- AES-256-GCM Encrypted Machine-Local BYOK AI API Key Vault ----

    fun loadAiCredentialsState(targetFile: File = aiCredsFile()): DesktopAiCredentialsState {
        val props = readProps(targetFile)
        val gemini = getAiApiKey(SharedAiProvider.GEMINI, targetFile).orEmpty()
        val openai = getAiApiKey(SharedAiProvider.OPENAI, targetFile).orEmpty()
        val eleven = getAiApiKey(SharedAiProvider.ELEVENLABS, targetFile).orEmpty()
        val capProvider = SharedAiProvider.entries.firstOrNull {
            it.name == props.getProperty("activeCaptionProvider") && it.supportsCaptions
        } ?: SharedAiProvider.GEMINI
        val ttsProvider = SharedAiProvider.entries.firstOrNull {
            it.name == props.getProperty("activeTtsProvider") && it.supportsTts
        } ?: SharedAiProvider.ELEVENLABS
        return DesktopAiCredentialsState(
            activeCaptionProvider = capProvider,
            activeTtsProvider = ttsProvider,
            hasGeminiKey = gemini.isNotBlank(),
            hasOpenAiKey = openai.isNotBlank(),
            hasElevenLabsKey = eleven.isNotBlank(),
            maskedGeminiKey = maskSecret(gemini),
            maskedOpenAiKey = maskSecret(openai),
            maskedElevenLabsKey = maskSecret(eleven)
        )
    }

    fun saveAiApiKey(provider: SharedAiProvider, rawKey: String, targetFile: File = aiCredsFile()): DesktopAiCredentialsState {
        val props = readProps(targetFile)
        val clean = rawKey.trim()
        val propKey = encKeyName(provider)
        if (clean.isEmpty()) {
            props.remove(propKey)
        } else {
            props.setProperty(propKey, encryptLocal(clean))
            if (provider.supportsCaptions && props.getProperty("activeCaptionProvider").isNullOrBlank()) {
                props.setProperty("activeCaptionProvider", provider.name)
            }
            if (provider.supportsTts && props.getProperty("activeTtsProvider").isNullOrBlank()) {
                props.setProperty("activeTtsProvider", provider.name)
            }
        }
        writePropsOwnerOnly(targetFile, props)
        return loadAiCredentialsState(targetFile)
    }

    fun setActiveCaptionProvider(provider: SharedAiProvider, targetFile: File = aiCredsFile()): DesktopAiCredentialsState {
        if (!provider.supportsCaptions) return loadAiCredentialsState(targetFile)
        val props = readProps(targetFile)
        props.setProperty("activeCaptionProvider", provider.name)
        writePropsOwnerOnly(targetFile, props)
        return loadAiCredentialsState(targetFile)
    }

    fun setActiveTtsProvider(provider: SharedAiProvider, targetFile: File = aiCredsFile()): DesktopAiCredentialsState {
        if (!provider.supportsTts) return loadAiCredentialsState(targetFile)
        val props = readProps(targetFile)
        props.setProperty("activeTtsProvider", provider.name)
        writePropsOwnerOnly(targetFile, props)
        return loadAiCredentialsState(targetFile)
    }

    fun getAiApiKey(provider: SharedAiProvider, targetFile: File = aiCredsFile()): String? {
        val props = readProps(targetFile)
        val blob = props.getProperty(encKeyName(provider)) ?: return null
        return decryptLocal(blob)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun maskSecret(secret: String): String {
        val s = secret.trim()
        if (s.isEmpty()) return ""
        if (s.length <= 8) return "••••${s.takeLast(2)}"
        return "${s.take(4)}••••••${s.takeLast(4)}"
    }

    private fun encKeyName(provider: SharedAiProvider): String = "enc_${provider.name.lowercase()}_key"

    private fun readProps(file: File): Properties = Properties().apply {
        if (file.exists()) {
            runCatching { file.inputStream().use { load(it) } }
        }
    }

    private fun writePropsOwnerOnly(file: File, props: Properties) {
        runCatching {
            file.parentFile?.mkdirs()
            file.outputStream().use { props.store(it, "LumaCut Local Encrypted AI Credentials") }
            file.setReadable(false, false)
            file.setReadable(true, true)
            file.setWritable(false, false)
            file.setWritable(true, true)
        }
    }

    private fun deriveMachineKey(): SecretKeySpec {
        val seed = listOf(
            System.getProperty("user.name").orEmpty(),
            System.getProperty("user.home").orEmpty(),
            System.getProperty("os.name").orEmpty(),
            "LumaCut-Desktop-Vault-v1"
        ).joinToString("|")
        val hash = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(StandardCharsets.UTF_8))
        return SecretKeySpec(hash, "AES")
    }

    internal fun encryptLocal(plainText: String): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveMachineKey(), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val enc = Base64.getEncoder()
        return "${enc.encodeToString(iv)}:${enc.encodeToString(encrypted)}"
    }

    internal fun decryptLocal(payload: String): String? = runCatching {
        val parts = payload.split(":")
        if (parts.size != 2) return null
        val dec = Base64.getDecoder()
        val iv = dec.decode(parts[0])
        val data = dec.decode(parts[1])
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveMachineKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(data), StandardCharsets.UTF_8)
    }.getOrNull()
}
