package com.explainer.app

import android.app.Application
import com.explainer.app.data.HistoryRepository
import com.explainer.app.data.OpenAiClient
import com.explainer.app.data.SettingsStore
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** Общие для всего приложения объекты: основное окно и плавающая панель используют одну историю и настройки. */
class ExplainerApp : Application() {

    lateinit var settings: SettingsStore
        private set
    lateinit var history: HistoryRepository
        private set
    val client = OpenAiClient()

    private val scope = MainScope()

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        history = HistoryRepository(this)
        scope.launch { history.load() }
    }
}
