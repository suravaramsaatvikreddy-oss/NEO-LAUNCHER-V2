package com.neo.launcher.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import java.util.Calendar
import kotlin.math.ceil

/** One dot per day of the year: elapsed days solid, today in the accent colour, the rest faint. */
class YearProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var accent: Int = Color.WHITE
        set(value) { field = value; invalidate() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun total(): Int = Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_YEAR)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val step = w / COLS.toFloat()
        val rows = (total() + COLS - 1) / COLS
        setMeasuredDimension(w, ceil(rows * step).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val step = width / COLS.toFloat()
        for (i in 0 until total()) {
            val day = i + 1
            val cx = (i % COLS + 0.5f) * step
            val cy = (i / COLS + 0.5f) * step
            if (day < today) {
                paint.color = Color.WHITE
                canvas.drawCircle(cx, cy, step * 0.28f, paint)
            } else if (day == today) {
                paint.color = accent
                canvas.drawCircle(cx, cy, step * 0.44f, paint)
            } else {
                paint.color = 0x44FFFFFF
                canvas.drawCircle(cx, cy, step * 0.14f, paint)
            }
        }
    }

    companion object {
        private const val COLS = 30
    }
}
