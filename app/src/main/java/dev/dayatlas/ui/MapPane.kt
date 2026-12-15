package dev.dayatlas.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import dev.dayatlas.connectors.AmapConnection
import dev.dayatlas.map.MapProvider

internal class MapPane(context: Context, offline: MapProvider, private val live: MapProvider?, private val statusAction: () -> Unit) : FrameLayout(context) {
    private var provider: MapProvider = offline
    private val status = context.label("", 14f, Ink.Blue, strong = true)
    private val info = context.label("", 13f, Ink.Dark, strong = true).apply {
        maxLines = 2
        ellipsize = android.text.TextUtils.TruncateAt.END
    }
    private val statusPanel = context.column()
    private val infoPanel = context.column()

    init {
        addView(offline.view, LayoutParams(-1, -1))
        live?.view?.let {
            addView(it, LayoutParams(-1, -1))
            it.visibility = View.INVISIBLE
        }
        val tools = context.column().apply {
            background = context.surface(Ink.White, 9999, Ink.Rule)
            addView(context.action("+") { provider.zoom(true) }.apply { contentDescription = "Zoom in"; textSize = 22f })
            addView(context.action("−") { provider.zoom(false) }.apply { contentDescription = "Zoom out"; textSize = 22f })
        }
        addView(tools, LayoutParams(context.dp(48), -2, Gravity.END or Gravity.TOP).apply {
            topMargin = context.dp(12); marginEnd = context.dp(12)
        })
        statusPanel.apply {
            pad(11, 6)
            background = context.surface(Ink.White, 9999, Ink.Rule)
            minimumHeight = context.dp(48)
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            setOnClickListener { statusAction() }
            addView(status)
        }
        addView(statusPanel, LayoutParams(-2, -2, Gravity.START or Gravity.TOP).apply {
            topMargin = context.dp(12); marginStart = context.dp(12)
        })
        val footer = context.column().apply {
            infoPanel.apply {
                pad(10, 8)
                addView(info)
                background = context.surface(Ink.White, 9999, Ink.Rule)
                visibility = View.GONE
            }
            addView(infoPanel)

        }
        addView(footer, LayoutParams(-2, -2, Gravity.START or Gravity.BOTTOM).apply {
            marginStart = context.dp(12); bottomMargin = context.dp(8); marginEnd = context.dp(12)
        })
    }

    fun status(state: AmapConnection.State, next: MapProvider) {
        provider.view.visibility = View.INVISIBLE
        provider = next
        next.view.visibility = View.VISIBLE
        if (state == AmapConnection.State.Loading && live != null) {
            next.view.visibility = View.INVISIBLE
            live.view.visibility = View.VISIBLE
        } else if (live != next) {
            live?.view?.visibility = View.INVISIBLE
        }
        statusPanel.visibility = if (state == AmapConnection.State.Ready) View.GONE else View.VISIBLE
        status.text = when (state) {
            AmapConnection.State.Ready -> "Amap"
            AmapConnection.State.Missing -> "Connect Amap"
            AmapConnection.State.Loading -> "Connecting to Amap"
            AmapConnection.State.Failed -> "Retry Amap"
        }
        statusPanel.isClickable = state != AmapConnection.State.Loading
    }

    fun selection(value: String?) {
        info.text = value
        infoPanel.visibility = if (value == null) View.GONE else View.VISIBLE
    }
}
