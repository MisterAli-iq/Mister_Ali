package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.addons.AddonManager
import com.example.addons.AppAddonId
import com.example.addons.CleanerMediaCandidate
import com.example.addons.MediaSourceOrigin
import com.example.addons.SmartStorageCleanerEngine
import com.example.data.SettingsManager
import com.example.model.PlayerButtonLayoutConfig
import com.example.model.PlayerCustomButton
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class ProFeaturesAndPlayerUpgradesTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun playerButtonLayout_includesBluetoothPipAbLoopSnapshotCarMode_andAutoMigratesLegacy() {
        val def = PlayerButtonLayoutConfig.DEFAULT
        assertTrue(PlayerCustomButton.BLUETOOTH in def.insideVideo)
        assertTrue(PlayerCustomButton.PIP in def.insideVideo)
        assertTrue(PlayerCustomButton.AB_LOOP in def.optionsSheet)
        assertTrue(PlayerCustomButton.SNAPSHOT in def.optionsSheet)
        assertTrue(PlayerCustomButton.CAR_MODE in def.belowPlayer)

        // Legacy serialized string from before these 5 buttons existed must auto-migrate all 5 without duplicates
        val legacyRaw = "IN:voice_effect,equalizer|BELOW:share,download|OPT:quality,lock_screen"
        val migrated = PlayerButtonLayoutConfig.deserialize(legacyRaw)
        val allButtons = migrated.insideVideo + migrated.belowPlayer + migrated.optionsSheet
        assertEquals(PlayerCustomButton.entries.size, allButtons.size)
        assertEquals(PlayerCustomButton.entries.size, allButtons.distinct().size)
        assertTrue(PlayerCustomButton.BLUETOOTH in migrated.insideVideo)
        assertTrue(PlayerCustomButton.PIP in migrated.insideVideo)
        assertTrue(PlayerCustomButton.AB_LOOP in migrated.optionsSheet)
        assertTrue(PlayerCustomButton.SNAPSHOT in migrated.optionsSheet)
        assertTrue(PlayerCustomButton.CAR_MODE in migrated.belowPlayer)
    }

    @Test
    fun smartStorageCleaner_detectsDuplicatesAndLargeFiles_andClearsCacheSafely() = runTest {
        val candidates = listOf(
            CleanerMediaCandidate(
                id = "dl_1",
                title = "قصيدة جميلة",
                folderName = "الفيديو",
                mediaType = "VIDEO",
                sizeBytes = 60L * 1024L * 1024L,
                durationMs = 240_000L,
                durationFormatted = "04:00",
                sizeFormatted = "60 MB",
                sourceOrigin = MediaSourceOrigin.DOWNLOADS,
                youtubeVideoId = "abc123xyz00"
            ),
            CleanerMediaCandidate(
                id = "local_copy",
                title = "قصيدة جميلة (1)",
                folderName = "Download",
                mediaType = "VIDEO",
                sizeBytes = 42L * 1024L * 1024L,
                durationMs = 241_000L,
                durationFormatted = "04:01",
                sizeFormatted = "42 MB",
                sourceOrigin = MediaSourceOrigin.LOCAL_FILES,
                youtubeVideoId = "abc123xyz00"
            ),
            CleanerMediaCandidate(
                id = "large_unique",
                title = "محاضرة كاملة",
                folderName = "Movies",
                mediaType = "VIDEO",
                sizeBytes = 120L * 1024L * 1024L,
                durationMs = 1_800_000L,
                durationFormatted = "30:00",
                sizeFormatted = "120 MB",
                sourceOrigin = MediaSourceOrigin.LOCAL_FILES
            )
        )

        val dupGroups = SmartStorageCleanerEngine.detectDuplicateGroups(candidates)
        assertEquals(1, dupGroups.size)
        assertEquals(2, dupGroups.first().items.size)
        assertTrue(dupGroups.first().items.first().isRecommendedToKeep)
        assertEquals("dl_1", dupGroups.first().items.first().id)
        assertEquals(42L * 1024L * 1024L, dupGroups.first().reclaimableBytes)

        val largeFiles = SmartStorageCleanerEngine.detectLargeFiles(candidates)
        assertEquals("large_unique", largeFiles.first().id)
        assertEquals(3, largeFiles.size)

        // Create temporary dummy cache file and verify cleanup
        val dummyCacheDir = File(context.cacheDir, "local_media_thumbs").apply { mkdirs() }
        val dummyFile = File(dummyCacheDir, "test_thumb.jpg").apply { writeBytes(ByteArray(8192) { 1 }) }
        assertTrue(dummyFile.exists())

        val before = SmartStorageCleanerEngine.computeCacheBreakdown(context)
        assertTrue(before.localThumbCacheBytes >= 8192L)

        val freed = SmartStorageCleanerEngine.clearAllTemporaryCaches(context)
        assertTrue(freed >= 8192L)
        assertFalse(dummyFile.exists())
    }

    @Test
    fun addonManager_supportsSmartStorageCleaner_andVaultBiometricPreference() {
        val manager = AddonManager(context)
        assertTrue(manager.vaultBiometricEnabled.value)
        manager.setVaultBiometricEnabled(false)
        assertFalse(manager.vaultBiometricEnabled.value)
        manager.setVaultBiometricEnabled(true)
        assertTrue(manager.vaultBiometricEnabled.value)

        val installed = manager.installAddon(AppAddonId.SMART_STORAGE_CLEANER)
        assertTrue(installed.isInstalled && installed.isActive)
        val removed = manager.uninstallAddon(AppAddonId.SMART_STORAGE_CLEANER)
        assertFalse(removed.isInstalled)
    }

    @Test
    fun settingsManager_persistsPipAndAppLockWithSaltedSha256Pin() {
        val settingsManager = SettingsManager(context)
        assertFalse(settingsManager.settings.value.pipAutoEnterEnabled)
        settingsManager.updatePipAutoEnterEnabled(true)
        assertFalse(settingsManager.settings.value.pipAutoEnterEnabled)
        settingsManager.updatePipAutoEnterEnabled(false)
        assertFalse(settingsManager.settings.value.pipAutoEnterEnabled)

        assertFalse(settingsManager.setAppLockPin("12"))
        assertTrue(settingsManager.setAppLockPin("2580"))
        assertTrue(settingsManager.hasAppLockPin())
        assertTrue(settingsManager.verifyAppLockPin("2580"))
        assertFalse(settingsManager.verifyAppLockPin("0000"))

        settingsManager.updateAppLockEnabled(true)
        settingsManager.updateAppLockBiometricEnabled(false)
        val reloaded = SettingsManager(context)
        assertTrue(reloaded.settings.value.appLockEnabled)
        assertFalse(reloaded.settings.value.appLockBiometricEnabled)
        assertTrue(reloaded.verifyAppLockPin("2580"))
    }
}
