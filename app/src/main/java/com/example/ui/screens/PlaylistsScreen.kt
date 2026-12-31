package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.RahmaCatalog
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.RealMediaThumbnail
import com.example.model.ChannelVideoLayoutMode
import com.example.model.ChannelVideoSortMode
import com.example.model.Song
import com.example.ui.components.AutoLoadMoreMisterFooter
import com.example.ui.components.AutoLoadMoreOnScrollEffect
import com.example.ui.components.CollapsibleTopChrome
import com.example.ui.components.ProgressiveRevealBox
import com.example.ui.components.VideoDurationAndAgeBadge
import com.example.ui.components.rememberProgressiveVisibleCount
import com.example.ui.components.rememberResolvedVideoDuration
import com.example.ui.components.rememberSmoothFlingBehavior
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.delay

@Composable
fun PlaylistsPopupDialog(
    playlists: List<PlaylistEntity>,
    playlistItems: List<PlaylistItemEntity>,
    allSongs: List<Song>,
    basimMode: Boolean = false,
    onCreatePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRemoveSongFromPlaylist: (String, String) -> Unit,
    onPlayPlaylist: (String) -> Unit,
    onPlaySong: (Song) -> Unit,
    onPlaySongInPlaylist: ((Song, List<Song>) -> Unit)? = null,
    onDownloadPlaylist: (String, List<Song>) -> Unit = { _, _ -> },
    onLoadMore: () -> Unit = {},
    onRefresh: () -> Unit = onLoadMore,
    initialSortMode: ChannelVideoSortMode = ChannelVideoSortMode.NEWEST,
    onSortModeChange: (ChannelVideoSortMode) -> Unit = {},
    initialLayoutMode: ChannelVideoLayoutMode = ChannelVideoLayoutMode.LIST,
    onLayoutModeChange: (ChannelVideoLayoutMode) -> Unit = {},
    onDismiss: () -> Unit
) {
    val customTheme = LocalCustomTheme.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = customTheme.background,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.9.dp, customTheme.border),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 12.dp, vertical = 18.dp)
                .testTag("playlists_dialog")
        ) {
            PlaylistsContent(
                playlists = playlists,
                playlistItems = playlistItems,
                allSongs = allSongs,
                basimMode = basimMode,
                isModal = true,
                onCreatePlaylist = onCreatePlaylist,
                onDeletePlaylist = onDeletePlaylist,
                onRemoveSongFromPlaylist = onRemoveSongFromPlaylist,
                onPlayPlaylist = { playlistId ->
                    onDismiss()
                    onPlayPlaylist(playlistId)
                },
                onPlaySong = { song ->
                    onDismiss()
                    onPlaySong(song)
                },
                onPlaySongInPlaylist = onPlaySongInPlaylist?.let { callback ->
                    { song, playlistSongs ->
                        onDismiss()
                        callback(song, playlistSongs)
                    }
                },
                onDownloadPlaylist = onDownloadPlaylist,
                onLoadMore = onLoadMore,
                onRefresh = onRefresh,
                initialSortMode = initialSortMode,
                onSortModeChange = onSortModeChange,
                initialLayoutMode = initialLayoutMode,
                onLayoutModeChange = onLayoutModeChange,
                onBack = onDismiss,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistEntity>,
    playlistItems: List<PlaylistItemEntity>,
    allSongs: List<Song>,
    basimMode: Boolean = false,
    onCreatePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRemoveSongFromPlaylist: (String, String) -> Unit,
    onPlayPlaylist: (String) -> Unit,
    onPlaySong: (Song) -> Unit,
    onPlaySongInPlaylist: ((Song, List<Song>) -> Unit)? = null,
    onDownloadPlaylist: (String, List<Song>) -> Unit = { _, _ -> },
    onLoadMore: () -> Unit = {},
    onRefresh: () -> Unit = onLoadMore,
    onBack: () -> Unit,
    isTopChromeVisible: Boolean = true,
    topHeaderCollapsePx: () -> Float = { 0f },
    onTopHeaderHeightMeasured: (Float) -> Unit = {},
    initialSortMode: ChannelVideoSortMode = ChannelVideoSortMode.NEWEST,
    onSortModeChange: (ChannelVideoSortMode) -> Unit = {},
    initialLayoutMode: ChannelVideoLayoutMode = ChannelVideoLayoutMode.LIST,
    onLayoutModeChange: (ChannelVideoLayoutMode) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    PlaylistsContent(
        playlists = playlists,
        playlistItems = playlistItems,
        allSongs = allSongs,
        basimMode = basimMode,
        isModal = false,
        onCreatePlaylist = onCreatePlaylist,
        onDeletePlaylist = onDeletePlaylist,
        onRemoveSongFromPlaylist = onRemoveSongFromPlaylist,
        onPlayPlaylist = onPlayPlaylist,
        onPlaySong = onPlaySong,
        onPlaySongInPlaylist = onPlaySongInPlaylist,
        onDownloadPlaylist = onDownloadPlaylist,
        onLoadMore = onLoadMore,
        onRefresh = onRefresh,
        onBack = onBack,
        isTopChromeVisible = isTopChromeVisible,
        topHeaderCollapsePx = topHeaderCollapsePx,
        onTopHeaderHeightMeasured = onTopHeaderHeightMeasured,
        initialSortMode = initialSortMode,
        onSortModeChange = onSortModeChange,
        initialLayoutMode = initialLayoutMode,
        onLayoutModeChange = onLayoutModeChange,
        modifier = modifier.testTag("playlists_screen")
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistsContent(
    playlists: List<PlaylistEntity>,
    playlistItems: List<PlaylistItemEntity>,
    allSongs: List<Song>,
    basimMode: Boolean = false,
    isModal: Boolean = false,
    onCreatePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRemoveSongFromPlaylist: (String, String) -> Unit,
    onPlayPlaylist: (String) -> Unit,
    onPlaySong: (Song) -> Unit,
    onPlaySongInPlaylist: ((Song, List<Song>) -> Unit)? = null,
    onDownloadPlaylist: (String, List<Song>) -> Unit = { _, _ -> },
    onLoadMore: () -> Unit = {},
    onRefresh: () -> Unit = onLoadMore,
    onBack: () -> Unit,
    isTopChromeVisible: Boolean = true,
    topHeaderCollapsePx: () -> Float = { 0f },
    onTopHeaderHeightMeasured: (Float) -> Unit = {},
    initialSortMode: ChannelVideoSortMode = ChannelVideoSortMode.NEWEST,
    onSortModeChange: (ChannelVideoSortMode) -> Unit = {},
    initialLayoutMode: ChannelVideoLayoutMode = ChannelVideoLayoutMode.LIST,
    onLayoutModeChange: (ChannelVideoLayoutMode) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var newPlaylistDesc by remember { mutableStateOf("") }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var playlistSortMode by remember(initialSortMode) { mutableStateOf(initialSortMode) }
    var playlistLayoutMode by remember(initialLayoutMode) { mutableStateOf(initialLayoutMode) }
    var visiblePlaylistsCount by remember { mutableIntStateOf(25) }
    val pullRefreshState = rememberPullToRefreshState()
    var isPullRefreshing by remember { mutableStateOf(false) }

    val openedPlaylist = remember(playlists, selectedPlaylistId) {
        selectedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
    }

    // If the currently opened playlist gets deleted externally, return to the playlists overview
    LaunchedEffect(selectedPlaylistId, openedPlaylist) {
        if (selectedPlaylistId != null && openedPlaylist == null) {
            selectedPlaylistId = null
        }
    }

    // Back press closes standalone playlist detail first before leaving the playlists screen
    BackHandler(enabled = openedPlaylist != null) {
        selectedPlaylistId = null
    }

    LaunchedEffect(isPullRefreshing) {
        if (isPullRefreshing) {
            delay(500)
            isPullRefreshing = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    if (openedPlaylist != null) {
        val openedItems = remember(playlistItems, openedPlaylist.id) {
            playlistItems.filter { it.playlistId == openedPlaylist.id }
        }
        val resolvedSongs = remember(openedItems, allSongs) {
            openedItems.mapNotNull { item ->
                allSongs.find {
                    it.id == item.songId ||
                        (it.youtubeVideoId.isNotBlank() && (
                            "ch_${it.youtubeVideoId}" == item.songId ||
                                "yt_${it.youtubeVideoId}" == item.songId ||
                                it.youtubeVideoId == item.songId
                        ))
                }
            }
        }
        PlaylistDetailStandaloneView(
            playlist = openedPlaylist,
            songs = resolvedSongs,
            basimMode = basimMode,
            isModal = isModal,
            accentColor = accentColor,
            sortMode = playlistSortMode,
            layoutMode = playlistLayoutMode,
            onSortModeChange = { mode ->
                playlistSortMode = mode
                onSortModeChange(mode)
            },
            onLayoutModeChange = { layout ->
                playlistLayoutMode = layout
                onLayoutModeChange(layout)
            },
            onPlayPlaylist = { onPlayPlaylist(openedPlaylist.id) },
            onDownloadPlaylist = { onDownloadPlaylist(openedPlaylist.name, resolvedSongs) },
            onPlaySong = onPlaySong,
            onPlaySongInPlaylist = onPlaySongInPlaylist,
            onRemoveSong = { songId -> onRemoveSongFromPlaylist(openedPlaylist.id, songId) },
            onDeletePlaylist = {
                selectedPlaylistId = null
                onDeletePlaylist(openedPlaylist.id)
            },
            onLoadMore = onLoadMore,
            onRefresh = onRefresh,
            onBack = { selectedPlaylistId = null },
            modifier = Modifier.fillMaxSize()
        )
    } else {
    PullToRefreshBox(
        isRefreshing = isPullRefreshing,
        onRefresh = {
            isPullRefreshing = true
            onRefresh()
        },
        state = pullRefreshState,
        modifier = Modifier
            .fillMaxSize()
            .background(customTheme.background)
            .testTag("playlists_pull_refresh")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(customTheme.background)
                .padding(horizontal = 14.dp)
        ) {
            CollapsibleTopChrome(
                collapsePx = if (isModal) ({ 0f }) else topHeaderCollapsePx,
                onMeasuredHeightPx = if (isModal) ({}) else onTopHeaderHeightMeasured,
                forceHidden = !isModal && !isTopChromeVisible
            ) {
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
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag(if (isModal) "playlists_dialog_close_button" else "playlists_back_button")
                        ) {
                            Icon(
                                imageVector = if (isModal) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isModal) "إغلاق" else "رجوع",
                                tint = customTheme.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "قوائم التشغيل (${playlists.size})",
                            color = customTheme.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = { showCreatePlaylistDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("playlists_create_button")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("قائمة جديدة", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (playlists.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(64.dp)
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
                            text = if (basimMode) {
                                "أنشئ قوائمك الخاصة لترتيب وتنظيم قصائدك ومقاطعك المفضلة."
                            } else {
                                "أنشئ قوائمك الخاصة لترتيب وتنظيم مقاطعك المفضلة لتشغيلها بسهولة."
                            },
                            color = customTheme.textSecondary,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = { showCreatePlaylistDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("+ إنشاء أول قائمة تشغيل", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                val visiblePlaylists = remember(playlists, visiblePlaylistsCount) {
                    playlists.take(visiblePlaylistsCount)
                }
                val revealedPlaylistsCount = rememberProgressiveVisibleCount(
                    totalCount = visiblePlaylists.size,
                    resetKey = playlists.firstOrNull()?.id
                )
                val progressivePlaylists = remember(visiblePlaylists, revealedPlaylistsCount) {
                    visiblePlaylists.take(revealedPlaylistsCount)
                }
                val playlistsListState = rememberLazyListState()
                val triggerLoadMorePlaylists = {
                    visiblePlaylistsCount += 25
                    onLoadMore()
                }
                AutoLoadMoreOnScrollEffect(
                    listState = playlistsListState,
                    itemCount = progressivePlaylists.size,
                    hasMore = true,
                    onLoadMore = triggerLoadMorePlaylists
                )

                LazyColumn(
                    state = playlistsListState,
                    flingBehavior = rememberSmoothFlingBehavior(),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("playlists_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = progressivePlaylists,
                        key = { it.id },
                        contentType = { "playlist_card" }
                    ) { playlist ->
                        val currentItems = remember(playlistItems, playlist.id) {
                            playlistItems.filter { it.playlistId == playlist.id }
                        }
                        val playlistSongsForBatch = remember(currentItems, allSongs) {
                            currentItems.mapNotNull { item ->
                                allSongs.find {
                                    it.id == item.songId ||
                                        (it.youtubeVideoId.isNotBlank() && (
                                            "ch_${it.youtubeVideoId}" == item.songId ||
                                                "yt_${it.youtubeVideoId}" == item.songId ||
                                                it.youtubeVideoId == item.songId
                                        ))
                                }
                            }
                        }
                        val coverSong = playlistSongsForBatch.firstOrNull()

                        ProgressiveRevealBox {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("playlist_card_${playlist.id}"),
                                colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(0.6.dp, customTheme.border)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedPlaylistId = playlist.id }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 84.dp, height = 56.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color(playlist.coverColorHex)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (coverSong != null) {
                                                    RealMediaThumbnail(
                                                        uriString = RahmaCatalog.resolvedThumbnailUrl(coverSong) ?: coverSong.externalUrl,
                                                        localFilePath = coverSong.localFilePath,
                                                        thumbnailLocalPath = coverSong.thumbnailLocalPath.takeIf { it.isNotBlank() },
                                                        youtubeVideoId = coverSong.youtubeVideoId,
                                                        mediaType = coverSong.mediaType,
                                                        contentDescription = playlist.name,
                                                        targetWidthDp = 140,
                                                        targetHeightDp = 96,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(
                                                                Brush.verticalGradient(
                                                                    colors = listOf(
                                                                        Color.Transparent,
                                                                        Color.Black.copy(alpha = 0.65f)
                                                                    )
                                                                )
                                                            )
                                                    )
                                                    Row(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomEnd)
                                                            .padding(horizontal = 5.dp, vertical = 3.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(2.dp))
                                                        Text(
                                                            text = "${currentItems.size}",
                                                            color = Color.White,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(26.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = playlist.name,
                                                    color = customTheme.textPrimary,
                                                    fontSize = 15.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (playlist.description.isNotBlank()) {
                                                    Text(
                                                        text = playlist.description,
                                                        color = customTheme.textSecondary,
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = if (basimMode) "${currentItems.size} قصيدة • عرض الكل" else "${currentItems.size} فيديو • عرض الكل",
                                                    color = accentColor,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "فتح القائمة",
                                            tint = customTheme.textSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    HorizontalDivider(
                                        color = customTheme.border.copy(alpha = 0.45f),
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            IconButton(
                                                onClick = { onPlayPlaylist(playlist.id) },
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(accentColor)
                                                    .testTag("play_playlist_${playlist.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = "تشغيل القائمة",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }

                                            if (playlistSongsForBatch.isNotEmpty()) {
                                                IconButton(
                                                    onClick = {
                                                        onDownloadPlaylist(playlist.name, playlistSongsForBatch)
                                                    },
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .testTag("playlist_download_all_${playlist.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Download,
                                                        contentDescription = "تنزيل القائمة بالكامل",
                                                        tint = accentColor,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }

                                        IconButton(
                                            onClick = { onDeletePlaylist(playlist.id) },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "حذف القائمة",
                                                tint = customTheme.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item(key = "playlists_load_more_footer") {
                        AutoLoadMoreMisterFooter(
                            testTag = "playlists_load_more_button",
                            isLoading = false,
                            accentColor = accentColor,
                            onLoadMore = triggerLoadMorePlaylists
                        )
                    }
                    item { Spacer(modifier = Modifier.height(if (isModal) 16.dp else 90.dp)) }
                }
            }
        }
    }
    }
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = {
                showCreatePlaylistDialog = false
                newPlaylistName = ""
                newPlaylistDesc = ""
            },
            containerColor = customTheme.surface,
            title = {
                Text("إنشاء قائمة تشغيل جديدة", color = customTheme.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        label = { Text("اسم القائمة", color = customTheme.textSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = customTheme.border,
                            focusedTextColor = customTheme.textPrimary,
                            unfocusedTextColor = customTheme.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newPlaylistDesc,
                        onValueChange = { newPlaylistDesc = it },
                        label = { Text("وصف القائمة (اختياري)", color = customTheme.textSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = customTheme.border,
                            focusedTextColor = customTheme.textPrimary,
                            unfocusedTextColor = customTheme.textPrimary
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
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor)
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun PlaylistDetailStandaloneView(
    playlist: PlaylistEntity,
    songs: List<Song>,
    basimMode: Boolean,
    isModal: Boolean,
    accentColor: Color,
    sortMode: ChannelVideoSortMode,
    layoutMode: ChannelVideoLayoutMode,
    onSortModeChange: (ChannelVideoSortMode) -> Unit,
    onLayoutModeChange: (ChannelVideoLayoutMode) -> Unit,
    onPlayPlaylist: () -> Unit,
    onDownloadPlaylist: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onPlaySongInPlaylist: ((Song, List<Song>) -> Unit)? = null,
    onRemoveSong: (String) -> Unit,
    onDeletePlaylist: () -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val sortedSongs = remember(songs, sortMode) {
        RahmaCatalog.sortChannelVideos(songs, sortMode)
    }
    var visibleTrackCount by remember(playlist.id) { mutableIntStateOf(25) }
    val pagedSongs = remember(sortedSongs, visibleTrackCount) {
        sortedSongs.take(visibleTrackCount)
    }
    val revealedSongsCount = rememberProgressiveVisibleCount(
        totalCount = pagedSongs.size,
        resetKey = Triple(playlist.id, sortMode, layoutMode)
    )
    val progressiveSongs = remember(pagedSongs, revealedSongsCount) {
        pagedSongs.take(revealedSongsCount)
    }
    var sortMenuExpanded by remember(playlist.id) { mutableStateOf(false) }
    val pullRefreshState = rememberPullToRefreshState()
    var isPullRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isPullRefreshing) {
        if (isPullRefreshing) {
            delay(500)
            isPullRefreshing = false
        }
    }

    val triggerLoadMoreSongs = {
        visibleTrackCount += 25
        onLoadMore()
    }

    PullToRefreshBox(
        isRefreshing = isPullRefreshing,
        onRefresh = {
            isPullRefreshing = true
            onRefresh()
        },
        state = pullRefreshState,
        modifier = modifier
            .fillMaxSize()
            .background(customTheme.background)
            .testTag("playlist_detail_screen_${playlist.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(customTheme.background)
                .padding(horizontal = 14.dp)
        ) {
            // Standalone Playlist Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("playlist_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع إلى قوائم التشغيل",
                            tint = customTheme.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(playlist.coverColorHex)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            color = customTheme.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val countLabel = if (basimMode) "${sortedSongs.size} قصيدة" else "${sortedSongs.size} فيديو"
                        val subtitle = listOfNotNull(
                            countLabel,
                            playlist.description.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        Text(
                            text = subtitle,
                            color = customTheme.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onDeletePlaylist,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("playlist_detail_delete_button_${playlist.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "حذف القائمة",
                        tint = customTheme.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Action bar: Play All + Download All + Sort/Layout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onPlayPlaylist,
                    enabled = sortedSongs.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("play_playlist_${playlist.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "تشغيل الكل",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                if (sortedSongs.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onDownloadPlaylist,
                        border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("playlist_download_all_${playlist.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "تنزيل القائمة بالكامل",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "تنزيل",
                            color = accentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Box {
                    OutlinedButton(
                        onClick = { sortMenuExpanded = true },
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.55f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("playlists_sort_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "فرز القائمة",
                            tint = accentColor,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "فرز",
                            color = accentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        modifier = Modifier
                            .background(customTheme.surface)
                            .testTag("playlists_sort_menu")
                    ) {
                        ChannelVideoSortMode.entries.forEach { mode ->
                            val isSelected = sortMode == mode
                            val tag = when (mode) {
                                ChannelVideoSortMode.NEWEST -> "playlists_sort_newest"
                                ChannelVideoSortMode.OLDEST -> "playlists_sort_oldest"
                                ChannelVideoSortMode.POPULAR -> "playlists_sort_popular"
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = mode.titleArabic,
                                        color = if (isSelected) accentColor else customTheme.textPrimary,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    sortMenuExpanded = false
                                    onSortModeChange(mode)
                                },
                                modifier = Modifier.testTag(tag)
                            )
                        }

                        HorizontalDivider(color = customTheme.border.copy(alpha = 0.65f))

                        val listSelected = layoutMode == ChannelVideoLayoutMode.LIST
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = ChannelVideoLayoutMode.LIST.titleArabic,
                                    color = if (listSelected) accentColor else customTheme.textPrimary,
                                    fontWeight = if (listSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ViewList,
                                    contentDescription = null,
                                    tint = if (listSelected) accentColor else customTheme.textSecondary
                                )
                            },
                            trailingIcon = if (listSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else null,
                            onClick = {
                                sortMenuExpanded = false
                                onLayoutModeChange(ChannelVideoLayoutMode.LIST)
                            },
                            modifier = Modifier.testTag("playlists_layout_list")
                        )

                        val gridSelected = layoutMode == ChannelVideoLayoutMode.GRID
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = ChannelVideoLayoutMode.GRID.titleArabic,
                                    color = if (gridSelected) accentColor else customTheme.textPrimary,
                                    fontWeight = if (gridSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.GridView,
                                    contentDescription = null,
                                    tint = if (gridSelected) accentColor else customTheme.textSecondary
                                )
                            },
                            trailingIcon = if (gridSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else null,
                            onClick = {
                                sortMenuExpanded = false
                                onLayoutModeChange(ChannelVideoLayoutMode.GRID)
                            },
                            modifier = Modifier.testTag("playlists_layout_grid")
                        )
                    }
                }
            }

            HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)
            Spacer(modifier = Modifier.height(8.dp))

            if (sortedSongs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = null,
                            tint = accentColor.copy(alpha = 0.7f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "هذه القائمة فارغة حالياً",
                            color = customTheme.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "يمكنك إضافة الفيديوهات إلى هذه القائمة من زر 'قائمة' في المشغل.",
                            color = customTheme.textSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (layoutMode == ChannelVideoLayoutMode.GRID) {
                val hasMoreInPlaylist = visibleTrackCount < sortedSongs.size
                val detailGridState = rememberLazyGridState()
                AutoLoadMoreOnScrollEffect(
                    gridState = detailGridState,
                    itemCount = progressiveSongs.size,
                    hasMore = hasMoreInPlaylist,
                    onLoadMore = triggerLoadMoreSongs
                )
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columns = if (maxWidth >= 600.dp) 3 else 2
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        state = detailGridState,
                        flingBehavior = rememberSmoothFlingBehavior(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("playlists_items_grid_${playlist.id}")
                    ) {
                        gridItems(
                            items = progressiveSongs,
                            key = { it.id },
                            contentType = { "playlist_detail_grid_card" }
                        ) { song ->
                            var showGridMenu by remember(song.id) { mutableStateOf(false) }
                            Box {
                                ProgressiveRevealBox {
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = { onPlaySongInPlaylist?.invoke(song, sortedSongs) ?: onPlaySong(song) },
                                                onLongClick = { showGridMenu = true }
                                            )
                                            .testTag("playlist_grid_song_card_${song.id}"),
                                        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(0.6.dp, customTheme.border)
                                    ) {
                                        Column {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(16f / 9f)
                                                    .background(Color.Black)
                                            ) {
                                                RealMediaThumbnail(
                                                    uriString = RahmaCatalog.resolvedThumbnailUrl(song) ?: song.externalUrl,
                                                    localFilePath = song.localFilePath,
                                                    thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                                                    youtubeVideoId = song.youtubeVideoId,
                                                    mediaType = song.mediaType,
                                                    contentDescription = song.arabicTitle,
                                                    targetWidthDp = 220,
                                                    targetHeightDp = 124,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                IconButton(
                                                    onClick = { onRemoveSong(song.id) },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(2.dp)
                                                        .size(32.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.55f))
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "إزالة من القائمة",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                val resolvedPlGridDur = rememberResolvedVideoDuration(
                                                    uriString = song.resolvedStreamUrl ?: song.externalUrl,
                                                    localFilePath = song.localFilePath,
                                                    initialDurationMs = song.durationSeconds * 1000L,
                                                    initialFormatted = song.durationFormatted
                                                )
                                                val playlistGridRelDate = remember(song.publishDate, song.releaseYear) {
                                                    RahmaCatalog.formatRelativePublishTime(
                                                        rawDate = song.publishDate,
                                                        fallbackYear = song.releaseYear
                                                    )
                                                }
                                                VideoDurationAndAgeBadge(
                                                    durationLabel = resolvedPlGridDur,
                                                    publishAgeLabel = playlistGridRelDate,
                                                    compact = true,
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(4.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                Text(
                                                    text = song.arabicTitle,
                                                    color = customTheme.textPrimary,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                val resolvedSubDur = rememberResolvedVideoDuration(
                                                    uriString = song.resolvedStreamUrl ?: song.externalUrl,
                                                    localFilePath = song.localFilePath,
                                                    initialDurationMs = song.durationSeconds * 1000L,
                                                    initialFormatted = song.durationFormatted
                                                )
                                                val playlistSubRelDate = remember(song.publishDate, song.releaseYear) {
                                                    RahmaCatalog.formatRelativePublishTime(
                                                        rawDate = song.publishDate,
                                                        fallbackYear = song.releaseYear
                                                    )
                                                }
                                                val subMeta = listOfNotNull(
                                                    song.channelHandle.takeIf { it.isNotBlank() },
                                                    resolvedSubDur,
                                                    playlistSubRelDate.takeIf { it.isNotBlank() }
                                                ).joinToString(" • ")
                                                if (subMeta.isNotBlank()) {
                                                    Text(
                                                        text = subMeta,
                                                        color = customTheme.textSecondary,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = showGridMenu,
                                        onDismissRequest = { showGridMenu = false },
                                        modifier = Modifier
                                            .background(customTheme.surface)
                                            .testTag("playlist_grid_options_menu_${song.id}")
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("تشغيل", color = customTheme.textPrimary) },
                                            leadingIcon = {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = accentColor)
                                            },
                                            onClick = {
                                                showGridMenu = false
                                                onPlaySongInPlaylist?.invoke(song, sortedSongs) ?: onPlaySong(song)
                                            },
                                            modifier = Modifier.testTag("playlist_grid_option_play_${song.id}")
                                        )
                                        DropdownMenuItem(
                                            text = { Text("إزالة من القائمة", color = YouTubeRed) },
                                            leadingIcon = {
                                                Icon(Icons.Default.Delete, contentDescription = null, tint = YouTubeRed)
                                            },
                                            onClick = {
                                                showGridMenu = false
                                                onRemoveSong(song.id)
                                            },
                                            modifier = Modifier.testTag("playlist_grid_option_remove_${song.id}")
                                        )
                                    }
                                }
                            }
                        }

                        if (hasMoreInPlaylist) {
                            item(
                                key = "playlists_items_load_more_${playlist.id}",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                AutoLoadMoreMisterFooter(
                                    testTag = "playlists_items_load_more_button_${playlist.id}",
                                    isLoading = false,
                                    accentColor = accentColor,
                                    onLoadMore = triggerLoadMoreSongs
                                )
                            }
                        }

                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(modifier = Modifier.height(if (isModal) 16.dp else 90.dp))
                        }
                    }
                }
            } else {
                val hasMoreInPlaylist = visibleTrackCount < sortedSongs.size
                val detailListState = rememberLazyListState()
                AutoLoadMoreOnScrollEffect(
                    listState = detailListState,
                    itemCount = progressiveSongs.size,
                    hasMore = hasMoreInPlaylist,
                    onLoadMore = triggerLoadMoreSongs
                )
                LazyColumn(
                    state = detailListState,
                    flingBehavior = rememberSmoothFlingBehavior(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("playlists_items_list_${playlist.id}")
                ) {
                    items(
                        items = progressiveSongs,
                        key = { it.id },
                        contentType = { "playlist_detail_list_row" }
                    ) { song ->
                        ProgressiveRevealBox {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onPlaySongInPlaylist?.invoke(song, sortedSongs) ?: onPlaySong(song) }
                                    .testTag("playlist_list_song_row_${song.id}"),
                                colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(0.5.dp, customTheme.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 112.dp, height = 64.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.Black)
                                        ) {
                                            RealMediaThumbnail(
                                                uriString = RahmaCatalog.resolvedThumbnailUrl(song) ?: song.externalUrl,
                                                localFilePath = song.localFilePath,
                                                thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                                                youtubeVideoId = song.youtubeVideoId,
                                                mediaType = song.mediaType,
                                                contentDescription = song.arabicTitle,
                                                targetWidthDp = 160,
                                                targetHeightDp = 90,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            val resolvedPlListDur = rememberResolvedVideoDuration(
                                                uriString = song.resolvedStreamUrl ?: song.externalUrl,
                                                localFilePath = song.localFilePath,
                                                initialDurationMs = song.durationSeconds * 1000L,
                                                initialFormatted = song.durationFormatted
                                            )
                                            val playlistListRelDate = remember(song.publishDate, song.releaseYear) {
                                                RahmaCatalog.formatRelativePublishTime(
                                                    rawDate = song.publishDate,
                                                    fallbackYear = song.releaseYear
                                                )
                                            }
                                            VideoDurationAndAgeBadge(
                                                durationLabel = resolvedPlListDur,
                                                publishAgeLabel = playlistListRelDate,
                                                compact = true,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(3.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = song.arabicTitle,
                                                color = customTheme.textPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            val playlistRowRelDate = remember(song.publishDate, song.releaseYear) {
                                                RahmaCatalog.formatRelativePublishTime(
                                                    rawDate = song.publishDate,
                                                    fallbackYear = song.releaseYear
                                                )
                                            }
                                            val plListMeta = listOfNotNull(
                                                song.channelHandle.takeIf { it.isNotBlank() },
                                                playlistRowRelDate.takeIf { it.isNotBlank() }
                                            ).joinToString(" • ")
                                            if (plListMeta.isNotBlank()) {
                                                Text(
                                                    text = plListMeta,
                                                    color = customTheme.textSecondary,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = { onRemoveSong(song.id) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "إزالة من القائمة",
                                            tint = customTheme.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (hasMoreInPlaylist) {
                        item(key = "playlists_items_load_more_${playlist.id}") {
                            AutoLoadMoreMisterFooter(
                                testTag = "playlists_items_load_more_button_${playlist.id}",
                                isLoading = false,
                                accentColor = accentColor,
                                onLoadMore = triggerLoadMoreSongs
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(if (isModal) 16.dp else 90.dp)) }
                }
            }
        }
    }
}
