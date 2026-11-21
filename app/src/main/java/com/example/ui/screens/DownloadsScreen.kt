package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.RahmaCatalog
import com.example.data.local.LocalFileEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.RealMediaThumbnail
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.RecentPlayedItem
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.theme.DarkChipBg
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed
import com.example.ui.theme.YouTubeSurface
import com.example.ui.theme.YouTubeTextPrimary
import com.example.ui.theme.YouTubeTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import android.net.Uri
import com.example.data.local.RealMediaThumbnail
import com.example.model.LocalMediaDisplayMode
import com.example.ui.components.LocalMediaHub

private enum class LibrarySubTab {
    LOCAL_MEDIA,
    DOWNLOADS,
    PLAYLISTS,
    HISTORY
}

@Composable
fun DownloadsScreen(
    downloads: List<DownloadedMedia>,
    allSongs: List<Song> = emptyList(),
    localFiles: List<LocalFileEntity> = emptyList(),
    grantedFolderUris: Set<String> = emptySet(),
    selectedTopTab: Int = 0,
    onSelectTopTab: (Int) -> Unit = {},
    playlists: List<PlaylistEntity> = emptyList(),
    playlistItems: List<PlaylistItemEntity> = emptyList(),
    recentPlayed: List<RecentPlayedItem> = emptyList(),
    showLocalFiles: Boolean = true,
    customLinkDomains: List<String> = emptyList(),
    downloadsStorageSizeFormatted: String = "0 MB",
    downloadStorageLocationTitle: String = "داخل التطبيق + مجلدات الهاتف",
    onOpenDownloadSettings: () -> Unit = {},
    onPlayOffline: (Song) -> Unit,
    onPlaySong: (Song) -> Unit = {},
    onPlayLocalFile: (LocalFileEntity) -> Unit = {},
    onDeleteDownload: (DownloadedMedia) -> Unit,
    onDeleteLocalFile: (String) -> Unit = {},
    onGrantFolderUri: (Uri) -> Unit = {},
    onRemoveFolderUri: (String) -> Unit = {},
    onImportPickedFiles: (List<LocalFileEntity>) -> Unit = {},
    onCreatePlaylist: (String, String) -> Unit = { _, _ -> },
    onDeletePlaylist: (String) -> Unit = {},
    onRemoveSongFromPlaylist: (String, String) -> Unit = { _, _ -> },
    onPlayPlaylist: (String) -> Unit = {},
    onDeleteRecentHistoryItem: (String) -> Unit = {},
    onClearRecentHistory: () -> Unit = {},
    onImportLocalFiles: () -> Unit = {},
    onScanDeviceMedia: (Boolean) -> Unit = {},
    onComprehensiveScan: () -> Unit = {},
    localMediaDisplayMode: LocalMediaDisplayMode = LocalMediaDisplayMode.FILES,
    onSetLocalMediaDisplayMode: (LocalMediaDisplayMode) -> Unit = {},
    isDownloadsGridView: Boolean = false,
    onToggleDownloadsGridView: () -> Unit = {},
    onGoToHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    var downloadFilterIndex by remember { mutableIntStateOf(0) } // 0: All, 1: Videos, 2: Audios

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var newPlaylistDesc by remember { mutableStateOf("") }
    var expandedPlaylistId by remember { mutableStateOf<String?>(null) }

    val topTabs = remember(downloads.size, playlists.size, recentPlayed.size, localFiles.size, showLocalFiles) {
        buildList {
            if (showLocalFiles) {
                add(LibrarySubTab.LOCAL_MEDIA to "الوسائط المحلية (${localFiles.size})")
            }
            add(LibrarySubTab.DOWNLOADS to "التنزيلات (${downloads.size})")
            add(LibrarySubTab.PLAYLISTS to "قوائم التشغيل (${playlists.size})")
            add(LibrarySubTab.HISTORY to "سجل المشاهدة (${recentPlayed.size})")
        }
    }
    val safeSelectedTab = selectedTopTab.coerceIn(0, (topTabs.size - 1).coerceAtLeast(0))
    val activeSubTab = topTabs.getOrNull(safeSelectedTab)?.first ?: LibrarySubTab.HISTORY

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(customTheme.background)
            .padding(horizontal = 14.dp)
    ) {
        // Top Header with Settings Button at the top of Library
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = YouTubeGold,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "المكتبة والمحتوى الخاص",
                        color = customTheme.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "✪Mister Ali",
                        color = YouTubeGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                onClick = onOpenDownloadSettings,
                shape = RoundedCornerShape(20.dp),
                color = customTheme.surfaceVariant,
                border = BorderStroke(1.dp, YouTubeGold.copy(alpha = 0.7f)),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("library_settings_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "الإعدادات",
                        tint = YouTubeGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "الإعدادات",
                        color = customTheme.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Top Navigation Tabs: Local Media | Downloads | Playlists | Watch History
        TabRow(
            selectedTabIndex = safeSelectedTab,
            containerColor = customTheme.background,
            contentColor = Color.White,
            indicator = { tabPositions ->
                val safeIndex = safeSelectedTab.coerceAtMost((tabPositions.size - 1).coerceAtLeast(0))
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(tabPositions[safeIndex]),
                    color = YouTubeRed
                )
            },
            divider = {}
        ) {
            topTabs.forEachIndexed { index, (_, title) ->
                Tab(
                    selected = safeSelectedTab == index,
                    onClick = { onSelectTopTab(index) },
                    modifier = Modifier.testTag("library_tab_$index"),
                    text = {
                        Text(
                            text = title,
                            color = if (safeSelectedTab == index) customTheme.textPrimary else customTheme.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (safeSelectedTab == index) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // TAB CONTENT
        when (activeSubTab) {
            // DOWNLOADS
            LibrarySubTab.DOWNLOADS -> {
                // Storage & Download Settings Summary Strip
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                    shape = RoundedCornerShape(10.dp)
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
                                text = "حجم التنزيلات: $downloadsStorageSizeFormatted",
                                color = YouTubeGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "الحفظ: $downloadStorageLocationTitle",
                                color = customTheme.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(YouTubeRed)
                                .clickable { onOpenDownloadSettings() }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("downloads_settings_shortcut")
                        ) {
                            Text(
                                text = "إعدادات التنزيل",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Sub-filter chips + Grid/List View Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val subFilters = listOf("الكل", "فيديوهات (MP4)", "صوتيات (MP3/M4A)")
                        subFilters.forEachIndexed { idx, filterName ->
                            val isSelected = downloadFilterIndex == idx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isSelected) YouTubeRed else DarkChipBg)
                                    .clickable { downloadFilterIndex = idx }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = filterName,
                                    color = if (isSelected) Color.White else customTheme.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        onClick = onToggleDownloadsGridView,
                        shape = RoundedCornerShape(14.dp),
                        color = customTheme.surfaceVariant,
                        border = BorderStroke(0.8.dp, YouTubeGold.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("downloads_view_mode_toggle")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (isDownloadsGridView) {
                                    Icons.AutoMirrored.Filled.ViewList
                                } else {
                                    Icons.Default.GridView
                                },
                                contentDescription = if (isDownloadsGridView) "عرض القائمة" else "عرض الشبكة",
                                tint = YouTubeGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isDownloadsGridView) "القائمة" else "الشبكة",
                                color = customTheme.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                val filteredDownloads = remember(downloads, downloadFilterIndex) {
                    when (downloadFilterIndex) {
                        1 -> downloads.filter { it.downloadType == DownloadType.FULL_VIDEO }
                        2 -> downloads.filter { it.downloadType == DownloadType.AUDIO_ONLY }
                        else -> downloads
                    }
                }

                if (filteredDownloads.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "لا توجد ملفات منزّلة حالياً",
                                color = customTheme.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "يمكنك تنزيل الأغاني والفيديوهات للاستماع بدون إنترنت عبر زر التحميل في المشغل",
                                color = customTheme.textSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onGoToHome,
                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text("تصفح الأغاني للتنزيل", color = Color.White)
                            }
                        }
                    }
                } else if (isDownloadsGridView) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("downloads_grid")
                    ) {
                        gridItems(filteredDownloads, key = { it.id }) { item ->
                            val song = allSongs.find { it.id == item.songId } ?: Song(
                                id = item.songId,
                                title = item.title,
                                arabicTitle = item.title,
                                category = SongCategory.ALL,
                                durationFormatted = item.durationFormatted,
                                viewsCount = "ملف منزّل",
                                sourcePlatform = "أوفلاين",
                                externalUrl = "file://${item.localFilePath}",
                                resolvedStreamUrl = "file://${item.localFilePath}"
                            )
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlayOffline(song) }
                                    .testTag("download_grid_card_${item.id}"),
                                colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(100.dp)
                                            .background(Color.Black),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        RealMediaThumbnail(
                                            uriString = song.externalUrl ?: "file://${item.localFilePath}",
                                            localFilePath = item.localFilePath,
                                            youtubeVideoId = song.youtubeVideoId,
                                            mediaType = if (item.downloadType == DownloadType.FULL_VIDEO) "VIDEO" else "AUDIO",
                                            contentDescription = item.title,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0x33000000)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (item.downloadType == DownloadType.FULL_VIDEO) Icons.Default.Videocam else Icons.Default.MusicNote,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(0xCC000000))
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = item.fileSizeFormatted,
                                                color = YouTubeGold,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = item.title,
                                            color = customTheme.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            lineHeight = 15.sp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = item.downloadType.titleArabic,
                                                color = YouTubeGold,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { onDeleteDownload(item) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "حذف",
                                                    tint = customTheme.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item(span = { GridItemSpan(2) }) { Spacer(modifier = Modifier.height(90.dp)) }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("downloads_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredDownloads, key = { it.id }) { item ->
                            val song = allSongs.find { it.id == item.songId } ?: Song(
                                id = item.songId,
                                title = item.title,
                                arabicTitle = item.title,
                                category = SongCategory.ALL,
                                durationFormatted = item.durationFormatted,
                                viewsCount = "ملف منزّل",
                                sourcePlatform = "أوفلاين",
                                externalUrl = "file://${item.localFilePath}",
                                resolvedStreamUrl = "file://${item.localFilePath}"
                            )
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlayOffline(song) }
                                    .testTag("download_list_card_${item.id}"),
                                colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(70.dp, 48.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        RealMediaThumbnail(
                                            uriString = song.externalUrl ?: "file://${item.localFilePath}",
                                            localFilePath = item.localFilePath,
                                            youtubeVideoId = song.youtubeVideoId,
                                            mediaType = if (item.downloadType == DownloadType.FULL_VIDEO) "VIDEO" else "AUDIO",
                                            contentDescription = item.title,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0x33000000)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (item.downloadType == DownloadType.FULL_VIDEO) Icons.Default.Videocam else Icons.Default.MusicNote,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            color = customTheme.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${item.downloadType.titleArabic} • ${item.fileSizeFormatted}",
                                            color = YouTubeGold,
                                            fontSize = 11.sp
                                        )
                                    }

                                    IconButton(onClick = { onPlayOffline(song) }) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "تشغيل أوفلاين",
                                            tint = Color(0xFF4CAF50),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }

                                    IconButton(onClick = { onDeleteDownload(item) }) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "حذف",
                                            tint = customTheme.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(90.dp)) }
                    }
                }
            }

            // CUSTOM PLAYLISTS (قوائم التشغيل)
            LibrarySubTab.PLAYLISTS -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "قوائم التشغيل المخصصة (${playlists.size})",
                        color = customTheme.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Button(
                        onClick = { showCreatePlaylistDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("قائمة جديدة", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (playlists.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                contentDescription = null,
                                tint = YouTubeGold,
                                modifier = Modifier.size(60.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "لا توجد قوائم تشغيل مخصصة",
                                color = customTheme.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "أنشئ قوائمك الخاصة لترتيب وتنظيم أغانيك وحفلاتك المفضلة لرحمة رياض لتشغيلها بكل سهولة!",
                                color = customTheme.textSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { showCreatePlaylistDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text("+ إنشاء أول قائمة تشغيل", color = Color.White)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(playlists, key = { it.id }) { playlist ->
                            val currentItems = playlistItems.filter { it.playlistId == playlist.id }
                            val isExpanded = expandedPlaylistId == playlist.id

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(playlist.coverColorHex)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(10.dp))

                                            Column {
                                                Text(
                                                    text = playlist.name,
                                                    color = customTheme.textPrimary,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (playlist.description.isNotBlank()) {
                                                    Text(
                                                        text = playlist.description,
                                                        color = customTheme.textSecondary,
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = "${currentItems.size} أغنية",
                                                    color = YouTubeGold,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            // Play All button
                                            IconButton(
                                                onClick = { onPlayPlaylist(playlist.id) },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(YouTubeRed)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = "تشغيل الكل",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(4.dp))

                                            // Toggle Expand button
                                            IconButton(
                                                onClick = {
                                                    expandedPlaylistId = if (isExpanded) null else playlist.id
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                    contentDescription = "تفاصيل القائمة",
                                                    tint = customTheme.textSecondary
                                                )
                                            }

                                            // Delete Playlist button
                                            IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "حذف القائمة",
                                                    tint = customTheme.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Expanded items list inside playlist
                                    AnimatedVisibility(visible = isExpanded) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 10.dp)
                                        ) {
                                            HorizontalDivider(color = Color(0xFF333333), thickness = 0.5.dp)
                                            Spacer(modifier = Modifier.height(8.dp))

                                            if (currentItems.isEmpty()) {
                                                Text(
                                                    text = "هذه القائمة فارغة حالياً. اضغط على 'قائمة' أثناء تشغيل أي أغنية لإضافتها هنا.",
                                                    color = customTheme.textSecondary,
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.padding(vertical = 8.dp)
                                                )
                                            } else {
                                                currentItems.forEach { item ->
                                                    val song = allSongs.find { it.id == item.songId }
                                                    if (song != null) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(vertical = 4.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .clickable { onPlaySong(song) }
                                                            ) {
                                                                Text(
                                                                    text = "▶",
                                                                    color = YouTubeRed,
                                                                    fontSize = 10.sp
                                                                )
                                                                Spacer(modifier = Modifier.width(6.dp))
                                                                Text(
                                                                    text = song.arabicTitle,
                                                                    color = Color.White,
                                                                    fontSize = 13.sp,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )
                                                                Spacer(modifier = Modifier.width(6.dp))
                                                                Text(
                                                                    text = song.durationFormatted,
                                                                    color = customTheme.textSecondary,
                                                                    fontSize = 10.sp
                                                                )
                                                            }

                                                            IconButton(
                                                                onClick = { onRemoveSongFromPlaylist(playlist.id, song.id) },
                                                                modifier = Modifier.size(24.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Close,
                                                                    contentDescription = "إزالة من القائمة",
                                                                    tint = customTheme.textSecondary,
                                                                    modifier = Modifier.size(16.dp)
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
                        item { Spacer(modifier = Modifier.height(90.dp)) }
                    }
                }
            }

            // WATCH / LISTENING HISTORY (سجل المشاهدة الفوري - آخر 20 عملاً)
            LibrarySubTab.HISTORY -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = YouTubeGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "سجل الاستماع (${recentPlayed.size})",
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (recentPlayed.isNotEmpty()) {
                        TextButton(
                            onClick = onClearRecentHistory,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("history_clear_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "مسح السجل",
                                tint = YouTubeRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "مسح الكل",
                                color = YouTubeRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (recentPlayed.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "سجل الاستماع فارغ",
                                color = customTheme.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "سيتم حفظ وعرض آخر 20 عملاً تستمع إليها أو تشاهدها هنا تلقائياً مع وقت التشغيل واسم الناشر لتصل إليها بنقرة واحدة!",
                                color = customTheme.textSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("listening_history_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(recentPlayed, key = { index, item -> "${item.song.id}_$index" }) { index, item ->
                            val song = item.song
                            val resolvedThumb = RahmaCatalog.resolvedThumbnailUrl(song)
                            val publisherName = RahmaCatalog.displayChannelName(song)
                            val isOfficial = RahmaCatalog.isOfficialRahmaChannel(song)
                            val sourceLabel = RahmaCatalog.displayMediaSourceLabel(song, customLinkDomains)
                            val playedTimeText = formatPlayedAtArabic(item.playedAt)

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPlaySong(song) }
                                    .testTag("history_item_card_${song.id}"),
                                colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Rank index badge
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(if (index < 3) YouTubeRed else DarkChipBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    // Real Thumbnail
                                    Box(
                                        modifier = Modifier
                                            .size(84.dp, 54.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black)
                                            .testTag("history_thumb_${song.id}")
                                    ) {
                                        RealMediaThumbnail(
                                            uriString = song.thumbnailUrl ?: song.externalUrl,
                                            localFilePath = song.localFilePath,
                                            contentDescription = song.arabicTitle,
                                            youtubeVideoId = song.youtubeVideoId,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (song.durationFormatted.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(3.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(0xCC000000))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = song.durationFormatted,
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.arabicTitle,
                                            color = customTheme.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            lineHeight = 17.sp
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (isOfficial) {
                                                Icon(
                                                    imageVector = Icons.Default.Verified,
                                                    contentDescription = "حساب رسمي",
                                                    tint = Color(0xFF64B5F6),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                            }
                                            Text(
                                                text = publisherName,
                                                color = if (isOfficial) YouTubeGold else customTheme.textSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "المصدر: $sourceLabel • $playedTimeText",
                                            color = customTheme.textSecondary,
                                            fontSize = 10.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    IconButton(
                                        onClick = { onPlaySong(song) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("history_play_${song.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "تشغيل ${song.arabicTitle}",
                                            tint = YouTubeRed,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { onDeleteRecentHistoryItem(song.id) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("history_delete_${song.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "حذف ${song.arabicTitle} من سجل الاستماع",
                                            tint = customTheme.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(90.dp)) }
                    }
                }
            }

            // LOCAL DEVICE MEDIA ("الوسائط المحلية")
            LibrarySubTab.LOCAL_MEDIA -> {
                LocalMediaHub(
                    localFiles = localFiles,
                    grantedFolderUris = grantedFolderUris,
                    customTheme = customTheme,
                    displayMode = localMediaDisplayMode,
                    onDisplayModeChange = onSetLocalMediaDisplayMode,
                    onGrantFolderUri = onGrantFolderUri,
                    onRemoveFolderUri = onRemoveFolderUri,
                    onImportPickedFiles = onImportPickedFiles,
                    onPlayMediaFile = onPlayLocalFile,
                    onDeleteLocalFile = onDeleteLocalFile,
                    onRefreshScan = onScanDeviceMedia,
                    onComprehensiveScan = onComprehensiveScan
                )
            }
        }

        // Create Playlist Dialog
        if (showCreatePlaylistDialog) {
            AlertDialog(
                onDismissRequest = {
                    showCreatePlaylistDialog = false
                    newPlaylistName = ""
                    newPlaylistDesc = ""
                },
                containerColor = YouTubeSurface,
                title = {
                    Text("إنشاء قائمة تشغيل جديدة", color = Color.White, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            label = { Text("اسم القائمة (مثال: أغاني السفر)", color = YouTubeTextSecondary) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = YouTubeRed,
                                unfocusedBorderColor = Color(0xFF444444),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = newPlaylistDesc,
                            onValueChange = { newPlaylistDesc = it },
                            label = { Text("وصف القائمة (اختياري)", color = YouTubeTextSecondary) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = YouTubeRed,
                                unfocusedBorderColor = Color(0xFF444444),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (newPlaylistName.isNotBlank()) {
                                onCreatePlaylist(newPlaylistName.trim(), newPlaylistDesc.trim())
                                showCreatePlaylistDialog = false
                                newPlaylistName = ""
                                newPlaylistDesc = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed)
                    ) {
                        Text("إنشاء", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showCreatePlaylistDialog = false
                        newPlaylistName = ""
                        newPlaylistDesc = ""
                    }) {
                        Text("إلغاء", color = customTheme.textSecondary)
                    }
                }
            )
        }
    }
}

internal fun formatPlayedAtArabic(playedAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    if (playedAtMillis <= 0L) return "تم التشغيل سابقاً"
    val diff = (nowMillis - playedAtMillis).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    val hours = diff / 3_600_000L
    val days = diff / 86_400_000L
    return when {
        minutes < 1L -> "الآن"
        minutes < 60L -> "منذ $minutes د"
        hours < 24L -> "منذ $hours س"
        days < 7L -> "منذ $days ي"
        else -> SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(playedAtMillis))
    }
}
