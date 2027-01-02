package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sd
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.AppAccentColor
import com.example.model.AppSettings
import com.example.model.AppThemeMode
import com.example.model.AudioDownloadQuality
import com.example.model.DefaultDownloadFormat
import com.example.model.DefaultHomeContent
import com.example.model.DownloadStorageLocation
import com.example.model.PreferredQuality
import com.example.model.SongCategory
import com.example.model.VideoFrameRatePreference
import com.example.ui.components.PublisherAvatar
import com.example.ui.theme.CustomThemePalette
import com.example.ui.theme.YouTubeRed
import com.example.ui.viewmodel.AuthUserUi

@Composable
internal fun SettingsAccountSectionCard(
    authUser: AuthUserUi?,
    isSigningIn: Boolean,
    isLinkingYouTube: Boolean,
    authErrorMessage: String?,
    accentHex: Color,
    customTheme: CustomThemePalette,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onYouTubeSyncClick: () -> Unit,
    onOpenYouTubeChannel: (String, String) -> Unit
) {
    SettingsGroupedCard(
        customTheme = customTheme,
        borderColor = if (authUser != null) accentHex.copy(alpha = 0.42f) else customTheme.border.copy(alpha = 0.72f),
        modifier = Modifier.testTag("settings_account_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            if (authUser != null) {
                val effectiveAvatar = authUser.youtubeChannelAvatarUrl ?: authUser.photoUrl
                val effectiveName = authUser.youtubeChannelTitle.ifBlank {
                    authUser.displayName.ifBlank { "حساب Google" }
                }
                val accountStatusLabel = when {
                    authUser.isSyncingYouTubeAccount -> "جارٍ المزامنة"
                    authUser.youtubeAuthorized -> "متصل بيوتيوب"
                    else -> "مسجّل الدخول"
                }
                val accountStatusColor = if (authUser.youtubeAuthorized) Color(0xFF10B981) else accentHex

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!effectiveAvatar.isNullOrBlank()) {
                        val sizedAvatar = com.example.data.cache.AppCacheManager.rememberSizedImageModel(
                            rawUrl = effectiveAvatar,
                            widthDp = 50,
                            heightDp = 50,
                            compactCard = true
                        )
                        AsyncImage(
                            model = sizedAvatar ?: effectiveAvatar,
                            contentDescription = effectiveName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .border(1.4.dp, accentHex.copy(alpha = 0.7f), CircleShape)
                                .testTag("settings_account_avatar")
                        )
                    } else {
                        PublisherAvatar(
                            avatarUrl = null,
                            channelName = effectiveName.ifBlank { authUser.email },
                            size = 46.dp,
                            modifier = Modifier.testTag("settings_account_avatar")
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = effectiveName,
                                color = customTheme.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = accountStatusColor.copy(alpha = 0.13f)
                            ) {
                                Text(
                                    text = accountStatusLabel,
                                    color = accountStatusColor,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        val subLine = listOfNotNull(
                            authUser.youtubeChannelHandle.takeIf { it.isNotBlank() },
                            authUser.email.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (subLine.isNotBlank()) {
                            Text(
                                text = subLine,
                                color = customTheme.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val statusLine = when {
                            authUser.isSyncingYouTubeAccount -> "جارٍ مزامنة قناة يوتيوب والاشتراكات..."
                            authUser.youtubeAuthorized -> listOfNotNull(
                                authUser.youtubeSubscribersCount.takeIf { it.isNotBlank() },
                                authUser.youtubeVideosCount.takeIf { it.isNotBlank() },
                                "اشتراكات: ${authUser.youtubeSubscriptions.size}",
                                "قوائم: ${authUser.youtubePlaylistsCount}"
                            ).joinToString(" • ")
                            else -> "اربط يوتيوب لمزامنة قناتك واشتراكاتك"
                        }
                        Text(
                            text = statusLine,
                            color = if (authUser.youtubeAuthorized) Color(0xFF10B981) else customTheme.textSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = onSignOutClick,
                        shape = RoundedCornerShape(12.dp),
                        color = YouTubeRed.copy(alpha = 0.10f),
                        border = BorderStroke(0.8.dp, YouTubeRed.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_sign_out_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "تسجيل الخروج",
                                tint = YouTubeRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("خروج", color = YouTubeRed, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isBusyLinking = isLinkingYouTube || authUser.isSyncingYouTubeAccount
                    val syncAccent = if (authUser.youtubeAuthorized) Color(0xFF10B981) else accentHex
                    Surface(
                        onClick = onYouTubeSyncClick,
                        enabled = !isBusyLinking,
                        shape = RoundedCornerShape(12.dp),
                        color = syncAccent.copy(alpha = 0.12f),
                        border = BorderStroke(0.8.dp, syncAccent.copy(alpha = 0.48f)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_youtube_sync_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isBusyLinking) {
                                CircularProgressIndicator(
                                    color = syncAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("جارٍ الربط...", color = syncAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(
                                    imageVector = if (authUser.youtubeAuthorized) Icons.Default.Sync else Icons.Default.Link,
                                    contentDescription = null,
                                    tint = syncAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (authUser.youtubeAuthorized) "تحديث يوتيوب" else "ربط يوتيوب",
                                    color = syncAccent,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (authUser.youtubeChannelId.isNotBlank()) {
                        Surface(
                            onClick = {
                                onOpenYouTubeChannel(
                                    authUser.youtubeChannelId,
                                    authUser.youtubeChannelTitle.ifBlank { "قناتي" }
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = YouTubeRed.copy(alpha = 0.10f),
                            border = BorderStroke(0.8.dp, YouTubeRed.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_my_channel_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayCircleOutline,
                                    contentDescription = null,
                                    tint = YouTubeRed,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "قناتي: ${authUser.youtubeChannelTitle.ifBlank { "القناة" }}",
                                    color = customTheme.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    authUser.youtubeSubscriptions.take(15).forEach { sub ->
                        Surface(
                            onClick = { onOpenYouTubeChannel(sub.channelId, sub.title) },
                            shape = RoundedCornerShape(12.dp),
                            color = customTheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(0.7.dp, customTheme.border.copy(alpha = 0.65f)),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = sub.title,
                                    color = customTheme.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(accentHex.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = accentHex,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "حساب Google والمزامنة",
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "مزامنة المفضلة والقوائم وربط قناتك بسهولة",
                            color = customTheme.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onSignInClick,
                    enabled = !isSigningIn,
                    colors = ButtonDefaults.buttonColors(containerColor = accentHex, contentColor = Color.White),
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("settings_sign_in_button")
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جارٍ تسجيل الدخول...", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تسجيل الدخول بحساب Google", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (!authErrorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = authErrorMessage,
                    color = YouTubeRed,
                    fontSize = 11.sp,
                    modifier = Modifier.testTag("settings_auth_error")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsAppearanceAccordionContent(
    settings: AppSettings,
    isGeneralMode: Boolean,
    basimMode: Boolean,
    accentHex: Color,
    customTheme: CustomThemePalette,
    onUpdateSettings: (AppSettings) -> Unit,
    onOpenHomeContentPicker: () -> Unit
) {
    // 1. Theme Mode & Accent Palette
    SettingsSubGroupCard(
        title = "الثيم ولون التمييز",
        icon = Icons.Default.Palette,
        accentColor = Color(0xFF0EA5E9),
        statusBadge = settings.themeMode.titleArabic,
        customTheme = customTheme
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppThemeMode.entries.chunked(2).forEach { rowModes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowModes.forEach { mode ->
                        ThemeModePreviewTile(
                            mode = mode,
                            isSelected = settings.themeMode == mode,
                            accentColor = accentHex,
                            customTheme = customTheme,
                            onClick = { onUpdateSettings(settings.copy(themeMode = mode)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowModes.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = customTheme.border.copy(alpha = 0.5f), thickness = 0.6.dp)
        Spacer(modifier = Modifier.height(9.dp))

        Text(
            text = "لون التمييز",
            color = customTheme.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AppAccentColor.entries.forEach { accent ->
                val isSelected = settings.accentColor == accent
                val swatchColor = Color(accent.hex)
                Surface(
                    onClick = { onUpdateSettings(settings.copy(accentColor = accent)) },
                    shape = RoundedCornerShape(13.dp),
                    color = if (isSelected) swatchColor.copy(alpha = 0.13f) else Color.Transparent,
                    border = BorderStroke(
                        width = if (isSelected) 1.1.dp else 0.dp,
                        color = if (isSelected) swatchColor.copy(alpha = 0.55f) else Color.Transparent
                    ),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 50.dp, minHeight = 56.dp)
                        .testTag("settings_accent_${accent.name.lowercase()}")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isSelected) 2.2.dp else 0.8.dp,
                                    color = if (isSelected) Color.White else swatchColor.copy(alpha = 0.35f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = if (accent == AppAccentColor.GOLD) Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = accent.titleArabic.substringBefore(" "),
                            color = if (isSelected) swatchColor else customTheme.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // 2. Home Screen & Navigation Bar
    SettingsSubGroupCard(
        title = "الشاشة الرئيسية والتنقل",
        icon = Icons.Default.Home,
        accentColor = Color(0xFF6366F1),
        statusBadge = if (settings.isGridView) "شبكي" else "قائمة",
        customTheme = customTheme
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LuxuryActionRowButton(
                title = "محتوى الصفحة الرئيسية الافتراضي",
                subtitle = "المحتوى المعروض عند فتح التطبيق",
                icon = Icons.Default.AutoAwesome,
                accentStart = Color(0xFF6366F1),
                accentEnd = Color(0xFF8B5CF6),
                customTheme = customTheme,
                badgeValue = settings.effectiveDefaultHomeContentLabel,
                badgeTag = "settings_default_home_content_value",
                buttonTag = "settings_default_home_content_button",
                onClick = onOpenHomeContentPicker
            )

            LuxurySettingsToggleTile(
                title = "العرض الشبكي في الرئيسية",
                subtitle = "عرض الفيديوهات بعمودين أو أكثر بدل القائمة",
                icon = Icons.Default.GridView,
                iconTint = Color(0xFF0EA5E9),
                checked = settings.isGridView,
                onCheckedChange = { onUpdateSettings(settings.copy(isGridView = it)) },
                accentColor = accentHex,
                customTheme = customTheme
            )

            LuxurySettingsToggleTile(
                title = "شريط الريلزات في الرئيسية",
                subtitle = "عرض مقاطع الشورتس ضمن الصفحة الرئيسية",
                icon = Icons.Default.PlayCircleOutline,
                iconTint = Color(0xFFEC4899),
                checked = settings.showReelsInHome,
                onCheckedChange = { onUpdateSettings(settings.copy(showReelsInHome = it)) },
                accentColor = accentHex,
                customTheme = customTheme,
                switchTag = "toggle_hide_reels_in_home"
            )

            LuxurySettingsToggleTile(
                title = "تثبيت الشريط السفلي",
                subtitle = "إبقاء شريط التنقل ظاهراً دائماً أثناء التمرير",
                icon = Icons.Default.ViewAgenda,
                iconTint = Color(0xFF8B5CF6),
                checked = settings.keepBottomBarVisible,
                onCheckedChange = { onUpdateSettings(settings.copy(keepBottomBarVisible = it)) },
                accentColor = accentHex,
                customTheme = customTheme,
                switchTag = "toggle_keep_bottom_bar_visible"
            )

            if (!settings.keepBottomBarVisible) {
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = customTheme.surface,
                    border = BorderStroke(0.75.dp, accentHex.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bottom_bar_auto_restore_delay_section")
                ) {
                    Column(modifier = Modifier.padding(11.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = accentHex,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "وقت عودة الشريط السفلي",
                                color = customTheme.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "يعود بعد التوقف عن التمرير بـ ${
                                AppSettings.formatBottomBarRestoreDelayArabic(settings.bottomBarAutoRestoreSeconds)
                            }",
                            color = customTheme.textSecondary,
                            fontSize = 10.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppSettings.bottomBarRestoreDelayChoicesSeconds.forEach { seconds ->
                                val isSelected = AppSettings.normalizeBottomBarRestoreSeconds(
                                    settings.bottomBarAutoRestoreSeconds
                                ) == seconds
                                LuxurySelectablePill(
                                    label = AppSettings.formatBottomBarRestoreDelayArabic(seconds),
                                    isSelected = isSelected,
                                    accentColor = accentHex,
                                    customTheme = customTheme,
                                    onClick = {
                                        onUpdateSettings(settings.copy(bottomBarAutoRestoreSeconds = seconds))
                                    },
                                    testTag = "bottom_bar_restore_delay_${seconds}s"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 3. Categories Bar — ONLY shown in Artist modes
    if (!isGeneralMode) {
        Spacer(modifier = Modifier.height(10.dp))
        SettingsSubGroupCard(
            title = "شريط الفئات والفرز",
            icon = Icons.Default.Category,
            accentColor = Color(0xFF06B6D4),
            statusBadge = if (!settings.hideCategoriesBar) "ظاهر" else "مخفي",
            customTheme = customTheme
        ) {
            LuxurySettingsToggleTile(
                title = "إظهار شريط الفئات",
                subtitle = "عرض شريط الفئات والفرز في الواجهة الرئيسية",
                icon = Icons.Default.Category,
                iconTint = Color(0xFF06B6D4),
                checked = !settings.hideCategoriesBar,
                onCheckedChange = { showBar -> onUpdateSettings(settings.copy(hideCategoriesBar = !showBar)) },
                accentColor = accentHex,
                customTheme = customTheme,
                switchTag = "toggle_show_categories_bar"
            )

            if (!settings.hideCategoriesBar) {
                Spacer(modifier = Modifier.height(9.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SongCategory.entries
                        .filter {
                            it != SongCategory.ALL &&
                                it != SongCategory.IMPORTED &&
                                (!basimMode || (it != SongCategory.CONCERTS && it != SongCategory.FEATURED))
                        }
                        .forEach { cat ->
                            val isVisible = !settings.hiddenCategories.contains(cat)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = customTheme.surface,
                                border = BorderStroke(
                                    0.65.dp,
                                    if (isVisible) accentHex.copy(alpha = 0.28f) else customTheme.border.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = cat.displayTitle(basimMode),
                                        color = customTheme.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Switch(
                                        checked = isVisible,
                                        onCheckedChange = { showCat ->
                                            val nextHidden = settings.hiddenCategories.toMutableSet().apply {
                                                if (showCat) remove(cat) else add(cat)
                                            }
                                            onUpdateSettings(settings.copy(hiddenCategories = nextHidden))
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = accentHex
                                        ),
                                        modifier = Modifier.testTag("category_visibility_switch_${cat.name.lowercase()}")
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
internal fun SettingsLocalFilesAccordionContent(
    settings: AppSettings,
    localVideosCount: Int,
    customTheme: CustomThemePalette,
    onUpdateSettings: (AppSettings) -> Unit,
    onOpenLocalMediaHub: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LuxurySettingsToggleTile(
            title = "تفعيل قسم ملفات الهاتف المحلية",
            subtitle = "إظهار وإدارة فيديوهات الجهاز داخل التطبيق",
            icon = Icons.Default.FolderOpen,
            iconTint = Color(0xFF14B8A6),
            checked = settings.showLocalDeviceFiles,
            onCheckedChange = { enabled ->
                onUpdateSettings(settings.copy(showLocalDeviceFiles = enabled))
            },
            accentColor = Color(0xFF14B8A6),
            customTheme = customTheme,
            switchTag = "toggle_show_local_files_switch"
        )

        LuxurySettingsToggleTile(
            title = "عرض في الصفحة الرئيسية",
            subtitle = "تضمين ملفات الهاتف داخل قائمة الرئيسية",
            icon = Icons.Default.Home,
            iconTint = Color(0xFF14B8A6),
            checked = settings.showLocalDeviceFiles && settings.showLocalMediaInHomeFeed,
            onCheckedChange = { enabled ->
                onUpdateSettings(
                    if (enabled && !settings.showLocalDeviceFiles) {
                        settings.copy(showLocalDeviceFiles = true, showLocalMediaInHomeFeed = true)
                    } else {
                        settings.copy(showLocalMediaInHomeFeed = enabled)
                    }
                )
            },
            accentColor = Color(0xFF14B8A6),
            customTheme = customTheme,
            switchTag = "toggle_show_local_in_home_switch"
        )

        LuxurySettingsToggleTile(
            title = "عرض ضمن نتائج البحث",
            subtitle = "إظهار ملفات الجهاز تلقائياً عند البحث",
            icon = Icons.Default.Search,
            iconTint = Color(0xFF0EA5E9),
            checked = settings.showLocalDeviceFiles && settings.showLocalMediaInSearch,
            onCheckedChange = { enabled ->
                onUpdateSettings(
                    if (enabled && !settings.showLocalDeviceFiles) {
                        settings.copy(showLocalDeviceFiles = true, showLocalMediaInSearch = true)
                    } else {
                        settings.copy(showLocalMediaInSearch = enabled)
                    }
                )
            },
            accentColor = Color(0xFF0EA5E9),
            customTheme = customTheme,
            switchTag = "toggle_show_local_in_search_switch"
        )

        LuxuryActionRowButton(
            title = "فتح مكتبة ملفات الهاتف",
            subtitle = "استعراض وتشغيل وإدارة الفيديوهات المحلية",
            icon = Icons.Default.FolderOpen,
            accentStart = Color(0xFF14B8A6),
            accentEnd = Color(0xFF0EA5E9),
            customTheme = customTheme,
            badgeValue = "$localVideosCount فيديو",
            buttonTag = "settings_open_local_hub_button",
            onClick = onOpenLocalMediaHub
        )
    }
}

@Composable
internal fun SettingsDownloadsAccordionContent(
    settings: AppSettings,
    downloadsStorageSizeFormatted: String,
    cloudPendingDownloadsCount: Int,
    isSignedIn: Boolean,
    accentHex: Color,
    customTheme: CustomThemePalette,
    onUpdateSettings: (AppSettings) -> Unit,
    onPickDownloadFolder: () -> Unit,
    onOpenSmartCleaner: () -> Unit,
    onRedownloadAllCloudVideos: () -> Unit,
    onClearAllDownloads: () -> Unit
) {
    // 1. Format & Qualities (Most common everyday download choices first)
    SettingsSubGroupCard(
        title = "الصيغة والجودة",
        icon = Icons.Default.HighQuality,
        accentColor = Color(0xFF10B981),
        statusBadge = settings.downloadQuality.titleArabic,
        customTheme = customTheme
    ) {
        Text(
            text = "صيغة التنزيل الافتراضية",
            color = customTheme.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DefaultDownloadFormat.entries.forEach { format ->
                val formatIcon = when (format) {
                    DefaultDownloadFormat.ASK -> Icons.AutoMirrored.Filled.HelpOutline
                    DefaultDownloadFormat.FULL_VIDEO -> Icons.Default.Videocam
                    DefaultDownloadFormat.AUDIO_ONLY -> Icons.Default.MusicNote
                }
                LuxuryChoiceCard(
                    title = format.titleArabic,
                    isSelected = settings.defaultDownloadType == format.key,
                    accentColor = accentHex,
                    customTheme = customTheme,
                    icon = formatIcon,
                    onClick = { onUpdateSettings(settings.copy(defaultDownloadType = format.key)) }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = customTheme.border.copy(alpha = 0.5f), thickness = 0.6.dp)
        Spacer(modifier = Modifier.height(9.dp))

        Text(
            text = "دقة تنزيل الفيديو",
            color = customTheme.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PreferredQuality.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    pair.forEach { dlQuality ->
                        val qIcon = when (dlQuality) {
                            PreferredQuality.AUTO -> Icons.Default.AutoAwesome
                            PreferredQuality.HIGH, PreferredQuality.MEDIUM -> Icons.Default.Hd
                            else -> Icons.Default.Sd
                        }
                        LuxurySelectablePill(
                            label = dlQuality.titleArabic,
                            isSelected = settings.downloadQuality == dlQuality,
                            accentColor = accentHex,
                            customTheme = customTheme,
                            icon = qIcon,
                            onClick = { onUpdateSettings(settings.copy(downloadQuality = dlQuality)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = customTheme.border.copy(alpha = 0.5f), thickness = 0.6.dp)
        Spacer(modifier = Modifier.height(9.dp))

        Text(
            text = "جودة الصوت",
            color = customTheme.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AudioDownloadQuality.entries.forEach { audioDlQuality ->
                LuxuryChoiceCard(
                    title = audioDlQuality.titleArabic,
                    isSelected = settings.audioDownloadQuality == audioDlQuality,
                    accentColor = accentHex,
                    customTheme = customTheme,
                    icon = Icons.Default.GraphicEq,
                    onClick = { onUpdateSettings(settings.copy(audioDownloadQuality = audioDlQuality)) }
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // 2. Storage Path
    SettingsSubGroupCard(
        title = "مسار ومكان الحفظ",
        subtitle = "يُنشأ تلقائياً مجلد للفيديو ومجلد للصوت",
        icon = Icons.Default.CreateNewFolder,
        accentColor = Color(0xFF0EA5E9),
        statusBadge = settings.customDownloadFolderName.takeIf { settings.customDownloadTreeUri.isNotBlank() }
            ?: settings.downloadStorageLocation.titleArabic,
        customTheme = customTheme
    ) {
        LuxuryActionRowButton(
            title = if (settings.customDownloadTreeUri.isNotBlank()) "تغيير مجلد التنزيلات" else "اختيار مجلد التنزيلات",
            subtitle = if (settings.customDownloadTreeUri.isNotBlank()) {
                "المجلد الحالي: ${settings.customDownloadFolderName}"
            } else {
                "مجلد واحد للتطبيق يضم الفيديو والصوت"
            },
            icon = Icons.Default.CreateNewFolder,
            accentStart = Color(0xFF0EA5E9),
            accentEnd = Color(0xFF10B981),
            customTheme = customTheme,
            badgeValue = settings.customDownloadFolderName.takeIf { settings.customDownloadTreeUri.isNotBlank() },
            buttonTag = "settings_pick_download_folder_button",
            onClick = onPickDownloadFolder
        )

        Spacer(modifier = Modifier.height(7.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DownloadStorageLocation.entries.forEach { loc ->
                val locIcon = when (loc) {
                    DownloadStorageLocation.CUSTOM_FOLDER -> Icons.Default.FolderSpecial
                    DownloadStorageLocation.APP_AND_DEVICE -> Icons.Default.PhoneAndroid
                    DownloadStorageLocation.APP_ONLY -> Icons.Default.SdStorage
                }
                LuxuryChoiceCard(
                    title = loc.titleArabic,
                    subtitle = if (loc == DownloadStorageLocation.CUSTOM_FOLDER && settings.customDownloadFolderName.isNotBlank()) {
                        "${settings.customDownloadFolderName} • الفيديو • الصوت"
                    } else {
                        loc.subtitleArabic
                    },
                    isSelected = settings.downloadStorageLocation == loc,
                    accentColor = accentHex,
                    customTheme = customTheme,
                    icon = locIcon,
                    onClick = {
                        if (loc == DownloadStorageLocation.CUSTOM_FOLDER && settings.customDownloadTreeUri.isBlank()) {
                            onPickDownloadFolder()
                        } else {
                            onUpdateSettings(settings.copy(downloadStorageLocation = loc))
                        }
                    }
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // 3. Network, Concurrency & Reliability
    SettingsSubGroupCard(
        title = "الشبكة والسرعة والاستئناف",
        icon = Icons.Default.Sync,
        accentColor = Color(0xFF6366F1),
        statusBadge = if (settings.downloadOverWifiOnly) "Wi-Fi فقط" else "كل الشبكات",
        customTheme = customTheme
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LuxurySettingsToggleTile(
                title = "التنزيل عبر Wi-Fi فقط",
                subtitle = "توفير باقة بيانات الهاتف أثناء التنزيل",
                icon = Icons.Default.Wifi,
                iconTint = Color(0xFF0EA5E9),
                checked = settings.downloadOverWifiOnly,
                onCheckedChange = { onUpdateSettings(settings.copy(downloadOverWifiOnly = it)) },
                accentColor = accentHex,
                customTheme = customTheme
            )
            LuxurySettingsToggleTile(
                title = "إعادة المحاولة التلقائية",
                subtitle = "استكمال التحميل وتجديد الرابط تلقائياً عند الفشل",
                icon = Icons.Default.Sync,
                iconTint = Color(0xFF10B981),
                checked = settings.autoRetryDownload,
                onCheckedChange = { onUpdateSettings(settings.copy(autoRetryDownload = it)) },
                accentColor = accentHex,
                customTheme = customTheme
            )

            HorizontalDivider(color = customTheme.border.copy(alpha = 0.5f), thickness = 0.6.dp)

            Column {
                Text(
                    text = "عدد التنزيلات المتزامنة",
                    color = customTheme.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppSettings.maxConcurrentDownloadChoices.forEach { countVal ->
                        val selected = AppSettings.normalizeMaxConcurrentDownloads(settings.maxConcurrentDownloads) == countVal
                        LuxurySelectablePill(
                            label = "$countVal",
                            isSelected = selected,
                            accentColor = accentHex,
                            customTheme = customTheme,
                            onClick = { onUpdateSettings(settings.copy(maxConcurrentDownloads = countVal)) },
                            testTag = "settings_concurrent_downloads_$countVal",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Column {
                Text(
                    text = "مرات إعادة المحاولة التلقائية",
                    color = customTheme.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                val retryOptions = listOf(
                    1 to ("مرة واحدة" to "settings_retry_count_1"),
                    3 to ("3 مرات" to "settings_retry_count_3"),
                    5 to ("5 مرات" to "settings_retry_count_5"),
                    AppSettings.RETRY_UNLIMITED to ("غير محدود" to "settings_retry_count_unlimited")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    retryOptions.chunked(2).forEach { rowPair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowPair.forEach { (countValue, meta) ->
                                val (label, tag) = meta
                                val selected = settings.downloadAutoRetryCount == countValue && settings.autoRetryDownload
                                LuxurySelectablePill(
                                    label = label,
                                    isSelected = selected,
                                    accentColor = accentHex,
                                    customTheme = customTheme,
                                    onClick = {
                                        onUpdateSettings(
                                            settings.copy(
                                                autoRetryDownload = true,
                                                downloadAutoRetryCount = countValue
                                            )
                                        )
                                    },
                                    testTag = tag,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // 4. Cloud Restore, Smart Cleaner & Clear Downloads
    SettingsSubGroupCard(
        title = "النسخ السحابي والمساحة",
        icon = Icons.Default.CloudDownload,
        accentColor = Color(0xFF059669),
        statusBadge = downloadsStorageSizeFormatted,
        customTheme = customTheme
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LuxuryActionRowButton(
                title = "المنظّف الذكي للمساحة",
                subtitle = "تنظيف الكاش وكشف الملفات المكررة والكبيرة",
                icon = Icons.Default.CleaningServices,
                accentStart = Color(0xFF059669),
                accentEnd = Color(0xFF0EA5E9),
                customTheme = customTheme,
                badgeValue = downloadsStorageSizeFormatted,
                buttonTag = "open_smart_cleaner_from_settings_button",
                onClick = onOpenSmartCleaner
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0EA5E9).copy(alpha = 0.08f),
                border = BorderStroke(0.8.dp, Color(0xFF0EA5E9).copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_cloud_redownload_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0EA5E9).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = Color(0xFF0EA5E9),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "استعادة التنزيلات من الحساب",
                                color = customTheme.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    !isSignedIn -> "سجّل الدخول لمزامنة واستعادة تنزيلاتك"
                                    cloudPendingDownloadsCount > 0 -> "$cloudPendingDownloadsCount فيديو بانتظار إعادة التنزيل"
                                    else -> "جميع تنزيلاتك السحابية متزامنة"
                                },
                                color = customTheme.textSecondary,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                    Button(
                        onClick = onRedownloadAllCloudVideos,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0EA5E9),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_redownload_all_downloads_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (cloudPendingDownloadsCount > 0) {
                                "إعادة تنزيل الكل ($cloudPendingDownloadsCount)"
                            } else {
                                "إعادة تنزيل جميع الفيديوهات"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            LuxuryDangerActionButton(
                text = "حذف جميع التنزيلات",
                icon = Icons.Default.DeleteOutline,
                onClick = onClearAllDownloads,
                testTag = "settings_clear_downloads_button"
            )
        }
    }
}

@Composable
internal fun SettingsSecurityAccordionContent(
    settings: AppSettings,
    hasAppLockPin: Boolean,
    accentHex: Color,
    customTheme: CustomThemePalette,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleAppLockBiometric: (Boolean) -> Unit,
    onRequestPinSetup: () -> Unit
) {
    // 1. App Lock & Biometrics
    SettingsSubGroupCard(
        title = "قفل التطبيق والحماية",
        icon = Icons.Default.Lock,
        accentColor = Color(0xFF059669),
        statusBadge = if (settings.appLockEnabled) "محمي" else "غير مقفل",
        customTheme = customTheme
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LuxurySettingsToggleTile(
                title = "قفل التطبيق بالرمز السري (PIN)",
                subtitle = "طلب رمز من 4 أرقام عند فتح التطبيق",
                icon = Icons.Default.Lock,
                iconTint = Color(0xFF059669),
                checked = settings.appLockEnabled,
                onCheckedChange = { wantEnable ->
                    if (wantEnable && !hasAppLockPin) {
                        onRequestPinSetup()
                    } else {
                        onToggleAppLock(wantEnable)
                    }
                },
                accentColor = accentHex,
                customTheme = customTheme,
                switchTag = "toggle_app_lock_switch"
            )

            if (settings.appLockEnabled) {
                LuxurySettingsToggleTile(
                    title = "الفتح بالبصمة أو الوجه",
                    subtitle = "فتح سريع وآمن بدون إدخال الرمز",
                    icon = Icons.Default.Fingerprint,
                    iconTint = Color(0xFF8B5CF6),
                    checked = settings.appLockBiometricEnabled,
                    onCheckedChange = onToggleAppLockBiometric,
                    accentColor = accentHex,
                    customTheme = customTheme,
                    switchTag = "toggle_app_lock_biometric_switch"
                )

                LuxuryActionRowButton(
                    title = "تغيير الرمز السري (PIN)",
                    subtitle = "تحديث رمز الحماية في أي وقت",
                    icon = Icons.Default.Lock,
                    accentStart = Color(0xFF059669),
                    accentEnd = Color(0xFF8B5CF6),
                    customTheme = customTheme,
                    buttonTag = "settings_change_app_lock_pin_button",
                    onClick = onRequestPinSetup
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // 2. Manual PiP Notice
    SettingsSubGroupCard(
        title = "النافذة العائمة (صورة داخل صورة)",
        icon = Icons.Default.PictureInPictureAlt,
        accentColor = Color(0xFF0EA5E9),
        statusBadge = "يدوي فقط",
        customTheme = customTheme
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0EA5E9).copy(alpha = 0.08f))
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .testTag("pip_manual_only_info_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PictureInPictureAlt,
                contentDescription = "النافذة العائمة اليدوية",
                tint = Color(0xFF0EA5E9),
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = "تتفعّل فقط عند الضغط على زر «صورة داخل صورة» داخل المشغّل، ولا تظهر تلقائياً عند الخروج.",
                color = customTheme.textSecondary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Expanded body for the collapsed Pro Performance & Display accordion.
 */
@Composable
internal fun SettingsPerformanceAccordionContent(
    settings: AppSettings,
    downloadsStorageSizeFormatted: String,
    customTheme: CustomThemePalette,
    onUpdateSettings: (AppSettings) -> Unit,
    onOpenSmartCleaner: () -> Unit
) {
    val context = LocalContext.current
    val deviceRamLabel = remember(context) {
        com.example.data.cache.DevicePerformanceProfile.totalRamLabelArabic(context)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Lite Performance Mode
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = customTheme.surfaceVariant.copy(alpha = 0.34f),
            modifier = Modifier.fillMaxWidth()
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
                        .background(Color(0xFF10B981).copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = "وضع الأداء الخفيف",
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "وضع الأداء الخفيف",
                            color = customTheme.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.13f)
                        ) {
                            Text(
                                text = deviceRamLabel,
                                color = Color(0xFF059669),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                    Text(
                        text = "تقليل استهلاك الذاكرة ومنع التقطيع وتوفير البطارية",
                        color = customTheme.textSecondary,
                        fontSize = 10.5.sp,
                        lineHeight = 14.5.sp
                    )
                }
                Switch(
                    checked = settings.litePerformanceMode,
                    onCheckedChange = { enabled ->
                        com.example.data.cache.DevicePerformanceProfile.setLiteModeEnabled(enabled)
                        onUpdateSettings(settings.copy(litePerformanceMode = enabled))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF10B981)
                    ),
                    modifier = Modifier.testTag("toggle_lite_performance_mode_switch")
                )
            }
        }

        // 2. Video FPS Preference
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = customTheme.surfaceVariant.copy(alpha = 0.34f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "معدل إطارات الفيديو (FPS)",
                        color = customTheme.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = settings.videoFrameRatePreference.labelArabic,
                        color = Color(0xFF0EA5E9),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = settings.videoFrameRatePreference.subtitleArabic,
                    color = customTheme.textSecondary,
                    fontSize = 10.5.sp,
                    lineHeight = 14.5.sp
                )
                val fpsRows = VideoFrameRatePreference.entries.chunked(3)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    fpsRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            rowItems.forEach { pref ->
                                val isSelected = settings.videoFrameRatePreference == pref
                                Surface(
                                    onClick = {
                                        com.example.data.cache.DevicePerformanceProfile.setVideoFrameRatePreference(pref)
                                        onUpdateSettings(settings.copy(videoFrameRatePreference = pref))
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) Color(0xFF0EA5E9) else customTheme.surface,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.dp else 0.7.dp,
                                        color = if (isSelected) Color(0xFF0EA5E9) else customTheme.border.copy(alpha = 0.65f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_video_fps_${pref.key}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = pref.labelArabic,
                                            color = if (isSelected) Color.White else customTheme.textPrimary,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 3. High Display Refresh Rate (90/120/144Hz)
        LuxurySettingsToggleTile(
            title = "أعلى تردد للشاشة (90/120/144Hz)",
            subtitle = "تمرير أكثر نعومة ومزامنة فريمات الفيديو على الشاشات الداعمة",
            icon = Icons.Default.AutoAwesome,
            iconTint = Color(0xFF0EA5E9),
            checked = settings.highRefreshRateUiEnabled,
            onCheckedChange = { enabled ->
                onUpdateSettings(settings.copy(highRefreshRateUiEnabled = enabled))
            },
            accentColor = Color(0xFF0EA5E9),
            customTheme = customTheme,
            switchTag = "toggle_high_refresh_rate_ui_switch"
        )

        // 4. Quick Smart Cleaner Pro Shortcut
        LuxuryActionRowButton(
            title = "المنظّف الذكي للمساحة",
            subtitle = "فحص الكاش والملفات المكررة وتحرير المساحة",
            icon = Icons.Default.CleaningServices,
            accentStart = Color(0xFF059669),
            accentEnd = Color(0xFF0EA5E9),
            customTheme = customTheme,
            badgeValue = downloadsStorageSizeFormatted,
            buttonTag = "settings_pro_smart_cleaner_shortcut",
            onClick = onOpenSmartCleaner
        )
    }
}

/**
 * Compact 1-row launcher card for the Add-ons & Pro Studio screen.
 */
@Composable
internal fun SettingsProAddonsLauncherCard(
    activeAddonsCount: Int,
    installedAddonsCount: Int,
    totalAddonsCount: Int,
    customTheme: CustomThemePalette,
    onOpenAddonsStore: () -> Unit
) {
    SettingsGroupedCard(
        customTheme = customTheme,
        borderColor = Color(0xFF8B5CF6).copy(alpha = 0.4f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenAddonsStore() }
                .defaultMinSize(minHeight = 66.dp)
                .testTag("settings_open_addons_button")
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFFEC4899)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Extension,
                    contentDescription = "متجر الإضافات",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "الإضافات والأدوات الاحترافية",
                        color = customTheme.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = Color(0xFF8B5CF6).copy(alpha = 0.13f)
                    ) {
                        Text(
                            text = "$activeAddonsCount/$totalAddonsCount",
                            color = Color(0xFF8B5CF6),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (installedAddonsCount > 0) {
                        "استوديو المونتاج • المعادل الصوتي • الخزنة • المنظّف"
                    } else {
                        "تثبيت استوديو المونتاج والمعادل الصوتي والخزنة"
                    },
                    color = customTheme.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = customTheme.textSecondary,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
internal fun SettingsDefaultHomeContentDialog(
    settings: AppSettings,
    pendingSelection: DefaultHomeContent,
    customQueryDraft: String,
    accentHex: Color,
    customTheme: CustomThemePalette,
    onSelectionChange: (DefaultHomeContent) -> Unit,
    onCustomQueryChange: (String) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = customTheme.surface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.testTag("default_home_content_dialog"),
        title = {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = accentHex,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "محتوى الصفحة الرئيسية الافتراضي",
                        color = customTheme.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "اختر نوع الفيديوهات التي تظهر عند فتح التطبيق",
                    color = customTheme.textSecondary,
                    fontSize = 11.5.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DefaultHomeContent.entries.forEach { option ->
                    val isSelected = pendingSelection == option
                    Surface(
                        onClick = {
                            onSelectionChange(option)
                            if (option != DefaultHomeContent.CUSTOM) {
                                onUpdateSettings(settings.copy(defaultHomeContent = option))
                                onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(13.dp),
                        color = if (isSelected) accentHex.copy(alpha = 0.13f) else customTheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            width = if (isSelected) 1.3.dp else 0.7.dp,
                            color = if (isSelected) accentHex else customTheme.border.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("default_home_content_option_${option.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = option.titleArabic,
                                        color = if (isSelected) accentHex else customTheme.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (option == DefaultHomeContent.NEW) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = accentHex.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "افتراضي",
                                                color = accentHex,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = option.subtitleArabic,
                                    color = customTheme.textSecondary,
                                    fontSize = 10.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "محدد",
                                    tint = accentHex,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }

                if (pendingSelection == DefaultHomeContent.CUSTOM) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = customQueryDraft,
                        onValueChange = onCustomQueryChange,
                        label = { Text("كلمة أو موضوع المحتوى المخصص", fontSize = 12.sp) },
                        placeholder = { Text("مثال: قرآن كريم، طبخ، تقنية، أخبار...", fontSize = 11.5.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentHex,
                            unfocusedBorderColor = customTheme.border,
                            focusedTextColor = customTheme.textPrimary,
                            unfocusedTextColor = customTheme.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("default_home_content_custom_input")
                    )
                    Button(
                        onClick = {
                            val trimmed = customQueryDraft.trim()
                            onUpdateSettings(
                                settings.copy(
                                    defaultHomeContent = if (trimmed.isNotEmpty()) DefaultHomeContent.CUSTOM else DefaultHomeContent.NEW,
                                    customHomeContentQuery = trimmed
                                )
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentHex, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("default_home_content_custom_save_button")
                    ) {
                        Text("حفظ وتطبيق", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("default_home_content_close_button")
            ) {
                Text("إغلاق", color = accentHex, fontWeight = FontWeight.Bold)
            }
        }
    )
}
