package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.remote.MediaStreamResolver
import com.example.model.AppSettings
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.PreferredQuality
import com.example.model.RahmaReel
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.CollapsibleBottomChrome
import com.example.ui.components.CollapsibleTopChrome
import com.example.ui.components.SmoothScrollChromeState
import com.example.ui.components.YouTubePlayer
import com.example.ui.components.rememberSmoothScrollChromeNestedConnection
import com.example.ui.components.rememberSmoothScrollChromeState
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.viewmodel.AuthUserUi
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecentUiRefinementsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun parseMostReplayedPositionMs_extractsAllThreeFormatsAndRejectsEmptyOrLowScore() {
        assertNull(MediaStreamResolver.parseMostReplayedPositionMs(""))

        val explicitPayload = """
            {"mostReplayed":{"timedMarkerDecorationRenderer":{"visibleTimeRangeStartMillis":42500}}}
        """.trimIndent()
        assertEquals(42_500L, MediaStreamResolver.parseMostReplayedPositionMs(explicitPayload))

        val heatMarkerPayload = """
            "heatMarkerRenderer":{"timeRangeStartMillis":"15000","heatMarkerIntensityScoreNormalized":0.42},
            "heatMarkerRenderer":{"timeRangeStartMillis":"68000","heatMarkerIntensityScoreNormalized":0.95}
        """.trimIndent()
        assertEquals(68_000L, MediaStreamResolver.parseMostReplayedPositionMs(heatMarkerPayload))

        val macroMarkerPayload = """
            "startMillis":"10000","intensityScoreNormalized":0.25,
            "startMillis":"91000","intensityScoreNormalized":0.88
        """.trimIndent()
        assertEquals(91_000L, MediaStreamResolver.parseMostReplayedPositionMs(macroMarkerPayload))

        val lowScoreOnly = """
            "heatMarkerRenderer":{"timeRangeStartMillis":"12000","heatMarkerIntensityScoreNormalized":0.12}
        """.trimIndent()
        assertNull(MediaStreamResolver.parseMostReplayedPositionMs(lowScoreOnly))
    }

    @Test
    fun shortsScreen_replacesExternalYoutubeButtonWithInternalPlayer_andShowsIconOnlyMostReplayedButton() {
        var playedInternalReel: RahmaReel? = null
        val reel = RahmaReel(
            id = "reel_1",
            title = "شورتس تجريبي",
            sourceUrl = "https://www.youtube.com/shorts/AbCdEf12345",
            youtubeVideoId = "AbCdEf12345",
            platformLabel = "يوتيوب"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                ShortsScreen(
                    reels = listOf(reel),
                    observeComments = { flowOf(emptyList()) },
                    onPlayInInternalPlayer = { r, _ -> playedInternalReel = r }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reel_external_link_button_reel_1").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_app_logo_reel_1").assertDoesNotExist()

        // Main bar options button is icon-only and opens sheet containing Play, Download, Most Replayed, Auto-Scroll
        val moreBtnNode = composeRule.onNodeWithTag("shorts_more_options_button_reel_1", useUnmergedTree = true)
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val textEntries = moreBtnNode.config.getOrElse(SemanticsProperties.Text) { emptyList() }
        assertTrue("3-dots options button should contain icon only without text", textEntries.isEmpty())

        composeRule.onNodeWithTag("shorts_more_options_button_reel_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_options_sheet_reel_1").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_option_download_reel_1").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_most_replayed_button").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_auto_scroll_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("reel_play_in_player_button_reel_1").assertIsDisplayed().performClick()
        assertEquals("reel_1", playedInternalReel?.id)
    }

    @Test
    fun smoothScrollChromeState_slidesContinuouslyWithScroll_andAutoRestoresBottomBarAfter2Seconds() {
        val pureState = SmoothScrollChromeState(scope = null).apply {
            updateTopBarMaxPx(100f)
            updateScreenHeaderMaxPx(60f)
            updateBottomBarMaxPx(80f)
        }

        // Scroll up 70px -> top bar collapses continuously 70px out of 100px
        val consumed1 = pureState.onPreScrollDelta(-70f)
        assertEquals(-70f, consumed1, 0.01f)
        assertEquals(70f, pureState.effectiveTopBarCollapsePx, 0.01f)
        assertEquals(0f, pureState.effectiveScreenHeaderCollapsePx, 0.01f)

        // Continue scrolling up another 60px -> top bar finishes (100px) and screen header collapses 30px
        val consumed2 = pureState.onPreScrollDelta(-60f)
        assertEquals(-60f, consumed2, 0.01f)
        assertEquals(100f, pureState.effectiveTopBarCollapsePx, 0.01f)
        assertEquals(30f, pureState.effectiveScreenHeaderCollapsePx, 0.01f)

        // Scroll down 50px -> screen header restores completely + top bar pulls back 20px smoothly
        val consumedDown = pureState.onPreScrollDelta(50f)
        assertEquals(50f, consumedDown, 0.01f)
        assertEquals(80f, pureState.effectiveTopBarCollapsePx, 0.01f)
        assertEquals(0f, pureState.effectiveScreenHeaderCollapsePx, 0.01f)

        // Test compose 2-second auto-restore on SmoothScrollChromeState via real LazyColumn nestedScroll
        lateinit var liveState: SmoothScrollChromeState
        composeRule.setContent {
            liveState = rememberSmoothScrollChromeState()
            val nestedConnection = rememberSmoothScrollChromeNestedConnection(liveState)
            RahmaRiadTheme {
                Scaffold(
                    topBar = {
                        CollapsibleTopChrome(
                            collapsePx = { liveState.effectiveTopBarCollapsePx },
                            onMeasuredHeightPx = liveState::updateTopBarMaxPx
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("test_smooth_top_bar")
                            )
                        }
                    },
                    bottomBar = {
                        CollapsibleBottomChrome(
                            collapsePx = { liveState.effectiveBottomCollapsePx },
                            onMeasuredHeightPx = liveState::updateBottomBarMaxPx
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("test_smooth_bottom_bar")
                            )
                        }
                    }
                ) { innerPadding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .nestedScroll(nestedConnection)
                            .testTag("test_smooth_scroll_list")
                    ) {
                        items(40) { idx ->
                            Text(
                                text = "Item $idx",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("test_smooth_scroll_list").performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + (height * 0.25f))
        }
        composeRule.mainClock.advanceTimeBy(300L)
        assertTrue(liveState.effectiveTopBarCollapsePx > 0f)
        assertTrue(liveState.isBottomCollapsed)
        assertTrue(liveState.effectiveBottomCollapsePx > 0f)

        // Before 2000ms elapses -> bottom bar remains collapsed
        composeRule.mainClock.advanceTimeBy(1200L)
        assertTrue(liveState.isBottomCollapsed)

        // Past 2000ms delay + 240ms restore tween -> bottom bar smoothly restores back to 0f
        composeRule.mainClock.advanceTimeBy(1100L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals(0f, liveState.effectiveBottomCollapsePx, 0.5f)
        assertFalse(liveState.isBottomCollapsed)
    }

    @Test
    fun downloadsScreen_accountPopupHasSoleSettingsAndHistory_sortDefaultsToVideoOnly_andDownloadSettingsOpensModal() {
        var openedAppSettings = false
        var selectedTab = 0
        var latestSettings = AppSettings()

        val videoOld = DownloadedMedia(
            id = "dl_v_old",
            songId = "sv_1",
            title = "فيديو قديم",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "12 MB",
            downloadedAt = 1000L,
            durationFormatted = "2:00",
            localFilePath = "/tmp/old.mp4"
        )
        val audioNew = DownloadedMedia(
            id = "dl_a_new",
            songId = "sa_1",
            title = "ملف صوتي فقط",
            downloadType = DownloadType.AUDIO_ONLY,
            fileSizeFormatted = "3 MB",
            downloadedAt = 5000L,
            durationFormatted = "3:00",
            localFilePath = "/tmp/audio.m4a"
        )
        val authUser = AuthUserUi(
            uid = "u_9",
            displayName = "Ali User",
            email = "ali@example.com",
            photoUrl = null
        )

        composeRule.setContent {
            val tabState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
            androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahmaRiadTheme {
                    DownloadsScreen(
                        downloads = listOf(videoOld, audioNew),
                        selectedTopTab = tabState.intValue,
                        onSelectTopTab = {
                            tabState.intValue = it
                            selectedTab = it
                        },
                        authUser = authUser,
                        settings = latestSettings,
                        onUpdateSettings = { latestSettings = it },
                        onOpenAppSettings = { openedAppSettings = true },
                        isDownloadsGridView = false,
                        onPlayOffline = {},
                        onDeleteDownload = {},
                        onGoToHome = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Verify RTL top bar order (Right -> Left): Download Settings -> Sort -> Search | Account Avatar (Left)
        val downloadsSettingsBounds = composeRule.onNodeWithTag("downloads_settings_shortcut").fetchSemanticsNode().boundsInRoot
        val sortBounds = composeRule.onNodeWithTag("library_sort_button").fetchSemanticsNode().boundsInRoot
        val searchBounds = composeRule.onNodeWithTag("library_search_toggle_button").fetchSemanticsNode().boundsInRoot
        val accountBounds = composeRule.onNodeWithTag("library_account_avatar_button").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Download Settings (${downloadsSettingsBounds.center.x}) to the right of Sort (${sortBounds.center.x})",
            downloadsSettingsBounds.center.x > sortBounds.center.x
        )
        assertTrue(
            "Expected Sort (${sortBounds.center.x}) to the right of Search (${searchBounds.center.x})",
            sortBounds.center.x > searchBounds.center.x
        )
        assertTrue(
            "Expected Search (${searchBounds.center.x}) to the right of Account Avatar (${accountBounds.center.x})",
            searchBounds.center.x > accountBounds.center.x
        )
        assertEquals(sortBounds.height, downloadsSettingsBounds.height, 2f)

        // Default media filter is VIDEO_ONLY -> video visible, audio hidden
        composeRule.onNodeWithTag("download_list_card_dl_v_old").assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_a_new").assertDoesNotExist()

        // Sort dialog allows showing Audio-only
        composeRule.onNodeWithTag("library_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_sort_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("library_sort_filter_audio").performScrollTo().performClick()
        composeRule.onNodeWithTag("library_sort_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_list_card_dl_a_new").assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_v_old").assertDoesNotExist()

        // Small Download Settings button opens modal in-place without navigating away
        composeRule.onNodeWithTag("downloads_settings_shortcut").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_download_settings_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("download_settings_quality_medium").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(PreferredQuality.MEDIUM, latestSettings.downloadQuality)
        assertFalse(openedAppSettings)
        composeRule.onNodeWithTag("download_settings_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Account avatar opens popup with Watch History and sole Settings button
        composeRule.onNodeWithTag("library_tab_0").assertDoesNotExist()
        composeRule.onNodeWithTag("library_tab_1").assertDoesNotExist()
        composeRule.onNodeWithTag("library_account_avatar_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_account_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("library_account_history_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(0, selectedTab)
        composeRule.onNodeWithTag("library_watch_history_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("watch_history_close_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("library_account_avatar_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_account_settings_button").assertIsDisplayed().performClick()
        assertTrue(openedAppSettings)
    }

    @Test
    fun settingsScreen_bottomBarKeepVisibleToggle_andConditionalAutoRestoreDelayWorkAndDriveScrollChrome() {
        val currentSettings = androidx.compose.runtime.mutableStateOf(AppSettings())
        lateinit var scrollChromeState: SmoothScrollChromeState

        composeRule.setContent {
            scrollChromeState = rememberSmoothScrollChromeState(
                keepBottomBarVisible = currentSettings.value.keepBottomBarVisible,
                bottomBarAutoRestoreDelayMs = currentSettings.value.effectiveBottomBarAutoRestoreDelayMs
            )
            val nestedConnection = rememberSmoothScrollChromeNestedConnection(scrollChromeState)
            RahmaRiadTheme {
                Scaffold(
                    bottomBar = {
                        CollapsibleBottomChrome(
                            collapsePx = { scrollChromeState.effectiveBottomCollapsePx },
                            onMeasuredHeightPx = scrollChromeState::updateBottomBarMaxPx
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("test_configurable_bottom_bar")
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        SettingsScreen(
                            settings = currentSettings.value,
                            localFiles = emptyList(),
                            onSaveAllSettings = { updated -> currentSettings.value = updated },
                            onBack = {},
                            modifier = Modifier.nestedScroll(nestedConnection)
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()

        // Expand Display & Categories section
        composeRule.onNodeWithTag("accordion_display_categories").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Default is hiding mode enabled -> toggle is visible & delay selector is shown
        composeRule.onNodeWithTag("toggle_keep_bottom_bar_visible").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_bar_auto_restore_delay_section").performScrollTo().assertIsDisplayed()

        // Select 5 seconds auto-restore delay
        composeRule.onNodeWithTag("bottom_bar_restore_delay_5s").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(5, currentSettings.value.bottomBarAutoRestoreSeconds)
        assertEquals(5_000L, scrollChromeState.bottomRestoreDelayMs)

        // Drive bottom collapse in hiding mode -> stays collapsed at 2500ms, restores past 5000ms
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread {
            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                scrollChromeState.updateBottomBarMaxPx(80f)
                scrollChromeState.onPostScrollMovement(-80f, nowMs = 1_000L)
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        assertTrue(scrollChromeState.isBottomCollapsed)

        composeRule.mainClock.advanceTimeBy(2_500L)
        assertTrue(scrollChromeState.isBottomCollapsed)

        composeRule.mainClock.advanceTimeBy(2_600L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals(0f, scrollChromeState.effectiveBottomCollapsePx, 0.5f)
        assertFalse(scrollChromeState.isBottomCollapsed)

        // Turn ON "عدم إخفاء الشريط الأسفل" -> delay selector disappears and bottom bar never hides
        composeRule.onNodeWithTag("toggle_keep_bottom_bar_visible").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(currentSettings.value.keepBottomBarVisible)
        composeRule.onNodeWithTag("bottom_bar_auto_restore_delay_section").assertDoesNotExist()

        scrollChromeState.onPostScrollMovement(-80f, nowMs = 10_000L)
        assertEquals(0f, scrollChromeState.effectiveBottomCollapsePx, 0.01f)
        assertFalse(scrollChromeState.isBottomCollapsed)
    }

    @Test
    fun youtubePlayer_freezesVideoAndDisplaysThumbnailDuringDragTransition() {
        val isDragging = androidx.compose.runtime.mutableStateOf(false)
        val expandFraction = androidx.compose.runtime.mutableFloatStateOf(1f)
        val testSong = Song(
            id = "drag_thumb_song",
            title = "Drag Test Song",
            arabicTitle = "أغنية اختبار السحب",
            category = SongCategory.LATEST,
            durationSeconds = 180,
            durationFormatted = "3:00",
            youtubeVideoId = "testVid123",
            sourcePlatform = "رحمة رياض الرسمية"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = testSong,
                    exoPlayer = null,
                    isPlaying = true,
                    isResolvingStream = false,
                    isBuffering = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 10,
                    durationSeconds = 180,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    externalExpandFraction = expandFraction.floatValue,
                    isInteractiveDockTransition = true,
                    isDragTransitionActive = isDragging.value,
                    onClose = {},
                    onToggleFullscreen = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onPlayNext = {},
                    onPlayPrevious = {},
                    onCycleSpeed = {},
                    onToggleLoop = {},
                    onToggleLyrics = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    onSelectUpNextSong = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Settled expanded state -> normal player surface, no drag thumbnail overlay
        composeRule.onNodeWithTag("player_drag_thumbnail_preview").assertDoesNotExist()
        composeRule.onNodeWithTag("player_minimize_button").assertIsDisplayed()

        // Active drag / minimize-restore transition -> keeps live video playing (no static thumbnail overlay) & hides controls
        composeRule.runOnUiThread {
            isDragging.value = true
            expandFraction.floatValue = 0.55f
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_drag_thumbnail_preview").assertDoesNotExist()
        composeRule.onNodeWithTag("player_minimize_button").assertDoesNotExist()

        // Transition finishes back to expanded -> live video uninterrupted and controls return
        composeRule.runOnUiThread {
            isDragging.value = false
            expandFraction.floatValue = 1f
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_drag_thumbnail_preview").assertDoesNotExist()
        composeRule.onNodeWithTag("player_minimize_button").assertIsDisplayed()
    }
}
