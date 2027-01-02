package com.example.model

import androidx.compose.runtime.Immutable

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
    ULTRA_8K("4320p (8K فائقة جداً)", 4320),
    ULTRA_4K("2160p (4K فائقة الدقة)", 2160),
    QHD_1440("1440p (2K عالية جداً)", 1440),
    HIGH("1080p عالية الدقة", 1080),
    MEDIUM("720p متوسطة", 720),
    STANDARD_480("480p قياسية", 480),
    LOW_360("360p عادية", 360),
    LOW_240("240p منخفضة", 240),
    LOW_144("144p توفير البيانات", 144),
    DATA_SAVER("توفير البيانات (360p)", 360);

    val shortChipLabel: String
        get() = when (this) {
            AUTO -> "تلقائي"
            ULTRA_8K -> "8K"
            ULTRA_4K -> "4K"
            QHD_1440 -> "1440p"
            HIGH -> "1080p"
            MEDIUM -> "720p"
            STANDARD_480 -> "480p"
            LOW_360 -> "360p"
            LOW_240 -> "240p"
            LOW_144 -> "144p"
            DATA_SAVER -> "توفير 360p"
        }

    companion object {
        val standardDownloadHeightsDescending: List<Int> =
            listOf(4320, 2160, 1440, 1080, 720, 480, 360, 240, 144)

        val downloadTiersDescending: List<PreferredQuality> =
            listOf(ULTRA_8K, ULTRA_4K, QHD_1440, HIGH, MEDIUM, STANDARD_480, LOW_360, LOW_240, LOW_144)

        fun fromHeightPx(heightPx: Int): PreferredQuality = when {
            heightPx >= 4000 -> ULTRA_8K
            heightPx >= 2000 -> ULTRA_4K
            heightPx >= 1350 -> QHD_1440
            heightPx >= 1000 -> HIGH
            heightPx >= 680 -> MEDIUM
            heightPx >= 450 -> STANDARD_480
            heightPx >= 330 -> LOW_360
            heightPx >= 215 -> LOW_240
            else -> LOW_144
        }

        fun formatHeightWithFpsBadge(heightPx: Int, fps: Int): String {
            val base = when {
                heightPx >= 4000 -> "8K"
                heightPx >= 2000 -> "4K"
                heightPx > 0 -> "${heightPx}p"
                else -> "تلقائي"
            }
            return if (heightPx > 0 && fps > 0) "$base$fps" else base
        }

        fun formatFpsArabic(fps: Float): String {
            if (fps <= 0f) return "غير محدد"
            val roundedInt = kotlin.math.round(fps).toInt()
            val formatted = if (kotlin.math.abs(fps - roundedInt) < 0.08f) {
                roundedInt.toString()
            } else {
                String.format(java.util.Locale.US, "%.2f", fps).trimEnd('0').trimEnd('.')
            }
            return "$formatted إطار/ثانية ($formatted fps)"
        }
    }
}

enum class AudioDownloadQuality(
    val titleArabic: String,
    val shortLabel: String,
    val targetBitrateKbps: Int
) {
    HIGH("عالية الجودة (256kbps)", "256kbps عالية", 256),
    MEDIUM("جودة متوسطة (128kbps)", "128kbps متوسطة", 128),
    LOW("توفير البيانات (64kbps)", "64kbps عادية", 64)
}

enum class DefaultDownloadFormat(val key: String, val titleArabic: String) {
    ASK("اسألني دائماً", "اسألني في كل مرة"),
    FULL_VIDEO("FULL_VIDEO", "فيديو كامل (MP4)"),
    AUDIO_ONLY("AUDIO_ONLY", "صوت فقط (M4A/MP3)")
}

enum class DownloadStorageLocation(val titleArabic: String, val subtitleArabic: String) {
    CUSTOM_FOLDER("مجلد مخصص (حفظ كل التنزيلات في مكان واحد)", "إنشاء مجلد باسم التطبيق وبداخله مجلدا الفيديو والصوت تلقائياً"),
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

@Immutable
data class EchoDspParams(
    val sendLevel: Float,
    val roomLevelMb: Short,
    val reverbLevelMb: Short,
    val decayTimeMs: Int,
    val diffusion: Short,
    val density: Short,
    val presetTier: Int // 0=SmallRoom, 1=MediumRoom, 2=MediumHall, 3=LargeHall
)

enum class AudioVoiceEffect(val titleArabic: String, val pitchMultiplier: Float, val enableReverb: Boolean) {
    NORMAL("طبيعية", 1.0f, false),
    ECHO("صدى", 1.0f, true),
    HIGH_PITCH("نبرة رفيعة", 1.32f, false),
    DEEP_PITCH("نبرة عميقة", 0.78f, false);

    val isToneEffect: Boolean
        get() = this == HIGH_PITCH || this == DEEP_PITCH

    companion object {
        const val DEFAULT_TONE_SLIDER: Float = 0f
        const val DEFAULT_ECHO_STRENGTH: Int = 50
        const val DEFAULT_ECHO_SPACE: Int = 50
        const val TONE_SLIDER_FINE_STEP: Float = 0.05f
        const val ECHO_PERCENT_FINE_STEP: Int = 1

        fun clampToneSlider(value: Float): Float = value.coerceIn(-1f, 1f)

        fun clampEchoPercent(value: Int): Int = value.coerceIn(0, 100)

        fun stepToneSlider(current: Float, deltaSteps: Int): Float {
            val raw = clampToneSlider(current) + (deltaSteps * TONE_SLIDER_FINE_STEP)
            val rounded = (kotlin.math.round(raw * 100f) / 100f).coerceIn(-1f, 1f)
            return if (kotlin.math.abs(rounded) < 0.005f) 0f else rounded
        }

        fun stepEchoPercent(current: Int, deltaSteps: Int): Int =
            clampEchoPercent(clampEchoPercent(current) + (deltaSteps * ECHO_PERCENT_FINE_STEP))

        /**
         * Resolves the voice effect enum corresponding to the continuous center-zero tone slider:
         * - Right (> 0.02): HIGH_PITCH
         * - Left (< -0.02): DEEP_PITCH
         * - Center ([-0.02 .. 0.02]): NORMAL
         */
        fun toneEffectForSlider(sliderValue: Float): AudioVoiceEffect {
            val t = clampToneSlider(sliderValue)
            return when {
                t > 0.02f -> HIGH_PITCH
                t < -0.02f -> DEEP_PITCH
                else -> NORMAL
            }
        }

        /**
         * Smooth, continuous mapping from center-zero slider [-1.0 .. +1.0] to (pitchMultiplier, linkedPlaybackSpeed):
         * - Center (0.0): (1.00f, 1.00f)
         * - Dragging RIGHT (> 0): pitch rises smoothly 1.00f -> 1.55f AND video speed rises smoothly 1.00f -> 1.45f
         * - Dragging LEFT (< 0): pitch deepens smoothly 1.00f -> 0.62f AND video speed slows smoothly 1.00f -> 0.65f
         */
        fun computeTonePitchAndSpeed(sliderValue: Float): Pair<Float, Float> {
            val t = clampToneSlider(sliderValue)
            return if (t >= 0f) {
                val pitch = 1.0f + (t * 0.55f)
                val speed = 1.0f + (t * 0.45f)
                pitch to speed
            } else {
                val mag = -t
                val pitch = 1.0f - (mag * 0.38f)
                val speed = 1.0f - (mag * 0.35f)
                pitch to speed
            }
        }

        /**
         * Maps Echo Strength (0..100%) and Space Dimensions (0..100%) to continuous DSP reverb parameters.
         */
        fun computeEchoDspParams(strengthPercent: Int, spacePercent: Int): EchoDspParams {
            val strength = clampEchoPercent(strengthPercent)
            val space = clampEchoPercent(spacePercent)
            val sendLevel = (strength / 100f).coerceIn(0f, 1f)
            val roomLevelMb = (-1800 + (strength * 16)).coerceIn(-1800, -200).toShort()
            val reverbLevelMb = if (strength == 0) (-2500).toShort() else (-2000 + (strength * 20)).coerceIn(-2000, 0).toShort()
            val decayTimeMs = (350 + (space * 56)).coerceIn(350, 6000)
            val diffusion = (200 + (space * 8)).coerceIn(200, 1000).toShort()
            val density = (250 + (space * 7)).coerceIn(250, 1000).toShort()
            val presetTier = when {
                space < 25 -> 0
                space < 50 -> 1
                space < 75 -> 2
                else -> 3
            }
            return EchoDspParams(
                sendLevel = sendLevel,
                roomLevelMb = roomLevelMb,
                reverbLevelMb = reverbLevelMb,
                decayTimeMs = decayTimeMs,
                diffusion = diffusion,
                density = density,
                presetTier = presetTier
            )
        }
    }
}

enum class EqualizerPreset(
    val titleArabic: String,
    val bandLevelsMb: List<Int>,
    val defaultBassBoostPercent: Int
) {
    NORMAL("عادي", listOf(0, 0, 0, 0, 0), 0),
    MUSIC("موسيقى", listOf(250, 100, 0, 150, 300), 30),
    VOCAL("صوت نقي", listOf(-150, 100, 350, 250, 50), 10),
    CONCERT("حفلات", listOf(300, 200, 50, 250, 350), 45),
    BASS_BOOST("بيس قوي", listOf(550, 350, 0, 50, 150), 80),
    CUSTOM("مخصص", listOf(0, 0, 0, 0, 0), 0)
}

enum class VolumeBoostScope(val titleArabic: String) {
    APP_ONLY("داخل التطبيق فقط"),
    SYSTEM_WIDE("على الجهاز بالكامل")
}

enum class ArtistMode(val titleArabic: String) {
    RAHMA_RIAD("رحمة رياض"),
    BASIM_KARBALAI("باسم الكربلائي"),
    NEUTRAL("الوضع العام")
}

enum class VideoFrameRatePreference(
    val key: String,
    val labelArabic: String,
    val subtitleArabic: String,
    val maxFps: Int
) {
    AUTO(
        key = "auto",
        labelArabic = "تلقائي",
        subtitleArabic = "يختار معدل الإطارات تلقائياً حسب قدرة جهازك (30 حتى 144 فريم)",
        maxFps = 0
    ),
    STABLE_30(
        key = "fps_30",
        labelArabic = "30 فريم",
        subtitleArabic = "ثبات أعلى ومنع تقطيع الفيديو على الأجهزة المتوسطة والضعيفة",
        maxFps = 30
    ),
    SMOOTH_60(
        key = "fps_60",
        labelArabic = "60 فريم",
        subtitleArabic = "يفضّل حتى 60fps عند توفرها لحركة أنعم على الأجهزة القوية",
        maxFps = 60
    ),
    SMOOTH_90(
        key = "fps_90",
        labelArabic = "90 فريم",
        subtitleArabic = "يفضّل حتى 90fps لتجربة أكثر سلاسة على الشاشات الداعمة",
        maxFps = 90
    ),
    SMOOTH_120(
        key = "fps_120",
        labelArabic = "120 فريم",
        subtitleArabic = "يفضّل حتى 120fps لسلاسة فائقة على الأجهزة والشاشات القوية",
        maxFps = 120
    ),
    ULTRA_144(
        key = "fps_144",
        labelArabic = "144 فريم",
        subtitleArabic = "أعلى معدل إطارات ممكن حتى 144fps للأجهزة والشاشات الداعمة",
        maxFps = 144
    );

    companion object {
        fun fromKey(raw: String?): VideoFrameRatePreference {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.key.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: AUTO
        }
    }
}

enum class DefaultHomeContent(
    val titleArabic: String,
    val subtitleArabic: String,
    val mainQueries: List<String>,
    val shortsQueries: List<String>,
    val endlessQueries: List<String>
) {
    NEW(
        titleArabic = "جديد",
        subtitleArabic = "أحدث الفيديوهات والمقاطع الجديدة اليوم",
        mainQueries = listOf("جديد", "جديد اليوم"),
        shortsQueries = listOf("جديد #shorts", "فيديوهات قصيرة جديدة #shorts"),
        endlessQueries = listOf(
            "فيديوهات جديدة اليوم",
            "جديد يوتيوب عربي اليوم",
            "أحدث المقاطع والفيديوهات الجديدة",
            "إصدارات ومقاطع جديدة الآن",
            "أحدث المنوعات العربية اليوم",
            "مقاطع جديدة ومميزة اليوم"
        )
    ),
    TRENDING(
        titleArabic = "الرائج",
        subtitleArabic = "الفيديوهات الأكثر انتشاراً ورواجاً الآن",
        mainQueries = listOf("فيديوهات عربية رائجة", "ترند يوتيوب الأكثر مشاهدة الآن"),
        shortsQueries = listOf("فيديوهات قصيرة عربية رائجة #shorts", "شورتس رائجة اليوم #shorts"),
        endlessQueries = listOf(
            "ترند يوتيوب الأكثر مشاهدة الآن",
            "الأكثر تفاعلاً وترفيهاً اليوم",
            "فيديوهات عربية رائجة اليوم",
            "مقاطع متصدرة الترند العربي"
        )
    ),
    MUSIC(
        titleArabic = "موسيقى وأغاني",
        subtitleArabic = "أحدث الأغاني والكليبات والحفلات الموسيقية",
        mainQueries = listOf("أحدث الأغاني العربية", "موسيقى وكليبات عربية جديدة"),
        shortsQueries = listOf("أغاني عربية قصيرة #shorts", "موسيقى شورتس #shorts"),
        endlessQueries = listOf(
            "أغاني وموسيقى عربية جديدة",
            "فيديو كليب عربي جديد",
            "حفلات ومهرجانات عربية الأكثر مشاهدة",
            "طرب وموسيقى عربية مميزة"
        )
    ),
    RELIGIOUS(
        titleArabic = "ديني وحسيني",
        subtitleArabic = "قصائد ولطميات وأناشيد ومجالس وأدعية",
        mainQueries = listOf("لطميات وقصائد حسينية جديدة", "أناشيد إسلامية وأدعية مؤثرة"),
        shortsQueries = listOf("لطميات وقصائد قصيرة #shorts", "أناشيد وأدعية قصيرة #shorts"),
        endlessQueries = listOf(
            "قصائد حسينية ولطميات جديدة",
            "مجالس حسينية ومحاضرات دينية",
            "أناشيد إسلامية هادئة",
            "أدعية ومناجاة وتلاوات خاشعة"
        )
    ),
    ENTERTAINMENT(
        titleArabic = "ترفيه ومنوعات",
        subtitleArabic = "تحديات وكوميديا وفلوقات ومقاطع ممتعة",
        mainQueries = listOf("ترفيه وتحديات عربية جديدة", "فلوقات ومنوعات عربية"),
        shortsQueries = listOf("مقاطع ترفيهية ومضحكة قصيرة #shorts", "تحديات شورتس #shorts"),
        endlessQueries = listOf(
            "تحديات وفلوقات عربية جديدة",
            "كوميديا ومقاطع ترفيهية عربية",
            "منوعات ولقطات ممتعة اليوم",
            "مقالب وتجارب ممتعة بالعربي"
        )
    ),
    PODCAST_CULTURE(
        titleArabic = "بودكاست ووثائقيات",
        subtitleArabic = "حوارات وبودكاست وقصص ومعرفة",
        mainQueries = listOf("بودكاست عربي جديد", "وثائقيات وقصص عربية ممتعة"),
        shortsQueries = listOf("مقتطفات بودكاست عربية #shorts", "معلومات وقصص قصيرة #shorts"),
        endlessQueries = listOf(
            "بودكاست وقصص ووثائقيات عربية رائجة",
            "حوارات بودكاست عربية جديدة",
            "وثائقيات تاريخية وعلمية بالعربي",
            "قصص واقعية وتجارب ملهمة"
        )
    ),
    SPORTS_GAMING(
        titleArabic = "رياضة وألعاب",
        subtitleArabic = "ملخصات المباريات وأخبار الرياضة والألعاب",
        mainQueries = listOf("ملخصات مباريات وأهداف اليوم", "ألعاب فيديو وتحديات قيمز بالعربي"),
        shortsQueries = listOf("أهداف ولقطات كرة قدم #shorts", "ألعاب شورتس عربية #shorts"),
        endlessQueries = listOf(
            "أهداف وملخصات كرة قدم اليوم",
            "أخبار الرياضة وتحليل المباريات",
            "ألعاب فيديو وبثوث قيمز عربية",
            "أفضل لقطات الرياضة والألعاب"
        )
    ),
    CUSTOM(
        titleArabic = "محتوى مخصص",
        subtitleArabic = "اكتب موضوعاً أو كلمة مخصصة للصفحة الرئيسية",
        mainQueries = listOf("جديد"),
        shortsQueries = listOf("جديد #shorts"),
        endlessQueries = listOf("فيديوهات جديدة اليوم")
    );

    fun displayLabel(customQuery: String = ""): String {
        val clean = customQuery.trim()
        return if (this == CUSTOM && clean.isNotEmpty()) "مخصص: $clean" else titleArabic
    }

    fun effectiveMainQueries(customQuery: String = ""): List<String> {
        val clean = customQuery.trim()
        return if (this == CUSTOM) {
            if (clean.isNotEmpty()) listOf(clean, "$clean جديد") else NEW.mainQueries
        } else {
            mainQueries
        }
    }

    fun effectiveShortsQueries(customQuery: String = ""): List<String> {
        val clean = customQuery.trim()
        return if (this == CUSTOM) {
            if (clean.isNotEmpty()) listOf("$clean #shorts", "$clean جديد #shorts") else NEW.shortsQueries
        } else {
            shortsQueries
        }
    }

    fun effectiveEndlessQueries(customQuery: String = ""): List<String> {
        val clean = customQuery.trim()
        return if (this == CUSTOM) {
            if (clean.isNotEmpty()) {
                listOf("$clean جديد", "$clean اليوم", "$clean الأكثر مشاهدة", "$clean مختارات")
            } else {
                NEW.endlessQueries
            }
        } else {
            endlessQueries
        }
    }

    companion object {
        fun fromStoredName(raw: String?): DefaultHomeContent {
            val clean = raw?.trim().orEmpty()
            if (clean.isEmpty()) return NEW
            return runCatching { valueOf(clean) }.getOrDefault(NEW)
        }
    }
}

enum class LocalMediaType(val titleArabic: String) {
    ALL("الكل"),
    VIDEO("فيديو"),
    AUDIO("صوت"),
    IMAGE("صور")
}

enum class LocalMediaSortOption(val titleArabic: String) {
    MODIFIED_DATE("تاريخ التعديل"),
    DATE("التاريخ"),
    DATE_DESC("الأحدث أولاً"),
    DATE_ASC("الأقدم أولاً"),
    NAME_ASC("الاسم من A إلى Z"),
    SIZE_DESC("الحجم من الأكبر إلى الأصغر"),
    DURATION("المدة من الأطول إلى الأقصر"),
    FOLDER("المجلد"),
    STATUS("الحالة"),
    WATCH_TIME("وقت المشاهدة"),
    TYPE("النوع"),
    FRAME_RATE("سرعة الإطار"),
    PATH("المسار"),
    RESOLUTION("الدقة");

    companion object {
        val localFileOptions: List<LocalMediaSortOption> = listOf(
            MODIFIED_DATE,
            DATE,
            DATE_DESC,
            DATE_ASC,
            NAME_ASC,
            SIZE_DESC,
            DURATION
        )
    }
}

enum class LocalMediaDisplayMode(val titleArabic: String) {
    FILES("فيديو"),
    FOLDERS("مجلدات"),
    CHANNELS("عرض كقنوات"),
    ALL_FOLDERS("كافة المجلدات")
}

enum class LocalMediaLayoutMode(val titleArabic: String) {
    GRID("عرض الشبكة"),
    LIST("عرض القائمة"),
    FOLDERS("العرض كمجلدات")
}

enum class LinkSourceType(
    val titleArabic: String,
    val hostsSummary: String,
    val defaultSourceUrl: String = ""
) {
    YOUTUBE("يوتيوب", "youtube.com, youtu.be", "https://www.youtube.com"),
    INSTAGRAM("إنستغرام", "instagram.com", "https://www.instagram.com/"),
    TIKTOK("تيك توك", "tiktok.com, vm.tiktok.com", "https://www.tiktok.com"),
    FACEBOOK("فيسبوك", "facebook.com, fb.watch, fb.com", "https://www.facebook.com"),
    WHATSAPP("واتساب", "whatsapp.com, wa.me", "https://whatsapp.com"),
    TELEGRAM("تيليجرام", "t.me, telegram.me", "https://t.me"),
    SPOTIFY("سبوتيفاي", "spotify.com, open.spotify.com", "https://open.spotify.com"),
    APPLE_MUSIC("أبل ميوزك", "music.apple.com", "https://music.apple.com"),
    SOUNDCLOUD("ساوند كلاود", "soundcloud.com", "https://soundcloud.com"),
    GOOGLE_NEWS("أخبار جوجل", "news.google.com", "https://news.google.com"),
    GOOGLE_SEARCH("بحث جوجل", "google.com", "https://www.google.com"),
    GOOGLE_CHROME("جوجل كروم", "chrome.google.com, روابط الويب", "https://www.google.com"),
    OTHER("مواقع مخصصة / أخرى", "النطاقات المخصصة وروابط البث", "");

    val key: String
        get() = name

    val subtitleArabic: String
        get() = hostsSummary

    companion object {
        val supportedPlatforms: List<LinkSourceType>
            get() = listOf(YOUTUBE)

        val twelvePlatforms: List<LinkSourceType>
            get() = supportedPlatforms
    }
}

@Immutable
data class LinkSourceConfig(
    val enabled: Boolean = true,
    val quality: PreferredQuality = PreferredQuality.HIGH,
    val autoPlay: Boolean = true,
    val allowDownload: Boolean = true,
    val targetCategory: SongCategory = SongCategory.LATEST,
    val mediaType: LocalMediaType = LocalMediaType.ALL,
    val customUrl: String = ""
) {
    fun effectiveUrl(type: LinkSourceType): String =
        customUrl.trim().ifBlank { type.defaultSourceUrl }
}

fun defaultLinkSourceConfigs(): Map<LinkSourceType, LinkSourceConfig> = mapOf(
    LinkSourceType.YOUTUBE to LinkSourceConfig(
        enabled = true,
        quality = PreferredQuality.HIGH,
        autoPlay = true,
        allowDownload = true,
        targetCategory = SongCategory.LATEST,
        mediaType = LocalMediaType.ALL
    )
)

@Immutable
data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val accentColor: AppAccentColor = AppAccentColor.BLUE,
    val showLocalDeviceFiles: Boolean = true,
    val showOfficialChannelOnly: Boolean = false,
    val autoPlayNext: Boolean = true,
    val autoRepeat: Boolean = false,
    val autoShuffle: Boolean = false,
    val rememberPlaybackPosition: Boolean = true,
    val lyricsSyncEnabled: Boolean = true,
    val preferredQuality: PreferredQuality = PreferredQuality.HIGH,
    val preferredQualityHeightPx: Int? = null, // null when AUTO or default enum height; exact locked px (144..1080) when fixed
    val defaultDownloadType: String = "ASK", // ASK, AUDIO_ONLY, FULL_VIDEO
    val downloadQuality: PreferredQuality = PreferredQuality.HIGH,
    val shortsDownloadQuality: PreferredQuality = PreferredQuality.HIGH,
    val shortsDownloadQualityHeightPx: Int = 0,
    val shortsDownloadQualityRemembered: Boolean = false,
    val audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
    val downloadStorageLocation: DownloadStorageLocation = DownloadStorageLocation.APP_ONLY,
    val customDownloadTreeUri: String = "",
    val customDownloadFolderName: String = "",
    val downloadOverWifiOnly: Boolean = false,
    val autoRetryDownload: Boolean = true,
    val downloadAutoRetryCount: Int = 3, // 1, 3, 5, or -1 (unlimited)
    val maxConcurrentDownloads: Int = 3, // 1..5 simultaneous downloads
    val defaultVideoMode: Boolean = true,
    val defaultPlaybackSpeed: Float = 1.0f,
    val defaultVoiceEffect: AudioVoiceEffect = AudioVoiceEffect.NORMAL,
    val voiceToneSlider: Float = AudioVoiceEffect.DEFAULT_TONE_SLIDER,
    val echoStrengthPercent: Int = AudioVoiceEffect.DEFAULT_ECHO_STRENGTH,
    val echoSpacePercent: Int = AudioVoiceEffect.DEFAULT_ECHO_SPACE,
    val videoAspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val silentWebFallbackEnabled: Boolean = true,
    val newReleasesNotification: Boolean = true,
    val vibrateOnNotification: Boolean = true,
    val syncReleasesAutomatically: Boolean = true,
    val sleepTimerMinutes: Int = 0, // 0 means Off
    val isGridView: Boolean = true,
    val isDownloadsGridView: Boolean = true,
    val isHistoryGridView: Boolean = true,
    val hideCategoriesBar: Boolean = true,
    val hiddenCategories: Set<SongCategory> = emptySet(),
    val linkSources: Map<LinkSourceType, LinkSourceConfig> = defaultLinkSourceConfigs(),
    val externalLinksConfig: LinkSourceConfig = LinkSourceConfig(
        enabled = false,
        quality = PreferredQuality.MEDIUM,
        autoPlay = true,
        allowDownload = true,
        targetCategory = SongCategory.LATEST,
        mediaType = LocalMediaType.ALL
    ),
    val customLinkDomains: List<String> = emptyList(),
    val grantedLocalFolderUris: List<String> = emptyList(),
    val showLocalMediaInHomeFeed: Boolean = true,
    val showLocalMediaInSearch: Boolean = true,
    val localMediaDisplayMode: LocalMediaDisplayMode = LocalMediaDisplayMode.FILES,
    val localMediaLayoutMode: LocalMediaLayoutMode = LocalMediaLayoutMode.GRID,
    val localMediaSortOption: LocalMediaSortOption = LocalMediaSortOption.DATE_DESC,
    val localMediaSortAscending: Boolean = false,
    val hideLocalVideosUnderOneMinute: Boolean = false,
    val showReelsInHome: Boolean = false,
    val showReelsCount: Boolean = false,
    val aiSearchEnabled: Boolean = false,
    val globalOpenSearchEnabled: Boolean = true,
    val rahmaRiadModeEnabled: Boolean = false,
    val basimKarbalaiModeEnabled: Boolean = false,
    val hideShortsCategoriesBar: Boolean = false,
    val hiddenShortsCategories: Set<ReelFilter> = emptySet(),
    val showShortsSourceFilterButton: Boolean = false,
    val showShortsSearchButton: Boolean = true,
    val showShortsAutoScrollButton: Boolean = true,
    val showShortsHideControlsButton: Boolean = true,
    val showShortsLikeButton: Boolean = true,
    val showShortsCommentButton: Boolean = true,
    val showShortsShareButton: Boolean = true,
    val showShortsSaveButton: Boolean = true,
    val showShortsExternalLinkButton: Boolean = true,
    val seenUsageHints: Set<String> = emptySet(),
    val playerGestureControlsEnabled: Boolean = false,
    val keepBottomBarVisible: Boolean = false,
    val bottomBarAutoRestoreSeconds: Int = DEFAULT_BOTTOM_BAR_RESTORE_SECONDS,
    val isPlayerUpNextGridView: Boolean = false,
    val openPortraitVideosInShorts: Boolean = true,
    val openPortraitInShortsLocalFiles: Boolean = true,
    val openPortraitInShortsHome: Boolean = true,
    val openPortraitInShortsLibrary: Boolean = true,
    val channelVideoLayoutMode: ChannelVideoLayoutMode = ChannelVideoLayoutMode.LIST,
    val channelVideoSortMode: ChannelVideoSortMode = ChannelVideoSortMode.NEWEST,
    val channelPlaylistLayoutMode: ChannelVideoLayoutMode = ChannelVideoLayoutMode.LIST,
    val channelPlaylistSortMode: ChannelVideoSortMode = ChannelVideoSortMode.NEWEST,
    val playlistsLayoutMode: ChannelVideoLayoutMode = ChannelVideoLayoutMode.LIST,
    val playlistsSortMode: ChannelVideoSortMode = ChannelVideoSortMode.NEWEST,
    val isFavoritesGridView: Boolean = false,
    val favoritesSortNewestFirst: Boolean = true,
    val libraryMediaFilterName: String = "VIDEO_ONLY",
    val librarySortNewestFirst: Boolean = true,
    val libraryShowReels: Boolean = false,
    val homeSortOption: SongSortOption = SongSortOption.DEFAULT,
    val homeShowShortClips: Boolean = false,
    val searchIsGridView: Boolean = false,
    val playerCaptionsEnabled: Boolean = false,
    val preferredCaptionLanguageCode: String = "",
    val playerLyricsExpanded: Boolean = false,
    val selectedHomeCategory: SongCategory = SongCategory.ALL,
    val defaultHomeContent: DefaultHomeContent = DefaultHomeContent.NEW,
    val customHomeContentQuery: String = "",
    val selectedLibraryTab: Int = 0,
    val lastSelectedTabName: String = "HOME",
    val shortsAutoScrollEnabled: Boolean = false,
    val shortsRepeatSameVideoEnabled: Boolean = true,
    val shortsMostReplayedEnabled: Boolean = false,
    val equalizerEnabled: Boolean = false,
    val equalizerPreset: EqualizerPreset = EqualizerPreset.NORMAL,
    val equalizerBandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostPercent: Int = 0,
    val volumeBoostEnabled: Boolean = false,
    val volumeBoostPercent: Int = 0, // 0..100 (+0% to +100% loudness boost)
    val audioFrequencyPercent: Int = 0, // -100..+100 (deep bass to crisp treble frequency tilt)
    val volumeBoostScope: VolumeBoostScope = VolumeBoostScope.APP_ONLY,
    val playerButtonLayoutSerialized: String = "",
    val pipAutoEnterEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val appLockBiometricEnabled: Boolean = true,
    val litePerformanceMode: Boolean = false,
    val videoFrameRatePreference: VideoFrameRatePreference = VideoFrameRatePreference.AUTO,
    val highRefreshRateUiEnabled: Boolean = true,
    val playerSuggestionFilterKey: String = "all"
) {
    val playerButtonLayout: PlayerButtonLayoutConfig
        get() = PlayerButtonLayoutConfig.deserialize(playerButtonLayoutSerialized)

    val effectiveDefaultHomeContentLabel: String
        get() = defaultHomeContent.displayLabel(customHomeContentQuery)

    companion object {
        const val DEFAULT_BOTTOM_BAR_RESTORE_SECONDS = 2
        val bottomBarRestoreDelayChoicesSeconds: List<Int> = listOf(1, 2, 3, 5, 8)

        fun normalizeBottomBarRestoreSeconds(raw: Int): Int = when {
            raw in bottomBarRestoreDelayChoicesSeconds -> raw
            raw <= 0 -> DEFAULT_BOTTOM_BAR_RESTORE_SECONDS
            else -> raw.coerceIn(1, 15)
        }

        fun formatBottomBarRestoreDelayArabic(seconds: Int): String = when (val s = normalizeBottomBarRestoreSeconds(seconds)) {
            1 -> "ثانية واحدة"
            2 -> "ثانيتين"
            in 3..10 -> "$s ثوانٍ"
            else -> "$s ثانية"
        }
        const val RETRY_UNLIMITED = -1
        val retryCountChoices: List<Int> = listOf(1, 3, 5, RETRY_UNLIMITED)

        fun normalizeRetryCount(raw: Int): Int = when (raw) {
            1, 3, 5, RETRY_UNLIMITED -> raw
            else -> if (raw <= 0) RETRY_UNLIMITED else raw.coerceIn(1, 5)
        }

        fun computeEffectiveRetryAttempts(autoRetryEnabled: Boolean, configuredCount: Int): Int {
            if (!autoRetryEnabled) return 1
            return when (normalizeRetryCount(configuredCount)) {
                RETRY_UNLIMITED -> Int.MAX_VALUE
                else -> normalizeRetryCount(configuredCount)
            }
        }

        fun formatRetryCountArabic(count: Int): String = when (normalizeRetryCount(count)) {
            RETRY_UNLIMITED -> "غير محدود"
            1 -> "مرة واحدة"
            else -> "$count مرات"
        }

        const val DEFAULT_MAX_CONCURRENT_DOWNLOADS = 3
        val maxConcurrentDownloadChoices: List<Int> = listOf(1, 2, 3, 4, 5)

        fun normalizeMaxConcurrentDownloads(raw: Int): Int = raw.coerceIn(1, 5)
    }

    val isAutoNetworkQualityMode: Boolean
        get() = preferredQuality == PreferredQuality.AUTO && preferredQualityHeightPx == null

    val effectiveFixedQualityHeightPx: Int?
        get() = if (isAutoNetworkQualityMode) {
            null
        } else {
            preferredQualityHeightPx?.takeIf { it >= 144 } ?: preferredQuality.maxHeightPx
        }

    val activePlaybackQualityDisplayLabel: String
        get() = if (isAutoNetworkQualityMode) {
            PreferredQuality.AUTO.titleArabic
        } else {
            val h = effectiveFixedQualityHeightPx
            if (h != null && h != preferredQuality.maxHeightPx) "${h}p" else preferredQuality.titleArabic
        }

    val effectiveDownloadMaxAttempts: Int
        get() = computeEffectiveRetryAttempts(autoRetryDownload, downloadAutoRetryCount)

    val effectiveBottomBarAutoRestoreDelayMs: Long
        get() = normalizeBottomBarRestoreSeconds(bottomBarAutoRestoreSeconds) * 1000L

    val activeArtistMode: ArtistMode
        get() = when {
            basimKarbalaiModeEnabled -> ArtistMode.BASIM_KARBALAI
            rahmaRiadModeEnabled -> ArtistMode.RAHMA_RIAD
            else -> ArtistMode.NEUTRAL
        }

    val pushNotificationsEnabled: Boolean
        get() = newReleasesNotification

    val externalLinksEnabled: Boolean
        get() = false

    val customSourceConfig: LinkSourceConfig
        get() = LinkSourceConfig(enabled = false)

    val allLinkSourcesEnabled: Boolean
        get() = configFor(LinkSourceType.YOUTUBE).enabled

    fun configFor(type: LinkSourceType): LinkSourceConfig =
        if (type == LinkSourceType.YOUTUBE) {
            linkSources[LinkSourceType.YOUTUBE] ?: LinkSourceConfig(enabled = true)
        } else {
            LinkSourceConfig(enabled = false)
        }

    fun isCategoryVisible(category: SongCategory): Boolean {
        if (category == SongCategory.IMPORTED) return false
        if (basimKarbalaiModeEnabled && (category == SongCategory.CONCERTS || category == SongCategory.FEATURED)) {
            return false
        }
        return category == SongCategory.ALL || category !in hiddenCategories
    }

    fun isShortsCategoryVisible(filter: ReelFilter): Boolean =
        filter != ReelFilter.IMPORTED &&
            filter != ReelFilter.INSTAGRAM &&
            filter != ReelFilter.TIKTOK &&
            (filter == ReelFilter.ALL || filter !in hiddenShortsCategories)
}
