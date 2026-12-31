package com.example.prayer

import android.content.Context
import android.util.Log
import com.example.data.cache.AppCacheManager
import okhttp3.Request
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Fetches official daily prayer timings from the public Aladhan timetable API
 * for the user's exact coordinates, timezone, and juristic calculation method,
 * with instant fallback to the offline astronomical PrayerTimesCalculator.
 */
object PrayerOnlineTimingsService {

    private const val TAG = "PrayerOnlineTimings"

    data class OnlineTimingsResult(
        val schedule: DailyPrayerSchedule,
        val hijriDate: HijriDateInfo? = null
    )

    fun mapCalculationMethodToAladhanId(method: PrayerCalculationMethod): Int = when (method) {
        PrayerCalculationMethod.JAFARI -> 0
        PrayerCalculationMethod.KARACHI -> 1
        PrayerCalculationMethod.ISNA -> 2
        PrayerCalculationMethod.MWL -> 3
        PrayerCalculationMethod.UMM_AL_QURA -> 4
        PrayerCalculationMethod.EGYPT -> 5
    }

    fun fetchOfficialTimings(
        context: Context,
        settings: PrayerSettings,
        dayMillis: Long = System.currentTimeMillis()
    ): OnlineTimingsResult? {
        return runCatching {
            val tz = PrayerTimesCalculator.resolveTimeZone(settings.timeZoneId)
            val cal = Calendar.getInstance(tz).apply { timeInMillis = dayMillis }
            val ddMmYyyy = String.format(
                Locale.US,
                "%02d-%02d-%04d",
                cal.get(Calendar.DAY_OF_MONTH),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.YEAR)
            )
            val methodId = mapCalculationMethodToAladhanId(settings.calculationMethod)
            val encodedTz = java.net.URLEncoder.encode(tz.id, "UTF-8")
            val url = String.format(
                Locale.US,
                "https://api.aladhan.com/v1/timings/%s?latitude=%.6f&longitude=%.6f&method=%d&timezonestring=%s",
                ddMmYyyy,
                settings.latitude,
                settings.longitude,
                methodId,
                encodedTz
            )
            val client = AppCacheManager.getSharedHttpClient(context)
                .newBuilder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "MrTubi-Android/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return null
                parseAladhanTimingsJson(body, settings, dayMillis)
            }
        }.onFailure { err ->
            Log.d(TAG, "Online prayer timetable sync unavailable, using offline astronomical schedule: ${err.message}")
        }.getOrNull()
    }

    fun parseAladhanTimingsJson(
        rawJson: String,
        settings: PrayerSettings,
        dayMillis: Long = System.currentTimeMillis()
    ): OnlineTimingsResult? {
        return runCatching {
            val root = JSONObject(rawJson)
            if (root.optInt("code", 200) != 200) return null
            val data = root.optJSONObject("data") ?: return null
            val timings = data.optJSONObject("timings") ?: return null

            val tz = PrayerTimesCalculator.resolveTimeZone(settings.timeZoneId)
            val baseCal = Calendar.getInstance(tz).apply { timeInMillis = dayMillis }
            val year = baseCal.get(Calendar.YEAR)
            val monthZero = baseCal.get(Calendar.MONTH)
            val day = baseCal.get(Calendar.DAY_OF_MONTH)

            fun parseClockMillis(key: String): Long? {
                val raw = timings.optString(key, "").trim()
                val match = CLOCK_REGEX.find(raw) ?: return null
                val hour = match.groupValues[1].toIntOrNull() ?: return null
                val minute = match.groupValues[2].toIntOrNull() ?: return null
                if (hour !in 0..23 || minute !in 0..59) return null
                return Calendar.getInstance(tz).apply {
                    set(year, monthZero, day, hour, minute, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }

            val fajr = parseClockMillis("Fajr") ?: return null
            val sunrise = parseClockMillis("Sunrise") ?: return null
            val dhuhr = parseClockMillis("Dhuhr") ?: return null
            val asr = parseClockMillis("Asr") ?: return null
            val maghrib = parseClockMillis("Maghrib") ?: return null
            val isha = parseClockMillis("Isha") ?: return null

            // Sanity monotonicity check
            if (!(fajr < sunrise && sunrise < dhuhr && dhuhr < asr && asr < maghrib && maghrib < isha)) {
                return null
            }

            val schedule = DailyPrayerSchedule(
                dateKey = PrayerTimesCalculator.formatDateKey(dayMillis, settings.timeZoneId),
                cityName = settings.cityName,
                method = settings.calculationMethod,
                sunriseTimeMillis = sunrise,
                prayerTimesMillis = linkedMapOf(
                    PrayerName.FAJR to fajr,
                    PrayerName.DHUHR to dhuhr,
                    PrayerName.ASR to asr,
                    PrayerName.MAGHRIB to maghrib,
                    PrayerName.ISHA to isha
                ),
                computedAtMillis = System.currentTimeMillis(),
                latitude = settings.latitude,
                longitude = settings.longitude,
                timeZoneId = settings.timeZoneId,
                isOnlineSynced = true
            )

            val hijriObj = data.optJSONObject("date")?.optJSONObject("hijri")
            val parsedHijri = if (hijriObj != null) {
                val hDay = hijriObj.optString("day").toIntOrNull()
                val hYear = hijriObj.optString("year").toIntOrNull()
                val hMonthObj = hijriObj.optJSONObject("month")
                val hMonthNum = hMonthObj?.optInt("number", 0) ?: 0
                val hMonthAr = hMonthObj?.optString("ar")?.trim().orEmpty()
                val weekdayAr = hijriObj.optJSONObject("weekday")?.optString("ar")?.trim().orEmpty()
                if (hDay != null && hYear != null && hMonthNum in 1..12 && hMonthAr.isNotBlank()) {
                    HijriDateInfo(
                        day = hDay,
                        month = hMonthNum,
                        year = hYear,
                        monthArabicName = hMonthAr,
                        weekdayArabic = weekdayAr.ifBlank {
                            PrayerTimesCalculator.calculateHijriDate(dayMillis, settings.timeZoneId).weekdayArabic
                        }
                    )
                } else null
            } else null

            OnlineTimingsResult(schedule = schedule, hijriDate = parsedHijri)
        }.getOrNull()
    }

    private val CLOCK_REGEX = Regex("(\\d{1,2}):(\\d{2})")
}
