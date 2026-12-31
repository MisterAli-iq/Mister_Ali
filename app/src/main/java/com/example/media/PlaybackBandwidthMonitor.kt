package com.example.media

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.upstream.BandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import com.example.data.remote.MediaStreamResolver
import com.example.model.PreferredQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared real-time ExoPlayer bandwidth telemetry + deterministic adaptive quality & silent recovery engine.
 *
 * Responsibilities:
 * 1. Attaches a single [DefaultBandwidthMeter] to [RahmaPlaybackService]'s ExoPlayer and publishes live throughput.
 * 2. Computes the exact 4-step silent playback recovery plan:
 *    - Step 1: Refresh stream URL fresh at the SAME quality and resume from saved position.
 *    - Step 2: Drop directly to the next lower available quality and resume from saved position.
 *    - Step 3: Switch to an alternative stream/mirror link (clearing client cooldowns) and resume from saved position.
 *    - Step 4+: Continue silent alternate/progressive retries with bounded backoff so playback never stops on an error screen.
 * 3. Computes proactive pre-expiry stream refresh timing so expiring URLs are replaced before HTTP 403 occurs.
 * 4. Evaluates seamless adaptive quality downscaling on weak internet and automatic upscaling when internet improves.
 */
@OptIn(UnstableApi::class)
object PlaybackBandwidthMonitor {

    enum class RecoveryStage {
        REFRESH_STREAM_URL,
        LOWER_QUALITY,
        ALTERNATE_LINK,
        CONTINUOUS_ALTERNATE_RETRY
    }

    data class SilentRecoveryStep(
        val nextAttempt: Int,
        val stage: RecoveryStage,
        val targetQuality: PreferredQuality,
        val targetHeightPx: Int?,
        val preferProgressiveSafe: Boolean,
        val clearVideoCooldownsFirst: Boolean,
        val retryDelayMs: Long
    )

    private val _estimatedBitrateBps = MutableStateFlow(0L)
    val estimatedBitrateBps: StateFlow<Long> = _estimatedBitrateBps.asStateFlow()

    @Volatile
    private var sharedBandwidthMeter: DefaultBandwidthMeter? = null

    fun getOrCreateBandwidthMeter(context: Context): DefaultBandwidthMeter {
        sharedBandwidthMeter?.let { return it }
        return synchronized(this) {
            sharedBandwidthMeter ?: run {
                val appCtx = context.applicationContext ?: context
                val meter = DefaultBandwidthMeter.Builder(appCtx)
                    .setResetOnNetworkTypeChange(true)
                    .build()
                runCatching {
                    val handler = Handler(Looper.getMainLooper())
                    meter.addEventListener(handler, object : BandwidthMeter.EventListener {
                        override fun onBandwidthSample(
                            elapsedMs: Int,
                            bytesTransferred: Long,
                            bitrateEstimate: Long
                        ) {
                            if (bitrateEstimate > 0L) {
                                _estimatedBitrateBps.value = bitrateEstimate
                            }
                        }
                    })
                }
                val initial = meter.bitrateEstimate
                if (initial > 0L) {
                    _estimatedBitrateBps.value = initial
                }
                sharedBandwidthMeter = meter
                meter
            }
        }
    }

    /**
     * Returns the best available network throughput estimate in bits/second, preferring ExoPlayer's
     * real measured [DefaultBandwidthMeter] estimate and falling back to [NetworkCapabilities].
     */
    fun getCurrentEstimatedBitrateBps(context: Context): Long {
        val meterEstimate = sharedBandwidthMeter?.bitrateEstimate?.takeIf { it > 0L }
            ?: _estimatedBitrateBps.value.takeIf { it > 0L }
        if (meterEstimate != null && meterEstimate > 0L) {
            return meterEstimate
        }
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            val downstreamKbps = caps?.linkDownstreamBandwidthKbps ?: 0
            if (downstreamKbps > 0) downstreamKbps.toLong() * 1_000L else 0L
        }.getOrDefault(0L)
    }

    /**
     * Computes the exact automatic silent recovery action in strict order:
     * 1. Attempt 1: Refresh stream URL fresh at the SAME quality & resume at saved position.
     * 2. Attempt 2: Step down directly to the next lower available quality & resume at saved position.
     * 3. Attempt 3: Try an alternative stream/mirror link & resume at saved position.
     * 4. Attempt 4+: Continue trying alternative/safe streams with bounded backoff (never terminates into a blocking error).
     */
    fun computeNextSilentRecoveryStep(
        currentAttempt: Int,
        currentQuality: PreferredQuality,
        currentHeightPx: Int?,
        availableQualityHeights: List<Int>,
        isAutoNetworkMode: Boolean = true
    ): SilentRecoveryStep {
        val nextAttempt = (currentAttempt + 1).coerceAtLeast(1)
        val sortedAvailable = availableQualityHeights.filter { it >= 144 }.distinct().sortedDescending()
        val refHeight = currentHeightPx?.takeIf { it >= 144 } ?: currentQuality.maxHeightPx
        val nextLowerH = MediaStreamResolver.getNextLowerAvailableHeight(sortedAvailable, refHeight)
        val lowestH = sortedAvailable.minOrNull()

        // When user explicitly selected a fixed quality (NOT "تلقائي حسب الشبكة"),
        // keep their exact requested quality across multiple distinct InnerTube clients first (attempts 1..3),
        // without prematurely clearing client cooldowns on attempt 2 (which would hit the same broken client!).
        if (!isAutoNetworkMode) {
            val lockedHeight = currentHeightPx?.takeIf { it >= 144 } ?: currentQuality.maxHeightPx
            val backoffMs = when (nextAttempt) {
                1 -> 120L
                2 -> 180L
                3 -> 260L
                4 -> 900L
                5 -> 1_800L
                else -> 3_000L
            }
            return SilentRecoveryStep(
                nextAttempt = nextAttempt,
                stage = when (nextAttempt) {
                    1 -> RecoveryStage.REFRESH_STREAM_URL
                    2, 3 -> RecoveryStage.ALTERNATE_LINK
                    else -> RecoveryStage.CONTINUOUS_ALTERNATE_RETRY
                },
                targetQuality = currentQuality,
                targetHeightPx = lockedHeight,
                preferProgressiveSafe = nextAttempt >= 4 && lockedHeight <= 360,
                clearVideoCooldownsFirst = nextAttempt >= 4,
                retryDelayMs = backoffMs
            )
        }

        return when (nextAttempt) {
            1 -> {
                // Step 1: Re-fetch stream URL fresh with same quality and resume from saved position
                SilentRecoveryStep(
                    nextAttempt = 1,
                    stage = RecoveryStage.REFRESH_STREAM_URL,
                    targetQuality = currentQuality,
                    targetHeightPx = currentHeightPx?.takeIf { it >= 144 },
                    preferProgressiveSafe = false,
                    clearVideoCooldownsFirst = false,
                    retryDelayMs = 120L
                )
            }
            2 -> {
                // Step 2: Failed twice -> drop directly to the next lower quality
                val loweredH = nextLowerH ?: nextStandardLowerHeight(refHeight)
                val loweredQ = preferredQualityForHeightPx(loweredH)
                SilentRecoveryStep(
                    nextAttempt = 2,
                    stage = RecoveryStage.LOWER_QUALITY,
                    targetQuality = loweredQ,
                    targetHeightPx = loweredH,
                    preferProgressiveSafe = false,
                    clearVideoCooldownsFirst = false,
                    retryDelayMs = 150L
                )
            }
            3 -> {
                // Step 3: Failed 3 times -> switch to alternative stream / mirror link
                val safeAltH = sortedAvailable.firstOrNull { it <= 360 } ?: nextLowerH ?: 360
                SilentRecoveryStep(
                    nextAttempt = 3,
                    stage = RecoveryStage.ALTERNATE_LINK,
                    targetQuality = preferredQualityForHeightPx(safeAltH),
                    targetHeightPx = null,
                    preferProgressiveSafe = true,
                    clearVideoCooldownsFirst = true,
                    retryDelayMs = 220L
                )
            }
            else -> {
                // Step 4+: Continuous silent alternate/lowest recovery with bounded backoff so video never errors out
                val targetH = lowestH ?: 240
                val backoffMs = when (nextAttempt) {
                    4 -> 900L
                    5 -> 1_800L
                    6 -> 3_000L
                    else -> 4_500L
                }
                SilentRecoveryStep(
                    nextAttempt = nextAttempt,
                    stage = RecoveryStage.CONTINUOUS_ALTERNATE_RETRY,
                    targetQuality = preferredQualityForHeightPx(targetH),
                    targetHeightPx = if (nextAttempt % 2 == 0) targetH else null,
                    preferProgressiveSafe = true,
                    clearVideoCooldownsFirst = true,
                    retryDelayMs = backoffMs
                )
            }
        }
    }

    /**
     * Computes how many milliseconds from [nowMs] to wait before proactively refreshing an active
     * stream URL prior to its [expiryEpochMs] so playback never stalls with HTTP 403.
     *
     * Refreshes 4 minutes before expiry (or at 75% of remaining lifetime when TTL is shorter),
     * always clamping to a safe minimum delay.
     */
    fun computePreExpiryRefreshDelayMs(
        expiryEpochMs: Long?,
        nowMs: Long = System.currentTimeMillis(),
        safetyLeadMs: Long = 240_000L
    ): Long? {
        if (expiryEpochMs == null || expiryEpochMs <= 0L) return null
        val remainingMs = expiryEpochMs - nowMs
        if (remainingMs <= 15_000L) return 1_000L
        val leadBasedDelay = remainingMs - safetyLeadMs
        val proportionalDelay = (remainingMs * 0.75).toLong()
        val chosen = if (remainingMs > safetyLeadMs * 2) {
            leadBasedDelay
        } else {
            minOf(leadBasedDelay.coerceAtLeast(15_000L), proportionalDelay)
        }
        return chosen.coerceAtLeast(15_000L)
    }

    /**
     * Minimum sustained bitrate (bps) needed to stream a given video height smoothly without stalling.
     */
    fun requiredBitrateForHeightBps(heightPx: Int): Long = when {
        heightPx >= 1080 -> 4_500_000L
        heightPx >= 720 -> 2_200_000L
        heightPx >= 480 -> 1_100_000L
        heightPx >= 360 -> 650_000L
        heightPx >= 240 -> 350_000L
        else -> 180_000L
    }

    /**
     * Bitrate (bps) with ~25% hysteresis headroom required before automatically stepping UP to [heightPx].
     */
    fun upscaleThresholdForHeightBps(heightPx: Int): Long =
        (requiredBitrateForHeightBps(heightPx) * 1.25).toLong()

    /**
     * Evaluates whether active playback should seamlessly step DOWN (weak internet / stalls)
     * or seamlessly step UP (improved internet back toward [preferredCeilingHeightPx]).
     *
     * Returns the new target height in px, or `null` when the current quality should be kept.
     */
    fun evaluateAdaptiveQualityTarget(
        currentHeightPx: Int,
        preferredCeilingHeightPx: Int,
        availableHeights: List<Int>,
        estimatedBitrateBps: Long,
        recentStallCount: Int,
        stableDurationMs: Long,
        currentTimeMs: Long,
        lastSwitchTimeMs: Long,
        downscaleCooldownMs: Long = 8_000L,
        upscaleCooldownMs: Long = 15_000L,
        minStableBeforeUpscaleMs: Long = 15_000L,
        isAutoNetworkMode: Boolean = true
    ): Int? {
        if (!isAutoNetworkMode) return null
        if (currentHeightPx < 144) return null
        val sortedDesc = availableHeights.filter { it >= 144 }.distinct().sortedDescending()
        if (sortedDesc.size < 2) return null

        val elapsedSinceSwitch = (currentTimeMs - lastSwitchTimeMs).coerceAtLeast(0L)

        // 1. Weak internet or buffering stalls -> automatically step down to lower quality without stopping
        val minRequiredBps = requiredBitrateForHeightBps(currentHeightPx)
        val bandwidthTooLow = estimatedBitrateBps in 1L until ((minRequiredBps * 0.78).toLong())
        val shouldStepDown = recentStallCount >= 1 || bandwidthTooLow
        if (shouldStepDown && elapsedSinceSwitch >= downscaleCooldownMs) {
            val lowerHeight = MediaStreamResolver.getNextLowerAvailableHeight(sortedDesc, currentHeightPx)
            if (lowerHeight != null && lowerHeight < currentHeightPx) {
                return lowerHeight
            }
        }

        // 2. Improved internet & stable playback -> automatically return toward higher quality up to user's ceiling
        val effectiveCeiling = preferredCeilingHeightPx.coerceAtLeast(144)
        if (currentHeightPx < effectiveCeiling &&
            recentStallCount == 0 &&
            stableDurationMs >= minStableBeforeUpscaleMs &&
            elapsedSinceSwitch >= upscaleCooldownMs &&
            estimatedBitrateBps > 0L
        ) {
            val nextHigher = MediaStreamResolver.getNextHigherAvailableHeight(sortedDesc, currentHeightPx)
            if (nextHigher != null && nextHigher <= effectiveCeiling) {
                val neededForUpscale = upscaleThresholdForHeightBps(nextHigher)
                if (estimatedBitrateBps >= neededForUpscale) {
                    return nextHigher
                }
            }
        }

        return null
    }

    private fun nextStandardLowerHeight(currentHeightPx: Int): Int = when {
        currentHeightPx > 720 -> 720
        currentHeightPx > 480 -> 480
        currentHeightPx > 360 -> 360
        currentHeightPx > 240 -> 240
        else -> 144
    }

    private fun preferredQualityForHeightPx(heightPx: Int): PreferredQuality = when {
        heightPx >= 1080 -> PreferredQuality.HIGH
        heightPx >= 720 -> PreferredQuality.MEDIUM
        heightPx >= 480 -> PreferredQuality.STANDARD_480
        heightPx >= 360 -> PreferredQuality.LOW_360
        else -> PreferredQuality.DATA_SAVER
    }
}
