package com.example

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.data.RahmaCatalog
import com.example.data.remote.LinkValidator
import com.example.data.remote.OfficialChannelFeedService
import com.example.model.AppSettings
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.LinkSourceConfig
import com.example.model.LinkSourceType
import com.example.model.RahmaReel
import com.example.model.Song
import com.example.model.SongCategory
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsManager
import com.example.data.local.LocalFileEntity
import com.example.model.LocalMediaDisplayMode
import com.example.model.LocalMediaType
import com.example.ui.components.LinkSourcesSettingsSection
import com.example.ui.components.LocalMediaHub
import com.example.ui.components.YouTubeTopBar
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.flow.flowOf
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
class UiControlsAndPinnedLinksRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreen_collapsibleSourceFilter_selectsSourceAndClears() {
        var chosenSource: LinkSourceType? = null
        var cleared = false

        val songs = listOf(
            Song(
                id = "yt_demo",
                title = "YouTube Song",
                arabicTitle = "أغنية يوتيوب",
                category = SongCategory.LATEST,
                youtubeVideoId = "abc123",
                externalUrl = "https://www.youtube.com/watch?v=abc123",
                sourcePlatform = "رحمة رياض الرسمية"
            )
        )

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
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    selectedSourceFilter = null,
                    enabledSources = listOf(LinkSourceType.YOUTUBE, LinkSourceType.INSTAGRAM, LinkSourceType.TIKTOK),
                    onSourceFilterSelected = {
                        chosenSource = it
                        if (it == null) cleared = true
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_source_filter_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_source_option_instagram").assertIsDisplayed().performClick()
        assertEquals(LinkSourceType.INSTAGRAM, chosenSource)

        composeRule.onNodeWithTag("home_source_filter_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_source_option_all").assertIsDisplayed().performClick()
        assertTrue(cleared)
    }

    @Test
    fun downloadsScreen_switchesBetweenListAndGridViews() {
        var gridMode = false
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
            val gridState = androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf(false)
            }
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = listOf(item),
                    allSongs = emptyList(),
                    selectedTopTab = 1,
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
        composeRule.onNodeWithTag("downloads_view_mode_toggle").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, toggleCount)
        composeRule.onNodeWithTag("downloads_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("download_grid_card_dl_1").assertIsDisplayed()
    }

    @Test
    fun linkSourcesSettingsSection_hidesOtherCard_keepsCustomLink_andEditsPinnedUrl() {
        var updatedSource: LinkSourceType? = null
        var updatedConfig: LinkSourceConfig? = null

        composeRule.setContent {
            RahmaRiadTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    LinkSourcesSettingsSection(
                        settings = AppSettings(),
                        accentHex = YouTubeRed,
                        customTheme = LocalCustomTheme.current,
                        onSetAllEnabled = {},
                        onSetSourceEnabled = { _, _ -> },
                        onUpdateSourceConfig = { src, cfg ->
                            updatedSource = src
                            updatedConfig = cfg
                        },
                        onUpdateCustomSourceConfig = {},
                        onAddCustomDomain = {},
                        onRemoveCustomDomain = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_source_card_other").assertDoesNotExist()
        composeRule.onNodeWithText("مواقع مخصصة / أخرى", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("custom_link_domain_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("link_source_edit_url_instagram").performScrollTo().assertIsDisplayed().performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_source_url_input")
            .performTextReplacement("https://www.instagram.com/rahmariadh")
        composeRule.onNodeWithTag("save_source_url_button").performClick()

        assertEquals(LinkSourceType.INSTAGRAM, updatedSource)
        assertEquals("https://www.instagram.com/rahmariadh", updatedConfig?.customUrl)
    }

    @Test
    fun shortsScreen_togglesHideControlsAndAutoScrollCleanly() {
        val reel = RahmaReel(
            id = "reel_ig_1",
            title = "ريل رحمة رياض إنستغرام",
            sourceUrl = "https://www.instagram.com/reel/C9TestReel/",
            platformLabel = "إنستغرام • @rahmariadh",
            channelHandle = "@rahmariadh"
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
        composeRule.onNodeWithTag("shorts_auto_scroll_toggle").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("shorts_hide_controls_button").assertIsDisplayed().performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_show_controls_button").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_filter_bar").assertDoesNotExist()

        composeRule.onNodeWithTag("shorts_show_controls_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_filter_bar").assertIsDisplayed()
    }

    @Test
    fun tiktokGoogleRedirectUnwrapsToRahmaRiad_andSpotifyIsPlayable_andClipsParseCorrectly() {
        val googleRedirect =
            "https://www.google.com/url?sa=t&source=web&rct=j&opi=89978449&url=https://www.tiktok.com/%40rahmariad%3Flang%3Dar&ved=2ahUKEw"
        val unwrapped = LinkValidator.unwrapRedirectWrapperUrl(googleRedirect)
        assertEquals("https://www.tiktok.com/@rahmariad?lang=ar", unwrapped)
        assertEquals(LinkSourceType.TIKTOK, LinkValidator.detectSource(unwrapped).sourceType)

        assertFalse(LinkValidator.isWebOnlyNonPlayableUrl("https://open.spotify.com/track/4cOdK2wGLETKBW3PvgPWqT"))

        val ttSong = Song(
            id = "tt_official",
            title = "TikTok Live",
            arabicTitle = "مقطع تيك توك رحمة",
            category = SongCategory.REELS,
            externalUrl = "https://www.tiktok.com/@rahmariad/video/7400112233",
            channelHandle = "@rahmariad",
            sourcePlatform = "تيك توك",
            isShort = true
        )
        assertTrue(RahmaCatalog.isOfficialRahmaChannel(ttSong))
        assertEquals(LinkSourceType.TIKTOK, LinkValidator.detectSource(ttSong.externalUrl!!).sourceType)

        val igClipsJson = """
            {
              "items": [
                {
                  "media": {
                    "code": "C_ReelsTest99",
                    "taken_at": 1730000000,
                    "play_count": 320000,
                    "caption": { "text": "حفل بغداد الكبير ✨ #رحمة_رياض" },
                    "user": { "username": "rahmariadh", "full_name": "Rahma Riad" },
                    "video_versions": [
                      { "url": "https://scontent.cdninstagram.com/v/reel_hd_99.mp4", "width": 1080 }
                    ],
                    "image_versions2": {
                      "candidates": [
                        { "url": "https://scontent.cdninstagram.com/v/reel_cover_99.jpg", "width": 1080 }
                      ]
                    }
                  }
                }
              ]
            }
        """.trimIndent()
        val igItems = OfficialChannelFeedService.parseInstagramClipsJson(igClipsJson, "rahmariadh")
        assertEquals(1, igItems.size)
        assertEquals("https://www.instagram.com/reel/C_ReelsTest99/", igItems.first().sourceUrl)
        assertEquals("https://scontent.cdninstagram.com/v/reel_cover_99.jpg", igItems.first().thumbnailUrl)
        assertTrue(igItems.first().isOfficialChannel)

        val spotifyHtml = """
            <html><body>
              <a href="https://open.spotify.com/track/5nTtCOC16OY7B4n2f6r2k1">Rahma Riad - Al Kawkab</a>
              <script id="__NEXT_DATA__" type="application/json">{"props":{"audioPreview":{"url":"https://p.scdn.co/mp3-preview/abc123456"}}}</script>
            </body></html>
        """.trimIndent()
        val spItems = OfficialChannelFeedService.parseSpotifyHtml(spotifyHtml)
        assertEquals(1, spItems.size)
        assertEquals("https://open.spotify.com/track/5nTtCOC16OY7B4n2f6r2k1", spItems.first().sourceUrl)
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

        val list = listOf(generalSong, partialSong, exactMatchSong)

        // Query: "الكوكب"
        val results = RahmaCatalog.searchSongs(list, "الكوكب")

        // Exact match "الكوكب" must be first
        assertEquals(2, results.size)
        assertEquals("exact_1", results[0].id)
        // Partial token match "كوكب" comes second
        assertEquals("partial_3", results[1].id)
    }

    @Test
    fun libraryHub_hasUnifiedSettingsButton_fullDeviceScanButton_andFolderFileMode() {
        var scanInvoked = false
        var chosenDisplayMode: LocalMediaDisplayMode? = null

        val sampleFile = LocalFileEntity(
            id = "file_1",
            uriString = "content://media/external/video/media/1",
            displayName = "رحمة رياض - الكوكب",
            sizeFormatted = "15 MB",
            mimeType = "video/mp4",
            durationFormatted = "3:30",
            mediaType = "VIDEO",
            folderName = "Download",
            sizeBytes = 15_000_000L,
            dateModified = System.currentTimeMillis()
        )

        composeRule.setContent {
            RahmaRiadTheme {
                LocalMediaHub(
                    localFiles = listOf(sampleFile),
                    grantedFolderUris = emptySet(),
                    customTheme = LocalCustomTheme.current,
                    displayMode = LocalMediaDisplayMode.FILES,
                    onDisplayModeChange = { chosenDisplayMode = it },
                    onGrantFolderUri = {},
                    onRemoveFolderUri = {},
                    onImportPickedFiles = {},
                    onPlayMediaFile = {},
                    onDeleteLocalFile = {},
                    onRefreshScan = {},
                    onComprehensiveScan = { scanInvoked = true }
                )
            }
        }

        composeRule.waitForIdle()
        // 1. Comprehensive device scan button is present and clickable
        composeRule.onNodeWithTag("full_device_scan_button").assertIsDisplayed().performClick()
        assertTrue(scanInvoked)

        // 2. Unified Settings & Sort button is present
        composeRule.onNodeWithTag("local_media_settings_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // 3. In the unified settings dialog, verify display mode options (Files vs Folders)
        composeRule.onNodeWithTag("display_mode_files").assertIsDisplayed()
        composeRule.onNodeWithTag("display_mode_folders").assertIsDisplayed().performClick()
        assertEquals(LocalMediaDisplayMode.FOLDERS, chosenDisplayMode)
    }

    @Test
    fun topBar_favoritesButtonRendersWithBadge_andNavigates() {
        var favoritesClicked = false
        composeRule.setContent {
            RahmaRiadTheme {
                YouTubeTopBar(
                    unreadNotificationsCount = 2,
                    favoritesCount = 5,
                    isGridView = false,
                    onNotificationClick = {},
                    onFavoritesClick = { favoritesClicked = true },
                    onToggleGridView = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_bar_favorites_button").assertIsDisplayed().performClick()
        assertTrue(favoritesClicked)
    }

    @Test
    fun settingsManager_persistsShowLocalMediaInHomeFeed_andDisplayMode() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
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
}
