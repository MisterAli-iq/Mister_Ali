package com.example.data.cache

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import com.example.data.remote.MediaStreamResolver
import com.example.media.PairedAudioRegistry
import com.example.media.PlaybackHeaderRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Ephemeral session-only video cache manager for both regular videos and Shorts.
 *
 * When the user taps any video or opens/swipes to a Short, this manager automatically downloads
 * the video (and paired DASH audio stream if present) at the selected playback quality into
 * `cacheDir/session_playback_cache/` so playback, seeking, and replays run smoothly from local
 * temporary storage — and deletes every cached file immediately upon exiting the app.
 */
object SessionVideoCacheManager {

    private const val TAG = "SessionVideoCache"
    private const val BOOST_OWNER = "session_temp_cache"
    const val SESSION_CACHE_DIR_NAME = "session_playback_cache"
    const val ROLLING_CACHE_AHEAD_MS = 90_000L // 1.5 minutes sliding window ahead of active progress position
    private const val SHORT_FULL_CACHE_THRESHOLD_MS = 95_000L // Known short clips <= 1m35s fit in one rolling window
    private const val ROLLING_CHUNK_BYTES = 384L * 1024L // 384 KB progressive slices for faster sliding downloads & instant seek re-anchor
    private const val PARALLEL_ROLLING_LANES = 4 // Up to 4 concurrent range lanes per sliding wave for fast & stable throughput
    private const val TEMP_CACHE_IO_BUFFER_BYTES = 128 * 1024 // 128 KB I/O buffer for high throughput with low RAM spikes
    private const val MIN_BYTES_FOR_PARALLEL_TEMP_CACHE = 512L * 1024L // Accelerate short/full temp caching with parallel connections from 512 KB+
    private const val FAST_START_HEADER_BYTES = 256L * 1024L // 256 KB container header burst (moov/ftyp/init)
    private const val FAST_START_BURST_BYTES = 512L * 1024L // 512 KB immediate burst at active start position
    private const val LOCK_FREE_READER_LEAD_MS = 4_000L // Start deferred rolling writer 4s ahead of ExoPlayer read head to prevent SimpleCache span-lock stalls
    private const val FIRST_FRAME_DEFER_SAFETY_TIMEOUT_MS = 1_500L // Safety ceiling so deferred caching still runs if playback starts paused
    private const val MAX_SESSION_CACHE_BYTES = 640L * 1024L * 1024L // 640 MB max ephemeral session budget
    private const val MIN_VALID_MEDIA_BYTES = 4_096L // Reject tiny HTML/error stubs
    private const val CHUNK_SIZE_BYTES = 4L * 1024L * 1024L // 4 MB ranges bypass YouTube single-GET throttling
    private const val MAX_SINGLE_FILE_BYTES = 350L * 1024L * 1024L // Safety cap for ultra-long 4K streams
    private const val FALLBACK_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    data class CachedSessionMedia(
        val cacheKey: String,
        val videoFilePath: String,
        val videoUri: String,
        val pairedAudioFilePath: String? = null,
        val pairedAudioUri: String? = null,
        val qualityHeightPx: Int = 0,
        val totalBytes: Long = 0L,
        val cachedAtMs: Long = System.currentTimeMillis()
    )

    data class SessionCacheProgress(
        val cacheKey: String,
        val qualityHeightPx: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val isComplete: Boolean
    ) {
        val progressFraction: Float
            get() = when {
                isComplete -> 1f
                totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                else -> 0f
            }
    }

    /**
     * Live state of the continuous 2-minute-ahead temporary playback cache window.
     */
    data class RollingCacheState(
        val mediaKey: String,
        val qualityHeightPx: Int,
        val windowStartMs: Long,
        val cachedUntilMs: Long,
        val windowTargetEndMs: Long,
        val durationMs: Long,
        val isActivelyCaching: Boolean,
        val isFullyCached: Boolean
    ) {
        val cachedFraction: Float
            get() = when {
                isFullyCached -> 1f
                durationMs > 0L -> (cachedUntilMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                windowTargetEndMs > 0L -> (cachedUntilMs.toFloat() / windowTargetEndMs.toFloat()).coerceIn(0f, 1f)
                else -> 0f
            }
    }

    /**
     * Optional test seams allowing unit/Robolectric tests to supply deterministic bytes
     * and rolling byte-range responses without hitting external network endpoints.
     */
    @Volatile
    internal var testStreamWriterOverride: (suspend (url: String, headers: Map<String, String>, destFile: File) -> Boolean)? = null

    @Volatile
    internal var testRollingContentLengthOverride: ((url: String) -> Long?)? = null

    @Volatile
    internal var testRollingRangeWriterOverride: (suspend (url: String, startByte: Long, endByte: Long, totalBytes: Long) -> ByteArray?)? = null

    private val exceptionHandler = CoroutineExceptionHandler { _, err ->
        Log.w(TAG, "Session video cache coroutine error: ${err.message}")
    }

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    private val cacheDispatcher = Dispatchers.IO.limitedParallelism(6)
    private val scope = CoroutineScope(SupervisorJob() + cacheDispatcher + exceptionHandler)

    private val completedIndex = ConcurrentHashMap<String, CachedSessionMedia>()
    private val activeDownloads = ConcurrentHashMap<String, Deferred<CachedSessionMedia?>>()
    private val completionListeners = ConcurrentHashMap<String, MutableList<(CachedSessionMedia) -> Unit>>()
    private val streamUrlToCacheKey = ConcurrentHashMap<String, String>()
    private val qualityAliasMap = ConcurrentHashMap<String, Int>()
    private val cachedIntervalsByKey = ConcurrentHashMap<String, MutableList<LongRange>>()
    private val activeCacheKeyByMediaKey = ConcurrentHashMap<String, String>()

    @Volatile
    private var activeProtectedCacheKey: String? = null

    private val _activeCacheProgress = MutableStateFlow<SessionCacheProgress?>(null)
    val activeCacheProgress: StateFlow<SessionCacheProgress?> = _activeCacheProgress.asStateFlow()

    private val _rollingCacheState = MutableStateFlow<RollingCacheState?>(null)
    val rollingCacheState: StateFlow<RollingCacheState?> = _rollingCacheState.asStateFlow()

    private val rollingPlaybackPositionMs = AtomicLong(0L)
    private val rollingDurationMs = AtomicLong(0L)
    private val rollingPositionSignal = MutableStateFlow(0L)

    @Volatile
    private var activeRollingMediaKey: String? = null

    @Volatile
    private var activeRollingJob: Job? = null

    @Volatile
    private var activeFirstFrameReadySignal: CompletableDeferred<Unit>? = null

    /**
     * Signals that ExoPlayer has reached STATE_READY / rendered its first frame for [mediaKey],
     * immediately releasing the deferred lock-free rolling cache writer to fill +1 minute ahead.
     */
    fun notifyPlaybackFirstFrameReady(mediaKey: String? = null) {
        val currentKey = activeRollingMediaKey
        if (!mediaKey.isNullOrBlank() && !currentKey.isNullOrBlank() && currentKey != mediaKey) {
            return
        }
        activeFirstFrameReadySignal?.complete(Unit)
    }

    fun getSessionCacheDir(context: Context): File {
        val appCtx = context.applicationContext ?: context
        return File(appCtx.cacheDir, SESSION_CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    /**
     * Builds a deterministic cache key combining the media identity (YouTube video ID or source URL)
     * and the exact selected quality height in pixels.
     */
    fun buildCacheKey(mediaKey: String, qualityHeightPx: Int): String {
        val cleanMedia = mediaKey.trim().ifBlank { "unknown" }
        val normalizedH = qualityHeightPx.coerceAtLeast(0)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(cleanMedia.toByteArray(Charsets.UTF_8))
        val shortHash = digest.take(10).joinToString("") { "%02x".format(it) }
        return "svc_${shortHash}_${normalizedH}p"
    }

    fun isSessionCacheUri(uriString: String?): Boolean {
        val clean = uriString?.trim().orEmpty()
        return clean.contains("/$SESSION_CACHE_DIR_NAME/")
    }

    fun markProtectedKey(cacheKey: String?) {
        activeProtectedCacheKey = cacheKey?.trim()?.takeIf { it.isNotBlank() }
    }

    /**
     * Registers a signed CDN stream URL under a deterministic exact-quality cache key so both
     * ExoPlayer's [SimpleCache] and the priority temporary cache worker read & write the exact
     * same cached bytes for `(mediaKey, qualityHeightPx)` with zero double-downloading.
     */
    fun registerStreamQualityKey(
        streamUrl: String?,
        mediaKey: String,
        qualityHeightPx: Int,
        isAudio: Boolean = false
    ): String? {
        val cleanUrl = streamUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (mediaKey.isBlank() || AppCacheManager.isLocalMediaUri(cleanUrl)) return null
        val key = "${buildCacheKey(mediaKey, qualityHeightPx)}_${if (isAudio) "a" else "v"}"
        if (streamUrlToCacheKey.size > 1_600) {
            val keepPrefix = activeProtectedCacheKey?.let { "${it}_" }
            streamUrlToCacheKey.entries.removeIf { entry ->
                keepPrefix == null || !entry.value.startsWith(keepPrefix)
            }
        }
        streamUrlToCacheKey[cleanUrl] = key
        val normalizedUrl = OkHttpChunkedMediaDataSource.stripRangeQueryParam(cleanUrl)
        if (normalizedUrl.isNotBlank() && normalizedUrl != cleanUrl) {
            streamUrlToCacheKey[normalizedUrl] = key
        }
        return key
    }

    fun hasRegisteredStreamKey(uriString: String?): Boolean {
        val clean = uriString?.trim().orEmpty()
        if (clean.isBlank()) return false
        if (streamUrlToCacheKey.containsKey(clean)) return true
        val normalized = OkHttpChunkedMediaDataSource.stripRangeQueryParam(clean)
        return normalized.isNotBlank() && streamUrlToCacheKey.containsKey(normalized)
    }

    fun resolveStreamCacheKey(uriString: String?): String {
        val clean = uriString?.trim().orEmpty()
        if (clean.isBlank()) return ""
        streamUrlToCacheKey[clean]?.let { return it }
        val normalized = OkHttpChunkedMediaDataSource.stripRangeQueryParam(clean)
        if (normalized.isNotBlank()) {
            streamUrlToCacheKey[normalized]?.let { return it }
            return normalized
        }
        return clean
    }

    private fun recordCachedInterval(cacheKey: String, startMs: Long, endMs: Long) {
        val s = startMs.coerceAtLeast(0L)
        val e = endMs.coerceAtLeast(s)
        if (cacheKey.isBlank() || e <= s) return
        val list = cachedIntervalsByKey.computeIfAbsent(cacheKey) { mutableListOf() }
        synchronized(list) {
            list.add(s..e)
            if (list.size <= 1) return
            list.sortBy { it.first }
            val merged = ArrayList<LongRange>(list.size)
            var curStart = list[0].first
            var curEnd = list[0].last
            for (i in 1 until list.size) {
                val next = list[i]
                if (next.first <= curEnd + 2_500L) {
                    if (next.last > curEnd) curEnd = next.last
                } else {
                    merged.add(curStart..curEnd)
                    curStart = next.first
                    curEnd = next.last
                }
            }
            merged.add(curStart..curEnd)
            list.clear()
            list.addAll(merged)
        }
    }

    private fun findCoveringCachedInterval(cacheKey: String, positionMs: Long): LongRange? {
        if (cacheKey.isBlank()) return null
        val list = cachedIntervalsByKey[cacheKey] ?: return null
        val pos = positionMs.coerceAtLeast(0L)
        return synchronized(list) {
            list.firstOrNull { pos >= it.first - 1_500L && pos <= it.last + 1_500L }
        }
    }

    /**
     * Returns the furthest retained cached timestamp (ms) covering [positionMs] for [mediaKey]
     * during the current session, or `null` if [positionMs] has not been cached yet.
     */
    fun getRetainedCachedHorizonMs(
        mediaKey: String?,
        positionMs: Long,
        qualityHeightPx: Int? = null
    ): Long? {
        val cleanMedia = mediaKey?.trim().orEmpty()
        if (cleanMedia.isBlank()) return null
        val cacheKey = if (qualityHeightPx != null && qualityHeightPx >= 0) {
            buildCacheKey(cleanMedia, qualityHeightPx)
        } else {
            activeCacheKeyByMediaKey[cleanMedia]
        } ?: return null
        return findCoveringCachedInterval(cacheKey, positionMs)?.last
    }

    /**
     * Records when a requested resolution (e.g. 1080p) resolved to the nearest available tier
     * (e.g. 720p) for [mediaKey], allowing re-entry at the requested setting to hit the exact
     * temporary cache while keeping distinct explicit tiers completely isolated.
     */
    fun recordRequestedQualityAlias(
        mediaKey: String,
        requestedHeightPx: Int,
        actualHeightPx: Int
    ) {
        val cleanMedia = mediaKey.trim()
        if (cleanMedia.isBlank() || requestedHeightPx <= 0 || actualHeightPx <= 0 || requestedHeightPx == actualHeightPx) {
            return
        }
        qualityAliasMap["$cleanMedia|$requestedHeightPx"] = actualHeightPx
    }

    /**
     * Immediately cancels all lower-priority or stale temporary downloads other than [keepCacheKey]
     * so 100% of available bandwidth & sockets go directly to the active video's selected quality.
     */
    fun cancelNonActiveDownloads(keepCacheKey: String?) {
        val cleanKeep = keepCacheKey?.trim()?.takeIf { it.isNotBlank() }
        activeDownloads.entries.toList().forEach { (key, job) ->
            if (key != cleanKeep) {
                runCatching { job.cancel() }
                activeDownloads.remove(key, job)
                completionListeners.remove(key)
            }
        }
    }

    /**
     * Returns an already-completed temporary cached video for [mediaKey] at [qualityHeightPx]
     * if present and intact on disk, and re-registers any local paired audio URI in [PairedAudioRegistry].
     */
    fun getCachedMedia(
        context: Context,
        mediaKey: String,
        qualityHeightPx: Int
    ): CachedSessionMedia? {
        if (mediaKey.isBlank()) return null
        val exact = getCachedMediaExact(context, mediaKey, qualityHeightPx)
        if (exact != null) return exact

        if (qualityHeightPx > 0) {
            val aliasedHeight = qualityAliasMap["${mediaKey.trim()}|$qualityHeightPx"]
            if (aliasedHeight != null && aliasedHeight > 0 && aliasedHeight != qualityHeightPx) {
                return getCachedMediaExact(context, mediaKey, aliasedHeight)
            }
        }
        return null
    }

    private fun getCachedMediaExact(
        context: Context,
        mediaKey: String,
        qualityHeightPx: Int
    ): CachedSessionMedia? {
        val cacheKey = buildCacheKey(mediaKey, qualityHeightPx)
        val indexed = completedIndex[cacheKey]
        if (indexed != null) {
            val videoFile = File(indexed.videoFilePath)
            val audioOk = indexed.pairedAudioFilePath == null ||
                (File(indexed.pairedAudioFilePath).exists() && File(indexed.pairedAudioFilePath).length() >= MIN_VALID_MEDIA_BYTES)
            if (videoFile.exists() && videoFile.length() >= MIN_VALID_MEDIA_BYTES && audioOk) {
                videoFile.setLastModified(System.currentTimeMillis())
                indexed.pairedAudioFilePath?.let { File(it).setLastModified(System.currentTimeMillis()) }
                PairedAudioRegistry.register(indexed.videoUri, indexed.pairedAudioUri)
                return indexed
            } else {
                completedIndex.remove(cacheKey)
            }
        }

        // Check disk in case it exists from earlier in the same process
        val dir = getSessionCacheDir(context)
        val videoFile = File(dir, "${cacheKey}_v.mp4")
        if (!videoFile.exists() || videoFile.length() < MIN_VALID_MEDIA_BYTES) {
            return null
        }
        val audioFile = File(dir, "${cacheKey}_a.m4a")
        val hasAudio = audioFile.exists() && audioFile.length() >= MIN_VALID_MEDIA_BYTES
        val videoUri = Uri.fromFile(videoFile).toString()
        val audioUri = if (hasAudio) Uri.fromFile(audioFile).toString() else null
        val totalBytes = videoFile.length() + (if (hasAudio) audioFile.length() else 0L)
        val entry = CachedSessionMedia(
            cacheKey = cacheKey,
            videoFilePath = videoFile.absolutePath,
            videoUri = videoUri,
            pairedAudioFilePath = if (hasAudio) audioFile.absolutePath else null,
            pairedAudioUri = audioUri,
            qualityHeightPx = qualityHeightPx.coerceAtLeast(0),
            totalBytes = totalBytes
        )
        completedIndex[cacheKey] = entry
        PairedAudioRegistry.register(videoUri, audioUri)
        return entry
    }

    /**
     * Checks if [streamUrl] is eligible for temporary session file caching (remote direct MP4/WebM/DASH,
     * excluding already-local URIs and dynamic HLS `.m3u8` manifests).
     */
    fun isCacheableDirectStream(streamUrl: String?): Boolean {
        val clean = streamUrl?.trim().orEmpty()
        if (clean.isBlank()) return false
        if (AppCacheManager.isLocalMediaUri(clean)) return false
        if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
            return false
        }
        if (MediaStreamResolver.isHlsStreamUrl(clean)) return false
        return MediaStreamResolver.isDirectMediaUri(clean)
    }

    /**
     * Starts (or joins an existing) background download of [streamUrl] (plus optional [pairedAudioUrl])
     * at [qualityHeightPx] into `cacheDir/session_playback_cache/`.
     * Invokes [onCompleted] once the local temporary cached file(s) are fully written and ready.
     */
    fun ensureCachingInBackground(
        context: Context,
        mediaKey: String,
        qualityHeightPx: Int,
        streamUrl: String,
        pairedAudioUrl: String? = null,
        requestHeaders: Map<String, String> = emptyMap(),
        isForegroundTarget: Boolean = true,
        onCompleted: ((CachedSessionMedia) -> Unit)? = null
    ): Deferred<CachedSessionMedia?> {
        if (mediaKey.isBlank() || !isCacheableDirectStream(streamUrl)) {
            return CompletableDeferred(null)
        }
        val appCtx = context.applicationContext ?: context
        val cleanHeight = qualityHeightPx.coerceAtLeast(0)
        val cacheKey = buildCacheKey(mediaKey, cleanHeight)
        registerStreamQualityKey(streamUrl, mediaKey, cleanHeight, isAudio = false)
        registerStreamQualityKey(pairedAudioUrl, mediaKey, cleanHeight, isAudio = true)
        if (isForegroundTarget) {
            markProtectedKey(cacheKey)
        }

        // Fast hit if already cached in this session
        getCachedMedia(appCtx, mediaKey, cleanHeight)?.let { existing ->
            if (isForegroundTarget) {
                _activeCacheProgress.value = SessionCacheProgress(
                    cacheKey = cacheKey,
                    qualityHeightPx = cleanHeight,
                    downloadedBytes = existing.totalBytes,
                    totalBytes = existing.totalBytes,
                    isComplete = true
                )
            }
            onCompleted?.invoke(existing)
            return CompletableDeferred(existing)
        }

        // Register completion callback safely
        if (onCompleted != null) {
            val list = completionListeners.computeIfAbsent(cacheKey) { mutableListOf() }
            synchronized(list) { list.add(onCompleted) }
        }

        // Join existing in-flight download for the same (video, quality)
        activeDownloads[cacheKey]?.takeIf { it.isActive }?.let { existingJob ->
            return existingJob
        }

        val cleanPairedAudio = pairedAudioUrl?.trim()?.takeIf { isCacheableDirectStream(it) }
        val mergedHeaders = buildEffectiveHeaders(streamUrl, requestHeaders)
        val audioHeaders = cleanPairedAudio?.let { buildEffectiveHeaders(it, requestHeaders) } ?: emptyMap()

        val deferred = scope.async {
            val dir = getSessionCacheDir(appCtx)
            enforceSessionCacheBudget(dir, protectedKey = cacheKey)

            val videoFinal = File(dir, "${cacheKey}_v.mp4")
            val videoPart = File(dir, "${cacheKey}_v.mp4.part")
            val audioFinal = File(dir, "${cacheKey}_a.m4a")
            val audioPart = File(dir, "${cacheKey}_a.m4a.part")

            try {
                val downloadedBytes = AtomicLong(0L)
                val totalExpectedBytes = AtomicLong(0L)

                if (isForegroundTarget) {
                    _activeCacheProgress.value = SessionCacheProgress(
                        cacheKey = cacheKey,
                        qualityHeightPx = cleanHeight,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        isComplete = false
                    )
                }

                val ok = coroutineScope {
                    val videoJob = async {
                        downloadFileToTemp(
                            context = appCtx,
                            url = streamUrl.trim(),
                            headers = mergedHeaders,
                            partFile = videoPart,
                            finalFile = videoFinal,
                            usePriorityClient = isForegroundTarget,
                            onTotalKnown = { total ->
                                if (total > 0L) totalExpectedBytes.addAndGet(total)
                            },
                            onDeltaBytes = { delta ->
                                val nowDownloaded = downloadedBytes.addAndGet(delta)
                                if (isForegroundTarget && activeProtectedCacheKey == cacheKey) {
                                    _activeCacheProgress.value = SessionCacheProgress(
                                        cacheKey = cacheKey,
                                        qualityHeightPx = cleanHeight,
                                        downloadedBytes = nowDownloaded,
                                        totalBytes = totalExpectedBytes.get(),
                                        isComplete = false
                                    )
                                }
                            }
                        )
                    }
                    val audioJob = if (cleanPairedAudio != null) {
                        async {
                            downloadFileToTemp(
                                context = appCtx,
                                url = cleanPairedAudio,
                                headers = audioHeaders,
                                partFile = audioPart,
                                finalFile = audioFinal,
                                usePriorityClient = isForegroundTarget,
                                onTotalKnown = { total ->
                                    if (total > 0L) totalExpectedBytes.addAndGet(total)
                                },
                                onDeltaBytes = { delta ->
                                    val nowDownloaded = downloadedBytes.addAndGet(delta)
                                    if (isForegroundTarget && activeProtectedCacheKey == cacheKey) {
                                        _activeCacheProgress.value = SessionCacheProgress(
                                            cacheKey = cacheKey,
                                            qualityHeightPx = cleanHeight,
                                            downloadedBytes = nowDownloaded,
                                            totalBytes = totalExpectedBytes.get(),
                                            isComplete = false
                                        )
                                    }
                                }
                            )
                        }
                    } else null

                    val videoOk = videoJob.await()
                    val audioOk = audioJob?.await() ?: true
                    videoOk && audioOk
                }

                if (!ok || !videoFinal.exists() || videoFinal.length() < MIN_VALID_MEDIA_BYTES) {
                    runCatching { videoPart.delete() }
                    runCatching { audioPart.delete() }
                    return@async null
                }
                if (cleanPairedAudio != null && (!audioFinal.exists() || audioFinal.length() < MIN_VALID_MEDIA_BYTES)) {
                    runCatching { videoFinal.delete() }
                    runCatching { audioFinal.delete() }
                    return@async null
                }

                val videoUri = Uri.fromFile(videoFinal).toString()
                val audioUri = if (cleanPairedAudio != null && audioFinal.exists()) {
                    Uri.fromFile(audioFinal).toString()
                } else null
                val finalBytes = videoFinal.length() + (if (audioUri != null) audioFinal.length() else 0L)

                val entry = CachedSessionMedia(
                    cacheKey = cacheKey,
                    videoFilePath = videoFinal.absolutePath,
                    videoUri = videoUri,
                    pairedAudioFilePath = if (audioUri != null) audioFinal.absolutePath else null,
                    pairedAudioUri = audioUri,
                    qualityHeightPx = cleanHeight,
                    totalBytes = finalBytes
                )
                completedIndex[cacheKey] = entry
                PairedAudioRegistry.register(videoUri, audioUri)
                enforceSessionCacheBudget(dir, protectedKey = cacheKey)

                if (isForegroundTarget && activeProtectedCacheKey == cacheKey) {
                    _activeCacheProgress.value = SessionCacheProgress(
                        cacheKey = cacheKey,
                        qualityHeightPx = cleanHeight,
                        downloadedBytes = finalBytes,
                        totalBytes = finalBytes,
                        isComplete = true
                    )
                }

                val listeners = completionListeners.remove(cacheKey)
                if (listeners != null) {
                    val snapshot = synchronized(listeners) { listeners.toList() }
                    snapshot.forEach { cb ->
                        runCatching { cb(entry) }
                    }
                }
                entry
            } catch (ce: CancellationException) {
                runCatching { videoPart.delete() }
                runCatching { audioPart.delete() }
                throw ce
            } catch (err: Throwable) {
                Log.d(TAG, "Temporary session cache download skipped for $cacheKey: ${err.message}")
                runCatching { videoPart.delete() }
                runCatching { audioPart.delete() }
                null
            } finally {
                activeDownloads.remove(cacheKey)
                completionListeners.remove(cacheKey)
            }
        }

        activeDownloads[cacheKey] = deferred
        return deferred
    }

    /**
     * Returns immediately if already cached in this session; otherwise launches automatic temporary
     * caching at [qualityHeightPx] and waits up to [fastWaitMs] for fast completion (ideal for Shorts
     * and compact clips). If still downloading after [fastWaitMs], returns `null` so playback can
     * start right away while caching continues in the background and calls [onCompleted] when ready.
     */
    suspend fun getOrWaitBrieflyForCachedMedia(
        context: Context,
        mediaKey: String,
        qualityHeightPx: Int,
        streamUrl: String,
        pairedAudioUrl: String? = null,
        requestHeaders: Map<String, String> = emptyMap(),
        fastWaitMs: Long = 1_100L,
        onCompleted: ((CachedSessionMedia) -> Unit)? = null
    ): CachedSessionMedia? {
        if (mediaKey.isBlank() || !isCacheableDirectStream(streamUrl)) return null
        val appCtx = context.applicationContext ?: context
        val cleanHeight = qualityHeightPx.coerceAtLeast(0)

        getCachedMedia(appCtx, mediaKey, cleanHeight)?.let { existing ->
            markProtectedKey(existing.cacheKey)
            return existing
        }

        val deliveredImmediately = AtomicBoolean(false)
        val deferred = ensureCachingInBackground(
            context = appCtx,
            mediaKey = mediaKey,
            qualityHeightPx = cleanHeight,
            streamUrl = streamUrl,
            pairedAudioUrl = pairedAudioUrl,
            requestHeaders = requestHeaders,
            isForegroundTarget = true,
            onCompleted = { completed ->
                if (!deliveredImmediately.get()) {
                    onCompleted?.invoke(completed)
                }
            }
        )

        val fastResult = if (fastWaitMs > 0L) {
            withTimeoutOrNull(fastWaitMs) {
                runCatching { deferred.await() }.getOrNull()
            }
        } else null

        if (fastResult != null) {
            deliveredImmediately.set(true)
            return fastResult
        }
        return null
    }

    /**
     * Starts immediate temporary playback caching for the active video/Short starting from
     * [startPositionMs] and caching continuously for [aheadWindowMs] (default 2 minutes) ahead
     * as playback advances via [updateRollingPlaybackPosition].
     *
     * - For already-cached media: returns immediately and marks 100% cached.
     * - For short clips / Shorts (`durationMs <= 135s`): caches the full file directly into
     *   `session_playback_cache/` while updating [rollingCacheState] and invokes [onCompleted] for local hot-swap.
     * - For longer videos (`durationMs > 135s`): downloads strictly the 2-minute sliding window
     *   starting at [startPositionMs] into a temporary `.window` file in `session_playback_cache/`,
     *   pausing once +2 minutes ahead is cached and resuming automatically as playback moves forward
     *   or immediately re-anchoring on seek.
     */
    suspend fun startRollingWindowSessionCache(
        context: Context,
        mediaKey: String,
        qualityHeightPx: Int,
        streamUrl: String,
        pairedAudioUrl: String? = null,
        requestHeaders: Map<String, String> = emptyMap(),
        startPositionMs: Long = 0L,
        durationMs: Long = 0L,
        aheadWindowMs: Long = ROLLING_CACHE_AHEAD_MS,
        fastWaitMs: Long = 900L,
        requestedQualityHeightPx: Int = qualityHeightPx,
        prioritizeForFastStart: Boolean = true,
        deferWriterUntilPlaybackReady: Boolean = false,
        allowHotSwapFullDownload: Boolean = true,
        onCompleted: ((CachedSessionMedia) -> Unit)? = null
    ): CachedSessionMedia? {
        if (mediaKey.isBlank() || !isCacheableDirectStream(streamUrl)) return null
        val appCtx = context.applicationContext ?: context
        val cleanHeight = qualityHeightPx.coerceAtLeast(0)
        val cleanStartMs = startPositionMs.coerceAtLeast(0L)
        val cleanDurMs = durationMs.coerceAtLeast(0L)
        val tierCapAheadMs = DevicePerformanceProfile.rollingCacheMaxAheadMs(appCtx)
        val cleanAheadMs = aheadWindowMs.coerceAtMost(tierCapAheadMs).coerceAtLeast(15_000L)
        val cacheKey = buildCacheKey(mediaKey, cleanHeight)
        activeCacheKeyByMediaKey[mediaKey] = cacheKey
        markProtectedKey(cacheKey)

        // Bind signed stream URLs to deterministic exact-quality SimpleCache keys BEFORE ExoPlayer prepares
        registerStreamQualityKey(streamUrl, mediaKey, cleanHeight, isAudio = false)
        registerStreamQualityKey(pairedAudioUrl, mediaKey, cleanHeight, isAudio = true)
        if (requestedQualityHeightPx > 0 && cleanHeight > 0 && requestedQualityHeightPx != cleanHeight) {
            recordRequestedQualityAlias(mediaKey, requestedQualityHeightPx, cleanHeight)
        }

        // Dedicate top network priority to temporary playback caching to accelerate startup & switching
        if (prioritizeForFastStart) {
            AppCacheManager.beginActivePlaybackBoost(BOOST_OWNER, maxDurationMs = 7_500L)
            cancelNonActiveDownloads(keepCacheKey = cacheKey)
        }

        // Cancel any previous rolling window job for another video/quality
        activeRollingJob?.cancel()
        activeRollingJob = null
        activeFirstFrameReadySignal?.complete(Unit)
        activeFirstFrameReadySignal = null
        activeRollingMediaKey = mediaKey
        rollingPlaybackPositionMs.set(cleanStartMs)
        rollingDurationMs.set(cleanDurMs)
        rollingPositionSignal.value = rollingPositionSignal.value + 1L

        // Already completely cached in this session at the exact selected quality? Instant hit!
        getCachedMedia(appCtx, mediaKey, cleanHeight)?.let { existing ->
            val resolvedDur = cleanDurMs.coerceAtLeast(cleanStartMs + 1_000L)
            recordCachedInterval(cacheKey, 0L, resolvedDur)
            _rollingCacheState.value = RollingCacheState(
                mediaKey = mediaKey,
                qualityHeightPx = cleanHeight,
                windowStartMs = 0L,
                cachedUntilMs = resolvedDur,
                windowTargetEndMs = resolvedDur,
                durationMs = resolvedDur,
                isActivelyCaching = false,
                isFullyCached = true
            )
            if (prioritizeForFastStart) {
                AppCacheManager.endActivePlaybackBoost(BOOST_OWNER)
            }
            return existing
        }

        val initialTargetEndMs = if (cleanDurMs > 0L) {
            (cleanStartMs + cleanAheadMs).coerceAtMost(cleanDurMs)
        } else {
            cleanStartMs + cleanAheadMs
        }
        val retainedStartInterval = findCoveringCachedInterval(cacheKey, cleanStartMs)
        val initialWindowStartMs = retainedStartInterval?.first ?: cleanStartMs
        val initialCachedUntilMs = retainedStartInterval?.last?.coerceAtLeast(cleanStartMs) ?: cleanStartMs

        _rollingCacheState.value = RollingCacheState(
            mediaKey = mediaKey,
            qualityHeightPx = cleanHeight,
            windowStartMs = initialWindowStartMs,
            cachedUntilMs = initialCachedUntilMs,
            windowTargetEndMs = initialTargetEndMs,
            durationMs = cleanDurMs,
            isActivelyCaching = initialCachedUntilMs < initialTargetEndMs,
            isFullyCached = cleanDurMs > 0L && initialWindowStartMs <= 2_000L && initialCachedUntilMs >= cleanDurMs
        )

        // Only use full-file download + hotSwap when explicitly enabled (e.g. legacy tests).
        // In live zero-blocking playback (allowHotSwapFullDownload = false), ALL durations share the
        // lock-free SimpleCache rolling writer so playback NEVER restarts or double-downloads!
        val fitsInSingleWindow = allowHotSwapFullDownload && cleanDurMs > 0L && cleanDurMs <= SHORT_FULL_CACHE_THRESHOLD_MS
        if (fitsInSingleWindow) {
            val monitorJob = scope.launch {
                activeCacheProgress.collect { prog ->
                    if (activeRollingMediaKey != mediaKey || prog == null || prog.cacheKey != cacheKey) return@collect
                    val dur = rollingDurationMs.get().coerceAtLeast(cleanDurMs)
                    val curStart = rollingPlaybackPositionMs.get().coerceAtLeast(0L)
                    val target = if (dur > 0L) (curStart + cleanAheadMs).coerceAtMost(dur) else (curStart + cleanAheadMs)
                    val estCachedMs = if (prog.isComplete) {
                        if (dur > 0L) dur else target
                    } else if (dur > 0L) {
                        (dur * prog.progressFraction).toLong().coerceIn(curStart, dur)
                    } else {
                        (target * prog.progressFraction).toLong().coerceAtLeast(curStart)
                    }
                    _rollingCacheState.value = RollingCacheState(
                        mediaKey = mediaKey,
                        qualityHeightPx = cleanHeight,
                        windowStartMs = 0L,
                        cachedUntilMs = estCachedMs,
                        windowTargetEndMs = target,
                        durationMs = dur,
                        isActivelyCaching = !prog.isComplete,
                        isFullyCached = prog.isComplete
                    )
                }
            }
            activeRollingJob = monitorJob
            val fast = getOrWaitBrieflyForCachedMedia(
                context = appCtx,
                mediaKey = mediaKey,
                qualityHeightPx = cleanHeight,
                streamUrl = streamUrl,
                pairedAudioUrl = pairedAudioUrl,
                requestHeaders = requestHeaders,
                fastWaitMs = fastWaitMs,
                onCompleted = { completed ->
                    val dur = rollingDurationMs.get().coerceAtLeast(cleanDurMs)
                    _rollingCacheState.value = RollingCacheState(
                        mediaKey = mediaKey,
                        qualityHeightPx = cleanHeight,
                        windowStartMs = 0L,
                        cachedUntilMs = dur.coerceAtLeast(1_000L),
                        windowTargetEndMs = dur.coerceAtLeast(1_000L),
                        durationMs = dur,
                        isActivelyCaching = false,
                        isFullyCached = true
                    )
                    if (prioritizeForFastStart) {
                        AppCacheManager.endActivePlaybackBoost(BOOST_OWNER)
                    }
                    monitorJob.cancel()
                    onCompleted?.invoke(completed)
                }
            )
            if (fast != null) {
                val dur = rollingDurationMs.get().coerceAtLeast(cleanDurMs)
                _rollingCacheState.value = RollingCacheState(
                    mediaKey = mediaKey,
                    qualityHeightPx = cleanHeight,
                    windowStartMs = 0L,
                    cachedUntilMs = dur.coerceAtLeast(1_000L),
                    windowTargetEndMs = dur.coerceAtLeast(1_000L),
                    durationMs = dur,
                    isActivelyCaching = false,
                    isFullyCached = true
                )
                if (prioritizeForFastStart) {
                    AppCacheManager.endActivePlaybackBoost(BOOST_OWNER)
                }
                monitorJob.cancel()
            }
            return fast
        }

        // Lock-free sliding-window temporary cache (writes directly into ExoPlayer's shared SimpleCache)
        val mergedHeaders = buildEffectiveHeaders(streamUrl, requestHeaders)
        val cleanPairedAudio = pairedAudioUrl?.trim()?.takeIf { isCacheableDirectStream(it) }
        val audioHeaders = cleanPairedAudio?.let { buildEffectiveHeaders(it, requestHeaders) } ?: emptyMap()
        val firstFrameSignal = if (deferWriterUntilPlaybackReady) {
            CompletableDeferred<Unit>().also { activeFirstFrameReadySignal = it }
        } else null
        val headBurstReady = if (!deferWriterUntilPlaybackReady && prioritizeForFastStart && fastWaitMs > 0L && testRollingRangeWriterOverride == null) {
            CompletableDeferred<Unit>()
        } else null

        activeRollingJob = scope.launch {
            runRollingWindowWorker(
                context = appCtx,
                mediaKey = mediaKey,
                cacheKey = cacheKey,
                qualityHeightPx = cleanHeight,
                streamUrl = streamUrl.trim(),
                pairedAudioUrl = cleanPairedAudio,
                videoHeaders = mergedHeaders,
                audioHeaders = audioHeaders,
                aheadWindowMs = cleanAheadMs,
                prioritizeForFastStart = prioritizeForFastStart,
                headBurstReadySignal = headBurstReady,
                deferUntilFirstFrameSignal = firstFrameSignal,
                immediateParallelWithExoStart = fastWaitMs == 0L && !deferWriterUntilPlaybackReady
            )
        }

        // In zero-blocking instant-start mode (fastWaitMs == 0L or deferWriterUntilPlaybackReady == true),
        // return immediately (< 1ms) so ExoPlayer.prepare() runs without a single millisecond of delay.
        if (headBurstReady != null && fastWaitMs > 0L) {
            withTimeoutOrNull(minOf(fastWaitMs, 450L)) {
                headBurstReady.await()
            }
        }
        return null
    }

    /**
     * Continuously updates the active playback position so the temporary caching window slides
     * forward seamlessly while watching, preserves previously cached intervals on backward seeks
     * (never wiping retained cache when rewinding), and re-anchors only on genuinely uncached seeks.
     */
    fun updateRollingPlaybackPosition(
        mediaKey: String,
        currentPositionMs: Long,
        durationMs: Long = 0L,
        exoBufferedPositionMs: Long = -1L
    ) {
        if (mediaKey.isBlank()) return
        val safePos = currentPositionMs.coerceAtLeast(0L)
        val currentState = _rollingCacheState.value
        val activeKey = activeCacheKeyByMediaKey[mediaKey]
            ?: currentState?.takeIf { it.mediaKey == mediaKey }?.let { buildCacheKey(mediaKey, it.qualityHeightPx) }
        if (activeKey != null) {
            if (exoBufferedPositionMs > safePos + 500L) {
                recordCachedInterval(activeKey, safePos, exoBufferedPositionMs)
            }
            if (currentState != null && currentState.mediaKey == mediaKey && currentState.cachedUntilMs > currentState.windowStartMs) {
                recordCachedInterval(activeKey, currentState.windowStartMs, currentState.cachedUntilMs)
            }
        }
        if (activeRollingMediaKey != mediaKey) return
        rollingPlaybackPositionMs.set(safePos)
        if (durationMs > 0L) {
            rollingDurationMs.set(durationMs)
        }
        if (currentState != null && currentState.mediaKey == mediaKey && !currentState.isFullyCached) {
            val effectiveDur = durationMs.takeIf { it > 0L } ?: currentState.durationMs
            val effectiveAheadMs = DevicePerformanceProfile.rollingCacheMaxAheadMs()
                .coerceAtMost(ROLLING_CACHE_AHEAD_MS)
                .coerceAtLeast(15_000L)
            val newTargetEnd = if (effectiveDur > 0L) {
                (safePos + effectiveAheadMs).coerceAtMost(effectiveDur)
            } else {
                safePos + effectiveAheadMs
            }
            val outsideCachedWindow = safePos < currentState.windowStartMs || safePos > currentState.cachedUntilMs + 1_500L
            if (outsideCachedWindow) {
                val retained = activeKey?.let { findCoveringCachedInterval(it, safePos) }
                if (retained != null) {
                    val restoredStart = retained.first.coerceAtLeast(0L)
                    val restoredEnd = retained.last.coerceAtLeast(safePos)
                    val clippedEnd = if (effectiveDur > 0L) restoredEnd.coerceAtMost(effectiveDur) else restoredEnd
                    _rollingCacheState.value = currentState.copy(
                        windowStartMs = restoredStart,
                        cachedUntilMs = clippedEnd,
                        windowTargetEndMs = newTargetEnd,
                        durationMs = effectiveDur,
                        isActivelyCaching = newTargetEnd > clippedEnd + 500L,
                        isFullyCached = effectiveDur > 0L && restoredStart <= 2_000L && clippedEnd >= effectiveDur
                    )
                } else {
                    _rollingCacheState.value = currentState.copy(
                        windowStartMs = safePos,
                        cachedUntilMs = safePos,
                        windowTargetEndMs = newTargetEnd,
                        durationMs = effectiveDur,
                        isActivelyCaching = true
                    )
                }
            } else if (newTargetEnd != currentState.windowTargetEndMs || effectiveDur != currentState.durationMs) {
                val needsAdvance = newTargetEnd > currentState.cachedUntilMs + 500L
                _rollingCacheState.value = currentState.copy(
                    windowTargetEndMs = newTargetEnd,
                    durationMs = effectiveDur,
                    isActivelyCaching = currentState.isActivelyCaching || needsAdvance
                )
            }
        }
        rollingPositionSignal.value = rollingPositionSignal.value + 1L
    }

    fun stopRollingWindowCache() {
        activeRollingJob?.cancel()
        activeRollingJob = null
        activeFirstFrameReadySignal?.complete(Unit)
        activeFirstFrameReadySignal = null
        activeRollingMediaKey = null
        _rollingCacheState.value = null
        AppCacheManager.endActivePlaybackBoost(BOOST_OWNER)
    }

    /**
     * Computes the authoritative cached/buffered progress fraction (`0f..1f`) to render over the
     * video seek bar, combining ExoPlayer's live rolling buffer, the active session rolling cache,
     * and any retained cached intervals from earlier in the current playback session.
     */
    fun computeEffectiveBufferedFraction(
        currentPositionMs: Long,
        durationMs: Long,
        exoBufferedPositionMs: Long,
        rollingState: RollingCacheState?,
        expectedMediaKey: String?,
        isLocalOrFullyCached: Boolean
    ): Float {
        if (isLocalOrFullyCached) return 1f
        if (durationMs <= 0L) return 0f
        val safePos = currentPositionMs.coerceIn(0L, durationMs)
        val matchingRolling = rollingState?.takeIf {
            expectedMediaKey.isNullOrBlank() || it.mediaKey == expectedMediaKey
        }
        if (matchingRolling?.isFullyCached == true) return 1f
        val rollingHorizonMs = if (matchingRolling != null &&
            safePos >= matchingRolling.windowStartMs - 1_500L &&
            safePos <= matchingRolling.cachedUntilMs + 1_500L
        ) {
            matchingRolling.cachedUntilMs.coerceIn(safePos, durationMs)
        } else {
            safePos
        }
        val retainedHorizonMs = getRetainedCachedHorizonMs(
            mediaKey = expectedMediaKey ?: matchingRolling?.mediaKey,
            positionMs = safePos,
            qualityHeightPx = matchingRolling?.qualityHeightPx
        )?.coerceIn(safePos, durationMs) ?: safePos
        val exoHorizonMs = exoBufferedPositionMs.coerceIn(safePos, durationMs)
        val bestHorizonMs = maxOf(exoHorizonMs, rollingHorizonMs, retainedHorizonMs).coerceIn(safePos, durationMs)
        return (bestHorizonMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    @OptIn(UnstableApi::class)
    private suspend fun runRollingWindowWorker(
        context: Context,
        mediaKey: String,
        cacheKey: String,
        qualityHeightPx: Int,
        streamUrl: String,
        pairedAudioUrl: String?,
        videoHeaders: Map<String, String>,
        audioHeaders: Map<String, String>,
        aheadWindowMs: Long,
        prioritizeForFastStart: Boolean = true,
        headBurstReadySignal: CompletableDeferred<Unit>? = null,
        deferUntilFirstFrameSignal: CompletableDeferred<Unit>? = null,
        immediateParallelWithExoStart: Boolean = false
    ) = coroutineScope {
        // Optional deferred startup when explicitly requested
        if (deferUntilFirstFrameSignal != null) {
            withTimeoutOrNull(FIRST_FRAME_DEFER_SAFETY_TIMEOUT_MS) {
                deferUntilFirstFrameSignal.await()
            }
            if (!isActive || activeRollingMediaKey != mediaKey) {
                headBurstReadySignal?.complete(Unit)
                return@coroutineScope
            }
        }

        val dir = getSessionCacheDir(context)
        enforceSessionCacheBudget(dir, protectedKey = cacheKey)
        val client = if (prioritizeForFastStart) {
            AppCacheManager.getPriorityCacheHttpClient(context)
        } else {
            AppCacheManager.getSharedHttpClient(context)
        }

        // In production (no unit-test override), write directly into ExoPlayer's session-only SimpleCache
        // under the exact-quality key so ExoPlayer consumes every cached byte with zero double-downloading!
        val sharedVideoCacheFactory = if (testRollingRangeWriterOverride == null) {
            AppCacheManager.buildPrioritySessionCacheWriterFactory(context, videoHeaders)
        } else null
        val sharedAudioCacheFactory = if (sharedVideoCacheFactory != null && !pairedAudioUrl.isNullOrBlank()) {
            AppCacheManager.buildPrioritySessionCacheWriterFactory(context, audioHeaders)
        } else null

        // 0ms content-length extraction from YouTube's `clen=` query param before falling back to HTTP probe
        val totalVideoBytes = try {
            testRollingContentLengthOverride?.invoke(streamUrl)
                ?: OkHttpChunkedMediaDataSource.extractContentLengthFromUrl(streamUrl)
                ?: probeContentLength(client, streamUrl, videoHeaders)
        } finally {
            // If probe failed we still release the fast-start awaiter below
        }
        if (totalVideoBytes == null || totalVideoBytes < MIN_VALID_MEDIA_BYTES || totalVideoBytes > MAX_SINGLE_FILE_BYTES) {
            headBurstReadySignal?.complete(Unit)
            if (prioritizeForFastStart) AppCacheManager.endActivePlaybackBoost(BOOST_OWNER)
            return@coroutineScope
        }

        val totalAudioBytes = if (!pairedAudioUrl.isNullOrBlank()) {
            testRollingContentLengthOverride?.invoke(pairedAudioUrl)
                ?: OkHttpChunkedMediaDataSource.extractContentLengthFromUrl(pairedAudioUrl)
                ?: probeContentLength(client, pairedAudioUrl, audioHeaders)
        } else null

        val useSharedSimpleCache = sharedVideoCacheFactory != null
        val videoWindowFile = if (!useSharedSimpleCache) File(dir, "${cacheKey}_v.window") else null
        val audioWindowFile = if (!useSharedSimpleCache && totalAudioBytes != null && totalAudioBytes >= MIN_VALID_MEDIA_BYTES) {
            File(dir, "${cacheKey}_a.window")
        } else null

        val rawStartPosMs = rollingPlaybackPositionMs.get().coerceAtLeast(0L)
        val initialDurMs = rollingDurationMs.get()
        val initialRetained = findCoveringCachedInterval(cacheKey, rawStartPosMs)
        var currentWindowStartMs = initialRetained?.first ?: rawStartPosMs
        // When deferred after first frame, start writing +4s ahead of ExoPlayer's read head.
        // When starting immediately alongside ExoPlayer at video start, leave the opening 256 KB
        // exclusively to ExoPlayer's first chunk so there is ZERO SimpleCache span-lock contention,
        // while the 4-lane temporary cache immediately fills 256 KB .. +1.5 minutes ahead in parallel!
        // If this segment was already cached earlier in the session, resume strictly from its tail
        // so already-cached bytes are NEVER re-downloaded!
        val initialWriterStartMs = if (initialRetained != null && initialRetained.last > rawStartPosMs) {
            if (initialDurMs > 0L) initialRetained.last.coerceAtMost(initialDurMs) else initialRetained.last
        } else if (deferUntilFirstFrameSignal != null && initialDurMs > LOCK_FREE_READER_LEAD_MS * 2L) {
            (currentWindowStartMs + LOCK_FREE_READER_LEAD_MS).coerceAtMost(initialDurMs - 1_000L)
        } else {
            currentWindowStartMs
        }
        var currentCachedUntilMs = initialWriterStartMs
        val rawVideoStartByte = mapTimeMsToByteOffset(
            timeMs = initialWriterStartMs,
            durationMs = initialDurMs,
            totalBytes = totalVideoBytes
        )
        var nextVideoByteOffset = if (initialRetained == null && immediateParallelWithExoStart && useSharedSimpleCache && totalVideoBytes > OkHttpChunkedMediaDataSource.INITIAL_YT_CHUNK_BYTES * 2L) {
            (rawVideoStartByte + OkHttpChunkedMediaDataSource.INITIAL_YT_CHUNK_BYTES).coerceAtMost(totalVideoBytes - 1L)
        } else {
            rawVideoStartByte
        }
        var nextAudioByteOffset = if (totalAudioBytes != null) {
            val rawAudioStart = mapTimeMsToByteOffset(
                timeMs = initialWriterStartMs,
                durationMs = initialDurMs,
                totalBytes = totalAudioBytes
            )
            if (initialRetained == null && immediateParallelWithExoStart && useSharedSimpleCache && totalAudioBytes > 131_072L) {
                (rawAudioStart + 65_536L).coerceAtMost(totalAudioBytes - 1L)
            } else {
                rawAudioStart
            }
        } else 0L

        var videoRaf: RandomAccessFile? = null
        var audioRaf: RandomAccessFile? = null
        var boostReleased = false
        try {
            if (videoWindowFile != null) {
                videoRaf = RandomAccessFile(videoWindowFile, "rw")
            }
            if (audioWindowFile != null) {
                audioRaf = RandomAccessFile(audioWindowFile, "rw")
            }

            // Priority Fast-Start Burst only when blocking wait was explicitly requested (not in immediate parallel mode)
            if (deferUntilFirstFrameSignal == null && !immediateParallelWithExoStart && useSharedSimpleCache && sharedVideoCacheFactory != null) {
                val headerLenVideo = minOf(FAST_START_HEADER_BYTES, totalVideoBytes)
                val startBurstLenVideo = minOf(FAST_START_BURST_BYTES, (totalVideoBytes - nextVideoByteOffset).coerceAtLeast(0L))
                coroutineScope {
                    val vHeaderJob = if (nextVideoByteOffset > FAST_START_HEADER_BYTES) {
                        async {
                            writeRangeToSimpleCache(
                                cacheDataSourceFactory = sharedVideoCacheFactory,
                                url = streamUrl,
                                startByte = 0L,
                                lengthBytes = headerLenVideo
                            )
                        }
                    } else null
                    val vStartJob = if (startBurstLenVideo > 0L) {
                        async {
                            writeRangeToSimpleCache(
                                cacheDataSourceFactory = sharedVideoCacheFactory,
                                url = streamUrl,
                                startByte = nextVideoByteOffset,
                                lengthBytes = startBurstLenVideo
                            )
                        }
                    } else null
                    val aBurstJob = if (pairedAudioUrl != null && sharedAudioCacheFactory != null && totalAudioBytes != null && totalAudioBytes > 0L) {
                        async {
                            if (nextAudioByteOffset > FAST_START_HEADER_BYTES / 2L) {
                                writeRangeToSimpleCache(
                                    cacheDataSourceFactory = sharedAudioCacheFactory,
                                    url = pairedAudioUrl,
                                    startByte = 0L,
                                    lengthBytes = minOf(FAST_START_HEADER_BYTES / 2L, totalAudioBytes)
                                )
                            }
                            val audioBurstLen = minOf(FAST_START_BURST_BYTES / 2L, (totalAudioBytes - nextAudioByteOffset).coerceAtLeast(0L))
                            if (audioBurstLen > 0L) {
                                writeRangeToSimpleCache(
                                    cacheDataSourceFactory = sharedAudioCacheFactory,
                                    url = pairedAudioUrl,
                                    startByte = nextAudioByteOffset,
                                    lengthBytes = audioBurstLen
                                )
                            } else 0L
                        }
                    } else null

                    vHeaderJob?.await()
                    val vWritten = vStartJob?.await() ?: 0L
                    val aWritten = aBurstJob?.await() ?: 0L
                    if (vWritten > 0L) {
                        nextVideoByteOffset = (nextVideoByteOffset + vWritten).coerceAtMost(totalVideoBytes)
                    }
                    if (aWritten > 0L && totalAudioBytes != null) {
                        nextAudioByteOffset = (nextAudioByteOffset + aWritten).coerceAtMost(totalAudioBytes)
                    }
                }
                val knownDurNow = rollingDurationMs.get()
                if (knownDurNow > 0L) {
                    val targetNow = (currentWindowStartMs + aheadWindowMs).coerceAtMost(knownDurNow)
                    val coveredFrac = (nextVideoByteOffset.toDouble() / totalVideoBytes.toDouble()).coerceIn(0.0, 1.0)
                    currentCachedUntilMs = (coveredFrac * knownDurNow).toLong().coerceIn(currentWindowStartMs, targetNow)
                    _rollingCacheState.value = RollingCacheState(
                        mediaKey = mediaKey,
                        qualityHeightPx = qualityHeightPx,
                        windowStartMs = currentWindowStartMs,
                        cachedUntilMs = currentCachedUntilMs,
                        windowTargetEndMs = targetNow,
                        durationMs = knownDurNow,
                        isActivelyCaching = currentCachedUntilMs < targetNow && nextVideoByteOffset < totalVideoBytes,
                        isFullyCached = nextVideoByteOffset >= totalVideoBytes && currentWindowStartMs <= 2_000L
                    )
                }
            }
            headBurstReadySignal?.complete(Unit)

            // Track whether we have already synced byte offset -> cachedUntilMs once real duration arrives
            var durationResolved = rollingDurationMs.get() > 0L
            var unknownDurWaitRounds = 0

            while (isActive && activeRollingMediaKey == mediaKey) {
                val rawDurMs = rollingDurationMs.get()
                if (rawDurMs <= 0L) {
                    // Duration isn't reported by ExoPlayer yet: wait briefly on position signal first,
                    // then cap initial fallback prefetch to a conservative byte slice so we never dump
                    // an entire long video before duration is known.
                    val fallbackCapBytes = minOf(
                        totalVideoBytes,
                        maxOf(2L * 1024L * 1024L, totalVideoBytes / 6L)
                    )
                    if (unknownDurWaitRounds < 3) {
                        unknownDurWaitRounds++
                        val sig = rollingPositionSignal.value
                        withTimeoutOrNull(350L) {
                            rollingPositionSignal.first { it != sig }
                        }
                        continue
                    }
                    if (nextVideoByteOffset < fallbackCapBytes) {
                        val chunkEndByte = (nextVideoByteOffset + ROLLING_CHUNK_BYTES - 1L)
                            .coerceAtMost(fallbackCapBytes - 1L)
                        val chunkLen = (chunkEndByte - nextVideoByteOffset + 1L).coerceAtLeast(0L)
                        val written = if (useSharedSimpleCache && sharedVideoCacheFactory != null) {
                            writeRangeToSimpleCache(
                                cacheDataSourceFactory = sharedVideoCacheFactory,
                                url = streamUrl,
                                startByte = nextVideoByteOffset,
                                lengthBytes = chunkLen
                            )
                        } else if (videoRaf != null) {
                            fetchAndWriteRangeChunk(
                                client = client,
                                url = streamUrl,
                                headers = videoHeaders,
                                startByte = nextVideoByteOffset,
                                endByte = chunkEndByte,
                                totalBytes = totalVideoBytes,
                                raf = videoRaf
                            )
                        } else 0L
                        if (written <= 0L) {
                            delay(500L)
                            continue
                        }
                        nextVideoByteOffset += written
                        val estFrac = (nextVideoByteOffset.toDouble() / fallbackCapBytes.toDouble()).coerceIn(0.0, 1.0)
                        val estCachedMs = currentWindowStartMs + (estFrac * aheadWindowMs).toLong()
                        currentCachedUntilMs = estCachedMs.coerceAtLeast(currentWindowStartMs)
                        _rollingCacheState.value = RollingCacheState(
                            mediaKey = mediaKey,
                            qualityHeightPx = qualityHeightPx,
                            windowStartMs = currentWindowStartMs,
                            cachedUntilMs = currentCachedUntilMs,
                            windowTargetEndMs = currentWindowStartMs + aheadWindowMs,
                            durationMs = 0L,
                            isActivelyCaching = nextVideoByteOffset < fallbackCapBytes,
                            isFullyCached = false
                        )
                    } else {
                        if (prioritizeForFastStart && !boostReleased) {
                            boostReleased = true
                            AppCacheManager.endActivePlaybackBoost(BOOST_OWNER)
                        }
                        val sig = rollingPositionSignal.value
                        withTimeoutOrNull(800L) {
                            rollingPositionSignal.first { it != sig }
                        }
                    }
                    continue
                }

                val durMs = rawDurMs.coerceAtLeast(1L)
                if (!durationResolved) {
                    durationResolved = true
                    val coveredFrac = (nextVideoByteOffset.toDouble() / totalVideoBytes.toDouble()).coerceIn(0.0, 1.0)
                    currentCachedUntilMs = (coveredFrac * durMs).toLong().coerceIn(currentWindowStartMs, durMs)
                }

                val playPosMs = rollingPlaybackPositionMs.get().coerceIn(0L, durMs)
                val targetEndMs = (playPosMs + aheadWindowMs).coerceAtMost(durMs)

                // On seek outside the active window: preserve any previously cached interval covering
                // the new playback position so rewinding NEVER wipes or re-downloads cached video!
                val userSoughtOutside = playPosMs < currentWindowStartMs || playPosMs > currentCachedUntilMs + 2_000L
                if (userSoughtOutside) {
                    if (currentCachedUntilMs > currentWindowStartMs) {
                        recordCachedInterval(cacheKey, currentWindowStartMs, currentCachedUntilMs)
                    }
                    val retained = findCoveringCachedInterval(cacheKey, playPosMs)
                    if (retained != null) {
                        currentWindowStartMs = retained.first.coerceIn(0L, durMs)
                        currentCachedUntilMs = retained.last.coerceIn(playPosMs, durMs)
                        nextVideoByteOffset = if (currentCachedUntilMs >= durMs) {
                            totalVideoBytes
                        } else {
                            mapTimeMsToByteOffset(currentCachedUntilMs, durMs, totalVideoBytes)
                        }
                        if (totalAudioBytes != null) {
                            nextAudioByteOffset = if (currentCachedUntilMs >= durMs) {
                                totalAudioBytes
                            } else {
                                mapTimeMsToByteOffset(currentCachedUntilMs, durMs, totalAudioBytes)
                            }
                        }
                    } else {
                        currentWindowStartMs = playPosMs
                        currentCachedUntilMs = playPosMs
                        nextVideoByteOffset = mapTimeMsToByteOffset(playPosMs, durMs, totalVideoBytes)
                        if (totalAudioBytes != null) {
                            nextAudioByteOffset = mapTimeMsToByteOffset(playPosMs, durMs, totalAudioBytes)
                        }
                    }
                    val atEndNow = nextVideoByteOffset >= totalVideoBytes || currentCachedUntilMs >= durMs
                    _rollingCacheState.value = RollingCacheState(
                        mediaKey = mediaKey,
                        qualityHeightPx = qualityHeightPx,
                        windowStartMs = currentWindowStartMs,
                        cachedUntilMs = if (atEndNow) durMs else currentCachedUntilMs,
                        windowTargetEndMs = targetEndMs,
                        durationMs = durMs,
                        isActivelyCaching = !atEndNow && currentCachedUntilMs < targetEndMs,
                        isFullyCached = atEndNow && currentWindowStartMs <= 2_000L
                    )
                }

                val targetVideoEndByte = if (targetEndMs >= durMs) {
                    totalVideoBytes - 1L
                } else {
                    mapTimeMsToByteOffset(targetEndMs, durMs, totalVideoBytes)
                        .coerceIn(0L, totalVideoBytes - 1L)
                }

                if (nextVideoByteOffset <= targetVideoEndByte && currentCachedUntilMs < targetEndMs) {
                    // Build up to PARALLEL_ROLLING_LANES consecutive 256 KB slices (capped strictly at
                    // targetVideoEndByte) and fetch video lanes + paired audio concurrently for max speed!
                    val videoSlices = ArrayList<Pair<Long, Long>>(PARALLEL_ROLLING_LANES)
                    var cursor = nextVideoByteOffset
                    while (videoSlices.size < PARALLEL_ROLLING_LANES && cursor <= targetVideoEndByte && cursor < totalVideoBytes) {
                        val sliceEnd = (cursor + ROLLING_CHUNK_BYTES - 1L)
                            .coerceAtMost(targetVideoEndByte)
                            .coerceAtMost(totalVideoBytes - 1L)
                        if (sliceEnd < cursor) break
                        videoSlices.add(cursor to sliceEnd)
                        cursor = sliceEnd + 1L
                    }

                    val audioRangePair: Pair<Long, Long>? = if (pairedAudioUrl != null && totalAudioBytes != null && totalAudioBytes > 0L) {
                        val targetAudioEndByte = if (targetEndMs >= durMs) {
                            totalAudioBytes - 1L
                        } else {
                            mapTimeMsToByteOffset(targetEndMs, durMs, totalAudioBytes)
                                .coerceIn(0L, totalAudioBytes - 1L)
                        }
                        if (nextAudioByteOffset <= targetAudioEndByte) {
                            val audioChunkEnd = (nextAudioByteOffset + (ROLLING_CHUNK_BYTES * videoSlices.size.coerceAtLeast(1) / 2L) - 1L)
                                .coerceAtMost(targetAudioEndByte)
                                .coerceAtMost(totalAudioBytes - 1L)
                            if (audioChunkEnd >= nextAudioByteOffset) nextAudioByteOffset to audioChunkEnd else null
                        } else null
                    } else null

                    val (contiguousVideoBytes, audioWritten) = coroutineScope {
                        val videoDeferreds = videoSlices.map { (sliceStart, sliceEnd) ->
                            val sliceLen = (sliceEnd - sliceStart + 1L).coerceAtLeast(0L)
                            async(Dispatchers.IO) {
                                val written = if (useSharedSimpleCache && sharedVideoCacheFactory != null) {
                                    writeRangeToSimpleCache(
                                        cacheDataSourceFactory = sharedVideoCacheFactory,
                                        url = streamUrl,
                                        startByte = sliceStart,
                                        lengthBytes = sliceLen
                                    )
                                } else if (videoRaf != null) {
                                    fetchAndWriteRangeChunk(
                                        client = client,
                                        url = streamUrl,
                                        headers = videoHeaders,
                                        startByte = sliceStart,
                                        endByte = sliceEnd,
                                        totalBytes = totalVideoBytes,
                                        raf = videoRaf
                                    )
                                } else 0L
                                sliceLen to written
                            }
                        }

                        val audioDeferred = if (audioRangePair != null && pairedAudioUrl != null && totalAudioBytes != null) {
                            val (aStart, aEnd) = audioRangePair
                            val aLen = (aEnd - aStart + 1L).coerceAtLeast(0L)
                            async(Dispatchers.IO) {
                                if (useSharedSimpleCache && sharedAudioCacheFactory != null) {
                                    writeRangeToSimpleCache(
                                        cacheDataSourceFactory = sharedAudioCacheFactory,
                                        url = pairedAudioUrl,
                                        startByte = aStart,
                                        lengthBytes = aLen
                                    )
                                } else if (audioRaf != null) {
                                    fetchAndWriteRangeChunk(
                                        client = client,
                                        url = pairedAudioUrl,
                                        headers = audioHeaders,
                                        startByte = aStart,
                                        endByte = aEnd,
                                        totalBytes = totalAudioBytes,
                                        raf = audioRaf
                                    )
                                } else 0L
                            }
                        } else null

                        val videoResults = videoDeferreds.awaitAll()
                        var contiguous = 0L
                        for ((expectedLen, written) in videoResults) {
                            if (written <= 0L) break
                            contiguous += written
                            if (written < expectedLen) break
                        }
                        val aBytes = audioDeferred?.await() ?: 0L
                        contiguous to aBytes
                    }

                    if (contiguousVideoBytes <= 0L) {
                        delay(450L)
                        continue
                    }
                    nextVideoByteOffset = (nextVideoByteOffset + contiguousVideoBytes).coerceAtMost(totalVideoBytes)
                    if (audioWritten > 0L && totalAudioBytes != null) {
                        nextAudioByteOffset = (nextAudioByteOffset + audioWritten).coerceAtMost(totalAudioBytes)
                    }

                    // If the user sought outside our window while this chunk was downloading, skip emitting
                    // stale pre-seek progress and immediately re-anchor on the next loop iteration.
                    val latestPosMs = rollingPlaybackPositionMs.get().coerceIn(0L, durMs)
                    val latestTargetEndMs = (latestPosMs + aheadWindowMs).coerceAtMost(durMs)
                    val coveredFraction = (nextVideoByteOffset.toDouble() / totalVideoBytes.toDouble()).coerceIn(0.0, 1.0)
                    val updatedCachedUntilMs = (coveredFraction * durMs).toLong()
                        .coerceIn(currentWindowStartMs, latestTargetEndMs.coerceAtLeast(targetEndMs))
                    val effectiveRecordedEnd = if (nextVideoByteOffset >= totalVideoBytes) durMs else updatedCachedUntilMs
                    if (effectiveRecordedEnd > currentWindowStartMs) {
                        recordCachedInterval(cacheKey, currentWindowStartMs, effectiveRecordedEnd)
                    }
                    val soughtDuringChunk = latestPosMs < currentWindowStartMs || latestPosMs > updatedCachedUntilMs + 2_000L
                    if (soughtDuringChunk) {
                        continue
                    }

                    currentCachedUntilMs = updatedCachedUntilMs
                    val reachedEndOfVideo = nextVideoByteOffset >= totalVideoBytes && currentWindowStartMs <= 2_000L

                    _rollingCacheState.value = RollingCacheState(
                        mediaKey = mediaKey,
                        qualityHeightPx = qualityHeightPx,
                        windowStartMs = currentWindowStartMs,
                        cachedUntilMs = effectiveRecordedEnd,
                        windowTargetEndMs = latestTargetEndMs,
                        durationMs = durMs,
                        isActivelyCaching = currentCachedUntilMs < latestTargetEndMs && nextVideoByteOffset < totalVideoBytes,
                        isFullyCached = reachedEndOfVideo
                    )
                } else {
                    // Window has caught up to ahead horizon (or end of video): persist cached interval,
                    // release priority boost, and wait for the next progress advancement or seek signal.
                    if (prioritizeForFastStart && !boostReleased) {
                        boostReleased = true
                        AppCacheManager.endActivePlaybackBoost(BOOST_OWNER)
                    }
                    val atEnd = nextVideoByteOffset >= totalVideoBytes || currentCachedUntilMs >= durMs
                    val finalHorizonMs = if (atEnd) durMs else currentCachedUntilMs
                    if (finalHorizonMs > currentWindowStartMs) {
                        recordCachedInterval(cacheKey, currentWindowStartMs, finalHorizonMs)
                    }
                    _rollingCacheState.value = RollingCacheState(
                        mediaKey = mediaKey,
                        qualityHeightPx = qualityHeightPx,
                        windowStartMs = currentWindowStartMs,
                        cachedUntilMs = finalHorizonMs,
                        windowTargetEndMs = targetEndMs,
                        durationMs = durMs,
                        isActivelyCaching = false,
                        isFullyCached = atEnd && currentWindowStartMs <= 2_000L
                    )
                    val currentSig = rollingPositionSignal.value
                    withTimeoutOrNull(1_000L) {
                        rollingPositionSignal.first { it != currentSig }
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            Log.d(TAG, "Rolling 2-min session cache stopped for $cacheKey: ${err.message}")
        } finally {
            headBurstReadySignal?.complete(Unit)
            if (prioritizeForFastStart && !boostReleased) {
                AppCacheManager.endActivePlaybackBoost(BOOST_OWNER)
            }
            runCatching { videoRaf?.close() }
            runCatching { audioRaf?.close() }
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun writeRangeToSimpleCache(
        cacheDataSourceFactory: CacheDataSource.Factory,
        url: String,
        startByte: Long,
        lengthBytes: Long
    ): Long = coroutineScope {
        if (lengthBytes <= 0L || !isActive) return@coroutineScope 0L
        val safeStart = startByte.coerceAtLeast(0L)
        // Skip network fetch completely if SimpleCache already holds every byte in this slice
        val resolvedKey = resolveStreamCacheKey(url)
        val cache = cacheDataSourceFactory.cache
        if (cache != null && resolvedKey.isNotBlank()) {
            val alreadyCached = runCatching {
                cache.getCachedBytes(resolvedKey, safeStart, lengthBytes)
            }.getOrDefault(0L)
            if (alreadyCached >= lengthBytes) {
                return@coroutineScope lengthBytes
            }
        }
        val cacheDataSource = cacheDataSourceFactory.createDataSource()
        val dataSpec = DataSpec.Builder()
            .setUri(Uri.parse(url))
            .setPosition(safeStart)
            .setLength(lengthBytes)
            .build()
        val writer = CacheWriter(cacheDataSource, dataSpec, ByteArray(TEMP_CACHE_IO_BUFFER_BYTES), null)
        val cancelHandle = coroutineContext[Job]?.invokeOnCompletion { cause ->
            if (cause != null) runCatching { writer.cancel() }
        }
        try {
            writer.cache()
            lengthBytes
        } catch (ce: CancellationException) {
            runCatching { writer.cancel() }
            throw ce
        } catch (err: Throwable) {
            Log.d(TAG, "SimpleCache slice skipped ($safeStart..+${lengthBytes}): ${err.message}")
            0L
        } finally {
            cancelHandle?.dispose()
        }
    }

    private fun mapTimeMsToByteOffset(timeMs: Long, durationMs: Long, totalBytes: Long): Long {
        if (durationMs <= 0L || totalBytes <= 0L || timeMs <= 0L) return 0L
        val fraction = (timeMs.toDouble() / durationMs.toDouble()).coerceIn(0.0, 1.0)
        return (totalBytes * fraction).toLong().coerceIn(0L, (totalBytes - 1L).coerceAtLeast(0L))
    }

    private suspend fun fetchAndWriteRangeChunk(
        client: OkHttpClient,
        url: String,
        headers: Map<String, String>,
        startByte: Long,
        endByte: Long,
        totalBytes: Long,
        raf: RandomAccessFile
    ): Long {
        if (endByte < startByte) return 0L
        testRollingRangeWriterOverride?.let { override ->
            val bytes = override(url, startByte, endByte, totalBytes) ?: return 0L
            if (bytes.isEmpty()) return 0L
            val channel = raf.channel
            var writePos = startByte
            val bb = ByteBuffer.wrap(bytes)
            while (bb.hasRemaining()) {
                writePos += channel.write(bb, writePos)
            }
            return bytes.size.toLong()
        }

        val req = Request.Builder()
            .url(url)
            .get()
            .apply {
                headers.forEach { (k, v) -> header(k, v) }
                header("Range", "bytes=$startByte-$endByte")
            }
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) return@use 0L
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (contentType.contains("text/html") || contentType.contains("application/json")) {
                    return@use 0L
                }
                val body = resp.body ?: return@use 0L
                val expectedLen = (endByte - startByte + 1L).coerceAtLeast(1L)
                val channel = raf.channel
                val buf = ByteArray(TEMP_CACHE_IO_BUFFER_BYTES)
                var written = 0L
                var writePos = startByte
                body.byteStream().use { input ->
                    while (written < expectedLen) {
                        val toRead = minOf(buf.size.toLong(), expectedLen - written).toInt()
                        val read = input.read(buf, 0, toRead)
                        if (read <= 0) break
                        val bb = ByteBuffer.wrap(buf, 0, read)
                        while (bb.hasRemaining()) {
                            writePos += channel.write(bb, writePos)
                        }
                        written += read
                    }
                }
                written
            }
        }.getOrDefault(0L)
    }

    /**
     * Deletes every temporary session-cached video & audio file, cancels all active downloads,
     * and frees storage immediately upon exiting the app (or on fresh cold startup cleanup).
     */
    fun clearAllSessionCache(
        context: Context,
        preserveCacheKey: String? = null
    ) {
        val cleanPreserve = preserveCacheKey?.trim()?.takeIf { it.isNotBlank() }

        if (cleanPreserve == null) {
            stopRollingWindowCache()
        }

        activeDownloads.entries.toList().forEach { (key, job) ->
            if (key != cleanPreserve) {
                runCatching { job.cancel() }
                activeDownloads.remove(key)
                completionListeners.remove(key)
            }
        }

        if (cleanPreserve == null) {
            completedIndex.values.forEach { entry ->
                PairedAudioRegistry.register(entry.videoUri, null)
            }
            completedIndex.clear()
            streamUrlToCacheKey.clear()
            qualityAliasMap.clear()
            cachedIntervalsByKey.clear()
            activeCacheKeyByMediaKey.clear()
            activeProtectedCacheKey = null
            _activeCacheProgress.value = null
            _rollingCacheState.value = null
            AppCacheManager.endActivePlaybackBoost(BOOST_OWNER)
        } else {
            completedIndex.entries.toList().forEach { (key, entry) ->
                if (key != cleanPreserve) {
                    PairedAudioRegistry.register(entry.videoUri, null)
                    completedIndex.remove(key)
                }
            }
            streamUrlToCacheKey.entries.removeIf { entry ->
                !entry.value.startsWith("${cleanPreserve}_")
            }
            cachedIntervalsByKey.entries.removeIf { entry ->
                entry.key != cleanPreserve
            }
            activeCacheKeyByMediaKey.entries.removeIf { entry ->
                entry.value != cleanPreserve
            }
        }

        val appCtx = context.applicationContext ?: context
        val dir = File(appCtx.cacheDir, SESSION_CACHE_DIR_NAME)
        if (!dir.exists()) return
        runCatching {
            dir.listFiles()?.forEach { file ->
                val keepFile = cleanPreserve != null && file.name.startsWith("${cleanPreserve}_")
                if (!keepFile) {
                    runCatching { file.deleteRecursively() }
                }
            }
            if (cleanPreserve == null) {
                runCatching { dir.delete() }
            }
        }.onFailure { err ->
            Log.w(TAG, "Error clearing session video cache: ${err.message}")
        }
    }

    fun getSessionCacheUsedBytes(context: Context): Long {
        val appCtx = context.applicationContext ?: context
        val dir = File(appCtx.cacheDir, SESSION_CACHE_DIR_NAME)
        if (!dir.exists()) return 0L
        return runCatching {
            dir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
        }.getOrDefault(0L)
    }

    private fun buildEffectiveHeaders(url: String, explicitHeaders: Map<String, String>): Map<String, String> {
        val registered = PlaybackHeaderRegistry.getHeaders(url)
        val merged = LinkedHashMap<String, String>(registered.size + explicitHeaders.size + 1)
        merged.putAll(registered)
        merged.putAll(explicitHeaders)
        if (merged.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
            merged["User-Agent"] = FALLBACK_UA
        }
        return merged
    }

    private fun enforceSessionCacheBudget(dir: File, protectedKey: String?) {
        runCatching {
            val files = dir.listFiles()?.filter { it.isFile } ?: return
            var totalBytes = files.sumOf { it.length() }
            if (totalBytes <= MAX_SESSION_CACHE_BYTES) return

            val evictable = files
                .filter { file ->
                    protectedKey == null || !file.name.startsWith("${protectedKey}_")
                }
                .sortedBy { it.lastModified() }

            for (file in evictable) {
                if (totalBytes <= (MAX_SESSION_CACHE_BYTES * 0.80).toLong()) break
                val size = file.length()
                val baseKey = file.name.substringBefore("_v.").substringBefore("_a.")
                if (file.delete()) {
                    totalBytes -= size
                    completedIndex.remove(baseKey)?.let { removed ->
                        PairedAudioRegistry.register(removed.videoUri, null)
                    }
                }
            }
        }
    }

    private suspend fun downloadFileToTemp(
        context: Context,
        url: String,
        headers: Map<String, String>,
        partFile: File,
        finalFile: File,
        usePriorityClient: Boolean = true,
        onTotalKnown: (Long) -> Unit,
        onDeltaBytes: (Long) -> Unit
    ): Boolean {
        testStreamWriterOverride?.let { override ->
            partFile.parentFile?.mkdirs()
            val written = override(url, headers, partFile)
            if (written && partFile.exists() && partFile.length() >= MIN_VALID_MEDIA_BYTES) {
                onTotalKnown(partFile.length())
                onDeltaBytes(partFile.length())
                if (finalFile.exists()) finalFile.delete()
                return partFile.renameTo(finalFile)
            }
            partFile.delete()
            return false
        }

        val client = if (usePriorityClient) {
            AppCacheManager.getPriorityCacheHttpClient(context)
        } else {
            AppCacheManager.getSharedHttpClient(context)
        }
        partFile.parentFile?.mkdirs()
        if (partFile.exists()) partFile.delete()

        val totalLength = probeContentLength(client, url, headers)
        if (totalLength != null && totalLength > MAX_SINGLE_FILE_BYTES) {
            return false
        }
        if (totalLength != null && totalLength > 0L) {
            onTotalKnown(totalLength)
        }

        val success = if (totalLength != null && totalLength >= MIN_BYTES_FOR_PARALLEL_TEMP_CACHE) {
            downloadChunkedRanges(
                client = client,
                url = url,
                headers = headers,
                totalBytes = totalLength,
                partFile = partFile,
                onDeltaBytes = onDeltaBytes
            ) || downloadSingleStream(
                client = client,
                url = url,
                headers = headers,
                partFile = partFile,
                onTotalKnown = { len -> if (len > 0L) onTotalKnown(len) },
                onDeltaBytes = onDeltaBytes
            )
        } else {
            downloadSingleStream(
                client = client,
                url = url,
                headers = headers,
                partFile = partFile,
                onTotalKnown = { len -> if (totalLength == null && len > 0L) onTotalKnown(len) },
                onDeltaBytes = onDeltaBytes
            )
        }

        if (!success || !partFile.exists() || partFile.length() < MIN_VALID_MEDIA_BYTES) {
            runCatching { partFile.delete() }
            return false
        }
        if (finalFile.exists()) {
            runCatching { finalFile.delete() }
        }
        return partFile.renameTo(finalFile)
    }

    private fun probeContentLength(
        client: OkHttpClient,
        url: String,
        headers: Map<String, String>
    ): Long? {
        // First try fast Range 0-0 probe (widely supported by googlevideo.com & CDNs)
        val rangeReq = Request.Builder()
            .url(url)
            .get()
            .apply {
                headers.forEach { (k, v) -> header(k, v) }
                header("Range", "bytes=0-0")
            }
            .build()
        val fromRange = runCatching {
            client.newCall(rangeReq).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) return@use null
                val contentRange = resp.header("Content-Range").orEmpty()
                val slashIdx = contentRange.lastIndexOf('/')
                if (slashIdx > 0) {
                    contentRange.substring(slashIdx + 1).trim().toLongOrNull()?.takeIf { it > 0L }
                } else {
                    resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 1L }
                }
            }
        }.getOrNull()
        if (fromRange != null && fromRange > 0L) return fromRange

        // Fallback to HEAD
        val headReq = Request.Builder()
            .url(url)
            .head()
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .build()
        return runCatching {
            client.newCall(headReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }
                } else null
            }
        }.getOrNull()
    }

    /**
     * Multi-connection parallel ranged downloader for temporary session caching (4..8 simultaneous
     * connections with 256 KB buffers) saturating full available internet bandwidth.
     */
    private suspend fun downloadChunkedRanges(
        client: OkHttpClient,
        url: String,
        headers: Map<String, String>,
        totalBytes: Long,
        partFile: File,
        onDeltaBytes: (Long) -> Unit
    ): Boolean = coroutineScope {
        if (totalBytes < MIN_BYTES_FOR_PARALLEL_TEMP_CACHE || totalBytes > MAX_SINGLE_FILE_BYTES) {
            return@coroutineScope false
        }
        val connCount = when {
            totalBytes >= 16L * 1024L * 1024L -> 8
            totalBytes >= 4L * 1024L * 1024L -> 6
            else -> 4
        }
        val segSize = totalBytes / connCount
        if (segSize <= 0L) return@coroutineScope false
        val ranges = List(connCount) { idx ->
            val start = idx * segSize
            val end = if (idx == connCount - 1) totalBytes - 1L else ((idx + 1) * segSize) - 1L
            start..end
        }

        if (partFile.exists()) partFile.delete()
        RandomAccessFile(partFile, "rw").use { it.setLength(totalBytes) }

        val allOk = runCatching {
            val results = ranges.map { range ->
                async(Dispatchers.IO) {
                    var segOk = false
                    for (attempt in 1..2) {
                        if (!isActive) return@async false
                        val ok = runCatching {
                            val req = Request.Builder()
                                .url(url)
                                .get()
                                .apply {
                                    headers.forEach { (k, v) -> header(k, v) }
                                    header("Range", "bytes=${range.first}-${range.last}")
                                }
                                .build()
                            client.newCall(req).execute().use { resp ->
                                if (resp.code != 206) return@use false
                                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                                if (contentType.contains("text/html") || contentType.contains("application/json")) {
                                    return@use false
                                }
                                val body = resp.body ?: return@use false
                                var writePos = range.first
                                val maxWritePos = range.last + 1L
                                RandomAccessFile(partFile, "rw").use { raf ->
                                    val channel = raf.channel
                                    val buf = ByteArray(TEMP_CACHE_IO_BUFFER_BYTES)
                                    body.byteStream().use { input ->
                                        while (isActive) {
                                            val r = input.read(buf)
                                            if (r <= 0) break
                                            val allowed = minOf(r.toLong(), maxWritePos - writePos).toInt()
                                            if (allowed <= 0) break
                                            val bb = ByteBuffer.wrap(buf, 0, allowed)
                                            while (bb.hasRemaining()) {
                                                writePos += channel.write(bb, writePos)
                                            }
                                            onDeltaBytes(allowed.toLong())
                                        }
                                    }
                                }
                                writePos >= maxWritePos
                            }
                        }.getOrDefault(false)
                        if (ok) {
                            segOk = true
                            break
                        }
                        if (attempt < 2) delay(100L)
                    }
                    segOk
                }
            }.awaitAll()
            results.all { it }
        }.getOrDefault(false)

        if (!allOk) {
            runCatching { partFile.delete() }
        }
        allOk && isActive
    }

    private suspend fun downloadSingleStream(
        client: OkHttpClient,
        url: String,
        headers: Map<String, String>,
        partFile: File,
        onTotalKnown: (Long) -> Unit,
        onDeltaBytes: (Long) -> Unit
    ): Boolean = coroutineScope {
        val req = Request.Builder()
            .url(url)
            .get()
            .apply { headers.forEach { (k, v) -> header(k, v) } }
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 206) return@coroutineScope false
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            if (contentType.contains("text/html") || contentType.contains("application/json")) {
                return@coroutineScope false
            }
            val body = resp.body ?: return@coroutineScope false
            val contentLength = body.contentLength()
            if (contentLength > MAX_SINGLE_FILE_BYTES) return@coroutineScope false
            if (contentLength > 0L) onTotalKnown(contentLength)

            FileOutputStream(partFile).use { fos ->
                val buffer = ByteArray(TEMP_CACHE_IO_BUFFER_BYTES)
                var written = 0L
                body.byteStream().use { input ->
                    while (isActive) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        written += read
                        if (written > MAX_SINGLE_FILE_BYTES) return@coroutineScope false
                        fos.write(buffer, 0, read)
                        onDeltaBytes(read.toLong())
                    }
                }
                fos.flush()
            }
            isActive
        }
    }
}
