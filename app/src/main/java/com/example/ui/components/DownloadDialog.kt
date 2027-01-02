package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.AvailableDownloadQuality
import com.example.data.remote.MediaStreamResolver
import com.example.model.AppSettings
import com.example.model.AudioDownloadQuality
import com.example.model.DownloadType
import com.example.model.PreferredQuality
import com.example.model.Song
import com.example.ui.theme.YouTubeBorder
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed
import com.example.ui.theme.YouTubeSurface
import com.example.ui.theme.YouTubeSurfaceVariant
import com.example.ui.theme.YouTubeTextPrimary
import com.example.ui.theme.YouTubeTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadDialog(
    song: Song,
    settings: AppSettings = AppSettings(),
    onDismiss: () -> Unit,
    onRememberDefaultType: ((String) -> Unit)? = null,
    onSavePreferences: ((String, PreferredQuality, AudioDownloadQuality) -> Unit)? = null,
    onConfirmDownload: (Song, DownloadType, PreferredQuality, AudioDownloadQuality) -> Unit,
    onConfirmDownloadWithHeight: ((Song, DownloadType, PreferredQuality, Int?, AudioDownloadQuality) -> Unit)? = null
) {
    val initialType = if (settings.defaultDownloadType == "AUDIO_ONLY") {
        DownloadType.AUDIO_ONLY
    } else {
        DownloadType.FULL_VIDEO
    }
    var selectedType by remember(song.id) { mutableStateOf(initialType) }
    var selectedVideoQuality by remember(song.id) { mutableStateOf(settings.downloadQuality) }
    var selectedHeightPx by remember(song.id) {
        mutableStateOf<Int?>(
            if (settings.downloadQuality != PreferredQuality.AUTO) settings.downloadQuality.maxHeightPx else null
        )
    }
    var selectedAudioQuality by remember(song.id) { mutableStateOf(settings.audioDownloadQuality) }
    var rememberAlways by remember(song.id, settings.defaultDownloadType) {
        mutableStateOf(settings.defaultDownloadType != "ASK")
    }
    var availableQualities by remember(song.id) { mutableStateOf<List<AvailableDownloadQuality>>(emptyList()) }
    var isLoadingQualities by remember(song.id) { mutableStateOf(false) }

    val sourceUrlForProbe = song.externalUrl?.takeIf { it.isNotBlank() }
        ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""

    LaunchedEffect(song.id, song.youtubeVideoId, sourceUrlForProbe) {
        if (sourceUrlForProbe.isBlank() && song.youtubeVideoId.isBlank()) {
            availableQualities = emptyList()
            isLoadingQualities = false
            return@LaunchedEffect
        }
        isLoadingQualities = true
        val fetched = runCatching {
            MediaStreamResolver.fetchAvailableDownloadQualities(
                sourceUrl = sourceUrlForProbe,
                videoIdHint = song.youtubeVideoId
            )
        }.getOrDefault(emptyList())
        availableQualities = fetched
        isLoadingQualities = false
        if (fetched.isNotEmpty()) {
            val desiredH = selectedHeightPx ?: settings.downloadQuality.maxHeightPx
            val exact = fetched.firstOrNull { it.heightPx == desiredH }
            val matched = exact ?: fetched.minWithOrNull(
                compareBy<AvailableDownloadQuality> { kotlin.math.abs(it.heightPx - desiredH) }
                    .thenBy { if (it.heightPx <= desiredH) 0 else 1 }
            )
            if (matched != null) {
                selectedHeightPx = matched.heightPx
                selectedVideoQuality = matched.quality
            }
        }
    }

    val selectedAvailableEntry = remember(availableQualities, selectedHeightPx) {
        selectedHeightPx?.let { h -> availableQualities.firstOrNull { it.heightPx == h } }
    }
    val videoSubtitleLabel = remember(selectedAvailableEntry, selectedVideoQuality) {
        when {
            selectedAvailableEntry != null && selectedAvailableEntry.maxFps > 0 ->
                "الدقة المختارة: ${selectedAvailableEntry.displayBadge} (أعلى إطارات تلقائياً)"
            selectedAvailableEntry != null ->
                "الدقة المختارة: ${selectedAvailableEntry.displayBadge}"
            else -> "الدقة المختارة: ${selectedVideoQuality.titleArabic}"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = YouTubeSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    tint = YouTubeRed,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "خيارات التنزيل",
                    color = YouTubeTextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "اختر الصيغة والجودة لـ «${song.arabicTitle}»:",
                    color = YouTubeTextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Option 1: Full Video
                val isVideo = selectedType == DownloadType.FULL_VIDEO
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isVideo) YouTubeSurfaceVariant else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (isVideo) YouTubeRed else YouTubeBorder,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { selectedType = DownloadType.FULL_VIDEO }
                        .padding(10.dp)
                        .testTag("download_dialog_type_video")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = isVideo,
                            onClick = { selectedType = DownloadType.FULL_VIDEO },
                            colors = RadioButtonDefaults.colors(selectedColor = YouTubeRed)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = null,
                            tint = if (isVideo) YouTubeRed else YouTubeTextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "فيديو (MP4 / WebM أصلي)",
                                color = YouTubeTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = videoSubtitleLabel,
                                color = YouTubeTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Option 2: Audio Only
                val isAudio = selectedType == DownloadType.AUDIO_ONLY
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isAudio) YouTubeSurfaceVariant else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (isAudio) YouTubeRed else YouTubeBorder,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { selectedType = DownloadType.AUDIO_ONLY }
                        .padding(10.dp)
                        .testTag("download_dialog_type_audio")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = isAudio,
                            onClick = { selectedType = DownloadType.AUDIO_ONLY },
                            colors = RadioButtonDefaults.colors(selectedColor = YouTubeRed)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = if (isAudio) YouTubeGold else YouTubeTextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "صوت فقط (M4A / MP3)",
                                color = YouTubeTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "الجودة المختارة: ${selectedAudioQuality.titleArabic}",
                                color = YouTubeTextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Video Quality Selector (shows ONLY actually available tiers up to 8K with max FPS!)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (availableQualities.isNotEmpty()) {
                            "الدقات المتاحة لهذا الفيديو:"
                        } else {
                            "جودة الفيديو:"
                        },
                        color = YouTubeTextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (isLoadingQualities) {
                        CircularProgressIndicator(
                            color = YouTubeRed,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (isLoadingQualities && availableQualities.isEmpty()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "جارٍ فحص الدقات المتاحة وأعلى معدل إطارات...",
                        color = YouTubeTextSecondary,
                        fontSize = 10.5.sp
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (availableQualities.isNotEmpty()) {
                        availableQualities.forEach { option ->
                            val selected = selectedHeightPx == option.heightPx
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedHeightPx = option.heightPx
                                    selectedVideoQuality = option.quality
                                },
                                label = {
                                    Text(
                                        text = option.displayBadge,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                } else null,
                                border = BorderStroke(
                                    0.8.dp,
                                    if (selected) YouTubeRed else YouTubeBorder
                                ),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = YouTubeRed.copy(alpha = 0.22f),
                                    selectedLabelColor = YouTubeRed,
                                    selectedLeadingIconColor = YouTubeRed,
                                    containerColor = YouTubeSurfaceVariant,
                                    labelColor = YouTubeTextPrimary
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("download_dialog_video_quality_${option.quality.name.lowercase()}")
                            )
                        }
                    } else {
                        PreferredQuality.downloadTiersDescending.forEach { quality ->
                            val selected = selectedVideoQuality == quality
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedVideoQuality = quality
                                    selectedHeightPx = quality.maxHeightPx
                                },
                                label = {
                                    Text(
                                        text = quality.shortChipLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                } else null,
                                border = BorderStroke(
                                    0.8.dp,
                                    if (selected) YouTubeRed else YouTubeBorder
                                ),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = YouTubeRed.copy(alpha = 0.22f),
                                    selectedLabelColor = YouTubeRed,
                                    selectedLeadingIconColor = YouTubeRed,
                                    containerColor = YouTubeSurfaceVariant,
                                    labelColor = YouTubeTextPrimary
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("download_dialog_video_quality_${quality.name.lowercase()}")
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "يتم اختيار أعلى معدل إطارات متاح تلقائياً للدقة التي تحددها بدون تغييرها أو خفضها",
                    color = YouTubeTextSecondary,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Audio Quality Selector
                Text(
                    text = "جودة الصوت:",
                    color = YouTubeTextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AudioDownloadQuality.entries.forEach { audioQ ->
                        val selected = selectedAudioQuality == audioQ
                        FilterChip(
                            selected = selected,
                            onClick = { selectedAudioQuality = audioQ },
                            label = {
                                Text(
                                    text = audioQ.shortLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null,
                            border = BorderStroke(
                                0.8.dp,
                                if (selected) YouTubeGold else YouTubeBorder
                            ),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = YouTubeGold.copy(alpha = 0.20f),
                                selectedLabelColor = YouTubeGold,
                                selectedLeadingIconColor = YouTubeGold,
                                containerColor = YouTubeSurfaceVariant,
                                labelColor = YouTubeTextPrimary
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("download_dialog_audio_quality_${audioQ.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Remember Always Checkbox
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { rememberAlways = !rememberAlways }
                        .padding(vertical = 4.dp)
                        .testTag("download_dialog_remember_checkbox"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = rememberAlways,
                        onCheckedChange = { rememberAlways = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = YouTubeRed,
                            uncheckedColor = YouTubeTextSecondary,
                            checkmarkColor = Color.White
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تذكر الاختيار دائماً",
                            color = YouTubeTextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "يمكن تغييره في الإعدادات أو بالضغط المطول على زر التنزيل في المشغل",
                            color = YouTubeTextSecondary,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val storedType = if (rememberAlways) {
                        if (selectedType == DownloadType.AUDIO_ONLY) "AUDIO_ONLY" else "FULL_VIDEO"
                    } else {
                        "ASK"
                    }
                    if (onSavePreferences != null) {
                        onSavePreferences(storedType, selectedVideoQuality, selectedAudioQuality)
                    } else if (rememberAlways && onRememberDefaultType != null) {
                        onRememberDefaultType(storedType)
                    } else if (!rememberAlways && onRememberDefaultType != null) {
                        onRememberDefaultType("ASK")
                    }
                    if (onConfirmDownloadWithHeight != null) {
                        onConfirmDownloadWithHeight(
                            song,
                            selectedType,
                            selectedVideoQuality,
                            if (selectedType == DownloadType.FULL_VIDEO) selectedHeightPx ?: selectedVideoQuality.maxHeightPx else null,
                            selectedAudioQuality
                        )
                    } else {
                        onConfirmDownload(song, selectedType, selectedVideoQuality, selectedAudioQuality)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("confirm_download_button")
            ) {
                Text("بدء التنزيل", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = YouTubeTextSecondary),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("إلغاء")
            }
        },
        modifier = Modifier.testTag("download_options_dialog")
    )
}
