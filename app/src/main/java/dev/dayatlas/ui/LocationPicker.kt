package dev.dayatlas.ui

import android.app.Activity
import android.app.AlertDialog
import android.text.InputType
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.dayatlas.map.MapHit
import dev.dayatlas.map.MapProvider
import dev.dayatlas.map.PlaceMatch
import dev.dayatlas.model.Location
import dev.dayatlas.model.Point
import dev.dayatlas.model.Shape
import java.util.Locale

internal class LocationPicker(
    private val activity: Activity,
    initial: Location?,
    private val city: String,
    private val allowArea: Boolean,
    private val map: () -> MapProvider,
    private val lookup: (String, String, (Result<List<PlaceMatch>>) -> Unit) -> Unit,
    private val redraw: () -> Unit,
    private val finish: (Location?) -> Unit
) {
    var location: Location? = initial
        private set
    private var shape = initial?.shape ?: Shape.Exact
    private var radius = initial?.radius ?: 200
    private var active = true
    private var searchGeneration = 0
    private var message: TextView? = null
    private var controls: LinearLayout? = null

    fun render(container: LinearLayout) {
        controls = container
        container.removeAllViews()
        container.addView(activity.label("Location", 26f, heading = true))
        message = activity.label("", 14f, Ink.Quiet).also(container::addView)
        val searchRow = activity.row()
        searchRow.weight(activity.action("Search places", ButtonStyle.Outlined) { search() })
        searchRow.weight(activity.action("Coordinates", ButtonStyle.Outlined) { coordinates() })
        container.addView(searchRow)
        if (allowArea) {
            val options = activity.row()
            options.weight(activity.action(shape.label, ButtonStyle.Selected) { chooseShape() })
            when (shape) {
                Shape.Circle -> options.weight(activity.action("$radius m radius") { radius() })
                Shape.Polygon -> options.weight(activity.action("Undo corner") {
                    location = location?.let {
                        val vertices = it.vertices.dropLast(1)
                        if (vertices.isEmpty()) null else it.copy(vertices = vertices, point = anchor(vertices))
                    }
                    refresh()
                })
                else -> Unit
            }
            container.addView(options)
        }
        val actions = activity.row()
        actions.weight(activity.action("Cancel", run = ::cancel))
        actions.weight(activity.action("Use location", ButtonStyle.Primary) {
            val selected = location
            if (selected == null) message?.text = "Select a point on the map."
            else if (shape == Shape.Polygon && selected.vertices.size < 3) message?.text = "Add at least three corners."
            else complete(selected)
        })
        container.addView(actions)
        updateMessage()
    }

    fun cancel() = complete(null)

    private fun complete(selected: Location?) {
        active = false
        finish(selected)
    }

    fun hit(hit: MapHit) {
        if (!hit.point.valid()) return
        val vertices = if (shape == Shape.Polygon) location?.vertices.orEmpty() + hit.point else emptyList()
        if (vertices.size > 100) {
            message?.text = "Use up to 100 corners."
            return
        }
        location = Location(if (vertices.isEmpty()) hit.point else anchor(vertices), shape,
            if (shape == Shape.Circle) radius else null, vertices)
        refresh()
    }

    private fun chooseShape() {
        AlertDialog.Builder(activity).setTitle("Location type")
            .setItems(Shape.entries.map { it.label }.toTypedArray()) { _, index ->
                val next = Shape.entries[index]
                if (next != shape) {
                    shape = next
                    location = location?.let {
                        if (next == Shape.Polygon) null
                        else Location(it.point, next, if (next == Shape.Circle) radius else null)
                    }
                    refresh()
                }
            }.show()
    }

    private fun search() {
        val form = Form(activity, "Search the map", "Search")
        val query = form.input("Place or area name")
        val searchCity = form.input("City", city)
        form.show {
            require(query.value().isNotBlank()) { "Enter a place or area name." }
            val generation = ++searchGeneration
            message?.text = "Searching…"
            lookup(query.value(), searchCity.value()) { result ->
                activity.window.decorView.post {
                    if (!active || generation != searchGeneration || activity.isDestroyed) return@post
                    result.fold({ matches ->
                        updateMessage()
                        if (matches.isEmpty()) showMessage("No matches", "Try another name or tap the map.")
                        else {
                            val rows = activity.column().apply { pad(24, 0) }
                            val scroll = ScrollView(activity).apply { addView(rows) }
                            val dialog = AlertDialog.Builder(activity).setTitle("Search results").setView(scroll)
                                .setNegativeButton("Cancel", null).create()
                            matches.forEachIndexed { index, match ->
                                if (index > 0) rows.rule()
                                rows.addView(activity.detailRow(match.name, match.address) {
                                    dialog.dismiss()
                                    map().focus(match.point)
                                    if (shape != Shape.Polygon) hit(MapHit(match.point, null))
                                })
                            }
                            dialog.show()
                        }
                    }, { showMessage("Search unavailable", it.message.orEmpty()); updateMessage() })
                }
            }
        }
    }

    private fun coordinates() {
        val form = Form(activity, if (shape == Shape.Polygon) "Add corner" else "Enter coordinates")
        val longitude = form.input("Longitude (GCJ-02)", location?.point?.lng?.toString().orEmpty(),
            type = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED)
        val latitude = form.input("Latitude (GCJ-02)", location?.point?.lat?.toString().orEmpty(),
            type = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED)
        form.show {
            val p = Point(longitude.value().replace(',', '.').toDoubleOrNull() ?: Double.NaN,
                latitude.value().replace(',', '.').toDoubleOrNull() ?: Double.NaN)
            require(p.valid()) { "Enter a valid longitude and latitude." }
            map().focus(p)
            hit(MapHit(p, null))
        }
    }

    private fun radius() {
        val form = Form(activity, "Circle radius")
        val metres = form.input("Radius in metres", radius.toString(), type = InputType.TYPE_CLASS_NUMBER)
        form.show {
            val next = metres.value().toIntOrNull()
            require(next != null && next in 10..10_000) { "Use a radius of 10–10,000 m." }
            radius = next
            location = location?.copy(radius = radius)
            refresh()
        }
    }

    private fun showMessage(title: String, detail: String) {
        AlertDialog.Builder(activity).setTitle(title).setMessage(detail).setPositiveButton("OK", null).show()
    }

    private fun refresh() { controls?.let(::render); redraw() }

    private fun updateMessage() {
        val selected = location
        message?.text = if (shape == Shape.Polygon) "${selected?.vertices?.size ?: 0} corners. Tap the map to add corners in order."
            else if (selected == null) "Tap the map or search for a location."
            else "%1$.5f, %2$.5f".format(Locale.ROOT, selected.point.lat, selected.point.lng)
    }

    private fun anchor(vertices: List<Point>) = Point(vertices.map { it.lng }.average(), vertices.map { it.lat }.average())
}
