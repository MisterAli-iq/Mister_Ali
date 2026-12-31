package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Provides a gentler, lower-sensitivity fling behavior across scrollable lists and grids
 * so fast flicks decelerate smoothly and items glide comfortably without jumping.
 */
@Composable
fun rememberSmoothFlingBehavior(
    velocityMultiplier: Float = 0.84f
): FlingBehavior {
    val defaultFling = ScrollableDefaults.flingBehavior()
    return remember(defaultFling, velocityMultiplier) {
        SmoothFlingBehavior(
            delegate = defaultFling,
            velocityMultiplier = velocityMultiplier.coerceIn(0.35f, 1.0f)
        )
    }
}

internal class SmoothFlingBehavior(
    private val delegate: FlingBehavior,
    private val velocityMultiplier: Float = 0.70f
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        val adjustedVelocity = initialVelocity * velocityMultiplier
        return with(delegate) {
            performFling(adjustedVelocity)
        }
    }
}

internal const val SMOOTH_BOTTOM_BAR_RESTORE_DELAY_MS = 2000L

/**
 * Continuous scroll-driven chrome controller that glides both top chrome (global bar + screen header)
 * and the bottom navigation bar pixel-for-pixel with content scroll, eliminating abrupt pop-in/out.
 * Preserves automatic 2-second restoration of the bottom bar whenever scrolling stops.
 */
@Stable
class SmoothScrollChromeState(
    private val scope: CoroutineScope? = null
) {
    var topBarMaxPx by mutableFloatStateOf(0f)
    var screenHeaderMaxPx by mutableFloatStateOf(0f)
    var bottomBarMaxPx by mutableFloatStateOf(0f)

    var topCollapsePx by mutableFloatStateOf(0f)
    var bottomCollapsePx by mutableFloatStateOf(0f)

    var lastScrollEventAtMs by mutableLongStateOf(0L)
    var isTopPinned by mutableStateOf(false)
    var isBottomPinned by mutableStateOf(false)
    var bottomRestoreDelayMs by mutableLongStateOf(SMOOTH_BOTTOM_BAR_RESTORE_DELAY_MS)

    private var topSettleJob: Job? = null
    private var bottomSettleJob: Job? = null
    private var lastBottomMoveDir by mutableIntStateOf(0)

    val totalTopMaxPx: Float
        get() = (topBarMaxPx + screenHeaderMaxPx).coerceAtLeast(0f)

    val effectiveTopBarCollapsePx: Float
        get() = if (isTopPinned) 0f else topCollapsePx.coerceIn(0f, topBarMaxPx.coerceAtLeast(0f))

    val effectiveScreenHeaderCollapsePx: Float
        get() = if (isTopPinned) {
            0f
        } else {
            (topCollapsePx - topBarMaxPx).coerceIn(0f, screenHeaderMaxPx.coerceAtLeast(0f))
        }

    val effectiveBottomCollapsePx: Float
        get() = if (isBottomPinned) 0f else bottomCollapsePx.coerceIn(0f, bottomBarMaxPx.coerceAtLeast(0f))

    val isBottomCollapsed: Boolean
        get() = !isBottomPinned && bottomCollapsePx > 0.5f

    fun updateTopBarMaxPx(heightPx: Float) {
        val safe = heightPx.coerceAtLeast(0f)
        if (abs(topBarMaxPx - safe) > 0.5f) {
            topBarMaxPx = safe
            topCollapsePx = topCollapsePx.coerceIn(0f, totalTopMaxPx)
        }
    }

    fun updateScreenHeaderMaxPx(heightPx: Float) {
        val safe = heightPx.coerceAtLeast(0f)
        if (abs(screenHeaderMaxPx - safe) > 0.5f) {
            screenHeaderMaxPx = safe
            topCollapsePx = topCollapsePx.coerceIn(0f, totalTopMaxPx)
        }
    }

    fun updateBottomBarMaxPx(heightPx: Float) {
        val safe = heightPx.coerceAtLeast(0f)
        if (abs(bottomBarMaxPx - safe) > 0.5f) {
            bottomBarMaxPx = safe
            bottomCollapsePx = bottomCollapsePx.coerceIn(0f, bottomBarMaxPx)
        }
    }

    /**
     * Applies pre-scroll delta to slide top chrome continuously upward on scroll-up (`deltaY < 0`)
     * or smoothly pull it back downward (`deltaY > 0`). Returns vertical offset consumed by top chrome.
     */
    fun onPreScrollDelta(deltaY: Float): Float {
        if (abs(deltaY) < 0.1f) return 0f
        var consumedY = 0f

        if (!isTopPinned && totalTopMaxPx > 0f) {
            if (deltaY < 0f && topCollapsePx < totalTopMaxPx) {
                topSettleJob?.cancel()
                val next = (topCollapsePx - deltaY).coerceAtMost(totalTopMaxPx)
                val used = next - topCollapsePx
                topCollapsePx = next
                consumedY = -used
            } else if (deltaY > 0f && topCollapsePx > 0f) {
                topSettleJob?.cancel()
                val next = (topCollapsePx - deltaY).coerceAtLeast(0f)
                val used = topCollapsePx - next
                topCollapsePx = next
                consumedY = used
            }
        }

        return consumedY
    }

    /**
     * Drives the bottom bar interactively pixel-for-pixel with content scroll deltas:
     * - Scrolling further down content (`totalVerticalDeltaY < 0`) glides the bottom bar off-screen.
     * - Scrolling downward (`totalVerticalDeltaY > 0`) progressively reveals the bottom bar interactively.
     */
    fun onPostScrollMovement(totalVerticalDeltaY: Float, nowMs: Long = System.currentTimeMillis()) {
        if (abs(totalVerticalDeltaY) < 0.75f) return
        if (isBottomPinned) {
            bottomSettleJob?.cancel()
            bottomCollapsePx = 0f
            lastBottomMoveDir = 0
            return
        }
        lastScrollEventAtMs = nowMs

        if (bottomBarMaxPx > 0f) {
            bottomSettleJob?.cancel()
            if (totalVerticalDeltaY < 0f) {
                lastBottomMoveDir = -1
                if (bottomCollapsePx < bottomBarMaxPx) {
                    bottomCollapsePx = (bottomCollapsePx - totalVerticalDeltaY).coerceIn(0f, bottomBarMaxPx)
                }
            } else {
                lastBottomMoveDir = 1
                if (bottomCollapsePx > 0f) {
                    bottomCollapsePx = (bottomCollapsePx - totalVerticalDeltaY).coerceIn(0f, bottomBarMaxPx)
                }
            }
        }
    }

    fun onScrollSettled() {
        val s = scope ?: return
        val maxTop = totalTopMaxPx
        if (!isTopPinned && maxTop > 0f && topCollapsePx in 1f..(maxTop - 1f)) {
            val target = if (topCollapsePx > maxTop * 0.48f) maxTop else 0f
            topSettleJob?.cancel()
            topSettleJob = s.launch {
                val anim = Animatable(topCollapsePx)
                anim.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                ) {
                    topCollapsePx = value
                }
            }
        }
        if (isBottomPinned) {
            bottomSettleJob?.cancel()
            bottomCollapsePx = 0f
            lastBottomMoveDir = 0
            return
        }
        val maxBottom = bottomBarMaxPx
        if (maxBottom > 0f && bottomCollapsePx in 1f..(maxBottom - 1f)) {
            val target = if (lastBottomMoveDir > 0) {
                if (bottomCollapsePx < maxBottom * 0.80f) 0f else maxBottom
            } else {
                if (bottomCollapsePx > maxBottom * 0.25f) maxBottom else 0f
            }
            bottomSettleJob?.cancel()
            bottomSettleJob = s.launch {
                val anim = Animatable(bottomCollapsePx)
                anim.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                ) {
                    bottomCollapsePx = value
                }
            }
        }
    }

    fun restoreAllSmoothly() {
        topSettleJob?.cancel()
        bottomSettleJob?.cancel()
        val s = scope
        if (s == null) {
            topCollapsePx = 0f
            bottomCollapsePx = 0f
            return
        }
        if (topCollapsePx > 0.5f) {
            topSettleJob = s.launch {
                val anim = Animatable(topCollapsePx)
                anim.animateTo(0f, tween(durationMillis = 220, easing = FastOutSlowInEasing)) {
                    topCollapsePx = value
                }
            }
        } else {
            topCollapsePx = 0f
        }
        if (bottomCollapsePx > 0.5f) {
            bottomSettleJob = s.launch {
                val anim = Animatable(bottomCollapsePx)
                anim.animateTo(0f, tween(durationMillis = 220, easing = FastOutSlowInEasing)) {
                    bottomCollapsePx = value
                }
            }
        } else {
            bottomCollapsePx = 0f
        }
    }

    fun restoreBottomSmoothly() {
        bottomSettleJob?.cancel()
        val s = scope
        if (s == null) {
            bottomCollapsePx = 0f
            return
        }
        if (bottomCollapsePx > 0.5f) {
            bottomSettleJob = s.launch {
                val anim = Animatable(bottomCollapsePx)
                anim.animateTo(0f, tween(durationMillis = 240, easing = FastOutSlowInEasing)) {
                    bottomCollapsePx = value
                }
            }
        } else {
            bottomCollapsePx = 0f
        }
    }

    fun resetImmediate() {
        topSettleJob?.cancel()
        bottomSettleJob?.cancel()
        topCollapsePx = 0f
        bottomCollapsePx = 0f
        lastBottomMoveDir = 0
    }
}

@Composable
fun rememberSmoothScrollChromeState(
    keepBottomBarVisible: Boolean = false,
    bottomBarAutoRestoreDelayMs: Long = SMOOTH_BOTTOM_BAR_RESTORE_DELAY_MS
): SmoothScrollChromeState {
    val scope = rememberCoroutineScope()
    val state = remember(scope) {
        SmoothScrollChromeState(scope).apply {
            isBottomPinned = keepBottomBarVisible
            bottomRestoreDelayMs = bottomBarAutoRestoreDelayMs.coerceAtLeast(500L)
        }
    }

    LaunchedEffect(state, keepBottomBarVisible) {
        state.isBottomPinned = keepBottomBarVisible
        if (keepBottomBarVisible) {
            state.restoreBottomSmoothly()
        }
    }

    LaunchedEffect(state, bottomBarAutoRestoreDelayMs) {
        state.bottomRestoreDelayMs = bottomBarAutoRestoreDelayMs.coerceAtLeast(500L)
    }

    // Preserves configurable automatic bottom bar restoration after scrolling stops when hiding mode is enabled
    LaunchedEffect(state) {
        snapshotFlow {
            Triple(state.lastScrollEventAtMs, state.isBottomCollapsed, state.bottomRestoreDelayMs)
        }.collectLatest { (_, collapsed, delayMs) ->
            if (collapsed && !state.isBottomPinned) {
                delay(delayMs.coerceAtLeast(500L))
                if (!state.isBottomPinned) {
                    state.restoreBottomSmoothly()
                }
            }
        }
    }

    return state
}

@Composable
fun rememberSmoothScrollChromeNestedConnection(
    state: SmoothScrollChromeState
): NestedScrollConnection {
    return remember(state) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val consumedY = state.onPreScrollDelta(available.y)
                if (abs(consumedY) > 0.1f) {
                    state.onPostScrollMovement(consumedY)
                }
                return Offset(0f, consumedY)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (abs(consumed.y) > 0.1f) {
                    state.onPostScrollMovement(consumed.y)
                } else if (available.y > 0.75f) {
                    if (state.topCollapsePx > 0f && !state.isTopPinned) {
                        val expand = available.y.coerceIn(0f, state.topCollapsePx)
                        state.topCollapsePx = (state.topCollapsePx - expand).coerceAtLeast(0f)
                    }
                    if (state.bottomCollapsePx > 0f && !state.isBottomPinned) {
                        state.onPostScrollMovement(available.y)
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                state.onScrollSettled()
                return Velocity.Zero
            }
        }
    }
}

/**
 * Slides its content smoothly upward pixel-for-pixel off the top edge of its bounds
 * as [collapsePx] grows from 0 to measured height.
 * When [forceHidden] is true without active continuous scroll (e.g., direct state toggle),
 * the content is omitted cleanly so screen semantics stay accurate.
 */
@Composable
fun CollapsibleTopChrome(
    collapsePx: () -> Float,
    onMeasuredHeightPx: (Float) -> Unit = {},
    forceHidden: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    LaunchedEffect(forceHidden) {
        if (forceHidden) {
            onMeasuredHeightPx(0f)
        }
    }
    if (forceHidden) {
        return
    }
    Box(
        modifier = modifier
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val fullHeight = placeable.height
                onMeasuredHeightPx(fullHeight.toFloat())
                val collapse = collapsePx().roundToInt().coerceIn(0, fullHeight)
                val visibleHeight = (fullHeight - collapse).coerceAtLeast(0)
                layout(placeable.width, visibleHeight) {
                    if (visibleHeight > 0) {
                        placeable.placeRelative(0, -collapse)
                    }
                }
            }
    ) {
        content()
    }
}

/**
 * Slides its content smoothly downward pixel-for-pixel off the bottom edge of its bounds
 * as [collapsePx] grows from 0 to measured height, allowing MiniPlayer above to glide seamlessly.
 */
@Composable
fun CollapsibleBottomChrome(
    collapsePx: () -> Float,
    onMeasuredHeightPx: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val fullHeight = placeable.height
                onMeasuredHeightPx(fullHeight.toFloat())
                val collapse = collapsePx().roundToInt().coerceIn(0, fullHeight)
                val visibleHeight = (fullHeight - collapse).coerceAtLeast(0)
                val visibleFraction = if (fullHeight > 0) {
                    (visibleHeight.toFloat() / fullHeight.toFloat()).coerceIn(0f, 1f)
                } else 1f
                layout(placeable.width, visibleHeight) {
                    if (visibleHeight > 0) {
                        placeable.placeRelativeWithLayer(0, 0) {
                            alpha = (0.15f + 0.85f * visibleFraction).coerceIn(0f, 1f)
                        }
                    }
                }
            }
    ) {
        content()
    }
}

/**
 * Returns the full item count immediately so Jetpack Compose Lazy lists/grids
 * virtualize natively without triggering 16ms batch recomposition cascades on low-end CPUs.
 */
@Composable
fun rememberProgressiveVisibleCount(
    totalCount: Int,
    resetKey: Any? = null,
    stepDelayMs: Long = 16L,
    initialBatch: Int = 12,
    batchStep: Int = 12
): Int {
    return totalCount.coerceAtLeast(0)
}

/**
 * Zero-overhead container wrapper: renders cards immediately without allocating
 * per-card Animatable coroutines or offscreen GPU graphicsLayer alpha passes during fast flings.
 */
@Composable
fun ProgressiveRevealBox(
    modifier: Modifier = Modifier,
    durationMillis: Int = 80,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        content()
    }
}

