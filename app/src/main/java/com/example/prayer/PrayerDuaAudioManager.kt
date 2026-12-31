package com.example.prayer

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.data.cache.AppCacheManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages recorded Arabic Dua audio recitations:
 * - Streaming playback of authentic recorded voices
 * - Offline download to private app storage (filesDir/prayer_duas) with live progress
 * - Instant offline playback once downloaded, plus pause/resume/stop & delete controls
 */
class PrayerDuaAudioManager(
    context: Context,
    private val scope: CoroutineScope,
    private val streamUrlResolver: suspend (PrayerDuaTrack) -> String? = { null },
    private val streamSourcesResolver: (suspend (PrayerDuaTrack) -> List<ResolvedDuaAudioSource>)? = null,
    private val onStatusMessage: (String) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val storageDir: File = File(appContext.filesDir, "prayer_duas").apply { mkdirs() }

    private val _libraryState = MutableStateFlow(PrayerDuaLibraryState())
    val libraryState: StateFlow<PrayerDuaLibraryState> = _libraryState.asStateFlow()

    private val downloadJobs = ConcurrentHashMap<String, Job>()
    private var resolvePlayJob: Job? = null
    private var progressTickerJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var isPlayerPrepared: Boolean = false
    private var completionCallback: (() -> Unit)? = null

    init {
        refreshDownloadedStates()
    }

    fun getLocalFile(duaId: String): File = File(storageDir, "${duaId}.m4a")

    fun isDownloaded(duaId: String): Boolean {
        val f = getLocalFile(duaId)
        return f.exists() && f.length() >= MIN_VALID_AUDIO_BYTES
    }

    fun refreshDownloadedStates() {
        val scanned = PrayerSupplications.RECORDED_DUAS.associate { track ->
            val file = getLocalFile(track.id)
            val existing = _libraryState.value.downloads[track.id]
            val state = when {
                existing != null &&
                    (existing.status == PrayerDuaDownloadStatus.DOWNLOADING ||
                        existing.status == PrayerDuaDownloadStatus.RESOLVING) -> existing
                file.exists() && file.length() >= MIN_VALID_AUDIO_BYTES -> PrayerDuaDownloadState(
                    duaId = track.id,
                    status = PrayerDuaDownloadStatus.DOWNLOADED,
                    progress = 1f,
                    fileSizeBytes = file.length(),
                    localFilePath = file.absolutePath
                )
                else -> PrayerDuaDownloadState(
                    duaId = track.id,
                    status = PrayerDuaDownloadStatus.NOT_DOWNLOADED
                )
            }
            track.id to state
        }
        _libraryState.update { it.copy(downloads = scanned) }
    }

    private suspend fun resolveCandidateSources(track: PrayerDuaTrack): List<ResolvedDuaAudioSource> {
        val ordered = LinkedHashMap<String, ResolvedDuaAudioSource>()
        fun addCandidate(url: String?, headers: Map<String, String> = emptyMap()) {
            val clean = url?.trim().orEmpty()
            if (clean.isBlank()) return
            if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
                return
            }
            if (!ordered.containsKey(clean)) {
                ordered[clean] = ResolvedDuaAudioSource(url = clean, headers = headers)
            }
        }

        val multi = streamSourcesResolver?.let { resolver ->
            runCatching { resolver(track) }.getOrNull()
        }.orEmpty()
        multi.forEach { addCandidate(it.url, it.headers) }

        if (ordered.isEmpty()) {
            val single = runCatching { streamUrlResolver(track) }.getOrNull()
            addCandidate(single)
        }
        addCandidate(track.fallbackAudioUrl)
        track.fallbackAudioUrls.forEach { addCandidate(it) }
        return ordered.values.toList()
    }

    private fun buildHeadersForSource(source: ResolvedDuaAudioSource): Map<String, String> {
        val merged = linkedMapOf<String, String>()
        source.headers.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) {
                merged[k] = v
            }
        }
        val hasUserAgent = merged.keys.any { it.equals("User-Agent", ignoreCase = true) }
        if (!hasUserAgent) {
            merged["User-Agent"] = USER_AGENT
        }
        val hasAccept = merged.keys.any { it.equals("Accept", ignoreCase = true) }
        if (!hasAccept) {
            merged["Accept"] = "*/*"
        }
        return merged
    }

    private fun isLikelyHtmlOrJsonPayload(file: File): Boolean {
        return runCatching {
            val probe = ByteArray(128)
            val count = file.inputStream().use { it.read(probe) }
            if (count <= 0) return@runCatching true
            val head = String(probe, 0, count, Charsets.UTF_8).trimStart().lowercase()
            head.startsWith("<!doctype") ||
                head.startsWith("<html") ||
                head.startsWith("<head") ||
                head.startsWith("<?xml") ||
                head.startsWith("{\"error") ||
                head.startsWith("#extm3u")
        }.getOrDefault(false)
    }

    private fun downloadFromCandidate(
        client: okhttp3.OkHttpClient,
        track: PrayerDuaTrack,
        source: ResolvedDuaAudioSource,
        partFile: File,
        useRangeHeader: Boolean,
        isJobActive: () -> Boolean
    ): Boolean {
        val headers = buildHeadersForSource(source)
        val reqBuilder = Request.Builder().url(source.url)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        reqBuilder.header("Accept-Encoding", "identity")
        if (useRangeHeader) {
            reqBuilder.header("Range", "bytes=0-")
        }

        client.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val contentType = response.header("Content-Type").orEmpty().lowercase()
            if (contentType.contains("text/html") ||
                contentType.contains("application/xhtml") ||
                contentType.contains("application/json") ||
                contentType.contains("mpegurl")
            ) {
                throw IllegalStateException("Non-audio response: $contentType")
            }

            val body = response.body ?: throw IllegalStateException("Empty body")
            val totalBytes = body.contentLength()
            var downloadedBytes = 0L
            var lastReportMs = 0L

            if (partFile.exists()) partFile.delete()
            FileOutputStream(partFile).use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (isJobActive()) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        val now = System.currentTimeMillis()
                        if (now - lastReportMs >= 160L) {
                            lastReportMs = now
                            val frac = if (totalBytes > 0L) {
                                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0.02f, 0.99f)
                            } else {
                                ((downloadedBytes % 1_500_000L) / 1_500_000f).coerceIn(0.05f, 0.95f)
                            }
                            updateDownloadState(
                                PrayerDuaDownloadState(
                                    duaId = track.id,
                                    status = PrayerDuaDownloadStatus.DOWNLOADING,
                                    progress = frac,
                                    fileSizeBytes = downloadedBytes
                                )
                            )
                        }
                    }
                }
            }
        }

        if (!partFile.exists() || partFile.length() < MIN_VALID_AUDIO_BYTES || isLikelyHtmlOrJsonPayload(partFile)) {
            runCatching { partFile.delete() }
            throw IllegalStateException("Invalid or incomplete audio payload")
        }
        return true
    }

    fun downloadDua(track: PrayerDuaTrack) {
        if (isDownloaded(track.id)) {
            refreshDownloadedStates()
            onStatusMessage("تم تنزيل «${track.titleArabic}» مسبقاً وجاهز للتشغيل بدون إنترنت")
            return
        }
        if (downloadJobs[track.id]?.isActive == true) return

        updateDownloadState(
            PrayerDuaDownloadState(
                duaId = track.id,
                status = PrayerDuaDownloadStatus.RESOLVING,
                progress = 0f
            )
        )

        val job = scope.launch(Dispatchers.IO) {
            val partFile = File(storageDir, "${track.id}.part")
            val finalFile = getLocalFile(track.id)
            try {
                val candidates = resolveCandidateSources(track)
                if (candidates.isEmpty()) {
                    updateDownloadState(
                        PrayerDuaDownloadState(
                            duaId = track.id,
                            status = PrayerDuaDownloadStatus.ERROR,
                            errorMessage = "تعذر العثور على مصدر الصوت، تحقق من اتصال الإنترنت"
                        )
                    )
                    withContext(Dispatchers.Main) {
                        onStatusMessage("تعذر تنزيل «${track.titleArabic}» — تحقق من اتصال الإنترنت")
                    }
                    return@launch
                }

                updateDownloadState(
                    PrayerDuaDownloadState(
                        duaId = track.id,
                        status = PrayerDuaDownloadStatus.DOWNLOADING,
                        progress = 0.02f
                    )
                )

                val client = AppCacheManager.getSharedHttpClient(appContext)
                    .newBuilder()
                    .followRedirects(true)
                    .followSslRedirects(true)
                    .build()

                var succeeded = false
                var lastFailure: Throwable? = null
                for (candidate in candidates) {
                    if (!isActive) throw CancellationException("Download cancelled")
                    val primaryOk = runCatching {
                        downloadFromCandidate(
                            client = client,
                            track = track,
                            source = candidate,
                            partFile = partFile,
                            useRangeHeader = false,
                            isJobActive = { isActive }
                        )
                    }.onFailure { err ->
                        lastFailure = err
                        Log.w(TAG, "Dua ${track.id} candidate failed (${err.message}), retrying/trying next")
                    }.getOrDefault(false)

                    if (primaryOk) {
                        succeeded = true
                        break
                    }

                    // Retry once with Range: bytes=0- (helps googlevideo / CDN streams that reject un-ranged GET)
                    if (isActive) {
                        val rangedOk = runCatching {
                            downloadFromCandidate(
                                client = client,
                                track = track,
                                source = candidate,
                                partFile = partFile,
                                useRangeHeader = true,
                                isJobActive = { isActive }
                            )
                        }.onFailure { err ->
                            lastFailure = err
                        }.getOrDefault(false)
                        if (rangedOk) {
                            succeeded = true
                            break
                        }
                    }
                }

                if (!succeeded || !partFile.exists() || partFile.length() < MIN_VALID_AUDIO_BYTES) {
                    runCatching { partFile.delete() }
                    throw lastFailure ?: IllegalStateException("All dua download sources failed")
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                updateDownloadState(
                    PrayerDuaDownloadState(
                        duaId = track.id,
                        status = PrayerDuaDownloadStatus.DOWNLOADED,
                        progress = 1f,
                        fileSizeBytes = finalFile.length(),
                        localFilePath = finalFile.absolutePath
                    )
                )
                withContext(Dispatchers.Main) {
                    onStatusMessage("تم تنزيل «${track.titleArabic}» بنجاح — يعمل الآن بدون إنترنت")
                }
            } catch (ce: CancellationException) {
                runCatching { partFile.delete() }
                updateDownloadState(
                    PrayerDuaDownloadState(
                        duaId = track.id,
                        status = PrayerDuaDownloadStatus.NOT_DOWNLOADED
                    )
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed downloading dua ${track.id}: ${e.message}")
                runCatching { partFile.delete() }
                updateDownloadState(
                    PrayerDuaDownloadState(
                        duaId = track.id,
                        status = PrayerDuaDownloadStatus.ERROR,
                        errorMessage = "فشل التنزيل، أعد المحاولة"
                    )
                )
                withContext(Dispatchers.Main) {
                    onStatusMessage("تعذر إكمال تنزيل «${track.titleArabic}»، يرجى المحاولة لاحقاً")
                }
            } finally {
                downloadJobs.remove(track.id)
            }
        }
        downloadJobs[track.id] = job
    }

    fun cancelDownload(duaId: String) {
        downloadJobs.remove(duaId)?.cancel()
        updateDownloadState(
            PrayerDuaDownloadState(
                duaId = duaId,
                status = PrayerDuaDownloadStatus.NOT_DOWNLOADED
            )
        )
    }

    fun deleteDownloadedDua(duaId: String) {
        if (_libraryState.value.activeDuaId == duaId) {
            stopPlayback()
        }
        downloadJobs.remove(duaId)?.cancel()
        runCatching { getLocalFile(duaId).delete() }
        updateDownloadState(
            PrayerDuaDownloadState(
                duaId = duaId,
                status = PrayerDuaDownloadStatus.NOT_DOWNLOADED
            )
        )
        val title = PrayerSupplications.findTrackById(duaId)?.titleArabic ?: "الدعاء"
        onStatusMessage("تم حذف الملف المحمّل لـ «$title»")
    }

    fun playRecordedDua(
        track: PrayerDuaTrack,
        settings: PrayerSettings,
        onCompleted: () -> Unit = {}
    ) {
        val current = _libraryState.value
        if (current.activeDuaId == track.id && isPlayerPrepared && mediaPlayer != null) {
            togglePlayPause()
            return
        }

        stopPlayback()
        completionCallback = onCompleted

        val localFile = getLocalFile(track.id)
        if (localFile.exists() && localFile.length() >= MIN_VALID_AUDIO_BYTES) {
            _libraryState.update {
                it.copy(
                    activeDuaId = track.id,
                    isPlaying = false,
                    isBuffering = true,
                    playbackMode = DuaPlaybackMode.RECORDED_OFFLINE,
                    currentPositionMs = 0L,
                    durationMs = 0L
                )
            }
            prepareAndStartMediaPlayer(
                track = track,
                dataSource = localFile.absolutePath,
                isLocal = true,
                settings = settings
            )
            return
        }

        _libraryState.update {
            it.copy(
                activeDuaId = track.id,
                isPlaying = false,
                isBuffering = true,
                playbackMode = DuaPlaybackMode.RECORDED_ONLINE,
                currentPositionMs = 0L,
                durationMs = 0L
            )
        }

        resolvePlayJob = scope.launch(Dispatchers.IO) {
            val candidates = resolveCandidateSources(track)

            withContext(Dispatchers.Main) {
                if (!isActive || _libraryState.value.activeDuaId != track.id) return@withContext
                if (candidates.isEmpty()) {
                    val cb = completionCallback
                    stopPlayback()
                    onStatusMessage("تعذر تشغيل الصوت المسجل بدون إنترنت — نزّل الدعاء مسبقاً أو استخدم القراءة النصية")
                    cb?.invoke()
                } else {
                    prepareAndStartOnlineCandidates(
                        track = track,
                        candidates = candidates,
                        index = 0,
                        settings = settings
                    )
                }
            }
        }
    }

    private fun prepareAndStartOnlineCandidates(
        track: PrayerDuaTrack,
        candidates: List<ResolvedDuaAudioSource>,
        index: Int,
        settings: PrayerSettings
    ) {
        if (index >= candidates.size) {
            val cb = completionCallback
            stopPlayback()
            onStatusMessage("تعذر تشغيل الصوت المسجل لـ «${track.titleArabic}»")
            cb?.invoke()
            return
        }
        val source = candidates[index]
        prepareAndStartMediaPlayer(
            track = track,
            dataSource = source.url,
            headers = buildHeadersForSource(source),
            isLocal = false,
            settings = settings,
            onErrorFallback = {
                if (_libraryState.value.activeDuaId == track.id && index + 1 < candidates.size) {
                    prepareAndStartOnlineCandidates(track, candidates, index + 1, settings)
                } else {
                    val cb = completionCallback
                    stopPlayback()
                    onStatusMessage("تعذر تشغيل الصوت المسجل لـ «${track.titleArabic}»")
                    mainHandler.post { cb?.invoke() }
                }
            }
        )
    }

    private fun prepareAndStartMediaPlayer(
        track: PrayerDuaTrack,
        dataSource: String,
        headers: Map<String, String> = emptyMap(),
        isLocal: Boolean,
        settings: PrayerSettings,
        onErrorFallback: (() -> Unit)? = null
    ) {
        val volumeScalar = (settings.adhanVolumePercent.coerceIn(15, 100) / 100f)
        val audioUsage = if (settings.overrideSilentMode) {
            AudioAttributes.USAGE_ALARM
        } else {
            AudioAttributes.USAGE_MEDIA
        }
        val attrs = AudioAttributes.Builder()
            .setUsage(audioUsage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        runCatching { mediaPlayer?.release() }
        val player = MediaPlayer()
        mediaPlayer = player
        isPlayerPrepared = false

        try {
            player.setAudioAttributes(attrs)
            player.setVolume(volumeScalar, volumeScalar)
            if (isLocal) {
                player.setDataSource(dataSource)
            } else {
                player.setDataSource(
                    appContext,
                    Uri.parse(dataSource),
                    headers.ifEmpty { mapOf("User-Agent" to USER_AGENT) }
                )
            }
            player.setOnPreparedListener { mp ->
                if (mediaPlayer !== mp) return@setOnPreparedListener
                isPlayerPrepared = true
                runCatching { mp.start() }
                _libraryState.update {
                    it.copy(
                        isPlaying = true,
                        isBuffering = false,
                        durationMs = mp.duration.coerceAtLeast(0).toLong(),
                        currentPositionMs = 0L
                    )
                }
                startPositionTicker()
            }
            player.setOnCompletionListener { mp ->
                if (mediaPlayer !== mp) return@setOnCompletionListener
                val cb = completionCallback
                stopPlayback()
                mainHandler.post { cb?.invoke() }
            }
            player.setOnErrorListener { mp, _, _ ->
                if (mediaPlayer !== mp) return@setOnErrorListener true
                if (onErrorFallback != null) {
                    onErrorFallback()
                } else {
                    val cb = completionCallback
                    stopPlayback()
                    onStatusMessage("تعذر تشغيل الصوت المسجل لـ «${track.titleArabic}»")
                    mainHandler.post { cb?.invoke() }
                }
                true
            }
            player.prepareAsync()
        } catch (e: Exception) {
            Log.w(TAG, "Error preparing dua audio ${track.id}: ${e.message}")
            if (onErrorFallback != null) {
                onErrorFallback()
            } else {
                val cb = completionCallback
                stopPlayback()
                onStatusMessage("تعذر تشغيل الصوت المسجل لـ «${track.titleArabic}»")
                cb?.invoke()
            }
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer ?: return
        if (!isPlayerPrepared) return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                _libraryState.update { it.copy(isPlaying = false) }
            } else {
                mp.start()
                _libraryState.update { it.copy(isPlaying = true) }
                startPositionTicker()
            }
        }
    }

    fun markTtsVoiceActive(duaId: String?) {
        _libraryState.update {
            it.copy(
                activeDuaId = duaId,
                isPlaying = duaId != null,
                isBuffering = false,
                playbackMode = if (duaId != null) DuaPlaybackMode.TTS_VOICE else DuaPlaybackMode.NONE,
                currentPositionMs = 0L,
                durationMs = 0L
            )
        }
    }

    fun stopPlayback() {
        resolvePlayJob?.cancel()
        resolvePlayJob = null
        progressTickerJob?.cancel()
        progressTickerJob = null
        completionCallback = null
        isPlayerPrepared = false

        val mp = mediaPlayer
        mediaPlayer = null
        runCatching {
            if (mp?.isPlaying == true) mp.stop()
            mp?.reset()
            mp?.release()
        }

        _libraryState.update {
            it.copy(
                activeDuaId = null,
                isPlaying = false,
                isBuffering = false,
                playbackMode = DuaPlaybackMode.NONE,
                currentPositionMs = 0L,
                durationMs = 0L
            )
        }
    }

    private fun startPositionTicker() {
        progressTickerJob?.cancel()
        progressTickerJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null && isPlayerPrepared) {
                    val pos = runCatching { mp.currentPosition.coerceAtLeast(0).toLong() }.getOrDefault(0L)
                    val dur = runCatching { mp.duration.coerceAtLeast(0).toLong() }.getOrDefault(0L)
                    _libraryState.update {
                        it.copy(
                            currentPositionMs = pos,
                            durationMs = if (dur > 0L) dur else it.durationMs
                        )
                    }
                }
                delay(500L)
            }
        }
    }

    private fun updateDownloadState(state: PrayerDuaDownloadState) {
        _libraryState.update { current ->
            val updatedMap = current.downloads.toMutableMap()
            updatedMap[state.duaId] = state
            current.copy(downloads = updatedMap)
        }
    }

    fun release() {
        stopPlayback()
        downloadJobs.values.forEach { it.cancel() }
        downloadJobs.clear()
    }

    companion object {
        private const val TAG = "PrayerDuaAudioManager"
        private const val MIN_VALID_AUDIO_BYTES = 4_096L
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        fun formatFileSizeArabic(bytes: Long): String {
            if (bytes <= 0L) return ""
            val kb = bytes / 1024.0
            return if (kb < 1024.0) {
                "${kb.toInt()} ك.ب"
            } else {
                String.format(java.util.Locale.US, "%.1f م.ب", kb / 1024.0)
            }
        }

        fun formatDurationMs(ms: Long): String {
            if (ms <= 0L) return "00:00"
            val totalSec = (ms / 1000L).toInt()
            val mins = totalSec / 60
            val secs = totalSec % 60
            return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        }
    }
}
