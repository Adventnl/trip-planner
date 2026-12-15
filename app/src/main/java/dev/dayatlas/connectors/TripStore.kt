package dev.dayatlas.connectors

import android.content.Context
import android.util.AtomicFile
import dev.dayatlas.model.Trip
import java.io.File
import java.io.FileNotFoundException

class TripStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "trips.json"))

    fun load(): List<Trip> {
        val input = try {
            file.openRead()
        } catch (error: FileNotFoundException) {
            if (file.baseFile.exists()) throw error
            return emptyList()
        }
        return input.use { TripJson.decodeLibrary(TripJson.read(it)) }
    }

    fun write(trips: List<Trip>) {
        val bytes = TripJson.encodeLibrary(trips).toByteArray(Charsets.UTF_8)
        require(bytes.size <= TripJson.MAX_BYTES) { "The trip library is full. Export a trip before removing it." }
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }
}
