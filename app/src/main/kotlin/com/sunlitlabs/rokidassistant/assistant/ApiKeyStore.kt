package com.sunlitlabs.rokidassistant.assistant

import android.content.Context

/**
 * The user's own Anthropic API key and bridge settings, in app-private storage. None are
 * built into the APK (releases are public), and the manifest disables backup so they
 * stay on the phone.
 */
class ApiKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences("assistant", Context.MODE_PRIVATE)

    var apiKey: String
        get() = prefs.getString(KEY, "").orEmpty()
        set(value) = prefs.edit().putString(KEY, value.trim()).apply()

    var bridgeUrl: String
        get() = prefs.getString(BRIDGE_URL, "").orEmpty()
        set(value) = prefs.edit().putString(BRIDGE_URL, value.trim()).apply()

    var bridgeToken: String
        get() = prefs.getString(BRIDGE_TOKEN, "").orEmpty()
        set(value) = prefs.edit().putString(BRIDGE_TOKEN, value.trim()).apply()

    private companion object {
        const val BRIDGE_URL = "bridge_url"
        const val BRIDGE_TOKEN = "bridge_token"
        const val KEY = "anthropic_api_key"
    }
}
