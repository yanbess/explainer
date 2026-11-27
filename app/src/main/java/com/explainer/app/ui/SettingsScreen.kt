package com.explainer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import com.explainer.app.bubble.rememberBubbleToggle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainViewModel, inPanel: Boolean = false) {
    var key by remember { mutableStateOf(vm.apiKey) }
    var model by remember { mutableStateOf(vm.model) }
    var showKey by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .screenInsets(inPanel)
            .imePadding()
    ) {
        TopAppBar(
            title = { Text("Настройки") },
            navigationIcon = {
                if (vm.apiKey.isNotBlank()) {
                    IconButton(onClick = { vm.navigate(Screen.Main) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("API-ключ OpenAI", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("sk-…") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showKey) "Скрыть" else "Показать",
                        )
                    }
                },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Ключ хранится в зашифрованном виде только на этом телефоне и отправляется только в api.openai.com.",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )

            Spacer(Modifier.height(24.dp))
            Text("Модель", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("gpt-4o-mini", "gpt-4.1-mini", "gpt-4o").forEach { m ->
                    FilterChip(selected = model == m, onClick = { model = m }, label = { Text(m) })
                }
            }
            Text(
                "gpt-4o-mini — быстрая и дешёвая (по умолчанию). Остальные качественнее, но дороже.",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )

            Spacer(Modifier.height(28.dp))
            Button(
                onClick = { vm.saveSettings(key, model) },
                enabled = key.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) { Text("Сохранить") }

            // В панели поверх приложений нельзя запрашивать разрешения — переключатель только в основном окне.
            if (!inPanel) BubbleSettings()
        }
    }
}

@Composable
private fun BubbleSettings() {
            Spacer(Modifier.height(32.dp))
            val bubble = rememberBubbleToggle()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Плавающий пузырь", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Значок поверх всех приложений: нажмите — откроется панель Explainer. " +
                            "Чтобы выключить, перетащите его на ✕ внизу экрана или нажмите «Выключить» в уведомлении.",
                        color = Muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = bubble.running, onCheckedChange = { bubble.set(it) })
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Ещё: плитку «Пузырь Explainer» можно добавить в шторку быстрых настроек (кнопка ✎ в шторке), " +
                    "а пункт «Объяснить» появляется в меню при выделении текста в любом приложении.",
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
}
