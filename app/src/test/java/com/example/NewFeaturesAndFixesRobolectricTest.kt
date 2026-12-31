package com.example

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.DownloadEngineManager
import com.example.data.SettingsManager
import com.example.data.local.LocalFileEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.remote.CaptionTrackInfo
import com.example.data.remote.SubtitleCue
import com.example.data.remote.YouTubeCaptionsRepository
import com.example.media.AudioEqualizerManager
import com.example.model.AppSettings
import com.example.model.AudioDownloadQuality
import com.example.model.DownloadProgressState
import com.example.model.DownloadStatus
import com.example.model.DownloadStorageLocation
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.EqualizerPreset
import com.example.model.LocalMediaDisplayMode
import com.example.model.LocalMediaLayoutMode
import com.example.model.PreferredQuality
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.AudioEqualizerSheet
import com.example.ui.components.BatchPlaylistDownloadDialog
import com.example.ui.components.LiquidDownloadActionButton
import com.example.ui.components.LocalMediaHub
import com.example.ui.components.YouTubePlayer
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import org.json.JSONObject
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
class NewFeaturesAndFixesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun equalizerSettings_persistAcrossInstances_andSyncToAudioEqualizerManager() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager1 = SettingsManager(app)
        manager1.resetToDefaults()

        val customBands = listOf(400, 200, -100, 150, 500)
        manager1.updateEqualizerSettings(
            enabled = true,
            preset = EqualizerPreset.BASS_BOOST,
            bandLevelsMb = customBands,
            bassBoostPercent = 75
        )

        val manager2 = SettingsManager(app)
        val reloaded = manager2.settings.value
        assertTrue(reloaded.equalizerEnabled)
        assertEquals(EqualizerPreset.BASS_BOOST, reloaded.equalizerPreset)
        assertEquals(customBands, reloaded.equalizerBandLevelsMb)
        assertEquals(75, reloaded.bassBoostPercent)

        AudioEqualizerManager.syncFromSettings(reloaded)
        val eqState = AudioEqualizerManager.state.value
        assertTrue(eqState.enabled)
        assertEquals(EqualizerPreset.BASS_BOOST, eqState.preset)
        assertEquals(customBands, eqState.bandLevelsMb)
        assertEquals(75, eqState.bassBoostPercent)
    }

    @Test
    fun audioEqualizerSheet_switchesPresetsAndResets() {
        val enabled = mutableStateOf(false)
        val preset = mutableStateOf(EqualizerPreset.NORMAL)
        val bands = mutableStateOf(listOf(0, 0, 0, 0, 0))
        val bass = mutableStateOf(0)

        composeRule.setContent {
            RahmaRiadTheme {
                AudioEqualizerSheet(
                    enabled = enabled.value,
                    selectedPreset = preset.value,
                    bandLevelsMb = bands.value,
                    bassBoostPercent = bass.value,
                    onUpdateEqualizer = { nextEn, nextPreset, nextBands, nextBass ->
                        enabled.value = nextEn
                        preset.value = nextPreset
                        bands.value = nextBands
                        bass.value = nextBass
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("audio_equalizer_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("equalizer_preset_BASS_BOOST").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(enabled.value)
        assertEquals(EqualizerPreset.BASS_BOOST, preset.value)
        assertEquals(EqualizerPreset.BASS_BOOST.defaultBassBoostPercent, bass.value)

        composeRule.onNodeWithTag("equalizer_reset_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(enabled.value)
        assertEquals(EqualizerPreset.NORMAL, preset.value)
        assertEquals(0, bass.value)
    }

    @Test
    fun youtubeCaptionsRepository_extractsSortsAndParsesJson3XmlAndVtt() {
        YouTubeCaptionsRepository.clearCache()
        val playerJson = JSONObject(
            """
            {
              "captions": {
                "playerCaptionsTracklistRenderer": {
                  "captionTracks": [
                    {
                      "baseUrl": "https://www.youtube.com/api/timedtext?v=abc&lang=en",
                      "name": { "simpleText": "English" },
                      "languageCode": "en"
                    },
                    {
                      "baseUrl": "https://www.youtube.com/api/timedtext?v=abc&lang=ar&kind=asr",
                      "name": { "simpleText": "العربية" },
                      "languageCode": "ar",
                      "kind": "asr"
                    },
                    {
                      "baseUrl": "https://www.youtube.com/api/timedtext?v=abc&lang=ar",
                      "name": { "simpleText": "العربية" },
                      "languageCode": "ar"
                    }
                  ]
                }
              }
            }
            """.trimIndent()
        )

        val tracks = YouTubeCaptionsRepository.extractCaptionTracksFromPlayerJson("vid_cc_1", playerJson)
        assertEquals(3, tracks.size)
        // Manual Arabic must be first, followed by ASR Arabic, then English
        assertEquals("ar", tracks[0].languageCode)
        assertFalse(tracks[0].isAutoGenerated)
        assertEquals("ar", tracks[1].languageCode)
        assertTrue(tracks[1].isAutoGenerated)
        assertEquals("en", tracks[2].languageCode)

        val json3Cues = YouTubeCaptionsRepository.parseJson3Captions(
            """
            {
              "events": [
                { "tStartMs": 1000, "dDurationMs": 2500, "segs": [ { "utf8": "مرحباً " }, { "utf8": "بكم" } ] },
                { "tStartMs": 5000, "dDurationMs": 3000, "segs": [ { "utf8": "ترجمة حقيقية" } ] }
              ]
            }
            """.trimIndent()
        )
        assertEquals(2, json3Cues.size)
        assertEquals("مرحباً بكم", YouTubeCaptionsRepository.findActiveCueText(json3Cues, 2000L))
        assertEquals("ترجمة حقيقية", YouTubeCaptionsRepository.findActiveCueText(json3Cues, 6500L))
        assertNull(YouTubeCaptionsRepository.findActiveCueText(json3Cues, 4000L))

        val xmlCues = YouTubeCaptionsRepository.parseXmlTimedTextCaptions(
            """<transcript><text start="2.0" dur="3.0">Hello &amp; welcome &#39;all&#39;</text></transcript>"""
        )
        assertEquals(1, xmlCues.size)
        assertEquals("Hello & welcome 'all'", YouTubeCaptionsRepository.findActiveCueText(xmlCues, 3500L))

        val vttCues = YouTubeCaptionsRepository.parseWebVttCaptions(
            """
            WEBVTT

            00:00:01.000 --> 00:00:04.000
            سطر ترجمة VTT
            """.trimIndent()
        )
        assertEquals(1, vttCues.size)
        assertEquals("سطر ترجمة VTT", YouTubeCaptionsRepository.findActiveCueText(vttCues, 2500L))
    }

    @Test
    fun youtubePlayer_displaysRealYouTubeTimedSubtitleCueWhenCaptionsEnabled() {
        val song = Song(
            id = "song_cc_player_1",
            title = "اختبار الترجمة",
            arabicTitle = "اختبار الترجمة",
            youtubeVideoId = "vid_cc_player",
            lyrics = "كلمات بديلة لا يجب ظهورها عند توفر ترجمة يوتيوب"
        )
        val cues = listOf(
            SubtitleCue(startMs = 0L, endMs = 4_000L, text = "الترجمة الأولى من يوتيوب"),
            SubtitleCue(startMs = 5_000L, endMs = 12_000L, text = "الترجمة الثانية المتزامنة")
        )
        val track = CaptionTrackInfo(
            languageCode = "ar",
            displayName = "العربية",
            baseUrl = "https://www.youtube.com/api/timedtext?v=vid_cc_player&lang=ar"
        )

        composeRule.setContent {
            RahmaRiadTheme {
                YouTubePlayer(
                    song = song,
                    exoPlayer = null,
                    isPlaying = true,
                    isFullscreen = false,
                    currentPositionSeconds = 7,
                    durationSeconds = 120,
                    playbackSpeed = 1.0f,
                    isLooping = false,
                    isLyricsExpanded = false,
                    isFavorite = false,
                    initialShowInVideoCaptions = true,
                    subtitleCues = cues,
                    availableCaptionTracks = listOf(track),
                    selectedCaptionTrack = track,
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
        composeRule.onNodeWithTag("player_in_video_captions", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("الترجمة الثانية المتزامنة", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun batchPlaylistDownloadDialog_andPlaylistsScreenDownloadAllButtonWorkEndToEnd() {
        var confirmedType: DownloadType? = null
        var confirmedAudioQ: AudioDownloadQuality? = null

        composeRule.setContent {
            RahmaRiadTheme {
                BatchPlaylistDownloadDialog(
                    playlistTitle = "مختارات مميزة",
                    trackCount = 4,
                    initialVideoQuality = PreferredQuality.HIGH,
                    initialAudioQuality = AudioDownloadQuality.HIGH,
                    onConfirm = { type, _, audioQ ->
                        confirmedType = type
                        confirmedAudioQ = audioQ
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("batch_playlist_download_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("batch_download_type_audio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("batch_download_confirm_button").performClick()
        composeRule.waitForIdle()

        assertEquals(DownloadType.AUDIO_ONLY, confirmedType)
        assertEquals(AudioDownloadQuality.HIGH, confirmedAudioQ)
    }

    @Test
    fun playlistsScreen_triggersFullPlaylistDownloadWithResolvedSongs() {
        val song1 = Song(id = "s_batch_1", title = "أغنية 1", arabicTitle = "أغنية 1", youtubeVideoId = "yt_b_1")
        val song2 = Song(id = "s_batch_2", title = "أغنية 2", arabicTitle = "أغنية 2", youtubeVideoId = "yt_b_2")
        val playlist = PlaylistEntity(id = "pl_batch_1", name = "قائمة السفر", description = "مقاطع السفر")
        val items = listOf(
            PlaylistItemEntity(playlistId = "pl_batch_1", songId = "s_batch_1"),
            PlaylistItemEntity(playlistId = "pl_batch_1", songId = "s_batch_2")
        )
        var capturedTitle: String? = null
        var capturedCount = 0

        composeRule.setContent {
            RahmaRiadTheme {
                PlaylistsScreen(
                    playlists = listOf(playlist),
                    playlistItems = items,
                    allSongs = listOf(song1, song2),
                    onCreatePlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onRemoveSongFromPlaylist = { _, _ -> },
                    onPlayPlaylist = {},
                    onPlaySong = {},
                    onDownloadPlaylist = { title, songs ->
                        capturedTitle = title
                        capturedCount = songs.size
                    },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlist_download_all_pl_batch_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("قائمة السفر", capturedTitle)
        assertEquals(2, capturedCount)
    }

    @Test
    fun settingsScreen_removesYouTubeSessionAndEqualizer_showsAccountLinkAddonsAndSearchWork() {
        var addonsOpened = false
        val signedInUser = com.example.ui.viewmodel.AuthUserUi(
            uid = "u_settings_1",
            displayName = "Ali",
            email = "ali@example.com",
            photoUrl = null,
            youtubeAuthorized = false
        )
        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = AppSettings(equalizerEnabled = true, equalizerPreset = EqualizerPreset.MUSIC, bassBoostPercent = 30),
                    localFiles = emptyList(),
                    authUser = signedInUser,
                    onOpenAddonsStore = { addonsOpened = true },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_hero_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_search_input").performScrollTo().assertIsDisplayed()
        // YouTube Session and standalone Equalizer cards have been removed from Settings
        composeRule.onNodeWithTag("settings_youtube_session_button").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_equalizer_button").assertDoesNotExist()
        // Link YouTube button inside the Account Card is displayed cleanly
        composeRule.onNodeWithTag("settings_youtube_sync_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_open_addons_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(addonsOpened)

        // Playback & Quality and Shorts Customization accordions are removed from Settings
        composeRule.onNodeWithTag("accordion_playback_quality").assertDoesNotExist()
        composeRule.onNodeWithTag("accordion_shorts_customization").assertDoesNotExist()

        // Filter settings by "المظهر" -> Display & Appearance card stays visible while Downloads hides
        composeRule.onNodeWithTag("settings_search_input").performScrollTo().performTextInput("المظهر")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("accordion_display_categories").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("accordion_downloads_cache").assertDoesNotExist()
    }

    @Test
    fun homeScreen_hidesActiveDownloadProgressBannerOnMainInterface() {
        val sampleSong = Song(
            id = "home_dl_1",
            title = "اختبار فيديو",
            arabicTitle = "اختبار فيديو قيد التنزيل",
            category = SongCategory.ALL,
            youtubeVideoId = "homeDl00001"
        )
        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.screens.HomeScreen(
                    allSongs = listOf(sampleSong),
                    songs = listOf(sampleSong),
                    reels = emptyList(),
                    isLoadingFeed = false,
                    selectedCategory = SongCategory.ALL,
                    favoriteIds = emptySet(),
                    downloadedIds = emptySet(),
                    activeDownloadSongId = sampleSong.id,
                    activeDownloadTitle = sampleSong.arabicTitle,
                    activeDownloadProgress = 64,
                    isGridView = false,
                    onCategorySelected = {},
                    onSongClick = {},
                    onFavoriteToggle = {},
                    onDownloadClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("جارٍ التحميل «اختبار فيديو قيد التنزيل»...").assertDoesNotExist()
        composeRule.onNodeWithText("64%").assertDoesNotExist()
    }

    @Test
    fun downloadEngineManager_parallelSegmentRangesAndConcurrentLimitSettingsWork() {
        // Small file (< 1.5 MB) stays single-connection
        assertTrue(DownloadEngineManager.computeParallelSegmentRanges(900_000L).isEmpty())

        // Medium file (6 MB) splits into 4 contiguous parallel segments
        val medRanges = DownloadEngineManager.computeParallelSegmentRanges(6_000_000L)
        assertEquals(4, medRanges.size)
        assertEquals(0L, medRanges.first().first)
        assertEquals(5_999_999L, medRanges.last().last)
        for (i in 0 until medRanges.lastIndex) {
            assertEquals(medRanges[i].last + 1L, medRanges[i + 1].first)
        }

        // Large file (24 MB) splits into 6 contiguous parallel segments
        val largeRanges = DownloadEngineManager.computeParallelSegmentRanges(24_000_000L)
        assertEquals(6, largeRanges.size)
        assertEquals(0L, largeRanges.first().first)
        assertEquals(23_999_999L, largeRanges.last().last)
        for (i in 0 until largeRanges.lastIndex) {
            assertEquals(largeRanges[i].last + 1L, largeRanges[i + 1].first)
        }

        // Concurrent downloads setting clamps safely to 1..5 and updates DownloadEngineManager live
        DownloadEngineManager.setMaxConcurrentDownloads(5)
        assertEquals(5, DownloadEngineManager.getMaxConcurrentDownloads())
        DownloadEngineManager.setMaxConcurrentDownloads(99)
        assertEquals(5, DownloadEngineManager.getMaxConcurrentDownloads())
        DownloadEngineManager.setMaxConcurrentDownloads(0)
        assertEquals(1, DownloadEngineManager.getMaxConcurrentDownloads())
        DownloadEngineManager.setMaxConcurrentDownloads(3)
        assertEquals(3, DownloadEngineManager.getMaxConcurrentDownloads())
    }

    @Test
    fun settingsScreen_allowsSelectingConcurrentDownloadsCount() {
        var savedConcurrent = 3
        composeRule.setContent {
            RahmaRiadTheme {
                SettingsScreen(
                    settings = AppSettings(maxConcurrentDownloads = 2),
                    localFiles = emptyList(),
                    onSaveAllSettings = { updated -> savedConcurrent = updated.maxConcurrentDownloads },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("accordion_downloads_cache").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_concurrent_downloads_4").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(4, savedConcurrent)
    }

    @Test
    fun downloadEngineManager_enqueuePlaylistDownloadsDeduplicatesSongs() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val s1 = Song(id = "dl_dup_1", title = "مقطع 1", arabicTitle = "مقطع 1", youtubeVideoId = "dupYtId001")
        val s1Dup = Song(id = "dl_dup_1_copy", title = "مقطع 1 مكرر", arabicTitle = "مقطع 1 مكرر", youtubeVideoId = "dupYtId001")
        val s2 = Song(id = "dl_dup_2", title = "مقطع 2", arabicTitle = "مقطع 2", youtubeVideoId = "dupYtId002")

        val queuedCount = DownloadEngineManager.enqueuePlaylistDownloads(
            context = app,
            songs = listOf(s1, s1Dup, s2),
            type = DownloadType.AUDIO_ONLY,
            downloadQuality = PreferredQuality.MEDIUM,
            storageLocation = DownloadStorageLocation.APP_ONLY,
            autoRetryEnabled = false,
            autoRetryMaxCount = 1,
            audioDownloadQuality = AudioDownloadQuality.MEDIUM
        )
        assertEquals(2, queuedCount)
        DownloadEngineManager.liveProgressMap.value.keys.toList().forEach { id ->
            DownloadEngineManager.cancelDownload(app, id)
        }
    }

    @Test
    fun liquidDownloadButton_showsLiquidProgress_pausesWithTriangle_resumes_andDeletesOnCompleted() {
        val sampleSong = Song(
            id = "liquid_song_1",
            title = "فيديو تجريبي",
            arabicTitle = "فيديو تجريبي",
            youtubeVideoId = "liqYt001"
        )
        val activeState = mutableStateOf<DownloadProgressState?>(
            DownloadProgressState(
                song = sampleSong,
                downloadType = DownloadType.FULL_VIDEO,
                percent = 48,
                downloadedBytes = 4_800_000L,
                totalBytes = 10_000_000L,
                speedBytesPerSec = 512_000L,
                isPaused = false,
                downloadId = "dl_liq_1",
                status = DownloadStatus.DOWNLOADING
            )
        )
        val downloadedFlag = mutableStateOf(false)
        var pausedId: String? = null
        var resumedId: String? = null
        var cancelledId: String? = null
        var deleteRequested = false

        composeRule.setContent {
            RahmaRiadTheme {
                LiquidDownloadActionButton(
                    activeDownload = activeState.value,
                    isDownloaded = downloadedFlag.value,
                    customTheme = LocalCustomTheme.current,
                    onIdleClick = {},
                    onRequestDeleteDownloaded = { deleteRequested = true },
                    onLongClickOptions = {},
                    onPauseDownload = { id ->
                        pausedId = id
                        activeState.value = activeState.value?.copy(
                            isPaused = true,
                            status = DownloadStatus.PAUSED
                        )
                    },
                    onResumeDownload = { id ->
                        resumedId = id
                        activeState.value = activeState.value?.copy(
                            isPaused = false,
                            status = DownloadStatus.DOWNLOADING
                        )
                    },
                    onRequestCancelActiveDownload = { id ->
                        cancelledId = id
                    }
                )
            }
        }

        // Downloading: shows outer/inner liquid ring & 48%, with NO "جارٍ التحميل" / "متوقف" side label
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_download_button").assertIsDisplayed()
        composeRule.onNodeWithTag("player_download_liquid_ring", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("48%", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("جارٍ التحميل", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("متوقف مؤقتاً", useUnmergedTree = true).assertDoesNotExist()

        // Tap while downloading -> pauses & shows centered Play triangle (still no side label)
        composeRule.onNodeWithTag("player_download_button").performClick()
        composeRule.waitForIdle()
        assertEquals("dl_liq_1", pausedId)
        composeRule.onNodeWithTag("player_download_paused_triangle", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("متوقف مؤقتاً", useUnmergedTree = true).assertDoesNotExist()

        // Tap while paused -> resumes download
        composeRule.onNodeWithTag("player_download_button").performClick()
        composeRule.waitForIdle()
        assertEquals("dl_liq_1", resumedId)
        composeRule.onNodeWithText("48%", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("جارٍ التحميل", useUnmergedTree = true).assertDoesNotExist()

        // Long-press while downloading -> invokes cancel download option
        composeRule.onNodeWithTag("player_download_button").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals("dl_liq_1", cancelledId)

        // Completed -> tapping checkmark triggers delete confirmation instead of re-download
        activeState.value = null
        downloadedFlag.value = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("player_download_button").performClick()
        composeRule.waitForIdle()
        assertTrue(deleteRequested)
    }

    @Test
    fun downloadsScreen_allowsPlayingVideoWhileDownloading_inGridAndList() {
        val activeItem = DownloadedMedia(
            id = "dl_stream_live_1",
            songId = "song_live_1",
            title = "فيديو قيد التحميل الآن",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "3.2 MB / 10 MB",
            downloadedAt = System.currentTimeMillis(),
            durationFormatted = "04:15",
            localFilePath = "/tmp/nonexistent_video_dl_stream_live_1.mp4",
            status = DownloadStatus.DOWNLOADING,
            progressPercent = 32,
            sourceUrl = "https://www.youtube.com/watch?v=VO_-JXJBIQI",
            youtubeVideoId = "VO_-JXJBIQI"
        )
        var playedSong: Song? = null
        val isGrid = mutableStateOf(true)

        composeRule.setContent {
            RahmaRiadTheme {
                DownloadsScreen(
                    downloads = listOf(activeItem),
                    allSongs = emptyList(),
                    isDownloadsGridView = isGrid.value,
                    onToggleDownloadsGridView = { isGrid.value = !isGrid.value },
                    onPlayOffline = {},
                    onPlaySong = { playedSong = it },
                    onDeleteDownload = {},
                    onGoToHome = {},
                    onBack = {}
                )
            }
        }

        // Grid card tap while downloading plays via streaming without requiring completed local file
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_play_while_loading_dl_stream_live_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("download_grid_card_dl_stream_live_1").performClick()
        composeRule.waitForIdle()
        assertEquals("VO_-JXJBIQI", playedSong?.youtubeVideoId)
        assertNull(playedSong?.localFilePath)

        // List card tap while downloading also plays immediately
        playedSong = null
        isGrid.value = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_play_while_loading_dl_stream_live_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("download_list_card_dl_stream_live_1").performClick()
        composeRule.waitForIdle()
        assertEquals("VO_-JXJBIQI", playedSong?.youtubeVideoId)
        assertNull(playedSong?.localFilePath)
    }

    @Test
    fun localMediaHub_gridAndListDeleteButtons_invokeDeleteCallback() {
        val localVideo = LocalFileEntity(
            id = "loc_del_1",
            uriString = "content://media/external/video/media/999",
            displayName = "فيديو محلي للحذف",
            sizeFormatted = "12 MB",
            mimeType = "video/mp4",
            durationFormatted = "02:30",
            mediaType = "VIDEO",
            folderName = "Camera",
            sizeBytes = 12_000_000L,
            durationMs = 150_000L,
            widthPx = 1920,
            heightPx = 1080
        )
        val layoutMode = mutableStateOf(LocalMediaLayoutMode.GRID)
        val deletedIds = mutableListOf<String>()

        composeRule.setContent {
            RahmaRiadTheme {
                LocalMediaHub(
                    localFiles = listOf(localVideo),
                    isScanning = false,
                    customTheme = LocalCustomTheme.current,
                    displayMode = LocalMediaDisplayMode.FILES,
                    layoutMode = layoutMode.value,
                    onPlayMediaFile = {},
                    onDeleteLocalFile = { deletedIds.add(it) }
                )
            }
        }

        // Grid view now has a visible options button -> Delete option
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_grid_options_loc_del_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_grid_option_delete_loc_del_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("loc_del_1"), deletedIds)

        // List view direct delete button also works
        deletedIds.clear()
        layoutMode.value = LocalMediaLayoutMode.LIST
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_list_delete_loc_del_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("loc_del_1"), deletedIds)
    }

    @Test
    fun qualityLock_onlyAutoNetworkAdapts_fixedQualityNeverChanges() {
        val heights = listOf(1080, 720, 480, 360, 240, 144)

        // Fixed quality (isAutoNetworkMode = false) NEVER downgrades on weak bitrate or stalls
        val lockedAdaptive = com.example.media.PlaybackBandwidthMonitor.evaluateAdaptiveQualityTarget(
            currentHeightPx = 720,
            preferredCeilingHeightPx = 720,
            availableHeights = heights,
            estimatedBitrateBps = 200_000L,
            recentStallCount = 5,
            stableDurationMs = 0L,
            currentTimeMs = 100_000L,
            lastSwitchTimeMs = 0L,
            isAutoNetworkMode = false
        )
        assertNull(lockedAdaptive)

        val lockedRecovery = com.example.media.PlaybackBandwidthMonitor.computeNextSilentRecoveryStep(
            currentAttempt = 2,
            currentQuality = PreferredQuality.MEDIUM,
            currentHeightPx = 720,
            availableQualityHeights = heights,
            isAutoNetworkMode = false
        )
        assertEquals(PreferredQuality.MEDIUM, lockedRecovery.targetQuality)
        assertEquals(720, lockedRecovery.targetHeightPx)

        // Auto-network mode (isAutoNetworkMode = true) DOES step down on stalls/low bandwidth
        val autoAdaptive = com.example.media.PlaybackBandwidthMonitor.evaluateAdaptiveQualityTarget(
            currentHeightPx = 720,
            preferredCeilingHeightPx = 1080,
            availableHeights = heights,
            estimatedBitrateBps = 200_000L,
            recentStallCount = 3,
            stableDurationMs = 0L,
            currentTimeMs = 100_000L,
            lastSwitchTimeMs = 0L,
            isAutoNetworkMode = true
        )
        assertEquals(480, autoAdaptive)
    }

    @Test
    fun settingsManager_persistsAllSelectionsAndReadNotificationsAcrossRestarts() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val mgr1 = com.example.data.SettingsManager(ctx)
        mgr1.updateQualitySelection(PreferredQuality.MEDIUM, 720)
        mgr1.updatePreferredCaptionLanguageCode("ar")
        mgr1.updatePlayerLyricsExpanded(true)
        mgr1.updateSelectedHomeCategory(SongCategory.CONCERTS)
        mgr1.updateSelectedLibraryTab(1)
        mgr1.updateLastSelectedTabName("DOWNLOADS")
        mgr1.updateVolumeBoostSettings(
            enabled = true,
            boostPercent = 65,
            frequencyPercent = -30,
            scope = com.example.model.VolumeBoostScope.SYSTEM_WIDE
        )
        com.example.data.SettingsManager.markNotificationIdRead(ctx, "sub_notif_testVid12345")

        // Reload fresh SettingsManager simulating app restart
        val mgr2 = com.example.data.SettingsManager(ctx)
        val restored = mgr2.settings.value
        assertEquals(PreferredQuality.MEDIUM, restored.preferredQuality)
        assertEquals(720, restored.preferredQualityHeightPx)
        assertEquals("ar", restored.preferredCaptionLanguageCode)
        assertTrue(restored.playerLyricsExpanded)
        assertEquals(SongCategory.CONCERTS, restored.selectedHomeCategory)
        assertEquals(1, restored.selectedLibraryTab)
        assertEquals("DOWNLOADS", restored.lastSelectedTabName)
        assertTrue(restored.volumeBoostEnabled)
        assertEquals(65, restored.volumeBoostPercent)
        assertEquals(-30, restored.audioFrequencyPercent)
        assertEquals(com.example.model.VolumeBoostScope.SYSTEM_WIDE, restored.volumeBoostScope)
        assertTrue(com.example.data.SettingsManager.isNotificationIdRead(ctx, "sub_notif_testVid12345"))
    }

    @Test
    fun playerSpeedVoiceSheet_showsVolumeBoostControlsOnlyWhenEnabled() {
        val boostEnabled = mutableStateOf(false)
        val boostPercent = mutableStateOf(40)
        val freqPercent = mutableStateOf(15)
        val boostScope = mutableStateOf(com.example.model.VolumeBoostScope.APP_ONLY)
        var resetCalled = false

        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.components.PlayerSpeedVoiceSheet(
                    customTheme = LocalCustomTheme.current,
                    playbackSpeed = 1.0f,
                    voiceEffect = com.example.model.AudioVoiceEffect.NORMAL,
                    onDismiss = {},
                    onSetPlaybackSpeed = {},
                    onSelectVoiceEffect = {},
                    volumeBoostEnabled = boostEnabled.value,
                    volumeBoostPercent = boostPercent.value,
                    audioFrequencyPercent = freqPercent.value,
                    volumeBoostScope = boostScope.value,
                    onUpdateVolumeBoost = { en, bp, fp, sc ->
                        boostEnabled.value = en
                        boostPercent.value = bp
                        freqPercent.value = fp
                        boostScope.value = sc
                    },
                    onResetVolumeBoost = {
                        resetCalled = true
                        boostPercent.value = 0
                        freqPercent.value = 0
                    }
                )
            }
        }

        composeRule.waitForIdle()
        // OFF: toggle exists, sliders & scope controls are hidden
        composeRule.onNodeWithTag("volume_boost_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("volume_boost_slider").assertDoesNotExist()
        composeRule.onNodeWithTag("audio_frequency_slider").assertDoesNotExist()

        // Turn ON -> sliders, reset, and scope buttons appear
        composeRule.onNodeWithTag("volume_boost_toggle").performClick()
        composeRule.waitForIdle()
        assertTrue(boostEnabled.value)
        composeRule.onNodeWithTag("volume_boost_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("audio_frequency_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("volume_boost_reset_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(resetCalled)
        assertEquals(0, boostPercent.value)
        assertEquals(0, freqPercent.value)

        // Switch scope to System Wide
        composeRule.onNodeWithTag("volume_boost_scope_system_wide").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.model.VolumeBoostScope.SYSTEM_WIDE, boostScope.value)
    }

    @Test
    fun shareReceiverActivity_extractsPlaylistUrlsAndAllowsMultiSelectDownload() {
        val plUrl = "https://www.youtube.com/playlist?list=PL1234567890abcdef"
        assertEquals("PL1234567890abcdef", ShareReceiverActivity.extractYouTubePlaylistId(plUrl))
        assertEquals(plUrl, ShareReceiverActivity.extractSharedYouTubeUrl("شاهد هذه القائمة $plUrl"))

        val songs = listOf(
            Song(id = "yt_vidAAA00001", title = "فيديو أول", arabicTitle = "فيديو أول", category = SongCategory.ALL, youtubeVideoId = "vidAAA00001", externalUrl = "https://www.youtube.com/watch?v=vidAAA00001"),
            Song(id = "yt_vidBBB00002", title = "فيديو ثاني", arabicTitle = "فيديو ثاني", category = SongCategory.ALL, youtubeVideoId = "vidBBB00002", externalUrl = "https://www.youtube.com/watch?v=vidBBB00002")
        )

        composeRule.setContent {
            RahmaRiadTheme {
                SharedPlaylistReceiverDialogScreen(
                    playlistUrl = plUrl,
                    playlistId = "PL1234567890abcdef",
                    settings = AppSettings(),
                    initialSongs = songs,
                    initialPlaylistTitle = "قائمة اختبار",
                    onPlaySingleVideo = { _, _ -> },
                    onOpenDownloads = {},
                    onClose = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Initially Select All bar is hidden until at least 1 video is selected
        composeRule.onNodeWithTag("share_playlist_select_all_button").assertDoesNotExist()
        composeRule.onNodeWithTag("share_playlist_save_button").assertIsDisplayed()
        composeRule.onNodeWithTag("share_playlist_download_all_button").assertIsDisplayed()

        // Long-press first video -> selects it and reveals Select All + Download Selected (1)
        composeRule.onNodeWithTag("share_playlist_video_row_vidAAA00001").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("share_playlist_select_all_button").assertIsDisplayed()
        composeRule.onNodeWithTag("share_playlist_download_selected_button").assertIsDisplayed()

        // Tap Select All -> selects both videos
        composeRule.onNodeWithTag("share_playlist_select_all_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("تنزيل المحدد (2)").assertIsDisplayed()
    }

    @Test
    fun failedDownload_optionsMenu_showsResumeDownloadButtonAndTriggersResume() {
        val failedMedia = DownloadedMedia(
            id = "dl_failed_1",
            songId = "yt_fail0000001",
            title = "فيديو متعثر بالتنزيل",
            downloadType = DownloadType.FULL_VIDEO,
            fileSizeFormatted = "5 MB / 12 MB",
            downloadedAt = 1_700_000_000_000L,
            durationFormatted = "04:10",
            localFilePath = "",
            status = DownloadStatus.FAILED,
            progressPercent = 42,
            downloadedBytes = 5_000_000L,
            totalBytes = 12_000_000L,
            sourceUrl = "https://www.youtube.com/watch?v=fail0000001",
            youtubeVideoId = "fail0000001",
            errorMessage = "انقطع الاتصال"
        )
        val resumedIds = mutableListOf<String>()
        val song = Song(id = "yt_fail0000001", title = failedMedia.title, arabicTitle = failedMedia.title, category = SongCategory.ALL, youtubeVideoId = "fail0000001")

        composeRule.setContent {
            RahmaRiadTheme {
                com.example.ui.components.DownloadGridItemCard(
                    item = failedMedia,
                    song = song,
                    liveState = null,
                    customTheme = LocalCustomTheme.current,
                    accentBlue = com.example.ui.theme.SkyBlue,
                    onPlayOffline = {},
                    onPause = {},
                    onResume = { resumedIds.add(it) },
                    onRetry = { _, _ -> },
                    onCancel = {},
                    onRequestRename = {},
                    onDelete = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_grid_progress_dl_failed_1").assertIsDisplayed()
        composeRule.onNodeWithTag("download_options_dl_failed_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("download_failed_resume_dl_failed_1").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("dl_failed_1"), resumedIds)
    }

    @Test
    fun accuratePublishedAgoFormatting_andTopBarOrdering() {
        val nowMs = 1_700_000_000_000L
        assertEquals(
            "قبل 15 دقيقة",
            com.example.data.RahmaRepository.formatAccuratePublishedAgoArabic(
                rawPublishedAt = "",
                publishedEpochMs = nowMs - (15 * 60_000L),
                nowMs = nowMs
            )
        )
        assertEquals(
            "قبل ساعتين",
            com.example.data.RahmaRepository.formatAccuratePublishedAgoArabic(
                rawPublishedAt = "",
                publishedEpochMs = nowMs - (2 * 3_600_000L),
                nowMs = nowMs
            )
        )
        assertEquals(
            "قبل 3 أيام",
            com.example.data.RahmaRepository.formatAccuratePublishedAgoArabic(
                rawPublishedAt = "",
                publishedEpochMs = nowMs - (3 * 86_400_000L),
                nowMs = nowMs
            )
        )

        composeRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
            ) {
                RahmaRiadTheme {
                    com.example.ui.components.YouTubeTopBar(
                        unreadNotificationsCount = 2,
                        onNotificationClick = {},
                        onFavoritesClick = {},
                        onPlaylistsClick = {},
                        onSubscriptionsClick = {},
                        onSearchToggleClick = {},
                        onBluetoothClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val searchBounds = composeRule.onNodeWithTag("top_bar_search_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val favBounds = composeRule.onNodeWithTag("top_bar_favorites_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val btBounds = composeRule.onNodeWithTag("top_bar_bluetooth_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val plBounds = composeRule.onNodeWithTag("top_bar_playlists_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val notifBounds = composeRule.onNodeWithTag("notifications_bell_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val subsBounds = composeRule.onNodeWithTag("top_bar_subscriptions_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected top bar order Search -> Favorites -> Bluetooth -> Subscriptions -> Notifications -> Playlists",
            searchBounds.left < favBounds.left &&
                favBounds.left < btBounds.left &&
                btBounds.left < subsBounds.left &&
                subsBounds.left < notifBounds.left &&
                notifBounds.left < plBounds.left
        )
    }

    @Test
    fun playbackQualitySelection_persistsAcrossRestarts_forFixedHeightsAndAutoMode() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val manager1 = SettingsManager(app)
        manager1.resetToDefaults()

        // Selecting a fixed quality (e.g., 480p from inside the video player) persists across restarts
        manager1.updateQualitySelection(PreferredQuality.STANDARD_480, 480)
        val reloadedFixed = SettingsManager(app).settings.value
        assertEquals(PreferredQuality.STANDARD_480, reloadedFixed.preferredQuality)
        assertEquals(480, reloadedFixed.preferredQualityHeightPx)
        assertEquals(480, reloadedFixed.effectiveFixedQualityHeightPx)

        // Switching to a custom exact height (e.g., 240p) persists exact height
        manager1.updateQualitySelection(PreferredQuality.DATA_SAVER, 240)
        val reloaded240 = SettingsManager(app).settings.value
        assertEquals(PreferredQuality.DATA_SAVER, reloaded240.preferredQuality)
        assertEquals(240, reloaded240.preferredQualityHeightPx)
        assertEquals(240, reloaded240.effectiveFixedQualityHeightPx)

        // Switching to AUTO persists AUTO with null fixed height override
        manager1.updateQualitySelection(PreferredQuality.AUTO, null)
        val reloadedAuto = SettingsManager(app).settings.value
        assertEquals(PreferredQuality.AUTO, reloadedAuto.preferredQuality)
        assertNull(reloadedAuto.preferredQualityHeightPx)
        assertNull(reloadedAuto.effectiveFixedQualityHeightPx)
    }
}

