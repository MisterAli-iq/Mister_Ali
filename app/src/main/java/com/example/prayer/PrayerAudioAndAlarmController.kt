package com.example.prayer

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.Locale

/**
 * Handles Adhan audio playback (streaming + offline Arabic TTS / chime fallback),
 * spoken Post-Adhan Dua, zero-permission active phone call detection,
 * background prayer notifications with optional vibration, and Home Screen Widget updates.
 */
class PrayerAudioAndAlarmController(private val context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var pendingTtsAction: (() -> Unit)? = null
    private var openingStopRunnable: Runnable? = null

    /**
     * Play Policy compliant zero-permission phone call check.
     * Detects active cellular or VoIP calls via AudioManager mode without READ_PHONE_STATE.
     */
    fun isPhoneCallActive(): Boolean {
        return runCatching {
            val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return false
            val mode = audioManager.mode
            mode == AudioManager.MODE_IN_CALL ||
                mode == AudioManager.MODE_IN_COMMUNICATION ||
                mode == AudioManager.MODE_RINGTONE
        }.getOrDefault(false)
    }

    fun playAdhan(
        settings: PrayerSettings,
        prayer: PrayerName,
        onCompleted: () -> Unit
    ) {
        stopAllAudio()
        if (settings.vibrateOnPrayerAlert) {
            triggerGentleVibration(appContext)
        }
        val volumeScalar = (settings.adhanVolumePercent.coerceIn(10, 100) / 100f)
        val audioUsage = if (settings.overrideSilentMode) {
            AudioAttributes.USAGE_ALARM
        } else {
            AudioAttributes.USAGE_MEDIA
        }
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(audioUsage)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val player = MediaPlayer()
        mediaPlayer = player
        var completedNotified = false
        val notifyDoneOnce = {
            if (!completedNotified) {
                completedNotified = true
                mainHandler.post { onCompleted() }
            }
        }

        try {
            player.setAudioAttributes(audioAttributes)
            player.setVolume(volumeScalar, volumeScalar)
            player.setDataSource(settings.selectedMuezzin.streamUrl)
            player.setOnPreparedListener { mp ->
                if (mediaPlayer !== mp) return@setOnPreparedListener
                runCatching { mp.start() }
                if (!settings.playFullAdhan) {
                    val stopTask = Runnable {
                        stopAdhanPlayerOnly()
                        notifyDoneOnce()
                    }
                    openingStopRunnable = stopTask
                    mainHandler.postDelayed(stopTask, OPENING_ADHAN_DURATION_MS)
                }
            }
            player.setOnCompletionListener {
                stopAdhanPlayerOnly()
                notifyDoneOnce()
            }
            player.setOnErrorListener { _, _, _ ->
                stopAdhanPlayerOnly()
                playOfflineAdhanFallback(settings, prayer, notifyDoneOnce)
                true
            }
            player.prepareAsync()
        } catch (e: Exception) {
            Log.w(TAG, "Falling back to offline Adhan audio: ${e.message}")
            stopAdhanPlayerOnly()
            playOfflineAdhanFallback(settings, prayer, notifyDoneOnce)
        }
    }

    private fun playOfflineAdhanFallback(
        settings: PrayerSettings,
        prayer: PrayerName,
        onCompleted: () -> Unit
    ) {
        val text = if (settings.playFullAdhan) {
            "${prayer.announcementPhrase}. الله أكبر، الله أكبر، الله أكبر، الله أكبر. أشهد أن لا إله إلا الله، أشهد أن محمداً رسول الله، حي على الصلاة، حي على الفلاح، حي على خير العمل، الله أكبر، لا إله إلا الله."
        } else {
            "${prayer.announcementPhrase}. الله أكبر، الله أكبر، لا إله إلا الله."
        }
        speakArabicText(
            text = text,
            volumePercent = settings.adhanVolumePercent,
            overrideSilentMode = settings.overrideSilentMode,
            utteranceId = "adhan_fallback_${System.currentTimeMillis()}",
            onDone = onCompleted,
            onUnavailable = {
                playGentleToneFallback()
                mainHandler.postDelayed({ onCompleted() }, 3500L)
            }
        )
    }

    fun playPostAdhanDua(
        settings: PrayerSettings,
        duaText: String = PrayerSupplications.POST_ADHAN_DUA_TEXT,
        onCompleted: () -> Unit
    ) {
        stopAllAudio()
        speakArabicText(
            text = duaText,
            volumePercent = settings.adhanVolumePercent,
            overrideSilentMode = settings.overrideSilentMode,
            utteranceId = "post_adhan_dua_${System.currentTimeMillis()}",
            onDone = onCompleted,
            onUnavailable = { onCompleted() }
        )
    }

    private fun speakArabicText(
        text: String,
        volumePercent: Int,
        overrideSilentMode: Boolean,
        utteranceId: String,
        onDone: () -> Unit,
        onUnavailable: () -> Unit
    ) {
        val executeSpeak: () -> Unit = {
            val engine = tts
            if (engine == null || !ttsReady) {
                onUnavailable()
            } else {
                runCatching {
                    val arLocale = Locale("ar")
                    val avail = engine.isLanguageAvailable(arLocale)
                    if (avail >= TextToSpeech.LANG_AVAILABLE) {
                        engine.language = arLocale
                    }
                    engine.setSpeechRate(0.88f)
                    engine.setPitch(0.95f)
                    val streamType = if (overrideSilentMode) {
                        AudioManager.STREAM_ALARM
                    } else {
                        AudioManager.STREAM_MUSIC
                    }
                    val params = Bundle().apply {
                        putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, streamType)
                        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, (volumePercent / 100f).coerceIn(0.1f, 1f))
                    }
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) {}
                        override fun onDone(id: String?) {
                            if (id == utteranceId) {
                                mainHandler.post { onDone() }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) {
                            if (id == utteranceId) {
                                mainHandler.post { onDone() }
                            }
                        }
                    })
                    val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
                    if (result == TextToSpeech.ERROR) {
                        onUnavailable()
                    }
                }.onFailure {
                    onUnavailable()
                }
            }
        }

        if (tts != null && ttsReady) {
            executeSpeak()
        } else {
            pendingTtsAction = executeSpeak
            if (tts == null) {
                tts = runCatching {
                    TextToSpeech(appContext) { status ->
                        ttsReady = status == TextToSpeech.SUCCESS
                        val action = pendingTtsAction
                        pendingTtsAction = null
                        if (ttsReady && action != null) {
                            mainHandler.post { action() }
                        } else if (!ttsReady && action != null) {
                            mainHandler.post { onUnavailable() }
                        }
                    }
                }.getOrNull()
                if (tts == null) {
                    pendingTtsAction = null
                    onUnavailable()
                }
            }
        }
    }

    private fun playGentleToneFallback() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 900)
            mainHandler.postDelayed({ runCatching { tone.release() } }, 1200L)
        }
    }

    private fun stopAdhanPlayerOnly() {
        openingStopRunnable?.let { mainHandler.removeCallbacks(it) }
        openingStopRunnable = null
        val mp = mediaPlayer
        mediaPlayer = null
        runCatching {
            if (mp?.isPlaying == true) mp.stop()
            mp?.reset()
            mp?.release()
        }
    }

    fun stopAllAudio() {
        stopAdhanPlayerOnly()
        pendingTtsAction = null
        runCatching { tts?.stop() }
    }

    fun release() {
        stopAllAudio()
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
    }

    companion object {
        private const val TAG = "PrayerAudioController"
        private const val OPENING_ADHAN_DURATION_MS = 22_000L

        const val CHANNEL_ID_PRAYER = "rahma_prayer_alerts_channel"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_IS_PRE_REMINDER = "extra_is_pre_reminder"
        const val EXTRA_REMINDER_MINUTES = "extra_reminder_minutes"
        const val EXTRA_OPEN_PRAYER_TIMES_TAB = "extra_open_prayer_times_tab"

        private const val REQ_NEXT_PRAYER_ALARM = 91001
        private const val REQ_PRE_REMINDER_ALARM = 91002
        private const val NOTIF_ID_PRAYER = 91010

        fun ensureNotificationChannel(context: Context, vibrate: Boolean) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID_PRAYER)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID_PRAYER,
                    "تنبيهات مواقيت الصلاة والأذان",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "إشعارات دخول وقت الصلاة والتنبيه قبل الأذان"
                    enableVibration(vibrate)
                }
                nm.createNotificationChannel(channel)
            }
        }

        fun scheduleNextPrayerAlarms(
            context: Context,
            settings: PrayerSettings,
            schedule: DailyPrayerSchedule,
            nowMillis: Long = System.currentTimeMillis()
        ) {
            val appCtx = context.applicationContext
            val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

            cancelScheduledAlarms(appCtx)
            val needsBackgroundAlarms = settings.backgroundAdhanEnabled ||
                (settings.enabled && settings.backgroundNotificationEnabled)
            if (!needsBackgroundAlarms) {
                updateNextPrayerWidgets(appCtx)
                return
            }

            val nextEnabledPrayer = findNextEnabledPrayer(settings, schedule, nowMillis)
            if (nextEnabledPrayer != null) {
                val (prayer, triggerAtMs) = nextEnabledPrayer
                val mainIntent = Intent(appCtx, PrayerAlarmReceiver::class.java).apply {
                    putExtra(EXTRA_PRAYER_NAME, prayer.name)
                    putExtra(EXTRA_IS_PRE_REMINDER, false)
                }
                val mainPi = PendingIntent.getBroadcast(
                    appCtx,
                    REQ_NEXT_PRAYER_ALARM,
                    mainIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                scheduleAccurateWakeAlarm(
                    context = appCtx,
                    alarmManager = alarmManager,
                    triggerAtMillis = triggerAtMs,
                    pendingIntent = mainPi,
                    highPriorityAdhan = settings.backgroundAdhanEnabled
                )

                if (settings.preAdhanReminderMinutes > 0 && settings.backgroundNotificationEnabled) {
                    val preTimeMs = triggerAtMs - settings.preAdhanReminderMinutes * 60_000L
                    if (preTimeMs > nowMillis + 5_000L) {
                        val preIntent = Intent(appCtx, PrayerAlarmReceiver::class.java).apply {
                            putExtra(EXTRA_PRAYER_NAME, prayer.name)
                            putExtra(EXTRA_IS_PRE_REMINDER, true)
                            putExtra(EXTRA_REMINDER_MINUTES, settings.preAdhanReminderMinutes)
                        }
                        val prePi = PendingIntent.getBroadcast(
                            appCtx,
                            REQ_PRE_REMINDER_ALARM,
                            preIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        scheduleAccurateWakeAlarm(
                            context = appCtx,
                            alarmManager = alarmManager,
                            triggerAtMillis = preTimeMs,
                            pendingIntent = prePi,
                            highPriorityAdhan = false
                        )
                    }
                }
            }
            updateNextPrayerWidgets(appCtx)
        }

        private fun scheduleAccurateWakeAlarm(
            context: Context,
            alarmManager: AlarmManager,
            triggerAtMillis: Long,
            pendingIntent: PendingIntent,
            highPriorityAdhan: Boolean
        ) {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)

            if (canExact && highPriorityAdhan) {
                val scheduledClock = runCatching {
                    val openIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(EXTRA_OPEN_PRAYER_TIMES_TAB, true)
                    }
                    val showPi = PendingIntent.getActivity(
                        context,
                        REQ_NEXT_PRAYER_ALARM + 50,
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    alarmManager.setAlarmClock(
                        AlarmManager.AlarmClockInfo(triggerAtMillis, showPi),
                        pendingIntent
                    )
                    true
                }.getOrDefault(false)
                if (scheduledClock) return
            }

            if (canExact) {
                val scheduledExact = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            triggerAtMillis,
                            pendingIntent
                        )
                    } else {
                        alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                    }
                    true
                }.getOrDefault(false)
                if (scheduledExact) return
            }

            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            }
        }

        fun cancelScheduledAlarms(context: Context) {
            val appCtx = context.applicationContext
            val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            listOf(REQ_NEXT_PRAYER_ALARM, REQ_PRE_REMINDER_ALARM).forEach { reqCode ->
                val pi = PendingIntent.getBroadcast(
                    appCtx,
                    reqCode,
                    Intent(appCtx, PrayerAlarmReceiver::class.java),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pi != null) {
                    alarmManager.cancel(pi)
                    pi.cancel()
                }
            }
        }

        private fun findNextEnabledPrayer(
            settings: PrayerSettings,
            todaySchedule: DailyPrayerSchedule,
            nowMillis: Long
        ): Pair<PrayerName, Long>? {
            for (prayer in PrayerName.entries) {
                if (!settings.isPrayerEnabled(prayer)) continue
                val timeMs = todaySchedule.prayerTimesMillis[prayer] ?: continue
                if (timeMs > nowMillis) {
                    return prayer to timeMs
                }
            }
            val tomorrow = PrayerTimesCalculator.calculateDailySchedule(settings, nowMillis + 86_400_000L)
            for (prayer in PrayerName.entries) {
                if (!settings.isPrayerEnabled(prayer)) continue
                val timeMs = tomorrow.prayerTimesMillis[prayer] ?: continue
                return prayer to timeMs
            }
            return null
        }

        fun postPrayerNotification(
            context: Context,
            title: String,
            body: String,
            vibrate: Boolean
        ) {
            val appCtx = context.applicationContext
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(appCtx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            ensureNotificationChannel(appCtx, vibrate)
            val openIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_PRAYER_TIMES_TAB, true)
            }
            val contentPi = PendingIntent.getActivity(
                appCtx,
                NOTIF_ID_PRAYER,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(appCtx, CHANNEL_ID_PRAYER)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPi)
            if (vibrate) {
                builder.setVibrate(longArrayOf(0, 260, 140, 260))
                triggerGentleVibration(appCtx)
            }
            runCatching {
                NotificationManagerCompat.from(appCtx).notify(NOTIF_ID_PRAYER, builder.build())
            }
        }

        fun triggerGentleVibration(context: Context) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator?.vibrate(
                        VibrationEffect.createWaveform(longArrayOf(0, 220, 120, 220), -1)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator?.vibrate(
                            VibrationEffect.createWaveform(longArrayOf(0, 220, 120, 220), -1)
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator?.vibrate(250L)
                    }
                }
            }
        }

        fun updateNextPrayerWidgets(context: Context) {
            val appCtx = context.applicationContext
            runCatching {
                val manager = AppWidgetManager.getInstance(appCtx)
                val component = ComponentName(appCtx, PrayerNextWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    PrayerNextWidgetProvider.updateWidgets(appCtx, manager, ids)
                }
            }
        }
    }
}

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val store = PrayerSettingsStore(context)
        val settings = store.loadSettings()
        val action = intent?.action

        // Re-schedule prayer alarms automatically after device reboot, app update, or clock/timezone change
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val schedule = store.loadOrComputeSchedule(settings, forceRecompute = true)
            PrayerAudioAndAlarmController.scheduleNextPrayerAlarms(context, settings, schedule)
            PrayerAudioAndAlarmController.updateNextPrayerWidgets(context)
            return
        }

        val shouldHandleBackground = settings.backgroundAdhanEnabled ||
            (settings.enabled && settings.backgroundNotificationEnabled)
        if (!shouldHandleBackground) return

        val prayerNameStr = intent?.getStringExtra(PrayerAudioAndAlarmController.EXTRA_PRAYER_NAME)
        val prayer = PrayerName.entries.firstOrNull { it.name == prayerNameStr } ?: return
        val isPre = intent?.getBooleanExtra(PrayerAudioAndAlarmController.EXTRA_IS_PRE_REMINDER, false) == true
        val minutesBefore = intent?.getIntExtra(PrayerAudioAndAlarmController.EXTRA_REMINDER_MINUTES, 5) ?: 5

        val schedule = store.loadOrComputeSchedule(settings)
        val timeMs = schedule.prayerTimesMillis[prayer] ?: System.currentTimeMillis()
        val timeFormatted = PrayerTimesCalculator.formatTimeArabic(timeMs, settings.timeZoneId)

        if (isPre) {
            if (settings.backgroundNotificationEnabled && !store.hasPreReminderShownFor(schedule.dateKey, prayer)) {
                store.markPreReminderShownFor(schedule.dateKey, prayer)
                PrayerAudioAndAlarmController.postPrayerNotification(
                    context = context,
                    title = "اقترب وقت صلاة ${prayer.arabicName}",
                    body = "متبقي $minutesBefore دقائق على أذان ${prayer.arabicName} ($timeFormatted) • ${settings.cityName}",
                    vibrate = settings.vibrateOnPrayerAlert
                )
            }
        } else {
            val alreadyTriggeredInApp = store.hasAlertTriggeredFor(schedule.dateKey, prayer)
            if (settings.backgroundAdhanEnabled && !alreadyTriggeredInApp) {
                store.markAlertTriggeredFor(schedule.dateKey, prayer)
                val startedService = PrayerAdhanForegroundService.startBackgroundAdhan(
                    context = context,
                    prayer = prayer,
                    timeFormatted = timeFormatted,
                    cityName = settings.cityName
                )
                if (!startedService && settings.backgroundNotificationEnabled) {
                    PrayerAudioAndAlarmController.postPrayerNotification(
                        context = context,
                        title = prayer.announcementPhrase,
                        body = "الوقت: $timeFormatted • ${settings.cityName} — افتح التطبيق للاستماع للأذان",
                        vibrate = settings.vibrateOnPrayerAlert
                    )
                }
            } else if (settings.backgroundNotificationEnabled && !alreadyTriggeredInApp) {
                PrayerAudioAndAlarmController.postPrayerNotification(
                    context = context,
                    title = prayer.announcementPhrase,
                    body = "الوقت: $timeFormatted • ${settings.cityName} — افتح التطبيق لتشغيل الأذان أو مباشر كربلاء",
                    vibrate = settings.vibrateOnPrayerAlert
                )
            }
            // Reschedule the next prayer automatically (advance cursor past current prayer)
            PrayerAudioAndAlarmController.scheduleNextPrayerAlarms(
                context = context,
                settings = settings,
                schedule = schedule,
                nowMillis = System.currentTimeMillis() + 65_000L
            )
        }
        PrayerAudioAndAlarmController.updateNextPrayerWidgets(context)
    }
}

class PrayerNextWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val store = PrayerSettingsStore(context)
            val settings = store.loadSettings()
            val schedule = store.loadOrComputeSchedule(settings)
            val next = PrayerTimesCalculator.resolveNextPrayer(settings, schedule)
            val hijri = PrayerTimesCalculator.calculateHijriDate(timeZoneId = settings.timeZoneId)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(PrayerAudioAndAlarmController.EXTRA_OPEN_PRAYER_TIMES_TAB, true)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                91055,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_next_prayer).apply {
                    setTextViewText(R.id.widget_prayer_city, settings.cityName)
                    setTextViewText(R.id.widget_prayer_hijri, hijri.formattedArabic)
                    setTextViewText(R.id.widget_prayer_name, "الصلاة القادمة: ${next.prayer.arabicName}")
                    setTextViewText(R.id.widget_prayer_time, next.formattedTime)
                    setTextViewText(R.id.widget_prayer_remaining, "المتبقي ${next.formattedRemaining}")
                    setOnClickPendingIntent(R.id.widget_prayer_root, pendingIntent)
                }
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
