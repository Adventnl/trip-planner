package dev.dayatlas.services

import dev.dayatlas.model.*

interface TransitProvider {
    fun plan(key: JourneyKey, callback: (Routing) -> Unit)
}

class MockTransitProvider : TransitProvider {
    override fun plan(key: JourneyKey, callback: (Routing) -> Unit) = callback(Routing.Unavailable)
}

interface ShanghaiMetroDataProvider {
    data class Station(val id: String, val name: String, val point: Point, val lines: List<String>)
    suspend fun stations(query: String): Result<List<Station>>
    suspend fun fare(originStationId: String, destinationStationId: String): Result<Double?>
}

internal val journeyRank = compareBy<Journey>(
    { it.seconds?.let { seconds -> seconds + it.transfers * 150L + (it.walkingMetres ?: 0) * .15 } ?: Double.MAX_VALUE },
    { it.transfers },
    { it.walkingMetres ?: Int.MAX_VALUE }
)
