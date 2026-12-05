package com.example.minlauncher

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextClock
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Full-screen dim clock. Tap to change style, Back to exit. Not a true system AOD. */
class ClockActivity : Activity() {

    private lateinit var holder: FrameLayout
    private val handler = Handler(Looper.getMainLooper())
    private var style = 0
    private val styleCount = 4

    // Nudges the clock every minute to reduce OLED burn-in.
    private val shift = object : Runnable {
        override fun run() {
            val d = (24 * resources.displayMetrics.density).toInt()
            holder.translationX = Random.nextInt(-d, d + 1).toFloat()
            holder.translationY = Random.nextInt(-d, d + 1).toFloat()
            handler.postDelayed(this, 60_000)
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = 0.1f }
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }

        val prefs = getSharedPreferences("launcher", MODE_PRIVATE)
        style = prefs.getInt("clock_style", 0) % styleCount

        holder = FrameLayout(this)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        root.addView(holder, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        root.setOnClickListener {
            style = (style + 1) % styleCount
            prefs.edit().putInt("clock_style", style).apply()
            render()
        }
        render()
        setContentView(root)
        handler.postDelayed(shift, 60_000)
    }

    override fun onDestroy() {
        handler.removeCallbacks(shift)
        super.onDestroy()
    }

    private fun tc(f12: String, f24: String, size: Float, color: Int) = TextClock(this).apply {
        format12Hour = f12
        format24Hour = f24
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(color)
        typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
    }

    private fun column(vararg views: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        views.forEach { addView(it) }
    }

    private fun render() {
        holder.removeAllViews()
        val v: View = when (style) {
            0 -> tc("h:mm", "HH:mm", 96f, Color.WHITE)
            1 -> column(
                tc("h:mm", "HH:mm", 72f, Color.WHITE),
                tc("EEEE, d MMMM", "EEEE, d MMMM", 16f, 0xFF888888.toInt())
            )
            2 -> column(
                tc("hh", "HH", 120f, Color.WHITE),
                tc("mm", "mm", 120f, 0xFF666666.toInt())
            )
            else -> AnalogView(this)
        }
        holder.addView(v)
    }

    private class AnalogView(c: Context) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeCap = Paint.Cap.ROUND
        }

        override fun onMeasure(w: Int, h: Int) {
            val s = (260 * resources.displayMetrics.density).toInt()
            setMeasuredDimension(s, s)
        }

        private fun hand(c: Canvas, cx: Float, cy: Float, deg: Float, len: Float, width: Float) {
            val a = Math.toRadians(deg.toDouble())
            p.strokeWidth = width
            c.drawLine(cx, cy, cx + len * sin(a).toFloat(), cy - len * cos(a).toFloat(), p)
        }

        override fun onDraw(canvas: Canvas) {
            val d = resources.displayMetrics.density
            val cx = width / 2f
            val cy = height / 2f
            val r = width / 2f - 4 * d
            for (i in 0 until 12) {
                val a = Math.toRadians(i * 30.0)
                val inner = if (i % 3 == 0) r * 0.86f else r * 0.92f
                p.strokeWidth = if (i % 3 == 0) 3 * d else 1.5f * d
                canvas.drawLine(
                    cx + inner * sin(a).toFloat(), cy - inner * cos(a).toFloat(),
                    cx + r * sin(a).toFloat(), cy - r * cos(a).toFloat(), p)
            }
            val now = Calendar.getInstance()
            val min = now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f
            val hr = now.get(Calendar.HOUR) + min / 60f
            hand(canvas, cx, cy, hr * 30f, r * 0.5f, 5 * d)
            hand(canvas, cx, cy, min * 6f, r * 0.78f, 3 * d)
            postInvalidateDelayed(15_000)
        }
    }
}
