package com.sunlitlabs.rokidassistant.shellspike

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Tests whether an accessibility service sees keys the system normally takes, such as
 * the capture button. Only the standard camera key is swallowed, to see whether that
 * stops the built-in camera.
 */
class KeyWatchService : AccessibilityService() {
    override fun onServiceConnected() = PhoneLink.report("key watcher ON")

    override fun onKeyEvent(event: KeyEvent): Boolean {
        PhoneLink.report("WATCHER key=${KeyEvent.keyCodeToString(event.keyCode)} action=${event.action}")
        return event.keyCode == KeyEvent.KEYCODE_CAMERA
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit
}
