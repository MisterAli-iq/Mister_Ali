package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CustomThemePalette
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight

/**
 * High-performance animated diagonal shimmer brush tuned to the active app theme
 * (Light, Dark, AMOLED Black, Royal Gold) with a subtle accent sheen.
 * Uses [rememberInfiniteTransition] (zero coroutine loops) so it is silky at 120Hz
 * and safe under Compose Robolectric manual-clock tests.
 */
@Composable
fun rememberModernShimmerBrush(
    customTheme: CustomThemePalette = LocalCustomTheme.current,
    accentColor: Color = if (customTheme.isDark) SkyBlueLight else SkyBlue,
    durationMillis: Int = 1200
): Brush {
    val transition = rememberInfiniteTransition(label = "modern_shimmer_transition")
    val shimmerProgress by transition.animateFloat(
        initialValue = -0.45f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "modern_shimmer_progress"
    )

    val baseColor = remember(customTheme) {
        if (customTheme.isDark) {
            lerp(customTheme.surfaceVariant, customTheme.surface, 0.35f)
        } else {
            lerp(customTheme.surfaceVariant, customTheme.border, 0.38f)
        }
    }
    val highlightColor = remember(customTheme, accentColor) {
        if (customTheme.isDark) {
            val lifted = lerp(customTheme.surfaceVariant, Color.White, 0.16f)
            lerp(lifted, accentColor, 0.10f)
        } else {
            val lifted = lerp(Color.White, customTheme.surface, 0.25f)
            lerp(lifted, accentColor, 0.06f)
        }
    }

    val startX = shimmerProgress * 900f
    val endX = startX + 380f
    return Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(startX, 0f),
        end = Offset(endX, 260f)
    )
}

@Composable
fun ShimmerPlaceholderBox(
    brush: Brush,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

/**
 * Lightweight animated shimmer backdrop shown behind individual video thumbnails
 * while Coil fetches the remote image over the network.
 */
@Composable
fun ThumbnailShimmerPlaceholder(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(0.dp)
) {
    val customTheme = LocalCustomTheme.current
    val accent = customTheme.artistAccent
    val brush = rememberModernShimmerBrush(
        customTheme = customTheme,
        accentColor = accent,
        durationMillis = 1280
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
            .testTag("thumbnail_shimmer_placeholder")
    )
}

/**
 * Subtle frosted glass medallion hosting [MisterModernLoadingIndicator] over
 * animated shimmer skeleton layouts so both fast-feeling YouTube-style skeletons
 * and the ✪Mister signature coexist cleanly.
 */
@Composable
fun FloatingMisterLoaderOverlay(
    accentColor: Color,
    testTag: String,
    indicatorSize: Dp = 94.dp,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val replayTick by MisterLoaderReplayController.replayTick.collectAsState()
    var isTimedOut by remember(replayTick) { mutableStateOf(false) }
    if (isTimedOut) return
    Surface(
        color = customTheme.surface.copy(alpha = if (customTheme.isDark) 0.86f else 0.90f),
        shape = CircleShape,
        shadowElevation = if (customTheme.isDark) 8.dp else 10.dp,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        modifier = modifier.padding(6.dp)
    ) {
        Box(
            modifier = Modifier.padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            MisterModernLoadingIndicator(
                size = indicatorSize,
                accentColor = accentColor,
                onTimeoutChanged = { isTimedOut = it },
                testTag = testTag
            )
        }
    }
}

/**
 * Modern YouTube-style RTL Shimmer Skeleton Feed matching the user's reference:
 * - Top pill chips row (circle icon + rounded category pills)
 * - Rounded featured hero card
 * - Full-width 16:9 video card placeholders with RTL circular avatar + 3 stacked text lines
 * - Adaptive 2-column / 3-column grid skeleton when [isGridView] is enabled
 */
@Composable
fun HomeFeedShimmerSkeleton(
    isGridView: Boolean = false,
    showTopChips: Boolean = true,
    showFeaturedBanner: Boolean = true,
    accentColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val resolvedAccent = accentColor ?: if (customTheme.isDark) SkyBlueLight else SkyBlue
    val brush = rememberModernShimmerBrush(customTheme = customTheme, accentColor = resolvedAccent)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(customTheme.background)
            .verticalScroll(rememberScrollState())
            .testTag("home_shimmer_skeleton_feed")
    ) {
        if (showTopChips) {
            ShimmerCategoryChipsRow(
                brush = brush,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }

        if (showFeaturedBanner) {
            ShimmerFeaturedHeroCard(
                brush = brush,
                borderColor = customTheme.border.copy(alpha = if (customTheme.isDark) 0.45f else 0.35f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 14.dp)
            )
        }

        if (isGridView) {
            ShimmerVideoGridBlock(
                brush = brush,
                cardCount = 6,
                customTheme = customTheme,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
            )
        } else {
            repeat(3) { index ->
                ShimmerVideoListCard(
                    brush = brush,
                    customTheme = customTheme,
                    showBottomDivider = index < 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(72.dp))
    }
}

@Composable
fun SearchResultsShimmerSkeleton(
    isGridView: Boolean = false,
    accentColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val resolvedAccent = accentColor ?: if (customTheme.isDark) SkyBlueLight else SkyBlue
    val brush = rememberModernShimmerBrush(customTheme = customTheme, accentColor = resolvedAccent)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(customTheme.background)
            .verticalScroll(rememberScrollState())
            .padding(top = 10.dp)
            .testTag("search_shimmer_skeleton_feed")
    ) {
        ShimmerCategoryChipsRow(
            brush = brush,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (isGridView) {
            ShimmerVideoGridBlock(
                brush = brush,
                cardCount = 6,
                customTheme = customTheme,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
            )
        } else {
            repeat(3) { index ->
                ShimmerVideoListCard(
                    brush = brush,
                    customTheme = customTheme,
                    showBottomDivider = index < 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun ChannelContentShimmerSkeleton(
    accentColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val resolvedAccent = accentColor ?: customTheme.artistAccent
    val brush = rememberModernShimmerBrush(customTheme = customTheme, accentColor = resolvedAccent)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("channel_shimmer_skeleton")
    ) {
        ShimmerFeaturedHeroCard(
            brush = brush,
            borderColor = customTheme.border.copy(alpha = 0.35f),
            height = 84.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 12.dp)
        )
        repeat(2) { index ->
            ShimmerVideoListCard(
                brush = brush,
                customTheme = customTheme,
                showBottomDivider = index == 0,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Compact horizontal shimmer card shown inside pagination footers while loading more videos.
 */
@Composable
fun LoadMoreShimmerCard(
    accentColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val resolvedAccent = accentColor ?: if (customTheme.isDark) SkyBlueLight else SkyBlue
    val brush = rememberModernShimmerBrush(customTheme = customTheme, accentColor = resolvedAccent)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(customTheme.surface)
            .border(0.7.dp, customTheme.border.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(10.dp)
            .testTag("load_more_shimmer_card"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShimmerPlaceholderBox(
            brush = brush,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .width(120.dp)
                .aspectRatio(16f / 9f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShimmerPlaceholderBox(
                brush = brush,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(13.dp)
            )
            ShimmerPlaceholderBox(
                brush = brush,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(11.dp)
            )
            ShimmerPlaceholderBox(
                brush = brush,
                shape = RoundedCornerShape(5.dp),
                modifier = Modifier
                    .fillMaxWidth(0.38f)
                    .height(10.dp)
            )
        }
    }
}

@Composable
private fun ShimmerCategoryChipsRow(
    brush: Brush,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Circular icon placeholder (start edge — right in RTL)
        ShimmerPlaceholderBox(
            brush = brush,
            shape = CircleShape,
            modifier = Modifier.size(34.dp)
        )
        ShimmerPlaceholderBox(
            brush = brush,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .width(84.dp)
                .height(34.dp)
        )
        ShimmerPlaceholderBox(
            brush = brush,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .width(102.dp)
                .height(34.dp)
        )
        ShimmerPlaceholderBox(
            brush = brush,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .width(64.dp)
                .height(34.dp)
        )
        ShimmerPlaceholderBox(
            brush = brush,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
        )
    }
}

@Composable
private fun ShimmerFeaturedHeroCard(
    brush: Brush,
    borderColor: Color,
    height: Dp = 102.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(brush)
            .border(0.7.dp, borderColor, RoundedCornerShape(16.dp))
    )
}

@Composable
private fun ShimmerVideoListCard(
    brush: Brush,
    customTheme: CustomThemePalette,
    showBottomDivider: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(bottom = 14.dp)) {
        // Full-width 16:9 thumbnail placeholder with subtle bottom-end duration pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(brush)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .width(44.dp)
                    .height(17.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(customTheme.background.copy(alpha = if (customTheme.isDark) 0.42f else 0.50f))
            )
        }

        // RTL Metadata row: Circular channel avatar + 3 stacked rounded bars
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            ShimmerPlaceholderBox(
                brush = brush,
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShimmerPlaceholderBox(
                    brush = brush,
                    shape = RoundedCornerShape(7.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.94f)
                        .height(14.dp)
                )
                ShimmerPlaceholderBox(
                    brush = brush,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.56f)
                        .height(13.dp)
                )
                ShimmerPlaceholderBox(
                    brush = brush,
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.30f)
                        .height(11.dp)
                )
            }
        }

        if (showBottomDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.6.dp)
                    .background(customTheme.border.copy(alpha = 0.25f))
            )
        }
    }
}

@Composable
private fun ShimmerVideoGridBlock(
    brush: Brush,
    cardCount: Int,
    customTheme: CustomThemePalette,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val columns = if (maxWidth >= 600.dp) 3 else 2
        val rows = (cardCount + columns - 1) / columns
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            repeat(rows) { rowIndex ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    repeat(columns) { colIndex ->
                        val itemIdx = rowIndex * columns + colIndex
                        if (itemIdx < cardCount) {
                            ShimmerGridVideoCard(
                                brush = brush,
                                customTheme = customTheme,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShimmerGridVideoCard(
    brush: Brush,
    customTheme: CustomThemePalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(customTheme.surface)
            .border(0.6.dp, customTheme.border.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(brush)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            ShimmerPlaceholderBox(
                brush = brush,
                shape = CircleShape,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShimmerPlaceholderBox(
                    brush = brush,
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.95f)
                        .height(11.dp)
                )
                ShimmerPlaceholderBox(
                    brush = brush,
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(10.dp)
                )
                ShimmerPlaceholderBox(
                    brush = brush,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.40f)
                        .height(9.dp)
                )
            }
        }
    }
}
