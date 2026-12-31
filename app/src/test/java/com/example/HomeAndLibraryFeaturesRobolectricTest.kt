package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.RahmaCatalog
import com.example.model.AppSettings
import com.example.model.RahmaReel
import com.example.model.RecentPlayedItem
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.SongSortOption
import com.example.ui.components.VideoCard
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.formatPlayedAtArabic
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
class HomeAndLibraryFeaturesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleYoutubeSong() = Song(
        id = "yt_1",
        title = "Waed Menni",
        arabicTitle = "وعد مني",
        category = SongCategory.LATEST,
        durationFormatted = "3:40",
        viewsCount = "12M",
        youtubeVideoId = "yt123",
        externalUrl = "https://www.youtube.com/watch?v=yt123",
        thumbnailUrl = "https://i.ytimg.com/vi/yt123/hqdefault.jpg",
        sourcePlatform = "Rahma Riad | رحمة رياض",
        channelHandle = "@RahmaRiad"
    )

    private fun sampleYoutubeShortSong() = Song(
        id = "yt_short_1",
        title = "YouTube Short",
        arabicTitle = "شورتس مباشر",
        category = SongCategory.REELS,
        durationFormatted = "0:45",
        viewsCount = "500K",
        youtubeVideoId = "sh123",
        externalUrl = "https://www.youtube.com/shorts/sh123",
        thumbnailUrl = "https://i.ytimg.com/vi/sh123/hqdefault.jpg",
        sourcePlatform = "يوتيوب",
        channelHandle = "@RahmaRiad",
        isShort = true
    )

    private fun sampleLocalSong() = Song(
        id = "local_1",
        title = "Baghdad Live Clip",
        arabicTitle = "مقطع محلي من الجهاز",
        category = SongCategory.LOCAL_MEDIA,
        durationFormatted = "4:20",
        externalUrl = "content://media/external/video/media/101",
        sourcePlatform = "ملفات الجهاز"
    )

    @Test
    fun catalog_unifiesOnlineSourceToYouTubeOnly_andPreservesLocalMedia() {
        val settings = AppSettings()
        val nonYoutubeSong = Song(
            id = "tg_1",
            title = "Telegram Track",
            arabicTitle = "مقطع تيليجرام",
            externalUrl = "https://t.me/demo/1"
        )
        val all = listOf(sampleYoutubeSong(), nonYoutubeSong, sampleLocalSong())
        val filtered = RahmaCatalog.filterByEnabledSources(all, settings)

        assertTrue(filtered.any { it.id == "yt_1" })
        assertFalse(filtered.any { it.id == "tg_1" })
        assertTrue(filtered.any { it.id == "local_1" })

        val reels = listOf(
            RahmaReel(id = "r_yt", title = "YT Short", sourceUrl = "https://www.youtube.com/shorts/abc"),
            RahmaReel(id = "r_ig", title = "IG Reel", sourceUrl = "https://www.instagram.com/reel/xyz/")
        )
        val filteredReels = RahmaCatalog.filterReelsByEnabledSources(reels, settings)
        assertEquals(listOf("r_yt"), filteredReels.map { it.id })
    }

    @Test
    fun homeScreen_displaysInlineSortButton_hidesSourceFilterAndSourceBadges() {
        var selectedSort: SongSortOption? = null
        var showShortClips = false
        val songs = listOf(sampleYoutubeSong(), sampleLocalSong())

        // Short clips / reels are excluded from Home feed unless explicitly toggled via Sort button
        val shortAndRegular = listOf(sampleYoutubeSong(), sampleYoutubeShortSong(), sampleLocalSong())
        assertEquals(listOf("yt_1", "local_1"), RahmaCatalog.filterHomeShortClips(shortAndRegular, includeShortClips = false).map { it.id })
        assertEquals(listOf("yt_1", "yt_short_1", "local_1"), RahmaCatalog.filterHomeShortClips(shortAndRegular, includeShortClips = true).map { it.id })

        composeRule.setContent {
            RahmaRiadTheme {
                HomeScreen(
                    allSongs = songs,
                    songs = songs,
                    reels = emptyList(),
                    isLoadingFeed = false,
                    selectedCategory = SongCategory.ALL,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = null,
                    activeDownloadProgress = 0,
                    artistMode = com.example.model.ArtistMode.RAHMA_RIAD,
                    hideCategoriesBar = false,
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    sortOption = SongSortOption.MOST_VIEWED,
                    onSortOptionSelected = { selectedSort = it },
                    showShortClipsInHome = showShortClips,
                    onToggleShowShortClipsInHome = { showShortClips = !showShortClips }
                )
            }
        }

        composeRule.waitForIdle()
        // Source filter button & AI search button were completely removed
        composeRule.onNodeWithTag("home_source_filter_button").assertDoesNotExist()
        composeRule.onNodeWithTag("ai_search_more_button").assertDoesNotExist()

        // Inline small Sort icon button opens sort menu including short-clip visibility toggle
        composeRule.onNodeWithTag("home_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sort_option_toggle_shorts").assertIsDisplayed().performClick()
        assertTrue(showShortClips)

        composeRule.onNodeWithTag("home_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sort_option_latest").assertIsDisplayed().performClick()
        assertEquals(SongSortOption.LATEST, selectedSort)

        // Video card renders without source badge ("المصدر: ...")
        composeRule.onNodeWithTag("home_video_feed").performScrollToNode(hasTestTag("video_card_yt_1"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_source_badge_yt_1", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("المصدر: يوتيوب", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun downloadsScreen_renders2TabsWithWatchHistoryGridListToggleAndActiveDownloadCard() {
        var deletedId: String? = null
        var clearedAll = false
        var paused = false
        var cancelled = false
        val song = sampleYoutubeShortSong()
        val now = 1_700_000_000_000L
        val fiveMinutesAgo = now - (5 * 60_000L)
        assertEquals("منذ 5 د", formatPlayedAtArabic(fiveMinutesAgo, now))

        val recent = listOf(RecentPlayedItem(song = song, playedAt = System.currentTimeMillis() - 120_000L))
        val selectedTab = androidx.compose.runtime.mutableIntStateOf(1)
        val historyGridState = androidx.compose.runtime.mutableStateOf(true)

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = emptyList(),
                    allSongs = listOf(song),
                    selectedTopTab = selectedTab.intValue,
                    onSelectTopTab = { selectedTab.intValue = it },
                    recentPlayed = recent,
                    activeDownloadState = com.example.model.DownloadProgressState(
                        song = sampleYoutubeSong(),
                        downloadType = com.example.model.DownloadType.FULL_VIDEO,
                        percent = 45,
                        downloadedBytes = 4_500_000L,
                        totalBytes = 10_000_000L,
                        speedBytesPerSec = 512_000L,
                        isPaused = false
                    ),
                    onPauseDownload = { paused = true },
                    onCancelDownload = { cancelled = true },
                    isHistoryGridView = historyGridState.value,
                    onToggleHistoryGridView = { historyGridState.value = !historyGridState.value },
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onDeleteRecentHistoryItem = { deletedId = it },
                    onClearRecentHistory = { clearedAll = true },
                    onGoToHome = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_back_button").assertDoesNotExist()
        composeRule.onNodeWithTag("library_account_avatar_button").assertIsDisplayed()
        composeRule.onNodeWithTag("library_sort_button").assertIsDisplayed()
        composeRule.onNodeWithTag("downloads_settings_shortcut").assertIsDisplayed()
        composeRule.onNodeWithTag("library_settings_button").assertDoesNotExist()
        composeRule.onNodeWithTag("library_tab_0").assertDoesNotExist()
        composeRule.onNodeWithTag("library_tab_1").assertDoesNotExist()
        composeRule.onNodeWithTag("library_tab_2").assertDoesNotExist()
        composeRule.onNodeWithTag("library_tab_3").assertDoesNotExist()
        composeRule.onNodeWithTag("library_search_toggle_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_mini_search_input").assertIsDisplayed()

        // Watch History opens in a modal dialog, defaults to Grid view, and switches to List view via Sort button
        composeRule.onNodeWithTag("library_watch_history_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("downloads_history_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("watch_history_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_sort_layout_list").performScrollTo().performClick()
        composeRule.onNodeWithTag("library_sort_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("listening_history_list").assertIsDisplayed()
        composeRule.onNodeWithTag("history_item_card_yt_short_1").assertIsDisplayed()
        composeRule.onNodeWithTag("history_thumb_yt_short_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("شورتس مباشر", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("history_delete_yt_short_1").assertIsDisplayed().performClick()
        assertEquals("yt_short_1", deletedId)

        composeRule.onNodeWithTag("history_clear_all_button").assertIsDisplayed().performClick()
        assertTrue(clearedAll)

        // Close Watch History modal and verify live progress card on Downloads screen
        composeRule.onNodeWithTag("watch_history_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("active_download_progress_card").assertIsDisplayed()
        composeRule.onNodeWithTag("active_download_stats", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("pause_resume_download_button").assertIsDisplayed().performClick()
        assertTrue(paused)
        composeRule.onNodeWithTag("cancel_download_button").assertIsDisplayed().performClick()
        assertTrue(cancelled)
    }

    @Test
    fun downloadsScreen_showsAccountCard_andInlineSearchHistoryDropdownWithBottomClear() {
        var clearedSearchHistory = false
        var clickedQuery: String? = null
        val authUser = com.example.ui.viewmodel.AuthUserUi(
            uid = "u_123",
            displayName = "Ali Dev",
            email = "ali@example.com",
            photoUrl = null
        )

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = emptyList(),
                    allSongs = emptyList(),
                    selectedTopTab = 0,
                    authUser = authUser,
                    searchHistory = listOf("موسيقى عراقية", "حفلات مباشرة"),
                    onSelectSearchHistoryQuery = { clickedQuery = it },
                    onClearSearchHistory = { clearedSearchHistory = true },
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onGoToHome = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_settings_button").assertDoesNotExist()
        composeRule.onNodeWithTag("library_tab_4").assertDoesNotExist()
        composeRule.onNodeWithTag("library_account_avatar_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_account_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Ali Dev", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("library_account_settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("library_account_history_button").assertIsDisplayed()
        composeRule.onNodeWithTag("library_account_dialog_close").performClick()
        composeRule.waitForIdle()

        // Clicking search toggle opens library mini search & focusing it reveals inline dropdown
        composeRule.onNodeWithTag("library_search_toggle_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_mini_search_input").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_search_history_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("library_search_history_item_0").assertIsDisplayed().performClick()
        assertEquals("موسيقى عراقية", clickedQuery)

        // Open again and click bottom clear button
        composeRule.onNodeWithTag("library_mini_search_input").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("clear_search_history_button").assertIsDisplayed().performClick()
        assertTrue(clearedSearchHistory)
    }

    @Test
    fun homeScreen_showsSearchResultsHeaderAtTop_whenSearching() {
        val sample = sampleYoutubeSong()
        composeRule.setContent {
            RahmaRiadTheme {
                HomeScreen(
                    allSongs = listOf(sample),
                    songs = listOf(sample),
                    reels = emptyList(),
                    isLoadingFeed = false,
                    selectedCategory = SongCategory.ALL,
                    searchQuery = "وعد",
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = null,
                    activeDownloadProgress = 0,
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("search_results_header").assertIsDisplayed()
        composeRule.onNodeWithText("نتائج البحث (1)", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun videoCard_rendersRealMetadataWithoutSourceBadge() {
        val cleanYoutubeSong = Song(
            id = "yt_ui_real",
            title = "Al Kawkab",
            arabicTitle = "رحمة رياض - الكوكب",
            category = SongCategory.LATEST,
            durationFormatted = "3:55",
            viewsCount = "2.5 مليون مشاهدة",
            publishDate = "2021-07-04",
            externalUrl = "https://www.youtube.com/watch?v=kawkab123",
            youtubeVideoId = "kawkab123",
            thumbnailUrl = "https://i.ytimg.com/vi/kawkab123/hqdefault.jpg",
            sourcePlatform = "رحمة رياض",
            channelHandle = "@RahmaRiad"
        )

        var favoriteToggled = false
        var dislikedState by mutableStateOf(false)

        composeRule.setContent {
            RahmaRiadTheme {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    VideoCard(
                        song = cleanYoutubeSong,
                        isFavorite = false,
                        isDownloaded = false,
                        isDisliked = dislikedState,
                        onSongClick = {},
                        onFavoriteToggle = { favoriteToggled = true },
                        onDislike = { dislikedState = !dislikedState },
                        onDownloadClick = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_subtitle_yt_ui_real", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("2.5 مليون مشاهدة", substring = true, useUnmergedTree = true).assertIsDisplayed()
        val expectedRelativeDate = RahmaCatalog.formatRelativePublishTime("2021-07-04")
        composeRule.onNodeWithTag("video_publish_age_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onAllNodesWithText(
            expectedRelativeDate,
            substring = true,
            useUnmergedTree = true
        )[0].assertIsDisplayed()
        composeRule.onNodeWithTag("video_source_badge_yt_ui_real", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("video_favorite_button_yt_ui_real").assertIsDisplayed().performClick()
        assertTrue(favoriteToggled)

        composeRule.onNodeWithContentDescription("لا يعجبني").assertExists()
        composeRule.onNodeWithTag("video_dislike_button_yt_ui_real").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(dislikedState)
        composeRule.onNodeWithContentDescription("إزالة عدم الإعجاب").assertExists()

        // Pressing dislike a second time removes the dislike
        composeRule.onNodeWithTag("video_dislike_button_yt_ui_real").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertFalse(dislikedState)
        composeRule.onNodeWithContentDescription("لا يعجبني").assertExists()
    }

    @Test
    fun rahmaCatalog_personalizedRanking_prioritizesLikedWatchedTopicsAndExcludesDisliked() {
        val favSong = Song(
            id = "fav_1",
            title = "Iraqi Poetry",
            arabicTitle = "قصيدة بغداد القديمة",
            sourcePlatform = "قناة التراث"
        )
        val matchingSong = Song(
            id = "match_1",
            title = "Baghdad Poem",
            arabicTitle = "قصيدة عن بغداد",
            sourcePlatform = "قناة التراث"
        )
        val neutralSong = Song(
            id = "neutral_1",
            title = "Generic Clip",
            arabicTitle = "مقطع عام",
            sourcePlatform = "منوعات"
        )
        val dislikedTopicSong = Song(
            id = "bad_topic_1",
            title = "Noisy Remix",
            arabicTitle = "ريمكس صاخب جداً",
            sourcePlatform = "منوعات"
        )
        val explicitlyDisliked = Song(
            id = "disliked_1",
            title = "Hidden Clip",
            arabicTitle = "مقطع غير مرغوب",
            youtubeVideoId = "bad_yt"
        )

        val ranked = RahmaCatalog.applyPersonalizedRanking(
            songs = listOf(dislikedTopicSong, neutralSong, explicitlyDisliked, matchingSong),
            watchHistory = listOf(favSong),
            favoriteSongs = listOf(favSong),
            searchHistory = listOf("قصيدة بغداد"),
            dislikedIds = setOf("disliked_1"),
            dislikedKeywords = listOf("ريمكس", "صاخب"),
            prioritizeRahmaRiad = false,
            prioritizeBasim = false
        )

        assertFalse(ranked.any { it.id == "disliked_1" })
        assertEquals("match_1", ranked.first().id)
        assertEquals("bad_topic_1", ranked.last().id)
    }

    @Test
    fun homeScreen_basimMode_hidesFeaturedAndConcertsAndUsesQasaidWording() {
        val sample = Song(
            id = "basim_1",
            title = "Basim Karbalai",
            arabicTitle = "قصيدة حسينية - باسم الكربلائي",
            category = SongCategory.LATEST,
            isFeatured = true,
            youtubeVideoId = "basim123",
            sourcePlatform = "باسم الكربلائي",
            channelHandle = "@BasimKarbalai"
        )
        composeRule.setContent {
            RahmaRiadTheme(artistMode = com.example.model.ArtistMode.BASIM_KARBALAI) {
                HomeScreen(
                    allSongs = listOf(sample),
                    songs = listOf(sample),
                    reels = emptyList(),
                    isLoadingFeed = false,
                    selectedCategory = SongCategory.ALL,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = null,
                    activeDownloadProgress = 0,
                    artistMode = com.example.model.ArtistMode.BASIM_KARBALAI,
                    hideCategoriesBar = false,
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("artist_mode_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("home_sort_button").assertIsDisplayed()
        composeRule.onNodeWithTag("featured_shelf_section").assertDoesNotExist()
        composeRule.onNodeWithText("حفلات ومهرجانات", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("قصائد مميزة", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun catalog_shortsTabStrictlyScopesToSelectedArtist_andHomeShelfIncludesTrending() {
        val rahmaShort = RahmaReel(
            id = "r_rahma",
            title = "رحمة رياض - الكوكب #shorts",
            sourceUrl = "https://www.youtube.com/shorts/rahma1",
            youtubeVideoId = "rahma1",
            platformLabel = "Rahma Riad | رحمة رياض",
            channelHandle = "@RahmaRiad",
            viewsCount = "500K"
        )
        val basimShort = RahmaReel(
            id = "r_basim",
            title = "باسم الكربلائي - قصيدة #shorts",
            sourceUrl = "https://www.youtube.com/shorts/basim1",
            youtubeVideoId = "basim1",
            platformLabel = "باسم الكربلائي",
            channelHandle = "@BasimKarbalai",
            viewsCount = "800K"
        )
        val genericTrendingShort = RahmaReel(
            id = "r_trend",
            title = "مقطع رياضي رائج #shorts",
            sourceUrl = "https://www.youtube.com/shorts/trend1",
            youtubeVideoId = "trend1",
            platformLabel = "منوعات عربية",
            viewsCount = "2.5M"
        )
        val trendingLatmiyaShort = RahmaReel(
            id = "r_latmiya_trend",
            title = "لطمية حسينية رائجة للرادود محمد الحلفي #shorts",
            sourceUrl = "https://www.youtube.com/shorts/trend2",
            youtubeVideoId = "trend2",
            platformLabel = "قناة الشعائر",
            viewsCount = "1.9M"
        )
        val allReels = listOf(genericTrendingShort, trendingLatmiyaShort, basimShort, rahmaShort)

        val rahmaSettings = AppSettings(rahmaRiadModeEnabled = true, basimKarbalaiModeEnabled = false)
        val rahmaShortsTab = RahmaCatalog.filterReelsForShortsTab(allReels, rahmaSettings)
        assertEquals(listOf("r_rahma"), rahmaShortsTab.map { it.id })

        val rahmaHomeShelf = RahmaCatalog.filterReelsForHomeShelf(allReels, rahmaSettings)
        assertEquals(listOf("r_rahma", "r_trend"), rahmaHomeShelf.map { it.id })

        val basimSettings = AppSettings(rahmaRiadModeEnabled = false, basimKarbalaiModeEnabled = true)
        val basimShortsTab = RahmaCatalog.filterReelsForShortsTab(allReels, basimSettings)
        assertEquals(listOf("r_basim"), basimShortsTab.map { it.id })

        val basimHomeShelf = RahmaCatalog.filterReelsForHomeShelf(allReels, basimSettings)
        assertEquals(listOf("r_basim", "r_latmiya_trend"), basimHomeShelf.map { it.id })

        val neutralSettings = AppSettings(rahmaRiadModeEnabled = false, basimKarbalaiModeEnabled = false)
        val neutralShortsTab = RahmaCatalog.filterReelsForShortsTab(allReels, neutralSettings)
        assertEquals(listOf("r_trend", "r_latmiya_trend", "r_basim", "r_rahma"), neutralShortsTab.map { it.id })

        // Single-entity reel lists must NOT be displayed on the Home Reels shelf
        val rahmaOnlyReels = (1..5).map { idx ->
            RahmaReel(
                id = "only_rahma_$idx",
                title = "رحمة رياض - مقطع $idx",
                sourceUrl = "https://www.youtube.com/shorts/rr$idx",
                youtubeVideoId = "rr$idx",
                platformLabel = "رحمة رياض",
                channelHandle = "@RahmaRiad",
                viewsCount = "${idx}00K"
            )
        }
        assertTrue(RahmaCatalog.filterReelsForHomeShelf(rahmaOnlyReels, rahmaSettings).isEmpty())

        // Multi-creator reel pools are round-robin interleaved so no single entity monopolizes the shelf
        val multiChannelPool = rahmaOnlyReels + listOf(
            RahmaReel(
                id = "creator_a_1",
                title = "مقطع منوع رائج #shorts",
                sourceUrl = "https://www.youtube.com/shorts/ca1",
                youtubeVideoId = "ca1",
                platformLabel = "قناة المنوعات",
                channelHandle = "@Varieties",
                viewsCount = "900K"
            ),
            RahmaReel(
                id = "creator_b_1",
                title = "مقطع موسيقي عربي #shorts",
                sourceUrl = "https://www.youtube.com/shorts/cb1",
                youtubeVideoId = "cb1",
                platformLabel = "قناة الطرب",
                channelHandle = "@TarabTV",
                viewsCount = "700K"
            )
        )
        val diversified = RahmaCatalog.filterReelsForHomeShelf(multiChannelPool, rahmaSettings)
        assertTrue(diversified.size >= 3)
        // First 3 items come from distinct creators rather than stacking all Rahma reels together
        val topThreeIds = diversified.take(3).map { it.id }.toSet()
        assertTrue(topThreeIds.contains("creator_a_1"))
        assertTrue(topThreeIds.contains("creator_b_1"))
    }

    @Test
    fun basimMode_blocksAllSongsEvenInSearch_andAllowsSixDevotionalTopics() {
        assertTrue(RahmaCatalog.isSongSearchQuery("أغاني عراقية"))
        assertTrue(RahmaCatalog.isSongSearchQuery("اغنية جديدة"))
        assertTrue(RahmaCatalog.isSongSearchQuery("رحمة رياض"))
        assertTrue(RahmaCatalog.isSongSearchQuery("best arabic songs 2025"))
        assertFalse(RahmaCatalog.isSongSearchQuery("لطميات باسم الكربلائي"))
        assertFalse(RahmaCatalog.isSongSearchQuery("قصائد محرم"))
        assertFalse(RahmaCatalog.isSongSearchQuery("مجالس حسينية"))
        assertFalse(RahmaCatalog.isSongSearchQuery("أدعية وزيارات"))
        assertFalse(RahmaCatalog.isSongSearchQuery("أناشيد إسلامية بدون موسيقى"))
        assertFalse(RahmaCatalog.isSongSearchQuery("رواديد كربلاء تراب الحسين"))

        val popSong = Song(
            id = "pop_1",
            title = "Arabic Pop",
            arabicTitle = "أغنية عربية جديدة 2025",
            youtubeVideoId = "pop1",
            sourcePlatform = "روتانا"
        )
        val basimQasida = Song(
            id = "basim_q",
            title = "Basim Qasida",
            arabicTitle = "قصيدة باسم الكربلائي",
            youtubeVideoId = "bq1",
            sourcePlatform = "باسم الكربلائي",
            channelHandle = "@bk"
        )
        val duaClip = Song(
            id = "dua_1",
            title = "Dua Kumayl",
            arabicTitle = "دعاء كميل بصوت مؤثر",
            youtubeVideoId = "dua1",
            sourcePlatform = "مجالس وأدعية"
        )
        val rawadeedClip = Song(
            id = "rad_1",
            title = "Latmiya",
            arabicTitle = "لطمية حسينية للرواديد",
            youtubeVideoId = "rad1",
            sourcePlatform = "قناة الرواديد"
        )
        val filtered = RahmaCatalog.filterForBasimMode(listOf(popSong, basimQasida, duaClip, rawadeedClip))
        assertEquals(listOf("basim_q", "dua_1", "rad_1"), filtered.map { it.id })
    }

    @Test
    fun homeScreen_basimMode_showsOnlySixSuggestionChips_andBlocksSongSearch() {
        var clickedTopic: com.example.model.BasimSuggestionTopic? = null
        val basimSong = Song(
            id = "basim_1",
            title = "Basim Karbalai",
            arabicTitle = "لطمية باسم الكربلائي",
            youtubeVideoId = "b1",
            sourcePlatform = "باسم الكربلائي",
            channelHandle = "@bk"
        )
        composeRule.setContent {
            RahmaRiadTheme(artistMode = com.example.model.ArtistMode.BASIM_KARBALAI) {
                HomeScreen(
                    allSongs = listOf(basimSong),
                    songs = emptyList(),
                    reels = emptyList(),
                    isLoadingFeed = false,
                    selectedCategory = SongCategory.ALL,
                    searchQuery = "أغاني",
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = null,
                    activeDownloadProgress = 0,
                    artistMode = com.example.model.ArtistMode.BASIM_KARBALAI,
                    hideCategoriesBar = false,
                    onCategorySelected = {},
                    onBasimTopicSelected = { clickedTopic = it },
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Only the 6 approved Basim suggestion chips exist alongside الكل
        com.example.model.BasimSuggestionTopic.entries.forEach { topic ->
            composeRule.onNodeWithTag("basim_topic_chip_${topic.name.lowercase()}").assertExists()
        }
        composeRule.onNodeWithTag("basim_topic_chip_latmiyat").performClick()
        assertEquals(com.example.model.BasimSuggestionTopic.LATMIYAT, clickedTopic)

        // Blocked song search notice is visible and old song/music categories do not exist
        composeRule.onNodeWithText("وضع باسم الكربلائي: لا تُعرض الأغاني أبداً حتى بالبحث", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("فيديو كليب", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("أغاني مميزة", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun homeScreen_reelsShelf_displaysTrendingWithSelectedArtistHeader() {
        val sampleReel = RahmaReel(
            id = "reel_home_1",
            title = "شورتس رائج",
            sourceUrl = "https://www.youtube.com/shorts/r1",
            youtubeVideoId = "r1",
            platformLabel = "Rahma Riad"
        )
        val sampleSong = sampleYoutubeSong()
        composeRule.setContent {
            RahmaRiadTheme {
                HomeScreen(
                    allSongs = listOf(sampleSong),
                    songs = listOf(sampleSong),
                    reels = listOf(sampleReel),
                    isLoadingFeed = false,
                    selectedCategory = SongCategory.ALL,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = null,
                    activeDownloadProgress = 0,
                    artistMode = com.example.model.ArtistMode.RAHMA_RIAD,
                    showReelsInHome = true,
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_reels_shelf").assertIsDisplayed()
        composeRule.onNodeWithTag("home_reels_header_text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("شورتس الرائجة • رحمة رياض", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun appCacheManager_configuresHighCapacityCachesAndStreamPersistence() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        com.example.data.cache.AppCacheManager.initialize(context)

        val imageLoader = com.example.data.cache.AppCacheManager.getImageLoader(context)
        assertTrue(imageLoader.memoryCache != null)
        assertTrue(imageLoader.diskCache != null)
        val diskCacheMax = imageLoader.diskCache?.maxSize ?: 0L
        assertTrue(diskCacheMax in (192L * 1024L * 1024L)..(320L * 1024L * 1024L))

        // Cached MediaSource factory & instant-start LoadControls build cleanly
        com.example.data.cache.AppCacheManager.buildCachedDataSourceFactory(context)
        val mainLoad = com.example.data.cache.AppCacheManager.buildMainPlayerLoadControl()
        val shortsLoad = com.example.data.cache.AppCacheManager.buildShortsLoadControl()
        assertTrue(mainLoad != null)
        assertTrue(shortsLoad != null)

        // Direct stream resolution cache persists valid entries without clearing
        val sampleUrl = "https://www.youtube.com/watch?v=cacheTest123"
        val directMp4 = "https://cdn.example.com/video/cacheTest123.mp4"
        com.example.data.remote.MediaStreamResolver.preCacheDirectMediaStream(
            pageUrl = sampleUrl,
            directMediaUrl = directMp4,
            title = "Cached Video",
            platformLabel = "يوتيوب"
        )
        val cached = com.example.data.remote.MediaStreamResolver.getCachedStream(
            sourceUrl = sampleUrl,
            preferredQuality = com.example.model.PreferredQuality.HIGH
        )
        assertEquals(directMp4, cached?.streamUrl)
        assertTrue(cached?.isDirectVerified == true)
    }
}
