package com.explainer.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.content.edit
import com.explainer.app.R
import kotlin.math.abs

/**
 * The hidden floating window: a small arrow peeking out from the right edge of the screen.
 * Tap it to bring the window back; drag it up or down to move it along the edge.
 */
class EdgeTab(
    private val context: Context,
    private val wm: WindowManager,
    private val onOpen: () -> Unit,
) {
    private val prefs = context.getSharedPreferences("bubble", Context.MODE_PRIVATE)
    private val tabWidth = dp(24)
    private val tabHeight = dp(64)
    private var view: View? = null

    private val params = WindowManager.LayoutParams(
        tabWidth, tabHeight,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.END
        x = 0
        y = prefs.getInt(KEY_Y, screenHeight() / 3)
    }

    val isShown get() = view != null

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (view != null) return
        val r = dp(14).toFloat()
        val v = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                // rounded on the left, flat against the screen edge
                cornerRadii = floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
                setColor(0xF03390EC.toInt())
            }
            addView(
                ImageView(context).apply {
                    setImageResource(R.drawable.ic_edge_arrow)
                    scaleType = ImageView.ScaleType.CENTER
                },
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
            )
            contentDescription = "Explainer"
            setOnTouchListener(DragListener())
        }
        clampY()
        runCatching { wm.addView(v, params) }.onSuccess {
            view = v
            v.translationX = tabWidth.toFloat()
            v.animate().translationX(0f).setDuration(180).start()
        }
    }

    fun hide() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
    }

    fun onConfigurationChanged() {
        val v = view ?: return
        clampY()
        runCatching { wm.updateViewLayout(v, params) }
    }

    private inner class DragListener : View.OnTouchListener {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downY = 0f
        private var startY = 0
        private var dragging = false

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = e.rawY
                    startY = params.y
                    dragging = false
                    v.alpha = 0.7f
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = e.rawY - downY
                    if (!dragging && abs(dy) > slop) dragging = true
                    if (dragging) {
                        params.y = startY + dy.toInt()
                        clampY()
                        runCatching { wm.updateViewLayout(v, params) }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = 1f
                    if (dragging) {
                        prefs.edit { putInt(KEY_Y, params.y) }
                    } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                        v.performClick()
                        onOpen()
                    }
                }
            }
            return true
        }
    }

    private fun clampY() {
        params.y = params.y.coerceIn(0, (screenHeight() - tabHeight).coerceAtLeast(0))
    }

    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun screenHeight(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val m = wm.currentWindowMetrics
            val bars = m.windowInsets.getInsetsIgnoringVisibility(
                android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout()
            )
            m.bounds.height() - bars.top - bars.bottom
        } else {
            val dm = DisplayMetrics()
            wm.defaultDisplay.getMetrics(dm)
            dm.heightPixels
        }

    private companion object {
        const val KEY_Y = "tab_y"
    }
}
