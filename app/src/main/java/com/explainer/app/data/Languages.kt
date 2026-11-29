package com.explainer.app.data

import java.util.Locale

/**
 * A language the app knows about.
 * [locale] is used for text-to-speech and speech recognition.
 */
data class Lang(val code: String, val flag: String, val locale: String) {

    /** Name of this language written in [inLang] (e.g. "испанский" for es in ru), capitalized. */
    fun name(inLang: String): String {
        val n = Locale.forLanguageTag(code).getDisplayLanguage(Locale.forLanguageTag(inLang))
        return n.replaceFirstChar { it.titlecase(Locale.forLanguageTag(inLang)) }
    }

    /** Name as used inside a sentence (lowercase in languages that write it so: "испанский", "inglés"). */
    fun inSentence(inLang: String): String =
        Locale.forLanguageTag(code).getDisplayLanguage(Locale.forLanguageTag(inLang))

    /** Name of the language in itself ("Español", "Deutsch"). */
    val nativeName: String get() = name(code)

    /** English name, used in prompts. */
    val englishName: String get() = Locale.forLanguageTag(code).getDisplayLanguage(Locale.ENGLISH)
}

object Languages {

    /** Languages that can be learned. */
    val learn: List<Lang> = listOf(
        Lang("en", "🇬🇧", "en-US"),
        Lang("es", "🇪🇸", "es-ES"),
        Lang("fr", "🇫🇷", "fr-FR"),
        Lang("de", "🇩🇪", "de-DE"),
        Lang("it", "🇮🇹", "it-IT"),
        Lang("pt", "🇧🇷", "pt-BR"),
        Lang("ru", "🇷🇺", "ru-RU"),
        Lang("uk", "🇺🇦", "uk-UA"),
        Lang("pl", "🇵🇱", "pl-PL"),
        Lang("nl", "🇳🇱", "nl-NL"),
        Lang("sv", "🇸🇪", "sv-SE"),
        Lang("tr", "🇹🇷", "tr-TR"),
        Lang("el", "🇬🇷", "el-GR"),
        Lang("zh", "🇨🇳", "zh-CN"),
        Lang("ja", "🇯🇵", "ja-JP"),
        Lang("ko", "🇰🇷", "ko-KR"),
        Lang("ar", "🇸🇦", "ar-SA"),
        Lang("hi", "🇮🇳", "hi-IN"),
    )

    /** Interface languages (fully translated). Explanations and chat replies use the same language. */
    val ui: List<Lang> = listOf("en", "ru", "uk", "es", "de", "fr", "pt", "it").map { byCode(it) }

    fun byCode(code: String?): Lang =
        learn.firstOrNull { it.code == code } ?: learn.first()

    fun findOrNull(code: String?): Lang? = learn.firstOrNull { it.code == code }

    /** Learnable languages without the interface language itself. */
    fun learnFor(uiLang: String): List<Lang> = learn.filter { it.code != uiLang }

    /** Default UI language: the phone language if it is supported, otherwise English. */
    fun defaultUi(): String {
        val sys = Locale.getDefault().language
        return ui.firstOrNull { it.code == sys }?.code ?: "en"
    }

    /** Sensible default language to learn for a given interface language. */
    fun defaultLearn(uiLang: String): String = if (uiLang == "en") "es" else "en"

    /** Flag for history and headers; "🌐" for unknown codes. */
    fun flag(code: String): String = findOrNull(code)?.flag ?: "🌐"
}
