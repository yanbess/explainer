package com.explainer.app.overlay

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import com.explainer.app.ExplainerApp

/** Invisible activity: opens the floating window when the system does not allow it straight from the tile. */
class OverlayStartActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (OverlayService.canRun(this)) {
            runCatching { OverlayService.open(this) }.onFailure {
                Toast.makeText(this, ExplainerApp.get(this).strings.overlayFailed(it.message ?: ""), Toast.LENGTH_SHORT).show()
            }
        }
        finish()
    }
}
