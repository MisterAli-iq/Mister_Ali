package com.example.ui.components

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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.cache.AppCacheManager
import com.example.data.remote.PremiereMetadataParser
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.delay

/**
 * Live-ticking Premiere countdown pill badge shown on video cards (Home, Search, Channel, Grid)
 * whenever a video is recognized as an upcoming scheduled Premiere ("عرض أول").
 */
@Composable
fun PremiereCardBadge(
    premiereStartTimeMs: Long,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    var nowMs by remember(premiereStartTimeMs) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(premiereStartTimeMs) {
        if (premiereStartTimeMs <= 0L) return@LaunchedEffect
        while (nowMs < premiereStartTimeMs + 2_000L) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "premiere_badge_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "premiere_dot_alpha"
    )

    val isLiveNow = premiereStartTimeMs > 0L && nowMs >= premiereStartTimeMs
    val badgeText = when {
        isLiveNow -> "يُعرض الآن"
        premiereStartTimeMs > 0L -> "عرض أول • ${PremiereMetadataParser.formatCountdownArabic(premiereStartTimeMs, nowMs)}"
        else -> "عرض أول"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xEBCC181E),
                        Color(0xEB8E1B4D)
                    )
                )
            )
            .border(
                width = 0.8.dp,
                color = YouTubeGold.copy(alpha = 0.65f),
                shape = RoundedCornerShape(6.dp)
            )
            .padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 2.5.dp else 4.dp
            )
            .testTag("premiere_countdown_badge")
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 6.dp else 7.dp)
                .clip(CircleShape)
                .background(if (isLiveNow) Color(0xFF4ADE80) else YouTubeGold.copy(alpha = dotAlpha))
        )
        Text(
            text = badgeText,
            color = Color.White,
            style = TextStyle(
                fontSize = if (compact) 9.5.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Full-bleed waiting room overlay displayed inside the video player when opening an upcoming
 * YouTube Premiere ("عرض أول"), featuring a live second-by-second countdown, scheduled release
 * time, reminder toggle, and automatic playback start the moment the countdown hits zero.
 */
@Composable
fun PremiereCountdownPlayerOverlay(
    title: String,
    thumbnailUrl: String?,
    premiereStartTimeMs: Long,
    statusMessage: String?,
    onRefreshNow: () -> Unit,
    onRemindMe: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMs by remember(premiereStartTimeMs) { mutableLongStateOf(System.currentTimeMillis()) }
    var autoTriggeredZero by remember(premiereStartTimeMs) { mutableStateOf(false) }

    LaunchedEffect(premiereStartTimeMs) {
        if (premiereStartTimeMs <= 0L) return@LaunchedEffect
        while (true) {
            val current = System.currentTimeMillis()
            nowMs = current
            if (current >= premiereStartTimeMs && !autoTriggeredZero) {
                autoTriggeredZero = true
                delay(800L)
                onRefreshNow()
                break
            }
            delay(1_000L)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "premiere_player_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "premiere_player_dot"
    )

    val countdownText = PremiereMetadataParser.formatCountdownArabic(premiereStartTimeMs, nowMs)
    val scheduleText = if (premiereStartTimeMs > 0L) {
        "موعد العرض الأول: ${PremiereMetadataParser.formatScheduledDateTimeArabic(premiereStartTimeMs, nowMs)}"
    } else {
        statusMessage?.takeIf { it.isNotBlank() } ?: "سيبدأ تشغيل الفيديو تلقائياً فور انتهاء العد التنازلي"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0E))
            .testTag("premiere_player_overlay"),
        contentAlignment = Alignment.Center
    ) {
        if (!thumbnailUrl.isNullOrBlank()) {
            val sizedBackdrop = AppCacheManager.rememberSizedImageModel(
                rawUrl = thumbnailUrl,
                widthDp = 420,
                heightDp = 236,
                compactCard = true
            )
            AsyncImage(
                model = sizedBackdrop ?: thumbnailUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                alpha = 0.28f
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xAA0C0D12),
                            Color(0xCC0D0A14),
                            Color(0xEE08080C)
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Top glowing Premiere pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(YouTubeRed.copy(alpha = 0.92f), Color(0xFF9C1B58))
                        )
                    )
                    .border(1.dp, YouTubeGold.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(YouTubeGold.copy(alpha = dotAlpha))
                )
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "عرض أول قادم",
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Big live digital countdown
            Text(
                text = countdownText,
                color = Color.White,
                style = TextStyle(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                    fontFeatureSettings = "tnum"
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.testTag("premiere_player_countdown_text")
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = scheduleText,
                color = YouTubeGold,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onRemindMe,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = YouTubeRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("premiere_remind_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "تذكيرني",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onRefreshNow,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("premiere_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "تحديث الآن",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
