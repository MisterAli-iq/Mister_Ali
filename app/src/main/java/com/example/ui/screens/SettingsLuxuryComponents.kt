package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppThemeMode
import com.example.ui.theme.CustomThemePalette
import com.example.ui.theme.YouTubeRed

internal enum class SettingsQuickFilter(
    val titleArabic: String,
    val icon: ImageVector,
    val accentColor: Color
) {
    ALL("الكل", Icons.Default.Tune, Color(0xFF6366F1)),
    APPEARANCE("المظهر", Icons.Default.Palette, Color(0xFF0EA5E9)),
    DOWNLOADS("الوسائط", Icons.Default.FileDownload, Color(0xFF10B981)),
    NOTIFICATIONS("التنبيهات", Icons.Default.Notifications, Color(0xFFF59E0B)),
    SECURITY("الأمان", Icons.Default.VerifiedUser, Color(0xFF059669)),
    PRO("احترافية", Icons.Default.AutoAwesome, Color(0xFF8B5CF6)),
    ADDONS("الإضافات", Icons.Default.Extension, Color(0xFFEC4899))
}

/**
 * Calm, editorial section header with a clean icon dot, crisp Arabic title,
 * and optional status pill — avoids loud gradient lines or heavy visual clutter.
 */
@Composable
internal fun SettingsSectionEyebrow(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    customTheme: CustomThemePalette,
    badgeText: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = title,
            color = customTheme.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!badgeText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accentColor.copy(alpha = 0.12f)
            ) {
                Text(
                    text = badgeText,
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                )
            }
        }
    }
}

/**
 * Clean, calm unified container card for grouping related settings rows with hairline dividers.
 */
@Composable
internal fun SettingsGroupedCard(
    customTheme: CustomThemePalette,
    modifier: Modifier = Modifier,
    borderColor: Color = customTheme.border.copy(alpha = 0.72f),
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = customTheme.surface,
        border = BorderStroke(0.8.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

/**
 * Slim, theme-harmonious quick overview bar showing live Storage, Local Media,
 * and Add-ons telemetry as 1-tap shortcuts without overwhelming the screen.
 */
@Composable
internal fun SettingsHeroShowcaseBanner(
    downloadsSizeLabel: String,
    localVideosCount: Int,
    activeAddonsCount: Int,
    totalAddonsCount: Int,
    accentColor: Color,
    statusPillText: String? = null,
    customTheme: CustomThemePalette = com.example.ui.theme.LocalCustomTheme.current,
    onClickDownloadsMetric: () -> Unit = {},
    onClickLocalMetric: () -> Unit = {},
    onClickAddonsMetric: () -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = customTheme.surface,
        border = BorderStroke(0.85.dp, customTheme.border.copy(alpha = 0.78f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_hero_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!statusPillText.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ملخّص سريع",
                        color = customTheme.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF10B981).copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = statusPillText,
                            color = Color(0xFF10B981),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsHeroMetricPill(
                    label = "التنزيلات",
                    value = downloadsSizeLabel,
                    accent = Color(0xFF0EA5E9),
                    customTheme = customTheme,
                    onClick = onClickDownloadsMetric,
                    modifier = Modifier.weight(1f)
                )
                SettingsHeroMetricPill(
                    label = "المحلي",
                    value = "$localVideosCount فيديو",
                    accent = Color(0xFF10B981),
                    customTheme = customTheme,
                    onClick = onClickLocalMetric,
                    modifier = Modifier.weight(1f)
                )
                SettingsHeroMetricPill(
                    label = "الإضافات",
                    value = "$activeAddonsCount/$totalAddonsCount",
                    accent = accentColor,
                    customTheme = customTheme,
                    onClick = onClickAddonsMetric,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SettingsHeroMetricPill(
    label: String,
    value: String,
    accent: Color,
    customTheme: CustomThemePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = customTheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.6.dp, customTheme.border.copy(alpha = 0.55f)),
        modifier = modifier.defaultMinSize(minHeight = 52.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = label,
                color = customTheme.textSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SettingsQuickCategoryStrip(
    selectedFilter: SettingsQuickFilter,
    customTheme: CustomThemePalette,
    onSelectFilter: (SettingsQuickFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_quick_category_strip")
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SettingsQuickFilter.entries.forEach { filter ->
            val isSelected = selectedFilter == filter
            Surface(
                onClick = { onSelectFilter(filter) },
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) filter.accentColor else customTheme.surface,
                border = BorderStroke(
                    width = if (isSelected) 1.dp else 0.75.dp,
                    color = if (isSelected) filter.accentColor else customTheme.border.copy(alpha = 0.75f)
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("settings_quick_filter_${filter.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = filter.icon,
                        contentDescription = null,
                        tint = if (isSelected) Color.White else filter.accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = filter.titleArabic,
                        color = if (isSelected) Color.White else customTheme.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Refined, calm expandable settings card.
 * Displays a crisp icon badge, bold title, concise live summary line, and clean chevron —
 * eliminating cluttered floating chip grids and heavy neon borders.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccordionSettingsCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentHex: Color,
    customTheme: CustomThemePalette,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    tag: String,
    badgeText: String? = null,
    summaryChips: List<Pair<String, Color>> = emptyList(),
    accentStart: Color = accentHex,
    accentEnd: Color = accentHex,
    content: @Composable () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "accordionChevronRotation"
    )
    val conciseSummary = remember(summaryChips, subtitle) {
        if (summaryChips.isNotEmpty()) {
            summaryChips.take(3).joinToString(" • ") { it.first }
        } else {
            subtitle
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            .testTag(tag),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (isExpanded) 1.15.dp else 0.8.dp,
            color = if (isExpanded) accentStart.copy(alpha = 0.55f) else customTheme.border.copy(alpha = 0.72f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .defaultMinSize(minHeight = 66.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentStart.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentStart,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!badgeText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = accentStart.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = badgeText,
                                    color = accentStart,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isExpanded) subtitle else conciseSummary,
                        color = customTheme.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            if (isExpanded) accentStart.copy(alpha = 0.14f)
                            else customTheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "طي القسم" else "توسيع القسم",
                        tint = if (isExpanded) accentStart else customTheme.textSecondary,
                        modifier = Modifier
                            .size(19.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                ) {
                    HorizontalDivider(
                        color = customTheme.border.copy(alpha = 0.5f),
                        thickness = 0.7.dp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    content()
                }
            }
        }
    }
}

/**
 * Clean tonal sub-group inside an expanded section — soft background fill with zero heavy double borders.
 */
@Composable
internal fun SettingsSubGroupCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    customTheme: CustomThemePalette,
    subtitle: String? = null,
    statusBadge: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = customTheme.surfaceVariant.copy(alpha = 0.34f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(17.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = customTheme.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = customTheme.textSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!statusBadge.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = accentColor.copy(alpha = 0.13f)
                    ) {
                        Text(
                            text = statusBadge,
                            color = accentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
internal fun LuxurySettingsToggleTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color,
    customTheme: CustomThemePalette,
    switchTag: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = customTheme.surface,
        border = BorderStroke(
            width = if (checked) 0.9.dp else 0.6.dp,
            color = if (checked) accentColor.copy(alpha = 0.36f) else customTheme.border.copy(alpha = 0.55f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (checked) iconTint.copy(alpha = 0.14f)
                        else customTheme.surfaceVariant.copy(alpha = 0.6f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) iconTint else customTheme.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = customTheme.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = subtitle,
                        color = customTheme.textSecondary,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accentColor,
                    uncheckedBorderColor = customTheme.border
                ),
                modifier = if (switchTag != null) Modifier.testTag(switchTag) else Modifier
            )
        }
    }
}

@Composable
internal fun LuxuryActionRowButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentStart: Color,
    accentEnd: Color,
    customTheme: CustomThemePalette,
    onClick: () -> Unit,
    badgeValue: String? = null,
    badgeTag: String? = null,
    buttonTag: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = customTheme.surface,
        border = BorderStroke(0.7.dp, customTheme.border.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .let { if (buttonTag != null) it.testTag(buttonTag) else it }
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
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentStart.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentStart,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = customTheme.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = subtitle,
                        color = customTheme.textSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!badgeValue.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentStart.copy(alpha = 0.13f)
                ) {
                    Text(
                        text = badgeValue,
                        color = accentStart,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 3.5.dp)
                            .let { if (badgeTag != null) it.testTag(badgeTag) else it }
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = customTheme.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Clean flat row inside a [SettingsGroupedCard] (zero outer card border, crisp ripple & spacing).
 */
@Composable
internal fun SettingsFlatActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    customTheme: CustomThemePalette,
    onClick: () -> Unit,
    badgeValue: String? = null,
    isDanger: Boolean = false,
    rowTag: String? = null,
    modifier: Modifier = Modifier
) {
    val effectiveTint = if (isDanger) YouTubeRed else iconTint
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .defaultMinSize(minHeight = 58.dp)
            .let { if (rowTag != null) it.testTag(rowTag) else it }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(effectiveTint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = effectiveTint,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isDanger) YouTubeRed else customTheme.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    color = customTheme.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!badgeValue.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = effectiveTint.copy(alpha = 0.12f)
            ) {
                Text(
                    text = badgeValue,
                    color = effectiveTint,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = null,
            tint = if (isDanger) YouTubeRed.copy(alpha = 0.75f) else customTheme.textSecondary,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
internal fun LuxuryChoiceCard(
    title: String,
    isSelected: Boolean,
    accentColor: Color,
    customTheme: CustomThemePalette,
    onClick: () -> Unit,
    subtitle: String? = null,
    icon: ImageVector? = null,
    testTag: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = if (isSelected) accentColor.copy(alpha = 0.12f) else customTheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.25.dp else 0.7.dp,
            color = if (isSelected) accentColor else customTheme.border.copy(alpha = 0.65f)
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) accentColor.copy(alpha = 0.18f)
                            else customTheme.surfaceVariant.copy(alpha = 0.6f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) accentColor else customTheme.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (isSelected) accentColor else customTheme.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = customTheme.textSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) accentColor else Color.Transparent)
                    .border(
                        width = if (isSelected) 0.dp else 1.3.dp,
                        color = if (isSelected) Color.Transparent else customTheme.border,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "محدد",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun LuxurySelectablePill(
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    customTheme: CustomThemePalette,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    testTag: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) accentColor else customTheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.2.dp else 0.75.dp,
            color = if (isSelected) accentColor else customTheme.border.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) Color.White else accentColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = label,
                color = if (isSelected) Color.White else customTheme.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun ThemeModePreviewTile(
    mode: AppThemeMode,
    isSelected: Boolean,
    accentColor: Color,
    customTheme: CustomThemePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (modeIcon, previewBg, previewTint) = remember(mode, accentColor) {
        when (mode) {
            AppThemeMode.YOUTUBE_DARK -> Triple(Icons.Default.DarkMode, Color(0xFF161A26), Color(0xFF93C5FD))
            AppThemeMode.AMOLED_BLACK -> Triple(Icons.Default.Contrast, Color(0xFF040407), Color(0xFFE2E8F0))
            AppThemeMode.LIGHT -> Triple(Icons.Default.LightMode, Color(0xFFF3F6FC), Color(0xFFF59E0B))
            AppThemeMode.ROYAL_GOLD -> Triple(Icons.Default.BrightnessAuto, Color(0xFF231A09), Color(0xFFFFC107))
        }
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) accentColor.copy(alpha = 0.12f) else customTheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.4.dp else 0.75.dp,
            color = if (isSelected) accentColor else customTheme.border.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 64.dp)
            .testTag("settings_theme_mode_${mode.name.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(previewBg)
                    .border(
                        width = if (isSelected) 1.3.dp else 0.8.dp,
                        color = if (isSelected) accentColor else previewTint.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = modeIcon,
                    contentDescription = mode.titleArabic,
                    tint = previewTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mode.titleArabic,
                    color = if (isSelected) accentColor else customTheme.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = mode.subtitleArabic,
                    color = customTheme.textSecondary,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun LuxuryDangerActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = YouTubeRed.copy(alpha = 0.09f),
        border = BorderStroke(0.9.dp, YouTubeRed.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = YouTubeRed,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                color = YouTubeRed,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
