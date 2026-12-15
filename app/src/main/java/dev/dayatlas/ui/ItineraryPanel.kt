package dev.dayatlas.ui

import android.content.Context
import android.widget.LinearLayout
import dev.dayatlas.model.*
import dev.dayatlas.services.Leg
import dev.dayatlas.services.Scheduled
import dev.dayatlas.services.Timeline
import java.time.LocalDate

internal class ItineraryPanel(private val context: Context, private val actions: Actions) {
    private val legRows = mutableMapOf<JourneyKey, MutableList<LegRow>>()

    interface Actions {
        fun chooseDate()
        fun stepDay(offset: Long)
        fun hotelOptions()
        fun addActivity()
        fun editActivity(activity: Activity)
        fun activityOptions(activity: Activity)
        fun sortByTime()
        fun journey(leg: Leg)
    }

    fun show(content: LinearLayout, trip: Trip, date: LocalDate, timeline: Timeline, routing: (JourneyKey) -> Routing?) {
        legRows.clear()
        with(content) {
            val dayPicker = context.row()
            dayPicker.addView(context.action("‹", ButtonStyle.Outlined) { actions.stepDay(-1) }.apply {
                contentDescription = "Previous day"; isEnabled = date > trip.start; textSize = 21f
            })
            dayPicker.weight(context.action(dateText(date)) { actions.chooseDate() }.apply {
                contentDescription = "Choose day, ${dateText(date)}"
            })
            dayPicker.addView(context.action("›", ButtonStyle.Outlined) { actions.stepDay(1) }.apply {
                contentDescription = "Next day"; isEnabled = date < trip.end; textSize = 21f
            })
            addView(context.label("Itinerary", 34f, heading = true))
            space(12)
            addView(dayPicker)
            val dayNumber = trip.dates().indexOf(date) + 1
            val summary = "Day $dayNumber of ${trip.dayCount}  /  ${countActivities(timeline.activities.size)}"
            space(8)
            addView(context.label(summary, 14f, Ink.Quiet))
            space(8)
            val options = context.row()
            options.weight(context.action("Day hotels") { actions.hotelOptions() })
            options.weight(context.action("Add activity", ButtonStyle.Primary) { actions.addActivity() })
            addView(options)
            if (trip.day(date).manualOrder) addView(context.action("Sort by time") { actions.sortByTime() })
            space(12)
            timeline.startHotel?.let { hotelStop(this, "Start at ${it.name}") }
            if (timeline.activities.isEmpty()) {
                addView(context.label("No activities scheduled", 19f, strong = true))
                space(4)
                addView(context.label("Add a place and choose a time or leave it open.", 14f, Ink.Quiet))
                timeline.legAt(0)?.let { leg(this, it, routing(it.key)) }
            } else {
                val conflicts = timeline.conflicts()
                timeline.activities.forEachIndexed { index, item ->
                    timeline.legAt(index)?.let { leg(this, it, routing(it.key)) }
                    activity(this, item, item.activity.id in conflicts)
                    space(8)
                }
                timeline.legAt(timeline.activities.size)?.let { leg(this, it, routing(it.key)) }
            }
            timeline.endHotel?.let { hotelStop(this, "End at ${it.name}") }
        }
    }

    private fun activity(content: LinearLayout, item: Scheduled, conflict: Boolean) {
        val task = item.activity
        val block = context.column().apply {
            pad(14, 12)
            val schedule = when (task.timing) {
                Timing.Anytime -> "Any time"
                Timing.Fixed -> task.start?.let(::timeText).orEmpty() + (item.finish?.let { "–${timeText(it)}" } ?: "")
                Timing.Flexible -> "${timeText(requireNotNull(task.start))}–${timeText(requireNotNull(task.end))} flexible"
            }
            addView(context.label(schedule, 14f, Ink.Quiet, strong = true))
            addView(context.label(item.title, 18f, strong = true))
            val duration = task.duration ?: if (task.timing == Timing.Fixed && task.end != null && task.start != null)
                task.end - task.start else null
            val description = listOfNotNull(
                item.place.category.label,
                "Approximate".takeIf { item.place.location.shape != Shape.Exact },
                duration?.let { "$it min" }
            )
            addView(context.label(description.joinToString("  /  "), 13f, Ink.Quiet))
            if (task.notes.isNotBlank()) addView(context.label(task.notes, 14f, Ink.Quiet))
            if (conflict) addView(context.label("Time overlaps another activity", 13f, Ink.Alert, strong = true))
            isFocusable = true
            setOnClickListener { actions.editActivity(task) }
        }
        val row = context.row().apply {
            background = context.surface(Ink.Paper)
            weight(block)
            addView(context.action("⋯") { actions.activityOptions(task) }.apply {
                textSize = 23f; contentDescription = "Options for ${item.title}"
            })
        }
        content.addView(row, -1, -2)
    }

    private fun hotelStop(content: LinearLayout, name: String) {
        content.addView(context.label(name, 14f, Ink.Dark, strong = true).apply { pad(0, 8) })
    }

    fun update(key: JourneyKey, route: Routing?) {
        legRows[key]?.forEach { it.show(route) }
    }

    private fun leg(content: LinearLayout, leg: Leg, route: Routing?) {
        val row = LegRow(leg)
        row.button?.let { content.addView(it, -1, -2) }
        content.addView(row.warning, -1, -2)
        legRows.getOrPut(leg.key, ::mutableListOf).add(row)
        row.show(route)
    }

    private inner class LegRow(private val leg: Leg) {
        val button = if (leg.key.from.point != leg.key.to.point)
            context.action("Journey details", ButtonStyle.Selected) { actions.journey(leg) } else null
        val warning = context.label("", 13f, Ink.Alert, strong = true).apply { pad(2, 6) }

        fun show(route: Routing?) {
            button?.let {
                val status = when (route) {
                    is Routing.Ready -> route.routes.first().let { option ->
                        val time = option.seconds?.let { seconds -> "  /  ≈ ${minutes(seconds)} min" }.orEmpty()
                        option.method + time
                    }
                    Routing.Unavailable -> "Journey details"
                    Routing.NoRoute -> "No route found"
                    is Routing.Error -> "Journey unavailable"
                    else -> "Planning journey"
                }
                it.text = status
                it.contentDescription = "$status from ${leg.key.from.name} to ${leg.key.to.name}"
            }
            val text = leg.warning(route)
            warning.text = text
            warning.visibility = if (text == null) android.view.View.GONE else android.view.View.VISIBLE
        }
    }
}

internal fun minutes(seconds: Int): Int = ((seconds.toLong() + 59) / 60).toInt()
internal fun countActivities(count: Int): String = if (count == 1) "1 activity" else "$count activities"
