package dev.dayatlas.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

internal object Ink {
    const val Paper = 0xFFF5F5F7.toInt()
    const val White = 0xFFFFFFFF.toInt()
    const val Dark = 0xFF1D1D1F.toInt()
    const val Quiet = 0xFF59595E.toInt()
    const val Blue = 0xFF0066CC.toInt()
    const val Focus = 0xFF0071E3.toInt()
    const val Sky = 0xFF2997FF.toInt()
    const val Tile = 0xFF272729.toInt()
    const val Black = 0xFF000000.toInt()
    const val Tint = 0xFFE8F2FC.toInt()
    const val Rule = 0xFFE0E0E0.toInt()
    const val Alert = Dark
}

internal fun Context.dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
internal fun Context.column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
internal fun Context.row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
internal fun View.pad(h: Int, v: Int = h) = setPadding(context.dp(h), context.dp(v), context.dp(h), context.dp(v))
internal fun LinearLayout.space(height: Int) = addView(View(context), 1, context.dp(height))
internal fun LinearLayout.rule() = addView(View(context).apply { setBackgroundColor(Ink.Rule) }, -1, context.dp(1))
internal fun LinearLayout.weight(view: View) = addView(view, LinearLayout.LayoutParams(0, -2, 1f))
private fun type(strong: Boolean): Typeface = if (!strong) Typeface.create("sans-serif", Typeface.NORMAL)
    else if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, 600, false)
    else Typeface.DEFAULT_BOLD

internal fun Context.label(
    value: String, size: Float = 17f, color: Int = Ink.Dark, strong: Boolean = false, heading: Boolean = false
) = TextView(this).apply {
    text = value
    textSize = size
    setTextColor(color)
    typeface = type(strong || heading)
    includeFontPadding = false
    letterSpacing = if (heading) -.012f else -.01f
    setLineSpacing(0f, if (heading) 1.08f else 1.22f)
    if (heading && Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
}

internal fun Context.surface(fill: Int, radius: Int = 18, border: Int? = null) = GradientDrawable().apply {
    setColor(fill)
    cornerRadius = dp(radius).toFloat()
    border?.let { setStroke(dp(1), it) }
}

internal enum class ButtonStyle { Plain, Primary, Selected, Outlined, Danger, OnDark }

internal fun Context.action(value: String, style: ButtonStyle = ButtonStyle.Plain, run: () -> Unit): Button =
    object : Button(this) {
        override fun drawableStateChanged() {
            super.drawableStateChanged()
            scaleX = if (isPressed) .95f else 1f
            scaleY = scaleX
        }
    }.apply {
        text = value
        isAllCaps = false
        textSize = 15f
        typeface = type(style == ButtonStyle.Selected)
        letterSpacing = -.015f
        stateListAnimator = null
        elevation = 0f
        minimumWidth = dp(48)
        minWidth = dp(48)
        minimumHeight = dp(48)
        minHeight = dp(48)
        gravity = Gravity.CENTER
        pad(14, 9)
        val activeText = when (style) {
            ButtonStyle.Primary -> Ink.White
            ButtonStyle.Danger -> Ink.Dark
            ButtonStyle.OnDark -> Ink.Sky
            else -> Ink.Blue
        }
        setTextColor(ColorStateList(
            arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
            intArrayOf(Ink.Quiet, activeText)
        ))
        val fill = when (style) {
            ButtonStyle.Primary -> Ink.Blue
            ButtonStyle.Selected -> Ink.Tint
            else -> android.graphics.Color.TRANSPARENT
        }
        val border = if (style == ButtonStyle.Outlined) Ink.Blue else null
        val shape = StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled), surface(Ink.Paper, 9999))
            addState(intArrayOf(android.R.attr.state_focused), surface(fill, 9999).apply {
                setStroke(dp(2), if (style == ButtonStyle.Primary) Ink.White else Ink.Focus)
            })
            addState(intArrayOf(), surface(fill, 9999, border))
        }
        background = RippleDrawable(ColorStateList.valueOf(0x180066CC), shape, surface(Ink.White, 9999))
        setOnClickListener { run() }
    }

internal fun Context.detailRow(name: String, detail: String, open: () -> Unit) = column().apply {
    pad(0, 14)
    minimumHeight = dp(54)
    isFocusable = true
    foreground = RippleDrawable(ColorStateList.valueOf(0x180066CC), null, surface(Ink.White, 0))
    addView(label(name, 17f, strong = true))
    if (detail.isNotBlank()) {
        space(4)
        addView(label(detail, 14f, Ink.Quiet))
    }
    setOnClickListener { open() }
}
