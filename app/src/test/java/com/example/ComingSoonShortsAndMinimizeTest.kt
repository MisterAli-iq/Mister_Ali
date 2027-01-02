package com.example

import com.example.addons.AppAddonId
import com.example.data.cache.DevicePerformanceProfile
import com.example.data.remote.MediaStreamResolver
import com.example.data.remote.StreamFormatCandidate
import com.example.model.AppSettings
import com.example.model.PreferredQuality
import com.example.model.VideoFrameRatePreference
import com.example.ui.components.TopBarActionId
import com.example.ui.components.shouldMinimizeOnDragRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComingSoonShortsAndMinimizeTest {

    @Test
    fun montageStudioAndAliases_areComingSoonAndHiddenFromShortcuts() {
        assertTrue(AppAddonId.PRO_MONTAGE_STUDIO.isComingSoon)
        assertTrue(AppAddonId.VIDEO_EDITOR.isComingSoon)
        assertTrue(AppAddonId.AUDIO_STUDIO.isComingSoon)

        // Remains visible in storeEntries so it can be displayed as "قريباً"
        assertTrue(AppAddonId.PRO_MONTAGE_STUDIO in AppAddonId.storeEntries)

        // Excluded from availableStoreEntries and top-bar addon catalog
        assertFalse(AppAddonId.PRO_MONTAGE_STUDIO in AppAddonId.availableStoreEntries)
        assertFalse(AppAddonId.VIDEO_EDITOR in AppAddonId.availableStoreEntries)
        assertFalse(AppAddonId.AUDIO_STUDIO in AppAddonId.availableStoreEntries)
        assertTrue(TopBarActionId.addonCatalog.none { it.addonId?.isComingSoon == true })
    }

    @Test
    fun shouldMinimizeOnDragRelease_respectsUpwardReversal() {
        assertFalse(
            shouldMinimizeOnDragRelease(totalDy = 150f, lastDeltaY = -5f, thresholdPx = 88f)
        )
        assertTrue(
            shouldMinimizeOnDragRelease(totalDy = 120f, lastDeltaY = 2f, thresholdPx = 88f)
        )
        assertTrue(
            shouldMinimizeOnDragRelease(totalDy = 65f, lastDeltaY = 12f, thresholdPx = 88f)
        )
        assertFalse(
            shouldMinimizeOnDragRelease(totalDy = 40f, lastDeltaY = 2f, thresholdPx = 88f)
        )
    }

    @Test
    fun shortsDownloadQuality_isIndependentFromVideoDownloadQuality() {
        val settings = AppSettings()
        assertEquals(PreferredQuality.HIGH, settings.shortsDownloadQuality)
        assertEquals(0, settings.shortsDownloadQualityHeightPx)
        assertFalse(settings.shortsDownloadQualityRemembered)

        val updated = settings.copy(
            shortsDownloadQuality = PreferredQuality.MEDIUM,
            shortsDownloadQualityHeightPx = 480,
            shortsDownloadQualityRemembered = true
        )
        assertEquals(settings.downloadQuality, updated.downloadQuality)
        assertEquals(480, updated.shortsDownloadQualityHeightPx)
        assertTrue(updated.shortsDownloadQualityRemembered)
    }

    @Test
    fun videoFrameRatePreference_defaultsToAutoAndSupportsUpTo144() {
        assertEquals(VideoFrameRatePreference.AUTO, AppSettings().videoFrameRatePreference)
        assertEquals(
            listOf(
                VideoFrameRatePreference.AUTO,
                VideoFrameRatePreference.STABLE_30,
                VideoFrameRatePreference.SMOOTH_60,
                VideoFrameRatePreference.SMOOTH_90,
                VideoFrameRatePreference.SMOOTH_120,
                VideoFrameRatePreference.ULTRA_144
            ),
            VideoFrameRatePreference.entries
        )
        assertEquals(VideoFrameRatePreference.SMOOTH_90, VideoFrameRatePreference.fromKey("fps_90"))
        assertEquals(VideoFrameRatePreference.SMOOTH_120, VideoFrameRatePreference.fromKey("fps_120"))
        assertEquals(VideoFrameRatePreference.ULTRA_144, VideoFrameRatePreference.fromKey("fps_144"))
        assertEquals(VideoFrameRatePreference.AUTO, VideoFrameRatePreference.fromKey("unknown"))

        assertEquals(
            30,
            DevicePerformanceProfile.resolveEffectiveMaxVideoFps(VideoFrameRatePreference.STABLE_30)
        )
        assertEquals(
            60,
            DevicePerformanceProfile.resolveEffectiveMaxVideoFps(VideoFrameRatePreference.SMOOTH_60)
        )
        assertEquals(
            90,
            DevicePerformanceProfile.resolveEffectiveMaxVideoFps(VideoFrameRatePreference.SMOOTH_90)
        )
        assertEquals(
            120,
            DevicePerformanceProfile.resolveEffectiveMaxVideoFps(VideoFrameRatePreference.SMOOTH_120)
        )
        assertEquals(
            144,
            DevicePerformanceProfile.resolveEffectiveMaxVideoFps(VideoFrameRatePreference.ULTRA_144)
        )
    }

    @Test
    fun streamSelection_respects30_60_90_120_144FpsCaps() {
        val candidates = listOf(30, 60, 90, 120, 144).map { fps ->
            StreamFormatCandidate(
                url = "https://example.com/1080p${fps}.mp4",
                heightPx = 1080,
                bitrateBps = fps * 100_000L,
                mimeType = "video/mp4",
                codecHint = "avc1.64002a",
                fps = fps
            )
        }

        DevicePerformanceProfile.setLiteModeEnabled(false)
        try {
            mapOf(
                VideoFrameRatePreference.STABLE_30 to 30,
                VideoFrameRatePreference.SMOOTH_60 to 60,
                VideoFrameRatePreference.SMOOTH_90 to 90,
                VideoFrameRatePreference.SMOOTH_120 to 120,
                VideoFrameRatePreference.ULTRA_144 to 144
            ).forEach { (pref, expectedFps) ->
                DevicePerformanceProfile.setVideoFrameRatePreference(pref)
                val picked = MediaStreamResolver.selectBestVideoCandidate(
                    candidates = candidates,
                    maxHeightPx = 1080
                )
                assertEquals("Expected $expectedFps for $pref", expectedFps, picked?.fps)
            }
        } finally {
            DevicePerformanceProfile.setVideoFrameRatePreference(VideoFrameRatePreference.AUTO)
        }
    }

    @Test
    fun crashDiagnosticsLogger_formatsAndCapsReport() {
        val shortReport = com.example.data.cache.CrashDiagnosticsLogger.formatCrashReport(
            threadName = "main",
            throwable = IllegalStateException("boom"),
            timestampMs = 0L
        )
        assertTrue(shortReport.contains("thread=main"))
        assertTrue(shortReport.contains("IllegalStateException"))
        assertTrue(shortReport.contains("boom"))

        val hugeMessage = "x".repeat(32_000)
        val cappedReport = com.example.data.cache.CrashDiagnosticsLogger.formatCrashReport(
            threadName = "worker",
            throwable = RuntimeException(hugeMessage),
            timestampMs = 0L
        )
        assertTrue(cappedReport.length <= 16 * 1024)
    }

    @Test
    fun misterLoader_hasTenSecondTimeoutAndReplayTick() {
        assertEquals(10_000L, com.example.ui.components.MISTER_LOADER_TIMEOUT_MS)
        val before = com.example.ui.components.MisterLoaderReplayController.replayTick.value
        com.example.ui.components.MisterLoaderReplayController.triggerReplay()
        assertEquals(before + 1L, com.example.ui.components.MisterLoaderReplayController.replayTick.value)
    }
}
