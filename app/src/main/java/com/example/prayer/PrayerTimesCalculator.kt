package com.example.prayer

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object PrayerTimesCalculator {

    private const val KAABA_LAT = 21.422487
    private const val KAABA_LNG = 39.826206

    private val HIJRI_MONTHS_AR = listOf(
        "محرم",
        "صفر",
        "ربيع الأول",
        "ربيع الآخر",
        "جمادى الأولى",
        "جمادى الآخرة",
        "رجب",
        "شعبان",
        "رمضان",
        "شوال",
        "ذو القعدة",
        "ذو الحجة"
    )

    private val WEEKDAYS_AR = mapOf(
        Calendar.SATURDAY to "السبت",
        Calendar.SUNDAY to "الأحد",
        Calendar.MONDAY to "الاثنين",
        Calendar.TUESDAY to "الثلاثاء",
        Calendar.WEDNESDAY to "الأربعاء",
        Calendar.THURSDAY to "الخميس",
        Calendar.FRIDAY to "الجمعة"
    )

    private val EXEMPT_MEDIA_KEYWORDS = listOf(
        "أذان",
        "اذان",
        "الاذان",
        "الأذان",
        "adhan",
        "azan",
        "دعاء",
        "دعء",
        "الدعاء",
        "مناجاة",
        "زيارة عاشوراء",
        "زيارة وارث",
        "دعاء كميل",
        "دعاء الندبة",
        "دعاء التوسل",
        "دعاء الصباح",
        "دعاء الفرج",
        "كربلاء مباشر",
        "بث مباشر كربلاء",
        "البث المباشر من كربلاء",
        "العتبة الحسينية",
        "العتبة العباسية",
        "العتبة العلوية",
        "قناة كربلاء",
        "karbala live",
        "imam hussain live",
        "imam hussein live",
        "dua "
    )

    fun isExemptReligiousMedia(
        title: String?,
        channelName: String? = null,
        url: String? = null,
        isPrayerLiveActive: Boolean = false
    ): Boolean {
        if (isPrayerLiveActive) return true
        val combined = listOfNotNull(title, channelName, url)
            .joinToString(" ")
            .lowercase(Locale.ROOT)
        if (combined.isBlank()) return false
        return EXEMPT_MEDIA_KEYWORDS.any { keyword ->
            combined.contains(keyword.lowercase(Locale.ROOT))
        }
    }

    fun formatDateKey(timeMillis: Long, timeZoneId: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = resolveTimeZone(timeZoneId)
        }
        return sdf.format(Date(timeMillis))
    }

    fun formatTimeArabic(timeMillis: Long, timeZoneId: String): String {
        val cal = Calendar.getInstance(resolveTimeZone(timeZoneId)).apply {
            timeInMillis = timeMillis
        }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val isPm = hour24 >= 12
        val hour12 = when (val h = hour24 % 12) {
            0 -> 12
            else -> h
        }
        val suffix = if (isPm) "م" else "ص"
        return String.format(Locale.US, "%02d:%02d %s", hour12, minute, suffix)
    }

    fun formatRemainingArabic(remainingMillis: Long): String {
        val totalSeconds = (remainingMillis.coerceAtLeast(0L) / 1000L).toInt()
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return when {
            hours > 0 -> String.format(Locale.US, "%d س %02d د", hours, minutes)
            minutes > 0 -> String.format(Locale.US, "%d د %02d ث", minutes, seconds)
            else -> String.format(Locale.US, "%d ث", seconds)
        }
    }

    fun formatCountdownMmSs(remainingSeconds: Int): String {
        val safe = remainingSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun calculateDailySchedule(
        settings: PrayerSettings,
        dayMillis: Long = System.currentTimeMillis()
    ): DailyPrayerSchedule {
        val tz = resolveTimeZone(settings.timeZoneId)
        val cal = Calendar.getInstance(tz).apply {
            timeInMillis = dayMillis
        }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)

        val dayStartCal = Calendar.getInstance(tz).apply {
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val baseMillis = dayStartCal.timeInMillis
        // Sample timezone offset at local midday to stay accurate on DST transition days
        val tzOffsetHours = tz.getOffset(baseMillis + 12L * 3_600_000L) / 3_600_000.0
        val tzLngAdjustment = tzOffsetHours - settings.longitude / 15.0

        val jDate = julianDate(year, month, day) - settings.longitude / (15.0 * 24.0)
        val method = settings.calculationMethod
        val sunriseAngle = 0.8333

        // Initial prayer time estimates (fraction of day) refined iteratively via PrayTimes algorithm
        var fajrT = 5.0 / 24.0
        var sunriseT = 6.0 / 24.0
        var dhuhrT = 12.0 / 24.0
        var asrT = 13.0 / 24.0
        var sunsetT = 18.0 / 24.0
        var maghribT = 18.0 / 24.0
        var ishaT = 18.0 / 24.0

        var fajrHours = 5.0
        var sunriseHours = 6.0
        var dhuhrHours = 12.0
        var asrHours = 15.5
        var sunsetHours = 18.0
        var maghribHours = 18.25
        var ishaHours = 19.5

        repeat(2) {
            dhuhrHours = midDay(jDate + dhuhrT)
            sunriseHours = sunAngleTime(jDate + sunriseT, sunriseAngle, settings.latitude, ccw = true)
            sunsetHours = sunAngleTime(jDate + sunsetT, sunriseAngle, settings.latitude, ccw = false)
            fajrHours = sunAngleTime(jDate + fajrT, method.fajrAngle, settings.latitude, ccw = true)
            asrHours = asrTime(jDate + asrT, 1.0, settings.latitude)
            maghribHours = when {
                method.maghribAngle != null ->
                    sunAngleTime(jDate + maghribT, method.maghribAngle, settings.latitude, ccw = false)
                else ->
                    sunsetHours + (method.maghribMinutesAfterSunset / 60.0)
            }
            ishaHours = when {
                method.ishaAngle != null ->
                    sunAngleTime(jDate + ishaT, method.ishaAngle, settings.latitude, ccw = false)
                method.ishaMinutesAfterMaghrib != null ->
                    maghribHours + (method.ishaMinutesAfterMaghrib / 60.0)
                else ->
                    maghribHours + 1.5
            }

            fajrT = fajrHours / 24.0
            sunriseT = sunriseHours / 24.0
            dhuhrT = dhuhrHours / 24.0
            asrT = asrHours / 24.0
            sunsetT = sunsetHours / 24.0
            maghribT = maghribHours / 24.0
            ishaT = ishaHours / 24.0
        }

        // Convert from local solar hours to local standard wall-clock hours
        val localFajr = fajrHours + tzLngAdjustment
        val localSunrise = sunriseHours + tzLngAdjustment
        val localDhuhr = dhuhrHours + tzLngAdjustment + (1.0 / 60.0) // 1 min ihtiyat safety
        val localAsr = asrHours + tzLngAdjustment
        val localMaghrib = maghribHours + tzLngAdjustment
        val localIsha = ishaHours + tzLngAdjustment

        fun hoursToMillis(hours: Double): Long {
            val safeHours = if (hours.isNaN() || hours.isInfinite()) 12.0 else hours.coerceIn(0.0, 23.98)
            val totalMinutes = (safeHours * 60.0).roundToInt().coerceIn(0, 23 * 60 + 59)
            val hourOfDay = totalMinutes / 60
            val minuteOfHour = totalMinutes % 60
            return Calendar.getInstance(tz).apply {
                set(year, month - 1, day, hourOfDay, minuteOfHour, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val timesMap = linkedMapOf(
            PrayerName.FAJR to hoursToMillis(localFajr),
            PrayerName.DHUHR to hoursToMillis(localDhuhr),
            PrayerName.ASR to hoursToMillis(localAsr),
            PrayerName.MAGHRIB to hoursToMillis(localMaghrib),
            PrayerName.ISHA to hoursToMillis(localIsha)
        )

        return DailyPrayerSchedule(
            dateKey = formatDateKey(dayMillis, settings.timeZoneId),
            cityName = settings.cityName,
            method = method,
            sunriseTimeMillis = hoursToMillis(localSunrise),
            prayerTimesMillis = timesMap,
            computedAtMillis = System.currentTimeMillis(),
            latitude = settings.latitude,
            longitude = settings.longitude,
            timeZoneId = settings.timeZoneId,
            isOnlineSynced = false
        )
    }

    fun resolveNextPrayer(
        settings: PrayerSettings,
        todaySchedule: DailyPrayerSchedule,
        nowMillis: Long = System.currentTimeMillis()
    ): NextPrayerInfo {
        val ordered = PrayerName.entries
        for (prayer in ordered) {
            val timeMs = todaySchedule.prayerTimesMillis[prayer] ?: continue
            if (timeMs > nowMillis) {
                val remaining = (timeMs - nowMillis).coerceAtLeast(0L)
                return NextPrayerInfo(
                    prayer = prayer,
                    prayerTimeMillis = timeMs,
                    remainingMillis = remaining,
                    formattedTime = formatTimeArabic(timeMs, settings.timeZoneId),
                    formattedRemaining = formatRemainingArabic(remaining)
                )
            }
        }
        val tomorrowSchedule = calculateDailySchedule(settings, nowMillis + 86_400_000L)
        val tomorrowFajr = tomorrowSchedule.prayerTimesMillis[PrayerName.FAJR] ?: (nowMillis + 3_600_000L)
        val remaining = (tomorrowFajr - nowMillis).coerceAtLeast(0L)
        return NextPrayerInfo(
            prayer = PrayerName.FAJR,
            prayerTimeMillis = tomorrowFajr,
            remainingMillis = remaining,
            formattedTime = formatTimeArabic(tomorrowFajr, settings.timeZoneId),
            formattedRemaining = formatRemainingArabic(remaining)
        )
    }

    /**
     * Exact great-circle Qibla bearing in degrees clockwise from True North (0..360).
     */
    fun calculateQiblaBearing(latitude: Double, longitude: Double): Float {
        val phi1 = Math.toRadians(latitude)
        val phi2 = Math.toRadians(KAABA_LAT)
        val deltaLambda = Math.toRadians(KAABA_LNG - longitude)
        val y = sin(deltaLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
        val bearing = (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
        return bearing.toFloat()
    }

    /**
     * Great-circle Haversine distance to Makkah in kilometers.
     */
    fun calculateDistanceToMakkahKm(latitude: Double, longitude: Double): Int {
        val r = 6371.0
        val dLat = Math.toRadians(KAABA_LAT - latitude)
        val dLng = Math.toRadians(KAABA_LNG - longitude)
        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(Math.toRadians(latitude)) * cos(Math.toRadians(KAABA_LAT)) *
            sin(dLng / 2.0) * sin(dLng / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return (r * c).roundToInt()
    }

    /**
     * Kuwaiti / Tabular Islamic Calendar conversion (accurate offline Hijri date).
     */
    fun calculateHijriDate(
        nowMillis: Long = System.currentTimeMillis(),
        timeZoneId: String = TimeZone.getDefault().id
    ): HijriDateInfo {
        val cal = Calendar.getInstance(resolveTimeZone(timeZoneId)).apply {
            timeInMillis = nowMillis
        }
        val gYear = cal.get(Calendar.YEAR)
        val gMonth = cal.get(Calendar.MONTH) + 1
        val gDay = cal.get(Calendar.DAY_OF_MONTH)
        val weekday = WEEKDAYS_AR[cal.get(Calendar.DAY_OF_WEEK)] ?: ""

        var jd = gregorianToJulianDay(gYear, gMonth, gDay)
        val l = jd - 1948440 + 10632
        val n = floor((l - 1.0) / 10631.0).toInt()
        val l2 = l - 10631 * n + 354
        val j = (floor((10985.0 - l2) / 5316.0).toInt()) * (floor((50.0 * l2) / 17719.0).toInt()) +
            (floor(l2 / 5670.0).toInt()) * (floor((43.0 * l2) / 15238.0).toInt())
        val l3 = l2 - (floor((30.0 - j) / 15.0).toInt()) * (floor((17719.0 * j) / 50.0).toInt()) -
            (floor(j / 16.0).toInt()) * (floor((15238.0 * j) / 43.0).toInt()) + 29
        val hMonth = floor((24.0 * l3) / 709.0).toInt().coerceIn(1, 12)
        val hDay = (l3 - floor((709.0 * hMonth) / 24.0).toInt()).coerceIn(1, 30)
        val hYear = 30 * n + j - 30

        return HijriDateInfo(
            day = hDay,
            month = hMonth,
            year = hYear,
            monthArabicName = HIJRI_MONTHS_AR[hMonth - 1],
            weekdayArabic = weekday
        )
    }

    fun detectReligiousOccasion(
        hijri: HijriDateInfo,
        dayOfWeek: Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK),
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): ReligiousOccasion? {
        return when {
            hijri.month == 1 && hijri.day in 1..10 -> ReligiousOccasion(
                id = "muharram_ashura",
                titleArabic = if (hijri.day == 10) "يوم عاشوراء الحزين" else "عشرة محرم الحرام",
                subtitleArabic = "عظّم الله أجورنا وأجوركم بذكرى استشهاد الإمام الحسين (ع)",
                recommendedDuaTitle = "زيارة عاشوراء",
                recommendedDuaText = "السَّلامُ عَلَيْكَ يا أبا عَبْدِ اللهِ، السَّلامُ عَلَيْكَ يا ابْنَ رَسولِ اللهِ، السَّلامُ عَلَيْكَ وَعَلى الأَرْواحِ الَّتي حَلَّتْ بِفِنائِكَ...",
                suggestedLiveSource = PrayerLiveStreamSource.IMAM_HUSSEIN_SHRINE
            )
            hijri.month == 2 && hijri.day == 20 -> ReligiousOccasion(
                id = "arbaeen",
                titleArabic = "ذكرى أربعين الإمام الحسين (ع)",
                subtitleArabic = "بث مباشر من كربلاء المقدسة ومسير الزائرين",
                recommendedDuaTitle = "زيارة الأربعين",
                recommendedDuaText = "السَّلامُ عَلى وَلِيِّ اللهِ وَحَبيبِهِ، السَّلامُ عَلى خَليلِ اللهِ وَنَجيبِهِ، السَّلامُ عَلى صَفِيِّ اللهِ وَابْنِ صَفِيِّهِ...",
                suggestedLiveSource = PrayerLiveStreamSource.IMAM_HUSSEIN_SHRINE
            )
            hijri.month == 3 && hijri.day in listOf(12, 17) -> ReligiousOccasion(
                id = "mawlid",
                titleArabic = "ذكرى المولد النبوي الشريف",
                subtitleArabic = "مبارك لكم مولد سيد الكائنات محمد (ص)",
                recommendedDuaTitle = "الصلاة على النبي وآله",
                recommendedDuaText = "اللّهُمَّ صَلِّ عَلى مُحَمَّدٍ وَآلِ مُحَمَّدٍ كَما صَلَّيْتَ وَبارَكْتَ وَتَرَحَّمْتَ عَلى إِبْراهيمَ وَآلِ إِبْراهيمَ إِنَّكَ حَميدٌ مَجيدٌ.",
                suggestedLiveSource = PrayerLiveStreamSource.KARBALA_TV
            )
            hijri.month == 8 && hijri.day == 15 -> ReligiousOccasion(
                id = "mid_shaban",
                titleArabic = "ليلة النصف من شعبان المباركة",
                subtitleArabic = "ذكرى ولادة الإمام المهدي المنتظر (عج)",
                recommendedDuaTitle = "دعاء الفرج المبارك",
                recommendedDuaText = "اللّهُمَّ كُنْ لِوَلِيِّكَ الحُجَّةِ بْنِ الحَسَنِ صَلَواتُكَ عَلَيْهِ وَعَلى آبائِهِ في هذِهِ السَّاعَةِ وَفي كُلِّ ساعَةٍ وَلِيّاً وَحافِظاً.",
                suggestedLiveSource = PrayerLiveStreamSource.IMAM_HUSSEIN_SHRINE
            )
            hijri.month == 9 && hijri.day in listOf(19, 21, 23, 27) -> ReligiousOccasion(
                id = "laylat_al_qadr",
                titleArabic = "ليالي القدر المباركة",
                subtitleArabic = "ليلة القدر خيرٌ من ألف شهر — لا تنسوا الدعاء والاستغفار",
                recommendedDuaTitle = "دعاء ليلة القدر",
                recommendedDuaText = "اللّهُمَّ إِنِّي أَسْأَلُكَ بِكِتابِكَ المُنْزَلِ وَما فيهِ، اللّهُمَّ إِنَّكَ عَفُوٌّ كَريمٌ تُحِبُّ العَفْوَ فَاعْفُ عَنِّي.",
                suggestedLiveSource = PrayerLiveStreamSource.IMAM_ALI_SHRINE
            )
            hijri.month == 9 -> ReligiousOccasion(
                id = "ramadan",
                titleArabic = "شهر رمضان المبارك",
                subtitleArabic = "تقبّل الله صيامكم وقيامكم وصالح أعمالكم",
                recommendedDuaTitle = "دعاء الافتتاح",
                recommendedDuaText = "اللّهُمَّ إِنِّي أَفْتَتِحُ الثَّناءَ بِحَمْدِكَ، وَأَنْتَ مُسَدِّدٌ لِلصَّوابِ بِمَنِّكَ، وَأَيْقَنْتُ أَنَّكَ أَنْتَ أَرْحَمُ الرَّاحِمينَ.",
                suggestedLiveSource = PrayerLiveStreamSource.IMAM_HUSSEIN_SHRINE
            )
            hijri.month == 10 && hijri.day in 1..3 -> ReligiousOccasion(
                id = "eid_fitr",
                titleArabic = "عيد الفطر المبارك",
                subtitleArabic = "كل عام وأنتم بخير وتقبّل الله طاعاتكم",
                recommendedDuaTitle = "دعاء يوم العيد",
                recommendedDuaText = "اللّهُمَّ أَهْلَ الكِبْرِياءِ وَالعَظَمَةِ، وَأَهْلَ الجودِ وَالجَبَروتِ، أَسْأَلُكَ بِحَقِّ هذَا اليَوْمِ أَنْ تُصَلِّيَ عَلى مُحَمَّدٍ وَآلِ مُحَمَّدٍ.",
                suggestedLiveSource = PrayerLiveStreamSource.KARBALA_TV
            )
            hijri.month == 12 && hijri.day == 9 -> ReligiousOccasion(
                id = "arafah",
                titleArabic = "يوم عرفة المبارك",
                subtitleArabic = "يوم الدعاء والمغفرة وزيارة الإمام الحسين (ع)",
                recommendedDuaTitle = "دعاء الإمام الحسين يوم عرفة",
                recommendedDuaText = "الحَمْدُ للهِ الَّذي لَيْسَ لِقَضائِهِ دافِعٌ وَلا لِعَطائِهِ مانِعٌ وَلا كَصُنْعِهِ صُنْعُ صانِعٍ.",
                suggestedLiveSource = PrayerLiveStreamSource.IMAM_HUSSEIN_SHRINE
            )
            hijri.month == 12 && hijri.day in 10..13 -> ReligiousOccasion(
                id = "eid_adha",
                titleArabic = "عيد الأضحى المبارك",
                subtitleArabic = "كل عام وأنتم بألف خير وبركة",
                recommendedDuaTitle = "تكبيرات العيد",
                recommendedDuaText = "اللهُ أَكْبَرُ، اللهُ أَكْبَرُ، لا إِلهَ إِلّا اللهُ وَاللهُ أَكْبَرُ، اللهُ أَكْبَرُ وَللهِ الحَمْدُ.",
                suggestedLiveSource = PrayerLiveStreamSource.KARBALA_TV
            )
            hijri.month == 12 && hijri.day == 18 -> ReligiousOccasion(
                id = "eid_ghadir",
                titleArabic = "عيد الغدير الأغر",
                subtitleArabic = "الحمد لله الذي جعلنا من المتمسكين بولاية أمير المؤمنين (ع)",
                recommendedDuaTitle = "تهنئة الغدير",
                recommendedDuaText = "الحَمْدُ للهِ الَّذي جَعَلَنا مِنَ المُتَمَسِّكينَ بِوِلايَةِ أَميرِ المُؤْمِنينَ وَالأَئِمَّةِ عَلَيْهِمُ السَّلامُ.",
                suggestedLiveSource = PrayerLiveStreamSource.IMAM_ALI_SHRINE
            )
            (dayOfWeek == Calendar.THURSDAY && hourOfDay >= 17) -> ReligiousOccasion(
                id = "laylat_jumuah",
                titleArabic = "ليلة الجمعة المباركة",
                subtitleArabic = "ليلة الدعاء وقراءة دعاء كميل وزيارة الإمام الحسين (ع)",
                recommendedDuaTitle = "دعاء كميل",
                recommendedDuaText = "اللّهُمَّ إِنِّي أَسْأَلُكَ بِرَحْمَتِكَ الَّتي وَسِعَتْ كُلَّ شَيْءٍ، وَبِقُوَّتِكَ الَّتي قَهَرْتَ بِها كُلَّ شَيْءٍ...",
                suggestedLiveSource = PrayerLiveStreamSource.IMAM_HUSSEIN_SHRINE
            )
            dayOfWeek == Calendar.FRIDAY -> ReligiousOccasion(
                id = "jumuah_day",
                titleArabic = "يوم الجمعة المبارك",
                subtitleArabic = "جمعة مباركة — يُستحب الإكثار من الصلاة على محمد وآل محمد",
                recommendedDuaTitle = "دعاء يوم الجمعة",
                recommendedDuaText = "الحَمْدُ للهِ الأَوَّلِ قَبْلَ الإِنْشاءِ وَالإِحْياءِ، وَالآخِرِ بَعْدَ فَناءِ الأَشْياءِ، اللّهُمَّ صَلِّ عَلى مُحَمَّدٍ وَآلِ مُحَمَّدٍ.",
                suggestedLiveSource = PrayerLiveStreamSource.IMAM_HUSSEIN_SHRINE
            )
            else -> null
        }
    }

    internal fun resolveTimeZone(timeZoneId: String): TimeZone {
        val candidate = timeZoneId.trim()
        if (candidate.isBlank()) return TimeZone.getDefault()
        return runCatching { TimeZone.getTimeZone(candidate) }.getOrDefault(TimeZone.getDefault())
    }

    private fun gregorianToJulianDay(year: Int, month: Int, day: Int): Int {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        return day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2.0 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = datan2(dcos(e) * dsin(l), dcos(l)) / 15.0
        val eqTime = fixHour(q / 15.0 - fixHour(ra) + 12.0) - 12.0
        val decl = dasin(dsin(e) * dsin(l))
        return decl to eqTime
    }

    private fun midDay(jd: Double): Double {
        val (_, eqTime) = sunPosition(jd)
        return fixHour(12.0 - eqTime)
    }

    private fun sunAngleTime(jd: Double, angle: Double, latitude: Double, ccw: Boolean): Double {
        val (declination, _) = sunPosition(jd)
        val noon = midDay(jd)
        val diff = sunAngleTimeDiff(angle, latitude, declination)
        return noon + if (ccw) -diff else diff
    }

    private fun asrTime(jd: Double, shadowFactor: Double, latitude: Double): Double {
        val (declination, _) = sunPosition(jd)
        val angle = -darccot(shadowFactor + dtan(abs(latitude - declination)))
        return sunAngleTime(jd, angle, latitude, ccw = false)
    }

    private fun sunAngleTimeDiff(angle: Double, latitude: Double, declination: Double): Double {
        val numerator = -dsin(angle) - dsin(declination) * dsin(latitude)
        val denominator = dcos(declination) * dcos(latitude)
        val ratio = (numerator / denominator).coerceIn(-1.0, 1.0)
        return dacos(ratio) / 15.0
    }

    private fun fixAngle(a: Double): Double {
        var res = a - 360.0 * floor(a / 360.0)
        if (res < 0.0) res += 360.0
        return res
    }

    private fun fixHour(a: Double): Double {
        var res = a - 24.0 * floor(a / 24.0)
        if (res < 0.0) res += 24.0
        return res
    }

    private fun dsin(d: Double) = sin(d * PI / 180.0)
    private fun dcos(d: Double) = cos(d * PI / 180.0)
    private fun dtan(d: Double) = tan(d * PI / 180.0)
    private fun dasin(x: Double) = asin(x.coerceIn(-1.0, 1.0)) * 180.0 / PI
    private fun dacos(x: Double) = acos(x.coerceIn(-1.0, 1.0)) * 180.0 / PI
    private fun datan2(y: Double, x: Double) = atan2(y, x) * 180.0 / PI
    private fun darccot(x: Double) = atan(1.0 / x) * 180.0 / PI
}
