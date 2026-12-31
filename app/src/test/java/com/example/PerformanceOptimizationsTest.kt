package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsManager
import com.example.data.cache.DevicePerformanceProfile
import com.example.data.remote.MediaStreamResolver
import com.example.data.remote.StreamFormatCandidate
import com.example.model.AppSettings
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.MiniPlayer
import com.example.ui.components.resolvePreferredVideoSurfaceType
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.viewmodel.PlaybackProgressUiState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PerformanceOptimizationsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        DevicePerformanceProfile.resetForTest()
        MediaStreamResolver.testHardwareVideoDecoderMimesOverride = null
    }

    @Test
    fun devicePerformanceProfile_scalesBuffersAndLiteModeAcrossTiers() {
        DevicePerformanceProfile.resetForTest()

        // HIGH_END without Lite Mode
        DevicePerformanceProfile.overrideTierForTest(DevicePerformanceProfile.PerformanceTier.HIGH_END)
        DevicePerformanceProfile.setLiteModeEnabled(false)
        assertEquals(48 * 1024 * 1024, DevicePerformanceProfile.mainPlayerTargetRamBytes())
        assertEquals(24 * 1024 * 1024, DevicePerformanceProfile.shortsTargetRamBytes())
        assertEquals(0.18, DevicePerformanceProfile.coilMemoryCachePercent(), 0.0001)
        assertEquals(64, DevicePerformanceProfile.okHttpMaxRequests())
        assertEquals(90_000L, DevicePerformanceProfile.rollingCacheMaxAheadMs())
        assertTrue(DevicePerformanceProfile.shouldPreloadFeedThumbnails())
        assertTrue(DevicePerformanceProfile.shouldRenderLiveMiniPlayerVideo(liteModeSetting = false))

        // MID_RANGE without Lite Mode
        DevicePerformanceProfile.overrideTierForTest(DevicePerformanceProfile.PerformanceTier.MID_RANGE)
        assertEquals(28 * 1024 * 1024, DevicePerformanceProfile.mainPlayerTargetRamBytes())
        assertEquals(16 * 1024 * 1024, DevicePerformanceProfile.shortsTargetRamBytes())
        assertEquals(0.14, DevicePerformanceProfile.coilMemoryCachePercent(), 0.0001)
        assertEquals(40, DevicePerformanceProfile.okHttpMaxRequests())
        assertEquals(60_000L, DevicePerformanceProfile.rollingCacheMaxAheadMs())

        // LOW_END tier
        DevicePerformanceProfile.overrideTierForTest(DevicePerformanceProfile.PerformanceTier.LOW_END)
        assertEquals(16 * 1024 * 1024, DevicePerformanceProfile.mainPlayerTargetRamBytes())
        assertEquals(10 * 1024 * 1024, DevicePerformanceProfile.shortsTargetRamBytes())
        assertEquals(0.10, DevicePerformanceProfile.coilMemoryCachePercent(), 0.0001)
        assertEquals(24, DevicePerformanceProfile.okHttpMaxRequests())
        assertEquals(35_000L, DevicePerformanceProfile.rollingCacheMaxAheadMs())
        assertFalse(DevicePerformanceProfile.shouldPreloadFeedThumbnails())

        // Lite Mode enabled on HIGH_END forces LOW_END budgets & disables live MiniPlayer video
        DevicePerformanceProfile.overrideTierForTest(DevicePerformanceProfile.PerformanceTier.HIGH_END)
        DevicePerformanceProfile.setLiteModeEnabled(true)
        assertEquals(16 * 1024 * 1024, DevicePerformanceProfile.mainPlayerTargetRamBytes())
        assertEquals(35_000L, DevicePerformanceProfile.rollingCacheMaxAheadMs())
        assertFalse(DevicePerformanceProfile.shouldPreloadFeedThumbnails())
        assertFalse(DevicePerformanceProfile.shouldRenderLiveMiniPlayerVideo(liteModeSetting = true))
        assertFalse(DevicePerformanceProfile.shouldRenderLiveMiniPlayerVideo(liteModeSetting = false))
    }

    @Test
    fun mediaStreamResolver_prefersHardwareDecodersOverSoftwareHeavyCodecs() {
        // Simulate a mid/low-end phone that only has hardware H.264 (video/avc), no HW VP9/AV1
        MediaStreamResolver.testHardwareVideoDecoderMimesOverride = setOf("video/avc")

        val av1Candidate = StreamFormatCandidate(
            url = "https://example.com/video_1080_av1.mp4",
            heightPx = 1080,
            bitrateBps = 2_400_000L,
            mimeType = "video/mp4",
            codecHint = "av01.0.08M.08"
        )
        val vp9Candidate = StreamFormatCandidate(
            url = "https://example.com/video_1080_vp9.webm",
            heightPx = 1080,
            bitrateBps = 2_600_000L,
            mimeType = "video/webm",
            codecHint = "vp09.00.41.08"
        )
        val h264Candidate = StreamFormatCandidate(
            url = "https://example.com/video_720_h264.mp4",
            heightPx = 720,
            bitrateBps = 1_800_000L,
            mimeType = "video/mp4",
            codecHint = "avc1.64001f"
        )

        val picked = MediaStreamResolver.selectBestVideoCandidate(
            candidates = listOf(av1Candidate, vp9Candidate, h264Candidate),
            maxHeightPx = 1080,
            startFromLowest = false
        )
        assertNotNull(picked)
        assertEquals("Hardware H.264 must beat CPU software AV1/VP9", h264Candidate.url, picked?.url)

        // When hardware VP9 IS available on the device, 1080p VP9 beats 720p H.264 for a 1080p target
        MediaStreamResolver.testHardwareVideoDecoderMimesOverride = setOf("video/avc", "video/x-vnd.on2.vp9")
        val pickedWithHwVp9 = MediaStreamResolver.selectBestVideoCandidate(
            candidates = listOf(av1Candidate, vp9Candidate, h264Candidate),
            maxHeightPx = 1080,
            startFromLowest = false
        )
        assertEquals(vp9Candidate.url, pickedWithHwVp9?.url)
    }

    @Test
    fun nativeMediaPlayerView_usesSurfaceViewOnRealDevices_andTextureViewOnEmulatorOrOverride() {
        assertEquals(
            SURFACE_TYPE_SURFACE_VIEW,
            resolvePreferredVideoSurfaceType(preferTextureView = false, runningOnEmulator = false)
        )
        assertEquals(
            SURFACE_TYPE_TEXTURE_VIEW,
            resolvePreferredVideoSurfaceType(preferTextureView = true, runningOnEmulator = false)
        )
        assertEquals(
            SURFACE_TYPE_TEXTURE_VIEW,
            resolvePreferredVideoSurfaceType(preferTextureView = false, runningOnEmulator = true)
        )
    }

    @Test
    fun settingsManager_autoEnablesLiteModeOnLowEnd_andPersistsManualToggle() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("rahma_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        // Fresh install on LOW_END -> Lite Mode auto-enabled
        DevicePerformanceProfile.resetForTest()
        DevicePerformanceProfile.overrideTierForTest(DevicePerformanceProfile.PerformanceTier.LOW_END)
        val manager = SettingsManager(context)
        assertTrue(manager.settings.value.litePerformanceMode)
        assertTrue(DevicePerformanceProfile.isLiteModeActive)

        // User explicitly turns Lite Mode OFF -> persisted across reloads
        val updated = manager.settings.value.copy(litePerformanceMode = false)
        manager.applyAllSettings(updated)
        val reloadedManager = SettingsManager(context)
        assertFalse(reloadedManager.settings.value.litePerformanceMode)
        assertFalse(DevicePerformanceProfile.isLiteModeActive)

        // Fresh install on HIGH_END -> Lite Mode defaults to OFF
        context.getSharedPreferences("rahma_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        DevicePerformanceProfile.resetForTest()
        DevicePerformanceProfile.overrideTierForTest(DevicePerformanceProfile.PerformanceTier.HIGH_END)
        val highEndManager = SettingsManager(context)
        assertFalse(highEndManager.settings.value.litePerformanceMode)
        assertFalse(DevicePerformanceProfile.isLiteModeActive)
    }

    @Test
    fun settingsScreen_togglesLitePerformanceModeSwitch() {
        var currentSettings by mutableStateOf(AppSettings(litePerformanceMode = false))

        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = currentSettings,
                    localFiles = emptyList(),
                    onSaveAllSettings = { currentSettings = it },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_lite_performance_card")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("toggle_lite_performance_mode_switch")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertTrue("Lite Performance Mode should be enabled after toggling switch", currentSettings.litePerformanceMode)
    }

    @Test
    fun miniPlayer_isolatedProgressFlow_updatesCleanly() {
        val progressFlow = MutableStateFlow(
            PlaybackProgressUiState(
                currentPositionSeconds = 12,
                durationSeconds = 120,
                bufferedFraction = 0.4f
            )
        )
        val testSong = Song(
            id = "perf_test_song",
            title = "Perf Test",
            arabicTitle = "اختبار الأداء السلس",
            category = SongCategory.FEATURED,
            durationSeconds = 120,
            durationFormatted = "2:00"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                MiniPlayer(
                    song = testSong,
                    isPlaying = true,
                    currentPositionSeconds = 0,
                    durationSeconds = 0,
                    onExpand = {},
                    onTogglePlayPause = {},
                    onClose = {},
                    showLiveVideoSurface = false,
                    playbackProgressFlow = progressFlow
                )
            }
        }

        composeRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()

        // Emit progress ticks through the isolated flow
        progressFlow.value = PlaybackProgressUiState(
            currentPositionSeconds = 45,
            durationSeconds = 120,
            bufferedFraction = 0.75f
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()
    }
}
