package com.explainer.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.explainer.app.bubble.rememberBubbleToggle
import com.explainer.app.data.TargetLang
import com.explainer.app.voice.VoiceInput
import com.explainer.app.voice.rememberVoiceInput

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: MainViewModel, inPanel: Boolean = false, onClose: (() -> Unit)? = null) {
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()
    val entry = vm.current
    val voice = rememberVoiceInput()
    // Клавиатура сдвигает окно только для поля чата; для верхнего поля она ложится поверх.
    var chatFocused by remember { mutableStateOf(false) }
    val chatVisible = entry != null && !vm.loading
    LaunchedEffect(chatVisible) { if (!chatVisible) chatFocused = false }
    val imeBottom = with(LocalDensity.current) { WindowInsets.ime.getBottom(this).toDp() }
    // сменили язык или открыли другую запись — прерываем диктовку
    LaunchedEffect(vm.selectedLang, entry?.id) { voice.cancel() }

    // Новое объяснение — прокрутка в начало; новое сообщение чата — в конец.
    LaunchedEffect(entry?.id) { if (entry != null) listState.scrollToItem(0) }
    LaunchedEffect(entry?.chat?.size, vm.chatLoading) {
        val count = listState.layoutInfo.totalItemsCount
        if (entry != null && entry.chat.isNotEmpty() && count > 0) listState.animateScrollToItem(count - 1)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .screenInsets(inPanel)
            .then(if (chatFocused) Modifier.imePadding() else Modifier)
    ) {
        TopAppBar(
            title = { Text("Explainer", fontWeight = FontWeight.SemiBold) },
            actions = {
                LanguagePicker(vm.selectedLang, onSelect = vm::selectLang)
                if (!inPanel) {
                    val bubble = rememberBubbleToggle()
                    IconButton(onClick = { bubble.set(!bubble.running) }) {
                        Icon(
                            Icons.Filled.BubbleChart,
                            contentDescription = if (bubble.running) "Выключить пузырь" else "Включить пузырь",
                            tint = if (bubble.running) ButtonBlue else LocalContentColor.current,
                        )
                    }
                }
                IconButton(onClick = { vm.navigate(Screen.History) }) {
                    Icon(Icons.Filled.History, contentDescription = "История")
                }
                IconButton(onClick = { vm.navigate(Screen.Settings) }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Настройки")
                }
                if (onClose != null) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Свернуть")
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                actionIconContentColor = MaterialTheme.colorScheme.onBackground,
            ),
            windowInsets = WindowInsets(0),
        )

        // ---------- верхнее поле ввода (оформлено как нижнее) ----------
        InputBar(
            value = vm.input,
            onValueChange = { vm.input = it },
            placeholder = "Фраза на испанском, английском или русском",
            icon = Icons.Filled.ArrowDownward,
            buttonDescription = "Объяснить",
            enabled = vm.input.isNotBlank(),
            loading = vm.loading,
            imeAction = ImeAction.Search,
            voice = voice,
            voiceField = "input",
            voiceLang = if (vm.selectedLang == TargetLang.EN) "en-US" else "es-ES",
            voiceDescription = "Надиктовать (${vm.selectedLang.title.lowercase()})",
            onSubmit = { voice.cancel(); focus.clearFocus(); vm.explain() },
            onClear = if (vm.input.isNotEmpty() || entry != null || vm.error != null) vm::clearAll else null,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // ---------- прокручиваемое объяснение + чат ----------
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            // клавиатура поверх списка — даём докрутить содержимое до её верхнего края
            contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp + if (chatFocused) 0.dp else imeBottom),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                vm.loading -> item { LoadingBlock("Разбираю фразу…") }
                vm.error != null -> item { ErrorBlock(vm.error!!, onRetry = vm::explain) }
                entry != null -> {
                    explanationItems(
                        entry, vm.selectedLang.code,
                        onSpeak = vm::speak,
                        moreLoading = vm.moreLoading,
                        onMore = vm::loadMoreExamples,
                    )
                    chatItems(entry.chat, vm.chatLoading, vm.chatError, onRetry = vm::retryChat)
                }
                else -> item { EmptyHint() }
            }
        }

        // ---------- закреплённое поле чата ----------
        if (chatVisible) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            InputBar(
                value = vm.chatInput,
                onValueChange = { vm.chatInput = it },
                placeholder = "Спросите об этой фразе…",
                icon = Icons.Filled.ArrowUpward,
                buttonDescription = "Отправить",
                enabled = vm.chatInput.isNotBlank(),
                loading = vm.chatLoading,
                imeAction = ImeAction.Send,
                voice = voice,
                voiceField = "chat",
                onFocusChange = { chatFocused = it },
                voiceLang = "ru-RU",
                voiceDescription = "Надиктовать (русский)",
                onSubmit = { voice.cancel(); vm.sendChat() },
                onClear = null,
            )
        }
    }
}

/** Строка ввода: скруглённое поле + круглая синяя кнопка со стрелкой. Используется сверху и снизу. */
@Composable
private fun InputBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    buttonDescription: String,
    enabled: Boolean,
    loading: Boolean,
    imeAction: ImeAction,
    voice: VoiceInput,
    voiceField: String,
    voiceLang: String,
    voiceDescription: String,
    onFocusChange: (Boolean) -> Unit = {},
    onSubmit: () -> Unit,
    onClear: (() -> Unit)?,
) {
    val listening = voice.activeField == voiceField
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).onFocusChanged { onFocusChange(it.isFocused) },
            placeholder = { Text(if (listening) "Говорите…" else placeholder, color = Muted) },
            maxLines = 4,
            shape = RoundedCornerShape(22.dp),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MicButton(
                        listening = listening,
                        level = if (listening) voice.level else 0f,
                        description = voiceDescription,
                        onClick = { voice.toggle(voiceField, voiceLang, value, onValueChange) },
                    )
                    if (onClear != null) {
                        IconButton(onClick = { voice.cancel(); onClear() }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Стереть всё", tint = Muted)
                        }
                    }
                }
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = imeAction),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }, onSend = { onSubmit() }),
        )
        Spacer(Modifier.width(8.dp))
        RoundIconButton(48.dp, icon, buttonDescription, enabled, loading, onSubmit)
    }
}

/** Микрофон в поле ввода: во время записи — красный, с пульсацией по громкости голоса. */
@Composable
private fun MicButton(listening: Boolean, level: Float, description: String, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (listening) 1f + level * 0.5f else 1f, label = "mic")
    IconButton(onClick = onClick) {
        Box(contentAlignment = Alignment.Center) {
            if (listening) {
                Box(
                    Modifier
                        .size(34.dp)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(CircleShape)
                        .background(MicRed.copy(alpha = 0.22f))
                )
            }
            Icon(
                if (listening) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = if (listening) "Остановить запись" else description,
                tint = if (listening) MicRed else Muted,
            )
        }
    }
}

private val MicRed = Color(0xFFFF5A5F)

@Composable
private fun RoundIconButton(
    size: Dp,
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (enabled || loading) ButtonBlue else ButtonBlueDisabled)
            .clickable(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(size * 0.45f), color = Color.White, strokeWidth = 2.5.dp)
        } else {
            Icon(
                icon,
                contentDescription = description,
                tint = if (enabled) Color.White else Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

@Composable
private fun LanguagePicker(selected: TargetLang, onSelect: (TargetLang) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, contentPadding = PaddingValues(start = 8.dp, end = 0.dp)) {
            Text("${flag(selected)} ${selected.short}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Выбрать язык", tint = MaterialTheme.colorScheme.onBackground)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Text(
                "Изучаемый язык",
                style = MaterialTheme.typography.labelMedium,
                color = Muted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            TargetLang.entries.forEach { lang ->
                DropdownMenuItem(
                    text = {
                        Text(
                            "${flag(lang)}  ${lang.title}",
                            fontWeight = if (lang == selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = { onSelect(lang); open = false },
                )
            }
        }
    }
}

/** В основном окне — отступы под обе системные панели; в панели поверх приложений — только под нижнюю. */
fun Modifier.screenInsets(inPanel: Boolean): Modifier =
    if (inPanel) this.navigationBarsPadding() else this.systemBarsPadding()

fun flag(lang: TargetLang) = when (lang) {
    TargetLang.ES -> "🇪🇸"
    TargetLang.EN -> "🇬🇧"
}

@Composable
fun LoadingBlock(text: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = ButtonBlue)
        Spacer(Modifier.height(16.dp))
        Text(text, color = Muted)
    }
}

@Composable
fun ErrorBlock(message: String, onRetry: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Text("Не получилось", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
        Spacer(Modifier.height(4.dp))
        Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
        TextButton(onClick = onRetry) { Text("Повторить") }
    }
}

@Composable
private fun EmptyHint() {
    Column(
        Modifier.fillMaxWidth().padding(top = 56.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Введите слово или фразу", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(8.dp))
        Text(
            "Испанскую или английскую фразу объясню как есть. Русскую — переведу на выбранный язык и объясню перевод.",
            color = Muted,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}
