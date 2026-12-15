package dev.dayatlas.ui

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun dateText(date: LocalDate) = date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH))
internal fun timeText(value: Int) = "%02d:%02d".format(Locale.ROOT, value / 60, value % 60)
internal fun parseTime(value: String): Int {
    if (value.trim() == "24:00") return 1440
    val pieces = value.trim().split(":")
    val hour = pieces.getOrNull(0)?.toIntOrNull()
    val minute = pieces.getOrNull(1)?.toIntOrNull()
    require(pieces.size == 2 && hour in 0..23 && minute in 0..59) { "Use 24-hour time, for example 09:30." }
    return requireNotNull(hour) * 60 + requireNotNull(minute)
}

internal class Form(private val activity: Activity, title: String, positive: String = "Save") {
    private val fields = activity.column().apply { pad(24, 8) }
    private val error = activity.label("", 14f, Ink.Alert, strong = true).apply { visibility = View.GONE }
    private val scroll = ScrollView(activity).apply { isFillViewport = false; addView(fields) }
    val dialog: AlertDialog = AlertDialog.Builder(activity).setTitle(title).setView(scroll)
        .setNegativeButton("Cancel", null).setPositiveButton(positive, null).create()

    fun input(name: String, value: String = "", multiline: Boolean = false, type: Int = InputType.TYPE_CLASS_TEXT): EditText {
        caption(name)
        return EditText(activity).apply {
            contentDescription = name
            inputType = type or if (multiline) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0
            isSingleLine = !multiline
            if (multiline) minLines = 2
            minimumHeight = activity.dp(48)
            textSize = 17f
            setTextColor(Ink.Dark)
            pad(16, 12)
            val fill = activity.surface(Ink.Paper, if (multiline) 18 else 9999, Ink.Rule)
            background = android.graphics.drawable.StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused),
                    activity.surface(Ink.White, if (multiline) 18 else 9999).apply {
                        setStroke(activity.dp(2), Ink.Focus)
                    })
                addState(intArrayOf(), fill)
            }
            setText(value)
            fields.addView(this, -1, -2)
        }
    }

    fun choice(name: String, options: List<String>, selected: Int = 0): Spinner {
        caption(name)
        return Spinner(activity).apply {
            contentDescription = name
            minimumHeight = activity.dp(48)
            adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_dropdown_item, options)
            if (selected in options.indices) setSelection(selected)
            fields.addView(this, -1, -2)
        }
    }

    fun date(name: String, initial: LocalDate): () -> LocalDate {
        var date = initial
        caption(name)
        lateinit var button: Button
        button = button(date.toString()) {
            DatePickerDialog(activity, { _, y, m, d ->
                date = LocalDate.of(y, m + 1, d)
                button.text = date.toString()
                button.contentDescription = "$name, $date"
            }, date.year, date.monthValue - 1, date.dayOfMonth).show()
        }
        button.contentDescription = "$name, $date"
        return { date }
    }

    fun time(name: String, minutes: Int): () -> LocalTime {
        var time = LocalTime.ofSecondOfDay(minutes * 60L)
        caption(name)
        lateinit var button: Button
        button = button(time.toString()) {
            TimePickerDialog(activity, { _, h, m ->
                time = LocalTime.of(h, m)
                button.text = time.toString()
                button.contentDescription = "$name, $time"
            }, time.hour, time.minute, true).show()
        }
        button.contentDescription = "$name, $time"
        return { time }
    }

    fun button(name: String, run: () -> Unit): Button = activity.action(name, ButtonStyle.Outlined, run)
        .also { fields.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = activity.dp(6) }) }

    private fun caption(name: String) {
        fields.space(16)
        fields.addView(activity.label(name, 14f, Ink.Quiet, strong = true))
        fields.space(6)
    }

    fun show(save: () -> Unit) {
        fields.space(12)
        fields.addView(error)
        fields.space(10)
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        )
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).apply {
            background = activity.surface(Ink.Blue, 9999)
            setTextColor(Ink.White)
            pad(18, 9)
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            try {
                save()
                dialog.dismiss()
            } catch (problem: Exception) {
                error.text = problem.message ?: "Couldn’t save. Check the fields and try again."
                error.visibility = View.VISIBLE
                error.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
            }
        }
    }
}

internal fun EditText.value() = text.toString().trim()
