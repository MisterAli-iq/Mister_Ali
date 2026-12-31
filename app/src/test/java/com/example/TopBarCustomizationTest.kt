package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.addons.AddonState
import com.example.addons.AppAddonId
import com.example.ui.components.TopBarActionId
import com.example.ui.components.TopBarActionPreferences
import com.example.ui.components.YouTubeTopBar
import com.example.ui.theme.RahmaRiadTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TopBarCustomizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun preferences_loadDefault_saveCustomWithAddons_emptyAndReset() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        // Fresh state returns defaults in exact order and excludes PRAYER_TIMES by default
        assertTrue(TopBarActionId.PRAYER_TIMES !in TopBarActionId.defaultActions)
        assertTrue(TopBarActionId.PRAYER_TIMES in TopBarActionId.builtInCatalog)
        assertEquals(TopBarActionId.defaultActions, TopBarActionPreferences.load(context))

        // Save custom subset including Add-ons Store and every individual add-on
        val custom = listOf(
            TopBarActionId.ADDONS_STORE,
            TopBarActionId.ADDON_PRO_MONTAGE,
            TopBarActionId.ADDON_EQUALIZER,
            TopBarActionId.ADDON_PRIVATE_VAULT,
            TopBarActionId.ADDON_STORAGE_CLEANER,
            TopBarActionId.FAVORITES
        )
        TopBarActionPreferences.save(context, custom)
        assertEquals(custom, TopBarActionPreferences.load(context))

        // Saving empty list persists intentionally empty list (not reverted to defaults)
        TopBarActionPreferences.save(context, emptyList())
        assertTrue(TopBarActionPreferences.load(context).isEmpty())

        // Reset restores defaults
        val resetResult = TopBarActionPreferences.reset(context)
        assertEquals(TopBarActionId.defaultActions, resetResult)
        assertEquals(TopBarActionId.defaultActions, TopBarActionPreferences.load(context))
    }

    @Test
    fun longPressActionButton_opensCustomizeMenu_andAddsAddonsStoreAndEveryAddon() {
        var actions by mutableStateOf(TopBarActionId.defaultActions)
        var storeOpened = false
        val launchedAddons = mutableListOf<AppAddonId>()

        val activeAddonStates = AppAddonId.storeEntries.associateWith { id ->
            AddonState(id = id, isInstalled = true, isEnabled = true)
        }

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubeTopBar(
                    unreadNotificationsCount = 2,
                    playlistsCount = 3,
                    onNotificationClick = {},
                    enabledActions = actions,
                    addonStates = activeAddonStates,
                    onUpdateEnabledActions = { actions = it },
                    onAddonsStoreClick = { storeOpened = true },
                    onAddonClick = { launchedAddons.add(it) }
                )
            }
        }

        // Long-press any button beside Search (e.g. Favorites) -> opens customization dialog
        composeRule.onNodeWithTag("top_bar_favorites_button")
            .performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("top_bar_customize_dialog").assertIsDisplayed()

        // Enable Add-ons Store and every individual store add-on
        val toAdd = listOf(
            TopBarActionId.ADDONS_STORE,
            TopBarActionId.ADDON_PRO_MONTAGE,
            TopBarActionId.ADDON_EQUALIZER,
            TopBarActionId.ADDON_PRIVATE_VAULT,
            TopBarActionId.ADDON_STORAGE_CLEANER
        )
        toAdd.forEach { action ->
            composeRule.onNodeWithTag("top_bar_custom_toggle_${action.key}")
                .performScrollTo()
                .performClick()
            composeRule.waitForIdle()
        }

        // Close dialog
        composeRule.onNodeWithTag("top_bar_customize_done_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("top_bar_customize_dialog").fetchSemanticsNodes().size)

        // Tap Add-ons Store button on top bar
        composeRule.onNodeWithTag(TopBarActionId.ADDONS_STORE.testTag)
            .performScrollTo()
            .performClick()
        assertTrue("Expected Add-ons Store callback to fire", storeOpened)

        // Tap every individual add-on button on top bar
        listOf(
            TopBarActionId.ADDON_PRO_MONTAGE to AppAddonId.PRO_MONTAGE_STUDIO,
            TopBarActionId.ADDON_EQUALIZER to AppAddonId.AUDIO_EQUALIZER,
            TopBarActionId.ADDON_PRIVATE_VAULT to AppAddonId.PRIVATE_VAULT,
            TopBarActionId.ADDON_STORAGE_CLEANER to AppAddonId.SMART_STORAGE_CLEANER
        ).forEach { (action, expectedAddon) ->
            composeRule.onNodeWithTag(action.testTag)
                .performScrollTo()
                .performClick()
            assertTrue("Expected $expectedAddon to launch", expectedAddon in launchedAddons)
        }
    }

    @Test
    fun customizeMenu_hideReorderAndReset_andSearchLongPressFailsafe() {
        var actions by mutableStateOf(TopBarActionId.defaultActions)

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubeTopBar(
                    unreadNotificationsCount = 0,
                    onNotificationClick = {},
                    enabledActions = actions,
                    onUpdateEnabledActions = { actions = it }
                )
            }
        }

        // Verify "|" divider separates Search from the top bar tools with spacing
        val searchBounds = composeRule.onNodeWithTag("top_bar_search_button")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val dividerBounds = composeRule.onNodeWithTag("top_bar_search_divider")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val actionsBounds = composeRule.onNodeWithTag("top_bar_actions_row")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected divider strictly between search and tools: search=${searchBounds.right}, div=${dividerBounds.left}..${dividerBounds.right}, actions=${actionsBounds.left}",
            dividerBounds.left >= searchBounds.right && actionsBounds.left >= dividerBounds.right && actionsBounds.left > searchBounds.right + 4f
        )

        // Long-press Search button as failsafe
        composeRule.onNodeWithTag("top_bar_search_button")
            .performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_bar_customize_dialog").assertIsDisplayed()

        // Hide Bluetooth button
        composeRule.onNodeWithTag("top_bar_custom_toggle_${TopBarActionId.BLUETOOTH.key}")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(TopBarActionId.BLUETOOTH !in actions)

        // Move Subscriptions up (index 1 -> index 0, ahead of Favorites)
        composeRule.onNodeWithTag("top_bar_custom_move_up_${TopBarActionId.SUBSCRIPTIONS.key}")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(TopBarActionId.SUBSCRIPTIONS, actions.first())

        // Close and confirm Bluetooth is gone from top bar
        composeRule.onNodeWithTag("top_bar_customize_done_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag(TopBarActionId.BLUETOOTH.testTag).fetchSemanticsNodes().size)

        // Re-open via long-press on Favorites and reset to default
        composeRule.onNodeWithTag(TopBarActionId.FAVORITES.testTag)
            .performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_bar_customize_reset_button").performClick()
        composeRule.waitForIdle()

        assertEquals(TopBarActionId.defaultActions, actions)
        composeRule.onNodeWithTag("top_bar_customize_done_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(TopBarActionId.BLUETOOTH.testTag).assertIsDisplayed()
    }
}
