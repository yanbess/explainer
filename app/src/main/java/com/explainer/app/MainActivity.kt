package com.explainer.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.explainer.app.ui.ExplainerTheme
import com.explainer.app.ui.HistoryScreen
import com.explainer.app.ui.MainScreen
import com.explainer.app.ui.MainViewModel
import com.explainer.app.ui.Screen
import com.explainer.app.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            ExplainerTheme {
                BackHandler(enabled = vm.screen != Screen.Main) { vm.navigate(Screen.Main) }
                when (vm.screen) {
                    Screen.Main -> MainScreen(vm)
                    Screen.History -> HistoryScreen(vm)
                    Screen.Settings -> SettingsScreen(vm)
                }
            }
        }
    }
}
