package com.explainer.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Settings. API keys are stored encrypted (Android Keystore) on the device only. */
@Suppress("DEPRECATION")
class SettingsStore(private val context: Context) {

    private val prefs: SharedPreferences = open()

    private fun open(): SharedPreferences = try {
        create()
    } catch (e: Exception) {
        // Broken key store — reset and create again.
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

    // Values are cached in memory: no need to decrypt on every read.

    /** The first-launch wizard has been completed. */
    var onboarded: Boolean = prefs.getBoolean("onboarded", false)
        set(value) {
            field = value
            prefs.edit { putBoolean("onboarded", value) }
        }

    var uiLang: String = prefs.getString("ui_lang", null) ?: Languages.defaultUi()
        set(value) {
            field = value
            prefs.edit { putString("ui_lang", value) }
        }

    /** Language to learn selected in the top bar (also the default one). */
    var learnLang: String = prefs.getString("last_lang", null) ?: Languages.defaultLearn(uiLang)
        set(value) {
            field = value
            prefs.edit { putString("last_lang", value) }
        }

    var provider: Provider = Provider.byId(prefs.getString("provider", null))
        set(value) {
            field = value
            prefs.edit { putString("provider", value.id) }
        }

    fun apiKey(p: Provider): String =
        prefs.getString("key_${p.id}", null)
            // the first version had only OpenAI and stored its key as "api_key"
            ?: if (p == Provider.OPENAI) prefs.getString("api_key", "") ?: "" else ""

    fun model(p: Provider): String =
        prefs.getString("model_${p.id}", null)?.ifBlank { null }
            ?: (if (p == Provider.OPENAI) prefs.getString("model", null)?.ifBlank { null } else null)
            ?: p.defaultModel

    fun setProviderConfig(p: Provider, key: String, model: String) {
        prefs.edit {
            putString("key_${p.id}", key.trim())
            putString("model_${p.id}", model.trim().ifBlank { p.defaultModel })
        }
        provider = p
    }

    val config: AiConfig get() = AiConfig(provider, apiKey(provider), model(provider))

    companion object {
        private const val FILE = "explainer_secure_prefs"
    }
}
