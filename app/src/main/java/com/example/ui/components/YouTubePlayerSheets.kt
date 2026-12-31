package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOn
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.RestartAlt
import com.example.model.PlayerButtonLayoutConfig
import com.example.model.PlayerCustomButton
import com.example.model.VolumeBoostScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.RahmaCatalog
import com.example.data.local.RealMediaThumbnail
import com.example.data.remote.CaptionTrackInfo
import com.example.model.AudioDownloadQuality
import com.example.model.AudioVoiceEffect
import com.example.model.DownloadType
import com.example.model.PreferredQuality
import com.example.model.Song
import com.example.ui.theme.CustomThemePalette
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed

/**
 * Flush red YouTube-style progress bar sitting directly at the bottom seam of the 16:9 video,
 * with a crisp playback temporary-cache progress bar overlaid on and directly above the track.
 */
@Composable
fun YouTubeFlushSeekBar(
    currentPositionSeconds: Int,
    durationSeconds: Int,
    onSeekTo: (Int) -> Unit,
    modifier: Modifier = Modifier,
    bufferedFraction: Float = 0f,
    isCachingAhead: Boolean = false,
    onInteraction: () -> Unit = {},
    onSeekPreview: ((Int) -> Unit)? = null
) {
    val safeDuration = durationSeconds.coerceAtLeast(1)
    val baseFraction = (currentPositionSeconds.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(baseFraction) }
    var widthPx by remember { mutableIntStateOf(1) }
    var lastPreviewDispatchMs by remember { mutableLongStateOf(0L) }

    val displayedFraction = if (isDragging) dragFraction else baseFraction
    val clampedBuffered = bufferedFraction.coerceIn(displayedFraction, 1f)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .height(22.dp)
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
                .semantics {
                    contentDescription = "شريط التقدم"
                    progressBarRangeInfo = ProgressBarRangeInfo(displayedFraction, 0f..1f)
                }
                .pointerInput(safeDuration, widthPx) {
                    detectTapGestures { offset ->
                        onInteraction()
                        val fraction = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        onSeekTo((fraction * safeDuration).toInt())
                    }
                }
                .pointerInput(safeDuration, widthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            onInteraction()
                            isDragging = true
                            dragFraction = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                            val now = android.os.SystemClock.elapsedRealtime()
                            lastPreviewDispatchMs = now
                            onSeekPreview?.invoke((dragFraction * safeDuration).toInt())
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            onInteraction()
                            dragFraction = (change.position.x / widthPx.toFloat()).coerceIn(0f, 1f)
                            val now = android.os.SystemClock.elapsedRealtime()
                            if (now - lastPreviewDispatchMs >= 150L) {
                                lastPreviewDispatchMs = now
                                onSeekPreview?.invoke((dragFraction * safeDuration).toInt())
                            }
                        },
                        onDragEnd = {
                            onInteraction()
                            onSeekTo((dragFraction * safeDuration).toInt())
                            isDragging = false
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter)
                    .semantics {
                        contentDescription = "شريط تقدم التخزين المؤقت للتشغيل"
                        progressBarRangeInfo = ProgressBarRangeInfo(clampedBuffered, 0f..1f)
                    }
                    .testTag("player_cache_progress_bar")
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackY = size.height / 2f + 1.dp.toPx()
                val strokeWidth = if (isDragging) 4.5.dp.toPx() else 3.dp.toPx()
                val activeX = (displayedFraction * size.width).coerceIn(0f, size.width)
                val bufferedX = (clampedBuffered * size.width).coerceIn(activeX, size.width)

                // 1. Base unbuffered track
                drawLine(
                    color = Color(0x55888888),
                    start = Offset(0f, trackY),
                    end = Offset(size.width, trackY),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Butt
                )

                // 2. Temporary playback cache progress overlaid on the seek track
                if (bufferedX > 0f) {
                    drawLine(
                        color = Color(0xB8E0F2FE),
                        start = Offset(0f, trackY),
                        end = Offset(bufferedX, trackY),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Butt
                    )
                }

                // 3. Dedicated luminous playback-cache ribbon directly above the progress bar
                if (bufferedX > activeX + 1f) {
                    val cacheRibbonY = (trackY - strokeWidth * 0.95f).coerceAtLeast(1.5.dp.toPx())
                    val cacheRibbonStroke = if (isDragging) 2.4.dp.toPx() else 1.8.dp.toPx()
                    drawLine(
                        color = Color(0xFF4FC3F7),
                        start = Offset(activeX, cacheRibbonY),
                        end = Offset(bufferedX, cacheRibbonY),
                        strokeWidth = cacheRibbonStroke,
                        cap = StrokeCap.Round
                    )
                    if (isCachingAhead) {
                        drawCircle(
                            color = Color(0xFFE1F5FE),
                            radius = 2.4.dp.toPx(),
                            center = Offset(bufferedX, cacheRibbonY)
                        )
                    }
                }

                // 4. Active played track
                drawLine(
                    color = YouTubeRed,
                    start = Offset(0f, trackY),
                    end = Offset(activeX, trackY),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Butt
                )

                // 5. Playback position thumb
                val thumbRadius = if (isDragging) 7.5.dp.toPx() else 5.5.dp.toPx()
                drawCircle(
                    color = YouTubeRed,
                    radius = thumbRadius,
                    center = Offset(activeX, trackY)
                )
            }
        }
    }
}

/**
 * Full-width 16:9 Up-Next Video Card matching YouTube watch page recommendations.
 */
@Composable
fun PlayerUpNextLargeCard(
    nextSong: Song,
    customTheme: CustomThemePalette,
    onSelect: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onOpenChannel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val resolvedThumb = RahmaCatalog.resolvedThumbnailUrl(nextSong)
    val resolvedAvatar = RahmaCatalog.resolvedAvatarUrl(nextSong)
    val channelName = RahmaCatalog.displayChannelName(nextSong)
    val isOfficial = RahmaCatalog.isOfficialRahmaChannel(nextSong)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .padding(bottom = 14.dp)
            .testTag("player_up_next_card_${nextSong.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color(0xFF141414))
        ) {
            RealMediaThumbnail(
                uriString = resolvedThumb ?: nextSong.externalUrl,
                localFilePath = nextSong.localFilePath,
                youtubeVideoId = nextSong.youtubeVideoId,
                mediaType = nextSong.mediaType,
                contentDescription = nextSong.arabicTitle,
                targetWidthDp = 360,
                targetHeightDp = 202,
                modifier = Modifier.fillMaxSize()
            )
            val nextResolvedDur = rememberResolvedVideoDuration(
                uriString = nextSong.resolvedStreamUrl ?: nextSong.externalUrl,
                localFilePath = nextSong.localFilePath,
                initialDurationMs = nextSong.durationSeconds.toLong() * 1000L,
                initialFormatted = nextSong.durationFormatted
            )
            val nextPublishAge = remember(nextSong.publishDate, nextSong.releaseYear) {
                RahmaCatalog.formatRelativePublishTime(
                    rawDate = nextSong.publishDate,
                    fallbackYear = nextSong.releaseYear
                )
            }
            VideoDurationAndAgeBadge(
                durationLabel = nextResolvedDur,
                publishAgeLabel = nextPublishAge,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = onOpenChannel != null) { onOpenChannel?.invoke() }
            ) {
                if (RahmaCatalog.isLocalMediaSong(nextSong)) {
                    RealMediaThumbnail(
                        uriString = resolvedAvatar ?: nextSong.externalUrl,
                        localFilePath = nextSong.localFilePath,
                        youtubeVideoId = "",
                        mediaType = nextSong.mediaType,
                        contentDescription = channelName,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                    )
                } else {
                    PublisherAvatar(
                        avatarUrl = resolvedAvatar,
                        channelName = channelName,
                        size = 36.dp
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = nextSong.arabicTitle,
                    color = customTheme.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 19.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = RahmaCatalog.formatVideoSubtitle(nextSong, includeHandle = false),
                        color = customTheme.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isOfficial) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = Color(0xFF64B5F6),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "خيارات",
                        tint = customTheme.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    modifier = Modifier.background(customTheme.surface)
                ) {
                    DropdownMenuItem(
                        text = { Text("حفظ في قائمة", color = customTheme.textPrimary, fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, tint = customTheme.textPrimary)
                        },
                        onClick = {
                            showMenu = false
                            onAddToPlaylist()
                        }
                    )
                    val isLocalNext = nextSong.id.startsWith("local_") ||
                        nextSong.category == com.example.model.SongCategory.LOCAL_MEDIA ||
                        (nextSong.youtubeVideoId.isBlank() && RahmaCatalog.isLocalMediaSong(nextSong))
                    if (!isLocalNext) {
                        DropdownMenuItem(
                            text = { Text("تنزيل", color = customTheme.textPrimary, fontSize = 13.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.Download, contentDescription = null, tint = customTheme.textPrimary)
                            },
                            onClick = {
                                showMenu = false
                                onDownload()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("مشاركة", color = customTheme.textPrimary, fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Share, contentDescription = null, tint = customTheme.textPrimary)
                        },
                        onClick = {
                            showMenu = false
                            onShare()
                        }
                    )
                }
            }
        }
    }
}

/**
 * Compact 2-column Grid Up-Next Video Card used when user switches Up-Next view to Grid mode.
 */
@Composable
fun PlayerUpNextGridCard(
    nextSong: Song,
    customTheme: CustomThemePalette,
    onSelect: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onOpenChannel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val resolvedThumb = RahmaCatalog.resolvedThumbnailUrl(nextSong)
    val resolvedAvatar = RahmaCatalog.resolvedAvatarUrl(nextSong)
    val channelName = RahmaCatalog.displayChannelName(nextSong)
    val isOfficial = RahmaCatalog.isOfficialRahmaChannel(nextSong)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .testTag("upnext_grid_card_${nextSong.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        border = BorderStroke(0.5.dp, customTheme.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF141414))
            ) {
                RealMediaThumbnail(
                    uriString = resolvedThumb ?: nextSong.externalUrl,
                    localFilePath = nextSong.localFilePath,
                    youtubeVideoId = nextSong.youtubeVideoId,
                    mediaType = nextSong.mediaType,
                    contentDescription = nextSong.arabicTitle,
                    targetWidthDp = 220,
                    targetHeightDp = 124,
                    modifier = Modifier.fillMaxSize()
                )
                val nextGridDur = rememberResolvedVideoDuration(
                    uriString = nextSong.resolvedStreamUrl ?: nextSong.externalUrl,
                    localFilePath = nextSong.localFilePath,
                    initialDurationMs = nextSong.durationSeconds.toLong() * 1000L,
                    initialFormatted = nextSong.durationFormatted
                )
                val nextGridAge = remember(nextSong.publishDate, nextSong.releaseYear) {
                    RahmaCatalog.formatRelativePublishTime(
                        rawDate = nextSong.publishDate,
                        fallbackYear = nextSong.releaseYear
                    )
                }
                VideoDurationAndAgeBadge(
                    durationLabel = nextGridDur,
                    publishAgeLabel = nextGridAge,
                    compact = true,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = nextSong.arabicTitle,
                        color = customTheme.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "خيارات",
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(customTheme.surface)
                        ) {
                            DropdownMenuItem(
                                text = { Text("حفظ في قائمة", color = customTheme.textPrimary, fontSize = 13.sp) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, tint = customTheme.textPrimary)
                                },
                                onClick = {
                                    showMenu = false
                                    onAddToPlaylist()
                                }
                            )
                            val isLocalNextGrid = nextSong.id.startsWith("local_") ||
                                nextSong.category == com.example.model.SongCategory.LOCAL_MEDIA ||
                                (nextSong.youtubeVideoId.isBlank() && RahmaCatalog.isLocalMediaSong(nextSong))
                            if (!isLocalNextGrid) {
                                DropdownMenuItem(
                                    text = { Text("تنزيل", color = customTheme.textPrimary, fontSize = 13.sp) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Download, contentDescription = null, tint = customTheme.textPrimary)
                                    },
                                    onClick = {
                                        showMenu = false
                                        onDownload()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("مشاركة", color = customTheme.textPrimary, fontSize = 13.sp) },
                                leadingIcon = {
                                    Icon(Icons.Default.Share, contentDescription = null, tint = customTheme.textPrimary)
                                },
                                onClick = {
                                    showMenu = false
                                    onShare()
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = onOpenChannel != null) { onOpenChannel?.invoke() }
                ) {
                    if (RahmaCatalog.isLocalMediaSong(nextSong)) {
                        RealMediaThumbnail(
                            uriString = resolvedAvatar ?: nextSong.externalUrl,
                            localFilePath = nextSong.localFilePath,
                            youtubeVideoId = "",
                            mediaType = nextSong.mediaType,
                            contentDescription = channelName,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        PublisherAvatar(
                            avatarUrl = resolvedAvatar,
                            channelName = channelName,
                            size = 22.dp
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = channelName,
                        color = customTheme.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isOfficial) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = Color(0xFF64B5F6),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Video Settings Bottom Sheet triggered from the top gear icon (matching reference Screenshot 2).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettingsBottomSheet(
    customTheme: CustomThemePalette,
    activeQuality: PreferredQuality,
    qualityDisplayLabel: String? = null,
    playbackSpeed: Float,
    isVideoMode: Boolean,
    voiceEffect: AudioVoiceEffect,
    equalizerSummary: String = "إيقاف",
    onDismiss: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenSpeedVoice: () -> Unit,
    onOpenEqualizer: () -> Unit = {},
    onOpenCustomizeButtons: () -> Unit = {},
    onOpenLyrics: () -> Unit = {},
    onLockScreen: () -> Unit,
    onToggleVideoAudio: () -> Unit,
    onEditAndDesignVideo: (() -> Unit)? = null,
    onConvertVideoToMp3: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = customTheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(customTheme.textSecondary.copy(alpha = 0.35f))
            )
        },
        modifier = Modifier.testTag("player_settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .navigationBarsPadding()
        ) {
            SettingsSheetRow(
                icon = Icons.Default.HighQuality,
                label = "الجودة",
                trailingValue = qualityDisplayLabel ?: "${activeQuality.maxHeightPx}p",
                showChevron = true,
                customTheme = customTheme,
                testTag = "settings_sheet_quality",
                onClick = {
                    onDismiss()
                    onOpenQuality()
                }
            )
            SettingsSheetRow(
                icon = Icons.Default.GraphicEq,
                label = "نوع الصوت والسرعة",
                trailingValue = "${voiceEffect.titleArabic} • ${String.format("%.2f", playbackSpeed).trimEnd('0').trimEnd('.')}x",
                showChevron = true,
                customTheme = customTheme,
                testTag = "settings_sheet_speed",
                onClick = {
                    onDismiss()
                    onOpenSpeedVoice()
                }
            )
            SettingsSheetRow(
                icon = Icons.Default.Tune,
                label = "المعادل الصوتي",
                trailingValue = equalizerSummary,
                showChevron = true,
                customTheme = customTheme,
                testTag = "settings_sheet_equalizer",
                onClick = {
                    onDismiss()
                    onOpenEqualizer()
                }
            )
            if (onEditAndDesignVideo != null) {
                SettingsSheetRow(
                    icon = Icons.Default.MovieCreation,
                    label = "تعديل وتصميم الفيديو",
                    trailingValue = "استوديو المونتاج",
                    showChevron = true,
                    customTheme = customTheme,
                    testTag = "settings_sheet_edit_design_video",
                    onClick = {
                        onDismiss()
                        onEditAndDesignVideo()
                    }
                )
            }
            if (onConvertVideoToMp3 != null) {
                SettingsSheetRow(
                    icon = Icons.Default.AudioFile,
                    label = "تحويل إلى MP3",
                    trailingValue = "استوديو الصوت",
                    showChevron = true,
                    customTheme = customTheme,
                    testTag = "settings_sheet_convert_mp3",
                    onClick = {
                        onDismiss()
                        onConvertVideoToMp3()
                    }
                )
            }
            SettingsSheetRow(
                icon = Icons.Default.Lock,
                label = "شاشة القفل",
                trailingValue = null,
                showChevron = false,
                customTheme = customTheme,
                testTag = "settings_sheet_lock",
                onClick = {
                    onDismiss()
                    onLockScreen()
                }
            )
            SettingsSheetRow(
                icon = Icons.Default.DashboardCustomize,
                label = "تخصيص أماكن الأزرار",
                trailingValue = "تعديل",
                showChevron = true,
                customTheme = customTheme,
                testTag = "settings_sheet_customize_buttons",
                onClick = {
                    onDismiss()
                    onOpenCustomizeButtons()
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SettingsSheetRow(
    icon: ImageVector,
    label: String,
    trailingValue: String?,
    showChevron: Boolean,
    customTheme: CustomThemePalette,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = customTheme.textPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            color = customTheme.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (!trailingValue.isNullOrBlank()) {
            Text(
                text = trailingValue,
                color = customTheme.textSecondary,
                fontSize = 13.sp,
                maxLines = 1
            )
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = customTheme.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Overflow / Extra Tools bottom sheet triggered from the `•••` button under Subscribe.
 * Separates Download (+ format memory), Play Next / Repeat / Shuffle, and Voice Type / Speed into distinct items.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerOverflowBottomSheet(
    customTheme: CustomThemePalette,
    defaultDownloadType: String,
    playbackSpeed: Float,
    voiceEffect: AudioVoiceEffect,
    isLooping: Boolean,
    isShuffle: Boolean,
    isAutoPlayNext: Boolean,
    externalUrl: String?,
    onDismiss: () -> Unit,
    onOpenDownloadFormat: () -> Unit,
    onOpenPlayNextMode: () -> Unit,
    onOpenSpeedVoice: () -> Unit,
    onSaveToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: (String) -> Unit,
    isDownloaded: Boolean = false,
    isFeatured: Boolean = false,
    isVideoMode: Boolean = true,
    isLocalMediaVideo: Boolean = false,
    basimMode: Boolean = false,
    qualityDisplayLabel: String = "تلقائي",
    onOpenQuality: () -> Unit = {},
    onLockScreen: () -> Unit = {},
    onToggleVideoAudio: () -> Unit = {},
    onToggleFeatured: () -> Unit = {},
    buttonLayout: PlayerButtonLayoutConfig = PlayerButtonLayoutConfig.DEFAULT,
    onOpenCustomizeButtons: () -> Unit = {},
    rememberPlaybackPosition: Boolean = true,
    onToggleRememberPlaybackPosition: (Boolean) -> Unit = {},
    isUpNextGridView: Boolean = false,
    onToggleUpNextGridView: (Boolean) -> Unit = {},
    gestureControlsEnabled: Boolean = false,
    onToggleGestureControls: (Boolean) -> Unit = {},
    equalizerSummary: String = "إيقاف",
    onOpenEqualizer: () -> Unit = {},
    captionsSummary: String = "إيقاف",
    onOpenCaptionsPicker: () -> Unit = {},
    isBluetoothEnabled: Boolean = false,
    bluetoothConnectedName: String? = null,
    onOpenBluetooth: () -> Unit = {},
    onEnterPip: () -> Unit = {},
    abLoopSummary: String? = null,
    onToggleAbLoop: () -> Unit = {},
    onCaptureSnapshot: () -> Unit = {},
    onEnterCarMode: () -> Unit = {},
    onEditAndDesignVideo: (() -> Unit)? = null,
    onConvertVideoToMp3: (() -> Unit)? = null,
    showUsageHint: Boolean = false,
    onDismissUsageHint: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val playNextModeLabel = when {
        isLooping -> "تكرار المقطع الحالي"
        isShuffle -> "تشغيل عشوائي"
        isAutoPlayNext -> "تشغيل التالي"
        else -> "إيقاف"
    }
    val playNextIcon = when {
        isLooping -> Icons.Default.RepeatOne
        isShuffle -> Icons.Default.Shuffle
        isAutoPlayNext -> Icons.Default.SkipNext
        else -> Icons.Default.Repeat
    }
    val speedFormatted = String.format("%.2f", playbackSpeed).trimEnd('0').trimEnd('.')

    val dismissSheet: () -> Unit = {
        onDismissUsageHint()
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = dismissSheet,
        sheetState = sheetState,
        containerColor = customTheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(customTheme.textSecondary.copy(alpha = 0.35f))
            )
        },
        modifier = Modifier.testTag("player_overflow_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "الأدوات والخيارات",
                    color = customTheme.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    onClick = {
                        dismissSheet()
                        onOpenCustomizeButtons()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = YouTubeRed.copy(alpha = 0.14f),
                    border = BorderStroke(0.9.dp, YouTubeRed.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("overflow_sheet_customize_buttons")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DashboardCustomize,
                            contentDescription = "تخصيص أماكن الأزرار",
                            tint = YouTubeRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "تخصيص الأزرار",
                            color = YouTubeRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            HorizontalDivider(color = customTheme.border, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(6.dp))

            FeatureHintBanner(
                hint = UsageHintType.PLAYER_OVERFLOW_TOOLS,
                visible = showUsageHint,
                customTheme = customTheme,
                onDismiss = onDismissUsageHint,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            if (onEditAndDesignVideo != null || onConvertVideoToMp3 != null) {
                if (onEditAndDesignVideo != null) {
                    SettingsSheetRow(
                        icon = Icons.Default.MovieCreation,
                        label = "تعديل وتصميم الفيديو",
                        trailingValue = "استوديو المونتاج",
                        showChevron = true,
                        customTheme = customTheme,
                        testTag = "overflow_sheet_edit_design_video",
                        onClick = {
                            dismissSheet()
                            onEditAndDesignVideo()
                        }
                    )
                }
                if (onConvertVideoToMp3 != null) {
                    SettingsSheetRow(
                        icon = Icons.Default.AudioFile,
                        label = "تحويل إلى MP3",
                        trailingValue = "استوديو الصوت",
                        showChevron = true,
                        customTheme = customTheme,
                        testTag = "overflow_sheet_convert_mp3",
                        onClick = {
                            dismissSheet()
                            onConvertVideoToMp3()
                        }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = customTheme.border, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(4.dp))
            }

            // Dynamically render customizable buttons assigned to OPTIONS_SHEET in the user's chosen order
            buttonLayout.optionsSheet.forEach { customBtn ->
                when (customBtn) {
                    PlayerCustomButton.VOICE_EFFECT -> {
                        SettingsSheetRow(
                            icon = Icons.Default.GraphicEq,
                            label = "نوع الصوت والسرعة",
                            trailingValue = "${voiceEffect.titleArabic} • ${speedFormatted}x",
                            showChevron = true,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_voice_speed",
                            onClick = {
                                dismissSheet()
                                onOpenSpeedVoice()
                            }
                        )
                    }
                    PlayerCustomButton.EQUALIZER -> {
                        SettingsSheetRow(
                            icon = Icons.Default.Tune,
                            label = "المعادل الصوتي وتضخيم البيس",
                            trailingValue = equalizerSummary,
                            showChevron = true,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_equalizer",
                            onClick = {
                                dismissSheet()
                                onOpenEqualizer()
                            }
                        )
                    }
                    PlayerCustomButton.QUALITY -> {
                        SettingsSheetRow(
                            icon = Icons.Default.HighQuality,
                            label = "الجودة",
                            trailingValue = qualityDisplayLabel,
                            showChevron = true,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_quality",
                            onClick = {
                                dismissSheet()
                                onOpenQuality()
                            }
                        )
                    }
                    PlayerCustomButton.PLAY_NEXT_MODE -> {
                        SettingsSheetRow(
                            icon = playNextIcon,
                            label = "التشغيل التالي والتكرار",
                            trailingValue = playNextModeLabel,
                            showChevron = true,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_play_next",
                            onClick = {
                                dismissSheet()
                                onOpenPlayNextMode()
                            }
                        )
                    }
                    PlayerCustomButton.LOCK_SCREEN -> {
                        SettingsSheetRow(
                            icon = Icons.Default.Lock,
                            label = "قفل الشاشة",
                            trailingValue = null,
                            showChevron = false,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_lock_screen",
                            onClick = {
                                dismissSheet()
                                onLockScreen()
                            }
                        )
                    }
                    PlayerCustomButton.VIDEO_AUDIO_MODE -> {
                        SettingsSheetRow(
                            icon = Icons.Default.Headphones,
                            label = "وضع الصوت / الفيديو",
                            trailingValue = if (isVideoMode) "فيديو" else "صوت فقط",
                            showChevron = false,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_video_audio",
                            onClick = {
                                dismissSheet()
                                onToggleVideoAudio()
                            }
                        )
                    }
                    PlayerCustomButton.DOWNLOAD -> {
                        if (!isLocalMediaVideo) {
                            SettingsSheetRow(
                                icon = Icons.Default.Download,
                                label = "تنزيل",
                                trailingValue = if (isDownloaded) "تم التنزيل" else null,
                                showChevron = true,
                                customTheme = customTheme,
                                testTag = "overflow_sheet_download",
                                onClick = {
                                    dismissSheet()
                                    onOpenDownloadFormat()
                                }
                            )
                        }
                    }
                    PlayerCustomButton.PLAYLIST -> {
                        SettingsSheetRow(
                            icon = Icons.Default.BookmarkBorder,
                            label = "حفظ في قائمة التشغيل",
                            trailingValue = null,
                            showChevron = false,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_save",
                            onClick = {
                                dismissSheet()
                                onSaveToPlaylist()
                            }
                        )
                    }
                    PlayerCustomButton.SHARE -> {
                        SettingsSheetRow(
                            icon = Icons.Default.Share,
                            label = "مشاركة",
                            trailingValue = null,
                            showChevron = false,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_share",
                            onClick = {
                                dismissSheet()
                                onShare()
                            }
                        )
                    }
                    PlayerCustomButton.FEATURED -> {
                        if (!basimMode) {
                            SettingsSheetRow(
                                icon = if (isFeatured) Icons.Default.Star else Icons.Default.StarBorder,
                                label = if (isFeatured) "إزالة التمييز" else "تمييز الفيديو",
                                trailingValue = null,
                                showChevron = false,
                                customTheme = customTheme,
                                testTag = "overflow_sheet_featured",
                                onClick = {
                                    dismissSheet()
                                    onToggleFeatured()
                                }
                            )
                        }
                    }
                    PlayerCustomButton.EXTERNAL_LINK -> {
                        if (!externalUrl.isNullOrBlank()) {
                            SettingsSheetRow(
                                icon = Icons.AutoMirrored.Filled.OpenInNew,
                                label = "فتح الرابط الأصلي",
                                trailingValue = null,
                                showChevron = false,
                                customTheme = customTheme,
                                testTag = "overflow_sheet_open_url",
                                onClick = {
                                    dismissSheet()
                                    onOpenExternal(externalUrl)
                                }
                            )
                        }
                    }
                    PlayerCustomButton.BLUETOOTH -> {
                        SettingsSheetRow(
                            icon = when {
                                !isBluetoothEnabled -> Icons.Default.BluetoothDisabled
                                bluetoothConnectedName != null -> Icons.Default.BluetoothConnected
                                else -> Icons.Default.Bluetooth
                            },
                            label = "البلوتوث وأجهزة الصوت",
                            trailingValue = bluetoothConnectedName ?: if (isBluetoothEnabled) "مفعّل" else "متوقف",
                            showChevron = true,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_bluetooth",
                            onClick = {
                                dismissSheet()
                                onOpenBluetooth()
                            }
                        )
                    }
                    PlayerCustomButton.PIP -> {
                        SettingsSheetRow(
                            icon = Icons.Default.PictureInPictureAlt,
                            label = "النافذة العائمة (PiP)",
                            trailingValue = null,
                            showChevron = false,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_pip",
                            onClick = {
                                dismissSheet()
                                onEnterPip()
                            }
                        )
                    }
                    PlayerCustomButton.AB_LOOP -> {
                        SettingsSheetRow(
                            icon = Icons.Default.RepeatOn,
                            label = "تكرار مقطع محدد (A–B)",
                            trailingValue = abLoopSummary ?: "إيقاف",
                            showChevron = false,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_ab_loop",
                            onClick = {
                                dismissSheet()
                                onToggleAbLoop()
                            }
                        )
                    }
                    PlayerCustomButton.SNAPSHOT -> {
                        SettingsSheetRow(
                            icon = Icons.Default.CameraAlt,
                            label = "التقاط صورة من الفيديو",
                            trailingValue = null,
                            showChevron = false,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_snapshot",
                            onClick = {
                                dismissSheet()
                                onCaptureSnapshot()
                            }
                        )
                    }
                    PlayerCustomButton.CAR_MODE -> {
                        SettingsSheetRow(
                            icon = Icons.Default.DirectionsCar,
                            label = "وضع القيادة المبسّط",
                            trailingValue = null,
                            showChevron = true,
                            customTheme = customTheme,
                            testTag = "overflow_sheet_car_mode",
                            onClick = {
                                dismissSheet()
                                onEnterCarMode()
                            }
                        )
                    }
                }
            }

            if (buttonLayout.optionsSheet.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = customTheme.border, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(4.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onDismissUsageHint()
                        onToggleRememberPlaybackPosition(!rememberPlaybackPosition)
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .testTag("overflow_sheet_resume_playback"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = if (rememberPlaybackPosition) YouTubeRed else customTheme.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "استئناف التشغيل",
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "متابعة التشغيل من آخر موضع توقفت عنده",
                            color = customTheme.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = rememberPlaybackPosition,
                    onCheckedChange = { enabled ->
                        onDismissUsageHint()
                        onToggleRememberPlaybackPosition(enabled)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = YouTubeRed
                    ),
                    modifier = Modifier.testTag("overflow_sheet_resume_playback_switch")
                )
            }

            SettingsSheetRow(
                icon = if (isUpNextGridView) Icons.Default.GridView else Icons.AutoMirrored.Filled.ViewList,
                label = "نوع العرض",
                trailingValue = if (isUpNextGridView) "عرض الشبكة" else "عرض القائمة",
                showChevron = false,
                customTheme = customTheme,
                testTag = "overflow_sheet_upnext_layout",
                onClick = {
                    onDismissUsageHint()
                    onToggleUpNextGridView(!isUpNextGridView)
                }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onDismissUsageHint()
                        onToggleGestureControls(!gestureControlsEnabled)
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .testTag("overflow_sheet_gesture_controls"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.TouchApp,
                        contentDescription = null,
                        tint = if (gestureControlsEnabled) YouTubeRed else customTheme.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "إيماءات الصوت والسطوع",
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "في وضع ملء الشاشة: المنتصف للصوت واليسار للسطوع",
                            color = customTheme.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = gestureControlsEnabled,
                    onCheckedChange = { enabled ->
                        onDismissUsageHint()
                        onToggleGestureControls(enabled)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = YouTubeRed
                    ),
                    modifier = Modifier.testTag("overflow_sheet_gesture_controls_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * Expandable Up-Next / Playlist Queue Bottom Sheet with long-press drag reordering
 * and a blue frame highlighting the currently playing video.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerQueueBottomSheet(
    currentSong: Song,
    upNextSongs: List<Song>,
    isLooping: Boolean,
    isShuffle: Boolean,
    customTheme: CustomThemePalette,
    onDismiss: () -> Unit,
    onToggleLoop: () -> Unit,
    onToggleShuffle: () -> Unit,
    onReorderQueue: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onSelectSong: (Song) -> Unit,
    showUsageHint: Boolean = false,
    onDismissUsageHint: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val displayQueue = remember(upNextSongs, currentSong.id) {
        if (upNextSongs.any { it.id == currentSong.id }) {
            upNextSongs
        } else {
            listOf(currentSong) + upNextSongs
        }
    }
    var orderedQueue by remember { mutableStateOf(displayQueue) }
    var draggedSongId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(displayQueue, draggedSongId) {
        if (draggedSongId == null) {
            orderedQueue = displayQueue
        }
    }

    val dismissQueueSheet: () -> Unit = {
        onDismissUsageHint()
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = dismissQueueSheet,
        sheetState = sheetState,
        containerColor = customTheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(customTheme.textSecondary.copy(alpha = 0.35f))
            )
        },
        modifier = Modifier.testTag("player_queue_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "قائمة الانتظار (${orderedQueue.size})",
                        color = customTheme.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "اضغط مطولاً على أي فيديو واسحبه للأعلى أو الأسفل لإعادة الترتيب",
                        color = customTheme.textSecondary,
                        fontSize = 11.sp
                    )
                }
                IconButton(
                    onClick = dismissQueueSheet,
                    modifier = Modifier.testTag("queue_sheet_close_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = customTheme.textPrimary)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.testTag("queue_sheet_shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "تشغيل عشوائي",
                        tint = if (isShuffle) YouTubeRed else customTheme.textSecondary
                    )
                }
                IconButton(
                    onClick = onToggleLoop,
                    modifier = Modifier.testTag("queue_sheet_repeat_button")
                ) {
                    Icon(
                        imageVector = if (isLooping) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = if (isLooping) "إيقاف التكرار" else "تكرار",
                        tint = if (isLooping) YouTubeRed else customTheme.textSecondary
                    )
                }
            }

            HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

            FeatureHintBanner(
                hint = UsageHintType.QUEUE_REORDER_AND_NEXT,
                visible = showUsageHint,
                customTheme = customTheme,
                onDismiss = onDismissUsageHint,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("queue_sheet_list")
            ) {
                itemsIndexed(orderedQueue, key = { _, item -> item.id }) { _, itemSong ->
                    val isCurrent = itemSong.id == currentSong.id
                    val isDragging = draggedSongId == itemSong.id
                    QueueSongRow(
                        song = itemSong,
                        isCurrent = isCurrent,
                        isDragging = isDragging,
                        dragOffsetY = if (isDragging) dragOffsetY else 0f,
                        customTheme = customTheme,
                        onClick = {
                            if (isCurrent) {
                                onDismiss()
                            } else {
                                onSelectSong(itemSong)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.pointerInput(itemSong.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggedSongId = itemSong.id
                                    dragOffsetY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragEnd = {
                                    draggedSongId = null
                                    dragOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggedSongId = null
                                    dragOffsetY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetY += dragAmount.y
                                    var swapped = true
                                    while (swapped) {
                                        swapped = false
                                        val currentList = orderedQueue
                                        val currentIdx = currentList.indexOfFirst { it.id == itemSong.id }
                                        if (currentIdx == -1) break
                                        val visibleItems = listState.layoutInfo.visibleItemsInfo
                                        val currentInfo = visibleItems.firstOrNull { it.key == itemSong.id } ?: break
                                        val currentCenterY = currentInfo.offset + (currentInfo.size / 2f) + dragOffsetY

                                        if (dragOffsetY < 0f && currentIdx > 0) {
                                            val prevId = currentList[currentIdx - 1].id
                                            val prevInfo = visibleItems.firstOrNull { it.key == prevId }
                                            if (prevInfo != null && currentCenterY < prevInfo.offset + (prevInfo.size / 2f)) {
                                                val deltaOffset = (currentInfo.offset - prevInfo.offset).toFloat()
                                                val updated = currentList.toMutableList()
                                                val moved = updated.removeAt(currentIdx)
                                                updated.add(currentIdx - 1, moved)
                                                orderedQueue = updated
                                                dragOffsetY += deltaOffset
                                                onReorderQueue(currentIdx, currentIdx - 1)
                                                onDismissUsageHint()
                                                swapped = true
                                            }
                                        } else if (dragOffsetY > 0f && currentIdx < currentList.lastIndex) {
                                            val nextId = currentList[currentIdx + 1].id
                                            val nextInfo = visibleItems.firstOrNull { it.key == nextId }
                                            if (nextInfo != null && currentCenterY > nextInfo.offset + (nextInfo.size / 2f)) {
                                                val deltaOffset = (nextInfo.offset - currentInfo.offset).toFloat()
                                                val updated = currentList.toMutableList()
                                                val moved = updated.removeAt(currentIdx)
                                                updated.add(currentIdx + 1, moved)
                                                orderedQueue = updated
                                                dragOffsetY -= deltaOffset
                                                onReorderQueue(currentIdx, currentIdx + 1)
                                                onDismissUsageHint()
                                                swapped = true
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueSongRow(
    song: Song,
    isCurrent: Boolean,
    isDragging: Boolean,
    dragOffsetY: Float,
    customTheme: CustomThemePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeBlue = Color(0xFF1E88E5)
    val rowBg = when {
        isDragging -> customTheme.surfaceVariant
        isCurrent -> activeBlue.copy(alpha = if (customTheme.isDark) 0.18f else 0.10f)
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 1f else 0f)
            .graphicsLayer {
                translationY = dragOffsetY
                if (isDragging) {
                    scaleX = 1.02f
                    scaleY = 1.02f
                }
            }
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .then(
                if (isCurrent) {
                    Modifier.border(
                        width = 2.dp,
                        color = activeBlue,
                        shape = RoundedCornerShape(12.dp)
                    )
                } else {
                    Modifier
                }
            )
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .semantics { selected = isCurrent }
            .testTag("queue_sheet_item_${song.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.DragHandle,
            contentDescription = "اسحب لتغيير الترتيب",
            tint = if (isCurrent) activeBlue else customTheme.textSecondary,
            modifier = Modifier
                .size(20.dp)
                .testTag("queue_drag_handle_${song.id}")
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .width(116.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1E1E1E))
        ) {
            RealMediaThumbnail(
                uriString = RahmaCatalog.resolvedThumbnailUrl(song) ?: song.externalUrl,
                localFilePath = song.localFilePath,
                youtubeVideoId = song.youtubeVideoId,
                mediaType = song.mediaType,
                contentDescription = song.arabicTitle,
                targetWidthDp = 128,
                targetHeightDp = 72,
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(activeBlue)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "قيد التشغيل الآن",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            } else if (song.isCountdownPremierePending) {
                PremiereCardBadge(
                    premiereStartTimeMs = song.premiereStartTimeMs,
                    compact = true,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                )
            } else if (song.durationFormatted.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = song.durationFormatted,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (isCurrent) {
                Text(
                    text = "قيد التشغيل الآن",
                    color = activeBlue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("queue_current_badge_${song.id}")
                )
            }
            Text(
                text = song.arabicTitle,
                color = customTheme.textPrimary,
                fontSize = 13.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = RahmaCatalog.formatVideoSubtitle(song, includeHandle = false),
                color = customTheme.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Description & Metadata Bottom Sheet opened when tapping "...المزيد" below the video title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerDescriptionBottomSheet(
    song: Song,
    resolvedSourceLink: String?,
    customTheme: CustomThemePalette,
    onDismiss: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = customTheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.testTag("player_description_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الوصف والتفاصيل",
                    color = customTheme.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = customTheme.textPrimary)
                }
            }
            HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = song.arabicTitle,
                color = customTheme.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (song.description.isNotBlank()) {
                Text(
                    text = song.description,
                    color = customTheme.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("تاريخ النشر", color = customTheme.textSecondary, fontSize = 11.sp)
                    val sheetRelDate = RahmaCatalog.formatRelativePublishTime(
                        rawDate = song.publishDate,
                        fallbackYear = song.releaseYear
                    ).ifBlank { song.releaseYear.ifBlank { "غير متوفر" } }
                    Text(sheetRelDate, color = customTheme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("ألحان", color = customTheme.textSecondary, fontSize = 11.sp)
                    Text(song.composer, color = customTheme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("كلمات", color = customTheme.textSecondary, fontSize = 11.sp)
                    Text(song.lyricist, color = customTheme.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (!resolvedSourceLink.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    onClick = { onOpenExternalUrl(resolvedSourceLink) },
                    shape = RoundedCornerShape(12.dp),
                    color = customTheme.surfaceVariant,
                    border = BorderStroke(0.6.dp, customTheme.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, tint = YouTubeGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = resolvedSourceLink,
                            color = Color(0xFF1E88E5),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = Color(0xFF1E88E5), modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF220505), Color(0xFF1E1E1E), Color(0xFF151000))
                        )
                    )
                    .border(1.dp, YouTubeGold.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text("حقوق وتصميم وتطوير التطبيق", color = Color(0xFFB8C0CC), fontSize = 10.sp)
                        Text("✪Mister Ali", color = YouTubeGold, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    }
                    Text("Official Edition", color = YouTubeGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Dedicated Download Options Sheet opened from the Video Player Download button
 * (normal click when asking every time, or long-press anytime to re-select).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerDownloadFormatSheet(
    customTheme: CustomThemePalette,
    defaultDownloadType: String,
    downloadQuality: PreferredQuality = PreferredQuality.HIGH,
    audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
    availableQualityHeights: List<Int> = emptyList(),
    onDismiss: () -> Unit,
    onDownloadNow: () -> Unit = {},
    onConfirmDownloadWithOptions: ((DownloadType, PreferredQuality, AudioDownloadQuality, Boolean) -> Unit)? = null,
    onChangeDefaultDownloadType: (String) -> Unit,
    onChangeVideoQuality: (PreferredQuality) -> Unit = {},
    onChangeAudioQuality: (AudioDownloadQuality) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedType by remember(defaultDownloadType) {
        mutableStateOf(
            if (defaultDownloadType == "AUDIO_ONLY") DownloadType.AUDIO_ONLY else DownloadType.FULL_VIDEO
        )
    }
    val realHeights = remember(availableQualityHeights) {
        availableQualityHeights.filter { it >= 144 }.distinct().sortedDescending()
    }
    var selectedVideoQuality by remember(downloadQuality, realHeights) {
        mutableStateOf(
            if (realHeights.isEmpty() || downloadQuality == PreferredQuality.AUTO) {
                downloadQuality
            } else {
                val matchedH = realHeights.filter { it <= downloadQuality.maxHeightPx }.maxOrNull() ?: realHeights.minOrNull()
                com.example.ui.viewmodel.MainViewModel.preferredQualityForHeight(matchedH)
            }
        )
    }
    var selectedHeightPx by remember(downloadQuality, realHeights) {
        mutableStateOf(
            if (realHeights.isEmpty()) null
            else if (downloadQuality == PreferredQuality.AUTO && realHeights.size > 1) null
            else realHeights.filter { it <= downloadQuality.maxHeightPx }.maxOrNull() ?: realHeights.minOrNull()
        )
    }
    var selectedAudioQuality by remember(audioDownloadQuality) { mutableStateOf(audioDownloadQuality) }
    var rememberAlways by remember(defaultDownloadType) { mutableStateOf(defaultDownloadType != "ASK") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = customTheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(customTheme.textSecondary.copy(alpha = 0.35f))
            )
        },
        modifier = Modifier.testTag("download_format_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "خيارات التنزيل",
                        color = customTheme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "اختر الصيغة وجودة الفيديو والصوت",
                        color = YouTubeGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("download_format_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق",
                        tint = customTheme.textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "نوع التنزيل (فيديو أم صوت):",
                color = customTheme.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(
                    DownloadType.FULL_VIDEO to ("FULL_VIDEO" to "فيديو MP4"),
                    DownloadType.AUDIO_ONLY to ("AUDIO_ONLY" to "صوت M4A / MP3")
                ).forEach { (typeEnum, meta) ->
                    val (key, title) = meta
                    val isSelected = selectedType == typeEnum
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedType = typeEnum
                            if (rememberAlways) {
                                onChangeDefaultDownloadType(key)
                            }
                        },
                        label = {
                            Text(
                                text = title,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = YouTubeRed.copy(alpha = 0.2f),
                            selectedLabelColor = YouTubeRed,
                            selectedLeadingIconColor = YouTubeRed,
                            containerColor = customTheme.surfaceVariant,
                            labelColor = customTheme.textPrimary
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("download_type_option_$key")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "جودة الفيديو:",
                color = customTheme.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (realHeights.isNotEmpty()) {
                    if (realHeights.size > 1) {
                        val isAutoSel = selectedHeightPx == null
                        FilterChip(
                            selected = isAutoSel,
                            onClick = {
                                selectedHeightPx = null
                                selectedVideoQuality = PreferredQuality.AUTO
                                if (rememberAlways) {
                                    onChangeVideoQuality(PreferredQuality.AUTO)
                                }
                            },
                            label = {
                                Text(
                                    text = "تلقائي",
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isAutoSel) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = if (isAutoSel) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = YouTubeRed.copy(alpha = 0.2f),
                                selectedLabelColor = YouTubeRed,
                                selectedLeadingIconColor = YouTubeRed,
                                containerColor = customTheme.surfaceVariant,
                                labelColor = customTheme.textPrimary
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("download_sheet_video_quality_auto")
                        )
                    }
                    realHeights.forEach { heightPx ->
                        val isSelected = if (realHeights.size == 1) true else selectedHeightPx == heightPx
                        val mappedQ = com.example.ui.viewmodel.MainViewModel.preferredQualityForHeight(heightPx)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedHeightPx = heightPx
                                selectedVideoQuality = mappedQ
                                if (rememberAlways) {
                                    onChangeVideoQuality(mappedQ)
                                }
                            },
                            label = {
                                Text(
                                    text = com.example.data.remote.MediaStreamResolver.formatShortQualityBadge(heightPx),
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = YouTubeRed.copy(alpha = 0.2f),
                                selectedLabelColor = YouTubeRed,
                                selectedLeadingIconColor = YouTubeRed,
                                containerColor = customTheme.surfaceVariant,
                                labelColor = customTheme.textPrimary
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("download_sheet_video_quality_${heightPx}p")
                        )
                    }
                } else {
                    PreferredQuality.entries.forEach { quality ->
                        val isSelected = selectedVideoQuality == quality
                        val chipLabel = when (quality) {
                            PreferredQuality.AUTO -> "تلقائي"
                            PreferredQuality.HIGH -> "1080p"
                            PreferredQuality.MEDIUM -> "720p"
                            PreferredQuality.STANDARD_480 -> "480p"
                            PreferredQuality.LOW_360 -> "360p"
                            PreferredQuality.DATA_SAVER -> "توفير 360p"
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedVideoQuality = quality
                                if (rememberAlways) {
                                    onChangeVideoQuality(quality)
                                }
                            },
                            label = {
                                Text(
                                    text = chipLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = YouTubeRed.copy(alpha = 0.2f),
                                selectedLabelColor = YouTubeRed,
                                selectedLeadingIconColor = YouTubeRed,
                                containerColor = customTheme.surfaceVariant,
                                labelColor = customTheme.textPrimary
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("download_sheet_video_quality_${quality.name.lowercase()}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "جودة الصوت:",
                color = customTheme.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AudioDownloadQuality.entries.forEach { audioQ ->
                    val isSelected = selectedAudioQuality == audioQ
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedAudioQuality = audioQ
                            if (rememberAlways) {
                                onChangeAudioQuality(audioQ)
                            }
                        },
                        label = {
                            Text(
                                text = audioQ.shortLabel,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = YouTubeGold.copy(alpha = 0.2f),
                            selectedLabelColor = YouTubeGold,
                            selectedLeadingIconColor = YouTubeGold,
                            containerColor = customTheme.surfaceVariant,
                            labelColor = customTheme.textPrimary
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("download_sheet_audio_quality_${audioQ.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        val next = !rememberAlways
                        rememberAlways = next
                        val storedKey = if (next) {
                            if (selectedType == DownloadType.AUDIO_ONLY) "AUDIO_ONLY" else "FULL_VIDEO"
                        } else {
                            "ASK"
                        }
                        onChangeDefaultDownloadType(storedKey)
                        if (next) {
                            onChangeVideoQuality(selectedVideoQuality)
                            onChangeAudioQuality(selectedAudioQuality)
                        }
                    }
                    .padding(vertical = 4.dp)
                    .testTag("download_format_sheet_remember_checkbox"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = rememberAlways,
                    onCheckedChange = { checked ->
                        rememberAlways = checked
                        val storedKey = if (checked) {
                            if (selectedType == DownloadType.AUDIO_ONLY) "AUDIO_ONLY" else "FULL_VIDEO"
                        } else {
                            "ASK"
                        }
                        onChangeDefaultDownloadType(storedKey)
                        if (checked) {
                            onChangeVideoQuality(selectedVideoQuality)
                            onChangeAudioQuality(selectedAudioQuality)
                        }
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = YouTubeRed,
                        uncheckedColor = customTheme.textSecondary,
                        checkmarkColor = Color.White
                    )
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تذكر الاختيار دائماً",
                        color = customTheme.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "يمكنك تغييره من الإعدادات أو بالضغط المطول على زر التنزيل في المشغل",
                        color = customTheme.textSecondary,
                        fontSize = 10.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            val dlFormatLabel = if (selectedType == DownloadType.AUDIO_ONLY) {
                "تنزيل صوت (${selectedAudioQuality.shortLabel})"
            } else {
                "تنزيل فيديو (${selectedVideoQuality.titleArabic})"
            }
            Button(
                onClick = {
                    val storedKey = if (rememberAlways) {
                        if (selectedType == DownloadType.AUDIO_ONLY) "AUDIO_ONLY" else "FULL_VIDEO"
                    } else {
                        "ASK"
                    }
                    onChangeDefaultDownloadType(storedKey)
                    if (rememberAlways) {
                        onChangeVideoQuality(selectedVideoQuality)
                        onChangeAudioQuality(selectedAudioQuality)
                    }
                    onDismiss()
                    if (onConfirmDownloadWithOptions != null) {
                        onConfirmDownloadWithOptions(
                            selectedType,
                            selectedVideoQuality,
                            selectedAudioQuality,
                            rememberAlways
                        )
                    } else {
                        onDownloadNow()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("download_format_sheet_download_now_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = dlFormatLabel,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

/**
 * Dedicated Play Next / Shuffle / Repeat One / Off Sheet opened from the `•••` Extra Tools menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerPlayNextSheet(
    customTheme: CustomThemePalette,
    isLooping: Boolean,
    isShuffle: Boolean,
    isAutoPlayNext: Boolean,
    onDismiss: () -> Unit,
    onToggleLoop: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSelectPlayNextMode: () -> Unit,
    onDisableRepeatAndAutoNext: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = customTheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(customTheme.textSecondary.copy(alpha = 0.35f))
            )
        },
        modifier = Modifier.testTag("player_loop_menu")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "التشغيل التالي والتكرار",
                        color = customTheme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "يتم تذكر وضع التشغيل تلقائياً دائماً ✓",
                        color = YouTubeGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("play_next_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق",
                        tint = customTheme.textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)
            Spacer(modifier = Modifier.height(12.dp))

            val isSequentialPlayNext = !isLooping && !isShuffle && isAutoPlayNext
            val isShuffleActive = isShuffle && !isLooping
            val isAllOff = !isLooping && !isShuffle && !isAutoPlayNext

            PlayNextModeRow(
                icon = Icons.Default.SkipNext,
                label = "تشغيل التالي",
                subtitle = "الانتقال تلقائياً إلى المقطع التالي",
                selected = isSequentialPlayNext,
                customTheme = customTheme,
                testTag = "loop_option_play_next",
                onClick = onSelectPlayNextMode
            )
            Spacer(modifier = Modifier.height(8.dp))
            PlayNextModeRow(
                icon = Icons.Default.Shuffle,
                label = "تشغيل عشوائي",
                subtitle = "تبديل عشوائي للمقاطع القادمة",
                selected = isShuffleActive,
                customTheme = customTheme,
                testTag = "loop_option_shuffle",
                onClick = onToggleShuffle
            )
            Spacer(modifier = Modifier.height(8.dp))
            PlayNextModeRow(
                icon = Icons.Default.RepeatOne,
                label = "تكرار المقطع الحالي",
                subtitle = "إعادة تشغيل هذا المقطع باستمرار",
                selected = isLooping,
                customTheme = customTheme,
                testTag = "loop_option_repeat_one",
                onClick = onToggleLoop
            )
            Spacer(modifier = Modifier.height(8.dp))
            PlayNextModeRow(
                icon = Icons.Default.Repeat,
                label = "إيقاف التكرار والتشغيل التلقائي",
                subtitle = "التوقف بعد انتهاء المقطع الحالي",
                selected = isAllOff,
                customTheme = customTheme,
                testTag = "loop_option_off",
                onClick = onDisableRepeatAndAutoNext
            )
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

/**
 * Dedicated Voice Effect & Playback Speed Sheet opened from `•••` Extra Tools or Video Settings.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun PlayerSpeedVoiceSheet(
    customTheme: CustomThemePalette,
    playbackSpeed: Float,
    voiceEffect: AudioVoiceEffect,
    onDismiss: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSelectVoiceEffect: (AudioVoiceEffect) -> Unit,
    voiceToneSlider: Float = AudioVoiceEffect.DEFAULT_TONE_SLIDER,
    echoStrengthPercent: Int = AudioVoiceEffect.DEFAULT_ECHO_STRENGTH,
    echoSpacePercent: Int = AudioVoiceEffect.DEFAULT_ECHO_SPACE,
    onUpdateVoiceToneSlider: (Float) -> Unit = {},
    onResetVoiceToneSlider: () -> Unit = {},
    onUpdateEchoSettings: (Int, Int) -> Unit = { _, _ -> },
    onResetEchoSettings: () -> Unit = {},
    volumeBoostEnabled: Boolean = false,
    volumeBoostPercent: Int = 0,
    audioFrequencyPercent: Int = 0,
    volumeBoostScope: VolumeBoostScope = VolumeBoostScope.APP_ONLY,
    onUpdateVolumeBoost: (Boolean, Int, Int, VolumeBoostScope) -> Unit = { _, _, _, _ -> },
    onResetVolumeBoost: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    var showToneSliderPanel by remember { mutableStateOf(false) }
    var showEchoControlsPanel by remember { mutableStateOf(false) }
    val clampedTone = AudioVoiceEffect.clampToneSlider(voiceToneSlider)
    val (computedTonePitch, computedToneSpeed) = remember(clampedTone) {
        AudioVoiceEffect.computeTonePitchAndSpeed(clampedTone)
    }
    val clampedEchoStrength = AudioVoiceEffect.clampEchoPercent(echoStrengthPercent)
    val clampedEchoSpace = AudioVoiceEffect.clampEchoPercent(echoSpacePercent)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = customTheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(customTheme.textSecondary.copy(alpha = 0.35f))
            )
        },
        modifier = Modifier.testTag("speed_voice_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "نوع الصوت والسرعة ورفع الصوت",
                        color = customTheme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "يتم حفظ جميع اختيارات الصوت والسرعة دائماً ✓",
                        color = YouTubeGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = "${String.format("%.2f", playbackSpeed)}x",
                    color = YouTubeGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("player_speed_value_label")
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("speed_voice_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق",
                        tint = customTheme.textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "نوع الصوت:",
                    color = customTheme.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "اضغط مطولاً على النبرة أو الصدى للتخصيص",
                    color = customTheme.textSecondary,
                    fontSize = 10.5.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            // 3 compact Voice Buttons: Normal, merged Tone (Deep ↔ High Pitch), and Echo
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // 1. Normal Voice
                val isNormalSelected = voiceEffect == AudioVoiceEffect.NORMAL
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isNormalSelected) YouTubeRed.copy(alpha = 0.2f) else customTheme.surfaceVariant,
                    border = BorderStroke(
                        width = if (isNormalSelected) 1.4.dp else 0.7.dp,
                        color = if (isNormalSelected) YouTubeRed else customTheme.border
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectVoiceEffect(AudioVoiceEffect.NORMAL) }
                        .testTag("voice_effect_option_NORMAL")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = if (isNormalSelected) YouTubeRed else customTheme.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "طبيعية",
                            color = if (isNormalSelected) YouTubeRed else customTheme.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 2. Merged Tone Button (Deep ↔ High Pitch) — Long-press reveals center-zero slider
                val isToneSelected = voiceEffect.isToneEffect || showToneSliderPanel
                val toneButtonLabel = when {
                    clampedTone > 0.02f -> "رفيعة +${(clampedTone * 100).toInt()}%"
                    clampedTone < -0.02f -> "عميقة ${(clampedTone * 100).toInt()}%"
                    else -> "النبرة"
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isToneSelected) YouTubeRed.copy(alpha = 0.2f) else customTheme.surfaceVariant,
                    border = BorderStroke(
                        width = if (isToneSelected) 1.4.dp else 0.7.dp,
                        color = if (isToneSelected) YouTubeRed else customTheme.border
                    ),
                    modifier = Modifier
                        .weight(1.25f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = {
                                if (kotlin.math.abs(clampedTone) <= 0.02f) {
                                    showToneSliderPanel = true
                                    showEchoControlsPanel = false
                                } else {
                                    onSelectVoiceEffect(AudioVoiceEffect.toneEffectForSlider(clampedTone))
                                }
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showToneSliderPanel = !showToneSliderPanel
                                if (showToneSliderPanel) showEchoControlsPanel = false
                            }
                        )
                        .testTag("voice_effect_option_TONE")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = if (isToneSelected) YouTubeRed else customTheme.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = toneButtonLabel,
                            color = if (isToneSelected) YouTubeRed else customTheme.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 3. Echo Button — Long-press reveals Echo Strength & Space Dimensions sliders
                val isEchoSelected = voiceEffect == AudioVoiceEffect.ECHO || showEchoControlsPanel
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isEchoSelected) YouTubeRed.copy(alpha = 0.2f) else customTheme.surfaceVariant,
                    border = BorderStroke(
                        width = if (isEchoSelected) 1.4.dp else 0.7.dp,
                        color = if (isEchoSelected) YouTubeRed else customTheme.border
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = { onSelectVoiceEffect(AudioVoiceEffect.ECHO) },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showEchoControlsPanel = !showEchoControlsPanel
                                if (showEchoControlsPanel) showToneSliderPanel = false
                            }
                        )
                        .testTag("voice_effect_option_ECHO")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = if (isEchoSelected) YouTubeRed else customTheme.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "صدى",
                            color = if (isEchoSelected) YouTubeRed else customTheme.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Long-press expanded Center-Zero Tone Slider Card (Deep Left ↔ Center ↔ High Right)
            AnimatedVisibility(
                visible = showToneSliderPanel,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = customTheme.surfaceVariant.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, YouTubeRed.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("voice_tone_slider_panel")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    clampedTone > 0.02f -> "نبرة رفيعة + تسريع"
                                    clampedTone < -0.02f -> "نبرة عميقة + إبطاء"
                                    else -> "المنتصف (صوت طبيعي)"
                                },
                                color = customTheme.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("voice_tone_status_label")
                            )
                            Text(
                                text = "النبرة ${String.format("%.2f", computedTonePitch)}x • السرعة ${String.format("%.2f", computedToneSpeed)}x",
                                color = YouTubeGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("voice_tone_readout_label")
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Force LTR so dragging RIGHT / (+) increases high pitch + speed and LEFT / (-) deepens pitch + slows speed
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                VoiceSliderFineStepButton(
                                    isIncrement = false,
                                    enabled = clampedTone > -1f + 0.001f,
                                    contentDescription = "تقليل النبرة والسرعة",
                                    testTag = "voice_tone_minus_button",
                                    customTheme = customTheme,
                                    onClick = {
                                        onUpdateVoiceToneSlider(AudioVoiceEffect.stepToneSlider(clampedTone, -1))
                                    }
                                )
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Center zero tick marker
                                    Box(
                                        modifier = Modifier
                                            .size(width = 2.dp, height = 16.dp)
                                            .clip(RoundedCornerShape(1.dp))
                                            .background(YouTubeGold.copy(alpha = 0.85f))
                                    )
                                    Slider(
                                        value = clampedTone,
                                        onValueChange = { raw ->
                                            onUpdateVoiceToneSlider(raw)
                                        },
                                        valueRange = -1f..1f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = YouTubeRed,
                                            activeTrackColor = YouTubeRed.copy(alpha = 0.65f),
                                            inactiveTrackColor = customTheme.border
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("voice_tone_slider")
                                    )
                                }
                                VoiceSliderFineStepButton(
                                    isIncrement = true,
                                    enabled = clampedTone < 1f - 0.001f,
                                    contentDescription = "زيادة النبرة والسرعة",
                                    testTag = "voice_tone_plus_button",
                                    customTheme = customTheme,
                                    onClick = {
                                        onUpdateVoiceToneSlider(AudioVoiceEffect.stepToneSlider(clampedTone, +1))
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "◀ عميقة وأبطأ",
                                    color = if (clampedTone < -0.02f) YouTubeRed else customTheme.textSecondary,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (clampedTone < -0.02f) FontWeight.Bold else FontWeight.Normal
                                )
                                Text(
                                    text = "المنتصف",
                                    color = if (kotlin.math.abs(clampedTone) <= 0.02f) YouTubeGold else customTheme.textSecondary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "رفيعة وأسرع ▶",
                                    color = if (clampedTone > 0.02f) YouTubeRed else customTheme.textSecondary,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (clampedTone > 0.02f) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onResetVoiceToneSlider,
                            border = BorderStroke(0.9.dp, customTheme.border),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("voice_tone_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = null,
                                tint = customTheme.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "إعادة ضبط",
                                color = customTheme.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Long-press expanded Echo Controls Card (Echo Strength + Space Dimensions + Reset)
            AnimatedVisibility(
                visible = showEchoControlsPanel,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val spaceLabel = when {
                    clampedEchoSpace < 25 -> "غرفة صغيرة"
                    clampedEchoSpace < 50 -> "غرفة متوسطة"
                    clampedEchoSpace < 75 -> "قاعة واسعة"
                    else -> "قاعة ضخمة"
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = customTheme.surfaceVariant.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, YouTubeRed.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("echo_controls_panel")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        // Echo Strength Slider
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "قوة الصدى",
                                color = customTheme.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$clampedEchoStrength%",
                                color = YouTubeGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("echo_strength_value_label")
                            )
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                VoiceSliderFineStepButton(
                                    isIncrement = false,
                                    enabled = clampedEchoStrength > 0,
                                    contentDescription = "تقليل قوة الصدى",
                                    testTag = "echo_strength_minus_button",
                                    customTheme = customTheme,
                                    onClick = {
                                        onUpdateEchoSettings(
                                            AudioVoiceEffect.stepEchoPercent(clampedEchoStrength, -1),
                                            clampedEchoSpace
                                        )
                                    }
                                )
                                Slider(
                                    value = clampedEchoStrength.toFloat(),
                                    onValueChange = { v ->
                                        onUpdateEchoSettings(v.toInt().coerceIn(0, 100), clampedEchoSpace)
                                    },
                                    valueRange = 0f..100f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = YouTubeRed,
                                        activeTrackColor = YouTubeRed,
                                        inactiveTrackColor = customTheme.border
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("echo_strength_slider")
                                )
                                VoiceSliderFineStepButton(
                                    isIncrement = true,
                                    enabled = clampedEchoStrength < 100,
                                    contentDescription = "زيادة قوة الصدى",
                                    testTag = "echo_strength_plus_button",
                                    customTheme = customTheme,
                                    onClick = {
                                        onUpdateEchoSettings(
                                            AudioVoiceEffect.stepEchoPercent(clampedEchoStrength, +1),
                                            clampedEchoSpace
                                        )
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Room / Space Dimensions Slider
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "أبعاد المكان",
                                color = customTheme.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$spaceLabel ($clampedEchoSpace%)",
                                color = YouTubeGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("echo_space_value_label")
                            )
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                VoiceSliderFineStepButton(
                                    isIncrement = false,
                                    enabled = clampedEchoSpace > 0,
                                    contentDescription = "تقليل أبعاد المكان",
                                    testTag = "echo_space_minus_button",
                                    customTheme = customTheme,
                                    onClick = {
                                        onUpdateEchoSettings(
                                            clampedEchoStrength,
                                            AudioVoiceEffect.stepEchoPercent(clampedEchoSpace, -1)
                                        )
                                    }
                                )
                                Slider(
                                    value = clampedEchoSpace.toFloat(),
                                    onValueChange = { v ->
                                        onUpdateEchoSettings(clampedEchoStrength, v.toInt().coerceIn(0, 100))
                                    },
                                    valueRange = 0f..100f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = YouTubeRed,
                                        activeTrackColor = YouTubeRed,
                                        inactiveTrackColor = customTheme.border
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("echo_space_slider")
                                )
                                VoiceSliderFineStepButton(
                                    isIncrement = true,
                                    enabled = clampedEchoSpace < 100,
                                    contentDescription = "زيادة أبعاد المكان",
                                    testTag = "echo_space_plus_button",
                                    customTheme = customTheme,
                                    onClick = {
                                        onUpdateEchoSettings(
                                            clampedEchoStrength,
                                            AudioVoiceEffect.stepEchoPercent(clampedEchoSpace, +1)
                                        )
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onResetEchoSettings,
                            border = BorderStroke(0.9.dp, customTheme.border),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("echo_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = null,
                                tint = customTheme.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "إعادة ضبط",
                                color = customTheme.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "سرعة التشغيل:",
                color = customTheme.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))

            Slider(
                value = playbackSpeed.coerceIn(0.25f, 3.0f),
                onValueChange = { raw ->
                    val snapped = (Math.round(raw * 20f) / 20f).coerceIn(0.25f, 3.0f)
                    onSetPlaybackSpeed(snapped)
                },
                valueRange = 0.25f..3.0f,
                colors = SliderDefaults.colors(
                    thumbColor = YouTubeRed,
                    activeTrackColor = YouTubeRed,
                    inactiveTrackColor = customTheme.border
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_speed_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("0.25x", color = customTheme.textSecondary, fontSize = 10.sp)
                Text("1.0x", color = customTheme.textSecondary, fontSize = 10.sp)
                Text("2.0x", color = customTheme.textSecondary, fontSize = 10.sp)
                Text("3.0x", color = customTheme.textSecondary, fontSize = 10.sp)
            }

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f).forEach { preset ->
                    val selected = kotlin.math.abs(playbackSpeed - preset) < 0.03f
                    FilterChip(
                        selected = selected,
                        onClick = { onSetPlaybackSpeed(preset) },
                        label = {
                            Text(
                                text = "${preset}x",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = YouTubeRed,
                            selectedLabelColor = Color.White,
                            containerColor = customTheme.surfaceVariant,
                            labelColor = customTheme.textPrimary
                        ),
                        modifier = Modifier.testTag("speed_preset_$preset")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)
            Spacer(modifier = Modifier.height(12.dp))

            // Volume Boost & Audio Frequency section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(customTheme.surfaceVariant.copy(alpha = 0.7f))
                    .clickable {
                        onUpdateVolumeBoost(
                            !volumeBoostEnabled,
                            volumeBoostPercent,
                            audioFrequencyPercent,
                            volumeBoostScope
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = if (volumeBoostEnabled) YouTubeRed else customTheme.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "رفع مستوى الصوت وتردد الصوت",
                            color = customTheme.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (volumeBoostEnabled) {
                                "مفعّل • زيادة +${volumeBoostPercent}% • ${volumeBoostScope.titleArabic}"
                            } else {
                                "قم بالتشغيل لإظهار شريط زيادة الصوت والتردد"
                            },
                            color = if (volumeBoostEnabled) YouTubeGold else customTheme.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = volumeBoostEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateVolumeBoost(
                            enabled,
                            volumeBoostPercent,
                            audioFrequencyPercent,
                            volumeBoostScope
                        )
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = YouTubeRed
                    ),
                    modifier = Modifier.testTag("volume_boost_toggle")
                )
            }

            if (volumeBoostEnabled) {
                Spacer(modifier = Modifier.height(12.dp))

                // Volume Boost Slider (applies immediately while dragging)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "زيادة مستوى الصوت:",
                        color = customTheme.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "+${volumeBoostPercent}%",
                        color = YouTubeRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.testTag("volume_boost_percent_label")
                    )
                }
                Slider(
                    value = volumeBoostPercent.coerceIn(0, 100).toFloat(),
                    onValueChange = { raw ->
                        val nextBoost = raw.toInt().coerceIn(0, 100)
                        onUpdateVolumeBoost(true, nextBoost, audioFrequencyPercent, volumeBoostScope)
                    },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = YouTubeRed,
                        activeTrackColor = YouTubeRed,
                        inactiveTrackColor = customTheme.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("volume_boost_slider")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("0% (عادي)", color = customTheme.textSecondary, fontSize = 10.sp)
                    Text("+50%", color = customTheme.textSecondary, fontSize = 10.sp)
                    Text("+100% (أقصى رفع)", color = customTheme.textSecondary, fontSize = 10.sp)
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Audio Frequency Slider (applies immediately while dragging)
                val freqLabel = when {
                    audioFrequencyPercent > 0 -> "+${audioFrequencyPercent}% (حدة عالية)"
                    audioFrequencyPercent < 0 -> "${audioFrequencyPercent}% (بيس عميق)"
                    else -> "0% (متوازن)"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تردد الصوت:",
                        color = customTheme.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = freqLabel,
                        color = YouTubeGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("audio_frequency_label")
                    )
                }
                Slider(
                    value = audioFrequencyPercent.coerceIn(-100, 100).toFloat(),
                    onValueChange = { raw ->
                        val nextFreq = raw.toInt().coerceIn(-100, 100)
                        onUpdateVolumeBoost(true, volumeBoostPercent, nextFreq, volumeBoostScope)
                    },
                    valueRange = -100f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = YouTubeGold,
                        activeTrackColor = YouTubeGold,
                        inactiveTrackColor = customTheme.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_frequency_slider")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("بيس منخفض", color = customTheme.textSecondary, fontSize = 10.sp)
                    Text("متوازن", color = customTheme.textSecondary, fontSize = 10.sp)
                    Text("تردد حاد", color = customTheme.textSecondary, fontSize = 10.sp)
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Reset to default button
                OutlinedButton(
                    onClick = onResetVolumeBoost,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, customTheme.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("volume_boost_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = null,
                        tint = customTheme.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "إعادة التعيين إلى الإعداد الافتراضي",
                        color = customTheme.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Scope selection: App Only vs System Wide
                Text(
                    text = "نطاق تطبيق رفع الصوت:",
                    color = customTheme.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VolumeBoostScope.entries.forEach { scopeOption ->
                        val selected = volumeBoostScope == scopeOption
                        val tag = if (scopeOption == VolumeBoostScope.APP_ONLY) {
                            "volume_boost_scope_app_only"
                        } else {
                            "volume_boost_scope_system_wide"
                        }
                        OutlinedButton(
                            onClick = {
                                onUpdateVolumeBoost(true, volumeBoostPercent, audioFrequencyPercent, scopeOption)
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) YouTubeRed.copy(alpha = 0.18f) else customTheme.surfaceVariant,
                                contentColor = if (selected) YouTubeRed else customTheme.textPrimary
                            ),
                            border = BorderStroke(
                                width = if (selected) 1.4.dp else 0.7.dp,
                                color = if (selected) YouTubeRed else customTheme.border
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag(tag)
                        ) {
                            Text(
                                text = scopeOption.titleArabic,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (volumeBoostScope == VolumeBoostScope.SYSTEM_WIDE) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "يظهر إشعار دائم في شريط الإشعارات يحتوي على شريط تحكم وزر إعادة تعيين وزر إيقاف.",
                        color = customTheme.textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun PlayNextModeRow(
    icon: ImageVector,
    label: String,
    subtitle: String,
    selected: Boolean,
    customTheme: CustomThemePalette,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) YouTubeRed.copy(alpha = 0.14f) else customTheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.6.dp,
            color = if (selected) YouTubeRed else customTheme.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) YouTubeRed else YouTubeGold,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = if (selected) YouTubeRed else customTheme.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    color = customTheme.textSecondary,
                    fontSize = 11.sp
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "محدد",
                    tint = YouTubeRed,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Modal Bottom Sheet for synchronized Lyrics opened from Video Overlay CC or Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerLyricsBottomSheet(
    song: Song,
    currentPositionSeconds: Int,
    durationSeconds: Int,
    customTheme: CustomThemePalette,
    showInVideoCaptions: Boolean = false,
    onToggleInVideoCaptions: ((Boolean) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSeekTo: (Int) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardManager = LocalClipboardManager.current
    var lyricsFontSizeSp by remember { mutableIntStateOf(16) }
    var lyricsCopied by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = customTheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.testTag("lyrics_container_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "كلمات: «${song.arabicTitle}»",
                        color = customTheme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${RahmaCatalog.displayChannelName(song)} • كلمات: ${song.lyricist}",
                        color = customTheme.textSecondary,
                        fontSize = 11.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = customTheme.textPrimary)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(song.lyrics))
                        lyricsCopied = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (lyricsCopied) Color(0xFF2E7D32) else customTheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                ) {
                    Icon(
                        imageVector = if (lyricsCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = null,
                        tint = if (lyricsCopied) Color.White else customTheme.textPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (lyricsCopied) "تم النسخ ✓" else "نسخ الكلمات",
                        color = if (lyricsCopied) Color.White else customTheme.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(customTheme.surfaceVariant)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    IconButton(onClick = { if (lyricsFontSizeSp > 12) lyricsFontSizeSp -= 2 }) {
                        Text("A-", color = customTheme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("$lyricsFontSizeSp", color = customTheme.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { if (lyricsFontSizeSp < 26) lyricsFontSizeSp += 2 }) {
                        Text("A+", color = customTheme.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (onToggleInVideoCaptions != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    onClick = { onToggleInVideoCaptions(!showInVideoCaptions) },
                    shape = RoundedCornerShape(12.dp),
                    color = customTheme.surfaceVariant,
                    border = BorderStroke(0.6.dp, customTheme.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("lyrics_in_video_captions_toggle_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Subtitles,
                                contentDescription = null,
                                tint = if (showInVideoCaptions) YouTubeGold else customTheme.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "عرض الكلمات والترجمة داخل الفيديو",
                                color = customTheme.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Switch(
                            checked = showInVideoCaptions,
                            onCheckedChange = onToggleInVideoCaptions,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = YouTubeRed
                            ),
                            modifier = Modifier.testTag("lyrics_in_video_captions_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    runCatching {
                        val intent = Intent(Settings.ACTION_CAPTIONING_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.8.dp, customTheme.border),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("open_system_caption_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = YouTubeGold,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "إعدادات التسميات التوضيحية في الجهاز",
                    color = customTheme.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            val lines = song.lyrics.lines().filter { it.isNotBlank() }
            if (lines.isEmpty()) {
                Text(
                    text = "لا تتوفر كلمات مضافة لهذا المقطع حالياً.",
                    color = customTheme.textSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                val activeLineIndex = if (durationSeconds > 0) {
                    val lineDuration = (durationSeconds.toFloat() / lines.size).coerceAtLeast(4f)
                    (currentPositionSeconds / lineDuration.toInt()).coerceIn(0, lines.size - 1)
                } else 0
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    lines.forEachIndexed { index, line ->
                        val isActive = index == activeLineIndex
                        val lineTargetSeconds = (index * (durationSeconds.toFloat() / lines.size)).toInt()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isActive) Color(0x22FF0033) else Color.Transparent)
                                .clickable { onSeekTo(lineTargetSeconds) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = line,
                                color = if (isActive) customTheme.textPrimary else customTheme.textPrimary.copy(alpha = 0.78f),
                                fontSize = lyricsFontSizeSp.sp,
                                fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Normal,
                                lineHeight = (lyricsFontSizeSp + 10).sp
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

/**
 * Caption / Subtitles (CC) language selector bottom sheet for real YouTube timed captions
 * with fallback to synced song lyrics or turning captions off.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerCaptionsPickerBottomSheet(
    customTheme: CustomThemePalette,
    captionsEnabled: Boolean,
    availableTracks: List<CaptionTrackInfo>,
    selectedTrack: CaptionTrackInfo?,
    isLoading: Boolean = false,
    onDisableCaptions: () -> Unit,
    onSelectTrack: (CaptionTrackInfo?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = customTheme.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.testTag("player_captions_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Subtitles,
                        contentDescription = null,
                        tint = YouTubeRed,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "الترجمة (CC)",
                        color = customTheme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (isLoading) {
                    Text(
                        text = "جارٍ التحميل...",
                        color = customTheme.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            HorizontalDivider(color = customTheme.border, thickness = 0.5.dp)

            // Disable captions option
            CaptionOptionRow(
                label = "إيقاف الترجمة",
                subtitle = null,
                isSelected = !captionsEnabled,
                customTheme = customTheme,
                tag = "captions_sheet_toggle_off",
                onClick = onDisableCaptions
            )

            // Real YouTube caption tracks
            if (availableTracks.isNotEmpty()) {
                Text(
                    text = "ترجمات يوتيوب المتوفرة (${availableTracks.size})",
                    color = customTheme.textSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
                availableTracks.forEachIndexed { idx, track ->
                    val isSelected = captionsEnabled && selectedTrack?.trackKey == track.trackKey
                    CaptionOptionRow(
                        label = track.displayName,
                        subtitle = if (track.isAutoGenerated) "ترجمة يوتيوب التلقائية" else "ترجمة يوتيوب الرسمية",
                        isSelected = isSelected,
                        customTheme = customTheme,
                        tag = "caption_track_option_${track.languageCode}_$idx",
                        onClick = { onSelectTrack(track) }
                    )
                }
            } else if (!isLoading) {
                Text(
                    text = "لا تتوفر ترجمة CC لهذا المقطع على يوتيوب حالياً.",
                    color = customTheme.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            HorizontalDivider(color = customTheme.border, thickness = 0.5.dp)

            // Lyrics fallback option
            CaptionOptionRow(
                label = "كلمات المقطع المتزامنة",
                subtitle = "عرض كلمات الأغنية أو القصيدة على الفيديو",
                isSelected = captionsEnabled && selectedTrack == null,
                customTheme = customTheme,
                tag = "caption_track_lyrics_fallback",
                onClick = { onSelectTrack(null) }
            )

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun CaptionOptionRow(
    label: String,
    subtitle: String?,
    isSelected: Boolean,
    customTheme: CustomThemePalette,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) YouTubeRed.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = if (isSelected) YouTubeRed else customTheme.textPrimary,
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = customTheme.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "محدد",
                tint = YouTubeRed,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun VoiceSliderFineStepButton(
    isIncrement: Boolean,
    enabled: Boolean,
    contentDescription: String,
    testTag: String,
    customTheme: com.example.ui.theme.CustomThemePalette,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) customTheme.surface else customTheme.surface.copy(alpha = 0.45f)
                )
                .border(
                    width = 1.dp,
                    color = if (enabled) YouTubeRed.copy(alpha = 0.55f) else customTheme.border.copy(alpha = 0.5f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isIncrement) Icons.Default.Add else Icons.Default.Remove,
                contentDescription = contentDescription,
                tint = if (enabled) customTheme.textPrimary else customTheme.textSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}


