package com.example.addons

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Process
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.addons.activities.AudioEqualizerAddonActivity
import com.example.addons.activities.MontageStudioAddonActivity
import com.example.addons.activities.PrivateVaultAddonActivity
import com.example.addons.activities.SmartCleanerAddonActivity
import com.example.data.local.LocalFileEntity
import com.example.data.remote.OfficialChannelFeedService
import com.example.model.AppAccentColor
import com.example.model.AppThemeMode
import com.example.model.ArtistMode
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.EqualizerPreset
import com.example.model.SearchResultSortMode
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.YouTubeSearchTargetType
import com.example.montage.MontageBitmapAndExportEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Workspace modes inside the unified isolated Pro Montage & Design Studio:
 * - [HUB]: Studio home screen (Add Video, Quick Video Trim, Audio/MP3 Studio, Templates, Drafts, Edited Grid, Settings)
 * - [PRO_MONTAGE]: Full multi-track Pro Montage & Design Editor + Cover Designer
 * - [QUICK_TRIM]: Integrated lossless fast video trimmer & mute tool
 * - [AUDIO_MP3]: Integrated Audio Studio & MP3/M4A converter & audio trimmer
 */
enum class StudioWorkspaceMode(val key: String) {
    HUB("hub"),
    PRO_MONTAGE("pro_montage"),
    QUICK_TRIM("quick_trim"),
    AUDIO_MP3("audio_mp3");

    companion object {
        fun fromKey(key: String?): StudioWorkspaceMode? = entries.firstOrNull { it.key == key }
    }
}

/**
 * Isolated per-add-on execution runtime & cross-process zero-interference IPC bridge.
 *
 * Design guarantees:
 * 1. Every standalone store add-on runs inside its own dedicated Android OS process (`:addon_montage`,
 *    `:addon_vault`, `:addon_cleaner`, `:addon_equalizer`), Window, Compose root, and ViewModelStore —
 *    completely isolated from [MainActivity] and the media player process (`ExoPlayer` / `RahmaPlaybackService`).
 * 2. Video Trimmer ([AppAddonId.VIDEO_EDITOR]) and Audio/MP3 Studio ([AppAddonId.AUDIO_STUDIO]) are
 *    seamlessly unified inside [AppAddonId.PRO_MONTAGE_STUDIO] ([MontageStudioAddonActivity]).
 * 3. Each canonical add-on gets its own bounded, below-normal-priority background thread pool
 *    (JVM `NORM_PRIORITY - 1` + Linux `THREAD_PRIORITY_BACKGROUND`) and [SupervisorJob] scope so heavy
 *    video/audio/storage processing never starves player decoders or UI frames.
 * 4. Host <-> Add-on state crosses OS process boundaries cleanly via lightweight atomic JSON IPC snapshots
 *    and package-scoped non-exported broadcast events (while staying 100% compatible with in-process tests).
 */
object AddonIsolationRuntime {

    private const val TAG = "AddonIsolationRuntime"
    const val ACTION_ADDON_HOST_EVENT = "com.example.addons.ACTION_ADDON_HOST_EVENT"
    private const val EXTRA_EVENT_ID = "extra_event_id"
    private const val EXTRA_EVENT_TYPE = "extra_event_type"
    private const val EXTRA_EVENT_PAYLOAD = "extra_event_payload"

    private val dispatchers = ConcurrentHashMap<AppAddonId, CoroutineDispatcher>()
    private val scopes = ConcurrentHashMap<AppAddonId, CoroutineScope>()
    private val pendingTargets = ConcurrentHashMap<AppAddonId, MediaTargetItem>()
    private val recentEventIds = ConcurrentHashMap<String, Long>()

    @Volatile
    private var snapshotProvider: (() -> AddonHostSnapshot)? = null

    @Volatile
    private var remoteSearchHandler: (suspend (String) -> List<Song>)? = null

    private val _events = MutableSharedFlow<AddonHostEvent>(
        replay = 0,
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<AddonHostEvent> = _events.asSharedFlow()

    /**
     * Returns an isolated, background-priority [CoroutineDispatcher] dedicated to [addonId]'s canonical add-on.
     */
    fun dispatcherFor(addonId: AppAddonId): CoroutineDispatcher {
        val canonical = addonId.canonicalAddon
        return dispatchers.getOrPut(canonical) {
            val counter = AtomicInteger(1)
            val executor = Executors.newFixedThreadPool(2) { runnable ->
                val wrapped = Runnable {
                    runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) }
                    runnable.run()
                }
                Thread(wrapped, "Addon-${canonical.key}-${counter.getAndIncrement()}").apply {
                    isDaemon = true
                    priority = (Thread.NORM_PRIORITY - 1).coerceAtLeast(Thread.MIN_PRIORITY)
                }
            }
            executor.asCoroutineDispatcher()
        }
    }

    /**
     * Returns an isolated [CoroutineScope] backed by [SupervisorJob] and a dedicated exception handler
     * for [addonId]'s canonical add-on, ensuring an uncaught error never propagates to the app or player.
     */
    fun scopeFor(addonId: AppAddonId): CoroutineScope {
        val canonical = addonId.canonicalAddon
        return scopes.getOrPut(canonical) {
            val handler = CoroutineExceptionHandler { _, throwable ->
                Log.e(TAG, "Isolated failure inside addon ${canonical.key}", throwable)
            }
            CoroutineScope(SupervisorJob() + dispatcherFor(canonical) + handler)
        }
    }

    fun registerHostBridge(
        provider: () -> AddonHostSnapshot,
        remoteSearch: suspend (String) -> List<Song>
    ) {
        snapshotProvider = provider
        remoteSearchHandler = remoteSearch
    }

    fun readHostSnapshot(context: Context? = null): AddonHostSnapshot {
        snapshotProvider?.let { provider ->
            runCatching { provider.invoke() }.getOrNull()?.let { return it }
        }
        if (context != null) {
            readSnapshotFromIpcFile(context)?.let { return it }
        }
        return AddonHostSnapshot()
    }

    fun persistSnapshotForIpc(context: Context) {
        val snapshot = runCatching { snapshotProvider?.invoke() }.getOrNull() ?: return
        runCatching {
            val file = ipcFile(context, "host_snapshot.json")
            val json = serializeSnapshot(snapshot).toString()
            writeAtomically(file, json)
        }.onFailure { err ->
            Log.w(TAG, "Failed writing IPC snapshot: ${err.message}")
        }
    }

    suspend fun searchRemoteVideos(query: String): List<Song> {
        val clean = query.trim()
        if (clean.isBlank()) return emptyList()
        val handler = remoteSearchHandler
        if (handler != null) {
            return runCatching { handler(clean) }.getOrDefault(emptyList())
        }
        // Standalone remote search inside isolated :addon_montage process (zero dependency on MainViewModel)
        return runCatching {
            OfficialChannelFeedService.searchYouTubeTypedPage(
                query = clean,
                targetType = YouTubeSearchTargetType.VIDEOS,
                sortMode = SearchResultSortMode.MOST_RELEVANT
            ).videos
        }.getOrDefault(emptyList())
    }

    fun putPendingTarget(addonId: AppAddonId, target: MediaTargetItem?, context: Context? = null) {
        val canonical = addonId.canonicalAddon
        if (target == null) {
            pendingTargets.remove(canonical)
            if (context != null) {
                runCatching { ipcFile(context, "pending_${canonical.key}.json").delete() }
            }
        } else {
            pendingTargets[canonical] = target
            if (context != null) {
                runCatching {
                    writeAtomically(
                        ipcFile(context, "pending_${canonical.key}.json"),
                        serializeMediaTarget(target).toString()
                    )
                }
            }
        }
    }

    fun consumePendingTarget(addonId: AppAddonId, context: Context? = null): MediaTargetItem? {
        val canonical = addonId.canonicalAddon
        val inMemory = pendingTargets.remove(canonical)
        if (inMemory != null) {
            if (context != null) {
                runCatching { ipcFile(context, "pending_${canonical.key}.json").delete() }
            }
            return inMemory
        }
        if (context != null) {
            val file = ipcFile(context, "pending_${canonical.key}.json")
            if (file.exists()) {
                val parsed = runCatching { deserializeMediaTarget(JSONObject(file.readText())) }.getOrNull()
                runCatching { file.delete() }
                return parsed
            }
        }
        return null
    }

    fun emitEvent(event: AddonHostEvent, context: Context? = null) {
        val eventId = UUID.randomUUID().toString()
        recordRecentEventId(eventId)
        _events.tryEmit(event)
        if (context != null) {
            val serialized = serializeHostEvent(event) ?: return
            runCatching {
                val broadcast = Intent(ACTION_ADDON_HOST_EVENT).apply {
                    setPackage(context.packageName)
                    putExtra(EXTRA_EVENT_ID, eventId)
                    putExtra(EXTRA_EVENT_TYPE, serialized.first)
                    putExtra(EXTRA_EVENT_PAYLOAD, serialized.second.toString())
                }
                context.applicationContext.sendBroadcast(broadcast)
            }.onFailure { err ->
                Log.w(TAG, "Cross-process addon event broadcast skipped: ${err.message}")
            }
        }
    }

    /**
     * Registers a non-exported package-scoped receiver in the main process to receive discrete
     * events from isolated `:addon_*` OS processes. Returns an unregister callback for `onCleared()`.
     */
    fun registerCrossProcessEventReceiver(context: Context): () -> Unit {
        val appCtx = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != ACTION_ADDON_HOST_EVENT) return
                val eventId = intent.getStringExtra(EXTRA_EVENT_ID).orEmpty()
                if (eventId.isNotBlank() && recentEventIds.containsKey(eventId)) return
                if (eventId.isNotBlank()) recordRecentEventId(eventId)
                val type = intent.getStringExtra(EXTRA_EVENT_TYPE).orEmpty()
                val rawPayload = intent.getStringExtra(EXTRA_EVENT_PAYLOAD).orEmpty()
                if (type.isBlank() || rawPayload.isBlank()) return
                val parsed = runCatching {
                    deserializeHostEvent(type, JSONObject(rawPayload))
                }.getOrNull() ?: return
                _events.tryEmit(parsed)
            }
        }
        val filter = IntentFilter(ACTION_ADDON_HOST_EVENT)
        runCatching {
            ContextCompat.registerReceiver(appCtx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        return {
            runCatching { appCtx.unregisterReceiver(receiver) }
        }
    }

    private fun recordRecentEventId(id: String) {
        val now = System.currentTimeMillis()
        recentEventIds[id] = now
        if (recentEventIds.size > 64) {
            val cutoff = now - 30_000L
            recentEventIds.entries.removeIf { it.value < cutoff }
        }
    }

    private fun ipcFile(context: Context, name: String): File {
        val dir = File(context.applicationContext.cacheDir, "addon_ipc")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, name)
    }

    private fun writeAtomically(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun serializeSnapshot(s: AddonHostSnapshot): JSONObject = JSONObject().apply {
        put("themeMode", s.themeMode.name)
        put("accentColor", s.accentColor.name)
        put("artistMode", s.artistMode.name)
        put("equalizerEnabled", s.equalizerEnabled)
        put("equalizerPreset", s.equalizerPreset.name)
        put("equalizerBandLevelsMb", JSONArray(s.equalizerBandLevelsMb))
        put("bassBoostPercent", s.bassBoostPercent)
        put("homeSongs", JSONArray().apply {
            s.homeSongs.take(80).forEach { song ->
                put(JSONObject().apply {
                    put("id", song.id)
                    put("title", song.title)
                    put("arabicTitle", song.arabicTitle)
                    put("composer", song.composer)
                    put("durationSeconds", song.durationSeconds)
                    put("durationFormatted", song.durationFormatted)
                    put("youtubeVideoId", song.youtubeVideoId)
                    put("thumbnailUrl", song.thumbnailUrl.orEmpty())
                    put("thumbnailLocalPath", song.thumbnailLocalPath)
                    put("localFilePath", song.localFilePath.orEmpty())
                    put("externalUrl", song.externalUrl.orEmpty())
                    put("mediaType", song.mediaType)
                    put("album", song.album)
                })
            }
        })
        put("localFiles", JSONArray().apply {
            s.localFiles.take(150).forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id)
                    put("displayName", f.displayName)
                    put("uriString", f.uriString)
                    put("mimeType", f.mimeType)
                    put("mediaType", f.mediaType)
                    put("sizeBytes", f.sizeBytes)
                    put("sizeFormatted", f.sizeFormatted)
                    put("durationMs", f.durationMs)
                    put("durationFormatted", f.durationFormatted)
                    put("folderPath", f.folderPath)
                    put("folderName", f.folderName)
                    put("publisherName", f.publisherName)
                    put("thumbnailLocalPath", f.thumbnailLocalPath)
                    put("dateModified", f.dateModified)
                    put("addedAt", f.addedAt)
                })
            }
        })
        put("downloads", JSONArray().apply {
            s.downloads.take(150).forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("songId", d.songId)
                    put("title", d.title)
                    put("channelName", d.channelName)
                    put("localFilePath", d.localFilePath)
                    put("sourceUrl", d.sourceUrl)
                    put("downloadType", d.downloadType.name)
                    put("status", d.status.name)
                    put("durationFormatted", d.durationFormatted)
                    put("totalBytes", d.totalBytes)
                    put("downloadedBytes", d.downloadedBytes)
                    put("fileSizeFormatted", d.fileSizeFormatted)
                    put("folderName", d.folderName)
                    put("thumbnailLocalPath", d.thumbnailLocalPath)
                    put("thumbnailUrl", d.thumbnailUrl)
                    put("youtubeVideoId", d.youtubeVideoId)
                    put("downloadedAt", d.downloadedAt)
                })
            }
        })
    }

    private fun readSnapshotFromIpcFile(context: Context): AddonHostSnapshot? {
        val file = ipcFile(context, "host_snapshot.json")
        if (!file.exists()) return null
        return runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val bands = mutableListOf<Int>()
            obj.optJSONArray("equalizerBandLevelsMb")?.let { arr ->
                for (i in 0 until arr.length()) bands.add(arr.optInt(i, 0))
            }
            val songs = mutableListOf<Song>()
            obj.optJSONArray("homeSongs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    songs.add(
                        Song(
                            id = s.optString("id"),
                            title = s.optString("title"),
                            arabicTitle = s.optString("arabicTitle"),
                            category = SongCategory.ALL,
                            durationSeconds = s.optInt("durationSeconds", 0),
                            durationFormatted = s.optString("durationFormatted"),
                            composer = s.optString("composer"),
                            youtubeVideoId = s.optString("youtubeVideoId"),
                            thumbnailUrl = s.optString("thumbnailUrl").ifBlank { null },
                            thumbnailLocalPath = s.optString("thumbnailLocalPath"),
                            externalUrl = s.optString("externalUrl").ifBlank { null },
                            localFilePath = s.optString("localFilePath").ifBlank { null },
                            mediaType = s.optString("mediaType", "VIDEO"),
                            album = s.optString("album")
                        )
                    )
                }
            }
            val locals = mutableListOf<LocalFileEntity>()
            obj.optJSONArray("localFiles")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val f = arr.optJSONObject(i) ?: continue
                    val mType = f.optString("mediaType", "VIDEO")
                    locals.add(
                        LocalFileEntity(
                            id = f.optString("id"),
                            displayName = f.optString("displayName"),
                            uriString = f.optString("uriString"),
                            mimeType = f.optString("mimeType", if (mType == "AUDIO") "audio/mp4" else "video/mp4"),
                            mediaType = mType,
                            sizeBytes = f.optLong("sizeBytes", 0L),
                            sizeFormatted = f.optString("sizeFormatted"),
                            durationMs = f.optLong("durationMs", 0L),
                            durationFormatted = f.optString("durationFormatted"),
                            folderPath = f.optString("folderPath"),
                            folderName = f.optString("folderName"),
                            publisherName = f.optString("publisherName"),
                            thumbnailLocalPath = f.optString("thumbnailLocalPath"),
                            dateModified = f.optLong("dateModified", 0L),
                            addedAt = f.optLong("addedAt", 0L)
                        )
                    )
                }
            }
            val dls = mutableListOf<DownloadedMedia>()
            obj.optJSONArray("downloads")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val d = arr.optJSONObject(i) ?: continue
                    dls.add(
                        DownloadedMedia(
                            id = d.optString("id"),
                            songId = d.optString("songId"),
                            title = d.optString("title"),
                            channelName = d.optString("channelName"),
                            localFilePath = d.optString("localFilePath"),
                            sourceUrl = d.optString("sourceUrl"),
                            downloadType = runCatching { DownloadType.valueOf(d.optString("downloadType")) }.getOrDefault(DownloadType.FULL_VIDEO),
                            status = runCatching { DownloadStatus.valueOf(d.optString("status")) }.getOrDefault(DownloadStatus.COMPLETED),
                            durationFormatted = d.optString("durationFormatted"),
                            totalBytes = d.optLong("totalBytes", 0L),
                            downloadedBytes = d.optLong("downloadedBytes", 0L),
                            fileSizeFormatted = d.optString("fileSizeFormatted"),
                            folderName = d.optString("folderName"),
                            thumbnailLocalPath = d.optString("thumbnailLocalPath"),
                            thumbnailUrl = d.optString("thumbnailUrl"),
                            youtubeVideoId = d.optString("youtubeVideoId"),
                            downloadedAt = d.optLong("downloadedAt", 0L)
                        )
                    )
                }
            }
            AddonHostSnapshot(
                themeMode = runCatching { AppThemeMode.valueOf(obj.optString("themeMode")) }.getOrDefault(AppThemeMode.YOUTUBE_DARK),
                accentColor = runCatching { AppAccentColor.valueOf(obj.optString("accentColor")) }.getOrDefault(AppAccentColor.BLUE),
                artistMode = runCatching { ArtistMode.valueOf(obj.optString("artistMode")) }.getOrDefault(ArtistMode.NEUTRAL),
                homeSongs = songs,
                localFiles = locals,
                downloads = dls,
                equalizerEnabled = obj.optBoolean("equalizerEnabled", false),
                equalizerPreset = runCatching { EqualizerPreset.valueOf(obj.optString("equalizerPreset")) }.getOrDefault(EqualizerPreset.NORMAL),
                equalizerBandLevelsMb = if (bands.size == 5) bands else listOf(0, 0, 0, 0, 0),
                bassBoostPercent = obj.optInt("bassBoostPercent", 0)
            )
        }.getOrNull()
    }

    private fun serializeMediaTarget(t: MediaTargetItem): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("title", t.title)
        put("uriString", t.uriString)
        put("localFilePath", t.localFilePath)
        put("mediaType", t.mediaType)
        put("durationMs", t.durationMs)
        put("durationFormatted", t.durationFormatted)
        put("fileSizeBytes", t.fileSizeBytes)
        put("fileSizeFormatted", t.fileSizeFormatted)
        put("channelName", t.channelName)
        put("folderName", t.folderName)
        put("thumbnailPath", t.thumbnailPath)
        put("thumbnailUrl", t.thumbnailUrl)
        put("youtubeVideoId", t.youtubeVideoId)
        put("sourceOrigin", t.sourceOrigin.name)
        put("dateModifiedMs", t.dateModifiedMs)
    }

    private fun deserializeMediaTarget(o: JSONObject): MediaTargetItem = MediaTargetItem(
        id = o.optString("id"),
        title = o.optString("title"),
        uriString = o.optString("uriString"),
        localFilePath = o.optString("localFilePath"),
        mediaType = o.optString("mediaType", "VIDEO"),
        durationMs = o.optLong("durationMs", 0L),
        durationFormatted = o.optString("durationFormatted"),
        fileSizeBytes = o.optLong("fileSizeBytes", 0L),
        fileSizeFormatted = o.optString("fileSizeFormatted"),
        channelName = o.optString("channelName"),
        folderName = o.optString("folderName"),
        thumbnailPath = o.optString("thumbnailPath"),
        thumbnailUrl = o.optString("thumbnailUrl"),
        youtubeVideoId = o.optString("youtubeVideoId"),
        sourceOrigin = runCatching { MediaSourceOrigin.valueOf(o.optString("sourceOrigin")) }.getOrDefault(MediaSourceOrigin.LOCAL_FILES),
        dateModifiedMs = o.optLong("dateModifiedMs", 0L)
    )

    private fun serializeVaultItem(v: VaultMediaItem): JSONObject = JSONObject().apply {
        put("id", v.id)
        put("originalId", v.originalId)
        put("title", v.title)
        put("channelName", v.channelName)
        put("mediaType", v.mediaType)
        put("durationMs", v.durationMs)
        put("durationFormatted", v.durationFormatted)
        put("fileSizeBytes", v.fileSizeBytes)
        put("fileSizeFormatted", v.fileSizeFormatted)
        put("vaultFilePath", v.vaultFilePath)
        put("thumbnailPath", v.thumbnailPath)
        put("youtubeVideoId", v.youtubeVideoId)
        put("sourceOrigin", v.sourceOrigin.name)
        put("hiddenAtMs", v.hiddenAtMs)
    }

    private fun deserializeVaultItem(o: JSONObject): VaultMediaItem = VaultMediaItem(
        id = o.optString("id"),
        originalId = o.optString("originalId"),
        title = o.optString("title"),
        channelName = o.optString("channelName"),
        mediaType = o.optString("mediaType", "VIDEO"),
        durationMs = o.optLong("durationMs", 0L),
        durationFormatted = o.optString("durationFormatted"),
        fileSizeBytes = o.optLong("fileSizeBytes", 0L),
        fileSizeFormatted = o.optString("fileSizeFormatted"),
        vaultFilePath = o.optString("vaultFilePath"),
        thumbnailPath = o.optString("thumbnailPath"),
        youtubeVideoId = o.optString("youtubeVideoId"),
        sourceOrigin = runCatching { MediaSourceOrigin.valueOf(o.optString("sourceOrigin")) }.getOrDefault(MediaSourceOrigin.DOWNLOADS),
        hiddenAtMs = o.optLong("hiddenAtMs", 0L)
    )

    private fun serializeHostEvent(event: AddonHostEvent): Pair<String, JSONObject>? = when (event) {
        is AddonHostEvent.MediaProcessed -> "MEDIA_PROCESSED" to JSONObject().apply {
            put("addonId", event.addonId.key)
            put("source", serializeMediaTarget(event.source))
            put("isAudioOnly", event.isAudioOnly)
            put("result", JSONObject().apply {
                put("success", event.result.success)
                put("outputFilePath", event.result.outputFilePath)
                put("outputTitle", event.result.outputTitle)
                put("outputMediaType", event.result.outputMediaType)
                put("durationFormatted", event.result.durationFormatted)
                put("fileSizeFormatted", event.result.fileSizeFormatted)
                put("fileSizeBytes", event.result.fileSizeBytes)
                put("thumbnailPath", event.result.thumbnailPath)
                put("errorMessage", event.result.errorMessage)
            })
        }
        is AddonHostEvent.PlayMediaFile -> "PLAY_MEDIA_FILE" to JSONObject().apply {
            put("filePath", event.filePath)
            put("title", event.title)
            put("isAudio", event.isAudio)
        }
        is AddonHostEvent.PlayVaultItem -> "PLAY_VAULT_ITEM" to JSONObject().apply {
            put("vaultItem", serializeVaultItem(event.vaultItem))
        }
        is AddonHostEvent.VaultItemRestored -> "VAULT_ITEM_RESTORED" to JSONObject().apply {
            put("vaultItem", serializeVaultItem(event.vaultItem))
            put("restoredFilePath", event.restoredFile.absolutePath)
        }
        is AddonHostEvent.VaultStateChanged -> "VAULT_STATE_CHANGED" to JSONObject()
        is AddonHostEvent.DeleteCleanerCandidates -> "DELETE_CLEANER_CANDIDATES" to JSONObject().apply {
            put("candidates", JSONArray().apply {
                event.candidates.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("title", c.title)
                        put("folderName", c.folderName)
                        put("mediaType", c.mediaType)
                        put("sizeBytes", c.sizeBytes)
                        put("durationMs", c.durationMs)
                        put("durationFormatted", c.durationFormatted)
                        put("sizeFormatted", c.sizeFormatted)
                        put("sourceOrigin", c.sourceOrigin.name)
                        put("isRecommendedToKeep", c.isRecommendedToKeep)
                        put("localFilePath", c.localFilePath)
                        put("uriString", c.uriString)
                        put("thumbnailPath", c.thumbnailPath)
                        put("youtubeVideoId", c.youtubeVideoId)
                    })
                }
            })
        }
        is AddonHostEvent.UpdateEqualizer -> "UPDATE_EQUALIZER" to JSONObject().apply {
            put("enabled", event.enabled)
            put("preset", event.preset.name)
            put("bandLevelsMb", JSONArray(event.bandLevelsMb))
            put("bassBoostPercent", event.bassBoostPercent)
        }
        is AddonHostEvent.ShowMessage -> "SHOW_MESSAGE" to JSONObject().apply {
            put("message", event.message)
        }
    }

    private fun deserializeHostEvent(type: String, obj: JSONObject): AddonHostEvent? = when (type) {
        "MEDIA_PROCESSED" -> {
            val addonId = AppAddonId.fromKey(obj.optString("addonId")) ?: AppAddonId.PRO_MONTAGE_STUDIO
            val source = obj.optJSONObject("source")?.let { deserializeMediaTarget(it) } ?: return null
            val resObj = obj.optJSONObject("result") ?: return null
            val result = MediaProcessingResult(
                success = resObj.optBoolean("success", false),
                outputFilePath = resObj.optString("outputFilePath"),
                outputTitle = resObj.optString("outputTitle"),
                outputMediaType = resObj.optString("outputMediaType", "VIDEO"),
                durationFormatted = resObj.optString("durationFormatted"),
                fileSizeFormatted = resObj.optString("fileSizeFormatted"),
                fileSizeBytes = resObj.optLong("fileSizeBytes", 0L),
                thumbnailPath = resObj.optString("thumbnailPath"),
                errorMessage = resObj.optString("errorMessage")
            )
            AddonHostEvent.MediaProcessed(addonId, source, result, obj.optBoolean("isAudioOnly", false))
        }
        "PLAY_MEDIA_FILE" -> AddonHostEvent.PlayMediaFile(
            filePath = obj.optString("filePath"),
            title = obj.optString("title"),
            isAudio = obj.optBoolean("isAudio", false)
        )
        "PLAY_VAULT_ITEM" -> obj.optJSONObject("vaultItem")?.let {
            AddonHostEvent.PlayVaultItem(deserializeVaultItem(it))
        }
        "VAULT_ITEM_RESTORED" -> {
            val item = obj.optJSONObject("vaultItem")?.let { deserializeVaultItem(it) } ?: return null
            val path = obj.optString("restoredFilePath")
            AddonHostEvent.VaultItemRestored(item, File(path))
        }
        "VAULT_STATE_CHANGED" -> AddonHostEvent.VaultStateChanged
        "DELETE_CLEANER_CANDIDATES" -> {
            val arr = obj.optJSONArray("candidates") ?: JSONArray()
            val list = mutableListOf<CleanerMediaCandidate>()
            for (i in 0 until arr.length()) {
                val c = arr.optJSONObject(i) ?: continue
                list.add(
                    CleanerMediaCandidate(
                        id = c.optString("id"),
                        title = c.optString("title"),
                        folderName = c.optString("folderName"),
                        mediaType = c.optString("mediaType", "VIDEO"),
                        sizeBytes = c.optLong("sizeBytes", 0L),
                        durationMs = c.optLong("durationMs", 0L),
                        durationFormatted = c.optString("durationFormatted"),
                        sizeFormatted = c.optString("sizeFormatted"),
                        sourceOrigin = runCatching { MediaSourceOrigin.valueOf(c.optString("sourceOrigin")) }.getOrDefault(MediaSourceOrigin.DOWNLOADS),
                        isRecommendedToKeep = c.optBoolean("isRecommendedToKeep", false),
                        localFilePath = c.optString("localFilePath"),
                        uriString = c.optString("uriString"),
                        thumbnailPath = c.optString("thumbnailPath"),
                        youtubeVideoId = c.optString("youtubeVideoId")
                    )
                )
            }
            AddonHostEvent.DeleteCleanerCandidates(list)
        }
        "UPDATE_EQUALIZER" -> {
            val bands = mutableListOf<Int>()
            obj.optJSONArray("bandLevelsMb")?.let { arr ->
                for (i in 0 until arr.length()) bands.add(arr.optInt(i, 0))
            }
            AddonHostEvent.UpdateEqualizer(
                enabled = obj.optBoolean("enabled", false),
                preset = runCatching { EqualizerPreset.valueOf(obj.optString("preset")) }.getOrDefault(EqualizerPreset.NORMAL),
                bandLevelsMb = if (bands.size == 5) bands else listOf(0, 0, 0, 0, 0),
                bassBoostPercent = obj.optInt("bassBoostPercent", 0)
            )
        }
        "SHOW_MESSAGE" -> AddonHostEvent.ShowMessage(obj.optString("message"))
        else -> null
    }
}

/**
 * Lightweight point-in-time read-only snapshot fetched on-demand when an isolated Add-on Activity opens.
 */
data class AddonHostSnapshot(
    val themeMode: AppThemeMode = AppThemeMode.YOUTUBE_DARK,
    val accentColor: AppAccentColor = AppAccentColor.BLUE,
    val artistMode: ArtistMode = ArtistMode.NEUTRAL,
    val homeSongs: List<Song> = emptyList(),
    val localFiles: List<LocalFileEntity> = emptyList(),
    val downloads: List<DownloadedMedia> = emptyList(),
    val equalizerEnabled: Boolean = false,
    val equalizerPreset: EqualizerPreset = EqualizerPreset.NORMAL,
    val equalizerBandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostPercent: Int = 0
)

/**
 * Discrete, decoupled events emitted from an isolated Add-on Activity to the host application.
 */
sealed interface AddonHostEvent {
    data class MediaProcessed(
        val addonId: AppAddonId,
        val source: MediaTargetItem,
        val result: MediaProcessingResult,
        val isAudioOnly: Boolean = result.outputMediaType.equals("AUDIO", ignoreCase = true)
    ) : AddonHostEvent

    data class PlayMediaFile(
        val filePath: String,
        val title: String,
        val isAudio: Boolean
    ) : AddonHostEvent

    data class PlayVaultItem(
        val vaultItem: VaultMediaItem
    ) : AddonHostEvent

    data class VaultItemRestored(
        val vaultItem: VaultMediaItem,
        val restoredFile: File
    ) : AddonHostEvent

    data object VaultStateChanged : AddonHostEvent

    data class DeleteCleanerCandidates(
        val candidates: List<CleanerMediaCandidate>
    ) : AddonHostEvent

    data class UpdateEqualizer(
        val enabled: Boolean,
        val preset: EqualizerPreset,
        val bandLevelsMb: List<Int>,
        val bassBoostPercent: Int
    ) : AddonHostEvent

    data class ShowMessage(
        val message: String
    ) : AddonHostEvent
}

/**
 * Launches each add-on in its own isolated Android OS process & Activity — keeping the main app,
 * navigation tree, and active media player completely untouched and smooth.
 */
object AddonLauncher {

    const val EXTRA_STUDIO_MODE = "com.example.addons.EXTRA_STUDIO_MODE"
    const val EXTRA_SHORTCUT_ADDON_KEY = "com.example.addons.EXTRA_SHORTCUT_ADDON_KEY"
    const val ACTION_OPEN_ADDON_SHORTCUT = "com.example.action.OPEN_ADDON_SHORTCUT"

    fun activityClassFor(addonId: AppAddonId): Class<out ComponentActivity> = when (addonId.canonicalAddon) {
        AppAddonId.PRO_MONTAGE_STUDIO -> MontageStudioAddonActivity::class.java
        AppAddonId.PRIVATE_VAULT -> PrivateVaultAddonActivity::class.java
        AppAddonId.SMART_STORAGE_CLEANER -> SmartCleanerAddonActivity::class.java
        AppAddonId.AUDIO_EQUALIZER -> AudioEqualizerAddonActivity::class.java
        AppAddonId.VIDEO_EDITOR,
        AppAddonId.AUDIO_STUDIO -> MontageStudioAddonActivity::class.java
    }

    fun buildLaunchIntent(
        context: Context,
        addonId: AppAddonId,
        studioMode: StudioWorkspaceMode? = null
    ): Intent {
        val resolvedMode = studioMode ?: when (addonId) {
            AppAddonId.VIDEO_EDITOR -> StudioWorkspaceMode.QUICK_TRIM
            AppAddonId.AUDIO_STUDIO -> StudioWorkspaceMode.AUDIO_MP3
            else -> null
        }
        return Intent(context, activityClassFor(addonId)).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (resolvedMode != null) {
                putExtra(EXTRA_STUDIO_MODE, resolvedMode.key)
            }
        }
    }

    fun launchAddon(
        context: Context,
        addonId: AppAddonId,
        initialTarget: MediaTargetItem? = null,
        studioMode: StudioWorkspaceMode? = null
    ) {
        if (addonId.canonicalAddon.isComingSoon) {
            android.widget.Toast.makeText(
                context,
                "ميزة «${addonId.canonicalAddon.shortTitleArabic}» قريباً",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            return
        }
        AddonIsolationRuntime.persistSnapshotForIpc(context)
        AddonIsolationRuntime.putPendingTarget(addonId, initialTarget, context)
        val intent = buildLaunchIntent(context, addonId, studioMode)
        context.startActivity(intent)
    }

    /**
     * Pins a real Android Home Screen Shortcut for any standalone store add-on.
     */
    fun pinAddonShortcut(context: Context, addonId: AppAddonId): Pair<Boolean, String> {
        val canonical = addonId.canonicalAddon
        if (canonical.isComingSoon) {
            return false to "ميزة «${canonical.shortTitleArabic}» قريباً وغير متاحة حالياً"
        }
        if (canonical == AppAddonId.PRO_MONTAGE_STUDIO) {
            return MontageBitmapAndExportEngine.pinMontageStudioShortcut(context)
        }
        return runCatching {
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
                return false to "المشغّل الحالي لا يدعم إضافة الاختصارات التلقائية إلى الشاشة الرئيسية"
            }
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_ADDON_SHORTCUT
                putExtra(EXTRA_SHORTCUT_ADDON_KEY, canonical.key)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val shortcut = ShortcutInfoCompat.Builder(context, "shortcut_addon_${canonical.key}")
                .setShortLabel(canonical.shortTitleArabic)
                .setLongLabel(canonical.titleArabic)
                .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                .setIntent(launchIntent)
                .build()
            val requested = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            if (requested) {
                true to "تم إرسال طلب إضافة اختصار «${canonical.shortTitleArabic}» إلى الشاشة الرئيسية"
            } else {
                false to "تعذر إضافة اختصار «${canonical.shortTitleArabic}» إلى الشاشة الرئيسية"
            }
        }.getOrElse {
            false to "تعذر إنشاء الاختصار: ${it.localizedMessage.orEmpty()}"
        }
    }

    fun launchMontageStudio(
        context: Context,
        initialTarget: MediaTargetItem? = null,
        mode: StudioWorkspaceMode = if (initialTarget != null) StudioWorkspaceMode.PRO_MONTAGE else StudioWorkspaceMode.HUB
    ) = launchAddon(context, AppAddonId.PRO_MONTAGE_STUDIO, initialTarget, mode)

    /**
     * Launches the unified "تعديل وتصميم الفيديو" workspace inside Pro Montage Studio.
     */
    fun launchVideoEditor(context: Context, initialTarget: MediaTargetItem? = null) =
        launchMontageStudio(
            context = context,
            initialTarget = initialTarget,
            mode = if (initialTarget != null) StudioWorkspaceMode.PRO_MONTAGE else StudioWorkspaceMode.QUICK_TRIM
        )

    fun launchQuickVideoTrim(context: Context, initialTarget: MediaTargetItem? = null) =
        launchMontageStudio(context, initialTarget, StudioWorkspaceMode.QUICK_TRIM)

    /**
     * Launches the integrated Audio Studio & MP3 Converter workspace inside Pro Montage Studio.
     */
    fun launchAudioStudio(context: Context, initialTarget: MediaTargetItem? = null) =
        launchMontageStudio(context, initialTarget, StudioWorkspaceMode.AUDIO_MP3)

    fun launchPrivateVault(context: Context) =
        launchAddon(context, AppAddonId.PRIVATE_VAULT)

    fun launchSmartCleaner(context: Context) =
        launchAddon(context, AppAddonId.SMART_STORAGE_CLEANER)

    fun launchAudioEqualizer(context: Context) =
        launchAddon(context, AppAddonId.AUDIO_EQUALIZER)
}
