package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.example.data.RahmaCatalog
import com.example.data.remote.OfficialChannelFeedService
import com.example.model.ChannelVideoSortMode
import com.example.model.PreferredQuality
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.SongSortOption
import com.example.ui.components.GridVideoCard
import com.example.ui.components.YouTubePlayer
import com.example.ui.components.rememberProgressiveVisibleCount
import com.example.ui.screens.ChannelScreen
import com.example.ui.screens.FavoritesPopupDialog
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
class LatestRequestedFeaturesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSong(id: String, title: String) = Song(
        id = id,
        title = title,
        arabicTitle = title,
        category = SongCategory.LATEST,
        durationSeconds = 200,
        durationFormatted = "3:20",
        youtubeVideoId = "yt_$id",
        externalUrl = "https://www.youtube.com/watch?v=yt_$id",
        sourcePlatform = "قناة رحمة رياض"
    )

    @Test
    fun favoritesPopupDialog_showsSortWithLayoutMode_andDislikedDialogWithUndo() {
        val fav1 = sampleSong("fav_1", "أغنية مفضلة أولى")
        val fav2 = sampleSong("fav_2", "أغنية مفضلة ثانية")
        val dislikedList = mutableStateListOf(sampleSong("dis_1", "فيديو لم يعجبني"))

        composeRule.setContent {
            RahmaRiadTheme {
                FavoritesPopupDialog(
                    favoriteSongs = listOf(fav1, fav2),
                    dislikedSongs = dislikedList,
                    onSongClick = {},
                    onRemoveFavorite = {},
                    onUndoDislike = { song -> dislikedList.removeAll { it.id == song.id } },
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("favorites_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("favorites_list").assertIsDisplayed()

        // Sort button opens menu containing layout switch (Grid/List) + sort order
        composeRule.onNodeWithTag("favorites_sort_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("favorites_sort_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("favorites_layout_grid").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("favorites_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("favorite_grid_card_fav_1").assertIsDisplayed()

        // Disliked button beside Sort opens Disliked Videos dialog with Undo action
        composeRule.onNodeWithTag("favorites_disliked_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("disliked_videos_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("disliked_item_card_dis_1").assertIsDisplayed()
        composeRule.onNodeWithTag("undo_dislike_dis_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(dislikedList.isEmpty())
        composeRule.onNodeWithTag("disliked_item_card_dis_1").assertDoesNotExist()
    }

    @Test
    fun gridVideoCard_longPressOpensOptionsMenu() {
        val song = sampleSong("grid_1", "فيديو شبكة")
        var favorited = false
        var disliked = false

        composeRule.setContent {
            RahmaRiadTheme {
                GridVideoCard(
                    song = song,
                    isFavorite = false,
                    isDownloaded = false,
                    onSongClick = {},
                    onFavoriteToggle = { favorited = true },
                    onDislike = { disliked = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("grid_video_options_menu_grid_1").assertDoesNotExist()
        composeRule.onNodeWithTag("grid_video_card_grid_1").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("grid_video_options_menu_grid_1").assertIsDisplayed()
        composeRule.onNodeWithTag("grid_option_favorite_grid_1").assertIsDisplayed().performClick()
        assertTrue(favorited)

        composeRule.onNodeWithTag("grid_video_card_grid_1").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("grid_option_dislike_grid_1").assertIsDisplayed().performClick()
        assertTrue(disliked)
    }

    @Test
    fun youtubePlayer_singleTapTogglesOverlayAndAutoHidesAfter3Seconds() {
        val song = sampleSong("player_1", "مشغل تلقائي")
        val isPlayingState = androidx.compose.runtime.mutableStateOf(true)

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = song,
                    exoPlayer = null,
                    isPlaying = isPlayingState.value,
                    isResolvingStream = false,
                    isBuffering = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 10,
                    durationSeconds = 200,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
                    onToggleFullscreen = {},
                    onTogglePlayPause = { isPlayingState.value = !isPlayingState.value },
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
        composeRule.onNodeWithTag("player_center_play_pause").assertIsDisplayed()

        // Tapping video box hides overlay controls immediately; tapping again restores them
        composeRule.onNodeWithTag("player_video_box").performTouchInput {
            click(Offset(left + 16f, centerY))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_center_play_pause").assertDoesNotExist()

        composeRule.onNodeWithTag("player_video_box").performTouchInput {
            click(Offset(left + 16f, centerY))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_center_play_pause").assertIsDisplayed()

        // After 3 seconds of inactivity while playing, overlay auto-hides
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(3100)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_center_play_pause").assertDoesNotExist()

        // Tapping restores controls; pausing keeps controls visible past 3 seconds
        composeRule.onNodeWithTag("player_video_box").performTouchInput {
            click(Offset(left + 16f, centerY))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_center_play_pause").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(3200)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_center_play_pause").assertIsDisplayed()
    }

    @Test
    fun rememberProgressiveVisibleCount_revealsItemsOneByOneSequentially() {
        val items = listOf("عنصر 1", "عنصر 2", "عنصر 3", "عنصر 4")
        var observedCount = 0

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RahmaRiadTheme {
                val visibleCount = rememberProgressiveVisibleCount(
                    totalCount = items.size,
                    resetKey = "seq_test",
                    stepDelayMs = 50L
                )
                observedCount = visibleCount
                Column {
                    items.take(visibleCount).forEachIndexed { idx, label ->
                        Text(
                            text = label,
                            modifier = Modifier.testTag("seq_item_$idx")
                        )
                    }
                }
            }
        }

        // Initial composition shows only 1 item, not the whole batch
        composeRule.mainClock.advanceTimeBy(10L)
        assertEquals(1, observedCount)
        composeRule.onNodeWithTag("seq_item_0").assertIsDisplayed()
        composeRule.onNodeWithTag("seq_item_1").assertDoesNotExist()

        // Advances sequentially 1 -> 2 -> 3 -> 4
        composeRule.mainClock.advanceTimeBy(50L)
        assertEquals(2, observedCount)
        composeRule.onNodeWithTag("seq_item_1").assertIsDisplayed()
        composeRule.onNodeWithTag("seq_item_2").assertDoesNotExist()

        composeRule.mainClock.advanceTimeBy(50L)
        assertEquals(3, observedCount)
        composeRule.onNodeWithTag("seq_item_2").assertIsDisplayed()
        composeRule.onNodeWithTag("seq_item_3").assertDoesNotExist()

        composeRule.mainClock.advanceTimeBy(50L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals(4, observedCount)
        composeRule.onNodeWithText("عنصر 4").assertIsDisplayed()
    }

    @Test
    fun channelHeaderParsing_extractsRealVideoCountsAndContinuationSkipsSortChips() {
        val headerJson = JSONObject(
            """
            {
              "metadata": {
                "channelMetadataRenderer": {
                  "title": "قناة رحمة رياض",
                  "description": "القناة الرسمية للفنانة رحمة رياض"
                }
              },
              "header": {
                "pageHeaderRenderer": {
                  "content": {
                    "pageHeaderViewModel": {
                      "metadata": {
                        "contentMetadataViewModel": {
                          "metadataRows": [
                            { "metadataParts": [ { "text": { "content": "@RahmaRiad" } } ] },
                            {
                              "metadataParts": [
                                { "text": { "content": "3.2M subscribers" } },
                                { "text": { "content": "1.22K videos" } }
                              ]
                            }
                          ]
                        }
                      }
                    }
                  }
                }
              }
            }
            """.trimIndent()
        )

        val headerInfo = OfficialChannelFeedService.parseChannelHeaderInfo(headerJson, "UCtest123")
        assertEquals(1220, headerInfo.totalVideosCount)
        assertTrue(headerInfo.videosCountText.contains("1.22"))
        assertTrue(headerInfo.videosCountText.contains("ألف"))
        assertEquals(155, OfficialChannelFeedService.parseCompactChannelCountInt("155 فيديو"))

        val tabWithChipsAndPaging = JSONObject(
            """
            {
              "richGridRenderer": {
                "header": {
                  "feedFilterChipBarRenderer": {
                    "contents": [
                      {
                        "chipCloudChipRenderer": {
                          "text": { "simpleText": "الأقدم" },
                          "navigationEndpoint": {
                            "continuationCommand": { "token": "CHIP_SORT_TOKEN_SHOULD_SKIP" }
                          }
                        }
                      }
                    ]
                  }
                },
                "contents": [
                  {
                    "continuationItemRenderer": {
                      "continuationEndpoint": {
                        "continuationCommand": { "token": "REAL_BOTTOM_PAGE_TOKEN" }
                      }
                    }
                  }
                ]
              }
            }
            """.trimIndent()
        )
        assertEquals(
            "REAL_BOTTOM_PAGE_TOKEN",
            OfficialChannelFeedService.extractContinuationToken(tabWithChipsAndPaging)
        )
    }

    @Test
    fun sortChannelVideos_oldestFirstPlacesFirstPublishedVideoAtIndexZeroAndKeepsUnknownDatesLast() {
        val newest = sampleSong("v_new", "فيديو حديث").copy(publishDate = "قبل يومين")
        val middle = sampleSong("v_mid", "فيديو متوسط").copy(publishDate = "قبل 6 أشهر")
        val firstPublished = sampleSong("v_first", "أول فيديو بالقناة").copy(publishDate = "قبل 7 سنوات")
        val unknownDate = sampleSong("v_unknown", "فيديو بدون تاريخ").copy(publishDate = "")

        val oldestSorted = RahmaCatalog.sortChannelVideos(
            listOf(newest, unknownDate, middle, firstPublished),
            ChannelVideoSortMode.OLDEST
        )
        assertEquals("v_first", oldestSorted[0].id)
        assertEquals("v_mid", oldestSorted[1].id)
        assertEquals("v_new", oldestSorted[2].id)
        assertEquals("v_unknown", oldestSorted[3].id)

        val newestSorted = RahmaCatalog.sortChannelVideos(
            listOf(firstPublished, unknownDate, middle, newest),
            ChannelVideoSortMode.NEWEST
        )
        assertEquals("v_new", newestSorted[0].id)
        assertEquals("v_unknown", newestSorted[3].id)

        // When server-side oldest-first returns ties (e.g. two videos both "قبل 7 سنوات"), preserve server index 0
        val tiedFirst = sampleSong("tie_0", "الأول تماماً").copy(publishDate = "قبل 7 سنوات")
        val tiedSecond = sampleSong("tie_1", "الثاني").copy(publishDate = "قبل 7 سنوات")
        val preserved = RahmaCatalog.sortChannelVideos(
            listOf(tiedFirst, tiedSecond),
            ChannelVideoSortMode.OLDEST,
            preserveOrderOnTie = true
        )
        assertEquals("tie_0", preserved[0].id)
        assertTrue(SongSortOption.entries.contains(SongSortOption.OLDEST))
        assertEquals("الأقدم", SongSortOption.OLDEST.displayName)
    }

    @Test
    fun channelScreen_showsRealVideosCountBesideDescriptionAndTotalCountsUnderTabs() {
        val videos = listOf(sampleSong("ch_v1", "فيديو قناة 1"))
        composeRule.setContent {
            RahmaRiadTheme {
                ChannelScreen(
                    channelState = ChannelUiState(
                        channelId = "UC_real_counts",
                        channelTitle = "قناة رحمة رياض",
                        channelHandle = "@RahmaRiad",
                        description = "القناة الرسمية لأعمال رحمة رياض",
                        subscriberCountText = "3.2 مليون مشترك",
                        videosCountText = "1.22 ألف فيديو",
                        totalVideosCount = 1220,
                        totalReelsCount = 155,
                        videos = videos,
                        reels = emptyList(),
                        playlists = emptyList()
                    ),
                    isSubscribed = false,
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
        composeRule.onNodeWithTag("channel_header_videos_count", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("channel_tab_videos_count", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("channel_tab_reels_count", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("(1.22 ألف)", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("(155)", useUnmergedTree = true).assertIsDisplayed()
    }
}
