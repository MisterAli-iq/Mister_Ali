package com.example.ui.montage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Unified MR Tubi Pro Montage & Design Studio Light Theme Palette:
 * Icy-white surfaces + crisp sky-blue secondary/accent identity.
 */
object MrTubiPalette {
    val Background = Color(0xFFF3F8FD)
    val BackgroundAlt = Color(0xFFEBF4FC)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceSoft = Color(0xFFF7FBFF)
    val SoftSky = Color(0xFFE6F4FE)
    val SoftSkyStrong = Color(0xFFD2ECFD)
    val SkyPrimary = Color(0xFF1598E5)
    val SkyDeep = Color(0xFF0078C8)
    val SkyLight = Color(0xFF38BDF8)
    val Border = Color(0xFFD6E8F8)
    val BorderStrong = Color(0xFFAED7F6)
    val InkPrimary = Color(0xFF0F172A)
    val InkSecondary = Color(0xFF334155)
    val InkMuted = Color(0xFF64748B)
    val Emerald = Color(0xFF10B981)
    val Danger = Color(0xFFEF4444)
    val Gold = Color(0xFFF59E0B)
    val Indigo = Color(0xFF6366F1)

    val SkyGradient: Brush
        get() = Brush.horizontalGradient(listOf(SkyDeep, SkyPrimary, SkyLight))

    val BadgeGradient: Brush
        get() = Brush.linearGradient(listOf(SkyLight, SkyPrimary, SkyDeep))
}

/**
 * Fine-grained inline tool identifiers inside the MR Tubi editor.
 * Every tool expands its real interactive controls inline inside the editor — never an external page.
 */
enum class MrTubiInlineTool(
    val key: String,
    val arabicTitle: String,
    val englishTitle: String
) {
    TRIM("trim", "قص", "Trim"),
    SPLIT("split", "تقسيم", "Split"),
    DIMENSIONS("dimensions", "الأبعاد", "Dimensions"),
    SPEED("speed", "السرعة", "Speed"),
    ANIMATION("animation", "الحركة", "Animation"),
    ZOOM("zoom", "التكبير", "Zoom"),
    STABILIZE("stabilize", "التثبيت", "Stabilize"),
    TEXT("text", "النص", "Text"),
    SUBTITLES("subtitles", "الترجمة", "Subtitles"),
    STICKERS("stickers", "الملصقات", "Stickers"),
    MUSIC("music", "الموسيقى", "Music"),
    VOLUME("volume", "الصوت", "Volume"),
    EFFECTS("effects", "المؤثرات", "Effects"),
    TRANSITIONS("transitions", "الانتقالات", "Transitions"),
    FILTERS("filters", "الفلاتر", "Filters"),
    ADJUST("adjust", "تعديل الألوان", "Adjust"),
    BACKGROUND("background", "الخلفية", "Background"),
    MORE("more", "المزيد من الأدوات", "More Tools")
}

/**
 * MR Tubi rounded sky-blue film + scissors emblem matching the brand identity.
 */
@Composable
fun MrTubiStudioLogoBadge(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(MrTubiPalette.BadgeGradient),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Movie,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.26f),
            modifier = Modifier.size(size * 0.8f)
        )
        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = "MR Tubi",
            tint = Color.White,
            modifier = Modifier.size(size * 0.52f)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-2).dp, y = (-2).dp)
                .size(size * 0.38f)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.ContentCut,
                contentDescription = null,
                tint = MrTubiPalette.SkyDeep,
                modifier = Modifier.size(size * 0.24f)
            )
        }
    }
}

@Composable
fun MrTubiChip(
    label: String,
    selected: Boolean,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MrTubiPalette.SkyPrimary else MrTubiPalette.SoftSky,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MrTubiPalette.SkyDeep else MrTubiPalette.Border
        ),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) Color.White else MrTubiPalette.InkPrimary,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
fun MrTubiSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = MrTubiPalette.InkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MrTubiPalette.SoftSky
            ) {
                Text(
                    text = valueText,
                    color = MrTubiPalette.SkyDeep,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MrTubiPalette.SkyPrimary,
                activeTrackColor = MrTubiPalette.SkyPrimary,
                inactiveTrackColor = MrTubiPalette.Border
            )
        )
    }
}

val MR_TUBI_COLOR_SWATCHES = listOf(
    0xFFFFFFFF,
    0xFF0F172A,
    0xFF1598E5,
    0xFF38BDF8,
    0xFFFACC15,
    0xFF10B981,
    0xFFEC4899,
    0xFFEF4444,
    0xFF8B5CF6,
    0xFFF97316
)

@Composable
fun MrTubiColorSwatchRow(
    selectedHex: Long,
    onSelect: (Long) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MR_TUBI_COLOR_SWATCHES.forEach { hex ->
            val selected = hex == selectedHex
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (selected) 34.dp else 28.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) MrTubiPalette.SkyPrimary else MrTubiPalette.BorderStrong,
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

fun formatMrTubiTimecode(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return "%02d:%02d:%02d".format(hrs, mins, secs)
}
