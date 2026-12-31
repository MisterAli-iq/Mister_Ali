package com.example.data.cache

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.Disposable
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import coil.size.Size
import com.example.data.RahmaCatalog
import com.example.data.remote.MediaStreamResolver
import com.example.data.remote.OfficialChannelFeedService
import com.example.media.PairedAudioRegistry
import com.example.media.PlaybackHeaderRegistry
import com.example.model.PreferredQuality
import com.example.model.RahmaReel
import com.example.model.Song
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.TimeUnit

/**
 * Central high-capacity caching & proactive preloading orchestrator designed for maximum UI
 * smoothness, instant thumbnail/avatar rendering, and zero-wait ExoPlayer video/audio playback.
 *
 * Disk budgets (generous by design):
 * - Media3 ExoPlayer SimpleCache: 2 GB persistent LRU chunk cache
 * - Coil Image DiskCache: 512 MB persistent disk cache + 35% RAM MemoryCache
 * - OkHttp Network HTTP Cache: 150 MB persistent HTTP response cache
 */
@OptIn(UnstableApi::class)
object AppCacheManager {

    private const val TAG = "AppCacheManager"
    internal const val MEDIA_CACHE_BYTES = 512L * 1024L * 1024L // 512 MB high-capacity ephemeral session media cache
    internal const val IMAGE_DISK_CACHE_BYTES = 256L * 1024L * 1024L // 256 MB persistent image/thumbnail disk cache
    internal const val HTTP_DISK_CACHE_BYTES = 64L * 1024L * 1024L // 64 MB persistent HTTP response disk cache
    private const val MAIN_PLAYER_TARGET_RAM_BUFFER_BYTES = 64 * 1024 * 1024 // 64 MB RAM cap (supports 3-min back-buffer + 90s ahead)
    private const val SHORTS_TARGET_RAM_BUFFER_BYTES = 28 * 1024 * 1024 // 28 MB RAM cap for snappy Shorts swiping & instant rewind
    private const val DEFAULT_PREFETCH_BYTES = 1_250_000L // ~1.25 MB fast-start segment per item
    const val SESSION_AHEAD_WINDOW_MS = 90_000 // 1.5 minutes rolling ahead buffer from active playback position

    private val simpleCacheLock = Any()
    private val httpClientLock = Any()
    private val imageLoaderLock = Any()

    @Volatile
    private var initialized = false

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var simpleCache: SimpleCache? = null

    @Volatile
    private var databaseProvider: DatabaseProvider? = null

    @Volatile
    private var imageLoader: ImageLoader? = null

    @Volatile
    private var sharedHttpClient: OkHttpClient? = null

    @Volatile
    private var priorityCacheHttpClient: OkHttpClient? = null

    @Volatile
    private var warmingJob: Job? = null

    private val cacheExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "AppCacheManager background coroutine error: ${throwable.message}")
    }
    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + cacheExceptionHandler)

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    private val prefetchDispatcher = Dispatchers.IO.limitedParallelism(2)

    private val enqueuedImageUrls: MutableSet<String> = Collections.synchronizedSet(
        object : LinkedHashSet<String>() {
            override fun add(element: String): Boolean {
                if (size >= 600) {
                    val iterator = iterator()
                    if (iterator.hasNext()) {
                        iterator.next()
                        iterator.remove()
                    }
                }
                return super.add(element)
            }
        }
    )

    private val prefetchedMediaKeys = ConcurrentHashMap<String, Long>()
    private val activePrefetchJobs = ConcurrentHashMap<String, Job>()
    private val scopedBackgroundJobs = ConcurrentHashMap<String, CopyOnWriteArraySet<Job>>()
    private val scopedImageDisposables = ConcurrentHashMap<String, CopyOnWriteArraySet<Disposable>>()

    private val activeBoostDeadlines = ConcurrentHashMap<String, Long>()
    private val _isPlaybackBoostActive = MutableStateFlow(false)
    val isPlaybackBoostActive: StateFlow<Boolean> = _isPlaybackBoostActive.asStateFlow()

    /**
     * Dedicates 100% of available network bandwidth & sockets to the active video being
     * resolved/started by cancelling all competing background prefetches and holding new ones
     * until playback starts (or [maxDurationMs] safety cap expires).
     */
    fun beginActivePlaybackBoost(owner: String, maxDurationMs: Long = 5_500L) {
        val cleanOwner = owner.trim().ifBlank { "default" }
        val safeMaxMs = maxDurationMs.coerceIn(500L, 12_000L)
        val deadline = System.currentTimeMillis() + safeMaxMs
        activeBoostDeadlines[cleanOwner] = deadline
        _isPlaybackBoostActive.value = true

        // Immediately cancel all competing background preloading & chunk downloads
        cancelAllBackgroundPrefetches()

        cacheScope.launch {
            delay(safeMaxMs)
            val currentDeadline = activeBoostDeadlines[cleanOwner]
            if (currentDeadline != null && currentDeadline <= System.currentTimeMillis()) {
                activeBoostDeadlines.remove(cleanOwner, currentDeadline)
                pruneExpiredBoostsLocked()
            }
        }
    }

    fun endActivePlaybackBoost(owner: String) {
        val cleanOwner = owner.trim().ifBlank { "default" }
        activeBoostDeadlines.remove(cleanOwner)
        pruneExpiredBoostsLocked()
    }

    fun clearAllPlaybackBoosts() {
        activeBoostDeadlines.clear()
        _isPlaybackBoostActive.value = false
    }

    fun isBoostCurrentlyActive(): Boolean {
        pruneExpiredBoostsLocked()
        return _isPlaybackBoostActive.value
    }

    suspend fun awaitPlaybackBoostClear(maxWaitMs: Long = 5_500L) {
        if (!isBoostCurrentlyActive()) return
        withTimeoutOrNull(maxWaitMs.coerceAtLeast(100L)) {
            isPlaybackBoostActive.first { !it }
        }
        pruneExpiredBoostsLocked()
    }

    private fun pruneExpiredBoostsLocked() {
        val now = System.currentTimeMillis()
        val iterator = activeBoostDeadlines.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (now >= entry.value) {
                iterator.remove()
            }
        }
        _isPlaybackBoostActive.value = activeBoostDeadlines.isNotEmpty()
    }

    fun cancelScopeWork(scope: String) {
        scopedBackgroundJobs.remove(scope)?.forEach { job ->
            runCatching { job.cancel() }
        }
        scopedImageDisposables.remove(scope)?.forEach { disposable ->
            runCatching {
                if (!disposable.isDisposed) disposable.dispose()
            }
        }
    }

    fun cancelAllBackgroundPrefetches() {
        scopedBackgroundJobs.keys.toList().forEach(::cancelScopeWork)
        activePrefetchJobs.values.forEach { runCatching { it.cancel() } }
        activePrefetchJobs.clear()
    }

    private fun registerScopedJob(scope: String, job: Job) {
        val set = scopedBackgroundJobs.getOrPut(scope) { CopyOnWriteArraySet() }
        set.add(job)
        job.invokeOnCompletion { set.remove(job) }
    }

    /**
     * Rewrites heavy YouTube / Google image URLs to lighter, crisp 16:9 / avatar sizes
     * for cards & thumbnails without losing visual clarity.
     */
    fun optimizeThumbnailUrl(rawUrl: String?, compactCard: Boolean = true): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        if (!compactCard) return trimmed

        // YouTube video thumbnails: mqdefault.jpg is clean 16:9 (320x180, no 4:3 black bars) and much smaller than hq/sd/maxres
        if (trimmed.contains("ytimg.com/vi/", ignoreCase = true) ||
            trimmed.contains("img.youtube.com/vi/", ignoreCase = true)
        ) {
            return trimmed.replace(
                Regex("/(maxresdefault|sddefault|hq720|hqdefault)(\\.(jpg|webp)(\\?.*)?)$", RegexOption.IGNORE_CASE),
                "/mqdefault.jpg$4"
            )
        }

        // Google/YouTube channel avatars (=s800 / =s240 -> =s120 for crisp 24-48dp circular avatars)
        if (trimmed.contains("yt3.ggpht.com", ignoreCase = true) ||
            trimmed.contains("googleusercontent.com", ignoreCase = true)
        ) {
            return trimmed.replace(Regex("=s\\d+([-a-zA-Z0-9_]*)$"), "=s120$1")
        }

        return trimmed
    }

    /**
     * Generates a lightweight fast-load preview thumbnail URL (stage 1) before crisp high-res loads.
     */
    fun lowResPreviewUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }
        if (trimmed.contains("ytimg.com/vi/", ignoreCase = true) ||
            trimmed.contains("img.youtube.com/vi/", ignoreCase = true)
        ) {
            return trimmed.replace(
                Regex("/(maxresdefault|sddefault|hq720|hqdefault|mqdefault)(\\.(jpg|webp)(\\?.*)?)$", RegexOption.IGNORE_CASE),
                "/default.jpg$4"
            )
        }
        if (trimmed.contains("yt3.ggpht.com", ignoreCase = true) ||
            trimmed.contains("googleusercontent.com", ignoreCase = true)
        ) {
            return trimmed.replace(Regex("=s\\d+([-a-zA-Z0-9_]*)$"), "=s48$1")
        }
        return null
    }

    fun buildLowResPreviewRequest(
        context: Context,
        rawUrl: String
    ): ImageRequest? {
        val previewUrl = lowResPreviewUrl(rawUrl) ?: return null
        val appCtx = context.applicationContext ?: context
        return ImageRequest.Builder(appCtx)
            .data(previewUrl)
            .size(Size(160, 90))
            .precision(Precision.INEXACT)
            .scale(Scale.FILL)
            .allowRgb565(true)
            .crossfade(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    @Composable
    fun rememberLowResPreviewModel(rawUrl: String?): ImageRequest? {
        val clean = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val context = LocalContext.current
        return remember(clean) {
            buildLowResPreviewRequest(context, clean)
        }
    }

    fun buildSizedImageRequest(
        context: Context,
        rawUrl: String,
        targetWidthPx: Int = 360,
        targetHeightPx: Int = 202,
        compactCard: Boolean = true
    ): ImageRequest {
        val appCtx = context.applicationContext ?: context
        val optimized = optimizeThumbnailUrl(rawUrl, compactCard) ?: rawUrl
        return ImageRequest.Builder(appCtx)
            .data(optimized)
            .size(
                Size(
                    targetWidthPx.coerceIn(64, 720),
                    targetHeightPx.coerceIn(64, 720)
                )
            )
            .precision(Precision.INEXACT)
            .scale(Scale.FILL)
            .allowRgb565(true)
            .crossfade(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    @Composable
    fun rememberSizedImageModel(
        rawUrl: String?,
        widthDp: Int = 360,
        heightDp: Int = 202,
        compactCard: Boolean = true
    ): Any? {
        val clean = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val context = LocalContext.current
        val density = LocalDensity.current.density
        val widthPx = (widthDp * density).toInt().coerceIn(72, 960)
        val heightPx = (heightDp * density).toInt().coerceIn(72, 960)
        return remember(clean, widthPx, heightPx, compactCard) {
            if (clean.startsWith("http://", ignoreCase = true) ||
                clean.startsWith("https://", ignoreCase = true) ||
                clean.startsWith("content://", ignoreCase = true) ||
                clean.startsWith("file://", ignoreCase = true)
            ) {
                buildSizedImageRequest(
                    context = context,
                    rawUrl = clean,
                    targetWidthPx = widthPx,
                    targetHeightPx = heightPx,
                    compactCard = compactCard
                )
            } else {
                clean
            }
        }
    }

    fun initialize(context: Context) {
        val appCtx = context.applicationContext ?: context
        DevicePerformanceProfile.initialize(appCtx)
        if (initialized && appContext != null) {
            warmDiskCachesAsync(appCtx)
            return
        }
        appContext = appCtx
        initialized = true
        warmDiskCachesAsync(appCtx)
    }

    fun warmDiskCachesAsync(context: Context) {
        val appCtx = context.applicationContext ?: context
        if (simpleCache != null) {
            cacheScope.launch(Dispatchers.IO) {
                runCatching { MediaStreamResolver.initPersistence(appCtx) }
                runCatching { MediaStreamResolver.prewarmNetworkConnectionsAsync() }
                runCatching { OfficialChannelFeedService.initHttpCache(appCtx) }
            }
            return
        }
        if (warmingJob?.isActive == true) return
        warmingJob = cacheScope.launch(Dispatchers.IO) {
            runCatching { hasDrmRenderNode() }
            runCatching { getOrCreateSimpleCache(appCtx) }
            runCatching { MediaStreamResolver.initPersistence(appCtx) }
            runCatching { MediaStreamResolver.prewarmNetworkConnectionsAsync() }
            runCatching { OfficialChannelFeedService.initHttpCache(appCtx) }
        }
    }

    fun getSharedHttpClient(context: Context): OkHttpClient {
        sharedHttpClient?.let { return it }
        synchronized(httpClientLock) {
            sharedHttpClient?.let { return it }
            val appCtx = context.applicationContext ?: context
            val cacheDir = File(appCtx.cacheDir, "http_shared_cache")
            val maxRequestsForTier = DevicePerformanceProfile.okHttpMaxRequests(appCtx)
            val maxPerHostForTier = DevicePerformanceProfile.okHttpMaxRequestsPerHost(appCtx)
            val fastDispatcher = Dispatcher().apply {
                maxRequests = maxRequestsForTier
                maxRequestsPerHost = maxPerHostForTier
            }
            val created = OkHttpClient.Builder()
                .dispatcher(fastDispatcher)
                .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
                .cache(Cache(cacheDir, HTTP_DISK_CACHE_BYTES))
                .connectionPool(ConnectionPool((maxPerHostForTier + 4).coerceAtMost(32), 5, TimeUnit.MINUTES))
                .connectTimeout(5, TimeUnit.SECONDS)
                .writeTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .followRedirects(true)
                .retryOnConnectionFailure(true)
                .build()
            sharedHttpClient = created
            return created
        }
    }

    /**
     * Dedicated maximum-speed OkHttpClient reserved exclusively for active playback temporary caching
     * with device-tier-aware concurrency so active video/audio chunks stay fast without starving low-end CPUs.
     */
    fun getPriorityCacheHttpClient(context: Context): OkHttpClient {
        priorityCacheHttpClient?.let { return it }
        synchronized(httpClientLock) {
            priorityCacheHttpClient?.let { return it }
            val appCtx = context.applicationContext ?: context
            val isConstrained = DevicePerformanceProfile.isLiteModeActive ||
                DevicePerformanceProfile.detectTier(appCtx) == DevicePerformanceProfile.PerformanceTier.LOW_END
            val maxReq = if (isConstrained) 48 else 128
            val maxPerHost = if (isConstrained) 24 else 64
            val priorityDispatcher = Dispatcher().apply {
                maxRequests = maxReq
                maxRequestsPerHost = maxPerHost
            }
            val created = OkHttpClient.Builder()
                .dispatcher(priorityDispatcher)
                .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
                .connectionPool(ConnectionPool(if (isConstrained) 20 else 48, 5, TimeUnit.MINUTES))
                .connectTimeout(4, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)
                .retryOnConnectionFailure(true)
                .build()
            priorityCacheHttpClient = created
            return created
        }
    }

    fun getImageLoader(context: Context): ImageLoader {
        imageLoader?.let { return it }
        synchronized(imageLoaderLock) {
            imageLoader?.let { return it }
            val appCtx = context.applicationContext ?: context
            val diskCacheDir = File(appCtx.cacheDir, "coil_image_cache")
            val created = ImageLoader.Builder(appCtx)
                .okHttpClient { getSharedHttpClient(appCtx) }
                .memoryCache {
                    MemoryCache.Builder(appCtx)
                        .maxSizePercent(DevicePerformanceProfile.coilMemoryCachePercent(appCtx))
                        .strongReferencesEnabled(true)
                        .weakReferencesEnabled(true)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(diskCacheDir)
                        .maxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                        .build()
                }
                .respectCacheHeaders(false)
                .crossfade(if (DevicePerformanceProfile.isLiteModeActive) 0 else 70)
                .allowRgb565(true)
                .allowHardware(!shouldAvoidHardwareGpuBuffers())
                .build()
            imageLoader = created
            return created
        }
    }

    @Volatile
    private var cachedDrmRenderNode: Boolean? = null

    /**
     * Returns true when a Linux DRM render node (`/dev/dri/renderD*`) is present on the host.
     * Never performs blocking `/dev/dri` directory scans on the Main Thread.
     */
    fun hasDrmRenderNode(): Boolean {
        cachedDrmRenderNode?.let { return it }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            cacheScope.launch(Dispatchers.IO) {
                runCatching { hasDrmRenderNode() }
            }
            return false
        }
        return runCatching {
            val driDir = File("/dev/dri")
            driDir.exists() && driDir.listFiles()?.any { it.name.startsWith("renderD") } == true
        }.getOrDefault(false).also {
            cachedDrmRenderNode = it
        }
    }

    /**
     * Detects virtualized/streaming Android emulators (Goldfish, Ranchu, Cuttlefish, vsoc, virtio, crosvm).
     */
    fun isLikelyEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val brand = Build.BRAND.lowercase()
        val device = Build.DEVICE.lowercase()
        val product = Build.PRODUCT.lowercase()
        val hardware = Build.HARDWARE.lowercase()
        val board = Build.BOARD.lowercase()
        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            fingerprint.contains("emulator") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            hardware.contains("cutf") ||
            hardware.contains("vsoc") ||
            hardware.contains("virtio") ||
            hardware.contains("crosvm") ||
            hardware.contains("qemu") ||
            board.contains("goldfish") ||
            board.contains("ranchu") ||
            board.contains("cutf") ||
            board.contains("vsoc") ||
            product.contains("sdk") ||
            product.contains("emulator") ||
            product.contains("cf_") ||
            (brand.startsWith("generic") && device.startsWith("generic"))
    }

    /**
     * True on virtualized emulators lacking `/dev/dri/renderD*`, where hardware GPU buffers and
     * DRM-backed MediaCodec video decoders trigger `Failed to open rendernode: No such file or directory`.
     */
    fun shouldAvoidHardwareGpuBuffers(): Boolean = isLikelyEmulator() && !hasDrmRenderNode()

    /**
     * Builds a resilient [RenderersFactory] for all [androidx.media3.exoplayer.ExoPlayer] instances:
     * - Always enables software decoder fallback (`setEnableDecoderFallback(true)`).
     * - On emulators without a DRM render node, prioritizes software video decoders (`c2.android.*` /
     *   `OMX.google.*`) ahead of hardware decoders so video playback succeeds cleanly without rendernode errors.
     */
    fun buildRenderersFactory(context: Context): RenderersFactory {
        val appCtx = context.applicationContext ?: context
        val factory = DefaultRenderersFactory(appCtx)
            .setEnableDecoderFallback(true)
        if (shouldAvoidHardwareGpuBuffers()) {
            factory.setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                val decoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
                    mimeType,
                    requiresSecureDecoder,
                    requiresTunnelingDecoder
                )
                if (MimeTypes.isVideo(mimeType) && decoders.size > 1) {
                    decoders.sortedByDescending { info ->
                        val lowerName = info.name.lowercase()
                        info.softwareOnly ||
                            lowerName.startsWith("c2.android.") ||
                            lowerName.startsWith("omx.google.")
                    }
                } else {
                    decoders
                }
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Asynchronous MediaCodec queueing reduces frame-drop spikes on mid-range SoCs (Android 9+)
            factory.forceEnableMediaCodecAsynchronousQueueing()
        }
        return factory
    }

    fun getOrCreateSimpleCache(context: Context): SimpleCache? {
        simpleCache?.let { return it }
        val appCtx = context.applicationContext ?: context
        if (Looper.myLooper() == Looper.getMainLooper()) {
            // Never perform SimpleCache disk scan / lock contention on the UI thread (prevents ANRs)
            warmDiskCachesAsync(appCtx)
            return simpleCache
        }
        synchronized(simpleCacheLock) {
            simpleCache?.let { return it }
            return runCatching {
                // Clean up any legacy persistent media_stream_cache directory under filesDir
                runCatching {
                    val legacyDir = File(appCtx.filesDir, "media_stream_cache")
                    if (legacyDir.exists()) legacyDir.deleteRecursively()
                }
                val cacheDir = File(appCtx.cacheDir, "session_media_stream_cache").apply {
                    if (!exists()) mkdirs()
                }
                val dbProvider = databaseProvider ?: StandaloneDatabaseProvider(appCtx).also {
                    databaseProvider = it
                }
                val evictor = LeastRecentlyUsedCacheEvictor(MEDIA_CACHE_BYTES)
                SimpleCache(cacheDir, evictor, dbProvider).also {
                    simpleCache = it
                }
            }.onFailure { err ->
                Log.w(TAG, "SimpleCache fallback without disk cache: ${err.message}")
            }.getOrNull()
        }
    }

    /**
     * Upstream DataSource factory powered by [OkHttpChunkedMediaDataSource] (shared HTTP/2 OkHttp
     * connection pool + YouTube `&range=` chunking to defeat single-GET throttling) with per-URI
     * headers from [PlaybackHeaderRegistry].
     */
    fun buildHeaderAwareUpstreamFactory(
        context: Context,
        requestHeaders: Map<String, String> = emptyMap()
    ): DataSource.Factory {
        val appCtx = context.applicationContext ?: context
        val fallbackBrowserUa = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        val defaultHeadersWithUa = LinkedHashMap<String, String>(requestHeaders.size + 1).apply {
            putAll(requestHeaders)
            if (keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                put("User-Agent", fallbackBrowserUa)
            }
        }
        val okHttpFactory = OkHttpChunkedMediaDataSource.Factory(
            client = getPriorityCacheHttpClient(appCtx),
            defaultHeaders = defaultHeadersWithUa,
            headerResolver = { uri -> PlaybackHeaderRegistry.getHeaders(uri) }
        )
        return DefaultDataSource.Factory(appCtx, okHttpFactory)
    }

    /**
     * Returns a lazy [DataSource.Factory] backed by the session [SimpleCache].
     *
     * CRITICAL: ExoPlayer instances are constructed on the Main Thread where [getOrCreateSimpleCache]
     * intentionally returns `null` to prevent UI-thread disk ANRs. Resolving [SimpleCache] lazily
     * inside [DataSource.Factory.createDataSource] (which ExoPlayer invokes on its background loader
     * thread) guarantees that disk caching is ALWAYS active without ever blocking the Main Thread,
     * and automatically re-binds if the session cache is cleared and recreated mid-process.
     */
    private fun createLazySimpleCacheDataSourceFactory(
        appCtx: Context,
        upstreamFactory: DataSource.Factory
    ): DataSource.Factory {
        if (simpleCache == null && Looper.myLooper() == Looper.getMainLooper()) {
            warmDiskCachesAsync(appCtx)
        }
        val factoryLock = Any()
        val cachedPairRef = java.util.concurrent.atomic.AtomicReference<Pair<SimpleCache, CacheDataSource.Factory>?>(null)

        fun resolveFactory(): CacheDataSource.Factory? {
            val cache = getOrCreateSimpleCache(appCtx) ?: return null
            val existing = cachedPairRef.get()
            if (existing != null && existing.first === cache) return existing.second
            synchronized(factoryLock) {
                val rechecked = cachedPairRef.get()
                if (rechecked != null && rechecked.first === cache) return rechecked.second
                val sinkFactory = CacheDataSink.Factory()
                    .setCache(cache)
                    .setFragmentSize(256L * 1024L) // 256 KB fragments eliminate lock stalls during active playback
                val built = CacheDataSource.Factory()
                    .setCache(cache)
                    .setCacheKeyFactory(CacheKeyFactory { dataSpec ->
                        SessionVideoCacheManager.resolveStreamCacheKey(dataSpec.uri.toString())
                    })
                    .setCacheWriteDataSinkFactory(sinkFactory)
                    .setUpstreamDataSourceFactory(upstreamFactory)
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                cachedPairRef.set(cache to built)
                return built
            }
        }

        return DataSource.Factory {
            resolveFactory()?.createDataSource() ?: upstreamFactory.createDataSource()
        }
    }

    /**
     * Full Media3 CacheDataSource.Factory backed by our session SimpleCache.
     * Uses 256 KB fragments to minimize write-lock granularity and serve cached chunks at SSD speed,
     * retaining played media on disk so backward seeks replay instantly without re-downloading.
     */
    fun buildCachedDataSourceFactory(
        context: Context,
        requestHeaders: Map<String, String> = emptyMap()
    ): DataSource.Factory {
        val appCtx = context.applicationContext ?: context
        val upstreamFactory = buildHeaderAwareUpstreamFactory(appCtx, requestHeaders)
        return createLazySimpleCacheDataSourceFactory(appCtx, upstreamFactory)
    }

    /**
     * HLS-aware DataSource.Factory: fetches `.m3u8` playlists directly from network so adaptive
     * manifests stay fresh, while caching binary media segments (`.ts`, `.m4s`, `.mp4`, `.aac`)
     * into the session-only [SimpleCache] for instant replay and backward seek.
     */
    fun buildHlsCachedDataSourceFactory(
        context: Context,
        requestHeaders: Map<String, String> = emptyMap()
    ): DataSource.Factory {
        val appCtx = context.applicationContext ?: context
        val upstreamFactory = buildHeaderAwareUpstreamFactory(appCtx, requestHeaders)
        val segmentCacheFactory = createLazySimpleCacheDataSourceFactory(appCtx, upstreamFactory)

        return DataSource.Factory {
            val directDs = upstreamFactory.createDataSource()
            val cachedDs = segmentCacheFactory.createDataSource()
            object : DataSource {
                private var activeDs: DataSource = directDs
                private val listeners = mutableListOf<androidx.media3.datasource.TransferListener>()

                override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
                    listeners.add(transferListener)
                    directDs.addTransferListener(transferListener)
                    cachedDs.addTransferListener(transferListener)
                }

                override fun open(dataSpec: DataSpec): Long {
                    val uriStr = dataSpec.uri.toString().lowercase()
                    val isPlaylistManifest = uriStr.contains(".m3u8") ||
                        uriStr.contains("/hls_playlist/") ||
                        uriStr.contains("/hls_variant/") ||
                        uriStr.contains("playlist/index")
                    activeDs = if (isPlaylistManifest) directDs else cachedDs
                    return activeDs.open(dataSpec)
                }

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                    return activeDs.read(buffer, offset, length)
                }

                override fun getUri(): Uri? = activeDs.uri

                override fun getResponseHeaders(): Map<String, List<String>> = activeDs.responseHeaders

                override fun close() {
                    activeDs.close()
                }
            }
        }
    }

    /**
     * Dedicated CacheDataSource.Factory for [SessionVideoCacheManager]'s lock-free rolling
     * writer so written 256 KB slices share the exact same quality-specific keys read by ExoPlayer.
     */
    fun buildPrioritySessionCacheWriterFactory(
        context: Context,
        requestHeaders: Map<String, String> = emptyMap()
    ): CacheDataSource.Factory? {
        val appCtx = context.applicationContext ?: context
        val cache = getOrCreateSimpleCache(appCtx) ?: return null
        val upstreamFactory = buildHeaderAwareUpstreamFactory(appCtx, requestHeaders)
        val sinkFactory = CacheDataSink.Factory()
            .setCache(cache)
            .setFragmentSize(256L * 1024L)
        return CacheDataSource.Factory()
            .setCache(cache)
            .setCacheKeyFactory(CacheKeyFactory { dataSpec ->
                SessionVideoCacheManager.resolveStreamCacheKey(dataSpec.uri.toString())
            })
            .setCacheWriteDataSinkFactory(sinkFactory)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /**
     * Returns true when [uriString] points to a device-local media source (`content://`, `file://`,
     * `android.resource://`, `asset://`, or a raw absolute filesystem path).
     */
    fun isLocalMediaUri(uriString: String?): Boolean {
        val clean = uriString?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase()
        return lower.startsWith("content://") ||
            lower.startsWith("file://") ||
            lower.startsWith("android.resource://") ||
            lower.startsWith("asset://") ||
            clean.startsWith("/")
    }

    /**
     * Builds a [MediaSource.Factory] that plays device-local URIs (`content://`, `file://`, raw paths)
     * directly via uncached [DefaultDataSource] (preventing `CacheDataSource` / `SimpleCache` I/O failures
     * on ContentProvider streams), while wrapping remote HTTP(S) streams in [buildCachedDataSourceFactory]
     * and merging adaptive video+audio pairs registered via [PairedAudioRegistry].
     */
    fun buildMediaSourceFactory(
        context: Context,
        requestHeaders: Map<String, String> = emptyMap()
    ): MediaSource.Factory {
        val appCtx = context.applicationContext ?: context
        val localBase = DefaultMediaSourceFactory(DefaultDataSource.Factory(appCtx))
        val uncachedRemoteBase = DefaultMediaSourceFactory(buildHeaderAwareUpstreamFactory(appCtx, requestHeaders))
        val hlsCachedRemoteBase = DefaultMediaSourceFactory(buildHlsCachedDataSourceFactory(appCtx, requestHeaders))
        val remoteBase = DefaultMediaSourceFactory(buildCachedDataSourceFactory(appCtx, requestHeaders))
        return object : MediaSource.Factory {
            override fun setDrmSessionManagerProvider(
                drmSessionManagerProvider: DrmSessionManagerProvider
            ): MediaSource.Factory {
                localBase.setDrmSessionManagerProvider(drmSessionManagerProvider)
                uncachedRemoteBase.setDrmSessionManagerProvider(drmSessionManagerProvider)
                hlsCachedRemoteBase.setDrmSessionManagerProvider(drmSessionManagerProvider)
                remoteBase.setDrmSessionManagerProvider(drmSessionManagerProvider)
                return this
            }

            override fun setLoadErrorHandlingPolicy(
                loadErrorHandlingPolicy: LoadErrorHandlingPolicy
            ): MediaSource.Factory {
                localBase.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
                uncachedRemoteBase.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
                hlsCachedRemoteBase.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
                remoteBase.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
                return this
            }

            override fun getSupportedTypes(): IntArray = remoteBase.supportedTypes

            override fun createMediaSource(mediaItem: MediaItem): MediaSource {
                val rawUri = mediaItem.localConfiguration?.uri?.toString()
                    ?: mediaItem.requestMetadata.mediaUri?.toString()
                    ?: ""
                val normalizedItem = if (rawUri.startsWith("/")) {
                    mediaItem.buildUpon()
                        .setUri(android.net.Uri.fromFile(File(rawUri)))
                        .build()
                } else if (mediaItem.localConfiguration?.uri == null && rawUri.isNotBlank()) {
                    mediaItem.buildUpon()
                        .setUri(rawUri)
                        .build()
                } else {
                    mediaItem
                }
                val effectiveUri = normalizedItem.localConfiguration?.uri?.toString().orEmpty()
                if (isLocalMediaUri(effectiveUri)) {
                    val localVideoSource = localBase.createMediaSource(normalizedItem)
                    val pairedLocalAudio = PairedAudioRegistry.getAudioUrl(effectiveUri)
                        ?: PairedAudioRegistry.getAudioUrl(rawUri)
                    if (pairedLocalAudio.isNullOrBlank()) {
                        return localVideoSource
                    }
                    val normalizedAudioUri = if (pairedLocalAudio.startsWith("/")) {
                        Uri.fromFile(File(pairedLocalAudio)).toString()
                    } else {
                        pairedLocalAudio
                    }
                    val audioFactory = if (isLocalMediaUri(normalizedAudioUri)) localBase else uncachedRemoteBase
                    val audioSource = audioFactory.createMediaSource(
                        MediaItem.Builder().setUri(normalizedAudioUri).build()
                    )
                    return MergingMediaSource(
                        /* adjustPeriodTimeOffsets = */ true,
                        /* clipDurations = */ true,
                        localVideoSource,
                        audioSource
                    )
                }
                val isHls = MediaStreamResolver.isHlsStreamUrl(effectiveUri)
                val preparedItem = if (isHls && normalizedItem.localConfiguration?.mimeType != MimeTypes.APPLICATION_M3U8) {
                    normalizedItem.buildUpon()
                        .setMimeType(MimeTypes.APPLICATION_M3U8)
                        .build()
                } else {
                    normalizedItem
                }
                if (isHls) {
                    return hlsCachedRemoteBase.createMediaSource(preparedItem)
                }
                // Route ALL direct remote streams (including signed googlevideo/videoplayback streams
                // and paired audio tracks) through the session-only SimpleCache so every played byte
                // is retained on disk and rewinding/seeking backwards NEVER re-downloads from network!
                val videoSource = remoteBase.createMediaSource(preparedItem)
                val pairedAudio = PairedAudioRegistry.getAudioUrl(effectiveUri) ?: return videoSource
                val audioSource = remoteBase.createMediaSource(MediaItem.Builder().setUri(pairedAudio).build())
                return MergingMediaSource(
                    /* adjustPeriodTimeOffsets = */ true,
                    /* clipDurations = */ true,
                    videoSource,
                    audioSource
                )
            }
        }
    }

    /**
     * Hardware-RAM-adaptive LoadControl for the main player:
     * scales RAM buffer caps (16 MB on low-end / Lite Mode, 28 MB on mid-range, 48 MB on high-end)
     * and back-buffer durations so low/mid-RAM devices stay free of GC pauses and frame drops while
     * SimpleCache retains earlier chunks on disk for instant backward seeks.
     */
    fun buildMainPlayerLoadControl(): LoadControl {
        val ctx = appContext
        val minBuf = DevicePerformanceProfile.mainPlayerMinBufferMs(ctx)
        val maxBuf = DevicePerformanceProfile.mainPlayerMaxBufferMs(ctx).coerceAtLeast(minBuf)
        val playBuf = DevicePerformanceProfile.mainPlayerBufferForPlaybackMs(ctx).coerceAtMost(minBuf)
        val rebuf = DevicePerformanceProfile.mainPlayerBufferAfterRebufferMs(ctx).coerceAtMost(minBuf)
        val targetBytes = DevicePerformanceProfile.mainPlayerTargetRamBytes(ctx)
        val backBuf = DevicePerformanceProfile.mainPlayerBackBufferMs(ctx)
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(minBuf, maxBuf, playBuf, rebuf)
            .setTargetBufferBytes(targetBytes)
            .setPrioritizeTimeOverSizeThresholds(false)
            .setBackBuffer(backBuf, true)
            .build()
    }

    /**
     * Hardware-RAM-adaptive LoadControl for vertical Shorts:
     * keeps swiping snappy while capping Shorts RAM buffers to 10-24 MB depending on device tier.
     */
    fun buildShortsLoadControl(): LoadControl {
        val ctx = appContext
        val minBuf = DevicePerformanceProfile.shortsMinBufferMs(ctx)
        val maxBuf = DevicePerformanceProfile.shortsMaxBufferMs(ctx).coerceAtLeast(minBuf)
        val playBuf = DevicePerformanceProfile.mainPlayerBufferForPlaybackMs(ctx).coerceAtMost(minBuf)
        val rebuf = DevicePerformanceProfile.mainPlayerBufferAfterRebufferMs(ctx).coerceAtMost(minBuf)
        val targetBytes = DevicePerformanceProfile.shortsTargetRamBytes(ctx)
        val backBuf = DevicePerformanceProfile.shortsBackBufferMs(ctx)
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(minBuf, maxBuf, playBuf, rebuf)
            .setTargetBufferBytes(targetBytes)
            .setPrioritizeTimeOverSizeThresholds(false)
            .setBackBuffer(backBuf, true)
            .build()
    }

    /**
     * Lightweight LoadControl for background Shorts target-segment pre-warming into SimpleCache.
     */
    fun buildShortsPreloadLoadControl(): LoadControl {
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                2_800, // minBufferMs
                4_500, // maxBufferMs
                200,   // bufferForPlaybackMs
                500    // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(1_500, true)
            .build()
    }

    /**
     * Warms Coil memory + persistent disk cache strictly for currently visible URLs.
     * Skipped automatically for non-urgent requests in Lite Mode or on low-end devices.
     */
    fun preloadImages(
        context: Context,
        urls: Collection<String?>,
        scope: String = "home",
        maxItems: Int = 12,
        targetWidthPx: Int = 360,
        targetHeightPx: Int = 202
    ) {
        if (urls.isEmpty()) return
        val appCtx = context.applicationContext ?: context
        if (scope != "urgent" && (isBoostCurrentlyActive() || !DevicePerformanceProfile.shouldPreloadFeedThumbnails(appCtx))) return
        val loader = getImageLoader(appCtx)
        val disposables = scopedImageDisposables.getOrPut(scope) { CopyOnWriteArraySet() }
        urls.asSequence()
            .mapNotNull { it?.trim() }
            .filter { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
            .mapNotNull { optimizeThumbnailUrl(it, compactCard = true) }
            .distinct()
            .take(maxItems.coerceIn(1, 16))
            .forEach { url ->
                if (enqueuedImageUrls.add(url)) {
                    val request = buildSizedImageRequest(
                        context = appCtx,
                        rawUrl = url,
                        targetWidthPx = targetWidthPx,
                        targetHeightPx = targetHeightPx,
                        compactCard = true
                    )
                    val disposable = loader.enqueue(request)
                    disposables.add(disposable)
                    if (disposables.size > 24) {
                        disposables.firstOrNull()?.let { disposables.remove(it) }
                    }
                }
            }
    }

    fun preloadSongsThumbnails(
        context: Context,
        songs: List<Song>,
        maxItems: Int = 6,
        scope: String = "home"
    ) {
        if (songs.isEmpty()) return
        val count = maxItems.coerceIn(1, 12)
        val urls = buildList(count * 2) {
            songs.take(count).forEach { song ->
                RahmaCatalog.resolvedThumbnailUrl(song)?.let { add(it) }
                RahmaCatalog.resolvedAvatarUrl(song)?.let { add(it) }
            }
        }
        preloadImages(context, urls, scope = scope, maxItems = count * 2)
    }

    fun preloadReelsThumbnails(
        context: Context,
        reels: List<RahmaReel>,
        maxItems: Int = 4,
        scope: String = "shorts"
    ) {
        if (reels.isEmpty()) return
        val count = maxItems.coerceIn(1, 8)
        val urls = buildList(count * 2) {
            reels.take(count).forEach { reel ->
                reel.thumbnailUrl?.takeIf { it.startsWith("http", ignoreCase = true) }?.let { add(it) }
                    ?: if (reel.youtubeVideoId.isNotBlank()) {
                        add("https://i.ytimg.com/vi/${reel.youtubeVideoId}/mqdefault.jpg")
                    } else Unit
                reel.channelAvatarUrl?.takeIf { it.startsWith("http", ignoreCase = true) }?.let { add(it) }
            }
        }
        preloadImages(context, urls, scope = scope, maxItems = count * 2)
    }

    fun computeMostReplayedSeekMs(knownMs: Long?, durationMs: Long): Long {
        return when {
            knownMs != null && durationMs > 0L -> knownMs.coerceIn(0L, (durationMs - 1000L).coerceAtLeast(0L))
            knownMs != null -> knownMs.coerceAtLeast(0L)
            durationMs > 0L -> (durationMs * 0.35f).toLong().coerceIn(0L, (durationMs - 1000L).coerceAtLeast(0L))
            else -> 0L
        }
    }

    fun computeEstimatedTargetByteOffset(
        totalBytes: Long,
        targetStartMs: Long,
        durationMs: Long
    ): Long {
        if (totalBytes <= 0L || targetStartMs <= 0L || durationMs <= 0L) return 0L
        val fraction = (targetStartMs.toDouble() / durationMs.toDouble()).coerceIn(0.05, 0.90)
        val approxByte = (totalBytes * fraction).toLong()
        val leadInMargin = 192_000L
        val maxOffset = (totalBytes - 262_144L).coerceAtLeast(0L)
        return (approxByte - leadInMargin).coerceIn(0L, maxOffset)
    }

    data class PreloadedReelTarget(
        val reel: RahmaReel,
        val streamUrl: String,
        val requestHeaders: Map<String, String> = emptyMap(),
        val durationMs: Long = 0L,
        val peakPositionMs: Long? = null,
        val targetStartMs: Long = 0L
    )

    private fun probeStreamContentLengthBytes(
        context: Context,
        streamUrl: String,
        requestHeaders: Map<String, String>
    ): Long? {
        val client = getSharedHttpClient(context)
        val req = Request.Builder()
            .url(streamUrl)
            .head()
            .apply {
                if (requestHeaders.isNotEmpty()) {
                    requestHeaders.forEach { (k, v) -> header(k, v) }
                }
            }
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }
            }
        }.getOrNull()
    }

    /**
     * Pre-buffers a byte segment ([startPositionByte] .. +[maxBytes]) of a direct HTTP MP4/M4A/WebM
     * stream into ExoPlayer's 2 GB [SimpleCache] in background. Automatically yields if active video
     * playback boost is holding priority.
     */
    fun prefetchMediaChunks(
        context: Context,
        streamUrl: String,
        requestHeaders: Map<String, String> = emptyMap(),
        maxBytes: Long = DEFAULT_PREFETCH_BYTES,
        scope: String = "player",
        startPositionByte: Long = 0L,
        respectPlaybackBoost: Boolean = true
    ) {
        val cleanUrl = streamUrl.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) && !cleanUrl.startsWith("https://", ignoreCase = true)) return
        if (!MediaStreamResolver.isDirectMediaUri(cleanUrl) || MediaStreamResolver.isHlsStreamUrl(cleanUrl)) return
        if (respectPlaybackBoost && isBoostCurrentlyActive()) return

        val safeStartByte = startPositionByte.coerceAtLeast(0L)
        val cacheTrackingKey = "$cleanUrl|pos:$safeStartByte"
        val now = System.currentTimeMillis()
        val lastDone = prefetchedMediaKeys[cacheTrackingKey]
        if (lastDone != null && (now - lastDone) < 20 * 60_000L) return
        if (activePrefetchJobs[cacheTrackingKey]?.isActive == true) return

        val appCtx = context.applicationContext ?: context
        if (requestHeaders.isNotEmpty()) {
            PlaybackHeaderRegistry.registerHeaders(cleanUrl, requestHeaders)
        }

        val job = cacheScope.launch(prefetchDispatcher) {
            if (respectPlaybackBoost) {
                awaitPlaybackBoostClear()
                if (isBoostCurrentlyActive()) {
                    activePrefetchJobs.remove(cacheTrackingKey)
                    return@launch
                }
            }
            val cache = getOrCreateSimpleCache(appCtx) ?: run {
                activePrefetchJobs.remove(cacheTrackingKey)
                return@launch
            }
            runCatching {
                withTimeoutOrNull(10_000L) {
                    val upstream = buildHeaderAwareUpstreamFactory(appCtx, requestHeaders)
                    val cacheDataSource = CacheDataSource.Factory()
                        .setCache(cache)
                        .setCacheKeyFactory(CacheKeyFactory { ds ->
                            SessionVideoCacheManager.resolveStreamCacheKey(ds.uri.toString())
                        })
                        .setCacheWriteDataSinkFactory(
                            CacheDataSink.Factory()
                                .setCache(cache)
                                .setFragmentSize(256L * 1024L)
                        )
                        .setUpstreamDataSourceFactory(upstream)
                        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                        .createDataSource()

                    val dataSpec = DataSpec.Builder()
                        .setUri(Uri.parse(cleanUrl))
                        .setPosition(safeStartByte)
                        .setLength(maxBytes)
                        .build()

                    val writer = CacheWriter(cacheDataSource, dataSpec, null, null)
                    writer.cache()
                    prefetchedMediaKeys[cacheTrackingKey] = System.currentTimeMillis()
                }
            }.onFailure { err ->
                Log.d(TAG, "Prefetch skipped for chunk: ${err.message}")
            }
            activePrefetchJobs.remove(cacheTrackingKey)
        }
        activePrefetchJobs[cacheTrackingKey] = job
        registerScopedJob(scope, job)
    }

    /**
     * Pre-buffers chunks targeting a Most Replayed / middle timestamp ([targetStartMs]):
     * caches the small container header (0..256KB) plus ~1.8MB around the estimated byte offset
     * of [targetStartMs] so playback starting from the peak/middle begins immediately without
     * wasting bandwidth buffering unused opening minutes.
     */
    fun prefetchMediaChunksAtTarget(
        context: Context,
        streamUrl: String,
        requestHeaders: Map<String, String> = emptyMap(),
        targetStartMs: Long,
        durationMs: Long,
        maxBytes: Long = 1_800_000L,
        scope: String = "shorts"
    ) {
        val cleanUrl = streamUrl.trim()
        if (targetStartMs <= 1_500L || durationMs <= 0L || MediaStreamResolver.isHlsStreamUrl(cleanUrl)) {
            prefetchMediaChunks(
                context = context,
                streamUrl = cleanUrl,
                requestHeaders = requestHeaders,
                maxBytes = maxBytes,
                scope = scope,
                startPositionByte = 0L
            )
            return
        }
        val appCtx = context.applicationContext ?: context
        val job = cacheScope.launch(prefetchDispatcher) {
            awaitPlaybackBoostClear()
            if (isBoostCurrentlyActive()) return@launch
            val totalBytes = probeStreamContentLengthBytes(appCtx, cleanUrl, requestHeaders) ?: 0L
            if (totalBytes <= 512_000L) {
                prefetchMediaChunks(
                    context = appCtx,
                    streamUrl = cleanUrl,
                    requestHeaders = requestHeaders,
                    maxBytes = maxBytes,
                    scope = scope,
                    startPositionByte = 0L
                )
                return@launch
            }
            val targetOffset = computeEstimatedTargetByteOffset(totalBytes, targetStartMs, durationMs)
            // 1. Small container moov header (0..256KB)
            prefetchMediaChunks(
                context = appCtx,
                streamUrl = cleanUrl,
                requestHeaders = requestHeaders,
                maxBytes = 262_144L,
                scope = scope,
                startPositionByte = 0L
            )
            // 2. Target middle / most-replayed segment
            prefetchMediaChunks(
                context = appCtx,
                streamUrl = cleanUrl,
                requestHeaders = requestHeaders,
                maxBytes = maxBytes,
                scope = scope,
                startPositionByte = targetOffset
            )
        }
        registerScopedJob(scope, job)
    }

    /**
     * Quickly pre-buffers the initialization header + upcoming live byte segment of a newly selected
     * quality stream into ExoPlayer's [SimpleCache] while the current video continues playing smoothly.
     * Bounded to [timeoutMs] so switching never stalls or blocks playback.
     */
    suspend fun warmUpQualitySwitchSegment(
        context: Context,
        streamUrl: String,
        pairedAudioUrl: String? = null,
        requestHeaders: Map<String, String> = emptyMap(),
        currentPositionMs: Long,
        durationMs: Long,
        timeoutMs: Long = 1_600L
    ) = kotlinx.coroutines.withContext(prefetchDispatcher) {
        val cleanUrl = streamUrl.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) && !cleanUrl.startsWith("https://", ignoreCase = true)) return@withContext
        if (!MediaStreamResolver.isDirectMediaUri(cleanUrl) || MediaStreamResolver.isHlsStreamUrl(cleanUrl)) return@withContext
        val appCtx = context.applicationContext ?: context
        val cache = getOrCreateSimpleCache(appCtx) ?: return@withContext
        if (requestHeaders.isNotEmpty()) {
            PlaybackHeaderRegistry.registerHeaders(cleanUrl, requestHeaders)
            pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { PlaybackHeaderRegistry.registerHeaders(it, requestHeaders) }
        }
        runCatching {
            withTimeoutOrNull(timeoutMs) {
                val upstream = buildHeaderAwareUpstreamFactory(appCtx, requestHeaders)
                fun cacheRange(url: String, startByte: Long, lengthBytes: Long) {
                    val cacheDs = CacheDataSource.Factory()
                        .setCache(cache)
                        .setCacheKeyFactory(CacheKeyFactory { ds ->
                            SessionVideoCacheManager.resolveStreamCacheKey(ds.uri.toString())
                        })
                        .setCacheWriteDataSinkFactory(
                            CacheDataSink.Factory()
                                .setCache(cache)
                                .setFragmentSize(256L * 1024L)
                        )
                        .setUpstreamDataSourceFactory(upstream)
                        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                        .createDataSource()
                    val spec = DataSpec.Builder()
                        .setUri(Uri.parse(url))
                        .setPosition(startByte.coerceAtLeast(0L))
                        .setLength(lengthBytes.coerceAtLeast(65_536L))
                        .build()
                    CacheWriter(cacheDs, spec, null, null).cache()
                }

                val targetMs = (currentPositionMs.coerceAtLeast(0L) + 1_200L)
                val totalBytes = if (durationMs > 0L && targetMs > 2_000L) {
                    probeStreamContentLengthBytes(appCtx, cleanUrl, requestHeaders) ?: 0L
                } else 0L

                coroutineScope {
                    // Always warm the moov/init header (first 192 KB)
                    val headerJob = async {
                        runCatching { cacheRange(cleanUrl, 0L, 196_608L) }
                    }
                    // Also warm ~512 KB around the live playback offset when mid-video
                    val offsetJob = if (totalBytes > 512_000L && durationMs > 0L && targetMs > 2_000L) {
                        val estOffset = computeEstimatedTargetByteOffset(totalBytes, targetMs, durationMs)
                        async {
                            runCatching { cacheRange(cleanUrl, estOffset, 524_288L) }
                        }
                    } else null
                    // Warm paired audio header + live offset concurrently if DASH
                    val audioJob = pairedAudioUrl?.takeIf {
                        it.startsWith("http", ignoreCase = true) && !MediaStreamResolver.isHlsStreamUrl(it)
                    }?.let { audioUrl ->
                        async {
                            runCatching { cacheRange(audioUrl, 0L, 196_608L) }
                        }
                    }
                    headerJob.await()
                    offsetJob?.await()
                    audioJob?.await()
                }
            }
        }
    }

    /**
     * Scoped stream & thumbnail pre-resolution (for active player queue items only).
     */
    fun preloadSongsStreamsAndChunks(
        context: Context,
        songs: List<Song>,
        preferredQuality: PreferredQuality,
        maxResolveCount: Int = 2,
        maxChunkPrefetchCount: Int = 1,
        scope: String = "player",
        targetHeightPx: Int? = null
    ) {
        val candidates = songs
            .filterNot { it.id.startsWith("local_") }
            .filter {
                val src = it.externalUrl.orEmpty()
                it.youtubeVideoId.isNotBlank() || src.startsWith("http", ignoreCase = true)
            }
            .take(maxResolveCount.coerceAtMost(3))
        if (candidates.isEmpty()) return

        val appCtx = context.applicationContext ?: context
        val job = cacheScope.launch {
            awaitPlaybackBoostClear()
            if (isBoostCurrentlyActive()) return@launch
            preloadSongsThumbnails(appCtx, candidates, candidates.size, scope = scope)
            coroutineScope {
                candidates.mapIndexed { idx, song ->
                    async(prefetchDispatcher) {
                        if (isBoostCurrentlyActive()) return@async
                        val sourceUrl = song.externalUrl?.takeIf { it.isNotBlank() }
                            ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
                        if (sourceUrl.isBlank()) return@async
                        val resolved = withTimeoutOrNull(6_000L) {
                            MediaStreamResolver.resolvePlayableStream(
                                sourceUrl = sourceUrl,
                                videoIdHint = song.youtubeVideoId,
                                preferredQuality = preferredQuality,
                                bypassCache = false,
                                verifyNetworkStream = false,
                                requireVideoTrack = song.isShort,
                                targetHeightPx = targetHeightPx
                            )
                        } ?: return@async
                        val direct = resolved.streamUrl
                        if (idx < maxChunkPrefetchCount && !direct.isNullOrBlank() && !isBoostCurrentlyActive()) {
                            val mediaKey = song.youtubeVideoId.ifBlank { sourceUrl.ifBlank { song.id } }
                            val resolvedHeight = resolved.actualHeightPx.takeIf { it >= 144 }
                                ?: targetHeightPx?.takeIf { it >= 144 }
                                ?: if (preferredQuality == PreferredQuality.AUTO) 0 else preferredQuality.maxHeightPx
                            PlaybackHeaderRegistry.registerHeaders(direct, resolved.requestHeaders)
                            resolved.pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                                PlaybackHeaderRegistry.registerHeaders(audioUrl, resolved.requestHeaders)
                            }
                            PairedAudioRegistry.register(direct, resolved.pairedAudioUrl)
                            SessionVideoCacheManager.registerStreamQualityKey(direct, mediaKey, resolvedHeight, isAudio = false)
                            SessionVideoCacheManager.registerStreamQualityKey(resolved.pairedAudioUrl, mediaKey, resolvedHeight, isAudio = true)
                            prefetchMediaChunks(
                                context = appCtx,
                                streamUrl = direct,
                                requestHeaders = resolved.requestHeaders,
                                maxBytes = if (idx == 0) 768_000L else 512_000L,
                                scope = scope
                            )
                            resolved.pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                                prefetchMediaChunks(
                                    context = appCtx,
                                    streamUrl = audioUrl,
                                    requestHeaders = resolved.requestHeaders,
                                    maxBytes = 256_000L,
                                    scope = scope
                                )
                            }
                        }
                    }
                }.awaitAll()
            }
        }
        registerScopedJob(scope, job)
    }

    /**
     * Resolves stream URLs and (when [startFromMostReplayed] is enabled) heatmap target timestamps
     * for upcoming Shorts, without competing against an active playback boost.
     */
    suspend fun resolveReelsPreloadTargets(
        reels: List<RahmaReel>,
        preferredQuality: PreferredQuality,
        startFromMostReplayed: Boolean,
        maxCount: Int = 2,
        targetHeightPx: Int? = null
    ): List<PreloadedReelTarget> = coroutineScope {
        val candidates = reels
            .filter { it.youtubeVideoId.isNotBlank() || it.sourceUrl.startsWith("http", ignoreCase = true) }
            .take(maxCount.coerceIn(1, 3))
        if (candidates.isEmpty()) return@coroutineScope emptyList()

        awaitPlaybackBoostClear()
        if (isBoostCurrentlyActive()) return@coroutineScope emptyList()

        candidates.map { reel ->
            async(prefetchDispatcher) {
                if (isBoostCurrentlyActive()) return@async null
                val preDirect = reel.resolvedStreamUrl?.takeIf {
                    MediaStreamResolver.isDirectMediaUri(it) && !MediaStreamResolver.isStreamUrlExpired(it)
                }
                val resolved = if (preDirect != null) {
                    null
                } else {
                    withTimeoutOrNull(6_000L) {
                        MediaStreamResolver.resolvePlayableStream(
                            sourceUrl = MediaStreamResolver.normalizePlayableSourceUrl(reel.sourceUrl, reel.youtubeVideoId),
                            videoIdHint = reel.youtubeVideoId,
                            preferredQuality = preferredQuality,
                            bypassCache = false,
                            verifyNetworkStream = false,
                            requireVideoTrack = true,
                            targetHeightPx = targetHeightPx
                        )
                    }
                }
                val streamUrl = preDirect ?: resolved?.streamUrl ?: return@async null
                val headers = resolved?.requestHeaders ?: emptyMap()
                if (streamUrl.startsWith("http", ignoreCase = true) && headers.isNotEmpty()) {
                    PlaybackHeaderRegistry.registerHeaders(streamUrl, headers)
                    resolved?.pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                        PlaybackHeaderRegistry.registerHeaders(audioUrl, headers)
                    }
                }
                PairedAudioRegistry.register(streamUrl, resolved?.pairedAudioUrl)

                val mediaKey = reel.youtubeVideoId.ifBlank { reel.sourceUrl }
                val resolvedHeight = resolved?.actualHeightPx?.takeIf { it >= 144 }
                    ?: targetHeightPx?.takeIf { it >= 144 }
                    ?: if (preferredQuality == PreferredQuality.AUTO) 0 else preferredQuality.maxHeightPx
                if (mediaKey.isNotBlank()) {
                    SessionVideoCacheManager.registerStreamQualityKey(streamUrl, mediaKey, resolvedHeight, isAudio = false)
                    SessionVideoCacheManager.registerStreamQualityKey(resolved?.pairedAudioUrl, mediaKey, resolvedHeight, isAudio = true)
                }

                val durationMs = ((resolved?.durationSeconds ?: reel.durationSeconds).coerceAtLeast(0)) * 1000L
                val peakMs = if (startFromMostReplayed && reel.youtubeVideoId.isNotBlank()) {
                    MediaStreamResolver.getCachedMostReplayedMs(reel.youtubeVideoId)
                        ?: withTimeoutOrNull(2_500L) {
                            MediaStreamResolver.fetchVideoHeatmapData(reel.youtubeVideoId)?.peakPositionMs
                        }
                } else null

                val targetMs = if (startFromMostReplayed) {
                    computeMostReplayedSeekMs(peakMs, durationMs)
                } else 0L

                PreloadedReelTarget(
                    reel = reel,
                    streamUrl = streamUrl,
                    requestHeaders = headers,
                    durationMs = durationMs,
                    peakPositionMs = peakMs,
                    targetStartMs = targetMs
                )
            }
        }.awaitAll().filterNotNull()
    }

    /**
     * Scoped Shorts stream pre-resolution for up to 2 upcoming reels.
     * Waits for active playback boost to finish first, and when [startFromMostReplayed] is true,
     * pre-fetches heatmap peaks and targets the middle / most-replayed segment instead of 0:00.
     */
    fun preloadReelsStreamsAndChunks(
        context: Context,
        reels: List<RahmaReel>,
        preferredQuality: PreferredQuality,
        maxResolveCount: Int = 2,
        maxChunkPrefetchCount: Int = 2,
        scope: String = "shorts",
        startFromMostReplayed: Boolean = false,
        targetHeightPx: Int? = null
    ) {
        val candidates = reels
            .filter { it.youtubeVideoId.isNotBlank() || it.sourceUrl.startsWith("http", ignoreCase = true) }
            .take(maxResolveCount.coerceAtMost(3))
        if (candidates.isEmpty()) return

        val appCtx = context.applicationContext ?: context
        val job = cacheScope.launch {
            awaitPlaybackBoostClear()
            if (isBoostCurrentlyActive()) return@launch
            preloadReelsThumbnails(appCtx, candidates, candidates.size.coerceAtLeast(2), scope = scope)

            val targets = resolveReelsPreloadTargets(
                reels = candidates,
                preferredQuality = preferredQuality,
                startFromMostReplayed = startFromMostReplayed,
                maxCount = candidates.size,
                targetHeightPx = targetHeightPx
            )
            targets.forEachIndexed { idx, target ->
                if (idx < maxChunkPrefetchCount && !isBoostCurrentlyActive()) {
                    val budgetBytes = if (idx == 0) 1_536_000L else 768_000L
                    val pairedAudio = PairedAudioRegistry.getAudioUrl(target.streamUrl)
                    if (startFromMostReplayed) {
                        prefetchMediaChunksAtTarget(
                            context = appCtx,
                            streamUrl = target.streamUrl,
                            requestHeaders = target.requestHeaders,
                            targetStartMs = target.targetStartMs,
                            durationMs = target.durationMs,
                            maxBytes = budgetBytes,
                            scope = scope
                        )
                    } else {
                        prefetchMediaChunks(
                            context = appCtx,
                            streamUrl = target.streamUrl,
                            requestHeaders = target.requestHeaders,
                            maxBytes = budgetBytes,
                            scope = scope,
                            startPositionByte = 0L
                        )
                    }
                    pairedAudio?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                        prefetchMediaChunks(
                            context = appCtx,
                            streamUrl = audioUrl,
                            requestHeaders = target.requestHeaders,
                            maxBytes = 256_000L,
                            scope = scope,
                            startPositionByte = 0L
                        )
                    }
                }
            }
        }
        registerScopedJob(scope, job)
    }

    fun getMediaCacheUsedBytes(): Long {
        val simpleBytes = runCatching { simpleCache?.cacheSpace ?: 0L }.getOrDefault(0L)
        val sessionBytes = appContext?.let { SessionVideoCacheManager.getSessionCacheUsedBytes(it) } ?: 0L
        return simpleBytes + sessionBytes
    }

    /**
     * Deletes all temporary media playback caches (both [SessionVideoCacheManager] downloaded
     * session video/audio files and Media3 [SimpleCache] chunks) immediately on app exit.
     */
    fun clearSessionMediaCache(context: Context) {
        val appCtx = context.applicationContext ?: context
        cancelAllBackgroundPrefetches()
        prefetchedMediaKeys.clear()
        SessionVideoCacheManager.clearAllSessionCache(appCtx)
        synchronized(simpleCacheLock) {
            runCatching {
                simpleCache?.let { cache ->
                    cache.keys.toList().forEach { key ->
                        runCatching { cache.removeResource(key) }
                    }
                    runCatching { cache.release() }
                }
                simpleCache = null
            }
            runCatching {
                val sessionStreamDir = File(appCtx.cacheDir, "session_media_stream_cache")
                if (sessionStreamDir.exists()) sessionStreamDir.deleteRecursively()
            }
            runCatching {
                val legacyDir = File(appCtx.filesDir, "media_stream_cache")
                if (legacyDir.exists()) legacyDir.deleteRecursively()
            }
        }
    }

    /**
     * Releases transient RAM caches gracefully under Android memory pressure to prevent
     * OutOfMemoryError and background LMKD kills while keeping fast persistent disk caches intact.
     */
    fun trimMemory(level: Int) {
        runCatching {
            val isSevere = level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
            if (isSevere) {
                cancelAllBackgroundPrefetches()
                enqueuedImageUrls.clear()
                prefetchedMediaKeys.clear()
            }
            imageLoader?.memoryCache?.let { memCache ->
                if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                    level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
                ) {
                    memCache.clear()
                } else {
                    memCache.trimMemory(level)
                }
            }
            com.example.data.local.LocalMediaThumbnailHelper.trimMemory(level)
        }
    }

    /**
     * Keeps C.LENGTH_UNSET / cache stats accessible cleanly for testing & diagnostics.
     */
    fun hasCachedStreamChunk(url: String): Boolean {
        if (url.isBlank()) return false
        val trimmed = url.trim()
        if (prefetchedMediaKeys.keys.any { it == trimmed || it.startsWith("$trimmed|pos:") }) return true
        val cache = simpleCache ?: return false
        return runCatching {
            cache.getCachedBytes(trimmed, 0L, 64_000L) > 0L
        }.getOrDefault(false)
    }
}
