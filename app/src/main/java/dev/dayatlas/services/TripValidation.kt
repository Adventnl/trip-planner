package dev.dayatlas.services

import dev.dayatlas.model.*

private const val MAX_TRIP_DAYS = 366

fun validateTrip(trip: Trip) {
    require(trip.id.isNotBlank() && trip.name.isNotBlank()) { "Enter a trip name." }
    require(java.time.temporal.ChronoUnit.DAYS.between(trip.start, trip.end) in 0L until MAX_TRIP_DAYS.toLong()) { "Choose a date range of up to 366 days." }
    require(trip.cities.isNotEmpty() && trip.cities.all { it.isNotBlank() }) { "Enter at least one destination city." }
    require(trip.hotels.size <= 500 && trip.places.size <= 1500) { "This trip has too many saved locations." }
    val places = trip.places.associateBy { it.id }
    val hotels = trip.hotels.associateBy { it.id }
    require(places.size == trip.places.size && hotels.size == trip.hotels.size) { "The trip contains duplicate locations." }
    for (place in trip.places) {
        val loc = place.location
        require(place.id.isNotBlank() && place.name.isNotBlank() && place.city.isNotBlank()) { "Enter a place name and city." }
        require(loc.point.valid()) { "Select a valid map location." }
        requireValues(place.category, place.address, place.description, place.notes)
        when (loc.shape) {
            Shape.Exact, Shape.Area -> require(loc.radius == null && loc.vertices.isEmpty()) { "Invalid pin." }
            Shape.Circle -> require(loc.radius in 10..10_000 && loc.vertices.isEmpty()) { "Use a radius of 10–10,000 m." }
            Shape.Polygon -> require(loc.radius == null && loc.vertices.size in 3..100 &&
                loc.vertices.toSet().size == loc.vertices.size && loc.vertices.all(Point::valid) &&
                polygonArea(loc.vertices) > 1e-12 && !polygonCrosses(loc.vertices)) {
                "Draw a boundary with 3–100 distinct corners and no crossed edges."
            }
        }
    }
    for (hotel in trip.hotels) {
        require(hotel.id.isNotBlank() && hotel.name.isNotBlank() && hotel.city.isNotBlank() &&
            hotel.address.isNotBlank() && hotel.point.valid()) { "Enter the hotel name, city, address and map location." }
        requireValues(hotel.reservation, hotel.notes)
        require(hotel.checkOut > hotel.checkIn) { "Check-out must be after check-in." }
        require(hotel.checkIn.toLocalDate() <= trip.end && hotel.checkOut.toLocalDate() >= trip.start) {
            "The stay must overlap the trip dates."
        }
    }
    val activityIds = mutableSetOf<String>()
    for ((date, day) in trip.days) {
        require(date in trip.start..trip.end) { "A saved schedule falls outside the trip dates." }
        for (choice in listOf(day.startHotel, day.endHotel)) {
            requireValues(choice.choice)
            if (choice.choice == HotelChoice.Specific) {
                val hotel = hotels[choice.hotelId]
                require(hotel != null && date in hotel.checkIn.toLocalDate()..hotel.checkOut.toLocalDate()) {
                    "A day is assigned to a hotel outside its stay. Update the day's hotels first."
                }
            } else require(choice.hotelId == null) { "Invalid hotel reference." }
        }
        require(day.activities.size <= 100) { "A day can hold up to 100 activities." }
        for (activity in day.activities) {
            require(activity.id.isNotBlank() && activityIds.add(activity.id) && activity.placeId in places) {
                "An activity has a duplicate ID or a missing place."
            }
            validateActivity(activity)
        }
    }
}

fun validateActivity(activity: Activity) {
    requireValues(activity.title, activity.notes, activity.timing)
    val (start, end, duration) = listOf(activity.start, activity.end, activity.duration)
    require(duration == null || duration in 1..1440) { "Enter a duration between 1 and 1440 minutes." }
    when (activity.timing) {
        Timing.Anytime -> require(start == null && end == null) { "Clear the start and end times." }
        Timing.Fixed -> {
            require(start != null && start in 0..1439 && (end == null || end in (start + 1)..1440) &&
                (duration == null || start + duration <= 1440)) { "Enter a start time and end after the start." }
            require(end == null || duration == null || end - start == duration) { "Duration must match the start and end times." }
        }
        Timing.Flexible -> {
            require(start != null && start in 0..1439 && end != null && end in (start + 1)..1440) {
                "Enter the earliest start and latest finish."
            }
            require(duration == null || duration <= end - start) { "The duration must fit in the time window." }
        }
    }
}

private fun requireValues(vararg values: Any?) {
    require(values.none { it == null }) { "A saved field is missing or invalid." }
}

private fun polygonArea(vertices: List<Point>): Double = kotlin.math.abs(vertices.indices.sumOf { index ->
    val origin = vertices.first()
    val a = vertices[index]
    val b = vertices[(index + 1) % vertices.size]
    (a.lng - origin.lng) * (b.lat - origin.lat) - (a.lat - origin.lat) * (b.lng - origin.lng)
})

private fun polygonCrosses(vertices: List<Point>): Boolean {
    fun side(a: Point, b: Point, c: Point) = (b.lng - a.lng) * (c.lat - a.lat) - (b.lat - a.lat) * (c.lng - a.lng)
    return vertices.indices.any { i ->
        val a = vertices[i]
        val b = vertices[(i + 1) % vertices.size]
        (i + 2 until vertices.size).any edge@{ j ->
            if (i == 0 && j == vertices.lastIndex) return@edge false
            val c = vertices[j]
            val d = vertices[(j + 1) % vertices.size]
            val boundsOverlap =
                maxOf(minOf(a.lng, b.lng), minOf(c.lng, d.lng)) <= minOf(maxOf(a.lng, b.lng), maxOf(c.lng, d.lng)) &&
                maxOf(minOf(a.lat, b.lat), minOf(c.lat, d.lat)) <= minOf(maxOf(a.lat, b.lat), maxOf(c.lat, d.lat))
            boundsOverlap && side(a, b, c) * side(a, b, d) <= 0 && side(c, d, a) * side(c, d, b) <= 0
        }
    }
}
