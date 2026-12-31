package com.example

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsManager
import com.example.data.remote.PremiereMetadataParser
import com.example.model.AppSettings
import com.example.model.ArtistMode
import com.example.model.PlayerButtonLayoutConfig
import com.example.model.PlayerButtonZone
import com.example.model.PlayerCustomButton
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.PlayerButtonLayoutCustomizerDialog
import com.example.ui.components.PremiereCountdownPlayerOverlay
import com.example.ui.components.VideoCard
import com.example.ui.components.YouTubePlayer
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RahmaRiadTheme
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PremiereAndSettingsReorgTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun premiereParser_extractsUpcomingEventDataFromVideoRenderer() {
        val futureSec = (System.currentTimeMillis() / 1000L) + 7_200L
        val renderer = JSONObject().apply {
            put("videoId", "prem1234567")
            put("upcomingEventData", JSONObject().apply {
                put("startTime", futureSec.toString())
                put("upcomingEventText", JSONObject().put("simpleText", "Premieres in 2 hours"))
            })
        }

        val info = PremiereMetadataParser.extractFromVideoRenderer(renderer)
        assertTrue(info.isUpcomingPremiere)
        assertEquals(futureSec * 1000L, info.scheduledStartTimeMs)
        assertTrue(info.isPending())
    }

    @Test
    fun premiereParser_extractsUpcomingPremiereFromInnerTubePlayerResponse() {
        val futureSec = (System.currentTimeMillis() / 1000L) + 5_400L
        val playerJson = JSONObject().apply {
            put("playabilityStatus", JSONObject().apply {
                put("status", "LIVE_STREAM_OFFLINE")
                put("reason", "Premieres in 90 minutes")
                put("liveStreamability", JSONObject().apply {
                    put("liveStreamabilityRenderer", JSONObject().apply {
                        put("offlineSlate", JSONObject().apply {
                            put("liveStreamOfflineSlateRenderer", JSONObject().apply {
                                put("scheduledStartTime", futureSec.toString())
                                put("mainText", JSONObject().put("simpleText", "عرض أول"))
                            })
                        })
                    })
                })
            })
            put("videoDetails", JSONObject().apply {
                put("videoId", "prem7654321")
                put("isUpcoming", true)
            })
        }

        val info = PremiereMetadataParser.extractFromPlayerResponse(playerJson)
        assertTrue(info.isUpcomingPremiere)
        assertEquals(futureSec * 1000L, info.scheduledStartTimeMs)
        assertTrue(info.isPending())
    }

    @Test
    fun premiereParser_doesNotMisclassifyAlreadyPremieredVideoAsUpcoming() {
        val renderer = JSONObject().apply {
            put("videoId", "oldPrem0001")
            put("publishedTimeText", JSONObject().put("simpleText", "Premiered 3 days ago"))
            put("badges", JSONArray().put(
                JSONObject().put("metadataBadgeRenderer", JSONObject().apply {
                    put("style", "BADGE_STYLE_TYPE_SIMPLE")
                    put("label", "4K")
                })
            ))
        }

        val info = PremiereMetadataParser.extractFromVideoRenderer(renderer)
        assertFalse(info.isUpcomingPremiere)
    }

    @Test
    fun premiereParser_formatsCountdownArabicAcrossRanges() {
        val now = 1_800_000_000_000L
        assertEquals(
            "بدأ العرض الآن!",
            PremiereMetadataParser.formatCountdownArabic(now - 5_000L, now)
        )
        assertEquals(
            "14:08",
            PremiereMetadataParser.formatCountdownArabic(now + (14 * 60 + 8) * 1000L, now)
        )
        assertEquals(
            "02:14:08",
            PremiereMetadataParser.formatCountdownArabic(now + (2 * 3600 + 14 * 60 + 8) * 1000L, now)
        )
        assertEquals(
            "2 يوم • 04:12:08",
            PremiereMetadataParser.formatCountdownArabic(
                now + (2 * 86_400 + 4 * 3600 + 12 * 60 + 8) * 1000L,
                now
            )
        )
    }

    @Test
    fun videoCard_displaysPremiereCountdownBadgeForUpcomingPremiere() {
        val futureMs = System.currentTimeMillis() + 3_665_000L
        val premiereSong = Song(
            id = "prem_card_1",
            title = "New Release Premiere",
            arabicTitle = "عمل جديد - عرض أول",
            category = SongCategory.ALL,
            youtubeVideoId = "premCard001",
            composer = "القناة الرسمية",
            isUpcomingPremiere = true,
            premiereStartTimeMs = futureMs
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RahmaRiadTheme {
                VideoCard(
                    song = premiereSong,
                    isFavorite = false,
                    isDownloaded = false,
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {}
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.onNodeWithTag("premiere_countdown_badge", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun premierePlayerOverlay_showsCountdownAndInvokesRemindAndRefresh() {
        var remindClicked = false
        var refreshClicked = false
        val futureMs = System.currentTimeMillis() + 1_800_000L

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RahmaRiadTheme {
                PremiereCountdownPlayerOverlay(
                    title = "فيديو عرض أول",
                    thumbnailUrl = null,
                    premiereStartTimeMs = futureMs,
                    statusMessage = null,
                    onRefreshNow = { refreshClicked = true },
                    onRemindMe = { remindClicked = true }
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.onNodeWithTag("premiere_player_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("premiere_player_countdown_text").assertIsDisplayed()
        composeRule.onNodeWithTag("premiere_remind_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("premiere_refresh_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(100L)
        assertTrue(remindClicked)
        assertTrue(refreshClicked)
    }

    @Test
    fun settingsScreen_generalModeHidesCategoriesBarAndRemovedSectionsAndShowsSingleLocalFilesSwitch() {
        val settingsState = mutableStateOf(
            AppSettings(
                rahmaRiadModeEnabled = false,
                basimKarbalaiModeEnabled = false, // ArtistMode.NEUTRAL (General Mode)
                showLocalDeviceFiles = true
            )
        )

        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = settingsState.value,
                    localFiles = emptyList(),
                    authUser = null,
                    onSaveAllSettings = { settingsState.value = it },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("accordion_shorts_customization").assertDoesNotExist()
        composeRule.onNodeWithTag("accordion_playback_quality").assertDoesNotExist()
        composeRule.onNodeWithTag("accordion_local_files").assertDoesNotExist()

        composeRule.onNodeWithTag("settings_local_files_toggle_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_show_local_files_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_local_files_toggle_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_show_local_files_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(settingsState.value.showLocalDeviceFiles)

        // Expand Display & Appearance in General Mode -> categories bar toggle MUST be hidden
        composeRule.onNodeWithText("العرض والمظهر").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("accordion_display_categories").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_show_categories_bar").assertDoesNotExist()
    }

    @Test
    fun settingsScreen_artistModeShowsCategoriesBarToggleInsideDisplaySection() {
        val settingsState = mutableStateOf(
            AppSettings(
                rahmaRiadModeEnabled = true,
                basimKarbalaiModeEnabled = false, // ArtistMode.RAHMA_RIAD
                hideCategoriesBar = true
            )
        )
        assertEquals(ArtistMode.RAHMA_RIAD, settingsState.value.activeArtistMode)

        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = settingsState.value,
                    localFiles = emptyList(),
                    authUser = null,
                    onSaveAllSettings = { settingsState.value = it },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("accordion_display_categories").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("إظهار شريط الفئات").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_show_categories_bar").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(settingsState.value.hideCategoriesBar)
    }

    @Test
    fun settingsScreen_reorganizedProFilterAndSystemGroupWorkCleanly() {
        val settingsState = mutableStateOf(AppSettings())
        var smartCleanerOpened = false
        var aboutOpened = false

        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = settingsState.value,
                    localFiles = emptyList(),
                    authUser = null,
                    onSaveAllSettings = { settingsState.value = it },
                    onOpenSmartCleaner = { smartCleanerOpened = true },
                    onOpenAbout = { aboutOpened = true },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        // All categories start collapsed by default
        composeRule.onNodeWithTag("toggle_show_local_files_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("toggle_lite_performance_mode_switch").assertDoesNotExist()
        composeRule.onNodeWithTag("open_about_from_settings_button").assertDoesNotExist()

        // Dedicated Pro section header & collapsed System card exist in ALL view
        composeRule.onNodeWithTag("settings_pro_section_header").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_system_card").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_about_from_settings_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(aboutOpened)

        // Scroll back up to quick category strip, then tap PRO quick filter -> keeps Pro accordion collapsed until tapped
        composeRule.onNodeWithTag("settings_quick_category_strip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_quick_filter_pro").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_lite_performance_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_open_addons_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("accordion_display_categories").assertDoesNotExist()
        composeRule.onNodeWithTag("accordion_downloads_cache").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_pro_smart_cleaner_shortcut").assertDoesNotExist()

        // Expand Pro Performance accordion -> Smart Cleaner shortcut appears and triggers callback
        composeRule.onNodeWithTag("settings_lite_performance_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_pro_smart_cleaner_shortcut").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(smartCleanerOpened)
    }

    @Test
    fun playerButtonLayoutConfig_movesButtonsAndPersistsRoundTrip() {
        val initial = PlayerButtonLayoutConfig.DEFAULT
        assertEquals(
            listOf(PlayerCustomButton.VOICE_EFFECT, PlayerCustomButton.EQUALIZER),
            initial.insideVideo
        )
        val movedQuality = initial.moveButton(PlayerCustomButton.QUALITY, PlayerButtonZone.INSIDE_VIDEO)
        assertTrue(PlayerCustomButton.QUALITY in movedQuality.insideVideo)
        assertFalse(PlayerCustomButton.QUALITY in movedQuality.optionsSheet)

        val movedEqBelow = movedQuality.moveButton(PlayerCustomButton.EQUALIZER, PlayerButtonZone.BELOW_PLAYER)
        assertTrue(PlayerCustomButton.EQUALIZER in movedEqBelow.belowPlayer)
        assertFalse(PlayerCustomButton.EQUALIZER in movedEqBelow.insideVideo)

        val roundTripped = PlayerButtonLayoutConfig.deserialize(movedEqBelow.serialize())
        assertEquals(movedEqBelow, roundTripped)
    }

    @Test
    fun playerOverlay_replacesCaptionsWithVoiceAndEqualizerInsideVideo() {
        val sampleSong = Song(
            id = "player_btn_1",
            title = "Test Video",
            arabicTitle = "فيديو اختبار أزرار المشغل",
            category = SongCategory.ALL,
            youtubeVideoId = "testBtn0001",
            durationSeconds = 200
        )
        var equalizerOpened = false

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong,
                    exoPlayer = null,
                    isPlaying = true,
                    isFullscreen = false,
                    activeQuality = com.example.model.PreferredQuality.AUTO,
                    isVideoMode = true,
                    currentPositionSeconds = 20,
                    durationSeconds = 200,
                    playbackSpeed = 1f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onPlayNext = {},
                    onPlayPrevious = {},
                    onCycleSpeed = {},
                    onToggleLoop = {},
                    onToggleLyrics = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {},
                    onSelectUpNextSong = {},
                    onOpenEqualizer = { equalizerOpened = true }
                )
            }
        }

        composeRule.waitForIdle()
        // Captions button inside video must be gone
        composeRule.onNodeWithTag("player_video_lyrics_button").assertDoesNotExist()
        // Voice Effect and Equalizer buttons sit inside the video overlay by default
        composeRule.onNodeWithTag("player_video_voice_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_video_equalizer_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(equalizerOpened)
    }

    @Test
    fun playerButtonCustomizerDialog_movesResetsAndSavesLayout() {
        var savedLayout: PlayerButtonLayoutConfig? = null

        composeRule.setContent {
            RahmaRiadTheme {
                val customTheme = com.example.ui.theme.LocalCustomTheme.current
                PlayerButtonLayoutCustomizerDialog(
                    initialLayout = PlayerButtonLayoutConfig.DEFAULT,
                    customTheme = customTheme,
                    onSave = { savedLayout = it },
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_button_customizer_dialog").assertIsDisplayed()
        // Tap Quality button chip, move it to Inside Video, then Save
        composeRule.onNodeWithTag("customizer_chip_quality").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customizer_move_to_in").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("customizer_save_button").performClick()
        composeRule.waitForIdle()

        val result = savedLayout
        assertTrue(result != null && PlayerCustomButton.QUALITY in result.insideVideo)
    }

    @Test
    fun settingsManager_finishedOrNearEndVideoRestartsFromZeroWhenResumeEnabled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = SettingsManager(context)
        manager.setRememberPlaybackPosition(true)

        // Mid-video position (85s of 240s) is remembered normally
        manager.savePlaybackPosition(
            songId = "ch_finVid001",
            positionSeconds = 85,
            durationSeconds = 240,
            videoId = "finVid001"
        )
        assertEquals(85, manager.getPlaybackPosition("ch_finVid001", durationSeconds = 240, videoId = "finVid001"))

        // Near-end position (237s of 240s) clears saved position -> restarts from 0
        manager.savePlaybackPosition(
            songId = "ch_finVid001",
            positionSeconds = 237,
            durationSeconds = 240,
            videoId = "finVid001"
        )
        assertEquals(0, manager.getPlaybackPosition("ch_finVid001", durationSeconds = 240, videoId = "finVid001"))

        // Explicit 0 (on STATE_ENDED) clears any prior mid-video position across both songId and videoId aliases
        manager.savePlaybackPosition(
            songId = "ch_finVid002",
            positionSeconds = 110,
            durationSeconds = 200,
            videoId = "finVid002"
        )
        assertEquals(110, manager.getPlaybackPosition("finVid002", durationSeconds = 200, videoId = "finVid002"))

        manager.savePlaybackPosition(
            songId = "ch_finVid002",
            positionSeconds = 0,
            durationSeconds = 200,
            videoId = "finVid002"
        )
        assertEquals(0, manager.getPlaybackPosition("ch_finVid002", durationSeconds = 200, videoId = "finVid002"))
        assertEquals(0, manager.getPlaybackPosition("finVid002", durationSeconds = 200, videoId = "finVid002"))
    }
}
