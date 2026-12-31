package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DownloadFolderManager
import com.example.data.DownloadedVideoRecognizer
import com.example.data.RahmaRepository
import com.example.data.RecognizedVideoCandidate
import com.example.data.firebase.UserCloudDownload
import com.example.data.firebase.UserWatchHistory
import com.example.data.local.AppDatabase
import com.example.data.local.DownloadEntity
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaScanner
import com.example.model.AppSettings
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.viewmodel.AuthUserUi
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class VideoRecognitionAndCloudSyncTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun fullVideoSuffix_isRecognizedAsVideoAndCleanedProperly() {
        assertTrue(DownloadFolderManager.hasFullVideoSuffix("رحمة رياض - الكوكب_full_video.mp4"))
        assertTrue(DownloadFolderManager.hasFullVideoSuffix("مقطع بدون امتداد_full_video"))
        assertFalse(DownloadFolderManager.hasFullVideoSuffix("مقطع عادي.mp4"))

        assertTrue(DownloadFolderManager.isVideoDocument("رحمة رياض - الكوكب_full_video", ""))
        assertEquals(
            "VIDEO",
            LocalMediaScanner.classifyMediaType(
                mimeType = "application/octet-stream",
                fileName = "باسم الكربلائي - قصيدة_full_video"
            )
        )
        assertEquals(
            "رحمة رياض - الكوكب",
            DownloadFolderManager.cleanRecognizedVideoTitle("رحمة رياض - الكوكب_full_video.mp4")
        )
        assertEquals("", DownloadedVideoRecognizer.sanitizeChannelName("(ملف محلي)"))
        assertEquals("", DownloadedVideoRecognizer.sanitizeChannelName("ملف محلي"))
        assertEquals("Rahma Riad | رحمة رياض", DownloadedVideoRecognizer.sanitizeChannelName("Rahma Riad | رحمة رياض"))
    }

    @Test
    fun truncated44CharFullVideoTitle_matchesAndRestoresFullTitleChannelAndThumb() {
        val fullTitle = "رحمة رياض - الكوكب (فيديو كليب حصري من الألبوم الجديد الرسمي)"
        val exportedStem = fullTitle.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF\\s_-]"), "").take(44)
        val exportedFileName = "${exportedStem}_full_video.mp4"

        val candidate = RecognizedVideoCandidate(
            videoId = "abc123XYZ09",
            title = fullTitle,
            channelName = "Rahma Riad | رحمة رياض",
            thumbnailUrl = "https://i.ytimg.com/vi/abc123XYZ09/hqdefault.jpg",
            durationFormatted = "4:12",
            durationSeconds = 252
        )

        val matched = DownloadedVideoRecognizer.findBestCandidateMatch(
            rawTitle = exportedFileName,
            durationSec = 251,
            knownYoutubeId = "",
            candidates = listOf(candidate)
        )
        assertNotNull("Expected 44-char truncated _full_video file to match full candidate", matched)
        assertEquals("abc123XYZ09", matched?.videoId)
        assertEquals("Rahma Riad | رحمة رياض", matched?.channelName)
        assertEquals(fullTitle, DownloadedVideoRecognizer.resolveRestoredTitle(exportedFileName, matched!!))
    }

    @Test
    fun recognizeAndEnrichAll_recoversFullVideoAfterAppDataClearViaOnlineLookup() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.appDao()

        try {
            val fullTitle = "باسم الكربلائي - يا حسين يا مظلوم الإصدار الرسمي الكامل"
            val truncatedStem = fullTitle.take(44)
            // Simulate app reopened right after clearing app data: downloads & catalog are empty,
            // only a discovered _full_video file exists in local_files without publisher/thumbnail.
            dao.insertLocalFile(
                LocalFileEntity(
                    id = "media_store_901",
                    displayName = "${truncatedStem}_full_video.mp4",
                    uriString = "content://media/external/video/media/901",
                    mimeType = "video/mp4",
                    folderName = "Video",
                    folderPath = "/storage/emulated/0/Download/Video/${truncatedStem}_full_video.mp4",
                    mediaType = "VIDEO",
                    sizeBytes = 24_500_000L,
                    sizeFormatted = "23.4 MB",
                    durationMs = 315_000L,
                    durationFormatted = "5:15",
                    publisherName = "",
                    thumbnailLocalPath = ""
                )
            )

            val updatedCount = DownloadedVideoRecognizer.recognizeAndEnrichAll(
                context = context,
                dao = dao,
                allowOnlineLookup = true,
                onlineSearcher = { _ ->
                    listOf(
                        RecognizedVideoCandidate(
                            videoId = "bk901VideoX",
                            title = fullTitle,
                            channelName = "باسم الكربلائي | Basim Karbalai",
                            thumbnailUrl = "https://i.ytimg.com/vi/bk901VideoX/hqdefault.jpg",
                            durationFormatted = "5:15",
                            durationSeconds = 315
                        )
                    )
                }
            )

            assertTrue("Expected at least one recovered video update", updatedCount > 0)

            val downloads = dao.getAllDownloadsOnce()
            assertEquals(1, downloads.size)
            val recovered = downloads.first()
            assertEquals(fullTitle, recovered.title)
            assertEquals("باسم الكربلائي | Basim Karbalai", recovered.channelName)
            assertEquals("bk901VideoX", recovered.youtubeVideoId)
            assertEquals("https://i.ytimg.com/vi/bk901VideoX/hqdefault.jpg", recovered.thumbnailUrl)
            assertEquals("5:15", recovered.durationFormatted)
            assertEquals(DownloadStatus.COMPLETED.name, recovered.status)

            val updatedLocal = dao.getAllLocalFilesOnce().first { it.id == "media_store_901" }
            assertEquals(fullTitle, updatedLocal.displayName)
            assertEquals("باسم الكربلائي | Basim Karbalai", updatedLocal.publisherName)
        } finally {
            db.close()
        }
    }

    @Test
    fun recognizeAndEnrichAll_excludesOutsideFullVideosAndPrunesStaleExternalRecognizedRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.appDao()

        try {
            // Outside folders (DCIM & generic Download root) must NEVER be promoted into Library Downloads
            dao.insertLocalFile(
                LocalFileEntity(
                    id = "media_store_outside_dcim",
                    displayName = "camera_clip_full_video.mp4",
                    uriString = "content://media/external/video/media/902",
                    mimeType = "video/mp4",
                    folderName = "Camera",
                    folderPath = "/storage/emulated/0/DCIM/Camera/camera_clip_full_video.mp4",
                    mediaType = "VIDEO",
                    sizeBytes = 12_000_000L,
                    sizeFormatted = "11.4 MB",
                    durationFormatted = "2:10"
                )
            )
            dao.insertLocalFile(
                LocalFileEntity(
                    id = "media_store_outside_dl_root",
                    displayName = "random_download_full_video.mp4",
                    uriString = "content://media/external/video/media/903",
                    mimeType = "video/mp4",
                    folderName = "Download",
                    folderPath = "/storage/emulated/0/Download/random_download_full_video.mp4",
                    mediaType = "VIDEO",
                    sizeBytes = 10_000_000L,
                    sizeFormatted = "9.5 MB",
                    durationFormatted = "1:45"
                )
            )
            // Inside app's Video folder (<AppName>/الفيديو) MUST be promoted
            dao.insertLocalFile(
                LocalFileEntity(
                    id = "media_store_inside_app_video",
                    displayName = "مقطع_داخل_مجلد_التطبيق_full_video.mp4",
                    uriString = "content://media/external/video/media/904",
                    mimeType = "video/mp4",
                    folderName = "الفيديو",
                    folderPath = "/storage/emulated/0/Download/✪Mr. Tubi/الفيديو/مقطع_داخل_مجلد_التطبيق_full_video.mp4",
                    mediaType = "VIDEO",
                    sizeBytes = 15_000_000L,
                    sizeFormatted = "14.3 MB",
                    durationFormatted = "3:20"
                )
            )
            // Seed a stale previously-promoted recognized_full_vid_* row pointing to WhatsApp -> must be pruned
            dao.saveDownload(
                DownloadEntity(
                    downloadId = "${DownloadFolderManager.RECOGNIZED_FULL_VIDEO_DOWNLOAD_ID_PREFIX}stale_wa",
                    songId = "dl_song_stale_wa",
                    title = "واتساب قديم",
                    downloadType = DownloadType.FULL_VIDEO.name,
                    fileSizeFormatted = "5 MB",
                    downloadedAt = 1000L,
                    durationFormatted = "1:20",
                    localFilePath = "/storage/emulated/0/WhatsApp/Media/WhatsApp Video/wa_full_video.mp4",
                    status = DownloadStatus.COMPLETED.name,
                    progressPercent = 100
                )
            )

            DownloadedVideoRecognizer.recognizeAndEnrichAll(
                context = context,
                dao = dao,
                allowOnlineLookup = false
            )

            val downloads = dao.getAllDownloadsOnce()
            assertEquals("Only the video inside <AppName>/الفيديو should remain in Downloads", 1, downloads.size)
            assertTrue(downloads.first().localFilePath.contains("904"))
            assertFalse(downloads.any { it.downloadId.endsWith("stale_wa") })
        } finally {
            db.close()
        }
    }

    @Test
    fun getAllDownloads_onlyReturnsVideosInsideVideoFolder_andExcludesOutsideVideos() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.appDao()
        val repository = RahmaRepository(context = context, dao = dao)

        try {
            val internalVideoFile = File(File(context.filesDir, "Video").apply { mkdirs() }, "inside_app_video.mp4").apply {
                writeBytes(ByteArray(2048) { 0x11 })
            }
            // Videos OUTSIDE Video folder -> MUST NOT appear in Downloads
            dao.saveDownload(
                DownloadEntity(
                    downloadId = "outside_dl_root",
                    songId = "song_outside_1",
                    title = "فيديو خارج مجلد الفيديو في التنزيلات",
                    downloadType = DownloadType.FULL_VIDEO.name,
                    fileSizeFormatted = "10 MB",
                    downloadedAt = 1000L,
                    durationFormatted = "2:00",
                    localFilePath = "/storage/emulated/0/Download/outside_clip.mp4",
                    status = DownloadStatus.COMPLETED.name,
                    progressPercent = 100
                )
            )
            dao.saveDownload(
                DownloadEntity(
                    downloadId = "outside_app_root",
                    songId = "song_outside_2",
                    title = "فيديو في جذر التطبيق خارج الفيديو",
                    downloadType = DownloadType.FULL_VIDEO.name,
                    fileSizeFormatted = "8 MB",
                    downloadedAt = 1500L,
                    durationFormatted = "1:40",
                    localFilePath = "/storage/emulated/0/Download/✪Mr. Tubi/root_clip.mp4",
                    status = DownloadStatus.COMPLETED.name,
                    progressPercent = 100
                )
            )
            dao.saveDownload(
                DownloadEntity(
                    downloadId = "outside_movies",
                    songId = "song_outside_3",
                    title = "فيديو من مجلد Movies",
                    downloadType = DownloadType.FULL_VIDEO.name,
                    fileSizeFormatted = "12 MB",
                    downloadedAt = 2000L,
                    durationFormatted = "3:10",
                    localFilePath = "/storage/emulated/0/Movies/movie_clip.mp4",
                    status = DownloadStatus.COMPLETED.name,
                    progressPercent = 100
                )
            )
            // Videos INSIDE Video folder -> MUST appear in Downloads
            dao.saveDownload(
                DownloadEntity(
                    downloadId = "inside_internal_video",
                    songId = "song_inside_1",
                    title = "فيديو داخل مجلد الفيديو الداخلي",
                    downloadType = DownloadType.FULL_VIDEO.name,
                    fileSizeFormatted = "14 MB",
                    downloadedAt = 3000L,
                    durationFormatted = "3:30",
                    localFilePath = internalVideoFile.absolutePath,
                    status = DownloadStatus.COMPLETED.name,
                    progressPercent = 100
                )
            )
            dao.saveDownload(
                DownloadEntity(
                    downloadId = "inside_custom_video",
                    songId = "song_inside_2",
                    title = "فيديو داخل مجلد الفيديو المخصص",
                    downloadType = DownloadType.FULL_VIDEO.name,
                    fileSizeFormatted = "16 MB",
                    downloadedAt = 4000L,
                    durationFormatted = "4:00",
                    localFilePath = "/storage/emulated/0/Download/✪Mr. Tubi/الفيديو/inside_custom.mp4",
                    status = DownloadStatus.COMPLETED.name,
                    progressPercent = 100,
                    folderName = "Download / ✪Mr. Tubi / الفيديو"
                )
            )

            val visible = repository.getAllDownloads().first()
            assertEquals("Only videos inside the Video folder must be displayed in Downloads", 2, visible.size)
            assertTrue(visible.any { it.id == "inside_internal_video" })
            assertTrue(visible.any { it.id == "inside_custom_video" })
            assertFalse(visible.any { it.id.startsWith("outside_") })
        } finally {
            db.close()
        }
    }

    @Test
    fun repository_enrichLocalDownloadsAndWatchHistoryFromCloud_restoresExactMetadata() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.appDao()
        val repository = RahmaRepository(context = context, dao = dao)

        try {
            val fullTitle = "رحمة رياض - وعد مني فيديو كليب رسمي جديد كامل بدون حذف"
            val truncatedStem = fullTitle.take(44)
            dao.saveDownload(
                DownloadEntity(
                    downloadId = "recognized_full_video_1",
                    songId = "recognized_full_video_1",
                    title = "${truncatedStem}_full_video",
                    downloadType = DownloadType.FULL_VIDEO.name,
                    fileSizeFormatted = "18.2 MB",
                    downloadedAt = 1_700_000_000_000L,
                    durationFormatted = "3:50",
                    localFilePath = "/storage/emulated/0/Download/${truncatedStem}_full_video.mp4",
                    status = DownloadStatus.COMPLETED.name,
                    progressPercent = 100,
                    channelName = ""
                )
            )

            val enriched = repository.enrichLocalDownloadsFromCloud(
                listOf(
                    UserCloudDownload(
                        id = "yt_rr77889900a_full_video",
                        userId = "uid_1",
                        downloadKey = "yt_rr77889900a_full_video",
                        songId = "yt_rr77889900a",
                        title = fullTitle,
                        channelName = "Rahma Riad | رحمة رياض",
                        youtubeVideoId = "rr77889900a",
                        sourceUrl = "https://www.youtube.com/watch?v=rr77889900a",
                        thumbnailUrl = "https://i.ytimg.com/vi/rr77889900a/hqdefault.jpg",
                        durationFormatted = "3:50",
                        downloadType = DownloadType.FULL_VIDEO.name,
                        downloadQuality = "HD_720P",
                        fileSizeFormatted = "18.2 MB",
                        shortClip = false
                    )
                )
            )
            assertEquals(1, enriched)

            val restoredDl = dao.getAllDownloadsOnce().first()
            assertEquals(fullTitle, restoredDl.title)
            assertEquals("Rahma Riad | رحمة رياض", restoredDl.channelName)
            assertEquals("rr77889900a", restoredDl.youtubeVideoId)
            assertEquals("https://i.ytimg.com/vi/rr77889900a/hqdefault.jpg", restoredDl.thumbnailUrl)

            repository.upsertWatchHistoryFromCloud(
                UserWatchHistory(
                    id = "yt_histVideo11",
                    userId = "uid_1",
                    historyKey = "yt_histVideo11",
                    songId = "yt_histVideo11",
                    title = "فيديو من السحابة",
                    channelName = "قناة تجريبية",
                    youtubeVideoId = "histVideo11",
                    externalUrl = "https://www.youtube.com/watch?v=histVideo11",
                    thumbnailUrl = "https://i.ytimg.com/vi/histVideo11/hqdefault.jpg",
                    durationFormatted = "6:20",
                    shortClip = false,
                    mediaType = "VIDEO"
                )
            )

            val recent = dao.getRecentPlayedOnce()
            assertEquals(1, recent.size)
            assertEquals("فيديو من السحابة", recent.first().titleSnapshot)
            assertEquals("قناة تجريبية", recent.first().channelName)
            assertEquals("histVideo11", recent.first().youtubeVideoId)
        } finally {
            db.close()
        }
    }

    @Test
    fun downloadsScreen_showsChannelWithoutLocalLabel_oneByOneCloudRenew_andRedownloadAllInSettingsOnly() {
        var renewedItemId: String? = null
        var redownloadAllClicked = false

        val localRecognized = DownloadedMedia(
            id = "recognized_dl_1",
            songId = "yt_vid01",
            title = "رحمة رياض - الكوكب_full_video.mp4",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "22 MB",
            downloadedAt = 2_000_000L,
            durationFormatted = "3:45",
            localFilePath = "/storage/emulated/0/Download/kawkab_full_video.mp4",
            status = DownloadStatus.COMPLETED,
            progressPercent = 100,
            youtubeVideoId = "vid01",
            thumbnailUrl = "https://i.ytimg.com/vi/vid01/hqdefault.jpg",
            channelName = "Rahma Riad | رحمة رياض",
            isCloudOnly = false
        )
        val cloudOnlyItem = DownloadedMedia(
            id = "cloud_dl_yt_vid02_full_video",
            songId = "yt_vid02",
            title = "فيديو محفوظ في السحابة",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "35 MB",
            downloadedAt = 1_500_000L,
            durationFormatted = "4:30",
            localFilePath = "",
            status = DownloadStatus.COMPLETED,
            progressPercent = 100,
            youtubeVideoId = "vid02",
            sourceUrl = "https://www.youtube.com/watch?v=vid02",
            thumbnailUrl = "https://i.ytimg.com/vi/vid02/hqdefault.jpg",
            channelName = "قناة السحابة الرسمية",
            isCloudOnly = true,
            cloudDownloadKey = "yt_vid02_full_video"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = listOf(localRecognized, cloudOnlyItem),
                    authUser = AuthUserUi(
                        uid = "uid_test_1",
                        displayName = "مستخدم تجريبي",
                        email = "user@example.com",
                        photoUrl = null
                    ),
                    isDownloadsGridView = false,
                    onPlayOffline = {},
                    onDeleteDownload = {},
                    onRenewCloudDownload = { renewedItemId = it.id },
                    onRedownloadAllCloudVideos = { redownloadAllClicked = true },
                    onGoToHome = {}
                )
            }
        }

        // 1. Clean title (no _full_video), real channel name, and never "(ملف محلي)"
        composeRule.onNodeWithText("رحمة رياض - الكوكب").assertIsDisplayed()
        composeRule.onNodeWithTag("download_channel_name_recognized_dl_1", useUnmergedTree = true)
            .assertIsDisplayed()
        assertTrue(
            "Should never display local-file label",
            composeRule.onAllNodesWithText("ملف محلي", substring = true).fetchSemanticsNodes().isEmpty()
        )

        // 2. Re-download all videos button MUST NOT appear in the main Downloads screen
        assertTrue(
            "Re-download all button must only be inside Download Settings",
            composeRule.onAllNodesWithText("إعادة تنزيل جميع الفيديوهات", substring = true).fetchSemanticsNodes().isEmpty()
        )

        // 3. One-by-one renew button on the cloud-only item works
        composeRule.onNodeWithTag("download_cloud_renew_cloud_dl_yt_vid02_full_video")
            .assertIsDisplayed()
            .performClick()
        assertEquals("cloud_dl_yt_vid02_full_video", renewedItemId)

        // 4. Open Download Settings dialog -> Re-download all videos button is at the top and works
        composeRule.onNodeWithTag("downloads_settings_shortcut").performClick()
        composeRule.onNodeWithTag("download_settings_redownload_all_button")
            .assertIsDisplayed()
            .performClick()
        assertTrue("Expected redownloadAllCloudVideos callback to fire", redownloadAllClicked)
    }

    @Test
    fun settingsScreen_downloadsAccordionHasRedownloadAllVideosButtonAtTop() {
        var redownloadAllClicked = false

        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = AppSettings(),
                    localFiles = emptyList(),
                    authUser = AuthUserUi(
                        uid = "uid_test_2",
                        displayName = "حساب السحابة",
                        email = "cloud@example.com",
                        photoUrl = null
                    ),
                    cloudPendingDownloadsCount = 3,
                    isSignedIn = true,
                    onRedownloadAllCloudVideos = { redownloadAllClicked = true },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("accordion_downloads_cache")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithTag("settings_redownload_all_downloads_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertTrue("Expected redownloadAllCloudVideos callback to fire from SettingsScreen", redownloadAllClicked)
    }
}
