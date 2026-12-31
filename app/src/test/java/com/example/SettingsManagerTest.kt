package com.example
 
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsManager
import com.example.model.AppAccentColor
import com.example.model.AppSettings
import com.example.model.AppThemeMode
import com.example.model.ArtistMode
import com.example.model.DownloadStorageLocation
import com.example.model.PreferredQuality
import com.example.model.VideoAspectMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class SettingsManagerTest {

    private lateinit var settingsManager: SettingsManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        settingsManager = SettingsManager(context)
    }

    @Test
    fun testDefaultSettings() {
        val settings = settingsManager.settings.value
        assertEquals(AppThemeMode.LIGHT, settings.themeMode)
        assertEquals(AppAccentColor.BLUE, settings.accentColor)
        assertTrue(settings.showLocalDeviceFiles)
        assertTrue(settings.autoPlayNext)
        assertTrue(settings.rememberPlaybackPosition)
        assertEquals(PreferredQuality.HIGH, settings.preferredQuality)
        assertEquals("ASK", settings.defaultDownloadType)
        assertEquals(PreferredQuality.HIGH, settings.downloadQuality)
        assertEquals(DownloadStorageLocation.APP_ONLY, settings.downloadStorageLocation)
        assertTrue(settings.isGridView)
        assertTrue(settings.isDownloadsGridView)
        assertTrue(settings.isHistoryGridView)
        assertFalse(settings.rahmaRiadModeEnabled)
        assertFalse(settings.basimKarbalaiModeEnabled)
        assertEquals(ArtistMode.NEUTRAL, settings.activeArtistMode)
        assertTrue(settings.autoRetryDownload)
        assertTrue(settings.defaultVideoMode)
        assertEquals(1.0f, settings.defaultPlaybackSpeed, 0.001f)
        assertEquals(VideoAspectMode.FIT, settings.videoAspectMode)
        assertTrue(settings.silentWebFallbackEnabled)
        assertTrue(settings.showReelsInHome.not())
        assertTrue(settings.hideCategoriesBar)
    }

    @Test
    fun testUpdateThemeModeAndAccent() {
        settingsManager.updateThemeMode(AppThemeMode.AMOLED_BLACK)
        assertEquals(AppThemeMode.AMOLED_BLACK, settingsManager.settings.value.themeMode)

        settingsManager.updateAccentColor(AppAccentColor.GOLD)
        assertEquals(AppAccentColor.GOLD, settingsManager.settings.value.accentColor)
    }

    @Test
    fun testUpdateLocalFilesToggleAndPromptSeen() {
        settingsManager.updateShowLocalFiles(false)
        assertFalse(settingsManager.settings.value.showLocalDeviceFiles)

        settingsManager.updateShowLocalFiles(true)
        assertTrue(settingsManager.settings.value.showLocalDeviceFiles)

        // Show local videos in Home & Search toggle independently of each other and of showLocalDeviceFiles
        settingsManager.updateShowLocalMediaInHomeFeed(false)
        settingsManager.updateShowLocalMediaInSearch(true)
        val reloaded = SettingsManager(ApplicationProvider.getApplicationContext())
        assertTrue(reloaded.settings.value.showLocalDeviceFiles)
        assertFalse(reloaded.settings.value.showLocalMediaInHomeFeed)
        assertTrue(reloaded.settings.value.showLocalMediaInSearch)

        reloaded.updateShowLocalMediaInHomeFeed(true)
        reloaded.updateShowLocalMediaInSearch(false)
        val reloaded2 = SettingsManager(ApplicationProvider.getApplicationContext())
        assertTrue(reloaded2.settings.value.showLocalMediaInHomeFeed)
        assertFalse(reloaded2.settings.value.showLocalMediaInSearch)

        reloaded2.updateShowLocalMediaInSearch(true)
        assertTrue(SettingsManager(ApplicationProvider.getApplicationContext()).settings.value.showLocalMediaInSearch)

        assertFalse(settingsManager.isLocalAccessPromptSeen())
        settingsManager.setLocalAccessPromptSeen()
        assertTrue(SettingsManager(ApplicationProvider.getApplicationContext()).isLocalAccessPromptSeen())
    }

    @Test
    fun testBluetoothAliasAndConnectionCountPersistence() {
        val key = settingsManager.normalizeBluetoothDeviceKey("AA:BB:CC:DD:EE:FF", "Galaxy Buds2")
        assertEquals("Galaxy Buds2", settingsManager.getBluetoothDeviceAlias(key, "Galaxy Buds2"))

        settingsManager.saveBluetoothDeviceAlias(key, "سماعتي الخاصة", "Galaxy Buds2")
        val reloaded = SettingsManager(ApplicationProvider.getApplicationContext())
        assertEquals("سماعتي الخاصة", reloaded.getBluetoothDeviceAlias(key, "Galaxy Buds2"))

        // External rename on system Bluetooth overrides older custom alias
        assertEquals("Studio Pods", reloaded.getBluetoothDeviceAlias(key, "Studio Pods"))

        assertEquals(0, reloaded.getBluetoothConnectionCount(key))
        assertEquals(1, reloaded.incrementBluetoothConnectionCount(key))
        assertEquals(2, reloaded.incrementBluetoothConnectionCount(key))
        assertEquals(2, SettingsManager(ApplicationProvider.getApplicationContext()).getBluetoothConnectionCount(key))
    }

    @Test
    fun testUpdateSleepTimerAndQuality() {
        settingsManager.updateSleepTimer(30)
        assertEquals(30, settingsManager.settings.value.sleepTimerMinutes)

        settingsManager.updateQuality(PreferredQuality.MEDIUM)
        assertEquals(PreferredQuality.MEDIUM, settingsManager.settings.value.preferredQuality)
    }

    @Test
    fun testUpdateDownloadSettingsPersistence() {
        settingsManager.setDefaultDownloadType("AUDIO_ONLY")
        settingsManager.setDownloadQuality(PreferredQuality.DATA_SAVER)
        settingsManager.setDownloadStorageLocation(DownloadStorageLocation.APP_AND_DEVICE)
        settingsManager.setDownloadOverWifiOnly(true)
        settingsManager.setAutoRetryDownload(false)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val reloaded = SettingsManager(context).settings.value
        assertEquals("AUDIO_ONLY", reloaded.defaultDownloadType)
        assertEquals(PreferredQuality.DATA_SAVER, reloaded.downloadQuality)
        assertEquals(DownloadStorageLocation.APP_AND_DEVICE, reloaded.downloadStorageLocation)
        assertTrue(reloaded.downloadOverWifiOnly)
        assertFalse(reloaded.autoRetryDownload)
    }

    @Test
    fun testUpdateVideoSettingsAndPlaybackPositionMemory() {
        settingsManager.setDefaultVideoMode(false)
        settingsManager.setDefaultPlaybackSpeed(1.5f)
        settingsManager.setVideoAspectMode(VideoAspectMode.CROP)
        settingsManager.setSilentWebFallbackEnabled(false)
        settingsManager.setRememberPlaybackPosition(true)
        settingsManager.savePlaybackPosition("song_rahma_1", 95)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val reloadedManager = SettingsManager(context)
        val reloaded = reloadedManager.settings.value
        assertFalse(reloaded.defaultVideoMode)
        assertEquals(1.5f, reloaded.defaultPlaybackSpeed, 0.001f)
        assertEquals(VideoAspectMode.CROP, reloaded.videoAspectMode)
        assertFalse(reloaded.silentWebFallbackEnabled)
        assertEquals(95, reloadedManager.getPlaybackPosition("song_rahma_1"))

        // When disabled, getPlaybackPosition must return 0
        reloadedManager.setRememberPlaybackPosition(false)
        assertEquals(0, reloadedManager.getPlaybackPosition("song_rahma_1"))
    }

    @Test
    fun testYoutubeOnlySupportedPlatformAndGrantedFoldersPersistence() {
        settingsManager.addGrantedLocalFolderUri("content://com.android.externalstorage.documents/tree/primary%3AMusic")

        val context = ApplicationProvider.getApplicationContext<Context>()
        val reloaded = SettingsManager(context)
        val s = reloaded.settings.value

        assertTrue(s.allLinkSourcesEnabled)
        assertTrue(s.configFor(com.example.model.LinkSourceType.YOUTUBE).enabled)
        assertFalse(s.configFor(com.example.model.LinkSourceType.TELEGRAM).enabled)
        assertFalse(s.configFor(com.example.model.LinkSourceType.INSTAGRAM).enabled)
        assertEquals(listOf(com.example.model.LinkSourceType.YOUTUBE), com.example.model.LinkSourceType.supportedPlatforms)
        assertTrue(s.grantedLocalFolderUris.contains("content://com.android.externalstorage.documents/tree/primary%3AMusic"))
    }

    @Test
    fun testApplyAllSettingsGridViewCategoriesVisibilityAndReset() {
        settingsManager.updateGridView(false)
        settingsManager.updateHistoryGridView(false)
        settingsManager.updateHideCategoriesBar(true)
        settingsManager.setCategoryHidden(com.example.model.SongCategory.REELS, true)
        settingsManager.setCategoryHidden(com.example.model.SongCategory.MUSIC_VIDEO, true)
        // ALL category cannot be hidden
        settingsManager.setCategoryHidden(com.example.model.SongCategory.ALL, true)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val reloaded = SettingsManager(context)
        val s = reloaded.settings.value
        assertFalse(s.isGridView)
        assertFalse(s.isHistoryGridView)
        assertTrue(s.hideCategoriesBar)
        assertTrue(s.hiddenCategories.contains(com.example.model.SongCategory.REELS))
        assertTrue(s.hiddenCategories.contains(com.example.model.SongCategory.MUSIC_VIDEO))
        assertFalse(s.hiddenCategories.contains(com.example.model.SongCategory.ALL))

        // Batch applyAllSettings updates multiple fields atomically
        val batch = s.copy(
            preferredQuality = PreferredQuality.STANDARD_480,
            isGridView = true,
            isHistoryGridView = true,
            hideCategoriesBar = false,
            hiddenCategories = setOf(com.example.model.SongCategory.CONCERTS)
        )
        reloaded.applyAllSettings(batch)
        val afterBatch = SettingsManager(context).settings.value
        assertEquals(PreferredQuality.STANDARD_480, afterBatch.preferredQuality)
        assertTrue(afterBatch.isGridView)
        assertTrue(afterBatch.isHistoryGridView)
        assertFalse(afterBatch.hideCategoriesBar)
        assertEquals(setOf(com.example.model.SongCategory.CONCERTS), afterBatch.hiddenCategories)

        // resetToDefaults restores LIGHT + BLUE defaults while preserving grantedLocalFolderUris
        reloaded.addGrantedLocalFolderUri("content://folder/preserved")
        reloaded.resetToDefaults()
        val afterReset = SettingsManager(context).settings.value
        assertEquals(AppThemeMode.LIGHT, afterReset.themeMode)
        assertEquals(AppAccentColor.BLUE, afterReset.accentColor)
        assertEquals(PreferredQuality.HIGH, afterReset.preferredQuality)
        assertEquals(DownloadStorageLocation.APP_ONLY, afterReset.downloadStorageLocation)
        assertTrue(afterReset.isGridView)
        assertTrue(afterReset.isDownloadsGridView)
        assertTrue(afterReset.isHistoryGridView)
        assertFalse(afterReset.rahmaRiadModeEnabled)
        assertFalse(afterReset.basimKarbalaiModeEnabled)
        assertEquals(ArtistMode.NEUTRAL, afterReset.activeArtistMode)
        assertTrue(afterReset.hiddenCategories.isEmpty())
        assertTrue(afterReset.grantedLocalFolderUris.contains("content://folder/preserved"))
    }

    @Test
    fun testSearchHistoryAndMutuallyExclusiveArtistModes() {
        assertFalse(settingsManager.settings.value.rahmaRiadModeEnabled)
        assertFalse(settingsManager.settings.value.basimKarbalaiModeEnabled)
        assertEquals(ArtistMode.NEUTRAL, settingsManager.settings.value.activeArtistMode)

        // Enabling Basim Karbalai disables Rahma Riad automatically
        settingsManager.updateBasimKarbalaiModeEnabled(true)
        assertTrue(settingsManager.settings.value.basimKarbalaiModeEnabled)
        assertFalse(settingsManager.settings.value.rahmaRiadModeEnabled)

        // Enabling Rahma Riad disables Basim Karbalai automatically
        settingsManager.updateRahmaRiadModeEnabled(true)
        assertTrue(settingsManager.settings.value.rahmaRiadModeEnabled)
        assertFalse(settingsManager.settings.value.basimKarbalaiModeEnabled)

        settingsManager.addSearchHistoryQuery("موسيقى عراقية")
        settingsManager.addSearchHistoryQuery("فيديوهات قصيرة")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val reloaded = SettingsManager(context)
        assertEquals(listOf("فيديوهات قصيرة", "موسيقى عراقية"), reloaded.searchHistory.value)
        reloaded.removeSearchHistoryItem("موسيقى عراقية")
        assertEquals(listOf("فيديوهات قصيرة"), reloaded.searchHistory.value)
        reloaded.clearSearchHistory()
        assertTrue(reloaded.searchHistory.value.isEmpty())
    }

    @Test
    fun testDislikedIdsAndKeywordsPersistence() {
        settingsManager.markDisliked("bad_song_1", listOf("حفل صاخب", "مهرجان"))
        val context = ApplicationProvider.getApplicationContext<Context>()
        val reloaded = SettingsManager(context)
        assertTrue(reloaded.dislikedIds.value.contains("bad_song_1"))
        assertTrue(reloaded.dislikedKeywords.value.contains("حفل صاخب"))

        reloaded.removeDislike("bad_song_1")
        assertFalse(reloaded.dislikedIds.value.contains("bad_song_1"))

        reloaded.markDisliked("yt_bad_song_2", listOf("ريمكس"))
        assertTrue(reloaded.dislikedIds.value.contains("yt_bad_song_2"))
        reloaded.removeDislikes(listOf("yt_bad_song_2"), listOf("حفل صاخب", "ريمكس"))
        assertFalse(reloaded.dislikedIds.value.contains("yt_bad_song_2"))
        assertFalse(reloaded.dislikedKeywords.value.contains("ريمكس"))
        assertFalse(reloaded.dislikedKeywords.value.contains("حفل صاخب"))

        reloaded.clearDislikes()
        assertTrue(reloaded.dislikedIds.value.isEmpty())
        assertTrue(reloaded.dislikedKeywords.value.isEmpty())
    }

    @Test
    fun testSelectArtistModePersistsSynchronouslyForAppRestart() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        settingsManager.selectArtistMode(ArtistMode.BASIM_KARBALAI)
        assertEquals(ArtistMode.BASIM_KARBALAI, SettingsManager(context).settings.value.activeArtistMode)

        settingsManager.selectArtistMode(ArtistMode.NEUTRAL)
        assertEquals(ArtistMode.NEUTRAL, SettingsManager(context).settings.value.activeArtistMode)
        assertFalse(SettingsManager(context).settings.value.rahmaRiadModeEnabled)
        assertFalse(SettingsManager(context).settings.value.basimKarbalaiModeEnabled)

        settingsManager.selectArtistMode(ArtistMode.RAHMA_RIAD)
        assertEquals(ArtistMode.RAHMA_RIAD, SettingsManager(context).settings.value.activeArtistMode)
    }

    @Test
    fun testUnifiedPlayerOptionsPersistenceAcrossRestarts() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        settingsManager.setDefaultDownloadType("FULL_VIDEO")
        settingsManager.updateDefaultVoiceEffect(com.example.model.AudioVoiceEffect.ECHO)
        settingsManager.setDefaultPlaybackSpeed(1.25f)
        settingsManager.updateAutoRepeat(false)
        settingsManager.updateAutoPlayNext(true)
        settingsManager.updateAutoShuffle(true)

        val reloaded = SettingsManager(context).settings.value
        assertEquals("FULL_VIDEO", reloaded.defaultDownloadType)
        assertEquals(com.example.model.AudioVoiceEffect.ECHO, reloaded.defaultVoiceEffect)
        assertEquals(1.25f, reloaded.defaultPlaybackSpeed, 0.001f)
        assertFalse(reloaded.autoRepeat)
        assertTrue(reloaded.autoPlayNext)
        assertTrue(reloaded.autoShuffle)

        settingsManager.updateAutoRepeat(true)
        val afterRepeat = SettingsManager(context).settings.value
        assertTrue(afterRepeat.autoRepeat)
        assertFalse(afterRepeat.autoShuffle)
    }

    @Test
    fun testBottomBarVisibilityAndAutoRestoreDelayPersistence() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val defaults = settingsManager.settings.value
        assertFalse(defaults.keepBottomBarVisible)
        assertEquals(AppSettings.DEFAULT_BOTTOM_BAR_RESTORE_SECONDS, defaults.bottomBarAutoRestoreSeconds)
        assertEquals(2_000L, defaults.effectiveBottomBarAutoRestoreDelayMs)

        settingsManager.updateBottomBarAutoRestoreSeconds(5)
        settingsManager.updateKeepBottomBarVisible(true)

        val reloaded = SettingsManager(context).settings.value
        assertTrue(reloaded.keepBottomBarVisible)
        assertEquals(5, reloaded.bottomBarAutoRestoreSeconds)
        assertEquals(5_000L, reloaded.effectiveBottomBarAutoRestoreDelayMs)

        reloaded.let {
            val freshManager = SettingsManager(context)
            freshManager.applyAllSettings(
                it.copy(keepBottomBarVisible = false, bottomBarAutoRestoreSeconds = 8)
            )
            val afterApply = SettingsManager(context).settings.value
            assertFalse(afterApply.keepBottomBarVisible)
            assertEquals(8, afterApply.bottomBarAutoRestoreSeconds)
            assertEquals(8_000L, afterApply.effectiveBottomBarAutoRestoreDelayMs)
        }

        settingsManager.resetToDefaults()
        val afterReset = SettingsManager(context).settings.value
        assertFalse(afterReset.keepBottomBarVisible)
        assertEquals(2, afterReset.bottomBarAutoRestoreSeconds)
    }

    @Test
    fun testShortsRepeatSameVideoPersistenceAndMutualExclusivity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        settingsManager.resetToDefaults()

        // Default: repeat same video is ON, auto-scroll is OFF
        assertTrue(settingsManager.settings.value.shortsRepeatSameVideoEnabled)
        assertFalse(settingsManager.settings.value.shortsAutoScrollEnabled)

        // Enabling auto-scroll disables repeat-same-video and persists across restarts
        settingsManager.updateShortsAutoScrollEnabled(true)
        val afterAutoScroll = SettingsManager(context).settings.value
        assertTrue(afterAutoScroll.shortsAutoScrollEnabled)
        assertFalse(afterAutoScroll.shortsRepeatSameVideoEnabled)

        // Enabling repeat-same-video disables auto-scroll and persists across restarts
        settingsManager.updateShortsRepeatSameVideoEnabled(true)
        val afterRepeatOn = SettingsManager(context).settings.value
        assertTrue(afterRepeatOn.shortsRepeatSameVideoEnabled)
        assertFalse(afterRepeatOn.shortsAutoScrollEnabled)

        // Disabling repeat-same-video keeps both OFF and persists
        settingsManager.updateShortsRepeatSameVideoEnabled(false)
        val afterRepeatOff = SettingsManager(context).settings.value
        assertFalse(afterRepeatOff.shortsRepeatSameVideoEnabled)
        assertFalse(afterRepeatOff.shortsAutoScrollEnabled)

        settingsManager.resetToDefaults()
    }
}
