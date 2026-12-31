package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.RahmaCatalog
import com.example.data.local.RealMediaThumbnail
import com.example.model.Song
import com.example.ui.components.AutoLoadMoreMisterFooter
import com.example.ui.components.AutoLoadMoreOnScrollEffect
import com.example.ui.components.CollapsibleTopChrome
import com.example.ui.components.ProgressiveRevealBox
import com.example.ui.components.ShareHelper
import com.example.ui.components.VideoDurationAndAgeBadge
import com.example.ui.components.rememberProgressiveVisibleCount
import com.example.ui.components.rememberResolvedVideoDuration
import com.example.ui.components.rememberSmoothFlingBehavior
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.delay

enum class FavoritesSortOrder(val titleArabic: String) {
    NEWEST("الأحدث أولاً"),
    OLDEST("الأقدم أولاً")
}

@Composable
fun FavoritesPopupDialog(
    allSongs: List<Song> = emptyList(),
    favoriteIds: Set<String> = emptySet(),
    favoriteSongs: List<Song>? = null,
    dislikedSongs: List<Song> = emptyList(),
    basimMode: Boolean = false,
    onSongClick: (Song) -> Unit,
    onRemoveFavorite: (Song) -> Unit,
    onDownloadClick: (Song) -> Unit = {},
    onUndoDislike: (Song) -> Unit = {},
    onExploreSongs: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onRefresh: () -> Unit = onLoadMore,
    initialIsGridView: Boolean = false,
    onToggleGridView: (Boolean) -> Unit = {},
    initialSortNewestFirst: Boolean = true,
    onSortOrderChange: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    var showDislikedDialog by remember { mutableStateOf(false) }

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
                .testTag("favorites_dialog")
        ) {
            FavoritesContent(
                allSongs = allSongs,
                favoriteIds = favoriteIds,
                favoriteSongs = favoriteSongs,
                dislikedCount = dislikedSongs.size,
                basimMode = basimMode,
                isModal = true,
                onSongClick = { song ->
                    onDismiss()
                    onSongClick(song)
                },
                onRemoveFavorite = onRemoveFavorite,
                onDownloadClick = onDownloadClick,
                onOpenDisliked = { showDislikedDialog = true },
                onExploreSongs = {
                    onDismiss()
                    onExploreSongs()
                },
                onLoadMore = onLoadMore,
                onRefresh = onRefresh,
                initialIsGridView = initialIsGridView,
                onToggleGridView = onToggleGridView,
                initialSortNewestFirst = initialSortNewestFirst,
                onSortOrderChange = onSortOrderChange,
                onBack = onDismiss,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (showDislikedDialog) {
        DislikedVideosDialog(
            dislikedSongs = dislikedSongs,
            onUndoDislike = onUndoDislike,
            onDismiss = { showDislikedDialog = false }
        )
    }
}

@Composable
fun DislikedVideosDialog(
    dislikedSongs: List<Song>,
    onUndoDislike: (Song) -> Unit,
    onDismiss: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent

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
                .fillMaxHeight(0.78f)
                .padding(horizontal = 16.dp, vertical = 22.dp)
                .testTag("disliked_videos_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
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
                            imageVector = Icons.Default.HeartBroken,
                            contentDescription = null,
                            tint = YouTubeRed,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "الفيديوهات التي لم تعجبني (${dislikedSongs.size})",
                            color = customTheme.textPrimary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("disliked_dialog_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = customTheme.textSecondary
                        )
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.7.dp)
                Spacer(modifier = Modifier.height(10.dp))

                if (dislikedSongs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.HeartBroken,
                                contentDescription = null,
                                tint = customTheme.textSecondary.copy(alpha = 0.7f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "لا توجد فيديوهات في قائمة «لم تعجبني»",
                                color = customTheme.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "أي فيديو تختار له «لا يعجبني» سيظهر هنا ويمكنك التراجع عنه في أي وقت.",
                                color = customTheme.textSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val revealedDislikedCount = rememberProgressiveVisibleCount(
                        totalCount = dislikedSongs.size,
                        resetKey = "disliked"
                    )
                    val progressiveDislikedSongs = remember(dislikedSongs, revealedDislikedCount) {
                        dislikedSongs.take(revealedDislikedCount)
                    }
                    LazyColumn(
                        flingBehavior = rememberSmoothFlingBehavior(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("disliked_videos_list")
                    ) {
                        items(
                            items = progressiveDislikedSongs,
                            key = { it.youtubeVideoId.ifBlank { it.id } }
                        ) { song ->
                            ProgressiveRevealBox {
                                Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("disliked_item_card_${song.id}"),
                                colors = CardDefaults.cardColors(containerColor = customTheme.surfaceVariant),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(0.6.dp, customTheme.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp, 46.dp)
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
                                            modifier = Modifier.fillMaxSize()
                                        )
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
                                            lineHeight = 16.sp
                                        )
                                        val subtitle = RahmaCatalog.displayChannelName(song)
                                        if (subtitle.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = subtitle,
                                                color = customTheme.textSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    OutlinedButton(
                                        onClick = { onUndoDislike(song) },
                                        border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.75f)),
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("undo_dislike_${song.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = "تراجع عن عدم الإعجاب",
                                            tint = accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "تراجع",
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
                }
            }
        }
    }
}

@Composable
fun FavoritesScreen(
    allSongs: List<Song> = emptyList(),
    favoriteIds: Set<String> = emptySet(),
    favoriteSongs: List<Song>? = null,
    dislikedSongs: List<Song> = emptyList(),
    basimMode: Boolean = false,
    onSongClick: (Song) -> Unit,
    onRemoveFavorite: (Song) -> Unit,
    onDownloadClick: (Song) -> Unit = {},
    onUndoDislike: (Song) -> Unit = {},
    onExploreSongs: () -> Unit,
    onLoadMore: () -> Unit = {},
    onRefresh: () -> Unit = onLoadMore,
    onBack: () -> Unit = onExploreSongs,
    isTopChromeVisible: Boolean = true,
    topHeaderCollapsePx: () -> Float = { 0f },
    onTopHeaderHeightMeasured: (Float) -> Unit = {},
    initialIsGridView: Boolean = false,
    onToggleGridView: (Boolean) -> Unit = {},
    initialSortNewestFirst: Boolean = true,
    onSortOrderChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    var showDislikedDialog by remember { mutableStateOf(false) }

    FavoritesContent(
        allSongs = allSongs,
        favoriteIds = favoriteIds,
        favoriteSongs = favoriteSongs,
        dislikedCount = dislikedSongs.size,
        basimMode = basimMode,
        isModal = false,
        onSongClick = onSongClick,
        onRemoveFavorite = onRemoveFavorite,
        onDownloadClick = onDownloadClick,
        onOpenDisliked = { showDislikedDialog = true },
        onExploreSongs = onExploreSongs,
        onLoadMore = onLoadMore,
        onRefresh = onRefresh,
        onBack = onBack,
        isTopChromeVisible = isTopChromeVisible,
        topHeaderCollapsePx = topHeaderCollapsePx,
        onTopHeaderHeightMeasured = onTopHeaderHeightMeasured,
        initialIsGridView = initialIsGridView,
        onToggleGridView = onToggleGridView,
        initialSortNewestFirst = initialSortNewestFirst,
        onSortOrderChange = onSortOrderChange,
        modifier = modifier
            .fillMaxSize()
            .testTag("favorites_screen")
    )

    if (showDislikedDialog) {
        DislikedVideosDialog(
            dislikedSongs = dislikedSongs,
            onUndoDislike = onUndoDislike,
            onDismiss = { showDislikedDialog = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun FavoritesContent(
    allSongs: List<Song>,
    favoriteIds: Set<String>,
    favoriteSongs: List<Song>?,
    dislikedCount: Int,
    basimMode: Boolean,
    isModal: Boolean,
    onSongClick: (Song) -> Unit,
    onRemoveFavorite: (Song) -> Unit,
    onDownloadClick: (Song) -> Unit,
    onOpenDisliked: () -> Unit,
    onExploreSongs: () -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit = onLoadMore,
    onBack: () -> Unit,
    isTopChromeVisible: Boolean = true,
    topHeaderCollapsePx: () -> Float = { 0f },
    onTopHeaderHeightMeasured: (Float) -> Unit = {},
    initialIsGridView: Boolean = false,
    onToggleGridView: (Boolean) -> Unit = {},
    initialSortNewestFirst: Boolean = true,
    onSortOrderChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val accentBlue = customTheme.artistAccent

    var isGridView by remember(initialIsGridView) { mutableStateOf(initialIsGridView) }
    var sortOrder by remember(initialSortNewestFirst) {
        mutableStateOf(if (initialSortNewestFirst) FavoritesSortOrder.NEWEST else FavoritesSortOrder.OLDEST)
    }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val baseFavorites = favoriteSongs ?: allSongs.filter { favoriteIds.contains(it.id) }
    val displayedFavorites = remember(baseFavorites, sortOrder) {
        when (sortOrder) {
            FavoritesSortOrder.NEWEST -> baseFavorites
            FavoritesSortOrder.OLDEST -> com.example.data.RahmaCatalog.sortChannelVideos(
                baseFavorites,
                com.example.model.ChannelVideoSortMode.OLDEST
            )
        }
    }
    var visibleCount by remember { mutableIntStateOf(25) }
    val pagedFavorites = remember(displayedFavorites, visibleCount) {
        displayedFavorites.take(visibleCount)
    }
    val revealedFavCount = rememberProgressiveVisibleCount(
        totalCount = pagedFavorites.size,
        resetKey = Pair(sortOrder, isGridView)
    )
    val progressiveFavorites = remember(pagedFavorites, revealedFavCount) {
        pagedFavorites.take(revealedFavCount)
    }

    val pullRefreshState = rememberPullToRefreshState()
    var isPullRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isPullRefreshing) {
        if (isPullRefreshing) {
            delay(500)
            isPullRefreshing = false
        }
    }

    PullToRefreshBox(
        isRefreshing = isPullRefreshing,
        onRefresh = {
            isPullRefreshing = true
            onRefresh()
        },
        state = pullRefreshState,
        modifier = modifier
            .background(customTheme.background)
            .testTag("favorites_pull_refresh")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(customTheme.background)
                .padding(horizontal = 14.dp)
        ) {
        val headerContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp),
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
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag(if (isModal) "favorites_dialog_close_button" else "favorites_back_button")
                        ) {
                            Icon(
                                imageVector = if (isModal) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isModal) "إغلاق" else "رجوع",
                                tint = customTheme.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = YouTubeRed,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (basimMode) "القصائد المفضلة" else "المفضلة",
                            color = customTheme.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = if (basimMode) "${displayedFavorites.size} قصيدة" else "${displayedFavorites.size} مقطع",
                        color = accentBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Top Toolbar: Sort button (with List/Grid view selector) + Disliked Videos button beside it
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box {
                        OutlinedButton(
                            onClick = { sortMenuExpanded = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.9.dp, accentBlue.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("favorites_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "فرز وطريقة العرض",
                                tint = accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "فرز • ${if (isGridView) "شبكة" else "قائمة"}",
                                color = customTheme.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                            modifier = Modifier
                                .background(customTheme.surface)
                                .testTag("favorites_sort_menu")
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "عرض القائمة",
                                        color = if (!isGridView) accentBlue else customTheme.textPrimary,
                                        fontWeight = if (!isGridView) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ViewList,
                                        contentDescription = null,
                                        tint = if (!isGridView) accentBlue else customTheme.textSecondary
                                    )
                                },
                                trailingIcon = if (!isGridView) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = accentBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    isGridView = false
                                    onToggleGridView(false)
                                    sortMenuExpanded = false
                                },
                                modifier = Modifier.testTag("favorites_layout_list")
                            )

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "عرض الشبكة",
                                        color = if (isGridView) accentBlue else customTheme.textPrimary,
                                        fontWeight = if (isGridView) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.GridView,
                                        contentDescription = null,
                                        tint = if (isGridView) accentBlue else customTheme.textSecondary
                                    )
                                },
                                trailingIcon = if (isGridView) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = accentBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    isGridView = true
                                    onToggleGridView(true)
                                    sortMenuExpanded = false
                                },
                                modifier = Modifier.testTag("favorites_layout_grid")
                            )

                            HorizontalDivider(color = customTheme.border.copy(alpha = 0.65f))

                            FavoritesSortOrder.entries.forEach { order ->
                                val selected = sortOrder == order
                                val tag = if (order == FavoritesSortOrder.NEWEST) {
                                    "favorites_sort_newest"
                                } else {
                                    "favorites_sort_oldest"
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = order.titleArabic,
                                            color = if (selected) accentBlue else customTheme.textPrimary,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = accentBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        sortOrder = order
                                        onSortOrderChange(order == FavoritesSortOrder.NEWEST)
                                        sortMenuExpanded = false
                                    },
                                    modifier = Modifier.testTag(tag)
                                )
                            }
                        }
                    }

                    // Disliked Videos Button directly beside Sort
                    OutlinedButton(
                        onClick = onOpenDisliked,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.9.dp, YouTubeRed.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("favorites_disliked_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.HeartBroken,
                            contentDescription = "الفيديوهات التي لم تعجبني",
                            tint = YouTubeRed,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "لم تعجبني ($dislikedCount)",
                            color = customTheme.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (isModal) {
            headerContent()
        } else {
            CollapsibleTopChrome(
                collapsePx = topHeaderCollapsePx,
                onMeasuredHeightPx = onTopHeaderHeightMeasured,
                forceHidden = !isTopChromeVisible
            ) {
                headerContent()
            }
        }

        if (displayedFavorites.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = customTheme.textSecondary,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "قائمة المفضلة فارغة",
                        color = customTheme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "اضغط على أيقونة القلب في أي فيديو أو مقطع لإضافته إلى قائمتك المفضلة هنا والوصول إليه بسرعة.",
                        color = customTheme.textSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onExploreSongs,
                        colors = ButtonDefaults.buttonColors(containerColor = accentBlue),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("استكشاف المقاطع الآن", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (isGridView) {
            val favGridState = rememberLazyGridState()
            AutoLoadMoreOnScrollEffect(
                gridState = favGridState,
                itemCount = progressiveFavorites.size,
                hasMore = displayedFavorites.isNotEmpty(),
                resetKey = Pair(sortOrder, isGridView),
                onLoadMore = {
                    visibleCount += 25
                    onLoadMore()
                }
            )
            LazyVerticalGrid(
                state = favGridState,
                columns = GridCells.Fixed(2),
                flingBehavior = rememberSmoothFlingBehavior(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = if (isModal) 16.dp else 90.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("favorites_grid")
            ) {
                gridItems(
                    items = progressiveFavorites,
                    key = { it.id },
                    contentType = { "favorite_grid_song" }
                ) { song ->
                    ProgressiveRevealBox {
                    var showGridMenu by remember { mutableStateOf(false) }
                    Box {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { onSongClick(song) },
                                    onLongClick = { showGridMenu = true }
                                )
                                .testTag("favorite_grid_card_${song.id}"),
                            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.6.dp, customTheme.border)
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .background(Color(0xFF1A1A1A)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    RealMediaThumbnail(
                                        uriString = RahmaCatalog.resolvedThumbnailUrl(song) ?: song.externalUrl,
                                        localFilePath = song.localFilePath,
                                        thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                                        youtubeVideoId = song.youtubeVideoId,
                                        mediaType = song.mediaType,
                                        contentDescription = song.arabicTitle,
                                        targetWidthDp = 240,
                                        targetHeightDp = 135,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x99000000)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "تشغيل",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    val resolvedFavGridDuration = rememberResolvedVideoDuration(
                                        uriString = song.resolvedStreamUrl ?: song.externalUrl,
                                        localFilePath = song.localFilePath,
                                        initialDurationMs = song.durationSeconds * 1000L,
                                        initialFormatted = song.durationFormatted
                                    )
                                    val favThumbRelDate = remember(song.publishDate, song.releaseYear) {
                                        RahmaCatalog.formatRelativePublishTime(
                                            rawDate = song.publishDate,
                                            fallbackYear = song.releaseYear
                                        )
                                    }
                                    VideoDurationAndAgeBadge(
                                        durationLabel = resolvedFavGridDuration,
                                        publishAgeLabel = favThumbRelDate,
                                        compact = true,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(5.dp)
                                    )
                                }
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = song.arabicTitle,
                                        color = customTheme.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 15.sp
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    val favRelDate = RahmaCatalog.formatRelativePublishTime(
                                        rawDate = song.publishDate,
                                        fallbackYear = song.releaseYear
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            RahmaCatalog.displayChannelName(song).takeIf { it.isNotBlank() },
                                            favRelDate.takeIf { it.isNotBlank() }
                                        ).joinToString(" • "),
                                        color = customTheme.textSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = showGridMenu,
                            onDismissRequest = { showGridMenu = false },
                            modifier = Modifier
                                .background(customTheme.surface)
                                .testTag("favorite_grid_options_menu_${song.id}")
                        ) {
                            DropdownMenuItem(
                                text = { Text("تشغيل", color = customTheme.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = accentBlue)
                                },
                                onClick = {
                                    showGridMenu = false
                                    onSongClick(song)
                                },
                                modifier = Modifier.testTag("favorite_grid_option_play_${song.id}")
                            )
                            DropdownMenuItem(
                                text = { Text("تنزيل المقطع", color = customTheme.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Default.Download, contentDescription = null, tint = accentBlue)
                                },
                                onClick = {
                                    showGridMenu = false
                                    onDownloadClick(song)
                                },
                                modifier = Modifier.testTag("favorite_grid_option_download_${song.id}")
                            )
                            DropdownMenuItem(
                                text = { Text("مشاركة", color = customTheme.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Default.Share, contentDescription = null, tint = customTheme.textSecondary)
                                },
                                onClick = {
                                    showGridMenu = false
                                    ShareHelper.shareSong(context, song)
                                },
                                modifier = Modifier.testTag("favorite_grid_option_share_${song.id}")
                            )
                            DropdownMenuItem(
                                text = { Text("إزالة من المفضلة", color = YouTubeRed) },
                                leadingIcon = {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = YouTubeRed)
                                },
                                onClick = {
                                    showGridMenu = false
                                    onRemoveFavorite(song)
                                },
                                modifier = Modifier.testTag("favorite_grid_option_remove_${song.id}")
                            )
                        }
                    }
                    }
                }

                item(span = { GridItemSpan(2) }, key = "favorites_grid_load_more") {
                    AutoLoadMoreMisterFooter(
                        testTag = "favorites_load_more_button",
                        accentColor = accentBlue,
                        onLoadMore = {
                            visibleCount += 25
                            onLoadMore()
                        }
                    )
                }
            }
        } else {
            val favListState = rememberLazyListState()
            AutoLoadMoreOnScrollEffect(
                listState = favListState,
                itemCount = progressiveFavorites.size,
                hasMore = displayedFavorites.isNotEmpty(),
                resetKey = Pair(sortOrder, isGridView),
                onLoadMore = {
                    visibleCount += 25
                    onLoadMore()
                }
            )
            LazyColumn(
                state = favListState,
                flingBehavior = rememberSmoothFlingBehavior(),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("favorites_list")
            ) {
                items(
                    items = progressiveFavorites,
                    key = { it.id },
                    contentType = { "favorite_song" }
                ) { song ->
                    ProgressiveRevealBox {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .clickable { onSongClick(song) }
                            .testTag("favorite_item_card_${song.id}"),
                        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val resolvedFavListDuration = rememberResolvedVideoDuration(
                                uriString = song.resolvedStreamUrl ?: song.externalUrl,
                                localFilePath = song.localFilePath,
                                initialDurationMs = song.durationSeconds * 1000L,
                                initialFormatted = song.durationFormatted
                            )
                            val favListRelDate = remember(song.publishDate, song.releaseYear) {
                                RahmaCatalog.formatRelativePublishTime(
                                    rawDate = song.publishDate,
                                    fallbackYear = song.releaseYear
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(92.dp, 54.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF222222))
                            ) {
                                RealMediaThumbnail(
                                    uriString = RahmaCatalog.resolvedThumbnailUrl(song) ?: song.externalUrl,
                                    localFilePath = song.localFilePath,
                                    thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                                    youtubeVideoId = song.youtubeVideoId,
                                    mediaType = song.mediaType,
                                    contentDescription = song.arabicTitle,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "تشغيل",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .align(Alignment.Center)
                                )
                                VideoDurationAndAgeBadge(
                                    durationLabel = resolvedFavListDuration,
                                    publishAgeLabel = favListRelDate,
                                    compact = true,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(2.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.arabicTitle,
                                    color = customTheme.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = listOfNotNull(
                                        RahmaCatalog.displayChannelName(song).takeIf { it.isNotBlank() },
                                        resolvedFavListDuration,
                                        favListRelDate.takeIf { it.isNotBlank() },
                                        song.viewsCount.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
                                    color = customTheme.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Share Action
                            IconButton(
                                onClick = { ShareHelper.shareSong(context, song) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "مشاركة",
                                    tint = customTheme.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Remove Favorite
                            IconButton(
                                onClick = { onRemoveFavorite(song) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("remove_favorite_${song.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "إزالة من المفضلة",
                                    tint = YouTubeRed,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    }
                }

                item(key = "favorites_load_more") {
                    AutoLoadMoreMisterFooter(
                        testTag = "favorites_load_more_button",
                        accentColor = accentBlue,
                        onLoadMore = {
                            visibleCount += 25
                            onLoadMore()
                        }
                    )
                }

                if (!isModal) {
                    item {
                        Spacer(modifier = Modifier.height(90.dp))
                    }
                }
            }
        }
        }
    }
}
