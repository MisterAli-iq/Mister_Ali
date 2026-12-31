package com.example

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.addons.AddonManager
import com.example.addons.AddonState
import com.example.addons.AppAddonId
import com.example.addons.MediaSourceOrigin
import com.example.addons.MediaTargetItem
import com.example.addons.VaultOpenMethod
import com.example.data.local.LocalFileEntity
import com.example.model.AppSettings
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.ui.addons.AddonsStoreScreen
import com.example.ui.addons.PrivateVaultDialog
import com.example.ui.addons.ProMontageStudioScreen
import com.example.ui.components.LocalMediaHub
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AddonsAndMediaToolsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun addonManager_installToggleUninstall_persistsAcrossInstances_includingProMontage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AddonManager(context)
        AppAddonId.entries.forEach { manager.uninstallAddon(it) }

        assertFalse(manager.isAddonActive(AppAddonId.PRO_MONTAGE_STUDIO))

        // Install Pro Montage Studio -> installed & enabled by default
        manager.installAddon(AppAddonId.PRO_MONTAGE_STUDIO)
        assertTrue(manager.isAddonActive(AppAddonId.PRO_MONTAGE_STUDIO))

        // Toggle OFF -> still installed, not active
        manager.setAddonEnabled(AppAddonId.PRO_MONTAGE_STUDIO, false)
        assertFalse(manager.isAddonActive(AppAddonId.PRO_MONTAGE_STUDIO))
        val stateAfterOff = manager.addonStates.value[AppAddonId.PRO_MONTAGE_STUDIO]!!
        assertTrue(stateAfterOff.isInstalled)
        assertFalse(stateAfterOff.isEnabled)

        // Toggle ON -> active again & persists across fresh manager instance
        manager.setAddonEnabled(AppAddonId.PRO_MONTAGE_STUDIO, true)
        val reloadedManager = AddonManager(context)
        assertTrue(reloadedManager.isAddonActive(AppAddonId.PRO_MONTAGE_STUDIO))

        // Uninstall -> completely removed
        reloadedManager.uninstallAddon(AppAddonId.PRO_MONTAGE_STUDIO)
        assertFalse(reloadedManager.isAddonActive(AppAddonId.PRO_MONTAGE_STUDIO))
        assertFalse(reloadedManager.addonStates.value[AppAddonId.PRO_MONTAGE_STUDIO]!!.isInstalled)
    }

    @Test
    fun addonManager_privateVault_saltedPinAndHideRestoreDeleteCycle() {
        runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AddonManager(context)

        // Salted SHA-256 PIN verification
        assertTrue(manager.setVaultPin("2580"))
        assertTrue(manager.hasVaultPin())
        assertTrue(manager.verifyVaultPin("2580"))
        assertFalse(manager.verifyVaultPin("0000"))

        // Create temporary sample video file
        val tempVideo = File(context.cacheDir, "vault_sample_test.mp4").apply {
            writeBytes(ByteArray(2048) { (it % 127).toByte() })
        }
        val target = MediaTargetItem(
            id = "dl_vault_1",
            title = "فيديو خاص للتجربة",
            channelName = "قناة تجريبية",
            localFilePath = tempVideo.absolutePath,
            uriString = "",
            mediaType = "VIDEO",
            durationFormatted = "2:15",
            durationMs = 135_000L,
            fileSizeBytes = tempVideo.length(),
            fileSizeFormatted = "2 KB",
            folderName = "Video",
            thumbnailUrl = "",
            thumbnailPath = "",
            youtubeVideoId = "",
            dateModifiedMs = System.currentTimeMillis(),
            sourceOrigin = MediaSourceOrigin.DOWNLOADS
        )

        // Hide into .nomedia private vault
        val hiddenRes = manager.hideMediaIntoVault(target)
        assertTrue("Expected hiding media into vault to succeed", hiddenRes.isSuccess)
        val hiddenItem = hiddenRes.getOrThrow()
        assertTrue(File(hiddenItem.vaultFilePath).exists())
        assertTrue(File(File(hiddenItem.vaultFilePath).parentFile, ".nomedia").exists())
        assertTrue(manager.vaultItems.value.any { it.id == hiddenItem.id })

        // Restore back from vault
        val restoredRes = manager.restoreFromVault(hiddenItem)
        assertTrue("Expected restoring media from vault to succeed", restoredRes.isSuccess)
        val restoredFile = restoredRes.getOrThrow()
        assertTrue(restoredFile.exists())
        assertFalse(manager.vaultItems.value.any { it.id == hiddenItem.id })

        // Hide again and permanently delete
        val target2 = target.copy(localFilePath = restoredFile.absolutePath)
        val hiddenItem2 = manager.hideMediaIntoVault(target2).getOrThrow()
        manager.deleteFromVault(hiddenItem2)
        assertFalse(File(hiddenItem2.vaultFilePath).exists())
        assertFalse(manager.vaultItems.value.any { it.id == hiddenItem2.id })
        }
    }

    @Test
    fun settingsScreen_displaysHeroBannerAndAddonsShowcaseCard_andHidesStandaloneEqualizerButton() {
        var openedAddonsStore = false
        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    localFiles = emptyList(),
                    activeAddonsCount = 2,
                    installedAddonsCount = 3,
                    totalAddonsCount = AppAddonId.entries.size,
                    onOpenAddonsStore = { openedAddonsStore = true },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_hero_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_equalizer_button").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_open_addons_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertTrue("Clicking Add-ons card in Settings must open Add-ons store", openedAddonsStore)
    }

    @Test
    fun addonsStoreScreen_allowsInstallingTogglingLaunchingAndUninstallingProMontageAndEqualizer() {
        val statesHolder = mutableStateOf(
            AppAddonId.entries.associateWith { id ->
                AddonState(
                    id = id,
                    isInstalled = id == AppAddonId.PRO_MONTAGE_STUDIO || id == AppAddonId.AUDIO_EQUALIZER,
                    isEnabled = id == AppAddonId.PRO_MONTAGE_STUDIO || id == AppAddonId.AUDIO_EQUALIZER
                )
            }
        )
        var lastToggled: Pair<AppAddonId, Boolean>? = null
        var lastUninstalled: AppAddonId? = null
        var lastLaunched: AppAddonId? = null

        composeRule.setContent {
            RahmaRiadTheme {
                AddonsStoreScreen(
                    addonStates = statesHolder.value,
                    vaultItemsCount = 1,
                    onInstallAddon = { id ->
                        statesHolder.value = statesHolder.value.toMutableMap().apply {
                            put(id, AddonState(id, isInstalled = true, isEnabled = true))
                        }
                    },
                    onToggleAddon = { id, enabled ->
                        lastToggled = id to enabled
                        statesHolder.value = statesHolder.value.toMutableMap().apply {
                            put(id, AddonState(id, isInstalled = true, isEnabled = enabled))
                        }
                    },
                    onUninstallAddon = { id ->
                        lastUninstalled = id
                        statesHolder.value = statesHolder.value.toMutableMap().apply {
                            put(id, AddonState(id, isInstalled = false, isEnabled = false))
                        }
                    },
                    onLaunchAddon = { lastLaunched = it },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("addons_store_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("addons_store_view_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("addons_store_settings_button").assertIsDisplayed()
        // Category chips and hero banner are removed for simple store UI
        composeRule.onNodeWithTag("addons_hero_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("addons_category_all").assertDoesNotExist()

        // All add-ons must start COLLAPSED in List view
        composeRule.onNodeWithTag("addon_expanded_body_audio_equalizer").assertDoesNotExist()
        composeRule.onNodeWithTag("addon_expanded_body_pro_montage_studio").assertDoesNotExist()

        // Toggle Grid view -> still all collapsed by default
        composeRule.onNodeWithTag("addons_store_view_toggle_button").performClick()
        composeRule.onNodeWithTag("addons_store_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("addon_expanded_body_audio_equalizer").assertDoesNotExist()
        composeRule.onNodeWithTag("addon_expanded_body_pro_montage_studio").assertDoesNotExist()

        // Switch back to List view
        composeRule.onNodeWithTag("addons_store_view_toggle_button").performClick()
        composeRule.onNodeWithTag("addons_store_list").assertIsDisplayed()

        // Open Settings -> "إضافة اختصار" -> lists all add-ons with "إضافته إلى الشاشة الرئيسية"
        composeRule.onNodeWithTag("addons_store_settings_button").performClick()
        composeRule.onNodeWithTag("addons_store_settings_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("addons_settings_add_shortcut_button").performClick()
        composeRule.onNodeWithTag("addons_shortcuts_list_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("addon_pin_shortcut_pro_montage_studio").assertIsDisplayed()
        composeRule.onNodeWithTag("addon_pin_shortcut_audio_equalizer").assertIsDisplayed()
        composeRule.onNodeWithTag("addons_settings_close_button").performClick()

        // Tap Audio Equalizer header to expand it and launch
        composeRule.onNodeWithTag("addons_store_list")
            .performScrollToNode(hasTestTag("addon_card_audio_equalizer"))
        composeRule.onNodeWithTag("addon_card_header_audio_equalizer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("addons_store_list")
            .performScrollToNode(hasTestTag("addon_open_audio_equalizer"))
        composeRule.onNodeWithTag("addon_open_audio_equalizer").performClick()
        assertEquals(AppAddonId.AUDIO_EQUALIZER, lastLaunched)

        // Tap Pro Montage Studio header to expand it, launch, toggle OFF, and uninstall
        composeRule.onNodeWithTag("addons_store_list")
            .performScrollToNode(hasTestTag("addon_card_pro_montage_studio"))
        composeRule.onNodeWithTag("addon_card_header_pro_montage_studio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("addons_store_list")
            .performScrollToNode(hasTestTag("addon_open_pro_montage_studio"))
        composeRule.onNodeWithTag("addon_open_pro_montage_studio").performClick()
        assertEquals(AppAddonId.PRO_MONTAGE_STUDIO, lastLaunched)

        composeRule.onNodeWithTag("addons_store_list")
            .performScrollToNode(hasTestTag("addon_toggle_pro_montage_studio"))
        composeRule.onNodeWithTag("addon_toggle_pro_montage_studio").performClick()
        assertEquals(AppAddonId.PRO_MONTAGE_STUDIO to false, lastToggled)

        composeRule.onNodeWithTag("addons_store_list")
            .performScrollToNode(hasTestTag("addon_uninstall_pro_montage_studio"))
        composeRule.onNodeWithTag("addon_uninstall_pro_montage_studio").performClick()
        assertEquals(AppAddonId.PRO_MONTAGE_STUDIO, lastUninstalled)
    }

    @Test
    fun downloadsScreen_keepsSmartFileToolsBuiltIn_andGatesOptionalAddons() {
        val sampleDownload = DownloadedMedia(
            id = "dl_tool_test",
            songId = "song_1",
            title = "فيديو اختبار الإضافات",
            channelName = "قناة الاختبار",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "15.2 MB",
            downloadedAt = 1_700_000_000_000L,
            durationFormatted = "3:40",
            localFilePath = "/tmp/sample.mp4",
            status = DownloadStatus.COMPLETED,
            progressPercent = 100
        )
        val activeAddonsState = mutableStateOf(
            setOf(
                AppAddonId.AUDIO_STUDIO,
                AppAddonId.VIDEO_EDITOR,
                AppAddonId.PRO_MONTAGE_STUDIO,
                AppAddonId.PRIVATE_VAULT
            )
        )
        var montageOpenedFor: String? = null

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = listOf(sampleDownload),
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onGoToHome = {},
                    activeAddons = activeAddonsState.value,
                    vaultItemsCount = 2,
                    onOpenProMontage = { montageOpenedFor = it.id }
                )
            }
        }

        // Private Vault button is visible when PRIVATE_VAULT is active
        composeRule.onNodeWithTag("downloads_open_vault_button").assertIsDisplayed()

        // Open card options menu -> unified Edit & Design Video + Convert to MP3 + Smart File Tools + Vault appear
        composeRule.onNodeWithTag("download_options_dl_tool_test").performClick()
        composeRule.onNodeWithTag("download_video_editor_dl_tool_test").assertIsDisplayed()
        composeRule.onNodeWithTag("download_audio_studio_dl_tool_test").assertIsDisplayed()
        composeRule.onNodeWithTag("download_info_dl_tool_test").assertIsDisplayed()
        composeRule.onNodeWithTag("download_share_dl_tool_test").assertIsDisplayed()
        composeRule.onNodeWithTag("download_move_dl_tool_test").assertIsDisplayed()
        composeRule.onNodeWithTag("download_hide_vault_dl_tool_test").assertIsDisplayed()

        // Click "تعديل وتصميم الفيديو" option -> opens unified Pro Montage Studio callback
        composeRule.onNodeWithTag("download_video_editor_dl_tool_test").performClick()
        assertEquals("dl_tool_test", montageOpenedFor)

        // Now disable all add-ons -> Private Vault hides, while unified Edit/MP3 + built-in Smart File Tools remain!
        activeAddonsState.value = emptySet()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("downloads_open_vault_button").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("download_options_dl_tool_test").performClick()
        assertEquals(0, composeRule.onAllNodesWithTag("download_hide_vault_dl_tool_test").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("download_video_editor_dl_tool_test").assertIsDisplayed()
        composeRule.onNodeWithTag("download_audio_studio_dl_tool_test").assertIsDisplayed()
        composeRule.onNodeWithTag("download_info_dl_tool_test").assertIsDisplayed()
        composeRule.onNodeWithTag("download_share_dl_tool_test").assertIsDisplayed()
        composeRule.onNodeWithTag("download_move_dl_tool_test").assertIsDisplayed()
    }

    @Test
    fun localMediaHub_keepsSmartFileToolsBuiltIn_andShowsAddonToolsWhenActive() {
        val sampleLocal = LocalFileEntity(
            id = "loc_tool_1",
            uriString = "file:///tmp/local_clip.mp4",
            displayName = "مقطع محلي للتجربة.mp4",
            mimeType = "video/mp4",
            mediaType = "VIDEO",
            durationMs = 95_000L,
            durationFormatted = "1:35",
            sizeBytes = 8_500_000L,
            sizeFormatted = "8.5 MB",
            folderName = "Downloads",
            folderPath = "/tmp/local_clip.mp4"
        )
        var audioStudioOpenedFor: String? = null
        val activeAddonsState = mutableStateOf(
            setOf(
                AppAddonId.AUDIO_STUDIO,
                AppAddonId.PRO_MONTAGE_STUDIO,
                AppAddonId.PRIVATE_VAULT
            )
        )

        composeRule.setContent {
            RahmaRiadTheme {
                LocalMediaHub(
                    localFiles = listOf(sampleLocal),
                    customTheme = LocalCustomTheme.current,
                    onPlayMediaFile = {},
                    activeAddons = activeAddonsState.value,
                    onOpenAudioStudio = { audioStudioOpenedFor = it.id }
                )
            }
        }

        composeRule.onNodeWithTag("local_media_open_vault_button").assertIsDisplayed()
        composeRule.onNodeWithTag("local_grid_options_loc_tool_1").performClick()
        composeRule.onNodeWithTag("local_grid_option_video_editor_loc_tool_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_grid_option_audio_studio_loc_tool_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_grid_option_hide_vault_loc_tool_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_grid_option_info_loc_tool_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_grid_option_share_loc_tool_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_grid_option_audio_studio_loc_tool_1").performClick()
        assertEquals("loc_tool_1", audioStudioOpenedFor)

        // With add-ons disabled, Private Vault hides while unified Edit/MP3 + built-in Smart File Tools remain available
        activeAddonsState.value = emptySet()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_grid_options_loc_tool_1").performClick()
        composeRule.onNodeWithTag("local_grid_option_video_editor_loc_tool_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_grid_option_info_loc_tool_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_grid_option_share_loc_tool_1").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("local_grid_option_hide_vault_loc_tool_1").fetchSemanticsNodes().size)
    }

    @Test
    fun privateVaultDialog_pinCreationAndConfirmation_unlocksVaultGallery() {
        var createdPin: String? = null
        composeRule.setContent {
            RahmaRiadTheme {
                PrivateVaultDialog(
                    hasPinConfigured = false,
                    vaultItems = emptyList(),
                    onVerifyPin = { false },
                    onCreatePin = { pin ->
                        createdPin = pin
                        true
                    },
                    onPlayVaultItem = {},
                    onRestoreVaultItem = {},
                    onDeleteVaultItem = {},
                    onDismiss = {}
                )
            }
        }

        // First entry: 1234
        listOf("1", "2", "3", "4").forEach { digit ->
            composeRule.onNodeWithTag("vault_key_$digit").performClick()
        }
        // Confirmation entry: 1234
        listOf("1", "2", "3", "4").forEach { digit ->
            composeRule.onNodeWithTag("vault_key_$digit").performClick()
        }

        assertEquals("1234", createdPin)
        composeRule.onNodeWithTag("vault_unlocked_gallery").assertIsDisplayed()
    }

    @Test
    fun proMontageStudioScreen_updatesLiveArabicTextOverlayAndDisplaysExportButton() {
        val target = MediaTargetItem(
            id = "montage_target_1",
            title = "فيديو المونتاج",
            channelName = "قناة المونتاج",
            localFilePath = "/tmp/montage.mp4",
            uriString = "",
            mediaType = "VIDEO",
            durationFormatted = "1:00",
            durationMs = 60_000L,
            fileSizeBytes = 5_000_000L,
            fileSizeFormatted = "5 MB",
            folderName = "Video",
            thumbnailUrl = "",
            thumbnailPath = "",
            youtubeVideoId = "",
            dateModifiedMs = System.currentTimeMillis(),
            sourceOrigin = MediaSourceOrigin.DOWNLOADS
        )

        composeRule.setContent {
            RahmaRiadTheme {
                ProMontageStudioScreen(
                    target = target,
                    onExportCompleted = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("pro_montage_studio_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("pro_montage_export_button").assertIsDisplayed()

        // Switch to Text & Design tab and type Arabic watermark
        composeRule.onNodeWithTag("pro_montage_tab_text").performClick()
        composeRule.onNodeWithTag("pro_montage_text_input").performTextInput("تصميم حصري")
        composeRule.onNodeWithTag("pro_montage_live_text_preview").assertIsDisplayed()
    }

    @Test
    fun addonManager_vaultOpenMethod_persistsAcrossInstances() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AddonManager(context)

        // Default or reset to TOP_BUTTON
        manager.setVaultOpenMethod(VaultOpenMethod.TOP_BUTTON)
        assertEquals(VaultOpenMethod.TOP_BUTTON, AddonManager(context).vaultOpenMethod.value)

        // Switch to continuous pull-down and verify persistence across fresh instance
        manager.setVaultOpenMethod(VaultOpenMethod.CONTINUOUS_PULL_DOWN)
        assertEquals(VaultOpenMethod.CONTINUOUS_PULL_DOWN, manager.vaultOpenMethod.value)
        assertEquals(VaultOpenMethod.CONTINUOUS_PULL_DOWN, AddonManager(context).vaultOpenMethod.value)

        // Switch to two-finger spread in center and verify persistence
        manager.setVaultOpenMethod(VaultOpenMethod.TWO_FINGER_SPREAD_CENTER)
        assertEquals(VaultOpenMethod.TWO_FINGER_SPREAD_CENTER, manager.vaultOpenMethod.value)
        assertEquals(VaultOpenMethod.TWO_FINGER_SPREAD_CENTER, AddonManager(context).vaultOpenMethod.value)

        // Restore default for clean state
        manager.setVaultOpenMethod(VaultOpenMethod.TOP_BUTTON)
    }

    @Test
    fun addonsStoreScreen_privateVaultCard_allowsSelectingAllThreeVaultOpenMethods() {
        val selectedMethodState = mutableStateOf(VaultOpenMethod.TOP_BUTTON)
        val states = AppAddonId.entries.associateWith { id ->
            AddonState(
                id = id,
                isInstalled = id == AppAddonId.PRIVATE_VAULT,
                isEnabled = id == AppAddonId.PRIVATE_VAULT
            )
        }

        composeRule.setContent {
            RahmaRiadTheme {
                AddonsStoreScreen(
                    addonStates = states,
                    vaultItemsCount = 2,
                    vaultOpenMethod = selectedMethodState.value,
                    onSelectVaultOpenMethod = { selectedMethodState.value = it },
                    onInstallAddon = {},
                    onToggleAddon = { _, _ -> },
                    onUninstallAddon = {},
                    onLaunchAddon = {},
                    onBack = {}
                )
            }
        }

        // Expand Private Vault card (starts collapsed by default)
        composeRule.onNodeWithTag("addons_store_list")
            .performScrollToNode(hasTestTag("addon_card_private_vault"))
        composeRule.onNodeWithTag("addon_card_header_private_vault").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("addons_store_list")
            .performScrollToNode(hasTestTag("vault_open_method_selector"))

        composeRule.onNodeWithTag("vault_open_method_selector").assertIsDisplayed()
        composeRule.onNodeWithTag("addons_store_list")
            .performScrollToNode(hasTestTag("vault_open_method_continuous_pull_down"))
        composeRule.onNodeWithTag("vault_open_method_continuous_pull_down").performClick()
        assertEquals(VaultOpenMethod.CONTINUOUS_PULL_DOWN, selectedMethodState.value)

        composeRule.onNodeWithTag("addons_store_list")
            .performScrollToNode(hasTestTag("vault_open_method_two_finger_spread_center"))
        composeRule.onNodeWithTag("vault_open_method_two_finger_spread_center").performClick()
        assertEquals(VaultOpenMethod.TWO_FINGER_SPREAD_CENTER, selectedMethodState.value)

        composeRule.onNodeWithTag("addons_store_list")
            .performScrollToNode(hasTestTag("vault_open_method_top_button"))
        composeRule.onNodeWithTag("vault_open_method_top_button").performClick()
        assertEquals(VaultOpenMethod.TOP_BUTTON, selectedMethodState.value)
    }

    @Test
    fun downloadsAndLocalMediaHub_hideTopVaultButton_whenStealthGestureMethodSelected() {
        val vaultMethodState = mutableStateOf(VaultOpenMethod.TOP_BUTTON)
        val activeAddons = setOf(AppAddonId.PRIVATE_VAULT)

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = emptyList(),
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onGoToHome = {},
                    activeAddons = activeAddons,
                    vaultItemsCount = 1,
                    vaultOpenMethod = vaultMethodState.value
                )
            }
        }

        // Visible in TOP_BUTTON mode
        composeRule.onNodeWithTag("downloads_open_vault_button").assertIsDisplayed()

        // Hidden in CONTINUOUS_PULL_DOWN stealth mode
        vaultMethodState.value = VaultOpenMethod.CONTINUOUS_PULL_DOWN
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("downloads_open_vault_button").fetchSemanticsNodes().size)

        // Hidden in TWO_FINGER_SPREAD_CENTER stealth mode
        vaultMethodState.value = VaultOpenMethod.TWO_FINGER_SPREAD_CENTER
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("downloads_open_vault_button").fetchSemanticsNodes().size)
    }

    @Test
    fun localMediaHub_hidesTopVaultButton_whenStealthGestureMethodSelected() {
        val vaultMethodState = mutableStateOf(VaultOpenMethod.TOP_BUTTON)
        val activeAddons = setOf(AppAddonId.PRIVATE_VAULT)

        composeRule.setContent {
            RahmaRiadTheme {
                LocalMediaHub(
                    localFiles = emptyList(),
                    customTheme = LocalCustomTheme.current,
                    onPlayMediaFile = {},
                    activeAddons = activeAddons,
                    vaultItemsCount = 1,
                    vaultOpenMethod = vaultMethodState.value
                )
            }
        }

        composeRule.onNodeWithTag("local_media_open_vault_button").assertIsDisplayed()

        vaultMethodState.value = VaultOpenMethod.CONTINUOUS_PULL_DOWN
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("local_media_open_vault_button").fetchSemanticsNodes().size)

        vaultMethodState.value = VaultOpenMethod.TWO_FINGER_SPREAD_CENTER
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("local_media_open_vault_button").fetchSemanticsNodes().size)
    }

    @Test
    fun settingsScreen_quickCategoryFilters_filterSectionsCleanly() {
        var addonsOpenedFromStrip = false
        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    localFiles = emptyList(),
                    activeAddonsCount = 1,
                    installedAddonsCount = 2,
                    totalAddonsCount = AppAddonId.entries.size,
                    onOpenAddonsStore = { addonsOpenedFromStrip = true },
                    onBack = {}
                )
            }
        }

        // Scroll quick category strip into vertical viewport first
        composeRule.onNodeWithTag("settings_quick_category_strip")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("settings_quick_filter_all")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("settings_quick_filter_downloads")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Tap ADDONS pill -> opens Add-ons store directly
        composeRule.onNodeWithTag("settings_quick_filter_addons")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue("Expected ADDONS quick pill to trigger onOpenAddonsStore", addonsOpenedFromStrip)

        // Tap ALL filter -> full settings restored
        composeRule.onNodeWithTag("settings_quick_filter_all")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hero_banner")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun settingsScreen_localFilesCard_providesSeparateHomeAndSearchToggles_andCatalogRespectsThem() {
        val settingsState = mutableStateOf(
            AppSettings(
                showLocalDeviceFiles = true,
                showLocalMediaInHomeFeed = true,
                showLocalMediaInSearch = true
            )
        )

        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = settingsState.value,
                    localFiles = emptyList(),
                    onSaveAllSettings = { settingsState.value = it },
                    onBack = {}
                )
            }
        }

        // Expand collapsed Local Phone Files accordion, then verify all 3 toggles work independently
        composeRule.onNodeWithTag("settings_local_files_toggle_card")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_show_local_files_switch")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_show_local_in_home_switch")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(settingsState.value.showLocalDeviceFiles)
        assertFalse(settingsState.value.showLocalMediaInHomeFeed)
        assertTrue(settingsState.value.showLocalMediaInSearch)

        // Verify RahmaCatalog respects Home=false while Search=true
        val localVideoSong = com.example.model.Song(
            id = "local_test_1",
            title = "فيديو محلي للتجربة",
            arabicTitle = "فيديو محلي للتجربة",
            category = com.example.model.SongCategory.ALL,
            durationSeconds = 90,
            durationFormatted = "1:30",
            composer = "ملف محلي",
            externalUrl = "content://media/external/video/media/42",
            mediaType = "VIDEO",
            isUserImported = true
        )
        assertFalse(
            "Local video must be hidden in Home when showLocalMediaInHomeFeed is false",
            com.example.data.RahmaCatalog.matchesEnabledSources(localVideoSong, settingsState.value, forSearch = false)
        )
        assertTrue(
            "Local video must still appear in Search when showLocalMediaInSearch is true",
            com.example.data.RahmaCatalog.matchesEnabledSources(localVideoSong, settingsState.value, forSearch = true)
        )

        // Now turn Search toggle OFF as well
        composeRule.onNodeWithTag("toggle_show_local_in_search_switch")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertFalse(settingsState.value.showLocalMediaInSearch)
        assertFalse(
            "Local video must be hidden in Search when showLocalMediaInSearch is false",
            com.example.data.RahmaCatalog.matchesEnabledSources(localVideoSong, settingsState.value, forSearch = true)
        )
    }
}
