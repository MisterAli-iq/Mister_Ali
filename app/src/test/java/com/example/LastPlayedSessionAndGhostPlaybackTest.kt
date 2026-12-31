package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsManager
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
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
@Config(sdk = [34])
class LastPlayedSessionAndGhostPlaybackTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSong(id: String = "yt_last_1", ytId: String = "abc123XYZ99") = Song(
        id = id,
        title = "Last Played Video",
        arabicTitle = "آخر فيديو تم تشغيله",
        category = SongCategory.LATEST,
        durationSeconds = 245,
        durationFormatted = "4:05",
        viewsCount = "500K",
        youtubeVideoId = ytId,
        externalUrl = "https://www.youtube.com/watch?v=$ytId",
        thumbnailUrl = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
        sourcePlatform = "YouTube",
        channelHandle = "@TestChannel"
    )

    @Test
    fun settingsManager_persistsAndRestoresRunningBeforeExitSnapshot() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = SettingsManager(context)
        val song = sampleSong()

        manager.saveLastPlayedSession(
            song = song,
            positionSeconds = 92,
            wasRunningBeforeExit = true,
            commitImmediately = true
        )

        val reloaded = SettingsManager(context).loadLastPlayedSession()
        assertNotNull(reloaded)
        assertEquals(song.id, reloaded!!.song.id)
        assertEquals(song.youtubeVideoId, reloaded.song.youtubeVideoId)
        assertEquals(song.arabicTitle, reloaded.song.arabicTitle)
        assertEquals(92, reloaded.positionSeconds)
        assertTrue(reloaded.wasRunningBeforeExit)
    }

    @Test
    fun settingsManager_persistsStoppedBeforeExitSnapshotForHighlight() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = SettingsManager(context)
        val song = sampleSong(id = "yt_stopped_2", ytId = "stop9876543")

        manager.saveLastPlayedSession(
            song = song,
            positionSeconds = 40,
            wasRunningBeforeExit = false,
            commitImmediately = true
        )

        val reloaded = SettingsManager(context).loadLastPlayedSession()
        assertNotNull(reloaded)
        assertEquals(song.id, reloaded!!.song.id)
        assertEquals(40, reloaded.positionSeconds)
        assertFalse(reloaded.wasRunningBeforeExit)
    }

    @Test
    fun homeScreen_showsResumeLastVideoTriangleFabAndTriggersCallback() {
        val song = sampleSong()
        var resumeClicked = false

        composeRule.setContent {
            RahmaRiadTheme {
                HomeScreen(
                    allSongs = listOf(song),
                    songs = listOf(song),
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
                    highlightedLastPlayedSongId = song.id,
                    highlightedLastPlayedVideoId = song.youtubeVideoId,
                    hasResumeLastVideo = true,
                    hasMiniPlayerVisible = false,
                    onResumeLastPlayedVideo = { resumeClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("home_resume_last_fab").assertIsDisplayed().performClick()
        assertTrue(resumeClicked)
        composeRule.onNodeWithTag("video_card_${song.id}").assertIsDisplayed()
    }

    @Test
    fun libraryDownloadsScreen_showsResumeLastVideoTriangleFabAndTriggersCallback() {
        val song = sampleSong(id = "dl_song_1", ytId = "dlVid123456")
        val download = DownloadedMedia(
            id = "dl_1",
            songId = song.id,
            title = song.arabicTitle,
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "14 MB",
            downloadedAt = System.currentTimeMillis(),
            durationFormatted = song.durationFormatted,
            localFilePath = "/tmp/sample.mp4",
            status = DownloadStatus.COMPLETED,
            progressPercent = 100,
            youtubeVideoId = song.youtubeVideoId
        )
        var resumeClicked = false

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = listOf(download),
                    allSongs = listOf(song),
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onGoToHome = {},
                    highlightedLastPlayedSongId = song.id,
                    highlightedLastPlayedVideoId = song.youtubeVideoId,
                    hasResumeLastVideo = true,
                    hasMiniPlayerVisible = false,
                    onResumeLastPlayedVideo = { resumeClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("library_resume_last_fab").assertIsDisplayed().performClick()
        assertTrue(resumeClicked)
        composeRule.onNodeWithTag("download_grid_card_${download.id}").assertIsDisplayed()
    }

    @Test
    fun openCurrentlyPlayingInPlayer_onlyExpandsPlayerWithoutAlteringProgressOrPlayback() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val manager = SettingsManager(app)
        val song = sampleSong(id = "yt_notif_92", ytId = "notifVid9200")
        manager.saveLastPlayedSession(
            song = song,
            positionSeconds = 92,
            wasRunningBeforeExit = true,
            commitImmediately = true
        )

        val viewModel = com.example.ui.viewmodel.MainViewModel(app)
        val before = viewModel.playerState.value
        assertEquals(song.id, before.currentSong?.id)
        assertEquals(92, before.currentPositionSeconds)
        assertFalse(before.isExpanded)

        viewModel.openCurrentlyPlayingInPlayer()

        val after = viewModel.playerState.value
        assertTrue(after.isExpanded)
        assertEquals(song.id, after.currentSong?.id)
        assertEquals(92, after.currentPositionSeconds)
        assertEquals(before.durationSeconds, after.durationSeconds)
        assertEquals(before.isPlaying, after.isPlaying)
        assertFalse(after.isResolvingStream)
    }
}

