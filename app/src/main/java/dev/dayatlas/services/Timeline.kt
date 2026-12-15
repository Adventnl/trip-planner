package dev.dayatlas.services

import dev.dayatlas.model.*
import java.time.LocalDate

data class Scheduled(val activity: Activity, val place: Place) {
    val title get() = activity.title.ifBlank { place.name }
    val stop get() = Stop(place.name, place.city, place.location.point)
    val finish get() = activity.start?.let { start -> activity.end ?: activity.duration?.let { start + it } }
}

data class Leg(val key: JourneyKey, val before: Scheduled?, val after: Scheduled?) {
    fun warning(routing: Routing?): String? {
        val first = before ?: return null
        val second = after ?: return null
        if (first.activity.timing == Timing.Anytime || second.activity.timing == Timing.Anytime) return null
        val departure = if (first.activity.timing == Timing.Fixed) first.finish
            else first.activity.start?.let { it + (first.activity.duration ?: 0) }
        val arrival = if (second.activity.timing == Timing.Fixed) second.activity.start
            else second.activity.end?.let { it - (second.activity.duration ?: 0) }
        val gap = (arrival ?: return null) - (departure ?: return null)
        if (gap < 0) return "Activities overlap or are out of order"
        val routes = (routing as? Routing.Ready)?.routes ?: return null
        val fastest = routes.map { it.seconds ?: return null }.minOrNull() ?: return null
        return if (key.from.point != key.to.point && fastest > gap * 60) "Travel may take longer than this gap" else null
    }
}

class Timeline(trip: Trip, date: LocalDate) {
    private val day = trip.day(date)
    private val places = trip.places.associateBy { it.id }
    val activities = ordered(day).map { Scheduled(it, places.getValue(it.placeId)) }
    val startHotel = hotel(trip, date, day.startHotel, true)
    val endHotel = hotel(trip, date, day.endHotel, false)

    fun legAt(index: Int): Leg? {
        val before = activities.getOrNull(index - 1)
        val after = activities.getOrNull(index)
        val from = before?.stop ?: startHotel?.let { Stop(it.name, it.city, it.point) } ?: return null
        val to = after?.stop ?: endHotel?.let { Stop(it.name, it.city, it.point) } ?: return null
        return Leg(JourneyKey(from, to), before, after)
    }

    fun legs() = (0..activities.size).mapNotNull { legAt(it) }

    fun conflicts(): Set<String> {
        val fixed = activities.filter { it.activity.timing == Timing.Fixed }
            .sortedBy { it.activity.start }
        var latest: Scheduled? = null
        val overlapping = mutableSetOf<String>()
        for (item in fixed) {
            val previous = latest
            if (previous != null && (previous.finish ?: 0) > (item.activity.start ?: 0)) {
                overlapping += previous.activity.id
                overlapping += item.activity.id
            }
            if ((item.finish ?: 0) > (previous?.finish ?: 0)) latest = item
        }
        return overlapping
    }

    companion object {
        fun ordered(day: Day) = if (day.manualOrder) day.activities
            else day.activities.sortedBy { it.start ?: Int.MAX_VALUE }

        private fun hotel(trip: Trip, date: LocalDate, selection: DayHotel, start: Boolean): Hotel? {
            val available = trip.hotels.filter { date >= it.checkIn.toLocalDate() && date <= it.checkOut.toLocalDate() }
            return when (selection.choice) {
                HotelChoice.None -> null
                HotelChoice.Specific -> available.find { it.id == selection.hotelId }
                HotelChoice.Auto -> {
                    val eligible = available.filter {
                        if (start) it.checkIn.toLocalDate() < date else it.checkOut.toLocalDate() > date
                    }.ifEmpty { available }
                    eligible.maxByOrNull { it.checkIn }
                }
            }
        }
    }
}
