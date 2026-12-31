package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Metadata parsed from the latest GitHub Release of `MisterAli-iq/Mister_Ali`.
 */
data class AppUpdateReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val changelog: String,
    val publishedAtIso: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val releasePageUrl: String
)

/**
 * UI state for checking & displaying in-app updates from GitHub Releases.
 */
sealed interface AppUpdateCheckState {
    data object Idle : AppUpdateCheckState
    data object Checking : AppUpdateCheckState
    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
        val checkedAtMs: Long
    ) : AppUpdateCheckState

    data class UpdateAvailable(
        val currentVersion: String,
        val release: AppUpdateReleaseInfo,
        val checkedAtMs: Long
    ) : AppUpdateCheckState

    data class Error(
        val message: String,
        val canOpenReleasesPage: Boolean = true
    ) : AppUpdateCheckState
}

/**
 * Checks GitHub Releases (`MisterAli-iq/Mister_Ali`) for newer signed APK releases,
 * persists user auto-check preference & cached latest release metadata, and safely opens
 * the official release APK link via Android's standard browser/download manager
 * (zero `REQUEST_INSTALL_PACKAGES` permission, fully Play-Policy compliant).
 */
object AppUpdateManager {

    private const val TAG = "AppUpdateManager"
    const val GITHUB_OWNER = "MisterAli-iq"
    const val GITHUB_REPO = "Mister_Ali"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val RELEASES_PAGE_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"

    private const val PREFS_NAME = "mr_tubi_app_updates_prefs"
    private const val KEY_AUTO_CHECK_ENABLED = "auto_check_enabled"
    private const val KEY_LAST_CHECKED_AT_MS = "last_checked_at_ms"
    private const val KEY_CACHED_RELEASE_JSON = "cached_release_json"
    private const val AUTO_CHECK_THROTTLE_MS = 30 * 60 * 1000L // 30 minutes

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun getCurrentVersionName(): String = BuildConfig.VERSION_NAME.ifBlank { "1.0" }

    fun getCurrentVersionCode(): Int = BuildConfig.VERSION_CODE

    fun isAutoCheckEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AUTO_CHECK_ENABLED, true)
    }

    fun setAutoCheckEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_CHECK_ENABLED, enabled).apply()
    }

    fun getLastCheckedAtMs(context: Context): Long {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_LAST_CHECKED_AT_MS, 0L)
    }

    fun getCachedUpdateState(
        context: Context,
        currentVersionName: String = getCurrentVersionName()
    ): AppUpdateCheckState {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val checkedAt = prefs.getLong(KEY_LAST_CHECKED_AT_MS, 0L)
        val raw = prefs.getString(KEY_CACHED_RELEASE_JSON, null) ?: return AppUpdateCheckState.Idle
        val parsed = parseLatestReleaseJson(raw) ?: return AppUpdateCheckState.Idle
        return evaluateReleaseAgainstInstalled(
            currentVersionName = currentVersionName,
            release = parsed,
            checkedAtMs = checkedAt
        )
    }

    fun shouldRunAutoCheckNow(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return false
        if (!isAutoCheckEnabled(context)) return false
        val last = getLastCheckedAtMs(context)
        return last <= 0L || (nowMs - last) >= AUTO_CHECK_THROTTLE_MS
    }

    /**
     * Queries GitHub's latest release API for `MisterAli-iq/Mister_Ali` on [Dispatchers.IO].
     */
    suspend fun checkForUpdates(
        context: Context,
        currentVersionName: String = getCurrentVersionName()
    ): AppUpdateCheckState = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val nowMs = System.currentTimeMillis()
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "MrTubi-Android/${currentVersionName}")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                when {
                    response.code == 404 -> {
                        // Repository has no published GitHub Release yet (or is still private)
                        saveLastCheckedTimestamp(appCtx, nowMs)
                        AppUpdateCheckState.Error(
                            message = "لا توجد إصدارات منشورة بعد على GitHub؛ تأكد من رفع أول تحديث وأن المستودع عام (Public).",
                            canOpenReleasesPage = true
                        )
                    }

                    response.code == 403 -> {
                        AppUpdateCheckState.Error(
                            message = "تم بلوغ حد الفحص المؤقت من GitHub، جرّب مجدداً بعد دقائق أو افتح صفحة الإصدارات.",
                            canOpenReleasesPage = true
                        )
                    }

                    !response.isSuccessful -> {
                        AppUpdateCheckState.Error(
                            message = "تعذر الاتصال بخادم التحديثات حالياً (رمز ${response.code}).",
                            canOpenReleasesPage = true
                        )
                    }

                    else -> {
                        val release = parseLatestReleaseJson(bodyStr)
                        if (release == null) {
                            AppUpdateCheckState.Error(
                                message = "تعذر قراءة بيانات الإصدار الأحدث، حاول مجدداً.",
                                canOpenReleasesPage = true
                            )
                        } else {
                            saveCachedRelease(appCtx, bodyStr, nowMs)
                            evaluateReleaseAgainstInstalled(
                                currentVersionName = currentVersionName,
                                release = release,
                                checkedAtMs = nowMs
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "GitHub update check failed: ${e.message}")
            AppUpdateCheckState.Error(
                message = "تعذر التحقق من التحديثات؛ تأكد من اتصالك بالإنترنت وحاول مرة أخرى.",
                canOpenReleasesPage = true
            )
        }
    }

    /**
     * Parses a GitHub `/releases/latest` JSON payload into [AppUpdateReleaseInfo].
     */
    internal fun parseLatestReleaseJson(rawJson: String): AppUpdateReleaseInfo? {
        if (rawJson.isBlank()) return null
        return runCatching {
            val json = JSONObject(rawJson)
            if (json.optBoolean("draft", false)) return null
            val tagName = json.optString("tag_name").trim()
            if (tagName.isBlank()) return null

            val cleanVersion = normalizeVersionString(tagName)
            val title = json.optString("name").trim().ifBlank { "الإصدار $cleanVersion" }
            val body = json.optString("body").trim()
            val publishedAt = json.optString("published_at").trim()
            val htmlUrl = json.optString("html_url").trim().ifBlank { RELEASES_PAGE_URL }

            var bestApkUrl: String? = null
            var bestApkName: String? = null
            var bestApkSize = 0L
            val assets: JSONArray? = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name").trim()
                    val downloadUrl = asset.optString("browser_download_url").trim()
                    if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.startsWith("https://")) {
                        bestApkUrl = downloadUrl
                        bestApkName = name
                        bestApkSize = asset.optLong("size", 0L).coerceAtLeast(0L)
                        // Prefer release/MrTubi-named APK if multiple assets exist
                        if (name.contains("mrtubi", ignoreCase = true) || name.contains("release", ignoreCase = true)) {
                            break
                        }
                    }
                }
            }

            AppUpdateReleaseInfo(
                tagName = tagName,
                versionName = cleanVersion,
                title = title,
                changelog = body.ifBlank { "تحسينات عامة في الأداء والاستقرار." },
                publishedAtIso = publishedAt,
                apkDownloadUrl = bestApkUrl,
                apkFileName = bestApkName,
                apkSizeBytes = bestApkSize,
                releasePageUrl = htmlUrl
            )
        }.getOrNull()
    }

    internal fun evaluateReleaseAgainstInstalled(
        currentVersionName: String,
        release: AppUpdateReleaseInfo,
        checkedAtMs: Long
    ): AppUpdateCheckState {
        return if (compareVersionNames(release.versionName, currentVersionName) > 0) {
            AppUpdateCheckState.UpdateAvailable(
                currentVersion = normalizeVersionString(currentVersionName),
                release = release,
                checkedAtMs = checkedAtMs
            )
        } else {
            AppUpdateCheckState.UpToDate(
                currentVersion = normalizeVersionString(currentVersionName),
                latestVersion = release.versionName,
                checkedAtMs = checkedAtMs
            )
        }
    }

    internal fun normalizeVersionString(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .trim()
        return trimmed.ifBlank { "1.0" }
    }

    /**
     * Semantic version comparator supporting values like `v1.2`, `1.10`, `2.0.1-beta`.
     * Returns `> 0` if [candidate] is newer than [baseline], `0` if equal, `< 0` if older.
     */
    internal fun compareVersionNames(candidate: String, baseline: String): Int {
        val leftParts = extractNumericSegments(candidate)
        val rightParts = extractNumericSegments(baseline)
        val maxLen = maxOf(leftParts.size, rightParts.size)
        for (i in 0 until maxLen) {
            val l = leftParts.getOrElse(i) { 0 }
            val r = rightParts.getOrElse(i) { 0 }
            if (l != r) return l.compareTo(r)
        }
        return 0
    }

    private fun extractNumericSegments(raw: String): List<Int> {
        val cleaned = normalizeVersionString(raw)
            .substringBefore("-")
            .substringBefore("+")
        val segments = cleaned.split(".")
            .mapNotNull { part ->
                val digits = part.takeWhile { it.isDigit() }
                digits.toIntOrNull()
            }
        return segments.ifEmpty { listOf(0) }
    }

    fun formatApkSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(java.util.Locale.US, "%.1f MB", mb)
        } else {
            val kb = (bytes / 1024L).coerceAtLeast(1L)
            "$kb KB"
        }
    }

    fun formatRelativeCheckTimeArabic(checkedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (checkedAtMs <= 0L) return "لم يتم الفحص بعد"
        val diffSec = ((nowMs - checkedAtMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "قبل قليل"
            diffSec < 3600L -> {
                val mins = (diffSec / 60L).toInt()
                when (mins) {
                    1 -> "منذ دقيقة"
                    2 -> "منذ دقيقتين"
                    in 3..10 -> "منذ $mins دقائق"
                    else -> "منذ $mins دقيقة"
                }
            }
            diffSec < 86_400L -> {
                val hrs = (diffSec / 3600L).toInt()
                when (hrs) {
                    1 -> "منذ ساعة"
                    2 -> "منذ ساعتين"
                    in 3..10 -> "منذ $hrs ساعات"
                    else -> "منذ $hrs ساعة"
                }
            }
            else -> {
                val days = (diffSec / 86_400L).toInt()
                if (days == 1) "منذ يوم" else "منذ $days أيام"
            }
        }
    }

    fun openUpdateDownload(context: Context, release: AppUpdateReleaseInfo): Boolean {
        val targetUrl = release.apkDownloadUrl?.takeIf { it.startsWith("https://") }
            ?: release.releasePageUrl.takeIf { it.startsWith("https://") }
            ?: RELEASES_PAGE_URL
        return openUrlExternally(context, targetUrl)
    }

    fun openReleasesPage(context: Context, url: String = RELEASES_PAGE_URL): Boolean {
        val safeUrl = url.takeIf { it.startsWith("https://") } ?: RELEASES_PAGE_URL
        return openUrlExternally(context, safeUrl)
    }

    private fun openUrlExternally(context: Context, url: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.onFailure { err ->
            Log.w(TAG, "Failed to open update URL: ${err.message}")
        }.getOrDefault(false)
    }

    private fun saveCachedRelease(context: Context, rawJson: String, checkedAtMs: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_CACHED_RELEASE_JSON, rawJson)
            .putLong(KEY_LAST_CHECKED_AT_MS, checkedAtMs)
            .apply()
    }

    private fun saveLastCheckedTimestamp(context: Context, checkedAtMs: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_CHECKED_AT_MS, checkedAtMs)
            .apply()
    }
}
