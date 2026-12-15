package dev.dayatlas.connectors

import android.os.Handler
import android.os.Looper
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.dayatlas.BuildConfig
import dev.dayatlas.map.PlaceMatch
import dev.dayatlas.model.Point
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.Executors

internal class AmapMcpClient(private val key: String = BuildConfig.AMAP_WEB_SERVICE_KEY) {
    val configured get() = key.isNotBlank()
    private val worker = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private var protocol: String? = null
    private var session: String? = null
    private var nextId = 0

    fun search(query: String, city: String, callback: (Result<List<PlaceMatch>>) -> Unit) = submit(callback) {
        val result = call("maps_text_search", mapOf("keywords" to query, "city" to amapCity(city)))
        val hits = result.objects("pois") ?: error("Amap returned an invalid search response.")
        var failed = false
        val matches = hits.take(5).mapNotNull { hit ->
            val detail = hit.text("location")?.let { hit } ?: hit.text("id")?.let { id ->
                runCatching { call("maps_search_detail", mapOf("id" to id)) }
                    .onFailure { failed = true }.getOrNull()
            } ?: return@mapNotNull null
            val point = amapPoint(detail.text("location")) ?: return@mapNotNull null
            val name = detail.text("name") ?: hit.text("name") ?: return@mapNotNull null
            PlaceMatch(name, detail.text("address") ?: hit.text("address").orEmpty(),
                detail.text("city") ?: detail.text("cityname") ?: city, point)
        }
        if (matches.isEmpty() && failed) error("Amap couldn’t load place details. Try again.")
        matches
    }

    fun <T> submit(callback: (Result<T>) -> Unit, task: () -> T) {
        if (!configured) {
            callback(Result.failure(IllegalStateException("Add an Amap Web Service key to search and plan routes.")))
            return
        }
        worker.execute {
            val result = runCatching(task).recoverCatching {
                if (it is IllegalStateException) throw it
                error("Couldn’t reach Amap. Check your connection and try again.")
            }
            ui.post { if (!worker.isShutdown) callback(result) }
        }
    }

    fun call(tool: String, arguments: Map<String, String>): JsonObject {
        repeat(2) { attempt ->
            try {
                if (protocol == null) initialize()
                val result = exchange("tools/call", mapOf("name" to tool, "arguments" to arguments))
                    ?: error("Amap returned no result.")
                return amapToolResult(result)
            } catch (_: ExpiredSession) {
                protocol = null
                session = null
                if (attempt == 1) error("Amap disconnected. Try again.")
            }
        }
        error("Amap disconnected. Try again.")
    }

    private fun initialize() {
        val response = exchange("initialize", mapOf(
            "protocolVersion" to "2025-03-26",
            "capabilities" to emptyMap<String, Any>(),
            "clientInfo" to mapOf("name" to "day-atlas", "version" to "1.0")
        )) ?: error("Amap couldn’t start a session.")
        protocol = response.text("protocolVersion") ?: error("Amap returned an invalid session.")
        try {
            exchange("notifications/initialized", emptyMap<String, Any>(), notification = true)
        } catch (error: Exception) {
            protocol = null
            session = null
            throw error
        }
    }

    private fun exchange(method: String, params: Map<String, Any>, notification: Boolean = false): JsonObject? {
        val id = if (notification) null else ++nextId
        val body = mutableMapOf<String, Any>("jsonrpc" to "2.0", "method" to method, "params" to params)
        if (id != null) body["id"] = id
        val encoded = URLEncoder.encode(key, "UTF-8")
        val connection = URI("https://mcp.amap.com/mcp?key=$encoded").toURL().openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 8_000
            connection.readTimeout = 12_000
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json, text/event-stream")
            protocol?.let { connection.setRequestProperty("MCP-Protocol-Version", it) }
            session?.let { connection.setRequestProperty("Mcp-Session-Id", it) }
            connection.outputStream.use { it.write(TripJson.gson.toJson(body).toByteArray(Charsets.UTF_8)) }
            when (connection.responseCode) {
                404 -> if (session != null) throw ExpiredSession() else error("Amap MCP is unavailable.")
                401, 403 -> error("Amap rejected the Web Service key.")
                429 -> error("Amap request limit reached. Try again later.")
                !in 200..299 -> error("Amap MCP is unavailable. Try again.")
            }
            if (method == "initialize") session = connection.getHeaderField("Mcp-Session-Id")
            if (id == null) return null
            val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                if (connection.contentType.orEmpty().startsWith("text/event-stream")) {
                    readAmapEvent(reader, id)
                } else {
                    val buffer = CharArray(8192)
                    val json = StringBuilder()
                    while (true) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        check(json.length + count <= 2_000_000) { "Amap response was too large." }
                        json.append(buffer, 0, count)
                    }
                    JsonParser.parseString(json.toString()).asJsonObject
                }
            }
            check(response?.text("id") == id.toString()) { "Amap returned an invalid response." }
            return response?.obj("result") ?: error("Amap couldn’t complete the request.")
        } finally {
            connection.disconnect()
        }
    }

    fun close() = worker.shutdownNow()

    private class ExpiredSession : Exception()
}

internal fun amapCity(value: String) = if (value.equals("Shanghai", ignoreCase = true)) "上海市" else value

internal fun amapPoint(value: String?): Point? {
    val parts = value?.split(',', limit = 3) ?: return null
    if (parts.size != 2) return null
    return Point(parts[0].toDoubleOrNull() ?: return null, parts[1].toDoubleOrNull() ?: return null)
        .takeIf(Point::valid)
}
