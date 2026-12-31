package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.remote.MediaStreamResolver
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed

/**
 * Always-visible smooth curved heatmap graph placed directly above progress bars in
 * both ShortsScreen and YouTubePlayer. Higher peaks represent more watched/replayed
 * segments; tapping or dragging anywhere along the curve seeks immediately to that time.
 */
@Composable
fun ReplayHeatmapCurveGraph(
    intensities: List<Float>,
    progressFraction: Float,
    canSeek: Boolean = true,
    accentColor: Color = YouTubeRed,
    peakMarkerColor: Color = YouTubeGold,
    unplayedFillColor: Color = Color.White.copy(alpha = 0.24f),
    unplayedStrokeColor: Color = Color.White.copy(alpha = 0.68f),
    playedFillColor: Color = accentColor.copy(alpha = 0.45f),
    playedStrokeColor: Color = Color.White.copy(alpha = 0.96f),
    showPeakGlowDot: Boolean = true,
    onSeekStart: ((Float) -> Unit)? = null,
    onSeekChange: ((Float) -> Unit)? = null,
    onSeekCommit: (Float) -> Unit,
    onSeekCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val safePoints = remember(intensities) {
        val raw = if (intensities.size >= 4) intensities else MediaStreamResolver.defaultHeatmapCurve()
        raw.map { it.coerceIn(0.04f, 1f) }
    }
    val clampedProgress = progressFraction.coerceIn(0f, 1f)
    var widthPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(clampedProgress) }
    val displayedFraction = if (isDragging) dragFraction else clampedProgress

    val peakIndex = remember(safePoints) {
        var maxIdx = 0
        var maxVal = -1f
        safePoints.forEachIndexed { idx, value ->
            if (value > maxVal) {
                maxVal = value
                maxIdx = idx
            }
        }
        maxIdx to maxVal
    }

    val curveReveal by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 260),
        label = "heatmapCurveReveal"
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(24.dp)
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
                .semantics(mergeDescendants = true) {
                    contentDescription = "رسم المقاطع الأكثر مشاهدة وإعادة"
                    progressBarRangeInfo = ProgressBarRangeInfo(displayedFraction, 0f..1f)
                }
                .pointerInput(canSeek, widthPx) {
                    detectTapGestures { offset ->
                        if (!canSeek) return@detectTapGestures
                        val fraction = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                        onSeekStart?.invoke(fraction)
                        onSeekCommit(fraction)
                    }
                }
                .pointerInput(canSeek, widthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (!canSeek) return@detectHorizontalDragGestures
                            isDragging = true
                            val fraction = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                            dragFraction = fraction
                            onSeekStart?.invoke(fraction)
                        },
                        onHorizontalDrag = { change, _ ->
                            if (!canSeek) return@detectHorizontalDragGestures
                            change.consume()
                            val fraction = (change.position.x / widthPx.toFloat()).coerceIn(0f, 1f)
                            dragFraction = fraction
                            onSeekChange?.invoke(fraction)
                        },
                        onDragEnd = {
                            if (isDragging && canSeek) {
                                onSeekCommit(dragFraction)
                            }
                            isDragging = false
                        },
                        onDragCancel = {
                            if (isDragging) {
                                onSeekCancel?.invoke()
                            }
                            isDragging = false
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 1f || h <= 1f || safePoints.size < 2) return@Canvas

                val topPadding = 3.dp.toPx()
                val baseMargin = 1.5.dp.toPx()
                val usableHeight = (h - topPadding - baseMargin).coerceAtLeast(2f)
                val lastIdx = safePoints.lastIndex.toFloat()

                val coords = List(safePoints.size) { i ->
                    val x = (i / lastIdx) * w
                    val amp = safePoints[i] * curveReveal
                    val y = (h - baseMargin - amp * usableHeight).coerceIn(topPadding, h - 0.5f)
                    Offset(x, y)
                }

                val strokePath = Path().apply {
                    moveTo(coords[0].x, coords[0].y)
                    for (i in 0 until coords.lastIndex) {
                        val p0 = coords[(i - 1).coerceAtLeast(0)]
                        val p1 = coords[i]
                        val p2 = coords[i + 1]
                        val p3 = coords[(i + 2).coerceAtMost(coords.lastIndex)]

                        val c1x = (p1.x + (p2.x - p0.x) * 0.18f).coerceIn(p1.x, p2.x)
                        val c1y = (p1.y + (p2.y - p0.y) * 0.18f).coerceIn(topPadding, h - 0.5f)
                        val c2x = (p2.x - (p3.x - p1.x) * 0.18f).coerceIn(p1.x, p2.x)
                        val c2y = (p2.y - (p3.y - p1.y) * 0.18f).coerceIn(topPadding, h - 0.5f)

                        cubicTo(c1x, c1y, c2x, c2y, p2.x, p2.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(strokePath)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }

                val unplayedBrush = Brush.verticalGradient(
                    colors = listOf(unplayedFillColor, unplayedFillColor.copy(alpha = 0.04f)),
                    startY = 0f,
                    endY = h
                )
                drawPath(path = fillPath, brush = unplayedBrush)
                drawPath(
                    path = strokePath,
                    color = unplayedStrokeColor,
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                val activeX = (displayedFraction * w).coerceIn(0f, w)
                if (activeX > 0.5f) {
                    val playedBrush = Brush.verticalGradient(
                        colors = listOf(playedFillColor, playedFillColor.copy(alpha = 0.08f)),
                        startY = 0f,
                        endY = h
                    )
                    clipRect(left = 0f, top = 0f, right = activeX, bottom = h) {
                        drawPath(path = fillPath, brush = playedBrush)
                        drawPath(
                            path = strokePath,
                            color = playedStrokeColor,
                            style = Stroke(
                                width = 1.8.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                // Highlight peak moment visually so high points stand out clearly
                val (pIdx, pVal) = peakIndex
                if (showPeakGlowDot && pVal >= 0.45f && pIdx in coords.indices) {
                    val peakCoord = coords[pIdx]
                    drawCircle(
                        color = peakMarkerColor.copy(alpha = 0.35f),
                        radius = 4.5.dp.toPx(),
                        center = peakCoord
                    )
                    drawCircle(
                        color = peakMarkerColor,
                        radius = 2.2.dp.toPx(),
                        center = peakCoord
                    )
                }

                // Active scrub needle along the curve
                val interpPos = displayedFraction * lastIdx
                val leftIdx = interpPos.toInt().coerceIn(0, coords.lastIndex)
                val rightIdx = (leftIdx + 1).coerceIn(0, coords.lastIndex)
                val frac = (interpPos - leftIdx).coerceIn(0f, 1f)
                val currentCurveY = coords[leftIdx].y * (1f - frac) + coords[rightIdx].y * frac
                drawLine(
                    color = Color.White.copy(alpha = if (isDragging) 0.9f else 0.45f),
                    start = Offset(activeX, currentCurveY),
                    end = Offset(activeX, h),
                    strokeWidth = if (isDragging) 1.5.dp.toPx() else 1.dp.toPx()
                )
            }
        }
    }
}
