package com.neo.launcher

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.BatteryManager
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.neo.launcher.models.AppInfo
import com.neo.launcher.utils.AppPicker
import com.neo.launcher.utils.AppRepository
import com.neo.launcher.utils.DefaultApps
import com.neo.launcher.utils.IconLoader
import com.neo.launcher.utils.PackageChangeReceiver
import com.neo.launcher.utils.PickResult
import com.neo.launcher.utils.Prefs
import com.neo.launcher.utils.Wallpapers
import com.neo.launcher.utils.WeatherRepository
import com.neo.launcher.utils.dpF
import com.neo.launcher.utils.dpI
import com.neo.launcher.utils.toast
import com.neo.launcher.widgets.ClockWidget
import com.neo.launcher.widgets.DotMatrixView
import com.neo.launcher.widgets.PageDotsView
import com.neo.launcher.widgets.WeatherWidget
import com.neo.launcher.widgets.WidgetsPage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class HomeActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var scrim: View
    private lateinit var homeContent: View
    private lateinit var widgetsPage: WidgetsPage
    private lateinit var pageDots: PageDotsView
    private lateinit var dateView: DotMatrixView
    private lateinit var batteryView: DotMatrixView
    private lateinit var clockWidget: ClockWidget
    private lateinit var weatherWidget: WeatherWidget
    private lateinit var favoritesRow: LinearLayout
    private lateinit var dockRow: LinearLayout
    private lateinit var gestureDetector: GestureDetector

    private var apps: List<AppInfo> = emptyList()
    private var downX = 0f
    private var downY = 0f
    private var receiversRegistered = false
    private val dateFormat = SimpleDateFormat("EEE d MMM", Locale.ENGLISH)

    // pager state: page 0 = home, page 1 = widgets. pageOffset is the translation of page 0 (0 .. -width).
    private var page = 0
    private var pageOffset = 0f
    private var dragging = false
    private var cancelSent = false
    private var velocityTracker: VelocityTracker? = null
    private var settleAnimator: ValueAnimator? = null
    private var touchSlop = 0

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            renderClock()
            renderDate()
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateBattery(intent)
        }
    }

    private val packageReceiver = PackageChangeReceiver { reloadApps() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)
        prefs = Prefs(this)
        touchSlop = ViewConfiguration.get(this).scaledTouchSlop

        scrim = findViewById(R.id.home_scrim)
        homeContent = findViewById(R.id.home_content)
        widgetsPage = findViewById(R.id.widgets_page)
        pageDots = findViewById(R.id.page_dots)
        dateView = findViewById(R.id.date_view)
        batteryView = findViewById(R.id.battery_view)
        clockWidget = findViewById(R.id.clock_widget)
        weatherWidget = findViewById(R.id.weather_widget)
        favoritesRow = findViewById(R.id.favorites_row)
        dockRow = findViewById(R.id.dock_row)

        dateView.cellSizePx = dpF(3f)
        batteryView.cellSizePx = dpF(3f)
        dateView.dotColor = 0xCCFFFFFF.toInt()
        batteryView.dotColor = 0xCCFFFFFF.toInt()
        applyOffset()

        weatherWidget.setOnClickListener {
            if (prefs.weatherCity.isBlank()) {
                openSettings()
            } else {
                maybeRefreshWeather(true)
            }
        }

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                downX = e.rawX
                downY = e.rawY
                return true
            }

            override fun onScroll(
                e1: MotionEvent?,
                e2: MotionEvent,
                distanceX: Float,
                distanceY: Float
            ): Boolean {
                if (!dragging) {
                    val start = e1 ?: return false
                    val dx = e2.x - start.x
                    val dy = e2.y - start.y
                    if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.3f) {
                        dragging = true
                        settleAnimator?.cancel()
                    } else {
                        return false
                    }
                }
                pageOffset = (pageOffset - distanceX).coerceIn(-pageWidth(), 0f)
                applyOffset()
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                val start = e1 ?: return false
                val dy = e2.y - start.y
                val dx = e2.x - start.x
                if (page == 0 && !dragging && pageOffset == 0f &&
                    dy < -dpI(80) && abs(dy) > abs(dx) * 1.5f && abs(velocityY) > 300f
                ) {
                    openDrawer()
                    return true
                }
                return false
            }

            override fun onLongPress(e: MotionEvent) {
                if (page == 0 && !dragging && pageOffset == 0f &&
                    !isInside(favoritesRow, downX, downY) && !isInside(dockRow, downX, downY)
                ) {
                    showMenu()
                }
            }
        })

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Back returns from the widgets page; on the home page it does nothing.
                if (page == 1) animateTo(0)
            }
        })
    }

    override fun onStart() {
        super.onStart()
        registerReceivers()
        applyPrefs()
        widgetsPage.refresh()
        reloadApps()
    }

    override fun onStop() {
        unregisterReceivers()
        widgetsPage.suspendUpdates()
        super.onStop()
    }

    override fun onDestroy() {
        settleAnimator?.cancel()
        velocityTracker?.recycle()
        velocityTracker = null
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (page != 0) animateTo(0)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) IconLoader.clear()
    }

    // ---- touch + pager ----

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            velocityTracker?.recycle()
            velocityTracker = VelocityTracker.obtain()
            dragging = false
            cancelSent = false
        }
        velocityTracker?.addMovement(ev)
        gestureDetector.onTouchEvent(ev)

        if (dragging) {
            if (!cancelSent) {
                val cancel = MotionEvent.obtain(ev)
                cancel.action = MotionEvent.ACTION_CANCEL
                super.dispatchTouchEvent(cancel)
                cancel.recycle()
                cancelSent = true
            }
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                var vx = 0f
                val vt = velocityTracker
                if (vt != null) {
                    vt.computeCurrentVelocity(1000)
                    vx = vt.xVelocity
                }
                dragging = false
                cancelSent = false
                val w = pageWidth()
                val target = when {
                    vx < -900f -> 1
                    vx > 900f -> 0
                    pageOffset < -w / 2f -> 1
                    else -> 0
                }
                animateTo(target)
            }
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun pageWidth(): Float = resources.displayMetrics.widthPixels.toFloat()

    private fun applyOffset() {
        val w = pageWidth()
        val progress = if (w > 0f) -pageOffset / w else 0f
        homeContent.translationX = pageOffset
        homeContent.alpha = 1f - 0.5f * progress
        widgetsPage.translationX = pageOffset + w
        widgetsPage.alpha = 0.5f + 0.5f * progress
        widgetsPage.visibility = if (progress > 0.001f) View.VISIBLE else View.INVISIBLE
        pageDots.position = progress
    }

    private fun animateTo(target: Int) {
        page = target
        settleAnimator?.cancel()
        val animator = ValueAnimator.ofFloat(pageOffset, -target * pageWidth())
        animator.duration = 240L
        animator.interpolator = DecelerateInterpolator(1.6f)
        animator.addUpdateListener {
            pageOffset = it.animatedValue as Float
            applyOffset()
        }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (page == 1) {
                    widgetsPage.refresh()
                    widgetsPage.resumeUpdates()
                }
            }
        })
        animator.start()
        settleAnimator = animator
    }

    // ---- receivers ----

    private fun registerReceivers() {
        if (receiversRegistered) return
        // These are protected system broadcasts, so exported registration cannot be spoofed by other apps.
        val timeFilter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        ContextCompat.registerReceiver(this, timeReceiver, timeFilter, ContextCompat.RECEIVER_EXPORTED)
        val sticky = ContextCompat.registerReceiver(
            this, batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
        updateBattery(sticky)
        packageReceiver.register(this)
        receiversRegistered = true
    }

    private fun unregisterReceivers() {
        if (!receiversRegistered) return
        try {
            unregisterReceiver(timeReceiver)
            unregisterReceiver(batteryReceiver)
        } catch (e: IllegalArgumentException) {
            // already unregistered
        }
        packageReceiver.unregister(this)
        receiversRegistered = false
    }

    // ---- rendering ----

    private fun applyPrefs() {
        if (prefs.wallpaperMode == 1) {
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            scrim.visibility = View.VISIBLE
        } else {
            window.setBackgroundDrawable(ColorDrawable(Color.BLACK))
            scrim.visibility = View.GONE
        }
        renderClock()
        renderDate()
        renderWeather()
        maybeRefreshWeather(false)
    }

    private fun renderClock() {
        val available = resources.displayMetrics.widthPixels - 2 * dpI(24)
        clockWidget.render(prefs.clockStyle, prefs.clock24, available)
    }

    private fun renderDate() {
        if (prefs.showDate) {
            dateView.visibility = View.VISIBLE
            dateView.text = dateFormat.format(Date())
        } else {
            dateView.visibility = View.GONE
        }
    }

    private fun updateBattery(intent: Intent?) {
        if (intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return
        val percent = level * 100 / scale
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        batteryView.dotColor = if (charging) prefs.accentColor else 0xCCFFFFFF.toInt()
        batteryView.text = (if (charging) "CHG " else "BAT ") + percent + "%"
    }

    private fun renderWeather() {
        if (!prefs.weatherEnabled) {
            weatherWidget.visibility = View.GONE
            return
        }
        weatherWidget.visibility = View.VISIBLE
        val status = when {
            prefs.weatherAttempt == 0L -> 0
            prefs.weatherOk -> 1
            else -> 2
        }
        weatherWidget.render(prefs.getWeather(), prefs.weatherCity, status)
    }

    private fun maybeRefreshWeather(force: Boolean) {
        if (!prefs.weatherEnabled || prefs.weatherCity.isBlank()) return
        if (force || WeatherRepository.needsRefresh(prefs)) {
            if (force) toast("Updating weather")
            WeatherRepository.refresh(this) {
                if (!isFinishing && !isDestroyed) renderWeather()
            }
        }
    }

    private fun reloadApps() {
        AppRepository.loadApps(this) { list ->
            if (!isFinishing && !isDestroyed) {
                apps = list
                renderShortcuts()
            }
        }
    }

    private fun renderShortcuts() {
        favoritesRow.removeAllViews()
        dockRow.removeAllViews()
        for (slot in 0 until 4) {
            val favPkg = prefs.getFavorite(slot)
            addTile(favoritesRow, AppRepository.findByPackage(apps, favPkg), false, slot)

            val raw = prefs.getDock(slot)
            val dockPkg = if (raw == null) DefaultApps.resolveDockDefault(this, slot) else raw
            addTile(dockRow, AppRepository.findByPackage(apps, dockPkg), true, slot)
        }
    }

    private fun addTile(row: LinearLayout, app: AppInfo?, isDock: Boolean, slot: Int) {
        val tile = layoutInflater.inflate(R.layout.item_shortcut, row, false)
        val icon = tile.findViewById<ImageView>(R.id.shortcut_icon)
        val label = tile.findViewById<TextView>(R.id.shortcut_label)
        val iconPx = dpI(Prefs.ICON_DP[prefs.iconSizeIndex])
        icon.layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)

        if (app != null) {
            icon.alpha = 1f
            if (prefs.monochromeIcons) icon.setColorFilter(IconLoader.monoFilter) else icon.clearColorFilter()
            IconLoader.load(app, iconPx, icon)
            label.text = app.label
            tile.contentDescription = app.label
        } else {
            icon.clearColorFilter()
            icon.setImageResource(R.drawable.ic_add)
            icon.alpha = 0.35f
            label.text = if (isDock) "" else "ADD"
            label.alpha = 0.5f
            tile.contentDescription = getString(R.string.add_app)
        }
        label.visibility = if (isDock) View.GONE else View.VISIBLE

        tile.setOnClickListener {
            if (app == null) pickApp(isDock, slot) else launchApp(app, tile)
        }
        tile.setOnLongClickListener {
            pickApp(isDock, slot)
            true
        }
        row.addView(tile)
    }

    // ---- actions ----

    private fun launchApp(app: AppInfo, anchor: View) {
        val options = ActivityOptions.makeScaleUpAnimation(anchor, 0, 0, anchor.width, anchor.height)
        if (!AppRepository.launch(this, app, options.toBundle())) toast("Unable to open " + app.label)
    }

    private fun pickApp(isDock: Boolean, slot: Int) {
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
            renderShortcuts()
        }
    }

    private fun openDrawer() {
        val options = ActivityOptions.makeCustomAnimation(this, R.anim.slide_up_in, R.anim.stay)
        startActivity(Intent(this, AppDrawerActivity::class.java), options.toBundle())
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    private fun showMenu() {
        val items = arrayOf("LAUNCHER SETTINGS", "WIDGETS", "WALLPAPER", "REFRESH WEATHER")
        AlertDialog.Builder(this, R.style.Theme_Neo_Dialog)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> openSettings()
                    1 -> animateTo(1)
                    2 -> Wallpapers.openPicker(this)
                    else -> maybeRefreshWeather(true)
                }
            }
            .show()
    }

    private fun isInside(view: View, rawX: Float, rawY: Float): Boolean {
        val rect = Rect()
        if (!view.getGlobalVisibleRect(rect)) return false
        return rect.contains(rawX.toInt(), rawY.toInt())
    }
}
