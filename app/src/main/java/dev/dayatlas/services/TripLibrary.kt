package dev.dayatlas.services

import dev.dayatlas.connectors.TripStore
import dev.dayatlas.model.Trip
import dev.dayatlas.model.newId

class TripLibrary(private val store: TripStore) {
    var trips: List<Trip> = emptyList()
        private set
    var readable: Boolean = false
        private set

    fun load() {
        trips = store.load()
        readable = true
    }

    fun save(trip: Trip) {
        validateTrip(trip)
        val next = if (trips.any { it.id == trip.id }) trips.map { if (it.id == trip.id) trip else it }
            else trips + trip
        commit(next)
    }

    fun import(trip: Trip): Trip = trip.copy(id = newId()).also(::save)
    fun remove(id: String) = commit(trips.filterNot { it.id == id })

    private fun commit(next: List<Trip>) {
        check(readable) { "Reopen the trip library before making changes." }
        store.write(next)
        trips = next
    }
}
