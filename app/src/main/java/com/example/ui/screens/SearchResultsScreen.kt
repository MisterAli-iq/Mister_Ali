package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.RahmaCatalog
import com.example.data.cache.AppCacheManager
import com.example.model.ChannelPlaylist
import com.example.model.SearchResultSortMode
import com.example.model.Song
import com.example.model.YouTubeChannelSummary
import com.example.model.YouTubeSearchTargetType
import com.example.ui.components.AutoLoadMoreMisterFooter
import com.example.ui.components.AutoLoadMoreOnScrollEffect
import com.example.ui.components.GridVideoCard
import com.example.ui.components.MisterModernLoadingIndicator
import com.example.ui.components.PublisherAvatar
import com.example.ui.components.VideoCard
import com.example.ui.components.rememberSmoothFlingBehavior
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.launch

@Composable
fun SearchResultsScreen(
    searchQuery: String,
    targetType: YouTubeSearchTargetType,
    sortMode: SearchResultSortMode,
    isGridView: Boolean,
    isSearching: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    videos: List<Song>,
    channels: List<YouTubeChannelSummary>,
    playlists: List<ChannelPlaylist>,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    dislikedIds: Set<String>,
    savedPlaylistIds: Set<String>,
    basimMode: Boolean,
    onSelectTargetType: (YouTubeSearchTargetType) -> Unit,
    onSelectSortMode: (SearchResultSortMode) -> Unit,
    onSetGridView: (Boolean) -> Unit,
    onLoadMore: () -> Unit,
    onClose: () -> Unit,
    onSongClick: (Song) -> Unit,
    onOpenShort: (Song) -> Unit,
    onFavoriteToggle: (Song) -> Unit,
    onDislikeSong: (Song) -> Unit,
    onDownloadClick: (Song) -> Unit,
    onToggleFeatured: (Song) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onOpenChannel: (String, String, String) -> Unit,
    onOpenPlaylist: (ChannelPlaylist) -> Unit,
    onPlayPlaylist: (ChannelPlaylist) -> Unit,
    onSavePlaylist: (ChannelPlaylist) -> Unit,
    searchRefreshTick: Long = 0L,
    onRefreshSearch: () -> Unit = {},
    onEditVideo: ((Song) -> Unit)? = null,
    onConvertToMp3: ((Song) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent
    var showSortMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    var pendingScrollToTop by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery, targetType, sortMode, isGridView, searchRefreshTick) {
        pendingScrollToTop = true
        listState.scrollToItem(0)
        gridState.scrollToItem(0)
    }

    LaunchedEffect(isSearching, videos.firstOrNull()?.id, channels.firstOrNull()?.channelId, playlists.firstOrNull()?.id) {
        if (!isSearching && pendingScrollToTop) {
            listState.scrollToItem(0)
            gridState.scrollToItem(0)
            pendingScrollToTop = false
        }
    }

    val resultCount = when (targetType) {
        YouTubeSearchTargetType.VIDEOS -> videos.size
        YouTubeSearchTargetType.CHANNELS -> channels.size
        YouTubeSearchTargetType.PLAYLISTS -> playlists.size
    }

    val openMediaItem: (Song) -> Unit = { clickedSong ->
        if (clickedSong.isShort) onOpenShort(clickedSong) else onSongClick(clickedSong)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(customTheme.background)
            .testTag("search_results_screen")
    ) {
        // Header Row: Back + Query Title + Sort & Layout Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("search_results_header"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("search_results_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "إغلاق نتائج البحث",
                    tint = customTheme.textPrimary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (searchQuery.isNotBlank()) "نتائج البحث: «$searchQuery»" else "نتائج البحث",
                    color = customTheme.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${targetType.labelArabic} ($resultCount) • ${sortMode.titleArabic}",
                    color = customTheme.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Sort & Layout Button: List / Grid / Newest / Oldest / Most Viewed
            Box {
                OutlinedButton(
                    onClick = { showSortMenu = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("search_results_sort_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Sort,
                        contentDescription = "فرز نتائج البحث",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "فرز",
                        color = accentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false },
                    containerColor = customTheme.surface
                ) {
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ViewList,
                                    contentDescription = null,
                                    tint = if (!isGridView) accentColor else customTheme.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (!isGridView) "✓ عرض القائمة" else "عرض القائمة",
                                    fontWeight = if (!isGridView) FontWeight.Bold else FontWeight.Normal,
                                    color = if (!isGridView) accentColor else customTheme.textPrimary
                                )
                            }
                        },
                        onClick = {
                            showSortMenu = false
                            onSetGridView(false)
                        },
                        modifier = Modifier.testTag("search_layout_list")
                    )

                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.GridView,
                                    contentDescription = null,
                                    tint = if (isGridView) accentColor else customTheme.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isGridView) "✓ عرض الشبكة" else "عرض الشبكة",
                                    fontWeight = if (isGridView) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isGridView) accentColor else customTheme.textPrimary
                                )
                            }
                        },
                        onClick = {
                            showSortMenu = false
                            onSetGridView(true)
                        },
                        modifier = Modifier.testTag("search_layout_grid")
                    )

                    HorizontalDivider(
                        color = customTheme.border,
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )

                    SearchResultSortMode.entries.forEach { mode ->
                        val isSelected = sortMode == mode
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isSelected) "✓ ${mode.titleArabic}" else mode.titleArabic,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) accentColor else customTheme.textPrimary
                                )
                            },
                            onClick = {
                                showSortMenu = false
                                onSelectSortMode(mode)
                            },
                            modifier = Modifier.testTag("search_sort_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Single-Choice Target Type Filter Chips (Default = Videos) + Refresh & Top Button beside Playlists
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag("search_type_selector_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(YouTubeSearchTargetType.entries) { type ->
                val selected = targetType == type
                FilterChip(
                    selected = selected,
                    onClick = { onSelectTargetType(type) },
                    label = {
                        Text(
                            text = type.labelArabic,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White,
                        containerColor = customTheme.surfaceVariant,
                        labelColor = customTheme.textPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = customTheme.border,
                        selectedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("search_type_chip_${type.name.lowercase()}")
                )
            }

            item(key = "search_results_refresh_item") {
                OutlinedButton(
                    onClick = {
                        pendingScrollToTop = true
                        coroutineScope.launch {
                            listState.scrollToItem(0)
                            gridState.scrollToItem(0)
                        }
                        onRefreshSearch()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("search_results_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "تحديث البحث والرجوع للأعلى",
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "تحديث",
                        color = accentColor,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (isSearching && resultCount > 0) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = accentColor,
                trackColor = customTheme.surfaceVariant
            )
        }

        HorizontalDivider(color = customTheme.border.copy(alpha = 0.4f), thickness = 0.6.dp)

        when {
            isSearching && resultCount == 0 -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    com.example.ui.components.SearchResultsShimmerSkeleton(
                        isGridView = isGridView,
                        accentColor = accentColor,
                        modifier = Modifier.fillMaxSize()
                    )
                    com.example.ui.components.FloatingMisterLoaderOverlay(
                        accentColor = accentColor,
                        testTag = "search_loading_indicator",
                        indicatorSize = 90.dp
                    )
                }
            }

            resultCount == 0 -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.SearchOff,
                            contentDescription = null,
                            tint = customTheme.textSecondary,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val blockedBasim = basimMode && searchQuery.isNotBlank() && RahmaCatalog.isSongSearchQuery(searchQuery)
                        Text(
                            text = if (blockedBasim) {
                                "وضع باسم الكربلائي: لا تُعرض الأغاني أبداً"
                            } else {
                                "لا توجد نتائج (${targetType.labelArabic}) مطابقة لـ «$searchQuery»"
                            },
                            color = customTheme.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onClose,
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("العودة", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            targetType == YouTubeSearchTargetType.VIDEOS -> {
                val fling = rememberSmoothFlingBehavior()
                if (isGridView) {
                    AutoLoadMoreOnScrollEffect(
                        gridState = gridState,
                        itemCount = videos.size,
                        isLoading = isLoadingMore,
                        hasMore = hasMore && videos.isNotEmpty(),
                        resetKey = Triple(searchQuery, targetType, isGridView),
                        onLoadMore = onLoadMore
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val columnCount = if (maxWidth >= 600.dp) 3 else 2
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(columnCount),
                            flingBehavior = fling,
                            contentPadding = PaddingValues(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("search_results_grid")
                        ) {
                            gridItemsIndexed(videos, key = { idx, it -> "${it.id}_$idx" }, contentType = { _, _ -> "search_video_grid" }) { _, song ->
                                GridVideoCard(
                                    song = song,
                                    isFavorite = favoriteIds.contains(song.id),
                                    isDownloaded = downloadedIds.contains(song.id),
                                    basimMode = basimMode,
                                    onSongClick = openMediaItem,
                                    onFavoriteToggle = onFavoriteToggle,
                                    isDisliked = dislikedIds.contains(song.id) ||
                                        (song.youtubeVideoId.isNotBlank() && dislikedIds.contains(song.youtubeVideoId)),
                                    onDislike = onDislikeSong,
                                    onDownloadClick = onDownloadClick,
                                    onToggleFeatured = onToggleFeatured,
                                    showLinkBadge = false,
                                    onOpenExternalUrl = onOpenExternalUrl,
                                    onOpenChannel = onOpenChannel,
                                    onEditVideo = onEditVideo,
                                    onConvertToMp3 = onConvertToMp3
                                )
                            }
                            if (hasMore) {
                                item(
                                    key = "search_results_load_more_footer",
                                    span = { GridItemSpan(columnCount) },
                                    contentType = "search_footer"
                                ) {
                                    SearchLoadMoreFooter(
                                        isLoadingMore = isLoadingMore,
                                        onLoadMore = onLoadMore
                                    )
                                }
                            }
                            item(
                                key = "search_results_bottom_spacer",
                                span = { GridItemSpan(columnCount) },
                                contentType = "search_spacer"
                            ) {
                                Spacer(modifier = Modifier.height(80.dp))
                            }
                        }
                    }
                } else {
                    AutoLoadMoreOnScrollEffect(
                        listState = listState,
                        itemCount = videos.size,
                        isLoading = isLoadingMore,
                        hasMore = hasMore && videos.isNotEmpty(),
                        resetKey = Triple(searchQuery, targetType, isGridView),
                        onLoadMore = onLoadMore
                    )
                    LazyColumn(
                        state = listState,
                        flingBehavior = fling,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("search_results_list")
                    ) {
                        itemsIndexed(videos, key = { idx, it -> "${it.id}_$idx" }, contentType = { _, _ -> "search_video_list" }) { _, song ->
                            VideoCard(
                                song = song,
                                isFavorite = favoriteIds.contains(song.id),
                                isDownloaded = downloadedIds.contains(song.id),
                                basimMode = basimMode,
                                onSongClick = openMediaItem,
                                onFavoriteToggle = onFavoriteToggle,
                                isDisliked = dislikedIds.contains(song.id) ||
                                    (song.youtubeVideoId.isNotBlank() && dislikedIds.contains(song.youtubeVideoId)),
                                onDislike = onDislikeSong,
                                onDownloadClick = onDownloadClick,
                                onToggleFeatured = onToggleFeatured,
                                showLinkBadge = false,
                                onOpenExternalUrl = onOpenExternalUrl,
                                onOpenChannel = onOpenChannel,
                                onEditVideo = onEditVideo,
                                onConvertToMp3 = onConvertToMp3
                            )
                        }
                        if (hasMore) {
                            item(key = "search_results_load_more_footer", contentType = "search_footer") {
                                SearchLoadMoreFooter(
                                    isLoadingMore = isLoadingMore,
                                    onLoadMore = onLoadMore
                                )
                            }
                        }
                        item(key = "search_results_bottom_spacer", contentType = "search_spacer") {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }

            targetType == YouTubeSearchTargetType.CHANNELS -> {
                val fling = rememberSmoothFlingBehavior()
                if (isGridView) {
                    AutoLoadMoreOnScrollEffect(
                        gridState = gridState,
                        itemCount = channels.size,
                        isLoading = isLoadingMore,
                        hasMore = hasMore && channels.isNotEmpty(),
                        resetKey = Triple(searchQuery, targetType, isGridView),
                        onLoadMore = onLoadMore
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val columnCount = if (maxWidth >= 600.dp) 3 else 2
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(columnCount),
                            flingBehavior = fling,
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("search_results_grid")
                        ) {
                            gridItemsIndexed(channels, key = { idx, it -> "${it.channelId}_$idx" }, contentType = { _, _ -> "search_channel_grid" }) { _, ch ->
                                SearchChannelCard(
                                    channel = ch,
                                    isGrid = true,
                                    onClick = { onOpenChannel(ch.channelId, ch.title, ch.handle) }
                                )
                            }
                            if (hasMore) {
                                item(
                                    key = "search_results_load_more_footer",
                                    span = { GridItemSpan(columnCount) },
                                    contentType = "search_footer"
                                ) {
                                    SearchLoadMoreFooter(isLoadingMore = isLoadingMore, onLoadMore = onLoadMore)
                                }
                            }
                            item(
                                key = "search_results_bottom_spacer",
                                span = { GridItemSpan(columnCount) },
                                contentType = "search_spacer"
                            ) {
                                Spacer(modifier = Modifier.height(80.dp))
                            }
                        }
                    }
                } else {
                    AutoLoadMoreOnScrollEffect(
                        listState = listState,
                        itemCount = channels.size,
                        isLoading = isLoadingMore,
                        hasMore = hasMore && channels.isNotEmpty(),
                        resetKey = Triple(searchQuery, targetType, isGridView),
                        onLoadMore = onLoadMore
                    )
                    LazyColumn(
                        state = listState,
                        flingBehavior = fling,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("search_results_list")
                    ) {
                        itemsIndexed(channels, key = { idx, it -> "${it.channelId}_$idx" }, contentType = { _, _ -> "search_channel_list" }) { _, ch ->
                            SearchChannelCard(
                                channel = ch,
                                isGrid = false,
                                onClick = { onOpenChannel(ch.channelId, ch.title, ch.handle) }
                            )
                        }
                        if (hasMore) {
                            item(key = "search_results_load_more_footer", contentType = "search_footer") {
                                SearchLoadMoreFooter(isLoadingMore = isLoadingMore, onLoadMore = onLoadMore)
                            }
                        }
                        item(key = "search_results_bottom_spacer", contentType = "search_spacer") {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }

            else -> {
                val fling = rememberSmoothFlingBehavior()
                if (isGridView) {
                    AutoLoadMoreOnScrollEffect(
                        gridState = gridState,
                        itemCount = playlists.size,
                        isLoading = isLoadingMore,
                        hasMore = hasMore && playlists.isNotEmpty(),
                        resetKey = Triple(searchQuery, targetType, isGridView),
                        onLoadMore = onLoadMore
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val columnCount = if (maxWidth >= 600.dp) 3 else 2
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(columnCount),
                            flingBehavior = fling,
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("search_results_grid")
                        ) {
                            gridItemsIndexed(playlists, key = { idx, it -> "${it.id}_$idx" }, contentType = { _, _ -> "search_playlist_grid" }) { _, pl ->
                                SearchPlaylistCard(
                                    playlist = pl,
                                    isSaved = savedPlaylistIds.contains("yt_pl_${pl.id}"),
                                    isGrid = true,
                                    onOpen = { onOpenPlaylist(pl) },
                                    onPlay = { onPlayPlaylist(pl) },
                                    onSave = { onSavePlaylist(pl) }
                                )
                            }
                            if (hasMore) {
                                item(
                                    key = "search_results_load_more_footer",
                                    span = { GridItemSpan(columnCount) },
                                    contentType = "search_footer"
                                ) {
                                    SearchLoadMoreFooter(isLoadingMore = isLoadingMore, onLoadMore = onLoadMore)
                                }
                            }
                            item(
                                key = "search_results_bottom_spacer",
                                span = { GridItemSpan(columnCount) },
                                contentType = "search_spacer"
                            ) {
                                Spacer(modifier = Modifier.height(80.dp))
                            }
                        }
                    }
                } else {
                    AutoLoadMoreOnScrollEffect(
                        listState = listState,
                        itemCount = playlists.size,
                        isLoading = isLoadingMore,
                        hasMore = hasMore && playlists.isNotEmpty(),
                        resetKey = Triple(searchQuery, targetType, isGridView),
                        onLoadMore = onLoadMore
                    )
                    LazyColumn(
                        state = listState,
                        flingBehavior = fling,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("search_results_list")
                    ) {
                        itemsIndexed(playlists, key = { idx, it -> "${it.id}_$idx" }, contentType = { _, _ -> "search_playlist_list" }) { _, pl ->
                            SearchPlaylistCard(
                                playlist = pl,
                                isSaved = savedPlaylistIds.contains("yt_pl_${pl.id}"),
                                isGrid = false,
                                onOpen = { onOpenPlaylist(pl) },
                                onPlay = { onPlayPlaylist(pl) },
                                onSave = { onSavePlaylist(pl) }
                            )
                        }
                        if (hasMore) {
                            item(key = "search_results_load_more_footer", contentType = "search_footer") {
                                SearchLoadMoreFooter(isLoadingMore = isLoadingMore, onLoadMore = onLoadMore)
                            }
                        }
                        item(key = "search_results_bottom_spacer", contentType = "search_spacer") {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchChannelCard(
    channel: YouTubeChannelSummary,
    isGrid: Boolean,
    onClick: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent
    val subtitle = listOfNotNull(
        channel.handle.takeIf { it.isNotBlank() },
        channel.subscriberCountText.takeIf { it.isNotBlank() },
        channel.videoCountText.takeIf { it.isNotBlank() }
    ).joinToString(" • ").ifBlank { "قناة يوتيوب" }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        border = BorderStroke(0.7.dp, customTheme.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("search_channel_card_${channel.channelId}")
    ) {
        if (isGrid) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PublisherAvatar(
                    avatarUrl = channel.avatarUrl,
                    channelName = channel.title,
                    size = 64.dp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = channel.title,
                    color = customTheme.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = customTheme.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PublisherAvatar(
                    avatarUrl = channel.avatarUrl,
                    channelName = channel.title,
                    size = 56.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.title,
                        color = customTheme.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        color = customTheme.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f))
                        .border(0.7.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "عرض",
                            color = accentColor,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchPlaylistCard(
    playlist: ChannelPlaylist,
    isSaved: Boolean,
    isGrid: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onSave: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent
    val sizedThumb = AppCacheManager.rememberSizedImageModel(
        rawUrl = playlist.thumbnailUrl,
        widthDp = 240,
        heightDp = 135,
        compactCard = isGrid
    )

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        border = BorderStroke(0.7.dp, customTheme.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("search_playlist_card_${playlist.id}")
    ) {
        if (isGrid) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(
                            Brush.linearGradient(
                                listOf(accentColor.copy(alpha = 0.25f), customTheme.surfaceVariant)
                            )
                        )
                ) {
                    if (sizedThumb != null) {
                        AsyncImage(
                            model = sizedThumb,
                            contentDescription = playlist.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.78f))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = playlist.videoCountText.ifBlank {
                                    if (playlist.videoCount > 0) "${playlist.videoCount}" else "قائمة"
                                },
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = playlist.title,
                        color = customTheme.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (playlist.channelTitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = playlist.channelTitle,
                            color = customTheme.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(128.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(accentColor.copy(alpha = 0.25f), customTheme.surfaceVariant)
                            )
                        )
                ) {
                    if (sizedThumb != null) {
                        AsyncImage(
                            model = sizedThumb,
                            contentDescription = playlist.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.78f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = playlist.videoCountText.ifBlank {
                                if (playlist.videoCount > 0) "${playlist.videoCount} فيديو" else "قائمة"
                            },
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.title,
                        color = customTheme.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (playlist.channelTitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = playlist.channelTitle,
                            color = customTheme.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = onPlay,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(YouTubeRed.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "تشغيل قائمة التشغيل",
                                tint = YouTubeRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onSave,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.BookmarkAdded else Icons.AutoMirrored.Filled.PlaylistAdd,
                                contentDescription = if (isSaved) "محفوظة" else "حفظ القائمة",
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchLoadMoreFooter(
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent
    AutoLoadMoreMisterFooter(
        testTag = "search_results_load_more_button",
        isLoading = isLoadingMore,
        accentColor = accentColor,
        onLoadMore = onLoadMore
    )
}
