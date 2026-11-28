package com.explainer.app.data

import kotlinx.serialization.Serializable

/** Изучаемый язык, выбираемый в выпадающем списке. */
enum class TargetLang(val code: String, val title: String, val short: String) {
    ES("es", "Испанский", "ES"),
    EN("en", "Английский", "EN");

    companion object {
        fun fromCode(code: String?): TargetLang = entries.firstOrNull { it.code == code } ?: ES
    }
}

fun languageName(code: String): String = when (code) {
    "es" -> "испанский"
    "en" -> "английский"
    "ru" -> "русский"
    else -> "другой язык"
}

@Serializable
data class Example(
    val text: String = "",
    val translation: String = "",
)

@Serializable
data class WordForm(
    val label: String = "",
    val form: String = "",
    val transcription: String = "",
    val example: String = "",
    val translation: String = "",
)

@Serializable
data class WordInfo(
    val word: String = "",
    val lemma: String = "",
    /** Транскрипция слова: "/IPA/ · [по-русски]". */
    val transcription: String = "",
    val partOfSpeech: String = "",
    val meaning: String = "",
    val usage: String = "",
    val forms: List<WordForm> = emptyList(),
    val examples: List<Example> = emptyList(),
)

@Serializable
data class Explanation(
    val detectedLanguage: String = "es",
    val targetLanguage: String = "es",
    val phrase: String = "",
    /** Транскрипция фразы: "/IPA/ · [по-русски]". */
    val transcription: String = "",
    /** Что исправлено во вводе (ударения, ñ, ¿¡, пунктуация, грамматика); пусто — ошибок не было. */
    val corrections: String = "",
    val translation: String = "",
    val meaning: String = "",
    val usage: String = "",
    val examples: List<Example> = emptyList(),
    val words: List<WordInfo> = emptyList(),
)

@Serializable
data class ExamplesResponse(
    val examples: List<Example> = emptyList(),
)

@Serializable
data class ChatMessage(
    val role: String, // "user" | "assistant"
    val text: String,
)

@Serializable
data class HistoryEntry(
    val id: String,
    val createdAt: Long,
    val input: String,
    val selectedLang: String,
    val explanation: Explanation,
    val chat: List<ChatMessage> = emptyList(),
)
