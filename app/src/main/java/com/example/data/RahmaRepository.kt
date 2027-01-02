package com.example.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.example.data.local.AppDao
import com.example.data.local.CachedChannelMediaEntity
import com.example.data.local.DownloadEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.FeaturedPreferenceEntity
import com.example.data.local.ImportedMediaEntity
import com.example.data.local.LocalFileEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.RecentPlayedEntity
import com.example.data.local.ReelCommentEntity
import com.example.data.local.ReelLikeEntity
import com.example.data.remote.ChannelFetchPage
import com.example.data.remote.LinkValidator
import com.example.data.remote.MediaStreamResolver
import com.example.data.remote.OfficialChannelFeedService
import com.example.model.AppNotification
import com.example.model.AppSettings
import com.example.model.AudioDownloadQuality
import com.example.model.DownloadProgressUpdate
import com.example.model.DownloadStorageLocation
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.PreferredQuality
import com.example.model.RahmaReel
import com.example.model.ReelComment
import com.example.model.Song
import com.example.model.SongCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class RahmaRepository(
    private val context: Context,
    private val dao: AppDao
) {
    private data class ProbedDownloadVideoMeta(
        val widthPx: Int,
        val heightPx: Int,
        val durationFormatted: String,
        val frameRateFps: Float = 0f
    )

    private val probedDownloadMetaCache = ConcurrentHashMap<String, ProbedDownloadVideoMeta>()
    private val probedDownloadMetaVersion = MutableStateFlow(0L)

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    // Real YouTube Channel & General Feed Media (Cached + Pagination)
    fun getCachedChannelMedia(): Flow<List<Song>> {
        return dao.getAllCachedChannelMedia().map { list ->
            list.mapNotNull { entity ->
                val cat = SongCategory.fromStoredName(entity.categoryName)
                if (cat == SongCategory.IMPORTED) return@mapNotNull null
                val lowerUrl = entity.sourceUrl.lowercase()
                val isYouTube = entity.videoId.isNotBlank() ||
                    lowerUrl.contains("youtube.com") ||
                    lowerUrl.contains("youtu.be")
                if (!isYouTube) return@mapNotNull null

                val isBasimYt = RahmaCatalog.isOfficialBasimChannelName(entity.channelName, entity.channelHandle)
                val isOfficialYt = !isBasimYt && (
                    RahmaCatalog.isOfficialRahmaChannelName(entity.channelName, entity.channelHandle) ||
                        (entity.isOfficialChannel && (entity.channelHandle.isBlank() || entity.channelHandle.equals(RahmaCatalog.OFFICIAL_CHANNEL_HANDLE, ignoreCase = true)))
                    )
                val realChannel = when {
                    isOfficialYt -> RahmaCatalog.OFFICIAL_CHANNEL_AR_NAME
                    entity.channelName.isNotBlank() -> entity.channelName
                    isBasimYt -> "باسم الكربلائي"
                    else -> "يوتيوب"
                }
                val realHandle = when {
                    isOfficialYt -> RahmaCatalog.OFFICIAL_CHANNEL_HANDLE
                    entity.channelHandle.isNotBlank() -> entity.channelHandle
                    isBasimYt -> "@bk"
                    else -> ""
                }
                val cleanViews = entity.viewsCount.takeUnless {
                    RahmaCatalog.isGenericPlaceholderStat(it, realChannel, "يوتيوب")
                }.orEmpty()
                val cleanDate = entity.publishedAt.takeUnless {
                    RahmaCatalog.isGenericPlaceholderStat(it, realChannel, "يوتيوب")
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
                    composer = entity.channelName.ifBlank { realChannel },
                    lyricist = if (isOfficialYt) "القناة الرسمية @RahmaRiad" else realChannel,
                    isNewRelease = false,
                    isVideoAvailable = true,
                    youtubeVideoId = entity.videoId,
                    thumbnailUrl = cleanThumb,
                    channelAvatarUrl = cleanAvatar,
                    sourcePlatform = realChannel,
                    publishDate = cleanDate,
                    externalUrl = entity.sourceUrl.ifBlank {
                        if (entity.videoId.isNotBlank()) "https://www.youtube.com/watch?v=${entity.videoId}" else ""
                    },
                    isShort = entity.isShort,
                    isUserImported = false,
                    channelHandle = realHandle
                )
            }
        }
    }

    suspend fun syncOfficialChannelFeed(settings: AppSettings = AppSettings()): List<CachedChannelMediaEntity> {
        return syncOfficialChannelPage(continuationToken = null, settings = settings).items
    }

    suspend fun syncOfficialChannelPage(
        continuationToken: String?,
        settings: AppSettings = AppSettings(),
        replaceCache: Boolean = false
    ): ChannelFetchPage {
        val page = OfficialChannelFeedService.fetchOfficialChannelMediaPage(continuationToken, settings)
        if (page.items.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                if (replaceCache && continuationToken.isNullOrBlank()) {
                    dao.clearCachedChannelMedia()
                }
                dao.insertCachedChannelMedia(page.items)
            }
        }
        return page
    }

    suspend fun insertSubscribedChannelNotificationIfNew(
        videoId: String,
        songId: String,
        channelId: String,
        channelTitle: String,
        videoTitle: String,
        publishedAtRaw: String,
        publishedEpochMs: Long?,
        thumbnailUrl: String?,
        linkedUrl: String,
        isUpcomingPremiere: Boolean = false,
        premiereStartTimeMs: Long = 0L
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanVideoId = videoId.trim().ifBlank { songId.trim() }
        if (cleanVideoId.isBlank()) return@withContext false
        val notifId = "sub_notif_$cleanVideoId"
        if (SettingsManager.isNotificationIdRead(context, notifId)) {
            return@withContext false
        }
        val premierePending = isUpcomingPremiere &&
            (premiereStartTimeMs <= 0L || premiereStartTimeMs > System.currentTimeMillis())
        val accurateAgo = if (premierePending) {
            com.example.data.remote.PremiereMetadataParser.formatCountdownSummaryArabic(premiereStartTimeMs)
        } else {
            formatAccuratePublishedAgoArabic(publishedAtRaw, publishedEpochMs)
        }
        val formattedTitle = if (premierePending) {
            "🎬 عرض أول • $channelTitle: $videoTitle"
        } else {
            "$channelTitle: $videoTitle"
        }
        val messageText = when {
            premierePending && premiereStartTimeMs > 0L -> {
                val scheduleText = com.example.data.remote.PremiereMetadataParser.formatScheduledDateTimeArabic(premiereStartTimeMs)
                "عرض أول مجدول بواسطة $channelTitle • $accurateAgo ($scheduleText)"
            }
            premierePending -> "عرض أول قادم بواسطة $channelTitle • سيتم العرض بعد العد التنازلي"
            accurateAgo.isNotBlank() -> "تم النشر بواسطة $channelTitle • $accurateAgo"
            else -> "تم تحميل محتوى جديد بواسطة $channelTitle"
        }
        val existing = dao.getNotificationById(notifId)
        if (existing != null) {
            // Update timestamp/countdown text dynamically if still unread
            if (!existing.isRead && (existing.timestamp != accurateAgo || existing.message != messageText)) {
                dao.insertNotification(
                    existing.copy(
                        title = formattedTitle,
                        message = messageText,
                        timestamp = accurateAgo.ifBlank { existing.timestamp }
                    )
                )
            }
            return@withContext false
        }
        dao.insertNotification(
            NotificationEntity(
                id = notifId,
                songId = songId.ifBlank { "yt_$cleanVideoId" },
                title = formattedTitle,
                message = messageText,
                timestamp = accurateAgo.ifBlank { publishedAtRaw.trim() },
                isRead = false,
                isNewRelease = true,
                thumbnailUrl = thumbnailUrl,
                linkedUrl = linkedUrl
            )
        )
        true
    }

    companion object {
        fun parseIsoOrDateEpochMs(raw: String): Long? {
            val clean = raw.trim()
            if (clean.isBlank()) return null
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ssZ",
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd"
            )
            for (pattern in patterns) {
                val parsed = runCatching {
                    val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.US).apply {
                        timeZone = java.util.TimeZone.getTimeZone("UTC")
                        isLenient = false
                    }
                    sdf.parse(clean)?.time
                }.getOrNull()
                if (parsed != null && parsed > 0L) return parsed
            }
            return null
        }

        fun formatAccuratePublishedAgoArabic(
            rawPublishedAt: String,
            publishedEpochMs: Long? = null,
            nowMs: Long = System.currentTimeMillis()
        ): String {
            val epoch = publishedEpochMs?.takeIf { it > 0L } ?: parseIsoOrDateEpochMs(rawPublishedAt)
            if (epoch != null && epoch > 0L) {
                val diffMs = (nowMs - epoch).coerceAtLeast(0L)
                val minutes = diffMs / 60_000L
                val hours = diffMs / 3_600_000L
                val days = diffMs / 86_400_000L
                val weeks = days / 7L
                val months = days / 30L
                val years = days / 365L
                return when {
                    minutes < 1L -> "قبل لحظات"
                    minutes == 1L -> "قبل دقيقة واحدة"
                    minutes == 2L -> "قبل دقيقتين"
                    minutes in 3L..10L -> "قبل $minutes دقائق"
                    minutes < 60L -> "قبل $minutes دقيقة"
                    hours == 1L -> "قبل ساعة واحدة"
                    hours == 2L -> "قبل ساعتين"
                    hours in 3L..10L -> "قبل $hours ساعات"
                    hours < 24L -> "قبل $hours ساعة"
                    days == 1L -> "قبل يوم واحد"
                    days == 2L -> "قبل يومين"
                    days in 3L..10L -> "قبل $days أيام"
                    days < 14L -> "قبل $days يوماً"
                    weeks == 1L -> "قبل أسبوع واحد"
                    weeks == 2L -> "قبل أسبوعين"
                    weeks in 3L..4L -> "قبل $weeks أسابيع"
                    months == 1L -> "قبل شهر واحد"
                    months == 2L -> "قبل شهرين"
                    months in 3L..10L -> "قبل $months أشهر"
                    months < 12L -> "قبل $months شهراً"
                    years == 1L -> "قبل سنة واحدة"
                    years == 2L -> "قبل سنتين"
                    else -> "قبل $years سنوات"
                }
            }
            val clean = rawPublishedAt.trim()
            if (clean.isBlank()) return ""
            // Convert authentic YouTube English relative strings into accurate Arabic "قبل ..." phrasing
            val lower = clean.lowercase(java.util.Locale.US)
            val num = Regex("""\d+""").find(lower)?.value?.toLongOrNull()
            return when {
                clean.startsWith("قبل ") -> clean
                clean.startsWith("منذ ") -> "قبل " + clean.removePrefix("منذ ").trim()
                num != null && lower.contains("minute") -> when (num) {
                    1L -> "قبل دقيقة واحدة"
                    2L -> "قبل دقيقتين"
                    in 3L..10L -> "قبل $num دقائق"
                    else -> "قبل $num دقيقة"
                }
                num != null && lower.contains("hour") -> when (num) {
                    1L -> "قبل ساعة واحدة"
                    2L -> "قبل ساعتين"
                    in 3L..10L -> "قبل $num ساعات"
                    else -> "قبل $num ساعة"
                }
                num != null && lower.contains("day") -> when (num) {
                    1L -> "قبل يوم واحد"
                    2L -> "قبل يومين"
                    in 3L..10L -> "قبل $num أيام"
                    else -> "قبل $num يوماً"
                }
                num != null && lower.contains("week") -> when (num) {
                    1L -> "قبل أسبوع واحد"
                    2L -> "قبل أسبوعين"
                    else -> "قبل $num أسابيع"
                }
                num != null && lower.contains("month") -> when (num) {
                    1L -> "قبل شهر واحد"
                    2L -> "قبل شهرين"
                    in 3L..10L -> "قبل $num أشهر"
                    else -> "قبل $num شهراً"
                }
                num != null && lower.contains("year") -> when (num) {
                    1L -> "قبل سنة واحدة"
                    2L -> "قبل سنتين"
                    else -> "قبل $num سنوات"
                }
                else -> clean
            }
        }
    }

    suspend fun upsertChannelMedia(items: List<CachedChannelMediaEntity>) = withContext(Dispatchers.IO) {
        if (items.isNotEmpty()) {
            dao.insertCachedChannelMedia(items)
        }
    }

    suspend fun smartSearchOnline(
        query: String,
        settings: AppSettings = AppSettings()
    ): List<Song> {
        return OfficialChannelFeedService.smartSearchRahmaRiad(query, settings)
    }

    suspend fun fetchYouTubeAutocompleteSuggestions(
        query: String,
        basimMode: Boolean = false
    ): List<String> = OfficialChannelFeedService.fetchYouTubeAutocompleteSuggestions(query, basimMode)

    suspend fun fetchYouTubeTrendingSearches(
        basimMode: Boolean = false,
        rahmaMode: Boolean = false
    ): List<String> = OfficialChannelFeedService.fetchYouTubeTrendingSearches(basimMode, rahmaMode)

    suspend fun searchYouTubeTypedPage(
        query: String,
        targetType: com.example.model.YouTubeSearchTargetType,
        sortMode: com.example.model.SearchResultSortMode,
        continuationToken: String? = null,
        settings: AppSettings = AppSettings()
    ): com.example.data.remote.YouTubeTypedSearchPage = OfficialChannelFeedService.searchYouTubeTypedPage(
        query = query,
        targetType = targetType,
        sortMode = sortMode,
        continuationToken = continuationToken,
        settings = settings
    )

    suspend fun fetchEndlessCategoryOrSearchPage(
        query: String,
        category: SongCategory,
        pageIndex: Int,
        settings: AppSettings = AppSettings()
    ): List<Song> {
        val songs = OfficialChannelFeedService.fetchEndlessCategoryOrSearchPage(
            query = query,
            category = category,
            pageIndex = pageIndex,
            settings = settings
        )
        if (songs.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                dao.insertCachedChannelMedia(songs.map { OfficialChannelFeedService.songToCachedChannelEntity(it) })
            }
        }
        return songs
    }

    suspend fun fetchEndlessShortsPage(
        pageIndex: Int,
        settings: AppSettings = AppSettings()
    ): List<CachedChannelMediaEntity> {
        val items = OfficialChannelFeedService.fetchEndlessShortsPage(pageIndex, settings)
        if (items.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                dao.insertCachedChannelMedia(items)
            }
        }
        return items
    }

    // Real User-Imported Media & Reels
    fun getImportedSongs(): Flow<List<Song>> {
        return dao.getAllImportedMedia().map { list ->
            list.map { entity ->
                val resolvedChannel = entity.channelName.ifBlank { entity.platform }
                val resolvedCat = SongCategory.fromStoredName(entity.categoryName)
                Song(
                    id = entity.id,
                    title = entity.title,
                    arabicTitle = entity.title,
                    category = if (entity.isShort) SongCategory.REELS else resolvedCat,
                    durationSeconds = 0,
                    durationFormatted = if (entity.isShort) "ريلز" else "فيديو",
                    viewsCount = "",
                    releaseYear = "",
                    description = entity.description.ifBlank { "فيديو مستورد: ${entity.sourceUrl}" },
                    lyrics = entity.description.ifBlank { "المصدر: ${entity.sourceUrl}" },
                    composer = resolvedChannel,
                    lyricist = if (entity.channelHandle.isNotBlank()) entity.channelHandle else entity.platform,
                    isNewRelease = true,
                    isVideoAvailable = entity.mediaType != "AUDIO" && entity.mediaType != "IMAGE",
                    youtubeVideoId = entity.videoId,
                    thumbnailUrl = entity.thumbnailUrl?.takeIf { it.startsWith("http", ignoreCase = true) },
                    sourcePlatform = resolvedChannel,
                    externalUrl = entity.sourceUrl,
                    isShort = entity.isShort,
                    isUserImported = true,
                    channelHandle = entity.channelHandle,
                    mediaType = entity.mediaType
                )
            }
        }
    }

    fun getImportedReels(): Flow<List<RahmaReel>> {
        return dao.getAllImportedMedia().map { list ->
            list.map { entity ->
                RahmaReel(
                    id = entity.id,
                    title = entity.title,
                    caption = entity.description.ifBlank { "مقطع مستورد من ${entity.platform}" },
                    sourceUrl = entity.sourceUrl,
                    youtubeVideoId = entity.videoId,
                    thumbnailUrl = entity.thumbnailUrl,
                    platformLabel = entity.channelName.ifBlank { entity.platform },
                    songTitle = entity.title,
                    dateText = entity.platform,
                    isUserImported = true,
                    tags = listOf(entity.platform),
                    channelHandle = entity.channelHandle
                )
            }
        }
    }

    suspend fun saveImportedMedia(item: ImportedMediaEntity) = withContext(Dispatchers.IO) {
        dao.insertImportedMedia(item)
    }

    suspend fun deleteImportedMedia(id: String) = withContext(Dispatchers.IO) {
        dao.deleteImportedMedia(id)
    }

    // Real Reel Comments
    fun getCommentsForReel(reelId: String): Flow<List<ReelComment>> {
        return dao.getCommentsForReel(reelId).map { list ->
            list.map { entity ->
                ReelComment(
                    id = entity.id,
                    reelId = entity.reelId,
                    authorName = entity.authorName,
                    text = entity.text,
                    timeAgo = "الآن"
                )
            }
        }
    }

    suspend fun addReelComment(reelId: String, authorName: String, text: String) = withContext(Dispatchers.IO) {
        dao.insertReelComment(
            ReelCommentEntity(
                id = "cmt_${UUID.randomUUID().toString().take(8)}",
                reelId = reelId,
                authorName = authorName,
                text = text
            )
        )
    }

    fun getLikedReelIds(): Flow<Set<String>> {
        return dao.getAllReelLikes().map { list -> list.map { it.reelId }.toSet() }
    }

    suspend fun toggleReelLike(reelId: String, isCurrentlyLiked: Boolean) = withContext(Dispatchers.IO) {
        if (isCurrentlyLiked) {
            dao.removeReelLike(reelId)
        } else {
            dao.insertReelLike(ReelLikeEntity(reelId = reelId))
        }
    }

    // Featured Song Preferences
    fun getFeaturedPreferences(): Flow<Map<String, Boolean>> {
        return dao.getAllFeaturedPreferences().map { list ->
            list.associate { it.songId to it.isFeatured }
        }
    }

    suspend fun setFeaturedPreference(songId: String, isFeatured: Boolean) {
        withContext(Dispatchers.IO) {
            dao.upsertFeaturedPreference(
                FeaturedPreferenceEntity(
                    songId = songId,
                    isFeatured = isFeatured,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    // Favorites (with rich snapshot metadata so items from search/offline/shorts always display)
    fun getFavoriteEntities(): Flow<List<FavoriteEntity>> = dao.getAllFavorites()

    fun getFavoriteSongIds(): Flow<Set<String>> {
        return dao.getAllFavorites().map { list ->
            list.map { it.songId }.toSet()
        }
    }

    suspend fun toggleFavorite(songId: String, isCurrentlyFavorite: Boolean) {
        withContext(Dispatchers.IO) {
            if (isCurrentlyFavorite) {
                dao.removeFavorite(songId)
            } else {
                dao.addFavorite(FavoriteEntity(songId = songId))
            }
        }
    }

    suspend fun toggleFavorite(song: Song, isCurrentlyFavorite: Boolean) {
        withContext(Dispatchers.IO) {
            if (isCurrentlyFavorite) {
                dao.removeFavorite(song.id)
            } else {
                dao.addFavorite(
                    FavoriteEntity(
                        songId = song.id,
                        addedAt = System.currentTimeMillis(),
                        titleSnapshot = song.arabicTitle.ifBlank { song.title },
                        thumbnailUrl = RahmaCatalog.resolvedThumbnailUrl(song).orEmpty(),
                        youtubeVideoId = song.youtubeVideoId,
                        externalUrl = song.externalUrl.orEmpty(),
                        durationFormatted = song.durationFormatted,
                        viewsCount = song.viewsCount,
                        channelName = RahmaCatalog.displayChannelName(song),
                        channelHandle = song.channelHandle,
                        isShort = song.isShort,
                        mediaType = song.mediaType
                    )
                )
            }
        }
    }

    suspend fun upsertFavoriteFromCloud(songId: String, title: String) {
        withContext(Dispatchers.IO) {
            val ytId = if (songId.startsWith("yt_", true)) songId.removePrefix("yt_") else ""
            dao.addFavorite(
                FavoriteEntity(
                    songId = songId,
                    addedAt = System.currentTimeMillis(),
                    titleSnapshot = title,
                    thumbnailUrl = if (ytId.isNotBlank()) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else "",
                    youtubeVideoId = ytId,
                    externalUrl = if (ytId.isNotBlank()) "https://www.youtube.com/watch?v=$ytId" else ""
                )
            )
        }
    }

    suspend fun upsertFavoritesFromCloudBatch(items: List<Pair<String, String>>) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        val entities = items.mapIndexed { idx, (songId, title) ->
            val ytId = if (songId.startsWith("yt_", true)) songId.removePrefix("yt_") else ""
            FavoriteEntity(
                songId = songId,
                addedAt = now - idx,
                titleSnapshot = title,
                thumbnailUrl = if (ytId.isNotBlank()) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else "",
                youtubeVideoId = ytId,
                externalUrl = if (ytId.isNotBlank()) "https://www.youtube.com/watch?v=$ytId" else ""
            )
        }
        dao.addFavorites(entities)
    }

    suspend fun upsertFavoriteFromYouTube(song: Song) = withContext(Dispatchers.IO) {
        dao.addFavorite(
            FavoriteEntity(
                songId = song.id,
                addedAt = System.currentTimeMillis(),
                titleSnapshot = song.arabicTitle.ifBlank { song.title },
                thumbnailUrl = RahmaCatalog.resolvedThumbnailUrl(song).orEmpty(),
                youtubeVideoId = song.youtubeVideoId,
                externalUrl = song.externalUrl.orEmpty(),
                durationFormatted = song.durationFormatted,
                viewsCount = song.viewsCount,
                channelName = RahmaCatalog.displayChannelName(song),
                channelHandle = song.channelHandle,
                isShort = song.isShort,
                mediaType = song.mediaType
            )
        )
    }

    suspend fun syncYouTubeAccountBundleBatch(
        watchHistorySongs: List<Song>,
        likedSongs: List<Song>,
        playlists: List<com.example.data.remote.YouTubePlaylistRemote>,
        playlistVideoMap: Map<String, List<Song>>,
        dislikedIds: Set<String>
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()

        // 1. Batch-insert new watch history items (single query + single insert)
        if (watchHistorySongs.isNotEmpty()) {
            val existingRecents = runCatching { dao.getRecentPlayedOnce() }.getOrDefault(emptyList())
            val seenIds = HashSet<String>(existingRecents.size * 2)
            existingRecents.forEach { rec ->
                seenIds.add(rec.songId)
                if (rec.youtubeVideoId.isNotBlank()) seenIds.add(rec.youtubeVideoId.lowercase())
            }
            val newRecents = ArrayList<RecentPlayedEntity>()
            watchHistorySongs.forEachIndexed { idx, song ->
                val ytLower = song.youtubeVideoId.trim().lowercase()
                if (song.id !in seenIds && (ytLower.isBlank() || ytLower !in seenIds)) {
                    seenIds.add(song.id)
                    if (ytLower.isNotBlank()) seenIds.add(ytLower)
                    newRecents.add(
                        RecentPlayedEntity(
                            songId = song.id,
                            playedAt = now - (idx * 60_000L) - 10_000L,
                            titleSnapshot = song.arabicTitle.ifBlank { song.title },
                            thumbnailUrl = RahmaCatalog.resolvedThumbnailUrl(song).orEmpty(),
                            youtubeVideoId = song.youtubeVideoId,
                            externalUrl = song.externalUrl.orEmpty(),
                            durationFormatted = song.durationFormatted,
                            viewsCount = song.viewsCount,
                            channelName = RahmaCatalog.displayChannelName(song),
                            channelHandle = song.channelHandle,
                            isShort = song.isShort,
                            mediaType = song.mediaType
                        )
                    )
                }
            }
            if (newRecents.isNotEmpty()) {
                dao.recordPlayedSongs(newRecents)
            }
        }

        // 2. Batch-insert new liked videos into favorites (single query + single insert)
        if (likedSongs.isNotEmpty()) {
            val existingFavIds = runCatching { dao.getAllFavoritesOnce().mapTo(HashSet()) { it.songId } }
                .getOrDefault(HashSet())
            val newFavs = ArrayList<FavoriteEntity>()
            likedSongs.forEachIndexed { idx, song ->
                if (song.id !in existingFavIds &&
                    song.id !in dislikedIds &&
                    (song.youtubeVideoId.isBlank() || song.youtubeVideoId !in dislikedIds)
                ) {
                    existingFavIds.add(song.id)
                    newFavs.add(
                        FavoriteEntity(
                            songId = song.id,
                            addedAt = now - idx,
                            titleSnapshot = song.arabicTitle.ifBlank { song.title },
                            thumbnailUrl = RahmaCatalog.resolvedThumbnailUrl(song).orEmpty(),
                            youtubeVideoId = song.youtubeVideoId,
                            externalUrl = song.externalUrl.orEmpty(),
                            durationFormatted = song.durationFormatted,
                            viewsCount = song.viewsCount,
                            channelName = RahmaCatalog.displayChannelName(song),
                            channelHandle = song.channelHandle,
                            isShort = song.isShort,
                            mediaType = song.mediaType
                        )
                    )
                }
            }
            if (newFavs.isNotEmpty()) {
                dao.addFavorites(newFavs)
            }
        }

        // 3. Batch-insert playlists and playlist items
        if (playlists.isNotEmpty()) {
            val playlistEntities = playlists.mapIndexed { idx, ytPl ->
                PlaylistEntity(
                    id = "yt_pl_${ytPl.id}",
                    name = ytPl.title,
                    description = ytPl.description.ifBlank { "قائمة تشغيل من حسابك على يوتيوب" },
                    createdAt = now - idx
                )
            }
            dao.insertPlaylists(playlistEntities)

            val allPlaylistItems = ArrayList<PlaylistItemEntity>()
            playlists.forEach { ytPl ->
                val localPlId = "yt_pl_${ytPl.id}"
                playlistVideoMap[ytPl.id]?.forEachIndexed { itemIdx, plSong ->
                    allPlaylistItems.add(
                        PlaylistItemEntity(
                            playlistId = localPlId,
                            songId = plSong.id,
                            addedAt = now - itemIdx
                        )
                    )
                }
            }
            if (allPlaylistItems.isNotEmpty()) {
                dao.addSongsToPlaylists(allPlaylistItems)
            }
        }
    }

    // Real Stream Download Engine (Matched Headers + Quality + Audio/Video Separation + Device MediaStore Export)
    fun getAllDownloads(): Flow<List<DownloadedMedia>> {
        return combine(
            dao.getAllDownloads(),
            probedDownloadMetaVersion
        ) { list, _ ->
            list.filter { entity ->
                DownloadFolderManager.isDownloadVideoAllowedInDownloads(
                    context = context,
                    downloadType = entity.downloadType,
                    status = entity.status,
                    localFilePath = entity.localFilePath,
                    folderName = entity.folderName
                )
            }.map { entity ->
                val isAudio = entity.downloadType == "AUDIO_ONLY"
                var resolvedWidth = entity.widthPx
                var resolvedHeight = entity.heightPx
                var resolvedFps = entity.frameRateFps
                var resolvedDuration = entity.durationFormatted

                if (!isAudio) {
                    val pathKey = entity.localFilePath.trim()
                    val playableKey = DownloadFolderManager.toPlayableUriString(pathKey)
                    val probed = probedDownloadMetaCache["id:${entity.downloadId}"]
                        ?: probedDownloadMetaCache[pathKey]
                        ?: probedDownloadMetaCache[playableKey]
                    if (probed != null) {
                        if (probed.widthPx > 0 && probed.heightPx > 0) {
                            resolvedWidth = probed.widthPx
                            resolvedHeight = probed.heightPx
                        }
                        if (probed.frameRateFps > 0f) {
                            resolvedFps = probed.frameRateFps
                        }
                        if (!com.example.data.local.LocalMediaScanner.isValidDurationLabel(resolvedDuration) &&
                            com.example.data.local.LocalMediaScanner.isValidDurationLabel(probed.durationFormatted)
                        ) {
                            resolvedDuration = probed.durationFormatted
                        }
                    }
                }

                DownloadedMedia(
                    id = entity.downloadId,
                    songId = entity.songId,
                    title = entity.title,
                    downloadType = if (isAudio) DownloadType.AUDIO_ONLY else DownloadType.FULL_VIDEO,
                    fileSizeFormatted = entity.fileSizeFormatted,
                    downloadedAt = entity.downloadedAt,
                    durationFormatted = resolvedDuration,
                    localFilePath = entity.localFilePath,
                    status = com.example.model.DownloadStatus.fromStored(entity.status),
                    progressPercent = entity.progressPercent,
                    downloadedBytes = entity.downloadedBytes,
                    totalBytes = entity.totalBytes,
                    sourceUrl = entity.sourceUrl,
                    youtubeVideoId = entity.youtubeVideoId,
                    thumbnailUrl = entity.thumbnailUrl,
                    thumbnailLocalPath = entity.thumbnailLocalPath,
                    downloadQuality = entity.downloadQuality,
                    errorMessage = entity.errorMessage,
                    isShort = entity.isShort,
                    channelName = entity.channelName,
                    folderName = entity.folderName,
                    widthPx = resolvedWidth,
                    heightPx = resolvedHeight,
                    frameRateFps = resolvedFps
                )
            }
        }
    }

    /**
     * Inspects completed downloaded video files whose dimensions are not yet cached, off the main thread,
     * so portrait / vertically cropped clips are automatically surfaced in the Library Reels section.
     */
    suspend fun probeMissingDownloadVideoDimensions(downloads: List<DownloadedMedia>) = withContext(Dispatchers.IO) {
        val pending = downloads.filter { dl ->
            !dl.isCloudOnly &&
                dl.downloadType == DownloadType.FULL_VIDEO &&
                dl.status == com.example.model.DownloadStatus.COMPLETED &&
                (dl.widthPx <= 0 || dl.heightPx <= 0 || dl.frameRateFps <= 0f || !com.example.data.local.LocalMediaScanner.isValidDurationLabel(dl.durationFormatted)) &&
                dl.localFilePath.isNotBlank() &&
                !probedDownloadMetaCache.containsKey("id:${dl.id}") &&
                !probedDownloadMetaCache.containsKey(dl.localFilePath.trim())
        }
        if (pending.isEmpty()) return@withContext

        val videoLocalsWithDims = runCatching { dao.getAllLocalFilesOnce() }
            .getOrDefault(emptyList())
            .filter { lf ->
                lf.widthPx > 0 && lf.heightPx > 0 &&
                    !lf.mediaType.equals("AUDIO", ignoreCase = true) &&
                    !lf.mediaType.equals("IMAGE", ignoreCase = true)
            }
        val byDlLocalId = HashMap<String, LocalFileEntity>(videoLocalsWithDims.size)
        val byNormalizedPath = HashMap<String, MutableList<LocalFileEntity>>(videoLocalsWithDims.size * 2)
        for (lf in videoLocalsWithDims) {
            if (lf.id.startsWith("dl_local_")) {
                byDlLocalId[lf.id.removePrefix("dl_local_")] = lf
            }
            val uriKey = lf.uriString.trim()
            if (uriKey.isNotBlank()) {
                byNormalizedPath.getOrPut(uriKey) { mutableListOf() }.add(lf)
                val withoutFileScheme = uriKey.removePrefix("file://")
                if (withoutFileScheme != uriKey) {
                    byNormalizedPath.getOrPut(withoutFileScheme) { mutableListOf() }.add(lf)
                }
            }
            val folderPathKey = lf.folderPath.trim()
            if (folderPathKey.isNotBlank()) {
                byNormalizedPath.getOrPut(folderPathKey) { mutableListOf() }.add(lf)
            }
        }

        var discoveredAnyPositive = false
        val updatesToPersist = mutableListOf<DownloadEntity>()
        var existingById: Map<String, DownloadEntity>? = null

        for (dl in pending) {
            val rawPath = dl.localFilePath.trim()
            val playableUri = DownloadFolderManager.toPlayableUriString(rawPath)
            val directLocal = byDlLocalId[dl.id]
            val pathMatchedLocal = if (directLocal == null) {
                val candidates = (byNormalizedPath[rawPath].orEmpty() + byNormalizedPath[playableUri].orEmpty())
                    .distinctBy { it.id }
                if (candidates.isNotEmpty()) {
                    val dlDurSec = DownloadFolderManager.parseDurationToSeconds(dl.durationFormatted)
                    val dlNormTitle = DownloadFolderManager.normalizeTitleForMatch(dl.title)
                    candidates.firstOrNull { lf ->
                        val lfDurSec = (lf.durationMs / 1000L).toInt().coerceAtLeast(0).takeIf { it > 0 }
                            ?: DownloadFolderManager.parseDurationToSeconds(lf.durationFormatted)
                        val durCompatible = dlDurSec <= 0 || lfDurSec <= 0 ||
                            kotlin.math.abs(dlDurSec - lfDurSec) <= 5
                        val titleCompatible = dlNormTitle.isBlank() ||
                            DownloadFolderManager.normalizeTitleForMatch(lf.displayName) == dlNormTitle
                        durCompatible && titleCompatible
                    }
                } else null
            } else null

            val localMatch = directLocal ?: pathMatchedLocal
            val w: Int
            val h: Int
            val fps: Float
            val durFormatted: String
            if (localMatch != null && localMatch.widthPx > 0 && localMatch.heightPx > 0 && localMatch.frameRateFps > 0f) {
                w = localMatch.widthPx
                h = localMatch.heightPx
                fps = localMatch.frameRateFps
                durFormatted = localMatch.durationFormatted.ifBlank {
                    if (localMatch.durationMs > 0L) com.example.data.local.LocalMediaScanner.formatDuration(localMatch.durationMs) else ""
                }
            } else if (playableUri.isNotBlank()) {
                val meta = runCatching {
                    com.example.data.local.LocalMediaScanner.extractEmbeddedMetadata(context, playableUri)
                }.getOrNull()
                w = meta?.widthPx?.takeIf { it > 0 } ?: localMatch?.widthPx ?: 0
                h = meta?.heightPx?.takeIf { it > 0 } ?: localMatch?.heightPx ?: 0
                fps = meta?.frameRateFps?.takeIf { it > 0f } ?: localMatch?.frameRateFps ?: 0f
                durFormatted = if (meta != null && meta.durationMs > 0L) {
                    com.example.data.local.LocalMediaScanner.formatDuration(meta.durationMs)
                } else {
                    localMatch?.durationFormatted.orEmpty()
                }
            } else {
                w = localMatch?.widthPx ?: 0
                h = localMatch?.heightPx ?: 0
                fps = localMatch?.frameRateFps ?: 0f
                durFormatted = localMatch?.durationFormatted.orEmpty()
            }

            val cached = ProbedDownloadVideoMeta(w, h, durFormatted, fps)
            probedDownloadMetaCache["id:${dl.id}"] = cached
            val hasValidProbedDuration = com.example.data.local.LocalMediaScanner.isValidDurationLabel(durFormatted)
            if ((w > 0 && h > 0) || fps > 0f || hasValidProbedDuration) {
                probedDownloadMetaCache[rawPath] = cached
                if (playableUri.isNotBlank() && playableUri != rawPath) {
                    probedDownloadMetaCache[playableUri] = cached
                }
                discoveredAnyPositive = true
                val map = existingById ?: runCatching {
                    dao.getAllDownloadsOnce().associateBy { it.downloadId }
                }.getOrDefault(emptyMap()).also { existingById = it }
                val existing = map[dl.id]
                if (existing != null) {
                    val nextDuration = if (com.example.data.local.LocalMediaScanner.isValidDurationLabel(existing.durationFormatted)) {
                        existing.durationFormatted
                    } else if (hasValidProbedDuration) {
                        durFormatted
                    } else {
                        existing.durationFormatted
                    }
                    val nextW = w.takeIf { it > 0 } ?: existing.widthPx
                    val nextH = h.takeIf { it > 0 } ?: existing.heightPx
                    val nextFps = fps.takeIf { it > 0f } ?: existing.frameRateFps
                    val probedDurSec = DownloadFolderManager.parseDurationToSeconds(nextDuration)
                    val isShortOrPortrait = existing.isShort ||
                        (nextW > 0 && nextH > nextW) ||
                        (probedDurSec in 1..60) ||
                        existing.sourceUrl.contains("/shorts/", ignoreCase = true) ||
                        existing.sourceUrl.contains("/reel/", ignoreCase = true) ||
                        existing.sourceUrl.contains("/reels/", ignoreCase = true)
                    if (existing.isShort != isShortOrPortrait ||
                        nextDuration != existing.durationFormatted ||
                        nextW != existing.widthPx ||
                        nextH != existing.heightPx ||
                        nextFps != existing.frameRateFps
                    ) {
                        updatesToPersist.add(
                            existing.copy(
                                isShort = isShortOrPortrait,
                                durationFormatted = nextDuration,
                                widthPx = nextW,
                                heightPx = nextH,
                                frameRateFps = nextFps
                            )
                        )
                    }
                }
            }
        }

        if (updatesToPersist.isNotEmpty()) {
            runCatching { dao.saveDownloads(updatesToPersist) }
        }
        if (discoveredAnyPositive) {
            probedDownloadMetaVersion.value = probedDownloadMetaVersion.value + 1L
        }
    }

    suspend fun deleteDownload(downloadId: String, localFilePath: String) {
        withContext(Dispatchers.IO) {
            DownloadFolderManager.deleteMediaAtPath(context, localFilePath)
            dao.deleteDownload(downloadId)
        }
    }

    suspend fun clearAllDownloads() {
        withContext(Dispatchers.IO) {
            runCatching {
                dao.getAllDownloadsOnce().forEach { dl ->
                    // Never delete pre-existing user files discovered from a custom folder during bulk clear
                    if (!DownloadFolderManager.isCustomFolderSyncedDownloadId(dl.downloadId)) {
                        DownloadFolderManager.deleteMediaAtPath(context, dl.localFilePath)
                    }
                }
            }
            val videoDir = File(context.filesDir, "Video")
            if (videoDir.exists()) {
                videoDir.deleteRecursively()
            }
            videoDir.mkdirs()
            val audioDir = File(context.filesDir, "Audio")
            if (audioDir.exists()) {
                audioDir.deleteRecursively()
            }
            audioDir.mkdirs()
            dao.clearAllDownloads()
        }
    }

    /**
     * Scans the user-selected custom download folder and syncs all video files found inside it
     * into the Library Downloads section (deduplicated against existing app downloads and removing
     * stale entries if files were deleted or the folder was changed).
     */
    suspend fun syncCustomDownloadFolderVideos(treeUriString: String): Int = withContext(Dispatchers.IO) {
        val cleanTree = treeUriString.trim()
        val existingDownloads = dao.getAllDownloadsOnce()
        val existingSyncedRows = existingDownloads.filter {
            DownloadFolderManager.isCustomFolderSyncedDownloadId(it.downloadId)
        }

        if (cleanTree.isBlank()) {
            existingSyncedRows.forEach { stale ->
                dao.deleteDownload(stale.downloadId)
            }
            return@withContext 0
        }

        val scannedVideos = DownloadFolderManager.scanVideosInCustomDownloadFolder(
            context = context,
            treeUriString = cleanTree
        )

        val candidatePool = DownloadedVideoRecognizer.buildLocalCandidatePool(dao)

        val existingNativePaths = existingDownloads
            .filterNot { DownloadFolderManager.isCustomFolderSyncedDownloadId(it.downloadId) }
            .flatMap { dl ->
                listOfNotNull(
                    dl.localFilePath.trim().takeIf { it.isNotBlank() },
                    DownloadFolderManager.toPlayableUriString(dl.localFilePath).takeIf { it.isNotBlank() }
                )
            }
            .toSet()

        val existingSyncedById = existingSyncedRows.associateBy { it.downloadId }
        val activeSyncedIds = HashSet<String>(scannedVideos.size)
        val entitiesToSave = ArrayList<DownloadEntity>(scannedVideos.size)
        var visibleCount = 0

        for (entry in scannedVideos) {
            val normalizedUri = DownloadFolderManager.toPlayableUriString(entry.documentUri)
            // Avoid duplicating files already tracked as native in-app downloads
            if (entry.documentUri in existingNativePaths || normalizedUri in existingNativePaths) {
                visibleCount++
                continue
            }

            val downloadId = DownloadFolderManager.buildStableFolderDownloadId(entry.documentUri)
            activeSyncedIds.add(downloadId)
            val prev = existingSyncedById[downloadId]

            // Extract embedded metadata (real duration + embedded channel/artist) when not yet cached
            val needsMetaExtraction = prev == null ||
                prev.durationFormatted.isBlank() ||
                DownloadedVideoRecognizer.isGenericChannelLabel(prev.channelName)
            val embeddedMeta = if (needsMetaExtraction) {
                runCatching {
                    com.example.data.local.LocalMediaScanner.extractEmbeddedMetadata(context, entry.documentUri)
                }.getOrNull()
            } else null

            val embeddedDurMs = embeddedMeta?.durationMs ?: 0L
            val embeddedDurFormatted = if (embeddedDurMs > 0L) {
                com.example.data.local.LocalMediaScanner.formatDuration(embeddedDurMs)
            } else ""
            val existingDurSec = DownloadFolderManager.parseDurationToSeconds(prev?.durationFormatted)
            val effectiveDurSec = when {
                embeddedDurMs > 0L -> (embeddedDurMs / 1000L).toInt()
                existingDurSec > 0 -> existingDurSec
                else -> 0
            }

            // Recognize video against known catalog, history, favorites, and imports
            val ytIdFromName = DownloadFolderManager.extractYouTubeIdFromFilename(entry.displayName)
                ?: prev?.youtubeVideoId?.takeIf { it.isNotBlank() }
            val matchedCandidate = DownloadedVideoRecognizer.findBestCandidateMatch(
                rawTitle = entry.displayName,
                durationSec = effectiveDurSec,
                knownYoutubeId = ytIdFromName,
                candidates = candidatePool
            )

            val recognizedYtId = matchedCandidate?.videoId?.takeIf { it.isNotBlank() }
                ?: ytIdFromName.orEmpty()
            val recognizedChannelName = DownloadedVideoRecognizer.sanitizeChannelName(matchedCandidate?.channelName)
                .ifBlank { DownloadedVideoRecognizer.sanitizeChannelName(embeddedMeta?.publisherName) }
                .ifBlank { DownloadedVideoRecognizer.sanitizeChannelName(prev?.channelName) }
            val recognizedDuration = prev?.durationFormatted?.takeIf { it.isNotBlank() }
                ?: embeddedDurFormatted.takeIf { it.isNotBlank() }
                ?: matchedCandidate?.durationFormatted?.takeIf { it.isNotBlank() }
                ?: ""
            val recognizedThumbUrl = matchedCandidate?.thumbnailUrl?.takeIf { it.isNotBlank() }
                ?: prev?.thumbnailUrl?.takeIf { it.isNotBlank() }
                ?: if (recognizedYtId.isNotBlank()) "https://i.ytimg.com/vi/$recognizedYtId/hqdefault.jpg" else ""
            val resolvedTitle = DownloadedVideoRecognizer.resolveRestoredTitle(
                rawNameOrTitle = prev?.title?.takeIf { it.isNotBlank() && !DownloadFolderManager.hasFullVideoSuffix(it) }
                    ?: entry.displayName,
                matchedCandidate = matchedCandidate
            )

            // Download recognized remote thumbnail or extract midpoint video frame locally (skip frame extraction for audio)
            val newlyMatchedRemote = recognizedThumbUrl.startsWith("http", ignoreCase = true) &&
                (prev?.thumbnailUrl != recognizedThumbUrl || prev?.youtubeVideoId != recognizedYtId)
            var resolvedThumbLocalPath = prev?.thumbnailLocalPath?.takeIf {
                it.isNotBlank() && File(it).exists() && File(it).length() > 64L
            }.orEmpty()
            if (resolvedThumbLocalPath.isBlank() || newlyMatchedRemote) {
                resolvedThumbLocalPath = runCatching {
                    DownloadEngineManager.downloadOrExtractThumbnail(
                        context = context,
                        downloadId = downloadId,
                        remoteThumbUrl = recognizedThumbUrl,
                        ytId = recognizedYtId,
                        videoFilePathIfReady = if (entry.isAudio) null else entry.documentUri,
                        forceReplaceWithRemote = newlyMatchedRemote
                    )
                }.getOrNull().orEmpty().ifBlank { resolvedThumbLocalPath }
            }

            val songId = if (recognizedYtId.isNotBlank()) {
                "yt_$recognizedYtId"
            } else {
                prev?.songId?.takeIf { it.isNotBlank() }
                    ?: "custom_dl_song_${downloadId.removePrefix(DownloadFolderManager.CUSTOM_FOLDER_DOWNLOAD_ID_PREFIX)}"
            }

            val metaW = embeddedMeta?.widthPx ?: 0
            val metaH = embeddedMeta?.heightPx ?: 0
            val metaFps = embeddedMeta?.frameRateFps ?: 0f
            if (metaW > 0 && metaH > 0) {
                val cached = ProbedDownloadVideoMeta(metaW, metaH, recognizedDuration, metaFps)
                probedDownloadMetaCache[entry.documentUri.trim()] = cached
                if (normalizedUri.isNotBlank()) {
                    probedDownloadMetaCache[normalizedUri] = cached
                }
            }
            val isShortForSynced = !entry.isAudio && (
                (metaW > 0 && metaH > metaW) ||
                    (matchedCandidate?.isShort == true) ||
                    (prev?.isShort == true) ||
                    (effectiveDurSec in 1..60)
            )

            entitiesToSave.add(
                DownloadEntity(
                    downloadId = downloadId,
                    songId = songId,
                    title = resolvedTitle,
                    downloadType = if (entry.isAudio) DownloadType.AUDIO_ONLY.name else DownloadType.FULL_VIDEO.name,
                    fileSizeFormatted = entry.sizeFormatted,
                    downloadedAt = entry.lastModifiedMs,
                    durationFormatted = recognizedDuration,
                    localFilePath = entry.documentUri,
                    status = com.example.model.DownloadStatus.COMPLETED.name,
                    progressPercent = 100,
                    downloadedBytes = entry.sizeBytes,
                    totalBytes = entry.sizeBytes,
                    sourceUrl = if (recognizedYtId.isNotBlank()) {
                        "https://www.youtube.com/watch?v=$recognizedYtId"
                    } else {
                        entry.documentUri
                    },
                    youtubeVideoId = recognizedYtId,
                    thumbnailUrl = recognizedThumbUrl,
                    thumbnailLocalPath = resolvedThumbLocalPath,
                    downloadQuality = prev?.downloadQuality?.takeIf {
                        it.isNotBlank() && !it.equals("LOCAL", ignoreCase = true)
                    } ?: "HIGH",
                    errorMessage = "",
                    isShort = isShortForSynced,
                    channelName = recognizedChannelName,
                    folderName = entry.folderName.ifBlank { prev?.folderName.orEmpty() },
                    widthPx = metaW.takeIf { it > 0 } ?: prev?.widthPx ?: 0,
                    heightPx = metaH.takeIf { it > 0 } ?: prev?.heightPx ?: 0,
                    frameRateFps = metaFps.takeIf { it > 0f } ?: prev?.frameRateFps ?: 0f
                )
            )
            visibleCount++
        }

        if (entitiesToSave.isNotEmpty()) {
            dao.saveDownloads(entitiesToSave)
        }

        // Clean up synced rows that are no longer in the selected download folder
        // AND any completed video DB rows pointing outside the Video folder (never deletes real files)
        existingSyncedRows.forEach { oldRow ->
            if (oldRow.downloadId !in activeSyncedIds) {
                dao.deleteDownload(oldRow.downloadId)
            }
        }
        existingDownloads
            .filterNot { DownloadFolderManager.isCustomFolderSyncedDownloadId(it.downloadId) }
            .forEach { row ->
                val outsideVideoFolder = !DownloadFolderManager.isDownloadVideoAllowedInDownloads(
                    context = context,
                    downloadType = row.downloadType,
                    status = row.status,
                    localFilePath = row.localFilePath,
                    folderName = row.folderName
                )
                val movedOutSafVideo = !outsideVideoFolder &&
                    row.downloadType != DownloadType.AUDIO_ONLY.name &&
                    (row.status.isBlank() || row.status == com.example.model.DownloadStatus.COMPLETED.name) &&
                    DownloadFolderManager.isContentUri(row.localFilePath) &&
                    row.localFilePath.contains("com.android.externalstorage.documents", ignoreCase = true) &&
                    !DownloadFolderManager.mediaExistsAndNonEmpty(context, row.localFilePath)
                if (outsideVideoFolder || movedOutSafVideo) {
                    dao.deleteDownload(row.downloadId)
                }
            }

        visibleCount
    }

    suspend fun recognizeAndEnrichDownloadedVideos(allowOnlineLookup: Boolean = true): Int {
        return DownloadedVideoRecognizer.recognizeAndEnrichAll(
            context = context,
            dao = dao,
            allowOnlineLookup = allowOnlineLookup
        )
    }

    /**
     * Matches cloud-synced account downloads against existing local downloads (including
     * `_full_video` files recovered after clearing app data) and immediately restores their
     * exact original title, channel name, YouTube ID, duration, and thumbnail.
     */
    suspend fun enrichLocalDownloadsFromCloud(
        cloudDownloads: List<com.example.data.firebase.UserCloudDownload>
    ): Int = withContext(Dispatchers.IO) {
        if (cloudDownloads.isEmpty()) return@withContext 0
        val cloudCandidates = cloudDownloads.map { cloud ->
            RecognizedVideoCandidate(
                videoId = cloud.youtubeVideoId.trim(),
                title = cloud.title.trim(),
                channelName = DownloadedVideoRecognizer.sanitizeChannelName(cloud.channelName),
                thumbnailUrl = cloud.thumbnailUrl.trim().ifBlank {
                    if (cloud.youtubeVideoId.isNotBlank()) "https://i.ytimg.com/vi/${cloud.youtubeVideoId.trim()}/hqdefault.jpg" else ""
                },
                durationFormatted = cloud.durationFormatted.trim(),
                durationSeconds = DownloadFolderManager.parseDurationToSeconds(cloud.durationFormatted),
                isShort = cloud.shortClip
            )
        }
        val localDownloads = runCatching { dao.getAllDownloadsOnce() }.getOrDefault(emptyList())
        val allLocalFiles = runCatching { dao.getAllLocalFilesOnce() }.getOrDefault(emptyList())
        val changedDownloads = ArrayList<DownloadEntity>()
        var thumbDownloadsPerformed = 0
        val maxThumbDownloadsPerPass = 12

        for (dl in localDownloads) {
            if (dl.status.isNotBlank() && dl.status != com.example.model.DownloadStatus.COMPLETED.name) continue
            val durSec = DownloadFolderManager.parseDurationToSeconds(dl.durationFormatted)
            val matched = DownloadedVideoRecognizer.findBestCandidateMatch(
                rawTitle = dl.title,
                durationSec = durSec,
                knownYoutubeId = dl.youtubeVideoId,
                candidates = cloudCandidates
            ) ?: continue

            val restoredTitle = DownloadedVideoRecognizer.resolveRestoredTitle(dl.title, matched)
            val restoredYtId = matched.videoId.ifBlank { dl.youtubeVideoId }
            val restoredChannel = matched.channelName.ifBlank { DownloadedVideoRecognizer.sanitizeChannelName(dl.channelName) }
            val restoredThumbUrl = matched.thumbnailUrl.ifBlank { dl.thumbnailUrl }
            val restoredDuration = dl.durationFormatted.ifBlank { matched.durationFormatted }
            val newlyMatchedRemote = restoredThumbUrl.startsWith("http", ignoreCase = true) &&
                (dl.thumbnailUrl != restoredThumbUrl || dl.youtubeVideoId != restoredYtId)
            val existingThumbValid = dl.thumbnailLocalPath.isNotBlank() &&
                File(dl.thumbnailLocalPath).let { it.exists() && it.length() > 64L }
            var thumbLocal = if (existingThumbValid) dl.thumbnailLocalPath else ""
            if ((!existingThumbValid || newlyMatchedRemote) && thumbDownloadsPerformed < maxThumbDownloadsPerPass) {
                thumbDownloadsPerformed++
                thumbLocal = runCatching {
                    DownloadEngineManager.downloadOrExtractThumbnail(
                        context = context,
                        downloadId = dl.downloadId,
                        remoteThumbUrl = restoredThumbUrl,
                        ytId = restoredYtId,
                        videoFilePathIfReady = if (dl.downloadType != DownloadType.AUDIO_ONLY.name) dl.localFilePath else null,
                        forceReplaceWithRemote = newlyMatchedRemote
                    )
                }.getOrNull().orEmpty().ifBlank { thumbLocal }
            }

            val updatedEntity = dl.copy(
                title = restoredTitle,
                youtubeVideoId = restoredYtId,
                channelName = restoredChannel,
                thumbnailUrl = restoredThumbUrl,
                thumbnailLocalPath = thumbLocal,
                durationFormatted = restoredDuration,
                sourceUrl = if (restoredYtId.isNotBlank()) "https://www.youtube.com/watch?v=$restoredYtId" else dl.sourceUrl,
                isShort = dl.isShort || matched.isShort
            )
            if (updatedEntity != dl) {
                changedDownloads.add(updatedEntity)
            }
            val matchingLocal = allLocalFiles.firstOrNull { lf ->
                lf.id == "dl_local_${dl.downloadId}" ||
                    (dl.localFilePath.isNotBlank() && (
                        lf.uriString == dl.localFilePath ||
                            lf.folderPath == dl.localFilePath ||
                            lf.uriString == DownloadFolderManager.toPlayableUriString(dl.localFilePath)
                        ))
            }
            if (matchingLocal != null) {
                val durMs = matchingLocal.durationMs.takeIf { it > 0L }
                    ?: (DownloadFolderManager.parseDurationToSeconds(restoredDuration) * 1000L)
                val targetPublisher = restoredChannel.ifBlank {
                    DownloadedVideoRecognizer.sanitizeChannelName(matchingLocal.publisherName)
                }
                val targetThumb = thumbLocal.ifBlank { matchingLocal.thumbnailLocalPath }
                val targetDurFormatted = restoredDuration.ifBlank { matchingLocal.durationFormatted }
                if (matchingLocal.displayName != restoredTitle ||
                    matchingLocal.publisherName != targetPublisher ||
                    matchingLocal.thumbnailLocalPath != targetThumb ||
                    matchingLocal.durationMs != durMs ||
                    matchingLocal.durationFormatted != targetDurFormatted
                ) {
                    dao.updateLocalFileRecognitionMetadata(
                        id = matchingLocal.id,
                        displayName = restoredTitle,
                        publisherName = targetPublisher,
                        thumbnailLocalPath = targetThumb,
                        durationMs = durMs,
                        durationFormatted = targetDurFormatted
                    )
                }
            }
        }
        if (changedDownloads.isNotEmpty()) {
            dao.saveDownloads(changedDownloads)
        }
        changedDownloads.size
    }

    suspend fun upsertWatchHistoryFromCloud(
        item: com.example.data.firebase.UserWatchHistory
    ) = upsertWatchHistoryFromCloudBatch(listOf(item))

    suspend fun upsertWatchHistoryFromCloudBatch(
        items: List<com.example.data.firebase.UserWatchHistory>
    ) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val existing = runCatching { dao.getRecentPlayedOnce() }.getOrDefault(emptyList())
        val bySongId = HashMap<String, RecentPlayedEntity>(existing.size * 2)
        val byYtId = HashMap<String, RecentPlayedEntity>(existing.size * 2)
        existing.forEach { rec ->
            bySongId[rec.songId] = rec
            if (rec.youtubeVideoId.isNotBlank()) {
                byYtId[rec.youtubeVideoId.lowercase()] = rec
            }
        }
        val toSave = ArrayList<RecentPlayedEntity>()
        val now = System.currentTimeMillis()
        for (item in items) {
            val playedAtMs = item.playedAt?.toDate()?.time ?: now
            val cleanYtId = item.youtubeVideoId.trim()
            val already = bySongId[item.songId]
                ?: cleanYtId.takeIf { it.isNotBlank() }?.let { byYtId[it.lowercase()] }
            if (already != null && already.playedAt >= playedAtMs && already.thumbnailUrl.isNotBlank()) {
                continue
            }
            val safeSongId = already?.songId ?: item.songId.ifBlank {
                if (cleanYtId.isNotBlank()) "yt_$cleanYtId" else item.historyKey
            }
            val entity = RecentPlayedEntity(
                songId = safeSongId,
                playedAt = maxOf(playedAtMs, already?.playedAt ?: 0L),
                titleSnapshot = item.title.ifBlank { already?.titleSnapshot.orEmpty() },
                thumbnailUrl = item.thumbnailUrl.ifBlank {
                    already?.thumbnailUrl.orEmpty().ifBlank {
                        if (cleanYtId.isNotBlank()) "https://i.ytimg.com/vi/$cleanYtId/hqdefault.jpg" else ""
                    }
                },
                youtubeVideoId = cleanYtId.ifBlank { already?.youtubeVideoId.orEmpty() },
                externalUrl = item.externalUrl.ifBlank {
                    already?.externalUrl.orEmpty().ifBlank {
                        if (cleanYtId.isNotBlank()) "https://www.youtube.com/watch?v=$cleanYtId" else ""
                    }
                },
                durationFormatted = item.durationFormatted.ifBlank { already?.durationFormatted.orEmpty() },
                viewsCount = item.viewsCount.ifBlank { already?.viewsCount.orEmpty() },
                channelName = DownloadedVideoRecognizer.sanitizeChannelName(item.channelName)
                    .ifBlank { already?.channelName.orEmpty() },
                channelHandle = item.channelHandle.ifBlank { already?.channelHandle.orEmpty() },
                isShort = item.shortClip || (already?.isShort == true),
                mediaType = item.mediaType.ifBlank { already?.mediaType ?: "VIDEO" }
            )
            toSave.add(entity)
            bySongId[safeSongId] = entity
            if (entity.youtubeVideoId.isNotBlank()) {
                byYtId[entity.youtubeVideoId.lowercase()] = entity
            }
        }
        if (toSave.isNotEmpty()) {
            dao.recordPlayedSongs(toSave)
        }
    }

    suspend fun registerProcessedMediaAsDownload(
        source: com.example.addons.MediaTargetItem,
        result: com.example.addons.MediaProcessingResult
    ) = withContext(Dispatchers.IO) {
        val isAudio = result.outputMediaType.equals("AUDIO", ignoreCase = true)
        val dlId = "studio_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        val embeddedMeta = if (!isAudio) {
            runCatching {
                com.example.data.local.LocalMediaScanner.extractEmbeddedMetadata(
                    context,
                    DownloadFolderManager.toPlayableUriString(result.outputFilePath)
                )
            }.getOrNull()
        } else null
        val metaW = embeddedMeta?.widthPx ?: 0
        val metaH = embeddedMeta?.heightPx ?: 0
        val resolvedDuration = result.durationFormatted.ifBlank {
            if (embeddedMeta != null && embeddedMeta.durationMs > 0L) {
                com.example.data.local.LocalMediaScanner.formatDuration(embeddedMeta.durationMs)
            } else source.durationFormatted
        }
        if (metaW > 0 && metaH > 0) {
            val cached = ProbedDownloadVideoMeta(metaW, metaH, resolvedDuration)
            probedDownloadMetaCache[result.outputFilePath.trim()] = cached
            probedDownloadMetaCache[DownloadFolderManager.toPlayableUriString(result.outputFilePath)] = cached
        }
        val durSec = DownloadFolderManager.parseDurationToSeconds(resolvedDuration)
            .takeIf { it > 0 } ?: ((embeddedMeta?.durationMs ?: 0L) / 1000L).toInt().coerceAtLeast(0)
        val isShortOutput = !isAudio && ((metaW > 0 && metaH > metaW) || (durSec in 1..60))
        dao.saveDownload(
            DownloadEntity(
                downloadId = dlId,
                songId = dlId,
                title = result.outputTitle.ifBlank { source.cleanTitle },
                downloadType = if (isAudio) DownloadType.AUDIO_ONLY.name else DownloadType.FULL_VIDEO.name,
                fileSizeFormatted = result.fileSizeFormatted,
                downloadedAt = System.currentTimeMillis(),
                durationFormatted = resolvedDuration,
                localFilePath = result.outputFilePath,
                status = com.example.model.DownloadStatus.COMPLETED.name,
                progressPercent = 100,
                downloadedBytes = result.fileSizeBytes,
                totalBytes = result.fileSizeBytes,
                sourceUrl = DownloadFolderManager.toPlayableUriString(result.outputFilePath),
                youtubeVideoId = "",
                thumbnailUrl = source.thumbnailUrl,
                thumbnailLocalPath = result.thumbnailPath.ifBlank { source.thumbnailPath },
                downloadQuality = "HIGH",
                errorMessage = "",
                isShort = isShortOutput,
                channelName = source.cleanChannelName,
                folderName = if (isAudio) "Audio" else "Video"
            )
        )
    }

    suspend fun updateDownloadLocationAndFolder(
        downloadId: String,
        newLocalPath: String,
        newFolderName: String
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getAllDownloadsOnce().firstOrNull { it.downloadId == downloadId } ?: return@withContext
        dao.saveDownload(
            existing.copy(
                localFilePath = newLocalPath,
                folderName = newFolderName
            )
        )
    }

    suspend fun renameLocalFileRecord(
        file: LocalFileEntity,
        newTitle: String
    ) = withContext(Dispatchers.IO) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return@withContext
        var updatedUri = file.uriString
        var updatedPath = file.folderPath
        if (file.folderPath.startsWith(context.filesDir.absolutePath)) {
            val currentFile = File(file.folderPath)
            if (currentFile.exists() && currentFile.isFile) {
                val ext = currentFile.extension.ifBlank { "mp4" }
                val safeStem = clean.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF\\s_-]"), "").trim().take(48)
                if (safeStem.isNotEmpty()) {
                    val renamed = File(currentFile.parentFile, "$safeStem.$ext")
                    if (!renamed.exists() && currentFile.renameTo(renamed)) {
                        updatedPath = renamed.absolutePath
                        updatedUri = android.net.Uri.fromFile(renamed).toString()
                    }
                }
            }
        }
        dao.insertLocalFile(
            file.copy(
                displayName = clean,
                uriString = updatedUri,
                folderPath = updatedPath
            )
        )
    }

    suspend fun restoreVaultItemToDownloads(
        vaultItem: com.example.addons.VaultMediaItem,
        restoredFile: File
    ) = withContext(Dispatchers.IO) {
        val isAudio = vaultItem.mediaType.equals("AUDIO", ignoreCase = true)
        val dlId = "restored_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}"
        val sizeBytes = restoredFile.length()
        val thumbPath = runCatching {
            if (!isAudio) {
                DownloadEngineManager.downloadOrExtractThumbnail(
                    context = context,
                    downloadId = dlId,
                    remoteThumbUrl = "",
                    ytId = vaultItem.youtubeVideoId,
                    videoFilePathIfReady = restoredFile.absolutePath
                )
            } else ""
        }.getOrNull().orEmpty()
        val embeddedMeta = if (!isAudio) {
            runCatching {
                com.example.data.local.LocalMediaScanner.extractEmbeddedMetadata(
                    context,
                    DownloadFolderManager.toPlayableUriString(restoredFile.absolutePath)
                )
            }.getOrNull()
        } else null
        val metaW = embeddedMeta?.widthPx ?: 0
        val metaH = embeddedMeta?.heightPx ?: 0
        val resolvedDuration = vaultItem.durationFormatted.ifBlank {
            if (embeddedMeta != null && embeddedMeta.durationMs > 0L) {
                com.example.data.local.LocalMediaScanner.formatDuration(embeddedMeta.durationMs)
            } else ""
        }
        if (metaW > 0 && metaH > 0) {
            val cached = ProbedDownloadVideoMeta(metaW, metaH, resolvedDuration)
            probedDownloadMetaCache[restoredFile.absolutePath] = cached
            probedDownloadMetaCache[DownloadFolderManager.toPlayableUriString(restoredFile.absolutePath)] = cached
        }
        val durSec = DownloadFolderManager.parseDurationToSeconds(resolvedDuration)
            .takeIf { it > 0 } ?: ((embeddedMeta?.durationMs ?: 0L) / 1000L).toInt().coerceAtLeast(0)
        val isShortRestored = !isAudio && ((metaW > 0 && metaH > metaW) || (durSec in 1..60))
        dao.saveDownload(
            DownloadEntity(
                downloadId = dlId,
                songId = dlId,
                title = vaultItem.title,
                downloadType = if (isAudio) DownloadType.AUDIO_ONLY.name else DownloadType.FULL_VIDEO.name,
                fileSizeFormatted = com.example.data.local.LocalMediaScanner.formatFileSize(sizeBytes),
                downloadedAt = System.currentTimeMillis(),
                durationFormatted = resolvedDuration,
                localFilePath = restoredFile.absolutePath,
                status = com.example.model.DownloadStatus.COMPLETED.name,
                progressPercent = 100,
                downloadedBytes = sizeBytes,
                totalBytes = sizeBytes,
                sourceUrl = DownloadFolderManager.toPlayableUriString(restoredFile.absolutePath),
                youtubeVideoId = vaultItem.youtubeVideoId,
                thumbnailUrl = if (vaultItem.youtubeVideoId.isNotBlank()) "https://i.ytimg.com/vi/${vaultItem.youtubeVideoId}/hqdefault.jpg" else "",
                thumbnailLocalPath = thumbPath,
                downloadQuality = "HIGH",
                errorMessage = "",
                isShort = isShortRestored,
                channelName = vaultItem.channelName,
                folderName = if (isAudio) "Audio" else "Video"
            )
        )
    }

    suspend fun calculateDownloadsStorageFormatted(): String = withContext(Dispatchers.IO) {
        val videoDir = File(context.filesDir, "Video")
        val audioDir = File(context.filesDir, "Audio")
        val videoBytes = if (videoDir.exists()) {
            videoDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else 0L
        val audioBytes = if (audioDir.exists()) {
            audioDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else 0L
        val localDiskBytes = videoBytes + audioBytes
        val customUriBytes = runCatching {
            dao.getAllDownloadsOnce()
                .filter {
                    DownloadFolderManager.isContentUri(it.localFilePath) &&
                        it.totalBytes > 0L &&
                        DownloadFolderManager.isDownloadVideoAllowedInDownloads(
                            context = context,
                            downloadType = it.downloadType,
                            status = it.status,
                            localFilePath = it.localFilePath,
                            folderName = it.folderName
                        )
                }
                .sumOf { it.totalBytes }
        }.getOrDefault(0L)
        val totalBytes = localDiskBytes + customUriBytes
        val mb = totalBytes / (1024.0 * 1024.0)
        when {
            mb >= 1.0 -> String.format("%.1f MB", mb)
            totalBytes >= 1024L -> "${totalBytes / 1024} KB"
            else -> "0 MB"
        }
    }

    fun startDownload(
        song: Song,
        type: DownloadType,
        downloadQuality: PreferredQuality = PreferredQuality.HIGH,
        storageLocation: DownloadStorageLocation = DownloadStorageLocation.APP_ONLY,
        autoRetry: Boolean = true,
        audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH
    ): Flow<DownloadProgressUpdate> = flow {
        val safeId = song.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val storageDir = File(context.filesDir, if (type == DownloadType.AUDIO_ONLY) "Audio" else "Video")
            .apply { if (!exists()) mkdirs() }

        emit(
            DownloadProgressUpdate(
                songId = song.id,
                title = song.arabicTitle,
                downloadType = type,
                percent = 3,
                downloadedBytes = 0L,
                totalBytes = -1L,
                speedBytesPerSec = 0L
            )
        )

        val sourceUrl = song.externalUrl ?: if (song.youtubeVideoId.isNotBlank()) {
            "https://www.youtube.com/watch?v=${song.youtubeVideoId}"
        } else ""

        val safeTitle = song.arabicTitle
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
            .take(40)
            .ifBlank { safeId }
        val filePrefix = if (type == DownloadType.AUDIO_ONLY) "audio" else "video"
        val defaultExt = if (type == DownloadType.AUDIO_ONLY) "m4a" else "mp4"
        var mimeHint = if (type == DownloadType.AUDIO_ONLY) "audio/mp4" else "video/mp4"
        var ext = defaultExt
        var targetFile = File(storageDir, "${filePrefix}_${safeId}_${type.name.lowercase()}.$ext")
        var partialFile = File(storageDir, "${targetFile.name}.part")

        emit(
            DownloadProgressUpdate(
                songId = song.id,
                title = song.arabicTitle,
                downloadType = type,
                percent = 8,
                downloadedBytes = if (partialFile.exists()) partialFile.length() else 0L,
                totalBytes = -1L,
                speedBytesPerSec = 0L
            )
        )

        val maxAttempts = if (autoRetry) 5 else 2
        var downloadedBytes = if (partialFile.exists()) partialFile.length() else 0L
        var totalExpectedBytes = -1L
        var lastError: Exception? = null
        var activeQuality = downloadQuality
        var preferSafeProgressive = type == DownloadType.FULL_VIDEO && downloadQuality.maxHeightPx <= 360
        val extractedYtId = MediaStreamResolver.extractYouTubeId(sourceUrl).ifBlank { song.youtubeVideoId.trim() }

        for (attempt in 1..maxAttempts) {
            var currentCandidateUrl: String? = null
            try {
                if (attempt == maxAttempts && extractedYtId.isNotBlank()) {
                    MediaStreamResolver.clearVideoClientCooldowns(extractedYtId)
                }
                if (attempt > 1) {
                    MediaStreamResolver.invalidateCachedStream(sourceUrl, song.youtubeVideoId)
                }
                val resolved = MediaStreamResolver.resolveDownloadStream(
                    sourceUrl = sourceUrl,
                    videoIdHint = song.youtubeVideoId,
                    isAudioOnly = type == DownloadType.AUDIO_ONLY,
                    preferredQuality = activeQuality,
                    audioDownloadQuality = audioDownloadQuality,
                    bypassCache = attempt > 1,
                    preferProgressiveSafe = preferSafeProgressive
                )

                val safeSongFallback = song.resolvedStreamUrl?.takeIf {
                    MediaStreamResolver.isDirectMediaUri(it) &&
                        !MediaStreamResolver.isHlsStreamUrl(it) &&
                        !MediaStreamResolver.isStreamUrlExpired(it) &&
                        !MediaStreamResolver.isStreamUrlFailed(it)
                }
                val candidateUrl = when (type) {
                    DownloadType.AUDIO_ONLY -> resolved.downloadAudioUrl ?: resolved.downloadVideoUrl ?: resolved.streamUrl
                    DownloadType.FULL_VIDEO -> resolved.downloadVideoUrl ?: resolved.streamUrl ?: safeSongFallback
                }?.takeIf {
                    MediaStreamResolver.isDirectMediaUri(it) &&
                        !MediaStreamResolver.isHlsStreamUrl(it) &&
                        !MediaStreamResolver.isStreamUrlExpired(it)
                } ?: throw IllegalStateException("تعذر العثور على رابط مباشر متاح للتنزيل حالياً")
                currentCandidateUrl = candidateUrl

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

                mimeHint = if (type == DownloadType.AUDIO_ONLY) resolved.audioMimeType else resolved.videoMimeType
                val resolvedExt = if (pairedAudioUrl != null) "mp4" else resolveFileExtension(type, mimeHint, candidateUrl)
                if (resolvedExt != ext) {
                    ext = resolvedExt
                    targetFile = File(storageDir, "${filePrefix}_${safeId}_${type.name.lowercase()}.$ext")
                    partialFile = File(storageDir, "${targetFile.name}.part")
                }

                val existingLen = if (partialFile.exists() && pairedAudioUrl == null) partialFile.length() else 0L
                val requestBuilder = Request.Builder().url(candidateUrl)
                if (resolved.requestHeaders.isNotEmpty()) {
                    resolved.requestHeaders.forEach { (k, v) -> requestBuilder.header(k, v) }
                } else {
                    requestBuilder.header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    )
                }
                if (existingLen > 0L) {
                    requestBuilder.header("Range", "bytes=$existingLen-")
                }

                downloadClient.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        if (response.code == 416 && partialFile.exists()) {
                            partialFile.delete()
                        }
                        if (response.code == 403 || response.code == 404 || response.code == 410) {
                            MediaStreamResolver.reportPlaybackFailure(candidateUrl, sourceUrl, song.youtubeVideoId)
                        }
                        throw IllegalStateException("HTTP ${response.code}")
                    }
                    val respCt = response.header("Content-Type")?.lowercase().orEmpty()
                    if (respCt.contains("text/html") || respCt.contains("application/xhtml")) {
                        MediaStreamResolver.reportPlaybackFailure(candidateUrl, sourceUrl, song.youtubeVideoId)
                        if (partialFile.exists()) partialFile.delete()
                        throw IllegalStateException("استجابة غير صالحة من الخادم")
                    }
                    val isPartialResume = response.code == 206 && existingLen > 0L
                    if (!isPartialResume && partialFile.exists()) {
                        partialFile.delete()
                    }
                    downloadedBytes = if (isPartialResume) existingLen else 0L

                    val body = response.body ?: throw IllegalStateException("Empty stream body")
                    val contentLen = body.contentLength()
                    totalExpectedBytes = if (contentLen > 0L) downloadedBytes + contentLen else -1L

                    body.byteStream().use { input ->
                        FileOutputStream(partialFile, isPartialResume).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var read: Int
                            var lastEmitTime = System.currentTimeMillis()
                            var bytesSinceLastEmit = 0L

                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                downloadedBytes += read
                                bytesSinceLastEmit += read

                                val now = System.currentTimeMillis()
                                val elapsedMs = (now - lastEmitTime).coerceAtLeast(1L)
                                if (elapsedMs >= 320L || (totalExpectedBytes > 0L && downloadedBytes >= totalExpectedBytes)) {
                                    val speedBps = (bytesSinceLastEmit * 1000L) / elapsedMs
                                    val pct = if (totalExpectedBytes > 0L) {
                                        (8 + (downloadedBytes * 86 / totalExpectedBytes)).toInt().coerceIn(8, 95)
                                    } else {
                                        (10 + ((downloadedBytes / 65_536L) % 80)).toInt().coerceIn(10, 90)
                                    }
                                    emit(
                                        DownloadProgressUpdate(
                                            songId = song.id,
                                            title = song.arabicTitle,
                                            downloadType = type,
                                            percent = pct,
                                            downloadedBytes = downloadedBytes,
                                            totalBytes = totalExpectedBytes,
                                            speedBytesPerSec = speedBps
                                        )
                                    )
                                    lastEmitTime = now
                                    bytesSinceLastEmit = 0L
                                }
                            }
                        }
                    }
                }
                if (downloadedBytes > 1024L && partialFile.exists()) {
                    if (pairedAudioUrl != null) {
                        val audioTemp = File(storageDir, "${targetFile.name}.audio.part")
                        if (audioTemp.exists()) audioTemp.delete()
                        try {
                            val audioReq = Request.Builder().url(pairedAudioUrl).apply {
                                if (resolved.requestHeaders.isNotEmpty()) {
                                    resolved.requestHeaders.forEach { (k, v) -> header(k, v) }
                                } else {
                                    header(
                                        "User-Agent",
                                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                                    )
                                }
                            }.build()
                            downloadClient.newCall(audioReq).execute().use { audioResp ->
                                if (!audioResp.isSuccessful && audioResp.code != 206) {
                                    MediaStreamResolver.reportPlaybackFailure(pairedAudioUrl, sourceUrl, song.youtubeVideoId)
                                    throw IllegalStateException("Audio HTTP ${audioResp.code}")
                                }
                                val audioBody = audioResp.body ?: throw IllegalStateException("استجابة صوت فارغة")
                                audioBody.byteStream().use { aIn ->
                                    FileOutputStream(audioTemp, false).use { aOut ->
                                        val buf = ByteArray(16 * 1024)
                                        var r: Int
                                        while (aIn.read(buf).also { r = it } != -1) {
                                            aOut.write(buf, 0, r)
                                            downloadedBytes += r
                                        }
                                    }
                                }
                            }
                            if (targetFile.exists()) targetFile.delete()
                            val muxedOk = DownloadEngineManager.muxMp4VideoAndAudio(partialFile, audioTemp, targetFile)
                            if (!muxedOk || !targetFile.exists() || targetFile.length() <= 1024L) {
                                runCatching { partialFile.delete() }
                                runCatching { targetFile.delete() }
                                preferSafeProgressive = true
                                throw IllegalStateException("تعذر دمج الصوت مع الفيديو")
                            }
                            runCatching { partialFile.delete() }
                        } finally {
                            runCatching { audioTemp.delete() }
                        }
                    } else {
                        if (targetFile.exists()) targetFile.delete()
                        if (!partialFile.renameTo(targetFile)) {
                            partialFile.copyTo(targetFile, overwrite = true)
                            partialFile.delete()
                        }
                    }
                    lastError = null
                    break
                } else {
                    throw IllegalStateException("حجم الملف الناتج غير مكتمل")
                }
            } catch (e: Exception) {
                lastError = e
                Log.w("RahmaDownload", "Attempt $attempt failed: ${e.message}")
                if (e is kotlinx.coroutines.CancellationException) {
                    throw e
                }
                currentCandidateUrl?.let { failedUrl ->
                    MediaStreamResolver.reportPlaybackFailure(failedUrl, sourceUrl, song.youtubeVideoId)
                }
                // Keep user's chosen resolution strictly locked; alternate between adaptive & progressive at the same resolution
                if (attempt >= 2) {
                    preferSafeProgressive = !preferSafeProgressive
                }
                if (attempt < maxAttempts) {
                    delay(800L * attempt)
                }
            }
        }

        if (lastError != null) {
            throw lastError
        }

        emit(
            DownloadProgressUpdate(
                songId = song.id,
                title = song.arabicTitle,
                downloadType = type,
                percent = 96,
                downloadedBytes = downloadedBytes,
                totalBytes = totalExpectedBytes.takeIf { it > 0 } ?: downloadedBytes,
                speedBytesPerSec = 0L,
                localFilePath = targetFile.absolutePath
            )
        )

        val exportName = "${safeTitle}_${type.name.lowercase()}.$ext"
        val resolvedMime = mimeHint.ifBlank { if (type == DownloadType.AUDIO_ONLY) "audio/mp4" else "video/mp4" }
        var finalLocalPath = targetFile.absolutePath
        val customTreeUri = SettingsManager(context).settings.value.customDownloadTreeUri
        if (storageLocation == DownloadStorageLocation.CUSTOM_FOLDER && customTreeUri.isNotBlank()) {
            val savedDocUri = DownloadFolderManager.saveFileToCustomDownloadFolder(
                context = context,
                treeUriString = customTreeUri,
                sourceFile = targetFile,
                displayFileName = exportName,
                mimeType = resolvedMime,
                isAudio = type == DownloadType.AUDIO_ONLY
            )
            if (savedDocUri != null) {
                finalLocalPath = savedDocUri.toString()
                runCatching { targetFile.delete() }
            }
        } else if (storageLocation == DownloadStorageLocation.APP_AND_DEVICE) {
            exportToDevicePublicStorage(
                sourceFile = targetFile,
                displayTitle = exportName,
                mimeType = resolvedMime,
                isAudio = type == DownloadType.AUDIO_ONLY
            )
        }

        val sizeMb = downloadedBytes / (1024.0 * 1024.0)
        val sizeFormatted = if (sizeMb >= 1.0) String.format("%.1f MB", sizeMb) else "${(downloadedBytes / 1024L).coerceAtLeast(1L)} KB"

        val existingEntity = dao.getAllDownloadsOnce().firstOrNull {
            it.downloadType == type.name && (
                (song.youtubeVideoId.isNotBlank() && it.youtubeVideoId.equals(song.youtubeVideoId, ignoreCase = true)) ||
                    it.songId == song.id
                )
        }
        dao.saveDownload(
            DownloadEntity(
                downloadId = existingEntity?.downloadId ?: UUID.randomUUID().toString(),
                songId = song.id,
                title = song.arabicTitle,
                downloadType = type.name,
                fileSizeFormatted = sizeFormatted,
                downloadedAt = System.currentTimeMillis(),
                durationFormatted = song.durationFormatted,
                localFilePath = finalLocalPath,
                sourceUrl = song.externalUrl.orEmpty(),
                youtubeVideoId = song.youtubeVideoId,
                isShort = song.isShort || song.isPortraitVideo || song.category == SongCategory.REELS
            )
        )
        emit(
            DownloadProgressUpdate(
                songId = song.id,
                title = song.arabicTitle,
                downloadType = type,
                percent = 100,
                downloadedBytes = downloadedBytes,
                totalBytes = downloadedBytes,
                speedBytesPerSec = 0L,
                localFilePath = finalLocalPath
            )
        )
    }.flowOn(Dispatchers.IO)

    suspend fun cancelPartialDownload(songId: String, type: DownloadType) = withContext(Dispatchers.IO) {
        val safeId = songId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val storageDir = File(context.filesDir, "Video")
        if (!storageDir.exists()) return@withContext
        val filePrefix = if (type == DownloadType.AUDIO_ONLY) "audio" else "video"
        val prefix = "${filePrefix}_${safeId}_${type.name.lowercase()}"
        storageDir.listFiles()?.forEach { file ->
            if (file.name.startsWith(prefix) && file.name.endsWith(".part")) {
                runCatching { file.delete() }
            }
        }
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

    private fun exportToDevicePublicStorage(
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
                resolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
            } else {
                val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                val appFolder = DownloadFolderManager.resolveAppFolderName(context)
                val leafFolder = if (isAudio) DownloadFolderManager.AUDIO_SUBFOLDER_NAME else DownloadFolderManager.VIDEO_SUBFOLDER_NAME
                val externalDir = baseDir?.let { File(File(it, appFolder), leafFolder) }
                if (externalDir != null) {
                    if (!externalDir.exists()) externalDir.mkdirs()
                    val dest = File(externalDir, displayTitle)
                    sourceFile.copyTo(dest, overwrite = true)
                }
            }
        } catch (e: Exception) {
            Log.w("RahmaDownload", "MediaStore export skipped/failed: ${e.message}")
        }
    }

    // Notifications (strictly from subscribed channels; read state persisted so read alerts never repeat)
    fun getNotifications(): Flow<List<AppNotification>> {
        return dao.getAllNotifications().map { list ->
            list.filter { it.id.startsWith("sub_notif_") }
                .map {
                    val alreadyRead = it.isRead || SettingsManager.isNotificationIdRead(context, it.id)
                    AppNotification(
                        id = it.id,
                        songId = it.songId,
                        title = it.title,
                        message = it.message,
                        timestamp = it.timestamp,
                        isRead = alreadyRead,
                        isNewRelease = it.isNewRelease,
                        thumbnailUrl = it.thumbnailUrl,
                        linkedUrl = it.linkedUrl
                    )
                }
        }
    }

    fun getUnreadCount(): Flow<Int> = getNotifications().map { list ->
        list.count { !it.isRead }
    }

    suspend fun markAsRead(id: String) = withContext(Dispatchers.IO) {
        SettingsManager.markNotificationIdRead(context, id)
        dao.markNotificationAsRead(id)
    }

    suspend fun markAllAsRead(ids: Collection<String>) = withContext(Dispatchers.IO) {
        SettingsManager.markNotificationIdsRead(context, ids)
        dao.markAllNotificationsAsRead()
    }

    // Local Device Files
    fun getAllLocalFiles(): Flow<List<LocalFileEntity>> = dao.getAllLocalFiles()

    suspend fun saveLocalFiles(files: List<LocalFileEntity>) = withContext(Dispatchers.IO) {
        val videoOnly = files.filter {
            com.example.data.local.LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO"
        }
        if (videoOnly.isNotEmpty()) {
            dao.insertLocalFiles(videoOnly)
        }
    }

    suspend fun replaceLocalFiles(files: List<LocalFileEntity>) = withContext(Dispatchers.IO) {
        val existingLocals = dao.getAllLocalFilesOnce()
        val existingByUri = existingLocals.associateBy { it.uriString }
        val existingByPath = existingLocals.filter { it.folderPath.isNotBlank() }.associateBy { it.folderPath }

        val mergedByUri = linkedMapOf<String, LocalFileEntity>()
        files.forEach { rawEntity ->
            if (com.example.data.local.LocalMediaScanner.resolveEntityMediaType(rawEntity) == "VIDEO") {
                val prev = existingByUri[rawEntity.uriString]
                    ?: rawEntity.folderPath.takeIf { it.isNotBlank() }?.let { existingByPath[it] }
                val cleanName = if (prev != null &&
                    !DownloadFolderManager.hasFullVideoSuffix(prev.displayName) &&
                    DownloadFolderManager.hasFullVideoSuffix(rawEntity.displayName)
                ) {
                    prev.displayName
                } else {
                    rawEntity.displayName
                }
                val preservedPublisher = DownloadedVideoRecognizer.sanitizeChannelName(rawEntity.publisherName)
                    .ifBlank { DownloadedVideoRecognizer.sanitizeChannelName(prev?.publisherName) }
                val preservedThumb = rawEntity.thumbnailLocalPath.takeIf { it.isNotBlank() && File(it).exists() }
                    ?: prev?.thumbnailLocalPath?.takeIf { it.isNotBlank() && File(it).exists() }
                    ?: ""
                val preservedDurMs = rawEntity.durationMs.takeIf { it > 0L } ?: (prev?.durationMs ?: 0L)
                val preservedDurFormatted = rawEntity.durationFormatted.takeIf {
                    com.example.data.local.LocalMediaScanner.isValidDurationLabel(it)
                } ?: prev?.durationFormatted?.takeIf {
                    com.example.data.local.LocalMediaScanner.isValidDurationLabel(it)
                } ?: rawEntity.durationFormatted

                mergedByUri.putIfAbsent(
                    rawEntity.uriString,
                    rawEntity.copy(
                        displayName = cleanName,
                        publisherName = preservedPublisher,
                        thumbnailLocalPath = preservedThumb,
                        durationMs = preservedDurMs,
                        durationFormatted = preservedDurFormatted
                    )
                )
            }
        }

        // Preserve previously picked zero-permission video URIs as long as they remain readable
        existingLocals.forEach { existing ->
            if (existing.id.startsWith("picked_") &&
                com.example.data.local.LocalMediaScanner.resolveEntityMediaType(existing) == "VIDEO" &&
                !mergedByUri.containsKey(existing.uriString) &&
                com.example.data.local.LocalMediaScanner.isUriReadable(context, existing.uriString)
            ) {
                mergedByUri[existing.uriString] = existing
            }
        }

        // Ensure completed app-downloaded VIDEO files on disk or custom folder are available & enriched in Local Files
        dao.getAllDownloadsOnce().forEach { dl ->
            if (dl.downloadType == DownloadType.AUDIO_ONLY.name) return@forEach
            if (dl.status.isNotBlank() && dl.status != com.example.model.DownloadStatus.COMPLETED.name) return@forEach
            val cleanDlTitle = DownloadFolderManager.cleanRecognizedVideoTitle(dl.title)
            val cleanDlChannel = DownloadedVideoRecognizer.sanitizeChannelName(dl.channelName)
            val validDlThumb = dl.thumbnailLocalPath.takeIf { it.isNotBlank() && File(it).exists() }.orEmpty()
            val isContent = DownloadFolderManager.isContentUri(dl.localFilePath)
            if (isContent) {
                val existingEntry = mergedByUri[dl.localFilePath]
                if (existingEntry != null) {
                    mergedByUri[dl.localFilePath] = existingEntry.copy(
                        displayName = cleanDlTitle.ifBlank { existingEntry.displayName },
                        publisherName = cleanDlChannel.ifBlank { existingEntry.publisherName },
                        thumbnailLocalPath = validDlThumb.ifBlank { existingEntry.thumbnailLocalPath },
                        durationFormatted = dl.durationFormatted.ifBlank { existingEntry.durationFormatted }
                    )
                } else if (DownloadFolderManager.mediaExistsAndNonEmpty(context, dl.localFilePath)) {
                    val meta = if (dl.durationFormatted.isBlank()) {
                        com.example.data.local.LocalMediaScanner.extractEmbeddedMetadata(context, dl.localFilePath)
                    } else {
                        com.example.data.local.ExtractedMediaMetadata()
                    }
                    mergedByUri[dl.localFilePath] = com.example.data.local.LocalFileEntity(
                        id = "dl_local_${dl.downloadId}",
                        uriString = dl.localFilePath,
                        displayName = cleanDlTitle.ifBlank { "فيديو" },
                        sizeFormatted = dl.fileSizeFormatted,
                        mimeType = "video/mp4",
                        durationFormatted = dl.durationFormatted.ifBlank {
                            com.example.data.local.LocalMediaScanner.formatDuration(meta.durationMs)
                        },
                        mediaType = "VIDEO",
                        folderName = DownloadFolderManager.VIDEO_SUBFOLDER_NAME,
                        sizeBytes = dl.totalBytes.coerceAtLeast(0L),
                        dateModified = dl.downloadedAt,
                        addedAt = dl.downloadedAt,
                        publisherName = cleanDlChannel,
                        durationMs = meta.durationMs,
                        widthPx = meta.widthPx,
                        heightPx = meta.heightPx,
                        frameRateFps = meta.frameRateFps,
                        folderPath = dl.localFilePath,
                        thumbnailLocalPath = validDlThumb
                    )
                }
            } else {
                val file = File(dl.localFilePath)
                if (file.exists() && file.length() > 0L) {
                    val uriStr = android.net.Uri.fromFile(file).toString()
                    val existingEntry = mergedByUri[uriStr]
                    if (existingEntry != null) {
                        mergedByUri[uriStr] = existingEntry.copy(
                            displayName = cleanDlTitle.ifBlank { existingEntry.displayName },
                            publisherName = cleanDlChannel.ifBlank { existingEntry.publisherName },
                            thumbnailLocalPath = validDlThumb.ifBlank { existingEntry.thumbnailLocalPath },
                            durationFormatted = dl.durationFormatted.ifBlank { existingEntry.durationFormatted }
                        )
                    } else {
                        val meta = if (dl.durationFormatted.isBlank()) {
                            com.example.data.local.LocalMediaScanner.extractEmbeddedMetadata(context, uriStr)
                        } else {
                            com.example.data.local.ExtractedMediaMetadata()
                        }
                        mergedByUri[uriStr] = com.example.data.local.LocalFileEntity(
                            id = "dl_local_${dl.downloadId}",
                            uriString = uriStr,
                            displayName = cleanDlTitle.ifBlank { DownloadFolderManager.cleanRecognizedVideoTitle(file.name) },
                            sizeFormatted = dl.fileSizeFormatted.ifBlank {
                                com.example.data.local.LocalMediaScanner.formatFileSize(file.length())
                            },
                            mimeType = "video/mp4",
                            durationFormatted = dl.durationFormatted.ifBlank {
                                com.example.data.local.LocalMediaScanner.formatDuration(meta.durationMs)
                            },
                            mediaType = "VIDEO",
                            folderName = "التنزيلات",
                            sizeBytes = file.length(),
                            dateModified = file.lastModified().takeIf { it > 0L } ?: dl.downloadedAt,
                            addedAt = dl.downloadedAt,
                            publisherName = cleanDlChannel,
                            durationMs = meta.durationMs,
                            widthPx = meta.widthPx,
                            heightPx = meta.heightPx,
                            frameRateFps = meta.frameRateFps,
                            folderPath = file.absolutePath,
                            thumbnailLocalPath = validDlThumb
                        )
                    }
                }
            }
        }

        dao.replaceAllLocalFiles(mergedByUri.values.distinctBy { it.id })
    }

    suspend fun deleteLocalFile(id: String) = withContext(Dispatchers.IO) {
        dao.deleteLocalFile(id)
    }

    suspend fun clearLocalFiles() = withContext(Dispatchers.IO) {
        dao.clearLocalFiles()
    }

    // Custom Playlists
    fun getAllPlaylists(): Flow<List<PlaylistEntity>> = dao.getAllPlaylists()

    suspend fun createPlaylist(name: String, description: String = "", colorHex: Long = 0xFF990000): String = withContext(Dispatchers.IO) {
        val id = "pl_${UUID.randomUUID().toString().take(8)}"
        dao.insertPlaylist(
            PlaylistEntity(
                id = id,
                name = name,
                description = description,
                coverColorHex = colorHex
            )
        )
        id
    }

    suspend fun deletePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        dao.clearPlaylistItems(playlistId)
        dao.deletePlaylist(playlistId)
    }

    fun getAllPlaylistItems(): Flow<List<PlaylistItemEntity>> = dao.getAllPlaylistItems()

    suspend fun addSongToPlaylist(playlistId: String, songId: String) = withContext(Dispatchers.IO) {
        dao.addSongToPlaylist(
            PlaylistItemEntity(playlistId = playlistId, songId = songId)
        )
    }

    suspend fun removeSongFromPlaylist(playlistId: String, songId: String) = withContext(Dispatchers.IO) {
        dao.removeSongFromPlaylist(playlistId, songId)
    }

    // Recent History
    fun getRecentPlayed(): Flow<List<RecentPlayedEntity>> = dao.getRecentPlayed()

    suspend fun recordSongPlay(song: Song) = withContext(Dispatchers.IO) {
        val ytId = song.youtubeVideoId.trim()
        val extUrl = song.externalUrl?.trim().orEmpty()
        if (ytId.isNotBlank()) {
            dao.deleteRecentByYoutubeId(ytId, song.id)
        }
        if (extUrl.isNotBlank()) {
            dao.deleteRecentByExternalUrl(extUrl, song.id)
        }
        dao.recordPlayedSong(
            RecentPlayedEntity(
                songId = song.id,
                playedAt = System.currentTimeMillis(),
                titleSnapshot = song.arabicTitle.ifBlank { song.title },
                thumbnailUrl = RahmaCatalog.resolvedThumbnailUrl(song).orEmpty(),
                youtubeVideoId = ytId,
                externalUrl = extUrl,
                durationFormatted = song.durationFormatted,
                viewsCount = song.viewsCount,
                channelName = RahmaCatalog.displayChannelName(song),
                channelHandle = song.channelHandle,
                isShort = song.isShort,
                mediaType = song.mediaType
            )
        )
    }

    suspend fun recordSongPlay(songId: String) = withContext(Dispatchers.IO) {
        dao.recordPlayedSong(
            RecentPlayedEntity(songId = songId, playedAt = System.currentTimeMillis())
        )
    }

    suspend fun upsertPlaylistWithId(
        id: String,
        name: String,
        description: String = "",
        colorHex: Long = 0xFF990000
    ) = withContext(Dispatchers.IO) {
        dao.insertPlaylist(
            PlaylistEntity(
                id = id,
                name = name,
                description = description,
                coverColorHex = colorHex
            )
        )
    }

    suspend fun recordSongPlayIfNew(song: Song, playedAt: Long) = withContext(Dispatchers.IO) {
        val ytId = song.youtubeVideoId.trim()
        val extUrl = song.externalUrl?.trim().orEmpty()
        if (ytId.isNotBlank()) {
            dao.deleteRecentByYoutubeId(ytId, song.id)
        }
        if (extUrl.isNotBlank()) {
            dao.deleteRecentByExternalUrl(extUrl, song.id)
        }
        dao.recordPlayedSong(
            RecentPlayedEntity(
                songId = song.id,
                playedAt = playedAt,
                titleSnapshot = song.arabicTitle.ifBlank { song.title },
                thumbnailUrl = RahmaCatalog.resolvedThumbnailUrl(song).orEmpty(),
                youtubeVideoId = ytId,
                externalUrl = extUrl,
                durationFormatted = song.durationFormatted,
                viewsCount = song.viewsCount,
                channelName = RahmaCatalog.displayChannelName(song),
                channelHandle = song.channelHandle,
                isShort = song.isShort,
                mediaType = song.mediaType
            )
        )
    }

    suspend fun deleteRecentHistoryItem(songId: String) = withContext(Dispatchers.IO) {
        dao.deleteRecentPlayed(songId)
    }

    suspend fun clearRecentHistory() = withContext(Dispatchers.IO) {
        dao.clearRecentHistory()
    }

    suspend fun updateLocalFileDuration(
        id: String,
        uriString: String,
        durationMs: Long,
        durationFormatted: String
    ) = withContext(Dispatchers.IO) {
        if (durationMs > 0L && durationFormatted.isNotBlank()) {
            dao.updateLocalFileDuration(id, uriString, durationMs, durationFormatted)
        }
    }
}
