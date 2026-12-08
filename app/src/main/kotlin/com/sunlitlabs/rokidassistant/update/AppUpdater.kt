package com.sunlitlabs.rokidassistant.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.sunlitlabs.rokidassistant.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Self-update from this repo's public GitHub Releases. Android always asks the user to
 * confirm the install, and refuses an APK not signed with the installed app's key.
 * Debug builds are signed differently and have another application id, so they never
 * offer an update.
 */
class AppUpdater(private val context: Context) {

    /** The newer release, or null if up to date (or this is a debug build). */
    suspend fun check(): Release? {
        if (BuildConfig.DEBUG) return null
        return withContext(Dispatchers.IO) {
            val body = open(LATEST_URL).inputStream.bufferedReader().use { it.readText() }
            parseRelease(body)?.takeIf { isNewer(it.version, BuildConfig.VERSION_NAME) }
        }
    }

    suspend fun download(release: Release, onPercent: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        File(dir, "update.apk").also { file ->
            val connection = open(release.apkUrl)
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    var shown = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        val percent = if (total > 0) (done * 100 / total).toInt() else 0
                        if (percent != shown) {
                            shown = percent
                            onPercent(percent)
                        }
                    }
                }
                // A dropped connection must not hand Android half an APK.
                check(total <= 0 || file.length() == total) { "The download was cut short" }
            }
        }
    }

    /**
     * Opens Android's installer. The first time, this instead opens the setting that
     * allows this app to install updates, and returns false so the user can retry.
     */
    fun install(apk: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
        return true
    }

    private fun open(url: String): HttpURLConnection {
        require(url.startsWith("https://")) { "Refusing a non-HTTPS download" }
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("User-Agent", "rokid-glasses-assistant")
        check(connection.responseCode == HttpURLConnection.HTTP_OK) {
            "GitHub answered ${connection.responseCode}"
        }
        return connection
    }

    private companion object {
        const val LATEST_URL =
            "https://api.github.com/repos/sunlitlabs/rokid-glasses-assistant/releases/latest"
        const val TIMEOUT_MS = 15_000
    }
}
