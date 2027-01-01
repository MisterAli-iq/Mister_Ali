package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.DownloadEngineManager
import com.example.data.SettingsManager
import com.example.model.AudioVoiceEffect
import com.example.ui.components.PlayerSpeedVoiceSheet
import com.example.ui.theme.LocalCustomTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DownloadResumeAndVoiceControlsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun resumableChunkRanges_startsFromExactOffset_andCapsChunkSizeToAvoidTailStall() {
        val totalBytes = 15_000_000L
        val pausedOffset = 6_432_100L

        val ranges = DownloadEngineManager.computeResumableChunkRanges(
            startOffset = pausedOffset,
            totalBytes = totalBytes
        )

        assertTrue("Expected non-empty remaining ranges", ranges.isNotEmpty())
        assertEquals("Must resume from exact stopped byte offset", pausedOffset, ranges.first().first)
        assertEquals("Must end at exact last byte", totalBytes - 1L, ranges.last().last)

        // Verify strictly contiguous, non-overlapping, and each chunk <= 2 MB (no huge tail stragglers)
        for (i in ranges.indices) {
            val len = ranges[i].last - ranges[i].first + 1L
            assertTrue("Chunk size should be bounded <= 2 MB", len in 1L..(2 * 1024 * 1024L))
            if (i > 0) {
                assertEquals(ranges[i - 1].last + 1L, ranges[i].first)
            }
        }

        // Already downloaded completely -> empty list (0 bytes re-downloaded)
        assertTrue(
            DownloadEngineManager.computeResumableChunkRanges(
                startOffset = totalBytes,
                totalBytes = totalBytes
            ).isEmpty()
        )
    }

    @Test
    fun partialArtifacts_arePreservedUntilExplicitRestartOrRenewLink() {
        assertFalse(DownloadEngineManager.shouldClearPartialProgress(restartFromBeginning = false, forceRenewLink = false))
        assertTrue(DownloadEngineManager.shouldClearPartialProgress(restartFromBeginning = true, forceRenewLink = false))
        assertTrue(DownloadEngineManager.shouldClearPartialProgress(restartFromBeginning = false, forceRenewLink = true))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val baseFile = File(context.cacheDir, "resume_verify_video.mp4")
        val videoPart = File("${baseFile.absolutePath}.part")
        val audioPart = File("${baseFile.absolutePath}.audio.part")
        try {
            videoPart.writeBytes(ByteArray(4096) { 1 })
            audioPart.writeBytes(ByteArray(1024) { 2 })
            DownloadEngineManager.writePartCheckpointMeta(
                baseFile.absolutePath,
                DownloadEngineManager.PartCheckpointMeta(
                    videoTotalBytes = 10_000L,
                    audioTotalBytes = 2_000L,
                    hlsVideoCompletedSegs = 4,
                    hlsAudioCompletedSegs = 2
                )
            )

            assertEquals(5120L, DownloadEngineManager.measureExistingPartialBytes(baseFile.absolutePath))
            val reloadedMeta = DownloadEngineManager.readPartCheckpointMeta(baseFile.absolutePath)
            assertEquals(10_000L, reloadedMeta.videoTotalBytes)
            assertEquals(2_000L, reloadedMeta.audioTotalBytes)
            assertEquals(4, reloadedMeta.hlsVideoCompletedSegs)
            assertEquals(2, reloadedMeta.hlsAudioCompletedSegs)

            // Smooth speed EMA check
            val firstSpeed = DownloadEngineManager.computeSmoothedSpeedBps(0L, 2_000_000L)
            assertEquals(2_000_000L, firstSpeed)
            val smoothedNext = DownloadEngineManager.computeSmoothedSpeedBps(firstSpeed, 1_000_000L)
            assertTrue(smoothedNext in 1_600_000L..1_700_000L)

            // Clear only on explicit restart / renew
            DownloadEngineManager.clearAllPartialArtifactsForPath(baseFile.absolutePath)
            assertEquals(0L, DownloadEngineManager.measureExistingPartialBytes(baseFile.absolutePath))
            assertFalse(videoPart.exists())
            assertFalse(audioPart.exists())
        } finally {
            DownloadEngineManager.clearAllPartialArtifactsForPath(baseFile.absolutePath)
        }
    }

    @Test
    fun googleVideoRangeHelpers_andPartialCompatibilityCheck_preventCorruptionAnd403s() {
        val gvUrl = "https://rr3---sn-ab5l6nzy.googlevideo.com/videoplayback?expire=1999999999&clen=18452310&itag=137"
        assertTrue(DownloadEngineManager.isGoogleVideoMediaUrl(gvUrl))
        assertFalse(DownloadEngineManager.isGoogleVideoMediaUrl("https://invidious.example.com/latest_version?id=abc"))
        assertEquals(18452310L, DownloadEngineManager.extractClenFromUrl(gvUrl))
        assertEquals(null, DownloadEngineManager.extractClenFromUrl("https://example.com/video.mp4"))

        val ranged1 = DownloadEngineManager.buildGoogleVideoRangeUrl(gvUrl, 0L, 1_048_575L)
        assertTrue(ranged1.endsWith("&range=0-1048575"))
        // Replacing an existing range= param must not duplicate range=
        val ranged2 = DownloadEngineManager.buildGoogleVideoRangeUrl(ranged1, 1_048_576L, 2_097_151L)
        assertTrue(ranged2.endsWith("&range=1048576-2097151"))
        assertEquals(1, Regex("range=").findAll(ranged2).count())

        // Same stream size -> compatible for exact-byte resume
        assertFalse(
            DownloadEngineManager.isPartialFileIncompatibleWithNewStream(
                existingPartialBytes = 5_000_000L,
                probedNewTotalBytes = 18_452_310L,
                savedCheckpointTotalBytes = 18_452_310L
            )
        )
        // Different stream size after fallback/new itag -> incompatible (must reset instead of appending & corrupting)
        assertTrue(
            DownloadEngineManager.isPartialFileIncompatibleWithNewStream(
                existingPartialBytes = 5_000_000L,
                probedNewTotalBytes = 14_100_000L,
                savedCheckpointTotalBytes = 18_452_310L
            )
        )
        // Partial larger than new stream -> incompatible
        assertTrue(
            DownloadEngineManager.isPartialFileIncompatibleWithNewStream(
                existingPartialBytes = 9_000_000L,
                probedNewTotalBytes = 7_500_000L,
                savedCheckpointTotalBytes = -1L
            )
        )
    }

    @Test
    fun tonePitchAndSpeedMath_isSmoothContinuousAndMonotonic() {
        val (centerPitch, centerSpeed) = AudioVoiceEffect.computeTonePitchAndSpeed(0f)
        assertEquals(1.0f, centerPitch, 0.001f)
        assertEquals(1.0f, centerSpeed, 0.001f)
        assertEquals(AudioVoiceEffect.NORMAL, AudioVoiceEffect.toneEffectForSlider(0f))

        // Dragging right -> higher pitch AND faster speed smoothly
        val (r1Pitch, r1Speed) = AudioVoiceEffect.computeTonePitchAndSpeed(0.35f)
        val (r2Pitch, r2Speed) = AudioVoiceEffect.computeTonePitchAndSpeed(0.85f)
        assertTrue(r1Pitch > centerPitch && r2Pitch > r1Pitch)
        assertTrue(r1Speed > centerSpeed && r2Speed > r1Speed)
        assertEquals(AudioVoiceEffect.HIGH_PITCH, AudioVoiceEffect.toneEffectForSlider(0.35f))

        // Dragging left -> deeper pitch AND slower speed smoothly
        val (l1Pitch, l1Speed) = AudioVoiceEffect.computeTonePitchAndSpeed(-0.35f)
        val (l2Pitch, l2Speed) = AudioVoiceEffect.computeTonePitchAndSpeed(-0.85f)
        assertTrue(l1Pitch < centerPitch && l2Pitch < l1Pitch)
        assertTrue(l1Speed < centerSpeed && l2Speed < l1Speed)
        assertEquals(AudioVoiceEffect.DEEP_PITCH, AudioVoiceEffect.toneEffectForSlider(-0.35f))
    }

    @Test
    fun echoDspParams_andSettingsPersistence_workCorrectly() {
        val lowEcho = AudioVoiceEffect.computeEchoDspParams(strengthPercent = 20, spacePercent = 15)
        val highEcho = AudioVoiceEffect.computeEchoDspParams(strengthPercent = 90, spacePercent = 85)
        assertTrue(highEcho.sendLevel > lowEcho.sendLevel)
        assertTrue(highEcho.reverbLevelMb > lowEcho.reverbLevelMb)
        assertTrue(highEcho.decayTimeMs > lowEcho.decayTimeMs)
        assertTrue(highEcho.presetTier > lowEcho.presetTier)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val sm = SettingsManager(context)
        sm.updateVoiceToneSlider(0.64f)
        sm.updateEchoSettings(strengthPercent = 82, spacePercent = 90)

        val reloaded = SettingsManager(context).settings.value
        assertEquals(0.64f, reloaded.voiceToneSlider, 0.001f)
        assertEquals(82, reloaded.echoStrengthPercent)
        assertEquals(90, reloaded.echoSpacePercent)

        sm.resetVoiceToneSlider()
        sm.resetEchoSettings()
        val afterReset = SettingsManager(context).settings.value
        assertEquals(0f, afterReset.voiceToneSlider, 0.001f)
        assertEquals(AudioVoiceEffect.NORMAL, afterReset.defaultVoiceEffect)
        assertEquals(1.0f, afterReset.defaultPlaybackSpeed, 0.001f)
        assertEquals(AudioVoiceEffect.DEFAULT_ECHO_STRENGTH, afterReset.echoStrengthPercent)
        assertEquals(AudioVoiceEffect.DEFAULT_ECHO_SPACE, afterReset.echoSpacePercent)
    }

    @Test
    fun speedVoiceSheet_mergesToneButton_andRevealsSlidersOnLongPressWithResetButtons() {
        var toneResetCalls = 0
        var echoResetCalls = 0
        var selectedVoice: AudioVoiceEffect? = null

        composeRule.setContent {
            PlayerSpeedVoiceSheet(
                customTheme = LocalCustomTheme.current,
                playbackSpeed = 1.0f,
                voiceEffect = AudioVoiceEffect.NORMAL,
                voiceToneSlider = 0.0f,
                echoStrengthPercent = 60,
                echoSpacePercent = 70,
                onDismiss = {},
                onSetPlaybackSpeed = {},
                onSelectVoiceEffect = { selectedVoice = it },
                onUpdateVoiceToneSlider = {},
                onResetVoiceToneSlider = { toneResetCalls++ },
                onUpdateEchoSettings = { _, _ -> },
                onResetEchoSettings = { echoResetCalls++ }
            )
        }

        // Deep & High Pitch merged into ONE button; old separate buttons no longer exist
        composeRule.onNodeWithTag("voice_effect_option_NORMAL").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_effect_option_TONE").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_effect_option_ECHO").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_effect_option_HIGH_PITCH").assertDoesNotExist()
        composeRule.onNodeWithTag("voice_effect_option_DEEP_PITCH").assertDoesNotExist()

        // Panels hidden before long-press
        composeRule.onNodeWithTag("voice_tone_slider_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("echo_controls_panel").assertDoesNotExist()

        // Long-press merged Tone button -> shows center-zero slider & Reset button
        composeRule.onNodeWithTag("voice_effect_option_TONE").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_tone_slider_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_tone_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_tone_reset_button").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, toneResetCalls)

        // Long-press Echo button -> shows Echo Strength slider, Space Dimensions slider & Reset button
        composeRule.onNodeWithTag("voice_effect_option_ECHO").performScrollTo().performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("echo_controls_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("echo_strength_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("echo_space_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("echo_reset_button").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, echoResetCalls)

        // Short-click Echo still selects ECHO immediately
        composeRule.onNodeWithTag("voice_effect_option_ECHO").performScrollTo().performClick()
        assertEquals(AudioVoiceEffect.ECHO, selectedVoice)
    }
}
