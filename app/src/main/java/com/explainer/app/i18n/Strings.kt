package com.explainer.app.i18n

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Interface texts. English is the base; every other interface language overrides all members.
 * Language names inside the texts come already localized (see Lang.name).
 */
open class Strings {
    // ---- main screen ----
    open val inputPlaceholder = "A word or phrase in any language"
    open val explain = "Explain"
    open val send = "Send"
    open val clearAll = "Clear all"
    open val chatPlaceholder = "Ask about this phrase…"
    open val listening = "Listening…"
    open fun dictate(lang: String) = "Dictate ($lang)"
    open val stopRecording = "Stop recording"
    open val analyzing = "Analyzing the phrase…"
    open val history = "History"
    open val settings = "Settings"
    open val floatingWindow = "Open as a floating window"
    open val fullScreen = "Full screen"
    open val close = "Close"
    open val toEdge = "Hide to the screen edge"
    open val learningLanguage = "Language you're learning"
    open val chooseLanguage = "Choose language"
    open val errorTitle = "Something went wrong"
    open val retry = "Retry"
    open val emptyTitle = "Enter a word or phrase"
    open fun emptyBody(target: String, ui: String) =
        "A phrase in $target or another language is explained as is. A phrase in $ui is first translated into $target."

    // ---- explanation ----
    open fun noteTranslated(ui: String, target: String) = "$ui → translation into $target"
    open fun noteUnknown(target: String) = "Language not recognized — $target"
    open fun noteDetected(lang: String) = "Detected language: $lang"
    open val corrected = "Corrected:"
    open val meaning = "What it means"
    open val usage = "How it's used in real life"
    open val examples = "Examples"
    open val words = "Words"
    open val chat = "Chat"
    open val typing = "Typing…"
    open val sendAgain = "Send again"
    open fun fromLemma(lemma: String) = "from «$lemma»"
    open val collapse = "Collapse"
    open val expand = "Expand"
    open val formsAndTenses = "Forms and tenses"
    open val forms = "Forms"
    open val wordExamples = "Examples with the word"
    open val loadingExamples = "Loading examples…"
    open val moreExamples = "More examples"
    open val speak = "Play"

    // ---- history ----
    open val back = "Back"
    open val clearHistory = "Clear history"
    open val deleteAllQuestion = "Delete all?"
    open val no = "No"
    open val historyEmpty = "Your requests will appear here"
    open fun chatCount(n: Int) = " · chat: $n"
    open val delete = "Delete"
    open val clearHistoryTitle = "Clear history?"
    open val clearHistoryBody = "All saved explanations and chats will be deleted."
    open val deleteAll = "Delete all"
    open val cancel = "Cancel"

    // ---- settings ----
    open val interfaceLanguage = "Interface language"
    open val interfaceLanguageHint = "Explanations and chat replies are written in this language too."
    open val defaultLearnLanguage = "Language you're learning (default)"
    open val defaultLearnHint = "You can switch it any time in the top bar."
    open val aiProvider = "AI provider"
    open fun apiKey(provider: String) = "$provider API key"
    open fun keyStored(host: String) = "The key is stored encrypted only on this phone and is sent only to $host."
    open fun getKey(url: String) = "Get a key: $url"
    open val model = "Model"
    open fun modelHint(default: String) = "Default: $default. You can also type any other model name of this provider."
    open val save = "Save"
    open val showKey = "Show"
    open val hideKey = "Hide"
    open val extrasTitle = "Quick access"
    open val extrasBody =
        "The «Explainer» tile can be added to Quick Settings (✎ button in the notification shade), " +
            "and «Explain» appears in the menu when you select text in any app."

    // ---- onboarding ----
    open val welcome = "Welcome to Explainer"
    open fun step(n: Int, total: Int) = "Step $n of $total"
    open val chooseUiTitle = "Choose the interface language"
    open val chooseUiBody = "Explanations and chat replies will be in this language."
    open val chooseLearnTitle = "Which language are you learning?"
    open val chooseLearnBody = "Phrases in your language will be translated into it. You can change it later."
    open val connectAiTitle = "Connect an AI"
    open val connectAiBody =
        "Explainer works through an AI provider of your choice. Choose one and paste your API key."
    open val next = "Next"
    open val start = "Start"

    // ---- floating window ----
    open val overlayTitle = "One permission needed"
    open val overlayBody =
        "The system screen «Display over other apps» will open now.\n\n" +
            "If you see a list of apps, find «Explainer» and turn on its switch. " +
            "Then press «Back» — the floating window will appear by itself."
    open val open = "Open"
    open val overlayNotGranted = "The permission is not enabled. Turn on the switch for «Explainer» in the list."
    open fun overlayFailed(msg: String) = "Could not open the floating window: $msg"
    open val notifChannel = "Floating window"
    open val notifChannelDesc = "Shown while the Explainer floating window is open"
    open val notifTitle = "Explainer window is open"
    open val notifText = "Tap to open full screen"

    // ---- speech ----
    open val ttsNotReady = "Text-to-speech is not ready or not installed"
    open fun noVoice(lang: String) = "No voice for «$lang». Install it: Settings → Text-to-speech."
    open val noRecognizer = "Speech recognition is not available. Install or enable the Google app."
    open val recognizerStartFailed = "Could not start speech recognition"
    open val didntCatch = "Didn't catch that, try again"
    open val recognitionNetwork = "No connection to the speech recognition service"
    open val noMicPermission = "No microphone permission"
    open val recognizerBusy = "Recognition is busy, try again in a second"
    open val audioError = "Could not get sound from the microphone"
    open fun recognitionLangUnavailable(lang: String) =
        "Recognition for $lang is not available. Download it in the Google voice input settings."
    open fun recognitionError(code: Int) = "Speech recognition error ($code)"
    open val micInSettings = "Allow microphone access in the app settings"

    // ---- AI errors ----
    open val examplesFailed = "Could not load examples"
    open val unknownError = "Unknown error"
    open fun errBadKey(provider: String) = "Invalid $provider API key (401). Check the key in settings."
    open fun errRateLimit(provider: String) = "Rate limit reached or no credit left on your $provider account (429)."
    open val errModelNotFound = "Model not found (404). Check the model name in settings."
    open fun errServer(provider: String, code: Int, msg: String) = "$provider error ($code): $msg"
    open fun errNoConnection(provider: String, msg: String) = "No connection to $provider: $msg"
    open val errConnectionLost = "Connection lost"
    open val errEmpty = "The model returned an empty answer"
    open val errTooLong = "The answer was too long and got cut off. Try a shorter phrase."
    open val errRefused = "The model declined to answer this request."
    open val errBadFormat = "The model returned an answer in an unexpected format. Try again."

    companion object {
        fun of(code: String?): Strings = when (code) {
            "ru" -> Ru
            "uk" -> Uk
            "es" -> Es
            "de" -> De
            "fr" -> Fr
            "pt" -> Pt
            "it" -> It
            else -> En
        }
    }
}

object En : Strings()

val LocalStrings = staticCompositionLocalOf<Strings> { En }
