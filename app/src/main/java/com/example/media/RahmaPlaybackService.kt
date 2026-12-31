package com.example.media

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.EnvironmentalReverb
import android.media.audiofx.PresetReverb
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.data.cache.AppCacheManager
import com.example.data.cache.SessionVideoCacheManager
import com.example.model.AudioVoiceEffect
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Background playback & system media controls service backed by Jetpack Media3 [MediaSessionService].
 * Automatically publishes a MediaStyle notification with song title, artist name, and album art,
 * integrates with lock screen / Quick Settings / Bluetooth controls, and supports real-time Audio Voice FX.
 */
@OptIn(UnstableApi::class)
class RahmaPlaybackService : MediaSessionService() {

    companion object {
        const val CUSTOM_COMMAND_SET_VOICE_EFFECT = "com.example.action.SET_VOICE_EFFECT"
        const val EXTRA_VOICE_EFFECT = "voice_effect"
        const val EXTRA_PLAYBACK_SPEED = "playback_speed"
        const val EXTRA_VOICE_TONE_SLIDER = "voice_tone_slider"
        const val EXTRA_ECHO_STRENGTH = "echo_strength"
        const val EXTRA_ECHO_SPACE = "echo_space"
        const val ACTION_OPEN_NOW_PLAYING_PLAYER = "com.example.action.OPEN_NOW_PLAYING_PLAYER"
        const val EXTRA_OPEN_NOW_PLAYING_PLAYER = "com.example.extra.OPEN_NOW_PLAYING_PLAYER"
        private const val TAG = "RahmaPlaybackService"

        @Volatile
        var isServiceRunning: Boolean = false
            private set
    }

    var mediaSession: MediaSession? = null
        private set

    private var environmentalReverb: EnvironmentalReverb? = null
    private var presetReverb: PresetReverb? = null
    private var boundReverbAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var currentVoiceEffect: AudioVoiceEffect = AudioVoiceEffect.NORMAL
    private var currentPlaybackSpeed: Float = 1.0f
    private var currentVoiceToneSlider: Float = AudioVoiceEffect.DEFAULT_TONE_SLIDER
    private var currentEchoStrength: Int = AudioVoiceEffect.DEFAULT_ECHO_STRENGTH
    private var currentEchoSpace: Int = AudioVoiceEffect.DEFAULT_ECHO_SPACE

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        AppCacheManager.initialize(this)

        val mediaSourceFactory = AppCacheManager.buildMediaSourceFactory(this)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val bandwidthMeter = PlaybackBandwidthMonitor.getOrCreateBandwidthMeter(this)

        val player = ExoPlayer.Builder(this, AppCacheManager.buildRenderersFactory(this))
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(AppCacheManager.buildMainPlayerLoadControl())
            .setBandwidthMeter(bandwidthMeter)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS)
            .build()

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                applyVoiceEffectInternal(player, audioSessionId)
                AudioEqualizerManager.attachToAudioSession(audioSessionId)
                VolumeBoostManager.attachToPlayerAudioSession(this@RahmaPlaybackService, audioSessionId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    applyVoiceEffectInternal(player, player.audioSessionId)
                    AudioEqualizerManager.attachToAudioSession(player.audioSessionId)
                    VolumeBoostManager.attachToPlayerAudioSession(this@RahmaPlaybackService, player.audioSessionId)
                }
            }
        })

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_OPEN_NOW_PLAYING_PLAYER
            putExtra(EXTRA_OPEN_NOW_PLAYING_PLAYER, true)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val sessionCallback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(CUSTOM_COMMAND_SET_VOICE_EFFECT, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: MutableList<androidx.media3.common.MediaItem>
            ): ListenableFuture<MutableList<androidx.media3.common.MediaItem>> {
                val resolvedItems = mediaItems.map { item ->
                    val targetUri = item.localConfiguration?.uri ?: item.requestMetadata.mediaUri
                    if (targetUri == null) {
                        item
                    } else {
                        val uriStr = targetUri.toString()
                        val isHls = com.example.data.remote.MediaStreamResolver.isHlsStreamUrl(uriStr)
                        val needsUri = item.localConfiguration?.uri == null
                        val needsMime = isHls && item.localConfiguration?.mimeType != androidx.media3.common.MimeTypes.APPLICATION_M3U8
                        if (needsUri || needsMime) {
                            val builder = item.buildUpon().setUri(targetUri)
                            if (isHls) {
                                builder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
                            }
                            builder.build()
                        } else {
                            item
                        }
                    }
                }.toMutableList()
                return Futures.immediateFuture(resolvedItems)
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == CUSTOM_COMMAND_SET_VOICE_EFFECT) {
                    val effectName = args.getString(EXTRA_VOICE_EFFECT)
                    val parsedEffect = runCatching {
                        AudioVoiceEffect.valueOf(effectName ?: "")
                    }.getOrDefault(AudioVoiceEffect.NORMAL)
                    val requestedSpeed = args.getFloat(EXTRA_PLAYBACK_SPEED, currentPlaybackSpeed)
                        .coerceIn(0.25f, 3.0f)
                    val requestedToneSlider = AudioVoiceEffect.clampToneSlider(
                        args.getFloat(EXTRA_VOICE_TONE_SLIDER, currentVoiceToneSlider)
                    )
                    val requestedEchoStrength = AudioVoiceEffect.clampEchoPercent(
                        args.getInt(EXTRA_ECHO_STRENGTH, currentEchoStrength)
                    )
                    val requestedEchoSpace = AudioVoiceEffect.clampEchoPercent(
                        args.getInt(EXTRA_ECHO_SPACE, currentEchoSpace)
                    )

                    currentVoiceEffect = parsedEffect
                    currentPlaybackSpeed = requestedSpeed
                    currentVoiceToneSlider = requestedToneSlider
                    currentEchoStrength = requestedEchoStrength
                    currentEchoSpace = requestedEchoSpace
                    applyVoiceEffectInternal(player, player.audioSessionId)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(sessionCallback)
            .build()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelName(R.string.media_notification_channel_name)
            .build().apply {
                setSmallIcon(R.drawable.ic_music_notification)
            }
        setMediaNotificationProvider(notificationProvider)
    }

    private fun releaseReverbEffects() {
        runCatching {
            environmentalReverb?.enabled = false
            environmentalReverb?.release()
        }
        environmentalReverb = null
        runCatching {
            presetReverb?.enabled = false
            presetReverb?.release()
        }
        presetReverb = null
        boundReverbAudioSessionId = C.AUDIO_SESSION_ID_UNSET
    }

    private fun applyVoiceEffectInternal(exoPlayer: ExoPlayer, audioSessionId: Int) {
        val effect = currentVoiceEffect
        val speed = currentPlaybackSpeed.coerceIn(0.25f, 3.0f)
        val effectivePitch = when {
            effect.isToneEffect -> {
                if (kotlin.math.abs(currentVoiceToneSlider) > 0.01f) {
                    AudioVoiceEffect.computeTonePitchAndSpeed(currentVoiceToneSlider).first
                } else {
                    effect.pitchMultiplier
                }
            }
            else -> effect.pitchMultiplier
        }.coerceIn(0.5f, 2.0f)

        runCatching {
            exoPlayer.playbackParameters = PlaybackParameters(speed, effectivePitch)
        }.onFailure {
            Log.w(TAG, "Failed updating PlaybackParameters: ${it.message}")
        }

        runCatching {
            val dsp = AudioVoiceEffect.computeEchoDspParams(currentEchoStrength, currentEchoSpace)
            if (effect.enableReverb && dsp.sendLevel > 0.01f && audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                if (boundReverbAudioSessionId != audioSessionId) {
                    releaseReverbEffects()
                    boundReverbAudioSessionId = audioSessionId
                }
                // Try continuous EnvironmentalReverb first for smooth Strength + Room/Space Dimensions control
                val appliedEnv = runCatching {
                    val env = environmentalReverb ?: EnvironmentalReverb(0, audioSessionId).also {
                        environmentalReverb = it
                    }
                    env.roomLevel = dsp.roomLevelMb
                    env.reverbLevel = dsp.reverbLevelMb
                    env.decayTime = dsp.decayTimeMs
                    env.diffusion = dsp.diffusion
                    env.density = dsp.density
                    env.enabled = true
                    exoPlayer.setAuxEffectInfo(androidx.media3.common.AuxEffectInfo(env.id, dsp.sendLevel))
                    true
                }.getOrDefault(false)

                if (!appliedEnv) {
                    runCatching {
                        environmentalReverb?.release()
                        environmentalReverb = null
                    }
                    val targetPreset = when (dsp.presetTier) {
                        0 -> PresetReverb.PRESET_SMALLROOM
                        1 -> PresetReverb.PRESET_MEDIUMROOM
                        2 -> PresetReverb.PRESET_MEDIUMHALL
                        else -> PresetReverb.PRESET_LARGEHALL
                    }
                    val reverb = presetReverb ?: PresetReverb(0, audioSessionId).also {
                        presetReverb = it
                    }
                    reverb.preset = targetPreset
                    reverb.enabled = true
                    exoPlayer.setAuxEffectInfo(androidx.media3.common.AuxEffectInfo(reverb.id, dsp.sendLevel))
                }
            } else {
                releaseReverbEffects()
                exoPlayer.setAuxEffectInfo(
                    androidx.media3.common.AuxEffectInfo(
                        androidx.media3.common.AuxEffectInfo.NO_AUX_EFFECT_ID,
                        0f
                    )
                )
            }
        }.onFailure {
            Log.w(TAG, "Reverb setup ignored: ${it.message}")
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        val currentUri = player?.currentMediaItem?.localConfiguration?.uri?.toString()
        val playingFromSessionTempCache = SessionVideoCacheManager.isSessionCacheUri(currentUri)
        if (playingFromSessionTempCache) {
            runCatching {
                player?.stop()
                player?.clearMediaItems()
            }
        }
        runCatching { SessionVideoCacheManager.clearAllSessionCache(applicationContext) }
        runCatching { AppCacheManager.clearSessionMediaCache(applicationContext) }
        if (player == null ||
            playingFromSessionTempCache ||
            !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        isServiceRunning = false
        releaseReverbEffects()
        AudioEqualizerManager.release()
        VolumeBoostManager.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        runCatching { SessionVideoCacheManager.clearAllSessionCache(applicationContext) }
        runCatching { AppCacheManager.clearSessionMediaCache(applicationContext) }
        super.onDestroy()
    }
}
