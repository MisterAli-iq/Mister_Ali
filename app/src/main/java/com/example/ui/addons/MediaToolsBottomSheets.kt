package com.example.ui.addons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.addons.AppAddonId
import com.example.addons.MediaDetailedInfo
import com.example.addons.MediaProcessingEngine
import com.example.addons.MediaProcessingResult
import com.example.addons.MediaTargetItem
import com.example.data.local.RealMediaThumbnail
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun MediaInfoDetailDialog(
    target: MediaTargetItem,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val accent = Color(0xFF0EA5E9)
    val accentEnd = Color(0xFF2563EB)
    var info by remember(target.id) { mutableStateOf<MediaDetailedInfo?>(null) }

    LaunchedEffect(target.id) {
        info = MediaProcessingEngine.inspectMediaInfo(context, target)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = customTheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("media_info_detail_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(accent, accentEnd)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "معلومات وتفاصيل الملف",
                            color = customTheme.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("media_info_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = customTheme.textSecondary)
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

                val details = info
                if (details == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = accent)
                    }
                } else {
                    Text(
                        text = details.title,
                        color = customTheme.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )

                    // Highlight telemetry tiles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InfoMetricTile("الدقة الفعلية", details.resolutionLabel, accent, Modifier.weight(1f))
                        InfoMetricTile("الإطارات الفعلية", details.frameRateFormatted, Color(0xFF8B5CF6), Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InfoMetricTile("المدة", details.durationFormatted.ifBlank { "—" }, Color(0xFF10B981), Modifier.weight(1f))
                        InfoMetricTile("الحجم", details.fileSizeFormatted.ifBlank { "—" }, Color(0xFFEC4899), Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InfoMetricTile("معدل البت", details.bitrateFormatted, Color(0xFFF59E0B), Modifier.weight(1f))
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = customTheme.surfaceVariant,
                        border = BorderStroke(0.6.dp, customTheme.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (details.channelName.isNotBlank()) {
                                InfoKeyValueRow("القناة / الناشر", details.channelName)
                            }
                            InfoKeyValueRow("النوع", details.mediaType)
                            InfoKeyValueRow("الصيغة", details.mimeType)
                            InfoKeyValueRow("الإطارات", details.frameRateFormatted)
                            InfoKeyValueRow("المجلد", details.folderName)
                            if (details.dateFormatted.isNotBlank()) {
                                InfoKeyValueRow("التاريخ", details.dateFormatted)
                            }
                            InfoKeyValueRow("المسار", details.storagePath)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onShare()
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("media_info_share_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("مشاركة الملف", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("تم", color = customTheme.textPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(text = label, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                color = customTheme.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InfoKeyValueRow(label: String, value: String) {
    val customTheme = LocalCustomTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = customTheme.textSecondary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(100.dp)
        )
        Text(
            text = value,
            color = customTheme.textPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoveFolderDialog(
    target: MediaTargetItem,
    onConfirmMove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accent = Color(0xFF0EA5E9)
    var folderName by remember(target.id) { mutableStateOf(target.folderName.ifBlank { "مقاطع مميزة" }) }
    val presets = listOf("مقاطع مميزة", "حالات وريلز", "موسيقى وصوت", "أرشيف خاص")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = customTheme.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .testTag("move_folder_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "نقل الملف إلى مجلد",
                            color = customTheme.textPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = customTheme.textSecondary)
                    }
                }

                Text(
                    text = target.cleanTitle,
                    color = customTheme.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        val selected = folderName == preset
                        Surface(
                            onClick = { folderName = preset },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accent else customTheme.surfaceVariant,
                            border = BorderStroke(0.8.dp, if (selected) accent else customTheme.border),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = preset,
                                    color = if (selected) Color.White else customTheme.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    singleLine = true,
                    label = { Text("اسم المجلد الوجهة", fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = customTheme.border,
                        focusedTextColor = customTheme.textPrimary,
                        unfocusedTextColor = customTheme.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("move_folder_name_input")
                )

                Button(
                    onClick = {
                        if (folderName.trim().isNotEmpty()) {
                            onConfirmMove(folderName.trim())
                            onDismiss()
                        }
                    },
                    enabled = folderName.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("move_folder_confirm_button")
                ) {
                    Text("نقل الآن", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun QuickVideoEditorSheet(
    target: MediaTargetItem,
    onExportCompleted: (MediaProcessingResult) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val accent = AppAddonId.VIDEO_EDITOR.accentStartColor
    val scope = rememberCoroutineScope()

    var totalDurationMs by remember(target.id) { mutableStateOf(target.durationMs.coerceAtLeast(10_000L)) }
    var trimRange by remember(target.id) { mutableStateOf(0f..totalDurationMs.toFloat()) }
    var muteAudio by remember(target.id) { mutableStateOf(false) }
    var outputName by remember(target.id) { mutableStateOf("${target.cleanTitle} (مقصوص)") }
    var isProcessing by remember(target.id) { mutableStateOf(false) }
    var progressPercent by remember(target.id) { mutableIntStateOf(0) }
    var errorMsg by remember(target.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(target.id) {
        val info = MediaProcessingEngine.inspectMediaInfo(context, target)
        if (info.durationMs > 1_000L) {
            totalDurationMs = info.durationMs
            trimRange = 0f..info.durationMs.toFloat()
        }
    }

    Dialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = customTheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .testTag("quick_video_editor_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            AppAddonId.VIDEO_EDITOR.accentStartColor,
                                            AppAddonId.VIDEO_EDITOR.accentEndColor
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.ContentCut, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "محرر وقص الفيديو السريع",
                                color = customTheme.textPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "قص فوري بدون فقدان الجودة",
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (!isProcessing) onDismiss() },
                        modifier = Modifier.testTag("video_editor_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = customTheme.textSecondary)
                    }
                }

                // Video Preview Frame
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    RealMediaThumbnail(
                        uriString = target.uriString,
                        localFilePath = target.localFilePath.takeIf { it.isNotBlank() },
                        thumbnailLocalPath = target.thumbnailPath.takeIf { it.isNotBlank() },
                        youtubeVideoId = target.youtubeVideoId,
                        mediaType = "VIDEO",
                        contentDescription = target.cleanTitle,
                        targetWidthDp = 360,
                        targetHeightDp = 200,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xCC000000),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(8.dp)
                    ) {
                        val selectedDur = (trimRange.endInclusive - trimRange.start).toLong().coerceAtLeast(0L)
                        Text(
                            text = "المقطع المحدد: ${MediaProcessingEngine.formatDurationMs(selectedDur)}",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // Dual-Handle Trimmer
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = customTheme.surfaceVariant,
                    border = BorderStroke(0.7.dp, customTheme.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "البداية: ${MediaProcessingEngine.formatDurationMs(trimRange.start.toLong())}",
                                color = accent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "النهاية: ${MediaProcessingEngine.formatDurationMs(trimRange.endInclusive.toLong())}",
                                color = accent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        RangeSlider(
                            value = trimRange,
                            onValueChange = { updated ->
                                if (updated.endInclusive - updated.start >= 1_000f) {
                                    trimRange = updated
                                }
                            },
                            valueRange = 0f..totalDurationMs.toFloat().coerceAtLeast(2_000f),
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent
                            ),
                            modifier = Modifier.testTag("video_editor_trim_slider")
                        )
                    }
                }

                // Mute Audio option
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = customTheme.surfaceVariant,
                    border = BorderStroke(0.6.dp, customTheme.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VolumeOff, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("كتم الصوت في الفيديو الناتج", color = customTheme.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                Text("إزالة المسار الصوتي بالكامل", color = customTheme.textSecondary, fontSize = 10.5.sp)
                            }
                        }
                        Switch(
                            checked = muteAudio,
                            onCheckedChange = { muteAudio = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
                            modifier = Modifier.testTag("video_editor_mute_switch")
                        )
                    }
                }

                OutlinedTextField(
                    value = outputName,
                    onValueChange = { outputName = it },
                    singleLine = true,
                    label = { Text("اسم الفيديو بعد القص", fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = customTheme.border,
                        focusedTextColor = customTheme.textPrimary,
                        unfocusedTextColor = customTheme.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                errorMsg?.let { msg ->
                    Text(text = msg, color = YouTubeRed, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }

                if (isProcessing) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { (progressPercent / 100f).coerceIn(0f, 1f) },
                            color = accent,
                            trackColor = customTheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            text = "جاري قص وحفظ الفيديو... $progressPercent%",
                            color = accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isProcessing) return@Button
                        isProcessing = true
                        errorMsg = null
                        progressPercent = 5
                        scope.launch {
                            val result = MediaProcessingEngine.trimVideoFast(
                                context = context,
                                item = target,
                                startMs = trimRange.start.toLong(),
                                endMs = trimRange.endInclusive.toLong(),
                                muteAudio = muteAudio,
                                outputTitle = outputName,
                                onProgress = { progressPercent = it }
                            )
                            isProcessing = false
                            if (result.success) {
                                onExportCompleted(result)
                                onDismiss()
                            } else {
                                errorMsg = result.errorMessage.ifBlank { "تعذر قص الفيديو" }
                            }
                        }
                    },
                    enabled = !isProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("video_editor_export_button")
                ) {
                    Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("قص وحفظ الفيديو", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun AudioStudioSheet(
    target: MediaTargetItem,
    onExportCompleted: (MediaProcessingResult) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val accentStart = AppAddonId.AUDIO_STUDIO.accentStartColor
    val accentEnd = AppAddonId.AUDIO_STUDIO.accentEndColor
    val scope = rememberCoroutineScope()

    var totalDurationMs by remember(target.id) { mutableStateOf(target.durationMs.coerceAtLeast(10_000L)) }
    var trimRange by remember(target.id) { mutableStateOf(0f..totalDurationMs.toFloat()) }
    var preferMp3Mode by remember(target.id) { mutableStateOf(true) }
    var outputName by remember(target.id) {
        mutableStateOf(
            if (target.isAudio) "${target.cleanTitle} (مقطع صوتي)" else "${target.cleanTitle} (MP3)"
        )
    }
    var isProcessing by remember(target.id) { mutableStateOf(false) }
    var progressPercent by remember(target.id) { mutableIntStateOf(0) }
    var errorMsg by remember(target.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(target.id) {
        val info = MediaProcessingEngine.inspectMediaInfo(context, target)
        if (info.durationMs > 1_000L) {
            totalDurationMs = info.durationMs
            trimRange = 0f..info.durationMs.toFloat()
        }
    }

    Dialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = customTheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.2.dp, accentStart.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .testTag("audio_studio_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(accentStart, accentEnd))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "استوديو الصوت وتحويل MP3",
                                color = customTheme.textPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (target.isAudio) "قص وتعديل المقطع الصوتي" else "تحويل الفيديو إلى ملف صوتي نقي",
                                color = accentStart,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (!isProcessing) onDismiss() },
                        modifier = Modifier.testTag("audio_studio_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = customTheme.textSecondary)
                    }
                }

                // Exclusive Stylized Audio Waveform Visualizer Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF151225),
                    border = BorderStroke(0.9.dp, accentStart.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = target.cleanTitle,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val startFrac = (trimRange.start / totalDurationMs.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val endFrac = (trimRange.endInclusive / totalDurationMs.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(62.dp)
                        ) {
                            val barCount = 42
                            val gap = 4.dp.toPx()
                            val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
                            for (i in 0 until barCount) {
                                val frac = i.toFloat() / barCount.toFloat()
                                val amp = 0.25f + 0.72f * abs(sin(i * 0.55f + 1.2f))
                                val barH = size.height * amp
                                val active = frac in startFrac..endFrac
                                val barColor = if (active) {
                                    if (i % 2 == 0) accentStart else accentEnd
                                } else {
                                    Color.White.copy(alpha = 0.2f)
                                }
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(i * (barW + gap), (size.height - barH) / 2f),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "من: ${MediaProcessingEngine.formatDurationMs(trimRange.start.toLong())}",
                                color = Color(0xFFF472B6),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "المدة: ${MediaProcessingEngine.formatDurationMs((trimRange.endInclusive - trimRange.start).toLong())}",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "إلى: ${MediaProcessingEngine.formatDurationMs(trimRange.endInclusive.toLong())}",
                                color = Color(0xFFC084FC),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Trim Range Slider
                RangeSlider(
                    value = trimRange,
                    onValueChange = { updated ->
                        if (updated.endInclusive - updated.start >= 1_000f) {
                            trimRange = updated
                        }
                    },
                    valueRange = 0f..totalDurationMs.toFloat().coerceAtLeast(2_000f),
                    colors = SliderDefaults.colors(
                        thumbColor = accentStart,
                        activeTrackColor = accentStart
                    ),
                    modifier = Modifier.testTag("audio_studio_trim_slider")
                )

                // Format Mode Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { preferMp3Mode = true },
                        shape = RoundedCornerShape(12.dp),
                        color = if (preferMp3Mode) accentStart else customTheme.surfaceVariant,
                        border = BorderStroke(0.9.dp, if (preferMp3Mode) accentStart else customTheme.border),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = "صوت MP3 / AAC متوافق",
                                color = if (preferMp3Mode) Color.White else customTheme.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        onClick = { preferMp3Mode = false },
                        shape = RoundedCornerShape(12.dp),
                        color = if (!preferMp3Mode) accentEnd else customTheme.surfaceVariant,
                        border = BorderStroke(0.9.dp, if (!preferMp3Mode) accentEnd else customTheme.border),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = "M4A جودة أصلية",
                                color = if (!preferMp3Mode) Color.White else customTheme.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = outputName,
                    onValueChange = { outputName = it },
                    singleLine = true,
                    label = { Text("اسم الملف الصوتي الناتج", fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentStart,
                        unfocusedBorderColor = customTheme.border,
                        focusedTextColor = customTheme.textPrimary,
                        unfocusedTextColor = customTheme.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                errorMsg?.let { msg ->
                    Text(text = msg, color = YouTubeRed, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }

                if (isProcessing) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { (progressPercent / 100f).coerceIn(0f, 1f) },
                            color = accentStart,
                            trackColor = customTheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            text = "جاري استخراج وتصدير الصوت... $progressPercent%",
                            color = accentStart,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isProcessing) return@Button
                        isProcessing = true
                        errorMsg = null
                        progressPercent = 5
                        scope.launch {
                            val result = MediaProcessingEngine.extractOrTrimAudio(
                                context = context,
                                item = target,
                                startMs = trimRange.start.toLong(),
                                endMs = trimRange.endInclusive.toLong(),
                                outputTitle = outputName,
                                preferMp3Extension = preferMp3Mode,
                                onProgress = { progressPercent = it }
                            )
                            isProcessing = false
                            if (result.success) {
                                onExportCompleted(result)
                                onDismiss()
                            } else {
                                errorMsg = result.errorMessage.ifBlank { "تعذر استخراج الصوت" }
                            }
                        }
                    },
                    enabled = !isProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = accentStart, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("audio_studio_export_button")
                ) {
                    Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (target.isAudio) "قص وحفظ الصوت" else "تحويل وحفظ كملف صوتي",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}
