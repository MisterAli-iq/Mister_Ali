package com.example.model

enum class AppThemeMode(val titleArabic: String, val subtitleArabic: String) {
    YOUTUBE_DARK("الوضع الداكن الرسمي", "الخلفية الداكنة الكلاسيكية مع تباين مريح"),
    AMOLED_BLACK("أسود AMOLED فاحم", "مثالي لشاشات OLED وتوفير البطارية"),
    LIGHT("الوضع الفاتح", "إضاءة نهارية واضحة وألوان مشرقة"),
    ROYAL_GOLD("الذهبي الفاخر", "تصميم فخم بلمسات ذهبية دافئة")
}

enum class AppAccentColor(val titleArabic: String, val hex: Long) {
    RED("الأحمر الرسمي", 0xFFFF0033),
    GOLD("الذهبي العراقي", 0xFFFFC107),
    BLUE("الأزرق السماوي", 0xFF2196F3),
    EMERALD("الأخضر الزمردي", 0xFF00C853),
    PURPLE("البنفسجي الملكي", 0xFF9C27B0)
}

enum class PreferredQuality(val titleArabic: String, val maxHeightPx: Int) {
    AUTO("تلقائي حسب الشبكة", 1080),
    HIGH("1080p عالية الدقة", 1080),
    MEDIUM("720p متوسطة", 720),
    STANDARD_480("480p قياسية", 480),
    LOW_360("360p عادية", 360),
    DATA_SAVER("توفير البيانات (360p)", 360)
}

enum class DefaultDownloadFormat(val key: String, val titleArabic: String) {
    ASK("اسألني دائماً", "اسألني في كل مرة"),
    FULL_VIDEO("FULL_VIDEO", "فيديو كامل (MP4)"),
    AUDIO_ONLY("AUDIO_ONLY", "صوت فقط (M4A/MP3)")
}

enum class DownloadStorageLocation(val titleArabic: String, val subtitleArabic: String) {
    APP_AND_DEVICE("التطبيق وذاكرة الهاتف (معرض/موسيقى)", "حفظ داخل التطبيق + تصدير فوري لمجلد Downloads والموسيقى"),
    APP_ONLY("ذاكرة التطبيق فقط", "توفير المساحة مع تشغيل أوفلاين من داخل التطبيق")
}

enum class VideoAspectMode(val titleArabic: String) {
    FIT("ملاءمة كاملة (بدون قص)"),
    CROP("ملء الشاشة (قص تلقائي)")
}

enum class PlayerEngineMode(val titleArabic: String) {
    EXOPLAYER("المشغل الأصلي فائق السرعة"),
    WEB_ALTERNATIVE("المشغل البديل المدمج")
}

enum class LocalMediaType(val titleArabic: String) {
    ALL("الكل"),
    VIDEO("فيديو"),
    AUDIO("صوت"),
    IMAGE("صور")
}

enum class LocalMediaSortOption(val titleArabic: String) {
    DATE_DESC("الأحدث أولاً"),
    NAME_ASC("الاسم (أ-ي)"),
    FOLDER("المجلد"),
    SIZE_DESC("الحجم (الأكبر أولاً)")
}

enum class LocalMediaDisplayMode(val titleArabic: String) {
    FILES("عرض كملفات فيديو/وسائط"),
    FOLDERS("عرض كمجلدات")
}

enum class LinkSourceType(
    val titleArabic: String,
    val hostsSummary: String,
    val defaultSourceUrl: String = ""
) {
    YOUTUBE("يوتيوب", "youtube.com, youtu.be", "https://www.youtube.com/@RahmaRiad"),
    INSTAGRAM("إنستغرام", "instagram.com", "https://www.instagram.com/rahmariadh/"),
    TIKTOK("تيك توك", "tiktok.com, vm.tiktok.com", "https://www.tiktok.com/@rahmariad?lang=ar"),
    FACEBOOK("فيسبوك", "facebook.com, fb.watch, fb.com", "https://www.facebook.com/RahmaRiadOfficial"),
    WHATSAPP("واتساب", "whatsapp.com, wa.me", "https://whatsapp.com"),
    TELEGRAM("تيليجرام", "t.me, telegram.me", "https://t.me/RahmaRiad"),
    SPOTIFY("سبوتيفاي", "spotify.com, open.spotify.com", "https://open.spotify.com/search/Rahma%20Riad"),
    APPLE_MUSIC("أبل ميوزك", "music.apple.com", "https://music.apple.com/search?term=Rahma%20Riad"),
    SOUNDCLOUD("ساوند كلاود", "soundcloud.com", "https://soundcloud.com/rahma-riad"),
    GOOGLE_NEWS("أخبار جوجل", "news.google.com", "https://news.google.com/search?q=%D8%B1%D8%AD%D9%85%D8%A9+%D8%B1%D9%8A%D8%A7%D8%B6"),
    GOOGLE_SEARCH("بحث جوجل", "google.com", "https://www.google.com/search?q=%D8%B1%D8%AD%D9%85%D8%A9+%D8%B1%D9%8A%D8%A7%D8%B6"),
    GOOGLE_CHROME("جوجل كروم", "chrome.google.com, روابط الويب", "https://www.google.com"),
    OTHER("مواقع مخصصة / أخرى", "النطاقات المخصصة وروابط البث", "");

    val key: String
        get() = name

    val subtitleArabic: String
        get() = hostsSummary

    companion object {
        val supportedPlatforms: List<LinkSourceType>
            get() = listOf(
                YOUTUBE,
                TELEGRAM,
                INSTAGRAM,
                SOUNDCLOUD
            )

        val twelvePlatforms: List<LinkSourceType>
            get() = supportedPlatforms
    }
}

data class LinkSourceConfig(
    val enabled: Boolean = true,
    val quality: PreferredQuality = PreferredQuality.HIGH,
    val autoPlay: Boolean = true,
    val allowDownload: Boolean = true,
    val targetCategory: SongCategory = SongCategory.IMPORTED,
    val mediaType: LocalMediaType = LocalMediaType.ALL,
    val customUrl: String = ""
) {
    fun effectiveUrl(type: LinkSourceType): String =
        customUrl.trim().ifBlank { type.defaultSourceUrl }
}

fun defaultLinkSourceConfigs(): Map<LinkSourceType, LinkSourceConfig> = mapOf(
    LinkSourceType.YOUTUBE to LinkSourceConfig(enabled = true, quality = PreferredQuality.HIGH, autoPlay = true, allowDownload = true, targetCategory = SongCategory.LATEST, mediaType = LocalMediaType.ALL),
    LinkSourceType.TELEGRAM to LinkSourceConfig(enabled = true, quality = PreferredQuality.HIGH, autoPlay = true, allowDownload = true, targetCategory = SongCategory.IMPORTED, mediaType = LocalMediaType.ALL),
    LinkSourceType.INSTAGRAM to LinkSourceConfig(enabled = true, quality = PreferredQuality.HIGH, autoPlay = true, allowDownload = true, targetCategory = SongCategory.REELS, mediaType = LocalMediaType.ALL),
    LinkSourceType.SOUNDCLOUD to LinkSourceConfig(enabled = true, quality = PreferredQuality.HIGH, autoPlay = true, allowDownload = true, targetCategory = SongCategory.IMPORTED, mediaType = LocalMediaType.ALL),
    LinkSourceType.OTHER to LinkSourceConfig(enabled = true, quality = PreferredQuality.MEDIUM, autoPlay = true, allowDownload = true, targetCategory = SongCategory.IMPORTED, mediaType = LocalMediaType.ALL)
)

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.YOUTUBE_DARK,
    val accentColor: AppAccentColor = AppAccentColor.RED,
    val showLocalDeviceFiles: Boolean = true,
    val showOfficialChannelOnly: Boolean = false,
    val autoPlayNext: Boolean = true,
    val autoRepeat: Boolean = false,
    val rememberPlaybackPosition: Boolean = true,
    val lyricsSyncEnabled: Boolean = true,
    val preferredQuality: PreferredQuality = PreferredQuality.HIGH,
    val defaultDownloadType: String = "ASK", // ASK, AUDIO_ONLY, FULL_VIDEO
    val downloadQuality: PreferredQuality = PreferredQuality.HIGH,
    val downloadStorageLocation: DownloadStorageLocation = DownloadStorageLocation.APP_AND_DEVICE,
    val downloadOverWifiOnly: Boolean = false,
    val autoRetryDownload: Boolean = true,
    val defaultVideoMode: Boolean = true,
    val defaultPlaybackSpeed: Float = 1.0f,
    val videoAspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val silentWebFallbackEnabled: Boolean = true,
    val newReleasesNotification: Boolean = true,
    val vibrateOnNotification: Boolean = true,
    val syncReleasesAutomatically: Boolean = true,
    val sleepTimerMinutes: Int = 0, // 0 means Off
    val isGridView: Boolean = false,
    val isDownloadsGridView: Boolean = false,
    val hideCategoriesBar: Boolean = false,
    val hiddenCategories: Set<SongCategory> = emptySet(),
    val linkSources: Map<LinkSourceType, LinkSourceConfig> = defaultLinkSourceConfigs(),
    val externalLinksConfig: LinkSourceConfig = LinkSourceConfig(
        enabled = true,
        quality = PreferredQuality.MEDIUM,
        autoPlay = true,
        allowDownload = true,
        targetCategory = SongCategory.IMPORTED,
        mediaType = LocalMediaType.ALL
    ),
    val customLinkDomains: List<String> = emptyList(),
    val grantedLocalFolderUris: List<String> = emptyList(),
    val showLocalMediaInHomeFeed: Boolean = true,
    val localMediaDisplayMode: LocalMediaDisplayMode = LocalMediaDisplayMode.FILES,
    val showReelsInHome: Boolean = true,
    val showReelsCount: Boolean = true,
    val aiSearchEnabled: Boolean = true,
    val globalOpenSearchEnabled: Boolean = false,
    val hideShortsCategoriesBar: Boolean = false,
    val hiddenShortsCategories: Set<ReelFilter> = emptySet(),
    val showShortsSourceFilterButton: Boolean = true,
    val showShortsSearchButton: Boolean = true,
    val showShortsAutoScrollButton: Boolean = true,
    val showShortsHideControlsButton: Boolean = true,
    val showShortsLikeButton: Boolean = true,
    val showShortsCommentButton: Boolean = true,
    val showShortsShareButton: Boolean = true,
    val showShortsSaveButton: Boolean = true,
    val showShortsExternalLinkButton: Boolean = true
) {
    val pushNotificationsEnabled: Boolean
        get() = newReleasesNotification

    val externalLinksEnabled: Boolean
        get() = externalLinksConfig.enabled

    val customSourceConfig: LinkSourceConfig
        get() = configFor(LinkSourceType.OTHER)

    val allLinkSourcesEnabled: Boolean
        get() = LinkSourceType.twelvePlatforms.all { linkSources[it]?.enabled != false } &&
            externalLinksConfig.enabled

    fun configFor(type: LinkSourceType): LinkSourceConfig =
        linkSources[type] ?: LinkSourceConfig()

    fun isCategoryVisible(category: SongCategory): Boolean =
        category == SongCategory.ALL || category !in hiddenCategories

    fun isShortsCategoryVisible(filter: ReelFilter): Boolean =
        filter == ReelFilter.ALL || filter !in hiddenShortsCategories
}
