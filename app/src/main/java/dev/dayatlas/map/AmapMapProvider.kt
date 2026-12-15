package dev.dayatlas.map

import com.google.gson.JsonPrimitive
import dev.dayatlas.connectors.AmapConnection
import dev.dayatlas.connectors.TripJson
import dev.dayatlas.model.Point

internal class AmapMapProvider(private val connection: AmapConnection) : MapProvider {
    override val view get() = connection.view
    override fun show(scene: MapScene) = connection.send("render", TripJson.gson.toJsonTree(scene))
    override fun focus(point: Point) = connection.send("focus", TripJson.gson.toJsonTree(point))
    override fun fit(points: List<Point>) {
        if (points.isEmpty()) return
        val bounds = listOf(
            Point(points.minOf { it.lng }, points.minOf { it.lat }),
            Point(points.maxOf { it.lng }, points.maxOf { it.lat })
        )
        if (bounds[0] == bounds[1]) focus(bounds[0]) else connection.send("fit", TripJson.gson.toJsonTree(bounds))
    }

    override fun zoom(inward: Boolean) = connection.send("zoom", JsonPrimitive(inward))

}
