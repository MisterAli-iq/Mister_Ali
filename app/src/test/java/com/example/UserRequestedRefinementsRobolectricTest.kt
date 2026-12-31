package com.example

import android.app.Application
import android.content.Intent
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.longClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.RahmaCatalog
import com.example.data.SettingsManager
import com.example.data.cache.AppCacheManager
import com.example.data.remote.MediaStreamResolver
import com.example.data.remote.StreamFormatCandidate
import com.example.media.RahmaPlaybackService
import com.example.model.AppSettings
import com.example.model.AudioDownloadQuality
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.PreferredQuality
import com.example.model.RahmaReel
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.CollapsibleBottomChrome
import com.example.ui.components.SmoothScrollChromeState
import com.example.ui.components.YouTubePlayer
import com.example.ui.components.YouTubeTopBar
import com.example.ui.components.rememberSmoothScrollChromeNestedConnection
import com.example.ui.components.rememberSmoothScrollChromeState
import com.example.data.local.AppDatabase
import com.example.data.local.NotificationEntity
import com.example.data.local.PlaylistEntity
import com.example.model.ChannelVideoLayoutMode
import com.example.model.ChannelVideoSortMode
import com.example.model.SongSortOption
import com.example.ui.screens.ChannelScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlaylistsPopupDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.viewmodel.ChannelUiState
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PortraitVideoSource
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UserRequestedRefinementsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun initTestFirebase(app: Application) {
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(
                app,
                FirebaseOptions.Builder()
                    .setProjectId("test-project")
                    .setApplicationId("1:123456:android:test")
                    .setApiKey("test-api-key")
                    .build()
            )
        }
    }

    private fun sampleSong() = Song(
        id = "ref_song_1",
        title = "Sample Song",
        arabicTitle = "أغنية تجريبية مميزة",
        category = SongCategory.LATEST,
        durationSeconds = 185,
        durationFormatted = "3:05",
        youtubeVideoId = "vidRef1",
        sourcePlatform = "قناة التجربة",
        lyrics = "السطر الأول من الكلمات\nالسطر الثاني من الكلمات\nالسطر الثالث من الكلمات"
    )

    @Test
    fun player_keepsScreenOnOnlyWhilePlaying_andCaptionsToggleDisplaysInVideoCaptions() {
        val isPlayingState = mutableStateOf(true)
        var capturedView: View? = null

        composeRule.setContent {
            capturedView = LocalView.current
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = isPlayingState.value,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 0,
                    durationSeconds = 185,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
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
        assertTrue("Screen should stay on while playing", capturedView?.keepScreenOn == true)

        // In-video captions removed; replaced by Voice Type and Equalizer buttons
        composeRule.onNodeWithTag("player_video_lyrics_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_video_voice_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_video_equalizer_button").assertIsDisplayed()

        // Pause playback -> keepScreenOn clears
        isPlayingState.value = false
        composeRule.waitForIdle()
        assertFalse("Screen keepScreenOn should turn off when paused", capturedView?.keepScreenOn == true)
    }

    @Test
    fun downloadedCard_omitsCompletedBadgeAndBottomPlayRow_andShowsDurationFallback() {
        val completed = DownloadedMedia(
            id = "dl_clean_1",
            songId = "s_clean_1",
            title = "فيديو منزّل نظيف",
            fileSizeFormatted = "24 MB",
            durationFormatted = "",
            downloadType = DownloadType.FULL_VIDEO,
            localFilePath = "/tmp/clean.mp4",
            status = DownloadStatus.COMPLETED,
            downloadedAt = 1_700_000_000_000L
        )

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = listOf(completed),
                    allSongs = emptyList(),
                    selectedTopTab = 0,
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onGoToHome = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("مكتمل", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("download_play_dl_clean_1").assertDoesNotExist()
        composeRule.onNodeWithTag("download_options_dl_clean_1").assertIsDisplayed()
        composeRule.onNodeWithTag("download_publish_time_dl_clean_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("video_publish_age_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("0:00", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun failedVideoDownloadCard_movesRetryRenewAndCancelIntoOptionsMenu() {
        val failedVideo = DownloadedMedia(
            id = "dl_failed_vid",
            songId = "s_failed_vid",
            title = "فيديو فاشل",
            fileSizeFormatted = "12 MB",
            durationFormatted = "2:15",
            downloadType = DownloadType.FULL_VIDEO,
            localFilePath = "",
            status = DownloadStatus.FAILED,
            errorMessage = "انتهت صلاحية الرابط",
            downloadedAt = 1_700_000_000_000L
        )
        val matchingSong = sampleSong().copy(
            id = "s_failed_vid",
            publishDate = "منذ ساعتين"
        )
        val retriedCalls = mutableListOf<Pair<String, Boolean>>()
        val cancelledCalls = mutableListOf<String>()

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = listOf(failedVideo),
                    allSongs = listOf(matchingSong),
                    selectedTopTab = 0,
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onRetryDownloadId = { id, renew -> retriedCalls += (id to renew) },
                    onCancelDownloadId = { id -> cancelledCalls += id },
                    onGoToHome = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Publish time is shown beside Failed badge in canonical "قبل ..." relative format
        composeRule.onNodeWithTag("download_publish_time_dl_failed_vid", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("قبل ساعتين", useUnmergedTree = true).assertIsDisplayed()

        // Buttons should NOT clutter the card outside the Options menu
        composeRule.onNodeWithTag("download_retry_dl_failed_vid").assertDoesNotExist()
        composeRule.onNodeWithTag("download_renew_dl_failed_vid").assertDoesNotExist()
        composeRule.onNodeWithTag("download_cancel_dl_failed_vid").assertDoesNotExist()

        // Open Options menu -> Retry, Renew Link, and Cancel are present and functional
        composeRule.onNodeWithTag("download_options_dl_failed_vid").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_options_menu_dl_failed_vid").assertIsDisplayed()
        composeRule.onNodeWithTag("download_retry_dl_failed_vid").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("download_options_dl_failed_vid").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_renew_dl_failed_vid").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("download_options_dl_failed_vid").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_cancel_dl_failed_vid").assertIsDisplayed().performClick()

        assertTrue(retriedCalls == listOf("dl_failed_vid" to false, "dl_failed_vid" to true))
        assertTrue(cancelledCalls == listOf("dl_failed_vid"))
    }

    @Test
    fun topBar_searchExpandsInlineInSameToolbarRow() {
        val expandedState = mutableStateOf(false)
        composeRule.setContent {
            RahmaRiadTheme {
                YouTubeTopBar(
                    unreadNotificationsCount = 0,
                    isSearchExpanded = expandedState.value,
                    searchQuery = "",
                    onSearchToggleClick = { expandedState.value = !expandedState.value },
                    onCloseSearch = { expandedState.value = false },
                    onSearchQueryChange = {},
                    onSearchSubmit = {},
                    onNotificationClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_bar_search_button").performClick()
        composeRule.waitForIdle()
        val containerBounds = composeRule.onNodeWithTag("top_expanded_search_container").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val inputBounds = composeRule.onNodeWithTag("top_search_input").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(inputBounds.left >= containerBounds.left - 2f && inputBounds.right <= containerBounds.right + 2f)
    }

    @Test
    fun overflowSheet_supportsResumePlaybackToggleAndRedownloadConfirmDialog() {
        val upNext1 = sampleSong().copy(id = "next_1", arabicTitle = "فيديو شبكي 1")
        val upNext2 = sampleSong().copy(id = "next_2", arabicTitle = "فيديو شبكي 2")
        val resumeState = mutableStateOf(true)
        val gridState = mutableStateOf(false)

        val deletedDownload = mutableStateOf(false)
        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 0,
                    durationSeconds = 185,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    upNextSongs = listOf(upNext1, upNext2),
                    isDownloaded = true,
                    rememberPlaybackPosition = resumeState.value,
                    onToggleRememberPlaybackPosition = { resumeState.value = it },
                    isUpNextGridView = gridState.value,
                    onToggleUpNextGridView = { gridState.value = it },
                    onClose = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onPlayNext = {},
                    onPlayPrevious = {},
                    onCycleSpeed = {},
                    onToggleLoop = {},
                    onToggleLyrics = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    onDeleteDownloadedSong = { deletedDownload.value = true },
                    onSelectUpNextSong = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_content_list").performScrollToNode(hasTestTag("player_comments_card"))
        composeRule.onNodeWithTag("player_download_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("player_download_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("delete_download_confirm_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("هل تريد حذف هذا الفيديو من التنزيلات؟", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("delete_download_confirm_yes").performClick()
        composeRule.waitForIdle()
        assertTrue(deletedDownload.value)

        // Reopen overflow -> verify Download is NOT in overflow sheet, toggle Resume Playback & switch Up-Next layout to Grid
        composeRule.onNodeWithTag("player_more_options_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overflow_sheet_download").assertDoesNotExist()
        composeRule.onNodeWithTag("overflow_sheet_resume_playback").performScrollTo().performClick()
        assertFalse(resumeState.value)

        composeRule.onNodeWithTag("overflow_sheet_upnext_layout").performScrollTo().performClick()
        assertTrue(gridState.value)
        composeRule.waitForIdle()

        // Grid card is now rendered below Comments in the player list
        composeRule.onNodeWithTag("player_content_list").performScrollToNode(hasTestTag("upnext_grid_card_next_1"))
        composeRule.onNodeWithTag("upnext_grid_card_next_1").assertIsDisplayed()
    }

    @Test
    fun volumeBrightnessGestures_doNotTriggerWhenNotFullscreen() {
        var minimizeTriggered = false

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = true,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 10,
                    durationSeconds = 185,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    gestureControlsEnabled = true,
                    onClose = { minimizeTriggered = true },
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
        composeRule.onNodeWithTag("player_video_box").performTouchInput {
            down(Offset(centerX, top + height * 0.2f))
            repeat(8) {
                moveBy(Offset(0f, height * 0.08f))
                advanceEventTime(16L)
            }
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_gesture_hud_volume").assertDoesNotExist()
        composeRule.onNodeWithTag("player_gesture_hud_brightness").assertDoesNotExist()
        assertTrue("Inline drag down should still minimize even with gesture setting enabled", minimizeTriggered)
    }

    @Test
    fun localFolderChannel_showsOnlyVideosAndShortsTabsWithoutPlaylistsOrYoutubeLink() {
        val localVideo = Song(
            id = "loc_v_1",
            title = "Local Clip",
            arabicTitle = "مقطع محلي طويل",
            durationSeconds = 95,
            durationFormatted = "1:35",
            localFilePath = "/storage/emulated/0/SnapTube Video/long.mp4",
            channelId = "local_folder_SnapTube Video",
            sourcePlatform = "SnapTube Video",
            isShort = false
        )
        val localShort = Song(
            id = "loc_s_1",
            title = "Local Short",
            arabicTitle = "مقطع محلي قصير",
            durationSeconds = 18,
            durationFormatted = "0:18",
            localFilePath = "/storage/emulated/0/SnapTube Video/short.mp4",
            channelId = "local_folder_SnapTube Video",
            sourcePlatform = "SnapTube Video",
            isShort = true,
            widthPx = 720,
            heightPx = 1280
        )

        composeRule.setContent {
            RahmaRiadTheme {
                ChannelScreen(
                    channelState = ChannelUiState(
                        isLocalFolderChannel = true,
                        channelId = "local_folder_SnapTube Video",
                        channelTitle = "SnapTube Video",
                        videos = listOf(localVideo),
                        reels = listOf(localShort)
                    ),
                    isSubscribed = true,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    savedPlaylistIds = emptySet(),
                    onToggleSubscribe = {},
                    onSelectTab = {},
                    onSongClick = {},
                    onOpenShort = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    onOpenPlaylist = {},
                    onClosePlaylistDetail = {},
                    onPlayPlaylist = {},
                    onSavePlaylistToMyPlaylists = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("channel_tab_videos").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_tab_reels").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_tab_playlists").assertDoesNotExist()
        composeRule.onNodeWithTag("channel_external_link_button").assertDoesNotExist()
        composeRule.onAllNodesWithText("SnapTube Video", useUnmergedTree = true)[0].assertIsDisplayed()
    }

    @Test
    fun portraitShortsRoutingSetting_defaultsOnAndExposesThreeSourceSubToggles() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        initTestFirebase(app)
        SettingsManager(app).resetToDefaults()
        val settingsState = mutableStateOf(AppSettings())

        assertTrue(settingsState.value.openPortraitVideosInShorts)

        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = settingsState.value,
                    localFiles = emptyList(),
                    authUser = null,
                    onSaveAllSettings = { updated -> settingsState.value = updated },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("accordion_shorts_customization").assertDoesNotExist()
        assertTrue(settingsState.value.showShortsSearchButton)
        assertTrue(settingsState.value.showShortsAutoScrollButton)
        assertTrue(settingsState.value.showShortsHideControlsButton)
    }

    @Test
    fun shortsScreen_showsNumericCountsOnlyWhenAvailableAndEmitsResumePositionMs() {
        var passedPosMs = -1L
        val reelWithNumericCounts = RahmaReel(
            id = "r_pos_1",
            title = "شورتس اختبار الموضع",
            sourceUrl = "https://www.youtube.com/shorts/pos123",
            youtubeVideoId = "pos123",
            likesCountText = "125 ألف",
            dislikesCountText = "42"
        )
        val reelWithoutNumericCounts = RahmaReel(
            id = "r_pos_2",
            title = "شورتس بدون أرقام",
            sourceUrl = "https://www.youtube.com/shorts/pos456",
            youtubeVideoId = "pos456",
            likesCountText = "إعجاب",
            dislikesCountText = ""
        )
        val activeReels = mutableStateOf(listOf(reelWithNumericCounts))

        composeRule.setContent {
            RahmaRiadTheme {
                ShortsScreen(
                    reels = activeReels.value,
                    observeComments = { flowOf(emptyList()) },
                    onPlayInInternalPlayer = { _, posMs -> passedPosMs = posMs }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_app_logo_r_pos_1").assertDoesNotExist()
        // Comments, Share, 3-Dots Options must be icon-only (zero Text nodes inside)
        listOf(
            "reel_comments_button_r_pos_1",
            "reel_share_button_r_pos_1",
            "shorts_more_options_button_r_pos_1"
        ).forEach { tag ->
            val node = composeRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .fetchSemanticsNode()
            val textEntries = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }
            assertTrue("Expected icon-only button for $tag but found text: $textEntries", textEntries.isEmpty())
        }

        // Favorite & Dislike buttons show numeric counts when available
        val favNode = composeRule.onNodeWithTag("reel_favorite_button_r_pos_1")
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val favText = favNode.config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString("")
        assertEquals("125 ألف", favText)

        val dislikeNode = composeRule.onNodeWithTag("reel_dislike_button_r_pos_1")
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val dislikeText = dislikeNode.config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString("")
        assertEquals("42", dislikeText)

        // Open 3-dots Options sheet -> verify Download, Most Replayed, Auto-Scroll, and Play
        composeRule.onNodeWithTag("shorts_more_options_button_r_pos_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_options_sheet_r_pos_1").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_option_download_r_pos_1").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_most_replayed_button").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_auto_scroll_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("reel_play_in_player_button_r_pos_1").performClick()
        assertTrue("Expected non-negative resume position ms", passedPosMs >= 0L)

        // When no numeric counts exist (or fallback word "إعجاب"), both Favorite and Dislike become icon-only
        activeReels.value = listOf(reelWithoutNumericCounts)
        composeRule.waitForIdle()
        listOf("reel_favorite_button_r_pos_2", "reel_dislike_button_r_pos_2").forEach { tag ->
            val node = composeRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .fetchSemanticsNode()
            val textEntries = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }
            assertTrue("Expected no text when count unavailable for $tag, got: $textEntries", textEntries.isEmpty())
        }
    }

    @Test
    fun mainViewModel_routesPortraitVideoAccordingToSettingsAndTogglesLocalFolderSub() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        initTestFirebase(app)
        SettingsManager(app).resetToDefaults()
        val vm = MainViewModel(app)

        val portraitLocal = Song(
            id = "local_portrait_1",
            title = "clip.mp4",
            arabicTitle = "clip.mp4",
            category = SongCategory.LOCAL_MEDIA,
            durationSeconds = 20,
            durationFormatted = "0:20",
            localFilePath = "/storage/emulated/0/SnapTube Video/clip.mp4",
            sourcePlatform = "SnapTube Video",
            channelId = "local_folder_SnapTube Video",
            channelHandle = "SnapTube Video",
            mediaType = "VIDEO",
            isUserImported = true,
            widthPx = 720,
            heightPx = 1280
        )

        assertTrue(vm.shouldOpenPortraitVideoInShorts(portraitLocal, PortraitVideoSource.LOCAL_FILES))

        vm.updateOpenPortraitVideosInShorts(false)
        assertFalse(vm.shouldOpenPortraitVideoInShorts(portraitLocal, PortraitVideoSource.LOCAL_FILES))

        vm.updateOpenPortraitVideosInShorts(true)
        vm.updateOpenPortraitInShortsLocalFiles(false)
        assertFalse(vm.shouldOpenPortraitVideoInShorts(portraitLocal, PortraitVideoSource.LOCAL_FILES))
        assertTrue(vm.shouldOpenPortraitVideoInShorts(portraitLocal, PortraitVideoSource.HOME))

        // Local folder subscription persistence
        assertFalse(vm.isChannelSubscribed(portraitLocal))
        vm.toggleChannelSubscription(portraitLocal)
        assertTrue(vm.isChannelSubscribed(portraitLocal))
    }

    @Test
    fun rahmaCatalog_formatsRelativePublishDatesAcrossDaysWeeksMonthsYears() {
        val now = 1_800_000_000_000L
        assertEquals("قبل لحظات", RahmaCatalog.formatRelativePublishTime("", timestampMs = now - 20_000L, nowMillis = now))
        assertEquals("قبل يوم", RahmaCatalog.formatRelativePublishTime("", timestampMs = now - 86_400_000L, nowMillis = now))
        assertEquals("قبل أسبوع", RahmaCatalog.formatRelativePublishTime("", timestampMs = now - 8L * 86_400_000L, nowMillis = now))
        assertEquals("قبل شهر", RahmaCatalog.formatRelativePublishTime("", timestampMs = now - 35L * 86_400_000L, nowMillis = now))
        assertEquals("قبل سنة", RahmaCatalog.formatRelativePublishTime("", timestampMs = now - 400L * 86_400_000L, nowMillis = now))
        assertEquals("قبل 3 أيام", RahmaCatalog.formatRelativePublishTime("منذ 3 أيام", nowMillis = now))
        assertEquals("قبل أسبوعين", RahmaCatalog.formatRelativePublishTime("2 weeks ago", nowMillis = now))
    }

    @Test
    fun videoPlayerAndShorts_displayRelativePublishTimeBesideDuration() {
        val song = sampleSong().copy(
            id = "player_rel_1",
            durationSeconds = 185,
            durationFormatted = "3:05",
            publishDate = "منذ أسبوع"
        )
        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = song,
                    exoPlayer = null,
                    isPlaying = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 15,
                    durationSeconds = 185,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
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
        composeRule.onNodeWithTag("player_duration_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("player_publish_time_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onAllNodesWithText("قبل أسبوع", useUnmergedTree = true)[0].assertIsDisplayed()
    }

    @Test
    fun shortsScreen_displaysRelativePublishTimeBesideDuration() {
        val reel = RahmaReel(
            id = "reel_rel_1",
            title = "شورتس تاريخ نسبي",
            sourceUrl = "https://www.youtube.com/shorts/rel123",
            youtubeVideoId = "rel123",
            dateText = "منذ شهر"
        )
        composeRule.setContent {
            RahmaRiadTheme {
                ShortsScreen(
                    reels = listOf(reel),
                    observeComments = { flowOf(emptyList()) }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_duration_badge_reel_rel_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_publish_time_reel_rel_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onAllNodesWithText("• قبل شهر", useUnmergedTree = true)[0].assertIsDisplayed()
    }

    @Test
    fun smoothScrollChrome_revealsBottomBarProgressivelyOnDownwardScroll() {
        val chromeState = SmoothScrollChromeState()
        chromeState.updateBottomBarMaxPx(100f)

        // Scrolling content further down (finger up, deltaY < 0) hides bottom bar progressively
        chromeState.onPostScrollMovement(-60f, nowMs = 1_000L)
        assertEquals(60f, chromeState.effectiveBottomCollapsePx, 0.01f)
        chromeState.onPostScrollMovement(-40f, nowMs = 1_020L)
        assertEquals(100f, chromeState.effectiveBottomCollapsePx, 0.01f)

        // Scrolling downward (finger down, deltaY > 0) reveals bottom bar progressively pixel-by-pixel
        chromeState.onPostScrollMovement(35f, nowMs = 1_050L)
        assertEquals(65f, chromeState.effectiveBottomCollapsePx, 0.01f)
        chromeState.onPostScrollMovement(65f, nowMs = 1_080L)
        assertEquals(0f, chromeState.effectiveBottomCollapsePx, 0.01f)

        // End-to-end Compose touch drag verification
        lateinit var uiState: SmoothScrollChromeState
        composeRule.setContent {
            RahmaRiadTheme {
                val state = rememberSmoothScrollChromeState()
                uiState = state
                val conn = rememberSmoothScrollChromeNestedConnection(state)
                Scaffold(
                    bottomBar = {
                        CollapsibleBottomChrome(
                            collapsePx = { state.effectiveBottomCollapsePx },
                            onMeasuredHeightPx = state::updateBottomBarMaxPx
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("test_progressive_bottom_bar")
                            ) {
                                Text("شريط أسفل")
                            }
                        }
                    }
                ) { innerPadding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .nestedScroll(conn)
                            .testTag("test_progressive_scroll_list")
                    ) {
                        items(40) { idx ->
                            Text(
                                text = "Row $idx",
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

        // Swipe up -> collapses bottom bar
        composeRule.onNodeWithTag("test_progressive_scroll_list").performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + (height * 0.25f))
        }
        composeRule.mainClock.advanceTimeBy(150L)
        val collapsedAfterUp = uiState.effectiveBottomCollapsePx
        assertTrue("Expected bottom bar collapsed after swipeUp", collapsedAfterUp > 0f)

        // Swipe down -> progressively reduces collapse (reveals bottom bar interactively)
        composeRule.onNodeWithTag("test_progressive_scroll_list").performTouchInput {
            swipeDown(startY = top + (height * 0.2f), endY = bottom * 0.85f)
        }
        composeRule.mainClock.advanceTimeBy(150L)
        assertTrue(
            "Expected bottom bar collapse to decrease after downward scroll (was $collapsedAfterUp, now ${uiState.effectiveBottomCollapsePx})",
            uiState.effectiveBottomCollapsePx < collapsedAfterUp
        )
        composeRule.mainClock.autoAdvance = true
    }

    @Test
    fun playbackNotificationIntent_routesDirectlyToExpandedVideoPlayer() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        initTestFirebase(app)
        SettingsManager(app).resetToDefaults()

        val vm = MainViewModel(app)
        val song = sampleSong().copy(id = "notif_playing_song")
        vm.playSong(song, expandPlayer = false)
        assertFalse(vm.playerState.value.isExpanded)

        vm.openCurrentlyPlayingInPlayer()
        assertTrue(vm.playerState.value.isExpanded)
        assertEquals("notif_playing_song", vm.playerState.value.currentSong?.id)

        // Also verify MainActivity notification intent launch routes via EXTRA_OPEN_NOW_PLAYING_PLAYER without crashing
        val launchIntent = Intent(app, MainActivity::class.java).apply {
            action = RahmaPlaybackService.ACTION_OPEN_NOW_PLAYING_PLAYER
            putExtra(RahmaPlaybackService.EXTRA_OPEN_NOW_PLAYING_PLAYER, true)
        }
        val controller = Robolectric.buildActivity(MainActivity::class.java, launchIntent).create()
        assertTrue(controller.get().intent.action == RahmaPlaybackService.ACTION_OPEN_NOW_PLAYING_PLAYER)
    }

    @Test
    fun topBar_ordersFavoritesBluetoothPlaylistsSubscriptions_andPlaylistsOpensAsDialog() {
        val showPlaylistsPopup = mutableStateOf(false)
        val playlists = listOf(
            PlaylistEntity(id = "pl_win_1", name = "مختارات الصباح", description = "هادئة")
        )

        composeRule.setContent {
            RahmaRiadTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    YouTubeTopBar(
                        unreadNotificationsCount = 1,
                        subscriptionsCount = 2,
                        favoritesCount = 3,
                        playlistsCount = 1,
                        onNotificationClick = {},
                        onPlaylistsClick = { showPlaylistsPopup.value = true }
                    )
                    if (showPlaylistsPopup.value) {
                        PlaylistsPopupDialog(
                            playlists = playlists,
                            playlistItems = emptyList(),
                            allSongs = listOf(sampleSong()),
                            onCreatePlaylist = { _, _ -> },
                            onDeletePlaylist = {},
                            onRemoveSongFromPlaylist = { _, _ -> },
                            onPlayPlaylist = {},
                            onPlaySong = {},
                            onDismiss = { showPlaylistsPopup.value = false }
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val favBounds = composeRule.onNodeWithTag("top_bar_favorites_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val btBounds = composeRule.onNodeWithTag("top_bar_bluetooth_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val plBounds = composeRule.onNodeWithTag("top_bar_playlists_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val subsBounds = composeRule.onNodeWithTag("top_bar_subscriptions_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val searchBounds = composeRule.onNodeWithTag("top_bar_search_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val notifBounds = composeRule.onNodeWithTag("notifications_bell_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot

        // Requested order (left -> right): Search -> Favorites -> Bluetooth -> Subscriptions -> Notifications -> Playlists
        assertTrue(
            "Expected order Search < Favorites < Bluetooth < Subscriptions < Notifications < Playlists, got lefts: " +
                "search=${searchBounds.left}, fav=${favBounds.left}, bt=${btBounds.left}, subs=${subsBounds.left}, notif=${notifBounds.left}, pl=${plBounds.left}",
            searchBounds.left < favBounds.left &&
                favBounds.left < btBounds.left &&
                btBounds.left < subsBounds.left &&
                subsBounds.left < notifBounds.left &&
                notifBounds.left < plBounds.left
        )

        composeRule.onNodeWithTag("top_bar_playlists_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlists_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("مختارات الصباح", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("playlists_dialog_close_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlists_dialog").assertDoesNotExist()
    }

    @Test
    fun playerActionButtons_areIconOnlyForShareSaveFeatured_andNumericOnlyForLikeDislike() {
        val currentSong = mutableStateOf(
            Song(
                id = "player_actions_test_1",
                title = "اختبار أزرار المشغل",
                arabicTitle = "اختبار أزرار المشغل",
                youtubeVideoId = "vid_actions_1",
                likesCount = "142 ألف",
                dislikesCount = "85",
                viewsCount = "1M مشاهدة",
                durationFormatted = "3:45",
                publishDate = "قبل يومين",
                isFeatured = true
            )
        )

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = currentSong.value,
                    exoPlayer = null,
                    isPlaying = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 0,
                    durationSeconds = 225,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = true,
                    isDisliked = false,
                    onClose = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onPlayNext = {},
                    onPlayPrevious = {},
                    onToggleVideoAudio = {},
                    onCycleSpeed = {},
                    onToggleLoop = {},
                    onToggleLyrics = {},
                    onFavoriteToggle = {},
                    onDislike = {},
                    onToggleFeatured = {},
                    onDownloadClick = {},
                    onSelectUpNextSong = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_content_list")
            .performScrollToNode(hasTestTag("player_actions_row"))
        composeRule.waitForIdle()

        // Share, Save, Featured, and More buttons must be icon-only (no Text labels)
        listOf(
            "player_share_button",
            "player_download_button",
            "player_add_playlist_button",
            "player_toggle_featured_button",
            "player_more_options_button"
        ).forEach { tag ->
            val node = composeRule.onNodeWithTag(tag)
                .performScrollTo()
                .assertIsDisplayed()
                .fetchSemanticsNode()
            val textEntries = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }
            assertTrue("Expected icon-only button for $tag but found text: $textEntries", textEntries.isEmpty())
        }

        // Like and Dislike show numeric counts when provided
        val likeTextWithCount = composeRule.onNodeWithTag("player_favorite_button")
            .performScrollTo()
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .config.getOrElse(SemanticsProperties.Text) { emptyList() }
            .joinToString("")
        assertEquals("142 ألف", likeTextWithCount)

        val dislikeTextWithCount = composeRule.onNodeWithTag("player_dislike_button")
            .performScrollTo()
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .config.getOrElse(SemanticsProperties.Text) { emptyList() }
            .joinToString("")
        assertEquals("85", dislikeTextWithCount)

        // When counts are absent or non-numeric (e.g., folder names / empty), both become icon-only
        currentSong.value = currentSong.value.copy(likesCount = "Download", dislikesCount = "")
        composeRule.waitForIdle()

        listOf("player_favorite_button", "player_dislike_button").forEach { tag ->
            val node = composeRule.onNodeWithTag(tag)
                .performScrollTo()
                .assertIsDisplayed()
                .fetchSemanticsNode()
            val textEntries = node.config.getOrElse(SemanticsProperties.Text) { emptyList() }
            assertTrue("Expected icon-only when numeric count missing for $tag, got: $textEntries", textEntries.isEmpty())
        }
    }

    @Test
    fun mainViewModel_toggleFavorite_doesNotShowFavoriteAddedOrRemovedMessage() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        initTestFirebase(app)
        SettingsManager(app).resetToDefaults()
        val vm = MainViewModel(app)
        val song = sampleSong().copy(id = "fav_silent_1")

        vm.toggleFavorite(song)
        Thread.sleep(250)
        val msgAfterAdd = vm.uiState.value.snackbarMessage.orEmpty()
        assertFalse("Unexpected favorite add snackbar message: $msgAfterAdd", msgAfterAdd.contains("المفضلة"))

        vm.toggleFavorite(song)
        Thread.sleep(250)
        val msgAfterRemove = vm.uiState.value.snackbarMessage.orEmpty()
        assertFalse("Unexpected favorite remove snackbar message: $msgAfterRemove", msgAfterRemove.contains("المفضلة"))
    }

    @Test
    fun persistedViewModes_surviveFreshSettingsManagerReload() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val sm1 = SettingsManager(app)
        sm1.resetToDefaults()

        sm1.updateChannelVideoLayoutMode(ChannelVideoLayoutMode.GRID)
        sm1.updateChannelVideoSortMode(ChannelVideoSortMode.POPULAR)
        sm1.updateChannelPlaylistLayoutMode(ChannelVideoLayoutMode.GRID)
        sm1.updateChannelPlaylistSortMode(ChannelVideoSortMode.OLDEST)
        sm1.updatePlaylistsLayoutMode(ChannelVideoLayoutMode.GRID)
        sm1.updatePlaylistsSortMode(ChannelVideoSortMode.OLDEST)
        sm1.updateFavoritesGridView(true)
        sm1.updateFavoritesSortNewestFirst(false)
        sm1.updateLibraryMediaFilterName("AUDIO_ONLY")
        sm1.updateLibrarySortNewestFirst(false)
        sm1.updateHomeSortOption(SongSortOption.MOST_VIEWED)
        sm1.updateHomeShowShortClips(true)
        sm1.updateSearchIsGridView(true)
        sm1.updatePlayerCaptionsEnabled(true)
        sm1.updateShortsAutoScrollEnabled(true)
        sm1.updateQuality(PreferredQuality.LOW_360)

        val reloaded = SettingsManager(app).settings.value
        assertEquals(ChannelVideoLayoutMode.GRID, reloaded.channelVideoLayoutMode)
        assertEquals(ChannelVideoSortMode.POPULAR, reloaded.channelVideoSortMode)
        assertEquals(ChannelVideoLayoutMode.GRID, reloaded.channelPlaylistLayoutMode)
        assertEquals(ChannelVideoSortMode.OLDEST, reloaded.channelPlaylistSortMode)
        assertEquals(ChannelVideoLayoutMode.GRID, reloaded.playlistsLayoutMode)
        assertEquals(ChannelVideoSortMode.OLDEST, reloaded.playlistsSortMode)
        assertTrue(reloaded.isFavoritesGridView)
        assertFalse(reloaded.favoritesSortNewestFirst)
        assertEquals("AUDIO_ONLY", reloaded.libraryMediaFilterName)
        assertFalse(reloaded.librarySortNewestFirst)
        assertEquals(SongSortOption.MOST_VIEWED, reloaded.homeSortOption)
        assertTrue(reloaded.homeShowShortClips)
        assertTrue(reloaded.searchIsGridView)
        assertTrue(reloaded.playerCaptionsEnabled)
        assertTrue(reloaded.shortsAutoScrollEnabled)
        assertEquals(PreferredQuality.LOW_360, reloaded.preferredQuality)
    }

    @Test
    fun readNotifications_doNotRepeatWhenMarkedRead() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dao = AppDatabase.getDatabase(app).appDao()
        val notif = NotificationEntity(
            id = "notif_no_repeat_1",
            songId = "song_1",
            title = "إصدار جديد",
            message = "تفاصيل",
            timestamp = "الآن",
            isRead = false,
            isNewRelease = true
        )
        dao.insertNotification(notif)
        dao.markNotificationAsRead("notif_no_repeat_1")
        SettingsManager.markNotificationIdRead(app, "notif_no_repeat_1")

        // Attempting to re-insert the same notification must keep it read (OnConflictStrategy.IGNORE)
        dao.insertNotification(notif.copy(isRead = false))
        val stored = dao.getNotificationById("notif_no_repeat_1")
        assertTrue(stored?.isRead == true)
        assertTrue(SettingsManager.isNotificationIdRead(app, "notif_no_repeat_1"))
    }

    @Test
    fun homeScreen_offlineStateShowsMessageAndThreeActionButtons() {
        var refreshClicked = false
        var libraryClicked = false
        var localClicked = false

        composeRule.setContent {
            RahmaRiadTheme {
                HomeScreen(
                    allSongs = emptyList(),
                    songs = emptyList(),
                    reels = emptyList(),
                    isLoadingFeed = false,
                    selectedCategory = SongCategory.ALL,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = null,
                    activeDownloadProgress = 0,
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    onRefreshFeed = { refreshClicked = true },
                    isOffline = true,
                    onGoToLibrary = { libraryClicked = true },
                    onGoToLocalFiles = { localClicked = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_offline_card").assertIsDisplayed()
        composeRule.onNodeWithText("لا يوجد اتصال بالإنترنت", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("offline_refresh_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("offline_library_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("offline_local_files_button").assertIsDisplayed().performClick()
        assertTrue(refreshClicked)
        assertTrue(libraryClicked)
        assertTrue(localClicked)
    }

    @Test
    fun youtubePlayer_dragTransitionShowsDragPreviewWithoutHidingPlayerRoot() {
        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = true,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 15,
                    durationSeconds = 185,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    isDragTransitionActive = true,
                    onClose = {},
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
        composeRule.onNodeWithTag("player_video_box").assertIsDisplayed()
    }

    @Test
    fun downloadFolderManager_createsAppFolderWithVideoAndAudioSubfolders_andHandlesPlayableUris() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val tempRoot = kotlin.io.path.createTempDirectory("mrtubi_dl_root").toFile()
        try {
            val appName = com.example.data.DownloadFolderManager.resolveAppFolderName(context)
            assertTrue(appName.isNotBlank())

            val (appDir, videoDir, audioDir) = com.example.data.DownloadFolderManager.ensureFolderStructureOnFileSystem(
                rootDir = tempRoot,
                appFolderName = appName
            )
            assertTrue(appDir.exists() && appDir.isDirectory)
            assertEquals(appName, appDir.name)
            assertTrue(videoDir.exists() && videoDir.isDirectory)
            assertEquals(com.example.data.DownloadFolderManager.VIDEO_SUBFOLDER_NAME, videoDir.name)
            assertTrue(audioDir.exists() && audioDir.isDirectory)
            assertEquals(com.example.data.DownloadFolderManager.AUDIO_SUBFOLDER_NAME, audioDir.name)

            val contentUri = "content://com.android.externalstorage.documents/tree/primary%3ADownload/document/123"
            assertTrue(com.example.data.DownloadFolderManager.isContentUri(contentUri))
            assertEquals(contentUri, com.example.data.DownloadFolderManager.toPlayableUriString(contentUri))
            assertFalse(com.example.data.DownloadFolderManager.toPlayableUriString(contentUri).startsWith("file://"))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun settingsManager_persistsCustomDownloadFolderAcrossReload() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val sm = SettingsManager(context)
        sm.resetToDefaults()

        val treeUri = "content://com.android.externalstorage.documents/tree/primary%3ADownloads"
        val folderName = "Downloads / ✪Mr. Tubi"
        sm.setCustomDownloadFolder(treeUri = treeUri, folderName = folderName, switchToCustom = true)

        val reloaded = SettingsManager(context).settings.value
        assertEquals(com.example.model.DownloadStorageLocation.CUSTOM_FOLDER, reloaded.downloadStorageLocation)
        assertEquals(treeUri, reloaded.customDownloadTreeUri)
        assertEquals(folderName, reloaded.customDownloadFolderName)

        sm.resetToDefaults()
    }

    @Test
    fun downloadOptions_keepsFolderPickerOnlyInDownloadSettings_andNotInPlayerSheetOrDownloadDialog() {
        val showPlayerSheet = mutableStateOf(false)
        composeRule.setContent {
            RahmaRiadTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!showPlayerSheet.value) {
                        com.example.ui.components.LibraryDownloadSettingsDialog(
                            settings = AppSettings(
                                downloadStorageLocation = com.example.model.DownloadStorageLocation.CUSTOM_FOLDER,
                                customDownloadTreeUri = "content://tree/demo",
                                customDownloadFolderName = "Downloads / ✪Mr. Tubi"
                            ),
                            downloadsStorageSizeFormatted = "12 MB",
                            customTheme = com.example.ui.theme.LocalCustomTheme.current,
                            accentColor = com.example.ui.theme.SkyBlue,
                            onUpdateSettings = {},
                            onPickDownloadFolder = {},
                            onClearAllDownloads = {},
                            onDismiss = { showPlayerSheet.value = true }
                        )
                    } else {
                        com.example.ui.components.PlayerDownloadFormatSheet(
                            customTheme = com.example.ui.theme.LocalCustomTheme.current,
                            defaultDownloadType = "ASK",
                            onDismiss = {},
                            onDownloadNow = {},
                            onChangeDefaultDownloadType = {}
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_settings_custom_folder_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_settings_pick_folder_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_settings_audio_quality_medium").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Downloads / ✪Mr. Tubi (الفيديو • الصوت)", substring = true, useUnmergedTree = true).assertIsDisplayed()

        // Switch to PlayerDownloadFormatSheet and verify folder picker is NOT shown there
        composeRule.onNodeWithTag("download_settings_close").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_download_pick_folder_button").assertDoesNotExist()
        composeRule.onNodeWithText("مكان التنزيلات:", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("download_sheet_video_quality_medium").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_sheet_audio_quality_low").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_format_sheet_remember_checkbox").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun downloadDialog_showsVideoAudioAndQualityOptions_remembersSelection_andHidesStorageLocation() {
        var savedType: String? = null
        var savedVideoQ: PreferredQuality? = null
        var savedAudioQ: AudioDownloadQuality? = null
        var confirmedType: DownloadType? = null
        var confirmedVideoQ: PreferredQuality? = null
        var confirmedAudioQ: AudioDownloadQuality? = null

        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.components.DownloadDialog(
                    song = Song(
                        id = "short_1",
                        title = "Short Clip",
                        arabicTitle = "مقطع شورتس تجريبي",
                        category = SongCategory.REELS,
                        durationFormatted = "0:45",
                        viewsCount = "1K",
                        isShort = true
                    ),
                    settings = AppSettings(defaultDownloadType = "ASK"),
                    onDismiss = {},
                    onSavePreferences = { type, vq, aq ->
                        savedType = type
                        savedVideoQ = vq
                        savedAudioQ = aq
                    },
                    onConfirmDownload = { _, type, vq, aq ->
                        confirmedType = type
                        confirmedVideoQ = vq
                        confirmedAudioQ = aq
                    }
                )
            }
        }

        composeRule.waitForIdle()
        // Storage location must NOT appear in DownloadDialog
        composeRule.onNodeWithTag("download_dialog_pick_folder_button").assertDoesNotExist()
        composeRule.onNodeWithText("مكان الحفظ:", substring = true, useUnmergedTree = true).assertDoesNotExist()

        // Format, Video Quality, Audio Quality, and Remember checkbox are visible and selectable
        composeRule.onNodeWithTag("download_dialog_type_audio").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("download_dialog_video_quality_medium").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("download_dialog_audio_quality_low").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("download_dialog_remember_checkbox").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("confirm_download_button").performClick()

        assertEquals("AUDIO_ONLY", savedType)
        assertEquals(PreferredQuality.MEDIUM, savedVideoQ)
        assertEquals(AudioDownloadQuality.LOW, savedAudioQ)
        assertEquals(DownloadType.AUDIO_ONLY, confirmedType)
        assertEquals(PreferredQuality.MEDIUM, confirmedVideoQ)
        assertEquals(AudioDownloadQuality.LOW, confirmedAudioQ)
    }

    @Test
    fun playerDownloadButton_rememberedTapDownloadsDirectly_longPressReopensOptionsSheet() {
        var directDownloadCalls = 0
        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.components.YouTubePlayer(
                    song = Song(
                        id = "track_dl_long",
                        title = "Track",
                        arabicTitle = "أغنية تجريبية",
                        category = SongCategory.LATEST,
                        durationFormatted = "3:30",
                        viewsCount = "10K",
                        youtubeVideoId = "dQw4w9WgXcQ"
                    ),
                    exoPlayer = null,
                    isPlaying = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 0,
                    durationSeconds = 210,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    defaultDownloadType = "FULL_VIDEO",
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
                    onToggleFullscreen = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onPlayNext = {},
                    onPlayPrevious = {},
                    onToggleVideoAudio = {},
                    onCycleSpeed = {},
                    onToggleLoop = {},
                    onToggleLyrics = {},
                    onFavoriteToggle = {},
                    onDownloadClick = { directDownloadCalls++ },
                    onSelectUpNextSong = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_content_list").performScrollToNode(hasTestTag("player_comments_card"))
        composeRule.onNodeWithTag("player_download_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, directDownloadCalls)
        composeRule.onNodeWithTag("download_format_sheet").assertDoesNotExist()

        // Long press on player_download_button opens download_format_sheet even when remembered
        composeRule.onNodeWithTag("player_download_button").performTouchInput { longClick() }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_format_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("download_sheet_video_quality_high").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_sheet_audio_quality_medium").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun settingsManager_andAudioQualitySelector_persistAndPickMatchingBitrates() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val sm = SettingsManager(context)
        sm.setAudioDownloadQuality(AudioDownloadQuality.MEDIUM)
        val reloaded = SettingsManager(context).settings.value
        assertEquals(AudioDownloadQuality.MEDIUM, reloaded.audioDownloadQuality)

        val candidates = listOf(
            StreamFormatCandidate(url = "https://cdn.example/64", bitrateBps = 64_000L, mimeType = "audio/mp4"),
            StreamFormatCandidate(url = "https://cdn.example/128", bitrateBps = 128_000L, mimeType = "audio/mp4"),
            StreamFormatCandidate(url = "https://cdn.example/256", bitrateBps = 256_000L, mimeType = "audio/mp4")
        )
        assertEquals(
            "https://cdn.example/256",
            MediaStreamResolver.selectBestAudioCandidate(candidates, true, AudioDownloadQuality.HIGH)?.url
        )
        assertEquals(
            "https://cdn.example/128",
            MediaStreamResolver.selectBestAudioCandidate(candidates, true, AudioDownloadQuality.MEDIUM)?.url
        )
        assertEquals(
            "https://cdn.example/64",
            MediaStreamResolver.selectBestAudioCandidate(candidates, true, AudioDownloadQuality.LOW)?.url
        )

        sm.resetToDefaults()
    }

    @Test
    fun portraitVideos_alwaysOpenInShortsPlayer_includingRotatedDimensionsAndRuntimeDetection() {
        val (rot90W, rot90H) = com.example.data.local.LocalMediaScanner.resolveDisplayDimensions(1920, 1080, 90)
        assertEquals(1080, rot90W)
        assertEquals(1920, rot90H)
        val (rot270W, rot270H) = com.example.data.local.LocalMediaScanner.resolveDisplayDimensions(1920, 1080, 270)
        assertEquals(1080, rot270W)
        assertEquals(1920, rot270H)

        val portraitFromDims = Song(
            id = "portrait_dims_1",
            title = "Portrait Clip",
            arabicTitle = "فيديو طولي",
            mediaType = "VIDEO",
            isShort = false,
            widthPx = rot90W,
            heightPx = rot90H
        )
        assertTrue(portraitFromDims.isPortraitVideo)

        val audioShouldNotBePortrait = portraitFromDims.copy(id = "audio_not_portrait", mediaType = "AUDIO")
        assertFalse(audioShouldNotBePortrait.isPortraitVideo)

        val app = ApplicationProvider.getApplicationContext<Application>()
        initTestFirebase(app)
        SettingsManager(app).resetToDefaults()
        val vm = MainViewModel(app)

        // Default playSong with portrait video -> routes directly into Shorts
        vm.playSong(portraitFromDims)
        assertEquals(com.example.ui.viewmodel.ScreenTab.SHORTS, vm.uiState.value.currentTab)
        assertEquals("portrait_dims_1", vm.uiState.value.targetReelId)
        assertEquals(null, vm.playerState.value.currentSong)

        // Playing a video with unknown dimensions opens standard player, then runtime rotated video size auto-switches to Shorts
        val unknownDimsVideo = sampleSong().copy(id = "runtime_portrait_1", isShort = false, widthPx = 0, heightPx = 0)
        vm.onBottomNavTabSelected(com.example.ui.viewmodel.ScreenTab.HOME)
        vm.playSong(unknownDimsVideo, expandPlayer = true)
        assertEquals("runtime_portrait_1", vm.playerState.value.currentSong?.id)

        vm.handleDetectedVideoSize(widthPx = 1920, heightPx = 1080, unappliedRotationDegrees = 90, currentPositionMs = 2500L)

        assertEquals(com.example.ui.viewmodel.ScreenTab.SHORTS, vm.uiState.value.currentTab)
        assertEquals("runtime_portrait_1", vm.uiState.value.targetReelId)
        assertEquals(2500L, vm.uiState.value.targetReelStartPositionMs)
        assertEquals(null, vm.playerState.value.currentSong)

        // Escape hatch ("تشغيل" inside Shorts options): forceStandardPlayer = true keeps standard player even if portrait
        vm.playSong(portraitFromDims, expandPlayer = true, forceStandardPlayer = true)
        assertEquals("portrait_dims_1", vm.playerState.value.currentSong?.id)
        assertTrue(vm.playerState.value.isExpanded)
        vm.handleDetectedVideoSize(widthPx = 720, heightPx = 1280, unappliedRotationDegrees = 0, currentPositionMs = 1200L)
        assertEquals("portrait_dims_1", vm.playerState.value.currentSong?.id)
    }

    @Test
    fun offlineMode_homeAndSearchShowOnlyDownloadedVideosAndOptionalLocalFiles() = runBlocking {
        val completedVideo = DownloadedMedia(
            id = "dl_vid_offline_1",
            songId = "song_dl_offline_1",
            title = "اختبار فيديو محمل اوفلاين",
            fileSizeFormatted = "18 MB",
            durationFormatted = "2:00",
            downloadType = DownloadType.FULL_VIDEO,
            localFilePath = "/tmp/dl_offline_1.mp4",
            status = DownloadStatus.COMPLETED,
            downloadedAt = 1_700_000_000_000L
        )
        val completedAudioOnly = DownloadedMedia(
            id = "dl_aud_offline_1",
            songId = "song_aud_offline_1",
            title = "اختبار صوت محمل",
            fileSizeFormatted = "4 MB",
            durationFormatted = "3:00",
            downloadType = DownloadType.AUDIO_ONLY,
            localFilePath = "/tmp/dl_aud_1.m4a",
            status = DownloadStatus.COMPLETED,
            downloadedAt = 1_700_000_001_000L
        )
        val failedVideo = completedVideo.copy(
            id = "dl_failed_offline",
            songId = "song_failed_offline",
            title = "فيديو فاشل",
            status = DownloadStatus.FAILED
        )
        val onlineUncachedSong = Song(
            id = "online_only_1",
            title = "Online Only Video",
            arabicTitle = "اختبار فيديو اونلاين غير محمل",
            category = SongCategory.LATEST,
            youtubeVideoId = "onlineVid123",
            mediaType = "VIDEO",
            isVideoAvailable = true
        )
        val mirroredLocalForDownload = com.example.data.local.LocalFileEntity(
            id = "dl_local_dl_vid_offline_1",
            uriString = "file:///tmp/dl_offline_1.mp4",
            displayName = "اختبار فيديو محمل اوفلاين",
            sizeFormatted = "18 MB",
            mimeType = "video/mp4",
            durationFormatted = "2:00",
            mediaType = "VIDEO",
            folderName = "الفيديو",
            folderPath = "/tmp/dl_offline_1.mp4"
        )
        val deviceLocalVideo = com.example.data.local.LocalFileEntity(
            id = "local_device_vid_1",
            uriString = "content://media/external/video/media/901",
            displayName = "اختبار ملف محلي جهاز",
            sizeFormatted = "9 MB",
            mimeType = "video/mp4",
            durationFormatted = "1:05",
            mediaType = "VIDEO",
            folderName = "Camera",
            folderPath = "/storage/emulated/0/DCIM/Camera/local_901.mp4"
        )

        val settingsLocalDisabled = AppSettings(
            showLocalDeviceFiles = true,
            showLocalMediaInHomeFeed = false,
            homeShowShortClips = true
        )
        val offlineWithLocalOff = RahmaCatalog.buildOfflineOnlySongs(
            downloads = listOf(completedVideo, completedAudioOnly, failedVideo),
            channelSongs = listOf(onlineUncachedSong),
            localFiles = listOf(mirroredLocalForDownload, deviceLocalVideo),
            settings = settingsLocalDisabled
        )
        assertEquals(listOf("song_dl_offline_1"), offlineWithLocalOff.map { it.id })

        val settingsLocalEnabled = settingsLocalDisabled.copy(showLocalMediaInHomeFeed = true)
        val offlineWithLocalOn = RahmaCatalog.buildOfflineOnlySongs(
            downloads = listOf(completedVideo, completedAudioOnly, failedVideo),
            channelSongs = listOf(onlineUncachedSong),
            localFiles = listOf(mirroredLocalForDownload, deviceLocalVideo),
            settings = settingsLocalEnabled
        )
        assertEquals(
            listOf("song_dl_offline_1", "local_local_device_vid_1"),
            offlineWithLocalOn.map { it.id }
        )
        assertFalse(offlineWithLocalOn.any { it.id == "online_only_1" || it.id == "song_aud_offline_1" })

        // Verify ViewModel offline pipeline across Home + Search with Room records
        val app = ApplicationProvider.getApplicationContext<Application>()
        initTestFirebase(app)
        val sm = SettingsManager(app)
        sm.resetToDefaults()
        sm.updateShowLocalFiles(false)
        sm.updateShowLocalMediaInHomeFeed(false)

        val dao = AppDatabase.getDatabase(app).appDao()
        dao.clearAllDownloads()
        dao.clearLocalFiles()
        dao.clearCachedChannelMedia()
        dao.insertCachedChannelMedia(
            listOf(
                com.example.data.local.CachedChannelMediaEntity(
                    id = "cached_online_1",
                    title = "اختبار فيديو انترنت مخبأ",
                    videoId = "cachedOnlineYt1",
                    sourceUrl = "https://www.youtube.com/watch?v=cachedOnlineYt1",
                    thumbnailUrl = "https://i.ytimg.com/vi/cachedOnlineYt1/hqdefault.jpg",
                    publishedAt = "منذ يوم",
                    viewsCount = "50K",
                    description = "اختبار",
                    isShort = false,
                    categoryName = SongCategory.LATEST.name
                )
            )
        )
        val offlineVideoFile = java.io.File(java.io.File(app.filesDir, "Video").apply { mkdirs() }, "vm_dl_1.mp4").apply {
            writeBytes(byteArrayOf(0, 0, 0, 24, 102, 116, 121, 112))
        }
        dao.saveDownload(
            com.example.data.local.DownloadEntity(
                downloadId = "vm_dl_1",
                songId = "vm_dl_song_1",
                title = "اختبار تنزيل اوفلاين",
                downloadType = "FULL_VIDEO",
                fileSizeFormatted = "14 MB",
                downloadedAt = 1_700_000_000_000L,
                durationFormatted = "1:30",
                localFilePath = offlineVideoFile.absolutePath,
                status = "COMPLETED",
                youtubeVideoId = "vmDlYt1"
            )
        )
        dao.insertLocalFile(deviceLocalVideo.copy(id = "vm_dev_1", displayName = "اختبار ملف محلي"))

        val vm = MainViewModel(app)
        vm.updateOfflineStatus(true)
        vm.applyAllSettings(
            vm.uiState.value.settings.copy(
                showLocalDeviceFiles = true,
                showLocalMediaInHomeFeed = false,
                showLocalMediaInSearch = false
            )
        )

        val deadline = System.currentTimeMillis() + 8000L
        while (System.currentTimeMillis() < deadline &&
            (!vm.uiState.value.isOffline || vm.uiState.value.songs.none { it.id == "vm_dl_song_1" })
        ) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(vm.uiState.value.isOffline)
        assertEquals(listOf("vm_dl_song_1"), vm.uiState.value.songs.map { it.id })

        vm.triggerSmartSearch("اختبار")
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertFalse(vm.uiState.value.isSearchingOnline)
        assertEquals(listOf("vm_dl_song_1"), vm.uiState.value.searchVideoResults.map { it.id })

        // Enable local media in Search ONLY -> Home still hides local file, Search includes it
        vm.applyAllSettings(
            vm.uiState.value.settings.copy(
                showLocalDeviceFiles = true,
                showLocalMediaInHomeFeed = false,
                showLocalMediaInSearch = true
            )
        )
        val deadlineSearchOnly = System.currentTimeMillis() + 8000L
        while (System.currentTimeMillis() < deadlineSearchOnly &&
            vm.uiState.value.searchVideoResults.none { it.id == "local_vm_dev_1" }
        ) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(listOf("vm_dl_song_1"), vm.uiState.value.songs.map { it.id })
        assertTrue(vm.uiState.value.searchVideoResults.any { it.id == "local_vm_dev_1" })

        // Enable local media in Home + Search -> both downloaded video and local file appear in Home and Search, never online cached item
        vm.applyAllSettings(
            vm.uiState.value.settings.copy(
                showLocalDeviceFiles = true,
                showLocalMediaInHomeFeed = true,
                showLocalMediaInSearch = true
            )
        )
        val deadline2 = System.currentTimeMillis() + 8000L
        while (System.currentTimeMillis() < deadline2 &&
            vm.uiState.value.songs.none { it.id == "local_vm_dev_1" }
        ) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(25)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(vm.uiState.value.songs.any { it.id == "vm_dl_song_1" })
        assertTrue(vm.uiState.value.songs.any { it.id == "local_vm_dev_1" })
        assertFalse(vm.uiState.value.songs.any { it.id == "cached_online_1" })
        assertTrue(vm.uiState.value.searchVideoResults.any { it.id == "local_vm_dev_1" })
        assertFalse(vm.uiState.value.searchVideoResults.any { it.id == "cached_online_1" })

        dao.clearAllDownloads()
        dao.clearLocalFiles()
        dao.clearCachedChannelMedia()
        sm.resetToDefaults()
    }

    @Test
    fun heatmapCurveParser_extractsNormalizedCurveAndPeakAndProvidesAlwaysOnDefault() {
        val heatMarkersPayload = """
            "heatMarkerRenderer":{"heatMarkerIntensityScoreNormalized":0.15,"timeRangeStartMillis":"0"},
            "heatMarkerRenderer":{"timeRangeStartMillis":"15000","heatMarkerIntensityScoreNormalized":0.92},
            "heatMarkerRenderer":{"timeRangeStartMillis":"30000","heatMarkerIntensityScoreNormalized":0.28},
            "heatMarkerRenderer":{"timeRangeStartMillis":"45000","heatMarkerIntensityScoreNormalized":0.54}
        """.trimIndent()
        val parsedHeat = MediaStreamResolver.parseHeatmapData(heatMarkersPayload)
        assertNotNull(parsedHeat)
        assertEquals(48, parsedHeat!!.normalizedIntensities.size)
        assertEquals(15_000L, parsedHeat.peakPositionMs)
        assertTrue(parsedHeat.normalizedIntensities.all { it in 0f..1f })
        assertTrue(parsedHeat.normalizedIntensities.maxOrNull()!! >= 0.85f)
        assertTrue(parsedHeat.normalizedIntensities.minOrNull()!! <= 0.25f)

        val macroPayload = """
            {"startMillis":"0","intensityScoreNormalized":0.18},
            {"startMillis":"20000","intensityScoreNormalized":0.40},
            {"intensityScoreNormalized":0.89,"startMillis":"40000"},
            {"startMillis":"60000","intensityScoreNormalized":0.22}
        """.trimIndent()
        val parsedMacro = MediaStreamResolver.parseHeatmapData(macroPayload)
        assertNotNull(parsedMacro)
        assertEquals(40_000L, parsedMacro!!.peakPositionMs)
        assertEquals(48, parsedMacro.normalizedIntensities.size)

        val baseline = MediaStreamResolver.defaultHeatmapCurve("local_or_unmarked_video")
        assertEquals(48, baseline.size)
        assertTrue(baseline.all { it in 0.05f..0.5f })
    }

    @Test
    fun heatmapGraph_alwaysRendersAboveProgressBarsInPlayerAndShorts_andSeeksOnTap() {
        var seekedSeconds = -1
        val testSong = Song(
            id = "heatmap_song_1",
            title = "اختبار الرسم البياني",
            arabicTitle = "اختبار الرسم البياني",
            youtubeVideoId = "",
            durationSeconds = 200,
            durationFormatted = "3:20"
        )

        val fullscreenState = mutableStateOf(false)
        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = testSong,
                    isPlaying = true,
                    isFullscreen = fullscreenState.value,
                    currentPositionSeconds = 40,
                    durationSeconds = 200,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
                    onTogglePlayPause = {},
                    onSeekTo = { seekedSeconds = it },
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
        val graphNode = composeRule.onNodeWithTag("player_heatmap_graph").assertIsDisplayed()
        val barBounds = composeRule.onNodeWithTag("player_seek_slider").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val graphBounds = graphNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected heatmap graph (${graphBounds.bottom}) to appear above inline progress bar (${barBounds.top})",
            graphBounds.bottom <= barBounds.top + 2f
        )

        // Tap at 75% along the curved heatmap graph -> seeks near 150s out of 200s
        graphNode.performTouchInput {
            click(Offset(width * 0.75f, height * 0.5f))
        }
        composeRule.waitForIdle()
        assertTrue("Expected seek around 150s, got $seekedSeconds", seekedSeconds in 135..165)

        // Verify fullscreen also displays curved heatmap graph above fullscreen seek slider
        fullscreenState.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_fullscreen_heatmap_graph").assertIsDisplayed()
    }

    @Test
    fun shortsHeatmapGraphAndMostReplayedToggle_persistOnAndOffStates() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        initTestFirebase(app)
        val sm = SettingsManager(app)
        sm.resetToDefaults()

        val testReel = RahmaReel(
            id = "reel_heatmap_1",
            title = "اختبار الشورتس",
            sourceUrl = "https://www.youtube.com/shorts/hm123",
            youtubeVideoId = "hm123"
        )
        var lastMostReplayedMode = false
        var lastAutoScrollMode = false

        composeRule.setContent {
            RahmaRiadTheme {
                ShortsScreen(
                    reels = listOf(testReel),
                    initialAutoScrollEnabled = sm.settings.value.shortsAutoScrollEnabled,
                    onAutoScrollChange = { enabled ->
                        lastAutoScrollMode = enabled
                        sm.updateShortsAutoScrollEnabled(enabled)
                    },
                    initialMostReplayedEnabled = sm.settings.value.shortsMostReplayedEnabled,
                    onMostReplayedModeChange = { enabled ->
                        lastMostReplayedMode = enabled
                        sm.updateShortsMostReplayedEnabled(enabled)
                    },
                    observeComments = { flowOf(emptyList()) }
                )
            }
        }

        composeRule.waitForIdle()
        val shortsHeatmapBounds = composeRule.onNodeWithTag("shorts_heatmap_graph_reel_heatmap_1")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val shortsBarBounds = composeRule.onNodeWithTag("shorts_progress_bar_reel_heatmap_1")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Shorts heatmap (${shortsHeatmapBounds.bottom}) directly above progress bar (${shortsBarBounds.top})",
            shortsHeatmapBounds.bottom <= shortsBarBounds.top + 2f
        )

        // Open options sheet -> toggle ON Most Replayed & Auto-Scroll
        composeRule.onNodeWithTag("shorts_more_options_button_reel_heatmap_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_most_replayed_switch", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertIsOff()
        composeRule.onNodeWithTag("shorts_most_replayed_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_most_replayed_switch", useUnmergedTree = true).assertIsOn()
        assertTrue(lastMostReplayedMode)

        composeRule.onNodeWithTag("shorts_auto_scroll_toggle").performClick()
        composeRule.waitForIdle()
        assertTrue(lastAutoScrollMode)

        // Fresh SettingsManager instance must restore both ON states
        val reloadedOn = SettingsManager(app)
        assertTrue(reloadedOn.settings.value.shortsMostReplayedEnabled)
        assertTrue(reloadedOn.settings.value.shortsAutoScrollEnabled)

        // Toggle OFF both -> persist OFF states as well
        composeRule.onNodeWithTag("shorts_most_replayed_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_most_replayed_switch", useUnmergedTree = true).assertIsOff()
        assertFalse(lastMostReplayedMode)

        composeRule.onNodeWithTag("shorts_auto_scroll_toggle").performClick()
        composeRule.waitForIdle()
        assertFalse(lastAutoScrollMode)

        val reloadedOff = SettingsManager(app)
        assertFalse(reloadedOff.settings.value.shortsMostReplayedEnabled)
        assertFalse(reloadedOff.settings.value.shortsAutoScrollEnabled)

        // Peak target helper uses exact peak when known, and 35% fallback when null
        assertEquals(
            42_000L,
            com.example.ui.screens.computeMostReplayedSeekMs(knownMs = 42_000L, durationMs = 120_000L)
        )
        assertEquals(
            35_000L,
            com.example.ui.screens.computeMostReplayedSeekMs(knownMs = null, durationMs = 100_000L)
        )

        sm.resetToDefaults()
    }

    @Test
    fun library_switchesBetweenDownloadedVideosAndDownloadedReels_andPersistsState() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val sm = SettingsManager(app)
        sm.resetToDefaults()

        val regularVideo = DownloadedMedia(
            id = "dl_vid_1",
            songId = "yt_vid_1",
            title = "فيديو عادي منزّل",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "14.2 MB",
            downloadedAt = 2_000L,
            durationFormatted = "4:20",
            localFilePath = "/tmp/dl_vid_1.mp4",
            status = DownloadStatus.COMPLETED,
            progressPercent = 100,
            sourceUrl = "https://www.youtube.com/watch?v=vid0001",
            isShort = false
        )
        val reelByFlag = DownloadedMedia(
            id = "dl_reel_1",
            songId = "yt_reel_flag_1",
            title = "ريلز منزّل بالعلم",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "3.1 MB",
            downloadedAt = 3_000L,
            durationFormatted = "0:32",
            localFilePath = "/tmp/dl_reel_1.mp4",
            status = DownloadStatus.COMPLETED,
            progressPercent = 100,
            sourceUrl = "https://www.youtube.com/watch?v=reel0001",
            isShort = true
        )
        val reelByUrl = DownloadedMedia(
            id = "dl_reel_2",
            songId = "yt_short_url_2",
            title = "شورتس منزّل بالرابط",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "2.4 MB",
            downloadedAt = 2_500L,
            durationFormatted = "شورتس",
            localFilePath = "/tmp/dl_reel_2.mp4",
            status = DownloadStatus.COMPLETED,
            progressPercent = 100,
            sourceUrl = "https://www.youtube.com/shorts/reel0002",
            isShort = false
        )
        val audioOnly = DownloadedMedia(
            id = "dl_aud_1",
            songId = "yt_aud_1",
            title = "صوت منزّل فقط",
            downloadType = DownloadType.AUDIO_ONLY,
            fileSizeFormatted = "4.0 MB",
            downloadedAt = 4_000L,
            durationFormatted = "3:45",
            localFilePath = "/tmp/dl_aud_1.m4a",
            status = DownloadStatus.COMPLETED,
            progressPercent = 100
        )

        var playedSong: Song? = null
        var latestShowReels = sm.settings.value.libraryShowReels

        composeRule.setContent {
            val settingsState = sm.settings.collectAsState()
            androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahmaRiadTheme {
                    DownloadsScreen(
                        downloads = listOf(regularVideo, reelByFlag, reelByUrl, audioOnly),
                        selectedTopTab = 0,
                        isDownloadsGridView = false,
                        settings = settingsState.value,
                        initialMediaFilterName = settingsState.value.libraryMediaFilterName,
                        onMediaFilterChange = { sm.updateLibraryMediaFilterName(it) },
                        initialShowReels = settingsState.value.libraryShowReels,
                        onShowReelsChange = { showReels ->
                            latestShowReels = showReels
                            sm.updateLibraryShowReels(showReels)
                        },
                        onPlayOffline = { playedSong = it },
                        onDeleteDownload = {},
                        onGoToHome = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Verify RTL placement of segmented toggle pill between Search and Account Avatar
        val searchBounds = composeRule.onNodeWithTag("library_search_toggle_button").fetchSemanticsNode().boundsInRoot
        val switcherBounds = composeRule.onNodeWithTag("library_content_type_switcher").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val videosBtnBounds = composeRule.onNodeWithTag("library_filter_videos_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val reelsBtnBounds = composeRule.onNodeWithTag("library_filter_reels_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val accountBounds = composeRule.onNodeWithTag("library_account_avatar_button").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Search (${searchBounds.center.x}) to the right of Switcher (${switcherBounds.center.x}) in RTL",
            searchBounds.center.x > switcherBounds.center.x
        )
        assertTrue(
            "Expected Switcher (${switcherBounds.center.x}) to the right of Account Avatar (${accountBounds.center.x}) in RTL",
            switcherBounds.center.x > accountBounds.center.x
        )
        assertTrue(
            "Expected Videos (${videosBtnBounds.center.x}) to the right of Reels (${reelsBtnBounds.center.x}) in RTL",
            videosBtnBounds.center.x > reelsBtnBounds.center.x
        )

        // Default is Videos: only regularVideo shows, reels & audio are excluded
        assertFalse(latestShowReels)
        composeRule.onNodeWithTag("download_list_card_dl_vid_1").assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_reel_1").assertDoesNotExist()
        composeRule.onNodeWithTag("download_list_card_dl_reel_2").assertDoesNotExist()
        composeRule.onNodeWithTag("download_list_card_dl_aud_1").assertDoesNotExist()
        composeRule.onNodeWithTag("library_downloads_count").assertTextEquals("1")

        // Switch to Reels -> downloaded reels appear, regularVideo & audio hide
        composeRule.onNodeWithTag("library_filter_reels_button").performClick()
        composeRule.waitForIdle()
        assertTrue(latestShowReels)
        assertTrue(SettingsManager(app).settings.value.libraryShowReels)
        composeRule.onNodeWithTag("download_list_card_dl_reel_1").assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_reel_2").assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_vid_1").assertDoesNotExist()
        composeRule.onNodeWithTag("download_list_card_dl_aud_1").assertDoesNotExist()
        composeRule.onNodeWithTag("library_downloads_count").assertTextEquals("2")

        // Clicking a downloaded reel emits a Song flagged as short/portrait so Shorts player opens
        composeRule.onNodeWithTag("download_list_card_dl_reel_1").performClick()
        composeRule.waitForIdle()
        assertNotNull(playedSong)
        assertTrue(playedSong!!.isShort)
        assertTrue(playedSong!!.isPortraitVideo)

        // Toggle back to Videos -> persists false as well and restores regular videos
        composeRule.onNodeWithTag("library_filter_videos_button").performClick()
        composeRule.waitForIdle()
        assertFalse(latestShowReels)
        assertFalse(SettingsManager(app).settings.value.libraryShowReels)
        composeRule.onNodeWithTag("download_list_card_dl_vid_1").assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_reel_1").assertDoesNotExist()
        composeRule.onNodeWithTag("library_downloads_count").assertTextEquals("1")

        sm.resetToDefaults()
    }

    @Test
    fun activePlaybackBoost_prioritizesActiveVideoAndYieldsBackgroundPrefetches() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AppCacheManager.initialize(app)
        AppCacheManager.clearAllPlaybackBoosts()
        assertFalse(AppCacheManager.isBoostCurrentlyActive())

        AppCacheManager.beginActivePlaybackBoost("main_player", maxDurationMs = 5_000L)
        assertTrue(AppCacheManager.isBoostCurrentlyActive())
        assertTrue(AppCacheManager.isPlaybackBoostActive.value)

        // Adding a second owner keeps boost active even when the first releases
        AppCacheManager.beginActivePlaybackBoost("shorts_active", maxDurationMs = 5_000L)
        AppCacheManager.endActivePlaybackBoost("main_player")
        assertTrue(AppCacheManager.isBoostCurrentlyActive())

        // Releasing the final owner frees bandwidth for background preloading
        AppCacheManager.endActivePlaybackBoost("shorts_active")
        assertFalse(AppCacheManager.isBoostCurrentlyActive())
        assertFalse(AppCacheManager.isPlaybackBoostActive.value)
    }

    @Test
    fun shortsPreloadTargets_preparesNextTwoReelsFromMostReplayedPeakOrMiddleWhenEnabled() = runBlocking {
        AppCacheManager.clearAllPlaybackBoosts()

        val vid1 = "test_vid_peak_01"
        val vid2 = "test_vid_mid_02"
        val stream1 = "https://cdn.example.com/shorts/$vid1.mp4"
        val stream2 = "https://cdn.example.com/shorts/$vid2.mp4"

        MediaStreamResolver.putCachedHeatmapData(
            vid1,
            MediaStreamResolver.VideoHeatmapData(
                normalizedIntensities = List(48) { 0.4f },
                peakPositionMs = 24_000L,
                isFromYouTubeMarkers = true
            )
        )
        MediaStreamResolver.putCachedHeatmapData(
            vid2,
            MediaStreamResolver.VideoHeatmapData(
                normalizedIntensities = List(48) { 0.25f },
                peakPositionMs = null,
                isFromYouTubeMarkers = false
            )
        )

        val nextTwoReels = listOf(
            RahmaReel(
                id = "reel_$vid1",
                title = "Reel 1 Peak",
                sourceUrl = "https://www.youtube.com/shorts/$vid1",
                youtubeVideoId = vid1,
                durationSeconds = 40,
                resolvedStreamUrl = stream1
            ),
            RahmaReel(
                id = "reel_$vid2",
                title = "Reel 2 Middle",
                sourceUrl = "https://www.youtube.com/shorts/$vid2",
                youtubeVideoId = vid2,
                durationSeconds = 60,
                resolvedStreamUrl = stream2
            )
        )

        // Mode 1: Most Replayed OFF -> both upcoming Shorts target 0:00
        val normalTargets = AppCacheManager.resolveReelsPreloadTargets(
            reels = nextTwoReels,
            preferredQuality = PreferredQuality.HIGH,
            startFromMostReplayed = false,
            maxCount = 2
        )
        assertEquals(2, normalTargets.size)
        assertEquals(0L, normalTargets[0].targetStartMs)
        assertEquals(0L, normalTargets[1].targetStartMs)

        // Mode 2: Most Replayed ON -> Reel 1 targets heatmap peak (24_000ms), Reel 2 targets 35% middle (21_000ms)
        val mostReplayedTargets = AppCacheManager.resolveReelsPreloadTargets(
            reels = nextTwoReels,
            preferredQuality = PreferredQuality.HIGH,
            startFromMostReplayed = true,
            maxCount = 2
        )
        assertEquals(2, mostReplayedTargets.size)
        assertEquals(24_000L, mostReplayedTargets[0].targetStartMs)
        assertEquals(21_000L, mostReplayedTargets[1].targetStartMs)

        // Byte-range offset calculation targets the middle/peak segment rather than byte 0
        val byteOffset = AppCacheManager.computeEstimatedTargetByteOffset(
            totalBytes = 10_000_000L,
            targetStartMs = mostReplayedTargets[0].targetStartMs,
            durationMs = mostReplayedTargets[0].durationMs
        )
        assertTrue("Expected target byte offset well past start for middle/peak preload", byteOffset > 4_000_000L)
    }

    @Test
    fun loadControls_instantiateUltraLowStartupLatencyConfigurations() {
        assertNotNull(AppCacheManager.buildMainPlayerLoadControl())
        assertNotNull(AppCacheManager.buildShortsLoadControl())
        assertNotNull(AppCacheManager.buildShortsPreloadLoadControl())
    }

    @Test
    fun localMediaSort_viewFoldersAsChannels_displaysChannelsAndOpensAsChannel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val sm = SettingsManager(app)
        sm.resetToDefaults()

        val files = listOf(
            com.example.data.local.LocalFileEntity(
                id = "loc_ch_1",
                displayName = "فيديو المجلد الأول",
                uriString = "content://media/external/video/media/101",
                folderName = "أفلامي",
                folderPath = "/Movies/أفلامي",
                mimeType = "video/mp4",
                mediaType = "VIDEO",
                durationMs = 95_000L,
                durationFormatted = "1:35",
                sizeBytes = 12_000_000L,
                sizeFormatted = "12 MB",
                widthPx = 1920,
                heightPx = 1080
            ),
            com.example.data.local.LocalFileEntity(
                id = "loc_ch_2",
                displayName = "ريلز المجلد الثاني",
                uriString = "content://media/external/video/media/102",
                folderName = "ريلزات",
                folderPath = "/Movies/ريلزات",
                mimeType = "video/mp4",
                mediaType = "VIDEO",
                durationMs = 28_000L,
                durationFormatted = "0:28",
                sizeBytes = 4_000_000L,
                sizeFormatted = "4 MB",
                widthPx = 720,
                heightPx = 1280
            )
        )
        var openedChannelFolder: String? = null
        val displayModeState = androidx.compose.runtime.mutableStateOf(com.example.model.LocalMediaDisplayMode.FILES)

        composeRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahmaRiadTheme {
                    com.example.ui.components.LocalMediaHub(
                        localFiles = files,
                        customTheme = com.example.ui.theme.LocalCustomTheme.current,
                        displayMode = displayModeState.value,
                        onDisplayModeChange = { next ->
                            displayModeState.value = next
                            sm.updateLocalMediaDisplayMode(next)
                        },
                        onPlayMediaFile = {},
                        onOpenFolderAsChannel = { folder -> openedChannelFolder = folder }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_sort_button").performClick()
        composeRule.waitForIdle()

        // Verify "عرض كقنوات" exists inside "فرز حسب العرض" and switches mode to CHANNELS
        composeRule.onNodeWithTag("local_display_mode_channels").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.model.LocalMediaDisplayMode.CHANNELS, displayModeState.value)

        // Persist across SettingsManager reload
        val reloaded = SettingsManager(app)
        assertEquals(com.example.model.LocalMediaDisplayMode.CHANNELS, reloaded.settings.value.localMediaDisplayMode)

        // Close sort dialog and verify folders are displayed as channels and clicking opens as channel
        composeRule.onNodeWithTag("local_sort_settings_close").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_channels").assertIsDisplayed()
        composeRule.onNodeWithTag("local_channel_card_أفلامي").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("أفلامي", openedChannelFolder)

        sm.resetToDefaults()
    }

    @Test
    fun shortsScreen_enteringWithTargetReelId_opensAndSettlesOnThatExactReel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        initTestFirebase(app)

        val reel0 = RahmaReel(
            id = "reel_first",
            title = "الفيديو الأول",
            sourceUrl = "content://media/external/video/media/201",
            resolvedStreamUrl = "content://media/external/video/media/201"
        )
        val reel1 = RahmaReel(
            id = "reel_tapped_exact",
            title = "الفيديو المطلوب نفسه",
            sourceUrl = "content://media/external/video/media/202",
            resolvedStreamUrl = "content://media/external/video/media/202"
        )
        val reel2 = RahmaReel(
            id = "reel_third",
            title = "الفيديو الثالث",
            sourceUrl = "content://media/external/video/media/203",
            resolvedStreamUrl = "content://media/external/video/media/203"
        )
        val targetState = androidx.compose.runtime.mutableStateOf<String?>("reel_tapped_exact")
        var consumedCount = 0

        composeRule.setContent {
            RahmaRiadTheme {
                ShortsScreen(
                    reels = listOf(reel0, reel1, reel2),
                    targetReelId = targetState.value,
                    onTargetReelConsumed = {
                        consumedCount++
                        targetState.value = null
                    },
                    observeComments = { flowOf(emptyList()) }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_description_reel_tapped_exact").assertIsDisplayed()
        assertTrue("Expected target reel to be consumed only after settling on it", consumedCount >= 1)
    }

    @Test
    fun playbackHeaderRegistry_andPairedAudioRegistry_matchDomainAndAudioUrls() {
        val videoUrl = "https://rr3---sn-test.googlevideo.com/videoplayback?id=abc123&itag=137"
        val audioUrl = "https://rr3---sn-test.googlevideo.com/videoplayback?id=abc123&itag=140"
        val segmentUrl = "https://rr5---sn-other.googlevideo.com/videoplayback?id=seg999"

        com.example.media.PlaybackHeaderRegistry.registerHeaders(
            videoUrl,
            mapOf("User-Agent" to "TestAgent/1.0", "Referer" to "https://www.youtube.com/")
        )
        com.example.media.PairedAudioRegistry.register(videoUrl, audioUrl)

        assertEquals(audioUrl, com.example.media.PairedAudioRegistry.getAudioUrl(videoUrl))
        val domainHeaders = com.example.media.PlaybackHeaderRegistry.getHeaders(segmentUrl)
        assertEquals("TestAgent/1.0", domainHeaders["User-Agent"])
        assertEquals("https://www.youtube.com/", domainHeaders["Referer"])
    }

    @Test
    fun localMediaPlayback_resolvesLocalUrisAndBuildsSortedAllAndChannelScopedQueuesAndAutoNext() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        org.robolectric.Shadows.shadowOf(app).declareActionUnbindable("androidx.media3.session.MediaSessionService")
        org.robolectric.Shadows.shadowOf(app).declareActionUnbindable("android.media.browse.MediaBrowserService")
        initTestFirebase(app)
        val sm = SettingsManager(app)
        sm.resetToDefaults()
        sm.updateShowLocalFiles(false)

        // 1. Verify local URI detection & MediaStore.Files -> MediaStore.Video upgrade + raw file path normalization
        assertTrue(AppCacheManager.isLocalMediaUri("content://media/external/video/media/42"))
        assertTrue(AppCacheManager.isLocalMediaUri("file:///storage/emulated/0/Movies/test.mp4"))
        assertTrue(AppCacheManager.isLocalMediaUri("/storage/emulated/0/Movies/test.mp4"))
        assertFalse(AppCacheManager.isLocalMediaUri("https://www.youtube.com/watch?v=abc123"))

        val upgraded = com.example.data.local.LocalMediaScanner.resolvePlayableLocalUri(
            context = app,
            rawUri = "content://media/external/file/555",
            fallbackFilePath = null
        )
        assertEquals("content://media/external/video/media/555", upgraded)

        val tempVideo = java.io.File(app.cacheDir, "test_local_playable.mp4").apply {
            writeBytes(byteArrayOf(0, 0, 0, 24, 102, 116, 121, 112))
        }
        val normalizedRaw = com.example.data.local.LocalMediaScanner.resolvePlayableLocalUri(
            context = app,
            rawUri = tempVideo.absolutePath,
            fallbackFilePath = null
        )
        assertTrue(
            "Expected raw path to resolve to file:// URI, got $normalizedRaw",
            normalizedRaw != null && normalizedRaw.startsWith("file://")
        )

        // 2. Seed local videos across 2 folders into Room
        val dao = AppDatabase.getDatabase(app).appDao()
        dao.clearLocalFiles()
        val fAlpha = com.example.data.local.LocalFileEntity(
            id = "loc_vid_a",
            displayName = "Alpha Video",
            uriString = "file://${tempVideo.absolutePath}",
            folderName = "قناة الأفلام",
            folderPath = tempVideo.absolutePath,
            mimeType = "video/mp4",
            mediaType = "VIDEO",
            durationMs = 120_000L,
            durationFormatted = "2:00",
            sizeBytes = 20_000_000L,
            sizeFormatted = "20 MB",
            dateModified = 1_000L,
            widthPx = 1920,
            heightPx = 1080
        )
        val fBeta = fAlpha.copy(
            id = "loc_vid_b",
            displayName = "Beta Video",
            folderName = "قناة المسلسلات",
            dateModified = 3_000L,
            sizeBytes = 10_000_000L
        )
        val fGamma = fAlpha.copy(
            id = "loc_vid_c",
            displayName = "Gamma Video",
            folderName = "قناة الأفلام",
            dateModified = 2_000L,
            sizeBytes = 30_000_000L
        )
        dao.insertLocalFile(fAlpha)
        dao.insertLocalFile(fBeta)
        dao.insertLocalFile(fGamma)

        sm.updateLocalMediaDisplayMode(com.example.model.LocalMediaDisplayMode.FILES)
        sm.updateLocalMediaSortOption(com.example.model.LocalMediaSortOption.NAME_ASC)
        sm.updateLocalMediaSortAscending(false)

        val vm = MainViewModel(app)
        val waitDeadline = System.currentTimeMillis() + 6000L
        while (System.currentTimeMillis() < waitDeadline && vm.uiState.value.localFiles.size < 3) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(3, vm.uiState.value.localFiles.size)

        // Playing a local video in FILES mode + NAME_ASC (default direction) -> queue contains ALL 3 local videos in A, B, C order
        vm.playLocalFile(fAlpha)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("local_loc_vid_a", vm.playerState.value.currentSong?.id)
        assertEquals(
            listOf("local_loc_vid_a", "local_loc_vid_b", "local_loc_vid_c"),
            vm.playerState.value.queueSongs.map { it.id }
        )

        // Auto-next (playNextSong) advances immediately to Beta
        vm.playNextSong()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("local_loc_vid_b", vm.playerState.value.currentSong?.id)

        // Reversing sort direction updates queue order to C, B, A
        vm.updateLocalMediaSortAscending(true)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val sortDeadline = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < sortDeadline && !vm.uiState.value.settings.localMediaSortAscending) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        vm.playLocalFile(fGamma)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(
            listOf("local_loc_vid_c", "local_loc_vid_b", "local_loc_vid_a"),
            vm.playerState.value.queueSongs.map { it.id }
        )

        // 3. Switching to CHANNELS mode scopes the player queue to ONLY videos in that folder/channel
        vm.setLocalMediaDisplayMode(com.example.model.LocalMediaDisplayMode.CHANNELS)
        val chDeadline = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < chDeadline &&
            vm.uiState.value.settings.localMediaDisplayMode != com.example.model.LocalMediaDisplayMode.CHANNELS
        ) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        vm.playLocalFile(fAlpha)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(
            listOf("local_loc_vid_c", "local_loc_vid_a"),
            vm.playerState.value.queueSongs.map { it.id }
        )

        // Opening the folder as a channel and playing from it also scopes queue to only that folder's videos
        vm.openLocalFolderChannel("قناة الأفلام")
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(vm.uiState.value.channelState.isLocalFolderChannel)
        assertEquals(
            listOf("local_loc_vid_c", "local_loc_vid_a"),
            vm.uiState.value.channelState.videos.map { it.id }
        )
        vm.playSongFromChannel(vm.uiState.value.channelState.videos.first())
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(
            listOf("local_loc_vid_c", "local_loc_vid_a"),
            vm.playerState.value.queueSongs.map { it.id }
        )

        tempVideo.delete()
        dao.clearLocalFiles()
        sm.resetToDefaults()
    }

    @Test
    fun downloadsPlayback_buildsSortedDownloadedQueue_andLocalShortsScopesToSameFolderInOrder() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        org.robolectric.Shadows.shadowOf(app).declareActionUnbindable("androidx.media3.session.MediaSessionService")
        org.robolectric.Shadows.shadowOf(app).declareActionUnbindable("android.media.browse.MediaBrowserService")
        initTestFirebase(app)
        val sm = SettingsManager(app)
        sm.resetToDefaults()
        sm.updateShowLocalFiles(false)

        val tempVideo = java.io.File(java.io.File(app.filesDir, "Video").apply { mkdirs() }, "test_dl_and_shorts.mp4").apply {
            writeBytes(byteArrayOf(0, 0, 0, 24, 102, 116, 121, 112))
        }

        val dao = AppDatabase.getDatabase(app).appDao()
        dao.clearAllDownloads()
        dao.clearLocalFiles()

        // 1. Seed completed downloads with distinct timestamps
        dao.saveDownload(
            com.example.data.local.DownloadEntity(
                downloadId = "dl_q_1",
                songId = "song_dl_old",
                title = "فيديو محمل قديم",
                downloadType = "FULL_VIDEO",
                fileSizeFormatted = "10 MB",
                downloadedAt = 1_000L,
                durationFormatted = "3:00",
                localFilePath = tempVideo.absolutePath,
                status = "COMPLETED",
                isShort = false
            )
        )
        dao.saveDownload(
            com.example.data.local.DownloadEntity(
                downloadId = "dl_q_2",
                songId = "song_dl_new",
                title = "فيديو محمل جديد",
                downloadType = "FULL_VIDEO",
                fileSizeFormatted = "15 MB",
                downloadedAt = 5_000L,
                durationFormatted = "4:00",
                localFilePath = tempVideo.absolutePath,
                status = "COMPLETED",
                isShort = false
            )
        )
        dao.saveDownload(
            com.example.data.local.DownloadEntity(
                downloadId = "dl_q_3",
                songId = "song_dl_mid",
                title = "فيديو محمل وسط",
                downloadType = "FULL_VIDEO",
                fileSizeFormatted = "12 MB",
                downloadedAt = 3_000L,
                durationFormatted = "3:30",
                localFilePath = tempVideo.absolutePath,
                status = "COMPLETED",
                isShort = false
            )
        )

        // 2. Seed local portrait/short clips across 2 folders
        val shortA1 = com.example.data.local.LocalFileEntity(
            id = "short_f1_a",
            displayName = "A_Short_1",
            uriString = "file://${tempVideo.absolutePath}",
            folderName = "ريلز القناة الأولى",
            folderPath = tempVideo.absolutePath,
            mimeType = "video/mp4",
            mediaType = "VIDEO",
            durationMs = 20_000L,
            durationFormatted = "0:20",
            sizeBytes = 3_000_000L,
            sizeFormatted = "3 MB",
            dateModified = 1_000L,
            widthPx = 720,
            heightPx = 1280
        )
        val shortA2 = shortA1.copy(
            id = "short_f1_b",
            displayName = "B_Short_2",
            dateModified = 2_000L
        )
        val shortA3 = shortA1.copy(
            id = "short_f1_c",
            displayName = "C_Short_3",
            dateModified = 3_000L
        )
        val shortOtherFolder = shortA1.copy(
            id = "short_f2_other",
            displayName = "D_Other_Folder_Short",
            folderName = "مجلد آخر مختلف",
            dateModified = 4_000L
        )
        dao.insertLocalFile(shortA1)
        dao.insertLocalFile(shortA2)
        dao.insertLocalFile(shortA3)
        dao.insertLocalFile(shortOtherFolder)

        sm.updateLibrarySortNewestFirst(true)
        sm.updateLocalMediaSortOption(com.example.model.LocalMediaSortOption.NAME_ASC)
        sm.updateLocalMediaSortAscending(false)

        val vm = MainViewModel(app)
        val deadline = System.currentTimeMillis() + 6000L
        while (System.currentTimeMillis() < deadline &&
            (vm.uiState.value.downloads.size < 3 || vm.uiState.value.localFiles.size < 4)
        ) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

        // Playing a downloaded video populates queueSongs with ALL completed downloads in newest-first order
        val dlSongNew = Song(
            id = "song_dl_new",
            title = "فيديو محمل جديد",
            arabicTitle = "فيديو محمل جديد",
            mediaType = "VIDEO",
            localFilePath = tempVideo.absolutePath,
            externalUrl = "file://${tempVideo.absolutePath}",
            isShort = false
        )
        vm.playDownloadedSong(dlSongNew)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("song_dl_new", vm.playerState.value.currentSong?.id)
        assertEquals(
            listOf("song_dl_new", "song_dl_mid", "song_dl_old"),
            vm.playerState.value.queueSongs.map { it.id }
        )

        // Switching Library sort to oldest-first reverses the downloaded queue order
        vm.updateLibrarySortNewestFirst(false)
        val sortDeadline = System.currentTimeMillis() + 3000L
        while (System.currentTimeMillis() < sortDeadline && vm.uiState.value.settings.librarySortNewestFirst) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        vm.playDownloadedSong(dlSongNew)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(
            listOf("song_dl_old", "song_dl_mid", "song_dl_new"),
            vm.playerState.value.queueSongs.map { it.id }
        )

        // 3. Playing a local portrait short opens Shorts player scoped ONLY to same folder in sorted order to the end
        vm.playLocalFile(shortA2)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(com.example.ui.viewmodel.ScreenTab.SHORTS, vm.uiState.value.currentTab)
        assertEquals("ريلز القناة الأولى", vm.uiState.value.scopedLocalShortsFolderName)
        assertEquals("local_short_f1_b", vm.uiState.value.targetReelId)
        assertEquals(
            listOf("local_short_f1_a", "local_short_f1_b", "local_short_f1_c"),
            vm.uiState.value.reels.map { it.id }
        )
        assertFalse(vm.uiState.value.reels.any { it.id == "local_short_f2_other" })

        // Tapping the Shorts bottom navigation tab exits the scoped local folder session
        vm.onBottomNavTabSelected(com.example.ui.viewmodel.ScreenTab.SHORTS)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(null, vm.uiState.value.scopedLocalShortsFolderName)

        tempVideo.delete()
        dao.clearAllDownloads()
        dao.clearLocalFiles()
        sm.resetToDefaults()
    }

    @Test
    fun rendernodeSafety_andBluetoothConnectButtonPerDevice_andOfflineHomeShowsOnlyThreeButtons() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        assertNotNull(AppCacheManager.buildRenderersFactory(app))
        assertNotNull(AppCacheManager.getImageLoader(app))

        // 1. BluetoothAudioDialog renders a Connect button next to every Bluetooth device name
        val dev1 = com.example.ui.viewmodel.BluetoothAudioDeviceUi(
            id = "bt_1",
            name = "AirPods Pro",
            isConnected = false,
            typeLabel = "جهاز مقترن",
            address = "AA:BB:CC:DD:EE:01",
            connectionCount = 4
        )
        val dev2 = com.example.ui.viewmodel.BluetoothAudioDeviceUi(
            id = "bt_2",
            name = "Sony WH-1000XM5",
            isConnected = true,
            typeLabel = "صوت عالي الدقة (A2DP)",
            address = "AA:BB:CC:DD:EE:02",
            connectionCount = 2
        )
        var connectedTarget: com.example.ui.viewmodel.BluetoothAudioDeviceUi? = null
        val mode = androidx.compose.runtime.mutableStateOf("bt")

        var goDownloadsCount = 0
        var goLocalCount = 0
        var refreshCount = 0
        val offlineDownloadedSong = Song(
            id = "offline_dl_hidden_1",
            title = "فيديو منزل لا يجب ظهوره في الواجهة",
            arabicTitle = "فيديو منزل لا يجب ظهوره في الواجهة",
            mediaType = "VIDEO",
            localFilePath = "/tmp/hidden_offline.mp4",
            externalUrl = "file:///tmp/hidden_offline.mp4"
        )

        composeRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahmaRiadTheme {
                    if (mode.value == "bt") {
                        com.example.ui.components.BluetoothAudioDialog(
                            devices = listOf(dev1, dev2),
                            connectedDeviceName = dev2.name,
                            isBluetoothEnabled = true,
                            onConnectDevice = { connectedTarget = it },
                            onRefresh = {},
                            onOpenSystemBluetoothSettings = {},
                            onDismiss = {}
                        )
                    } else {
                        com.example.ui.screens.HomeScreen(
                            allSongs = listOf(offlineDownloadedSong),
                            songs = listOf(offlineDownloadedSong),
                            reels = emptyList(),
                            isLoadingFeed = false,
                            selectedCategory = SongCategory.ALL,
                            favoriteIds = emptySet(),
                            downloadedIds = setOf(offlineDownloadedSong.id),
                            activeDownloadSongId = null,
                            activeDownloadProgress = 0,
                            onCategorySelected = {},
                            onSongClick = {},
                            onFavoriteToggle = {},
                            onDownloadClick = {},
                            isOffline = true,
                            onRefreshFeed = { refreshCount++ },
                            onGoToLibrary = { goDownloadsCount++ },
                            onGoToLocalFiles = { goLocalCount++ }
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bluetooth_connect_button_bt_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("bt_1", connectedTarget?.id)
        composeRule.onNodeWithTag("bluetooth_connect_button_bt_2").assertIsDisplayed()

        // 2. Offline HomeScreen hides even downloaded videos and shows ONLY Downloads, Local Files, and Refresh buttons
        mode.value = "offline_home"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_offline_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_video_feed").assertDoesNotExist()
        composeRule.onNodeWithTag("home_video_grid").assertDoesNotExist()
        composeRule.onNodeWithText("فيديو منزل لا يجب ظهوره في الواجهة").assertDoesNotExist()

        composeRule.onNodeWithTag("offline_library_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("offline_local_files_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("offline_refresh_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, goDownloadsCount)
        assertEquals(1, goLocalCount)
        assertEquals(1, refreshCount)
    }

    @Test
    fun publishAgeBesideDuration_localZeroDurationFix_andChannelCountsBelowLabels() {
        // 1. Duration validation rejects 0:00 / 00:00 / 00:00:00 and accepts real durations
        assertFalse(com.example.data.local.LocalMediaScanner.isValidDurationLabel(""))
        assertFalse(com.example.data.local.LocalMediaScanner.isValidDurationLabel("0:00"))
        assertFalse(com.example.data.local.LocalMediaScanner.isValidDurationLabel("00:00"))
        assertFalse(com.example.data.local.LocalMediaScanner.isValidDurationLabel("00:00:00"))
        assertTrue(com.example.data.local.LocalMediaScanner.isValidDurationLabel("3:45"))
        assertTrue(com.example.data.local.LocalMediaScanner.isValidDurationLabel("1:02:10"))

        // 2. Compact channel count formatting matches "(155)" and "(1.22 ألف)"
        assertEquals("(0)", com.example.ui.screens.formatChannelTabCount(0))
        assertEquals("(155)", com.example.ui.screens.formatChannelTabCount(155))
        assertEquals("(1.22 ألف)", com.example.ui.screens.formatChannelTabCount(1220))
        assertEquals("(2 ألف)", com.example.ui.screens.formatChannelTabCount(2000))
        assertEquals("(1.5 مليون)", com.example.ui.screens.formatChannelTabCount(1_500_000))

        // 3. Cached local duration overrides missing 00:00 duration on LocalFileEntity
        val localUri = "file:///tmp/test_resolved_duration_clip.mp4"
        com.example.data.local.LocalMediaScanner.cacheResolvedDuration(localUri, 125_000L) // 2:05
        assertEquals(125_000L, com.example.data.local.LocalMediaScanner.getCachedDurationMs(localUri))

        val onlineSongWithAge = Song(
            id = "age_dur_song_1",
            title = "فيديو مع مدة وتاريخ نشر",
            arabicTitle = "فيديو مع مدة وتاريخ نشر",
            durationSeconds = 225,
            durationFormatted = "3:45",
            publishDate = "قبل 3 أيام",
            mediaType = "VIDEO",
            youtubeVideoId = "dQw4w9WgXcQ"
        )
        val localZeroDurFile = com.example.data.local.LocalFileEntity(
            id = "loc_dur_fix_1",
            displayName = "فيديو محلي بمدة مصححة",
            uriString = localUri,
            folderName = "تنزيلاتي",
            folderPath = "/tmp/test_resolved_duration_clip.mp4",
            sizeFormatted = "12 MB",
            mimeType = "video/mp4",
            mediaType = "VIDEO",
            durationMs = 0L,
            durationFormatted = "00:00",
            dateModified = System.currentTimeMillis() - 3L * 24 * 60 * 60 * 1000L
        )
        val manyVideos = List(155) { idx ->
            Song(
                id = "ch_cnt_v_$idx",
                title = "فيديو $idx",
                arabicTitle = "فيديو $idx",
                durationFormatted = "4:10",
                publishDate = "قبل أسبوع",
                mediaType = "VIDEO"
            )
        }
        val manyReels = List(1220) { idx ->
            Song(
                id = "ch_cnt_r_$idx",
                title = "ريلز $idx",
                arabicTitle = "ريلز $idx",
                durationFormatted = "0:35",
                publishDate = "قبل يومين",
                isShort = true,
                mediaType = "VIDEO"
            )
        }

        val viewMode = androidx.compose.runtime.mutableStateOf("video_card")

        composeRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahmaRiadTheme {
                    val themePalette = com.example.ui.theme.LocalCustomTheme.current
                    when (viewMode.value) {
                        "video_card" -> {
                            com.example.ui.components.VideoCard(
                                song = onlineSongWithAge,
                                isFavorite = false,
                                isDownloaded = false,
                                onSongClick = {},
                                onFavoriteToggle = {},
                                onDownloadClick = {}
                            )
                        }
                        "local_hub" -> {
                            com.example.ui.components.LocalMediaHub(
                                localFiles = listOf(localZeroDurFile),
                                isScanning = false,
                                customTheme = themePalette,
                                displayMode = com.example.model.LocalMediaDisplayMode.FILES,
                                layoutMode = com.example.model.LocalMediaLayoutMode.LIST,
                                sortOption = com.example.model.LocalMediaSortOption.DATE_DESC,
                                onPlayMediaFile = {}
                            )
                        }
                        else -> {
                            ChannelScreen(
                                channelState = ChannelUiState(
                                    channelId = "UC_COUNT_TEST",
                                    channelTitle = "قناة اختبار العداد",
                                    videos = manyVideos,
                                    reels = manyReels,
                                    playlists = emptyList()
                                ),
                                savedPlaylistIds = emptySet(),
                                favoriteIds = emptySet(),
                                downloadedIds = emptySet(),
                                onSelectTab = {},
                                onToggleSubscribe = {},
                                onSongClick = {},
                                onFavoriteToggle = {},
                                onDownloadClick = {},
                                onOpenPlaylist = {},
                                onClosePlaylistDetail = {},
                                onPlayPlaylist = {},
                                onSavePlaylistToMyPlaylists = {},
                                onBack = {}
                            )
                        }
                    }
                }
            }
        }

        // Check VideoCard renders publish age badge right next to duration
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_publish_age_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onAllNodesWithText("3:45", useUnmergedTree = true)[0].assertIsDisplayed()
        composeRule.onAllNodesWithText("قبل 3 أيام", useUnmergedTree = true)[0].assertIsDisplayed()

        // Check LocalMediaHub resolves cached 2:05 duration instead of 00:00
        viewMode.value = "local_hub"
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("2:05", useUnmergedTree = true)[0].assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("00:00", useUnmergedTree = true).fetchSemanticsNodes().size)

        // Check ChannelScreen renders stacked compact counts beneath tab labels
        viewMode.value = "channel"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("channel_tab_videos_count", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("(155)")
        composeRule.onNodeWithTag("channel_tab_reels_count", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("(1.22 ألف)")
        composeRule.onNodeWithTag("channel_tab_playlists_count", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("(0)")
    }

    @Test
    fun mobileYouTubeWatchUrl_andShortsRepeatButtonAndOptionsToggle_workAndPersist() {
        // 1. Mobile YouTube watch link extraction & direct mobile fallback URL (e.g., Layali Al-Jurooh VO_-JXJBIQI)
        val mobileLink = "https://m.youtube.com/watch?v=VO_-JXJBIQI"
        assertEquals("VO_-JXJBIQI", MediaStreamResolver.extractYouTubeId(mobileLink))
        assertEquals(mobileLink, MediaStreamResolver.buildMobileYouTubeWatchUrl("VO_-JXJBIQI"))
        assertEquals(mobileLink, MediaStreamResolver.buildPageSnifferUrl(mobileLink, "VO_-JXJBIQI"))

        // 2. Shorts Repeat Same Video quick button (beside 3-dots options) + Options sheet toggle
        val app = ApplicationProvider.getApplicationContext<Application>()
        val sm = SettingsManager(app)
        sm.resetToDefaults()

        val testReel = RahmaReel(
            id = "reel_repeat_test_1",
            title = "ليالي الجروح - شورتس",
            sourceUrl = mobileLink,
            youtubeVideoId = "VO_-JXJBIQI",
            durationSeconds = 35
        )
        var lastRepeatState = sm.settings.value.shortsRepeatSameVideoEnabled
        var lastAutoScrollState = sm.settings.value.shortsAutoScrollEnabled

        composeRule.setContent {
            val s = sm.settings.collectAsState().value
            RahmaRiadTheme {
                ShortsScreen(
                    reels = listOf(testReel),
                    preferredQuality = PreferredQuality.STANDARD_480,
                    initialAutoScrollEnabled = s.shortsAutoScrollEnabled,
                    onAutoScrollChange = { enabled ->
                        lastAutoScrollState = enabled
                        sm.updateShortsAutoScrollEnabled(enabled)
                        lastRepeatState = sm.settings.value.shortsRepeatSameVideoEnabled
                    },
                    initialRepeatSameVideoEnabled = s.shortsRepeatSameVideoEnabled,
                    onRepeatSameVideoChange = { enabled ->
                        lastRepeatState = enabled
                        sm.updateShortsRepeatSameVideoEnabled(enabled)
                        lastAutoScrollState = sm.settings.value.shortsAutoScrollEnabled
                    },
                    observeComments = { kotlinx.coroutines.flow.flowOf(emptyList()) }
                )
            }
        }

        composeRule.waitForIdle()
        // Quick repeat button is visible right beside the 3-dots options button
        composeRule.onNodeWithTag("shorts_repeat_video_button_reel_repeat_test_1").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_more_options_button_reel_repeat_test_1").assertIsDisplayed()
        assertTrue(lastRepeatState)
        assertFalse(lastAutoScrollState)

        // Tap quick repeat button -> turns OFF and persists
        composeRule.onNodeWithTag("shorts_repeat_video_button_reel_repeat_test_1").performClick()
        composeRule.waitForIdle()
        assertFalse(lastRepeatState)
        assertFalse(SettingsManager(app).settings.value.shortsRepeatSameVideoEnabled)

        // Open options sheet -> toggle ON "تكرار نفس الفيديو عند الانتهاء"
        composeRule.onNodeWithTag("shorts_more_options_button_reel_repeat_test_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_repeat_video_switch", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertIsOff()
        composeRule.onNodeWithTag("shorts_repeat_video_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_repeat_video_switch", useUnmergedTree = true).assertIsOn()
        assertTrue(lastRepeatState)
        assertFalse(lastAutoScrollState)
        assertTrue(SettingsManager(app).settings.value.shortsRepeatSameVideoEnabled)

        // Turning ON auto-scroll automatically turns OFF repeat-same-video
        composeRule.onNodeWithTag("shorts_auto_scroll_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_repeat_video_switch", useUnmergedTree = true).assertIsOff()
        assertTrue(lastAutoScrollState)
        assertFalse(lastRepeatState)

        sm.resetToDefaults()
    }

    @Test
    fun nativeMediaPlayerView_alwaysUsesBuiltInExoPlayer_neverOpensWebFallback() {
        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.components.NativeMediaPlayerView(
                    player = null,
                    isResolvingStream = false,
                    isBuffering = false,
                    errorMessage = "تعذر تشغيل الفيديو حالياً، اضغط إعادة المحاولة",
                    fallbackEmbedUrl = "https://m.youtube.com/watch?v=VO_-JXJBIQI",
                    useWebFallback = true,
                    onRetry = {}
                )
            }
        }
        composeRule.waitForIdle()
        // Even if useWebFallback=true is passed, NativeMediaPlayerView stays inside the built-in player UI
        composeRule.onNodeWithTag("player_error_retry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("silent_embedded_web_player").assertDoesNotExist()
    }

    @Test
    fun modernShimmerSkeleton_andHighConcurrencyNetworkPool_renderAndConfigureCleanly() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val httpClient = AppCacheManager.getSharedHttpClient(app)
        assertTrue(httpClient.dispatcher.maxRequests >= 64)
        assertTrue(httpClient.dispatcher.maxRequestsPerHost >= 12)

        val screenMode = androidx.compose.runtime.mutableStateOf("home_list")
        val loadedSong = Song(
            id = "shimmer_loaded_1",
            title = "فيديو جاهز بعد التحميل",
            arabicTitle = "فيديو جاهز بعد التحميل",
            durationFormatted = "3:20",
            youtubeVideoId = "VO_-JXJBIQI"
        )

        composeRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahmaRiadTheme {
                    when (screenMode.value) {
                        "home_list" -> HomeScreen(
                            allSongs = emptyList(),
                            songs = emptyList(),
                            reels = emptyList(),
                            isLoadingFeed = true,
                            isGridView = false,
                            selectedCategory = SongCategory.ALL,
                            favoriteIds = emptySet(),
                            downloadedIds = emptySet(),
                            activeDownloadSongId = null,
                            activeDownloadProgress = 0,
                            onCategorySelected = {},
                            onSongClick = {},
                            onFavoriteToggle = {},
                            onDownloadClick = {}
                        )
                        "home_grid" -> HomeScreen(
                            allSongs = emptyList(),
                            songs = emptyList(),
                            reels = emptyList(),
                            isLoadingFeed = true,
                            isGridView = true,
                            selectedCategory = SongCategory.ALL,
                            favoriteIds = emptySet(),
                            downloadedIds = emptySet(),
                            activeDownloadSongId = null,
                            activeDownloadProgress = 0,
                            onCategorySelected = {},
                            onSongClick = {},
                            onFavoriteToggle = {},
                            onDownloadClick = {}
                        )
                        "home_loaded" -> HomeScreen(
                            allSongs = listOf(loadedSong),
                            songs = listOf(loadedSong),
                            reels = emptyList(),
                            isLoadingFeed = false,
                            isGridView = false,
                            selectedCategory = SongCategory.ALL,
                            favoriteIds = emptySet(),
                            downloadedIds = emptySet(),
                            activeDownloadSongId = null,
                            activeDownloadProgress = 0,
                            onCategorySelected = {},
                            onSongClick = {},
                            onFavoriteToggle = {},
                            onDownloadClick = {}
                        )
                        else -> com.example.ui.screens.SearchResultsScreen(
                            searchQuery = "رحمة رياض",
                            targetType = com.example.model.YouTubeSearchTargetType.VIDEOS,
                            sortMode = com.example.model.SearchResultSortMode.entries.first(),
                            isGridView = false,
                            isSearching = true,
                            isLoadingMore = false,
                            hasMore = false,
                            videos = emptyList(),
                            channels = emptyList(),
                            playlists = emptyList(),
                            favoriteIds = emptySet(),
                            downloadedIds = emptySet(),
                            dislikedIds = emptySet(),
                            savedPlaylistIds = emptySet(),
                            basimMode = false,
                            onSelectTargetType = {},
                            onSelectSortMode = {},
                            onSetGridView = {},
                            onLoadMore = {},
                            onClose = {},
                            onSongClick = {},
                            onOpenShort = {},
                            onFavoriteToggle = {},
                            onDislikeSong = {},
                            onDownloadClick = {},
                            onToggleFeatured = {},
                            onOpenExternalUrl = {},
                            onOpenChannel = { _, _, _ -> },
                            onOpenPlaylist = {},
                            onPlayPlaylist = {},
                            onSavePlaylist = {}
                        )
                    }
                }
            }
        }

        // 1. Home list loading shows both shimmer skeleton and ✪Mister floating indicator
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_shimmer_skeleton_feed").assertIsDisplayed()
        composeRule.onNodeWithTag("home_loading_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("✪Mister").assertIsDisplayed()

        // 2. Home grid loading shows shimmer skeleton cleanly
        screenMode.value = "home_grid"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_shimmer_skeleton_feed").assertIsDisplayed()
        composeRule.onNodeWithTag("home_loading_indicator").assertIsDisplayed()

        // 3. Once loaded, shimmer disappears and real video card renders
        screenMode.value = "home_loaded"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_shimmer_skeleton_feed").assertDoesNotExist()
        composeRule.onNodeWithText("فيديو جاهز بعد التحميل").assertIsDisplayed()

        // 4. Search loading shows Search shimmer skeleton + ✪Mister indicator
        screenMode.value = "search_loading"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_shimmer_skeleton_feed").assertIsDisplayed()
        composeRule.onNodeWithTag("search_loading_indicator").assertIsDisplayed()
    }

    @Test
    fun pickFromYouTubeStreamingData_prefersHlsWithExplicitTargetHeightAndExcludesHlsForDownloads() {
        val futureSec = (System.currentTimeMillis() / 1000L) + 3600L
        val hlsUrl = "https://manifest.googlevideo.com/api/manifest/hls_playlist/expire/$futureSec/id/test123/index.m3u8"
        val prog360 = "https://rr1---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=18&mime=video/mp4"
        val adapt720 = "https://rr1---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=136&mime=video/mp4"
        val audio140 = "https://rr1---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=140&mime=audio/mp4"

        val streamingData = org.json.JSONObject(
            """
            {
              "hlsManifestUrl": "$hlsUrl",
              "formats": [
                { "url": "$prog360", "width": 640, "height": 360, "bitrate": 500000, "mimeType": "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"" }
              ],
              "adaptiveFormats": [
                { "url": "$adapt720", "width": 1280, "height": 720, "bitrate": 1500000, "mimeType": "video/mp4; codecs=\"avc1.4d401f\"" },
                { "url": "$audio140", "bitrate": 128000, "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"" }
              ]
            }
            """.trimIndent()
        )

        // 1. Playback with explicit targetHeightPx=720 & preferHls=true must pick HLS (ExoPlayer enforces 720p)
        val playbackPick = com.example.data.remote.MediaStreamResolver.pickFromYouTubeStreamingData(
            videoId = "VO_-JXJBIQI",
            originalPageUrl = "https://www.youtube.com/watch?v=VO_-JXJBIQI",
            isShortHint = false,
            streamingData = streamingData,
            headers = mapOf("User-Agent" to "com.google.ios.youtube/20.10.4"),
            title = "ليالي الجروح",
            author = "رحمة رياض",
            durationSec = 240,
            clientTag = "IOS:20.10.4",
            preferredQuality = PreferredQuality.HIGH,
            targetHeightPx = 720,
            preferHls = true,
            verifyNetworkStream = false,
            requireVideoTrack = true,
            audioDownloadQuality = AudioDownloadQuality.HIGH,
            downloadMode = com.example.data.remote.DownloadTargetMode.NONE
        )
        assertTrue(playbackPick != null && playbackPick.streamUrl == hlsUrl)

        // 2. Full-video download mode must strictly exclude HLS and pick direct MP4 (+ paired M4A for 720p)
        val videoDownloadPick = com.example.data.remote.MediaStreamResolver.pickFromYouTubeStreamingData(
            videoId = "VO_-JXJBIQI",
            originalPageUrl = "https://www.youtube.com/watch?v=VO_-JXJBIQI",
            isShortHint = false,
            streamingData = streamingData,
            headers = mapOf("User-Agent" to "com.google.android.youtube/20.10.38"),
            title = "ليالي الجروح",
            author = "رحمة رياض",
            durationSec = 240,
            clientTag = "ANDROID:20.10.38",
            preferredQuality = PreferredQuality.HIGH,
            targetHeightPx = 720,
            preferHls = true,
            verifyNetworkStream = false,
            requireVideoTrack = true,
            audioDownloadQuality = AudioDownloadQuality.HIGH,
            downloadMode = com.example.data.remote.DownloadTargetMode.VIDEO_MUXED
        )
        assertTrue(videoDownloadPick != null)
        assertTrue(!com.example.data.remote.MediaStreamResolver.isHlsStreamUrl(videoDownloadPick!!.downloadVideoUrl.orEmpty()))
        assertTrue(videoDownloadPick.downloadVideoUrl == adapt720)
        assertTrue(videoDownloadPick.pairedAudioUrl == audio140)

        // 3. Audio-only download mode must strictly exclude HLS and pick direct M4A
        val audioDownloadPick = com.example.data.remote.MediaStreamResolver.pickFromYouTubeStreamingData(
            videoId = "VO_-JXJBIQI",
            originalPageUrl = "https://www.youtube.com/watch?v=VO_-JXJBIQI",
            isShortHint = false,
            streamingData = streamingData,
            headers = mapOf("User-Agent" to "com.google.android.youtube/20.10.38"),
            title = "ليالي الجروح",
            author = "رحمة رياض",
            durationSec = 240,
            clientTag = "ANDROID:20.10.38",
            preferredQuality = PreferredQuality.HIGH,
            targetHeightPx = null,
            preferHls = true,
            verifyNetworkStream = false,
            requireVideoTrack = false,
            audioDownloadQuality = AudioDownloadQuality.HIGH,
            downloadMode = com.example.data.remote.DownloadTargetMode.AUDIO_ONLY
        )
        assertTrue(audioDownloadPick != null)
        assertTrue(!com.example.data.remote.MediaStreamResolver.isHlsStreamUrl(audioDownloadPick!!.downloadAudioUrl.orEmpty()))
        assertTrue(audioDownloadPick.downloadAudioUrl == audio140)
    }

    @Test
    fun cacheSniffedStreamingData_populatesDownloadAndPlaybackCatalogImmediately() = kotlinx.coroutines.runBlocking {
        val futureSec = (System.currentTimeMillis() / 1000L) + 3600L
        val prog360 = "https://rr1---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=18&mime=video/mp4"
        val audio140 = "https://rr1---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=140&mime=audio/mp4"
        val sdJson = """
            {
              "formats": [
                { "url": "$prog360", "width": 640, "height": 360, "bitrate": 500000, "mimeType": "video/mp4" }
              ],
              "adaptiveFormats": [
                { "url": "$audio140", "bitrate": 128000, "mimeType": "audio/mp4" }
              ]
            }
        """.trimIndent()

        com.example.data.remote.MediaStreamResolver.cacheSniffedStreamingData(
            videoId = "sniffVid999",
            streamingDataJson = sdJson,
            requestHeaders = mapOf("User-Agent" to "TestBrowser/1.0"),
            titleHint = "Sniffed Track"
        )

        val resolvedVideo = com.example.data.remote.MediaStreamResolver.resolvePlayableStream(
            sourceUrl = "https://www.youtube.com/watch?v=sniffVid999",
            videoIdHint = "sniffVid999",
            preferredQuality = PreferredQuality.LOW_360,
            bypassCache = true,
            verifyNetworkStream = false,
            requireVideoTrack = true,
            downloadMode = com.example.data.remote.DownloadTargetMode.VIDEO_MUXED
        )
        assertTrue(resolvedVideo.downloadVideoUrl == prog360)
        assertTrue(resolvedVideo.requestHeaders["User-Agent"] == "TestBrowser/1.0")
    }

    @Test
    fun videoMuxedDownload_withPreferProgressiveSafeAndAdaptiveOnlyVisionOs_returnsMp4PlusM4aPair() {
        val futureSec = (System.currentTimeMillis() / 1000L) + 3600L
        val adaptAv1 = "https://rr1---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=398&mime=video/mp4"
        val adaptAvc720 = "https://rr1---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=136&mime=video/mp4"
        val adaptAvc360 = "https://rr1---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=134&mime=video/mp4"
        val audio140 = "https://rr1---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=140&mime=audio/mp4"
        val umpSabr = "https://rr1---sn.googlevideo.com/videoplayback?expire=$futureSec&itag=18&ump=1&srfvp=1&mime=video/mp4"
        val streamingData = org.json.JSONObject(
            """
            {
              "formats": [
                { "url": "$umpSabr", "width": 640, "height": 360, "bitrate": 400000, "mimeType": "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"" }
              ],
              "adaptiveFormats": [
                { "url": "$adaptAv1", "width": 1280, "height": 720, "bitrate": 1600000, "mimeType": "video/mp4; codecs=\"av01.0.05M.08\"" },
                { "url": "$adaptAvc720", "width": 1280, "height": 720, "bitrate": 1500000, "mimeType": "video/mp4; codecs=\"avc1.4d401f\"" },
                { "url": "$adaptAvc360", "width": 640, "height": 360, "bitrate": 550000, "mimeType": "video/mp4; codecs=\"avc1.4d401e\"" },
                { "url": "$audio140", "bitrate": 128000, "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"" }
              ]
            }
            """.trimIndent()
        )

        // Even when preferProgressiveSafe = true (e.g. 360p download or retry pass) and formats has only a rejected SABR/UMP URL,
        // VIDEO_MUXED must select the H.264 MP4 adaptive video + M4A audio pair instead of returning null.
        val picked360 = MediaStreamResolver.pickFromYouTubeStreamingData(
            videoId = "visionOsAdaptOnly",
            originalPageUrl = "https://www.youtube.com/watch?v=visionOsAdaptOnly",
            isShortHint = false,
            streamingData = streamingData,
            headers = mapOf("User-Agent" to "com.google.visionos.youtube/1.04"),
            title = "VisionOS Adaptive Test",
            author = "Channel",
            durationSec = 200,
            clientTag = "VISIONOS:1.04",
            preferredQuality = PreferredQuality.LOW_360,
            targetHeightPx = 360,
            preferHls = false,
            verifyNetworkStream = false,
            requireVideoTrack = true,
            audioDownloadQuality = AudioDownloadQuality.HIGH,
            preferProgressiveSafe = true,
            downloadMode = com.example.data.remote.DownloadTargetMode.VIDEO_MUXED
        )
        assertNotNull("Adaptive-only VISIONOS download must not return null when preferProgressiveSafe=true", picked360)
        assertEquals(adaptAvc360, picked360!!.downloadVideoUrl)
        assertEquals(audio140, picked360.pairedAudioUrl)
    }

    @Test
    fun headlessWebExtractor_rejectsSabrUmpUrlsAndAcceptsNormalVideoplayback() {
        assertTrue(
            com.example.ui.components.HeadlessWebStreamExtractor.isYouTubeSabrUmpUrl(
                "https://rr2---sn.googlevideo.com/videoplayback?expire=9999999999&ump=1&mime=video/mp4"
            )
        )
        assertTrue(
            com.example.ui.components.HeadlessWebStreamExtractor.isYouTubeSabrUmpUrl(
                "https://rr2---sn.googlevideo.com/videoplayback?expire=9999999999&srfvp=1&mime=video/mp4"
            )
        )
        assertFalse(
            com.example.ui.components.HeadlessWebStreamExtractor.isYouTubeSabrUmpUrl(
                "https://rr2---sn.googlevideo.com/videoplayback?expire=9999999999&itag=136&mime=video/mp4"
            )
        )
    }
}





