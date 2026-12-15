package dev.dayatlas

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import dev.dayatlas.connectors.*
import dev.dayatlas.map.*
import dev.dayatlas.model.*
import dev.dayatlas.services.*
import dev.dayatlas.ui.*
import java.time.LocalDate
import java.util.concurrent.Executors

class MainActivity : Activity(), ItineraryPanel.Actions {
    private lateinit var library: TripLibrary
    private lateinit var layout: PlannerLayout
    private lateinit var editors: Editors
    private lateinit var panels: LibraryPanels
    private lateinit var connection: AmapConnection
    private lateinit var pane: MapPane
    private lateinit var offline: MapProvider
    private lateinit var live: MapProvider
    private lateinit var map: MapProvider
    private lateinit var journeys: JourneyPlanner
    private val amapData = AmapMcpClient()
    private val files = Executors.newSingleThreadExecutor()
    private val documents by lazy { TripDocuments(contentResolver) }
    private var tab = Tab.Day
    private var libraryOpen = false
    private var tripId: String? = null
    private var date: LocalDate? = null
    private var picker: LocationPicker? = null
    private var preview: Pair<JourneyKey, Journey>? = null
    private var details: Pair<JourneyKey, JourneyDetails>? = null
    private var selectedPin: String? = null
    private var exportTrip: Trip? = null
    private var loadError: String? = null
    private var ready = false
    private var backCallback: OnBackInvokedCallback? = null
    private val trip get() = library.trips.find { it.id == tripId }
    private val day get() = requireNotNull(date)
    private val itinerary by lazy { ItineraryPanel(this, this) }
    private val preferences by lazy { getSharedPreferences("workspace", MODE_PRIVATE) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        library = TripLibrary(TripStore(this))
        loadLibrary()
        tripId = state?.getString("trip") ?: preferences.getString("trip", null)
        if (trip == null) tripId = library.trips.firstOrNull()?.id
        val savedDate = state?.getString("day") ?: preferences.getString("day", null)
        date = trip?.let { current ->
            savedDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?.takeIf { it in current.start..current.end } ?: current.start
        }
        libraryOpen = state?.getBoolean("libraryOpen") ?: false
        tab = state?.getString("tab")?.let(Tab::valueOf) ?: Tab.Day
        exportTrip = state?.getString("export")?.let { id -> library.trips.find { it.id == id } }
        editors = Editors(this, ::pickLocation)
        panels = LibraryPanels(this)
        offline = SavedPlacesCanvas(this, ::mapHit)
        map = offline
        connection = AmapConnection(this) { data ->
            runCatching {
                val point = TripJson.gson.fromJson(data.get("point"), Point::class.java)
                val pin = data.get("pinId")?.takeIf { !it.isJsonNull }?.asString
                MapHit(point, pin)
            }.getOrNull()?.let(::mapHit)
        }
        live = AmapMapProvider(connection)
        pane = MapPane(this, offline, live.takeUnless { connection.state == AmapConnection.State.Missing }, ::mapStatus)
        layout = PlannerLayout(this, pane)
        journeys = JourneyPlanner(::routeUpdate)
        if (amapData.configured) journeys.connect(AmapTransitProvider(amapData))
        connection.onState = ::connectionChanged
        setContentView(layout.root)
        configureSystemBars()
        layout.root.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            }
            insets
        }
        focusTrip()
        ready = true
        render()
        connectionChanged()
    }

    @Suppress("DEPRECATION")
    private fun configureSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            val appearance = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(appearance, appearance)
        } else {
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }

    override fun onConfigurationChanged(config: Configuration) {
        super.onConfigurationChanged(config)
        layout.resize()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("libraryOpen", libraryOpen)
        outState.putString("trip", tripId)
        outState.putString("day", date?.toString())
        outState.putString("tab", tab.name)
        outState.putString("export", exportTrip?.id)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        ready = false
        if (Build.VERSION.SDK_INT >= 33) backCallback?.let(onBackInvokedDispatcher::unregisterOnBackInvokedCallback)
        amapData.close()
        connection.close()
        files.shutdown()
        super.onDestroy()
    }

    private fun loadLibrary() {
        loadError = runCatching { library.load() }.exceptionOrNull()?.let { "The saved trip library couldn’t open." }
    }

    private fun connectionChanged() {
        map = if (connection.state == AmapConnection.State.Ready) live else offline
        pane.status(connection.state, map)
        if (connection.state == AmapConnection.State.Ready) focusTrip()
        if (ready && !libraryOpen && picker == null && trip != null && tab == Tab.Day) renderPanel(trip, preserveScroll = true)
        updateMap()
    }

    private fun render(preserveScroll: Boolean = false) {
        val current = trip
        layout.toolbar(current?.name?.takeUnless { libraryOpen }, libraryOpen && current != null, ::chooseTrip)
        layout.navigation(tab, current != null && !libraryOpen, ::openTab)
        layout.editing(picker != null)
        val mapVisible = (current != null && !libraryOpen && loadError == null) || picker != null
        layout.showMap(mapVisible)
        if (mapVisible && connection.state == AmapConnection.State.Loading) connection.start()
        updateBackNavigation()
        if (picker != null) {
            layout.panel.removeAllViews()
            picker?.render(layout.panel)
        } else renderPanel(current, preserveScroll)
        updateMap()
    }

    private fun renderPanel(current: Trip?, preserveScroll: Boolean) {
        val scrollY = if (preserveScroll) layout.scroller.scrollY else 0
        val content = layout.panel
        content.removeAllViews()
        when {
            loadError != null -> {
                content.addView(label(requireNotNull(loadError), 22f, heading = true))
                content.addView(action("Retry") {
                    loadLibrary()
                    if (loadError == null) select(library.trips.firstOrNull()) else render()
                })
            }
            current == null || libraryOpen -> panels.library(content, library.trips, ::select, ::newTrip, ::openExample, ::importFile)
            tab == Tab.Day -> {
                val timeline = Timeline(current, day)
                journeys.plan(timeline.legs())
                itinerary.show(content, current, day, timeline, journeys::get)
            }
            tab == Tab.Places -> panels.places(content, current, add = { editPlace(null) }, open = { inspect(it) })
            tab == Tab.Hotels -> panels.hotels(content, current, add = { editHotel(null) }, open = { inspect(it) })
            tab == Tab.Trip -> panels.overview(content, current, {
                tab = Tab.Day
                selectDay(it)
            }, { editors.trip(current, ::save) }, { exportFile(current) }, { deleteTrip(current) })
        }
        layout.scroller.post { layout.scroller.scrollTo(0, scrollY) }
    }

    private fun updateMap() {
        val current = trip
        val locationPicker = picker
        val timeline = if (current != null && date != null) Timeline(current, day) else null
        val pins = current?.let { t ->
            t.places.map { Pin(it.id, it.name, it.location) } +
                t.hotels.map { Pin(it.id, it.name, Location(it.point), hotel = true) }
        }.orEmpty()
        val routes = if (locationPicker != null || tab != Tab.Day) emptyList() else timeline?.legs()?.flatMap { leg ->
            val selected = preview?.takeIf { it.first == leg.key }?.second
            val journey = selected ?: (journeys[leg.key] as? Routing.Ready)?.routes?.firstOrNull()
            journey?.sections.orEmpty()
        }.orEmpty()
        map.show(MapScene(if (locationPicker == null) pins else emptyList(), routes,
            locationPicker?.location, selectedPin, locationPicker != null))
        pane.selection(if (locationPicker == null) pins.find { it.id == selectedPin }?.let {
            val type = when {
                it.hotel -> "Hotel"
                it.location.shape != Shape.Exact -> "Approximate area"
                else -> "Place"
            }
            "${it.name}  /  $type"
        } else null)
    }

    private fun routeUpdate(key: JourneyKey) {
        if (!ready) return
        details?.takeIf { it.first == key }?.second?.update(journeys[key])
        if (picker == null && tab == Tab.Day) {
            itinerary.update(key, journeys[key])
            updateMap()
        }
    }

    private fun mapStatus() {
        if (connection.state == AmapConnection.State.Failed) connection.start() else showSetup()
    }

    private fun showSetup() {
        AlertDialog.Builder(this).setTitle("Amap setup")
            .setMessage("Add the Amap map and Web Service credentials to .env, then rebuild Day Atlas.")
            .setPositiveButton("OK", null).show()
    }

    private fun focusTrip() {
        val current = trip
        map.focus(current?.places?.firstOrNull()?.location?.point ?: current?.hotels?.firstOrNull()?.point ?: Point.Shanghai)
    }

    private fun pickLocation(initial: Location?, city: String, allowArea: Boolean, finished: (Location?) -> Unit) {
        picker = LocationPicker(this, initial, city, allowArea, { map }, amapData::search, ::updateMap) { selected ->
            picker = null
            render()
            finished(selected)
        }
        initial?.let { map.focus(it.point) }
        render()
    }

    private fun updateBackNavigation() {
        if (Build.VERSION.SDK_INT < 33) return
        if (picker != null || tab != Tab.Day || libraryOpen) {
            if (backCallback == null) {
                backCallback = OnBackInvokedCallback { navigateBack() }.also {
                    onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, it)
                }
            }
        } else {
            backCallback?.let(onBackInvokedDispatcher::unregisterOnBackInvokedCallback)
            backCallback = null
        }
    }

    @SuppressLint("GestureBackNavigation")
    @Deprecated("Back navigation on Android 12 and earlier")
    override fun onBackPressed() {
        if (!navigateBack()) super.onBackPressed()
    }

    private fun navigateBack(): Boolean {
        val mapPicker = picker
        if (mapPicker != null) { mapPicker.cancel(); return true }
        if (libraryOpen) { libraryOpen = false; render(); return true }
        if (tab != Tab.Day) { openTab(Tab.Day); return true }
        return false
    }

    private fun mapHit(hit: MapHit) {
        val currentPicker = picker
        if (currentPicker != null) { currentPicker.hit(hit); return }
        val current = trip ?: return
        val id = hit.pinId ?: return
        current.places.find { it.id == id }?.let { inspect(it); return }
        current.hotels.find { it.id == id }?.let { inspect(it) }
    }

    private fun inspect(place: Place) {
        selectedPin = place.id
        map.focus(place.location.point)
        updateMap()
        val location = if (place.location.shape == Shape.Exact) "Exact location" else place.location.shape.label
        val body = listOf(place.category.label, location, place.city, place.address, place.description, place.notes)
            .filter(String::isNotBlank).joinToString("\n")
        AlertDialog.Builder(this).setTitle(place.name).setMessage(body)
            .setNegativeButton("Close", null)
            .setNeutralButton("Edit") { _, _ -> editPlace(place) }
            .setPositiveButton("Add to day") { _, _ -> addActivity(place.id) }.show()
    }

    private fun inspect(hotel: Hotel) {
        selectedPin = hotel.id
        map.focus(hotel.point)
        updateMap()
        fun display(value: java.time.LocalDateTime) = "${value.toLocalDate()} ${value.toLocalTime()}"
        AlertDialog.Builder(this).setTitle(hotel.name)
            .setMessage(listOf(hotel.address, "Check-in ${display(hotel.checkIn)}", "Check-out ${display(hotel.checkOut)}",
                hotel.reservation.takeIf(String::isNotBlank)?.let { "Reservation $it" }, hotel.notes.takeIf(String::isNotBlank))
                .filterNotNull().joinToString("\n"))
            .setNegativeButton("Close", null).setPositiveButton("Edit") { _, _ -> editHotel(hotel) }.show()
    }

    private fun editPlace(place: Place?, after: ((Place) -> Unit)? = null) {
        val current = trip ?: return
        editors.place(current, place, place?.let { item -> {
            save(TripChanges.removePlace(requireNotNull(trip), item.id))
        } }) { next ->
            save(TripChanges.savePlace(requireNotNull(trip), next))
            map.focus(next.location.point)
            if (after != null) layout.root.post { after(next) }
        }
    }

    private fun editHotel(hotel: Hotel?) {
        val current = trip ?: return
        editors.hotel(current, hotel, hotel?.let { item -> {
            save(TripChanges.removeHotel(requireNotNull(trip), item.id))
        } }) { next ->
            save(TripChanges.saveHotel(requireNotNull(trip), next))
            map.focus(next.point)
        }
    }

    private fun openTab(next: Tab) { tab = next; render() }

    private fun select(next: Trip?) {
        libraryOpen = false
        tripId = next?.id
        date = next?.start
        tab = Tab.Day
        preview = null
        selectedPin = null
        details = null
        remember()
        focusTrip()
        render()
    }

    private fun save(next: Trip) {
        val isNew = tripId != next.id
        library.save(next)
        if (isNew) select(next) else {
            date = date?.coerceIn(next.start, next.end) ?: next.start
            preview = null
            remember()
            render(preserveScroll = true)
        }
    }

    private fun remember() {
        preferences.edit().putString("trip", tripId).putString("day", date?.toString()).apply()
    }

    private fun chooseTrip() {
        if (!library.readable) return explain("Trip library unavailable", "Reopen the trip library and try again.")
        if (trip == null) return
        libraryOpen = !libraryOpen
        render()
    }

    private fun newTrip() = editors.trip(null, ::save)

    private fun openExample() = safeAction {
        val existing = library.trips.find { it.example }
        if (existing == null) save(exampleTrip()) else select(existing)
    }

    private fun deleteTrip(current: Trip) = editors.confirm("Delete ${current.name}?", "This removes its places, hotels and schedules from this device.") {
        library.remove(current.id)
        select(library.trips.firstOrNull())
    }

    override fun chooseDate() {
        val current = trip ?: return
        DatePickerDialog(this, { _, y, m, d -> selectDay(LocalDate.of(y, m + 1, d)) },
            day.year, day.monthValue - 1, day.dayOfMonth).apply {
            val zone = java.time.ZoneId.systemDefault()
            datePicker.minDate = current.start.atStartOfDay(zone).toInstant().toEpochMilli()
            datePicker.maxDate = current.end.atStartOfDay(zone).toInstant().toEpochMilli()
        }.show()
    }

    override fun stepDay(offset: Long) = selectDay(day.plusDays(offset))

    private fun selectDay(next: LocalDate) {
        val current = trip ?: return
        if (next !in current.start..current.end) return
        date = next
        preview = null
        remember()
        render()
    }

    private fun editDay(edit: (Day) -> Day) {
        save(TripChanges.updateDay(requireNotNull(trip), day, edit))
    }

    override fun hotelOptions() {
        val current = trip ?: return
        editors.dayHotels(current, day) { start, end -> editDay { it.copy(startHotel = start, endHotel = end) } }
    }

    override fun addActivity() = addActivity(null)

    private fun addActivity(placeId: String?) {
        val current = trip ?: return
        if (current.places.isEmpty()) {
            editPlace(null) { addActivity(it.id) }
            return
        }
        if (placeId != null) { showActivity(null, placeId); return }
        AlertDialog.Builder(this).setTitle("Add activity")
            .setItems(arrayOf("Use a saved place", "Add a new place")) { _, index ->
                if (index == 0) showActivity(null, null) else editPlace(null) { addActivity(it.id) }
            }.setNegativeButton("Cancel", null).show()
    }

    override fun editActivity(activity: dev.dayatlas.model.Activity) = showActivity(activity, null)

    private fun showActivity(current: dev.dayatlas.model.Activity?, placeId: String?) {
        val places = trip?.places ?: return
        editors.activity(places, current, placeId, current?.let { task -> {
            editDay { it.copy(activities = it.activities.filterNot { row -> row.id == task.id }) }
        } }) { next ->
            editDay { TripChanges.saveActivity(it, next) }
            if (tab != Tab.Day) openTab(Tab.Day)
        }
    }

    override fun activityOptions(activity: dev.dayatlas.model.Activity) {
        val ordered = Timeline.ordered(trip?.day(day) ?: return)
        val index = ordered.indexOfFirst { it.id == activity.id }
        if (index < 0) return
        val choices = linkedMapOf<String, () -> Unit>("Edit activity" to { editActivity(activity) })
        if (index > 0) choices["Move earlier"] = { move(index, index - 1) }
        if (index < ordered.lastIndex) choices["Move later"] = { move(index, index + 1) }
        AlertDialog.Builder(this).setTitle("Activity options").setItems(choices.keys.toTypedArray()) { _, i ->
            safeAction(choices.values.elementAt(i))
        }.setNegativeButton("Close", null).show()
    }

    private fun move(from: Int, to: Int) {
        editDay { TripChanges.move(it, from, to) }
    }

    override fun sortByTime() = safeAction { editDay { it.copy(manualOrder = false) } }

    override fun journey(leg: Leg) {
        val dialog = JourneyDetails(this, leg, { route ->
            preview = leg.key to route
            updateMap()
            map.fit(route.sections.flatMap { it.path })
        }, { journeys.retry(leg.key) }, ::mapStatus)
        details = leg.key to dialog
        dialog.open(journeys[leg.key])
    }

    private fun importFile() {
        if (!library.readable) return
        safeAction {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/json")
                .addCategory(Intent.CATEGORY_OPENABLE), IMPORT)
        }
    }

    private fun exportFile(trip: Trip) {
        safeAction {
            exportTrip = trip
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json")
                .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, "${trip.name.replace('/', '-')}.json"), EXPORT)
        }
    }

    @Deprecated("Android document picker result")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        val snapshot = exportTrip
        if (request == EXPORT) exportTrip = null
        val uri = data?.data ?: return
        if (result != RESULT_OK) return
        if (request == IMPORT) transfer(uri, null)
        if (request == EXPORT && snapshot != null) transfer(uri, snapshot)
    }

    private fun transfer(uri: Uri, snapshot: Trip?) {
        files.execute {
            val result = runCatching {
                if (snapshot == null) documents.import(uri) else {
                    documents.export(uri, snapshot)
                    null
                }
            }
            runOnUiThread {
                if (!ready) return@runOnUiThread
                result.fold({ imported ->
                    if (imported != null) safeAction { select(library.import(imported)) }
                    else android.widget.Toast.makeText(this, "Trip exported", android.widget.Toast.LENGTH_SHORT).show()
                }, { explain("Trip transfer failed", it.message ?: "Try another file.") })
            }
        }
    }

    private fun safeAction(action: () -> Unit) {
        try { action() } catch (error: Exception) { explain("Couldn’t make changes", error.message ?: "Try again.") }
    }

    private fun explain(title: String, message: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("OK", null).show()
    }

    companion object {
        private const val IMPORT = 10
        private const val EXPORT = 11
    }
}

