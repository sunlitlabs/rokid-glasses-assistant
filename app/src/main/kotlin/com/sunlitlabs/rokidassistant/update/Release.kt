package com.sunlitlabs.rokidassistant.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class Release(val version: String, val apkUrl: String)

@Serializable
private data class GithubRelease(
    @SerialName("tag_name") val tagName: String,
    val assets: List<GithubAsset> = emptyList(),
)

@Serializable
private data class GithubAsset(
    val name: String,
    @SerialName("browser_download_url") val url: String,
)

private val json = Json { ignoreUnknownKeys = true }

/** Reads GitHub's "latest release" response; null if it has no APK attached. */
fun parseRelease(body: String): Release? {
    val release = json.decodeFromString<GithubRelease>(body)
    val apk = release.assets.firstOrNull { it.name.endsWith(".apk") } ?: return null
    return Release(release.tagName.removePrefix("v"), apk.url)
}

/** Compares dotted numeric versions; anything that isn't one is never "newer". */
fun isNewer(candidate: String, installed: String): Boolean {
    fun parts(version: String): List<Int>? =
        version.split(".").map { it.toIntOrNull() ?: return null }
    val new = parts(candidate) ?: return false
    val old = parts(installed) ?: return false
    for (i in 0 until maxOf(new.size, old.size)) {
        val difference = new.getOrElse(i) { 0 }.compareTo(old.getOrElse(i) { 0 })
        if (difference != 0) return difference > 0
    }
    return false
}
