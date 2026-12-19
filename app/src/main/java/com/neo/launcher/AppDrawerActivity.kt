package com.neo.launcher

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.neo.launcher.adapters.AppAdapter
import com.neo.launcher.models.AppInfo
import com.neo.launcher.utils.AppRepository
import com.neo.launcher.utils.IconLoader
import com.neo.launcher.utils.LaunchStats
import com.neo.launcher.utils.PackageChangeReceiver
import com.neo.launcher.utils.Prefs
import com.neo.launcher.utils.dpF
import com.neo.launcher.utils.dpI
import com.neo.launcher.utils.toast
import com.neo.launcher.widgets.AlphabetIndexView
import com.neo.launcher.widgets.DotMatrixView
import java.util.Locale
import kotlin.math.abs

class AppDrawerActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var searchInput: EditText
    private lateinit var titleView: DotMatrixView
    private lateinit var recycler: RecyclerView
    private lateinit var gridManager: GridLayoutManager
    private lateinit var adapter: AppAdapter
    private lateinit var frequentSection: View
    private lateinit var frequentRow: LinearLayout
    private lateinit var alphaIndex: AlphabetIndexView
    private lateinit var letterBubble: DotMatrixView
    private lateinit var gestureDetector: GestureDetector

    private var allApps: List<AppInfo> = emptyList()
    private var shown: List<AppInfo> = emptyList()
    private var startedAtTop = false
    private val packageReceiver = PackageChangeReceiver { loadApps() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_drawer)
        prefs = Prefs(this)

        titleView = findViewById(R.id.drawer_title)
        titleView.cellSizePx = dpF(3f)
        searchInput = findViewById(R.id.search_input)
        recycler = findViewById(R.id.app_list)
        frequentSection = findViewById(R.id.frequent_section)
        frequentRow = findViewById(R.id.frequent_row)
        alphaIndex = findViewById(R.id.alpha_index)
        letterBubble = findViewById(R.id.letter_bubble)
        letterBubble.cellSizePx = dpF(14f)
        val frequentTitle: DotMatrixView = findViewById(R.id.frequent_title)
        frequentTitle.cellSizePx = dpF(2.2f)
        frequentTitle.dotColor = 0x99FFFFFF.toInt()
        frequentTitle.text = "FREQUENT"

        val iconPx = dpI(Prefs.ICON_DP[prefs.iconSizeIndex])
        val padPx = dpI(Prefs.SPACING_DP[prefs.gridSpacingIndex])
        val span = ((resources.displayMetrics.widthPixels - dpI(36)) / (iconPx + dpI(28))).coerceIn(3, 6)

        adapter = AppAdapter(
            iconPx, padPx, prefs.monochromeIcons, span,
            { app, view -> launchAndClose(app, view) },
            { app -> showAppMenu(app) }
        )
        adapter.playEntrance = true
        gridManager = GridLayoutManager(this, span)
        recycler.layoutManager = gridManager
        recycler.setHasFixedSize(true)
        recycler.adapter = adapter
        recycler.postDelayed({ adapter.playEntrance = false }, 900L)
        recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) hideKeyboard()
            }
        })

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                applyFilter()
            }
        })
        searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_SEARCH) {
                val first = shown.firstOrNull()
                if (first != null) launchAndClose(first, searchInput)
                true
            } else {
                false
            }
        }

        alphaIndex.onLetter = { ch ->
            hideKeyboard()
            gridManager.scrollToPositionWithOffset(positionFor(ch), 0)
            showBubble(ch)
        }
        alphaIndex.onRelease = { hideBubble() }

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                val start = e1 ?: return false
                val dy = e2.y - start.y
                val dx = e2.x - start.x
                if (startedAtTop && !alphaIndex.touching && dy > dpI(100) &&
                    abs(dy) > abs(dx) * 1.5f && velocityY > 600f
                ) {
                    finish()
                    return true
                }
                return false
            }
        })
    }

    override fun onStart() {
        super.onStart()
        packageReceiver.register(this)
        loadApps()
    }

    override fun onStop() {
        packageReceiver.unregister(this)
        super.onStop()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            startedAtTop = !recycler.canScrollVertically(-1)
        }
        gestureDetector.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    @Suppress("DEPRECATION")
    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.stay, R.anim.slide_down_out)
    }

    private fun loadApps() {
        AppRepository.loadApps(this) { list ->
            if (!isFinishing && !isDestroyed) {
                allApps = list
                applyFilter()
            }
        }
    }

    private fun applyFilter() {
        val query = searchInput.text.toString().trim().lowercase(Locale.getDefault())
        val hidden = prefs.hiddenApps
        val visible = allApps.filter { !hidden.contains(it.packageName) }
        shown = if (query.isEmpty()) {
            visible
        } else {
            visible
                .filter { it.labelLower.contains(query) || it.initials.startsWith(query) }
                .sortedBy { if (it.labelLower.startsWith(query)) 0 else 1 }
        }
        adapter.submit(shown)
        titleView.text = if (query.isNotEmpty() && shown.isEmpty()) "NO MATCH" else "APPS " + shown.size
        alphaIndex.visibility = if (query.isEmpty() && shown.size > 12) View.VISIBLE else View.GONE
        renderFrequent(query, visible)
    }

    private fun renderFrequent(query: String, visible: List<AppInfo>) {
        if (query.isNotEmpty() || !prefs.frequentApps) {
            frequentSection.visibility = View.GONE
            return
        }
        val items = LaunchStats.top(this, visible, 4, emptySet())
        frequentRow.removeAllViews()
        if (items.isEmpty()) {
            frequentSection.visibility = View.GONE
            return
        }
        frequentSection.visibility = View.VISIBLE
        val iconPx = dpI(Prefs.ICON_DP[prefs.iconSizeIndex])
        for (i in 0 until 4) {
            val app = items.getOrNull(i)
            if (app == null) {
                frequentRow.addView(Space(this), LinearLayout.LayoutParams(0, 1, 1f))
                continue
            }
            val tile = layoutInflater.inflate(R.layout.item_shortcut, frequentRow, false)
            val icon = tile.findViewById<ImageView>(R.id.shortcut_icon)
            val label = tile.findViewById<TextView>(R.id.shortcut_label)
            icon.layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
            if (prefs.monochromeIcons) icon.setColorFilter(IconLoader.monoFilter) else icon.clearColorFilter()
            IconLoader.load(app, iconPx, icon)
            label.text = app.label
            tile.setOnClickListener { launchAndClose(app, tile) }
            tile.setOnLongClickListener {
                showAppMenu(app)
                true
            }
            frequentRow.addView(tile)
        }
    }

    // ---- fast scroll ----

    private fun keyOf(label: String): Char {
        val c = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
        return if (c in 'A'..'Z') c else '#'
    }

    private fun positionFor(ch: Char): Int {
        if (shown.isEmpty()) return 0
        if (ch == '#') {
            val idx = shown.indexOfFirst { keyOf(it.label) == '#' }
            return if (idx >= 0) idx else 0
        }
        val idx = shown.indexOfFirst {
            val k = keyOf(it.label)
            k != '#' && k >= ch
        }
        return if (idx >= 0) idx else shown.size - 1
    }

    private fun showBubble(ch: Char) {
        letterBubble.text = ch.toString()
        if (letterBubble.visibility != View.VISIBLE) {
            letterBubble.animate().cancel()
            letterBubble.alpha = 0f
            letterBubble.visibility = View.VISIBLE
            letterBubble.animate().alpha(1f).setDuration(80L).start()
        }
    }

    private fun hideBubble() {
        letterBubble.animate().alpha(0f).setDuration(180L).withEndAction {
            letterBubble.visibility = View.GONE
        }.start()
    }

    // ---- actions ----

    private fun launchAndClose(app: AppInfo, anchor: View) {
        val options = ActivityOptions.makeScaleUpAnimation(anchor, 0, 0, anchor.width, anchor.height)
        if (AppRepository.launch(this, app, options.toBundle())) {
            finish()
        } else {
            toast("Unable to open " + app.label)
        }
    }

    private fun showAppMenu(app: AppInfo) {
        val items = arrayOf("ADD TO FAVOURITES", "HIDE FROM DRAWER", "APP INFO")
        AlertDialog.Builder(this, R.style.Theme_Neo_Dialog)
            .setTitle(app.label)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> addToFavourites(app)
                    1 -> {
                        prefs.hiddenApps = prefs.hiddenApps + app.packageName
                        applyFilter()
                    }
                    else -> openAppInfo(app)
                }
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun addToFavourites(app: AppInfo) {
        for (slot in 0 until 4) {
            if (prefs.getFavorite(slot).isNullOrEmpty()) {
                prefs.setFavorite(slot, app.packageName)
                toast(app.label + " added to favourites")
                return
            }
        }
        toast("Favourites are full. Clear a slot in Settings.")
    }

    private fun openAppInfo(app: AppInfo) {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", app.packageName, null)
                )
            )
        } catch (e: Exception) {
            toast("App info is not available")
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(searchInput.windowToken, 0)
        searchInput.clearFocus()
    }
}
