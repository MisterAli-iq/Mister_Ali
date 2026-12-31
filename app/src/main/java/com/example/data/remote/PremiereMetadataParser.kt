package com.example.data.remote

import com.example.data.RahmaRepository
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class PremiereInfo(
    val isUpcomingPremiere: Boolean = false,
    val scheduledStartTimeMs: Long = 0L,
    val reasonText: String = ""
) {
    fun isPending(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!isUpcomingPremiere) return false
        return scheduledStartTimeMs <= 0L || scheduledStartTimeMs > nowMs
    }
}

/**
 * Recognizes upcoming YouTube Premieres ("عرض أول") and scheduled countdown releases across:
 * - InnerTube/web feed renderers (`videoRenderer`, `gridVideoRenderer`, `compactVideoRenderer`, `playlistVideoRenderer`)
 * - Modern YouTube `lockupViewModel` items
 * - InnerTube `/youtubei/v1/player` responses (`playabilityStatus.status == "LIVE_STREAM_OFFLINE"` / `scheduledStartTime`)
 * - Watch page HTML metadata (`isUpcoming`, `scheduledStartTime`, `startTimestamp`)
 */
object PremiereMetadataParser {

    private val UPCOMING_KEYWORDS = listOf(
        "premieres",
        "premiere",
        "upcoming",
        "scheduled for",
        "waiting",
        "عرض أول",
        "العرض الأول",
        "يُعرض للمرة الأولى",
        "يعرض للمرة الأولى",
        "سيتم العرض",
        "في الانتظار",
        "مجدول"
    )

    private val LIVE_NOW_EXCLUSIONS = listOf(
        "premiered",
        "streamed",
        "تم العرض",
        "عُرض"
    )

    fun extractFromVideoRenderer(renderer: JSONObject?): PremiereInfo {
        if (renderer == null) return PremiereInfo()

        // 1. Direct upcomingEventData.startTime (epoch seconds) — authoritative YouTube Premiere timestamp
        val upcomingObj = renderer.optJSONObject("upcomingEventData")
        val rawStartSec = upcomingObj?.optString("startTime")?.trim()?.toLongOrNull()
            ?: upcomingObj?.optLong("startTime", 0L)?.takeIf { it > 0L }
        if (rawStartSec != null && rawStartSec > 0L) {
            val startMs = normalizeEpochToMillis(rawStartSec)
            val label = extractText(upcomingObj?.optJSONObject("upcomingEventText"))
            return PremiereInfo(
                isUpcomingPremiere = true,
                scheduledStartTimeMs = startMs,
                reasonText = label
            )
        }
        if (upcomingObj != null) {
            val label = extractText(upcomingObj.optJSONObject("upcomingEventText"))
            return PremiereInfo(
                isUpcomingPremiere = true,
                scheduledStartTimeMs = 0L,
                reasonText = label
            )
        }

        // 2. Thumbnail overlay time status ("UPCOMING" / "PREMIERE")
        val overlays = renderer.optJSONArray("thumbnailOverlays")
        if (overlays != null) {
            for (i in 0 until overlays.length()) {
                val timeStatus = overlays.optJSONObject(i)
                    ?.optJSONObject("thumbnailOverlayTimeStatusRenderer") ?: continue
                val style = timeStatus.optString("style").trim().uppercase(Locale.US)
                val text = extractText(timeStatus.optJSONObject("text"))
                if (style == "UPCOMING" || style == "PREMIERE" || matchesUpcomingPhrase(text)) {
                    return PremiereInfo(
                        isUpcomingPremiere = true,
                        scheduledStartTimeMs = 0L,
                        reasonText = text
                    )
                }
            }
        }

        // 3. Metadata badges ("PREMIERE" / "UPCOMING" / "عرض أول")
        val badges = renderer.optJSONArray("badges")
        if (badges != null) {
            for (i in 0 until badges.length()) {
                val badge = badges.optJSONObject(i)?.optJSONObject("metadataBadgeRenderer") ?: continue
                val style = badge.optString("style").trim().uppercase(Locale.US)
                val label = badge.optString("label").trim()
                val tooltip = badge.optString("tooltip").trim()
                if (style.contains("UPCOMING") ||
                    matchesUpcomingPhrase(label) ||
                    matchesUpcomingPhrase(tooltip)
                ) {
                    return PremiereInfo(
                        isUpcomingPremiere = true,
                        scheduledStartTimeMs = 0L,
                        reasonText = label.ifBlank { tooltip }
                    )
                }
            }
        }

        // 4. Published / view count strings like "Premieres Dec 20, 8:00 PM" or "42 waiting"
        val published = extractText(renderer.optJSONObject("publishedTimeText"))
        val views = extractText(renderer.optJSONObject("shortViewCountText"))
            .ifBlank { extractText(renderer.optJSONObject("viewCountText")) }
        if (matchesUpcomingPhrase(published) || matchesUpcomingPhrase(views)) {
            return PremiereInfo(
                isUpcomingPremiere = true,
                scheduledStartTimeMs = 0L,
                reasonText = published.ifBlank { views }
            )
        }

        return PremiereInfo()
    }

    fun extractFromLockupViewModel(vm: JSONObject?, metaTexts: List<String> = emptyList()): PremiereInfo {
        if (vm == null) return PremiereInfo()

        val upcomingObj = vm.optJSONObject("upcomingEventData")
        if (upcomingObj != null) {
            val rawStartSec = upcomingObj.optString("startTime").trim().toLongOrNull()
                ?: upcomingObj.optLong("startTime", 0L).takeIf { it > 0L }
            val startMs = rawStartSec?.let { normalizeEpochToMillis(it) } ?: 0L
            return PremiereInfo(
                isUpcomingPremiere = true,
                scheduledStartTimeMs = startMs,
                reasonText = extractText(upcomingObj.optJSONObject("upcomingEventText"))
            )
        }

        val overlays = vm.optJSONObject("contentImage")
            ?.optJSONObject("thumbnailViewModel")
            ?.optJSONArray("overlays")
        if (overlays != null) {
            for (i in 0 until overlays.length()) {
                val badges = overlays.optJSONObject(i)
                    ?.optJSONObject("thumbnailOverlayBadgeViewModel")
                    ?.optJSONArray("thumbnailBadges") ?: continue
                for (b in 0 until badges.length()) {
                    val badgeVm = badges.optJSONObject(b)?.optJSONObject("thumbnailBadgeViewModel") ?: continue
                    val style = badgeVm.optString("badgeStyle").trim().uppercase(Locale.US)
                    val txt = badgeVm.optString("text").trim()
                    if (style.contains("UPCOMING") || matchesUpcomingPhrase(txt)) {
                        return PremiereInfo(
                            isUpcomingPremiere = true,
                            scheduledStartTimeMs = 0L,
                            reasonText = txt
                        )
                    }
                }
            }
        }

        val matchingMeta = metaTexts.firstOrNull { matchesUpcomingPhrase(it) }
        if (!matchingMeta.isNullOrBlank()) {
            return PremiereInfo(
                isUpcomingPremiere = true,
                scheduledStartTimeMs = 0L,
                reasonText = matchingMeta
            )
        }

        return PremiereInfo()
    }

    fun extractFromPlayerResponse(playerJson: JSONObject?): PremiereInfo {
        if (playerJson == null) return PremiereInfo()

        val playability = playerJson.optJSONObject("playabilityStatus")
        val status = playability?.optString("status").orEmpty().trim()
        val reason = playability?.optString("reason").orEmpty().trim()
        val details = playerJson.optJSONObject("videoDetails")
        val isUpcomingFlag = details?.optBoolean("isUpcoming", false) == true

        val offlineSlate = playability
            ?.optJSONObject("liveStreamability")
            ?.optJSONObject("liveStreamabilityRenderer")
            ?.optJSONObject("offlineSlate")
            ?.optJSONObject("liveStreamOfflineSlateRenderer")

        val scheduledSecFromSlate = offlineSlate?.optString("scheduledStartTime")?.trim()?.toLongOrNull()
            ?: offlineSlate?.optLong("scheduledStartTime", 0L)?.takeIf { it > 0L }

        val microformatStartIso = playerJson.optJSONObject("microformat")
            ?.optJSONObject("playerMicroformatRenderer")
            ?.optJSONObject("liveBroadcastDetails")
            ?.optString("startTimestamp")
            ?.trim()
            .orEmpty()
        val scheduledMsFromIso = microformatStartIso.takeIf { it.isNotBlank() }
            ?.let { RahmaRepository.parseIsoOrDateEpochMs(it) }

        val resolvedStartMs = when {
            scheduledSecFromSlate != null && scheduledSecFromSlate > 0L ->
                normalizeEpochToMillis(scheduledSecFromSlate)
            scheduledMsFromIso != null && scheduledMsFromIso > 0L ->
                scheduledMsFromIso
            else -> 0L
        }

        val isOfflinePremiere = status.equals("LIVE_STREAM_OFFLINE", ignoreCase = true) ||
            isUpcomingFlag ||
            (resolvedStartMs > System.currentTimeMillis()) ||
            matchesUpcomingPhrase(reason)

        if (!isOfflinePremiere) return PremiereInfo()

        val slateMainText = extractText(offlineSlate?.optJSONObject("mainText"))
        val slateSubText = extractText(offlineSlate?.optJSONObject("subtitleText"))
        val combinedReason = listOf(reason, slateMainText, slateSubText)
            .firstOrNull { it.isNotBlank() }
            .orEmpty()

        return PremiereInfo(
            isUpcomingPremiere = true,
            scheduledStartTimeMs = resolvedStartMs,
            reasonText = combinedReason
        )
    }

    fun extractFromWatchHtml(html: String?): PremiereInfo {
        if (html.isNullOrBlank()) return PremiereInfo()
        val hasUpcomingTrue = html.contains("\"isUpcoming\":true", ignoreCase = true)
        val hasLiveOffline = html.contains("\"LIVE_STREAM_OFFLINE\"", ignoreCase = true)
        val scheduledMatch = Regex("\"scheduledStartTime\"\\s*:\\s*\"?(\\d{9,13})\"?").find(html)
        val scheduledRaw = scheduledMatch?.groupValues?.getOrNull(1)?.toLongOrNull()
        val startTimestampMatch = Regex("\"startTimestamp\"\\s*:\\s*\"([^\"]+)\"").find(html)
        val startIsoMs = startTimestampMatch?.groupValues?.getOrNull(1)
            ?.let { RahmaRepository.parseIsoOrDateEpochMs(it) }

        val startMs = when {
            scheduledRaw != null && scheduledRaw > 0L -> normalizeEpochToMillis(scheduledRaw)
            startIsoMs != null && startIsoMs > 0L -> startIsoMs
            else -> 0L
        }

        if (!hasUpcomingTrue && !hasLiveOffline && startMs <= System.currentTimeMillis()) {
            return PremiereInfo()
        }

        return PremiereInfo(
            isUpcomingPremiere = true,
            scheduledStartTimeMs = startMs,
            reasonText = if (startMs > 0L) formatScheduledDateTimeArabic(startMs) else "عرض أول قادم"
        )
    }

    fun matchesUpcomingPhrase(raw: String?): Boolean {
        val text = raw?.trim().orEmpty()
        if (text.isBlank()) return false
        val lower = text.lowercase(Locale.ROOT)
        if (LIVE_NOW_EXCLUSIONS.any { lower.contains(it) }) return false
        return UPCOMING_KEYWORDS.any { lower.contains(it) }
    }

    fun normalizeEpochToMillis(raw: Long): Long {
        if (raw <= 0L) return 0L
        return if (raw < 10_000_000_000L) raw * 1000L else raw
    }

    /**
     * Formats remaining countdown time until [targetEpochMs] in a clear digital + Arabic format.
     * Examples:
     * - <= 0s: "بدأ العرض الآن!"
     * - < 1h: "14:08"
     * - < 24h: "02:14:08"
     * - >= 24h: "2 يوم • 04:12:08"
     */
    fun formatCountdownArabic(
        targetEpochMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        if (targetEpochMs <= 0L) return "قريباً"
        val remainingSec = ((targetEpochMs - nowMs) / 1000L)
        if (remainingSec <= 0L) return "بدأ العرض الآن!"

        val days = remainingSec / 86_400L
        val hours = (remainingSec % 86_400L) / 3_600L
        val minutes = (remainingSec % 3_600L) / 60L
        val seconds = remainingSec % 60L

        return when {
            days > 0L -> String.format(
                Locale.US,
                "%d يوم • %02d:%02d:%02d",
                days,
                hours,
                minutes,
                seconds
            )
            hours > 0L -> String.format(
                Locale.US,
                "%02d:%02d:%02d",
                hours,
                minutes,
                seconds
            )
            else -> String.format(
                Locale.US,
                "%02d:%02d",
                minutes,
                seconds
            )
        }
    }

    /**
     * Short human-readable Arabic summary of remaining time for notifications & card subtitles.
     */
    fun formatCountdownSummaryArabic(
        targetEpochMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        if (targetEpochMs <= 0L) return "عرض أول مجدول قريباً"
        val remainingSec = (targetEpochMs - nowMs) / 1000L
        if (remainingSec <= 0L) return "يُعرض الآن"
        val days = remainingSec / 86_400L
        val hours = (remainingSec % 86_400L) / 3_600L
        val minutes = (remainingSec % 3_600L) / 60L
        return when {
            days > 0L -> if (hours > 0L) "يبدأ بعد $days يوم و $hours ساعة" else "يبدأ بعد $days يوم"
            hours > 0L -> if (minutes > 0L) "يبدأ بعد $hours ساعة و $minutes دقيقة" else "يبدأ بعد $hours ساعة"
            minutes > 0L -> "يبدأ بعد $minutes دقيقة"
            else -> "يبدأ خلال ثوانٍ"
        }
    }

    /**
     * Formats the scheduled Premiere timestamp nicely in Arabic (e.g. "اليوم 8:30 م", "غداً 9:00 م", or "18 ديسمبر • 8:00 م").
     */
    fun formatScheduledDateTimeArabic(
        targetEpochMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        if (targetEpochMs <= 0L) return "عرض أول قادم"
        val targetCal = Calendar.getInstance().apply { timeInMillis = targetEpochMs }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val timeFmt = SimpleDateFormat("h:mm a", Locale("ar"))
        val timeStr = timeFmt.format(Date(targetEpochMs))

        val sameYear = targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
        val dayDiff = targetCal.get(Calendar.DAY_OF_YEAR) - nowCal.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> "اليوم • $timeStr"
            sameYear && dayDiff == 1 -> "غداً • $timeStr"
            else -> {
                val dateFmt = SimpleDateFormat("d MMM", Locale("ar"))
                "${dateFmt.format(Date(targetEpochMs))} • $timeStr"
            }
        }
    }

    private fun extractText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText").trim()
        if (simple.isNotBlank()) return simple
        val runs: JSONArray = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString().trim()
    }
}
