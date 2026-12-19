package com.neo.launcher

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.neo.launcher.models.AppInfo
import com.neo.launcher.utils.AppPicker
import com.neo.launcher.utils.AppRepository
import com.neo.launcher.utils.DefaultApps
import com.neo.launcher.utils.LaunchStats
import com.neo.launcher.utils.PickResult
import com.neo.launcher.utils.Prefs
import com.neo.launcher.utils.Wallpapers
import com.neo.launcher.utils.dpF
import com.neo.launcher.utils.dpI
import com.neo.launcher.utils.toast
import com.neo.launcher.widgets.ClockWidget
import com.neo.launcher.widgets.DotMatrixView

class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var container: LinearLayout
    private var apps: List<AppInfo> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Color.BLACK)
        container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL
        container.setPadding(dpI(24), dpI(16), dpI(24), dpI(32))
        scroll.addView(
            container,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        setContentView(scroll)
        build()

        AppRepository.loadApps(this) { list ->
            if (!isFinishing && !isDestroyed) {
                apps = list
                build()
            }
        }
    }

    // ---- UI building blocks ----

    private fun build() {
        container.removeAllViews()

        val title = DotMatrixView(this)
        title.cellSizePx = dpF(4f)
        title.text = "SETTINGS"
        container.addView(title)

        section("DISPLAY")
        row("CLOCK STYLE", ClockWidget.STYLE_NAMES[prefs.clockStyle]) {
            choose("CLOCK STYLE", ClockWidget.STYLE_NAMES, prefs.clockStyle) { prefs.clockStyle = it }
        }
        row("24-HOUR CLOCK", onOff(prefs.clock24)) { prefs.clock24 = !prefs.clock24; build() }
        row("SHOW DATE", onOff(prefs.showDate)) { prefs.showDate = !prefs.showDate; build() }
        row("WALLPAPER", if (prefs.wallpaperMode == 0) "BLACK" else "SYSTEM") {
            choose("WALLPAPER", arrayOf("BLACK", "SYSTEM WALLPAPER"), prefs.wallpaperMode) {
                prefs.wallpaperMode = it
            }
        }
        row("CHOOSE SYSTEM WALLPAPER", ">") { Wallpapers.openPicker(this) }
        row("ACCENT COLOR", Prefs.ACCENT_NAMES[prefs.accentIndex]) {
            choose("ACCENT COLOR", Prefs.ACCENT_NAMES, prefs.accentIndex) { prefs.accentIndex = it }
        }

        section("WIDGETS PAGE")
        row("CALENDAR", onOff(prefs.widgetCalendar)) { prefs.widgetCalendar = !prefs.widgetCalendar; build() }
        row("YEAR PROGRESS", onOff(prefs.widgetYear)) { prefs.widgetYear = !prefs.widgetYear; build() }
        row("SYSTEM STATS", onOff(prefs.widgetSystem)) { prefs.widgetSystem = !prefs.widgetSystem; build() }
        row("QUICK NOTE", onOff(prefs.widgetNote)) { prefs.widgetNote = !prefs.widgetNote; build() }
        row("STOPWATCH", onOff(prefs.widgetStopwatch)) { prefs.widgetStopwatch = !prefs.widgetStopwatch; build() }

        section("WEATHER")
        row("WEATHER", onOff(prefs.weatherEnabled)) { prefs.weatherEnabled = !prefs.weatherEnabled; build() }
        row("CITY", if (prefs.weatherCity.isBlank()) "NOT SET" else prefs.weatherCity.uppercase()) {
            editCity()
        }

        section("FAVOURITES")
        for (slot in 0 until 4) {
            val app = AppRepository.findByPackage(apps, prefs.getFavorite(slot))
            row("FAVOURITE " + (slot + 1), app?.label ?: "EMPTY") { pickSlot(slot, false) }
        }

        section("DOCK")
        for (slot in 0 until 4) {
            val raw = prefs.getDock(slot)
            val value = when {
                raw == null -> {
                    val auto = AppRepository.findByPackage(apps, DefaultApps.resolveDockDefault(this, slot))
                    "AUTO" + (if (auto != null) " (" + auto.label + ")" else "")
                }
                raw.isEmpty() -> "EMPTY"
                else -> AppRepository.findByPackage(apps, raw)?.label ?: "EMPTY"
            }
            row("DOCK " + (slot + 1), value) { pickSlot(slot, true) }
        }

        section("APPS")
        row("ICON SIZE", Prefs.ICON_NAMES[prefs.iconSizeIndex]) {
            choose("ICON SIZE", Prefs.ICON_NAMES, prefs.iconSizeIndex) { prefs.iconSizeIndex = it }
        }
        row("GRID SPACING", Prefs.SPACING_NAMES[prefs.gridSpacingIndex]) {
            choose("GRID SPACING", Prefs.SPACING_NAMES, prefs.gridSpacingIndex) {
                prefs.gridSpacingIndex = it
            }
        }
        row("MONOCHROME ICONS", onOff(prefs.monochromeIcons)) {
            prefs.monochromeIcons = !prefs.monochromeIcons
            build()
        }
        row("FREQUENT APPS ROW", onOff(prefs.frequentApps)) { prefs.frequentApps = !prefs.frequentApps; build() }
        row("CLEAR LAUNCH HISTORY", ">") {
            LaunchStats.clear(this)
            toast("Launch history cleared")
        }
        row("HIDDEN APPS", prefs.hiddenApps.size.toString()) { editHiddenApps() }

        section("SYSTEM")
        row("DEFAULT HOME APP", ">") { openHomeSettings() }
        row("RESET LAUNCHER SETTINGS", ">") { confirmReset() }
        row("ABOUT", "NEO 1.1.0 / API " + Build.VERSION.SDK_INT) {
            toast("NEO Launcher is an independent project, not affiliated with Nothing.")
        }
    }

    private fun section(text: String) {
        val v = DotMatrixView(this)
        v.cellSizePx = dpF(2.5f)
        v.dotColor = 0x99FFFFFF.toInt()
        v.text = text
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dpI(28)
        lp.bottomMargin = dpI(4)
        container.addView(v, lp)
    }

    private fun row(title: String, value: String, onClick: () -> Unit) {
        val line = LinearLayout(this)
        line.orientation = LinearLayout.HORIZONTAL
        line.gravity = Gravity.CENTER_VERTICAL
        line.setBackgroundResource(R.drawable.bg_row)
        line.setPadding(0, dpI(14), 0, dpI(14))
        line.isClickable = true
        line.isFocusable = true
        line.setOnClickListener { onClick() }

        val left = TextView(this)
        left.text = title
        left.setTextColor(Color.WHITE)
        left.typeface = Typeface.MONOSPACE
        left.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        line.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val right = TextView(this)
        right.text = value
        right.setTextColor(0xFF8A8A8A.toInt())
        right.typeface = Typeface.MONOSPACE
        right.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        right.maxLines = 1
        right.ellipsize = android.text.TextUtils.TruncateAt.END
        right.maxWidth = dpI(170)
        line.addView(
            right,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        container.addView(line)

        val divider = View(this)
        divider.setBackgroundColor(0x22FFFFFF)
        container.addView(divider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1))
    }

    private fun onOff(value: Boolean): String = if (value) "ON" else "OFF"

    // ---- dialogs ----

    private fun choose(title: String, options: Array<String>, current: Int, onSelected: (Int) -> Unit) {
        AlertDialog.Builder(this, R.style.Theme_Neo_Dialog)
            .setTitle(title)
            .setSingleChoiceItems(options, current) { dialog, which ->
                onSelected(which)
                dialog.dismiss()
                build()
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun pickSlot(slot: Int, isDock: Boolean) {
        val title = (if (isDock) "DOCK " else "FAVOURITE ") + (slot + 1)
        AppPicker.show(this, title, apps, isDock) { result ->
            when (result) {
                PickResult.Clear -> {
                    if (isDock) prefs.setDock(slot, "") else prefs.setFavorite(slot, null)
                }
                PickResult.Auto -> prefs.setDock(slot, null)
                is PickResult.Chosen -> {
                    if (isDock) prefs.setDock(slot, result.app.packageName)
                    else prefs.setFavorite(slot, result.app.packageName)
                }
            }
            build()
        }
    }

    private fun editCity() {
        val input = EditText(this)
        input.setText(prefs.weatherCity)
        input.setSelection(input.text.length)
        input.setSingleLine(true)
        input.hint = "CITY NAME"
        input.setTextColor(Color.WHITE)
        input.setHintTextColor(0x88FFFFFF.toInt())
        input.typeface = Typeface.MONOSPACE

        val wrap = FrameLayout(this)
        wrap.setPadding(dpI(20), dpI(8), dpI(20), 0)
        wrap.addView(
            input,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        AlertDialog.Builder(this, R.style.Theme_Neo_Dialog)
            .setTitle("WEATHER CITY")
            .setView(wrap)
            .setPositiveButton("SAVE") { _, _ ->
                prefs.weatherCity = input.text.toString()
                build()
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun editHiddenApps() {
        if (apps.isEmpty()) {
            toast("Apps are still loading")
            return
        }
        val hidden = prefs.hiddenApps.toMutableSet()
        val labels = apps.map { it.label }.toTypedArray()
        val checked = BooleanArray(apps.size) { hidden.contains(apps[it].packageName) }
        AlertDialog.Builder(this, R.style.Theme_Neo_Dialog)
            .setTitle("HIDDEN APPS")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                val pkg = apps[which].packageName
                if (isChecked) hidden.add(pkg) else hidden.remove(pkg)
            }
            .setPositiveButton("DONE") { _, _ ->
                prefs.hiddenApps = hidden
                build()
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun confirmReset() {
        AlertDialog.Builder(this, R.style.Theme_Neo_Dialog)
            .setTitle("RESET")
            .setMessage("Reset all NEO Launcher settings to defaults?")
            .setPositiveButton("RESET") { _, _ ->
                prefs.reset()
                LaunchStats.clear(this)
                toast("Settings reset")
                build()
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            toast("Press the Home button and choose NEO Launcher > Always")
        }
    }
}
