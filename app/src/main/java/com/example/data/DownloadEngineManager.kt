package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.DownloadEntity
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaScanner
import com.example.data.local.LocalMediaThumbnailHelper
import com.example.data.remote.MediaStreamResolver
import com.example.model.AppSettings
import com.example.model.AudioDownloadQuality
import com.example.model.DownloadProgressState
import com.example.model.DownloadStatus
import com.example.model.DownloadStorageLocation
import com.example.model.DownloadType
import com.example.model.PreferredQuality
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.viewmodel.MainViewModel
import java.nio.ByteBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

/**
 * Application-scoped persistent download manager handling:
 * - Immediate Room persistence across app/dialog closures
 * - Byte-range Pause / Resume without losing .part progress
 * - Configurable auto-retry & automatic link renewal on expiry/403/410
 * - Speed + ETA computation + live progress StateFlow
 * - Automatic thumbnail download + video midpoint frame extraction fallback
 * - Immediate Local Files sync + Downloads folder export + Rename / Cancel / Delete + Notifications
 */
object DownloadEngineManager {

    private const val TAG = "DownloadEngine"
    const val CHANNEL_ID_DOWNLOADS = "mrtubi_downloads"
    const val EXTRA_OPEN_DOWNLOADS_TAB = "extra_open_downloads_tab"

    private val managerExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Uncaught error in DownloadEngineManager scope: ${throwable.message}", throwable)
    }
    private val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + managerExceptionHandler)

    private const val STREAM_IO_BUFFER_BYTES = 256 * 1024
    private const val SMALL_FILE_CHUNK_BYTES = 512 * 1024L
    private const val STANDARD_CHUNK_BYTES = 1024 * 1024L
    private const val LARGE_FILE_CHUNK_BYTES = 2 * 1024 * 1024L
    private const val VIDEO_PIPELINE_LOOKAHEAD = 3
    private const val AUDIO_PIPELINE_LOOKAHEAD = 2
    private const val MIN_BYTES_FOR_PARALLEL_RANGE = 512_000L
    private const val MEDIUM_FILE_BYTES_FOR_SIX_CONNS = 2_000_000L
    private const val LARGE_FILE_BYTES_FOR_EIGHT_CONNS = 8_000_000L
    private const val XLARGE_FILE_BYTES_FOR_TWELVE_CONNS = 25_000_000L

    private val downloadDispatcher = Dispatcher().apply {
        maxRequests = 128
        maxRequestsPerHost = 64
    }

    private val downloadClient = OkHttpClient.Builder()
        .dispatcher(downloadDispatcher)
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(64, 5, TimeUnit.MINUTES))
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    private val thumbClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _liveProgressMap = MutableStateFlow<Map<String, DownloadProgressState>>(emptyMap())
    val liveProgressMap: StateFlow<Map<String, DownloadProgressState>> = _liveProgressMap.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pausedFlags = ConcurrentHashMap<String, Boolean>()
    private val cancelledFlags = ConcurrentHashMap<String, Boolean>()

    private val maxConcurrentDownloadsFlow = MutableStateFlow(AppSettings.DEFAULT_MAX_CONCURRENT_DOWNLOADS)
    private val runningWorkersCount = AtomicInteger(0)
    private val slotMutex = Mutex()
    private val slotSignal = MutableStateFlow(0L)

    fun setMaxConcurrentDownloads(limit: Int) {
        val clamped = AppSettings.normalizeMaxConcurrentDownloads(limit)
        if (maxConcurrentDownloadsFlow.value != clamped) {
            maxConcurrentDownloadsFlow.value = clamped
            slotSignal.update { it + 1L }
        }
    }

    fun getMaxConcurrentDownloads(): Int = maxConcurrentDownloadsFlow.value

    private suspend inline fun <T> withDynamicDownloadSlot(
        downloadId: String,
        block: () -> T
    ): T? {
        while (true) {
            if (isPausedOrCancelled(downloadId) || !currentCoroutineContext().isActive) return null
            val acquired = slotMutex.withLock {
                if (runningWorkersCount.get() < maxConcurrentDownloadsFlow.value) {
                    runningWorkersCount.incrementAndGet()
                    true
                } else {
                    false
                }
            }
            if (acquired) break
            val observedSignal = slotSignal.value
            slotSignal.first { it != observedSignal || runningWorkersCount.get() < maxConcurrentDownloadsFlow.value }
        }
        return try {
            block()
        } finally {
            runningWorkersCount.decrementAndGet()
            slotSignal.update { it + 1L }
        }
    }

    /**
     * Computes contiguous non-overlapping `[start, end]` inclusive byte ranges for maximum-speed
     * parallel segmented downloading (4..12 concurrent connections saturating full internet speed).
     */
    internal fun computeParallelSegmentRanges(totalBytes: Long): List<LongRange> {
        if (totalBytes < MIN_BYTES_FOR_PARALLEL_RANGE) return emptyList()
        val connCount = when {
            totalBytes >= XLARGE_FILE_BYTES_FOR_TWELVE_CONNS -> 12
            totalBytes >= LARGE_FILE_BYTES_FOR_EIGHT_CONNS -> 8
            totalBytes >= MEDIUM_FILE_BYTES_FOR_SIX_CONNS -> 6
            else -> 4
        }
        val chunkSize = totalBytes / connCount
        if (chunkSize <= 0L) return emptyList()
        return List(connCount) { idx ->
            val start = idx * chunkSize
            val end = if (idx == connCount - 1) totalBytes - 1L else ((idx + 1) * chunkSize) - 1L
            start..end
        }
    }

    /**
     * Computes contiguous non-overlapping `[start, end]` inclusive byte ranges starting strictly
     * from [startOffset] through `totalBytes - 1`. Chunks are capped at 1–2 MB to completely avoid
     * server progressive-stream throttling and eliminate tail-end straggler slowdowns while keeping
     * sequential disk appends exact for instant pause/resume.
     */
    internal fun computeResumableChunkRanges(
        startOffset: Long,
        totalBytes: Long,
        chunkSizeBytes: Long? = null
    ): List<LongRange> {
        val safeStart = startOffset.coerceAtLeast(0L)
        if (totalBytes <= 0L || safeStart >= totalBytes) return emptyList()
        val effectiveChunkSize = (chunkSizeBytes ?: when {
            totalBytes <= 4_000_000L -> SMALL_FILE_CHUNK_BYTES
            totalBytes <= 24_000_000L -> STANDARD_CHUNK_BYTES
            else -> LARGE_FILE_CHUNK_BYTES
        }).coerceAtLeast(64 * 1024L)
        val ranges = ArrayList<LongRange>((((totalBytes - safeStart) + effectiveChunkSize - 1L) / effectiveChunkSize).toInt().coerceAtLeast(1))
        var cursor = safeStart
        while (cursor < totalBytes) {
            val end = minOf(cursor + effectiveChunkSize - 1L, totalBytes - 1L)
            ranges.add(cursor..end)
            cursor = end + 1L
        }
        return ranges
    }

    /**
     * Exponential moving average smoother for download speed to keep speed & ETA steady and jitter-free.
     */
    internal fun computeSmoothedSpeedBps(previousBps: Long, instantBps: Long): Long {
        val clampedInstant = instantBps.coerceAtLeast(0L)
        if (previousBps <= 0L) return clampedInstant
        return ((previousBps * 65L) + (clampedInstant * 35L)) / 100L
    }

    /**
     * Determines whether existing partial bytes on disk should be deleted before starting a download.
     * Partial progress is ONLY cleared when the user explicitly requests Restart or Renew Link.
     */
    internal fun shouldClearPartialProgress(
        restartFromBeginning: Boolean,
        forceRenewLink: Boolean
    ): Boolean = restartFromBeginning || forceRenewLink

    internal data class PartCheckpointMeta(
        val videoTotalBytes: Long = -1L,
        val audioTotalBytes: Long = 0L,
        val hlsVideoCompletedSegs: Int = 0,
        val hlsAudioCompletedSegs: Int = 0
    )

    internal fun partMetaFileFor(basePath: String): File = File("$basePath.part.meta")

    internal fun readPartCheckpointMeta(basePath: String): PartCheckpointMeta {
        val f = partMetaFileFor(basePath)
        if (!f.exists()) return PartCheckpointMeta()
        return runCatching {
            val map = f.readLines()
                .mapNotNull { line ->
                    val idx = line.indexOf('=')
                    if (idx <= 0) null else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
                }
                .toMap()
            PartCheckpointMeta(
                videoTotalBytes = map["videoTotal"]?.toLongOrNull() ?: -1L,
                audioTotalBytes = map["audioTotal"]?.toLongOrNull() ?: 0L,
                hlsVideoCompletedSegs = map["hlsVideoSegs"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                hlsAudioCompletedSegs = map["hlsAudioSegs"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            )
        }.getOrDefault(PartCheckpointMeta())
    }

    internal fun writePartCheckpointMeta(basePath: String, meta: PartCheckpointMeta) {
        runCatching {
            val f = partMetaFileFor(basePath)
            f.parentFile?.let { if (!it.exists()) it.mkdirs() }
            f.writeText(
                buildString {
                    appendLine("videoTotal=${meta.videoTotalBytes}")
                    appendLine("audioTotal=${meta.audioTotalBytes}")
                    appendLine("hlsVideoSegs=${meta.hlsVideoCompletedSegs}")
                    appendLine("hlsAudioSegs=${meta.hlsAudioCompletedSegs}")
                }
            )
        }
    }

    internal fun measureExistingPartialBytes(basePath: String): Long {
        if (basePath.isBlank() || DownloadFolderManager.isContentUri(basePath)) return 0L
        val directVideo = File("$basePath.part").takeIf { it.exists() }?.length() ?: 0L
        val directAudio = File("$basePath.audio.part").takeIf { it.exists() }?.length() ?: 0L
        val hlsVideo = File("$basePath.hls.part").takeIf { it.exists() }?.length() ?: 0L
        val hlsAudio = File("$basePath.hls.audio.part").takeIf { it.exists() }?.length() ?: 0L
        return maxOf(directVideo + directAudio, hlsVideo + hlsAudio)
    }

    internal fun clearAllPartialArtifactsForPath(basePath: String) {
        if (basePath.isBlank() || DownloadFolderManager.isContentUri(basePath)) return
        listOf(
            "$basePath.part",
            "$basePath.audio.part",
            "$basePath.part.meta",
            "$basePath.hls.part",
            "$basePath.hls.audio.part"
        ).forEach { path ->
            runCatching {
                val f = File(path)
                if (f.exists()) f.delete()
            }
        }
    }

    private fun parseTotalBytesFromContentRange(contentRange: String?): Long? {
        if (contentRange.isNullOrBlank()) return null
        val slashIdx = contentRange.lastIndexOf('/')
        if (slashIdx <= 0) return null
        return contentRange.substring(slashIdx + 1).trim().toLongOrNull()?.takeIf { it > 0L }
    }

    internal fun isGoogleVideoMediaUrl(url: String): Boolean {
        val clean = url.trim()
        if (clean.isBlank()) return false
        val host = runCatching { java.net.URI(clean).host?.lowercase() }.getOrNull() ?: return false
        return host == "googlevideo.com" || host.endsWith(".googlevideo.com")
    }

    internal fun extractClenFromUrl(url: String): Long? {
        val match = Regex("""[?&]clen=(\d+)""").find(url) ?: return null
        return match.groupValues.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
    }

    internal fun buildGoogleVideoRangeUrl(url: String, start: Long, end: Long): String {
        val stripped = url
            .replace(Regex("""([?&])range=[^&]*&"""), "$1")
            .replace(Regex("""[?&]range=[^&]*$"""), "")
        val sep = if (stripped.contains("?")) "&" else "?"
        return "${stripped}${sep}range=${start}-${end}"
    }

    internal fun isPartialFileIncompatibleWithNewStream(
        existingPartialBytes: Long,
        probedNewTotalBytes: Long?,
        savedCheckpointTotalBytes: Long
    ): Boolean {
        if (existingPartialBytes <= 0L) return false
        if (probedNewTotalBytes == null || probedNewTotalBytes <= 0L) return false
        if (existingPartialBytes > probedNewTotalBytes) return true
        if (savedCheckpointTotalBytes > 0L && savedCheckpointTotalBytes != probedNewTotalBytes) return true
        return false
    }

    private fun buildMediaRequest(
        url: String,
        requestHeaders: Map<String, String>,
        rangeHeader: String? = null
    ): Request {
        val builder = Request.Builder().url(url)
        if (!rangeHeader.isNullOrBlank()) {
            builder.header("Range", rangeHeader)
        }
        if (requestHeaders.isNotEmpty()) {
            requestHeaders.forEach { (k, v) -> builder.header(k, v) }
        } else {
            builder.header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            )
        }
        return builder.build()
    }

    private fun probeRangeSupportAndTotalLength(
        url: String,
        requestHeaders: Map<String, String>
    ): Long? {
        if (isGoogleVideoMediaUrl(url)) {
            extractClenFromUrl(url)?.let { return it }
        }
        return runCatching {
            val probeReq = buildMediaRequest(url, requestHeaders, "bytes=0-0")
            downloadClient.newCall(probeReq).execute().use { resp ->
                if (resp.code == 206) {
                    val respCt = resp.header("Content-Type")?.lowercase().orEmpty()
                    if (respCt.contains("text/html") || respCt.contains("application/xhtml")) return@use null
                    return@use parseTotalBytesFromContentRange(resp.header("Content-Range"))
                }
                if (resp.code == 200) {
                    val respCt = resp.header("Content-Type")?.lowercase().orEmpty()
                    if (respCt.contains("text/html") || respCt.contains("application/xhtml")) return@use null
                    return@use resp.header("Content-Length")?.trim()?.toLongOrNull()?.takeIf { it > 1024L }
                }
                null
            }
        }.getOrNull()
    }

    /**
     * Smooth, resumable, zero-tail-stall pipelined track downloader.
     * - Always resumes strictly from [destFile.length()] without deleting existing partial bytes.
     * - Uses bounded sequential lookahead (2–3 concurrent 1–2 MB range windows) written strictly
     *   in byte order to disk so `destFile.length()` is ALWAYS a contiguous verified prefix.
     * - Never pre-allocates sparse zeros and never loses partial progress on pause or error.
     */
    private suspend fun downloadTrackResumablePipelined(
        url: String,
        destFile: File,
        requestHeaders: Map<String, String>,
        downloadId: String,
        knownTotalBytes: Long?,
        lookahead: Int,
        onBytesDelta: (Long) -> Unit,
        onServerLinkExpired: () -> Unit = {}
    ): Long {
        destFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
        var existingLen = if (destFile.exists()) destFile.length().coerceAtLeast(0L) else 0L
        val probedTotal = knownTotalBytes?.takeIf { it > 0L }
            ?: probeRangeSupportAndTotalLength(url, requestHeaders)

        if (probedTotal != null && probedTotal > 0L) {
            // Already 100% downloaded on disk — skip re-downloading completely!
            if (existingLen >= probedTotal) {
                if (existingLen > probedTotal) {
                    runCatching {
                        RandomAccessFile(destFile, "rw").use { it.setLength(probedTotal) }
                    }
                }
                return probedTotal
            }

            val isGoogleVideo = isGoogleVideoMediaUrl(url)
            val effectiveChunkSize = if (isGoogleVideo && probedTotal > 4_000_000L) {
                STANDARD_CHUNK_BYTES
            } else {
                null
            }
            val chunks = computeResumableChunkRanges(existingLen, probedTotal, effectiveChunkSize)
            if (chunks.isEmpty()) return existingLen

            val maxPipeline = if (isGoogleVideo) 2 else 3
            val pipelineDepth = lookahead.coerceIn(1, maxPipeline)
            val chunkChannel = kotlinx.coroutines.channels.Channel<kotlinx.coroutines.Deferred<ByteArray>>(capacity = pipelineDepth)

            coroutineScope {
                val producer = launch(Dispatchers.IO) {
                    try {
                        for (range in chunks) {
                            if (isPausedOrCancelled(downloadId) || !isActive) {
                                throw PauseOrCancelInterrupt()
                            }
                            val deferred = async(Dispatchers.IO) {
                                fetchRangeChunkWithRetries(
                                    url = url,
                                    range = range,
                                    requestHeaders = requestHeaders,
                                    downloadId = downloadId,
                                    onServerLinkExpired = onServerLinkExpired
                                )
                            }
                            chunkChannel.send(deferred)
                        }
                    } finally {
                        chunkChannel.close()
                    }
                }

                try {
                    FileOutputStream(destFile, existingLen > 0L).use { output ->
                        for (chunkDeferred in chunkChannel) {
                            if (isPausedOrCancelled(downloadId) || !currentCoroutineContext().isActive) {
                                output.flush()
                                throw PauseOrCancelInterrupt()
                            }
                            val bytes = chunkDeferred.await()
                            if (isPausedOrCancelled(downloadId) || !currentCoroutineContext().isActive) {
                                output.flush()
                                throw PauseOrCancelInterrupt()
                            }
                            output.write(bytes)
                            output.flush()
                            existingLen += bytes.size
                            onBytesDelta(bytes.size.toLong())
                        }
                    }
                    producer.join()
                } catch (e: Throwable) {
                    producer.cancel()
                    runCatching {
                        while (true) {
                            val pending = chunkChannel.tryReceive().getOrNull() ?: break
                            pending.cancel()
                        }
                    }
                    chunkChannel.cancel()
                    throw e
                }
            }
            return existingLen
        }

        // Single-stream resumable fallback when server doesn't advertise Content-Range on probe
        val req = buildMediaRequest(
            url = url,
            requestHeaders = requestHeaders,
            rangeHeader = if (existingLen > 0L) "bytes=$existingLen-" else null
        )
        downloadClient.newCall(req).execute().use { resp ->
            if (resp.code == 416 && existingLen > 0L) {
                val serverTotal = parseTotalBytesFromContentRange(resp.header("Content-Range"))
                if (serverTotal != null && existingLen >= serverTotal) {
                    if (existingLen > serverTotal) {
                        runCatching {
                            RandomAccessFile(destFile, "rw").use { it.setLength(serverTotal) }
                        }
                    }
                    return serverTotal
                }
                // Only if local partial is genuinely incompatible with server length
                throw IllegalStateException("HTTP 416")
            }
            if (!resp.isSuccessful && resp.code != 206) {
                if (resp.code == 403 || resp.code == 410 || resp.code == 404 || resp.code == 302) {
                    onServerLinkExpired()
                }
                throw IllegalStateException("HTTP ${resp.code}")
            }
            val respCt = resp.header("Content-Type")?.lowercase().orEmpty()
            if (respCt.contains("text/html") || respCt.contains("application/xhtml")) {
                onServerLinkExpired()
                throw IllegalStateException("استجابة غير صالحة من الخادم")
            }
            val isPartialResume = resp.code == 206 && existingLen > 0L
            val body = resp.body ?: throw IllegalStateException("استجابة فارغة من الخادم")
            var written = if (isPartialResume) existingLen else 0L
            body.byteStream().use { input ->
                FileOutputStream(destFile, isPartialResume).use { output ->
                    val buf = ByteArray(STREAM_IO_BUFFER_BYTES)
                    var r: Int
                    while (input.read(buf).also { r = it } != -1) {
                        if (isPausedOrCancelled(downloadId) || !currentCoroutineContext().isActive) {
                            output.flush()
                            throw PauseOrCancelInterrupt()
                        }
                        output.write(buf, 0, r)
                        written += r
                        onBytesDelta(r.toLong())
                    }
                    output.flush()
                }
            }
            return written
        }
    }

    private suspend fun fetchRangeChunkWithRetries(
        url: String,
        range: LongRange,
        requestHeaders: Map<String, String>,
        downloadId: String,
        onServerLinkExpired: () -> Unit
    ): ByteArray {
        val rawExpectedLong = range.last - range.first + 1L
        if (rawExpectedLong <= 0L || rawExpectedLong > 8L * 1024L * 1024L) {
            throw IllegalStateException("حجم الجزء غير صالح ($rawExpectedLong)")
        }
        val expectedSize = rawExpectedLong.toInt()
        val useGoogleRangeQuery = isGoogleVideoMediaUrl(url)
        val out = ByteArray(expectedSize)
        var offset = 0
        var lastErr: Throwable? = null
        var retriesUsed = 0
        val maxRetries = 4

        while (offset < expectedSize && retriesUsed < maxRetries) {
            if (isPausedOrCancelled(downloadId) || !currentCoroutineContext().isActive) {
                throw PauseOrCancelInterrupt()
            }
            val subStart = range.first + offset.toLong()
            val subEnd = range.last
            val offsetBeforeAttempt = offset
            try {
                val req = if (useGoogleRangeQuery) {
                    buildMediaRequest(
                        url = buildGoogleVideoRangeUrl(url, subStart, subEnd),
                        requestHeaders = requestHeaders,
                        rangeHeader = null
                    )
                } else {
                    buildMediaRequest(
                        url = url,
                        requestHeaders = requestHeaders,
                        rangeHeader = "bytes=${subStart}-${subEnd}"
                    )
                }
                downloadClient.newCall(req).execute().use { resp ->
                    val statusOk = if (useGoogleRangeQuery) {
                        resp.code == 200 || resp.code == 206
                    } else {
                        resp.code == 206 || (resp.code == 200 && subStart == 0L)
                    }
                    if (!statusOk) {
                        if (resp.code == 403 || resp.code == 410 || resp.code == 404 || resp.code == 302) {
                            onServerLinkExpired()
                        }
                        throw IllegalStateException("Chunk HTTP ${resp.code}")
                    }
                    val respCt = resp.header("Content-Type")?.lowercase().orEmpty()
                    if (respCt.contains("text/html") || respCt.contains("application/xhtml")) {
                        onServerLinkExpired()
                        throw IllegalStateException("استجابة غير صالحة من الخادم")
                    }
                    val body = resp.body ?: throw IllegalStateException("استجابة فارغة من الخادم")
                    body.byteStream().use { input ->
                        while (offset < expectedSize) {
                            if (isPausedOrCancelled(downloadId) || !currentCoroutineContext().isActive) {
                                throw PauseOrCancelInterrupt()
                            }
                            val toRead = minOf(STREAM_IO_BUFFER_BYTES, expectedSize - offset)
                            val r = input.read(out, offset, toRead)
                            if (r == -1) break
                            offset += r
                        }
                    }
                    if (offset == expectedSize) {
                        return out
                    }
                    // Server closed socket early — preserve already-read bytes and continue remaining sub-range!
                    if (offset > offsetBeforeAttempt) {
                        lastErr = IllegalStateException("استجابة جزئية غير مكتملة ($offset/$expectedSize)")
                        retriesUsed++
                        if (retriesUsed < maxRetries) delay(150L * retriesUsed)
                        continue
                    }
                    throw IllegalStateException("فشل قراءة الجزء ($offset/$expectedSize)")
                }
            } catch (p: PauseOrCancelInterrupt) {
                throw p
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastErr = t
                val msg = t.message.orEmpty()
                if (msg.contains("403") || msg.contains("410") || msg.contains("404") || t is OutOfMemoryError) {
                    throw IllegalStateException(msg.ifBlank { "تعذر تحميل جزء من الملف" }, t)
                }
                retriesUsed++
                if (retriesUsed < maxRetries) delay(180L * retriesUsed)
            }
        }
        if (offset == expectedSize) return out
        throw (lastErr as? Exception) ?: IllegalStateException(lastErr?.message ?: "تعذر تحميل جزء من الملف", lastErr)
    }

    fun activeDownloadCount(): Int = activeJobs.values.count { it.isActive }

    fun hasActiveDownloads(): Boolean = activeJobs.values.any { it.isActive }

    @Volatile
    private var startupNormalized = false

    fun downloadsDir(context: Context): File =
        File(context.applicationContext.filesDir, "Video").apply {
            if (!exists()) mkdirs()
        }

    fun audioDownloadsDir(context: Context): File =
        File(context.applicationContext.filesDir, "Audio").apply {
            if (!exists()) mkdirs()
        }

    fun thumbnailsDir(context: Context): File =
        File(downloadsDir(context), "thumbnails").apply {
            if (!exists()) mkdirs()
        }

    fun normalizeOrphanedDownloadsOnStartup(context: Context) {
        if (startupNormalized) return
        startupNormalized = true
        val appCtx = context.applicationContext ?: context
        managerScope.launch {
            runCatching {
                listOfNotNull(
                    appCtx.filesDir,
                    appCtx.cacheDir,
                    appCtx.getExternalFilesDir(null)
                ).forEach { root ->
                    val obsoleteDir = File(root, "rahma_downloads")
                    if (obsoleteDir.exists()) {
                        obsoleteDir.deleteRecursively()
                    }
                }
                val dao = AppDatabase.getDatabase(appCtx).appDao()
                val all = dao.getAllDownloadsOnce()
                all.forEach { entity ->
                    val status = DownloadStatus.fromStored(entity.status)
                    if (status == DownloadStatus.DOWNLOADING && activeJobs[entity.downloadId]?.isActive != true) {
                        val hasPart = findPartFileFor(appCtx, entity) != null
                        val nextStatus = if (hasPart) DownloadStatus.PAUSED else DownloadStatus.FAILED
                        val msg = if (hasPart) "تم إيقاف التنزيل عند إغلاق التطبيق" else "انقطع التنزيل — اضغط إعادة المحاولة"
                        dao.updateDownloadStatus(entity.downloadId, nextStatus.name, msg)
                    } else if (status == DownloadStatus.COMPLETED && entity.thumbnailLocalPath.isBlank()) {
                        ensureCompanionThumbnailAsync(appCtx, entity)
                    }
                }
            }
        }
    }

    /**
     * Lightweight preference reader for custom download folder settings (avoids allocating
     * a full SettingsManager + StateFlows during download startup/finalization).
     */
    private fun readCustomDownloadPrefs(context: Context): Pair<String, String> {
        return runCatching {
            val prefs = context.getSharedPreferences("rahma_settings_prefs", Context.MODE_PRIVATE)
            val treeUri = prefs.getString("custom_download_tree_uri", "")?.trim().orEmpty()
            val folderName = prefs.getString("custom_download_folder_name", "")?.trim().orEmpty()
            treeUri to folderName
        }.getOrDefault("" to "")
    }

    fun startOrEnqueueDownload(
        context: Context,
        song: Song,
        type: DownloadType,
        downloadQuality: PreferredQuality,
        storageLocation: DownloadStorageLocation,
        autoRetryEnabled: Boolean,
        autoRetryMaxCount: Int,
        existingDownloadId: String? = null,
        forceRenewLink: Boolean = false,
        audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
        forceNewCopy: Boolean = false,
        targetHeightPx: Int? = null
    ): String {
        val appCtx = context.applicationContext ?: context
        ensureNotificationChannel(appCtx)
        val dao = AppDatabase.getDatabase(appCtx).appDao()

        val isMainThread = android.os.Looper.myLooper() == android.os.Looper.getMainLooper()
        val safeSongKey = song.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "media" }
        val normalizedYtId = song.youtubeVideoId.trim()
        val liveMatchId = if (existingDownloadId.isNullOrBlank() && !forceNewCopy) {
            liveProgressMap.value.entries.firstOrNull { (_, st) ->
                st.downloadType == type &&
                    st.status == DownloadStatus.DOWNLOADING &&
                    ((normalizedYtId.isNotBlank() && st.song.youtubeVideoId.equals(normalizedYtId, ignoreCase = true)) ||
                        st.song.id == song.id)
            }?.key
        } else null
        if (!liveMatchId.isNullOrBlank() && !forceRenewLink && !forceNewCopy && activeJobs[liveMatchId]?.isActive == true) {
            return liveMatchId
        }
        val existingMatch = if (existingDownloadId.isNullOrBlank() && !forceNewCopy && !isMainThread) {
            runCatching {
                kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                    kotlinx.coroutines.withTimeoutOrNull(450L) {
                        dao.getAllDownloadsOnce().firstOrNull { entity ->
                            entity.downloadType == type.name && (
                                (normalizedYtId.isNotBlank() && entity.youtubeVideoId.equals(normalizedYtId, ignoreCase = true)) ||
                                    entity.songId == song.id
                                )
                        }
                    }
                }
            }.getOrNull()
        } else null

        if (existingMatch != null && !forceRenewLink && !forceNewCopy) {
            val existingStatus = DownloadStatus.fromStored(existingMatch.status)
            val existingReady = DownloadFolderManager.mediaExistsAndNonEmpty(appCtx, existingMatch.localFilePath)
            if (existingStatus == DownloadStatus.COMPLETED && existingReady) {
                managerScope.launch {
                    runCatching {
                        dao.saveDownload(
                            existingMatch.copy(
                                downloadedAt = System.currentTimeMillis(),
                                errorMessage = ""
                            )
                        )
                    }
                }
                return existingMatch.downloadId
            }
            if (existingStatus == DownloadStatus.DOWNLOADING && activeJobs[existingMatch.downloadId]?.isActive == true) {
                return existingMatch.downloadId
            }
        }

        val resolvedDownloadId = existingDownloadId?.takeIf { it.isNotBlank() }
            ?: existingMatch?.downloadId?.takeIf { it.isNotBlank() && !forceNewCopy }
            ?: "dl_${safeSongKey}_${type.name.lowercase()}_${UUID.randomUUID().toString().take(8)}"

        // Cancel any prior running job for the same downloadId and await its exit inside the new job before touching disk
        val priorRunningJob = activeJobs.remove(resolvedDownloadId)
        priorRunningJob?.cancel()
        pausedFlags.remove(resolvedDownloadId)
        cancelledFlags.remove(resolvedDownloadId)

        val priorEntity = if (!forceNewCopy && !isMainThread) {
            runCatching {
                kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                    kotlinx.coroutines.withTimeoutOrNull(450L) {
                        dao.getDownloadById(resolvedDownloadId)
                    }
                }
            }.getOrNull() ?: existingMatch
        } else existingMatch

        val storageDir = if (type == DownloadType.AUDIO_ONLY) audioDownloadsDir(appCtx) else downloadsDir(appCtx)
        val tentativeExt = if (type == DownloadType.AUDIO_ONLY) "m4a" else "mp4"
        val filePrefix = if (type == DownloadType.AUDIO_ONLY) "audio" else "video"
        val defaultTentativeFile = File(storageDir, "${filePrefix}_${resolvedDownloadId}.$tentativeExt")
        val resolvedBasePath = priorEntity?.localFilePath
            ?.takeIf { it.isNotBlank() && !DownloadFolderManager.isContentUri(it) }
            ?: defaultTentativeFile.absolutePath
        val tentativeFile = File(resolvedBasePath)
        val isShortDownload = type != DownloadType.AUDIO_ONLY && (
            song.isShort ||
                song.isPortraitVideo ||
                song.category == SongCategory.REELS ||
                RahmaCatalog.isShortClipSong(song)
        )
        val sourceUrl = song.externalUrl?.takeIf { it.isNotBlank() }
            ?: priorEntity?.sourceUrl?.takeIf { it.isNotBlank() }
            ?: if (song.youtubeVideoId.isNotBlank()) {
                if (isShortDownload) {
                    "https://www.youtube.com/shorts/${song.youtubeVideoId}"
                } else {
                    "https://www.youtube.com/watch?v=${song.youtubeVideoId}"
                }
            } else ""

        val thumbDir = thumbnailsDir(appCtx)
        val thumbFile = File(thumbDir, "$resolvedDownloadId.jpg")
        val bestRemoteThumb = song.thumbnailUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: priorEntity?.thumbnailUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: if (song.youtubeVideoId.isNotBlank()) "https://i.ytimg.com/vi/${song.youtubeVideoId}/hqdefault.jpg" else ""

        val existingPartLen = if (forceRenewLink) 0L else measureExistingPartialBytes(tentativeFile.absolutePath)
        val checkpointMeta = if (forceRenewLink) PartCheckpointMeta() else readPartCheckpointMeta(tentativeFile.absolutePath)
        val checkpointTotal = if (checkpointMeta.videoTotalBytes > 0L) {
            checkpointMeta.videoTotalBytes + checkpointMeta.audioTotalBytes.coerceAtLeast(0L)
        } else -1L
        val priorTotalBytes = priorEntity?.totalBytes ?: -1L
        val preservedTotalBytes = when {
            forceRenewLink -> -1L
            checkpointTotal > 0L -> checkpointTotal
            priorTotalBytes > 0L -> priorTotalBytes
            else -> -1L
        }
        val preservedPercent = when {
            forceRenewLink || existingPartLen <= 0L -> 1
            preservedTotalBytes > 0L -> ((existingPartLen * 95L) / preservedTotalBytes).toInt().coerceIn(1, 95)
            priorEntity != null && priorEntity.progressPercent > 0 -> priorEntity.progressPercent.coerceIn(1, 95)
            else -> 1
        }
        val preservedSizeFormatted = when {
            existingPartLen > 0L && preservedTotalBytes > 0L ->
                "${DownloadProgressState.formatBytesCompact(existingPartLen)} / ${DownloadProgressState.formatBytesCompact(preservedTotalBytes)}"
            existingPartLen > 0L -> DownloadProgressState.formatBytesCompact(existingPartLen)
            else -> "0 KB"
        }

        val initialEntity = DownloadEntity(
            downloadId = resolvedDownloadId,
            songId = song.id,
            title = song.arabicTitle.ifBlank { song.title },
            downloadType = type.name,
            fileSizeFormatted = preservedSizeFormatted,
            downloadedAt = System.currentTimeMillis(),
            durationFormatted = song.durationFormatted.ifBlank { if (type == DownloadType.AUDIO_ONLY) "صوت" else "فيديو" },
            localFilePath = tentativeFile.absolutePath,
            status = DownloadStatus.DOWNLOADING.name,
            progressPercent = preservedPercent,
            downloadedBytes = existingPartLen,
            totalBytes = preservedTotalBytes,
            sourceUrl = sourceUrl,
            youtubeVideoId = song.youtubeVideoId,
            thumbnailUrl = bestRemoteThumb,
            thumbnailLocalPath = if (thumbFile.exists()) thumbFile.absolutePath else "",
            downloadQuality = if (type == DownloadType.AUDIO_ONLY) audioDownloadQuality.name else downloadQuality.name,
            errorMessage = "",
            isShort = isShortDownload,
            channelName = song.composer.trim(),
            folderName = if (storageLocation == DownloadStorageLocation.CUSTOM_FOLDER) {
                val (_, customLabel) = readCustomDownloadPrefs(appCtx)
                val sub = if (type == DownloadType.AUDIO_ONLY) DownloadFolderManager.AUDIO_SUBFOLDER_NAME else DownloadFolderManager.VIDEO_SUBFOLDER_NAME
                if (customLabel.isNotBlank()) "$customLabel / $sub" else sub
            } else {
                "التنزيلات"
            }
        )

        updateLiveProgress(
            resolvedDownloadId,
            DownloadProgressState(
                song = song,
                downloadType = type,
                percent = initialEntity.progressPercent,
                downloadedBytes = existingPartLen,
                totalBytes = preservedTotalBytes,
                speedBytesPerSec = 0L,
                isPaused = false,
                downloadId = resolvedDownloadId,
                status = DownloadStatus.DOWNLOADING
            )
        )

        val job = managerScope.launch {
            // Ensure any cancelled previous worker for this same downloadId releases open file handles before starting
            if (priorRunningJob != null) {
                runCatching { kotlinx.coroutines.withTimeoutOrNull(800L) { priorRunningJob.join() } }
            }
            runCatching { dao.saveDownload(initialEntity) }
            postDownloadNotification(
                context = appCtx,
                downloadId = resolvedDownloadId,
                title = initialEntity.title,
                status = DownloadStatus.DOWNLOADING,
                percent = initialEntity.progressPercent,
                statusLine = if (existingPartLen > 0L) "جارٍ الاستكمال من نقطة التوقف ($preservedPercent%)..." else "في قائمة الانتظار / جارٍ التجهيز..."
            )

            // Kick off companion thumbnail fetch immediately in background (isolated from parent download)
            launch {
                runCatching {
                    val savedThumb = downloadOrExtractThumbnail(
                        context = appCtx,
                        downloadId = resolvedDownloadId,
                        remoteThumbUrl = bestRemoteThumb,
                        ytId = song.youtubeVideoId,
                        videoFilePathIfReady = null
                    )
                    if (!savedThumb.isNullOrBlank()) {
                        dao.updateDownloadThumbnailLocalPath(resolvedDownloadId, savedThumb)
                    }
                }
            }

            try {
                withDynamicDownloadSlot(resolvedDownloadId) {
                    if (isPausedOrCancelled(resolvedDownloadId) || !isActive) return@withDynamicDownloadSlot
                    runDownloadLoop(
                        context = appCtx,
                        downloadId = resolvedDownloadId,
                        song = song,
                        type = type,
                        downloadQuality = downloadQuality,
                        storageLocation = storageLocation,
                        maxAttempts = AppSettings.computeEffectiveRetryAttempts(autoRetryEnabled, autoRetryMaxCount),
                        forceRenewLink = forceRenewLink,
                        initialEntity = initialEntity,
                        audioDownloadQuality = audioDownloadQuality,
                        targetHeightPx = targetHeightPx
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w(TAG, "Download $resolvedDownloadId terminated gracefully: ${t.message}")
                if (!isPausedOrCancelled(resolvedDownloadId)) {
                    val errMsg = t.message?.takeIf { it.isNotBlank() } ?: "تعذر إكمال التنزيل"
                    runCatching {
                        dao.updateDownloadProgress(
                            downloadId = resolvedDownloadId,
                            status = DownloadStatus.FAILED.name,
                            percent = initialEntity.progressPercent,
                            downloadedBytes = initialEntity.downloadedBytes,
                            totalBytes = initialEntity.totalBytes,
                            sizeFormatted = initialEntity.fileSizeFormatted,
                            errorMessage = errMsg
                        )
                        updateLiveProgress(
                            resolvedDownloadId,
                            DownloadProgressState(
                                song = song,
                                downloadType = type,
                                percent = initialEntity.progressPercent,
                                downloadedBytes = initialEntity.downloadedBytes,
                                totalBytes = initialEntity.totalBytes,
                                speedBytesPerSec = 0L,
                                isPaused = false,
                                downloadId = resolvedDownloadId,
                                status = DownloadStatus.FAILED,
                                errorMessage = errMsg
                            )
                        )
                        postDownloadNotification(
                            context = appCtx,
                            downloadId = resolvedDownloadId,
                            title = initialEntity.title,
                            status = DownloadStatus.FAILED,
                            percent = initialEntity.progressPercent,
                            statusLine = "فشل التنزيل — اضغط لإعادة المحاولة"
                        )
                    }
                }
            }
        }
        activeJobs[resolvedDownloadId] = job
        DownloadForegroundService.ensureRunning(appCtx)
        job.invokeOnCompletion {
            activeJobs.remove(resolvedDownloadId, job)
            if (!hasActiveDownloads()) {
                DownloadForegroundService.stopIfIdle(appCtx)
            }
        }
        return resolvedDownloadId
    }

    /**
     * Batch-enqueues an entire playlist of songs into the organized download queue (2 concurrent
     * workers via [downloadConcurrencySemaphore], kept alive by [DownloadForegroundService]).
     * Returns the count of songs newly queued.
     */
    fun enqueuePlaylistDownloads(
        context: Context,
        songs: List<Song>,
        type: DownloadType,
        downloadQuality: PreferredQuality,
        storageLocation: DownloadStorageLocation,
        autoRetryEnabled: Boolean,
        autoRetryMaxCount: Int,
        audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH
    ): Int {
        val appCtx = context.applicationContext ?: context
        val uniqueSongs = songs
            .filter { song ->
                song.youtubeVideoId.isNotBlank() ||
                    !song.externalUrl.isNullOrBlank() ||
                    !song.resolvedStreamUrl.isNullOrBlank()
            }
            .distinctBy { song ->
                song.youtubeVideoId.trim().lowercase().ifBlank { song.id }
            }
        var queued = 0
        for (song in uniqueSongs) {
            startOrEnqueueDownload(
                context = appCtx,
                song = song,
                type = type,
                downloadQuality = downloadQuality,
                storageLocation = storageLocation,
                autoRetryEnabled = autoRetryEnabled,
                autoRetryMaxCount = autoRetryMaxCount,
                audioDownloadQuality = audioDownloadQuality
            )
            queued++
        }
        return queued
    }

    fun pauseDownload(context: Context, downloadId: String) {
        val appCtx = context.applicationContext ?: context
        pausedFlags[downloadId] = true
        val runningJob = activeJobs.remove(downloadId)
        runningJob?.cancel()
        if (!hasActiveDownloads()) {
            DownloadForegroundService.stopIfIdle(appCtx)
        }

        val current = _liveProgressMap.value[downloadId]
        if (current != null) {
            updateLiveProgress(
                downloadId,
                current.copy(
                    isPaused = true,
                    speedBytesPerSec = 0L,
                    status = DownloadStatus.PAUSED
                )
            )
        }
        managerScope.launch {
            runCatching {
                runCatching { kotlinx.coroutines.withTimeoutOrNull(300L) { runningJob?.join() } }
                val dao = AppDatabase.getDatabase(appCtx).appDao()
                val entity = dao.getDownloadById(downloadId) ?: return@runCatching
                // Measure exact flushed bytes on disk so Resume continues from this exact byte offset
                val onDiskBytes = measureExistingPartialBytes(entity.localFilePath)
                    .takeIf { it > 0L } ?: (current?.downloadedBytes ?: entity.downloadedBytes)
                val knownTotal = (current?.totalBytes?.takeIf { it > 0L })
                    ?: entity.totalBytes.takeIf { it > 0L }
                    ?: -1L
                val pausedPct = when {
                    knownTotal > 0L && onDiskBytes > 0L -> ((onDiskBytes * 95L) / knownTotal).toInt().coerceIn(1, 95)
                    current != null -> current.percent.coerceIn(0, 95)
                    else -> entity.progressPercent.coerceIn(0, 95)
                }
                val sizeStr = if (knownTotal > 0L && onDiskBytes > 0L) {
                    "${DownloadProgressState.formatBytesCompact(onDiskBytes)} / ${DownloadProgressState.formatBytesCompact(knownTotal)}"
                } else {
                    DownloadProgressState.formatBytesCompact(onDiskBytes)
                }
                dao.updateDownloadProgress(
                    downloadId = downloadId,
                    status = DownloadStatus.PAUSED.name,
                    percent = pausedPct,
                    downloadedBytes = onDiskBytes,
                    totalBytes = knownTotal,
                    sizeFormatted = sizeStr,
                    errorMessage = ""
                )
                current?.let { live ->
                    updateLiveProgress(
                        downloadId,
                        live.copy(
                            percent = pausedPct,
                            downloadedBytes = onDiskBytes,
                            totalBytes = knownTotal,
                            speedBytesPerSec = 0L,
                            isPaused = true,
                            status = DownloadStatus.PAUSED
                        )
                    )
                }
                postDownloadNotification(
                    context = appCtx,
                    downloadId = downloadId,
                    title = entity.title,
                    status = DownloadStatus.PAUSED,
                    percent = pausedPct,
                    statusLine = "متوقف مؤقتاً ($pausedPct%)"
                )
            }.onFailure { err ->
                Log.w(TAG, "pauseDownload($downloadId) cleanup skipped safely: ${err.message}")
            }
        }
    }

    fun resumeDownload(context: Context, downloadId: String, settings: AppSettings) {
        val appCtx = context.applicationContext ?: context
        managerScope.launch {
            runCatching {
                val dao = AppDatabase.getDatabase(appCtx).appDao()
                val entity = dao.getDownloadById(downloadId) ?: return@runCatching
                val type = if (entity.downloadType == DownloadType.AUDIO_ONLY.name) DownloadType.AUDIO_ONLY else DownloadType.FULL_VIDEO
                val quality = PreferredQuality.entries.firstOrNull { it.name == entity.downloadQuality } ?: settings.downloadQuality
                val audioQ = AudioDownloadQuality.entries.firstOrNull { it.name == entity.downloadQuality } ?: settings.audioDownloadQuality
                val song = entity.toSongSnapshot()
                startOrEnqueueDownload(
                    context = appCtx,
                    song = song,
                    type = type,
                    downloadQuality = quality,
                    storageLocation = settings.downloadStorageLocation,
                    autoRetryEnabled = settings.autoRetryDownload,
                    autoRetryMaxCount = settings.downloadAutoRetryCount,
                    existingDownloadId = downloadId,
                    forceRenewLink = false,
                    audioDownloadQuality = audioQ
                )
            }.onFailure { err ->
                Log.w(TAG, "resumeDownload($downloadId) skipped safely: ${err.message}")
            }
        }
    }

    /**
     * Explicitly restarts a download from 0% when the user taps "إعادة التحميل" (`renewLink = false`)
     * or "تجديد الرابط" (`renewLink = true`). Partial `.part` files are ONLY cleared here (or on cancel/delete),
     * never on pause/error resume. Always cancels and awaits any running worker first to prevent file-handle collisions.
     */
    fun retryDownload(
        context: Context,
        downloadId: String,
        settings: AppSettings,
        renewLink: Boolean,
        restartFromBeginning: Boolean = true
    ) {
        val appCtx = context.applicationContext ?: context
        // Cancel any currently active job for this download immediately so it stops writing before we touch disk
        val priorJob = activeJobs.remove(downloadId)
        priorJob?.cancel()
        pausedFlags.remove(downloadId)
        cancelledFlags.remove(downloadId)

        managerScope.launch {
            runCatching {
                if (priorJob != null) {
                    runCatching { kotlinx.coroutines.withTimeoutOrNull(900L) { priorJob.join() } }
                }
                val dao = AppDatabase.getDatabase(appCtx).appDao()
                val entity = dao.getDownloadById(downloadId) ?: return@runCatching
                if (shouldClearPartialProgress(restartFromBeginning, renewLink)) {
                    if (renewLink) {
                        runCatching { MediaStreamResolver.invalidateCachedStream(entity.sourceUrl, entity.youtubeVideoId) }
                    }
                    // Explicitly requested Restart / Renew Link: clean all partial artifacts AFTER old worker exited
                    clearAllPartialArtifactsForPath(entity.localFilePath)
                    findPartFileFor(appCtx, entity)?.let { runCatching { it.delete() } }
                    runCatching { DownloadFolderManager.deleteMediaAtPath(appCtx, entity.localFilePath) }
                }
                val type = if (entity.downloadType == DownloadType.AUDIO_ONLY.name) DownloadType.AUDIO_ONLY else DownloadType.FULL_VIDEO
                val quality = PreferredQuality.entries.firstOrNull { it.name == entity.downloadQuality } ?: settings.downloadQuality
                val audioQ = AudioDownloadQuality.entries.firstOrNull { it.name == entity.downloadQuality } ?: settings.audioDownloadQuality
                startOrEnqueueDownload(
                    context = appCtx,
                    song = entity.toSongSnapshot(),
                    type = type,
                    downloadQuality = quality,
                    storageLocation = settings.downloadStorageLocation,
                    autoRetryEnabled = settings.autoRetryDownload,
                    autoRetryMaxCount = settings.downloadAutoRetryCount,
                    existingDownloadId = downloadId,
                    forceRenewLink = renewLink || restartFromBeginning,
                    audioDownloadQuality = audioQ
                )
            }.onFailure { err ->
                Log.w(TAG, "retryDownload($downloadId, renewLink=$renewLink) failed safely: ${err.message}")
            }
        }
    }

    fun cancelDownload(context: Context, downloadId: String) {
        val appCtx = context.applicationContext ?: context
        cancelledFlags[downloadId] = true
        pausedFlags.remove(downloadId)
        val runningJob = activeJobs.remove(downloadId)
        runningJob?.cancel()
        removeLiveProgress(downloadId)
        cancelNotification(appCtx, downloadId)
        if (!hasActiveDownloads()) {
            DownloadForegroundService.stopIfIdle(appCtx)
        }

        managerScope.launch {
            runCatching {
                runCatching { kotlinx.coroutines.withTimeoutOrNull(450L) { runningJob?.join() } }
                val dao = AppDatabase.getDatabase(appCtx).appDao()
                val entity = dao.getDownloadById(downloadId)
                if (entity != null) {
                    cleanupDownloadFiles(appCtx, entity)
                    dao.deleteLocalFile("dl_local_${entity.downloadId}")
                }
                dao.deleteDownload(downloadId)
            }.onFailure { err ->
                Log.w(TAG, "cancelDownload($downloadId) cleanup skipped safely: ${err.message}")
            }
        }
    }

    fun deleteDownload(
        context: Context,
        downloadId: String,
        localFilePath: String = "",
        youtubeVideoId: String = "",
        downloadType: String = ""
    ) {
        val appCtx = context.applicationContext ?: context
        cancelledFlags[downloadId] = true
        pausedFlags.remove(downloadId)
        val runningJob = activeJobs.remove(downloadId)
        runningJob?.cancel()
        removeLiveProgress(downloadId)
        cancelNotification(appCtx, downloadId)
        if (!hasActiveDownloads()) {
            DownloadForegroundService.stopIfIdle(appCtx)
        }

        managerScope.launch {
            runCatching { kotlinx.coroutines.withTimeoutOrNull(450L) { runningJob?.join() } }
            val dao = AppDatabase.getDatabase(appCtx).appDao()
            val primaryEntity = dao.getDownloadById(downloadId)
            val effectiveYtId = youtubeVideoId.ifBlank { primaryEntity?.youtubeVideoId.orEmpty() }.trim()
            val effectiveType = downloadType.ifBlank { primaryEntity?.downloadType.orEmpty() }.trim()
            val effectiveLocalPath = localFilePath.ifBlank { primaryEntity?.localFilePath.orEmpty() }.trim()

            // Gather any duplicate rows for the same video + download type so deleting never reveals an older hidden duplicate
            val relatedEntities = buildList {
                if (primaryEntity != null) add(primaryEntity)
                if (effectiveYtId.isNotBlank()) {
                    dao.getDownloadsByYoutubeVideoId(effectiveYtId)
                        .filter { effectiveType.isBlank() || it.downloadType.equals(effectiveType, ignoreCase = true) }
                        .forEach { if (none { existing -> existing.downloadId == it.downloadId }) add(it) }
                }
            }

            relatedEntities.forEach { rel ->
                if (rel.downloadId != downloadId) {
                    cancelledFlags[rel.downloadId] = true
                    pausedFlags.remove(rel.downloadId)
                    activeJobs.remove(rel.downloadId)?.cancel()
                    removeLiveProgress(rel.downloadId)
                    cancelNotification(appCtx, rel.downloadId)
                }
                cleanupDownloadFiles(appCtx, rel)
                dao.deleteLocalFile("dl_local_${rel.downloadId}")
                if (rel.localFilePath.isNotBlank()) {
                    val playableUri = DownloadFolderManager.toPlayableUriString(rel.localFilePath)
                    dao.deleteLocalFilesByPathOrUri(rel.localFilePath, playableUri)
                }
                dao.deleteDownload(rel.downloadId)
            }

            if (effectiveLocalPath.isNotBlank()) {
                DownloadFolderManager.deleteMediaAtPath(appCtx, effectiveLocalPath)
                if (!DownloadFolderManager.isContentUri(effectiveLocalPath)) {
                    runCatching { File("$effectiveLocalPath.part").delete() }
                    runCatching { File("$effectiveLocalPath.audio.part").delete() }
                }
                val playableUri = DownloadFolderManager.toPlayableUriString(effectiveLocalPath)
                dao.deleteLocalFilesByPathOrUri(effectiveLocalPath, playableUri)
                dao.deleteDownloadsByLocalPath(effectiveLocalPath)
            }
            if (effectiveYtId.isNotBlank() && effectiveType.isNotBlank()) {
                dao.deleteDownloadsByVideoAndType(effectiveYtId, effectiveType)
            }
            dao.deleteLocalFile("dl_local_$downloadId")
            dao.deleteDownload(downloadId)
        }
    }

    fun deleteDownloadsForSong(
        context: Context,
        songId: String,
        youtubeVideoId: String = ""
    ) {
        val appCtx = context.applicationContext ?: context
        val cleanYtId = youtubeVideoId.trim()
        // Immediately cancel any active jobs for this song
        val matchingActiveIds = _liveProgressMap.value.values
            .filter { state ->
                state.song.id == songId ||
                    (cleanYtId.isNotBlank() && state.song.youtubeVideoId.equals(cleanYtId, ignoreCase = true))
            }
            .map { it.downloadId }
        matchingActiveIds.forEach { dlId ->
            cancelledFlags[dlId] = true
            pausedFlags.remove(dlId)
            activeJobs.remove(dlId)?.cancel()
            removeLiveProgress(dlId)
            cancelNotification(appCtx, dlId)
        }
        if (!hasActiveDownloads()) {
            DownloadForegroundService.stopIfIdle(appCtx)
        }

        managerScope.launch {
            val dao = AppDatabase.getDatabase(appCtx).appDao()
            val bySong = dao.getDownloadsBySongId(songId)
            val byYt = if (cleanYtId.isNotBlank()) dao.getDownloadsByYoutubeVideoId(cleanYtId) else emptyList()
            val allTargets = (bySong + byYt).distinctBy { it.downloadId }
            allTargets.forEach { entity ->
                cancelledFlags[entity.downloadId] = true
                pausedFlags.remove(entity.downloadId)
                activeJobs.remove(entity.downloadId)?.cancel()
                removeLiveProgress(entity.downloadId)
                cancelNotification(appCtx, entity.downloadId)
                cleanupDownloadFiles(appCtx, entity)
                dao.deleteLocalFile("dl_local_${entity.downloadId}")
                if (entity.localFilePath.isNotBlank()) {
                    val playableUri = DownloadFolderManager.toPlayableUriString(entity.localFilePath)
                    dao.deleteLocalFilesByPathOrUri(entity.localFilePath, playableUri)
                }
                dao.deleteDownload(entity.downloadId)
            }
            dao.deleteDownloadsForSong(songId)
        }
    }

    suspend fun renameDownload(context: Context, downloadId: String, rawNewTitle: String): Boolean =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            val cleanTitle = rawNewTitle.trim()
            if (cleanTitle.isBlank()) return@withContext false
            val appCtx = context.applicationContext ?: context
            val dao = AppDatabase.getDatabase(appCtx).appDao()
            val entity = dao.getDownloadById(downloadId) ?: return@withContext false

            val isContent = DownloadFolderManager.isContentUri(entity.localFilePath)
            val fallbackExt = if (entity.downloadType == DownloadType.AUDIO_ONLY.name) "m4a" else "mp4"
            val ext = if (isContent) fallbackExt else File(entity.localFilePath).extension.ifBlank { fallbackExt }
            val safeFileStem = cleanTitle
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .trim()
                .take(48)
                .ifBlank { downloadId }

            var newPath = entity.localFilePath
            if (isContent) {
                val renamedUri = DownloadFolderManager.renameMediaAtPath(
                    appCtx,
                    entity.localFilePath,
                    "${safeFileStem}_${downloadId.takeLast(6)}.$ext"
                )
                if (!renamedUri.isNullOrBlank()) {
                    newPath = renamedUri
                }
            } else {
                val oldFile = File(entity.localFilePath)
                if (oldFile.exists()) {
                    val parent = oldFile.parentFile ?: downloadsDir(appCtx)
                    var destFile = File(parent, "${safeFileStem}_${downloadId.takeLast(6)}.$ext")
                    if (destFile.absolutePath == oldFile.absolutePath) {
                        destFile = oldFile
                    } else {
                        if (destFile.exists()) destFile.delete()
                        if (oldFile.renameTo(destFile)) {
                            newPath = destFile.absolutePath
                        }
                    }
                } else {
                    // Rename .part too if paused/in-progress
                    val oldPart = File("${entity.localFilePath}.part")
                    if (oldPart.exists()) {
                        val parent = oldPart.parentFile ?: downloadsDir(appCtx)
                        val destBase = File(parent, "${safeFileStem}_${downloadId.takeLast(6)}.$ext")
                        val destPart = File("${destBase.absolutePath}.part")
                        if (oldPart.renameTo(destPart)) {
                            newPath = destBase.absolutePath
                        }
                    }
                }
            }

            dao.updateDownloadTitleAndPath(downloadId, cleanTitle, newPath)
            val oldUri = DownloadFolderManager.toPlayableUriString(entity.localFilePath)
            val newUri = DownloadFolderManager.toPlayableUriString(newPath)
            dao.updateLocalFileTitleAndPath(
                oldFolderPath = entity.localFilePath,
                oldUriString = oldUri,
                newTitle = cleanTitle,
                newUriString = newUri,
                newFolderPath = newPath
            )
            _liveProgressMap.value[downloadId]?.let { existing ->
                updateLiveProgress(
                    downloadId,
                    existing.copy(
                        song = existing.song.copy(
                            title = cleanTitle,
                            arabicTitle = cleanTitle
                        )
                    )
                )
            }
            true
        }

    private suspend fun runDownloadLoop(
        context: Context,
        downloadId: String,
        song: Song,
        type: DownloadType,
        downloadQuality: PreferredQuality,
        storageLocation: DownloadStorageLocation,
        maxAttempts: Int,
        forceRenewLink: Boolean,
        initialEntity: DownloadEntity,
        audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
        targetHeightPx: Int? = null
    ) {
        val dao = AppDatabase.getDatabase(context).appDao()
        val storageDir = downloadsDir(context)
        val sourceUrl = initialEntity.sourceUrl

        val initialIsContent = DownloadFolderManager.isContentUri(initialEntity.localFilePath)
        val initialStagingExt = if (type == DownloadType.AUDIO_ONLY) "m4a" else "mp4"
        val initialStagingPrefix = if (type == DownloadType.AUDIO_ONLY) "audio" else "video"
        var targetFile = if (initialIsContent) {
            File(storageDir, "${initialStagingPrefix}_${downloadId}.$initialStagingExt")
        } else {
            File(initialEntity.localFilePath)
        }
        var partialFile = File("${targetFile.absolutePath}.part")
        var downloadedBytes = if (partialFile.exists()) partialFile.length() else 0L
        var totalExpectedBytes = -1L
        var lastError: Exception? = null
        var resolvedMimeHint = if (type == DownloadType.AUDIO_ONLY) "audio/mp4" else "video/mp4"
        var resolvedExt = targetFile.extension.ifBlank { initialStagingExt }
        var resolvedThumbUrl = initialEntity.thumbnailUrl
        var forceFreshUrl = forceRenewLink
        var activeDownloadQuality = downloadQuality
        var preferSafeProgressive = false
        var preferHlsThisAttempt = false
        var triedHlsAtTargetQuality = false
        var stalledProgressAttempts = 0
        val effectiveMaxAttempts = maxAttempts.coerceAtLeast(6)
        val extractedYtId = MediaStreamResolver.extractYouTubeId(sourceUrl).ifBlank { song.youtubeVideoId.trim() }

        var attempt = 0
        while (attempt < effectiveMaxAttempts) {
            attempt++
            if (isPausedOrCancelled(downloadId) || !coroutineContext.isActive) return
            val bytesAtAttemptStart = measureExistingPartialBytes(targetFile.absolutePath)

            var currentAttemptUrl: String? = null
            var pairedAudioPartFile: File? = null
            try {
                if (attempt >= 4 && extractedYtId.isNotBlank()) {
                    MediaStreamResolver.clearVideoClientCooldowns(extractedYtId)
                }
                if (forceFreshUrl || attempt > 1) {
                    MediaStreamResolver.invalidateCachedStream(sourceUrl, song.youtubeVideoId)
                }
                val activeTargetHeightPx = if (type == DownloadType.FULL_VIDEO) {
                    targetHeightPx?.takeIf { it >= 144 }
                        ?: if (activeDownloadQuality != PreferredQuality.AUTO) activeDownloadQuality.maxHeightPx else null
                } else {
                    null
                }

                // If previous attempt failed on adaptive/muxing, try HLS at the EXACT requested quality before downgrading!
                if (preferHlsThisAttempt && !triedHlsAtTargetQuality) {
                    triedHlsAtTargetQuality = true
                    preferHlsThisAttempt = false
                    val hlsResolved = MediaStreamResolver.resolvePlayableStream(
                        sourceUrl = sourceUrl,
                        videoIdHint = song.youtubeVideoId,
                        preferredQuality = activeDownloadQuality,
                        bypassCache = true,
                        verifyNetworkStream = attempt < effectiveMaxAttempts,
                        requireVideoTrack = type == DownloadType.FULL_VIDEO,
                        audioDownloadQuality = audioDownloadQuality,
                        targetHeightPx = activeTargetHeightPx,
                        preferProgressiveSafe = false
                    )
                    val hlsManifestUrl = hlsResolved.streamUrl?.takeIf {
                        MediaStreamResolver.isDirectMediaUri(it) &&
                            MediaStreamResolver.isHlsStreamUrl(it) &&
                            !MediaStreamResolver.isStreamUrlExpired(it)
                    }
                    if (!hlsManifestUrl.isNullOrBlank()) {
                        val hlsResult = downloadHlsToFile(
                            context = context,
                            dao = dao,
                            downloadId = downloadId,
                            initialEntity = initialEntity,
                            song = song,
                            type = type,
                            manifestUrl = hlsManifestUrl,
                            requestHeaders = hlsResolved.requestHeaders,
                            targetHeightPx = activeTargetHeightPx ?: activeDownloadQuality.maxHeightPx,
                            strictHeightLock = activeTargetHeightPx != null,
                            storageDir = storageDir
                        )
                        if (hlsResult != null) {
                            targetFile = hlsResult.outputFile
                            downloadedBytes = hlsResult.downloadedBytes
                            totalExpectedBytes = hlsResult.downloadedBytes
                            resolvedExt = hlsResult.extension
                            resolvedMimeHint = hlsResult.mimeType
                            dao.updateDownloadTitleAndPath(
                                downloadId = downloadId,
                                newTitle = initialEntity.title,
                                newLocalFilePath = targetFile.absolutePath
                            )
                            lastError = null
                            break
                        }
                    }
                }

                val resolved = MediaStreamResolver.resolveDownloadStream(
                    sourceUrl = sourceUrl,
                    videoIdHint = song.youtubeVideoId,
                    isAudioOnly = type == DownloadType.AUDIO_ONLY,
                    preferredQuality = activeDownloadQuality,
                    audioDownloadQuality = audioDownloadQuality,
                    bypassCache = forceFreshUrl || attempt > 1,
                    preferProgressiveSafe = preferSafeProgressive,
                    targetHeightPx = activeTargetHeightPx
                )
                forceFreshUrl = false

                if (!resolved.thumbnailUrl.isNullOrBlank() && resolvedThumbUrl.isBlank()) {
                    resolvedThumbUrl = resolved.thumbnailUrl
                    val thumbFile = File(thumbnailsDir(context), "$downloadId.jpg")
                    if (!thumbFile.exists()) {
                        downloadOrExtractThumbnail(
                            context = context,
                            downloadId = downloadId,
                            remoteThumbUrl = resolvedThumbUrl,
                            ytId = song.youtubeVideoId,
                            videoFilePathIfReady = null
                        )?.let { saved ->
                            dao.updateDownloadThumbnailLocalPath(downloadId, saved)
                        }
                    }
                }

                val safeSongFallback = song.resolvedStreamUrl?.takeIf {
                    MediaStreamResolver.isDirectMediaUri(it) &&
                        !MediaStreamResolver.isHlsStreamUrl(it) &&
                        !MediaStreamResolver.isStreamUrlExpired(it) &&
                        !MediaStreamResolver.isStreamUrlFailed(it)
                }
                val directNonHlsCandidate = when (type) {
                    DownloadType.AUDIO_ONLY -> resolved.downloadAudioUrl ?: resolved.downloadVideoUrl ?: resolved.streamUrl
                    DownloadType.FULL_VIDEO -> resolved.downloadVideoUrl ?: resolved.streamUrl ?: safeSongFallback
                }?.takeIf {
                    MediaStreamResolver.isDirectMediaUri(it) &&
                        !MediaStreamResolver.isHlsStreamUrl(it) &&
                        !MediaStreamResolver.isStreamUrlExpired(it)
                }

                // Fallback to HLS variant segment download if direct progressive/adaptive formats are unavailable
                if (directNonHlsCandidate == null) {
                    val hlsResolved = MediaStreamResolver.resolvePlayableStream(
                        sourceUrl = sourceUrl,
                        videoIdHint = song.youtubeVideoId,
                        preferredQuality = activeDownloadQuality,
                        bypassCache = true,
                        verifyNetworkStream = attempt < effectiveMaxAttempts,
                        requireVideoTrack = type == DownloadType.FULL_VIDEO,
                        audioDownloadQuality = audioDownloadQuality,
                        targetHeightPx = activeTargetHeightPx,
                        preferProgressiveSafe = false
                    )
                    val hlsManifestUrl = hlsResolved.streamUrl?.takeIf {
                        MediaStreamResolver.isDirectMediaUri(it) &&
                            MediaStreamResolver.isHlsStreamUrl(it) &&
                            !MediaStreamResolver.isStreamUrlExpired(it)
                    }
                    if (!hlsManifestUrl.isNullOrBlank()) {
                        val hlsResult = downloadHlsToFile(
                            context = context,
                            dao = dao,
                            downloadId = downloadId,
                            initialEntity = initialEntity,
                            song = song,
                            type = type,
                            manifestUrl = hlsManifestUrl,
                            requestHeaders = hlsResolved.requestHeaders,
                            targetHeightPx = activeTargetHeightPx ?: activeDownloadQuality.maxHeightPx,
                            strictHeightLock = activeTargetHeightPx != null,
                            storageDir = storageDir
                        )
                        if (hlsResult != null) {
                            targetFile = hlsResult.outputFile
                            downloadedBytes = hlsResult.downloadedBytes
                            totalExpectedBytes = hlsResult.downloadedBytes
                            resolvedExt = hlsResult.extension
                            resolvedMimeHint = hlsResult.mimeType
                            dao.updateDownloadTitleAndPath(
                                downloadId = downloadId,
                                newTitle = initialEntity.title,
                                newLocalFilePath = targetFile.absolutePath
                            )
                            lastError = null
                            break
                        }
                    }
                }

                if (directNonHlsCandidate == null) {
                    lastError = IllegalStateException("تعذر تحميل رابط مباشر صالح للتنزيل في هذه المحاولة")
                    Log.w(TAG, "Download $downloadId attempt $attempt/$effectiveMaxAttempts: no direct link available yet")
                    if (isPausedOrCancelled(downloadId)) return
                    forceFreshUrl = true
                    if (type == DownloadType.FULL_VIDEO) {
                        // NEVER downgrade the user's chosen resolution on retry!
                        // Alternate between adaptive & progressive/HLS sources at the SAME resolution and highest FPS.
                        if (attempt >= 2) {
                            preferSafeProgressive = !preferSafeProgressive
                            triedHlsAtTargetQuality = false
                        }
                    }
                    if (attempt >= 3 && extractedYtId.isNotBlank()) {
                        MediaStreamResolver.clearVideoClientCooldowns(extractedYtId)
                    }
                    if (attempt < effectiveMaxAttempts) {
                        val backoffMs = (attempt * 800L).coerceAtMost(4_000L)
                        delay(backoffMs)
                    }
                    continue
                }
                val candidateUrl = directNonHlsCandidate
                currentAttemptUrl = candidateUrl

                val pairedAudioUrl = if (type == DownloadType.FULL_VIDEO) {
                    resolved.pairedAudioUrl?.takeIf {
                        it != candidateUrl &&
                            MediaStreamResolver.isDirectMediaUri(it) &&
                            !MediaStreamResolver.isHlsStreamUrl(it) &&
                            !MediaStreamResolver.isStreamUrlExpired(it)
                    }
                } else {
                    null
                }

                val isWebmAdaptivePair = pairedAudioUrl != null && (
                    resolved.videoMimeType.contains("webm", ignoreCase = true) ||
                        resolved.audioMimeType.contains("webm", ignoreCase = true) ||
                        resolved.audioMimeType.contains("opus", ignoreCase = true)
                    )
                resolvedMimeHint = when {
                    type == DownloadType.AUDIO_ONLY -> resolved.audioMimeType
                    isWebmAdaptivePair -> "video/webm"
                    else -> resolved.videoMimeType
                }
                resolvedExt = when {
                    pairedAudioUrl != null && isWebmAdaptivePair -> "webm"
                    pairedAudioUrl != null -> "mp4"
                    else -> resolveFileExtension(type, resolvedMimeHint, candidateUrl)
                }

                val filePrefix = if (type == DownloadType.AUDIO_ONLY) "audio" else "video"
                val desiredFile = File(storageDir, "${filePrefix}_${downloadId}.$resolvedExt")
                if (desiredFile.absolutePath != targetFile.absolutePath) {
                    val desiredPart = File("${desiredFile.absolutePath}.part")
                    val oldAudioPart = File("${targetFile.absolutePath}.audio.part")
                    val desiredAudioPart = File("${desiredFile.absolutePath}.audio.part")
                    val oldMeta = partMetaFileFor(targetFile.absolutePath)
                    val desiredMeta = partMetaFileFor(desiredFile.absolutePath)
                    if (partialFile.exists() && !desiredPart.exists()) {
                        partialFile.renameTo(desiredPart)
                    }
                    if (oldAudioPart.exists() && !desiredAudioPart.exists()) {
                        oldAudioPart.renameTo(desiredAudioPart)
                    }
                    if (oldMeta.exists() && !desiredMeta.exists()) {
                        oldMeta.renameTo(desiredMeta)
                    }
                    targetFile = desiredFile
                    partialFile = desiredPart
                    dao.updateDownloadTitleAndPath(
                        downloadId = downloadId,
                        newTitle = initialEntity.title,
                        newLocalFilePath = targetFile.absolutePath
                    )
                }

                // Unified smooth resumable pipelined download (handles single stream AND DASH video+audio concurrently)
                val audioTemp = if (pairedAudioUrl != null) {
                    File("${targetFile.absolutePath}.audio.part").also { pairedAudioPartFile = it }
                } else null

                val probedVideoTotal = probeRangeSupportAndTotalLength(candidateUrl, resolved.requestHeaders)
                val probedAudioTotal = if (pairedAudioUrl != null) {
                    probeRangeSupportAndTotalLength(pairedAudioUrl, resolved.requestHeaders) ?: 0L
                } else 0L

                val checkpoint = readPartCheckpointMeta(targetFile.absolutePath)
                // Preserve exact partial bytes when resuming the SAME stream; reset ONLY if the newly resolved
                // stream has a different byte length (different client/itag/quality) to prevent corrupting the file!
                if (partialFile.exists() && isPartialFileIncompatibleWithNewStream(
                        existingPartialBytes = partialFile.length(),
                        probedNewTotalBytes = probedVideoTotal,
                        savedCheckpointTotalBytes = checkpoint.videoTotalBytes
                    )
                ) {
                    runCatching { partialFile.delete() }
                }
                if (audioTemp != null && audioTemp.exists() && isPartialFileIncompatibleWithNewStream(
                        existingPartialBytes = audioTemp.length(),
                        probedNewTotalBytes = probedAudioTotal.takeIf { it > 0L },
                        savedCheckpointTotalBytes = checkpoint.audioTotalBytes
                    )
                ) {
                    runCatching { audioTemp.delete() }
                }

                val effectiveVideoTotal = probedVideoTotal ?: checkpoint.videoTotalBytes.takeIf { it > 0L }
                val effectiveAudioTotal = if (pairedAudioUrl != null) {
                    probedAudioTotal.takeIf { it > 0L } ?: checkpoint.audioTotalBytes.takeIf { it > 0L } ?: 0L
                } else 0L

                if (effectiveVideoTotal != null && effectiveVideoTotal > 0L) {
                    writePartCheckpointMeta(
                        targetFile.absolutePath,
                        checkpoint.copy(
                            videoTotalBytes = effectiveVideoTotal,
                            audioTotalBytes = effectiveAudioTotal
                        )
                    )
                }

                totalExpectedBytes = if (effectiveVideoTotal != null && effectiveVideoTotal > 0L) {
                    effectiveVideoTotal + effectiveAudioTotal
                } else {
                    initialEntity.totalBytes.takeIf { it > 0L } ?: -1L
                }

                val initialVideoBytes = if (partialFile.exists()) partialFile.length().coerceAtLeast(0L) else 0L
                val initialAudioBytes = if (audioTemp != null && audioTemp.exists()) audioTemp.length().coerceAtLeast(0L) else 0L
                val aggregateBytes = AtomicLong(initialVideoBytes + initialAudioBytes)
                downloadedBytes = aggregateBytes.get()

                val progressReporter = managerScope.launch {
                    var lastEmit = System.currentTimeMillis()
                    var lastDbSync = lastEmit
                    var lastNotif = lastEmit
                    var lastBytesSnapshot = aggregateBytes.get()
                    var smoothedSpeedBps = 0L
                    while (isActive && !isPausedOrCancelled(downloadId)) {
                        delay(260L)
                        val curBytes = aggregateBytes.get()
                        val now = System.currentTimeMillis()
                        val elapsedMs = (now - lastEmit).coerceAtLeast(1L)
                        val delta = (curBytes - lastBytesSnapshot).coerceAtLeast(0L)
                        val instantSpeedBps = (delta * 1000L) / elapsedMs
                        smoothedSpeedBps = computeSmoothedSpeedBps(smoothedSpeedBps, instantSpeedBps)
                        val maxCapPct = if (pairedAudioUrl != null) 92 else 95
                        val pct = if (totalExpectedBytes > 0L) {
                            ((curBytes * maxCapPct.toLong()) / totalExpectedBytes).toInt().coerceIn(1, maxCapPct)
                        } else {
                            (10 + ((curBytes / 65_536L) % (maxCapPct - 10))).toInt().coerceIn(10, maxCapPct - 2)
                        }
                        val progressState = DownloadProgressState(
                            song = song,
                            downloadType = type,
                            percent = pct,
                            downloadedBytes = curBytes,
                            totalBytes = totalExpectedBytes,
                            speedBytesPerSec = smoothedSpeedBps,
                            isPaused = false,
                            downloadId = downloadId,
                            status = DownloadStatus.DOWNLOADING
                        )
                        if (isPausedOrCancelled(downloadId)) break
                        updateLiveProgress(downloadId, progressState)
                        if (now - lastDbSync >= 1_000L && !isPausedOrCancelled(downloadId)) {
                            dao.updateDownloadProgress(
                                downloadId = downloadId,
                                status = DownloadStatus.DOWNLOADING.name,
                                percent = pct,
                                downloadedBytes = curBytes,
                                totalBytes = totalExpectedBytes,
                                sizeFormatted = progressState.sizeProgressFormatted
                            )
                            lastDbSync = now
                        }
                        if (now - lastNotif >= 950L) {
                            postDownloadNotification(
                                context = context,
                                downloadId = downloadId,
                                title = initialEntity.title,
                                status = DownloadStatus.DOWNLOADING,
                                percent = pct,
                                statusLine = "${progressState.sizeProgressFormatted} • ${progressState.speedFormatted} • المتبقي ${progressState.remainingTimeFormatted}"
                            )
                            lastNotif = now
                        }
                        lastEmit = now
                        lastBytesSnapshot = curBytes
                    }
                }

                try {
                    coroutineScope {
                        val videoDeferred = async(Dispatchers.IO) {
                            downloadTrackResumablePipelined(
                                url = candidateUrl,
                                destFile = partialFile,
                                requestHeaders = resolved.requestHeaders,
                                downloadId = downloadId,
                                knownTotalBytes = probedVideoTotal,
                                lookahead = VIDEO_PIPELINE_LOOKAHEAD,
                                onBytesDelta = { delta -> aggregateBytes.addAndGet(delta) },
                                onServerLinkExpired = {
                                    MediaStreamResolver.reportPlaybackFailure(candidateUrl, sourceUrl, song.youtubeVideoId)
                                    forceFreshUrl = true
                                }
                            )
                        }
                        val audioDeferred = if (pairedAudioUrl != null && audioTemp != null) {
                            async(Dispatchers.IO) {
                                downloadTrackResumablePipelined(
                                    url = pairedAudioUrl,
                                    destFile = audioTemp,
                                    requestHeaders = resolved.requestHeaders,
                                    downloadId = downloadId,
                                    knownTotalBytes = probedAudioTotal.takeIf { it > 0L },
                                    lookahead = AUDIO_PIPELINE_LOOKAHEAD,
                                    onBytesDelta = { delta -> aggregateBytes.addAndGet(delta) },
                                    onServerLinkExpired = {
                                        MediaStreamResolver.reportPlaybackFailure(pairedAudioUrl, sourceUrl, song.youtubeVideoId)
                                        forceFreshUrl = true
                                    }
                                )
                            }
                        } else null

                        videoDeferred.await()
                        audioDeferred?.await()
                    }
                } finally {
                    progressReporter.cancel()
                }

                val finalVideoBytes = if (partialFile.exists()) partialFile.length() else 0L
                val finalAudioBytes = if (audioTemp != null && audioTemp.exists()) audioTemp.length() else 0L
                downloadedBytes = (finalVideoBytes + finalAudioBytes).coerceAtLeast(aggregateBytes.get())

                if (finalVideoBytes > 1024L && partialFile.exists()) {
                    if (pairedAudioUrl != null && audioTemp != null) {
                        if (targetFile.exists()) targetFile.delete()
                        val muxedOk = muxMp4VideoAndAudio(partialFile, audioTemp, targetFile)
                        if (!muxedOk || !targetFile.exists() || targetFile.length() <= 1024L) {
                            runCatching { targetFile.delete() }
                            // Clear incompatible/unmuxable partial tracks so the fallback attempt starts cleanly!
                            clearAllPartialArtifactsForPath(targetFile.absolutePath)
                            MediaStreamResolver.reportPlaybackFailure(candidateUrl, sourceUrl, song.youtubeVideoId, coolDownClient = false)
                            if (!triedHlsAtTargetQuality) {
                                preferHlsThisAttempt = true
                            } else {
                                preferSafeProgressive = true
                            }
                            throw IllegalStateException("تعذر دمج الصوت مع الفيديو؛ جارٍ التحويل لمصدر بديل")
                        }
                        clearAllPartialArtifactsForPath(targetFile.absolutePath)
                    } else {
                        if (targetFile.exists()) targetFile.delete()
                        if (!partialFile.renameTo(targetFile)) {
                            partialFile.copyTo(targetFile, overwrite = true)
                            partialFile.delete()
                        }
                        clearAllPartialArtifactsForPath(targetFile.absolutePath)
                    }
                    lastError = null
                    break
                } else {
                    throw IllegalStateException("حجم الملف الناتج غير مكتمل")
                }
            } catch (_: PauseOrCancelInterrupt) {
                // Keep .part and .audio.part intact so Resume continues from the EXACT stopped byte!
                return
            } catch (ce: CancellationException) {
                // Keep .part and .audio.part intact so Resume continues from the EXACT stopped byte!
                return
            } catch (t: Throwable) {
                // Never delete partial files on transient errors — preserve exact downloaded bytes for resume!
                lastError = (t as? Exception) ?: IllegalStateException(t.message ?: "تعذر إكمال التنزيل", t)
                val currentOnDiskBytes = measureExistingPartialBytes(targetFile.absolutePath)
                downloadedBytes = currentOnDiskBytes.coerceAtLeast(downloadedBytes)
                if (currentOnDiskBytes <= bytesAtAttemptStart) {
                    stalledProgressAttempts++
                } else {
                    stalledProgressAttempts = 0
                }
                Log.w(TAG, "Download $downloadId attempt $attempt/$effectiveMaxAttempts failed at $downloadedBytes bytes: ${t.message}")
                if (isPausedOrCancelled(downloadId)) return
                currentAttemptUrl?.let { failedUrl ->
                    MediaStreamResolver.reportPlaybackFailure(failedUrl, sourceUrl, song.youtubeVideoId)
                }
                forceFreshUrl = true
                // Keep resuming the exact same resolution and highest FPS; if stalled, try HLS / alternate source
                // at the EXACT SAME chosen resolution — NEVER silently downgrade the user's resolution!
                val shouldEscalateFallback = currentOnDiskBytes <= 0L || stalledProgressAttempts >= 2 || attempt >= 3
                if (type == DownloadType.FULL_VIDEO && shouldEscalateFallback) {
                    if (!triedHlsAtTargetQuality) {
                        preferHlsThisAttempt = true
                    } else if (!preferSafeProgressive) {
                        clearAllPartialArtifactsForPath(targetFile.absolutePath)
                        preferSafeProgressive = true
                    } else {
                        clearAllPartialArtifactsForPath(targetFile.absolutePath)
                        preferSafeProgressive = false
                        triedHlsAtTargetQuality = false
                        if (extractedYtId.isNotBlank()) {
                            MediaStreamResolver.clearVideoClientCooldowns(extractedYtId)
                        }
                    }
                }
                if (attempt < effectiveMaxAttempts) {
                    val backoffMs = (attempt * 800L).coerceAtMost(4_000L)
                    delay(backoffMs)
                }
            }
        }

        if (isPausedOrCancelled(downloadId)) return

        if (lastError != null) {
            val errMsg = lastError?.message?.takeIf { it.isNotBlank() } ?: "فشل التنزيل"
            val onDiskBytes = measureExistingPartialBytes(targetFile.absolutePath).coerceAtLeast(downloadedBytes)
            val currentPct = if (totalExpectedBytes > 0L && onDiskBytes > 0L) {
                ((onDiskBytes * 95L) / totalExpectedBytes).toInt().coerceIn(1, 95)
            } else {
                initialEntity.progressPercent.takeIf { onDiskBytes > 0L }?.coerceIn(1, 95) ?: 0
            }
            val sizeStr = if (totalExpectedBytes > 0L && onDiskBytes > 0L) {
                "${DownloadProgressState.formatBytesCompact(onDiskBytes)} / ${DownloadProgressState.formatBytesCompact(totalExpectedBytes)}"
            } else {
                DownloadProgressState.formatBytesCompact(onDiskBytes)
            }
            dao.updateDownloadProgress(
                downloadId = downloadId,
                status = DownloadStatus.FAILED.name,
                percent = currentPct,
                downloadedBytes = onDiskBytes,
                totalBytes = totalExpectedBytes,
                sizeFormatted = sizeStr,
                errorMessage = errMsg
            )
            updateLiveProgress(
                downloadId,
                DownloadProgressState(
                    song = song,
                    downloadType = type,
                    percent = currentPct,
                    downloadedBytes = onDiskBytes,
                    totalBytes = totalExpectedBytes,
                    speedBytesPerSec = 0L,
                    isPaused = false,
                    downloadId = downloadId,
                    status = DownloadStatus.FAILED,
                    errorMessage = errMsg
                )
            )
            postDownloadNotification(
                context = context,
                downloadId = downloadId,
                title = initialEntity.title,
                status = DownloadStatus.FAILED,
                percent = currentPct,
                statusLine = if (onDiskBytes > 0L) "توقف التنزيل عند $currentPct% — اضغط للاستكمال" else "فشل التنزيل — اضغط لإعادة المحاولة"
            )
            return
        }

        // Finalize: ensure thumbnail (or extract midpoint video frame if unavailable!), sync Local Files, export to Downloads folder
        val finalSizeBytes = runCatching { targetFile.length() }.getOrDefault(0L).coerceAtLeast(downloadedBytes)
        val sizeFormatted = DownloadProgressState.formatBytesCompact(finalSizeBytes)

        var finalThumbPath = runCatching { dao.getDownloadById(downloadId)?.thumbnailLocalPath.orEmpty() }.getOrDefault("")
        if (finalThumbPath.isBlank() || !runCatching { File(finalThumbPath).exists() }.getOrDefault(false)) {
            finalThumbPath = runCatching {
                downloadOrExtractThumbnail(
                    context = context,
                    downloadId = downloadId,
                    remoteThumbUrl = resolvedThumbUrl,
                    ytId = song.youtubeVideoId,
                    videoFilePathIfReady = if (type == DownloadType.FULL_VIDEO) targetFile.absolutePath else null
                ).orEmpty()
            }.getOrDefault("")
        }

        // Export to unified custom folder (<AppName>/الفيديو or الصوت) or public Downloads folder
        val safeTitleStem = initialEntity.title
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
            .take(44)
            .ifBlank { downloadId }
        val resolvedMime = resolvedMimeHint.ifBlank {
            if (type == DownloadType.AUDIO_ONLY) "audio/mp4" else "video/mp4"
        }
        val exportFileName = "${safeTitleStem}_${type.name.lowercase()}.$resolvedExt"
        val (customTreeUri, customFolderName) = readCustomDownloadPrefs(context)

        var finalLocalFilePath = targetFile.absolutePath
        var finalPlayableUri = Uri.fromFile(targetFile).toString()
        var savedInCustomFolder = false

        if (storageLocation == DownloadStorageLocation.CUSTOM_FOLDER && customTreeUri.isNotBlank()) {
            val savedDocUri = runCatching {
                DownloadFolderManager.saveFileToCustomDownloadFolder(
                    context = context,
                    treeUriString = customTreeUri,
                    sourceFile = targetFile,
                    displayFileName = exportFileName,
                    mimeType = resolvedMime,
                    isAudio = type == DownloadType.AUDIO_ONLY
                )
            }.onFailure { err ->
                Log.w(TAG, "Custom folder export skipped cleanly (keeping internal copy): ${err.message}")
            }.getOrNull()
            if (savedDocUri != null) {
                savedInCustomFolder = true
                finalLocalFilePath = savedDocUri.toString()
                finalPlayableUri = savedDocUri.toString()
                // Keep all downloads solely inside the chosen unified location
                runCatching { targetFile.delete() }
            }
        } else if (storageLocation == DownloadStorageLocation.APP_AND_DEVICE) {
            runCatching {
                exportToDevicePublicDownloads(
                    context = context,
                    sourceFile = targetFile,
                    displayTitle = exportFileName,
                    mimeType = resolvedMime,
                    isAudio = type == DownloadType.AUDIO_ONLY
                )
            }
        }

        if (isPausedOrCancelled(downloadId)) return

        val resolvedFolderName = if (savedInCustomFolder) {
            val sub = if (type == DownloadType.AUDIO_ONLY) {
                DownloadFolderManager.AUDIO_SUBFOLDER_NAME
            } else {
                DownloadFolderManager.VIDEO_SUBFOLDER_NAME
            }
            if (customFolderName.isNotBlank()) {
                "$customFolderName / $sub"
            } else {
                sub
            }
        } else {
            "التنزيلات"
        }

        val embeddedMeta = if (type == DownloadType.FULL_VIDEO) {
            runCatching {
                LocalMediaScanner.extractEmbeddedMetadata(context, finalPlayableUri)
            }.onFailure { err ->
                Log.w(TAG, "Post-download metadata probe skipped safely: ${err.message}")
            }.getOrNull()
        } else null
        val resolvedWidthPx = if (embeddedMeta != null && embeddedMeta.widthPx > 0) embeddedMeta.widthPx else song.widthPx
        val resolvedHeightPx = if (embeddedMeta != null && embeddedMeta.heightPx > 0) embeddedMeta.heightPx else song.heightPx
        val resolvedFrameRateFps = if (embeddedMeta != null && embeddedMeta.frameRateFps > 0f) embeddedMeta.frameRateFps else 0f
        val resolvedDurationFormatted = if (LocalMediaScanner.isValidDurationLabel(initialEntity.durationFormatted)) {
            initialEntity.durationFormatted
        } else if (embeddedMeta != null && embeddedMeta.durationMs > 0L) {
            LocalMediaScanner.formatDuration(embeddedMeta.durationMs)
        } else {
            initialEntity.durationFormatted
        }
        val isPortraitByDimensions = type == DownloadType.FULL_VIDEO &&
            resolvedWidthPx > 0 && resolvedHeightPx > resolvedWidthPx
        val resolvedDurationSec = DownloadFolderManager.parseDurationToSeconds(resolvedDurationFormatted)
            .takeIf { it > 0 } ?: ((embeddedMeta?.durationMs ?: 0L) / 1000L).toInt().coerceAtLeast(0)
        val isShortByActualVideo = when {
            type == DownloadType.AUDIO_ONLY -> false
            isPortraitByDimensions -> true
            resolvedDurationSec in 1..60 -> true
            else -> initialEntity.isShort ||
                initialEntity.sourceUrl.contains("/shorts/", ignoreCase = true) ||
                initialEntity.sourceUrl.contains("/reel/", ignoreCase = true) ||
                initialEntity.sourceUrl.contains("/reels/", ignoreCase = true)
        }

        val completedEntity = initialEntity.copy(
            fileSizeFormatted = sizeFormatted,
            downloadedAt = System.currentTimeMillis(),
            durationFormatted = resolvedDurationFormatted,
            localFilePath = finalLocalFilePath,
            status = DownloadStatus.COMPLETED.name,
            progressPercent = 100,
            downloadedBytes = finalSizeBytes,
            totalBytes = finalSizeBytes,
            thumbnailUrl = resolvedThumbUrl,
            thumbnailLocalPath = finalThumbPath,
            errorMessage = "",
            isShort = isShortByActualVideo,
            channelName = initialEntity.channelName.ifBlank { song.composer.trim() },
            folderName = resolvedFolderName,
            widthPx = resolvedWidthPx,
            heightPx = resolvedHeightPx,
            frameRateFps = resolvedFrameRateFps
        )
        runCatching { dao.saveDownload(completedEntity) }
            .onFailure { err -> Log.w(TAG, "saveDownload completion failed safely: ${err.message}") }

        if (type == DownloadType.FULL_VIDEO) {
            val subfolderLabel = if (savedInCustomFolder) {
                DownloadFolderManager.VIDEO_SUBFOLDER_NAME
            } else {
                "فيديو"
            }
            val displayFolderPath = if (savedInCustomFolder && customFolderName.isNotBlank()) {
                "$customFolderName/$subfolderLabel/$exportFileName"
            } else {
                finalLocalFilePath
            }
            runCatching {
                dao.insertLocalFile(
                    LocalFileEntity(
                        id = "dl_local_$downloadId",
                        uriString = finalPlayableUri,
                        displayName = initialEntity.title,
                        sizeFormatted = sizeFormatted,
                        mimeType = resolvedMimeHint.ifBlank { "video/mp4" },
                        durationFormatted = resolvedDurationFormatted.ifBlank { "فيديو" },
                        mediaType = "VIDEO",
                        folderName = subfolderLabel,
                        sizeBytes = finalSizeBytes,
                        dateModified = runCatching { targetFile.lastModified() }.getOrDefault(0L).takeIf { it > 0L } ?: System.currentTimeMillis(),
                        addedAt = System.currentTimeMillis(),
                        publisherName = song.composer,
                        durationMs = embeddedMeta?.durationMs ?: 0L,
                        widthPx = resolvedWidthPx,
                        heightPx = resolvedHeightPx,
                        frameRateFps = resolvedFrameRateFps,
                        folderPath = displayFolderPath,
                        thumbnailLocalPath = finalThumbPath
                    )
                )
            }.onFailure { err -> Log.w(TAG, "insertLocalFile after download skipped safely: ${err.message}") }
        }

        removeLiveProgress(downloadId)
        val verifiedQualityHint = if (type == DownloadType.FULL_VIDEO && resolvedWidthPx > 0 && resolvedHeightPx > 0) {
            val shortSide = minOf(resolvedWidthPx, resolvedHeightPx)
            val fpsInt = if (resolvedFrameRateFps > 0f) kotlin.math.round(resolvedFrameRateFps).toInt() else 0
            " • ${PreferredQuality.formatHeightWithFpsBadge(shortSide, fpsInt)}"
        } else ""
        val completionLine = if (savedInCustomFolder) {
            val folderTag = if (type == DownloadType.AUDIO_ONLY) DownloadFolderManager.AUDIO_SUBFOLDER_NAME else DownloadFolderManager.VIDEO_SUBFOLDER_NAME
            "اكتمل التنزيل ($sizeFormatted$verifiedQualityHint) — محفوظ في مجلد $folderTag"
        } else {
            "اكتمل التنزيل ($sizeFormatted$verifiedQualityHint) — محفوظ في التنزيلات والملفات المحلية"
        }
        postDownloadNotification(
            context = context,
            downloadId = downloadId,
            title = initialEntity.title,
            status = DownloadStatus.COMPLETED,
            percent = 100,
            statusLine = completionLine
        )
    }

    private fun ensureCompanionThumbnailAsync(context: Context, entity: DownloadEntity) {
        managerScope.launch {
            val saved = downloadOrExtractThumbnail(
                context = context,
                downloadId = entity.downloadId,
                remoteThumbUrl = entity.thumbnailUrl,
                ytId = entity.youtubeVideoId,
                videoFilePathIfReady = if (entity.downloadType != DownloadType.AUDIO_ONLY.name) entity.localFilePath else null
            )
            if (!saved.isNullOrBlank()) {
                val dao = AppDatabase.getDatabase(context).appDao()
                dao.updateDownloadThumbnailLocalPath(entity.downloadId, saved)
                dao.updateLocalFileThumbnailPath("dl_local_${entity.downloadId}", saved)
            }
        }
    }

    internal suspend fun downloadOrExtractThumbnail(
        context: Context,
        downloadId: String,
        remoteThumbUrl: String,
        ytId: String,
        videoFilePathIfReady: String?,
        forceReplaceWithRemote: Boolean = false,
        isAudioOnly: Boolean = false
    ): String? {
        val destFile = File(thumbnailsDir(context), "$downloadId.jpg")
        val hasExisting = destFile.exists() && destFile.length() > 64L
        if (hasExisting && !forceReplaceWithRemote) return destFile.absolutePath

        val candidates = buildList {
            if (remoteThumbUrl.startsWith("http", ignoreCase = true)) add(remoteThumbUrl)
            if (ytId.isNotBlank()) {
                add("https://i.ytimg.com/vi/$ytId/hqdefault.jpg")
                add("https://i.ytimg.com/vi/$ytId/mqdefault.jpg")
            }
        }.distinct()

        for (url in candidates) {
            val ok = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
                    .build()
                thumbClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching false
                    val bytes = resp.body?.bytes() ?: return@runCatching false
                    if (bytes.size < 200) return@runCatching false
                    destFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
                    destFile.writeBytes(bytes)
                    true
                }
            }.getOrDefault(false)
            if (ok && destFile.exists() && destFile.length() > 64L) {
                return destFile.absolutePath
            }
        }

        if (hasExisting) return destFile.absolutePath

        // Automatic local thumbnail extraction if remote thumbnail unavailable (supports both file paths & content:// URIs)
        if (!videoFilePathIfReady.isNullOrBlank()) {
            val canExtract = videoFilePathIfReady.startsWith("content://", ignoreCase = true) ||
                videoFilePathIfReady.startsWith("file://", ignoreCase = true) ||
                File(videoFilePathIfReady).exists()
            if (canExtract) {
                return if (isAudioOnly) {
                    LocalMediaThumbnailHelper.extractAndSaveAudioCoverThumbnail(
                        context = context,
                        audioFilePath = videoFilePathIfReady,
                        destThumbnailFile = destFile
                    )
                } else {
                    LocalMediaThumbnailHelper.extractAndSaveMidpointThumbnail(
                        context = context,
                        videoFilePath = videoFilePathIfReady,
                        destThumbnailFile = destFile
                    )
                }
            }
        }
        return null
    }

    private fun exportToDevicePublicDownloads(
        context: Context,
        sourceFile: File,
        displayTitle: String,
        mimeType: String,
        isAudio: Boolean
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val appFolder = DownloadFolderManager.resolveAppFolderName(context)
                val leafFolder = if (isAudio) DownloadFolderManager.AUDIO_SUBFOLDER_NAME else DownloadFolderManager.VIDEO_SUBFOLDER_NAME
                val subDir = "${Environment.DIRECTORY_DOWNLOADS}/$appFolder/$leafFolder"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, displayTitle)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, subDir)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(collection, values) ?: return
                try {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            input.copyTo(out, bufferSize = STREAM_IO_BUFFER_BYTES)
                        }
                    } ?: run {
                        runCatching { resolver.delete(itemUri, null, null) }
                        return
                    }
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                } catch (writeErr: Throwable) {
                    runCatching { resolver.delete(itemUri, null, null) }
                    throw writeErr
                }
            } else {
                val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                val appFolder = DownloadFolderManager.resolveAppFolderName(context)
                val leafFolder = if (isAudio) DownloadFolderManager.AUDIO_SUBFOLDER_NAME else DownloadFolderManager.VIDEO_SUBFOLDER_NAME
                val externalDir = baseDir?.let { File(File(it, appFolder), leafFolder) }
                if (externalDir != null) {
                    if (!externalDir.exists()) externalDir.mkdirs()
                    val dest = File(externalDir, displayTitle)
                    sourceFile.copyTo(dest, overwrite = true)
                    runCatching {
                        MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mimeType), null)
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Public Downloads export skipped: ${t.message}")
        }
    }

    private fun cleanupDownloadFiles(context: Context, entity: DownloadEntity) {
        DownloadFolderManager.deleteMediaAtPath(context, entity.localFilePath)
        clearAllPartialArtifactsForPath(entity.localFilePath)
        findPartFileFor(context, entity)?.let { runCatching { it.delete() } }
        if (entity.thumbnailLocalPath.isNotBlank()) {
            runCatching { File(entity.thumbnailLocalPath).delete() }
        }
        runCatching { File(thumbnailsDir(context), "${entity.downloadId}.jpg").delete() }
    }

    private fun findPartFileFor(context: Context, entity: DownloadEntity): File? {
        val exact = findPartFileForPath(entity.localFilePath)
        if (exact != null) return exact
        val candidateDirs = listOf(downloadsDir(context), audioDownloadsDir(context))
        for (dir in candidateDirs) {
            val found = dir.listFiles()?.firstOrNull { file ->
                file.name.endsWith(".part") && file.name.contains(entity.downloadId)
            }
            if (found != null) return found
        }
        return null
    }

    private fun findPartFileForPath(localFilePath: String): File? {
        val f = File("$localFilePath.part")
        return if (f.exists() && f.length() > 0L) f else null
    }

    private fun resolveFileExtension(type: DownloadType, mimeHint: String, url: String): String {
        val lowerMime = mimeHint.lowercase()
        val lowerUrl = url.lowercase()
        return when {
            type == DownloadType.FULL_VIDEO -> if (lowerMime.contains("webm") || lowerUrl.contains(".webm")) "webm" else "mp4"
            lowerMime.contains("mpeg") || lowerUrl.contains(".mp3") -> "mp3"
            lowerMime.contains("webm") -> "webm"
            else -> "m4a"
        }
    }

    private fun isPausedOrCancelled(downloadId: String): Boolean =
        pausedFlags[downloadId] == true || cancelledFlags[downloadId] == true

    private fun updateLiveProgress(downloadId: String, state: DownloadProgressState) {
        _liveProgressMap.update { current ->
            current + (downloadId to state)
        }
    }

    private fun removeLiveProgress(downloadId: String) {
        _liveProgressMap.update { current ->
            current - downloadId
        }
    }

    private fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID_DOWNLOADS) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID_DOWNLOADS,
                    "إدارة التنزيلات",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "تتبع حالة تقدم التنزيلات واكتمالها"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun postDownloadNotification(
        context: Context,
        downloadId: String,
        title: String,
        status: DownloadStatus,
        percent: Int,
        statusLine: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        // When only 1 active/paused download is running, DownloadForegroundService displays THAT download directly
        // with Pause/Resume & Cancel actions so there is strictly ONE notification (never a duplicate!).
        val activeOrPausedCount = _liveProgressMap.value.values.count {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PAUSED
        }
        if ((status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PAUSED) &&
            activeOrPausedCount <= 1 &&
            hasActiveDownloads()
        ) {
            cancelIndividualNotification(context, downloadId)
            return
        }

        runCatching {
            val openDownloadsIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_DOWNLOADS_TAB, true)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                downloadId.hashCode(),
                openDownloadsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val smallIcon = when (status) {
                DownloadStatus.COMPLETED -> android.R.drawable.stat_sys_download_done
                DownloadStatus.FAILED -> android.R.drawable.stat_notify_error
                DownloadStatus.PAUSED -> android.R.drawable.ic_media_pause
                DownloadStatus.DOWNLOADING -> android.R.drawable.stat_sys_download
            }

            val subLabel = when (status) {
                DownloadStatus.COMPLETED -> "اكتمل التنزيل"
                DownloadStatus.FAILED -> "تعذر التنزيل"
                DownloadStatus.PAUSED -> "متوقف مؤقتاً"
                DownloadStatus.DOWNLOADING -> "تنزيل نشط"
            }

            val isOngoingStatus = status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PAUSED
            val builder = NotificationCompat.Builder(context, CHANNEL_ID_DOWNLOADS)
                .setSmallIcon(smallIcon)
                .setContentTitle(title.ifBlank { "تنزيل وسائط" })
                .setContentText(statusLine)
                .setSubText(subLabel)
                .setContentIntent(pendingIntent)
                .setOnlyAlertOnce(true)
                .setSilent(isOngoingStatus)
                .setOngoing(status == DownloadStatus.DOWNLOADING)
                .setAutoCancel(status == DownloadStatus.COMPLETED || status == DownloadStatus.FAILED)
                .apply {
                    // Only group active/paused child notifications under the FGS group summary;
                    // COMPLETED and FAILED notifications stay standalone so they never collide with FGS teardown.
                    if (isOngoingStatus) {
                        setGroup(DownloadForegroundService.GROUP_KEY_DOWNLOADS)
                        setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
                    }
                }

            if (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PAUSED) {
                val isPaused = status == DownloadStatus.PAUSED
                val toggleIntent = Intent(context, DownloadNotificationActionReceiver::class.java).apply {
                    action = if (isPaused) {
                        DownloadNotificationActionReceiver.ACTION_RESUME_DOWNLOAD
                    } else {
                        DownloadNotificationActionReceiver.ACTION_PAUSE_DOWNLOAD
                    }
                    putExtra(DownloadNotificationActionReceiver.EXTRA_DOWNLOAD_ID, downloadId)
                }
                val togglePending = PendingIntent.getBroadcast(
                    context,
                    ("toggle_" + downloadId).hashCode(),
                    toggleIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val cancelIntent = Intent(context, DownloadNotificationActionReceiver::class.java).apply {
                    action = DownloadNotificationActionReceiver.ACTION_CANCEL_DOWNLOAD
                    putExtra(DownloadNotificationActionReceiver.EXTRA_DOWNLOAD_ID, downloadId)
                }
                val cancelPending = PendingIntent.getBroadcast(
                    context,
                    ("cancel_" + downloadId).hashCode(),
                    cancelIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    if (isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                    if (isPaused) "استئناف" else "إيقاف مؤقت",
                    togglePending
                )
                builder.addAction(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "إلغاء",
                    cancelPending
                )
            }

            if (status == DownloadStatus.DOWNLOADING) {
                builder.setProgress(100, percent.coerceIn(0, 100), percent <= 1)
            } else if (status == DownloadStatus.PAUSED) {
                builder.setProgress(100, percent.coerceIn(0, 100), false)
            } else {
                builder.setProgress(0, 0, false)
            }

            NotificationManagerCompat.from(context).notify(
                ("mrtubi_dl_" + downloadId).hashCode(),
                builder.build()
            )
        }
    }

    internal fun cancelIndividualNotification(context: Context, downloadId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(("mrtubi_dl_" + downloadId).hashCode())
        }
    }

    private fun cancelNotification(context: Context, downloadId: String) {
        cancelIndividualNotification(context, downloadId)
    }

    private fun DownloadEntity.toSongSnapshot(): Song {
        return Song(
            id = songId,
            title = title,
            arabicTitle = title,
            category = SongCategory.LATEST,
            durationFormatted = durationFormatted,
            youtubeVideoId = youtubeVideoId,
            thumbnailUrl = thumbnailUrl.ifBlank {
                if (youtubeVideoId.isNotBlank()) "https://i.ytimg.com/vi/$youtubeVideoId/hqdefault.jpg" else null
            },
            externalUrl = sourceUrl.ifBlank {
                if (youtubeVideoId.isNotBlank()) {
                    if (isShort) "https://www.youtube.com/shorts/$youtubeVideoId" else "https://www.youtube.com/watch?v=$youtubeVideoId"
                } else null
            },
            isShort = isShort || sourceUrl.contains("/shorts/", ignoreCase = true) || durationFormatted.trim() in listOf("ريلز", "شورتس"),
            mediaType = if (downloadType == DownloadType.AUDIO_ONLY.name) "AUDIO" else "VIDEO"
        )
    }

    internal fun selectMuxerOutputFormat(videoMime: String, audioMime: String): Int? {
        val v = videoMime.trim().lowercase()
        val a = audioMime.trim().lowercase()
        val isWebmVideo = v == "video/x-vnd.on2.vp9" || v == "video/x-vnd.on2.vp8" || v.contains("vp9") || v.contains("vp8")
        val isWebmAudio = a == "audio/opus" || a == "audio/vorbis" || a.contains("opus") || a.contains("vorbis")
        if (isWebmVideo && isWebmAudio) {
            return MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
        }
        val isAv1 = v == "video/av01" || v.contains("av01")
        val isMp4Video = v == "video/avc" || v == "video/hevc" || v == "video/mp4v-es" || v == "video/3gpp" ||
            (isAv1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        val isMp4Audio = a == "audio/mp4a-latm" || a == "audio/mpeg" || a == "audio/ac3" ||
            a == "audio/eac3" || a == "audio/3gpp" || a == "audio/amr-wb" || a == "audio/flac" ||
            a.contains("mp4a") || a.contains("aac")
        if (isMp4Video && isMp4Audio) {
            return MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
        }
        return null
    }

    internal fun computeNormalizedMuxTimestampUs(
        rawPtsUs: Long,
        baseStartUs: Long,
        lastWrittenPtsUs: Long
    ): Long {
        val shifted = (rawPtsUs - baseStartUs).coerceAtLeast(0L)
        return when {
            lastWrittenPtsUs < 0L -> shifted
            shifted < lastWrittenPtsUs -> lastWrittenPtsUs
            else -> shifted
        }
    }

    internal fun muxMp4VideoAndAudio(videoFile: File, audioFile: File, outputFile: File): Boolean {
        var videoExtractor: MediaExtractor? = null
        var audioExtractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        return try {
            videoExtractor = MediaExtractor().apply { setDataSource(videoFile.absolutePath) }
            audioExtractor = MediaExtractor().apply { setDataSource(audioFile.absolutePath) }

            var videoTrackIndex = -1
            var videoFormat: MediaFormat? = null
            for (i in 0 until videoExtractor.trackCount) {
                val fmt = videoExtractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/", ignoreCase = true)) {
                    videoTrackIndex = i
                    videoFormat = fmt
                    break
                }
            }

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until audioExtractor.trackCount) {
                val fmt = audioExtractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/", ignoreCase = true)) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }

            if (videoTrackIndex < 0 || videoFormat == null || audioTrackIndex < 0 || audioFormat == null) {
                return false
            }

            val videoMime = videoFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            val audioMime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            val muxerOutputFormat = selectMuxerOutputFormat(videoMime, audioMime) ?: run {
                Log.w(TAG, "Incompatible tracks for MediaMuxer: video=$videoMime audio=$audioMime")
                return false
            }

            videoExtractor.selectTrack(videoTrackIndex)
            audioExtractor.selectTrack(audioTrackIndex)

            // Determine shared origin timestamp so exact relative A/V sync offset is preserved losslessly
            val firstVideoPts = videoExtractor.sampleTime.takeIf { it >= 0L } ?: 0L
            val firstAudioPts = audioExtractor.sampleTime.takeIf { it >= 0L } ?: 0L
            val sharedBaseStartUs = minOf(firstVideoPts, firstAudioPts)

            val videoMaxInput = if (videoFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                runCatching { videoFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }.getOrDefault(0)
            } else 0
            val audioMaxInput = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                runCatching { audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }.getOrDefault(0)
            } else 0
            val maxCap = if (com.example.data.cache.DevicePerformanceProfile.isLiteModeActive) {
                2 * 1024 * 1024 // 2 MB cap in Lite Mode
            } else {
                8 * 1024 * 1024 // 8 MB cap to safely hold 4K/8K keyframes without truncation
            }
            val bufferCapacity = maxOf(512 * 1024, videoMaxInput, audioMaxInput)
                .coerceAtMost(maxCap)

            muxer = MediaMuxer(outputFile.absolutePath, muxerOutputFormat)
            if (videoFormat.containsKey(MediaFormat.KEY_ROTATION)) {
                val rotation = runCatching { videoFormat.getInteger(MediaFormat.KEY_ROTATION) }.getOrDefault(0)
                if (rotation == 90 || rotation == 180 || rotation == 270) {
                    runCatching { muxer.setOrientationHint(rotation) }
                }
            }
            val muxVideoTrack = muxer.addTrack(videoFormat)
            val muxAudioTrack = muxer.addTrack(audioFormat)
            muxer.start()
            muxerStarted = true

            val buffer = try {
                ByteBuffer.allocate(bufferCapacity)
            } catch (_: OutOfMemoryError) {
                ByteBuffer.allocate(512 * 1024)
            }
            val bufferInfo = MediaCodec.BufferInfo()

            // Lossless interleaved remux: zero re-encoding, every single original video/audio sample preserved
            // in chronological PTS order so original frame rate (24/30/60/120fps) and A/V sync remain exact.
            var hasVideoSample = videoExtractor.sampleTime >= 0L
            var hasAudioSample = audioExtractor.sampleTime >= 0L
            var lastVideoPtsUs = -1L
            var lastAudioPtsUs = -1L

            while (hasVideoSample || hasAudioSample) {
                val nextVideoPts = if (hasVideoSample) videoExtractor.sampleTime.coerceAtLeast(0L) else Long.MAX_VALUE
                val nextAudioPts = if (hasAudioSample) audioExtractor.sampleTime.coerceAtLeast(0L) else Long.MAX_VALUE
                val writeVideo = hasVideoSample && (!hasAudioSample || nextVideoPts <= nextAudioPts)

                val extractor = if (writeVideo) videoExtractor else audioExtractor
                val targetTrack = if (writeVideo) muxVideoTrack else muxAudioTrack

                buffer.clear()
                bufferInfo.offset = 0
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) {
                    if (writeVideo) hasVideoSample = false else hasAudioSample = false
                    continue
                }
                bufferInfo.size = sampleSize
                val rawPts = extractor.sampleTime.coerceAtLeast(0L)
                val normalizedPts = if (writeVideo) {
                    computeNormalizedMuxTimestampUs(rawPts, sharedBaseStartUs, lastVideoPtsUs).also {
                        lastVideoPtsUs = it
                    }
                } else {
                    computeNormalizedMuxTimestampUs(rawPts, sharedBaseStartUs, lastAudioPtsUs).also {
                        lastAudioPtsUs = it
                    }
                }
                bufferInfo.presentationTimeUs = normalizedPts
                val rawFlags = extractor.sampleFlags
                bufferInfo.flags = if ((rawFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                muxer.writeSampleData(targetTrack, buffer, bufferInfo)
                val advanced = extractor.advance()
                if (!advanced || extractor.sampleTime < 0L) {
                    if (writeVideo) hasVideoSample = false else hasAudioSample = false
                }
            }
            true
        } catch (t: Throwable) {
            Log.w(TAG, "MediaMuxer failed safely: ${t.message}")
            false
        } finally {
            // Stop and release in SEPARATE runCatching blocks so a failed stop() NEVER leaks native MediaMuxer!
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            runCatching { videoExtractor?.release() }
            runCatching { audioExtractor?.release() }
        }
    }

    private data class HlsDownloadResult(
        val outputFile: File,
        val downloadedBytes: Long,
        val extension: String,
        val mimeType: String
    )

    private fun resolveHlsRelativeUrl(baseUrl: String, relative: String): String? {
        val clean = relative.trim()
        if (clean.isBlank()) return null
        return runCatching {
            val resolved = java.net.URI(baseUrl).resolve(clean).toString()
            resolved.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
        }.getOrNull() ?: clean.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
    }

    private fun fetchHlsText(url: String, headers: Map<String, String>): String? {
        val req = Request.Builder()
            .url(url)
            .get()
            .apply {
                if (headers.isNotEmpty()) {
                    headers.forEach { (k, v) -> header(k, v) }
                } else {
                    header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    )
                }
            }
            .build()
        return runCatching {
            downloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) return null
                resp.body?.string()
            }
        }.getOrNull()
    }

    private suspend fun fetchHlsSegmentBytesWithRetries(
        segUrl: String,
        requestHeaders: Map<String, String>,
        downloadId: String,
        label: String
    ): ByteArray {
        var lastErr: Throwable? = null
        for (tryNum in 1..3) {
            if (isPausedOrCancelled(downloadId) || !currentCoroutineContext().isActive) {
                throw PauseOrCancelInterrupt()
            }
            try {
                val segReq = buildMediaRequest(segUrl, requestHeaders)
                downloadClient.newCall(segReq).execute().use { segResp ->
                    if (!segResp.isSuccessful && segResp.code != 206) {
                        val code = segResp.code
                        if (code == 403 || code == 404 || code == 410) {
                            throw IllegalStateException("$label HTTP $code")
                        }
                        throw IllegalStateException("$label transient HTTP $code")
                    }
                    return segResp.body?.bytes() ?: ByteArray(0)
                }
            } catch (p: PauseOrCancelInterrupt) {
                throw p
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastErr = t
                val msg = t.message.orEmpty()
                if (msg.contains("HTTP 403") || msg.contains("HTTP 404") || msg.contains("HTTP 410")) {
                    throw t
                }
                if (tryNum < 3) delay(200L * tryNum)
            }
        }
        throw (lastErr ?: IllegalStateException("$label failed"))
    }

    private suspend fun downloadHlsToFile(
        context: Context,
        dao: com.example.data.local.AppDao,
        downloadId: String,
        initialEntity: DownloadEntity,
        song: Song,
        type: DownloadType,
        manifestUrl: String,
        requestHeaders: Map<String, String>,
        targetHeightPx: Int,
        strictHeightLock: Boolean = true,
        storageDir: File
    ): HlsDownloadResult? {
        val masterBody = fetchHlsText(manifestUrl, requestHeaders) ?: return null
        if (!masterBody.contains("#EXTM3U", ignoreCase = true)) return null

        var variantUrl = manifestUrl
        var variantBody = masterBody
        var separateAudioPlaylistUrl: String? = null

        if (masterBody.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
            val lines = masterBody.lineSequence().map { it.trim() }.toList()
            data class HlsAudioTrack(val groupId: String, val isDefault: Boolean, val uri: String)
            val audioTracks = lines.filter {
                it.startsWith("#EXT-X-MEDIA:", ignoreCase = true) &&
                    it.contains("TYPE=AUDIO", ignoreCase = true) &&
                    it.contains("URI=\"", ignoreCase = true)
            }.mapNotNull { line ->
                val uri = Regex("""URI="([^"]+)"""").find(line)?.groupValues?.getOrNull(1)
                    ?.let { resolveHlsRelativeUrl(manifestUrl, it) } ?: return@mapNotNull null
                val groupId = Regex("""GROUP-ID="([^"]+)"""").find(line)?.groupValues?.getOrNull(1).orEmpty()
                val isDef = line.contains("DEFAULT=YES", ignoreCase = true)
                HlsAudioTrack(groupId = groupId, isDefault = isDef, uri = uri)
            }
            val defaultAudioUri = (audioTracks.firstOrNull { it.isDefault } ?: audioTracks.firstOrNull())?.uri

            if (type == DownloadType.AUDIO_ONLY && defaultAudioUri != null) {
                variantUrl = defaultAudioUri
            } else {
                val variants = MediaStreamResolver.parseHlsMasterVariantsWithFps(masterBody, manifestUrl)
                    .filter { it.uri.isNotBlank() }
                if (variants.isEmpty()) return null
                // Prefer exact target resolution + HIGHEST available FRAME-RATE first (never silently downgrade an explicit selection!)
                val exactVariants = variants.filter { it.heightPx == targetHeightPx }
                val variantPool = when {
                    exactVariants.isNotEmpty() -> exactVariants
                    strictHeightLock -> return null
                    else -> {
                        val atOrBelow = variants.filter { it.heightPx in 1..targetHeightPx }
                        val nearestPool = atOrBelow.ifEmpty { variants }
                        val nearestHeight = nearestPool.minByOrNull { kotlin.math.abs(it.heightPx - targetHeightPx) }?.heightPx
                            ?: return null
                        nearestPool.filter { it.heightPx == nearestHeight }
                    }
                }
                val nonAv1Variants = variantPool.filter { it.codecWeight > 1 }.ifEmpty { variantPool }
                val pickedVariant = nonAv1Variants.minWithOrNull(
                    compareBy<com.example.data.remote.HlsMasterVariant>(
                        { -it.frameRate },
                        { -it.codecWeight },
                        { -it.bandwidth }
                    )
                ) ?: nonAv1Variants.first()
                variantUrl = pickedVariant.uri
                if (type == DownloadType.FULL_VIDEO) {
                    val matchedAudio = if (pickedVariant.audioGroupId.isNotBlank()) {
                        audioTracks.firstOrNull {
                            it.groupId.equals(pickedVariant.audioGroupId, ignoreCase = true) && it.isDefault
                        } ?: audioTracks.firstOrNull {
                            it.groupId.equals(pickedVariant.audioGroupId, ignoreCase = true)
                        }
                    } else null
                    separateAudioPlaylistUrl = matchedAudio?.uri ?: defaultAudioUri
                }
            }
            variantBody = fetchHlsText(variantUrl, requestHeaders) ?: return null
        }

        fun extractSegmentList(playlistUrl: String, playlistBody: String): Pair<Boolean, List<String>> {
            val pLines = playlistBody.lineSequence().map { it.trim() }.toList()
            val initUri = pLines
                .firstOrNull { it.startsWith("#EXT-X-MAP:", ignoreCase = true) }
                ?.let { Regex("""URI="([^"]+)"""").find(it)?.groupValues?.getOrNull(1) }
                ?.let { resolveHlsRelativeUrl(playlistUrl, it) }
            val segs = buildList {
                if (initUri != null) add(initUri)
                pLines
                    .filter { it.isNotEmpty() && !it.startsWith("#") }
                    .mapNotNull { resolveHlsRelativeUrl(playlistUrl, it) }
                    .forEach { add(it) }
            }
            val fmp4 = initUri != null || segs.any { it.contains(".m4s", ignoreCase = true) || it.contains(".mp4", ignoreCase = true) }
            return fmp4 to segs
        }

        val (isFmp4, segmentUrls) = extractSegmentList(variantUrl, variantBody)
        if (segmentUrls.isEmpty()) return null

        val ext = when {
            type == DownloadType.AUDIO_ONLY && isFmp4 -> "m4a"
            isFmp4 || separateAudioPlaylistUrl != null -> "mp4"
            else -> "ts"
        }
        val mime = when (ext) {
            "m4a" -> "audio/mp4"
            "mp4" -> "video/mp4"
            else -> "video/mp2t"
        }
        val filePrefix = if (type == DownloadType.AUDIO_ONLY) "audio" else "video"
        val outFile = File(storageDir, "${filePrefix}_${downloadId}.$ext")
        val partFile = File("${outFile.absolutePath}.hls.part")
        val audioPartFile = File("${outFile.absolutePath}.hls.audio.part")
        var hlsCheckpoint = readPartCheckpointMeta(outFile.absolutePath)
        val resumeVideoSegOffset = if (partFile.exists() && partFile.length() > 0L) {
            hlsCheckpoint.hlsVideoCompletedSegs.coerceIn(0, segmentUrls.size)
        } else 0
        if (resumeVideoSegOffset == 0 && partFile.exists()) {
            partFile.delete()
        }

        var totalWritten = if (resumeVideoSegOffset > 0) partFile.length() else 0L
        val totalSegs = segmentUrls.size
        var lastEmitTime = System.currentTimeMillis()
        var lastDbSyncTime = lastEmitTime
        var lastNotifTime = lastEmitTime
        var bytesSinceLastEmit = 0L
        var smoothedSpeedBps = 0L

        try {
            val maxVideoPct = if (separateAudioPlaylistUrl != null) 78L else 94L
            val hlsBatchSize = if (com.example.data.cache.DevicePerformanceProfile.isLiteModeActive) 3 else 4
            val remainingVideoSegs = segmentUrls.drop(resumeVideoSegOffset)
            if (remainingVideoSegs.isNotEmpty()) {
                FileOutputStream(partFile, resumeVideoSegOffset > 0).use { out ->
                    var completedCount = resumeVideoSegOffset
                    val batches = remainingVideoSegs.chunked(hlsBatchSize)
                    for (batch in batches) {
                        if (isPausedOrCancelled(downloadId) || !currentCoroutineContext().isActive) {
                            out.flush()
                            throw PauseOrCancelInterrupt()
                        }
                        val fetchedBytesList = coroutineScope {
                            batch.map { segUrl ->
                                async(Dispatchers.IO) {
                                    fetchHlsSegmentBytesWithRetries(
                                        segUrl = segUrl,
                                        requestHeaders = requestHeaders,
                                        downloadId = downloadId,
                                        label = "HLS segment"
                                    )
                                }
                            }.awaitAll()
                        }
                        for (segBytes in fetchedBytesList) {
                            if (isPausedOrCancelled(downloadId) || !currentCoroutineContext().isActive) {
                                out.flush()
                                throw PauseOrCancelInterrupt()
                            }
                            if (segBytes.isNotEmpty()) {
                                out.write(segBytes)
                                totalWritten += segBytes.size
                                bytesSinceLastEmit += segBytes.size
                            }
                            completedCount++
                        }
                        out.flush()
                        hlsCheckpoint = hlsCheckpoint.copy(hlsVideoCompletedSegs = completedCount)
                        writePartCheckpointMeta(outFile.absolutePath, hlsCheckpoint)

                        val now = System.currentTimeMillis()
                        val elapsedMs = (now - lastEmitTime).coerceAtLeast(1L)
                        if (elapsedMs >= 260L || completedCount >= totalSegs) {
                            val instantSpeed = (bytesSinceLastEmit * 1000L) / elapsedMs
                            smoothedSpeedBps = computeSmoothedSpeedBps(smoothedSpeedBps, instantSpeed)
                            val pct = ((completedCount.toLong() * maxVideoPct) / totalSegs.coerceAtLeast(1)).toInt().coerceIn(2, 95)
                            val progressState = DownloadProgressState(
                                song = song,
                                downloadType = type,
                                percent = pct,
                                downloadedBytes = totalWritten,
                                totalBytes = -1L,
                                speedBytesPerSec = smoothedSpeedBps,
                                isPaused = false,
                                downloadId = downloadId,
                                status = DownloadStatus.DOWNLOADING
                            )
                            updateLiveProgress(downloadId, progressState)
                            if (now - lastDbSyncTime >= 1_000L) {
                                dao.updateDownloadProgress(
                                    downloadId = downloadId,
                                    status = DownloadStatus.DOWNLOADING.name,
                                    percent = pct,
                                    downloadedBytes = totalWritten,
                                    totalBytes = -1L,
                                    sizeFormatted = progressState.sizeProgressFormatted
                                )
                                lastDbSyncTime = now
                            }
                            if (now - lastNotifTime >= 950L) {
                                postDownloadNotification(
                                    context = context,
                                    downloadId = downloadId,
                                    title = initialEntity.title,
                                    status = DownloadStatus.DOWNLOADING,
                                    percent = pct,
                                    statusLine = "${progressState.sizeProgressFormatted} • ${progressState.speedFormatted}"
                                )
                                lastNotifTime = now
                            }
                            lastEmitTime = now
                            bytesSinceLastEmit = 0L
                        }
                    }
                    out.flush()
                }
            }
            if (totalWritten <= 1024L || !partFile.exists()) {
                return null
            }

            // If HLS master playlist has a separate audio rendition, resume/download audio segments and mux cleanly.
            if (type == DownloadType.FULL_VIDEO && separateAudioPlaylistUrl != null) {
                val audioBody = fetchHlsText(separateAudioPlaylistUrl, requestHeaders)
                if (audioBody != null) {
                    val (_, audioSegs) = extractSegmentList(separateAudioPlaylistUrl, audioBody)
                    if (audioSegs.isNotEmpty()) {
                        val resumeAudioSegOffset = if (audioPartFile.exists() && audioPartFile.length() > 0L) {
                            hlsCheckpoint.hlsAudioCompletedSegs.coerceIn(0, audioSegs.size)
                        } else 0
                        if (resumeAudioSegOffset == 0 && audioPartFile.exists()) {
                            audioPartFile.delete()
                        }
                        var audioWritten = if (resumeAudioSegOffset > 0) audioPartFile.length() else 0L
                        val remainingAudioSegs = audioSegs.drop(resumeAudioSegOffset)
                        if (remainingAudioSegs.isNotEmpty()) {
                            val hlsAudioBatchSize = 6
                            FileOutputStream(audioPartFile, resumeAudioSegOffset > 0).use { aOut ->
                                var audioCompleted = resumeAudioSegOffset
                                val audioBatches = remainingAudioSegs.chunked(hlsAudioBatchSize)
                                for (aBatch in audioBatches) {
                                    if (isPausedOrCancelled(downloadId) || !currentCoroutineContext().isActive) {
                                        aOut.flush()
                                        throw PauseOrCancelInterrupt()
                                    }
                                    val fetchedAudioList = coroutineScope {
                                        aBatch.map { aSegUrl ->
                                            async(Dispatchers.IO) {
                                                fetchHlsSegmentBytesWithRetries(
                                                    segUrl = aSegUrl,
                                                    requestHeaders = requestHeaders,
                                                    downloadId = downloadId,
                                                    label = "HLS audio segment"
                                                )
                                            }
                                        }.awaitAll()
                                    }
                                    for (segBytes in fetchedAudioList) {
                                        if (isPausedOrCancelled(downloadId) || !currentCoroutineContext().isActive) {
                                            aOut.flush()
                                            throw PauseOrCancelInterrupt()
                                        }
                                        if (segBytes.isNotEmpty()) {
                                            aOut.write(segBytes)
                                            audioWritten += segBytes.size
                                            totalWritten += segBytes.size
                                        }
                                        audioCompleted++
                                    }
                                    aOut.flush()
                                    hlsCheckpoint = hlsCheckpoint.copy(hlsAudioCompletedSegs = audioCompleted)
                                    writePartCheckpointMeta(outFile.absolutePath, hlsCheckpoint)
                                }
                                aOut.flush()
                            }
                        }
                        if (audioWritten > 1024L && audioPartFile.exists()) {
                            if (outFile.exists()) outFile.delete()
                            val muxedOk = muxMp4VideoAndAudio(partFile, audioPartFile, outFile)
                            if (muxedOk && outFile.exists() && outFile.length() > 1024L) {
                                clearAllPartialArtifactsForPath(outFile.absolutePath)
                                return HlsDownloadResult(
                                    outputFile = outFile,
                                    downloadedBytes = outFile.length(),
                                    extension = "mp4",
                                    mimeType = "video/mp4"
                                )
                            }
                            runCatching { outFile.delete() }
                        }
                    }
                }
            }

            if (outFile.exists()) outFile.delete()
            if (!partFile.renameTo(outFile)) {
                partFile.copyTo(outFile, overwrite = true)
                partFile.delete()
            }
            clearAllPartialArtifactsForPath(outFile.absolutePath)
            return HlsDownloadResult(
                outputFile = outFile,
                downloadedBytes = totalWritten,
                extension = ext,
                mimeType = mime
            )
        } catch (p: PauseOrCancelInterrupt) {
            // Preserve HLS partial files and segment checkpoint so Resume continues from the exact segment!
            throw p
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "HLS fallback download interrupted safely: ${t.message}")
            return null
        }
    }

    private class PauseOrCancelInterrupt : Exception()
}

