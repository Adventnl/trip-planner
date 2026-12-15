package dev.dayatlas

import com.google.gson.JsonParser
import dev.dayatlas.connectors.*
import dev.dayatlas.model.Mode
import org.junit.Assert.*
import org.junit.Test

class AmapMcpTest {
    @Test
    fun readsMatchingEventAndUnwrapsToolContent() {
        val events = """
            : keepalive
            data: {"jsonrpc":"2.0","method":"notifications/message"}

            data: {"jsonrpc":"2.0","id":8,"result":{"content":[{"type":"text","text":"{\"pois\":[]}"}]}}

        """.trimIndent()
        val response = requireNotNull(readAmapEvent(events.reader().buffered(), 8))
        assertTrue(amapToolResult(requireNotNull(response.obj("result"))).objects("pois").orEmpty().isEmpty())
    }

    @Test(expected = IllegalStateException::class)
    fun toolErrorsStayErrors() {
        amapToolResult(json("""{"isError":true,"content":[{"type":"text","text":"INVALID_USER_KEY"}]}"""))
    }

    @Test
    fun transitPreservesMetroStopsAndLeavesUnreportedFieldsUnknown() {
        val routes = parseTransit(json("""
            {"transits":[{"duration":"600","walking_distance":"120","segments":[
              {"walking":{"distance":"120","duration":"90"},"bus":{"buslines":[{"name":"地铁2号线",
              "departure_stop":{"name":"A"},"arrival_stop":{"name":"B"}}]}},
              {"walking":{"distance":"0"}}
            ]},{"segments":[{"taxi":{"distance":"200"}}]}]}
        """))
        val route = routes.single()
        assertEquals(listOf(Mode.Walk, Mode.Metro), route.sections.map { it.mode })
        assertEquals("A", route.sections[1].board)
        assertEquals("B", route.sections[1].exit)
        assertTrue(route.sections[1].path.isEmpty())
        assertNull(route.fare)
    }

    @Test
    fun walkingUsesOnlyProviderGeometry() {
        val route = parseWalking(json("""
            {"route":{"paths":[{"distance":"200","steps":[{"polyline":"121.48,31.23;121.49,31.24"}]}]}}
        """)).single()
        assertEquals(Integer.valueOf(200), route.walkingMetres)
        assertNull(route.seconds)
        assertEquals(2, route.sections.single().path.size)
        assertNull(amapPoint("121.48,NaN"))
    }

    private fun json(text: String) = JsonParser.parseString(text).asJsonObject
}
