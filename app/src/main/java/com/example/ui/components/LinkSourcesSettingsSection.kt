package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.data.remote.LinkValidator
import com.example.model.AppSettings
import com.example.model.LinkSourceConfig
import com.example.model.LinkSourceType
import com.example.model.LocalMediaType
import com.example.model.PreferredQuality
import com.example.model.SongCategory
import com.example.ui.theme.CustomThemePalette
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed

private enum class LinkSourcesSubMode {
    EXTERNAL_LINKS,
    CUSTOM_LINK
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkSourcesSettingsSection(
    settings: AppSettings,
    accentHex: Color,
    customTheme: CustomThemePalette,
    onSetAllEnabled: (Boolean) -> Unit,
    onSetSourceEnabled: (LinkSourceType, Boolean) -> Unit,
    onUpdateSourceConfig: (LinkSourceType, LinkSourceConfig) -> Unit,
    onUpdateCustomSourceConfig: (LinkSourceConfig) -> Unit,
    onAddCustomDomain: (String) -> Unit,
    onRemoveCustomDomain: (String) -> Unit,
    modifier: Modifier = Modifier,
    onUpdateExternalLinksConfig: (LinkSourceConfig) -> Unit = {}
) {
    var activeSubMode by remember { mutableStateOf(LinkSourcesSubMode.EXTERNAL_LINKS) }
    var expandedSourceKey by remember { mutableStateOf<String?>(null) }
    var customDomainInput by remember { mutableStateOf("") }
    var editingUrlSource by remember { mutableStateOf<LinkSourceType?>(null) }
    var editingExternalUrl by remember { mutableStateOf(false) }
    var editingCustomUrl by remember { mutableStateOf(false) }
    var editingUrlText by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("link_sources_settings_section")
    ) {
        // Two dedicated separated buttons: External Links vs Custom Link
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val externalSelected = activeSubMode == LinkSourcesSubMode.EXTERNAL_LINKS
            Button(
                onClick = { activeSubMode = LinkSourcesSubMode.EXTERNAL_LINKS },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (externalSelected) accentHex else customTheme.surfaceVariant
                ),
                border = if (externalSelected) null else BorderStroke(0.8.dp, customTheme.border),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("link_sources_external_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Public,
                    contentDescription = "روابط خارجية",
                    tint = if (externalSelected) Color.White else YouTubeGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "روابط خارجية",
                    color = if (externalSelected) Color.White else customTheme.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val customSelected = activeSubMode == LinkSourcesSubMode.CUSTOM_LINK
            Button(
                onClick = { activeSubMode = LinkSourcesSubMode.CUSTOM_LINK },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (customSelected) accentHex else customTheme.surfaceVariant
                ),
                border = if (customSelected) null else BorderStroke(0.8.dp, customTheme.border),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("link_sources_custom_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = "رابط مخصص",
                    tint = if (customSelected) Color.White else YouTubeGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "رابط مخصص",
                    color = if (customSelected) Color.White else customTheme.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (activeSubMode == LinkSourcesSubMode.EXTERNAL_LINKS) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("external_links_card"),
                colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Master "All Sources" Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الكل (تفعيل المصادر: يوتيوب، تيليجرام، إنستغرام، ساوند كلاود، روابط خارجية)",
                                color = customTheme.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "تحديد المواقع الخارجية التي يشملها البحث وجلب الروابط",
                                color = customTheme.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = settings.allLinkSourcesEnabled,
                            onCheckedChange = onSetAllEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentHex
                            ),
                            modifier = Modifier.testTag("link_sources_all_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = customTheme.border, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(8.dp))

                    // Supported Official External Source Cards: YouTube, Telegram, Instagram, SoundCloud
                    val platformSources = LinkSourceType.supportedPlatforms
                platformSources.forEachIndexed { idx, source ->
                    val cfg = settings.configFor(source)
                    val isExpanded = expandedSourceKey == source.key
                    val effectiveSourceUrl = cfg.effectiveUrl(source)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(customTheme.surfaceVariant)
                            .border(
                                width = 0.6.dp,
                                color = if (cfg.enabled) accentHex.copy(alpha = 0.35f) else customTheme.border,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("link_source_card_${source.key.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayCircle,
                                contentDescription = null,
                                tint = if (cfg.enabled) YouTubeGold else customTheme.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        expandedSourceKey = if (isExpanded) null else source.key
                                    }
                            ) {
                                Text(
                                    text = source.titleArabic,
                                    color = customTheme.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = source.subtitleArabic,
                                    color = customTheme.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    expandedSourceKey = if (isExpanded) null else source.key
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("link_source_expand_${source.key.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = "إعدادات ${source.titleArabic}",
                                    tint = customTheme.textSecondary
                                )
                            }

                            Switch(
                                checked = cfg.enabled,
                                onCheckedChange = { onSetSourceEnabled(source, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = accentHex
                                ),
                                modifier = Modifier.testTag("link_source_switch_${source.key.lowercase()}")
                            )
                        }

                        // Pinned Source URL + Edit URL button
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Link,
                                    contentDescription = null,
                                    tint = YouTubeGold,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = effectiveSourceUrl.ifBlank { "لم يتم تحديد رابط" },
                                    color = if (cfg.customUrl.isNotBlank()) YouTubeGold else customTheme.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(customTheme.background)
                                    .border(0.7.dp, accentHex.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        editingUrlSource = source
                                        editingUrlText = effectiveSourceUrl
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("link_source_edit_url_${source.key.lowercase()}")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "تعديل رابط ${source.titleArabic}",
                                        tint = accentHex,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "تعديل الرابط",
                                        color = customTheme.textPrimary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            PerSourceOptionsPanel(
                                config = cfg,
                                accentHex = accentHex,
                                customTheme = customTheme,
                                onUpdateConfig = { onUpdateSourceConfig(source, it) }
                            )
                        }
                    }

                    if (idx < platformSources.lastIndex) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Dedicated External Links Source Card ("روابط خارجية") like the other link sources
                val extCfg = settings.externalLinksConfig
                val extExpanded = expandedSourceKey == "EXTERNAL_LINKS"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(customTheme.surfaceVariant)
                        .border(
                            width = 0.6.dp,
                            color = if (extCfg.enabled) accentHex.copy(alpha = 0.35f) else customTheme.border,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("link_source_card_external")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = if (extCfg.enabled) YouTubeGold else customTheme.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    expandedSourceKey = if (extExpanded) null else "EXTERNAL_LINKS"
                                }
                        ) {
                            Text(
                                text = "روابط خارجية",
                                color = customTheme.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "روابط الويب والمواقع العامة",
                                color = customTheme.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = {
                                expandedSourceKey = if (extExpanded) null else "EXTERNAL_LINKS"
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("link_source_expand_external")
                        ) {
                            Icon(
                                imageVector = if (extExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "إعدادات روابط خارجية",
                                tint = customTheme.textSecondary
                            )
                        }

                        Switch(
                            checked = extCfg.enabled,
                            onCheckedChange = { onUpdateExternalLinksConfig(extCfg.copy(enabled = it)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentHex
                            ),
                            modifier = Modifier.testTag("link_source_switch_external")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = YouTubeGold,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = extCfg.customUrl.ifBlank { "يدعم جميع روابط البث المباشر ومشغلات الويب العامة" },
                                color = if (extCfg.customUrl.isNotBlank()) YouTubeGold else customTheme.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(customTheme.background)
                                .border(0.7.dp, accentHex.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .clickable {
                                    editingExternalUrl = true
                                    editingUrlText = extCfg.customUrl
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("link_source_edit_url_external")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "تعديل رابط خارجي",
                                    tint = accentHex,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "تعديل الرابط",
                                    color = customTheme.textPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = extExpanded) {
                        PerSourceOptionsPanel(
                            config = extCfg,
                            accentHex = accentHex,
                            customTheme = customTheme,
                            onUpdateConfig = onUpdateExternalLinksConfig
                        )
                    }
                }
                }
            }
        } else {
            // Separate Custom Link Card ("رابط مخصص")
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_link_card"),
                colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    val customExpanded = expandedSourceKey == "CUSTOM"
                    val customCfg = settings.customSourceConfig
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    expandedSourceKey = if (customExpanded) null else "CUSTOM"
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = if (customCfg.enabled) YouTubeGold else customTheme.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "رابط مخصص (مواقع إضافية)",
                                    color = customTheme.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "النطاقات المضافة (${settings.customLinkDomains.size})",
                                    color = customTheme.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { expandedSourceKey = if (customExpanded) null else "CUSTOM" },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("link_source_expand_custom")
                        ) {
                            Icon(
                                imageVector = if (customExpanded) Icons.Default.ExpandLess else Icons.Default.Tune,
                                contentDescription = "إعدادات الروابط المخصصة",
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Switch(
                            checked = customCfg.enabled,
                            onCheckedChange = {
                                onUpdateCustomSourceConfig(customCfg.copy(enabled = it))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentHex
                            ),
                            modifier = Modifier.testTag("link_source_switch_custom")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = YouTubeGold,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = customCfg.customUrl.ifBlank { "أضف أي نطاق موقع مثل vimeo.com أو رابطاً مثبتاً" },
                                color = if (customCfg.customUrl.isNotBlank()) YouTubeGold else customTheme.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(customTheme.background)
                                .border(0.7.dp, accentHex.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .clickable {
                                    editingCustomUrl = true
                                    editingUrlText = customCfg.customUrl
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("link_source_edit_url_custom")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "تعديل الرابط المخصص",
                                    tint = accentHex,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "تعديل الرابط",
                                    color = customTheme.textPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = customExpanded) {
                        PerSourceOptionsPanel(
                            config = customCfg,
                            accentHex = accentHex,
                            customTheme = customTheme,
                            onUpdateConfig = onUpdateCustomSourceConfig
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customDomainInput,
                            onValueChange = { customDomainInput = it },
                            placeholder = {
                                Text(
                                    text = "مثال: vimeo.com",
                                    color = customTheme.textSecondary,
                                    fontSize = 12.sp
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentHex,
                                unfocusedBorderColor = customTheme.border,
                                focusedTextColor = customTheme.textPrimary,
                                unfocusedTextColor = customTheme.textPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_link_domain_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (customDomainInput.isNotBlank()) {
                                    onAddCustomDomain(customDomainInput)
                                    customDomainInput = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentHex),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("add_custom_domain_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "إضافة موقع مخصص",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إضافة", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (settings.customLinkDomains.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            settings.customLinkDomains.forEach { domain ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(customTheme.surfaceVariant)
                                        .border(0.7.dp, accentHex.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = domain,
                                        color = customTheme.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    IconButton(
                                        onClick = { onRemoveCustomDomain(domain) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "حذف $domain",
                                            tint = YouTubeRed,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "لم تتم إضافة روابط أو نطاقات مخصصة بعد.",
                            color = customTheme.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }

    editingUrlSource?.let { source ->
        val currentCfg = settings.configFor(source)
        AlertDialog(
            onDismissRequest = { editingUrlSource = null },
            containerColor = customTheme.surface,
            title = {
                Text(
                    text = "تعديل رابط ${source.titleArabic}",
                    color = customTheme.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "حدّد رابط القناة أو الحساب المثبت لهذا المصدر (مثال: Instagram أو TikTok):",
                        color = customTheme.textSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = editingUrlText,
                        onValueChange = { editingUrlText = it },
                        placeholder = {
                            Text(
                                text = source.defaultSourceUrl.ifBlank { "https://..." },
                                color = customTheme.textSecondary,
                                fontSize = 12.sp
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentHex,
                            unfocusedBorderColor = customTheme.border,
                            focusedTextColor = customTheme.textPrimary,
                            unfocusedTextColor = customTheme.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_source_url_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            editingUrlText = source.defaultSourceUrl
                            onUpdateSourceConfig(source, currentCfg.copy(customUrl = ""))
                            editingUrlSource = null
                        },
                        modifier = Modifier.testTag("reset_source_url_button")
                    ) {
                        Text(
                            text = "استعادة الرابط الرسمي الافتراضي",
                            color = YouTubeGold,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editingUrlText.trim()
                        val normalized = if (trimmed.isBlank()) {
                            ""
                        } else {
                            LinkValidator.sanitizeAndAutoCorrect(trimmed).ifBlank { trimmed }
                        }
                        onUpdateSourceConfig(source, currentCfg.copy(customUrl = normalized))
                        editingUrlSource = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentHex),
                    modifier = Modifier.testTag("save_source_url_button")
                ) {
                    Text("حفظ الرابط", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingUrlSource = null }) {
                    Text("إلغاء", color = customTheme.textSecondary)
                }
            }
        )
    }

    if (editingExternalUrl || editingCustomUrl) {
        val isCustomMode = editingCustomUrl
        val currentCfg = if (isCustomMode) settings.customSourceConfig else settings.externalLinksConfig
        AlertDialog(
            onDismissRequest = {
                editingExternalUrl = false
                editingCustomUrl = false
            },
            containerColor = customTheme.surface,
            title = {
                Text(
                    text = if (isCustomMode) "تعديل الرابط المخصص" else "تعديل رابط خارجي افتراضي",
                    color = customTheme.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isCustomMode) {
                            "حدّد رابطاً مخصصاً مثبتاً (مثال: https://vimeo.com/...):"
                        } else {
                            "حدّد رابط ويب خارجي افتراضي للمتابعة أو التشغيل السريع:"
                        },
                        color = customTheme.textSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = editingUrlText,
                        onValueChange = { editingUrlText = it },
                        placeholder = {
                            Text(
                                text = "https://...",
                                color = customTheme.textSecondary,
                                fontSize = 12.sp
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentHex,
                            unfocusedBorderColor = customTheme.border,
                            focusedTextColor = customTheme.textPrimary,
                            unfocusedTextColor = customTheme.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_source_url_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editingUrlText.trim()
                        val normalized = if (trimmed.isBlank()) {
                            ""
                        } else {
                            LinkValidator.sanitizeAndAutoCorrect(trimmed).ifBlank { trimmed }
                        }
                        if (isCustomMode) {
                            onUpdateCustomSourceConfig(currentCfg.copy(customUrl = normalized))
                        } else {
                            onUpdateExternalLinksConfig(currentCfg.copy(customUrl = normalized))
                        }
                        editingExternalUrl = false
                        editingCustomUrl = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentHex),
                    modifier = Modifier.testTag("save_source_url_button")
                ) {
                    Text("حفظ الرابط", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editingExternalUrl = false
                        editingCustomUrl = false
                    }
                ) {
                    Text("إلغاء", color = customTheme.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun PerSourceOptionsPanel(
    config: LinkSourceConfig,
    accentHex: Color,
    customTheme: CustomThemePalette,
    onUpdateConfig: (LinkSourceConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        HorizontalDivider(color = customTheme.border, thickness = 0.5.dp)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "التشغيل التلقائي فور الاختيار",
                color = customTheme.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Switch(
                checked = config.autoPlay,
                onCheckedChange = { onUpdateConfig(config.copy(autoPlay = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentHex)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "السماح بالتحميل من هذا المصدر",
                color = customTheme.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Switch(
                checked = config.allowDownload,
                onCheckedChange = { onUpdateConfig(config.copy(allowDownload = it)) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentHex)
            )
        }
    }
}

fun shortQualityLabel(q: PreferredQuality): String = when (q) {
    PreferredQuality.AUTO -> "تلقائي"
    PreferredQuality.HIGH -> "1080p"
    PreferredQuality.MEDIUM -> "720p"
    PreferredQuality.STANDARD_480 -> "480p"
    PreferredQuality.LOW_360 -> "360p"
    PreferredQuality.DATA_SAVER -> "توفير البيانات"
}
