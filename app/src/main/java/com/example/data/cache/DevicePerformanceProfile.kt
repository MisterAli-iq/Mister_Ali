package com.example.data.cache

import android.app.ActivityManager
import android.content.Context
import android.os.Build

/**
 * Hardware-aware runtime performance tier & Lite Mode coordinator.
 *
 * Automatically adapts ExoPlayer RAM buffers, Coil image cache percentages,
 * concurrent background I/O, and live MiniPlayer surface rendering to keep
 * video playback and scrolling smooth on low-end and mid-range Android devices.
 */
object DevicePerformanceProfile {

    enum class PerformanceTier(val titleArabic: String) {
        LOW_END("جهاز اقتصادي"),
        MID_RANGE("جهاز متوسط"),
        HIGH_END("جهاز قوي")
    }

    private const val GB_BYTES = 1024L * 1024L * 1024L
    private const val LOW_END_RAM_THRESHOLD_BYTES = (3.5 * GB_BYTES).toLong()
    private const val MID_RANGE_RAM_THRESHOLD_BYTES = (4.5 * GB_BYTES).toLong()

    @Volatile
    private var cachedTier: PerformanceTier? = null

    @Volatile
    private var cachedTotalRamMb: Int = 0

    @Volatile
    private var testTierOverride: PerformanceTier? = null

    @Volatile
    var isLiteModeActive: Boolean = false
        private set

    @Volatile
    var videoFrameRatePreference: com.example.model.VideoFrameRatePreference =
        com.example.model.VideoFrameRatePreference.AUTO
        private set

    fun initialize(context: Context) {
        detectTier(context)
    }

    fun detectTier(context: Context?): PerformanceTier {
        testTierOverride?.let { return it }
        cachedTier?.let { return it }
        if (context == null) return PerformanceTier.MID_RANGE

        val appCtx = context.applicationContext ?: context
        val detected = runCatching {
            val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            val totalBytes = memInfo.totalMem
            if (totalBytes > 0L) {
                cachedTotalRamMb = (totalBytes / (1024L * 1024L)).toInt()
            }
            val isLowRam = am?.isLowRamDevice == true
            val cpuCores = Runtime.getRuntime().availableProcessors()

            when {
                isLowRam -> PerformanceTier.LOW_END
                totalBytes in 1L..LOW_END_RAM_THRESHOLD_BYTES -> PerformanceTier.LOW_END
                totalBytes in (LOW_END_RAM_THRESHOLD_BYTES + 1L)..MID_RANGE_RAM_THRESHOLD_BYTES -> PerformanceTier.MID_RANGE
                cpuCores in 1..4 && Build.VERSION.SDK_INT <= Build.VERSION_CODES.R -> PerformanceTier.MID_RANGE
                totalBytes > MID_RANGE_RAM_THRESHOLD_BYTES -> PerformanceTier.HIGH_END
                else -> PerformanceTier.MID_RANGE
            }
        }.getOrDefault(PerformanceTier.MID_RANGE)

        cachedTier = detected
        return detected
    }

    fun totalRamLabelArabic(context: Context? = null): String {
        if (cachedTotalRamMb <= 0 && context != null) {
            detectTier(context)
        }
        val ramMb = cachedTotalRamMb
        if (ramMb <= 0) return detectTier(context).titleArabic
        val gb = (ramMb + 512) / 1024
        return "${gb.coerceAtLeast(1)} GB RAM • ${detectTier(context).titleArabic}"
    }

    /**
     * Auto-enables Lite Mode by default on low-end and mid-range (<= 4 GB RAM) devices
     * whenever the user has not explicitly saved a preference yet.
     */
    fun recommendedLiteModeDefault(context: Context?): Boolean {
        val tier = detectTier(context)
        return tier == PerformanceTier.LOW_END || tier == PerformanceTier.MID_RANGE
    }

    fun setLiteModeEnabled(enabled: Boolean) {
        isLiteModeActive = enabled
    }

    fun setVideoFrameRatePreference(pref: com.example.model.VideoFrameRatePreference) {
        videoFrameRatePreference = pref
    }

    fun resolveEffectiveMaxVideoFps(
        pref: com.example.model.VideoFrameRatePreference = videoFrameRatePreference,
        tier: PerformanceTier = effectiveTier(null),
        liteMode: Boolean = isLiteModeActive
    ): Int {
        return when (pref) {
            com.example.model.VideoFrameRatePreference.STABLE_30 -> 30
            com.example.model.VideoFrameRatePreference.SMOOTH_60 -> 60
            com.example.model.VideoFrameRatePreference.SMOOTH_90 -> 90
            com.example.model.VideoFrameRatePreference.SMOOTH_120 -> 120
            com.example.model.VideoFrameRatePreference.ULTRA_144 -> 144
            com.example.model.VideoFrameRatePreference.AUTO -> when {
                liteMode || tier == PerformanceTier.LOW_END -> 30
                tier == PerformanceTier.HIGH_END -> 144
                else -> 60
            }
        }
    }

    fun shouldPreferHighFpsStreams(
        pref: com.example.model.VideoFrameRatePreference = videoFrameRatePreference,
        tier: PerformanceTier = effectiveTier(null),
        liteMode: Boolean = isLiteModeActive
    ): Boolean {
        return when (pref) {
            com.example.model.VideoFrameRatePreference.STABLE_30 -> false
            com.example.model.VideoFrameRatePreference.SMOOTH_60,
            com.example.model.VideoFrameRatePreference.SMOOTH_90,
            com.example.model.VideoFrameRatePreference.SMOOTH_120,
            com.example.model.VideoFrameRatePreference.ULTRA_144 -> true
            com.example.model.VideoFrameRatePreference.AUTO -> !liteMode && tier == PerformanceTier.HIGH_END
        }
    }

    fun effectiveTier(context: Context? = null): PerformanceTier {
        val hardwareTier = testTierOverride ?: cachedTier ?: detectTier(context)
        return if (isLiteModeActive && hardwareTier == PerformanceTier.HIGH_END) {
            PerformanceTier.LOW_END
        } else if (isLiteModeActive) {
            PerformanceTier.LOW_END
        } else {
            hardwareTier
        }
    }

    // --- Dynamic ExoPlayer Main Buffer Budgets ---

    fun mainPlayerTargetRamBytes(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 16 * 1024 * 1024   // 16 MB (prevents GC pauses on 2-4GB phones)
        PerformanceTier.MID_RANGE -> 28 * 1024 * 1024 // 28 MB
        PerformanceTier.HIGH_END -> 48 * 1024 * 1024  // 48 MB
    }

    fun mainPlayerMinBufferMs(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 18_000
        PerformanceTier.MID_RANGE -> 32_000
        PerformanceTier.HIGH_END -> 60_000
    }

    fun mainPlayerMaxBufferMs(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 32_000
        PerformanceTier.MID_RANGE -> 55_000
        PerformanceTier.HIGH_END -> 90_000
    }

    fun mainPlayerBufferForPlaybackMs(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 350
        PerformanceTier.MID_RANGE -> 250
        PerformanceTier.HIGH_END -> 180
    }

    fun mainPlayerBufferAfterRebufferMs(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 900
        PerformanceTier.MID_RANGE -> 650
        PerformanceTier.HIGH_END -> 450
    }

    fun mainPlayerBackBufferMs(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 30_000   // 30s RAM back-buffer (disk SimpleCache handles older seeks)
        PerformanceTier.MID_RANGE -> 60_000 // 1 min
        PerformanceTier.HIGH_END -> 120_000 // 2 min
    }

    // --- Dynamic Shorts Buffer Budgets ---

    fun shortsTargetRamBytes(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 10 * 1024 * 1024
        PerformanceTier.MID_RANGE -> 16 * 1024 * 1024
        PerformanceTier.HIGH_END -> 24 * 1024 * 1024
    }

    fun shortsMinBufferMs(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 12_000
        PerformanceTier.MID_RANGE -> 24_000
        PerformanceTier.HIGH_END -> 45_000
    }

    fun shortsMaxBufferMs(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 22_000
        PerformanceTier.MID_RANGE -> 40_000
        PerformanceTier.HIGH_END -> 70_000
    }

    fun shortsBackBufferMs(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 15_000
        PerformanceTier.MID_RANGE -> 30_000
        PerformanceTier.HIGH_END -> 45_000
    }

    // --- Image & Network / Background I/O Concurrency ---

    fun coilMemoryCachePercent(context: Context? = null): Double = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 0.10
        PerformanceTier.MID_RANGE -> 0.14
        PerformanceTier.HIGH_END -> 0.18
    }

    fun okHttpMaxRequests(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 24
        PerformanceTier.MID_RANGE -> 40
        PerformanceTier.HIGH_END -> 64
    }

    fun okHttpMaxRequestsPerHost(context: Context? = null): Int = when (effectiveTier(context)) {
        PerformanceTier.LOW_END -> 8
        PerformanceTier.MID_RANGE -> 16
        PerformanceTier.HIGH_END -> 24
    }

    fun rollingCacheMaxAheadMs(context: Context? = null): Long {
        if (context != null && cachedTier == null && testTierOverride == null) {
            detectTier(context)
        }
        if (isLiteModeActive) return 35_000L
        if (testTierOverride == null && cachedTotalRamMb <= 0) return 90_000L
        return when (effectiveTier(context)) {
            PerformanceTier.LOW_END -> 35_000L  // Light rolling ahead cache to avoid eMMC I/O contention
            PerformanceTier.MID_RANGE -> 60_000L
            PerformanceTier.HIGH_END -> 90_000L
        }
    }

    fun shouldPreloadFeedThumbnails(context: Context? = null): Boolean {
        return !isLiteModeActive && effectiveTier(context) != PerformanceTier.LOW_END
    }

    fun shouldRenderLiveMiniPlayerVideo(liteModeSetting: Boolean): Boolean {
        return !liteModeSetting && !isLiteModeActive
    }

    internal fun overrideTierForTest(tier: PerformanceTier?) {
        testTierOverride = tier
    }

    internal fun resetForTest() {
        testTierOverride = null
        cachedTier = null
        cachedTotalRamMb = 0
        isLiteModeActive = false
        videoFrameRatePreference = com.example.model.VideoFrameRatePreference.AUTO
    }
}
