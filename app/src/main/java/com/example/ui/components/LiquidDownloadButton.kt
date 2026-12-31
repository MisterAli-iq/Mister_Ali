package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DownloadProgressState
import com.example.model.DownloadStatus
import com.example.ui.theme.CustomThemePalette
import kotlin.math.PI
import kotlin.math.sin

private val LiquidPrimaryCyan = Color(0xFF00C6FF)
private val LiquidDeepBlue = Color(0xFF0072FF)
private val LiquidPausedAmber = Color(0xFFFFA726)
private val LiquidPausedDeep = Color(0xFFEF6C00)
private val LiquidCompletedGreen = Color(0xFF22C55E)

/**
 * Professional player download action button:
 * - Idle (not downloaded, not downloading): compact 48dp icon-only pill (`Icons.Default.Download`).
 * - Completed (`isDownloaded`): compact 48dp icon-only checkmark pill (`Icons.Default.DownloadDone`).
 *   Tapping invokes [onRequestDeleteDownloaded] instead of re-downloading.
 * - Active (`DOWNLOADING` / `PAUSED`): same compact 48dp circular button with NO side status label:
 *   - An outer radial progress ring (40.dp) slightly larger than the inner circular liquid vessel (31.dp).
 *   - Smooth animated water/liquid waves rising from bottom to top matching `percent`.
 *   - When `DOWNLOADING`: live percentage inside the circle; tap pauses.
 *   - When `PAUSED`: crisp Play triangle (`Icons.Default.PlayArrow`) inside the circle; tap resumes.
 *   - Long-press while downloading/paused triggers [onRequestCancelActiveDownload] to show the cancel option.
 *   - Long-press while idle/completed opens download format/quality options via [onLongClickOptions].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidDownloadActionButton(
    activeDownload: DownloadProgressState?,
    isDownloaded: Boolean,
    customTheme: CustomThemePalette,
    onIdleClick: () -> Unit,
    onRequestDeleteDownloaded: () -> Unit,
    onLongClickOptions: () -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onRequestCancelActiveDownload: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hapticFeedback = LocalHapticFeedback.current
    val effectiveStatus = activeDownload?.status
    val isDownloading = effectiveStatus == DownloadStatus.DOWNLOADING
    val isPaused = effectiveStatus == DownloadStatus.PAUSED || (activeDownload?.isPaused == true && effectiveStatus != DownloadStatus.COMPLETED && effectiveStatus != DownloadStatus.FAILED)
    val isActiveProgress = activeDownload != null && (isDownloading || isPaused)

    val clampedPercent = (activeDownload?.percent ?: 0).coerceIn(0, 100)
    val targetFraction = if (isActiveProgress) (clampedPercent / 100f).coerceIn(0.03f, 1f) else 0f
    val animatedFill by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "liquid_download_fill"
    )

    val containerBg by animateColorAsState(
        targetValue = when {
            isDownloading -> LiquidDeepBlue.copy(alpha = 0.16f)
            isPaused -> LiquidPausedAmber.copy(alpha = 0.16f)
            isDownloaded -> LiquidCompletedGreen.copy(alpha = 0.16f)
            else -> customTheme.surfaceVariant
        },
        animationSpec = tween(260),
        label = "liquid_download_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isDownloading -> LiquidPrimaryCyan.copy(alpha = 0.55f)
            isPaused -> LiquidPausedAmber.copy(alpha = 0.6f)
            isDownloaded -> LiquidCompletedGreen.copy(alpha = 0.55f)
            else -> Color.Transparent
        },
        animationSpec = tween(260),
        label = "liquid_download_border"
    )

    Surface(
        color = containerBg,
        shape = RoundedCornerShape(24.dp),
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null,
        modifier = modifier
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            .testTag("player_download_button")
            .clip(RoundedCornerShape(24.dp))
            .combinedClickable(
                onClick = {
                    val currentActive = activeDownload
                    when {
                        isDownloading && currentActive != null -> {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPauseDownload(currentActive.downloadId)
                        }
                        isPaused && currentActive != null -> {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onResumeDownload(currentActive.downloadId)
                        }
                        isDownloaded -> {
                            onRequestDeleteDownloaded()
                        }
                        else -> {
                            onIdleClick()
                        }
                    }
                },
                onLongClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    val currentActive = activeDownload
                    if (isActiveProgress && currentActive != null) {
                        onRequestCancelActiveDownload(currentActive.downloadId)
                    } else {
                        onLongClickOptions()
                    }
                }
            )
    ) {
        if (!isActiveProgress) {
            // Compact 48dp icon-only pill for Idle and Completed states
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = if (isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                    contentDescription = if (isDownloaded) "تم تنزيله — اضغط لحذف التنزيل" else "تنزيل",
                    tint = if (isDownloaded) LiquidCompletedGreen else customTheme.textPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
        } else {
            // Compact 48dp circular Liquid-Fill Download button (no side text label)
            val accentStart = if (isPaused) LiquidPausedAmber else LiquidPrimaryCyan
            val accentEnd = if (isPaused) LiquidPausedDeep else LiquidDeepBlue
            val effectivePhase1: Float
            val effectivePhase2: Float
            val ringAlpha: Float
            if (isPaused) {
                effectivePhase1 = 0.4f
                effectivePhase2 = 1.6f
                ringAlpha = 0.92f
            } else {
                val infiniteTransition = rememberInfiniteTransition(label = "liquid_wave_transition")
                val wavePhasePrimary by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = (2f * PI).toFloat(),
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1500, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "wave_phase_primary"
                )
                val wavePhaseSecondary by infiniteTransition.animateFloat(
                    initialValue = (2f * PI).toFloat(),
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 2200, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "wave_phase_secondary"
                )
                val ringPulseAlpha by infiniteTransition.animateFloat(
                    initialValue = 0.72f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "ring_pulse_alpha"
                )
                effectivePhase1 = wavePhasePrimary
                effectivePhase2 = wavePhaseSecondary
                ringAlpha = ringPulseAlpha
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .padding(4.dp)
            ) {
                // Outer Progress Ring (40.dp) surrounding slightly smaller Liquid Circle (~31.dp)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("player_download_liquid_ring"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(40.dp)) {
                        val strokePx = 2.6.dp.toPx()
                        val halfStroke = strokePx / 2f
                        val arcTopLeft = Offset(halfStroke, halfStroke)
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)

                        // Outer progress track
                        drawArc(
                            color = accentStart.copy(alpha = 0.22f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )

                        // Outer radial completion sweep
                        val sweep = (animatedFill * 360f).coerceIn(10f, 360f)
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    accentEnd.copy(alpha = ringAlpha),
                                    accentStart.copy(alpha = ringAlpha),
                                    accentEnd.copy(alpha = ringAlpha)
                                )
                            ),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )

                        // Inner circular liquid container (centered, ~31.dp diameter)
                        val innerInset = strokePx + 2.2.dp.toPx()
                        val innerRect = Rect(
                            left = innerInset,
                            top = innerInset,
                            right = size.width - innerInset,
                            bottom = size.height - innerInset
                        )
                        val innerRadius = innerRect.width / 2f
                        val innerCenter = innerRect.center

                        // Glassy circular backdrop inside the ring
                        drawCircle(
                            color = Color(0xFF0E1726).copy(alpha = 0.88f),
                            radius = innerRadius,
                            center = innerCenter
                        )

                        val circleClip = Path().apply {
                            addOval(innerRect)
                        }

                        clipPath(circleClip) {
                            val w = innerRect.width
                            val h = innerRect.height
                            val left = innerRect.left
                            val top = innerRect.top
                            val bottom = innerRect.bottom
                            val waterLevelY = bottom - (h * animatedFill.coerceIn(0f, 1f))
                            val waveAmp = if (isPaused) 1.1.dp.toPx() else 2.2.dp.toPx()
                            val steps = 24

                            // Back wave (translucent secondary swell)
                            val backWavePath = Path().apply {
                                moveTo(left, bottom)
                                lineTo(left, waterLevelY)
                                for (i in 0..steps) {
                                    val frac = i.toFloat() / steps
                                    val x = left + frac * w
                                    val y = waterLevelY +
                                        sin((frac * 2f * PI).toFloat() + effectivePhase2) * (waveAmp * 0.85f)
                                    lineTo(x, y)
                                }
                                lineTo(left + w, bottom)
                                close()
                            }
                            drawPath(
                                path = backWavePath,
                                color = accentStart.copy(alpha = 0.42f)
                            )

                            // Front wave (rich gradient rising water)
                            val frontWavePath = Path().apply {
                                moveTo(left, bottom)
                                lineTo(left, waterLevelY)
                                for (i in 0..steps) {
                                    val frac = i.toFloat() / steps
                                    val x = left + frac * w
                                    val y = waterLevelY +
                                        sin((frac * 2.2f * PI).toFloat() + effectivePhase1) * waveAmp
                                    lineTo(x, y)
                                }
                                lineTo(left + w, bottom)
                                close()
                            }
                            drawPath(
                                path = frontWavePath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        accentStart.copy(alpha = 0.95f),
                                        accentEnd.copy(alpha = 0.98f)
                                    ),
                                    startY = (waterLevelY - waveAmp).coerceAtLeast(top),
                                    endY = bottom
                                )
                            )

                            // Soft crest specular gleam on top of water
                            val crestY = waterLevelY.coerceIn(top + 1f, bottom - 1f)
                            drawLine(
                                color = Color.White.copy(alpha = 0.45f),
                                start = Offset(left + w * 0.14f, crestY),
                                end = Offset(left + w * 0.86f, crestY),
                                strokeWidth = 1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        // Crisp inner glass rim
                        drawCircle(
                            color = Color.White.copy(alpha = 0.22f),
                            radius = innerRadius,
                            center = innerCenter,
                            style = Stroke(width = 0.8.dp.toPx())
                        )
                    }

                    // Center Indicator inside Liquid Circle: Play triangle when paused, live % when downloading
                    if (isPaused) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.42f))
                                .testTag("player_download_paused_triangle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "استئناف التنزيل",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.28f))
                                .padding(horizontal = 2.dp, vertical = 0.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$clampedPercent%",
                                color = Color.White,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                modifier = Modifier.testTag("player_download_percent_text")
                            )
                        }
                    }
                }
            }
        }
    }
}
