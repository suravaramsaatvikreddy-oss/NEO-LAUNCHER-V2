package com.neo.launcher.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.neo.launcher.utils.dpI
import kotlin.math.min
import kotlin.math.roundToInt

/** A progress bar made of dots. */
class DotBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    var dotCount: Int = 24
        set(value) { field = value; invalidate() }

    var fraction: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }

    var filledColor: Int = Color.WHITE
        set(value) { field = value; invalidate() }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            resolveSize(context.dpI(100), widthMeasureSpec),
            resolveSize(context.dpI(10), heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        val step = width.toFloat() / dotCount
        val radius = min(step * 0.32f, height / 2f)
        val filled = (fraction * dotCount).roundToInt()
        val cy = height / 2f
        for (i in 0 until dotCount) {
            paint.color = if (i < filled) filledColor else 0x33FFFFFF
            canvas.drawCircle((i + 0.5f) * step, cy, if (i < filled) radius else radius * 0.6f, paint)
        }
    }
}
