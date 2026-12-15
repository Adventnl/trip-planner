package dev.dayatlas.services

import dev.dayatlas.model.*
import java.time.LocalDate

internal object TripChanges {
    fun savePlace(trip: Trip, place: Place) = trip.copy(places = trip.places.replace(place, Place::id))

    fun removePlace(trip: Trip, id: String) = trip.copy(
        places = trip.places.filterNot { it.id == id },
        days = trip.days.mapValues { (_, day) ->
            day.copy(activities = day.activities.filterNot { it.placeId == id })
        }.filterValues { it != Day() }
    )

    fun saveHotel(trip: Trip, hotel: Hotel) = trip.copy(hotels = trip.hotels.replace(hotel, Hotel::id))

    fun removeHotel(trip: Trip, id: String): Trip {
        fun fallback(selection: DayHotel) = if (selection.hotelId == id) DayHotel() else selection
        return trip.copy(
            hotels = trip.hotels.filterNot { it.id == id },
            days = trip.days.mapValues { (_, day) ->
                day.copy(startHotel = fallback(day.startHotel), endHotel = fallback(day.endHotel))
            }.filterValues { it != Day() }
        )
    }

    fun updateDay(trip: Trip, date: LocalDate, edit: (Day) -> Day): Trip {
        val next = edit(trip.day(date))
        return trip.copy(days = if (next == Day()) trip.days - date else trip.days + (date to next))
    }

    fun saveActivity(day: Day, activity: Activity) = day.copy(activities = day.activities.replace(activity, Activity::id))

    fun move(day: Day, from: Int, to: Int): Day {
        val items = Timeline.ordered(day).toMutableList()
        items.add(to, items.removeAt(from))
        return day.copy(activities = items.toList(), manualOrder = true)
    }

    private fun <T> List<T>.replace(item: T, id: (T) -> String): List<T> =
        if (any { id(it) == id(item) }) map { if (id(it) == id(item)) item else it } else this + item
}
