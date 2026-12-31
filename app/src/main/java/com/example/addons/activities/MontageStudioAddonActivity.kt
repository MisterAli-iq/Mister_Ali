package com.example.addons.activities

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.addons.AddonHostEvent
import com.example.addons.AddonIsolationRuntime
import com.example.addons.AddonLauncher
import com.example.addons.AppAddonId
import com.example.addons.MediaProcessingEngine
import com.example.addons.MediaProcessingResult
import com.example.addons.MediaSourceOrigin
import com.example.addons.MediaTargetItem
import com.example.addons.StudioWorkspaceMode
import com.example.data.DownloadFolderManager
import com.example.data.local.LocalMediaScanner
import com.example.data.remote.MediaStreamResolver
import com.example.model.PreferredQuality
import com.example.montage.MontageBitmapAndExportEngine
import com.example.montage.MontageExportRecord
import com.example.montage.MontagePickerPurpose
import com.example.montage.MontageProject
import com.example.montage.MontageProjectStore
import com.example.montage.StudioAspectRatio
import com.example.montage.StudioTemplatePreset
import com.example.montage.TextAnimationType
import com.example.montage.TimelineAudioTrack
import com.example.montage.TimelineTextOverlay
import com.example.montage.TimelineVideoClip
import com.example.montage.TimelineVisualOverlay
import com.example.ui.addons.AudioStudioSheet
import com.example.ui.addons.QuickVideoEditorSheet
import com.example.ui.montage.MontageEditorScreen
import com.example.ui.montage.MontageMediaPickerDialog
import com.example.ui.montage.MontagePickableCandidate
import com.example.ui.montage.MontageStudioHubScreen
import com.example.ui.montage.MrTubiPalette
import com.example.ui.theme.RahmaRiadTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Unified, completely isolated standalone Activity for the 3-in-1 Pro Montage & Design Studio:
 * 1. Pro Multi-Track Montage & Design Editor + Cover Designer
 * 2. Integrated Fast Lossless Video Editor & Trimmer (محرر وقص الفيديو)
 * 3. Integrated Audio Studio & MP3 Converter (استوديو الصوت وتحويل MP3)
 *
 * Runs in its own Android Window, Compose root, ViewModelStore, and isolated low-priority
 * thread pool ([AddonIsolationRuntime.dispatcherFor]) so it never affects MainActivity or the main player.
 * Also serves as the direct launch target for the pinned Home Screen Shortcut!
 */
class MontageStudioAddonActivity : ComponentActivity() {

    private val montageStore by lazy { MontageProjectStore(applicationContext) }
    private val isolatedDispatcher by lazy { AddonIsolationRuntime.dispatcherFor(AppAddonId.PRO_MONTAGE_STUDIO) }
    private val incomingLaunchTick = mutableStateOf(0)
    private var incomingTarget: MediaTargetItem? = null
    private var incomingMode: StudioWorkspaceMode = StudioWorkspaceMode.HUB

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeLaunchIntent(intent)

        val snapshot = AddonIsolationRuntime.readHostSnapshot(applicationContext)

        setContent {
            RahmaRiadTheme(
                themeMode = snapshot.themeMode,
                accentColor = snapshot.accentColor,
                artistMode = snapshot.artistMode
            ) {
                val projects by montageStore.projects.collectAsState()
                val exports by montageStore.exports.collectAsState()
                val bookmarks by montageStore.bookmarks.collectAsState()
                val studioSettings by montageStore.studioSettings.collectAsState()

                val launchTick by incomingLaunchTick
                var workspaceMode by remember { mutableStateOf(incomingMode) }
                var activeProject by remember { mutableStateOf<MontageProject?>(null) }
                var activeToolTarget by remember { mutableStateOf<MediaTargetItem?>(null) }
                var launchedDirectlyWithTarget by remember { mutableStateOf(incomingTarget != null) }

                var pickerPurpose by remember { mutableStateOf<MontagePickerPurpose?>(null) }
                var pickerDestination by remember { mutableStateOf(StudioWorkspaceMode.PRO_MONTAGE) }
                var pendingTemplate by remember { mutableStateOf<StudioTemplatePreset?>(null) }

                var isPreparing by remember { mutableStateOf(false) }
                var preparingStatus by remember { mutableStateOf("") }
                val scope = rememberCoroutineScope()

                fun createProjectFromTarget(target: MediaTargetItem): MontageProject {
                    val clip = TimelineVideoClip(
                        title = target.cleanTitle,
                        uriString = target.uriString,
                        localFilePath = target.localFilePath,
                        thumbnailPath = target.thumbnailPath,
                        youtubeVideoId = target.youtubeVideoId,
                        sourceDurationMs = target.durationMs.coerceAtLeast(10_000L),
                        trimStartMs = 0L,
                        trimEndMs = target.durationMs.coerceAtLeast(10_000L)
                    )
                    return MontageProject(
                        title = target.cleanTitle,
                        clips = listOf(clip),
                        showShortsSafeGuides = studioSettings.showShortsSafeZoneByDefault,
                        exportQuality = studioSettings.defaultExportQuality,
                        exportFps = studioSettings.defaultExportFps
                    )
                }

                fun targetFromProject(proj: MontageProject): MediaTargetItem? {
                    val clip = proj.clips.firstOrNull() ?: return null
                    return MediaTargetItem(
                        id = clip.id,
                        title = proj.title.ifBlank { clip.title },
                        uriString = clip.uriString,
                        localFilePath = clip.localFilePath,
                        mediaType = "VIDEO",
                        durationMs = clip.effectiveDurationMs.coerceAtLeast(10_000L),
                        durationFormatted = MediaProcessingEngine.formatDurationMs(clip.effectiveDurationMs),
                        fileSizeBytes = 0L,
                        fileSizeFormatted = "",
                        channelName = "استوديو المونتاج",
                        folderName = "Montage",
                        thumbnailPath = clip.thumbnailPath,
                        thumbnailUrl = "",
                        youtubeVideoId = clip.youtubeVideoId,
                        sourceOrigin = MediaSourceOrigin.LOCAL_FILES,
                        dateModifiedMs = System.currentTimeMillis()
                    )
                }

                fun openTargetInMode(target: MediaTargetItem, mode: StudioWorkspaceMode) {
                    activeToolTarget = target
                    when (mode) {
                        StudioWorkspaceMode.PRO_MONTAGE -> {
                            val existing = activeProject
                            val proj = if (existing != null && existing.clips.firstOrNull()?.localFilePath == target.localFilePath && target.localFilePath.isNotBlank()) {
                                existing
                            } else {
                                createProjectFromTarget(target).also { montageStore.saveProject(it) }
                            }
                            activeProject = proj
                            workspaceMode = StudioWorkspaceMode.PRO_MONTAGE
                        }
                        StudioWorkspaceMode.QUICK_TRIM -> {
                            workspaceMode = StudioWorkspaceMode.QUICK_TRIM
                        }
                        StudioWorkspaceMode.AUDIO_MP3 -> {
                            workspaceMode = StudioWorkspaceMode.AUDIO_MP3
                        }
                        StudioWorkspaceMode.HUB -> {
                            workspaceMode = StudioWorkspaceMode.HUB
                        }
                    }
                }

                fun recordAndEmitToolExport(
                    source: MediaTargetItem,
                    result: MediaProcessingResult,
                    isAudioOnly: Boolean,
                    qualityBadge: String
                ) {
                    if (result.success) {
                        montageStore.recordExport(
                            MontageExportRecord(
                                projectId = source.id,
                                title = result.outputTitle.ifBlank { source.cleanTitle },
                                outputPath = result.outputFilePath,
                                coverPath = result.thumbnailPath.ifBlank { source.thumbnailPath },
                                durationFormatted = result.durationFormatted,
                                fileSizeFormatted = result.fileSizeFormatted,
                                qualityLabel = qualityBadge,
                                aspectLabel = if (isAudioOnly) "صوت MP3/M4A" else "قص بدون فقدان",
                                isAudioOnly = isAudioOnly
                            )
                        )
                        AddonIsolationRuntime.emitEvent(
                            event = AddonHostEvent.MediaProcessed(
                                addonId = AppAddonId.PRO_MONTAGE_STUDIO,
                                source = source,
                                result = result,
                                isAudioOnly = isAudioOnly
                            ),
                            context = this@MontageStudioAddonActivity
                        )
                    }
                }

                // Handle initial launch or onNewIntent launch with a target or direct tool mode
                LaunchedEffect(launchTick) {
                    val target = incomingTarget
                    val requestedMode = incomingMode
                    launchedDirectlyWithTarget = target != null
                    if (target != null) {
                        if (isLocallyAccessibleTarget(target)) {
                            openTargetInMode(target, requestedMode)
                        } else {
                            // Online / remote video launched from Home, Search, Channel, or Video Player:
                            // resolve & download cleanly on our isolated thread pool before opening tool!
                            isPreparing = true
                            preparingStatus = when (requestedMode) {
                                StudioWorkspaceMode.AUDIO_MP3 -> "جاري تجهيز الفيديو للتحويل إلى MP3…"
                                StudioWorkspaceMode.QUICK_TRIM -> "جاري تجهيز الفيديو للقص السريع…"
                                else -> "جاري تجهيز الفيديو للتعديل والتصميم…"
                            }
                            val prepared = prepareRemoteTargetIsolated(
                                target = target,
                                audioOnlyPreferred = requestedMode == StudioWorkspaceMode.AUDIO_MP3,
                                onStatus = { preparingStatus = it }
                            )
                            isPreparing = false
                            preparingStatus = ""
                            if (prepared != null) {
                                openTargetInMode(prepared, requestedMode)
                            } else {
                                Toast.makeText(
                                    this@MontageStudioAddonActivity,
                                    "تعذر تجهيز الفيديو حالياً — يمكنك اختيار فيديو آخر من الاستوديو",
                                    Toast.LENGTH_LONG
                                ).show()
                                workspaceMode = StudioWorkspaceMode.HUB
                            }
                        }
                    } else {
                        when (requestedMode) {
                            StudioWorkspaceMode.QUICK_TRIM -> {
                                workspaceMode = StudioWorkspaceMode.HUB
                                pickerDestination = StudioWorkspaceMode.QUICK_TRIM
                                pickerPurpose = MontagePickerPurpose.ADD_VIDEO
                            }
                            StudioWorkspaceMode.AUDIO_MP3 -> {
                                workspaceMode = StudioWorkspaceMode.HUB
                                pickerDestination = StudioWorkspaceMode.AUDIO_MP3
                                pickerPurpose = MontagePickerPurpose.PICK_MUSIC
                            }
                            else -> {
                                workspaceMode = StudioWorkspaceMode.HUB
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0A0B14))
                        .testTag("isolated_montage_studio_root")
                ) {
                    when (workspaceMode) {
                        StudioWorkspaceMode.HUB -> {
                            MontageStudioHubScreen(
                                projects = projects,
                                exportedVideos = exports,
                                bookmarks = bookmarks,
                                studioSettings = studioSettings,
                                onAddVideoClick = {
                                    pendingTemplate = null
                                    pickerPurpose = null
                                    val freshProject = MontageProject(
                                        title = "مشروع مونتاج جديد",
                                        clips = emptyList(),
                                        showShortsSafeGuides = studioSettings.showShortsSafeZoneByDefault,
                                        exportQuality = studioSettings.defaultExportQuality,
                                        exportFps = studioSettings.defaultExportFps
                                    )
                                    activeProject = freshProject
                                    activeToolTarget = null
                                    pickerDestination = StudioWorkspaceMode.PRO_MONTAGE
                                    workspaceMode = StudioWorkspaceMode.PRO_MONTAGE
                                },
                                onQuickTrimVideoClick = {
                                    pendingTemplate = null
                                    pickerDestination = StudioWorkspaceMode.QUICK_TRIM
                                    pickerPurpose = MontagePickerPurpose.ADD_VIDEO
                                },
                                onAudioMp3StudioClick = {
                                    pendingTemplate = null
                                    pickerDestination = StudioWorkspaceMode.AUDIO_MP3
                                    pickerPurpose = MontagePickerPurpose.PICK_MUSIC
                                },
                                onOpenProject = { proj ->
                                    activeProject = proj
                                    activeToolTarget = targetFromProject(proj)
                                    workspaceMode = StudioWorkspaceMode.PRO_MONTAGE
                                },
                                onDeleteProject = { id ->
                                    montageStore.deleteProject(id)
                                    Toast.makeText(this@MontageStudioAddonActivity, "تم حذف المسودة", Toast.LENGTH_SHORT).show()
                                },
                                onStartWithTemplate = { tpl ->
                                    pendingTemplate = tpl
                                    pickerPurpose = null
                                    val templateProject = MontageProject(
                                        title = tpl.titleArabic,
                                        clips = emptyList(),
                                        transform = com.example.montage.TransformState(aspectRatio = tpl.aspectRatio),
                                        colorGrading = com.example.montage.ColorGradingState(
                                            filterKey = tpl.filterKey,
                                            visualEffect = tpl.effect
                                        ),
                                        textOverlays = listOf(
                                            TimelineTextOverlay(
                                                text = tpl.sampleHeadline,
                                                startMs = 0L,
                                                endMs = 4_500L,
                                                font = tpl.font,
                                                xFraction = 0.5f,
                                                yFraction = 0.22f,
                                                enterAnimation = TextAnimationType.ZOOM_POP
                                            )
                                        ),
                                        showShortsSafeGuides = tpl.aspectRatio == StudioAspectRatio.RATIO_9_16,
                                        exportQuality = studioSettings.defaultExportQuality,
                                        exportFps = studioSettings.defaultExportFps
                                    )
                                    activeProject = templateProject
                                    activeToolTarget = null
                                    pickerDestination = StudioWorkspaceMode.PRO_MONTAGE
                                    workspaceMode = StudioWorkspaceMode.PRO_MONTAGE
                                },
                                onPlayExportedVideo = { rec ->
                                    AddonIsolationRuntime.emitEvent(
                                        event = AddonHostEvent.PlayMediaFile(rec.outputPath, rec.title, rec.isAudioOnly),
                                        context = this@MontageStudioAddonActivity
                                    )
                                    finish()
                                },
                                onShareExportedVideo = { rec ->
                                    MontageBitmapAndExportEngine.shareExportedFile(
                                        context = this@MontageStudioAddonActivity,
                                        filePath = rec.outputPath,
                                        title = rec.title,
                                        isAudio = rec.isAudioOnly
                                    )
                                },
                                onDeleteExportedRecord = { id -> montageStore.deleteExportRecord(id) },
                                onUpdateStudioSettings = montageStore::updateStudioSettings,
                                onPinShortcutFeedback = { msg ->
                                    Toast.makeText(this@MontageStudioAddonActivity, msg, Toast.LENGTH_LONG).show()
                                },
                                onBack = { finish() }
                            )
                        }

                        StudioWorkspaceMode.PRO_MONTAGE -> {
                            val editingProject = activeProject
                            if (editingProject != null) {
                                MontageEditorScreen(
                                    initialProject = editingProject,
                                    studioSettings = studioSettings,
                                    onAutoSaveProject = montageStore::saveProject,
                                    onRequestAddVideo = { latest ->
                                        activeProject = latest
                                        pendingTemplate = null
                                        pickerDestination = StudioWorkspaceMode.PRO_MONTAGE
                                        pickerPurpose = MontagePickerPurpose.ADD_VIDEO
                                    },
                                    onRequestPickMusic = { latest ->
                                        activeProject = latest
                                        pickerDestination = StudioWorkspaceMode.PRO_MONTAGE
                                        pickerPurpose = MontagePickerPurpose.PICK_MUSIC
                                    },
                                    onRequestAddPipVideo = { latest ->
                                        activeProject = latest
                                        pickerDestination = StudioWorkspaceMode.PRO_MONTAGE
                                        pickerPurpose = MontagePickerPurpose.ADD_PIP_VIDEO
                                    },
                                    onUpdateStudioSettings = montageStore::updateStudioSettings,
                                    onPinShortcutFeedback = { msg ->
                                        Toast.makeText(this@MontageStudioAddonActivity, msg, Toast.LENGTH_LONG).show()
                                    },
                                    onExportCompleted = { proj, result, isAudioOnly ->
                                        if (result.success) {
                                            val record = MontageExportRecord(
                                                projectId = proj.id,
                                                title = result.outputTitle.ifBlank { proj.title },
                                                outputPath = result.outputFilePath,
                                                coverPath = result.thumbnailPath.ifBlank { proj.primaryThumbnailPath },
                                                durationFormatted = result.durationFormatted,
                                                fileSizeFormatted = result.fileSizeFormatted,
                                                qualityLabel = if (isAudioOnly) "MP3/M4A" else "${proj.exportQuality.key.uppercase()} • ${proj.exportFps}fps",
                                                aspectLabel = proj.transform.aspectRatio.labelArabic,
                                                isAudioOnly = isAudioOnly
                                            )
                                            montageStore.recordExport(record)
                                            val clip = proj.clips.firstOrNull()
                                            val sourceTarget = MediaTargetItem(
                                                id = clip?.id ?: proj.id,
                                                title = proj.title,
                                                uriString = clip?.uriString.orEmpty(),
                                                localFilePath = clip?.localFilePath.orEmpty(),
                                                mediaType = if (isAudioOnly) "AUDIO" else "VIDEO",
                                                durationMs = proj.totalDurationMs,
                                                durationFormatted = result.durationFormatted,
                                                fileSizeBytes = result.fileSizeBytes,
                                                fileSizeFormatted = result.fileSizeFormatted,
                                                channelName = "استوديو المونتاج",
                                                folderName = "Montage",
                                                thumbnailPath = record.coverPath,
                                                thumbnailUrl = "",
                                                youtubeVideoId = clip?.youtubeVideoId.orEmpty(),
                                                sourceOrigin = MediaSourceOrigin.LOCAL_FILES,
                                                dateModifiedMs = System.currentTimeMillis()
                                            )
                                            AddonIsolationRuntime.emitEvent(
                                                event = AddonHostEvent.MediaProcessed(
                                                    addonId = AppAddonId.PRO_MONTAGE_STUDIO,
                                                    source = sourceTarget,
                                                    result = result,
                                                    isAudioOnly = isAudioOnly
                                                ),
                                                context = this@MontageStudioAddonActivity
                                            )
                                        }
                                    },
                                    onPlayExportedFile = { path, title, audioOnly ->
                                        AddonIsolationRuntime.emitEvent(
                                            event = AddonHostEvent.PlayMediaFile(path, title, audioOnly),
                                            context = this@MontageStudioAddonActivity
                                        )
                                        finish()
                                    },
                                    onBack = {
                                        activeProject = null
                                        workspaceMode = StudioWorkspaceMode.HUB
                                    },
                                    applyStatusBarsPadding = true,
                                    savedProjects = projects,
                                    exportedVideos = exports,
                                    onOpenSavedProject = { proj ->
                                        activeProject = proj
                                        activeToolTarget = targetFromProject(proj)
                                    },
                                    onDeleteSavedProject = { id ->
                                        montageStore.deleteProject(id)
                                    },
                                    onShareExportedRecord = { rec ->
                                        MontageBitmapAndExportEngine.shareExportedFile(
                                            context = this@MontageStudioAddonActivity,
                                            filePath = rec.outputPath,
                                            title = rec.title,
                                            isAudio = rec.isAudioOnly
                                        )
                                    }
                                )
                            } else {
                                workspaceMode = StudioWorkspaceMode.HUB
                            }
                        }

                        StudioWorkspaceMode.QUICK_TRIM -> {
                            val target = activeToolTarget
                            if (target != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding()
                                        .testTag("studio_integrated_quick_trim_pane")
                                ) {
                                    QuickVideoEditorSheet(
                                        target = target,
                                        onExportCompleted = { result ->
                                            recordAndEmitToolExport(
                                                source = target,
                                                result = result,
                                                isAudioOnly = false,
                                                qualityBadge = "قص سريع"
                                            )
                                            Toast.makeText(
                                                this@MontageStudioAddonActivity,
                                                "تم حفظ الفيديو المقصوص في التنزيلات والاستوديو",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            if (launchedDirectlyWithTarget) finish() else workspaceMode = StudioWorkspaceMode.HUB
                                        },
                                        onDismiss = {
                                            if (launchedDirectlyWithTarget) finish() else workspaceMode = StudioWorkspaceMode.HUB
                                        }
                                    )
                                }
                            } else {
                                workspaceMode = StudioWorkspaceMode.HUB
                            }
                        }

                        StudioWorkspaceMode.AUDIO_MP3 -> {
                            val target = activeToolTarget
                            if (target != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding()
                                        .testTag("studio_integrated_audio_mp3_pane")
                                ) {
                                    AudioStudioSheet(
                                        target = target,
                                        onExportCompleted = { result ->
                                            recordAndEmitToolExport(
                                                source = target,
                                                result = result,
                                                isAudioOnly = true,
                                                qualityBadge = "MP3 / M4A"
                                            )
                                            Toast.makeText(
                                                this@MontageStudioAddonActivity,
                                                "تم تحويل وحفظ الملف الصوتي بنجاح",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            if (launchedDirectlyWithTarget) finish() else workspaceMode = StudioWorkspaceMode.HUB
                                        },
                                        onDismiss = {
                                            if (launchedDirectlyWithTarget) finish() else workspaceMode = StudioWorkspaceMode.HUB
                                        }
                                    )
                                }
                            } else {
                                workspaceMode = StudioWorkspaceMode.HUB
                            }
                        }
                    }

                    // Inline Preparing Overlay when launched directly on an online video
                    if (isPreparing && pickerPurpose == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xCCF3F8FD))
                                .testTag("studio_remote_preparing_overlay"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = Color.White,
                                border = BorderStroke(1.2.dp, MrTubiPalette.SkyPrimary.copy(alpha = 0.5f)),
                                shadowElevation = 6.dp,
                                modifier = Modifier.padding(horizontal = 28.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(color = MrTubiPalette.SkyPrimary)
                                    Text(
                                        text = preparingStatus.ifBlank { "جاري تجهيز الملف…" },
                                        color = MrTubiPalette.InkPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    TextButton(onClick = {
                                        isPreparing = false
                                        workspaceMode = StudioWorkspaceMode.HUB
                                    }) {
                                        Text("إلغاء", color = MrTubiPalette.InkMuted)
                                    }
                                }
                            }
                        }
                    }

                    // Unified Media Picker Dialog (Home / Local / Downloads / Search / Bookmarks with inline preview)
                    pickerPurpose?.let { activePurpose ->
                        MontageMediaPickerDialog(
                            purpose = activePurpose,
                            homeSongs = snapshot.homeSongs,
                            localFiles = snapshot.localFiles,
                            downloads = snapshot.downloads,
                            bookmarks = bookmarks,
                            onSearchRemote = { query ->
                                withContext(isolatedDispatcher) {
                                    AddonIsolationRuntime.searchRemoteVideos(query)
                                }
                            },
                            onToggleBookmark = { item ->
                                val added = montageStore.toggleBookmark(item)
                                Toast.makeText(
                                    this@MontageStudioAddonActivity,
                                    if (added) "تم الحفظ في محفوظات المونتاج" else "تمت الإزالة من المحفوظات",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            isPreparingSelection = isPreparing,
                            preparingStatusText = preparingStatus,
                            onSelectCandidate = { candidate ->
                                if (isPreparing) return@MontageMediaPickerDialog
                                isPreparing = true
                                preparingStatus = "جاري تجهيز الاختيار…"
                                scope.launch {
                                    val prepared = prepareCandidateIsolated(
                                        candidate = candidate,
                                        purpose = activePurpose,
                                        onStatus = { status -> preparingStatus = status }
                                    )
                                    isPreparing = false
                                    preparingStatus = ""
                                    if (prepared == null) {
                                        Toast.makeText(
                                            this@MontageStudioAddonActivity,
                                            "تعذر تجهيز الملف المختار حالياً",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        return@launch
                                    }
                                    pickerPurpose = null

                                    // Route directly into Quick Trim or Audio MP3 if picked from Hub quick-tool cards
                                    if (pickerDestination == StudioWorkspaceMode.QUICK_TRIM) {
                                        openTargetInMode(prepared, StudioWorkspaceMode.QUICK_TRIM)
                                        return@launch
                                    }
                                    if (pickerDestination == StudioWorkspaceMode.AUDIO_MP3) {
                                        openTargetInMode(prepared, StudioWorkspaceMode.AUDIO_MP3)
                                        return@launch
                                    }

                                    val currentProj = activeProject
                                    when (activePurpose) {
                                        MontagePickerPurpose.ADD_VIDEO -> {
                                            val newClip = TimelineVideoClip(
                                                title = prepared.cleanTitle,
                                                uriString = prepared.uriString,
                                                localFilePath = prepared.localFilePath,
                                                thumbnailPath = prepared.thumbnailPath,
                                                youtubeVideoId = prepared.youtubeVideoId,
                                                sourceDurationMs = prepared.durationMs.coerceAtLeast(10_000L),
                                                trimStartMs = 0L,
                                                trimEndMs = prepared.durationMs.coerceAtLeast(10_000L)
                                            )
                                            val tpl = pendingTemplate
                                            pendingTemplate = null
                                            val nextProj = if (currentProj == null) {
                                                val base = MontageProject(
                                                    title = prepared.cleanTitle,
                                                    clips = listOf(newClip),
                                                    showShortsSafeGuides = studioSettings.showShortsSafeZoneByDefault,
                                                    exportQuality = studioSettings.defaultExportQuality,
                                                    exportFps = studioSettings.defaultExportFps
                                                )
                                                if (tpl != null) {
                                                    base.copy(
                                                        transform = base.transform.copy(aspectRatio = tpl.aspectRatio),
                                                        colorGrading = base.colorGrading.copy(filterKey = tpl.filterKey, visualEffect = tpl.effect),
                                                        clips = base.clips.map { it.copy(transitionToNext = tpl.transition) },
                                                        textOverlays = listOf(
                                                            TimelineTextOverlay(
                                                                text = tpl.sampleHeadline,
                                                                startMs = 0L,
                                                                endMs = 4_500L.coerceAtMost(newClip.effectiveDurationMs),
                                                                font = tpl.font,
                                                                xFraction = 0.5f,
                                                                yFraction = 0.22f,
                                                                enterAnimation = TextAnimationType.ZOOM_POP
                                                            )
                                                        ),
                                                        showShortsSafeGuides = tpl.aspectRatio == StudioAspectRatio.RATIO_9_16
                                                    )
                                                } else base
                                            } else {
                                                val styledClip = if (tpl != null) {
                                                    newClip.copy(transitionToNext = tpl.transition)
                                                } else newClip
                                                val updatedTitle = if (currentProj.clips.isEmpty() &&
                                                    (currentProj.title.isBlank() || currentProj.title == "مشروع مونتاج جديد")
                                                ) {
                                                    prepared.cleanTitle
                                                } else {
                                                    currentProj.title
                                                }
                                                currentProj.copy(
                                                    title = updatedTitle,
                                                    clips = currentProj.clips + styledClip,
                                                    updatedAtMs = System.currentTimeMillis()
                                                )
                                            }
                                            montageStore.saveProject(nextProj)
                                            activeProject = nextProj
                                            activeToolTarget = prepared
                                            workspaceMode = StudioWorkspaceMode.PRO_MONTAGE
                                        }
                                        MontagePickerPurpose.PICK_MUSIC -> {
                                            if (currentProj != null) {
                                                val track = TimelineAudioTrack(
                                                    title = prepared.cleanTitle,
                                                    uriString = prepared.uriString,
                                                    localFilePath = prepared.localFilePath,
                                                    startAtTimelineMs = 0L,
                                                    trimStartMs = 0L,
                                                    trimEndMs = prepared.durationMs.coerceAtLeast(10_000L),
                                                    volume = 0.85f
                                                )
                                                val nextProj = currentProj.copy(
                                                    audioTracks = currentProj.audioTracks + track,
                                                    updatedAtMs = System.currentTimeMillis()
                                                )
                                                montageStore.saveProject(nextProj)
                                                activeProject = nextProj
                                            }
                                        }
                                        MontagePickerPurpose.ADD_PIP_VIDEO -> {
                                            if (currentProj != null) {
                                                val pip = TimelineVisualOverlay(
                                                    label = prepared.cleanTitle,
                                                    kind = "PIP_VIDEO",
                                                    mediaUriString = prepared.uriString,
                                                    localFilePath = prepared.localFilePath,
                                                    startMs = 0L,
                                                    endMs = prepared.durationMs.coerceAtMost(currentProj.totalDurationMs).coerceAtLeast(3_000L),
                                                    xFraction = 0.65f,
                                                    yFraction = 0.30f
                                                )
                                                val nextProj = currentProj.copy(
                                                    visualOverlays = currentProj.visualOverlays + pip,
                                                    updatedAtMs = System.currentTimeMillis()
                                                )
                                                montageStore.saveProject(nextProj)
                                                activeProject = nextProj
                                            }
                                        }
                                    }
                                }
                            },
                            onDismiss = {
                                if (!isPreparing) {
                                    pickerPurpose = null
                                    pendingTemplate = null
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeLaunchIntent(intent)
        incomingLaunchTick.value += 1
    }

    private fun consumeLaunchIntent(intent: Intent?) {
        val pending = AddonIsolationRuntime.consumePendingTarget(AppAddonId.PRO_MONTAGE_STUDIO, applicationContext)
        val explicitMode = StudioWorkspaceMode.fromKey(intent?.getStringExtra(AddonLauncher.EXTRA_STUDIO_MODE))
        incomingTarget = pending
        incomingMode = explicitMode ?: if (pending != null) StudioWorkspaceMode.PRO_MONTAGE else StudioWorkspaceMode.HUB
    }

    private fun isLocallyAccessibleTarget(target: MediaTargetItem): Boolean {
        val raw = target.localFilePath.trim()
        if (raw.isNotBlank()) {
            if (DownloadFolderManager.isContentUri(raw)) return true
            val file = File(raw.removePrefix("file://"))
            if (file.exists() && file.isFile && file.length() > 0L) return true
        }
        val uri = target.uriString.trim()
        if (DownloadFolderManager.isContentUri(uri)) return true
        if (uri.startsWith("file://")) {
            val file = File(uri.removePrefix("file://"))
            if (file.exists() && file.isFile && file.length() > 0L) return true
        }
        return false
    }

    private suspend fun prepareRemoteTargetIsolated(
        target: MediaTargetItem,
        audioOnlyPreferred: Boolean,
        onStatus: (String) -> Unit
    ): MediaTargetItem? {
        val candidate = MontagePickableCandidate(
            id = target.id,
            title = target.cleanTitle,
            channelName = target.cleanChannelName,
            durationFormatted = target.durationFormatted,
            durationMs = target.durationMs,
            thumbnailUrl = target.thumbnailUrl,
            thumbnailLocalPath = target.thumbnailPath,
            uriString = target.uriString,
            localFilePath = target.localFilePath,
            youtubeVideoId = target.youtubeVideoId,
            isRemote = true,
            sourceLabel = "فيديو متصل"
        )
        return prepareCandidateIsolated(
            candidate = candidate,
            purpose = if (audioOnlyPreferred) MontagePickerPurpose.PICK_MUSIC else MontagePickerPurpose.ADD_VIDEO,
            onStatus = onStatus
        )
    }

    private suspend fun prepareCandidateIsolated(
        candidate: MontagePickableCandidate,
        purpose: MontagePickerPurpose,
        onStatus: (String) -> Unit
    ): MediaTargetItem? = withContext(isolatedDispatcher) {
        val existingLocal = candidate.localFilePath.trim()
        val hasLocalFile = existingLocal.isNotBlank() && (
            DownloadFolderManager.isContentUri(existingLocal) ||
                File(existingLocal.removePrefix("file://")).exists()
            )
        if (!candidate.isRemote || hasLocalFile) {
            val resolvedUri = if (existingLocal.isNotBlank()) {
                DownloadFolderManager.toPlayableUriString(existingLocal)
            } else {
                candidate.uriString
            }
            return@withContext MediaTargetItem(
                id = candidate.id,
                title = candidate.title,
                uriString = resolvedUri,
                localFilePath = existingLocal,
                mediaType = "VIDEO",
                durationMs = candidate.durationMs.coerceAtLeast(10_000L),
                durationFormatted = candidate.durationFormatted.ifBlank { "0:15" },
                fileSizeBytes = 0L,
                fileSizeFormatted = "",
                channelName = candidate.channelName,
                folderName = "Montage",
                thumbnailPath = candidate.thumbnailLocalPath,
                thumbnailUrl = candidate.thumbnailUrl,
                youtubeVideoId = candidate.youtubeVideoId,
                sourceOrigin = MediaSourceOrigin.LOCAL_FILES,
                dateModifiedMs = System.currentTimeMillis()
            )
        }

        onStatus(
            if (purpose == MontagePickerPurpose.PICK_MUSIC) "جاري تجهيز الصوت من الفيديو المختار…"
            else "جاري تنزيل الفيديو المختار للمونتاج…"
        )
        val sourceUrl = candidate.uriString.ifBlank {
            if (candidate.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${candidate.youtubeVideoId}" else ""
        }
        if (sourceUrl.isBlank()) return@withContext null

        val resolved = runCatching {
            MediaStreamResolver.resolvePlayableStream(
                sourceUrl = sourceUrl,
                preferredQuality = PreferredQuality.MEDIUM,
                videoIdHint = candidate.youtubeVideoId
            )
        }.getOrNull() ?: return@withContext null

        val targetUrl = if (purpose == MontagePickerPurpose.PICK_MUSIC) {
            resolved.downloadAudioUrl?.takeIf { it.isNotBlank() } ?: resolved.streamUrl.orEmpty()
        } else {
            resolved.downloadVideoUrl?.takeIf { it.isNotBlank() } ?: resolved.streamUrl.orEmpty()
        }
        if (targetUrl.isBlank()) return@withContext null

        val importDir = File(filesDir, "MontageImports").apply { if (!exists()) mkdirs() }
        val ext = if (purpose == MontagePickerPurpose.PICK_MUSIC) "m4a" else "mp4"
        val outFile = File(importDir, "import_${System.currentTimeMillis()}.$ext")
        val downloadedOk = runCatching {
            val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 25_000
                instanceFollowRedirects = true
                resolved.requestHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            conn.inputStream.use { input ->
                outFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                    }
                }
            }
            conn.disconnect()
            outFile.exists() && outFile.length() > 1_024L
        }.getOrDefault(false)

        if (!downloadedOk) {
            runCatching { outFile.delete() }
            return@withContext null
        }

        val probedDurationMs = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(outFile.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrDefault(0L)
        val durationMs = if (probedDurationMs > 0L) probedDurationMs else candidate.durationMs.coerceAtLeast(15_000L)

        MediaTargetItem(
            id = candidate.id,
            title = candidate.title,
            uriString = Uri.fromFile(outFile).toString(),
            localFilePath = outFile.absolutePath,
            mediaType = if (purpose == MontagePickerPurpose.PICK_MUSIC) "AUDIO" else "VIDEO",
            durationMs = durationMs,
            durationFormatted = MediaProcessingEngine.formatDurationMs(durationMs),
            fileSizeBytes = outFile.length(),
            fileSizeFormatted = LocalMediaScanner.formatFileSize(outFile.length()),
            channelName = candidate.channelName,
            folderName = "MontageImports",
            thumbnailPath = candidate.thumbnailLocalPath,
            thumbnailUrl = candidate.thumbnailUrl,
            youtubeVideoId = candidate.youtubeVideoId,
            sourceOrigin = MediaSourceOrigin.DOWNLOADS,
            dateModifiedMs = System.currentTimeMillis()
        )
    }
}

/**
 * Sleek segmented top bar inside the unified Pro Montage & Design Studio allowing 1-tap switching
 * between Pro Multi-Track Montage, Fast Lossless Video Trim, and Audio Studio / MP3 Converter.
 */
@Composable
private fun StudioIntegratedModeSwitcherBar(
    activeMode: StudioWorkspaceMode,
    canQuickTrim: Boolean,
    onSelectMode: (StudioWorkspaceMode) -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Surface(
            color = Color.White,
            border = BorderStroke(0.8.dp, MrTubiPalette.Border),
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .testTag("studio_integrated_mode_switcher_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canQuickTrim) {
                    StudioModeTabChip(
                        label = "مونتاج وتصميم",
                        icon = Icons.Default.MovieCreation,
                        selected = activeMode == StudioWorkspaceMode.PRO_MONTAGE,
                        activeColor = MrTubiPalette.SkyPrimary,
                        testTag = "studio_mode_tab_montage",
                        onClick = { onSelectMode(StudioWorkspaceMode.PRO_MONTAGE) },
                        modifier = Modifier.weight(1f)
                    )
                    StudioModeTabChip(
                        label = "قص سريع",
                        icon = Icons.Default.ContentCut,
                        selected = activeMode == StudioWorkspaceMode.QUICK_TRIM,
                        activeColor = MrTubiPalette.Emerald,
                        testTag = "studio_mode_tab_quick_trim",
                        onClick = { onSelectMode(StudioWorkspaceMode.QUICK_TRIM) },
                        modifier = Modifier.weight(1f)
                    )
                }
                StudioModeTabChip(
                    label = "تحويل MP3",
                    icon = Icons.Default.GraphicEq,
                    selected = activeMode == StudioWorkspaceMode.AUDIO_MP3,
                    activeColor = MrTubiPalette.SkyDeep,
                    testTag = "studio_mode_tab_audio_mp3",
                    onClick = { onSelectMode(StudioWorkspaceMode.AUDIO_MP3) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StudioModeTabChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) activeColor else MrTubiPalette.SoftSky,
        border = BorderStroke(
            width = if (selected) 1.dp else 0.8.dp,
            color = if (selected) activeColor else MrTubiPalette.Border
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.White else activeColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = if (selected) Color.White else MrTubiPalette.InkPrimary,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
