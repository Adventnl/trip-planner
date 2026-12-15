package dev.dayatlas.ui

import android.content.Context
import android.view.Gravity
import android.widget.ImageView
import dev.dayatlas.R
import android.widget.LinearLayout
import dev.dayatlas.model.*
import dev.dayatlas.services.Timeline
import java.time.LocalDate

internal class LibraryPanels(private val context: Context) {
    fun library(panel: LinearLayout, trips: List<Trip>, open: (Trip) -> Unit,
        create: () -> Unit, example: () -> Unit, import: () -> Unit) = with(panel) {
        val intro = context.column().apply {
            pad(24, 32)
            gravity = Gravity.CENTER_HORIZONTAL
            addView(context.label("Your trips", 40f, heading = true))
            space(20)
            val actions = context.row()
            actions.addView(context.action("Create trip", ButtonStyle.Primary, create))
            actions.addView(context.action("Import JSON", run = import))
            addView(actions)
        }
        val exampleTile = context.column().apply {
            setBackgroundColor(Ink.Tile)
            addView(ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageResource(R.drawable.shanghai_cover)
                importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, -1, context.dp(if (context.resources.configuration.screenWidthDp >= 720) 320 else 224))
            addView(context.column().apply {
                pad(24, 28)
                gravity = Gravity.CENTER_HORIZONTAL
                addView(context.label("Shanghai", 34f, Ink.White, heading = true))
                space(12)
                addView(context.action("Open example", ButtonStyle.OnDark, example))
            }, -1, -2)
        }
        addView(intro, -1, -2)
        if (trips.isNotEmpty()) {
            addView(context.column().apply {
                setBackgroundColor(Ink.Paper)
                pad(24, 12)
                for (trip in trips) {
                    addView(context.detailRow(trip.name, "${dateText(trip.start)} – ${dateText(trip.end)}") { open(trip) })
                    if (trip != trips.last()) rule()
                }
            }, -1, -2)
        }
        addView(exampleTile, -1, -2)
    }

    fun overview(panel: LinearLayout, trip: Trip, open: (LocalDate) -> Unit, edit: () -> Unit,
        export: () -> Unit, remove: () -> Unit) = with(panel) {
        addView(context.label(trip.name, 32f, heading = true))
        space(4)
        addView(context.label("${trip.start} to ${trip.end}", 15f, Ink.Quiet))
        addView(context.label(trip.cities.joinToString(", "), 15f, Ink.Quiet))
        space(10)
        addView(context.label(countActivities(trip.days.values.sumOf { it.activities.size }), 14f, Ink.Quiet))
        val row = context.row()
        row.weight(context.action("Edit trip", ButtonStyle.Outlined, edit))
        row.weight(context.action("Export JSON", run = export))
        addView(row)
        if (trip.hotels.isNotEmpty()) {
            space(12)
            addView(context.label("Accommodation", 20f, heading = true))
            for (hotel in trip.hotels.sortedBy { it.checkIn }) {
                addView(context.label("${hotel.name}\n${hotel.checkIn.toLocalDate()} to ${hotel.checkOut.toLocalDate()}", 14f, Ink.Quiet)
                    .apply { pad(0, 6) })
            }
        }
        space(12)
        addView(context.label("Daily schedules", 22f, heading = true))
        space(4)
        val placeNames = trip.places.associate { it.id to it.name }
        trip.dates().forEach { date ->
            val day = trip.day(date)
            val ordered = Timeline.ordered(day)
            val names = ordered.take(3).map { it.title.ifBlank { placeNames[it.placeId].orEmpty() } }
            val summary = if (names.isEmpty()) "No activities" else {
                val remaining = (ordered.size - names.size).takeIf { it > 0 }?.let { " +$it" }.orEmpty()
                names.joinToString(", ") + remaining
            }
            addView(context.detailRow(dateText(date), summary) { open(date) })
            rule()
        }
        addView(context.action("Delete trip", ButtonStyle.Danger, remove))
    }

    fun places(panel: LinearLayout, trip: Trip, add: () -> Unit, open: (Place) -> Unit) = with(panel) {
        heading(this, "Places", "Add place", add)
        if (trip.places.isEmpty()) addView(context.label("No saved places", 15f, Ink.Quiet))
        trip.places.forEach { place ->
            addView(context.detailRow(place.name, "${place.category.label}  /  ${place.location.shape.label}  /  ${place.city}") { open(place) })
            rule()
        }
    }

    fun hotels(panel: LinearLayout, trip: Trip, add: () -> Unit, open: (Hotel) -> Unit) = with(panel) {
        heading(this, "Hotels", "Add hotel", add)
        if (trip.hotels.isEmpty()) addView(context.label("No stays added", 15f, Ink.Quiet))
        trip.hotels.sortedBy { it.checkIn }.forEach { hotel ->
            addView(context.detailRow(hotel.name, "${hotel.checkIn.toLocalDate()} to ${hotel.checkOut.toLocalDate()}\n${hotel.address}") { open(hotel) })
            rule()
        }
    }

    private fun heading(panel: LinearLayout, title: String, button: String, add: () -> Unit) {
        val row = context.row()
        row.weight(context.label(title, 32f, heading = true))
        row.addView(context.action(button, ButtonStyle.Primary, add))
        panel.addView(row)
        panel.space(12)
    }

}
