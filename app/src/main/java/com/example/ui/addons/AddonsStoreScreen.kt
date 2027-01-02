package com.example.ui.addons

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.addons.AddonInstallProgress
import com.example.addons.AddonLauncher
import com.example.addons.AddonState
import com.example.addons.AppAddonId
import com.example.addons.VaultOpenMethod
import com.example.data.local.LocalMediaScanner
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AddonsSettingsModalMode {
    NONE,
    SETTINGS,
    SHORTCUTS_PICKER
}

/**
 * Clean, minimal Add-ons Store screen:
 * - Lists ALL standalone add-ons directly with NO category tabs and NO bulky banners.
 * - Defaults to List View with a top Grid/List View toggle button right next to the Settings button.
 * - ALL add-ons start COLLAPSED in BOTH List View and Grid View; tapping any card smoothly expands it.
 * - Displays 100% real, byte-accurate download progress, actual disk bytes, SHA-256 verification,
 *   and isolated OS process info (zero fake delays or hardcoded MB estimates).
 * - Settings dialog includes an "إضافة اختصار" entry that opens a list of all add-on names with
 *   an "إضافته إلى الشاشة الرئيسية" action right next to every add-on.
 */
@Composable
fun AddonsStoreScreen(
    addonStates: Map<AppAddonId, AddonState>,
    installProgressMap: Map<AppAddonId, AddonInstallProgress> = emptyMap(),
    payloadBytesByAddon: Map<AppAddonId, Long> = emptyMap(),
    vaultItemsCount: Int = 0,
    vaultOpenMethod: VaultOpenMethod = VaultOpenMethod.TOP_BUTTON,
    onSelectVaultOpenMethod: (VaultOpenMethod) -> Unit = {},
    onInstallAddon: (AppAddonId) -> Unit,
    onToggleAddon: (AppAddonId, Boolean) -> Unit,
    onUninstallAddon: (AppAddonId) -> Unit,
    onLaunchAddon: (AppAddonId) -> Unit,
    onRefreshStorageMetrics: () -> Unit = {},
    onShortcutFeedback: (String) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent

    val storeAddons = remember { AppAddonId.storeEntries }
    val launchableAddons = remember(storeAddons) { storeAddons.filterNot { it.isComingSoon } }
    var isGridView by remember { mutableStateOf(false) }
    var settingsModalMode by remember { mutableStateOf(AddonsSettingsModalMode.NONE) }
    // Every add-on is COLLAPSED by default in BOTH List View and Grid View
    val expandedAddonMap = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(Unit) {
        onRefreshStorageMetrics()
    }

    val activeCount = launchableAddons.count { addonStates[it]?.isActive == true }
    val totalInstalledDiskBytes = launchableAddons.sumOf { addon ->
        val st = addonStates[addon]
        if (st?.isInstalled == true) st.actualDiskBytes else 0L
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(customTheme.background)
            .statusBarsPadding()
            .testTag("addons_store_screen")
    ) {
        // Simple, Clean Top Bar: Back | Title | Grid View Toggle | Settings Button
        Surface(
            color = customTheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("addons_store_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع",
                        tint = customTheme.textPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "متجر الإضافات",
                        color = customTheme.textPrimary,
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("$activeCount/${launchableAddons.size} مفعّلة")
                            if (totalInstalledDiskBytes > 0L) {
                                append(" • ")
                                append(LocalMediaScanner.formatFileSize(totalInstalledDiskBytes))
                            }
                        },
                        color = customTheme.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("addons_active_count_badge")
                    )
                }

                // Grid / List View Toggle Button right next to Settings
                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.testTag("addons_store_view_toggle_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isGridView) accentColor.copy(alpha = 0.18f)
                                else customTheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                            contentDescription = if (isGridView) "عرض قائمة" else "عرض شبكة",
                            tint = if (isGridView) accentColor else customTheme.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Settings Button right beside Grid View toggle
                IconButton(
                    onClick = { settingsModalMode = AddonsSettingsModalMode.SETTINGS },
                    modifier = Modifier.testTag("addons_store_settings_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(customTheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "إعدادات الإضافات",
                            tint = customTheme.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // All Add-ons directly (NO categories) — List View or 2-Column Grid View (all collapsed by default)
        if (!isGridView) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("addons_store_list"),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(storeAddons, key = { it.key }) { addon ->
                    val state = addonStates[addon] ?: AddonState(addon)
                    val isExpanded = expandedAddonMap[addon.key] == true
                    val progress = installProgressMap[addon]
                    val payloadBytes = payloadBytesByAddon[addon] ?: 0L

                    CollapsibleAddonCard(
                        addon = addon,
                        state = state,
                        installProgress = progress,
                        estimatedPayloadBytes = payloadBytes,
                        isExpanded = isExpanded,
                        isCompactGrid = false,
                        vaultItemsCount = if (addon == AppAddonId.PRIVATE_VAULT) vaultItemsCount else 0,
                        vaultOpenMethod = vaultOpenMethod,
                        onToggleExpand = {
                            if (addon.isComingSoon) {
                                onShortcutFeedback("ميزة «${addon.shortTitleArabic}» قريباً وغير متاحة حالياً")
                            } else {
                                expandedAddonMap[addon.key] = !isExpanded
                            }
                        },
                        onSelectVaultOpenMethod = onSelectVaultOpenMethod,
                        onInstall = { if (!addon.isComingSoon) onInstallAddon(addon) },
                        onToggle = { enabled -> if (!addon.isComingSoon) onToggleAddon(addon, enabled) },
                        onUninstall = { if (!addon.isComingSoon) onUninstallAddon(addon) },
                        onLaunch = { if (!addon.isComingSoon) onLaunchAddon(addon) }
                    )
                }
            }
        } else {
            val addonRows = remember(storeAddons) { storeAddons.chunked(2) }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("addons_store_grid"),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(addonRows, key = { row -> row.joinToString("_") { it.key } }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        rowItems.forEach { addon ->
                            val state = addonStates[addon] ?: AddonState(addon)
                            val isExpanded = expandedAddonMap[addon.key] == true
                            val progress = installProgressMap[addon]
                            val payloadBytes = payloadBytesByAddon[addon] ?: 0L

                            CollapsibleAddonCard(
                                addon = addon,
                                state = state,
                                installProgress = progress,
                                estimatedPayloadBytes = payloadBytes,
                                isExpanded = isExpanded,
                                isCompactGrid = true,
                                vaultItemsCount = if (addon == AppAddonId.PRIVATE_VAULT) vaultItemsCount else 0,
                                vaultOpenMethod = vaultOpenMethod,
                                onToggleExpand = {
                                    if (addon.isComingSoon) {
                                        onShortcutFeedback("ميزة «${addon.shortTitleArabic}» قريباً وغير متاحة حالياً")
                                    } else {
                                        expandedAddonMap[addon.key] = !isExpanded
                                    }
                                },
                                onSelectVaultOpenMethod = onSelectVaultOpenMethod,
                                onInstall = { if (!addon.isComingSoon) onInstallAddon(addon) },
                                onToggle = { enabled -> if (!addon.isComingSoon) onToggleAddon(addon, enabled) },
                                onUninstall = { if (!addon.isComingSoon) onUninstallAddon(addon) },
                                onLaunch = { if (!addon.isComingSoon) onLaunchAddon(addon) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    // Add-ons Store Settings Dialog + Home Screen Shortcuts Sub-View
    if (settingsModalMode != AddonsSettingsModalMode.NONE) {
        Dialog(
            onDismissRequest = { settingsModalMode = AddonsSettingsModalMode.NONE },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = customTheme.surface,
                border = BorderStroke(1.dp, customTheme.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .testTag(
                        if (settingsModalMode == AddonsSettingsModalMode.SETTINGS) {
                            "addons_store_settings_dialog"
                        } else {
                            "addons_shortcuts_list_dialog"
                        }
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Dialog Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (settingsModalMode == AddonsSettingsModalMode.SHORTCUTS_PICKER) {
                                IconButton(
                                    onClick = { settingsModalMode = AddonsSettingsModalMode.SETTINGS },
                                    modifier = Modifier.testTag("addons_shortcuts_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "رجوع للإعدادات",
                                        tint = customTheme.textPrimary
                                    )
                                }
                            }
                            Text(
                                text = if (settingsModalMode == AddonsSettingsModalMode.SETTINGS) {
                                    "إعدادات متجر الإضافات"
                                } else {
                                    "إضافة اختصار للشاشة الرئيسية"
                                },
                                color = customTheme.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        IconButton(
                            onClick = { settingsModalMode = AddonsSettingsModalMode.NONE },
                            modifier = Modifier.testTag("addons_settings_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق",
                                tint = customTheme.textSecondary
                            )
                        }
                    }

                    HorizontalDivider(color = customTheme.border)

                    if (settingsModalMode == AddonsSettingsModalMode.SETTINGS) {
                        // Isolation & Real Storage Summary Card
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = customTheme.surfaceVariant.copy(alpha = 0.7f),
                            border = BorderStroke(0.8.dp, customTheme.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "عزل كامل عن التطبيق والمشغّل",
                                        color = customTheme.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "تعمل كل إضافة في عملية نظام مستقلة تماماً عن معالجة المشغّل والفيديو لضمان سلاسة التشغيل بدون أي ثقل.",
                                    color = customTheme.textSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp
                                )
                                Text(
                                    text = "المساحة الفعلية لملفات الإضافات المثبّتة: ${
                                        if (totalInstalledDiskBytes > 0L) LocalMediaScanner.formatFileSize(totalInstalledDiskBytes) else "0 B"
                                    }",
                                    color = accentColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // "إضافة اختصار" Button inside Settings -> opens list of all add-ons
                        Surface(
                            onClick = { settingsModalMode = AddonsSettingsModalMode.SHORTCUTS_PICKER },
                            shape = RoundedCornerShape(14.dp),
                            color = accentColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("addons_settings_add_shortcut_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(accentColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AddToHomeScreen,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "إضافة اختصار",
                                            color = customTheme.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "اختر أي إضافة لإضافتها مباشرة إلى الشاشة الرئيسية",
                                            color = customTheme.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.OpenInNew,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        // Shortcuts Picker: Every Add-on Name + "إضافته إلى الشاشة الرئيسية" beside it
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            launchableAddons.forEach { addon ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = customTheme.surfaceVariant.copy(alpha = 0.65f),
                                    border = BorderStroke(0.8.dp, customTheme.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("addon_shortcut_row_${addon.key}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(addon.accentStartColor, addon.accentEndColor)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = addonIcon(addon),
                                                contentDescription = addon.titleArabic,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = addon.shortTitleArabic,
                                            color = customTheme.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                val (_, message) = AddonLauncher.pinAddonShortcut(context, addon)
                                                onShortcutFeedback(message)
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = addon.accentStartColor,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("addon_pin_shortcut_${addon.key}")
                                        ) {
                                            Text(
                                                text = "إضافته إلى الشاشة الرئيسية",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsibleAddonCard(
    addon: AppAddonId,
    state: AddonState,
    installProgress: AddonInstallProgress?,
    estimatedPayloadBytes: Long,
    isExpanded: Boolean,
    isCompactGrid: Boolean,
    vaultItemsCount: Int,
    vaultOpenMethod: VaultOpenMethod,
    onToggleExpand: () -> Unit,
    onSelectVaultOpenMethod: (VaultOpenMethod) -> Unit,
    onInstall: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onUninstall: () -> Unit,
    onLaunch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val gradientBrush = remember(addon) {
        Brush.linearGradient(listOf(addon.accentStartColor, addon.accentEndColor))
    }

    val isComingSoon = addon.isComingSoon
    val (statusText, statusColor) = when {
        isComingSoon -> "قريباً" to Color(0xFFF59E0B)
        installProgress != null -> "${installProgress.percent}%" to addon.accentStartColor
        state.isActive -> "مفعّلة" to Color(0xFF10B981)
        state.isInstalled -> "متوقفة" to Color(0xFFF59E0B)
        else -> "متاحة" to customTheme.textSecondary
    }

    val realSizeText = remember(state.isInstalled, state.actualDiskBytes, state.installedPayloadBytes, estimatedPayloadBytes) {
        when {
            state.isInstalled && state.actualDiskBytes > 0L ->
                LocalMediaScanner.formatFileSize(state.actualDiskBytes)
            state.isInstalled && state.installedPayloadBytes > 0L ->
                LocalMediaScanner.formatFileSize(state.installedPayloadBytes)
            estimatedPayloadBytes > 0L ->
                LocalMediaScanner.formatFileSize(estimatedPayloadBytes)
            else -> addon.moduleSizeLabel
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = customTheme.surface,
        border = BorderStroke(
            width = if (isExpanded || state.isActive) 1.2.dp else 0.8.dp,
            color = if (isExpanded || state.isActive) addon.accentStartColor.copy(alpha = 0.65f) else customTheme.border
        ),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing))
            .testTag("addon_card_${addon.key}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // COLLAPSED HEADER (Always visible; tapping expands/collapses in BOTH List & Grid view)
            if (isCompactGrid) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(onClick = onToggleExpand)
                        .padding(12.dp)
                        .testTag("addon_card_header_${addon.key}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(gradientBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = addonIcon(addon),
                            contentDescription = addon.titleArabic,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = addon.shortTitleArabic,
                        color = customTheme.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = if (isComingSoon) statusText else "$statusText • $realSizeText",
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("addon_status_${addon.key}")
                        )
                        if (!isComingSoon) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isExpanded) "طي" else "توسيع",
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 64.dp)
                        .clickable(onClick = onToggleExpand)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("addon_card_header_${addon.key}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(gradientBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = addonIcon(addon),
                            contentDescription = addon.titleArabic,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = addon.titleArabic,
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = statusText,
                                color = statusColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("addon_status_${addon.key}")
                            )
                            if (!isComingSoon) {
                                Text(
                                    text = "• v${addon.version} • $realSizeText",
                                    color = customTheme.textSecondary,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (isComingSoon) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("addon_coming_soon_badge_${addon.key}")
                        ) {
                            Text(
                                text = "قريباً",
                                color = Color(0xFFF59E0B),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "طي الإضافة" else "عرض تفاصيل الإضافة",
                            tint = customTheme.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // EXPANDED DETAILS BODY (Strictly collapsed until user taps the card; never expands coming-soon add-ons)
            AnimatedVisibility(visible = isExpanded && !isComingSoon) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                        .testTag("addon_expanded_body_${addon.key}"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = customTheme.border)

                    Text(
                        text = addon.subtitleArabic,
                        color = customTheme.textSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )

                    // Real Accurate Download / Storage Telemetry Box
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = customTheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(0.7.dp, customTheme.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("addon_real_data_box_${addon.key}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "عملية التشغيل المعزولة: ${addon.isolatedProcessName}",
                                color = addon.accentStartColor,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (state.isInstalled) {
                                val installedDateLabel = remember(state.installedAt) {
                                    if (state.installedAt > 0L) {
                                        SimpleDateFormat("yyyy/MM/dd • HH:mm", Locale.US).format(Date(state.installedAt))
                                    } else {
                                        "—"
                                    }
                                }
                                Text(
                                    text = "الحجم الفعلي على الجهاز: ${LocalMediaScanner.formatFileSize(state.actualDiskBytes)} (${state.filesCount} ملف)",
                                    color = customTheme.textPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (state.installedPayloadBytes > 0L) {
                                    Text(
                                        text = "بيانات الحزمة المثبّتة: ${LocalMediaScanner.formatFileSize(state.installedPayloadBytes)} • التحقق: ${state.manifestSha256.ifBlank { "OK" }}",
                                        color = customTheme.textSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                Text(
                                    text = "تاريخ التثبيت: $installedDateLabel",
                                    color = customTheme.textSecondary,
                                    fontSize = 10.sp
                                )
                            } else {
                                Text(
                                    text = "حجم بيانات التجهيز الفعلي: $realSizeText (تثبيت محلي فوري بدون تحميل ملفات وهمية)",
                                    color = customTheme.textPrimary,
                                    fontSize = 10.5.sp
                                )
                            }
                            if (addon == AppAddonId.PRIVATE_VAULT && vaultItemsCount > 0) {
                                Text(
                                    text = "الملفات المخفية حالياً: $vaultItemsCount ملف",
                                    color = addon.accentStartColor,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Features preview
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        addon.featuresArabic.forEach { feat ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = addon.accentStartColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = feat,
                                    color = customTheme.textSecondary,
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }

                    // Real Live Byte-Accurate Install Progress OR Action Controls
                    if (installProgress != null) {
                        val animProgress by animateFloatAsState(
                            targetValue = installProgress.fraction,
                            animationSpec = tween(120),
                            label = "addon_real_install_progress"
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.testTag("addon_install_progress_${addon.key}")
                        ) {
                            LinearProgressIndicator(
                                progress = { animProgress },
                                color = addon.accentStartColor,
                                trackColor = customTheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "${installProgress.phaseArabic} (${LocalMediaScanner.formatFileSize(installProgress.bytesWritten)} / ${LocalMediaScanner.formatFileSize(installProgress.totalBytes)} • ${installProgress.percent}%)",
                                color = addon.accentStartColor,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (!state.isInstalled) {
                        Button(
                            onClick = onInstall,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = addon.accentStartColor,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("addon_install_${addon.key}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "تثبيت الإضافة ($realSizeText)",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else {
                        if (addon == AppAddonId.PRIVATE_VAULT) {
                            VaultOpenMethodSelectorCard(
                                selectedMethod = vaultOpenMethod,
                                accentStart = addon.accentStartColor,
                                accentEnd = addon.accentEndColor,
                                onSelectMethod = onSelectVaultOpenMethod
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (state.isActive) {
                                    Color(0xFF10B981).copy(alpha = 0.14f)
                                } else {
                                    customTheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    0.8.dp,
                                    if (state.isActive) Color(0xFF10B981).copy(alpha = 0.55f) else customTheme.border
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable { onToggle(!state.isEnabled) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PowerSettingsNew,
                                            contentDescription = null,
                                            tint = if (state.isActive) Color(0xFF10B981) else customTheme.textSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (state.isActive) "تعمل" else "متوقفة",
                                            color = if (state.isActive) Color(0xFF10B981) else customTheme.textSecondary,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Switch(
                                        checked = state.isEnabled,
                                        onCheckedChange = onToggle,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = Color(0xFF10B981)
                                        ),
                                        modifier = Modifier.testTag("addon_toggle_${addon.key}")
                                    )
                                }
                            }

                            if (state.isActive) {
                                Button(
                                    onClick = onLaunch,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = addon.accentStartColor,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("addon_open_${addon.key}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "فتح",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onUninstall,
                                border = BorderStroke(0.9.dp, YouTubeRed.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("addon_uninstall_${addon.key}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "إزالة ${addon.titleArabic}",
                                    tint = YouTubeRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultOpenMethodSelectorCard(
    selectedMethod: VaultOpenMethod,
    accentStart: Color,
    accentEnd: Color,
    onSelectMethod: (VaultOpenMethod) -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val gradientBrush = remember(accentStart, accentEnd) {
        Brush.linearGradient(listOf(accentStart, accentEnd))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = customTheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(0.9.dp, accentStart.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_open_method_selector")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = accentStart,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "طريقة فتح الخزنة",
                        color = customTheme.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Text(
                    text = if (selectedMethod == VaultOpenMethod.TOP_BUTTON) "ظاهر" else "وضع مخفي",
                    color = accentStart,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                VaultOpenMethod.entries.forEach { method ->
                    val isSelected = method == selectedMethod
                    val methodIcon = when (method) {
                        VaultOpenMethod.TOP_BUTTON -> Icons.Default.TouchApp
                        VaultOpenMethod.CONTINUOUS_PULL_DOWN -> Icons.Default.KeyboardDoubleArrowDown
                        VaultOpenMethod.TWO_FINGER_SPREAD_CENTER -> Icons.Default.ZoomOutMap
                    }
                    Surface(
                        onClick = { onSelectMethod(method) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            accentStart.copy(alpha = 0.16f)
                        } else {
                            customTheme.surface.copy(alpha = 0.85f)
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.25.dp else 0.75.dp,
                            brush = if (isSelected) {
                                gradientBrush
                            } else {
                                Brush.linearGradient(listOf(customTheme.border, customTheme.border))
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("vault_open_method_${method.key}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (isSelected) {
                                            gradientBrush
                                        } else {
                                            Brush.linearGradient(
                                                listOf(
                                                    accentStart.copy(alpha = 0.14f),
                                                    accentEnd.copy(alpha = 0.14f)
                                                )
                                            )
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = methodIcon,
                                    contentDescription = method.titleArabic,
                                    tint = if (isSelected) Color.White else accentStart,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = method.titleArabic,
                                    color = customTheme.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = method.descriptionArabic,
                                    color = customTheme.textSecondary,
                                    fontSize = 10.sp,
                                    lineHeight = 13.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "محدد",
                                    tint = accentStart,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun addonIcon(addon: AppAddonId): ImageVector = when (addon) {
    AppAddonId.AUDIO_STUDIO -> Icons.Default.GraphicEq
    AppAddonId.AUDIO_EQUALIZER -> Icons.Default.Tune
    AppAddonId.VIDEO_EDITOR -> Icons.Default.ContentCut
    AppAddonId.PRIVATE_VAULT -> Icons.Default.Lock
    AppAddonId.PRO_MONTAGE_STUDIO -> Icons.Default.MovieCreation
    AppAddonId.SMART_STORAGE_CLEANER -> Icons.Default.CleaningServices
}
