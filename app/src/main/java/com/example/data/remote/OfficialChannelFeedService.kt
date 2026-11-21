package com.example.data.remote

import android.util.Log
import android.util.Xml
import com.example.data.RahmaCatalog
import com.example.data.local.CachedChannelMediaEntity
import com.example.model.AppSettings
import com.example.model.LinkSourceType
import com.example.model.Song
import com.example.model.SongCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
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

object OfficialChannelFeedService {

    private const val TAG = "OfficialChannelFeed"
    private const val OFFICIAL_HANDLE = "@RahmaRiad"
    private const val OFFICIAL_IG_USERNAME = "rahmariadh"
    private const val OFFICIAL_IG_HANDLE = "@rahmariadh"
    private const val IG_WEB_APP_ID = "936619743392459"
    private const val CONSENT_COOKIE = "CONSENT=YES+cb.20210328-17-p0.en+FX+999; SOCS=CAI"
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    @Volatile
    private var cachedOfficialChannelId: String? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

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

        val ytEnabled = settings.configFor(LinkSourceType.YOUTUBE).enabled
        val igEnabled = settings.configFor(LinkSourceType.INSTAGRAM).enabled
        val ttEnabled = settings.configFor(LinkSourceType.TIKTOK).enabled
        val fbEnabled = settings.configFor(LinkSourceType.FACEBOOK).enabled
        val tgEnabled = settings.configFor(LinkSourceType.TELEGRAM).enabled
        val scEnabled = settings.configFor(LinkSourceType.SOUNDCLOUD).enabled
        val spEnabled = settings.configFor(LinkSourceType.SPOTIFY).enabled
        val webVideoEnabled = settings.externalLinksEnabled
        val customEnabled = settings.customSourceConfig.enabled && settings.customLinkDomains.isNotEmpty()

        val ytSourceUrl = settings.configFor(LinkSourceType.YOUTUBE).effectiveUrl(LinkSourceType.YOUTUBE)
        val igSourceUrl = settings.configFor(LinkSourceType.INSTAGRAM).effectiveUrl(LinkSourceType.INSTAGRAM)
        val ttSourceUrl = settings.configFor(LinkSourceType.TIKTOK).effectiveUrl(LinkSourceType.TIKTOK)
        val fbSourceUrl = settings.configFor(LinkSourceType.FACEBOOK).effectiveUrl(LinkSourceType.FACEBOOK)
        val tgSourceUrl = settings.configFor(LinkSourceType.TELEGRAM).effectiveUrl(LinkSourceType.TELEGRAM)
        val scSourceUrl = settings.configFor(LinkSourceType.SOUNDCLOUD).effectiveUrl(LinkSourceType.SOUNDCLOUD)
        val spSourceUrl = settings.configFor(LinkSourceType.SPOTIFY).effectiveUrl(LinkSourceType.SPOTIFY)

        val igUsername = extractInstagramUsernameFromUrl(igSourceUrl)
        val ttHandle = extractTikTokHandleFromUrl(ttSourceUrl)
        val tgChannel = extractTelegramUsernameFromUrl(tgSourceUrl)

        val resolvedChannelId = if (ytEnabled) {
            cachedOfficialChannelId
                ?: resolveChannelIdFromHandle(ytSourceUrl)
                ?: resolveChannelIdFromHandle("https://www.youtube.com/@RahmaRiad")
                ?: resolveChannelIdFromHandle("https://www.youtube.com/@RahmaRiad/videos")
        } else null
        if (!resolvedChannelId.isNullOrBlank()) {
            cachedOfficialChannelId = resolvedChannelId
        }

        if (!continuationToken.isNullOrBlank()) {
            if (!ytEnabled) {
                return@withContext ChannelFetchPage(emptyList(), null, null)
            }
            val paged = fetchViaInnerTubeBrowse(
                browseId = resolvedChannelId,
                params = null,
                continuationToken = continuationToken,
                isShortsTab = false,
                isOfficialBrowse = true
            )
            addAllUnique(paged.items)
            nextToken = paged.nextContinuationToken
            return@withContext ChannelFetchPage(
                items = collected.values.toList(),
                nextContinuationToken = nextToken,
                channelId = resolvedChannelId
            )
        }

        // Launch ALL enabled platforms & websites concurrently with safe timeouts per provider
        coroutineScope {
            val ytVideosJob = if (ytEnabled && !resolvedChannelId.isNullOrBlank()) {
                async {
                    withTimeoutOrNull(12_000L) {
                        fetchViaInnerTubeBrowse(
                            browseId = resolvedChannelId,
                            params = "EgZ2aWRlb3PyBgQKAjoA", // Videos tab
                            continuationToken = null,
                            isShortsTab = false,
                            isOfficialBrowse = true
                        )
                    }
                }
            } else null

            val ytShortsJob = if (ytEnabled && !resolvedChannelId.isNullOrBlank()) {
                async {
                    withTimeoutOrNull(12_000L) {
                        fetchViaInnerTubeBrowse(
                            browseId = resolvedChannelId,
                            params = "EgZzaG9ydHPyBgUKA5oBAA%3D%3D", // Shorts tab
                            continuationToken = null,
                            isShortsTab = true,
                            isOfficialBrowse = true
                        )
                    }
                }
            } else null

            val igJob = if (igEnabled) {
                async {
                    withTimeoutOrNull(12_000L) {
                        val merged = linkedMapOf<String, CachedChannelMediaEntity>()
                        fetchOfficialInstagramMedia(igUsername).forEach { merged.putIfAbsent(it.id, it) }
                        if (merged.size < 10) {
                            fetchBingWebVideos(
                                "site:instagram.com/$igUsername/reel OR site:instagram.com/$igUsername",
                                settings,
                                excludeYoutube = true
                            ).forEach { merged.putIfAbsent(it.id, it) }
                        }
                        if (merged.size < 8) {
                            fetchBingWebVideos(
                                "site:instagram.com/reel رحمة رياض",
                                settings,
                                excludeYoutube = true
                            ).forEach { merged.putIfAbsent(it.id, it) }
                        }
                        merged.values.toList()
                    }.orEmpty()
                }
            } else null

            val ttJob = if (ttEnabled) {
                async {
                    withTimeoutOrNull(10_000L) {
                        fetchTikTokVideos(query = null, primaryHandle = ttHandle, settings = settings)
                    }.orEmpty()
                }
            } else null

            val dmJob = if (webVideoEnabled || settings.customLinkDomains.any { it.contains("dailymotion", true) }) {
                async {
                    withTimeoutOrNull(8_000L) {
                        fetchDailymotionVideos("رحمة رياض", sortRecent = true, limit = 12)
                    }.orEmpty()
                }
            } else null

            val fbJob = if (fbEnabled) {
                async {
                    withTimeoutOrNull(8_000L) {
                        fetchFacebookVideos("رحمة رياض", settings, fbSourceUrl)
                    }.orEmpty()
                }
            } else null

            val scJob = if (scEnabled) {
                async {
                    withTimeoutOrNull(8_000L) {
                        fetchSoundCloudMedia("رحمة رياض", scSourceUrl)
                    }.orEmpty()
                }
            } else null

            val spJob = if (spEnabled) {
                async {
                    withTimeoutOrNull(8_000L) {
                        fetchSpotifyMedia("رحمة رياض", spSourceUrl, settings)
                    }.orEmpty()
                }
            } else null

            val tgJob = if (tgEnabled) {
                async {
                    withTimeoutOrNull(8_000L) {
                        fetchTelegramChannelMedia(tgChannel, "RahmaRiad", "rahmariadh", query = null)
                    }.orEmpty()
                }
            } else null

            val bingWebJob = if (webVideoEnabled) {
                async {
                    withTimeoutOrNull(9_000L) {
                        fetchBingWebVideos("رحمة رياض اغنية فيديو", settings, excludeYoutube = true)
                    }.orEmpty()
                }
            } else null

            val customDomainsJob = if (customEnabled) {
                async {
                    withTimeoutOrNull(10_000L) {
                        fetchCustomDomainsMedia(settings.customLinkDomains, query = null, settings = settings)
                    }.orEmpty()
                }
            } else null

            val videosRes = ytVideosJob?.await()
            val shortsRes = ytShortsJob?.await()
            val igMedia = igJob?.await().orEmpty()
            val ttMedia = ttJob?.await().orEmpty()
            val dmMedia = dmJob?.await().orEmpty()
            val fbMedia = fbJob?.await().orEmpty()
            val scMedia = scJob?.await().orEmpty()
            val spMedia = spJob?.await().orEmpty()
            val tgMedia = tgJob?.await().orEmpty()
            val bingWebMedia = bingWebJob?.await().orEmpty()
            val customMedia = customDomainsJob?.await().orEmpty()

            // Add non-YouTube items + official YouTube items cleanly
            addAllUnique(igMedia)
            addAllUnique(ttMedia)
            addAllUnique(dmMedia)
            addAllUnique(fbMedia)
            addAllUnique(scMedia)
            addAllUnique(spMedia)
            addAllUnique(tgMedia)
            addAllUnique(bingWebMedia)
            addAllUnique(customMedia)
            if (videosRes != null) addAllUnique(videosRes.items)
            if (shortsRes != null) addAllUnique(shortsRes.items)
            nextToken = videosRes?.nextContinuationToken ?: shortsRes?.nextContinuationToken
        }

        // YouTube Atom/RSS & Piped/Invidious fallback ONLY when YouTube is enabled
        if (ytEnabled) {
            val ytCount = collected.values.count { it.videoId.isNotBlank() }
            if (ytCount < 10) {
                val candidateFeeds = mutableListOf(
                    "https://www.youtube.com/feeds/videos.xml?user=rahmariad"
                )
                if (!resolvedChannelId.isNullOrBlank()) {
                    candidateFeeds.add(0, "https://www.youtube.com/feeds/videos.xml?channel_id=$resolvedChannelId")
                }
                for (feedUrl in candidateFeeds.distinct()) {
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
            }

            val updatedYtCount = collected.values.count { it.videoId.isNotBlank() }
            if (updatedYtCount < 10 && !resolvedChannelId.isNullOrBlank()) {
                addAllUnique(fetchPipedChannel(resolvedChannelId))
            }
            if (collected.values.none { it.videoId.isNotBlank() }) {
                addAllUnique(fetchViaInnerTubeSearch("رحمة رياض @RahmaRiad", isShortsQuery = false, officialChannelId = resolvedChannelId))
                addAllUnique(fetchViaInnerTubeSearch("رحمة رياض #shorts", isShortsQuery = true, officialChannelId = resolvedChannelId))
            }
            if (collected.values.none { it.videoId.isNotBlank() }) {
                addAllUnique(fetchViaPipedSearch("رحمة رياض", officialChannelId = resolvedChannelId))
            }
            if (collected.values.none { it.videoId.isNotBlank() }) {
                addAllUnique(fetchViaInvidiousSearch("رحمة رياض", officialChannelId = resolvedChannelId))
            }
        }

        // Enrich any non-YouTube items missing real thumbnail or publisher metadata via oEmbed / OpenGraph
        val enrichedList = enrichMissingMetadata(collected.values.toList())

        ChannelFetchPage(
            items = enrichedList,
            nextContinuationToken = nextToken,
            channelId = resolvedChannelId
        )
    }

    /**
     * Unlimited Multi-Source Smart Search across ALL enabled websites & platforms (YouTube, TikTok,
     * Instagram, Facebook, Dailymotion, SoundCloud, Telegram, Web video sites & custom domains),
     * preserving real publisher/site names and balanced visibility across platforms.
     */
    suspend fun smartSearchRahmaRiad(
        query: String,
        settings: AppSettings = AppSettings()
    ): List<Song> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext emptyList()

        val ytEnabled = settings.configFor(LinkSourceType.YOUTUBE).enabled
        val igEnabled = settings.configFor(LinkSourceType.INSTAGRAM).enabled
        val ttEnabled = settings.configFor(LinkSourceType.TIKTOK).enabled
        val fbEnabled = settings.configFor(LinkSourceType.FACEBOOK).enabled
        val tgEnabled = settings.configFor(LinkSourceType.TELEGRAM).enabled
        val scEnabled = settings.configFor(LinkSourceType.SOUNDCLOUD).enabled
        val spEnabled = settings.configFor(LinkSourceType.SPOTIFY).enabled
        val webVideoEnabled = settings.externalLinksEnabled
        val customEnabled = settings.customSourceConfig.enabled && settings.customLinkDomains.isNotEmpty()

        val ytSourceUrl = settings.configFor(LinkSourceType.YOUTUBE).effectiveUrl(LinkSourceType.YOUTUBE)
        val igSourceUrl = settings.configFor(LinkSourceType.INSTAGRAM).effectiveUrl(LinkSourceType.INSTAGRAM)
        val ttSourceUrl = settings.configFor(LinkSourceType.TIKTOK).effectiveUrl(LinkSourceType.TIKTOK)
        val fbSourceUrl = settings.configFor(LinkSourceType.FACEBOOK).effectiveUrl(LinkSourceType.FACEBOOK)
        val tgSourceUrl = settings.configFor(LinkSourceType.TELEGRAM).effectiveUrl(LinkSourceType.TELEGRAM)
        val scSourceUrl = settings.configFor(LinkSourceType.SOUNDCLOUD).effectiveUrl(LinkSourceType.SOUNDCLOUD)
        val spSourceUrl = settings.configFor(LinkSourceType.SPOTIFY).effectiveUrl(LinkSourceType.SPOTIFY)

        val igUsername = extractInstagramUsernameFromUrl(igSourceUrl)
        val ttHandle = extractTikTokHandleFromUrl(ttSourceUrl)
        val tgChannel = extractTelegramUsernameFromUrl(tgSourceUrl)

        val openSearch = settings.globalOpenSearchEnabled
        val officialChannelId = if (ytEnabled && !openSearch) {
            cachedOfficialChannelId
                ?: resolveChannelIdFromHandle(ytSourceUrl)
                ?: resolveChannelIdFromHandle("https://www.youtube.com/@RahmaRiad")?.also {
                    cachedOfficialChannelId = it
                }
        } else null

        val containsArtist = cleanQuery.contains("رحمة") ||
            cleanQuery.contains("rahma", ignoreCase = true)

        val primaryChannelQuery = "@RahmaRiad $cleanQuery"
        val broadArtistQuery = when {
            openSearch -> cleanQuery
            containsArtist -> cleanQuery
            else -> "رحمة رياض $cleanQuery"
        }

        val collectedEntities = linkedMapOf<String, CachedChannelMediaEntity>()

        fun putEntities(list: List<CachedChannelMediaEntity>) {
            for (item in list) {
                val dedupeKey = item.videoId.takeIf { it.isNotBlank() } ?: item.id
                val existing = collectedEntities[dedupeKey]
                if (existing == null || (!existing.isOfficialChannel && item.isOfficialChannel)) {
                    collectedEntities[dedupeKey] = item
                }
            }
        }

        coroutineScope {
            val ytOfficialJob = if (ytEnabled && !openSearch) {
                async {
                    withTimeoutOrNull(8_000L) {
                        fetchViaInnerTubeSearch(primaryChannelQuery, isShortsQuery = false, officialChannelId = officialChannelId)
                    }.orEmpty()
                }
            } else null

            val ytBroadJob = if (ytEnabled) {
                async {
                    withTimeoutOrNull(8_000L) {
                        fetchViaInnerTubeSearch(broadArtistQuery, isShortsQuery = false, officialChannelId = officialChannelId)
                    }.orEmpty()
                }
            } else null

            val ytShortsJob = if (ytEnabled) {
                async {
                    withTimeoutOrNull(8_000L) {
                        val shortsQ = if (openSearch) "$cleanQuery #shorts" else "رحمة رياض $cleanQuery #shorts"
                        fetchViaInnerTubeSearch(shortsQ, isShortsQuery = true, officialChannelId = officialChannelId)
                    }.orEmpty()
                }
            } else null

            val tiktokJob = if (ttEnabled) {
                async {
                    withTimeoutOrNull(8_000L) {
                        fetchTikTokVideos(query = broadArtistQuery, primaryHandle = if (openSearch) "" else ttHandle, settings = settings)
                    }.orEmpty()
                }
            } else null

            val dailymotionJob = if (webVideoEnabled || settings.customLinkDomains.any { it.contains("dailymotion", true) }) {
                async {
                    withTimeoutOrNull(7_000L) {
                        fetchDailymotionVideos(broadArtistQuery, sortRecent = false, limit = 10)
                    }.orEmpty()
                }
            } else null

            val instagramJob = if (igEnabled) {
                async {
                    withTimeoutOrNull(9_000L) {
                        if (openSearch) {
                            fetchBingWebVideos("site:instagram.com $cleanQuery", settings, excludeYoutube = true)
                        } else {
                            val normQ = RahmaCatalog.normalizeArabic(cleanQuery)
                            val direct = fetchOfficialInstagramMedia(igUsername)
                                .filter { item ->
                                    RahmaCatalog.normalizeArabic("${item.title} ${item.description}").contains(normQ)
                                }
                            if (direct.isNotEmpty()) direct else {
                                fetchBingWebVideos("site:instagram.com $broadArtistQuery", settings, excludeYoutube = true)
                            }
                        }
                    }.orEmpty()
                }
            } else null

            val facebookJob = if (fbEnabled) {
                async {
                    withTimeoutOrNull(7_000L) {
                        fetchFacebookVideos(broadArtistQuery, settings, if (openSearch) "" else fbSourceUrl)
                    }.orEmpty()
                }
            } else null

            val soundCloudJob = if (scEnabled) {
                async {
                    withTimeoutOrNull(7_000L) {
                        fetchSoundCloudMedia(broadArtistQuery, if (openSearch) "" else scSourceUrl, includeOfficialProfile = !openSearch)
                    }.orEmpty()
                }
            } else null

            val spotifyJob = if (spEnabled) {
                async {
                    withTimeoutOrNull(7_000L) {
                        fetchSpotifyMedia(broadArtistQuery, if (openSearch) "" else spSourceUrl, settings)
                    }.orEmpty()
                }
            } else null

            val telegramJob = if (tgEnabled) {
                async {
                    withTimeoutOrNull(7_000L) {
                        if (openSearch) {
                            fetchBingWebVideos("site:t.me $cleanQuery", settings, excludeYoutube = true)
                        } else {
                            fetchTelegramChannelMedia(tgChannel, "RahmaRiad", "rahmariadh", query = cleanQuery)
                        }
                    }.orEmpty()
                }
            } else null

            val bingWebJob = if (webVideoEnabled) {
                async {
                    withTimeoutOrNull(8_000L) {
                        fetchBingWebVideos(broadArtistQuery, settings, excludeYoutube = true)
                    }.orEmpty()
                }
            } else null

            val customDomainsJob = if (customEnabled) {
                async {
                    withTimeoutOrNull(9_000L) {
                        fetchCustomDomainsMedia(settings.customLinkDomains, query = broadArtistQuery, settings = settings)
                    }.orEmpty()
                }
            } else null

            putEntities(ytOfficialJob?.await().orEmpty())
            putEntities(ytBroadJob?.await().orEmpty())
            putEntities(ytShortsJob?.await().orEmpty())
            putEntities(tiktokJob?.await().orEmpty())
            putEntities(dailymotionJob?.await().orEmpty())
            putEntities(instagramJob?.await().orEmpty())
            putEntities(facebookJob?.await().orEmpty())
            putEntities(soundCloudJob?.await().orEmpty())
            putEntities(spotifyJob?.await().orEmpty())
            putEntities(telegramJob?.await().orEmpty())
            putEntities(bingWebJob?.await().orEmpty())
            putEntities(customDomainsJob?.await().orEmpty())
        }

        // YouTube fallbacks ONLY if YouTube enabled and YT count is still low
        if (ytEnabled && collectedEntities.values.count { it.videoId.isNotBlank() } < 4) {
            putEntities(fetchViaPipedSearch(broadArtistQuery, officialChannelId))
            if (collectedEntities.values.count { it.videoId.isNotBlank() } < 2) {
                putEntities(fetchViaInvidiousSearch(broadArtistQuery, officialChannelId))
            }
        }

        val enrichedEntities = enrichMissingMetadata(collectedEntities.values.toList())

        val mappedSongs = enrichedEntities.map { entity ->
            val cat = runCatching { SongCategory.valueOf(entity.categoryName) }.getOrDefault(SongCategory.LATEST)
            val lowerUrl = entity.sourceUrl.lowercase()
            val isYouTube = entity.videoId.isNotBlank() ||
                lowerUrl.contains("youtube.com") ||
                lowerUrl.contains("youtu.be")
            val isOfficialIg = lowerUrl.contains("instagram.com/rahmariadh") ||
                entity.id.startsWith("ig_") ||
                (lowerUrl.isBlank() && entity.channelHandle.equals(RahmaCatalog.OFFICIAL_INSTAGRAM_HANDLE, ignoreCase = true))
            val isOfficialYt = isYouTube && entity.isOfficialChannel

            val realChannelName = when {
                isOfficialIg -> RahmaCatalog.OFFICIAL_INSTAGRAM_AR_NAME
                isOfficialYt -> RahmaCatalog.OFFICIAL_CHANNEL_AR_NAME
                entity.channelName.isNotBlank() -> entity.channelName
                entity.sourceUrl.isNotBlank() -> LinkValidator.detectSource(entity.sourceUrl, settings.customLinkDomains).sourceLabelArabic
                else -> "موقع خارجي"
            }
            val resolvedSourceLabel = if (entity.sourceUrl.isNotBlank()) {
                LinkValidator.detectSource(entity.sourceUrl, settings.customLinkDomains).sourceLabelArabic
            } else ""
            val cleanViews = entity.viewsCount.takeUnless {
                RahmaCatalog.isGenericPlaceholderStat(it, realChannelName, resolvedSourceLabel)
            }.orEmpty()
            val cleanDate = entity.publishedAt.takeUnless {
                RahmaCatalog.isGenericPlaceholderStat(it, realChannelName, resolvedSourceLabel)
            }.orEmpty()
            val cleanThumb = entity.thumbnailUrl.takeIf {
                it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
            } ?: if (isYouTube && entity.videoId.isNotBlank()) {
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
                composer = entity.channelName.ifBlank { if (openSearch) realChannelName else "رحمة رياض" },
                lyricist = when {
                    isOfficialIg -> "الحساب الرسمي @rahmariadh"
                    isOfficialYt -> "القناة الرسمية @RahmaRiad"
                    else -> realChannelName
                },
                isNewRelease = false,
                isVideoAvailable = true,
                youtubeVideoId = if (isYouTube) entity.videoId else "",
                thumbnailUrl = cleanThumb,
                channelAvatarUrl = cleanAvatar,
                sourcePlatform = realChannelName,
                publishDate = cleanDate,
                externalUrl = entity.sourceUrl,
                isShort = entity.isShort,
                isUserImported = false,
                channelHandle = if (isOfficialYt) OFFICIAL_HANDLE else entity.channelHandle
            )
        }

        RahmaCatalog.interleaveByPlatform(
            songs = mappedSongs,
            customDomains = settings.customLinkDomains,
            leadingOfficialLimit = 2
        )
    }

    private fun resolveChannelIdFromHandle(handleUrl: String): String? {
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
                    if (match != null) return match.groupValues[1]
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
        isOfficialBrowse: Boolean = true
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
                        put("clientVersion", "2.20240726.00.00")
                        put("hl", "ar")
                        put("gl", "IQ")
                    })
                })
            }.toString()

            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", BROWSER_UA)
                .header("Cookie", CONSENT_COOKIE)
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/@RahmaRiad")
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
                    ?: if (isOfficialBrowse) "Rahma Riad | رحمة رياض" else ""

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
                    defaultChannelHandle = if (isOfficialBrowse) OFFICIAL_HANDLE else "",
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

    private fun extractContinuationToken(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                if (node.has("continuationEndpoint")) {
                    val token = node.optJSONObject("continuationEndpoint")
                        ?.optJSONObject("continuationCommand")
                        ?.optString("token")
                        ?.takeIf { it.isNotBlank() }
                    if (token != null) return token
                }
                if (node.has("continuationCommand")) {
                    val token = node.optJSONObject("continuationCommand")
                        ?.optString("token")
                        ?.takeIf { it.isNotBlank() }
                    if (token != null) return token
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val found = extractContinuationToken(node.opt(key))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = extractContinuationToken(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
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
                    val channelTitle = json.optString("name").trim().ifBlank { "Rahma Riad | رحمة رياض" }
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

    private fun fetchViaInnerTubeSearch(
        query: String,
        isShortsQuery: Boolean,
        officialChannelId: String? = null
    ): List<CachedChannelMediaEntity> {
        val results = mutableListOf<CachedChannelMediaEntity>()
        try {
            val payload = JSONObject().apply {
                put("query", query)
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20240726.00.00")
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
                if (!response.isSuccessful) return results
                val jsonText = response.body?.string() ?: return results
                val root = JSONObject(jsonText)
                collectInnerTubeRenderers(root, results, isShortsQuery, officialChannelId)
            }
        } catch (e: Exception) {
            Log.w(TAG, "InnerTube search failed ($query): ${e.message}")
        }
        return results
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
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "videoRenderer" && key != "gridVideoRenderer" &&
                        key != "reelItemRenderer" && key != "shortsLockupViewModel"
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

    private fun extractLastThumbnailUrl(arr: JSONArray?): String? {
        if (arr == null || arr.length() == 0) return null
        val raw = arr.optJSONObject(arr.length() - 1)?.optString("url")?.trim().orEmpty()
        return when {
            raw.startsWith("https://", true) || raw.startsWith("http://", true) -> raw
            raw.startsWith("//") -> "https:$raw"
            else -> null
        }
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

        val lengthText = extractRunsOrSimpleText(renderer.optJSONObject("lengthText")).trim()
        val isShort = isShortsHint ||
            title.contains("#shorts", ignoreCase = true) ||
            isUnderOneMinute(lengthText)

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

        val isOfficialOwner = defaultIsOfficial ||
            (!officialChannelId.isNullOrBlank() && ownerBrowseId == officialChannelId) ||
            RahmaCatalog.isOfficialRahmaChannelName(rawOwnerText, extractedHandle)

        val finalChannelName = when {
            isOfficialOwner -> rawOwnerText.ifBlank { "Rahma Riad | رحمة رياض" }
            rawOwnerText.isNotBlank() -> rawOwnerText
            else -> "قناة موسيقية"
        }
        val finalHandle = if (isOfficialOwner) OFFICIAL_HANDLE else extractedHandle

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

        val descTag = "$title • $finalChannelName"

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
            durationText = lengthText,
            fetchedAt = System.currentTimeMillis()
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
            ?.takeIf { it.isNotBlank() } ?: "مقطع قصير • رحمة رياض"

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

        val resolvedChannel = defaultChannelName.ifBlank {
            if (defaultIsOfficial) RahmaCatalog.OFFICIAL_CHANNEL_AR_NAME else "يوتيوب شورتس"
        }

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
            channelHandle = if (defaultIsOfficial) OFFICIAL_HANDLE else defaultChannelHandle,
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
        val title = extractRunsOrSimpleText(renderer.optJSONObject("headline")).ifBlank { "مقطع قصير • رحمة رياض" }
        val views = extractRunsOrSimpleText(renderer.optJSONObject("viewCountText")).trim()
        val thumb = extractLastThumbnailUrl(
            renderer.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        ) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        val resolvedChannel = defaultChannelName.ifBlank {
            if (defaultIsOfficial) RahmaCatalog.OFFICIAL_CHANNEL_AR_NAME else "يوتيوب شورتس"
        }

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
            channelHandle = if (defaultIsOfficial) OFFICIAL_HANDLE else defaultChannelHandle,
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
                                .ifBlank { "Rahma Riad | رحمة رياض" }
                            val isOfficial = (!officialChannelId.isNullOrBlank() && entryAuthorUri.contains(officialChannelId)) ||
                                RahmaCatalog.isOfficialRahmaChannelName(rawChannel, OFFICIAL_HANDLE)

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
        val clean = LinkValidator.unwrapRedirectWrapperUrl(url)
        val match = Regex("""t\.me/(?:s/)?([A-Za-z0-9_]+)""", RegexOption.IGNORE_CASE).find(clean)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() } ?: "RahmaRiad"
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
                    val siteQuery = if (!query.isNullOrBlank()) "site:$domain $query" else "site:$domain رحمة رياض"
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
            .take(10)

        if (candidates.isEmpty()) return@coroutineScope items

        val updatedMap = HashMap<Int, CachedChannelMediaEntity>()
        withTimeoutOrNull(4_500L) {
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
}
