package com.example.prayer

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class PrayerSettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSettings(): PrayerSettings {
        val raw = prefs.getString(KEY_SETTINGS_JSON, null) ?: return PrayerSettings()
        return runCatching {
            val obj = JSONObject(raw)
            val perPrayerObj = obj.optJSONObject("perPrayerConfigs")
            val perPrayerMap = PrayerName.entries.associateWith { prayer ->
                val pObj = perPrayerObj?.optJSONObject(prayer.name)
                if (pObj == null) {
                    PerPrayerConfig()
                } else {
                    PerPrayerConfig(
                        enabled = pObj.optBoolean("enabled", true),
                        customAction = pObj.optString("customAction", "")
                            .takeIf { it.isNotBlank() }
                            ?.let { name -> PrayerEntryAction.entries.firstOrNull { it.name == name } },
                        customPauseDuration = pObj.optString("customPauseDuration", "")
                            .takeIf { it.isNotBlank() }
                            ?.let { name -> PrayerPauseDuration.entries.firstOrNull { it.name == name } }
                    )
                }
            }

            PrayerSettings(
                enabled = obj.optBoolean("enabled", true),
                perPrayerConfigs = perPrayerMap,
                autoDetectLocation = obj.optBoolean("autoDetectLocation", false),
                cityName = obj.optString("cityName", "كربلاء المقدسة").ifBlank { "كربلاء المقدسة" },
                countryName = obj.optString("countryName", "العراق"),
                latitude = obj.optDouble("latitude", 32.6160),
                longitude = obj.optDouble("longitude", 44.0249),
                timeZoneId = obj.optString("timeZoneId", "Asia/Baghdad").ifBlank { "Asia/Baghdad" },
                calculationMethod = PrayerCalculationMethod.entries.firstOrNull {
                    it.name == obj.optString("calculationMethod")
                } ?: PrayerCalculationMethod.JAFARI,
                preAdhanReminderMinutes = obj.optInt("preAdhanReminderMinutes", 5).let {
                    if (it in setOf(0, 5, 10)) it else 5
                },
                defaultEntryAction = PrayerEntryAction.entries.firstOrNull {
                    it.name == obj.optString("defaultEntryAction")
                } ?: PrayerEntryAction.SHOW_SUGGESTIONS,
                defaultPauseDuration = PrayerPauseDuration.entries.firstOrNull {
                    it.name == obj.optString("defaultPauseDuration")
                } ?: PrayerPauseDuration.MIN_15,
                autoResumeAfterAdhanOrPause = obj.optBoolean("autoResumeAfterAdhanOrPause", true),
                selectedMuezzin = PrayerMuezzin.entries.firstOrNull {
                    it.name == obj.optString("selectedMuezzin")
                } ?: PrayerMuezzin.KARBALA_HUSSEIN_SHRINE,
                adhanVolumePercent = obj.optInt("adhanVolumePercent", 85).coerceIn(10, 100),
                playFullAdhan = obj.optBoolean("playFullAdhan", true),
                overrideSilentMode = obj.optBoolean("overrideSilentMode", false),
                preferredLiveStream = PrayerLiveStreamSource.entries.firstOrNull {
                    it.name == obj.optString("preferredLiveStream")
                } ?: PrayerLiveStreamSource.IMAM_HUSSEIN_SHRINE,
                liveStreamAudioOnly = obj.optBoolean("liveStreamAudioOnly", false),
                liveStreamDurationMinutes = obj.optInt("liveStreamDurationMinutes", 15).coerceIn(0, 60),
                postAdhanDuaEnabled = obj.optBoolean("postAdhanDuaEnabled", true),
                postAdhanDuaAudioEnabled = obj.optBoolean("postAdhanDuaAudioEnabled", false),
                postPrayerTaqibatEnabled = obj.optBoolean("postPrayerTaqibatEnabled", true),
                backgroundAdhanEnabled = obj.optBoolean("backgroundAdhanEnabled", true),
                backgroundNotificationEnabled = obj.optBoolean("backgroundNotificationEnabled", true),
                vibrateOnPrayerAlert = obj.optBoolean("vibrateOnPrayerAlert", true),
                dndMuteAppDuringPrayer = obj.optBoolean("dndMuteAppDuringPrayer", true),
                overlayBackground = PrayerOverlayBackground.entries.firstOrNull {
                    it.name == obj.optString("overlayBackground")
                } ?: PrayerOverlayBackground.KARBALA_IMAGE,
                dimScreenDuringAdhan = obj.optBoolean("dimScreenDuringAdhan", false),
                religiousOccasionsAlertEnabled = obj.optBoolean("religiousOccasionsAlertEnabled", true),
                deferAdhanDuringPhoneCall = obj.optBoolean("deferAdhanDuringPhoneCall", true)
            )
        }.getOrDefault(PrayerSettings())
    }

    fun saveSettings(settings: PrayerSettings) {
        val perPrayerObj = JSONObject()
        settings.perPrayerConfigs.forEach { (prayer, config) ->
            perPrayerObj.put(
                prayer.name,
                JSONObject().apply {
                    put("enabled", config.enabled)
                    put("customAction", config.customAction?.name ?: "")
                    put("customPauseDuration", config.customPauseDuration?.name ?: "")
                }
            )
        }
        val obj = JSONObject().apply {
            put("enabled", settings.enabled)
            put("perPrayerConfigs", perPrayerObj)
            put("autoDetectLocation", settings.autoDetectLocation)
            put("cityName", settings.cityName)
            put("countryName", settings.countryName)
            put("latitude", settings.latitude)
            put("longitude", settings.longitude)
            put("timeZoneId", settings.timeZoneId)
            put("calculationMethod", settings.calculationMethod.name)
            put("preAdhanReminderMinutes", settings.preAdhanReminderMinutes)
            put("defaultEntryAction", settings.defaultEntryAction.name)
            put("defaultPauseDuration", settings.defaultPauseDuration.name)
            put("autoResumeAfterAdhanOrPause", settings.autoResumeAfterAdhanOrPause)
            put("selectedMuezzin", settings.selectedMuezzin.name)
            put("adhanVolumePercent", settings.adhanVolumePercent)
            put("playFullAdhan", settings.playFullAdhan)
            put("overrideSilentMode", settings.overrideSilentMode)
            put("preferredLiveStream", settings.preferredLiveStream.name)
            put("liveStreamAudioOnly", settings.liveStreamAudioOnly)
            put("liveStreamDurationMinutes", settings.liveStreamDurationMinutes)
            put("postAdhanDuaEnabled", settings.postAdhanDuaEnabled)
            put("postAdhanDuaAudioEnabled", settings.postAdhanDuaAudioEnabled)
            put("postPrayerTaqibatEnabled", settings.postPrayerTaqibatEnabled)
            put("backgroundAdhanEnabled", settings.backgroundAdhanEnabled)
            put("backgroundNotificationEnabled", settings.backgroundNotificationEnabled)
            put("vibrateOnPrayerAlert", settings.vibrateOnPrayerAlert)
            put("dndMuteAppDuringPrayer", settings.dndMuteAppDuringPrayer)
            put("overlayBackground", settings.overlayBackground.name)
            put("dimScreenDuringAdhan", settings.dimScreenDuringAdhan)
            put("religiousOccasionsAlertEnabled", settings.religiousOccasionsAlertEnabled)
            put("deferAdhanDuringPhoneCall", settings.deferAdhanDuringPhoneCall)
        }
        prefs.edit().putString(KEY_SETTINGS_JSON, obj.toString()).apply()
    }

    /**
     * Loads cached offline schedule if it matches today's date, city, and calculation method;
     * otherwise computes fresh offline astronomical times and caches them immediately.
     */
    fun loadOrComputeSchedule(
        settings: PrayerSettings,
        nowMillis: Long = System.currentTimeMillis(),
        forceRecompute: Boolean = false
    ): DailyPrayerSchedule {
        val todayKey = PrayerTimesCalculator.formatDateKey(nowMillis, settings.timeZoneId)
        if (!forceRecompute) {
            val cached = loadCachedSchedule()
            if (cached != null &&
                cached.dateKey == todayKey &&
                cached.cityName == settings.cityName &&
                cached.method == settings.calculationMethod &&
                cached.timeZoneId == settings.timeZoneId &&
                kotlin.math.abs(cached.latitude - settings.latitude) < 0.02 &&
                kotlin.math.abs(cached.longitude - settings.longitude) < 0.02
            ) {
                return cached
            }
        }
        val computed = PrayerTimesCalculator.calculateDailySchedule(settings, nowMillis)
        saveCachedSchedule(computed)
        return computed
    }

    fun saveSyncedSchedule(schedule: DailyPrayerSchedule) {
        saveCachedSchedule(schedule)
    }

    fun loadCachedSchedule(): DailyPrayerSchedule? {
        val raw = prefs.getString(KEY_CACHED_SCHEDULE, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val method = PrayerCalculationMethod.entries.firstOrNull {
                it.name == obj.optString("method")
            } ?: return null
            val timesObj = obj.optJSONObject("times") ?: return null
            val timesMap = linkedMapOf<PrayerName, Long>()
            for (prayer in PrayerName.entries) {
                if (timesObj.has(prayer.name)) {
                    timesMap[prayer] = timesObj.getLong(prayer.name)
                }
            }
            if (timesMap.size < PrayerName.entries.size) return null
            DailyPrayerSchedule(
                dateKey = obj.optString("dateKey"),
                cityName = obj.optString("cityName"),
                method = method,
                sunriseTimeMillis = obj.optLong("sunriseTimeMillis"),
                prayerTimesMillis = timesMap,
                computedAtMillis = obj.optLong("computedAtMillis"),
                latitude = obj.optDouble("latitude", Double.NaN).takeUnless { it.isNaN() } ?: 32.6160,
                longitude = obj.optDouble("longitude", Double.NaN).takeUnless { it.isNaN() } ?: 44.0249,
                timeZoneId = obj.optString("timeZoneId", "Asia/Baghdad").ifBlank { "Asia/Baghdad" },
                isOnlineSynced = obj.optBoolean("isOnlineSynced", false)
            )
        }.getOrNull()
    }

    private fun saveCachedSchedule(schedule: DailyPrayerSchedule) {
        val timesObj = JSONObject()
        schedule.prayerTimesMillis.forEach { (prayer, timeMs) ->
            timesObj.put(prayer.name, timeMs)
        }
        val obj = JSONObject().apply {
            put("dateKey", schedule.dateKey)
            put("cityName", schedule.cityName)
            put("method", schedule.method.name)
            put("sunriseTimeMillis", schedule.sunriseTimeMillis)
            put("times", timesObj)
            put("computedAtMillis", schedule.computedAtMillis)
            put("latitude", schedule.latitude)
            put("longitude", schedule.longitude)
            put("timeZoneId", schedule.timeZoneId)
            put("isOnlineSynced", schedule.isOnlineSynced)
        }
        prefs.edit().putString(KEY_CACHED_SCHEDULE, obj.toString()).apply()
    }

    fun hasAlertTriggeredFor(dateKey: String, prayer: PrayerName): Boolean {
        val key = "${dateKey}_${prayer.name}"
        return loadKeySet(KEY_TRIGGERED_PRAYERS).contains(key)
    }

    fun markAlertTriggeredFor(dateKey: String, prayer: PrayerName) {
        val key = "${dateKey}_${prayer.name}"
        val updated = loadKeySet(KEY_TRIGGERED_PRAYERS)
            .filter { it.startsWith(dateKey) }
            .toMutableSet()
        updated.add(key)
        saveKeySet(KEY_TRIGGERED_PRAYERS, updated)
    }

    fun hasPreReminderShownFor(dateKey: String, prayer: PrayerName): Boolean {
        val key = "${dateKey}_${prayer.name}_PRE"
        return loadKeySet(KEY_PRE_REMINDER_PRAYERS).contains(key)
    }

    fun markPreReminderShownFor(dateKey: String, prayer: PrayerName) {
        val key = "${dateKey}_${prayer.name}_PRE"
        val updated = loadKeySet(KEY_PRE_REMINDER_PRAYERS)
            .filter { it.startsWith(dateKey) }
            .toMutableSet()
        updated.add(key)
        saveKeySet(KEY_PRE_REMINDER_PRAYERS, updated)
    }

    fun clearTodayTriggeredAlertsForTesting() {
        prefs.edit()
            .remove(KEY_TRIGGERED_PRAYERS)
            .remove(KEY_PRE_REMINDER_PRAYERS)
            .apply()
    }

    private fun loadKeySet(prefKey: String): Set<String> {
        val raw = prefs.getString(prefKey, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i)
                    if (value.isNotBlank()) add(value)
                }
            }
        }.getOrDefault(emptySet())
    }

    private fun saveKeySet(prefKey: String, keys: Set<String>) {
        val arr = JSONArray()
        keys.forEach { arr.put(it) }
        prefs.edit().putString(prefKey, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "rahma_prayer_prefs"
        private const val KEY_SETTINGS_JSON = "prayer_settings_json"
        private const val KEY_CACHED_SCHEDULE = "prayer_cached_schedule_json"
        private const val KEY_TRIGGERED_PRAYERS = "prayer_triggered_keys_json"
        private const val KEY_PRE_REMINDER_PRAYERS = "prayer_pre_reminder_keys_json"
    }
}
