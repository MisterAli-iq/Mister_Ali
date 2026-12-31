package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.AudioEqualizerManager
import com.example.model.EqualizerPreset
import kotlin.math.roundToInt

/**
 * Interactive 5-band Audio Equalizer + Bass Boost bottom sheet.
 * Changes apply immediately to ExoPlayer's active audio session via [AudioEqualizerManager]
 * and persist via [onUpdateEqualizer].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioEqualizerSheet(
    enabled: Boolean,
    selectedPreset: EqualizerPreset,
    bandLevelsMb: List<Int>,
    bassBoostPercent: Int,
    onUpdateEqualizer: (
        enabled: Boolean,
        preset: EqualizerPreset,
        bandLevelsMb: List<Int>,
        bassBoostPercent: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val safeBands = List(5) { idx -> (bandLevelsMb.getOrNull(idx) ?: 0).coerceIn(-1200, 1200) }
    val safeBass = bassBoostPercent.coerceIn(0, 100)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("audio_equalizer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + master toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "المعادل الصوتي",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "المعادل الصوتي وتضخيم البيس",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (enabled) {
                                "مفعّل • ${selectedPreset.titleArabic}"
                            } else {
                                "متوقف — فعّله لتحسين جودة الصوت والموسيقى"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { nextEnabled ->
                        onUpdateEqualizer(nextEnabled, selectedPreset, safeBands, safeBass)
                    },
                    modifier = Modifier.testTag("equalizer_enable_switch")
                )
            }

            // Presets row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "الأوضاع الجاهزة",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EqualizerPreset.entries.forEach { preset ->
                        val isSelected = selectedPreset == preset
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                val nextBands = if (preset == EqualizerPreset.CUSTOM) {
                                    safeBands
                                } else {
                                    preset.bandLevelsMb
                                }
                                val nextBass = if (preset == EqualizerPreset.CUSTOM) {
                                    safeBass
                                } else {
                                    preset.defaultBassBoostPercent
                                }
                                onUpdateEqualizer(true, preset, nextBands, nextBass)
                            },
                            label = {
                                Text(
                                    text = preset.titleArabic,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("equalizer_preset_${preset.name}")
                        )
                    }
                }
            }

            // 5-band frequency sliders card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "الترددات الصوتية (5 نطاقات)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    AudioEqualizerManager.BAND_LABELS.forEachIndexed { idx, freqLabel ->
                        val levelMb = safeBands[idx]
                        val dbValue = levelMb / 100f
                        val dbFormatted = if (dbValue > 0f) {
                            "+${String.format(java.util.Locale.US, "%.1f", dbValue)} dB"
                        } else {
                            "${String.format(java.util.Locale.US, "%.1f", dbValue)} dB"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = freqLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(50.dp)
                            )
                            Slider(
                                value = levelMb.toFloat(),
                                onValueChange = { raw ->
                                    val snapped = (raw / 50f).roundToInt() * 50
                                    val updated = safeBands.toMutableList().apply {
                                        this[idx] = snapped.coerceIn(-1200, 1200)
                                    }
                                    onUpdateEqualizer(true, EqualizerPreset.CUSTOM, updated, safeBass)
                                },
                                valueRange = -1200f..1200f,
                                enabled = enabled,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("equalizer_band_slider_$idx")
                            )
                            Text(
                                text = dbFormatted,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = if (enabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.width(56.dp)
                            )
                        }
                    }
                }
            }

            // Bass Boost section
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speaker,
                                contentDescription = "تضخيم البيس",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "تضخيم البيس (Bass Boost)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "$safeBass%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = safeBass.toFloat(),
                        onValueChange = { raw ->
                            val pct = raw.roundToInt().coerceIn(0, 100)
                            onUpdateEqualizer(true, EqualizerPreset.CUSTOM, safeBands, pct)
                        },
                        valueRange = 0f..100f,
                        enabled = enabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("equalizer_bass_slider")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        onUpdateEqualizer(
                            false,
                            EqualizerPreset.NORMAL,
                            EqualizerPreset.NORMAL.bandLevelsMb,
                            0
                        )
                    },
                    modifier = Modifier.testTag("equalizer_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("إعادة ضبط")
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("equalizer_done_button")
                ) {
                    Text("تم", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(6.dp))
        }
    }
}
