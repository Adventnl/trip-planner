package dev.dayatlas

import dev.dayatlas.connectors.TripJson
import dev.dayatlas.model.*
import dev.dayatlas.services.*
import java.io.ByteArrayInputStream
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PlannerTest {
    private val firstDate = LocalDate.of(2027, 3, 9)
    private val secondDate = firstDate.plusDays(1)
    private val first = Place(name = "First", city = "上海市", category = Category.Attraction, location = Location(Point.Shanghai))
    private val next = Place(name = "Second", city = "上海市", category = Category.Photography,
        location = Location(Point(121.49, 31.24), Shape.Circle, 200))
    private val firstHotel = Hotel(name = "Hotel A", city = "上海市", address = "Test address A", point = Point.Shanghai,
        checkIn = firstDate.atTime(15, 0), checkOut = secondDate.atTime(10, 0))
    private val secondHotel = Hotel(name = "Hotel B", city = "上海市", address = "Test address B", point = next.location.point,
        checkIn = secondDate.atTime(15, 0), checkOut = secondDate.plusDays(1).atTime(10, 0))
    private val visit = Activity(placeId = first.id, timing = Timing.Fixed, start = 600, end = 660)
    private val photo = Activity(placeId = next.id, timing = Timing.Flexible, start = 680, end = 710, duration = 20)
    private val trip = Trip(name = "Trip", start = firstDate, end = secondDate.plusDays(1), cities = listOf("Shanghai"),
        places = listOf(first, next), hotels = listOf(firstHotel, secondHotel),
        days = mapOf(secondDate to Day(activities = listOf(photo, visit))))

    @Test fun staysAnchorHotelChangeDayAndActivityOrder() {
        val timeline = Timeline(trip, secondDate)
        assertEquals(firstHotel, timeline.startHotel)
        assertEquals(secondHotel, timeline.endHotel)
        assertEquals(listOf(visit, photo), timeline.activities.map { it.activity })
        assertEquals(listOf("Hotel A", "First", "Second"), timeline.legs().map { it.key.from.name })
        assertEquals(listOf("First", "Second", "Hotel B"), timeline.legs().map { it.key.to.name })
        assertEquals(listOf(photo, visit), Timeline.ordered(trip.day(secondDate).copy(manualOrder = true)))
    }

    @Test fun detectsShortGapAndUsesFastestRoute() {
        val leg = requireNotNull(Timeline(trip, secondDate).legAt(1))
        fun route(time: Int) = Journey(time, 0, null, emptyList())
        assertNull(leg.warning(Routing.Unavailable))
        assertNotNull(leg.warning(Routing.Ready(listOf(route(1801)))))
        assertNull(leg.warning(Routing.Ready(listOf(route(9000), route(1800)))))
    }

    @Test fun detectsFixedOverlapsEvenWithAnUnscheduledStop() {
        val overlap = photo.copy(timing = Timing.Fixed, start = 620, end = 640)
        val free = Activity(placeId = next.id)
        val mixed = trip.copy(days = mapOf(secondDate to Day(manualOrder = true, activities = listOf(visit, free, overlap))))
        assertEquals(setOf(visit.id, overlap.id), Timeline(mixed, secondDate).conflicts())
    }

    @Test fun validatesTimeWindowsReferencesAndCrossedPolygons() {
        assertThrows(IllegalArgumentException::class.java) { validateActivity(photo.copy(duration = 31)) }
        assertThrows(IllegalArgumentException::class.java) { validateTrip(trip.copy(places = listOf(first))) }
        val points = listOf(Point(121.48, 31.24), Point(121.49, 31.25), Point(121.48, 31.25), Point(121.49, 31.24))
        assertThrows(IllegalArgumentException::class.java) {
            validateTrip(trip.copy(places = listOf(first, next.copy(location = Location(points[0], Shape.Polygon, vertices = points)))))
        }
        val area = next.copy(location = Location(points[0], Shape.Polygon, vertices = listOf(points[0], points[2], points[1], points[3])))
        validateTrip(trip.copy(places = listOf(first, area)))
    }

    @Test fun removingPlacesAndHotelsMaintainsDayReferences() {
        val assigned = trip.copy(days = trip.days + (secondDate to trip.day(secondDate).copy(
            startHotel = DayHotel(HotelChoice.Specific, firstHotel.id))))
        val withoutHotel = TripChanges.removeHotel(assigned, firstHotel.id)
        assertEquals(DayHotel(), withoutHotel.day(secondDate).startHotel)
        val withoutPlaces = TripChanges.removePlace(TripChanges.removePlace(withoutHotel, first.id), next.id)
        assertTrue(withoutPlaces.days.isEmpty())
        validateTrip(withoutPlaces)
    }

    @Test fun jsonRoundTripAndMalformedFile() {
        assertEquals(trip, TripJson.decodeTrip(TripJson.encodeTrip(trip)))
        assertEquals(listOf(trip), TripJson.decodeLibrary(TripJson.encodeLibrary(listOf(trip))))
        assertThrows(IllegalArgumentException::class.java) { TripJson.decodeTrip("""{"version":1,"trip":{}}""") }
        assertThrows(IllegalArgumentException::class.java) { TripJson.decodeTrip(TripJson.encodeTrip(trip).replace("\"version\":1", "\"version\":99")) }
        assertThrows(IllegalArgumentException::class.java) {
            TripJson.read(ByteArrayInputStream(ByteArray(TripJson.MAX_BYTES + 1)))
        }
    }

    @Test fun ignoresStaleRoutingResponseAndAllowsRetry() {
        val planner = JourneyPlanner {}
        val leg = requireNotNull(Timeline(trip, secondDate).legAt(1))
        val pending = mutableListOf<(Routing) -> Unit>()
        val provider = object : TransitProvider {
            override fun plan(key: JourneyKey, callback: (Routing) -> Unit) { pending.add(callback) }
        }
        planner.connect(provider)
        planner.plan(listOf(leg, leg))
        assertEquals(1, pending.size)
        planner.connect(provider)
        pending[0](Routing.Error("stale"))
        assertEquals(Routing.Loading, planner[leg.key])
        pending[1](Routing.Error("recent"))
        assertEquals(Routing.Error("recent"), planner[leg.key])
        planner.retry(leg.key)
        pending[2](Routing.NoRoute)
        assertEquals(Routing.NoRoute, planner[leg.key])
    }
}
