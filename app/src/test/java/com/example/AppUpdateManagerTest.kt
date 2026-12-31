package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.remote.AppUpdateCheckState
import com.example.data.remote.AppUpdateManager
import com.example.data.remote.AppUpdateReleaseInfo
import com.example.ui.screens.SettingsAppUpdatesAccordionCard
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppUpdateManagerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun versionComparison_handlesSemanticAndMultiDigitVersionsAccurately() {
        assertTrue(AppUpdateManager.compareVersionNames("v1.2", "1.1") > 0)
        assertTrue(AppUpdateManager.compareVersionNames("1.10", "1.2") > 0)
        assertTrue(AppUpdateManager.compareVersionNames("2.0.0", "1.9.9") > 0)
        assertEquals(0, AppUpdateManager.compareVersionNames("v1.1.0", "1.1"))
        assertTrue(AppUpdateManager.compareVersionNames("1.0", "1.1") < 0)
    }

    @Test
    fun parseLatestReleaseJson_extractsApkAssetAndArabicChangelog() {
        val sampleJson = """
            {
              "tag_name": "v1.2",
              "name": "✪Mr. Tubi v1.2",
              "draft": false,
              "body": "- تحسين سرعة التشغيل\n- ميزات جديدة في الإعدادات",
              "published_at": "2026-12-31T08:00:00Z",
              "html_url": "https://github.com/MisterAli-iq/Mister_Ali/releases/tag/v1.2",
              "assets": [
                {
                  "name": "MrTubi-v1.2.apk",
                  "size": 44040192,
                  "browser_download_url": "https://github.com/MisterAli-iq/Mister_Ali/releases/download/v1.2/MrTubi-v1.2.apk"
                }
              ]
            }
        """.trimIndent()

        val release = AppUpdateManager.parseLatestReleaseJson(sampleJson)
        assertNotNull(release)
        assertEquals("v1.2", release!!.tagName)
        assertEquals("1.2", release.versionName)
        assertEquals("MrTubi-v1.2.apk", release.apkFileName)
        assertEquals("42.0 MB", AppUpdateManager.formatApkSize(release.apkSizeBytes))
        assertTrue(release.apkDownloadUrl!!.endsWith("MrTubi-v1.2.apk"))

        val eval = AppUpdateManager.evaluateReleaseAgainstInstalled("1.1", release, 1000L)
        assertTrue(eval is AppUpdateCheckState.UpdateAvailable)

        val evalSame = AppUpdateManager.evaluateReleaseAgainstInstalled("1.2", release, 1000L)
        assertTrue(evalSame is AppUpdateCheckState.UpToDate)

        // Draft releases must be ignored
        assertNull(AppUpdateManager.parseLatestReleaseJson("""{"tag_name":"v9.9","draft":true}"""))
    }

    @Test
    fun settingsUpdatesCard_startsCollapsed_andDisplaysUpdateAvailableDetailsWhenExpanded() {
        var expanded by mutableStateOf(false)
        val fakeRelease = AppUpdateReleaseInfo(
            tagName = "v1.2",
            versionName = "1.2",
            title = "✪Mr. Tubi v1.2",
            changelog = "- تحسينات جديدة في المشغل والإعدادات",
            publishedAtIso = "2026-12-31T08:00:00Z",
            apkDownloadUrl = "https://github.com/MisterAli-iq/Mister_Ali/releases/download/v1.2/MrTubi-v1.2.apk",
            apkFileName = "MrTubi-v1.2.apk",
            apkSizeBytes = 42L * 1024L * 1024L,
            releasePageUrl = "https://github.com/MisterAli-iq/Mister_Ali/releases/tag/v1.2"
        )
        val availableState = AppUpdateCheckState.UpdateAvailable(
            currentVersion = "1.1",
            release = fakeRelease,
            checkedAtMs = System.currentTimeMillis()
        )

        composeRule.setContent {
            RahmaRiadTheme {
                val customTheme = LocalCustomTheme.current
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    SettingsAppUpdatesAccordionCard(
                        accentHex = customTheme.artistAccent,
                        customTheme = customTheme,
                        isExpanded = expanded,
                        onToggle = { expanded = !expanded },
                        initialStateOverride = availableState,
                        enableBackgroundAutoCheck = false
                    )
                }
            }
        }

        // Starts collapsed by default
        composeRule.onNodeWithTag("settings_app_updates_card").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("settings_check_updates_button").fetchSemanticsNodes().size)

        // Tap card to expand -> Check button, Update Available banner, Download button, and Auto-Check switch appear
        composeRule.onNodeWithTag("settings_app_updates_card").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_check_updates_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_update_available_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_download_update_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_auto_check_updates_switch").performScrollTo().assertIsDisplayed()
    }
}
