package com.example

import android.content.ComponentName
import android.content.Context
import android.view.WindowManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.addons.AddonHostEvent
import com.example.addons.AddonHostSnapshot
import com.example.addons.AddonIsolationRuntime
import com.example.addons.AddonLauncher
import com.example.addons.AddonManager
import com.example.addons.AppAddonId
import com.example.addons.MediaSourceOrigin
import com.example.addons.MediaTargetItem
import com.example.addons.StudioWorkspaceMode
import com.example.addons.activities.AudioEqualizerAddonActivity
import com.example.addons.activities.MontageStudioAddonActivity
import com.example.addons.activities.PrivateVaultAddonActivity
import com.example.addons.activities.SmartCleanerAddonActivity
import com.example.model.AudioVoiceEffect
import com.example.model.EqualizerPreset
import com.example.montage.MontageStudioSettings
import com.example.ui.components.PlayerOverflowBottomSheet
import com.example.ui.montage.MontageStudioHubScreen
import com.example.ui.theme.LocalCustomTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AddonIsolationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun storeAddonsAreUnified_andEveryStoreAddonMapsToDistinctDedicatedActivity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        val storeAddons = AppAddonId.storeEntries
        assertEquals(4, storeAddons.size)
        assertTrue(AppAddonId.PRO_MONTAGE_STUDIO in storeAddons)
        assertFalse(AppAddonId.VIDEO_EDITOR in storeAddons)
        assertFalse(AppAddonId.AUDIO_STUDIO in storeAddons)
        assertEquals(AppAddonId.PRO_MONTAGE_STUDIO, AppAddonId.VIDEO_EDITOR.canonicalAddon)
        assertEquals(AppAddonId.PRO_MONTAGE_STUDIO, AppAddonId.AUDIO_STUDIO.canonicalAddon)

        val mappedClasses = storeAddons.map { id ->
            val cls = AddonLauncher.activityClassFor(id)
            assertNotEquals(
                "Addon ${id.key} must not share MainActivity",
                MainActivity::class.java,
                cls
            )
            val info = pm.getActivityInfo(ComponentName(context, cls), 0)
            assertEquals(cls.name, info.name)
            assertTrue(
                "Addon ${id.key} must run in its dedicated isolated OS process (${id.isolatedProcessName}), got ${info.processName}",
                info.processName.endsWith(id.isolatedProcessName)
            )
            cls
        }
        assertEquals(
            "Every standalone store add-on must have its own unique Activity class",
            storeAddons.size,
            mappedClasses.toSet().size
        )

        // Merged video editor and audio studio intents route cleanly into MontageStudioAddonActivity
        val quickTrimIntent = AddonLauncher.buildLaunchIntent(context, AppAddonId.VIDEO_EDITOR)
        assertEquals(MontageStudioAddonActivity::class.java.name, quickTrimIntent.component?.className)
        assertEquals(StudioWorkspaceMode.QUICK_TRIM.key, quickTrimIntent.getStringExtra(AddonLauncher.EXTRA_STUDIO_MODE))

        val audioMp3Intent = AddonLauncher.buildLaunchIntent(context, AppAddonId.AUDIO_STUDIO)
        assertEquals(MontageStudioAddonActivity::class.java.name, audioMp3Intent.component?.className)
        assertEquals(StudioWorkspaceMode.AUDIO_MP3.key, audioMp3Intent.getStringExtra(AddonLauncher.EXTRA_STUDIO_MODE))
    }

    @Test
    fun addonManager_installAddonAsync_writesRealVerifiedFilesAndReportsExactByteProgress(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AddonManager(context)
        manager.uninstallAddon(AppAddonId.PRO_MONTAGE_STUDIO)

        val expectedPayload = manager.estimatePayloadBytes(AppAddonId.PRO_MONTAGE_STUDIO)
        assertTrue("Expected non-zero real payload bytes", expectedPayload > 100L)

        val progressEvents = mutableListOf<com.example.addons.AddonInstallProgress>()
        val installed = manager.installAddonAsync(AppAddonId.PRO_MONTAGE_STUDIO) { p ->
            progressEvents.add(p)
        }

        assertTrue(installed.isInstalled)
        assertTrue(installed.isActive)
        assertEquals(expectedPayload, installed.installedPayloadBytes)
        assertTrue(
            "Actual measured disk bytes must cover written payload + receipt",
            installed.actualDiskBytes >= expectedPayload
        )
        assertTrue("SHA-256 checksum must be computed", installed.manifestSha256.length == 12)
        assertTrue("Expected multiple real byte progress updates", progressEvents.size >= 3)
        assertEquals(expectedPayload, progressEvents.last().bytesWritten)
        assertEquals(expectedPayload, progressEvents.last().totalBytes)

        manager.uninstallAddon(AppAddonId.PRO_MONTAGE_STUDIO)
    }

    @Test
    fun addonManager_unifiesVideoEditorAndAudioStudioUnderProMontageStudio() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AddonManager(context)

        manager.uninstallAddon(AppAddonId.PRO_MONTAGE_STUDIO)
        assertFalse(manager.isAddonActive(AppAddonId.PRO_MONTAGE_STUDIO))
        assertFalse(manager.isAddonActive(AppAddonId.VIDEO_EDITOR))
        assertFalse(manager.isAddonActive(AppAddonId.AUDIO_STUDIO))

        // Installing legacy alias activates unified Pro Montage Studio
        manager.installAddon(AppAddonId.AUDIO_STUDIO)
        assertTrue(manager.isAddonActive(AppAddonId.PRO_MONTAGE_STUDIO))
        assertTrue(manager.isAddonActive(AppAddonId.VIDEO_EDITOR))
        assertTrue(manager.isAddonActive(AppAddonId.AUDIO_STUDIO))
        assertEquals(1, manager.getActiveAddonsCount())

        manager.uninstallAddon(AppAddonId.PRO_MONTAGE_STUDIO)
        assertEquals(0, manager.getActiveAddonsCount())
    }

    @Test
    fun eachStoreAddonGetsDedicatedLowPriorityIsolatedThreadPool() = runBlocking {
        val expectedPriority = (Thread.NORM_PRIORITY - 1).coerceAtLeast(Thread.MIN_PRIORITY)
        val seenThreadNames = mutableSetOf<String>()

        for (addonId in AppAddonId.storeEntries) {
            val threadInfo = withContext(AddonIsolationRuntime.dispatcherFor(addonId)) {
                val t = Thread.currentThread()
                Triple(t.name, t.isDaemon, t.priority)
            }
            assertTrue(
                "Expected thread name to start with Addon-${addonId.key}-, got ${threadInfo.first}",
                threadInfo.first.startsWith("Addon-${addonId.key}-")
            )
            assertTrue("Isolated add-on threads must be daemon threads", threadInfo.second)
            assertEquals(
                "Isolated add-on threads must run below normal priority to protect UI & player",
                expectedPriority,
                threadInfo.third
            )
            seenThreadNames.add(threadInfo.first)
        }
        assertEquals(AppAddonId.storeEntries.size, seenThreadNames.size)
    }

    @Test
    fun faultInOneAddonScopeIsIsolatedAndDoesNotBreakOtherAddons() = runBlocking {
        val cleanerScope = AddonIsolationRuntime.scopeFor(AppAddonId.SMART_STORAGE_CLEANER)
        val montageScope = AddonIsolationRuntime.scopeFor(AppAddonId.PRO_MONTAGE_STUDIO)

        val crashJob = cleanerScope.launch {
            throw IllegalStateException("Simulated isolated add-on failure")
        }
        crashJob.join()

        val cleanerStillAlive = CompletableDeferred<Boolean>()
        cleanerScope.launch { cleanerStillAlive.complete(true) }

        val montageStillAlive = CompletableDeferred<Boolean>()
        montageScope.launch { montageStillAlive.complete(true) }

        assertTrue(withTimeout(3_000L) { cleanerStillAlive.await() })
        assertTrue(withTimeout(3_000L) { montageStillAlive.await() })
    }

    @Test
    fun pendingTargetsAndHostEventsStayIsolatedAndCanonicalized() = runBlocking {
        val videoTarget = MediaTargetItem(
            id = "v_1",
            title = "فيديو تجريبي",
            uriString = "file:///tmp/v1.mp4",
            localFilePath = "/tmp/v1.mp4",
            mediaType = "VIDEO",
            durationMs = 60_000L,
            durationFormatted = "1:00",
            fileSizeBytes = 1024L,
            fileSizeFormatted = "1 KB",
            channelName = "قناة",
            folderName = "Video",
            thumbnailPath = "",
            thumbnailUrl = "",
            youtubeVideoId = "",
            sourceOrigin = MediaSourceOrigin.LOCAL_FILES,
            dateModifiedMs = 0L
        )

        // Putting a target via VIDEO_EDITOR alias is consumed cleanly by PRO_MONTAGE_STUDIO
        AddonIsolationRuntime.putPendingTarget(AppAddonId.VIDEO_EDITOR, videoTarget)
        assertEquals("v_1", AddonIsolationRuntime.consumePendingTarget(AppAddonId.PRO_MONTAGE_STUDIO)?.id)
        assertNull(AddonIsolationRuntime.consumePendingTarget(AppAddonId.PRO_MONTAGE_STUDIO))

        val receivedDeferred = async {
            withTimeout(3_000L) {
                AddonIsolationRuntime.events.first { it is AddonHostEvent.UpdateEqualizer }
            }
        }
        kotlinx.coroutines.yield()
        val expectedEvent = AddonHostEvent.UpdateEqualizer(
            enabled = true,
            preset = EqualizerPreset.BASS_BOOST,
            bandLevelsMb = listOf(400, 200, 0, 100, 200),
            bassBoostPercent = 65
        )
        AddonIsolationRuntime.emitEvent(expectedEvent)
        assertEquals(expectedEvent, receivedDeferred.await())
    }

    @Test
    fun isolatedAddonActivitiesLaunchIndependently_andVaultSetsFlagSecure() {
        AddonIsolationRuntime.registerHostBridge(
            provider = { AddonHostSnapshot() },
            remoteSearch = { emptyList() }
        )

        val controllers = listOf(
            Robolectric.buildActivity(MontageStudioAddonActivity::class.java).create(),
            Robolectric.buildActivity(SmartCleanerAddonActivity::class.java).create(),
            Robolectric.buildActivity(AudioEqualizerAddonActivity::class.java).create(),
            Robolectric.buildActivity(PrivateVaultAddonActivity::class.java).create()
        )
        try {
            controllers.forEach { controller ->
                val activity = controller.get()
                assertFalse("${activity::class.simpleName} should stay active after create()", activity.isFinishing)
                if (activity is PrivateVaultAddonActivity) {
                    val flags = activity.window.attributes.flags
                    assertTrue(
                        "PrivateVaultAddonActivity must set FLAG_SECURE on its isolated window",
                        (flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
                    )
                }
            }
        } finally {
            controllers.forEach { runCatching { it.destroy() } }
        }
    }

    @Test
    fun unifiedStudioHubDisplaysQuickTrimAndMp3Cards_andPlayerOptionsDisplayEditDesignAndMp3() {
        var quickTrimClicked = false
        var mp3StudioClicked = false

        composeRule.setContent {
            MontageStudioHubScreen(
                projects = emptyList(),
                exportedVideos = emptyList(),
                bookmarks = emptyList(),
                studioSettings = MontageStudioSettings(),
                onAddVideoClick = {},
                onOpenProject = {},
                onDeleteProject = {},
                onStartWithTemplate = {},
                onPlayExportedVideo = {},
                onShareExportedVideo = {},
                onDeleteExportedRecord = {},
                onUpdateStudioSettings = {},
                onPinShortcutFeedback = {},
                onBack = {},
                onQuickTrimVideoClick = { quickTrimClicked = true },
                onAudioMp3StudioClick = { mp3StudioClicked = true }
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("montage_hub_quick_trim_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("montage_hub_audio_mp3_button").assertIsDisplayed().performClick()
        assertTrue(quickTrimClicked)
        assertTrue(mp3StudioClicked)
    }

    @Test
    fun playerOverflowSheet_exposesEditAndDesignVideoAndConvertToMp3Buttons() {
        var editDesignClicked = false
        var convertMp3Clicked = false

        composeRule.setContent {
            val palette = LocalCustomTheme.current
            PlayerOverflowBottomSheet(
                customTheme = palette,
                defaultDownloadType = "VIDEO",
                playbackSpeed = 1.0f,
                voiceEffect = AudioVoiceEffect.NORMAL,
                isLooping = false,
                isShuffle = false,
                isAutoPlayNext = true,
                externalUrl = null,
                onDismiss = {},
                onOpenDownloadFormat = {},
                onOpenPlayNextMode = {},
                onOpenSpeedVoice = {},
                onSaveToPlaylist = {},
                onShare = {},
                onOpenExternal = {},
                onEditAndDesignVideo = { editDesignClicked = true },
                onConvertVideoToMp3 = { convertMp3Clicked = true }
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overflow_sheet_edit_design_video").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("overflow_sheet_convert_mp3").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("تعديل وتصميم الفيديو").assertIsDisplayed()
        composeRule.onNodeWithText("تحويل إلى MP3").assertIsDisplayed()
        assertTrue(editDesignClicked)
        assertTrue(convertMp3Clicked)
    }
}
