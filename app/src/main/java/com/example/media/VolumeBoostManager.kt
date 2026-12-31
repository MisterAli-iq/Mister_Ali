package com.example.media

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import com.example.MainActivity
import com.example.R
import com.example.model.AppSettings
import com.example.model.VolumeBoostScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VolumeBoostState(
    val enabled: Boolean = false,
    val boostPercent: Int = 0, // 0..100 (+0% to +100% loudness boost)
    val frequencyPercent: Int = 0, // -100..+100 (deep bass <-> crisp high frequency)
    val scope: VolumeBoostScope = VolumeBoostScope.APP_ONLY
)

/**
 * Real-time Volume Boost (`LoudnessEnhancer`) and Audio Frequency Tilt (`Equalizer`) controller.
 *
 * Supports two user-selectable scopes:
 * - [VolumeBoostScope.APP_ONLY]: attaches strictly to ExoPlayer's active audio session.
 * - [VolumeBoostScope.SYSTEM_WIDE]: attaches to Android's global output mix (session 0) with graceful fallback,
 *   and posts a persistent interactive notification with boost bar, step controls, Reset, and Stop actions.
 */
object VolumeBoostManager {

    private const val TAG = "VolumeBoostManager"
    const val CHANNEL_ID_VOLUME_BOOST = "mrtubi_volume_boost_channel"
    const val NOTIFICATION_ID_VOLUME_BOOST = 41088

    private const val MAX_LOUDNESS_GAIN_MB = 1500 // +15 dB safe hardware boost ceiling

    private val lock = Any()
    private val _state = MutableStateFlow(VolumeBoostState())
    val state: StateFlow<VolumeBoostState> = _state.asStateFlow()

    private var playerAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var activeEffectSessionId: Int = Int.MIN_VALUE
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var frequencyEqualizer: Equalizer? = null

    fun syncFromSettings(context: Context, settings: AppSettings) {
        applyState(
            context = context,
            newState = VolumeBoostState(
                enabled = settings.volumeBoostEnabled,
                boostPercent = settings.volumeBoostPercent.coerceIn(0, 100),
                frequencyPercent = settings.audioFrequencyPercent.coerceIn(-100, 100),
                scope = settings.volumeBoostScope
            )
        )
    }

    fun applyState(context: Context?, newState: VolumeBoostState) {
        val normalized = newState.copy(
            boostPercent = newState.boostPercent.coerceIn(0, 100),
            frequencyPercent = newState.frequencyPercent.coerceIn(-100, 100)
        )
        _state.value = normalized
        synchronized(lock) {
            applyEffectsLocked(normalized)
        }
        if (context != null) {
            updateSystemNotification(context.applicationContext ?: context, normalized)
        }
    }

    fun attachToPlayerAudioSession(context: Context?, audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return
        synchronized(lock) {
            playerAudioSessionId = audioSessionId
            applyEffectsLocked(_state.value)
        }
        if (context != null) {
            updateSystemNotification(context.applicationContext ?: context, _state.value)
        }
    }

    fun release() {
        synchronized(lock) {
            releaseEffectsLocked()
            playerAudioSessionId = C.AUDIO_SESSION_ID_UNSET
        }
    }

    private fun resolveTargetSessionLocked(scope: VolumeBoostScope): Int {
        return when (scope) {
            VolumeBoostScope.SYSTEM_WIDE -> 0 // Global Android audio output mix
            VolumeBoostScope.APP_ONLY -> playerAudioSessionId
        }
    }

    private fun applyEffectsLocked(cfg: VolumeBoostState) {
        if (!cfg.enabled) {
            releaseEffectsLocked()
            return
        }

        val needsLoudness = cfg.boostPercent > 0
        val needsFreq = cfg.frequencyPercent != 0
        if (!needsLoudness && !needsFreq) {
            releaseEffectsLocked()
            return
        }

        val desiredSession = resolveTargetSessionLocked(cfg.scope)
        if (desiredSession < 0 || desiredSession == C.AUDIO_SESSION_ID_UNSET) {
            return
        }

        if (activeEffectSessionId != desiredSession) {
            releaseEffectsLocked()
            activeEffectSessionId = desiredSession
        }

        if (needsLoudness) {
            if (loudnessEnhancer == null) {
                loudnessEnhancer = createLoudnessEnhancerLocked(desiredSession)
                    ?: if (desiredSession == 0 && playerAudioSessionId > 0) {
                        createLoudnessEnhancerLocked(playerAudioSessionId)
                    } else null
            }
            loudnessEnhancer?.let { enhancer ->
                runCatching {
                    val gainMb = ((cfg.boostPercent / 100f) * MAX_LOUDNESS_GAIN_MB).toInt()
                        .coerceIn(0, MAX_LOUDNESS_GAIN_MB)
                    enhancer.setTargetGain(gainMb)
                    enhancer.enabled = true
                }.onFailure { err ->
                    Log.w(TAG, "LoudnessEnhancer apply failed: ${err.message}")
                }
            }
        } else {
            runCatching { loudnessEnhancer?.enabled = false }
            runCatching { loudnessEnhancer?.release() }
            loudnessEnhancer = null
        }

        if (needsFreq) {
            if (frequencyEqualizer == null) {
                frequencyEqualizer = createFrequencyEqualizerLocked(desiredSession)
                    ?: if (desiredSession == 0 && playerAudioSessionId > 0) {
                        createFrequencyEqualizerLocked(playerAudioSessionId)
                    } else null
            }
            frequencyEqualizer?.let { eq ->
                runCatching {
                    eq.enabled = true
                    val numBands = eq.numberOfBands.toInt().coerceAtLeast(0)
                    val range = eq.bandLevelRange
                    val minMb = range.getOrNull(0)?.toInt() ?: -1200
                    val maxMb = range.getOrNull(1)?.toInt() ?: 1200
                    val tilt = cfg.frequencyPercent / 100f
                    for (band in 0 until numBands) {
                        val normPos = if (numBands <= 1) 0f else ((band.toFloat() / (numBands - 1)) * 2f - 1f)
                        val targetMb = (normPos * tilt * 900f).toInt().coerceIn(minMb, maxMb)
                        eq.setBandLevel(band.toShort(), targetMb.toShort())
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Frequency tilt apply failed: ${err.message}")
                }
            }
        } else {
            runCatching { frequencyEqualizer?.enabled = false }
            runCatching { frequencyEqualizer?.release() }
            frequencyEqualizer = null
        }
    }

    private fun createLoudnessEnhancerLocked(sessionId: Int): LoudnessEnhancer? {
        return runCatching { LoudnessEnhancer(sessionId) }.onFailure { err ->
            Log.w(TAG, "LoudnessEnhancer unavailable on session $sessionId: ${err.message}")
        }.getOrNull()
    }

    private fun createFrequencyEqualizerLocked(sessionId: Int): Equalizer? {
        return runCatching { Equalizer(0, sessionId) }.onFailure { err ->
            Log.w(TAG, "Frequency Equalizer unavailable on session $sessionId: ${err.message}")
        }.getOrNull()
    }

    private fun releaseEffectsLocked() {
        runCatching { loudnessEnhancer?.enabled = false }
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        runCatching { frequencyEqualizer?.enabled = false }
        runCatching { frequencyEqualizer?.release() }
        frequencyEqualizer = null
        activeEffectSessionId = Int.MIN_VALUE
    }

    fun updateSystemNotification(context: Context, cfg: VolumeBoostState) {
        val appCtx = context.applicationContext ?: context
        if (!cfg.enabled || cfg.scope != VolumeBoostScope.SYSTEM_WIDE) {
            cancelSystemNotification(appCtx)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appCtx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching { ensureChannel(appCtx) }
        runCatching {
            val openAppIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPending = PendingIntent.getActivity(
                appCtx,
                NOTIFICATION_ID_VOLUME_BOOST,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            fun actionPendingIntent(action: String, reqCode: Int): PendingIntent {
                val intent = Intent(appCtx, VolumeBoostControlReceiver::class.java).apply {
                    this.action = action
                }
                return PendingIntent.getBroadcast(
                    appCtx,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }

            val minusPending = actionPendingIntent(VolumeBoostControlReceiver.ACTION_DECREASE_BOOST, 41091)
            val plusPending = actionPendingIntent(VolumeBoostControlReceiver.ACTION_INCREASE_BOOST, 41092)
            val resetPending = actionPendingIntent(VolumeBoostControlReceiver.ACTION_RESET_BOOST, 41093)
            val stopPending = actionPendingIntent(VolumeBoostControlReceiver.ACTION_STOP_BOOST, 41094)

            val notification = runCatching {
                val remoteViews = RemoteViews(appCtx.packageName, R.layout.notification_volume_boost).apply {
                    val freqSuffix = when {
                        cfg.frequencyPercent > 0 -> " • تردد +${cfg.frequencyPercent}%"
                        cfg.frequencyPercent < 0 -> " • تردد ${cfg.frequencyPercent}%"
                        else -> ""
                    }
                    setTextViewText(R.id.volume_boost_notif_title, "رفع الصوت على الجهاز بالكامل$freqSuffix")
                    setTextViewText(R.id.volume_boost_notif_percent, "+${cfg.boostPercent}%")
                    setProgressBar(R.id.volume_boost_notif_progress, 100, cfg.boostPercent.coerceIn(0, 100), false)
                    setOnClickPendingIntent(R.id.volume_boost_notif_minus, minusPending)
                    setOnClickPendingIntent(R.id.volume_boost_notif_plus, plusPending)
                    setOnClickPendingIntent(R.id.volume_boost_notif_reset, resetPending)
                    setOnClickPendingIntent(R.id.volume_boost_notif_stop, stopPending)
                }

                NotificationCompat.Builder(appCtx, CHANNEL_ID_VOLUME_BOOST)
                    .setSmallIcon(R.drawable.ic_music_notification)
                    .setContentTitle("رفع الصوت على الجهاز بالكامل (+${cfg.boostPercent}%)")
                    .setContentText("اسحب أو اضغط − / + لضبط مستوى رفع الصوت")
                    .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                    .setCustomContentView(remoteViews)
                    .setCustomBigContentView(remoteViews)
                    .setContentIntent(openPending)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setSilent(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .build()
            }.getOrElse {
                NotificationCompat.Builder(appCtx, CHANNEL_ID_VOLUME_BOOST)
                    .setSmallIcon(R.drawable.ic_music_notification)
                    .setContentTitle("رفع الصوت على الجهاز بالكامل (+${cfg.boostPercent}%)")
                    .setContentText("تحكم بمستوى رفع الصوت من الأزرار بالأسفل")
                    .setProgress(100, cfg.boostPercent.coerceIn(0, 100), false)
                    .addAction(0, "+10%", plusPending)
                    .addAction(0, "إعادة تعيين", resetPending)
                    .addAction(0, "إيقاف", stopPending)
                    .setContentIntent(openPending)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setSilent(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .build()
            }

            NotificationManagerCompat.from(appCtx).notify(NOTIFICATION_ID_VOLUME_BOOST, notification)
        }.onFailure { err ->
            Log.w(TAG, "Failed posting volume boost notification: ${err.message}")
        }
    }

    fun cancelSystemNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext ?: context).cancel(NOTIFICATION_ID_VOLUME_BOOST)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(CHANNEL_ID_VOLUME_BOOST) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID_VOLUME_BOOST,
                    "رفع الصوت على الجهاز",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "التحكم الفوري برفع مستوى الصوت وتردده على مستوى الجهاز"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }
}
