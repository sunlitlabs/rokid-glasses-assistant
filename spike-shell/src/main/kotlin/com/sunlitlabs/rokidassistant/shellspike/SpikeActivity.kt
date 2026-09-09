package com.sunlitlabs.rokidassistant.shellspike

import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView

/**
 * Throwaway probe answering docs/SHELL_SPIKE_CHECKLIST.md questions 2 (HOME registration
 * -- see the manifest's intent-filters) and 4 (does a real on-glasses app receive raw
 * input events). No adb/logcat access is assumed on the two-machine dev setup this
 * project uses, so every event is drawn directly on screen, not just logged.
 */
class SpikeActivity : Activity() {

    private lateinit var log: TextView
    private lateinit var scroll: ScrollView
    private val lines = ArrayDeque<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        log = TextView(this).apply {
            setTextColor(Color.GREEN)
            setBackgroundColor(Color.BLACK)
            textSize = 14f
            setPadding(24, 24, 24, 24)
        }
        scroll = ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(log, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        setContentView(scroll)

        append("SPIKE SHELL")
        append("Build.MODEL=${Build.MODEL}")
        append("Build.VERSION.SDK_INT=${Build.VERSION.SDK_INT}")
        append("onCreate")
    }

    override fun onStart() { super.onStart(); append("onStart") }
    override fun onResume() { super.onResume(); append("onResume") }
    override fun onPause() { super.onPause(); append("onPause") }
    override fun onStop() { super.onStop(); append("onStop") }
    override fun onDestroy() { super.onDestroy(); append("onDestroy") }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        append("KEY code=${event.keyCode} action=${event.action}")
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        append("TOUCH action=${event.action} x=${event.x.toInt()} y=${event.y.toInt()}")
        return super.dispatchTouchEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        append("GENERIC_MOTION action=${event.action} x=${event.x.toInt()} y=${event.y.toInt()}")
        return super.dispatchGenericMotionEvent(event)
    }

    private fun append(line: String) {
        Log.d("SpikeShell", line)
        lines.addLast(line)
        while (lines.size > 40) lines.removeFirst()
        log.text = lines.joinToString("\n")
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }
}
