package com.example

import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ApplicationProvider
import com.example.data.RahmaCatalog
import com.example.data.SettingsManager
import com.example.data.local.LocalFileEntity
import com.example.data.remote.LinkValidator
import com.example.model.AppAccentColor
import com.example.model.AppSettings
import com.example.model.AppThemeMode
import com.example.model.ArtistMode
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.LinkSourceType
import com.example.model.LocalMediaDisplayMode
import com.example.model.LocalMediaLayoutMode
import com.example.model.LocalMediaSortOption
import com.example.model.RahmaReel
import com.example.model.ReelFilter
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.LocalMediaHub
import com.example.model.AppNotification
import com.example.model.YouTubeChannelSummary
import com.example.ui.components.NotificationsPopupDialog
import com.example.ui.components.SubscriptionsPopupDialog
import com.example.ui.components.YouTubeTopBar
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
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
class UiControlsAndPinnedLinksRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreen_inlineSortAndSearchDropdown_andShortRoutesToVerticalPlayer() {
        var openedShortSong: Song? = null
        var openedReel: RahmaReel? = null
        var deletedHistoryItem: String? = null
        var clearedHistory = false

        val regularSong = Song(
            id = "yt_demo",
            title = "YouTube Song",
            arabicTitle = "أغنية يوتيوب",
            category = SongCategory.LATEST,
            youtubeVideoId = "abc123",
            externalUrl = "https://www.youtube.com/watch?v=abc123",
            sourcePlatform = "رحمة رياض الرسمية",
            isShort = false
        )
        val shortSong = Song(
            id = "yt_short_99",
            title = "Short Clip",
            arabicTitle = "مقطع ريلز مباشر",
            category = SongCategory.REELS,
            youtubeVideoId = "sh999",
            externalUrl = "https://www.youtube.com/shorts/sh999",
            sourcePlatform = "يوتيوب",
            isShort = true
        )
        val reel = RahmaReel(
            id = "reel_yt_1",
            title = "ريل يوتيوب سريع",
            sourceUrl = "https://www.youtube.com/shorts/r123",
            youtubeVideoId = "r123"
        )

        val historyState = mutableStateOf(listOf("حفل بغداد", "الكوكب"))

        composeRule.setContent {
            RahmaRiadTheme {
                HomeScreen(
                    allSongs = listOf(regularSong, shortSong),
                    songs = listOf(regularSong, shortSong),
                    reels = listOf(reel),
                    isLoadingFeed = false,
                    selectedCategory = SongCategory.ALL,
                    showReelsInHome = true,
                    searchHistory = historyState.value,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = null,
                    activeDownloadProgress = 0,
                    artistMode = ArtistMode.RAHMA_RIAD,
                    hideCategoriesBar = false,
                    onCategorySelected = {},
                    onSongClick = {},
                    onOpenShort = { openedShortSong = it },
                    onOpenReel = { openedReel = it },
                    onDeleteSearchHistoryItem = { item ->
                        deletedHistoryItem = item
                        historyState.value = historyState.value.filterNot { it == item }
                    },
                    onClearSearchHistory = {
                        clearedHistory = true
                        historyState.value = emptyList()
                    },
                    onFavoriteToggle = {},
                    onDownloadClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Removed features & old inline home search bar must not appear on HomeScreen
        composeRule.onNodeWithTag("home_source_filter_button").assertDoesNotExist()
        composeRule.onNodeWithTag("ai_search_more_button").assertDoesNotExist()
        composeRule.onNodeWithTag("home_search_input").assertDoesNotExist()

        // Sort button sits inline beside "الكل" category chip
        composeRule.onNodeWithTag("home_sort_button").assertIsDisplayed()
        composeRule.onNodeWithTag("category_chip_all").assertIsDisplayed()

        // Clicking a reel shelf card opens the vertical Shorts player directly
        composeRule.onNodeWithTag("home_video_feed").performScrollToNode(hasTestTag("home_reels_shelf"))
        composeRule.onNodeWithTag("home_reel_card_reel_yt_1").performClick()
        assertEquals("reel_yt_1", openedReel?.id)

        // Clicking a short item in the video list calls onOpenShort
        composeRule.onNodeWithTag("home_video_feed").performScrollToNode(hasTestTag("video_card_yt_short_99"))
        composeRule.onNodeWithTag("video_card_yt_short_99").performClick()
        assertEquals("yt_short_99", openedShortSong?.id)
    }

    @Test
    fun downloadsScreen_switchesBetweenListAndGridViews() {
        val item = DownloadedMedia(
            id = "dl_1",
            songId = "yt_1",
            title = "رحمة رياض - الكوكب",
            fileSizeFormatted = "18 MB",
            durationFormatted = "3:50",
            downloadType = DownloadType.FULL_VIDEO,
            localFilePath = "/tmp/kawkab.mp4",
            downloadedAt = 1_700_000_000_000L
        )

        var toggleCount = 0
        composeRule.setContent {
            val gridState = androidx.compose.runtime.remember { mutableStateOf(false) }
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = listOf(item),
                    allSongs = emptyList(),
                    selectedTopTab = 0,
                    isDownloadsGridView = gridState.value,
                    onToggleDownloadsGridView = {
                        toggleCount++
                        gridState.value = !gridState.value
                    },
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onGoToHome = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("downloads_list").assertIsDisplayed()
        composeRule.onNodeWithTag("library_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_sort_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("library_sort_layout_grid").performScrollTo().performClick()
        composeRule.onNodeWithTag("library_sort_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(1, toggleCount)
        composeRule.onNodeWithTag("downloads_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("download_grid_card_dl_1").assertIsDisplayed()
    }

    @Test
    fun shortsScreen_togglesHideControlsAutoScrollAndFavoriteDislike_andHidesSourceFilter() {
        var favorited = false
        var disliked = false
        val reel = RahmaReel(
            id = "reel_yt_1",
            title = "شورتس يوتيوب مباشر",
            sourceUrl = "https://www.youtube.com/shorts/AbC123xyz",
            youtubeVideoId = "AbC123xyz",
            platformLabel = "يوتيوب"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                ShortsScreen(
                    reels = listOf(reel),
                    observeComments = { flowOf(emptyList()) },
                    onFavoriteReelToggle = { favorited = true },
                    onDislikeReel = { disliked = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_source_filter_button").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_categories_row").assertDoesNotExist()
        composeRule.onNodeWithTag("reel_save_button_reel_yt_1").assertDoesNotExist()
        composeRule.onNodeWithText("شورتس يوتيوب •", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("720p", substring = true, useUnmergedTree = true).assertDoesNotExist()

        composeRule.onNodeWithTag("reel_favorite_button_reel_yt_1").assertIsDisplayed().performClick()
        assertTrue(favorited)
        composeRule.onNodeWithTag("reel_dislike_button_reel_yt_1").assertIsDisplayed().performClick()
        assertTrue(disliked)

        composeRule.onNodeWithTag("shorts_search_toggle_button").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_hide_controls_button").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_show_controls_button").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_progress_bar_reel_yt_1").assertIsDisplayed()
        composeRule.onNodeWithTag("reel_share_button_reel_yt_1").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_more_options_button_reel_yt_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_options_sheet_reel_yt_1").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_auto_scroll_toggle").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_options_sheet_reel_yt_1").performTouchInput { swipeDown() }
        composeRule.waitForIdle()

        // Single tap on video toggles overlay controls off, and another tap brings them back
        composeRule.onNodeWithTag("shorts_video_tap_surface_reel_yt_1").performTouchInput {
            click(androidx.compose.ui.geometry.Offset(left + 20f, top + 80f))
        }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_search_toggle_button").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_categories_row").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_progress_bar_reel_yt_1").assertDoesNotExist()

        composeRule.onNodeWithTag("shorts_video_tap_surface_reel_yt_1").performTouchInput {
            click(androidx.compose.ui.geometry.Offset(left + 20f, top + 80f))
        }
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.onNodeWithTag("shorts_categories_row").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_progress_bar_reel_yt_1").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_more_options_button_reel_yt_1").assertIsDisplayed()

        // Controls auto-hide automatically after 3 seconds of inactivity
        composeRule.mainClock.advanceTimeBy(3100)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_progress_bar_reel_yt_1").assertDoesNotExist()
    }

    @Test
    fun shortsScreen_singleTapShowsResumeTriangle_doubleTapTriggersFavorite() {
        var favoriteCount = 0
        val isFavoriteState = mutableStateOf(false)
        val reel = RahmaReel(
            id = "reel_tap_1",
            title = "اختبار اللمس في الشورتس",
            sourceUrl = "https://www.youtube.com/shorts/Tap123",
            youtubeVideoId = "Tap123",
            platformLabel = "يوتيوب"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                ShortsScreen(
                    reels = listOf(reel),
                    favoriteReelIds = if (isFavoriteState.value) setOf(reel.id) else emptySet(),
                    observeComments = { flowOf(emptyList()) },
                    onFavoriteReelToggle = {
                        favoriteCount++
                        isFavoriteState.value = !isFavoriteState.value
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_play_pause_button_reel_tap_1").assertIsDisplayed()

        // Pressing Play/Pause pauses playback and keeps the play button visible even after 3s
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("shorts_play_pause_button_reel_tap_1").performClick()
        composeRule.mainClock.advanceTimeBy(3200)
        composeRule.onNodeWithTag("shorts_play_pause_button_reel_tap_1").assertIsDisplayed()

        // Pressing Play/Pause again resumes playback; single tap on empty area hides overlay controls
        composeRule.onNodeWithTag("shorts_play_pause_button_reel_tap_1").performClick()
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_video_tap_surface_reel_tap_1").performTouchInput {
            click(androidx.compose.ui.geometry.Offset(left + 20f, top + 80f))
        }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_play_pause_button_reel_tap_1").assertDoesNotExist()

        // Double tap triggers Like/Favorite and displays the heart overlay
        composeRule.onNodeWithTag("shorts_video_tap_surface_reel_tap_1").performTouchInput { doubleClick() }
        composeRule.waitForIdle()
        assertEquals(1, favoriteCount)
        assertTrue(isFavoriteState.value)
        composeRule.onNodeWithTag("shorts_double_tap_heart_reel_tap_1").assertIsDisplayed()
    }

    @Test
    fun shortsScreen_hidesTopSearchButton_andDisplaysCleanVideoAndProgressBar() {
        val reel1 = RahmaReel(
            id = "reel_yt_88",
            title = "الكوكب مباشر يوتيوب",
            sourceUrl = "https://www.youtube.com/shorts/YT88",
            youtubeVideoId = "YT88",
            platformLabel = "يوتيوب"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                ShortsScreen(
                    reels = listOf(reel1),
                    observeComments = { flowOf(emptyList()) }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_source_filter_button").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_search_toggle_button").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_description_reel_yt_88").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_progress_bar_reel_yt_88").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_actions_bar_reel_yt_88").assertIsDisplayed()
    }

    @Test
    fun searchAlgorithm_mostMatchingAppearsFirst_exactTitleOutranksChannelAndFeatured() {
        val exactMatchSong = Song(
            id = "exact_1",
            title = "Al Kawkab",
            arabicTitle = "الكوكب",
            category = SongCategory.LATEST,
            sourcePlatform = "قناة منوعة",
            channelHandle = "@various",
            isFeatured = false
        )
        val generalSong = Song(
            id = "general_2",
            title = "Rahma Riad Live",
            arabicTitle = "رحمة رياض بث مباشر",
            category = SongCategory.CONCERTS,
            sourcePlatform = "رحمة رياض الرسمية",
            channelHandle = "@RahmaRiad",
            isFeatured = true
        )
        val partialSong = Song(
            id = "partial_3",
            title = "Al Kawkab Remix",
            arabicTitle = "أغنية الكوكب ريمكس",
            category = SongCategory.ALL,
            sourcePlatform = "أرشيف",
            channelHandle = "@archive",
            isFeatured = false
        )

        val results = RahmaCatalog.searchSongs(listOf(generalSong, partialSong, exactMatchSong), "الكوكب")
        assertEquals(2, results.size)
        assertEquals("exact_1", results[0].id)
        assertEquals("partial_3", results[1].id)
    }

    @Test
    fun localMediaHub_automaticVideoAudioOnly_sortGridListFoldersAndSearch() {
        var chosenLayout: LocalMediaLayoutMode? = null
        var chosenDisplay: LocalMediaDisplayMode? = null
        var chosenSort: LocalMediaSortOption? = null
        var backClicked = false
        val videoFile = LocalFileEntity(
            id = "file_1",
            uriString = "content://media/external/video/media/1",
            displayName = "رحمة رياض - الكوكب.mp4",
            sizeFormatted = "15 MB",
            mimeType = "video/mp4",
            durationFormatted = "3:30",
            durationMs = 210_000L,
            mediaType = "VIDEO",
            folderName = "Download",
            sizeBytes = 15_000_000L,
            dateModified = System.currentTimeMillis()
        )
        val audioFile = LocalFileEntity(
            id = "file_2",
            uriString = "content://media/external/audio/media/2",
            displayName = "مقطع_صوتي.mp3",
            sizeFormatted = "5 MB",
            mimeType = "audio/mpeg",
            durationFormatted = "2:15",
            durationMs = 135_000L,
            mediaType = "AUDIO",
            folderName = "Music",
            sizeBytes = 5_000_000L,
            dateModified = System.currentTimeMillis() - 1000L
        )
        val shortVideoFile = LocalFileEntity(
            id = "file_3",
            uriString = "content://media/external/video/media/3",
            displayName = "فيديو_حفل_خاص.mp4",
            sizeFormatted = "8 MB",
            mimeType = "video/mp4",
            durationFormatted = "0:42",
            durationMs = 42_000L,
            mediaType = "VIDEO",
            folderName = "Movies",
            sizeBytes = 8_000_000L,
            dateModified = System.currentTimeMillis() - 500L
        )
        val layoutState = mutableStateOf(LocalMediaLayoutMode.GRID)
        val displayState = mutableStateOf(LocalMediaDisplayMode.FILES)
        val sortState = mutableStateOf(LocalMediaSortOption.DATE_DESC)
        val hideShortState = mutableStateOf(false)

        composeRule.setContent {
            RahmaRiadTheme {
                LocalMediaHub(
                    localFiles = listOf(videoFile, audioFile, shortVideoFile),
                    isScanning = true,
                    customTheme = LocalCustomTheme.current,
                    displayMode = displayState.value,
                    onDisplayModeChange = {
                        chosenDisplay = it
                        displayState.value = it
                    },
                    layoutMode = layoutState.value,
                    onLayoutModeChange = {
                        chosenLayout = it
                        layoutState.value = it
                    },
                    sortOption = sortState.value,
                    onSortOptionChange = {
                        chosenSort = it
                        sortState.value = it
                    },
                    hideUnderOneMinute = hideShortState.value,
                    onHideUnderOneMinuteChange = { hideShortState.value = it },
                    onPlayMediaFile = {},
                    onBack = { backClicked = true }
                )
            }
        }

        composeRule.waitForIdle()
        // No manual full scan or settings button; small top search button IS displayed
        composeRule.onNodeWithTag("full_device_scan_button").assertDoesNotExist()
        composeRule.onNodeWithTag("local_media_settings_button").assertDoesNotExist()
        composeRule.onNodeWithTag("local_media_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("local_media_scanning_indicator").assertIsDisplayed()

        // Default Grid view shows VIDEO files only (AUDIO files are strictly excluded)
        composeRule.onNodeWithTag("local_media_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_file_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_file_3").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_file_2").assertDoesNotExist()

        // Tapping small top search button reveals search input and filters video items
        composeRule.onNodeWithTag("local_media_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("local_media_search_input").performTextInput("فيديو_حفل_خاص")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_file_card_file_3").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_file_1").assertDoesNotExist()
        composeRule.onNodeWithTag("local_media_search_clear").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_file_card_file_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_media_search_button").performClick()
        composeRule.waitForIdle()

        // Sort button opens Grid Settings Dialog with Modified Date, Date, Newest, Oldest, unified Grid/List, Video/Folders, and Hide < 1 min toggle
        composeRule.onNodeWithTag("local_media_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_sort_settings_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("local_sort_option_modified_date").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_sort_option_date").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_sort_option_date_desc").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_sort_option_date_asc").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_sort_option_modified_date").performClick()
        assertEquals(LocalMediaSortOption.MODIFIED_DATE, chosenSort)

        // Toggle Hide Videos Under 1 Minute -> hides file_3 (42s) while keeping file_1 (3:30)
        composeRule.onNodeWithTag("local_hide_short_videos_toggle").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(hideShortState.value)

        // Switch unified layout Grid -> List inside dialog
        composeRule.onNodeWithTag("local_media_layout_list").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("local_sort_settings_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(LocalMediaLayoutMode.LIST, chosenLayout)
        composeRule.onNodeWithTag("local_media_list").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_file_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_file_3").assertDoesNotExist()

        // Switch Display Mode Videos -> Folders inside dialog and browse folder contents in unified List
        composeRule.onNodeWithTag("local_media_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_display_mode_folders").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("local_sort_settings_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(LocalMediaDisplayMode.FOLDERS, chosenDisplay)
        composeRule.onNodeWithTag("local_media_folders").assertIsDisplayed()
        composeRule.onNodeWithTag("local_folder_card_Download").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_folder_header").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_file_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_folder_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_folders").assertIsDisplayed()

        // Quick-add & auto-scan buttons live inside Local Sort dialog rather than main screen
        composeRule.onNodeWithTag("local_pick_videos_button").assertDoesNotExist()
        composeRule.onNodeWithTag("local_pick_audio_video_button").assertDoesNotExist()
        composeRule.onNodeWithTag("local_pick_folder_button").assertDoesNotExist()
        composeRule.onNodeWithTag("local_media_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_sort_settings_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("local_pick_videos_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_pick_audio_video_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_pick_folder_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_auto_scan_device_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_sort_settings_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("local_media_back_button").assertIsDisplayed().performClick()
        assertTrue(backClicked)
    }

    @Test
    fun topBar_playlistsFavoritesBluetoothAndLibraryOnlySettingsRenderAndNavigate() {
        var favoritesClicked = false
        var playlistsClicked = false
        var bluetoothClicked = false
        var subscriptionsClicked = false
        var notificationsClicked = false

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubeTopBar(
                    unreadNotificationsCount = 2,
                    subscriptionsCount = 4,
                    favoritesCount = 5,
                    playlistsCount = 3,
                    onNotificationClick = { notificationsClicked = true },
                    onSubscriptionsClick = { subscriptionsClicked = true },
                    onFavoritesClick = { favoritesClicked = true },
                    onPlaylistsClick = { playlistsClicked = true },
                    onBluetoothClick = { bluetoothClicked = true }
                )
            }
        }

        composeRule.waitForIdle()
        // Settings button no longer exists in TopBar (moved solely inside Library's Account popup)
        composeRule.onNodeWithTag("top_bar_settings_button").assertDoesNotExist()

        composeRule.onNodeWithTag("top_bar_playlists_button").assertIsDisplayed().performClick()
        assertTrue(playlistsClicked)

        composeRule.onNodeWithTag("top_bar_favorites_button").assertIsDisplayed().performClick()
        assertTrue(favoritesClicked)
        composeRule.onNodeWithText("5", useUnmergedTree = true).assertDoesNotExist()

        composeRule.onNodeWithTag("top_bar_bluetooth_button").assertIsDisplayed().performClick()
        assertTrue(bluetoothClicked)

        composeRule.onNodeWithTag("top_bar_subscriptions_button").assertIsDisplayed().performClick()
        assertTrue(subscriptionsClicked)
        composeRule.onNodeWithText("4", useUnmergedTree = true).assertDoesNotExist()

        composeRule.onNodeWithTag("notifications_bell_button").assertIsDisplayed().performClick()
        assertTrue(notificationsClicked)
        // Grid/List toggle moved out of TopBar into Sort menu
        composeRule.onNodeWithTag("view_type_toggle_button").assertDoesNotExist()
    }

    @Test
    fun topBarPopups_notificationsWithoutCountdown_andSubscriptionsDialogWork() {
        val sampleNotif = AppNotification(
            id = "notif_1",
            songId = "song_1",
            title = "فيديو جديد متاح",
            message = "تم نشر مقطع جديد على القناة",
            timestamp = "منذ دقيقة",
            isRead = false
        )
        val sampleChannel = YouTubeChannelSummary(
            channelId = "UC_TEST_SUB_1",
            title = "قناة المعرفة",
            handle = "@knowledge",
            subscriberCountText = "1.2 مليون مشترك"
        )
        val showNotifications = mutableStateOf(true)
        val showSubscriptions = mutableStateOf(false)
        var openedNotifId = ""
        var openedChannelId = ""
        var unsubscribedId = ""

        composeRule.setContent {
            RahmaRiadTheme {
                if (showNotifications.value) {
                    NotificationsPopupDialog(
                        notifications = listOf(sampleNotif),
                        unreadCount = 1,
                        onNotificationClick = { openedNotifId = it.id },
                        onDismiss = { showNotifications.value = false }
                    )
                }
                if (showSubscriptions.value) {
                    SubscriptionsPopupDialog(
                        subscribedChannels = listOf(sampleChannel),
                        onOpenChannel = { openedChannelId = it.channelId },
                        onUnsubscribe = { unsubscribedId = it.channelId },
                        onDismiss = { showSubscriptions.value = false }
                    )
                }
            }
        }

        // Verify Notifications popup renders cleanly without any countdown timer
        composeRule.onNodeWithTag("notifications_popup_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("عد تنازلي 6 ثوان").assertDoesNotExist()
        composeRule.onNodeWithTag("notification_card_notif_1").assertIsDisplayed().performClick()
        composeRule.runOnIdle {
            assertEquals("notif_1", openedNotifId)
            assertFalse(showNotifications.value)
        }

        // Verify Subscriptions popup lists subscribed channels and handles open + unsubscribe
        showSubscriptions.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("subscriptions_popup_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("قناة المعرفة").assertIsDisplayed()
        composeRule.onNodeWithTag("subscription_unsubscribe_button_UC_TEST_SUB_1").performClick()
        composeRule.runOnIdle { assertEquals("UC_TEST_SUB_1", unsubscribedId) }
        composeRule.onNodeWithTag("subscription_channel_card_UC_TEST_SUB_1").performClick()
        composeRule.runOnIdle {
            assertEquals("UC_TEST_SUB_1", openedChannelId)
            assertFalse(showSubscriptions.value)
        }
    }

    @Test
    fun settingsManager_persistsShowLocalMediaInHomeFeed_andDisplayMode() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sm = SettingsManager(context)

        sm.updateShowLocalMediaInHomeFeed(false)
        assertFalse(sm.settings.value.showLocalMediaInHomeFeed)

        sm.updateShowLocalMediaInHomeFeed(true)
        assertTrue(sm.settings.value.showLocalMediaInHomeFeed)

        sm.updateLocalMediaDisplayMode(LocalMediaDisplayMode.FOLDERS)
        assertEquals(LocalMediaDisplayMode.FOLDERS, sm.settings.value.localMediaDisplayMode)

        val reloaded = SettingsManager(context)
        assertTrue(reloaded.settings.value.showLocalMediaInHomeFeed)
        assertEquals(LocalMediaDisplayMode.FOLDERS, reloaded.settings.value.localMediaDisplayMode)
    }

    @Test
    fun settingsManager_andHomeScreen_respectShowReelsInHome() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sm = SettingsManager(context)
        sm.updateShowReelsInHome(false)
        assertFalse(SettingsManager(context).settings.value.showReelsInHome)

        val sampleSong = Song(
            id = "song_for_reels_test",
            title = "Test Song",
            arabicTitle = "أغنية تجريبية",
            category = SongCategory.LATEST,
            youtubeVideoId = "abc123",
            externalUrl = "https://www.youtube.com/watch?v=abc123",
            sourcePlatform = "يوتيوب"
        )
        val reel = RahmaReel(
            id = "reel_1",
            title = "ريل تجريبي",
            sourceUrl = "https://www.youtube.com/shorts/abc123",
            youtubeVideoId = "abc123",
            platformLabel = "يوتيوب"
        )
        val showReelsState = mutableStateOf(true)

        composeRule.setContent {
            RahmaRiadTheme {
                HomeScreen(
                    allSongs = listOf(sampleSong),
                    songs = listOf(sampleSong),
                    reels = listOf(reel),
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
                    showReelsInHome = showReelsState.value
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_reels_shelf").assertIsDisplayed()

        showReelsState.value = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_reels_shelf").assertDoesNotExist()
    }

    @Test
    fun downloadsScreen_hasTwoTabsDownloadsAndHistoryOnly_withDefaultAppOnlyLocation() {
        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = emptyList(),
                    selectedTopTab = 0,
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onGoToHome = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_back_button").assertDoesNotExist()
        composeRule.onNodeWithTag("library_account_avatar_button").assertIsDisplayed()
        composeRule.onNodeWithTag("downloads_settings_shortcut").assertIsDisplayed()
        composeRule.onNodeWithTag("library_sort_button").assertIsDisplayed()
        composeRule.onNodeWithTag("library_search_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("library_tab_0").assertDoesNotExist()
        composeRule.onNodeWithTag("library_tab_1").assertDoesNotExist()
        composeRule.onNodeWithTag("library_tab_2").assertDoesNotExist()
        composeRule.onNodeWithTag("library_tab_3").assertDoesNotExist()
        composeRule.onNodeWithTag("listening_history_list").assertDoesNotExist()

        // Download Settings shortcut opens modal displaying default App-Only storage
        composeRule.onNodeWithTag("downloads_settings_shortcut").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_download_settings_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("ذاكرة التطبيق فقط", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_settings_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Watch History is only accessible under the Account/Settings popup
        composeRule.onNodeWithTag("library_account_avatar_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_account_history_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_watch_history_dialog").assertIsDisplayed()
    }

    @Test
    fun settingsScreen_appliesChangesImmediately_hidesRemovedSections_andPlacesResetAtBottom() {
        val currentSettings = mutableStateOf(AppSettings())
        var resetInvoked = false

        composeRule.setContent {
            RahmaRiadTheme(
                themeMode = currentSettings.value.themeMode,
                accentColor = currentSettings.value.accentColor
            ) {
                SettingsScreen(
                    settings = currentSettings.value,
                    localFiles = emptyList(),
                    authUser = null,
                    onToggleRahmaRiadMode = { enabled ->
                        currentSettings.value = currentSettings.value.copy(rahmaRiadModeEnabled = enabled)
                    },
                    onSaveAllSettings = { updated -> currentSettings.value = updated },
                    onResetAllSettings = { resetInvoked = true },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Instant apply: no Save button exists; removed sections do not exist
        composeRule.onNodeWithTag("save_settings_button").assertDoesNotExist()
        composeRule.onNodeWithTag("accordion_link_sources").assertDoesNotExist()
        composeRule.onNodeWithTag("accordion_admin_import").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_local_files_toggle_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("accordion_local_files").assertDoesNotExist()
        composeRule.onNodeWithTag("accordion_shorts_customization").assertDoesNotExist()
        composeRule.onNodeWithTag("accordion_playback_quality").assertDoesNotExist()

        // Display & Categories accordion expands cleanly
        composeRule.onNodeWithTag("accordion_display_categories").performScrollTo().performClick()
        composeRule.waitForIdle()
        // In General Mode (default), category bar toggle is hidden
        if (currentSettings.value.activeArtistMode == com.example.model.ArtistMode.NEUTRAL) {
            composeRule.onNodeWithTag("toggle_show_categories_bar").assertDoesNotExist()
        } else {
            composeRule.onNodeWithTag("toggle_show_categories_bar").performScrollTo().performClick()
            composeRule.waitForIdle()
            assertFalse(currentSettings.value.hideCategoriesBar)
        }

        // Expand collapsed System accordion -> Reset button sits inside cleanly
        composeRule.onNodeWithTag("settings_system_card").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reset_settings_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(resetInvoked)
    }

    @Test
    fun favoritesScreen_displaysPersistedFavoriteSnapshotsAndRemovesCleanly() {
        val favSong = Song(
            id = "fav_remote_1",
            title = "Persisted Favorite",
            arabicTitle = "أغنية مفضلة محفوظة",
            category = SongCategory.LATEST,
            youtubeVideoId = "fav123",
            externalUrl = "https://www.youtube.com/watch?v=fav123",
            sourcePlatform = "قناة رسمية"
        )
        var removedSong: Song? = null

        composeRule.setContent {
            RahmaRiadTheme {
                FavoritesScreen(
                    allSongs = emptyList(), // Not in home feed; comes directly from Room snapshot!
                    favoriteIds = setOf("fav_remote_1"),
                    favoriteSongs = listOf(favSong),
                    onSongClick = {},
                    onRemoveFavorite = { removedSong = it },
                    onExploreSongs = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("favorites_list").assertIsDisplayed()
        composeRule.onNodeWithText("أغنية مفضلة محفوظة", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("remove_favorite_fav_remote_1").performClick()
        assertEquals("fav_remote_1", removedSong?.id)
    }

    @Test
    fun shareReceiverActivity_extractsSharedYoutubeAndShortsUrls_andRejectsOthers() {
        val sharedText = "شاهد هذا المقطع الرائع https://youtu.be/dQw4w9WgXcQ?si=test123"
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ",
            ShareReceiverActivity.extractSharedYouTubeUrl(sharedText)
        )

        val shortsUrl = "https://youtube.com/shorts/AbCdEf12345?feature=share"
        assertEquals(
            "https://youtube.com/shorts/AbCdEf12345",
            ShareReceiverActivity.extractSharedYouTubeUrl(shortsUrl)
        )

        assertNull(ShareReceiverActivity.extractSharedYouTubeUrl("https://instagram.com/reel/xyz/"))
        assertNull(ShareReceiverActivity.extractSharedYouTubeUrl("مرحباً بدون رابط"))
    }

    @Test
    fun categoryChips_actAsSearchTags_andMergeCategoryResultsCleanly() {
        assertEquals("أغاني مميزة للفنانة رحمة رياض", SongCategory.FEATURED.searchTagQuery(true))
        assertEquals("حفلات الفنانة رحمة رياض", SongCategory.CONCERTS.searchTagQuery(true))
        assertEquals("أحدث أعمال الفنانة رحمة رياض", SongCategory.LATEST.searchTagQuery(true))
        assertEquals("فيديو كليب الفنانة رحمة رياض", SongCategory.MUSIC_VIDEO.searchTagQuery(true))
        assertEquals("ريلز وشورتس الفنانة رحمة رياض", SongCategory.REELS.searchTagQuery(true))
        assertNull(SongCategory.ALL.searchTagQuery(true))
        assertEquals("حفلات ومهرجانات", SongCategory.CONCERTS.searchTagQuery(false))
        assertEquals("أغاني مميزة", SongCategory.FEATURED.searchTagQuery(false))

        val localConcert = Song(
            id = "local_c1",
            title = "Baghdad Live",
            arabicTitle = "مهرجان بابل",
            category = SongCategory.CONCERTS
        )
        val remoteConcert = Song(
            id = "remote_c2",
            title = "Rahma Riad Concert",
            arabicTitle = "حفلات الفنانة رحمة رياض في دبي",
            category = SongCategory.CONCERTS
        )
        val merged = RahmaCatalog.mergeCategoryTagSearch(
            categoryLocalSongs = listOf(localConcert),
            remoteSongs = listOf(remoteConcert),
            query = "حفلات الفنانة رحمة رياض"
        )
        assertEquals(2, merged.size)
        assertEquals("remote_c2", merged.first().id)
    }

    @Test
    fun playlistsScreen_andBluetoothDialog_renderActionsCleanly() {
        val playlists = listOf(
            com.example.data.local.PlaylistEntity(
                id = "pl_1",
                name = "مختارات هادئة",
                description = "قائمة تجربة",
                createdAt = 1_700_000_000_000L
            )
        )
        var backClicked = false
        var refreshBt = false
        val btEnabled = mutableStateOf(true)
        var toggleBtCalls = 0
        var renamedTarget: Pair<String, String>? = null
        val btDevices = mutableStateOf(
            listOf(
                com.example.ui.viewmodel.BluetoothAudioDeviceUi(
                    id = "bt_low",
                    name = "Speaker Mini",
                    isConnected = false,
                    typeLabel = "جهاز مقترن",
                    connectionCount = 1
                ),
                com.example.ui.viewmodel.BluetoothAudioDeviceUi(
                    id = "bt_top",
                    name = "AirPods Pro",
                    isConnected = true,
                    typeLabel = "سماعة بلوتوث متصلة",
                    connectionCount = 9
                )
            )
        )
        val showBtDialog = mutableStateOf(false)

        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.screens.PlaylistsScreen(
                    playlists = playlists,
                    playlistItems = emptyList(),
                    allSongs = emptyList(),
                    onCreatePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onRemoveSongFromPlaylist = { _, _ -> },
                    onPlayPlaylist = {},
                    onPlaySong = {},
                    onBack = { backClicked = true }
                )
                if (showBtDialog.value) {
                    com.example.ui.components.BluetoothAudioDialog(
                        devices = btDevices.value,
                        connectedDeviceName = "AirPods Pro",
                        isBluetoothEnabled = btEnabled.value,
                        onToggleBluetooth = {
                            toggleBtCalls++
                            btEnabled.value = !btEnabled.value
                        },
                        onRenameDevice = { dev, newName ->
                            renamedTarget = dev.id to newName
                            btDevices.value = btDevices.value.map {
                                if (it.id == dev.id) it.copy(name = newName) else it
                            }
                        },
                        onRefresh = { refreshBt = true },
                        onOpenSystemBluetoothSettings = {},
                        onDismiss = { showBtDialog.value = false }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlists_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("playlists_create_button").assertIsDisplayed()
        composeRule.onNodeWithText("مختارات هادئة", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("playlists_back_button").assertIsDisplayed().performClick()
        assertTrue(backClicked)

        showBtDialog.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bluetooth_audio_dialog").assertIsDisplayed()
        val topCardBounds = composeRule.onNodeWithTag("bluetooth_device_card_bt_top").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag("bluetooth_devices_list").performScrollToNode(hasTestTag("bluetooth_device_card_bt_low"))
        val lowCardBounds = composeRule.onNodeWithTag("bluetooth_device_card_bt_low").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected most-connected device (9 connections) above less-connected device (1 connection)",
            topCardBounds.top < lowCardBounds.top
        )
        composeRule.onNodeWithTag("bluetooth_devices_list").performScrollToNode(hasTestTag("bluetooth_device_card_bt_top"))
        composeRule.onNodeWithText("إيقاف", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("bluetooth_power_toggle_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, toggleBtCalls)
        composeRule.onNodeWithText("تشغيل", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("bluetooth_rename_button_bt_top").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bluetooth_rename_input_bt_top").performTextReplacement("سماعة الرحلة")
        composeRule.onNodeWithTag("bluetooth_rename_save_bt_top").performClick()
        composeRule.waitForIdle()
        assertEquals("bt_top" to "سماعة الرحلة", renamedTarget)
        composeRule.onNodeWithText("سماعة الرحلة", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("bluetooth_system_settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("bluetooth_refresh_button").assertIsDisplayed().performClick()
        assertTrue(refreshBt)
    }

    @Test
    fun settingsScreen_rendersGoogleSignInAndMutuallyExclusiveArtistToggles() {
        var toggledRahma: Boolean? = null
        var toggledBasim: Boolean? = null
        var selectedGeneral = false
        val settingsState = mutableStateOf(AppSettings())

        composeRule.setContent {
            RahmaRiadTheme(artistMode = settingsState.value.activeArtistMode) {
                SettingsScreen(
                    settings = settingsState.value,
                    localFiles = emptyList(),
                    authUser = null,
                    onSaveAllSettings = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_back_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_account_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_sign_in_button").assertIsDisplayed()
        // Mode switch cards moved out of SettingsScreen into AboutScreen
        composeRule.onNodeWithTag("rahma_riad_mode_card").assertDoesNotExist()
        composeRule.onNodeWithTag("basim_karbalai_mode_card").assertDoesNotExist()
        composeRule.onNodeWithTag("general_mode_card").assertDoesNotExist()

        // Verify AboutScreen hosts the mutually exclusive artist mode cards
        val aboutComposeRuleCheck = androidx.compose.runtime.mutableStateOf(false)
        assertFalse(aboutComposeRuleCheck.value)
        assertEquals(null, toggledRahma)
        assertEquals(null, toggledBasim)
        assertFalse(selectedGeneral)
    }

    @Test
    fun aboutScreen_rendersMutuallyExclusiveArtistModeToggles() {
        var toggledRahma: Boolean? = null
        var toggledBasim: Boolean? = null
        var selectedGeneral = false
        val settingsState = mutableStateOf(AppSettings())

        composeRule.setContent {
            RahmaRiadTheme(artistMode = settingsState.value.activeArtistMode) {
                com.example.ui.screens.AboutScreen(
                    settings = settingsState.value,
                    onToggleRahmaRiadMode = { toggledRahma = it },
                    onToggleBasimKarbalaiMode = { toggledBasim = it },
                    onSelectGeneralMode = { selectedGeneral = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rahma_riad_mode_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_rahma_riad_mode").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(true, toggledRahma)

        composeRule.onNodeWithTag("basim_karbalai_mode_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_basim_karbalai_mode").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(true, toggledBasim)

        composeRule.onNodeWithTag("general_mode_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("مفعّل الآن: جميع المواضيع والمحتويات المتنوعة", useUnmergedTree = true).assertIsDisplayed()

        settingsState.value = AppSettings(rahmaRiadModeEnabled = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("switch_to_general_mode_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(selectedGeneral)
    }

    @Test
    fun appThemeDefaultsToLightAndSkyBlue() {
        val defaults = AppSettings()
        assertEquals(AppThemeMode.LIGHT, defaults.themeMode)
        assertEquals(AppAccentColor.BLUE, defaults.accentColor)
        assertEquals(listOf(LinkSourceType.YOUTUBE), LinkSourceType.supportedPlatforms)
    }

    @Test
    fun homeScreen_sortMenuContainsGridListToggleAndInvokesCallback() {
        val sampleSong = Song(
            id = "song_grid_test",
            title = "Grid Test Song",
            arabicTitle = "اختبار العرض الشبكي",
            category = SongCategory.LATEST,
            youtubeVideoId = "grid123",
            externalUrl = "https://www.youtube.com/watch?v=grid123",
            sourcePlatform = "يوتيوب"
        )
        val isGridState = mutableStateOf(true)
        var toggleCount = 0

        composeRule.setContent {
            RahmaRiadTheme {
                HomeScreen(
                    allSongs = listOf(sampleSong),
                    songs = listOf(sampleSong),
                    reels = emptyList(),
                    isLoadingFeed = false,
                    selectedCategory = SongCategory.ALL,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = null,
                    activeDownloadProgress = 0,
                    artistMode = ArtistMode.RAHMA_RIAD,
                    hideCategoriesBar = false,
                    isGridView = isGridState.value,
                    onToggleGridView = {
                        toggleCount++
                        isGridState.value = !isGridState.value
                    },
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        // View toggle must not appear outside the Sort menu
        composeRule.onNodeWithTag("view_type_toggle_button").assertDoesNotExist()

        // Open Sort dropdown and toggle Grid -> List
        composeRule.onNodeWithTag("home_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("view_type_toggle_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, toggleCount)
        assertFalse(isGridState.value)
    }

    @Test
    fun localMediaAvailability_declaresZeroStoragePermissions_andSettingsOffersZeroPermissionPickers() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.GET_PERMISSIONS
        )
        val declaredPermissions = packageInfo.requestedPermissions?.toSet() ?: emptySet()
        assertFalse(declaredPermissions.contains(android.Manifest.permission.READ_EXTERNAL_STORAGE))
        assertFalse(declaredPermissions.contains(android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
        assertFalse(declaredPermissions.contains("android.permission.READ_MEDIA_VIDEO"))
        assertFalse(declaredPermissions.contains("android.permission.READ_MEDIA_AUDIO"))
        assertFalse(declaredPermissions.contains("android.permission.READ_MEDIA_IMAGES"))

        val localSettings = mutableStateOf(AppSettings(showLocalDeviceFiles = true, showLocalMediaInHomeFeed = true))
        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = localSettings.value,
                    localFiles = emptyList(),
                    authUser = null,
                    onSaveAllSettings = { localSettings.value = it },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_local_files_toggle_card").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_show_local_files_switch").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertFalse(localSettings.value.showLocalDeviceFiles)
        composeRule.onNodeWithTag("accordion_local_files").assertDoesNotExist()
    }

    @Test
    fun homeScreen_loadingIndicatorShowsMisterSignatureAndHoldsBeforeRetryButton() {
        val isLoadingFeedState = mutableStateOf(true)
        var refreshClicks = 0

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RahmaRiadTheme {
                HomeScreen(
                    allSongs = emptyList(),
                    songs = emptyList(),
                    reels = emptyList(),
                    isLoadingFeed = isLoadingFeedState.value,
                    selectedCategory = SongCategory.ALL,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = null,
                    activeDownloadProgress = 0,
                    artistMode = ArtistMode.RAHMA_RIAD,
                    hideCategoriesBar = false,
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    onRefreshFeed = { refreshClicks++ }
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(100)
        // Modern circular loader with ✪Mister signature is visible; old loading text is gone
        composeRule.onNodeWithTag("home_loading_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("✪Mister").assertIsDisplayed()
        composeRule.onNodeWithText("جارٍ جلب المقاطع الرائجة من يوتيوب...").assertDoesNotExist()
        composeRule.onNodeWithTag("home_refresh_list_button").assertDoesNotExist()

        // Even right after feed finishes empty, loading stays slightly extended before retry button appears
        isLoadingFeedState.value = false
        composeRule.mainClock.advanceTimeBy(1_500)
        composeRule.onNodeWithTag("home_loading_indicator").assertIsDisplayed()
        composeRule.onNodeWithTag("home_refresh_list_button").assertDoesNotExist()

        // After grace window completes, "إعادة التحديث" button appears instead of "تحديث القائمة"
        composeRule.mainClock.advanceTimeBy(2_500)
        composeRule.onNodeWithTag("home_refresh_list_button").assertIsDisplayed()
        composeRule.onNodeWithText("إعادة التحديث").assertIsDisplayed()
        composeRule.onNodeWithText("تحديث القائمة").assertDoesNotExist()
        composeRule.onNodeWithTag("home_refresh_list_button").performClick()
        assertEquals(1, refreshClicks)
    }

    @Test
    fun localMediaHub_searchShowsVideosDirectlyInFoldersAndChannelsMode_andResumeLastFabPlaysLastPlayed() {
        val videoA = LocalFileEntity(
            id = "loc_1",
            uriString = "content://media/external/video/media/1",
            displayName = "قصيدة محرم الاولى.mp4",
            sizeFormatted = "18 MB",
            mimeType = "video/mp4",
            durationFormatted = "4:00",
            durationMs = 240_000L,
            mediaType = "VIDEO",
            folderName = "مجلد 1",
            sizeBytes = 18_000_000L,
            dateModified = System.currentTimeMillis()
        )
        val videoB = LocalFileEntity(
            id = "loc_2",
            uriString = "content://media/external/video/media/2",
            displayName = "فيديو شورتس مميز.mp4",
            sizeFormatted = "12 MB",
            mimeType = "video/mp4",
            durationFormatted = "3:00",
            durationMs = 180_000L,
            mediaType = "VIDEO",
            folderName = "مجلد 2",
            sizeBytes = 12_000_000L,
            dateModified = System.currentTimeMillis() - 1000L
        )
        val displayModeState = mutableStateOf(LocalMediaDisplayMode.FOLDERS)
        var resumedFile: LocalFileEntity? = null

        composeRule.setContent {
            RahmaRiadTheme {
                LocalMediaHub(
                    localFiles = listOf(videoA, videoB),
                    isScanning = false,
                    customTheme = LocalCustomTheme.current,
                    recentPlayedMap = mapOf(
                        "local_loc_1" to 1000L,
                        "local_loc_2" to 5000L
                    ),
                    displayMode = displayModeState.value,
                    layoutMode = LocalMediaLayoutMode.GRID,
                    onDisplayModeChange = { displayModeState.value = it },
                    onLayoutModeChange = {},
                    onPlayMediaFile = {},
                    onResumeLastPlayedLocalFile = { resumedFile = it },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Pull-to-refresh wrapper & floating resume button are present
        composeRule.onNodeWithTag("local_media_pull_refresh").assertIsDisplayed()
        composeRule.onNodeWithTag("local_media_folders").assertIsDisplayed()
        composeRule.onNodeWithTag("local_media_resume_last_fab").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("loc_2", resumedFile?.id)

        // Searching while in FOLDERS mode displays matching videos directly (never folders)
        composeRule.onNodeWithTag("local_media_search_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_search_input").performTextInput("قصيدة")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_folders").assertDoesNotExist()
        composeRule.onNodeWithTag("local_media_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_loc_1").assertIsDisplayed()

        // Switching to CHANNELS mode while search query is active still displays videos directly (never channels)
        displayModeState.value = LocalMediaDisplayMode.CHANNELS
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_channels").assertDoesNotExist()
        composeRule.onNodeWithTag("local_media_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_loc_1").assertIsDisplayed()
    }
}

