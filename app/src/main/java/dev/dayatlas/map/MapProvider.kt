package dev.dayatlas.map

import android.view.View
import dev.dayatlas.model.Location
import dev.dayatlas.model.Point
import dev.dayatlas.model.Section

data class Pin(val id: String, val name: String, val location: Location, val hotel: Boolean = false)
data class MapScene(
    val pins: List<Pin> = emptyList(),
    val routes: List<Section> = emptyList(),
    val draft: Location? = null,
    val selected: String? = null,
    val editing: Boolean = false
)
data class PlaceMatch(val name: String, val address: String, val city: String, val point: Point)
data class MapHit(val point: Point, val pinId: String?)

interface MapProvider {
    val view: View
    fun show(scene: MapScene)
    fun focus(point: Point)
    fun fit(points: List<Point>)
    fun zoom(inward: Boolean)
}
