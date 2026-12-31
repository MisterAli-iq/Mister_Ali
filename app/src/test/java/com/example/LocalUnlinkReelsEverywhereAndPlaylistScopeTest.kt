package com.example

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.RahmaCatalog
import com.example.data.local.AppDatabase
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaScanner
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.remote.OfficialChannelFeedService
import com.example.model.AppSettings
import com.example.model.ChannelPlaylist
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.LocalMediaDisplayMode
import com.example.model.LocalMediaLayoutMode
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.CarModeOverlay
import com.example.ui.components.LocalMediaHub
import com.example.ui.screens.ChannelScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.viewmodel.ChannelUiState
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
@Config(sdk = [36])
class LocalUnlinkReelsEverywhereAndPlaylistScopeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun localMediaHub_sortDialog_displaysLinkedFolders_andSupportsUnlinkSingleAndAll() {
        val folderA = "content://com.android.externalstorage.documents/tree/primary%3AMovies%2FReels"
        val folderB = "content://com.android.externalstorage.documents/tree/primary%3ADownload%2FClips"
        val unlinkedFolders = mutableListOf<String>()
        var clearedAll = false

        val sampleFile = LocalFileEntity(
            id = "f_landscape",
            uriString = "content://media/external/video/media/10",
            displayName = "حفل كامل.mp4",
            sizeFormatted = "25 MB",
            mimeType = "video/mp4",
            durationFormatted = "4:10",
            durationMs = 250_000L,
            mediaType = "VIDEO",
            folderName = "Movies",
            widthPx = 1920,
            heightPx = 1080
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahmaRiadTheme {
                    LocalMediaHub(
                        localFiles = listOf(sampleFile),
                        isScanning = false,
                        customTheme = LocalCustomTheme.current,
                        displayMode = LocalMediaDisplayMode.FILES,
                        layoutMode = LocalMediaLayoutMode.GRID,
                        grantedFolderUris = listOf(folderA, folderB),
                        onRemoveGrantedFolder = { unlinkedFolders += it },
                        onClearAllGrantedFolders = { clearedAll = true },
                        onPlayMediaFile = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_media_sort_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("local_linked_folders_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_linked_folder_row_0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_linked_folder_row_1").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("local_unlink_folder_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(folderA), unlinkedFolders)

        composeRule.onNodeWithTag("local_unlink_all_folders_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(clearedAll)
    }

    @Test
    fun shortAndPortraitClassification_worksConsistentlyAcrossCatalogScannerAndLocalMediaHub() {
        val portraitLongVideo = Song(
            id = "port_1",
            title = "Vertical Clip",
            arabicTitle = "مقطع طولي",
            durationSeconds = 95,
            durationFormatted = "1:35",
            isShort = false,
            widthPx = 720,
            heightPx = 1280
        )
        val shortUnknownDims = Song(
            id = "short_1",
            title = "Short Clip",
            arabicTitle = "مقطع قصير",
            durationSeconds = 42,
            durationFormatted = "0:42",
            isShort = false
        )
        val wideLandscapeShort = Song(
            id = "land_short_1",
            title = "Wide Landscape 40s",
            arabicTitle = "فيديو عريض",
            durationSeconds = 40,
            durationFormatted = "0:40",
            isShort = true,
            widthPx = 1280,
            heightPx = 720
        )
        val regularLandscape = Song(
            id = "land_long_1",
            title = "Full Concert",
            arabicTitle = "حفل طويل",
            durationSeconds = 300,
            durationFormatted = "5:00",
            isShort = false,
            widthPx = 1920,
            heightPx = 1080
        )
        val shortAudio = Song(
            id = "aud_1",
            title = "Short Audio",
            arabicTitle = "صوت قصير",
            mediaType = "AUDIO",
            durationSeconds = 30,
            durationFormatted = "0:30",
            isShort = true
        )

        // Song.isPortraitVideo and RahmaCatalog.isShortClipSong agree everywhere
        assertTrue(portraitLongVideo.isPortraitVideo)
        assertTrue(RahmaCatalog.isShortClipSong(portraitLongVideo))
        assertTrue(RahmaCatalog.isShortClipSong(shortUnknownDims))
        assertTrue(wideLandscapeShort.isPortraitVideo)
        assertTrue(RahmaCatalog.isShortClipSong(wideLandscapeShort))
        assertFalse(regularLandscape.isPortraitVideo)
        assertFalse(RahmaCatalog.isShortClipSong(regularLandscape))
        assertFalse(shortAudio.isPortraitVideo)
        assertFalse(RahmaCatalog.isShortClipSong(shortAudio))

        val allSongs = listOf(portraitLongVideo, shortUnknownDims, wideLandscapeShort, regularLandscape, shortAudio)
        val reelsOnly = RahmaCatalog.filterByCategory(allSongs, SongCategory.REELS)
        assertEquals(listOf("port_1", "short_1", "land_short_1"), reelsOnly.map { it.id })

        val homeWithoutShorts = RahmaCatalog.filterHomeShortClips(allSongs, includeShortClips = false)
        assertEquals(listOf("land_long_1", "aud_1"), homeWithoutShorts.map { it.id })

        // LocalMediaScanner & LocalMediaHub filter pills separate Videos vs Reels
        val localPortrait = LocalFileEntity(
            id = "loc_port",
            uriString = "content://media/external/video/media/1",
            displayName = "ريلز طولي.mp4",
            sizeFormatted = "5 MB",
            mimeType = "video/mp4",
            durationFormatted = "1:20",
            durationMs = 80_000L,
            mediaType = "VIDEO",
            folderName = "Reels",
            widthPx = 720,
            heightPx = 1280
        )
        val localShort = LocalFileEntity(
            id = "loc_short",
            uriString = "content://media/external/video/media/2",
            displayName = "مقطع قصير.mp4",
            sizeFormatted = "3 MB",
            mimeType = "video/mp4",
            durationFormatted = "0:35",
            durationMs = 35_000L,
            mediaType = "VIDEO",
            folderName = "Clips"
        )
        val localLandscape = LocalFileEntity(
            id = "loc_land",
            uriString = "content://media/external/video/media/3",
            displayName = "فيديو عادي.mp4",
            sizeFormatted = "45 MB",
            mimeType = "video/mp4",
            durationFormatted = "6:00",
            durationMs = 360_000L,
            mediaType = "VIDEO",
            folderName = "Movies",
            widthPx = 1920,
            heightPx = 1080
        )

        assertTrue(LocalMediaScanner.isShortOrPortraitLocalFile(localPortrait))
        assertTrue(LocalMediaScanner.isShortOrPortraitLocalFile(localShort))
        assertFalse(LocalMediaScanner.isShortOrPortraitLocalFile(localLandscape))
        assertTrue(RahmaCatalog.localFileEntityToSong(localPortrait).isShort)
        assertEquals(SongCategory.REELS, RahmaCatalog.localFileEntityToSong(localShort).category)
        assertFalse(RahmaCatalog.localFileEntityToSong(localLandscape).isShort)

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahmaRiadTheme {
                    LocalMediaHub(
                        localFiles = listOf(localPortrait, localShort, localLandscape),
                        isScanning = false,
                        customTheme = LocalCustomTheme.current,
                        displayMode = LocalMediaDisplayMode.FILES,
                        layoutMode = LocalMediaLayoutMode.GRID,
                        onPlayMediaFile = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // Switch to Reels tab in Local Files -> only portrait & short clips appear
        composeRule.onNodeWithTag("local_media_filter_reels").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_file_card_loc_port").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_loc_short").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_loc_land").assertDoesNotExist()

        // Switch to Videos tab -> only regular landscape video appears
        composeRule.onNodeWithTag("local_media_filter_videos").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_file_card_loc_land").assertIsDisplayed()
        composeRule.onNodeWithTag("local_file_card_loc_port").assertDoesNotExist()
        composeRule.onNodeWithTag("local_file_card_loc_short").assertDoesNotExist()
    }

    @Test
    fun playlists_neverFetchEndlessExternalVideos_andStrictlyScopeQueueToPlaylistItems() = runBlocking {
        // 1. OfficialChannelFeedService refuses ENDLESS_PL synthetic external search fallback
        val (endlessSongs, nextToken) = OfficialChannelFeedService.fetchPlaylistContinuation(
            continuationToken = "ENDLESS_PL:0",
            playlistId = "PL_TEST_123",
            playlistTitle = "ألبوم خاص",
            fallbackChannelName = "القناة"
        )
        assertTrue(endlessSongs.isEmpty())
        assertNull(nextToken)

        // 2. ChannelScreen hides Load More in playlist detail when there is no real continuation token
        val plSong1 = Song(
            id = "pl_s1",
            title = "Inside Playlist 1",
            arabicTitle = "داخل القائمة 1",
            durationSeconds = 210,
            durationFormatted = "3:30",
            widthPx = 1280,
            heightPx = 720
        )
        val plSong2 = Song(
            id = "pl_s2",
            title = "Inside Playlist 2",
            arabicTitle = "داخل القائمة 2",
            durationSeconds = 240,
            durationFormatted = "4:00",
            widthPx = 1280,
            heightPx = 720
        )
        val channelPlaylist = ChannelPlaylist(
            id = "PL_TEST_123",
            title = "قائمة القناة",
            videoCountText = "2 فيديو"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahmaRiadTheme {
                    ChannelScreen(
                        channelState = ChannelUiState(
                            channelId = "UC_TEST",
                            channelTitle = "قناة اختبار",
                            selectedPlaylist = channelPlaylist,
                            selectedPlaylistVideos = listOf(plSong1, plSong2),
                            playlistContinuationToken = null
                        ),
                        favoriteIds = emptySet(),
                        downloadedIds = emptySet(),
                        dislikedIds = emptySet(),
                        savedPlaylistIds = emptySet(),
                        basimMode = false,
                        onBack = {},
                        onSelectTab = {},
                        onToggleSubscribe = {},
                        onRetryLoadChannel = {},
                        onRetryPlaylist = {},
                        onOpenPlaylist = {},
                        onClosePlaylistDetail = {},
                        onPlayPlaylist = {},
                        onSavePlaylistToMyPlaylists = {},
                        onSongClick = {},
                        onOpenShort = {},
                        onFavoriteToggle = {},
                        onDislikeSong = {},
                        onDownloadClick = {},
                        onToggleFeatured = {},
                        onOpenExternalUrl = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("channel_playlist_detail").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_playlist_load_more_button").assertDoesNotExist()
    }

    @Test
    fun customPlaylistScreen_showsOnlyPlaylistItems_hidesLoadMoreWhenComplete_andPassesScopedQueue() {
        val inPlaylistA = Song(
            id = "s_in_1",
            title = "In Playlist A",
            arabicTitle = "ضمن القائمة 1",
            durationSeconds = 200,
            durationFormatted = "3:20",
            widthPx = 1280,
            heightPx = 720
        )
        val inPlaylistB = Song(
            id = "s_in_2",
            title = "In Playlist B",
            arabicTitle = "ضمن القائمة 2",
            durationSeconds = 220,
            durationFormatted = "3:40",
            widthPx = 1280,
            heightPx = 720
        )
        val outsidePlaylist = Song(
            id = "s_out_99",
            title = "Outside Video",
            arabicTitle = "فيديو خارج القائمة",
            durationSeconds = 300,
            durationFormatted = "5:00",
            widthPx = 1280,
            heightPx = 720
        )
        val playlist = PlaylistEntity(
            id = "my_pl_1",
            name = "مفضلتي الخاصة",
            description = "قائمة اختبار"
        )
        val items = listOf(
            PlaylistItemEntity(playlistId = "my_pl_1", songId = "s_in_1", addedAt = 100L),
            PlaylistItemEntity(playlistId = "my_pl_1", songId = "s_in_2", addedAt = 200L)
        )

        var playedSong: Song? = null
        var playedQueue: List<Song> = emptyList()

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RahmaRiadTheme {
                    PlaylistsScreen(
                        playlists = listOf(playlist),
                        playlistItems = items,
                        allSongs = listOf(inPlaylistA, inPlaylistB, outsidePlaylist),
                        onCreatePlaylist = { _, _ -> },
                        onDeletePlaylist = {},
                        onRemoveSongFromPlaylist = { _, _ -> },
                        onPlayPlaylist = {},
                        onPlaySong = { playedSong = it },
                        onPlaySongInPlaylist = { song, queue ->
                            playedSong = song
                            playedQueue = queue
                        },
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlist_card_my_pl_1").performClick()
        composeRule.waitForIdle()

        // Only the 2 playlist items appear — never outsidePlaylist — and no spurious Load More footer
        composeRule.onNodeWithTag("playlist_list_song_row_s_in_1").assertIsDisplayed()
        composeRule.onNodeWithTag("playlist_list_song_row_s_in_2").assertIsDisplayed()
        composeRule.onNodeWithTag("playlist_list_song_row_s_out_99").assertDoesNotExist()
        composeRule.onNodeWithTag("playlists_items_load_more_button_my_pl_1").assertDoesNotExist()

        // Tapping a song inside the playlist emits ONLY the playlist's songs as the queue
        composeRule.onNodeWithTag("playlist_list_song_row_s_in_1").performClick()
        composeRule.waitForIdle()
        assertEquals("s_in_1", playedSong?.id)
        assertEquals(setOf("s_in_1", "s_in_2"), playedQueue.map { it.id }.toSet())
        assertFalse(playedQueue.any { it.id == "s_out_99" })
    }

    @Test
    fun carModeOverlay_seekSlider_allowsDraggingToSeekPosition() {
        val song = Song(
            id = "car_song_1",
            title = "Car Mode Track",
            arabicTitle = "مقطع وضع القيادة",
            durationSeconds = 200,
            durationFormatted = "3:20",
            widthPx = 1280,
            heightPx = 720
        )
        var seekedToSeconds: Int? = null

        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                RahmaRiadTheme {
                    CarModeOverlay(
                        song = song,
                        isPlaying = true,
                        currentPositionSeconds = 20,
                        durationSeconds = 200,
                        isFavorite = false,
                        isLooping = false,
                        isBluetoothEnabled = true,
                        bluetoothConnectedName = "Car Audio",
                        onTogglePlayPause = {},
                        onPlayNext = {},
                        onPlayPrevious = {},
                        onSeekBySeconds = {},
                        onSeekToSeconds = { seekedToSeconds = it },
                        onToggleFavorite = {},
                        onToggleLoop = {},
                        onOpenBluetooth = {},
                        onExitCarMode = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("car_mode_seek_slider")
            .assertIsDisplayed()
            .performTouchInput {
                swipeRight(startX = left + width * 0.1f, endX = left + width * 0.75f)
            }
        composeRule.waitForIdle()

        assertTrue(
            "Expected dragging CarModeOverlay progress slider to seek forward, got $seekedToSeconds",
            (seekedToSeconds ?: -1) > 40
        )
    }

    @Test
    fun duplicateDownloadMatch_capturesExistingMediaForDirectPlayback() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = MainViewModel(app)

        val targetSong = Song(
            id = "yt_dup_1",
            title = "Existing Video",
            arabicTitle = "فيديو موجود مسبقاً",
            youtubeVideoId = "dupYt123",
            durationSeconds = 180,
            durationFormatted = "3:00",
            widthPx = 1280,
            heightPx = 720
        )
        val existingDl = DownloadedMedia(
            id = "dl_dup_1",
            songId = "yt_dup_1",
            title = "فيديو موجود مسبقاً",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "14 MB",
            downloadedAt = 10_000L,
            durationFormatted = "3:00",
            localFilePath = "/tmp/existing_video.mp4",
            status = DownloadStatus.COMPLETED,
            youtubeVideoId = "dupYt123",
            folderName = "التنزيلات"
        )

        val match = vm.findExistingDuplicateMatch(
            song = targetSong,
            type = DownloadType.FULL_VIDEO,
            downloadsSnapshot = listOf(existingDl),
            localFilesSnapshot = emptyList()
        )
        assertEquals("فيديو موجود مسبقاً", match?.existingTitle)
        assertEquals("التنزيلات", match?.existingFolderName)
        assertEquals("dl_dup_1", match?.existingDownloadedMedia?.id)
    }

    @Test
    fun sharedPlaylistSave_savesAllVideosWhenNoneSelected_andSurvivesCacheClear_andRespectsSelection() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dao = AppDatabase.getDatabase(app).appDao()
        val playlistId = "PLShareTest12345678"
        val expectedSavedId = "yt_pl_$playlistId"
        val songs = listOf(
            Song(
                id = "yt_shareVid1",
                title = "Video 1",
                arabicTitle = "الفيديو الأول",
                category = SongCategory.LATEST,
                youtubeVideoId = "shareVid1",
                externalUrl = "https://www.youtube.com/watch?v=shareVid1"
            ),
            Song(
                id = "yt_shareVid2",
                title = "Video 2",
                arabicTitle = "الفيديو الثاني",
                category = SongCategory.IMPORTED,
                youtubeVideoId = "shareVid2",
                externalUrl = "https://www.youtube.com/watch?v=shareVid2"
            ),
            Song(
                id = "yt_shareVid3",
                title = "Video 3",
                arabicTitle = "الفيديو الثالث",
                category = SongCategory.LATEST,
                youtubeVideoId = "shareVid3",
                externalUrl = "https://www.youtube.com/watch?v=shareVid3"
            )
        )

        // 1. No videos selected -> entire playlist with ALL 3 videos is saved
        val savedAllCount = ShareReceiverActivity.saveSharedPlaylistToDatabase(
            context = app,
            playlistId = playlistId,
            playlistTitle = "قائمة مشاركة كاملة",
            allPlaylistSongs = songs,
            selectedVideoKeys = emptySet()
        )
        assertEquals(3, savedAllCount)

        val storedPlaylists = dao.getAllPlaylists().first()
        assertTrue(storedPlaylists.any { it.id == expectedSavedId && it.name == "قائمة مشاركة كاملة" })

        val storedItemsAll = dao.getItemsForPlaylist(expectedSavedId).first()
        assertEquals(listOf("yt_shareVid1", "yt_shareVid2", "yt_shareVid3"), storedItemsAll.map { it.songId })

        // 2. Feed cache refresh (clearCachedChannelMedia) MUST NOT wipe songs belonging to saved playlists
        dao.clearCachedChannelMedia()
        val survivingCache = dao.getAllCachedChannelMediaOnce()
        assertTrue(survivingCache.any { it.id == "yt_shareVid1" })
        assertTrue(survivingCache.any { it.id == "yt_shareVid2" && it.categoryName != SongCategory.IMPORTED.name })
        assertTrue(survivingCache.any { it.id == "yt_shareVid3" })

        // 3. Specific video selected -> updates playlist to contain only the selected video
        val savedSelectedCount = ShareReceiverActivity.saveSharedPlaylistToDatabase(
            context = app,
            playlistId = playlistId,
            playlistTitle = "قائمة مشاركة محددة",
            allPlaylistSongs = songs,
            selectedVideoKeys = setOf("shareVid2")
        )
        assertEquals(1, savedSelectedCount)
        val storedItemsSelected = dao.getItemsForPlaylist(expectedSavedId).first()
        assertEquals(listOf("yt_shareVid2"), storedItemsSelected.map { it.songId })
    }
}
