package com.example.montage

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.R
import java.util.UUID

enum class MontageArabicFont(
    val key: String,
    val arabicLabel: String,
    val fontResId: Int?
) {
    CAIRO("cairo", "القاهرة (عصري)", R.font.cairo),
    AMIRI("amiri", "أميري (كلاسيكي)", R.font.amiri),
    TAJAWAL("tajawal", "تجول (ناعم)", R.font.tajawal),
    REEM_KUFI("reem_kufi", "ريم كوفي (زخرفي)", R.font.reem_kufi),
    READEX_PRO("readex_pro", "ريدكس (واضح)", R.font.readex_pro),
    SYSTEM("system", "خط النظام", null);

    fun toComposeFontFamily(): FontFamily =
        fontResId?.let { FontFamily(Font(it, FontWeight.Normal)) } ?: FontFamily.Default

    companion object {
        fun fromKey(key: String?): MontageArabicFont =
            entries.firstOrNull { it.key == key } ?: CAIRO
    }
}

enum class StudioAspectRatio(val key: String, val labelArabic: String, val ratio: Float?) {
    RATIO_9_16("9_16", "9:16 شورتس", 9f / 16f),
    RATIO_16_9("16_9", "16:9 يوتيوب", 16f / 9f),
    RATIO_1_1("1_1", "1:1 مربع", 1f),
    RATIO_4_5("4_5", "4:5 بورتريه", 4f / 5f),
    ORIGINAL("original", "أصلي", null);

    companion object {
        fun fromKey(key: String?): StudioAspectRatio =
            entries.firstOrNull { it.key == key } ?: RATIO_16_9
    }
}

enum class CanvasBackgroundStyle(val key: String, val labelArabic: String) {
    FIT_BLUR("blur", "خلفية ضبابية"),
    SOLID_COLOR("color", "خلفية ملونة"),
    FILL_SCREEN("fill", "ملء الشاشة");

    companion object {
        fun fromKey(key: String?): CanvasBackgroundStyle =
            entries.firstOrNull { it.key == key } ?: FILL_SCREEN
    }
}

enum class ClipTransitionType(val key: String, val labelArabic: String) {
    NONE("none", "بدون انتقال"),
    FADE("fade", "تلاشي ناعم"),
    SLIDE_LEFT("slide_left", "انزلاق جانبي"),
    ZOOM_IN("zoom_in", "تكبير سينمائي"),
    FLASH("flash", "وميض ضوئي"),
    WIPE("wipe", "مسح احترافي");

    companion object {
        fun fromKey(key: String?): ClipTransitionType =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

enum class VideoEffectType(val key: String, val labelArabic: String) {
    NONE("none", "بدون مؤثر"),
    GLOW("glow", "توهج ناعم"),
    CINEMA_BARS("cinema_bars", "إطار سينمائي"),
    RETRO_GRAIN("retro_grain", "فيلم قديم"),
    DREAMY_SOFT("dreamy", "ضبابية حالمة"),
    VIGNETTE("vignette", "تركيز داكن");

    companion object {
        fun fromKey(key: String?): VideoEffectType =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

enum class TextAnimationType(val key: String, val labelArabic: String) {
    NONE("none", "بدون حركة"),
    FADE("fade", "تلاشي"),
    SLIDE_UP("slide_up", "انزلاق للأعلى"),
    ZOOM_POP("zoom_pop", "تكبير بارز"),
    TYPEWRITER("typewriter", "آلة كاتبة"),
    PULSE("pulse", "نبض متوهج");

    companion object {
        fun fromKey(key: String?): TextAnimationType =
            entries.firstOrNull { it.key == key } ?: FADE
    }
}

enum class MontageClipAnimation(val key: String, val labelArabic: String) {
    NONE("none", "بدون حركة"),
    FADE_IN("fade_in", "دخول بتلاشي"),
    ZOOM_IN("zoom_in", "تكبير سينمائي"),
    ZOOM_OUT("zoom_out", "تصغير ناعم"),
    SLIDE_RIGHT("slide_right", "انزلاق احترافي"),
    KEN_BURNS("ken_burns", "حركة بطيئة (Ken Burns)");

    companion object {
        fun fromKey(key: String?): MontageClipAnimation =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

enum class TextAlignmentMode(val key: String, val labelArabic: String) {
    RIGHT("right", "يمين"),
    CENTER("center", "وسط"),
    LEFT("left", "يسار");

    companion object {
        fun fromKey(key: String?): TextAlignmentMode =
            entries.firstOrNull { it.key == key } ?: CENTER
    }
}

enum class OverlayMaskShape(val key: String, val labelArabic: String) {
    NONE("none", "بدون قناع"),
    CIRCLE("circle", "دائري"),
    ROUNDED_RECT("rounded", "حواف ناعمة"),
    HEART("heart", "قلب"),
    STAR("star", "نجمة"),
    CINEMA_STRIP("cinema", "شريط سينمائي");

    companion object {
        fun fromKey(key: String?): OverlayMaskShape =
            entries.firstOrNull { it.key == key } ?: NONE
    }
}

enum class StudioSoundEffect(val key: String, val labelArabic: String, val durationMs: Long) {
    WHOOSH("whoosh", "انتقال هوائي (Whoosh)", 900L),
    POP("pop", "نقرة بارزة (Pop)", 450L),
    BELL("bell", "جرس تنبيه ناعم", 1200L),
    CINEMA_BOOM("cinema_boom", "دخول سينمائي عميق", 1800L),
    APPLAUSE("applause", "تصفيق خفيف", 2400L);

    companion object {
        fun fromKey(key: String?): StudioSoundEffect =
            entries.firstOrNull { it.key == key } ?: WHOOSH
    }
}

enum class StudioExportQuality(
    val key: String,
    val labelArabic: String,
    val targetHeightPx: Int,
    val approxBitrateMbps: Double
) {
    HD_720("720p", "720p HD", 720, 4.5),
    FHD_1080("1080p", "1080p Full HD", 1080, 9.5),
    UHD_4K("4k", "4K Ultra HD", 2160, 26.0);

    companion object {
        fun fromKey(key: String?): StudioExportQuality =
            entries.firstOrNull { it.key == key } ?: FHD_1080
    }
}

enum class CoverTemplatePreset(
    val key: String,
    val labelArabic: String,
    val accentHex: Long,
    val bgTopHex: Long,
    val bgBottomHex: Long,
    val badgeText: String
) {
    YOUTUBE_PRO("yt_pro", "يوتيوب احترافي", 0xFFF59E0B, 0xFF0F172A, 0xFF1E1B4B, "حصري"),
    SHORTS_VIRAL("shorts_viral", "شورتس جذاب", 0xFFEC4899, 0xFF1A0B2E, 0xFF090D1F, "شاهد الآن"),
    SPIRITUAL_GOLD("spiritual", "روحاني ذهبي", 0xFFE5C07B, 0xFF0E1B2D, 0xFF08101C, "جديد"),
    CINEMA_DARK("cinema", "سينمائي فاخر", 0xFF38BDF8, 0xFF0B1120, 0xFF1E293B, "4K"),
    MINIMAL_CLEAN("minimal", "بسيط وأنيق", 0xFF10B981, 0xFF111827, 0xFF064E3B, "مميز");

    companion object {
        fun fromKey(key: String?): CoverTemplatePreset =
            entries.firstOrNull { it.key == key } ?: YOUTUBE_PRO
    }
}

enum class StudioTemplatePreset(
    val key: String,
    val titleArabic: String,
    val subtitleArabic: String,
    val aspectRatio: StudioAspectRatio,
    val filterKey: String,
    val transition: ClipTransitionType,
    val effect: VideoEffectType,
    val font: MontageArabicFont,
    val sampleHeadline: String
) {
    SHORTS_DYNAMIC(
        key = "shorts_dynamic",
        titleArabic = "قالب شورتس حماسي",
        subtitleArabic = "9:16 • ألوان حية • خط القاهرة • انتقال وميض",
        aspectRatio = StudioAspectRatio.RATIO_9_16,
        filterKey = "vivid_pop",
        transition = ClipTransitionType.FLASH,
        effect = VideoEffectType.GLOW,
        font = MontageArabicFont.CAIRO,
        sampleHeadline = "لحظة لا تُفوّت!"
    ),
    SPIRITUAL_POETRY(
        key = "spiritual_poetry",
        titleArabic = "قالب قصيدة وكلمات",
        subtitleArabic = "9:16 • دافئ ذهبي • خط أميري • إطار سينمائي",
        aspectRatio = StudioAspectRatio.RATIO_9_16,
        filterKey = "warm_gold",
        transition = ClipTransitionType.FADE,
        effect = VideoEffectType.VIGNETTE,
        font = MontageArabicFont.AMIRI,
        sampleHeadline = "سلامٌ على الحسين"
    ),
    YOUTUBE_CINEMA(
        key = "youtube_cinema",
        titleArabic = "قالب يوتيوب سينمائي",
        subtitleArabic = "16:9 • فلتر سينمائي • شريط سينمائي",
        aspectRatio = StudioAspectRatio.RATIO_16_9,
        filterKey = "cinematic",
        transition = ClipTransitionType.ZOOM_IN,
        effect = VideoEffectType.CINEMA_BARS,
        font = MontageArabicFont.READEX_PRO,
        sampleHeadline = "عرض خاص بجودة عالية"
    ),
    SQUARE_SOCIAL(
        key = "square_social",
        titleArabic = "قالب تصميم مربع 1:1",
        subtitleArabic = "1:1 • فينتاج • خط ريم كوفي",
        aspectRatio = StudioAspectRatio.RATIO_1_1,
        filterKey = "vintage",
        transition = ClipTransitionType.SLIDE_LEFT,
        effect = VideoEffectType.DREAMY_SOFT,
        font = MontageArabicFont.REEM_KUFI,
        sampleHeadline = "مقطع مميز"
    )
}

data class OverlayKeyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val xFraction: Float, // 0f..1f
    val yFraction: Float, // 0f..1f
    val scale: Float = 1f,
    val opacity: Float = 1f
)

data class TimelineVideoClip(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val uriString: String,
    val localFilePath: String = "",
    val thumbnailPath: String = "",
    val youtubeVideoId: String = "",
    val sourceDurationMs: Long = 15_000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 15_000L,
    val speed: Float = 1.0f,
    val isReversed: Boolean = false,
    val isFrozenFrame: Boolean = false,
    val freezeDurationMs: Long = 3_000L,
    val transitionToNext: ClipTransitionType = ClipTransitionType.NONE,
    val volume: Float = 1.0f,
    val isMuted: Boolean = false
) {
    val effectiveDurationMs: Long
        get() = if (isFrozenFrame) {
            freezeDurationMs.coerceAtLeast(1_000L)
        } else {
            val raw = (trimEndMs - trimStartMs).coerceAtLeast(500L)
            (raw / speed.coerceIn(0.25f, 4.0f)).toLong().coerceAtLeast(500L)
        }
}

data class TimelineAudioTrack(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val uriString: String,
    val localFilePath: String = "",
    val isVoiceover: Boolean = false,
    val soundEffect: StudioSoundEffect? = null,
    val startAtTimelineMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 15_000L,
    val volume: Float = 0.85f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val noiseReductionEnabled: Boolean = false
) {
    val durationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(400L)
}

data class TimelineTextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long = 5_000L,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.78f,
    val font: MontageArabicFont = MontageArabicFont.CAIRO,
    val customFontPath: String = "",
    val customFontName: String = "",
    val fontSizeSp: Float = 22f,
    val textColorHex: Long = 0xFFFFFFFF,
    val hasShadow: Boolean = true,
    val hasStroke: Boolean = true,
    val strokeColorHex: Long = 0xFF000000,
    val hasBackgroundBox: Boolean = true,
    val backgroundColorHex: Long = 0x99000000,
    val alignment: TextAlignmentMode = TextAlignmentMode.CENTER,
    val enterAnimation: TextAnimationType = TextAnimationType.FADE,
    val exitAnimation: TextAnimationType = TextAnimationType.FADE,
    val isCaption: Boolean = false,
    val scale: Float = 1.0f,
    val isGradientText: Boolean = false,
    val gradientEndColorHex: Long = 0xFF1598E5,
    val keyframes: List<OverlayKeyframe> = emptyList()
)

data class TimelineVisualOverlay(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val kind: String, // "STICKER", "SHAPE", "ARROW", "PIP_IMAGE", "PIP_VIDEO"
    val stickerEmoji: String = "",
    val mediaUriString: String = "",
    val localFilePath: String = "",
    val startMs: Long = 0L,
    val endMs: Long = 6_000L,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.35f,
    val scale: Float = 1.0f,
    val opacity: Float = 1.0f,
    val colorHex: Long = 0xFFFACC15,
    val removeBackground: Boolean = false,
    val maskShape: OverlayMaskShape = OverlayMaskShape.NONE,
    val keyframes: List<OverlayKeyframe> = emptyList()
)

data class DrawingStroke(
    val id: String = UUID.randomUUID().toString(),
    val colorHex: Long = 0xFFFACC15,
    val strokeWidthDp: Float = 6f,
    val points: List<Pair<Float, Float>> = emptyList() // normalized 0..1 coordinates
)

data class ColorGradingState(
    val filterKey: String = "original",
    val brightness: Float = 0f,     // -0.4 .. 0.4
    val contrast: Float = 0f,       // -0.4 .. 0.6
    val saturation: Float = 0f,     // -1.0 .. 0.8
    val warmth: Float = 0f,         // -0.5 .. 0.5
    val sharpness: Float = 0f,      // 0.0 .. 1.0
    val visualEffect: VideoEffectType = VideoEffectType.NONE
)

data class TransformState(
    val aspectRatio: StudioAspectRatio = StudioAspectRatio.RATIO_16_9,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropZoom: Float = 1.0f,
    val backgroundStyle: CanvasBackgroundStyle = CanvasBackgroundStyle.FILL_SCREEN,
    val backgroundColorHex: Long = 0xFF0A0B14,
    val stabilizeEnabled: Boolean = false,
    val clipAnimation: MontageClipAnimation = MontageClipAnimation.NONE
)

data class CoverDesignState(
    val imageUriString: String = "",
    val localImagePath: String = "",
    val removeImageBackground: Boolean = false,
    val template: CoverTemplatePreset = CoverTemplatePreset.YOUTUBE_PRO,
    val aspectRatio: StudioAspectRatio = StudioAspectRatio.RATIO_16_9,
    val headlineText: String = "",
    val subtitleText: String = "",
    val font: MontageArabicFont = MontageArabicFont.CAIRO,
    val customFontPath: String = "",
    val customFontName: String = "",
    val headlineColorHex: Long = 0xFFFFFFFF,
    val stickerEmoji: String = "",
    val renderedCoverPath: String = ""
)

data class MontageProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "مشروع مونتاج جديد",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val clips: List<TimelineVideoClip> = emptyList(),
    val audioTracks: List<TimelineAudioTrack> = emptyList(),
    val textOverlays: List<TimelineTextOverlay> = emptyList(),
    val visualOverlays: List<TimelineVisualOverlay> = emptyList(),
    val drawingStrokes: List<DrawingStroke> = emptyList(),
    val colorGrading: ColorGradingState = ColorGradingState(),
    val transform: TransformState = TransformState(),
    val coverDesign: CoverDesignState = CoverDesignState(),
    val muteOriginalVideo: Boolean = false,
    val originalVideoVolume: Float = 1.0f,
    val originalFadeInMs: Long = 0L,
    val originalFadeOutMs: Long = 0L,
    val noiseReductionOnOriginal: Boolean = false,
    val showShortsSafeGuides: Boolean = false,
    val exportQuality: StudioExportQuality = StudioExportQuality.FHD_1080,
    val exportFps: Int = 30,
    val lastExportedPath: String = ""
) {
    val totalDurationMs: Long
        get() = clips.sumOf { it.effectiveDurationMs }.coerceAtLeast(1_000L)

    val primaryThumbnailPath: String
        get() = coverDesign.renderedCoverPath
            .ifBlank { coverDesign.localImagePath }
            .ifBlank { clips.firstOrNull()?.thumbnailPath.orEmpty() }

    val primaryYoutubeId: String
        get() = clips.firstOrNull()?.youtubeVideoId.orEmpty()

    val primaryUriString: String
        get() = clips.firstOrNull()?.uriString.orEmpty()
}

data class MontageBookmarkItem(
    val id: String,
    val title: String,
    val channelName: String,
    val durationFormatted: String,
    val durationMs: Long,
    val thumbnailUrl: String,
    val thumbnailLocalPath: String,
    val uriString: String,
    val localFilePath: String,
    val youtubeVideoId: String,
    val isRemote: Boolean,
    val savedAtMs: Long = System.currentTimeMillis()
)

data class MontageExportRecord(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val title: String,
    val outputPath: String,
    val coverPath: String,
    val durationFormatted: String,
    val fileSizeFormatted: String,
    val qualityLabel: String,
    val aspectLabel: String,
    val isAudioOnly: Boolean = false,
    val exportedAtMs: Long = System.currentTimeMillis()
)

data class MontageStudioSettings(
    val autoSaveEnabled: Boolean = true,
    val defaultExportQuality: StudioExportQuality = StudioExportQuality.FHD_1080,
    val defaultExportFps: Int = 30,
    val showShortsSafeZoneByDefault: Boolean = true,
    val saveCopyToGalleryByDefault: Boolean = true
)

enum class MontagePickerPurpose(val titleArabic: String, val confirmLabel: String) {
    ADD_VIDEO("إضافة فيديو للمونتاج", "اختيار"),
    PICK_MUSIC("اختيار موسيقى من فيديو", "اختيار الصوت"),
    ADD_PIP_VIDEO("إضافة فيديو فوق الفيديو", "إضافة طبقة")
}

object MontageProjectMath {
    fun estimateExportSizeMb(
        durationMs: Long,
        quality: StudioExportQuality,
        fps: Int,
        audioOnly: Boolean
    ): Double {
        val seconds = (durationMs.coerceAtLeast(1_000L) / 1000.0)
        if (audioOnly) {
            // ~192 kbps AAC/MP3
            return ((192_000.0 / 8.0) * seconds / (1024.0 * 1024.0)).coerceAtLeast(0.1)
        }
        val fpsMultiplier = when {
            fps >= 60 -> 1.38
            fps <= 24 -> 0.88
            else -> 1.0
        }
        val totalMbps = quality.approxBitrateMbps * fpsMultiplier + 0.192
        return ((totalMbps * 1_000_000.0 / 8.0) * seconds / (1024.0 * 1024.0)).coerceAtLeast(0.5)
    }

    /**
     * Interpolates (x, y, scale, opacity) at [timeMs] across sorted keyframes.
     */
    fun interpolateKeyframes(
        keyframes: List<OverlayKeyframe>,
        timeMs: Long,
        fallbackX: Float,
        fallbackY: Float,
        fallbackScale: Float,
        fallbackOpacity: Float
    ): OverlayKeyframe {
        if (keyframes.isEmpty()) {
            return OverlayKeyframe(
                timeMs = timeMs,
                xFraction = fallbackX,
                yFraction = fallbackY,
                scale = fallbackScale,
                opacity = fallbackOpacity
            )
        }
        val sorted = keyframes.sortedBy { it.timeMs }
        if (timeMs <= sorted.first().timeMs) return sorted.first()
        if (timeMs >= sorted.last().timeMs) return sorted.last()
        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (timeMs in a.timeMs..b.timeMs) {
                val span = (b.timeMs - a.timeMs).coerceAtLeast(1L).toFloat()
                val t = ((timeMs - a.timeMs) / span).coerceIn(0f, 1f)
                return OverlayKeyframe(
                    timeMs = timeMs,
                    xFraction = a.xFraction + (b.xFraction - a.xFraction) * t,
                    yFraction = a.yFraction + (b.yFraction - a.yFraction) * t,
                    scale = a.scale + (b.scale - a.scale) * t,
                    opacity = a.opacity + (b.opacity - a.opacity) * t
                )
            }
        }
        return sorted.last()
    }
}
