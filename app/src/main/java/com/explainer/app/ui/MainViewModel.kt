package com.explainer.app.ui

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.explainer.app.ExplainerApp
import com.explainer.app.data.AiClient
import com.explainer.app.data.ChatMessage
import com.explainer.app.data.Example
import com.explainer.app.data.ExamplesResponse
import com.explainer.app.data.Explanation
import com.explainer.app.data.HistoryEntry
import com.explainer.app.data.HistoryRepository
import com.explainer.app.data.Lang
import com.explainer.app.data.Languages
import com.explainer.app.data.Prompts
import com.explainer.app.data.Provider
import com.explainer.app.data.SettingsStore
import com.explainer.app.data.Speaker
import com.explainer.app.i18n.Strings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.util.UUID

enum class Screen { Onboarding, Main, History, Settings }

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val graph = app as ExplainerApp
    private val settings: SettingsStore = graph.settings
    private val repo: HistoryRepository = graph.history
    private val client: AiClient = graph.client
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    /** Interface language: also the language of explanations and chat replies. */
    var uiLang by mutableStateOf(settings.uiLang)
        private set
    val ui: Lang get() = Languages.byCode(uiLang)
    val strings: Strings by derivedStateOf { Strings.of(uiLang) }

    private val speaker = Speaker(app, { strings }, { uiLang }) { msg ->
        viewModelScope.launch { Toast.makeText(getApplication(), msg, Toast.LENGTH_LONG).show() }
    }

    val history = repo.entries

    var screen by mutableStateOf(
        when {
            !settings.onboarded -> Screen.Onboarding
            settings.config.apiKey.isBlank() -> Screen.Settings
            else -> Screen.Main
        }
    )
        private set

    var input by mutableStateOf("")
    var selectedLang by mutableStateOf(Languages.byCode(settings.learnLang))
        private set

    /** The open entry (explanation + its chat). */
    var current by mutableStateOf<HistoryEntry?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    var chatInput by mutableStateOf("")

    /** The chat field is focused: then the keyboard lifts the window; for the top field it overlays it. */
    var chatFocused by mutableStateOf(false)
    var chatLoading by mutableStateOf(false)
        private set
    var chatError by mutableStateOf<String?>(null)
        private set

    // ---- AI settings (read through, the store caches nothing sensitive in Compose state) ----
    val provider: Provider get() = settings.provider
    fun apiKey(p: Provider) = settings.apiKey(p)
    fun model(p: Provider) = settings.model(p)
    private val hasKey: Boolean get() = settings.config.apiKey.isNotBlank()

    private var explainJob: Job? = null
    private var chatJob: Job? = null

    /** Running «More examples» loads as "<entry id>:<block key>". */
    private var moreTags by mutableStateOf(emptySet<String>())

    /** Blocks of the open entry that are loading examples right now. */
    val moreLoading: Set<String>
        get() {
            val id = current?.id ?: return emptySet()
            return moreTags.filter { it.startsWith("$id:") }.map { it.substringAfter(':') }.toSet()
        }

    /** Languages offered in the top bar: everything except the interface language. */
    val learnChoices: List<Lang> get() = Languages.learnFor(uiLang)

    // ---------------- setup ----------------

    fun completeOnboarding(ui: String, learn: String, p: Provider, key: String, model: String) {
        applySettings(ui, learn, p, key, model)
        settings.onboarded = true
        screen = Screen.Main
    }

    fun saveSettings(ui: String, learn: String, p: Provider, key: String, model: String) {
        applySettings(ui, learn, p, key, model)
        screen = Screen.Main
        if (input.isNotBlank() && current == null && !loading) explain()
    }

    private fun applySettings(ui: String, learn: String, p: Provider, key: String, model: String) {
        settings.uiLang = ui
        uiLang = ui
        val learnCode = if (learn == ui) Languages.defaultLearn(ui) else learn
        selectLang(Languages.byCode(learnCode))
        settings.setProviderConfig(p, key, model)
    }

    /** The interface language chosen on the first wizard step is applied right away. */
    fun previewUiLang(code: String) {
        uiLang = code
    }

    fun navigate(to: Screen) {
        screen = to
    }

    fun selectLang(lang: Lang) {
        selectedLang = lang
        settings.learnLang = lang.code
    }

    // ---------------- explanation ----------------

    /** Start with ready text («Explain» in the text selection menu). */
    fun startWith(text: String) {
        clearAll()
        input = text
        if (!settings.onboarded) return
        if (!hasKey) {
            screen = Screen.Settings
            return
        }
        screen = Screen.Main
        explain()
    }

    fun explain() {
        val text = input.trim()
        if (text.isEmpty() || loading) return
        if (!hasKey) {
            screen = Screen.Settings
            return
        }
        chatJob?.cancel()
        chatLoading = false
        chatError = null
        error = null
        current = null
        loading = true
        val lang = selectedLang
        val uiNow = ui
        val s = strings
        explainJob = viewModelScope.launch {
            try {
                val raw = client.complete(
                    cfg = settings.config,
                    messages = listOf(
                        "system" to Prompts.explainSystem(uiNow, lang),
                        "user" to text,
                    ),
                    schema = Prompts.explanationSchema,
                    s = s,
                )
                val explanation = decode<Explanation>(raw, s)
                val entry = HistoryEntry(
                    id = UUID.randomUUID().toString(),
                    createdAt = System.currentTimeMillis(),
                    input = text,
                    selectedLang = lang.code,
                    uiLang = uiNow.code,
                    explanation = explanation,
                )
                current = entry
                repo.upsert(entry)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: s.unknownError
            } finally {
                loading = false
            }
        }
    }

    private inline fun <reified T> decode(raw: String, s: Strings): T = try {
        json.decodeFromString<T>(raw)
    } catch (e: SerializationException) {
        throw IllegalStateException(s.errBadFormat)
    } catch (e: IllegalArgumentException) {
        throw IllegalStateException(s.errBadFormat)
    }

    /** «More examples» under a block: key = PHRASE_EXAMPLES or wordExamplesKey(i). */
    fun loadMoreExamples(key: String) {
        val entry = current ?: return
        val tag = "${entry.id}:$key"
        if (tag in moreTags) return
        if (!hasKey) {
            screen = Screen.Settings
            return
        }
        val e = entry.explanation
        val wordIndex = if (key.startsWith("word-")) key.removePrefix("word-").toIntOrNull() ?: return else null
        val word = wordIndex?.let { e.words.getOrNull(it) ?: return }
        val existing: List<Example> = word?.examples ?: e.examples
        val s = strings

        moreTags = moreTags + tag
        viewModelScope.launch {
            try {
                val raw = client.complete(
                    cfg = settings.config,
                    messages = listOf(
                        // translations match the language the entry was explained in
                        "system" to Prompts.moreExamplesSystem(Languages.byCode(entry.uiLang)),
                        "user" to Prompts.moreExamplesUser(e, word, existing, count = if (word != null) 3 else 4),
                    ),
                    schema = Prompts.examplesSchema,
                    s = s,
                )
                val added = decode<ExamplesResponse>(raw, s).examples
                    .filter { new -> new.text.isNotBlank() && existing.none { it.text.trim().equals(new.text.trim(), ignoreCase = true) } }
                if (added.isEmpty()) return@launch

                // take the latest version of the entry (chat messages could have been added meanwhile)
                val latest = current?.takeIf { it.id == entry.id }
                    ?: repo.entries.value.firstOrNull { it.id == entry.id }
                    ?: return@launch
                val ex = latest.explanation
                val newExplanation = if (wordIndex != null) {
                    ex.copy(words = ex.words.mapIndexed { i, w -> if (i == wordIndex) w.copy(examples = w.examples + added) else w })
                } else {
                    ex.copy(examples = ex.examples + added)
                }
                val updated = latest.copy(explanation = newExplanation)
                if (current?.id == updated.id) current = updated
                repo.upsert(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(getApplication(), e.message ?: s.examplesFailed, Toast.LENGTH_LONG).show()
            } finally {
                moreTags = moreTags - tag
            }
        }
    }

    /** «Clear all» button: clears the field, the explanation and the chat. The entry stays in history. */
    fun clearAll() {
        explainJob?.cancel()
        chatJob?.cancel()
        loading = false
        chatLoading = false
        input = ""
        chatInput = ""
        current = null
        error = null
        chatError = null
    }

    // ---------------- chat ----------------

    fun sendChat() {
        val text = chatInput.trim()
        val entry = current ?: return
        if (text.isEmpty() || chatLoading) return
        chatInput = ""
        chatError = null
        val withQuestion = entry.copy(chat = entry.chat + ChatMessage("user", text))
        current = withQuestion
        chatLoading = true
        val s = strings
        val uiNow = ui
        chatJob = viewModelScope.launch {
            repo.upsert(withQuestion)
            try {
                // The model doesn't remember previous requests: send a short context of the phrase
                // and the latest chat messages (not the whole explanation — saves tokens).
                val messages = buildList {
                    add("system" to Prompts.chatSystem(withQuestion.explanation, uiNow))
                    withQuestion.chat.takeLast(MAX_CHAT_CONTEXT).forEach { add(it.role to it.text) }
                }
                val answer = client.complete(settings.config, messages, schema = null, s = s)
                val latest = current?.takeIf { it.id == withQuestion.id } ?: withQuestion
                val updated = latest.copy(chat = latest.chat + ChatMessage("assistant", answer.trim()))
                if (current?.id == updated.id) current = updated
                repo.upsert(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                chatError = e.message ?: s.unknownError
            } finally {
                chatLoading = false
            }
        }
    }

    fun retryChat() {
        val entry = current ?: return
        val last = entry.chat.lastOrNull() ?: return
        if (last.role != "user") return
        // drop the unanswered question and send it again
        current = entry.copy(chat = entry.chat.dropLast(1))
        chatInput = last.text
        sendChat()
    }

    // ---------------- history ----------------

    fun openFromHistory(entry: HistoryEntry) {
        explainJob?.cancel()
        chatJob?.cancel()
        loading = false
        chatLoading = false
        error = null
        chatError = null
        chatInput = ""
        input = entry.input
        Languages.findOrNull(entry.selectedLang)?.takeIf { it.code != uiLang }?.let { selectedLang = it }
        current = entry
        screen = Screen.Main
    }

    /** Continue where the other window stopped (switching between full screen and floating window). */
    fun restore(entryId: String?, text: String?) {
        if (text != null) input = text
        if (entryId == null) return
        viewModelScope.launch {
            repo.awaitLoaded()
            val entry = repo.entries.value.firstOrNull { it.id == entryId } ?: return@launch
            openFromHistory(entry)
            if (text != null) input = text
        }
    }

    fun deleteFromHistory(id: String) {
        if (current?.id == id) clearAll()
        viewModelScope.launch { repo.delete(id) }
    }

    fun clearHistory() {
        clearAll()
        viewModelScope.launch { repo.clear() }
    }

    fun speak(text: String) {
        val lang = current?.explanation?.targetLanguage ?: selectedLang.code
        speaker.speak(text, lang)
    }

    override fun onCleared() {
        speaker.shutdown()
    }

    companion object {
        private const val MAX_CHAT_CONTEXT = 20
    }
}
