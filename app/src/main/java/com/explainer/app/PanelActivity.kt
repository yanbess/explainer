package com.explainer.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.explainer.app.overlay.OverlayService
import com.explainer.app.overlay.PanelPrefs
import com.explainer.app.ui.ExplainerTheme
import com.explainer.app.ui.MainViewModel
import com.explainer.app.ui.PanelContent
import com.explainer.app.ui.Screen

/**
 * «Explain» in the text selection menu.
 * With the «Display over other apps» permission the text goes to the floating window and this activity closes;
 * without it a bottom sheet with a scrim is shown (its height can be changed by dragging the handle).
 */
class PanelActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && forwardToOverlay(intent)) {
            finish()
            return
        }
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            ExplainerTheme(vm.strings) { PanelRoot(vm, onHide = ::hide) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (forwardToOverlay(intent)) {
            hide()
            return
        }
        handleIntent(intent)
    }

    private fun selectedText(intent: Intent?) =
        intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    private fun forwardToOverlay(intent: Intent?): Boolean {
        val text = selectedText(intent) ?: return false
        if (!OverlayService.canRun(this)) return false
        return runCatching { OverlayService.explain(this, text) }.isSuccess
    }

    private fun handleIntent(intent: Intent?) {
        selectedText(intent)?.let { vm.startWith(it) }
    }

    private fun hide() {
        if (!moveTaskToBack(true)) finish()
    }
}

@Composable
private fun PanelRoot(vm: MainViewModel, onHide: () -> Unit) {
    val context = LocalContext.current
    BackHandler { if (vm.screen == Screen.History || vm.screen == Screen.Settings) vm.navigate(Screen.Main) else onHide() }

    Box(Modifier.fillMaxSize()) {
        // затемнение: нажатие мимо панели — свернуть
        Box(
            Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onHide() }
        )
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
            val maxPx = constraints.maxHeight.toFloat()
            var heightPx by remember { mutableFloatStateOf(maxPx * PanelPrefs.heightFraction(context)) }
            val density = LocalDensity.current
            PanelContent(
                vm = vm,
                onClose = onHide,
                onFullScreen = null,
                onResize = { dy ->
                    heightPx = (heightPx - dy).coerceIn(maxPx * PanelPrefs.MIN_FRACTION, maxPx * PanelPrefs.MAX_FRACTION)
                },
                onResizeEnd = { PanelPrefs.setHeightFraction(context, heightPx / maxPx) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(with(density) { heightPx.toDp() })
                    // касания по панели не должны доходить до затемнения под ней
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
            )
        }
    }
}
