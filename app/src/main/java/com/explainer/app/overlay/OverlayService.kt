package com.explainer.app.overlay

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.service.quicksettings.TileService
import android.view.WindowManager
import com.explainer.app.ExplainerApp
import com.explainer.app.MainActivity
import com.explainer.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps the Explainer floating window (a panel over other apps) alive.
 * The window is opened from the full-screen app, the Quick Settings tile or «Explain» in the
 * text selection menu, and is closed with its ✕ button or the «Close» action in the notification.
 */
class OverlayService : Service() {

    companion object {
        private const val ACTION_OPEN = "com.explainer.app.action.OPEN_PANEL"
        private const val ACTION_STOP = "com.explainer.app.action.CLOSE_PANEL"
        private const val ACTION_FULL = "com.explainer.app.action.FULL_SCREEN"
        private const val ACTION_MIC = "com.explainer.app.action.REFRESH_MIC"
        private const val ACTION_EXPLAIN = "com.explainer.app.action.EXPLAIN"
        private const val EXTRA_TEXT = "text"
        const val EXTRA_ENTRY = "entry_id"
        const val EXTRA_INPUT = "input"

        private const val CHANNEL_ID = "panel"
        private const val NOTIFICATION_ID = 1

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        fun canRun(context: Context) = Settings.canDrawOverlays(context)

        /** Open the floating window, continuing [entryId] / [input]. Throws if the system forbids it right now. */
        fun open(context: Context, entryId: String? = null, input: String? = null) {
            context.startForegroundService(
                Intent(context, OverlayService::class.java).setAction(ACTION_OPEN)
                    .putExtra(EXTRA_ENTRY, entryId)
                    .putExtra(EXTRA_INPUT, input)
            )
        }

        /** Open the floating window and explain [text] right away. */
        fun explain(context: Context, text: String) {
            context.startForegroundService(
                Intent(context, OverlayService::class.java).setAction(ACTION_EXPLAIN).putExtra(EXTRA_TEXT, text)
            )
        }

        /** Move the open floating window to the full-screen app (keeps the current phrase). */
        fun toFullScreen(context: Context) {
            if (!running.value) return
            runCatching { context.startService(Intent(context, OverlayService::class.java).setAction(ACTION_FULL)) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }

        /** After the microphone permission is granted — add the «microphone» type to the service. */
        fun refreshMic(context: Context) {
            if (!running.value) return
            runCatching { context.startService(Intent(context, OverlayService::class.java).setAction(ACTION_MIC)) }
        }

        private fun refreshTile(context: Context) {
            runCatching {
                TileService.requestListeningState(context, ComponentName(context, PanelTileService::class.java))
            }
        }
    }

    private lateinit var wm: WindowManager
    private var panel: OverlayPanel? = null
    private var tab: EdgeTab? = null
    private var notification: Notification? = null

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
        if (!canRun(this)) {
            stopSelf()
            return
        }
        panel = runCatching {
            OverlayPanel(this, wm, onClose = ::stopSelf, onFullScreen = ::openFullScreen, onMinimize = ::minimize)
        }.getOrNull()
        if (panel == null) {
            stopSelf()
            return
        }
        tab = EdgeTab(this, wm, onOpen = ::showPanel)
        _running.value = true
        refreshTile(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // every startForegroundService() must be followed by startForeground()
        runCatching { applyForegroundType() }
        val p = panel ?: return START_NOT_STICKY
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_FULL -> p.goFullScreen()
            ACTION_MIC -> Unit
            ACTION_EXPLAIN -> {
                showPanel()
                intent.getStringExtra(EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { p.explain(it) }
            }
            ACTION_OPEN -> {
                showPanel()
                val entry = intent.getStringExtra(EXTRA_ENTRY)
                val input = intent.getStringExtra(EXTRA_INPUT)
                if (entry != null || input != null) p.restore(entry, input)
            }
            else -> showPanel()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        tab?.hide()
        tab = null
        panel?.destroy()
        panel = null
        _running.value = false
        refreshTile(this)
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        panel?.onConfigurationChanged()
        tab?.onConfigurationChanged()
    }

    private fun showPanel() {
        tab?.hide()
        panel?.show()
    }

    /** The window hides and only an arrow at the right screen edge stays; tapping it brings the window back. */
    private fun minimize() {
        panel?.hide()
        tab?.show()
    }

    private fun openFullScreen(entryId: String?, input: String?) {
        runCatching {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.EXTRA_FROM_PANEL, true)
                    .putExtra(EXTRA_ENTRY, entryId)
                    .putExtra(EXTRA_INPUT, input)
            )
        }
        stopSelf()
    }

    // ---------------- notification ----------------

    private fun goForeground() {
        val s = ExplainerApp.get(this).strings
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, s.notifChannel, NotificationManager.IMPORTANCE_LOW).apply {
                description = s.notifChannelDesc
                setShowBadge(false)
            }
        )
        val full = PendingIntent.getService(
            this, 0,
            Intent(this, OverlayService::class.java).setAction(ACTION_FULL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(s.notifTitle)
            .setContentText(s.notifText)
            .setContentIntent(full)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, s.close, stop).build())
            .build()
        applyForegroundType()
    }

    /**
     * The «microphone» type lets voice input work in the window over other apps. It can only be
     * declared once the microphone permission is granted, so the type is refreshed with another
     * startForeground() after the permission is granted.
     */
    private fun applyForegroundType() {
        val n = notification ?: return
        val mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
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
}
