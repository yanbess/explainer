package com.explainer.app.overlay

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.explainer.app.i18n.LocalStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Switching from the full-screen app to the floating window, asking for the needed permissions:
 * notifications (Android 13+, optional), then «Display over other apps», then the window starts.
 * [state] gives what to continue in the window (entry id, typed text); [onOpened] runs after the window opened.
 */
@Composable
fun rememberOverlayOpener(state: () -> Pair<String?, String?>, onOpened: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val currentState by rememberUpdatedState(state)
    val currentOnOpened by rememberUpdatedState(onOpened)
    val strings by rememberUpdatedState(s)
    var showExplain by remember { mutableStateOf(false) }
    // waiting to come back from the system permission screen
    var awaitingOverlay by remember { mutableStateOf(false) }

    fun startNow() {
        val (entry, input) = currentState()
        runCatching { OverlayService.open(context, entry, input) }
            .onSuccess { currentOnOpened() }
            .onFailure { Toast.makeText(context, strings.overlayFailed(it.message ?: ""), Toast.LENGTH_LONG).show() }
    }

    /** On some phones the permission applies with a delay: check several times. */
    fun checkAfterReturn() {
        if (!awaitingOverlay) return
        awaitingOverlay = false
        scope.launch {
            repeat(6) {
                if (OverlayService.canRun(context)) {
                    startNow()
                    return@launch
                }
                delay(300)
            }
            Toast.makeText(context, strings.overlayNotGranted, Toast.LENGTH_LONG).show()
        }
    }

    val overlayLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        checkAfterReturn()
    }
    // fallback: some firmwares just return to the app without a result
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { checkAfterReturn() }

    fun openOverlaySettings() {
        awaitingOverlay = true
        val pkgIntent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
        val ok = runCatching { overlayLauncher.launch(pkgIntent) }.isSuccess ||
            runCatching { overlayLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)) }.isSuccess
        if (!ok) {
            awaitingOverlay = false
            openAppDetails(context)
        }
    }

    fun proceed() {
        if (OverlayService.canRun(context)) startNow() else showExplain = true
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        proceed() // the notification is optional: the window works without it
    }

    if (showExplain) {
        AlertDialog(
            onDismissRequest = { showExplain = false },
            title = { Text(s.overlayTitle) },
            text = { Text(s.overlayBody) },
            confirmButton = { TextButton(onClick = { showExplain = false; openOverlaySettings() }) { Text(s.open) } },
            dismissButton = { TextButton(onClick = { showExplain = false }) { Text(s.cancel) } },
        )
    }

    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            proceed()
        }
    }
}

private fun openAppDetails(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
