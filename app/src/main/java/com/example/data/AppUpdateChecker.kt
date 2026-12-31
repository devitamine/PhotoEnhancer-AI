package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

data class AppUpdateInfo(
    val currentVersion: String,
    val latestTag: String,
    val latestVersion: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
)

/**
 * Lightweight, silent GitHub Releases update checker.
 *
 * Design guarantees:
 * - Only contacts the official GitHub Releases API endpoint over HTTPS.
 * - Uses short timeouts and silently returns null when offline, rate-limited, or on any error.
 * - Strictly allowlists GitHub URLs before exposing them to the UI or launching the browser.
 * - Never downloads or sideloads APKs inside the app; opens GitHub in the user's browser instead.
 */
object AppUpdateChecker {
    private const val TAG = "AppUpdateChecker"
    private const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/devitamine/PhotoEnhancer-AI/releases/latest"
    private const val ALLOWED_RELEASES_PREFIX =
        "https://github.com/devitamine/PhotoEnhancer-AI/releases"
    private const val ALLOWED_DOWNLOAD_PREFIX =
        "https://github.com/devitamine/PhotoEnhancer-AI/releases/download/"
    private const val FALLBACK_RELEASES_URL =
        "https://github.com/devitamine/PhotoEnhancer-AI/releases/latest"

    private const val CONNECT_TIMEOUT_MS = 4_000
    private const val READ_TIMEOUT_MS = 4_000
    private const val MAX_RESPONSE_BYTES = 256 * 1024
    private const val MAX_NOTES_LENGTH = 800

    private const val PREFS_NAME = "app_update_prefs"
    private const val KEY_DISMISSED_TAG = "dismissed_release_tag"

    fun currentVersionName(context: Context): String {
        return try {
            @Suppress("DEPRECATION")
            val pkgVersion = context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName
                ?.trim()
                .orEmpty()
            pkgVersion.ifEmpty { BuildConfig.VERSION_NAME }
        } catch (_: Exception) {
            BuildConfig.VERSION_NAME
        }
    }

    fun isVersionDismissed(context: Context, tag: String): Boolean {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getString(KEY_DISMISSED_TAG, null) == tag
        } catch (_: Exception) {
            false
        }
    }

    fun dismissVersion(context: Context, tag: String) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_DISMISSED_TAG, tag).apply()
        } catch (_: Exception) {
            // Ignore preference write failures.
        }
    }

    /**
     * Checks GitHub Releases for a newer version than the installed app.
     * Returns null silently on offline state, timeouts, HTTP errors, or when already up to date.
     */
    suspend fun checkForUpdate(context: Context): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val currentVersion = currentVersionName(context)
        var connection: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_API_URL)
            if (!url.protocol.equals("https", ignoreCase = true) ||
                !url.host.equals("api.github.com", ignoreCase = true)
            ) {
                return@withContext null
            }

            connection = (url.openConnection() as? HttpURLConnection) ?: return@withContext null
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "PhotoEnhancerAI-Android/$currentVersion")

            val statusCode = connection.responseCode
            if (statusCode != HttpURLConnection.HTTP_OK) {
                return@withContext null
            }

            val responseBody = readBoundedUtf8(connection) ?: return@withContext null
            val release = JSONObject(responseBody)

            if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) {
                return@withContext null
            }

            val tagName = release.optString("tag_name", "").trim()
            if (tagName.isEmpty()) return@withContext null

            val latestVersion = normalizeVersion(tagName)
            if (!isNewerVersion(latestVersion, currentVersion)) {
                return@withContext null
            }

            if (isVersionDismissed(context, tagName)) {
                return@withContext null
            }

            val rawHtmlUrl = release.optString("html_url", "").trim()
            val safeReleaseUrl = if (isAllowedReleasePageUrl(rawHtmlUrl)) {
                rawHtmlUrl
            } else {
                FALLBACK_RELEASES_URL
            }

            val safeApkUrl = extractSafeApkDownloadUrl(release)
            val cleanedNotes = sanitizeReleaseNotes(release.optString("body", ""))

            AppUpdateInfo(
                currentVersion = currentVersion,
                latestTag = tagName,
                latestVersion = latestVersion,
                releaseNotes = cleanedNotes,
                releasePageUrl = safeReleaseUrl,
                apkDownloadUrl = safeApkUrl,
            )
        } catch (e: Exception) {
            Log.d(TAG, "Silent update check skipped: ${e.javaClass.simpleName}")
            null
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Opens the validated GitHub release page (or direct APK release link) in the system browser.
     * Returns true if an external handler was launched.
     */
    fun openUpdateInBrowser(context: Context, updateInfo: AppUpdateInfo): Boolean {
        val candidateUrl = updateInfo.apkDownloadUrl
            ?.takeIf { isAllowedApkDownloadUrl(it) }
            ?: updateInfo.releasePageUrl.takeIf { isAllowedReleasePageUrl(it) }
            ?: FALLBACK_RELEASES_URL

        return try {
            val uri = Uri.parse(candidateUrl)
            if (!uri.scheme.equals("https", ignoreCase = true) ||
                !uri.host.equals("github.com", ignoreCase = true)
            ) {
                return false
            }
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    internal fun normalizeVersion(raw: String): String {
        val trimmed = raw.trim().removePrefix("v").removePrefix("V")
        return trimmed.substringBefore('-').substringBefore('+').trim()
    }

    internal fun isNewerVersion(candidate: String, current: String): Boolean {
        val candidateParts = parseNumericVersionParts(candidate) ?: return false
        val currentParts = parseNumericVersionParts(current) ?: return false
        val maxLen = max(candidateParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val c = candidateParts.getOrElse(i) { 0 }
            val cur = currentParts.getOrElse(i) { 0 }
            if (c != cur) return c > cur
        }
        return false
    }

    private fun parseNumericVersionParts(raw: String): List<Int>? {
        val normalized = normalizeVersion(raw)
        if (normalized.isEmpty()) return null
        val segments = normalized.split('.')
        val numbers = ArrayList<Int>(segments.size)
        for (segment in segments) {
            val digits = segment.takeWhile { it.isDigit() }
            if (digits.isEmpty()) return null
            val parsed = digits.toIntOrNull() ?: return null
            numbers.add(parsed)
        }
        return numbers.takeIf { it.isNotEmpty() }
    }

    private fun isAllowedReleasePageUrl(url: String): Boolean {
        return url.startsWith(ALLOWED_RELEASES_PREFIX) && !url.contains("..") && !url.contains(' ')
    }

    private fun isAllowedApkDownloadUrl(url: String): Boolean {
        return url.startsWith(ALLOWED_DOWNLOAD_PREFIX) &&
            url.endsWith(".apk", ignoreCase = true) &&
            !url.contains("..") &&
            !url.contains(' ')
    }

    private fun extractSafeApkDownloadUrl(release: JSONObject): String? {
        val assets = release.optJSONArray("assets") ?: return null
        var fallbackApkUrl: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "").trim()
            val url = asset.optString("browser_download_url", "").trim()
            if (!name.endsWith(".apk", ignoreCase = true) || !isAllowedApkDownloadUrl(url)) {
                continue
            }
            if (!name.endsWith("-latest.apk", ignoreCase = true)) {
                return url
            }
            if (fallbackApkUrl == null) {
                fallbackApkUrl = url
            }
        }
        return fallbackApkUrl
    }

    private fun sanitizeReleaseNotes(raw: String): String {
        if (raw.isBlank()) return ""
        val plain = raw
            .replace("\r\n", "\n")
            .lineSequence()
            .map { line ->
                line.trim()
                    .removePrefix("### ")
                    .removePrefix("## ")
                    .removePrefix("# ")
                    .replace("**", "")
            }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .trim()
        return if (plain.length > MAX_NOTES_LENGTH) {
            plain.take(MAX_NOTES_LENGTH).trimEnd() + "…"
        } else {
            plain
        }
    }

    private fun readBoundedUtf8(connection: HttpURLConnection): String? {
        val stream = connection.inputStream ?: return null
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            val builder = StringBuilder()
            val buffer = CharArray(2048)
            var totalChars = 0
            while (true) {
                val read = reader.read(buffer)
                if (read <= 0) break
                totalChars += read
                if (totalChars > MAX_RESPONSE_BYTES) return null
                builder.append(buffer, 0, read)
            }
            return builder.toString()
        }
    }
}
