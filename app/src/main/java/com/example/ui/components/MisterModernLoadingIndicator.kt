package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

const val MISTER_LOADER_TIMEOUT_MS: Long = 10_000L

/**
 * Coordinates replay of active ✪Mister Ali loaders whenever the user pulls down,
 * scrolls back to the top, triggers a tab refresh, or retries loading.
 */
object MisterLoaderReplayController {
    val replayTick = MutableStateFlow(0L)

    fun triggerReplay() {
        replayTick.value = replayTick.value + 1L
    }
}

/**
 * Modern precision circular loading indicator featuring a smooth dual-ring
 * orbital rotation, staggered pixel assemble/dissolve transitions, an automatic
 * 10-second timeout, and the embedded ✪Mister signature centered inside.
 */
@Composable
fun MisterModernLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 108.dp,
    accentColor: Color? = null,
    secondaryAccentColor: Color? = null,
    textColor: Color? = null,
    surfaceColor: Color? = null,
    signatureLabel: String = "Mister",
    timeoutMs: Long = MISTER_LOADER_TIMEOUT_MS,
    replayKey: Any? = null,
    onTimeoutChanged: ((Boolean) -> Unit)? = null,
    testTag: String = "mister_loading_indicator"
) {
    val customTheme = LocalCustomTheme.current
    val primaryAccent = accentColor ?: if (customTheme.isDark) SkyBlueLight else SkyBlue
    val secondaryAccent = secondaryAccentColor ?: lerp(primaryAccent, Color.White, if (customTheme.isDark) 0.45f else 0.25f)
    val labelColor = textColor ?: customTheme.textPrimary
    val innerDiscColor = surfaceColor ?: customTheme.surface.copy(alpha = if (customTheme.isDark) 0.78f else 0.90f)
    val highlightTipColor = remember(primaryAccent) { lerp(primaryAccent, Color.White, 0.72f) }
    val globalReplayTick by MisterLoaderReplayController.replayTick.collectAsState()
    val latestOnTimeoutChanged by rememberUpdatedState(onTimeoutChanged)

    var isTimedOut by remember(replayKey, globalReplayTick) { mutableStateOf(false) }
    val pixelProgressAnim = remember { Animatable(0f) }

    LaunchedEffect(replayKey, globalReplayTick, timeoutMs) {
        isTimedOut = false
        latestOnTimeoutChanged?.invoke(false)
        pixelProgressAnim.snapTo(0f)
        pixelProgressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
        )
        if (timeoutMs > 0L) {
            delay(timeoutMs)
            isTimedOut = true
            pixelProgressAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing)
            )
            latestOnTimeoutChanged?.invoke(true)
        }
    }

    val pixelProgress = pixelProgressAnim.value
    if (isTimedOut && pixelProgress <= 0.01f) {
        Box(
            modifier = modifier
                .size(size)
                .testTag("${testTag}_timed_out")
        )
        return
    }

    val signatureFontSp = remember(size, signatureLabel) {
        if (signatureLabel.length > 7) {
            (size.value * 0.102f).coerceIn(7.5f, 12.2f).sp
        } else {
            (size.value * 0.122f).coerceIn(8.5f, 14.5f).sp
        }
    }
    val signatureText = remember(primaryAccent, labelColor, signatureLabel) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = primaryAccent, fontWeight = FontWeight.Black)) {
                append("✪")
            }
            withStyle(SpanStyle(color = labelColor, fontWeight = FontWeight.ExtraBold)) {
                append(signatureLabel)
            }
        }
    }
    val visualAlpha = if (isTimedOut) {
        pixelProgress.coerceIn(0f, 1f)
    } else {
        (0.35f + 0.65f * pixelProgress).coerceIn(0f, 1f)
    }

    val transition = rememberInfiniteTransition(label = "mister_precision_loader")
    val outerRotationState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_orbit_rotation"
    )
    val innerRotationState = transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_orbit_rotation"
    )
    val pulseAlphaState = transition.animateFloat(
        initialValue = 0.58f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 920, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "spark_pulse_alpha"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                alpha = visualAlpha
                val s = 0.86f + 0.14f * pixelProgress
                scaleX = s
                scaleY = s
            }
            .semantics { contentDescription = "جاري التحميل ✪$signatureLabel" }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val outerRotation = outerRotationState.value
            val innerRotation = innerRotationState.value
            val pulseAlpha = pulseAlphaState.value
            val minDim = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerStrokePx = (minDim * 0.036f).coerceIn(2.4.dp.toPx(), 4.2.dp.toPx())
            val innerStrokePx = (minDim * 0.015f).coerceIn(1.2.dp.toPx(), 1.9.dp.toPx())
            val trackStrokePx = (minDim * 0.014f).coerceIn(1.dp.toPx(), 1.8.dp.toPx())
            val outerRadius = (minDim / 2f) - outerStrokePx * 1.4f
            val innerOrbitRadius = outerRadius - outerStrokePx * 2.15f
            val discRadius = (innerOrbitRadius - innerStrokePx * 2.2f).coerceAtLeast(minDim * 0.28f)

            // 0. Assemble/Dissolve pixel constellation ring (36 luminous micro-pixels)
            val pixelSizeBase = (minDim * 0.042f).coerceIn(2.4.dp.toPx(), 4.6.dp.toPx())
            val scatterDist = minDim * 0.42f
            val ringCount = 24
            for (i in 0 until ringCount) {
                val baseAngle = (i * (360f / ringCount) + outerRotation * 0.18f) * (PI / 180.0)
                val phase = (i % 6) / 6f
                val localProgress = ((pixelProgress - phase * 0.24f) / 0.76f).coerceIn(0f, 1f)
                val radialOffset = scatterDist * (1f - localProgress) * (0.75f + 0.35f * sin(i * 1.7f))
                val r = outerRadius + radialOffset + if (i % 2 == 0) pixelSizeBase * 0.35f else -pixelSizeBase * 0.35f
                val px = center.x + (r * cos(baseAngle)).toFloat()
                val py = center.y + (r * sin(baseAngle)).toFloat()
                val pAlpha = localProgress * (if (isTimedOut) 0.9f else 0.72f) * (0.7f + 0.3f * pulseAlpha)
                val pSize = pixelSizeBase * (0.55f + 0.45f * localProgress)
                val pixelColor = if (i % 3 == 0) highlightTipColor else primaryAccent
                drawRoundRect(
                    color = pixelColor.copy(alpha = pAlpha.coerceIn(0f, 1f)),
                    topLeft = Offset(px - pSize / 2f, py - pSize / 2f),
                    size = Size(pSize, pSize),
                    cornerRadius = CornerRadius(pSize * 0.22f, pSize * 0.22f)
                )
            }
            val innerPixelCount = 12
            for (j in 0 until innerPixelCount) {
                val baseAngle = (j * (360f / innerPixelCount) + innerRotation * 0.25f) * (PI / 180.0)
                val phase = (j % 4) / 4f
                val localProgress = ((pixelProgress - phase * 0.20f) / 0.80f).coerceIn(0f, 1f)
                val r = discRadius + (1f - localProgress) * (minDim * 0.28f)
                val px = center.x + (r * cos(baseAngle)).toFloat()
                val py = center.y + (r * sin(baseAngle)).toFloat()
                val pSize = pixelSizeBase * 0.72f * (0.5f + 0.5f * localProgress)
                drawRoundRect(
                    color = secondaryAccent.copy(alpha = (localProgress * 0.65f).coerceIn(0f, 1f)),
                    topLeft = Offset(px - pSize / 2f, py - pSize / 2f),
                    size = Size(pSize, pSize),
                    cornerRadius = CornerRadius(pSize * 0.20f, pSize * 0.20f)
                )
            }

            // 1. Subtle ambient radial aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = 0.14f * pulseAlpha * pixelProgress),
                        primaryAccent.copy(alpha = 0.04f * pixelProgress),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.50f
                ),
                radius = minDim * 0.50f,
                center = center
            )

            // 2. Inner glass medallion disc
            drawCircle(
                color = innerDiscColor.copy(alpha = (innerDiscColor.alpha * pixelProgress).coerceIn(0f, 1f)),
                radius = discRadius,
                center = center
            )
            drawCircle(
                color = primaryAccent.copy(alpha = 0.18f * pixelProgress),
                radius = discRadius,
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
            )

            // 3. Precision hairline outer track
            drawCircle(
                color = primaryAccent.copy(alpha = 0.14f * pixelProgress),
                radius = outerRadius,
                center = center,
                style = Stroke(width = trackStrokePx)
            )

            // 4. Primary rotating luminous sweep arc + leading spark
            val outerTopLeft = Offset(center.x - outerRadius, center.y - outerRadius)
            val outerArcSize = Size(outerRadius * 2f, outerRadius * 2f)
            val sweepAngleDeg = 285f * (0.25f + 0.75f * pixelProgress)
            val outerSweepBrush = Brush.sweepGradient(
                0.00f to Color.Transparent,
                0.24f to primaryAccent.copy(alpha = 0.18f * pixelProgress),
                0.56f to primaryAccent.copy(alpha = 0.82f * pixelProgress),
                0.79f to highlightTipColor.copy(alpha = pixelProgress),
                0.83f to Color.Transparent,
                1.00f to Color.Transparent,
                center = center
            )

            rotate(degrees = outerRotation, pivot = center) {
                drawArc(
                    brush = outerSweepBrush,
                    startAngle = 0f,
                    sweepAngle = sweepAngleDeg,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerArcSize,
                    style = Stroke(width = outerStrokePx, cap = StrokeCap.Round)
                )

                val tipRad = sweepAngleDeg * (PI / 180.0)
                val tipOffset = Offset(
                    x = center.x + (outerRadius * cos(tipRad)).toFloat(),
                    y = center.y + (outerRadius * sin(tipRad)).toFloat()
                )
                drawCircle(
                    color = primaryAccent.copy(alpha = 0.34f * pulseAlpha * pixelProgress),
                    radius = outerStrokePx * 1.45f,
                    center = tipOffset
                )
                drawCircle(
                    color = highlightTipColor.copy(alpha = pixelProgress),
                    radius = outerStrokePx * 0.62f,
                    center = tipOffset
                )
            }

            // 5. Counter-rotating precision inner orbital arcs
            val innerTopLeft = Offset(center.x - innerOrbitRadius, center.y - innerOrbitRadius)
            val innerArcSize = Size(innerOrbitRadius * 2f, innerOrbitRadius * 2f)
            rotate(degrees = innerRotation, pivot = center) {
                drawArc(
                    color = secondaryAccent.copy(alpha = 0.56f * pixelProgress),
                    startAngle = 0f,
                    sweepAngle = 72f * pixelProgress,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerArcSize,
                    style = Stroke(width = innerStrokePx, cap = StrokeCap.Round)
                )
                drawArc(
                    color = secondaryAccent.copy(alpha = 0.32f * pixelProgress),
                    startAngle = 180f,
                    sweepAngle = 72f * pixelProgress,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerArcSize,
                    style = Stroke(width = innerStrokePx, cap = StrokeCap.Round)
                )
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = signatureText,
                fontSize = signatureFontSp,
                letterSpacing = if (signatureLabel.length > 7) 0.15.sp else 0.4.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.testTag("${testTag}_signature")
            )
        }
    }
}

/**
 * Unified bottom infinite-scroll indicator displaying the pixel-animated ✪Mister Ali orbital circle
 * at the end of scrollable lists and grids with a 10-second timeout.
 * Tapping or scrolling back to top replays the pixel indicator and triggers loading again.
 */
@Composable
fun AutoLoadMoreMisterFooter(
    testTag: String,
    isLoading: Boolean = false,
    accentColor: Color? = null,
    indicatorSize: Dp = 84.dp,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val resolvedAccent = accentColor ?: if (customTheme.isDark) SkyBlueLight else SkyBlue
    var localReplayNonce by remember { mutableIntStateOf(0) }
    var footerTimedOut by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (footerTimedOut) 48.dp else indicatorSize + 12.dp)
            .clickable(enabled = !isLoading) {
                localReplayNonce++
                footerTimedOut = false
                MisterLoaderReplayController.triggerReplay()
                onLoadMore()
            }
            .padding(vertical = if (footerTimedOut) 4.dp else 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        MisterModernLoadingIndicator(
            size = indicatorSize,
            accentColor = resolvedAccent,
            signatureLabel = "Mister Ali",
            timeoutMs = MISTER_LOADER_TIMEOUT_MS,
            replayKey = localReplayNonce,
            onTimeoutChanged = { footerTimedOut = it },
            testTag = "${testTag}_mister_circle"
        )
    }
}

/**
 * Automatically invokes [onLoadMore] when the user scrolls down (swipes up) to the end
 * of a [LazyListState], showing the bottom ✪Mister Ali pixel circle for up to 10 seconds
 * and replaying it when scrolling back to top or re-scrolling to the bottom.
 */
@Composable
fun AutoLoadMoreOnScrollEffect(
    listState: LazyListState,
    itemCount: Int,
    isLoading: Boolean = false,
    hasMore: Boolean = true,
    resetKey: Any? = null,
    debounceMs: Long = 180L,
    onLoadMore: () -> Unit
) {
    val latestOnLoadMore by rememberUpdatedState(onLoadMore)
    val latestItemCount by rememberUpdatedState(itemCount)
    val latestIsLoading by rememberUpdatedState(isLoading)
    val latestHasMore by rememberUpdatedState(hasMore)

    LaunchedEffect(listState, resetKey) {
        var userScrolled = false
        var wasScrolling = false
        var triggeredAtBottom = false
        var wasAtTop = true

        snapshotFlow {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val scrolling = listState.isScrollInProgress
            val atBottom = total > 0 && lastVisible >= total - 2
            val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            Triple(scrolling, atBottom, atTop)
        }
            .distinctUntilChanged()
            .collect { (scrolling, atBottom, atTop) ->
                val freshScrollGesture = scrolling && !wasScrolling
                wasScrolling = scrolling
                if (scrolling) {
                    userScrolled = true
                }
                if (atTop && !wasAtTop && userScrolled) {
                    MisterLoaderReplayController.triggerReplay()
                }
                wasAtTop = atTop
                if (!atBottom) {
                    triggeredAtBottom = false
                } else if (freshScrollGesture && triggeredAtBottom && !latestIsLoading) {
                    triggeredAtBottom = false
                    MisterLoaderReplayController.triggerReplay()
                }
                if (atBottom &&
                    !scrolling &&
                    userScrolled &&
                    !triggeredAtBottom &&
                    !latestIsLoading &&
                    latestHasMore &&
                    latestItemCount > 0
                ) {
                    delay(debounceMs)
                    val infoNow = listState.layoutInfo
                    val stillAtBottom = infoNow.totalItemsCount > 0 &&
                        (infoNow.visibleItemsInfo.lastOrNull()?.index ?: -1) >= infoNow.totalItemsCount - 2
                    if (stillAtBottom && !listState.isScrollInProgress && !latestIsLoading && latestHasMore) {
                        triggeredAtBottom = true
                        MisterLoaderReplayController.triggerReplay()
                        latestOnLoadMore()
                    }
                }
            }
    }
}

/**
 * Automatically invokes [onLoadMore] when the user scrolls down (swipes up) to the end
 * of a [LazyGridState], showing the bottom ✪Mister Ali pixel circle for up to 10 seconds
 * and replaying it when scrolling back to top or re-scrolling to the bottom.
 */
@Composable
fun AutoLoadMoreOnScrollEffect(
    gridState: LazyGridState,
    itemCount: Int,
    isLoading: Boolean = false,
    hasMore: Boolean = true,
    resetKey: Any? = null,
    debounceMs: Long = 180L,
    onLoadMore: () -> Unit
) {
    val latestOnLoadMore by rememberUpdatedState(onLoadMore)
    val latestItemCount by rememberUpdatedState(itemCount)
    val latestIsLoading by rememberUpdatedState(isLoading)
    val latestHasMore by rememberUpdatedState(hasMore)

    LaunchedEffect(gridState, resetKey) {
        var userScrolled = false
        var wasScrolling = false
        var triggeredAtBottom = false
        var wasAtTop = true

        snapshotFlow {
            val info = gridState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val scrolling = gridState.isScrollInProgress
            val atBottom = total > 0 && lastVisible >= total - 2
            val atTop = gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
            Triple(scrolling, atBottom, atTop)
        }
            .distinctUntilChanged()
            .collect { (scrolling, atBottom, atTop) ->
                val freshScrollGesture = scrolling && !wasScrolling
                wasScrolling = scrolling
                if (scrolling) {
                    userScrolled = true
                }
                if (atTop && !wasAtTop && userScrolled) {
                    MisterLoaderReplayController.triggerReplay()
                }
                wasAtTop = atTop
                if (!atBottom) {
                    triggeredAtBottom = false
                } else if (freshScrollGesture && triggeredAtBottom && !latestIsLoading) {
                    triggeredAtBottom = false
                    MisterLoaderReplayController.triggerReplay()
                }
                if (atBottom &&
                    !scrolling &&
                    userScrolled &&
                    !triggeredAtBottom &&
                    !latestIsLoading &&
                    latestHasMore &&
                    latestItemCount > 0
                ) {
                    delay(debounceMs)
                    val infoNow = gridState.layoutInfo
                    val stillAtBottom = infoNow.totalItemsCount > 0 &&
                        (infoNow.visibleItemsInfo.lastOrNull()?.index ?: -1) >= infoNow.totalItemsCount - 2
                    if (stillAtBottom && !gridState.isScrollInProgress && !latestIsLoading && latestHasMore) {
                        triggeredAtBottom = true
                        MisterLoaderReplayController.triggerReplay()
                        latestOnLoadMore()
                    }
                }
            }
    }
}

