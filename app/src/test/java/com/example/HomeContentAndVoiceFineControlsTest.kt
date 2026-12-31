package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsManager
import com.example.model.AppSettings
import com.example.model.AudioVoiceEffect
import com.example.model.DefaultHomeContent
import com.example.ui.components.PlayerSpeedVoiceSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeContentAndVoiceFineControlsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun defaultHomeContent_defaultsToNewArabicAndPersistsSelections() {
        val defaultSettings = AppSettings()
        assertEquals(DefaultHomeContent.NEW, defaultSettings.defaultHomeContent)
        assertEquals("جديد", defaultSettings.effectiveDefaultHomeContentLabel)
        assertTrue(defaultSettings.defaultHomeContent.effectiveMainQueries().contains("جديد"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val sm = SettingsManager(context)
        sm.resetToDefaults()
        assertEquals(DefaultHomeContent.NEW, sm.settings.value.defaultHomeContent)
        assertEquals("جديد", sm.settings.value.effectiveDefaultHomeContentLabel)

        sm.updateDefaultHomeContent(DefaultHomeContent.PODCAST_CULTURE)
        val reloadedPreset = SettingsManager(context).settings.value
        assertEquals(DefaultHomeContent.PODCAST_CULTURE, reloadedPreset.defaultHomeContent)
        assertEquals("بودكاست ووثائقيات", reloadedPreset.effectiveDefaultHomeContentLabel)

        sm.updateDefaultHomeContent(DefaultHomeContent.CUSTOM, "تقنية وبرمجة")
        val reloadedCustom = SettingsManager(context).settings.value
        assertEquals(DefaultHomeContent.CUSTOM, reloadedCustom.defaultHomeContent)
        assertEquals("تقنية وبرمجة", reloadedCustom.customHomeContentQuery)
        assertEquals("مخصص: تقنية وبرمجة", reloadedCustom.effectiveDefaultHomeContentLabel)
        assertTrue(
            reloadedCustom.defaultHomeContent.effectiveMainQueries(reloadedCustom.customHomeContentQuery)
                .any { it.contains("تقنية وبرمجة") }
        )
    }

    @Test
    fun settingsScreen_homeDisplaySection_showsDefaultHomeContentButtonAndPickerDialog() {
        val savedSettingsHistory = mutableListOf<AppSettings>()
        composeRule.setContent {
            RahmaRiadTheme {
                var currentSettings by remember { mutableStateOf(AppSettings()) }
                SettingsScreen(
                    settings = currentSettings,
                    localFiles = emptyList(),
                    onSaveAllSettings = { updated ->
                        currentSettings = updated
                        savedSettingsHistory += updated
                    },
                    onBack = {}
                )
            }
        }

        // Expand Display & Appearance accordion
        composeRule.onNodeWithTag("accordion_display_categories").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Default Home Content button is shown with "جديد" selected by default
        composeRule.onNodeWithTag("settings_default_home_content_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_default_home_content_value", useUnmergedTree = true)
            .assertTextEquals("جديد")

        // Open picker dialog and pick a preset option
        composeRule.onNodeWithTag("settings_default_home_content_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("default_home_content_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("default_home_content_option_new").assertIsDisplayed()
        composeRule.onNodeWithTag("default_home_content_option_trending").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(DefaultHomeContent.TRENDING, savedSettingsHistory.last().defaultHomeContent)
        composeRule.onNodeWithTag("settings_default_home_content_value", useUnmergedTree = true)
            .assertTextEquals("الرائج")

        // Re-open dialog, select Custom, type a query, and save
        composeRule.onNodeWithTag("settings_default_home_content_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("default_home_content_option_custom").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("default_home_content_custom_input")
            .performScrollTo()
            .performTextReplacement("قرآن كريم")
        composeRule.onNodeWithTag("default_home_content_custom_save_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(DefaultHomeContent.CUSTOM, savedSettingsHistory.last().defaultHomeContent)
        assertEquals("قرآن كريم", savedSettingsHistory.last().customHomeContentQuery)
        composeRule.onNodeWithTag("settings_default_home_content_value", useUnmergedTree = true)
            .assertTextEquals("مخصص: قرآن كريم")
    }

    @Test
    fun audioVoiceEffect_fineStepHelpers_stepAccuratelyAndClampBounds() {
        assertEquals(0.05f, AudioVoiceEffect.stepToneSlider(0f, +1), 0.0001f)
        assertEquals(-0.05f, AudioVoiceEffect.stepToneSlider(0f, -1), 0.0001f)
        assertEquals(0f, AudioVoiceEffect.stepToneSlider(0.05f, -1), 0.0001f)
        assertEquals(1f, AudioVoiceEffect.stepToneSlider(1f, +1), 0.0001f)
        assertEquals(-1f, AudioVoiceEffect.stepToneSlider(-1f, -1), 0.0001f)

        assertEquals(51, AudioVoiceEffect.stepEchoPercent(50, +1))
        assertEquals(49, AudioVoiceEffect.stepEchoPercent(50, -1))
        assertEquals(100, AudioVoiceEffect.stepEchoPercent(100, +1))
        assertEquals(0, AudioVoiceEffect.stepEchoPercent(0, -1))
    }

    @Test
    fun playerSpeedVoiceSheet_minusAndPlusButtons_finelyAdjustToneAndEchoSliders() {
        var latestTone = 0f
        var latestEchoStrength = 50
        var latestEchoSpace = 50

        composeRule.setContent {
            var tone by remember { mutableFloatStateOf(0f) }
            var echoStrength by remember { mutableIntStateOf(50) }
            var echoSpace by remember { mutableIntStateOf(50) }
            PlayerSpeedVoiceSheet(
                customTheme = LocalCustomTheme.current,
                playbackSpeed = 1.0f,
                voiceEffect = AudioVoiceEffect.NORMAL,
                voiceToneSlider = tone,
                echoStrengthPercent = echoStrength,
                echoSpacePercent = echoSpace,
                onDismiss = {},
                onSetPlaybackSpeed = {},
                onSelectVoiceEffect = {},
                onUpdateVoiceToneSlider = {
                    tone = it
                    latestTone = it
                },
                onResetVoiceToneSlider = {
                    tone = 0f
                    latestTone = 0f
                },
                onUpdateEchoSettings = { str, spc ->
                    echoStrength = str
                    echoSpace = spc
                    latestEchoStrength = str
                    latestEchoSpace = spc
                },
                onResetEchoSettings = {
                    echoStrength = 50
                    echoSpace = 50
                }
            )
        }

        // Open Tone slider panel via long-press and test (+) and (-) fine buttons
        composeRule.onNodeWithTag("voice_effect_option_TONE").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_tone_plus_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("voice_tone_plus_button").performClick()
        assertEquals(0.10f, latestTone, 0.001f)

        composeRule.onNodeWithTag("voice_tone_minus_button").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(0.05f, latestTone, 0.001f)

        composeRule.onNodeWithTag("voice_tone_minus_button").performClick()
        composeRule.onNodeWithTag("voice_tone_minus_button").performClick()
        assertEquals(-0.05f, latestTone, 0.001f)

        // Open Echo controls panel via long-press and test (+) and (-) fine buttons on BOTH sliders
        composeRule.onNodeWithTag("voice_effect_option_ECHO").performScrollTo().performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("echo_strength_plus_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("echo_strength_plus_button").performClick()
        assertEquals(52, latestEchoStrength)

        composeRule.onNodeWithTag("echo_strength_minus_button").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(51, latestEchoStrength)

        composeRule.onNodeWithTag("echo_space_plus_button").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(51, latestEchoSpace)

        composeRule.onNodeWithTag("echo_space_minus_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("echo_space_minus_button").performClick()
        assertEquals(49, latestEchoSpace)
    }
}
