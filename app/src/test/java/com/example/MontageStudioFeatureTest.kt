package com.example

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import com.example.model.Song
import com.example.model.SongCategory
import android.net.Uri
import com.example.montage.ClipTransitionType
import com.example.montage.MontageArabicFont
import com.example.montage.MontageBitmapAndExportEngine
import com.example.montage.MontageBookmarkItem
import com.example.montage.MontageExportRecord
import com.example.montage.MontageFontManager
import com.example.montage.MontagePickerPurpose
import com.example.montage.MontageProject
import com.example.montage.MontageProjectMath
import com.example.montage.MontageProjectStore
import com.example.montage.MontageStudioSettings
import com.example.montage.OverlayKeyframe
import com.example.montage.StudioAspectRatio
import com.example.montage.StudioExportQuality
import com.example.montage.StudioFontSource
import com.example.montage.TimelineAudioTrack
import com.example.montage.TimelineTextOverlay
import com.example.montage.TimelineVideoClip
import com.example.ui.montage.MontageEditorScreen
import com.example.ui.montage.MontageMediaPickerDialog
import com.example.ui.montage.MontagePickableCandidate
import com.example.ui.montage.MontageStudioHubScreen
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
@Config(sdk = [33])
class MontageStudioFeatureTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun montageStore_persistsDraftsExportsBookmarksAndSettings() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = MontageProjectStore(context)

        val clip = TimelineVideoClip(
            title = "مقطع تجريبي",
            uriString = "file:///tmp/demo.mp4",
            localFilePath = "/tmp/demo.mp4",
            sourceDurationMs = 20_000L,
            trimStartMs = 0L,
            trimEndMs = 20_000L
        )
        val project = MontageProject(
            id = "proj_test_1",
            title = "مشروع كربلاء",
            clips = listOf(clip)
        )
        store.saveProject(project)
        assertTrue(store.projects.value.any { it.id == "proj_test_1" && it.title == "مشروع كربلاء" })

        val bookmark = MontageBookmarkItem(
            id = "bm_1",
            title = "نغمة هادئة",
            channelName = "القناة",
            durationFormatted = "3:20",
            durationMs = 200_000L,
            thumbnailUrl = "",
            thumbnailLocalPath = "",
            uriString = "https://www.youtube.com/watch?v=abc12345678",
            localFilePath = "",
            youtubeVideoId = "abc12345678",
            isRemote = true
        )
        val added = store.toggleBookmark(bookmark)
        assertTrue(added)
        assertTrue(store.bookmarks.value.any { it.id == "bm_1" })
        val removed = store.toggleBookmark(bookmark)
        assertFalse(removed)
        assertFalse(store.bookmarks.value.any { it.id == "bm_1" })

        val rec = MontageExportRecord(
            id = "exp_1",
            projectId = "proj_test_1",
            title = "فيديو معدّل",
            outputPath = "/tmp/out.mp4",
            coverPath = "",
            durationFormatted = "0:20",
            fileSizeFormatted = "12 MB",
            qualityLabel = "1080P • 30fps",
            aspectLabel = "9:16 شورتس"
        )
        store.recordExport(rec)
        assertTrue(store.exports.value.any { it.id == "exp_1" })

        store.updateStudioSettings { it.copy(defaultExportQuality = StudioExportQuality.UHD_4K, autoSaveEnabled = true) }
        val reloaded = MontageProjectStore(context)
        assertEquals(StudioExportQuality.UHD_4K, reloaded.studioSettings.value.defaultExportQuality)
        assertTrue(reloaded.projects.value.any { it.id == "proj_test_1" })
        assertTrue(reloaded.exports.value.any { it.id == "exp_1" })
    }

    @Test
    fun montageMath_estimatesFileSizesAndInterpolatesKeyframes() {
        val s720 = MontageProjectMath.estimateExportSizeMb(30_000L, StudioExportQuality.HD_720, 30, false)
        val s1080 = MontageProjectMath.estimateExportSizeMb(30_000L, StudioExportQuality.FHD_1080, 30, false)
        val s4k = MontageProjectMath.estimateExportSizeMb(30_000L, StudioExportQuality.UHD_4K, 30, false)
        val s1080At60 = MontageProjectMath.estimateExportSizeMb(30_000L, StudioExportQuality.FHD_1080, 60, false)
        val audioOnly = MontageProjectMath.estimateExportSizeMb(30_000L, StudioExportQuality.FHD_1080, 30, true)

        assertTrue(s720 < s1080)
        assertTrue(s1080 < s4k)
        assertTrue(s1080At60 > s1080)
        assertTrue(audioOnly < s720)

        val kfs = listOf(
            OverlayKeyframe(timeMs = 0L, xFraction = 0.2f, yFraction = 0.2f, scale = 1.0f, opacity = 0.5f),
            OverlayKeyframe(timeMs = 2_000L, xFraction = 0.8f, yFraction = 0.6f, scale = 2.0f, opacity = 1.0f)
        )
        val mid = MontageProjectMath.interpolateKeyframes(kfs, 1_000L, 0.5f, 0.5f, 1f, 1f)
        assertEquals(0.5f, mid.xFraction, 0.01f)
        assertEquals(0.4f, mid.yFraction, 0.01f)
        assertEquals(1.5f, mid.scale, 0.01f)
        assertEquals(0.75f, mid.opacity, 0.01f)
    }

    @Test
    fun removeImageBackground_stripsBorderColorAndKeepsSubject() {
        val bmp = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        for (x in 6..13) {
            for (y in 6..13) {
                bmp.setPixel(x, y, Color.rgb(20, 40, 200))
            }
        }
        val cutout = MontageBitmapAndExportEngine.removeImageBackground(bmp)
        assertEquals(0, Color.alpha(cutout.getPixel(0, 0)))
        assertEquals(255, Color.alpha(cutout.getPixel(10, 10)))
    }

    @Test
    fun hubScreen_displaysAddVideoEditedGridAndSettingsPinShortcutButton() {
        var addVideoClicked = false
        var pinShortcutFeedbackReceived = false
        val exportRecord = MontageExportRecord(
            id = "grid_vid_1",
            projectId = "p1",
            title = "مونتاج شورتس جديد",
            outputPath = "/tmp/vid.mp4",
            coverPath = "",
            durationFormatted = "0:45",
            fileSizeFormatted = "18 MB",
            qualityLabel = "1080P • 60fps",
            aspectLabel = "9:16 شورتس"
        )

        composeRule.setContent {
            MontageStudioHubScreen(
                projects = emptyList(),
                exportedVideos = listOf(exportRecord),
                bookmarks = emptyList(),
                studioSettings = MontageStudioSettings(),
                onAddVideoClick = { addVideoClicked = true },
                onOpenProject = {},
                onDeleteProject = {},
                onStartWithTemplate = {},
                onPlayExportedVideo = {},
                onShareExportedVideo = {},
                onDeleteExportedRecord = {},
                onUpdateStudioSettings = {},
                onPinShortcutFeedback = { pinShortcutFeedbackReceived = true },
                onBack = {}
            )
        }

        composeRule.onNodeWithTag("montage_studio_hub_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("montage_hub_add_video_button").assertIsDisplayed().performClick()
        assertTrue(addVideoClicked)

        composeRule.onNodeWithTag("montage_hub_grid")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("montage_exported_grid_item_grid_vid_1"))
        composeRule.onNodeWithTag("montage_exported_grid_item_grid_vid_1").assertIsDisplayed()

        // Open Studio Settings and verify Home Screen Shortcut button
        composeRule.onNodeWithTag("montage_hub_settings_button").performClick()
        composeRule.onNodeWithTag("montage_settings_pin_shortcut_button").assertIsDisplayed().performClick()
        assertTrue(pinShortcutFeedbackReceived)
    }

    @Test
    fun mediaPicker_supportsInlinePreviewBookmarkWithoutDownloadAndSelect() {
        var bookmarked: MontageBookmarkItem? = null
        var selected: MontagePickableCandidate? = null

        val homeSong = Song(
            id = "yt_song_1",
            title = "مقطع رئيسي للمعاينة",
            arabicTitle = "مقطع رئيسي للمعاينة",
            composer = "قناة تجريبية",
            category = SongCategory.ALL,
            durationFormatted = "2:15",
            durationSeconds = 135,
            viewsCount = "10K",
            sourcePlatform = "YouTube",
            youtubeVideoId = "dQw4w9WgXcQ",
            externalUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
        )

        composeRule.setContent {
            MontageMediaPickerDialog(
                purpose = MontagePickerPurpose.PICK_MUSIC,
                homeSongs = listOf(homeSong),
                localFiles = emptyList(),
                downloads = emptyList(),
                bookmarks = emptyList(),
                onSearchRemote = { emptyList() },
                onToggleBookmark = { bookmarked = it },
                onSelectCandidate = { selected = it },
                onDismiss = {}
            )
        }

        composeRule.onNodeWithTag("montage_media_picker_dialog").assertIsDisplayed()
        // Save button saves to bookmarks without selecting/downloading
        composeRule.onNodeWithTag("montage_picker_save_yt_song_1").performClick()
        assertNotNull(bookmarked)
        assertEquals(null, selected)

        // Tapping video row opens inline preview inside the picker
        composeRule.onNodeWithTag("montage_picker_item_yt_song_1").performClick()
        composeRule.onNodeWithTag("montage_picker_inline_preview").assertIsDisplayed()

        // Tapping Select button triggers selection (which starts download only after selection)
        composeRule.onNodeWithTag("montage_picker_select_yt_song_1").performClick()
        assertNotNull(selected)
        assertEquals("yt_song_1", selected?.id)
    }

    @Test
    fun editorScreen_supportsSplitUndoSafeZonesCoverDesignerAndProExportSheet() {
        val clip = TimelineVideoClip(
            id = "clip_1",
            title = "فيديو المونتاج",
            uriString = "file:///tmp/sample.mp4",
            localFilePath = "/tmp/sample.mp4",
            sourceDurationMs = 12_000L,
            trimStartMs = 0L,
            trimEndMs = 12_000L
        )
        val project = MontageProject(
            id = "edit_1",
            title = "مشروع تجريبي",
            clips = listOf(clip),
            showShortsSafeGuides = false
        )

        composeRule.setContent {
            MontageEditorScreen(
                initialProject = project,
                studioSettings = MontageStudioSettings(),
                onAutoSaveProject = {},
                onRequestAddVideo = {},
                onRequestPickMusic = {},
                onRequestAddPipVideo = {},
                onUpdateStudioSettings = {},
                onPinShortcutFeedback = {},
                onExportCompleted = { _, _, _ -> },
                onPlayExportedFile = { _, _, _ -> },
                onBack = {}
            )
        }

        composeRule.onNodeWithTag("montage_editor_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_minimal_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("montage_editor_export_button").assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_save_draft_button").assertIsDisplayed()
        composeRule.onNodeWithTag("montage_undo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_options_menu_button").assertIsDisplayed()

        // Verify hidden top buttons & tabs are completely gone
        composeRule.onNodeWithTag("mrtubi_primary_top_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("mrtubi_secondary_top_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("mrtubi_mode_tabs").assertDoesNotExist()
        composeRule.onNodeWithTag("mrtubi_tab_editor").assertDoesNotExist()
        composeRule.onNodeWithTag("mrtubi_tab_my_videos").assertDoesNotExist()
        composeRule.onNodeWithTag("montage_editor_settings_button").assertDoesNotExist()
        composeRule.onNodeWithTag("studio_integrated_mode_switcher_bar").assertDoesNotExist()

        composeRule.onNodeWithTag("montage_timeline_view").performScrollTo().assertIsDisplayed()

        // Toggle Shorts Safe-Zone Guides via Options menu
        composeRule.onNodeWithTag("montage_preview_stage").performScrollTo()
        composeRule.onNodeWithTag("mrtubi_options_menu_button").performClick()
        composeRule.onNodeWithTag("montage_editor_safe_zone_toggle").performClick()
        composeRule.onNodeWithTag("montage_shorts_safe_zone_overlay").assertIsDisplayed()

        // Split clip & Undo
        composeRule.onNodeWithTag("montage_split_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("montage_undo_button").performClick()

        // Verify Tools Strip is pinned at the very bottom, bottom two music buttons are HIDDEN,
        // and "عرض الشبكة" (Grid View) button is inside the tools list as the last item
        composeRule.onNodeWithTag("mrtubi_bottom_editor_dock").assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_quick_tools_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_add_music_section").assertDoesNotExist()
        composeRule.onNodeWithTag("mrtubi_add_music_from_files_button").assertDoesNotExist()
        composeRule.onNodeWithTag("mrtubi_add_music_from_video_button").assertDoesNotExist()

        // Scroll horizontally inside tools strip to the last item ("عرض الشبكة") and toggle grid view
        composeRule.onNodeWithTag("mrtubi_strip_grid_toggle_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("mrtubi_strip_grid_container").assertIsDisplayed()

        // Tapping a tool expands its inspector strictly ABOVE the bottom tools strip (not below!)
        composeRule.onNodeWithTag("mrtubi_basic_stabilize").performScrollTo().performClick()
        composeRule.onNodeWithTag("mrtubi_inline_inspector_stabilize").assertIsDisplayed()
        composeRule.waitForIdle()
        val inspectorBounds = composeRule.onNodeWithTag("mrtubi_inline_inspector_stabilize").fetchSemanticsNode().boundsInRoot
        val toolsBounds = composeRule.onNodeWithTag("mrtubi_quick_tools_strip").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Tool inspector must appear ABOVE bottom tools strip (inspector bottom=${inspectorBounds.bottom}, tools top=${toolsBounds.top})",
            inspectorBounds.bottom <= toolsBounds.top + 2f
        )

        // Verify Music tool inspector still provides device & video music buttons cleanly
        composeRule.onNodeWithTag("mrtubi_quick_music").performScrollTo().performClick()
        composeRule.onNodeWithTag("mrtubi_inspector_music_from_files_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_inspector_music_from_video_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_appearance_adjust").performScrollTo().assertIsDisplayed()

        // Open Cover Designer from Options menu
        composeRule.onNodeWithTag("mrtubi_options_menu_button").performClick()
        composeRule.onNodeWithTag("mrtubi_options_cover_item").performClick()
        composeRule.onNodeWithTag("montage_cover_designer_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("montage_cover_headline_input").assertIsDisplayed()
        composeRule.onNodeWithText("تصميم صورة واجهة الفيديو").assertIsDisplayed()
    }

    @Test
    fun editorScreen_allowsPickingVideoDirectlyInsideEditorWhenEmpty() {
        var addVideoRequested = false
        val emptyProject = MontageProject(
            id = "empty_proj_1",
            title = "مشروع مونتاج جديد",
            clips = emptyList()
        )

        composeRule.setContent {
            MontageEditorScreen(
                initialProject = emptyProject,
                studioSettings = MontageStudioSettings(),
                onAutoSaveProject = {},
                onRequestAddVideo = { addVideoRequested = true },
                onRequestPickMusic = {},
                onRequestAddPipVideo = {},
                onUpdateStudioSettings = {},
                onPinShortcutFeedback = {},
                onExportCompleted = { _, _, _ -> },
                onPlayExportedFile = { _, _, _ -> },
                onBack = {}
            )
        }

        composeRule.onNodeWithTag("montage_editor_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_editor_empty_pick_video_button").assertIsDisplayed().performClick()
        assertTrue(addVideoRequested)
    }

    @Test
    fun timeline_hidesEmptyTracksAndShowsCollapsibleLayersOnlyWhenAdded() {
        val clip = TimelineVideoClip(
            id = "clip_only",
            title = "مقطع أساسي",
            uriString = "file:///tmp/base.mp4",
            localFilePath = "/tmp/base.mp4",
            sourceDurationMs = 15_000L,
            trimStartMs = 0L,
            trimEndMs = 15_000L
        )
        val bareProject = MontageProject(
            id = "bare_proj",
            title = "بدون طبقات إضافية",
            clips = listOf(clip),
            textOverlays = emptyList(),
            visualOverlays = emptyList(),
            audioTracks = emptyList()
        )

        composeRule.setContent {
            MontageEditorScreen(
                initialProject = bareProject,
                studioSettings = MontageStudioSettings(),
                onAutoSaveProject = {},
                onRequestAddVideo = {},
                onRequestPickMusic = {},
                onRequestAddPipVideo = {},
                onUpdateStudioSettings = {},
                onPinShortcutFeedback = {},
                onExportCompleted = { _, _, _ -> },
                onPlayExportedFile = { _, _, _ -> },
                onBack = {}
            )
        }

        composeRule.onNodeWithTag("montage_timeline_view").performScrollTo().assertIsDisplayed()
        // All empty secondary tracks AND the removed separate transitions row must not exist
        composeRule.onNodeWithTag("mrtubi_timeline_music_track").assertDoesNotExist()
        composeRule.onNodeWithTag("mrtubi_timeline_text_track").assertDoesNotExist()
        composeRule.onNodeWithTag("mrtubi_timeline_visual_track").assertDoesNotExist()
        composeRule.onNodeWithTag("mrtubi_timeline_transitions_track").assertDoesNotExist()
        composeRule.onNodeWithTag("mrtubi_timeline_layers_collapse_bar").assertDoesNotExist()
    }

    @Test
    fun timeline_showsCollapsibleLayersAndInlineSeamTransitionPickerBetweenClips() {
        val clip1 = TimelineVideoClip(
            id = "c1",
            title = "المشهد الأول",
            uriString = "file:///tmp/c1.mp4",
            localFilePath = "/tmp/c1.mp4",
            sourceDurationMs = 6_000L,
            trimStartMs = 0L,
            trimEndMs = 6_000L,
            transitionToNext = ClipTransitionType.NONE
        )
        val clip2 = TimelineVideoClip(
            id = "c2",
            title = "المشهد الثاني",
            uriString = "file:///tmp/c2.mp4",
            localFilePath = "/tmp/c2.mp4",
            sourceDurationMs = 6_000L,
            trimStartMs = 0L,
            trimEndMs = 6_000L
        )
        val projectWithLayers = MontageProject(
            id = "layered_proj",
            title = "مشروع مع انتقال ونص وموسيقى",
            clips = listOf(clip1, clip2),
            textOverlays = listOf(
                TimelineTextOverlay(
                    id = "txt_1",
                    text = "عنوان ترحيبي",
                    startMs = 0L,
                    endMs = 4_000L
                )
            ),
            audioTracks = listOf(
                TimelineAudioTrack(
                    id = "aud_1",
                    title = "موسيقى هادئة.mp3",
                    uriString = "file:///tmp/m.mp3",
                    localFilePath = "/tmp/m.mp3",
                    trimStartMs = 0L,
                    trimEndMs = 8_000L
                )
            )
        )

        var latestSaved: MontageProject? = null

        composeRule.setContent {
            MontageEditorScreen(
                initialProject = projectWithLayers,
                studioSettings = MontageStudioSettings(),
                onAutoSaveProject = { latestSaved = it },
                onRequestAddVideo = {},
                onRequestPickMusic = {},
                onRequestAddPipVideo = {},
                onUpdateStudioSettings = {},
                onPinShortcutFeedback = {},
                onExportCompleted = { _, _, _ -> },
                onPlayExportedFile = { _, _, _ -> },
                onBack = {}
            )
        }

        // Separate transitions row is gone; inline button at seam between c1 and c2 is visible
        composeRule.onNodeWithTag("mrtubi_timeline_transitions_track").assertDoesNotExist()
        composeRule.onNodeWithTag("montage_timeline_view").performScrollTo()
        composeRule.onNodeWithTag("mrtubi_inline_transition_btn_c1").performScrollTo().assertIsDisplayed().performClick()

        // Tapping inline seam button opens Transition Type Picker Dialog
        composeRule.onNodeWithTag("mrtubi_inline_transition_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_seam_transition_fade").performClick()

        // Dialog dismisses and transition is applied to clip c1
        composeRule.onNodeWithTag("mrtubi_inline_transition_picker_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("mrtubi_save_draft_button").performClick()
        assertEquals(ClipTransitionType.FADE, latestSaved?.clips?.firstOrNull { it.id == "c1" }?.transitionToNext)

        // Added Text & Music tracks appear inside collapsible layers bar, while empty Visual track stays hidden
        composeRule.onNodeWithTag("mrtubi_timeline_layers_collapse_bar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_timeline_text_track").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_timeline_music_track").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_timeline_visual_track").assertDoesNotExist()

        // Tap collapse bar to fold secondary tracks cleanly
        composeRule.onNodeWithTag("mrtubi_timeline_layers_collapse_bar").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mrtubi_timeline_music_track").assertDoesNotExist()
    }

    @Test
    fun textTool_showsFontPickerStoreDialogAndDeviceImportButton() {
        val clip = TimelineVideoClip(
            id = "c_font",
            title = "مقطع",
            uriString = "file:///tmp/f.mp4",
            localFilePath = "/tmp/f.mp4",
            sourceDurationMs = 10_000L,
            trimStartMs = 0L,
            trimEndMs = 10_000L
        )
        val project = MontageProject(
            id = "font_ui_proj",
            title = "اختبار الخطوط",
            clips = listOf(clip),
            textOverlays = listOf(
                TimelineTextOverlay(id = "t_1", text = "نص تجريبي", startMs = 0L, endMs = 4_000L)
            )
        )

        composeRule.setContent {
            MontageEditorScreen(
                initialProject = project,
                studioSettings = MontageStudioSettings(),
                onAutoSaveProject = {},
                onRequestAddVideo = {},
                onRequestPickMusic = {},
                onRequestAddPipVideo = {},
                onUpdateStudioSettings = {},
                onPinShortcutFeedback = {},
                onExportCompleted = { _, _, _ -> },
                onPlayExportedFile = { _, _, _ -> },
                onBack = {}
            )
        }

        // Open Text tool from bottom-pinned Unified Quick Strip
        composeRule.onNodeWithTag("mrtubi_quick_tools_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_quick_text").performScrollTo().performClick()
        composeRule.onNodeWithTag("mrtubi_font_picker_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_import_device_font_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_open_font_store_button").performScrollTo().performClick()

        // Font Store Dialog opens displaying downloadable Arabic fonts catalog
        composeRule.onNodeWithTag("mrtubi_font_store_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_font_store_item_almarai").assertIsDisplayed()
    }

    @Test
    fun timeline_directTrimHandlesAdjustTextDurationDirectlyOnProgressBar() {
        val clip = TimelineVideoClip(
            id = "c_trim",
            title = "مقطع فيديو",
            uriString = "file:///tmp/t.mp4",
            localFilePath = "/tmp/t.mp4",
            sourceDurationMs = 15_000L,
            trimStartMs = 0L,
            trimEndMs = 15_000L
        )
        val project = MontageProject(
            id = "trim_handle_proj",
            title = "اختبار ضبط مدة الظهور",
            clips = listOf(clip),
            textOverlays = listOf(
                TimelineTextOverlay(id = "txt_dur", text = "عنوان مباشر", startMs = 0L, endMs = 4_000L)
            )
        )
        var latestSaved: MontageProject? = null

        composeRule.setContent {
            MontageEditorScreen(
                initialProject = project,
                studioSettings = MontageStudioSettings(),
                onAutoSaveProject = { latestSaved = it },
                onRequestAddVideo = {},
                onRequestPickMusic = {},
                onRequestAddPipVideo = {},
                onUpdateStudioSettings = {},
                onPinShortcutFeedback = {},
                onExportCompleted = { _, _, _ -> },
                onPlayExportedFile = { _, _, _ -> },
                onBack = {}
            )
        }

        // Verify direct Start & End trim handles exist right on the timeline text bar
        composeRule.onNodeWithTag("mrtubi_timeline_text_track").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_timeline_text_bar_txt_dur").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_trim_start_handle_txt_dur").assertIsDisplayed()
        composeRule.onNodeWithTag("mrtubi_trim_end_handle_txt_dur").assertIsDisplayed()

        // Dragging end handle in RTL toward left extends endMs directly on the timeline
        composeRule.onNodeWithTag("mrtubi_trim_end_handle_txt_dur").performTouchInput {
            swipeLeft(startX = centerX, endX = centerX - 160f, durationMillis = 200L)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mrtubi_save_draft_button").performClick()

        val updatedText = latestSaved?.textOverlays?.firstOrNull { it.id == "txt_dur" }
        assertNotNull(updatedText)
        assertTrue(
            "Dragging end trim handle on timeline must extend text endMs beyond 4000ms (was ${updatedText?.endMs})",
            (updatedText?.endMs ?: 0L) > 4_000L
        )
    }

    @Test
    fun fontManager_validatesImportsDeletesAndPersistsCustomFontPathInProject(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        // Verify catalog contains 6 bundled + 12 downloadable fonts
        val allFonts = MontageFontManager.getAllFonts(context)
        assertEquals(MontageArabicFont.entries.size, allFonts.count { it.source == StudioFontSource.BUNDLED })
        assertTrue(allFonts.count { it.source == StudioFontSource.DOWNLOADABLE } >= 12)

        // Create a valid OpenType/TrueType header temp file and an invalid file
        val validTtf = File(context.cacheDir, "Test_Custom_Arabic.ttf").apply {
            val bytes = ByteArray(64)
            bytes[0] = 0x00; bytes[1] = 0x01; bytes[2] = 0x00; bytes[3] = 0x00
            writeBytes(bytes)
        }
        val invalidFile = File(context.cacheDir, "NotAFont.txt").apply {
            writeText("hello world not a font binary")
        }

        assertTrue(MontageFontManager.isValidFontBinary(validTtf))
        assertFalse(MontageFontManager.isValidFontBinary(invalidFile))

        // Import valid TTF from file URI
        val importRes = MontageFontManager.importFontFromUri(context, Uri.fromFile(validTtf), "خط عربي مخصص.ttf")
        assertTrue(importRes.isSuccess)
        val imported = importRes.getOrThrow()
        assertEquals(StudioFontSource.DEVICE_IMPORTED, imported.source)
        assertEquals("خط عربي مخصص", imported.arabicName)
        assertTrue(File(imported.localFilePath).exists())
        assertTrue(MontageFontManager.getReadyFonts(context).any { it.id == imported.id })

        // Verify invalid file is rejected cleanly
        val invalidRes = MontageFontManager.importFontFromUri(context, Uri.fromFile(invalidFile), "bad.ttf")
        assertTrue(invalidRes.isFailure)

        // Verify MontageProjectStore persists customFontPath and customFontName
        val store = MontageProjectStore(context)
        val proj = MontageProject(
            id = "custom_font_proj",
            title = "مشروع بخط مخصص",
            textOverlays = listOf(
                TimelineTextOverlay(
                    id = "txt_cf",
                    text = "سلام",
                    customFontPath = imported.localFilePath,
                    customFontName = imported.arabicName
                )
            )
        )
        store.saveProject(proj)
        val reloaded = MontageProjectStore(context).projects.value.first { it.id == "custom_font_proj" }
        assertEquals(imported.localFilePath, reloaded.textOverlays.first().customFontPath)
        assertEquals("خط عربي مخصص", reloaded.textOverlays.first().customFontName)

        // Clean up imported font
        assertTrue(MontageFontManager.deleteFont(context, imported))
        assertFalse(File(imported.localFilePath).exists())
    }
}


