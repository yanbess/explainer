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
import com.explainer.app.overlay.OverlayService
import com.explainer.app.overlay.rememberOverlayOpener
import com.explainer.app.ui.ExplainerTheme
import com.explainer.app.ui.HistoryScreen
import com.explainer.app.ui.MainScreen
import com.explainer.app.ui.MainViewModel
import com.explainer.app.ui.OnboardingScreen
import com.explainer.app.ui.Screen
import com.explainer.app.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    companion object {
        /** Set when the floating window hands its state over to the full-screen app. */
        const val EXTRA_FROM_PANEL = "from_panel"
    }

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            ExplainerTheme(vm.strings) {
                BackHandler(enabled = vm.screen == Screen.History || vm.screen == Screen.Settings) {
                    vm.navigate(Screen.Main)
                }
                val openFloating = rememberOverlayOpener(
                    state = { vm.current?.id to vm.input.takeIf { it.isNotBlank() } },
                    // the app continues in the floating window
                    onOpened = { finishAndRemoveTask() },
                )
                when (vm.screen) {
                    Screen.Onboarding -> OnboardingScreen(vm)
                    Screen.Main -> MainScreen(vm, onFloat = openFloating)
                    Screen.History -> HistoryScreen(vm)
                    Screen.Settings -> SettingsScreen(vm)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_FROM_PANEL, false) == true) {
            vm.restore(intent.getStringExtra(OverlayService.EXTRA_ENTRY), intent.getStringExtra(OverlayService.EXTRA_INPUT))
        } else if (OverlayService.running.value) {
            // The app was opened while the floating window is open: move the window's phrase here.
            OverlayService.toFullScreen(this)
        }
    }
}
