package com.explainer.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.explainer.app.data.ChatMessage
import com.explainer.app.data.Example
import com.explainer.app.data.HistoryEntry
import com.explainer.app.data.WordInfo
import com.explainer.app.data.Languages
import com.explainer.app.i18n.LocalStrings
import com.explainer.app.i18n.Strings

private val CardShape = RoundedCornerShape(16.dp)
private val CorrectionBg = androidx.compose.ui.graphics.Color(0xFF1E3326)
private val CorrectionFg = androidx.compose.ui.graphics.Color(0xFF8FD9A8)

/** Key of an examples block for «More examples»: the whole phrase or a word by index. */
const val PHRASE_EXAMPLES = "phrase"
fun wordExamplesKey(index: Int) = "word-$index"

fun LazyListScope.explanationItems(
    entry: HistoryEntry,
    selectedCode: String,
    s: Strings,
    onSpeak: (String) -> Unit,
    moreLoading: Set<String> = emptySet(),
    onMore: (String) -> Unit = {},
) {
    val e = entry.explanation

    item(key = "head") {
        Card {
            // language names are shown in the language the entry was explained in
            val ui = entry.uiLang
            val target = Languages.byCode(e.targetLanguage)
            val detected = Languages.findOrNull(e.detectedLanguage)
            // the input was in the student's own (or a not learnable) language and got translated
            val translated = e.detectedLanguage != e.targetLanguage && e.detectedLanguage != "other"
            val note = when {
                e.detectedLanguage == "other" -> s.noteUnknown(target.inSentence(ui))
                translated -> s.noteTranslated(
                    detected?.inSentence(ui) ?: e.detectedLanguage,
                    target.inSentence(ui),
                )
                e.targetLanguage != selectedCode -> s.noteDetected(target.inSentence(ui))
                else -> target.name(ui)
            }.replaceFirstChar { it.titlecase() }
            Text("${target.flag}  $note", style = MaterialTheme.typography.labelMedium, color = Accent)
            Spacer(Modifier.height(6.dp))
            val corrected = !translated && e.phrase.isNotBlank() && e.phrase.trim() != entry.input.trim()
            if (translated) {
                Text(entry.input, color = Muted, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(2.dp))
            } else if (corrected) {
                // what the learner wrote is struck through, the correct version is below
                Text(
                    entry.input,
                    color = Muted,
                    style = MaterialTheme.typography.bodyMedium,
                    textDecoration = TextDecoration.LineThrough,
                )
                Spacer(Modifier.height(2.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                SelectionContainer(Modifier.weight(1f)) {
                    Text(e.phrase, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                }
                SpeakButton { onSpeak(e.phrase) }
            }
            Transcription(e.transcription, MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(4.dp))
            SelectionContainer {
                Text(e.translation, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
            }
            if (e.corrections.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(CorrectionBg, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Icon(
                        Icons.Filled.Spellcheck,
                        contentDescription = null,
                        tint = CorrectionFg,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    SelectionContainer {
                        Text(
                            "${s.corrected} ${e.corrections}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CorrectionFg,
                        )
                    }
                }
            }
        }
    }

    if (e.meaning.isNotBlank()) item(key = "meaning") { TextCard(s.meaning, e.meaning) }
    if (e.usage.isNotBlank()) item(key = "usage") { TextCard(s.usage, e.usage) }

    if (e.examples.isNotEmpty()) {
        item(key = "examples") {
            Card {
                SectionTitle(s.examples)
                e.examples.forEachIndexed { i, ex ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ExampleRow(ex, onSpeak)
                }
                MoreExamplesLink(loading = PHRASE_EXAMPLES in moreLoading) { onMore(PHRASE_EXAMPLES) }
            }
        }
    }

    if (e.words.isNotEmpty()) {
        item(key = "words-title") {
            Text(
                s.words,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp),
            )
        }
        e.words.forEachIndexed { i, w ->
            item(key = "word-$i") {
                WordCard(w, onSpeak, moreLoading = wordExamplesKey(i) in moreLoading) { onMore(wordExamplesKey(i)) }
            }
        }
    }
}

fun LazyListScope.chatItems(
    chat: List<ChatMessage>,
    loading: Boolean,
    error: String?,
    s: Strings,
    onRetry: () -> Unit,
) {
    if (chat.isEmpty() && !loading) return
    item(key = "chat-title") {
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
            Text("  ${s.chat}  ", color = Muted, style = MaterialTheme.typography.labelMedium)
            HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outline)
        }
    }
    items(chat.size, key = { "msg-$it" }) { i -> ChatBubble(chat[i]) }
    if (loading) item(key = "chat-loading") { ChatBubble(ChatMessage("assistant", s.typing), pending = true) }
    if (error != null) {
        item(key = "chat-error") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.errorContainer, CardShape)
                    .padding(12.dp)
            ) {
                Text(error, color = MaterialTheme.colorScheme.onErrorContainer)
                TextButton(onClick = onRetry) { Text(s.sendAgain) }
            }
        }
    }
}

@Composable
private fun ChatBubble(msg: ChatMessage, pending: Boolean = false) {
    val mine = msg.role == "user"
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(
            Modifier
                .widthIn(max = 340.dp)
                .background(
                    if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    RoundedCornerShape(
                        topStart = 16.dp, topEnd = 16.dp,
                        bottomStart = if (mine) 16.dp else 4.dp,
                        bottomEnd = if (mine) 4.dp else 16.dp,
                    ),
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            SelectionContainer {
                Text(
                    msg.text,
                    color = if (pending) Muted else if (mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    fontStyle = if (pending) FontStyle.Italic else FontStyle.Normal,
                )
            }
        }
    }
}

@Composable
private fun WordCard(w: WordInfo, onSpeak: (String) -> Unit, moreLoading: Boolean, onMore: () -> Unit) {
    val s = LocalStrings.current
    var expanded by rememberSaveable(w.word, w.lemma) { mutableStateOf(true) }
    Card(Modifier.animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(w.word, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = Accent)
                Transcription(w.transcription, MaterialTheme.typography.bodyMedium)
                val sub = listOfNotNull(
                    w.lemma.takeIf { it.isNotBlank() && !it.equals(w.word, ignoreCase = true) }?.let { s.fromLemma(it) },
                    w.partOfSpeech.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (sub.isNotEmpty()) Text(sub, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            SpeakButton { onSpeak(w.word.ifBlank { w.lemma }) }
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) s.collapse else s.expand,
                tint = Muted,
            )
        }
        if (expanded) {
            Spacer(Modifier.height(6.dp))
            SelectionContainer { Text(w.meaning) }
            if (w.usage.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                SelectionContainer { Text(w.usage, color = Muted, style = MaterialTheme.typography.bodyMedium) }
            }
            if (w.forms.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                SectionTitle(if (w.forms.size > 4) s.formsAndTenses else s.forms)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    w.forms.forEach { f ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(f.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SelectionContainer(Modifier.weight(1f)) {
                                    Text(f.form, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                }
                                SpeakButton { onSpeak(f.form) }
                            }
                            Transcription(f.transcription, MaterialTheme.typography.bodySmall)
                            if (f.example.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SelectionContainer(Modifier.weight(1f)) {
                                        Column {
                                            Text(f.example, fontStyle = FontStyle.Italic)
                                            Text(f.translation, color = Muted, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    SpeakButton { onSpeak(f.example) }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            SectionTitle(s.wordExamples)
            w.examples.forEachIndexed { i, ex ->
                if (i > 0) Spacer(Modifier.height(8.dp))
                ExampleRow(ex, onSpeak)
            }
            MoreExamplesLink(loading = moreLoading, onClick = onMore)
        }
    }
}

/** Transcription under the line with 🔊: "/IPA/ · [reading]". Empty (old entries): nothing is shown. */
@Composable
private fun Transcription(text: String, style: androidx.compose.ui.text.TextStyle) {
    if (text.isBlank()) return
    SelectionContainer {
        Text(text, style = style, color = TranscriptionColor, fontStyle = FontStyle.Normal)
    }
}

private val TranscriptionColor = androidx.compose.ui.graphics.Color(0xFFB9A6F2)

/** «More examples» link; a progress indicator while loading. */
@Composable
private fun MoreExamplesLink(loading: Boolean, onClick: () -> Unit) {
    val s = LocalStrings.current
    Row(
        Modifier
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = !loading, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(16.dp), color = ButtonBlue, strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text(s.loadingExamples, color = Muted, style = MaterialTheme.typography.bodyMedium)
        } else {
            Icon(Icons.Filled.Add, contentDescription = null, tint = ButtonBlue, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(s.moreExamples, color = ButtonBlue, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ExampleRow(ex: Example, onSpeak: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SelectionContainer(Modifier.weight(1f)) {
            Column {
                Text(ex.text, fontWeight = FontWeight.Medium)
                Text(ex.translation, color = Muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        SpeakButton { onSpeak(ex.text) }
    }
}

@Composable
private fun TextCard(title: String, body: String) {
    Card {
        SectionTitle(title)
        SelectionContainer { Text(body, style = MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = Muted,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, CardShape)
            .padding(16.dp)
    ) { content() }
}

@Composable
private fun SpeakButton(onClick: () -> Unit) {
    val s = LocalStrings.current
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(
            Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = s.speak,
            tint = Accent,
            modifier = Modifier.size(22.dp),
        )
    }
}
