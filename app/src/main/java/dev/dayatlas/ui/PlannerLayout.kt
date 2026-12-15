package dev.dayatlas.ui

import android.content.Context
import android.text.TextUtils
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView

internal enum class Tab(val title: String) {
    Day("Day"), Places("Places"), Hotels("Hotels"), Trip("Trip")
}

internal class PlannerLayout(private val context: Context, private val map: MapPane) {
    val root = context.column().apply { setBackgroundColor(Ink.Black) }
    private val header = context.row().apply { pad(20, 4) }
    val panel = context.column()
    val scroller = ScrollView(context).apply {
        isFillViewport = true
        clipToPadding = false
        setBackgroundColor(Ink.White)
        addView(panel)
    }
    private val split = context.column()
    private val workspace = context.row()
    private val nav = context.row().apply { pad(8, 4); setBackgroundColor(Ink.Paper) }

    init {
        root.addView(header, -1, -2)
        root.addView(workspace, LinearLayout.LayoutParams(-1, 0, 1f))
        workspace.addView(split, LinearLayout.LayoutParams(0, -1, 1f))
        split.addView(map)
        split.addView(scroller)
        resize()
    }

    fun resize() {
        val wide = context.resources.configuration.screenWidthDp >= 720 && map.visibility == View.VISIBLE
        val parent = if (wide) workspace else root
        if (nav.parent != parent) {
            (nav.parent as? LinearLayout)?.removeView(nav)
            if (wide) workspace.addView(nav, 0, LinearLayout.LayoutParams(context.dp(104), -1))
            else root.addView(nav, -1, -2)
        }
        nav.orientation = if (wide) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        nav.gravity = if (wide) android.view.Gravity.TOP else android.view.Gravity.CENTER_VERTICAL
        resizeNavigationItems()
        split.orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        map.layoutParams = if (wide) LinearLayout.LayoutParams(0, -1, 1.35f)
            else LinearLayout.LayoutParams(-1, 0, .85f)
        scroller.layoutParams = if (wide) LinearLayout.LayoutParams(0, -1, 1f)
            else LinearLayout.LayoutParams(-1, 0, 1.15f)
    }

    fun showMap(visible: Boolean) {
        map.visibility = if (visible) View.VISIBLE else View.GONE
        panel.pad(if (visible) 24 else 0, if (visible) 20 else 0)
        resize()
    }

    fun toolbar(tripName: String?, libraryOpen: Boolean, chooser: () -> Unit) {
        header.removeAllViews()
        header.weight(context.label("Day Atlas", 21f, Ink.White, strong = true))
        if (tripName == null && !libraryOpen) return
        header.addView(context.action(tripName ?: "Done", ButtonStyle.OnDark, chooser).apply {
            maxWidth = context.dp(200)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            contentDescription = if (tripName == null) "Return to trip" else "Trips, selected $tripName"
        })
    }

    fun navigation(tab: Tab, visible: Boolean, select: (Tab) -> Unit) {
        nav.visibility = if (visible) View.VISIBLE else View.GONE
        nav.removeAllViews()
        for (item in Tab.entries) {
            nav.addView(context.action(item.title, if (item == tab) ButtonStyle.Selected else ButtonStyle.Plain) {
                select(item)
            }.apply { isSelected = item == tab })
        }
        resizeNavigationItems()
    }

    private fun resizeNavigationItems() {
        for (index in 0 until nav.childCount) {
            nav.getChildAt(index).layoutParams = if (nav.orientation == LinearLayout.VERTICAL)
                LinearLayout.LayoutParams(-1, -2) else LinearLayout.LayoutParams(0, -2, 1f)
        }
    }

    fun editing(active: Boolean) {
        header.visibility = if (active) View.GONE else View.VISIBLE
        if (active) nav.visibility = View.GONE
    }
}
