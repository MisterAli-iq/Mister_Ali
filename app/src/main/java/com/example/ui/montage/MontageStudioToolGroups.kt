package com.example.ui.montage

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoCameraBack
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.addons.MediaProcessingEngine
import com.example.montage.CanvasBackgroundStyle
import com.example.montage.ClipTransitionType
import com.example.montage.MontageArabicFont
import com.example.montage.MontageBitmapAndExportEngine
import com.example.montage.MontageClipAnimation
import com.example.montage.MontageProject
import com.example.montage.OverlayKeyframe
import com.example.montage.OverlayMaskShape
import com.example.montage.StudioAspectRatio
import com.example.montage.StudioSoundEffect
import com.example.montage.StudioTemplatePreset
import com.example.montage.TextAlignmentMode
import com.example.montage.TextAnimationType
import com.example.montage.TimelineAudioTrack
import com.example.montage.TimelineTextOverlay
import com.example.montage.TimelineVideoClip
import com.example.montage.TimelineVisualOverlay
import com.example.montage.VideoEffectType

private val MR_TUBI_FILTERS = listOf(
    "original" to "أصلي",
    "cinematic" to "سينمائي",
    "warm_gold" to "ذهبي دافئ",
    "cool_teal" to "سماوي بارد",
    "vintage" to "كلاسيكي",
    "vivid_pop" to "ألوان حية",
    "bw" to "أبيض وأسود"
)

private val MR_TUBI_STICKERS = listOf("✨", "🔥", "❤️", "⭐", "🎬", "🕌", "🌙", "💎", "🎵", "🎯", "👏", "💯")
private val MR_TUBI_ANIMATED_ELEMENTS = listOf(
    "⚡" to "وميض متحرك",
    "➡️" to "سهم توجيه",
    "⬇️" to "سهم للأسفل",
    "⭕" to "دائرة تركيز",
    "★" to "نجمة متألقة",
    "💬" to "فقاعة حديث"
)

private enum class UnifiedToolCategory(val key: String, val labelArabic: String) {
    ALL("all", "الكل"),
    BASIC("basic", "التحرير الأساسي"),
    TEXT_AUDIO("text_audio", "النصوص والصوت"),
    MUSIC("music", "الموسيقى"),
    EFFECTS("effects", "المؤثرات والمظهر")
}

private data class UnifiedStripToolItem(
    val tool: MrTubiInlineTool?,
    val icon: ImageVector,
    val arabicTitle: String,
    val englishTitle: String,
    val categories: Set<UnifiedToolCategory>,
    val customTestTag: String? = null,
    val badgeText: String? = null,
    val isUndoAction: Boolean = false,
    val isGridToggleAction: Boolean = false
)

/**
 * 1. Unified All-in-One Extra Tools Strip ("أدوات إضافية • 8+" inside the editor):
 * - Merges ALL Basic Editing, Text & Audio, Music, and Effects & Appearance tools into one clean strip
 * - Includes an in-strip "عرض الشبكة" (Grid View) toggle button + category filter tabs
 * - Includes quick "إضافة موسيقى من ملفاتي / من فيديو" & live Volume slider right inside the strip
 */
@Composable
fun MrTubiQuickToolsStrip(
    project: MontageProject,
    activeTool: MrTubiInlineTool?,
    onSelectTool: (MrTubiInlineTool) -> Unit,
    onSplitNow: () -> Unit,
    onUndoNow: () -> Unit = {},
    onPickMusicFromDevice: () -> Unit = {},
    onPickMusicFromVideo: () -> Unit = {},
    onVolumePercentChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isGridView by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(UnifiedToolCategory.ALL) }

    val activeAspectShort = when (project.transform.aspectRatio) {
        StudioAspectRatio.RATIO_9_16 -> "9:16"
        StudioAspectRatio.RATIO_16_9 -> "16:9"
        StudioAspectRatio.RATIO_1_1 -> "1:1"
        StudioAspectRatio.RATIO_4_5 -> "4:5"
        StudioAspectRatio.ORIGINAL -> "أصلي"
    }

    val allMergedTools = remember(activeAspectShort, project.transform.stabilizeEnabled) {
        listOf(
            // Core 8 Primary Tools First
            UnifiedStripToolItem(MrTubiInlineTool.TRIM, Icons.Default.Tune, "قص", "Trim", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.BASIC), "mrtubi_quick_trim"),
            UnifiedStripToolItem(MrTubiInlineTool.SPLIT, Icons.Default.ContentCut, "تقسيم", "Split", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.BASIC), "montage_split_button"),
            UnifiedStripToolItem(MrTubiInlineTool.TEXT, Icons.Default.TextFields, "النص", "Text", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.TEXT_AUDIO), "mrtubi_quick_text"),
            UnifiedStripToolItem(MrTubiInlineTool.MUSIC, Icons.Default.MusicNote, "الموسيقى", "Music", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.MUSIC, UnifiedToolCategory.TEXT_AUDIO), "mrtubi_quick_music"),
            UnifiedStripToolItem(MrTubiInlineTool.EFFECTS, Icons.Default.AutoFixHigh, "المؤثرات", "Effects", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.EFFECTS), "mrtubi_quick_effects"),
            UnifiedStripToolItem(MrTubiInlineTool.TRANSITIONS, Icons.Default.CompareArrows, "الانتقالات", "Transitions", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.EFFECTS), "mrtubi_quick_transitions"),
            UnifiedStripToolItem(MrTubiInlineTool.FILTERS, Icons.Default.FilterVintage, "الفلاتر", "Filters", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.EFFECTS), "mrtubi_quick_filters"),
            UnifiedStripToolItem(MrTubiInlineTool.MORE, Icons.Default.MoreHoriz, "المزيد", "More Tools", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.EFFECTS), "mrtubi_quick_more"),

            // Merged Basic Editing Tools
            UnifiedStripToolItem(MrTubiInlineTool.DIMENSIONS, Icons.Default.AspectRatio, "الأبعاد", "Dimensions", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.BASIC), "mrtubi_basic_dimensions", badgeText = activeAspectShort),
            UnifiedStripToolItem(MrTubiInlineTool.SPEED, Icons.Default.Speed, "السرعة", "Speed", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.BASIC), "mrtubi_basic_speed", badgeText = "0.5x–2x"),
            UnifiedStripToolItem(MrTubiInlineTool.ANIMATION, Icons.Default.Animation, "الحركة", "Animation", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.BASIC), "mrtubi_basic_animation"),
            UnifiedStripToolItem(MrTubiInlineTool.ZOOM, Icons.Default.ZoomIn, "التكبير", "Zoom", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.BASIC), "mrtubi_basic_zoom"),
            UnifiedStripToolItem(MrTubiInlineTool.STABILIZE, Icons.Default.VideoCameraBack, "التثبيت", "Stabilize", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.BASIC), "mrtubi_basic_stabilize", badgeText = if (project.transform.stabilizeEnabled) "✓" else null),
            UnifiedStripToolItem(null, Icons.AutoMirrored.Filled.Undo, "تراجع", "Undo", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.BASIC), "mrtubi_basic_undo", isUndoAction = true),

            // Merged Text, Subtitles, Stickers & Audio Tools
            UnifiedStripToolItem(MrTubiInlineTool.SUBTITLES, Icons.Default.ClosedCaption, "الترجمة", "Subtitles", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.TEXT_AUDIO), "mrtubi_card_subtitles"),
            UnifiedStripToolItem(MrTubiInlineTool.STICKERS, Icons.Default.EmojiEmotions, "الملصقات", "Stickers", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.TEXT_AUDIO), "mrtubi_card_stickers"),
            UnifiedStripToolItem(MrTubiInlineTool.VOLUME, Icons.Default.VolumeUp, "الصوت", "Volume", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.TEXT_AUDIO, UnifiedToolCategory.MUSIC), "mrtubi_card_volume"),

            // Merged Appearance & Color Tools
            UnifiedStripToolItem(MrTubiInlineTool.ADJUST, Icons.Default.Palette, "تعديل الألوان", "Adjust", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.EFFECTS), "mrtubi_appearance_adjust"),
            UnifiedStripToolItem(MrTubiInlineTool.BACKGROUND, Icons.Default.Wallpaper, "الخلفية", "Background", setOf(UnifiedToolCategory.ALL, UnifiedToolCategory.EFFECTS), "mrtubi_appearance_background")
        )
    }

    val gridToggleToolItem = remember(isGridView) {
        UnifiedStripToolItem(
            tool = null,
            icon = if (isGridView) Icons.Default.ViewCarousel else Icons.Default.GridView,
            arabicTitle = if (isGridView) "عرض شريط" else "عرض الشبكة",
            englishTitle = if (isGridView) "Strip" else "Grid",
            categories = UnifiedToolCategory.entries.toSet(),
            customTestTag = "mrtubi_strip_grid_toggle_button",
            isGridToggleAction = true
        )
    }

    val visibleTools = remember(allMergedTools, selectedCategory, gridToggleToolItem) {
        val base = if (selectedCategory == UnifiedToolCategory.ALL) allMergedTools
        else allMergedTools.filter { selectedCategory in it.categories }
        // Place "عرض الشبكة" (Grid View) directly INSIDE the tools list as the VERY LAST item!
        base + gridToggleToolItem
    }

    Surface(
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 12.dp, bottomEnd = 12.dp),
        color = MrTubiPalette.SoftSky.copy(alpha = 0.96f),
        border = BorderStroke(1.2.dp, MrTubiPalette.SkyPrimary.copy(alpha = 0.35f)),
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("mrtubi_quick_tools_strip")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Compact Category Filter Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                UnifiedToolCategory.entries.forEach { cat ->
                    val sel = selectedCategory == cat
                    Surface(
                        onClick = { selectedCategory = cat },
                        shape = RoundedCornerShape(999.dp),
                        color = if (sel) MrTubiPalette.SkyPrimary else Color.White,
                        border = BorderStroke(1.dp, if (sel) MrTubiPalette.SkyDeep else MrTubiPalette.Border),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mrtubi_strip_cat_${cat.key}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.labelArabic,
                                color = if (sel) Color.White else MrTubiPalette.InkPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Tools Display: Either Compact Horizontal Strip OR 4-Column Grid View (with Grid Toggle as VERY LAST item!)
            if (isGridView) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (activeTool != null) 92.dp else 196.dp)
                        .verticalScroll(rememberScrollState())
                        .testTag("mrtubi_strip_grid_container"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    visibleTools.chunked(4).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { item ->
                                UnifiedStripToolTile(
                                    item = item,
                                    selected = (item.isGridToggleAction && isGridView) ||
                                        (item.tool != null && activeTool == item.tool) ||
                                        (item.tool == MrTubiInlineTool.STABILIZE && project.transform.stabilizeEnabled),
                                    onClick = {
                                        when {
                                            item.isGridToggleAction -> isGridView = !isGridView
                                            item.isUndoAction -> onUndoNow()
                                            item.tool != null -> {
                                                if (item.tool == MrTubiInlineTool.SPLIT) onSplitNow()
                                                onSelectTool(item.tool)
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(4 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("mrtubi_strip_horizontal_container"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visibleTools.forEach { item ->
                        UnifiedStripToolTile(
                            item = item,
                            selected = (item.isGridToggleAction && isGridView) ||
                                (item.tool != null && activeTool == item.tool) ||
                                (item.tool == MrTubiInlineTool.STABILIZE && project.transform.stabilizeEnabled),
                            onClick = {
                                when {
                                    item.isGridToggleAction -> isGridView = !isGridView
                                    item.isUndoAction -> onUndoNow()
                                    item.tool != null -> {
                                        if (item.tool == MrTubiInlineTool.SPLIT) onSplitNow()
                                        onSelectTool(item.tool)
                                    }
                                }
                            },
                            modifier = Modifier.width(68.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedStripToolTile(
    item: UnifiedStripToolItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tag = item.customTestTag ?: "mrtubi_strip_tool_${item.tool?.key ?: "action"}"
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color.White.copy(alpha = 0.75f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 5.dp)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                shape = CircleShape,
                color = if (selected) MrTubiPalette.SkyPrimary else Color.White,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) MrTubiPalette.SkyDeep else MrTubiPalette.Border
                ),
                shadowElevation = if (selected) 3.dp else 1.dp,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.arabicTitle,
                        tint = if (selected) Color.White else MrTubiPalette.SkyPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (!item.badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MrTubiPalette.SkyDeep
                ) {
                    Text(
                        text = item.badgeText,
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
        Text(
            text = item.arabicTitle,
            color = if (selected) MrTubiPalette.SkyDeep else MrTubiPalette.InkPrimary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = item.englishTitle,
            color = MrTubiPalette.InkMuted,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * 2. Active Inline Tool Inspector Card:
 * Renders the full live interactive controls right inside the video editor whenever a tool is tapped.
 */
@Composable
fun MrTubiInlineToolInspector(
    activeTool: MrTubiInlineTool?,
    project: MontageProject,
    playheadMs: Long,
    selectedClip: TimelineVideoClip?,
    selectedText: TimelineTextOverlay?,
    selectedVisual: TimelineVisualOverlay?,
    selectedAudio: TimelineAudioTrack?,
    isDrawingMode: Boolean,
    brushColorHex: Long,
    brushWidthDp: Float,
    isRecordingVoiceover: Boolean,
    onCloseInspector: () -> Unit,
    onMutateProject: (String, (MontageProject) -> MontageProject) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onFreezeFrameAtPlayhead: () -> Unit,
    onRequestAddVideo: () -> Unit,
    onRequestPickMusicFromVideo: () -> Unit,
    onRequestPickMusicFromDevice: () -> Unit,
    onRequestAddPipVideo: () -> Unit,
    onOpenCoverDesigner: () -> Unit,
    onExtractAudioMp3Now: () -> Unit,
    onToggleDrawingMode: (Boolean) -> Unit,
    onBrushColorChange: (Long) -> Unit,
    onBrushWidthChange: (Float) -> Unit,
    onToggleVoiceoverRecording: () -> Unit,
    onSelectTextId: (String?) -> Unit,
    onSelectVisualId: (String?) -> Unit,
    onSelectAudioId: (String?) -> Unit,
    onStatusMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var newTextDraft by remember { mutableStateOf("") }
    var newSubtitleDraft by remember { mutableStateOf("") }

    val pipImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val pip = TimelineVisualOverlay(
                label = "صورة مضافة",
                kind = "PIP_IMAGE",
                mediaUriString = uri.toString(),
                startMs = playheadMs,
                endMs = (playheadMs + 6_000L).coerceAtMost(project.totalDurationMs.coerceAtLeast(playheadMs + 2_000L)),
                xFraction = 0.5f,
                yFraction = 0.42f,
                scale = 1.0f
            )
            onMutateProject("إضافة صورة فوق الفيديو") { p -> p.copy(visualOverlays = p.visualOverlays + pip) }
            onSelectVisualId(pip.id)
            onStatusMessage("تمت إضافة الصورة فوق الفيديو — اسحبها على المعاينة")
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleVoiceoverRecording()
        else onStatusMessage("يرجى منح إذن الميكروفون لتسجيل التعليق الصوتي")
    }

    AnimatedVisibility(
        visible = activeTool != null,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        if (activeTool != null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.3.dp, MrTubiPalette.SkyPrimary.copy(alpha = 0.45f)),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .testTag("mrtubi_inline_inspector_${activeTool.key}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Inspector Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(MrTubiPalette.SkyPrimary)
                            )
                            Text(
                                text = "${activeTool.arabicTitle} (${activeTool.englishTitle})",
                                color = MrTubiPalette.InkPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        IconButton(
                            onClick = onCloseInspector,
                            modifier = Modifier.testTag("mrtubi_close_inspector_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق لوحة الأداة",
                                tint = MrTubiPalette.InkMuted
                            )
                        }
                    }

                    HorizontalDivider(color = MrTubiPalette.Border)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 155.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                    when (activeTool) {
                        MrTubiInlineTool.TRIM, MrTubiInlineTool.SPLIT -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onSplitAtPlayhead,
                                    colors = ButtonDefaults.buttonColors(containerColor = MrTubiPalette.SkyPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تقسيم عند المؤشر", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onRequestAddVideo,
                                    border = BorderStroke(1.dp, MrTubiPalette.SkyPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = MrTubiPalette.SkyPrimary, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إضافة مقطع", color = MrTubiPalette.SkyDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (selectedClip != null) {
                                val maxDur = selectedClip.sourceDurationMs.coerceAtLeast(2_000L).toFloat()
                                Text(
                                    text = "قص بداية ونهاية المقطع: ${MediaProcessingEngine.formatDurationMs(selectedClip.trimStartMs)} — ${MediaProcessingEngine.formatDurationMs(selectedClip.trimEndMs)}",
                                    color = MrTubiPalette.SkyDeep,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                RangeSlider(
                                    value = selectedClip.trimStartMs.toFloat().coerceIn(0f, maxDur - 500f)..
                                        selectedClip.trimEndMs.toFloat().coerceIn(500f, maxDur),
                                    onValueChange = { range ->
                                        val s = range.start.toLong().coerceAtLeast(0L)
                                        val e = range.endInclusive.toLong().coerceAtLeast(s + 500L)
                                        onMutateProject("قص المقطع") { p ->
                                            p.copy(clips = p.clips.map { if (it.id == selectedClip.id) it.copy(trimStartMs = s, trimEndMs = e) else it })
                                        }
                                    },
                                    valueRange = 0f..maxDur,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MrTubiPalette.SkyPrimary,
                                        activeTrackColor = MrTubiPalette.SkyPrimary,
                                        inactiveTrackColor = MrTubiPalette.Border
                                    )
                                )
                            }
                        }

                        MrTubiInlineTool.DIMENSIONS -> {
                            Text("اختر أبعاد الفيديو للمنصات", color = MrTubiPalette.InkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StudioAspectRatio.entries.forEach { ratio ->
                                    MrTubiChip(
                                        label = ratio.labelArabic,
                                        selected = project.transform.aspectRatio == ratio,
                                        testTag = "mrtubi_aspect_${ratio.key}"
                                    ) {
                                        onMutateProject("تغيير الأبعاد") { p ->
                                            p.copy(
                                                transform = p.transform.copy(aspectRatio = ratio),
                                                showShortsSafeGuides = if (ratio == StudioAspectRatio.RATIO_9_16) true else p.showShortsSafeGuides
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MrTubiChip("تدوير 90°", project.transform.rotationDegrees != 0) {
                                    onMutateProject("تدوير الفيديو") { p ->
                                        p.copy(transform = p.transform.copy(rotationDegrees = (p.transform.rotationDegrees + 90) % 360))
                                    }
                                }
                                MrTubiChip("قلب أفقي", project.transform.flipHorizontal) {
                                    onMutateProject("قلب أفقي") { p ->
                                        p.copy(transform = p.transform.copy(flipHorizontal = !p.transform.flipHorizontal))
                                    }
                                }
                                MrTubiChip("قلب عمودي", project.transform.flipVertical) {
                                    onMutateProject("قلب عمودي") { p ->
                                        p.copy(transform = p.transform.copy(flipVertical = !p.transform.flipVertical))
                                    }
                                }
                            }
                        }

                        MrTubiInlineTool.SPEED -> {
                            if (selectedClip != null) {
                                MrTubiSliderRow(
                                    label = "سرعة المقطع (0.5x — 2x+)",
                                    valueText = "${"%.2f".format(selectedClip.speed)}x",
                                    value = selectedClip.speed,
                                    range = 0.5f..2.5f,
                                    onChange = { spd ->
                                        onMutateProject("تعديل السرعة") { p ->
                                            p.copy(clips = p.clips.map { if (it.id == selectedClip.id) it.copy(speed = spd) else it })
                                        }
                                    }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(0.5f to "0.5x بطيء", 1.0f to "1x عادي", 1.5f to "1.5x سريع", 2.0f to "2x مضاعف").forEach { (spd, lbl) ->
                                        MrTubiChip(lbl, kotlin.math.abs(selectedClip.speed - spd) < 0.08f) {
                                            onMutateProject("تعديل سرعة الفيديو") { p ->
                                                p.copy(clips = p.clips.map { if (it.id == selectedClip.id) it.copy(speed = spd) else it })
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        MrTubiInlineTool.ANIMATION -> {
                            Text("حركة دخول وخروج للمقطع", color = MrTubiPalette.InkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MontageClipAnimation.entries.forEach { anim ->
                                    MrTubiChip(
                                        label = anim.labelArabic,
                                        selected = project.transform.clipAnimation == anim
                                    ) {
                                        onMutateProject("تطبيق حركة المقطع") { p ->
                                            p.copy(transform = p.transform.copy(clipAnimation = anim))
                                        }
                                        onStatusMessage("تم تفعيل حركة: ${anim.labelArabic}")
                                    }
                                }
                            }
                            if (selectedText != null) {
                                Text("حركة النص المحدد", color = MrTubiPalette.InkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextAnimationType.entries.forEach { anim ->
                                        MrTubiChip(anim.labelArabic, selectedText.enterAnimation == anim) {
                                            onMutateProject("حركة النص") { p ->
                                                p.copy(textOverlays = p.textOverlays.map {
                                                    if (it.id == selectedText.id) it.copy(enterAnimation = anim) else it
                                                })
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        MrTubiInlineTool.ZOOM -> {
                            MrTubiSliderRow(
                                label = "مستوى التكبير والتصغير (Zoom In / Out)",
                                valueText = "${(project.transform.cropZoom * 100).toInt()}%",
                                value = project.transform.cropZoom,
                                range = 1.0f..2.6f,
                                onChange = { z ->
                                    onMutateProject("تعديل التكبير") { p -> p.copy(transform = p.transform.copy(cropZoom = z)) }
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MrTubiChip("Zoom Out (100%)", project.transform.cropZoom <= 1.05f) {
                                    onMutateProject("تصغير") { p -> p.copy(transform = p.transform.copy(cropZoom = 1.0f)) }
                                }
                                MrTubiChip("Zoom In (135%)", project.transform.cropZoom in 1.25f..1.5f) {
                                    onMutateProject("تكبير") { p -> p.copy(transform = p.transform.copy(cropZoom = 1.35f)) }
                                }
                                MrTubiChip("تقريب قوي (180%)", project.transform.cropZoom >= 1.7f) {
                                    onMutateProject("تقريب قوي") { p -> p.copy(transform = p.transform.copy(cropZoom = 1.8f)) }
                                }
                            }
                        }

                        MrTubiInlineTool.STABILIZE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("تثبيت اهتزاز الكاميرا تلقائياً", color = MrTubiPalette.InkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("تقليل الاهتزازات للحصول على لقطات أكثر سلاسة وثباتاً", color = MrTubiPalette.InkMuted, fontSize = 11.sp)
                                }
                                MrTubiChip(
                                    label = if (project.transform.stabilizeEnabled) "مفعّل ✓" else "تفعيل التثبيت",
                                    selected = project.transform.stabilizeEnabled,
                                    testTag = "mrtubi_toggle_stabilize_button"
                                ) {
                                    val next = !project.transform.stabilizeEnabled
                                    onMutateProject("تبديل التثبيت التلقائي") { p ->
                                        p.copy(transform = p.transform.copy(stabilizeEnabled = next))
                                    }
                                    onStatusMessage(if (next) "تم تفعيل التثبيت التلقائي للفيديو" else "تم إيقاف التثبيت التلقائي")
                                }
                            }
                        }

                        MrTubiInlineTool.TEXT -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newTextDraft,
                                    onValueChange = { newTextDraft = it },
                                    placeholder = { Text("اكتب عنواناً أو نصاً يظهر على الفيديو…", fontSize = 12.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MrTubiPalette.SkyPrimary,
                                        unfocusedBorderColor = MrTubiPalette.BorderStrong,
                                        focusedTextColor = MrTubiPalette.InkPrimary,
                                        unfocusedTextColor = MrTubiPalette.InkPrimary
                                    ),
                                    modifier = Modifier.weight(1f).testTag("montage_add_text_input")
                                )
                                Button(
                                    onClick = {
                                        val txt = newTextDraft.trim().ifBlank { "رحلة لا تُنسى" }
                                        val item = TimelineTextOverlay(
                                            text = txt,
                                            startMs = playheadMs,
                                            endMs = (playheadMs + 5_000L).coerceAtMost(project.totalDurationMs.coerceAtLeast(playheadMs + 1_500L)),
                                            xFraction = 0.5f,
                                            yFraction = 0.48f,
                                            fontSizeSp = 26f
                                        )
                                        onMutateProject("إضافة نص") { p -> p.copy(textOverlays = p.textOverlays + item) }
                                        onSelectTextId(item.id)
                                        newTextDraft = ""
                                        onStatusMessage("تمت إضافة النص — اسحبه أو غيّر حجمه على المعاينة")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MrTubiPalette.SkyPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 52.dp).testTag("montage_add_text_button")
                                ) {
                                    Text("إضافة", fontWeight = FontWeight.Bold)
                                }
                            }

                            if (selectedText != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MrTubiPalette.SoftSky,
                                    border = BorderStroke(1.dp, MrTubiPalette.Border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "مدة الظهور: ${MediaProcessingEngine.formatDurationMs(selectedText.startMs)} ← ${MediaProcessingEngine.formatDurationMs(selectedText.endMs)}",
                                            color = MrTubiPalette.SkyDeep,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "اسحب طرفي الشريط بالتايملاين",
                                            color = MrTubiPalette.InkMuted,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                MontageFontPickerSection(
                                    selectedBuiltInFont = selectedText.font,
                                    selectedCustomFontPath = selectedText.customFontPath,
                                    onSelectBuiltInFont = { font ->
                                        onMutateProject("تغيير الخط") { p ->
                                            p.copy(textOverlays = p.textOverlays.map {
                                                if (it.id == selectedText.id) it.copy(
                                                    font = font,
                                                    customFontPath = "",
                                                    customFontName = ""
                                                ) else it
                                            })
                                        }
                                    },
                                    onSelectCustomFont = { path, name ->
                                        onMutateProject("تغيير الخط") { p ->
                                            p.copy(textOverlays = p.textOverlays.map {
                                                if (it.id == selectedText.id) it.copy(
                                                    customFontPath = path,
                                                    customFontName = name
                                                ) else it
                                            })
                                        }
                                    },
                                    onStatusMessage = onStatusMessage
                                )
                                Text("الألوان والتدرجات وحركة الدخول", color = MrTubiPalette.InkSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                MrTubiColorSwatchRow(selectedText.textColorHex) { hex ->
                                    onMutateProject("لون النص") { p ->
                                        p.copy(textOverlays = p.textOverlays.map {
                                            if (it.id == selectedText.id) it.copy(textColorHex = hex) else it
                                        })
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MrTubiChip("تدرج لوني", selectedText.isGradientText) {
                                        onMutateProject("تدرج النص") { p ->
                                            p.copy(textOverlays = p.textOverlays.map {
                                                if (it.id == selectedText.id) it.copy(isGradientText = !it.isGradientText) else it
                                            })
                                        }
                                    }
                                    MrTubiChip("خلفية للنص", selectedText.hasBackgroundBox) {
                                        onMutateProject("خلفية النص") { p ->
                                            p.copy(textOverlays = p.textOverlays.map {
                                                if (it.id == selectedText.id) it.copy(hasBackgroundBox = !it.hasBackgroundBox) else it
                                            })
                                        }
                                    }
                                    TextAnimationType.entries.take(4).forEach { anim ->
                                        MrTubiChip(anim.labelArabic, selectedText.enterAnimation == anim) {
                                            onMutateProject("حركة النص") { p ->
                                                p.copy(textOverlays = p.textOverlays.map {
                                                    if (it.id == selectedText.id) it.copy(enterAnimation = anim) else it
                                                })
                                            }
                                        }
                                    }
                                    TextAlignmentMode.entries.forEach { align ->
                                        MrTubiChip(align.labelArabic, selectedText.alignment == align) {
                                            onMutateProject("محاذاة النص") { p ->
                                                p.copy(textOverlays = p.textOverlays.map {
                                                    if (it.id == selectedText.id) it.copy(alignment = align) else it
                                                })
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        MrTubiInlineTool.SUBTITLES -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newSubtitleDraft,
                                    onValueChange = { newSubtitleDraft = it },
                                    placeholder = { Text("أضف سطر ترجمة عند الموضع الحالي…", fontSize = 12.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MrTubiPalette.SkyPrimary,
                                        unfocusedBorderColor = MrTubiPalette.BorderStrong,
                                        focusedTextColor = MrTubiPalette.InkPrimary,
                                        unfocusedTextColor = MrTubiPalette.InkPrimary
                                    ),
                                    modifier = Modifier.weight(1f).testTag("mrtubi_subtitle_input")
                                )
                                Button(
                                    onClick = {
                                        val txt = newSubtitleDraft.trim().ifBlank { "ترجمة تلقائية للمشهد" }
                                        val cap = TimelineTextOverlay(
                                            text = txt,
                                            startMs = playheadMs,
                                            endMs = (playheadMs + 3_500L).coerceAtMost(project.totalDurationMs.coerceAtLeast(playheadMs + 1_200L)),
                                            xFraction = 0.5f,
                                            yFraction = 0.85f,
                                            fontSizeSp = 17f,
                                            hasBackgroundBox = true,
                                            backgroundColorHex = 0xCC0F172A,
                                            isCaption = true
                                        )
                                        onMutateProject("إضافة ترجمة") { p -> p.copy(textOverlays = p.textOverlays + cap) }
                                        onSelectTextId(cap.id)
                                        newSubtitleDraft = ""
                                        onStatusMessage("تمت إضافة الترجمة أسفل الفيديو")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MrTubiPalette.SkyPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 52.dp)
                                ) {
                                    Text("إضافة", fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MrTubiChip("مزامنة تلقائية للترجمة", false) {
                                    val span = (project.totalDurationMs / 3L).coerceAtLeast(2_000L)
                                    val autoCaps = listOf(
                                        TimelineTextOverlay(
                                            text = project.title.ifBlank { "مقدمة المشهد" },
                                            startMs = 0L,
                                            endMs = span.coerceAtMost(project.totalDurationMs),
                                            xFraction = 0.5f,
                                            yFraction = 0.86f,
                                            fontSizeSp = 17f,
                                            hasBackgroundBox = true,
                                            isCaption = true
                                        ),
                                        TimelineTextOverlay(
                                            text = "تفاصيل اللحظة المميزة",
                                            startMs = span.coerceAtMost(project.totalDurationMs),
                                            endMs = (span * 2).coerceAtMost(project.totalDurationMs),
                                            xFraction = 0.5f,
                                            yFraction = 0.86f,
                                            fontSizeSp = 17f,
                                            hasBackgroundBox = true,
                                            isCaption = true
                                        )
                                    )
                                    onMutateProject("مزامنة تلقائية للترجمة") { p -> p.copy(textOverlays = p.textOverlays + autoCaps) }
                                    onSelectTextId(autoCaps.first().id)
                                    onStatusMessage("تم إنشاء وتزامن سطور الترجمة تلقائياً")
                                }
                                MrTubiChip("تنسيق النص", selectedText?.isCaption == true) {
                                    selectedText?.let { cur ->
                                        onMutateProject("تنسيق الترجمة") { p ->
                                            p.copy(textOverlays = p.textOverlays.map {
                                                if (it.id == cur.id) it.copy(
                                                    hasBackgroundBox = !it.hasBackgroundBox,
                                                    textColorHex = if (it.textColorHex == 0xFFFFFFFF) 0xFFFACC15 else 0xFFFFFFFF
                                                ) else it
                                            })
                                        }
                                    }
                                }
                            }
                            if (selectedText != null) {
                                MontageFontPickerSection(
                                    selectedBuiltInFont = selectedText.font,
                                    selectedCustomFontPath = selectedText.customFontPath,
                                    onSelectBuiltInFont = { font ->
                                        onMutateProject("تغيير خط الترجمة") { p ->
                                            p.copy(textOverlays = p.textOverlays.map {
                                                if (it.id == selectedText.id) it.copy(
                                                    font = font,
                                                    customFontPath = "",
                                                    customFontName = ""
                                                ) else it
                                            })
                                        }
                                    },
                                    onSelectCustomFont = { path, name ->
                                        onMutateProject("تغيير خط الترجمة") { p ->
                                            p.copy(textOverlays = p.textOverlays.map {
                                                if (it.id == selectedText.id) it.copy(
                                                    customFontPath = path,
                                                    customFontName = name
                                                ) else it
                                            })
                                        }
                                    },
                                    onStatusMessage = onStatusMessage
                                )
                            }
                        }

                        MrTubiInlineTool.STICKERS -> {
                            Text("ملصقات وإيموجي جاهزة", color = MrTubiPalette.InkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MR_TUBI_STICKERS.forEach { emoji ->
                                    Surface(
                                        onClick = {
                                            val item = TimelineVisualOverlay(
                                                label = "ملصق",
                                                kind = "STICKER",
                                                stickerEmoji = emoji,
                                                startMs = playheadMs,
                                                endMs = (playheadMs + 5_000L).coerceAtMost(project.totalDurationMs.coerceAtLeast(playheadMs + 1_500L))
                                            )
                                            onMutateProject("إضافة ملصق") { p -> p.copy(visualOverlays = p.visualOverlays + item) }
                                            onSelectVisualId(item.id)
                                            onStatusMessage("تمت إضافة الملصق — اسحبه على شاشة المعاينة")
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MrTubiPalette.SoftSky,
                                        border = BorderStroke(1.dp, MrTubiPalette.Border),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(emoji, fontSize = 22.sp)
                                        }
                                    }
                                }
                            }
                            Text("عناصر متحركة وأسهم", color = MrTubiPalette.InkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MR_TUBI_ANIMATED_ELEMENTS.forEach { (sym, label) ->
                                    MrTubiChip("$sym $label", false) {
                                        val item = TimelineVisualOverlay(
                                            label = label,
                                            kind = "SHAPE",
                                            stickerEmoji = sym,
                                            startMs = playheadMs,
                                            endMs = (playheadMs + 4_500L).coerceAtMost(project.totalDurationMs.coerceAtLeast(playheadMs + 1_500L))
                                        )
                                        onMutateProject("إضافة $label") { p -> p.copy(visualOverlays = p.visualOverlays + item) }
                                        onSelectVisualId(item.id)
                                    }
                                }
                            }
                        }

                        MrTubiInlineTool.MUSIC, MrTubiInlineTool.VOLUME -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onRequestPickMusicFromDevice,
                                    colors = ButtonDefaults.buttonColors(containerColor = MrTubiPalette.SkyPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("mrtubi_inspector_music_from_files_button")
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("من ملفاتي", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onRequestPickMusicFromVideo,
                                    border = BorderStroke(1.2.dp, MrTubiPalette.SkyPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("mrtubi_inspector_music_from_video_button")
                                ) {
                                    Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = MrTubiPalette.SkyPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("من فيديو", color = MrTubiPalette.SkyDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            MrTubiSliderRow(
                                label = "صوت الفيديو الأصلي",
                                valueText = if (project.muteOriginalVideo) "مكتوم" else "${(project.originalVideoVolume * 100).toInt()}%",
                                value = project.originalVideoVolume.coerceIn(0f, 1f),
                                range = 0f..1f,
                                onChange = { v ->
                                    onMutateProject("مستوى الصوت") { p -> p.copy(originalVideoVolume = v, muteOriginalVideo = v <= 0.01f) }
                                }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MrTubiChip(
                                    label = if (project.muteOriginalVideo) "مكتوم 🔇" else "كتم الأصلي",
                                    selected = project.muteOriginalVideo,
                                    testTag = "montage_mute_original_button"
                                ) {
                                    onMutateProject("كتم الأصلي") { p -> p.copy(muteOriginalVideo = !p.muteOriginalVideo) }
                                }
                                MrTubiChip("تلاشي دخول", project.originalFadeInMs > 0L) {
                                    onMutateProject("تلاشي دخول") { p -> p.copy(originalFadeInMs = if (p.originalFadeInMs > 0L) 0L else 2_000L) }
                                }
                                MrTubiChip("تلاشي خروج", project.originalFadeOutMs > 0L) {
                                    onMutateProject("تلاشي خروج") { p -> p.copy(originalFadeOutMs = if (p.originalFadeOutMs > 0L) 0L else 2_000L) }
                                }
                                MrTubiChip(
                                    label = if (isRecordingVoiceover) "إيقاف التسجيل ⏹" else "تعليق صوتي 🎙",
                                    selected = isRecordingVoiceover,
                                    testTag = "montage_voiceover_button"
                                ) {
                                    if (isRecordingVoiceover) {
                                        onToggleVoiceoverRecording()
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                        if (granted) onToggleVoiceoverRecording()
                                        else recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            }

                            Text("مؤثرات صوتية جاهزة", color = MrTubiPalette.InkSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StudioSoundEffect.entries.forEach { sfx ->
                                    MrTubiChip("⚡ ${sfx.labelArabic}", false) {
                                        MontageBitmapAndExportEngine.playSoundEffectPreview(sfx)
                                        val tr = TimelineAudioTrack(
                                            title = sfx.labelArabic,
                                            uriString = "",
                                            soundEffect = sfx,
                                            startAtTimelineMs = playheadMs,
                                            trimStartMs = 0L,
                                            trimEndMs = sfx.durationMs
                                        )
                                        onMutateProject("إضافة مؤثر صوتي") { p -> p.copy(audioTracks = p.audioTracks + tr) }
                                        onSelectAudioId(tr.id)
                                        onStatusMessage("تمت إضافة مؤثر: ${sfx.labelArabic}")
                                    }
                                }
                            }

                            if (selectedAudio != null) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MrTubiPalette.SurfaceSoft,
                                    border = BorderStroke(1.dp, MrTubiPalette.Border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "المسار المحدد: ${selectedAudio.title}",
                                                color = MrTubiPalette.SkyDeep,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = {
                                                onMutateProject("حذف مسار الصوت") { p ->
                                                    p.copy(audioTracks = p.audioTracks.filterNot { it.id == selectedAudio.id })
                                                }
                                                onSelectAudioId(null)
                                            }) {
                                                Icon(Icons.Default.Delete, contentDescription = "حذف الصوت", tint = MrTubiPalette.Danger)
                                            }
                                        }
                                        MrTubiSliderRow(
                                            label = "مستوى صوت الموسيقى",
                                            valueText = "${(selectedAudio.volume * 100).toInt()}%",
                                            value = selectedAudio.volume.coerceIn(0f, 1f),
                                            range = 0f..1f,
                                            onChange = { v ->
                                                onMutateProject("تعديل مستوى الموسيقى") { p ->
                                                    p.copy(audioTracks = p.audioTracks.map { if (it.id == selectedAudio.id) it.copy(volume = v) else it })
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        MrTubiInlineTool.EFFECTS -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VideoEffectType.entries.forEach { eff ->
                                    MrTubiChip(eff.labelArabic, project.colorGrading.visualEffect == eff) {
                                        onMutateProject("تطبيق مؤثر بصري") { p ->
                                            p.copy(colorGrading = p.colorGrading.copy(visualEffect = eff))
                                        }
                                    }
                                }
                            }
                        }

                        MrTubiInlineTool.TRANSITIONS -> {
                            if (project.clips.size < 2) {
                                Text(
                                    text = "يظهر زر الانتقال مباشرةً في وسط شريط الفيديو عند وجود مقطعين أو أكثر",
                                    color = MrTubiPalette.InkSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Button(
                                    onClick = onSplitAtPlayhead,
                                    colors = ButtonDefaults.buttonColors(containerColor = MrTubiPalette.SkyPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("mrtubi_transitions_split_helper_button")
                                ) {
                                    Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تقسيم المقطع لإضافة انتقال في موضعه", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text(
                                    text = "اختر نوع الانتقال (أو اضغط على زر الانتقال في وسط شريط الفيديو)",
                                    color = MrTubiPalette.InkSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ClipTransitionType.entries.forEach { tr ->
                                        val targetClip = selectedClip?.takeIf { project.clips.indexOfFirst { c -> c.id == it.id } < project.clips.lastIndex }
                                            ?: project.clips.firstOrNull()
                                        val isSelected = (targetClip?.transitionToNext ?: ClipTransitionType.NONE) == tr
                                        MrTubiChip(
                                            label = tr.labelArabic,
                                            selected = isSelected,
                                            testTag = "mrtubi_transition_${tr.key}"
                                        ) {
                                            if (targetClip != null) {
                                                onMutateProject("تغيير الانتقال") { p ->
                                                    p.copy(clips = p.clips.map { if (it.id == targetClip.id) it.copy(transitionToNext = tr) else it })
                                                }
                                                onStatusMessage("تم تطبيق انتقال: ${tr.labelArabic}")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        MrTubiInlineTool.FILTERS -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MR_TUBI_FILTERS.forEach { (key, label) ->
                                    MrTubiChip(label, project.colorGrading.filterKey == key) {
                                        onMutateProject("تطبيق فلتر") { p ->
                                            p.copy(colorGrading = p.colorGrading.copy(filterKey = key))
                                        }
                                    }
                                }
                            }
                        }

                        MrTubiInlineTool.ADJUST -> {
                            MrTubiSliderRow("السطوع", "${(project.colorGrading.brightness * 100).toInt()}", project.colorGrading.brightness, -0.4f..0.4f, { v ->
                                onMutateProject("تعديل السطوع") { p -> p.copy(colorGrading = p.colorGrading.copy(brightness = v)) }
                            })
                            MrTubiSliderRow("التباين", "${(project.colorGrading.contrast * 100).toInt()}", project.colorGrading.contrast, -0.4f..0.6f, { v ->
                                onMutateProject("تعديل التباين") { p -> p.copy(colorGrading = p.colorGrading.copy(contrast = v)) }
                            })
                            MrTubiSliderRow("التشبع اللوني", "${(project.colorGrading.saturation * 100).toInt()}", project.colorGrading.saturation, -1.0f..0.8f, { v ->
                                onMutateProject("تعديل التشبع") { p -> p.copy(colorGrading = p.colorGrading.copy(saturation = v)) }
                            })
                            MrTubiSliderRow("الدفء", "${(project.colorGrading.warmth * 100).toInt()}", project.colorGrading.warmth, -0.5f..0.5f, { v ->
                                onMutateProject("تعديل الدفء") { p -> p.copy(colorGrading = p.colorGrading.copy(warmth = v)) }
                            })
                            MrTubiSliderRow("الوضوح والحدة", "${(project.colorGrading.sharpness * 100).toInt()}%", project.colorGrading.sharpness, 0f..1f, { v ->
                                onMutateProject("تعديل الحدة") { p -> p.copy(colorGrading = p.colorGrading.copy(sharpness = v)) }
                            })
                        }

                        MrTubiInlineTool.BACKGROUND -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CanvasBackgroundStyle.entries.forEach { bg ->
                                    MrTubiChip(bg.labelArabic, project.transform.backgroundStyle == bg) {
                                        onMutateProject("تغيير الخلفية") { p ->
                                            p.copy(transform = p.transform.copy(backgroundStyle = bg))
                                        }
                                    }
                                }
                            }
                            if (project.transform.backgroundStyle == CanvasBackgroundStyle.SOLID_COLOR) {
                                Text("اختر لون الخلفية", color = MrTubiPalette.InkSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                MrTubiColorSwatchRow(project.transform.backgroundColorHex) { hex ->
                                    onMutateProject("لون الخلفية") { p ->
                                        p.copy(transform = p.transform.copy(backgroundColorHex = hex))
                                    }
                                }
                            }
                        }

                        MrTubiInlineTool.MORE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MrTubiChip("صورة واجهة الفيديو", false, testTag = "montage_editor_cover_button") {
                                    onOpenCoverDesigner()
                                }
                                MrTubiChip("تحويل إلى MP3", false, testTag = "montage_extract_mp3_button") {
                                    onExtractAudioMp3Now()
                                }
                                MrTubiChip("صورة فوق الفيديو", false) {
                                    pipImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                                MrTubiChip("فيديو فوق الفيديو", false) {
                                    onRequestAddPipVideo()
                                }
                                MrTubiChip(
                                    label = if (isDrawingMode) "إيقاف الرسم الحر" else "رسم حر",
                                    selected = isDrawingMode
                                ) {
                                    onToggleDrawingMode(!isDrawingMode)
                                }
                                MrTubiChip("تجميد لقطة (3ث)", false) {
                                    onFreezeFrameAtPlayhead()
                                }
                                if (selectedClip != null) {
                                    MrTubiChip("عكس الفيديو", selectedClip.isReversed) {
                                        onMutateProject("عكس الفيديو") { p ->
                                            p.copy(clips = p.clips.map { if (it.id == selectedClip.id) it.copy(isReversed = !it.isReversed) else it })
                                        }
                                    }
                                }
                            }

                            if (isDrawingMode) {
                                Text("لون الفرشاة", color = MrTubiPalette.InkSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                MrTubiColorSwatchRow(brushColorHex, onBrushColorChange)
                                MrTubiSliderRow("سماكة الفرشاة", "${brushWidthDp.toInt()}dp", brushWidthDp, 2f..20f, onBrushWidthChange)
                            }

                            if (selectedVisual != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (selectedVisual.kind == "PIP_IMAGE") {
                                        MrTubiChip("إزالة خلفية الصورة", selectedVisual.removeBackground) {
                                            onMutateProject("إزالة الخلفية") { p ->
                                                p.copy(visualOverlays = p.visualOverlays.map {
                                                    if (it.id == selectedVisual.id) it.copy(removeBackground = !it.removeBackground) else it
                                                })
                                            }
                                        }
                                    }
                                    OverlayMaskShape.entries.forEach { mask ->
                                        MrTubiChip("قناع: ${mask.labelArabic}", selectedVisual.maskShape == mask) {
                                            onMutateProject("تغيير القناع") { p ->
                                                p.copy(visualOverlays = p.visualOverlays.map {
                                                    if (it.id == selectedVisual.id) it.copy(maskShape = mask) else it
                                                })
                                            }
                                        }
                                    }
                                    MrTubiChip("◆ إطار مفتاحي", selectedVisual.keyframes.isNotEmpty()) {
                                        val kf = OverlayKeyframe(
                                            timeMs = playheadMs,
                                            xFraction = selectedVisual.xFraction,
                                            yFraction = selectedVisual.yFraction,
                                            scale = selectedVisual.scale,
                                            opacity = selectedVisual.opacity
                                        )
                                        onMutateProject("إضافة إطار مفتاحي") { p ->
                                            p.copy(visualOverlays = p.visualOverlays.map {
                                                if (it.id == selectedVisual.id) it.copy(keyframes = it.keyframes + kf) else it
                                            })
                                        }
                                    }
                                }
                            }

                            Text("قوالب جاهزة بلمسة واحدة", color = MrTubiPalette.InkSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StudioTemplatePreset.entries.forEach { preset ->
                                    MrTubiChip(preset.titleArabic, false) {
                                        onMutateProject("تطبيق ${preset.titleArabic}") { p ->
                                            p.copy(
                                                transform = p.transform.copy(aspectRatio = preset.aspectRatio),
                                                colorGrading = p.colorGrading.copy(filterKey = preset.filterKey, visualEffect = preset.effect),
                                                clips = p.clips.map { it.copy(transitionToNext = preset.transition) },
                                                showShortsSafeGuides = preset.aspectRatio == StudioAspectRatio.RATIO_9_16
                                            )
                                        }
                                        onStatusMessage("تم تطبيق ${preset.titleArabic}")
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

/**
 * 3. Group A: Basic Editing Tools ("أدوات التحرير الأساسية" — 8 Numbered Cards 01..08)
 */
@Composable
fun MrTubiBasicEditingGroup(
    project: MontageProject,
    activeTool: MrTubiInlineTool?,
    onSelectTool: (MrTubiInlineTool) -> Unit,
    onSplitNow: () -> Unit,
    onUndoNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAspectShort = when (project.transform.aspectRatio) {
        StudioAspectRatio.RATIO_9_16 -> "9:16"
        StudioAspectRatio.RATIO_16_9 -> "16:9"
        StudioAspectRatio.RATIO_1_1 -> "1:1"
        StudioAspectRatio.RATIO_4_5 -> "4:5"
        StudioAspectRatio.ORIGINAL -> "أصلي"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag("mrtubi_basic_editing_group"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "أدوات التحرير الأساسية",
                    color = MrTubiPalette.InkPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "مجموعة متكاملة للتحكم الدقيق في الفيديو — قص، تقسيم، ضبط الأبعاد والحركة باحترافية",
                    color = MrTubiPalette.InkMuted,
                    fontSize = 11.sp
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MrTubiPalette.SkyPrimary
            ) {
                Text(
                    text = "الأدوات الأساسية",
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Row 1: 01 Trim, 02 Split
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MrTubiBasicToolCard(
                number = "01",
                icon = Icons.Default.Tune,
                arabicTitle = "قص",
                englishTitle = "Trim",
                description = "قص بداية الفيديو أو نهايته بدقة للحصول على المدة المثالية",
                pillText = "تحكم بالمدة",
                selected = activeTool == MrTubiInlineTool.TRIM,
                onClick = { onSelectTool(MrTubiInlineTool.TRIM) },
                modifier = Modifier.weight(1f).testTag("mrtubi_basic_trim")
            )
            MrTubiBasicToolCard(
                number = "02",
                icon = Icons.Default.ContentCut,
                arabicTitle = "تقسيم",
                englishTitle = "Split",
                description = "تقسيم المقطع إلى أجزاء منفصلة لإعادة الترتيب أو الحذف بسهولة",
                pillText = "تقسيم المقطع",
                selected = activeTool == MrTubiInlineTool.SPLIT,
                onClick = {
                    onSplitNow()
                    onSelectTool(MrTubiInlineTool.SPLIT)
                },
                modifier = Modifier.weight(1f).testTag("mrtubi_basic_split")
            )
        }

        // Row 2: 03 Dimensions, 04 Speed
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MrTubiBasicToolCard(
                number = "03",
                icon = Icons.Default.AspectRatio,
                arabicTitle = "الأبعاد",
                englishTitle = "Dimensions",
                description = "تغيير أبعاد الفيديو لتناسب يوتيوب وإنستغرام وتيك توك",
                pillText = "9:16 • 1:1 • 16:9",
                topBadgeText = activeAspectShort,
                selected = activeTool == MrTubiInlineTool.DIMENSIONS,
                onClick = { onSelectTool(MrTubiInlineTool.DIMENSIONS) },
                modifier = Modifier.weight(1f).testTag("mrtubi_basic_dimensions")
            )
            MrTubiBasicToolCard(
                number = "04",
                icon = Icons.Default.Speed,
                arabicTitle = "السرعة",
                englishTitle = "Speed",
                description = "تسريع أو إبطاء الفيديو من 0.5x إلى 2x لضبط إيقاع المشهد",
                pillText = "0.5x — 2x",
                selected = activeTool == MrTubiInlineTool.SPEED,
                onClick = { onSelectTool(MrTubiInlineTool.SPEED) },
                modifier = Modifier.weight(1f).testTag("mrtubi_basic_speed")
            )
        }

        // Row 3: 05 Animation, 06 Zoom
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MrTubiBasicToolCard(
                number = "05",
                icon = Icons.Default.Animation,
                arabicTitle = "الحركة",
                englishTitle = "Animation",
                description = "إضافة حركات دخول وخروج وانتقالات سلسة للمقاطع والنصوص",
                pillText = "حركات احترافية",
                selected = activeTool == MrTubiInlineTool.ANIMATION,
                onClick = { onSelectTool(MrTubiInlineTool.ANIMATION) },
                modifier = Modifier.weight(1f).testTag("mrtubi_basic_animation")
            )
            MrTubiBasicToolCard(
                number = "06",
                icon = Icons.Default.ZoomIn,
                arabicTitle = "التكبير",
                englishTitle = "Zoom",
                description = "التكبير والتصغير على أي جزء من المشهد مع تحكم دقيق بالموضع",
                pillText = "Zoom In / Out",
                selected = activeTool == MrTubiInlineTool.ZOOM,
                onClick = { onSelectTool(MrTubiInlineTool.ZOOM) },
                modifier = Modifier.weight(1f).testTag("mrtubi_basic_zoom")
            )
        }

        // Row 4: 07 Stabilize, 08 Undo
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MrTubiBasicToolCard(
                number = "07",
                icon = Icons.Default.VideoCameraBack,
                arabicTitle = "التثبيت",
                englishTitle = "Stabilize",
                description = "تثبيت اهتزاز الكاميرا للحصول على فيديو أكثر سلاسة وثباتاً",
                pillText = if (project.transform.stabilizeEnabled) "تثبيت مفعّل ✓" else "تثبيت تلقائي",
                selected = activeTool == MrTubiInlineTool.STABILIZE || project.transform.stabilizeEnabled,
                onClick = { onSelectTool(MrTubiInlineTool.STABILIZE) },
                modifier = Modifier.weight(1f).testTag("mrtubi_basic_stabilize")
            )
            MrTubiBasicToolCard(
                number = "08",
                icon = Icons.AutoMirrored.Filled.Undo,
                arabicTitle = "تراجع",
                englishTitle = "Undo",
                description = "التراجع عن أي تعديل والعودة للخطوة السابقة بضغطة واحدة",
                pillText = "تراجع فوري",
                selected = false,
                onClick = onUndoNow,
                modifier = Modifier.weight(1f).testTag("mrtubi_basic_undo")
            )
        }
    }
}

@Composable
private fun MrTubiBasicToolCard(
    number: String,
    icon: ImageVector,
    arabicTitle: String,
    englishTitle: String,
    description: String,
    pillText: String,
    selected: Boolean,
    topBadgeText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MrTubiPalette.SkyPrimary else MrTubiPalette.Border
        ),
        shadowElevation = if (selected) 4.dp else 1.dp,
        modifier = modifier.defaultMinSize(minHeight = 166.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MrTubiPalette.SkyPrimary
                ) {
                    Text(
                        text = number,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                if (topBadgeText != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MrTubiPalette.SoftSkyStrong
                    ) {
                        Text(
                            text = topBadgeText,
                            color = MrTubiPalette.SkyDeep,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(if (selected) MrTubiPalette.SkyPrimary else MrTubiPalette.SoftSky)
                    .border(1.dp, MrTubiPalette.BorderStrong, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = arabicTitle,
                    tint = if (selected) Color.White else MrTubiPalette.SkyPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Text(
                text = arabicTitle,
                color = MrTubiPalette.InkPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = englishTitle,
                color = MrTubiPalette.SkyDeep,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = description,
                color = MrTubiPalette.InkMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (selected) MrTubiPalette.SoftSkyStrong else MrTubiPalette.SurfaceSoft,
                border = BorderStroke(0.9.dp, MrTubiPalette.Border)
            ) {
                Text(
                    text = pillText,
                    color = MrTubiPalette.SkyDeep,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * 4. Group B: Text & Audio Tools ("أدوات النص والصوت")
 * Includes 5 rich cards + Live 0%–100% Volume Waveform Slider + Bottom "إضافة موسيقى" 2-button section!
 */
@Composable
fun MrTubiTextAndAudioGroup(
    project: MontageProject,
    selectedAudio: TimelineAudioTrack?,
    activeTool: MrTubiInlineTool?,
    onSelectTool: (MrTubiInlineTool) -> Unit,
    onVolumePercentChange: (Float) -> Unit,
    onPickMusicFromDevice: () -> Unit,
    onPickMusicFromVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeVolume = (selectedAudio?.volume ?: project.originalVideoVolume).coerceIn(0f, 1f)
    val volumePercent = (activeVolume * 100).toInt()
    val waveHeights = listOf(10, 18, 28, 16, 32, 22, 14, 30, 26, 12, 24, 34, 18, 26, 14, 28, 20, 12)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag("mrtubi_text_audio_group"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "أدوات النص والصوت",
                color = MrTubiPalette.InkPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "كل ما تحتاجه لإضافة النصوص والترجمة والملصقات والتحكم بالصوت والموسيقى — باحترافية وسهولة",
                color = MrTubiPalette.InkMuted,
                fontSize = 11.sp
            )
        }

        // Row 1: Text & Subtitles
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MrTubiRichFeatureCard(
                icon = Icons.Default.TextFields,
                arabicTitle = "النص",
                englishTitle = "Text",
                description = "إضافة نصوص وعناوين في أي موضع وزمن مع تحكم كامل بالخط واللون",
                chips = listOf("خطوط متعددة", "ألوان وتدرجات", "حركة دخول"),
                selected = activeTool == MrTubiInlineTool.TEXT,
                onClick = { onSelectTool(MrTubiInlineTool.TEXT) },
                modifier = Modifier.weight(1f).testTag("mrtubi_card_text")
            )
            MrTubiRichFeatureCard(
                icon = Icons.Default.ClosedCaption,
                arabicTitle = "الترجمة",
                englishTitle = "Subtitles",
                description = "إضافة ترجمة زمنية احترافية مع تنسيق واضح ومزامنة سريعة",
                chips = listOf("إضافة يدوية", "تنسيق النص", "مزامنة تلقائية"),
                selected = activeTool == MrTubiInlineTool.SUBTITLES,
                onClick = { onSelectTool(MrTubiInlineTool.SUBTITLES) },
                modifier = Modifier.weight(1f).testTag("mrtubi_card_subtitles")
            )
        }

        // Row 2: Stickers & Music
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MrTubiRichFeatureCard(
                icon = Icons.Default.EmojiEmotions,
                arabicTitle = "الملصقات",
                englishTitle = "Stickers",
                description = "تزيين الفيديو بملصقات وإيموجي وعناصر بصرية متحركة",
                chips = listOf("ملصقات جاهزة", "إيموجي", "عناصر متحركة"),
                selected = activeTool == MrTubiInlineTool.STICKERS,
                onClick = { onSelectTool(MrTubiInlineTool.STICKERS) },
                modifier = Modifier.weight(1f).testTag("mrtubi_card_stickers")
            )
            MrTubiRichFeatureCard(
                icon = Icons.Default.LibraryMusic,
                arabicTitle = "الموسيقى",
                englishTitle = "Music",
                description = "إضافة موسيقى خلفية من ملفاتك أو مقاطع MR Tubi مع دمج وتقليص",
                chips = listOf("موسيقى هادئة", "تقليص ودمج", "ضبط مستوى الصوت"),
                selected = activeTool == MrTubiInlineTool.MUSIC,
                onClick = { onSelectTool(MrTubiInlineTool.MUSIC) },
                modifier = Modifier.weight(1f).testTag("mrtubi_card_music")
            )
        }

        // Full-Width Volume Control Card with Live Waveform & 0%-100% Slider
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(
                width = if (activeTool == MrTubiInlineTool.VOLUME) 1.5.dp else 1.dp,
                color = if (activeTool == MrTubiInlineTool.VOLUME) MrTubiPalette.SkyPrimary else MrTubiPalette.Border
            ),
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mrtubi_card_volume")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f).clickable { onSelectTool(MrTubiInlineTool.VOLUME) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(MrTubiPalette.SoftSky),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolumeUp,
                                contentDescription = "الصوت",
                                tint = MrTubiPalette.SkyPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column {
                            Text("الصوت", color = MrTubiPalette.InkPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = selectedAudio?.title ?: "Volume • صوت الفيديو والموسيقى",
                                color = MrTubiPalette.InkMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Live Blue Waveform Visualizer
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.height(34.dp)
                    ) {
                        waveHeights.forEachIndexed { idx, h ->
                            val scaled = (h * (0.3f + activeVolume * 0.7f)).dp
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(scaled)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (idx % 3 == 0) MrTubiPalette.SkyDeep else MrTubiPalette.SkyPrimary.copy(alpha = 0.75f)
                                    )
                            )
                        }
                    }
                }

                // 0% to 100% Volume Slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("0%", color = MrTubiPalette.InkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "مستوى الصوت: $volumePercent%",
                            color = MrTubiPalette.SkyDeep,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text("100%", color = MrTubiPalette.InkMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Slider(
                        value = activeVolume,
                        onValueChange = onVolumePercentChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = MrTubiPalette.SkyPrimary,
                            activeTrackColor = MrTubiPalette.SkyPrimary,
                            inactiveTrackColor = MrTubiPalette.Border
                        ),
                        modifier = Modifier.testTag("mrtubi_volume_slider")
                    )
                }

                // Volume Action Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("تلاشي الصوت", "مؤثرات صوتية", "رفع / خفض الصوت").forEach { chip ->
                        MrTubiChip(chip, false) { onSelectTool(MrTubiInlineTool.VOLUME) }
                    }
                }
            }
        }

        // Bottom of Text & Audio Group: Dedicated "إضافة موسيقى" Card with 2 Prominent Buttons
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MrTubiPalette.SoftSky.copy(alpha = 0.75f),
            border = BorderStroke(1.2.dp, MrTubiPalette.SkyPrimary.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mrtubi_add_music_section")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = MrTubiPalette.SkyPrimary, modifier = Modifier.size(21.dp))
                    }
                    Column {
                        Text("إضافة موسيقى", color = MrTubiPalette.InkPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold)
                        Text("أضف موسيقى من الفيديوهات أو من ملفاتك المحلية", color = MrTubiPalette.InkMuted, fontSize = 11.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onPickMusicFromDevice,
                        colors = ButtonDefaults.buttonColors(containerColor = MrTubiPalette.SkyPrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("mrtubi_add_music_from_files_button")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("إضافة موسيقى من ملفاتي", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text("اختيار من الجهاز", fontSize = 9.5.sp, color = Color.White.copy(alpha = 0.88f))
                        }
                    }

                    OutlinedButton(
                        onClick = onPickMusicFromVideo,
                        border = BorderStroke(1.3.dp, MrTubiPalette.SkyPrimary),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("mrtubi_add_music_from_video_button")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = MrTubiPalette.SkyDeep, modifier = Modifier.size(16.dp))
                                Text("إضافة موسيقى من فيديو", color = MrTubiPalette.SkyDeep, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text("اختيار من مقاطع MR Tubi", fontSize = 9.5.sp, color = MrTubiPalette.InkMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MrTubiRichFeatureCard(
    icon: ImageVector,
    arabicTitle: String,
    englishTitle: String,
    description: String,
    chips: List<String>,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MrTubiPalette.SkyPrimary else MrTubiPalette.Border
        ),
        shadowElevation = if (selected) 4.dp else 1.dp,
        modifier = modifier.defaultMinSize(minHeight = 178.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (selected) MrTubiPalette.SkyPrimary else MrTubiPalette.SoftSky),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = arabicTitle,
                        tint = if (selected) Color.White else MrTubiPalette.SkyPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column {
                    Text(arabicTitle, color = MrTubiPalette.InkPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    Text(englishTitle, color = MrTubiPalette.SkyDeep, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Text(
                text = description,
                color = MrTubiPalette.InkMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                chips.forEach { chipLabel ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MrTubiPalette.SoftSky,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "• $chipLabel",
                            color = MrTubiPalette.SkyDeep,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 5. Group C: Effects & Appearance Tools ("أدوات المؤثرات والمظهر" — 6 Cards with Visual Preview Strips)
 */
@Composable
fun MrTubiEffectsAndAppearanceGroup(
    project: MontageProject,
    activeTool: MrTubiInlineTool?,
    onSelectTool: (MrTubiInlineTool) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTransition = project.clips.firstOrNull()?.transitionToNext?.labelArabic ?: "تلاشي"
    val activeFilterLabel = MR_TUBI_FILTERS.firstOrNull { it.first == project.colorGrading.filterKey }?.second ?: "أصلي"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag("mrtubi_effects_appearance_group"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "أدوات المؤثرات والمظهر",
                color = MrTubiPalette.InkPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "لمسات سينمائية وفلاتر وتدرجات لونية وانتقالات احترافية — مباشرة داخل المحرر",
                color = MrTubiPalette.InkMuted,
                fontSize = 11.sp
            )
        }

        // Row 1: Effects, Transitions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MrTubiAppearanceCard(
                icon = Icons.Default.AutoFixHigh,
                arabicTitle = "المؤثرات",
                englishTitle = "Effects",
                previewBadge = project.colorGrading.visualEffect.labelArabic,
                gradientColors = listOf(Color(0xFF0EA5E9), Color(0xFF6366F1)),
                selected = activeTool == MrTubiInlineTool.EFFECTS,
                onClick = { onSelectTool(MrTubiInlineTool.EFFECTS) },
                modifier = Modifier.weight(1f).testTag("mrtubi_appearance_effects")
            )
            MrTubiAppearanceCard(
                icon = Icons.Default.CompareArrows,
                arabicTitle = "الانتقالات",
                englishTitle = "Transitions",
                previewBadge = activeTransition,
                gradientColors = listOf(Color(0xFF1598E5), Color(0xFF38BDF8)),
                selected = activeTool == MrTubiInlineTool.TRANSITIONS,
                onClick = { onSelectTool(MrTubiInlineTool.TRANSITIONS) },
                modifier = Modifier.weight(1f).testTag("mrtubi_appearance_transitions")
            )
        }

        // Row 2: Filters, Adjust
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MrTubiAppearanceCard(
                icon = Icons.Default.FilterVintage,
                arabicTitle = "الفلاتر",
                englishTitle = "Filters",
                previewBadge = activeFilterLabel,
                gradientColors = listOf(Color(0xFFF59E0B), Color(0xFF0EA5E9)),
                selected = activeTool == MrTubiInlineTool.FILTERS,
                onClick = { onSelectTool(MrTubiInlineTool.FILTERS) },
                modifier = Modifier.weight(1f).testTag("mrtubi_appearance_filters")
            )
            MrTubiAppearanceCard(
                icon = Icons.Default.Palette,
                arabicTitle = "تعديل الألوان",
                englishTitle = "Adjust",
                previewBadge = "السطوع • التباين • التشبع",
                gradientColors = listOf(Color(0xFF10B981), Color(0xFF1598E5)),
                selected = activeTool == MrTubiInlineTool.ADJUST,
                onClick = { onSelectTool(MrTubiInlineTool.ADJUST) },
                modifier = Modifier.weight(1f).testTag("mrtubi_appearance_adjust")
            )
        }

        // Row 3: Background, More Tools
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MrTubiAppearanceCard(
                icon = Icons.Default.Wallpaper,
                arabicTitle = "الخلفية",
                englishTitle = "Background",
                previewBadge = project.transform.backgroundStyle.labelArabic,
                gradientColors = listOf(Color(0xFF334155), Color(0xFF1598E5)),
                selected = activeTool == MrTubiInlineTool.BACKGROUND,
                onClick = { onSelectTool(MrTubiInlineTool.BACKGROUND) },
                modifier = Modifier.weight(1f).testTag("mrtubi_appearance_background")
            )
            MrTubiAppearanceCard(
                icon = Icons.Default.MoreHoriz,
                arabicTitle = "المزيد من الأدوات",
                englishTitle = "More Tools",
                previewBadge = "غلاف • PIP • رسم • MP3",
                gradientColors = listOf(Color(0xFF0078C8), Color(0xFF38BDF8)),
                selected = activeTool == MrTubiInlineTool.MORE,
                onClick = { onSelectTool(MrTubiInlineTool.MORE) },
                modifier = Modifier.weight(1f).testTag("mrtubi_appearance_more")
            )
        }

        // Clean Brand Trust Strip (purely visual footer — NO bottom action bar!)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MrTubiPalette.SoftSky.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, MrTubiPalette.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MrTubiPalette.SkyPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text("تحرير أسرع • MR Tubi", color = MrTubiPalette.InkPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                        Text("واجهة واضحة وأدوات منظمة بدون علامة مائية", color = MrTubiPalette.InkMuted, fontSize = 10.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MrTubiPalette.SkyPrimary, modifier = Modifier.size(16.dp))
                    Icon(Icons.Default.Smartphone, contentDescription = null, tint = MrTubiPalette.SkyPrimary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun MrTubiAppearanceCard(
    icon: ImageVector,
    arabicTitle: String,
    englishTitle: String,
    previewBadge: String,
    gradientColors: List<Color>,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MrTubiPalette.SkyPrimary else MrTubiPalette.Border
        ),
        shadowElevation = if (selected) 4.dp else 1.dp,
        modifier = modifier.defaultMinSize(minHeight = 134.dp)
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Visual Preview Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(gradientColors)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(icon, contentDescription = arabicTitle, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(
                        text = previewBadge,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(arabicTitle, color = MrTubiPalette.InkPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                Text(englishTitle, color = MrTubiPalette.SkyDeep, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
