package com.example.prayer

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Play-policy compliant mediaPlayback foreground service that plays the Adhan automatically
 * at exact prayer time even when the user has not opened the app.
 */
class PrayerAdhanForegroundService : Service() {

    private var audioController: PrayerAudioAndAlarmController? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_PLAY_BACKGROUND_ADHAN
        if (action == ACTION_STOP_BACKGROUND_ADHAN) {
            stopAdhanAndService()
            return START_NOT_STICKY
        }

        val prayerNameStr = intent?.getStringExtra(PrayerAudioAndAlarmController.EXTRA_PRAYER_NAME)
        val prayer = PrayerName.entries.firstOrNull { it.name == prayerNameStr } ?: PrayerName.MAGHRIB
        val timeFormatted = intent?.getStringExtra(EXTRA_PRAYER_TIME_FORMATTED).orEmpty()
        val cityName = intent?.getStringExtra(EXTRA_CITY_NAME).orEmpty()

        val store = PrayerSettingsStore(this)
        val settings = store.loadSettings()

        PrayerAudioAndAlarmController.ensureNotificationChannel(this, settings.vibrateOnPrayerAlert)
        val notification = buildOngoingNotification(
            prayer = prayer,
            timeFormatted = timeFormatted,
            cityName = cityName.ifBlank { settings.cityName },
            muezzinName = settings.selectedMuezzin.arabicName
        )

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIF_ID_BACKGROUND_ADHAN,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIF_ID_BACKGROUND_ADHAN, notification)
            }
        }.onFailure { err ->
            Log.w(TAG, "Unable to enter foreground for background Adhan: ${err.message}")
            stopSelf()
            return START_NOT_STICKY
        }

        val controller = audioController ?: PrayerAudioAndAlarmController(this).also {
            audioController = it
        }

        if (settings.deferAdhanDuringPhoneCall && controller.isPhoneCallActive()) {
            PrayerAudioAndAlarmController.postPrayerNotification(
                context = this,
                title = prayer.announcementPhrase,
                body = "الوقت: $timeFormatted • ${settings.cityName} (تم كتم الأذان لوجود مكالمة جارية)",
                vibrate = false
            )
            stopAdhanAndService()
            return START_NOT_STICKY
        }

        acquireShortWakeLock()
        controller.playAdhan(settings = settings, prayer = prayer) {
            stopAdhanAndService()
        }
        return START_NOT_STICKY
    }

    private fun buildOngoingNotification(
        prayer: PrayerName,
        timeFormatted: String,
        cityName: String,
        muezzinName: String
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(PrayerAudioAndAlarmController.EXTRA_OPEN_PRAYER_TIMES_TAB, true)
        }
        val openPi = PendingIntent.getActivity(
            this,
            REQ_OPEN_PRAYER_FROM_ADHAN,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, PrayerAdhanForegroundService::class.java).apply {
            action = ACTION_STOP_BACKGROUND_ADHAN
        }
        val stopPi = PendingIntent.getService(
            this,
            REQ_STOP_ADHAN_SERVICE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subtitle = buildString {
            if (timeFormatted.isNotBlank()) append("الوقت: $timeFormatted • ")
            append(cityName)
            append(" — ")
            append(muezzinName)
        }

        return NotificationCompat.Builder(this, PrayerAudioAndAlarmController.CHANNEL_ID_PRAYER)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(prayer.announcementPhrase)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(openPi)
            .addAction(
                android.R.drawable.ic_media_pause,
                "إيقاف الأذان",
                stopPi
            )
            .build()
    }

    private fun acquireShortWakeLock() {
        runCatching {
            releaseWakeLock()
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MrTubi:BackgroundAdhanWakeLock").apply {
                setReferenceCounted(false)
                acquire(MAX_WAKELOCK_MS)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
            wakeLock = null
        }
    }

    private fun stopAdhanAndService() {
        runCatching { audioController?.stopAllAudio() }
        releaseWakeLock()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        stopSelf()
    }

    override fun onDestroy() {
        runCatching { audioController?.release() }
        audioController = null
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PrayerAdhanService"
        private const val NOTIF_ID_BACKGROUND_ADHAN = 92045
        private const val REQ_OPEN_PRAYER_FROM_ADHAN = 92046
        private const val REQ_STOP_ADHAN_SERVICE = 92047
        private const val MAX_WAKELOCK_MS = 5L * 60L * 1000L

        const val ACTION_PLAY_BACKGROUND_ADHAN = "com.example.prayer.ACTION_PLAY_BACKGROUND_ADHAN"
        const val ACTION_STOP_BACKGROUND_ADHAN = "com.example.prayer.ACTION_STOP_BACKGROUND_ADHAN"
        const val EXTRA_PRAYER_TIME_FORMATTED = "extra_prayer_time_formatted"
        const val EXTRA_CITY_NAME = "extra_city_name"

        fun startBackgroundAdhan(
            context: Context,
            prayer: PrayerName,
            timeFormatted: String,
            cityName: String
        ): Boolean {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, PrayerAdhanForegroundService::class.java).apply {
                action = ACTION_PLAY_BACKGROUND_ADHAN
                putExtra(PrayerAudioAndAlarmController.EXTRA_PRAYER_NAME, prayer.name)
                putExtra(EXTRA_PRAYER_TIME_FORMATTED, timeFormatted)
                putExtra(EXTRA_CITY_NAME, cityName)
            }
            return runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
                true
            }.getOrDefault(false)
        }

        fun stopBackgroundAdhan(context: Context) {
            val appCtx = context.applicationContext
            runCatching {
                val intent = Intent(appCtx, PrayerAdhanForegroundService::class.java).apply {
                    action = ACTION_STOP_BACKGROUND_ADHAN
                }
                appCtx.stopService(intent)
            }
        }
    }
}
