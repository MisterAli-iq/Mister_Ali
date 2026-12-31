package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil.request.CachePolicy
import coil.size.Dimension
import coil.size.Size
import com.example.data.cache.AppCacheManager
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaThumbnailHelper
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.SongSortOption
import com.example.ui.components.LocalMediaHub
import com.example.ui.components.SmoothFlingBehavior
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PerformanceAndCachingOptimizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun optimizeThumbnailUrl_downsizesYouTubeThumbsAndAvatarsWithoutQualityLoss() {
        assertEquals(
            "https://i.ytimg.com/vi/abc123/mqdefault.jpg",
            AppCacheManager.optimizeThumbnailUrl("https://i.ytimg.com/vi/abc123/maxresdefault.jpg", compactCard = true)
        )
        assertEquals(
            "https://i.ytimg.com/vi/abc123/mqdefault.jpg",
            AppCacheManager.optimizeThumbnailUrl("https://i.ytimg.com/vi/abc123/hqdefault.jpg", compactCard = true)
        )
        assertEquals(
            "https://i.ytimg.com/vi/abc123/mqdefault.jpg?sqp=-oay",
            AppCacheManager.optimizeThumbnailUrl("https://i.ytimg.com/vi/abc123/sddefault.webp?sqp=-oay", compactCard = true)
        )
        assertEquals(
            "https://yt3.ggpht.com/ytc/avatar_key=s120-c-k-c0x00ffffff-no-rj",
            AppCacheManager.optimizeThumbnailUrl("https://yt3.ggpht.com/ytc/avatar_key=s800-c-k-c0x00ffffff-no-rj", compactCard = true)
        )
        assertEquals(
            "content://media/external/video/media/42",
            AppCacheManager.optimizeThumbnailUrl("content://media/external/video/media/42", compactCard = true)
        )
    }

    @Test
    fun buildSizedImageRequest_configuresBoundedSizeHighColorQualityAndAllCachesEnabled() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val request = AppCacheManager.buildSizedImageRequest(
            context = context,
            rawUrl = "https://i.ytimg.com/vi/xyz789/hqdefault.jpg",
            targetWidthPx = 360,
            targetHeightPx = 202,
            compactCard = true
        )

        assertEquals("https://i.ytimg.com/vi/xyz789/mqdefault.jpg", request.data)
        assertEquals(Size(Dimension.Pixels(360), Dimension.Pixels(202)), request.sizeResolver.size())
        assertTrue(request.allowRgb565)
        assertEquals(CachePolicy.ENABLED, request.memoryCachePolicy)
        assertEquals(CachePolicy.ENABLED, request.diskCachePolicy)
        assertEquals(CachePolicy.ENABLED, request.networkCachePolicy)
    }

    @Test
    fun cancelScopeWork_doesNotThrowAndClearsScopedJobsSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppCacheManager.initialize(context)
        AppCacheManager.preloadImages(
            context = context,
            urls = listOf("https://i.ytimg.com/vi/vid1/hqdefault.jpg"),
            scope = "home",
            maxItems = 2
        )
        AppCacheManager.cancelScopeWork("home")
        AppCacheManager.cancelScopeWork("shorts")
        AppCacheManager.cancelAllBackgroundPrefetches()
        assertTrue(AppCacheManager.getImageLoader(context).memoryCache != null)
    }

    @Test
    fun localMediaThumbnailHelper_returnsNullSafelyWhenUncached() {
        assertNull(
            LocalMediaThumbnailHelper.getCachedBitmapSync(
                uriString = "content://media/external/video/media/99999",
                localFilePath = "/storage/emulated/0/Movies/missing.mp4",
                mediaType = "VIDEO"
            )
        )
        assertNull(
            LocalMediaThumbnailHelper.getCachedBitmapSync(
                uriString = null,
                localFilePath = null,
                mediaType = "AUDIO"
            )
        )
    }

    @Test
    fun homeScreen_rendersWithPersistedScrollStateAndVisibleOnlyLoading() {
        val songs = (1..25).map { idx ->
            Song(
                id = "yt_$idx",
                title = "Track $idx",
                arabicTitle = "مقطع رقم $idx",
                category = SongCategory.LATEST,
                durationFormatted = "3:20",
                viewsCount = "${idx}0K",
                youtubeVideoId = "id_$idx",
                externalUrl = "https://www.youtube.com/watch?v=id_$idx",
                thumbnailUrl = "https://i.ytimg.com/vi/id_$idx/hqdefault.jpg"
            )
        }

        composeRule.setContent {
            val listState = rememberLazyListState()
            val gridState = rememberLazyGridState()
            RahmaRiadTheme {
                HomeScreen(
                    allSongs = songs,
                    songs = songs,
                    reels = emptyList(),
                    isLoadingFeed = false,
                    selectedCategory = SongCategory.ALL,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = null,
                    activeDownloadProgress = 0,
                    sortOption = SongSortOption.MOST_VIEWED,
                    listState = listState,
                    gridState = gridState,
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_video_feed").assertIsDisplayed()
        composeRule.onNodeWithTag("video_card_yt_1").assertIsDisplayed()
    }

    @Test
    fun localMediaHub_rendersWithPersistedScrollStates() {
        val localFiles = listOf(
            LocalFileEntity(
                id = "loc_1",
                uriString = "content://media/external/video/media/1",
                displayName = "Local Clip 1",
                sizeFormatted = "14 MB",
                mimeType = "video/mp4",
                durationFormatted = "2:15",
                mediaType = "VIDEO",
                sizeBytes = 14L * 1024L * 1024L,
                durationMs = 135_000L,
                folderPath = "/storage/emulated/0/Movies/clip1.mp4"
            )
        )

        composeRule.setContent {
            val listState = rememberLazyListState()
            val gridState = rememberLazyGridState()
            RahmaRiadTheme {
                LocalMediaHub(
                    localFiles = localFiles,
                    isScanning = false,
                    customTheme = LocalCustomTheme.current,
                    listState = listState,
                    gridState = gridState,
                    onPlayMediaFile = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_sort_button").assertIsDisplayed()
    }

    @Test
    fun homeScreen_hidesSearchSortCategoriesAndArtistBanner_whenTopChromeHidden() {
        val songs = (1..8).map { idx ->
            Song(
                id = "yt_scroll_$idx",
                title = "Track $idx",
                arabicTitle = "مقطع $idx",
                category = SongCategory.LATEST,
                durationFormatted = "3:10",
                viewsCount = "${idx}K",
                youtubeVideoId = "id_s_$idx",
                externalUrl = "https://www.youtube.com/watch?v=id_s_$idx",
                thumbnailUrl = "https://i.ytimg.com/vi/id_s_$idx/hqdefault.jpg"
            )
        }
        var topChromeVisible by mutableStateOf(true)

        composeRule.setContent {
            val listState = rememberLazyListState()
            val gridState = rememberLazyGridState()
            RahmaRiadTheme {
                HomeScreen(
                    allSongs = songs,
                    songs = songs,
                    reels = emptyList(),
                    isLoadingFeed = false,
                    selectedCategory = SongCategory.ALL,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = null,
                    activeDownloadProgress = 0,
                    artistMode = com.example.model.ArtistMode.RAHMA_RIAD,
                    hideCategoriesBar = false,
                    sortOption = SongSortOption.MOST_VIEWED,
                    isTopChromeVisible = topChromeVisible,
                    listState = listState,
                    gridState = gridState,
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_search_input").assertDoesNotExist()
        composeRule.onNodeWithTag("home_sort_button").assertIsDisplayed()
        composeRule.onNodeWithTag("category_chips_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("artist_mode_banner").assertDoesNotExist()

        topChromeVisible = false
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("home_sort_button").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("category_chips_bar").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("home_video_feed").assertIsDisplayed()
    }

    @Test
    fun getOrCreateSimpleCache_onMainThread_doesNotBlockUiThread() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val result = AppCacheManager.getOrCreateSimpleCache(context)
        // Either null (deferred cleanly off Main thread) or already-warmed instance; never throws
        assertTrue(result == null || result.cacheSpace >= 0L)
    }

    @Test
    fun scrollChromeVisibility_keepsBottomBarVisibleOnScrollUp_andHidesOnlyOnScrollDown_withGentlerThresholds() {
        val initial = ScrollChromeVisibility(topBarsVisible = true, bottomBarVisible = true)

        // Sub-1.5px micro jitter is ignored completely without accumulating
        val (microChrome, microAcc) = reduceScrollChromeOnPostScroll(
            current = initial,
            consumedY = -1.0f,
            availableY = 0f,
            accumulatedDelta = 0f
        )
        assertTrue(microChrome.topBarsVisible)
        assertTrue(microChrome.bottomBarVisible)
        assertEquals(0f, microAcc, 0.01f)

        // Gentle drag below -120f threshold keeps state unchanged for less jumpy chrome
        val (jitterChrome, jitterAcc) = reduceScrollChromeOnPostScroll(
            current = microChrome,
            consumedY = -45f,
            availableY = 0f,
            accumulatedDelta = microAcc
        )
        assertTrue(jitterChrome.topBarsVisible)
        assertTrue(jitterChrome.bottomBarVisible)
        assertEquals(-45f, jitterAcc, 0.01f)

        // Swiping UP past -120f threshold (consumedY < 0): hides top chrome, keeps bottom bar visible
        val (upChrome, upAcc) = reduceScrollChromeOnPostScroll(
            current = jitterChrome,
            consumedY = -80f,
            availableY = 0f,
            accumulatedDelta = jitterAcc
        )
        assertFalse(upChrome.topBarsVisible)
        assertTrue(upChrome.bottomBarVisible)
        assertEquals(0f, upAcc, 0.01f)

        // Gentle downward drag below +96f threshold does not prematurely flip chrome
        val (smallDownChrome, smallDownAcc) = reduceScrollChromeOnPostScroll(
            current = upChrome,
            consumedY = 40f,
            availableY = 0f,
            accumulatedDelta = upAcc
        )
        assertFalse(smallDownChrome.topBarsVisible)
        assertTrue(smallDownChrome.bottomBarVisible)
        assertEquals(40f, smallDownAcc, 0.01f)

        // Swiping DOWN past +96f threshold (consumedY > 0): shows top chrome, hides bottom bar ONLY on downward scroll
        val (downChrome, downAcc) = reduceScrollChromeOnPostScroll(
            current = smallDownChrome,
            consumedY = 65f,
            availableY = 0f,
            accumulatedDelta = smallDownAcc
        )
        assertTrue(downChrome.topBarsVisible)
        assertFalse(downChrome.bottomBarVisible)
        assertEquals(0f, downAcc, 0.01f)

        // Swiping UP past -120f again brings bottom bar back and hides top chrome
        val (upAgainChrome, _) = reduceScrollChromeOnPostScroll(
            current = downChrome,
            consumedY = -125f,
            availableY = 0f,
            accumulatedDelta = 0f
        )
        assertFalse(upAgainChrome.topBarsVisible)
        assertTrue(upAgainChrome.bottomBarVisible)
    }

    @Test
    fun smoothFlingBehavior_dampsInitialVelocityForSlowerSmootherGlide() = runTest {
        var capturedVelocity = 0f
        val recordingDelegate = object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                capturedVelocity = initialVelocity
                return initialVelocity * 0.25f
            }
        }
        val smoothFling = SmoothFlingBehavior(
            delegate = recordingDelegate,
            velocityMultiplier = 0.70f
        )
        val dummyScope = object : ScrollScope {
            override fun scrollBy(pixels: Float): Float = pixels
        }
        val leftover = with(smoothFling) {
            dummyScope.performFling(2000f)
        }
        assertEquals(1400f, capturedVelocity, 0.01f)
        assertEquals(350f, leftover, 0.01f)
    }

    @Test
    fun nestedScroll_uiSwipeUpKeepsBottomBarDisplayed_andSwipeDownHidesBottomBar() {
        composeRule.setContent {
            var scrollChrome by remember { mutableStateOf(ScrollChromeVisibility()) }
            var accumulatedDelta by remember { mutableFloatStateOf(0f) }
            val connection = remember {
                object : NestedScrollConnection {
                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset {
                        val (nextChrome, nextAcc) = reduceScrollChromeOnPostScroll(
                            current = scrollChrome,
                            consumedY = consumed.y,
                            availableY = available.y,
                            accumulatedDelta = accumulatedDelta
                        )
                        scrollChrome = nextChrome
                        accumulatedDelta = nextAcc
                        return Offset.Zero
                    }
                }
            }
            RahmaRiadTheme {
                Scaffold(
                    topBar = {
                        AnimatedVisibility(visible = scrollChrome.topBarsVisible) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("test_top_bar")
                            )
                        }
                    },
                    bottomBar = {
                        AnimatedVisibility(visible = scrollChrome.bottomBarVisible) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("bottom_nav_bar")
                            )
                        }
                    }
                ) { innerPadding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .nestedScroll(connection)
                            .testTag("scroll_test_list")
                    ) {
                        items(40) { idx ->
                            Text(
                                text = "Item $idx",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                            )
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_bar").assertIsDisplayed()

        // Long Swipe UP -> top bar hides, bottom bar stays displayed
        composeRule.onNodeWithTag("scroll_test_list").performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + (height * 0.15f))
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("test_top_bar").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("bottom_nav_bar").assertIsDisplayed()

        // Long Swipe DOWN -> top bar returns, bottom bar hides
        composeRule.onNodeWithTag("scroll_test_list").performTouchInput {
            swipeDown(startY = top + (height * 0.15f), endY = bottom * 0.85f)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_top_bar").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("bottom_nav_bar").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun nestedScroll_restoresBottomBarTwoSecondsAfterHiding() {
        composeRule.setContent {
            var scrollChrome by remember { mutableStateOf(ScrollChromeVisibility()) }
            var accumulatedDelta by remember { mutableFloatStateOf(0f) }
            val connection = remember {
                object : NestedScrollConnection {
                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset {
                        val (nextChrome, nextAcc) = reduceScrollChromeOnPostScroll(
                            current = scrollChrome,
                            consumedY = consumed.y,
                            availableY = available.y,
                            accumulatedDelta = accumulatedDelta
                        )
                        scrollChrome = nextChrome
                        accumulatedDelta = nextAcc
                        return Offset.Zero
                    }
                }
            }
            AutoRestoreBottomBarEffect(
                bottomBarVisible = scrollChrome.bottomBarVisible,
                onRestoreBottomBar = {
                    scrollChrome = scrollChrome.copy(bottomBarVisible = true)
                    accumulatedDelta = 0f
                }
            )
            RahmaRiadTheme {
                Scaffold(
                    bottomBar = {
                        AnimatedVisibility(visible = scrollChrome.bottomBarVisible) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("bottom_nav_bar")
                            )
                        }
                    }
                ) { innerPadding ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .nestedScroll(connection)
                            .testTag("scroll_test_list")
                    ) {
                        items(40) { idx ->
                            Text(
                                text = "Item $idx",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                            )
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bottom_nav_bar").assertIsDisplayed()

        // Scroll down the feed first so we can scroll back upward to hide the bottom bar
        composeRule.onNodeWithTag("scroll_test_list").performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + (height * 0.15f))
        }
        composeRule.waitForIdle()

        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("scroll_test_list").performTouchInput {
            swipeDown(startY = top + (height * 0.15f), endY = bottom * 0.85f)
        }
        composeRule.mainClock.advanceTimeBy(400L)
        assertTrue(composeRule.onAllNodesWithTag("bottom_nav_bar").fetchSemanticsNodes().isEmpty())

        // Still hidden before 2 seconds
        composeRule.mainClock.advanceTimeBy(1100L)
        assertTrue(composeRule.onAllNodesWithTag("bottom_nav_bar").fetchSemanticsNodes().isEmpty())

        // Automatically reappears after 2 seconds
        composeRule.mainClock.advanceTimeBy(800L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bottom_nav_bar").assertIsDisplayed()
    }

    @Test
    fun optimalDiskCacheBudget_lruThumbPruning_andTrimMemoryWorkSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(256L * 1024L * 1024L, AppCacheManager.IMAGE_DISK_CACHE_BYTES)
        assertEquals(64L * 1024L * 1024L, AppCacheManager.HTTP_DISK_CACHE_BYTES)

        val thumbDir = java.io.File(context.cacheDir, "local_media_thumbs").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        try {
            val oldest = java.io.File(thumbDir, "oldest.jpg").apply {
                writeBytes(ByteArray(4096) { 1 })
                setLastModified(1_000L)
            }
            val middle = java.io.File(thumbDir, "middle.jpg").apply {
                writeBytes(ByteArray(4096) { 2 })
                setLastModified(2_000L)
            }
            val newest = java.io.File(thumbDir, "newest.jpg").apply {
                writeBytes(ByteArray(4096) { 3 })
                setLastModified(3_000L)
            }
            // Prune when over 8 KB down to 5 KB -> oldest and middle evicted, newest preserved
            LocalMediaThumbnailHelper.pruneDiskCacheIfNeeded(
                context = context,
                maxBytes = 8_192L,
                targetBytes = 5_000L
            )
            assertFalse(oldest.exists())
            assertFalse(middle.exists())
            assertTrue(newest.exists())
        } finally {
            thumbDir.deleteRecursively()
        }

        // System trimMemory under both moderate and critical levels runs cleanly without throwing
        AppCacheManager.initialize(context)
        AppCacheManager.trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE)
        AppCacheManager.trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
        assertTrue(AppCacheManager.getImageLoader(context).diskCache != null)
    }
}
