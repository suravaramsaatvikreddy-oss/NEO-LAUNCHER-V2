package com.neo.launcher.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.neo.launcher.utils.dpF
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

/** Month calendar drawn entirely with dots: past days dim, today in the accent colour. */
class CalendarWidget @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var accent: Int = Color.WHITE
        set(value) { field = value; invalidate() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG)
    private val titleCell = context.dpF(2.8f)
    private val weekCell = context.dpF(1.7f)
    private val gapA = context.dpF(14f)
    private val gapB = context.dpF(8f)
    private val titleFormat = SimpleDateFormat("MMM yyyy", Locale.ENGLISH)

    init {
        ring.style = Paint.Style.STROKE
        ring.strokeWidth = context.dpF(1.2f)
    }

    /** Returns [today, daysInMonth, offsetOfFirstDay] with Monday as the first column. */
    private fun monthInfo(): IntArray {
        val c = Calendar.getInstance()
        val today = c.get(Calendar.DAY_OF_MONTH)
        val days = c.getActualMaximum(Calendar.DAY_OF_MONTH)
        c.set(Calendar.DAY_OF_MONTH, 1)
        val offset = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
        return intArrayOf(today, days, offset)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val info = monthInfo()
        val rows = (info[2] + info[1] + 6) / 7
        val rowH = w / 7f * 0.85f
        val h = 7 * titleCell + gapA + 7 * weekCell + gapB + rows * rowH
        setMeasuredDimension(w, ceil(h).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val info = monthInfo()
        val today = info[0]
        val days = info[1]
        val offset = info[2]
        val colW = width / 7f
        val rowH = colW * 0.85f

        paint.color = Color.WHITE
        DotFont.drawString(canvas, titleFormat.format(Date()), 0f, 0f, titleCell, paint)

        val weekTop = 7 * titleCell + gapA
        paint.color = 0x99FFFFFF.toInt()
        val letters = "MTWTFSS"
        for (i in 0 until 7) {
            val g = DotFont.glyph(letters[i])
            val gw = g.width * weekCell
            val left = i * colW + colW / 2f - gw / 2f
            DotFont.drawString(canvas, letters[i].toString(), left, weekTop, weekCell, paint)
        }

        val gridTop = weekTop + 7 * weekCell + gapB
        for (d in 1..days) {
            val idx = offset + d - 1
            val cx = (idx % 7) * colW + colW / 2f
            val cy = gridTop + (idx / 7) * rowH + rowH / 2f
            if (d < today) {
                paint.color = 0x55FFFFFF
                canvas.drawCircle(cx, cy, rowH * 0.12f, paint)
            } else if (d == today) {
                paint.color = accent
                canvas.drawCircle(cx, cy, rowH * 0.24f, paint)
                ring.color = accent
                canvas.drawCircle(cx, cy, rowH * 0.40f, ring)
            } else {
                paint.color = Color.WHITE
                canvas.drawCircle(cx, cy, rowH * 0.12f, paint)
            }
        }
    }
}
