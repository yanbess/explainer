package com.explainer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.explainer.app.data.Languages
import com.explainer.app.i18n.LocalStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, inPanel: Boolean = false) {
    val s = LocalStrings.current
    var ui by remember { mutableStateOf(vm.uiLang) }
    var learn by remember { mutableStateOf(vm.selectedLang.code) }
    var provider by remember { mutableStateOf(vm.provider) }
    var key by remember { mutableStateOf(vm.apiKey(vm.provider)) }
    var model by remember { mutableStateOf(vm.model(vm.provider)) }
    val canGoBack = vm.apiKey(vm.provider).isNotBlank()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .screenInsets(inPanel)
            .imePadding()
    ) {
        TopAppBar(
            title = { Text(s.settings) },
            navigationIcon = {
                if (canGoBack) {
                    IconButton(onClick = { vm.navigate(Screen.Main) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
            ),
            windowInsets = WindowInsets(0),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(s.interfaceLanguage, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            LanguageDropdown(Languages.ui, ui, vm.uiLang) {
                ui = it
                if (learn == it) learn = Languages.defaultLearn(it)
            }
            Spacer(Modifier.height(6.dp))
            Text(s.interfaceLanguageHint, color = Muted, style = MaterialTheme.typography.bodySmall)

            Spacer(Modifier.height(20.dp))
            Text(s.defaultLearnLanguage, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            LanguageDropdown(Languages.learnFor(ui), learn, vm.uiLang) { learn = it }
            Spacer(Modifier.height(6.dp))
            Text(s.defaultLearnHint, color = Muted, style = MaterialTheme.typography.bodySmall)

            Spacer(Modifier.height(24.dp))
            ProviderSection(
                provider = provider,
                key = key,
                model = model,
                onProvider = {
                    provider = it
                    key = vm.apiKey(it)
                    model = vm.model(it)
                },
                onKey = { key = it },
                onModel = { model = it },
            )

            Spacer(Modifier.height(28.dp))
            Button(
                onClick = { vm.saveSettings(ui, learn, provider, key, model) },
                enabled = key.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) { Text(s.save) }

            if (!inPanel) {
                Spacer(Modifier.height(32.dp))
                Text(s.extrasTitle, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Text(s.extrasBody, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
