package com.sunlitlabs.rokidassistant.assistant

import android.content.Context

/**
 * The user's own Anthropic API key, in app-private storage. It is never built into the
 * APK (releases are public), and the manifest disables backup so it stays on the phone.
 */
class ApiKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences("assistant", Context.MODE_PRIVATE)

    var apiKey: String
        get() = prefs.getString(KEY, "").orEmpty()
        set(value) = prefs.edit().putString(KEY, value.trim()).apply()

    private companion object {
        const val KEY = "anthropic_api_key"
    }
}
