package com.explainer.app.data

import kotlinx.serialization.Serializable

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
    /** Word transcription: "/IPA/ · [reading]". */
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
    /** Phrase transcription: "/IPA/ · [reading]". */
    val transcription: String = "",
    /** What was fixed in the input (accents, special letters, punctuation, grammar); empty if nothing. */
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
    /** Interface language at the time of the request: explanations are written in it. Old entries were Russian. */
    val uiLang: String = "ru",
    val explanation: Explanation,
    val chat: List<ChatMessage> = emptyList(),
)
