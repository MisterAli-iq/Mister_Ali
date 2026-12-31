package com.example.ui.components

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.SpatialAudioOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.prayer.PrayerLiveStreamSource
import com.example.prayer.PrayerName
import com.example.prayer.PrayerOverlayBackground
import com.example.prayer.PrayerOverlayPhase
import com.example.prayer.PrayerRuntimeState
import com.example.prayer.PrayerSettings
import com.example.prayer.PrayerSupplications
import com.example.prayer.PrayerTimesCalculator
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeGold

private val PrayerGoldAccent = Color(0xFFE5C07B)
private val PrayerEmeraldAccent = Color(0xFF2EA87E)
private val PrayerDeepNightStart = Color(0xFF0B1424)
private val PrayerDeepNightMid = Color(0xFF14243D)
private val PrayerDeepNightEnd = Color(0xFF0B111C)

@Composable
fun PrayerTimeOverlay(
    runtimeState: PrayerRuntimeState,
    settings: PrayerSettings,
    onPlayKarbalaLive: (PrayerLiveStreamSource?) -> Unit,
    onPlayAdhan: () -> Unit,
    onKeepPaused: () -> Unit,
    onSnoozeFiveMinutes: () -> Unit,
    onDismissThisPrayerOnly: () -> Unit,
    onResumeNow: () -> Unit,
    onPlayPostAdhanDuaAudio: (String) -> Unit,
    modifier: Modifier = Modifier,
    isPostAdhanDuaDownloaded: Boolean = false,
    onPlayRecordedPostAdhanDua: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val customTheme = LocalCustomTheme.current

    // Optional screen dimming during Adhan, automatically restored when Adhan ends
    DisposableEffect(runtimeState.shouldDimScreen, settings.dimScreenDuringAdhan) {
        val window = activity?.window
        val previousBrightness = window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (window != null && settings.dimScreenDuringAdhan && runtimeState.shouldDimScreen) {
            runCatching {
                val attrs = window.attributes
                attrs.screenBrightness = 0.16f
                window.attributes = attrs
            }
        }
        onDispose {
            if (window != null && settings.dimScreenDuringAdhan) {
                runCatching {
                    val attrs = window.attributes
                    attrs.screenBrightness = previousBrightness
                    window.attributes = attrs
                }
            }
        }
    }

    // When Karbala Live is playing in full video player, show a sleek non-blocking floating prayer bar at top
    if (runtimeState.phase == PrayerOverlayPhase.PLAYING_KARBALA_LIVE) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("prayer_karbala_live_banner")
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xEB0E1A2C),
                    border = BorderStroke(1.dp, PrayerGoldAccent.copy(alpha = 0.5f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(PrayerGoldAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LiveTv,
                                contentDescription = "البث المباشر من كربلاء",
                                tint = PrayerGoldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = runtimeState.karbalaLiveStatusMessage ?: settings.preferredLiveStream.arabicName,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val countdownLabel = if (runtimeState.isManualResumeOnly) {
                                "اضغط استئناف للعودة إلى الفيديو السابق"
                            } else {
                                "العودة التلقائية للفيديو بعد ${PrayerTimesCalculator.formatCountdownMmSs(runtimeState.remainingPauseSeconds)}"
                            }
                            Text(
                                text = countdownLabel,
                                color = PrayerGoldAccent,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onResumeNow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrayerGoldAccent,
                                contentColor = Color(0xFF121821)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("prayer_live_resume_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "استئناف الآن",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }
        }
        return
    }

    val activePrayer = runtimeState.activePrayer ?: PrayerName.MAGHRIB
    val useDarkForeground = settings.overlayBackground != PrayerOverlayBackground.NONE ||
        customTheme.isDark

    val primaryTextColor = if (useDarkForeground) Color.White else customTheme.textPrimary
    val secondaryTextColor = if (useDarkForeground) Color(0xFFD5DFEE) else customTheme.textSecondary
    val cardContainerColor = if (useDarkForeground) Color(0xCC111C2E) else customTheme.surface

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag("prayer_time_overlay")
        ) {
            // Selectable Overlay Background: Karbala Image / Calm Color / None
            when (settings.overlayBackground) {
                PrayerOverlayBackground.KARBALA_IMAGE -> {
                    Image(
                        painter = painterResource(id = R.drawable.img_prayer_karbala_bg_1797890102133),
                        contentDescription = "خلفية كربلاء المقدسة لوقت الصلاة",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x990A1220),
                                        Color(0xCC0D1829),
                                        Color(0xF208101C)
                                    )
                                )
                            )
                    )
                }
                PrayerOverlayBackground.CALM_COLOR -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        PrayerDeepNightStart,
                                        PrayerDeepNightMid,
                                        PrayerDeepNightEnd
                                    )
                                )
                            )
                    )
                }
                PrayerOverlayBackground.NONE -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(customTheme.background)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Row: Preview / City Badge & Dismiss Only This Prayer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = PrayerGoldAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, PrayerGoldAccent.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mosque,
                                contentDescription = null,
                                tint = PrayerGoldAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (runtimeState.isPreviewMode) {
                                    "معاينة تجريبية • ${settings.cityName}"
                                } else {
                                    settings.cityName
                                },
                                color = if (useDarkForeground) PrayerGoldAccent else Color(0xFF9C7422),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismissThisPrayerOnly,
                        modifier = Modifier.testTag("prayer_overlay_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "تجاهل هذه الصلاة فقط",
                            tint = primaryTextColor
                        )
                    }
                }

                // Prayer Header & Time
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(PrayerGoldAccent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (runtimeState.phase == PrayerOverlayPhase.DEFERRED_CALL_WAITING) {
                            Icons.Filled.PhoneInTalk
                        } else {
                            Icons.Filled.Mosque
                        },
                        contentDescription = activePrayer.announcementPhrase,
                        tint = PrayerGoldAccent,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Text(
                    text = activePrayer.announcementPhrase,
                    color = primaryTextColor,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("prayer_overlay_title")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccessTime,
                        contentDescription = null,
                        tint = PrayerGoldAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "وقت الأذان: ${runtimeState.activePrayerTimeFormatted}",
                        color = PrayerGoldAccent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("prayer_overlay_time")
                    )
                }

                // Saved Video Context Chip
                val savedTitle = runtimeState.savedSnapshot?.songTitle
                if (!savedTitle.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cardContainerColor,
                        border = BorderStroke(1.dp, PrayerGoldAccent.copy(alpha = 0.22f))
                    ) {
                        Text(
                            text = "تم إيقاف «$savedTitle» مؤقتاً وحفظ موضع التشغيل",
                            color = secondaryTextColor,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                // Active Call Deferred Banner
                AnimatedVisibility(
                    visible = runtimeState.phase == PrayerOverlayPhase.DEFERRED_CALL_WAITING,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                        border = BorderStroke(1.dp, PrayerGoldAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "توجد مكالمة جارية حالياً",
                                color = PrayerGoldAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "تم تأجيل تشغيل الأذان تلقائياً وسيعمل فور انتهاء المكالمة.",
                                color = secondaryTextColor,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Active Adhan Playing Indicator
                if (runtimeState.phase == PrayerOverlayPhase.PLAYING_ADHAN) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                        border = BorderStroke(1.dp, PrayerEmeraldAccent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_adhan_playing_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = PrayerEmeraldAccent
                                )
                                Text(
                                    text = "يرفع الآن صوت الأذان",
                                    color = PrayerEmeraldAccent,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${settings.selectedMuezzin.arabicName} • ${if (settings.playFullAdhan) "أذان كامل" else "بداية الأذان"}",
                                color = secondaryTextColor,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                            if (settings.dndMuteAppDuringPrayer) {
                                Text(
                                    text = "وضع عدم الإزعاج مفعّل لكتم أصوات التطبيق",
                                    color = PrayerGoldAccent.copy(alpha = 0.85f),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }

                // Countdown Card (Visible in PAUSED_COUNTDOWN or SUGGESTION_PROMPT with active duration)
                if (runtimeState.phase == PrayerOverlayPhase.PAUSED_COUNTDOWN) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                        border = BorderStroke(1.dp, PrayerGoldAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_countdown_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (runtimeState.isManualResumeOnly) {
                                    "الفيديو متوقف مؤقتاً حتى تضغط زر الاستئناف"
                                } else {
                                    "الوقت المتبقي قبل الاستئناف التلقائي"
                                },
                                color = secondaryTextColor,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                            if (!runtimeState.isManualResumeOnly) {
                                Text(
                                    text = PrayerTimesCalculator.formatCountdownMmSs(runtimeState.remainingPauseSeconds),
                                    color = PrayerGoldAccent,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.testTag("prayer_countdown_timer")
                                )
                            }
                            Button(
                                onClick = onResumeNow,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PrayerGoldAccent,
                                    contentColor = Color(0xFF101824)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("prayer_resume_now_button")
                            ) {
                                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "استئناف الآن",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // 3 Clear Primary Prayer Choices
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                    border = BorderStroke(1.dp, PrayerGoldAccent.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "اختر ما ترغب به الآن:",
                            color = secondaryTextColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        // Option 1: Karbala Live Stream
                        Button(
                            onClick = { onPlayKarbalaLive(null) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrayerGoldAccent,
                                contentColor = Color(0xFF121821)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 54.dp)
                                .testTag("prayer_option_karbala_live")
                        ) {
                            Icon(imageVector = Icons.Filled.LiveTv, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تشغيل البث المباشر من كربلاء",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = settings.preferredLiveStream.arabicName +
                                        if (settings.liveStreamAudioOnly) " • صوت فقط" else " • فيديو مباشر",
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Option 2: Play Adhan
                        Button(
                            onClick = onPlayAdhan,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrayerEmeraldAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 54.dp)
                                .testTag("prayer_option_play_adhan")
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تشغيل الأذان",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = settings.selectedMuezzin.arabicName,
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Option 3: Keep Video Paused
                        OutlinedButton(
                            onClick = onKeepPaused,
                            border = BorderStroke(1.dp, PrayerGoldAccent.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("prayer_option_keep_paused")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PauseCircle,
                                contentDescription = null,
                                tint = PrayerGoldAccent
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "إبقاء الفيديو متوقفاً مؤقتاً",
                                color = primaryTextColor,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Post-Adhan Dua & Optional Short Ta'qibat Card
                if (settings.postAdhanDuaEnabled &&
                    (runtimeState.phase == PrayerOverlayPhase.POST_ADHAN_DUA ||
                        runtimeState.phase == PrayerOverlayPhase.PAUSED_COUNTDOWN ||
                        runtimeState.phase == PrayerOverlayPhase.PLAYING_ADHAN)
                ) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                        border = BorderStroke(1.dp, PrayerGoldAccent.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_post_adhan_dua_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = PrayerSupplications.POST_ADHAN_DUA_TITLE,
                                    color = PrayerGoldAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (onPlayRecordedPostAdhanDua != null) {
                                        TextButton(
                                            onClick = onPlayRecordedPostAdhanDua,
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("prayer_play_recorded_dua_overlay_button")
                                        ) {
                                            Text(
                                                text = if (isPostAdhanDuaDownloaded) "صوت مسجّل (محمّل)" else "صوت مسجّل",
                                                color = PrayerEmeraldAccent,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = { onPlayPostAdhanDuaAudio(PrayerSupplications.POST_ADHAN_DUA_TEXT) },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("prayer_play_dua_audio_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "قراءة الدعاء صوتياً",
                                            tint = PrayerGoldAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (runtimeState.isPostAdhanDuaSpeaking) "جاري القراءة..." else "استماع",
                                            color = PrayerGoldAccent,
                                            fontSize = 12.5.sp
                                        )
                                    }
                                }
                            }
                            Text(
                                text = PrayerSupplications.POST_ADHAN_DUA_TEXT,
                                color = primaryTextColor,
                                fontSize = 13.5.sp,
                                lineHeight = 22.sp
                            )
                            if (settings.postPrayerTaqibatEnabled) {
                                Text(
                                    text = "تعقيبات قصيرة: ${PrayerSupplications.SHORT_TAQIBAT.first().first} — ${PrayerSupplications.SHORT_TAQIBAT.first().second}",
                                    color = secondaryTextColor,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }

                // Optional Religious Occasion Banner
                val occasion = runtimeState.activeOccasion
                if (settings.religiousOccasionsAlertEnabled && occasion != null) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                        border = BorderStroke(1.dp, YouTubeGold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_occasion_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = YouTubeGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = occasion.titleArabic,
                                    color = YouTubeGold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Text(
                                text = "${occasion.recommendedDuaTitle}: ${occasion.recommendedDuaText}",
                                color = secondaryTextColor,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp
                            )
                            TextButton(
                                onClick = { onPlayKarbalaLive(occasion.suggestedLiveSource) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    text = "تشغيل البث المقترح للمناسبة (${occasion.suggestedLiveSource.arabicName})",
                                    color = PrayerGoldAccent,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Secondary Controls: Snooze 5 Min, Resume Now, Dismiss This Prayer Only
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSnoozeFiveMinutes,
                        border = BorderStroke(1.dp, secondaryTextColor.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("prayer_snooze_5min_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Snooze,
                            contentDescription = null,
                            tint = primaryTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ذكّرني بعد 5 دقائق",
                            color = primaryTextColor,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onDismissThisPrayerOnly,
                        border = BorderStroke(1.dp, secondaryTextColor.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("prayer_dismiss_this_only_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SpatialAudioOff,
                            contentDescription = null,
                            tint = primaryTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تجاهل هذه الصلاة فقط",
                            color = primaryTextColor,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (runtimeState.phase != PrayerOverlayPhase.PAUSED_COUNTDOWN) {
                    TextButton(
                        onClick = onResumeNow,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("prayer_secondary_resume_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = PrayerGoldAccent
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "استئناف الفيديو الآن",
                            color = PrayerGoldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}
