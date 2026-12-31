package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.DownloadEngineManager
import com.example.data.DownloadForegroundService
import com.example.model.AppSettings
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.PlayerSuggestionFilter
import com.example.ui.components.PlayerSuggestionsEmptyState
import com.example.ui.components.PlayerSuggestionsFilterBar
import com.example.ui.components.filterPlayerSuggestions
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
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
class PlayerSuggestionsFilterAndDownloadStabilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSong(
        id: String,
        title: String,
        channelId: String = "UC_CH_A",
        channelHandle: String = "@channelA",
        composer: String = "قناة أ",
        category: SongCategory = SongCategory.LATEST,
        durationSeconds: Int = 240,
        isFeatured: Boolean = false,
        isNewRelease: Boolean = false,
        localFilePath: String? = null
    ): Song = Song(
        id = id,
        title = title,
        arabicTitle = title,
        category = category,
        durationSeconds = durationSeconds,
        durationFormatted = "4:00",
        youtubeVideoId = "yt_$id",
        channelId = channelId,
        channelHandle = channelHandle,
        composer = composer,
        isFeatured = isFeatured,
        isNewRelease = isNewRelease,
        localFilePath = localFilePath
    )

    @Test
    fun filterPlayerSuggestions_sameChannel_similar_forYou_downloaded_workAccurately() {
        val current = sampleSong(
            id = "cur",
            title = "أجمل قصيدة حسينية مؤثرة جدا",
            channelId = "UC_BASIM",
            channelHandle = "@bk",
            composer = "باسم الكربلائي",
            category = SongCategory.CONCERTS
        )
        val sameChannel1 = sampleSong(
            id = "same1",
            title = "إصدار محرم الجديد",
            channelId = "UC_BASIM",
            channelHandle = "@bk",
            composer = "باسم الكربلائي",
            category = SongCategory.LATEST
        )
        val sameChannelRemote = sampleSong(
            id = "same_remote",
            title = "مجلس كربلاء الكامل",
            channelId = "UC_BASIM",
            channelHandle = "@bk",
            composer = "باسم الكربلائي",
            category = SongCategory.LATEST
        )
        val similarOtherChannel = sampleSong(
            id = "sim1",
            title = "قصيدة حسينية مؤثرة ليلة العاشر",
            channelId = "UC_OTHER",
            channelHandle = "@other",
            composer = "قناة أخرى",
            category = SongCategory.CONCERTS
        )
        val subscribedForYou = sampleSong(
            id = "sub1",
            title = "نشيد هادئ مميز",
            channelId = "UC_SUBSCRIBED",
            channelHandle = "@favch",
            composer = "قناة مفضلة",
            category = SongCategory.MUSIC_VIDEO,
            isFeatured = true,
            isNewRelease = true
        )
        val dislikedItem = sampleSong(
            id = "bad1",
            title = "قصيدة حسينية مؤثرة غير مرغوبة",
            channelId = "UC_BASIM",
            channelHandle = "@bk",
            composer = "باسم الكربلائي",
            category = SongCategory.CONCERTS
        )
        val downloadedItem = sampleSong(
            id = "dl1",
            title = "فيديو منزّل بدون إنترنت",
            channelId = "UC_OFFLINE",
            composer = "التنزيلات",
            localFilePath = "/storage/emulated/0/Download/video_dl1.mp4"
        )

        val upNext = listOf(current, sameChannel1, similarOtherChannel, subscribedForYou, dislikedItem)

        // 1. ALL excludes current & disliked
        val allRes = filterPlayerSuggestions(
            filter = PlayerSuggestionFilter.ALL,
            currentSong = current,
            baseUpNextSongs = upNext,
            dislikedIds = setOf("bad1")
        )
        assertEquals(listOf("same1", "sim1", "sub1"), allRes.map { it.id })

        // 2. SAME_CHANNEL matches channel & merges remote extra songs while excluding disliked
        val sameRes = filterPlayerSuggestions(
            filter = PlayerSuggestionFilter.SAME_CHANNEL,
            currentSong = current,
            baseUpNextSongs = upNext,
            sameChannelExtraSongs = listOf(sameChannelRemote),
            dislikedIds = setOf("bad1")
        )
        assertTrue(sameRes.any { it.id == "same1" })
        assertTrue(sameRes.any { it.id == "same_remote" })
        assertFalse(sameRes.any { it.id == "sim1" })
        assertFalse(sameRes.any { it.id == "bad1" })

        // 3. SIMILAR ranks shared-keyword + same-category song at the very top
        val simRes = filterPlayerSuggestions(
            filter = PlayerSuggestionFilter.SIMILAR,
            currentSong = current,
            baseUpNextSongs = upNext,
            dislikedIds = setOf("bad1")
        )
        assertTrue(simRes.isNotEmpty())
        assertEquals("sim1", simRes.first().id)

        // 4. FOR_YOU prioritizes subscribed + featured + unwatched song first
        val forYouRes = filterPlayerSuggestions(
            filter = PlayerSuggestionFilter.FOR_YOU,
            currentSong = current,
            baseUpNextSongs = upNext,
            subscribedChannelKeys = setOf("UC_SUBSCRIBED"),
            recentPlayedSongIds = setOf("same1", "sim1"),
            dislikedIds = setOf("bad1")
        )
        assertEquals("sub1", forYouRes.first().id)
        assertFalse(forYouRes.any { it.id == "bad1" })

        // 5. DOWNLOADED returns only downloaded songs
        val dlRes = filterPlayerSuggestions(
            filter = PlayerSuggestionFilter.DOWNLOADED,
            currentSong = current,
            baseUpNextSongs = upNext,
            downloadedSongs = listOf(downloadedItem)
        )
        assertEquals(listOf("dl1"), dlRes.map { it.id })
    }

    @Test
    fun playerSuggestionsFilterBar_rendersAllRequestedFilters_andEmptyStateResetsFilter() {
        var selected by mutableStateOf(PlayerSuggestionFilter.ALL)

        composeRule.setContent {
            RahmaRiadTheme {
                val theme = LocalCustomTheme.current
                androidx.compose.foundation.layout.Column {
                    PlayerSuggestionsFilterBar(
                        selectedFilter = selected,
                        onSelectFilter = { selected = it },
                        currentChannelName = "باسم الكربلائي",
                        downloadedCount = 2,
                        customTheme = theme
                    )
                    if (selected == PlayerSuggestionFilter.DOWNLOADED) {
                        PlayerSuggestionsEmptyState(
                            selectedFilter = selected,
                            isLoading = false,
                            channelName = "باسم الكربلائي",
                            customTheme = theme,
                            onResetToAll = { selected = PlayerSuggestionFilter.ALL }
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("player_suggestions_filter_bar").assertIsDisplayed()
        composeRule.onNodeWithTag(PlayerSuggestionFilter.SAME_CHANNEL.testTag).assertIsDisplayed()
        composeRule.onNodeWithText("من باسم الكربلائي").assertIsDisplayed()

        val allTags = listOf(
            PlayerSuggestionFilter.ALL,
            PlayerSuggestionFilter.SAME_CHANNEL,
            PlayerSuggestionFilter.SIMILAR,
            PlayerSuggestionFilter.FOR_YOU,
            PlayerSuggestionFilter.DOWNLOADED
        )
        for (filter in allTags) {
            composeRule.onNodeWithTag("player_suggestions_filter_bar")
                .performScrollToNode(hasTestTag(filter.testTag))
            composeRule.onNodeWithTag(filter.testTag).assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            assertEquals(filter, selected)
        }

        // Empty state shown on DOWNLOADED and reset button switches back to ALL
        composeRule.onNodeWithTag("player_suggestions_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("player_suggestions_reset_filter_button").performClick()
        composeRule.waitForIdle()
        assertEquals(PlayerSuggestionFilter.ALL, selected)
    }

    @Test
    fun settingsManager_persistsSuggestionFilter_fpsPreference_highRefreshRate_andManualOnlyPip() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sm = com.example.data.SettingsManager(context)

        sm.updatePlayerSuggestionFilterKey(PlayerSuggestionFilter.DOWNLOADED.key)
        sm.updateVideoFrameRatePreference(com.example.model.VideoFrameRatePreference.STABLE_30)
        sm.updateHighRefreshRateUiEnabled(false)
        sm.updatePipAutoEnterEnabled(true)

        val reloaded = com.example.data.SettingsManager(context)
        assertEquals(
            PlayerSuggestionFilter.DOWNLOADED,
            PlayerSuggestionFilter.fromKey(reloaded.settings.value.playerSuggestionFilterKey)
        )
        assertEquals(
            com.example.model.VideoFrameRatePreference.STABLE_30,
            reloaded.settings.value.videoFrameRatePreference
        )
        assertFalse(reloaded.settings.value.highRefreshRateUiEnabled)
        assertFalse(reloaded.settings.value.pipAutoEnterEnabled)

        // Restore defaults
        reloaded.updateVideoFrameRatePreference(com.example.model.VideoFrameRatePreference.AUTO)
        reloaded.updateHighRefreshRateUiEnabled(true)
        reloaded.updatePlayerSuggestionFilterKey(PlayerSuggestionFilter.ALL.key)
    }

    @Test
    fun frameRatePreference_ranks30FpsVs60FpsStreamsCorrectly() {
        val candidates = listOf(
            com.example.data.remote.StreamFormatCandidate(
                url = "https://example.com/1080p60.mp4",
                heightPx = 1080,
                bitrateBps = 4_500_000L,
                mimeType = "video/mp4",
                codecHint = "avc1.64002a",
                fps = 60
            ),
            com.example.data.remote.StreamFormatCandidate(
                url = "https://example.com/1080p30.mp4",
                heightPx = 1080,
                bitrateBps = 2_400_000L,
                mimeType = "video/mp4",
                codecHint = "avc1.640028",
                fps = 30
            )
        )

        com.example.data.cache.DevicePerformanceProfile.setLiteModeEnabled(false)
        com.example.data.cache.DevicePerformanceProfile.setVideoFrameRatePreference(
            com.example.model.VideoFrameRatePreference.STABLE_30
        )
        val picked30 = com.example.data.remote.MediaStreamResolver.selectBestVideoCandidate(
            candidates = candidates,
            maxHeightPx = 1080
        )
        assertEquals(30, picked30?.fps)

        com.example.data.cache.DevicePerformanceProfile.setVideoFrameRatePreference(
            com.example.model.VideoFrameRatePreference.SMOOTH_60
        )
        val picked60 = com.example.data.remote.MediaStreamResolver.selectBestVideoCandidate(
            candidates = candidates,
            maxHeightPx = 1080
        )
        assertEquals(60, picked60?.fps)

        // Restore AUTO
        com.example.data.cache.DevicePerformanceProfile.setVideoFrameRatePreference(
            com.example.model.VideoFrameRatePreference.AUTO
        )
    }

    @Test
    fun localThumbnailGuards_rejectGenericNamesDurationMismatchAndBlankFrames() {
        assertTrue(com.example.data.DownloadedVideoRecognizer.isGenericNonCatalogFilename("VID_20250101_120000.mp4"))
        assertTrue(com.example.data.DownloadedVideoRecognizer.isGenericNonCatalogFilename("WhatsApp Video 2025-02-01"))
        assertTrue(com.example.data.DownloadedVideoRecognizer.isGenericNonCatalogFilename("video_1234"))
        assertFalse(
            com.example.data.DownloadedVideoRecognizer.isGenericNonCatalogFilename(
                "باسم الكربلائي - قصيدة محرم الجديدة"
            )
        )

        // Duration mismatch (>15s) must never fuzzy-match a wrong catalog video
        val catalogCandidate = com.example.data.RecognizedVideoCandidate(
            videoId = "yt_wrong_match_candidate",
            title = "قصيدة حسينية مؤثرة جدا",
            channelName = "قناة الاختبار",
            thumbnailUrl = "https://i.ytimg.com/vi/yt_wrong_match_candidate/hqdefault.jpg",
            durationFormatted = "5:00",
            durationSeconds = 300
        )
        val mismatch = com.example.data.DownloadedVideoRecognizer.findBestCandidateMatch(
            rawTitle = "قصيدة حسينية مؤثرة جدا",
            durationSec = 45,
            knownYoutubeId = "",
            candidates = listOf(catalogCandidate)
        )
        assertEquals(null, mismatch)

        // Informative frame richness must strongly prefer detailed frames over pitch-black transition frames
        val blackBmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        blackBmp.eraseColor(android.graphics.Color.BLACK)
        val richBmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                val color = if ((x + y) % 2 == 0) android.graphics.Color.rgb(220, 140, 50) else android.graphics.Color.rgb(40, 90, 180)
                richBmp.setPixel(x, y, color)
            }
        }
        val blackScore = com.example.data.local.LocalMediaThumbnailHelper.computeFrameVisualRichness(blackBmp)
        val richScore = com.example.data.local.LocalMediaThumbnailHelper.computeFrameVisualRichness(richBmp)
        assertTrue("Rich frame ($richScore) must score much higher than black frame ($blackScore)", richScore > blackScore + 30f)
        blackBmp.recycle()
        richBmp.recycle()
    }

    @Test
    fun downloadLifecycleHardening_stopIfIdleAndRetryRenewLinkDoNotCrash() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Calling stopIfIdle when no foreground service is active must be a safe no-op
        DownloadForegroundService.stopIfIdle(context)
        DownloadForegroundService.stopIfIdle(context)

        // Calling retryDownload(renewLink=true), pauseDownload, and cancelDownload on non-existent IDs must never throw
        DownloadEngineManager.retryDownload(
            context = context,
            downloadId = "non_existent_dl_renew_test",
            settings = AppSettings(),
            renewLink = true,
            restartFromBeginning = true
        )
        DownloadEngineManager.pauseDownload(context, "non_existent_dl_pause_test")
        DownloadEngineManager.cancelDownload(context, "non_existent_dl_cancel_test")
        assertTrue(true)
    }
}
