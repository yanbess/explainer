package com.explainer.app

import android.app.Application
import android.content.Context
import com.explainer.app.data.AiClient
import com.explainer.app.data.HistoryRepository
import com.explainer.app.data.SettingsStore
import com.explainer.app.i18n.Strings
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** App-wide objects: the full-screen window and the floating window share history and settings. */
class ExplainerApp : Application() {

    lateinit var settings: SettingsStore
        private set
    lateinit var history: HistoryRepository
        private set
    val client = AiClient()

    /** Interface texts in the current interface language. */
    val strings: Strings get() = Strings.of(settings.uiLang)

    private val scope = MainScope()

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        history = HistoryRepository(this)
        scope.launch { history.load() }
    }

    companion object {
        fun get(context: Context): ExplainerApp = context.applicationContext as ExplainerApp
    }
}
