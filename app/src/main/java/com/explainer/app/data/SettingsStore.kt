package com.explainer.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Настройки. API-ключ хранится зашифрованным (Android Keystore) только на устройстве. */
@Suppress("DEPRECATION")
class SettingsStore(private val context: Context) {

    private val prefs: SharedPreferences = open()

    private fun open(): SharedPreferences = try {
        create()
    } catch (e: Exception) {
        // Повреждённое хранилище ключей — сбрасываем и создаём заново.
        context.deleteSharedPreferences(FILE)
        create()
    }

    private fun create(): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    // Значения кэшируются в памяти: расшифровка при каждом чтении не нужна.
    var apiKey: String = prefs.getString("api_key", "") ?: ""
        set(value) {
            field = value.trim()
            prefs.edit { putString("api_key", field) }
        }

    var model: String = prefs.getString("model", DEFAULT_MODEL)?.ifBlank { DEFAULT_MODEL } ?: DEFAULT_MODEL
        set(value) {
            field = value.trim().ifBlank { DEFAULT_MODEL }
            prefs.edit { putString("model", field) }
        }

    var lastLang: String = prefs.getString("last_lang", "es") ?: "es"
        set(value) {
            field = value
            prefs.edit { putString("last_lang", value) }
        }

    companion object {
        private const val FILE = "explainer_secure_prefs"
        const val DEFAULT_MODEL = "gpt-4o-mini"
    }
}
