package dev.dayatlas.connectors

import android.content.ContentResolver
import android.net.Uri
import dev.dayatlas.model.Trip
import java.io.IOException

internal class TripDocuments(private val resolver: ContentResolver) {
    fun import(uri: Uri): Trip {
        val json = resolver.openInputStream(uri)?.use(TripJson::read)
            ?: throw IOException("Choose a readable JSON file.")
        return TripJson.decodeTrip(json)
    }

    fun export(uri: Uri, trip: Trip) {
        val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("Choose a writable location.")
        stream.use { it.write(TripJson.encodeTrip(trip).toByteArray(Charsets.UTF_8)) }
    }
}
