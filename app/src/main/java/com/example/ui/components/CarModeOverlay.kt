package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.Song
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed

/**
 * High-contrast, huge-target Car / Driving Mode overlay designed for safe, glanceable control
 * while driving or listening over car Bluetooth.
 */
@Composable
fun CarModeOverlay(
    song: Song,
    isPlaying: Boolean,
    currentPositionSeconds: Int,
    durationSeconds: Int,
    isFavorite: Boolean,
    isLooping: Boolean,
    isBluetoothEnabled: Boolean,
    bluetoothConnectedName: String?,
    onTogglePlayPause: () -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrevious: () -> Unit,
    onSeekBySeconds: (Int) -> Unit,
    onSeekToSeconds: ((Int) -> Unit)? = null,
    onToggleFavorite: () -> Unit,
    onToggleLoop: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onExitCarMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onExitCarMode() }
    val hostView = LocalView.current
    DisposableEffect(hostView) {
        val prev = hostView.keepScreenOn
        hostView.keepScreenOn = true
        onDispose { hostView.keepScreenOn = prev }
    }

    val customTheme = LocalCustomTheme.current
    val accent = customTheme.artistAccent
    val safeDuration = durationSeconds.coerceAtLeast(1)
    var isDraggingSlider by remember(song.id) { mutableStateOf(false) }
    var dragSeconds by remember(song.id) { mutableFloatStateOf(currentPositionSeconds.toFloat()) }
    val displayedPositionSeconds = if (isDraggingSlider) {
        dragSeconds.toInt().coerceIn(0, safeDuration)
    } else {
        currentPositionSeconds.coerceIn(0, safeDuration)
    }
    val sliderValue = if (isDraggingSlider) {
        dragSeconds.coerceIn(0f, safeDuration.toFloat())
    } else {
        currentPositionSeconds.toFloat().coerceIn(0f, safeDuration.toFloat())
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF07090F))
            .testTag("car_mode_overlay")
    ) {
        // Subtle ambient blurred artwork glow (works for online, downloaded, and local files)
        com.example.data.local.RealMediaThumbnail(
            uriString = com.example.data.RahmaCatalog.resolvedThumbnailUrl(song) ?: song.externalUrl,
            localFilePath = song.localFilePath,
            thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
            youtubeVideoId = song.youtubeVideoId,
            mediaType = song.mediaType,
            contentDescription = null,
            targetWidthDp = 360,
            targetHeightDp = 202,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.18f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xE607090F),
                            Color(0xCC0D121F),
                            Color(0xFA05070B)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar: Car Mode badge + Bluetooth button + Exit button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accent.copy(alpha = 0.22f),
                    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "وضع القيادة",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Surface(
                    onClick = onExitCarMode,
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("car_mode_exit_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إنهاء وضع القيادة", tint = Color.White, modifier = Modifier.size(20.dp))
                        Text("خروج", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Live Bluetooth Pill (1-tap access to Bluetooth devices inside Car Mode)
            Surface(
                onClick = onOpenBluetooth,
                shape = RoundedCornerShape(20.dp),
                color = if (bluetoothConnectedName != null) {
                    Color(0xFF10B981).copy(alpha = 0.22f)
                } else {
                    Color.White.copy(alpha = 0.10f)
                },
                border = BorderStroke(
                    1.2.dp,
                    if (bluetoothConnectedName != null) Color(0xFF10B981) else Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 54.dp)
                    .testTag("car_mode_bluetooth_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = when {
                            !isBluetoothEnabled -> Icons.Default.BluetoothDisabled
                            bluetoothConnectedName != null -> Icons.Default.BluetoothConnected
                            else -> Icons.Default.Bluetooth
                        },
                        contentDescription = "أجهزة البلوتوث",
                        tint = if (bluetoothConnectedName != null) Color(0xFF34D399) else Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = when {
                            !isBluetoothEnabled -> "البلوتوث متوقف • اضغط للتحكم"
                            bluetoothConnectedName != null -> "متصل بالبلوتوث: $bluetoothConnectedName"
                            else -> "البلوتوث جاهز • اضغط لاختيار سماعة أو سيارة"
                        },
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Song Title & Artist + Progress
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = song.arabicTitle.ifBlank { song.title },
                    color = Color.White,
                    fontSize = 23.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = com.example.data.RahmaCatalog.formatVideoSubtitle(song, includeHandle = false)
                        .ifBlank { song.sourcePlatform.ifBlank { "تشغيل الآن" } },
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Slider(
                    value = sliderValue,
                    onValueChange = { newSec ->
                        isDraggingSlider = true
                        dragSeconds = newSec
                    },
                    onValueChangeFinished = {
                        val targetSec = dragSeconds.toInt().coerceIn(0, safeDuration)
                        isDraggingSlider = false
                        if (onSeekToSeconds != null) {
                            onSeekToSeconds(targetSec)
                        } else {
                            onSeekBySeconds(targetSec - currentPositionSeconds)
                        }
                    },
                    valueRange = 0f..safeDuration.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.24f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("car_mode_seek_slider")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatCarModeTime(displayedPositionSeconds),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("car_mode_elapsed_time")
                    )
                    Text(
                        text = formatCarModeTime(durationSeconds),
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Giant Primary Controls (Previous / Play-Pause / Next)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onPlayPrevious,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .size(76.dp)
                        .testTag("car_mode_prev_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "السابق",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = accent,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .size(102.dp)
                        .testTag("car_mode_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                            tint = Color.White,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }

                Surface(
                    onClick = onPlayNext,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .size(76.dp)
                        .testTag("car_mode_next_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "التالي",
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }

            // Large Secondary Quick Bar: -10s, Favorite, Repeat, +10s
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CarQuickActionTile(
                    icon = Icons.Default.Replay10,
                    label = "-10 ث",
                    isActive = false,
                    activeColor = accent,
                    onClick = { onSeekBySeconds(-10) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("car_mode_rewind_button")
                )
                CarQuickActionTile(
                    icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    label = "مفضلة",
                    isActive = isFavorite,
                    activeColor = YouTubeRed,
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("car_mode_favorite_button")
                )
                CarQuickActionTile(
                    icon = if (isLooping) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    label = "تكرار",
                    isActive = isLooping,
                    activeColor = YouTubeGold,
                    onClick = onToggleLoop,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("car_mode_loop_button")
                )
                CarQuickActionTile(
                    icon = Icons.Default.Forward10,
                    label = "+10 ث",
                    isActive = false,
                    activeColor = accent,
                    onClick = { onSeekBySeconds(10) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("car_mode_forward_button")
                )
            }
        }
    }
}

@Composable
private fun CarQuickActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) activeColor.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.10f),
        border = BorderStroke(
            1.2.dp,
            if (isActive) activeColor else Color.White.copy(alpha = 0.2f)
        ),
        modifier = modifier.defaultMinSize(minHeight = 68.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) activeColor else Color.White,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = label,
                color = if (isActive) activeColor else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun formatCarModeTime(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
