package com.neo.launcher.widgets

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.text.InputType
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.neo.launcher.R
import com.neo.launcher.utils.Prefs
import com.neo.launcher.utils.dpF
import com.neo.launcher.utils.dpI
import com.neo.launcher.utils.toast
import java.util.Calendar
import java.util.Locale

/** The second home page: a scrollable column of dot-matrix widget cards. */
class WidgetsPage @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ScrollView(context, attrs, defStyleAttr) {

    private val column = LinearLayout(context)
    private var stopwatch: StopwatchWidget? = null

    init {
        isVerticalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        clipToPadding = false
        setPadding(dp(24), dp(36), dp(24), dp(32))
        column.orientation = LinearLayout.VERTICAL
        addView(
            column,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
    }

    private fun dp(v: Int): Int = context.dpI(v)

    /** Rebuilds all cards from the current preferences and live system values. */
    fun refresh() {
        val prefs = Prefs(context)
        column.removeAllViews()
        stopwatch = null

        val title = DotMatrixView(context)
        title.cellSizePx = context.dpF(4f)
        title.text = "WIDGETS"
        column.addView(title)

        var any = false
        if (prefs.widgetCalendar) {
            val cal = CalendarWidget(context)
            cal.accent = prefs.accentColor
            cal.setOnClickListener { openCalendar() }
            addCard("CALENDAR", cal)
            any = true
        }
        if (prefs.widgetYear) {
            addCard("YEAR PROGRESS", buildYear(prefs.accentColor))
            any = true
        }
        if (prefs.widgetSystem) {
            addCard("SYSTEM", buildSystem(prefs.accentColor))
            any = true
        }
        if (prefs.widgetNote) {
            addCard("QUICK NOTE", buildNote(prefs))
            any = true
        }
        if (prefs.widgetStopwatch) {
            val sw = StopwatchWidget(context)
            sw.accent = prefs.accentColor
            stopwatch = sw
            addCard("STOPWATCH", sw)
            any = true
        }
        if (!any) {
            val hint = TextView(context)
            hint.text = "NO WIDGETS ENABLED.\nTURN THEM ON IN SETTINGS."
            hint.setTextColor(0xFF8A8A8A.toInt())
            hint.typeface = Typeface.MONOSPACE
            hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(24)
            column.addView(hint, lp)
        }
    }

    fun suspendUpdates() {
        stopwatch?.pauseUpdates()
    }

    fun resumeUpdates() {
        stopwatch?.resumeUpdates()
    }

    private fun addCard(title: String, content: View) {
        val card = LinearLayout(context)
        card.orientation = LinearLayout.VERTICAL
        card.setBackgroundResource(R.drawable.bg_card)
        card.setPadding(dp(16), dp(14), dp(16), dp(16))

        val t = DotMatrixView(context)
        t.cellSizePx = context.dpF(2.2f)
        t.dotColor = 0x99FFFFFF.toInt()
        t.text = title
        card.addView(t)

        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(12)
        card.addView(content, lp)

        val clp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        clp.topMargin = dp(16)
        column.addView(card, clp)
    }

    private fun smallLabel(text: String): DotMatrixView {
        val v = DotMatrixView(context)
        v.cellSizePx = context.dpF(2.3f)
        v.text = text
        return v
    }

    private fun buildYear(accent: Int): View {
        val c = Calendar.getInstance()
        val today = c.get(Calendar.DAY_OF_YEAR)
        val total = c.getActualMaximum(Calendar.DAY_OF_YEAR)
        val percent = today * 100 / total
        val box = LinearLayout(context)
        box.orientation = LinearLayout.VERTICAL
        box.addView(smallLabel(c.get(Calendar.YEAR).toString() + "  " + percent + "%  " + (total - today) + " LEFT"))
        val grid = YearProgressView(context)
        grid.accent = accent
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(12)
        box.addView(grid, lp)
        return box
    }

    private fun buildSystem(accent: Int): View {
        val box = LinearLayout(context)
        box.orientation = LinearLayout.VERTICAL

        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryFraction = if (level >= 0 && scale > 0) level.toFloat() / scale else 0f
        addMeter(box, "BATTERY " + (batteryFraction * 100f).toInt() + "%", batteryFraction, accent, false)

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val ramUsed = (mi.totalMem - mi.availMem).coerceAtLeast(0L)
        val ramFraction = if (mi.totalMem > 0) ramUsed.toFloat() / mi.totalMem else 0f
        addMeter(box, "RAM " + gb(ramUsed) + "/" + gb(mi.totalMem) + " GB", ramFraction, accent, true)

        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes
        val used = (total - stat.availableBytes).coerceAtLeast(0L)
        val diskFraction = if (total > 0) used.toFloat() / total else 0f
        addMeter(box, "DATA " + gb(used) + "/" + gb(total) + " GB", diskFraction, accent, true)
        return box
    }

    private fun addMeter(box: LinearLayout, label: String, fraction: Float, accent: Int, first: Boolean) {
        val l = smallLabel(label)
        val llp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        if (first) llp.topMargin = dp(14)
        box.addView(l, llp)
        val bar = DotBarView(context)
        bar.fraction = fraction
        bar.filledColor = if (fraction > 0.85f) accent else Color.WHITE
        val blp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        blp.topMargin = dp(8)
        box.addView(bar, blp)
    }

    private fun gb(bytes: Long): String = String.format(Locale.US, "%.1f", bytes / 1073741824.0)

    private fun buildNote(prefs: Prefs): View {
        val note = TextView(context)
        val text = prefs.noteText
        note.text = if (text.isBlank()) "TAP TO WRITE A NOTE" else text
        note.setTextColor(if (text.isBlank()) 0xFF8A8A8A.toInt() else Color.WHITE)
        note.typeface = Typeface.MONOSPACE
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        note.gravity = Gravity.START
        note.minHeight = dp(48)
        note.setOnClickListener { editNote(prefs) }
        return note
    }

    private fun editNote(prefs: Prefs) {
        val input = EditText(context)
        input.setText(prefs.noteText)
        input.setSelection(input.text.length)
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        input.minLines = 3
        input.gravity = Gravity.TOP or Gravity.START
        input.setTextColor(Color.WHITE)
        input.typeface = Typeface.MONOSPACE
        input.hint = "WRITE SOMETHING"
        input.setHintTextColor(0x88FFFFFF.toInt())

        val wrap = LinearLayout(context)
        wrap.setPadding(dp(20), dp(8), dp(20), 0)
        wrap.addView(
            input,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        AlertDialog.Builder(context, R.style.Theme_Neo_Dialog)
            .setTitle("QUICK NOTE")
            .setView(wrap)
            .setPositiveButton("SAVE") { _, _ ->
                prefs.noteText = input.text.toString()
                refresh()
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun openCalendar() {
        try {
            val intent = Intent(Intent.ACTION_MAIN)
            intent.addCategory(Intent.CATEGORY_APP_CALENDAR)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            context.toast("No calendar app found")
        }
    }
}
