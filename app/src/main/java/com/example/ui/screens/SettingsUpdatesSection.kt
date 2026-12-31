package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.AppUpdateCheckState
import com.example.data.remote.AppUpdateManager
import com.example.ui.theme.CustomThemePalette
import kotlinx.coroutines.launch

/**
 * Self-contained collapsed-by-default "تحديثات التطبيق" Accordion Card inside Settings.
 * Checks `MisterAli-iq/Mister_Ali` GitHub Releases, displays changelog & APK size,
 * and opens the verified APK download cleanly while preserving all user data on upgrade.
 */
@Composable
internal fun SettingsAppUpdatesAccordionCard(
    accentHex: Color,
    customTheme: CustomThemePalette,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    initialStateOverride: AppUpdateCheckState? = null,
    enableBackgroundAutoCheck: Boolean = true
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentVersionName = remember { AppUpdateManager.getCurrentVersionName() }
    val currentVersionCode = remember { AppUpdateManager.getCurrentVersionCode() }

    var autoCheckEnabled by remember(context) {
        mutableStateOf(AppUpdateManager.isAutoCheckEnabled(context))
    }
    var lastCheckedAtMs by remember(context) {
        mutableLongStateOf(AppUpdateManager.getLastCheckedAtMs(context))
    }
    var updateState by remember(context, initialStateOverride) {
        mutableStateOf(
            initialStateOverride ?: AppUpdateManager.getCachedUpdateState(context, currentVersionName)
        )
    }

    fun triggerManualCheck() {
        if (updateState is AppUpdateCheckState.Checking) return
        updateState = AppUpdateCheckState.Checking
        coroutineScope.launch {
            val result = AppUpdateManager.checkForUpdates(context, currentVersionName)
            updateState = result
            lastCheckedAtMs = AppUpdateManager.getLastCheckedAtMs(context)
        }
    }

    // Quiet background check when Settings opens (throttled to every 30 min, only if auto-check is ON)
    LaunchedEffect(enableBackgroundAutoCheck, autoCheckEnabled, initialStateOverride) {
        if (enableBackgroundAutoCheck &&
            initialStateOverride == null &&
            AppUpdateManager.shouldRunAutoCheckNow(context)
        ) {
            val result = AppUpdateManager.checkForUpdates(context, currentVersionName)
            // Keep silent on background network error if we already have cached state
            if (result !is AppUpdateCheckState.Error || updateState is AppUpdateCheckState.Idle) {
                updateState = result
            }
            lastCheckedAtMs = AppUpdateManager.getLastCheckedAtMs(context)
        }
    }

    val isUpdateAvailable = updateState is AppUpdateCheckState.UpdateAvailable
    val headerBadgeText = when (val st = updateState) {
        is AppUpdateCheckState.UpdateAvailable -> "تحديث v${st.release.versionName}"
        is AppUpdateCheckState.UpToDate -> "محدّث"
        is AppUpdateCheckState.Checking -> "جارٍ الفحص"
        else -> "v$currentVersionName"
    }
    val summaryChips = buildList {
        add("الإصدار v$currentVersionName" to Color(0xFF0EA5E9))
        if (isUpdateAvailable) {
            add("تحديث جديد متاح" to Color(0xFF10B981))
        } else {
            add((if (autoCheckEnabled) "فحص تلقائي" else "فحص يدوي") to Color(0xFF8B5CF6))
        }
        add("GitHub Releases" to Color(0xFF6366F1))
    }

    AccordionSettingsCard(
        title = "تحديثات التطبيق",
        subtitle = if (isUpdateAvailable) {
            "يتوفر إصدار جديد جاهز للتنزيل والتثبيت المباشر"
        } else {
            "الإصدار الحالي v$currentVersionName • التحديث المباشر من GitHub Releases"
        },
        icon = if (isUpdateAvailable) Icons.Default.NewReleases else Icons.Default.SystemUpdate,
        accentHex = if (isUpdateAvailable) Color(0xFF10B981) else accentHex,
        accentStart = if (isUpdateAvailable) Color(0xFF10B981) else Color(0xFF0EA5E9),
        accentEnd = if (isUpdateAvailable) Color(0xFF059669) else Color(0xFF6366F1),
        badgeText = headerBadgeText,
        summaryChips = summaryChips,
        customTheme = customTheme,
        isExpanded = isExpanded,
        onToggle = onToggle,
        tag = "settings_app_updates_card"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // 1. Current Installed Version + Last Checked Summary
            SettingsGroupedCard(customTheme = customTheme) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF0EA5E9).copy(alpha = 0.22f), Color(0xFF6366F1).copy(alpha = 0.16f))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = Color(0xFF0EA5E9),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "✪Mr. Tubi • الإصدار v$currentVersionName",
                                color = customTheme.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "رقم البناء $currentVersionCode • آخر فحص: ${
                                    AppUpdateManager.formatRelativeCheckTimeArabic(lastCheckedAtMs)
                                }",
                                color = customTheme.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Primary "البحث عن التحديثات" Button (48dp touch target)
                    Button(
                        onClick = { triggerManualCheck() },
                        enabled = updateState !is AppUpdateCheckState.Checking,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentHex,
                            contentColor = Color.White,
                            disabledContainerColor = accentHex.copy(alpha = 0.45f),
                            disabledContentColor = Color.White.copy(alpha = 0.85f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_check_updates_button")
                    ) {
                        if (updateState is AppUpdateCheckState.Checking) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "جارٍ البحث عن التحديثات...",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "البحث عن التحديثات",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 2. Dynamic Result Banner / Update Available Card
            AnimatedVisibility(
                visible = updateState !is AppUpdateCheckState.Idle && updateState !is AppUpdateCheckState.Checking,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                when (val state = updateState) {
                    is AppUpdateCheckState.UpdateAvailable -> {
                        val release = state.release
                        val sizeText = AppUpdateManager.formatApkSize(release.apkSizeBytes)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.42f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_update_available_banner")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF10B981).copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NewReleases,
                                            contentDescription = null,
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "يوجد تحديث جديد متاح (v${release.versionName})",
                                            color = customTheme.textPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        val metaLine = buildString {
                                            append(release.title)
                                            if (sizeText.isNotBlank()) {
                                                append(" • ")
                                                append(sizeText)
                                            }
                                        }
                                        Text(
                                            text = metaLine,
                                            color = Color(0xFF10B981),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                HorizontalDivider(
                                    color = Color(0xFF10B981).copy(alpha = 0.22f),
                                    thickness = 0.7.dp
                                )

                                // Changelog ("ما الجديد")
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "ما الجديد في هذا الإصدار:",
                                        color = customTheme.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = customTheme.surface.copy(alpha = 0.8f),
                                        border = BorderStroke(0.6.dp, customTheme.border.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = release.changelog,
                                            color = customTheme.textSecondary,
                                            fontSize = 11.5.sp,
                                            lineHeight = 17.sp,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                // Primary Download & Install CTA
                                Button(
                                    onClick = { AppUpdateManager.openUpdateDownload(context, release) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF10B981),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("settings_download_update_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (sizeText.isNotBlank()) {
                                            "تنزيل التحديث الآن ($sizeText)"
                                        } else {
                                            "تنزيل التحديث الآن"
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                Text(
                                    text = "يثبّت التحديث فوق النسخة الحالية مباشرة بدون حذف بياناتك أو تحميلاتك أو إعداداتك.",
                                    color = customTheme.textSecondary,
                                    fontSize = 10.5.sp,
                                    lineHeight = 15.sp
                                )

                                TextButton(
                                    onClick = { AppUpdateManager.openReleasesPage(context, release.releasePageUrl) },
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("settings_open_release_page_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "عرض الإصدار على GitHub",
                                        color = Color(0xFF10B981),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    is AppUpdateCheckState.UpToDate -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.09f),
                            border = BorderStroke(0.8.dp, Color(0xFF10B981).copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_update_up_to_date_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "أنت تستخدم أحدث إصدار (v${state.currentVersion})",
                                        color = customTheme.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "تم التحقق من GitHub Releases ولا توجد تحديثات جديدة حالياً.",
                                        color = customTheme.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    is AppUpdateCheckState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.10f),
                            border = BorderStroke(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.38f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_update_error_banner")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = state.message,
                                        color = customTheme.textPrimary,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (state.canOpenReleasesPage) {
                                    OutlinedButton(
                                        onClick = { AppUpdateManager.openReleasesPage(context) },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(0.9.dp, Color(0xFFF59E0B).copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("settings_open_releases_fallback_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            tint = Color(0xFFF59E0B),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "فتح صفحة الإصدارات على GitHub",
                                            color = Color(0xFFF59E0B),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> Unit
                }
            }

            // 3. Auto-Check Toggle Tile
            LuxurySettingsToggleTile(
                title = "التحقق التلقائي من التحديثات",
                subtitle = "فحص الإصدارات الجديدة تلقائياً وإظهار شارة عند توفر تحديث",
                icon = Icons.Default.Autorenew,
                iconTint = Color(0xFF8B5CF6),
                checked = autoCheckEnabled,
                onCheckedChange = { enabled ->
                    autoCheckEnabled = enabled
                    AppUpdateManager.setAutoCheckEnabled(context, enabled)
                },
                accentColor = accentHex,
                customTheme = customTheme,
                switchTag = "settings_auto_check_updates_switch"
            )
        }
    }
}
