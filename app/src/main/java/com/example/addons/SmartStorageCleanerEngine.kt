package com.example.addons

import android.content.Context
import com.example.data.DownloadFolderManager
import com.example.data.cache.AppCacheManager
import com.example.data.cache.SessionVideoCacheManager
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaScanner
import com.example.data.local.LocalMediaThumbnailHelper
import com.example.model.DownloadStatus
import com.example.model.DownloadedMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

data class CleanerCacheBreakdown(
    val imageDiskCacheBytes: Long = 0L,
    val httpDiskCacheBytes: Long = 0L,
    val sessionStreamCacheBytes: Long = 0L,
    val localThumbCacheBytes: Long = 0L
) {
    val totalCacheBytes: Long
        get() = imageDiskCacheBytes + httpDiskCacheBytes + sessionStreamCacheBytes + localThumbCacheBytes
}

data class CleanerMediaCandidate(
    val id: String,
    val title: String,
    val folderName: String,
    val mediaType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val durationFormatted: String,
    val sizeFormatted: String,
    val sourceOrigin: MediaSourceOrigin,
    val isRecommendedToKeep: Boolean = false,
    val localFilePath: String = "",
    val uriString: String = "",
    val thumbnailPath: String = "",
    val youtubeVideoId: String = ""
)

data class DuplicateMediaGroup(
    val groupKey: String,
    val displayTitle: String,
    val items: List<CleanerMediaCandidate>,
    val reclaimableBytes: Long
)

data class StorageCleanupReport(
    val cacheBreakdown: CleanerCacheBreakdown = CleanerCacheBreakdown(),
    val duplicateGroups: List<DuplicateMediaGroup> = emptyList(),
    val largeFiles: List<CleanerMediaCandidate> = emptyList(),
    val totalScannedItems: Int = 0,
    val scannedAtMs: Long = 0L
) {
    val totalDuplicateReclaimableBytes: Long
        get() = duplicateGroups.sumOf { it.reclaimableBytes }

    val totalLargeFilesBytes: Long
        get() = largeFiles.sumOf { it.sizeBytes }

    val totalQuickReclaimableBytes: Long
        get() = cacheBreakdown.totalCacheBytes + totalDuplicateReclaimableBytes
}

/**
 * Smart Storage & Duplicate Cleaner Engine (Play Policy Compliant — zero broad storage permissions).
 * Analyzes app caches, completed downloads, and already-linked local media to safely discover
 * duplicate files, large space hogs, and reclaimable temporary cache.
 */
object SmartStorageCleanerEngine {

    private const val LARGE_FILE_THRESHOLD_BYTES = 25L * 1024L * 1024L // 25 MB
    private const val FALLBACK_LARGE_THRESHOLD_BYTES = 8L * 1024L * 1024L // 8 MB if none >= 25 MB

    suspend fun analyzeStorage(
        context: Context,
        downloads: List<DownloadedMedia>,
        localFiles: List<LocalFileEntity>
    ): StorageCleanupReport = withContext(AddonIsolationRuntime.dispatcherFor(AppAddonId.SMART_STORAGE_CLEANER)) {
        val appContext = context.applicationContext
        val cacheBreakdown = computeCacheBreakdown(appContext)
        val candidates = buildCandidates(downloads, localFiles)
        val duplicateGroups = detectDuplicateGroups(candidates)
        val largeFiles = detectLargeFiles(candidates)
        StorageCleanupReport(
            cacheBreakdown = cacheBreakdown,
            duplicateGroups = duplicateGroups,
            largeFiles = largeFiles,
            totalScannedItems = candidates.size,
            scannedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun clearAllTemporaryCaches(context: Context): Long = withContext(AddonIsolationRuntime.dispatcherFor(AppAddonId.SMART_STORAGE_CLEANER)) {
        val appContext = context.applicationContext
        val beforeBytes = computeCacheBreakdown(appContext).totalCacheBytes
        runCatching { SessionVideoCacheManager.clearAllSessionCache(appContext) }
        runCatching { AppCacheManager.clearSessionMediaCache(appContext) }
        runCatching { AppCacheManager.trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) }
        runCatching { deleteDirectoryContentsSafe(File(appContext.cacheDir, "coil_image_cache")) }
        runCatching { deleteDirectoryContentsSafe(File(appContext.cacheDir, "http_shared_cache")) }
        runCatching { deleteDirectoryContentsSafe(File(appContext.cacheDir, "feed_http_cache")) }
        runCatching { deleteDirectoryContentsSafe(File(appContext.cacheDir, "local_media_thumbs")) }
        val afterBytes = computeCacheBreakdown(appContext).totalCacheBytes
        (beforeBytes - afterBytes).coerceAtLeast(0L)
    }

    internal fun computeCacheBreakdown(context: Context): CleanerCacheBreakdown {
        val appContext = context.applicationContext
        val imageBytes = directorySizeSafe(File(appContext.cacheDir, "coil_image_cache"))
        val httpBytes = directorySizeSafe(File(appContext.cacheDir, "http_shared_cache")) +
            directorySizeSafe(File(appContext.cacheDir, "feed_http_cache"))
        val sessionBytes = directorySizeSafe(File(appContext.cacheDir, "session_media_stream_cache")) +
            directorySizeSafe(File(appContext.cacheDir, "session_playback_cache"))
        val localThumbsBytes = directorySizeSafe(File(appContext.cacheDir, "local_media_thumbs"))
        return CleanerCacheBreakdown(
            imageDiskCacheBytes = imageBytes,
            httpDiskCacheBytes = httpBytes,
            sessionStreamCacheBytes = sessionBytes,
            localThumbCacheBytes = localThumbsBytes
        )
    }

    private fun deleteDirectoryContentsSafe(dir: File) {
        if (!dir.exists() || !dir.isDirectory) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (child in children) {
            runCatching { child.deleteRecursively() }
        }
    }

    internal fun buildCandidates(
        downloads: List<DownloadedMedia>,
        localFiles: List<LocalFileEntity>
    ): List<CleanerMediaCandidate> {
        val list = ArrayList<CleanerMediaCandidate>(downloads.size + localFiles.size)
        val seenPaths = HashSet<String>()

        downloads.filter { it.status == DownloadStatus.COMPLETED }.forEach { dl ->
            val pathKey = dl.localFilePath.trim().lowercase()
            if (pathKey.isNotBlank()) seenPaths.add(pathKey)
            val sizeBytes = resolveBytes(dl.totalBytes, dl.downloadedBytes, dl.localFilePath)
            val durSec = DownloadFolderManager.parseDurationToSeconds(dl.durationFormatted)
            val cleanTitle = DownloadFolderManager.cleanRecognizedVideoTitle(dl.title).ifBlank { dl.title }
            list.add(
                CleanerMediaCandidate(
                    id = dl.id,
                    title = cleanTitle,
                    folderName = dl.folderName.ifBlank { "التنزيلات" },
                    mediaType = if (dl.downloadType == com.example.model.DownloadType.AUDIO_ONLY) "AUDIO" else "VIDEO",
                    sizeBytes = sizeBytes,
                    durationMs = durSec * 1000L,
                    durationFormatted = dl.durationFormatted,
                    sizeFormatted = if (sizeBytes > 0L) LocalMediaScanner.formatFileSize(sizeBytes) else dl.fileSizeFormatted,
                    sourceOrigin = MediaSourceOrigin.DOWNLOADS,
                    localFilePath = dl.localFilePath,
                    uriString = DownloadFolderManager.toPlayableUriString(dl.localFilePath),
                    thumbnailPath = dl.thumbnailLocalPath,
                    youtubeVideoId = dl.youtubeVideoId
                )
            )
        }

        localFiles.forEach { file ->
            val pathKey = file.folderPath.trim().lowercase()
            val uriKey = file.uriString.trim().lowercase()
            if ((pathKey.isNotBlank() && pathKey in seenPaths) || (uriKey.isNotBlank() && uriKey in seenPaths)) {
                return@forEach
            }
            val sizeBytes = file.sizeBytes.coerceAtLeast(0L)
            val cleanTitle = DownloadFolderManager.cleanRecognizedVideoTitle(file.displayName).ifBlank { file.displayName }
            list.add(
                CleanerMediaCandidate(
                    id = file.id,
                    title = cleanTitle,
                    folderName = file.folderName.ifBlank { "ملفات الهاتف" },
                    mediaType = if (file.mediaType.equals("AUDIO", ignoreCase = true)) "AUDIO" else "VIDEO",
                    sizeBytes = sizeBytes,
                    durationMs = file.durationMs.coerceAtLeast(0L),
                    durationFormatted = file.durationFormatted,
                    sizeFormatted = if (sizeBytes > 0L) LocalMediaScanner.formatFileSize(sizeBytes) else file.sizeFormatted,
                    sourceOrigin = MediaSourceOrigin.LOCAL_FILES,
                    localFilePath = file.folderPath,
                    uriString = file.uriString,
                    thumbnailPath = file.thumbnailLocalPath,
                    youtubeVideoId = ""
                )
            )
        }
        return list
    }

    internal fun detectDuplicateGroups(candidates: List<CleanerMediaCandidate>): List<DuplicateMediaGroup> {
        if (candidates.size < 2) return emptyList()
        val groupsMap = LinkedHashMap<String, MutableList<CleanerMediaCandidate>>()

        candidates.forEach { item ->
            val normTitle = normalizeTitleForDuplicate(item.title)
            val key = when {
                item.youtubeVideoId.isNotBlank() -> "yt:${item.youtubeVideoId.lowercase()}:${item.mediaType}"
                normTitle.length >= 4 -> "title:$normTitle:${item.mediaType}"
                item.sizeBytes >= 256L * 1024L && item.durationMs >= 3_000L -> {
                    "sig:${item.mediaType}:${item.sizeBytes / 4096L}:${item.durationMs / 1000L}"
                }
                else -> return@forEach
            }
            groupsMap.getOrPut(key) { mutableListOf() }.add(item)
        }

        val duplicateGroups = ArrayList<DuplicateMediaGroup>()
        groupsMap.forEach { (key, items) ->
            if (items.size < 2) return@forEach
            // Filter out accidental title collisions with wildly different durations (when both durations are known)
            val verified = items.filter { candidate ->
                val ref = items.first()
                if (ref.durationMs > 0L && candidate.durationMs > 0L) {
                    abs(ref.durationMs - candidate.durationMs) <= 6_000L
                } else {
                    true
                }
            }
            if (verified.size < 2) return@forEach

            // Keep the best copy (prefer Downloads or largest/highest-quality file)
            val sorted = verified.sortedWith(
                compareByDescending<CleanerMediaCandidate> { it.sourceOrigin == MediaSourceOrigin.DOWNLOADS }
                    .thenByDescending { it.sizeBytes }
            )
            val marked = sorted.mapIndexed { idx, c -> c.copy(isRecommendedToKeep = idx == 0) }
            val reclaimable = marked.drop(1).sumOf { it.sizeBytes.coerceAtLeast(0L) }
            duplicateGroups.add(
                DuplicateMediaGroup(
                    groupKey = key,
                    displayTitle = marked.first().title,
                    items = marked,
                    reclaimableBytes = reclaimable
                )
            )
        }
        return duplicateGroups.sortedByDescending { it.reclaimableBytes }
    }

    internal fun detectLargeFiles(candidates: List<CleanerMediaCandidate>): List<CleanerMediaCandidate> {
        val sortedBySize = candidates
            .filter { it.sizeBytes > 0L }
            .sortedByDescending { it.sizeBytes }
        val heavy = sortedBySize.filter { it.sizeBytes >= LARGE_FILE_THRESHOLD_BYTES }
        return if (heavy.isNotEmpty()) {
            heavy.take(40)
        } else {
            sortedBySize.filter { it.sizeBytes >= FALLBACK_LARGE_THRESHOLD_BYTES }.take(25)
        }
    }

    internal fun normalizeTitleForDuplicate(raw: String): String {
        return raw.lowercase()
            .replace(Regex("\\(\\d+\\)$"), "")
            .replace(Regex("_\\d+$"), "")
            .replace(Regex("\\.(mp4|mkv|webm|mov|m4a|mp3|aac|ogg|wav)$"), "")
            .replace(Regex("[^a-z0-9\\u0600-\\u06FF]+"), " ")
            .trim()
    }

    private fun resolveBytes(totalBytes: Long, downloadedBytes: Long, path: String): Long {
        if (totalBytes > 0L) return totalBytes
        if (downloadedBytes > 0L) return downloadedBytes
        if (path.isNotBlank() && !DownloadFolderManager.isContentUri(path)) {
            val f = File(path.removePrefix("file://"))
            if (f.exists() && f.isFile) return f.length()
        }
        return 0L
    }

    private fun directorySizeSafe(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var total = 0L
        val stack = ArrayDeque<File>()
        stack.add(dir)
        var visited = 0
        while (stack.isNotEmpty() && visited < 4000) {
            val current = stack.removeLast()
            visited++
            val children = runCatching { current.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (child.isFile) {
                    total += child.length()
                } else if (child.isDirectory) {
                    stack.add(child)
                }
            }
        }
        return total
    }
}
