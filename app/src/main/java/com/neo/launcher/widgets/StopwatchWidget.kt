package com.neo.launcher.widgets

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.neo.launcher.R
import com.neo.launcher.utils.dpF
import com.neo.launcher.utils.dpI
import java.util.Locale

/** Process-wide stopwatch state, so it keeps counting while the widget is rebuilt. */
internal object StopwatchState {
    var running = false
    var base = 0L
    var startAt = 0L

    fun elapsed(): Long = base + if (running) SystemClock.elapsedRealtime() - startAt else 0L
}

class StopwatchWidget @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val timeView = DotMatrixView(context)
    private val toggleButton = TextView(context)
    private val resetButton = TextView(context)
    private val handler = Handler(Looper.getMainLooper())

    private val ticker = object : Runnable {
        override fun run() {
            if (isShown) refreshDisplay()
            if (StopwatchState.running) handler.postDelayed(this, 250L)
        }
    }

    var accent: Int = Color.WHITE
        set(value) { field = value; refreshDisplay() }

    init {
        orientation = VERTICAL
        timeView.cellSizePx = context.dpF(6f)
        addView(
            timeView,
            LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val buttons = LinearLayout(context)
        buttons.orientation = HORIZONTAL
        styleButton(toggleButton)
        styleButton(resetButton)
        resetButton.text = "RESET"
        toggleButton.setOnClickListener { toggle() }
        resetButton.setOnClickListener { reset() }

        val lp1 = LayoutParams(0, context.dpI(40), 1f)
        lp1.marginEnd = context.dpI(6)
        val lp2 = LayoutParams(0, context.dpI(40), 1f)
        lp2.marginStart = context.dpI(6)
        buttons.addView(toggleButton, lp1)
        buttons.addView(resetButton, lp2)
        val blp = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        blp.topMargin = context.dpI(14)
        addView(buttons, blp)
        refreshDisplay()
    }

    private fun styleButton(v: TextView) {
        v.setBackgroundResource(R.drawable.bg_button)
        v.gravity = Gravity.CENTER
        v.setTextColor(Color.WHITE)
        v.typeface = Typeface.MONOSPACE
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        v.isClickable = true
        v.isFocusable = true
    }

    private fun toggle() {
        val now = SystemClock.elapsedRealtime()
        if (StopwatchState.running) {
            StopwatchState.base += now - StopwatchState.startAt
            StopwatchState.running = false
            handler.removeCallbacks(ticker)
        } else {
            StopwatchState.startAt = now
            StopwatchState.running = true
            handler.removeCallbacks(ticker)
            handler.post(ticker)
        }
        refreshDisplay()
    }

    private fun reset() {
        StopwatchState.running = false
        StopwatchState.base = 0L
        handler.removeCallbacks(ticker)
        refreshDisplay()
    }

    private fun refreshDisplay() {
        val totalSeconds = StopwatchState.elapsed() / 1000L
        val h = totalSeconds / 3600L
        val m = (totalSeconds % 3600L) / 60L
        val s = totalSeconds % 60L
        timeView.text = if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
        timeView.dotColor = if (StopwatchState.running) accent else Color.WHITE
        toggleButton.text = when {
            StopwatchState.running -> "PAUSE"
            StopwatchState.elapsed() > 0L -> "RESUME"
            else -> "START"
        }
    }

    /** Stop the 250 ms ticker while the launcher is not visible. */
    fun pauseUpdates() {
        handler.removeCallbacks(ticker)
    }

    fun resumeUpdates() {
        handler.removeCallbacks(ticker)
        refreshDisplay()
        if (StopwatchState.running) handler.post(ticker)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resumeUpdates()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }
}
