package com.lumacut.desktop.automation

import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

/**
 * Embedded 100% local loopback-only (127.0.0.1) MCP & JSON-RPC 2.0 Server for LumaCut Desktop.
 * Supports `initialize`, `tools/list`, `tools/call`, and direct JSON-RPC editing commands.
 */
class DesktopMcpRpcServer(
    private val port: Int = 47890,
    private val onCommand: (method: String, params: Map<String, String>) -> Result<String>
) {
    private var server: HttpServer? = null

    val isRunning: Boolean
        get() = server != null

    fun start(): Result<Int> = runCatching {
        if (server != null) return@runCatching port
        val loopback = InetAddress.getByName("127.0.0.1")
        val http = HttpServer.create(InetSocketAddress(loopback, port), 0)
        http.createContext("/mcp") { exchange ->
            if (!exchange.requestMethod.equals("POST", ignoreCase = true)) {
                val msg = """{"jsonrpc":"2.0","error":{"code":-32600,"message":"Use POST JSON-RPC 2.0"}}"""
                val bytes = msg.toByteArray(StandardCharsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(405, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
                return@createContext
            }
            val body = exchange.requestBody.bufferedReader(StandardCharsets.UTF_8).readText()
            val responseJson = executeJsonRpc(body)
            val bytes = responseJson.toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        http.executor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "LumaCut-MCP-Loopback").apply { isDaemon = true }
        }
        http.start()
        server = http
        port
    }

    fun stop() {
        runCatching { server?.stop(0) }
        server = null
    }

    fun claudeDesktopOneLineConfig(): String =
        """{"mcpServers":{"lumacut":{"url":"http://127.0.0.1:$port/mcp"}}}"""

    fun executeJsonRpc(rawJson: String): String {
        val trimmed = rawJson.trim()
        val idToken = extractIdToken(trimmed)
        val method = extractStringField(trimmed, "method")
            ?: return """{"jsonrpc":"2.0","id":$idToken,"error":{"code":-32600,"message":"Missing method"}}"""

        return when (method) {
            "initialize" -> {
                """{"jsonrpc":"2.0","id":$idToken,"result":{"protocolVersion":"2024-11-05","serverInfo":{"name":"lumacut-desktop-mcp","version":"1.0.0"},"capabilities":{"tools":{}}}}"""
            }
            "tools/list" -> {
                val tools = listOf(
                    "timeline.status" to "Inspect active project clips, watermark, and local-only mode",
                    "timeline.split" to "Split video clip at the current playhead",
                    "timeline.addText" to "Insert a text title overlay at playhead",
                    "timeline.addShape" to "Insert a vector shape overlay at playhead",
                    "brand.setWatermark" to "Configure Instagram/YouTube/Channel/Page watermark text",
                    "brand.insertOutro" to "Render and append a branded outro at timeline end",
                    "sfx.insert" to "Synthesize and insert one of 25 offline SFX at playhead",
                    "effect.apply" to "Apply one of 60+ visual effects to selected clip",
                    "sequence.create" to "Create and switch to a new cut sequence"
                ).joinToString(",") { (name, desc) ->
                    """{"name":"$name","description":"$desc","inputSchema":{"type":"object","properties":{}}}"""
                }
                """{"jsonrpc":"2.0","id":$idToken,"result":{"tools":[$tools]}}"""
            }
            "tools/call" -> {
                val toolName = extractNestedString(trimmed, "name")
                    ?: return """{"jsonrpc":"2.0","id":$idToken,"error":{"code":-32602,"message":"Missing tools/call name"}}"""
                val params = extractStringParams(trimmed)
                dispatchToController(idToken, toolName, params, wrapMcpContent = true)
            }
            else -> {
                val params = extractStringParams(trimmed)
                dispatchToController(idToken, method, params, wrapMcpContent = false)
            }
        }
    }

    private fun dispatchToController(
        idToken: String,
        method: String,
        params: Map<String, String>,
        wrapMcpContent: Boolean
    ): String {
        return onCommand(method, params).fold(
            onSuccess = { message ->
                val esc = escapeJson(message)
                if (wrapMcpContent) {
                    """{"jsonrpc":"2.0","id":$idToken,"result":{"content":[{"type":"text","text":"$esc"}]}}"""
                } else {
                    """{"jsonrpc":"2.0","id":$idToken,"result":{"ok":true,"message":"$esc"}}"""
                }
            },
            onFailure = { err ->
                val esc = escapeJson(err.message ?: "Command failed")
                """{"jsonrpc":"2.0","id":$idToken,"error":{"code":-32000,"message":"$esc"}}"""
            }
        )
    }

    private fun extractIdToken(json: String): String {
        val m = Regex(""""id"\s*:\s*("[^"]*"|-?\d+)""").find(json)
        return m?.groupValues?.get(1) ?: "null"
    }

    private fun extractStringField(json: String, field: String): String? {
        val m = Regex(""""$field"\s*:\s*"((?:\\.|[^"\\])*)"""").find(json)
        return m?.groupValues?.get(1)?.replace("\\\"", "\"")?.replace("\\\\", "\\")
    }

    private fun extractNestedString(json: String, field: String): String? = extractStringField(json, field)

    private fun extractStringParams(json: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val pairRegex = Regex(""""([A-Za-z0-9_]+)"\s*:\s*"((?:\\.|[^"\\])*)"""")
        pairRegex.findAll(json).forEach { m ->
            val k = m.groupValues[1]
            if (k != "jsonrpc" && k != "method" && k != "id" && k != "name") {
                map[k] = m.groupValues[2].replace("\\\"", "\"").replace("\\\\", "\\")
            }
        }
        return map
    }

    private fun escapeJson(raw: String): String =
        raw.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
}
