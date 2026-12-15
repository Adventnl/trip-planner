package dev.dayatlas.connectors

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.BufferedReader

internal fun JsonObject.text(key: String) =
    get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf(String::isNotBlank)

internal fun JsonObject.obj(key: String) =
    get(key)?.takeIf { it.isJsonObject }?.asJsonObject

internal fun JsonObject.objects(key: String): List<JsonObject>? =
    get(key)?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { it.takeIf { item -> item.isJsonObject }?.asJsonObject }

internal fun amapToolResult(result: JsonObject): JsonObject {
    check(result.text("isError") != "true") { "Amap rejected the request. Check the key and quota." }
    result.obj("structuredContent")?.let { return it }
    return result.objects("content").orEmpty().firstNotNullOfOrNull { item ->
        if (item.text("type") == "text") item.text("text")?.let { text ->
            runCatching { JsonParser.parseString(text).asJsonObject }.getOrNull()
        } else null
    } ?: error("Amap returned an invalid tool response.")
}

internal fun readAmapEvent(reader: BufferedReader, id: Int): JsonObject? {
    var size = 0L
    val data = StringBuilder()
    while (true) {
        val line = reader.readLine()
        if (line == null || line.isEmpty()) {
            val event = runCatching { JsonParser.parseString(data.toString()).asJsonObject }.getOrNull()
            if (event?.text("id") == id.toString()) return event
            if (line == null) return null
            data.clear()
        } else {
            size += line.length
            check(size <= 2_000_000) { "Amap response was too large." }
            if (line.startsWith("data:")) data.appendLine(line.removePrefix("data:").removePrefix(" "))
        }
    }
}
