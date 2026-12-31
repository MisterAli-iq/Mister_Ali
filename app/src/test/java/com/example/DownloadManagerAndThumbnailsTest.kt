package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DownloadEngineManager
import com.example.data.SettingsManager
import com.example.data.cache.AppCacheManager
import com.example.data.local.AppDatabase
import com.example.data.local.DownloadEntity
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaThumbnailHelper
import com.example.model.AppSettings
import com.example.model.DownloadProgressState
import com.example.model.DownloadStatus
import com.example.model.DownloadStorageLocation
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.PreferredQuality
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RahmaRiadTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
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
class DownloadManagerAndThumbnailsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun midpointFrameComputation_returnsExactHalfDurationAndSafeFallback() {
        // 120 seconds -> exact midpoint = 60 seconds = 60,000,000 microseconds
        assertEquals(60_000_000L, LocalMediaThumbnailHelper.computeMidpointFrameTimeUs(120_000L))
        // Short 400ms video -> safely bounded to >= 250ms
        assertEquals(250_000L, LocalMediaThumbnailHelper.computeMidpointFrameTimeUs(400L))
        // Unknown 0ms duration -> safe 1.5s fallback
        assertEquals(1_500_000L, LocalMediaThumbnailHelper.computeMidpointFrameTimeUs(0L))
    }

    @Test
    fun appCacheManager_lowResPreviewUrl_createsLightweightPreviewFirst() {
        assertEquals(
            "https://i.ytimg.com/vi/abc123/default.jpg",
            AppCacheManager.lowResPreviewUrl("https://i.ytimg.com/vi/abc123/maxresdefault.jpg")
        )
        assertEquals(
            "https://yt3.ggpht.com/ytc/avatar_key=s48-c-k-c0x00ffffff-no-rj",
            AppCacheManager.lowResPreviewUrl("https://yt3.ggpht.com/ytc/avatar_key=s800-c-k-c0x00ffffff-no-rj")
        )
    }

    @Test
    fun downloadProgressState_computesEtaAndRetryAttemptsCorrectly() {
        val song = Song(id = "s1", title = "Song", arabicTitle = "أغنية", category = SongCategory.LATEST)
        val state = DownloadProgressState(
            song = song,
            downloadType = DownloadType.FULL_VIDEO,
            percent = 50,
            downloadedBytes = 5_000_000L,
            totalBytes = 10_000_000L,
            speedBytesPerSec = 500_000L, // 10 seconds remaining
            isPaused = false,
            downloadId = "dl_1",
            status = DownloadStatus.DOWNLOADING
        )
        assertEquals("10 ث", state.remainingTimeFormatted)

        assertEquals(1, AppSettings.computeEffectiveRetryAttempts(autoRetryEnabled = false, configuredCount = 5))
        assertEquals(1, AppSettings.computeEffectiveRetryAttempts(autoRetryEnabled = true, configuredCount = 1))
        assertEquals(3, AppSettings.computeEffectiveRetryAttempts(autoRetryEnabled = true, configuredCount = 3))
        assertEquals(5, AppSettings.computeEffectiveRetryAttempts(autoRetryEnabled = true, configuredCount = 5))
        assertEquals(
            Int.MAX_VALUE,
            AppSettings.computeEffectiveRetryAttempts(autoRetryEnabled = true, configuredCount = AppSettings.RETRY_UNLIMITED)
        )
    }

    @Test
    fun settingsManager_persistsAutoRetryCountAcrossInstances() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mgr = SettingsManager(context)
        assertEquals(3, mgr.settings.value.downloadAutoRetryCount)

        mgr.setDownloadAutoRetryCount(5)
        assertEquals(5, SettingsManager(context).settings.value.downloadAutoRetryCount)

        mgr.setDownloadAutoRetryCount(AppSettings.RETRY_UNLIMITED)
        assertEquals(AppSettings.RETRY_UNLIMITED, SettingsManager(context).settings.value.downloadAutoRetryCount)

        mgr.setDownloadAutoRetryCount(1)
        assertEquals(1, SettingsManager(context).settings.value.downloadAutoRetryCount)
    }

    @Test
    fun roomDao_tracksDownloadStatusesProgressThumbnailsAndRename() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.appDao()

        try {
            val entity = DownloadEntity(
                downloadId = "dl_room_1",
                songId = "song_1",
                title = "عنوان قديم",
                downloadType = DownloadType.FULL_VIDEO.name,
                fileSizeFormatted = "4.0 MB",
                downloadedAt = 1_700_000_000_000L,
                durationFormatted = "3:20",
                localFilePath = "/tmp/rahma_dl_room_1.mp4",
                status = DownloadStatus.PAUSED.name,
                progressPercent = 40,
                downloadedBytes = 4_000_000L,
                totalBytes = 10_000_000L,
                sourceUrl = "https://www.youtube.com/watch?v=abc123",
                youtubeVideoId = "abc123",
                thumbnailUrl = "https://i.ytimg.com/vi/abc123/hqdefault.jpg",
                thumbnailLocalPath = "/tmp/thumbs/dl_room_1.jpg"
            )
            dao.saveDownload(entity)

            assertFalse(dao.isSongDownloaded("song_1").first())
            val saved = dao.getDownloadById("dl_room_1")
            assertNotNull(saved)
            assertEquals(DownloadStatus.PAUSED.name, saved?.status)
            assertEquals("/tmp/thumbs/dl_room_1.jpg", saved?.thumbnailLocalPath)

            dao.updateDownloadProgress(
                downloadId = "dl_room_1",
                status = DownloadStatus.COMPLETED.name,
                percent = 100,
                downloadedBytes = 10_000_000L,
                totalBytes = 10_000_000L,
                sizeFormatted = "9.5 MB"
            )
            assertTrue(dao.isSongDownloaded("song_1").first())

            dao.insertLocalFiles(
                listOf(
                    LocalFileEntity(
                        id = "dl_local_dl_room_1",
                        uriString = "file:///tmp/rahma_dl_room_1.mp4",
                        displayName = "عنوان قديم",
                        sizeFormatted = "9.5 MB",
                        mimeType = "video/mp4",
                        durationFormatted = "3:20",
                        mediaType = "VIDEO",
                        folderName = "التنزيلات",
                        folderPath = "/tmp/rahma_dl_room_1.mp4",
                        thumbnailLocalPath = "/tmp/thumbs/dl_room_1.jpg"
                    )
                )
            )
            dao.updateDownloadTitleAndPath("dl_room_1", "عنوان جديد", "/tmp/new_name.mp4")
            dao.updateLocalFileTitleAndPath(
                oldFolderPath = "/tmp/rahma_dl_room_1.mp4",
                oldUriString = "file:///tmp/rahma_dl_room_1.mp4",
                newTitle = "عنوان جديد",
                newUriString = "file:///tmp/new_name.mp4",
                newFolderPath = "/tmp/new_name.mp4"
            )

            val renamedDl = dao.getDownloadById("dl_room_1")
            assertEquals("عنوان جديد", renamedDl?.title)
            assertEquals("/tmp/new_name.mp4", renamedDl?.localFilePath)
            assertEquals("عنوان جديد", dao.getAllLocalFilesOnce().first().displayName)
        } finally {
            db.close()
        }
    }

    @Test
    fun shareReceiverActivity_extractsYoutubeAndGeneralMediaUrls() {
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            ShareReceiverActivity.extractSharedYouTubeUrl("شاهد الفيديو https://www.youtube.com/watch?v=dQw4w9WgXcQ)")
        )
        assertEquals(
            "https://cdn.example.com/media/clip.mp4",
            ShareReceiverActivity.extractSharedMediaUrl("تنزيل مباشر https://cdn.example.com/media/clip.mp4.")
        )
    }

    @Test
    fun downloadsScreen_displaysAllStatusesAndManagerActions() {
        val pausedCalls = mutableListOf<String>()
        val resumedCalls = mutableListOf<String>()
        val retriedCalls = mutableListOf<Pair<String, Boolean>>()
        val cancelledCalls = mutableListOf<String>()
        val renamedCalls = mutableListOf<Pair<String, String>>()
        val deletedCalls = mutableListOf<String>()

        val items = listOf(
            DownloadedMedia(
                id = "dl_active",
                songId = "s_active",
                title = "فيديو جاري التحميل",
                downloadType = DownloadType.FULL_VIDEO,
                fileSizeFormatted = "3.0 MB / 10.0 MB",
                downloadedAt = 4000L,
                durationFormatted = "3:00",
                localFilePath = "/tmp/dl_active.mp4",
                status = DownloadStatus.DOWNLOADING,
                progressPercent = 30
            ),
            DownloadedMedia(
                id = "dl_paused",
                songId = "s_paused",
                title = "مقطع متوقف مؤقتاً",
                downloadType = DownloadType.FULL_VIDEO,
                fileSizeFormatted = "5.0 MB / 10.0 MB",
                downloadedAt = 3000L,
                durationFormatted = "4:00",
                localFilePath = "/tmp/dl_paused.mp4",
                status = DownloadStatus.PAUSED,
                progressPercent = 50
            ),
            DownloadedMedia(
                id = "dl_failed",
                songId = "s_failed",
                title = "ملف متعثر",
                downloadType = DownloadType.AUDIO_ONLY,
                fileSizeFormatted = "1.2 MB",
                downloadedAt = 2000L,
                durationFormatted = "2:30",
                localFilePath = "/tmp/dl_failed.m4a",
                status = DownloadStatus.FAILED,
                progressPercent = 20,
                errorMessage = "انتهت صلاحية الرابط"
            ),
            DownloadedMedia(
                id = "dl_done",
                songId = "s_done",
                title = "ملف مكتمل جاهز",
                downloadType = DownloadType.FULL_VIDEO,
                fileSizeFormatted = "18.5 MB",
                downloadedAt = 1000L,
                durationFormatted = "5:10",
                localFilePath = "/tmp/dl_done.mp4",
                status = DownloadStatus.COMPLETED,
                progressPercent = 100
            )
        )

        val liveMap = mapOf(
            "dl_active" to DownloadProgressState(
                song = Song(id = "s_active", title = "Active", arabicTitle = "فيديو جاري التحميل"),
                downloadType = DownloadType.FULL_VIDEO,
                percent = 35,
                downloadedBytes = 3_500_000L,
                totalBytes = 10_000_000L,
                speedBytesPerSec = 500_000L,
                isPaused = false,
                downloadId = "dl_active",
                status = DownloadStatus.DOWNLOADING
            )
        )

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = items,
                    selectedTopTab = 0,
                    isDownloadsGridView = false,
                    activeDownloadsMap = liveMap,
                    onPauseDownloadId = { pausedCalls += it },
                    onResumeDownloadId = { resumedCalls += it },
                    onRetryDownloadId = { id, renew -> retriedCalls += (id to renew) },
                    onCancelDownloadId = { cancelledCalls += it },
                    onRenameDownload = { media, newName -> renamedCalls += (media.id to newName) },
                    onPlayOffline = {},
                    onDeleteDownload = { deletedCalls += it.id },
                    onGoToHome = {}
                )
            }
        }

        // Default filter is VIDEO_ONLY: video downloads appear immediately, audio download waits until ALL is selected
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("downloads_list").assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_failed").assertDoesNotExist()

        // Active item shows جاري + Pause + options menu (⋮)
        composeRule.onNodeWithTag("downloads_list").performScrollToNode(hasTestTag("download_list_card_dl_active"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_status_dl_active", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("download_options_dl_active").assertIsDisplayed()
        composeRule.onNodeWithTag("download_pause_dl_active").performScrollTo().performClick()
        assertEquals(listOf("dl_active"), pausedCalls)

        // Paused item shows متوقف مؤقتاً + Resume + options menu (⋮)
        composeRule.onNodeWithTag("downloads_list").performScrollToNode(hasTestTag("download_list_card_dl_paused"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_status_dl_paused", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("download_options_dl_paused").assertIsDisplayed()
        composeRule.onNodeWithTag("download_resume_dl_paused").performScrollTo().performClick()
        assertEquals(listOf("dl_paused"), resumedCalls)

        // Completed item supports Rename dialog + Delete via ⋮ options menu
        composeRule.onNodeWithTag("downloads_list").performScrollToNode(hasTestTag("download_list_card_dl_done"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_options_dl_done").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_rename_dl_done").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_rename_input").performTextReplacement("فيديو جديد")
        composeRule.onNodeWithTag("download_rename_confirm").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("dl_done" to "فيديو جديد"), renamedCalls)

        composeRule.onNodeWithTag("download_options_dl_done").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_delete_dl_done").assertIsDisplayed().performClick()
        assertEquals(listOf("dl_done"), deletedCalls)

        // Switch media filter to ALL via Sort dialog so AUDIO_ONLY failed item becomes visible
        composeRule.onNodeWithTag("library_sort_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_sort_filter_all").performScrollTo().performClick()
        composeRule.onNodeWithTag("library_sort_done_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Failed item shows فاشل and puts Retry + Renew Link + Cancel inside options menu (⋮)
        composeRule.onNodeWithTag("downloads_list").performScrollToNode(hasTestTag("download_list_card_dl_failed"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_retry_dl_failed").assertDoesNotExist()
        composeRule.onNodeWithTag("download_renew_dl_failed").assertDoesNotExist()
        composeRule.onNodeWithTag("download_cancel_dl_failed").assertDoesNotExist()

        composeRule.onNodeWithTag("download_options_dl_failed").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_retry_dl_failed").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("download_options_dl_failed").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_renew_dl_failed").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("download_options_dl_failed").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_cancel_dl_failed").assertIsDisplayed().performClick()
        assertEquals(listOf("dl_failed" to false, "dl_failed" to true), retriedCalls)
        assertEquals(listOf("dl_failed"), cancelledCalls)
    }

    @Test
    fun downloadEngineManager_usesVideoFolder_andPreventsDuplicateDownloads(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val videoDir = DownloadEngineManager.downloadsDir(context)
        assertEquals("Video", videoDir.name)

        val existingFile = java.io.File(videoDir, "existing_song_dedup.mp4").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }
        val dao = AppDatabase.getDatabase(context).appDao()
        val existingId = "dl_existing_dedup"
        dao.saveDownload(
            DownloadEntity(
                downloadId = existingId,
                songId = "song_dedup_1",
                title = "فيديو محفوظ مسبقاً",
                downloadType = DownloadType.FULL_VIDEO.name,
                fileSizeFormatted = "1.0 MB",
                downloadedAt = 1000L,
                durationFormatted = "2:30",
                localFilePath = existingFile.absolutePath,
                status = DownloadStatus.COMPLETED.name,
                progressPercent = 100,
                downloadedBytes = 4L,
                totalBytes = 4L,
                youtubeVideoId = "dedupYtId1"
            )
        )

        val duplicateRequestSong = Song(
            id = "song_dedup_different_local_id",
            title = "Dedup Test",
            arabicTitle = "فيديو محفوظ مسبقاً",
            youtubeVideoId = "dedupYtId1"
        )
        val returnedId = DownloadEngineManager.startOrEnqueueDownload(
            context = context,
            song = duplicateRequestSong,
            type = DownloadType.FULL_VIDEO,
            downloadQuality = PreferredQuality.HIGH,
            storageLocation = DownloadStorageLocation.APP_ONLY,
            autoRetryEnabled = true,
            autoRetryMaxCount = 3
        )
        assertEquals(existingId, returnedId)
        val allDownloads = dao.getAllDownloadsOnce()
        assertEquals(1, allDownloads.count { it.youtubeVideoId == "dedupYtId1" })
        dao.deleteDownload(existingId)
        existingFile.delete()
    }

    @Test
    fun settingsScreen_retryCountChips_updateSettingCorrectly() {
        var latestSettings = AppSettings()
        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = latestSettings,
                    localFiles = emptyList(),
                    onSaveAllSettings = { latestSettings = it },
                    onResetAllSettings = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("accordion_downloads_cache").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_retry_count_unlimited").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppSettings.RETRY_UNLIMITED, latestSettings.downloadAutoRetryCount)
        assertTrue(latestSettings.autoRetryDownload)

        composeRule.onNodeWithTag("settings_retry_count_5").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(5, latestSettings.downloadAutoRetryCount)
    }

    @Test
    fun customDownloadFolder_scansAndSyncsVideosIntoLibraryDownloadsWithoutDuplicates() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val rootA = File(context.cacheDir, "custom_dl_test_a_${System.currentTimeMillis()}").apply { mkdirs() }
        val rootB = File(context.cacheDir, "custom_dl_test_b_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val repo = com.example.data.RahmaRepository(context, db.appDao())

            // Create app folder structure <AppName>/الفيديو and <AppName>/الصوت plus files outside app folders
            val (appDirA, videoSubdirA, audioSubdirA) = com.example.data.DownloadFolderManager.ensureFolderStructureOnFileSystem(rootA)
            val outsideRootVideo = File(rootA, "مقطع خارجي.mp4").apply { writeBytes(ByteArray(8192) { 0x11 }) }
            val outsideSiblingDir = File(rootA, "WhatsApp").apply { mkdirs() }
            File(outsideSiblingDir, "واتساب.mp4").writeBytes(ByteArray(8192) { 0x12 })
            File(appDirA, "مباشر_بدون_مجلد_فرعي.mp4").writeBytes(ByteArray(8192) { 0x13 })

            val nestedVideo = File(videoSubdirA, "حفلة كاملة.mkv").apply { writeBytes(ByteArray(16384) { 0x22 }) }
            val secondAppVideo = File(videoSubdirA, "فيديو التطبيق.mp4").apply { writeBytes(ByteArray(12288) { 0x23 }) }
            File(videoSubdirA, "incomplete.mp4.part").writeBytes(ByteArray(4096) { 0x33 })
            File(videoSubdirA, "wrong_place_audio.mp3").writeBytes(ByteArray(4096) { 0x34 })
            File(videoSubdirA, "empty_video.mp4").writeBytes(ByteArray(0))

            val appAudio = File(audioSubdirA, "نشيد صوتي.m4a").apply { writeBytes(ByteArray(4096) { 0x44 }) }
            File(audioSubdirA, "wrong_place_video.mp4").writeBytes(ByteArray(8192) { 0x45 })

            // Add an existing native app download pointing at nestedVideo -> must NOT be duplicated!
            val nativeUri = android.net.Uri.fromFile(nestedVideo).toString()
            db.appDao().saveDownload(
                DownloadEntity(
                    downloadId = "native_dl_1",
                    songId = "song_native_1",
                    title = "حفلة كاملة (منزّل من التطبيق)",
                    downloadType = DownloadType.FULL_VIDEO.name,
                    fileSizeFormatted = "16 KB",
                    downloadedAt = 5000L,
                    durationFormatted = "4:10",
                    localFilePath = nativeUri,
                    status = DownloadStatus.COMPLETED.name,
                    progressPercent = 100
                )
            )

            // Sync rootA -> should find ONLY: nestedVideo (native, deduplicated) + secondAppVideo (FULL_VIDEO) + appAudio (AUDIO_ONLY)
            val syncedCountA = repo.syncCustomDownloadFolderVideos(rootA.absolutePath)
            assertEquals(3, syncedCountA)

            val allAfterA = repo.getAllDownloads().first()
            assertEquals("Should contain 1 native + 1 app Video + 1 app Audio (zero outside/cross-folder files)", 3, allAfterA.size)
            assertFalse("Outside root video must NEVER be included", allAfterA.any { it.title.contains("مقطع خارجي") })
            assertFalse("Sibling WhatsApp video must NEVER be included", allAfterA.any { it.title.contains("واتساب") })
            assertFalse("Video directly in app root (outside الفيديو) must NEVER be included", allAfterA.any { it.title.contains("مباشر") })
            assertFalse("Audio placed inside Video folder must NEVER be included", allAfterA.any { it.localFilePath.contains("wrong_place_audio") })
            assertFalse("Video placed inside Audio folder must NEVER be included", allAfterA.any { it.localFilePath.contains("wrong_place_video") })

            val syncedAppVideo = allAfterA.firstOrNull { it.localFilePath == android.net.Uri.fromFile(secondAppVideo).toString() }
            assertNotNull(syncedAppVideo)
            assertEquals("فيديو التطبيق", syncedAppVideo?.title)
            assertEquals(DownloadType.FULL_VIDEO, syncedAppVideo?.downloadType)
            assertEquals(DownloadStatus.COMPLETED, syncedAppVideo?.status)

            val syncedAppAudio = allAfterA.firstOrNull { it.localFilePath == android.net.Uri.fromFile(appAudio).toString() }
            assertNotNull(syncedAppAudio)
            assertEquals("نشيد صوتي", syncedAppAudio?.title)
            assertEquals(DownloadType.AUDIO_ONLY, syncedAppAudio?.downloadType)
            assertEquals(DownloadStatus.COMPLETED, syncedAppAudio?.status)

            // Switch to folder B with app Video subfolder containing 1 new video -> old synced rows removed, native stays
            val (_, videoSubdirB, _) = com.example.data.DownloadFolderManager.ensureFolderStructureOnFileSystem(rootB)
            val videoB = File(videoSubdirB, "فيديو المجلد الجديد.mp4").apply { writeBytes(ByteArray(10240) { 0x55 }) }
            val syncedCountB = repo.syncCustomDownloadFolderVideos(rootB.absolutePath)
            assertEquals(1, syncedCountB)

            val allAfterB = repo.getAllDownloads().first()
            assertEquals(2, allAfterB.size)
            assertTrue(allAfterB.any { it.id == "native_dl_1" })
            assertTrue(allAfterB.any { it.title == "فيديو المجلد الجديد" && it.localFilePath == android.net.Uri.fromFile(videoB).toString() })
            assertTrue("Switching folders must never delete real user video files on disk", outsideRootVideo.exists())
        } finally {
            db.close()
            rootA.deleteRecursively()
            rootB.deleteRecursively()
        }
    }

    @Test
    fun customDownloadFolder_recognizesCatalogChannelNameThumbnailAndFolder() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val folderRoot = File(context.cacheDir, "custom_dl_recog_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val repo = com.example.data.RahmaRepository(context, db.appDao())
            db.appDao().insertCachedChannelMedia(
                listOf(
                    com.example.data.local.CachedChannelMediaEntity(
                        id = "yt_recog_song_1",
                        title = "رحمة رياض - الكوكب",
                        videoId = "dQw4w9WgXcQ",
                        sourceUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                        thumbnailUrl = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
                        publishedAt = "2024-01-01",
                        viewsCount = "1M",
                        description = "",
                        isShort = false,
                        categoryName = "LATEST",
                        channelName = "Rahma Riad | رحمة رياض",
                        channelHandle = "@RahmaRiad",
                        isOfficialChannel = true,
                        durationText = "3:45"
                    )
                )
            )
            val (_, videoSubdir, _) = com.example.data.DownloadFolderManager.ensureFolderStructureOnFileSystem(folderRoot)
            File(videoSubdir, "رحمة رياض - الكوكب_full_video.mp4").writeBytes(ByteArray(12_288) { 0x4A })

            val count = repo.syncCustomDownloadFolderVideos(folderRoot.absolutePath)
            assertEquals(1, count)

            val synced = repo.getAllDownloads().first().first()
            assertEquals("Rahma Riad | رحمة رياض", synced.channelName)
            assertEquals("dQw4w9WgXcQ", synced.youtubeVideoId)
            assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", synced.thumbnailUrl)
            assertEquals("3:45", synced.durationFormatted)
            assertTrue(synced.folderName.contains(com.example.data.DownloadFolderManager.VIDEO_SUBFOLDER_NAME))
            assertEquals(DownloadStatus.COMPLETED, synced.status)
        } finally {
            db.close()
            folderRoot.deleteRecursively()
        }
    }

    @Test
    fun duplicateDetection_matchesByTitleAndDurationAcrossDownloadsAndLocalFolders() {
        assertTrue(
            com.example.data.DownloadFolderManager.isMatchingTitleAndDuration(
                titleA = "أغنية جديدة رائعة",
                durationSecA = 215,
                titleB = "اغنيه جديده رائعه_full_video.mp4",
                durationSecB = 217
            )
        )
        assertFalse(
            "Different duration (>5s apart) must not falsely match as duplicate",
            com.example.data.DownloadFolderManager.isMatchingTitleAndDuration(
                titleA = "أغنية جديدة رائعة",
                durationSecA = 215,
                titleB = "أغنية جديدة رائعة",
                durationSecB = 340
            )
        )
        assertEquals(225, com.example.data.DownloadFolderManager.parseDurationToSeconds("3:45"))
        assertEquals(3661, com.example.data.DownloadFolderManager.parseDurationToSeconds("1:01:01"))
    }

    @Test
    fun downloadVideoMuxed_pairsMatchedWebmForVp9Only2160pAndNeverMixesContainers() {
        val sd = org.json.JSONObject(
            """
            {
              "formats": [
                {
                  "url": "https://cdn.example/prog_360.mp4",
                  "mimeType": "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",
                  "width": 640,
                  "height": 360,
                  "qualityLabel": "360p",
                  "bitrate": 600000
                }
              ],
              "adaptiveFormats": [
                {
                  "url": "https://cdn.example/v_2160_vp9.webm",
                  "mimeType": "video/webm; codecs=\"vp9\"",
                  "width": 3840,
                  "height": 2160,
                  "qualityLabel": "2160p",
                  "bitrate": 12000000
                },
                {
                  "url": "https://cdn.example/v_1080_avc.mp4",
                  "mimeType": "video/mp4; codecs=\"avc1.640028\"",
                  "width": 1920,
                  "height": 1080,
                  "qualityLabel": "1080p",
                  "bitrate": 3500000
                },
                {
                  "url": "https://cdn.example/v_240_avc.mp4",
                  "mimeType": "video/mp4; codecs=\"avc1.4d4015\"",
                  "width": 426,
                  "height": 240,
                  "qualityLabel": "240p",
                  "bitrate": 300000
                },
                {
                  "url": "https://cdn.example/a_aac.m4a",
                  "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                  "bitrate": 128000
                },
                {
                  "url": "https://cdn.example/a_opus.webm",
                  "mimeType": "audio/webm; codecs=\"opus\"",
                  "bitrate": 160000
                }
              ]
            }
            """.trimIndent()
        )

        val picked4k = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "dQw4w9WgXcQ",
            originalPageUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            streamingData = sd,
            preferredQuality = PreferredQuality.HIGH,
            targetHeightPx = 2160,
            verifyNetworkStream = false,
            downloadMode = com.example.data.remote.DownloadTargetMode.VIDEO_MUXED
        )
        assertEquals("https://cdn.example/v_2160_vp9.webm", picked4k?.downloadVideoUrl)
        assertEquals("https://cdn.example/a_opus.webm", picked4k?.pairedAudioUrl)
        assertEquals("video/webm", picked4k?.videoMimeType)
        assertEquals("audio/webm", picked4k?.audioMimeType)

        val picked1080 = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "dQw4w9WgXcQ",
            originalPageUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            streamingData = sd,
            preferredQuality = PreferredQuality.HIGH,
            targetHeightPx = 1080,
            verifyNetworkStream = false,
            downloadMode = com.example.data.remote.DownloadTargetMode.VIDEO_MUXED
        )
        assertEquals("https://cdn.example/v_1080_avc.mp4", picked1080?.downloadVideoUrl)
        assertEquals("https://cdn.example/a_aac.m4a", picked1080?.pairedAudioUrl)
        assertEquals("video/mp4", picked1080?.videoMimeType)
        assertEquals("audio/mp4", picked1080?.audioMimeType)

        val picked240 = com.example.data.remote.MediaStreamResolver.parseAndPickYouTubeStreamingData(
            videoId = "dQw4w9WgXcQ",
            originalPageUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            streamingData = sd,
            preferredQuality = PreferredQuality.DATA_SAVER,
            targetHeightPx = 240,
            verifyNetworkStream = false,
            downloadMode = com.example.data.remote.DownloadTargetMode.VIDEO_MUXED
        )
        assertEquals("https://cdn.example/v_240_avc.mp4", picked240?.downloadVideoUrl)
        assertEquals("https://cdn.example/a_aac.m4a", picked240?.pairedAudioUrl)
    }

    @Test
    fun localFolderScanAndThumbnails_enforcesGlobalBoundsUniqueIdsAndSafeMemoryLimits() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Thumbnail cache must stay safely bounded (<= 24 MB, never hardcoded 96 MB)
        assertTrue(
            "Thumbnail LruCache must stay bounded at <= 24 MB to prevent OOM",
            LocalMediaThumbnailHelper.maxThumbnailCacheBytes in (8 * 1024 * 1024)..(24 * 1024 * 1024)
        )

        // 2. Corrupt / unreadable video URI must never throw
        val missingFrame = LocalMediaThumbnailHelper.getRealVideoFrame(
            context = context,
            uriString = "content://invalid.authority/tree/bad/document/missing.mp4",
            localFilePath = "/non/existent/path/video.mp4"
        )
        assertEquals(null, missingFrame)

        // 3. Deeply nested local folder tree respects maxDepth, maxFiles, and global probe budget
        val testRoot = File(context.cacheDir, "bounded_scan_test_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            var currentDir = testRoot
            for (level in 0..8) {
                File(currentDir, "clip_level_${level}_a.mp4").writeBytes(ByteArray(1024 + level) { 0x1A })
                File(currentDir, "clip_level_${level}_b.mkv").writeBytes(ByteArray(2048 + level) { 0x2B })
                currentDir = File(currentDir, "sub_$level").apply { mkdirs() }
            }
            val output = linkedMapOf<String, LocalFileEntity>()
            val probeCounter = IntArray(1)
            com.example.data.local.LocalMediaScanner.scanDirectoryTreeBounded(
                context = context,
                rootDirectory = testRoot,
                output = output,
                globalProbeCount = probeCounter,
                maxDepth = 3,
                maxFiles = 6,
                maxProbes = 2
            )

            assertEquals("Scan must stop once maxFiles is reached", 6, output.size)
            assertTrue("Global metadata probe counter must never exceed maxProbes", probeCounter[0] <= 2)
            assertEquals("All scanned local file IDs must be strictly unique", output.size, output.values.map { it.id }.toSet().size)
            assertTrue(
                "Files deeper than maxDepth=3 must not be scanned",
                output.values.none { it.displayName.contains("level_5") || it.displayName.contains("level_6") }
            )

            // 4. Invalid/revoked SAF tree URI during full device scan must fail gracefully without crashing
            val scanned = com.example.data.local.LocalMediaScanner.scanAllDeviceMedia(
                context = context,
                grantedFolderUris = setOf("content://com.android.externalstorage.documents/tree/primary%3AFakeMissing")
            )
            assertNotNull(scanned)
        } finally {
            testRoot.deleteRecursively()
        }
    }
}

