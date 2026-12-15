package dev.dayatlas.services

import dev.dayatlas.model.*
import java.time.LocalDate

fun exampleTrip(): Trip {
    val date = LocalDate.of(2027, 4, 10)
    val bund = Place(name = "The Bund", city = "上海市", category = Category.Photography,
        location = Location(Point(121.4965, 31.2410), Shape.Circle, radius = 300),
        description = "Example area along the waterfront.")
    val garden = Place(name = "Yu Garden", city = "上海市", category = Category.Attraction,
        location = Location(Point(121.4997, 31.2320)))
    val road = Place(name = "East Nanjing Road", city = "上海市", category = Category.Shopping,
        location = Location(Point(121.4845, 31.2410), Shape.Area))
    return Trip(name = "Example · Shanghai", start = date, end = date.plusDays(1), cities = listOf("Shanghai"),
        places = listOf(bund, garden, road), example = true, days = mapOf(
            date to Day(activities = listOf(
                Activity(placeId = garden.id, timing = Timing.Fixed, start = 600, end = 660),
                Activity(placeId = bund.id, timing = Timing.Flexible, start = 780, end = 1020, duration = 60),
                Activity(placeId = road.id)
            ))
        ))
}
