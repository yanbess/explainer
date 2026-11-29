package com.explainer.app.data

import android.content.Context
import android.speech.tts.TextToSpeech
import com.explainer.app.i18n.Strings
import java.util.Locale

/** Pronunciation through the system text-to-speech engine (free, works offline if the voice is installed). */
class Speaker(
    context: Context,
    private val strings: () -> Strings,
    private val uiLang: () -> String,
    private val onProblem: (String) -> Unit,
) {

    @Volatile
    private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
    }

    fun speak(text: String, langCode: String) {
        if (text.isBlank()) return
        if (!ready) {
            onProblem(strings().ttsNotReady)
            return
        }
        val lang = Languages.byCode(langCode)
        var result = tts.setLanguage(Locale.forLanguageTag(lang.locale))
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            result = tts.setLanguage(Locale.forLanguageTag(langCode))
        }
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            onProblem(strings().noVoice(lang.name(uiLang())))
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
