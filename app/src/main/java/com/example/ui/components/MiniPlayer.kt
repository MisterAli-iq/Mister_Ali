package com.example.ui.components

import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil.compose.AsyncImage
import com.example.R
import com.example.data.RahmaCatalog
import com.example.model.Song
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import com.example.ui.viewmodel.PlaybackProgressUiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
fun MiniPlayer(
    song: Song,
    isPlaying: Boolean,
    currentPositionSeconds: Int,
    durationSeconds: Int,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    bufferedFraction: Float = 0f,
    exoPlayer: Player? = null,
    showLiveVideoSurface: Boolean = false,
    onDragExpandDelta: ((Float) -> Unit)? = null,
    onDragExpandEnd: ((Boolean) -> Unit)? = null,
    playbackProgressFlow: StateFlow<PlaybackProgressUiState>? = null,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val accentBlue = if (customTheme.isDark) SkyBlueLight else SkyBlue
    val progress = if (durationSeconds > 0) {
        currentPositionSeconds.toFloat() / durationSeconds.toFloat()
    } else 0f
    val coroutineScope = rememberCoroutineScope()
    val standaloneDragOffsetY = remember { Animatable(0f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                if (onDragExpandDelta == null) {
                    translationY = standaloneDragOffsetY.value
                }
            }
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            .background(customTheme.surface)
            .dragUpToExpand(
                enabled = true,
                onDragDelta = { deltaY ->
                    if (onDragExpandDelta != null) {
                        onDragExpandDelta(deltaY)
                    } else {
                        coroutineScope.launch {
                            standaloneDragOffsetY.snapTo((standaloneDragOffsetY.value + deltaY).coerceAtMost(0f))
                        }
                    }
                },
                onDragEnd = { shouldExpand ->
                    if (onDragExpandEnd != null) {
                        onDragExpandEnd(shouldExpand)
                    } else if (shouldExpand) {
                        onExpand()
                        coroutineScope.launch { standaloneDragOffsetY.snapTo(0f) }
                    } else {
                        coroutineScope.launch {
                            standaloneDragOffsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = 480,
                                    easing = FastOutSlowInEasing
                                )
                            )
                        }
                    }
                }
            )
            .clickable { onExpand() }
            .testTag("mini_player_bar")
    ) {
        MiniPlayerVisualContent(
            song = song,
            isPlaying = isPlaying,
            progress = progress,
            bufferedFraction = bufferedFraction,
            accentBlue = accentBlue,
            exoPlayer = exoPlayer,
            showLiveVideoSurface = showLiveVideoSurface,
            onTogglePlayPause = onTogglePlayPause,
            onClose = onClose,
            isInteractive = true,
            playbackProgressFlow = playbackProgressFlow
        )
    }
}

@Composable
fun MiniPlayerDockPreview(
    song: Song,
    isPlaying: Boolean,
    currentPositionSeconds: Int,
    durationSeconds: Int,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val accentBlue = if (customTheme.isDark) SkyBlueLight else SkyBlue
    val progress = if (durationSeconds > 0) {
        currentPositionSeconds.toFloat() / durationSeconds.toFloat()
    } else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            .background(customTheme.surface)
    ) {
        MiniPlayerVisualContent(
            song = song,
            isPlaying = isPlaying,
            progress = progress,
            accentBlue = accentBlue,
            exoPlayer = null,
            showLiveVideoSurface = false,
            onTogglePlayPause = {},
            onClose = {},
            isInteractive = false
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MiniPlayerVisualContent(
    song: Song,
    isPlaying: Boolean,
    progress: Float,
    accentBlue: Color,
    exoPlayer: Player?,
    showLiveVideoSurface: Boolean,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    isInteractive: Boolean,
    bufferedFraction: Float = 0f,
    playbackProgressFlow: StateFlow<PlaybackProgressUiState>? = null
) {
    val customTheme = LocalCustomTheme.current
    // Isolated leaf progress bar: only this 2.5dp strip recomposes on playback ticks
    MiniPlayerTopProgressBar(
        fallbackProgress = progress,
        fallbackBuffered = bufferedFraction,
        songDurationSeconds = song.durationSeconds,
        playbackProgressFlow = playbackProgressFlow,
        accentBlue = accentBlue,
        borderColor = customTheme.border
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(customTheme.textSecondary.copy(alpha = 0.30f))
                .let { if (isInteractive) it.testTag("mini_player_drag_handle") else it }
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val canRenderLiveSurface = showLiveVideoSurface &&
            exoPlayer != null &&
            !song.mediaType.equals("AUDIO", ignoreCase = true)

        if (canRenderLiveSurface) {
            Box(
                modifier = Modifier
                    .width(84.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black)
                    .testTag("mini_player_live_video")
            ) {
                ContentFrame(
                    player = exoPlayer,
                    modifier = Modifier.fillMaxSize(),
                    surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                    contentScale = ContentScale.Crop,
                    shutter = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                        )
                    }
                )
            }
        } else {
            // Fallback art only for audio-only items or when player surface is not active
            val miniThumb = RahmaCatalog.resolvedThumbnailUrl(song)
                ?: RahmaCatalog.resolvedAvatarUrl(song)
            if (RahmaCatalog.isLocalMediaSong(song) || !song.localFilePath.isNullOrBlank() || song.thumbnailLocalPath.isNotBlank()) {
                com.example.data.local.RealMediaThumbnail(
                    uriString = miniThumb ?: song.externalUrl,
                    localFilePath = song.localFilePath,
                    thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                    youtubeVideoId = song.youtubeVideoId,
                    mediaType = song.mediaType,
                    contentDescription = song.arabicTitle,
                    targetWidthDp = 48,
                    targetHeightDp = 48,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            } else if (miniThumb != null) {
                val sizedMiniModel = com.example.data.cache.AppCacheManager.rememberSizedImageModel(
                    rawUrl = miniThumb,
                    widthDp = 48,
                    heightDp = 48,
                    compactCard = true
                )
                AsyncImage(
                    model = sizedMiniModel ?: miniThumb,
                    contentDescription = song.arabicTitle,
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(id = R.drawable.mrtubi_app_icon_1795338076767),
                    error = painterResource(id = R.drawable.mrtubi_app_icon_1795338076767),
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.mrtubi_app_icon_1795338076767),
                    contentDescription = RahmaCatalog.displayChannelName(song),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Song Info & Artist
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = song.arabicTitle,
                color = customTheme.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = RahmaCatalog.displayChannelName(song),
                color = customTheme.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Play / Pause Button
        IconButton(
            onClick = onTogglePlayPause,
            enabled = isInteractive,
            modifier = if (isInteractive) Modifier.testTag("mini_player_play_pause") else Modifier
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isInteractive) {
                    if (isPlaying) "إيقاف مؤقت" else "تشغيل"
                } else null,
                tint = customTheme.textPrimary,
                modifier = Modifier.size(28.dp)
            )
        }

        // Close Player Button
        IconButton(
            onClick = onClose,
            enabled = isInteractive,
            modifier = if (isInteractive) Modifier.testTag("mini_player_close") else Modifier
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = if (isInteractive) "إغلاق المشغل" else null,
                tint = customTheme.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun Modifier.dragUpToExpand(
    enabled: Boolean,
    thresholdPx: Float = 44f,
    onDragDelta: (Float) -> Unit,
    onDragEnd: (Boolean) -> Unit
): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var totalDy = 0f
        var totalDx = 0f
        var isDraggingUp = false
        var lastDeltaY = 0f
        var reportedEnd = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val delta = change.position - change.previousPosition
                totalDy += delta.y
                totalDx += delta.x
                if (!isDraggingUp) {
                    if (totalDy > touchSlop || kotlin.math.abs(totalDx) > touchSlop + kotlin.math.abs(totalDy)) {
                        break
                    }
                    if (totalDy < -touchSlop && -totalDy > kotlin.math.abs(totalDx) * 1.15f) {
                        isDraggingUp = true
                        onDragDelta(totalDy)
                        change.consume()
                        continue
                    }
                }
                if (isDraggingUp) {
                    if (delta.y != 0f) {
                        lastDeltaY = delta.y
                        onDragDelta(delta.y)
                    }
                    change.consume()
                }
            }
            if (isDraggingUp) {
                reportedEnd = true
                onDragEnd(totalDy <= -thresholdPx || (totalDy <= -thresholdPx * 0.55f && lastDeltaY < -6f))
            }
        } finally {
            if (isDraggingUp && !reportedEnd) {
                onDragEnd(false)
            }
        }
    }
}

@Composable
private fun MiniPlayerTopProgressBar(
    fallbackProgress: Float,
    fallbackBuffered: Float,
    songDurationSeconds: Int,
    playbackProgressFlow: StateFlow<PlaybackProgressUiState>?,
    accentBlue: Color,
    borderColor: Color
) {
    val liveProgress = playbackProgressFlow?.collectAsState()?.value
    val effectiveProgress = if (liveProgress != null) {
        val dur = liveProgress.durationSeconds.coerceAtLeast(songDurationSeconds)
        if (dur > 0) liveProgress.currentPositionSeconds.toFloat() / dur.toFloat() else 0f
    } else {
        fallbackProgress
    }
    val effectiveBuffered = liveProgress?.bufferedFraction ?: fallbackBuffered
    val clampedProgress = effectiveProgress.coerceIn(0f, 1f)
    val clampedBuffered = effectiveBuffered.coerceIn(clampedProgress, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(borderColor)
    ) {
        if (clampedBuffered > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clampedBuffered)
                    .height(2.5.dp)
                    .background(accentBlue.copy(alpha = 0.38f))
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(clampedProgress)
                .height(2.5.dp)
                .background(accentBlue)
        )
    }
}

