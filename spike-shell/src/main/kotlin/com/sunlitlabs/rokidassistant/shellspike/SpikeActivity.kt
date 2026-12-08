package com.sunlitlabs.rokidassistant.shellspike

import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.TextView

/**
 * Probe for docs/SHELL_SPIKE_CHECKLIST.md: input, talking to the phone, and whether this
 * can be the home app. There is no adb access, so everything is drawn on screen and sent
 * to the phone. The phone drives the home-app tests with the commands below.
 */
class SpikeActivity : Activity() {

    private lateinit var log: TextView
    private val lines = ArrayDeque<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTurnScreenOn(true)
        setShowWhenLocked(true)
        wake()

        // Only the top two thirds: the bottom of the lens is hard to read.
        log = TextView(this).apply {
            setTextColor(Color.GREEN)
            textSize = 16f
            setPadding(24, 24, 24, 0)
        }
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(log, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, resources.displayMetrics.heightPixels * 2 / 3))
        }
        setContentView(root)
        append("ASSISTANT, Android ${Build.VERSION.SDK_INT}")

        PhoneLink.onLine = ::append
        PhoneLink.onCommand = ::run
        PhoneLink.start(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        wake()
    }

    /**
     * Lights the display briefly. The deprecated lock is still what works on these
     * glasses (as in github.com/Anezium/Rokid-Nexus).
     */
    @Suppress("DEPRECATION")
    private fun wake() {
        getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "assistant:wake")
            .acquire(3_000)
    }

    override fun onResume() {
        super.onResume()
        PhoneLink.report("shell in front; ${homeStatus()}")
    }

    override fun onPause() {
        super.onPause()
        PhoneLink.report("shell no longer in front")
    }

    override fun onDestroy() {
        PhoneLink.onLine = {}
        PhoneLink.onCommand = {}
        super.onDestroy()
    }

    private fun run(command: String) {
        wake()
        if (command.startsWith("say:")) return show(command.removePrefix("say:"))
        append("phone: $command")
        when (command) {
            "status" -> PhoneLink.report(homeStatus())
            "home_settings" -> open(Intent(Settings.ACTION_HOME_SETTINGS))
            "home_role" -> requestHomeRole()
            "device_info" -> open(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
            "developer_options" -> open(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            "key_watcher" -> open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            "other_home" -> openOtherHome()
            else -> PhoneLink.report("got \"$command\"")
        }
    }

    private fun homeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    private fun homeStatus(): String {
        val current = packageManager.resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY)
        val all = packageManager.queryIntentActivities(homeIntent(), 0).map { it.activityInfo.packageName }
        return "default home=${current?.activityInfo?.packageName}; home apps=$all"
    }

    private fun requestHomeRole() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return PhoneLink.report("no role manager")
        val roles = getSystemService(RoleManager::class.java)
        when {
            !roles.isRoleAvailable(RoleManager.ROLE_HOME) -> PhoneLink.report("home role not available")
            roles.isRoleHeld(RoleManager.ROLE_HOME) -> PhoneLink.report("already the home app")
            else -> runCatching {
                startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), HOME_ROLE)
            }.onFailure { PhoneLink.report("home role request failed: $it") }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == HOME_ROLE) {
            PhoneLink.report("home role ${if (resultCode == RESULT_OK) "granted" else "refused"}")
        }
    }

    /** The way back to Rokid's launcher if this has become the home app. */
    private fun openOtherHome() {
        val other = packageManager.queryIntentActivities(homeIntent(), 0)
            .map { it.activityInfo }
            .firstOrNull { !it.packageName.startsWith("com.sunlitlabs.") && it.name != "com.android.settings.FallbackHome" }
            ?: return PhoneLink.report("no other home app found")
        open(homeIntent().setClassName(other.packageName, other.name))
    }

    private fun open(intent: Intent) {
        runCatching { startActivity(intent) }
            .onSuccess { PhoneLink.report("opened ${intent.action}") }
            .onFailure { PhoneLink.report("could not open ${intent.action}: ${it.javaClass.simpleName}") }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            PhoneLink.report("APP key=${KeyEvent.keyCodeToString(event.keyCode)}")
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) PhoneLink.report("APP touch")
        return super.dispatchTouchEvent(event)
    }

    /** An answer from Claude: replaces the log so it reads from the top. */
    private fun show(text: String) {
        lines.clear()
        append(text)
    }

    private fun append(line: String) {
        lines.addFirst(line)
        while (lines.size > 12) lines.removeLast()
        log.text = lines.joinToString("\n")
    }

    private companion object {
        const val HOME_ROLE = 1
    }
}
