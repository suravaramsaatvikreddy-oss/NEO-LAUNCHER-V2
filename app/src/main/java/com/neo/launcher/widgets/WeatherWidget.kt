package com.neo.launcher.widgets

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import com.neo.launcher.models.WeatherSnapshot
import com.neo.launcher.utils.WeatherRepository
import com.neo.launcher.utils.dpF
import com.neo.launcher.utils.dpI
import java.util.Locale

/** Dot-matrix weather block: big temperature, condition and city. Works with cached or no data. */
class WeatherWidget @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val tempView = DotMatrixView(context)
    private val conditionView = DotMatrixView(context)
    private val cityView = DotMatrixView(context)

    init {
        orientation = VERTICAL
        val row = LinearLayout(context)
        row.orientation = HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        tempView.cellSizePx = context.dpF(5f)
        conditionView.cellSizePx = context.dpF(3f)
        conditionView.dotColor = Color.WHITE
        cityView.cellSizePx = context.dpF(2.5f)
        cityView.dotColor = 0x99FFFFFF.toInt()

        row.addView(
            tempView,
            LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        val condLp = LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        condLp.marginStart = context.dpI(16)
        row.addView(conditionView, condLp)

        addView(
            row,
            LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        val cityLp = LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        cityLp.topMargin = context.dpI(8)
        addView(cityView, cityLp)
    }

    /**
     * @param status 0 = no fetch attempted yet, 1 = last fetch succeeded, 2 = last fetch failed (offline).
     */
    fun render(snapshot: WeatherSnapshot?, city: String, status: Int) {
        val wanted = city.trim()
        if (wanted.isEmpty()) {
            tempView.text = "--\u00B0"
            conditionView.text = "SET CITY"
            cityView.text = "OPEN SETTINGS"
            contentDescription = "Weather: set a city in settings"
            return
        }
        val label = wanted.uppercase(Locale.ROOT).take(11)
        if (snapshot == null || !snapshot.city.equals(wanted, ignoreCase = true)) {
            tempView.text = "--\u00B0"
            conditionView.text = if (status == 2) "OFFLINE" else "LOADING"
            cityView.text = label
            contentDescription = "Weather unavailable"
            return
        }
        tempView.text = snapshot.tempC.toString() + "\u00B0"
        val condition = WeatherRepository.conditionFor(snapshot.code)
        conditionView.text = condition
        cityView.text = if (status == 2) "$label CACHED" else label
        contentDescription = "${snapshot.tempC} degrees, $condition, $wanted"
    }
}
