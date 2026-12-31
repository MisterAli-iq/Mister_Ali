package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AudioDownloadQuality
import com.example.model.DownloadType
import com.example.model.PreferredQuality

/**
 * Batch playlist download confirmation dialog allowing the user to pick
 * MP4 Full Video or M4A Audio Only plus quality before queueing all playlist items.
 */
@Composable
fun BatchPlaylistDownloadDialog(
    playlistTitle: String,
    trackCount: Int,
    initialVideoQuality: PreferredQuality,
    initialAudioQuality: AudioDownloadQuality,
    onConfirm: (
        type: DownloadType,
        videoQuality: PreferredQuality,
        audioQuality: AudioDownloadQuality
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(DownloadType.FULL_VIDEO) }
    var selectedVideoQuality by remember(initialVideoQuality) { mutableStateOf(initialVideoQuality) }
    var selectedAudioQuality by remember(initialAudioQuality) { mutableStateOf(initialAudioQuality) }

    val videoQualityChoices = remember {
        listOf(
            PreferredQuality.HIGH,
            PreferredQuality.MEDIUM,
            PreferredQuality.STANDARD_480,
            PreferredQuality.LOW_360
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("batch_playlist_download_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Rounded.PlaylistPlay,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "تنزيل القائمة بالكامل",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "$playlistTitle • $trackCount مقطع",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "اختر صيغة التنزيل لجميع المقاطع:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedType == DownloadType.FULL_VIDEO,
                        onClick = { selectedType = DownloadType.FULL_VIDEO },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text("فيديو MP4") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("batch_download_type_video")
                    )
                    FilterChip(
                        selected = selectedType == DownloadType.AUDIO_ONLY,
                        onClick = { selectedType = DownloadType.AUDIO_ONLY },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        label = { Text("صوت فقط") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("batch_download_type_audio")
                    )
                }

                Text(
                    text = if (selectedType == DownloadType.FULL_VIDEO) {
                        "دقة الفيديو"
                    } else {
                        "جودة الصوت"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        if (selectedType == DownloadType.FULL_VIDEO) {
                            videoQualityChoices.forEach { quality ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedVideoQuality == quality,
                                        onClick = { selectedVideoQuality = quality }
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = quality.titleArabic,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selectedVideoQuality == quality) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        }
                                    )
                                }
                            }
                        } else {
                            AudioDownloadQuality.entries.forEach { quality ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedAudioQuality == quality,
                                        onClick = { selectedAudioQuality = quality }
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = quality.titleArabic,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selectedAudioQuality == quality) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                Text(
                    text = "سيتم تنزيل المقاطع بالتتابع (مقطعان في وقت واحد) مع استمرار التنزيل بالخلفية وتخطي المقاطع المنزّلة مسبقاً تلقائياً.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(selectedType, selectedVideoQuality, selectedAudioQuality)
                },
                enabled = trackCount > 0,
                modifier = Modifier.testTag("batch_download_confirm_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("بدء التنزيل ($trackCount)", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("batch_download_cancel_button")
            ) {
                Text("إلغاء")
            }
        }
    )
}
