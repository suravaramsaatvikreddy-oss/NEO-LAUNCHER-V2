package com.neo.launcher.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.neo.launcher.utils.dpF
import com.neo.launcher.utils.dpI
import kotlin.math.abs
import kotlin.math.min

/** Page indicator; [position] is fractional so the dots follow the finger while swiping. */
class PageDotsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    var count: Int = 2
        set(value) { field = value; requestLayout(); invalidate() }

    var position: Float = 0f
        set(value) { field = value; invalidate() }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(count * context.dpI(14), context.dpI(8))
    }

    override fun onDraw(canvas: Canvas) {
        val radius = context.dpF(2.5f)
        for (i in 0 until count) {
            val closeness = 1f - min(1f, abs(i - position))
            val alpha = (80 + 175 * closeness).toInt()
            paint.color = Color.argb(alpha, 255, 255, 255)
            canvas.drawCircle(context.dpF(7f) + i * context.dpF(14f), height / 2f, radius * (0.8f + 0.5f * closeness), paint)
        }
    }
}
