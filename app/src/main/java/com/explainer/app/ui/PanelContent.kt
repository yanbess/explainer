package com.explainer.app.ui

import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * Содержимое панели (окно поверх приложений и панель из меню выделения):
 * сверху «ручка» — тянуть вверх/вниз, чтобы менять высоту; ниже — текущий экран.
 * onResize получает смещение пальца в пикселях (отрицательное — вверх).
 */
@Composable
fun PanelContent(
    vm: MainViewModel,
    onClose: () -> Unit,
    onFullScreen: (() -> Unit)?,
    onMinimize: (() -> Unit)? = null,
    onResize: (Float) -> Unit,
    onResizeEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .background(MaterialTheme.colorScheme.background)
    ) {
        ResizeHandle(onResize, onResizeEnd)
        when (vm.screen) {
            Screen.Onboarding -> OnboardingScreen(vm, inPanel = true)
            Screen.Main -> MainScreen(vm, inPanel = true, onClose = onClose, onFullScreen = onFullScreen, onMinimize = onMinimize, keyboardOverlays = onMinimize != null)
            Screen.History -> HistoryScreen(vm, inPanel = true)
            Screen.Settings -> SettingsScreen(vm, inPanel = true)
        }
    }
}

/**
 * Ручка изменения высоты. Берём экранные координаты пальца (rawY): сама ручка двигается вместе
 * с краем панели, и в её локальных координатах палец почти «стоит на месте».
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ResizeHandle(onResize: (Float) -> Unit, onResizeEnd: () -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    var lastY by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(28.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .pointerInteropFilter { e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { lastY = e.rawY; dragging = true; true }
                    MotionEvent.ACTION_MOVE -> {
                        val dy = e.rawY - lastY
                        lastY = e.rawY
                        if (dy != 0f) onResize(dy)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { dragging = false; onResizeEnd(); true }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = if (dragging) 64.dp else 44.dp, height = 5.dp)
                .background(if (dragging) ButtonBlue else Muted, RoundedCornerShape(3.dp))
        )
    }
}
