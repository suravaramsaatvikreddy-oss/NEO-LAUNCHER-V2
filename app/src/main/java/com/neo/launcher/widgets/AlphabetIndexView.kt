package com.neo.launcher.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View

/** Vertical A-Z strip for fast scrolling the app drawer. */
class AlphabetIndexView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val letters = "#ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var active = -1

    var onLetter: ((Char) -> Unit)? = null
    var onRelease: (() -> Unit)? = null

    /** True while a finger is on the strip. */
    var touching = false
        private set

    init {
        paint.typeface = Typeface.MONOSPACE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, 10f, resources.displayMetrics
        )
    }

    override fun onDraw(canvas: Canvas) {
        val step = height.toFloat() / letters.length
        for (i in letters.indices) {
            val isActive = i == active
            paint.color = if (isActive) Color.WHITE else 0x80FFFFFF.toInt()
            paint.isFakeBoldText = isActive
            val baseline = (i + 0.5f) * step - (paint.ascent() + paint.descent()) / 2f
            canvas.drawText(letters[i].toString(), width / 2f, baseline, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                touching = true
                val step = height.toFloat() / letters.length
                val idx = (event.y / step).toInt().coerceIn(0, letters.length - 1)
                if (idx != active) {
                    active = idx
                    invalidate()
                    performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    onLetter?.invoke(letters[idx])
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touching = false
                active = -1
                invalidate()
                onRelease?.invoke()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
