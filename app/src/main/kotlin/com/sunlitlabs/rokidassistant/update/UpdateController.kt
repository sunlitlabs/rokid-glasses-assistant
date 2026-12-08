package com.sunlitlabs.rokidassistant.update

import android.content.Context
import com.sunlitlabs.rokidassistant.BuildConfig
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UpdateState(
    /** When GitHub last answered, in epoch milliseconds; 0 if it never has. */
    val lastChecked: Long = 0,
    val automatic: Boolean = true,
    val available: Release? = null,
    val checking: Boolean = false,
    /** Percent downloaded; null when not downloading. */
    val downloading: Int? = null,
    /** The outcome of the last action, when there is something to say. */
    val message: String? = null,
) {
    val busy get() = checking || downloading != null
}

/** How often an open app looks again by itself. GitHub limits anonymous requests. */
const val CHECK_EVERY_MS = 10 * 60_000L

/** [lastAttempt] is 0 after a fresh start, so opening the app always checks. */
fun checkIsDue(automatic: Boolean, lastAttempt: Long, now: Long): Boolean =
    automatic && (lastAttempt == 0L || now - lastAttempt >= CHECK_EVERY_MS)

/**
 * Update checks and downloads, held by the application so they carry on while the user
 * moves around the app.
 */
class UpdateController(context: Context) {

    private val updater = AppUpdater(context)
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastAttempt = 0L
    private var downloaded: Pair<String, File>? = null

    private val _state = MutableStateFlow(
        UpdateState(
            lastChecked = prefs.getLong(LAST_CHECKED, 0),
            automatic = prefs.getBoolean(AUTOMATIC, true),
        ),
    )
    val state = _state.asStateFlow()

    fun setAutomatic(automatic: Boolean) {
        prefs.edit().putBoolean(AUTOMATIC, automatic).apply()
        _state.update { it.copy(automatic = automatic) }
    }

    fun checkIfDue() {
        if (checkIsDue(_state.value.automatic, lastAttempt, System.currentTimeMillis())) check()
    }

    fun check() {
        if (_state.value.busy) return
        if (BuildConfig.DEBUG) {
            _state.update { it.copy(message = "Debug builds don't update themselves.") }
            return
        }
        lastAttempt = System.currentTimeMillis()
        _state.update { it.copy(checking = true, message = null) }
        scope.launch {
            try {
                val found = updater.check()
                val now = System.currentTimeMillis()
                prefs.edit().putLong(LAST_CHECKED, now).apply()
                _state.update {
                    it.copy(
                        lastChecked = now,
                        available = found,
                        checking = false,
                        message = if (found == null) "You have the latest version." else null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(checking = false, message = "Couldn't check: ${e.message}") }
            }
        }
    }

    /** Downloads the available release (once) and hands it to Android's installer. */
    fun install() {
        val release = _state.value.available ?: return
        if (_state.value.busy) return
        _state.update { it.copy(downloading = 0, message = null) }
        scope.launch {
            val message = try {
                val apk = downloaded?.takeIf { it.first == release.version && it.second.exists() }?.second
                    ?: updater.download(release) { percent -> _state.update { it.copy(downloading = percent) } }
                downloaded = release.version to apk
                if (updater.install(apk)) {
                    "Confirm the install in Android's window."
                } else {
                    "Allow installs from this app, come back, and tap Install again."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Download failed: ${e.message}"
            }
            _state.update { it.copy(downloading = null, message = message) }
        }
    }

    private companion object {
        const val LAST_CHECKED = "last_checked"
        const val AUTOMATIC = "automatic"
    }
}
