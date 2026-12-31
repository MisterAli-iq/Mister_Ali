package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.remote.YouTubeSocialAndAccountService
import com.example.model.AppSettings
import com.example.model.PreferredQuality
import com.example.model.RahmaReel
import com.example.model.ReelComment
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.YouTubeChannelSummary
import com.example.ui.components.YouTubePlayer
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.viewmodel.AuthUserUi
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YouTubeSocialAndAccountTest {

    @get:Rule
    val composeRule = createComposeRule()

    // region Pure JSON Parser Unit Tests

    @Test
    fun parseInnerTubeNextDetails_extractsLikesViewsChannelAndCommentsToken() {
        val sampleJson = """
            {
              "contents": {
                "twoColumnWatchNextResults": {
                  "results": {
                    "results": {
                      "contents": [
                        {
                          "videoPrimaryInfoRenderer": {
                            "viewCount": {
                              "videoViewCountRenderer": {
                                "viewCount": { "simpleText": "2,450,000 مشاهدة" }
                              }
                            },
                            "videoActions": {
                              "menuRenderer": {
                                "topLevelButtons": [
                                  {
                                    "segmentedLikeDislikeButtonViewModel": {
                                      "likeButtonViewModel": {
                                        "likeButtonViewModel": {
                                          "toggleButtonViewModel": {
                                            "toggleButtonViewModel": {
                                              "defaultButtonViewModel": {
                                                "buttonViewModel": {
                                                  "title": "125 ألف"
                                                }
                                              }
                                            }
                                          }
                                        }
                                      }
                                    }
                                  }
                                ]
                              }
                            }
                          }
                        },
                        {
                          "videoSecondaryInfoRenderer": {
                            "owner": {
                              "videoOwnerRenderer": {
                                "title": { "runs": [{ "text": "Rahma Riad" }] },
                                "subscriberCountText": { "simpleText": "4.2 مليون مشترك" },
                                "thumbnail": {
                                  "thumbnails": [
                                    { "url": "https://yt3.ggpht.com/avatar_small.jpg" },
                                    { "url": "https://yt3.ggpht.com/avatar_large.jpg" }
                                  ]
                                },
                                "navigationEndpoint": {
                                  "browseEndpoint": {
                                    "browseId": "UC1234567890ABCDEF",
                                    "canonicalBaseUrl": "/@RahmaRiad"
                                  }
                                }
                              }
                            },
                            "attributedDescription": {
                              "content": "الأغنية الرسمية على يوتيوب"
                            }
                          }
                        },
                        {
                          "itemSectionRenderer": {
                            "sectionIdentifier": "comment-item-section",
                            "contents": [
                              {
                                "continuationItemRenderer": {
                                  "continuationEndpoint": {
                                    "continuationCommand": {
                                      "token": "COMMENTS_CONT_TOKEN_XYZ"
                                    }
                                  }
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

        val (details, token) = YouTubeSocialAndAccountService.parseInnerTubeNextDetails(sampleJson, "vid_abc")

        assertEquals("vid_abc", details.videoId)
        assertEquals("125 ألف", details.likesCountText)
        assertEquals("2,450,000 مشاهدة", details.viewsCountText)
        assertEquals("UC1234567890ABCDEF", details.channelId)
        assertEquals("Rahma Riad", details.channelName)
        assertEquals("@RahmaRiad", details.channelHandle)
        assertEquals("4.2 مليون مشترك", details.channelSubscribersText)
        assertEquals("https://yt3.ggpht.com/avatar_large.jpg", details.channelAvatarUrl)
        assertEquals("الأغنية الرسمية على يوتيوب", details.description)
        assertEquals("COMMENTS_CONT_TOKEN_XYZ", token)
    }

    @Test
    fun parseInnerTubeCommentsResponse_supportsModernEntityPayloadAndLegacyRenderer() {
        val modernJson = """
            {
              "frameworkUpdates": {
                "entityBatchUpdate": {
                  "mutations": [
                    {
                      "payload": {
                        "commentEntityPayload": {
                          "properties": {
                            "commentId": "UgxModern1",
                            "content": { "content": "صوت رائع جدا!" },
                            "publishedTime": "منذ يومين"
                          },
                          "author": {
                            "displayName": "أحمد العراقي",
                            "avatarThumbnailUrl": "https://yt3.ggpht.com/u1.jpg"
                          },
                          "toolbar": {
                            "likeCountNotliked": "420"
                          }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val modernComments = YouTubeSocialAndAccountService.parseInnerTubeCommentsResponse(modernJson, "reel_1")
        assertEquals(1, modernComments.size)
        assertEquals("أحمد العراقي", modernComments[0].authorName)
        assertEquals("صوت رائع جدا!", modernComments[0].text)
        assertEquals("420", modernComments[0].likesCountText)
        assertEquals("https://yt3.ggpht.com/u1.jpg", modernComments[0].authorAvatarUrl)
        assertTrue(modernComments[0].isFromYouTube)

        val legacyJson = """
            {
              "onResponseReceivedEndpoints": [
                {
                  "reloadContinuationItemsCommand": {
                    "continuationItems": [
                      {
                        "commentThreadRenderer": {
                          "comment": {
                            "commentRenderer": {
                              "commentId": "UgxLegacy1",
                              "authorText": { "simpleText": "سارة" },
                              "contentText": { "runs": [{ "text": "مبدعة كالعادة" }] },
                              "publishedTimeText": { "runs": [{ "text": "منذ ساعة" }] },
                              "voteCount": { "simpleText": "88" },
                              "authorThumbnail": {
                                "thumbnails": [{ "url": "https://yt3.ggpht.com/u2.jpg" }]
                              }
                            }
                          }
                        }
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val legacyComments = YouTubeSocialAndAccountService.parseInnerTubeCommentsResponse(legacyJson, "reel_1")
        assertEquals(1, legacyComments.size)
        assertEquals("سارة", legacyComments[0].authorName)
        assertEquals("مبدعة كالعادة", legacyComments[0].text)
        assertEquals("88", legacyComments[0].likesCountText)
        assertEquals("https://yt3.ggpht.com/u2.jpg", legacyComments[0].authorAvatarUrl)
        assertTrue(legacyComments[0].isFromYouTube)
    }

    @Test
    fun parseDataApiEndpoints_parseCommentsStatsChannelSubscriptionsPlaylistsLikedAndHistory() {
        val commentThreadsJson = """
            {
              "items": [
                {
                  "snippet": {
                    "topLevelComment": {
                      "id": "c_thread_1",
                      "snippet": {
                        "textOriginal": "تحياتي من بغداد",
                        "authorDisplayName": "حسين",
                        "authorProfileImageUrl": "https://yt3.ggpht.com/h.jpg",
                        "publishedAt": "2025-10-01T12:00:00Z",
                        "likeCount": 1500
                      }
                    }
                  }
                }
              ]
            }
        """.trimIndent()
        val parsedThreads = YouTubeSocialAndAccountService.parseDataApiCommentThreads(commentThreadsJson, "song_1")
        assertEquals(1, parsedThreads.size)
        assertEquals("حسين", parsedThreads[0].authorName)
        assertEquals("تحياتي من بغداد", parsedThreads[0].text)
        assertTrue(parsedThreads[0].likesCountText.isNotBlank())

        val statsJson = """
            {
              "items": [
                {
                  "id": "vid_99",
                  "statistics": {
                    "viewCount": "1200000",
                    "likeCount": "54000",
                    "commentCount": "3100"
                  }
                }
              ]
            }
        """.trimIndent()
        val statsMap = YouTubeSocialAndAccountService.parseDataApiVideoStats(statsJson)
        assertNotNull(statsMap["vid_99"])
        assertTrue(statsMap["vid_99"]!!.likesCountText.isNotBlank())
        assertTrue(statsMap["vid_99"]!!.viewsCountText.contains("مشاهدة"))

        val myChannelJson = """
            {
              "items": [
                {
                  "id": "UC_MY_CHANNEL_1",
                  "snippet": {
                    "title": "قناة علي الرسمية",
                    "customUrl": "@ali_iq",
                    "thumbnails": { "high": { "url": "https://yt3.ggpht.com/my.jpg" } }
                  },
                  "statistics": {
                    "subscriberCount": "25000",
                    "videoCount": "40",
                    "viewCount": "980000"
                  },
                  "contentDetails": {
                    "relatedPlaylists": { "uploads": "UU_MY_UPLOADS" }
                  }
                }
              ]
            }
        """.trimIndent()
        val channel = YouTubeSocialAndAccountService.parseMyChannelJson(myChannelJson)
        assertNotNull(channel)
        assertEquals("UC_MY_CHANNEL_1", channel!!.channelId)
        assertEquals("قناة علي الرسمية", channel.title)
        assertEquals("@ali_iq", channel.handle)
        assertEquals("UU_MY_UPLOADS", channel.uploadsPlaylistId)
        assertTrue(channel.subscriberCountText.contains("مشترك"))

        val subsJson = """
            {
              "items": [
                {
                  "id": "sub_rec_1",
                  "snippet": {
                    "title": "Rahma Riad",
                    "resourceId": { "channelId": "UC_RAHMA" },
                    "thumbnails": { "medium": { "url": "https://yt3.ggpht.com/r.jpg" } }
                  }
                }
              ]
            }
        """.trimIndent()
        val subs = YouTubeSocialAndAccountService.parseSubscriptionsJson(subsJson)
        assertEquals(1, subs.size)
        assertEquals("UC_RAHMA", subs[0].channelId)
        assertEquals("sub_rec_1", subs[0].subscriptionId)

        val playlistsJson = """
            {
              "items": [
                {
                  "id": "PL_MY_1",
                  "snippet": { "title": "المفضلات الخاصة", "description": "قائمتي" },
                  "contentDetails": { "itemCount": 14 }
                }
              ]
            }
        """.trimIndent()
        val playlists = YouTubeSocialAndAccountService.parsePlaylistsJson(playlistsJson)
        assertEquals(1, playlists.size)
        assertEquals("PL_MY_1", playlists[0].id)
        assertEquals(14, playlists[0].itemCount)

        val likedJson = """
            {
              "items": [
                {
                  "id": "vid_liked_1",
                  "snippet": {
                    "title": "أغنية معجب بها",
                    "channelTitle": "Rahma Riad",
                    "channelId": "UC_RAHMA",
                    "publishedAt": "2025-05-10T10:00:00Z"
                  },
                  "statistics": { "viewCount": "500000", "likeCount": "18000" }
                }
              ]
            }
        """.trimIndent()
        val likedSongs = YouTubeSocialAndAccountService.parseLikedVideosJson(likedJson)
        assertEquals(1, likedSongs.size)
        assertEquals("vid_liked_1", likedSongs[0].youtubeVideoId)
        assertEquals("أغنية معجب بها", likedSongs[0].title)

        val activitiesJson = """
            {
              "items": [
                {
                  "snippet": {
                    "title": "فيديو من سجل النشاط",
                    "channelTitle": "Basim Karbalai",
                    "channelId": "UC_BK",
                    "publishedAt": "2025-06-01T08:00:00Z"
                  },
                  "contentDetails": {
                    "like": { "resourceId": { "videoId": "vid_hist_1" } }
                  }
                }
              ]
            }
        """.trimIndent()
        val historySongs = YouTubeSocialAndAccountService.parseActivityHistoryJson(activitiesJson)
        assertEquals(1, historySongs.size)
        assertEquals("vid_hist_1", historySongs[0].youtubeVideoId)
    }

    // endregion

    // region Robolectric Compose UI Tests

    @Test
    fun youTubePlayer_rendersRealLikesBrokenHeartSubscribersSubscribeAndComments() {
        var subscribeClicked = false
        var favoriteClicked = false
        var dislikeClicked = false

        val song = Song(
            id = "song_social_1",
            title = "Rahma Riad - Live",
            arabicTitle = "رحمة رياض - عمل حصري",
            category = SongCategory.LATEST,
            durationSeconds = 200,
            durationFormatted = "3:20",
            viewsCount = "3.4 مليون مشاهدة",
            likesCount = "142 ألف",
            youtubeVideoId = "yt_vid_1",
            sourcePlatform = "Rahma Riad Official",
            channelHandle = "@RahmaRiad",
            channelId = "UC_RAHMA_OFFICIAL",
            channelSubscribersCount = "4.5 مليون مشترك",
            description = "وصف حقيقي من يوتيوب"
        )
        val comments = listOf(
            ReelComment(
                id = "yt_c1",
                reelId = "song_social_1",
                authorName = "زهراء",
                text = "تعليق يوتيوب حقيقي",
                timeAgo = "منذ ساعتين",
                likesCountText = "315",
                isFromYouTube = true
            )
        )

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = song,
                    exoPlayer = null,
                    isPlaying = true,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 10,
                    durationSeconds = 200,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    isDisliked = true,
                    isChannelSubscribed = false,
                    commentsFlow = flowOf(comments),
                    onClose = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onPlayNext = {},
                    onPlayPrevious = {},
                    onToggleVideoAudio = {},
                    onCycleSpeed = {},
                    onToggleLoop = {},
                    onToggleLyrics = {},
                    onFavoriteToggle = { favoriteClicked = true },
                    onDislike = { dislikeClicked = true },
                    onToggleSubscribe = { subscribeClicked = true },
                    onDownloadClick = {},
                    onSelectUpNextSong = {}
                )
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("player_content_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("player_actions_row"))
        composeRule.waitForIdle()

        // Heart like button shows real likesCount and broken heart dislike button works
        composeRule.onNodeWithTag("player_favorite_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("142 ألف")
            .performClick()
        assertTrue(favoriteClicked)

        composeRule.onNodeWithTag("player_dislike_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(dislikeClicked)

        // Channel subscribe pill in Watch header shows live subscribe action without tabs
        composeRule.onNodeWithTag("player_content_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("player_subscribe_button"))
        composeRule.onNodeWithTag("player_subscribe_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("اشتراك")
            .performClick()
        assertTrue(subscribeClicked)

        // Comments preview card expands and displays real YouTube comments and comment likes
        composeRule.onNodeWithTag("player_content_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("player_comments_card"))
        composeRule.onNodeWithTag("player_comments_card")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تعليق يوتيوب حقيقي").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("315", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun shortsScreen_rendersRealLikesBrokenHeartAndYouTubeCommentsSheet() {
        var likedReel = false
        var dislikedReel = false
        val reel = RahmaReel(
            id = "reel_social_1",
            title = "شورتس مباشر",
            platformLabel = "يوتيوب",
            viewsCount = "900 ألف مشاهدة",
            likesCountText = "89 ألف",
            dateText = "2025",
            youtubeVideoId = "yt_short_1",
            channelHandle = "@RahmaRiad",
            channelId = "UC_RAHMA"
        )
        val comments = listOf(
            ReelComment(
                id = "yt_rc1",
                reelId = "reel_social_1",
                authorName = "كرار",
                text = "شورتس مذهل",
                timeAgo = "الآن",
                likesCountText = "64",
                isFromYouTube = true
            )
        )

        composeRule.setContent {
            RahmaRiadTheme {
                ShortsScreen(
                    reels = listOf(reel),
                    targetReelId = "reel_social_1",
                    observeComments = { flowOf(comments) },
                    onFavoriteReelToggle = { likedReel = true },
                    onDislikeReel = { dislikedReel = true },
                    dislikedReelIds = setOf("reel_social_1")
                )
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reel_favorite_button_reel_social_1")
            .assertIsDisplayed()
            .assertTextContains("89 ألف")
            .performClick()
        assertTrue(likedReel)

        composeRule.onNodeWithTag("reel_dislike_button_reel_social_1")
            .assertIsDisplayed()
            .performClick()
        assertTrue(dislikedReel)

        composeRule.onNodeWithTag("reel_comments_button_reel_social_1")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("شورتس مذهل").assertIsDisplayed()
        composeRule.onNodeWithText("64", substring = true).assertIsDisplayed()
    }

    @Test
    fun settingsAndLibraryCards_displayYouTubeChannelAndSubscriptions_andTriggerOpenChannel() {
        var openedChannelId = ""
        var openedChannelTitle = ""

        val authUser = AuthUserUi(
            uid = "u_1",
            displayName = "Ali",
            email = "ali@example.com",
            photoUrl = null,
            youtubeChannelId = "UC_MY_99",
            youtubeChannelTitle = "قناتي التقنية",
            youtubeChannelHandle = "@ali_tech",
            youtubeSubscribersCount = "50 ألف مشترك",
            youtubeVideosCount = "32 فيديو",
            youtubeSubscriptions = listOf(
                YouTubeChannelSummary(channelId = "UC_SUB_1", title = "قناة رحمة رياض"),
                YouTubeChannelSummary(channelId = "UC_SUB_2", title = "قناة باسم الكربلائي")
            ),
            youtubePlaylistsCount = 4,
            youtubeAuthorized = true
        )

        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    localFiles = emptyList(),
                    authUser = authUser,
                    onOpenYouTubeChannel = { cid, title ->
                        openedChannelId = cid
                        openedChannelTitle = title
                    },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_account_card").assertIsDisplayed()
        composeRule.onNodeWithText("قناتي التقنية").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_my_channel_button")
            .assertIsDisplayed()
            .performClick()
        assertEquals("UC_MY_99", openedChannelId)
        assertEquals("قناتي التقنية", openedChannelTitle)

        // Verify subscription channel button inside Settings account card
        composeRule.onNodeWithText("قناة رحمة رياض").performClick()
        assertEquals("UC_SUB_1", openedChannelId)
        assertEquals("قناة رحمة رياض", openedChannelTitle)
    }

    @Test
    fun libraryAccountCard_displaysMyChannelAndSubscriptionChips() {
        var openedChannelId = ""
        val authUser = AuthUserUi(
            uid = "u_2",
            displayName = "Hassan",
            email = "hassan@example.com",
            photoUrl = null,
            youtubeChannelId = "UC_HASSAN",
            youtubeChannelTitle = "قناة حسن",
            youtubeChannelHandle = "@hassan_yt",
            youtubeSubscribersCount = "12 ألف مشترك",
            youtubeVideosCount = "10 فيديو",
            youtubeSubscriptions = listOf(
                YouTubeChannelSummary(channelId = "UC_SUB_X", title = "قناة اشتراك تجريبية")
            ),
            youtubeAuthorized = true
        )

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = emptyList(),
                    authUser = authUser,
                    onOpenYouTubeChannel = { cid, _ -> openedChannelId = cid },
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onGoToHome = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_account_card").assertDoesNotExist()
        composeRule.onNodeWithTag("library_account_avatar_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_account_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("قناة حسن").assertIsDisplayed()
        composeRule.onNodeWithTag("library_account_settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("library_account_history_button").assertIsDisplayed()
        composeRule.onNodeWithTag("library_my_channel_chip")
            .assertIsDisplayed()
            .performClick()
        assertEquals("UC_HASSAN", openedChannelId)
    }

    // endregion
}
