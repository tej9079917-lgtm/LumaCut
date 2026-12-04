package com.lumacut.desktop

import com.lumacut.desktop.ai.DesktopAiServices
import com.lumacut.desktop.media.DesktopThumbnailGenerator
import com.lumacut.desktop.state.DesktopWorkspaceStore
import com.lumacut.desktop.state.RecentProjectEntry
import com.lumacut.shared.SharedAiProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class DesktopAiAndThumbnailsTest {

    @Test
    fun thumbnailHash_isDeterministicAndSensitiveToTrimAndMtime() {
        val h1 = DesktopThumbnailGenerator.computeThumbnailHash("/videos/clip.mp4", 1000L, 0L)
        val h2 = DesktopThumbnailGenerator.computeThumbnailHash("/videos/clip.mp4", 1000L, 0L)
        val h3 = DesktopThumbnailGenerator.computeThumbnailHash("/videos/clip.mp4", 1000L, 2500L)
        val h4 = DesktopThumbnailGenerator.computeThumbnailHash("/videos/clip.mp4", 2000L, 0L)

        assertEquals(h1, h2)
        assertEquals(20, h1.length)
        assertNotEquals(h1, h3)
        assertNotEquals(h1, h4)
    }

    @Test
    fun encryptedAiKeyVault_andRecentThumbnails_roundTripCleanly() {
        val tempHome = Files.createTempDirectory("lumacut_desktop_test_home").toFile()
        val prevHome = System.getProperty("user.home")
        try {
            System.setProperty("user.home", tempHome.absolutePath)

            // 1. Save encrypted Gemini, OpenAI, ElevenLabs keys & verify round-trip
            DesktopWorkspaceStore.saveAiApiKey(SharedAiProvider.GEMINI, "AIzaSyTestSecretKey123456")
            DesktopWorkspaceStore.saveAiApiKey(SharedAiProvider.OPENAI, "sk-proj-TestOpenAiKey98765")
            DesktopWorkspaceStore.saveAiApiKey(SharedAiProvider.ELEVENLABS, "sk_el_TestElevenKey54321")

            assertEquals("AIzaSyTestSecretKey123456", DesktopWorkspaceStore.getAiApiKey(SharedAiProvider.GEMINI))
            assertEquals("sk-proj-TestOpenAiKey98765", DesktopWorkspaceStore.getAiApiKey(SharedAiProvider.OPENAI))
            assertEquals("sk_el_TestElevenKey54321", DesktopWorkspaceStore.getAiApiKey(SharedAiProvider.ELEVENLABS))

            val credsState = DesktopWorkspaceStore.loadAiCredentialsState()
            assertTrue(credsState.hasGeminiKey)
            assertTrue(credsState.hasOpenAiKey)
            assertTrue(credsState.hasElevenLabsKey)
            assertTrue(credsState.maskedGeminiKey.startsWith("AIza"))
            assertTrue(credsState.maskedGeminiKey.endsWith("3456"))

            // Verify raw plaintext key is NOT stored in plaintext on disk
            val rawCredsFile = tempHome.resolve(".lumacut/ai_credentials.properties").readText()
            assertFalse(rawCredsFile.contains("AIzaSyTestSecretKey123456"))
            assertFalse(rawCredsFile.contains("sk-proj-TestOpenAiKey98765"))

            // Clear one key and verify state updates
            DesktopWorkspaceStore.saveAiApiKey(SharedAiProvider.OPENAI, "")
            assertNull(DesktopWorkspaceStore.getAiApiKey(SharedAiProvider.OPENAI))
            assertFalse(DesktopWorkspaceStore.loadAiCredentialsState().hasOpenAiKey)

            // 2. Verify recent project entry persists firstVideoPath + thumbnailPath
            val recent = RecentProjectEntry(
                filePath = "/projects/demo.lumacut.json",
                title = "Demo Reel",
                durationMs = 18_500L,
                resolutionLabel = "1080p",
                fps = 30,
                updatedAtMs = 1_700_000_000_000L,
                firstVideoPath = "/media/opening.mp4",
                thumbnailPath = "/home/.lumacut/thumbnails/thumb_abc123.jpg"
            )
            DesktopWorkspaceStore.saveRecentProjects(listOf(recent))
            val reloaded = DesktopWorkspaceStore.loadRecentProjects()
            assertEquals(1, reloaded.size)
            assertEquals("/media/opening.mp4", reloaded[0].firstVideoPath)
            assertEquals("/home/.lumacut/thumbnails/thumb_abc123.jpg", reloaded[0].thumbnailPath)
        } finally {
            if (prevHome != null) {
                System.setProperty("user.home", prevHome)
            }
            tempHome.deleteRecursively()
        }
    }

    @Test
    fun extractFirstJsonStringValue_parsesNestedTextField() {
        val geminiJson = """{"candidates":[{"content":{"parts":[{"text":"{\"segments\":[{\"startMs\":0,\"endMs\":1200,\"text\":\"Namaste\"}]}"}]}}]}"""
        val extracted = DesktopAiServices.extractFirstJsonStringValue(geminiJson, "text")
        assertTrue(extracted != null && extracted.contains("Namaste"))
    }
}
