package com.sunlitlabs.rokidassistant.glasses

import android.content.Context

/**
 * Single place that decides which [GlassesBridge] the rest of the app gets. Defaults to
 * [MockGlassesBridge] until the RV101 has actually been through the checklist in
 * docs/HARDWARE_ARRIVAL_CHECKLIST.md -- flip [useRealGlasses] once that's done.
 */
object GlassesBridgeProvider {

    /** Flip to true once real hardware has been validated end-to-end. */
    private const val useRealGlasses = false

    @Volatile
    private var instance: GlassesBridge? = null

    fun get(context: Context): GlassesBridge =
        instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

    private fun create(context: Context): GlassesBridge =
        if (useRealGlasses) RokidGlassesBridge(context) else MockGlassesBridge()
}
