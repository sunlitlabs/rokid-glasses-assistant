package com.sunlitlabs.glint.lens

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.rokid.cxr.CXRServiceBridge
import com.rokid.cxr.Caps

/**
 * One bridge to the phone for the whole process (subscriptions cannot be removed).
 * Channel names and the one-string payload must match GlassesLink in the phone app.
 */
object PhoneLink {
    private const val TO_GLASSES = "glint_to_glasses"
    private const val TO_PHONE = "glint_to_phone"

    private val main = Handler(Looper.getMainLooper())
    private var bridge: CXRServiceBridge? = null

    /** Set by the activity while it exists. Both are called on the main thread. */
    var onCommand: (String) -> Unit = {}
    var onLine: (String) -> Unit = {}

    fun start(activity: GlassesActivity) {
        if (bridge != null) return
        bridge = CXRServiceBridge(activity.applicationContext).also {
            val code = it.subscribe(
                TO_GLASSES,
                CXRServiceBridge.MsgCallback { _, caps, _ ->
                    val text = runCatching { caps.at(0).string }.getOrElse { e -> "unreadable: $e" }
                    main.post { onCommand(text) }
                },
            )
            show("subscribe result=$code")
        }
    }

    /** Shows a line on the glasses and reports it to the phone. */
    fun report(line: String) {
        show(line)
        val code = runCatching { bridge?.sendMessage(TO_PHONE, Caps().apply { write(line) }) }
            .getOrElse { Log.w("GlintGlasses", it); null }
        if (code != 0) show("(not sent to phone: $code)")
    }

    private fun show(line: String) {
        Log.d("GlintGlasses", line)
        main.post { onLine(line) }
    }
}
