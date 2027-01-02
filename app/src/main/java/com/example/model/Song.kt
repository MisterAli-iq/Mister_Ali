package com.example.model

import androidx.compose.runtime.Immutable

enum class SongCategory(val displayName: String) {
    ALL("الكل"),
    FEATURED("أغاني مميزة"),
    LATEST("أحدث الأعمال"),
    CONCERTS("حفلات ومهرجانات"),
    MUSIC_VIDEO("فيديو كليب"),
    REELS("ريلز وشورتس"),
    IMPORTED("روابطي المستوردة"),
    LOCAL_MEDIA("الوسائط المحلية");

    val titleArabic: String
        get() = displayName

    fun displayTitle(basimMode: Boolean): String {
        if (!basimMode) return displayName
        return when (this) {
            FEATURED -> "قصائد مميزة"
            LATEST -> "أحدث القصائد"
            MUSIC_VIDEO -> "قصائد مرئية"
            else -> displayName.replace("أغاني", "قصائد")
        }
    }

    fun searchTagQuery(
        rahmaRiadPriority: Boolean = false,
        basimKarbalaiPriority: Boolean = false
    ): String? = when (this) {
        ALL -> null
        FEATURED -> when {
            basimKarbalaiPriority -> "قصائد مميزة باسم الكربلائي"
            rahmaRiadPriority -> "أغاني مميزة للفنانة رحمة رياض"
            else -> "أغاني مميزة"
        }
        LATEST -> when {
            basimKarbalaiPriority -> "أحدث قصائد باسم الكربلائي"
            rahmaRiadPriority -> "أحدث أعمال الفنانة رحمة رياض"
            else -> "أحدث الأعمال والأغاني"
        }
        CONCERTS -> when {
            basimKarbalaiPriority -> null
            rahmaRiadPriority -> "حفلات الفنانة رحمة رياض"
            else -> "حفلات ومهرجانات"
        }
        MUSIC_VIDEO -> when {
            basimKarbalaiPriority -> "قصائد مرئية باسم الكربلائي"
            rahmaRiadPriority -> "فيديو كليب الفنانة رحمة رياض"
            else -> "فيديو كليب"
        }
        REELS -> when {
            basimKarbalaiPriority -> "مقاطع قصيرة باسم الكربلائي"
            rahmaRiadPriority -> "ريلز وشورتس الفنانة رحمة رياض"
            else -> "ريلز وشورتس"
        }
        IMPORTED -> null
        LOCAL_MEDIA -> null
    }

    companion object {
        fun fromStoredName(raw: String?): SongCategory {
            if (raw.isNullOrBlank()) return LATEST
            if (raw.equals("CLIPS", ignoreCase = true)) return MUSIC_VIDEO
            return runCatching { valueOf(raw.trim()) }.getOrDefault(LATEST)
        }
    }
}

enum class BasimSuggestionTopic(
    val labelArabic: String,
    val searchQuery: String
) {
    LATMIYAT("لطميات", "لطميات باسم الكربلائي"),
    QASAID("قصائد", "قصائد باسم الكربلائي"),
    MAJALIS("مجالس", "مجالس حسينية باسم الكربلائي"),
    ADIYAH("أدعية", "أدعية وزيارات باسم الكربلائي"),
    ANASHEED("أناشيد", "أناشيد إسلامية دينية"),
    RAWADEED("رواديد", "رواديد حسينيين لطميات وقصائد")
}

enum class SongSortOption(val displayName: String) {
    DEFAULT("الاقتراحات الأكثر تطابقاً"),
    MOST_VIEWED("الأكثر مشاهدة"),
    MOST_LIKED("الأكثر إعجاباً"),
    LATEST("الأحدث"),
    OLDEST("الأقدم")
}

enum class DownloadType(val titleArabic: String) {
    FULL_VIDEO("فيديو كامل"),
    AUDIO_ONLY("صوت فقط")
}

enum class DownloadStatus(val titleArabic: String) {
    DOWNLOADING("جاري"),
    PAUSED("متوقف مؤقتاً"),
    COMPLETED("مكتمل"),
    FAILED("فاشل");

    companion object {
        fun fromStored(raw: String?): DownloadStatus =
            runCatching { valueOf(raw?.trim().orEmpty()) }.getOrDefault(COMPLETED)
    }
}

@Immutable
data class DownloadedMedia(
    val id: String,
    val songId: String,
    val title: String,
    val downloadType: DownloadType,
    val fileSizeFormatted: String,
    val downloadedAt: Long,
    val durationFormatted: String,
    val localFilePath: String,
    val status: DownloadStatus = DownloadStatus.COMPLETED,
    val progressPercent: Int = 100,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val sourceUrl: String = "",
    val youtubeVideoId: String = "",
    val thumbnailUrl: String = "",
    val thumbnailLocalPath: String = "",
    val downloadQuality: String = "HIGH",
    val errorMessage: String = "",
    val isShort: Boolean = false,
    val channelName: String = "",
    val folderName: String = "",
    val isCloudOnly: Boolean = false,
    val cloudDownloadKey: String = "",
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val frameRateFps: Float = 0f
) {
    val isPortraitVideo: Boolean
        get() = downloadType != DownloadType.AUDIO_ONLY && widthPx > 0 && heightPx > widthPx
}

@Immutable
data class DownloadProgressUpdate(
    val songId: String,
    val title: String,
    val downloadType: DownloadType,
    val percent: Int,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val isPaused: Boolean = false,
    val localFilePath: String = "",
    val downloadId: String = "",
    val status: DownloadStatus = if (isPaused) DownloadStatus.PAUSED else DownloadStatus.DOWNLOADING,
    val errorMessage: String = ""
)

@Immutable
data class DownloadProgressState(
    val song: Song,
    val downloadType: DownloadType,
    val percent: Int,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val isPaused: Boolean = false,
    val downloadId: String = "",
    val status: DownloadStatus = if (isPaused) DownloadStatus.PAUSED else DownloadStatus.DOWNLOADING,
    val errorMessage: String = ""
) {
    val speedFormatted: String
        get() = when {
            status == DownloadStatus.FAILED -> "فشل التنزيل"
            status == DownloadStatus.PAUSED || isPaused -> "متوقف مؤقتاً"
            status == DownloadStatus.COMPLETED -> "مكتمل"
            speedBytesPerSec >= 1024L * 1024L -> String.format("%.1f MB/s", speedBytesPerSec / (1024.0 * 1024.0))
            speedBytesPerSec >= 1024L -> "${speedBytesPerSec / 1024L} KB/s"
            speedBytesPerSec > 0L -> "$speedBytesPerSec B/s"
            else -> "جارٍ التحضير..."
        }

    val sizeProgressFormatted: String
        get() {
            val dlText = formatBytesCompact(downloadedBytes)
            return if (totalBytes > 0L) "$dlText / ${formatBytesCompact(totalBytes)}" else dlText
        }

    val remainingTimeFormatted: String
        get() {
            if (status == DownloadStatus.COMPLETED) return "مكتمل"
            if (status == DownloadStatus.PAUSED || isPaused) return "متوقف مؤقتاً"
            if (status == DownloadStatus.FAILED) return "متوقف"
            if (totalBytes <= 0L || downloadedBytes >= totalBytes || speedBytesPerSec <= 0L) {
                return "جارٍ الحساب..."
            }
            val remainingBytes = (totalBytes - downloadedBytes).coerceAtLeast(0L)
            val remainingSeconds = (remainingBytes / speedBytesPerSec).coerceAtLeast(1L)
            return formatEtaSeconds(remainingSeconds)
        }

    companion object {
        fun formatBytesCompact(bytes: Long): String {
            if (bytes <= 0L) return "0 KB"
            val mb = bytes / (1024.0 * 1024.0)
            return if (mb >= 1.0) String.format("%.1f MB", mb) else "${(bytes / 1024L).coerceAtLeast(1L)} KB"
        }

        fun formatEtaSeconds(totalSeconds: Long): String {
            if (totalSeconds <= 0L) return "أقل من ثانية"
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return when {
                hours > 0L -> "${hours} س ${minutes} د"
                minutes > 0L -> "${minutes} د ${seconds} ث"
                else -> "${seconds} ث"
            }
        }
    }
}

@Immutable
data class Song(
    val id: String,
    val title: String,
    val arabicTitle: String,
    val category: SongCategory = SongCategory.ALL,
    val durationSeconds: Int = 0,
    val durationFormatted: String = "",
    val viewsCount: String = "",
    val likesCount: String = "",
    val releaseYear: String = "",
    val description: String = "",
    val lyrics: String = "",
    val composer: String = "",
    val lyricist: String = "",
    val isNewRelease: Boolean = false,
    val isFeatured: Boolean = false,
    val isVideoAvailable: Boolean = true,
    val youtubeVideoId: String = "",
    val thumbnailUrl: String? = null,
    val thumbnailLocalPath: String = "",
    val channelAvatarUrl: String? = null,
    val sourcePlatform: String = "",
    val publishDate: String = "",
    val externalUrl: String? = null,
    val resolvedStreamUrl: String? = null,
    val localFilePath: String? = null,
    val isShort: Boolean = false,
    val isUserImported: Boolean = false,
    val channelHandle: String = "",
    val mediaType: String = "VIDEO",
    val album: String = "سنجل",
    val gradientStartHex: Long = 0xFF2B0810L,
    val gradientEndHex: Long = 0xFF0F0F0FL,
    val channelId: String = "",
    val channelSubscribersCount: String = "",
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val dislikesCount: String = "",
    val isUpcomingPremiere: Boolean = false,
    val premiereStartTimeMs: Long = 0L
) {
    val isShortReel: Boolean
        get() = isShort

    val isCountdownPremierePending: Boolean
        get() = isUpcomingPremiere && (premiereStartTimeMs <= 0L || premiereStartTimeMs > System.currentTimeMillis())

    val isPortraitVideo: Boolean
        get() {
            if (mediaType.equals("AUDIO", ignoreCase = true)) return false
            if (widthPx > 0 && heightPx > widthPx) return true
            return isShort ||
                category == SongCategory.REELS ||
                externalUrl?.contains("/shorts/", ignoreCase = true) == true ||
                externalUrl?.contains("/reel/", ignoreCase = true) == true ||
                externalUrl?.contains("/reels/", ignoreCase = true) == true
        }
}

fun formatActionCountOnly(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.isNotBlank() && trimmed.any { it.isDigit() }) trimmed else ""
}

@Immutable
data class RahmaReel(
    val id: String,
    val title: String,
    val caption: String = "",
    val sourceUrl: String = "",
    val youtubeVideoId: String = "",
    val thumbnailUrl: String? = null,
    val channelAvatarUrl: String? = null,
    val resolvedStreamUrl: String? = null,
    val platformLabel: String = "",
    val songTitle: String = "",
    val dateText: String = "",
    val initialLikes: Int = 0,
    val isUserImported: Boolean = false,
    val tags: List<String> = emptyList(),
    val channelHandle: String = "",
    val viewsCount: String = "",
    val gradientStartHex: Long = 0xFF2B0810L,
    val gradientEndHex: Long = 0xFF0F0F0FL,
    val likesCountText: String = "",
    val channelId: String = "",
    val channelSubscribersCount: String = "",
    val dislikesCountText: String = "",
    val durationSeconds: Int = 0
)

enum class ReelFilter(val displayName: String) {
    ALL("الكل"),
    OFFICIAL("الرسمية"),
    INSTAGRAM("إنستغرام"),
    TIKTOK("تيك توك"),
    IMPORTED("المستوردة"),
    SAVED("المحفوظة")
}

@Immutable
data class ReelComment(
    val id: String,
    val reelId: String,
    val authorName: String,
    val text: String,
    val timeAgo: String = "الآن",
    val authorAvatarUrl: String? = null,
    val likesCountText: String = "",
    val isFromYouTube: Boolean = false
)

@Immutable
data class YouTubeChannelSummary(
    val channelId: String,
    val title: String,
    val handle: String = "",
    val avatarUrl: String? = null,
    val subscriberCountText: String = "",
    val videoCountText: String = "",
    val viewCountText: String = "",
    val subscriptionId: String = "",
    val uploadsPlaylistId: String = ""
)

@Immutable
data class AppNotification(
    val id: String,
    val songId: String? = null,
    val title: String,
    val message: String,
    val timestamp: String,
    val isRead: Boolean = false,
    val isNewRelease: Boolean = true,
    val thumbnailUrl: String? = null,
    val linkedUrl: String? = null
)

@Immutable
data class RecentPlayedItem(
    val song: Song,
    val playedAt: Long
)

@Immutable
data class AppUser(
    val name: String,
    val email: String,
    val isGuest: Boolean = false
)

@Immutable
data class ChannelPlaylist(
    val id: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val videoCountText: String = "",
    val videoCount: Int = 0,
    val channelId: String = "",
    val channelTitle: String = "",
    val channelHandle: String = "",
    val description: String = "",
    val firstVideoId: String = ""
)

enum class ChannelVideoSortMode(val titleArabic: String) {
    NEWEST("الأحدث"),
    OLDEST("الأقدم"),
    POPULAR("حسب المشاهدة")
}

enum class ChannelVideoLayoutMode(val titleArabic: String) {
    LIST("عرض القائمة"),
    GRID("عرض الشبكة")
}

@Immutable
data class PublisherChannelPageData(
    val channelId: String = "",
    val title: String = "",
    val handle: String = "",
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val subscriberCountText: String = "",
    val videosCountText: String = "",
    val totalVideosCount: Int? = null,
    val totalReelsCount: Int? = null,
    val totalPlaylistsCount: Int? = null,
    val description: String = "",
    val isOfficial: Boolean = false,
    val videos: List<Song> = emptyList(),
    val videosContinuationToken: String? = null,
    val reels: List<Song> = emptyList(),
    val reelsContinuationToken: String? = null,
    val newestVideosContinuationToken: String? = null,
    val popularVideosContinuationToken: String? = null,
    val oldestVideosContinuationToken: String? = null,
    val newestReelsContinuationToken: String? = null,
    val popularReelsContinuationToken: String? = null,
    val oldestReelsContinuationToken: String? = null,
    val playlists: List<ChannelPlaylist> = emptyList(),
    val playlistsContinuationToken: String? = null
)

enum class YouTubeSearchTargetType(val labelArabic: String) {
    VIDEOS("فيديوهات"),
    CHANNELS("قنوات"),
    PLAYLISTS("قوائم تشغيل")
}

enum class SearchResultSortMode(val titleArabic: String) {
    MOST_RELEVANT("الاقتراحات الأكثر تطابقاً"),
    NEWEST("الأحدث"),
    OLDEST("الأقدم"),
    MOST_VIEWED("الأكثر مشاهدة")
}

@Immutable
data class SearchSuggestionItem(
    val query: String,
    val isFromHistory: Boolean,
    val isTrending: Boolean = false
)

