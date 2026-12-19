package com.neo.launcher.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import java.util.Locale
import kotlin.math.ceil

/** Draws text as a grid of round dots, in the style of dot-matrix displays. */
class DotMatrixView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }
    private val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
        alpha = 46
    }

    var text: String = ""
        set(value) {
            val normalized = value.uppercase(Locale.ROOT)
            if (normalized != field) {
                field = normalized
                requestLayout()
                invalidate()
            }
        }

    /** Size of one dot cell in pixels. */
    var cellSizePx: Float = 8f
        set(value) {
            if (value != field) {
                field = value
                requestLayout()
                invalidate()
            }
        }

    /** Draws faint dots in unlit positions, like an unpowered LED grid. */
    var showGhost: Boolean = false
        set(value) {
            if (value != field) {
                field = value
                invalidate()
            }
        }

    var dotColor: Int = Color.WHITE
        set(value) {
            field = value
            dotPaint.color = value
            ghostPaint.color = value
            ghostPaint.alpha = 46
            invalidate()
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = ceil(DotFont.columnsFor(text) * cellSizePx).toInt() + paddingLeft + paddingRight
        val h = ceil(DotFont.ROWS * cellSizePx).toInt() + paddingTop + paddingBottom
        setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize(h, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val cell = cellSizePx
        val radius = cell * 0.36f
        val ghostRadius = cell * 0.14f
        var col = 0
        for (i in text.indices) {
            val glyph = DotFont.glyph(text[i])
            for (r in 0 until DotFont.ROWS) {
                val bits = glyph.rows[r]
                val cy = paddingTop + (r + 0.5f) * cell
                for (c in 0 until glyph.width) {
                    val cx = paddingLeft + (col + c + 0.5f) * cell
                    val lit = ((bits shr (glyph.width - 1 - c)) and 1) == 1
                    if (lit) {
                        canvas.drawCircle(cx, cy, radius, dotPaint)
                    } else if (showGhost) {
                        canvas.drawCircle(cx, cy, ghostRadius, ghostPaint)
                    }
                }
            }
            col += glyph.width + 1
        }
    }
}
