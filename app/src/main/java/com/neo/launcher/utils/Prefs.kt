package com.neo.launcher.utils

import android.content.Context
import android.content.SharedPreferences
import android.text.format.DateFormat
import com.neo.launcher.models.WeatherSnapshot

class Prefs(context: Context) {

    private val appContext: Context = context.applicationContext
    private val sp: SharedPreferences =
        appContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    var clockStyle: Int
        get() = sp.getInt(K_CLOCK_STYLE, 0).coerceIn(0, 3)
        set(value) { sp.edit().putInt(K_CLOCK_STYLE, value).apply() }

    var clock24: Boolean
        get() = if (sp.contains(K_CLOCK_24)) sp.getBoolean(K_CLOCK_24, true)
        else DateFormat.is24HourFormat(appContext)
        set(value) { sp.edit().putBoolean(K_CLOCK_24, value).apply() }

    var showDate: Boolean
        get() = sp.getBoolean(K_SHOW_DATE, true)
        set(value) { sp.edit().putBoolean(K_SHOW_DATE, value).apply() }

    /** 0 = pure black, 1 = system wallpaper. */
    var wallpaperMode: Int
        get() = sp.getInt(K_WALLPAPER, 0).coerceIn(0, 1)
        set(value) { sp.edit().putInt(K_WALLPAPER, value).apply() }

    var weatherEnabled: Boolean
        get() = sp.getBoolean(K_WEATHER_ON, true)
        set(value) { sp.edit().putBoolean(K_WEATHER_ON, value).apply() }

    var weatherCity: String
        get() = sp.getString(K_WEATHER_CITY_SETTING, "") ?: ""
        set(value) {
            sp.edit()
                .putString(K_WEATHER_CITY_SETTING, value.trim())
                .remove(K_W_ATTEMPT)
                .remove(K_W_OK)
                .apply()
        }

    var iconSizeIndex: Int
        get() = sp.getInt(K_ICON_SIZE, 1).coerceIn(0, 2)
        set(value) { sp.edit().putInt(K_ICON_SIZE, value).apply() }

    var gridSpacingIndex: Int
        get() = sp.getInt(K_GRID_SPACING, 1).coerceIn(0, 2)
        set(value) { sp.edit().putInt(K_GRID_SPACING, value).apply() }

    var monochromeIcons: Boolean
        get() = sp.getBoolean(K_MONO_ICONS, true)
        set(value) { sp.edit().putBoolean(K_MONO_ICONS, value).apply() }

    var hiddenApps: Set<String>
        get() = HashSet(sp.getStringSet(K_HIDDEN, null) ?: emptySet<String>())
        set(value) { sp.edit().putStringSet(K_HIDDEN, HashSet(value)).apply() }

    /** Favourite slot: null/empty means empty slot. */
    fun getFavorite(slot: Int): String? = sp.getString("fav_$slot", null)

    fun setFavorite(slot: Int, packageName: String?) {
        val e = sp.edit()
        if (packageName == null) e.remove("fav_$slot") else e.putString("fav_$slot", packageName)
        e.apply()
    }

    /** Dock slot: null = automatic default app, "" = explicitly empty, otherwise a package name. */
    fun getDock(slot: Int): String? = sp.getString("dock_$slot", null)

    fun setDock(slot: Int, packageName: String?) {
        val e = sp.edit()
        if (packageName == null) e.remove("dock_$slot") else e.putString("dock_$slot", packageName)
        e.apply()
    }

    var widgetCalendar: Boolean
        get() = sp.getBoolean("widget_calendar", true)
        set(value) { sp.edit().putBoolean("widget_calendar", value).apply() }

    var widgetYear: Boolean
        get() = sp.getBoolean("widget_year", true)
        set(value) { sp.edit().putBoolean("widget_year", value).apply() }

    var widgetSystem: Boolean
        get() = sp.getBoolean("widget_system", true)
        set(value) { sp.edit().putBoolean("widget_system", value).apply() }

    var widgetNote: Boolean
        get() = sp.getBoolean("widget_note", true)
        set(value) { sp.edit().putBoolean("widget_note", value).apply() }

    var widgetStopwatch: Boolean
        get() = sp.getBoolean("widget_stopwatch", true)
        set(value) { sp.edit().putBoolean("widget_stopwatch", value).apply() }

    var noteText: String
        get() = sp.getString("note_text", "") ?: ""
        set(value) { sp.edit().putString("note_text", value).apply() }

    var frequentApps: Boolean
        get() = sp.getBoolean("frequent_apps", true)
        set(value) { sp.edit().putBoolean("frequent_apps", value).apply() }

    var accentIndex: Int
        get() = sp.getInt("accent", 0).coerceIn(0, 3)
        set(value) { sp.edit().putInt("accent", value).apply() }

    val accentColor: Int
        get() = ACCENT_COLORS[accentIndex]

    // ---- weather cache ----

    var weatherAttempt: Long
        get() = sp.getLong(K_W_ATTEMPT, 0L)
        set(value) { sp.edit().putLong(K_W_ATTEMPT, value).apply() }

    var weatherOk: Boolean
        get() = sp.getBoolean(K_W_OK, false)
        set(value) { sp.edit().putBoolean(K_W_OK, value).apply() }

    fun getWeather(): WeatherSnapshot? {
        if (!sp.getBoolean(K_W_HAS, false)) return null
        return WeatherSnapshot(
            sp.getString(K_W_CITY, "") ?: "",
            sp.getInt(K_W_TEMP, 0),
            sp.getInt(K_W_CODE, -1),
            sp.getLong(K_W_TIME, 0L)
        )
    }

    fun saveWeather(s: WeatherSnapshot) {
        sp.edit()
            .putBoolean(K_W_HAS, true)
            .putString(K_W_CITY, s.city)
            .putInt(K_W_TEMP, s.tempC)
            .putInt(K_W_CODE, s.code)
            .putLong(K_W_TIME, s.timeMs)
            .apply()
    }

    fun getGeo(city: String): Pair<Double, Double>? {
        val saved = sp.getString(K_GEO_CITY, null) ?: return null
        if (!saved.equals(city, ignoreCase = true)) return null
        val lat = sp.getString(K_GEO_LAT, null)?.toDoubleOrNull() ?: return null
        val lon = sp.getString(K_GEO_LON, null)?.toDoubleOrNull() ?: return null
        return Pair(lat, lon)
    }

    fun saveGeo(city: String, lat: Double, lon: Double) {
        sp.edit()
            .putString(K_GEO_CITY, city)
            .putString(K_GEO_LAT, lat.toString())
            .putString(K_GEO_LON, lon.toString())
            .apply()
    }

    fun reset() {
        sp.edit().clear().apply()
    }

    companion object {
        private const val FILE_NAME = "neo_prefs"

        /** Icon sizes in dp for Small / Medium / Large. */
        val ICON_DP = intArrayOf(40, 48, 56)
        val ICON_NAMES = arrayOf("SMALL", "MEDIUM", "LARGE")

        /** Vertical grid padding in dp for Compact / Normal / Wide. */
        val SPACING_DP = intArrayOf(4, 10, 18)
        val SPACING_NAMES = arrayOf("COMPACT", "NORMAL", "WIDE")

        val ACCENT_NAMES = arrayOf("WHITE", "RED", "AMBER", "GREEN")
        val ACCENT_COLORS = intArrayOf(
            0xFFFFFFFF.toInt(), 0xFFFF3B30.toInt(), 0xFFFFB300.toInt(), 0xFF34C759.toInt()
        )

        private const val K_CLOCK_STYLE = "clock_style"
        private const val K_CLOCK_24 = "clock_24"
        private const val K_SHOW_DATE = "show_date"
        private const val K_WALLPAPER = "wallpaper_mode"
        private const val K_WEATHER_ON = "weather_on"
        private const val K_WEATHER_CITY_SETTING = "weather_city"
        private const val K_ICON_SIZE = "icon_size"
        private const val K_GRID_SPACING = "grid_spacing"
        private const val K_MONO_ICONS = "mono_icons"
        private const val K_HIDDEN = "hidden_apps"
        private const val K_W_HAS = "w_has"
        private const val K_W_CITY = "w_city"
        private const val K_W_TEMP = "w_temp"
        private const val K_W_CODE = "w_code"
        private const val K_W_TIME = "w_time"
        private const val K_W_ATTEMPT = "w_attempt"
        private const val K_W_OK = "w_ok"
        private const val K_GEO_CITY = "geo_city"
        private const val K_GEO_LAT = "geo_lat"
        private const val K_GEO_LON = "geo_lon"
    }
}
