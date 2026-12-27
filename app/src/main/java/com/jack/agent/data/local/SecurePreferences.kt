package com.jack.agent.data.local

import android.content.Context
import android.content.SharedPreferences
import com.jack.agent.BuildConfig

/**
 * Local app configuration store.
 * Never store GEMINI_API_KEY, passwords, or banking secrets here.
 * For production auth tokens, wrap with Android Keystore AES-GCM encryption.
 */
class SecurePreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("jack_config", Context.MODE_PRIVATE)

    fun getBackendUrl(): String {
        val raw = prefs.getString(KEY_BACKEND_URL, BuildConfig.DEFAULT_BACKEND_URL).orEmpty().trim()
        return raw.trimEnd('/')
    }

    fun setBackendUrl(url: String): Boolean {
        val trimmed = url.trim().trimEnd('/')
        if (!trimmed.startsWith("https://")) return false
        prefs.edit().putString(KEY_BACKEND_URL, trimmed).apply()
        return true
    }

    fun getLanguageCode(): String = prefs.getString(KEY_LANGUAGE, "en") ?: "en"

    fun setLanguageCode(code: String) {
        val safe = if (code == "sw") "sw" else "en"
        prefs.edit().putString(KEY_LANGUAGE, safe).apply()
    }

    companion object {
        private const val KEY_BACKEND_URL = "backend_url"
        private const val KEY_LANGUAGE = "language_code"
    }
}
