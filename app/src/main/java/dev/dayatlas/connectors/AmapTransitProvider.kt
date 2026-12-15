package dev.dayatlas.connectors

import com.google.gson.JsonObject
import dev.dayatlas.model.*
import dev.dayatlas.services.TransitProvider
import dev.dayatlas.services.journeyRank

internal class AmapTransitProvider(private val client: AmapMcpClient) : TransitProvider {
    override fun plan(key: JourneyKey, callback: (Routing) -> Unit) {
        client.submit({ result ->
            callback(result.getOrElse { Routing.Error(it.message ?: "Routes unavailable. Try again.") })
        }) {
            fun Point.coordinate() = "$lng,$lat"
            val points = mapOf("origin" to key.from.point.coordinate(), "destination" to key.to.point.coordinate())
            val transit = runCatching {
                parseTransit(client.call("maps_direction_transit_integrated", points + mapOf(
                    "city" to amapCity(key.from.city), "cityd" to amapCity(key.to.city)
                )))
            }
            val walking = runCatching { parseWalking(client.call("maps_direction_walking", points)) }
            val routes = (transit.getOrDefault(emptyList()) + walking.getOrDefault(emptyList()))
                .distinctBy { route -> route.sections.map { listOf(it.mode, it.line, it.board, it.exit) } to route.seconds }
                .sortedWith(journeyRank)
            val partial = transit.isFailure || walking.isFailure
            when {
                routes.isNotEmpty() -> Routing.Ready(routes, partial)
                partial -> Routing.Error("Routes unavailable. Check Amap and try again.")
                else -> Routing.NoRoute
            }
        }
    }
}

internal fun parseWalking(result: JsonObject): List<Journey> =
    result.routes("paths").take(3).map { path ->
        val section = path.section(Mode.Walk)
        Journey(section.seconds, section.metres, null, listOf(section))
    }

internal fun parseTransit(result: JsonObject): List<Journey> =
    result.routes("transits").take(8).mapNotNull { option ->
        val segments = option.objects("segments").orEmpty()
        if (segments.any { it.obj("taxi")?.entrySet()?.isNotEmpty() == true }) return@mapNotNull null
        val sections = segments.flatMap { segment ->
            buildList {
                segment.obj("walking")?.takeIf { (it.number("distance") ?: 0) > 0 || it.objects("steps").orEmpty().isNotEmpty() }
                    ?.let { add(it.section(Mode.Walk)) }
                segment.obj("bus")?.objects("buslines")?.firstOrNull()?.let { line ->
                    val name = line.text("name").orEmpty()
                    val type = line.text("type").orEmpty()
                    val mode = if ("地铁" in name || "地铁" in type || "轨道交通" in name) Mode.Metro else Mode.Bus
                    add(line.section(mode).copy(
                        line = name.ifBlank { null },
                        board = line.obj("departure_stop")?.text("name"),
                        exit = line.obj("arrival_stop")?.text("name"),
                        entrance = segment.obj("entrance")?.text("name"),
                        exitGate = segment.obj("exit")?.text("name")
                    ))
                }
                segment.obj("railway")?.takeIf { it.text("name") != null || it.text("trip") != null }?.let { rail ->
                    add(rail.section(Mode.Rail).copy(
                        line = rail.text("name") ?: rail.text("trip"),
                        board = rail.obj("departure_stop")?.text("name"),
                        exit = rail.obj("arrival_stop")?.text("name")
                    ))
                }
            }
        }
        if (sections.isEmpty()) null else Journey(option.number("duration"), option.number("walking_distance"),
            option.text("cost")?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }, sections)
    }

private fun JsonObject.routes(key: String) =
    (obj("route") ?: this).objects(key) ?: error("Amap returned an invalid route response.")

private fun JsonObject.number(key: String) = text(key)?.toIntOrNull()?.takeIf { it >= 0 }

private fun JsonObject.section(mode: Mode): Section {
    val legs = objects("steps").orEmpty()
    val geometry = text("polyline")?.let(::listOf) ?: legs.mapNotNull { it.text("polyline") }
    val path = geometry.flatMap { it.split(';').mapNotNull(::amapPoint) }
    return Section(mode, number("duration"), number("distance"), path)
}
