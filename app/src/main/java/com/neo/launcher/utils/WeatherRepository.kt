package com.neo.launcher.utils

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.neo.launcher.models.WeatherSnapshot
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** Optional weather via the free Open-Meteo API (no API key, no location permission). */
object WeatherRepository {

    private const val OK_INTERVAL_MS = 30L * 60L * 1000L
    private const val RETRY_INTERVAL_MS = 5L * 60L * 1000L

    private val executor = ThreadPoolExecutor(
        1, 1, 20L, TimeUnit.SECONDS, LinkedBlockingQueue<Runnable>()
    ).apply { allowCoreThreadTimeOut(true) }

    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var inFlight = false

    fun needsRefresh(prefs: Prefs): Boolean {
        val city = prefs.weatherCity.trim()
        if (city.isEmpty()) return false
        val snapshot = prefs.getWeather()
        if (snapshot == null || !snapshot.city.equals(city, ignoreCase = true)) {
            return System.currentTimeMillis() - prefs.weatherAttempt > RETRY_INTERVAL_MS
        }
        val interval = if (prefs.weatherOk) OK_INTERVAL_MS else RETRY_INTERVAL_MS
        return System.currentTimeMillis() - prefs.weatherAttempt > interval
    }

    /** Fetches in the background; [onDone] runs on the main thread. */
    fun refresh(context: Context, onDone: () -> Unit) {
        if (inFlight) return
        val prefs = Prefs(context.applicationContext)
        val city = prefs.weatherCity.trim()
        if (city.isEmpty()) return
        inFlight = true
        executor.execute {
            val ok = try {
                fetch(prefs, city)
            } catch (e: Exception) {
                false
            }
            prefs.weatherOk = ok
            prefs.weatherAttempt = System.currentTimeMillis()
            inFlight = false
            handler.post { onDone() }
        }
    }

    private fun resolveGeo(prefs: Prefs, city: String): Pair<Double, Double>? {
        val saved = prefs.getGeo(city)
        if (saved != null) return saved
        val url = "https://geocoding-api.open-meteo.com/v1/search?count=1&language=en&format=json&name=" +
            URLEncoder.encode(city, "UTF-8")
        val body = httpGet(url) ?: return null
        val results = JSONObject(body).optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val first = results.getJSONObject(0)
        val lat = first.getDouble("latitude")
        val lon = first.getDouble("longitude")
        prefs.saveGeo(city, lat, lon)
        return Pair(lat, lon)
    }

    private fun fetch(prefs: Prefs, city: String): Boolean {
        val geo = resolveGeo(prefs, city) ?: return false
        val url = "https://api.open-meteo.com/v1/forecast?latitude=" + geo.first +
            "&longitude=" + geo.second + "&current=temperature_2m,weather_code&timezone=auto"
        val body = httpGet(url) ?: return false
        val current = JSONObject(body).optJSONObject("current") ?: return false
        val temp = current.getDouble("temperature_2m")
        val code = current.optInt("weather_code", -1)
        prefs.saveWeather(WeatherSnapshot(city, temp.roundToInt(), code, System.currentTimeMillis()))
        return true
    }

    private fun httpGet(urlString: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val conn = URL(urlString).openConnection() as HttpURLConnection
            connection = conn
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/json")
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                null
            } else {
                conn.inputStream.bufferedReader().use { it.readText() }
            }
        } catch (e: IOException) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** WMO weather interpretation codes -> short label. */
    fun conditionFor(code: Int): String = when (code) {
        0 -> "CLEAR"
        1, 2 -> "CLOUDY"
        3 -> "OVERCAST"
        45, 48 -> "FOG"
        in 51..57 -> "DRIZZLE"
        in 61..67 -> "RAIN"
        in 71..77 -> "SNOW"
        in 80..82 -> "SHOWERS"
        85, 86 -> "SNOW"
        in 95..99 -> "STORM"
        else -> "--"
    }
}
