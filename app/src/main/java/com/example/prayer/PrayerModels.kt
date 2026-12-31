package com.example.prayer

enum class PrayerName(
    val arabicName: String,
    val announcementPhrase: String
) {
    FAJR("الفجر", "حان الآن وقت صلاة الفجر"),
    DHUHR("الظهر", "حان الآن وقت صلاة الظهر"),
    ASR("العصر", "حان الآن وقت صلاة العصر"),
    MAGHRIB("المغرب", "حان الآن وقت صلاة المغرب"),
    ISHA("العشاء", "حان الآن وقت صلاة العشاء")
}

enum class PrayerCalculationMethod(
    val arabicLabel: String,
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaMinutesAfterMaghrib: Int? = null,
    val maghribAngle: Double? = null,
    val maghribMinutesAfterSunset: Int = 0
) {
    JAFARI(
        arabicLabel = "الشيعة الجعفرية (لواء قم)",
        fajrAngle = 16.0,
        ishaAngle = 14.0,
        maghribAngle = 4.0
    ),
    UMM_AL_QURA(
        arabicLabel = "أم القرى (مكة المكرمة)",
        fajrAngle = 18.5,
        ishaAngle = null,
        ishaMinutesAfterMaghrib = 90
    ),
    MWL(
        arabicLabel = "رابطة العالم الإسلامي",
        fajrAngle = 18.0,
        ishaAngle = 17.0
    ),
    EGYPT(
        arabicLabel = "الهيئة المصرية العامة للمساحة",
        fajrAngle = 19.5,
        ishaAngle = 17.5
    ),
    KARACHI(
        arabicLabel = "جامعة العلوم الإسلامية (كراتشي)",
        fajrAngle = 18.0,
        ishaAngle = 18.0
    ),
    ISNA(
        arabicLabel = "الجمعية الإسلامية (ISNA)",
        fajrAngle = 15.0,
        ishaAngle = 15.0
    )
}

enum class PrayerEntryAction(val arabicLabel: String, val subtitle: String) {
    SHOW_SUGGESTIONS("عرض الاقتراحات", "إيقاف الفيديو وعرض خيارات مباشر كربلاء والأذان"),
    PLAY_ADHAN_DIRECTLY("تشغيل الأذان مباشرة", "إيقاف الفيديو وتشغيل صوت الأذان فوراً"),
    PLAY_KARBALA_DIRECTLY("تشغيل مباشر كربلاء مباشرة", "الانتقال فوراً إلى البث المباشر من كربلاء"),
    PAUSE_ONLY("الإيقاف المؤقت فقط", "إيقاف الفيديو مؤقتاً حتى انتهاء المدة أو الاستئناف")
}

enum class PrayerPauseDuration(val minutes: Int, val arabicLabel: String) {
    MIN_10(10, "10 دقائق"),
    MIN_15(15, "15 دقيقة"),
    MIN_20(20, "20 دقيقة"),
    MIN_30(30, "30 دقيقة"),
    MANUAL_RESUME(0, "حتى يضغط المستخدم الاستئناف")
}

enum class PrayerMuezzin(
    val arabicName: String,
    val locationLabel: String,
    val streamUrl: String
) {
    KARBALA_HUSSEIN_SHRINE(
        arabicName = "مؤذن العتبة الحسينية المقدسة",
        locationLabel = "كربلاء المقدسة",
        streamUrl = "https://www.islamcan.com/audio/adhan/azan1.mp3"
    ),
    NAJAF_ALI_SHRINE(
        arabicName = "مؤذن العتبة العلوية المقدسة",
        locationLabel = "النجف الأشرف",
        streamUrl = "https://www.islamcan.com/audio/adhan/azan2.mp3"
    ),
    MAKKAH_HARAM(
        arabicName = "أذان الحرم المكي",
        locationLabel = "مكة المكرمة",
        streamUrl = "https://www.islamcan.com/audio/adhan/azan3.mp3"
    ),
    ABDUL_BASIT(
        arabicName = "الشيخ عبد الباسط عبد الصمد",
        locationLabel = "مصر",
        streamUrl = "https://www.islamcan.com/audio/adhan/azan4.mp3"
    ),
    MISHARY_ALAFASY(
        arabicName = "الشيخ مشاري راشد العفاسي",
        locationLabel = "الكويت",
        streamUrl = "https://www.islamcan.com/audio/adhan/azan6.mp3"
    )
}

enum class PrayerLiveStreamSource(
    val arabicName: String,
    val subtitle: String,
    val searchQuery: String,
    val channelUrl: String,
    val fallbackVideoId: String
) {
    IMAM_HUSSEIN_SHRINE(
        arabicName = "العتبة الحسينية المقدسة - كربلاء",
        subtitle = "البث المباشر من الصحن الحسيني الشريف",
        searchQuery = "البث المباشر العتبة الحسينية المقدسة كربلاء مباشر",
        channelUrl = "https://www.youtube.com/@imamhussainorg/streams",
        fallbackVideoId = "LiveKarbalaHussein"
    ),
    AL_ABBAS_SHRINE(
        arabicName = "العتبة العباسية المقدسة - كربلاء",
        subtitle = "البث المباشر من حرم أبي الفضل العباس (ع)",
        searchQuery = "البث المباشر العتبة العباسية المقدسة كربلاء مباشر",
        channelUrl = "https://www.youtube.com/@alkafeelnet/streams",
        fallbackVideoId = "LiveKarbalaAbbas"
    ),
    KARBALA_TV(
        arabicName = "قناة كربلاء الفضائية - مباشر",
        subtitle = "البث المباشر لقناة كربلاء الفضائية",
        searchQuery = "قناة كربلاء الفضائية البث المباشر",
        channelUrl = "https://www.youtube.com/@KarbalaSatelliteChannel/streams",
        fallbackVideoId = "LiveKarbalaTV"
    ),
    IMAM_ALI_SHRINE(
        arabicName = "العتبة العلوية المقدسة - النجف",
        subtitle = "البث المباشر من حرم الإمام علي (ع)",
        searchQuery = "البث المباشر العتبة العلوية المقدسة النجف مباشر",
        channelUrl = "https://www.youtube.com/@ImamAliHolyShrine/streams",
        fallbackVideoId = "LiveNajafAli"
    )
}

enum class PrayerOverlayBackground(val arabicLabel: String) {
    KARBALA_IMAGE("صورة كربلاء"),
    CALM_COLOR("لون هادئ"),
    NONE("بدون صورة")
}

data class PerPrayerConfig(
    val enabled: Boolean = true,
    val customAction: PrayerEntryAction? = null,
    val customPauseDuration: PrayerPauseDuration? = null
)

data class PrayerCityPreset(
    val id: String,
    val arabicName: String,
    val countryArabic: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String
)

data class PrayerSettings(
    val enabled: Boolean = true,
    val perPrayerConfigs: Map<PrayerName, PerPrayerConfig> = PrayerName.entries.associateWith { PerPrayerConfig() },
    val autoDetectLocation: Boolean = false,
    val cityName: String = "كربلاء المقدسة",
    val countryName: String = "العراق",
    val latitude: Double = 32.6160,
    val longitude: Double = 44.0249,
    val timeZoneId: String = "Asia/Baghdad",
    val calculationMethod: PrayerCalculationMethod = PrayerCalculationMethod.JAFARI,
    val preAdhanReminderMinutes: Int = 5, // 0, 5, or 10
    val defaultEntryAction: PrayerEntryAction = PrayerEntryAction.SHOW_SUGGESTIONS,
    val defaultPauseDuration: PrayerPauseDuration = PrayerPauseDuration.MIN_15,
    val autoResumeAfterAdhanOrPause: Boolean = true,
    val selectedMuezzin: PrayerMuezzin = PrayerMuezzin.KARBALA_HUSSEIN_SHRINE,
    val adhanVolumePercent: Int = 85,
    val playFullAdhan: Boolean = true, // false = opening/takbir only
    val overrideSilentMode: Boolean = false,
    val preferredLiveStream: PrayerLiveStreamSource = PrayerLiveStreamSource.IMAM_HUSSEIN_SHRINE,
    val liveStreamAudioOnly: Boolean = false,
    val liveStreamDurationMinutes: Int = 15, // 5, 10, 15, 20, 30, or 0 (unlimited)
    val postAdhanDuaEnabled: Boolean = true,
    val postAdhanDuaAudioEnabled: Boolean = false,
    val postPrayerTaqibatEnabled: Boolean = true,
    val backgroundAdhanEnabled: Boolean = true,
    val backgroundNotificationEnabled: Boolean = true,
    val vibrateOnPrayerAlert: Boolean = true,
    val dndMuteAppDuringPrayer: Boolean = true,
    val overlayBackground: PrayerOverlayBackground = PrayerOverlayBackground.KARBALA_IMAGE,
    val dimScreenDuringAdhan: Boolean = false,
    val religiousOccasionsAlertEnabled: Boolean = true,
    val deferAdhanDuringPhoneCall: Boolean = true
) {
    fun isPrayerEnabled(prayer: PrayerName): Boolean =
        perPrayerConfigs[prayer]?.enabled ?: true

    fun effectiveActionFor(prayer: PrayerName): PrayerEntryAction =
        perPrayerConfigs[prayer]?.customAction ?: defaultEntryAction

    fun effectivePauseDurationFor(prayer: PrayerName): PrayerPauseDuration =
        perPrayerConfigs[prayer]?.customPauseDuration ?: defaultPauseDuration
}

data class DailyPrayerSchedule(
    val dateKey: String, // yyyy-MM-dd
    val cityName: String,
    val method: PrayerCalculationMethod,
    val sunriseTimeMillis: Long,
    val prayerTimesMillis: Map<PrayerName, Long>,
    val computedAtMillis: Long = System.currentTimeMillis(),
    val latitude: Double = 32.6160,
    val longitude: Double = 44.0249,
    val timeZoneId: String = "Asia/Baghdad",
    val isOnlineSynced: Boolean = false
)

data class NextPrayerInfo(
    val prayer: PrayerName,
    val prayerTimeMillis: Long,
    val remainingMillis: Long,
    val formattedTime: String,
    val formattedRemaining: String
)

data class HijriDateInfo(
    val day: Int,
    val month: Int,
    val year: Int,
    val monthArabicName: String,
    val weekdayArabic: String
) {
    val formattedArabic: String
        get() = "$weekdayArabic، $day $monthArabicName $year هـ"
}

data class ReligiousOccasion(
    val id: String,
    val titleArabic: String,
    val subtitleArabic: String,
    val recommendedDuaTitle: String,
    val recommendedDuaText: String,
    val suggestedLiveSource: PrayerLiveStreamSource
)

enum class PrayerOverlayPhase {
    IDLE,
    SUGGESTION_PROMPT,
    PLAYING_ADHAN,
    PLAYING_KARBALA_LIVE,
    PAUSED_COUNTDOWN,
    POST_ADHAN_DUA,
    DEFERRED_CALL_WAITING
}

data class SavedPrayerMediaSnapshot(
    val songId: String? = null,
    val songTitle: String = "",
    val positionSeconds: Int = 0,
    val wasPlayingVideoOrAudio: Boolean = false,
    val wasPlayingShorts: Boolean = false,
    val wasExpanded: Boolean = false,
    val capturedAtMillis: Long = System.currentTimeMillis()
)

data class PrayerRuntimeState(
    val phase: PrayerOverlayPhase = PrayerOverlayPhase.IDLE,
    val activePrayer: PrayerName? = null,
    val activePrayerTimeFormatted: String = "",
    val isPreviewMode: Boolean = false,
    val remainingPauseSeconds: Int = 0,
    val isManualResumeOnly: Boolean = false,
    val savedSnapshot: SavedPrayerMediaSnapshot? = null,
    val snoozedPrayer: PrayerName? = null,
    val snoozedUntilMillis: Long = 0L,
    val isAdhanPlayingAudio: Boolean = false,
    val isPostAdhanDuaSpeaking: Boolean = false,
    val isKarbalaLiveActive: Boolean = false,
    val karbalaLiveStatusMessage: String? = null,
    val preReminderBannerText: String? = null,
    val activeOccasion: ReligiousOccasion? = null
) {
    val isOverlayVisible: Boolean
        get() = phase != PrayerOverlayPhase.IDLE

    val isBlockingAutoPlayNext: Boolean
        get() = phase != PrayerOverlayPhase.IDLE || isKarbalaLiveActive

    val isPausingShorts: Boolean
        get() = phase == PrayerOverlayPhase.SUGGESTION_PROMPT ||
            phase == PrayerOverlayPhase.PLAYING_ADHAN ||
            phase == PrayerOverlayPhase.PAUSED_COUNTDOWN ||
            phase == PrayerOverlayPhase.POST_ADHAN_DUA ||
            phase == PrayerOverlayPhase.DEFERRED_CALL_WAITING ||
            phase == PrayerOverlayPhase.PLAYING_KARBALA_LIVE

    val shouldDimScreen: Boolean
        get() = phase == PrayerOverlayPhase.PLAYING_ADHAN
}

data class PrayerCountryGroup(
    val countryCode: String,
    val countryArabic: String,
    val unitSingularArabic: String,
    val unitPluralArabic: String,
    val cities: List<PrayerCityPreset>
) {
    fun formattedCountArabic(): String {
        val count = cities.size
        return when {
            count == 1 -> "1 $unitSingularArabic"
            count == 2 -> if (unitSingularArabic == "محافظة") "محافظتان" else "مدينتان"
            count in 3..10 -> "$count $unitPluralArabic"
            else -> "$count $unitSingularArabic"
        }
    }
}

object PrayerCityCatalog {
    val cities: List<PrayerCityPreset> = listOf(
        // العراق — جميع المحافظات الثمانية عشر (18 محافظة) بتوقيت بغداد الدقيق (Asia/Baghdad, UTC+3)
        PrayerCityPreset("baghdad", "بغداد", "العراق", 33.3152, 44.3661, "Asia/Baghdad"),
        PrayerCityPreset("karbala", "كربلاء المقدسة", "العراق", 32.6160, 44.0249, "Asia/Baghdad"),
        PrayerCityPreset("najaf", "النجف الأشرف", "العراق", 31.9959, 44.3146, "Asia/Baghdad"),
        PrayerCityPreset("basra", "البصرة", "العراق", 30.5085, 47.7804, "Asia/Baghdad"),
        PrayerCityPreset("mosul", "نينوى (الموصل)", "العراق", 36.3489, 43.1577, "Asia/Baghdad"),
        PrayerCityPreset("erbil", "أربيل", "العراق", 36.1911, 44.0092, "Asia/Baghdad"),
        PrayerCityPreset("sulaymaniyah", "السليمانية", "العراق", 35.5650, 45.4329, "Asia/Baghdad"),
        PrayerCityPreset("duhok", "دهوك", "العراق", 36.8671, 42.9884, "Asia/Baghdad"),
        PrayerCityPreset("kirkuk", "كركوك", "العراق", 35.4681, 44.3922, "Asia/Baghdad"),
        PrayerCityPreset("anbar", "الأنبار (الرمادي)", "العراق", 33.4258, 43.2992, "Asia/Baghdad"),
        PrayerCityPreset("hilla", "بابل (الحلة)", "العراق", 32.4637, 44.4196, "Asia/Baghdad"),
        PrayerCityPreset("diyala", "ديالى (بعقوبة)", "العراق", 33.7486, 44.6436, "Asia/Baghdad"),
        PrayerCityPreset("wasit", "واسط (الكوت)", "العراق", 32.5128, 45.8182, "Asia/Baghdad"),
        PrayerCityPreset("maysan", "ميسان (العمارة)", "العراق", 31.8359, 47.1448, "Asia/Baghdad"),
        PrayerCityPreset("nasiriyah", "ذي قار (الناصرية)", "العراق", 31.0580, 46.2573, "Asia/Baghdad"),
        PrayerCityPreset("samawa", "المثنى (السماوة)", "العراق", 31.3320, 45.2944, "Asia/Baghdad"),
        PrayerCityPreset("qadisiyyah", "القادسية (الديوانية)", "العراق", 31.9929, 44.9255, "Asia/Baghdad"),
        PrayerCityPreset("saladin", "صلاح الدين (تكريت)", "العراق", 34.6158, 43.6786, "Asia/Baghdad"),

        // السعودية
        PrayerCityPreset("makkah", "مكة المكرمة", "السعودية", 21.4225, 39.8262, "Asia/Riyadh"),
        PrayerCityPreset("madinah", "المدينة المنورة", "السعودية", 24.4672, 39.6112, "Asia/Riyadh"),
        PrayerCityPreset("riyadh", "الرياض", "السعودية", 24.7136, 46.6753, "Asia/Riyadh"),
        PrayerCityPreset("jeddah", "جدة", "السعودية", 21.4858, 39.1925, "Asia/Riyadh"),
        PrayerCityPreset("qatif", "القطيف", "السعودية", 26.5654, 50.0089, "Asia/Riyadh"),

        // الكويت
        PrayerCityPreset("kuwait", "الكويت", "الكويت", 29.3759, 47.9774, "Asia/Kuwait"),

        // البحرين
        PrayerCityPreset("manama", "المنامة", "البحرين", 26.2285, 50.5860, "Asia/Bahrain"),

        // قطر
        PrayerCityPreset("doha", "الدوحة", "قطر", 25.2854, 51.5310, "Asia/Qatar"),

        // الإمارات
        PrayerCityPreset("dubai", "دبي", "الإمارات", 25.2048, 55.2708, "Asia/Dubai"),
        PrayerCityPreset("abudhabi", "أبو ظبي", "الإمارات", 24.4539, 54.3773, "Asia/Dubai"),

        // عمان
        PrayerCityPreset("muscat", "مسقط", "عمان", 23.5880, 58.3829, "Asia/Muscat"),

        // مصر
        PrayerCityPreset("cairo", "القاهرة", "مصر", 30.0444, 31.2357, "Africa/Cairo"),
        PrayerCityPreset("alexandria", "الإسكندرية", "مصر", 31.2001, 29.9187, "Africa/Cairo"),

        // الأردن
        PrayerCityPreset("amman", "عمّان", "الأردن", 31.9454, 35.9284, "Asia/Amman"),

        // سوريا
        PrayerCityPreset("damascus", "دمشق", "سوريا", 33.5138, 36.2765, "Asia/Damascus"),

        // لبنان
        PrayerCityPreset("beirut", "بيروت", "لبنان", 33.8938, 35.5018, "Asia/Beirut"),

        // فلسطين
        PrayerCityPreset("jerusalem", "القدس", "فلسطين", 31.7683, 35.2137, "Asia/Jerusalem"),

        // اليمن
        PrayerCityPreset("sanaa", "صنعاء", "اليمن", 15.3694, 44.1910, "Asia/Aden"),

        // إيران
        PrayerCityPreset("qom", "قم المقدسة", "إيران", 34.6416, 50.8746, "Asia/Tehran"),
        PrayerCityPreset("mashhad", "مشهد المقدسة", "إيران", 36.2605, 59.6168, "Asia/Tehran"),
        PrayerCityPreset("tehran", "طهران", "إيران", 35.6892, 51.3890, "Asia/Tehran"),

        // تركيا
        PrayerCityPreset("istanbul", "إسطنبول", "تركيا", 41.0082, 28.9784, "Europe/Istanbul"),

        // بريطانيا
        PrayerCityPreset("london", "لندن", "بريطانيا", 51.5072, -0.1276, "Europe/London")
    )

    private val countryCodeMap: Map<String, String> = mapOf(
        "العراق" to "iq",
        "السعودية" to "sa",
        "الكويت" to "kw",
        "البحرين" to "bh",
        "قطر" to "qa",
        "الإمارات" to "ae",
        "عمان" to "om",
        "مصر" to "eg",
        "الأردن" to "jo",
        "سوريا" to "sy",
        "لبنان" to "lb",
        "فلسطين" to "ps",
        "اليمن" to "ye",
        "إيران" to "ir",
        "تركيا" to "tr",
        "بريطانيا" to "gb"
    )

    val countryGroups: List<PrayerCountryGroup> by lazy {
        cities.groupBy { it.countryArabic }.map { (country, list) ->
            val isGovernorateCountry = country == "العراق"
            PrayerCountryGroup(
                countryCode = countryCodeMap[country] ?: country,
                countryArabic = country,
                unitSingularArabic = if (isGovernorateCountry) "محافظة" else "مدينة",
                unitPluralArabic = if (isGovernorateCountry) "محافظات" else "مدن",
                cities = list
            )
        }
    }

    val iraqGovernorates: List<PrayerCityPreset>
        get() = cities.filter { it.countryArabic == "العراق" }

    fun findNearestCity(latitude: Double, longitude: Double): PrayerCityPreset {
        return cities.minByOrNull { city ->
            val dLat = city.latitude - latitude
            val dLng = city.longitude - longitude
            dLat * dLat + dLng * dLng
        } ?: cities.first()
    }
}

enum class PrayerDuaDownloadStatus {
    NOT_DOWNLOADED,
    RESOLVING,
    DOWNLOADING,
    DOWNLOADED,
    ERROR
}

enum class DuaPlaybackMode {
    NONE,
    RECORDED_OFFLINE,
    RECORDED_ONLINE,
    TTS_VOICE
}

data class ResolvedDuaAudioSource(
    val url: String,
    val headers: Map<String, String> = emptyMap()
)

data class PrayerDuaTrack(
    val id: String,
    val titleArabic: String,
    val reciterArabic: String,
    val categoryArabic: String,
    val duaText: String,
    val youtubeSearchQuery: String,
    val fallbackAudioUrl: String? = null,
    val fallbackAudioUrls: List<String> = emptyList()
)

data class PrayerDuaDownloadState(
    val duaId: String,
    val status: PrayerDuaDownloadStatus = PrayerDuaDownloadStatus.NOT_DOWNLOADED,
    val progress: Float = 0f,
    val fileSizeBytes: Long = 0L,
    val localFilePath: String? = null,
    val errorMessage: String? = null
) {
    val isDownloaded: Boolean
        get() = status == PrayerDuaDownloadStatus.DOWNLOADED && !localFilePath.isNullOrBlank()
}

data class PrayerDuaLibraryState(
    val downloads: Map<String, PrayerDuaDownloadState> = emptyMap(),
    val activeDuaId: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackMode: DuaPlaybackMode = DuaPlaybackMode.NONE,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val downloadedCount: Int
        get() = downloads.values.count { it.isDownloaded }
}

object PrayerSupplications {
    const val POST_ADHAN_DUA_ID = "dua_post_adhan"
    const val POST_ADHAN_DUA_TITLE = "دعاء ما بعد الأذان"
    const val POST_ADHAN_DUA_TEXT =
        "اللّهُمَّ رَبَّ هذِهِ الدَّعْوَةِ التَّامَّةِ وَالصَّلاةِ القائِمَةِ، آتِ مُحَمَّداً الوَسيلَةَ وَالفَضيلَةَ، وَابْعَثْهُ مَقاماً مَحْموداً الَّذي وَعَدْتَهُ، اللّهُمَّ صَلِّ عَلى مُحَمَّدٍ وَآلِ مُحَمَّدٍ وَعَجِّلْ فَرَجَهُمْ."

    val SHORT_TAQIBAT: List<Pair<String, String>> = listOf(
        "تسبيح الزهراء (عليها السلام)" to
            "الله أكبر (34 مرة) • الحمد لله (33 مرة) • سبحان الله (33 مرة)",
        "آية الكرسي" to
            "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ ۚ لَا تَأْخُذُهُ سِنَةٌ وَلَا نَوْمٌ...",
        "دعاء الفرج" to
            "اللّهُمَّ كُنْ لِوَلِيِّكَ الحُجَّةِ بْنِ الحَسَنِ صَلَواتُكَ عَلَيْهِ وَعَلى آبائِهِ في هذِهِ السَّاعَةِ وَفي كُلِّ ساعَةٍ وَلِيّاً وَحافِظاً وَقائِداً وَناصِراً وَدَليلاً وَعَيْناً حَتّى تُسْكِنَهُ أَرْضَكَ طَوْعاً وَتُمَتِّعَهُ فيها طَويلاً."
    )

    val RECORDED_DUAS: List<PrayerDuaTrack> = listOf(
        PrayerDuaTrack(
            id = POST_ADHAN_DUA_ID,
            titleArabic = POST_ADHAN_DUA_TITLE,
            reciterArabic = "بصوت مسجل خاشع",
            categoryArabic = "بعد الأذان",
            duaText = POST_ADHAN_DUA_TEXT,
            youtubeSearchQuery = "دعاء بعد الاذان اللهم رب هذه الدعوة التامة صوت خاشع"
        ),
        PrayerDuaTrack(
            id = "dua_faraj",
            titleArabic = "دعاء الفرج (اللهم كن لوليك)",
            reciterArabic = "أباذر الحلواجي",
            categoryArabic = "تعقيبات الصلاة",
            duaText = "اللّهُمَّ كُنْ لِوَلِيِّكَ الحُجَّةِ بْنِ الحَسَنِ صَلَواتُكَ عَلَيْهِ وَعَلى آبائِهِ في هذِهِ السَّاعَةِ وَفي كُلِّ ساعَةٍ وَلِيّاً وَحافِظاً وَقائِداً وَناصِراً وَدَليلاً وَعَيْناً حَتّى تُسْكِنَهُ أَرْضَكَ طَوْعاً وَتُمَتِّعَهُ فيها طَويلاً.",
            youtubeSearchQuery = "دعاء الفرج اللهم كن لوليك الحجة بن الحسن اباذر الحلواجي"
        ),
        PrayerDuaTrack(
            id = "dua_kumayl",
            titleArabic = "دعاء كميل بن زياد",
            reciterArabic = "باسم الكربلائي",
            categoryArabic = "ليلة الجمعة",
            duaText = "اللّهُمَّ إِنِّي أَسْأَلُكَ بِرَحْمَتِكَ الَّتي وَسِعَتْ كُلَّ شَيْءٍ، وَبِقُوَّتِكَ الَّتي قَهَرْتَ بِها كُلَّ شَيْءٍ وَخَضَعَ لَها كُلُّ شَيْءٍ وَذَلَّ لَها كُلُّ شَيْءٍ، وَبِجَبَروتِكَ الَّتي غَلَبْتَ بِها كُلَّ شَيْءٍ.",
            youtubeSearchQuery = "دعاء كميل بصوت باسم الكربلائي كامل"
        ),
        PrayerDuaTrack(
            id = "dua_tawassul",
            titleArabic = "دعاء التوسل",
            reciterArabic = "أباذر الحلواجي",
            categoryArabic = "الأدعية المأثورة",
            duaText = "اللّهُمَّ إِنِّي أَسْأَلُكَ وَأَتَوَجَّهُ إِلَيْكَ بِنَبِيِّكَ نَبِيِّ الرَّحْمَةِ مُحَمَّدٍ صَلَّى اللهُ عَلَيْهِ وَآلِهِ، يا أَبا القاسِمِ يا رَسولَ اللهِ يا إِمامَ الرَّحْمَةِ يا سَيِّدَنا وَمَوْلانا إِنَّا تَوَجَّهْنا وَاسْتَشْفَعْنا وَتَوَسَّلْنا بِكَ إِلَى اللهِ.",
            youtubeSearchQuery = "دعاء التوسل بصوت اباذر الحلواجي"
        ),
        PrayerDuaTrack(
            id = "dua_sabah",
            titleArabic = "دعاء الصباح لأمير المؤمنين (ع)",
            reciterArabic = "ميثم التمار",
            categoryArabic = "أدعية الصباح",
            duaText = "اللّهُمَّ يا مَنْ دَلَعَ لِسانَ الصَّباحِ بِنُطْقِ تَبَلُّجِهِ، وَسَرَّحَ قِطَعَ اللَّيْلِ المُظْلِمِ بِغَياهِبِ تَلَجْلُجِهِ، وَأَتْقَنَ صُنْعَ الفَلَكِ الدَّوَّارِ في مَقاديرِ تَبَرُّجِهِ.",
            youtubeSearchQuery = "دعاء الصباح بصوت ميثم التمار"
        ),
        PrayerDuaTrack(
            id = "dua_ahd",
            titleArabic = "دعاء العهد",
            reciterArabic = "أباذر الحلواجي",
            categoryArabic = "بعد صلاة الفجر",
            duaText = "اللّهُمَّ رَبَّ النُّورِ العَظيمِ وَرَبَّ الكُرْسِيِّ الرَّفيعِ وَرَبَّ البَحْرِ المَسْجورِ وَمُنْزِلَ التَّوْراةِ وَالإِنْجيلِ وَالزَّبورِ وَرَبَّ الظِّلِّ وَالحَرورِ.",
            youtubeSearchQuery = "دعاء العهد بصوت اباذر الحلواجي"
        ),
        PrayerDuaTrack(
            id = "ziyarat_ashura",
            titleArabic = "زيارة عاشوراء الشريفة",
            reciterArabic = "ميثم التمار",
            categoryArabic = "الزيارات",
            duaText = "السَّلامُ عَلَيْكَ يا أبا عَبْدِ اللهِ، السَّلامُ عَلَيْكَ يا ابْنَ رَسولِ اللهِ، السَّلامُ عَلَيْكَ يا خِيَرَةَ اللهِ وَابْنَ خِيَرَتِهِ، السَّلامُ عَلَيْكَ وَعَلى الأَرْواحِ الَّتي حَلَّتْ بِفِنائِكَ.",
            youtubeSearchQuery = "زيارة عاشوراء بصوت ميثم التمار"
        ),
        PrayerDuaTrack(
            id = "dua_ayat_kursi",
            titleArabic = "آية الكرسي وتسبيح التعقيب",
            reciterArabic = "الشيخ عبد الباسط عبد الصمد",
            categoryArabic = "تعقيبات الصلاة",
            duaText = "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ ۚ لَا تَأْخُذُهُ سِنَةٌ وَلَا نَوْمٌ ۚ لَّهُ مَا فِي السَّمَاوَاتِ وَمَا فِي الْأَرْضِ ۗ مَن ذَا الَّذِي يَشْفَعُ عِندَهُ إِلَّا بِإِذْنِهِ.",
            youtubeSearchQuery = "آية الكرسي بصوت عبد الباسط عبد الصمد"
        )
    )

    fun findTrackById(id: String): PrayerDuaTrack? = RECORDED_DUAS.firstOrNull { it.id == id }
}
