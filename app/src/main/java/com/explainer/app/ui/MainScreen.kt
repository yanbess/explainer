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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.unit.IntOffset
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
import com.explainer.app.data.Lang
import com.explainer.app.i18n.LocalStrings
import com.explainer.app.voice.VoiceInput
import com.explainer.app.voice.rememberVoiceInput

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    vm: MainViewModel,
    inPanel: Boolean = false,
    onClose: (() -> Unit)? = null,
    onFullScreen: (() -> Unit)? = null,
    onFloat: (() -> Unit)? = null,
    onMinimize: (() -> Unit)? = null,
    /** Window over other apps: the keyboard covers it instead of resizing it. */
    keyboardOverlays: Boolean = false,
) {
    val s = LocalStrings.current
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()
    val entry = vm.current
    val voice = rememberVoiceInput(s)
    // Full screen: the keyboard lifts the screen only for the chat field; for the top field it covers the list.
    // Floating window: the keyboard always covers the window, and the chat field rides on top of the keyboard.
    val chatFocused = vm.chatFocused
    val chatVisible = entry != null && !vm.loading
    LaunchedEffect(chatVisible) { if (!chatVisible) vm.chatFocused = false }
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val imeBottomPx = imeInsets.getBottom(density)
    val imeBottom = with(density) { imeBottomPx.toDp() }
    val liftChat = keyboardOverlays && chatFocused && imeBottomPx > 0
    // сменили язык или открыли другую запись — прерываем диктовку
    LaunchedEffect(vm.selectedLang, entry?.id) { voice.cancel() }

    // The keyboard covers the bottom of the floating window: scroll the conversation up by as much.
    LaunchedEffect(keyboardOverlays && chatFocused) {
        if (!(keyboardOverlays && chatFocused)) return@LaunchedEffect
        var last = imeBottomPx
        snapshotFlow { imeInsets.getBottom(density) }.collect { now ->
            val d = now - last
            last = now
            if (d > 0) listState.scrollBy(d.toFloat())
        }
    }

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
            .then(if (chatFocused && !keyboardOverlays) Modifier.imePadding() else Modifier)
    ) {
        TopAppBar(
            // in the floating window the buttons need the room
            title = { if (!inPanel) Text("Explainer", fontWeight = FontWeight.SemiBold) },
            actions = {
                LanguagePicker(vm.selectedLang, vm.learnChoices, vm.uiLang, onSelect = vm::selectLang)
                if (onFloat != null) {
                    IconButton(onClick = onFloat) {
                        Icon(Icons.Filled.PictureInPictureAlt, contentDescription = s.floatingWindow)
                    }
                }
                if (onMinimize != null) {
                    IconButton(onClick = { voice.cancel(); focus.clearFocus(); onMinimize() }) {
                        Icon(Icons.Filled.KeyboardDoubleArrowRight, contentDescription = s.toEdge)
                    }
                }
                if (onFullScreen != null) {
                    IconButton(onClick = onFullScreen) {
                        Icon(Icons.Filled.OpenInFull, contentDescription = s.fullScreen)
                    }
                }
                IconButton(onClick = { vm.navigate(Screen.History) }) {
                    Icon(Icons.Filled.History, contentDescription = s.history)
                }
                IconButton(onClick = { vm.navigate(Screen.Settings) }) {
                    Icon(Icons.Filled.Settings, contentDescription = s.settings)
                }
                if (onClose != null) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = s.close)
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
            placeholder = s.inputPlaceholder,
            icon = Icons.Filled.ArrowDownward,
            buttonDescription = s.explain,
            enabled = vm.input.isNotBlank(),
            loading = vm.loading,
            imeAction = ImeAction.Search,
            voice = voice,
            voiceField = "input",
            voiceLang = vm.selectedLang.locale,
            voiceLangName = vm.selectedLang.inSentence(vm.uiLang),
            onSubmit = { voice.cancel(); focus.clearFocus(); vm.explain() },
            onClear = if (vm.input.isNotEmpty() || entry != null || vm.error != null) vm::clearAll else null,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // ---------- прокручиваемое объяснение + чат ----------
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            // клавиатура поверх списка — даём докрутить содержимое до её верхнего края
            contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp + if (chatFocused && !keyboardOverlays) 0.dp else imeBottom),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                vm.loading -> item { LoadingBlock(s.analyzing) }
                vm.error != null -> item { ErrorBlock(vm.error!!, onRetry = vm::explain) }
                entry != null -> {
                    explanationItems(
                        entry, vm.selectedLang.code, s,
                        onSpeak = vm::speak,
                        moreLoading = vm.moreLoading,
                        onMore = vm::loadMoreExamples,
                    )
                    chatItems(entry.chat, vm.chatLoading, vm.chatError, s, onRetry = vm::retryChat)
                }
                else -> item { EmptyHint(vm.selectedLang.inSentence(vm.uiLang), vm.ui.inSentence(vm.uiLang)) }
            }
        }

        // ---------- закреплённое поле чата ----------
        if (chatVisible) {
            // in the floating window the chat field is drawn on top of the list, right above the keyboard
            Column(if (liftChat) Modifier.offset { IntOffset(0, -imeBottomPx) } else Modifier) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            InputBar(
                value = vm.chatInput,
                onValueChange = { vm.chatInput = it },
                placeholder = s.chatPlaceholder,
                icon = Icons.Filled.ArrowUpward,
                buttonDescription = s.send,
                enabled = vm.chatInput.isNotBlank(),
                loading = vm.chatLoading,
                imeAction = ImeAction.Send,
                voice = voice,
                voiceField = "chat",
                onFocusChange = { vm.chatFocused = it },
                voiceLang = vm.ui.locale,
                voiceLangName = vm.ui.inSentence(vm.uiLang),
                onSubmit = { voice.cancel(); vm.sendChat() },
                onClear = null,
            )
            }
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
    voiceLangName: String,
    onFocusChange: (Boolean) -> Unit = {},
    onSubmit: () -> Unit,
    onClear: (() -> Unit)?,
) {
    val s = LocalStrings.current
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
            placeholder = { Text(if (listening) s.listening else placeholder, color = Muted) },
            maxLines = 4,
            shape = RoundedCornerShape(22.dp),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MicButton(
                        listening = listening,
                        level = if (listening) voice.level else 0f,
                        description = s.dictate(voiceLangName),
                        stopDescription = s.stopRecording,
                        onClick = { voice.toggle(voiceField, voiceLang, voiceLangName, value, onValueChange) },
                    )
                    if (onClear != null) {
                        IconButton(onClick = { voice.cancel(); onClear() }) {
                            Icon(Icons.Filled.Clear, contentDescription = s.clearAll, tint = Muted)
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
private fun MicButton(listening: Boolean, level: Float, description: String, stopDescription: String, onClick: () -> Unit) {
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
                contentDescription = if (listening) stopDescription else description,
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
private fun LanguagePicker(selected: Lang, choices: List<Lang>, uiLang: String, onSelect: (Lang) -> Unit) {
    val s = LocalStrings.current
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, contentPadding = PaddingValues(start = 8.dp, end = 0.dp)) {
            Text("${selected.flag} ${selected.code.uppercase()}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = s.chooseLanguage, tint = MaterialTheme.colorScheme.onBackground)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Text(
                s.learningLanguage,
                style = MaterialTheme.typography.labelMedium,
                color = Muted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            choices.forEach { lang ->
                DropdownMenuItem(
                    text = {
                        Text(
                            "${lang.flag}  ${lang.name(uiLang)}",
                            fontWeight = if (lang == selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = { onSelect(lang); open = false },
                )
            }
        }
    }
}

/** Full screen: padding for both system bars; floating window: only for the bottom one. */
fun Modifier.screenInsets(inPanel: Boolean): Modifier =
    if (inPanel) this.navigationBarsPadding() else this.systemBarsPadding()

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
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Text(s.errorTitle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
        Spacer(Modifier.height(4.dp))
        Text(message, color = MaterialTheme.colorScheme.onErrorContainer)
        TextButton(onClick = onRetry) { Text(s.retry) }
    }
}

@Composable
private fun EmptyHint(target: String, ui: String) {
    val s = LocalStrings.current
    Column(
        Modifier.fillMaxWidth().padding(top = 56.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(s.emptyTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(8.dp))
        Text(
            s.emptyBody(target, ui),
            color = Muted,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}
