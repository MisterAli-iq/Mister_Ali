package com.example.data.remote

import android.content.Context
import android.util.Log
import android.util.Xml
import com.example.data.RahmaCatalog
import com.example.data.local.CachedChannelMediaEntity
import com.example.model.AppSettings
import com.example.model.ChannelPlaylist
import com.example.model.ChannelVideoSortMode
import com.example.model.LinkSourceType
import com.example.model.PublisherChannelPageData
import com.example.model.SearchResultSortMode
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.YouTubeChannelSummary
import com.example.model.YouTubeSearchTargetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.StringReader
import java.net.URI
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class ChannelFetchPage(
    val items: List<CachedChannelMediaEntity>,
    val nextContinuationToken: String?,
    val channelId: String?
)

data class YouTubeTypedSearchPage(
    val videos: List<Song> = emptyList(),
    val channels: List<YouTubeChannelSummary> = emptyList(),
    val playlists: List<ChannelPlaylist> = emptyList(),
    val nextContinuationToken: String? = null
)

internal data class ChannelHeaderInfo(
    val title: String = "",
    val handle: String = "",
    val avatarUrl: String = "",
    val bannerUrl: String = "",
    val subscriberCountText: String = "",
    val videosCountText: String = "",
    val totalVideosCount: Int? = null,
    val description: String = "",
    val videosTabParams: String? = null,
    val shortsTabParams: String? = null,
    val liveTabParams: String? = null,
    val playlistsTabParams: String? = null
)

object OfficialChannelFeedService {

    private const val TAG = "OfficialChannelFeed"
    private const val OFFICIAL_HANDLE = "@RahmaRiad"
    private const val OFFICIAL_IG_USERNAME = "rahmariadh"
    private const val OFFICIAL_IG_HANDLE = "@rahmariadh"
    private const val IG_WEB_APP_ID = "936619743392459"
    private const val CONSENT_COOKIE = "CONSENT=YES+cb.20210328-17-p0.en+FX+999; SOCS=CAI"
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    @Volatile
    private var cachedOfficialChannelId: String? = null

    private val channelIdHandleCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val typedSearchCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, YouTubeTypedSearchPage>>()
    private val autocompleteCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<String>>>()
    private const val SEARCH_CACHE_TTL_MS = 2 * 60_000L

    private val connectionPool = ConnectionPool(12, 5, TimeUnit.MINUTES)

    private val feedDispatcher = Dispatcher().apply {
        maxRequests = 48
        maxRequestsPerHost = 12
    }

    @Volatile
    private var client: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(feedDispatcher)
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .connectionPool(connectionPool)
        .connectTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    internal fun httpClient(): OkHttpClient = client

    internal fun formatArabicMetric(value: Long, unit: String = ""): String = formatViews(value, unit)

    fun initHttpCache(context: Context) {
        val appCtx = context.applicationContext ?: context
        if (client.cache != null) return
        synchronized(this) {
            if (client.cache != null) return
            runCatching {
                val cacheDir = File(appCtx.cacheDir, "feed_http_cache")
                client = client.newBuilder()
                    .cache(Cache(cacheDir, 32L * 1024L * 1024L))
                    .build()
            }
        }
    }

    /**
     * Unlimited live multi-platform fetcher for @RahmaRiad official videos & enabled web sources.
     * Supports initial multi-tier fetch AND InnerTube continuation pagination without fixed caps.
     */
    suspend fun fetchOfficialChannelMedia(
        settings: AppSettings = AppSettings()
    ): List<CachedChannelMediaEntity> {
        return fetchOfficialChannelMediaPage(continuationToken = null, settings = settings).items
    }

    suspend fun fetchOfficialChannelMediaPage(
        continuationToken: String? = null,
        settings: AppSettings = AppSettings()
    ): ChannelFetchPage = withContext(Dispatchers.IO) {
        val collected = linkedMapOf<String, CachedChannelMediaEntity>()
        var nextToken: String? = null

        fun addAllUnique(items: List<CachedChannelMediaEntity>) {
            for (item in items) {
                if (!collected.containsKey(item.id)) {
                    collected[item.id] = item
                }
            }
        }

        val rahmaEnabled = settings.rahmaRiadModeEnabled
        val basimEnabled = settings.basimKarbalaiModeEnabled

        val ytSourceUrl = settings.configFor(LinkSourceType.YOUTUBE).effectiveUrl(LinkSourceType.YOUTUBE)
        val customYtHandle = extractYouTubeChannelSegmentFromUrl(ytSourceUrl)
        val hasCustomYtSource = !customYtHandle.isNullOrBlank()

        val resolvedChannelId = when {
            hasCustomYtSource -> resolveChannelIdFromHandle(ytSourceUrl)
            basimEnabled -> resolveChannelIdFromHandle("https://www.youtube.com/@bk")
                ?: resolveChannelIdFromHandle("https://www.youtube.com/@BasimKarbalai")
            rahmaEnabled -> cachedOfficialChannelId
                ?: resolveChannelIdFromHandle("https://www.youtube.com/@RahmaRiad")
                ?: resolveChannelIdFromHandle("https://www.youtube.com/@RahmaRiad/videos")
            else -> null
        }
        if (!hasCustomYtSource && rahmaEnabled && !resolvedChannelId.isNullOrBlank()) {
            cachedOfficialChannelId = resolvedChannelId
        }

        val resolvedChannelHandle = when {
            hasCustomYtSource -> customYtHandle?.let { "@$it" }.orEmpty()
            basimEnabled -> "@bk"
            rahmaEnabled -> OFFICIAL_HANDLE
            else -> ""
        }
        val isOfficialRahmaBrowse = !hasCustomYtSource && rahmaEnabled && !basimEnabled

        if (!continuationToken.isNullOrBlank()) {
            if (continuationToken.startsWith("ENDLESS_HOME:")) {
                val idx = continuationToken.substringAfter("ENDLESS_HOME:").toIntOrNull()?.coerceAtLeast(0) ?: 0
                val discoveryItems = fetchEndlessHomeDiscoveryItems(
                    pageIndex = idx,
                    settings = settings,
                    officialChannelId = resolvedChannelId
                )
                addAllUnique(discoveryItems)
                val enrichedEndless = enrichMissingMetadata(collected.values.toList())
                val finalEndless = if (basimEnabled) {
                    enrichedEndless.filter { entity ->
                        val combined = "${entity.title} ${entity.channelName} ${entity.description} ${entity.channelHandle}"
                        !RahmaCatalog.isSongOrMusicText(combined) &&
                            RahmaCatalog.isApprovedBasimTopicText(combined, entity.channelName, entity.channelHandle)
                    }
                } else {
                    enrichedEndless
                }
                return@withContext ChannelFetchPage(
                    items = finalEndless,
                    nextContinuationToken = "ENDLESS_HOME:${idx + 1}",
                    channelId = resolvedChannelId
                )
            }
            val paged = fetchViaInnerTubeBrowse(
                browseId = resolvedChannelId,
                params = null,
                continuationToken = continuationToken,
                isShortsTab = false,
                isOfficialBrowse = isOfficialRahmaBrowse,
                defaultHandle = resolvedChannelHandle
            )
            addAllUnique(paged.items)
            if (collected.isEmpty()) {
                addAllUnique(
                    fetchEndlessHomeDiscoveryItems(
                        pageIndex = 0,
                        settings = settings,
                        officialChannelId = resolvedChannelId
                    )
                )
            }
            val enrichedPaged = enrichMissingMetadata(collected.values.toList())
            val finalPaged = if (basimEnabled) {
                enrichedPaged.filter { entity ->
                    val combined = "${entity.title} ${entity.channelName} ${entity.description} ${entity.channelHandle}"
                    !RahmaCatalog.isSongOrMusicText(combined) &&
                        RahmaCatalog.isApprovedBasimTopicText(combined, entity.channelName, entity.channelHandle)
                }
            } else {
                enrichedPaged
            }
            nextToken = paged.nextContinuationToken?.takeIf { it.isNotBlank() } ?: "ENDLESS_HOME:0"
            return@withContext ChannelFetchPage(
                items = finalPaged,
                nextContinuationToken = nextToken,
                channelId = resolvedChannelId
            )
        }

        coroutineScope {
            val ytVideosJob = if (!resolvedChannelId.isNullOrBlank()) {
                async {
                    withTimeoutOrNull(12_000L) {
                        fetchViaInnerTubeBrowse(
                            browseId = resolvedChannelId,
                            params = "EgZ2aWRlb3PyBgQKAjoA",
                            continuationToken = null,
                            isShortsTab = false,
                            isOfficialBrowse = isOfficialRahmaBrowse,
                            defaultHandle = resolvedChannelHandle
                        )
                    }
                }
            } else null

            val ytShortsJob = if (!resolvedChannelId.isNullOrBlank()) {
                async {
                    withTimeoutOrNull(12_000L) {
                        fetchViaInnerTubeBrowse(
                            browseId = resolvedChannelId,
                            params = "EgZzaG9ydHPyBgUKA5oBAA%3D%3D",
                            continuationToken = null,
                            isShortsTab = true,
                            isOfficialBrowse = isOfficialRahmaBrowse,
                            defaultHandle = resolvedChannelHandle
                        )
                    }
                }
            } else null

            val ytGeneralJob = if (!hasCustomYtSource) {
                async {
                    withTimeoutOrNull(9_000L) {
                        val isGeneralMode = !basimEnabled && !rahmaEnabled
                        val mainQueries = when {
                            basimEnabled -> listOf(
                                "باسم الكربلائي لطميات وقصائد جديدة",
                                "مجالس حسينية وأدعية باسم الكربلائي",
                                "أناشيد إسلامية ورواديد حسينيين"
                            )
                            rahmaEnabled -> listOf("أحدث فيديوهات عربية رائجة", "موسيقى وأغاني عربية 2025")
                            else -> settings.defaultHomeContent.effectiveMainQueries(settings.customHomeContentQuery)
                        }
                        val artistShortsQuery = when {
                            basimEnabled -> "باسم الكربلائي قصائد لطميات #shorts"
                            rahmaEnabled -> "رحمة رياض #shorts"
                            else -> null
                        }
                        // Diverse multi-channel Shorts for Home UI shelf aligned with selected default Home content
                        val trendingShortsQueries = if (basimEnabled) {
                            listOf(
                                "لطميات قصائد مجالس أدعية أناشيد رواديد #shorts",
                                "منوعات أناشيد وقصائد حسينية رواديد العراق #shorts"
                            )
                        } else {
                            settings.defaultHomeContent.effectiveShortsQueries(settings.customHomeContentQuery)
                        }

                        // Execute Home default content search queries in parallel
                        val trendingDeferred: kotlinx.coroutines.Deferred<List<CachedChannelMediaEntity>>? = null

                        val mainJobs = mainQueries.map { q ->
                            async(Dispatchers.IO) {
                                runCatching { fetchViaInnerTubeSearch(q, isShortsQuery = false) }.getOrElse { emptyList() }
                            }
                        }
                        val artistShortsJob = if (!artistShortsQuery.isNullOrBlank()) {
                            async(Dispatchers.IO) {
                                runCatching {
                                    fetchViaInnerTubeSearch(artistShortsQuery, isShortsQuery = true, officialChannelId = resolvedChannelId)
                                }.getOrElse { emptyList() }
                            }
                        } else null
                        val trendingShortsJobs = trendingShortsQueries.map { trendingQ ->
                            async(Dispatchers.IO) {
                                runCatching { fetchViaInnerTubeSearch(trendingQ, isShortsQuery = true) }.getOrElse { emptyList() }
                            }
                        }

                        val merged = linkedMapOf<String, CachedChannelMediaEntity>()
                        trendingDeferred?.await()?.forEach { merged.putIfAbsent(it.id, it) }
                        mainJobs.forEach { job ->
                            job.await().forEach { merged.putIfAbsent(it.id, it) }
                        }
                        artistShortsJob?.await()?.forEach { merged.putIfAbsent(it.id, it) }
                        trendingShortsJobs.forEach { job ->
                            job.await().forEach { merged.putIfAbsent(it.id, it) }
                        }
                        merged.values.toList()
                    }.orEmpty()
                }
            } else null

            val videosRes = ytVideosJob?.await()
            val shortsRes = ytShortsJob?.await()
            val ytGeneral = ytGeneralJob?.await().orEmpty()

            if (videosRes != null) addAllUnique(videosRes.items)
            if (shortsRes != null) addAllUnique(shortsRes.items)
            addAllUnique(ytGeneral)
            nextToken = videosRes?.nextContinuationToken ?: shortsRes?.nextContinuationToken
        }

        // YouTube Atom/RSS & Piped/Invidious fallback
        val ytCount = collected.values.count { it.videoId.isNotBlank() }
        if (ytCount < 10 && !resolvedChannelId.isNullOrBlank()) {
            val feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$resolvedChannelId"
            try {
                val request = Request.Builder()
                    .url(feedUrl)
                    .header("User-Agent", BROWSER_UA)
                    .header("Cookie", CONSENT_COOKIE)
                    .header("Accept-Language", "ar,en;q=0.9")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val xmlBody = response.body?.string()
                        if (!xmlBody.isNullOrBlank()) {
                            addAllUnique(parseAtomFeed(xmlBody, resolvedChannelId))
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Atom feed failed ($feedUrl): ${e.message}")
            }
        }

        val updatedYtCount = collected.values.count { it.videoId.isNotBlank() }
        if (updatedYtCount < 10 && !resolvedChannelId.isNullOrBlank()) {
            addAllUnique(fetchPipedChannel(resolvedChannelId))
        }
        if (collected.values.none { it.videoId.isNotBlank() }) {
            val fallbackQ = customYtHandle?.let { "@$it" }
                ?: when {
                    basimEnabled -> "باسم الكربلائي @bk"
                    rahmaEnabled -> "رحمة رياض @RahmaRiad"
                    else -> settings.defaultHomeContent.effectiveMainQueries(settings.customHomeContentQuery)
                        .firstOrNull().orEmpty().ifBlank { "جديد" }
                }
            addAllUnique(fetchViaInnerTubeSearch(fallbackQ, isShortsQuery = false, officialChannelId = resolvedChannelId))
            addAllUnique(fetchViaInnerTubeSearch("$fallbackQ #shorts", isShortsQuery = true, officialChannelId = resolvedChannelId))
        }
        if (collected.values.none { it.videoId.isNotBlank() }) {
            val fallbackQ = customYtHandle ?: when {
                basimEnabled -> "باسم الكربلائي قصائد"
                rahmaEnabled -> "رحمة رياض"
                else -> settings.defaultHomeContent.effectiveMainQueries(settings.customHomeContentQuery)
                    .firstOrNull().orEmpty().ifBlank { "جديد" }
            }
            addAllUnique(fetchViaPipedSearch(fallbackQ, officialChannelId = resolvedChannelId))
            if (collected.values.none { it.videoId.isNotBlank() }) {
                addAllUnique(fetchViaInvidiousSearch(fallbackQ, officialChannelId = resolvedChannelId))
            }
        }

        val enrichedList = enrichMissingMetadata(collected.values.toList())
        val finalEntities = if (basimEnabled) {
            enrichedList.filter { entity ->
                val combined = "${entity.title} ${entity.channelName} ${entity.description} ${entity.channelHandle}"
                !RahmaCatalog.isSongOrMusicText(combined) &&
                    RahmaCatalog.isApprovedBasimTopicText(combined, entity.channelName, entity.channelHandle)
            }
        } else {
            enrichedList
        }

        ChannelFetchPage(
            items = finalEntities,
            nextContinuationToken = nextToken?.takeIf { it.isNotBlank() } ?: "ENDLESS_HOME:0",
            channelId = resolvedChannelId
        )
    }

    private fun fetchEndlessHomeDiscoveryItems(
        pageIndex: Int,
        settings: AppSettings,
        officialChannelId: String?
    ): List<CachedChannelMediaEntity> {
        val queries = when {
            settings.basimKarbalaiModeEnabled -> listOf(
                "باسم الكربلائي قصائد حسينية جديدة",
                "لطميات حسينية محرم جديدة",
                "مجالس باسم الكربلائي الكاملة",
                "رواديد العراق قصائد جديدة",
                "أدعية ومناجاة اسلامية مؤثرة",
                "أناشيد إسلامية هادئة"
            )
            settings.rahmaRiadModeEnabled -> listOf(
                "رحمة رياض أحدث الأغاني",
                "رحمة رياض حفلات مباشرة",
                "أغاني عراقية وعربية حديثة 2025",
                "موسيقى وكليبات عربية رائجة",
                "طرب عربي أصيل حديث",
                "رحمة رياض ريلز ومقابلات"
            )
            else -> settings.defaultHomeContent.effectiveEndlessQueries(settings.customHomeContentQuery)
        }
        val customYt = extractYouTubeChannelSegmentFromUrl(
            settings.configFor(LinkSourceType.YOUTUBE).effectiveUrl(LinkSourceType.YOUTUBE)
        )
        val mainQuery = if (!customYt.isNullOrBlank()) {
            val suffixes = listOf("فيديوهات", "جديد", "حفلات", "الأكثر مشاهدة", "مختارات", "كامل")
            "@$customYt ${suffixes[pageIndex % suffixes.size]}"
        } else {
            queries[pageIndex % queries.size]
        }
        val merged = linkedMapOf<String, CachedChannelMediaEntity>()
        fetchViaInnerTubeSearchPage(
            query = mainQuery,
            isShortsQuery = false,
            officialChannelId = officialChannelId
        ).items.forEach { merged.putIfAbsent(it.id, it) }

        if (merged.size < 6) {
            fetchViaPipedSearch(mainQuery, officialChannelId).forEach { merged.putIfAbsent(it.id, it) }
        }
        if (merged.isEmpty()) {
            fetchViaInvidiousSearch(mainQuery, officialChannelId).forEach { merged.putIfAbsent(it.id, it) }
        }
        return merged.values.toList()
    }

    suspend fun fetchEndlessCategoryOrSearchPage(
        query: String,
        category: SongCategory,
        pageIndex: Int,
        settings: AppSettings = AppSettings()
    ): List<Song> = withContext(Dispatchers.IO) {
        val basimMode = settings.basimKarbalaiModeEnabled
        val rahmaMode = settings.rahmaRiadModeEnabled
        val baseQuery = query.trim().ifBlank {
            category.searchTagQuery(
                rahmaRiadPriority = rahmaMode,
                basimKarbalaiPriority = basimMode
            ) ?: when {
                basimMode -> "باسم الكربلائي قصائد لطميات"
                rahmaMode -> "رحمة رياض أغاني"
                else -> "فيديوهات عربية رائجة"
            }
        }
        if (basimMode && RahmaCatalog.isSongSearchQuery(baseQuery)) {
            return@withContext emptyList()
        }
        val suffixes = if (basimMode) {
            listOf("جديدة", "الأكثر مشاهدة", "كاملة", "مميزة", "مباشر", "مختارة")
        } else {
            listOf("جديد", "الأكثر مشاهدة", "حفلات", "حصري", "مختارات", "2025")
        }
        val pagedQuery = "$baseQuery ${suffixes[pageIndex % suffixes.size]}"
        val entities = fetchViaInnerTubeSearchPage(
            query = pagedQuery,
            isShortsQuery = category == SongCategory.REELS
        ).items.ifEmpty {
            fetchViaPipedSearch(pagedQuery).ifEmpty { fetchViaInvidiousSearch(pagedQuery) }
        }
        val enriched = enrichMissingMetadata(entities)
        val mapped = enriched.map { entity ->
            cachedEntityToSong(entity).copy(
                category = if (category != SongCategory.ALL && category != SongCategory.FEATURED && category != SongCategory.LOCAL_MEDIA) {
                    category
                } else {
                    SongCategory.fromStoredName(entity.categoryName)
                }
            )
        }
        if (basimMode) RahmaCatalog.filterForBasimMode(mapped) else mapped
    }

    suspend fun fetchEndlessShortsPage(
        pageIndex: Int,
        settings: AppSettings = AppSettings()
    ): List<CachedChannelMediaEntity> = withContext(Dispatchers.IO) {
        val queries = when {
            settings.basimKarbalaiModeEnabled -> listOf(
                "باسم الكربلائي قصائد لطميات #shorts",
                "لطميات حسينية قصيرة #shorts",
                "مقاطع باسم الكربلائي #shorts",
                "رواديد قصائد قصيرة #shorts"
            )
            settings.rahmaRiadModeEnabled -> listOf(
                "رحمة رياض #shorts",
                "رحمة رياض أغاني قصيرة #shorts",
                "Rahma Riad shorts #shorts",
                "رحمة رياض حفلات #shorts"
            )
            else -> listOf(
                "فيديوهات قصيرة عربية رائجة #shorts",
                "شورتس عربية منوعة #shorts",
                "مقاطع ترفيهية وموسيقية قصيرة #shorts",
                "أفضل لقطات شورتس 2025 #shorts"
            )
        }
        val q = queries[pageIndex % queries.size]
        val items = fetchViaInnerTubeSearchPage(q, isShortsQuery = true).items
            .map { it.copy(isShort = true, categoryName = SongCategory.REELS.name) }
        val enriched = enrichMissingMetadata(items)
        if (settings.basimKarbalaiModeEnabled) {
            enriched.filter { entity ->
                val combined = "${entity.title} ${entity.channelName} ${entity.description} ${entity.channelHandle}"
                !RahmaCatalog.isSongOrMusicText(combined) &&
                    RahmaCatalog.isApprovedBasimTopicText(combined, entity.channelName, entity.channelHandle)
            }
        } else {
            enriched
        }
    }

    /**
     * YouTube-only Smart Search honoring rahmaRiadModeEnabled & strict basimKarbalaiModeEnabled.
     */
    suspend fun smartSearchRahmaRiad(
        query: String,
        settings: AppSettings = AppSettings()
    ): List<Song> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext emptyList()

        val rahmaMode = settings.rahmaRiadModeEnabled
        val basimMode = settings.basimKarbalaiModeEnabled
        if (basimMode && RahmaCatalog.isSongSearchQuery(cleanQuery)) {
            return@withContext emptyList()
        }
        val ytSourceUrl = settings.configFor(LinkSourceType.YOUTUBE).effectiveUrl(LinkSourceType.YOUTUBE)
        val customYtHandle = extractYouTubeChannelSegmentFromUrl(ytSourceUrl)

        val scopedChannelId = when {
            !customYtHandle.isNullOrBlank() -> resolveChannelIdFromHandle(ytSourceUrl)
            basimMode -> resolveChannelIdFromHandle("https://www.youtube.com/@bk")
            rahmaMode -> cachedOfficialChannelId
                ?: resolveChannelIdFromHandle("https://www.youtube.com/@RahmaRiad")?.also {
                    cachedOfficialChannelId = it
                }
            else -> null
        }

        val collectedEntities = linkedMapOf<String, CachedChannelMediaEntity>()

        fun putEntities(list: List<CachedChannelMediaEntity>) {
            for (item in list) {
                if (item.videoId.isBlank() &&
                    !item.sourceUrl.contains("youtube.com", true) &&
                    !item.sourceUrl.contains("youtu.be", true)
                ) continue
                val dedupeKey = item.videoId.takeIf { it.isNotBlank() } ?: item.id
                val existing = collectedEntities[dedupeKey]
                if (existing == null || (!existing.isOfficialChannel && item.isOfficialChannel)) {
                    collectedEntities[dedupeKey] = item
                }
            }
        }

        val directQuery = when {
            !customYtHandle.isNullOrBlank() -> "@${customYtHandle.removePrefix("@")} $cleanQuery"
            basimMode && !cleanQuery.contains("باسم") -> "باسم الكربلائي $cleanQuery"
            rahmaMode && !cleanQuery.contains("رحمة") -> "رحمة رياض $cleanQuery"
            else -> cleanQuery
        }

        val primaryItems = withTimeoutOrNull(4_500L) {
            fetchViaInnerTubeSearch(directQuery, isShortsQuery = false, officialChannelId = scopedChannelId)
        }.orEmpty()
        putEntities(primaryItems)

        if (collectedEntities.isEmpty()) {
            val fallbackSearchQ = if (basimMode) "باسم الكربلائي $cleanQuery" else cleanQuery
            withTimeoutOrNull(3_500L) {
                putEntities(fetchViaPipedSearch(fallbackSearchQ, scopedChannelId))
            }
            if (collectedEntities.isEmpty()) {
                withTimeoutOrNull(3_500L) {
                    putEntities(fetchViaInvidiousSearch(fallbackSearchQ, scopedChannelId))
                }
            }
        }

        val mapped = collectedEntities.values.map { entity ->
            val cat = runCatching { SongCategory.valueOf(entity.categoryName) }.getOrDefault(SongCategory.LATEST)
            val isOfficialRahma = RahmaCatalog.isOfficialRahmaChannelName(entity.channelName, entity.channelHandle)
            val realChannelName = entity.channelName.ifBlank { "يوتيوب" }
            val cleanViews = entity.viewsCount.takeUnless {
                RahmaCatalog.isGenericPlaceholderStat(it, realChannelName, "يوتيوب")
            }.orEmpty()
            val cleanDate = entity.publishedAt.takeUnless {
                RahmaCatalog.isGenericPlaceholderStat(it, realChannelName, "يوتيوب")
            }.orEmpty()
            val cleanThumb = entity.thumbnailUrl.takeIf {
                it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
            } ?: if (entity.videoId.isNotBlank()) {
                "https://i.ytimg.com/vi/${entity.videoId}/hqdefault.jpg"
            } else null
            val cleanAvatar = entity.channelAvatarUrl.takeIf {
                it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
            }

            Song(
                id = entity.id,
                title = entity.title,
                arabicTitle = entity.title,
                category = cat,
                durationSeconds = 0,
                durationFormatted = entity.durationText.ifBlank { if (entity.isShort) "ريلز" else "فيديو" },
                viewsCount = cleanViews,
                likesCount = entity.likesCount,
                releaseYear = cleanDate.take(4),
                description = entity.description,
                lyrics = entity.description,
                composer = realChannelName,
                lyricist = realChannelName,
                isNewRelease = false,
                isVideoAvailable = true,
                youtubeVideoId = entity.videoId,
                thumbnailUrl = cleanThumb,
                channelAvatarUrl = cleanAvatar,
                sourcePlatform = realChannelName,
                publishDate = cleanDate,
                externalUrl = entity.sourceUrl.ifBlank { "https://www.youtube.com/watch?v=${entity.videoId}" },
                isShort = entity.isShort,
                isUserImported = false,
                channelHandle = if (isOfficialRahma && entity.channelHandle.isBlank()) OFFICIAL_HANDLE else entity.channelHandle
            )
        }
        if (basimMode) RahmaCatalog.filterForBasimMode(mapped) else mapped
    }

    suspend fun fetchChannelSongsByIdOrHandle(
        channelIdOrHandle: String,
        basimMode: Boolean = false
    ): List<Song> = withContext(Dispatchers.IO) {
        val clean = channelIdOrHandle.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val channelId = when {
            clean.startsWith("UC") && clean.length >= 20 -> clean
            clean.startsWith("http", ignoreCase = true) -> resolveChannelIdFromHandle(clean)
            clean.startsWith("@") -> resolveChannelIdFromHandle("https://www.youtube.com/$clean")
            else -> resolveChannelIdFromHandle("https://www.youtube.com/@$clean")
        }
        val items = mutableListOf<CachedChannelMediaEntity>()
        if (!channelId.isNullOrBlank()) {
            val videosPage = fetchViaInnerTubeBrowse(
                browseId = channelId,
                params = "EgZ2aWRlb3PyBgQKAjoA",
                continuationToken = null,
                isShortsTab = false,
                isOfficialBrowse = false
            )
            items.addAll(videosPage.items)
            val shortsPage = fetchViaInnerTubeBrowse(
                browseId = channelId,
                params = "EgZzaG9ydHPyBgUKA5oBAA%3D%3D",
                continuationToken = null,
                isShortsTab = true,
                isOfficialBrowse = false
            )
            items.addAll(shortsPage.items)
            if (items.isEmpty()) {
                val feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
                runCatching {
                    val request = Request.Builder()
                        .url(feedUrl)
                        .header("User-Agent", BROWSER_UA)
                        .header("Cookie", CONSENT_COOKIE)
                        .header("Accept-Language", "ar,en;q=0.9")
                        .build()
                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val xmlBody = response.body?.string()
                            if (!xmlBody.isNullOrBlank()) {
                                items.addAll(parseAtomFeed(xmlBody, channelId))
                            }
                        }
                    }
                }
                if (items.isEmpty()) {
                    items.addAll(fetchPipedChannel(channelId))
                }
            }
        }
        val songs = items.distinctBy { it.videoId.ifBlank { it.id } }.map { entity ->
            cachedEntityToSong(entity, channelId.orEmpty())
        }
        if (basimMode) RahmaCatalog.filterForBasimMode(songs) else songs
    }

    fun songToCachedChannelEntity(song: Song): CachedChannelMediaEntity {
        val cleanChannelName = RahmaCatalog.displayChannelName(song).ifBlank { "يوتيوب" }
        val isOfficial = RahmaCatalog.isOfficialRahmaChannel(song)
        val thumb = song.thumbnailUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: if (song.youtubeVideoId.isNotBlank()) "https://i.ytimg.com/vi/${song.youtubeVideoId}/hqdefault.jpg" else ""
        val sourceUrl = song.externalUrl?.takeIf { it.isNotBlank() }
            ?: if (song.youtubeVideoId.isNotBlank()) {
                if (song.isShort) "https://www.youtube.com/shorts/${song.youtubeVideoId}"
                else "https://www.youtube.com/watch?v=${song.youtubeVideoId}"
            } else ""
        return CachedChannelMediaEntity(
            id = song.id.ifBlank { "ch_${song.youtubeVideoId}" },
            title = song.arabicTitle.ifBlank { song.title },
            videoId = song.youtubeVideoId,
            sourceUrl = sourceUrl,
            thumbnailUrl = thumb,
            publishedAt = song.publishDate,
            viewsCount = song.viewsCount,
            description = song.description.ifBlank { "${song.arabicTitle} • $cleanChannelName" },
            isShort = song.isShort,
            categoryName = song.category.name,
            channelName = cleanChannelName,
            channelHandle = song.channelHandle,
            isOfficialChannel = isOfficial,
            channelAvatarUrl = song.channelAvatarUrl.orEmpty(),
            durationText = song.durationFormatted,
            likesCount = song.likesCount,
            fetchedAt = System.currentTimeMillis(),
            isUpcomingPremiere = song.isUpcomingPremiere,
            premiereStartTimeMs = song.premiereStartTimeMs
        )
    }

    fun cachedEntityToSong(entity: CachedChannelMediaEntity, channelId: String = ""): Song {
        val realChannel = entity.channelName.ifBlank { "يوتيوب" }
        val thumb = entity.thumbnailUrl.takeIf { it.startsWith("http", ignoreCase = true) }
            ?: if (entity.videoId.isNotBlank()) "https://i.ytimg.com/vi/${entity.videoId}/hqdefault.jpg" else null
        return Song(
            id = entity.id,
            title = entity.title,
            arabicTitle = entity.title,
            category = SongCategory.fromStoredName(entity.categoryName),
            durationFormatted = entity.durationText.ifBlank {
                when {
                    entity.isUpcomingPremiere -> "عرض أول"
                    entity.isShort -> "ريلز"
                    else -> "فيديو"
                }
            },
            viewsCount = entity.viewsCount,
            likesCount = entity.likesCount,
            releaseYear = entity.publishedAt.take(4),
            description = entity.description,
            lyrics = entity.description,
            composer = realChannel,
            lyricist = realChannel,
            youtubeVideoId = entity.videoId,
            thumbnailUrl = thumb,
            channelAvatarUrl = entity.channelAvatarUrl.takeIf { it.startsWith("http", true) },
            sourcePlatform = realChannel,
            publishDate = entity.publishedAt,
            externalUrl = entity.sourceUrl.ifBlank { "https://www.youtube.com/watch?v=${entity.videoId}" },
            isShort = entity.isShort,
            channelHandle = entity.channelHandle,
            channelId = channelId,
            isUpcomingPremiere = entity.isUpcomingPremiere,
            premiereStartTimeMs = entity.premiereStartTimeMs
        )
    }

    suspend fun fetchPublisherChannelPage(
        channelIdOrHandle: String,
        channelDisplayTitle: String = "",
        fallbackVideoId: String = "",
        basimMode: Boolean = false
    ): PublisherChannelPageData = withContext(Dispatchers.IO) {
        val clean = channelIdOrHandle.trim()
        val displayTitle = channelDisplayTitle.trim()

        val channelId = resolveAnyChannelId(
            channelIdOrHandle = clean,
            channelDisplayTitle = displayTitle,
            fallbackVideoId = fallbackVideoId.trim()
        )

        if (channelId.isNullOrBlank()) {
            val fallbackSongs = if (displayTitle.isNotBlank() || clean.isNotBlank()) {
                smartSearchRahmaRiad(displayTitle.ifBlank { clean }, AppSettings(basimKarbalaiModeEnabled = basimMode))
            } else {
                emptyList()
            }
            val (fallbackVideos, fallbackReels) = fallbackSongs.partition { !it.isShort }
            return@withContext PublisherChannelPageData(
                channelId = "",
                title = displayTitle.ifBlank { clean.ifBlank { "قناة الناشر" } },
                handle = if (clean.startsWith("@")) clean else "",
                isOfficial = RahmaCatalog.isOfficialRahmaChannelName(displayTitle, clean),
                videos = fallbackVideos,
                reels = fallbackReels
            )
        }

        val initialHandleHint = when {
            clean.startsWith("@") -> clean
            clean.contains("/@") -> "@" + clean.substringAfter("/@").substringBefore("/").substringBefore("?")
            else -> ""
        }

        var headerInfo = ChannelHeaderInfo(handle = initialHandleHint)
        val rawVideoEntities = mutableListOf<CachedChannelMediaEntity>()
        val rawReelEntities = mutableListOf<CachedChannelMediaEntity>()
        var videosContinuation: String? = null
        var reelsContinuation: String? = null
        var sortChipTokens = emptyMap<ChannelVideoSortMode, String>()
        var reelsSortChipTokens = emptyMap<ChannelVideoSortMode, String>()
        var playlists = listOf<ChannelPlaylist>()
        var playlistsContinuation: String? = null

        fun mergeHeaderInfo(parsedHeader: ChannelHeaderInfo) {
            if (headerInfo.title.isBlank() && parsedHeader.title.isNotBlank()) {
                headerInfo = parsedHeader.copy(
                    handle = parsedHeader.handle.ifBlank { headerInfo.handle },
                    avatarUrl = parsedHeader.avatarUrl.ifBlank { headerInfo.avatarUrl },
                    bannerUrl = parsedHeader.bannerUrl.ifBlank { headerInfo.bannerUrl },
                    subscriberCountText = parsedHeader.subscriberCountText.ifBlank { headerInfo.subscriberCountText },
                    videosCountText = parsedHeader.videosCountText.ifBlank { headerInfo.videosCountText },
                    totalVideosCount = parsedHeader.totalVideosCount ?: headerInfo.totalVideosCount,
                    description = parsedHeader.description.ifBlank { headerInfo.description },
                    videosTabParams = parsedHeader.videosTabParams ?: headerInfo.videosTabParams,
                    shortsTabParams = parsedHeader.shortsTabParams ?: headerInfo.shortsTabParams,
                    liveTabParams = parsedHeader.liveTabParams ?: headerInfo.liveTabParams,
                    playlistsTabParams = parsedHeader.playlistsTabParams ?: headerInfo.playlistsTabParams
                )
            } else {
                headerInfo = headerInfo.copy(
                    handle = headerInfo.handle.ifBlank { parsedHeader.handle },
                    avatarUrl = headerInfo.avatarUrl.ifBlank { parsedHeader.avatarUrl },
                    bannerUrl = headerInfo.bannerUrl.ifBlank { parsedHeader.bannerUrl },
                    subscriberCountText = headerInfo.subscriberCountText.ifBlank { parsedHeader.subscriberCountText },
                    videosCountText = headerInfo.videosCountText.ifBlank { parsedHeader.videosCountText },
                    totalVideosCount = headerInfo.totalVideosCount ?: parsedHeader.totalVideosCount,
                    description = headerInfo.description.ifBlank { parsedHeader.description },
                    videosTabParams = headerInfo.videosTabParams ?: parsedHeader.videosTabParams,
                    shortsTabParams = headerInfo.shortsTabParams ?: parsedHeader.shortsTabParams,
                    liveTabParams = headerInfo.liveTabParams ?: parsedHeader.liveTabParams,
                    playlistsTabParams = headerInfo.playlistsTabParams ?: parsedHeader.playlistsTabParams
                )
            }
        }

        fun parseVideosRoot(
            root: JSONObject,
            isShorts: Boolean = false,
            captureSortChips: Boolean = false
        ) {
            val parsedHeader = parseChannelHeaderInfo(root, channelId, headerInfo.handle)
            mergeHeaderInfo(parsedHeader)
            val parsed = mutableListOf<CachedChannelMediaEntity>()
            collectInnerTubeRenderers(
                node = root,
                out = parsed,
                isShortsHint = isShorts,
                officialChannelId = channelId,
                defaultChannelName = headerInfo.title.ifBlank { displayTitle },
                defaultChannelHandle = headerInfo.handle,
                defaultChannelAvatar = headerInfo.avatarUrl,
                defaultIsOfficial = RahmaCatalog.isOfficialRahmaChannelName(headerInfo.title, headerInfo.handle)
            )
            parsed.forEach { entity ->
                if (entity.isShort || isShorts) rawReelEntities.add(entity.copy(isShort = true))
                else rawVideoEntities.add(entity)
            }
            if (captureSortChips) {
                val chips = parseChannelSortChipTokens(root)
                if (chips.isNotEmpty()) {
                    if (isShorts) {
                        reelsSortChipTokens = chips
                    } else {
                        sortChipTokens = chips
                    }
                }
            }
        }

        coroutineScope {
            val channelHomeDeferred = async {
                withTimeoutOrNull(10_000L) {
                    executeInnerTubeBrowseRaw(
                        browseId = channelId,
                        params = null,
                        continuationToken = null
                    )
                }
            }
            val videosDeferred = async {
                withTimeoutOrNull(12_000L) {
                    executeInnerTubeBrowseRaw(
                        browseId = channelId,
                        params = "EgZ2aWRlb3PyBgQKAjoA",
                        continuationToken = null
                    )
                }
            }
            val shortsDeferred = async {
                withTimeoutOrNull(10_000L) {
                    executeInnerTubeBrowseRaw(
                        browseId = channelId,
                        params = "EgZzaG9ydHPyBgUKA5oBAA%3D%3D",
                        continuationToken = null
                    )
                }
            }
            val liveDeferred = async {
                withTimeoutOrNull(10_000L) {
                    executeInnerTubeBrowseRaw(
                        browseId = channelId,
                        params = "EgdzdHJlYW1z8gYECgJ6AA%3D%3D",
                        continuationToken = null
                    )
                }
            }
            val defaultPlaylistsDeferred = async {
                withTimeoutOrNull(12_000L) {
                    executeInnerTubeBrowseRaw(
                        browseId = channelId,
                        params = "EglwbGF5bGlzdHPyBgQKAjoA",
                        continuationToken = null
                    )
                }
            }

            // Parse channel home first for header metadata + discovered tab params
            channelHomeDeferred.await()?.let { homeJson ->
                runCatching { JSONObject(homeJson) }.getOrNull()?.let { root ->
                    val h = parseChannelHeaderInfo(root, channelId, initialHandleHint)
                    mergeHeaderInfo(h)
                    // Home tab often lists featured playlists too
                    if (playlists.isEmpty()) {
                        val (homePl, _) = parseChannelPlaylistsFromInnerTube(
                            jsonText = homeJson,
                            channelId = channelId,
                            defaultChannelTitle = headerInfo.title.ifBlank { displayTitle },
                            defaultChannelHandle = headerInfo.handle
                        )
                        if (homePl.isNotEmpty()) playlists = homePl
                    }
                }
            }

            videosDeferred.await()?.let { videosJson ->
                runCatching { JSONObject(videosJson) }.getOrNull()?.let { root ->
                    parseVideosRoot(root, isShorts = false, captureSortChips = true)
                    videosContinuation = extractContinuationToken(root)
                }
            }

            shortsDeferred.await()?.let { shortsJson ->
                runCatching { JSONObject(shortsJson) }.getOrNull()?.let { root ->
                    parseVideosRoot(root, isShorts = true, captureSortChips = true)
                    reelsContinuation = extractContinuationToken(root)
                }
            }

            liveDeferred.await()?.let { liveJson ->
                runCatching { JSONObject(liveJson) }.getOrNull()?.let { root ->
                    parseVideosRoot(root, isShorts = false, captureSortChips = false)
                }
            }

            defaultPlaylistsDeferred.await()?.let { playlistsJson ->
                val root = runCatching { JSONObject(playlistsJson) }.getOrNull()
                if (root != null) {
                    val plHeader = parseChannelHeaderInfo(root, channelId, headerInfo.handle)
                    mergeHeaderInfo(plHeader)
                    val (parsedPlaylists, nextPlToken) = parseChannelPlaylistsFromInnerTube(
                        jsonText = playlistsJson,
                        channelId = channelId,
                        defaultChannelTitle = headerInfo.title.ifBlank { displayTitle },
                        defaultChannelHandle = headerInfo.handle
                    )
                    if (parsedPlaylists.isNotEmpty()) {
                        playlists = (playlists + parsedPlaylists).distinctBy { it.id }
                        playlistsContinuation = nextPlToken
                    }
                }
            }
        }

        // Retry with channel-discovered tab params if default params returned empty
        val discoveredVidParams = headerInfo.videosTabParams
        if (rawVideoEntities.isEmpty() && !discoveredVidParams.isNullOrBlank() && discoveredVidParams != "EgZ2aWRlb3PyBgQKAjoA") {
            withTimeoutOrNull(10_000L) {
                executeInnerTubeBrowseRaw(channelId, discoveredVidParams, null)
            }?.let { altJson ->
                runCatching { JSONObject(altJson) }.getOrNull()?.let { root ->
                    parseVideosRoot(root, isShorts = false, captureSortChips = true)
                    videosContinuation = extractContinuationToken(root)
                }
            }
        }

        val discoveredShortsParams = headerInfo.shortsTabParams
        if (rawReelEntities.isEmpty() && !discoveredShortsParams.isNullOrBlank() && discoveredShortsParams != "EgZzaG9ydHPyBgUKA5oBAA%3D%3D") {
            withTimeoutOrNull(10_000L) {
                executeInnerTubeBrowseRaw(channelId, discoveredShortsParams, null)
            }?.let { altJson ->
                runCatching { JSONObject(altJson) }.getOrNull()?.let { root ->
                    parseVideosRoot(root, isShorts = true, captureSortChips = true)
                    reelsContinuation = extractContinuationToken(root)
                }
            }
        }

        val discoveredPlParams = headerInfo.playlistsTabParams
        if (playlists.isEmpty() && !discoveredPlParams.isNullOrBlank() && discoveredPlParams != "EglwbGF5bGlzdHPyBgQKAjoA") {
            val altJson = withTimeoutOrNull(10_000L) {
                executeInnerTubeBrowseRaw(
                    browseId = channelId,
                    params = discoveredPlParams,
                    continuationToken = null
                )
            }
            if (!altJson.isNullOrBlank()) {
                val (parsedAlt, nextAlt) = parseChannelPlaylistsFromInnerTube(
                    jsonText = altJson,
                    channelId = channelId,
                    defaultChannelTitle = headerInfo.title.ifBlank { displayTitle },
                    defaultChannelHandle = headerInfo.handle
                )
                playlists = parsedAlt
                playlistsContinuation = nextAlt
            }
        }

        // Auto-paginate extra video, shorts, and playlists continuation pages for accurate counts & rich catalog
        var videoPageHop = 0
        while (!videosContinuation.isNullOrBlank() && videoPageHop < 4 && rawVideoEntities.size < 160) {
            val nextJson = withTimeoutOrNull(7_000L) {
                executeInnerTubeBrowseRaw(browseId = null, params = null, continuationToken = videosContinuation)
            } ?: break
            val nextRoot = runCatching { JSONObject(nextJson) }.getOrNull() ?: break
            val beforeCount = rawVideoEntities.size
            parseVideosRoot(nextRoot, isShorts = false, captureSortChips = false)
            val nextTok = extractContinuationToken(nextRoot)
            videosContinuation = if (nextTok == videosContinuation) null else nextTok
            if (rawVideoEntities.size == beforeCount) break
            videoPageHop++
        }

        var shortsPageHop = 0
        while (!reelsContinuation.isNullOrBlank() && shortsPageHop < 5 && rawReelEntities.size < 200) {
            val nextJson = withTimeoutOrNull(6_000L) {
                executeInnerTubeBrowseRaw(browseId = null, params = null, continuationToken = reelsContinuation)
            } ?: break
            val nextRoot = runCatching { JSONObject(nextJson) }.getOrNull() ?: break
            val beforeCount = rawReelEntities.size
            parseVideosRoot(nextRoot, isShorts = true, captureSortChips = false)
            val nextTok = extractContinuationToken(nextRoot)
            reelsContinuation = if (nextTok == reelsContinuation) null else nextTok
            if (rawReelEntities.size == beforeCount) break
            shortsPageHop++
        }

        var plPageHop = 0
        while (!playlistsContinuation.isNullOrBlank() && plPageHop < 2 && playlists.size < 60) {
            val nextJson = withTimeoutOrNull(8_000L) {
                executeInnerTubeBrowseRaw(browseId = null, params = null, continuationToken = playlistsContinuation)
            } ?: break
            val (morePl, nextTok) = parseChannelPlaylistsFromInnerTube(
                jsonText = nextJson,
                channelId = channelId,
                defaultChannelTitle = headerInfo.title.ifBlank { displayTitle },
                defaultChannelHandle = headerInfo.handle
            )
            if (morePl.isEmpty()) break
            playlists = (playlists + morePl).distinctBy { it.id }
            playlistsContinuation = if (nextTok == playlistsContinuation) null else nextTok
            plPageHop++
        }

        // HTML Desktop fallback for Videos / Shorts / Playlists when InnerTube was sparse or blocked
        if (rawVideoEntities.size < 8) {
            val htmlVideos = fetchChannelVideosFromHtmlFallback(
                channelId = channelId,
                isShortsTab = false,
                defaultChannelTitle = headerInfo.title.ifBlank { displayTitle },
                defaultChannelHandle = headerInfo.handle
            )
            htmlVideos.forEach { entity ->
                if (entity.isShort) rawReelEntities.add(entity) else rawVideoEntities.add(entity)
            }
        }
        if (rawReelEntities.isEmpty()) {
            rawReelEntities.addAll(
                fetchChannelVideosFromHtmlFallback(
                    channelId = channelId,
                    isShortsTab = true,
                    defaultChannelTitle = headerInfo.title.ifBlank { displayTitle },
                    defaultChannelHandle = headerInfo.handle
                )
            )
        }
        if (playlists.isEmpty()) {
            playlists = fetchChannelPlaylistsFromHtmlFallback(
                channelId = channelId,
                defaultChannelTitle = headerInfo.title.ifBlank { displayTitle },
                defaultChannelHandle = headerInfo.handle
            )
        }

        // Always enrich recent videos with Atom RSS (gives exact YYYY-MM-DD publish dates & guarantees top 15 latest videos)
        val feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
        runCatching {
            val request = Request.Builder()
                .url(feedUrl)
                .header("User-Agent", DESKTOP_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Accept-Language", "ar,en;q=0.9")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val xmlBody = response.body?.string()
                    if (!xmlBody.isNullOrBlank()) {
                        val atomEntries = parseAtomFeed(xmlBody, channelId)
                        val atomDateByVideoId = atomEntries.associate { it.videoId to it.publishedAt }
                        for (idx in rawVideoEntities.indices) {
                            val item = rawVideoEntities[idx]
                            val exactDate = atomDateByVideoId[item.videoId]
                            if (!exactDate.isNullOrBlank() && item.publishedAt.isBlank()) {
                                rawVideoEntities[idx] = item.copy(publishedAt = exactDate)
                            }
                        }
                        atomEntries.forEach { entry ->
                            if (entry.isShort) rawReelEntities.add(entry) else rawVideoEntities.add(entry)
                        }
                    }
                }
            }
        }

        if (rawVideoEntities.isEmpty() && rawReelEntities.isEmpty()) {
            val piped = fetchPipedChannel(channelId)
            piped.forEach { if (it.isShort) rawReelEntities.add(it) else rawVideoEntities.add(it) }
        }

        val resolvedTitle = headerInfo.title.ifBlank { displayTitle }.ifBlank {
            (rawVideoEntities + rawReelEntities).firstOrNull()?.channelName.orEmpty()
        }.ifBlank { "قناة الناشر" }
        val resolvedHandle = headerInfo.handle.ifBlank { initialHandleHint }
        val isOfficial = RahmaCatalog.isOfficialRahmaChannelName(resolvedTitle, resolvedHandle) ||
            RahmaCatalog.isOfficialBasimChannelName(resolvedTitle, resolvedHandle)

        fun finalizeSongs(entities: List<CachedChannelMediaEntity>, forceShort: Boolean? = null): List<Song> {
            return entities
                .distinctBy { it.videoId.ifBlank { it.id } }
                .map { entity ->
                    val updatedEntity = entity.copy(
                        isShort = forceShort ?: entity.isShort,
                        channelName = if (entity.channelName.isBlank() || entity.channelName == "يوتيوب") resolvedTitle else entity.channelName,
                        channelHandle = entity.channelHandle.ifBlank { resolvedHandle },
                        channelAvatarUrl = entity.channelAvatarUrl.ifBlank { headerInfo.avatarUrl }
                    )
                    cachedEntityToSong(updatedEntity, channelId)
                }
                .let { list -> if (basimMode) RahmaCatalog.filterForBasimMode(list) else list }
        }

        val knownShortVideoIds = rawReelEntities
            .asSequence()
            .map { it.videoId }
            .filter { it.isNotBlank() }
            .toHashSet()
        val mappedVideos = finalizeSongs(
            rawVideoEntities.filter { !it.isShort && !knownShortVideoIds.contains(it.videoId) },
            forceShort = false
        )
        val mappedReels = finalizeSongs(rawReelEntities, forceShort = true)
            .filter { v -> mappedVideos.none { it.youtubeVideoId.isNotBlank() && it.youtubeVideoId == v.youtubeVideoId } }

        val enrichedPlaylists = playlists.map { pl ->
            pl.copy(
                channelId = pl.channelId.ifBlank { channelId },
                channelTitle = pl.channelTitle.ifBlank { resolvedTitle },
                channelHandle = pl.channelHandle.ifBlank { resolvedHandle }
            )
        }

        val headerTotalUploads = headerInfo.totalVideosCount?.takeIf { it > 0 }
        val reachedEndOfVideos = videosContinuation.isNullOrBlank()
        val reachedEndOfReels = reelsContinuation.isNullOrBlank()
        val resolvedTotalReelsCount = mappedReels.size
        val resolvedTotalVideosCount = when {
            reachedEndOfVideos && mappedVideos.isNotEmpty() -> mappedVideos.size
            headerTotalUploads != null -> {
                if (reachedEndOfReels && headerTotalUploads > mappedReels.size) {
                    maxOf(mappedVideos.size, headerTotalUploads - mappedReels.size)
                } else {
                    maxOf(mappedVideos.size, headerTotalUploads)
                }
            }
            else -> mappedVideos.size
        }
        val combinedOfficialCount = maxOf(
            headerTotalUploads ?: 0,
            resolvedTotalVideosCount + resolvedTotalReelsCount
        )
        val resolvedVideosCountText = headerInfo.videosCountText.ifBlank {
            if (combinedOfficialCount > 0) formatArabicVideosCountLabel(combinedOfficialCount) else ""
        }

        PublisherChannelPageData(
            channelId = channelId,
            title = resolvedTitle,
            handle = resolvedHandle,
            avatarUrl = headerInfo.avatarUrl.takeIf { it.startsWith("http", true) },
            bannerUrl = headerInfo.bannerUrl.takeIf { it.startsWith("http", true) },
            subscriberCountText = headerInfo.subscriberCountText,
            videosCountText = resolvedVideosCountText,
            totalVideosCount = resolvedTotalVideosCount.takeIf { it > 0 },
            totalReelsCount = resolvedTotalReelsCount.takeIf { it > 0 },
            totalPlaylistsCount = enrichedPlaylists.size.takeIf { it > 0 },
            description = headerInfo.description,
            isOfficial = isOfficial,
            videos = mappedVideos,
            videosContinuationToken = videosContinuation?.takeIf { it.isNotBlank() } ?: "ENDLESS_CH_VID:0",
            reels = mappedReels,
            reelsContinuationToken = reelsContinuation?.takeIf { it.isNotBlank() } ?: "ENDLESS_CH_REEL:0",
            newestVideosContinuationToken = sortChipTokens[ChannelVideoSortMode.NEWEST],
            popularVideosContinuationToken = sortChipTokens[ChannelVideoSortMode.POPULAR],
            oldestVideosContinuationToken = sortChipTokens[ChannelVideoSortMode.OLDEST],
            newestReelsContinuationToken = reelsSortChipTokens[ChannelVideoSortMode.NEWEST],
            popularReelsContinuationToken = reelsSortChipTokens[ChannelVideoSortMode.POPULAR],
            oldestReelsContinuationToken = reelsSortChipTokens[ChannelVideoSortMode.OLDEST],
            playlists = enrichedPlaylists,
            playlistsContinuationToken = playlistsContinuation?.takeIf { it.isNotBlank() } ?: "ENDLESS_CH_PL:0"
        )
    }

    suspend fun fetchChannelVideosContinuation(
        continuationToken: String,
        channelId: String,
        channelTitle: String,
        channelHandle: String,
        isShortsTab: Boolean = false,
        basimMode: Boolean = false
    ): Pair<List<Song>, String?> = withContext(Dispatchers.IO) {
        if (continuationToken.isBlank()) return@withContext emptyList<Song>() to null
        val endlessPrefix = if (isShortsTab) "ENDLESS_CH_REEL:" else "ENDLESS_CH_VID:"
        if (continuationToken.startsWith(endlessPrefix)) {
            val idx = continuationToken.substringAfter(endlessPrefix).toIntOrNull()?.coerceAtLeast(0) ?: 0
            val songs = fetchEndlessChannelMediaDiscovery(
                channelId = channelId,
                channelTitle = channelTitle,
                channelHandle = channelHandle,
                isShortsTab = isShortsTab,
                pageIndex = idx,
                basimMode = basimMode
            )
            return@withContext songs to "$endlessPrefix${idx + 1}"
        }

        val page = fetchViaInnerTubeBrowse(
            browseId = channelId.ifBlank { null },
            params = null,
            continuationToken = continuationToken,
            isShortsTab = isShortsTab,
            isOfficialBrowse = RahmaCatalog.isOfficialRahmaChannelName(channelTitle, channelHandle),
            defaultHandle = channelHandle
        )
        var songs = page.items
            .asSequence()
            .filter { if (isShortsTab) true else !it.isShort }
            .distinctBy { it.videoId.ifBlank { it.id } }
            .map {
                val fixed = it.copy(
                    isShort = isShortsTab,
                    channelName = if (it.channelName.isBlank() || it.channelName == "يوتيوب") {
                        channelTitle.ifBlank { "يوتيوب" }
                    } else it.channelName,
                    channelHandle = it.channelHandle.ifBlank { channelHandle }
                )
                cachedEntityToSong(fixed, channelId)
            }
            .toList()
            .let { if (basimMode) RahmaCatalog.filterForBasimMode(it) else it }

        if (songs.isEmpty()) {
            songs = fetchEndlessChannelMediaDiscovery(
                channelId = channelId,
                channelTitle = channelTitle,
                channelHandle = channelHandle,
                isShortsTab = isShortsTab,
                pageIndex = 0,
                basimMode = basimMode
            )
        }
        val nextTok = page.nextContinuationToken?.takeIf { it.isNotBlank() && it != continuationToken }
            ?: "${endlessPrefix}0"
        songs to nextTok
    }

    suspend fun fetchChannelSortedVideosPage(
        channelId: String,
        channelTitle: String,
        channelHandle: String,
        sortMode: ChannelVideoSortMode,
        sortContinuationToken: String? = null,
        isShortsTab: Boolean = false,
        basimMode: Boolean = false
    ): Pair<List<Song>, String?> = withContext(Dispatchers.IO) {
        if (channelId.isBlank()) return@withContext emptyList<Song>() to null

        var activeToken = sortContinuationToken?.takeIf { it.isNotBlank() }
        if (activeToken == null) {
            val tabParams = if (isShortsTab) "EgZzaG9ydHPyBgUKA5oBAA%3D%3D" else "EgZ2aWRlb3PyBgQKAjoA"
            val tabJson = withTimeoutOrNull(10_000L) {
                executeInnerTubeBrowseRaw(
                    browseId = channelId,
                    params = tabParams,
                    continuationToken = null
                )
            }
            val tabRoot = tabJson?.let { runCatching { JSONObject(it) }.getOrNull() }
            if (tabRoot != null) {
                activeToken = parseChannelSortChipTokens(tabRoot)[sortMode]
            }
        }
        if (activeToken.isNullOrBlank()) return@withContext emptyList<Song>() to null

        val firstPage = fetchViaInnerTubeBrowse(
            browseId = channelId,
            params = null,
            continuationToken = activeToken,
            isShortsTab = isShortsTab,
            isOfficialBrowse = RahmaCatalog.isOfficialRahmaChannelName(channelTitle, channelHandle),
            defaultHandle = channelHandle
        )

        val collected = mutableListOf<CachedChannelMediaEntity>()
        collected.addAll(firstPage.items)
        var nextTok = firstPage.nextContinuationToken?.takeIf { it.isNotBlank() && it != activeToken }

        // Load a second oldest/popular page immediately so users see a rich oldest-first catalog right away
        if (collected.isNotEmpty() && !nextTok.isNullOrBlank() && collected.size < 60) {
            val secondPage = withTimeoutOrNull(6_000L) {
                fetchViaInnerTubeBrowse(
                    browseId = channelId,
                    params = null,
                    continuationToken = nextTok,
                    isShortsTab = isShortsTab,
                    isOfficialBrowse = RahmaCatalog.isOfficialRahmaChannelName(channelTitle, channelHandle),
                    defaultHandle = channelHandle
                )
            }
            if (secondPage != null && secondPage.items.isNotEmpty()) {
                collected.addAll(secondPage.items)
                val secondTok = secondPage.nextContinuationToken?.takeIf { it.isNotBlank() && it != nextTok }
                nextTok = secondTok
            }
        }

        val songs = collected
            .asSequence()
            .filter { if (isShortsTab) true else !it.isShort }
            .distinctBy { it.videoId.ifBlank { it.id } }
            .map {
                val fixed = it.copy(
                    isShort = isShortsTab,
                    channelName = if (it.channelName.isBlank() || it.channelName == "يوتيوب") {
                        channelTitle.ifBlank { "يوتيوب" }
                    } else it.channelName,
                    channelHandle = it.channelHandle.ifBlank { channelHandle }
                )
                cachedEntityToSong(fixed, channelId)
            }
            .toList()
            .let { if (basimMode) RahmaCatalog.filterForBasimMode(it) else it }

        songs to nextTok
    }

    private fun fetchEndlessChannelMediaDiscovery(
        channelId: String,
        channelTitle: String,
        channelHandle: String,
        isShortsTab: Boolean,
        pageIndex: Int,
        basimMode: Boolean
    ): List<Song> {
        val baseName = channelTitle.ifBlank { channelHandle.removePrefix("@") }.ifBlank { "يوتيوب" }
        val modifiers = if (isShortsTab) {
            listOf("#shorts", "شورتس #shorts", "مقاطع قصيرة #shorts", "لقطات #shorts")
        } else {
            listOf("فيديوهات", "الأكثر مشاهدة", "حفلات", "جديد", "مختارات", "لقاءات")
        }
        val q = "$baseName ${modifiers[pageIndex % modifiers.size]}"
        val items = fetchViaInnerTubeSearchPage(
            query = q,
            isShortsQuery = isShortsTab,
            officialChannelId = channelId.ifBlank { null }
        ).items.ifEmpty {
            fetchViaPipedSearch(q, channelId.ifBlank { null })
        }
        val songs = items
            .distinctBy { it.videoId.ifBlank { it.id } }
            .map {
                val fixed = it.copy(
                    isShort = isShortsTab,
                    channelName = it.channelName.ifBlank { baseName },
                    channelHandle = it.channelHandle.ifBlank { channelHandle }
                )
                cachedEntityToSong(fixed, channelId)
            }
        return if (basimMode) RahmaCatalog.filterForBasimMode(songs) else songs
    }

    suspend fun fetchChannelPlaylistsContinuation(
        continuationToken: String,
        channelId: String,
        channelTitle: String,
        channelHandle: String
    ): Pair<List<ChannelPlaylist>, String?> = withContext(Dispatchers.IO) {
        if (continuationToken.startsWith("ENDLESS_CH_PL:")) {
            val idx = continuationToken.substringAfter("ENDLESS_CH_PL:").toIntOrNull()?.coerceAtLeast(0) ?: 0
            val baseName = channelTitle.ifBlank { channelHandle.removePrefix("@") }.ifBlank { "يوتيوب" }
            val modifiers = listOf("قائمة تشغيل", "ألبوم", "سلسلة", "مختارات", "حفلات", "مجموعة")
            val query = "$baseName ${modifiers[idx % modifiers.size]}"
            val jsonText = executeInnerTubeSearchRaw(
                query = query,
                continuationToken = null,
                params = "EgIQAw%3D%3D"
            )
            val playlists = if (!jsonText.isNullOrBlank()) {
                parseChannelPlaylistsFromInnerTube(
                    jsonText = jsonText,
                    channelId = channelId,
                    defaultChannelTitle = channelTitle,
                    defaultChannelHandle = channelHandle
                ).first
            } else {
                emptyList()
            }
            return@withContext playlists to "ENDLESS_CH_PL:${idx + 1}"
        }

        val nextJson = executeInnerTubeBrowseRaw(
            browseId = null,
            params = null,
            continuationToken = continuationToken
        )
        if (!nextJson.isNullOrBlank()) {
            val (morePl, nextTok) = parseChannelPlaylistsFromInnerTube(
                jsonText = nextJson,
                channelId = channelId,
                defaultChannelTitle = channelTitle,
                defaultChannelHandle = channelHandle
            )
            if (morePl.isNotEmpty()) {
                val resolvedNext = nextTok?.takeIf { it.isNotBlank() && it != continuationToken } ?: "ENDLESS_CH_PL:0"
                return@withContext morePl to resolvedNext
            }
        }
        return@withContext fetchChannelPlaylistsContinuation(
            continuationToken = "ENDLESS_CH_PL:0",
            channelId = channelId,
            channelTitle = channelTitle,
            channelHandle = channelHandle
        )
    }

    suspend fun fetchPlaylistSongs(
        playlistId: String,
        fallbackChannelName: String = "",
        fallbackChannelHandle: String = "",
        fallbackChannelId: String = "",
        firstVideoId: String = "",
        basimMode: Boolean = false
    ): List<Song> {
        return fetchPlaylistSongsPage(
            playlistId = playlistId,
            fallbackChannelName = fallbackChannelName,
            fallbackChannelHandle = fallbackChannelHandle,
            fallbackChannelId = fallbackChannelId,
            firstVideoId = firstVideoId,
            basimMode = basimMode
        ).first
    }

    suspend fun fetchPlaylistSongsPage(
        playlistId: String,
        fallbackChannelName: String = "",
        fallbackChannelHandle: String = "",
        fallbackChannelId: String = "",
        firstVideoId: String = "",
        basimMode: Boolean = false
    ): Pair<List<Song>, String?> = withContext(Dispatchers.IO) {
        val rawId = playlistId.trim()
        if (rawId.isBlank()) return@withContext emptyList<Song>() to null
        val cleanPlId = rawId.removePrefix("VL")
        val primaryBrowseId = if (
            cleanPlId.startsWith("PL") ||
            cleanPlId.startsWith("OLAK") ||
            cleanPlId.startsWith("UU") ||
            cleanPlId.startsWith("FL") ||
            cleanPlId.startsWith("RD") ||
            cleanPlId.startsWith("LL")
        ) {
            "VL$cleanPlId"
        } else {
            cleanPlId
        }

        val collected = linkedMapOf<String, Song>()
        var lastContinuationToken: String? = null
        fun addUnique(items: List<Song>) {
            items.forEach { s ->
                val key = s.youtubeVideoId.ifBlank { s.id }
                if (key.isNotBlank() && !collected.containsKey(key)) {
                    collected[key] = s
                }
            }
        }

        // Tier 1: InnerTube Browse (Web client, then Android client if empty, then raw browseId)
        val browseTargets = listOf(primaryBrowseId, cleanPlId).distinct()
        for (targetBrowseId in browseTargets) {
            if (collected.isNotEmpty()) break
            for (useAndroid in listOf(false, true)) {
                val page1Json = executeInnerTubeBrowseRaw(
                    browseId = targetBrowseId,
                    params = null,
                    continuationToken = null,
                    useAndroidClient = useAndroid
                )
                if (!page1Json.isNullOrBlank()) {
                    val (songs1, initialCont) = parsePlaylistVideosFromInnerTube(
                        jsonText = page1Json,
                        fallbackChannelName = fallbackChannelName,
                        fallbackChannelHandle = fallbackChannelHandle,
                        fallbackChannelId = fallbackChannelId
                    )
                    addUnique(songs1)
                    var nextTok = initialCont
                    var hop = 0
                    while (!nextTok.isNullOrBlank() && hop < 3 && collected.size < 120) {
                        val pageNextJson = executeInnerTubeBrowseRaw(
                            browseId = null,
                            params = null,
                            continuationToken = nextTok,
                            useAndroidClient = useAndroid
                        ) ?: break
                        val (moreSongs, afterTok) = parsePlaylistVideosFromInnerTube(
                            jsonText = pageNextJson,
                            fallbackChannelName = fallbackChannelName,
                            fallbackChannelHandle = fallbackChannelHandle,
                            fallbackChannelId = fallbackChannelId
                        )
                        if (moreSongs.isEmpty()) break
                        addUnique(moreSongs)
                        nextTok = if (afterTok == nextTok) null else afterTok
                        hop++
                    }
                    lastContinuationToken = nextTok
                    if (collected.isNotEmpty()) break
                }
            }
        }

        // Tier 2: InnerTube /next playlist queue endpoint (returns playlistPanelVideoRenderer reliably even for Mix/Radio/Music playlists)
        if (collected.isEmpty()) {
            val nextJson = executeInnerTubeNextPlaylistRaw(
                playlistId = cleanPlId,
                videoId = firstVideoId.trim()
            )
            if (!nextJson.isNullOrBlank()) {
                val (nextSongs, nextCont) = parsePlaylistVideosFromInnerTube(
                    jsonText = nextJson,
                    fallbackChannelName = fallbackChannelName,
                    fallbackChannelHandle = fallbackChannelHandle,
                    fallbackChannelId = fallbackChannelId
                )
                addUnique(nextSongs)
                if (lastContinuationToken.isNullOrBlank()) lastContinuationToken = nextCont
            }
        }

        // Tier 3: Desktop YouTube HTML playlist page (ytInitialData)
        if (collected.isEmpty()) {
            addUnique(
                fetchPlaylistSongsHtmlFallback(
                    playlistId = cleanPlId,
                    fallbackChannelName = fallbackChannelName,
                    fallbackChannelHandle = fallbackChannelHandle,
                    fallbackChannelId = fallbackChannelId
                )
            )
        }

        // Tier 4: YouTube Official Playlist Atom Feed
        if (collected.isEmpty()) {
            addUnique(
                fetchPlaylistAtomSongs(
                    playlistId = cleanPlId,
                    fallbackChannelName = fallbackChannelName,
                    fallbackChannelHandle = fallbackChannelHandle,
                    fallbackChannelId = fallbackChannelId
                )
            )
        }

        // Tier 5: Piped & Invidious open API playlist mirrors
        if (collected.isEmpty()) {
            addUnique(
                fetchPipedPlaylistSongs(
                    playlistId = cleanPlId,
                    fallbackChannelName = fallbackChannelName,
                    fallbackChannelHandle = fallbackChannelHandle,
                    fallbackChannelId = fallbackChannelId
                )
            )
        }
        if (collected.isEmpty()) {
            addUnique(
                fetchInvidiousPlaylistSongs(
                    playlistId = cleanPlId,
                    fallbackChannelName = fallbackChannelName,
                    fallbackChannelHandle = fallbackChannelHandle,
                    fallbackChannelId = fallbackChannelId
                )
            )
        }

        val all = collected.values.toList()
        val scoped = if (basimMode) RahmaCatalog.filterForBasimMode(all) else all
        scoped to lastContinuationToken?.takeIf { it.isNotBlank() }
    }

    suspend fun fetchPlaylistContinuation(
        continuationToken: String,
        playlistId: String,
        playlistTitle: String = "",
        fallbackChannelName: String = "",
        fallbackChannelHandle: String = "",
        fallbackChannelId: String = "",
        basimMode: Boolean = false
    ): Pair<List<Song>, String?> = withContext(Dispatchers.IO) {
        // Strictly return ONLY genuine items inside this YouTube playlist — never append external search results.
        if (continuationToken.isBlank() || continuationToken.startsWith("ENDLESS_PL:")) {
            return@withContext emptyList<Song>() to null
        }

        val nextJson = executeInnerTubeBrowseRaw(
            browseId = null,
            params = null,
            continuationToken = continuationToken
        )
        if (!nextJson.isNullOrBlank()) {
            val (moreSongs, afterTok) = parsePlaylistVideosFromInnerTube(
                jsonText = nextJson,
                fallbackChannelName = fallbackChannelName,
                fallbackChannelHandle = fallbackChannelHandle,
                fallbackChannelId = fallbackChannelId
            )
            if (moreSongs.isNotEmpty()) {
                val scoped = if (basimMode) RahmaCatalog.filterForBasimMode(moreSongs) else moreSongs
                val resolvedNext = afterTok?.takeIf { it.isNotBlank() && it != continuationToken }
                return@withContext scoped to resolvedNext
            }
        }
        return@withContext emptyList<Song>() to null
    }

    private fun resolveAnyChannelId(
        channelIdOrHandle: String,
        channelDisplayTitle: String,
        fallbackVideoId: String
    ): String? {
        if (channelIdOrHandle.startsWith("UC") && channelIdOrHandle.length >= 20) {
            return channelIdOrHandle
        }
        if (channelIdOrHandle.startsWith("http", ignoreCase = true)) {
            resolveChannelIdFromHandle(channelIdOrHandle)?.let { return it }
        }
        if (channelIdOrHandle.startsWith("@")) {
            resolveChannelIdFromHandle("https://www.youtube.com/$channelIdOrHandle")?.let { return it }
        }
        if (channelIdOrHandle.isNotBlank() && !channelIdOrHandle.contains(" ")) {
            resolveChannelIdFromHandle("https://www.youtube.com/@$channelIdOrHandle")?.let { return it }
        }
        if (fallbackVideoId.isNotBlank()) {
            resolveChannelIdFromVideoId(fallbackVideoId)?.let { return it }
        }
        val query = channelDisplayTitle.ifBlank { channelIdOrHandle }
        if (query.isNotBlank()) {
            searchChannelIdByQuery(query)?.let { return it }
        }
        return null
    }

    private fun resolveChannelIdFromVideoId(videoId: String): String? {
        if (videoId.isBlank()) return null
        return runCatching {
            val payload = JSONObject().apply {
                put("videoId", videoId)
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20260401.01.00")
                        put("hl", "ar")
                        put("gl", "IQ")
                    })
                })
            }.toString()
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/next?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", BROWSER_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Origin", "https://www.youtube.com")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                Regex(""""browseId"\s*:\s*"(UC[a-zA-Z0-9_-]{20,})"""").find(body)?.groupValues?.getOrNull(1)
            }
        }.getOrNull()
    }

    private fun searchChannelIdByQuery(query: String): String? {
        return runCatching {
            val payload = JSONObject().apply {
                put("query", query)
                put("params", "EgIQAg%3D%3D") // Channels filter
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20260401.01.00")
                        put("hl", "ar")
                        put("gl", "IQ")
                    })
                })
            }.toString()
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", BROWSER_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Origin", "https://www.youtube.com")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val channelMatch = Regex(""""channelRenderer"\s*:\s*\{[^}]*"channelId"\s*:\s*"(UC[a-zA-Z0-9_-]{20,})"""").find(body)
                channelMatch?.groupValues?.getOrNull(1)
                    ?: Regex(""""browseId"\s*:\s*"(UC[a-zA-Z0-9_-]{20,})"""").find(body)?.groupValues?.getOrNull(1)
            }
        }.getOrNull()
    }

    private fun executeInnerTubeBrowseRaw(
        browseId: String?,
        params: String?,
        continuationToken: String?,
        useAndroidClient: Boolean = false
    ): String? {
        return runCatching {
            val payload = JSONObject().apply {
                if (!continuationToken.isNullOrBlank()) {
                    put("continuation", continuationToken)
                } else {
                    put("browseId", browseId ?: return null)
                    if (!params.isNullOrBlank()) {
                        put("params", params)
                    }
                }
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        if (useAndroidClient) {
                            put("clientName", "ANDROID")
                            put("clientVersion", "20.14.43")
                            put("androidSdkVersion", 34)
                        } else {
                            put("clientName", "WEB")
                            put("clientVersion", "2.20260401.01.00")
                        }
                        put("hl", "ar")
                        put("gl", "IQ")
                    })
                })
            }.toString()

            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", if (useAndroidClient) "com.google.android.youtube/20.14.43 (Linux; U; Android 14)" else DESKTOP_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            }
        }.getOrNull()
    }

    private fun executeInnerTubeNextPlaylistRaw(
        playlistId: String,
        videoId: String = ""
    ): String? {
        return runCatching {
            val payload = JSONObject().apply {
                put("playlistId", playlistId)
                if (videoId.isNotBlank()) {
                    put("videoId", videoId)
                }
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20260401.01.00")
                        put("hl", "ar")
                        put("gl", "IQ")
                    })
                })
            }.toString()

            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/next?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", DESKTOP_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/playlist?list=$playlistId")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            }
        }.getOrNull()
    }

    private fun extractChipContinuationToken(chip: JSONObject?): String {
        if (chip == null) return ""
        val nav = chip.optJSONObject("navigationEndpoint")
        nav?.optJSONObject("continuationCommand")
            ?.optString("token")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        val commands = nav?.optJSONObject("commandExecutorCommand")?.optJSONArray("commands")
        if (commands != null) {
            for (i in 0 until commands.length()) {
                commands.optJSONObject(i)
                    ?.optJSONObject("continuationCommand")
                    ?.optString("token")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { return it }
            }
        }
        val onTap = chip.optJSONObject("onTapCommand")
        onTap?.optJSONObject("continuationCommand")
            ?.optString("token")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        onTap?.optJSONObject("innertubeCommand")
            ?.optJSONObject("continuationCommand")
            ?.optString("token")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        chip.optJSONObject("reloadContinuationData")
            ?.optString("continuation")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { return it }
        return ""
    }

    internal fun parseChannelSortChipTokens(root: JSONObject): Map<ChannelVideoSortMode, String> {
        val out = mutableMapOf<ChannelVideoSortMode, String>()
        fun classifyChip(label: String, token: String) {
            if (label.isBlank() || token.isBlank()) return
            val lower = label.lowercase()
            when {
                label.contains("الأقدم") || label.contains("أقدم") || lower.contains("oldest") ->
                    out[ChannelVideoSortMode.OLDEST] = token
                label.contains("الرائجة") || label.contains("رواجا") ||
                    label.contains("شعبية") || label.contains("الأكثر مشاهدة") || lower.contains("popular") ->
                    out[ChannelVideoSortMode.POPULAR] = token
                label.contains("الأحدث") || label.contains("أحدث") || lower.contains("latest") ->
                    out[ChannelVideoSortMode.NEWEST] = token
            }
        }

        fun visit(node: Any?) {
            when (node) {
                is JSONObject -> {
                    if (node.has("feedFilterChipBarRenderer")) {
                        val contents = node.optJSONObject("feedFilterChipBarRenderer")?.optJSONArray("contents")
                        if (contents != null) {
                            val orderedTokens = mutableListOf<Pair<String, String>>()
                            for (i in 0 until contents.length()) {
                                val chip = contents.optJSONObject(i)?.optJSONObject("chipCloudChipRenderer") ?: continue
                                val label = extractRunsOrSimpleText(chip.optJSONObject("text")).trim()
                                val token = extractChipContinuationToken(chip)
                                orderedTokens.add(label to token)
                                classifyChip(label, token)
                            }
                            // Positional fallback for standard YouTube 3-chip bar: [Latest, Popular, Oldest]
                            if (orderedTokens.size >= 3) {
                                if (!out.containsKey(ChannelVideoSortMode.NEWEST) && orderedTokens[0].second.isNotBlank()) {
                                    out[ChannelVideoSortMode.NEWEST] = orderedTokens[0].second
                                }
                                if (!out.containsKey(ChannelVideoSortMode.POPULAR) && orderedTokens[1].second.isNotBlank()) {
                                    out[ChannelVideoSortMode.POPULAR] = orderedTokens[1].second
                                }
                                if (!out.containsKey(ChannelVideoSortMode.OLDEST) && orderedTokens[2].second.isNotBlank()) {
                                    out[ChannelVideoSortMode.OLDEST] = orderedTokens[2].second
                                }
                            }
                        }
                    }
                    if (node.has("chipCloudChipRenderer")) {
                        val chip = node.optJSONObject("chipCloudChipRenderer")
                        val label = extractRunsOrSimpleText(chip?.optJSONObject("text")).trim()
                        val token = extractChipContinuationToken(chip)
                        classifyChip(label, token)
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        visit(node.opt(keys.next()))
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        visit(node.opt(i))
                    }
                }
            }
        }
        visit(root)
        return out
    }

    internal fun parseCompactChannelCountInt(rawText: String): Int? {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase()
        val parsed = RahmaCatalog.parseViewsMetric(trimmed)
        if (parsed > 0L) return parsed.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return when {
            lower.contains("فيديوهان") || lower.contains("فيديوهين") -> 2
            lower.contains("فيديو واحد") || lower == "فيديو" -> 1
            else -> null
        }
    }

    internal fun formatArabicVideosCountLabel(count: Int): String {
        val safe = count.coerceAtLeast(0)
        val formatted = when {
            safe >= 1_000_000 -> {
                val n = String.format(java.util.Locale.US, "%.2f", safe / 1_000_000.0)
                    .trimEnd('0').trimEnd('.')
                "$n مليون"
            }
            safe >= 1_000 -> {
                val n = String.format(java.util.Locale.US, "%.2f", safe / 1_000.0)
                    .trimEnd('0').trimEnd('.')
                "$n ألف"
            }
            else -> safe.toString()
        }
        return "$formatted فيديو"
    }

    internal fun normalizeChannelVideosCountText(rawText: String): String {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return ""
        val parsedCount = parseCompactChannelCountInt(trimmed)
        val containsEnglishVideo = trimmed.contains("video", ignoreCase = true)
        return when {
            containsEnglishVideo && parsedCount != null -> formatArabicVideosCountLabel(parsedCount)
            trimmed.contains("فيديو") -> trimmed
            parsedCount != null -> formatArabicVideosCountLabel(parsedCount)
            else -> trimmed
        }
    }

    private fun isVideosCountMetadataText(txt: String): Boolean {
        if (txt.isBlank()) return false
        val lower = txt.lowercase()
        if (lower.contains("مشترك") || lower.contains("subscriber") ||
            lower.contains("مشاهدة") || lower.contains("view")
        ) {
            return false
        }
        return lower.contains("فيديو") || lower.contains("فيديوه") ||
            lower.contains("video") || lower.contains("مقطع")
    }

    internal fun parseChannelHeaderInfo(
        root: JSONObject,
        channelId: String,
        defaultHandle: String = ""
    ): ChannelHeaderInfo {
        val channelMeta = root.optJSONObject("metadata")?.optJSONObject("channelMetadataRenderer")
        val c4Header = root.optJSONObject("header")?.optJSONObject("c4TabbedHeaderRenderer")
        val pageHeader = root.optJSONObject("header")?.optJSONObject("pageHeaderRenderer")
        val pageHeaderVm = pageHeader?.optJSONObject("content")?.optJSONObject("pageHeaderViewModel")

        val title = channelMeta?.optString("title")?.takeIf { it.isNotBlank() }
            ?: c4Header?.optString("title")?.takeIf { it.isNotBlank() }
            ?: pageHeader?.optString("pageTitle")?.takeIf { it.isNotBlank() }
            ?: pageHeaderVm?.optJSONObject("title")?.optJSONObject("dynamicTextViewModel")
                ?.optJSONObject("text")?.optString("content")?.takeIf { it.isNotBlank() }
            ?: ""

        val vanityUrl = channelMeta?.optString("vanityChannelUrl").orEmpty()
            .ifBlank { channelMeta?.optString("channelUrl").orEmpty() }
        var handle = extractCanonicalHandle(vanityUrl).ifBlank { defaultHandle }

        var subscriberCount = extractRunsOrSimpleText(c4Header?.optJSONObject("subscriberCountText")).trim()
        var videosCountText = extractRunsOrSimpleText(c4Header?.optJSONObject("videosCountText")).trim()
        val metaRows = pageHeaderVm?.optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")
        if (metaRows != null) {
            for (r in 0 until metaRows.length()) {
                val parts = metaRows.optJSONObject(r)?.optJSONArray("metadataParts") ?: continue
                for (p in 0 until parts.length()) {
                    val txt = parts.optJSONObject(p)?.optJSONObject("text")?.optString("content")?.trim().orEmpty()
                    if (txt.startsWith("@") && handle.isBlank()) {
                        handle = txt.substringBefore(" ")
                    }
                    if (subscriberCount.isBlank() &&
                        (txt.contains("مشترك") || txt.contains("subscriber", ignoreCase = true))
                    ) {
                        subscriberCount = txt
                    }
                    if (videosCountText.isBlank() && isVideosCountMetadataText(txt)) {
                        videosCountText = txt
                    }
                }
            }
        }
        if (videosCountText.isBlank()) {
            // Check engagement/about metadata blocks when YouTube places videoCountText there
            fun findAboutVideoCount(node: Any?, depth: Int = 0): String? {
                if (depth > 8) return null
                when (node) {
                    is JSONObject -> {
                        if (node.has("videoCountText")) {
                            val candidate = when (val v = node.opt("videoCountText")) {
                                is String -> v.trim()
                                is JSONObject -> extractRunsOrSimpleText(v).trim()
                                else -> ""
                            }
                            if (isVideosCountMetadataText(candidate)) return candidate
                        }
                        if (node.has("videosCountText")) {
                            val candidate = extractRunsOrSimpleText(node.optJSONObject("videosCountText")).trim()
                            if (isVideosCountMetadataText(candidate)) return candidate
                        }
                        val keys = node.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            if (k == "contents" || k == "responseContext") continue
                            findAboutVideoCount(node.opt(k), depth + 1)?.let { return it }
                        }
                    }
                    is JSONArray -> {
                        for (i in 0 until node.length()) {
                            findAboutVideoCount(node.opt(i), depth + 1)?.let { return it }
                        }
                    }
                }
                return null
            }
            videosCountText = findAboutVideoCount(root).orEmpty()
        }
        val normalizedVideosCountText = normalizeChannelVideosCountText(videosCountText)
        val parsedTotalVideosCount = parseCompactChannelCountInt(videosCountText)

        val avatarUrl = extractLastThumbnailUrl(channelMeta?.optJSONObject("avatar")?.optJSONArray("thumbnails"))
            ?: extractLastThumbnailUrl(c4Header?.optJSONObject("avatar")?.optJSONArray("thumbnails"))
            ?: extractLastThumbnailUrl(
                pageHeaderVm?.optJSONObject("image")
                    ?.optJSONObject("decoratedAvatarViewModel")
                    ?.optJSONObject("avatar")
                    ?.optJSONObject("avatarViewModel")
                    ?.optJSONObject("image")
                    ?.optJSONArray("sources")
            )
            ?: ""

        val bannerUrl = extractLastThumbnailUrl(c4Header?.optJSONObject("banner")?.optJSONArray("thumbnails"))
            ?: extractLastThumbnailUrl(c4Header?.optJSONObject("mobileBanner")?.optJSONArray("thumbnails"))
            ?: extractLastThumbnailUrl(
                pageHeaderVm?.optJSONObject("banner")
                    ?.optJSONObject("imageBannerViewModel")
                    ?.optJSONObject("image")
                    ?.optJSONArray("sources")
            )
            ?: ""

        val description = channelMeta?.optString("description").orEmpty().trim()

        var videosParams: String? = null
        var shortsParams: String? = null
        var liveParams: String? = null
        var playlistsParams: String? = null
        val tabs = root.optJSONObject("contents")
            ?.optJSONObject("twoColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
        if (tabs != null) {
            for (i in 0 until tabs.length()) {
                val tab = tabs.optJSONObject(i)?.optJSONObject("tabRenderer") ?: continue
                val tabTitle = tab.optString("title").trim()
                val endpoint = tab.optJSONObject("endpoint") ?: continue
                val tabUrl = endpoint.optJSONObject("commandMetadata")
                    ?.optJSONObject("webCommandMetadata")
                    ?.optString("url").orEmpty()
                val browse = endpoint.optJSONObject("browseEndpoint") ?: continue
                val params = browse.optString("params").trim()
                if (params.isBlank()) continue
                when {
                    tabUrl.endsWith("/videos", ignoreCase = true) ||
                        tabTitle.contains("الفيديوهات") ||
                        tabTitle.equals("Videos", ignoreCase = true) -> {
                        if (videosParams == null) videosParams = params
                    }
                    tabUrl.endsWith("/shorts", ignoreCase = true) ||
                        tabTitle.contains("Shorts", ignoreCase = true) ||
                        tabTitle.contains("الريلز") ||
                        tabTitle.contains("قصيرة") -> {
                        if (shortsParams == null) shortsParams = params
                    }
                    tabUrl.endsWith("/streams", ignoreCase = true) ||
                        tabTitle.contains("بث مباشر") ||
                        tabTitle.equals("Live", ignoreCase = true) -> {
                        if (liveParams == null) liveParams = params
                    }
                    tabUrl.endsWith("/playlists", ignoreCase = true) ||
                        tabTitle.contains("قوائم التشغيل") ||
                        tabTitle.equals("Playlists", ignoreCase = true) -> {
                        if (playlistsParams == null) playlistsParams = params
                    }
                }
            }
        }

        return ChannelHeaderInfo(
            title = title,
            handle = handle,
            avatarUrl = avatarUrl,
            bannerUrl = bannerUrl,
            subscriberCountText = subscriberCount,
            videosCountText = normalizedVideosCountText,
            totalVideosCount = parsedTotalVideosCount,
            description = description,
            videosTabParams = videosParams,
            shortsTabParams = shortsParams,
            liveTabParams = liveParams,
            playlistsTabParams = playlistsParams
        )
    }

    internal fun parseChannelPlaylistsFromInnerTube(
        jsonText: String,
        channelId: String,
        defaultChannelTitle: String = "",
        defaultChannelHandle: String = ""
    ): Pair<List<ChannelPlaylist>, String?> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull()
            ?: return emptyList<ChannelPlaylist>() to null
        val out = mutableListOf<ChannelPlaylist>()
        val seenIds = HashSet<String>()

        fun addPlaylist(pl: ChannelPlaylist) {
            val cleanId = pl.id.trim().removePrefix("VL")
            if (cleanId.isNotBlank() && pl.title.isNotBlank() && seenIds.add(cleanId)) {
                out.add(pl.copy(id = cleanId))
            }
        }

        fun visit(node: Any?) {
            when (node) {
                is JSONObject -> {
                    if (node.has("gridPlaylistRenderer")) {
                        val r = node.getJSONObject("gridPlaylistRenderer")
                        val plId = r.optString("playlistId").trim()
                        val title = extractRunsOrSimpleText(r.optJSONObject("title")).trim()
                        val thumb = extractLastThumbnailUrl(r.optJSONObject("thumbnail")?.optJSONArray("thumbnails"))
                            ?: extractLastThumbnailUrl(
                                r.optJSONObject("thumbnailRenderer")
                                    ?.optJSONObject("playlistVideoThumbnailRenderer")
                                    ?.optJSONObject("thumbnail")
                                    ?.optJSONArray("thumbnails")
                            )
                        val countText = extractRunsOrSimpleText(r.optJSONObject("videoCountText"))
                            .ifBlank { extractRunsOrSimpleText(r.optJSONObject("videoCountShortText")) }
                            .trim()
                        val countInt = Regex("""\d+""").find(countText.replace(",", ""))?.value?.toIntOrNull() ?: 0
                        val firstVideoId = r.optJSONObject("navigationEndpoint")
                            ?.optJSONObject("watchEndpoint")
                            ?.optString("videoId").orEmpty()
                        if (plId.isNotBlank() && title.isNotBlank()) {
                            addPlaylist(
                                ChannelPlaylist(
                                    id = plId,
                                    title = title,
                                    thumbnailUrl = thumb,
                                    videoCountText = countText,
                                    videoCount = countInt,
                                    channelId = channelId,
                                    channelTitle = defaultChannelTitle,
                                    channelHandle = defaultChannelHandle,
                                    firstVideoId = firstVideoId
                                )
                            )
                        }
                    }

                    if (node.has("playlistRenderer")) {
                        val r = node.getJSONObject("playlistRenderer")
                        val plId = r.optString("playlistId").trim()
                        val title = extractRunsOrSimpleText(r.optJSONObject("title")).trim()
                        val thumbArr = r.optJSONArray("thumbnails")?.optJSONObject(0)?.optJSONArray("thumbnails")
                            ?: r.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                        val thumb = extractLastThumbnailUrl(thumbArr)
                        val countNum = r.optString("videoCount").toIntOrNull() ?: 0
                        val countText = extractRunsOrSimpleText(r.optJSONObject("videoCountText"))
                            .ifBlank { if (countNum > 0) "$countNum فيديو" else "" }
                        val bylineObj = r.optJSONObject("longBylineText")
                            ?: r.optJSONObject("shortBylineText")
                            ?: r.optJSONObject("ownerText")
                        val bylineChannelTitle = defaultChannelTitle.ifBlank {
                            extractRunsOrSimpleText(bylineObj).trim()
                        }
                        val bylineChannelId = channelId.ifBlank {
                            bylineObj?.optJSONArray("runs")?.optJSONObject(0)
                                ?.optJSONObject("navigationEndpoint")
                                ?.optJSONObject("browseEndpoint")
                                ?.optString("browseId")
                                ?.takeIf { it.startsWith("UC") }
                                .orEmpty()
                        }
                        if (plId.isNotBlank() && title.isNotBlank()) {
                            addPlaylist(
                                ChannelPlaylist(
                                    id = plId,
                                    title = title,
                                    thumbnailUrl = thumb,
                                    videoCountText = countText,
                                    videoCount = countNum,
                                    channelId = bylineChannelId,
                                    channelTitle = bylineChannelTitle,
                                    channelHandle = defaultChannelHandle
                                )
                            )
                        }
                    }

                    if (node.has("lockupViewModel")) {
                        val vm = node.getJSONObject("lockupViewModel")
                        val contentType = vm.optString("contentType")
                        val cmd = vm.optJSONObject("rendererContext")
                            ?.optJSONObject("commandContext")
                            ?.optJSONObject("onTap")
                            ?.optJSONObject("innertubeCommand")
                        val browseId = cmd?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
                        val watchPlId = cmd?.optJSONObject("watchEndpoint")?.optString("playlistId").orEmpty()
                        val watchVidId = cmd?.optJSONObject("watchEndpoint")?.optString("videoId").orEmpty()
                        val contentId = vm.optString("contentId").trim()

                        val isPlaylist = contentType == "LOCKUP_CONTENT_TYPE_PLAYLIST" ||
                            contentType == "LOCKUP_CONTENT_TYPE_PODCAST" ||
                            browseId.startsWith("VL") ||
                            browseId.startsWith("PL") ||
                            browseId.startsWith("OLAK") ||
                            browseId.startsWith("MPREb_") ||
                            watchPlId.isNotBlank()

                        val plId = when {
                            watchPlId.isNotBlank() -> watchPlId
                            browseId.startsWith("VL") -> browseId.removePrefix("VL")
                            contentId.startsWith("PL") || contentId.startsWith("OLAK") || contentId.startsWith("VL") ->
                                contentId.removePrefix("VL")
                            browseId.startsWith("PL") || browseId.startsWith("OLAK") || browseId.startsWith("MPREb_") -> browseId
                            contentId.isNotBlank() -> contentId.removePrefix("VL")
                            else -> ""
                        }

                        if (isPlaylist && plId.isNotBlank()) {
                            val metaVm = vm.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
                            val title = metaVm?.optJSONObject("title")?.optString("content")?.trim().orEmpty()
                            val primaryThumbVm = vm.optJSONObject("contentImage")
                                ?.optJSONObject("collectionThumbnailViewModel")
                                ?.optJSONObject("primaryThumbnail")
                                ?.optJSONObject("thumbnailViewModel")
                                ?: vm.optJSONObject("contentImage")
                                    ?.optJSONObject("thumbnailViewModel")
                            val thumb = extractLastThumbnailUrl(
                                primaryThumbVm?.optJSONObject("image")?.optJSONArray("sources")
                            )
                            var badgeCountText = ""
                            val overlays = primaryThumbVm?.optJSONArray("overlays")
                            if (overlays != null) {
                                for (i in 0 until overlays.length()) {
                                    val badges = overlays.optJSONObject(i)
                                        ?.optJSONObject("thumbnailOverlayBadgeViewModel")
                                        ?.optJSONArray("thumbnailBadges") ?: continue
                                    for (b in 0 until badges.length()) {
                                        val txt = badges.optJSONObject(b)
                                            ?.optJSONObject("thumbnailBadgeViewModel")
                                            ?.optString("text")?.trim().orEmpty()
                                        if (txt.isNotBlank()) {
                                            badgeCountText = txt
                                            break
                                        }
                                    }
                                    if (badgeCountText.isNotBlank()) break
                                }
                            }
                            val countInt = Regex("""\d+""").find(badgeCountText.replace(",", ""))?.value?.toIntOrNull() ?: 0
                            val extractedThumbVid = watchVidId.ifBlank {
                                thumb?.let { Regex("""/vi/([a-zA-Z0-9_-]{11})/""").find(it)?.groupValues?.getOrNull(1) }.orEmpty()
                            }
                            var resolvedChannelTitle = defaultChannelTitle
                            if (resolvedChannelTitle.isBlank()) {
                                val rows = metaVm?.optJSONObject("metadata")
                                    ?.optJSONObject("contentMetadataViewModel")
                                    ?.optJSONArray("metadataRows")
                                val firstPart = rows?.optJSONObject(0)
                                    ?.optJSONArray("metadataParts")
                                    ?.optJSONObject(0)
                                    ?.optJSONObject("text")
                                    ?.optString("content")
                                    ?.trim().orEmpty()
                                if (firstPart.isNotBlank() && !firstPart.contains("قائمة") && !firstPart.contains("playlist", true)) {
                                    resolvedChannelTitle = firstPart
                                }
                            }
                            if (title.isNotBlank()) {
                                addPlaylist(
                                    ChannelPlaylist(
                                        id = plId,
                                        title = title,
                                        thumbnailUrl = thumb,
                                        videoCountText = badgeCountText,
                                        videoCount = countInt,
                                        channelId = channelId,
                                        channelTitle = resolvedChannelTitle,
                                        channelHandle = defaultChannelHandle,
                                        firstVideoId = extractedThumbVid
                                    )
                                )
                            }
                        }
                    }

                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key != "gridPlaylistRenderer" && key != "playlistRenderer" && key != "lockupViewModel") {
                            visit(node.opt(key))
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        visit(node.opt(i))
                    }
                }
            }
        }

        visit(root)
        val continuation = extractContinuationToken(root)
        return out to continuation
    }

    internal fun parsePlaylistVideosFromInnerTube(
        jsonText: String,
        fallbackChannelName: String = "",
        fallbackChannelHandle: String = "",
        fallbackChannelId: String = ""
    ): Pair<List<Song>, String?> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull()
            ?: return emptyList<Song>() to null
        val out = mutableListOf<Song>()
        val seenVideoIds = HashSet<String>()

        fun addSongIfUnique(song: Song?) {
            if (song == null || song.youtubeVideoId.isBlank()) return
            if (seenVideoIds.add(song.youtubeVideoId)) {
                out.add(song)
            }
        }

        fun parseRenderer(r: JSONObject) {
            val videoId = r.optString("videoId").trim()
            if (videoId.isBlank() || seenVideoIds.contains(videoId)) return
            val title = extractRunsOrSimpleText(r.optJSONObject("title")).trim()
            if (title.isBlank() || title == "[Private video]" || title == "[Deleted video]") return

            val bylineRun = r.optJSONObject("shortBylineText")?.optJSONArray("runs")?.optJSONObject(0)
                ?: r.optJSONObject("longBylineText")?.optJSONArray("runs")?.optJSONObject(0)
            val channelName = extractRunsOrSimpleText(r.optJSONObject("shortBylineText"))
                .ifBlank { extractRunsOrSimpleText(r.optJSONObject("longBylineText")) }
                .ifBlank { fallbackChannelName }
                .ifBlank { "يوتيوب" }
            val browseEp = bylineRun?.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
            val ownerChannelId = browseEp?.optString("browseId").orEmpty().ifBlank { fallbackChannelId }
            val ownerHandle = extractCanonicalHandle(browseEp?.optString("canonicalBaseUrl").orEmpty())
                .ifBlank { fallbackChannelHandle }

            val premiere = PremiereMetadataParser.extractFromVideoRenderer(r)
            val lengthText = extractRunsOrSimpleText(r.optJSONObject("lengthText")).trim()
            val isShort = !premiere.isUpcomingPremiere &&
                (title.contains("#shorts", ignoreCase = true) || isUnderOneMinute(lengthText))
            val thumb = extractLastThumbnailUrl(r.optJSONObject("thumbnail")?.optJSONArray("thumbnails"))
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            val videoInfo = extractRunsOrSimpleText(r.optJSONObject("videoInfo"))
                .ifBlank { extractRunsOrSimpleText(r.optJSONObject("shortViewCountText")) }
                .ifBlank { extractRunsOrSimpleText(r.optJSONObject("viewCountText")) }
                .trim()
            val snippetText = extractVideoSnippetText(r)
            val richDesc = if (snippetText.isNotBlank()) {
                "$snippetText • $title • $channelName"
            } else {
                "$title • $channelName"
            }

            addSongIfUnique(
                Song(
                    id = "ch_$videoId",
                    title = title,
                    arabicTitle = title,
                    category = classifyCategory(title, richDesc, isShort),
                    durationFormatted = lengthText.ifBlank {
                        when {
                            premiere.isUpcomingPremiere -> "عرض أول"
                            isShort -> "ريلز"
                            else -> "فيديو"
                        }
                    },
                    viewsCount = videoInfo,
                    composer = channelName,
                    lyricist = channelName,
                    description = richDesc,
                    lyrics = richDesc,
                    youtubeVideoId = videoId,
                    thumbnailUrl = thumb,
                    sourcePlatform = channelName,
                    externalUrl = if (isShort) "https://www.youtube.com/shorts/$videoId" else "https://www.youtube.com/watch?v=$videoId",
                    isShort = isShort,
                    channelHandle = ownerHandle,
                    channelId = ownerChannelId,
                    isUpcomingPremiere = premiere.isUpcomingPremiere,
                    premiereStartTimeMs = premiere.scheduledStartTimeMs
                )
            )
        }

        fun parseMusicTrackItem(r: JSONObject) {
            val videoId = r.optJSONObject("playlistItemData")?.optString("videoId")?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: r.optJSONObject("overlay")
                    ?.optJSONObject("musicItemThumbnailOverlayRenderer")
                    ?.optJSONObject("content")
                    ?.optJSONObject("musicPlayButtonRenderer")
                    ?.optJSONObject("playNavigationEndpoint")
                    ?.optJSONObject("watchEndpoint")
                    ?.optString("videoId")
                    ?.trim()
                ?: return
            if (seenVideoIds.contains(videoId)) return
            val cols = r.optJSONArray("flexColumns")
            val title = cols?.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
                ?.let { extractRunsOrSimpleText(it) }
                ?.trim()
                .orEmpty()
            if (title.isBlank()) return
            val subText = cols?.optJSONObject(1)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
                ?.let { extractRunsOrSimpleText(it) }
                ?.trim()
                .orEmpty()
            val channelName = fallbackChannelName.ifBlank { subText.substringBefore("•").trim() }.ifBlank { "يوتيوب" }
            val thumb = extractLastThumbnailUrl(
                r.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
                    ?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            addSongIfUnique(
                Song(
                    id = "ch_$videoId",
                    title = title,
                    arabicTitle = title,
                    category = classifyCategory(title, subText, false),
                    durationFormatted = "فيديو",
                    composer = channelName,
                    lyricist = channelName,
                    youtubeVideoId = videoId,
                    thumbnailUrl = thumb,
                    sourcePlatform = channelName,
                    externalUrl = "https://www.youtube.com/watch?v=$videoId",
                    isShort = false,
                    channelHandle = fallbackChannelHandle,
                    channelId = fallbackChannelId
                )
            )
        }

        fun visit(node: Any?) {
            when (node) {
                is JSONObject -> {
                    if (node.has("playlistVideoRenderer")) {
                        parseRenderer(node.getJSONObject("playlistVideoRenderer"))
                    }
                    if (node.has("playlistPanelVideoRenderer")) {
                        parseRenderer(node.getJSONObject("playlistPanelVideoRenderer"))
                    }
                    if (node.has("videoRenderer")) {
                        parseRenderer(node.getJSONObject("videoRenderer"))
                    }
                    if (node.has("gridVideoRenderer")) {
                        parseRenderer(node.getJSONObject("gridVideoRenderer"))
                    }
                    if (node.has("compactVideoRenderer")) {
                        parseRenderer(node.getJSONObject("compactVideoRenderer"))
                    }
                    if (node.has("musicResponsiveListItemRenderer")) {
                        parseMusicTrackItem(node.getJSONObject("musicResponsiveListItemRenderer"))
                    }
                    if (node.has("lockupViewModel")) {
                        parseVideoLockupViewModel(
                            vm = node.getJSONObject("lockupViewModel"),
                            isShortsHint = false,
                            officialChannelId = fallbackChannelId,
                            defaultChannelName = fallbackChannelName,
                            defaultChannelHandle = fallbackChannelHandle,
                            defaultChannelAvatar = "",
                            defaultIsOfficial = false
                        )?.let { entity ->
                            addSongIfUnique(cachedEntityToSong(entity, fallbackChannelId))
                        }
                    }
                    if (node.has("reelItemRenderer")) {
                        parseReelItemRenderer(
                            renderer = node.getJSONObject("reelItemRenderer"),
                            defaultChannelName = fallbackChannelName,
                            defaultChannelHandle = fallbackChannelHandle
                        )?.let { addSongIfUnique(cachedEntityToSong(it, fallbackChannelId)) }
                    }
                    if (node.has("shortsLockupViewModel")) {
                        parseShortsLockupViewModel(
                            vm = node.getJSONObject("shortsLockupViewModel"),
                            defaultChannelName = fallbackChannelName,
                            defaultChannelHandle = fallbackChannelHandle
                        )?.let { addSongIfUnique(cachedEntityToSong(it, fallbackChannelId)) }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key != "playlistVideoRenderer" &&
                            key != "playlistPanelVideoRenderer" &&
                            key != "videoRenderer" &&
                            key != "gridVideoRenderer" &&
                            key != "compactVideoRenderer" &&
                            key != "musicResponsiveListItemRenderer" &&
                            key != "lockupViewModel" &&
                            key != "reelItemRenderer" &&
                            key != "shortsLockupViewModel"
                        ) {
                            visit(node.opt(key))
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        visit(node.opt(i))
                    }
                }
            }
        }

        visit(root)
        val continuation = extractContinuationToken(root)
        return out to continuation
    }

    private fun extractYtInitialDataJson(html: String): String? {
        val objectMarkers = listOf("var ytInitialData = {", "window[\"ytInitialData\"] = {")
        for (marker in objectMarkers) {
            val startIdx = html.indexOf(marker)
            if (startIdx == -1) continue
            val braceStart = html.indexOf('{', startIdx)
            if (braceStart == -1) continue
            var depth = 0
            var inString = false
            var escaped = false
            var i = braceStart
            while (i < html.length) {
                val c = html[i]
                if (escaped) {
                    escaped = false
                } else if (c == '\\' && inString) {
                    escaped = true
                } else if (c == '"') {
                    inString = !inString
                } else if (!inString) {
                    if (c == '{') depth++
                    else if (c == '}') {
                        depth--
                        if (depth == 0) {
                            return html.substring(braceStart, i + 1)
                        }
                    }
                }
                i++
            }
        }
        // Mobile escaped string variant: var ytInitialData = '\x7b...\x7d';
        val escapedMatch = Regex("""var ytInitialData\s*=\s*'([^']+)'\s*;""").find(html)
        if (escapedMatch != null) {
            val rawEscaped = escapedMatch.groupValues[1]
            val unescaped = rawEscaped
                .replace("\\x7b", "{")
                .replace("\\x7d", "}")
                .replace("\\x22", "\"")
                .replace("\\x5b", "[")
                .replace("\\x5d", "]")
                .replace("\\x3d", "=")
                .replace("\\x26", "&")
                .replace("\\'", "'")
                .replace("\\\\", "\\")
            if (unescaped.startsWith("{")) return unescaped
        }
        return null
    }

    private fun fetchChannelVideosFromHtmlFallback(
        channelId: String,
        isShortsTab: Boolean,
        defaultChannelTitle: String,
        defaultChannelHandle: String
    ): List<CachedChannelMediaEntity> {
        return runCatching {
            val suffix = if (isShortsTab) "shorts" else "videos"
            val req = Request.Builder()
                .url("https://www.youtube.com/channel/$channelId/$suffix?hl=ar")
                .header("User-Agent", DESKTOP_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Accept-Language", "ar,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val html = resp.body?.string() ?: return@use emptyList()
                val jsonText = extractYtInitialDataJson(html) ?: return@use emptyList()
                val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return@use emptyList()
                val parsed = mutableListOf<CachedChannelMediaEntity>()
                collectInnerTubeRenderers(
                    node = root,
                    out = parsed,
                    isShortsHint = isShortsTab,
                    officialChannelId = channelId,
                    defaultChannelName = defaultChannelTitle,
                    defaultChannelHandle = defaultChannelHandle
                )
                parsed
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchChannelPlaylistsFromHtmlFallback(
        channelId: String,
        defaultChannelTitle: String,
        defaultChannelHandle: String
    ): List<ChannelPlaylist> {
        return runCatching {
            val req = Request.Builder()
                .url("https://www.youtube.com/channel/$channelId/playlists?hl=ar")
                .header("User-Agent", DESKTOP_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Accept-Language", "ar,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val html = resp.body?.string() ?: return@use emptyList()
                val jsonText = extractYtInitialDataJson(html) ?: return@use emptyList()
                parseChannelPlaylistsFromInnerTube(
                    jsonText = jsonText,
                    channelId = channelId,
                    defaultChannelTitle = defaultChannelTitle,
                    defaultChannelHandle = defaultChannelHandle
                ).first
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchPlaylistSongsHtmlFallback(
        playlistId: String,
        fallbackChannelName: String,
        fallbackChannelHandle: String,
        fallbackChannelId: String
    ): List<Song> {
        return runCatching {
            val req = Request.Builder()
                .url("https://www.youtube.com/playlist?list=${URLEncoder.encode(playlistId, "UTF-8")}&hl=ar")
                .header("User-Agent", DESKTOP_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Accept-Language", "ar,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val html = resp.body?.string() ?: return@use emptyList()
                val jsonText = extractYtInitialDataJson(html) ?: return@use emptyList()
                parsePlaylistVideosFromInnerTube(
                    jsonText = jsonText,
                    fallbackChannelName = fallbackChannelName,
                    fallbackChannelHandle = fallbackChannelHandle,
                    fallbackChannelId = fallbackChannelId
                ).first
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchPlaylistAtomSongs(
        playlistId: String,
        fallbackChannelName: String,
        fallbackChannelHandle: String,
        fallbackChannelId: String
    ): List<Song> {
        return runCatching {
            val req = Request.Builder()
                .url("https://www.youtube.com/feeds/videos.xml?playlist_id=${URLEncoder.encode(playlistId, "UTF-8")}")
                .header("User-Agent", DESKTOP_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Accept-Language", "ar,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val xml = resp.body?.string() ?: return@use emptyList()
                parseAtomFeed(xml, fallbackChannelId.ifBlank { null }).map { entity ->
                    val filled = entity.copy(
                        channelName = if (entity.channelName.isBlank() || entity.channelName == "يوتيوب") {
                            fallbackChannelName.ifBlank { "يوتيوب" }
                        } else entity.channelName,
                        channelHandle = entity.channelHandle.ifBlank { fallbackChannelHandle }
                    )
                    cachedEntityToSong(filled, fallbackChannelId)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchPipedPlaylistSongs(
        playlistId: String,
        fallbackChannelName: String,
        fallbackChannelHandle: String,
        fallbackChannelId: String
    ): List<Song> {
        val instances = listOf(
            "https://pipedapi.kavin.rocks/playlists/$playlistId",
            "https://pipedapi.tokhmi.xyz/playlists/$playlistId",
            "https://pipedapi.adminforge.de/playlists/$playlistId"
        )
        for (url in instances) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", DESKTOP_UA)
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val json = JSONObject(response.body?.string() ?: return@use)
                    val uploader = json.optString("uploader").trim().ifBlank { fallbackChannelName }
                    val items = json.optJSONArray("relatedStreams") ?: return@use
                    val parsed = mutableListOf<Song>()
                    for (i in 0 until items.length()) {
                        val obj = items.optJSONObject(i) ?: continue
                        val relUrl = obj.optString("url")
                        val videoId = relUrl.substringAfter("v=").substringAfter("/shorts/").substringBefore("&")
                        val title = obj.optString("title").trim()
                        if (videoId.isBlank() || title.isBlank()) continue
                        val duration = obj.optLong("duration", 0L)
                        val isShort = obj.optBoolean("isShort", false) || (duration in 1..60)
                        val thumb = obj.optString("thumbnail").takeIf { it.startsWith("http") }
                            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                        val itemUploader = obj.optString("uploaderName").trim().ifBlank { uploader }.ifBlank { "يوتيوب" }
                        parsed.add(
                            Song(
                                id = "ch_$videoId",
                                title = title,
                                arabicTitle = title,
                                category = classifyCategory(title, "", isShort),
                                durationFormatted = formatDurationSeconds(duration.toInt()).ifBlank { "فيديو" },
                                composer = itemUploader,
                                lyricist = itemUploader,
                                youtubeVideoId = videoId,
                                thumbnailUrl = thumb,
                                sourcePlatform = itemUploader,
                                externalUrl = if (isShort) "https://www.youtube.com/shorts/$videoId" else "https://www.youtube.com/watch?v=$videoId",
                                isShort = isShort,
                                channelHandle = fallbackChannelHandle,
                                channelId = fallbackChannelId
                            )
                        )
                    }
                    if (parsed.isNotEmpty()) return parsed
                }
            } catch (e: Exception) {
                Log.w(TAG, "Piped playlist fetch failed ($url): ${e.message}")
            }
        }
        return emptyList()
    }

    private fun fetchInvidiousPlaylistSongs(
        playlistId: String,
        fallbackChannelName: String,
        fallbackChannelHandle: String,
        fallbackChannelId: String
    ): List<Song> {
        val instances = listOf(
            "https://inv.nadeko.net/api/v1/playlists/$playlistId",
            "https://iv.datura.network/api/v1/playlists/$playlistId"
        )
        for (url in instances) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", DESKTOP_UA)
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val json = JSONObject(response.body?.string() ?: return@use)
                    val plAuthor = json.optString("author").trim().ifBlank { fallbackChannelName }
                    val videosArr = json.optJSONArray("videos") ?: return@use
                    val parsed = mutableListOf<Song>()
                    for (i in 0 until videosArr.length()) {
                        val obj = videosArr.optJSONObject(i) ?: continue
                        val videoId = obj.optString("videoId").trim()
                        val title = obj.optString("title").trim()
                        if (videoId.isBlank() || title.isBlank()) continue
                        val duration = obj.optLong("lengthSeconds", 0L)
                        val isShort = duration in 1..60 || title.contains("#shorts", ignoreCase = true)
                        val itemAuthor = obj.optString("author").trim().ifBlank { plAuthor }.ifBlank { "يوتيوب" }
                        parsed.add(
                            Song(
                                id = "ch_$videoId",
                                title = title,
                                arabicTitle = title,
                                category = classifyCategory(title, "", isShort),
                                durationFormatted = formatDurationSeconds(duration.toInt()).ifBlank { "فيديو" },
                                composer = itemAuthor,
                                lyricist = itemAuthor,
                                youtubeVideoId = videoId,
                                thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                                sourcePlatform = itemAuthor,
                                externalUrl = if (isShort) "https://www.youtube.com/shorts/$videoId" else "https://www.youtube.com/watch?v=$videoId",
                                isShort = isShort,
                                channelHandle = fallbackChannelHandle,
                                channelId = fallbackChannelId
                            )
                        )
                    }
                    if (parsed.isNotEmpty()) return parsed
                }
            } catch (e: Exception) {
                Log.w(TAG, "Invidious playlist fetch failed ($url): ${e.message}")
            }
        }
        return emptyList()
    }

    private fun resolveChannelIdFromHandle(handleUrl: String): String? {
        val cacheKey = handleUrl.trim().lowercase()
        channelIdHandleCache[cacheKey]?.let { return it }
        return try {
            val request = Request.Builder()
                .url(handleUrl)
                .header("User-Agent", BROWSER_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Accept-Language", "ar,en;q=0.9")
                .build()
            client.newCall(request).execute().use { response ->
                val html = response.body?.string() ?: return null
                val patterns = listOf(
                    Regex("""itemprop="channelId"\s+content="(UC[a-zA-Z0-9_-]{20,})""""),
                    Regex(""""externalId"\s*:\s*"(UC[a-zA-Z0-9_-]{20,})""""),
                    Regex(""""browseId"\s*:\s*"(UC[a-zA-Z0-9_-]{20,})""""),
                    Regex("""youtube\.com/channel/(UC[a-zA-Z0-9_-]{20,})""")
                )
                for (regex in patterns) {
                    val match = regex.find(html)
                    if (match != null) {
                        val resolved = match.groupValues[1]
                        if (resolved.isNotBlank()) {
                            channelIdHandleCache[cacheKey] = resolved
                        }
                        return resolved
                    }
                }
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not resolve handle: ${e.message}")
            null
        }
    }

    private fun fetchViaInnerTubeBrowse(
        browseId: String?,
        params: String?,
        continuationToken: String?,
        isShortsTab: Boolean,
        isOfficialBrowse: Boolean = true,
        defaultHandle: String = if (isOfficialBrowse) OFFICIAL_HANDLE else ""
    ): ChannelFetchPage {
        val results = mutableListOf<CachedChannelMediaEntity>()
        var nextContinuation: String? = null
        try {
            val payload = JSONObject().apply {
                if (!continuationToken.isNullOrBlank()) {
                    put("continuation", continuationToken)
                } else {
                    put("browseId", browseId ?: return ChannelFetchPage(emptyList(), null, browseId))
                    if (!params.isNullOrBlank()) {
                        put("params", params)
                    }
                }
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20260401.01.00")
                        put("hl", "ar")
                        put("gl", "IQ")
                    })
                })
            }.toString()

            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", DESKTOP_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return ChannelFetchPage(results, null, browseId)
                val jsonText = response.body?.string() ?: return ChannelFetchPage(results, null, browseId)
                val root = JSONObject(jsonText)
                val browseChannelTitle = root.optJSONObject("metadata")
                    ?.optJSONObject("channelMetadataRenderer")
                    ?.optString("title")
                    ?.takeIf { it.isNotBlank() }
                    ?: root.optJSONObject("header")
                        ?.optJSONObject("c4TabbedHeaderRenderer")
                        ?.optString("title")
                        ?.takeIf { it.isNotBlank() }
                    ?: ""

                val browseChannelAvatar = extractLastThumbnailUrl(
                    root.optJSONObject("metadata")
                        ?.optJSONObject("channelMetadataRenderer")
                        ?.optJSONObject("avatar")
                        ?.optJSONArray("thumbnails")
                ) ?: extractLastThumbnailUrl(
                    root.optJSONObject("header")
                        ?.optJSONObject("c4TabbedHeaderRenderer")
                        ?.optJSONObject("avatar")
                        ?.optJSONArray("thumbnails")
                ) ?: extractLastThumbnailUrl(
                    root.optJSONObject("header")
                        ?.optJSONObject("pageHeaderRenderer")
                        ?.optJSONObject("content")
                        ?.optJSONObject("pageHeaderViewModel")
                        ?.optJSONObject("image")
                        ?.optJSONObject("decoratedAvatarViewModel")
                        ?.optJSONObject("avatar")
                        ?.optJSONObject("avatarViewModel")
                        ?.optJSONObject("image")
                        ?.optJSONArray("sources")
                ) ?: ""

                collectInnerTubeRenderers(
                    node = root,
                    out = results,
                    isShortsHint = isShortsTab,
                    officialChannelId = browseId,
                    defaultChannelName = browseChannelTitle,
                    defaultChannelHandle = defaultHandle,
                    defaultChannelAvatar = browseChannelAvatar,
                    defaultIsOfficial = isOfficialBrowse
                )
                nextContinuation = extractContinuationToken(root)
            }
        } catch (e: Exception) {
            Log.w(TAG, "InnerTube browse failed: ${e.message}")
        }
        return ChannelFetchPage(results.distinctBy { it.id }, nextContinuation, browseId)
    }

    internal fun extractContinuationToken(node: Any?): String? {
        val ignoredChipKeys = setOf(
            "feedFilterChipBarRenderer",
            "chipCloudRenderer",
            "chipCloudChipRenderer"
        )

        fun findInContinuationItem(current: Any?): String? {
            when (current) {
                is JSONObject -> {
                    if (current.has("continuationItemRenderer")) {
                        val item = current.optJSONObject("continuationItemRenderer")
                        val token = item?.optJSONObject("continuationEndpoint")
                            ?.optJSONObject("continuationCommand")
                            ?.optString("token")
                            ?.takeIf { it.isNotBlank() }
                            ?: item?.optJSONObject("button")
                                ?.optJSONObject("buttonRenderer")
                                ?.optJSONObject("command")
                                ?.optJSONObject("continuationCommand")
                                ?.optString("token")
                                ?.takeIf { it.isNotBlank() }
                        if (token != null) return token
                    }
                    if (current.has("nextContinuationData")) {
                        val token = current.optJSONObject("nextContinuationData")
                            ?.optString("continuation")
                            ?.takeIf { it.isNotBlank() }
                        if (token != null) return token
                    }
                    val keys = current.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (ignoredChipKeys.contains(key)) continue
                        findInContinuationItem(current.opt(key))?.let { return it }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until current.length()) {
                        findInContinuationItem(current.opt(i))?.let { return it }
                    }
                }
            }
            return null
        }

        findInContinuationItem(node)?.let { return it }

        fun findFallbackExcludingChips(current: Any?): String? {
            when (current) {
                is JSONObject -> {
                    if (current.has("continuationEndpoint")) {
                        val token = current.optJSONObject("continuationEndpoint")
                            ?.optJSONObject("continuationCommand")
                            ?.optString("token")
                            ?.takeIf { it.isNotBlank() }
                        if (token != null) return token
                    }
                    if (current.has("continuationCommand")) {
                        val token = current.optJSONObject("continuationCommand")
                            ?.optString("token")
                            ?.takeIf { it.isNotBlank() }
                        if (token != null) return token
                    }
                    val keys = current.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (ignoredChipKeys.contains(key)) continue
                        findFallbackExcludingChips(current.opt(key))?.let { return it }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until current.length()) {
                        findFallbackExcludingChips(current.opt(i))?.let { return it }
                    }
                }
            }
            return null
        }

        return findFallbackExcludingChips(node)
    }

    private fun fetchPipedChannel(channelId: String): List<CachedChannelMediaEntity> {
        val instances = listOf(
            "https://pipedapi.kavin.rocks/channel/$channelId",
            "https://pipedapi.tokhmi.xyz/channel/$channelId",
            "https://pipedapi.adminforge.de/channel/$channelId"
        )
        for (url in instances) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", BROWSER_UA)
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val json = JSONObject(response.body?.string() ?: return@use)
                    val channelTitle = json.optString("name").trim().ifBlank { "يوتيوب" }
                    val channelAvatar = json.optString("avatarUrl").takeIf { it.startsWith("http", true) }.orEmpty()
                    val items = json.optJSONArray("relatedStreams") ?: return@use
                    val parsed = mutableListOf<CachedChannelMediaEntity>()
                    for (i in 0 until items.length()) {
                        val obj = items.optJSONObject(i) ?: continue
                        val relUrl = obj.optString("url")
                        val videoId = relUrl.substringAfter("v=").substringAfter("/shorts/").substringBefore("&")
                        val title = obj.optString("title").trim()
                        if (videoId.isBlank() || title.isBlank()) continue
                        val duration = obj.optLong("duration", 0L)
                        val isShort = obj.optBoolean("isShort", false) || (duration in 1..60)
                        val thumb = obj.optString("thumbnail").takeIf { it.startsWith("http") }
                            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                        val views = obj.optLong("views", -1L).let {
                            if (it > 0) formatViews(it) else ""
                        }
                        parsed.add(
                            CachedChannelMediaEntity(
                                id = "ch_$videoId",
                                title = title,
                                videoId = videoId,
                                sourceUrl = if (isShort) "https://www.youtube.com/shorts/$videoId" else "https://www.youtube.com/watch?v=$videoId",
                                thumbnailUrl = thumb,
                                publishedAt = obj.optString("uploadedDate").trim(),
                                viewsCount = views,
                                description = obj.optString("shortDescription").ifBlank { "$title • $channelTitle" },
                                isShort = isShort,
                                categoryName = classifyCategory(title, "", isShort).name,
                                channelName = channelTitle,
                                channelHandle = OFFICIAL_HANDLE,
                                isOfficialChannel = true,
                                channelAvatarUrl = obj.optString("uploaderAvatar").takeIf { it.startsWith("http", true) } ?: channelAvatar,
                                durationText = formatDurationSeconds(duration.toInt()),
                                fetchedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    if (parsed.isNotEmpty()) return parsed
                }
            } catch (e: Exception) {
                Log.w(TAG, "Piped channel fetch failed ($url): ${e.message}")
            }
        }
        return emptyList()
    }

    private fun executeInnerTubeSearchRaw(
        query: String?,
        continuationToken: String? = null,
        params: String? = null
    ): String? {
        return runCatching {
            val payload = JSONObject().apply {
                if (!continuationToken.isNullOrBlank()) {
                    put("continuation", continuationToken)
                } else {
                    put("query", query ?: return null)
                    if (!params.isNullOrBlank()) {
                        put("params", params)
                    }
                }
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20260401.01.00")
                        put("hl", "ar")
                        put("gl", "IQ")
                    })
                })
            }.toString()

            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", BROWSER_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            }
        }.getOrNull()
    }

    private fun fetchViaInnerTubeSearchPage(
        query: String,
        continuationToken: String? = null,
        isShortsQuery: Boolean,
        officialChannelId: String? = null,
        params: String? = null
    ): ChannelFetchPage {
        val results = mutableListOf<CachedChannelMediaEntity>()
        var nextCont: String? = null
        try {
            val jsonText = executeInnerTubeSearchRaw(
                query = query,
                continuationToken = continuationToken,
                params = params
            ) ?: return ChannelFetchPage(results, null, officialChannelId)
            val root = JSONObject(jsonText)
            collectInnerTubeRenderers(root, results, isShortsQuery, officialChannelId)
            nextCont = extractContinuationToken(root)
        } catch (e: Exception) {
            Log.w(TAG, "InnerTube search failed ($query): ${e.message}")
        }
        return ChannelFetchPage(results.distinctBy { it.id }, nextCont, officialChannelId)
    }

    private fun fetchViaInnerTubeSearch(
        query: String,
        isShortsQuery: Boolean,
        officialChannelId: String? = null
    ): List<CachedChannelMediaEntity> {
        return fetchViaInnerTubeSearchPage(
            query = query,
            continuationToken = null,
            isShortsQuery = isShortsQuery,
            officialChannelId = officialChannelId
        ).items
    }

    /**
     * Lightweight YouTube metadata lookup used to recognize existing/downloaded videos
     * and attach their official thumbnail, channel name, video ID, and duration.
     */
    suspend fun searchVideosForRecognition(
        query: String,
        limit: Int = 8
    ): List<CachedChannelMediaEntity> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        withTimeoutOrNull(5_000L) {
            val primary = runCatching {
                fetchViaInnerTubeSearch(query = clean, isShortsQuery = false)
            }.getOrDefault(emptyList())
            val resolved = primary.ifEmpty {
                runCatching { fetchViaPipedSearch(query = clean) }.getOrDefault(emptyList())
            }
            resolved.take(limit.coerceIn(1, 15))
        }.orEmpty()
    }

    private fun collectInnerTubeRenderers(
        node: Any?,
        out: MutableList<CachedChannelMediaEntity>,
        isShortsHint: Boolean,
        officialChannelId: String? = null,
        defaultChannelName: String = "",
        defaultChannelHandle: String = "",
        defaultChannelAvatar: String = "",
        defaultIsOfficial: Boolean = false
    ) {
        when (node) {
            is JSONObject -> {
                if (node.has("videoRenderer")) {
                    parseVideoRenderer(
                        renderer = node.getJSONObject("videoRenderer"),
                        isShortsHint = isShortsHint,
                        officialChannelId = officialChannelId,
                        defaultChannelName = defaultChannelName,
                        defaultChannelHandle = defaultChannelHandle,
                        defaultChannelAvatar = defaultChannelAvatar,
                        defaultIsOfficial = defaultIsOfficial
                    )?.let { out.add(it) }
                }
                if (node.has("gridVideoRenderer")) {
                    parseVideoRenderer(
                        renderer = node.getJSONObject("gridVideoRenderer"),
                        isShortsHint = isShortsHint,
                        officialChannelId = officialChannelId,
                        defaultChannelName = defaultChannelName,
                        defaultChannelHandle = defaultChannelHandle,
                        defaultChannelAvatar = defaultChannelAvatar,
                        defaultIsOfficial = defaultIsOfficial
                    )?.let { out.add(it) }
                }
                if (node.has("compactVideoRenderer")) {
                    parseVideoRenderer(
                        renderer = node.getJSONObject("compactVideoRenderer"),
                        isShortsHint = isShortsHint,
                        officialChannelId = officialChannelId,
                        defaultChannelName = defaultChannelName,
                        defaultChannelHandle = defaultChannelHandle,
                        defaultChannelAvatar = defaultChannelAvatar,
                        defaultIsOfficial = defaultIsOfficial
                    )?.let { out.add(it) }
                }
                if (node.has("reelItemRenderer")) {
                    parseReelItemRenderer(
                        renderer = node.getJSONObject("reelItemRenderer"),
                        defaultChannelName = defaultChannelName,
                        defaultChannelHandle = defaultChannelHandle,
                        defaultChannelAvatar = defaultChannelAvatar,
                        defaultIsOfficial = defaultIsOfficial
                    )?.let { out.add(it) }
                }
                if (node.has("shortsLockupViewModel")) {
                    parseShortsLockupViewModel(
                        vm = node.getJSONObject("shortsLockupViewModel"),
                        defaultChannelName = defaultChannelName,
                        defaultChannelHandle = defaultChannelHandle,
                        defaultChannelAvatar = defaultChannelAvatar,
                        defaultIsOfficial = defaultIsOfficial
                    )?.let { out.add(it) }
                }
                if (node.has("lockupViewModel")) {
                    parseVideoLockupViewModel(
                        vm = node.getJSONObject("lockupViewModel"),
                        isShortsHint = isShortsHint,
                        officialChannelId = officialChannelId,
                        defaultChannelName = defaultChannelName,
                        defaultChannelHandle = defaultChannelHandle,
                        defaultChannelAvatar = defaultChannelAvatar,
                        defaultIsOfficial = defaultIsOfficial
                    )?.let { out.add(it) }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "videoRenderer" && key != "gridVideoRenderer" && key != "compactVideoRenderer" &&
                        key != "reelItemRenderer" && key != "shortsLockupViewModel" && key != "lockupViewModel"
                    ) {
                        collectInnerTubeRenderers(
                            node = node.opt(key),
                            out = out,
                            isShortsHint = isShortsHint,
                            officialChannelId = officialChannelId,
                            defaultChannelName = defaultChannelName,
                            defaultChannelHandle = defaultChannelHandle,
                            defaultChannelAvatar = defaultChannelAvatar,
                            defaultIsOfficial = defaultIsOfficial
                        )
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectInnerTubeRenderers(
                        node = node.opt(i),
                        out = out,
                        isShortsHint = isShortsHint,
                        officialChannelId = officialChannelId,
                        defaultChannelName = defaultChannelName,
                        defaultChannelHandle = defaultChannelHandle,
                        defaultChannelAvatar = defaultChannelAvatar,
                        defaultIsOfficial = defaultIsOfficial
                    )
                }
            }
        }
    }

    private fun parseVideoLockupViewModel(
        vm: JSONObject,
        isShortsHint: Boolean,
        officialChannelId: String? = null,
        defaultChannelName: String = "",
        defaultChannelHandle: String = "",
        defaultChannelAvatar: String = "",
        defaultIsOfficial: Boolean = false
    ): CachedChannelMediaEntity? {
        val contentType = vm.optString("contentType")
        if (contentType == "LOCKUP_CONTENT_TYPE_PLAYLIST" || contentType == "LOCKUP_CONTENT_TYPE_PODCAST") {
            return null
        }
        val cmd = vm.optJSONObject("rendererContext")
            ?.optJSONObject("commandContext")
            ?.optJSONObject("onTap")
            ?.optJSONObject("innertubeCommand")
        val watchEp = cmd?.optJSONObject("watchEndpoint")
        val reelEp = cmd?.optJSONObject("reelWatchEndpoint")
        val videoId = watchEp?.optString("videoId")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: reelEp?.optString("videoId")?.trim()?.takeIf { it.isNotBlank() }
            ?: vm.optString("contentId").trim().takeIf { id ->
                id.isNotBlank() &&
                    !id.startsWith("PL") &&
                    !id.startsWith("UC") &&
                    (id.length == 11 || contentType == "LOCKUP_CONTENT_TYPE_VIDEO")
            }
            ?: return null

        val metaVm = vm.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
        val title = metaVm?.optJSONObject("title")?.optString("content")?.trim().orEmpty()
        if (title.isBlank()) return null

        val metaRows = metaVm?.optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")
        val metaTexts = mutableListOf<String>()
        if (metaRows != null) {
            for (r in 0 until metaRows.length()) {
                val parts = metaRows.optJSONObject(r)?.optJSONArray("metadataParts") ?: continue
                for (p in 0 until parts.length()) {
                    val txt = parts.optJSONObject(p)?.optJSONObject("text")?.optString("content")?.trim().orEmpty()
                    if (txt.isNotBlank()) metaTexts.add(txt)
                }
            }
        }
        val views = metaTexts.firstOrNull {
            it.contains("مشاهدة") || it.contains("view", ignoreCase = true)
        }.orEmpty()
        val published = metaTexts.firstOrNull {
            it.contains("منذ") || it.contains("قبل") || it.contains("ago", ignoreCase = true)
        }.orEmpty()
        val rawChannel = metaTexts.firstOrNull { it != views && it != published && !it.startsWith("@") }
            ?.ifBlank { defaultChannelName }
            ?: defaultChannelName.ifBlank { "يوتيوب" }

        val thumbVm = vm.optJSONObject("contentImage")?.optJSONObject("thumbnailViewModel")
        val thumb = extractLastThumbnailUrl(thumbVm?.optJSONObject("image")?.optJSONArray("sources"))
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        var durationText = ""
        val overlays = thumbVm?.optJSONArray("overlays")
        if (overlays != null) {
            for (i in 0 until overlays.length()) {
                val badges = overlays.optJSONObject(i)
                    ?.optJSONObject("thumbnailOverlayBadgeViewModel")
                    ?.optJSONArray("thumbnailBadges") ?: continue
                for (b in 0 until badges.length()) {
                    val txt = badges.optJSONObject(b)
                        ?.optJSONObject("thumbnailBadgeViewModel")
                        ?.optString("text")?.trim().orEmpty()
                    if (txt.contains(":")) {
                        durationText = txt
                        break
                    }
                }
                if (durationText.isNotBlank()) break
            }
        }

        val premiere = PremiereMetadataParser.extractFromLockupViewModel(vm, metaTexts)
        val isShort = !premiere.isUpcomingPremiere && (
            isShortsHint ||
                reelEp != null ||
                contentType.contains("SHORT", ignoreCase = true) ||
                title.contains("#shorts", ignoreCase = true) ||
                isUnderOneMinute(durationText)
            )

        val extraMeta = metaTexts
            .filter { it != views && it != published && it != rawChannel }
            .joinToString(" • ")
        val richDesc = listOf(title, rawChannel, extraMeta)
            .filter { it.isNotBlank() }
            .joinToString(" • ")

        val finalHandle = defaultChannelHandle.ifBlank { if (defaultIsOfficial) OFFICIAL_HANDLE else "" }
        return CachedChannelMediaEntity(
            id = "ch_$videoId",
            title = title,
            videoId = videoId,
            sourceUrl = if (isShort) "https://www.youtube.com/shorts/$videoId" else "https://www.youtube.com/watch?v=$videoId",
            thumbnailUrl = thumb,
            publishedAt = published,
            viewsCount = views,
            description = richDesc,
            isShort = isShort,
            categoryName = classifyCategory(title, richDesc, isShort).name,
            channelName = rawChannel,
            channelHandle = finalHandle,
            isOfficialChannel = defaultIsOfficial || RahmaCatalog.isOfficialRahmaChannelName(rawChannel, finalHandle),
            channelAvatarUrl = defaultChannelAvatar,
            durationText = durationText.ifBlank { if (premiere.isUpcomingPremiere) "عرض أول" else "" },
            fetchedAt = System.currentTimeMillis(),
            isUpcomingPremiere = premiere.isUpcomingPremiere,
            premiereStartTimeMs = premiere.scheduledStartTimeMs
        )
    }

    private fun extractLastThumbnailUrl(arr: JSONArray?): String? {
        if (arr == null || arr.length() == 0) return null
        val raw = arr.optJSONObject(arr.length() - 1)?.optString("url")?.trim().orEmpty()
        return when {
            raw.startsWith("https://", true) || raw.startsWith("http://", true) -> raw
            raw.startsWith("//") -> "https:$raw"
            else -> null
        }
    }

    private fun extractVideoSnippetText(renderer: JSONObject): String {
        val parts = LinkedHashSet<String>()
        val detailed = renderer.optJSONArray("detailedMetadataSnippets")
        if (detailed != null) {
            for (i in 0 until detailed.length()) {
                val snippetText = extractRunsOrSimpleText(
                    detailed.optJSONObject(i)?.optJSONObject("snippetText")
                ).trim()
                if (snippetText.isNotBlank()) parts.add(snippetText)
            }
        }
        val descSnippet = extractRunsOrSimpleText(renderer.optJSONObject("descriptionSnippet")).trim()
        if (descSnippet.isNotBlank()) parts.add(descSnippet)
        return parts.joinToString(" • ").take(600)
    }

    private fun parseVideoRenderer(
        renderer: JSONObject,
        isShortsHint: Boolean,
        officialChannelId: String? = null,
        defaultChannelName: String = "",
        defaultChannelHandle: String = "",
        defaultChannelAvatar: String = "",
        defaultIsOfficial: Boolean = false
    ): CachedChannelMediaEntity? {
        val videoId = renderer.optString("videoId").trim()
        if (videoId.isBlank()) return null

        val title = extractRunsOrSimpleText(renderer.optJSONObject("title"))
        if (title.isBlank()) return null

        val premiere = PremiereMetadataParser.extractFromVideoRenderer(renderer)
        val lengthText = extractRunsOrSimpleText(renderer.optJSONObject("lengthText")).trim()
        val isShort = !premiere.isUpcomingPremiere && (
            isShortsHint ||
                title.contains("#shorts", ignoreCase = true) ||
                isUnderOneMinute(lengthText)
            )

        val ownerRun = renderer.optJSONObject("ownerText")
            ?.optJSONArray("runs")?.optJSONObject(0)
            ?: renderer.optJSONObject("longBylineText")
                ?.optJSONArray("runs")?.optJSONObject(0)
            ?: renderer.optJSONObject("shortBylineText")
                ?.optJSONArray("runs")?.optJSONObject(0)

        val rawOwnerText = extractRunsOrSimpleText(renderer.optJSONObject("ownerText"))
            .ifBlank { extractRunsOrSimpleText(renderer.optJSONObject("longBylineText")) }
            .ifBlank { extractRunsOrSimpleText(renderer.optJSONObject("shortBylineText")) }
            .ifBlank { defaultChannelName }
            .trim()

        val browseEndpoint = ownerRun
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("browseEndpoint")
        val ownerBrowseId = browseEndpoint?.optString("browseId").orEmpty()
        val canonicalBaseUrl = browseEndpoint?.optString("canonicalBaseUrl").orEmpty()
        val extractedHandle = extractCanonicalHandle(canonicalBaseUrl).ifBlank { defaultChannelHandle }

        val isOfficialOwner = (!officialChannelId.isNullOrBlank() && ownerBrowseId == officialChannelId && defaultIsOfficial) ||
            RahmaCatalog.isOfficialRahmaChannelName(rawOwnerText, extractedHandle)

        val finalChannelName = when {
            rawOwnerText.isNotBlank() -> rawOwnerText
            else -> "يوتيوب"
        }
        val finalHandle = if (extractedHandle.isNotBlank()) extractedHandle else if (isOfficialOwner) OFFICIAL_HANDLE else ""

        val channelAvatar = extractLastThumbnailUrl(
            renderer.optJSONObject("channelThumbnailSupportedRenderers")
                ?.optJSONObject("channelThumbnailWithLinkRenderer")
                ?.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
        ) ?: extractLastThumbnailUrl(
            renderer.optJSONObject("channelThumbnail")
                ?.optJSONArray("thumbnails")
        ) ?: defaultChannelAvatar

        val views = extractRunsOrSimpleText(renderer.optJSONObject("shortViewCountText"))
            .ifBlank { extractRunsOrSimpleText(renderer.optJSONObject("viewCountText")) }
            .trim()

        val published = extractRunsOrSimpleText(renderer.optJSONObject("publishedTimeText")).trim()

        val thumb = extractLastThumbnailUrl(
            renderer.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        ) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val sourceUrl = if (isShort) {
            "https://www.youtube.com/shorts/$videoId"
        } else {
            "https://www.youtube.com/watch?v=$videoId"
        }

        val snippetText = extractVideoSnippetText(renderer)
        val descTag = if (snippetText.isNotBlank()) {
            "$snippetText • $title • $finalChannelName"
        } else {
            "$title • $finalChannelName"
        }

        return CachedChannelMediaEntity(
            id = "ch_$videoId",
            title = title,
            videoId = videoId,
            sourceUrl = sourceUrl,
            thumbnailUrl = thumb,
            publishedAt = published,
            viewsCount = views,
            description = descTag,
            isShort = isShort,
            categoryName = classifyCategory(title, descTag, isShort).name,
            channelName = finalChannelName,
            channelHandle = finalHandle,
            isOfficialChannel = isOfficialOwner,
            channelAvatarUrl = channelAvatar,
            durationText = lengthText.ifBlank { if (premiere.isUpcomingPremiere) "عرض أول" else "" },
            fetchedAt = System.currentTimeMillis(),
            isUpcomingPremiere = premiere.isUpcomingPremiere,
            premiereStartTimeMs = premiere.scheduledStartTimeMs
        )
    }

    private fun parseShortsLockupViewModel(
        vm: JSONObject,
        defaultChannelName: String = "",
        defaultChannelHandle: String = "",
        defaultChannelAvatar: String = "",
        defaultIsOfficial: Boolean = false
    ): CachedChannelMediaEntity? {
        val videoId = vm.optJSONObject("onTap")
            ?.optJSONObject("innertubeCommand")
            ?.optJSONObject("reelWatchEndpoint")
            ?.optString("videoId")
            ?.trim()
            ?.takeIf { it.isNotBlank() } ?: return null

        val title = vm.optJSONObject("overlayMetadata")
            ?.optJSONObject("primaryText")
            ?.optString("content")
            ?.trim()
            ?.takeIf { it.isNotBlank() } ?: "مقطع فيديو قصير"

        val thumb = vm.optJSONObject("thumbnail")
            ?.optJSONArray("sources")
            ?.optJSONObject(0)
            ?.optString("url")
            ?.takeIf { it.startsWith("http") }
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val views = vm.optJSONObject("overlayMetadata")
            ?.optJSONObject("secondaryText")
            ?.optString("content")
            ?.trim()
            .orEmpty()

        val resolvedChannel = defaultChannelName.ifBlank { "يوتيوب شورتس" }

        return CachedChannelMediaEntity(
            id = "ch_$videoId",
            title = title,
            videoId = videoId,
            sourceUrl = "https://www.youtube.com/shorts/$videoId",
            thumbnailUrl = thumb,
            publishedAt = "",
            viewsCount = views,
            description = "$title • $resolvedChannel",
            isShort = true,
            categoryName = SongCategory.REELS.name,
            channelName = resolvedChannel,
            channelHandle = if (defaultIsOfficial && defaultChannelHandle.isBlank()) OFFICIAL_HANDLE else defaultChannelHandle,
            isOfficialChannel = defaultIsOfficial,
            channelAvatarUrl = defaultChannelAvatar,
            durationText = "ريلز",
            fetchedAt = System.currentTimeMillis()
        )
    }

    private fun parseReelItemRenderer(
        renderer: JSONObject,
        defaultChannelName: String = "",
        defaultChannelHandle: String = "",
        defaultChannelAvatar: String = "",
        defaultIsOfficial: Boolean = false
    ): CachedChannelMediaEntity? {
        val videoId = renderer.optString("videoId").trim()
        if (videoId.isBlank()) return null
        val title = extractRunsOrSimpleText(renderer.optJSONObject("headline")).ifBlank { "مقطع فيديو قصير" }
        val views = extractRunsOrSimpleText(renderer.optJSONObject("viewCountText")).trim()
        val thumb = extractLastThumbnailUrl(
            renderer.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        ) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val resolvedChannel = defaultChannelName.ifBlank { "يوتيوب شورتس" }

        return CachedChannelMediaEntity(
            id = "ch_$videoId",
            title = title,
            videoId = videoId,
            sourceUrl = "https://www.youtube.com/shorts/$videoId",
            thumbnailUrl = thumb,
            publishedAt = "",
            viewsCount = views,
            description = "$title • $resolvedChannel",
            isShort = true,
            categoryName = SongCategory.REELS.name,
            channelName = resolvedChannel,
            channelHandle = if (defaultIsOfficial && defaultChannelHandle.isBlank()) OFFICIAL_HANDLE else defaultChannelHandle,
            isOfficialChannel = defaultIsOfficial,
            channelAvatarUrl = defaultChannelAvatar,
            durationText = "ريلز",
            fetchedAt = System.currentTimeMillis()
        )
    }

    private fun fetchViaPipedSearch(
        query: String,
        officialChannelId: String? = null
    ): List<CachedChannelMediaEntity> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val instances = listOf(
            "https://pipedapi.kavin.rocks/search?q=$encoded&filter=videos",
            "https://pipedapi.tokhmi.xyz/search?q=$encoded&filter=videos",
            "https://pipedapi.adminforge.de/search?q=$encoded&filter=videos"
        )
        for (url in instances) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", BROWSER_UA)
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val json = JSONObject(response.body?.string() ?: return@use)
                    val items = json.optJSONArray("items") ?: return@use
                    val parsed = mutableListOf<CachedChannelMediaEntity>()
                    for (i in 0 until items.length()) {
                        val obj = items.optJSONObject(i) ?: continue
                        val relUrl = obj.optString("url")
                        val videoId = relUrl.substringAfter("v=").substringAfter("/shorts/").substringBefore("&")
                        val title = obj.optString("title").trim()
                        if (videoId.isBlank() || title.isBlank()) continue
                        val duration = obj.optLong("duration", 0L)
                        val isShort = obj.optBoolean("isShort", false) || (duration in 1..60)
                        val thumb = obj.optString("thumbnail").takeIf { it.startsWith("http") }
                            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                        val uploaderName = obj.optString("uploaderName").trim()
                        val uploaderUrl = obj.optString("uploaderUrl").trim()
                        val uploaderHandle = extractCanonicalHandle(uploaderUrl)
                        val isOfficial = (!officialChannelId.isNullOrBlank() && uploaderUrl.contains(officialChannelId)) ||
                            RahmaCatalog.isOfficialRahmaChannelName(uploaderName, uploaderHandle)
                        val realChannel = uploaderName.ifBlank {
                            if (isOfficial) "Rahma Riad | رحمة رياض" else "يوتيوب"
                        }
                        val views = obj.optLong("views", -1L).let {
                            if (it > 0) formatViews(it) else ""
                        }
                        val desc = obj.optString("shortDescription").ifBlank { "$title • $realChannel" }
                        parsed.add(
                            CachedChannelMediaEntity(
                                id = "ch_$videoId",
                                title = title,
                                videoId = videoId,
                                sourceUrl = if (isShort) "https://www.youtube.com/shorts/$videoId" else "https://www.youtube.com/watch?v=$videoId",
                                thumbnailUrl = thumb,
                                publishedAt = obj.optString("uploadedDate").trim(),
                                viewsCount = views,
                                description = desc,
                                isShort = isShort,
                                categoryName = classifyCategory(title, desc, isShort).name,
                                channelName = realChannel,
                                channelHandle = if (isOfficial) OFFICIAL_HANDLE else uploaderHandle,
                                isOfficialChannel = isOfficial,
                                channelAvatarUrl = obj.optString("uploaderAvatar").takeIf { it.startsWith("http", true) }.orEmpty(),
                                durationText = formatDurationSeconds(duration.toInt()),
                                fetchedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    if (parsed.isNotEmpty()) return parsed
                }
            } catch (e: Exception) {
                Log.w(TAG, "Piped search failed ($url): ${e.message}")
            }
        }
        return emptyList()
    }

    private fun fetchViaInvidiousSearch(
        query: String,
        officialChannelId: String? = null
    ): List<CachedChannelMediaEntity> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val instances = listOf(
            "https://inv.nadeko.net/api/v1/search?q=$encoded&type=video",
            "https://iv.datura.network/api/v1/search?q=$encoded&type=video"
        )
        for (url in instances) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", BROWSER_UA)
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val arr = JSONArray(response.body?.string() ?: return@use)
                    val parsed = mutableListOf<CachedChannelMediaEntity>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val videoId = obj.optString("videoId").trim()
                        val title = obj.optString("title").trim()
                        if (videoId.isBlank() || title.isBlank()) continue
                        val duration = obj.optLong("lengthSeconds", 0L)
                        val isShort = duration in 1..60 || title.contains("#shorts", ignoreCase = true)
                        val author = obj.optString("author").trim()
                        val authorId = obj.optString("authorId").trim()
                        val authorHandle = extractCanonicalHandle(obj.optString("authorUrl"))
                        val isOfficial = (!officialChannelId.isNullOrBlank() && authorId == officialChannelId) ||
                            RahmaCatalog.isOfficialRahmaChannelName(author, authorHandle)
                        val realChannel = author.ifBlank {
                            if (isOfficial) "Rahma Riad | رحمة رياض" else "يوتيوب"
                        }
                        val views = obj.optLong("viewCount", -1L).let {
                            if (it > 0) formatViews(it) else ""
                        }
                        val desc = obj.optString("description").ifBlank { "$title • $realChannel" }
                        parsed.add(
                            CachedChannelMediaEntity(
                                id = "ch_$videoId",
                                title = title,
                                videoId = videoId,
                                sourceUrl = if (isShort) "https://www.youtube.com/shorts/$videoId" else "https://www.youtube.com/watch?v=$videoId",
                                thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                                publishedAt = obj.optString("publishedText").trim(),
                                viewsCount = views,
                                description = desc,
                                isShort = isShort,
                                categoryName = classifyCategory(title, desc, isShort).name,
                                channelName = realChannel,
                                channelHandle = if (isOfficial) OFFICIAL_HANDLE else authorHandle,
                                isOfficialChannel = isOfficial,
                                durationText = formatDurationSeconds(duration.toInt()),
                                fetchedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    if (parsed.isNotEmpty()) return parsed
                }
            } catch (e: Exception) {
                Log.w(TAG, "Invidious search failed ($url): ${e.message}")
            }
        }
        return emptyList()
    }

    private fun extractRunsOrSimpleText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val content = obj.optString("content")
        if (content.isNotBlank()) return content
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text") ?: "")
        }
        return sb.toString().trim()
    }

    private fun isUnderOneMinute(lengthText: String): Boolean {
        val parts = lengthText.trim().split(":")
        return when (parts.size) {
            2 -> {
                val mins = parts[0].toIntOrNull() ?: return false
                mins == 0
            }
            else -> false
        }
    }

    private fun classifyCategory(title: String, description: String, isShort: Boolean): SongCategory {
        return when {
            isShort -> SongCategory.REELS
            title.contains("حفل") || title.contains("مهرجان") || title.contains("Live", ignoreCase = true) -> SongCategory.CONCERTS
            title.contains("كليب") || title.contains("Clip", ignoreCase = true) || title.contains("Official", ignoreCase = true) || description.contains("كليب") -> SongCategory.MUSIC_VIDEO
            else -> SongCategory.LATEST
        }
    }

    private fun extractCanonicalHandle(urlOrPath: String): String {
        val raw = urlOrPath.trim()
        val idx = raw.indexOf("@")
        if (idx == -1) return ""
        return raw.substring(idx).substringBefore("/").substringBefore("?").substringBefore("#").trim()
    }

    private fun parseAtomFeed(
        xml: String,
        officialChannelId: String? = null
    ): List<CachedChannelMediaEntity> {
        val entries = mutableListOf<CachedChannelMediaEntity>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var insideEntry = false
        var insideAuthor = false
        var currentTag = ""
        var feedAuthorName = ""
        var entryAuthorName = ""
        var entryAuthorUri = ""
        var videoId = ""
        var title = ""
        var published = ""
        var linkHref = ""
        var description = ""
        var thumbnailUrl = ""
        var viewsCount = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name ?: ""
                    when (currentTag) {
                        "author" -> insideAuthor = true
                        "entry" -> {
                            insideEntry = true
                            entryAuthorName = ""
                            entryAuthorUri = ""
                            videoId = ""
                            title = ""
                            published = ""
                            linkHref = ""
                            description = ""
                            thumbnailUrl = ""
                            viewsCount = ""
                        }
                        "link" -> if (insideEntry) {
                            val rel = parser.getAttributeValue(null, "rel")
                            val href = parser.getAttributeValue(null, "href") ?: ""
                            if (rel == "alternate" || linkHref.isBlank()) {
                                linkHref = href
                            }
                        }
                        "media:thumbnail" -> if (insideEntry) {
                            thumbnailUrl = parser.getAttributeValue(null, "url") ?: thumbnailUrl
                        }
                        "media:statistics" -> if (insideEntry) {
                            val views = parser.getAttributeValue(null, "views")?.toLongOrNull()
                            if (views != null) {
                                viewsCount = formatViews(views)
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text ?: ""
                    if (insideEntry) {
                        when (currentTag) {
                            "yt:videoId" -> videoId += text
                            "title" -> title += text
                            "published" -> published += text
                            "media:description" -> description += text
                            "name" -> if (insideAuthor) entryAuthorName += text
                            "uri" -> if (insideAuthor) entryAuthorUri += text
                        }
                    } else if (insideAuthor && currentTag == "name") {
                        feedAuthorName += text
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "author") {
                        insideAuthor = false
                    } else if (parser.name == "entry" && insideEntry) {
                        val cleanId = videoId.trim()
                        val cleanTitle = title.trim()
                        if (cleanId.isNotBlank() && cleanTitle.isNotBlank()) {
                            val cleanLink = linkHref.trim().ifBlank { "https://www.youtube.com/watch?v=$cleanId" }
                            val isShort = cleanLink.contains("/shorts/") ||
                                cleanTitle.contains("#shorts", ignoreCase = true) ||
                                description.contains("#shorts", ignoreCase = true)

                            val rawChannel = entryAuthorName.trim().ifBlank { feedAuthorName.trim() }
                                .ifBlank { "يوتيوب" }
                            val isOfficial = (!officialChannelId.isNullOrBlank() && entryAuthorUri.contains(officialChannelId)) ||
                                RahmaCatalog.isOfficialRahmaChannelName(rawChannel, "")

                            val category = classifyCategory(cleanTitle, description, isShort)
                            val finalDesc = if (description.isBlank()) "$cleanTitle • $rawChannel" else "${description.trim()} • $rawChannel"

                            entries.add(
                                CachedChannelMediaEntity(
                                    id = "ch_$cleanId",
                                    title = cleanTitle,
                                    videoId = cleanId,
                                    sourceUrl = cleanLink,
                                    thumbnailUrl = thumbnailUrl.ifBlank { "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg" },
                                    publishedAt = published.trim().take(10),
                                    viewsCount = viewsCount,
                                    description = finalDesc,
                                    isShort = isShort,
                                    categoryName = category.name,
                                    channelName = rawChannel,
                                    channelHandle = if (isOfficial) OFFICIAL_HANDLE else "",
                                    isOfficialChannel = isOfficial,
                                    fetchedAt = System.currentTimeMillis()
                                )
                            )
                        }
                        insideEntry = false
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return entries
    }

    private fun extractYouTubeChannelSegmentFromUrl(url: String): String? {
        val clean = LinkValidator.unwrapRedirectWrapperUrl(url).trim()
        if (clean.isBlank()) return null
        val handleMatch = Regex("""youtube\.com/@([A-Za-z0-9._-]+)""", RegexOption.IGNORE_CASE).find(clean)
        if (handleMatch != null) return "@${handleMatch.groupValues[1]}"
        val channelMatch = Regex("""youtube\.com/(?:channel|c|user)/([A-Za-z0-9._-]+)""", RegexOption.IGNORE_CASE).find(clean)
        return channelMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    private fun extractCustomTelegramChannel(url: String): String? {
        val clean = LinkValidator.unwrapRedirectWrapperUrl(url).trim()
        val match = Regex("""t\.me/(?:s/)?([A-Za-z0-9_]+)""", RegexOption.IGNORE_CASE).find(clean)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun extractInstagramUsernameFromUrl(url: String): String {
        val clean = LinkValidator.unwrapRedirectWrapperUrl(url)
        val match = Regex("""instagram\.com/([A-Za-z0-9._]+)""", RegexOption.IGNORE_CASE).find(clean)
        val seg = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (seg.isBlank() || seg.lowercase() in setOf("reel", "reels", "p", "tv", "explore", "stories")) {
            return OFFICIAL_IG_USERNAME
        }
        return seg
    }

    private fun extractTikTokHandleFromUrl(url: String): String {
        val clean = LinkValidator.unwrapRedirectWrapperUrl(url)
        val match = Regex("""tiktok\.com/@([A-Za-z0-9._]+)""", RegexOption.IGNORE_CASE).find(clean)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
            ?: RahmaCatalog.OFFICIAL_TIKTOK_USERNAME
    }

    private fun extractTelegramUsernameFromUrl(url: String): String {
        return extractCustomTelegramChannel(url) ?: "RahmaRiad"
    }

    /**
     * Fetches official Instagram Reels & Videos directly from Rahma Riad's verified Instagram account:
     * https://www.instagram.com/rahmariadh
     */
    suspend fun fetchOfficialInstagramMedia(
        username: String = OFFICIAL_IG_USERNAME
    ): List<CachedChannelMediaEntity> = withContext(Dispatchers.IO) {
        val cleanUser = username.trim().removePrefix("@").ifBlank { OFFICIAL_IG_USERNAME }
        val profileUrl = "https://www.instagram.com/$cleanUser/"
        val collected = linkedMapOf<String, CachedChannelMediaEntity>()
        var targetUserId = ""
        var profileAvatar = ""

        // Tier 1: Official web_profile_info public JSON API
        try {
            val apiReq = Request.Builder()
                .url("https://www.instagram.com/api/v1/users/web_profile_info/?username=$cleanUser")
                .header("User-Agent", BROWSER_UA)
                .header("X-IG-App-ID", IG_WEB_APP_ID)
                .header("X-ASBD-ID", "129477")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", profileUrl)
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "ar,en;q=0.9")
                .build()
            client.newCall(apiReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        val userObj = runCatching { JSONObject(body).optJSONObject("data")?.optJSONObject("user") }.getOrNull()
                        targetUserId = userObj?.optString("id").orEmpty()
                        profileAvatar = userObj?.optString("profile_pic_url_hd")
                            ?.takeIf { it.startsWith("http", true) }
                            ?: userObj?.optString("profile_pic_url")?.takeIf { it.startsWith("http", true) }
                            ?: ""
                        parseInstagramProfileJson(body, cleanUser).forEach { entity ->
                            collected.putIfAbsent(entity.id, entity)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Instagram web_profile_info failed: ${e.message}")
        }

        // Tier 1b: Dedicated Instagram Clips / Reels user endpoint (returns up to 24 Reels with video_versions MP4s)
        if (targetUserId.isNotBlank()) {
            try {
                val formBody = "target_user_id=$targetUserId&page_size=24&include_feed_video=true"
                    .toRequestBody("application/x-www-form-urlencoded".toMediaType())
                val clipsReq = Request.Builder()
                    .url("https://www.instagram.com/api/v1/clips/user/")
                    .post(formBody)
                    .header("User-Agent", BROWSER_UA)
                    .header("X-IG-App-ID", IG_WEB_APP_ID)
                    .header("X-ASBD-ID", "129477")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .header("Origin", "https://www.instagram.com")
                    .header("Referer", "${profileUrl}reels/")
                    .header("Accept", "application/json, text/plain, */*")
                    .build()
                client.newCall(clipsReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        parseInstagramClipsJson(body, cleanUser, profileAvatar).forEach { entity ->
                            collected.putIfAbsent(entity.id, entity)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Instagram clips/user API failed: ${e.message}")
            }

            // Tier 1c: GraphQL video timeline pagination fallback if clips endpoint yielded few reels
            if (collected.size < 16) {
                try {
                    val vars = URLEncoder.encode("""{"id":"$targetUserId","first":24}""", "UTF-8")
                    val gqlReq = Request.Builder()
                        .url("https://www.instagram.com/graphql/query/?query_hash=bc78b344a68ed16dd5d7f264681c4c76&variables=$vars")
                        .header("User-Agent", BROWSER_UA)
                        .header("X-IG-App-ID", IG_WEB_APP_ID)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header("Referer", "${profileUrl}reels/")
                        .header("Accept", "application/json")
                        .build()
                    client.newCall(gqlReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string().orEmpty()
                            parseInstagramProfileJson(body, cleanUser).forEach { entity ->
                                collected.putIfAbsent(entity.id, entity)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Instagram GraphQL clips fallback failed: ${e.message}")
                }
            }
        }

        // Tier 2: Always scrape Reels & Profile HTML to gather additional reels & shortcodes (up to 28 items)
        if (collected.size < 20) {
            for (targetUrl in listOf("${profileUrl}reels/", profileUrl)) {
                try {
                    val htmlReq = Request.Builder()
                        .url(targetUrl)
                        .header("User-Agent", BROWSER_UA)
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .header("Accept-Language", "ar,en;q=0.9")
                        .build()
                    client.newCall(htmlReq).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val html = resp.body?.string().orEmpty()
                            if (html.isNotBlank()) {
                                parseInstagramProfileHtml(html, cleanUser).forEach { entity ->
                                    collected.putIfAbsent(entity.id, entity)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Instagram profile HTML fallback failed ($targetUrl): ${e.message}")
                }
            }
        }

        collected.values.toList()
    }

    internal fun parseInstagramClipsJson(
        jsonBody: String,
        username: String = OFFICIAL_IG_USERNAME,
        fallbackAvatar: String = ""
    ): List<CachedChannelMediaEntity> {
        val out = mutableListOf<CachedChannelMediaEntity>()
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return out
        val itemsArr = root.optJSONArray("items") ?: return out
        for (i in 0 until itemsArr.length()) {
            val wrapper = itemsArr.optJSONObject(i) ?: continue
            val media = wrapper.optJSONObject("media") ?: wrapper
            val code = media.optString("code").trim()
            if (code.isBlank()) continue
            val videoVersions = media.optJSONArray("video_versions")
            val directVideoUrl = videoVersions?.optJSONObject(0)?.optString("url")
                ?.takeIf { it.startsWith("http", true) }
            val imageCandidates = media.optJSONObject("image_versions2")?.optJSONArray("candidates")
            val thumbUrl = imageCandidates?.optJSONObject(0)?.optString("url")
                ?.takeIf { it.startsWith("http", true) }.orEmpty()
            val captionText = media.optJSONObject("caption")?.optString("text")?.trim().orEmpty()
            val titleLine = captionText
                .lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                ?.take(110)
                ?: "رحمة رياض • ريلز إنستغرام"
            val postUrl = "https://www.instagram.com/reel/$code/"
            if (!directVideoUrl.isNullOrBlank()) {
                MediaStreamResolver.preCacheInstagramStream(
                    pageUrl = postUrl,
                    directVideoUrl = directVideoUrl,
                    title = titleLine,
                    thumbnailUrl = thumbUrl.takeIf { it.isNotBlank() },
                    handle = "@$username"
                )
            }
            val playCount = media.optLong("play_count", -1L).let {
                if (it > 0) it else media.optLong("view_count", -1L)
            }
            val likeCount = media.optLong("like_count", -1L)
            val durSec = media.optDouble("video_duration", 0.0).toInt()
            val takenTs = media.optLong("taken_at", 0L)
            val publishedDate = if (takenTs > 0L) {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(takenTs * 1000L))
            } else {
                ""
            }
            val avatar = media.optJSONObject("user")?.optString("profile_pic_url")
                ?.takeIf { it.startsWith("http", true) }
                ?: fallbackAvatar
            out.add(
                CachedChannelMediaEntity(
                    id = "ig_$code",
                    title = titleLine,
                    videoId = "",
                    sourceUrl = postUrl,
                    thumbnailUrl = thumbUrl,
                    publishedAt = publishedDate,
                    viewsCount = if (playCount > 0L) formatViews(playCount) else "",
                    description = captionText.ifBlank { "$titleLine • @$username" },
                    isShort = true,
                    categoryName = SongCategory.REELS.name,
                    channelName = RahmaCatalog.OFFICIAL_INSTAGRAM_AR_NAME,
                    channelHandle = "@$username",
                    isOfficialChannel = true,
                    channelAvatarUrl = avatar,
                    durationText = formatDurationSeconds(durSec),
                    likesCount = if (likeCount > 0L) formatViews(likeCount, "") else "",
                    fetchedAt = System.currentTimeMillis()
                )
            )
        }
        return out
    }

    internal fun parseInstagramProfileJson(
        jsonBody: String,
        username: String = OFFICIAL_IG_USERNAME
    ): List<CachedChannelMediaEntity> {
        val out = mutableListOf<CachedChannelMediaEntity>()
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return out
        val userObj = root.optJSONObject("data")?.optJSONObject("user") ?: return out

        val userAvatar = userObj.optString("profile_pic_url_hd")
            .takeIf { it.startsWith("http", ignoreCase = true) }
            ?: userObj.optString("profile_pic_url")
                .takeIf { it.startsWith("http", ignoreCase = true) }
            ?: ""

        val timelineEdges = userObj.optJSONObject("edge_owner_to_timeline_media")?.optJSONArray("edges")
        val felixEdges = userObj.optJSONObject("edge_felix_video_timeline")?.optJSONArray("edges")

        val allNodes = mutableListOf<JSONObject>()
        if (timelineEdges != null) {
            for (i in 0 until timelineEdges.length()) {
                timelineEdges.optJSONObject(i)?.optJSONObject("node")?.let { allNodes.add(it) }
            }
        }
        if (felixEdges != null) {
            for (i in 0 until felixEdges.length()) {
                felixEdges.optJSONObject(i)?.optJSONObject("node")?.let { allNodes.add(it) }
            }
        }

        val seenShortcodes = HashSet<String>()
        for (node in allNodes) {
            val shortcode = node.optString("shortcode").trim()
            if (shortcode.isBlank() || !seenShortcodes.add(shortcode)) continue

            // Check direct video_url or sidecar carousel video child
            var isVideo = node.optBoolean("is_video", false)
            var directVideoUrl = node.optString("video_url")
                .takeIf { it.startsWith("http", ignoreCase = true) }
            var thumbUrl = node.optString("display_url")
                .takeIf { it.startsWith("http", ignoreCase = true) }
                ?: node.optString("thumbnail_src")
                    .takeIf { it.startsWith("http", ignoreCase = true) }
                ?: ""

            if (!isVideo) {
                val sidecarEdges = node.optJSONObject("edge_sidecar_to_children")?.optJSONArray("edges")
                if (sidecarEdges != null) {
                    for (j in 0 until sidecarEdges.length()) {
                        val child = sidecarEdges.optJSONObject(j)?.optJSONObject("node") ?: continue
                        if (child.optBoolean("is_video", false)) {
                            isVideo = true
                            if (directVideoUrl == null) {
                                directVideoUrl = child.optString("video_url")
                                    .takeIf { it.startsWith("http", ignoreCase = true) }
                            }
                            if (thumbUrl.isBlank()) {
                                thumbUrl = child.optString("display_url")
                                    .takeIf { it.startsWith("http", ignoreCase = true) }.orEmpty()
                            }
                            break
                        }
                    }
                }
            }

            // Skip image-only posts without playable video so Reels & Player never stall
            if (!isVideo && directVideoUrl == null) continue

            val productType = node.optString("product_type").lowercase()
            val isReel = productType == "clips" || isVideo
            val rawCaption = node.optJSONObject("edge_media_to_caption")
                ?.optJSONArray("edges")
                ?.optJSONObject(0)
                ?.optJSONObject("node")
                ?.optString("text")
                ?.trim()
                .orEmpty()
            val titleLine = rawCaption
                .lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                ?.take(110)
                ?: "رحمة رياض • ريلز إنستغرام"

            val postUrl = if (isReel) {
                "https://www.instagram.com/reel/$shortcode/"
            } else {
                "https://www.instagram.com/p/$shortcode/"
            }

            if (!directVideoUrl.isNullOrBlank()) {
                MediaStreamResolver.preCacheInstagramStream(
                    pageUrl = postUrl,
                    directVideoUrl = directVideoUrl,
                    title = titleLine,
                    thumbnailUrl = thumbUrl.takeIf { it.isNotBlank() },
                    handle = "@$username"
                )
            }

            val viewCount = node.optLong("video_view_count", -1L).let { v ->
                if (v > 0L) formatViews(v) else ""
            }
            val likesCountVal = node.optJSONObject("edge_liked_by")?.optLong("count", -1L)
                ?: node.optJSONObject("edge_media_preview_like")?.optLong("count", -1L)
                ?: -1L
            val likesText = if (likesCountVal > 0L) formatViews(likesCountVal, "") else ""
            val durationSec = node.optDouble("video_duration", 0.0).toInt()
            val takenTs = node.optLong("taken_at_timestamp", 0L)
            val publishedDate = if (takenTs > 0L) {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(takenTs * 1000L))
            } else {
                ""
            }

            out.add(
                CachedChannelMediaEntity(
                    id = "ig_$shortcode",
                    title = titleLine,
                    videoId = "",
                    sourceUrl = postUrl,
                    thumbnailUrl = thumbUrl,
                    publishedAt = publishedDate,
                    viewsCount = viewCount,
                    description = rawCaption.ifBlank { "$titleLine • @${username}" },
                    isShort = isReel,
                    categoryName = if (isReel) SongCategory.REELS.name else SongCategory.MUSIC_VIDEO.name,
                    channelName = RahmaCatalog.OFFICIAL_INSTAGRAM_AR_NAME,
                    channelHandle = "@$username",
                    isOfficialChannel = true,
                    channelAvatarUrl = userAvatar,
                    durationText = formatDurationSeconds(durationSec),
                    likesCount = likesText,
                    fetchedAt = System.currentTimeMillis()
                )
            )
        }
        return out
    }

    internal fun parseInstagramProfileHtml(
        html: String,
        username: String = OFFICIAL_IG_USERNAME
    ): List<CachedChannelMediaEntity> {
        val out = mutableListOf<CachedChannelMediaEntity>()
        val seen = HashSet<String>()
        val normalized = html.replace("\\/", "/").replace("\\\"", "\"")
        val reelMatches = Regex("""/(?:$username/)?(reel|p)/([A-Za-z0-9_-]{8,15})""", RegexOption.IGNORE_CASE)
            .findAll(normalized)
        for (match in reelMatches) {
            val typeSegment = match.groupValues[1].lowercase()
            val shortcode = match.groupValues[2]
            if (!seen.add(shortcode)) continue
            val isReel = typeSegment == "reel"
            val postUrl = "https://www.instagram.com/$typeSegment/$shortcode/"
            out.add(
                CachedChannelMediaEntity(
                    id = "ig_$shortcode",
                    title = "رحمة رياض • إنستغرام الرسمي",
                    videoId = "",
                    sourceUrl = postUrl,
                    thumbnailUrl = "",
                    publishedAt = "",
                    viewsCount = "",
                    description = "من الحساب الرسمي على إنستغرام @$username",
                    isShort = isReel,
                    categoryName = if (isReel) SongCategory.REELS.name else SongCategory.MUSIC_VIDEO.name,
                    channelName = RahmaCatalog.OFFICIAL_INSTAGRAM_AR_NAME,
                    channelHandle = "@$username",
                    isOfficialChannel = true,
                    fetchedAt = System.currentTimeMillis()
                )
            )
            if (out.size >= 28) break
        }
        // Also scan embedded JSON shortcodes ("code":"...") paired with media_type / video_versions
        if (out.size < 28) {
            val codeMatches = Regex(""""code"\s*:\s*"([A-Za-z0-9_-]{8,15})"""").findAll(normalized)
            for (match in codeMatches) {
                val shortcode = match.groupValues[1]
                if (!seen.add(shortcode)) continue
                val postUrl = "https://www.instagram.com/reel/$shortcode/"
                out.add(
                    CachedChannelMediaEntity(
                        id = "ig_$shortcode",
                        title = "رحمة رياض • ريلز إنستغرام",
                        videoId = "",
                        sourceUrl = postUrl,
                        thumbnailUrl = "",
                        publishedAt = "",
                        viewsCount = "",
                        description = "من الحساب الرسمي على إنستغرام @$username",
                        isShort = true,
                        categoryName = SongCategory.REELS.name,
                        channelName = RahmaCatalog.OFFICIAL_INSTAGRAM_AR_NAME,
                        channelHandle = "@$username",
                        isOfficialChannel = true,
                        fetchedAt = System.currentTimeMillis()
                    )
                )
                if (out.size >= 28) break
            }
        }
        return out
    }

    // ==================== Multi-Platform & External Websites Fetchers ====================

    private fun fetchTikTokVideos(
        query: String?,
        primaryHandle: String = RahmaCatalog.OFFICIAL_TIKTOK_USERNAME,
        settings: AppSettings = AppSettings()
    ): List<CachedChannelMediaEntity> {
        val collected = linkedMapOf<String, CachedChannelMediaEntity>()
        val cleanPrimary = primaryHandle.trim().removePrefix("@").ifBlank { RahmaCatalog.OFFICIAL_TIKTOK_USERNAME }
        val urls = if (query.isNullOrBlank()) {
            val handles = listOf(cleanPrimary, "rahmariad", "rahmariadh", "rahma.riad").distinct()
            handles.map { h -> "https://www.tikwm.com/api/user/posts?unique_id=$h&count=15" } +
                "https://www.tikwm.com/api/feed/search?keywords=${URLEncoder.encode("رحمة رياض", "UTF-8")}&count=15"
        } else {
            listOf(
                "https://www.tikwm.com/api/user/posts?unique_id=$cleanPrimary&count=10",
                "https://www.tikwm.com/api/feed/search?keywords=${URLEncoder.encode(query, "UTF-8")}&count=15"
            )
        }
        for (url in urls) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", BROWSER_UA)
                    .header("Accept", "application/json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use
                    parseTikTokVideosJson(body).forEach { entity ->
                        collected.putIfAbsent(entity.id, entity)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "TikTok fetch failed ($url): ${e.message}")
            }
        }
        if (collected.size < 6) {
            val q = if (query.isNullOrBlank()) "site:tiktok.com/@$cleanPrimary OR site:tiktok.com رحمة رياض" else "site:tiktok.com $query"
            fetchBingWebVideos(q, settings, excludeYoutube = true).forEach {
                collected.putIfAbsent(it.id, it)
            }
        }
        return collected.values.toList()
    }

    internal fun parseTikTokVideosJson(jsonBody: String): List<CachedChannelMediaEntity> {
        val out = mutableListOf<CachedChannelMediaEntity>()
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return out
        val dataObj = root.optJSONObject("data") ?: return out
        val videosArr = dataObj.optJSONArray("videos") ?: return out
        for (i in 0 until videosArr.length()) {
            val obj = videosArr.optJSONObject(i) ?: continue
            val vidId = obj.optString("video_id").trim()
            if (vidId.isBlank()) continue
            val authorObj = obj.optJSONObject("author")
            val uniqueId = authorObj?.optString("unique_id")?.trim().orEmpty()
            val nickname = authorObj?.optString("nickname")?.trim().orEmpty()
            val authorAvatar = authorObj?.optString("avatar")
                ?.takeIf { it.startsWith("http", true) }.orEmpty()
            val title = obj.optString("title").trim()
                .lineSequence()
                .firstOrNull { it.isNotBlank() }
                ?.take(120)
                ?: "مقطع تيك توك • ${nickname.ifBlank { "رحمة رياض" }}"
            val pageUrl = if (uniqueId.isNotBlank()) {
                "https://www.tiktok.com/@${uniqueId.removePrefix("@")}/video/$vidId"
            } else {
                "https://www.tiktok.com/embed/v2/$vidId"
            }
            val thumb = obj.optString("cover").takeIf { it.startsWith("http", true) }
                ?: obj.optString("origin_cover").takeIf { it.startsWith("http", true) }
                ?: ""
            val playUrl = obj.optString("hdplay").takeIf { it.startsWith("http", true) }
                ?: obj.optString("play").takeIf { it.startsWith("http", true) }
            val musicUrl = obj.optString("music").takeIf { it.startsWith("http", true) }
            val playCount = obj.optLong("play_count", -1L)
            val diggCount = obj.optLong("digg_count", -1L)
            val createTs = obj.optLong("create_time", 0L)
            val duration = obj.optInt("duration", 0)
            val isOfficial = uniqueId.equals("rahmariad", ignoreCase = true) ||
                uniqueId.equals("rahmariadh", ignoreCase = true) ||
                uniqueId.equals("rahma.riad", ignoreCase = true)
            val handle = if (uniqueId.isNotBlank()) "@${uniqueId.removePrefix("@")}" else ""
            val channelLabel = when {
                nickname.isNotBlank() -> nickname
                isOfficial -> "رحمة رياض"
                handle.isNotBlank() -> handle
                else -> "تيك توك"
            }
            if (!playUrl.isNullOrBlank()) {
                MediaStreamResolver.preCacheTikTokStream(
                    pageUrl = pageUrl,
                    directVideoUrl = playUrl,
                    audioUrl = musicUrl,
                    title = title,
                    thumbnailUrl = thumb.takeIf { it.isNotBlank() },
                    channelName = channelLabel,
                    handle = handle.takeIf { it.isNotBlank() },
                    durationSeconds = duration
                )
            }
            val publishedDate = if (createTs > 0L) {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(createTs * 1000L))
            } else {
                ""
            }
            out.add(
                CachedChannelMediaEntity(
                    id = "tt_$vidId",
                    title = title,
                    videoId = "",
                    sourceUrl = pageUrl,
                    thumbnailUrl = thumb,
                    publishedAt = publishedDate,
                    viewsCount = if (playCount > 0) formatViews(playCount) else "",
                    description = "$title • $channelLabel",
                    isShort = true,
                    categoryName = SongCategory.REELS.name,
                    channelName = channelLabel,
                    channelHandle = handle,
                    isOfficialChannel = isOfficial,
                    channelAvatarUrl = authorAvatar,
                    durationText = formatDurationSeconds(duration),
                    likesCount = if (diggCount > 0) formatViews(diggCount, "") else "",
                    fetchedAt = System.currentTimeMillis()
                )
            )
        }
        return out
    }

    private fun fetchDailymotionVideos(
        query: String,
        sortRecent: Boolean,
        limit: Int = 12
    ): List<CachedChannelMediaEntity> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val sort = if (sortRecent) "recent" else "relevance"
            val apiUrl = "https://api.dailymotion.com/videos?search=$encoded&fields=id,title,thumbnail_720_url,thumbnail_480_url,url,owner.screenname,owner.username,owner.avatar_240_url,views_total,likes_total,created_time,duration&limit=$limit&sort=$sort"
            val req = Request.Builder()
                .url(apiUrl)
                .header("User-Agent", BROWSER_UA)
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return emptyList()
                parseDailymotionJson(body)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Dailymotion fetch failed: ${e.message}")
            emptyList()
        }
    }

    internal fun parseDailymotionJson(jsonBody: String): List<CachedChannelMediaEntity> {
        val out = mutableListOf<CachedChannelMediaEntity>()
        val root = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return out
        val listArr = root.optJSONArray("list") ?: return out
        for (i in 0 until listArr.length()) {
            val obj = listArr.optJSONObject(i) ?: continue
            val dmId = obj.optString("id").trim()
            val title = obj.optString("title").trim()
            val url = obj.optString("url").trim().ifBlank { "https://www.dailymotion.com/video/$dmId" }
            if (dmId.isBlank() || title.isBlank()) continue
            val thumb = obj.optString("thumbnail_720_url").takeIf { it.startsWith("http", true) }
                ?: obj.optString("thumbnail_480_url").takeIf { it.startsWith("http", true) }
                ?: ""
            val ownerName = obj.optString("owner.screenname").trim()
                .ifBlank { obj.optString("owner.username").trim() }
            val channelLabel = ownerName.ifBlank { "Dailymotion" }
            val ownerAvatar = obj.optString("owner.avatar_240_url")
                .takeIf { it.startsWith("http", true) }.orEmpty()
            val views = obj.optLong("views_total", -1L)
            val likes = obj.optLong("likes_total", -1L)
            val createdTs = obj.optLong("created_time", 0L)
            val duration = obj.optInt("duration", 0)
            val isShort = duration in 1..60
            val published = if (createdTs > 0L) {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(createdTs * 1000L))
            } else {
                ""
            }
            out.add(
                CachedChannelMediaEntity(
                    id = "dm_$dmId",
                    title = title,
                    videoId = "",
                    sourceUrl = url,
                    thumbnailUrl = thumb,
                    publishedAt = published,
                    viewsCount = if (views > 0) formatViews(views) else "",
                    description = "$title • $channelLabel",
                    isShort = isShort,
                    categoryName = classifyCategory(title, channelLabel, isShort).name,
                    channelName = channelLabel,
                    channelHandle = obj.optString("owner.username").trim(),
                    isOfficialChannel = false,
                    channelAvatarUrl = ownerAvatar,
                    durationText = formatDurationSeconds(duration),
                    likesCount = if (likes > 0) formatViews(likes, "") else "",
                    fetchedAt = System.currentTimeMillis()
                )
            )
        }
        return out
    }

    private fun fetchSoundCloudMedia(
        query: String,
        sourceUrl: String = "",
        includeOfficialProfile: Boolean = true
    ): List<CachedChannelMediaEntity> {
        val collected = linkedMapOf<String, CachedChannelMediaEntity>()
        val encoded = URLEncoder.encode(query, "UTF-8")
        val targetUrls = listOfNotNull(
            sourceUrl.takeIf { it.contains("soundcloud.com", true) },
            "https://soundcloud.com/search/sounds?q=$encoded",
            if (includeOfficialProfile) "https://soundcloud.com/rahma-riad" else null
        ).distinct()
        for (url in targetUrls) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", BROWSER_UA)
                    .header("Accept", "text/html,application/xhtml+xml")
                    .header("Accept-Language", "ar,en;q=0.9")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val html = resp.body?.string().orEmpty()
                    parseSoundCloudHtml(html).forEach { entity ->
                        collected.putIfAbsent(entity.id, entity)
                    }
                }
                if (collected.size >= 8) break
            } catch (e: Exception) {
                Log.w(TAG, "SoundCloud fetch failed ($url): ${e.message}")
            }
        }
        return collected.values.toList()
    }

    private fun fetchSpotifyMedia(
        query: String,
        sourceUrl: String = "",
        settings: AppSettings = AppSettings()
    ): List<CachedChannelMediaEntity> {
        val collected = linkedMapOf<String, CachedChannelMediaEntity>()
        val cleanSource = LinkValidator.unwrapRedirectWrapperUrl(sourceUrl).trim()
        val candidateUrls = listOfNotNull(
            cleanSource.takeIf { it.contains("spotify.com", true) },
            "https://open.spotify.com/search/${URLEncoder.encode(query.ifBlank { "رحمة رياض" }, "UTF-8")}"
        ).distinct()

        for (targetUrl in candidateUrls) {
            try {
                val req = Request.Builder()
                    .url(targetUrl)
                    .header("User-Agent", BROWSER_UA)
                    .header("Accept", "text/html,application/xhtml+xml")
                    .header("Accept-Language", "ar,en;q=0.9")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val html = resp.body?.string().orEmpty()
                    parseSpotifyHtml(html, targetUrl).forEach { entity ->
                        collected.putIfAbsent(entity.id, entity)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Spotify page fetch failed ($targetUrl): ${e.message}")
            }
        }

        if (collected.size < 6) {
            val bingQuery = "site:open.spotify.com/track OR site:open.spotify.com/album ${query.ifBlank { "رحمة رياض" }}"
            fetchBingWebVideos(bingQuery, settings, excludeYoutube = true).forEach {
                collected.putIfAbsent(it.id, it)
            }
        }

        // Enrich up to 6 Spotify links with real oEmbed title & artwork
        val enriched = collected.values.take(6).map { entity ->
            if (entity.thumbnailUrl.isBlank() || entity.title.startsWith("سبوتيفاي")) {
                try {
                    val encoded = URLEncoder.encode(entity.sourceUrl, "UTF-8")
                    val req = Request.Builder()
                        .url("https://open.spotify.com/oembed?url=$encoded")
                        .header("User-Agent", BROWSER_UA)
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val json = JSONObject(resp.body?.string() ?: "{}")
                            val oeTitle = json.optString("title").takeIf { it.isNotBlank() }
                            val oeThumb = json.optString("thumbnail_url").takeIf { it.startsWith("http") }
                            return@map entity.copy(
                                title = oeTitle ?: entity.title,
                                thumbnailUrl = oeThumb ?: entity.thumbnailUrl
                            )
                        }
                    }
                } catch (_: Exception) {}
            }
            entity
        }
        return enriched
    }

    internal fun parseSpotifyHtml(html: String, pageUrl: String = ""): List<CachedChannelMediaEntity> {
        val out = mutableListOf<CachedChannelMediaEntity>()
        val seen = HashSet<String>()
        val linkRegex = Regex("""https?://open\.spotify\.com/(track|album|playlist|episode)/([A-Za-z0-9]{15,30})""", RegexOption.IGNORE_CASE)
        for (match in linkRegex.findAll(html)) {
            val type = match.groupValues[1].lowercase()
            val id = match.groupValues[2]
            val trackUrl = "https://open.spotify.com/$type/$id"
            if (!seen.add(trackUrl)) continue
            out.add(
                CachedChannelMediaEntity(
                    id = "sp_${type}_$id",
                    title = "سبوتيفاي • رحمة رياض",
                    videoId = "",
                    sourceUrl = trackUrl,
                    thumbnailUrl = "",
                    publishedAt = "",
                    viewsCount = "",
                    description = "استماع مباشر عبر سبوتيفاي",
                    isShort = false,
                    categoryName = SongCategory.FEATURED.name,
                    channelName = "Spotify",
                    channelHandle = "",
                    isOfficialChannel = true,
                    fetchedAt = System.currentTimeMillis()
                )
            )
            if (out.size >= 10) break
        }
        // If cleanSource is itself a direct Spotify track/album link not referenced inside body anchors
        linkRegex.find(pageUrl)?.let { match ->
            val type = match.groupValues[1].lowercase()
            val id = match.groupValues[2]
            val trackUrl = "https://open.spotify.com/$type/$id"
            if (seen.add(trackUrl)) {
                val ogTitle = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)?.let { stripHtmlEntities(it).trim() }
                val ogThumb = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1).orEmpty()
                out.add(
                    0,
                    CachedChannelMediaEntity(
                        id = "sp_${type}_$id",
                        title = ogTitle?.takeIf { it.isNotBlank() } ?: "سبوتيفاي • رحمة رياض",
                        videoId = "",
                        sourceUrl = trackUrl,
                        thumbnailUrl = ogThumb,
                        publishedAt = "",
                        viewsCount = "",
                        description = ogTitle ?: "استماع مباشر عبر سبوتيفاي",
                        isShort = false,
                        categoryName = SongCategory.FEATURED.name,
                        channelName = "Spotify",
                        channelHandle = "",
                        isOfficialChannel = true,
                        fetchedAt = System.currentTimeMillis()
                    )
                )
            }
        }
        return out
    }

    private fun upgradeSoundCloudImage(rawUrl: String): String {
        val clean = rawUrl.replace("\\/", "/").trim()
        if (!clean.startsWith("http", ignoreCase = true)) return ""
        return clean
            .replace("-large.", "-t500x500.")
            .replace("-small.", "-t500x500.")
            .replace("-badge.", "-t500x500.")
    }

    private fun extractSoundCloudAuthorFromPath(url: String): String {
        val path = runCatching { URI(url).path?.trim('/') }.getOrNull().orEmpty()
        val slug = path.substringBefore('/').trim()
        if (slug.isBlank()) return "SoundCloud"
        return slug.replace("-", " ").replace("_", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
            .ifBlank { "SoundCloud" }
    }

    private fun extractSoundCloudHydrationArray(html: String): JSONArray? {
        val markerIdx = html.indexOf("__sc_hydration")
        if (markerIdx == -1) return null
        val startBracket = html.indexOf('[', markerIdx)
        if (startBracket == -1) return null
        var depth = 0
        var inString = false
        var escape = false
        var endBracket = -1
        for (i in startBracket until html.length) {
            val ch = html[i]
            if (escape) {
                escape = false
                continue
            }
            if (ch == '\\' && inString) {
                escape = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (ch == '[') depth++
                else if (ch == ']') {
                    depth--
                    if (depth == 0) {
                        endBracket = i
                        break
                    }
                }
            }
        }
        if (endBracket <= startBracket) return null
        return runCatching { JSONArray(html.substring(startBracket, endBracket + 1)) }.getOrNull()
    }

    private fun collectSoundCloudTracksFromJson(
        node: Any?,
        seenUrls: MutableSet<String>,
        out: MutableList<CachedChannelMediaEntity>
    ) {
        if (out.size >= 12) return
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectSoundCloudTracksFromJson(node.opt(i), seenUrls, out)
                    if (out.size >= 12) break
                }
            }
            is JSONObject -> {
                val permalinkUrl = node.optString("permalink_url").replace("\\/", "/").trim()
                val title = decodeUnicodeEscapes(node.optString("title")).trim()
                val kind = node.optString("kind").trim()
                val hasTrackFields = node.has("duration") || node.has("playback_count") || node.has("artwork_url") || kind.equals("track", true)
                val looksLikeTrackUrl = permalinkUrl.startsWith("https://soundcloud.com/", true) &&
                    permalinkUrl.removePrefix("https://soundcloud.com/").trim('/').contains("/")
                if (looksLikeTrackUrl && title.isNotBlank() && hasTrackFields && !kind.equals("user", true)) {
                    if (seenUrls.add(permalinkUrl)) {
                        val userObj = node.optJSONObject("user")
                        val authorName = userObj?.optString("username")?.trim()?.takeIf { it.isNotBlank() }
                            ?: userObj?.optString("full_name")?.trim()?.takeIf { it.isNotBlank() }
                            ?: extractSoundCloudAuthorFromPath(permalinkUrl)
                        val userPermalink = userObj?.optString("permalink")?.trim().orEmpty()
                        val avatarUrl = upgradeSoundCloudImage(userObj?.optString("avatar_url").orEmpty())
                        val artworkUrl = upgradeSoundCloudImage(node.optString("artwork_url")).ifBlank { avatarUrl }
                        val playCount = node.optLong("playback_count", -1L)
                        val likesVal = node.optLong("likes_count", -1L).let {
                            if (it > 0) it else node.optLong("favoritings_count", -1L)
                        }
                        val createdRaw = node.optString("created_at")
                            .ifBlank { node.optString("display_date") }
                            .trim()
                        val dateStr = Regex("""\d{4}-\d{2}-\d{2}""").find(createdRaw)?.value.orEmpty()
                        val durationStr = formatDurationMillis(node.optLong("duration", 0L))
                        val isOfficial = userPermalink.contains("rahma", true) ||
                            authorName.contains("رحمة رياض") ||
                            authorName.contains("rahma riad", true)

                        out.add(
                            CachedChannelMediaEntity(
                                id = "sc_${abs(permalinkUrl.hashCode())}",
                                title = title,
                                videoId = "",
                                sourceUrl = permalinkUrl,
                                thumbnailUrl = artworkUrl,
                                publishedAt = dateStr,
                                viewsCount = if (playCount > 0L) formatViews(playCount, "استماع") else "",
                                description = node.optString("description").trim().ifBlank { "$title • $authorName" }.take(240),
                                isShort = false,
                                categoryName = SongCategory.LATEST.name,
                                channelName = authorName,
                                channelHandle = if (userPermalink.isNotBlank()) "@$userPermalink" else "",
                                isOfficialChannel = isOfficial,
                                channelAvatarUrl = avatarUrl,
                                durationText = durationStr,
                                likesCount = if (likesVal > 0L) formatViews(likesVal, "") else "",
                                fetchedAt = System.currentTimeMillis()
                            )
                        )
                        return
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    collectSoundCloudTracksFromJson(node.opt(key), seenUrls, out)
                    if (out.size >= 12) break
                }
            }
        }
    }

    internal fun parseSoundCloudHtml(html: String): List<CachedChannelMediaEntity> {
        val out = mutableListOf<CachedChannelMediaEntity>()
        if (html.isBlank()) return out
        val seenUrls = HashSet<String>()

        // 1. Parse complete __sc_hydration JSON structure (real artwork, uploader, avatar, plays, likes, duration, date)
        extractSoundCloudHydrationArray(html)?.let { hydrationArr ->
            collectSoundCloudTracksFromJson(hydrationArr, seenUrls, out)
        }
        if (out.size >= 10) return out

        // 2. Fallback partial hydration snippet regex when HTML is fragment/truncated
        val trackJsonRegex = Regex(
            """"permalink_url"\s*:\s*"(https://soundcloud\.com/[^"]+)"[^}]*?"title"\s*:\s*"([^"]{2,150})""""
        )
        for (match in trackJsonRegex.findAll(html)) {
            val link = match.groupValues[1].replace("\\/", "/")
            if (link.count { it == '/' } < 4 || !seenUrls.add(link)) continue
            val rawTitle = decodeUnicodeEscapes(match.groupValues[2]).trim()
            if (rawTitle.isBlank()) continue
            val windowEnd = (match.range.last + 500).coerceAtMost(html.length)
            val slice = html.substring(match.range.first, windowEnd)
            val thumb = Regex(""""artwork_url"\s*:\s*"(https:[^"]+)"""").find(slice)
                ?.groupValues?.getOrNull(1)?.let { upgradeSoundCloudImage(it) }.orEmpty()
            val plays = Regex(""""playback_count"\s*:\s*(\d+)""").find(slice)
                ?.groupValues?.getOrNull(1)?.toLongOrNull() ?: -1L
            val authorName = extractSoundCloudAuthorFromPath(link)
            out.add(
                CachedChannelMediaEntity(
                    id = "sc_${abs(link.hashCode())}",
                    title = rawTitle,
                    videoId = "",
                    sourceUrl = link,
                    thumbnailUrl = thumb,
                    publishedAt = "",
                    viewsCount = if (plays > 0L) formatViews(plays, "استماع") else "",
                    description = "$rawTitle • $authorName",
                    isShort = false,
                    categoryName = SongCategory.LATEST.name,
                    channelName = authorName,
                    channelHandle = "",
                    isOfficialChannel = false,
                    fetchedAt = System.currentTimeMillis()
                )
            )
            if (out.size >= 10) return out
        }

        // 3. HTML anchor fallback for SEO SSR track links (later enriched by SoundCloud oEmbed)
        val anchorRegex = Regex(
            """<a[^>]+href=["'](/[a-zA-Z0-9_-]+/[a-zA-Z0-9_-]{3,})["'][^>]*>([^<]{3,140})</a>""",
            RegexOption.IGNORE_CASE
        )
        for (match in anchorRegex.findAll(html)) {
            val path = match.groupValues[1]
            if (path.startsWith("/search") || path.startsWith("/discover") || path.startsWith("/terms") ||
                path.startsWith("/pages") || path.startsWith("/tags") || path.startsWith("/stations")
            ) continue
            val fullUrl = "https://soundcloud.com$path"
            if (!seenUrls.add(fullUrl)) continue
            val title = stripHtmlEntities(match.groupValues[2]).trim()
            if (title.isBlank() || title.length < 3) continue
            val authorName = extractSoundCloudAuthorFromPath(fullUrl)
            out.add(
                CachedChannelMediaEntity(
                    id = "sc_${abs(fullUrl.hashCode())}",
                    title = title,
                    videoId = "",
                    sourceUrl = fullUrl,
                    thumbnailUrl = "",
                    publishedAt = "",
                    viewsCount = "",
                    description = "$title • $authorName",
                    isShort = false,
                    categoryName = SongCategory.LATEST.name,
                    channelName = authorName,
                    channelHandle = "",
                    isOfficialChannel = false,
                    fetchedAt = System.currentTimeMillis()
                )
            )
            if (out.size >= 10) break
        }
        return out
    }

    private fun fetchTelegramChannelMedia(
        vararg channels: String,
        query: String? = null
    ): List<CachedChannelMediaEntity> {
        val out = linkedMapOf<String, CachedChannelMediaEntity>()
        val encodedQ = query?.takeIf { it.isNotBlank() }?.let { URLEncoder.encode(it, "UTF-8") }
        for (ch in channels) {
            val cleanCh = ch.trim().removePrefix("@")
            if (cleanCh.isBlank()) continue
            val url = if (encodedQ != null) "https://t.me/s/$cleanCh?q=$encodedQ" else "https://t.me/s/$cleanCh"
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", BROWSER_UA)
                    .header("Accept", "text/html,application/xhtml+xml")
                    .header("Accept-Language", "ar,en;q=0.9")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val html = resp.body?.string().orEmpty()
                    parseTelegramChannelHtml(html, cleanCh).forEach { entity ->
                        out.putIfAbsent(entity.id, entity)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Telegram channel fetch failed ($url): ${e.message}")
            }
        }
        return out.values.toList()
    }

    internal fun parseTelegramChannelHtml(
        html: String,
        channelUsername: String = "RahmaRiad"
    ): List<CachedChannelMediaEntity> {
        val out = mutableListOf<CachedChannelMediaEntity>()
        if (html.isBlank()) return out
        val channelAvatar = Regex("""tgme_page_photo_image[^>]*>\s*<img[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
            ?: Regex("""tgme_widget_message_user_photo[^>]*>\s*<img[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)
            ?: ""
        val blocks = html.split("""data-post="""").drop(1)
        for (rawBlock in blocks) {
            val postSlug = rawBlock.substringBefore("\"").trim()
            if (postSlug.isBlank() || !postSlug.contains("/")) continue
            val block = rawBlock.take(6500)
            val videoSrc = Regex("""<video[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1)
                ?: Regex("""<source[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(block)?.groupValues?.getOrNull(1)
                ?: continue // Only include Telegram posts that actually carry playable video

            val thumb = Regex("""background-image:\s*url\(['"]?(https?://[^'")]+)['"]?\)""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1)
                ?: Regex("""<video[^>]+poster=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(block)?.groupValues?.getOrNull(1)
                ?: ""

            val rawText = Regex("""<div class="tgme_widget_message_text[^"]*"[^>]*>([\s\S]*?)</div>""")
                .find(block)?.groupValues?.getOrNull(1)
                ?.let { stripHtmlTags(it) }
                ?.trim()
                .orEmpty()
            val title = rawText.lineSequence().firstOrNull { it.isNotBlank() }?.take(120)
                ?: "فيديو تيليجرام • @$channelUsername"
            val rawViews = Regex("""<span class="tgme_widget_message_views">([^<]+)</span>""")
                .find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val views = if (rawViews.isNotBlank()) "$rawViews مشاهدة" else ""
            val dateAttr = Regex("""datetime=["'](\d{4}-\d{2}-\d{2})""").find(block)?.groupValues?.getOrNull(1).orEmpty()
            val postUrl = "https://t.me/$postSlug"
            val isOfficial = channelUsername.equals("RahmaRiad", ignoreCase = true) ||
                channelUsername.equals("rahmariadh", ignoreCase = true)
            val channelLabel = if (isOfficial) "رحمة رياض" else "@$channelUsername"

            MediaStreamResolver.preCacheDirectMediaStream(
                pageUrl = postUrl,
                directMediaUrl = videoSrc,
                title = title,
                thumbnailUrl = thumb.takeIf { it.isNotBlank() },
                platformLabel = "تيليجرام",
                channelName = channelLabel,
                isShort = true
            )

            out.add(
                CachedChannelMediaEntity(
                    id = "tg_${postSlug.replace("/", "_")}",
                    title = title,
                    videoId = "",
                    sourceUrl = postUrl,
                    thumbnailUrl = thumb,
                    publishedAt = dateAttr,
                    viewsCount = views,
                    description = rawText.ifBlank { "$title • $channelLabel" },
                    isShort = true,
                    categoryName = SongCategory.REELS.name,
                    channelName = channelLabel,
                    channelHandle = "@$channelUsername",
                    isOfficialChannel = isOfficial,
                    channelAvatarUrl = channelAvatar,
                    fetchedAt = System.currentTimeMillis()
                )
            )
            if (out.size >= 15) break
        }
        return out
    }

    private fun fetchFacebookVideos(
        query: String,
        settings: AppSettings,
        sourceUrl: String = ""
    ): List<CachedChannelMediaEntity> {
        val fromBing = fetchBingWebVideos("site:facebook.com/watch OR site:facebook.com/reel $query", settings, excludeYoutube = true)
        if (fromBing.isNotEmpty()) return fromBing

        val fbTarget = sourceUrl.takeIf { it.contains("facebook.com", true) }
            ?.let { base ->
                val clean = base.replace("www.facebook.com", "mbasic.facebook.com").trimEnd('/')
                if (clean.endsWith("/videos")) clean else "$clean/videos"
            } ?: "https://mbasic.facebook.com/rahmariad/videos"

        return try {
            val req = Request.Builder()
                .url(fbTarget)
                .header("User-Agent", BROWSER_UA)
                .header("Accept-Language", "ar,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val html = resp.body?.string().orEmpty()
                val out = mutableListOf<CachedChannelMediaEntity>()
                val seen = HashSet<String>()
                val videoLinkRegex = Regex("""href=["'](/(?:[^"']*/)?(?:videos|reel)/[A-Za-z0-9_.-]+[^"']*)["'][^>]*>([^<]{3,120})""")
                for (match in videoLinkRegex.findAll(html)) {
                    val path = match.groupValues[1].substringBefore("&amp;").substringBefore("?")
                    val fullUrl = "https://www.facebook.com$path"
                    if (!seen.add(fullUrl)) continue
                    val title = stripHtmlEntities(match.groupValues[2]).trim().ifBlank { "فيديو فيسبوك • رحمة رياض" }
                    val isReel = fullUrl.contains("/reel/", ignoreCase = true)
                    out.add(
                        CachedChannelMediaEntity(
                            id = "fb_${abs(fullUrl.hashCode())}",
                            title = title,
                            videoId = "",
                            sourceUrl = fullUrl,
                            thumbnailUrl = "",
                            publishedAt = "",
                            viewsCount = "",
                            description = "$title • فيسبوك",
                            isShort = isReel,
                            categoryName = if (isReel) SongCategory.REELS.name else SongCategory.MUSIC_VIDEO.name,
                            channelName = "Facebook",
                            channelHandle = "",
                            isOfficialChannel = false,
                            fetchedAt = System.currentTimeMillis()
                        )
                    )
                    if (out.size >= 10) break
                }
                out
            }
        } catch (e: Exception) {
            Log.w(TAG, "Facebook fetch failed: ${e.message}")
            emptyList()
        }
    }

    private fun fetchBingWebVideos(
        query: String,
        settings: AppSettings,
        excludeYoutube: Boolean = true
    ): List<CachedChannelMediaEntity> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://www.bing.com/videos/search?q=$encoded&FORM=HDRSC4"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_UA)
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "ar,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val html = resp.body?.string().orEmpty()
                if (html.isBlank()) return emptyList()
                parseBingVideoSearchHtml(html, settings, excludeYoutube)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Bing web video search failed ($query): ${e.message}")
            emptyList()
        }
    }

    internal fun parseBingVideoSearchHtml(
        html: String,
        settings: AppSettings = AppSettings(),
        excludeYoutube: Boolean = true
    ): List<CachedChannelMediaEntity> {
        val out = mutableListOf<CachedChannelMediaEntity>()
        val seenUrls = HashSet<String>()
        val cardJsonRegex = Regex("""(?:vrhm|m)=["'](\{[^"']*?(?:&quot;|")murl(?:&quot;|")[^"']*\})["']""")
        for (match in cardJsonRegex.findAll(html)) {
            val rawJson = stripHtmlEntities(match.groupValues[1])
            val json = runCatching { JSONObject(rawJson) }.getOrNull() ?: continue
            val pageUrl = json.optString("murl").ifBlank { json.optString("purl") }.trim()
            if (!pageUrl.startsWith("http", ignoreCase = true)) continue
            val lower = pageUrl.lowercase()
            if (excludeYoutube && (lower.contains("youtube.com") || lower.contains("youtu.be"))) continue
            if (!seenUrls.add(pageUrl)) continue

            val detection = LinkValidator.detectSource(pageUrl, settings.customLinkDomains)
            if (!LinkValidator.isSourceEnabledInSettings(detection, settings)) continue
            if (LinkValidator.isWebOnlyNonPlayableUrl(pageUrl)) continue

            val title = json.optString("t").trim().ifBlank { "فيديو • ${detection.matchedDomain}" }
            val thumb = json.optString("turl").takeIf { it.startsWith("http", true) }.orEmpty()
            val publisherFromJson = json.optString("p").ifBlank { json.optString("pub") }.trim()
            val domainHost = detection.matchedDomain.ifBlank { detection.sourceLabelArabic }
            val channelLabel = when {
                publisherFromJson.isNotBlank() && !publisherFromJson.equals(detection.matchedDomain, true) -> publisherFromJson
                detection.sourceType == LinkSourceType.SOUNDCLOUD -> extractSoundCloudAuthorFromPath(pageUrl)
                detection.isCustomDomainMatch -> "موقع مخصص ($domainHost)"
                else -> domainHost
            }
            val durationStr = json.optString("dur").trim()
            val rawViews = json.optString("v").ifBlank { json.optString("views") }.trim()
                .takeIf { it.any { ch -> ch.isDigit() } }.orEmpty()
            val isShort = lower.contains("/reel") || lower.contains("tiktok.com")
            val idPrefix = when (detection.sourceType) {
                LinkSourceType.TIKTOK -> "tt"
                LinkSourceType.INSTAGRAM -> "ig"
                LinkSourceType.FACEBOOK -> "fb"
                LinkSourceType.SOUNDCLOUD -> "sc"
                LinkSourceType.TELEGRAM -> "tg"
                else -> "web"
            }
            out.add(
                CachedChannelMediaEntity(
                    id = "${idPrefix}_${abs(pageUrl.hashCode())}",
                    title = title,
                    videoId = "",
                    sourceUrl = pageUrl,
                    thumbnailUrl = thumb,
                    publishedAt = "",
                    viewsCount = rawViews,
                    description = "$title • $channelLabel",
                    isShort = isShort,
                    categoryName = classifyCategory(title, channelLabel, isShort).name,
                    channelName = channelLabel,
                    channelHandle = "",
                    isOfficialChannel = false,
                    durationText = durationStr,
                    fetchedAt = System.currentTimeMillis()
                )
            )
            if (out.size >= 16) break
        }
        return out
    }

    private suspend fun fetchCustomDomainsMedia(
        domains: List<String>,
        query: String?,
        settings: AppSettings
    ): List<CachedChannelMediaEntity> = coroutineScope {
        val cleanDomains = domains.mapNotNull { raw ->
            raw.trim().lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .substringBefore("/")
                .takeIf { it.contains(".") && it.length > 3 }
        }.distinct().take(5)

        val jobs = cleanDomains.map { domain ->
            async {
                val results = linkedMapOf<String, CachedChannelMediaEntity>()
                fun collect(items: List<CachedChannelMediaEntity>) {
                    items.forEach { results.putIfAbsent(it.id, it) }
                }

                // 1. Try domain RSS/Atom feeds
                for (feedUrl in listOf("https://$domain/feed/", "https://$domain/rss", "https://$domain/rss.xml")) {
                    try {
                        val req = Request.Builder()
                            .url(feedUrl)
                            .header("User-Agent", BROWSER_UA)
                            .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
                            .build()
                        client.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                val xml = resp.body?.string().orEmpty()
                                if (xml.contains("<rss", true) || xml.contains("<feed", true)) {
                                    collect(parseCustomWebsiteRss(xml, domain, query))
                                }
                            }
                        }
                        if (results.size >= 6) break
                    } catch (_: Exception) {}
                }

                // 2. Crawl domain search or homepage HTML (VideoObject JSON-LD, og:video, <video>, video links)
                if (results.size < 6) {
                    val encodedQ = query?.takeIf { it.isNotBlank() }?.let { URLEncoder.encode(it, "UTF-8") }
                    val candidatePages = if (encodedQ != null) {
                        listOf("https://$domain/?s=$encodedQ", "https://$domain/search?q=$encodedQ", "https://$domain/")
                    } else {
                        listOf("https://$domain/")
                    }
                    for (pageUrl in candidatePages) {
                        try {
                            val req = Request.Builder()
                                .url(pageUrl)
                                .header("User-Agent", BROWSER_UA)
                                .header("Accept", "text/html,application/xhtml+xml")
                                .header("Accept-Language", "ar,en;q=0.9")
                                .build()
                            client.newCall(req).execute().use { resp ->
                                if (resp.isSuccessful) {
                                    val html = resp.body?.string().orEmpty()
                                    collect(parseCustomWebsiteHtml(html, resp.request.url.toString(), domain))
                                }
                            }
                            if (results.size >= 6) break
                        } catch (_: Exception) {}
                    }
                }

                // 3. Bing site:<domain> video discovery fallback if direct HTML yielded few items
                if (results.size < 4) {
                    val fallbackTopic = if (settings.rahmaRiadModeEnabled) "رحمة رياض" else "فيديو"
                    val siteQuery = if (!query.isNullOrBlank()) "site:$domain $query" else "site:$domain $fallbackTopic"
                    collect(fetchBingWebVideos(siteQuery, settings, excludeYoutube = true))
                }

                results.values.toList()
            }
        }

        jobs.flatMap { it.await() }
    }

    internal fun parseCustomWebsiteRss(
        xml: String,
        domain: String,
        queryFilter: String? = null
    ): List<CachedChannelMediaEntity> {
        val out = mutableListOf<CachedChannelMediaEntity>()
        if (xml.isBlank()) return out
        val itemRegex = Regex("""<(?:item|entry)\b[^>]*>([\s\S]*?)</(?:item|entry)>""", RegexOption.IGNORE_CASE)
        val normFilter = queryFilter?.takeIf { it.isNotBlank() }?.let { RahmaCatalog.normalizeArabic(it) }

        for (match in itemRegex.findAll(xml)) {
            val block = match.groupValues[1]
            val title = Regex("""<title[^>]*>(?:<!\[CDATA\[)?([\s\S]*?)(?:\]\]>)?</title>""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1)?.let { stripHtmlTags(it) }?.trim().orEmpty()
            val link = Regex("""<link[^>]*href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1)
                ?: Regex("""<link[^>]*>(?:<!\[CDATA\[)?(https?://[^<\]]+)""", RegexOption.IGNORE_CASE)
                    .find(block)?.groupValues?.getOrNull(1)
                ?: continue
            val mediaUrl = Regex("""<(?:enclosure|media:content)[^>]+url=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1)
            val thumb = Regex("""<media:thumbnail[^>]+url=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1)
                ?: Regex("""<enclosure[^>]+type=["']image/[^"']+["'][^>]+url=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(block)?.groupValues?.getOrNull(1)
                ?: ""
            val rawPubDate = Regex("""<(?:pubDate|published|updated)>([^<]+)</(?:pubDate|published|updated)>""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val pubDate = formatRssOrIsoDate(rawPubDate)
            val author = Regex("""<(?:dc:creator|author|name)[^>]*>(?:<!\[CDATA\[)?([^<\]]+)""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
                ?: domain

            if (title.isBlank() || !link.startsWith("http", true)) continue
            if (normFilter != null) {
                val tokens = normFilter.split(Regex("\\s+")).filter { it.length >= 2 }
                val hay = RahmaCatalog.normalizeArabic(title)
                if (tokens.isNotEmpty() && tokens.none { hay.contains(it) }) continue
            }

            if (!mediaUrl.isNullOrBlank() && MediaStreamResolver.isDirectMediaUri(mediaUrl)) {
                MediaStreamResolver.preCacheDirectMediaStream(
                    pageUrl = link.trim(),
                    directMediaUrl = mediaUrl,
                    title = title,
                    thumbnailUrl = thumb.takeIf { it.isNotBlank() },
                    platformLabel = "موقع مخصص ($domain)",
                    channelName = author
                )
            }

            out.add(
                CachedChannelMediaEntity(
                    id = "web_${abs(link.trim().hashCode())}",
                    title = title,
                    videoId = "",
                    sourceUrl = link.trim(),
                    thumbnailUrl = thumb,
                    publishedAt = pubDate,
                    viewsCount = "",
                    description = "$title • $author",
                    isShort = false,
                    categoryName = SongCategory.IMPORTED.name,
                    channelName = author,
                    channelHandle = "",
                    isOfficialChannel = false,
                    fetchedAt = System.currentTimeMillis()
                )
            )
            if (out.size >= 10) break
        }
        return out
    }

    internal fun parseCustomWebsiteHtml(
        html: String,
        pageUrl: String,
        domain: String
    ): List<CachedChannelMediaEntity> {
        val out = mutableListOf<CachedChannelMediaEntity>()
        if (html.isBlank()) return out
        val seen = HashSet<String>()
        val siteLabel = Regex("""<meta[^>]+property=["']og:site_name["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.let { stripHtmlEntities(it).trim() }
            ?.takeIf { it.isNotBlank() } ?: domain

        // 1. JSON-LD VideoObject / AudioObject items
        val jsonLdRegex = Regex("""<script[^>]+type=["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
        for (match in jsonLdRegex.findAll(html)) {
            val rawJson = match.groupValues[1].trim()
            val objects = mutableListOf<JSONObject>()
            if (rawJson.startsWith("[")) {
                runCatching { JSONArray(rawJson) }.getOrNull()?.let { arr ->
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { objects.add(it) }
                }
            } else {
                runCatching { JSONObject(rawJson) }.getOrNull()?.let { obj ->
                    objects.add(obj)
                    obj.optJSONArray("@graph")?.let { g ->
                        for (i in 0 until g.length()) g.optJSONObject(i)?.let { objects.add(it) }
                    }
                }
            }
            for (obj in objects) {
                val typeStr = obj.optString("@type")
                if (!typeStr.contains("VideoObject", true) && !typeStr.contains("AudioObject", true)) continue
                val title = obj.optString("name").trim().ifBlank { siteLabel }
                val targetUrl = obj.optString("url").takeIf { it.startsWith("http", true) }
                    ?: obj.optString("embedUrl").takeIf { it.startsWith("http", true) }
                    ?: pageUrl
                val contentUrl = obj.optString("contentUrl").takeIf { it.startsWith("http", true) }
                val thumb = obj.optString("thumbnailUrl").takeIf { it.startsWith("http", true) }.orEmpty()
                val publisher = obj.optJSONObject("author")?.optString("name")?.trim()?.takeIf { it.isNotBlank() }
                    ?: obj.optJSONObject("publisher")?.optString("name")?.trim()?.takeIf { it.isNotBlank() }
                    ?: obj.optString("author").takeIf { !it.startsWith("{") && it.isNotBlank() }
                    ?: siteLabel
                val viewMetric = obj.optJSONObject("interactionStatistic")?.optLong("userInteractionCount", -1L) ?: -1L
                val durationStr = formatIsoDuration(obj.optString("duration"))
                if (!seen.add(targetUrl)) continue
                if (!contentUrl.isNullOrBlank() && MediaStreamResolver.isDirectMediaUri(contentUrl)) {
                    MediaStreamResolver.preCacheDirectMediaStream(
                        pageUrl = targetUrl,
                        directMediaUrl = contentUrl,
                        title = title,
                        thumbnailUrl = thumb.takeIf { it.isNotBlank() },
                        platformLabel = "موقع مخصص ($domain)",
                        channelName = publisher
                    )
                }
                out.add(
                    CachedChannelMediaEntity(
                        id = "web_${abs(targetUrl.hashCode())}",
                        title = title,
                        videoId = "",
                        sourceUrl = targetUrl,
                        thumbnailUrl = thumb,
                        publishedAt = obj.optString("uploadDate").take(10),
                        viewsCount = if (viewMetric > 0L) formatViews(viewMetric) else "",
                        description = obj.optString("description").ifBlank { "$title • $publisher" },
                        isShort = false,
                        categoryName = SongCategory.IMPORTED.name,
                        channelName = publisher,
                        channelHandle = "",
                        isOfficialChannel = false,
                        durationText = durationStr,
                        fetchedAt = System.currentTimeMillis()
                    )
                )
            }
        }

        // 2. OpenGraph video or HTML5 <video>/<source> on the page itself
        val ogVideo = Regex("""<meta[^>]+(?:property|name)=["']og:video(?::secure_url)?["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
        val htmlVideoSrc = Regex("""<(?:video|source)[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
        val rawDirectMedia = ogVideo ?: htmlVideoSrc
        val resolvedMedia = rawDirectMedia?.let { resolveAbsoluteUrl(pageUrl, it) }
        if (!resolvedMedia.isNullOrBlank() && seen.add(pageUrl)) {
            val ogTitle = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)
                ?: Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                ?: siteLabel
            val ogThumb = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)?.let { resolveAbsoluteUrl(pageUrl, it) }.orEmpty()
            val cleanTitle = stripHtmlEntities(ogTitle).trim()
            val pubDate = Regex("""<meta[^>]+(?:property|name)=["'](?:article:published_time|video:release_date|date)["'][^>]+content=["'](\d{4}-\d{2}-\d{2})""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1).orEmpty()
            if (MediaStreamResolver.isDirectMediaUri(resolvedMedia)) {
                MediaStreamResolver.preCacheDirectMediaStream(
                    pageUrl = pageUrl,
                    directMediaUrl = resolvedMedia,
                    title = cleanTitle,
                    thumbnailUrl = ogThumb.takeIf { it.isNotBlank() },
                    platformLabel = "موقع مخصص ($domain)",
                    channelName = siteLabel
                )
            }
            out.add(
                CachedChannelMediaEntity(
                    id = "web_${abs(pageUrl.hashCode())}",
                    title = cleanTitle,
                    videoId = "",
                    sourceUrl = pageUrl,
                    thumbnailUrl = ogThumb,
                    publishedAt = pubDate,
                    viewsCount = "",
                    description = "$cleanTitle • $siteLabel",
                    isShort = false,
                    categoryName = SongCategory.IMPORTED.name,
                    channelName = siteLabel,
                    channelHandle = "",
                    isOfficialChannel = false,
                    fetchedAt = System.currentTimeMillis()
                )
            )
        }

        // 3. Anchor links on the custom domain pointing to video/media pages or direct .mp4 files
        val anchorRegex = Regex("""<a[^>]+href=["']([^"'#]+)["'][^>]*>([\s\S]{2,140}?)</a>""", RegexOption.IGNORE_CASE)
        for (match in anchorRegex.findAll(html)) {
            if (out.size >= 10) break
            val href = resolveAbsoluteUrl(pageUrl, match.groupValues[1]) ?: continue
            val lowerHref = href.lowercase()
            val hostMatches = runCatching { URI(href).host?.lowercase()?.removePrefix("www.") }.getOrNull()
                ?.let { it == domain || it.endsWith(".$domain") } == true
            val isDirectFile = lowerHref.endsWith(".mp4") || lowerHref.endsWith(".m3u8") || lowerHref.endsWith(".mp3")
            val isVideoRoute = lowerHref.contains("/video") || lowerHref.contains("/watch") ||
                lowerHref.contains("/clip") || lowerHref.contains("/reel") || lowerHref.contains("/song")
            if (!isDirectFile && !(hostMatches && isVideoRoute)) continue
            if (!seen.add(href)) continue
            val text = stripHtmlTags(match.groupValues[2]).trim()
            if (text.length < 3) continue
            out.add(
                CachedChannelMediaEntity(
                    id = "web_${abs(href.hashCode())}",
                    title = text.take(120),
                    videoId = "",
                    sourceUrl = href,
                    thumbnailUrl = "",
                    publishedAt = "",
                    viewsCount = "",
                    description = "${text.take(120)} • $siteLabel",
                    isShort = lowerHref.contains("/reel"),
                    categoryName = SongCategory.IMPORTED.name,
                    channelName = siteLabel,
                    channelHandle = "",
                    isOfficialChannel = false,
                    fetchedAt = System.currentTimeMillis()
                )
            )
        }
        return out
    }

    /**
     * Bounded parallel enrichment for non-YouTube items that still lack a real thumbnail
     * or real publisher name (e.g., SoundCloud HTML anchors via oEmbed, Instagram HTML shortcodes,
     * custom website links via OpenGraph meta tags). Never fabricates fake values on failure.
     */
    private suspend fun enrichMissingMetadata(
        items: List<CachedChannelMediaEntity>
    ): List<CachedChannelMediaEntity> = coroutineScope {
        val candidates = items.withIndex()
            .filter { (_, entity) ->
                entity.videoId.isBlank() &&
                    entity.sourceUrl.startsWith("http", ignoreCase = true) &&
                    (entity.thumbnailUrl.isBlank() ||
                        RahmaCatalog.isGenericPlaceholderStat(entity.channelName) ||
                        entity.title.contains("إنستغرام الرسمي"))
            }
            .take(6)

        if (candidates.isEmpty()) return@coroutineScope items

        val updatedMap = HashMap<Int, CachedChannelMediaEntity>()
        withTimeoutOrNull(1_800L) {
            val jobs = candidates.map { (idx, entity) ->
                async(Dispatchers.IO) {
                    val enriched = enrichSingleEntity(entity)
                    if (enriched != entity) idx to enriched else null
                }
            }
            for (job in jobs) {
                val res = job.await()
                if (res != null) {
                    updatedMap[res.first] = res.second
                }
            }
        }

        if (updatedMap.isEmpty()) return@coroutineScope items
        items.mapIndexed { idx, item -> updatedMap[idx] ?: item }
    }

    private fun enrichSingleEntity(entity: CachedChannelMediaEntity): CachedChannelMediaEntity {
        val url = entity.sourceUrl
        val lower = url.lowercase()
        try {
            if (lower.contains("soundcloud.com")) {
                val oembedUrl = "https://soundcloud.com/oembed?format=json&url=${URLEncoder.encode(url, "UTF-8")}"
                val req = Request.Builder()
                    .url(oembedUrl)
                    .header("User-Agent", BROWSER_UA)
                    .header("Accept", "application/json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = runCatching { JSONObject(resp.body?.string().orEmpty()) }.getOrNull()
                        if (json != null) {
                            val oeTitle = json.optString("title").trim()
                            val oeAuthor = json.optString("author_name").trim()
                            val oeThumb = json.optString("thumbnail_url")
                                ?.takeIf { it.startsWith("http", true) }
                                ?.let { upgradeSoundCloudImage(it) }.orEmpty()
                            return entity.copy(
                                title = if (oeTitle.isNotBlank()) oeTitle.take(120) else entity.title,
                                thumbnailUrl = entity.thumbnailUrl.ifBlank { oeThumb },
                                channelName = if (oeAuthor.isNotBlank()) oeAuthor else entity.channelName,
                                channelAvatarUrl = entity.channelAvatarUrl.ifBlank { oeThumb }
                            )
                        }
                    }
                }
            }

            if (lower.endsWith(".mp4") || lower.endsWith(".m3u8") || lower.endsWith(".mp3")) {
                return entity
            }

            val req = Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_UA)
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "ar,en;q=0.9")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return entity
                val html = resp.body?.string()?.take(48_000).orEmpty()
                if (html.isBlank()) return entity

                // If SoundCloud page HTML was returned directly, parse __sc_hydration first
                if (lower.contains("soundcloud.com")) {
                    val hydrated = parseSoundCloudHtml(html).firstOrNull {
                        it.sourceUrl.equals(url, ignoreCase = true) || it.thumbnailUrl.isNotBlank()
                    }
                    if (hydrated != null) {
                        return entity.copy(
                            title = hydrated.title.ifBlank { entity.title },
                            thumbnailUrl = entity.thumbnailUrl.ifBlank { hydrated.thumbnailUrl },
                            channelName = hydrated.channelName.ifBlank { entity.channelName },
                            channelHandle = hydrated.channelHandle.ifBlank { entity.channelHandle },
                            channelAvatarUrl = entity.channelAvatarUrl.ifBlank { hydrated.channelAvatarUrl },
                            viewsCount = entity.viewsCount.ifBlank { hydrated.viewsCount },
                            publishedAt = entity.publishedAt.ifBlank { hydrated.publishedAt },
                            durationText = entity.durationText.ifBlank { hydrated.durationText },
                            likesCount = entity.likesCount.ifBlank { hydrated.likesCount }
                        )
                    }
                }

                val ogThumb = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?.let { resolveAbsoluteUrl(url, stripHtmlEntities(it)) }
                    ?: Regex("""<meta[^>]+name=["']twitter:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                        .find(html)?.groupValues?.getOrNull(1)
                        ?.let { resolveAbsoluteUrl(url, stripHtmlEntities(it)) }
                    ?: ""

                val ogTitle = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?.let { stripHtmlEntities(it).trim() }
                    ?.takeIf { it.isNotBlank() && !it.equals("Instagram", true) }

                val ogSite = Regex("""<meta[^>]+property=["']og:site_name["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?.let { stripHtmlEntities(it).trim() }

                val authorMeta = Regex("""<meta[^>]+name=["']author["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?.let { stripHtmlEntities(it).trim() }

                val updatedChannel = when {
                    !authorMeta.isNullOrBlank() -> authorMeta
                    !ogSite.isNullOrBlank() && RahmaCatalog.isGenericPlaceholderStat(entity.channelName) -> ogSite
                    else -> entity.channelName
                }

                return entity.copy(
                    title = if (ogTitle != null && entity.title.contains("إنستغرام الرسمي")) ogTitle.take(120) else entity.title,
                    thumbnailUrl = entity.thumbnailUrl.ifBlank { ogThumb },
                    channelName = updatedChannel
                )
            }
        } catch (_: Exception) {
            return entity
        }
    }

    private fun resolveAbsoluteUrl(baseUrl: String, candidate: String): String? {
        val raw = candidate.trim().takeIf { it.isNotBlank() } ?: return null
        return try {
            val resolved = URI(baseUrl).resolve(raw).toString()
            if (resolved.startsWith("http://", true) || resolved.startsWith("https://", true)) resolved else null
        } catch (_: Exception) {
            raw.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
        }
    }

    private fun stripHtmlTags(html: String): String {
        return stripHtmlEntities(html.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " "))
    }

    private fun stripHtmlEntities(text: String): String {
        return text
            .replace("&quot;", "\"")
            .replace("&#34;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
    }

    private fun decodeUnicodeEscapes(input: String): String {
        return Regex("""\\u([0-9a-fA-F]{4})""").replace(input) { mr ->
            mr.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: mr.value
        }
    }

    private fun formatDurationSeconds(totalSeconds: Int): String {
        if (totalSeconds <= 0) return ""
        val hours = totalSeconds / 3600
        val mins = (totalSeconds % 3600) / 60
        val secs = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }

    private fun formatDurationMillis(ms: Long): String {
        if (ms <= 0L) return ""
        return formatDurationSeconds((ms / 1000L).toInt())
    }

    private fun formatIsoDuration(iso: String): String {
        if (!iso.startsWith("PT", ignoreCase = true)) return ""
        val h = Regex("""(\d+)H""", RegexOption.IGNORE_CASE).find(iso)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val m = Regex("""(\d+)M""", RegexOption.IGNORE_CASE).find(iso)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val s = Regex("""(\d+)S""", RegexOption.IGNORE_CASE).find(iso)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        return formatDurationSeconds(h * 3600 + m * 60 + s)
    }

    private fun formatRssOrIsoDate(raw: String): String {
        val clean = raw.trim()
        if (clean.isBlank()) return ""
        Regex("""\d{4}-\d{2}-\d{2}""").find(clean)?.value?.let { return it }
        return runCatching {
            val parser = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss", Locale.US)
            val date = parser.parse(clean.substringBefore(" GMT").substringBefore(" +").substringBefore(" -").trim())
            if (date != null) SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date) else ""
        }.getOrDefault("")
    }

    private fun formatViews(views: Long, unit: String = "مشاهدة"): String {
        if (views <= 0L) return ""
        val num = when {
            views >= 1_000_000_000L -> {
                val v = views / 1_000_000_000.0
                if (v >= 10.0) "${v.toInt()} مليار" else "${String.format(Locale.US, "%.1f", v).removeSuffix(".0")} مليار"
            }
            views >= 1_000_000L -> {
                val v = views / 1_000_000.0
                if (v >= 10.0) "${v.toInt()} مليون" else "${String.format(Locale.US, "%.1f", v).removeSuffix(".0")} مليون"
            }
            views >= 1_000L -> {
                val v = views / 1_000.0
                if (v >= 10.0) "${v.toInt()} ألف" else "${String.format(Locale.US, "%.1f", v).removeSuffix(".0")} ألف"
            }
            else -> views.toString()
        }
        return if (unit.isNotBlank()) "$num $unit" else num
    }

    @Volatile
    private var cachedTrendingQueries: List<String> = emptyList()
    @Volatile
    private var cachedTrendingFetchedAtMs: Long = 0L

    internal fun parseAutocompleteSuggestionsJson(raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return emptyList()
        val jsonPayload = if (trimmed.startsWith("[")) {
            trimmed
        } else {
            val startIdx = trimmed.indexOf('[')
            val endIdx = trimmed.lastIndexOf(']')
            if (startIdx >= 0 && endIdx > startIdx) trimmed.substring(startIdx, endIdx + 1) else return emptyList()
        }
        return runCatching {
            val root = JSONArray(jsonPayload)
            val arr = root.optJSONArray(1) ?: return@runCatching emptyList()
            val out = ArrayList<String>(arr.length())
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                val text = when (item) {
                    is JSONArray -> item.optString(0).trim()
                    is String -> item.trim()
                    else -> ""
                }
                if (text.isNotBlank() && seen.add(text.lowercase())) {
                    out.add(text)
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    suspend fun fetchYouTubeAutocompleteSuggestions(
        query: String,
        basimMode: Boolean = false
    ): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        if (basimMode && RahmaCatalog.isSongSearchQuery(clean)) return@withContext emptyList()
        val cacheKey = "${clean.lowercase()}|$basimMode"
        val now = System.currentTimeMillis()
        autocompleteCache[cacheKey]?.let { (cachedAt, list) ->
            if (now - cachedAt < SEARCH_CACHE_TTL_MS) return@withContext list
        }
        val encoded = runCatching { URLEncoder.encode(clean, "UTF-8") }.getOrDefault(clean)
        val urls = listOf(
            "https://suggestqueries-clients6.youtube.com/complete/search?client=youtube&ds=yt&hl=ar&gl=IQ&q=$encoded",
            "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&hl=ar&gl=IQ&q=$encoded"
        )
        for (url in urls) {
            val raw = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", BROWSER_UA)
                    .header("Accept-Language", "ar,en;q=0.9")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.string() else null
                }
            }.getOrNull() ?: continue
            val parsed = parseAutocompleteSuggestionsJson(raw)
                .filter { !basimMode || !RahmaCatalog.isSongSearchQuery(it) }
                .take(10)
            if (parsed.isNotEmpty()) {
                if (autocompleteCache.size >= 40) autocompleteCache.clear()
                autocompleteCache[cacheKey] = now to parsed
                return@withContext parsed
            }
        }
        emptyList()
    }

    suspend fun fetchYouTubeTrendingSearches(
        basimMode: Boolean = false,
        rahmaMode: Boolean = false
    ): List<String> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!basimMode && !rahmaMode && cachedTrendingQueries.isNotEmpty() && now - cachedTrendingFetchedAtMs < 15 * 60_000L) {
            return@withContext cachedTrendingQueries
        }
        val collected = LinkedHashSet<String>()
        if (basimMode) {
            collected.addAll(fetchYouTubeAutocompleteSuggestions("باسم الكربلائي", basimMode = true))
            collected.addAll(fetchYouTubeAutocompleteSuggestions("لطميات محرم", basimMode = true))
        } else if (rahmaMode) {
            collected.addAll(fetchYouTubeAutocompleteSuggestions("رحمة رياض", basimMode = false))
        } else {
            val suggestHot = runCatching {
                val req = Request.Builder()
                    .url("https://suggestqueries-clients6.youtube.com/complete/search?client=youtube&ds=yt&hl=ar&gl=IQ&q=")
                    .header("User-Agent", BROWSER_UA)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.string()?.let(::parseAutocompleteSuggestionsJson).orEmpty() else emptyList()
                }
            }.getOrDefault(emptyList())
            collected.addAll(suggestHot)

            if (collected.size < 6) {
                val trendingBrowse = runCatching {
                    executeInnerTubeBrowseRaw(
                        browseId = "FEtrending",
                        params = null,
                        continuationToken = null,
                        useAndroidClient = false
                    )
                }.getOrNull()
                if (!trendingBrowse.isNullOrBlank()) {
                    val temp = mutableListOf<CachedChannelMediaEntity>()
                    runCatching {
                        collectInnerTubeRenderers(JSONObject(trendingBrowse), temp, isShortsHint = false)
                    }
                    temp.mapNotNull { it.title.trim().takeIf { t -> t.length in 3..65 } }
                        .take(10)
                        .forEach { collected.add(it) }
                }
            }
        }
        val finalResult = collected
            .filter { !basimMode || !RahmaCatalog.isSongSearchQuery(it) }
            .take(10)
        if (!basimMode && !rahmaMode && finalResult.isNotEmpty()) {
            cachedTrendingQueries = finalResult
            cachedTrendingFetchedAtMs = now
        }
        finalResult
    }

    internal fun parseChannelsFromInnerTubeSearch(jsonText: String): Pair<List<YouTubeChannelSummary>, String?> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyList<YouTubeChannelSummary>() to null
        val out = mutableListOf<YouTubeChannelSummary>()
        val seenIds = HashSet<String>()

        fun visit(node: Any?) {
            when (node) {
                is JSONObject -> {
                    if (node.has("channelRenderer")) {
                        val r = node.getJSONObject("channelRenderer")
                        val channelId = r.optString("channelId").trim()
                        val title = extractRunsOrSimpleText(r.optJSONObject("title")).trim()
                        if (channelId.isNotBlank() && title.isNotBlank() && seenIds.add(channelId)) {
                            val avatar = extractLastThumbnailUrl(
                                r.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                            )
                            val subRaw = extractRunsOrSimpleText(r.optJSONObject("subscriberCountText")).trim()
                            val vidRaw = extractRunsOrSimpleText(r.optJSONObject("videoCountText")).trim()
                            val navUrl = r.optJSONObject("navigationEndpoint")
                                ?.optJSONObject("browseEndpoint")
                                ?.optString("canonicalBaseUrl")
                                .orEmpty()
                            val handle = when {
                                subRaw.startsWith("@") -> subRaw
                                navUrl.contains("/@") -> "@${navUrl.substringAfter("/@").substringBefore("/")}"
                                else -> ""
                            }
                            val subscriberText = when {
                                subRaw.isNotBlank() && !subRaw.startsWith("@") -> subRaw
                                vidRaw.contains("مشترك") || vidRaw.contains("subscriber", true) -> vidRaw
                                else -> ""
                            }
                            val videoText = if (vidRaw != subscriberText) vidRaw else ""
                            out.add(
                                YouTubeChannelSummary(
                                    channelId = channelId,
                                    title = title,
                                    handle = handle,
                                    avatarUrl = avatar,
                                    subscriberCountText = subscriberText,
                                    videoCountText = videoText
                                )
                            )
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        if (k != "channelRenderer") {
                            visit(node.opt(k))
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        visit(node.opt(i))
                    }
                }
            }
        }
        visit(root)
        val nextCont = extractContinuationToken(root)
        return out to nextCont
    }

    suspend fun searchYouTubeTypedPage(
        query: String,
        targetType: YouTubeSearchTargetType,
        sortMode: SearchResultSortMode,
        continuationToken: String? = null,
        settings: AppSettings = AppSettings()
    ): YouTubeTypedSearchPage = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank() && continuationToken.isNullOrBlank()) {
            return@withContext YouTubeTypedSearchPage()
        }
        val basimMode = settings.basimKarbalaiModeEnabled
        if (basimMode && RahmaCatalog.isSongSearchQuery(cleanQuery)) {
            return@withContext YouTubeTypedSearchPage()
        }
        val scopedQuery = if (basimMode && !cleanQuery.contains("باسم")) {
            "باسم الكربلائي $cleanQuery"
        } else {
            cleanQuery
        }

        val cacheKey = if (continuationToken.isNullOrBlank()) {
            "${scopedQuery.lowercase()}|${targetType.name}|${sortMode.name}|$basimMode|${settings.rahmaRiadModeEnabled}"
        } else null
        val now = System.currentTimeMillis()
        if (cacheKey != null) {
            typedSearchCache[cacheKey]?.let { (cachedAt, cachedPage) ->
                if (now - cachedAt < SEARCH_CACHE_TTL_MS) {
                    return@withContext cachedPage
                }
            }
        }

        val resultPage = when (targetType) {
            YouTubeSearchTargetType.VIDEOS -> {
                val params = when (sortMode) {
                    SearchResultSortMode.MOST_RELEVANT -> "EgIQAQ%3D%3D"
                    SearchResultSortMode.NEWEST -> "CAISAhAB"
                    SearchResultSortMode.MOST_VIEWED -> "CAMSAhAB"
                    SearchResultSortMode.OLDEST -> "EgIQAQ%3D%3D"
                }
                if (continuationToken.isNullOrBlank()) {
                    // Single direct InnerTube search call — zero AI grounding, lyric fan-out, or oEmbed enrichment stalls
                    val primaryPage = withTimeoutOrNull(4_500L) {
                        fetchViaInnerTubeSearchPage(
                            query = scopedQuery,
                            continuationToken = null,
                            isShortsQuery = false,
                            officialChannelId = null,
                            params = params
                        )
                    } ?: ChannelFetchPage(emptyList(), null, null)

                    val collectedItems = mutableListOf<CachedChannelMediaEntity>()
                    collectedItems.addAll(primaryPage.items)
                    var finalNextToken = primaryPage.nextContinuationToken
                    if (sortMode == SearchResultSortMode.OLDEST && !finalNextToken.isNullOrBlank()) {
                        val extraPage = withTimeoutOrNull(3_000L) {
                            fetchViaInnerTubeSearchPage(
                                query = scopedQuery,
                                continuationToken = finalNextToken,
                                isShortsQuery = false,
                                officialChannelId = null,
                                params = params
                            )
                        }
                        if (extraPage != null && extraPage.items.isNotEmpty()) {
                            collectedItems.addAll(extraPage.items)
                            finalNextToken = extraPage.nextContinuationToken ?: finalNextToken
                        }
                    }

                    val directSongs = if (collectedItems.isNotEmpty()) {
                        collectedItems
                            .distinctBy { it.videoId.ifBlank { it.id } }
                            .map { cachedEntityToSong(it) }
                    } else {
                        val pipedFallback = withTimeoutOrNull(3_500L) {
                            fetchViaPipedSearch(scopedQuery, null)
                        }.orEmpty()
                        pipedFallback
                            .distinctBy { it.videoId.ifBlank { it.id } }
                            .map { cachedEntityToSong(it) }
                    }
                    val filteredSongs = if (basimMode) RahmaCatalog.filterForBasimMode(directSongs) else directSongs
                    val sorted = when (sortMode) {
                        SearchResultSortMode.MOST_RELEVANT -> RahmaCatalog.mergeAndRankSmartSearch(
                            localSongs = emptyList(),
                            remoteSongs = filteredSongs,
                            query = cleanQuery,
                            prioritizeRahmaRiad = settings.rahmaRiadModeEnabled
                        )
                        SearchResultSortMode.NEWEST -> RahmaCatalog.sortChannelVideos(filteredSongs, ChannelVideoSortMode.NEWEST)
                        SearchResultSortMode.OLDEST -> RahmaCatalog.sortChannelVideos(filteredSongs, ChannelVideoSortMode.OLDEST)
                        SearchResultSortMode.MOST_VIEWED -> RahmaCatalog.sortChannelVideos(filteredSongs, ChannelVideoSortMode.POPULAR)
                    }
                    YouTubeTypedSearchPage(
                        videos = sorted,
                        nextContinuationToken = finalNextToken
                    )
                } else {
                    val page = withTimeoutOrNull(4_500L) {
                        fetchViaInnerTubeSearchPage(
                            query = scopedQuery,
                            continuationToken = continuationToken,
                            isShortsQuery = false,
                            officialChannelId = null,
                            params = params
                        )
                    } ?: ChannelFetchPage(emptyList(), null, null)
                    val rawSongs = page.items
                        .distinctBy { it.videoId.ifBlank { it.id } }
                        .map { cachedEntityToSong(it) }
                    val filteredSongs = if (basimMode) RahmaCatalog.filterForBasimMode(rawSongs) else rawSongs
                    val sorted = when (sortMode) {
                        SearchResultSortMode.MOST_RELEVANT -> RahmaCatalog.mergeAndRankSmartSearch(
                            localSongs = emptyList(),
                            remoteSongs = filteredSongs,
                            query = cleanQuery,
                            prioritizeRahmaRiad = settings.rahmaRiadModeEnabled
                        )
                        SearchResultSortMode.NEWEST -> RahmaCatalog.sortChannelVideos(filteredSongs, ChannelVideoSortMode.NEWEST)
                        SearchResultSortMode.OLDEST -> RahmaCatalog.sortChannelVideos(filteredSongs, ChannelVideoSortMode.OLDEST)
                        SearchResultSortMode.MOST_VIEWED -> RahmaCatalog.sortChannelVideos(filteredSongs, ChannelVideoSortMode.POPULAR)
                    }
                    YouTubeTypedSearchPage(
                        videos = sorted,
                        nextContinuationToken = page.nextContinuationToken
                    )
                }
            }

            YouTubeSearchTargetType.CHANNELS -> {
                val jsonText = withTimeoutOrNull(4_500L) {
                    executeInnerTubeSearchRaw(
                        query = scopedQuery,
                        continuationToken = continuationToken,
                        params = if (continuationToken.isNullOrBlank()) "EgIQAg%3D%3D" else null
                    )
                } ?: return@withContext YouTubeTypedSearchPage()
                val (rawChannels, nextTok) = parseChannelsFromInnerTubeSearch(jsonText)
                val filteredChannels = if (basimMode) {
                    rawChannels.filter { !RahmaCatalog.isSongSearchQuery(it.title) }
                } else {
                    rawChannels
                }
                val sortedChannels = when (sortMode) {
                    SearchResultSortMode.MOST_RELEVANT -> RahmaCatalog.rankChannelsByRelevance(filteredChannels, cleanQuery)
                    SearchResultSortMode.MOST_VIEWED -> filteredChannels.sortedByDescending {
                        RahmaCatalog.parseViewsMetric(it.subscriberCountText)
                    }
                    SearchResultSortMode.OLDEST -> filteredChannels.reversed()
                    SearchResultSortMode.NEWEST -> RahmaCatalog.rankChannelsByRelevance(filteredChannels, cleanQuery)
                }
                YouTubeTypedSearchPage(
                    channels = sortedChannels,
                    nextContinuationToken = nextTok
                )
            }

            YouTubeSearchTargetType.PLAYLISTS -> {
                val jsonText = withTimeoutOrNull(4_500L) {
                    executeInnerTubeSearchRaw(
                        query = scopedQuery,
                        continuationToken = continuationToken,
                        params = if (continuationToken.isNullOrBlank()) "EgIQAw%3D%3D" else null
                    )
                } ?: return@withContext YouTubeTypedSearchPage()
                val (rawPlaylists, nextTok) = parseChannelPlaylistsFromInnerTube(
                    jsonText = jsonText,
                    channelId = ""
                )
                val filteredPlaylists = if (basimMode) {
                    rawPlaylists.filter { !RahmaCatalog.isSongSearchQuery(it.title) }
                } else {
                    rawPlaylists
                }
                val sortedPlaylists = when (sortMode) {
                    SearchResultSortMode.MOST_RELEVANT -> RahmaCatalog.rankPlaylistsByRelevance(filteredPlaylists, cleanQuery)
                    SearchResultSortMode.MOST_VIEWED -> filteredPlaylists.sortedByDescending { it.videoCount }
                    SearchResultSortMode.OLDEST -> filteredPlaylists.reversed()
                    SearchResultSortMode.NEWEST -> RahmaCatalog.rankPlaylistsByRelevance(filteredPlaylists, cleanQuery)
                }
                YouTubeTypedSearchPage(
                    playlists = sortedPlaylists,
                    nextContinuationToken = nextTok
                )
            }
        }

        if (cacheKey != null && (resultPage.videos.isNotEmpty() || resultPage.channels.isNotEmpty() || resultPage.playlists.isNotEmpty())) {
            if (typedSearchCache.size >= 24) typedSearchCache.clear()
            typedSearchCache[cacheKey] = now to resultPage
        }
        resultPage
    }

    data class SubscribedChannelUpload(
        val videoId: String,
        val title: String,
        val channelId: String,
        val channelTitle: String,
        val publishedAtRaw: String,
        val publishedEpochMs: Long?,
        val thumbnailUrl: String?,
        val watchUrl: String,
        val isUpcomingPremiere: Boolean = false,
        val premiereStartTimeMs: Long = 0L
    )

    /**
     * Fetches the latest genuine uploads for a subscribed YouTube channel via its official Atom XML feed,
     * preserving the exact ISO-8601 <published> timestamp and probing the newest upload for upcoming Premiere
     * countdown status ("عرض أول") so published Premieres are recognized immediately.
     */
    suspend fun fetchSubscribedChannelLatestUploads(
        channelId: String,
        fallbackTitle: String = "",
        maxItems: Int = 4
    ): List<SubscribedChannelUpload> = withContext(Dispatchers.IO) {
        val cleanId = channelId.trim()
        if (!cleanId.startsWith("UC") || cleanId.length < 16) return@withContext emptyList()
        val url = "https://www.youtube.com/feeds/videos.xml?channel_id=$cleanId"
        val xmlBody = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_UA)
                .header("Accept", "application/atom+xml, application/xml, text/xml")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull() ?: return@withContext emptyList()

        val results = mutableListOf<SubscribedChannelUpload>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(xmlBody))
            var event = parser.eventType
            var inEntry = false
            var feedAuthor = fallbackTitle
            var curVideoId = ""
            var curTitle = ""
            var curAuthor = ""
            var curPublished = ""
            var curThumb = ""
            var currentTag = ""

            while (event != XmlPullParser.END_DOCUMENT && results.size < maxItems) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name.orEmpty()
                        currentTag = name
                        if (name == "entry") {
                            inEntry = true
                            curVideoId = ""
                            curTitle = ""
                            curAuthor = ""
                            curPublished = ""
                            curThumb = ""
                        } else if (inEntry && (name == "media:thumbnail" || name.endsWith(":thumbnail"))) {
                            val tUrl = parser.getAttributeValue(null, "url").orEmpty()
                            if (tUrl.isNotBlank()) curThumb = tUrl
                        }
                    }
                    XmlPullParser.TEXT -> {
                        val txt = parser.text.orEmpty().trim()
                        if (txt.isNotEmpty()) {
                            if (!inEntry && currentTag == "title" && feedAuthor.isBlank()) {
                                feedAuthor = txt
                            } else if (inEntry) {
                                when (currentTag) {
                                    "yt:videoId", "videoId" -> if (curVideoId.isBlank()) curVideoId = txt
                                    "title" -> if (curTitle.isBlank()) curTitle = txt
                                    "name" -> if (curAuthor.isBlank()) curAuthor = txt
                                    "published" -> if (curPublished.isBlank()) curPublished = txt
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val name = parser.name.orEmpty()
                        if (name == "entry" && inEntry) {
                            inEntry = false
                            if (curVideoId.length == 11 && curTitle.isNotBlank()) {
                                val resolvedAuthor = curAuthor.ifBlank { feedAuthor.ifBlank { fallbackTitle } }
                                val epoch = com.example.data.RahmaRepository.parseIsoOrDateEpochMs(curPublished)
                                val thumb = curThumb.ifBlank { "https://i.ytimg.com/vi/$curVideoId/hqdefault.jpg" }
                                val isFuturePublished = epoch != null && epoch > System.currentTimeMillis() + 60_000L
                                results.add(
                                    SubscribedChannelUpload(
                                        videoId = curVideoId,
                                        title = curTitle,
                                        channelId = cleanId,
                                        channelTitle = resolvedAuthor,
                                        publishedAtRaw = curPublished,
                                        publishedEpochMs = epoch,
                                        thumbnailUrl = thumb,
                                        watchUrl = "https://www.youtube.com/watch?v=$curVideoId",
                                        isUpcomingPremiere = isFuturePublished,
                                        premiereStartTimeMs = if (isFuturePublished) epoch ?: 0L else 0L
                                    )
                                )
                            }
                        }
                        currentTag = ""
                    }
                }
                event = parser.next()
            }
        }
        // Enrich the single newest upload with fast Premiere countdown detection when recently published
        if (results.isNotEmpty()) {
            val newest = results[0]
            val ageMs = newest.publishedEpochMs?.let { System.currentTimeMillis() - it } ?: 0L
            if (newest.isUpcomingPremiere || ageMs <= 72L * 3_600_000L) {
                val premiereInfo = runCatching {
                    MediaStreamResolver.fetchPremiereStatus(newest.videoId)
                }.getOrNull()
                if (premiereInfo != null && premiereInfo.isPending()) {
                    results[0] = newest.copy(
                        isUpcomingPremiere = true,
                        premiereStartTimeMs = premiereInfo.scheduledStartTimeMs
                            .takeIf { it > 0L } ?: newest.premiereStartTimeMs
                    )
                }
            }
        }
        results
    }
}

