package com.example.addons

import androidx.compose.ui.graphics.Color
import com.example.data.DownloadFolderManager
import com.example.data.DownloadedVideoRecognizer
import com.example.data.local.LocalFileEntity
import com.example.model.DownloadType
import com.example.model.DownloadedMedia

enum class AddonCategory(val titleArabic: String) {
    ALL("الكل"),
    VIDEO_MONTAGE("المونتاج والفيديو"),
    AUDIO("الصوت والموسيقى"),
    FILES_PRIVACY("الخصوصية والتنظيف")
}

enum class AppAddonId(
    val key: String,
    val titleArabic: String,
    val shortTitleArabic: String,
    val subtitleArabic: String,
    val category: AddonCategory,
    val badgeArabic: String,
    val version: String,
    val moduleSizeLabel: String,
    val isolatedProcessName: String,
    val accentStartHex: Long,
    val accentEndHex: Long,
    val featuresArabic: List<String>,
    val isExclusivePro: Boolean = false,
    val mergedIntoKey: String? = null,
    val isComingSoon: Boolean = false
) {
    AUDIO_STUDIO(
        key = "audio_studio",
        titleArabic = "استوديو الصوت وتحويل MP3",
        shortTitleArabic = "استوديو الصوت",
        subtitleArabic = "مدمج داخل استوديو المونتاج والتصميم الاحترافي لتحويل الفيديوهات إلى MP3 وقص الصوت بدقة.",
        category = AddonCategory.AUDIO,
        badgeArabic = "مدمج",
        version = "4.0",
        moduleSizeLabel = "مدمج",
        isolatedProcessName = ":addon_montage",
        accentStartHex = 0xFFEC4899,
        accentEndHex = 0xFF8B5CF6,
        featuresArabic = listOf(
            "تحويل الفيديو إلى صوت عالي الجودة (M4A / MP3)",
            "قص وتقطيع المقاطع الصوتية بدقة الثانية",
            "حفظ مباشر في مكتبة الصوت والتنزيلات",
            "معاينة فورية لشكل الموجة الصوتية"
        ),
        mergedIntoKey = "pro_montage_studio",
        isComingSoon = true
    ),
    AUDIO_EQUALIZER(
        key = "audio_equalizer",
        titleArabic = "المعادل الصوتي الاحترافي",
        shortTitleArabic = "المعادل الصوتي",
        subtitleArabic = "معادل 5 ترددات متكامل مع تعزيز البيس، الصوت المحيطي ثلاثي الأبعاد، وقوالب صوتية جاهزة.",
        category = AddonCategory.AUDIO,
        badgeArabic = "صوت محيطي",
        version = "3.0",
        moduleSizeLabel = "حزمة محلية",
        isolatedProcessName = ":addon_equalizer",
        accentStartHex = 0xFF06B6D4,
        accentEndHex = 0xFF3B82F6,
        featuresArabic = listOf(
            "التحكم الدقيق في 5 نطاقات تردد صوتية",
            "تعزيز البيس (Bass Boost) ومضخّم الصوت بمرونة كاملة",
            "قوالب صوتية احترافية (سينما، روك، بوب، كلاسيك، مخصص)",
            "حفظ تلقائي وتطبيق فوري أثناء تشغيل الفيديو والصوت"
        )
    ),
    VIDEO_EDITOR(
        key = "video_editor",
        titleArabic = "محرر وقص الفيديو السريع",
        shortTitleArabic = "قص الفيديو",
        subtitleArabic = "مدمج داخل استوديو المونتاج والتصميم الاحترافي لقص وتقطيع الفيديوهات بدون فقدان جودة.",
        category = AddonCategory.VIDEO_MONTAGE,
        badgeArabic = "مدمج",
        version = "4.0",
        moduleSizeLabel = "مدمج",
        isolatedProcessName = ":addon_montage",
        accentStartHex = 0xFF10B981,
        accentEndHex = 0xFF0D9488,
        featuresArabic = listOf(
            "قص بداية ونهاية الفيديو بدقة بدون إعادة ضغط",
            "خيار كتم الصوت لإنتاج مقطع صامت",
            "تصدير وحفظ تلقائي في التنزيلات",
            "مناسب للمشاركة السريعة والحالات"
        ),
        mergedIntoKey = "pro_montage_studio",
        isComingSoon = true
    ),
    PRIVATE_VAULT(
        key = "private_vault",
        titleArabic = "الخزنة المخفية الآمنة",
        shortTitleArabic = "الخزنة المخفية",
        subtitleArabic = "إخفاء الفيديوهات والملفات الصوتية الخاصة داخل خزنة مشفّرة برمز قفل PIN مع استعادة فورية.",
        category = AddonCategory.FILES_PRIVACY,
        badgeArabic = "خصوصية",
        version = "1.8",
        moduleSizeLabel = "حزمة محلية",
        isolatedProcessName = ":addon_vault",
        accentStartHex = 0xFFF59E0B,
        accentEndHex = 0xFFEA580C,
        featuresArabic = listOf(
            "إخفاء أي فيديو أو صوت عن المعرض والتطبيقات الأخرى",
            "حماية برمز قفل PIN مشفر محلياً",
            "تشغيل الملفات المخفية داخل الخزنة مباشرة",
            "إظهار واستعادة أي ملف في أي وقت"
        )
    ),
    PRO_MONTAGE_STUDIO(
        key = "pro_montage_studio",
        titleArabic = "استوديو المونتاج والتصميم الاحترافي",
        shortTitleArabic = "المونتاج والتصميم",
        subtitleArabic = "استوديو شامل 3 في 1: مونتاج وتصميم متعدد المسارات، محرر وقص الفيديو السريع، واستوديو الصوت وتحويل MP3 في عملية مستقلة معزولة.",
        category = AddonCategory.VIDEO_MONTAGE,
        badgeArabic = "شامل PRO",
        version = "4.0",
        moduleSizeLabel = "حزمة محلية",
        isolatedProcessName = ":addon_montage",
        accentStartHex = 0xFF7C3AED,
        accentEndHex = 0xFFDB2777,
        featuresArabic = listOf(
            "مونتاج متعدد المسارات: قص وتقسيم، نصوص عربية متحركة، فلاتر ألوان، صورة الغلاف وتصدير حتى 4K بدون علامة مائية",
            "محرر وقص الفيديو السريع بدون إعادة ضغط مع كتم الصوت والحفظ المباشر",
            "استوديو الصوت وتحويل أي فيديو إلى MP3 / M4A مع قص المقاطع الصوتية بدقة",
            "يعمل في عملية مستقلة ومعزولة تماماً عن المشغّل والتطبيق"
        ),
        isExclusivePro = true,
        isComingSoon = true
    ),
    SMART_STORAGE_CLEANER(
        key = "smart_storage_cleaner",
        titleArabic = "المنظّف الذكي للمساحة",
        shortTitleArabic = "المنظّف الذكي",
        subtitleArabic = "اكتشاف الفيديوهات المكررة والملفات الكبيرة جداً وتنظيف الكاش بنقرة واحدة لتوفير مساحة الهاتف.",
        category = AddonCategory.FILES_PRIVACY,
        badgeArabic = "مساحة إضافية",
        version = "1.0",
        moduleSizeLabel = "حزمة محلية",
        isolatedProcessName = ":addon_cleaner",
        accentStartHex = 0xFF059669,
        accentEndHex = 0xFF0EA5E9,
        featuresArabic = listOf(
            "فحص ذكي للملفات المكررة مع حماية النسخة الأصلية تلقائياً",
            "فرز أكبر الفيديوهات والملفات حجماً للتحكم بمساحة التخزين",
            "تنظيف كاش الصور والبث والمصغّرات بنقرة واحدة مع عرض المساحة المحرّرة",
            "آمن 100% ويعمل في عملية معزولة عن المشغّل"
        )
    );

    val accentStartColor: Color get() = Color(accentStartHex)
    val accentEndColor: Color get() = Color(accentEndHex)
    val mergedInto: AppAddonId? get() = mergedIntoKey?.let { fromKey(it) }
    val canonicalAddon: AppAddonId get() = mergedInto ?: this
    val isShownInStore: Boolean get() = mergedIntoKey == null

    fun matchesCategory(filter: AddonCategory): Boolean = when (filter) {
        AddonCategory.ALL -> true
        AddonCategory.AUDIO -> category == AddonCategory.AUDIO || this == PRO_MONTAGE_STUDIO
        else -> category == filter
    }

    companion object {
        val storeEntries: List<AppAddonId>
            get() = entries.filter { it.isShownInStore }

        val availableStoreEntries: List<AppAddonId>
            get() = storeEntries.filterNot { it.isComingSoon }

        fun fromKey(key: String?): AppAddonId? = entries.firstOrNull { it.key == key }
    }
}

data class AddonState(
    val id: AppAddonId,
    val isInstalled: Boolean = false,
    val isEnabled: Boolean = false,
    val installedAt: Long = 0L,
    val installedPayloadBytes: Long = 0L,
    val actualDiskBytes: Long = 0L,
    val manifestSha256: String = "",
    val installDurationMs: Long = 0L,
    val filesCount: Int = 0
) {
    val isActive: Boolean get() = isInstalled && isEnabled
}

data class AddonInstallProgress(
    val addonId: AppAddonId,
    val bytesWritten: Long,
    val totalBytes: Long,
    val phaseArabic: String,
    val speedBytesPerSec: Long = 0L
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesWritten.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val percent: Int
        get() = (fraction * 100f).toInt().coerceIn(0, 100)
}

enum class VaultOpenMethod(
    val key: String,
    val titleArabic: String,
    val shortLabelArabic: String,
    val descriptionArabic: String
) {
    TOP_BUTTON(
        key = "top_button",
        titleArabic = "زر بالأعلى",
        shortLabelArabic = "زر علوي",
        descriptionArabic = "إظهار زر الخزنة مباشرة أعلى التنزيلات والملفات المحلية"
    ),
    CONTINUOUS_PULL_DOWN(
        key = "continuous_pull_down",
        titleArabic = "التمرير المستمر للأسفل",
        shortLabelArabic = "تمرير للأسفل",
        descriptionArabic = "إخفاء الزر وفتح الخزنة بالسحب المستمر للأسفل من أعلى الشاشة"
    ),
    TWO_FINGER_SPREAD_CENTER(
        key = "two_finger_spread_center",
        titleArabic = "توسيع بإصبعين بالمنتصف",
        shortLabelArabic = "توسيع بإصبعين",
        descriptionArabic = "إخفاء الزر وفتح الخزنة بتوسيع الشاشة بإصبعين في المنتصف"
    );

    companion object {
        fun fromKey(key: String?): VaultOpenMethod =
            entries.firstOrNull { it.key == key } ?: TOP_BUTTON
    }
}

enum class MediaSourceOrigin {
    DOWNLOADS,
    LOCAL_FILES
}

data class MediaTargetItem(
    val id: String,
    val title: String,
    val uriString: String,
    val localFilePath: String,
    val mediaType: String, // "VIDEO" or "AUDIO"
    val durationMs: Long,
    val durationFormatted: String,
    val fileSizeBytes: Long,
    val fileSizeFormatted: String,
    val channelName: String,
    val folderName: String,
    val thumbnailPath: String,
    val thumbnailUrl: String,
    val youtubeVideoId: String,
    val sourceOrigin: MediaSourceOrigin,
    val dateModifiedMs: Long
) {
    val isAudio: Boolean get() = mediaType.equals("AUDIO", ignoreCase = true)
    val cleanTitle: String get() = DownloadFolderManager.cleanRecognizedVideoTitle(title).ifBlank { title }
    val cleanChannelName: String get() = DownloadedVideoRecognizer.sanitizeChannelName(channelName)

    companion object {
        fun fromDownloadedMedia(item: DownloadedMedia): MediaTargetItem {
            val durSec = DownloadFolderManager.parseDurationToSeconds(item.durationFormatted)
            return MediaTargetItem(
                id = item.id,
                title = DownloadFolderManager.cleanRecognizedVideoTitle(item.title).ifBlank { item.title },
                uriString = DownloadFolderManager.toPlayableUriString(item.localFilePath).ifBlank { item.sourceUrl },
                localFilePath = item.localFilePath,
                mediaType = if (item.downloadType == DownloadType.AUDIO_ONLY) "AUDIO" else "VIDEO",
                durationMs = durSec * 1000L,
                durationFormatted = item.durationFormatted,
                fileSizeBytes = item.totalBytes.takeIf { it > 0L } ?: item.downloadedBytes,
                fileSizeFormatted = item.fileSizeFormatted,
                channelName = DownloadedVideoRecognizer.sanitizeChannelName(item.channelName),
                folderName = item.folderName,
                thumbnailPath = item.thumbnailLocalPath,
                thumbnailUrl = item.thumbnailUrl,
                youtubeVideoId = item.youtubeVideoId,
                sourceOrigin = MediaSourceOrigin.DOWNLOADS,
                dateModifiedMs = item.downloadedAt
            )
        }

        fun fromLocalFile(file: LocalFileEntity): MediaTargetItem {
            return MediaTargetItem(
                id = file.id,
                title = DownloadFolderManager.cleanRecognizedVideoTitle(file.displayName).ifBlank { file.displayName },
                uriString = file.uriString,
                localFilePath = file.folderPath.takeIf { it.startsWith("/") } ?: file.uriString,
                mediaType = if (file.mediaType.equals("AUDIO", ignoreCase = true)) "AUDIO" else "VIDEO",
                durationMs = file.durationMs,
                durationFormatted = file.durationFormatted,
                fileSizeBytes = file.sizeBytes,
                fileSizeFormatted = file.sizeFormatted,
                channelName = DownloadedVideoRecognizer.sanitizeChannelName(file.publisherName),
                folderName = file.folderName,
                thumbnailPath = file.thumbnailLocalPath,
                thumbnailUrl = "",
                youtubeVideoId = "",
                sourceOrigin = MediaSourceOrigin.LOCAL_FILES,
                dateModifiedMs = if (file.dateModified > 0L) file.dateModified else file.addedAt
            )
        }

        fun fromSong(song: com.example.model.Song): MediaTargetItem {
            val rawLocalPath = song.localFilePath.orEmpty()
            val playableUri = DownloadFolderManager.toPlayableUriString(rawLocalPath)
                .ifBlank { song.resolvedStreamUrl.orEmpty() }
                .ifBlank { song.externalUrl.orEmpty() }
            return MediaTargetItem(
                id = song.id,
                title = DownloadFolderManager.cleanRecognizedVideoTitle(song.arabicTitle).ifBlank { song.arabicTitle },
                uriString = playableUri,
                localFilePath = rawLocalPath.ifBlank { playableUri },
                mediaType = if (song.mediaType.equals("AUDIO", ignoreCase = true)) "AUDIO" else "VIDEO",
                durationMs = (song.durationSeconds.toLong() * 1000L).coerceAtLeast(0L),
                durationFormatted = song.durationFormatted,
                fileSizeBytes = 0L,
                fileSizeFormatted = "",
                channelName = DownloadedVideoRecognizer.sanitizeChannelName(song.composer),
                folderName = song.lyricist,
                thumbnailPath = song.thumbnailLocalPath,
                thumbnailUrl = song.thumbnailUrl.orEmpty(),
                youtubeVideoId = song.youtubeVideoId,
                sourceOrigin = if (song.id.startsWith("local_")) MediaSourceOrigin.LOCAL_FILES else MediaSourceOrigin.DOWNLOADS,
                dateModifiedMs = System.currentTimeMillis()
            )
        }
    }
}

data class MediaDetailedInfo(
    val title: String,
    val channelName: String,
    val mediaType: String,
    val mimeType: String,
    val resolutionLabel: String,
    val widthPx: Int,
    val heightPx: Int,
    val durationFormatted: String,
    val durationMs: Long,
    val fileSizeFormatted: String,
    val bitrateFormatted: String,
    val frameRateFormatted: String,
    val folderName: String,
    val storagePath: String,
    val dateFormatted: String
)

data class VaultMediaItem(
    val id: String,
    val originalId: String,
    val title: String,
    val channelName: String,
    val mediaType: String,
    val durationMs: Long,
    val durationFormatted: String,
    val fileSizeBytes: Long,
    val fileSizeFormatted: String,
    val vaultFilePath: String,
    val thumbnailPath: String,
    val youtubeVideoId: String,
    val sourceOrigin: MediaSourceOrigin,
    val hiddenAtMs: Long
)

enum class MontageFilterPreset(
    val key: String,
    val titleArabic: String,
    val accentHex: Long
) {
    ORIGINAL("original", "أصلي", 0xFF64748B),
    CINEMATIC("cinematic", "سينمائي", 0xFF0EA5E9),
    WARM_GOLD("warm_gold", "دافئ ذهبي", 0xFFF59E0B),
    COOL_TEAL("cool_teal", "بارد ليلي", 0xFF06B6D4),
    NOIR_BW("noir_bw", "أبيض وأسود", 0xFF94A3B8),
    VINTAGE("vintage", "فينتاج", 0xFFD97706),
    VIVID_POP("vivid_pop", "ألوان حية", 0xFFEC4899)
}

enum class MontageAspectPreset(val key: String, val titleArabic: String, val ratio: Float?) {
    ORIGINAL("original", "أصلي", null),
    LANDSCAPE_16_9("16_9", "16:9 عريض", 16f / 9f),
    REELS_9_16("9_16", "9:16 ريلز", 9f / 16f),
    SQUARE_1_1("1_1", "1:1 مربع", 1f)
}

enum class MontageExportResolution(val key: String, val titleArabic: String, val targetHeightPx: Int) {
    FULL_HD_1080("1080p", "1080p عالية جداً", 1080),
    HD_720("720p", "720p متوازنة", 720),
    COMPACT_480("480p", "480p مضغوطة", 480)
}

enum class MontageTextPosition(val key: String, val titleArabic: String, val normalizedY: Float) {
    TOP("top", "الأعلى", 0.78f),
    CENTER("center", "المنتصف", 0.0f),
    BOTTOM("bottom", "الأسفل", -0.78f)
}

data class ProMontageConfig(
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val filterPreset: MontageFilterPreset = MontageFilterPreset.ORIGINAL,
    val brightness: Float = 0f,     // -0.4f .. +0.4f
    val contrast: Float = 0f,       // -0.4f .. +0.6f
    val saturation: Float = 0f,     // -1.0f .. +0.8f
    val speed: Float = 1.0f,        // 0.5f .. 2.0f
    val aspectPreset: MontageAspectPreset = MontageAspectPreset.ORIGINAL,
    val exportResolution: MontageExportResolution = MontageExportResolution.HD_720,
    val overlayText: String = "",
    val overlayColorHex: Long = 0xFFFFFFFF,
    val overlayPosition: MontageTextPosition = MontageTextPosition.BOTTOM,
    val overlayFontScale: Float = 1.0f, // 0.7f .. 1.6f
    val muteAudio: Boolean = false,
    val outputTitle: String = ""
)

data class MediaProcessingResult(
    val success: Boolean,
    val outputFilePath: String = "",
    val outputTitle: String = "",
    val outputMediaType: String = "VIDEO",
    val durationFormatted: String = "",
    val fileSizeFormatted: String = "",
    val fileSizeBytes: Long = 0L,
    val thumbnailPath: String = "",
    val errorMessage: String = ""
)
