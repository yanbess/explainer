package com.explainer.app.ui

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.explainer.app.ExplainerApp
import com.explainer.app.data.ChatMessage
import com.explainer.app.data.Explanation
import com.explainer.app.data.ExamplesResponse
import com.explainer.app.data.HistoryEntry
import com.explainer.app.data.HistoryRepository
import com.explainer.app.data.OpenAiClient
import com.explainer.app.data.Prompts
import com.explainer.app.data.SettingsStore
import com.explainer.app.data.Speaker
import com.explainer.app.data.TargetLang
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID

enum class Screen { Main, History, Settings }

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val graph = app as ExplainerApp
    private val settings: SettingsStore = graph.settings
    private val repo: HistoryRepository = graph.history
    private val client: OpenAiClient = graph.client
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val speaker = Speaker(app) { msg ->
        viewModelScope.launch { Toast.makeText(getApplication(), msg, Toast.LENGTH_LONG).show() }
    }

    val history = repo.entries

    var screen by mutableStateOf(if (settings.apiKey.isBlank()) Screen.Settings else Screen.Main)
        private set

    var input by mutableStateOf("")
    var selectedLang by mutableStateOf(TargetLang.fromCode(settings.lastLang))
        private set

    /** Текущая открытая запись (объяснение + её чат). */
    var current by mutableStateOf<HistoryEntry?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    var chatInput by mutableStateOf("")

    /** В фокусе поле чата — тогда клавиатура поднимает окно; для верхнего поля она ложится поверх. */
    var chatFocused by mutableStateOf(false)
    var chatLoading by mutableStateOf(false)
        private set
    var chatError by mutableStateOf<String?>(null)
        private set

    val apiKey: String get() = settings.apiKey
    val model: String get() = settings.model

    private var explainJob: Job? = null
    private var chatJob: Job? = null

    /** Идущие загрузки «Ещё примеры» в виде "<id записи>:<ключ блока>". */
    private var moreTags by mutableStateOf(emptySet<String>())

    /** Блоки текущей записи, для которых сейчас грузятся примеры. */
    val moreLoading: Set<String>
        get() {
            val id = current?.id ?: return emptySet()
            return moreTags.filter { it.startsWith("$id:") }.map { it.substringAfter(':') }.toSet()
        }

    /** «Ещё примеры» под блоком: key = PHRASE_EXAMPLES или wordExamplesKey(i). */
    fun loadMoreExamples(key: String) {
        val entry = current ?: return
        val tag = "${entry.id}:$key"
        if (tag in moreTags) return
        if (apiKey.isBlank()) {
            screen = Screen.Settings
            return
        }
        val e = entry.explanation
        val wordIndex = if (key.startsWith("word-")) key.removePrefix("word-").toIntOrNull() ?: return else null
        val word = wordIndex?.let { e.words.getOrNull(it) ?: return }
        val existing = word?.examples ?: e.examples

        moreTags = moreTags + tag
        viewModelScope.launch {
            try {
                val raw = client.complete(
                    apiKey = apiKey,
                    model = model,
                    messages = listOf(
                        "system" to Prompts.moreExamplesSystem(),
                        "user" to Prompts.moreExamplesUser(e, word, existing, count = if (word != null) 3 else 4),
                    ),
                    responseFormat = Prompts.examplesFormat,
                )
                val added = json.decodeFromString<ExamplesResponse>(raw).examples
                    .filter { new -> new.text.isNotBlank() && existing.none { it.text.trim().equals(new.text.trim(), ignoreCase = true) } }
                if (added.isEmpty()) return@launch

                // берём самую свежую версию записи (пока грузили, мог добавиться чат)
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
                Toast.makeText(getApplication(), e.message ?: "Не удалось загрузить примеры", Toast.LENGTH_LONG).show()
            } finally {
                moreTags = moreTags - tag
            }
        }
    }

    fun navigate(to: Screen) {
        screen = to
    }

    /** Запуск с готовым текстом (пункт «Объяснить» в меню выделенного текста). */
    fun startWith(text: String) {
        clearAll()
        input = text
        if (apiKey.isBlank()) {
            screen = Screen.Settings
            return
        }
        screen = Screen.Main
        explain()
    }

    fun selectLang(lang: TargetLang) {
        selectedLang = lang
        settings.lastLang = lang.code
    }

    fun explain() {
        val text = input.trim()
        if (text.isEmpty() || loading) return
        if (apiKey.isBlank()) {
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
        explainJob = viewModelScope.launch {
            try {
                val raw = client.complete(
                    apiKey = apiKey,
                    model = model,
                    messages = listOf(
                        "system" to Prompts.explainSystem(lang),
                        "user" to text,
                    ),
                    responseFormat = Prompts.explanationFormat,
                )
                val explanation = json.decodeFromString<Explanation>(raw)
                val entry = HistoryEntry(
                    id = UUID.randomUUID().toString(),
                    createdAt = System.currentTimeMillis(),
                    input = text,
                    selectedLang = lang.code,
                    explanation = explanation,
                )
                current = entry
                repo.upsert(entry)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Неизвестная ошибка"
            } finally {
                loading = false
            }
        }
    }

    /** Кнопка «стереть всё»: очищает поле, объяснение и чат. Запись остаётся в истории. */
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

    fun sendChat() {
        val text = chatInput.trim()
        val entry = current ?: return
        if (text.isEmpty() || chatLoading) return
        chatInput = ""
        chatError = null
        val withQuestion = entry.copy(chat = entry.chat + ChatMessage("user", text))
        current = withQuestion
        chatLoading = true
        chatJob = viewModelScope.launch {
            repo.upsert(withQuestion)
            try {
                // Модель не помнит прошлые запросы, поэтому отправляем краткий контекст фразы
                // и последние реплики чата (не всё объяснение целиком — экономим токены).
                val messages = buildList {
                    add("system" to Prompts.chatSystem(withQuestion.explanation))
                    withQuestion.chat.takeLast(MAX_CHAT_CONTEXT).forEach { add(it.role to it.text) }
                }
                val answer = client.complete(apiKey, model, messages)
                val latest = current?.takeIf { it.id == withQuestion.id } ?: withQuestion
                val updated = latest.copy(chat = latest.chat + ChatMessage("assistant", answer.trim()))
                if (current?.id == updated.id) current = updated
                repo.upsert(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                chatError = e.message ?: "Неизвестная ошибка"
            } finally {
                chatLoading = false
            }
        }
    }

    fun retryChat() {
        val entry = current ?: return
        val last = entry.chat.lastOrNull() ?: return
        if (last.role != "user") return
        // убираем неотвеченный вопрос и отправляем его заново
        current = entry.copy(chat = entry.chat.dropLast(1))
        chatInput = last.text
        sendChat()
    }

    fun openFromHistory(entry: HistoryEntry) {
        explainJob?.cancel()
        chatJob?.cancel()
        loading = false
        chatLoading = false
        error = null
        chatError = null
        chatInput = ""
        input = entry.input
        selectedLang = TargetLang.fromCode(entry.selectedLang)
        current = entry
        screen = Screen.Main
    }

    fun deleteFromHistory(id: String) {
        if (current?.id == id) clearAll()
        viewModelScope.launch { repo.delete(id) }
    }

    fun clearHistory() {
        clearAll()
        viewModelScope.launch { repo.clear() }
    }

    fun saveSettings(newKey: String, newModel: String) {
        settings.apiKey = newKey
        settings.model = newModel
        screen = Screen.Main
        if (input.isNotBlank() && current == null && !loading) explain()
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
