package com.explainer.app.voice

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import com.explainer.app.ExplainerApp
import com.explainer.app.i18n.Strings
import com.explainer.app.overlay.OverlayService

/**
 * Прозрачная activity, которая только спрашивает разрешение на микрофон.
 * Нужна, потому что из панели поверх приложений (это окно сервиса, а не activity)
 * запросить разрешение напрямую нельзя.
 */
class MicPermissionActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val granted = VoiceInput.hasPermission(this)
        if (granted) {
            OverlayService.refreshMic(this)
        } else if (!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            // «больше не спрашивать» — система диалог не покажет, отправляем в настройки приложения
            Toast.makeText(this, Strings.of(ExplainerApp.get(this).settings.uiLang).micInSettings, Toast.LENGTH_LONG).show()
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
        val cb = pending
        pending = null
        finish()
        cb?.invoke(granted)
    }

    companion object {
        private const val REQUEST = 1
        private var pending: ((Boolean) -> Unit)? = null

        fun request(context: Context, onResult: (Boolean) -> Unit) {
            pending = onResult
            context.startActivity(
                Intent(context, MicPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
