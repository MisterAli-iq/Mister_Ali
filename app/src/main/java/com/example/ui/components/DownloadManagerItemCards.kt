package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.addons.AppAddonId
import com.example.data.local.RealMediaThumbnail
import com.example.model.DownloadProgressState
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.Song
import com.example.ui.theme.CustomThemePalette
import com.example.ui.theme.SkyBlueLight
import com.example.ui.theme.YouTubeRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import com.example.data.DownloadFolderManager
import com.example.data.DownloadedVideoRecognizer
import com.example.data.RahmaCatalog

private fun resolveDownloadPublishTime(
    songPublishDate: String,
    downloadedAtMillis: Long
): String {
    return RahmaCatalog.formatRelativePublishTime(
        rawDate = songPublishDate,
        timestampMs = downloadedAtMillis
    )
}

internal fun downloadStatusColors(
    status: DownloadStatus,
    accentBlue: Color
): Pair<Color, Color> = when (status) {
    DownloadStatus.DOWNLOADING -> accentBlue.copy(alpha = 0.16f) to accentBlue
    DownloadStatus.PAUSED -> Color(0x28FF9800) to Color(0xFFFF9800)
    DownloadStatus.COMPLETED -> Color(0x242E7D32) to Color(0xFF4CAF50)
    DownloadStatus.FAILED -> YouTubeRed.copy(alpha = 0.16f) to YouTubeRed
}

@Composable
internal fun DownloadStatusBadge(
    status: DownloadStatus,
    accentBlue: Color,
    downloadId: String,
    modifier: Modifier = Modifier
) {
    val (bgColor, fgColor) = downloadStatusColors(status, accentBlue)
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        border = BorderStroke(0.6.dp, fgColor.copy(alpha = 0.5f)),
        modifier = modifier.testTag("download_status_${downloadId}")
    ) {
        Text(
            text = status.titleArabic,
            color = fgColor,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

private fun resolveRecognizedChannelName(item: DownloadedMedia, song: Song): String {
    val direct = DownloadedVideoRecognizer.sanitizeChannelName(item.channelName)
    if (direct.isNotBlank()) return direct
    return DownloadedVideoRecognizer.sanitizeChannelName(song.composer)
}

private fun formatVerifiedQualityBadge(item: DownloadedMedia): String {
    if (item.downloadType == DownloadType.AUDIO_ONLY) return ""
    val shortSide = if (item.widthPx > 0 && item.heightPx > 0) minOf(item.widthPx, item.heightPx) else 0
    val fpsInt = if (item.frameRateFps > 0f) kotlin.math.round(item.frameRateFps).toInt() else 0
    return when {
        shortSide >= 100 -> com.example.model.PreferredQuality.formatHeightWithFpsBadge(shortSide, fpsInt)
        fpsInt > 0 -> "${fpsInt}fps"
        else -> ""
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DownloadGridItemCard(
    item: DownloadedMedia,
    song: Song,
    liveState: DownloadProgressState?,
    customTheme: CustomThemePalette,
    accentBlue: Color,
    onPlayOffline: (Song) -> Unit,
    onPlayInProgress: ((Song) -> Unit)? = null,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String, Boolean) -> Unit,
    onCancel: (String) -> Unit,
    onRequestRename: (DownloadedMedia) -> Unit,
    onDelete: (DownloadedMedia) -> Unit,
    onRenewCloudDownload: (DownloadedMedia) -> Unit = {},
    isHighlightedLastPlayed: Boolean = false,
    activeAddons: Set<AppAddonId> = emptySet(),
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onStartMultiSelect: (DownloadedMedia) -> Unit = {},
    onShowInfo: (DownloadedMedia) -> Unit = {},
    onShare: (DownloadedMedia) -> Unit = {},
    onMoveToFolder: (DownloadedMedia) -> Unit = {},
    onConvertToAudio: (DownloadedMedia) -> Unit = {},
    onQuickTrimVideo: (DownloadedMedia) -> Unit = {},
    onOpenProMontage: (DownloadedMedia) -> Unit = {},
    onHideToVault: (DownloadedMedia) -> Unit = {}
) {
    val effectiveStatus = liveState?.status ?: item.status
    val effectivePercent = (liveState?.percent ?: item.progressPercent).coerceIn(0, 100)
    val effectiveSize = liveState?.sizeProgressFormatted?.takeIf { it.isNotBlank() }
        ?: item.fileSizeFormatted.ifBlank { "0 KB" }
    val effectiveSpeed = liveState?.speedFormatted.orEmpty()
    val effectiveEta = liveState?.remainingTimeFormatted.orEmpty()
    val resolvedYtId = item.youtubeVideoId.ifBlank { song.youtubeVideoId }
    val displayTitle = remember(item.title) {
        DownloadFolderManager.cleanRecognizedVideoTitle(item.title).ifBlank { item.title }
    }
    val recognizedChannelName = resolveRecognizedChannelName(item, song)
    val isCloudPending = item.isCloudOnly && liveState == null
    val resolvedThumbUri = item.thumbnailUrl.takeIf { it.isNotBlank() }
        ?: song.thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: song.externalUrl
        ?: "file://${item.localFilePath}"
    val resolvedDuration = rememberResolvedVideoDuration(
        uriString = song.resolvedStreamUrl ?: song.externalUrl,
        localFilePath = item.localFilePath.takeIf { it.isNotBlank() } ?: song.localFilePath,
        initialDurationMs = song.durationSeconds * 1000L,
        initialFormatted = item.durationFormatted.ifBlank { song.durationFormatted }
    )
    val publishTimeLabel = remember(song.publishDate, item.downloadedAt) {
        resolveDownloadPublishTime(song.publishDate, item.downloadedAt)
    }
    var showOptionsMenu by remember(item.id) { mutableStateOf(false) }

    val canPlayNow = effectiveStatus == DownloadStatus.COMPLETED ||
        effectiveStatus == DownloadStatus.DOWNLOADING ||
        effectiveStatus == DownloadStatus.PAUSED ||
        resolvedYtId.isNotBlank() ||
        item.sourceUrl.isNotBlank()
    val triggerPlay: () -> Unit = {
        if (effectiveStatus == DownloadStatus.COMPLETED) {
            onPlayOffline(song)
        } else if (canPlayNow) {
            (onPlayInProgress ?: onPlayOffline)(song)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                enabled = isSelectionMode || canPlayNow,
                onClick = {
                    if (isSelectionMode) onToggleSelect() else triggerPlay()
                },
                onLongClick = {
                    if (isSelectionMode) {
                        onToggleSelect()
                    } else {
                        showOptionsMenu = true
                    }
                }
            )
            .testTag("download_grid_card_${item.id}"),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        border = BorderStroke(
            width = when {
                isSelected -> 2.dp
                effectiveStatus == DownloadStatus.FAILED -> 0.9.dp
                isHighlightedLastPlayed -> 1.8.dp
                else -> 0.5.dp
            },
            color = when {
                isSelected -> accentBlue
                effectiveStatus == DownloadStatus.FAILED -> YouTubeRed.copy(alpha = 0.55f)
                isHighlightedLastPlayed -> accentBlue.copy(alpha = 0.85f)
                else -> customTheme.border
            }
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                RealMediaThumbnail(
                    uriString = resolvedThumbUri,
                    localFilePath = item.localFilePath.takeIf { it.isNotBlank() },
                    thumbnailLocalPath = item.thumbnailLocalPath.takeIf { it.isNotBlank() },
                    youtubeVideoId = resolvedYtId,
                    mediaType = if (item.downloadType == DownloadType.FULL_VIDEO) "VIDEO" else "AUDIO",
                    contentDescription = displayTitle,
                    targetWidthDp = 320,
                    targetHeightDp = 180,
                    modifier = Modifier.fillMaxSize()
                )

                if (isSelectionMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(24.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(if (isSelected) accentBlue else Color(0xB3000000))
                            .testTag("download_select_badge_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "محدد",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                if (isCloudPending) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xCC000000))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "سحابة",
                            color = SkyBlueLight,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (effectiveStatus != DownloadStatus.COMPLETED) {
                    // Type chip in top-start while active/paused/failed
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xCC000000))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (item.downloadType == DownloadType.FULL_VIDEO) "MP4" else "M4A",
                            color = Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (canPlayNow) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(Color(0xB3000000))
                                .testTag("download_play_while_loading_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "تشغيل أثناء التحميل",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Duration + publish age (completed) or percentage badge (in-progress) in bottom-end
                if (effectiveStatus == DownloadStatus.COMPLETED) {
                    VideoDurationAndAgeBadge(
                        durationLabel = resolvedDuration,
                        publishAgeLabel = publishTimeLabel,
                        compact = true,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xCC000000))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "$effectivePercent%",
                            color = SkyBlueLight,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(8.dp)) {
                if (effectiveStatus != DownloadStatus.COMPLETED) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DownloadStatusBadge(
                            status = effectiveStatus,
                            accentBlue = accentBlue,
                            downloadId = item.id
                        )
                        val sideLabel = if (effectiveStatus == DownloadStatus.DOWNLOADING && effectiveEta.isNotBlank()) {
                            effectiveEta
                        } else {
                            publishTimeLabel
                        }
                        if (sideLabel.isNotBlank()) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = sideLabel,
                                color = customTheme.textSecondary,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .testTag("download_publish_time_${item.id}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayTitle,
                        color = customTheme.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (effectiveStatus == DownloadStatus.DOWNLOADING) {
                        IconButton(
                            onClick = { onPause(item.id) },
                            modifier = Modifier.testTag("download_pause_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Pause,
                                contentDescription = "إيقاف مؤقت",
                                tint = accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else if (effectiveStatus == DownloadStatus.PAUSED) {
                        IconButton(
                            onClick = { onResume(item.id) },
                            modifier = Modifier.testTag("download_resume_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "استئناف التنزيل",
                                tint = Color(0xFF4CAF50),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    DownloadItemOptionsMenuButton(
                        item = item,
                        effectiveStatus = effectiveStatus,
                        expanded = showOptionsMenu,
                        onOpen = { showOptionsMenu = true },
                        onDismiss = { showOptionsMenu = false },
                        onPlay = if (canPlayNow) triggerPlay else null,
                        onResume = onResume,
                        onRetry = onRetry,
                        onCancel = onCancel,
                        onRenewCloudDownload = if (isCloudPending) {
                            {
                                showOptionsMenu = false
                                onRenewCloudDownload(item)
                            }
                        } else {
                            null
                        },
                        onRequestRename = {
                            showOptionsMenu = false
                            onRequestRename(item)
                        },
                        onDelete = {
                            showOptionsMenu = false
                            onDelete(item)
                        },
                        activeAddons = activeAddons,
                        onShowInfo = {
                            showOptionsMenu = false
                            onShowInfo(item)
                        },
                        onShare = {
                            showOptionsMenu = false
                            onShare(item)
                        },
                        onMoveToFolder = {
                            showOptionsMenu = false
                            onMoveToFolder(item)
                        },
                        onStartMultiSelect = {
                            showOptionsMenu = false
                            onStartMultiSelect(item)
                        },
                        onConvertToAudio = {
                            showOptionsMenu = false
                            onConvertToAudio(item)
                        },
                        onQuickTrimVideo = {
                            showOptionsMenu = false
                            onQuickTrimVideo(item)
                        },
                        onOpenProMontage = {
                            showOptionsMenu = false
                            onOpenProMontage(item)
                        },
                        onHideToVault = {
                            showOptionsMenu = false
                            onHideToVault(item)
                        },
                        customTheme = customTheme,
                        accentBlue = accentBlue
                    )
                }

                if (effectiveStatus == DownloadStatus.COMPLETED) {
                    if (recognizedChannelName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = recognizedChannelName,
                            color = accentBlue,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("download_channel_name_${item.id}")
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val verifiedBadge = remember(item.downloadType, item.widthPx, item.heightPx, item.frameRateFps) {
                        formatVerifiedQualityBadge(item)
                    }
                    val completedMetaLine = buildList {
                        add(if (isCloudPending) "محفوظ في السحابة" else "تم التحميل")
                        if (verifiedBadge.isNotBlank()) add(verifiedBadge)
                        if (effectiveSize.isNotBlank() && effectiveSize != "0 KB") add(effectiveSize)
                        if (publishTimeLabel.isNotBlank()) add(publishTimeLabel)
                    }.joinToString(" • ")
                    Text(
                        text = completedMetaLine,
                        color = customTheme.textSecondary,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("download_publish_time_${item.id}")
                    )
                    if (isCloudPending) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { onRenewCloudDownload(item) },
                            border = BorderStroke(0.9.dp, accentBlue),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("download_cloud_renew_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = accentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "تجديد التنزيل",
                                color = accentBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (effectiveStatus != DownloadStatus.COMPLETED) {
                    Spacer(modifier = Modifier.height(1.dp))
                    LinearProgressIndicator(
                        progress = { (effectivePercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .testTag("download_grid_progress_${item.id}"),
                        color = if (effectiveStatus == DownloadStatus.FAILED) YouTubeRed else accentBlue,
                        trackColor = customTheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = buildList {
                            add("$effectivePercent%")
                            add(effectiveSize)
                            if (effectiveStatus == DownloadStatus.DOWNLOADING && effectiveSpeed.isNotBlank()) {
                                add(effectiveSpeed)
                            }
                        }.joinToString(" • "),
                        color = accentBlue,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (effectiveStatus == DownloadStatus.FAILED && item.errorMessage.isNotBlank()) {
                        Text(
                            text = item.errorMessage,
                            color = YouTubeRed,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
internal fun DownloadListItemCard(
    item: DownloadedMedia,
    song: Song,
    liveState: DownloadProgressState?,
    customTheme: CustomThemePalette,
    accentBlue: Color,
    onPlayOffline: (Song) -> Unit,
    onPlayInProgress: ((Song) -> Unit)? = null,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String, Boolean) -> Unit,
    onCancel: (String) -> Unit,
    onRequestRename: (DownloadedMedia) -> Unit,
    onDelete: (DownloadedMedia) -> Unit,
    onRenewCloudDownload: (DownloadedMedia) -> Unit = {},
    isHighlightedLastPlayed: Boolean = false,
    activeAddons: Set<AppAddonId> = emptySet(),
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onStartMultiSelect: (DownloadedMedia) -> Unit = {},
    onShowInfo: (DownloadedMedia) -> Unit = {},
    onShare: (DownloadedMedia) -> Unit = {},
    onMoveToFolder: (DownloadedMedia) -> Unit = {},
    onConvertToAudio: (DownloadedMedia) -> Unit = {},
    onQuickTrimVideo: (DownloadedMedia) -> Unit = {},
    onOpenProMontage: (DownloadedMedia) -> Unit = {},
    onHideToVault: (DownloadedMedia) -> Unit = {}
) {
    val effectiveStatus = liveState?.status ?: item.status
    val effectivePercent = (liveState?.percent ?: item.progressPercent).coerceIn(0, 100)
    val effectiveSize = liveState?.sizeProgressFormatted?.takeIf { it.isNotBlank() }
        ?: item.fileSizeFormatted.ifBlank { "0 KB" }
    val effectiveSpeed = liveState?.speedFormatted.orEmpty()
    val effectiveEta = liveState?.remainingTimeFormatted.orEmpty()
    val resolvedYtId = item.youtubeVideoId.ifBlank { song.youtubeVideoId }
    val displayTitle = remember(item.title) {
        DownloadFolderManager.cleanRecognizedVideoTitle(item.title).ifBlank { item.title }
    }
    val recognizedChannelName = resolveRecognizedChannelName(item, song)
    val isCloudPending = item.isCloudOnly && liveState == null
    val resolvedThumbUri = item.thumbnailUrl.takeIf { it.isNotBlank() }
        ?: song.thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: song.externalUrl
        ?: "file://${item.localFilePath}"
    val resolvedDuration = rememberResolvedVideoDuration(
        uriString = song.resolvedStreamUrl ?: song.externalUrl,
        localFilePath = item.localFilePath.takeIf { it.isNotBlank() } ?: song.localFilePath,
        initialDurationMs = song.durationSeconds * 1000L,
        initialFormatted = item.durationFormatted.ifBlank { song.durationFormatted }
    )
    val publishTimeLabel = remember(song.publishDate, item.downloadedAt) {
        resolveDownloadPublishTime(song.publishDate, item.downloadedAt)
    }
    var showOptionsMenu by remember(item.id) { mutableStateOf(false) }

    val canPlayNow = effectiveStatus == DownloadStatus.COMPLETED ||
        effectiveStatus == DownloadStatus.DOWNLOADING ||
        effectiveStatus == DownloadStatus.PAUSED ||
        resolvedYtId.isNotBlank() ||
        item.sourceUrl.isNotBlank()
    val triggerPlay: () -> Unit = {
        if (effectiveStatus == DownloadStatus.COMPLETED) {
            onPlayOffline(song)
        } else if (canPlayNow) {
            (onPlayInProgress ?: onPlayOffline)(song)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isSelectionMode || canPlayNow) {
                if (isSelectionMode) onToggleSelect() else triggerPlay()
            }
            .testTag("download_list_card_${item.id}"),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        border = BorderStroke(
            width = when {
                isSelected -> 2.dp
                effectiveStatus == DownloadStatus.FAILED -> 0.9.dp
                isHighlightedLastPlayed -> 1.8.dp
                else -> 0.5.dp
            },
            color = when {
                isSelected -> accentBlue
                effectiveStatus == DownloadStatus.FAILED -> YouTubeRed.copy(alpha = 0.55f)
                isHighlightedLastPlayed -> accentBlue.copy(alpha = 0.85f)
                else -> customTheme.border
            }
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp, 54.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    RealMediaThumbnail(
                        uriString = resolvedThumbUri,
                        localFilePath = item.localFilePath.takeIf { it.isNotBlank() },
                        thumbnailLocalPath = item.thumbnailLocalPath.takeIf { it.isNotBlank() },
                        youtubeVideoId = resolvedYtId,
                        mediaType = if (item.downloadType == DownloadType.FULL_VIDEO) "VIDEO" else "AUDIO",
                        contentDescription = displayTitle,
                        targetWidthDp = 160,
                        targetHeightDp = 90,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isSelectionMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(22.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(if (isSelected) accentBlue else Color(0xB3000000))
                                .testTag("download_select_badge_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "محدد",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    if (effectiveStatus != DownloadStatus.COMPLETED && canPlayNow) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(Color(0xB3000000))
                                .testTag("download_play_while_loading_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "تشغيل أثناء التحميل",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    VideoDurationAndAgeBadge(
                        durationLabel = resolvedDuration,
                        publishAgeLabel = publishTimeLabel,
                        compact = true,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    if (effectiveStatus != DownloadStatus.COMPLETED) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DownloadStatusBadge(
                                status = effectiveStatus,
                                accentBlue = accentBlue,
                                downloadId = item.id
                            )
                            Text(
                                text = item.downloadType.titleArabic,
                                color = customTheme.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (publishTimeLabel.isNotBlank()) {
                                Text(
                                    text = publishTimeLabel,
                                    color = customTheme.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .testTag("download_publish_time_${item.id}")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                    }
                    Text(
                        text = displayTitle,
                        color = customTheme.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )
                    if (effectiveStatus == DownloadStatus.COMPLETED) {
                        if (recognizedChannelName.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = recognizedChannelName,
                                color = accentBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("download_channel_name_${item.id}")
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        val verifiedBadge = remember(item.downloadType, item.widthPx, item.heightPx, item.frameRateFps) {
                            formatVerifiedQualityBadge(item)
                        }
                        val completedMetaLine = buildList {
                            add(if (isCloudPending) "محفوظ في السحابة" else "تم التحميل")
                            if (verifiedBadge.isNotBlank()) add(verifiedBadge)
                            if (effectiveSize.isNotBlank() && effectiveSize != "0 KB") add(effectiveSize)
                            if (publishTimeLabel.isNotBlank()) add(publishTimeLabel)
                        }.joinToString(" • ")
                        Text(
                            text = completedMetaLine,
                            color = customTheme.textSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("download_publish_time_${item.id}")
                        )
                    }
                    if (effectiveStatus != DownloadStatus.COMPLETED) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when (effectiveStatus) {
                                DownloadStatus.DOWNLOADING -> buildList {
                                    add("$effectivePercent%")
                                    add(effectiveSize)
                                    if (effectiveSpeed.isNotBlank()) add(effectiveSpeed)
                                    if (effectiveEta.isNotBlank()) add("متبقي: $effectiveEta")
                                }.joinToString(" • ")
                                DownloadStatus.PAUSED -> "$effectivePercent% • $effectiveSize • متوقف مؤقتاً"
                                DownloadStatus.FAILED -> "$effectivePercent% • ${item.errorMessage.ifBlank { "تعذر إكمال التنزيل" }}"
                                DownloadStatus.COMPLETED -> ""
                            },
                            color = if (effectiveStatus == DownloadStatus.FAILED) YouTubeRed else accentBlue,
                            fontSize = 10.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                DownloadItemOptionsMenuButton(
                    item = item,
                    effectiveStatus = effectiveStatus,
                    expanded = showOptionsMenu,
                    onOpen = { showOptionsMenu = true },
                    onDismiss = { showOptionsMenu = false },
                    onPlay = if (canPlayNow) triggerPlay else null,
                    onResume = onResume,
                    onRetry = onRetry,
                    onCancel = onCancel,
                    onRenewCloudDownload = if (isCloudPending) {
                        {
                            showOptionsMenu = false
                            onRenewCloudDownload(item)
                        }
                    } else {
                        null
                    },
                    onRequestRename = {
                        showOptionsMenu = false
                        onRequestRename(item)
                    },
                    onDelete = {
                        showOptionsMenu = false
                        onDelete(item)
                    },
                    activeAddons = activeAddons,
                    onShowInfo = {
                        showOptionsMenu = false
                        onShowInfo(item)
                    },
                    onShare = {
                        showOptionsMenu = false
                        onShare(item)
                    },
                    onMoveToFolder = {
                        showOptionsMenu = false
                        onMoveToFolder(item)
                    },
                    onStartMultiSelect = {
                        showOptionsMenu = false
                        onStartMultiSelect(item)
                    },
                    onConvertToAudio = {
                        showOptionsMenu = false
                        onConvertToAudio(item)
                    },
                    onQuickTrimVideo = {
                        showOptionsMenu = false
                        onQuickTrimVideo(item)
                    },
                    onOpenProMontage = {
                        showOptionsMenu = false
                        onOpenProMontage(item)
                    },
                    onHideToVault = {
                        showOptionsMenu = false
                        onHideToVault(item)
                    },
                    customTheme = customTheme,
                    accentBlue = accentBlue
                )
            }

            if (isCloudPending && effectiveStatus == DownloadStatus.COMPLETED) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onRenewCloudDownload(item) },
                    border = BorderStroke(0.9.dp, accentBlue),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("download_cloud_renew_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = accentBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "تجديد التنزيل",
                        color = accentBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (effectiveStatus != DownloadStatus.COMPLETED) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (effectivePercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (effectiveStatus == DownloadStatus.FAILED) YouTubeRed else accentBlue,
                    trackColor = customTheme.surfaceVariant
                )

                if (effectiveStatus == DownloadStatus.DOWNLOADING ||
                    effectiveStatus == DownloadStatus.PAUSED ||
                    effectiveStatus == DownloadStatus.FAILED
                ) {
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when (effectiveStatus) {
                            DownloadStatus.DOWNLOADING -> {
                                OutlinedButton(
                                    onClick = { onPause(item.id) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    border = BorderStroke(0.8.dp, accentBlue.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("download_pause_${item.id}")
                                ) {
                                    Icon(Icons.Default.Pause, contentDescription = null, tint = accentBlue, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إيقاف مؤقت", color = accentBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            DownloadStatus.PAUSED -> {
                                Button(
                                    onClick = { onResume(item.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = accentBlue, contentColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("download_resume_${item.id}")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("استئناف", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            DownloadStatus.FAILED -> {
                                Button(
                                    onClick = { onResume(item.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50), contentColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("download_failed_inline_resume_${item.id}")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("استكمال", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            DownloadStatus.COMPLETED -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadItemOptionsMenuButton(
    item: DownloadedMedia,
    effectiveStatus: DownloadStatus,
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onPlay: (() -> Unit)? = null,
    onResume: (String) -> Unit = {},
    onRetry: (String, Boolean) -> Unit,
    onCancel: (String) -> Unit,
    onRenewCloudDownload: (() -> Unit)? = null,
    onRequestRename: () -> Unit,
    onDelete: () -> Unit,
    activeAddons: Set<AppAddonId> = emptySet(),
    onShowInfo: () -> Unit = {},
    onShare: () -> Unit = {},
    onMoveToFolder: () -> Unit = {},
    onStartMultiSelect: () -> Unit = {},
    onConvertToAudio: () -> Unit = {},
    onQuickTrimVideo: () -> Unit = {},
    onOpenProMontage: () -> Unit = {},
    onHideToVault: () -> Unit = {},
    customTheme: CustomThemePalette,
    accentBlue: Color
) {
    Box {
        IconButton(
            onClick = onOpen,
            modifier = Modifier.testTag("download_options_${item.id}")
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "خيارات الفيديو",
                tint = customTheme.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier
                .background(customTheme.surface)
                .testTag("download_options_menu_${item.id}")
        ) {
            if (onPlay != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (effectiveStatus == DownloadStatus.COMPLETED) "تشغيل الفيديو" else "تشغيل أثناء التحميل",
                            color = customTheme.textPrimary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = accentBlue
                        )
                    },
                    onClick = {
                        onDismiss()
                        onPlay()
                    },
                    modifier = Modifier.testTag("download_play_option_${item.id}")
                )
            }
            if (effectiveStatus == DownloadStatus.FAILED || effectiveStatus == DownloadStatus.PAUSED) {
                if (effectiveStatus == DownloadStatus.FAILED) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "استكمال التنزيل",
                                color = Color(0xFF4CAF50),
                                fontWeight = FontWeight.Bold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color(0xFF4CAF50)
                            )
                        },
                        onClick = {
                            onDismiss()
                            onResume(item.id)
                        },
                        modifier = Modifier.testTag("download_failed_resume_${item.id}")
                    )
                }
                DropdownMenuItem(
                    text = { Text("إعادة التحميل", color = customTheme.textPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = accentBlue
                        )
                    },
                    onClick = {
                        onDismiss()
                        onRetry(item.id, false)
                    },
                    modifier = Modifier.testTag("download_retry_${item.id}")
                )
                DropdownMenuItem(
                    text = { Text("تجديد الرابط", color = Color(0xFFFF9800)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Autorenew,
                            contentDescription = null,
                            tint = Color(0xFFFF9800)
                        )
                    },
                    onClick = {
                        onDismiss()
                        onRetry(item.id, true)
                    },
                    modifier = Modifier.testTag("download_renew_${item.id}")
                )
            }
            if (effectiveStatus != DownloadStatus.COMPLETED) {
                DropdownMenuItem(
                    text = { Text("إلغاء", color = YouTubeRed) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = YouTubeRed
                        )
                    },
                    onClick = {
                        onDismiss()
                        onCancel(item.id)
                    },
                    modifier = Modifier.testTag("download_cancel_${item.id}")
                )
            }
            if (onRenewCloudDownload != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "تجديد التنزيل",
                            color = accentBlue,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            tint = accentBlue
                        )
                    },
                    onClick = onRenewCloudDownload,
                    modifier = Modifier.testTag("download_cloud_renew_option_${item.id}")
                )
            }
            if (!item.isCloudOnly) {
                DropdownMenuItem(
                    text = { Text("إعادة تسمية", color = customTheme.textPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = accentBlue
                        )
                    },
                    onClick = onRequestRename,
                    modifier = Modifier.testTag("download_rename_${item.id}")
                )
            }
            val isCompletedLocalFile = effectiveStatus == DownloadStatus.COMPLETED && !item.isCloudOnly
            if (isCompletedLocalFile && item.downloadType == DownloadType.FULL_VIDEO && !AppAddonId.PRO_MONTAGE_STUDIO.isComingSoon) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "تعديل وتصميم الفيديو",
                            color = AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.MovieCreation,
                            contentDescription = null,
                            tint = AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor
                        )
                    },
                    onClick = onOpenProMontage,
                    modifier = Modifier.testTag("download_video_editor_${item.id}")
                )
            }
            if (isCompletedLocalFile && !AppAddonId.AUDIO_STUDIO.isComingSoon) {
                DropdownMenuItem(
                    text = { Text("تحويل إلى MP3", color = customTheme.textPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AudioFile,
                            contentDescription = null,
                            tint = AppAddonId.PRO_MONTAGE_STUDIO.accentEndColor
                        )
                    },
                    onClick = onConvertToAudio,
                    modifier = Modifier.testTag("download_audio_studio_${item.id}")
                )
            }
            if (isCompletedLocalFile) {
                DropdownMenuItem(
                    text = { Text("معلومات الفيديو", color = customTheme.textPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = Color(0xFF0EA5E9)
                        )
                    },
                    onClick = onShowInfo,
                    modifier = Modifier.testTag("download_info_${item.id}")
                )
                DropdownMenuItem(
                    text = { Text("مشاركة الملف", color = customTheme.textPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = Color(0xFF2563EB)
                        )
                    },
                    onClick = onShare,
                    modifier = Modifier.testTag("download_share_${item.id}")
                )
                DropdownMenuItem(
                    text = { Text("نقل إلى مجلد", color = customTheme.textPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.DriveFileMove,
                            contentDescription = null,
                            tint = accentBlue
                        )
                    },
                    onClick = onMoveToFolder,
                    modifier = Modifier.testTag("download_move_${item.id}")
                )
                DropdownMenuItem(
                    text = { Text("تحديد متعدد", color = customTheme.textPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = accentBlue
                        )
                    },
                    onClick = onStartMultiSelect,
                    modifier = Modifier.testTag("download_multiselect_${item.id}")
                )
            }
            if (isCompletedLocalFile && AppAddonId.PRIVATE_VAULT in activeAddons) {
                DropdownMenuItem(
                    text = { Text("إخفاء في الخزنة", color = AppAddonId.PRIVATE_VAULT.accentStartColor) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = AppAddonId.PRIVATE_VAULT.accentStartColor
                        )
                    },
                    onClick = onHideToVault,
                    modifier = Modifier.testTag("download_hide_vault_${item.id}")
                )
            }
            DropdownMenuItem(
                text = { Text("حذف", color = YouTubeRed) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = YouTubeRed
                    )
                },
                onClick = onDelete,
                modifier = Modifier.testTag("download_delete_${item.id}")
            )
        }
    }
}

@Composable
internal fun DownloadRenameDialog(
    target: DownloadedMedia,
    currentName: String,
    onNameChange: (String) -> Unit,
    customTheme: CustomThemePalette,
    accentBlue: Color,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = customTheme.surface,
        title = {
            Text(
                text = "إعادة تسمية الملف المنزّل",
                color = customTheme.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            OutlinedTextField(
                value = currentName,
                onValueChange = onNameChange,
                singleLine = true,
                label = { Text("الاسم الجديد", fontSize = 12.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentBlue,
                    unfocusedBorderColor = customTheme.border,
                    focusedTextColor = customTheme.textPrimary,
                    unfocusedTextColor = customTheme.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("download_rename_input")
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = currentName.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = accentBlue, contentColor = Color.White),
                modifier = Modifier.testTag("download_rename_confirm")
            ) {
                Text("حفظ", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("download_rename_cancel")
            ) {
                Text("إلغاء", color = customTheme.textSecondary)
            }
        }
    )
}
