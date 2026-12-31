package com.example

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalFileEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.model.ChannelPlaylist
import com.example.model.ChannelVideoLayoutMode
import com.example.model.ChannelVideoSortMode
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.LocalMediaLayoutMode
import com.example.model.LocalMediaSortOption
import com.example.model.RahmaReel
import com.example.model.RecentPlayedItem
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.LocalMediaHub
import com.example.ui.screens.ChannelScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.viewmodel.ChannelUiState
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ScreenTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
class PaginationPlaylistSortAndNavTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSongs(count: Int, prefix: String = "pl"): List<Song> =
        (1..count).map { index ->
            Song(
                id = "${prefix}_song_$index",
                title = "Track $index",
                arabicTitle = "مقطع رقم $index",
                category = SongCategory.LATEST,
                durationFormatted = "3:20",
                viewsCount = "${count - index + 1}00 ألف مشاهدة",
                youtubeVideoId = "${prefix}_yt_$index",
                externalUrl = "https://www.youtube.com/watch?v=${prefix}_yt_$index",
                sourcePlatform = "قناة التجربة"
            )
        }

    @Test
    fun bottomNavTabSelected_firstTapSwitchesWithoutRefresh_secondTapEmitsRefreshSignal() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (com.google.firebase.FirebaseApp.getApps(app).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(
                app,
                com.google.firebase.FirebaseOptions.Builder()
                    .setProjectId("test-project")
                    .setApplicationId("1:123456:android:test")
                    .setApiKey("test-api-key")
                    .build()
            )
        }
        val vm = MainViewModel(app)

        // Initial tab is HOME; no refresh signal yet
        assertEquals(ScreenTab.HOME, vm.uiState.value.currentTab)
        assertNull(vm.uiState.value.tabRefreshSignal)

        // First tap on SHORTS -> switches to SHORTS without emitting refresh signal
        vm.onBottomNavTabSelected(ScreenTab.SHORTS)
        assertEquals(ScreenTab.SHORTS, vm.uiState.value.currentTab)
        assertNull(vm.uiState.value.tabRefreshSignal)

        // Second tap on SHORTS -> triggers refresh signal for SHORTS
        vm.onBottomNavTabSelected(ScreenTab.SHORTS)
        val shortsSignal = vm.uiState.value.tabRefreshSignal
        assertNotNull(shortsSignal)
        assertEquals(ScreenTab.SHORTS, shortsSignal?.first)

        // First tap on DOWNLOADS -> switches cleanly without updating tabRefreshSignal
        vm.onBottomNavTabSelected(ScreenTab.DOWNLOADS)
        assertEquals(ScreenTab.DOWNLOADS, vm.uiState.value.currentTab)
        assertEquals(shortsSignal, vm.uiState.value.tabRefreshSignal)

        // Second tap on DOWNLOADS -> triggers new refresh signal for DOWNLOADS
        vm.onBottomNavTabSelected(ScreenTab.DOWNLOADS)
        val downloadsSignal = vm.uiState.value.tabRefreshSignal
        assertEquals(ScreenTab.DOWNLOADS, downloadsSignal?.first)
        assertNotEquals(shortsSignal?.second, downloadsSignal?.second)

        // First tap on LOCAL_FILES switches cleanly; second tap refreshes
        vm.onBottomNavTabSelected(ScreenTab.LOCAL_FILES)
        assertEquals(ScreenTab.LOCAL_FILES, vm.uiState.value.currentTab)
        assertEquals(downloadsSignal, vm.uiState.value.tabRefreshSignal)

        vm.onBottomNavTabSelected(ScreenTab.LOCAL_FILES)
        val localSignal = vm.uiState.value.tabRefreshSignal
        assertEquals(ScreenTab.LOCAL_FILES, localSignal?.first)
        assertNotEquals(downloadsSignal?.second, localSignal?.second)
    }

    @Test
    fun channelScreen_playlistDetail_supportsSortAndViewMenu_andLoadMore() {
        val videos = sampleSongs(2, prefix = "chpl")
        val playlist = ChannelPlaylist(
            id = "PL_SORT_1",
            title = "قائمة منوعة",
            videoCountText = "20 فيديو",
            videoCount = 20,
            channelId = "UC_CH_1",
            channelTitle = "قناة النور",
            channelHandle = "@alnoor",
            firstVideoId = "chpl_yt_1"
        )
        var playlistSortMode by mutableStateOf(ChannelVideoSortMode.NEWEST)
        var playlistLayoutMode by mutableStateOf(ChannelVideoLayoutMode.LIST)
        var loadMorePlaylistsClicks = 0
        var loadMorePlaylistVideosClicks = 0
        var openedPlaylist by mutableStateOf<ChannelPlaylist?>(null)

        composeRule.setContent {
            RahmaRiadTheme {
                ChannelScreen(
                    channelState = ChannelUiState(
                        channelId = "UC_CH_1",
                        channelTitle = "قناة النور",
                        selectedChannelTab = 2,
                        videos = videos,
                        playlists = listOf(playlist),
                        selectedPlaylist = playlist.takeIf { openedPlaylist != null },
                        selectedPlaylistVideos = if (openedPlaylist != null) videos else emptyList(),
                        playlistContinuationToken = "REAL_YT_PLAYLIST_PAGE_2",
                        playlistSortMode = playlistSortMode,
                        playlistLayoutMode = playlistLayoutMode
                    ),
                    savedPlaylistIds = emptySet(),
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    onSelectTab = {},
                    onToggleSubscribe = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    onChangePlaylistSortMode = { playlistSortMode = it },
                    onChangePlaylistLayoutMode = { playlistLayoutMode = it },
                    onLoadMorePlaylists = { loadMorePlaylistsClicks++ },
                    onLoadMorePlaylistVideos = { loadMorePlaylistVideosClicks++ },
                    onOpenPlaylist = { openedPlaylist = it },
                    onClosePlaylistDetail = { openedPlaylist = null },
                    onPlayPlaylist = {},
                    onSavePlaylistToMyPlaylists = {},
                    onBack = {}
                )
            }
        }

        // Playlists tab has endless "عرض المزيد" footer
        composeRule.onNodeWithTag("channel_playlists_list")
            .performScrollToNode(hasTestTag("channel_load_more_playlists_button"))
        composeRule.onNodeWithTag("channel_load_more_playlists_button").assertIsDisplayed().performClick()
        assertEquals(1, loadMorePlaylistsClicks)

        // Open playlist detail
        composeRule.onNodeWithTag("channel_playlists_list")
            .performScrollToNode(hasTestTag("channel_playlist_card_PL_SORT_1"))
        composeRule.onNodeWithTag("channel_playlist_card_PL_SORT_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("channel_playlist_detail").assertIsDisplayed()

        // Sort button opens menu with الأحدث / الأقدم / حسب المشاهدة / عرض القائمة / عرض الشبكة
        composeRule.onNodeWithTag("channel_playlist_detail")
            .performScrollToNode(hasTestTag("channel_playlist_sort_button"))
        composeRule.onNodeWithTag("channel_playlist_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("channel_playlist_sort_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_playlist_sort_newest").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_playlist_sort_oldest").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_playlist_sort_popular").assertIsDisplayed().performClick()
        assertEquals(ChannelVideoSortMode.POPULAR, playlistSortMode)

        composeRule.onNodeWithTag("channel_playlist_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("channel_playlist_layout_list").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_playlist_layout_grid").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(ChannelVideoLayoutMode.GRID, playlistLayoutMode)
        composeRule.onNodeWithTag("channel_playlist_detail")
            .performScrollToNode(hasTestTag("grid_video_card_chpl_song_1"))
        composeRule.onNodeWithTag("grid_video_card_chpl_song_1").assertIsDisplayed()

        // Endless "عرض المزيد" inside Playlist Detail
        composeRule.onNodeWithTag("channel_playlist_detail")
            .performScrollToNode(hasTestTag("channel_playlist_load_more_button"))
        composeRule.onNodeWithTag("channel_playlist_load_more_button").assertIsDisplayed().performClick()
        assertEquals(1, loadMorePlaylistVideosClicks)
    }

    @Test
    fun playlistsScreen_expandedPlaylist_supportsSortAndViewMenu_andEndlessShowMore() {
        val songs = sampleSongs(27, prefix = "mypl")
        val playlist = PlaylistEntity(
            id = "pl_main",
            name = "مختاراتي الكبيرة",
            description = "27 مقطعاً"
        )
        val items = songs.map { song ->
            PlaylistItemEntity(playlistId = "pl_main", songId = song.id)
        }

        var loadMoreClicks = 0
        composeRule.setContent {
            RahmaRiadTheme {
                PlaylistsScreen(
                    playlists = listOf(playlist),
                    playlistItems = items,
                    allSongs = songs,
                    onCreatePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onRemoveSongFromPlaylist = { _, _ -> },
                    onPlayPlaylist = {},
                    onPlaySong = {},
                    onLoadMore = { loadMoreClicks++ },
                    onBack = {}
                )
            }
        }

        // Tapping playlist card opens dedicated standalone Playlist Detail screen
        composeRule.onNodeWithTag("playlist_card_pl_main").assertIsDisplayed()
        composeRule.onNodeWithText("مختاراتي الكبيرة").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlist_detail_screen_pl_main").assertIsDisplayed()
        composeRule.onNodeWithTag("playlists_list").assertDoesNotExist()

        // Sort button exposes all 5 options (newest, oldest, popular, list, grid)
        composeRule.onNodeWithTag("playlists_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlists_sort_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("playlists_sort_newest").assertIsDisplayed()
        composeRule.onNodeWithTag("playlists_sort_oldest").assertIsDisplayed()
        composeRule.onNodeWithTag("playlists_sort_popular").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Switch playlist items layout from List to Grid
        composeRule.onNodeWithTag("playlists_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlists_layout_list").assertIsDisplayed()
        composeRule.onNodeWithTag("playlists_layout_grid").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlists_items_grid_pl_main").assertIsDisplayed()
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(1500)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        // Paging starts at 25; scrolling/swiping to bottom reveals ✪Mister Ali loader and automatically loads item 26
        composeRule.onNodeWithText("مقطع رقم 26", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("playlists_items_grid_pl_main")
            .performScrollToNode(hasTestTag("playlists_items_load_more_button_pl_main"))
        composeRule.onNodeWithTag("playlists_items_load_more_button_pl_main").assertIsDisplayed()
        composeRule.onNodeWithText("✪Mister Ali", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("playlists_items_grid_pl_main")
            .performTouchInput { swipeUp() }
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(350)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertTrue("Expected automatic scroll-to-bottom load more trigger", loadMoreClicks >= 1)
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(1500)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlists_items_grid_pl_main")
            .performScrollToNode(hasTestTag("playlist_grid_song_card_mypl_song_26"))
        composeRule.onNodeWithTag("playlist_grid_song_card_mypl_song_26").assertIsDisplayed()

        // Navigating back from standalone playlist detail returns to outer playlists list with ✪Mister Ali footer
        composeRule.onNodeWithTag("playlist_detail_back_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlists_list")
            .performScrollToNode(hasTestTag("playlists_load_more_button"))
        composeRule.onNodeWithTag("playlists_load_more_button").assertIsDisplayed()
        composeRule.onNodeWithText("✪Mister Ali", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun homeFavoritesDownloadsAndShorts_renderShowMoreButtonsAndAdvancePaging() {
        val sampleSongs = sampleSongs(27, prefix = "pg")
        var homeLoadMoreClicks = 0
        var shortsLoadMoreClicks = 0
        var activeSection by mutableIntStateOf(0)
        var downloadsTab by mutableIntStateOf(0)

        composeRule.setContent {
            RahmaRiadTheme {
                when (activeSection) {
                    0 -> HomeScreen(
                        allSongs = sampleSongs.take(2),
                        songs = sampleSongs.take(2),
                        reels = emptyList(),
                        isLoadingFeed = false,
                        hasMoreChannelMedia = true,
                        onLoadMoreChannel = { homeLoadMoreClicks++ },
                        selectedCategory = SongCategory.LATEST,
                        favoriteIds = emptySet(),
                        downloadedIds = emptySet(),
                        activeDownloadSongId = null,
                        activeDownloadProgress = 0,
                        isGridView = false,
                        onCategorySelected = {},
                        onSongClick = {},
                        onFavoriteToggle = {},
                        onDownloadClick = {}
                    )
                    1 -> FavoritesScreen(
                        favoriteSongs = sampleSongs,
                        onSongClick = {},
                        onRemoveFavorite = {},
                        onExploreSongs = {}
                    )
                    2 -> DownloadsScreen(
                        downloads = sampleSongs.map { song ->
                            DownloadedMedia(
                                id = "dl_${song.id}",
                                songId = song.id,
                                title = song.arabicTitle,
                                downloadType = DownloadType.FULL_VIDEO,
                                fileSizeFormatted = "4.2 MB",
                                downloadedAt = 1_700_000_000_000L,
                                durationFormatted = song.durationFormatted,
                                localFilePath = "/tmp/${song.id}.mp4"
                            )
                        },
                        allSongs = sampleSongs,
                        downloadsStorageSizeFormatted = "12 MB",
                        recentPlayed = sampleSongs.mapIndexed { idx, s ->
                            RecentPlayedItem(song = s, playedAt = 1_700_000_000_000L - idx * 60_000L)
                        },
                        selectedTopTab = downloadsTab,
                        onSelectTopTab = { downloadsTab = it },
                        onPlayOffline = {},
                        onDeleteDownload = {},
                        onDeleteRecentHistoryItem = {},
                        onClearRecentHistory = {},
                        onGoToHome = {}
                    )
                    else -> ShortsScreen(
                        reels = listOf(
                            RahmaReel(
                                id = "short_end_1",
                                title = "شورت تجريبي",
                                sourceUrl = "https://www.youtube.com/shorts/end1"
                            )
                        ),
                        observeComments = { kotlinx.coroutines.flow.flowOf(emptyList()) },
                        onLoadMoreReels = { shortsLoadMoreClicks++ }
                    )
                }
            }
        }

        // Home: "عرض المزيد" visible even during filtered categories when hasMoreChannelMedia = true
        composeRule.onNodeWithTag("home_video_feed")
            .performScrollToNode(hasTestTag("load_more_channel_button"))
        composeRule.onNodeWithTag("load_more_channel_button").assertIsDisplayed().performClick()
        assertEquals(1, homeLoadMoreClicks)

        // Favorites: 25 items initially; item 26 appears after clicking "عرض المزيد"
        activeSection = 1
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(1500)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("favorite_item_card_pg_song_26").assertDoesNotExist()
        composeRule.onNodeWithTag("favorites_list")
            .performScrollToNode(hasTestTag("favorites_load_more_button"))
        composeRule.onNodeWithTag("favorites_load_more_button").assertIsDisplayed().performClick()
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(1500)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("favorites_list")
            .performScrollToNode(hasTestTag("favorite_item_card_pg_song_26"))
        composeRule.onNodeWithTag("favorite_item_card_pg_song_26").assertIsDisplayed()

        // Downloads + History: both render "عرض المزيد" (default Grid views)
        activeSection = 2
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(1500)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("downloads_grid")
            .performScrollToNode(hasTestTag("downloads_load_more_button"))
        composeRule.onNodeWithTag("downloads_load_more_button").assertIsDisplayed().performClick()
        downloadsTab = 1
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(1500)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("downloads_history_grid")
            .performScrollToNode(hasTestTag("history_load_more_button"))
        composeRule.onNodeWithTag("history_load_more_button").assertIsDisplayed().performClick()

        // Shorts: shows "عرض المزيد" chip on last reel
        activeSection = 3
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_load_more_button").assertIsDisplayed().performClick()
        assertTrue(shortsLoadMoreClicks >= 1)
    }

    @Test
    fun localMediaHub_longPressFoldersButton_opensGridListDialogAndSwitchesFoldersView() {
        val folderFile = LocalFileEntity(
            id = "lf_1",
            uriString = "content://media/external/video/media/901",
            displayName = "فيديو داخل مجلد.mp4",
            sizeFormatted = "10 MB",
            mimeType = "video/mp4",
            durationFormatted = "1:00",
            mediaType = "VIDEO",
            durationMs = 60_000L,
            folderName = "Camera",
            sizeBytes = 10_000_000L,
            dateModified = System.currentTimeMillis()
        )
        var layoutMode by mutableStateOf(LocalMediaLayoutMode.LIST)
        var displayMode by mutableStateOf(com.example.model.LocalMediaDisplayMode.FILES)
        var loadMoreCalled = false

        composeRule.setContent {
            RahmaRiadTheme {
                LocalMediaHub(
                    localFiles = listOf(folderFile),
                    isScanning = false,
                    customTheme = LocalCustomTheme.current,
                    displayMode = displayMode,
                    onDisplayModeChange = { displayMode = it },
                    layoutMode = layoutMode,
                    onLayoutModeChange = { layoutMode = it },
                    sortOption = LocalMediaSortOption.DATE_DESC,
                    onSortOptionChange = {},
                    onLoadMore = { loadMoreCalled = true },
                    onPlayMediaFile = {},
                    onBack = {}
                )
            }
        }

        // Open Grid Sort Settings dialog -> pick Folders + unified Grid view
        composeRule.onNodeWithTag("local_media_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_sort_settings_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("local_display_mode_folders").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("local_media_layout_grid").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("local_sort_settings_done_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(com.example.model.LocalMediaDisplayMode.FOLDERS, displayMode)
        assertEquals(LocalMediaLayoutMode.GRID, layoutMode)
        composeRule.onNodeWithTag("local_media_folders").assertIsDisplayed()
        composeRule.onNodeWithTag("local_folder_card_Camera").assertIsDisplayed()
        composeRule.onNodeWithTag("local_media_load_more_button").assertIsDisplayed().performClick()
        assertTrue(loadMoreCalled)

        // Open folder -> items inside folder also render in unified Grid with "عرض المزيد"
        composeRule.onNodeWithTag("local_folder_card_Camera").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_folder_files").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_lf_1").assertIsDisplayed()
        composeRule.onNodeWithTag("local_media_load_more_button").assertIsDisplayed()

        // Reopen Sort Settings dialog and switch unified layout to List
        composeRule.onNodeWithTag("local_media_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_layout_list").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("local_sort_settings_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(LocalMediaLayoutMode.LIST, layoutMode)
        composeRule.onNodeWithTag("local_media_folder_files").assertIsDisplayed()
        composeRule.onNodeWithTag("local_folder_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_folders").assertIsDisplayed()
        composeRule.onNodeWithTag("local_folder_card_Camera").assertIsDisplayed()
    }

    @Test
    fun shortsTab_hidesAllTopChromeIncludingButtonsAndAppName() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        if (com.google.firebase.FirebaseApp.getApps(app).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(
                app,
                com.google.firebase.FirebaseOptions.Builder()
                    .setProjectId("test-project")
                    .setApplicationId("1:123456:android:test")
                    .setApiKey("test-api-key")
                    .build()
            )
        }
        val vm = MainViewModel(app)

        composeRule.setContent {
            RahmaRiadTheme {
                RahmaRiadApp(viewModel = vm)
            }
        }

        composeRule.waitForIdle()
        // Home tab displays the top bar with app name and buttons, plus bottom nav bar
        composeRule.onNodeWithTag("app_logo_header").assertIsDisplayed()
        composeRule.onNodeWithText("Tubi", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_bell_button").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_subscriptions_button").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_bar").assertIsDisplayed()

        // Switching to Shorts hides everything at the top (app name + all top buttons) and the bottom bar
        composeRule.onNodeWithTag("nav_item_shorts").performClick()
        composeRule.waitForIdle()

        assertEquals(ScreenTab.SHORTS, vm.uiState.value.currentTab)
        composeRule.onNodeWithTag("shorts_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("app_logo_header").assertDoesNotExist()
        composeRule.onNodeWithText("Tubi", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("top_bar_search_button").assertDoesNotExist()
        composeRule.onNodeWithTag("notifications_bell_button").assertDoesNotExist()
        composeRule.onNodeWithTag("top_bar_subscriptions_button").assertDoesNotExist()
        composeRule.onNodeWithTag("top_bar_playlists_button").assertDoesNotExist()
        composeRule.onNodeWithTag("top_bar_favorites_button").assertDoesNotExist()
        composeRule.onNodeWithTag("top_bar_bluetooth_button").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_search_toggle_button").assertDoesNotExist()
    }

    @Test
    fun shortsScreen_placesSimpleWhiteProgressBarBelowDescriptionAndAboveButtons() {
        val reel = RahmaReel(
            id = "reel_bar_1",
            title = "وصف مقطع شورتس تجريبي",
            sourceUrl = "https://www.youtube.com/shorts/Bar1"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                ShortsScreen(
                    reels = listOf(reel),
                    observeComments = { kotlinx.coroutines.flow.flowOf(emptyList()) }
                )
            }
        }

        composeRule.waitForIdle()
        val descBounds = composeRule.onNodeWithTag("shorts_description_reel_bar_1")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val progressBounds = composeRule.onNodeWithTag("shorts_progress_bar_reel_bar_1")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val actionsBounds = composeRule.onNodeWithTag("shorts_actions_bar_reel_bar_1")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot

        assertTrue(
            "Progress bar (${progressBounds.top}) must appear below description (${descBounds.bottom})",
            progressBounds.top >= descBounds.bottom
        )
        assertTrue(
            "Progress bar (${progressBounds.bottom}) must appear above player action buttons (${actionsBounds.top})",
            progressBounds.bottom <= actionsBounds.top
        )
    }

    @Test
    fun localMediaScanner_sortsByModifiedDateAndDate_hidesUnderOneMinute_andMatchesDeepContentAliases() {
        val shortClip = LocalFileEntity(
            id = "lm_1",
            uriString = "content://media/1",
            displayName = "مقطع قصير سريع.mp4",
            sizeFormatted = "2 MB",
            mimeType = "video/mp4",
            durationFormatted = "0:35",
            mediaType = "VIDEO",
            folderName = "Clips",
            sizeBytes = 2_000_000L,
            dateModified = 3_000L,
            addedAt = 300L,
            durationMs = 35_000L
        )
        val shiHeloLocal = LocalFileEntity(
            id = "lm_2",
            uriString = "content://media/2",
            displayName = "شي حلو - رحمة رياض.mp4",
            sizeFormatted = "25 MB",
            mimeType = "video/mp4",
            durationFormatted = "3:35",
            mediaType = "VIDEO",
            folderName = "Music",
            sizeBytes = 25_000_000L,
            dateModified = 2_000L,
            addedAt = 100L,
            durationMs = 215_000L
        )
        val manTazalLocal = LocalFileEntity(
            id = "lm_3",
            uriString = "content://media/3",
            displayName = "من تزعل - رحمة رياض.mp4",
            sizeFormatted = "30 MB",
            mimeType = "video/mp4",
            durationFormatted = "3:10",
            mediaType = "VIDEO",
            folderName = "Music",
            sizeBytes = 30_000_000L,
            dateModified = 1_000L,
            addedAt = 200L,
            durationMs = 190_000L
        )
        val all = listOf(shortClip, shiHeloLocal, manTazalLocal)

        // Hide videos under 1 minute & sort by MODIFIED_DATE descending
        val modifiedSorted = com.example.data.local.LocalMediaScanner.filterAndSortLocalMedia(
            items = all,
            query = "",
            typeFilter = com.example.model.LocalMediaType.ALL,
            sortOption = LocalMediaSortOption.MODIFIED_DATE,
            sortAscending = false,
            hideUnderOneMinute = true
        )
        assertEquals(listOf(shiHeloLocal.id, manTazalLocal.id), modifiedSorted.map { it.id })

        // Sort by DATE descending (addedAt)
        val dateSorted = com.example.data.local.LocalMediaScanner.filterAndSortLocalMedia(
            items = all,
            query = "",
            typeFilter = com.example.model.LocalMediaType.ALL,
            sortOption = LocalMediaSortOption.DATE,
            sortAscending = false,
            hideUnderOneMinute = true
        )
        assertEquals(listOf(manTazalLocal.id, shiHeloLocal.id), dateSorted.map { it.id })

        // Deep inside-video lyric queries find corresponding local videos
        val foundShiHelo = com.example.data.local.LocalMediaScanner.filterAndSortLocalMedia(
            items = all,
            query = "احبك حب عمري",
            typeFilter = com.example.model.LocalMediaType.ALL,
            sortOption = LocalMediaSortOption.DATE_DESC
        )
        assertEquals(listOf(shiHeloLocal.id), foundShiHelo.map { it.id })

        val foundManTazal = com.example.data.local.LocalMediaScanner.filterAndSortLocalMedia(
            items = all,
            query = "حبيتك",
            typeFilter = com.example.model.LocalMediaType.ALL,
            sortOption = LocalMediaSortOption.DATE_DESC
        )
        assertEquals(listOf(manTazalLocal.id), foundManTazal.map { it.id })

        // Arbitrary extra AI-resolved phrases match local files seamlessly
        val foundViaAlias = com.example.data.local.LocalMediaScanner.filterAndSortLocalMedia(
            items = all,
            query = "عبارة من داخل الفيديو",
            typeFilter = com.example.model.LocalMediaType.ALL,
            sortOption = LocalMediaSortOption.DATE_DESC,
            extraMatchPhrases = listOf("من تزعل")
        )
        assertEquals(listOf(manTazalLocal.id), foundViaAlias.map { it.id })
    }
}
