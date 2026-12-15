package dev.dayatlas.ui

import android.app.Activity
import android.app.AlertDialog
import android.widget.LinearLayout
import android.widget.ScrollView
import dev.dayatlas.model.*
import dev.dayatlas.services.Leg
import java.text.NumberFormat
import java.util.Locale

internal class JourneyDetails(
    private val activity: Activity,
    private val leg: Leg,
    private val showOnMap: (Journey) -> Unit,
    private val retry: () -> Unit,
    private val setup: () -> Unit
) {
    private val layout = activity.column().apply { pad(20, 8) }
    private val scroll = ScrollView(activity).apply { addView(layout) }
    private val dialog = AlertDialog.Builder(activity).setTitle("Journey").setView(scroll)
        .setNegativeButton("Close", null).create()

    fun open(route: Routing?) { render(route); dialog.show() }
    fun update(route: Routing?) { if (dialog.isShowing) render(route) }

    private fun render(route: Routing?): Unit = with(layout) {
        removeAllViews()
        addView(activity.label("From ${leg.key.from.name}", 16f, strong = true))
        addView(activity.label("To ${leg.key.to.name}", 16f, strong = true))
        space(12)
        when (route) {
            Routing.Unavailable -> {
                addView(activity.label("Set up Amap to look up walking, bus and metro routes.", 14f, Ink.Quiet))
                addView(activity.action("Amap setup") { dialog.dismiss(); setup() })
            }
            Routing.NoRoute -> {
                addView(activity.label("Amap found no supported routes between these points.", 14f, Ink.Quiet))
                addView(activity.action("Check again") { retry(); render(Routing.Loading) })
            }
            is Routing.Error -> {
                addView(activity.label(route.message, 14f, Ink.Alert))
                addView(activity.action("Retry") { retry(); render(Routing.Loading) })
            }
            is Routing.Ready -> {
                addView(activity.label("Travel estimates", 14f, Ink.Quiet))
                if (route.partial) {
                    addView(activity.label("Some route options couldn’t load.", 14f, Ink.Alert))
                    addView(activity.action("Retry") { retry(); render(Routing.Loading) })
                }
                route.routes.forEachIndexed { index, option -> addOption(this, index, option) }
            }
            else -> addView(activity.label("Looking up walking and public transport…", 14f, Ink.Quiet))
        }
        space(12)
    }

    private fun addOption(layout: LinearLayout, index: Int, route: Journey) = with(layout) {
        space(8)
        rule()
        space(8)
        addView(activity.label(if (index == 0) "Suggested: ${route.method}" else route.method, 18f, strong = true))
        val metrics = listOfNotNull(route.seconds?.let { "≈ ${minutes(it)} min" },
            route.walkingMetres?.let { "${NumberFormat.getIntegerInstance(Locale.ENGLISH).format(it)} m walking" },
            route.fare?.let { "Estimated fare ¥${NumberFormat.getNumberInstance(Locale.ENGLISH).format(it)}" },
            if (route.transfers > 0) "${route.transfers} transfer${if (route.transfers == 1) "" else "s"}" else null)
        if (metrics.isNotEmpty()) addView(activity.label(metrics.joinToString("  /  "), 14f, Ink.Quiet))
        var boarded = false
        for (section in route.sections) {
            val description = if (section.mode == Mode.Walk) listOfNotNull(
                "Walk", section.metres?.let { "$it m" }, section.seconds?.let { "≈ ${minutes(it)} min" }
            ).joinToString("  /  ") else {
                val action = (if (boarded) "Transfer to " else "Board ") + (section.line ?: section.mode.label)
                boarded = true
                listOfNotNull(action, section.board?.let { "Board at $it" }, section.entrance?.let { "Entrance $it" },
                    section.exit?.let { "Get off at $it" }, section.exitGate?.let { "Exit $it" }).joinToString("\n")
            }
            addView(activity.label(description, 17f).apply { pad(0, 6) })
        }
        if (route.sections.any { it.path.size >= 2 }) addView(activity.action("Show on map", ButtonStyle.Outlined) {
            dialog.dismiss()
            showOnMap(route)
        })
    }
}
