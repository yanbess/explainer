package com.explainer.app.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.explainer.app.i18n.Strings

/**
 * Голосовой ввод через системный SpeechRecognizer (без диалога Google),
 * поэтому работает и в обычном окне, и в панели поверх других приложений.
 * Одновременно слушает только одно поле — [activeField].
 */
class VoiceInput(private val context: Context, private val strings: () -> Strings) {

    /** Поле, которое сейчас слушает микрофон, или null. */
    var activeField by mutableStateOf<String?>(null)
        private set

    /** Громкость речи 0..1 — для анимации кнопки. */
    var level by mutableFloatStateOf(0f)
        private set

    private var recognizer: SpeechRecognizer? = null

    /**
     * Начать распознавание для поля [field] на языке [langTag] (например "es-ES").
     * [onText] получает уже готовый текст поля: то, что было до начала диктовки, + распознанное.
     */
    fun toggle(field: String, langTag: String, langName: String, currentText: String, onText: (String) -> Unit) {
        if (activeField == field) {
            stop()
            return
        }
        cancel()
        if (!hasPermission(context)) {
            MicPermissionActivity.request(context) { granted ->
                if (granted) start(field, langTag, langName, currentText, onText)
            }
            return
        }
        start(field, langTag, langName, currentText, onText)
    }

    private fun start(field: String, langTag: String, langName: String, currentText: String, onText: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            toast(strings().noRecognizer)
            return
        }
        val base = currentText.trimEnd()
        fun join(spoken: String): String {
            val s = spoken.trim()
            return when {
                s.isEmpty() -> currentText
                base.isEmpty() -> s.replaceFirstChar { it.uppercase() }
                else -> "$base $s"
            }
        }

        val r = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrElse {
            toast(strings().recognizerStartFailed)
            return
        }
        recognizer = r
        activeField = field
        level = 0f

        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                level = 0f
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (recognizer !== r) return
                best(partialResults)?.let { onText(join(it)) }
            }

            override fun onResults(results: Bundle?) {
                if (recognizer !== r) return
                best(results)?.let { onText(join(it)) }
                finish(r)
            }

            override fun onError(error: Int) {
                if (recognizer !== r) return
                finish(r)
                errorText(error, langName)?.let(::toast)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        runCatching { r.startListening(intent) }.onFailure {
            finish(r)
            toast(strings().recognizerStartFailed)
        }
    }

    /** Остановить запись — уже сказанное будет распознано. */
    fun stop() {
        val r = recognizer ?: return
        runCatching { r.stopListening() }.onFailure { finish(r) }
    }

    /** Прервать без результата. */
    fun cancel() {
        recognizer?.let(::finish)
    }

    private fun finish(r: SpeechRecognizer) {
        runCatching { r.destroy() }
        if (recognizer === r) {
            recognizer = null
            activeField = null
            level = 0f
        }
    }

    private fun best(b: Bundle?): String? =
        b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }

    private fun errorText(error: Int, langName: String): String? = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> strings().didntCatch
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
            strings().recognitionNetwork
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> strings().noMicPermission
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> strings().recognizerBusy
        SpeechRecognizer.ERROR_AUDIO -> strings().audioError
        SpeechRecognizer.ERROR_CLIENT -> null // usually after a manual stop
        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
        ) {
            strings().recognitionLangUnavailable(langName)
        } else {
            strings().recognitionError(error)
        }
    }

    private fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    companion object {
        fun hasPermission(context: Context) =
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
}

@Composable
fun rememberVoiceInput(strings: Strings): VoiceInput {
    val context = LocalContext.current
    val current = rememberUpdatedState(strings)
    val voice = remember(context) { VoiceInput(context.applicationContext) { current.value } }
    DisposableEffect(voice) { onDispose { voice.cancel() } }
    return voice
}
