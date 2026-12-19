package com.neo.launcher.widgets

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.neo.launcher.utils.dpF
import java.util.Calendar
import java.util.Locale

/** Large clock in one of four styles. Call [render] when the time or the settings change. */
class ClockWidget @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val hourView = DotMatrixView(context)
    private val minuteView = DotMatrixView(context)
    private val monoView = TextView(context)

    init {
        orientation = VERTICAL
        addView(
            hourView,
            LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        addView(
            minuteView,
            LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        monoView.setTextColor(Color.WHITE)
        monoView.typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
        monoView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 80f)
        monoView.includeFontPadding = false
        monoView.visibility = View.GONE
        addView(
            monoView,
            LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
    }

    fun render(style: Int, is24: Boolean, availablePx: Int) {
        val cal = Calendar.getInstance()
        var h = cal.get(Calendar.HOUR_OF_DAY)
        if (!is24) {
            h %= 12
            if (h == 0) h = 12
        }
        val hh = String.format(Locale.US, "%02d", h)
        val mm = String.format(Locale.US, "%02d", cal.get(Calendar.MINUTE))
        contentDescription = "$hh:$mm"

        when (style) {
            STYLE_MONO -> {
                hourView.visibility = View.GONE
                minuteView.visibility = View.GONE
                monoView.visibility = View.VISIBLE
                monoView.text = "$hh:$mm"
            }
            STYLE_INLINE -> {
                monoView.visibility = View.GONE
                minuteView.visibility = View.GONE
                hourView.visibility = View.VISIBLE
                hourView.cellSizePx = minOf(availablePx / 25f, context.dpF(14f))
                hourView.showGhost = false
                hourView.text = "$hh:$mm"
            }
            else -> {
                val ghost = style == STYLE_GRID
                monoView.visibility = View.GONE
                hourView.visibility = View.VISIBLE
                minuteView.visibility = View.VISIBLE
                val cell = minOf(availablePx * 0.55f / 11f, context.dpF(20f))
                hourView.cellSizePx = cell
                minuteView.cellSizePx = cell
                hourView.showGhost = ghost
                minuteView.showGhost = ghost
                hourView.text = hh
                minuteView.text = mm
                val lp = minuteView.layoutParams as LinearLayout.LayoutParams
                val gap = (cell * 2f).toInt()
                if (lp.topMargin != gap) {
                    lp.topMargin = gap
                    minuteView.layoutParams = lp
                }
            }
        }
    }

    companion object {
        const val STYLE_STACKED = 0
        const val STYLE_INLINE = 1
        const val STYLE_GRID = 2
        const val STYLE_MONO = 3

        val STYLE_NAMES = arrayOf("DOT STACKED", "DOT INLINE", "DOT GRID", "PLAIN MONO")
    }
}
