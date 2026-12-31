package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.example.model.AppSettings
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.Song
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.buildDownloadSong
import com.example.ui.screens.isDownloadedReelItem
import com.example.ui.theme.RahmaRiadTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DownloadsReelsClassificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun isDownloadedReelItem_isolatesPortraitAndAllShortClipsIntoReels_andExcludesLongVideosAndAudio() {
        val portraitFromRegularWatch = DownloadedMedia(
            id = "dl_portrait_watch",
            songId = "yt_port_1",
            title = "مقطع طولي مقصوص",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "6.4 MB",
            downloadedAt = 4_000L,
            durationFormatted = "1:45",
            localFilePath = "/tmp/portrait.mp4",
            status = DownloadStatus.COMPLETED,
            sourceUrl = "https://www.youtube.com/watch?v=regular123",
            isShort = false,
            widthPx = 720,
            heightPx = 1280
        )
        val shortClipWithoutShortsUrl = DownloadedMedia(
            id = "dl_short_clip",
            songId = "local_clip_1",
            title = "مقطع قصير",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "2.1 MB",
            downloadedAt = 3_000L,
            durationFormatted = "0:45",
            localFilePath = "/tmp/short_clip.mp4",
            status = DownloadStatus.COMPLETED,
            sourceUrl = "file:///tmp/short_clip.mp4",
            isShort = false
        )
        val youtubeShortWithWideDimensions = DownloadedMedia(
            id = "dl_landscape_short",
            songId = "yt_land_1",
            title = "فيديو شورتس قصير",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "8.0 MB",
            downloadedAt = 2_000L,
            durationFormatted = "0:45",
            localFilePath = "/tmp/landscape_short.mp4",
            status = DownloadStatus.COMPLETED,
            sourceUrl = "https://www.youtube.com/shorts/land123",
            isShort = true,
            widthPx = 1280,
            heightPx = 720
        )
        val regularLongVideo = DownloadedMedia(
            id = "dl_long_vid",
            songId = "yt_long_1",
            title = "فيديو طويل عادي",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "22.0 MB",
            downloadedAt = 1_000L,
            durationFormatted = "5:30",
            localFilePath = "/tmp/long.mp4",
            status = DownloadStatus.COMPLETED,
            sourceUrl = "https://www.youtube.com/watch?v=long123",
            isShort = false,
            widthPx = 1920,
            heightPx = 1080
        )
        val shortAudioOnly = DownloadedMedia(
            id = "dl_short_audio",
            songId = "yt_aud_1",
            title = "مقطع صوتي قصير",
            downloadType = DownloadType.AUDIO_ONLY,
            fileSizeFormatted = "0.9 MB",
            downloadedAt = 5_000L,
            durationFormatted = "0:30",
            localFilePath = "/tmp/audio.m4a",
            status = DownloadStatus.COMPLETED,
            isShort = true
        )

        assertTrue(isDownloadedReelItem(portraitFromRegularWatch))
        assertTrue(isDownloadedReelItem(shortClipWithoutShortsUrl))
        assertTrue(isDownloadedReelItem(youtubeShortWithWideDimensions))
        assertFalse(isDownloadedReelItem(regularLongVideo))
        assertFalse(isDownloadedReelItem(shortAudioOnly))

        val builtPortraitSong = buildDownloadSong(portraitFromRegularWatch, emptyList())
        assertEquals(720, builtPortraitSong.widthPx)
        assertEquals(1280, builtPortraitSong.heightPx)
        assertTrue(builtPortraitSong.isPortraitVideo)
        assertTrue(builtPortraitSong.isShort)

        val builtShortSong = buildDownloadSong(youtubeShortWithWideDimensions, emptyList())
        assertEquals(1280, builtShortSong.widthPx)
        assertEquals(720, builtShortSong.heightPx)
        assertTrue(builtShortSong.isShort)
        assertTrue(builtShortSong.isPortraitVideo)

        val builtLongVideoSong = buildDownloadSong(regularLongVideo, emptyList())
        assertFalse(builtLongVideoSong.isShort)
        assertFalse(builtLongVideoSong.isPortraitVideo)
    }

    @Test
    fun downloadsScreen_strictlyIsolatesShortsIntoReelsNextToAvatar_andKeepsThemOutOfVideos() {
        val portraitCropped = DownloadedMedia(
            id = "dl_port_ui",
            songId = "studio_crop_1",
            title = "فيديو مقصوص بالطول",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "5.0 MB",
            downloadedAt = 4_000L,
            durationFormatted = "1:20",
            localFilePath = "/tmp/cropped_vertical.mp4",
            status = DownloadStatus.COMPLETED,
            sourceUrl = "file:///tmp/cropped_vertical.mp4",
            isShort = false,
            widthPx = 720,
            heightPx = 1280
        )
        val shortClip = DownloadedMedia(
            id = "dl_short_ui",
            songId = "local_short_ui",
            title = "مقطع قصير للشورتس",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "2.2 MB",
            downloadedAt = 3_000L,
            durationFormatted = "0:40",
            localFilePath = "/tmp/short_ui.mp4",
            status = DownloadStatus.COMPLETED,
            isShort = false
        )
        val ytShortWithWideDims = DownloadedMedia(
            id = "dl_yt_short_ui",
            songId = "yt_short_ui",
            title = "شورتس يوتيوب",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "3.4 MB",
            downloadedAt = 2_000L,
            durationFormatted = "0:35",
            localFilePath = "/tmp/yt_short_ui.mp4",
            status = DownloadStatus.COMPLETED,
            sourceUrl = "https://www.youtube.com/shorts/abc123xyz",
            isShort = true,
            widthPx = 1280,
            heightPx = 720
        )
        val landscapeVideo = DownloadedMedia(
            id = "dl_land_ui",
            songId = "yt_land_ui",
            title = "فيديو عرضي عادي",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "18.0 MB",
            downloadedAt = 1_000L,
            durationFormatted = "4:10",
            localFilePath = "/tmp/land_ui.mp4",
            status = DownloadStatus.COMPLETED,
            isShort = false,
            widthPx = 1280,
            heightPx = 720
        )

        var playedSong: Song? = null
        var playedQueue: List<Song> = emptyList()

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahmaRiadTheme {
                    DownloadsScreen(
                        downloads = listOf(portraitCropped, shortClip, ytShortWithWideDims, landscapeVideo),
                        selectedTopTab = 0,
                        isDownloadsGridView = false,
                        settings = AppSettings(libraryShowReels = false),
                        initialShowReels = false,
                        onPlayOffline = { playedSong = it },
                        onPlayOfflineWithQueue = { song, queue ->
                            playedSong = song
                            playedQueue = queue
                        },
                        onDeleteDownload = {},
                        onGoToHome = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // 1. In "الفيديو" section: ONLY the regular long video appears; ALL short/Shorts/portrait clips are isolated out
        composeRule.onNodeWithTag("download_list_card_dl_land_ui").assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_port_ui").assertDoesNotExist()
        composeRule.onNodeWithTag("download_list_card_dl_short_ui").assertDoesNotExist()
        composeRule.onNodeWithTag("download_list_card_dl_yt_short_ui").assertDoesNotExist()
        composeRule.onNodeWithTag("library_downloads_count").assertTextEquals("1")

        // 2. Tap "الريلزات" button next to the account avatar -> ALL short/Shorts/portrait clips appear, excluding long video
        composeRule.onNodeWithTag("library_filter_reels_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("download_list_card_dl_port_ui").assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_short_ui").assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_yt_short_ui").assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_land_ui").assertDoesNotExist()
        composeRule.onNodeWithTag("library_downloads_count").assertTextEquals("3")

        // 3. Tapping a clip in Reels emits a Shorts-ready Song and the 3-item Reels queue
        composeRule.onNodeWithTag("download_list_card_dl_port_ui").performClick()
        composeRule.waitForIdle()

        assertNotNull(playedSong)
        assertTrue(playedSong!!.isPortraitVideo)
        assertTrue(playedSong!!.isShort)
        assertEquals(720, playedSong!!.widthPx)
        assertEquals(1280, playedSong!!.heightPx)
        assertEquals(listOf("studio_crop_1", "local_short_ui", "yt_short_ui"), playedQueue.map { it.id })
    }
}
