package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.RahmaCatalog
import com.example.data.remote.OfficialChannelFeedService
import com.example.model.ChannelPlaylist
import com.example.model.RahmaReel
import com.example.model.SearchResultSortMode
import com.example.model.SearchSuggestionItem
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.YouTubeChannelSummary
import com.example.model.YouTubeSearchTargetType
import com.example.ui.components.YouTubeTopBar
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SearchResultsScreen
import com.example.ui.theme.RahmaRiadTheme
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
class TopSearchAndResultsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun topBar_placesSearchButtonBeforeNotifications_andExpandsBarWithVoiceButtonAndSuggestions() {
        var isExpanded by mutableStateOf(false)
        var query by mutableStateOf("")
        var voiceClicked = false
        var submittedQuery: String? = null
        var deletedHistory: String? = null
        var clearedHistory = false

        val suggestions = listOf(
            SearchSuggestionItem(query = "قصائد باسم الكربلائي", isFromHistory = true, isTrending = false),
            SearchSuggestionItem(query = "ترند العراق اليوم", isFromHistory = false, isTrending = true)
        )

        composeRule.setContent {
            RahmaRiadTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    YouTubeTopBar(
                        unreadNotificationsCount = 3,
                        isSearchExpanded = isExpanded,
                        searchQuery = query,
                        searchSuggestions = if (isExpanded) suggestions else emptyList(),
                        onSearchToggleClick = { isExpanded = !isExpanded },
                        onCloseSearch = { isExpanded = false },
                        onSearchQueryChange = { query = it },
                        onSearchSubmit = { submittedQuery = it },
                        onVoiceSearchClick = { voiceClicked = true },
                        onDeleteSearchHistoryItem = { deletedHistory = it },
                        onClearSearchHistory = { clearedHistory = true },
                        onNotificationClick = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val searchNode = composeRule.onNodeWithTag("top_bar_search_button").assertIsDisplayed()
        val notifNode = composeRule.onNodeWithTag("notifications_bell_button").assertIsDisplayed()
        val subsNode = composeRule.onNodeWithTag("top_bar_subscriptions_button").assertIsDisplayed()

        // In RTL reading order (right -> left): subscriptions precedes search, and search precedes notifications
        val subsBounds = subsNode.fetchSemanticsNode().boundsInRoot
        val searchBounds = searchNode.fetchSemanticsNode().boundsInRoot
        val notifBounds = notifNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected subscriptions before search and search before notifications in RTL: subs=${subsBounds.left}, search=${searchBounds.left}, notif=${notifBounds.left}",
            subsBounds.left >= searchBounds.left && searchBounds.left > notifBounds.left
        )

        // Tapping top search expands the bar containing an embedded small voice search button and suggestions
        searchNode.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_expanded_search_container").assertIsDisplayed()
        val inputBounds = composeRule.onNodeWithTag("top_search_input").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val voiceNode = composeRule.onNodeWithTag("voice_search_button").assertIsDisplayed()
        val voiceBounds = voiceNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected voice search button inside expanded search input bar",
            voiceBounds.left >= inputBounds.left - 4f && voiceBounds.right <= inputBounds.right + 4f
        )

        voiceNode.performClick()
        assertTrue(voiceClicked)

        // Matching history + trending YouTube suggestions are rendered cleanly
        composeRule.onNodeWithTag("top_search_suggestions_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("search_suggestion_item_0").assertIsDisplayed()
        composeRule.onNodeWithTag("search_suggestion_item_1").assertIsDisplayed()
        composeRule.onNodeWithText("رائج", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("search_suggestion_delete_0").performClick()
        assertEquals("قصائد باسم الكربلائي", deletedHistory)

        composeRule.onNodeWithTag("search_suggestion_item_1").performClick()
        assertEquals("ترند العراق اليوم", submittedQuery)

        composeRule.onNodeWithTag("clear_search_history_button").performClick()
        assertTrue(clearedHistory)
    }

    @Test
    fun homeScreen_movesSortButtonBeforeAllChip_andRemovesInlineSearchBar() {
        composeRule.setContent {
            RahmaRiadTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column {
                        YouTubeTopBar(
                            unreadNotificationsCount = 0,
                            artistMode = com.example.model.ArtistMode.NEUTRAL,
                            onNotificationClick = {}
                        )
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
                            artistMode = com.example.model.ArtistMode.NEUTRAL,
                            onCategorySelected = {},
                            onSongClick = {},
                            onFavoriteToggle = {},
                            onDownloadClick = {}
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("home_search_input").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("manual_search_button").fetchSemanticsNodes().isEmpty())

        // General Mode ("الوضع العام"): mode badge appears under app name in YouTubeTopBar, and entire sort/all bar is hidden
        val appHeaderBounds = composeRule.onNodeWithTag("app_logo_header").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val modeBadgeBounds = composeRule.onNodeWithTag("top_bar_artist_badge").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected top_bar_artist_badge inside app_logo_header below app name",
            modeBadgeBounds.top >= appHeaderBounds.top && modeBadgeBounds.bottom <= appHeaderBounds.bottom + 2f
        )
        composeRule.onNodeWithText("الوضع العام", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("artist_mode_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("home_sort_button").assertDoesNotExist()
        composeRule.onNodeWithTag("category_chips_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("category_chip_all").assertDoesNotExist()

        // Verify default sort states on UiState
        val defaultUiState = com.example.ui.viewmodel.UiState()
        assertEquals(com.example.model.SongSortOption.DEFAULT, defaultUiState.sortOption)
        assertEquals(SearchResultSortMode.MOST_RELEVANT, defaultUiState.searchSortMode)
    }

    @Test
    fun homeScreen_artistModeShowsSortBeforeAllChip() {
        val activeMode = mutableStateOf(com.example.model.ArtistMode.RAHMA_RIAD)
        val hideCats = mutableStateOf(true)
        composeRule.setContent {
            RahmaRiadTheme(artistMode = activeMode.value) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column {
                        YouTubeTopBar(
                            unreadNotificationsCount = 0,
                            artistMode = activeMode.value,
                            onNotificationClick = {}
                        )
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
                            artistMode = activeMode.value,
                            hideCategoriesBar = hideCats.value,
                            onCategorySelected = {},
                            onSongClick = {},
                            onFavoriteToggle = {},
                            onDownloadClick = {}
                        )
                    }
                }
            }
        }

        // In Rahma Riad & Basim Karbalai modes: mode badge sits under app name and categories bar is hidden by default
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_bar_artist_badge").assertIsDisplayed()
        composeRule.onNodeWithText(com.example.model.ArtistMode.RAHMA_RIAD.titleArabic, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_sort_button").assertDoesNotExist()
        composeRule.onNodeWithTag("category_chips_bar").assertDoesNotExist()

        activeMode.value = com.example.model.ArtistMode.BASIM_KARBALAI
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_bar_artist_badge").assertIsDisplayed()
        composeRule.onNodeWithText(com.example.model.ArtistMode.BASIM_KARBALAI.titleArabic, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_sort_button").assertDoesNotExist()
        composeRule.onNodeWithTag("category_chips_bar").assertDoesNotExist()

        // When Settings enables showing categories bar (hideCategoriesBar = false), sort sits before All chip
        hideCats.value = false
        composeRule.waitForIdle()
        val sortBounds = composeRule.onNodeWithTag("home_sort_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val allChipBounds = composeRule.onNodeWithTag("category_chip_all").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected home_sort_button immediately before category_chip_all in RTL: sortRight=${sortBounds.right}, allLeft=${allChipBounds.left}",
            sortBounds.left >= allChipBounds.right - 2f
        )
        composeRule.onNodeWithTag("home_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("✓ الاقتراحات الأكثر تطابقاً", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun searchResultsScreen_supportsExclusiveTypesWithDefaultVideos_andFiveSortOptions() {
        var targetType by mutableStateOf(YouTubeSearchTargetType.VIDEOS)
        var sortMode by mutableStateOf(SearchResultSortMode.MOST_RELEVANT)
        var isGrid by mutableStateOf(false)
        var openedChannelId: String? = null
        var openedPlaylistId: String? = null
        var loadMoreCalled = false

        val video = Song(
            id = "v_1",
            title = "Video 1",
            arabicTitle = "مقطع بحث أول",
            category = SongCategory.LATEST,
            youtubeVideoId = "vid1",
            viewsCount = "50 ألف مشاهدة",
            sourcePlatform = "قناة تجريبية"
        )
        val channel = YouTubeChannelSummary(
            channelId = "UC12345678901234567890",
            title = "قناة المنشد",
            handle = "@monshid",
            subscriberCountText = "1.2 مليون مشترك"
        )
        val playlist = ChannelPlaylist(
            id = "PL_test_1",
            title = "أجمل القصائد المختارة",
            videoCount = 14,
            videoCountText = "14 فيديو",
            channelTitle = "قناة المنشد"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SearchResultsScreen(
                        searchQuery = "قصائد",
                        targetType = targetType,
                        sortMode = sortMode,
                        isGridView = isGrid,
                        isSearching = false,
                        isLoadingMore = false,
                        hasMore = true,
                        videos = listOf(video),
                        channels = listOf(channel),
                        playlists = listOf(playlist),
                        favoriteIds = emptySet(),
                        downloadedIds = emptySet(),
                        dislikedIds = emptySet(),
                        savedPlaylistIds = emptySet(),
                        basimMode = false,
                        onSelectTargetType = { targetType = it },
                        onSelectSortMode = { sortMode = it },
                        onSetGridView = { isGrid = it },
                        onLoadMore = { loadMoreCalled = true },
                        onClose = {},
                        onSongClick = {},
                        onOpenShort = {},
                        onFavoriteToggle = {},
                        onDislikeSong = {},
                        onDownloadClick = {},
                        onToggleFeatured = {},
                        onOpenExternalUrl = {},
                        onOpenChannel = { id, _, _ -> openedChannelId = id },
                        onOpenPlaylist = { openedPlaylistId = it.id },
                        onPlayPlaylist = {},
                        onSavePlaylist = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Default search type is Videos (exclusive single selection)
        composeRule.onNodeWithTag("search_type_chip_videos").assertIsDisplayed().assertIsSelected()
        composeRule.onNodeWithTag("search_type_chip_channels").assertIsDisplayed().assertIsNotSelected()
        composeRule.onNodeWithTag("search_type_chip_playlists").assertIsDisplayed().assertIsNotSelected()
        composeRule.onNodeWithTag("search_results_list").assertIsDisplayed()

        // Sort menu defaults to "✓ الاقتراحات الأكثر تطابقاً" and exposes List, Grid, Newest, Oldest, Most Viewed
        composeRule.onNodeWithTag("search_results_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_sort_most_relevant").assertIsDisplayed()
        composeRule.onNodeWithText("✓ الاقتراحات الأكثر تطابقاً", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("search_layout_list").assertIsDisplayed()
        composeRule.onNodeWithTag("search_layout_grid").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_results_grid").assertIsDisplayed()

        composeRule.onNodeWithTag("search_results_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_sort_newest").assertIsDisplayed()
        composeRule.onNodeWithTag("search_sort_oldest").assertIsDisplayed()
        composeRule.onNodeWithTag("search_sort_most_viewed").assertIsDisplayed().performClick()
        assertEquals(SearchResultSortMode.MOST_VIEWED, sortMode)

        // Switching to Channels renders channel cards and handles click
        composeRule.onNodeWithTag("search_type_chip_channels").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_type_chip_channels").assertIsSelected()
        composeRule.onNodeWithTag("search_type_chip_videos").assertIsNotSelected()
        composeRule.onNodeWithTag("search_channel_card_UC12345678901234567890").assertIsDisplayed().performClick()
        assertEquals("UC12345678901234567890", openedChannelId)

        // Switching to Playlists renders playlist cards and Load More works
        composeRule.onNodeWithTag("search_type_chip_playlists").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_type_chip_playlists").assertIsSelected()
        composeRule.onNodeWithTag("search_playlist_card_PL_test_1").assertIsDisplayed().performClick()
        assertEquals("PL_test_1", openedPlaylistId)

        composeRule.onNodeWithTag("search_results_load_more_button").performClick()
        assertTrue(loadMoreCalled)
    }

    @Test
    fun officialService_parsesAutocompleteTrendingAndChannelSearchPayloads() {
        val suggestPayload = """window.google.ac.h(["باسم",[["باسم الكربلائي جديد",0,[512]],["باسم الكربلائي 2025",0]]])"""
        val suggestions = OfficialChannelFeedService.parseAutocompleteSuggestionsJson(suggestPayload)
        assertEquals(listOf("باسم الكربلائي جديد", "باسم الكربلائي 2025"), suggestions)

        val channelSearchJson = """
            {
              "contents": {
                "twoColumnSearchResultsRenderer": {
                  "primaryContents": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "itemSectionRenderer": {
                            "contents": [
                              {
                                "channelRenderer": {
                                  "channelId": "UCabcdefghijklmnopqrstuv",
                                  "title": {"simpleText": "باسم الكربلائي"},
                                  "subscriberCountText": {"simpleText": "@bk"},
                                  "videoCountText": {"simpleText": "5.1 مليون مشترك"},
                                  "thumbnail": {"thumbnails": [{"url": "https://yt3.ggpht.com/avatar.jpg"}]}
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
        """.trimIndent()
        val (channels, _) = OfficialChannelFeedService.parseChannelsFromInnerTubeSearch(channelSearchJson)
        assertEquals(1, channels.size)
        assertEquals("UCabcdefghijklmnopqrstuv", channels.first().channelId)
        assertEquals("باسم الكربلائي", channels.first().title)
        assertEquals("@bk", channels.first().handle)
        assertEquals("5.1 مليون مشترك", channels.first().subscriberCountText)
    }

    @Test
    fun topSearch_placeholderAndDeepContentSearch_findsIntendedSongsAndReelsByInsideLyricsAndQuotes() {
        composeRule.setContent {
            RahmaRiadTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    YouTubeTopBar(
                        unreadNotificationsCount = 0,
                        isSearchExpanded = true,
                        searchQuery = "",
                        onNotificationClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ابحث عن أي شيء أو كلمات داخل المحتوى...", useUnmergedTree = true)
            .assertIsDisplayed()

        val manTazal = Song(
            id = "s_man_tazal",
            title = "Rahma Riad - Man Tazal",
            arabicTitle = "من تزعل - رحمة رياض",
            category = SongCategory.LATEST,
            youtubeVideoId = "vid_man_tazal",
            sourcePlatform = "Rahma Riad | رحمة رياض"
        )
        val shiHelo = Song(
            id = "s_shi_helo",
            title = "Rahma Riad - Shi Helo",
            arabicTitle = "شي حلو - رحمة رياض",
            category = SongCategory.LATEST,
            youtubeVideoId = "vid_shi_helo",
            sourcePlatform = "Rahma Riad | رحمة رياض"
        )
        val insideQuoteDoc = Song(
            id = "s_doc_quote",
            title = "Documentary Episode 4",
            arabicTitle = "وثائقي الفضاء",
            category = SongCategory.LATEST,
            description = "جولة علمية داخل محطة الفضاء الدولية عن الكواكب البعيدة",
            lyrics = "المريخ والمشتري في مدار الشمس الساطع",
            youtubeVideoId = "vid_space_4",
            sourcePlatform = "علوم"
        )
        val catalog = listOf(insideQuoteDoc, manTazal, shiHelo)

        // Searching "حبيتك" surfaces "من تزعل" even though title does not contain "حبيتك"
        val habaytakResults = RahmaCatalog.searchSongs(catalog, "حبيتك", prioritizeRahmaRiad = true)
        assertTrue(habaytakResults.any { it.id == "s_man_tazal" })
        assertEquals("s_man_tazal", habaytakResults.first().id)

        // Elongated spelling "حبييييتك" also normalizes cleanly and matches "من تزعل"
        val elongatedResults = RahmaCatalog.searchSongs(catalog, "حبييييتك", prioritizeRahmaRiad = true)
        assertEquals("s_man_tazal", elongatedResults.first().id)

        // Searching "احبك حب عمري" surfaces "شي حلو" even though title does not contain those words
        val ahebakResults = RahmaCatalog.searchSongs(catalog, "احبك حب عمري", prioritizeRahmaRiad = true)
        assertTrue(ahebakResults.any { it.id == "s_shi_helo" })
        assertEquals("s_shi_helo", ahebakResults.first().id)

        // Searching arbitrary words only present inside lyrics/description of a video finds it
        val lyricOnlyResults = RahmaCatalog.searchSongs(catalog, "مدار الشمس الساطع")
        assertEquals(listOf("s_doc_quote"), lyricOnlyResults.map { it.id })

        // Reels search also indexes description and inside-video lyric aliases
        val reels = listOf(
            RahmaReel(
                id = "r_shi_helo",
                title = "مقطع حفلة بغداد",
                songTitle = "شي حلو",
                caption = "حفل مباشر لرحمة رياض",
                sourceUrl = "https://www.youtube.com/shorts/r1"
            ),
            RahmaReel(
                id = "r_quote",
                title = "لقطة اليوم",
                caption = "حديث ملهم عن الأمل والمستقبل المشرق",
                sourceUrl = "https://www.youtube.com/shorts/r2"
            )
        )
        assertEquals(listOf("r_shi_helo"), RahmaCatalog.searchReels(reels, "احبك حب عمري").map { it.id })
        assertEquals(listOf("r_quote"), RahmaCatalog.searchReels(reels, "المستقبل المشرق").map { it.id })
        assertFalse(RahmaCatalog.matchesDeepContentQuery(listOf("فيديو طبخ سريع"), "حبيتك"))
    }
}
