package com.explainer.app.bubble

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Плитка «Пузырь Explainer» в шторке быстрых настроек: включает и выключает пузырь. */
class BubbleTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile(BubbleService.running.value)
    }

    override fun onClick() {
        super.onClick()
        when {
            BubbleService.running.value -> {
                BubbleService.stop(this)
                updateTile(false)
            }
            !BubbleService.canRun(this) -> {
                // Нужно разрешение «Поверх других приложений» — открываем его экран.
                launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
            else -> {
                try {
                    BubbleService.start(this)
                    updateTile(true)
                } catch (e: Exception) {
                    // Система не дала запустить службу из шторки — запускаем через прозрачную activity.
                    launch(Intent(this, BubbleStartActivity::class.java))
                }
            }
        }
    }

    private fun updateTile(active: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "Включён" else "Выключен"
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun launch(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            )
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
