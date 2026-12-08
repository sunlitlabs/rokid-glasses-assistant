package com.sunlitlabs.glint.glasses

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.sunlitlabs.glint.BuildConfig
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import com.rokid.cxr.Caps
import com.rokid.cxr.link.CXRLink
import com.rokid.cxr.link.callbacks.ICXRLinkCbk
import com.rokid.cxr.link.callbacks.ICustomCmdCbk
import com.rokid.cxr.link.callbacks.IGlassAppCbk
import com.rokid.cxr.link.utils.CxrDefs
import com.rokid.cxr.link.utils.GlassInfo
import java.io.File
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Whether our glasses app is running and reachable. */
enum class LinkState(val label: String) {
    DISCONNECTED("Not connected"),
    CONNECTING("Connecting…"),
    CONNECTED("Connected"),
}

/** Progress of installing the glasses app, for showing next to the button. */
data class GlassesUpdate(val message: String, val running: Boolean = false)

/** The app file travels over a direct Wi-Fi link, so installing needs the radio on. */
private const val NEEDS_WIFI = "Turn on your phone's Wi-Fi to install the glasses app. It doesn't need to join a network."

/**
 * The link to our glasses app (the `:glasses-app` module): authorizes, installs and
 * launches it, exchanges messages, and logs what the glasses tell the phone.
 *
 * Uses the lower-level [CXRLink] rather than `CxrSession`. The session wrapper starts
 * installing as soon as the Hi Rokid service binds, and fails if the glasses' Bluetooth
 * link isn't up yet. Waiting for both is what the community installers do
 * (github.com/Anezium/RokidBrew). See docs/SHELL_SPIKE_CHECKLIST.md.
 */
class GlassesLink(
    private val context: Context,
    private val bridge: GlassesBridge,
    private val token: () -> String?,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var link: CXRLink? = null
    private var serviceUp = false
    private var glassesUp = false
    private var started = false
    private var appAnswered = false
    private var installing = false
    private var appGone = false
    private var timeout: Job? = null
    private var updateJob: Job? = null
    private val prefs = context.getSharedPreferences("glasses", Context.MODE_PRIVATE)

    private val _log = MutableStateFlow(emptyList<String>())

    /** Newest first. */
    val log = _log.asStateFlow()

    private val _problem = MutableStateFlow<String?>(null)

    /** Why the last connection attempt failed, in words for the screen. */
    val problem = _problem.asStateFlow()

    private val _state = MutableStateFlow(LinkState.DISCONNECTED)
    val state = _state.asStateFlow()

    private val _update = MutableStateFlow<GlassesUpdate?>(null)

    /** The last or current glasses app update; null if none was tried. */
    val update = _update.asStateFlow()

    fun note(line: String) {
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
        _log.update { (listOf("$time  $line") + it).take(80) }
    }

    /** Authorizes if needed, then installs (first time) and launches the glasses app. */
    fun connect(activity: Activity, blockGlint: Boolean) {
        if (_state.value != LinkState.DISCONNECTED) return
        _problem.value = null
        _state.value = LinkState.CONNECTING
        ContextCompat.startForegroundService(context, Intent(context, LinkService::class.java))
        scope.launch {
            try {
                if (token() == null) {
                    note("Authorizing…")
                    bridge.authorize(activity).getOrThrow()
                }
                val authToken = checkNotNull(token()) { "No authorization token" }
                val apk = withContext(Dispatchers.IO) {
                    File(context.filesDir, APK_ASSET).also { out ->
                        context.assets.open(APK_ASSET).use { input ->
                            out.outputStream().use { input.copyTo(it) }
                        }
                    }
                }
                open(authToken, apk.absolutePath, blockGlint)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail("Could not connect: ${e.message}")
            }
        }
    }

    private fun open(authToken: String, apkPath: String, block: Boolean) {
        release()
        val newLink = CXRLink(context.applicationContext)
        link = newLink
        val app = appCallback(newLink, apkPath, block)

        fun proceed() {
            if (started || !serviceUp || !glassesUp) return
            started = true
            newLink.setInterruptAiWake(block)
            // As the home app it is usually running already, so ask it first. Hi Rokid's
            // "is it installed?" has gone unanswered, or said no, while it was running.
            note("Looking for the running glasses app…")
            limit(30, "No answer from the glasses.")
            newLink.sendCustomCmd(TO_GLASSES, Caps().apply { write("status") })
            scope.launch {
                delay(3_000)
                if (link !== newLink || _state.value == LinkState.CONNECTED) return@launch
                if (hasInstalled()) {
                    limit(30, "No answer when launching the glasses app.")
                    newLink.appStart(GLASSES_ACTIVITY, block, app)
                } else {
                    note("Checking for the glasses app…")
                    limit(30, "No answer when checking for the glasses app.")
                    newLink.appIsInstalled(app)
                }
            }
        }

        newLink.setCXRLinkCbk(object : ICXRLinkCbk {
            override fun onCXRLConnected(isConnected: Boolean) = onMain(newLink) {
                serviceUp = isConnected
                note("Hi Rokid service: ${upOrDown(isConnected)}")
                // Sleeping glasses may not report in. Poking the app to launch may wake
                // them; the normal sequence still runs when they report.
                if (isConnected) scope.launch {
                    delay(5_000)
                    if (link === newLink && !started) {
                        note("No word from the glasses; trying to wake them…")
                        newLink.appStart(GLASSES_ACTIVITY, block, ignoreResults)
                    }
                }
                proceed()
            }

            override fun onGlassBtConnected(isConnected: Boolean) = onMain(newLink) {
                glassesUp = isConnected
                note("Glasses Bluetooth: ${upOrDown(isConnected)}")
                proceed()
            }

            override fun onGlassDeviceInfo(deviceInfo: GlassInfo) = Unit
            override fun onGlassWearingStatus(wearing: Boolean) = onMain(newLink) { note("wearing=$wearing") }
            override fun onGlassAiAssistStart() = onMain(newLink) { note("event: ASSISTANT WOKE") }
            override fun onGlassAiAssistStop() = onMain(newLink) { note("event: assistant stopped") }
            override fun onGlassAiInterrupt(interruptWake: Boolean) =
                onMain(newLink) { note("event: assistant interrupted=$interruptWake") }
            override fun onGlassLauncherResume() = onMain(newLink) { note("event: Rokid launcher in front") }
        })
        newLink.setCXRCustomCmdCbk(object : ICustomCmdCbk {
            override fun onCustomCmdResult(key: String, payload: ByteArray) = onMain(newLink) {
                val text = runCatching { Caps.fromBytes(payload).at(0).string }
                    .getOrElse { "${payload.size} unreadable bytes" }
                // Hi Rokid's proxy chatter would push everything else out of the log.
                if (key != "Proxy") note("glasses [$key] $text")
                if (key == TO_PHONE) {
                    appAnswered = true
                    // The glasses app says this itself when something covers or stops it.
                    appGone = text == "app no longer in front"
                    if (!installing && _state.value == LinkState.CONNECTING) connected()
                }
            }
        })
        newLink.setCXRGlassAppCbk(app)

        val session = CxrDefs.CXRSession(CxrDefs.CXRSessionType.CUSTOMAPP, GLASSES_PACKAGE)
        if (!newLink.configCXRSession(session)) return fail("The SDK rejected the session setup.")
        note("Waiting for Hi Rokid and the glasses…")
        limit(30, "Gave up waiting for the glasses. Are they awake and shown as connected in Hi Rokid?")
        if (!newLink.connect(authToken)) fail("Could not reach the Hi Rokid app.")
    }

    private fun appCallback(owner: CXRLink, apkPath: String, block: Boolean) = object : IGlassAppCbk {
        private var wasInstalled = false

        override fun onQueryAppResult(installed: Boolean) = onMain(owner) onMain@{
            // This can answer long after the running app has already connected us.
            if (_state.value == LinkState.CONNECTED) return@onMain
            wasInstalled = installed || appAnswered
            if (!wifiOn()) {
                if (wasInstalled) {
                    note("Phone Wi-Fi is off, so not updating. Opening the copy already there.")
                    return@onMain launchApp()
                }
                installing = true
                limit(WIFI_WAIT_SECONDS + 10, NEEDS_WIFI)
                scope.launch {
                    val on = awaitWifi()
                    if (link !== owner) return@launch
                    if (on) install() else fail(NEEDS_WIFI)
                }
                return@onMain
            }
            install()
        }

        private fun install() {
            note(if (wasInstalled) "Updating the glasses app…" else "Installing the glasses app…")
            installing = true
            limit(120, "No answer while installing the glasses app.")
            owner.appUploadAndInstall(apkPath, this)
        }

        override fun onInstallAppResult(success: Boolean) = onMain(owner) {
            installing = false
            val failure = "The glasses app failed to install. Phone Wi-Fi is ${if (wifiOn()) "on" else "OFF"}."
            if (success) {
                prefs.edit().putInt(INSTALLED_BUILD, BuildConfig.VERSION_CODE).apply()
                note("Installed.")
                launchApp()
            } else if (wasInstalled) {
                // Don't retry on every connect; Setup offers the update.
                if (!hasInstalled()) prefs.edit().putInt(INSTALLED_BUILD, OTHER_BUILD).apply()
                note("$failure Opening the copy already there.")
                launchApp()
            } else {
                fail(failure)
            }
        }

        private fun launchApp() {
            limit(30, "No answer when launching the glasses app.")
            owner.appStart(GLASSES_ACTIVITY, block, this)
        }

        override fun onOpenAppResult(success: Boolean) = onMain(owner) {
            if (success) {
                connected()
            } else {
                // Perhaps it was uninstalled: check and install again next time.
                if (!appAnswered) prefs.edit().remove(INSTALLED_BUILD).apply()
                giveUp("The glasses app would not open.")
            }
        }

        override fun onGlassAppResume(resumed: Boolean) = onMain(owner) {
            if (resumed) connected() else note("event: glasses app left")
        }

        override fun onStopAppResult(success: Boolean) = Unit
        override fun onUnInstallAppResult(success: Boolean) = Unit
    }

    /** SDK callbacks arrive on other threads, possibly after the link was dropped. */
    private fun onMain(owner: CXRLink, block: () -> Unit) {
        scope.launch { if (link === owner) block() }
    }

    private fun wifiOn() = context.getSystemService(WifiManager::class.java).isWifiEnabled

    /**
     * The glasses app travels over a direct Wi-Fi link. Apps may not switch Wi-Fi on, so
     * this shows the system's switch and waits for it. False if it stays off.
     */
    private suspend fun awaitWifi(): Boolean {
        if (wifiOn()) return true
        note(NEEDS_WIFI)
        val panel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Settings.Panel.ACTION_WIFI
        } else {
            Settings.ACTION_WIFI_SETTINGS
        }
        runCatching { context.startActivity(Intent(panel).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        repeat(WIFI_WAIT_SECONDS) {
            delay(1_000)
            if (wifiOn()) {
                note("Wi-Fi is on.")
                delay(2_000) // let the radio finish starting
                return true
            }
        }
        return false
    }

    private fun upOrDown(up: Boolean) = if (up) "connected" else "not connected"

    private val ignoreResults = object : IGlassAppCbk {
        override fun onInstallAppResult(success: Boolean) = Unit
        override fun onUnInstallAppResult(success: Boolean) = Unit
        override fun onOpenAppResult(success: Boolean) = Unit
        override fun onStopAppResult(success: Boolean) = Unit
        override fun onGlassAppResume(resumed: Boolean) = Unit
        override fun onQueryAppResult(installed: Boolean) = Unit
    }

    private fun connected() {
        timeout?.cancel()
        if (_state.value != LinkState.CONNECTED) {
            _state.value = LinkState.CONNECTED
            note("connected")
        }
    }

    private fun limit(seconds: Int, message: String) {
        timeout?.cancel()
        timeout = scope.launch {
            delay(seconds * 1_000L)
            giveUp(message)
        }
    }

    /** Whether this phone has put the glasses app on the glasses before. */
    private fun hasInstalled() = prefs.getInt(INSTALLED_BUILD, 0) > 0

    /** Whether it was this version of the phone app that did. */
    fun isCurrent() = prefs.getInt(INSTALLED_BUILD, 0) == BuildConfig.VERSION_CODE

    /** A step went wrong; if the glasses app has been talking to us, that is still a link. */
    private fun giveUp(message: String) {
        if (appAnswered) {
            note("$message The glasses app is answering, so carrying on.")
            connected()
        } else {
            fail(message)
        }
    }

    private fun fail(message: String) {
        _problem.value = message
        note(message)
        context.stopService(Intent(context, LinkService::class.java))
        // Last: this can be running inside the timeout job that release() cancels.
        release()
        _state.value = LinkState.DISCONNECTED
    }

    private fun release() {
        timeout?.cancel()
        timeout = null
        val old = link
        link = null
        serviceUp = false
        glassesUp = false
        started = false
        appAnswered = false
        installing = false
        appGone = false
        updateJob?.cancel()
        updateJob = null
        if (_update.value?.running == true) finishUpdate("Update interrupted: the connection was closed.")
        runCatching { old?.disconnect() }
    }

    fun disconnect() {
        release()
        _state.value = LinkState.DISCONNECTED
        context.stopService(Intent(context, LinkService::class.java))
        note("disconnected")
    }

    /**
     * Installs this phone app's copy of the glasses app over the running one. Kept apart
     * from connecting: it is slow, and its failure must not cost the link.
     *
     * [removeFirst] uninstalls the old copy before sending the new one, for when installing
     * over it fails. That also drops the glasses app's own settings and permissions.
     */
    fun updateGlassesApp(removeFirst: Boolean = false) {
        val active = link
        if (active == null || _state.value != LinkState.CONNECTED) return finishUpdate("Connect first.")
        if (installing) return
        installing = true
        // Counts up, so a slow install doesn't look like a dead button.
        updateJob = scope.launch {
            _update.value = GlassesUpdate(if (wifiOn()) "Starting…" else NEEDS_WIFI, running = true)
            if (!awaitWifi()) {
                installing = false
                return@launch finishUpdate(NEEDS_WIFI)
            }
            if (removeFirst) {
                note("Removing the old glasses app…")
                remove(active)
            } else {
                note("Updating the glasses app…")
                upload(active)
            }
            if (!installing) return@launch // it could not start
            for (second in 0 until UPDATE_LIMIT_SECONDS) {
                _update.value = GlassesUpdate("Sending to the glasses… ${second}s (can take 2 minutes)", running = true)
                delay(1_000)
            }
            installing = false
            finishUpdate("No answer after 2 minutes. Wake the glasses and try again.")
        }
    }

    private fun remove(active: CXRLink) {
        val accepted = runCatching {
            active.appUninstall(
                object : IGlassAppCbk by ignoreResults {
                    override fun onUnInstallAppResult(success: Boolean) = onMain(active) {
                        // A late answer, after we stopped waiting, must not start an install.
                        if (!installing) return@onMain
                        if (success) {
                            prefs.edit().remove(INSTALLED_BUILD).apply()
                            note("Removed. Installing the new copy…")
                            upload(active, removed = true)
                        } else {
                            updateJob?.cancel()
                            installing = false
                            finishUpdate("The glasses would not remove the old copy.")
                            relaunch(active)
                        }
                    }
                },
            )
        }
        accepted.onFailure {
            updateJob?.cancel()
            installing = false
            finishUpdate("Could not remove the old copy: ${it.message}")
        }
    }

    private fun upload(active: CXRLink, removed: Boolean = false) {
        val accepted = runCatching {
            active.appUploadAndInstall(
                File(context.filesDir, APK_ASSET).absolutePath,
                object : IGlassAppCbk by ignoreResults {
                    override fun onInstallAppResult(success: Boolean) = onMain(active) {
                        updateJob?.cancel()
                        installing = false
                        if (success) {
                            prefs.edit().putInt(INSTALLED_BUILD, BuildConfig.VERSION_CODE).apply()
                            finishUpdate("Updated to ${BuildConfig.VERSION_NAME}.")
                        } else if (removed) {
                            finishUpdate("Removed the old copy, but installing failed. Tap Connect to try again.")
                            // Nothing left to talk to; connecting installs it afresh.
                            return@onMain disconnect()
                        } else {
                            finishUpdate("The glasses reported that the install failed.")
                        }
                        // Installing stops the app either way, so bring it back.
                        relaunch(active)
                    }
                },
            )
        }
        accepted.onFailure {
            updateJob?.cancel()
            installing = false
            finishUpdate("Could not start the update: ${it.message}")
        }
    }

    private fun finishUpdate(message: String) {
        _update.value = GlassesUpdate(message)
        note(message)
    }

    fun clearLog() {
        _log.value = emptyList()
    }

    fun send(text: String) {
        val active = link
        if (active == null || _state.value != LinkState.CONNECTED) return note("Not connected, not sent: $text")
        if (!appGone) return deliver(active, text)
        // A stopped or covered app can't act on a command, so bring it forward first.
        note("Reopening the glasses app…")
        relaunch(active)
        scope.launch {
            delay(2_000)
            if (link === active) deliver(active, text)
        }
    }

    private fun relaunch(active: CXRLink) {
        appGone = false
        active.appStart(GLASSES_ACTIVITY, false, ignoreResults)
    }

    private fun deliver(active: CXRLink, text: String) {
        val result = active.sendCustomCmd(TO_GLASSES, Caps().apply { write(text) })
        note("sent: $text (result $result)")
    }

    private companion object {
        const val UPDATE_LIMIT_SECONDS = 120
        const val WIFI_WAIT_SECONDS = 60

        /** Installed, but not by this version of the phone app. */
        const val OTHER_BUILD = 1
        const val APK_ASSET = "glasses-app-debug.apk"
        const val GLASSES_PACKAGE = "com.sunlitlabs.glint.lens"
        const val INSTALLED_BUILD = "installed_build"
        const val GLASSES_ACTIVITY = "com.sunlitlabs.glint.lens.GlassesActivity"

        // Must match PhoneLink in the glasses app.
        const val TO_GLASSES = "glint_to_glasses"
        const val TO_PHONE = "glint_to_phone"
    }
}
