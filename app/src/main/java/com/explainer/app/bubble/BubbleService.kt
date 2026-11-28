package com.explainer.app.bubble

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.edit
import com.explainer.app.R
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.hypot

/**
 * Плавающий пузырь поверх всех приложений.
 * Нажатие — открыть панель Explainer; перетаскивание — переместить (прилипает к краю);
 * перетащить на ✕ внизу экрана — выключить.
 */
class BubbleService : Service() {

    companion object {
        private const val ACTION_STOP = "com.explainer.app.action.STOP_BUBBLE"
        private const val ACTION_OPEN = "com.explainer.app.action.OPEN_PANEL"
        private const val ACTION_MIC = "com.explainer.app.action.REFRESH_MIC"
        private const val ACTION_EXPLAIN = "com.explainer.app.action.EXPLAIN"
        private const val EXTRA_TEXT = "text"

        /** Открыть панель поверх приложений и сразу объяснить текст (пузырь должен быть включён). */
        fun explain(context: Context, text: String) {
            context.startService(
                Intent(context, BubbleService::class.java).setAction(ACTION_EXPLAIN).putExtra(EXTRA_TEXT, text)
            )
        }
        private const val CHANNEL_ID = "bubble"
        private const val NOTIFICATION_ID = 1

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        /** Пока панель на экране, пузырь прячется. */
        val panelVisible = MutableStateFlow(false)

        fun canRun(context: Context) = Settings.canDrawOverlays(context)

        /** Бросает исключение, если система не разрешает запуск сейчас (например, из фона). */
        fun start(context: Context) {
            context.startForegroundService(Intent(context, BubbleService::class.java))
        }

        /** После выдачи разрешения на микрофон — добавить сервису тип «microphone». */
        fun refreshMic(context: Context) {
            if (!running.value) return
            runCatching { context.startService(Intent(context, BubbleService::class.java).setAction(ACTION_MIC)) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BubbleService::class.java))
        }

        private fun refreshTile(context: Context) {
            runCatching {
                TileService.requestListeningState(context, ComponentName(context, BubbleTileService::class.java))
            }
        }
    }

    private lateinit var wm: WindowManager
    private val prefs by lazy { getSharedPreferences("bubble", MODE_PRIVATE) }
    private val scope = MainScope()

    private var bubble: View? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams
    private var trash: View? = null
    private var snapAnimator: ValueAnimator? = null
    private var panel: OverlayPanel? = null
    private var notification: Notification? = null

    private val bubbleSize by lazy { dp(56) }
    private val trashSize by lazy { dp(64) }
    private val trashMargin by lazy { dp(56) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WindowManager::class.java)
        try {
            goForeground()
        } catch (e: Exception) {
            stopSelf()
            return
        }
        if (!canRun(this) || !addBubble()) {
            stopSelf()
            return
        }
        _running.value = true
        refreshTile(this)
        scope.launch { panelVisible.collect { updateBubbleVisibility() } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_OPEN -> if (bubble != null) openPanel()
            ACTION_MIC -> runCatching { applyForegroundType() }
            ACTION_EXPLAIN -> if (bubble != null) {
                openPanel()
                intent.getStringExtra(EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { panel?.explain(it) }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        snapAnimator?.cancel()
        panel?.destroy()
        panel = null
        removeTrash()
        bubble?.let { runCatching { wm.removeView(it) } }
        bubble = null
        _running.value = false
        refreshTile(this)
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // после поворота экрана возвращаем пузырь в границы и к краю
        bubble?.post { snapToEdge(animate = false) }
        panel?.onConfigurationChanged()
    }

    // ---------------- уведомление ----------------

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Плавающий пузырь", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Показывается, пока пузырь Explainer включён"
                setShowBadge(false)
            }
        )
        val openPanel = PendingIntent.getService(
            this, 0,
            Intent(this, BubbleService::class.java).setAction(ACTION_OPEN),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, BubbleService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("Пузырь Explainer включён")
            .setContentText("Нажмите, чтобы открыть панель")
            .setContentIntent(openPanel)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Выключить", stop).build())
            .build()

        this.notification = notification
        applyForegroundType()
    }

    /**
     * Тип «microphone» нужен, чтобы голосовой ввод работал в панели поверх других приложений.
     * Его можно указать только когда разрешение на микрофон уже выдано, поэтому тип
     * обновляется повторным startForeground после выдачи разрешения.
     */
    private fun applyForegroundType() {
        val n = notification ?: return
        val mic = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val base = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                try {
                    startForeground(NOTIFICATION_ID, n, if (mic) base or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else base)
                } catch (e: Exception) {
                    if (!mic) throw e
                    startForeground(NOTIFICATION_ID, n, base)
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mic -> try {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } catch (e: Exception) {
                startForeground(NOTIFICATION_ID, n)
            }
            else -> startForeground(NOTIFICATION_ID, n)
        }
    }

    // ---------------- пузырь ----------------

    private fun overlayParams(w: Int, h: Int, touchable: Boolean) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT,
    )

    private fun addBubble(): Boolean {
        val view = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF17212B.toInt())
                setStroke(dp(2), 0xFF3390EC.toInt()) // синяя обводка — цвет кнопок
            }
            addView(
                ImageView(context).apply {
                    setImageResource(R.drawable.ic_launcher_foreground)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                },
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
            )
            contentDescription = "Explainer"
        }
        val (sw, sh) = screenSize()
        bubbleParams = overlayParams(bubbleSize, bubbleSize, touchable = true).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("x", sw - bubbleSize)
            y = prefs.getInt("y", sh / 3)
        }
        view.setOnTouchListener(DragListener())
        return try {
            wm.addView(view, bubbleParams)
            bubble = view
            view.post { snapToEdge(animate = false) }
            true
        } catch (e: Exception) {
            false
        }
    }

    private inner class DragListener : View.OnTouchListener {
        private val slop = ViewConfiguration.get(this@BubbleService).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    downX = e.rawX; downY = e.rawY
                    startX = bubbleParams.x; startY = bubbleParams.y
                    dragging = false
                    v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start()
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!dragging && hypot(dx, dy) > slop) {
                        dragging = true
                        showTrash()
                    }
                    if (dragging) {
                        val (_, sh) = screenSize()
                        bubbleParams.x = startX + dx.toInt()
                        bubbleParams.y = (startY + dy.toInt()).coerceIn(0, sh - bubbleSize)
                        runCatching { wm.updateViewLayout(v, bubbleParams) }
                        highlightTrash(isOverTrash())
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                    if (dragging) {
                        val drop = isOverTrash()
                        removeTrash()
                        if (drop) stopSelf() else snapToEdge(animate = true)
                    } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                        v.performClick()
                        openPanel()
                    }
                }
            }
            return true
        }
    }

    /** Панель — окно поверх приложений: приложение под ней остаётся рабочим. */
    private fun openPanel() {
        val p = panel ?: runCatching { OverlayPanel(this, wm, onHidden = ::updateBubbleVisibility) }
            .getOrNull()?.also { panel = it } ?: return
        p.show()
        updateBubbleVisibility()
    }

    /** Пузырь не виден, пока открыта панель (окно поверх или панель из меню выделения). */
    private fun updateBubbleVisibility() {
        val view = bubble ?: return
        val hidden = panel?.isShown == true || panelVisible.value
        view.visibility = if (hidden) View.GONE else View.VISIBLE
        val flags = if (hidden) bubbleParams.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else bubbleParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        if (flags != bubbleParams.flags) {
            bubbleParams.flags = flags
            runCatching { wm.updateViewLayout(view, bubbleParams) }
        }
    }

    private fun snapToEdge(animate: Boolean) {
        val view = bubble ?: return
        val (sw, sh) = screenSize()
        bubbleParams.y = bubbleParams.y.coerceIn(0, (sh - bubbleSize).coerceAtLeast(0))
        val center = bubbleParams.x + bubbleSize / 2
        val target = if (center < sw / 2) 0 else sw - bubbleSize
        if (!animate) {
            bubbleParams.x = target
            runCatching { wm.updateViewLayout(view, bubbleParams) }
            savePosition()
            return
        }
        snapAnimator = ValueAnimator.ofInt(bubbleParams.x, target).apply {
            duration = 220
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                bubbleParams.x = it.animatedValue as Int
                if (bubble != null) runCatching { wm.updateViewLayout(view, bubbleParams) }
            }
            start()
        }
        savePosition(xOverride = target)
    }

    private fun savePosition(xOverride: Int? = null) {
        prefs.edit {
            putInt("x", xOverride ?: bubbleParams.x)
            putInt("y", bubbleParams.y)
        }
    }

    // ---------------- зона «✕» для выключения ----------------

    private fun showTrash() {
        if (trash != null) return
        val view = TextView(this).apply {
            text = "✕"
            textSize = 24f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC3B1A1A.toInt())
                setStroke(dp(2), 0xFFFF8A80.toInt())
            }
            alpha = 0f
        }
        val params = overlayParams(trashSize, trashSize, touchable = false).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = trashMargin
        }
        runCatching {
            wm.addView(view, params)
            trash = view
            view.animate().alpha(1f).setDuration(150).start()
        }
    }

    private fun highlightTrash(over: Boolean) {
        val s = if (over) 1.25f else 1f
        trash?.animate()?.scaleX(s)?.scaleY(s)?.setDuration(100)?.start()
    }

    private fun removeTrash() {
        trash?.let { runCatching { wm.removeView(it) } }
        trash = null
    }

    private fun isOverTrash(): Boolean {
        if (trash == null) return false
        val (sw, sh) = screenSize()
        val bx = bubbleParams.x + bubbleSize / 2f
        val by = bubbleParams.y + bubbleSize / 2f
        val tx = sw / 2f
        val ty = sh - trashMargin - trashSize / 2f
        return hypot(bx - tx, by - ty) < dp(90)
    }

    // ---------------- утилиты ----------------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun screenSize(): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.currentWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(m)
            m.widthPixels to m.heightPixels
        }
}
