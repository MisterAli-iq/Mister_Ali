package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.cache.AppCacheManager
import com.example.model.AppSettings
import com.example.model.AudioDownloadQuality
import com.example.model.DefaultDownloadFormat
import com.example.model.DownloadStorageLocation
import com.example.model.PreferredQuality
import com.example.ui.theme.CustomThemePalette
import com.example.ui.theme.YouTubeRed
import com.example.ui.viewmodel.AuthUserUi

enum class LibraryMediaFilter(val titleArabic: String) {
    VIDEO_ONLY("الفيديو فقط"),
    AUDIO_ONLY("الصوت فقط"),
    ALL("الكل")
}

@Composable
fun LibraryAccountDialog(
    authUser: AuthUserUi?,
    recentCount: Int,
    customTheme: CustomThemePalette,
    accentColor: Color,
    onOpenSettings: () -> Unit,
    onOpenWatchHistory: () -> Unit,
    onOpenMyChannel: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = customTheme.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.9.dp, customTheme.border),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .testTag("library_account_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(48.dp)
                            .testTag("library_account_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = customTheme.textSecondary
                        )
                    }
                }

                // Account Picture
                val avatarUrl = authUser?.youtubeChannelAvatarUrl ?: authUser?.photoUrl
                val accountName = when {
                    authUser == null -> "حساب الضيف"
                    authUser.youtubeChannelTitle.isNotBlank() -> authUser.youtubeChannelTitle
                    authUser.displayName.isNotBlank() -> authUser.displayName
                    authUser.email.isNotBlank() -> authUser.email
                    else -> "حساب Google"
                }

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .border(2.dp, accentColor, CircleShape)
                        .background(customTheme.surfaceVariant)
                        .testTag("library_account_dialog_avatar"),
                    contentAlignment = Alignment.Center
                ) {
                    if (authUser != null && !avatarUrl.isNullOrBlank()) {
                        val sized = AppCacheManager.rememberSizedImageModel(
                            rawUrl = avatarUrl,
                            widthDp = 72,
                            heightDp = 72,
                            compactCard = true
                        )
                        AsyncImage(
                            model = sized ?: avatarUrl,
                            contentDescription = accountName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                        )
                    } else if (authUser != null) {
                        PublisherAvatar(
                            avatarUrl = null,
                            channelName = accountName,
                            size = 72.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = accountName,
                            tint = accentColor,
                            modifier = Modifier.size(52.dp)
                        )
                    }
                }

                // Account Name
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = accountName,
                        color = customTheme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("library_account_dialog_name")
                    )
                    val subtitle = when {
                        authUser == null -> "سجّل دخولك من الإعدادات لمزامنة قناتك وسجلك"
                        authUser.youtubeChannelHandle.isNotBlank() -> authUser.youtubeChannelHandle
                        authUser.email.isNotBlank() -> authUser.email
                        else -> ""
                    }
                    if (subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            color = customTheme.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (authUser != null && authUser.youtubeChannelId.isNotBlank()) {
                    Surface(
                        onClick = {
                            onDismiss()
                            onOpenMyChannel(
                                authUser.youtubeChannelId,
                                authUser.youtubeChannelTitle.ifBlank { "قناتي" }
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = YouTubeRed.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, YouTubeRed.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("library_my_channel_chip")
                    ) {
                        Text(
                            text = "فتح قناتي على يوتيوب",
                            color = customTheme.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.7.dp)

                // Settings Button (Sole Settings Entry Point in the app)
                Surface(
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("library_account_settings_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "الإعدادات",
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "الإعدادات",
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Watch History Button (Directly below Settings)
                Surface(
                    onClick = {
                        onDismiss()
                        onOpenWatchHistory()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = customTheme.surfaceVariant,
                    border = BorderStroke(0.8.dp, customTheme.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("library_account_history_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "سجل المشاهدة",
                                tint = accentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "سجل المشاهدة",
                                color = customTheme.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "$recentCount",
                            color = accentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LibrarySortDialog(
    customTheme: CustomThemePalette,
    accentColor: Color,
    isGridView: Boolean,
    sortNewestFirst: Boolean,
    mediaFilter: LibraryMediaFilter,
    onSelectGridView: (Boolean) -> Unit,
    onSelectNewestFirst: (Boolean) -> Unit,
    onSelectMediaFilter: (LibraryMediaFilter) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = customTheme.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.9.dp, customTheme.border),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("library_sort_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "فرز وعرض المكتبة",
                            color = customTheme.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("library_sort_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = customTheme.textSecondary
                        )
                    }
                }

                // 1. نوع العرض: عرض القائمة / عرض الشبكة
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "طريقة العرض",
                        color = customTheme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LibraryOptionTile(
                            title = "عرض الشبكة",
                            icon = Icons.Default.GridView,
                            selected = isGridView,
                            accentColor = accentColor,
                            customTheme = customTheme,
                            onClick = { onSelectGridView(true) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_sort_layout_grid")
                        )
                        LibraryOptionTile(
                            title = "عرض القائمة",
                            icon = Icons.AutoMirrored.Filled.ViewList,
                            selected = !isGridView,
                            accentColor = accentColor,
                            customTheme = customTheme,
                            onClick = { onSelectGridView(false) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_sort_layout_list")
                        )
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

                // 2. الترتيب: الأحدث / الأقدم
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "الترتيب حسب الوقت",
                        color = customTheme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LibraryOptionTile(
                            title = "الأحدث أولاً",
                            icon = Icons.Default.Schedule,
                            selected = sortNewestFirst,
                            accentColor = accentColor,
                            customTheme = customTheme,
                            onClick = { onSelectNewestFirst(true) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_sort_order_newest")
                        )
                        LibraryOptionTile(
                            title = "الأقدم أولاً",
                            icon = Icons.Default.Schedule,
                            selected = !sortNewestFirst,
                            accentColor = accentColor,
                            customTheme = customTheme,
                            onClick = { onSelectNewestFirst(false) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_sort_order_oldest")
                        )
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

                // 3. إظهار: الفيديو فقط (الافتراضي) / الصوت فقط / الكل
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "إظهار الوسائط",
                        color = customTheme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LibraryOptionTile(
                            title = "الفيديو فقط",
                            icon = Icons.Default.VideoLibrary,
                            selected = mediaFilter == LibraryMediaFilter.VIDEO_ONLY,
                            accentColor = accentColor,
                            customTheme = customTheme,
                            onClick = { onSelectMediaFilter(LibraryMediaFilter.VIDEO_ONLY) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_sort_filter_video")
                        )
                        LibraryOptionTile(
                            title = "الصوت فقط",
                            icon = Icons.Default.AudioFile,
                            selected = mediaFilter == LibraryMediaFilter.AUDIO_ONLY,
                            accentColor = accentColor,
                            customTheme = customTheme,
                            onClick = { onSelectMediaFilter(LibraryMediaFilter.AUDIO_ONLY) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_sort_filter_audio")
                        )
                    }
                    LibraryOptionTile(
                        title = "الكل (فيديو وصوت)",
                        icon = Icons.Default.PermMedia,
                        selected = mediaFilter == LibraryMediaFilter.ALL,
                        accentColor = accentColor,
                        customTheme = customTheme,
                        onClick = { onSelectMediaFilter(LibraryMediaFilter.ALL) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_sort_filter_all")
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("library_sort_done_button")
                ) {
                    Text("تم", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryDownloadSettingsDialog(
    settings: AppSettings,
    downloadsStorageSizeFormatted: String,
    customTheme: CustomThemePalette,
    accentColor: Color,
    onUpdateSettings: (AppSettings) -> Unit,
    onPickDownloadFolder: (Uri) -> Unit = {},
    onClearAllDownloads: () -> Unit,
    cloudPendingDownloadsCount: Int = 0,
    isSignedIn: Boolean = false,
    onRedownloadAllCloudVideos: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val pickFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onPickDownloadFolder(uri)
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = customTheme.surface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.9.dp, customTheme.border),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("library_download_settings_dialog")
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
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "إعدادات التنزيل",
                                color = customTheme.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "المساحة المستخدمة: $downloadsStorageSizeFormatted",
                                color = accentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("download_settings_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = customTheme.textSecondary
                        )
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

                // Cloud Downloads: Re-download all videos (shown at the top of Download Settings only)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor.copy(alpha = 0.12f),
                    border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("download_settings_cloud_redownload_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "إعادة تنزيل الفيديوهات من الحساب",
                                    color = customTheme.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when {
                                        !isSignedIn -> "سجّل الدخول بحسابك لمزامنة تنزيلاتك وإعادة تنزيلها بسهولة"
                                        cloudPendingDownloadsCount > 0 -> "يوجد $cloudPendingDownloadsCount فيديو محفوظ في السحابة بانتظار التنزيل"
                                        else -> "جميع فيديوهاتك السحابية متزامنة ويمكن إعادة تنزيل أي فيديو غير موجود"
                                    },
                                    color = customTheme.textSecondary,
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                        Button(
                            onClick = {
                                onRedownloadAllCloudVideos()
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("download_settings_redownload_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (cloudPendingDownloadsCount > 0) {
                                    "إعادة تنزيل جميع الفيديوهات ($cloudPendingDownloadsCount)"
                                } else {
                                    "إعادة تنزيل جميع الفيديوهات"
                                },
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Default download format
                Text(
                    text = "صيغة التحميل الافتراضية",
                    color = customTheme.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LibraryOptionTile(
                        title = "فيديو (MP4)",
                        icon = Icons.Default.VideoLibrary,
                        selected = settings.defaultDownloadType == DefaultDownloadFormat.FULL_VIDEO.key,
                        accentColor = accentColor,
                        customTheme = customTheme,
                        onClick = { onUpdateSettings(settings.copy(defaultDownloadType = DefaultDownloadFormat.FULL_VIDEO.key)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("download_settings_format_video")
                    )
                    LibraryOptionTile(
                        title = "صوت (M4A)",
                        icon = Icons.Default.AudioFile,
                        selected = settings.defaultDownloadType == DefaultDownloadFormat.AUDIO_ONLY.key,
                        accentColor = accentColor,
                        customTheme = customTheme,
                        onClick = { onUpdateSettings(settings.copy(defaultDownloadType = DefaultDownloadFormat.AUDIO_ONLY.key)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("download_settings_format_audio")
                    )
                }
                LibraryOptionTile(
                    title = DefaultDownloadFormat.ASK.titleArabic,
                    icon = Icons.Default.Tune,
                    selected = settings.defaultDownloadType == DefaultDownloadFormat.ASK.key,
                    accentColor = accentColor,
                    customTheme = customTheme,
                    onClick = { onUpdateSettings(settings.copy(defaultDownloadType = DefaultDownloadFormat.ASK.key)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("download_settings_format_ask")
                )

                // Video Download Quality
                Text(
                    text = "جودة تنزيل الفيديو الافتراضية",
                    color = customTheme.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PreferredQuality.entries.forEach { q ->
                        val selected = settings.downloadQuality == q
                        Surface(
                            onClick = { onUpdateSettings(settings.copy(downloadQuality = q)) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accentColor else customTheme.surfaceVariant,
                            border = BorderStroke(0.8.dp, if (selected) accentColor else customTheme.border),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("download_settings_quality_${q.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = q.titleArabic,
                                    color = if (selected) Color.White else customTheme.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Audio Download Quality
                Text(
                    text = "جودة تنزيل الصوت الافتراضية",
                    color = customTheme.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AudioDownloadQuality.entries.forEach { aq ->
                        val selected = settings.audioDownloadQuality == aq
                        Surface(
                            onClick = { onUpdateSettings(settings.copy(audioDownloadQuality = aq)) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accentColor else customTheme.surfaceVariant,
                            border = BorderStroke(0.8.dp, if (selected) accentColor else customTheme.border),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("download_settings_audio_quality_${aq.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = aq.titleArabic,
                                    color = if (selected) Color.White else customTheme.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Storage Location
                Text(
                    text = "مكان حفظ التنزيلات",
                    color = customTheme.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (settings.downloadStorageLocation == DownloadStorageLocation.CUSTOM_FOLDER) {
                            accentColor.copy(alpha = 0.14f)
                        } else {
                            customTheme.surfaceVariant
                        },
                        border = BorderStroke(
                            0.9.dp,
                            if (settings.downloadStorageLocation == DownloadStorageLocation.CUSTOM_FOLDER) accentColor else customTheme.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_settings_custom_folder_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "حفظ كل التنزيلات في مكان واحد",
                                            color = customTheme.textPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (settings.customDownloadFolderName.isNotBlank()) {
                                                "المكان المختار: ${settings.customDownloadFolderName} (الفيديو • الصوت)"
                                            } else {
                                                "عند الاختيار يُضاف مجلد باسم التطبيق وبداخله مجلد للفيديو ومجلد للصوت"
                                            },
                                            color = customTheme.textSecondary,
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { pickFolderLauncher.launch(null) },
                                border = BorderStroke(0.9.dp, accentColor),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("download_settings_pick_folder_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CreateNewFolder,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (settings.customDownloadTreeUri.isNotBlank()) {
                                        "تغيير مكان التنزيلات"
                                    } else {
                                        "اختيار مكان التنزيلات"
                                    },
                                    color = accentColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    DownloadStorageLocation.entries.forEach { loc ->
                        LibraryOptionTile(
                            title = loc.titleArabic,
                            icon = if (loc == DownloadStorageLocation.CUSTOM_FOLDER) Icons.Default.Folder else Icons.Default.Download,
                            selected = settings.downloadStorageLocation == loc,
                            accentColor = accentColor,
                            customTheme = customTheme,
                            onClick = {
                                if (loc == DownloadStorageLocation.CUSTOM_FOLDER && settings.customDownloadTreeUri.isBlank()) {
                                    pickFolderLauncher.launch(null)
                                } else {
                                    onUpdateSettings(settings.copy(downloadStorageLocation = loc))
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("download_settings_location_${loc.name.lowercase()}")
                        )
                    }
                }

                // Wi-Fi Only Switch
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = customTheme.surfaceVariant,
                    border = BorderStroke(0.6.dp, customTheme.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdateSettings(settings.copy(downloadOverWifiOnly = !settings.downloadOverWifiOnly)) }
                        .testTag("download_settings_wifi_only")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "التنزيل عبر Wi-Fi فقط",
                                color = customTheme.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "عدم استهلاك بيانات الهاتف أثناء التنزيل",
                                color = customTheme.textSecondary,
                                fontSize = 10.5.sp
                            )
                        }
                        Switch(
                            checked = settings.downloadOverWifiOnly,
                            onCheckedChange = { onUpdateSettings(settings.copy(downloadOverWifiOnly = it)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentColor
                            )
                        )
                    }
                }

                // Auto Retry Toggle & Retry Count Grid
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = customTheme.surfaceVariant,
                    border = BorderStroke(0.6.dp, customTheme.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdateSettings(settings.copy(autoRetryDownload = !settings.autoRetryDownload)) }
                        .testTag("download_settings_auto_retry_toggle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "إعادة المحاولة التلقائية عند الفشل",
                                color = customTheme.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "إعادة تنزيل المقاطع المتعثرة وتجديد الرابط تلقائياً",
                                color = customTheme.textSecondary,
                                fontSize = 10.5.sp
                            )
                        }
                        Switch(
                            checked = settings.autoRetryDownload,
                            onCheckedChange = { onUpdateSettings(settings.copy(autoRetryDownload = it)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentColor
                            )
                        )
                    }
                }

                Text(
                    text = "عدد التنزيلات المتزامنة معاً",
                    color = customTheme.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppSettings.maxConcurrentDownloadChoices.forEach { countVal ->
                        val selected = AppSettings.normalizeMaxConcurrentDownloads(settings.maxConcurrentDownloads) == countVal
                        Surface(
                            onClick = {
                                onUpdateSettings(settings.copy(maxConcurrentDownloads = countVal))
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accentColor else customTheme.surfaceVariant,
                            border = BorderStroke(0.8.dp, if (selected) accentColor else customTheme.border),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("download_settings_concurrent_$countVal")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = "$countVal",
                                    color = if (selected) Color.White else customTheme.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "عدد مرات إعادة المحاولة التلقائية",
                    color = customTheme.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                val retryOptions = listOf(
                    1 to ("مرة واحدة" to "download_settings_retry_1"),
                    3 to ("3 مرات" to "download_settings_retry_3"),
                    5 to ("5 مرات" to "download_settings_retry_5"),
                    AppSettings.RETRY_UNLIMITED to ("غير محدود" to "download_settings_retry_unlimited")
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    retryOptions.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { (countValue, meta) ->
                                val (label, tag) = meta
                                val selected = settings.autoRetryDownload && settings.downloadAutoRetryCount == countValue
                                Surface(
                                    onClick = {
                                        onUpdateSettings(
                                            settings.copy(
                                                autoRetryDownload = true,
                                                downloadAutoRetryCount = countValue
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) accentColor else customTheme.surfaceVariant,
                                    border = BorderStroke(0.8.dp, if (selected) accentColor else customTheme.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 44.dp)
                                        .testTag(tag)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) Color.White else customTheme.textPrimary,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        onClearAllDownloads()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = YouTubeRed),
                    contentPadding = PaddingValues(vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("download_settings_clear_all")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حذف كل التنزيلات", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("download_settings_done_button")
                ) {
                    Text("تم", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun LibraryOptionTile(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    customTheme: CustomThemePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) accentColor.copy(alpha = 0.14f) else customTheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.7.dp,
            color = if (selected) accentColor else customTheme.border
        ),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accentColor else customTheme.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    color = if (selected) accentColor else customTheme.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
