package com.example

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.RahmaCatalog
import com.example.data.firebase.ChannelSubscriptionDeduplicator
import com.example.model.ChannelPlaylist
import com.example.model.SearchResultSortMode
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.SongSortOption
import com.example.model.YouTubeChannelSummary
import com.example.model.YouTubeSearchTargetType
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SearchResultsScreen
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CloudSubsPaginationAndSearchScrollTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun buildTestViewModel(): MainViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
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
        return MainViewModel(app)
    }

    private fun sampleSongs(range: IntRange, prefix: String = "v"): List<Song> =
        range.map { idx ->
            Song(
                id = "${prefix}_$idx",
                title = "Sample Video $idx",
                arabicTitle = "فيديو تجريبي رقم $idx",
                category = SongCategory.LATEST,
                durationFormatted = "3:30",
                viewsCount = "${100 - idx} ألف مشاهدة",
                youtubeVideoId = "${prefix}_yt_$idx",
                sourcePlatform = "قناة التجربة"
            )
        }

    @Test
    fun subscriptionDeduplicator_enforcesSingleCanonicalKeyAndNeverCollidesArabicNames() {
        val arabicKey1 = ChannelSubscriptionDeduplicator.canonicalChannelKey("", "", "قناة رحمة رياض")
        val arabicKey2 = ChannelSubscriptionDeduplicator.canonicalChannelKey("", "", "قناة باسم الكربلائي")
        assertTrue(arabicKey1.startsWith("t_"))
        assertTrue(arabicKey2.startsWith("t_"))
        assertNotEquals(arabicKey1, arabicKey2)
        assertTrue(arabicKey1.matches(Regex("^[a-zA-Z0-9_\\-]+$")))

        val idKey = ChannelSubscriptionDeduplicator.canonicalChannelKey("UC_RAHMA_OFFICIAL_123", "@RahmaRiad", "رحمة رياض")
        assertTrue(idKey.startsWith("id_"))

        assertTrue(
            ChannelSubscriptionDeduplicator.isSameChannel(
                aId = "UC_RAHMA_OFFICIAL_123",
                aHandle = "@RahmaRiad",
                aTitle = "Rahma Riad Official",
                bId = "",
                bHandle = "rahmaRiad",
                bTitle = "قناة أخرى"
            )
        )
        assertTrue(
            ChannelSubscriptionDeduplicator.isSameChannel(
                aId = "",
                aHandle = "",
                aTitle = "  قناة   الإبداع ",
                bId = "",
                bHandle = "",
                bTitle = "قناة الإبداع"
            )
        )

        val deduped = ChannelSubscriptionDeduplicator.deduplicateSummaries(
            listOf(
                YouTubeChannelSummary(channelId = "", title = "رحمة رياض", handle = "@RahmaRiad"),
                YouTubeChannelSummary(channelId = "UC_RAHMA_1", title = "رحمة رياض", handle = "@RahmaRiad", avatarUrl = "https://img/a.jpg"),
                YouTubeChannelSummary(channelId = "UC_RAHMA_1", title = "Rahma Riad", handle = "", subscriberCountText = "4M")
            )
        )
        assertEquals(1, deduped.size)
        assertEquals("UC_RAHMA_1", deduped.first().channelId)
        assertEquals("https://img/a.jpg", deduped.first().avatarUrl)
        assertEquals("4M", deduped.first().subscriberCountText)
    }

    @Test
    fun viewModel_subscribeAliasesResolveAsSingleSubscription() {
        val vm = buildTestViewModel()

        vm.toggleChannelSubscription(
            channelIdInput = "UC_DEDUP_CHANNEL_1",
            channelHandleInput = "@alhuda_official",
            channelTitleInput = "قناة الهدى الرسمية",
            avatarUrlInput = "https://yt3.ggpht.com/alhuda.jpg",
            subscriberCountInput = "1.2M"
        )
        assertTrue(vm.isChannelSubscribed("UC_DEDUP_CHANNEL_1", "@alhuda_official", "قناة الهدى الرسمية"))
        assertTrue(vm.isChannelSubscribed("", "@ALHUDA_OFFICIAL", ""))
        assertTrue(vm.isChannelSubscribed("", "", "  قناة الهدى الرسمية "))
        val countAfterSubscribe = vm.uiState.value.subscribedChannels.count {
            ChannelSubscriptionDeduplicator.isSameChannel(
                it.channelId,
                it.handle,
                it.title,
                "UC_DEDUP_CHANNEL_1",
                "@alhuda_official",
                "قناة الهدى الرسمية"
            )
        }
        assertEquals(1, countAfterSubscribe)

        // Unsubscribing via handle alias removes the same single subscription cleanly
        vm.toggleChannelSubscription(
            channelIdInput = "",
            channelHandleInput = "@alhuda_official",
            channelTitleInput = "قناة الهدى الرسمية"
        )
        assertFalse(vm.isChannelSubscribed("UC_DEDUP_CHANNEL_1", "@alhuda_official", "قناة الهدى الرسمية"))
    }

    @Test
    fun closestMatchRanking_placesExactAndNearMatchesFirstAcrossVideosChannelsAndPlaylists() {
        val query = "قصيدة ياليلة القدر"
        val videos = listOf(
            Song(id = "far", title = "Far", arabicTitle = "أمسية رمضانية عامة", youtubeVideoId = "far1", viewsCount = "9 مليون مشاهدة"),
            Song(id = "near", title = "Near", arabicTitle = "مختارات القدر والليلة", youtubeVideoId = "near1", viewsCount = "2 مليون مشاهدة"),
            Song(id = "exact", title = "Exact", arabicTitle = "قصيدة ياليلة القدر - إصدار حصري", youtubeVideoId = "exact1", viewsCount = "50 ألف مشاهدة")
        )
        val rankedVideos = RahmaCatalog.mergeAndRankSmartSearch(
            localSongs = emptyList(),
            remoteSongs = videos,
            query = query,
            prioritizeRahmaRiad = false
        )
        assertEquals("exact", rankedVideos.first().id)

        val channels = listOf(
            YouTubeChannelSummary(channelId = "UC_1", title = "منوعات صوتية", handle = "@misc"),
            YouTubeChannelSummary(channelId = "UC_2", title = "قناة باسم الكربلائي", handle = "@bk99")
        )
        val rankedChannels = RahmaCatalog.rankChannelsByRelevance(channels, "باسم الكربلائي")
        assertEquals("UC_2", rankedChannels.first().channelId)

        val playlists = listOf(
            ChannelPlaylist(id = "PL_OTHER", title = "أرشيف عام 2020", videoCount = 80),
            ChannelPlaylist(id = "PL_EXACT", title = "قصيدة ياليلة القدر كاملة", videoCount = 5)
        )
        val rankedPlaylists = RahmaCatalog.rankPlaylistsByRelevance(playlists, query)
        assertEquals("PL_EXACT", rankedPlaylists.first().id)
    }

    @Test
    fun searchResultsScreen_hasRefreshButtonBesidePlaylists_scrollsToFirstItemOnSortAndRefresh_andKeepsLoadMoreBelowAppendedVideos() {
        var videos by mutableStateOf(sampleSongs(1..12, prefix = "sr"))
        var sortMode by mutableStateOf(SearchResultSortMode.MOST_RELEVANT)
        var targetType by mutableStateOf(YouTubeSearchTargetType.VIDEOS)
        var refreshTick by mutableLongStateOf(0L)
        var refreshCalls = 0

        composeRule.setContent {
            RahmaRiadTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SearchResultsScreen(
                        searchQuery = "قصائد",
                        targetType = targetType,
                        sortMode = sortMode,
                        isGridView = false,
                        isSearching = false,
                        isLoadingMore = false,
                        hasMore = true,
                        videos = videos,
                        channels = listOf(
                            YouTubeChannelSummary(channelId = "UC_CH1", title = "قناة قصائد")
                        ),
                        playlists = listOf(
                            ChannelPlaylist(id = "PL_1", title = "قائمة قصائد")
                        ),
                        favoriteIds = emptySet(),
                        downloadedIds = emptySet(),
                        dislikedIds = emptySet(),
                        savedPlaylistIds = emptySet(),
                        basimMode = false,
                        onSelectTargetType = { targetType = it },
                        onSelectSortMode = { sortMode = it },
                        onSetGridView = {},
                        onLoadMore = {
                            videos = videos + sampleSongs(13..15, prefix = "sr")
                        },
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
                        onSavePlaylist = {},
                        searchRefreshTick = refreshTick,
                        onRefreshSearch = {
                            refreshCalls++
                            refreshTick++
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // 1) Refresh button sits immediately beside "قوائم التشغيل" chip inside search_type_selector_row
        composeRule.onNodeWithTag("search_type_selector_row")
            .performScrollToNode(hasTestTag("search_results_refresh_button"))
        val playlistsBounds = composeRule.onNodeWithTag("search_type_chip_playlists")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val refreshBounds = composeRule.onNodeWithTag("search_results_refresh_button")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected refresh button beside Playlists in RTL: playlistsLeft=${playlistsBounds.left}, refreshRight=${refreshBounds.right}",
            refreshBounds.right <= playlistsBounds.left + 8f
        )

        // 2) Scroll down to the bottom and click "عرض المزيد" -> new items appear above Load More, and Load More stays below the last new video
        composeRule.onNodeWithTag("search_results_list")
            .performScrollToNode(hasTestTag("search_results_load_more_button"))
        composeRule.onNodeWithTag("search_results_load_more_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("search_results_list")
            .performScrollToNode(hasTestTag("video_card_sr_15"))
        composeRule.onNodeWithTag("search_results_list")
            .performScrollToNode(hasTestTag("search_results_load_more_button"))
        val lastAppendedBounds = composeRule.onNodeWithTag("video_card_sr_15")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val loadMoreBounds = composeRule.onNodeWithTag("search_results_load_more_button")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Load More (${loadMoreBounds.top}) strictly below newly appended last video (${lastAppendedBounds.bottom})",
            loadMoreBounds.top >= lastAppendedBounds.bottom - 2f
        )

        // 3) While scrolled to the bottom, selecting a Sort option jumps straight back to first video (sr_1)
        composeRule.onNodeWithTag("search_results_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_sort_most_viewed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_card_sr_1").assertIsDisplayed()

        // 4) Scroll away again and click the Refresh button beside Playlists -> scrolls back to first video (sr_1) & triggers refresh
        composeRule.onNodeWithTag("search_results_list")
            .performScrollToNode(hasTestTag("video_card_sr_15"))
        composeRule.onNodeWithTag("search_results_refresh_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, refreshCalls)
        composeRule.onNodeWithTag("video_card_sr_1").assertIsDisplayed()
    }

    @Test
    fun homeScreen_loadMoreAppendsBelowAndMovesButtonDown_andSortJumpsToFirstVideo() {
        var homeSongs by mutableStateOf(sampleSongs(1..10, prefix = "hm"))
        var sortOption by mutableStateOf(SongSortOption.DEFAULT)

        composeRule.setContent {
            RahmaRiadTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    HomeScreen(
                        allSongs = homeSongs,
                        songs = homeSongs,
                        reels = emptyList(),
                        isLoadingFeed = false,
                        selectedCategory = SongCategory.ALL,
                        favoriteIds = emptySet(),
                        downloadedIds = emptySet(),
                        activeDownloadSongId = null,
                        activeDownloadProgress = 0,
                        artistMode = com.example.model.ArtistMode.RAHMA_RIAD,
                        hideCategoriesBar = false,
                        hasMoreChannelMedia = true,
                        onLoadMoreChannel = {
                            homeSongs = homeSongs + sampleSongs(11..13, prefix = "hm")
                        },
                        onCategorySelected = {},
                        onSongClick = {},
                        onFavoriteToggle = {},
                        onDownloadClick = {},
                        sortOption = sortOption,
                        onSortOptionSelected = { sortOption = it }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_video_feed")
            .performScrollToNode(hasTestTag("load_more_channel_button"))
        composeRule.onNodeWithTag("load_more_channel_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_video_feed")
            .performScrollToNode(hasTestTag("video_card_hm_13"))
        composeRule.onNodeWithTag("home_video_feed")
            .performScrollToNode(hasTestTag("load_more_channel_button"))
        val newLastBounds = composeRule.onNodeWithTag("video_card_hm_13")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val footerBounds = composeRule.onNodeWithTag("load_more_channel_button")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Home Load More (${footerBounds.top}) strictly below appended last video (${newLastBounds.bottom})",
            footerBounds.top >= newLastBounds.bottom - 2f
        )

        // Pick a sort option while scrolled at the bottom -> immediately returns to first video (hm_1)
        composeRule.onNodeWithTag("home_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sort_option_most_viewed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_card_hm_1").assertIsDisplayed()
    }
}
