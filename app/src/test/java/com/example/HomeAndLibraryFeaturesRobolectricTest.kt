package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.RahmaCatalog
import com.example.data.remote.GroundedWebSource
import com.example.data.remote.SearchGroundingService
import com.example.model.AppSettings
import com.example.model.LinkSourceConfig
import com.example.model.LinkSourceType
import com.example.model.RahmaReel
import com.example.model.RecentPlayedItem
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.SongSortOption
import com.example.model.defaultLinkSourceConfigs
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

    private fun sampleInstagramReelSong() = Song(
        id = "ig_1",
        title = "Instagram Reel",
        arabicTitle = "كواليس إنستغرام",
        category = SongCategory.REELS,
        durationFormatted = "0:45",
        viewsCount = "500K",
        externalUrl = "https://www.instagram.com/reel/C9Test1/",
        thumbnailUrl = "https://cdn.example.com/ig_thumb.jpg",
        sourcePlatform = "رحمة رياض • إنستغرام الرسمي",
        channelHandle = "@rahmariadh",
        isShort = true
    )

    private fun sampleCustomSiteSong() = Song(
        id = "custom_1",
        title = "Baghdad Live Concert",
        arabicTitle = "حفل بغداد الحصري",
        category = SongCategory.CONCERTS,
        durationFormatted = "4:20",
        externalUrl = "https://music.baghdad.iq/watch/101",
        sourcePlatform = "موسيقى بغداد",
        channelHandle = ""
    )

    @Test
    fun catalogAndGroundedSearch_strictlyRespectSettingsEnabledSourcesAndCustomSites() {
        val baseConfigs = defaultLinkSourceConfigs().toMutableMap()
        baseConfigs[LinkSourceType.YOUTUBE] = LinkSourceConfig(enabled = false)
        baseConfigs[LinkSourceType.INSTAGRAM] = LinkSourceConfig(enabled = true)
        baseConfigs[LinkSourceType.OTHER] = LinkSourceConfig(enabled = true)

        val settings = AppSettings(
            linkSources = baseConfigs,
            customLinkDomains = listOf("music.baghdad.iq")
        )

        val all = listOf(sampleYoutubeSong(), sampleInstagramReelSong(), sampleCustomSiteSong())
        val filtered = RahmaCatalog.filterByEnabledSources(all, settings)

        assertEquals(2, filtered.size)
        assertFalse(filtered.any { it.id == "yt_1" })
        assertTrue(filtered.any { it.id == "ig_1" })
        assertTrue(filtered.any { it.id == "custom_1" })

        val igLabel = RahmaCatalog.displayMediaSourceLabel(sampleInstagramReelSong(), settings.customLinkDomains)
        val ytLabel = RahmaCatalog.displayMediaSourceLabel(sampleYoutubeSong(), settings.customLinkDomains)
        val customLabel = RahmaCatalog.displayMediaSourceLabel(sampleCustomSiteSong(), settings.customLinkDomains)
        assertEquals("إنستغرام", igLabel)
        assertEquals("يوتيوب", ytLabel)
        assertEquals("موقع مخصص (music.baghdad.iq)", customLabel)

        val reels = listOf(
            RahmaReel(id = "r_yt", title = "YT Short", sourceUrl = "https://www.youtube.com/shorts/abc"),
            RahmaReel(id = "r_ig", title = "IG Reel", sourceUrl = "https://www.instagram.com/reel/xyz/")
        )
        val filteredReels = RahmaCatalog.filterReelsByEnabledSources(reels, settings)
        assertEquals(listOf("r_ig"), filteredReels.map { it.id })

        val prompt = SearchGroundingService.buildSearchPrompt(
            rawQuery = "أغاني رحمة رياض",
            enabledSources = listOf(LinkSourceType.INSTAGRAM, LinkSourceType.OTHER),
            customDomains = listOf("music.baghdad.iq")
        )
        assertTrue(prompt.contains("إنستغرام"))
        assertTrue(prompt.contains("music.baghdad.iq"))

        val groundedFiltered = SearchGroundingService.filterGroundedSourcesBySettings(
            sources = listOf(
                GroundedWebSource("YT", "https://www.youtube.com/watch?v=123", "youtube.com"),
                GroundedWebSource("IG", "https://www.instagram.com/rahmariadh/", "instagram.com"),
                GroundedWebSource("Baghdad", "https://music.baghdad.iq/live", "music.baghdad.iq")
            ),
            settings = settings
        )
        assertEquals(listOf("IG", "Baghdad"), groundedFiltered.map { it.title })
    }

    @Test
    fun homeScreen_displaysSortOptionsAndMediaSourceBadges() {
        var selectedSort: SongSortOption? = null
        val customDomains = listOf("music.baghdad.iq")
        val songs = listOf(sampleYoutubeSong(), sampleCustomSiteSong())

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
                    customLinkDomains = customDomains,
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    sortOption = SongSortOption.DEFAULT,
                    onSortOptionSelected = { selectedSort = it }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_search_suggestions").assertDoesNotExist()
        composeRule.onNodeWithTag("home_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sort_option_most_viewed").assertIsDisplayed().performClick()
        assertEquals(SongSortOption.MOST_VIEWED, selectedSort)

        composeRule.onNodeWithTag("home_video_feed").performScrollToNode(hasTestTag("video_card_yt_1"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_source_badge_yt_1", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("المصدر: يوتيوب", useUnmergedTree = true).assertExists()
    }

    @Test
    fun downloadsScreen_opensListeningHistoryFirstWithSourcePublisherTimeAndIndividualDelete() {
        var deletedId: String? = null
        var clearedAll = false
        var openedSettings = false
        val song = sampleInstagramReelSong()
        val now = 1_700_000_000_000L
        val fiveMinutesAgo = now - (5 * 60_000L)
        assertEquals("منذ 5 د", formatPlayedAtArabic(fiveMinutesAgo, now))

        val recent = listOf(RecentPlayedItem(song = song, playedAt = System.currentTimeMillis() - 120_000L))

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = emptyList(),
                    allSongs = listOf(song),
                    selectedTopTab = 3,
                    recentPlayed = recent,
                    onOpenDownloadSettings = { openedSettings = true },
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onDeleteRecentHistoryItem = { deletedId = it },
                    onClearRecentHistory = { clearedAll = true },
                    onGoToHome = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_settings_button").assertIsDisplayed().performClick()
        assertTrue(openedSettings)

        composeRule.onNodeWithTag("library_tab_3").assertIsDisplayed()
        composeRule.onNodeWithTag("listening_history_list").assertIsDisplayed()
        composeRule.onNodeWithTag("history_item_card_ig_1").assertIsDisplayed()
        composeRule.onNodeWithTag("history_thumb_ig_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("كواليس إنستغرام", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(RahmaCatalog.OFFICIAL_INSTAGRAM_AR_NAME, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("المصدر: إنستغرام", substring = true, useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("history_delete_ig_1").assertIsDisplayed().performClick()
        assertEquals("ig_1", deletedId)

        composeRule.onNodeWithTag("history_clear_all_button").assertIsDisplayed().performClick()
        assertTrue(clearedAll)
    }

    @Test
    fun videoCard_rendersRealMetadataWithoutDuplicatedPlatformPlaceholders() {
        val cleanSoundCloudSong = Song(
            id = "sc_ui_real",
            title = "Al Kawkab",
            arabicTitle = "رحمة رياض - الكوكب",
            category = SongCategory.LATEST,
            durationFormatted = "3:55",
            viewsCount = "2.5 مليون استماع",
            publishDate = "2021-07-04",
            externalUrl = "https://soundcloud.com/rahma-riad/al-kawkab",
            thumbnailUrl = "https://i1.sndcdn.com/artworks-123-t500x500.jpg",
            channelAvatarUrl = "https://i1.sndcdn.com/avatars-456-t500x500.jpg",
            sourcePlatform = "رحمة رياض",
            channelHandle = "@rahma-riad"
        )
        val brokenLegacySong = Song(
            id = "sc_ui_legacy",
            title = "Broken",
            arabicTitle = "مقطع قديم",
            category = SongCategory.LATEST,
            externalUrl = "https://soundcloud.com/test/track",
            thumbnailUrl = "",
            sourcePlatform = "ساوند كلاود • SoundCloud",
            viewsCount = "ساوند كلاود",
            publishDate = "SoundCloud"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    VideoCard(
                        song = cleanSoundCloudSong,
                        isFavorite = false,
                        isDownloaded = false,
                        onSongClick = {},
                        onFavoriteToggle = {},
                        onDownloadClick = {}
                    )
                    VideoCard(
                        song = brokenLegacySong,
                        isFavorite = false,
                        isDownloaded = false,
                        onSongClick = {},
                        onFavoriteToggle = {},
                        onDownloadClick = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_subtitle_sc_ui_real", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("2.5 مليون استماع", substring = true, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("2021-07-04", substring = true, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("video_subtitle_sc_ui_legacy", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("ساوند كلاود • SoundCloud • ساوند كلاود", substring = true, useUnmergedTree = true)
            .assertDoesNotExist()
    }
}
