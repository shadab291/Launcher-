package com.example.minlauncher

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class MainActivity : Activity() {

    private data class App(val label: String, val pkg: String)

    private lateinit var prefs: SharedPreferences
    private lateinit var root: FrameLayout
    private lateinit var drawer: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var search: EditText
    private var apps = listOf<App>()
    private var showAll = false
    private var drawerOpen = false
    private var atTop = true
    private lateinit var gestures: GestureDetector

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("launcher", MODE_PRIVATE)
        val match = ViewGroup.LayoutParams.MATCH_PARENT

        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }

        // ---- Home: just a clock and a date ----
        val home = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(32), 0, dp(32), dp(64))
        }
        home.addView(TextClock(this).apply {
            format12Hour = "h:mm"
            format24Hour = "HH:mm"
            textSize = 64f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
        })
        home.addView(TextClock(this).apply {
            format12Hour = "EEEE, d MMMM"
            format24Hour = "EEEE, d MMMM"
            textSize = 16f
            setTextColor(0xFFAAAAAA.toInt())
        })

        gestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (abs(vy) <= abs(vx)) return false
                if (!drawerOpen && vy < -800) { openDrawer(); return true }
                if (drawerOpen && vy > 1500 && atTop) { closeDrawer(); return true }
                return false
            }
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (drawerOpen) return false
                startActivity(Intent(this@MainActivity, ClockActivity::class.java))
                return true
            }
        })

        // ---- Drawer: search + favorites + recents ----
        drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(dp(24), dp(16), dp(24), 0)
            visibility = View.GONE
            isClickable = true
        }
        search = EditText(this).apply {
            hint = "Search apps"
            setHintTextColor(0xFF666666.toInt())
            setTextColor(Color.WHITE)
            textSize = 18f
            setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_DONE
            background = null
            setPadding(0, dp(12), 0, dp(12))
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { rebuild() }
        })
        search.setOnEditorActionListener { _, _, _ ->
            val q = search.text.toString().trim().lowercase()
            val m = if (q.isEmpty()) emptyList() else matches(q)
            if (m.isNotEmpty()) launch(m.first())
            true
        }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(list)
        }
        drawer.addView(search, LinearLayout.LayoutParams(match, ViewGroup.LayoutParams.WRAP_CONTENT))
        drawer.addView(scroll, LinearLayout.LayoutParams(match, 0, 1f))

        root.addView(home, FrameLayout.LayoutParams(match, match))
        root.addView(drawer, FrameLayout.LayoutParams(match, match))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        loadApps()
        rebuild()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) atTop = scroll.scrollY == 0
        gestures.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onStop() {
        super.onStop()
        closeDrawer(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        closeDrawer()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (drawerOpen) closeDrawer()
        // On a launcher, Back on the home screen does nothing.
    }

    // ---- Data ----
    @Suppress("DEPRECATION")
    private fun loadApps() {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(i, 0)
            .map { App(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
            .filter { it.pkg != packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    private fun matches(q: String) = apps.filter { it.label.lowercase().contains(q) }

    private fun favorites(): List<App> {
        val set = prefs.getStringSet("fav", emptySet()) ?: emptySet()
        return apps.filter { it.pkg in set }
    }

    private fun recents(): List<App> =
        (prefs.getString("recent", "") ?: "").split(",")
            .filter { it.isNotEmpty() }
            .mapNotNull { p -> apps.find { it.pkg == p } }
            .take(6)

    private fun toggleFav(app: App) {
        val s = HashSet(prefs.getStringSet("fav", emptySet()) ?: emptySet())
        val added = s.add(app.pkg)
        if (!added) s.remove(app.pkg)
        prefs.edit().putStringSet("fav", s).apply()
        Toast.makeText(this, if (added) "Added to favorites" else "Removed from favorites", Toast.LENGTH_SHORT).show()
        rebuild()
    }

    private fun launch(app: App) {
        val old = (prefs.getString("recent", "") ?: "").split(",").filter { it.isNotEmpty() && it != app.pkg }
        prefs.edit().putString("recent", (listOf(app.pkg) + old).take(10).joinToString(",")).apply()
        closeDrawer(false)
        packageManager.getLaunchIntentForPackage(app.pkg)?.let { startActivity(it) }
    }

    // ---- UI ----
    private fun label(t: String, size: Float, color: Int) = TextView(this).apply {
        text = t
        textSize = size
        setTextColor(color)
    }

    private fun row(app: App) = label(app.label, 22f, Color.WHITE).apply {
        setPadding(0, dp(12), 0, dp(12))
        setOnClickListener { launch(app) }
        setOnLongClickListener { toggleFav(app); true }
    }

    private fun header(t: String) = label(t, 12f, 0xFF888888.toInt()).apply {
        setPadding(0, dp(20), 0, dp(4))
        setAllCaps(true)
    }

    private fun rebuild() {
        list.removeAllViews()
        val q = search.text.toString().trim().lowercase()
        if (q.isNotEmpty()) { matches(q).forEach { list.addView(row(it)) }; return }
        if (showAll) { apps.forEach { list.addView(row(it)) }; return }

        val favs = favorites()
        if (favs.isNotEmpty()) {
            list.addView(header("Favorites"))
            favs.forEach { list.addView(row(it)) }
        }
        val rec = recents().filter { r -> favs.none { it.pkg == r.pkg } }
        if (rec.isNotEmpty()) {
            list.addView(header("Recent"))
            rec.forEach { list.addView(row(it)) }
        }
        if (favs.isEmpty() && rec.isEmpty()) {
            list.addView(label("Apps you open appear here.\nLong-press an app to favorite it.", 14f, 0xFF888888.toInt()).apply {
                setPadding(0, dp(20), 0, dp(8))
            })
        }
        list.addView(label("All apps", 16f, 0xFFAAAAAA.toInt()).apply {
            setPadding(0, dp(28), 0, dp(28))
            setOnClickListener { showAll = true; rebuild() }
        })
    }

    private fun openDrawer() {
        if (drawerOpen) return
        drawerOpen = true
        rebuild()
        drawer.visibility = View.VISIBLE
        drawer.translationY = root.height.toFloat()
        drawer.animate().translationY(0f).setDuration(200).start()
    }

    private fun closeDrawer(animate: Boolean = true) {
        if (!drawerOpen) return
        drawerOpen = false
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(search.windowToken, 0)
        search.setText("")
        showAll = false
        if (animate) {
            drawer.animate().translationY(root.height.toFloat()).setDuration(180)
                .withEndAction { if (!drawerOpen) drawer.visibility = View.GONE }.start()
        } else {
            drawer.animate().cancel()
            drawer.visibility = View.GONE
        }
    }
}
