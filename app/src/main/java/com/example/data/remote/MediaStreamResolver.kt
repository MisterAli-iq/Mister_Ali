package com.example.data.remote

import android.content.Context
import android.media.MediaCodecList
import android.os.Build
import android.util.Log
import com.example.data.RahmaCatalog
import com.example.model.AudioDownloadQuality
import com.example.model.PreferredQuality
import com.example.ui.components.HeadlessWebStreamExtractor
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume

data class StreamFormatCandidate(
    val url: String,
    val heightPx: Int = 360,
    val bitrateBps: Long = 0L,
    val mimeType: String = "video/mp4",
    val widthPx: Int = 0,
    val codecHint: String = "",
    val fps: Int = 0
)

data class ResolvedStreamResult(
    val streamUrl: String? = null,
    val downloadVideoUrl: String? = null,
    val downloadAudioUrl: String? = null,
    val videoMimeType: String = "video/mp4",
    val audioMimeType: String = "audio/mp4",
    val selectedQualityLabel: String = "HD",
    val pageUrl: String? = null,
    val fallbackEmbedUrl: String? = null,
    val snifferUrl: String? = null,
    val requestHeaders: Map<String, String> = emptyMap(),
    val title: String? = null,
    val thumbnailUrl: String? = null,
    val platformLabel: String = "مباشر",
    val channelName: String? = null,
    val channelHandle: String? = null,
    val isShort: Boolean = false,
    val durationSeconds: Int = 0,
    val mostReplayedPositionMs: Long? = null,
    val isDirectVerified: Boolean = false,
    val errorMessage: String? = null,
    val pairedAudioUrl: String? = null,
    val actualHeightPx: Int = 0,
    val actualFps: Int = 0,
    val availableQualityHeights: List<Int> = emptyList(),
    val supportsAdaptiveSwitch: Boolean = false,
    val isUpcomingPremiere: Boolean = false,
    val premiereStartTimeMs: Long = 0L,
    val premiereMessage: String? = null
)

data class AvailableDownloadQuality(
    val heightPx: Int,
    val maxFps: Int,
    val quality: PreferredQuality,
    val displayBadge: String = PreferredQuality.formatHeightWithFpsBadge(heightPx, maxFps)
)

data class HlsMasterVariant(
    val heightPx: Int,
    val frameRate: Float,
    val bandwidth: Long,
    val codecWeight: Int,
    val audioGroupId: String,
    val uri: String
)

enum class DownloadTargetMode {
    NONE,
    VIDEO_MUXED,
    AUDIO_ONLY
}

/**
 * Multi-source direct stream extractor, verifier, and persistent+memory cache for Media3 ExoPlayer
 * and Real Downloads. Strictly separates webpage links/titles from verified direct playable
 * MP4/M3U8/audio URLs and enforces fast parallel resolution within a 10-second budget.
 */
object MediaStreamResolver {

    private const val TAG = "MediaStreamResolver"
    const val MAX_RESOLUTION_TIMEOUT_MS = 10_000L
    private const val INTERNAL_EXTRACTION_BUDGET_MS = 9_200L
    internal const val TIER1_TIMEOUT_MS = 3_600L
    internal const val TIER2_TIMEOUT_MS = 2_800L
    internal const val TIER3_PROXY_TIMEOUT_MS = 2_400L

    private val EMULATOR_INVIDIOUS_PROXY_BASES = listOf(
        "https://inv.nadeko.net",
        "https://yewtu.be",
        "https://invidious.nerdvpn.de",
        "https://invidious.privacydev.net"
    )

    private val EMULATOR_PIPED_API_BASES = listOf(
        "https://api.piped.private.coffee",
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.adminforge.de"
    )

    @Volatile
    internal var testEmulatorOverride: Boolean? = null

    internal fun isEmulatorPlaybackEnvironment(): Boolean {
        testEmulatorOverride?.let { return it }
        return runCatching {
            com.example.data.cache.AppCacheManager.isLikelyEmulator() ||
                com.example.data.cache.AppCacheManager.shouldAvoidHardwareGpuBuffers()
        }.getOrDefault(false)
    }
    private const val STREAM_CACHE_TTL_MS = 45 * 60_000L
    private const val MAX_CACHE_ENTRIES = 512
    private const val FAILED_CLIENT_COOLDOWN_MS = 45_000L
    private const val FAILED_URL_COOLDOWN_MS = 60_000L
    private const val CONSENT_COOKIE = "CONSENT=YES+cb.20210328-17-p0.en+FX+999; SOCS=CAI"

    private const val VISIONOS_104_UA =
        "com.google.visionos.youtube/1.04(RealityDevice17,1; U; CPU visionOS 26_6_0 like Mac OS X; US)"
    private const val VISIONOS_102_UA =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"
    private const val COBALT_TV_UA =
        "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/25.lts.30.1034943-gold (unlike Gecko), Unknown_TV_Unknown_0/Unknown (Unknown, Unknown)"
    private const val MOBILE_SAFARI_UA =
        "Mozilla/5.0 (iPad; CPU OS 16_7_10 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/16.6 Mobile/15E148 Safari/604.1,gzip(gfe)"
    private const val MAC_SAFARI_UA =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/15.5 Safari/605.1.15,gzip(gfe)"
    private const val ANDROID_CHROME_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private data class CachedStreamEntry(
        val result: ResolvedStreamResult,
        val cachedAtMs: Long,
        val expiresAtMs: Long
    )

    private data class CachedVideoFormatCatalog(
        val videoId: String,
        val progressiveCandidates: List<StreamFormatCandidate>,
        val adaptiveVideoCandidates: List<StreamFormatCandidate>,
        val audioCandidates: List<StreamFormatCandidate>,
        val hlsUrl: StreamFormatCandidate?,
        val hlsHeights: List<Int>,
        val availableHeights: List<Int>,
        val headers: Map<String, String>,
        val title: String?,
        val author: String?,
        val handle: String?,
        val durationSec: Int,
        val clientTag: String,
        val preferHls: Boolean,
        val expiresAtMs: Long
    )

    private data class ClientTelemetry(
        val ewmaLatencyMs: Double,
        val consecutiveFailures: Int,
        val successCount: Int,
        val lastUpdatedMs: Long
    )

    private const val EWMA_ALPHA = 0.30
    private val verifiedStreamCache = ConcurrentHashMap<String, CachedStreamEntry>()
    private val videoFormatCatalogCache = ConcurrentHashMap<String, CachedVideoFormatCatalog>()
    private val inFlightResolutions = ConcurrentHashMap<String, CompletableDeferred<ResolvedStreamResult>>()
    private val clientTelemetryByTag = ConcurrentHashMap<String, ClientTelemetry>()
    private val networkPrewarmed = AtomicBoolean(false)
    private val mostReplayedCache = ConcurrentHashMap<String, Long>()
    private val heatmapCache = ConcurrentHashMap<String, VideoHeatmapData>()
    private val streamClientTagByUrl = ConcurrentHashMap<String, Pair<String, String>>()
    private val failedClientCooldownUntilMs = ConcurrentHashMap<String, Long>()
    private val failedStreamUrlsUntilMs = ConcurrentHashMap<String, Long>()
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var cachedVisitorData: String? = null

    @Volatile
    private var visitorDataFetchedAtMs: Long = 0L

    @Volatile
    private var cachedVisionOsVisitorData: String? = null

    @Volatile
    private var visionOsVisitorDataFetchedAtMs: Long = 0L

    @Volatile
    private var cachedInnerTubeApiKey: String? = null

    @Volatile
    private var cachedSignatureTimestamp: Int? = null

    @Volatile
    private var bootstrapFetchedAtMs: Long = 0L

    @Volatile
    private var diskCacheFile: File? = null

    @Volatile
    private var persistenceInitialized = false

    private val sharedConnectionPool = ConnectionPool(24, 5, TimeUnit.MINUTES)

    private val highConcurrencyDispatcher = Dispatcher().apply {
        maxRequests = 64
        maxRequestsPerHost = 24
    }

    private val probeDispatcher = Dispatcher().apply {
        maxRequests = 64
        maxRequestsPerHost = 24
    }

    private val client = OkHttpClient.Builder()
        .dispatcher(highConcurrencyDispatcher)
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .connectionPool(sharedConnectionPool)
        .connectTimeout(3200, TimeUnit.MILLISECONDS)
        .readTimeout(4200, TimeUnit.MILLISECONDS)
        .callTimeout(5000, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    private val probeClient = OkHttpClient.Builder()
        .dispatcher(probeDispatcher)
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .connectionPool(sharedConnectionPool)
        .connectTimeout(2400, TimeUnit.MILLISECONDS)
        .readTimeout(2800, TimeUnit.MILLISECONDS)
        .callTimeout(3200, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .build()

    internal fun getHttpDispatcherMaxRequestsPerHost(): Int = highConcurrencyDispatcher.maxRequestsPerHost

    fun initPersistence(context: Context) {
        val appCtx = context.applicationContext ?: context
        appContextRef = appCtx
        if (persistenceInitialized) return
        synchronized(this) {
            if (persistenceInitialized) return
            runCatching { File(appCtx.cacheDir, "resolved_streams_cache_v1.json").delete() }
            val file = File(appCtx.cacheDir, "resolved_streams_cache_v2.json")
            diskCacheFile = file
            persistenceInitialized = true
            restoreCacheFromDisk(file)
            warmYouTubeBootstrapAsync()
            prewarmNetworkConnectionsAsync()
        }
    }

    /**
     * Proactively warms DNS + TLS 1.3 + HTTP/2 sockets in [sharedConnectionPool] for YouTube API
     * and thumbnail origins so the very first user tap skips cold connection handshake latency.
     */
    fun prewarmNetworkConnectionsAsync() {
        if (!networkPrewarmed.compareAndSet(false, true)) return
        val endpoints = listOf(
            "https://youtubei.googleapis.com/generate_204",
            "https://www.youtube.com/generate_204",
            "https://i.ytimg.com/generate_204"
        )
        endpoints.forEach { url ->
            persistenceScope.launch {
                runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .head()
                        .header("User-Agent", ANDROID_CHROME_UA)
                        .build()
                    client.newCall(req).execute().use { /* keep socket warm in ConnectionPool */ }
                }
            }
        }
    }

    /**
     * Records an InnerTube client outcome using an Exponentially Weighted Moving Average (EWMA, alpha=0.30)
     * so faster, healthier clients dynamically jump to the front of future hedged races.
     */
    internal fun recordClientResolutionOutcome(clientTag: String, succeeded: Boolean, latencyMs: Long) {
        if (clientTag.isBlank()) return
        val now = System.currentTimeMillis()
        val clampedLatency = latencyMs.coerceIn(40L, 6_000L).toDouble()
        clientTelemetryByTag.compute(clientTag) { _, existing ->
            if (succeeded) {
                val updatedEwma = if (existing == null) {
                    clampedLatency
                } else {
                    EWMA_ALPHA * clampedLatency + (1.0 - EWMA_ALPHA) * existing.ewmaLatencyMs
                }
                ClientTelemetry(
                    ewmaLatencyMs = updatedEwma,
                    consecutiveFailures = 0,
                    successCount = (existing?.successCount ?: 0) + 1,
                    lastUpdatedMs = now
                )
            } else {
                val baseEwma = existing?.ewmaLatencyMs ?: 1_800.0
                val nudgedEwma = (baseEwma * 0.85 + clampedLatency * 0.15).coerceAtMost(6_000.0)
                ClientTelemetry(
                    ewmaLatencyMs = nudgedEwma,
                    consecutiveFailures = ((existing?.consecutiveFailures ?: 0) + 1).coerceAtMost(6),
                    successCount = existing?.successCount ?: 0,
                    lastUpdatedMs = now
                )
            }
        }
    }

    /**
     * Computes a priority latency score (lower is faster/better) blending EWMA latency, quadratic
     * consecutive-failure penalty, reliability bonus, and initial curated rank prior.
     */
    internal fun computeClientPriorityScoreMs(clientTag: String, baseRankIndex: Int): Double {
        val t = clientTelemetryByTag[clientTag] ?: return 800.0 + baseRankIndex * 45.0
        val failurePenalty = t.consecutiveFailures * t.consecutiveFailures * 650.0
        val reliabilityBonus = (t.successCount * 12.0).coerceAtMost(90.0)
        return (t.ewmaLatencyMs + failurePenalty + baseRankIndex * 18.0 - reliabilityBonus).coerceAtLeast(10.0)
    }

    internal fun clearClientTelemetryForTest() {
        clientTelemetryByTag.clear()
    }

    /**
     * Records a stream URL that ExoPlayer failed to play (e.g. HTTP 403 / timeout) so the immediate
     * retry skips the client/proxy that produced it and switches to an alternate working source.
     */
    fun reportPlaybackFailure(
        failedStreamUrl: String?,
        sourceUrl: String = "",
        videoIdHint: String = "",
        coolDownClient: Boolean = true
    ) {
        val cleanStream = failedStreamUrl?.trim().orEmpty()
        if (cleanStream.isNotBlank()) {
            if (failedStreamUrlsUntilMs.size > 256) {
                failedStreamUrlsUntilMs.clear()
            }
            failedStreamUrlsUntilMs[cleanStream] = System.currentTimeMillis() + FAILED_URL_COOLDOWN_MS
            val tagPair = streamClientTagByUrl.remove(cleanStream)
            if (coolDownClient && tagPair != null) {
                val (vid, clientTag) = tagPair
                val key = "${vid.lowercase()}|$clientTag"
                if (failedClientCooldownUntilMs.size > 128) {
                    failedClientCooldownUntilMs.clear()
                }
                failedClientCooldownUntilMs[key] = System.currentTimeMillis() + FAILED_CLIENT_COOLDOWN_MS
            }
        }
        if (sourceUrl.isNotBlank() || videoIdHint.isNotBlank()) {
            invalidateCachedStream(sourceUrl, videoIdHint)
        }
    }

    internal fun isStreamUrlFailed(
        streamUrl: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val clean = streamUrl?.trim().orEmpty()
        if (clean.isBlank()) return false
        val until = failedStreamUrlsUntilMs[clean] ?: return false
        if (nowMs >= until) {
            failedStreamUrlsUntilMs.remove(clean)
            return false
        }
        return true
    }

    fun clearVideoClientCooldowns(videoId: String) {
        val prefix = "${videoId.trim().lowercase()}|"
        if (prefix == "|") return
        failedClientCooldownUntilMs.keys
            .filter { it.startsWith(prefix) }
            .forEach { failedClientCooldownUntilMs.remove(it) }
    }

    internal fun recordStreamClientTag(streamUrl: String, videoId: String, clientTag: String) {
        if (streamUrl.isBlank() || videoId.isBlank() || clientTag.isBlank()) return
        if (streamClientTagByUrl.size > 256) {
            streamClientTagByUrl.clear()
        }
        streamClientTagByUrl[streamUrl.trim()] = videoId to clientTag
    }

    internal fun isClientCoolingDown(
        videoId: String,
        clientTag: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val key = "${videoId.lowercase()}|$clientTag"
        val until = failedClientCooldownUntilMs[key] ?: return false
        if (nowMs >= until) {
            failedClientCooldownUntilMs.remove(key)
            return false
        }
        return true
    }

    internal fun clearFailureCooldownsForTest() {
        streamClientTagByUrl.clear()
        failedClientCooldownUntilMs.clear()
        failedStreamUrlsUntilMs.clear()
    }

    private fun extractBootstrapFromHtml(html: String) {
        if (html.isBlank()) return
        Regex(""""INNERTUBE_API_KEY"\s*:\s*"([A-Za-z0-9_-]{20,})"""").find(html)
            ?.groupValues?.getOrNull(1)?.let { key ->
                cachedInnerTubeApiKey = key
            }
        Regex(""""STS"\s*:\s*(\d{4,6})""").find(html)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { sts ->
                cachedSignatureTimestamp = sts
            }
        Regex(""""VISITOR_DATA"\s*:\s*"(Cg[A-Za-z0-9_%-]{16,})"""").find(html)
            ?.groupValues?.getOrNull(1)?.let { vd ->
                cachedVisitorData = vd
                visitorDataFetchedAtMs = System.currentTimeMillis()
            }
        bootstrapFetchedAtMs = System.currentTimeMillis()
    }

    private fun buildMergedWebCookieHeader(): String {
        val webCookies = HeadlessWebStreamExtractor.getYouTubeWebCookies().orEmpty().trim()
        if (webCookies.isBlank()) return CONSENT_COOKIE
        val lower = webCookies.lowercase()
        val extra = buildList {
            if (!lower.contains("consent=")) add("CONSENT=YES+cb.20210328-17-p0.en+FX+999")
            if (!lower.contains("socs=")) add("SOCS=CAI")
        }
        return if (extra.isEmpty()) webCookies else "$webCookies; ${extra.joinToString("; ")}"
    }

    private fun computeSapisidHashHeader(cookieHeader: String, origin: String): String? {
        val sapisid = Regex("""(?:^|;\s*)(?:__Secure-3PAPISID|SAPISID)=([^;\s]+)""")
            .find(cookieHeader)
            ?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }
            ?: return null
        return runCatching {
            val tsSec = System.currentTimeMillis() / 1000L
            val digest = MessageDigest.getInstance("SHA-1")
                .digest("$tsSec $sapisid $origin".toByteArray(Charsets.UTF_8))
            val hex = digest.joinToString("") { "%02x".format(it) }
            "SAPISIDHASH ${tsSec}_$hex"
        }.getOrNull()
    }

    private fun generateTParameter(): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        return buildString(12) {
            repeat(12) { append(alphabet[kotlin.random.Random.nextInt(alphabet.length)]) }
        }
    }

    private fun warmYouTubeBootstrapAsync(videoIdHint: String = "") {
        val now = System.currentTimeMillis()
        if (cachedVisionOsVisitorData.isNullOrBlank() || (now - visionOsVisitorDataFetchedAtMs) >= 25 * 60_000L) {
            persistenceScope.launch { runCatching { ensureVisionOsVisitorDataQuick() } }
        }
        if (cachedVisitorData.isNullOrBlank() || (now - visitorDataFetchedAtMs) >= 25 * 60_000L) {
            persistenceScope.launch { runCatching { ensureVisitorDataQuick() } }
        }
        if (!cachedInnerTubeApiKey.isNullOrBlank() && (now - bootstrapFetchedAtMs) < 30 * 60_000L) {
            return
        }
        bootstrapFetchedAtMs = now
        persistenceScope.launch {
            runCatching {
                val targetUrl = if (videoIdHint.isNotBlank()) {
                    "https://www.youtube.com/embed/$videoIdHint"
                } else {
                    "https://m.youtube.com/"
                }
                val req = Request.Builder()
                    .url(targetUrl)
                    .header("User-Agent", MOBILE_SAFARI_UA)
                    .header("Accept-Language", "ar,en;q=0.9")
                    .header("Cookie", buildMergedWebCookieHeader())
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        extractBootstrapFromHtml(resp.body?.string().orEmpty())
                    }
                }
            }
        }
    }

    /**
     * Fetches a fresh YouTube visitorData token specifically minted for `VISIONOS` (NewPipeExtractor 2026 pattern).
     */
    private suspend fun ensureVisionOsVisitorDataQuick(): String? {
        val now = System.currentTimeMillis()
        val existing = cachedVisionOsVisitorData?.takeIf { it.isNotBlank() }
        if (existing != null && (now - visionOsVisitorDataFetchedAtMs) < 25 * 60_000L) {
            return existing
        }
        return withTimeoutOrNull(550L) {
            runCatching {
                val payload = JSONObject().apply {
                    put(
                        "context",
                        JSONObject().apply {
                            put(
                                "client",
                                JSONObject().apply {
                                    put("clientName", "VISIONOS")
                                    put("clientVersion", "1.04")
                                    put("deviceMake", "Apple")
                                    put("deviceModel", "RealityDevice17,1")
                                    put("osName", "visionOS")
                                    put("osVersion", "26.6.0.23O770")
                                    put("hl", "en")
                                    put("gl", "US")
                                    put("utcOffsetMinutes", 0)
                                }
                            )
                        }
                    )
                }.toString()
                val req = Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("User-Agent", VISIONOS_104_UA)
                    .header("X-Goog-Api-Format-Version", "2")
                    .header("Accept", "application/json")
                    .build()
                val body = executeCancellableString(req) ?: return@runCatching null
                val vd = JSONObject(body)
                    .optJSONObject("responseContext")
                    ?.optString("visitorData")
                    ?.takeIf { it.isNotBlank() }
                if (vd != null) {
                    cachedVisionOsVisitorData = vd
                    visionOsVisitorDataFetchedAtMs = System.currentTimeMillis()
                }
                vd
            }.getOrNull()
        } ?: cachedVisionOsVisitorData
    }

    /**
     * Fetches a fresh YouTube visitorData token via `/youtubei/v1/visitor_id` (capped tightly at 550ms)
     * for `ANDROID_VR` clients.
     */
    private suspend fun ensureVisitorDataQuick(): String? {
        val now = System.currentTimeMillis()
        val existing = cachedVisitorData?.takeIf { it.isNotBlank() }
        if (existing != null && (now - visitorDataFetchedAtMs) < 25 * 60_000L) {
            return existing
        }
        return withTimeoutOrNull(550L) {
            runCatching {
                val payload = JSONObject().apply {
                    put(
                        "context",
                        JSONObject().apply {
                            put(
                                "client",
                                JSONObject().apply {
                                    put("clientName", "ANDROID_VR")
                                    put("clientVersion", "1.65.10")
                                    put("hl", "en")
                                    put("gl", "US")
                                }
                            )
                        }
                    )
                }.toString()
                val req = Request.Builder()
                    .url("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("User-Agent", "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip")
                    .header("X-YouTube-Client-Name", "28")
                    .header("X-YouTube-Client-Version", "1.65.10")
                    .header("Accept", "application/json")
                    .build()
                val body = executeCancellableString(req) ?: return@runCatching null
                val vd = JSONObject(body)
                    .optJSONObject("responseContext")
                    ?.optString("visitorData")
                    ?.takeIf { it.isNotBlank() }
                if (vd != null) {
                    cachedVisitorData = vd
                    visitorDataFetchedAtMs = System.currentTimeMillis()
                }
                vd
            }.getOrNull()
        } ?: cachedVisitorData
    }

    private fun extractStreamExpiryMs(streamUrl: String, cachedAtMs: Long): Long {
        val expireSec = Regex("""[?&]expire=(\d{9,12})""").find(streamUrl)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val urlExpiryMs = if (expireSec != null) (expireSec * 1000L) - 60_000L else Long.MAX_VALUE
        val maxWindowMs = cachedAtMs + STREAM_CACHE_TTL_MS
        return minOf(urlExpiryMs, maxWindowMs)
    }

    /**
     * Extracts the exact Unix epoch expiration time (in milliseconds) from a signed media URL
     * (e.g., `googlevideo.com/videoplayback?...&expire=1734123456` or `/expire/1734123456`),
     * or returns null if the URL does not carry a time-limited signature.
     */
    fun getStreamExpiryEpochMs(streamUrl: String?): Long? {
        val raw = streamUrl?.trim().orEmpty()
        if (raw.isBlank()) return null
        val expireSec = Regex("""(?:[?&]expire=|/expire/)(\d{9,12})""").find(raw)
            ?.groupValues?.getOrNull(1)?.toLongOrNull() ?: return null
        return expireSec * 1000L
    }

    /**
     * Returns the earliest expiry timestamp across an active video stream and its optional paired audio stream
     * so proactive refresh runs before EITHER track expires.
     */
    fun getEarliestExpiryEpochMs(streamUrl: String?, pairedAudioUrl: String? = null): Long? {
        val vExp = getStreamExpiryEpochMs(streamUrl)
        val aExp = getStreamExpiryEpochMs(pairedAudioUrl)
        return when {
            vExp != null && aExp != null -> minOf(vExp, aExp)
            vExp != null -> vExp
            else -> aExp
        }
    }

    /**
     * Returns true when a time-signed remote stream URL (such as `googlevideo.com/videoplayback?expire=...`)
     * has already expired or is within 30 seconds of expiring so the player refreshes it instead of hitting HTTP 403.
     */
    fun isStreamUrlExpired(streamUrl: String?, nowMs: Long = System.currentTimeMillis()): Boolean {
        val expiryMs = getStreamExpiryEpochMs(streamUrl) ?: return false
        return nowMs >= expiryMs - 30_000L
    }

    fun isResultExpired(result: ResolvedStreamResult, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (isStreamUrlExpired(result.streamUrl, nowMs)) return true
        if (isStreamUrlExpired(result.pairedAudioUrl, nowMs)) return true
        if (isStreamUrlExpired(result.downloadVideoUrl, nowMs)) return true
        if (isStreamUrlExpired(result.downloadAudioUrl, nowMs)) return true
        return false
    }

    fun getNextLowerAvailableHeight(availableHeights: List<Int>, currentHeightPx: Int?): Int? {
        val sorted = availableHeights.filter { it >= 144 }.distinct().sortedDescending()
        if (sorted.isEmpty()) return null
        val ref = currentHeightPx?.takeIf { it > 0 } ?: return sorted.getOrNull(1) ?: sorted.lastOrNull()
        return sorted.firstOrNull { it < ref }
    }

    fun getNextHigherAvailableHeight(availableHeights: List<Int>, currentHeightPx: Int?): Int? {
        val sortedAsc = availableHeights.filter { it >= 144 }.distinct().sorted()
        if (sortedAsc.isEmpty()) return null
        val ref = currentHeightPx?.takeIf { it > 0 } ?: return sortedAsc.lastOrNull()
        return sortedAsc.firstOrNull { it > ref }
    }

    /**
     * Returns all real available video quality heights (covering 144p, 240p, 360p, 480p, 720p, 1080p, etc.)
     * from the cached format catalog, performing a lightweight background resolve when only a partial
     * progressive/single-tier list was initially captured so the quality selector & adaptive engine have
     * the complete quality ladder.
     */
    @Volatile
    var testFullAvailableQualitiesOverride: (suspend (String, String) -> List<Int>)? = null

    /**
     * Instant (< 1ms) lookup of any already-discovered real quality heights for [videoIdHint] / [sourceUrl].
     */
    fun getCachedAvailableQualityHeights(
        sourceUrl: String,
        videoIdHint: String = ""
    ): List<Int> {
        val videoId = videoIdHint.trim().ifBlank { extractYouTubeId(sourceUrl) }
        if (videoId.isBlank()) return emptyList()
        return videoFormatCatalogCache[videoId.lowercase()]
            ?.availableHeights
            .orEmpty()
            .filter { it >= 144 }
            .distinct()
            .sortedDescending()
    }

    /**
     * Returns all real available video quality heights (covering 144p, 240p, 360p, 480p, 720p, 1080p, 1440p, 2160p)
     * from the cached format catalog, HLS master playlist, and full adaptive stream resolution so the quality
     * list always shows every real quality available for the playing video.
     */
    suspend fun fetchFullAvailableQualities(
        sourceUrl: String,
        videoIdHint: String = "",
        forceRefresh: Boolean = false
    ): List<Int> {
        val videoId = videoIdHint.trim().ifBlank { extractYouTubeId(sourceUrl) }
        if (videoId.isBlank()) return emptyList()

        testFullAvailableQualitiesOverride?.let { override ->
            val heights = override(sourceUrl, videoId)
                .filter { it >= 144 }
                .distinct()
                .sortedDescending()
            return heights
        }

        val catalogKey = videoId.lowercase()
        val existingCatalog = videoFormatCatalogCache[catalogKey]
        val cachedHeights = existingCatalog
            ?.availableHeights
            .orEmpty()
            .filter { it >= 144 }
            .distinct()
            .sortedDescending()
        val coreTiers = setOf(144, 240, 360, 480, 720, 1080)
        if (!forceRefresh && cachedHeights.count { it in coreTiers } >= 5) {
            return cachedHeights
        }

        // Fast path: if the cached catalog has an HLS master playlist whose variant resolutions weren't parsed yet,
        // parse the master manifest directly (~150ms) to uncover the full 144p..2160p ladder.
        var probedHlsHeights = emptyList<Int>()
        val catalogHlsUrl = existingCatalog?.hlsUrl?.url
        if (!catalogHlsUrl.isNullOrBlank() && existingCatalog.hlsHeights.size < 5) {
            val hlsManifestText = runCatching {
                val req = Request.Builder()
                    .url(catalogHlsUrl)
                    .get()
                    .apply {
                        existingCatalog.headers.forEach { (k, v) -> header(k, v) }
                    }
                    .build()
                probeClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.peekBody(131_072).string() else ""
                }
            }.getOrDefault("")
            if (hlsManifestText.isNotBlank()) {
                probedHlsHeights = parseHlsMasterHeights(hlsManifestText)
                if (probedHlsHeights.isNotEmpty()) {
                    val updatedHeights = (cachedHeights + probedHlsHeights)
                        .filter { it >= 144 }
                        .distinct()
                        .sortedDescending()
                    videoFormatCatalogCache[catalogKey] = existingCatalog.copy(
                        hlsHeights = (existingCatalog.hlsHeights + probedHlsHeights).distinct().sortedDescending(),
                        availableHeights = updatedHeights
                    )
                    if (!forceRefresh && updatedHeights.count { it in coreTiers } >= 5) {
                        return updatedHeights
                    }
                }
            }
        }

        // Full adaptive resolution (bypassing partial cached progressive entries) up to 4320p (8K) so every
        // real adaptive & HLS quality tier is discovered and stored in the catalog.
        val resolved = withTimeoutOrNull(9_000L) {
            resolvePlayableStream(
                sourceUrl = sourceUrl.ifBlank { "https://www.youtube.com/watch?v=$videoId" },
                videoIdHint = videoId,
                preferredQuality = PreferredQuality.ULTRA_8K,
                bypassCache = true,
                verifyNetworkStream = false,
                requireVideoTrack = true,
                targetHeightPx = 4320,
                preferProgressiveSafe = false
            )
        }
        val refreshedCached = videoFormatCatalogCache[catalogKey]
            ?.availableHeights
            .orEmpty()
        return (cachedHeights + probedHlsHeights + refreshedCached + resolved?.availableQualityHeights.orEmpty())
            .filter { it >= 144 }
            .distinct()
            .sortedDescending()
    }

    internal fun buildAvailableDownloadQualitiesFromPools(
        progressive: List<StreamFormatCandidate>,
        adaptiveVideo: List<StreamFormatCandidate>,
        audio: List<StreamFormatCandidate>,
        hlsVariants: List<HlsMasterVariant> = emptyList(),
        allowAv1: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    ): List<AvailableDownloadQuality> {
        val standardSet = PreferredQuality.standardDownloadHeightsDescending.toSet()
        val maxFpsByHeight = mutableMapOf<Int, Int>()

        fun recordHeightFps(rawHeight: Int, rawFps: Int) {
            val snapped = snapStandardHeight(rawHeight)
            if (snapped !in standardSet) return
            val existing = maxFpsByHeight[snapped] ?: 0
            val cleanFps = rawFps.coerceIn(0, 240)
            if (!maxFpsByHeight.containsKey(snapped) || cleanFps > existing) {
                maxFpsByHeight[snapped] = cleanFps
            }
        }

        progressive.forEach { cand ->
            val h = cand.heightPx.takeIf { it >= 144 }
                ?: normalizeResolutionHeight(cand.widthPx, cand.heightPx)
            if (h >= 144) recordHeightFps(h, cand.fps)
        }
        if (audio.isNotEmpty()) {
            val hasMp4Audio = audio.any { isMp4AudioCandidate(it) }
            val hasWebmAudio = audio.any { isWebmAudioCandidate(it) }
            adaptiveVideo.forEach { cand ->
                val mime = cand.mimeType.lowercase()
                val hint = cand.codecHint.lowercase()
                val isAv1 = hint.contains("av01") || mime.contains("av01")
                if (isAv1 && !allowAv1) return@forEach
                val isWebm = mime.contains("webm") || hint.contains("vp9") || hint.contains("vp09") || hint.contains("vp8")
                val compatible = if (isWebm) hasWebmAudio else hasMp4Audio
                if (!compatible) return@forEach
                val h = cand.heightPx.takeIf { it >= 144 }
                    ?: normalizeResolutionHeight(cand.widthPx, cand.heightPx)
                if (h >= 144) recordHeightFps(h, cand.fps)
            }
        }
        hlsVariants.forEach { variant ->
            val fpsInt = if (variant.frameRate > 0f) kotlin.math.round(variant.frameRate).toInt() else 0
            recordHeightFps(variant.heightPx, fpsInt)
        }

        return PreferredQuality.standardDownloadHeightsDescending
            .filter { maxFpsByHeight.containsKey(it) }
            .map { h ->
                val fps = maxFpsByHeight[h] ?: 0
                AvailableDownloadQuality(
                    heightPx = h,
                    maxFps = fps,
                    quality = PreferredQuality.fromHeightPx(h),
                    displayBadge = PreferredQuality.formatHeightWithFpsBadge(h, fps)
                )
            }
    }

    /**
     * Fetches the real available download resolutions (144p..8K/4320p) and the highest available FPS
     * for each resolution for a specific video. Returns ONLY tiers that actually exist for that video.
     */
    suspend fun fetchAvailableDownloadQualities(
        sourceUrl: String,
        videoIdHint: String = "",
        forceRefresh: Boolean = false
    ): List<AvailableDownloadQuality> = withContext(Dispatchers.IO) {
        val videoId = extractYouTubeId(sourceUrl).ifBlank { videoIdHint.trim() }
        if (videoId.isBlank()) return@withContext emptyList()
        val catalogKey = videoId.lowercase()

        if (forceRefresh || videoFormatCatalogCache[catalogKey] == null) {
            withTimeoutOrNull(9_500L) {
                resolvePlayableStream(
                    sourceUrl = sourceUrl.ifBlank { "https://www.youtube.com/watch?v=$videoId" },
                    videoIdHint = videoId,
                    preferredQuality = PreferredQuality.ULTRA_8K,
                    bypassCache = forceRefresh,
                    verifyNetworkStream = false,
                    requireVideoTrack = true,
                    targetHeightPx = 4320,
                    preferProgressiveSafe = false,
                    downloadMode = DownloadTargetMode.NONE
                )
            }
        }

        val catalog = videoFormatCatalogCache[catalogKey]
        val hlsVariants = mutableListOf<HlsMasterVariant>()
        val hlsUrlStr = catalog?.hlsUrl?.url
        if (!hlsUrlStr.isNullOrBlank()) {
            val manifestText = runCatching {
                val req = Request.Builder()
                    .url(hlsUrlStr)
                    .get()
                    .apply { catalog.headers.forEach { (k, v) -> header(k, v) } }
                    .build()
                probeClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.peekBody(131_072).string() else ""
                }
            }.getOrDefault("")
            if (manifestText.isNotBlank()) {
                hlsVariants += parseHlsMasterVariantsWithFps(manifestText, hlsUrlStr)
            }
        }

        if (catalog == null && hlsVariants.isEmpty()) return@withContext emptyList()
        return@withContext buildAvailableDownloadQualitiesFromPools(
            progressive = catalog?.progressiveCandidates.orEmpty(),
            adaptiveVideo = catalog?.adaptiveVideoCandidates.orEmpty(),
            audio = catalog?.audioCandidates.orEmpty(),
            hlsVariants = hlsVariants
        )
    }

    /**
     * Cleans, unescapes, unwraps redirects, and repairs malformed video links so every YouTube,
     * social, or direct media URL resolves and plays directly without manual editing.
     */
    fun normalizePlayableSourceUrl(rawUrl: String?, videoIdHint: String = ""): String {
        val cleanedHint = videoIdHint.trim()
        val raw = rawUrl
            ?.replace("\\u0026", "&")
            ?.replace("\\/", "/")
            ?.replace("&amp;", "&")
            ?.trim()
            .orEmpty()
        if (raw.isBlank()) {
            return if (cleanedHint.isNotBlank()) "https://www.youtube.com/watch?v=$cleanedHint" else ""
        }
        val lower = raw.lowercase()
        if (lower.startsWith("content://") || lower.startsWith("file://") ||
            lower.startsWith("android.resource://") || lower.startsWith("asset://") ||
            raw.startsWith("/")
        ) {
            return raw
        }
        val unwrapped = LinkValidator.unwrapRedirectWrapperUrl(raw).trim()
        // Keep local loopback test URLs (http://127.0.0.1 / http://localhost) without forcing HTTPS
        val lowerUnwrapped = unwrapped.lowercase()
        if (lowerUnwrapped.startsWith("http://127.0.0.1") || lowerUnwrapped.startsWith("http://localhost")) {
            return unwrapped
        }
        // Preserve already-valid direct media URLs (e.g. signed googlevideo/CDN URLs) without stripping query params
        if (isDirectMediaUri(unwrapped)) {
            return unwrapped
        }
        val sanitized = LinkValidator.sanitizeAndAutoCorrect(unwrapped).ifBlank { unwrapped }
        val ytId = extractYouTubeId(sanitized).ifBlank { cleanedHint }
        if (ytId.isNotBlank() && (
                sanitized.contains("youtube.com", ignoreCase = true) ||
                    sanitized.contains("youtu.be", ignoreCase = true) ||
                    sanitized.contains("youtube-nocookie.com", ignoreCase = true) ||
                    sanitized.equals(ytId, ignoreCase = true)
                )
        ) {
            return if (sanitized.contains("/shorts/", ignoreCase = true)) {
                "https://www.youtube.com/shorts/$ytId"
            } else {
                "https://www.youtube.com/watch?v=$ytId"
            }
        }
        return sanitized
    }

    private fun restoreCacheFromDisk(file: File) {
        if (!file.exists()) return
        runCatching {
            val raw = file.readText()
            if (raw.isBlank()) return
            val arr = JSONArray(raw)
            val now = System.currentTimeMillis()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = obj.optString("key")
                val streamUrl = obj.optString("streamUrl")
                val expiresAt = obj.optLong("expiresAtMs", 0L)
                val cachedAt = obj.optLong("cachedAtMs", 0L)
                if (key.isBlank() || streamUrl.isBlank() || now > expiresAt || !isDirectMediaUri(streamUrl)) continue

                val headersObj = obj.optJSONObject("headers")
                val headers = buildMap {
                    headersObj?.keys()?.forEach { hKey ->
                        put(hKey, headersObj.optString(hKey))
                    }
                }
                val heightsArr = obj.optJSONArray("availableQualityHeights")
                val cachedHeights = buildList {
                    if (heightsArr != null) {
                        for (hIdx in 0 until heightsArr.length()) {
                            val hVal = heightsArr.optInt(hIdx, 0)
                            if (hVal >= 144) add(hVal)
                        }
                    }
                }.distinct().sortedDescending()
                val result = ResolvedStreamResult(
                    streamUrl = streamUrl,
                    downloadVideoUrl = obj.optString("downloadVideoUrl").takeIf { it.isNotBlank() },
                    downloadAudioUrl = obj.optString("downloadAudioUrl").takeIf { it.isNotBlank() },
                    videoMimeType = obj.optString("videoMimeType", "video/mp4"),
                    audioMimeType = obj.optString("audioMimeType", "audio/mp4"),
                    selectedQualityLabel = obj.optString("selectedQualityLabel", "HD"),
                    pageUrl = obj.optString("pageUrl").takeIf { it.isNotBlank() },
                    fallbackEmbedUrl = obj.optString("fallbackEmbedUrl").takeIf { it.isNotBlank() },
                    snifferUrl = obj.optString("snifferUrl").takeIf { it.isNotBlank() },
                    requestHeaders = headers,
                    title = obj.optString("title").takeIf { it.isNotBlank() },
                    thumbnailUrl = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                    platformLabel = obj.optString("platformLabel", "مباشر"),
                    channelName = obj.optString("channelName").takeIf { it.isNotBlank() },
                    channelHandle = obj.optString("channelHandle").takeIf { it.isNotBlank() },
                    isShort = obj.optBoolean("isShort", false),
                    durationSeconds = obj.optInt("durationSeconds", 0),
                    isDirectVerified = true,
                    pairedAudioUrl = obj.optString("pairedAudioUrl").takeIf { it.isNotBlank() },
                    actualHeightPx = obj.optInt("actualHeightPx", 0),
                    availableQualityHeights = cachedHeights,
                    supportsAdaptiveSwitch = obj.optBoolean("supportsAdaptiveSwitch", false)
                )
                verifiedStreamCache[key] = CachedStreamEntry(
                    result = result,
                    cachedAtMs = cachedAt,
                    expiresAtMs = expiresAt
                )
            }
        }.onFailure { err ->
            Log.d(TAG, "Restoring disk stream cache skipped: ${err.message}")
        }
    }

    private fun schedulePersistToDisk() {
        val target = diskCacheFile ?: return
        persistenceScope.launch {
            runCatching {
                val now = System.currentTimeMillis()
                val snapshot = verifiedStreamCache.entries
                    .filter { now <= it.value.expiresAtMs && !it.value.result.streamUrl.isNullOrBlank() }
                    .sortedByDescending { it.value.cachedAtMs }
                    .take(MAX_CACHE_ENTRIES)
                val arr = JSONArray()
                for ((key, entry) in snapshot) {
                    val r = entry.result
                    val obj = JSONObject().apply {
                        put("key", key)
                        put("cachedAtMs", entry.cachedAtMs)
                        put("expiresAtMs", entry.expiresAtMs)
                        put("streamUrl", r.streamUrl)
                        put("downloadVideoUrl", r.downloadVideoUrl.orEmpty())
                        put("downloadAudioUrl", r.downloadAudioUrl.orEmpty())
                        put("videoMimeType", r.videoMimeType)
                        put("audioMimeType", r.audioMimeType)
                        put("selectedQualityLabel", r.selectedQualityLabel)
                        put("pageUrl", r.pageUrl.orEmpty())
                        put("fallbackEmbedUrl", r.fallbackEmbedUrl.orEmpty())
                        put("snifferUrl", r.snifferUrl.orEmpty())
                        put("title", r.title.orEmpty())
                        put("thumbnailUrl", r.thumbnailUrl.orEmpty())
                        put("platformLabel", r.platformLabel)
                        put("channelName", r.channelName.orEmpty())
                        put("channelHandle", r.channelHandle.orEmpty())
                        put("isShort", r.isShort)
                        put("durationSeconds", r.durationSeconds)
                        put("pairedAudioUrl", r.pairedAudioUrl.orEmpty())
                        put("actualHeightPx", r.actualHeightPx)
                        put("supportsAdaptiveSwitch", r.supportsAdaptiveSwitch)
                        if (r.availableQualityHeights.isNotEmpty()) {
                            put("availableQualityHeights", JSONArray(r.availableQualityHeights))
                        }
                        if (r.requestHeaders.isNotEmpty()) {
                            put("headers", JSONObject(r.requestHeaders))
                        }
                    }
                    arr.put(obj)
                }
                target.writeText(arr.toString())
            }
        }
    }

    fun getCachedStream(
        sourceUrl: String,
        videoIdHint: String = "",
        preferredQuality: PreferredQuality = PreferredQuality.HIGH,
        audioQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
        targetHeightPx: Int? = null,
        downloadMode: DownloadTargetMode = DownloadTargetMode.NONE
    ): ResolvedStreamResult? {
        val key = buildCacheKey(sourceUrl, videoIdHint, preferredQuality, audioQuality, targetHeightPx, downloadMode) ?: return null
        val entry = verifiedStreamCache[key] ?: return null
        val now = System.currentTimeMillis()
        if (now > entry.expiresAtMs ||
            entry.result.streamUrl.isNullOrBlank() ||
            isResultExpired(entry.result, now) ||
            isStreamUrlFailed(entry.result.streamUrl, now) ||
            isStreamUrlFailed(entry.result.pairedAudioUrl, now) ||
            isStreamUrlFailed(entry.result.downloadVideoUrl, now) ||
            isStreamUrlFailed(entry.result.downloadAudioUrl, now)
        ) {
            verifiedStreamCache.remove(key)
            return null
        }
        return entry.result
    }

    fun putCachedStream(
        sourceUrl: String,
        videoIdHint: String = "",
        preferredQuality: PreferredQuality,
        result: ResolvedStreamResult,
        audioQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
        targetHeightPx: Int? = null,
        downloadMode: DownloadTargetMode = DownloadTargetMode.NONE
    ) {
        val url = result.streamUrl ?: return
        if (!isDirectMediaUri(url)) return
        val key = buildCacheKey(sourceUrl, videoIdHint, preferredQuality, audioQuality, targetHeightPx, downloadMode) ?: return
        if (verifiedStreamCache.size >= MAX_CACHE_ENTRIES) {
            val oldestKey = verifiedStreamCache.entries.minByOrNull { it.value.cachedAtMs }?.key
            if (oldestKey != null) verifiedStreamCache.remove(oldestKey)
        }
        val now = System.currentTimeMillis()
        verifiedStreamCache[key] = CachedStreamEntry(
            result = result.copy(isDirectVerified = true),
            cachedAtMs = now,
            expiresAtMs = extractStreamExpiryMs(url, now)
        )
        schedulePersistToDisk()
    }

    fun preCacheInstagramStream(
        pageUrl: String,
        directVideoUrl: String,
        title: String?,
        thumbnailUrl: String?,
        handle: String = "",
        channelName: String? = null
    ) {
        if (pageUrl.isBlank() || !isDirectMediaUri(directVideoUrl)) return
        val cleanHandle = handle.trim()
        val resolvedChannel = channelName?.takeIf { it.isNotBlank() }
            ?: if (cleanHandle.equals("@rahmariadh", ignoreCase = true)) {
                "رحمة رياض • إنستغرام الرسمي"
            } else {
                cleanHandle.ifBlank { "إنستغرام" }
            }
        val headers = mapOf(
            "User-Agent" to MOBILE_SAFARI_UA,
            "Referer" to "https://www.instagram.com/"
        )
        val result = ResolvedStreamResult(
            streamUrl = directVideoUrl,
            downloadVideoUrl = directVideoUrl,
            downloadAudioUrl = directVideoUrl,
            videoMimeType = "video/mp4",
            selectedQualityLabel = "HD",
            pageUrl = pageUrl,
            fallbackEmbedUrl = "${pageUrl.trimEnd('/')}/embed/captioned/",
            snifferUrl = "${pageUrl.trimEnd('/')}/embed/captioned/",
            requestHeaders = headers,
            title = title,
            thumbnailUrl = thumbnailUrl,
            platformLabel = if (cleanHandle.isNotBlank()) "انستغرام • $cleanHandle" else "إنستغرام",
            channelName = resolvedChannel,
            channelHandle = cleanHandle,
            isShort = true,
            isDirectVerified = true
        )
        PreferredQuality.entries.forEach { q ->
            putCachedStream(
                sourceUrl = pageUrl,
                videoIdHint = "",
                preferredQuality = q,
                result = result
            )
        }
    }

    fun preCacheTikTokStream(
        pageUrl: String,
        directVideoUrl: String,
        audioUrl: String? = null,
        title: String?,
        thumbnailUrl: String?,
        channelName: String? = null,
        handle: String? = null,
        durationSeconds: Int = 0
    ) {
        if (pageUrl.isBlank() || !directVideoUrl.startsWith("http", ignoreCase = true)) return
        val headers = mapOf(
            "User-Agent" to ANDROID_CHROME_UA,
            "Referer" to "https://www.tiktok.com/"
        )
        val result = ResolvedStreamResult(
            streamUrl = directVideoUrl,
            downloadVideoUrl = directVideoUrl,
            downloadAudioUrl = audioUrl ?: directVideoUrl,
            videoMimeType = "video/mp4",
            audioMimeType = if (!audioUrl.isNullOrBlank()) "audio/mpeg" else "video/mp4",
            selectedQualityLabel = "HD",
            pageUrl = pageUrl,
            fallbackEmbedUrl = Regex("""/video/(\d+)""").find(pageUrl)?.groupValues?.getOrNull(1)?.let {
                "https://www.tiktok.com/embed/v2/$it"
            } ?: pageUrl,
            snifferUrl = pageUrl,
            requestHeaders = headers,
            title = title,
            thumbnailUrl = thumbnailUrl,
            platformLabel = channelName ?: "تيك توك",
            channelName = channelName ?: handle ?: "تيك توك",
            channelHandle = handle,
            isShort = true,
            durationSeconds = durationSeconds,
            isDirectVerified = true
        )
        PreferredQuality.entries.forEach { q ->
            putCachedStream(
                sourceUrl = pageUrl,
                videoIdHint = "",
                preferredQuality = q,
                result = result
            )
        }
    }

    fun preCacheDirectMediaStream(
        pageUrl: String,
        directMediaUrl: String,
        title: String? = null,
        thumbnailUrl: String? = null,
        platformLabel: String = "فيديو ويب",
        channelName: String? = null,
        isShort: Boolean = false
    ) {
        if (pageUrl.isBlank() || !isDirectMediaUri(directMediaUrl)) return
        val isHls = isHlsStreamUrl(directMediaUrl)
        val isAudio = isAudioPath(directMediaUrl.lowercase())
        val headers = mapOf(
            "User-Agent" to ANDROID_CHROME_UA,
            "Referer" to pageUrl
        )
        val result = ResolvedStreamResult(
            streamUrl = directMediaUrl,
            downloadVideoUrl = if (!isHls && !isAudio) directMediaUrl else null,
            downloadAudioUrl = if (!isHls) directMediaUrl else null,
            videoMimeType = if (isHls) "application/x-mpegurl" else if (isAudio) "audio/mp4" else "video/mp4",
            selectedQualityLabel = "HD",
            pageUrl = pageUrl,
            fallbackEmbedUrl = pageUrl,
            snifferUrl = pageUrl,
            requestHeaders = headers,
            title = title,
            thumbnailUrl = thumbnailUrl,
            platformLabel = platformLabel,
            channelName = channelName ?: platformLabel,
            isShort = isShort,
            isDirectVerified = true
        )
        PreferredQuality.entries.forEach { q ->
            putCachedStream(
                sourceUrl = pageUrl,
                videoIdHint = "",
                preferredQuality = q,
                result = result
            )
        }
    }

    fun invalidateCachedStream(sourceUrl: String, videoIdHint: String = "") {
        val ytId = extractYouTubeId(sourceUrl).ifBlank { videoIdHint.trim() }
        val normalized = sourceUrl.trim().lowercase()
        if (ytId.isNotBlank()) {
            videoFormatCatalogCache.remove(ytId.lowercase())
        }
        val keysToRemove = verifiedStreamCache.keys.filter { k ->
            (ytId.isNotBlank() && k.startsWith("yt:${ytId.lowercase()}|")) ||
                (normalized.isNotBlank() && k.startsWith("url:$normalized|"))
        }
        if (keysToRemove.isNotEmpty()) {
            keysToRemove.forEach { verifiedStreamCache.remove(it) }
            schedulePersistToDisk()
        }
    }

    fun clearStreamCache() {
        verifiedStreamCache.clear()
        videoFormatCatalogCache.clear()
    }

    private fun buildCacheKey(
        sourceUrl: String,
        videoIdHint: String,
        quality: PreferredQuality,
        audioQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
        targetHeightPx: Int? = null,
        downloadMode: DownloadTargetMode = DownloadTargetMode.NONE
    ): String? {
        val qualityTag = if (targetHeightPx != null && targetHeightPx > 0) "h:$targetHeightPx" else quality.name
        val audioSuffix = if (audioQuality == AudioDownloadQuality.HIGH) "" else "|a:${audioQuality.name}"
        val dlSuffix = if (downloadMode == DownloadTargetMode.NONE) "" else "|dl:${downloadMode.name}"
        val ytId = extractYouTubeId(sourceUrl).ifBlank { videoIdHint.trim() }
        if (ytId.isNotBlank()) return "yt:${ytId.lowercase()}|$qualityTag$audioSuffix$dlSuffix"
        val clean = sourceUrl.trim().lowercase()
        if (clean.isBlank()) return null
        return "url:$clean|$qualityTag$audioSuffix$dlSuffix"
    }

    suspend fun resolveDownloadStream(
        sourceUrl: String,
        videoIdHint: String = "",
        isAudioOnly: Boolean,
        preferredQuality: PreferredQuality = PreferredQuality.HIGH,
        audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
        bypassCache: Boolean = false,
        preferProgressiveSafe: Boolean = false,
        targetHeightPx: Int? = null
    ): ResolvedStreamResult {
        val mode = if (isAudioOnly) DownloadTargetMode.AUDIO_ONLY else DownloadTargetMode.VIDEO_MUXED
        val effectiveTargetHeight = if (isAudioOnly) {
            null
        } else {
            targetHeightPx?.takeIf { it >= 144 }
                ?: if (preferredQuality == PreferredQuality.AUTO) null else preferredQuality.maxHeightPx
        }
        val primary = resolvePlayableStream(
            sourceUrl = sourceUrl,
            videoIdHint = videoIdHint,
            preferredQuality = preferredQuality,
            bypassCache = bypassCache,
            verifyNetworkStream = true,
            requireVideoTrack = !isAudioOnly,
            audioDownloadQuality = audioDownloadQuality,
            targetHeightPx = effectiveTargetHeight,
            preferProgressiveSafe = preferProgressiveSafe,
            downloadMode = mode
        )
        val primaryUrl = if (isAudioOnly) {
            primary.downloadAudioUrl ?: primary.streamUrl
        } else {
            primary.downloadVideoUrl ?: primary.streamUrl
        }
        if (!primaryUrl.isNullOrBlank() &&
            isDirectMediaUri(primaryUrl) &&
            !isHlsStreamUrl(primaryUrl) &&
            !isStreamUrlExpired(primaryUrl) &&
            !isStreamUrlFailed(primaryUrl)
        ) {
            return primary
        }
        // Before giving up, try a fresh bypassCache pass at the EXACT requested resolution (NEVER downgrade!)
        if (!bypassCache && !isAudioOnly && effectiveTargetHeight != null) {
            val freshSameQuality = resolvePlayableStream(
                sourceUrl = sourceUrl,
                videoIdHint = videoIdHint,
                preferredQuality = preferredQuality,
                bypassCache = true,
                verifyNetworkStream = true,
                requireVideoTrack = true,
                audioDownloadQuality = audioDownloadQuality,
                targetHeightPx = effectiveTargetHeight,
                preferProgressiveSafe = false,
                downloadMode = mode
            )
            val freshUrl = freshSameQuality.downloadVideoUrl ?: freshSameQuality.streamUrl
            if (!freshUrl.isNullOrBlank() &&
                isDirectMediaUri(freshUrl) &&
                !isHlsStreamUrl(freshUrl) &&
                !isStreamUrlExpired(freshUrl) &&
                !isStreamUrlFailed(freshUrl)
            ) {
                return freshSameQuality
            }
        }
        // Alternative progressive pass strictly locked to the SAME chosen resolution (NEVER downgrade to 360p!)
        val sameQualityAltFallback = resolvePlayableStream(
            sourceUrl = sourceUrl,
            videoIdHint = videoIdHint,
            preferredQuality = preferredQuality,
            bypassCache = true,
            verifyNetworkStream = true,
            requireVideoTrack = !isAudioOnly,
            audioDownloadQuality = audioDownloadQuality,
            targetHeightPx = effectiveTargetHeight,
            preferProgressiveSafe = preferProgressiveSafe || effectiveTargetHeight == null || effectiveTargetHeight <= 720,
            downloadMode = mode
        )
        val fallbackUrl = if (isAudioOnly) {
            sameQualityAltFallback.downloadAudioUrl ?: sameQualityAltFallback.streamUrl
        } else {
            sameQualityAltFallback.downloadVideoUrl ?: sameQualityAltFallback.streamUrl
        }
        if (!fallbackUrl.isNullOrBlank() &&
            isDirectMediaUri(fallbackUrl) &&
            !isHlsStreamUrl(fallbackUrl) &&
            !isStreamUrlExpired(fallbackUrl) &&
            !isStreamUrlFailed(fallbackUrl)
        ) {
            return sameQualityAltFallback
        }
        // Headless WebView rescue on real Android devices if direct InnerTube calls were bot-challenged
        val ytId = extractYouTubeId(sourceUrl).ifBlank { videoIdHint.trim() }
        val appCtx = appContextRef
        if (ytId.isNotBlank() && appCtx != null) {
            val webExtracted = runCatching {
                HeadlessWebStreamExtractor.extractYouTubeStreams(
                    context = appCtx,
                    videoId = ytId,
                    timeoutMs = 8_000L
                )
            }.getOrNull()
            if (webExtracted != null) {
                val parsedSd = webExtracted.streamingDataJson?.let { rawSd ->
                    runCatching { JSONObject(rawSd) }.getOrNull()
                }
                if (parsedSd != null) {
                    val webPicked = pickFromYouTubeStreamingData(
                        videoId = ytId,
                        originalPageUrl = sourceUrl.ifBlank { buildMobileYouTubeWatchUrl(ytId) },
                        isShortHint = sourceUrl.contains("/shorts/", ignoreCase = true),
                        streamingData = parsedSd,
                        headers = webExtracted.requestHeaders,
                        title = primary.title ?: sameQualityAltFallback.title,
                        author = primary.channelName ?: sameQualityAltFallback.channelName,
                        durationSec = primary.durationSeconds.takeIf { it > 0 } ?: sameQualityAltFallback.durationSeconds,
                        clientTag = "headless_web",
                        preferredQuality = preferredQuality,
                        targetHeightPx = effectiveTargetHeight,
                        preferHls = false,
                        verifyNetworkStream = false,
                        requireVideoTrack = !isAudioOnly,
                        audioDownloadQuality = audioDownloadQuality,
                        preferProgressiveSafe = false,
                        downloadMode = mode
                    )
                    val pickedUrl = if (isAudioOnly) {
                        webPicked?.downloadAudioUrl ?: webPicked?.streamUrl
                    } else {
                        webPicked?.downloadVideoUrl ?: webPicked?.streamUrl
                    }
                    val matchesLockedHeight = effectiveTargetHeight == null ||
                        webPicked?.actualHeightPx?.let { it > 0 && snapStandardHeight(it) == snapStandardHeight(effectiveTargetHeight) } == true
                    if (webPicked != null && !pickedUrl.isNullOrBlank() &&
                        matchesLockedHeight &&
                        isDirectMediaUri(pickedUrl) && !isHlsStreamUrl(pickedUrl)
                    ) {
                        return webPicked
                    }
                }
                val directMuxed = webExtracted.directMuxedOrHlsUrl?.takeIf {
                    isDirectMediaUri(it) && !isHlsStreamUrl(it) && !isStreamUrlExpired(it)
                }
                if (!isAudioOnly && directMuxed != null && effectiveTargetHeight == null) {
                    return ResolvedStreamResult(
                        streamUrl = directMuxed,
                        downloadVideoUrl = directMuxed,
                        videoMimeType = "video/mp4",
                        selectedQualityLabel = preferredQuality.titleArabic,
                        pageUrl = sourceUrl.ifBlank { buildMobileYouTubeWatchUrl(ytId) },
                        requestHeaders = webExtracted.requestHeaders,
                        title = primary.title ?: sameQualityAltFallback.title,
                        thumbnailUrl = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
                        platformLabel = "يوتيوب",
                        channelName = primary.channelName ?: sameQualityAltFallback.channelName,
                        isDirectVerified = false
                    )
                }
                if (isAudioOnly && !webExtracted.adaptiveAudioUrl.isNullOrBlank()) {
                    val aUrl = webExtracted.adaptiveAudioUrl
                    return ResolvedStreamResult(
                        streamUrl = aUrl,
                        downloadAudioUrl = aUrl,
                        audioMimeType = "audio/mp4",
                        selectedQualityLabel = audioDownloadQuality.titleArabic,
                        pageUrl = sourceUrl.ifBlank { buildMobileYouTubeWatchUrl(ytId) },
                        requestHeaders = webExtracted.requestHeaders,
                        title = primary.title ?: sameQualityAltFallback.title,
                        thumbnailUrl = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
                        platformLabel = "يوتيوب",
                        channelName = primary.channelName ?: sameQualityAltFallback.channelName,
                        isDirectVerified = false
                    )
                }
                if (!isAudioOnly && !webExtracted.adaptiveVideoUrl.isNullOrBlank()) {
                    val vUrl = webExtracted.adaptiveVideoUrl
                    val aUrl = webExtracted.adaptiveAudioUrl
                    return ResolvedStreamResult(
                        streamUrl = vUrl,
                        downloadVideoUrl = vUrl,
                        pairedAudioUrl = aUrl,
                        downloadAudioUrl = aUrl,
                        videoMimeType = "video/mp4",
                        audioMimeType = "audio/mp4",
                        selectedQualityLabel = preferredQuality.titleArabic,
                        pageUrl = sourceUrl.ifBlank { buildMobileYouTubeWatchUrl(ytId) },
                        requestHeaders = webExtracted.requestHeaders,
                        title = primary.title ?: sameQualityAltFallback.title,
                        thumbnailUrl = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
                        platformLabel = "يوتيوب",
                        channelName = primary.channelName ?: sameQualityAltFallback.channelName,
                        isDirectVerified = false
                    )
                }
            }
        }
        // Final fast unverified pass at the SAME chosen resolution (NEVER downgrade to 360p!)
        return resolvePlayableStream(
            sourceUrl = sourceUrl,
            videoIdHint = videoIdHint,
            preferredQuality = preferredQuality,
            bypassCache = true,
            verifyNetworkStream = false,
            requireVideoTrack = !isAudioOnly,
            audioDownloadQuality = audioDownloadQuality,
            targetHeightPx = effectiveTargetHeight,
            preferProgressiveSafe = false,
            downloadMode = mode
        )
    }

    suspend fun resolvePlayableStream(
        sourceUrl: String,
        videoIdHint: String = "",
        preferredQuality: PreferredQuality = PreferredQuality.HIGH,
        bypassCache: Boolean = false,
        verifyNetworkStream: Boolean = true,
        requireVideoTrack: Boolean = false,
        audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
        targetHeightPx: Int? = null,
        preferProgressiveSafe: Boolean = false,
        downloadMode: DownloadTargetMode = DownloadTargetMode.NONE
    ): ResolvedStreamResult = withContext(Dispatchers.IO) {
        val raw = normalizePlayableSourceUrl(sourceUrl, videoIdHint)
        val lower = raw.lowercase()
        val isLocal = lower.startsWith("content://") || lower.startsWith("file://")

        // 0. Check verified in-memory cache first for < 1ms playback start (auto-evicts expired/failed URLs)
        if (!bypassCache) {
            getCachedStream(raw, videoIdHint, preferredQuality, audioDownloadQuality, targetHeightPx, downloadMode)?.let { cached ->
                val cachedUrl = cached.streamUrl.orEmpty()
                val hlsDisallowed = downloadMode != DownloadTargetMode.NONE && isHlsStreamUrl(cachedUrl)
                if (cachedUrl.isNotBlank() &&
                    !hlsDisallowed &&
                    !isResultExpired(cached) &&
                    !isStreamUrlFailed(cachedUrl) &&
                    !isStreamUrlFailed(cached.pairedAudioUrl) &&
                    (!requireVideoTrack || !isAudioPath(cachedUrl.lowercase()))
                ) {
                    return@withContext cached
                }
            }
        }

        // 0b. SingleFlight in-flight request coalescing: if an identical resolution (e.g. from prefetch
        // or a rapid double-tap) is already in progress, join its result with zero duplicate HTTP calls.
        val singleFlightKey = if (!bypassCache && !isLocal) {
            buildCacheKey(raw, videoIdHint, preferredQuality, audioDownloadQuality, targetHeightPx, downloadMode)?.let { base ->
                "$base|v:${if (verifyNetworkStream) 1 else 0}|rv:${if (requireVideoTrack) 1 else 0}|ps:${if (preferProgressiveSafe) 1 else 0}"
            }
        } else {
            null
        }

        if (singleFlightKey != null) {
            while (true) {
                val myDeferred = CompletableDeferred<ResolvedStreamResult>()
                val existing = inFlightResolutions.putIfAbsent(singleFlightKey, myDeferred)
                if (existing != null) {
                    val joined = try {
                        existing.await()
                    } catch (ce: CancellationException) {
                        if (!coroutineContext.isActive) throw ce
                        // Leader (e.g. background prefetch) was cancelled while this active caller is still alive; take over cleanly.
                        null
                    }
                    if (joined != null) return@withContext joined
                    continue
                }
                return@withContext try {
                    val result = executeResolvePlayableStreamCore(
                        raw = raw,
                        lower = lower,
                        videoIdHint = videoIdHint,
                        preferredQuality = preferredQuality,
                        verifyNetworkStream = verifyNetworkStream,
                        requireVideoTrack = requireVideoTrack,
                        audioDownloadQuality = audioDownloadQuality,
                        targetHeightPx = targetHeightPx,
                        preferProgressiveSafe = preferProgressiveSafe,
                        downloadMode = downloadMode
                    )
                    myDeferred.complete(result)
                    result
                } catch (t: Throwable) {
                    myDeferred.completeExceptionally(t)
                    throw t
                } finally {
                    inFlightResolutions.remove(singleFlightKey, myDeferred)
                }
            }
        }

        executeResolvePlayableStreamCore(
            raw = raw,
            lower = lower,
            videoIdHint = videoIdHint,
            preferredQuality = preferredQuality,
            verifyNetworkStream = verifyNetworkStream,
            requireVideoTrack = requireVideoTrack,
            audioDownloadQuality = audioDownloadQuality,
            targetHeightPx = targetHeightPx,
            preferProgressiveSafe = preferProgressiveSafe,
            downloadMode = downloadMode
        )
    }

    private suspend fun executeResolvePlayableStreamCore(
        raw: String,
        lower: String,
        videoIdHint: String,
        preferredQuality: PreferredQuality,
        verifyNetworkStream: Boolean,
        requireVideoTrack: Boolean,
        audioDownloadQuality: AudioDownloadQuality,
        targetHeightPx: Int?,
        preferProgressiveSafe: Boolean,
        downloadMode: DownloadTargetMode
    ): ResolvedStreamResult {
        // 1. Direct local content/file URI or pre-verified non-expired direct remote media URL
        if (isDirectMediaUri(raw) && !isStreamUrlExpired(raw) && !isStreamUrlFailed(raw)) {
            val isLocal = lower.startsWith("content://") || lower.startsWith("file://")
            val isAudio = isAudioPath(lower)
            val isHls = isHlsStreamUrl(raw)
            val headers = if (isLocal) emptyMap() else mapOf("User-Agent" to ANDROID_CHROME_UA)
            val probe = if (isLocal || !verifyNetworkStream) {
                ProbeResult(ProbeOutcome.OK)
            } else {
                probeStreamWithDetails(raw, headers)
            }
            if (probe.outcome == ProbeOutcome.OK) {
                val desiredH = targetHeightPx?.takeIf { it > 0 } ?: preferredQuality.maxHeightPx
                val hlsHeights = probe.hlsHeights
                val actualH = if (hlsHeights.isNotEmpty()) {
                    hlsHeights.filter { it <= desiredH }.maxOrNull() ?: hlsHeights.minOrNull() ?: 0
                } else 0
                val directRes = ResolvedStreamResult(
                    streamUrl = raw,
                    downloadVideoUrl = if (!isLocal && !isHls && !isAudio) raw else null,
                    downloadAudioUrl = if (!isLocal && !isHls) raw else null,
                    videoMimeType = if (isHls) "application/x-mpegurl" else if (isAudio) "audio/mp4" else "video/mp4",
                    audioMimeType = if (lower.contains(".mp3")) "audio/mpeg" else "audio/mp4",
                    selectedQualityLabel = if (actualH > 0) "${actualH}p" else "HD",
                    pageUrl = raw,
                    requestHeaders = headers,
                    platformLabel = if (isLocal) "جهازي" else "بث مباشر",
                    isDirectVerified = true,
                    actualHeightPx = actualH,
                    availableQualityHeights = hlsHeights,
                    supportsAdaptiveSwitch = isHls && hlsHeights.size > 1
                )
                if (!isLocal) putCachedStream(raw, videoIdHint, preferredQuality, directRes, audioDownloadQuality, targetHeightPx)
                return directRes
            }
        }

        // 2. Bounded extraction within strict budget (< 10s total)
        val resolved = withTimeoutOrNull(INTERNAL_EXTRACTION_BUDGET_MS) {
            val effectiveRaw = if (LinkValidator.isShortenedLink(raw) && !lower.contains("youtu.be/")) {
                resolveRedirectTarget(raw) ?: raw
            } else {
                raw
            }
            val effectiveLower = effectiveRaw.lowercase()

            // Re-check if redirect landed directly on a playable stream
            if (effectiveRaw != raw && isDirectMediaUri(effectiveRaw) && !isStreamUrlExpired(effectiveRaw)) {
                val headers = mapOf("User-Agent" to ANDROID_CHROME_UA)
                val probe = if (!verifyNetworkStream) ProbeResult(ProbeOutcome.OK) else probeStreamWithDetails(effectiveRaw, headers)
                if (probe.outcome == ProbeOutcome.OK) {
                    val isHls = isHlsStreamUrl(effectiveRaw)
                    val desiredH = targetHeightPx?.takeIf { it > 0 } ?: preferredQuality.maxHeightPx
                    val hlsHeights = probe.hlsHeights
                    val actualH = if (hlsHeights.isNotEmpty()) {
                        hlsHeights.filter { it <= desiredH }.maxOrNull() ?: hlsHeights.minOrNull() ?: 0
                    } else 0
                    return@withTimeoutOrNull ResolvedStreamResult(
                        streamUrl = effectiveRaw,
                        downloadVideoUrl = if (!isHls) effectiveRaw else null,
                        downloadAudioUrl = if (!isHls) effectiveRaw else null,
                        videoMimeType = if (isHls) "application/x-mpegurl" else "video/mp4",
                        selectedQualityLabel = if (actualH > 0) "${actualH}p" else "HD",
                        pageUrl = raw,
                        requestHeaders = headers,
                        platformLabel = "بث مباشر",
                        isDirectVerified = true,
                        actualHeightPx = actualH,
                        availableQualityHeights = hlsHeights,
                        supportsAdaptiveSwitch = isHls && hlsHeights.size > 1
                    )
                }
            }

            // 3. YouTube Video / Short (includes youtube.com, youtu.be, youtube-nocookie.com, and videoIdHint)
            val ytId = extractYouTubeId(effectiveRaw).ifBlank { videoIdHint.trim() }
            if (ytId.isNotBlank() && (
                    effectiveLower.contains("youtube.com") ||
                        effectiveLower.contains("youtu.be") ||
                        effectiveLower.contains("youtube-nocookie.com") ||
                        effectiveRaw.isBlank() ||
                        isStreamUrlExpired(effectiveRaw) ||
                        isStreamUrlFailed(effectiveRaw) ||
                        (!isDirectMediaUri(effectiveRaw) && videoIdHint.isNotBlank())
                    )
            ) {
                return@withTimeoutOrNull resolveYouTubeStream(
                    videoId = ytId,
                    originalPageUrl = if (isDirectMediaUri(effectiveRaw)) "https://www.youtube.com/watch?v=$ytId" else effectiveRaw.ifBlank { "https://www.youtube.com/watch?v=$ytId" },
                    isShortHint = effectiveLower.contains("/shorts/"),
                    preferredQuality = preferredQuality,
                    verifyNetworkStream = verifyNetworkStream,
                    requireVideoTrack = requireVideoTrack,
                    audioDownloadQuality = audioDownloadQuality,
                    targetHeightPx = targetHeightPx,
                    preferProgressiveSafe = preferProgressiveSafe,
                    downloadMode = downloadMode
                )
            }

            // 4. Instagram Reel / Post
            if (effectiveLower.contains("instagram.com")) {
                return@withTimeoutOrNull resolveInstagramStream(effectiveRaw, verifyNetworkStream)
            }

            // 5. TikTok Video
            if (effectiveLower.contains("tiktok.com")) {
                return@withTimeoutOrNull resolveTikTokStream(effectiveRaw, preferredQuality, verifyNetworkStream, targetHeightPx)
            }

            // 6. Facebook Video / Reel / Watch
            if (effectiveLower.contains("facebook.com") || effectiveLower.contains("fb.watch") || effectiveLower.contains("fb.com")) {
                return@withTimeoutOrNull resolveFacebookStream(effectiveRaw, preferredQuality, verifyNetworkStream, targetHeightPx)
            }

            // 7. Dailymotion Video
            if (effectiveLower.contains("dailymotion.com") || effectiveLower.contains("dai.ly/")) {
                return@withTimeoutOrNull resolveDailymotionStream(effectiveRaw, preferredQuality, verifyNetworkStream, targetHeightPx)
            }

            // 8. Vimeo Video
            if (effectiveLower.contains("vimeo.com")) {
                return@withTimeoutOrNull resolveVimeoStream(effectiveRaw, preferredQuality, verifyNetworkStream, targetHeightPx)
            }

            // 9. SoundCloud Track
            if (effectiveLower.contains("soundcloud.com")) {
                return@withTimeoutOrNull resolveSoundCloudStream(effectiveRaw, verifyNetworkStream)
            }

            // 9b. Spotify Track / Album / Artist / Episode
            if (effectiveLower.contains("open.spotify.com") || effectiveLower.contains("spotify.com") || effectiveLower.contains("spoti.fi")) {
                return@withTimeoutOrNull resolveSpotifyStream(effectiveRaw, verifyNetworkStream)
            }

            // 10. Generic webpage OpenGraph / JSON-LD / HTML5 <video> scan + sniffer target URL
            if (effectiveLower.startsWith("http://") || effectiveLower.startsWith("https://")) {
                return@withTimeoutOrNull resolveGenericWebVideo(effectiveRaw, verifyNetworkStream, preferredQuality, targetHeightPx)
            }

            ResolvedStreamResult(
                pageUrl = raw.ifBlank { null },
                errorMessage = "الرابط غير مدعوم للتشغيل المباشر"
            )
        } ?: ResolvedStreamResult(
            pageUrl = raw.ifBlank { null },
            fallbackEmbedUrl = buildPageSnifferUrl(raw, videoIdHint),
            snifferUrl = buildPageSnifferUrl(raw, videoIdHint),
            errorMessage = "استغرق تحميل البث المباشر وقتاً أطول من المعتاد"
        )

        if (!resolved.streamUrl.isNullOrBlank() && isDirectMediaUri(resolved.streamUrl)) {
            val hlsDisallowed = downloadMode != DownloadTargetMode.NONE && isHlsStreamUrl(resolved.streamUrl)
            if (!hlsDisallowed && (!requireVideoTrack || !isAudioPath(resolved.streamUrl.lowercase()))) {
                putCachedStream(raw, videoIdHint, preferredQuality, resolved, audioDownloadQuality, targetHeightPx, downloadMode)
            }
        }
        return resolved
    }

    suspend fun fetchLinkPreviewMetadata(rawUrl: String): ResolvedStreamResult = withContext(Dispatchers.IO) {
        val unwrapped = LinkValidator.unwrapRedirectWrapperUrl(rawUrl).trim()
        val ytId = extractYouTubeId(unwrapped)
        withTimeoutOrNull(6_000L) {
            resolvePlayableStream(
                sourceUrl = unwrapped,
                videoIdHint = ytId,
                preferredQuality = PreferredQuality.MEDIUM,
                bypassCache = false,
                verifyNetworkStream = false
            )
        } ?: ResolvedStreamResult(
            pageUrl = unwrapped,
            title = if (ytId.isNotBlank()) "فيديو يوتيوب ($ytId)" else unwrapped.substringAfter("://").substringBefore("/"),
            thumbnailUrl = if (ytId.isNotBlank()) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else null,
            platformLabel = LinkValidator.detectSource(unwrapped).sourceLabelArabic
        )
    }

    suspend fun verifyAndCacheSniffedStream(
        originalPageUrl: String,
        videoIdHint: String = "",
        sniffedMediaUrl: String,
        requestHeaders: Map<String, String> = emptyMap(),
        titleHint: String? = null,
        preferredQuality: PreferredQuality = PreferredQuality.HIGH
    ): ResolvedStreamResult? = withContext(Dispatchers.IO) {
        val unwrappedPage = LinkValidator.unwrapRedirectWrapperUrl(originalPageUrl)
        val clean = sniffedMediaUrl.trim()
        if (!isDirectMediaUri(clean)) return@withContext null
        val mergedHeaders = if (requestHeaders.isEmpty()) {
            mapOf("User-Agent" to ANDROID_CHROME_UA, "Referer" to unwrappedPage)
        } else requestHeaders
        if (!verifyDirectPlayableStream(clean, mergedHeaders)) return@withContext null

        val isHls = isHlsStreamUrl(clean)
        val result = ResolvedStreamResult(
            streamUrl = clean,
            downloadVideoUrl = if (!isHls && !isAudioPath(clean.lowercase())) clean else null,
            downloadAudioUrl = if (!isHls) clean else null,
            videoMimeType = if (isHls) "application/x-mpegurl" else "video/mp4",
            selectedQualityLabel = "${preferredQuality.maxHeightPx}p",
            pageUrl = unwrappedPage,
            fallbackEmbedUrl = buildPageSnifferUrl(unwrappedPage, videoIdHint),
            snifferUrl = buildPageSnifferUrl(unwrappedPage, videoIdHint),
            requestHeaders = mergedHeaders,
            title = titleHint,
            platformLabel = "بث مباشر",
            isDirectVerified = true
        )
        putCachedStream(unwrappedPage, videoIdHint, preferredQuality, result)
        result
    }

    /**
     * Stores full browser-captured YouTube `streamingData` (from `ytInitialPlayerResponse` or
     * intercepted `/youtubei/v1/player` JSON) into [videoFormatCatalogCache] so subsequent
     * quality switches and direct MP4/M4A downloads reuse the fresh browser-signed URLs immediately.
     */
    fun cacheSniffedStreamingData(
        videoId: String,
        streamingDataJson: String,
        requestHeaders: Map<String, String> = emptyMap(),
        titleHint: String? = null
    ) {
        val cleanId = extractYouTubeId(videoId).ifBlank { videoId.trim() }
        if (cleanId.isBlank() || streamingDataJson.isBlank()) return
        runCatching {
            val sd = JSONObject(streamingDataJson)
            val progressive = extractCandidatesFromArray(sd.optJSONArray("formats"), audioOnly = false)
            val adaptiveVideo = extractCandidatesFromArray(sd.optJSONArray("adaptiveFormats"), audioOnly = false)
            val adaptiveAudio = extractCandidatesFromArray(sd.optJSONArray("adaptiveFormats"), audioOnly = true)
            val hlsRaw = sd.optString("hlsManifestUrl").takeIf { it.startsWith("http", ignoreCase = true) }
            val hlsCandidate = hlsRaw?.let {
                StreamFormatCandidate(url = it, heightPx = 720, mimeType = "application/x-mpegurl")
            }
            if (progressive.isEmpty() && adaptiveVideo.isEmpty() && adaptiveAudio.isEmpty() && hlsCandidate == null) {
                return
            }
            val effectiveHeaders = if (requestHeaders.isNotEmpty()) {
                requestHeaders.toMap()
            } else {
                mapOf("User-Agent" to MOBILE_SAFARI_UA, "Referer" to "https://m.youtube.com/watch?v=$cleanId")
            }
            val allHeights = (progressive + adaptiveVideo)
                .map { it.heightPx }
                .filter { it >= 144 }
                .distinct()
                .sortedDescending()
            val sampleUrl = hlsRaw
                ?: progressive.firstOrNull()?.url
                ?: adaptiveVideo.firstOrNull()?.url
                ?: adaptiveAudio.firstOrNull()?.url
            val nowMs = System.currentTimeMillis()
            val expMs = sampleUrl?.let { extractStreamExpiryMs(it, nowMs) }
                ?: (nowMs + STREAM_CACHE_TTL_MS)
            if (videoFormatCatalogCache.size > 128) {
                videoFormatCatalogCache.clear()
            }
            videoFormatCatalogCache[cleanId.lowercase()] = CachedVideoFormatCatalog(
                videoId = cleanId,
                progressiveCandidates = progressive,
                adaptiveVideoCandidates = adaptiveVideo,
                audioCandidates = adaptiveAudio,
                hlsUrl = hlsCandidate,
                hlsHeights = emptyList(),
                availableHeights = allHeights,
                headers = effectiveHeaders,
                title = titleHint,
                author = null,
                handle = null,
                durationSec = 0,
                clientTag = "sniffer:browser",
                preferHls = hlsCandidate != null,
                expiresAtMs = minOf(nowMs + STREAM_CACHE_TTL_MS, expMs.coerceAtLeast(nowMs + 120_000L))
            )
        }
    }

    fun buildPageSnifferUrl(rawUrl: String, videoIdHint: String = ""): String? {
        val unwrapped = LinkValidator.unwrapRedirectWrapperUrl(rawUrl).trim()
        val ytId = extractYouTubeId(unwrapped).ifBlank { videoIdHint.trim() }
        // Use mobile watch page (never external /embed/ which blocks copyrighted music videos with Error 150/153)
        if (ytId.isNotBlank()) return "https://m.youtube.com/watch?v=$ytId"
        return unwrapped.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
    }

    /**
     * Strictly distinguishes verified direct playable media files/streams from webpage/watch links.
     */
    fun isDirectMediaUri(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        val lower = trimmed.lowercase()

        if (lower.startsWith("content://") || lower.startsWith("file://")) return true
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false

        val pathWithoutQuery = lower.substringBefore("?").substringBefore("#")

        // Reject explicit webpage file extensions and common HTML watch/reel routes
        if (pathWithoutQuery.endsWith(".html") ||
            pathWithoutQuery.endsWith(".htm") ||
            pathWithoutQuery.endsWith(".php") ||
            pathWithoutQuery.endsWith(".asp") ||
            pathWithoutQuery.endsWith(".aspx")
        ) {
            return false
        }
        if (lower.contains("google.com/url") ||
            lower.contains("youtube.com/redirect") ||
            lower.contains("l.facebook.com/") ||
            lower.contains("lm.facebook.com/") ||
            lower.contains("l.instagram.com/") ||
            lower.contains("youtube.com/watch") ||
            lower.contains("youtube.com/shorts/") ||
            lower.contains("youtube.com/live/") ||
            lower.contains("youtube.com/embed/") ||
            lower.contains("youtube-nocookie.com/embed/") ||
            lower.contains("youtu.be/") ||
            lower.contains("instagram.com/reel") ||
            lower.contains("instagram.com/p/") ||
            lower.contains("instagram.com/tv/") ||
            (lower.contains("tiktok.com/") && lower.contains("/video/")) ||
            lower.contains("facebook.com/plugins/") ||
            lower.contains("dailymotion.com/video/") ||
            lower.contains("dailymotion.com/embed/") ||
            lower.contains("dai.ly/") ||
            Regex("""^https?://(?:www\.)?vimeo\.com/\d+""").containsMatchIn(lower) ||
            (lower.contains("soundcloud.com/") && !lower.contains("sndcdn.com"))
        ) {
            return false
        }

        val directExtensions = listOf(".mp4", ".m3u8", ".webm", ".mp3", ".m4a", ".aac", ".ogg", ".wav")
        if (directExtensions.any { pathWithoutQuery.endsWith(it) || pathWithoutQuery.contains("$it/") }) {
            return true
        }

        return pathWithoutQuery.contains("googlevideo.com/videoplayback") ||
            (pathWithoutQuery.contains("/videoplayback") && (lower.contains("itag=") || lower.contains("mime=") || lower.contains("expire=") || lower.contains("host="))) ||
            (pathWithoutQuery.contains("/latest_version") && (lower.contains("itag=") || lower.contains("id="))) ||
            pathWithoutQuery.contains("manifest.googlevideo.com") ||
            pathWithoutQuery.contains("/api/manifest/hls") ||
            pathWithoutQuery.contains("hls_playlist") ||
            pathWithoutQuery.contains("tikwm.com/video/media") ||
            pathWithoutQuery.contains("p.scdn.co/mp3-preview") ||
            (pathWithoutQuery.contains("tiktokcdn") && (lower.contains("mime_type=video") || pathWithoutQuery.contains("/video/"))) ||
            (pathWithoutQuery.contains("fbcdn.net") && (lower.contains(".mp4") || lower.contains("efg="))) ||
            (pathWithoutQuery.contains("cdninstagram.com") && !pathWithoutQuery.endsWith(".jpg") && !pathWithoutQuery.endsWith(".webp") && (lower.contains(".mp4") || lower.contains("mime_type=video")))
    }

    private fun isAudioPath(lowerUrl: String): Boolean {
        val path = lowerUrl.substringBefore("?").substringBefore("#")
        return path.endsWith(".mp3") || path.endsWith(".m4a") || path.endsWith(".aac") || path.endsWith(".ogg") || path.endsWith(".wav")
    }

    fun isHlsStreamUrl(url: String): Boolean {
        val lower = url.lowercase()
        val path = lower.substringBefore("?").substringBefore("#")
        return path.endsWith(".m3u8") ||
            lower.contains(".m3u8") ||
            lower.contains("/api/manifest/hls") ||
            lower.contains("hls_playlist") ||
            lower.contains("application/vnd.apple.mpegurl")
    }

    private enum class ProbeOutcome {
        OK,
        REJECTED_HTTP,
        NETWORK_ERROR
    }

    private data class ProbeResult(
        val outcome: ProbeOutcome,
        val hlsHeights: List<Int> = emptyList()
    )

    internal fun snapStandardHeight(rawHeight: Int): Int {
        if (rawHeight <= 0) return 0
        return when (rawHeight) {
            in 4200..4450 -> 4320
            in 2100..2200 -> 2160
            in 1400..1480 -> 1440
            in 1040..1120 -> 1080
            in 690..750 -> 720
            in 460..510 -> 480
            in 340..385 -> 360
            in 225..260 -> 240
            in 135..165 -> 144
            else -> rawHeight
        }
    }

    internal fun normalizeResolutionHeight(
        widthPx: Int = 0,
        heightPx: Int = 0,
        qualityLabel: String = ""
    ): Int {
        val fromLabel = parseQualityHeightOrZero(qualityLabel)
        if (fromLabel >= 144) return fromLabel
        if (widthPx > 0 && heightPx > 0) {
            val shortSide = minOf(widthPx, heightPx)
            val snapped = snapStandardHeight(shortSide)
            if (snapped >= 100) return snapped
        }
        if (heightPx > 0) {
            val snapped = snapStandardHeight(heightPx)
            if (snapped >= 100) return snapped
        }
        return 0
    }

    internal fun parseHlsMasterVariantsWithFps(manifestText: String, baseUrl: String = ""): List<HlsMasterVariant> {
        if (manifestText.isBlank() || !manifestText.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
            return emptyList()
        }
        val lines = manifestText.lineSequence().map { it.trim() }.toList()
        val variants = mutableListOf<HlsMasterVariant>()
        val resRegex = Regex("""RESOLUTION\s*=\s*(\d{2,5})\s*[x×]\s*(\d{2,5})""", RegexOption.IGNORE_CASE)
        val fpsRegex = Regex("""FRAME-RATE\s*=\s*([\d.]+)""", RegexOption.IGNORE_CASE)
        val bwRegex = Regex("""BANDWIDTH\s*=\s*(\d+)""", RegexOption.IGNORE_CASE)
        val codecsRegex = Regex("""CODECS="([^"]+)"""", RegexOption.IGNORE_CASE)
        val audioRegex = Regex("""AUDIO="([^"]+)"""", RegexOption.IGNORE_CASE)

        for (i in lines.indices) {
            val line = lines[i]
            if (!line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) continue
            val resMatch = resRegex.find(line)
            val h = if (resMatch != null) {
                val w = resMatch.groupValues[1].toIntOrNull() ?: 0
                val ht = resMatch.groupValues[2].toIntOrNull() ?: 0
                normalizeResolutionHeight(widthPx = w, heightPx = ht)
                    .takeIf { it >= 144 } ?: if (w > 0 && ht > 0) snapStandardHeight(minOf(w, ht)) else 0
            } else 0
            if (h < 144) continue
            val frameRate = fpsRegex.find(line)?.groupValues?.getOrNull(1)?.toFloatOrNull()?.takeIf { it > 0f } ?: 0f
            val bw = bwRegex.find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
            val codecs = codecsRegex.find(line)?.groupValues?.getOrNull(1)?.lowercase().orEmpty()
            val audioGroup = audioRegex.find(line)?.groupValues?.getOrNull(1).orEmpty()
            val codecWeight = when {
                codecs.contains("avc1") || codecs.contains("avc3") -> 10
                codecs.contains("hvc1") || codecs.contains("hev1") -> 7
                codecs.contains("vp09") || codecs.contains("vp9") -> 5
                codecs.contains("av01") -> 1
                else -> 6
            }
            val nextUri = lines.drop(i + 1).firstOrNull { it.isNotEmpty() && !it.startsWith("#") }.orEmpty()
            val resolvedUri = if (baseUrl.isNotBlank() && nextUri.isNotBlank()) {
                runCatching { java.net.URI(baseUrl).resolve(nextUri).toString() }.getOrDefault(nextUri)
            } else nextUri
            variants += HlsMasterVariant(
                heightPx = h,
                frameRate = frameRate,
                bandwidth = bw,
                codecWeight = codecWeight,
                audioGroupId = audioGroup,
                uri = resolvedUri
            )
        }
        return variants
    }

    internal fun parseHlsMasterHeights(manifestText: String): List<Int> {
        if (manifestText.isBlank()) return emptyList()
        val resRegex = Regex("""RESOLUTION\s*=\s*(\d{2,5})\s*[x×]\s*(\d{2,5})""", RegexOption.IGNORE_CASE)
        val heights = mutableListOf<Int>()
        for (match in resRegex.findAll(manifestText)) {
            val w = match.groupValues.getOrNull(1)?.toIntOrNull() ?: 0
            val h = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
            val normalized = normalizeResolutionHeight(widthPx = w, heightPx = h)
            if (normalized >= 144) {
                heights.add(normalized)
            }
        }
        return heights.distinct().sortedDescending()
    }

    fun formatQualityHeightLabel(heightPx: Int): String = when {
        heightPx >= 4000 -> "4320p (8K فائقة جداً)"
        heightPx >= 2160 -> "2160p (4K فائقة الدقة)"
        heightPx >= 1440 -> "1440p (2K عالية جداً)"
        heightPx >= 1080 -> "1080p (Full HD)"
        heightPx >= 720 -> "720p (HD)"
        heightPx >= 480 -> "480p (قياسية)"
        heightPx >= 360 -> "360p (عادية)"
        heightPx >= 240 -> "240p (منخفضة)"
        heightPx >= 144 -> "144p (توفير البيانات)"
        heightPx > 0 -> "${heightPx}p"
        else -> "تلقائي"
    }

    fun formatShortQualityBadge(heightPx: Int): String = when {
        heightPx >= 4000 -> "8K"
        heightPx >= 2160 -> "4K"
        heightPx >= 1440 -> "2K"
        heightPx > 0 -> "${heightPx}p"
        else -> "تلقائي"
    }

    private fun probeStreamWithDetails(
        candidateUrl: String,
        headers: Map<String, String> = emptyMap()
    ): ProbeResult {
        if (!isDirectMediaUri(candidateUrl)) return ProbeResult(ProbeOutcome.REJECTED_HTTP)
        val lower = candidateUrl.lowercase()
        if (lower.startsWith("content://") || lower.startsWith("file://")) return ProbeResult(ProbeOutcome.OK)

        fun applyHeaders(builder: Request.Builder) {
            if (headers.isNotEmpty()) {
                headers.forEach { (k, v) -> builder.header(k, v) }
            } else {
                builder.header("User-Agent", ANDROID_CHROME_UA)
            }
        }

        // Single fast probe: GET without Range for HLS playlists, &range=0-1023 for googlevideo.com,
        // and HTTP Range: bytes=0-1023 for other binary media servers
        return try {
            val isHls = isHlsStreamUrl(candidateUrl)
            val isGoogleVideo = !isHls && runCatching {
                val host = java.net.URI(candidateUrl.trim()).host?.lowercase()
                host == "googlevideo.com" || (host != null && host.endsWith(".googlevideo.com"))
            }.getOrDefault(false)
            val probeUrl = if (isGoogleVideo) {
                val stripped = candidateUrl
                    .replace(Regex("""([?&])range=[^&]*&"""), "$1")
                    .replace(Regex("""[?&]range=[^&]*$"""), "")
                val sep = if (stripped.contains("?")) "&" else "?"
                "${stripped}${sep}range=0-1023"
            } else {
                candidateUrl
            }
            val probeReq = Request.Builder()
                .url(probeUrl)
                .get()
                .apply {
                    if (!isHls && !isGoogleVideo) {
                        header("Range", "bytes=0-1023")
                    }
                    applyHeaders(this)
                }
                .build()
            probeClient.newCall(probeReq).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) {
                    if (!isHls && (resp.code == 405 || resp.code == 416)) {
                        val headReq = Request.Builder()
                            .url(candidateUrl)
                            .head()
                            .apply { applyHeaders(this) }
                            .build()
                        val headOk = runCatching {
                            probeClient.newCall(headReq).execute().use { headResp ->
                                val hCt = headResp.header("Content-Type")?.lowercase().orEmpty()
                                (headResp.isSuccessful || headResp.code == 206) &&
                                    !hCt.contains("text/html") && !hCt.contains("application/xhtml")
                            }
                        }.getOrDefault(false)
                        if (headOk) return ProbeResult(ProbeOutcome.OK)
                    }
                    val outcome = if (resp.code in 400..499) ProbeOutcome.REJECTED_HTTP else ProbeOutcome.NETWORK_ERROR
                    return ProbeResult(outcome)
                }
                val ct = resp.header("Content-Type")?.lowercase().orEmpty()
                if (ct.contains("text/html") || ct.contains("application/xhtml")) {
                    return ProbeResult(ProbeOutcome.REJECTED_HTTP)
                }
                var hlsHeights = emptyList<Int>()
                var hlsVariantToProbe: String? = null
                if (isHls) {
                    val sample = runCatching { resp.peekBody(131_072).string() }.getOrDefault("")
                    if (sample.isNotBlank() && !sample.contains("#EXTM3U", ignoreCase = true) && sample.contains("<html", ignoreCase = true)) {
                        return ProbeResult(ProbeOutcome.REJECTED_HTTP)
                    }
                    hlsHeights = parseHlsMasterHeights(sample)
                    if (sample.contains("#EXT-X-STREAM-INF", ignoreCase = true) &&
                        !lower.contains("127.0.0.1") && !lower.contains("localhost")
                    ) {
                        val lines = sample.lineSequence().map { it.trim() }.toList()
                        for (idx in lines.indices) {
                            if (lines[idx].startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                                val nextUri = lines.drop(idx + 1).firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                                if (!nextUri.isNullOrBlank()) {
                                    hlsVariantToProbe = resolveRelativeUrl(candidateUrl, nextUri)
                                    break
                                }
                            }
                        }
                    }
                }
                if (!hlsVariantToProbe.isNullOrBlank()) {
                    val variantOutcome = probeHlsVariantAndFirstSegment(
                        variantUrl = hlsVariantToProbe,
                        isGoogleVideo = lower.contains("googlevideo.com") || lower.contains("youtube.com"),
                        headers = headers
                    )
                    if (variantOutcome != ProbeOutcome.OK) {
                        return ProbeResult(variantOutcome)
                    }
                }
                ProbeResult(ProbeOutcome.OK, hlsHeights = hlsHeights)
            }
        } catch (_: Exception) {
            ProbeResult(ProbeOutcome.NETWORK_ERROR)
        }
    }

    private fun probeHlsVariantAndFirstSegment(
        variantUrl: String,
        isGoogleVideo: Boolean,
        headers: Map<String, String>
    ): ProbeOutcome {
        return try {
            val varReq = Request.Builder()
                .url(variantUrl)
                .get()
                .apply {
                    if (headers.isNotEmpty()) {
                        headers.forEach { (k, v) -> header(k, v) }
                    } else {
                        header("User-Agent", ANDROID_CHROME_UA)
                    }
                }
                .build()
            probeClient.newCall(varReq).execute().use { varResp ->
                if (!varResp.isSuccessful && varResp.code != 206) {
                    return if (varResp.code in 400..499) ProbeOutcome.REJECTED_HTTP else ProbeOutcome.NETWORK_ERROR
                }
                val ct = varResp.header("Content-Type")?.lowercase().orEmpty()
                if (ct.contains("text/html") || ct.contains("application/xhtml")) {
                    return ProbeOutcome.REJECTED_HTTP
                }
                val varBody = runCatching { varResp.peekBody(16_384).string() }.getOrDefault("")
                if (varBody.contains("<html", ignoreCase = true) && !varBody.contains("#EXTM3U", ignoreCase = true)) {
                    return ProbeOutcome.REJECTED_HTTP
                }
                // If master & variant HLS playlists both returned HTTP 200 with valid #EXTINF segments,
                // accept immediately! Sending an extra Range: bytes=0-511 header to YouTube HLS segment URLs
                // (which already embed byte/sequence ranges in their path) triggers false HTTP 403/400 rejections.
                if (varBody.contains("#EXTINF", ignoreCase = true) ||
                    varBody.contains("#EXT-X-MAP", ignoreCase = true) ||
                    !isGoogleVideo
                ) {
                    return ProbeOutcome.OK
                }
                val firstSegLine = varBody.lineSequence()
                    .map { it.trim() }
                    .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                val segUrl = firstSegLine?.let { resolveRelativeUrl(variantUrl, it) }
                    ?: return ProbeOutcome.OK
                val segHead = Request.Builder()
                    .url(segUrl)
                    .head()
                    .apply {
                        if (headers.isNotEmpty()) {
                            headers.forEach { (k, v) -> header(k, v) }
                        } else {
                            header("User-Agent", ANDROID_CHROME_UA)
                        }
                    }
                    .build()
                probeClient.newCall(segHead).execute().use { segResp ->
                    when {
                        segResp.isSuccessful || segResp.code == 206 || segResp.code == 405 -> ProbeOutcome.OK
                        segResp.code in 400..499 -> ProbeOutcome.REJECTED_HTTP
                        else -> ProbeOutcome.NETWORK_ERROR
                    }
                }
            }
        } catch (_: Exception) {
            ProbeOutcome.NETWORK_ERROR
        }
    }

    private fun probeDirectPlayableStream(
        candidateUrl: String,
        headers: Map<String, String> = emptyMap()
    ): ProbeOutcome = probeStreamWithDetails(candidateUrl, headers).outcome

    fun verifyDirectPlayableStream(
        candidateUrl: String,
        headers: Map<String, String> = emptyMap()
    ): Boolean = probeDirectPlayableStream(candidateUrl, headers) == ProbeOutcome.OK

    private data class VerifiedCandidatePick(
        val candidate: StreamFormatCandidate,
        val isHls: Boolean,
        val hlsHeights: List<Int> = emptyList()
    )

    private fun pickFirstVerifiedCandidate(
        candidates: List<Pair<StreamFormatCandidate?, Boolean>>,
        headers: Map<String, String>,
        verifyNetworkStream: Boolean,
        maxConsecutiveRejections: Int = 2,
        onNetworkTimeoutCandidate: ((StreamFormatCandidate, Boolean) -> Unit)? = null
    ): VerifiedCandidatePick? {
        var rejectedCount = 0
        for ((candidate, isHls) in candidates) {
            if (candidate == null || !isDirectMediaUri(candidate.url)) continue
            if (isStreamUrlExpired(candidate.url) || isStreamUrlFailed(candidate.url)) continue
            if (!verifyNetworkStream) {
                return VerifiedCandidatePick(candidate, isHls)
            }
            val probe = probeStreamWithDetails(candidate.url, headers)
            when (probe.outcome) {
                ProbeOutcome.OK -> return VerifiedCandidatePick(candidate, isHls, probe.hlsHeights)
                ProbeOutcome.REJECTED_HTTP -> {
                    rejectedCount++
                    if (rejectedCount >= maxConsecutiveRejections) {
                        return null
                    }
                }
                ProbeOutcome.NETWORK_ERROR -> {
                    // Only network timeouts (never HTTP 403/404 rejections) are eligible as slow-network fallback
                    onNetworkTimeoutCandidate?.invoke(candidate, isHls)
                }
            }
        }
        return null
    }

    @Volatile
    private var cachedDeviceVideoDecoderMimes: Set<String>? = null

    @Volatile
    private var cachedDeviceHardwareVideoDecoderMimes: Set<String>? = null

    @Volatile
    internal var testHardwareVideoDecoderMimesOverride: Set<String>? = null

    private fun isLikelySoftwareDecoderInfo(info: android.media.MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (info.isSoftwareOnly || !info.isHardwareAccelerated) return true
        }
        val lowerName = info.name.lowercase()
        return lowerName.startsWith("omx.google.") ||
            lowerName.startsWith("c2.android.") ||
            lowerName.startsWith("c2.google.") ||
            lowerName.contains(".sw.") ||
            lowerName.contains("software")
    }

    private fun getDeviceSupportedVideoDecoderMimes(): Set<String> {
        cachedDeviceVideoDecoderMimes?.let { return it }
        val discovered = runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            buildSet {
                list.codecInfos.forEach { info ->
                    if (!info.isEncoder) {
                        info.supportedTypes.forEach { type ->
                            if (type.startsWith("video/", ignoreCase = true)) {
                                add(type.lowercase())
                            }
                        }
                    }
                }
            }
        }.getOrDefault(emptySet())
        cachedDeviceVideoDecoderMimes = discovered
        return discovered
    }

    internal fun getDeviceHardwareVideoDecoderMimes(): Set<String> {
        testHardwareVideoDecoderMimesOverride?.let { return it }
        cachedDeviceHardwareVideoDecoderMimes?.let { return it }
        val discovered = runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            buildSet {
                list.codecInfos.forEach { info ->
                    if (!info.isEncoder && !isLikelySoftwareDecoderInfo(info)) {
                        info.supportedTypes.forEach { type ->
                            if (type.startsWith("video/", ignoreCase = true)) {
                                add(type.lowercase())
                            }
                        }
                    }
                }
            }
        }.getOrDefault(emptySet())
        cachedDeviceHardwareVideoDecoderMimes = discovered
        return discovered
    }

    internal fun hasHardwareVideoDecoderFor(codecHint: String, mimeType: String): Boolean? {
        val hwMimes = getDeviceHardwareVideoDecoderMimes()
        if (hwMimes.isEmpty()) {
            // If the device exposes software decoders but zero hardware video decoders (e.g. cloud emulators),
            // report false rather than null so the ranker avoids heavy VP9/AV1 1080p60 streams.
            return if (getDeviceSupportedVideoDecoderMimes().isNotEmpty()) false else null
        }
        val hint = codecHint.lowercase()
        val mime = mimeType.lowercase()
        return when {
            hint.contains("av01") -> hwMimes.contains("video/av01")
            hint.contains("vp9") || hint.contains("vp09") -> hwMimes.contains("video/x-vnd.on2.vp9")
            hint.contains("vp8") -> hwMimes.contains("video/x-vnd.on2.vp8")
            hint.contains("hev1") || hint.contains("hvc1") -> hwMimes.contains("video/hevc")
            hint.contains("avc1") || hint.contains("avc3") -> hwMimes.contains("video/avc")
            mime.contains("webm") -> hwMimes.contains("video/x-vnd.on2.vp9") || hwMimes.contains("video/x-vnd.on2.vp8")
            mime.contains("mp4") -> hwMimes.contains("video/avc")
            else -> null
        }
    }

    internal fun isHdrVideoCodec(codecHint: String): Boolean {
        val lower = codecHint.lowercase()
        return lower.contains("vp09.02") ||
            lower.contains("vp09.03") ||
            lower.contains("hev1.2") ||
            lower.contains("hvc1.2") ||
            Regex("""av01\.\d+\.\d+[mh]\.10""").containsMatchIn(lower)
    }

    internal fun isVideoCodecPlayableOnDevice(codecHint: String, mimeType: String): Boolean {
        val supportedMimes = getDeviceSupportedVideoDecoderMimes()
        if (supportedMimes.isEmpty()) return true // JVM unit test environment or unavailable codec list
        val hint = codecHint.lowercase()
        val mime = mimeType.lowercase()
        return when {
            hint.contains("av01") -> supportedMimes.contains("video/av01")
            hint.contains("vp9") || hint.contains("vp09") -> supportedMimes.contains("video/x-vnd.on2.vp9")
            hint.contains("vp8") -> supportedMimes.contains("video/x-vnd.on2.vp8")
            hint.contains("hev1") || hint.contains("hvc1") -> supportedMimes.contains("video/hevc")
            hint.contains("avc1") || hint.contains("avc3") -> supportedMimes.contains("video/avc")
            mime.contains("webm") -> supportedMimes.contains("video/x-vnd.on2.vp9") || supportedMimes.contains("video/x-vnd.on2.vp8")
            else -> true
        }
    }

    internal fun isMp4AudioCandidate(candidate: StreamFormatCandidate): Boolean {
        val mime = candidate.mimeType.lowercase()
        val hint = candidate.codecHint.lowercase()
        return mime.contains("mp4") || mime.contains("aac") || mime.contains("m4a") || hint.contains("mp4a")
    }

    internal fun isWebmAudioCandidate(candidate: StreamFormatCandidate): Boolean {
        val mime = candidate.mimeType.lowercase()
        val hint = candidate.codecHint.lowercase()
        return mime.contains("webm") || mime.contains("opus") || mime.contains("vorbis") ||
            hint.contains("opus") || hint.contains("vorbis")
    }

    internal fun isContainerCompatibleForMuxing(
        video: StreamFormatCandidate,
        audio: StreamFormatCandidate
    ): Boolean {
        val vMime = video.mimeType.lowercase()
        val vHint = video.codecHint.lowercase()
        val isAv1 = vHint.contains("av01")
        val isWebmVideo = vMime.contains("webm") || vHint.contains("vp9") || vHint.contains("vp09") || vHint.contains("vp8")
        val isMp4Video = !isWebmVideo && (vMime.contains("mp4") || vHint.contains("avc1") || vHint.contains("hvc1") || vHint.contains("hev1") || isAv1)
        return when {
            isMp4Video -> isMp4AudioCandidate(audio) && (!isAv1 || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            isWebmVideo -> !isAv1 && isWebmAudioCandidate(audio)
            else -> false
        }
    }

    internal fun codecCompatWeight(candidate: StreamFormatCandidate): Int {
        val hint = candidate.codecHint.lowercase()
        val mime = candidate.mimeType.lowercase()
        if (!isVideoCodecPlayableOnDevice(hint, mime)) return 0
        val isHdr = isHdrVideoCodec(hint)
        val hasHardware = hasHardwareVideoDecoderFor(hint, mime)
        if (hasHardware == false) {
            return when {
                hint.contains("avc1") || hint.contains("avc3") -> 4
                hint.contains("av01") -> 1
                else -> 2
            }
        }
        return when {
            hint.contains("avc1") || hint.contains("avc3") -> 12
            (hint.contains("vp9") || hint.contains("vp09")) && !isHdr -> 10
            (hint.contains("hvc1") || hint.contains("hev1")) && !isHdr -> 9
            mime.contains("mp4") && !hint.contains("av01") && !isHdr -> 8
            mime.contains("webm") && !hint.contains("av01") && !isHdr -> 7
            hint.contains("av01") && !isHdr && hasHardware == true -> 7
            isHdr && !hint.contains("av01") -> 3
            hint.contains("av01") && !isHdr -> 2
            hint.contains("av01") -> 1
            else -> 4
        }
    }

    fun selectNearestAvailableHeight(
        availableHeights: List<Int>,
        targetHeightPx: Int
    ): Int? {
        val valid = availableHeights.filter { it >= 144 }.distinct()
        if (valid.isEmpty()) return null
        if (targetHeightPx <= 0) return valid.minOrNull()
        if (valid.contains(targetHeightPx)) return targetHeightPx
        return valid.minWithOrNull(
            compareBy<Int> { kotlin.math.abs(it - targetHeightPx) }
                .thenBy { if (it <= targetHeightPx) 0 else 1 }
                .thenByDescending { it }
        )
    }

    fun selectLowestAvailableHeight(availableHeights: List<Int>): Int? {
        return availableHeights.filter { it >= 144 }.minOrNull()
    }

    private fun isSoftwareOnlyHeavyCodec(candidate: StreamFormatCandidate): Boolean {
        return hasHardwareVideoDecoderFor(candidate.codecHint, candidate.mimeType) == false
    }

    private fun rankVideoCandidatesForQuality(
        candidates: List<StreamFormatCandidate>,
        maxHeightPx: Int,
        startFromLowest: Boolean = false,
        alwaysPreferHighestFps: Boolean = false
    ): List<StreamFormatCandidate> {
        if (candidates.isEmpty()) return emptyList()
        val rated = candidates.filter { it.heightPx > 0 }
        val unrated = candidates.filter { it.heightPx <= 0 }
        if (alwaysPreferHighestFps) {
            // For downloads: NEVER apply Lite-Mode playback FPS caps! Always pick exact requested height + HIGHEST available FPS!
            val rankedDownload = rated.sortedWith(
                compareBy<StreamFormatCandidate> { kotlin.math.abs(it.heightPx - maxHeightPx) }
                    .thenBy { if (it.heightPx <= maxHeightPx) 0 else 1 }
                    .thenByDescending { it.fps }
                    .thenBy { if (isHdrVideoCodec(it.codecHint)) 1 else 0 }
                    .thenByDescending { codecCompatWeight(it) }
                    .thenByDescending { it.bitrateBps }
            )
            return rankedDownload + unrated
        }
        val effectiveMaxFps = com.example.data.cache.DevicePerformanceProfile.resolveEffectiveMaxVideoFps()
        val preferHighFps = com.example.data.cache.DevicePerformanceProfile.shouldPreferHighFpsStreams()
        fun fpsPenalty(candidate: StreamFormatCandidate): Int {
            val f = candidate.fps
            if (f <= 0) return 0
            return if (effectiveMaxFps > 0 && f > effectiveMaxFps + 5) 1 else 0
        }
        fun fpsPreferenceScore(candidate: StreamFormatCandidate): Int {
            val f = candidate.fps
            if (f <= 0) return 0
            return when {
                effectiveMaxFps > 0 && f > effectiveMaxFps + 5 -> 0
                effectiveMaxFps <= 30 -> if (f <= 35) 35 else 0
                preferHighFps -> f
                else -> 1
            }
        }
        val rankedRated = if (startFromLowest) {
            // Auto-by-network mode: prefer hardware-decoded streams, respect FPS cap, then lowest playable resolution for instant startup
            rated.sortedWith(
                compareBy<StreamFormatCandidate> { if (codecCompatWeight(it) > 0) 0 else 1 }
                    .thenBy { if (isSoftwareOnlyHeavyCodec(it)) 1 else 0 }
                    .thenBy { fpsPenalty(it) }
                    .thenBy { it.heightPx }
                    .thenByDescending { codecCompatWeight(it) }
                    .thenByDescending { fpsPreferenceScore(it) }
                    .thenBy { it.bitrateBps.takeIf { bps -> bps > 0L } ?: Long.MAX_VALUE }
            )
        } else {
            // Fixed quality target: hardware-decoded codecs first, respect FPS cap, exact height match first, H.264 > HW VP9 > HW HEVC > HW AV1
            rated.sortedWith(
                compareBy<StreamFormatCandidate> { if (codecCompatWeight(it) > 0) 0 else 1 }
                    .thenBy { if (isSoftwareOnlyHeavyCodec(it)) 1 else 0 }
                    .thenBy { fpsPenalty(it) }
                    .thenBy { kotlin.math.abs(it.heightPx - maxHeightPx) }
                    .thenBy { if (it.heightPx <= maxHeightPx) 0 else 1 }
                    .thenByDescending { codecCompatWeight(it) }
                    .thenByDescending { fpsPreferenceScore(it) }
                    .thenByDescending { it.bitrateBps }
            )
        }
        return rankedRated + unrated
    }

    fun selectBestVideoCandidate(
        candidates: List<StreamFormatCandidate>,
        maxHeightPx: Int,
        startFromLowest: Boolean = false
    ): StreamFormatCandidate? {
        return rankVideoCandidatesForQuality(candidates, maxHeightPx, startFromLowest).firstOrNull()
    }

    fun selectBestAudioCandidate(
        candidates: List<StreamFormatCandidate>,
        preferHighBitrate: Boolean,
        audioQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH
    ): StreamFormatCandidate? {
        if (candidates.isEmpty()) return null
        val mp4Audio = candidates.filter { it.mimeType.contains("mp4", ignoreCase = true) || it.mimeType.contains("mpeg", ignoreCase = true) }
        val pool = mp4Audio.ifEmpty { candidates }
        if (!preferHighBitrate || audioQuality == AudioDownloadQuality.LOW) {
            return pool.sortedBy { it.bitrateBps }.firstOrNull()
        }
        return when (audioQuality) {
            AudioDownloadQuality.HIGH -> pool.maxByOrNull { it.bitrateBps }
            AudioDownloadQuality.MEDIUM -> {
                val targetBps = 128_000L
                val underCap = pool.filter { it.bitrateBps in 1L..160_000L }
                if (underCap.isNotEmpty()) {
                    underCap.maxByOrNull { it.bitrateBps }
                } else {
                    pool.minByOrNull { kotlin.math.abs(it.bitrateBps - targetBps) }
                }
            }
            AudioDownloadQuality.LOW -> pool.sortedBy { it.bitrateBps }.firstOrNull()
        }
    }

    fun extractYouTubeId(url: String): String {
        val raw = url
            .replace("\\u0026", "&")
            .replace("\\/", "/")
            .replace("&amp;", "&")
            .trim()
        if (raw.isBlank()) return ""
        // Bare 11-character YouTube ID
        if (Regex("""^[A-Za-z0-9_-]{11}$""").matches(raw)) return raw

        val trimmed = LinkValidator.unwrapRedirectWrapperUrl(raw).trim()
        val decoded = runCatching { java.net.URLDecoder.decode(trimmed, "UTF-8") }.getOrDefault(trimmed)

        val pathRegex = Regex(
            """(?:youtu\.be/|youtube(?:-nocookie)?\.com/(?:shorts|live|embed|v)/)([A-Za-z0-9_-]{6,15})""",
            RegexOption.IGNORE_CASE
        )
        pathRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        pathRegex.find(decoded)?.groupValues?.getOrNull(1)?.let { return it }

        val watchRegex = Regex("""[?&]v=([A-Za-z0-9_-]{6,15})""", RegexOption.IGNORE_CASE)
        if (trimmed.contains("youtube.com", ignoreCase = true) ||
            trimmed.contains("youtu.be", ignoreCase = true) ||
            trimmed.contains("youtube-nocookie.com", ignoreCase = true) ||
            decoded.contains("youtube.com", ignoreCase = true)
        ) {
            watchRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
            watchRegex.find(decoded)?.groupValues?.getOrNull(1)?.let { return it }
        }
        return ""
    }

    fun buildSilentYouTubeEmbedUrl(videoId: String): String {
        val cleanId = videoId.trim()
        return "https://www.youtube-nocookie.com/embed/$cleanId" +
            "?autoplay=1&playsinline=1&controls=0&modestbranding=1&rel=0&iv_load_policy=3&fs=0&disablekb=1&cc_load_policy=0"
    }

    /**
     * Canonical mobile YouTube watch link (`https://m.youtube.com/watch?v=...`) that plays directly
     * without triggering YouTube /embed/ Error 150/153 restrictions on music videos.
     */
    fun buildMobileYouTubeWatchUrl(videoId: String): String {
        val cleanId = videoId.trim()
        return "https://m.youtube.com/watch?v=$cleanId"
    }

    private suspend fun executeCancellableString(req: Request): String? =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(req)
            cont.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { resp ->
                        val body = if (resp.isSuccessful) runCatching { resp.body?.string() }.getOrNull() else null
                        if (cont.isActive) cont.resume(body)
                    }
                }
            })
        }

    private suspend fun <T> raceFirstNonNull(
        tasks: List<suspend () -> T?>
    ): T? = coroutineScope {
        if (tasks.isEmpty()) return@coroutineScope null
        val winner = CompletableDeferred<T?>()
        val remaining = AtomicInteger(tasks.size)
        val jobs = tasks.map { block ->
            launch(Dispatchers.IO) {
                val res = runCatching { block() }.getOrNull()
                if (res != null) {
                    winner.complete(res)
                } else if (remaining.decrementAndGet() == 0) {
                    winner.complete(null)
                }
            }
        }
        val picked = winner.await()
        jobs.forEach { job ->
            if (job.isActive) job.cancel()
        }
        picked
    }

    /**
     * Staggered Hedged Racing ("The Tail at Scale"):
     * Immediately launches the top [initialParallelism] fastest EWMA-ranked clients, then fires
     * backup hedge waves of [hedgeBatchSize] every [hedgeDelayMs] ONLY if no winner has completed
     * (or immediately when all currently active attempts fail). Cancels every losing request the
     * instant a winner arrives, cutting tail latency and network/CPU contention dramatically.
     */
    internal suspend fun <T> raceHedgedFirstNonNull(
        tasks: List<suspend () -> T?>,
        initialParallelism: Int = 2,
        hedgeBatchSize: Int = 2,
        hedgeDelayMs: Long = 220L
    ): T? = coroutineScope {
        if (tasks.isEmpty()) return@coroutineScope null
        if (tasks.size <= initialParallelism) return@coroutineScope raceFirstNonNull(tasks)

        val winner = CompletableDeferred<T?>()
        val remainingTotal = AtomicInteger(tasks.size)
        val activeInFlight = AtomicInteger(0)
        val wakeNextWave = Channel<Unit>(Channel.CONFLATED)
        val launchedJobs = CopyOnWriteArrayList<Job>()

        fun launchTask(block: suspend () -> T?) {
            activeInFlight.incrementAndGet()
            val job = launch(Dispatchers.IO) {
                try {
                    val res = runCatching { block() }.getOrNull()
                    if (res != null) {
                        winner.complete(res)
                    } else if (remainingTotal.decrementAndGet() == 0) {
                        winner.complete(null)
                    }
                } finally {
                    if (activeInFlight.decrementAndGet() == 0 && winner.isActive) {
                        wakeNextWave.trySend(Unit)
                    }
                }
            }
            launchedJobs.add(job)
        }

        val schedulerJob = launch(Dispatchers.IO) {
            var nextIdx = 0
            val firstCount = initialParallelism.coerceIn(1, tasks.size)
            while (nextIdx < firstCount && winner.isActive) {
                launchTask(tasks[nextIdx++])
            }
            while (nextIdx < tasks.size && winner.isActive) {
                withTimeoutOrNull(hedgeDelayMs) {
                    wakeNextWave.receive()
                }
                if (!winner.isActive) break
                val batchEnd = (nextIdx + hedgeBatchSize.coerceAtLeast(1)).coerceAtMost(tasks.size)
                while (nextIdx < batchEnd && winner.isActive) {
                    launchTask(tasks[nextIdx++])
                }
            }
        }

        val picked = winner.await()
        schedulerJob.cancel()
        wakeNextWave.close()
        launchedJobs.forEach { job ->
            if (job.isActive) job.cancel()
        }
        picked
    }

    internal fun parseAndPickYouTubeStreamingData(
        videoId: String,
        originalPageUrl: String,
        streamingData: JSONObject,
        preferredQuality: PreferredQuality,
        targetHeightPx: Int? = null,
        preferHls: Boolean = false,
        verifyNetworkStream: Boolean = false,
        requireVideoTrack: Boolean = true,
        audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
        headers: Map<String, String> = emptyMap(),
        preferProgressiveSafe: Boolean = false,
        downloadMode: DownloadTargetMode = DownloadTargetMode.NONE
    ): ResolvedStreamResult? {
        return pickFromYouTubeStreamingData(
            videoId = videoId,
            originalPageUrl = originalPageUrl,
            isShortHint = originalPageUrl.contains("/shorts/", ignoreCase = true),
            streamingData = streamingData,
            headers = headers,
            title = null,
            author = null,
            durationSec = 0,
            clientTag = "test_direct",
            preferredQuality = preferredQuality,
            targetHeightPx = targetHeightPx,
            preferHls = preferHls,
            verifyNetworkStream = verifyNetworkStream,
            requireVideoTrack = requireVideoTrack,
            audioDownloadQuality = audioDownloadQuality,
            preferProgressiveSafe = preferProgressiveSafe,
            downloadMode = downloadMode
        )
    }

    internal fun pickFromYouTubeStreamingData(
        videoId: String,
        originalPageUrl: String,
        isShortHint: Boolean,
        streamingData: JSONObject,
        headers: Map<String, String>,
        title: String?,
        author: String?,
        durationSec: Int,
        clientTag: String,
        preferredQuality: PreferredQuality,
        targetHeightPx: Int?,
        preferHls: Boolean,
        verifyNetworkStream: Boolean,
        requireVideoTrack: Boolean,
        audioDownloadQuality: AudioDownloadQuality,
        onUnverifiedFallback: ((ResolvedStreamResult, Boolean) -> Unit)? = null,
        preferProgressiveSafe: Boolean = false,
        downloadMode: DownloadTargetMode = DownloadTargetMode.NONE
    ): ResolvedStreamResult? {
        val progressiveCandidates = extractCandidatesFromArray(
            arr = streamingData.optJSONArray("formats"),
            audioOnly = false
        )
        val audioCandidates = extractCandidatesFromArray(
            arr = streamingData.optJSONArray("adaptiveFormats"),
            audioOnly = true
        )
        val adaptiveVideoCandidates = extractCandidatesFromArray(
            arr = streamingData.optJSONArray("adaptiveFormats"),
            audioOnly = false
        )
        val hlsUrl = if (downloadMode == DownloadTargetMode.NONE) {
            streamingData.optString("hlsManifestUrl").takeIf { it.startsWith("http") }
                ?.let {
                    StreamFormatCandidate(
                        url = it,
                        heightPx = targetHeightPx ?: preferredQuality.maxHeightPx,
                        mimeType = "application/x-mpegurl"
                    )
                }
        } else {
            null
        }
        return selectPlayableFromCandidatePools(
            videoId = videoId,
            originalPageUrl = originalPageUrl,
            isShortHint = isShortHint,
            progressiveCandidates = progressiveCandidates,
            adaptiveVideoCandidates = adaptiveVideoCandidates,
            audioCandidates = audioCandidates,
            hlsUrl = hlsUrl,
            cachedHlsHeights = emptyList(),
            headers = headers,
            title = title,
            author = author,
            handle = null,
            thumb = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            durationSec = durationSec,
            clientTag = clientTag,
            preferredQuality = preferredQuality,
            targetHeightPx = targetHeightPx,
            preferHls = preferHls && downloadMode == DownloadTargetMode.NONE,
            verifyNetworkStream = verifyNetworkStream,
            requireVideoTrack = requireVideoTrack,
            audioDownloadQuality = audioDownloadQuality,
            onUnverifiedFallback = onUnverifiedFallback,
            preferProgressiveSafe = preferProgressiveSafe,
            downloadMode = downloadMode
        )
    }

    private fun selectPlayableFromCandidatePools(
        videoId: String,
        originalPageUrl: String,
        isShortHint: Boolean,
        progressiveCandidates: List<StreamFormatCandidate>,
        adaptiveVideoCandidates: List<StreamFormatCandidate>,
        audioCandidates: List<StreamFormatCandidate>,
        hlsUrl: StreamFormatCandidate?,
        cachedHlsHeights: List<Int>,
        headers: Map<String, String>,
        title: String?,
        author: String?,
        handle: String?,
        thumb: String,
        durationSec: Int,
        clientTag: String,
        preferredQuality: PreferredQuality,
        targetHeightPx: Int?,
        preferHls: Boolean,
        verifyNetworkStream: Boolean,
        requireVideoTrack: Boolean,
        audioDownloadQuality: AudioDownloadQuality,
        onUnverifiedFallback: ((ResolvedStreamResult, Boolean) -> Unit)? = null,
        preferProgressiveSafe: Boolean = false,
        downloadMode: DownloadTargetMode = DownloadTargetMode.NONE
    ): ResolvedStreamResult? {
        val silentFallback = buildMobileYouTubeWatchUrl(videoId)
        val snifferWatchUrl = buildPageSnifferUrl(originalPageUrl, videoId) ?: silentFallback
        val isAutoStartFromLowest = preferredQuality == PreferredQuality.AUTO &&
            targetHeightPx == null &&
            downloadMode == DownloadTargetMode.NONE
        val playableProgressive = progressiveCandidates
            .filter { isVideoCodecPlayableOnDevice(it.codecHint, it.mimeType) }
            .ifEmpty { progressiveCandidates }
        val playableAdaptive = adaptiveVideoCandidates
            .filter { isVideoCodecPlayableOnDevice(it.codecHint, it.mimeType) }
            .ifEmpty { adaptiveVideoCandidates }
        val adaptivePlayableHeights = if (audioCandidates.isNotEmpty()) {
            playableAdaptive.map { it.heightPx }
        } else {
            emptyList()
        }
        val knownFormatHeights = (playableProgressive.map { it.heightPx } + adaptivePlayableHeights + cachedHlsHeights)
            .filter { it >= 144 }
            .distinct()
            .sortedDescending()
        val desiredHeightPx = if (isAutoStartFromLowest) {
            selectLowestAvailableHeight(knownFormatHeights) ?: 144
        } else {
            targetHeightPx?.takeIf { it > 0 } ?: preferredQuality.maxHeightPx
        }

        val isVideoDownload = downloadMode == DownloadTargetMode.VIDEO_MUXED
        val rankedProgressive = rankVideoCandidatesForQuality(
            candidates = playableProgressive,
            maxHeightPx = desiredHeightPx,
            startFromLowest = isAutoStartFromLowest,
            alwaysPreferHighestFps = isVideoDownload
        )
        val rankedAdaptiveVideo = rankVideoCandidatesForQuality(
            candidates = playableAdaptive,
            maxHeightPx = desiredHeightPx,
            startFromLowest = isAutoStartFromLowest,
            alwaysPreferHighestFps = isVideoDownload
        )
        val chosenVideo = rankedProgressive.firstOrNull()
        val chosenAudio = selectBestAudioCandidate(
            candidates = audioCandidates,
            preferHighBitrate = desiredHeightPx >= 480 && preferredQuality != PreferredQuality.DATA_SAVER,
            audioQuality = audioDownloadQuality
        )

        val isOfficial = RahmaCatalog.isOfficialRahmaChannelName(author.orEmpty(), handle.orEmpty())
        val resolvedChannel = if (isOfficial) RahmaCatalog.OFFICIAL_CHANNEL_AR_NAME else author
        val resolvedHandle = if (isOfficial) RahmaCatalog.OFFICIAL_CHANNEL_HANDLE else handle

        fun buildResult(
            pickedCandidate: StreamFormatCandidate,
            isHls: Boolean,
            pairedAudioUrl: String? = null,
            probedHlsHeights: List<Int> = emptyList(),
            downloadFallbackVideo: StreamFormatCandidate? = chosenVideo
        ): ResolvedStreamResult {
            val mergedHeights = (knownFormatHeights + probedHlsHeights)
                .filter { it >= 144 }
                .distinct()
                .sortedDescending()
            val effectiveActualHeight = if (isHls) {
                val pool = mergedHeights.ifEmpty { cachedHlsHeights }
                if (isAutoStartFromLowest) {
                    selectLowestAvailableHeight(pool)
                        ?: pickedCandidate.heightPx.takeIf { it >= 144 }
                        ?: desiredHeightPx
                } else {
                    selectNearestAvailableHeight(pool, desiredHeightPx)
                        ?: pickedCandidate.heightPx.takeIf { it >= 144 }
                        ?: desiredHeightPx
                }
            } else {
                pickedCandidate.heightPx.takeIf { it >= 144 }
                    ?: normalizeResolutionHeight(pickedCandidate.widthPx, pickedCandidate.heightPx)
            }
            val finalHeights = if (mergedHeights.isNotEmpty()) {
                mergedHeights
            } else {
                listOfNotNull(effectiveActualHeight.takeIf { it >= 144 })
            }
            val qualityLabel = if (effectiveActualHeight > 0) "${effectiveActualHeight}p" else "HD"
            return ResolvedStreamResult(
                streamUrl = pickedCandidate.url,
                downloadVideoUrl = (downloadFallbackVideo?.url ?: pickedCandidate.url).takeIf { !isHls },
                downloadAudioUrl = chosenAudio?.url ?: downloadFallbackVideo?.url ?: pickedCandidate.url,
                videoMimeType = if (isHls) "application/x-mpegurl" else pickedCandidate.mimeType,
                audioMimeType = chosenAudio?.mimeType ?: "audio/mp4",
                selectedQualityLabel = qualityLabel,
                pageUrl = originalPageUrl,
                fallbackEmbedUrl = silentFallback,
                snifferUrl = snifferWatchUrl,
                requestHeaders = headers,
                title = title,
                thumbnailUrl = thumb,
                platformLabel = resolvedChannel ?: "يوتيوب",
                channelName = resolvedChannel,
                channelHandle = resolvedHandle,
                isShort = isShortHint,
                durationSeconds = durationSec,
                isDirectVerified = true,
                pairedAudioUrl = pairedAudioUrl,
                actualHeightPx = effectiveActualHeight,
                actualFps = pickedCandidate.fps.coerceAtLeast(0),
                availableQualityHeights = finalHeights,
                supportsAdaptiveSwitch = isHls && finalHeights.size > 1
            )
        }

        fun storeFormatCatalog(hlsHeights: List<Int>) {
            if (videoId.isBlank() || clientTag == "test_direct") return
            val now = System.currentTimeMillis()
            val catalogKey = videoId.lowercase()
            val existing = videoFormatCatalogCache[catalogKey]
            val existingValid = existing != null &&
                now < existing.expiresAtMs &&
                !isClientCoolingDown(videoId, existing.clientTag, now)
            val newDirectPlayableHeights = (playableProgressive.map { it.heightPx } + adaptivePlayableHeights + hlsHeights)
                .filter { it >= 144 }
                .distinct()
            val existingDirectPlayableHeights = if (existingValid && existing != null) {
                (existing.progressiveCandidates.map { it.heightPx } +
                    (if (existing.audioCandidates.isNotEmpty()) existing.adaptiveVideoCandidates.map { it.heightPx } else emptyList()) +
                    existing.hlsHeights)
                    .filter { it >= 144 }
                    .distinct()
            } else emptyList()
            val allHeights = (existingDirectPlayableHeights + knownFormatHeights + hlsHeights)
                .filter { it >= 144 }
                .distinct()
                .sortedDescending()
            // Preserve a richer unexpired catalog rather than overwriting it with a sparse 360p-only fallback response
            if (existingValid && existing != null &&
                existingDirectPlayableHeights.size > newDirectPlayableHeights.size &&
                existing.clientTag != clientTag
            ) {
                videoFormatCatalogCache[catalogKey] = existing.copy(
                    hlsHeights = (existing.hlsHeights + hlsHeights).filter { it >= 144 }.distinct().sortedDescending(),
                    availableHeights = allHeights
                )
                return
            }
            val sampleExpiryUrl = rankedAdaptiveVideo.firstOrNull()?.url
                ?: rankedProgressive.firstOrNull()?.url
                ?: hlsUrl?.url
                ?: return
            videoFormatCatalogCache[catalogKey] = CachedVideoFormatCatalog(
                videoId = videoId,
                progressiveCandidates = playableProgressive,
                adaptiveVideoCandidates = playableAdaptive,
                audioCandidates = audioCandidates,
                hlsUrl = hlsUrl,
                hlsHeights = (existing?.hlsHeights.orEmpty() + hlsHeights.ifEmpty { cachedHlsHeights })
                    .filter { it >= 144 }
                    .distinct()
                    .sortedDescending(),
                availableHeights = allHeights,
                headers = headers,
                title = title,
                author = author,
                handle = handle,
                durationSec = durationSec,
                clientTag = clientTag,
                preferHls = preferHls,
                expiresAtMs = extractStreamExpiryMs(sampleExpiryUrl, now)
            )
        }

        val bestProg = rankedProgressive.firstOrNull()
        val bestAdapt = rankedAdaptiveVideo.firstOrNull()
        val bestProgH = bestProg?.heightPx ?: 0
        val bestAdaptH = bestAdapt?.heightPx ?: 0

        // Check whether progressive already accurately satisfies desiredHeightPx (or lowest resolution in AUTO mode)
        val progIsExactOrBestAvailable = bestProg != null && bestProgH > 0 && if (isAutoStartFromLowest) {
            bestAdapt == null || bestAdaptH <= 0 || bestProgH <= bestAdaptH
        } else {
            bestProgH == desiredHeightPx ||
                bestAdapt == null ||
                bestAdaptH <= 0 ||
                kotlin.math.abs(bestProgH - desiredHeightPx) < kotlin.math.abs(bestAdaptH - desiredHeightPx) ||
                (kotlin.math.abs(bestProgH - desiredHeightPx) == kotlin.math.abs(bestAdaptH - desiredHeightPx) && bestProgH <= bestAdaptH)
        }

        fun tryAdaptivePairFirst(offerFallbackOnly: Boolean = false): ResolvedStreamResult? {
            if (rankedAdaptiveVideo.isEmpty() || audioCandidates.isEmpty()) return null
            val topAdaptive = rankedAdaptiveVideo.take(8)
            val topAudio = (listOfNotNull(chosenAudio) + audioCandidates.filter { it != chosenAudio }).take(4)
            if (offerFallbackOnly) return null
            var timedOutVideo: StreamFormatCandidate? = null
            val verifiedVideo = pickFirstVerifiedCandidate(
                candidates = topAdaptive.map { it to false },
                headers = headers,
                verifyNetworkStream = verifyNetworkStream,
                maxConsecutiveRejections = 4,
                onNetworkTimeoutCandidate = { cand, _ ->
                    if (timedOutVideo == null) timedOutVideo = cand
                }
            )?.candidate
            if (verifiedVideo == null) {
                val tv = timedOutVideo
                val a0 = topAudio.firstOrNull { isDirectMediaUri(it.url) && !isStreamUrlExpired(it.url) && !isStreamUrlFailed(it.url) }
                if (tv != null && a0 != null) {
                    recordStreamClientTag(tv.url, videoId, clientTag)
                    onUnverifiedFallback?.invoke(
                        buildResult(
                            pickedCandidate = tv,
                            isHls = false,
                            pairedAudioUrl = a0.url,
                            downloadFallbackVideo = tv
                        ).copy(
                            downloadAudioUrl = a0.url,
                            audioMimeType = a0.mimeType.ifBlank { "audio/mp4" }
                        ),
                        false
                    )
                }
                return null
            }
            var timedOutAudio: StreamFormatCandidate? = null
            val verifiedAudio = pickFirstVerifiedCandidate(
                candidates = topAudio.map { it to false },
                headers = headers,
                verifyNetworkStream = verifyNetworkStream,
                maxConsecutiveRejections = 4,
                onNetworkTimeoutCandidate = { cand, _ ->
                    if (timedOutAudio == null) timedOutAudio = cand
                }
            )?.candidate
            if (verifiedAudio == null) {
                val ta = timedOutAudio
                if (ta != null) {
                    recordStreamClientTag(verifiedVideo.url, videoId, clientTag)
                    onUnverifiedFallback?.invoke(
                        buildResult(
                            pickedCandidate = verifiedVideo,
                            isHls = false,
                            pairedAudioUrl = ta.url,
                            downloadFallbackVideo = verifiedVideo
                        ).copy(
                            downloadAudioUrl = ta.url,
                            audioMimeType = ta.mimeType.ifBlank { "audio/mp4" }
                        ),
                        false
                    )
                }
                return null
            }

            recordStreamClientTag(verifiedVideo.url, videoId, clientTag)
            storeFormatCatalog(emptyList())
            return buildResult(
                pickedCandidate = verifiedVideo,
                isHls = false,
                pairedAudioUrl = verifiedAudio.url,
                downloadFallbackVideo = verifiedVideo
            ).copy(
                downloadAudioUrl = verifiedAudio.url,
                audioMimeType = verifiedAudio.mimeType.ifBlank { "audio/mp4" }
            )
        }

        // Dedicated Download Audio-Only Mode: verify direct non-HLS audio (M4A/MP3/WebM) with progressive fallback
        if (downloadMode == DownloadTargetMode.AUDIO_ONLY) {
            val rankedAudio = buildList {
                chosenAudio?.let { add(it) }
                audioCandidates
                    .filter { it != chosenAudio }
                    .sortedWith(
                        compareByDescending<StreamFormatCandidate> {
                            it.mimeType.contains("mp4", ignoreCase = true) || it.mimeType.contains("mpeg", ignoreCase = true)
                        }.thenByDescending { it.bitrateBps }
                    )
                    .forEach { add(it) }
                // Fallback to muxed progressive MP4 only if no pure audio stream is verified
                rankedProgressive.take(2).forEach { add(it) }
            }
            pickFirstVerifiedCandidate(
                candidates = rankedAudio.take(6).map { it to false },
                headers = headers,
                verifyNetworkStream = verifyNetworkStream,
                maxConsecutiveRejections = 4,
                onNetworkTimeoutCandidate = { cand, _ ->
                    recordStreamClientTag(cand.url, videoId, clientTag)
                    onUnverifiedFallback?.invoke(
                        buildResult(
                            pickedCandidate = cand,
                            isHls = false,
                            downloadFallbackVideo = chosenVideo
                        ).copy(
                            downloadAudioUrl = cand.url,
                            audioMimeType = cand.mimeType.ifBlank { "audio/mp4" }
                        ),
                        true
                    )
                }
            )?.let { pick ->
                recordStreamClientTag(pick.candidate.url, videoId, clientTag)
                storeFormatCatalog(emptyList())
                return buildResult(
                    pickedCandidate = pick.candidate,
                    isHls = false,
                    downloadFallbackVideo = chosenVideo
                ).copy(
                    downloadAudioUrl = pick.candidate.url,
                    audioMimeType = pick.candidate.mimeType.ifBlank { "audio/mp4" }
                )
            }
            return null
        }

        // Dedicated Download Full-Video Mode: strictly non-HLS with MATCHED-CONTAINER pairing and
        // ALWAYS highest available FPS at the user's chosen resolution (NEVER silently downgraded):
        if (downloadMode == DownloadTargetMode.VIDEO_MUXED) {
            fun rankForDownloadHeight(pool: List<StreamFormatCandidate>): List<StreamFormatCandidate> {
                return pool.sortedWith(
                    compareBy<StreamFormatCandidate>(
                        { kotlin.math.abs(it.heightPx - desiredHeightPx) },
                        { if (it.heightPx <= desiredHeightPx) 0 else 1 },
                        { -it.fps },
                        { if (isHdrVideoCodec(it.codecHint)) 1 else 0 },
                        { -codecCompatWeight(it) },
                        { -it.bitrateBps }
                    )
                )
            }

            fun tryMatchedAdaptiveDownloadPair(
                videoPool: List<StreamFormatCandidate>,
                audioPool: List<StreamFormatCandidate>,
                preferUnverified: Boolean
            ): ResolvedStreamResult? {
                if (videoPool.isEmpty() || audioPool.isEmpty()) return null
                val fallbackAudio = audioPool.first()
                val vPick = pickFirstVerifiedCandidate(
                    candidates = videoPool.take(6).map { it to false },
                    headers = headers,
                    verifyNetworkStream = verifyNetworkStream,
                    maxConsecutiveRejections = 4,
                    onNetworkTimeoutCandidate = { safeVideo, _ ->
                        recordStreamClientTag(safeVideo.url, videoId, clientTag)
                        onUnverifiedFallback?.invoke(
                            buildResult(
                                pickedCandidate = safeVideo,
                                isHls = false,
                                pairedAudioUrl = fallbackAudio.url,
                                downloadFallbackVideo = safeVideo
                            ).copy(
                                downloadAudioUrl = fallbackAudio.url,
                                videoMimeType = safeVideo.mimeType.ifBlank { "video/mp4" },
                                audioMimeType = fallbackAudio.mimeType.ifBlank { "audio/mp4" }
                            ),
                            preferUnverified
                        )
                    }
                )?.candidate ?: return null
                val aPick = pickFirstVerifiedCandidate(
                    candidates = audioPool.take(4).map { it to false },
                    headers = headers,
                    verifyNetworkStream = verifyNetworkStream,
                    maxConsecutiveRejections = 4
                )?.candidate ?: return null
                recordStreamClientTag(vPick.url, videoId, clientTag)
                storeFormatCatalog(emptyList())
                return buildResult(
                    pickedCandidate = vPick,
                    isHls = false,
                    pairedAudioUrl = aPick.url,
                    downloadFallbackVideo = vPick
                ).copy(
                    downloadAudioUrl = aPick.url,
                    videoMimeType = vPick.mimeType.ifBlank { "video/mp4" },
                    audioMimeType = aPick.mimeType.ifBlank { "audio/mp4" }
                )
            }

            val mp4Audios = audioCandidates
                .filter { isMp4AudioCandidate(it) }
                .sortedByDescending { it.bitrateBps }
            val webmAudios = audioCandidates
                .filter { isWebmAudioCandidate(it) }
                .sortedByDescending { it.bitrateBps }

            val mp4NonAv1Videos = rankForDownloadHeight(
                rankedAdaptiveVideo.filter {
                    val mime = it.mimeType.lowercase()
                    val hint = it.codecHint.lowercase()
                    mime.contains("mp4") && !hint.contains("av01") && !mime.contains("webm")
                }
            )
            val webmNonAv1Videos = rankForDownloadHeight(
                rankedAdaptiveVideo.filter {
                    val mime = it.mimeType.lowercase()
                    val hint = it.codecHint.lowercase()
                    (mime.contains("webm") || hint.contains("vp9") || hint.contains("vp09") || hint.contains("vp8")) &&
                        !hint.contains("av01")
                }
            )
            val mp4Av1Videos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && mp4Audios.isNotEmpty()) {
                rankForDownloadHeight(
                    rankedAdaptiveVideo.filter {
                        it.mimeType.contains("mp4", ignoreCase = true) && it.codecHint.contains("av01", ignoreCase = true)
                    }
                )
            } else emptyList()

            val exactProgCandidates = rankForDownloadHeight(
                rankedProgressive.filter { it.heightPx == desiredHeightPx }
            )
            val bestExactProg = exactProgCandidates.firstOrNull()
            val bestExactMp4Fps = if (mp4Audios.isNotEmpty()) {
                mp4NonAv1Videos.filter { it.heightPx == desiredHeightPx }.maxOfOrNull { it.fps } ?: -1
            } else -1
            val bestExactWebmFps = if (webmAudios.isNotEmpty()) {
                webmNonAv1Videos.filter { it.heightPx == desiredHeightPx }.maxOfOrNull { it.fps } ?: -1
            } else -1
            val bestExactAv1Fps = if (mp4Audios.isNotEmpty()) {
                mp4Av1Videos.filter { it.heightPx == desiredHeightPx }.maxOfOrNull { it.fps } ?: -1
            } else -1
            val maxExactAdaptiveFps = maxOf(bestExactMp4Fps, bestExactWebmFps, bestExactAv1Fps)

            // Only prefer progressive MP4 first if it matches exact requested height AND its FPS is >= highest adaptive FPS!
            val progMatchesAndKeepsMaxFps = bestExactProg != null &&
                (maxExactAdaptiveFps <= 0 || bestExactProg.fps >= maxExactAdaptiveFps)
            val safeProgPool = if (exactProgCandidates.isNotEmpty()) exactProgCandidates else emptyList()

            if ((preferProgressiveSafe && safeProgPool.isNotEmpty() && progMatchesAndKeepsMaxFps) ||
                (progMatchesAndKeepsMaxFps && !preferProgressiveSafe)
            ) {
                pickFirstVerifiedCandidate(
                    candidates = safeProgPool.take(4).map { it to false },
                    headers = headers,
                    verifyNetworkStream = verifyNetworkStream,
                    maxConsecutiveRejections = 4,
                    onNetworkTimeoutCandidate = { safeCand, _ ->
                        recordStreamClientTag(safeCand.url, videoId, clientTag)
                        onUnverifiedFallback?.invoke(
                            buildResult(
                                pickedCandidate = safeCand,
                                isHls = false,
                                pairedAudioUrl = null,
                                downloadFallbackVideo = safeCand
                            ),
                            true
                        )
                    }
                )?.let { pick ->
                    recordStreamClientTag(pick.candidate.url, videoId, clientTag)
                    storeFormatCatalog(emptyList())
                    return buildResult(
                        pickedCandidate = pick.candidate,
                        isHls = false,
                        pairedAudioUrl = null,
                        downloadFallbackVideo = pick.candidate
                    )
                }
            }

            // Order adaptive compatible pools by EXACT height match FIRST, then HIGHEST FPS at that height!
            // This ensures e.g. 1080p60 WebM VP9 ALWAYS beats 1080p30 MP4 H.264, and 8K60/4K60 are never dropped.
            data class AdaptivePoolChoice(
                val label: String,
                val videos: List<StreamFormatCandidate>,
                val audios: List<StreamFormatCandidate>,
                val bestExactFps: Int,
                val hasExact: Boolean,
                val priorityTier: Int
            )
            val orderedPools = listOf(
                AdaptivePoolChoice(
                    label = "mp4_h264",
                    videos = mp4NonAv1Videos,
                    audios = mp4Audios,
                    bestExactFps = bestExactMp4Fps,
                    hasExact = bestExactMp4Fps >= 0,
                    priorityTier = 3
                ),
                AdaptivePoolChoice(
                    label = "webm_vp9",
                    videos = webmNonAv1Videos,
                    audios = webmAudios,
                    bestExactFps = bestExactWebmFps,
                    hasExact = bestExactWebmFps >= 0,
                    priorityTier = 2
                ),
                AdaptivePoolChoice(
                    label = "mp4_av1",
                    videos = mp4Av1Videos,
                    audios = mp4Audios,
                    bestExactFps = bestExactAv1Fps,
                    hasExact = bestExactAv1Fps >= 0,
                    priorityTier = 1
                )
            )
                .filter { it.videos.isNotEmpty() && it.audios.isNotEmpty() }
                .sortedWith(
                    compareByDescending<AdaptivePoolChoice> { it.hasExact }
                        .thenByDescending { it.bestExactFps }
                        .thenByDescending { it.priorityTier }
                )

            orderedPools.forEachIndexed { idx, pool ->
                tryMatchedAdaptiveDownloadPair(
                    videoPool = pool.videos,
                    audioPool = pool.audios,
                    preferUnverified = idx == 0
                )?.let { return it }
            }

            // Fallback to progressive MP4 at the EXACT requested height (even if lower FPS than adaptive failed above)
            if (safeProgPool.isNotEmpty()) {
                pickFirstVerifiedCandidate(
                    candidates = safeProgPool.take(4).map { it to false },
                    headers = headers,
                    verifyNetworkStream = verifyNetworkStream,
                    maxConsecutiveRejections = 4,
                    onNetworkTimeoutCandidate = { safeCand, _ ->
                        recordStreamClientTag(safeCand.url, videoId, clientTag)
                        onUnverifiedFallback?.invoke(
                            buildResult(
                                pickedCandidate = safeCand,
                                isHls = false,
                                pairedAudioUrl = null,
                                downloadFallbackVideo = safeCand
                            ),
                            true
                        )
                    }
                )?.let { pick ->
                    recordStreamClientTag(pick.candidate.url, videoId, clientTag)
                    storeFormatCatalog(emptyList())
                    return buildResult(
                        pickedCandidate = pick.candidate,
                        isHls = false,
                        pairedAudioUrl = null,
                        downloadFallbackVideo = pick.candidate
                    )
                }
            }
            return null
        }

        val effectivePreferProgressiveSafe = preferProgressiveSafe || (
            downloadMode == DownloadTargetMode.NONE &&
                isEmulatorPlaybackEnvironment() &&
                (targetHeightPx == null || targetHeightPx <= 720)
            )

        // Priority 0 (Safe Recovery & Emulator Mode): Prefer muxed progressive H.264 MP4 or HLS first
        // to avoid dual-stream MergingMediaSource 403s and software decoder stalls on emulators
        if (effectivePreferProgressiveSafe && (rankedProgressive.isNotEmpty() || (hlsUrl != null && downloadMode == DownloadTargetMode.NONE))) {
            val safeOrder = buildList {
                rankedProgressive.take(4).forEach { add(it to false) }
                if (hlsUrl != null && downloadMode == DownloadTargetMode.NONE) {
                    add(hlsUrl to true)
                }
            }
            pickFirstVerifiedCandidate(
                candidates = safeOrder,
                headers = headers,
                verifyNetworkStream = verifyNetworkStream,
                maxConsecutiveRejections = 4,
                onNetworkTimeoutCandidate = { safeCand, isHls ->
                    recordStreamClientTag(safeCand.url, videoId, clientTag)
                    onUnverifiedFallback?.invoke(
                        buildResult(
                            pickedCandidate = safeCand,
                            isHls = isHls,
                            downloadFallbackVideo = safeCand.takeIf { !isHls }
                        ),
                        !isHls
                    )
                }
            )?.let { pick ->
                recordStreamClientTag(pick.candidate.url, videoId, clientTag)
                storeFormatCatalog(pick.hlsHeights)
                return buildResult(
                    pickedCandidate = pick.candidate,
                    isHls = pick.isHls,
                    probedHlsHeights = pick.hlsHeights,
                    downloadFallbackVideo = pick.candidate.takeIf { !pick.isHls }
                )
            }
        }

        // Priority 1: If caller prefers HLS (e.g. iOS/MWEB/Safari) -> ALWAYS try HLS first for playback even when
        // targetHeightPx is specified, because ExoPlayer enforces the exact targetHeightPx across HLS master variants
        // via applyQualityTrackParameters + TrackSelectionOverride, whereas iOS adaptive URLs often 403 without PO tokens.
        if (!effectivePreferProgressiveSafe && preferHls && hlsUrl != null && downloadMode == DownloadTargetMode.NONE) {
            pickFirstVerifiedCandidate(
                candidates = listOf(hlsUrl to true),
                headers = headers,
                verifyNetworkStream = verifyNetworkStream,
                maxConsecutiveRejections = 1,
                onNetworkTimeoutCandidate = { timedOutHls, _ ->
                    recordStreamClientTag(timedOutHls.url, videoId, clientTag)
                    onUnverifiedFallback?.invoke(buildResult(timedOutHls, true), false)
                }
            )?.let { pick ->
                recordStreamClientTag(pick.candidate.url, videoId, clientTag)
                storeFormatCatalog(pick.hlsHeights)
                return buildResult(
                    pickedCandidate = pick.candidate,
                    isHls = true,
                    probedHlsHeights = pick.hlsHeights
                )
            }
        }

        // Priority 2: If progressive is NOT an accurate match (e.g. progressive is only 360p while adaptive has 1080p/720p/480p or 240p/144p),
        // prioritize Adaptive Video + Audio (or HLS if adaptive lacks the exact target height) BEFORE settling for low-res progressive!
        if (!effectivePreferProgressiveSafe && !progIsExactOrBestAvailable) {
            val hlsMayHaveExactTarget = targetHeightPx != null &&
                hlsUrl != null &&
                downloadMode == DownloadTargetMode.NONE &&
                (bestAdapt == null || bestAdapt.heightPx != desiredHeightPx) &&
                (preferHls || cachedHlsHeights.isEmpty() || cachedHlsHeights.contains(desiredHeightPx))
            if (hlsMayHaveExactTarget && hlsUrl != null) {
                pickFirstVerifiedCandidate(
                    candidates = listOf(hlsUrl to true),
                    headers = headers,
                    verifyNetworkStream = verifyNetworkStream,
                    maxConsecutiveRejections = 1,
                    onNetworkTimeoutCandidate = { timedOutHls, _ ->
                        recordStreamClientTag(timedOutHls.url, videoId, clientTag)
                        onUnverifiedFallback?.invoke(buildResult(timedOutHls, true), false)
                    }
                )?.let { pick ->
                    recordStreamClientTag(pick.candidate.url, videoId, clientTag)
                    storeFormatCatalog(pick.hlsHeights)
                    return buildResult(
                        pickedCandidate = pick.candidate,
                        isHls = true,
                        probedHlsHeights = pick.hlsHeights
                    )
                }
            }
            tryAdaptivePairFirst(offerFallbackOnly = false)?.let { return it }
        }

        // Priority 3: Progressive muxed / HLS fallback / Audio-only fallback
        val candidateOrder = buildList {
            rankedProgressive.take(4).forEach { add(it to false) }
            if (hlsUrl != null) add(hlsUrl to true)
            if (!requireVideoTrack && chosenAudio != null) add(chosenAudio to false)
        }
        pickFirstVerifiedCandidate(
            candidates = candidateOrder,
            headers = headers,
            verifyNetworkStream = verifyNetworkStream,
            maxConsecutiveRejections = 4,
            onNetworkTimeoutCandidate = { cand, isHls ->
                recordStreamClientTag(cand.url, videoId, clientTag)
                onUnverifiedFallback?.invoke(
                    buildResult(
                        pickedCandidate = cand,
                        isHls = isHls,
                        downloadFallbackVideo = chosenVideo ?: cand.takeIf { !isHls }
                    ),
                    !isHls
                )
            }
        )?.let { pick ->
            recordStreamClientTag(pick.candidate.url, videoId, clientTag)
            storeFormatCatalog(pick.hlsHeights)
            return buildResult(
                pickedCandidate = pick.candidate,
                isHls = pick.isHls,
                probedHlsHeights = pick.hlsHeights,
                downloadFallbackVideo = chosenVideo ?: pick.candidate.takeIf { !pick.isHls }
            )
        }

        // Priority 4: Final adaptive pass if progressive path ran first and failed
        if (effectivePreferProgressiveSafe || progIsExactOrBestAvailable) {
            tryAdaptivePairFirst(offerFallbackOnly = false)?.let { return it }
        }
        return null
    }

    private fun generateCpn(): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        val rnd = java.util.concurrent.ThreadLocalRandom.current()
        return buildString(16) {
            repeat(16) { append(alphabet[rnd.nextInt(alphabet.length)]) }
        }
    }

    private suspend fun resolveYouTubeStream(
        videoId: String,
        originalPageUrl: String,
        isShortHint: Boolean,
        preferredQuality: PreferredQuality,
        verifyNetworkStream: Boolean,
        requireVideoTrack: Boolean = false,
        audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
        targetHeightPx: Int? = null,
        preferProgressiveSafe: Boolean = false,
        downloadMode: DownloadTargetMode = DownloadTargetMode.NONE
    ): ResolvedStreamResult = coroutineScope {
        val silentFallback = buildMobileYouTubeWatchUrl(videoId)
        val snifferWatchUrl = buildPageSnifferUrl(originalPageUrl, videoId) ?: silentFallback
        val lastThumb = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        var lastTitle: String? = null
        var lastAuthor: String? = null
        var lastAuthorHandle: String? = null
        var lastDuration = 0

        // Fast-path: if we already have this video's parsed formats catalog in RAM and unexpired, switch quality in <10ms!
        videoFormatCatalogCache[videoId.lowercase()]?.let { catalog ->
            val nowMs = System.currentTimeMillis()
            val canUseAdaptiveForVideoDownload = downloadMode == DownloadTargetMode.VIDEO_MUXED &&
                catalog.adaptiveVideoCandidates.isNotEmpty() &&
                catalog.audioCandidates.isNotEmpty()
            val catalogHasRequestedHeight = if (targetHeightPx != null && targetHeightPx >= 144) {
                val hasProg = catalog.progressiveCandidates.any { it.heightPx == targetHeightPx }
                val hasAdapt = catalog.audioCandidates.isNotEmpty() &&
                    catalog.adaptiveVideoCandidates.any { it.heightPx == targetHeightPx }
                val hasHls = downloadMode == DownloadTargetMode.NONE &&
                    catalog.hlsUrl != null &&
                    catalog.hlsHeights.contains(targetHeightPx)
                hasProg || hasAdapt || hasHls
            } else {
                true
            }
            if (nowMs < catalog.expiresAtMs &&
                !isClientCoolingDown(videoId, catalog.clientTag, nowMs) &&
                catalogHasRequestedHeight &&
                (!preferProgressiveSafe || catalog.progressiveCandidates.isNotEmpty() || canUseAdaptiveForVideoDownload)
            ) {
                selectPlayableFromCandidatePools(
                    videoId = videoId,
                    originalPageUrl = originalPageUrl,
                    isShortHint = isShortHint,
                    progressiveCandidates = catalog.progressiveCandidates,
                    adaptiveVideoCandidates = catalog.adaptiveVideoCandidates,
                    audioCandidates = catalog.audioCandidates,
                    hlsUrl = if (downloadMode == DownloadTargetMode.NONE) catalog.hlsUrl else null,
                    cachedHlsHeights = catalog.hlsHeights,
                    headers = catalog.headers,
                    title = catalog.title,
                    author = catalog.author,
                    handle = catalog.handle,
                    thumb = lastThumb,
                    durationSec = catalog.durationSec,
                    clientTag = catalog.clientTag,
                    preferredQuality = preferredQuality,
                    targetHeightPx = targetHeightPx,
                    preferHls = catalog.preferHls && downloadMode == DownloadTargetMode.NONE,
                    verifyNetworkStream = verifyNetworkStream,
                    requireVideoTrack = requireVideoTrack,
                    audioDownloadQuality = audioDownloadQuality,
                    preferProgressiveSafe = preferProgressiveSafe,
                    downloadMode = downloadMode
                )?.takeIf {
                    !isResultExpired(it, nowMs) &&
                        !isStreamUrlFailed(it.streamUrl, nowMs) &&
                        !isStreamUrlFailed(it.pairedAudioUrl, nowMs) &&
                        !isStreamUrlFailed(it.downloadVideoUrl, nowMs) &&
                        !isStreamUrlFailed(it.downloadAudioUrl, nowMs)
                }?.let { instantResult ->
                    return@coroutineScope instantResult
                }
            }
            if (downloadMode == DownloadTargetMode.NONE && catalogHasRequestedHeight) {
                videoFormatCatalogCache.remove(videoId.lowercase())
            }
        }

        // Warm YouTube bootstrap strictly in background — never delay video stream extraction
        warmYouTubeBootstrapAsync(videoId)
        val bestUnverifiedFallback = java.util.concurrent.atomic.AtomicReference<ResolvedStreamResult?>(null)

        fun offerUnverifiedFallback(candidate: ResolvedStreamResult, preferOverExisting: Boolean = false) {
            val url = candidate.streamUrl?.takeIf { isDirectMediaUri(it) } ?: return
            if (downloadMode != DownloadTargetMode.NONE && isHlsStreamUrl(url)) return
            if (preferOverExisting) {
                bestUnverifiedFallback.set(candidate.copy(isDirectVerified = false))
            } else {
                bestUnverifiedFallback.compareAndSet(null, candidate.copy(isDirectVerified = false))
            }
        }

        val runningOnEmulator = isEmulatorPlaybackEnvironment()
        val effectiveVerifyNetworkStream = verifyNetworkStream || runningOnEmulator
        val effectivePreferProgressive = preferProgressiveSafe || (
            runningOnEmulator && downloadMode == DownloadTargetMode.NONE && (targetHeightPx == null || targetHeightPx <= 720)
            )

        fun pickPlayableFromStreamingData(
            streamingData: JSONObject,
            headers: Map<String, String>,
            title: String?,
            author: String?,
            durationSec: Int,
            clientTag: String,
            preferHls: Boolean = false
        ): ResolvedStreamResult? {
            return pickFromYouTubeStreamingData(
                videoId = videoId,
                originalPageUrl = originalPageUrl,
                isShortHint = isShortHint,
                streamingData = streamingData,
                headers = headers,
                title = title ?: lastTitle,
                author = author ?: lastAuthor,
                durationSec = durationSec.takeIf { it > 0 } ?: lastDuration,
                clientTag = clientTag,
                preferredQuality = preferredQuality,
                targetHeightPx = targetHeightPx,
                preferHls = preferHls && downloadMode == DownloadTargetMode.NONE,
                verifyNetworkStream = effectiveVerifyNetworkStream,
                requireVideoTrack = requireVideoTrack,
                audioDownloadQuality = audioDownloadQuality,
                onUnverifiedFallback = ::offerUnverifiedFallback,
                preferProgressiveSafe = effectivePreferProgressive,
                downloadMode = downloadMode
            )
        }

        suspend fun tryInnerTubeClient(cfg: InnerTubeClient): ResolvedStreamResult? {
            val clientTag = "${cfg.clientName}:${cfg.clientVersion}"
            if (isClientCoolingDown(videoId, clientTag)) {
                return null
            }
            val startedAtMs = System.currentTimeMillis()
            val result = try {
                // Attach client-matched visitorData (never cross-contaminate across different InnerTube client families)
                val visitorId = when {
                    cfg.clientName.equals("VISIONOS", ignoreCase = true) ->
                        cachedVisionOsVisitorData?.takeIf { it.isNotBlank() }
                    cfg.clientName.equals("ANDROID_VR", ignoreCase = true) ->
                        cachedVisitorData?.takeIf { it.isNotBlank() }
                    else -> null
                }
                val clientObj = JSONObject().apply {
                    put("clientName", cfg.clientName)
                    put("clientVersion", cfg.clientVersion)
                    put("hl", cfg.hl)
                    put("gl", cfg.gl)
                    put("utcOffsetMinutes", 0)
                    if (!visitorId.isNullOrBlank()) {
                        put("visitorData", visitorId)
                    }
                    if (cfg.isNativeMobileClient && !cfg.clientName.equals("VISIONOS", ignoreCase = true)) {
                        put("userAgent", cfg.userAgent)
                    }
                    if (cfg.embedHost != null) {
                        put("clientScreen", "EMBED")
                    }
                    cfg.deviceMake?.let { put("deviceMake", it) }
                    cfg.deviceModel?.let { put("deviceModel", it) }
                    cfg.osName?.let { put("osName", it) }
                    cfg.osVersion?.let { put("osVersion", it) }
                    cfg.androidSdkVersion?.let { put("androidSdkVersion", it) }
                }
                val contextObj = JSONObject().apply {
                    put("client", clientObj)
                    if (cfg.embedHost != null) {
                        put("thirdParty", JSONObject().apply {
                            put("embedUrl", cfg.embedHost)
                        })
                    }
                }
                val payload = JSONObject().apply {
                    put("videoId", videoId)
                    put("cpn", generateCpn())
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                    if (!cfg.isNativeMobileClient) {
                        val contentPlayback = JSONObject().apply {
                            put("html5Preference", "HTML5_PREF_WANTS")
                            cachedSignatureTimestamp?.let { put("signatureTimestamp", it) }
                        }
                        put(
                            "playbackContext",
                            JSONObject().apply {
                                put("contentPlaybackContext", contentPlayback)
                            }
                        )
                    }
                    put("context", contextObj)
                }.toString()

                val mergedWebCookie = if (!cfg.isNativeMobileClient) buildMergedWebCookieHeader() else null

                fun buildPlayerRequest(endpointUrl: String): Request {
                    val reqBuilder = Request.Builder()
                        .url(endpointUrl)
                        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .header("User-Agent", cfg.userAgent)
                        .header("Accept", "application/json")
                    if (cfg.includeClientHeaders) {
                        reqBuilder
                            .header("X-YouTube-Client-Name", cfg.clientHeaderId)
                            .header("X-YouTube-Client-Version", cfg.clientVersion)
                    }
                    if (endpointUrl.contains("googleapis.com")) {
                        reqBuilder.header("X-Goog-Api-Format-Version", "2")
                    }
                    if (!visitorId.isNullOrBlank()) {
                        reqBuilder.header("X-Goog-Visitor-Id", visitorId)
                    }
                    if (!cfg.isNativeMobileClient) {
                        val isMobileWeb = cfg.clientName.equals("MWEB", ignoreCase = true)
                        val originHost = if (isMobileWeb) "https://m.youtube.com" else "https://www.youtube.com"
                        val refererUrl = if (isMobileWeb) {
                            "https://m.youtube.com/watch?v=$videoId"
                        } else {
                            "https://www.youtube.com/watch?v=$videoId"
                        }
                        reqBuilder
                            .header("Origin", originHost)
                            .header("Referer", refererUrl)
                        val cookieHeader = mergedWebCookie ?: CONSENT_COOKIE
                        reqBuilder.header("Cookie", cookieHeader)
                        computeSapisidHashHeader(cookieHeader, originHost)?.let { auth ->
                            reqBuilder.header("Authorization", auth)
                        }
                    }
                    return reqBuilder.build()
                }

                val apiKey = cachedInnerTubeApiKey?.takeIf { it.isNotBlank() }
                val isMobileWebClient = cfg.clientName.equals("MWEB", ignoreCase = true)
                val primaryEndpoint: String
                val fallbackEndpoint: String?
                if (cfg.preferGapisEndpoint) {
                    primaryEndpoint =
                        "https://youtubei.googleapis.com/youtubei/v1/player?prettyPrint=false&t=${generateTParameter()}&id=$videoId"
                    fallbackEndpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
                } else {
                    primaryEndpoint = if (isMobileWebClient) {
                        "https://m.youtube.com/youtubei/v1/player?prettyPrint=false"
                    } else {
                        "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
                    }
                    fallbackEndpoint = apiKey?.let {
                        "https://youtubei.googleapis.com/youtubei/v1/player?key=$it&prettyPrint=false"
                    }
                }

                fun parseUsablePlayerJson(rawBody: String?): JSONObject? {
                    if (rawBody.isNullOrBlank()) return null
                    val parsed = runCatching { JSONObject(rawBody) }.getOrNull() ?: return null
                    val details = parsed.optJSONObject("videoDetails")
                    if (details != null) {
                        details.optString("title").takeIf { it.isNotBlank() }?.let { lastTitle = it }
                        details.optString("author").takeIf { it.isNotBlank() }?.let { lastAuthor = it }
                        details.optString("lengthSeconds").toIntOrNull()?.takeIf { it > 0 }?.let { lastDuration = it }
                    }
                    YouTubeCaptionsRepository.extractCaptionTracksFromPlayerJson(videoId, parsed)
                    val premiereInfo = PremiereMetadataParser.extractFromPlayerResponse(parsed)
                    if (premiereInfo.isPending() && parsed.optJSONObject("streamingData") == null) {
                        return parsed
                    }
                    val status = parsed.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
                    val rejected = status.equals("UNPLAYABLE", ignoreCase = true) ||
                        status.equals("LOGIN_REQUIRED", ignoreCase = true) ||
                        status.equals("ERROR", ignoreCase = true)
                    if (rejected || parsed.optJSONObject("streamingData") == null) {
                        return null
                    }
                    return parsed
                }

                var json = parseUsablePlayerJson(executeCancellableString(buildPlayerRequest(primaryEndpoint)))
                if (json == null && fallbackEndpoint != null) {
                    json = parseUsablePlayerJson(executeCancellableString(buildPlayerRequest(fallbackEndpoint)))
                }
                if (json == null) return null

                val details = json.optJSONObject("videoDetails")
                val clientTitle = details?.optString("title")?.takeIf { it.isNotBlank() }
                val clientAuthor = details?.optString("author")?.takeIf { it.isNotBlank() }
                val clientDur = details?.optString("lengthSeconds")?.toIntOrNull() ?: 0
                val premiereInfo = PremiereMetadataParser.extractFromPlayerResponse(json)
                if (premiereInfo.isPending() && json.optJSONObject("streamingData") == null) {
                    val isOfficial = RahmaCatalog.isOfficialRahmaChannelName(
                        clientAuthor ?: lastAuthor.orEmpty(),
                        lastAuthorHandle.orEmpty()
                    )
                    val resolvedChannel = if (isOfficial) RahmaCatalog.OFFICIAL_CHANNEL_AR_NAME else (clientAuthor ?: lastAuthor)
                    val resolvedHandle = if (isOfficial) RahmaCatalog.OFFICIAL_CHANNEL_HANDLE else lastAuthorHandle
                    return ResolvedStreamResult(
                        streamUrl = null,
                        pageUrl = originalPageUrl,
                        fallbackEmbedUrl = silentFallback,
                        title = clientTitle ?: lastTitle,
                        thumbnailUrl = lastThumb,
                        platformLabel = resolvedChannel ?: "يوتيوب",
                        channelName = resolvedChannel,
                        channelHandle = resolvedHandle,
                        isShort = isShortHint,
                        durationSeconds = clientDur,
                        isDirectVerified = false,
                        isUpcomingPremiere = true,
                        premiereStartTimeMs = premiereInfo.scheduledStartTimeMs,
                        premiereMessage = premiereInfo.reasonText.ifBlank { null }
                    )
                }
                val streamingData = json.optJSONObject("streamingData") ?: return null
                val matchedHeaders = if (!cfg.isNativeMobileClient) {
                    buildMap {
                        put("User-Agent", cfg.userAgent)
                        put("Origin", "https://www.youtube.com")
                        put("Referer", "https://www.youtube.com/")
                        if (!mergedWebCookie.isNullOrBlank()) put("Cookie", mergedWebCookie)
                    }
                } else {
                    mapOf("User-Agent" to cfg.userAgent)
                }

                pickPlayableFromStreamingData(
                    streamingData = streamingData,
                    headers = matchedHeaders,
                    title = clientTitle,
                    author = clientAuthor,
                    durationSec = clientDur,
                    clientTag = clientTag,
                    preferHls = cfg.preferHls
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "InnerTube ${cfg.clientName} error: ${e.message}")
                null
            }
            val elapsedMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
            recordClientResolutionOutcome(
                clientTag = clientTag,
                succeeded = result != null && !result.streamUrl.isNullOrBlank(),
                latencyMs = elapsedMs
            )
            return result
        }

        // Tier 1 (starts at 0ms, capped at 3.6s): race 2026 working PO-token-free & embedded clients
        val tier1Clients = buildList {
            if (runningOnEmulator) {
                // On cloud/virtualized emulators, HLS-capable and EMBED clients avoid datacenter 403s far more often
                add(
                    InnerTubeClient(
                        clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                        clientVersion = "2.0",
                        clientHeaderId = "85",
                        userAgent = COBALT_TV_UA,
                        embedHost = "https://www.youtube.com",
                        preferHls = true
                    )
                )
                add(
                    InnerTubeClient(
                        clientName = "WEB_EMBEDDED_PLAYER",
                        clientVersion = "1.20260708.01.00",
                        clientHeaderId = "56",
                        userAgent = MAC_SAFARI_UA,
                        embedHost = "https://www.youtube.com",
                        preferHls = true
                    )
                )
                add(
                    InnerTubeClient(
                        clientName = "IOS",
                        clientVersion = "21.26.4",
                        clientHeaderId = "5",
                        userAgent = "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
                        deviceMake = "Apple",
                        deviceModel = "iPhone16,2",
                        osName = "iPhone",
                        osVersion = "18.3.2.22D82",
                        isNativeMobileClient = true,
                        preferHls = true,
                        hl = "en",
                        gl = "US",
                        preferGapisEndpoint = true
                    )
                )
            }
            // NewPipeExtractor 2026 primary client: returns direct MP4 adaptive (144p–4K) + M4A audio + HLS without PO token or JS decipher
            add(
                InnerTubeClient(
                    clientName = "VISIONOS",
                    clientVersion = "1.04",
                    clientHeaderId = "101",
                    userAgent = VISIONOS_104_UA,
                    deviceMake = "Apple",
                    deviceModel = "RealityDevice17,1",
                    osName = "visionOS",
                    osVersion = "26.6.0.23O770",
                    isNativeMobileClient = true,
                    preferHls = runningOnEmulator,
                    hl = "en",
                    gl = "US",
                    preferGapisEndpoint = true,
                    includeClientHeaders = false
                )
            )
            // yt-dlp 2026 VISIONOS client variant
            add(
                InnerTubeClient(
                    clientName = "VISIONOS",
                    clientVersion = "1.02",
                    clientHeaderId = "101",
                    userAgent = VISIONOS_102_UA,
                    deviceMake = "Apple",
                    deviceModel = "RealityDevice17,1",
                    osName = "visionOS",
                    osVersion = "26.5.23O471",
                    isNativeMobileClient = true,
                    preferHls = runningOnEmulator,
                    hl = "en",
                    gl = "US",
                    preferGapisEndpoint = true,
                    includeClientHeaders = true
                )
            )
            add(
                InnerTubeClient(
                    clientName = "ANDROID_VR",
                    clientVersion = "1.65.10",
                    clientHeaderId = "28",
                    userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
                    deviceMake = "Oculus",
                    deviceModel = "Quest 3",
                    osName = "Android",
                    osVersion = "12L",
                    androidSdkVersion = 32,
                    isNativeMobileClient = true,
                    hl = "en",
                    gl = "US",
                    preferGapisEndpoint = true
                )
            )
            add(
                InnerTubeClient(
                    clientName = "ANDROID_VR",
                    clientVersion = "1.71.26",
                    clientHeaderId = "28",
                    userAgent = "com.google.android.apps.youtube.vr.oculus/1.71.26 (Linux; U; Android 14; eureka-user Build/UP1A.231005.007) gzip",
                    deviceMake = "Oculus",
                    deviceModel = "Quest 3S",
                    osName = "Android",
                    osVersion = "14",
                    androidSdkVersion = 34,
                    isNativeMobileClient = true,
                    hl = "en",
                    gl = "US",
                    preferGapisEndpoint = true
                )
            )
            // yt-dlp `android_sdkless` pattern: omits androidSdkVersion to bypass Android attestation & yield direct MP4 streams
            add(
                InnerTubeClient(
                    clientName = "ANDROID",
                    clientVersion = "20.10.38",
                    clientHeaderId = "3",
                    userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
                    osName = "Android",
                    osVersion = "14",
                    androidSdkVersion = null,
                    isNativeMobileClient = true,
                    hl = "en",
                    gl = "US",
                    preferGapisEndpoint = true
                )
            )
            if (!runningOnEmulator) {
                add(
                    InnerTubeClient(
                        clientName = "IOS",
                        clientVersion = "21.26.4",
                        clientHeaderId = "5",
                        userAgent = "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
                        deviceMake = "Apple",
                        deviceModel = "iPhone16,2",
                        osName = "iPhone",
                        osVersion = "18.3.2.22D82",
                        isNativeMobileClient = true,
                        preferHls = true,
                        hl = "en",
                        gl = "US",
                        preferGapisEndpoint = true
                    )
                )
            }
            add(
                InnerTubeClient(
                    clientName = "TVHTML5_SIMPLY",
                    clientVersion = "1.0",
                    clientHeaderId = "75",
                    userAgent = COBALT_TV_UA,
                    preferHls = true
                )
            )
        }

        val rankedTier1Clients = tier1Clients
            .mapIndexed { idx, cfg ->
                val tag = "${cfg.clientName}:${cfg.clientVersion}"
                cfg to computeClientPriorityScoreMs(tag, idx)
            }
            .sortedBy { it.second }
            .map { it.first }
        val tier1Tasks = rankedTier1Clients.map { cfg -> suspend { tryInnerTubeClient(cfg) } }
        withTimeoutOrNull(TIER1_TIMEOUT_MS) {
            raceHedgedFirstNonNull(
                tasks = tier1Tasks,
                initialParallelism = if (runningOnEmulator) 4 else 3,
                hedgeBatchSize = 2,
                hedgeDelayMs = 120L
            )
        }?.let { win ->
            return@coroutineScope win
        }

        // Tier 2 (capped at 2.8s -> Tier1+Tier2 = 6.4s < 8.5s): secondary InnerTube clients + embedded + watch HTML fallback
        val tier2Clients = buildList {
            if (!runningOnEmulator) {
                add(
                    InnerTubeClient(
                        clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
                        clientVersion = "2.0",
                        clientHeaderId = "85",
                        userAgent = COBALT_TV_UA,
                        embedHost = "https://www.youtube.com",
                        preferHls = true
                    )
                )
                add(
                    InnerTubeClient(
                        clientName = "WEB_EMBEDDED_PLAYER",
                        clientVersion = "1.20260708.01.00",
                        clientHeaderId = "56",
                        userAgent = MAC_SAFARI_UA,
                        embedHost = "https://www.youtube.com",
                        preferHls = true
                    )
                )
            }
            add(
                InnerTubeClient(
                    clientName = "TVHTML5",
                    clientVersion = "7.20260707.07.00",
                    clientHeaderId = "7",
                    userAgent = COBALT_TV_UA
                )
            )
            add(
                InnerTubeClient(
                    clientName = "MWEB",
                    clientVersion = "2.20260708.05.00",
                    clientHeaderId = "2",
                    userAgent = MOBILE_SAFARI_UA,
                    preferHls = true
                )
            )
            add(
                InnerTubeClient(
                    clientName = "WEB",
                    clientVersion = "2.20260708.00.00",
                    clientHeaderId = "1",
                    userAgent = MAC_SAFARI_UA,
                    preferHls = true
                )
            )
            add(
                InnerTubeClient(
                    clientName = "ANDROID",
                    clientVersion = "20.14.43",
                    clientHeaderId = "3",
                    userAgent = "com.google.android.youtube/20.14.43 (Linux; U; Android 14; Pixel 8 Build/AP2A.240805.005) gzip",
                    deviceMake = "Google",
                    deviceModel = "Pixel 8",
                    osName = "Android",
                    osVersion = "14",
                    androidSdkVersion = 34,
                    isNativeMobileClient = true,
                    hl = "en",
                    gl = "US",
                    preferGapisEndpoint = true
                )
            )
        }

        fun tryWatchPageFallback(): ResolvedStreamResult? {
            val tag = "watch_html"
            if (isClientCoolingDown(videoId, tag)) return null
            return try {
                val watchJson = fetchWatchPagePlayerJson(videoId) ?: return null
                YouTubeCaptionsRepository.extractCaptionTracksFromPlayerJson(videoId, watchJson)
                var watchTitle: String? = null
                var watchAuthor: String? = null
                var watchDur = 0
                val details = watchJson.optJSONObject("videoDetails")
                if (details != null) {
                    watchTitle = details.optString("title").takeIf { it.isNotBlank() }
                    watchAuthor = details.optString("author").takeIf { it.isNotBlank() }
                    watchDur = details.optString("lengthSeconds").toIntOrNull() ?: 0
                    if (watchTitle != null) lastTitle = watchTitle
                    if (watchAuthor != null) lastAuthor = watchAuthor
                    if (watchDur > 0) lastDuration = watchDur
                }
                val watchPremiere = PremiereMetadataParser.extractFromPlayerResponse(watchJson)
                if (watchPremiere.isPending() && watchJson.optJSONObject("streamingData") == null) {
                    val isOfficial = RahmaCatalog.isOfficialRahmaChannelName(
                        watchAuthor ?: lastAuthor.orEmpty(),
                        lastAuthorHandle.orEmpty()
                    )
                    val resolvedChannel = if (isOfficial) RahmaCatalog.OFFICIAL_CHANNEL_AR_NAME else (watchAuthor ?: lastAuthor)
                    val resolvedHandle = if (isOfficial) RahmaCatalog.OFFICIAL_CHANNEL_HANDLE else lastAuthorHandle
                    return ResolvedStreamResult(
                        streamUrl = null,
                        pageUrl = originalPageUrl,
                        fallbackEmbedUrl = silentFallback,
                        title = watchTitle ?: lastTitle,
                        thumbnailUrl = lastThumb,
                        platformLabel = resolvedChannel ?: "يوتيوب",
                        channelName = resolvedChannel,
                        channelHandle = resolvedHandle,
                        isShort = isShortHint,
                        durationSeconds = watchDur,
                        isDirectVerified = false,
                        isUpcomingPremiere = true,
                        premiereStartTimeMs = watchPremiere.scheduledStartTimeMs,
                        premiereMessage = watchPremiere.reasonText.ifBlank { null }
                    )
                }
                val streamingData = watchJson.optJSONObject("streamingData") ?: return null
                val watchHeaders = mapOf(
                    "User-Agent" to MOBILE_SAFARI_UA,
                    "Referer" to "https://m.youtube.com/watch?v=$videoId",
                    "Cookie" to buildMergedWebCookieHeader()
                )
                pickPlayableFromStreamingData(
                    streamingData = streamingData,
                    headers = watchHeaders,
                    title = watchTitle,
                    author = watchAuthor,
                    durationSec = watchDur,
                    clientTag = tag
                )
            } catch (e: Exception) {
                Log.w(TAG, "Watch page HTML player extraction failed: ${e.message}")
                null
            }
        }

        val tier2Tasks: MutableList<suspend () -> ResolvedStreamResult?> = tier2Clients
            .map { cfg -> suspend { tryInnerTubeClient(cfg) } }
            .toMutableList()
        tier2Tasks += suspend { tryWatchPageFallback() }

        withTimeoutOrNull(TIER2_TIMEOUT_MS) {
            raceFirstNonNull(tier2Tasks)
        }?.let { win ->
            return@coroutineScope win
        }

        // Tier 3 (ONLY runs when Tier 1 & Tier 2 failed — 0ms overhead on real devices where Tier 1 succeeds):
        // Race public Invidious (?local=true proxied) & Piped instances so cloud emulators whose datacenter IP
        // is blocked by YouTube can still play verified streams proxied through non-datacenter instances.
        val tier3ProxyTasks = buildList<suspend () -> ResolvedStreamResult?> {
            EMULATOR_INVIDIOUS_PROXY_BASES.forEach { base ->
                val tag = "invidious:${base.substringAfter("://")}"
                if (!isClientCoolingDown(videoId, tag)) {
                    add {
                        val startedAtMs = System.currentTimeMillis()
                        val res = queryInvidiousEndpoint(
                            apiUrl = "$base/api/v1/videos/$videoId?local=true",
                            videoId = videoId,
                            originalPageUrl = originalPageUrl,
                            isShortHint = isShortHint,
                            preferredQuality = preferredQuality,
                            silentFallback = silentFallback,
                            defaultThumb = lastThumb,
                            verifyNetworkStream = true,
                            requireVideoTrack = requireVideoTrack,
                            audioDownloadQuality = audioDownloadQuality,
                            clientTag = tag,
                            targetHeightPx = targetHeightPx,
                            onUnverifiedCandidate = ::offerUnverifiedFallback,
                            preferProgressiveSafe = true,
                            downloadMode = downloadMode
                        )
                        recordClientResolutionOutcome(
                            clientTag = tag,
                            succeeded = res != null && !res.streamUrl.isNullOrBlank(),
                            latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                        )
                        res
                    }
                }
            }
            EMULATOR_PIPED_API_BASES.forEach { base ->
                val tag = "piped:${base.substringAfter("://")}"
                if (!isClientCoolingDown(videoId, tag)) {
                    add {
                        val startedAtMs = System.currentTimeMillis()
                        val res = queryPipedEndpoint(
                            apiUrl = "$base/streams/$videoId",
                            videoId = videoId,
                            originalPageUrl = originalPageUrl,
                            isShortHint = isShortHint,
                            preferredQuality = preferredQuality,
                            silentFallback = silentFallback,
                            defaultThumb = lastThumb,
                            verifyNetworkStream = true,
                            requireVideoTrack = requireVideoTrack,
                            audioDownloadQuality = audioDownloadQuality,
                            clientTag = tag,
                            targetHeightPx = targetHeightPx,
                            onUnverifiedCandidate = ::offerUnverifiedFallback,
                            preferProgressiveSafe = true,
                            downloadMode = downloadMode
                        )
                        recordClientResolutionOutcome(
                            clientTag = tag,
                            succeeded = res != null && !res.streamUrl.isNullOrBlank(),
                            latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                        )
                        res
                    }
                }
            }
        }
        if (tier3ProxyTasks.isNotEmpty()) {
            withTimeoutOrNull(TIER3_PROXY_TIMEOUT_MS) {
                raceFirstNonNull(tier3ProxyTasks)
            }?.let { win ->
                return@coroutineScope win
            }
        }

        // Guaranteed reachable within INTERNAL_EXTRACTION_BUDGET_MS:
        // if verification probes timed out on a slow network, let ExoPlayer play the best extracted direct stream directly
        bestUnverifiedFallback.get()?.let { fallbackDirect ->
            return@coroutineScope fallbackDirect
        }

        // Attempt 4: Return mobile watch URL for hidden stream sniffer backup (streamUrl remains null)
        val oEmbedMeta = if (lastTitle.isNullOrBlank() || lastAuthor.isNullOrBlank()) {
            withTimeoutOrNull(400L) { fetchYouTubeOEmbedMeta(videoId) }
        } else null
        lastTitle = lastTitle ?: oEmbedMeta?.first
        lastAuthor = lastAuthor ?: oEmbedMeta?.second
        lastAuthorHandle = lastAuthorHandle ?: oEmbedMeta?.third
        val isOfficial = RahmaCatalog.isOfficialRahmaChannelName(lastAuthor.orEmpty(), lastAuthorHandle.orEmpty())
        val resolvedChannel = if (isOfficial) RahmaCatalog.OFFICIAL_CHANNEL_AR_NAME else lastAuthor
        val resolvedHandle = if (isOfficial) RahmaCatalog.OFFICIAL_CHANNEL_HANDLE else lastAuthorHandle
        ResolvedStreamResult(
            streamUrl = null,
            pageUrl = originalPageUrl,
            fallbackEmbedUrl = silentFallback,
            snifferUrl = snifferWatchUrl,
            title = lastTitle,
            thumbnailUrl = lastThumb,
            platformLabel = resolvedChannel ?: "يوتيوب",
            channelName = resolvedChannel,
            channelHandle = resolvedHandle,
            isShort = isShortHint,
            durationSeconds = lastDuration,
            isDirectVerified = false,
            errorMessage = "جارٍ البحث عن رابط بث مباشر بديل"
        )
    }

    /**
     * Fast lightweight probe to check whether a YouTube video is an upcoming scheduled Premiere ("عرض أول")
     * and retrieve its exact countdown start timestamp in milliseconds.
     */
    suspend fun fetchPremiereStatus(videoId: String): PremiereInfo? = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.length != 11) return@withContext null
        withTimeoutOrNull(2_800L) {
            runCatching {
                val payload = JSONObject().apply {
                    put("videoId", cleanId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                    put(
                        "context",
                        JSONObject().apply {
                            put(
                                "client",
                                JSONObject().apply {
                                    put("clientName", "ANDROID_VR")
                                    put("clientVersion", "1.65.10")
                                    put("hl", "ar")
                                    put("gl", "IQ")
                                    put("osName", "Android")
                                    put("osVersion", "12L")
                                    put("androidSdkVersion", 32)
                                }
                            )
                        }
                    )
                }.toString()
                val req = Request.Builder()
                    .url("https://youtubei.googleapis.com/youtubei/v1/player?prettyPrint=false")
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("User-Agent", "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L) gzip")
                    .header("Accept", "application/json")
                    .build()
                val raw = executeCancellableString(req)
                val parsed = raw?.let { runCatching { JSONObject(it) }.getOrNull() }
                if (parsed != null) {
                    val info = PremiereMetadataParser.extractFromPlayerResponse(parsed)
                    if (info.isUpcomingPremiere) return@runCatching info
                    if (parsed.optJSONObject("streamingData") != null) {
                        return@runCatching PremiereInfo(isUpcomingPremiere = false)
                    }
                }
                val watchJson = fetchWatchPagePlayerJson(cleanId)
                watchJson?.let { PremiereMetadataParser.extractFromPlayerResponse(it) }
            }.getOrNull()
        }
    }

    data class VideoHeatmapData(
        val normalizedIntensities: List<Float>,
        val peakPositionMs: Long?,
        val isFromYouTubeMarkers: Boolean = true
    )

    private data class RawHeatmapPoint(
        val startMs: Long,
        val intensity: Float
    )

    /**
     * Deterministic gentle baseline curve (low-to-moderate contour) so the curved
     * heatmap graph always renders cleanly above the progress bar even before remote
     * markers load or for local/offline videos.
     */
    fun defaultHeatmapCurve(seedKey: String = "", pointCount: Int = 48): List<Float> {
        val count = pointCount.coerceIn(16, 80)
        val seedOffset = ((seedKey.hashCode() and 0xFF) / 255f) * 6.283185f
        return List(count) { idx ->
            val t = idx.toFloat() / (count - 1).coerceAtLeast(1)
            val w1 = kotlin.math.sin(t * 9.5f + seedOffset) * 0.06f
            val w2 = kotlin.math.sin(t * 21.0f + seedOffset * 0.7f) * 0.03f
            val arch = kotlin.math.sin(t * Math.PI).toFloat() * 0.14f
            (0.14f + arch + w1 + w2).coerceIn(0.06f, 0.44f)
        }
    }

    private fun resampleIntensities(rawValues: List<Float>, targetCount: Int = 48): List<Float> {
        if (rawValues.isEmpty()) return emptyList()
        if (rawValues.size == 1) return List(targetCount) { rawValues[0].coerceIn(0f, 1f) }
        val count = targetCount.coerceIn(16, 80)
        val lastIdx = rawValues.lastIndex.toFloat()
        return List(count) { i ->
            val pos = (i.toFloat() / (count - 1)) * lastIdx
            val left = pos.toInt().coerceIn(0, rawValues.lastIndex)
            val right = (left + 1).coerceIn(0, rawValues.lastIndex)
            val frac = (pos - left).coerceIn(0f, 1f)
            (rawValues[left] * (1f - frac) + rawValues[right] * frac).coerceIn(0f, 1f)
        }
    }

    /**
     * Extracts both the full normalized heatmap intensity curve and the peak "Most Replayed"
     * timestamp in milliseconds from YouTube InnerTube `/youtubei/v1/next` or watch page HTML.
     */
    fun parseHeatmapData(rawPayload: String): VideoHeatmapData? {
        if (rawPayload.isBlank()) return null

        val explicitPeakRegex = Regex(
            """"mostReplayed"\s*:\s*\{[\s\S]{0,600}?"visibleTimeRangeStartMillis"\s*:\s*"?(\d+)"?"""
        )
        val explicitPeakMs = explicitPeakRegex.find(rawPayload)
            ?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }

        val collectedPoints = mutableListOf<RawHeatmapPoint>()

        // 1. Parse heatMarkerRenderer objects regardless of key ordering
        val heatRendererBlockRegex = Regex(""""heatMarkerRenderer"\s*:\s*\{([^}]{1,500})\}""")
        val timeStartRegex = Regex(""""timeRangeStartMillis"\s*:\s*"?(\d+)"?""")
        val heatIntensityRegex = Regex(""""heatMarkerIntensityScoreNormalized"\s*:\s*([0-9]+(?:\.[0-9]+)?)""")
        for (blockMatch in heatRendererBlockRegex.findAll(rawPayload)) {
            val block = blockMatch.groupValues.getOrNull(1).orEmpty()
            val startMs = timeStartRegex.find(block)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: continue
            val intensity = heatIntensityRegex.find(block)?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: continue
            collectedPoints += RawHeatmapPoint(startMs = startMs, intensity = intensity.coerceIn(0f, 1f))
        }

        // 2. Fallback: macroMarkersListEntity format (startMillis + intensityScoreNormalized)
        if (collectedPoints.isEmpty()) {
            val macroObjectRegex = Regex("""\{([^{}]{0,350}"intensityScoreNormalized"[^{}]{0,350})\}""")
            val startMillisRegex = Regex(""""startMillis"\s*:\s*"?(\d+)"?""")
            val macroIntensityRegex = Regex(""""intensityScoreNormalized"\s*:\s*([0-9]+(?:\.[0-9]+)?)""")
            for (objMatch in macroObjectRegex.findAll(rawPayload)) {
                val obj = objMatch.groupValues.getOrNull(1).orEmpty()
                val startMs = startMillisRegex.find(obj)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: continue
                val intensity = macroIntensityRegex.find(obj)?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: continue
                collectedPoints += RawHeatmapPoint(startMs = startMs, intensity = intensity.coerceIn(0f, 1f))
            }
        }

        if (collectedPoints.isEmpty()) {
            return if (explicitPeakMs != null) {
                val syntheticPeakCurve = List(48) { idx ->
                    val frac = idx / 47f
                    // Gentle bell peak near 0.38 if only explicit peak ms exists
                    val dist = kotlin.math.abs(frac - 0.38f)
                    (0.15f + kotlin.math.exp(-dist * dist * 24f).toFloat() * 0.85f).coerceIn(0f, 1f)
                }
                VideoHeatmapData(
                    normalizedIntensities = syntheticPeakCurve,
                    peakPositionMs = explicitPeakMs,
                    isFromYouTubeMarkers = true
                )
            } else {
                null
            }
        }

        val deduplicated = collectedPoints
            .distinctBy { it.startMs }
            .sortedBy { it.startMs }

        val bestPoint = deduplicated.maxByOrNull { it.intensity }
        val peakMs = explicitPeakMs ?: bestPoint?.takeIf { it.intensity >= 0.35f && it.startMs > 0L }?.startMs
        val resampled = resampleIntensities(deduplicated.map { it.intensity }, targetCount = 48)
        return VideoHeatmapData(
            normalizedIntensities = resampled,
            peakPositionMs = peakMs,
            isFromYouTubeMarkers = true
        )
    }

    /**
     * Extracts the peak "Most Replayed" (most-watched heatmap moment) timestamp in milliseconds
     * from YouTube InnerTube `/youtubei/v1/next` or watch page `ytInitialData` payloads.
     */
    fun parseMostReplayedPositionMs(rawPayload: String): Long? {
        if (rawPayload.isBlank()) return null

        // 1. Explicit timedMarkerDecorationRenderer.visibleTimeRangeStartMillis inside mostReplayed
        val explicitRegex = Regex(
            """"mostReplayed"\s*:\s*\{[\s\S]{0,600}?"visibleTimeRangeStartMillis"\s*:\s*"?(\d+)"?"""
        )
        explicitRegex.find(rawPayload)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { ms ->
            if (ms > 0L) return ms
        }

        // 2. Classic heatMarkerRenderer entries inside HeatmapRenderer
        val heatMarkerRegex = Regex(
            """"heatMarkerRenderer"\s*:\s*\{[\s\S]{0,400}?"timeRangeStartMillis"\s*:\s*"?(\d+)"?[\s\S]{0,300}?"heatMarkerIntensityScoreNormalized"\s*:\s*([0-9]+(?:\.[0-9]+)?)"""
        )
        var bestMs: Long? = null
        var bestScore = 0.0
        for (match in heatMarkerRegex.findAll(rawPayload)) {
            val ms = match.groupValues.getOrNull(1)?.toLongOrNull() ?: continue
            val score = match.groupValues.getOrNull(2)?.toDoubleOrNull() ?: continue
            if (score > bestScore) {
                bestScore = score
                bestMs = ms
            }
        }
        if (bestMs != null && bestScore >= 0.35 && bestMs > 0L) {
            return bestMs
        }

        // 3. Modern macroMarkersListEntity format (startMillis + intensityScoreNormalized)
        val macroMarkerRegex = Regex(
            """"startMillis"\s*:\s*"?(\d+)"?[\s\S]{0,220}?"intensityScoreNormalized"\s*:\s*([0-9]+(?:\.[0-9]+)?)"""
        )
        bestMs = null
        bestScore = 0.0
        for (match in macroMarkerRegex.findAll(rawPayload)) {
            val ms = match.groupValues.getOrNull(1)?.toLongOrNull() ?: continue
            val score = match.groupValues.getOrNull(2)?.toDoubleOrNull() ?: continue
            if (score > bestScore) {
                bestScore = score
                bestMs = ms
            }
        }
        if (bestMs != null && bestScore >= 0.35 && bestMs > 0L) {
            return bestMs
        }

        return null
    }

    fun getCachedHeatmapData(videoId: String): VideoHeatmapData? {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return null
        return heatmapCache[cleanId]
    }

    fun getCachedMostReplayedMs(videoId: String): Long? {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return null
        return mostReplayedCache[cleanId] ?: heatmapCache[cleanId]?.peakPositionMs
    }

    fun putCachedHeatmapData(videoId: String, data: VideoHeatmapData) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return
        heatmapCache[cleanId] = data
        data.peakPositionMs?.takeIf { it > 0L }?.let { mostReplayedCache[cleanId] = it }
    }

    suspend fun fetchVideoHeatmapData(videoId: String): VideoHeatmapData? = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return@withContext null
        heatmapCache[cleanId]?.let { return@withContext it }

        val fromNextApi = runCatching {
            val clientObj = JSONObject().apply {
                put("clientName", "WEB")
                put("clientVersion", "2.20250317.01.00")
                put("hl", "ar")
                put("gl", "IQ")
            }
            val payload = JSONObject().apply {
                put("videoId", cleanId)
                put("context", JSONObject().apply { put("client", clientObj) })
            }.toString()
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/next?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", ANDROID_CHROME_UA)
                .header("X-YouTube-Client-Name", "1")
                .header("X-YouTube-Client-Version", "2.20250317.01.00")
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/watch?v=$cleanId")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    parseHeatmapData(resp.body?.string().orEmpty())
                } else null
            }
        }.getOrNull()

        if (fromNextApi != null) {
            heatmapCache[cleanId] = fromNextApi
            fromNextApi.peakPositionMs?.takeIf { it > 0L }?.let { mostReplayedCache[cleanId] = it }
            return@withContext fromNextApi
        }

        val fromWatchHtml = runCatching {
            val req = Request.Builder()
                .url("https://www.youtube.com/watch?v=$cleanId&hl=ar")
                .header("User-Agent", ANDROID_CHROME_UA)
                .header("Accept-Language", "ar,en;q=0.9")
                .header("Cookie", "CONSENT=YES+cb.20210328-17-p0.en+FX+999; SOCS=CAI")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    parseHeatmapData(resp.body?.string().orEmpty())
                } else null
            }
        }.getOrNull()

        if (fromWatchHtml != null) {
            heatmapCache[cleanId] = fromWatchHtml
            fromWatchHtml.peakPositionMs?.takeIf { it > 0L }?.let { mostReplayedCache[cleanId] = it }
            return@withContext fromWatchHtml
        }

        null
    }

    suspend fun fetchMostReplayedTimestampMs(videoId: String): Long? = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return@withContext null
        mostReplayedCache[cleanId]?.let { return@withContext it }
        fetchVideoHeatmapData(cleanId)?.peakPositionMs?.takeIf { it > 0L }?.let { peak ->
            mostReplayedCache[cleanId] = peak
            return@withContext peak
        }
        null
    }

    private fun fetchWatchPagePlayerJson(videoId: String): JSONObject? {
        return try {
            val req = Request.Builder()
                .url("https://m.youtube.com/watch?v=$videoId&hl=ar")
                .header("User-Agent", MOBILE_SAFARI_UA)
                .header("Accept-Language", "ar,en;q=0.9")
                .header("Cookie", buildMergedWebCookieHeader())
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val html = resp.body?.string() ?: return null
                extractBootstrapFromHtml(html)
                parseHeatmapData(html)?.let { data ->
                    heatmapCache[videoId] = data
                    data.peakPositionMs?.takeIf { it > 0L }?.let { mostReplayedCache[videoId] = it }
                }
                val marker = "ytInitialPlayerResponse"
                val markerIdx = html.indexOf(marker)
                if (markerIdx == -1) return null
                val braceStart = html.indexOf('{', markerIdx)
                if (braceStart == -1) return null
                var depth = 0
                var inString = false
                var escaped = false
                for (i in braceStart until html.length) {
                    val ch = html[i]
                    if (escaped) {
                        escaped = false
                        continue
                    }
                    if (ch == '\\' && inString) {
                        escaped = true
                        continue
                    }
                    if (ch == '"') {
                        inString = !inString
                        continue
                    }
                    if (!inString) {
                        if (ch == '{') depth++
                        else if (ch == '}') {
                            depth--
                            if (depth == 0) {
                                val jsonStr = html.substring(braceStart, i + 1)
                                return JSONObject(jsonStr)
                            }
                        }
                    }
                }
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryPipedEndpoint(
        apiUrl: String,
        videoId: String,
        originalPageUrl: String,
        isShortHint: Boolean,
        preferredQuality: PreferredQuality,
        silentFallback: String,
        defaultThumb: String,
        verifyNetworkStream: Boolean,
        requireVideoTrack: Boolean = false,
        audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
        clientTag: String = "piped",
        targetHeightPx: Int? = null,
        onUnverifiedCandidate: ((ResolvedStreamResult, Boolean) -> Unit)? = null,
        preferProgressiveSafe: Boolean = false,
        downloadMode: DownloadTargetMode = DownloadTargetMode.NONE
    ): ResolvedStreamResult? {
        return try {
            val req = Request.Builder()
                .url(apiUrl)
                .header("User-Agent", ANDROID_CHROME_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = JSONObject(resp.body?.string() ?: return null)
                val title = json.optString("title").takeIf { it.isNotBlank() }
                val uploader = json.optString("uploader").takeIf { it.isNotBlank() }
                val uploaderUrl = json.optString("uploaderUrl")
                val handle = extractHandleFromPath(uploaderUrl)
                val thumb = json.optString("thumbnailUrl").takeIf { it.startsWith("http") } ?: defaultThumb
                val dur = json.optInt("duration", 0)
                val headers = mapOf("User-Agent" to ANDROID_CHROME_UA)

                val muxedVideoCandidates = mutableListOf<StreamFormatCandidate>()
                val adaptiveVideoCandidates = mutableListOf<StreamFormatCandidate>()
                val streams = json.optJSONArray("videoStreams")
                if (streams != null) {
                    for (i in 0 until streams.length()) {
                        val st = streams.optJSONObject(i) ?: continue
                        val resolvedUrl = resolveRelativeUrl(apiUrl, st.optString("url")) ?: continue
                        if (isStreamUrlExpired(resolvedUrl) || isStreamUrlFailed(resolvedUrl)) continue
                        val rawWidth = st.optInt("width", 0)
                        val rawHeight = st.optInt("height", 0)
                        val height = normalizeResolutionHeight(
                            widthPx = rawWidth,
                            heightPx = rawHeight,
                            qualityLabel = st.optString("quality")
                        )
                        val rawMime = st.optString("mimeType", "video/mp4")
                        val cand = StreamFormatCandidate(
                            url = resolvedUrl,
                            heightPx = height,
                            bitrateBps = st.optLong("bitrate", 0L),
                            mimeType = rawMime.substringBefore(";"),
                            widthPx = rawWidth,
                            codecHint = st.optString("codec").ifBlank { rawMime },
                            fps = st.optInt("fps", 0)
                        )
                        if (!st.optBoolean("videoOnly", true)) {
                            muxedVideoCandidates.add(cand)
                        } else {
                            adaptiveVideoCandidates.add(cand)
                        }
                    }
                }

                val audioCandidates = mutableListOf<StreamFormatCandidate>()
                val audioStreams = json.optJSONArray("audioStreams")
                if (audioStreams != null) {
                    for (i in 0 until audioStreams.length()) {
                        val st = audioStreams.optJSONObject(i) ?: continue
                        val resolvedUrl = resolveRelativeUrl(apiUrl, st.optString("url")) ?: continue
                        if (isStreamUrlExpired(resolvedUrl) || isStreamUrlFailed(resolvedUrl)) continue
                        audioCandidates.add(
                            StreamFormatCandidate(
                                url = resolvedUrl,
                                heightPx = 0,
                                bitrateBps = st.optLong("bitrate", 128_000L),
                                mimeType = st.optString("mimeType", "audio/mp4").substringBefore(";")
                            )
                        )
                    }
                }

                val hls = if (downloadMode == DownloadTargetMode.NONE) {
                    resolveRelativeUrl(apiUrl, json.optString("hls"))
                        ?.takeIf { !isStreamUrlExpired(it) && !isStreamUrlFailed(it) }
                        ?.let {
                            StreamFormatCandidate(
                                url = it,
                                heightPx = targetHeightPx ?: preferredQuality.maxHeightPx,
                                mimeType = "application/x-mpegurl"
                            )
                        }
                } else {
                    null
                }

                selectPlayableFromCandidatePools(
                    videoId = videoId,
                    originalPageUrl = originalPageUrl,
                    isShortHint = isShortHint,
                    progressiveCandidates = muxedVideoCandidates,
                    adaptiveVideoCandidates = adaptiveVideoCandidates,
                    audioCandidates = audioCandidates,
                    hlsUrl = hls,
                    cachedHlsHeights = emptyList(),
                    headers = headers,
                    title = title,
                    author = uploader,
                    handle = handle,
                    thumb = thumb,
                    durationSec = dur,
                    clientTag = clientTag,
                    preferredQuality = preferredQuality,
                    targetHeightPx = targetHeightPx,
                    preferHls = downloadMode == DownloadTargetMode.NONE && hls != null && targetHeightPx == null,
                    verifyNetworkStream = verifyNetworkStream,
                    requireVideoTrack = requireVideoTrack,
                    audioDownloadQuality = audioDownloadQuality,
                    onUnverifiedFallback = onUnverifiedCandidate,
                    preferProgressiveSafe = preferProgressiveSafe,
                    downloadMode = downloadMode
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Piped fallback failed ($apiUrl): ${e.message}")
            null
        }
    }

    private fun queryInvidiousEndpoint(
        apiUrl: String,
        videoId: String,
        originalPageUrl: String,
        isShortHint: Boolean,
        preferredQuality: PreferredQuality,
        silentFallback: String,
        defaultThumb: String,
        verifyNetworkStream: Boolean,
        requireVideoTrack: Boolean = false,
        audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
        clientTag: String = "invidious",
        targetHeightPx: Int? = null,
        onUnverifiedCandidate: ((ResolvedStreamResult, Boolean) -> Unit)? = null,
        preferProgressiveSafe: Boolean = false,
        downloadMode: DownloadTargetMode = DownloadTargetMode.NONE
    ): ResolvedStreamResult? {
        return try {
            val req = Request.Builder()
                .url(apiUrl)
                .header("User-Agent", ANDROID_CHROME_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = JSONObject(resp.body?.string() ?: return null)
                val title = json.optString("title").takeIf { it.isNotBlank() }
                val author = json.optString("author").takeIf { it.isNotBlank() }
                val authorUrl = json.optString("authorUrl")
                val handle = extractHandleFromPath(authorUrl)
                val dur = json.optInt("lengthSeconds", 0)
                val headers = mapOf("User-Agent" to ANDROID_CHROME_UA)

                val videoCandidates = mutableListOf<StreamFormatCandidate>()
                val formats = json.optJSONArray("formatStreams")
                if (formats != null) {
                    for (i in 0 until formats.length()) {
                        val fmt = formats.optJSONObject(i) ?: continue
                        val resolvedUrl = resolveRelativeUrl(apiUrl, fmt.optString("url")) ?: continue
                        if (isStreamUrlExpired(resolvedUrl) || isStreamUrlFailed(resolvedUrl)) continue
                        val rawMime = fmt.optString("type", "video/mp4")
                        val height = normalizeResolutionHeight(
                            qualityLabel = fmt.optString("resolution").ifBlank { fmt.optString("qualityLabel") }
                        )
                        videoCandidates.add(
                            StreamFormatCandidate(
                                url = resolvedUrl,
                                heightPx = height,
                                mimeType = rawMime.substringBefore(";"),
                                codecHint = rawMime,
                                fps = fmt.optInt("fps", 0)
                            )
                        )
                    }
                }

                val adaptiveFormatsArr = json.optJSONArray("adaptiveFormats")
                val audioCandidates = mutableListOf<StreamFormatCandidate>()
                val adaptiveVideoCandidates = mutableListOf<StreamFormatCandidate>()
                if (adaptiveFormatsArr != null) {
                    for (i in 0 until adaptiveFormatsArr.length()) {
                        val fmt = adaptiveFormatsArr.optJSONObject(i) ?: continue
                        val resolvedUrl = resolveRelativeUrl(apiUrl, fmt.optString("url")) ?: continue
                        if (isStreamUrlExpired(resolvedUrl) || isStreamUrlFailed(resolvedUrl)) continue
                        val rawMime = fmt.optString("type", fmt.optString("mimeType"))
                        val mime = rawMime.substringBefore(";")
                        if (mime.startsWith("audio/", ignoreCase = true)) {
                            audioCandidates.add(
                                StreamFormatCandidate(
                                    url = resolvedUrl,
                                    heightPx = 0,
                                    bitrateBps = fmt.optLong("bitrate", 128_000L),
                                    mimeType = mime
                                )
                            )
                        } else if (mime.isBlank() || mime.startsWith("video/", ignoreCase = true)) {
                            val sizeStr = fmt.optString("size")
                            val sizeW = sizeStr.substringBefore("x", "").toIntOrNull() ?: 0
                            val sizeH = sizeStr.substringAfter("x", "").toIntOrNull() ?: 0
                            val height = normalizeResolutionHeight(
                                widthPx = sizeW,
                                heightPx = sizeH,
                                qualityLabel = fmt.optString("resolution").ifBlank { fmt.optString("qualityLabel") }
                            )
                            adaptiveVideoCandidates.add(
                                StreamFormatCandidate(
                                    url = resolvedUrl,
                                    heightPx = height,
                                    bitrateBps = fmt.optLong("bitrate", 500_000L),
                                    mimeType = mime.ifBlank { "video/mp4" },
                                    widthPx = sizeW,
                                    codecHint = rawMime,
                                    fps = fmt.optInt("fps", 0)
                                )
                            )
                        }
                    }
                }

                val hls = if (downloadMode == DownloadTargetMode.NONE) {
                    resolveRelativeUrl(apiUrl, json.optString("hlsUrl"))
                        ?.takeIf { !isStreamUrlExpired(it) && !isStreamUrlFailed(it) }
                        ?.let {
                            StreamFormatCandidate(
                                url = it,
                                heightPx = targetHeightPx ?: preferredQuality.maxHeightPx,
                                mimeType = "application/x-mpegurl"
                            )
                        }
                } else {
                    null
                }

                selectPlayableFromCandidatePools(
                    videoId = videoId,
                    originalPageUrl = originalPageUrl,
                    isShortHint = isShortHint,
                    progressiveCandidates = videoCandidates,
                    adaptiveVideoCandidates = adaptiveVideoCandidates,
                    audioCandidates = audioCandidates,
                    hlsUrl = hls,
                    cachedHlsHeights = emptyList(),
                    headers = headers,
                    title = title,
                    author = author,
                    handle = handle,
                    thumb = defaultThumb,
                    durationSec = dur,
                    clientTag = clientTag,
                    preferredQuality = preferredQuality,
                    targetHeightPx = targetHeightPx,
                    preferHls = downloadMode == DownloadTargetMode.NONE && hls != null && targetHeightPx == null,
                    verifyNetworkStream = verifyNetworkStream,
                    requireVideoTrack = requireVideoTrack,
                    audioDownloadQuality = audioDownloadQuality,
                    onUnverifiedFallback = onUnverifiedCandidate,
                    preferProgressiveSafe = preferProgressiveSafe,
                    downloadMode = downloadMode
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Invidious fallback failed ($apiUrl): ${e.message}")
            null
        }
    }

    private fun extractCandidatesFromArray(arr: JSONArray?, audioOnly: Boolean): List<StreamFormatCandidate> {
        if (arr == null) return emptyList()
        val list = mutableListOf<StreamFormatCandidate>()
        for (i in 0 until arr.length()) {
            val fmt = arr.optJSONObject(i) ?: continue
            if (fmt.has("drmFamilies") || fmt.optBoolean("isDrm", false)) continue
            val url = fmt.optString("url")
                .replace("\\u0026", "&")
                .replace("\\/", "/")
                .replace("&amp;", "&")
                .trim()
            if (!url.startsWith("http") ||
                isStreamUrlExpired(url) ||
                isStreamUrlFailed(url) ||
                HeadlessWebStreamExtractor.isYouTubeSabrUmpUrl(url)
            ) continue
            val rawMime = fmt.optString("mimeType").ifBlank { fmt.optString("type") }
            if (rawMime.contains("drm", ignoreCase = true)) continue
            val mime = rawMime.substringBefore(";")
            if (audioOnly) {
                if (mime.startsWith("audio/", ignoreCase = true)) {
                    list.add(
                        StreamFormatCandidate(
                            url = url,
                            heightPx = 0,
                            bitrateBps = fmt.optLong("bitrate", 128_000L),
                            mimeType = mime,
                            codecHint = rawMime
                        )
                    )
                }
            } else {
                val isVideoMime = mime.isBlank() || mime.startsWith("video/", ignoreCase = true)
                if (isVideoMime) {
                    val width = fmt.optInt("width", 0)
                    val rawHeight = fmt.optInt("height", 0)
                    val qLabel = fmt.optString("qualityLabel").ifBlank { fmt.optString("quality") }
                    val normalizedHeight = normalizeResolutionHeight(
                        widthPx = width,
                        heightPx = rawHeight,
                        qualityLabel = qLabel
                    )
                    list.add(
                        StreamFormatCandidate(
                            url = url,
                            heightPx = normalizedHeight,
                            bitrateBps = fmt.optLong("bitrate", 500_000L),
                            mimeType = mime.ifBlank { "video/mp4" },
                            widthPx = width,
                            codecHint = rawMime,
                            fps = fmt.optInt("fps", 0)
                        )
                    )
                }
            }
        }
        return list
    }

    private fun parseQualityHeightOrZero(label: String): Int {
        val clean = label.trim().lowercase()
        if (clean.isBlank()) return 0
        Regex("""(\d{3,5})\s*[x×]\s*(\d{3,5})""").find(clean)?.let { m ->
            val a = m.groupValues[1].toIntOrNull() ?: 0
            val b = m.groupValues[2].toIntOrNull() ?: 0
            val shortSide = minOf(a, b)
            if (shortSide >= 100) return snapStandardHeight(shortSide)
        }
        Regex("""(\d{3,4})\s*p""").find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { p ->
            if (p >= 100) return snapStandardHeight(p)
        }
        when {
            clean.contains("8k") || clean.contains("hd4320") -> return 4320
            clean.contains("4k") || clean.contains("hd2160") || clean.contains("highres") -> return 2160
            clean.contains("2k") || clean.contains("hd1440") -> return 1440
            clean.contains("hd1080") || clean.contains("fhd") -> return 1080
            clean.contains("hd720") -> return 720
            clean == "large" -> return 480
            clean == "medium" -> return 360
            clean == "small" -> return 240
            clean == "tiny" -> return 144
        }
        val bare = Regex("""^\s*(\d{3,4})\s*$""").find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (bare != null && bare in 100..4450) return snapStandardHeight(bare)
        return 0
    }

    private fun parseQualityHeight(label: String): Int {
        return parseQualityHeightOrZero(label).takeIf { it > 0 } ?: 360
    }

    private fun extractHandleFromPath(pathOrUrl: String?): String? {
        val raw = pathOrUrl?.trim().orEmpty()
        val idx = raw.indexOf("@")
        if (idx == -1) return null
        return raw.substring(idx).substringBefore("/").substringBefore("?").substringBefore("#").takeIf { it.length > 1 }
    }

    private fun fetchYouTubeOEmbedMeta(videoId: String): Triple<String?, String?, String?>? {
        return try {
            val req = Request.Builder()
                .url("https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$videoId&format=json")
                .header("User-Agent", ANDROID_CHROME_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = JSONObject(resp.body?.string() ?: return null)
                val title = json.optString("title").takeIf { it.isNotBlank() }
                val author = json.optString("author_name").takeIf { it.isNotBlank() }
                val authorHandle = extractHandleFromPath(json.optString("author_url"))
                Triple(title, author, authorHandle)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveInstagramStream(url: String, verifyNetworkStream: Boolean): ResolvedStreamResult {
        val cleanUrl = url.substringBefore("?").trimEnd('/') + "/"
        val shortcodeMatch = Regex("""instagram\.com/(?:[^/]+/)?(reel|p|tv)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
            .find(cleanUrl)
        val typeSegment = shortcodeMatch?.groupValues?.getOrNull(1)?.lowercase() ?: "reel"
        val shortcode = shortcodeMatch?.groupValues?.getOrNull(2)
        val canonicalUrl = if (shortcode != null) "https://www.instagram.com/$typeSegment/$shortcode/" else cleanUrl
        val embedCaptioned = if (shortcode != null) {
            "https://www.instagram.com/$typeSegment/$shortcode/embed/captioned/"
        } else {
            "${cleanUrl}embed/captioned/"
        }
        val embedPlain = if (shortcode != null) {
            "https://www.instagram.com/$typeSegment/$shortcode/embed/"
        } else {
            "${cleanUrl}embed/"
        }
        val headers = mapOf(
            "User-Agent" to MOBILE_SAFARI_UA,
            "Referer" to "https://www.instagram.com/"
        )

        var resolvedTitle: String? = null
        var resolvedThumb: String? = null
        var resolvedHandle: String? = Regex("""instagram\.com/([A-Za-z0-9._]+)/(?:reel|p|tv)/""", RegexOption.IGNORE_CASE)
            .find(cleanUrl)?.groupValues?.getOrNull(1)?.let { "@$it" }
            ?: if (cleanUrl.contains("rahmariadh", ignoreCase = true)) "@rahmariadh" else null

        val apiJsonUrl = shortcode?.let { "https://www.instagram.com/p/$it/?__a=1&__d=dis" }
        val graphqlUrl = shortcode?.let {
            "https://www.instagram.com/graphql/query/?query_hash=b3055c01b4b222b8a47dc12b090e4e64&variables=%7B%22shortcode%22%3A%22$it%22%7D"
        }

        // Prioritize login-free embed endpoints + GraphQL/API JSON
        for (target in listOfNotNull(embedCaptioned, apiJsonUrl, graphqlUrl, embedPlain, canonicalUrl)) {
            try {
                val reqBuilder = Request.Builder()
                    .url(target)
                    .header("User-Agent", MOBILE_SAFARI_UA)
                    .header("Referer", "https://www.instagram.com/")
                if (target.contains("__a=1") || target.contains("graphql/query")) {
                    reqBuilder
                        .header("X-IG-App-ID", "936619743392459")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header("Accept", "application/json, text/plain, */*")
                } else {
                    reqBuilder.header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                }
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    val rawBody = resp.body?.string() ?: ""
                    if (rawBody.isBlank()) return@use

                    if (resolvedTitle == null) {
                        resolvedTitle = extractMetaContent(rawBody, "og:title")
                    }
                    if (resolvedThumb == null) {
                        resolvedThumb = extractMetaContent(rawBody, "og:image")
                    }
                    if (resolvedHandle == null) {
                        val handleMatch = Regex("""(@[A-Za-z0-9._]{2,})""").find(resolvedTitle.orEmpty())
                        resolvedHandle = handleMatch?.groupValues?.getOrNull(1)
                    }

                    // Normalize double-escaped script/JSON strings inside /embed/captioned/ HTML
                    val normalizedBody = rawBody
                        .replace("\\\\/", "/")
                        .replace("\\\"", "\"")
                        .replace("\\/", "/")
                        .replace("\\u0026", "&")
                        .replace("&amp;", "&")

                    val jsonVideoMatches = Regex(""""(?:video_url|playback_url|url)"\s*:\s*"(https:[^"]+(?:\.mp4|cdninstagram|fbcdn)[^"]*)"""")
                        .findAll(normalizedBody)
                        .map { it.groupValues[1] }
                        .toList()
                    val cdnMp4Matches = Regex("""(https://[^"'\s<>\\]+\.(?:cdninstagram\.com|fbcdn\.net)/[^"'\s<>\\]*\.mp4[^"'\s<>\\]*)""")
                        .findAll(normalizedBody)
                        .map { it.groupValues[1] }
                        .toList()
                    val candidates = (listOfNotNull(
                        extractMetaContent(rawBody, "og:video:secure_url"),
                        extractMetaContent(rawBody, "og:video"),
                        extractRegexGroup(normalizedBody, Regex(""""video_url"\s*:\s*"(https:[^"]+)"""")),
                        extractRegexGroup(normalizedBody, Regex(""""playback_url"\s*:\s*"(https:[^"]+)"""")),
                        extractRegexGroup(normalizedBody, Regex(""""contentUrl"\s*:\s*"(https:[^"]+\.mp4[^"]*)"""")),
                        extractRegexGroup(normalizedBody, Regex("""<video[^>]+src=["'](https:[^"']+)["']""", RegexOption.IGNORE_CASE)),
                        extractRegexGroup(normalizedBody, Regex("""(https?:[^"'\s<>]+\.mp4[^"'\s<>]*)"""))
                    ) + jsonVideoMatches + cdnMp4Matches).distinct()

                    for (candidate in candidates) {
                        if (isDirectMediaUri(candidate) && (!verifyNetworkStream || verifyDirectPlayableStream(candidate, headers))) {
                            return ResolvedStreamResult(
                                streamUrl = candidate,
                                downloadVideoUrl = candidate,
                                downloadAudioUrl = candidate,
                                pageUrl = canonicalUrl,
                                fallbackEmbedUrl = embedCaptioned,
                                snifferUrl = embedCaptioned,
                                requestHeaders = headers,
                                title = resolvedTitle ?: "ريلز إنستغرام",
                                thumbnailUrl = resolvedThumb,
                                platformLabel = resolvedHandle?.let { "انستغرام • $it" } ?: "انستغرام",
                                channelName = resolvedHandle ?: "انستغرام",
                                channelHandle = resolvedHandle,
                                isShort = true,
                                isDirectVerified = true
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Instagram resolution error ($target): ${e.message}")
            }
        }

        return ResolvedStreamResult(
            streamUrl = null,
            pageUrl = canonicalUrl,
            fallbackEmbedUrl = embedCaptioned,
            snifferUrl = embedCaptioned,
            requestHeaders = headers,
            title = resolvedTitle ?: "ريلز إنستغرام",
            thumbnailUrl = resolvedThumb,
            platformLabel = resolvedHandle?.let { "انستغرام • $it" } ?: "انستغرام",
            channelName = resolvedHandle ?: "انستغرام",
            channelHandle = resolvedHandle,
            isShort = true,
            isDirectVerified = false
        )
    }

    private suspend fun resolveTikTokStream(
        url: String,
        preferredQuality: PreferredQuality,
        verifyNetworkStream: Boolean,
        targetHeightPx: Int? = null
    ): ResolvedStreamResult = coroutineScope {
        var resolvedTitle: String? = null
        var resolvedThumb: String? = null
        var resolvedAuthor: String? = null
        var resolvedHandle: String? = extractHandleFromPath(url)
        val headers = mapOf(
            "User-Agent" to ANDROID_CHROME_UA,
            "Referer" to "https://www.tiktok.com/"
        )
        val tiktokId = Regex("""/video/(\d+)""").find(url)?.groupValues?.getOrNull(1)
        val embedFallback = if (!tiktokId.isNullOrBlank()) {
            "https://www.tiktok.com/embed/v2/$tiktokId"
        } else {
            url
        }

        val oembedDeferred = async {
            try {
                val encoded = URLEncoder.encode(url, "UTF-8")
                val oembedReq = Request.Builder()
                    .url("https://www.tiktok.com/oembed?url=$encoded")
                    .header("User-Agent", ANDROID_CHROME_UA)
                    .build()
                client.newCall(oembedReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        JSONObject(resp.body?.string() ?: "{}")
                    } else null
                }
            } catch (_: Exception) { null }
        }

        try {
            val encoded = URLEncoder.encode(url, "UTF-8")
            val req = Request.Builder()
                .url("https://www.tikwm.com/api/?url=$encoded")
                .header("User-Agent", ANDROID_CHROME_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    val data = json.optJSONObject("data")
                    if (data != null) {
                        val hdUrl = data.optString("hdplay").takeIf { it.startsWith("http") }
                        val playUrl = data.optString("play").takeIf { it.startsWith("http") }
                        val musicUrl = data.optString("music").takeIf { it.startsWith("http") }
                        val desiredH = targetHeightPx?.takeIf { it > 0 } ?: preferredQuality.maxHeightPx
                        val orderedUrls = if (desiredH <= 480 || preferredQuality == PreferredQuality.DATA_SAVER) {
                            listOfNotNull(playUrl, hdUrl)
                        } else {
                            listOfNotNull(hdUrl, playUrl)
                        }
                        val chosenPlay = orderedUrls.firstOrNull { candidate ->
                            isDirectMediaUri(candidate) && (!verifyNetworkStream || verifyDirectPlayableStream(candidate, headers))
                        }

                        val title = data.optString("title").takeIf { it.isNotBlank() }
                        val cover = data.optString("cover").takeIf { it.startsWith("http") }
                        val authorObj = data.optJSONObject("author")
                        val nickname = authorObj?.optString("nickname")?.takeIf { it.isNotBlank() }
                        val uniqueId = authorObj?.optString("unique_id")?.takeIf { it.isNotBlank() }
                        val handle = uniqueId?.let { "@${it.removePrefix("@")}" } ?: resolvedHandle
                        val dur = data.optInt("duration", 0)
                        if (chosenPlay != null) {
                            return@coroutineScope ResolvedStreamResult(
                                streamUrl = chosenPlay,
                                downloadVideoUrl = chosenPlay,
                                downloadAudioUrl = musicUrl ?: chosenPlay,
                                audioMimeType = if (musicUrl != null) "audio/mpeg" else "video/mp4",
                                pageUrl = url,
                                fallbackEmbedUrl = embedFallback,
                                requestHeaders = headers,
                                title = title ?: "فيديو تيك توك",
                                thumbnailUrl = cover,
                                platformLabel = nickname ?: "تيك توك",
                                channelName = nickname ?: handle ?: "تيك توك",
                                channelHandle = handle,
                                isShort = true,
                                durationSeconds = dur,
                                isDirectVerified = true
                            )
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "TikTok resolution error: ${e.message}")
        }

        val oembedJson = runCatching { oembedDeferred.await() }.getOrNull()
        if (oembedJson != null) {
            resolvedTitle = oembedJson.optString("title").takeIf { it.isNotBlank() }
            resolvedThumb = oembedJson.optString("thumbnail_url").takeIf { it.startsWith("http") }
            resolvedAuthor = oembedJson.optString("author_name").takeIf { it.isNotBlank() }
            val uniqueId = oembedJson.optString("author_unique_id").takeIf { it.isNotBlank() }
            if (uniqueId != null) resolvedHandle = "@${uniqueId.removePrefix("@")}"
        }

        ResolvedStreamResult(
            streamUrl = null,
            pageUrl = url,
            fallbackEmbedUrl = embedFallback,
            snifferUrl = embedFallback,
            requestHeaders = headers,
            title = resolvedTitle ?: "فيديو تيك توك",
            thumbnailUrl = resolvedThumb,
            platformLabel = resolvedAuthor ?: "تيك توك",
            channelName = resolvedAuthor ?: resolvedHandle ?: "تيك توك",
            channelHandle = resolvedHandle,
            isShort = true,
            isDirectVerified = false
        )
    }

    private fun resolveRedirectTarget(url: String): String? {
        val unwrapped = LinkValidator.unwrapRedirectWrapperUrl(url)
        if (unwrapped != url.trim()) return unwrapped
        return try {
            val req = Request.Builder()
                .url(unwrapped)
                .header("User-Agent", ANDROID_CHROME_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                val landed = resp.request.url.toString().takeIf { it.startsWith("http") } ?: return@use null
                val cleanLanded = LinkValidator.unwrapRedirectWrapperUrl(landed)
                if (cleanLanded != unwrapped) return@use cleanLanded
                val body = resp.body?.string().orEmpty()
                val jsOrMetaRedirect = Regex("""(?:URL=|location\.replace\(['"]|href=['"])(https?://[^"'\s>]+)""", RegexOption.IGNORE_CASE)
                    .find(body)?.groupValues?.getOrNull(1)?.replace("&amp;", "&")
                jsOrMetaRedirect?.let { LinkValidator.unwrapRedirectWrapperUrl(it) } ?: cleanLanded
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveFacebookStream(
        url: String,
        preferredQuality: PreferredQuality,
        verifyNetworkStream: Boolean,
        targetHeightPx: Int? = null
    ): ResolvedStreamResult {
        val headers = mapOf(
            "User-Agent" to ANDROID_CHROME_UA,
            "Referer" to "https://www.facebook.com/"
        )
        val encoded = runCatching { URLEncoder.encode(url, "UTF-8") }.getOrDefault(url)
        val embedFallback = "https://www.facebook.com/plugins/video.php?href=$encoded&show_text=0&autoplay=1"
        var resolvedTitle: String? = null
        var resolvedThumb: String? = null

        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", ANDROID_CHROME_UA)
                .header("Accept-Language", "ar,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                val html = resp.body?.string().orEmpty()
                resolvedTitle = extractMetaContent(html, "og:title") ?: "فيديو فيسبوك"
                resolvedThumb = extractMetaContent(html, "og:image")
                val hd = extractRegexGroup(html, Regex(""""browser_native_hd_url"\s*:\s*"(https:[^"]+)""""))
                    ?: extractRegexGroup(html, Regex(""""playable_url_quality_hd"\s*:\s*"(https:[^"]+)""""))
                val sd = extractRegexGroup(html, Regex(""""browser_native_sd_url"\s*:\s*"(https:[^"]+)""""))
                    ?: extractRegexGroup(html, Regex(""""playable_url"\s*:\s*"(https:[^"]+)""""))
                val og = extractMetaContent(html, "og:video:secure_url")
                    ?: extractMetaContent(html, "og:video")

                val desiredH = targetHeightPx?.takeIf { it > 0 } ?: preferredQuality.maxHeightPx
                val ordered = if (desiredH <= 480 || preferredQuality == PreferredQuality.DATA_SAVER) {
                    listOfNotNull(sd, og, hd)
                } else {
                    listOfNotNull(hd, og, sd)
                }.map {
                    it.replace("\\u0026", "&").replace("\\/", "/").replace("&amp;", "&")
                }.distinct()

                for (cleaned in ordered) {
                    if (isDirectMediaUri(cleaned) && (!verifyNetworkStream || verifyDirectPlayableStream(cleaned, headers))) {
                        return ResolvedStreamResult(
                            streamUrl = cleaned,
                            downloadVideoUrl = cleaned,
                            downloadAudioUrl = cleaned,
                            pageUrl = url,
                            fallbackEmbedUrl = embedFallback,
                            requestHeaders = headers,
                            title = resolvedTitle,
                            thumbnailUrl = resolvedThumb,
                            platformLabel = "فيسبوك",
                            channelName = "فيسبوك",
                            isShort = url.contains("/reel/", ignoreCase = true),
                            isDirectVerified = true
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Facebook resolution error: ${e.message}")
        }

        return ResolvedStreamResult(
            streamUrl = null,
            pageUrl = url,
            fallbackEmbedUrl = embedFallback,
            snifferUrl = embedFallback,
            requestHeaders = headers,
            title = resolvedTitle ?: "فيديو فيسبوك",
            thumbnailUrl = resolvedThumb,
            platformLabel = "فيسبوك",
            channelName = "فيسبوك",
            isShort = url.contains("/reel/", ignoreCase = true),
            isDirectVerified = false
        )
    }

    private fun resolveGenericWebVideo(
        url: String,
        verifyNetworkStream: Boolean,
        preferredQuality: PreferredQuality = PreferredQuality.HIGH,
        targetHeightPx: Int? = null
    ): ResolvedStreamResult {
        val headers = mapOf("User-Agent" to ANDROID_CHROME_UA, "Referer" to url)
        var resolvedTitle: String? = null
        var resolvedThumb: String? = null
        val desiredH = targetHeightPx?.takeIf { it > 0 } ?: preferredQuality.maxHeightPx
        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", ANDROID_CHROME_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                val contentType = resp.header("Content-Type")?.lowercase() ?: ""
                if (contentType.startsWith("video/") || contentType.startsWith("audio/") || contentType.contains("mpegurl")) {
                    val directUrl = resp.request.url.toString()
                    val isHls = contentType.contains("mpegurl") || isHlsStreamUrl(directUrl)
                    val isDirectDl = !isHls
                    val hlsHeights = if (isHls) {
                        parseHlsMasterHeights(runCatching { resp.peekBody(16_384).string() }.getOrDefault(""))
                    } else emptyList()
                    val actualH = if (hlsHeights.isNotEmpty()) {
                        hlsHeights.filter { it <= desiredH }.maxOrNull() ?: hlsHeights.minOrNull() ?: 0
                    } else 0
                    return ResolvedStreamResult(
                        streamUrl = directUrl,
                        downloadVideoUrl = if (isDirectDl) directUrl else null,
                        downloadAudioUrl = if (isDirectDl) directUrl else null,
                        videoMimeType = if (isHls) "application/x-mpegurl" else "video/mp4",
                        selectedQualityLabel = if (actualH > 0) "${actualH}p" else "HD",
                        pageUrl = url,
                        requestHeaders = headers,
                        platformLabel = "بث مباشر",
                        isDirectVerified = true,
                        actualHeightPx = actualH,
                        availableQualityHeights = hlsHeights,
                        supportsAdaptiveSwitch = isHls && hlsHeights.size > 1
                    )
                }
                val html = resp.body?.string() ?: ""
                resolvedTitle = extractMetaContent(html, "og:title")
                    ?: extractRegexGroup(html, Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE))?.trim()
                resolvedThumb = resolveRelativeUrl(url, extractMetaContent(html, "og:image"))
                val baseUri = resp.request.url.toString()
                val candidates = listOfNotNull(
                    extractMetaContent(html, "og:video:secure_url"),
                    extractMetaContent(html, "og:video"),
                    extractMetaContent(html, "twitter:player:stream"),
                    extractRegexGroup(html, Regex(""""contentUrl"\s*:\s*"(https?://[^"]+)"""")),
                    extractRegexGroup(html, Regex("""<(?:video|source)[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)),
                    extractRegexGroup(html, Regex("""(https?://[^\s"'<>]+\.(?:mp4|m3u8|webm)(?:\?[^\s"'<>]*)?)"""))
                ).mapNotNull { rawCandidate ->
                    val unescaped = rawCandidate.replace("\\u0026", "&").replace("\\/", "/").replace("&amp;", "&")
                    resolveRelativeUrl(baseUri, unescaped)
                }.distinct()

                for (cleanVideo in candidates) {
                    if (!isDirectMediaUri(cleanVideo)) continue
                    val probe = if (!verifyNetworkStream) ProbeResult(ProbeOutcome.OK) else probeStreamWithDetails(cleanVideo, headers)
                    if (probe.outcome == ProbeOutcome.OK) {
                        val isHls = isHlsStreamUrl(cleanVideo)
                        val hlsHeights = probe.hlsHeights
                        val actualH = if (hlsHeights.isNotEmpty()) {
                            hlsHeights.filter { it <= desiredH }.maxOrNull() ?: hlsHeights.minOrNull() ?: 0
                        } else 0
                        return ResolvedStreamResult(
                            streamUrl = cleanVideo,
                            downloadVideoUrl = if (!isHls) cleanVideo else null,
                            downloadAudioUrl = if (!isHls) cleanVideo else null,
                            videoMimeType = if (isHls) "application/x-mpegurl" else "video/mp4",
                            selectedQualityLabel = if (actualH > 0) "${actualH}p" else "HD",
                            pageUrl = url,
                            fallbackEmbedUrl = url,
                            snifferUrl = url,
                            requestHeaders = headers,
                            title = resolvedTitle,
                            thumbnailUrl = resolvedThumb,
                            platformLabel = "فيديو ويب",
                            isDirectVerified = true,
                            actualHeightPx = actualH,
                            availableQualityHeights = hlsHeights,
                            supportsAdaptiveSwitch = isHls && hlsHeights.size > 1
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Generic web video extraction failed: ${e.message}")
        }
        return ResolvedStreamResult(
            streamUrl = null,
            pageUrl = url,
            fallbackEmbedUrl = url,
            snifferUrl = url,
            requestHeaders = headers,
            title = resolvedTitle,
            thumbnailUrl = resolvedThumb,
            platformLabel = "الويب",
            isDirectVerified = false
        )
    }

    private fun resolveDailymotionStream(
        url: String,
        preferredQuality: PreferredQuality,
        verifyNetworkStream: Boolean,
        targetHeightPx: Int? = null
    ): ResolvedStreamResult {
        val dmId = Regex("""(?:dailymotion\.com/(?:embed/)?video/|dai\.ly/)([A-Za-z0-9]+)""", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.getOrNull(1)
        if (dmId.isNullOrBlank()) {
            return resolveGenericWebVideo(url, verifyNetworkStream, preferredQuality, targetHeightPx)
        }
        val embedFallback = "https://www.dailymotion.com/embed/video/$dmId?autoplay=1"
        val headers = mapOf(
            "User-Agent" to ANDROID_CHROME_UA,
            "Referer" to "https://www.dailymotion.com/"
        )
        var resolvedTitle: String? = null
        var resolvedThumb: String? = null
        var resolvedOwner: String? = null
        var resolvedDuration = 0
        val desiredHeight = targetHeightPx?.takeIf { it > 0 } ?: preferredQuality.maxHeightPx

        try {
            val req = Request.Builder()
                .url("https://www.dailymotion.com/player/metadata/video/$dmId")
                .header("User-Agent", ANDROID_CHROME_UA)
                .header("Referer", "https://www.dailymotion.com/")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    resolvedTitle = json.optString("title").takeIf { it.isNotBlank() }
                    resolvedOwner = json.optJSONObject("owner")?.optString("screenname")?.takeIf { it.isNotBlank() }
                    resolvedDuration = json.optInt("duration", 0)
                    val posters = json.optJSONObject("posters")
                    resolvedThumb = posters?.optString("720")?.takeIf { it.startsWith("http") }
                        ?: posters?.optString("480")?.takeIf { it.startsWith("http") }
                    val qualities = json.optJSONObject("qualities")
                    if (qualities != null) {
                        val candidateList = mutableListOf<StreamFormatCandidate>()
                        val keys = qualities.keys()
                        while (keys.hasNext()) {
                            val qKey = keys.next()
                            val arr = qualities.optJSONArray(qKey) ?: continue
                            val height = qKey.toIntOrNull()?.let { snapStandardHeight(it) } ?: 0
                            for (i in 0 until arr.length()) {
                                val st = arr.optJSONObject(i) ?: continue
                                val mediaUrl = st.optString("url").takeIf { it.startsWith("http") } ?: continue
                                val mime = st.optString("type", "application/x-mpegurl")
                                candidateList.add(
                                    StreamFormatCandidate(
                                        url = mediaUrl,
                                        heightPx = height,
                                        mimeType = mime
                                    )
                                )
                            }
                        }
                        val explicitHeights = candidateList.map { it.heightPx }.filter { it >= 144 }.distinct().sortedDescending()
                        val ordered = candidateList.sortedWith(
                            compareByDescending<StreamFormatCandidate> {
                                if (targetHeightPx != null && it.heightPx == desiredHeight) 1 else 0
                            }.thenByDescending {
                                if (it.mimeType.contains("mp4", true)) 1 else 0
                            }.thenByDescending {
                                if (it.heightPx in 1..desiredHeight) it.heightPx else -it.heightPx
                            }
                        )
                        for (candidate in ordered) {
                            val isHls = isHlsStreamUrl(candidate.url) || candidate.mimeType.contains("mpegurl", true)
                            val probe = if (!verifyNetworkStream) ProbeResult(ProbeOutcome.OK) else probeStreamWithDetails(candidate.url, headers)
                            if (probe.outcome == ProbeOutcome.OK) {
                                val mergedHeights = (explicitHeights + probe.hlsHeights).filter { it >= 144 }.distinct().sortedDescending()
                                val effectiveH = if (isHls) {
                                    mergedHeights.filter { it <= desiredHeight }.maxOrNull() ?: mergedHeights.minOrNull() ?: candidate.heightPx
                                } else {
                                    candidate.heightPx.takeIf { it >= 144 } ?: desiredHeight
                                }
                                return ResolvedStreamResult(
                                    streamUrl = candidate.url,
                                    downloadVideoUrl = if (!isHls) candidate.url else null,
                                    downloadAudioUrl = if (!isHls) candidate.url else null,
                                    videoMimeType = if (isHls) "application/x-mpegurl" else "video/mp4",
                                    selectedQualityLabel = if (effectiveH > 0) "${effectiveH}p" else "HD",
                                    pageUrl = url,
                                    fallbackEmbedUrl = embedFallback,
                                    snifferUrl = url,
                                    requestHeaders = headers,
                                    title = resolvedTitle ?: "فيديو Dailymotion",
                                    thumbnailUrl = resolvedThumb,
                                    platformLabel = resolvedOwner?.let { "Dailymotion • $it" } ?: "Dailymotion",
                                    channelName = resolvedOwner ?: "Dailymotion",
                                    isShort = resolvedDuration in 1..60,
                                    durationSeconds = resolvedDuration,
                                    isDirectVerified = true,
                                    actualHeightPx = effectiveH,
                                    availableQualityHeights = mergedHeights.ifEmpty { listOfNotNull(effectiveH.takeIf { it >= 144 }) },
                                    supportsAdaptiveSwitch = isHls && mergedHeights.size > 1
                                )
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Dailymotion resolution error: ${e.message}")
        }

        return ResolvedStreamResult(
            streamUrl = null,
            pageUrl = url,
            fallbackEmbedUrl = embedFallback,
            snifferUrl = url,
            requestHeaders = headers,
            title = resolvedTitle ?: "فيديو Dailymotion",
            thumbnailUrl = resolvedThumb,
            platformLabel = "Dailymotion",
            channelName = resolvedOwner ?: "Dailymotion",
            isShort = resolvedDuration in 1..60,
            durationSeconds = resolvedDuration,
            isDirectVerified = false
        )
    }

    private fun resolveVimeoStream(
        url: String,
        preferredQuality: PreferredQuality,
        verifyNetworkStream: Boolean,
        targetHeightPx: Int? = null
    ): ResolvedStreamResult {
        val vimeoId = Regex("""vimeo\.com/(?:video/)?(\d+)""", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.getOrNull(1)
        if (vimeoId.isNullOrBlank()) {
            return resolveGenericWebVideo(url, verifyNetworkStream, preferredQuality, targetHeightPx)
        }
        val embedFallback = "https://player.vimeo.com/video/$vimeoId?autoplay=1"
        val headers = mapOf(
            "User-Agent" to ANDROID_CHROME_UA,
            "Referer" to "https://vimeo.com/"
        )
        val desiredHeight = targetHeightPx?.takeIf { it > 0 } ?: preferredQuality.maxHeightPx
        try {
            val req = Request.Builder()
                .url("https://player.vimeo.com/video/$vimeoId/config")
                .header("User-Agent", ANDROID_CHROME_UA)
                .header("Referer", "https://vimeo.com/")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    val videoObj = json.optJSONObject("video")
                    val title = videoObj?.optString("title")?.takeIf { it.isNotBlank() }
                    val dur = videoObj?.optInt("duration", 0) ?: 0
                    val ownerName = videoObj?.optJSONObject("owner")?.optString("name")?.takeIf { it.isNotBlank() }
                    val thumbs = videoObj?.optJSONObject("thumbs")
                    val thumb = thumbs?.optString("640")?.takeIf { it.startsWith("http") }
                        ?: thumbs?.optString("base")?.takeIf { it.startsWith("http") }
                    val files = json.optJSONObject("request")?.optJSONObject("files")
                    val progressive = files?.optJSONArray("progressive")
                    val candidates = mutableListOf<StreamFormatCandidate>()
                    if (progressive != null) {
                        for (i in 0 until progressive.length()) {
                            val obj = progressive.optJSONObject(i) ?: continue
                            val streamUrl = obj.optString("url").takeIf { it.startsWith("http") } ?: continue
                            val w = obj.optInt("width", 0)
                            val rawH = obj.optInt("height", 0)
                            val normH = normalizeResolutionHeight(widthPx = w, heightPx = rawH)
                                .takeIf { it >= 144 } ?: snapStandardHeight(rawH).takeIf { it >= 144 } ?: 360
                            candidates.add(
                                StreamFormatCandidate(
                                    url = streamUrl,
                                    heightPx = normH,
                                    mimeType = obj.optString("mime", "video/mp4"),
                                    widthPx = w
                                )
                            )
                        }
                    }
                    val availableHeights = candidates.map { it.heightPx }.filter { it >= 144 }.distinct().sortedDescending()
                    val best = selectBestVideoCandidate(
                        candidates = candidates,
                        maxHeightPx = desiredHeight,
                        startFromLowest = preferredQuality == PreferredQuality.AUTO && targetHeightPx == null
                    )
                    if (best != null && (!verifyNetworkStream || verifyDirectPlayableStream(best.url, headers))) {
                        return ResolvedStreamResult(
                            streamUrl = best.url,
                            downloadVideoUrl = best.url,
                            downloadAudioUrl = best.url,
                            videoMimeType = best.mimeType,
                            selectedQualityLabel = "${best.heightPx}p",
                            pageUrl = url,
                            fallbackEmbedUrl = embedFallback,
                            snifferUrl = url,
                            requestHeaders = headers,
                            title = title ?: "فيديو Vimeo",
                            thumbnailUrl = thumb,
                            platformLabel = ownerName?.let { "Vimeo • $it" } ?: "Vimeo",
                            channelName = ownerName ?: "Vimeo",
                            isShort = dur in 1..60,
                            durationSeconds = dur,
                            isDirectVerified = true,
                            actualHeightPx = best.heightPx,
                            availableQualityHeights = availableHeights
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Vimeo config extraction failed: ${e.message}")
        }
        val generic = resolveGenericWebVideo(url, verifyNetworkStream, preferredQuality, targetHeightPx)
        return generic.copy(
            fallbackEmbedUrl = generic.fallbackEmbedUrl ?: embedFallback,
            platformLabel = "Vimeo"
        )
    }

    private fun resolveSoundCloudStream(
        url: String,
        verifyNetworkStream: Boolean
    ): ResolvedStreamResult {
        val cleanUrl = url.substringBefore("?")
        val encoded = runCatching { URLEncoder.encode(cleanUrl, "UTF-8") }.getOrDefault(cleanUrl)
        val widgetEmbed = "https://w.soundcloud.com/player/?url=$encoded&auto_play=true&visual=true"
        val headers = mapOf(
            "User-Agent" to ANDROID_CHROME_UA,
            "Referer" to "https://soundcloud.com/"
        )
        var resolvedTitle: String? = null
        var resolvedThumb: String? = null
        var resolvedArtist: String? = null

        try {
            val oembedReq = Request.Builder()
                .url("https://soundcloud.com/oembed?format=json&url=$encoded")
                .header("User-Agent", ANDROID_CHROME_UA)
                .build()
            client.newCall(oembedReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    resolvedTitle = json.optString("title").takeIf { it.isNotBlank() }
                    resolvedArtist = json.optString("author_name").takeIf { it.isNotBlank() }
                    resolvedThumb = json.optString("thumbnail_url").takeIf { it.startsWith("http") }
                }
            }
        } catch (_: Exception) {}

        val generic = resolveGenericWebVideo(cleanUrl, verifyNetworkStream)
        if (!generic.streamUrl.isNullOrBlank()) {
            return generic.copy(
                title = generic.title ?: resolvedTitle,
                thumbnailUrl = generic.thumbnailUrl ?: resolvedThumb,
                channelName = resolvedArtist ?: "ساوند كلاود",
                platformLabel = resolvedArtist?.let { "ساوند كلاود • $it" } ?: "ساوند كلاود",
                fallbackEmbedUrl = widgetEmbed
            )
        }

        return ResolvedStreamResult(
            streamUrl = null,
            pageUrl = cleanUrl,
            fallbackEmbedUrl = widgetEmbed,
            snifferUrl = widgetEmbed,
            requestHeaders = headers,
            title = resolvedTitle ?: generic.title ?: "مقطع ساوند كلاود",
            thumbnailUrl = resolvedThumb ?: generic.thumbnailUrl,
            platformLabel = resolvedArtist?.let { "ساوند كلاود • $it" } ?: "ساوند كلاود",
            channelName = resolvedArtist ?: "ساوند كلاود",
            isShort = false,
            isDirectVerified = false
        )
    }

    private fun resolveSpotifyStream(
        url: String,
        verifyNetworkStream: Boolean
    ): ResolvedStreamResult {
        val cleanUrl = url.substringBefore("?")
        val match = Regex("""open\.spotify\.com/(?:embed/)?(track|album|playlist|artist|episode|show)/([A-Za-z0-9]+)""", RegexOption.IGNORE_CASE)
            .find(cleanUrl)
        val spotifyType = match?.groupValues?.getOrNull(1)?.lowercase()
        val spotifyId = match?.groupValues?.getOrNull(2)
        val embedUrl = if (!spotifyType.isNullOrBlank() && !spotifyId.isNullOrBlank()) {
            "https://open.spotify.com/embed/$spotifyType/$spotifyId?utm_source=generator&theme=0"
        } else {
            cleanUrl
        }
        val headers = mapOf(
            "User-Agent" to ANDROID_CHROME_UA,
            "Referer" to "https://open.spotify.com/"
        )

        var resolvedTitle: String? = null
        var resolvedThumb: String? = null
        var resolvedArtist: String? = null
        var previewMp3Url: String? = null
        var durationSec = 0

        try {
            val encoded = URLEncoder.encode(cleanUrl, "UTF-8")
            val oembedReq = Request.Builder()
                .url("https://open.spotify.com/oembed?url=$encoded")
                .header("User-Agent", ANDROID_CHROME_UA)
                .build()
            client.newCall(oembedReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    resolvedTitle = json.optString("title").takeIf { it.isNotBlank() }
                    resolvedThumb = json.optString("thumbnail_url").takeIf { it.startsWith("http") }
                }
            }
        } catch (_: Exception) {}

        if (!spotifyType.isNullOrBlank() && !spotifyId.isNullOrBlank()) {
            try {
                val embedFetchUrl = "https://open.spotify.com/embed/$spotifyType/$spotifyId"
                val req = Request.Builder()
                    .url(embedFetchUrl)
                    .header("User-Agent", ANDROID_CHROME_UA)
                    .header("Accept", "text/html,application/xhtml+xml")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val html = resp.body?.string().orEmpty()
                        val normalized = html.replace("\\/", "/").replace("\\u0026", "&")
                        if (resolvedTitle == null) {
                            resolvedTitle = extractMetaContent(html, "og:title")
                                ?: extractRegexGroup(normalized, Regex(""""name"\s*:\s*"([^"]{2,120})""""))
                        }
                        if (resolvedThumb == null) {
                            resolvedThumb = extractMetaContent(html, "og:image")
                        }
                        resolvedArtist = extractRegexGroup(normalized, Regex(""""subtitle"\s*:\s*"([^"]{2,100})""""))
                        val durMs = extractRegexGroup(normalized, Regex(""""duration"\s*:\s*(\d+)"""))?.toLongOrNull() ?: 0L
                        if (durMs > 0L) durationSec = (durMs / 1000L).toInt()
                        previewMp3Url = extractRegexGroup(
                            normalized,
                            Regex(""""url"\s*:\s*"(https://p\.scdn\.co/mp3-preview/[^"]+)"""")
                        ) ?: extractRegexGroup(
                            normalized,
                            Regex("""(https://p\.scdn\.co/mp3-preview/[A-Za-z0-9_-]+(?:\?[^"'\s<>]+)?)""")
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Spotify embed extraction failed: ${e.message}")
            }
        }

        val verifiedPreview = previewMp3Url?.takeIf { candidate ->
            isDirectMediaUri(candidate) && (!verifyNetworkStream || verifyDirectPlayableStream(candidate, headers))
        }
        if (verifiedPreview != null) {
            return ResolvedStreamResult(
                streamUrl = verifiedPreview,
                downloadAudioUrl = verifiedPreview,
                videoMimeType = "audio/mpeg",
                audioMimeType = "audio/mpeg",
                pageUrl = cleanUrl,
                fallbackEmbedUrl = embedUrl,
                snifferUrl = embedUrl,
                requestHeaders = headers,
                title = resolvedTitle ?: "مقطع سبوتيفاي",
                thumbnailUrl = resolvedThumb,
                platformLabel = resolvedArtist?.let { "سبوتيفاي • $it" } ?: "سبوتيفاي",
                channelName = resolvedArtist ?: "سبوتيفاي",
                durationSeconds = durationSec,
                isShort = false,
                isDirectVerified = true
            )
        }

        return ResolvedStreamResult(
            streamUrl = null,
            pageUrl = cleanUrl,
            fallbackEmbedUrl = embedUrl,
            snifferUrl = embedUrl,
            requestHeaders = headers,
            title = resolvedTitle ?: "مقطع سبوتيفاي",
            thumbnailUrl = resolvedThumb,
            platformLabel = resolvedArtist?.let { "سبوتيفاي • $it" } ?: "سبوتيفاي",
            channelName = resolvedArtist ?: "سبوتيفاي",
            durationSeconds = durationSec,
            isShort = false,
            isDirectVerified = false
        )
    }

    private fun resolveRelativeUrl(baseUrl: String, candidate: String?): String? {
        val raw = candidate?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return try {
            val base = java.net.URI(baseUrl)
            val resolved = base.resolve(raw).toString()
            if (resolved.startsWith("http://", ignoreCase = true) || resolved.startsWith("https://", ignoreCase = true)) {
                resolved
            } else null
        } catch (_: Exception) {
            raw.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
        }
    }

    private fun extractMetaContent(html: String, propertyName: String): String? {
        val pattern1 = Regex("""<meta[^>]+(?:property|name)=["']$propertyName["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val pattern2 = Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']$propertyName["']""", RegexOption.IGNORE_CASE)
        return pattern1.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            ?: pattern2.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    private fun extractRegexGroup(html: String, regex: Regex): String? {
        return regex.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    private data class InnerTubeClient(
        val clientName: String,
        val clientVersion: String,
        val clientHeaderId: String,
        val userAgent: String,
        val embedHost: String? = null,
        val deviceMake: String? = null,
        val deviceModel: String? = null,
        val osName: String? = null,
        val osVersion: String? = null,
        val androidSdkVersion: Int? = null,
        val isNativeMobileClient: Boolean = false,
        val preferHls: Boolean = false,
        val hl: String = "ar",
        val gl: String = "IQ",
        val preferGapisEndpoint: Boolean = false,
        val includeClientHeaders: Boolean = true
    )
}
