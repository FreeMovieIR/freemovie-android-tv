package ir.freemovie.tv.update

import ir.freemovie.tv.BuildConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    val browser_download_url: String = "",
)

@Serializable
private data class GitHubReleaseDto(
    val tag_name: String = "",
    val html_url: String = "",
    val body: String = "",
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val assets: List<GitHubAssetDto> = emptyList(),
)

data class AppUpdateInfo(
    val tagName: String,
    val downloadUrl: String,
    val notes: String = "",
)

object AppUpdateChecker {
    val GITHUB_REPO: String = BuildConfig.UPDATE_REPO
    val LATEST_RELEASE_API_URL: String = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
    const val WEEK_MS: Long = 7L * 24L * 60L * 60L * 1000L

    private val json = Json { ignoreUnknownKeys = true }

    fun shouldCheckNow(lastCheckAtMs: Long, nowMs: Long, force: Boolean = false): Boolean {
        if (force) return true
        if (lastCheckAtMs <= 0L) return true
        if (nowMs < lastCheckAtMs) return true
        return (nowMs - lastCheckAtMs) >= WEEK_MS
    }

    fun shouldShowPrompt(
        currentVersion: String,
        latestTag: String,
        dismissedAtMs: Long,
        nowMs: Long,
    ): Boolean {
        if (latestTag.isBlank()) return false
        if (!isNewerVersion(currentVersion, latestTag)) return false
        if (dismissedAtMs <= 0L) return true
        if (nowMs < dismissedAtMs) return true
        return (nowMs - dismissedAtMs) >= WEEK_MS
    }

    fun isNewerVersion(currentVersion: String, latestTag: String): Boolean {
        val current = parseVersionParts(currentVersion)
        val latest = parseVersionParts(latestTag)
        if (latest.isEmpty()) return false
        val maxLen = maxOf(current.size, latest.size)
        for (i in 0 until maxLen) {
            val c = current.getOrElse(i) { 0 }
            val l = latest.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }

    fun parseReleaseJson(rawJson: String, currentVersion: String): AppUpdateInfo? {
        val release = runCatching { json.decodeFromString<GitHubReleaseDto>(rawJson) }.getOrNull() ?: return null
        if (release.draft || release.prerelease) return null
        if (!isNewerVersion(currentVersion, release.tag_name)) return null
        val apkUrl = release.assets
            .firstOrNull { it.name.endsWith(".apk", ignoreCase = true) && it.browser_download_url.isNotBlank() }
            ?.browser_download_url
        val targetUrl = apkUrl ?: release.html_url.takeIf { it.isNotBlank() } ?: return null
        return AppUpdateInfo(
            tagName = release.tag_name.trim(),
            downloadUrl = targetUrl,
            notes = release.body.trim().take(240),
        )
    }

    private fun parseVersionParts(raw: String): List<Int> =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .split(".")
            .mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
}
