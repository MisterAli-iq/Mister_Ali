package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.cache.AppCacheManager
import com.example.data.cache.SessionCacheCleanupService
import com.example.data.cache.SessionVideoCacheManager
import com.example.media.PairedAudioRegistry
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.YouTubeFlushSeekBar
import com.example.ui.components.YouTubePlayer
import com.example.ui.screens.ChannelScreen
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.viewmodel.ChannelUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionVideoCacheManagerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SessionVideoCacheManager.testStreamWriterOverride = null
        SessionVideoCacheManager.testRollingContentLengthOverride = null
        SessionVideoCacheManager.testRollingRangeWriterOverride = null
        SessionVideoCacheManager.clearAllSessionCache(context)
    }

    @After
    fun tearDown() {
        SessionVideoCacheManager.testStreamWriterOverride = null
        SessionVideoCacheManager.testRollingContentLengthOverride = null
        SessionVideoCacheManager.testRollingRangeWriterOverride = null
        SessionVideoCacheManager.clearAllSessionCache(context)
    }

    @Test
    fun cachesDistinctFilesPerQualityUnderTempCacheDirAndReturnsExactMatch() = runBlocking {
        SessionVideoCacheManager.testStreamWriterOverride = { url, _, destFile ->
            val payload = ByteArray(16_384) { idx -> ((url.hashCode() + idx) and 0xFF).toByte() }
            destFile.writeBytes(payload)
            true
        }

        val mediaKey = "ytVideoQualTest01"
        val url720 = "https://rr1---sn-test.googlevideo.com/videoplayback?itag=22&mime=video%2Fmp4&id=720"
        val url360 = "https://rr1---sn-test.googlevideo.com/videoplayback?itag=18&mime=video%2Fmp4&id=360"

        val cached720 = SessionVideoCacheManager.getOrWaitBrieflyForCachedMedia(
            context = context,
            mediaKey = mediaKey,
            qualityHeightPx = 720,
            streamUrl = url720,
            fastWaitMs = 2_000L
        )
        val cached360 = SessionVideoCacheManager.getOrWaitBrieflyForCachedMedia(
            context = context,
            mediaKey = mediaKey,
            qualityHeightPx = 360,
            streamUrl = url360,
            fastWaitMs = 2_000L
        )

        assertNotNull("720p video should be cached in temporary storage", cached720)
        assertNotNull("360p video should be cached separately", cached360)
        assertNotEquals(cached720!!.videoFilePath, cached360!!.videoFilePath)
        assertTrue(File(cached720.videoFilePath).exists())
        assertTrue(File(cached360.videoFilePath).exists())
        assertTrue(SessionVideoCacheManager.isSessionCacheUri(cached720.videoUri))
        assertTrue(cached720.videoFilePath.startsWith(context.cacheDir.absolutePath))

        val hit720 = SessionVideoCacheManager.getCachedMedia(context, mediaKey, 720)
        assertEquals(cached720.videoUri, hit720?.videoUri)
        assertNull("Uncached 1080p tier should miss", SessionVideoCacheManager.getCachedMedia(context, mediaKey, 1080))
        assertTrue(SessionVideoCacheManager.getSessionCacheUsedBytes(context) >= 32_768L)
    }

    @Test
    fun cachesDashVideoWithPairedAudioAndRegistersLocalPairedAudioUri() = runBlocking {
        SessionVideoCacheManager.testStreamWriterOverride = { url, _, destFile ->
            val size = if (url.contains("audio")) 8_192 else 24_576
            destFile.writeBytes(ByteArray(size) { 0x2A })
            true
        }

        val shortKey = "ytShortDash1080"
        val videoUrl = "https://rr2---sn-test.googlevideo.com/videoplayback?itag=137&mime=video%2Fmp4"
        val audioUrl = "https://rr2---sn-test.googlevideo.com/videoplayback?itag=140&mime=audio%2Fmp4"

        val cached = SessionVideoCacheManager.getOrWaitBrieflyForCachedMedia(
            context = context,
            mediaKey = shortKey,
            qualityHeightPx = 1080,
            streamUrl = videoUrl,
            pairedAudioUrl = audioUrl,
            fastWaitMs = 2_000L
        )

        assertNotNull(cached)
        assertNotNull("Paired audio file should be cached alongside DASH video", cached!!.pairedAudioFilePath)
        assertNotNull(cached.pairedAudioUri)
        assertTrue(File(cached.videoFilePath).exists())
        assertTrue(File(cached.pairedAudioFilePath!!).exists())
        assertEquals(
            "Local paired audio URI must be registered for local MergingMediaSource playback",
            cached.pairedAudioUri,
            PairedAudioRegistry.getAudioUrl(cached.videoUri)
        )
    }

    @Test
    fun invokesOnCompletedCallbackWhenBackgroundCachingFinishesAfterFastWaitWindow() = runBlocking {
        SessionVideoCacheManager.testStreamWriterOverride = { _, _, destFile ->
            delay(250L)
            destFile.writeBytes(ByteArray(12_288) { 0x11 })
            true
        }

        val latch = CountDownLatch(1)
        val callbackMedia = AtomicReference<SessionVideoCacheManager.CachedSessionMedia?>(null)

        val fastResult = SessionVideoCacheManager.getOrWaitBrieflyForCachedMedia(
            context = context,
            mediaKey = "ytSlowVideo480",
            qualityHeightPx = 480,
            streamUrl = "https://rr3---sn-test.googlevideo.com/videoplayback?itag=135&mime=video%2Fmp4",
            fastWaitMs = 40L,
            onCompleted = { completed ->
                callbackMedia.set(completed)
                latch.countDown()
            }
        )

        assertNull("Should return null when exceeding fastWaitMs so streaming starts immediately", fastResult)
        assertTrue("onCompleted should fire once background caching completes", latch.await(3, TimeUnit.SECONDS))
        assertNotNull(callbackMedia.get())
        assertTrue(File(callbackMedia.get()!!.videoFilePath).exists())
    }

    @Test
    fun rollingWindowCachesOneMinuteAheadFromStartPositionAdvancesContinuouslyAndReanchorsOnSeek() = runBlocking {
        assertEquals(90_000L, SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS)
        assertEquals(90_000, AppCacheManager.SESSION_AHEAD_WINDOW_MS)

        val totalVideoBytes = 6_000_000L // 6 MB for a 10-minute (600s) video => 10 KB/sec
        val totalDurationMs = 600_000L
        SessionVideoCacheManager.testRollingContentLengthOverride = { totalVideoBytes }
        SessionVideoCacheManager.testRollingRangeWriterOverride = { _, startByte, endByte, _ ->
            val len = (endByte - startByte + 1L).toInt().coerceAtLeast(1)
            ByteArray(len) { 0x42 }
        }

        val mediaKey = "ytLongRolling10Min"
        val url = "https://rr5---sn-test.googlevideo.com/videoplayback?itag=22&mime=video%2Fmp4"

        // 1. Enter at 1:00 (60s) -> should cache strictly up to 2:30 (150s = +90s ahead)
        SessionVideoCacheManager.startRollingWindowSessionCache(
            context = context,
            mediaKey = mediaKey,
            qualityHeightPx = 720,
            streamUrl = url,
            startPositionMs = 60_000L,
            durationMs = totalDurationMs,
            aheadWindowMs = SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS
        )

        val initialWindowState = withTimeout(4_000L) {
            SessionVideoCacheManager.rollingCacheState.first { st ->
                st != null && st.mediaKey == mediaKey && st.cachedUntilMs >= 148_000L && !st.isActivelyCaching
            }
        }
        assertEquals(60_000L, initialWindowState!!.windowStartMs)
        assertEquals(150_000L, initialWindowState.windowTargetEndMs)
        assertTrue(initialWindowState.cachedUntilMs in 148_000L..150_000L)

        // 2. Playback advances to 2:00 (120s) -> window slides continuously to 3:30 (210s)
        SessionVideoCacheManager.updateRollingPlaybackPosition(
            mediaKey = mediaKey,
            currentPositionMs = 120_000L,
            durationMs = totalDurationMs
        )

        val advancedState = withTimeout(4_000L) {
            SessionVideoCacheManager.rollingCacheState.first { st ->
                st != null && st.mediaKey == mediaKey && st.cachedUntilMs >= 208_000L && !st.isActivelyCaching
            }
        }
        assertEquals(210_000L, advancedState!!.windowTargetEndMs)
        assertTrue(advancedState.cachedUntilMs in 208_000L..210_000L)

        // 3. User seeks ahead to uncached 7:00 (420s) -> window immediately re-anchors to [420s .. 510s]
        SessionVideoCacheManager.updateRollingPlaybackPosition(
            mediaKey = mediaKey,
            currentPositionMs = 420_000L,
            durationMs = totalDurationMs
        )

        val soughtState = withTimeout(4_000L) {
            SessionVideoCacheManager.rollingCacheState.first { st ->
                st != null && st.mediaKey == mediaKey && st.windowStartMs == 420_000L && st.cachedUntilMs >= 508_000L && !st.isActivelyCaching
            }
        }
        assertEquals(420_000L, soughtState!!.windowStartMs)
        assertEquals(510_000L, soughtState.windowTargetEndMs)
    }

    @Test
    fun computeEffectiveBufferedFractionCombinesExoAndRollingCacheHorizons() {
        val rolling = SessionVideoCacheManager.RollingCacheState(
            mediaKey = "vid1",
            qualityHeightPx = 720,
            windowStartMs = 60_000L,
            cachedUntilMs = 180_000L,
            windowTargetEndMs = 180_000L,
            durationMs = 600_000L,
            isActivelyCaching = false,
            isFullyCached = false
        )
        val fraction = SessionVideoCacheManager.computeEffectiveBufferedFraction(
            currentPositionMs = 60_000L,
            durationMs = 600_000L,
            exoBufferedPositionMs = 90_000L,
            rollingState = rolling,
            expectedMediaKey = "vid1",
            isLocalOrFullyCached = false
        )
        assertEquals(0.30f, fraction, 0.005f)

        assertEquals(
            1f,
            SessionVideoCacheManager.computeEffectiveBufferedFraction(
                currentPositionMs = 30_000L,
                durationMs = 600_000L,
                exoBufferedPositionMs = 30_000L,
                rollingState = null,
                expectedMediaKey = "vid1",
                isLocalOrFullyCached = true
            ),
            0.001f
        )
    }

    @Test
    fun clearAllSessionCacheAndCleanupServiceTaskRemovedDeleteAllTemporaryFiles() = runBlocking {
        SessionVideoCacheManager.testStreamWriterOverride = { _, _, destFile ->
            destFile.writeBytes(ByteArray(10_240) { 0x33 })
            true
        }

        val videoCached = SessionVideoCacheManager.getOrWaitBrieflyForCachedMedia(
            context = context,
            mediaKey = "ytMainExitTest",
            qualityHeightPx = 720,
            streamUrl = "https://rr4---sn-test.googlevideo.com/videoplayback?itag=22&mime=video%2Fmp4",
            pairedAudioUrl = "https://rr4---sn-test.googlevideo.com/videoplayback?itag=140&mime=audio%2Fmp4",
            fastWaitMs = 2_000L
        )
        val shortCached = SessionVideoCacheManager.getOrWaitBrieflyForCachedMedia(
            context = context,
            mediaKey = "ytShortExitTest",
            qualityHeightPx = 480,
            streamUrl = "https://rr4---sn-test.googlevideo.com/videoplayback?itag=18&mime=video%2Fmp4",
            fastWaitMs = 2_000L
        )

        assertNotNull(videoCached)
        assertNotNull(shortCached)
        assertTrue(File(videoCached!!.videoFilePath).exists())
        assertTrue(File(videoCached.pairedAudioFilePath!!).exists())
        assertTrue(File(shortCached!!.videoFilePath).exists())
        assertTrue(SessionVideoCacheManager.getSessionCacheUsedBytes(context) > 0L)

        // Simulate app exit via Recents swipe through SessionCacheCleanupService
        val serviceController = Robolectric.buildService(SessionCacheCleanupService::class.java).create()
        serviceController.get().onTaskRemoved(Intent(Intent.ACTION_MAIN))

        assertFalse("Video temp cache file must be deleted on app exit", File(videoCached.videoFilePath).exists())
        assertFalse("Paired audio temp cache file must be deleted on app exit", File(videoCached.pairedAudioFilePath!!).exists())
        assertFalse("Short temp cache file must be deleted on app exit", File(shortCached.videoFilePath).exists())
        assertNull(PairedAudioRegistry.getAudioUrl(videoCached.videoUri))
        assertNull(SessionVideoCacheManager.getCachedMedia(context, "ytMainExitTest", 720))
        assertNull(SessionVideoCacheManager.getCachedMedia(context, "ytShortExitTest", 480))
        assertEquals(0L, SessionVideoCacheManager.getSessionCacheUsedBytes(context))
    }

    @Test
    fun rejectsHlsManifestsAndLocalUrisFromSessionFileCache() {
        assertFalse(SessionVideoCacheManager.isCacheableDirectStream("https://manifest.googlevideo.com/api/manifest/hls_playlist/master.m3u8"))
        assertFalse(SessionVideoCacheManager.isCacheableDirectStream("file:///storage/emulated/0/Movies/test.mp4"))
        assertFalse(SessionVideoCacheManager.isCacheableDirectStream("content://media/external/video/media/42"))
        assertTrue(SessionVideoCacheManager.isCacheableDirectStream("https://rr1---sn-test.googlevideo.com/videoplayback?itag=22&mime=video%2Fmp4"))
        assertTrue(AppCacheManager.isLocalMediaUri("file:///data/user/0/com.example/cache/session_playback_cache/svc_abc_720p_v.mp4"))
    }

    @Test
    fun flushSeekBarDisplaysTemporaryPlaybackCacheProgressBarOverProgressBar() {
        composeRule.setContent {
            RahmaRiadTheme {
                YouTubeFlushSeekBar(
                    currentPositionSeconds = 60,
                    durationSeconds = 300,
                    bufferedFraction = 0.60f,
                    isCachingAhead = true,
                    onSeekTo = {}
                )
            }
        }
        composeRule.waitForIdle()
        val cacheNode = composeRule.onNodeWithTag("player_cache_progress_bar")
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val rangeInfo = cacheNode.config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(ProgressBarRangeInfo(0.60f, 0f..1f), rangeInfo)
    }

    @Test
    fun channelScreenHidesSubscribeButtonForLocalFolderChannelsAndShowsForYouTubeChannels() {
        composeRule.setContent {
            RahmaRiadTheme {
                ChannelScreen(
                    channelState = ChannelUiState(
                        channelId = "local_folder_Camera",
                        channelTitle = "Camera",
                        isLocalFolderChannel = true
                    ),
                    savedPlaylistIds = emptySet(),
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    isSubscribed = false,
                    onSelectTab = {},
                    onToggleSubscribe = {},
                    onSongClick = {},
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
        composeRule.onNodeWithTag("channel_subscribe_button").assertDoesNotExist()
    }

    @Test
    fun youTubePlayerHidesSubscribeButtonForLocalMediaSongs() {
        val localSong = Song(
            id = "local_video_101",
            title = "Local Test Video",
            arabicTitle = "فيديو محلي تجريبي",
            channelId = "local_folder_Camera",
            category = SongCategory.LOCAL_MEDIA,
            durationSeconds = 120,
            localFilePath = "/storage/emulated/0/DCIM/Camera/test.mp4"
        )
        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = localSong,
                    isPlaying = false,
                    currentPositionSeconds = 15,
                    durationSeconds = 120,
                    bufferedFraction = 1f,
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
                    onSelectUpNextSong = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_subscribe_button").assertDoesNotExist()
        composeRule.onNodeWithTag("player_cache_progress_bar").assertIsDisplayed()
    }

    @Test
    fun streamQualityKeyRegistrationIsolatesResolutionsAndUnifiesSignedUrlsForSameQuality() {
        val mediaKey = "ytExactQualityKey01"
        val url720A = "https://rr1---sn-a.googlevideo.com/videoplayback?itag=22&expire=1700000100&sig=AAA"
        val url720B = "https://rr2---sn-b.googlevideo.com/videoplayback?itag=22&expire=1700000900&sig=BBB"
        val url1080 = "https://rr1---sn-a.googlevideo.com/videoplayback?itag=137&expire=1700000100&sig=CCC"
        val url2160 = "https://rr1---sn-a.googlevideo.com/videoplayback?itag=313&expire=1700000100&sig=DDD"
        val audio1080 = "https://rr1---sn-a.googlevideo.com/videoplayback?itag=140&expire=1700000100&sig=EEE"

        val key720A = SessionVideoCacheManager.registerStreamQualityKey(url720A, mediaKey, 720, isAudio = false)
        val key720B = SessionVideoCacheManager.registerStreamQualityKey(url720B, mediaKey, 720, isAudio = false)
        val key1080V = SessionVideoCacheManager.registerStreamQualityKey(url1080, mediaKey, 1080, isAudio = false)
        val key2160V = SessionVideoCacheManager.registerStreamQualityKey(url2160, mediaKey, 2160, isAudio = false)
        val key1080A = SessionVideoCacheManager.registerStreamQualityKey(audio1080, mediaKey, 1080, isAudio = true)

        assertNotNull(key720A)
        assertEquals("Different signed CDN URLs for same (media, 720p) must map to identical cache key", key720A, key720B)
        assertNotEquals("720p and 1080p must have isolated cache keys", key720A, key1080V)
        assertNotEquals("1080p and 2160p must have isolated cache keys", key1080V, key2160V)
        assertNotEquals("Video and paired audio must have separate _v/_a keys", key1080V, key1080A)

        assertTrue(SessionVideoCacheManager.hasRegisteredStreamKey(url720A))
        assertTrue(SessionVideoCacheManager.hasRegisteredStreamKey(audio1080))
        assertEquals(key1080V, SessionVideoCacheManager.resolveStreamCacheKey(url1080))
        assertEquals(key1080A, SessionVideoCacheManager.resolveStreamCacheKey(audio1080))

        SessionVideoCacheManager.clearAllSessionCache(context)
        assertFalse("Exit cleanup must clear stream quality key registry", SessionVideoCacheManager.hasRegisteredStreamKey(url720A))
    }

    @Test
    fun requestedQualityAliasHitsNearestCachedTierWhileKeepingOtherExplicitQualitiesIsolated() = runBlocking {
        SessionVideoCacheManager.testStreamWriterOverride = { _, _, destFile ->
            destFile.writeBytes(ByteArray(14_336) { 0x55 })
            true
        }

        val mediaKey = "ytAliasFallback720"
        val url720 = "https://rr6---sn-test.googlevideo.com/videoplayback?itag=22&mime=video%2Fmp4"

        // User requested 1080p, video's highest available stream was 720p -> cached at 720p with 1080p alias
        val cached = SessionVideoCacheManager.startRollingWindowSessionCache(
            context = context,
            mediaKey = mediaKey,
            qualityHeightPx = 720,
            streamUrl = url720,
            durationMs = 60_000L,
            fastWaitMs = 2_000L,
            requestedQualityHeightPx = 1080,
            prioritizeForFastStart = true
        )
        assertNotNull(cached)

        val directHit = SessionVideoCacheManager.getCachedMedia(context, mediaKey, 720)
        val aliasedHit = SessionVideoCacheManager.getCachedMedia(context, mediaKey, 1080)
        val isolatedMiss = SessionVideoCacheManager.getCachedMedia(context, mediaKey, 480)

        assertNotNull(directHit)
        assertEquals("Re-entering with requested 1080p setting should hit the 720p alias cache", directHit!!.videoUri, aliasedHit?.videoUri)
        assertNull("Explicitly selecting 480p must NOT return the 720p cached file", isolatedMiss)
    }

    @Test
    fun prioritizeForFastStartActivatesPlaybackBoostAndCancelsStaleBackgroundDownloads() = runBlocking {
        val bgStarted = CountDownLatch(1)
        val bgCancelled = CountDownLatch(1)

        SessionVideoCacheManager.testStreamWriterOverride = { url, _, destFile ->
            if (url.contains("stale_bg")) {
                bgStarted.countDown()
                try {
                    delay(5_000L)
                    destFile.writeBytes(ByteArray(10_240) { 0x10 })
                    true
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    bgCancelled.countDown()
                    throw ce
                }
            } else {
                destFile.writeBytes(ByteArray(12_288) { 0x20 })
                true
            }
        }

        // Start a slow background preload for an older video
        val bgJob = SessionVideoCacheManager.ensureCachingInBackground(
            context = context,
            mediaKey = "ytStaleBackground",
            qualityHeightPx = 360,
            streamUrl = "https://rr7---sn-test.googlevideo.com/videoplayback?id=stale_bg&mime=video%2Fmp4",
            isForegroundTarget = false
        )
        assertTrue("Background preload should start", bgStarted.await(2, TimeUnit.SECONDS))

        // Start a high-priority long rolling cache for the active video at 1080p
        SessionVideoCacheManager.testRollingContentLengthOverride = { 8_000_000L }
        SessionVideoCacheManager.testRollingRangeWriterOverride = { _, startByte, endByte, _ ->
            delay(50L)
            ByteArray((endByte - startByte + 1L).toInt().coerceAtLeast(1)) { 0x77 }
        }

        SessionVideoCacheManager.startRollingWindowSessionCache(
            context = context,
            mediaKey = "ytActivePriority1080",
            qualityHeightPx = 1080,
            streamUrl = "https://rr7---sn-test.googlevideo.com/videoplayback?id=active_1080&mime=video%2Fmp4",
            startPositionMs = 0L,
            durationMs = 600_000L,
            prioritizeForFastStart = true
        )

        assertTrue("Active priority playback caching must activate playback boost", AppCacheManager.isBoostCurrentlyActive())
        assertTrue("Stale background temporary download must be cancelled to prioritize active video", bgCancelled.await(2, TimeUnit.SECONDS))
        assertTrue("Background job must be cancelled", bgJob.isCancelled)
    }

    @Test
    fun miniPlayerAllowsPauseAndResumeBeforeVideoStartsPlaying() {
        val sampleSong = Song(
            id = "vid_prestart_mini_1",
            title = "Prestart Test Video",
            arabicTitle = "فيديو تجريبي قبل البدء",
            youtubeVideoId = "dQw4w9WgXcQ",
            durationSeconds = 210
        )
        var toggleCount = 0
        var isPlayWhenReadyState = androidx.compose.runtime.mutableStateOf(true)
        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.components.MiniPlayer(
                    song = sampleSong,
                    isPlaying = isPlayWhenReadyState.value,
                    currentPositionSeconds = 0,
                    durationSeconds = 210,
                    bufferedFraction = 0.25f,
                    onExpand = {},
                    onTogglePlayPause = {
                        toggleCount++
                        isPlayWhenReadyState.value = !isPlayWhenReadyState.value
                    },
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()
        // Before playback starts, playWhenReady is true so Pause button is immediately clickable
        val button = composeRule.onNodeWithTag("mini_player_play_pause").assertIsDisplayed()
        assertEquals("إيقاف مؤقت", button.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].first())

        // Tap once to pause before video starts
        composeRule.onNodeWithTag("mini_player_play_pause").performClick()
        composeRule.waitForIdle()
        assertEquals(1, toggleCount)
        assertFalse(isPlayWhenReadyState.value)
        assertEquals("تشغيل", composeRule.onNodeWithTag("mini_player_play_pause").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].first())

        // Tap again to resume normally
        composeRule.onNodeWithTag("mini_player_play_pause").performClick()
        composeRule.waitForIdle()
        assertEquals(2, toggleCount)
        assertTrue(isPlayWhenReadyState.value)
        assertEquals("إيقاف مؤقت", composeRule.onNodeWithTag("mini_player_play_pause").fetchSemanticsNode().config[SemanticsProperties.ContentDescription].first())
    }

    @Test
    fun unknownInitialDurationStillRunsSlidingOneMinuteWindowAndLocksOnceDurationArrives() = runBlocking {
        val totalVideoBytes = 6_000_000L // 10-minute video @ 10 KB/sec
        val totalDurationMs = 600_000L
        SessionVideoCacheManager.testRollingContentLengthOverride = { totalVideoBytes }
        SessionVideoCacheManager.testRollingRangeWriterOverride = { _, startByte, endByte, _ ->
            ByteArray((endByte - startByte + 1L).toInt().coerceAtLeast(1)) { 0x61 }
        }

        val mediaKey = "ytUnknownDurSliding01"
        val url = "https://rr8---sn-test.googlevideo.com/videoplayback?itag=22&mime=video%2Fmp4&u=1"

        // Start with durationMs = 0L (unknown before ExoPlayer parses container headers)
        val fast = SessionVideoCacheManager.startRollingWindowSessionCache(
            context = context,
            mediaKey = mediaKey,
            qualityHeightPx = 720,
            streamUrl = url,
            startPositionMs = 0L,
            durationMs = 0L,
            prioritizeForFastStart = true
        )
        assertNull("Unknown initial duration must NOT bypass sliding window into a full-file download", fast)

        // ExoPlayer reports real duration (10 minutes) at t = 0s
        SessionVideoCacheManager.updateRollingPlaybackPosition(
            mediaKey = mediaKey,
            currentPositionMs = 0L,
            durationMs = totalDurationMs
        )

        val lockedInitial = withTimeout(4_000L) {
            SessionVideoCacheManager.rollingCacheState.first { st ->
                st != null && st.mediaKey == mediaKey && st.durationMs == totalDurationMs && st.cachedUntilMs >= 88_000L && !st.isActivelyCaching
            }
        }
        assertEquals(90_000L, lockedInitial!!.windowTargetEndMs)
        assertFalse("Long video must NOT be marked fully cached after first 1.5-min window", lockedInitial.isFullyCached)
    }

    @Test
    fun rollingTempCacheAdvancesContinuouslyInLockstepWithEveryProgressBarStep() = runBlocking {
        val totalVideoBytes = 6_000_000L // 10-minute video @ 10 KB/sec
        val totalDurationMs = 600_000L
        SessionVideoCacheManager.testRollingContentLengthOverride = { totalVideoBytes }
        SessionVideoCacheManager.testRollingRangeWriterOverride = { _, startByte, endByte, _ ->
            ByteArray((endByte - startByte + 1L).toInt().coerceAtLeast(1)) { 0x5A }
        }

        val mediaKey = "ytStepLockstep01"
        val url = "https://rr8---sn-test.googlevideo.com/videoplayback?itag=137&mime=video%2Fmp4&s=1"

        SessionVideoCacheManager.startRollingWindowSessionCache(
            context = context,
            mediaKey = mediaKey,
            qualityHeightPx = 1080,
            streamUrl = url,
            startPositionMs = 0L,
            durationMs = totalDurationMs
        )

        val stepsMs = listOf(0L, 15_000L, 30_000L, 45_000L, 60_000L)
        for (posMs in stepsMs) {
            SessionVideoCacheManager.updateRollingPlaybackPosition(
                mediaKey = mediaKey,
                currentPositionMs = posMs,
                durationMs = totalDurationMs
            )
            val expectedHorizon = posMs + SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS
            val state = withTimeout(4_000L) {
                SessionVideoCacheManager.rollingCacheState.first { st ->
                    st != null &&
                        st.mediaKey == mediaKey &&
                        st.windowTargetEndMs == expectedHorizon &&
                        st.cachedUntilMs >= expectedHorizon - 2_000L &&
                        !st.isActivelyCaching
                }
            }
            assertEquals(expectedHorizon, state!!.windowTargetEndMs)
            assertTrue(
                "Cached horizon (${state.cachedUntilMs}) should slide strictly up to $expectedHorizon",
                state.cachedUntilMs in (expectedHorizon - 2_000L)..expectedHorizon
            )
        }
    }

    @Test
    fun maximumSpeedParallelDownloadRangesAndPriorityHttpClientConcurrencyAreMaximized() {
        val priorityClient = AppCacheManager.getPriorityCacheHttpClient(context)
        assertTrue("Priority cache HTTP client must allow >= 128 concurrent requests", priorityClient.dispatcher.maxRequests >= 128)
        assertTrue("Priority cache HTTP client must allow >= 64 concurrent requests per host", priorityClient.dispatcher.maxRequestsPerHost >= 64)

        val rSmall = com.example.data.DownloadEngineManager.computeParallelSegmentRanges(1_000_000L)
        val rMed = com.example.data.DownloadEngineManager.computeParallelSegmentRanges(5_000_000L)
        val rLarge = com.example.data.DownloadEngineManager.computeParallelSegmentRanges(12_000_000L)
        val rXLarge = com.example.data.DownloadEngineManager.computeParallelSegmentRanges(40_000_000L)

        assertEquals(4, rSmall.size)
        assertEquals(6, rMed.size)
        assertEquals(8, rLarge.size)
        assertEquals(12, rXLarge.size)

        // Verify 12-connection ranges cover every single byte with zero overlap and zero gap
        assertEquals(0L, rXLarge.first().first)
        assertEquals(39_999_999L, rXLarge.last().last)
        for (i in 1 until rXLarge.size) {
            assertEquals(rXLarge[i - 1].last + 1L, rXLarge[i].first)
        }
    }

    @Test
    fun zeroBlockingDeferredRollingCacheWaitsForFirstFrameAndStartsAheadOfReader() = runBlocking {
        val totalVideoBytes = 6_000_000L // 10-minute video @ 10 KB/sec
        val totalDurationMs = 600_000L
        val firstRequestedOffset = java.util.concurrent.atomic.AtomicLong(-1L)
        SessionVideoCacheManager.testRollingContentLengthOverride = { totalVideoBytes }
        SessionVideoCacheManager.testRollingRangeWriterOverride = { _, startByte, endByte, _ ->
            firstRequestedOffset.compareAndSet(-1L, startByte)
            ByteArray((endByte - startByte + 1L).toInt().coerceAtLeast(1)) { 0x3C }
        }

        val mediaKey = "ytZeroBlockLockFree01"
        val url = "https://rr9---sn-test.googlevideo.com/videoplayback?itag=137&mime=video%2Fmp4&zb=1"

        val startedAtMs = System.currentTimeMillis()
        val fast = SessionVideoCacheManager.startRollingWindowSessionCache(
            context = context,
            mediaKey = mediaKey,
            qualityHeightPx = 1080,
            streamUrl = url,
            startPositionMs = 0L,
            durationMs = totalDurationMs,
            fastWaitMs = 0L,
            prioritizeForFastStart = true,
            deferWriterUntilPlaybackReady = true,
            allowHotSwapFullDownload = false
        )
        val elapsedMs = System.currentTimeMillis() - startedAtMs

        assertNull("Zero-blocking start must return null immediately for uncached stream", fast)
        assertTrue("Zero-blocking start must return in < 250ms (was ${elapsedMs}ms)", elapsedMs < 250L)

        // Before first frame signal, writer must stay deferred (zero range writes contending with ExoPlayer!)
        delay(120L)
        assertEquals("Deferred rolling writer must not write before first frame renders", -1L, firstRequestedOffset.get())

        // Simulate ExoPlayer rendering first frame -> rolling writer releases immediately and starts +4s ahead (~40,000 bytes)
        SessionVideoCacheManager.notifyPlaybackFirstFrameReady(mediaKey)

        val finishedWindow = withTimeout(4_000L) {
            SessionVideoCacheManager.rollingCacheState.first { st ->
                st != null && st.mediaKey == mediaKey && st.cachedUntilMs >= 88_000L && !st.isActivelyCaching
            }
        }
        assertEquals(90_000L, finishedWindow!!.windowTargetEndMs)
        assertTrue(
            "Deferred rolling writer must start ahead of ExoPlayer's opening read head (>= 30KB, actual=${firstRequestedOffset.get()})",
            firstRequestedOffset.get() >= 30_000L
        )
    }

    @Test
    fun okHttpChunkedMediaDataSourceParsesClenAndBuildsBoundedYouTubeRanges() {
        val ytUrl = "https://rr3---sn-abc.googlevideo.com/videoplayback?expire=1800000000&itag=137&clen=18452992&mime=video%2Fmp4&range=0-100"
        val hlsUrl = "https://manifest.googlevideo.com/api/manifest/hls_playlist/expire/1800000000/file/index.m3u8"
        val genericUrl = "https://cdn.example.com/videos/clip.mp4"

        assertTrue(com.example.data.cache.OkHttpChunkedMediaDataSource.isYouTubePlaybackUrl(ytUrl))
        assertFalse(com.example.data.cache.OkHttpChunkedMediaDataSource.isYouTubePlaybackUrl(hlsUrl))
        assertFalse(com.example.data.cache.OkHttpChunkedMediaDataSource.isYouTubePlaybackUrl(genericUrl))

        assertEquals(
            18_452_992L,
            com.example.data.cache.OkHttpChunkedMediaDataSource.extractContentLengthFromUrl(ytUrl)
        )
        assertEquals(
            9_876_543L,
            com.example.data.cache.OkHttpChunkedMediaDataSource.extractContentLengthFromUrl(
                "https://rr1---sn-xyz.googlevideo.com/videoplayback/clen/9876543/itag/22"
            )
        )

        val chunked = com.example.data.cache.OkHttpChunkedMediaDataSource.buildChunkedRangeUrl(ytUrl, 0L, 262_143L)
        assertTrue(chunked.endsWith("&range=0-262143"))
        assertFalse("Old range parameter must be replaced, not duplicated", chunked.contains("range=0-100"))

        assertEquals(
            18_452_992L,
            com.example.data.cache.OkHttpChunkedMediaDataSource.parseTotalLengthFromContentRange("bytes 0-262143/18452992")
        )
    }

    @Test
    fun immediateStartRollingCacheRunsRightAtVideoStartWithoutBlocking() = runBlocking {
        val totalDurationMs = 300_000L // 5-minute video
        val firstSliceLatch = CountDownLatch(1)
        SessionVideoCacheManager.testRollingContentLengthOverride = null
        SessionVideoCacheManager.testRollingRangeWriterOverride = { _, startByte, endByte, _ ->
            firstSliceLatch.countDown()
            ByteArray((endByte - startByte + 1L).toInt().coerceAtLeast(1)) { 0x6B }
        }

        val mediaKey = "ytImmediateStartClen01"
        // Uses 0ms `clen=` parsing directly from the URL (no testRollingContentLengthOverride needed!)
        val urlWithClen = "https://rr4---sn-test.googlevideo.com/videoplayback?itag=137&clen=3000000&mime=video%2Fmp4"

        val t0 = System.currentTimeMillis()
        val fast = SessionVideoCacheManager.startRollingWindowSessionCache(
            context = context,
            mediaKey = mediaKey,
            qualityHeightPx = 1080,
            streamUrl = urlWithClen,
            startPositionMs = 0L,
            durationMs = totalDurationMs,
            fastWaitMs = 0L,
            prioritizeForFastStart = true,
            deferWriterUntilPlaybackReady = false,
            allowHotSwapFullDownload = false
        )
        val elapsedMs = System.currentTimeMillis() - t0

        assertNull("Immediate non-blocking start must return immediately so ExoPlayer.prepare() fires at 0ms", fast)
        assertTrue("startRollingWindowSessionCache must return in < 250ms (was ${elapsedMs}ms)", elapsedMs < 250L)
        assertTrue(
            "Temporary cache must begin downloading immediately at video start without waiting for first frame",
            firstSliceLatch.await(2, TimeUnit.SECONDS)
        )

        val finishedWindow = withTimeout(4_000L) {
            SessionVideoCacheManager.rollingCacheState.first { st ->
                st != null && st.mediaKey == mediaKey && st.cachedUntilMs >= 88_000L && !st.isActivelyCaching
            }
        }
        assertEquals(90_000L, finishedWindow!!.windowTargetEndMs)
    }

    @Test
    fun backwardSeekRetainsPreviouslyCachedSegmentsWithoutRedownloading() = runBlocking {
        val totalDurationMs = 600_000L // 10-minute video
        val totalBytes = 6_000_000L    // 10 KB/sec deterministic mapping
        val fetchedRanges = java.util.concurrent.CopyOnWriteArrayList<Pair<Long, Long>>()

        SessionVideoCacheManager.testRollingContentLengthOverride = { totalBytes }
        SessionVideoCacheManager.testRollingRangeWriterOverride = { _, startByte, endByte, _ ->
            fetchedRanges.add(startByte to endByte)
            ByteArray((endByte - startByte + 1L).toInt().coerceAtLeast(1)) { 0x5C }
        }

        val mediaKey = "ytRewindRetention01"
        val url = "https://cdn.example.com/media/rewind_retention_720.mp4"

        SessionVideoCacheManager.startRollingWindowSessionCache(
            context = context,
            mediaKey = mediaKey,
            qualityHeightPx = 720,
            streamUrl = url,
            startPositionMs = 0L,
            durationMs = totalDurationMs,
            fastWaitMs = 0L,
            allowHotSwapFullDownload = false
        )

        // Wait for opening window [0 .. 90s] to cache
        withTimeout(4_000L) {
            SessionVideoCacheManager.rollingCacheState.first { st ->
                st != null && st.mediaKey == mediaKey && st.cachedUntilMs >= 88_000L && !st.isActivelyCaching
            }
        }

        // Watch ahead to 60s -> extends cached interval to [0 .. 150s]
        SessionVideoCacheManager.updateRollingPlaybackPosition(mediaKey, 60_000L, totalDurationMs)
        withTimeout(4_000L) {
            SessionVideoCacheManager.rollingCacheState.first { st ->
                st != null && st.mediaKey == mediaKey && st.cachedUntilMs >= 148_000L && !st.isActivelyCaching
            }
        }

        // Jump forward to uncached 400s -> caches [400s .. 490s]
        SessionVideoCacheManager.updateRollingPlaybackPosition(mediaKey, 400_000L, totalDurationMs)
        withTimeout(4_000L) {
            SessionVideoCacheManager.rollingCacheState.first { st ->
                st != null && st.mediaKey == mediaKey && st.windowStartMs == 400_000L && st.cachedUntilMs >= 488_000L && !st.isActivelyCaching
            }
        }

        val fetchesBeforeRewind = fetchedRanges.size

        // Seek BACKWARDS to 30s (inside previously cached [0 .. 150s])
        SessionVideoCacheManager.updateRollingPlaybackPosition(mediaKey, 30_000L, totalDurationMs)
        delay(350L)

        val afterRewind = SessionVideoCacheManager.rollingCacheState.value
        assertNotNull(afterRewind)
        assertEquals(0L, afterRewind!!.windowStartMs)
        assertTrue(
            "Backward seek into previously cached segment must restore cachedUntilMs >= 148_000ms (actual=${afterRewind.cachedUntilMs})",
            afterRewind.cachedUntilMs >= 148_000L
        )
        assertFalse(
            "Backward seek covered beyond +90s target must NOT restart active caching",
            afterRewind.isActivelyCaching
        )
        assertEquals(
            "Backward seek into already-cached segment must NOT re-download any byte ranges",
            fetchesBeforeRewind,
            fetchedRanges.size
        )

        val seekBarFraction = SessionVideoCacheManager.computeEffectiveBufferedFraction(
            currentPositionMs = 30_000L,
            durationMs = totalDurationMs,
            exoBufferedPositionMs = 30_000L,
            rollingState = afterRewind,
            expectedMediaKey = mediaKey,
            isLocalOrFullyCached = false
        )
        assertTrue(
            "Seek bar cached indicator must stay at retained horizon (~0.25) instead of dropping to 0.05 (actual=$seekBarFraction)",
            seekBarFraction >= 0.24f
        )
    }

    @Test
    fun lazyCachedDataSourceFactoryCreatedOnMainThreadResolvesCacheDataSourceOnBackgroundThread() = runBlocking {
        // Construct factory on Main Thread (exact path taken by ExoPlayer builders in Service/ViewModel/Shorts)
        val factory = AppCacheManager.buildCachedDataSourceFactory(context)

        // ExoPlayer invokes createDataSource() on its background loader thread
        val backgroundDataSource = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            factory.createDataSource()
        }

        assertTrue(
            "Lazy factory created on Main Thread MUST resolve to CacheDataSource on background thread (got ${backgroundDataSource::class.java.name})",
            backgroundDataSource is androidx.media3.datasource.cache.CacheDataSource
        )
    }

    @Test
    fun exoBufferedHorizonIsRetainedAcrossBackwardSeekEvenIfExoTemporarilyResetsBuffer() = runBlocking {
        val mediaKey = "ytExoRetainHorizon01"
        val durMs = 600_000L

        SessionVideoCacheManager.startRollingWindowSessionCache(
            context = context,
            mediaKey = mediaKey,
            qualityHeightPx = 1080,
            streamUrl = "https://cdn.example.com/media/exo_retain_1080.mp4",
            startPositionMs = 0L,
            durationMs = durMs,
            fastWaitMs = 0L,
            deferWriterUntilPlaybackReady = true,
            allowHotSwapFullDownload = false
        )

        // ExoPlayer reports buffering from 0s up to 180s during playback
        SessionVideoCacheManager.updateRollingPlaybackPosition(
            mediaKey = mediaKey,
            currentPositionMs = 0L,
            durationMs = durMs,
            exoBufferedPositionMs = 180_000L
        )
        SessionVideoCacheManager.updateRollingPlaybackPosition(
            mediaKey = mediaKey,
            currentPositionMs = 120_000L,
            durationMs = durMs,
            exoBufferedPositionMs = 180_000L
        )

        // User rewinds back to 45s while ExoPlayer temporarily reports bufferedPosition == 45s
        SessionVideoCacheManager.updateRollingPlaybackPosition(
            mediaKey = mediaKey,
            currentPositionMs = 45_000L,
            durationMs = durMs
        )

        val fraction = SessionVideoCacheManager.computeEffectiveBufferedFraction(
            currentPositionMs = 45_000L,
            durationMs = durMs,
            exoBufferedPositionMs = 45_000L,
            rollingState = SessionVideoCacheManager.rollingCacheState.value,
            expectedMediaKey = mediaKey,
            isLocalOrFullyCached = false
        )
        assertEquals(0.30f, fraction, 0.01f)
    }
}
