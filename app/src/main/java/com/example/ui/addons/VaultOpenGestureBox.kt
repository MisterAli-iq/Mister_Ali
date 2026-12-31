package com.example.ui.addons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.addons.AppAddonId
import com.example.addons.VaultOpenMethod
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Container that listens for the user-configured stealth gesture to open the Private Vault:
 * - [VaultOpenMethod.TOP_BUTTON]: pass-through (visible button at top opens Vault).
 * - [VaultOpenMethod.CONTINUOUS_PULL_DOWN]: continuous downward drag from the top of the screen.
 * - [VaultOpenMethod.TWO_FINGER_SPREAD_CENTER]: two-finger outward spread in the center zone.
 */
@Composable
fun VaultOpenGestureBox(
    isVaultActive: Boolean,
    openMethod: VaultOpenMethod,
    isAtTop: () -> Boolean = { true },
    onTriggerOpenVault: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    if (!isVaultActive || openMethod == VaultOpenMethod.TOP_BUTTON) {
        Box(modifier = modifier, content = content)
        return
    }

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val latestOnTrigger by rememberUpdatedState(onTriggerOpenVault)
    val latestIsAtTop by rememberUpdatedState(isAtTop)

    val pullThresholdPx = with(density) { 200.dp.toPx() }
    val spreadDeltaThresholdPx = with(density) { 68.dp.toPx() }
    val spreadVisibilityDeltaPx = with(density) { 18.dp.toPx() }

    var pullProgress by remember(openMethod) { mutableFloatStateOf(0f) }
    var spreadProgress by remember(openMethod) { mutableFloatStateOf(0f) }

    val pullNestedScroll = remember(openMethod, pullThresholdPx) {
        var accumulatedPullPx = 0f
        var triggeredInCycle = false
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (openMethod != VaultOpenMethod.CONTINUOUS_PULL_DOWN) return Offset.Zero
                if (source == NestedScrollSource.UserInput) {
                    if (available.y > 0f && latestIsAtTop()) {
                        accumulatedPullPx = (accumulatedPullPx + available.y).coerceAtLeast(0f)
                        val progress = (accumulatedPullPx / pullThresholdPx).coerceIn(0f, 1f)
                        pullProgress = progress
                        if (progress >= 1f && !triggeredInCycle) {
                            triggeredInCycle = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestOnTrigger()
                            accumulatedPullPx = 0f
                            pullProgress = 0f
                        }
                    } else if (consumed.y < 0f || available.y < 0f) {
                        accumulatedPullPx = 0f
                        pullProgress = 0f
                        triggeredInCycle = false
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                accumulatedPullPx = 0f
                pullProgress = 0f
                triggeredInCycle = false
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                accumulatedPullPx = 0f
                pullProgress = 0f
                triggeredInCycle = false
                return Velocity.Zero
            }
        }
    }

    val gestureModifier = when (openMethod) {
        VaultOpenMethod.CONTINUOUS_PULL_DOWN -> {
            Modifier
                .nestedScroll(pullNestedScroll)
                .pointerInput(openMethod, pullThresholdPx) {
                    awaitEachGesture {
                        var startPos: Offset? = null
                        var triggered = false
                        var cancelledByHorizontalOrUp = false

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) {
                                if (pullProgress > 0f) pullProgress = 0f
                                break
                            }
                            if (pressed.size > 1) {
                                // Multi-touch cancels single-finger pull tracking
                                if (pullProgress > 0f) pullProgress = 0f
                                cancelledByHorizontalOrUp = true
                                continue
                            }
                            val current = pressed.first().position
                            if (startPos == null) {
                                startPos = current
                                continue
                            }
                            if (cancelledByHorizontalOrUp || triggered) continue

                            val dy = current.y - startPos.y
                            val dx = abs(current.x - startPos.x)
                            if (dy < -12f || (dx > 28f && dy < dx * 1.4f)) {
                                cancelledByHorizontalOrUp = true
                                pullProgress = 0f
                                continue
                            }
                            if (dy > 20f && dy > dx * 1.4f && latestIsAtTop()) {
                                val progress = (dy / pullThresholdPx).coerceIn(0f, 1f)
                                if (progress > pullProgress) {
                                    pullProgress = progress
                                }
                                if (progress >= 1f && !triggered) {
                                    triggered = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    latestOnTrigger()
                                    pullProgress = 0f
                                }
                            }
                        }
                    }
                }
        }

        VaultOpenMethod.TWO_FINGER_SPREAD_CENTER -> {
            Modifier.pointerInput(openMethod, spreadDeltaThresholdPx) {
                awaitEachGesture {
                    var initialDistance: Float? = null
                    var triggered = false

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            if (spreadProgress > 0f) spreadProgress = 0f
                            break
                        }
                        if (pressed.size == 2 && !triggered) {
                            val p1 = pressed[0].position
                            val p2 = pressed[1].position
                            val midX = (p1.x + p2.x) * 0.5f
                            val midY = (p1.y + p2.y) * 0.5f
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            val height = size.height.toFloat().coerceAtLeast(1f)
                            val inCenterZone =
                                midX in (width * 0.15f)..(width * 0.85f) &&
                                    midY in (height * 0.18f)..(height * 0.82f)

                            val dist = hypot((p2.x - p1.x).toDouble(), (p2.y - p1.y).toDouble()).toFloat()

                            if (initialDistance == null) {
                                if (inCenterZone && dist > 12f) {
                                    initialDistance = dist
                                }
                            } else {
                                val baseDist = initialDistance.coerceAtLeast(1f)
                                val delta = dist - baseDist
                                val ratio = dist / baseDist

                                if (delta >= spreadVisibilityDeltaPx) {
                                    val deltaFrac = (delta / spreadDeltaThresholdPx).coerceIn(0f, 1f)
                                    val ratioFrac = ((ratio - 1f) / 0.25f).coerceIn(0f, 1f)
                                    spreadProgress = minOf(deltaFrac, ratioFrac).coerceIn(0f, 1f)
                                } else {
                                    spreadProgress = 0f
                                }

                                if (ratio >= 1.25f && delta >= spreadDeltaThresholdPx) {
                                    triggered = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    spreadProgress = 0f
                                    latestOnTrigger()
                                }
                            }
                        } else if (pressed.size != 2) {
                            if (spreadProgress > 0f) spreadProgress = 0f
                            initialDistance = null
                        }
                    }
                }
            }
        }

        VaultOpenMethod.TOP_BUTTON -> Modifier
    }

    val vaultAccentStart = AppAddonId.PRIVATE_VAULT.accentStartColor
    val vaultAccentEnd = AppAddonId.PRIVATE_VAULT.accentEndColor

    Box(modifier = modifier.then(gestureModifier)) {
        content()

        // Stealth Continuous Pull-Down Progress Pill
        val animatedPull by animateFloatAsState(
            targetValue = pullProgress,
            animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing),
            label = "vault_pull_progress"
        )
        AnimatedVisibility(
            visible = openMethod == VaultOpenMethod.CONTINUOUS_PULL_DOWN && pullProgress >= 0.35f,
            enter = fadeIn(tween(120)) + scaleIn(tween(140), initialScale = 0.9f),
            exit = fadeOut(tween(140)) + scaleOut(tween(120), targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF141824).copy(alpha = 0.94f),
                border = BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(listOf(vaultAccentStart, vaultAccentEnd))
                ),
                shadowElevation = 10.dp,
                modifier = Modifier.testTag("vault_pull_down_indicator")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(vaultAccentStart, vaultAccentEnd))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (animatedPull >= 0.92f) Icons.Default.LockOpen else Icons.Default.KeyboardDoubleArrowDown,
                                contentDescription = "فتح الخزنة",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = if (animatedPull >= 0.92f) "جاري فتح الخزنة..." else "واصل السحب لفتح الخزنة",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { animatedPull },
                        color = vaultAccentStart,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier
                            .width(150.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }

        // Stealth Two-Finger Center Spread Ring
        val animatedSpread by animateFloatAsState(
            targetValue = spreadProgress,
            animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing),
            label = "vault_spread_progress"
        )
        AnimatedVisibility(
            visible = openMethod == VaultOpenMethod.TWO_FINGER_SPREAD_CENTER && spreadProgress > 0.05f,
            enter = fadeIn(tween(110)) + scaleIn(tween(140), initialScale = 0.85f),
            exit = fadeOut(tween(140)) + scaleOut(tween(120), targetScale = 0.85f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF141824).copy(alpha = 0.94f),
                border = BorderStroke(
                    width = 1.4.dp,
                    brush = Brush.linearGradient(listOf(vaultAccentStart, vaultAccentEnd))
                ),
                shadowElevation = 14.dp,
                modifier = Modifier.testTag("vault_spread_indicator")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier.size(62.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            progress = { animatedSpread },
                            color = vaultAccentStart,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(62.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(vaultAccentStart, vaultAccentEnd))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (animatedSpread >= 0.92f) Icons.Default.LockOpen else Icons.Default.ZoomOutMap,
                                contentDescription = "توسيع لفتح الخزنة",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = vaultAccentStart,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (animatedSpread >= 0.92f) "فتح الخزنة المخفية..." else "وسّع بإصبعين لفتح الخزنة",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
