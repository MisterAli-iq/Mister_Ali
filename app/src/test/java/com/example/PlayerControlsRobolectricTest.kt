package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.media3.common.PlaybackException
import androidx.test.core.app.ApplicationProvider
import com.example.model.PreferredQuality
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.NativeMediaPlayerView
import com.example.ui.components.YouTubePlayer
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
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
class PlayerControlsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSong() = Song(
        id = "test_song_1",
        title = "Rahma Riad - Waed Menni",
        arabicTitle = "رحمة رياض - وعد مني",
        category = SongCategory.LATEST,
        durationSeconds = 215,
        durationFormatted = "3:35",
        youtubeVideoId = "testVid123",
        sourcePlatform = "رحمة رياض الرسمية",
        channelHandle = "@RahmaRiad"
    )

    @Test
    fun inlinePlayer_displaysPlayPausePreviousNextQualityAndFullscreen_andOmitsSeekForwardBackward() {
        var playPauseClicked = false
        var previousClicked = false
        var nextClicked = false
        var fullscreenToggled = false
        var selectedQuality: PreferredQuality? = null

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = false,
                    isResolvingStream = false,
                    isBuffering = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 12,
                    durationSeconds = 215,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
                    onToggleFullscreen = { fullscreenToggled = true },
                    onChangeQuality = { selectedQuality = it },
                    onTogglePlayPause = { playPauseClicked = true },
                    onSeekTo = {},
                    onPlayNext = { nextClicked = true },
                    onPlayPrevious = { previousClicked = true },
                    onToggleVideoAudio = {},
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
        composeRule.onNodeWithTag("player_video_box").assertIsDisplayed()
        composeRule.onNodeWithText("فيديو").assertDoesNotExist()
        composeRule.onNodeWithText("صوت").assertDoesNotExist()
        composeRule.onNodeWithText("فيديو HD").assertDoesNotExist()
        composeRule.onNodeWithText("صوت نقي").assertDoesNotExist()
        composeRule.onNodeWithTag("clean_screen_toggle_button").assertDoesNotExist()
        composeRule.onNodeWithText("شاشة صافية").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("تقديم 10 ثوان").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("تأخير 10 ثوان").assertDoesNotExist()

        composeRule.onNodeWithTag("player_previous_button").assertIsDisplayed().performClick()
        assertTrue(previousClicked)

        composeRule.onNodeWithTag("player_center_play_pause").assertIsDisplayed().performClick()
        assertTrue(playPauseClicked)

        composeRule.onNodeWithTag("player_next_button").assertIsDisplayed().performClick()
        assertTrue(nextClicked)

        composeRule.onNodeWithTag("player_fullscreen_button").assertIsDisplayed().performClick()
        assertTrue(fullscreenToggled)

        composeRule.onNodeWithTag("player_overlay_quality_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("اختر جودة التشغيل").assertIsDisplayed()
        composeRule.onNodeWithText(PreferredQuality.DATA_SAVER.titleArabic)
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertEquals(PreferredQuality.DATA_SAVER, selectedQuality)
    }

    @Test
    fun inlinePlayer_dragDownVideoBoxOrTopBarMinimizes_andSwipeDownContentListEntersFullscreen() {
        var fullscreenCalls = 0
        var minimizeCalls = 0

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = true,
                    isResolvingStream = false,
                    isBuffering = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 12,
                    durationSeconds = 215,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = { minimizeCalls++ },
                    onToggleFullscreen = { fullscreenCalls++ },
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
                    onSelectUpNextSong = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_drag_handle").assertIsDisplayed()

        // Dragging down on the video box minimizes the player downward
        composeRule.onNodeWithTag("player_video_box").performTouchInput {
            swipeDown(startY = top + (height * 0.15f), endY = bottom - (height * 0.05f))
        }
        composeRule.waitForIdle()
        assertEquals(1, minimizeCalls)
        assertEquals(0, fullscreenCalls)

        // Dragging down on the top bar/handle also minimizes the player downward
        composeRule.onNodeWithTag("player_top_bar").performTouchInput {
            swipeDown(startY = top + 4f, endY = top + 240f)
        }
        composeRule.waitForIdle()
        assertEquals(2, minimizeCalls)
        assertEquals(0, fullscreenCalls)

        // Swiping down at top of content list below the video enters fullscreen
        composeRule.onNodeWithTag("player_content_list").performTouchInput {
            swipeDown(startY = top + (height * 0.15f), endY = bottom * 0.85f)
        }
        composeRule.waitForIdle()
        assertEquals(1, fullscreenCalls)
        assertEquals(2, minimizeCalls)
    }

    @Test
    fun fullscreenPlayer_displaysFullscreenOverlayControlsAndExitsOnClickOrSwipeDown() {
        var exitedFullscreenCount = 0
        var toggledPlayPause = false
        var previousClicked = false
        var nextClicked = false

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = true,
                    isResolvingStream = false,
                    isBuffering = false,
                    isFullscreen = true,
                    activeQuality = PreferredQuality.MEDIUM,
                    isVideoMode = true,
                    currentPositionSeconds = 30,
                    durationSeconds = 215,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
                    onToggleFullscreen = { exitedFullscreenCount++ },
                    onTogglePlayPause = { toggledPlayPause = true },
                    onSeekTo = {},
                    onPlayNext = { nextClicked = true },
                    onPlayPrevious = { previousClicked = true },
                    onToggleVideoAudio = {},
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
        composeRule.onNodeWithTag("player_fullscreen_container").assertIsDisplayed()
        composeRule.onNodeWithTag("player_overlay_quality_button").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("تقديم 10 ثوان").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("تأخير 10 ثوان").assertDoesNotExist()

        composeRule.onNodeWithTag("player_previous_button").assertIsDisplayed().performClick()
        assertTrue(previousClicked)

        composeRule.onNodeWithTag("player_center_play_pause").assertIsDisplayed().performClick()
        assertTrue(toggledPlayPause)

        composeRule.onNodeWithTag("player_next_button").assertIsDisplayed().performClick()
        assertTrue(nextClicked)

        composeRule.onNodeWithTag("player_fullscreen_button").assertIsDisplayed().performClick()
        assertEquals(1, exitedFullscreenCount)

        composeRule.onNodeWithTag("player_fullscreen_container").performTouchInput {
            swipeUp(startY = top + (height * 0.65f), endY = top + (height * 0.2f))
        }
        composeRule.waitForIdle()
        assertEquals(2, exitedFullscreenCount)
    }

    @Test
    fun interactiveFullscreenProgress_tracksSwipeDownToCenterAndSwipeUpRestore() {
        var progress = 0f
        // Gradual swipe DOWN moves progress 0 -> 1
        progress = com.example.ui.components.computeInteractiveFullscreenProgress(progress, deltaY = 120f, rangePx = 300f)
        assertEquals(0.4f, progress, 0.001f)
        progress = com.example.ui.components.computeInteractiveFullscreenProgress(progress, deltaY = 180f, rangePx = 300f)
        assertEquals(1.0f, progress, 0.001f)

        // Gradual swipe UP from fullscreen moves progress 1 -> 0
        progress = com.example.ui.components.computeInteractiveFullscreenProgress(progress, deltaY = -150f, rangePx = 300f)
        assertEquals(0.5f, progress, 0.001f)
        progress = com.example.ui.components.computeInteractiveFullscreenProgress(progress, deltaY = -200f, rangePx = 300f)
        assertEquals(0.0f, progress, 0.001f)
    }

    @Test
    fun playerErrorView_displaysSimpleFriendlyMessageAndRetryAction() {
        var retried = false
        var loweredQuality = false

        composeRule.setContent {
            RahmaRiadTheme {
                NativeMediaPlayerView(
                    player = null,
                    isResolvingStream = false,
                    isBuffering = false,
                    errorMessage = "تعذر تشغيل الفيديو حالياً، اضغط إعادة المحاولة",
                    onRetry = { retried = true },
                    onLowerQuality = { loweredQuality = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_error_message_text")
            .assertIsDisplayed()
            .assertTextContains("إعادة المحاولة", substring = true)

        composeRule.onNodeWithTag("player_error_retry_button").assertIsDisplayed().performClick()
        assertTrue(retried)

        composeRule.onNodeWithTag("player_error_lower_quality_button").assertIsDisplayed().performClick()
        assertTrue(loweredQuality)
    }

    @Test
    fun mapPlaybackErrorToArabic_hidesTechnicalCodes() {
        val networkError = PlaybackException("network fail", null, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        val httpError = PlaybackException("http 403", null, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
        val decoderError = PlaybackException("decoder", null, PlaybackException.ERROR_CODE_DECODER_INIT_FAILED)

        listOf(networkError, httpError, decoderError).forEach { err ->
            val msg = MainViewModel.mapPlaybackErrorToArabic(err)
            assertTrue("Friendly message should not be blank", msg.isNotBlank())
            assertFalse("Error code must stay hidden from user: $msg", msg.contains("ERROR_CODE_"))
            assertFalse("Exception class names must stay hidden from user: $msg", msg.contains("Exception"))
        }
    }

    @Test
    fun safelyDestroyWebView_guardsAgainstDuplicateDestructionAndRenderProcessGone() {
        val destroyedFlag = java.util.concurrent.atomic.AtomicBoolean(false)
        com.example.ui.components.safelyDestroyWebView(null, destroyedFlag)
        assertFalse(destroyedFlag.get())

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val parent = android.widget.FrameLayout(context)
        val webView = android.webkit.WebView(context)
        parent.addView(webView)
        assertEquals(1, parent.childCount)

        com.example.ui.components.safelyDestroyWebView(webView, destroyedFlag, fromRenderProcessGone = true)
        assertTrue(destroyedFlag.get())
        assertEquals(0, parent.childCount)

        // Second call must safely no-op without throwing
        com.example.ui.components.safelyDestroyWebView(webView, destroyedFlag)
        assertTrue(destroyedFlag.get())
    }

    @Test
    fun webViewRendererCircuitBreaker_blocksSubsequentWebViewsAfterCrash() {
        com.example.ui.components.resetWebViewRendererHealthForTest()
        com.example.ui.components.markWebViewRendererCrashed()
        assertFalse(com.example.ui.components.isWebViewRendererSafeToLaunch())

        var snifferFailedCalled = false
        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.components.HiddenWebStreamSniffer(
                    targetUrl = "https://m.youtube.com/watch?v=test123",
                    onStreamCaptured = { _, _ -> },
                    onCaptureFailed = { snifferFailedCalled = true }
                )
            }
        }
        composeRule.waitForIdle()
        assertTrue("HiddenWebStreamSniffer must fail fast without launching WebView after renderer crash", snifferFailedCalled)

        com.example.ui.components.resetWebViewRendererHealthForTest()
    }

    @Test
    fun shouldBlockSnifferSubresource_blocksBloatButPreservesStreamsAndPages() {
        assertTrue(com.example.ui.components.shouldBlockSnifferSubresource("https://example.com/banner.png"))
        assertTrue(com.example.ui.components.shouldBlockSnifferSubresource("https://example.com/styles/app.css?v=2"))
        assertTrue(com.example.ui.components.shouldBlockSnifferSubresource("https://googleads.g.doubleclick.net/pagead/id"))
        assertTrue(com.example.ui.components.shouldBlockSnifferSubresource("https://www.youtube.com/youtubei/v1/log_event?alt=json"))

        assertFalse(com.example.ui.components.shouldBlockSnifferSubresource("https://m.youtube.com/watch?v=abc123"))
        assertFalse(com.example.ui.components.shouldBlockSnifferSubresource("https://cdn.example.com/video/clip.mp4"))
        assertFalse(com.example.ui.components.shouldBlockSnifferSubresource("https://cdn.example.com/live/master.m3u8"))
        assertFalse(com.example.ui.components.shouldBlockSnifferSubresource("https://rr1---sn.googlevideo.com/videoplayback?itag=18"))
    }

    @Test
    fun inlinePlayer_displaysRealPublisherNameInsteadOfEmbeddedPlayerLabel() {
        val publisherSong = sampleSong().copy(
            id = "rotana_song_1",
            sourcePlatform = "Rotana",
            channelHandle = "@Rotana",
            externalUrl = "https://www.youtube.com/watch?v=testVid123"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = publisherSong,
                    exoPlayer = null,
                    isPlaying = false,
                    isResolvingStream = false,
                    isBuffering = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 0,
                    durationSeconds = 215,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
                    onToggleFullscreen = {},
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
                    onSelectUpNextSong = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_real_publisher_name")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("Rotana", substring = false)
        composeRule.onNodeWithText("الناشر:", substring = true, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun inlinePlayer_supportsFavoriteDislikeAndSeparatedExtraToolsInOverflowMenu() {
        var favorited = false
        var disliked = false
        var loopToggled = false
        var shuffleToggled = false
        var playNextSelected = false
        var downloadTriggered = false
        var rememberedDownloadType: String? = null
        var selectedVoice: com.example.model.AudioVoiceEffect? = null

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = false,
                    isResolvingStream = false,
                    isBuffering = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 0,
                    durationSeconds = 215,
                    playbackSpeed = 1.0f,
                    voiceEffect = com.example.model.AudioVoiceEffect.NORMAL,
                    isLooping = false,
                    isShuffle = false,
                    isAutoPlayNext = true,
                    defaultDownloadType = "ASK",
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
                    onToggleFullscreen = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onPlayNext = {},
                    onPlayPrevious = {},
                    onToggleVideoAudio = {},
                    onCycleSpeed = {},
                    onSelectVoiceEffect = { selectedVoice = it },
                    onToggleLoop = { loopToggled = true },
                    onToggleShuffle = { shuffleToggled = true },
                    onSelectPlayNextMode = { playNextSelected = true },
                    onToggleLyrics = {},
                    onFavoriteToggle = { favorited = true },
                    onDislike = { disliked = true },
                    onDownloadClick = { downloadTriggered = true },
                    onChangeDefaultDownloadType = { rememberedDownloadType = it },
                    onSelectUpNextSong = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Removed buttons & old merged/standalone pills + video overlay download button must not exist
        composeRule.onNodeWithText("مسح الكاش", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("مشغل بديل", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("player_speed_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_lyrics_quick_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_voice_effect_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_loop_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_unified_media_options_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_video_download_button").assertDoesNotExist()

        composeRule.onNodeWithTag("player_content_list").performScrollToNode(hasTestTag("player_comments_card"))
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("player_favorite_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(favorited)

        composeRule.onNodeWithTag("player_dislike_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(disliked)

        // Direct Download icon button sits beside Share inside actions row and opens Download Format Sheet
        composeRule.onNodeWithTag("player_download_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_format_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("speed_voice_sheet").assertDoesNotExist()
        composeRule.onNodeWithTag("player_loop_menu").assertDoesNotExist()
        composeRule.onNodeWithTag("player_download_pick_folder_button").assertDoesNotExist()
        composeRule.onNodeWithTag("download_sheet_video_quality_medium").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_sheet_audio_quality_high").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_type_option_AUDIO_ONLY").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("download_format_sheet_remember_checkbox").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("AUDIO_ONLY", rememberedDownloadType)
        composeRule.onNodeWithTag("download_format_sheet_download_now_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(downloadTriggered)
        composeRule.waitForIdle()

        // Extra Tools `•••` pill opens Overflow Sheet without Download row, with Voice/Speed and Play Next
        composeRule.onNodeWithTag("player_more_options_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_overflow_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("overflow_sheet_download").assertDoesNotExist()
        composeRule.onNodeWithTag("overflow_sheet_download_format").assertDoesNotExist()
        composeRule.onNodeWithTag("overflow_sheet_voice_speed").assertIsDisplayed()
        composeRule.onNodeWithTag("overflow_sheet_play_next").assertIsDisplayed()
        composeRule.onNodeWithTag("overflow_sheet_play_next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("play_next_sheet_close_button").performClick()
        composeRule.waitForIdle()

        // 2. Reopen `•••` -> Dedicated Play Next / Repeat / Shuffle Sheet (separated from Download and Voice)
        composeRule.onNodeWithTag("player_more_options_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overflow_sheet_play_next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_loop_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("download_format_sheet").assertDoesNotExist()
        composeRule.onNodeWithTag("speed_voice_sheet").assertDoesNotExist()
        composeRule.onNodeWithTag("loop_option_shuffle").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(shuffleToggled)
        composeRule.onNodeWithTag("loop_option_play_next").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(playNextSelected)
        composeRule.onNodeWithTag("loop_option_repeat_one").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(loopToggled)
        composeRule.onNodeWithTag("play_next_sheet_close_button").performClick()
        composeRule.waitForIdle()

        // 3. Reopen `•••` -> Dedicated Voice Type & Speed Sheet (separated from Download and Play Next)
        composeRule.onNodeWithTag("player_more_options_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overflow_sheet_voice_speed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("speed_voice_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("download_format_sheet").assertDoesNotExist()
        composeRule.onNodeWithTag("player_loop_menu").assertDoesNotExist()
        composeRule.onNodeWithTag("player_speed_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("voice_effect_option_ECHO").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(com.example.model.AudioVoiceEffect.ECHO, selectedVoice)
    }

    @Test
    fun inlinePlayer_youTubeStyleOverlaySettingsScreenLockOverflowAndQueueSheetsWork() {
        val upNext = sampleSong().copy(
            id = "upnext_2",
            arabicTitle = "المقطع التالي في القائمة",
            title = "Next Track",
            durationFormatted = "4:20"
        )
        var selectedUpNext: Song? = null
        var downloadTriggered = false

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 8,
                    durationSeconds = 437,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    upNextSongs = listOf(upNext),
                    onClose = {},
                    onToggleFullscreen = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onPlayNext = {},
                    onPlayPrevious = {},
                    onToggleVideoAudio = {},
                    onCycleSpeed = {},
                    onToggleLoop = {},
                    onToggleLyrics = {},
                    onFavoriteToggle = {},
                    onDownloadClick = { downloadTriggered = true },
                    onSelectUpNextSong = { selectedUpNext = it }
                )
            }
        }

        composeRule.waitForIdle()
        // Flush red seekbar & top video overlay icons are displayed; background playback & video download toggles are removed
        composeRule.onNodeWithTag("player_seek_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("player_minimize_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_video_mode_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("player_video_download_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_video_settings_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Settings sheet matches YouTube gear sheet (without background playback toggle) and supports Screen Lock
        composeRule.onNodeWithTag("player_settings_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_sheet_playback_mode").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_sheet_lock").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("player_unlock_screen_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_unlock_screen_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_center_play_pause").assertIsDisplayed()

        // Download icon button beside Share opens Download Format Sheet; overflow sheet does not contain download
        composeRule.onNodeWithTag("player_content_list").performScrollToNode(hasTestTag("player_comments_card"))
        composeRule.onNodeWithTag("player_download_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_format_sheet_download_now_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(downloadTriggered)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_more_options_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_overflow_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("overflow_sheet_download").assertDoesNotExist()
        composeRule.onNodeWithTag("player_overflow_sheet").performTouchInput { swipeDown() }
        composeRule.waitForIdle()

        // Removed tabs strip (التالي / الكلمات / معلومات / التعليقات) must NOT exist
        composeRule.onNodeWithTag("player_tabs_row").assertDoesNotExist()
        composeRule.onNodeWithTag("tab_up_next").assertDoesNotExist()
        composeRule.onNodeWithTag("tab_lyrics").assertDoesNotExist()
        composeRule.onNodeWithTag("tab_info").assertDoesNotExist()
        composeRule.onNodeWithTag("tab_comments").assertDoesNotExist()

        // Floating Queue button is visible without scrolling inside LazyColumn and opens Queue Sheet
        composeRule.onNodeWithTag("player_queue_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_queue_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("queue_sheet_item_${sampleSong().id}")
            .assertIsDisplayed()
            .assertIsSelected()
        composeRule.onNodeWithTag("queue_current_badge_${sampleSong().id}", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("queue_drag_handle_upnext_2", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("queue_sheet_item_upnext_2").assertIsDisplayed().performClick()
        assertEquals("upnext_2", selectedUpNext?.id)
    }

    @Test
    fun queueReorderAndDisablingRepeatPlaysVideoBelowNext() {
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
        val viewModel = MainViewModel(app)
        val first = sampleSong().copy(id = "q_1", arabicTitle = "المقطع الأول")
        val second = sampleSong().copy(id = "q_2", arabicTitle = "المقطع الثاني")
        val third = sampleSong().copy(id = "q_3", arabicTitle = "المقطع الثالث")

        viewModel.setQueueSongs(listOf(first, second, third))
        viewModel.playSong(first, expandPlayer = true)
        viewModel.updateAutoRepeat(true)
        assertTrue(viewModel.playerState.value.isLooping)

        // Move the 3rd video directly below the 1st (currently playing) video
        viewModel.reorderQueue(fromIndex = 2, toIndex = 1)
        assertEquals(third.id, viewModel.playerState.value.queueSongs[1].id)

        // Turning off Repeat ensures auto-play-next is active and plays the video directly below
        viewModel.toggleLoop()
        assertFalse(viewModel.playerState.value.isLooping)
        assertTrue(viewModel.uiState.value.settings.autoPlayNext)

        viewModel.playNextSong()
        assertEquals(third.id, viewModel.playerState.value.currentSong?.id)
    }

    @Test
    fun queueSheet_highlightsCurrentBlueAndReordersOnLongPressDrag() {
        val first = sampleSong().copy(id = "drag_1", arabicTitle = "الفيديو الأول")
        val second = sampleSong().copy(id = "drag_2", arabicTitle = "الفيديو الثاني")
        val third = sampleSong().copy(id = "drag_3", arabicTitle = "الفيديو الثالث")
        val reorderEvents = mutableListOf<Pair<Int, Int>>()

        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.components.PlayerQueueBottomSheet(
                    currentSong = first,
                    upNextSongs = listOf(first, second, third),
                    isLooping = false,
                    isShuffle = false,
                    customTheme = com.example.ui.theme.LocalCustomTheme.current,
                    onDismiss = {},
                    onToggleLoop = {},
                    onToggleShuffle = {},
                    onReorderQueue = { from, to -> reorderEvents.add(from to to) },
                    onSelectSong = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("queue_sheet_item_drag_1")
            .assertIsDisplayed()
            .assertIsSelected()
        composeRule.onNodeWithTag("queue_current_badge_drag_1", useUnmergedTree = true)
            .assertIsDisplayed()

        // Long press and drag drag_3 upward to reorder
        composeRule.onNodeWithTag("queue_sheet_item_drag_3").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 150L)
            repeat(10) {
                moveBy(androidx.compose.ui.geometry.Offset(0f, -32f))
                advanceEventTime(16L)
            }
            up()
        }
        composeRule.waitForIdle()
        assertTrue("Long-press drag should trigger at least one reorder swap", reorderEvents.isNotEmpty())
    }

    @Test
    fun miniPlayer_displaysDragHandleAndExpandsOnSwipeUp() {
        var expandedCalls = 0
        var playPauseCalls = 0
        var closeCalls = 0

        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.components.MiniPlayer(
                    song = sampleSong(),
                    isPlaying = true,
                    currentPositionSeconds = 25,
                    durationSeconds = 215,
                    onExpand = { expandedCalls++ },
                    onTogglePlayPause = { playPauseCalls++ },
                    onClose = { closeCalls++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("mini_player_drag_handle", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("mini_player_play_pause").performClick()
        assertEquals(1, playPauseCalls)

        composeRule.onNodeWithTag("mini_player_close").performClick()
        assertEquals(1, closeCalls)

        composeRule.onNodeWithTag("mini_player_bar").performTouchInput {
            swipeUp(startY = bottom - 4f, endY = top - 160f)
        }
        composeRule.waitForIdle()
        assertEquals(1, expandedCalls)
    }

    @Test
    fun usageHints_displayedOnceAndPersistedInSettingsManager() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val settingsManager = com.example.data.SettingsManager(context)
        settingsManager.resetSeenUsageHints()
        assertTrue(settingsManager.settings.value.seenUsageHints.isEmpty())

        val hint = com.example.ui.components.UsageHintType.HOME_MODES_AND_SHORTCUTS
        val visibleState = androidx.compose.runtime.mutableStateOf(true)

        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.components.FeatureHintBanner(
                    hint = hint,
                    visible = visibleState.value,
                    customTheme = com.example.ui.theme.LocalCustomTheme.current,
                    onDismiss = {
                        settingsManager.markUsageHintSeen(hint.id)
                        visibleState.value = false
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("feature_hint_${hint.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("feature_hint_dismiss_${hint.id}").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("feature_hint_${hint.id}").assertDoesNotExist()
        assertTrue(hint.id in settingsManager.settings.value.seenUsageHints)

        val reloadedManager = com.example.data.SettingsManager(context)
        assertTrue(hint.id in reloadedManager.settings.value.seenUsageHints)

        reloadedManager.resetSeenUsageHints()
        assertFalse(hint.id in reloadedManager.settings.value.seenUsageHints)
    }

    @Test
    fun overflowSheet_togglesVolumeAndBrightnessGestureSetting() {
        var gestureEnabled = false
        val enabledState = androidx.compose.runtime.mutableStateOf(false)

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 0,
                    durationSeconds = 215,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    gestureControlsEnabled = enabledState.value,
                    onToggleGestureControls = {
                        enabledState.value = it
                        gestureEnabled = it
                    },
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
                    onSelectUpNextSong = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_content_list").performScrollToNode(hasTestTag("player_comments_card"))
        composeRule.onNodeWithTag("player_more_options_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("player_overflow_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("overflow_sheet_gesture_controls").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(gestureEnabled)
        assertTrue(enabledState.value)
    }

    @Test
    fun inlinePlayer_swipeDownVideoBoxMinimizesGradually_andDescriptionSwipeEntersFullscreen() {
        var fullscreenToggles = 0
        var closeCount = 0
        val dragDeltas = mutableListOf<Float>()
        var dragEndMinimize: Boolean? = null

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = true,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 10,
                    durationSeconds = 215,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    gestureControlsEnabled = false,
                    onClose = { closeCount++ },
                    onMinimizeDragDelta = { delta -> dragDeltas += delta },
                    onMinimizeDragEnd = { shouldMinimize ->
                        dragEndMinimize = shouldMinimize
                        if (shouldMinimize) closeCount++
                    },
                    onToggleFullscreen = { fullscreenToggles++ },
                    onTogglePlayPause = {},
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
        // 1. Swiping DOWN on the video screen itself gradually minimizes via onMinimizeDragDelta/End (NOT fullscreen)
        composeRule.onNodeWithTag("player_video_box").performTouchInput {
            swipeDown(startY = top + (height * 0.12f), endY = bottom - (height * 0.08f))
        }
        composeRule.waitForIdle()
        assertTrue("Expected incremental minimize drag deltas when dragging down on video box", dragDeltas.isNotEmpty())
        assertEquals(true, dragEndMinimize)
        assertEquals(1, closeCount)
        assertEquals(0, fullscreenToggles)

        // 2. Swiping DOWN on the upper watch content (description-to-comments area) enters fullscreen (NOT minimize)
        dragDeltas.clear()
        composeRule.onNodeWithTag("player_content_list").performTouchInput {
            swipeDown(startY = top + (height * 0.06f), endY = top + (height * 0.55f))
        }
        composeRule.waitForIdle()
        assertEquals(1, fullscreenToggles)
        assertTrue("Dragging description area must not trigger minimize", dragDeltas.isEmpty())
    }

    @Test
    fun fullscreenPlayer_centerSwipeAdjustsVolumeAndLeftSwipeAdjustsBrightness() {
        var hostActivity: android.app.Activity? = null
        val appContext = ApplicationProvider.getApplicationContext<android.content.Context>()
        val audioManager = appContext.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        val maxVol = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(10)
        audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, maxVol / 3, 0)
        val initialVolume = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)

        composeRule.setContent {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            hostActivity = ctx as? android.app.Activity
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = true,
                    isFullscreen = true,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 10,
                    durationSeconds = 215,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    gestureControlsEnabled = true,
                    onClose = {},
                    onToggleFullscreen = {},
                    onTogglePlayPause = {},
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
        composeRule.mainClock.autoAdvance = false

        // Swipe UP on the right edge -> adjusts Volume & shows Volume HUD (center stays reserved for swipe-up restore)
        composeRule.onNodeWithTag("player_fullscreen_container").performTouchInput {
            val xRight = left + (width * 0.86f)
            down(androidx.compose.ui.geometry.Offset(xRight, top + height * 0.65f))
            repeat(8) {
                moveBy(androidx.compose.ui.geometry.Offset(0f, -(height * 0.05f)))
                advanceEventTime(16L)
            }
            up()
        }
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNodeWithTag("player_gesture_hud_volume").assertIsDisplayed()
        val updatedVolume = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
        assertTrue("Expected volume to increase from $initialVolume, got $updatedVolume", updatedVolume > initialVolume)

        // Swipe UP on the left side -> adjusts Brightness & shows Brightness HUD
        val startBrightness = hostActivity?.window?.attributes?.screenBrightness ?: -1f
        composeRule.onNodeWithTag("player_fullscreen_container").performTouchInput {
            val xLeft = left + (width * 0.15f)
            down(androidx.compose.ui.geometry.Offset(xLeft, top + height * 0.68f))
            repeat(8) {
                moveBy(androidx.compose.ui.geometry.Offset(0f, -(height * 0.05f)))
                advanceEventTime(16L)
            }
            up()
        }
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNodeWithTag("player_gesture_hud_brightness").assertIsDisplayed()
        val updatedBrightness = hostActivity?.window?.attributes?.screenBrightness ?: -1f
        assertTrue(
            "Expected window screenBrightness to update smoothly (was $startBrightness, now $updatedBrightness)",
            updatedBrightness > 0.02f && updatedBrightness != startBrightness
        )
    }

    @Test
    fun parseAndPickYouTubeStreamingData_prefersExactAdaptiveOver360pAndListsOnlyAvailableHeights() {
        val streamingData = org.json.JSONObject().apply {
            put(
                "formats",
                org.json.JSONArray().apply {
                    put(
                        org.json.JSONObject().apply {
                            put("itag", 18)
                            put("url", "https://rr1.example.com/videoplayback?itag=18")
                            put("mimeType", "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"")
                            put("width", 640)
                            put("height", 360)
                            put("qualityLabel", "360p")
                            put("bitrate", 550000)
                        }
                    )
                }
            )
            put(
                "adaptiveFormats",
                org.json.JSONArray().apply {
                    put(
                        org.json.JSONObject().apply {
                            put("itag", 137)
                            put("url", "https://rr1.example.com/videoplayback?itag=137")
                            put("mimeType", "video/mp4; codecs=\"avc1.640028\"")
                            put("width", 1920)
                            put("height", 1080)
                            put("qualityLabel", "1080p")
                            put("bitrate", 3200000)
                        }
                    )
                    put(
                        org.json.JSONObject().apply {
                            put("itag", 136)
                            put("url", "https://rr1.example.com/videoplayback?itag=136")
                            put("mimeType", "video/mp4; codecs=\"avc1.4d401f\"")
                            put("width", 1280)
                            put("height", 720)
                            put("qualityLabel", "720p")
                            put("bitrate", 1500000)
                        }
                    )
                    put(
                        org.json.JSONObject().apply {
                            put("itag", 135)
                            put("url", "https://rr1.example.com/videoplayback?itag=135")
                            put("mimeType", "video/mp4; codecs=\"avc1.4d401e\"")
                            put("width", 854)
                            put("height", 480)
                            put("qualityLabel", "480p")
                            put("bitrate", 800000)
                        }
                    )
                    put(
                        org.json.JSONObject().apply {
                            put("itag", 133)
                            put("url", "https://rr1.example.com/videoplayback?itag=133")
                            put("mimeType", "video/mp4; codecs=\"avc1.4d4015\"")
                            put("width", 426)
                            put("height", 240)
                            put("qualityLabel", "240p")
                            put("bitrate", 320000)
                        }
                    )
                    put(
                        org.json.JSONObject().apply {
                            put("itag", 140)
                            put("url", "https://rr1.example.com/videoplayback?itag=140")
                            put("mimeType", "audio/mp4; codecs=\"mp4a.40.2\"")
                            put("bitrate", 128000)
                        }
                    )
                }
            )
        }

        val highResult = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "vidHigh123",
            originalPageUrl = "https://www.youtube.com/watch?v=vidHigh123",
            streamingData = streamingData,
            preferredQuality = PreferredQuality.HIGH
        )
        assertTrue(highResult != null)
        assertEquals(1080, highResult?.actualHeightPx)
        assertEquals("https://rr1.example.com/videoplayback?itag=137", highResult?.streamUrl)
        assertEquals("https://rr1.example.com/videoplayback?itag=140", highResult?.pairedAudioUrl)
        assertEquals(listOf(1080, 720, 480, 360, 240), highResult?.availableQualityHeights)

        val std480Result = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "vidHigh123",
            originalPageUrl = "https://www.youtube.com/watch?v=vidHigh123",
            streamingData = streamingData,
            preferredQuality = PreferredQuality.STANDARD_480
        )
        assertEquals(480, std480Result?.actualHeightPx)
        assertEquals("https://rr1.example.com/videoplayback?itag=135", std480Result?.streamUrl)

        val exact240Result = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "vidHigh123",
            originalPageUrl = "https://www.youtube.com/watch?v=vidHigh123",
            streamingData = streamingData,
            preferredQuality = PreferredQuality.DATA_SAVER,
            targetHeightPx = 240
        )
        assertEquals(240, exact240Result?.actualHeightPx)
        assertEquals("https://rr1.example.com/videoplayback?itag=133", exact240Result?.streamUrl)
    }

    @Test
    fun qualityDialog_showsOnlyVideoAvailableHeightsAndHidesUnavailableResolutions() {
        var selectedHeight: Int? = -1

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = false,
                    isResolvingStream = false,
                    isBuffering = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.AUTO,
                    activeQualityHeightPx = null,
                    actualPlayingHeightPx = 720,
                    availableQualityHeights = listOf(720, 360),
                    isVideoMode = true,
                    currentPositionSeconds = 5,
                    durationSeconds = 215,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
                    onToggleFullscreen = {},
                    onSelectQualityHeight = { selectedHeight = it },
                    onTogglePlayPause = {},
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
        composeRule.onNodeWithTag("player_overlay_quality_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("quality_option_auto").assertIsDisplayed()
        composeRule.onNodeWithText("720p (HD)").assertIsDisplayed()
        composeRule.onNodeWithText("360p (عادية)").assertIsDisplayed()

        // Unavailable resolutions for this video MUST NOT be proposed
        composeRule.onNodeWithTag("quality_option_1080p").assertDoesNotExist()
        composeRule.onNodeWithTag("quality_option_480p").assertDoesNotExist()
        composeRule.onNodeWithTag("quality_option_240p").assertDoesNotExist()
        composeRule.onNodeWithTag("quality_option_144p").assertDoesNotExist()

        composeRule.onNodeWithTag("quality_option_720p").performClick()
        composeRule.waitForIdle()
        assertEquals(720, selectedHeight)
    }

    @Test
    fun qualityDialog_singleResolutionHidesAutoAndUnavailableAndErrorHidesLowerQuality() {
        val playbackErrorState = androidx.compose.runtime.mutableStateOf<String?>("تعذر تشغيل الفيديو حالياً")

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = sampleSong(),
                    exoPlayer = null,
                    isPlaying = false,
                    isResolvingStream = false,
                    isBuffering = false,
                    playbackError = playbackErrorState.value,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.STANDARD_480,
                    activeQualityHeightPx = 480,
                    actualPlayingHeightPx = 480,
                    availableQualityHeights = listOf(480),
                    isVideoMode = true,
                    currentPositionSeconds = 0,
                    durationSeconds = 215,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
                    onToggleFullscreen = {},
                    onSelectQualityHeight = {},
                    onRetryPlayback = {},
                    onLowerQuality = {},
                    onTogglePlayPause = {},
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
        // When only one resolution exists (480p), retry is visible and no lower resolution is proposed on error
        composeRule.onNodeWithTag("player_error_retry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_error_lower_quality_button").assertDoesNotExist()

        playbackErrorState.value = null
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("player_overlay_quality_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("الدقة الوحيدة المتوفرة لهذا الفيديو").assertIsDisplayed()
        composeRule.onNodeWithText("480p (قياسية)").assertIsDisplayed()
        composeRule.onNodeWithTag("quality_option_auto").assertDoesNotExist()
        composeRule.onNodeWithTag("quality_option_1080p").assertDoesNotExist()
        composeRule.onNodeWithTag("quality_option_720p").assertDoesNotExist()
        composeRule.onNodeWithTag("quality_option_360p").assertDoesNotExist()
        composeRule.onNodeWithTag("quality_option_240p").assertDoesNotExist()
        composeRule.onNodeWithTag("quality_option_144p").assertDoesNotExist()
    }

    @Test
    fun inlinePlayer_hidesDownloadButtonForLocalDeviceVideo() {
        val localSong = sampleSong().copy(
            id = "local_99",
            youtubeVideoId = "",
            category = SongCategory.LOCAL_MEDIA,
            sourcePlatform = "جهازي",
            channelHandle = "Camera",
            externalUrl = "content://media/external/video/media/99",
            localFilePath = "content://media/external/video/media/99"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = localSong,
                    exoPlayer = null,
                    isPlaying = true,
                    isResolvingStream = false,
                    isBuffering = false,
                    isFullscreen = false,
                    activeQuality = PreferredQuality.HIGH,
                    isVideoMode = true,
                    currentPositionSeconds = 5,
                    durationSeconds = 90,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    onClose = {},
                    onToggleFullscreen = {},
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
                    onSelectUpNextSong = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_content_list").performScrollToNode(hasTestTag("player_favorite_button"))
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("player_favorite_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("player_more_options_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("player_download_button").assertDoesNotExist()
    }

    @Test
    fun parseAndPickYouTubeStreamingData_preferProgressiveSafeSelectsProgressiveAndSkipsDrmFormats() {
        val streamingData = org.json.JSONObject(
            """
            {
              "formats": [
                {
                  "itag": 18,
                  "url": "https://rr1---sn.googlevideo.com/videoplayback?itag=18&expire=1999999999",
                  "mimeType": "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",
                  "width": 640,
                  "height": 360,
                  "qualityLabel": "360p",
                  "bitrate": 500000
                }
              ],
              "adaptiveFormats": [
                {
                  "itag": 137,
                  "url": "https://rr1---sn.googlevideo.com/videoplayback?itag=137&expire=1999999999",
                  "mimeType": "video/mp4; codecs=\"avc1.640028\"",
                  "width": 1920,
                  "height": 1080,
                  "qualityLabel": "1080p",
                  "bitrate": 3200000,
                  "drmFamilies": ["widevine"]
                },
                {
                  "itag": 136,
                  "url": "https://rr1---sn.googlevideo.com/videoplayback?itag=136&expire=1999999999",
                  "mimeType": "video/mp4; codecs=\"avc1.4d401f\"",
                  "width": 1280,
                  "height": 720,
                  "qualityLabel": "720p",
                  "bitrate": 1600000
                },
                {
                  "itag": 140,
                  "url": "https://rr1---sn.googlevideo.com/videoplayback?itag=140&expire=1999999999",
                  "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                  "bitrate": 128000
                }
              ]
            }
            """.trimIndent()
        )

        val normalHigh = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "dQw4w9WgXcQ",
            originalPageUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            streamingData = streamingData,
            preferredQuality = PreferredQuality.HIGH,
            verifyNetworkStream = false,
            preferProgressiveSafe = false
        )
        org.junit.Assert.assertNotNull(normalHigh)
        assertEquals(720, normalHigh?.actualHeightPx)
        assertEquals(listOf(720, 360), normalHigh?.availableQualityHeights)
        assertTrue(normalHigh?.streamUrl?.contains("itag=136") == true)
        assertTrue(normalHigh?.pairedAudioUrl?.contains("itag=140") == true)

        val safeProgressive = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "dQw4w9WgXcQ",
            originalPageUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            streamingData = streamingData,
            preferredQuality = PreferredQuality.HIGH,
            verifyNetworkStream = false,
            preferProgressiveSafe = true
        )
        org.junit.Assert.assertNotNull(safeProgressive)
        assertEquals(360, safeProgressive?.actualHeightPx)
        assertTrue(safeProgressive?.streamUrl?.contains("itag=18") == true)
        org.junit.Assert.assertNull(safeProgressive?.pairedAudioUrl)
    }

    @Test
    fun parseAndPickYouTubeStreamingData_skipsExpiredAndFailedUrlsToPickAlternativeAndListsAllQualities() {
        com.example.data.remote.MediaStreamResolver.clearFailureCooldownsForTest()
        val nowSec = System.currentTimeMillis() / 1000L
        val expiredSec = nowSec - 900L
        val freshSec = nowSec + 7200L

        val expired1080Url = "https://rr1---sn.googlevideo.com/videoplayback?itag=137&expire=$expiredSec&alt=expired"
        val fresh1080Url = "https://rr2---sn.googlevideo.com/videoplayback?itag=137&expire=$freshSec&alt=primary"
        val fresh720Url = "https://rr3---sn.googlevideo.com/videoplayback?itag=136&expire=$freshSec"
        val fresh480Url = "https://rr3---sn.googlevideo.com/videoplayback?itag=135&expire=$freshSec"
        val fresh360Url = "https://rr3---sn.googlevideo.com/videoplayback?itag=18&expire=$freshSec"
        val fresh240Url = "https://rr3---sn.googlevideo.com/videoplayback?itag=133&expire=$freshSec"
        val fresh144Url = "https://rr3---sn.googlevideo.com/videoplayback?itag=160&expire=$freshSec"
        val freshAudioUrl = "https://rr3---sn.googlevideo.com/videoplayback?itag=140&expire=$freshSec"

        val streamingData = org.json.JSONObject(
            """
            {
              "formats": [
                {
                  "itag": 18,
                  "url": "$fresh360Url",
                  "mimeType": "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",
                  "width": 640,
                  "height": 360,
                  "qualityLabel": "360p",
                  "bitrate": 520000
                }
              ],
              "adaptiveFormats": [
                {
                  "itag": 137,
                  "url": "$expired1080Url",
                  "mimeType": "video/mp4; codecs=\"avc1.640028\"",
                  "width": 1920,
                  "height": 1080,
                  "qualityLabel": "1080p",
                  "bitrate": 4000000
                },
                {
                  "itag": 137,
                  "url": "$fresh1080Url",
                  "mimeType": "video/mp4; codecs=\"avc1.640028\"",
                  "width": 1920,
                  "height": 1080,
                  "qualityLabel": "1080p",
                  "bitrate": 3200000
                },
                {
                  "itag": 136,
                  "url": "$fresh720Url",
                  "mimeType": "video/mp4; codecs=\"avc1.4d401f\"",
                  "width": 1280,
                  "height": 720,
                  "qualityLabel": "720p",
                  "bitrate": 1600000
                },
                {
                  "itag": 135,
                  "url": "$fresh480Url",
                  "mimeType": "video/mp4; codecs=\"avc1.4d401e\"",
                  "width": 854,
                  "height": 480,
                  "qualityLabel": "480p",
                  "bitrate": 850000
                },
                {
                  "itag": 133,
                  "url": "$fresh240Url",
                  "mimeType": "video/mp4; codecs=\"avc1.4d4015\"",
                  "width": 426,
                  "height": 240,
                  "qualityLabel": "240p",
                  "bitrate": 320000
                },
                {
                  "itag": 160,
                  "url": "$fresh144Url",
                  "mimeType": "video/mp4; codecs=\"avc1.4d400c\"",
                  "width": 256,
                  "height": 144,
                  "qualityLabel": "144p",
                  "bitrate": 140000
                },
                {
                  "itag": 140,
                  "url": "$freshAudioUrl",
                  "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                  "bitrate": 128000
                }
              ]
            }
            """.trimIndent()
        )

        // 1. Expired 1080p link must be skipped automatically, picking the fresh 1080p URL & reporting all 6 qualities
        val firstPick = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "failoverVid1",
            originalPageUrl = "https://www.youtube.com/watch?v=failoverVid1",
            streamingData = streamingData,
            preferredQuality = PreferredQuality.HIGH,
            verifyNetworkStream = false
        )
        org.junit.Assert.assertNotNull(firstPick)
        assertEquals(fresh1080Url, firstPick?.streamUrl)
        assertEquals(1080, firstPick?.actualHeightPx)
        assertEquals(listOf(1080, 720, 480, 360, 240, 144), firstPick?.availableQualityHeights)

        // 2. When that 1080p URL fails during playback, reporting failure automatically excludes it and selects 720p
        com.example.data.remote.MediaStreamResolver.reportPlaybackFailure(
            failedStreamUrl = fresh1080Url,
            sourceUrl = "https://www.youtube.com/watch?v=failoverVid1",
            videoIdHint = "failoverVid1",
            coolDownClient = false
        )
        val afterFailurePick = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "failoverVid1",
            originalPageUrl = "https://www.youtube.com/watch?v=failoverVid1",
            streamingData = streamingData,
            preferredQuality = PreferredQuality.HIGH,
            verifyNetworkStream = false
        )
        org.junit.Assert.assertNotNull(afterFailurePick)
        assertEquals(fresh720Url, afterFailurePick?.streamUrl)
        assertEquals(720, afterFailurePick?.actualHeightPx)
        assertEquals(listOf(720, 480, 360, 240, 144), afterFailurePick?.availableQualityHeights)

        com.example.data.remote.MediaStreamResolver.clearFailureCooldownsForTest()
    }

    @Test
    fun parseAndPickYouTubeStreamingData_downloadModesExcludeHlsAndPickDirectVideoOrAudio() {
        com.example.data.remote.MediaStreamResolver.clearFailureCooldownsForTest()
        val freshSec = (System.currentTimeMillis() / 1000L) + 7200L
        val hlsUrl = "https://manifest.googlevideo.com/api/manifest/hls_playlist/expire/$freshSec/id/dlVid01.m3u8"
        val prog360Url = "https://rr1---sn.googlevideo.com/videoplayback?itag=18&expire=$freshSec"
        val adapt720Url = "https://rr2---sn.googlevideo.com/videoplayback?itag=136&expire=$freshSec"
        val audioM4aUrl = "https://rr3---sn.googlevideo.com/videoplayback?itag=140&expire=$freshSec"

        val streamingData = org.json.JSONObject(
            """
            {
              "hlsManifestUrl": "$hlsUrl",
              "formats": [
                {
                  "itag": 18,
                  "url": "$prog360Url",
                  "mimeType": "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",
                  "width": 640,
                  "height": 360,
                  "qualityLabel": "360p",
                  "bitrate": 520000
                }
              ],
              "adaptiveFormats": [
                {
                  "itag": 136,
                  "url": "$adapt720Url",
                  "mimeType": "video/mp4; codecs=\"avc1.4d401f\"",
                  "width": 1280,
                  "height": 720,
                  "qualityLabel": "720p",
                  "bitrate": 1600000
                },
                {
                  "itag": 140,
                  "url": "$audioM4aUrl",
                  "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                  "bitrate": 128000
                }
              ]
            }
            """.trimIndent()
        )

        // 1. Safe progressive video download MUST skip HLS and pick muxed 360p MP4 with no paired audio needed
        val safeVideoDl = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "dlVid01",
            originalPageUrl = "https://www.youtube.com/watch?v=dlVid01",
            streamingData = streamingData,
            preferredQuality = PreferredQuality.HIGH,
            preferHls = true,
            verifyNetworkStream = false,
            preferProgressiveSafe = true,
            downloadMode = com.example.data.remote.DownloadTargetMode.VIDEO_MUXED
        )
        org.junit.Assert.assertNotNull(safeVideoDl)
        assertEquals(prog360Url, safeVideoDl?.downloadVideoUrl)
        assertFalse(com.example.data.remote.MediaStreamResolver.isHlsStreamUrl(safeVideoDl?.downloadVideoUrl.orEmpty()))
        org.junit.Assert.assertNull(safeVideoDl?.pairedAudioUrl)

        // 2. High-quality video download MUST skip HLS and return MP4 720p + paired M4A audio for MediaMuxer
        val hdVideoDl = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "dlVid01",
            originalPageUrl = "https://www.youtube.com/watch?v=dlVid01",
            streamingData = streamingData,
            preferredQuality = PreferredQuality.HIGH,
            preferHls = true,
            verifyNetworkStream = false,
            preferProgressiveSafe = false,
            downloadMode = com.example.data.remote.DownloadTargetMode.VIDEO_MUXED
        )
        org.junit.Assert.assertNotNull(hdVideoDl)
        assertEquals(adapt720Url, hdVideoDl?.downloadVideoUrl)
        assertEquals(audioM4aUrl, hdVideoDl?.pairedAudioUrl)

        // 3. Audio-only download MUST skip HLS and pick direct M4A audio stream
        val audioDl = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "dlVid01",
            originalPageUrl = "https://www.youtube.com/watch?v=dlVid01",
            streamingData = streamingData,
            preferredQuality = PreferredQuality.HIGH,
            preferHls = true,
            verifyNetworkStream = false,
            downloadMode = com.example.data.remote.DownloadTargetMode.AUDIO_ONLY
        )
        org.junit.Assert.assertNotNull(audioDl)
        assertEquals(audioM4aUrl, audioDl?.downloadAudioUrl)
        assertFalse(com.example.data.remote.MediaStreamResolver.isHlsStreamUrl(audioDl?.downloadAudioUrl.orEmpty()))
    }
}



