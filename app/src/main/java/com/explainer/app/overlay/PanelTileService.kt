package com.explainer.app.overlay

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** «Explainer» tile in Quick Settings: opens and closes the floating window. */
class PanelTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile(OverlayService.running.value)
    }

    override fun onClick() {
        super.onClick()
        when {
            OverlayService.running.value -> {
                OverlayService.stop(this)
                updateTile(false)
            }
            !OverlayService.canRun(this) -> {
                // «Display over other apps» is required — open its screen.
                launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
            else -> {
                try {
                    OverlayService.open(this)
                    updateTile(true)
                } catch (e: Exception) {
                    // The system did not allow starting the service from the shade: go through an invisible activity.
                    launch(Intent(this, OverlayStartActivity::class.java))
                }
            }
        }
    }

    private fun updateTile(active: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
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
