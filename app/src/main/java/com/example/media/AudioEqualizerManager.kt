package com.example.media

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.util.Log
import androidx.media3.common.C
import com.example.model.AppSettings
import com.example.model.EqualizerPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqualizerState(
    val enabled: Boolean = false,
    val preset: EqualizerPreset = EqualizerPreset.NORMAL,
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostPercent: Int = 0
)

/**
 * Real-time Android hardware/software audio Equalizer (5-band mapping) + BassBoost engine.
 * Safely attaches to ExoPlayer's active `audioSessionId` and gracefully no-ops on devices or
 * test runners (Robolectric) that do not expose platform AudioEffect DSPs.
 */
object AudioEqualizerManager {

    private const val TAG = "AudioEqualizerManager"
    val BAND_LABELS: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")

    private val lock = Any()
    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    fun syncFromSettings(settings: AppSettings) {
        applyState(
            EqualizerState(
                enabled = settings.equalizerEnabled,
                preset = settings.equalizerPreset,
                bandLevelsMb = normalizeBands(settings.equalizerBandLevelsMb),
                bassBoostPercent = settings.bassBoostPercent.coerceIn(0, 100)
            )
        )
    }

    fun applyState(newState: EqualizerState) {
        val normalized = newState.copy(
            bandLevelsMb = normalizeBands(newState.bandLevelsMb),
            bassBoostPercent = newState.bassBoostPercent.coerceIn(0, 100)
        )
        _state.value = normalized
        synchronized(lock) {
            applyToActiveEffectsLocked(normalized)
        }
    }

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return
        synchronized(lock) {
            if (attachedSessionId != audioSessionId || equalizer == null) {
                releaseLocked()
                attachedSessionId = audioSessionId
                runCatching {
                    equalizer = Equalizer(0, audioSessionId)
                }.onFailure { err ->
                    Log.w(TAG, "Hardware Equalizer unavailable for session $audioSessionId: ${err.message}")
                    equalizer = null
                }
                runCatching {
                    bassBoost = BassBoost(0, audioSessionId)
                }.onFailure { err ->
                    Log.w(TAG, "Hardware BassBoost unavailable for session $audioSessionId: ${err.message}")
                    bassBoost = null
                }
            }
            applyToActiveEffectsLocked(_state.value)
        }
    }

    fun release() {
        synchronized(lock) {
            releaseLocked()
        }
    }

    private fun releaseLocked() {
        runCatching { equalizer?.enabled = false }
        runCatching { equalizer?.release() }
        equalizer = null
        runCatching { bassBoost?.enabled = false }
        runCatching { bassBoost?.release() }
        bassBoost = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }

    private fun applyToActiveEffectsLocked(cfg: EqualizerState) {
        val eq = equalizer
        if (eq != null) {
            runCatching {
                eq.enabled = cfg.enabled
                val numBands = eq.numberOfBands.toInt().coerceAtLeast(0)
                if (numBands > 0) {
                    val range = eq.bandLevelRange
                    val minMb = range.getOrNull(0)?.toInt() ?: -1200
                    val maxMb = range.getOrNull(1)?.toInt() ?: 1200
                    for (bandIdx in 0 until numBands) {
                        val mappedIdx = if (numBands == 1) {
                            0
                        } else {
                            ((bandIdx.toFloat() / (numBands - 1)) * 4f).toInt().coerceIn(0, 4)
                        }
                        val targetMb = if (cfg.enabled) {
                            cfg.bandLevelsMb[mappedIdx].coerceIn(minMb, maxMb)
                        } else {
                            0
                        }
                        eq.setBandLevel(bandIdx.toShort(), targetMb.toShort())
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Failed applying EQ bands: ${err.message}")
            }
        }

        val bass = bassBoost
        if (bass != null) {
            runCatching {
                val shouldEnableBass = cfg.enabled && cfg.bassBoostPercent > 0
                bass.enabled = shouldEnableBass
                if (bass.strengthSupported) {
                    val strength = if (shouldEnableBass) {
                        (cfg.bassBoostPercent * 10).coerceIn(0, 1000).toShort()
                    } else {
                        0.toShort()
                    }
                    bass.setStrength(strength)
                }
            }.onFailure { err ->
                Log.w(TAG, "Failed applying BassBoost: ${err.message}")
            }
        }
    }

    private fun normalizeBands(raw: List<Int>): List<Int> =
        List(5) { idx -> (raw.getOrNull(idx) ?: 0).coerceIn(-1200, 1200) }
}
