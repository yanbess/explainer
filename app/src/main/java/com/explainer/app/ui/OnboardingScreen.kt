package com.explainer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.explainer.app.data.Languages
import com.explainer.app.data.Provider
import com.explainer.app.i18n.LocalStrings

/** First-launch wizard: interface language → language to learn → AI provider and key. */
@Composable
fun OnboardingScreen(vm: MainViewModel, inPanel: Boolean = false) {
    val s = LocalStrings.current
    val total = 3
    var step by rememberSaveable { mutableIntStateOf(1) }
    var ui by rememberSaveable { mutableStateOf(vm.uiLang) }
    var learn by rememberSaveable { mutableStateOf(vm.selectedLang.code.takeIf { it != vm.uiLang } ?: Languages.defaultLearn(vm.uiLang)) }
    var providerId by rememberSaveable { mutableStateOf(vm.provider.id) }
    val provider = Provider.byId(providerId)
    var key by remember { mutableStateOf(vm.apiKey(provider)) }
    var model by remember { mutableStateOf(vm.model(provider)) }
    val scroll = rememberScrollState()

    // the wizard is shown in the language being chosen
    LaunchedEffect(ui) { vm.previewUiLang(ui) }
    LaunchedEffect(step) { scroll.scrollTo(0) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .screenInsets(inPanel)
            .imePadding()
    ) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
            Text(s.welcome, style = MaterialTheme.typography.labelLarge, color = Accent)
            Spacer(Modifier.height(4.dp))
            Text(s.step(step, total), color = Muted, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { step / total.toFloat() },
                modifier = Modifier.fillMaxWidth(),
                color = ButtonBlue,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(20.dp)
        ) {
            val (title, body) = when (step) {
                1 -> s.chooseUiTitle to s.chooseUiBody
                2 -> s.chooseLearnTitle to s.chooseLearnBody
                else -> s.connectAiTitle to s.connectAiBody
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(body, color = Muted)
            Spacer(Modifier.height(16.dp))
            when (step) {
                1 -> LanguageList(Languages.ui, ui, ui) {
                    ui = it
                    if (learn == it) learn = Languages.defaultLearn(it)
                }
                2 -> LanguageList(Languages.learnFor(ui), learn, ui) { learn = it }
                else -> ProviderSection(
                    provider = provider,
                    key = key,
                    model = model,
                    onProvider = {
                        providerId = it.id
                        key = vm.apiKey(it)
                        model = vm.model(it)
                    },
                    onKey = { key = it },
                    onModel = { model = it },
                )
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (step > 1) {
                OutlinedButton(
                    onClick = { step-- },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) { Text(s.back) }
            }
            Button(
                onClick = {
                    if (step < total) step++ else vm.completeOnboarding(ui, learn, provider, key, model)
                },
                enabled = step < total || key.isNotBlank(),
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) { Text(if (step < total) s.next else s.start) }
        }
    }
}
