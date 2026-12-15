package dev.dayatlas.connectors

import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializer
import com.google.gson.JsonPrimitive
import com.google.gson.JsonSerializer
import com.google.gson.Strictness
import dev.dayatlas.model.Trip
import dev.dayatlas.services.validateTrip
import java.io.InputStream
import java.time.LocalDate
import java.time.LocalDateTime

object TripJson {
    const val MAX_BYTES = 5_000_000
    private const val VERSION = 1
    private data class Library(val version: Int, val trips: List<Trip>)
    private data class Export(val version: Int, val trip: Trip)

    val gson = GsonBuilder().setStrictness(Strictness.STRICT).disableHtmlEscaping()
        .registerTypeAdapter(LocalDate::class.java, JsonSerializer<LocalDate> { value, _, _ -> JsonPrimitive(value.toString()) })
        .registerTypeAdapter(LocalDate::class.java, JsonDeserializer { value, _, _ -> LocalDate.parse(value.asString) })
        .registerTypeAdapter(LocalDateTime::class.java, JsonSerializer<LocalDateTime> { value, _, _ -> JsonPrimitive(value.toString()) })
        .registerTypeAdapter(LocalDateTime::class.java, JsonDeserializer { value, _, _ -> LocalDateTime.parse(value.asString) })
        .create()

    fun encodeTrip(trip: Trip): String = gson.toJson(Export(VERSION, trip))

    fun decodeTrip(json: String): Trip = checked {
        val document = gson.fromJson(json, Export::class.java)
        require(document.version == VERSION) { "This trip file uses an unsupported version." }
        document.trip.also(::validateTrip)
    }

    fun encodeLibrary(trips: List<Trip>): String = gson.toJson(Library(VERSION, trips))

    fun decodeLibrary(json: String): List<Trip> = checked {
        val document = gson.fromJson(json, Library::class.java)
        require(document.version == VERSION)
        require(document.trips.distinctBy { it.id }.size == document.trips.size)
        document.trips.onEach(::validateTrip)
    }

    fun read(input: InputStream): String {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(output.size() + count <= MAX_BYTES) { "The file exceeds 5 MB." }
            output.write(buffer, 0, count)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private inline fun <T> checked(read: () -> T): T = try {
        read()
    } catch (error: RuntimeException) {
        throw IllegalArgumentException("The trip file is invalid. ${error.message.orEmpty().take(180)}".trim(), error)
    }
}
