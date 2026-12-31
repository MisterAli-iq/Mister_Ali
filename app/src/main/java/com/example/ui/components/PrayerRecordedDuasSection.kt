package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.prayer.DuaPlaybackMode
import com.example.prayer.PrayerDuaAudioManager
import com.example.prayer.PrayerDuaDownloadState
import com.example.prayer.PrayerDuaDownloadStatus
import com.example.prayer.PrayerDuaLibraryState
import com.example.prayer.PrayerDuaTrack
import com.example.prayer.PrayerSupplications
import com.example.ui.theme.LocalCustomTheme

private val DuaGoldAccent = Color(0xFFE5C07B)
private val DuaEmeraldAccent = Color(0xFF2EA87E)
private val DuaErrorAccent = Color(0xFFE57373)

@Composable
fun PrayerRecordedDuasSection(
    duaLibraryState: PrayerDuaLibraryState,
    onPlayRecordedDua: (PrayerDuaTrack) -> Unit,
    onTogglePlayPause: () -> Unit,
    onStopAudio: () -> Unit,
    onDownloadDua: (PrayerDuaTrack) -> Unit,
    onCancelDownload: (String) -> Unit,
    onDeleteDownloadedDua: (String) -> Unit,
    onSpeakDuaText: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val tracks = PrayerSupplications.RECORDED_DUAS
    val activeTrack = tracks.firstOrNull { it.id == duaLibraryState.activeDuaId }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        border = BorderStroke(1.dp, DuaGoldAccent.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("prayer_recorded_duas_section")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.RecordVoiceOver,
                        contentDescription = null,
                        tint = DuaGoldAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "الأدعية المسجّلة بالأصوات",
                            color = customTheme.textPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "استمع مباشرة أو نزّل الصوت للتشغيل بدون إنترنت",
                            color = customTheme.textSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = DuaEmeraldAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, DuaEmeraldAccent.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "${duaLibraryState.downloadedCount}/${tracks.size} محمّل",
                        color = DuaEmeraldAccent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Mini Now Playing Bar
            if (activeTrack != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DuaGoldAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, DuaGoldAccent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prayer_dua_now_playing_bar")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = DuaGoldAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = activeTrack.titleArabic,
                                        color = customTheme.textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val modeText = when (duaLibraryState.playbackMode) {
                                        DuaPlaybackMode.RECORDED_OFFLINE -> "صوت مسجل محمّل • بدون إنترنت"
                                        DuaPlaybackMode.RECORDED_ONLINE -> if (duaLibraryState.isBuffering) {
                                            "جاري تحضير الصوت المسجل..."
                                        } else {
                                            "صوت مسجل مباشر • ${activeTrack.reciterArabic}"
                                        }
                                        DuaPlaybackMode.TTS_VOICE -> "قراءة نصية آلية"
                                        DuaPlaybackMode.NONE -> ""
                                    }
                                    Text(
                                        text = modeText,
                                        color = DuaGoldAccent,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (duaLibraryState.isBuffering) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp)
                                            .size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = DuaGoldAccent
                                    )
                                } else {
                                    IconButton(
                                        onClick = onTogglePlayPause,
                                        modifier = Modifier.testTag("dua_mini_toggle_play")
                                    ) {
                                        Icon(
                                            imageVector = if (duaLibraryState.isPlaying) {
                                                Icons.Filled.Pause
                                            } else {
                                                Icons.Filled.PlayArrow
                                            },
                                            contentDescription = if (duaLibraryState.isPlaying) "إيقاف مؤقت" else "تشغيل",
                                            tint = DuaGoldAccent
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onStopAudio,
                                    modifier = Modifier.testTag("dua_mini_stop")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Stop,
                                        contentDescription = "إيقاف التشغيل",
                                        tint = customTheme.textPrimary
                                    )
                                }
                            }
                        }

                        if (duaLibraryState.durationMs > 0L) {
                            val progress = (duaLibraryState.currentPositionMs.toFloat() /
                                duaLibraryState.durationMs.toFloat()).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { progress },
                                color = DuaGoldAccent,
                                trackColor = customTheme.border.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = PrayerDuaAudioManager.formatDurationMs(duaLibraryState.currentPositionMs),
                                    color = customTheme.textSecondary,
                                    fontSize = 10.5.sp
                                )
                                Text(
                                    text = PrayerDuaAudioManager.formatDurationMs(duaLibraryState.durationMs),
                                    color = customTheme.textSecondary,
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                    }
                }
            }

            // Recorded Duas List
            tracks.forEachIndexed { index, track ->
                val dlState = duaLibraryState.downloads[track.id]
                    ?: PrayerDuaDownloadState(duaId = track.id)
                val isThisActive = duaLibraryState.activeDuaId == track.id
                val isThisPlayingRecorded = isThisActive &&
                    duaLibraryState.playbackMode != DuaPlaybackMode.TTS_VOICE &&
                    duaLibraryState.isPlaying
                val isThisBuffering = isThisActive && duaLibraryState.isBuffering

                RecordedDuaItemCard(
                    track = track,
                    downloadState = dlState,
                    isPlayingRecorded = isThisPlayingRecorded,
                    isBuffering = isThisBuffering,
                    onPlayRecorded = { onPlayRecordedDua(track) },
                    onDownload = { onDownloadDua(track) },
                    onCancelDownload = { onCancelDownload(track.id) },
                    onDeleteDownload = { onDeleteDownloadedDua(track.id) },
                    onSpeakText = { onSpeakDuaText(track.id, track.duaText) }
                )

                if (index < tracks.lastIndex) {
                    HorizontalDivider(color = customTheme.border.copy(alpha = 0.3f))
                }
            }
        }
    }
}

@Composable
private fun RecordedDuaItemCard(
    track: PrayerDuaTrack,
    downloadState: PrayerDuaDownloadState,
    isPlayingRecorded: Boolean,
    isBuffering: Boolean,
    onPlayRecorded: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onDeleteDownload: () -> Unit,
    onSpeakText: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    var textExpanded by remember(track.id) { mutableStateOf(track.id == PrayerSupplications.POST_ADHAN_DUA_ID) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isPlayingRecorded) {
            DuaGoldAccent.copy(alpha = 0.10f)
        } else {
            customTheme.surfaceVariant.copy(alpha = 0.42f)
        },
        border = if (isPlayingRecorded) {
            BorderStroke(1.dp, DuaGoldAccent.copy(alpha = 0.55f))
        } else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dua_track_card_${track.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top info row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.titleArabic,
                        color = customTheme.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${track.reciterArabic} • ${track.categoryArabic}",
                        color = customTheme.textSecondary,
                        fontSize = 11.5.sp
                    )
                }

                if (downloadState.isDownloaded) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = DuaEmeraldAccent.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "محمّل للعمل بدون إنترنت",
                                tint = DuaEmeraldAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            val sizeLabel = PrayerDuaAudioManager.formatFileSizeArabic(downloadState.fileSizeBytes)
                            Text(
                                text = if (sizeLabel.isNotBlank()) "محمّل • $sizeLabel" else "محمّل",
                                color = DuaEmeraldAccent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Download progress bar if active
            if (downloadState.status == PrayerDuaDownloadStatus.RESOLVING ||
                downloadState.status == PrayerDuaDownloadStatus.DOWNLOADING
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (downloadState.status == PrayerDuaDownloadStatus.RESOLVING) {
                                "جاري تحضير رابط الصوت المسجل..."
                            } else {
                                "جاري التنزيل... ${(downloadState.progress * 100).toInt()}%"
                            },
                            color = DuaGoldAccent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = onCancelDownload,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dua_cancel_download_${track.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "إلغاء التنزيل",
                                tint = DuaErrorAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(text = "إلغاء", color = DuaErrorAccent, fontSize = 11.5.sp)
                        }
                    }
                    if (downloadState.status == PrayerDuaDownloadStatus.RESOLVING) {
                        LinearProgressIndicator(
                            color = DuaGoldAccent,
                            trackColor = customTheme.border.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                        )
                    } else {
                        LinearProgressIndicator(
                            progress = { downloadState.progress.coerceIn(0f, 1f) },
                            color = DuaEmeraldAccent,
                            trackColor = customTheme.border.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                        )
                    }
                }
            } else if (downloadState.status == PrayerDuaDownloadStatus.ERROR && !downloadState.errorMessage.isNullOrBlank()) {
                Text(
                    text = downloadState.errorMessage,
                    color = DuaErrorAccent,
                    fontSize = 11.sp
                )
            }

            // Expandable Arabic text
            AnimatedVisibility(visible = textExpanded) {
                Text(
                    text = track.duaText,
                    color = customTheme.textSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            // Action Buttons Row (all >= 48.dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPlayRecorded,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPlayingRecorded) DuaEmeraldAccent else DuaGoldAccent,
                        contentColor = if (isPlayingRecorded) Color.White else Color(0xFF101824)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("dua_play_recorded_${track.id}")
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF101824)
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlayingRecorded) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when {
                            isBuffering -> "جاري التحضير..."
                            isPlayingRecorded -> "إيقاف مؤقت"
                            downloadState.isDownloaded -> "تشغيل (بدون نت)"
                            else -> "تشغيل الصوت"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (downloadState.isDownloaded) {
                    IconButton(
                        onClick = onDeleteDownload,
                        modifier = Modifier.testTag("dua_delete_${track.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "حذف الملف المحمّل لـ ${track.titleArabic}",
                            tint = DuaErrorAccent
                        )
                    }
                } else {
                    val isBusy = downloadState.status == PrayerDuaDownloadStatus.DOWNLOADING ||
                        downloadState.status == PrayerDuaDownloadStatus.RESOLVING
                    OutlinedButton(
                        onClick = onDownload,
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, DuaEmeraldAccent.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("dua_download_${track.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "تنزيل ${track.titleArabic}",
                            tint = DuaEmeraldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "تنزيل",
                            color = DuaEmeraldAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                IconButton(
                    onClick = onSpeakText,
                    modifier = Modifier.testTag("dua_tts_${track.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "قراءة نصية لـ ${track.titleArabic}",
                        tint = DuaGoldAccent
                    )
                }

                IconButton(
                    onClick = { textExpanded = !textExpanded },
                    modifier = Modifier.testTag("dua_expand_text_${track.id}")
                ) {
                    Icon(
                        imageVector = if (textExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (textExpanded) "إخفاء النص" else "عرض النص",
                        tint = customTheme.textSecondary
                    )
                }
            }
        }
    }
}
