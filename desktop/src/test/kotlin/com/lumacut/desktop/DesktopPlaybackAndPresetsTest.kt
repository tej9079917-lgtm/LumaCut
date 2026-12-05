package com.lumacut.desktop

import com.lumacut.desktop.media.JpegStreamFrameSplitter
import com.lumacut.desktop.media.PreviewPerformanceMode
import com.lumacut.desktop.state.DesktopWorkspaceStore
import com.lumacut.shared.SharedAspectRatio
import com.lumacut.shared.SharedExportCodec
import com.lumacut.shared.SharedExportPreset
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files

class DesktopPlaybackAndPresetsTest {

    @Test
    fun jpegStreamFrameSplitter_extractsCompleteFramesAcrossSplitChunks() {
        val frames = mutableListOf<ByteArray>()
        val splitter = JpegStreamFrameSplitter { frames.add(it) }

        val frame1 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x01, 0x02, 0x03, 0xFF.toByte(), 0xD9.toByte())
        val frame2 = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x10, 0x20, 0xFF.toByte(), 0xD9.toByte())
        val combined = byteArrayOf(0x00, 0x11) + frame1 + byteArrayOf(0x22) + frame2

        // Feed in small chunks of 3 bytes to test boundary detection across reads
        var offset = 0
        while (offset < combined.size) {
            val len = minOf(3, combined.size - offset)
            val slice = combined.copyOfRange(offset, offset + len)
            splitter.feed(slice, len)
            offset += len
        }

        assertEquals(2, frames.size)
        assertArrayEquals(frame1, frames[0])
        assertArrayEquals(frame2, frames[1])
    }

    @Test
    fun previewPerformanceMode_defaultsBalanced720p_andCyclesSafely() {
        assertEquals(720, PreviewPerformanceMode.BALANCED_720P.maxHeight)
        assertEquals(PreviewPerformanceMode.ECO_540P, PreviewPerformanceMode.BALANCED_720P.next())
        assertEquals(PreviewPerformanceMode.ULTRA_LIGHT_480P, PreviewPerformanceMode.ECO_540P.next())
        assertEquals(PreviewPerformanceMode.BALANCED_720P, PreviewPerformanceMode.ULTRA_LIGHT_480P.next())
    }

    @Test
    fun workspaceStore_savesAndLoadsCustomExportPresets() {
        val tempHome = Files.createTempDirectory("lumacut_presets_test_home").toFile()
        val prevHome = System.getProperty("user.home")
        try {
            System.setProperty("user.home", tempHome.absolutePath)
            val custom = listOf(
                SharedExportPreset(
                    id = "p_custom_reel",
                    name = "Client Reel 60fps",
                    width = 1080,
                    height = 1920,
                    aspectRatio = SharedAspectRatio.RATIO_9_16,
                    fps = 60,
                    codec = SharedExportCodec.H264,
                    tenBitColor = false,
                    bitrateMbps = 20,
                    crf = 18,
                    isBuiltIn = false
                )
            )
            DesktopWorkspaceStore.saveCustomExportPresets(custom)
            val loaded = DesktopWorkspaceStore.loadCustomExportPresets()
            assertEquals(1, loaded.size)
            assertEquals("Client Reel 60fps", loaded[0].name)
            assertEquals(1080, loaded[0].width)
            assertEquals(1920, loaded[0].height)
            assertEquals(60, loaded[0].fps)
        } finally {
            if (prevHome != null) System.setProperty("user.home", prevHome)
            tempHome.deleteRecursively()
        }
    }
}
