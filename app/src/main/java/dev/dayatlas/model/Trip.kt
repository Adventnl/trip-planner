package dev.dayatlas.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

data class Point(val lng: Double, val lat: Double) {
    fun valid() = lng in -180.0..180.0 && lat in -85.0..85.0

    companion object {
        val Shanghai = Point(121.484, 31.233)
    }
}

enum class Category(val label: String) {
    Restaurant("Restaurant"), Attraction("Attraction"), Shopping("Shopping"),
    Photography("Photography"), Other("Other")
}

enum class Shape(val label: String) {
    Exact("Exact pin"), Area("Approximate pin"), Circle("Circle area"), Polygon("Polygon area")
}

data class Location(
    val point: Point,
    val shape: Shape = Shape.Exact,
    val radius: Int? = null,
    val vertices: List<Point> = emptyList()
)

data class Place(
    val id: String = newId(),
    val name: String,
    val city: String,
    val category: Category,
    val location: Location,
    val address: String = "",
    val description: String = "",
    val notes: String = ""
)

data class Hotel(
    val id: String = newId(),
    val name: String,
    val city: String,
    val address: String,
    val point: Point,
    val checkIn: LocalDateTime,
    val checkOut: LocalDateTime,
    val reservation: String = "",
    val notes: String = ""
)

enum class Timing(val label: String) {
    Fixed("Fixed time"), Flexible("Flexible window"), Anytime("No fixed time")
}

data class Activity(
    val id: String = newId(),
    val placeId: String,
    val title: String = "",
    val timing: Timing = Timing.Anytime,
    val start: Int? = null,
    val end: Int? = null,
    val duration: Int? = null,
    val notes: String = ""
)

enum class HotelChoice(val label: String) { Auto("Automatic"), None("No hotel"), Specific("Choose hotel") }

data class DayHotel(val choice: HotelChoice = HotelChoice.Auto, val hotelId: String? = null)

data class Day(
    val startHotel: DayHotel = DayHotel(),
    val endHotel: DayHotel = DayHotel(),
    val manualOrder: Boolean = false,
    val activities: List<Activity> = emptyList()
)

data class Trip(
    val id: String = newId(),
    val name: String,
    val start: LocalDate,
    val end: LocalDate,
    val cities: List<String>,
    val hotels: List<Hotel> = emptyList(),
    val places: List<Place> = emptyList(),
    val days: Map<LocalDate, Day> = emptyMap(),
    val example: Boolean = false
) {
    val dayCount get() = ChronoUnit.DAYS.between(start, end).toInt() + 1
    fun dates(): List<LocalDate> = List(dayCount) { start.plusDays(it.toLong()) }
    fun day(date: LocalDate) = days[date] ?: Day()
}
