package com.lumacut.desktop

import com.lumacut.desktop.automation.DesktopMcpRpcServer
import com.lumacut.desktop.media.DesktopLocalAudioTools
import com.lumacut.shared.SharedBrandOutroConfig
import com.lumacut.shared.SharedOutroTemplate
import com.lumacut.shared.SharedSfxSynthesizer
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.imageio.ImageIO

class DesktopMcpAndOutroTest {

    @Test
    fun mcpRpcServerDispatchesInitializeToolsListAndCustomCommands() {
        var lastMethod = ""
        var lastText = ""
        val server = DesktopMcpRpcServer(port = 47911) { method, params ->
            lastMethod = method
            lastText = params["text"].orEmpty()
            Result.success("Executed $method ($lastText)")
        }

        val initResp = server.executeJsonRpc("""{"jsonrpc":"2.0","id":1,"method":"initialize"}""")
        assertTrue(initResp.contains("lumacut-desktop-mcp"))

        val listResp = server.executeJsonRpc("""{"jsonrpc":"2.0","id":2,"method":"tools/list"}""")
        assertTrue(listResp.contains("brand.setWatermark"))
        assertTrue(listResp.contains("brand.insertOutro"))

        val wmResp = server.executeJsonRpc(
            """{"jsonrpc":"2.0","id":3,"method":"brand.setWatermark","params":{"platform":"INSTAGRAM","text":"@creator.studio"}}"""
        )
        assertTrue(wmResp.contains("Executed brand.setWatermark (@creator.studio)"))
        assertTrue(lastMethod == "brand.setWatermark")
        assertTrue(lastText == "@creator.studio")

        val cfg = server.claudeDesktopOneLineConfig()
        assertTrue(cfg.contains("127.0.0.1:47911/mcp"))
    }

    @Test
    fun brandedOutroRendererGeneratesValidPngForAllTemplatesAndMaterializesSfx() {
        SharedOutroTemplate.entries.forEach { tpl ->
            val res = DesktopLocalAudioTools.renderBrandedOutroPng(
                config = SharedBrandOutroConfig(
                    template = tpl,
                    channelName = "Studio Test",
                    editorName = "Edited by Test",
                    instagramHandle = "@studio.ig",
                    youtubeHandle = "@StudioYT"
                ),
                width = 1280,
                height = 720
            )
            assertTrue("Outro render failed for $tpl", res.isSuccess)
            val file = res.getOrThrow()
            assertTrue(file.exists() && file.length() > 1000L)
            val img = ImageIO.read(file)
            assertTrue(img.width == 1280 && img.height == 720)
            file.delete()
        }

        val sfxFile = DesktopLocalAudioTools.materializeSfxFile(SharedSfxSynthesizer.SfxPreset.CINEMA_WHOOSH)
        assertTrue(sfxFile.exists() && sfxFile.length() > 1000L)
    }
}
