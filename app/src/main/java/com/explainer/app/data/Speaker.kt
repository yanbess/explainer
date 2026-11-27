package com.explainer.app.data

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Озвучка произношения через системный синтезатор речи (бесплатно, работает офлайн, если голос установлен). */
class Speaker(context: Context, private val onProblem: (String) -> Unit) {

    @Volatile
    private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
    }

    fun speak(text: String, langCode: String) {
        if (text.isBlank()) return
        if (!ready) {
            onProblem("Синтезатор речи ещё не готов или не установлен")
            return
        }
        val locale = when (langCode) {
            "en" -> Locale.US
            else -> Locale.forLanguageTag("es-ES")
        }
        var result = tts.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            result = tts.setLanguage(Locale.forLanguageTag(langCode))
        }
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            onProblem("Нет голоса для языка «${languageName(langCode)}». Установите его: Настройки → Синтез речи.")
            return
        }
        tts.setSpeechRate(0.9f)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "explainer-${System.nanoTime()}")
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
