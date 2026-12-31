package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.remote.OfficialChannelFeedService
import com.example.model.ChannelPlaylist
import com.example.model.ChannelVideoLayoutMode
import com.example.model.ChannelVideoSortMode
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.VideoCard
import com.example.ui.components.YouTubePlayer
import com.example.ui.screens.ChannelScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.viewmodel.ChannelUiState
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PublisherChannelAndPlaylistsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun parseChannelHeaderAndPlaylists_supportsModernLockupAndGridPlaylistRenderers() {
        val channelBrowseJson = """
            {
              "metadata": {
                "channelMetadataRenderer": {
                  "title": "Rahma Riad | رحمة رياض",
                  "description": "القناة الرسمية للفنانة رحمة رياض",
                  "vanityChannelUrl": "https://www.youtube.com/@RahmaRiad",
                  "avatar": { "thumbnails": [{ "url": "https://yt3.ggpht.com/rahma_avatar.jpg" }] }
                }
              },
              "header": {
                "pageHeaderRenderer": {
                  "content": {
                    "pageHeaderViewModel": {
                      "metadata": {
                        "contentMetadataViewModel": {
                          "metadataRows": [
                            { "metadataParts": [{ "text": { "content": "@RahmaRiad" } }] },
                            { "metadataParts": [{ "text": { "content": "4.5 مليون مشترك" } }] }
                          ]
                        }
                      },
                      "banner": {
                        "imageBannerViewModel": {
                          "image": { "sources": [{ "url": "https://yt3.ggpht.com/rahma_banner.jpg" }] }
                        }
                      }
                    }
                  }
                }
              },
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "title": "قوائم التشغيل",
                        "endpoint": {
                          "commandMetadata": { "webCommandMetadata": { "url": "/@RahmaRiad/playlists" } },
                          "browseEndpoint": { "params": "EglwbGF5bGlzdHPyBgQKAkIA" }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val header = OfficialChannelFeedService.parseChannelHeaderInfo(
            root = JSONObject(channelBrowseJson),
            channelId = "UC1234567890ABCDEFGH",
            defaultHandle = ""
        )
        assertEquals("Rahma Riad | رحمة رياض", header.title)
        assertEquals("@RahmaRiad", header.handle)
        assertEquals("4.5 مليون مشترك", header.subscriberCountText)
        assertEquals("https://yt3.ggpht.com/rahma_avatar.jpg", header.avatarUrl)
        assertEquals("https://yt3.ggpht.com/rahma_banner.jpg", header.bannerUrl)
        assertEquals("EglwbGF5bGlzdHPyBgQKAkIA", header.playlistsTabParams)

        val playlistsJson = """
            {
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "content": {
                          "sectionListRenderer": {
                            "contents": [
                              {
                                "itemSectionRenderer": {
                                  "contents": [
                                    {
                                      "gridRenderer": {
                                        "items": [
                                          {
                                            "lockupViewModel": {
                                              "contentType": "LOCKUP_CONTENT_TYPE_PLAYLIST",
                                              "contentId": "PLRahmaOfficial2025",
                                              "metadata": {
                                                "lockupMetadataViewModel": {
                                                  "title": { "content": "ألبوم 2025 الكامل" }
                                                }
                                              },
                                              "contentImage": {
                                                "collectionThumbnailViewModel": {
                                                  "primaryThumbnail": {
                                                    "thumbnailViewModel": {
                                                      "image": { "sources": [{ "url": "https://i.ytimg.com/vi/vid_1/hqdefault.jpg" }] },
                                                      "overlays": [
                                                        {
                                                          "thumbnailOverlayBadgeViewModel": {
                                                            "thumbnailBadges": [
                                                              { "thumbnailBadgeViewModel": { "text": "14 فيديو" } }
                                                            ]
                                                          }
                                                        }
                                                      ]
                                                    }
                                                  }
                                                }
                                              },
                                              "rendererContext": {
                                                "commandContext": {
                                                  "onTap": {
                                                    "innertubeCommand": {
                                                      "watchEndpoint": { "videoId": "vid_1", "playlistId": "PLRahmaOfficial2025" }
                                                    }
                                                  }
                                                }
                                              }
                                            }
                                          },
                                          {
                                            "gridPlaylistRenderer": {
                                              "playlistId": "PLConcertsLive",
                                              "title": { "runs": [{ "text": "حفلات ومهرجانات" }] },
                                              "videoCountText": { "runs": [{ "text": "8 فيديوهات" }] },
                                              "thumbnail": { "thumbnails": [{ "url": "https://i.ytimg.com/vi/vid_2/hqdefault.jpg" }] }
                                            }
                                          }
                                        ]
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
                  ]
                }
              }
            }
        """.trimIndent()

        val (playlists, _) = OfficialChannelFeedService.parseChannelPlaylistsFromInnerTube(
            jsonText = playlistsJson,
            channelId = "UC1234567890ABCDEFGH",
            defaultChannelTitle = "رحمة رياض",
            defaultChannelHandle = "@RahmaRiad"
        )
        assertEquals(2, playlists.size)
        assertEquals("PLRahmaOfficial2025", playlists[0].id)
        assertEquals("ألبوم 2025 الكامل", playlists[0].title)
        assertEquals("14 فيديو", playlists[0].videoCountText)
        assertEquals(14, playlists[0].videoCount)
        assertEquals("vid_1", playlists[0].firstVideoId)
        assertEquals("PLConcertsLive", playlists[1].id)
        assertEquals("حفلات ومهرجانات", playlists[1].title)
    }

    @Test
    fun parsePlaylistVideosFromInnerTube_extractsTracksAndContinuation() {
        val playlistItemsJson = """
            {
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [
                    {
                      "tabRenderer": {
                        "content": {
                          "sectionListRenderer": {
                            "contents": [
                              {
                                "itemSectionRenderer": {
                                  "contents": [
                                    {
                                      "playlistVideoListRenderer": {
                                        "contents": [
                                          {
                                            "playlistVideoRenderer": {
                                              "videoId": "abc123xyz01",
                                              "title": { "runs": [{ "text": "أغنية الأولى" }] },
                                              "shortBylineText": {
                                                "runs": [{
                                                  "text": "قناة الناشر",
                                                  "navigationEndpoint": {
                                                    "browseEndpoint": {
                                                      "browseId": "UC1234567890ABCDEFGH",
                                                      "canonicalBaseUrl": "/@PublisherHandle"
                                                    }
                                                  }
                                                }]
                                              },
                                              "lengthText": { "simpleText": "4:12" },
                                              "thumbnail": { "thumbnails": [{ "url": "https://i.ytimg.com/vi/abc123xyz01/hqdefault.jpg" }] },
                                              "videoInfo": { "simpleText": "1.2 مليون مشاهدة" }
                                            }
                                          },
                                          {
                                            "continuationItemRenderer": {
                                              "continuationEndpoint": {
                                                "continuationCommand": { "token": "PL_NEXT_PAGE_TOKEN" }
                                              }
                                            }
                                          }
                                        ]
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
                  ]
                }
              }
            }
        """.trimIndent()

        val (songs, contToken) = OfficialChannelFeedService.parsePlaylistVideosFromInnerTube(
            jsonText = playlistItemsJson,
            fallbackChannelName = "قناة الناشر",
            fallbackChannelHandle = "@PublisherHandle",
            fallbackChannelId = "UC1234567890ABCDEFGH"
        )
        assertEquals(1, songs.size)
        assertEquals("ch_abc123xyz01", songs[0].id)
        assertEquals("أغنية الأولى", songs[0].arabicTitle)
        assertEquals("4:12", songs[0].durationFormatted)
        assertEquals("@PublisherHandle", songs[0].channelHandle)
        assertEquals("PL_NEXT_PAGE_TOKEN", contToken)
    }

    @Test
    fun channelScreen_displaysVideosAndPlaylists_opensPlaylistAndSavesToMyPlaylists() {
        val sampleVideo = Song(
            id = "ch_v1",
            title = "فيديو الناشر الأول",
            arabicTitle = "فيديو الناشر الأول",
            category = SongCategory.LATEST,
            durationFormatted = "3:45",
            youtubeVideoId = "v1",
            sourcePlatform = "قناة الإبداع",
            channelHandle = "@ibdaa",
            channelId = "UCIBDAA0000000000001"
        )
        val samplePlaylist = ChannelPlaylist(
            id = "PL_IBDAA_1",
            title = "سلسلة دروس البرمجة",
            videoCountText = "5 فيديوهات",
            videoCount = 5,
            channelId = "UCIBDAA0000000000001",
            channelTitle = "قناة الإبداع",
            channelHandle = "@ibdaa",
            firstVideoId = "v1"
        )

        var selectedTab by androidx.compose.runtime.mutableStateOf(0)
        var openedPlaylist by androidx.compose.runtime.mutableStateOf<ChannelPlaylist?>(null)
        var savedTriggeredId = ""
        var savedIds by androidx.compose.runtime.mutableStateOf(setOf<String>())

        composeRule.setContent {
            RahmaRiadTheme {
                val state = ChannelUiState(
                    channelId = "UCIBDAA0000000000001",
                    channelHandle = "@ibdaa",
                    channelTitle = "قناة الإبداع",
                    subscriberCountText = "500 ألف مشترك",
                    selectedChannelTab = selectedTab,
                    videos = listOf(sampleVideo),
                    playlists = listOf(samplePlaylist),
                    selectedPlaylist = openedPlaylist,
                    selectedPlaylistVideos = if (openedPlaylist != null) listOf(sampleVideo) else emptyList()
                )
                ChannelScreen(
                    channelState = state,
                    savedPlaylistIds = savedIds,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    onSelectTab = { selectedTab = it },
                    onToggleSubscribe = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    onOpenPlaylist = { openedPlaylist = it },
                    onClosePlaylistDetail = { openedPlaylist = null },
                    onPlayPlaylist = {},
                    onSavePlaylistToMyPlaylists = { pl ->
                        savedTriggeredId = pl.id
                        savedIds = setOf("yt_pl_${pl.id}")
                    },
                    onBack = {}
                )
            }
        }

        // Videos tab shows channel video
        composeRule.onNodeWithTag("channel_tab_videos").assertIsDisplayed()
        composeRule.onNodeWithText("فيديو الناشر الأول").assertIsDisplayed()

        // Switch to Playlists tab (index 2 after isolating Reels into index 1)
        composeRule.onNodeWithTag("channel_tab_playlists").performClick()
        composeRule.runOnIdle { assertEquals(2, selectedTab) }
        composeRule.onNodeWithTag("channel_playlist_card_PL_IBDAA_1").assertIsDisplayed()
        composeRule.onNodeWithText("سلسلة دروس البرمجة").assertIsDisplayed()

        // Save playlist into personal playlists
        composeRule.onNodeWithTag("channel_save_playlist_button_PL_IBDAA_1").performClick()
        composeRule.runOnIdle { assertEquals("PL_IBDAA_1", savedTriggeredId) }
        composeRule.onNodeWithTag("channel_save_playlist_button_PL_IBDAA_1")
            .assertTextContains("محفوظة", substring = true)

        // Open playlist detail to inspect videos inside the playlist
        composeRule.onNodeWithTag("channel_playlist_card_PL_IBDAA_1").performClick()
        composeRule.runOnIdle { assertEquals("PL_IBDAA_1", openedPlaylist?.id) }
        composeRule.onNodeWithTag("channel_playlist_detail").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_playlist_play_all_button").assertIsDisplayed()
        composeRule.onNodeWithText("فيديو الناشر الأول").assertIsDisplayed()
    }

    @Test
    fun videoCard_publisherTapTriggersOpenChannel() {
        val song = Song(
            id = "ch_vid77",
            title = "عمل تجريبي",
            arabicTitle = "عمل تجريبي",
            category = SongCategory.LATEST,
            durationFormatted = "4:00",
            youtubeVideoId = "vid77",
            sourcePlatform = "استوديو النور",
            channelHandle = "@alnoor",
            channelId = "UCALNOOR000000000001"
        )
        var openedFromCard = false

        composeRule.setContent {
            RahmaRiadTheme {
                VideoCard(
                    song = song,
                    isFavorite = false,
                    isDownloaded = false,
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    onOpenChannel = { chTarget, chTitle, vid ->
                        if (chTarget == "UCALNOOR000000000001" && chTitle == "استوديو النور" && vid == "vid77") {
                            openedFromCard = true
                        }
                    }
                )
            }
        }

        composeRule.onNodeWithTag("video_publisher_ch_vid77").performClick()
        assertTrue(openedFromCard)
    }

    @Test
    fun youTubePlayer_publisherCardTapTriggersOpenChannel() {
        val song = Song(
            id = "ch_vid77",
            title = "عمل تجريبي",
            arabicTitle = "عمل تجريبي",
            category = SongCategory.LATEST,
            durationFormatted = "4:00",
            youtubeVideoId = "vid77",
            sourcePlatform = "استوديو النور",
            channelHandle = "@alnoor",
            channelId = "UCALNOOR000000000001"
        )
        var openedFromPlayer = false

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = song,
                    exoPlayer = null,
                    isPlaying = false,
                    isBuffering = false,
                    isResolvingStream = false,
                    playbackError = null,
                    isFullscreen = false,
                    activeQuality = com.example.model.PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 0,
                    durationSeconds = 240,
                    playbackSpeed = 1f,
                    voiceEffect = com.example.model.AudioVoiceEffect.NORMAL,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    playlists = emptyList(),
                    upNextSongs = listOf(song),
                    onClose = {},
                    onToggleFullscreen = {},
                    onRetryPlayback = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onPlayNext = {},
                    onPlayPrevious = {},
                    onToggleVideoAudio = {},
                    onCycleSpeed = {},
                    onToggleLoop = {},
                    onToggleLyrics = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    onSelectUpNextSong = {},
                    onOpenChannelWithVideo = { target, title, vid ->
                        if (target == "UCALNOOR000000000001" && title == "استوديو النور" && vid == "vid77") {
                            openedFromPlayer = true
                        }
                    }
                )
            }
        }

        composeRule.onNodeWithTag("player_content_list")
            .performScrollToNode(hasTestTag("player_publisher_card_button"))
        composeRule.onNodeWithTag("player_publisher_card_button").performClick()
        assertTrue(openedFromPlayer)
    }

    @Test
    fun playlistsScreen_displaysAndExpandsSavedChannelPlaylist() {
        val song = Song(
            id = "ch_vid77",
            title = "عمل تجريبي",
            arabicTitle = "عمل تجريبي",
            category = SongCategory.LATEST,
            durationFormatted = "4:00",
            youtubeVideoId = "vid77",
            sourcePlatform = "استوديو النور",
            channelHandle = "@alnoor",
            channelId = "UCALNOOR000000000001"
        )
        val savedPl = PlaylistEntity(
            id = "yt_pl_PL_IBDAA_1",
            name = "سلسلة دروس البرمجة",
            description = "من قناة: استوديو النور"
        )
        val savedItem = PlaylistItemEntity(
            playlistId = "yt_pl_PL_IBDAA_1",
            songId = "ch_vid77"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                PlaylistsScreen(
                    playlists = listOf(savedPl),
                    playlistItems = listOf(savedItem),
                    allSongs = listOf(song),
                    onCreatePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onRemoveSongFromPlaylist = { _, _ -> },
                    onPlayPlaylist = {},
                    onPlaySong = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("playlist_card_yt_pl_PL_IBDAA_1").assertIsDisplayed()
        composeRule.onNodeWithText("سلسلة دروس البرمجة").performClick()
        composeRule.onNodeWithText("عمل تجريبي").assertIsDisplayed()
    }

    @Test
    fun channelScreen_isolatesReelsGrid_andSupportsSortAndLayoutMenu() {
        val video1 = Song(
            id = "ch_vid_a",
            title = "فيديو حديث",
            arabicTitle = "فيديو حديث",
            category = SongCategory.LATEST,
            durationFormatted = "8:10",
            viewsCount = "50 ألف مشاهدة",
            youtubeVideoId = "vid_a",
            sourcePlatform = "قناة الإبداع",
            isShort = false
        )
        val video2 = Song(
            id = "ch_vid_b",
            title = "فيديو رائج جداً",
            arabicTitle = "فيديو رائج جداً",
            category = SongCategory.LATEST,
            durationFormatted = "12:00",
            viewsCount = "2.1 مليون مشاهدة",
            youtubeVideoId = "vid_b",
            sourcePlatform = "قناة الإبداع",
            isShort = false
        )
        val reel1 = Song(
            id = "ch_reel_1",
            title = "ريلز قصير حصري",
            arabicTitle = "ريلز قصير حصري",
            category = SongCategory.REELS,
            durationFormatted = "شورتس",
            viewsCount = "300 ألف مشاهدة",
            youtubeVideoId = "reel_1",
            sourcePlatform = "قناة الإبداع",
            isShort = true
        )

        var selectedTab by androidx.compose.runtime.mutableStateOf(0)
        var sortMode by androidx.compose.runtime.mutableStateOf(ChannelVideoSortMode.NEWEST)
        var layoutMode by androidx.compose.runtime.mutableStateOf(ChannelVideoLayoutMode.LIST)
        var openedShortId = ""

        composeRule.setContent {
            RahmaRiadTheme {
                ChannelScreen(
                    channelState = ChannelUiState(
                        channelId = "UCIBDAA0000000000001",
                        channelTitle = "قناة الإبداع",
                        selectedChannelTab = selectedTab,
                        videos = listOf(video1, video2),
                        reels = listOf(reel1),
                        videoSortMode = sortMode,
                        videoLayoutMode = layoutMode
                    ),
                    savedPlaylistIds = emptySet(),
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    onSelectTab = { selectedTab = it },
                    onToggleSubscribe = {},
                    onSongClick = {},
                    onOpenShort = { openedShortId = it.id },
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    onChangeVideoSortMode = { sortMode = it },
                    onChangeVideoLayoutMode = { layoutMode = it },
                    onOpenPlaylist = {},
                    onClosePlaylistDetail = {},
                    onPlayPlaylist = {},
                    onSavePlaylistToMyPlaylists = {},
                    onBack = {}
                )
            }
        }

        // Videos tab must not mix Reels
        composeRule.onNodeWithText("فيديو حديث").assertIsDisplayed()
        composeRule.onNodeWithText("ريلز قصير حصري").assertDoesNotExist()

        // Open compact Sort & View menu inside Videos tab
        composeRule.onNodeWithTag("channel_videos_sort_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("channel_sort_newest").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_sort_oldest").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_sort_popular").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(ChannelVideoSortMode.POPULAR, sortMode) }

        // Re-open menu and switch Videos layout to GRID
        composeRule.onNodeWithTag("channel_videos_sort_button").performClick()
        composeRule.onNodeWithTag("channel_layout_list").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_layout_grid").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(ChannelVideoLayoutMode.GRID, layoutMode) }
        composeRule.onNodeWithTag("grid_video_card_ch_vid_a").assertIsDisplayed()

        // Switch to Reels tab and verify Reels render in isolated grid
        composeRule.onNodeWithTag("channel_tab_reels").performClick()
        composeRule.runOnIdle { assertEquals(1, selectedTab) }
        composeRule.onNodeWithTag("channel_reels_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_reel_card_ch_reel_1").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals("ch_reel_1", openedShortId) }
    }

    @Test
    fun parsePlaylistVideosFromInnerTube_supportsModernLockupAndPanelRenderers() {
        val json = """
            {
              "contents": {
                "twoColumnWatchNextResults": {
                  "playlist": {
                    "playlist": {
                      "contents": [
                        {
                          "playlistPanelVideoRenderer": {
                            "videoId": "panel_v1",
                            "title": { "runs": [{ "text": "مقطع من قائمة التشغيل" }] },
                            "shortBylineText": { "runs": [{ "text": "الناشر الرسمي" }] },
                            "lengthText": { "simpleText": "5:20" },
                            "thumbnail": { "thumbnails": [{ "url": "https://i.ytimg.com/vi/panel_v1/hqdefault.jpg" }] }
                          }
                        },
                        {
                          "lockupViewModel": {
                            "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
                            "contentId": "lockup_v2",
                            "metadata": {
                              "lockupMetadataViewModel": {
                                "title": { "content": "فيديو حديث بنظام لوك أب" }
                              }
                            }
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val (songs, _) = OfficialChannelFeedService.parsePlaylistVideosFromInnerTube(
            jsonText = json,
            fallbackChannelName = "الناشر الرسمي",
            fallbackChannelHandle = "@publisher",
            fallbackChannelId = "UC_PUB_1"
        )
        assertEquals(2, songs.size)
        assertTrue(songs.any { it.youtubeVideoId == "panel_v1" && it.arabicTitle == "مقطع من قائمة التشغيل" })
        assertTrue(songs.any { it.youtubeVideoId == "lockup_v2" && it.arabicTitle == "فيديو حديث بنظام لوك أب" })
    }
}
