package com.example

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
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
import com.example.model.ReelFilter
import com.example.model.defaultLinkSourceConfigs
import com.example.ui.components.LinkSourcesSettingsSection
import com.example.ui.components.LocalMediaHub
import com.example.ui.components.YouTubeTopBar
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.theme.YouTubeRed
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
        composeRule.onNodeWithTag("link_sources_external_button").assertIsDisplayed()
        composeRule.onNodeWithTag("link_sources_custom_button").assertIsDisplayed()

        // External Links mode is active initially; Custom Link controls are separated
        composeRule.onNodeWithTag("link_source_card_other").assertDoesNotExist()
        composeRule.onNodeWithText("مواقع مخصصة / أخرى", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("custom_link_domain_input").assertDoesNotExist()

        // Switch to Custom Link button and verify Custom Link controls appear while External cards hide
        composeRule.onNodeWithTag("link_sources_custom_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("custom_link_domain_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("link_source_card_instagram").assertDoesNotExist()

        // Switch back to External Links button and edit Instagram pinned URL
        composeRule.onNodeWithTag("link_sources_external_button").performScrollTo().performClick()
        composeRule.waitForIdle()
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
    fun topBar_favoritesAndSettingsButtonsRenderAndNavigate() {
        var favoritesClicked = false
        var settingsClicked = false
        composeRule.setContent {
            RahmaRiadTheme {
                YouTubeTopBar(
                    unreadNotificationsCount = 2,
                    favoritesCount = 5,
                    isGridView = false,
                    onNotificationClick = {},
                    onSettingsClick = { settingsClicked = true },
                    onFavoritesClick = { favoritesClicked = true },
                    onToggleGridView = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_bar_favorites_button").assertIsDisplayed().performClick()
        assertTrue(favoritesClicked)

        composeRule.onNodeWithTag("notifications_bell_button").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_settings_button").assertIsDisplayed().performClick()
        assertTrue(settingsClicked)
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

    @Test
    fun linkSourcesSettingsSection_keepsOnlyYoutubeTelegramInstagramAndCustomLink() {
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
                        onUpdateSourceConfig = { _, _ -> },
                        onUpdateCustomSourceConfig = {},
                        onAddCustomDomain = {},
                        onRemoveCustomDomain = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Kept under External Links button: YouTube, Telegram, Instagram, SoundCloud
        composeRule.onNodeWithTag("link_sources_external_button").assertIsDisplayed()
        composeRule.onNodeWithTag("link_sources_custom_button").assertIsDisplayed()
        composeRule.onNodeWithTag("link_source_card_youtube").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("link_source_card_telegram").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("link_source_card_instagram").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("link_source_card_soundcloud").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("custom_link_domain_input").assertDoesNotExist()

        // Removed from Link Sources settings
        composeRule.onNodeWithTag("link_source_card_tiktok").assertDoesNotExist()
        composeRule.onNodeWithTag("link_source_card_facebook").assertDoesNotExist()
        composeRule.onNodeWithTag("link_source_card_whatsapp").assertDoesNotExist()
        composeRule.onNodeWithTag("link_source_card_spotify").assertDoesNotExist()
        composeRule.onNodeWithTag("link_source_card_apple_music").assertDoesNotExist()
        composeRule.onNodeWithTag("link_source_card_google_news").assertDoesNotExist()
        composeRule.onNodeWithTag("link_source_card_google_search").assertDoesNotExist()
        composeRule.onNodeWithTag("link_source_card_google_chrome").assertDoesNotExist()

        // Switch to Custom Link button and verify Custom Link card & controls are separated
        composeRule.onNodeWithTag("link_sources_custom_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("custom_link_card").assertIsDisplayed()
        composeRule.onNodeWithTag("custom_link_domain_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("add_custom_domain_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("link_source_switch_custom").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("link_source_card_youtube").assertDoesNotExist()
    }

    @Test
    fun settingsManager_andHomeScreen_respectShowReelsInHomeAndShowReelsCount() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val sm = SettingsManager(context)

        sm.updateShowReelsInHome(false)
        sm.updateShowReelsCount(false)
        val reloaded = SettingsManager(context)
        assertFalse(reloaded.settings.value.showReelsInHome)
        assertFalse(reloaded.settings.value.showReelsCount)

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
            sourceUrl = "https://www.instagram.com/reel/C9TestReel/",
            platformLabel = "إنستغرام"
        )
        val showReelsState = androidx.compose.runtime.mutableStateOf(true)
        val showCountState = androidx.compose.runtime.mutableStateOf(false)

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
                    showReelsInHome = showReelsState.value,
                    showReelsCount = showCountState.value
                )
            }
        }

        composeRule.waitForIdle()
        // When showReelsInHome = true and showReelsCount = false: shelf visible, count hidden
        composeRule.onNodeWithTag("home_reels_shelf").assertIsDisplayed()
        composeRule.onNodeWithText("مقاطع قصيرة • ريلز", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("مقاطع قصيرة • ريلز (1)", useUnmergedTree = true).assertDoesNotExist()

        // When showReelsCount = true: count becomes visible
        showCountState.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("مقاطع قصيرة • ريلز (1)", useUnmergedTree = true).assertIsDisplayed()

        // When showReelsInHome = false: entire reels shelf disappears
        showReelsState.value = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_reels_shelf").assertDoesNotExist()
    }

    @Test
    fun downloadsScreen_tab0DisplaysLocalMediaInsteadOfWatchHistory() {
        val sampleFile = LocalFileEntity(
            id = "local_first_1",
            uriString = "content://media/external/video/media/99",
            displayName = "حفل بغداد محلي",
            sizeFormatted = "20 MB",
            mimeType = "video/mp4",
            durationFormatted = "4:10",
            mediaType = "VIDEO",
            folderName = "Movies",
            sizeBytes = 20_000_000L,
            dateModified = System.currentTimeMillis()
        )

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = emptyList(),
                    localFiles = listOf(sampleFile),
                    selectedTopTab = 0,
                    showLocalFiles = true,
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onGoToHome = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_tab_0").assertIsDisplayed()
        composeRule.onNodeWithText("الوسائط المحلية (1)", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("سجل المشاهدة (0)", useUnmergedTree = true).assertIsDisplayed()
        // Local Media Hub controls appear immediately on tab 0
        composeRule.onNodeWithTag("full_device_scan_button").assertIsDisplayed()
        composeRule.onNodeWithTag("listening_history_list").assertDoesNotExist()
    }

    @Test
    fun settingsManager_andHomeScreen_canDisableAndHideAiSearch() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val sm = SettingsManager(context)
        assertTrue(sm.settings.value.aiSearchEnabled)

        sm.updateAiSearchEnabled(false)
        val reloaded = SettingsManager(context)
        assertFalse(reloaded.settings.value.aiSearchEnabled)

        val aiEnabledState = androidx.compose.runtime.mutableStateOf(true)
        val sampleSong = Song(
            id = "song_ai_toggle_test",
            title = "AI Toggle Song",
            arabicTitle = "أغنية اختبار الذكاء الاصطناعي",
            category = SongCategory.LATEST,
            youtubeVideoId = "abc123",
            externalUrl = "https://www.youtube.com/watch?v=abc123",
            sourcePlatform = "يوتيوب"
        )
        val groundedSuccess = com.example.data.remote.GroundedSearchUiState.Success(
            query = "رحمة رياض",
            text = "نتيجة بحث تجريبية",
            webQueries = emptyList(),
            sources = emptyList()
        )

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
                    groundedSearchState = groundedSuccess,
                    aiSearchEnabled = aiEnabledState.value,
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_search_more_button").assertIsDisplayed()
        composeRule.onNodeWithTag("grounded_search_card").assertIsDisplayed()

        aiEnabledState.value = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_search_more_button").assertDoesNotExist()
        composeRule.onNodeWithTag("grounded_search_card").assertDoesNotExist()
    }

    @Test
    fun shortsScreen_collapsibleSourceFilter_andSmallSearchButton_filterReelsProperly() {
        val igReel = RahmaReel(
            id = "reel_ig_99",
            title = "مقطع انستغرام حصري",
            sourceUrl = "https://www.instagram.com/reel/IG99/",
            platformLabel = "إنستغرام • @rahmariadh",
            channelHandle = "@rahmariadh"
        )
        val ytReel = RahmaReel(
            id = "reel_yt_88",
            title = "الكوكب مباشر يوتيوب",
            sourceUrl = "https://www.youtube.com/shorts/YT88",
            youtubeVideoId = "YT88",
            platformLabel = "يوتيوب • رحمة رياض",
            channelHandle = "@RahmaRiad"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                ShortsScreen(
                    reels = listOf(igReel, ytReel),
                    enabledSources = LinkSourceType.supportedPlatforms,
                    observeComments = { flowOf(emptyList()) }
                )
            }
        }

        composeRule.waitForIdle()
        // Collapsible source dropdown shows "الكل" and enabled sources
        composeRule.onNodeWithTag("shorts_source_filter_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_source_option_all").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_source_option_instagram").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Instagram reel visible, YouTube reel filtered out
        composeRule.onNodeWithText("مقطع انستغرام حصري", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("الكوكب مباشر يوتيوب", useUnmergedTree = true).assertDoesNotExist()

        // Clear source filter via clear chip
        composeRule.onNodeWithTag("shorts_source_filter_clear").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Open compact search and filter for "الكوكب"
        composeRule.onNodeWithTag("shorts_search_toggle_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_search_input").assertIsDisplayed().performTextReplacement("الكوكب")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("الكوكب مباشر يوتيوب", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("مقطع انستغرام حصري", useUnmergedTree = true).assertDoesNotExist()

        // Clear search restores list
        composeRule.onNodeWithTag("shorts_search_clear_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("مقطع انستغرام حصري", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun settingsManager_settingsScreen_andShortsScreen_customizeCategoriesAndButtons() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val sm = SettingsManager(context)

        val custom = AppSettings(
            hideShortsCategoriesBar = false,
            hiddenShortsCategories = setOf(ReelFilter.INSTAGRAM, ReelFilter.TIKTOK),
            showShortsSourceFilterButton = false,
            showShortsSearchButton = false,
            showShortsAutoScrollButton = false,
            showShortsHideControlsButton = false,
            showShortsLikeButton = false,
            showShortsCommentButton = false,
            showShortsShareButton = false,
            showShortsSaveButton = false,
            showShortsExternalLinkButton = false
        )
        sm.applyAllSettings(custom)
        val reloaded = SettingsManager(context).settings.value
        assertFalse(reloaded.hideShortsCategoriesBar)
        assertEquals(setOf(ReelFilter.INSTAGRAM, ReelFilter.TIKTOK), reloaded.hiddenShortsCategories)
        assertFalse(reloaded.showShortsSourceFilterButton)
        assertFalse(reloaded.showShortsSearchButton)
        assertFalse(reloaded.showShortsLikeButton)
        assertFalse(reloaded.showShortsExternalLinkButton)

        val sampleReel = RahmaReel(
            id = "reel_custom_1",
            title = "شورت مخصص",
            sourceUrl = "https://www.instagram.com/reel/Custom1/",
            platformLabel = "إنستغرام"
        )

        var savedFromSettings: AppSettings? = null
        val useCustomShorts = androidx.compose.runtime.mutableStateOf(true)

        composeRule.setContent {
            RahmaRiadTheme {
                if (useCustomShorts.value) {
                    ShortsScreen(
                        reels = listOf(sampleReel),
                        hideCategoriesBar = true,
                        hiddenCategories = setOf(ReelFilter.INSTAGRAM),
                        showSourceFilterButton = false,
                        showSearchButton = false,
                        showAutoScrollButton = false,
                        showHideControlsButton = false,
                        showLikeButton = false,
                        showCommentButton = false,
                        showShareButton = false,
                        showSaveButton = false,
                        showExternalLinkButton = false,
                        observeComments = { flowOf(emptyList()) }
                    )
                } else {
                    SettingsScreen(
                        settings = AppSettings(),
                        localFiles = emptyList(),
                        onSaveAllSettings = { savedFromSettings = it },
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_categories_row").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_source_filter_button").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_search_toggle_button").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_auto_scroll_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("shorts_hide_controls_button").assertDoesNotExist()
        composeRule.onNodeWithTag("reel_like_button_reel_custom_1").assertDoesNotExist()
        composeRule.onNodeWithTag("reel_comments_button_reel_custom_1").assertDoesNotExist()
        composeRule.onNodeWithTag("reel_share_button_reel_custom_1").assertDoesNotExist()
        composeRule.onNodeWithTag("reel_save_button_reel_custom_1").assertDoesNotExist()
        composeRule.onNodeWithTag("reel_external_link_button_reel_custom_1").assertDoesNotExist()

        // Verify SettingsScreen opens with ALL sections collapsed, then customize Shorts
        useCustomShorts.value = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_hide_categories_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("toggle_hide_shorts_categories_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("link_sources_external_button").assertDoesNotExist()
        composeRule.onNodeWithTag("admin_link_url_input").assertDoesNotExist()
        composeRule.onNodeWithTag("open_about_from_settings_button").assertDoesNotExist()

        composeRule.onNodeWithTag("accordion_shorts_customization").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_category_visibility_switch_instagram").performScrollTo().performClick()
        composeRule.onNodeWithTag("toggle_shorts_search_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("save_settings_button").performClick()
        composeRule.waitForIdle()

        assertTrue(savedFromSettings?.hiddenShortsCategories?.contains(ReelFilter.INSTAGRAM) == true)
        assertFalse(savedFromSettings?.showShortsSearchButton ?: true)
    }

    @Test
    fun globalOpenSearch_persistsInSettings_togglesInUi_andBuildsUnrestrictedPrompt() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val sm = SettingsManager(context)
        assertFalse(sm.settings.value.globalOpenSearchEnabled)

        sm.updateGlobalOpenSearchEnabled(true)
        assertTrue(SettingsManager(context).settings.value.globalOpenSearchEnabled)

        val prompt = com.example.data.remote.SearchGroundingService.buildSearchPrompt(
            rawQuery = "كاظم الساهر",
            openGlobalSearch = true
        )
        assertTrue(prompt.contains("كاظم الساهر"))
        assertFalse(prompt.contains("رحمة رياض"))
        assertFalse(prompt.contains("@RahmaRiad"))

        var savedSettings: AppSettings? = null
        val showHome = androidx.compose.runtime.mutableStateOf(false)

        composeRule.setContent {
            RahmaRiadTheme {
                if (showHome.value) {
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
                        globalOpenSearchEnabled = true,
                        onCategorySelected = {},
                        onSongClick = {},
                        onFavoriteToggle = {},
                        onDownloadClick = {}
                    )
                } else {
                    SettingsScreen(
                        settings = AppSettings(),
                        localFiles = emptyList(),
                        onSaveAllSettings = { savedSettings = it },
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Settings opens fully collapsed; expand display section and enable global open search
        composeRule.onNodeWithTag("toggle_global_open_search").assertDoesNotExist()
        composeRule.onNodeWithTag("accordion_display_categories").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_global_open_search").performScrollTo().performClick()
        composeRule.onNodeWithTag("save_settings_button").performClick()
        composeRule.waitForIdle()

        assertTrue(savedSettings?.globalOpenSearchEnabled == true)

        // Verify HomeScreen search placeholder reflects global open search platform mode
        showHome.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ابحث عن أي أغنية، فيديو، فنان أو موضوع...", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun externalLinksAndCustomLinks_haveIndependentToggleCardsAndValidation() {
        var latestExternalCfg: LinkSourceConfig? = null
        var latestCustomCfg: LinkSourceConfig? = null

        composeRule.setContent {
            RahmaRiadTheme {
                val state = androidx.compose.runtime.remember { mutableStateOf(AppSettings()) }
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    LinkSourcesSettingsSection(
                        settings = state.value,
                        accentHex = YouTubeRed,
                        customTheme = LocalCustomTheme.current,
                        onSetAllEnabled = {},
                        onSetSourceEnabled = { _, _ -> },
                        onUpdateSourceConfig = { _, _ -> },
                        onUpdateCustomSourceConfig = { cfg ->
                            latestCustomCfg = cfg
                            val updatedMap = state.value.linkSources.toMutableMap().apply {
                                put(LinkSourceType.OTHER, cfg)
                            }
                            state.value = state.value.copy(linkSources = updatedMap)
                        },
                        onUpdateExternalLinksConfig = { cfg ->
                            latestExternalCfg = cfg
                            state.value = state.value.copy(externalLinksConfig = cfg)
                        },
                        onAddCustomDomain = {},
                        onRemoveCustomDomain = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Under External Links button: dedicated "روابط خارجية" source card with switch and expand panel
        composeRule.onNodeWithTag("link_source_card_external").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("link_source_switch_external").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(latestExternalCfg?.enabled ?: true)
        assertNull(latestCustomCfg)

        // Under Custom Link button: dedicated "رابط مخصص" card with independent switch
        composeRule.onNodeWithTag("link_sources_custom_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("custom_link_card").assertIsDisplayed()
        composeRule.onNodeWithTag("link_source_switch_custom").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(latestCustomCfg?.enabled ?: true)

        // Verify LinkValidator treats external generic URLs and custom domains independently
        val onlyExternalEnabled = AppSettings(
            externalLinksConfig = LinkSourceConfig(enabled = true),
            linkSources = defaultLinkSourceConfigs().toMutableMap().apply {
                put(LinkSourceType.OTHER, LinkSourceConfig(enabled = false))
            },
            customLinkDomains = listOf("vimeo.com")
        )
        val genericExtDetection = LinkValidator.detectSource("https://example.org/clip.mp4", onlyExternalEnabled.customLinkDomains)
        val customDomainDetection = LinkValidator.detectSource("https://vimeo.com/12345", onlyExternalEnabled.customLinkDomains)
        assertTrue(LinkValidator.isSourceEnabledInSettings(genericExtDetection, onlyExternalEnabled))
        assertFalse(LinkValidator.isSourceEnabledInSettings(customDomainDetection, onlyExternalEnabled))
    }

    @Test
    fun categoryChips_actAsSearchTags_andLinkSourcesHideQualityCategoryMediaType() {
        // 1. Verify category search tag queries
        assertEquals("أغاني مميزة للفنانة رحمة رياض", SongCategory.FEATURED.searchTagQuery(false))
        assertEquals("حفلات الفنانة رحمة رياض", SongCategory.CONCERTS.searchTagQuery(false))
        assertEquals("أحدث أعمال الفنانة رحمة رياض", SongCategory.LATEST.searchTagQuery(false))
        assertEquals("فيديو كليب الفنانة رحمة رياض", SongCategory.MUSIC_VIDEO.searchTagQuery(false))
        assertEquals("ريلز وشورتس الفنانة رحمة رياض", SongCategory.REELS.searchTagQuery(false))
        assertNull(SongCategory.ALL.searchTagQuery(false))
        assertEquals("حفلات ومهرجانات", SongCategory.CONCERTS.searchTagQuery(true))

        // 2. Verify mergeCategoryTagSearch keeps local category items + remote search hits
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

        // 3. Verify LinkSourcesSettingsSection hides Default Quality, Auto-Save Category, and Media Type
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
                        onUpdateSourceConfig = { _, _ -> },
                        onUpdateCustomSourceConfig = {},
                        onAddCustomDomain = {},
                        onRemoveCustomDomain = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_source_expand_youtube").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("التشغيل التلقائي فور الاختيار", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("السماح بالتحميل من هذا المصدر", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("الجودة الافتراضية لهذا المصدر", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("فئة الحفظ التلقائية", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("نوع الوسائط", useUnmergedTree = true).assertDoesNotExist()
    }
}
