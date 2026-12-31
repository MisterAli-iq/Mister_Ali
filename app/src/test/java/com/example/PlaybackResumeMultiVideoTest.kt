package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsManager
import com.example.model.RahmaReel
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PlaybackResumeMultiVideoTest {

    private fun initTestFirebase(app: Application) {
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
    }

    private fun makeVideo(
        id: String,
        ytId: String = "",
        durationSec: Int = 300,
        localPath: String? = null
    ): Song = Song(
        id = id,
        title = "Video $id",
        arabicTitle = "فيديو $id",
        category = SongCategory.ALL,
        durationSeconds = durationSec,
        durationFormatted = "5:00",
        youtubeVideoId = ytId,
        externalUrl = localPath ?: if (ytId.isNotBlank()) "https://www.youtube.com/watch?v=$ytId" else null,
        localFilePath = localPath,
        mediaType = "VIDEO",
        isVideoAvailable = true
    )

    @Test
    fun switchingBetweenMultipleVideos_savesAndResumesEveryVideoNotJustFirst() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        initTestFirebase(app)
        val settingsManager = SettingsManager(app)
        settingsManager.resetToDefaults()
        settingsManager.updateRememberPosition(true)

        val vm = MainViewModel(app)
        val v1 = makeVideo(id = "vid_multi_1", ytId = "ytMulti0001")
        val v2 = makeVideo(id = "vid_multi_2", ytId = "ytMulti0002")
        val v3 = makeVideo(id = "vid_multi_3", ytId = "ytMulti0003")

        // Play video 1 -> seek to 45s
        vm.playSong(v1, expandPlayer = true)
        vm.seekTo(45)
        assertEquals(45, vm.playerState.value.currentPositionSeconds)

        // Switch directly to video 2 (without closing player) -> seek to 82s
        vm.playSong(v2, expandPlayer = true)
        assertEquals(0, vm.playerState.value.currentPositionSeconds)
        vm.seekTo(82)
        assertEquals(82, vm.playerState.value.currentPositionSeconds)

        // Switch directly to video 3 -> seek to 135s
        vm.playSong(v3, expandPlayer = true)
        assertEquals(0, vm.playerState.value.currentPositionSeconds)
        vm.seekTo(135)
        assertEquals(135, vm.playerState.value.currentPositionSeconds)

        // Switch back to video 2 -> MUST resume at 82s (not just first video!)
        vm.playSong(v2, expandPlayer = true)
        assertEquals(82, vm.playerState.value.currentPositionSeconds)

        // Switch back to video 3 -> MUST resume at 135s
        vm.playSong(v3, expandPlayer = true)
        assertEquals(135, vm.playerState.value.currentPositionSeconds)

        // Switch back to video 1 -> MUST resume at 45s
        vm.playSong(v1, expandPlayer = true)
        assertEquals(45, vm.playerState.value.currentPositionSeconds)
    }

    @Test
    fun localAndReelVideos_resumeByMediaUriAcrossDifferentIdsAndScreens() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        initTestFirebase(app)
        val settingsManager = SettingsManager(app)
        settingsManager.resetToDefaults()
        settingsManager.updateRememberPosition(true)

        val vm = MainViewModel(app)
        val sharedPath = "/storage/emulated/0/Download/MrTubi/Video/sample_clip_multi.mp4"
        val asDownload = makeVideo(id = "dl_clip_99", localPath = sharedPath, durationSec = 240)
        val asLocalFile = makeVideo(id = "local_clip_99", localPath = sharedPath, durationSec = 240)

        vm.playSong(asDownload, expandPlayer = true)
        vm.seekTo(67)

        // Switching away and reopening the same physical file from Local Files (different song.id) must resume at 67s
        val another = makeVideo(id = "vid_other_99", ytId = "ytOther0099")
        vm.playSong(another, expandPlayer = true)
        vm.playSong(asLocalFile, expandPlayer = true)
        assertEquals(67, vm.playerState.value.currentPositionSeconds)

        // Verify Shorts/Reels multi-video position saving & restoring works for every reel
        val reel1 = RahmaReel(id = "reel_a", title = "Reel A", sourceUrl = "https://www.youtube.com/shorts/rA111111111", youtubeVideoId = "rA111111111", durationSeconds = 60)
        val reel2 = RahmaReel(id = "reel_b", title = "Reel B", sourceUrl = "https://www.youtube.com/shorts/rB222222222", youtubeVideoId = "rB222222222", durationSeconds = 90)
        vm.saveReelPlaybackPosition(reel1, positionMs = 22_000L, durationMs = 60_000L)
        vm.saveReelPlaybackPosition(reel2, positionMs = 41_000L, durationMs = 90_000L)

        assertEquals(22_000L, vm.getSavedPlaybackPositionMs(reel1.id, reel1.youtubeVideoId, reel1.sourceUrl, reel1.durationSeconds))
        assertEquals(41_000L, vm.getSavedPlaybackPositionMs(reel2.id, reel2.youtubeVideoId, reel2.sourceUrl, reel2.durationSeconds))
    }

    @Test
    fun disablingRememberPlaybackPosition_startsAllVideosAtZero_andReEnablingResumesAll() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        initTestFirebase(app)
        val settingsManager = SettingsManager(app)
        settingsManager.resetToDefaults()
        settingsManager.updateRememberPosition(true)

        val vm = MainViewModel(app)
        val v1 = makeVideo(id = "vid_toggle_1", ytId = "ytTog000001")
        val v2 = makeVideo(id = "vid_toggle_2", ytId = "ytTog000002")

        vm.playSong(v1, expandPlayer = true)
        vm.seekTo(50)
        vm.playSong(v2, expandPlayer = true)
        vm.seekTo(95)

        // Disable resume -> both v1 and v2 start at 0
        vm.updateRememberPosition(false)
        vm.playSong(v1, expandPlayer = true)
        assertEquals(0, vm.playerState.value.currentPositionSeconds)
        vm.playSong(v2, expandPlayer = true)
        assertEquals(0, vm.playerState.value.currentPositionSeconds)

        // Re-enable resume -> both v1 and v2 resume at their saved positions
        vm.updateRememberPosition(true)
        vm.playSong(v1, expandPlayer = true)
        assertEquals(50, vm.playerState.value.currentPositionSeconds)
        vm.playSong(v2, expandPlayer = true)
        assertEquals(95, vm.playerState.value.currentPositionSeconds)
    }
}
