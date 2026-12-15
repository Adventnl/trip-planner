package dev.dayatlas.ui

import android.app.Activity
import android.app.AlertDialog
import android.text.InputType
import android.view.View
import android.widget.AdapterView
import dev.dayatlas.model.*
import java.time.LocalDate

internal class Editors(
    private val activity: Activity,
    private val pick: (Location?, String, Boolean, (Location?) -> Unit) -> Unit
) {
    fun trip(current: Trip?, save: (Trip) -> Unit) {
        val form = Form(activity, if (current == null) "New trip" else "Edit trip")
        val name = form.input("Trip name", current?.name.orEmpty())
        val start = form.date("Start date", current?.start ?: LocalDate.now())
        val end = form.date("End date", current?.end ?: LocalDate.now())
        val cities = form.input("Cities (separate with commas)", current?.cities?.joinToString().orEmpty())
        form.show {
            val destinations = cities.value().split(',', '，').map(String::trim).filter(String::isNotBlank).distinct()
            save(current?.copy(name = name.value(), start = start(), end = end(), cities = destinations)
                ?: Trip(name = name.value(), start = start(), end = end(), cities = destinations))
        }
    }

    fun place(trip: Trip, current: Place?, remove: (() -> Unit)?, save: (Place) -> Unit) {
        val form = Form(activity, if (current == null) "Add place" else "Edit place")
        val name = form.input("Name", current?.name.orEmpty())
        val city = form.input("City", current?.city ?: trip.cities.first())
        val category = form.choice("Category", Category.entries.map { it.label }, current?.category?.ordinal ?: 0)
        var location = current?.location
        lateinit var locationButton: android.widget.Button
        locationButton = form.button(location?.shape?.label ?: "Choose map location") {
            form.dialog.hide()
            pick(location, city.value(), true) { selected ->
                if (selected != null) {
                    location = selected
                    locationButton.text = selected.shape.label
                }
                form.dialog.show()
            }
        }
        val address = form.input("Address (optional)", current?.address.orEmpty())
        val description = form.input("Description", current?.description.orEmpty(), multiline = true)
        val notes = form.input("Notes", current?.notes.orEmpty(), multiline = true)
        if (remove != null) form.button("Delete place") { confirm("Delete this place?", "Activities at this place will also be removed.") {
            remove(); form.dialog.dismiss()
        } }
        form.show {
            save(Place(current?.id ?: newId(), name.value(), city.value(), Category.entries[category.selectedItemPosition],
                requireNotNull(location) { "Choose a map location." }, address.value(), description.value(), notes.value()))
        }
    }

    fun hotel(trip: Trip, current: Hotel?, remove: (() -> Unit)?, save: (Hotel) -> Unit) {
        val form = Form(activity, if (current == null) "Add hotel" else "Edit hotel")
        val name = form.input("Hotel name", current?.name.orEmpty())
        val city = form.input("City", current?.city ?: trip.cities.first())
        val address = form.input("Address", current?.address.orEmpty())
        var location = current?.point?.let { Location(it) }
        lateinit var locationButton: android.widget.Button
        locationButton = form.button(if (location == null) "Choose map location" else "Change map pin") {
            form.dialog.hide()
            pick(location, city.value(), false) { selected ->
                if (selected != null) {
                    location = selected
                    locationButton.text = "Change map pin"
                }
                form.dialog.show()
            }
        }
        val checkIn = form.date("Check-in date", current?.checkIn?.toLocalDate() ?: trip.start)
        val checkInTime = form.time("Check-in time", current?.checkIn?.toLocalTime()?.toSecondOfDay()?.div(60) ?: 900)
        val checkOut = form.date("Check-out date", current?.checkOut?.toLocalDate() ?: maxOf(trip.end, trip.start.plusDays(1)))
        val checkOutTime = form.time("Check-out time", current?.checkOut?.toLocalTime()?.toSecondOfDay()?.div(60) ?: 660)
        val reference = form.input("Reservation reference (optional)", current?.reservation.orEmpty())
        val notes = form.input("Notes", current?.notes.orEmpty(), multiline = true)
        if (remove != null) form.button("Delete hotel") { confirm("Delete this hotel?", "Days using it will return to automatic selection.") {
            remove(); form.dialog.dismiss()
        } }
        form.show {
            save(Hotel(current?.id ?: newId(), name.value(), city.value(), address.value(),
                requireNotNull(location) { "Choose a map pin." }.point, checkIn().atTime(checkInTime()),
                checkOut().atTime(checkOutTime()), reference.value(), notes.value()))
        }
    }

    fun activity(places: List<Place>, current: dev.dayatlas.model.Activity?, checkedPlace: String?,
        remove: (() -> Unit)?, save: (dev.dayatlas.model.Activity) -> Unit) {
        val form = Form(activity, if (current == null) "Add activity" else "Edit activity")
        val place = form.choice("Place", places.map { it.name },
            places.indexOfFirst { it.id == (current?.placeId ?: checkedPlace) }.coerceAtLeast(0))
        val title = form.input("Activity name (optional)", current?.title.orEmpty())
        val timing = form.choice("Timing", Timing.entries.map { it.label }, (current?.timing ?: Timing.Anytime).ordinal)
        val start = form.input("Start or earliest time (HH:mm)", current?.start?.let(::timeText).orEmpty(), type = InputType.TYPE_CLASS_DATETIME)
        val end = form.input("End or latest time (HH:mm)", current?.end?.let(::timeText).orEmpty(), type = InputType.TYPE_CLASS_DATETIME)
        val duration = form.input("Duration in minutes", current?.duration?.toString().orEmpty(), type = InputType.TYPE_CLASS_NUMBER)
        val notes = form.input("Notes", current?.notes.orEmpty(), multiline = true)
        timing.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) {}
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val fixedTime = Timing.entries[position] != Timing.Anytime
                start.isEnabled = fixedTime
                end.isEnabled = fixedTime
            }
        }
        if (remove != null) form.button("Delete activity") { confirm("Delete this activity?", null) { remove(); form.dialog.dismiss() } }
        form.show {
            val kind = Timing.entries[timing.selectedItemPosition]
            val plannedDuration = duration.value().takeIf(String::isNotBlank)?.let {
                requireNotNull(it.toIntOrNull()) { "Enter a whole number of minutes." }
            }
            save(dev.dayatlas.model.Activity(
                current?.id ?: newId(), places[place.selectedItemPosition].id, title.value(), kind,
                start.value().takeIf { kind != Timing.Anytime && it.isNotBlank() }?.let(::parseTime),
                end.value().takeIf { kind != Timing.Anytime && it.isNotBlank() }?.let(::parseTime),
                plannedDuration, notes.value()
            ))
        }
    }

    fun dayHotels(trip: Trip, date: LocalDate, save: (DayHotel, DayHotel) -> Unit) {
        val available = trip.hotels.filter { date in it.checkIn.toLocalDate()..it.checkOut.toLocalDate() }
        val options = listOf(DayHotel(), DayHotel(HotelChoice.None)) +
            available.map { DayHotel(HotelChoice.Specific, it.id) }
        val labels = listOf("Automatic", "No hotel") + available.map { it.name }
        val day = trip.day(date)
        val form = Form(activity, "Day hotels")
        val start = form.choice("Starting hotel", labels, options.indexOf(day.startHotel))
        val end = form.choice("Ending hotel", labels, options.indexOf(day.endHotel))
        form.show { save(options[start.selectedItemPosition], options[end.selectedItemPosition]) }
    }

    fun confirm(title: String, message: String?, action: () -> Unit) {
        AlertDialog.Builder(activity).setTitle(title).apply { if (message != null) setMessage(message) }
            .setNegativeButton("Cancel", null).setPositiveButton("Delete") { _, _ ->
                try { action() } catch (error: Exception) {
                    AlertDialog.Builder(activity).setTitle("Couldn’t save changes").setMessage(error.message)
                        .setPositiveButton("OK", null).show()
                }
            }.show()
    }
}
