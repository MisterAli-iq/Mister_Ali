package com.example.ui.montage

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.view.TextureView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.addons.MediaProcessingEngine
import com.example.addons.MediaProcessingResult
import com.example.data.local.RealMediaThumbnail
import com.example.montage.CanvasBackgroundStyle
import com.example.montage.ClipTransitionType
import com.example.montage.ColorGradingState
import com.example.montage.DrawingStroke
import com.example.montage.MontageBitmapAndExportEngine
import com.example.montage.MontageClipAnimation
import com.example.montage.MontageExportRecord
import com.example.montage.MontageFontManager
import com.example.montage.MontageProject
import com.example.montage.MontageProjectMath
import com.example.montage.MontageStudioSettings
import com.example.montage.MontageVoiceRecorder
import com.example.montage.OverlayMaskShape
import com.example.montage.StudioExportQuality
import com.example.montage.TextAlignmentMode
import com.example.montage.TextAnimationType
import com.example.montage.TimelineAudioTrack
import com.example.montage.TimelineVideoClip
import com.example.montage.VideoEffectType
import java.io.File
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class MrTubiStudioTab { EDITOR, MY_VIDEOS }

/**
 * MR Tubi Integrated Pro Montage & Design Studio Screen:
 * - Light icy-white theme with sky-blue secondary/accent color & full Arabic RTL UI
 * - Primary Top Bar: Settings, MR Tubi logo + "استوديو التصميم المتكامل" + "إضافة احترافية",
 *   prominent "تصدير الفيديو HD", Back, and Grid/Safe-Zone button
 * - Secondary Top Bar (moved from bottom — ZERO bottom action bar!):
 *   "مشاركة", "تراجع", "حفظ كمسودة", "الخيارات" (...)
 * - Segmented Tabs: "المحرر" (default active) & "فيديوهاتي" (inline drafts & edited videos grid)
 * - Video Preview Stage with draggable & resizable selection frame, Fullscreen, Delete selected,
 *   timecode pill, and -10s / Play-Pause / +10s controls
 * - Multi-Track Timeline + ALL inline tool groups directly inside the editor (zero external pages!)
 */
@Composable
fun MontageEditorScreen(
    initialProject: MontageProject,
    studioSettings: MontageStudioSettings,
    onAutoSaveProject: (MontageProject) -> Unit,
    onRequestAddVideo: (MontageProject) -> Unit,
    onRequestPickMusic: (MontageProject) -> Unit,
    onRequestAddPipVideo: (MontageProject) -> Unit,
    onUpdateStudioSettings: ((MontageStudioSettings) -> MontageStudioSettings) -> Unit,
    onPinShortcutFeedback: (String) -> Unit,
    onExportCompleted: (MontageProject, MediaProcessingResult, Boolean) -> Unit,
    onPlayExportedFile: (path: String, title: String, audioOnly: Boolean) -> Unit,
    onBack: () -> Unit,
    applyStatusBarsPadding: Boolean = true,
    savedProjects: List<MontageProject> = emptyList(),
    exportedVideos: List<MontageExportRecord> = emptyList(),
    onOpenSavedProject: (MontageProject) -> Unit = {},
    onDeleteSavedProject: (String) -> Unit = {},
    onShareExportedRecord: (MontageExportRecord) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var project by remember(initialProject.id) { mutableStateOf(initialProject) }
    LaunchedEffect(initialProject) {
        if (initialProject.id == project.id && initialProject != project) {
            project = initialProject
        }
    }

    val undoStack = remember(initialProject.id) { mutableStateListOf<MontageProject>() }
    val redoStack = remember(initialProject.id) { mutableStateListOf<MontageProject>() }

    fun mutateProject(reason: String, block: (MontageProject) -> MontageProject) {
        val next = block(project).copy(updatedAtMs = System.currentTimeMillis())
        if (next != project) {
            undoStack.add(project)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
            project = next
        }
    }

    // Auto-save debounce
    LaunchedEffect(project, studioSettings.autoSaveEnabled) {
        if (studioSettings.autoSaveEnabled && project.clips.isNotEmpty()) {
            delay(850L)
            onAutoSaveProject(project)
        }
    }

    var activeMainTab by remember { mutableStateOf(MrTubiStudioTab.EDITOR) }
    var activeTool by remember { mutableStateOf<MrTubiInlineTool?>(null) }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var timelineZoom by remember { mutableFloatStateOf(1.0f) }

    var selectedClipId by remember(initialProject.id) { mutableStateOf(initialProject.clips.firstOrNull()?.id) }
    LaunchedEffect(project.clips) {
        if (selectedClipId == null && project.clips.isNotEmpty()) {
            selectedClipId = project.clips.first().id
        }
    }
    var selectedTextId by remember(initialProject.id) { mutableStateOf(initialProject.textOverlays.firstOrNull()?.id) }
    var selectedVisualId by remember(initialProject.id) { mutableStateOf<String?>(null) }
    var selectedAudioId by remember(initialProject.id) { mutableStateOf(initialProject.audioTracks.firstOrNull()?.id) }

    var isDrawingMode by remember { mutableStateOf(false) }
    var brushColorHex by remember { mutableLongStateOf(0xFF1598E5) }
    var brushWidthDp by remember { mutableFloatStateOf(6f) }
    var currentStrokePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    val voiceRecorder = remember { MontageVoiceRecorder(context) }
    var isRecordingVoiceover by remember { mutableStateOf(false) }

    var showOptionsMenu by remember { mutableStateOf(false) }
    var transitionPickerClipId by remember { mutableStateOf<String?>(null) }
    var showCoverDesigner by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showFullscreenPreview by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var exportAudioOnly by remember { mutableStateOf(false) }
    var exportSaveToGallery by remember(studioSettings.saveCopyToGalleryByDefault) {
        mutableStateOf(studioSettings.saveCopyToGalleryByDefault)
    }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableIntStateOf(0) }
    var lastExportResult by remember { mutableStateOf<MediaProcessingResult?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(statusBanner) {
        if (!statusBanner.isNullOrBlank()) {
            delay(2800L)
            statusBanner = null
        }
    }

    // Device Audio Picker ("إضافة موسيقى من ملفاتي") — zero broad storage permission (Play Policy compliant!)
    val deviceAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = resolveDocumentDisplayName(context, uri).ifBlank { "موسيقى من ملفاتي" }
            val track = TimelineAudioTrack(
                title = displayName,
                uriString = uri.toString(),
                localFilePath = "",
                startAtTimelineMs = playheadMs,
                trimStartMs = 0L,
                trimEndMs = project.totalDurationMs.coerceAtLeast(15_000L),
                volume = 0.85f
            )
            mutateProject("إضافة موسيقى من ملفاتي") { p -> p.copy(audioTracks = p.audioTracks + track) }
            selectedAudioId = track.id
            statusBanner = "تمت إضافة «$displayName» إلى مسار الموسيقى"
        }
    }

    // Compute active clip at current playhead
    val activeClipWithOffset: Pair<TimelineVideoClip?, Long> = remember(project.clips, playheadMs) {
        var acc = 0L
        for (clip in project.clips) {
            val dur = clip.effectiveDurationMs
            if (playheadMs < acc + dur) {
                return@remember clip to (playheadMs - acc)
            }
            acc += dur
        }
        project.clips.lastOrNull() to 0L
    }
    val activeClip = activeClipWithOffset.first

    // Real ExoPlayer preview for active video clip
    val stagePlayer = remember(context) {
        runCatching {
            ExoPlayer.Builder(context).build().apply {
                playWhenReady = false
                repeatMode = ExoPlayer.REPEAT_MODE_OFF
            }
        }.getOrNull()
    }

    // Secondary ExoPlayer for added background music track
    val bgAudioPlayer = remember(context) {
        runCatching {
            ExoPlayer.Builder(context).build().apply {
                playWhenReady = false
            }
        }.getOrNull()
    }

    DisposableEffect(stagePlayer, bgAudioPlayer) {
        onDispose {
            runCatching { stagePlayer?.release() }
            runCatching { bgAudioPlayer?.release() }
            runCatching { voiceRecorder.stopRecording() }
        }
    }

    val primaryClipSource = activeClip?.localFilePath?.takeIf { it.isNotBlank() && File(it).exists() }
        ?: activeClip?.uriString.orEmpty()

    LaunchedEffect(primaryClipSource, stagePlayer) {
        if (stagePlayer != null && primaryClipSource.isNotBlank()) {
            runCatching {
                val uri = if (primaryClipSource.startsWith("/")) Uri.fromFile(File(primaryClipSource))
                else Uri.parse(primaryClipSource)
                stagePlayer.setMediaItem(MediaItem.fromUri(uri))
                stagePlayer.prepare()
            }
        }
    }

    val firstMusicSource = project.audioTracks.firstOrNull { it.uriString.isNotBlank() || it.localFilePath.isNotBlank() }
    LaunchedEffect(firstMusicSource?.id, bgAudioPlayer) {
        if (bgAudioPlayer != null && firstMusicSource != null) {
            val src = firstMusicSource.localFilePath.takeIf { it.isNotBlank() && File(it).exists() }
                ?: firstMusicSource.uriString
            if (src.isNotBlank()) {
                runCatching {
                    val uri = if (src.startsWith("/")) Uri.fromFile(File(src)) else Uri.parse(src)
                    bgAudioPlayer.setMediaItem(MediaItem.fromUri(uri))
                    bgAudioPlayer.prepare()
                }
            }
        }
    }

    // Apply live volume & speed
    LaunchedEffect(
        isPlaying,
        project.muteOriginalVideo,
        project.originalVideoVolume,
        activeClip?.speed,
        activeClip?.isMuted,
        firstMusicSource?.volume
    ) {
        runCatching {
            stagePlayer?.volume = if (project.muteOriginalVideo || activeClip?.isMuted == true) 0f
            else project.originalVideoVolume.coerceIn(0f, 1.5f)
            stagePlayer?.playbackParameters = PlaybackParameters((activeClip?.speed ?: 1f).coerceIn(0.25f, 4f))
            stagePlayer?.playWhenReady = isPlaying && activeClip?.isFrozenFrame != true
        }
        runCatching {
            bgAudioPlayer?.volume = firstMusicSource?.volume?.coerceIn(0f, 1.5f) ?: 0.85f
            bgAudioPlayer?.playWhenReady = isPlaying && firstMusicSource != null
        }
    }

    // Smooth playhead ticker
    LaunchedEffect(isPlaying, project.totalDurationMs) {
        while (isPlaying) {
            delay(50L)
            val next = playheadMs + 50L
            if (next >= project.totalDurationMs) {
                playheadMs = 0L
                isPlaying = false
                runCatching { stagePlayer?.seekTo(0L); bgAudioPlayer?.seekTo(0L) }
            } else {
                playheadMs = next
            }
        }
    }

    fun seekRelative(deltaMs: Long) {
        val target = (playheadMs + deltaMs).coerceIn(0L, project.totalDurationMs)
        playheadMs = target
        runCatching { stagePlayer?.seekTo(target) }
    }

    fun performUndo() {
        if (undoStack.isNotEmpty()) {
            redoStack.add(project)
            project = undoStack.removeAt(undoStack.lastIndex)
            statusBanner = "تم التراجع عن آخر تعديل"
        } else {
            statusBanner = "لا توجد خطوة سابقة للتراجع"
        }
    }

    fun performRedo() {
        if (redoStack.isNotEmpty()) {
            undoStack.add(project)
            project = redoStack.removeAt(redoStack.lastIndex)
            statusBanner = "تمت الإعادة"
        }
    }

    fun splitActiveClipAtPlayhead() {
        val clip = activeClip ?: return
        val localOffset = activeClipWithOffset.second
        val splitPointInSource = clip.trimStartMs + (localOffset * clip.speed).toLong()
        val safeSplit = splitPointInSource.coerceIn(
            clip.trimStartMs + 500L,
            (clip.trimEndMs - 500L).coerceAtLeast(clip.trimStartMs + 500L)
        )
        if (safeSplit <= clip.trimStartMs + 300L || safeSplit >= clip.trimEndMs - 300L) {
            statusBanner = "حرّك المؤشر إلى منتصف المقطع لتقسيمه"
            return
        }
        mutateProject("تقسيم المقطع") { p ->
            val idx = p.clips.indexOfFirst { it.id == clip.id }
            if (idx < 0) return@mutateProject p
            val left = clip.copy(trimEndMs = safeSplit)
            val right = clip.copy(id = UUID.randomUUID().toString(), trimStartMs = safeSplit)
            val updated = p.clips.toMutableList().apply {
                this[idx] = left
                add(idx + 1, right)
            }
            p.copy(clips = updated)
        }
        statusBanner = "تم تقسيم الفيديو عند موضع التشغيل"
    }

    fun insertFreezeFrameAtPlayhead() {
        val clip = activeClip ?: return
        val freeze = clip.copy(
            id = UUID.randomUUID().toString(),
            title = "لقطة مجمدة (${clip.title})",
            isFrozenFrame = true,
            freezeDurationMs = 3_000L
        )
        mutateProject("تجميد لقطة") { p ->
            val idx = p.clips.indexOfFirst { it.id == clip.id }.coerceAtLeast(0)
            val list = p.clips.toMutableList()
            list.add((idx + 1).coerceAtMost(list.size), freeze)
            p.copy(clips = list)
        }
        statusBanner = "تمت إضافة لقطة مجمدة لمدة 3 ثوانٍ"
    }

    fun deleteSelectedOverlay() {
        when {
            selectedTextId != null && project.textOverlays.any { it.id == selectedTextId } -> {
                val targetId = selectedTextId
                mutateProject("حذف النص المحدد") { p ->
                    p.copy(textOverlays = p.textOverlays.filterNot { it.id == targetId })
                }
                selectedTextId = project.textOverlays.lastOrNull()?.id
                statusBanner = "تم حذف النص المحدد"
            }
            selectedVisualId != null && project.visualOverlays.any { it.id == selectedVisualId } -> {
                val targetId = selectedVisualId
                mutateProject("حذف العنصر المحدد") { p ->
                    p.copy(visualOverlays = p.visualOverlays.filterNot { it.id == targetId })
                }
                selectedVisualId = project.visualOverlays.lastOrNull()?.id
                statusBanner = "تم حذف العنصر المحدد"
            }
            else -> statusBanner = "اضغط على نص أو ملصق لتحديده ثم حذفه"
        }
    }

    fun toggleTool(tool: MrTubiInlineTool) {
        activeTool = if (activeTool == tool) null else tool
    }

    val scrollState = rememberScrollState()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MrTubiPalette.Background)
                .then(if (applyStatusBarsPadding) Modifier.statusBarsPadding() else Modifier)
                .navigationBarsPadding()
                .testTag("montage_editor_screen")
        ) {
            // =========================================================================
            // 1. SINGLE MINIMAL TOP BAR:
            //    ONLY: "الخيارات" (...) | "تراجع" | "حفظ مسودة" | "تصدير HD" (top-end)
            //    All other top buttons (Brand, Settings, Grid, Mode Switcher,
            //    Editor / My Videos tabs) are hidden per user request!
            // =========================================================================
            Surface(
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mrtubi_minimal_top_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Options (...) Menu Button
                    Box {
                        Surface(
                            onClick = { showOptionsMenu = true },
                            shape = CircleShape,
                            color = MrTubiPalette.SoftSky,
                            border = BorderStroke(1.dp, MrTubiPalette.Border),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("mrtubi_options_menu_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.MoreHoriz,
                                    contentDescription = "الخيارات",
                                    tint = MrTubiPalette.InkPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false },
                            containerColor = Color.White
                        ) {
                            DropdownMenuItem(
                                text = { Text("إعادة (Redo)", color = MrTubiPalette.InkPrimary, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = null, tint = MrTubiPalette.SkyPrimary) },
                                onClick = {
                                    showOptionsMenu = false
                                    performRedo()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("مشاركة الفيديو", color = MrTubiPalette.InkPrimary, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = MrTubiPalette.SkyPrimary) },
                                onClick = {
                                    showOptionsMenu = false
                                    val exportedPath = project.lastExportedPath
                                    if (exportedPath.isNotBlank() && File(exportedPath).exists()) {
                                        MontageBitmapAndExportEngine.shareExportedFile(
                                            context = context,
                                            filePath = exportedPath,
                                            title = project.title,
                                            isAudio = false
                                        )
                                    } else {
                                        exportAudioOnly = false
                                        showExportSheet = true
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (project.showShortsSafeGuides) "إخفاء شبكة الأمان" else "إظهار شبكة الأمان",
                                        color = MrTubiPalette.InkPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.GridView, contentDescription = null, tint = MrTubiPalette.SkyDeep) },
                                modifier = Modifier.testTag("montage_editor_safe_zone_toggle"),
                                onClick = {
                                    showOptionsMenu = false
                                    mutateProject("تبديل حدود الشبكة") { p ->
                                        p.copy(showShortsSafeGuides = !p.showShortsSafeGuides)
                                    }
                                    statusBanner = if (!project.showShortsSafeGuides) "تم إظهار شبكة الأمان" else "تم إخفاء شبكة الأمان"
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("تصميم صورة واجهة الفيديو", color = MrTubiPalette.InkPrimary, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, tint = MrTubiPalette.SkyPrimary) },
                                modifier = Modifier.testTag("mrtubi_options_cover_item"),
                                onClick = {
                                    showOptionsMenu = false
                                    showCoverDesigner = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("تحويل وتصدير الصوت MP3", color = MrTubiPalette.InkPrimary, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = { Icon(Icons.Default.AudioFile, contentDescription = null, tint = MrTubiPalette.Emerald) },
                                onClick = {
                                    showOptionsMenu = false
                                    exportAudioOnly = true
                                    lastExportResult = null
                                    showExportSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("إعدادات الاستوديو والاختصار", color = MrTubiPalette.InkPrimary, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null, tint = MrTubiPalette.InkSecondary) },
                                modifier = Modifier.testTag("mrtubi_options_settings_item"),
                                onClick = {
                                    showOptionsMenu = false
                                    showSettingsDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("إعادة ضبط الألوان والفلاتر", color = MrTubiPalette.InkPrimary, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = { Icon(Icons.Default.RestartAlt, contentDescription = null, tint = MrTubiPalette.InkMuted) },
                                onClick = {
                                    showOptionsMenu = false
                                    mutateProject("إعادة ضبط الألوان") { p -> p.copy(colorGrading = ColorGradingState()) }
                                    statusBanner = "تمت إعادة ضبط الألوان"
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("الرجوع إلى الاستوديو", color = MrTubiPalette.InkMuted, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = MrTubiPalette.InkMuted) },
                                onClick = {
                                    showOptionsMenu = false
                                    onBack()
                                }
                            )
                        }
                    }

                    // Undo Button ("تراجع")
                    TopActionPillButton(
                        label = "تراجع",
                        icon = Icons.AutoMirrored.Filled.Undo,
                        highlighted = undoStack.isNotEmpty(),
                        testTag = "montage_undo_button",
                        modifier = Modifier.weight(0.88f),
                        onClick = { performUndo() }
                    )

                    // Save Draft Button ("حفظ مسودة")
                    TopActionPillButton(
                        label = "حفظ مسودة",
                        icon = Icons.Default.CloudDone,
                        highlighted = false,
                        testTag = "mrtubi_save_draft_button",
                        modifier = Modifier.weight(1.12f),
                        onClick = {
                            onAutoSaveProject(project)
                            statusBanner = "تم حفظ المشروع كمسودة بنجاح"
                        }
                    )

                    // Prominent Export Button ("تصدير HD") — placed at the top-end slot where MP3 button used to be
                    Button(
                        onClick = {
                            if (project.clips.isEmpty()) {
                                statusBanner = "اختر فيديو أولاً للبدء بالتعديل والتصدير"
                                onRequestAddVideo(project)
                            } else {
                                exportAudioOnly = false
                                lastExportResult = null
                                showExportSheet = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MrTubiPalette.SkyPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1.05f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("montage_editor_export_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "تصدير",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = Color.White
                        ) {
                            Text(
                                text = "HD",
                                color = MrTubiPalette.SkyDeep,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            // Status Toast Banner
            if (!statusBanner.isNullOrBlank()) {
                Surface(
                    color = MrTubiPalette.SoftSkyStrong,
                    border = BorderStroke(1.dp, MrTubiPalette.SkyPrimary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusBanner.orEmpty(),
                        color = MrTubiPalette.SkyDeep,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // =========================================================================
            // DIRECT EDITOR WORKSPACE (Editor / My Videos tabs hidden per user request)
            // =========================================================================
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(top = 8.dp, bottom = 24.dp)
                    .testTag("mrtubi_editor_scroll_container"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                    // =====================================================================
                    // 4. INTERACTIVE VIDEO PREVIEW STAGE
                    //    - Draggable + Resizable Selection Frame (white handles + sky border)
                    //    - Fullscreen + Delete Selected Element buttons
                    //    - Timecode pill (00:00:00 / 00:00:00) + -10s / Play-Pause / +10s
                    // =====================================================================
                    val previewAspect = project.transform.aspectRatio.ratio ?: (16f / 9f)
                    val animProgress = ((playheadMs % 4_000L) / 4_000f).coerceIn(0f, 1f)
                    val clipAnimScale = when (project.transform.clipAnimation) {
                        MontageClipAnimation.ZOOM_IN -> 1f + animProgress * 0.14f
                        MontageClipAnimation.ZOOM_OUT -> 1.14f - animProgress * 0.14f
                        MontageClipAnimation.KEN_BURNS -> 1.04f + animProgress * 0.10f
                        else -> 1f
                    }
                    val clipAnimAlpha = when (project.transform.clipAnimation) {
                        MontageClipAnimation.FADE_IN -> (playheadMs / 1_200f).coerceIn(0.35f, 1f)
                        else -> 1f
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .height(198.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF0F172A))
                            .border(1.2.dp, MrTubiPalette.BorderStrong, RoundedCornerShape(18.dp))
                            .testTag("montage_preview_stage"),
                        contentAlignment = Alignment.Center
                    ) {
                        val canvasBgColor = when (project.transform.backgroundStyle) {
                            CanvasBackgroundStyle.SOLID_COLOR -> Color(project.transform.backgroundColorHex)
                            else -> Color(0xFF0F172A)
                        }

                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(previewAspect.coerceIn(0.56f, 2.0f), matchHeightConstraintsFirst = true)
                                .clip(RoundedCornerShape(12.dp))
                                .background(canvasBgColor)
                                .pointerInput(isDrawingMode, brushColorHex, brushWidthDp) {
                                    if (isDrawingMode) {
                                        detectDragGestures(
                                            onDragStart = { offset ->
                                                val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                currentStrokePoints = listOf(nx to ny)
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                currentStrokePoints = currentStrokePoints + (nx to ny)
                                            },
                                            onDragEnd = {
                                                if (currentStrokePoints.size >= 2) {
                                                    val stroke = DrawingStroke(
                                                        colorHex = brushColorHex,
                                                        strokeWidthDp = brushWidthDp,
                                                        points = currentStrokePoints
                                                    )
                                                    mutateProject("رسم حر") { p -> p.copy(drawingStrokes = p.drawingStrokes + stroke) }
                                                }
                                                currentStrokePoints = emptyList()
                                            }
                                        )
                                    }
                                }
                        ) {
                            val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                            val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                            // Optional blurred backdrop
                            if (project.transform.backgroundStyle == CanvasBackgroundStyle.FIT_BLUR && activeClip != null) {
                                RealMediaThumbnail(
                                    uriString = activeClip.uriString,
                                    localFilePath = activeClip.localFilePath.takeIf { it.isNotBlank() },
                                    thumbnailLocalPath = activeClip.thumbnailPath.takeIf { it.isNotBlank() },
                                    youtubeVideoId = activeClip.youtubeVideoId,
                                    mediaType = "VIDEO",
                                    contentDescription = null,
                                    targetWidthDp = 240,
                                    targetHeightDp = 240,
                                    modifier = Modifier.fillMaxSize().blur(18.dp).alpha(0.55f)
                                )
                            }

                            // Live inline clip transition preview when playhead crosses a cut seam
                            val seamTransitionEffect: Pair<ClipTransitionType, Float> = remember(project.clips, playheadMs) {
                                var boundaryMs = 0L
                                val windowMs = 360f
                                for (i in 0 until project.clips.lastIndex) {
                                    boundaryMs += project.clips[i].effectiveDurationMs
                                    val tr = project.clips[i].transitionToNext
                                    if (tr != ClipTransitionType.NONE) {
                                        val dist = kotlin.math.abs(playheadMs - boundaryMs).toFloat()
                                        if (dist < windowMs) {
                                            return@remember tr to (1f - dist / windowMs).coerceIn(0f, 1f)
                                        }
                                    }
                                }
                                ClipTransitionType.NONE to 0f
                            }
                            val trType = seamTransitionEffect.first
                            val trStrength = seamTransitionEffect.second

                            // Transformed video layer
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val trZoom = if (trType == ClipTransitionType.ZOOM_IN) 1f + trStrength * 0.22f else 1f
                                        val zoom = project.transform.cropZoom.coerceIn(1f, 3f) * clipAnimScale * trZoom
                                        scaleX = zoom * if (project.transform.flipHorizontal) -1f else 1f
                                        scaleY = zoom * if (project.transform.flipVertical) -1f else 1f
                                        rotationZ = project.transform.rotationDegrees.toFloat()
                                        translationX = when (trType) {
                                            ClipTransitionType.SLIDE_LEFT -> -trStrength * 90f
                                            ClipTransitionType.WIPE -> trStrength * 60f
                                            else -> 0f
                                        }
                                        val trAlpha = if (trType == ClipTransitionType.FADE) (1f - trStrength * 0.72f) else 1f
                                        alpha = (clipAnimAlpha * trAlpha).coerceIn(0.15f, 1f)
                                    }
                            ) {
                                if (stagePlayer != null && primaryClipSource.isNotBlank()) {
                                    AndroidView(
                                        factory = { ctx ->
                                            TextureView(ctx).also { tv ->
                                                runCatching { stagePlayer.setVideoTextureView(tv) }
                                            }
                                        },
                                        update = { tv ->
                                            runCatching { stagePlayer.setVideoTextureView(tv) }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else if (activeClip != null) {
                                    RealMediaThumbnail(
                                        uriString = activeClip.uriString,
                                        localFilePath = activeClip.localFilePath.takeIf { it.isNotBlank() },
                                        thumbnailLocalPath = activeClip.thumbnailPath.takeIf { it.isNotBlank() },
                                        youtubeVideoId = activeClip.youtubeVideoId,
                                        mediaType = "VIDEO",
                                        contentDescription = activeClip.title,
                                        targetWidthDp = 320,
                                        targetHeightDp = 240,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    // Direct In-Editor Video Picker CTA when entering editor before picking a video
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        Color(0xFF0F172A),
                                                        Color(0xFF12304D),
                                                        Color(0xFF0B2239)
                                                    )
                                                )
                                            )
                                            .clickable { onRequestAddVideo(project) }
                                            .padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(MrTubiPalette.SkyPrimary.copy(alpha = 0.22f))
                                                .border(1.2.dp, MrTubiPalette.SkyLight, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.VideoCall,
                                                contentDescription = null,
                                                tint = MrTubiPalette.SkyLight,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "اختر فيديو لبدء المونتاج والتصميم",
                                            color = Color.White,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Button(
                                            onClick = { onRequestAddVideo(project) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MrTubiPalette.SkyPrimary,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("mrtubi_editor_empty_pick_video_button")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("اختيار فيديو", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                            }

                            // Flash transition white pulse overlay when playhead crosses FLASH seam
                            if (trType == ClipTransitionType.FLASH && trStrength > 0.05f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.White.copy(alpha = (trStrength * 0.85f).coerceIn(0f, 0.85f)))
                                )
                            }

                            // Live Filter & Color Grading Tint
                            val filterTint = when (project.colorGrading.filterKey) {
                                "cinematic" -> Color(0x280E3A5D)
                                "warm_gold" -> Color(0x2CF59E0B)
                                "cool_teal" -> Color(0x2806B6D4)
                                "vintage" -> Color(0x3292400E)
                                "vivid_pop" -> Color(0x1E1598E5)
                                "bw" -> Color(0x551E293B)
                                else -> Color.Transparent
                            }
                            if (filterTint != Color.Transparent) {
                                Box(modifier = Modifier.fillMaxSize().background(filterTint))
                            }
                            val brightnessOverlay = project.colorGrading.brightness
                            if (brightnessOverlay > 0.02f) {
                                Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = (brightnessOverlay * 0.55f).coerceIn(0f, 0.35f))))
                            } else if (brightnessOverlay < -0.02f) {
                                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = (-brightnessOverlay * 0.7f).coerceIn(0f, 0.45f))))
                            }

                            // Visual Effects Overlay
                            when (project.colorGrading.visualEffect) {
                                VideoEffectType.CINEMA_BARS -> {
                                    Box(modifier = Modifier.fillMaxWidth().height(20.dp).background(Color.Black).align(Alignment.TopCenter))
                                    Box(modifier = Modifier.fillMaxWidth().height(20.dp).background(Color.Black).align(Alignment.BottomCenter))
                                }
                                VideoEffectType.VIGNETTE -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(
                                            Brush.radialGradient(listOf(Color.Transparent, Color(0x99000000)))
                                        )
                                    )
                                }
                                VideoEffectType.GLOW -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(
                                            Brush.radialGradient(listOf(Color(0x3338BDF8), Color.Transparent))
                                        )
                                    )
                                }
                                VideoEffectType.DREAMY_SOFT -> {
                                    Box(modifier = Modifier.fillMaxSize().background(Color(0x22E0F2FE)))
                                }
                                VideoEffectType.RETRO_GRAIN -> {
                                    Box(modifier = Modifier.fillMaxSize().background(Color(0x2678350F)))
                                }
                                VideoEffectType.NONE -> Unit
                            }

                            // Freehand Drawing Strokes
                            if (project.drawingStrokes.isNotEmpty() || currentStrokePoints.isNotEmpty()) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val all = project.drawingStrokes + if (currentStrokePoints.size >= 2) {
                                        listOf(DrawingStroke(colorHex = brushColorHex, strokeWidthDp = brushWidthDp, points = currentStrokePoints))
                                    } else emptyList()
                                    all.forEach { st ->
                                        if (st.points.size >= 2) {
                                            val path = Path().apply {
                                                moveTo(st.points.first().first * size.width, st.points.first().second * size.height)
                                                st.points.drop(1).forEach { (px, py) -> lineTo(px * size.width, py * size.height) }
                                            }
                                            drawPath(
                                                path = path,
                                                color = Color(st.colorHex),
                                                style = Stroke(width = st.strokeWidthDp * density.density, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                            )
                                        }
                                    }
                                }
                            }

                            // Visual Overlays (Stickers / Shapes / PIP) with Draggable & Resizable Selection Frame
                            project.visualOverlays.filter { playheadMs in it.startMs..it.endMs }.forEach { vis ->
                                val interp = MontageProjectMath.interpolateKeyframes(
                                    keyframes = vis.keyframes,
                                    timeMs = playheadMs,
                                    fallbackX = vis.xFraction,
                                    fallbackY = vis.yFraction,
                                    fallbackScale = vis.scale,
                                    fallbackOpacity = vis.opacity
                                )
                                val isSel = vis.id == selectedVisualId
                                val shape = when (vis.maskShape) {
                                    OverlayMaskShape.CIRCLE -> CircleShape
                                    OverlayMaskShape.ROUNDED_RECT -> RoundedCornerShape(14.dp)
                                    else -> RoundedCornerShape(6.dp)
                                }
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                x = ((interp.xFraction - 0.5f) * stageW).roundToInt(),
                                                y = ((interp.yFraction - 0.5f) * stageH).roundToInt()
                                            )
                                        }
                                        .align(Alignment.Center)
                                        .alpha(interp.opacity.coerceIn(0.1f, 1f))
                                        .pointerInput(vis.id, stageW, stageH) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                selectedVisualId = vis.id
                                                selectedTextId = null
                                                val dx = dragAmount.x / stageW
                                                val dy = dragAmount.y / stageH
                                                mutateProject("تحريك العنصر") { p ->
                                                    p.copy(visualOverlays = p.visualOverlays.map {
                                                        if (it.id == vis.id) it.copy(
                                                            xFraction = (it.xFraction + dx).coerceIn(0.08f, 0.92f),
                                                            yFraction = (it.yFraction + dy).coerceIn(0.08f, 0.92f)
                                                        ) else it
                                                    })
                                                }
                                            }
                                        }
                                        .clickable {
                                            selectedVisualId = vis.id
                                            selectedTextId = null
                                        }
                                ) {
                                    MrTubiSelectableBoundingFrame(
                                        selected = isSel,
                                        onResizeDelta = { delta ->
                                            mutateProject("تغيير حجم العنصر") { p ->
                                                p.copy(visualOverlays = p.visualOverlays.map {
                                                    if (it.id == vis.id) it.copy(scale = (it.scale + delta).coerceIn(0.5f, 2.5f)) else it
                                                })
                                            }
                                        }
                                    ) {
                                        if (vis.kind == "PIP_IMAGE" && vis.mediaUriString.isNotBlank()) {
                                            AsyncImage(
                                                model = vis.mediaUriString,
                                                contentDescription = vis.label,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size((74 * interp.scale).dp)
                                                    .clip(shape)
                                            )
                                        } else {
                                            Text(
                                                text = vis.stickerEmoji.ifBlank { "✨" },
                                                fontSize = (28f * interp.scale).sp
                                            )
                                        }
                                    }
                                }
                            }

                            // Timed Text & Subtitle Overlays with Draggable & Resizable Selection Frame
                            project.textOverlays.filter { playheadMs in it.startMs..it.endMs }.forEach { txt ->
                                val interp = MontageProjectMath.interpolateKeyframes(
                                    keyframes = txt.keyframes,
                                    timeMs = playheadMs,
                                    fallbackX = txt.xFraction,
                                    fallbackY = txt.yFraction,
                                    fallbackScale = txt.scale,
                                    fallbackOpacity = 1f
                                )
                                val isSel = txt.id == selectedTextId
                                val elapsed = (playheadMs - txt.startMs).coerceAtLeast(0L)
                                val animAlpha = when (txt.enterAnimation) {
                                    TextAnimationType.FADE -> (elapsed / 500f).coerceIn(0.25f, 1f)
                                    else -> 1f
                                }
                                val displayStr = if (txt.enterAnimation == TextAnimationType.TYPEWRITER && elapsed < 1_800L) {
                                    val count = ((elapsed / 1_800f) * txt.text.length).toInt().coerceIn(1, txt.text.length.coerceAtLeast(1))
                                    txt.text.take(count)
                                } else txt.text

                                val textBrush = if (txt.isGradientText) {
                                    Brush.horizontalGradient(listOf(Color(txt.textColorHex), Color(txt.gradientEndColorHex)))
                                } else null

                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                x = ((interp.xFraction - 0.5f) * stageW).roundToInt(),
                                                y = ((interp.yFraction - 0.5f) * stageH).roundToInt()
                                            )
                                        }
                                        .align(Alignment.Center)
                                        .alpha(animAlpha)
                                        .pointerInput(txt.id, stageW, stageH) {
                                            detectDragGestures { change, dragAmount ->
                                                change.consume()
                                                selectedTextId = txt.id
                                                selectedVisualId = null
                                                val dx = dragAmount.x / stageW
                                                val dy = dragAmount.y / stageH
                                                mutateProject("تحريك النص") { p ->
                                                    p.copy(textOverlays = p.textOverlays.map {
                                                        if (it.id == txt.id) it.copy(
                                                            xFraction = (it.xFraction + dx).coerceIn(0.08f, 0.92f),
                                                            yFraction = (it.yFraction + dy).coerceIn(0.08f, 0.92f)
                                                        ) else it
                                                    })
                                                }
                                            }
                                        }
                                        .clickable {
                                            selectedTextId = txt.id
                                            selectedVisualId = null
                                            activeTool = MrTubiInlineTool.TEXT
                                        }
                                ) {
                                    MrTubiSelectableBoundingFrame(
                                        selected = isSel,
                                        onResizeDelta = { delta ->
                                            mutateProject("تغيير حجم النص") { p ->
                                                p.copy(textOverlays = p.textOverlays.map {
                                                    if (it.id == txt.id) it.copy(scale = (it.scale + delta).coerceIn(0.6f, 2.2f)) else it
                                                })
                                            }
                                        }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .then(
                                                    if (txt.hasBackgroundBox) Modifier
                                                        .background(Color(txt.backgroundColorHex), RoundedCornerShape(10.dp))
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                    else Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                        ) {
                                            val resolvedFontFamily = remember(txt.font, txt.customFontPath) {
                                                MontageFontManager.resolveComposeFontFamily(txt.font, txt.customFontPath)
                                            }
                                            Text(
                                                text = displayStr,
                                                style = if (textBrush != null) {
                                                    TextStyle(brush = textBrush)
                                                } else {
                                                    TextStyle(color = Color(txt.textColorHex))
                                                },
                                                fontSize = (txt.fontSizeSp * interp.scale).sp,
                                                fontFamily = resolvedFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                textAlign = when (txt.alignment) {
                                                    TextAlignmentMode.RIGHT -> TextAlign.End
                                                    TextAlignmentMode.LEFT -> TextAlign.Start
                                                    TextAlignmentMode.CENTER -> TextAlign.Center
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Shorts Safe-Zone Guides Overlay
                            if (project.showShortsSafeGuides) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .border(1.5.dp, Color(0xAA38BDF8))
                                        .testTag("montage_shorts_safe_zone_overlay")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(0.22f)
                                            .align(Alignment.BottomCenter)
                                            .background(Color(0x331598E5))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(0.16f)
                                            .align(Alignment.CenterEnd)
                                            .background(Color(0x331598E5))
                                    )
                                    Text(
                                        text = "حدود الشبكة الآمنة",
                                        color = Color(0xFFBAE6FD),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(top = 4.dp)
                                            .background(Color(0xAA0F172A), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        // Stabilize Active Pill inside preview (top end)
                        if (project.transform.stabilizeEnabled) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xCC0F172A),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = null, tint = MrTubiPalette.SkyLight, modifier = Modifier.size(12.dp))
                                    Text("تثبيت تلقائي", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Preview Top Corner Actions: Fullscreen + Delete Selected Element
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { showFullscreenPreview = true },
                                modifier = Modifier.testTag("mrtubi_preview_fullscreen_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x990F172A)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Fullscreen, contentDescription = "ملء الشاشة", tint = Color.White, modifier = Modifier.size(19.dp))
                                }
                            }
                            IconButton(
                                onClick = { deleteSelectedOverlay() },
                                modifier = Modifier.testTag("mrtubi_preview_delete_selected_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x990F172A)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف العنصر المحدد", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Preview Bottom Overlay: Timecode Pill & -10s / Play-Pause / +10s Controls (only when video loaded)
                        if (project.clips.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Transport Controls: Rewind 10s, Sky-Blue Play/Pause, Forward 10s
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = { seekRelative(-10_000L) },
                                        modifier = Modifier.testTag("mrtubi_preview_rewind_10")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x990F172A)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Replay10, contentDescription = "رجوع 10 ثوانٍ", tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                    }

                                    Surface(
                                        onClick = { isPlaying = !isPlaying },
                                        shape = CircleShape,
                                        color = MrTubiPalette.SkyPrimary,
                                        shadowElevation = 4.dp,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("mrtubi_preview_play_pause")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                                tint = Color.White,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { seekRelative(10_000L) },
                                        modifier = Modifier.testTag("mrtubi_preview_forward_10")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x990F172A)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Forward10, contentDescription = "تقديم 10 ثوانٍ", tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }

                                // Current / Total Timecode Pill
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xBB0F172A),
                                    modifier = Modifier.testTag("mrtubi_preview_timecode")
                                ) {
                                    Text(
                                        text = "${formatMrTubiTimecode(playheadMs)} / ${formatMrTubiTimecode(project.totalDurationMs)}",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    // =====================================================================
                    // 5. MULTI-TRACK INTERACTIVE TIMELINE
                    // =====================================================================
                    MontageTimelineView(
                        project = project,
                        playheadMs = playheadMs,
                        isPlaying = isPlaying,
                        zoomLevel = timelineZoom,
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty(),
                        selectedClipId = selectedClipId,
                        selectedTextId = selectedTextId,
                        selectedVisualId = selectedVisualId,
                        selectedAudioId = selectedAudioId,
                        onTogglePlay = { isPlaying = !isPlaying },
                        onSeekMs = { ms ->
                            playheadMs = ms.coerceIn(0L, project.totalDurationMs)
                            runCatching { stagePlayer?.seekTo(playheadMs) }
                        },
                        onSplitAtPlayhead = { splitActiveClipAtPlayhead() },
                        onUndo = { performUndo() },
                        onRedo = { performRedo() },
                        onZoomIn = { timelineZoom = (timelineZoom + 0.4f).coerceAtMost(4.0f) },
                        onZoomOut = { timelineZoom = (timelineZoom - 0.4f).coerceAtLeast(0.6f) },
                        onSelectClip = { id ->
                            selectedClipId = id
                            activeTool = MrTubiInlineTool.TRIM
                        },
                        onMoveClip = { clipId, delta ->
                            mutateProject("إعادة ترتيب المقاطع") { p ->
                                val idx = p.clips.indexOfFirst { it.id == clipId }
                                val nextIdx = (idx + delta).coerceIn(0, p.clips.lastIndex)
                                if (idx >= 0 && idx != nextIdx) {
                                    val list = p.clips.toMutableList()
                                    val moved = list.removeAt(idx)
                                    list.add(nextIdx, moved)
                                    p.copy(clips = list)
                                } else p
                            }
                        },
                        onOpenTransitionPicker = { clipId ->
                            selectedClipId = clipId
                            transitionPickerClipId = clipId
                        },
                        onAddVideoClip = {
                            onAutoSaveProject(project)
                            onRequestAddVideo(project)
                        },
                        onSelectText = { id ->
                            selectedTextId = id
                            activeTool = MrTubiInlineTool.TEXT
                        },
                        onSelectVisual = { id ->
                            selectedVisualId = id
                            activeTool = MrTubiInlineTool.STICKERS
                        },
                        onSelectAudio = { id ->
                            selectedAudioId = id
                            activeTool = MrTubiInlineTool.MUSIC
                        },
                        onAddMusicClick = {
                            onAutoSaveProject(project)
                            onRequestPickMusic(project)
                        },
                        onQuickAddTextClick = {
                            activeTool = MrTubiInlineTool.TEXT
                        },
                        onTrimClip = { clipId, trimStart, trimEnd ->
                            mutateProject("ضبط مدة المقطع") { p ->
                                p.copy(clips = p.clips.map { c ->
                                    if (c.id == clipId) c.copy(trimStartMs = trimStart, trimEndMs = trimEnd) else c
                                })
                            }
                        },
                        onUpdateTextTiming = { textId, startMs, endMs ->
                            mutateProject("ضبط مدة ظهور النص") { p ->
                                p.copy(textOverlays = p.textOverlays.map { t ->
                                    if (t.id == textId) t.copy(startMs = startMs, endMs = endMs) else t
                                })
                            }
                        },
                        onUpdateVisualTiming = { visualId, startMs, endMs ->
                            mutateProject("ضبط مدة ظهور الملصق") { p ->
                                p.copy(visualOverlays = p.visualOverlays.map { v ->
                                    if (v.id == visualId) v.copy(startMs = startMs, endMs = endMs) else v
                                })
                            }
                        },
                        onUpdateAudioTiming = { audioId, startAtTimelineMs, trimStartMs, trimEndMs ->
                            mutateProject("ضبط مدة الموسيقى") { p ->
                                p.copy(audioTracks = p.audioTracks.map { a ->
                                    if (a.id == audioId) a.copy(
                                        startAtTimelineMs = startAtTimelineMs,
                                        trimStartMs = trimStartMs,
                                        trimEndMs = trimEndMs
                                    ) else a
                                })
                            }
                        }
                    )
                }

                // =====================================================================
                // 6 & 7. PINNED BOTTOM DOCK:
                //    - ABOVE tools: Dynamic Inline Tool Inspector (expands upward when any tool is tapped!)
                //    - VERY BOTTOM (last element): Unified Tools Strip (with Grid View as the last item inside)
                // =====================================================================
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mrtubi_bottom_editor_dock"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MrTubiInlineToolInspector(
                        activeTool = activeTool,
                        project = project,
                        playheadMs = playheadMs,
                        selectedClip = project.clips.firstOrNull { it.id == selectedClipId } ?: project.clips.firstOrNull(),
                        selectedText = project.textOverlays.firstOrNull { it.id == selectedTextId } ?: project.textOverlays.lastOrNull(),
                        selectedVisual = project.visualOverlays.firstOrNull { it.id == selectedVisualId } ?: project.visualOverlays.lastOrNull(),
                        selectedAudio = project.audioTracks.firstOrNull { it.id == selectedAudioId } ?: project.audioTracks.lastOrNull(),
                        isDrawingMode = isDrawingMode,
                        brushColorHex = brushColorHex,
                        brushWidthDp = brushWidthDp,
                        isRecordingVoiceover = isRecordingVoiceover,
                        onCloseInspector = { activeTool = null },
                        onMutateProject = ::mutateProject,
                        onSplitAtPlayhead = { splitActiveClipAtPlayhead() },
                        onFreezeFrameAtPlayhead = { insertFreezeFrameAtPlayhead() },
                        onRequestAddVideo = {
                            onAutoSaveProject(project)
                            onRequestAddVideo(project)
                        },
                        onRequestPickMusicFromVideo = {
                            onAutoSaveProject(project)
                            onRequestPickMusic(project)
                        },
                        onRequestPickMusicFromDevice = {
                            deviceAudioPicker.launch(arrayOf("audio/*"))
                        },
                        onRequestAddPipVideo = {
                            onAutoSaveProject(project)
                            onRequestAddPipVideo(project)
                        },
                        onOpenCoverDesigner = { showCoverDesigner = true },
                        onExtractAudioMp3Now = {
                            exportAudioOnly = true
                            lastExportResult = null
                            showExportSheet = true
                        },
                        onToggleDrawingMode = { isDrawingMode = it },
                        onBrushColorChange = { brushColorHex = it },
                        onBrushWidthChange = { brushWidthDp = it },
                        onToggleVoiceoverRecording = {
                            if (isRecordingVoiceover) {
                                isRecordingVoiceover = false
                                val recorded = voiceRecorder.stopRecording()
                                if (recorded != null) {
                                    val (file, durMs) = recorded
                                    val track = TimelineAudioTrack(
                                        title = "تعليق صوتي (${MediaProcessingEngine.formatDurationMs(durMs)})",
                                        uriString = file.absolutePath,
                                        localFilePath = file.absolutePath,
                                        isVoiceover = true,
                                        startAtTimelineMs = playheadMs,
                                        trimStartMs = 0L,
                                        trimEndMs = durMs
                                    )
                                    mutateProject("إضافة تعليق صوتي") { p -> p.copy(audioTracks = p.audioTracks + track) }
                                    selectedAudioId = track.id
                                    statusBanner = "تمت إضافة التعليق الصوتي إلى المسار الصوتي"
                                } else {
                                    statusBanner = "لم يتم حفظ تسجيل صوتي"
                                }
                            } else {
                                val started = voiceRecorder.startRecording()
                                if (started != null) {
                                    isRecordingVoiceover = true
                                    statusBanner = "جاري تسجيل التعليق الصوتي… اضغط إيقاف للإنهاء"
                                } else {
                                    statusBanner = "تعذر بدء التسجيل الصوتي على هذا الجهاز"
                                }
                            }
                        },
                        onSelectTextId = { selectedTextId = it },
                        onSelectVisualId = { selectedVisualId = it },
                        onSelectAudioId = { selectedAudioId = it },
                        onStatusMessage = { statusBanner = it }
                    )

                    val currentAudio = project.audioTracks.firstOrNull { it.id == selectedAudioId } ?: project.audioTracks.lastOrNull()
                    MrTubiQuickToolsStrip(
                        project = project,
                        activeTool = activeTool,
                        onSelectTool = { toggleTool(it) },
                        onSplitNow = { splitActiveClipAtPlayhead() },
                        onUndoNow = { performUndo() },
                        onPickMusicFromDevice = {
                            deviceAudioPicker.launch(arrayOf("audio/*"))
                        },
                        onPickMusicFromVideo = {
                            onAutoSaveProject(project)
                            onRequestPickMusic(project)
                        },
                        onVolumePercentChange = { v ->
                            if (currentAudio != null) {
                                mutateProject("مستوى صوت الموسيقى") { p ->
                                    p.copy(audioTracks = p.audioTracks.map { if (it.id == currentAudio.id) it.copy(volume = v) else it })
                                }
                            } else {
                                mutateProject("مستوى صوت الفيديو") { p ->
                                    p.copy(originalVideoVolume = v, muteOriginalVideo = v <= 0.01f)
                                }
                            }
                        }
                    )
                }
            }
        }

    // Fullscreen Preview Modal
    if (showFullscreenPreview) {
        Dialog(
            onDismissRequest = { showFullscreenPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("mrtubi_fullscreen_preview_dialog")
            ) {
                if (stagePlayer != null && primaryClipSource.isNotBlank()) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).also { tv ->
                                runCatching { stagePlayer.setVideoTextureView(tv) }
                            }
                        },
                        update = { tv ->
                            runCatching { stagePlayer.setVideoTextureView(tv) }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                IconButton(
                    onClick = { showFullscreenPreview = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xAA0F172A)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق ملء الشاشة", tint = Color.White)
                    }
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { seekRelative(-10_000L) }) {
                        Icon(Icons.Default.Replay10, contentDescription = "رجوع 10 ثوانٍ", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Surface(
                        onClick = { isPlaying = !isPlaying },
                        shape = CircleShape,
                        color = MrTubiPalette.SkyPrimary,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "تشغيل",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    IconButton(onClick = { seekRelative(10_000L) }) {
                        Icon(Icons.Default.Forward10, contentDescription = "تقديم 10 ثوانٍ", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }

    // Cover / Thumbnail Designer Modal
    if (showCoverDesigner) {
        MontageCoverDesignerDialog(
            initialCover = project.coverDesign.copy(
                headlineText = project.coverDesign.headlineText.ifBlank { project.title }
            ),
            fallbackVideoPath = project.clips.firstOrNull()?.localFilePath
                ?.ifBlank { project.clips.firstOrNull()?.uriString.orEmpty() }
                .orEmpty(),
            onSaveCover = { savedCover ->
                mutateProject("تحديث صورة واجهة الفيديو") { p -> p.copy(coverDesign = savedCover) }
                showCoverDesigner = false
                statusBanner = "تم حفظ صورة واجهة الفيديو بنجاح"
            },
            onDismiss = { showCoverDesigner = false }
        )
    }

    // Inline Seam Transition Picker Modal (opens right when tapping the transition button in the middle of the video strip)
    val transitionClipIdx = transitionPickerClipId?.let { id -> project.clips.indexOfFirst { it.id == id } } ?: -1
    val transitionTargetClip = if (transitionClipIdx >= 0) project.clips[transitionClipIdx] else null
    if (transitionTargetClip != null) {
        Dialog(
            onDismissRequest = { transitionPickerClipId = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.2.dp, MrTubiPalette.BorderStrong),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("mrtubi_inline_transition_picker_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تحديد نوع الانتقال",
                                color = MrTubiPalette.InkPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "الانتقال بين المقطع ${transitionClipIdx + 1} والمقطع ${transitionClipIdx + 2}",
                                color = MrTubiPalette.InkMuted,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(
                            onClick = { transitionPickerClipId = null },
                            modifier = Modifier.testTag("mrtubi_transition_picker_close")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = MrTubiPalette.InkMuted)
                        }
                    }

                    ClipTransitionType.entries.chunked(2).forEach { rowTransitions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowTransitions.forEach { tr ->
                                val selected = transitionTargetClip.transitionToNext == tr
                                Surface(
                                    onClick = {
                                        mutateProject("تحديد نوع الانتقال") { p ->
                                            p.copy(clips = p.clips.map { clip ->
                                                if (clip.id == transitionTargetClip.id) clip.copy(transitionToNext = tr) else clip
                                            })
                                        }
                                        statusBanner = "تم تعيين الانتقال: ${tr.labelArabic}"
                                        transitionPickerClipId = null
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) MrTubiPalette.SkyPrimary else MrTubiPalette.SoftSky,
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (selected) MrTubiPalette.SkyDeep else MrTubiPalette.Border
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("mrtubi_seam_transition_${tr.key}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                        }
                                        Text(
                                            text = tr.labelArabic,
                                            color = if (selected) Color.White else MrTubiPalette.InkPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Studio Settings Modal (including Pin Shortcut to Home Screen!)
    if (showSettingsDialog) {
        MontageStudioSettingsDialog(
            settings = studioSettings,
            onUpdateSettings = onUpdateStudioSettings,
            onPinShortcutToHomeScreen = {
                val (_, message) = MontageBitmapAndExportEngine.pinMontageStudioShortcut(context)
                onPinShortcutFeedback(message)
                statusBanner = message
            },
            onDismiss = { showSettingsDialog = false }
        )
    }

    // Light MR Tubi PRO EXPORT SHEET (720p / 1080p / 4K, 24/30/60 FPS, Zero Watermark, MP4 or MP3)
    if (showExportSheet) {
        val estSizeMb = MontageProjectMath.estimateExportSizeMb(
            durationMs = project.totalDurationMs,
            quality = project.exportQuality,
            fps = project.exportFps,
            audioOnly = exportAudioOnly
        )
        AlertDialog(
            onDismissRequest = { if (!isExporting) showExportSheet = false },
            containerColor = Color.White,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (exportAudioOnly) "تصدير الصوت فقط (MP3)" else "تصدير الفيديو HD",
                        color = MrTubiPalette.InkPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MrTubiPalette.Emerald.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "بدون علامة مائية ✓",
                            color = MrTubiPalette.Emerald,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("montage_export_sheet_body")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportAudioOnly = false },
                            border = BorderStroke(1.3.dp, if (!exportAudioOnly) MrTubiPalette.SkyPrimary else MrTubiPalette.Border),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("montage_export_mode_video")
                        ) {
                            Text("فيديو MP4", color = if (!exportAudioOnly) MrTubiPalette.SkyDeep else MrTubiPalette.InkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { exportAudioOnly = true },
                            border = BorderStroke(1.3.dp, if (exportAudioOnly) MrTubiPalette.Emerald else MrTubiPalette.Border),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("montage_export_mode_audio")
                        ) {
                            Icon(Icons.Default.AudioFile, contentDescription = null, tint = if (exportAudioOnly) MrTubiPalette.Emerald else MrTubiPalette.InkMuted, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("صوت MP3", color = if (exportAudioOnly) MrTubiPalette.Emerald else MrTubiPalette.InkMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (!exportAudioOnly) {
                        Text("الجودة", color = MrTubiPalette.InkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StudioExportQuality.entries.forEach { q ->
                                val selected = project.exportQuality == q
                                OutlinedButton(
                                    onClick = { mutateProject("تغيير جودة التصدير") { p -> p.copy(exportQuality = q) } },
                                    border = BorderStroke(1.3.dp, if (selected) MrTubiPalette.SkyPrimary else MrTubiPalette.Border),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("montage_export_quality_${q.key}")
                                ) {
                                    Text(q.key.uppercase(), color = if (selected) MrTubiPalette.SkyDeep else MrTubiPalette.InkPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Text("معدل الإطارات (FPS)", color = MrTubiPalette.InkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(24, 30, 60).forEach { fps ->
                                val selected = project.exportFps == fps
                                OutlinedButton(
                                    onClick = { mutateProject("تغيير معدل الإطارات") { p -> p.copy(exportFps = fps) } },
                                    border = BorderStroke(1.3.dp, if (selected) MrTubiPalette.SkyPrimary else MrTubiPalette.Border),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("montage_export_fps_$fps")
                                ) {
                                    Text("$fps FPS", color = if (selected) MrTubiPalette.SkyDeep else MrTubiPalette.InkPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MrTubiPalette.SoftSky,
                        modifier = Modifier.fillMaxWidth().testTag("montage_export_estimated_size")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("الحجم المتوقع للملف", color = MrTubiPalette.InkSecondary, fontSize = 12.sp)
                            Text(
                                text = "${"%.1f".format(estSizeMb)} MB",
                                color = MrTubiPalette.SkyDeep,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("حفظ في التنزيلات ومعرض الجهاز", color = MrTubiPalette.InkPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Switch(
                            checked = exportSaveToGallery,
                            onCheckedChange = { exportSaveToGallery = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MrTubiPalette.SkyPrimary)
                        )
                    }

                    if (isExporting) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                progress = { (exportProgress / 100f).coerceIn(0f, 1f) },
                                color = MrTubiPalette.SkyPrimary,
                                trackColor = MrTubiPalette.Border,
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Text("جاري التصدير… $exportProgress%", color = MrTubiPalette.SkyDeep, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    lastExportResult?.let { res ->
                        if (res.success) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MrTubiPalette.Emerald.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, MrTubiPalette.Emerald),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MrTubiPalette.Emerald, modifier = Modifier.size(18.dp))
                                        Text("تم التصدير والحفظ بنجاح (${res.fileSizeFormatted})", color = MrTubiPalette.InkPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                MontageBitmapAndExportEngine.shareExportedFile(
                                                    context = context,
                                                    filePath = res.outputFilePath,
                                                    title = res.outputTitle,
                                                    isAudio = exportAudioOnly
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = MrTubiPalette.SkyPrimary),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("مشاركة مباشرة", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                showExportSheet = false
                                                onPlayExportedFile(res.outputFilePath, res.outputTitle, exportAudioOnly)
                                            },
                                            border = BorderStroke(1.dp, MrTubiPalette.SkyPrimary),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MrTubiPalette.SkyDeep, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("تشغيل", color = MrTubiPalette.SkyDeep, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else if (!res.errorMessage.isNullOrBlank()) {
                            Text(res.errorMessage, color = MrTubiPalette.Danger, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isExporting) return@Button
                        isExporting = true
                        exportProgress = 5
                        lastExportResult = null
                        scope.launch {
                            val result = MontageBitmapAndExportEngine.exportMontageProject(
                                context = context,
                                project = project,
                                audioOnly = exportAudioOnly,
                                saveToGallery = exportSaveToGallery,
                                onProgress = { p -> exportProgress = p }
                            )
                            isExporting = false
                            lastExportResult = result
                            if (result.success) {
                                val updated = project.copy(
                                    lastExportedPath = result.outputFilePath,
                                    updatedAtMs = System.currentTimeMillis()
                                )
                                project = updated
                                onAutoSaveProject(updated)
                                onExportCompleted(updated, result, exportAudioOnly)
                            }
                        }
                    },
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = MrTubiPalette.SkyPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("montage_confirm_export_button")
                ) {
                    Text(if (isExporting) "جاري التصدير…" else "ابدأ التصدير الآن", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!isExporting) showExportSheet = false }) {
                    Text("إغلاق", color = MrTubiPalette.InkMuted)
                }
            }
        )
    }
}

@Composable
private fun TopActionPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    highlighted: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) MrTubiPalette.SoftSky else Color.White,
        border = BorderStroke(1.dp, if (highlighted) MrTubiPalette.SkyPrimary.copy(alpha = 0.45f) else MrTubiPalette.Border),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) MrTubiPalette.SkyDeep else MrTubiPalette.InkSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = if (highlighted) MrTubiPalette.SkyDeep else MrTubiPalette.InkPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Draggable & Resizable Selection Bounding Box with Sky-Blue Frame and White Corner Handles.
 */
@Composable
private fun MrTubiSelectableBoundingFrame(
    selected: Boolean,
    onResizeDelta: (Float) -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .then(
                if (selected) Modifier
                    .border(1.5.dp, MrTubiPalette.SkyPrimary, RoundedCornerShape(6.dp))
                    .padding(6.dp)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
        if (selected) {
            val handleMod = Modifier
                .size(9.dp)
                .background(Color.White, RoundedCornerShape(2.dp))
                .border(1.2.dp, MrTubiPalette.SkyPrimary, RoundedCornerShape(2.dp))

            Box(modifier = handleMod.align(Alignment.TopStart).offset(x = (-10).dp, y = (-10).dp))
            Box(modifier = handleMod.align(Alignment.TopEnd).offset(x = 10.dp, y = (-10).dp))
            Box(modifier = handleMod.align(Alignment.BottomStart).offset(x = (-10).dp, y = 10.dp))

            // Interactive bottom-end resize handle
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 12.dp, y = 12.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(MrTubiPalette.SkyPrimary)
                    .border(1.5.dp, Color.White, CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = (dragAmount.x + dragAmount.y) / 220f
                            onResizeDelta(delta)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.OpenWith, contentDescription = "تغيير الحجم", tint = Color.White, modifier = Modifier.size(11.dp))
            }
        }
    }
}

/**
 * Inline "فيديوهاتي" Tab Content directly inside the Editor Screen (Drafts + Exported Edited Videos Grid).
 */
@Composable
private fun MrTubiMyVideosInlinePane(
    currentProject: MontageProject,
    savedProjects: List<MontageProject>,
    exportedVideos: List<MontageExportRecord>,
    onAddVideo: () -> Unit,
    onOpenProject: (MontageProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onPlayExported: (MontageExportRecord) -> Unit,
    onShareExported: (MontageExportRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val allDrafts = remember(currentProject, savedProjects) {
        buildList {
            add(currentProject)
            savedProjects.filterNot { it.id == currentProject.id }.forEach { add(it) }
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("mrtubi_my_videos_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onAddVideo,
            colors = ButtonDefaults.buttonColors(containerColor = MrTubiPalette.SkyPrimary),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 50.dp)
        ) {
            Icon(Icons.Default.VideoCall, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("إضافة فيديو جديد للمونتاج", fontWeight = FontWeight.ExtraBold)
        }

        Text("المسودات والمشاريع (${allDrafts.size})", color = MrTubiPalette.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        allDrafts.chunked(2).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { proj ->
                    Surface(
                        onClick = { onOpenProject(proj) },
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(
                            width = if (proj.id == currentProject.id) 1.5.dp else 1.dp,
                            color = if (proj.id == currentProject.id) MrTubiPalette.SkyPrimary else MrTubiPalette.Border
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF0F172A)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (proj.primaryUriString.isNotBlank() || proj.primaryThumbnailPath.isNotBlank()) {
                                    RealMediaThumbnail(
                                        uriString = proj.primaryUriString,
                                        localFilePath = proj.clips.firstOrNull()?.localFilePath?.takeIf { it.isNotBlank() },
                                        thumbnailLocalPath = proj.primaryThumbnailPath.takeIf { it.isNotBlank() },
                                        youtubeVideoId = proj.primaryYoutubeId,
                                        mediaType = "VIDEO",
                                        contentDescription = proj.title,
                                        targetWidthDp = 160,
                                        targetHeightDp = 90,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Default.Movie, contentDescription = null, tint = MrTubiPalette.SkyLight, modifier = Modifier.size(28.dp))
                                }
                            }
                            Text(proj.title, color = MrTubiPalette.InkPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${proj.clips.size} مقطع", color = MrTubiPalette.InkMuted, fontSize = 10.sp)
                                if (proj.id != currentProject.id) {
                                    IconButton(onClick = { onDeleteProject(proj.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف المسودة", tint = MrTubiPalette.InkMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        Text("الفيديوهات المصدّرة (${exportedVideos.size})", color = MrTubiPalette.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        if (exportedVideos.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, MrTubiPalette.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "ستظهر جميع فيديوهاتك المصدّرة هنا بشكل شبكة فور تصديرها.",
                    color = MrTubiPalette.InkMuted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(18.dp)
                )
            }
        } else {
            exportedVideos.chunked(2).forEach { rowItems ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { rec ->
                        Surface(
                            onClick = { onPlayExported(rec) },
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MrTubiPalette.Border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF0F172A)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    RealMediaThumbnail(
                                        uriString = rec.outputPath,
                                        localFilePath = rec.outputPath,
                                        thumbnailLocalPath = rec.coverPath.takeIf { it.isNotBlank() },
                                        youtubeVideoId = "",
                                        mediaType = if (rec.isAudioOnly) "AUDIO" else "VIDEO",
                                        contentDescription = rec.title,
                                        targetWidthDp = 180,
                                        targetHeightDp = 110,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xAA0F172A)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "تشغيل", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Text(rec.title, color = MrTubiPalette.InkPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(rec.qualityLabel, color = MrTubiPalette.SkyDeep, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { onShareExported(rec) }) {
                                        Icon(Icons.Default.Share, contentDescription = "مشاركة", tint = MrTubiPalette.SkyPrimary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private fun resolveDocumentDisplayName(context: android.content.Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
        }.orEmpty()
    }.getOrDefault("")
}
