package com.example.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.example.data.local.AppDao
import com.example.data.local.DownloadEntity
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaScanner
import com.example.data.remote.OfficialChannelFeedService
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class RecognizedVideoCandidate(
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String,
    val durationFormatted: String = "",
    val durationSeconds: Int = 0,
    val isShort: Boolean = false
)

/**
 * Recognizes downloaded and existing videos (especially files ending with `_full_video`,
 * including after app data is cleared) and restores their clean title, publisher/channel name,
 * duration, YouTube video ID, and high-resolution thumbnail so they appear identically to
 * freshly downloaded videos.
 */
object DownloadedVideoRecognizer {

    private const val TAG = "DownloadedVideoRecognizer"
    private const val MAX_CONCURRENT_ONLINE_LOOKUPS = 3
    private const val MAX_ONLINE_LOOKUPS_PER_PASS = 24

    private val runMutex = Mutex()
    private val onlineSemaphore = Semaphore(MAX_CONCURRENT_ONLINE_LOOKUPS)

    /**
     * Tracks titles for which an online search actually completed with a valid response
     * (prevents hammering YouTube on repeated scans while still allowing retries after offline errors).
     */
    private val completedOnlineKeys = ConcurrentHashMap.newKeySet<String>()

    private val GENERIC_CHANNEL_LABELS = setOf(
        "",
        "ملف محلي",
        "(ملف محلي)",
        "المجلد المحلي",
        "التنزيلات",
        "أوفلاين",
        "غير معروف",
        "فيديو",
        "صوت",
        "فيديو محلي",
        "صوت محلي",
        "فيديو منزّل",
        "فيديو منزل",
        "ملف منزّل",
        "ملف منزل",
        "موسيقى جهازي",
        "الوسائط المحلية",
        "بدون إنترنت",
        "محلي",
        "فيديو (ملف محلي)",
        "<unknown>",
        "unknown",
        "download",
        "downloads",
        "video",
        "videos",
        "movies"
    )

    fun isGenericChannelLabel(label: String?): Boolean {
        val normalized = label?.trim()?.lowercase().orEmpty()
        if (normalized.isBlank()) return true
        if (normalized in GENERIC_CHANNEL_LABELS) return true
        return normalized.contains("ملف محلي") || normalized.contains("المجلد المحلي")
    }

    fun sanitizeChannelName(label: String?): String {
        val clean = label?.trim().orEmpty()
        return if (isGenericChannelLabel(clean)) "" else clean
    }

    fun clearSessionLookupCache() {
        completedOnlineKeys.clear()
    }

    /**
     * Builds a clean YouTube search query from a downloaded filename such as
     * `رحمة رياض - الكوكب (فيديو كليب حصري) _ Rahma_full_video.mp4`.
     */
    fun buildSearchQueryForVideo(rawName: String?): String {
        val cleaned = DownloadFolderManager.cleanRecognizedVideoTitle(rawName)
        return cleaned
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Produces a fallback shorter query when `DownloadEngineManager`'s 44-character filename stem
     * truncated the last word mid-word.
     */
    private fun buildTruncatedFallbackQuery(primaryQuery: String): String? {
        if (primaryQuery.length < 28) return null
        val words = primaryQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size <= 2) return null
        val trimmed = words.dropLast(1).joinToString(" ").trim()
        return trimmed.takeIf { it.length >= 6 && it != primaryQuery }
    }

    private val GENERIC_FILENAME_PREFIXES = listOf(
        "vid_", "vid-", "vid ", "img_", "img-", "img ", "mov_", "mov-", "mov ",
        "pxl_", "pxl-", "dcim_", "mvi_", "dsc_", "whatsapp video", "wa_", "wa-",
        "screen_recording", "screen recording", "screenrecording", "screenrecorder",
        "screen_record", "screen record", "inshot_", "inshot ", "capcut", "vn20",
        "lv_0_", "lv 0 ", "snapchat", "tiktok", "fb_vid", "fb vid", "insta", "telegram",
        "video_", "video-", "video ", "record_", "record ", "recording_", "recording ",
        "clip_", "clip ", "camera_", "camera ", "untitled", "download_", "download ",
        "file_", "file ", "mp4_", "trimmed_"
    )

    private val GENERIC_STANDALONE_TITLES = setOf(
        "فيديو", "فيديو جديد", "مقطع", "مقطع فيديو", "تسجيل الشاشة", "تسجيل شاشة",
        "بدون عنوان", "حالة", "ستوري", "ريلز", "شورتس", "قصيدة", "اغنية", "أغنية",
        "حفلة", "موسيقى", "صوت", "مقطع صوتي", "video", "new video", "clip", "movie",
        "recording", "screen recording", "shorts", "reel", "status", "story", "audio"
    )

    /**
     * Detects camera, WhatsApp, screen-recording, numeric/date, or overly generic filenames
     * that do NOT represent a real catalog/YouTube video title and must NEVER be fuzzy-matched
     * to a random YouTube video's thumbnail.
     */
    fun isGenericNonCatalogFilename(rawName: String?): Boolean {
        val rawStem = rawName.orEmpty().trim()
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .trim()
            .lowercase()
        val cleaned = DownloadFolderManager.cleanRecognizedVideoTitle(rawName).trim()
        if (cleaned.length < 4) return true
        val lower = cleaned.lowercase()
        if (lower in GENERIC_STANDALONE_TITLES) return true
        if (GENERIC_FILENAME_PREFIXES.any { rawStem.startsWith(it) || lower.startsWith(it) }) return true
        if (Regex("^[0-9_\\-\\s.:()]+$").matches(lower)) return true
        val letterCount = cleaned.count { it.isLetter() }
        if (letterCount < 4) return true
        val digitCount = cleaned.count { it.isDigit() }
        if (digitCount > letterCount * 2 && digitCount >= 6) return true
        return false
    }

    /**
     * Finds the best matching [RecognizedVideoCandidate] using strict verification to prevent
     * wrong thumbnails from ever being assigned to unrelated videos:
     * 1. Exact YouTube video ID match (if known)
     * 2. Rejects generic/camera/WhatsApp/numeric filenames when no videoId is known
     * 3. High-precision title match (exact match, >=16-char 44-char truncated prefix, or >=2 meaningful
     *    tokens with strong bidirectional coverage)
     * 4. Strict duration consistency (hard-rejects any candidate whose duration differs by >15s)
     */
    fun findBestCandidateMatch(
        rawTitle: String?,
        durationSec: Int,
        knownYoutubeId: String? = null,
        candidates: List<RecognizedVideoCandidate>
    ): RecognizedVideoCandidate? {
        if (candidates.isEmpty()) return null

        val cleanYtId = knownYoutubeId?.trim().orEmpty()
        if (cleanYtId.isNotBlank()) {
            val idMatches = candidates.filter { it.videoId.equals(cleanYtId, ignoreCase = true) }
            if (idMatches.isNotEmpty()) {
                return idMatches.maxByOrNull { cand ->
                    (if (!isGenericChannelLabel(cand.channelName)) 2 else 0) +
                        (if (cand.thumbnailUrl.isNotBlank()) 1 else 0)
                }
            }
            // If we already know the exact YouTube video ID, NEVER fuzzy-match to a DIFFERENT video ID!
            return null
        }

        if (isGenericNonCatalogFilename(rawTitle)) return null

        val normQuery = DownloadFolderManager.normalizeTitleForMatch(rawTitle)
        if (normQuery.length < 5) return null
        val queryTokens = normQuery.split(' ').filter { it.length >= 2 }
        val isLikelyTruncated44 = DownloadFolderManager.hasFullVideoSuffix(rawTitle) || normQuery.length >= 34

        var bestCandidate: RecognizedVideoCandidate? = null
        var bestScore = Int.MIN_VALUE

        for (cand in candidates) {
            val normCand = DownloadFolderManager.normalizeTitleForMatch(cand.title)
            if (normCand.isBlank()) continue

            val titleScore = computeTitleMatchScore(
                normQuery = normQuery,
                queryTokens = queryTokens,
                normCand = normCand,
                isLikelyTruncated44 = isLikelyTruncated44
            )
            if (titleScore <= 0) continue

            val candDurSec = if (cand.durationSeconds > 0) {
                cand.durationSeconds
            } else {
                DownloadFolderManager.parseDurationToSeconds(cand.durationFormatted)
            }

            // Hard-reject duration mismatches > 15s: two different-length videos are NOT the same video
            if (durationSec > 0 && candDurSec > 0) {
                val diff = abs(durationSec - candDurSec)
                if (diff > 15) continue
            }

            // If local video duration is known (>0) but candidate has no duration at all, require very high title certainty
            if (durationSec > 0 && candDurSec <= 0 && titleScore < 88) continue

            var totalScore = titleScore
            if (durationSec > 0 && candDurSec > 0) {
                val diff = abs(durationSec - candDurSec)
                totalScore += when {
                    diff <= 4 -> 35
                    diff <= 10 -> 18
                    else -> 5
                }
            }

            if (!isGenericChannelLabel(cand.channelName)) totalScore += 4
            if (cand.thumbnailUrl.isNotBlank() || cand.videoId.isNotBlank()) totalScore += 2

            if (totalScore > bestScore) {
                bestScore = totalScore
                bestCandidate = cand
            }
        }

        val minAcceptanceScore = if (durationSec > 0) 76 else 88
        return if (bestScore >= minAcceptanceScore) bestCandidate else null
    }

    private fun computeTitleMatchScore(
        normQuery: String,
        queryTokens: List<String>,
        normCand: String,
        isLikelyTruncated44: Boolean
    ): Int {
        if (normQuery == normCand && normQuery.length >= 5) return 110

        val candTokens = normCand.split(' ').filter { it.length >= 2 }
        if (candTokens.isEmpty()) return 0

        // Handles DownloadEngineManager's 44-char stem truncation (`safeTitleStem.take(44)`)
        if (normQuery.length >= 16 && normCand.startsWith(normQuery)) return 96
        if (queryTokens.size >= 3 && normQuery.length >= 12 && normCand.startsWith(normQuery)) return 92
        if (normCand.length >= 16 && normQuery.startsWith(normCand)) return 88

        if (queryTokens.size < 2) return 0
        val candTokenSet = candTokens.toSet()

        var matchedQuery = 0
        queryTokens.forEachIndexed { idx, token ->
            val isLastToken = idx == queryTokens.lastIndex
            val matched = token in candTokenSet ||
                (isLastToken && isLikelyTruncated44 && token.length >= 2 && candTokens.any { it.startsWith(token) })
            if (matched) matchedQuery++
        }

        if (matchedQuery < 2) return 0

        val queryCoverage = matchedQuery.toFloat() / queryTokens.size.toFloat()
        if (queryCoverage < 0.78f) return 0

        val matchedCand = candTokens.count { ct ->
            queryTokens.any { qt -> ct == qt || (isLikelyTruncated44 && qt.length >= 3 && ct.startsWith(qt)) }
        }
        val candCoverage = matchedCand.toFloat() / candTokens.size.toFloat()

        // Prevent a short 2-word phrase from hijacking an unrelated 10-word title
        val allowedLowCandCoverage = isLikelyTruncated44 && normQuery.length >= 24 && queryCoverage >= 0.85f
        if (!allowedLowCandCoverage && candCoverage < 0.50f) return 0

        if (minOf(normQuery.length, normCand.length) >= 16 &&
            (normCand.contains(normQuery) || normQuery.contains(normCand)) &&
            (candCoverage >= 0.55f || allowedLowCandCoverage)
        ) {
            return 84
        }

        return (58f * queryCoverage + 28f * candCoverage).toInt()
    }

    /**
     * Resolves the best display title: always removes `_full_video` and file extensions, and restores
     * the full original title when the filename was truncated (e.g., to 44 chars during download).
     */
    fun resolveRestoredTitle(
        rawNameOrTitle: String?,
        matchedCandidate: RecognizedVideoCandidate?
    ): String {
        val cleanedLocal = DownloadFolderManager.cleanRecognizedVideoTitle(rawNameOrTitle)
        val candTitle = matchedCandidate?.title?.trim().orEmpty()
        if (candTitle.isBlank()) return cleanedLocal

        val normLocal = DownloadFolderManager.normalizeTitleForMatch(cleanedLocal)
        val normCand = DownloadFolderManager.normalizeTitleForMatch(candTitle)
        val likelyTruncated = DownloadFolderManager.hasFullVideoSuffix(rawNameOrTitle) ||
            cleanedLocal.length >= 36
        return when {
            normLocal.isBlank() -> candTitle
            normLocal == normCand -> candTitle
            likelyTruncated && normCand.startsWith(normLocal) && candTitle.length > cleanedLocal.length -> candTitle
            else -> cleanedLocal
        }
    }

    suspend fun buildLocalCandidatePool(dao: AppDao): List<RecognizedVideoCandidate> {
        val pool = ArrayList<RecognizedVideoCandidate>()

        runCatching { dao.getAllCachedChannelMediaOnce() }.getOrDefault(emptyList()).forEach { item ->
            if (item.title.isNotBlank() || item.videoId.isNotBlank()) {
                val durSec = DownloadFolderManager.parseDurationToSeconds(item.durationText)
                pool.add(
                    RecognizedVideoCandidate(
                        videoId = item.videoId.trim(),
                        title = item.title.trim(),
                        channelName = sanitizeChannelName(item.channelName),
                        thumbnailUrl = item.thumbnailUrl.trim().ifBlank {
                            if (item.videoId.isNotBlank()) "https://i.ytimg.com/vi/${item.videoId.trim()}/hqdefault.jpg" else ""
                        },
                        durationFormatted = item.durationText.trim(),
                        durationSeconds = durSec,
                        isShort = item.isShort
                    )
                )
            }
        }

        runCatching { dao.getAllFavoritesOnce() }.getOrDefault(emptyList()).forEach { fav ->
            if (fav.titleSnapshot.isNotBlank() || fav.youtubeVideoId.isNotBlank()) {
                pool.add(
                    RecognizedVideoCandidate(
                        videoId = fav.youtubeVideoId.trim(),
                        title = fav.titleSnapshot.trim(),
                        channelName = sanitizeChannelName(fav.channelName),
                        thumbnailUrl = fav.thumbnailUrl.trim().ifBlank {
                            if (fav.youtubeVideoId.isNotBlank()) "https://i.ytimg.com/vi/${fav.youtubeVideoId.trim()}/hqdefault.jpg" else ""
                        },
                        durationFormatted = fav.durationFormatted.trim(),
                        durationSeconds = DownloadFolderManager.parseDurationToSeconds(fav.durationFormatted),
                        isShort = fav.isShort
                    )
                )
            }
        }

        runCatching { dao.getRecentPlayedOnce() }.getOrDefault(emptyList()).forEach { rec ->
            if (rec.titleSnapshot.isNotBlank() || rec.youtubeVideoId.isNotBlank()) {
                pool.add(
                    RecognizedVideoCandidate(
                        videoId = rec.youtubeVideoId.trim(),
                        title = rec.titleSnapshot.trim(),
                        channelName = sanitizeChannelName(rec.channelName),
                        thumbnailUrl = rec.thumbnailUrl.trim().ifBlank {
                            if (rec.youtubeVideoId.isNotBlank()) "https://i.ytimg.com/vi/${rec.youtubeVideoId.trim()}/hqdefault.jpg" else ""
                        },
                        durationFormatted = rec.durationFormatted.trim(),
                        durationSeconds = DownloadFolderManager.parseDurationToSeconds(rec.durationFormatted),
                        isShort = rec.isShort
                    )
                )
            }
        }

        runCatching { dao.getAllImportedMediaOnce() }.getOrDefault(emptyList()).forEach { imp ->
            if (imp.title.isNotBlank() || imp.videoId.isNotBlank()) {
                pool.add(
                    RecognizedVideoCandidate(
                        videoId = imp.videoId.trim(),
                        title = imp.title.trim(),
                        channelName = sanitizeChannelName(imp.channelName),
                        thumbnailUrl = imp.thumbnailUrl.orEmpty().trim().ifBlank {
                            if (imp.videoId.isNotBlank()) "https://i.ytimg.com/vi/${imp.videoId.trim()}/hqdefault.jpg" else ""
                        },
                        durationFormatted = "",
                        durationSeconds = 0,
                        isShort = imp.isShort
                    )
                )
            }
        }

        runCatching { dao.getAllDownloadsOnce() }.getOrDefault(emptyList()).forEach { dl ->
            val cleanChan = sanitizeChannelName(dl.channelName)
            if ((dl.youtubeVideoId.isNotBlank() || cleanChan.isNotBlank()) && dl.title.isNotBlank()) {
                pool.add(
                    RecognizedVideoCandidate(
                        videoId = dl.youtubeVideoId.trim(),
                        title = DownloadFolderManager.cleanRecognizedVideoTitle(dl.title),
                        channelName = cleanChan,
                        thumbnailUrl = dl.thumbnailUrl.trim().ifBlank {
                            if (dl.youtubeVideoId.isNotBlank()) "https://i.ytimg.com/vi/${dl.youtubeVideoId.trim()}/hqdefault.jpg" else ""
                        },
                        durationFormatted = dl.durationFormatted.trim(),
                        durationSeconds = DownloadFolderManager.parseDurationToSeconds(dl.durationFormatted),
                        isShort = dl.isShort
                    )
                )
            }
        }

        return pool
    }

    /**
     * Full recognition & thumbnail recovery pipeline:
     * 1. Discovers any `_full_video` files in `local_files`, public Downloads/Video folders, and
     *    MediaStore (critical right after app data is cleared) and promotes them seamlessly into
     *    the `downloads` table as standard completed `FULL_VIDEO` items.
     * 2. Matches all completed downloads against the local catalog pool and (when online) YouTube
     *    search to restore exact publisher/channel name, full title, duration, YouTube ID, and
     *    high-resolution thumbnail saved locally.
     * 3. Mirrors recognized metadata & thumbnails back into `local_files` and enriches remaining
     *    local video entries so thumbnails and publisher names appear everywhere without "(ملف محلي)".
     *
     * @return number of download/local video records promoted or enriched in this pass.
     */
    suspend fun recognizeAndEnrichAll(
        context: Context,
        dao: AppDao,
        allowOnlineLookup: Boolean = true,
        onlineSearcher: (suspend (String) -> List<RecognizedVideoCandidate>)? = null
    ): Int = withContext(Dispatchers.IO) {
        runMutex.withLock {
            var updatedCount = 0

            // 1. Discover & promote `_full_video` files (from local_files + device Downloads/MediaStore)
            val promotedCount = promoteDiscoveredFullVideosToDownloads(context, dao)
            updatedCount += promotedCount

            // 2. Build local recognition candidate pool
            val candidatePool = buildLocalCandidatePool(dao).toMutableList()
            val effectiveOnlineSearcher: suspend (String) -> List<RecognizedVideoCandidate> =
                onlineSearcher ?: { query -> fetchOnlineRecognitionCandidates(query) }

            val allDownloads = runCatching { dao.getAllDownloadsOnce() }.getOrDefault(emptyList())
            val allLocalFiles = runCatching { dao.getAllLocalFilesOnce() }.getOrDefault(emptyList())

            val localFilesByUri = HashMap<String, LocalFileEntity>()
            val localFilesByPath = HashMap<String, LocalFileEntity>()
            allLocalFiles.forEach { lf ->
                if (lf.uriString.isNotBlank()) {
                    localFilesByUri[lf.uriString.trim()] = lf
                    localFilesByUri[DownloadFolderManager.toPlayableUriString(lf.uriString)] = lf
                }
                if (lf.folderPath.isNotBlank()) {
                    localFilesByPath[lf.folderPath.trim()] = lf
                }
            }

            // 3. Enrich completed downloads (especially recovered `_full_video` or missing channel/thumbnail)
            val completedDownloads = allDownloads.filter {
                it.status.isBlank() || it.status == DownloadStatus.COMPLETED.name
            }

            var onlineBudgetRemaining = if (allowOnlineLookup) MAX_ONLINE_LOOKUPS_PER_PASS else 0
            val enrichmentTasks = completedDownloads.map { dl ->
                val needsOnline = onlineBudgetRemaining > 0 && needsOnlineRecognition(dl)
                if (needsOnline) onlineBudgetRemaining--
                dl to needsOnline
            }

            val enrichedDownloads = coroutineScope {
                enrichmentTasks.map { (dl, canSearchOnline) ->
                    async(Dispatchers.IO) {
                        enrichSingleDownload(
                            context = context,
                            dl = dl,
                            localPool = candidatePool,
                            allowOnlineLookup = canSearchOnline,
                            onlineSearcher = effectiveOnlineSearcher
                        )
                    }
                }.awaitAll()
            }

            for ((original, enriched, changed) in enrichedDownloads) {
                if (changed) {
                    runCatching { dao.saveDownload(enriched) }
                    updatedCount++
                    if (enriched.youtubeVideoId.isNotBlank() || !isGenericChannelLabel(enriched.channelName)) {
                        candidatePool.add(
                            RecognizedVideoCandidate(
                                videoId = enriched.youtubeVideoId,
                                title = enriched.title,
                                channelName = sanitizeChannelName(enriched.channelName),
                                thumbnailUrl = enriched.thumbnailUrl,
                                durationFormatted = enriched.durationFormatted,
                                durationSeconds = DownloadFolderManager.parseDurationToSeconds(enriched.durationFormatted),
                                isShort = enriched.isShort
                            )
                        )
                    }
                }

                // Always mirror recognized download metadata to any corresponding LocalFileEntity row
                val matchingLocal = allLocalFiles.firstOrNull { lf ->
                    lf.id == "dl_local_${enriched.downloadId}" ||
                        (enriched.localFilePath.isNotBlank() && (
                            lf.uriString == enriched.localFilePath ||
                                lf.folderPath == enriched.localFilePath ||
                                lf.uriString == DownloadFolderManager.toPlayableUriString(enriched.localFilePath)
                            ))
                }
                if (matchingLocal != null) {
                    val cleanTitle = DownloadFolderManager.cleanRecognizedVideoTitle(enriched.title)
                    val cleanChannel = sanitizeChannelName(enriched.channelName)
                        .ifBlank { sanitizeChannelName(matchingLocal.publisherName) }
                    val bestThumb = enriched.thumbnailLocalPath.takeIf { isValidLocalFile(it) }
                        ?: matchingLocal.thumbnailLocalPath.takeIf { isValidLocalFile(it) }
                        ?: ""
                    val bestDurFormatted = enriched.durationFormatted.takeIf {
                        LocalMediaScanner.isValidDurationLabel(it)
                    } ?: matchingLocal.durationFormatted
                    val bestDurMs = if (matchingLocal.durationMs > 0L) {
                        matchingLocal.durationMs
                    } else {
                        DownloadFolderManager.parseDurationToSeconds(bestDurFormatted) * 1000L
                    }
                    if (matchingLocal.displayName != cleanTitle ||
                        matchingLocal.publisherName != cleanChannel ||
                        matchingLocal.thumbnailLocalPath != bestThumb ||
                        matchingLocal.durationFormatted != bestDurFormatted ||
                        matchingLocal.durationMs != bestDurMs
                    ) {
                        runCatching {
                            dao.updateLocalFileRecognitionMetadata(
                                id = matchingLocal.id,
                                displayName = cleanTitle,
                                publisherName = cleanChannel,
                                thumbnailLocalPath = bestThumb,
                                durationMs = bestDurMs,
                                durationFormatted = bestDurFormatted
                            )
                        }
                        updatedCount++
                    }
                }
            }

            // 4. Enrich ALL remaining local media rows (VIDEO and AUDIO) missing publisherName or thumbnailLocalPath
            val refreshedLocalFiles = runCatching { dao.getAllLocalFilesOnce() }.getOrDefault(emptyList())
            var localOnlineBudget = if (allowOnlineLookup) 30 else 0
            val localTasks = refreshedLocalFiles
                .filter { lf ->
                    val mediaType = LocalMediaScanner.resolveEntityMediaType(lf)
                    val isVideo = mediaType == "VIDEO"
                    val missingThumb = !isValidLocalFile(lf.thumbnailLocalPath)
                    val hasUnverifiedRemoteThumb = isVideo && lf.thumbnailLocalPath.contains("_remote_")
                    missingThumb ||
                        hasUnverifiedRemoteThumb ||
                        (isVideo && (DownloadFolderManager.hasFullVideoSuffix(lf.displayName) ||
                            sanitizeChannelName(lf.publisherName).isBlank()))
                }
                .map { lf ->
                    val isVideo = LocalMediaScanner.resolveEntityMediaType(lf) == "VIDEO"
                    val isCatalogCandidateName = !isGenericNonCatalogFilename(lf.displayName)
                    val allowOnline = isVideo && isCatalogCandidateName && localOnlineBudget > 0 &&
                        (DownloadFolderManager.hasFullVideoSuffix(lf.displayName) ||
                            DownloadFolderManager.hasFullVideoSuffix(lf.folderPath) ||
                            sanitizeChannelName(lf.publisherName).isBlank() ||
                            !isValidLocalFile(lf.thumbnailLocalPath))
                    if (allowOnline) localOnlineBudget--
                    lf to allowOnline
                }

            val enrichedLocals = coroutineScope {
                localTasks.map { (lf, canSearchOnline) ->
                    async(Dispatchers.IO) {
                        enrichSingleLocalFile(
                            context = context,
                            file = lf,
                            localPool = candidatePool,
                            allowOnlineLookup = canSearchOnline,
                            onlineSearcher = effectiveOnlineSearcher
                        )
                    }
                }.awaitAll()
            }

            for ((lf, updatedMeta) in enrichedLocals) {
                if (updatedMeta != null) {
                    runCatching {
                        dao.updateLocalFileRecognitionMetadata(
                            id = lf.id,
                            displayName = updatedMeta.displayName,
                            publisherName = updatedMeta.publisherName,
                            thumbnailLocalPath = updatedMeta.thumbnailLocalPath,
                            durationMs = updatedMeta.durationMs,
                            durationFormatted = updatedMeta.durationFormatted
                        )
                    }
                    updatedCount++
                }
            }

            updatedCount
        }
    }

    private fun needsOnlineRecognition(dl: DownloadEntity): Boolean {
        val missingId = dl.youtubeVideoId.isBlank()
        val missingChannel = isGenericChannelLabel(dl.channelName)
        val missingRemoteThumb = dl.thumbnailUrl.isBlank()
        if (!missingId && !missingChannel && !missingRemoteThumb) return false
        if (dl.youtubeVideoId.isBlank() && isGenericNonCatalogFilename(dl.title)) return false
        val query = buildSearchQueryForVideo(dl.title)
        return query.length >= 4
    }

    private suspend fun enrichSingleDownload(
        context: Context,
        dl: DownloadEntity,
        localPool: List<RecognizedVideoCandidate>,
        allowOnlineLookup: Boolean,
        onlineSearcher: suspend (String) -> List<RecognizedVideoCandidate>
    ): Triple<DownloadEntity, DownloadEntity, Boolean> {
        val rawTitle = dl.title
        val cleanTitle = DownloadFolderManager.cleanRecognizedVideoTitle(rawTitle)
        val existingChannel = sanitizeChannelName(dl.channelName)
        var effectiveDurFormatted = dl.durationFormatted.takeIf { LocalMediaScanner.isValidDurationLabel(it) }.orEmpty()
        var effectiveDurSec = DownloadFolderManager.parseDurationToSeconds(effectiveDurFormatted)

        var embeddedPublisher = ""
        if ((effectiveDurSec <= 0 || existingChannel.isBlank()) && dl.localFilePath.isNotBlank()) {
            val meta = runCatching {
                LocalMediaScanner.extractEmbeddedMetadata(context, dl.localFilePath)
            }.getOrNull()
            if (meta != null) {
                if (meta.durationMs > 0L) {
                    effectiveDurSec = (meta.durationMs / 1000L).toInt().coerceAtLeast(1)
                    if (effectiveDurFormatted.isBlank()) {
                        effectiveDurFormatted = LocalMediaScanner.formatDuration(meta.durationMs)
                    }
                }
                embeddedPublisher = sanitizeChannelName(meta.publisherName)
            }
        }

        val ytIdHint = dl.youtubeVideoId.trim().ifBlank {
            DownloadFolderManager.extractYouTubeIdFromFilename(dl.localFilePath)
                ?: DownloadFolderManager.extractYouTubeIdFromFilename(rawTitle)
                ?: ""
        }

        // Step A: Local candidate pool match
        var matched = findBestCandidateMatch(
            rawTitle = rawTitle,
            durationSec = effectiveDurSec,
            knownYoutubeId = ytIdHint,
            candidates = localPool
        )

        // Step B: Online YouTube recognition fallback (crucial after clearing app data!)
        val stillMissingCoreInfo = matched == null ||
            matched.videoId.isBlank() ||
            isGenericChannelLabel(matched.channelName) ||
            matched.thumbnailUrl.isBlank()

        if (allowOnlineLookup && stillMissingCoreInfo) {
            val onlineMatch = lookupOnlineCandidate(
                rawTitle = rawTitle,
                durationSec = effectiveDurSec,
                knownYoutubeId = ytIdHint,
                onlineSearcher = onlineSearcher
            )
            if (onlineMatch != null) {
                matched = onlineMatch
            }
        }

        val resolvedTitle = resolveRestoredTitle(rawTitle, matched)
        val resolvedYtId = matched?.videoId?.takeIf { it.isNotBlank() } ?: ytIdHint
        val resolvedChannel = sanitizeChannelName(matched?.channelName)
            .ifBlank { existingChannel }
            .ifBlank { embeddedPublisher }
        val resolvedThumbUrl = matched?.thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: dl.thumbnailUrl.takeIf { it.isNotBlank() }
            ?: if (resolvedYtId.isNotBlank()) "https://i.ytimg.com/vi/$resolvedYtId/hqdefault.jpg" else ""
        val resolvedDuration = effectiveDurFormatted.ifBlank {
            matched?.durationFormatted?.takeIf { LocalMediaScanner.isValidDurationLabel(it) }.orEmpty()
        }
        val resolvedSourceUrl = if (resolvedYtId.isNotBlank()) {
            "https://www.youtube.com/watch?v=$resolvedYtId"
        } else {
            dl.sourceUrl
        }
        val resolvedQuality = dl.downloadQuality.takeIf {
            it.isNotBlank() && !it.equals("LOCAL", ignoreCase = true)
        } ?: "HIGH"
        val resolvedIsShort = dl.isShort || (matched?.isShort == true)

        val newlyMatchedRemote = resolvedThumbUrl.startsWith("http", ignoreCase = true) &&
            (dl.thumbnailUrl != resolvedThumbUrl || dl.youtubeVideoId != resolvedYtId)
        val existingThumbValid = isValidLocalFile(dl.thumbnailLocalPath)
        var resolvedThumbLocalPath = if (existingThumbValid) dl.thumbnailLocalPath else ""

        if (!existingThumbValid || newlyMatchedRemote) {
            val downloadedThumb = runCatching {
                DownloadEngineManager.downloadOrExtractThumbnail(
                    context = context,
                    downloadId = dl.downloadId,
                    remoteThumbUrl = resolvedThumbUrl,
                    ytId = resolvedYtId,
                    videoFilePathIfReady = if (dl.downloadType != DownloadType.AUDIO_ONLY.name) dl.localFilePath else null,
                    forceReplaceWithRemote = newlyMatchedRemote
                )
            }.getOrNull()
            if (!downloadedThumb.isNullOrBlank() && isValidLocalFile(downloadedThumb)) {
                resolvedThumbLocalPath = downloadedThumb
            }
        }

        val updated = dl.copy(
            title = resolvedTitle,
            channelName = resolvedChannel,
            youtubeVideoId = resolvedYtId,
            thumbnailUrl = resolvedThumbUrl,
            thumbnailLocalPath = resolvedThumbLocalPath,
            durationFormatted = resolvedDuration,
            sourceUrl = resolvedSourceUrl,
            downloadQuality = resolvedQuality,
            isShort = resolvedIsShort
        )
        val changed = updated != dl
        return Triple(dl, updated, changed)
    }

    private data class EnrichedLocalMeta(
        val displayName: String,
        val publisherName: String,
        val thumbnailLocalPath: String,
        val durationMs: Long,
        val durationFormatted: String
    )

    private suspend fun enrichSingleLocalFile(
        context: Context,
        file: LocalFileEntity,
        localPool: List<RecognizedVideoCandidate>,
        allowOnlineLookup: Boolean,
        onlineSearcher: suspend (String) -> List<RecognizedVideoCandidate>
    ): Pair<LocalFileEntity, EnrichedLocalMeta?> {
        val rawTitle = file.displayName
        val existingChannel = sanitizeChannelName(file.publisherName)
        var effectiveDurMs = file.durationMs
        var effectiveDurFormatted = file.durationFormatted.takeIf { LocalMediaScanner.isValidDurationLabel(it) }.orEmpty()
        var embeddedPublisher = ""

        if (effectiveDurMs <= 0L || existingChannel.isBlank()) {
            val meta = runCatching {
                LocalMediaScanner.extractEmbeddedMetadata(context, file.uriString)
            }.getOrNull()
            if (meta != null) {
                if (meta.durationMs > 0L) {
                    effectiveDurMs = meta.durationMs
                    if (effectiveDurFormatted.isBlank()) {
                        effectiveDurFormatted = LocalMediaScanner.formatDuration(meta.durationMs)
                    }
                }
                embeddedPublisher = sanitizeChannelName(meta.publisherName)
            }
        }

        val effectiveDurSec = if (effectiveDurMs > 0L) {
            (effectiveDurMs / 1000L).toInt()
        } else {
            DownloadFolderManager.parseDurationToSeconds(effectiveDurFormatted)
        }
        val ytIdHint = DownloadFolderManager.extractYouTubeIdFromFilename(file.folderPath)
            ?: DownloadFolderManager.extractYouTubeIdFromFilename(rawTitle)
            ?: ""

        var matched = findBestCandidateMatch(
            rawTitle = rawTitle,
            durationSec = effectiveDurSec,
            knownYoutubeId = ytIdHint,
            candidates = localPool
        )

        if (allowOnlineLookup && (matched == null || isGenericChannelLabel(matched.channelName) || matched.thumbnailUrl.isBlank())) {
            val onlineMatch = lookupOnlineCandidate(
                rawTitle = rawTitle,
                durationSec = effectiveDurSec,
                knownYoutubeId = ytIdHint,
                onlineSearcher = onlineSearcher
            )
            if (onlineMatch != null) {
                matched = onlineMatch
            }
        }

        val resolvedTitle = resolveRestoredTitle(rawTitle, matched)
        val resolvedChannel = sanitizeChannelName(matched?.channelName)
            .ifBlank { existingChannel }
            .ifBlank { embeddedPublisher }
        val resolvedYtId = matched?.videoId?.takeIf { it.isNotBlank() } ?: ytIdHint
        val resolvedThumbUrl = matched?.thumbnailUrl?.takeIf { it.isNotBlank() }
            ?: if (resolvedYtId.isNotBlank()) "https://i.ytimg.com/vi/$resolvedYtId/hqdefault.jpg" else ""
        val resolvedDurFormatted = effectiveDurFormatted.ifBlank {
            matched?.durationFormatted?.takeIf { LocalMediaScanner.isValidDurationLabel(it) }.orEmpty()
        }
        val resolvedDurMs = if (effectiveDurMs > 0L) {
            effectiveDurMs
        } else {
            DownloadFolderManager.parseDurationToSeconds(resolvedDurFormatted) * 1000L
        }

        val isAudioLocal = LocalMediaScanner.resolveEntityMediaType(file) == "AUDIO"
        val mediaSourcePath = file.folderPath.takeIf { it.startsWith("/") && File(it).exists() } ?: file.uriString
        val hasOwnEmbeddedArtwork = !isAudioLocal &&
            com.example.data.local.LocalMediaThumbnailHelper.hasOriginalEmbeddedOrSidecarArtwork(context, mediaSourcePath)

        val hadThumb = isValidLocalFile(file.thumbnailLocalPath)
        val hasRemoteThumbAlready = hadThumb && file.thumbnailLocalPath.contains("_remote_")
        val hasVerifiedMatchThumb = resolvedThumbUrl.startsWith("http", ignoreCase = true)
        var resolvedThumbPath = if (hadThumb) file.thumbnailLocalPath else ""

        // Priority 1: Original embedded cover artwork inside the local video itself (never overwrite with guessed remote)
        if (hasOwnEmbeddedArtwork && (!hadThumb || hasRemoteThumbAlready)) {
            val origThumbId = "local_orig_${sanitizeIdForFile(file.id)}"
            val savedOrig = runCatching {
                DownloadEngineManager.downloadOrExtractThumbnail(
                    context = context,
                    downloadId = origThumbId,
                    remoteThumbUrl = "",
                    ytId = "",
                    videoFilePathIfReady = mediaSourcePath,
                    forceReplaceWithRemote = false,
                    isAudioOnly = false
                )
            }.getOrNull()
            if (!savedOrig.isNullOrBlank() && isValidLocalFile(savedOrig)) {
                resolvedThumbPath = savedOrig
            }
        } else if (hasVerifiedMatchThumb && (!hadThumb || !hasRemoteThumbAlready)) {
            // Priority 2: Verified high-confidence match with original online video -> use its authentic thumbnail
            val remoteThumbId = "local_remote_${sanitizeIdForFile("${file.id}_$resolvedYtId")}"
            val savedThumb = runCatching {
                DownloadEngineManager.downloadOrExtractThumbnail(
                    context = context,
                    downloadId = remoteThumbId,
                    remoteThumbUrl = resolvedThumbUrl,
                    ytId = resolvedYtId,
                    videoFilePathIfReady = mediaSourcePath,
                    forceReplaceWithRemote = true,
                    isAudioOnly = isAudioLocal
                )
            }.getOrNull()
            if (!savedThumb.isNullOrBlank() && isValidLocalFile(savedThumb)) {
                resolvedThumbPath = savedThumb
            }
        } else if (!hasVerifiedMatchThumb && (!hadThumb || hasRemoteThumbAlready)) {
            // Priority 3: No original/matched thumbnail (or repairing a previously wrong `_remote_` thumbnail)
            // -> extract clear midpoint/informative frame directly from this exact video file!
            if (hasRemoteThumbAlready) {
                runCatching { File(file.thumbnailLocalPath).delete() }
                resolvedThumbPath = ""
            }
            val midThumbId = "local_mid_${sanitizeIdForFile(file.id)}"
            val savedMid = runCatching {
                DownloadEngineManager.downloadOrExtractThumbnail(
                    context = context,
                    downloadId = midThumbId,
                    remoteThumbUrl = "",
                    ytId = "",
                    videoFilePathIfReady = mediaSourcePath,
                    forceReplaceWithRemote = false,
                    isAudioOnly = isAudioLocal
                )
            }.getOrNull()
            if (!savedMid.isNullOrBlank() && isValidLocalFile(savedMid)) {
                resolvedThumbPath = savedMid
            }
        }

        val changed = resolvedTitle != file.displayName ||
            resolvedChannel != file.publisherName ||
            resolvedThumbPath != file.thumbnailLocalPath ||
            resolvedDurMs != file.durationMs ||
            resolvedDurFormatted != file.durationFormatted

        return if (changed) {
            file to EnrichedLocalMeta(
                displayName = resolvedTitle,
                publisherName = resolvedChannel,
                thumbnailLocalPath = resolvedThumbPath,
                durationMs = resolvedDurMs,
                durationFormatted = resolvedDurFormatted
            )
        } else {
            file to null
        }
    }

    private suspend fun lookupOnlineCandidate(
        rawTitle: String?,
        durationSec: Int,
        knownYoutubeId: String?,
        onlineSearcher: suspend (String) -> List<RecognizedVideoCandidate>
    ): RecognizedVideoCandidate? {
        val primaryQuery = buildSearchQueryForVideo(rawTitle)
        if (primaryQuery.length < 3) return null
        val normKey = DownloadFolderManager.normalizeTitleForMatch(primaryQuery)
        if (normKey.isBlank() || normKey in completedOnlineKeys) return null

        val primaryResult = runOnlineQuerySafely(primaryQuery, onlineSearcher)
        if (primaryResult != null) {
            val match = findBestCandidateMatch(
                rawTitle = rawTitle,
                durationSec = durationSec,
                knownYoutubeId = knownYoutubeId,
                candidates = primaryResult
            )
            if (match != null) {
                completedOnlineKeys.add(normKey)
                return match
            }

            // If filename was truncated at 44 chars, retry once dropping the last potentially cut word
            val fallbackQuery = buildTruncatedFallbackQuery(primaryQuery)
            if (fallbackQuery != null) {
                val fallbackResult = runOnlineQuerySafely(fallbackQuery, onlineSearcher)
                if (fallbackResult != null) {
                    val fallbackMatch = findBestCandidateMatch(
                        rawTitle = rawTitle,
                        durationSec = durationSec,
                        knownYoutubeId = knownYoutubeId,
                        candidates = fallbackResult
                    )
                    completedOnlineKeys.add(normKey)
                    return fallbackMatch
                }
            }

            if (primaryResult.isNotEmpty()) {
                completedOnlineKeys.add(normKey)
            }
        }
        return null
    }

    private suspend fun runOnlineQuerySafely(
        query: String,
        onlineSearcher: suspend (String) -> List<RecognizedVideoCandidate>
    ): List<RecognizedVideoCandidate>? {
        return onlineSemaphore.withPermit {
            runCatching { onlineSearcher(query) }
                .onFailure { err ->
                    Log.w(TAG, "Online video recognition skipped for '$query': ${err.message}")
                }
                .getOrNull()
        }
    }

    private suspend fun fetchOnlineRecognitionCandidates(query: String): List<RecognizedVideoCandidate> {
        val results = OfficialChannelFeedService.searchVideosForRecognition(query, limit = 8)
        return results.map { item ->
            RecognizedVideoCandidate(
                videoId = item.videoId.trim(),
                title = item.title.trim(),
                channelName = sanitizeChannelName(item.channelName),
                thumbnailUrl = item.thumbnailUrl.trim().ifBlank {
                    if (item.videoId.isNotBlank()) "https://i.ytimg.com/vi/${item.videoId.trim()}/hqdefault.jpg" else ""
                },
                durationFormatted = item.durationText.trim(),
                durationSeconds = DownloadFolderManager.parseDurationToSeconds(item.durationText),
                isShort = item.isShort
            )
        }
    }

    private data class DiscoveredFullVideo(
        val uriOrPath: String,
        val rawFilePath: String,
        val displayName: String,
        val sizeBytes: Long,
        val sizeFormatted: String,
        val modifiedMs: Long,
        val durationMs: Long,
        val durationFormatted: String,
        val publisherName: String,
        val thumbnailLocalPath: String
    )

    /**
     * Discovers all existing `_full_video` files (from `local_files`, public `Download/Video`,
     * app external downloads, and MediaStore) and promotes any that are not yet tracked in
     * `downloads` into standard `COMPLETED` `FULL_VIDEO` download records.
     *
     * This ensures that after clearing app data and reopening the app, previously downloaded
     * `_full_video` videos reappear automatically in Downloads just like before.
     */
    private suspend fun promoteDiscoveredFullVideosToDownloads(
        context: Context,
        dao: AppDao
    ): Int {
        val rawExistingDownloads = runCatching { dao.getAllDownloadsOnce() }.getOrDefault(emptyList())
        // Prune any completed FULL_VIDEO DB rows pointing outside the app's Video folder
        // (or pointing to internal filesDir/Video files that were physically removed/moved out).
        // Removes only the DB entry, never deletes any user file on disk.
        val internalVideoDirPrefix = File(context.applicationContext.filesDir, "Video")
            .absolutePath.replace('\\', '/') + "/"
        val staleExternalIds = rawExistingDownloads
            .filter { dl ->
                if (!DownloadFolderManager.isDownloadVideoAllowedInDownloads(
                        context = context,
                        downloadType = dl.downloadType,
                        status = dl.status,
                        localFilePath = dl.localFilePath,
                        folderName = dl.folderName
                    )
                ) {
                    true
                } else if (dl.downloadType != DownloadType.AUDIO_ONLY.name &&
                    (dl.status.isBlank() || dl.status == DownloadStatus.COMPLETED.name) &&
                    !DownloadFolderManager.isContentUri(dl.localFilePath)
                ) {
                    val normalizedPath = dl.localFilePath.trim().removePrefix("file://").replace('\\', '/')
                    normalizedPath.startsWith(internalVideoDirPrefix, ignoreCase = true) &&
                        !File(normalizedPath).exists()
                } else {
                    false
                }
            }
            .map { it.downloadId }
            .toSet()
        staleExternalIds.forEach { staleId ->
            runCatching { dao.deleteDownload(staleId) }
        }
        val existingDownloads = rawExistingDownloads.filterNot { it.downloadId in staleExternalIds }
        val trackedPaths = HashSet<String>()
        val trackedNormKeys = HashSet<String>()

        existingDownloads.forEach { dl ->
            val raw = dl.localFilePath.trim()
            if (raw.isNotBlank()) {
                trackedPaths.add(raw)
                trackedPaths.add(DownloadFolderManager.toPlayableUriString(raw))
                val fileNameLeaf = raw.substringAfterLast('/').substringAfterLast('\\')
                if (fileNameLeaf.isNotBlank()) {
                    trackedPaths.add(fileNameLeaf.lowercase())
                }
            }
            val normTitle = DownloadFolderManager.normalizeTitleForMatch(dl.title)
            if (normTitle.isNotBlank() && dl.totalBytes > 0L) {
                trackedNormKeys.add("$normTitle|${dl.totalBytes}")
            }
        }

        val discovered = linkedMapOf<String, DiscoveredFullVideo>()

        // Source A: `local_files` table — strictly restricted to files inside the app's Video folder
        val localFiles = runCatching { dao.getAllLocalFilesOnce() }.getOrDefault(emptyList())
        for (lf in localFiles) {
            if (lf.id.startsWith("dl_local_")) continue
            val isFullVideo = DownloadFolderManager.hasFullVideoSuffix(lf.displayName) ||
                DownloadFolderManager.hasFullVideoSuffix(lf.folderPath) ||
                DownloadFolderManager.hasFullVideoSuffix(lf.uriString)
            if (!isFullVideo) continue

            val pathToCheck = lf.folderPath.trim().ifBlank { lf.uriString.trim() }
            if (!DownloadFolderManager.isPathInAppVideoSubfolder(context, pathToCheck, lf.folderName)) {
                continue
            }

            val canonicalUri = lf.uriString.trim().ifBlank {
                DownloadFolderManager.toPlayableUriString(lf.folderPath)
            }
            if (canonicalUri.isBlank()) continue
            discovered.putIfAbsent(
                canonicalUri,
                DiscoveredFullVideo(
                    uriOrPath = canonicalUri,
                    rawFilePath = lf.folderPath.takeIf { it.startsWith("/") }.orEmpty(),
                    displayName = lf.displayName.ifBlank {
                        lf.folderPath.substringAfterLast('/').ifBlank { "فيديو" }
                    },
                    sizeBytes = lf.sizeBytes.coerceAtLeast(0L),
                    sizeFormatted = lf.sizeFormatted.ifBlank {
                        DownloadFolderManager.formatFileSize(lf.sizeBytes)
                    },
                    modifiedMs = lf.dateModified.takeIf { it > 0L } ?: lf.addedAt,
                    durationMs = lf.durationMs.coerceAtLeast(0L),
                    durationFormatted = lf.durationFormatted,
                    publisherName = sanitizeChannelName(lf.publisherName),
                    thumbnailLocalPath = lf.thumbnailLocalPath
                )
            )
        }

        // Source B: Direct scan of MediaStore Video & Downloads — strictly inside the app's Video folder
        collectMediaStoreFullVideos(context).forEach { entry ->
            discovered.putIfAbsent(entry.uriOrPath, entry)
        }

        // Source C: Readable app Video download directories only (never generic Downloads root or other folders)
        collectFileSystemFullVideos(context).forEach { entry ->
            val playableUri = DownloadFolderManager.toPlayableUriString(entry.uriOrPath)
            if (!discovered.containsKey(playableUri) && !discovered.containsKey(entry.uriOrPath)) {
                discovered[playableUri] = entry
            }
        }

        var promoted = 0
        for (item in discovered.values) {
            val playableUri = DownloadFolderManager.toPlayableUriString(item.uriOrPath)
            val leafName = (item.rawFilePath.ifBlank { item.displayName })
                .substringAfterLast('/').substringAfterLast('\\').lowercase()
            val normTitle = DownloadFolderManager.normalizeTitleForMatch(item.displayName)
            val normSizeKey = if (normTitle.isNotBlank() && item.sizeBytes > 0L) "$normTitle|${item.sizeBytes}" else ""

            val alreadyTracked = item.uriOrPath in trackedPaths ||
                playableUri in trackedPaths ||
                (item.rawFilePath.isNotBlank() && item.rawFilePath in trackedPaths) ||
                (leafName.isNotBlank() && DownloadFolderManager.hasFullVideoSuffix(leafName) && leafName in trackedPaths) ||
                (normSizeKey.isNotBlank() && normSizeKey in trackedNormKeys)

            if (alreadyTracked) continue

            val downloadId = DownloadFolderManager.buildRecognizedFullVideoDownloadId(playableUri)
            if (existingDownloads.any { it.downloadId == downloadId }) continue

            val cleanTitle = DownloadFolderManager.cleanRecognizedVideoTitle(item.displayName)
            val ytIdFromName = DownloadFolderManager.extractYouTubeIdFromFilename(item.displayName)
                ?: DownloadFolderManager.extractYouTubeIdFromFilename(item.rawFilePath)
                ?: ""
            val durFormatted = item.durationFormatted.takeIf { LocalMediaScanner.isValidDurationLabel(it) }
                ?: if (item.durationMs > 0L) LocalMediaScanner.formatDuration(item.durationMs) else ""

            val storedPath = item.rawFilePath.takeIf { it.isNotBlank() && File(it).exists() } ?: playableUri
            val probedMeta = runCatching {
                LocalMediaScanner.extractEmbeddedMetadata(context, playableUri)
            }.getOrNull()
            val effDurMs = item.durationMs.takeIf { it > 0L } ?: (probedMeta?.durationMs ?: 0L)
            val effDurSec = (effDurMs / 1000L).toInt().coerceAtLeast(0).takeIf { it > 0 }
                ?: DownloadFolderManager.parseDurationToSeconds(durFormatted)
            val probedW = probedMeta?.widthPx ?: 0
            val probedH = probedMeta?.heightPx ?: 0
            val isReelVideo = when {
                probedW > 0 && probedH > probedW -> true
                probedW > 0 && probedH > 0 && probedW > probedH -> false
                else -> effDurSec in 1..60
            }
            val newEntity = DownloadEntity(
                downloadId = downloadId,
                songId = if (ytIdFromName.isNotBlank()) "yt_$ytIdFromName" else "dl_song_${downloadId.removePrefix(DownloadFolderManager.RECOGNIZED_FULL_VIDEO_DOWNLOAD_ID_PREFIX)}",
                title = cleanTitle,
                downloadType = DownloadType.FULL_VIDEO.name,
                fileSizeFormatted = item.sizeFormatted.ifBlank { DownloadFolderManager.formatFileSize(item.sizeBytes) },
                downloadedAt = item.modifiedMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
                durationFormatted = durFormatted.ifBlank {
                    if (effDurMs > 0L) LocalMediaScanner.formatDuration(effDurMs) else ""
                },
                localFilePath = storedPath,
                status = DownloadStatus.COMPLETED.name,
                progressPercent = 100,
                downloadedBytes = item.sizeBytes,
                totalBytes = item.sizeBytes,
                sourceUrl = if (ytIdFromName.isNotBlank()) "https://www.youtube.com/watch?v=$ytIdFromName" else playableUri,
                youtubeVideoId = ytIdFromName,
                thumbnailUrl = if (ytIdFromName.isNotBlank()) "https://i.ytimg.com/vi/$ytIdFromName/hqdefault.jpg" else "",
                thumbnailLocalPath = item.thumbnailLocalPath.takeIf { isValidLocalFile(it) }.orEmpty(),
                downloadQuality = "HIGH",
                errorMessage = "",
                isShort = isReelVideo,
                channelName = item.publisherName,
                folderName = "${DownloadFolderManager.resolveAppFolderName(context)} / ${DownloadFolderManager.VIDEO_SUBFOLDER_NAME}"
            )
            runCatching {
                dao.saveDownload(newEntity)
                trackedPaths.add(storedPath)
                trackedPaths.add(playableUri)
                if (normSizeKey.isNotBlank()) trackedNormKeys.add(normSizeKey)
                promoted++
            }
        }

        return promoted
    }

    private fun collectMediaStoreFullVideos(context: Context): List<DiscoveredFullVideo> {
        val results = mutableListOf<DiscoveredFullVideo>()
        val resolver = context.contentResolver

        // 1. MediaStore.Video — strictly filter by app Video folder via RELATIVE_PATH (API 29+) or DATA (< 29)
        runCatching {
            @Suppress("DEPRECATION")
            val pathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.MediaColumns.RELATIVE_PATH
            } else {
                MediaStore.MediaColumns.DATA
            }
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.DATE_MODIFIED,
                MediaStore.Video.Media.ARTIST,
                pathColumn
            )
            val selection = "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
            val args = arrayOf("%full_video%")
            resolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.Video.Media._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val durIdx = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val modIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val artistIdx = cursor.getColumnIndex(MediaStore.Video.Media.ARTIST)
                val pathIdx = cursor.getColumnIndex(pathColumn)

                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)?.trim().orEmpty()
                    if (!DownloadFolderManager.hasFullVideoSuffix(name)) continue
                    val folderOrFilePath = (if (pathIdx >= 0) cursor.getString(pathIdx) else null)?.trim().orEmpty()
                    val inAppVideoFolder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        DownloadFolderManager.isDirectoryPathInAppVideoSubfolder(context, folderOrFilePath)
                    } else {
                        DownloadFolderManager.isPathInAppVideoSubfolder(context, folderOrFilePath)
                    }
                    if (!inAppVideoFolder) continue
                    val sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                    if (sizeBytes == 0L) continue
                    val durMs = if (durIdx >= 0) cursor.getLong(durIdx).coerceAtLeast(0L) else 0L
                    val modSec = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                    val modMs = if (modSec > 0L) modSec * 1000L else System.currentTimeMillis()
                    val artist = sanitizeChannelName(if (artistIdx >= 0) cursor.getString(artistIdx) else null)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id).toString()
                    results.add(
                        DiscoveredFullVideo(
                            uriOrPath = contentUri,
                            rawFilePath = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) folderOrFilePath else "",
                            displayName = name,
                            sizeBytes = sizeBytes,
                            sizeFormatted = DownloadFolderManager.formatFileSize(sizeBytes),
                            modifiedMs = modMs,
                            durationMs = durMs,
                            durationFormatted = if (durMs > 0L) LocalMediaScanner.formatDuration(durMs) else "",
                            publisherName = artist,
                            thumbnailLocalPath = ""
                        )
                    )
                }
            }
        }

        // 2. MediaStore.Downloads (API 29+) — strictly filter by app Video folder via RELATIVE_PATH
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val projection = arrayOf(
                    MediaStore.Downloads._ID,
                    MediaStore.Downloads.DISPLAY_NAME,
                    MediaStore.Downloads.SIZE,
                    MediaStore.Downloads.DATE_MODIFIED,
                    MediaStore.MediaColumns.RELATIVE_PATH
                )
                val selection = "${MediaStore.Downloads.DISPLAY_NAME} LIKE ?"
                val args = arrayOf("%full_video%")
                resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    args,
                    "${MediaStore.Downloads.DATE_MODIFIED} DESC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(MediaStore.Downloads._ID)
                    val nameIdx = cursor.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(MediaStore.Downloads.SIZE)
                    val modIdx = cursor.getColumnIndex(MediaStore.Downloads.DATE_MODIFIED)
                    val relIdx = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)

                    while (cursor.moveToNext()) {
                        val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                        val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)?.trim().orEmpty()
                        if (!DownloadFolderManager.hasFullVideoSuffix(name)) continue
                        val relPath = (if (relIdx >= 0) cursor.getString(relIdx) else null)?.trim().orEmpty()
                        if (!DownloadFolderManager.isDirectoryPathInAppVideoSubfolder(context, relPath)) continue
                        val sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                        if (sizeBytes == 0L) continue
                        val modSec = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                        val modMs = if (modSec > 0L) modSec * 1000L else System.currentTimeMillis()
                        val contentUri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id).toString()
                        results.add(
                            DiscoveredFullVideo(
                                uriOrPath = contentUri,
                                rawFilePath = "",
                                displayName = name,
                                sizeBytes = sizeBytes,
                                sizeFormatted = DownloadFolderManager.formatFileSize(sizeBytes),
                                modifiedMs = modMs,
                                durationMs = 0L,
                                durationFormatted = "",
                                publisherName = "",
                                thumbnailLocalPath = ""
                            )
                        )
                    }
                }
            }
        }

        return results
    }

    private fun collectFileSystemFullVideos(context: Context): List<DiscoveredFullVideo> {
        val results = mutableListOf<DiscoveredFullVideo>()
        val appNames = DownloadFolderManager.candidateAppFolderNames(context)
        val videoSubNames = listOf(DownloadFolderManager.VIDEO_SUBFOLDER_NAME, "Video")
        val candidateDirs = buildList {
            add(File(context.applicationContext.filesDir, "Video"))
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { base ->
                add(File(base, "Video"))
                appNames.forEach { appName ->
                    val appSub = File(base, appName)
                    videoSubNames.forEach { leaf -> add(File(appSub, leaf)) }
                }
            }
            runCatching {
                @Suppress("DEPRECATION")
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            }.getOrNull()?.let { pubDl ->
                add(File(pubDl, "Video"))
                appNames.forEach { appName ->
                    val appSub = File(pubDl, appName)
                    videoSubNames.forEach { leaf -> add(File(appSub, leaf)) }
                }
            }
        }.distinctBy { it.absolutePath }

        for (dir in candidateDirs) {
            if (!dir.exists() || !dir.isDirectory || !dir.canRead()) continue
            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (!child.isFile || child.length() <= 0L) continue
                val name = child.name.trim()
                if (!DownloadFolderManager.hasFullVideoSuffix(name)) continue
                val uriStr = Uri.fromFile(child).toString()
                results.add(
                    DiscoveredFullVideo(
                        uriOrPath = uriStr,
                        rawFilePath = child.absolutePath,
                        displayName = name,
                        sizeBytes = child.length(),
                        sizeFormatted = DownloadFolderManager.formatFileSize(child.length()),
                        modifiedMs = child.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis(),
                        durationMs = 0L,
                        durationFormatted = "",
                        publisherName = "",
                        thumbnailLocalPath = ""
                    )
                )
            }
        }
        return results
    }

    private fun isValidLocalFile(path: String?): Boolean {
        val clean = path?.trim().orEmpty()
        if (clean.isBlank()) return false
        val f = File(clean)
        return f.exists() && f.length() > 64L
    }

    private fun sanitizeIdForFile(id: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-1")
            .digest(id.toByteArray(Charsets.UTF_8))
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }
}
