package com.explainer.app.bubble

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BubbleToggle(val running: Boolean, val set: (Boolean) -> Unit)

/**
 * Включение/выключение пузыря из интерфейса с запросом нужных разрешений:
 * уведомления (Android 13+, необязательно) → «Поверх других приложений» → запуск службы.
 */
@Composable
fun rememberBubbleToggle(): BubbleToggle {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val running by BubbleService.running.collectAsState()
    var showExplain by remember { mutableStateOf(false) }
    // ждём возвращения из системных настроек разрешения
    var awaitingOverlay by remember { mutableStateOf(false) }

    fun startNow() {
        runCatching { BubbleService.start(context) }
            .onFailure { Toast.makeText(context, "Не удалось включить пузырь: ${it.message}", Toast.LENGTH_LONG).show() }
    }

    /** На части телефонов разрешение применяется не сразу — проверяем несколько раз. */
    fun checkAfterReturn() {
        if (!awaitingOverlay) return
        awaitingOverlay = false
        scope.launch {
            repeat(6) {
                if (BubbleService.canRun(context)) {
                    if (!BubbleService.running.value) startNow()
                    return@launch
                }
                delay(300)
            }
            Toast.makeText(
                context,
                "Разрешение не включено. В списке нужно включить переключатель у «Explainer».",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    val overlayLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        checkAfterReturn()
    }
    // запасной путь: некоторые прошивки не возвращают результат, а просто возвращают в приложение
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
        if (BubbleService.canRun(context)) startNow() else showExplain = true
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        proceed() // уведомление не обязательно — пузырь работает и без него
    }

    if (showExplain) {
        AlertDialog(
            onDismissRequest = { showExplain = false },
            title = { Text("Нужно одно разрешение") },
            text = {
                Text(
                    "Сейчас откроется системный экран «Поверх других приложений».\n\n" +
                        "Если там список приложений — найдите в нём «Explainer» и включите переключатель именно у него. " +
                        "Другие приложения включать не нужно: после этого пузырь будет виден поверх любых приложений.\n\n" +
                        "Затем нажмите «Назад» — пузырь появится сам."
                )
            },
            confirmButton = {
                TextButton(onClick = { showExplain = false; openOverlaySettings() }) { Text("Открыть") }
            },
            dismissButton = { TextButton(onClick = { showExplain = false }) { Text("Отмена") } },
        )
    }

    return remember(running) {
        BubbleToggle(running) { enable ->
            if (!enable) {
                BubbleService.stop(context)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                proceed()
            }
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
