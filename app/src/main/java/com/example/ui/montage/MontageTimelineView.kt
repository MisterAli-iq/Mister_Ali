package com.example.ui.montage

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.addons.MediaProcessingEngine
import com.example.data.local.RealMediaThumbnail
import com.example.montage.ClipTransitionType
import com.example.montage.MontageProject
import kotlin.math.roundToInt

/**
 * Consolidated, Collapsible, On-Demand Multi-Track Timeline with Direct On-Bar Duration Control:
 * - Track 1 (Always visible): Video clips filmstrip with **inline Transition button embedded directly
 *   at the cut seam in the middle of the video strip** AND direct left/right trim handles on the selected clip.
 * - **Dynamic On-Demand Secondary Tracks** (strictly hidden when empty):
 *   - Text/Subtitles ("النص"), Stickers/Visuals ("الملصقات"), Music/Audio ("الموسيقى").
 * - **Direct On-Timeline Duration Control**: Every Text, Sticker/Visual, and Music bar on the timeline
 *   has tactile Start & End trim handles right on the bar edges plus drag-to-shift body movement,
 *   so users control appearance timing and duration directly on the timeline itself!
 * - **Collapsible Consolidated Layers Bar**: Folds/expands all added secondary tracks with one tap.
 */
@Composable
fun MontageTimelineView(
    project: MontageProject,
    playheadMs: Long,
    isPlaying: Boolean,
    zoomLevel: Float,
    canUndo: Boolean,
    canRedo: Boolean,
    selectedClipId: String?,
    selectedTextId: String?,
    selectedVisualId: String?,
    selectedAudioId: String?,
    onTogglePlay: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onSelectClip: (String) -> Unit,
    onMoveClip: (clipId: String, deltaIndex: Int) -> Unit,
    onOpenTransitionPicker: (clipId: String) -> Unit,
    onAddVideoClip: () -> Unit,
    onSelectText: (String) -> Unit,
    onSelectVisual: (String) -> Unit,
    onSelectAudio: (String) -> Unit,
    onAddMusicClick: () -> Unit,
    onQuickAddTextClick: () -> Unit = {},
    onTrimClip: (clipId: String, trimStartMs: Long, trimEndMs: Long) -> Unit = { _, _, _ -> },
    onUpdateTextTiming: (textId: String, startMs: Long, endMs: Long) -> Unit = { _, _, _ -> },
    onUpdateVisualTiming: (visualId: String, startMs: Long, endMs: Long) -> Unit = { _, _, _ -> },
    onUpdateAudioTiming: (audioId: String, startAtTimelineMs: Long, trimStartMs: Long, trimEndMs: Long) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val totalMs = project.totalDurationMs.coerceAtLeast(3_000L)
    val pixelsPerSecondDp: Dp = (26f * zoomLevel.coerceIn(0.6f, 4.0f)).dp
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val rtlDragSign = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
    val pxPerSec = with(density) { pixelsPerSecondDp.toPx() }.coerceAtLeast(12f)
    val trackWidthDp = ((totalMs / 1000f) * pixelsPerSecondDp.value).coerceAtLeast(240f).dp
    val playheadOffsetPx = ((playheadMs / 1000f) * pxPerSec).roundToInt()
    val timelineScroll = rememberScrollState()

    val hasText = project.textOverlays.isNotEmpty()
    val hasVisuals = project.visualOverlays.isNotEmpty()
    val hasAudio = project.audioTracks.isNotEmpty()
    val hasSecondaryLayers = hasText || hasVisuals || hasAudio

    // Secondary added tracks can be folded/collapsed into a single sleek strip
    var secondaryLayersExpanded by remember { mutableStateOf(true) }

    // Live readout badge for whichever timeline item is currently being dragged or selected
    var activeDragBadgeText by remember { mutableStateOf<String?>(null) }
    val selectedTimingSummary = remember(
        project.textOverlays,
        project.visualOverlays,
        project.audioTracks,
        selectedTextId,
        selectedVisualId,
        selectedAudioId,
        activeDragBadgeText
    ) {
        if (!activeDragBadgeText.isNullOrBlank()) return@remember activeDragBadgeText
        val selText = project.textOverlays.firstOrNull { it.id == selectedTextId }
        val selVisual = project.visualOverlays.firstOrNull { it.id == selectedVisualId }
        val selAudio = project.audioTracks.firstOrNull { it.id == selectedAudioId }
        when {
            selText != null -> {
                val durSec = ((selText.endMs - selText.startMs).coerceAtLeast(0L) / 1000f)
                "مدة ظهور النص: ${MediaProcessingEngine.formatDurationMs(selText.startMs)} ← ${MediaProcessingEngine.formatDurationMs(selText.endMs)} (${String.format("%.1f", durSec)}ث)"
            }
            selVisual != null -> {
                val durSec = ((selVisual.endMs - selVisual.startMs).coerceAtLeast(0L) / 1000f)
                "مدة ظهور الملصق: ${MediaProcessingEngine.formatDurationMs(selVisual.startMs)} ← ${MediaProcessingEngine.formatDurationMs(selVisual.endMs)} (${String.format("%.1f", durSec)}ث)"
            }
            selAudio != null -> {
                val endMs = selAudio.startAtTimelineMs + selAudio.durationMs
                val durSec = (selAudio.durationMs / 1000f)
                "مدة الموسيقى: ${MediaProcessingEngine.formatDurationMs(selAudio.startAtTimelineMs)} ← ${MediaProcessingEngine.formatDurationMs(endMs)} (${String.format("%.1f", durSec)}ث)"
            }
            else -> null
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MrTubiPalette.Border),
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .testTag("montage_timeline_view")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // 1. Timecode Ruler with Zoom In (+) / Zoom Out (-) Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onZoomIn,
                        modifier = Modifier.testTag("mrtubi_timeline_zoom_in")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MrTubiPalette.SoftSky)
                                .border(1.dp, MrTubiPalette.Border, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.ZoomIn,
                                contentDescription = "تكبير الخط الزمني",
                                tint = MrTubiPalette.SkyDeep,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onZoomOut,
                        modifier = Modifier.testTag("mrtubi_timeline_zoom_out")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MrTubiPalette.SoftSky)
                                .border(1.dp, MrTubiPalette.Border, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.ZoomOut,
                                contentDescription = "تصغير الخط الزمني",
                                tint = MrTubiPalette.SkyDeep,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(timelineScroll)
                        .pointerInput(totalMs, pxPerSec) {
                            detectTapGestures { offset ->
                                val ms = ((offset.x / pxPerSec) * 1000f).toLong().coerceIn(0L, totalMs)
                                onSeekMs(ms)
                            }
                        }
                        .pointerInput(totalMs, pxPerSec) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val ms = ((change.position.x / pxPerSec) * 1000f).toLong().coerceIn(0L, totalMs)
                                onSeekMs(ms)
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val stepSec = if (totalMs > 90_000L) 30 else if (totalMs > 30_000L) 10 else 5
                    val totalSec = (totalMs / 1000L).toInt().coerceAtLeast(stepSec)
                    Box(modifier = Modifier.width(trackWidthDp).height(22.dp)) {
                        for (sec in 0..totalSec step stepSec) {
                            val xDp = (sec * pixelsPerSecondDp.value).dp
                            Text(
                                text = MediaProcessingEngine.formatDurationMs(sec * 1000L),
                                color = MrTubiPalette.InkMuted,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .offset(x = xDp)
                                    .align(Alignment.CenterStart)
                            )
                        }
                    }
                }
            }

            // Live Appearance Duration Readout Pill (appears when any text/sticker/music is selected or being trimmed)
            if (!selectedTimingSummary.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MrTubiPalette.SoftSky,
                    border = BorderStroke(0.9.dp, MrTubiPalette.SkyPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .testTag("mrtubi_timeline_duration_badge")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MrTubiPalette.SkyPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = selectedTimingSummary,
                                color = MrTubiPalette.SkyDeep,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "اسحب الطرفين",
                            color = MrTubiPalette.InkMuted,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 2. Dynamic Track Stack with Matching-Height Playhead Overlay
            var trackStackHeightPx by remember { mutableIntStateOf(0) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { trackStackHeightPx = it.height },
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // TRACK 1: VIDEO CLIPS FILMSTRIP WITH IN-PLACE INLINE TRANSITION BUTTONS & DIRECT TRIM HANDLES
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MrTubiPalette.SurfaceSoft)
                                .border(1.dp, MrTubiPalette.SkyPrimary.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .horizontalScroll(timelineScroll)
                                .pointerInput(totalMs, pxPerSec) {
                                    detectTapGestures { offset ->
                                        val ms = ((offset.x / pxPerSec) * 1000f).toLong().coerceIn(0L, totalMs)
                                        onSeekMs(ms)
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .width(trackWidthDp.coerceAtLeast((project.clips.size * 104).dp))
                                    .fillMaxHeight()
                                    .padding(3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                if (project.clips.isEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MrTubiPalette.SoftSky)
                                            .clickable(onClick = onAddVideoClip)
                                            .padding(horizontal = 12.dp)
                                            .testTag("mrtubi_timeline_empty_pick_video"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = null,
                                            tint = MrTubiPalette.SkyPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "اضغط هنا أو على + لاختيار فيديو للمونتاج",
                                            color = MrTubiPalette.SkyDeep,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                project.clips.forEachIndexed { index, clip ->
                                    val clipWidthDp = ((clip.effectiveDurationMs / 1000f) * pixelsPerSecondDp.value)
                                        .coerceAtLeast(88f).dp
                                    val isSelected = clip.id == selectedClipId
                                    val latestClip by rememberUpdatedState(clip)
                                    val latestOnTrimClip by rememberUpdatedState(onTrimClip)

                                    Box(
                                        modifier = Modifier
                                            .width(clipWidthDp)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF1E293B))
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) MrTubiPalette.SkyPrimary else Color.White.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { onSelectClip(clip.id) }
                                            .testTag("montage_clip_item_${clip.id}")
                                    ) {
                                        RealMediaThumbnail(
                                            uriString = clip.uriString,
                                            localFilePath = clip.localFilePath.takeIf { it.isNotBlank() },
                                            thumbnailLocalPath = clip.thumbnailPath.takeIf { it.isNotBlank() },
                                            youtubeVideoId = clip.youtubeVideoId,
                                            mediaType = "VIDEO",
                                            contentDescription = clip.title,
                                            targetWidthDp = 120,
                                            targetHeightDp = 50,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0x550F172A))
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = if (isSelected) 16.dp else 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = clip.title,
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = MediaProcessingEngine.formatDurationMs(clip.effectiveDurationMs),
                                                color = Color(0xFFE2E8F0),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        // Direct Trim Handles on Selected Video Clip
                                        if (isSelected) {
                                            // Start Trim Handle
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .fillMaxHeight()
                                                    .width(15.dp)
                                                    .background(MrTubiPalette.SkyPrimary)
                                                    .pointerInput(clip.id, pxPerSec, rtlDragSign) {
                                                        detectHorizontalDragGestures(
                                                            onDragEnd = { activeDragBadgeText = null },
                                                            onDragCancel = { activeDragBadgeText = null }
                                                        ) { change, dragAmount ->
                                                            change.consume()
                                                            val cur = latestClip
                                                            val deltaMs = ((dragAmount * rtlDragSign / pxPerSec) * 1000f).toLong()
                                                            val nextStart = (cur.trimStartMs + deltaMs)
                                                                .coerceIn(0L, (cur.trimEndMs - 500L).coerceAtLeast(0L))
                                                            if (nextStart != cur.trimStartMs) {
                                                                latestOnTrimClip(cur.id, nextStart, cur.trimEndMs)
                                                                activeDragBadgeText = "قص الفيديو: ${MediaProcessingEngine.formatDurationMs(nextStart)} ← ${MediaProcessingEngine.formatDurationMs(cur.trimEndMs)}"
                                                            }
                                                        }
                                                    }
                                                    .testTag("mrtubi_trim_start_handle_${clip.id}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.5.dp)
                                                        .height(18.dp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(Color.White)
                                                )
                                            }
                                            // End Trim Handle
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .fillMaxHeight()
                                                    .width(15.dp)
                                                    .background(MrTubiPalette.SkyPrimary)
                                                    .pointerInput(clip.id, pxPerSec, rtlDragSign) {
                                                        detectHorizontalDragGestures(
                                                            onDragEnd = { activeDragBadgeText = null },
                                                            onDragCancel = { activeDragBadgeText = null }
                                                        ) { change, dragAmount ->
                                                            change.consume()
                                                            val cur = latestClip
                                                            val deltaMs = ((dragAmount * rtlDragSign / pxPerSec) * 1000f).toLong()
                                                            val nextEnd = (cur.trimEndMs + deltaMs)
                                                                .coerceIn((cur.trimStartMs + 500L).coerceAtMost(cur.sourceDurationMs), cur.sourceDurationMs)
                                                            if (nextEnd != cur.trimEndMs) {
                                                                latestOnTrimClip(cur.id, cur.trimStartMs, nextEnd)
                                                                activeDragBadgeText = "قص الفيديو: ${MediaProcessingEngine.formatDurationMs(cur.trimStartMs)} ← ${MediaProcessingEngine.formatDurationMs(nextEnd)}"
                                                            }
                                                        }
                                                    }
                                                    .testTag("mrtubi_trim_end_handle_${clip.id}"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.5.dp)
                                                        .height(18.dp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(Color.White)
                                                )
                                            }
                                        }
                                    }

                                    // INLINE IN-PLACE TRANSITION SEAM BUTTON RIGHT IN THE MIDDLE OF THE VIDEO STRIP!
                                    if (index < project.clips.lastIndex) {
                                        val hasTransition = clip.transitionToNext != ClipTransitionType.NONE
                                        Box(
                                            modifier = Modifier
                                                .zIndex(4f)
                                                .minimumInteractiveComponentSize()
                                                .clickable { onOpenTransitionPicker(clip.id) }
                                                .padding(horizontal = 2.dp)
                                                .testTag("mrtubi_inline_transition_btn_${clip.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (hasTransition) MrTubiPalette.SkyPrimary else Color.White,
                                                border = BorderStroke(
                                                    width = 1.4.dp,
                                                    color = if (hasTransition) MrTubiPalette.SkyDeep else MrTubiPalette.SkyPrimary
                                                ),
                                                shadowElevation = 3.dp,
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = if (hasTransition) Icons.Default.AutoAwesome else Icons.AutoMirrored.Filled.CompareArrows,
                                                        contentDescription = "تحديد نوع الانتقال بين المقاطع",
                                                        tint = if (hasTransition) Color.White else MrTubiPalette.SkyDeep,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Add Video (+) Button
                        TimelineTrackActionChip(
                            icon = Icons.Default.Add,
                            contentDescription = "إضافة فيديو للخط الزمني",
                            testTag = "montage_add_video_track_button",
                            onClick = onAddVideoClip
                        )
                    }

                    // CONSOLIDATED COLLAPSIBLE HEADER BAR FOR ADDED SECONDARY LAYERS
                    // Strictly HIDDEN when nothing (no text, no stickers, no music) has been added!
                    if (hasSecondaryLayers) {
                        val summaryParts = buildList {
                            if (hasText) add("النص (${project.textOverlays.size})")
                            if (hasVisuals) add("الملصقات (${project.visualOverlays.size})")
                            if (hasAudio) add("الموسيقى (${project.audioTracks.size})")
                        }
                        Surface(
                            onClick = { secondaryLayersExpanded = !secondaryLayersExpanded },
                            shape = RoundedCornerShape(10.dp),
                            color = MrTubiPalette.SoftSky.copy(alpha = 0.85f),
                            border = BorderStroke(0.9.dp, MrTubiPalette.BorderStrong),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("mrtubi_timeline_layers_collapse_bar")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Layers,
                                        contentDescription = null,
                                        tint = MrTubiPalette.SkyPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = summaryParts.joinToString(" • "),
                                        color = MrTubiPalette.InkPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = if (secondaryLayersExpanded) "طي الطبقات" else "إظهار الطبقات",
                                        color = MrTubiPalette.SkyDeep,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(
                                        imageVector = if (secondaryLayersExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = if (secondaryLayersExpanded) "طي الطبقات" else "إظهار الطبقات",
                                        tint = MrTubiPalette.SkyDeep,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = secondaryLayersExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mrtubi_timeline_secondary_tracks"),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                // DYNAMIC TRACK: TEXT & SUBTITLES ("النص") — DIRECT DURATION TRIM HANDLES ON BAR
                                if (hasText) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("mrtubi_timeline_text_track"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TimelineTrackLabelPill(
                                            icon = Icons.Default.TextFields,
                                            label = "النص",
                                            tint = MrTubiPalette.SkyPrimary
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MrTubiPalette.SurfaceSoft)
                                                .border(1.dp, MrTubiPalette.Border, RoundedCornerShape(10.dp))
                                                .horizontalScroll(timelineScroll)
                                        ) {
                                            Box(modifier = Modifier.width(trackWidthDp).fillMaxHeight()) {
                                                project.textOverlays.forEach { txt ->
                                                    val sel = txt.id == selectedTextId
                                                    TimelineDraggableRangeBar(
                                                        itemId = txt.id,
                                                        label = txt.text,
                                                        startMs = txt.startMs,
                                                        endMs = txt.endMs,
                                                        maxTimelineMs = totalMs,
                                                        pixelsPerSecondDp = pixelsPerSecondDp,
                                                        pxPerSec = pxPerSec,
                                                        rtlDragSign = rtlDragSign,
                                                        isSelected = sel,
                                                        barColor = if (sel) MrTubiPalette.SkyDeep else MrTubiPalette.SkyPrimary,
                                                        handleColor = if (sel) Color(0xFF0284C7) else MrTubiPalette.SkyDeep,
                                                        textColor = Color.White,
                                                        barTestTag = "mrtubi_timeline_text_bar_${txt.id}",
                                                        onSelect = { onSelectText(txt.id) },
                                                        onTimingChange = { newStart, newEnd ->
                                                            onUpdateTextTiming(txt.id, newStart, newEnd)
                                                            val durSec = ((newEnd - newStart).coerceAtLeast(0L) / 1000f)
                                                            activeDragBadgeText = "مدة النص: ${MediaProcessingEngine.formatDurationMs(newStart)} ← ${MediaProcessingEngine.formatDurationMs(newEnd)} (${String.format("%.1f", durSec)}ث)"
                                                        },
                                                        onDragEnded = { activeDragBadgeText = null }
                                                    )
                                                }
                                            }
                                        }
                                        TimelineTrackActionChip(
                                            icon = Icons.Default.Add,
                                            contentDescription = "إضافة نص",
                                            testTag = "mrtubi_timeline_add_text_button",
                                            onClick = onQuickAddTextClick
                                        )
                                    }
                                }

                                // DYNAMIC TRACK: STICKERS / VISUALS ("الملصقات") — DIRECT DURATION TRIM HANDLES ON BAR
                                if (hasVisuals) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("mrtubi_timeline_visual_track"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TimelineTrackLabelPill(
                                            icon = Icons.Default.EmojiEmotions,
                                            label = "الملصقات",
                                            tint = MrTubiPalette.Gold
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MrTubiPalette.SurfaceSoft)
                                                .border(1.dp, MrTubiPalette.Border, RoundedCornerShape(10.dp))
                                                .horizontalScroll(timelineScroll)
                                        ) {
                                            Box(modifier = Modifier.width(trackWidthDp).fillMaxHeight()) {
                                                project.visualOverlays.forEach { vis ->
                                                    val sel = vis.id == selectedVisualId
                                                    TimelineDraggableRangeBar(
                                                        itemId = vis.id,
                                                        label = "${vis.stickerEmoji} ${vis.label}".trim(),
                                                        startMs = vis.startMs,
                                                        endMs = vis.endMs,
                                                        maxTimelineMs = totalMs,
                                                        pixelsPerSecondDp = pixelsPerSecondDp,
                                                        pxPerSec = pxPerSec,
                                                        rtlDragSign = rtlDragSign,
                                                        isSelected = sel,
                                                        barColor = if (sel) MrTubiPalette.Gold else Color(0xFF0EA5E9),
                                                        handleColor = if (sel) Color(0xFFB45309) else MrTubiPalette.SkyDeep,
                                                        textColor = Color.White,
                                                        barTestTag = "mrtubi_timeline_visual_bar_${vis.id}",
                                                        onSelect = { onSelectVisual(vis.id) },
                                                        onTimingChange = { newStart, newEnd ->
                                                            onUpdateVisualTiming(vis.id, newStart, newEnd)
                                                            val durSec = ((newEnd - newStart).coerceAtLeast(0L) / 1000f)
                                                            activeDragBadgeText = "مدة الملصق: ${MediaProcessingEngine.formatDurationMs(newStart)} ← ${MediaProcessingEngine.formatDurationMs(newEnd)} (${String.format("%.1f", durSec)}ث)"
                                                        },
                                                        onDragEnded = { activeDragBadgeText = null }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // DYNAMIC TRACK: MUSIC & AUDIO ("الموسيقى") — DIRECT DURATION TRIM HANDLES ON BAR
                                if (hasAudio) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("mrtubi_timeline_music_track"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TimelineTrackLabelPill(
                                            icon = Icons.Default.MusicNote,
                                            label = "الموسيقى",
                                            tint = MrTubiPalette.SkyDeep
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MrTubiPalette.SoftSky.copy(alpha = 0.7f))
                                                .border(1.dp, MrTubiPalette.BorderStrong, RoundedCornerShape(10.dp))
                                                .horizontalScroll(timelineScroll)
                                        ) {
                                            Box(modifier = Modifier.width(trackWidthDp).fillMaxHeight()) {
                                                project.audioTracks.forEach { audio ->
                                                    val sel = audio.id == selectedAudioId
                                                    val audioEndOnTimeline = (audio.startAtTimelineMs + audio.durationMs)
                                                        .coerceAtMost(totalMs.coerceAtLeast(audio.startAtTimelineMs + 500L))
                                                    TimelineDraggableRangeBar(
                                                        itemId = audio.id,
                                                        label = "♫ ${audio.title}",
                                                        startMs = audio.startAtTimelineMs,
                                                        endMs = audioEndOnTimeline,
                                                        maxTimelineMs = totalMs,
                                                        pixelsPerSecondDp = pixelsPerSecondDp,
                                                        pxPerSec = pxPerSec,
                                                        rtlDragSign = rtlDragSign,
                                                        isSelected = sel,
                                                        barColor = if (sel) MrTubiPalette.SoftSkyStrong else Color.White,
                                                        handleColor = MrTubiPalette.SkyPrimary,
                                                        textColor = MrTubiPalette.InkPrimary,
                                                        borderColor = if (sel) MrTubiPalette.SkyPrimary else MrTubiPalette.BorderStrong,
                                                        showWaveformAccent = true,
                                                        barTestTag = "mrtubi_timeline_music_bar_${audio.id}",
                                                        onSelect = { onSelectAudio(audio.id) },
                                                        onTimingChange = { newStart, newEnd ->
                                                            val newDur = (newEnd - newStart).coerceAtLeast(400L)
                                                            val nextTrimEnd = audio.trimStartMs + newDur
                                                            onUpdateAudioTiming(audio.id, newStart, audio.trimStartMs, nextTrimEnd)
                                                            val durSec = (newDur / 1000f)
                                                            activeDragBadgeText = "مدة الموسيقى: ${MediaProcessingEngine.formatDurationMs(newStart)} ← ${MediaProcessingEngine.formatDurationMs(newEnd)} (${String.format("%.1f", durSec)}ث)"
                                                        },
                                                        onDragEnded = { activeDragBadgeText = null }
                                                    )
                                                }
                                            }
                                        }
                                        TimelineTrackActionChip(
                                            icon = Icons.Default.Add,
                                            contentDescription = "إضافة موسيقى",
                                            testTag = "montage_add_music_track_button",
                                            onClick = onAddMusicClick
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Sky-Blue Movable Vertical Playhead Indicator dynamically sized to the visible track stack
                val clampedPlayheadX = (playheadOffsetPx - timelineScroll.value).coerceIn(10, 760)
                val playheadHeightDp = with(density) { trackStackHeightPx.toDp() }.coerceAtLeast(58.dp)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .height(playheadHeightDp)
                        .offset { IntOffset(x = clampedPlayheadX, y = -6) }
                        .align(Alignment.TopStart)
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(MrTubiPalette.SkyPrimary)
                            .border(2.dp, Color.White, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .width(2.2.dp)
                            .weight(1f)
                            .background(MrTubiPalette.SkyPrimary)
                    )
                }
            }
        }
    }
}

/**
 * Reusable direct-manipulation timeline range bar with:
 * - Tactile Start Edge trim handle (`mrtubi_trim_start_handle_$itemId`)
 * - Tactile End Edge trim handle (`mrtubi_trim_end_handle_$itemId`)
 * - Drag-to-shift body + tap-to-select
 * Fully RTL-aware so horizontal dragging always follows finger movement naturally.
 */
@Composable
private fun TimelineDraggableRangeBar(
    itemId: String,
    label: String,
    startMs: Long,
    endMs: Long,
    maxTimelineMs: Long,
    pixelsPerSecondDp: Dp,
    pxPerSec: Float,
    rtlDragSign: Float,
    isSelected: Boolean,
    barColor: Color,
    handleColor: Color,
    textColor: Color,
    borderColor: Color? = null,
    showWaveformAccent: Boolean = false,
    barTestTag: String,
    onSelect: () -> Unit,
    onTimingChange: (startMs: Long, endMs: Long) -> Unit,
    onDragEnded: () -> Unit
) {
    val minDurationMs = 500L
    val safeMaxMs = maxTimelineMs.coerceAtLeast(minDurationMs + 500L)
    val clampedStart = startMs.coerceIn(0L, (safeMaxMs - minDurationMs).coerceAtLeast(0L))
    val clampedEnd = endMs.coerceIn((clampedStart + minDurationMs).coerceAtMost(safeMaxMs), safeMaxMs)
    val startDp = ((clampedStart / 1000f) * pixelsPerSecondDp.value).dp
    val widthDp = (((clampedEnd - clampedStart).coerceAtLeast(minDurationMs) / 1000f) * pixelsPerSecondDp.value)
        .coerceAtLeast(92f).dp

    val latestStart by rememberUpdatedState(clampedStart)
    val latestEnd by rememberUpdatedState(clampedEnd)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnTimingChange by rememberUpdatedState(onTimingChange)
    val latestOnDragEnded by rememberUpdatedState(onDragEnded)

    val durationSec = ((clampedEnd - clampedStart).coerceAtLeast(0L) / 1000f)

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = barColor,
        border = BorderStroke(
            width = if (isSelected) 1.6.dp else 1.dp,
            color = borderColor ?: if (isSelected) Color.White else Color.White.copy(alpha = 0.25f)
        ),
        shadowElevation = if (isSelected) 2.dp else 0.dp,
        modifier = Modifier
            .offset(x = startDp)
            .width(widthDp)
            .fillMaxHeight()
            .padding(vertical = 3.dp)
            .testTag(barTestTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // START TRIM HANDLE (adjusts startMs directly on the timeline)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(16.dp)
                    .background(handleColor)
                    .pointerInput(itemId, pxPerSec, rtlDragSign, safeMaxMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { latestOnSelect() },
                            onDragEnd = { latestOnDragEnded() },
                            onDragCancel = { latestOnDragEnded() }
                        ) { change, dragAmount ->
                            change.consume()
                            val deltaMs = ((dragAmount * rtlDragSign / pxPerSec) * 1000f).toLong()
                            val nextStart = (latestStart + deltaMs)
                                .coerceIn(0L, (latestEnd - minDurationMs).coerceAtLeast(0L))
                            if (nextStart != latestStart) {
                                latestOnTimingChange(nextStart, latestEnd)
                            }
                        }
                    }
                    .testTag("mrtubi_trim_start_handle_$itemId"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White)
                )
            }

            // CENTER BODY (tap to select, drag to reposition along timeline keeping duration intact)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { latestOnSelect() }
                    .pointerInput(itemId, pxPerSec, rtlDragSign, safeMaxMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { latestOnSelect() },
                            onDragEnd = { latestOnDragEnded() },
                            onDragCancel = { latestOnDragEnded() }
                        ) { change, dragAmount ->
                            change.consume()
                            val deltaMs = ((dragAmount * rtlDragSign / pxPerSec) * 1000f).toLong()
                            val span = (latestEnd - latestStart).coerceAtLeast(minDurationMs)
                            val nextStart = (latestStart + deltaMs).coerceIn(0L, (safeMaxMs - span).coerceAtLeast(0L))
                            val nextEnd = (nextStart + span).coerceAtMost(safeMaxMs)
                            if (nextStart != latestStart || nextEnd != latestEnd) {
                                latestOnTimingChange(nextStart, nextEnd)
                            }
                        }
                    }
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (showWaveformAccent) {
                    val barHeights = listOf(8, 14, 18, 10, 16, 12, 15)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        barHeights.forEach { h ->
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(h.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MrTubiPalette.SkyPrimary)
                            )
                        }
                    }
                }
                Text(
                    text = "${String.format("%.1f", durationSec)}ث",
                    color = textColor.copy(alpha = 0.85f),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }

            // END TRIM HANDLE (adjusts endMs directly on the timeline)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(16.dp)
                    .background(handleColor)
                    .pointerInput(itemId, pxPerSec, rtlDragSign, safeMaxMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { latestOnSelect() },
                            onDragEnd = { latestOnDragEnded() },
                            onDragCancel = { latestOnDragEnded() }
                        ) { change, dragAmount ->
                            change.consume()
                            val deltaMs = ((dragAmount * rtlDragSign / pxPerSec) * 1000f).toLong()
                            val nextEnd = (latestEnd + deltaMs)
                                .coerceIn((latestStart + minDurationMs).coerceAtMost(safeMaxMs), safeMaxMs)
                            if (nextEnd != latestEnd) {
                                latestOnTimingChange(latestStart, nextEnd)
                            }
                        }
                    }
                    .testTag("mrtubi_trim_end_handle_$itemId"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White)
                )
            }
        }
    }
}

@Composable
private fun TimelineTrackLabelPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = MrTubiPalette.SoftSky,
        border = BorderStroke(0.8.dp, MrTubiPalette.Border),
        modifier = Modifier
            .width(68.dp)
            .height(34.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                color = MrTubiPalette.InkPrimary,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TimelineTrackActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.2.dp, MrTubiPalette.SkyPrimary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MrTubiPalette.SkyPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
