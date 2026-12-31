package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RahmaCatalog
import com.example.data.cache.AppCacheManager
import com.example.data.local.RealMediaThumbnail
import com.example.model.ArtistMode
import com.example.model.RahmaReel
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.SongSortOption
import com.example.ui.components.AutoLoadMoreMisterFooter
import com.example.ui.components.AutoLoadMoreOnScrollEffect
import com.example.ui.components.CategoryChips
import com.example.ui.components.CollapsibleTopChrome
import com.example.ui.components.GridVideoCard
import com.example.ui.components.MisterModernLoadingIndicator
import com.example.ui.components.ProgressiveRevealBox
import com.example.ui.components.SearchHistoryDropdown
import com.example.ui.components.VideoCard
import com.example.ui.components.rememberProgressiveVisibleCount
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    allSongs: List<Song>,
    featuredSongs: List<Song> = emptyList(),
    songs: List<Song>,
    reels: List<RahmaReel>,
    isLoadingFeed: Boolean,
    selectedCategory: SongCategory,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    activeDownloadSongId: String?,
    activeDownloadTitle: String? = null,
    activeDownloadProgress: Int,
    searchQuery: String = "",
    searchHistory: List<String> = emptyList(),
    isSearchingOnline: Boolean = false,
    isLoadingMoreChannel: Boolean = false,
    hasMoreChannelMedia: Boolean = true,
    isGridView: Boolean = false,
    onToggleGridView: () -> Unit = {},
    hideCategoriesBar: Boolean = true,
    hiddenCategories: Set<SongCategory> = emptySet(),
    artistMode: ArtistMode = ArtistMode.NEUTRAL,
    onSearchQueryChange: (String) -> Unit = {},
    onTriggerSmartSearch: (String) -> Unit = {},
    onSelectSearchHistoryQuery: (String) -> Unit = onTriggerSmartSearch,
    onDeleteSearchHistoryItem: (String) -> Unit = {},
    onClearSearchHistory: () -> Unit = {},
    onCategorySelected: (SongCategory) -> Unit,
    selectedBasimTopic: com.example.model.BasimSuggestionTopic? = null,
    onBasimTopicSelected: (com.example.model.BasimSuggestionTopic?) -> Unit = {},
    onSongClick: (Song) -> Unit,
    onOpenShort: (Song) -> Unit = onSongClick,
    onFavoriteToggle: (Song) -> Unit,
    dislikedIds: Set<String> = emptySet(),
    onDislikeSong: (Song) -> Unit = {},
    onToggleFeatured: (Song) -> Unit = {},
    onDownloadClick: (Song) -> Unit,
    onEditVideo: ((Song) -> Unit)? = null,
    onConvertToMp3: ((Song) -> Unit)? = null,
    onOpenExternalUrl: (String) -> Unit = {},
    onOpenChannel: (String, String, String) -> Unit = { _, _, _ -> },
    onRefreshFeed: () -> Unit = {},
    onLoadMoreChannel: () -> Unit = {},
    onOpenShorts: () -> Unit = {},
    onOpenReel: (RahmaReel) -> Unit = { onOpenShorts() },
    sortOption: SongSortOption = SongSortOption.DEFAULT,
    onSortOptionSelected: (SongSortOption) -> Unit = {},
    showShortClipsInHome: Boolean = false,
    onToggleShowShortClipsInHome: () -> Unit = {},
    showReelsInHome: Boolean = false,
    isTopChromeVisible: Boolean = true,
    topHeaderCollapsePx: () -> Float = { 0f },
    onTopHeaderHeightMeasured: (Float) -> Unit = {},
    onReachTop: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    gridState: LazyGridState = rememberLazyGridState(),
    showUsageHint: Boolean = false,
    onDismissUsageHint: () -> Unit = {},
    isOffline: Boolean = false,
    onGoToLibrary: () -> Unit = {},
    onGoToLocalFiles: () -> Unit = {},
    highlightedLastPlayedSongId: String? = null,
    highlightedLastPlayedVideoId: String? = null,
    hasResumeLastVideo: Boolean = false,
    hasMiniPlayerVisible: Boolean = false,
    onResumeLastPlayedVideo: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val accentBlue = customTheme.artistAccent
    val basimMode = artistMode == ArtistMode.BASIM_KARBALAI
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val pullRefreshState = rememberPullToRefreshState()
    var isPullRefreshing by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            AppCacheManager.cancelScopeWork("home")
        }
    }

    val openMediaItem: (Song) -> Unit = { clickedSong ->
        if (clickedSong.isShort) {
            onOpenShort(clickedSong)
        } else {
            onSongClick(clickedSong)
        }
    }

    LaunchedEffect(searchQuery.trim()) {
        if (searchQuery.isNotBlank()) {
            listState.scrollToItem(0)
            gridState.scrollToItem(0)
        }
    }

    var hasInitializedFilterScroll by remember { mutableStateOf(false) }
    LaunchedEffect(sortOption, selectedCategory, selectedBasimTopic, showShortClipsInHome, isGridView) {
        if (!hasInitializedFilterScroll) {
            hasInitializedFilterScroll = true
            return@LaunchedEffect
        }
        listState.scrollToItem(0)
        gridState.scrollToItem(0)
    }

    // Strict viewport-only thumbnail warming; Load More triggers cleanly on explicit button press
    LaunchedEffect(songs, isGridView) {
        if (songs.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            if (isGridView) {
                val info = gridState.layoutInfo.visibleItemsInfo
                (info.firstOrNull()?.index ?: 0) to (info.lastOrNull()?.index ?: 0)
            } else {
                val info = listState.layoutInfo.visibleItemsInfo
                (info.firstOrNull()?.index ?: 0) to (info.lastOrNull()?.index ?: 0)
            }
        }.collect { (firstVisible, lastVisible) ->
            val safeStart = firstVisible.coerceIn(0, songs.lastIndex)
            val safeEnd = lastVisible.coerceIn(safeStart, (safeStart + 6).coerceAtMost(songs.lastIndex))
            val visibleWindow = songs.subList(safeStart, safeEnd + 1)
            if (visibleWindow.isNotEmpty()) {
                AppCacheManager.preloadSongsThumbnails(
                    context = context,
                    songs = visibleWindow,
                    maxItems = visibleWindow.size,
                    scope = "home"
                )
            }
        }
    }

    var sawLoadingWhileEmpty by remember { mutableStateOf(isLoadingFeed) }
    var isHoldingLoadingBeforeRetry by remember { mutableStateOf(false) }

    LaunchedEffect(isLoadingFeed, songs.isEmpty(), isOffline, searchQuery) {
        if (isOffline || songs.isNotEmpty() || searchQuery.isNotBlank()) {
            isHoldingLoadingBeforeRetry = false
        } else if (isLoadingFeed) {
            sawLoadingWhileEmpty = true
            isHoldingLoadingBeforeRetry = true
        } else if (sawLoadingWhileEmpty) {
            isHoldingLoadingBeforeRetry = true
            delay(3_500L)
            isHoldingLoadingBeforeRetry = false
        }
    }

    LaunchedEffect(isPullRefreshing, isLoadingFeed) {
        if (isPullRefreshing && !isLoadingFeed) {
            delay(250)
            isPullRefreshing = false
        }
    }

    LaunchedEffect(isGridView, listState, gridState) {
        var wasScrolledAway = false
        snapshotFlow {
            if (isGridView) {
                gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
            } else {
                listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            }
        }.collect { isAtTop ->
            if (!isAtTop) {
                wasScrolledAway = true
            } else if (wasScrolledAway) {
                wasScrolledAway = false
                onReachTop()
            }
        }
    }

    val isSongLastPlayedHighlighted: (Song) -> Boolean = { candidate ->
        val matchById = !highlightedLastPlayedSongId.isNullOrBlank() && candidate.id == highlightedLastPlayedSongId
        val matchByYt = !highlightedLastPlayedVideoId.isNullOrBlank() &&
            candidate.youtubeVideoId.isNotBlank() &&
            candidate.youtubeVideoId == highlightedLastPlayedVideoId
        matchById || matchByYt
    }

    Box(modifier = modifier.fillMaxSize()) {
    PullToRefreshBox(
        isRefreshing = isPullRefreshing,
        onRefresh = {
            isPullRefreshing = true
            onRefreshFeed()
        },
        state = pullRefreshState,
        modifier = Modifier
            .fillMaxSize()
            .background(customTheme.background)
            .testTag("home_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(customTheme.background)
        ) {
            CollapsibleTopChrome(
                collapsePx = topHeaderCollapsePx,
                onMeasuredHeightPx = onTopHeaderHeightMeasured,
                forceHidden = isOffline || hideCategoriesBar || !isTopChromeVisible
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Sort Button placed immediately BEFORE "الكل" chip beside CategoryChips (controlled via Settings)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(customTheme.background)
                            .padding(start = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_sort_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(customTheme.surfaceVariant)
                                        .border(0.8.dp, accentBlue.copy(alpha = 0.65f), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sort,
                                        contentDescription = "فرز: ${sortOption.displayName}",
                                        tint = accentBlue,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = customTheme.surface
                            ) {
                                SongSortOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (sortOption == option) "✓ ${option.displayName}" else option.displayName,
                                                fontWeight = if (sortOption == option) FontWeight.Bold else FontWeight.Normal,
                                                color = if (sortOption == option) accentBlue else customTheme.textPrimary
                                            )
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            onSortOptionSelected(option)
                                        },
                                        modifier = Modifier.testTag("sort_option_${option.name.lowercase()}")
                                    )
                                }
                                HorizontalDivider(
                                    color = customTheme.border,
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (showShortClipsInHome) {
                                                "✓ إظهار المقاطع القصيرة (الريلز)"
                                            } else {
                                                "إظهار المقاطع القصيرة (الريلز)"
                                            },
                                            fontWeight = if (showShortClipsInHome) FontWeight.Bold else FontWeight.Normal,
                                            color = if (showShortClipsInHome) accentBlue else customTheme.textPrimary
                                        )
                                    },
                                    onClick = {
                                        showSortMenu = false
                                        onToggleShowShortClipsInHome()
                                    },
                                    modifier = Modifier.testTag("sort_option_toggle_shorts")
                                )
                                HorizontalDivider(
                                    color = customTheme.border,
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                                contentDescription = null,
                                                tint = accentBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (isGridView) "عرض القائمة" else "عرض الشبكة",
                                                fontWeight = FontWeight.Bold,
                                                color = customTheme.textPrimary
                                            )
                                        }
                                    },
                                    onClick = {
                                        showSortMenu = false
                                        onToggleGridView()
                                    },
                                    modifier = Modifier.testTag("view_type_toggle_button")
                                )
                            }
                        }

                        CategoryChips(
                            selectedCategory = selectedCategory,
                            onCategorySelected = onCategorySelected,
                            hideBar = hideCategoriesBar,
                            hiddenCategories = hiddenCategories,
                            basimMode = basimMode,
                            selectedBasimTopic = selectedBasimTopic,
                            onBasimTopicSelected = onBasimTopicSelected,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            com.example.ui.components.FeatureHintBanner(
                hint = com.example.ui.components.UsageHintType.HOME_MODES_AND_SHORTCUTS,
                visible = showUsageHint && !isOffline,
                customTheme = customTheme,
                onDismiss = onDismissUsageHint,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )

            // Active download progress banner is intentionally hidden on the main interface;
            // progress is shown cleanly inside the player download ring and the Downloads tab.
            val _ignoredActiveDownload = activeDownloadSongId to (activeDownloadTitle to activeDownloadProgress)

            if (isOffline) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    OfflineStatusSection(
                        compactBanner = false,
                        accentBlue = accentBlue,
                        onRefresh = onRefreshFeed,
                        onGoToLibrary = onGoToLibrary,
                        onGoToLocalFiles = onGoToLocalFiles
                    )
                }
            } else if (songs.isEmpty() && (isLoadingFeed || (isHoldingLoadingBeforeRetry && searchQuery.isBlank()))) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    com.example.ui.components.HomeFeedShimmerSkeleton(
                        isGridView = isGridView,
                        showTopChips = hideCategoriesBar || searchQuery.isBlank(),
                        showFeaturedBanner = searchQuery.isBlank(),
                        accentColor = accentBlue,
                        modifier = Modifier.fillMaxSize()
                    )
                    com.example.ui.components.FloatingMisterLoaderOverlay(
                        accentColor = accentBlue,
                        testTag = "home_loading_indicator",
                        indicatorSize = 96.dp
                    )
                }
            } else if (songs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.SearchOff,
                            contentDescription = null,
                            tint = customTheme.textSecondary,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        val isBlockedBasimSongQuery = basimMode && searchQuery.isNotBlank() && RahmaCatalog.isSongSearchQuery(searchQuery)
                        Text(
                            text = when {
                                isBlockedBasimSongQuery -> "وضع باسم الكربلائي: لا تُعرض الأغاني أبداً حتى بالبحث"
                                searchQuery.isNotBlank() -> "لا توجد نتائج مطابقة لهذا البحث"
                                else -> "لا توجد مقاطع في هذا القسم بعد"
                            },
                            color = customTheme.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isBlockedBasimSongQuery) {
                                "الاقتراحات والبحث متاحة فقط لـ: لطميات، قصائد، مجالس، أدعية، أناشيد، رواديد."
                            } else {
                                "يمكنك إعادة التحديث أو اختيار فئة أخرى."
                            },
                            color = customTheme.textSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onRefreshFeed,
                                colors = ButtonDefaults.buttonColors(containerColor = accentBlue),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("home_refresh_list_button")
                            ) {
                                Text("إعادة التحديث", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            if (searchQuery.isNotBlank()) {
                                Button(
                                    onClick = { onSearchQueryChange("") },
                                    colors = ButtonDefaults.buttonColors(containerColor = customTheme.surfaceVariant),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("عرض الكل", color = accentBlue, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else if (isGridView) {
                val smoothFling = com.example.ui.components.rememberSmoothFlingBehavior()
                val revealedSongsCount = rememberProgressiveVisibleCount(
                    totalCount = songs.size,
                    resetKey = Triple(selectedCategory, searchQuery.trim(), isGridView)
                )
                val progressiveSongs = remember(songs, revealedSongsCount) {
                    songs.take(revealedSongsCount)
                }
                AutoLoadMoreOnScrollEffect(
                    gridState = gridState,
                    itemCount = songs.size,
                    isLoading = isLoadingMoreChannel,
                    hasMore = !isOffline && hasMoreChannelMedia && songs.isNotEmpty(),
                    resetKey = Triple(selectedCategory, searchQuery.trim(), isGridView),
                    onLoadMore = onLoadMoreChannel
                )
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columnCount = if (maxWidth >= 600.dp) 3 else 2
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columnCount),
                        flingBehavior = smoothFling,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_video_grid")
                    ) {
                        if (isOffline) {
                            item(key = "home_offline_grid_banner", span = { GridItemSpan(columnCount) }) {
                                OfflineStatusSection(
                                    compactBanner = true,
                                    accentBlue = accentBlue,
                                    onRefresh = onRefreshFeed,
                                    onGoToLibrary = onGoToLibrary,
                                    onGoToLocalFiles = onGoToLocalFiles
                                )
                            }
                        }
                        if (searchQuery.isNotBlank()) {
                            item(span = { GridItemSpan(columnCount) }) {
                                SearchResultsTopHeader(
                                    query = searchQuery.trim(),
                                    resultCount = songs.size,
                                    onClear = { onSearchQueryChange("") }
                                )
                            }
                        }

                        if (!basimMode && featuredSongs.isNotEmpty() && searchQuery.isBlank() && selectedCategory != SongCategory.FEATURED) {
                            item(span = { GridItemSpan(columnCount) }) {
                                FeaturedShelfSection(
                                    featuredSongs = featuredSongs,
                                    onSongClick = openMediaItem,
                                    onToggleFeatured = onToggleFeatured,
                                    onShowAllFeatured = { onCategorySelected(SongCategory.FEATURED) }
                                )
                            }
                        }

                        if (showReelsInHome && reels.isNotEmpty() && searchQuery.isBlank()) {
                            item(span = { GridItemSpan(columnCount) }) {
                                ReelsShelfSection(
                                    reels = reels,
                                    artistMode = artistMode,
                                    onOpenShorts = onOpenShorts,
                                    onOpenReel = onOpenReel
                                )
                            }
                        }

                        items(
                            items = progressiveSongs,
                            key = { it.id },
                            contentType = { "grid_video_card" }
                        ) { song ->
                            ProgressiveRevealBox {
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
                                    onConvertToMp3 = onConvertToMp3,
                                    isHighlightedLastPlayed = isSongLastPlayedHighlighted(song)
                                )
                            }
                        }

                        if (!isOffline && hasMoreChannelMedia && songs.isNotEmpty()) {
                            item(
                                key = "home_load_more_footer",
                                span = { GridItemSpan(columnCount) }
                            ) {
                                LoadMoreFooter(
                                    isLoadingMoreChannel = isLoadingMoreChannel,
                                    onLoadMoreChannel = onLoadMoreChannel
                                )
                            }
                        }

                        item(
                            key = "home_bottom_spacer",
                            span = { GridItemSpan(columnCount) }
                        ) {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            } else {
                val smoothFling = com.example.ui.components.rememberSmoothFlingBehavior()
                val revealedSongsCount = rememberProgressiveVisibleCount(
                    totalCount = songs.size,
                    resetKey = Triple(selectedCategory, searchQuery.trim(), isGridView)
                )
                val progressiveSongs = remember(songs, revealedSongsCount) {
                    songs.take(revealedSongsCount)
                }
                AutoLoadMoreOnScrollEffect(
                    listState = listState,
                    itemCount = songs.size,
                    isLoading = isLoadingMoreChannel,
                    hasMore = !isOffline && hasMoreChannelMedia && songs.isNotEmpty(),
                    resetKey = Triple(selectedCategory, searchQuery.trim(), isGridView),
                    onLoadMore = onLoadMoreChannel
                )
                LazyColumn(
                    state = listState,
                    flingBehavior = smoothFling,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("home_video_feed")
                ) {
                    if (isOffline) {
                        item(key = "home_offline_list_banner") {
                            OfflineStatusSection(
                                compactBanner = true,
                                accentBlue = accentBlue,
                                onRefresh = onRefreshFeed,
                                onGoToLibrary = onGoToLibrary,
                                onGoToLocalFiles = onGoToLocalFiles
                            )
                        }
                    }

                    if (searchQuery.isNotBlank()) {
                        item {
                            SearchResultsTopHeader(
                                query = searchQuery.trim(),
                                resultCount = songs.size,
                                onClear = { onSearchQueryChange("") }
                            )
                        }
                    }

                    if (!basimMode && featuredSongs.isNotEmpty() && searchQuery.isBlank() && selectedCategory != SongCategory.FEATURED) {
                        item {
                            FeaturedShelfSection(
                                featuredSongs = featuredSongs,
                                onSongClick = openMediaItem,
                                onToggleFeatured = onToggleFeatured,
                                onShowAllFeatured = { onCategorySelected(SongCategory.FEATURED) }
                            )
                        }
                    }

                    if (showReelsInHome && reels.isNotEmpty() && searchQuery.isBlank()) {
                        item {
                            ReelsShelfSection(
                                reels = reels,
                                artistMode = artistMode,
                                onOpenShorts = onOpenShorts,
                                onOpenReel = onOpenReel
                            )
                        }
                    }

                    items(
                        items = progressiveSongs,
                        key = { it.id },
                        contentType = { "video_card" }
                    ) { song ->
                        ProgressiveRevealBox {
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
                                onConvertToMp3 = onConvertToMp3,
                                isHighlightedLastPlayed = isSongLastPlayedHighlighted(song)
                            )
                        }
                    }

                    if (!isOffline && hasMoreChannelMedia && songs.isNotEmpty()) {
                        item(key = "home_load_more_footer") {
                            LoadMoreFooter(
                                isLoadingMoreChannel = isLoadingMoreChannel,
                                onLoadMoreChannel = onLoadMoreChannel
                            )
                        }
                    }

                    item(key = "home_bottom_spacer") {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }
    }

        if (hasResumeLastVideo) {
            SmallFloatingActionButton(
                onClick = onResumeLastPlayedVideo,
                shape = CircleShape,
                containerColor = accentBlue,
                contentColor = Color.White,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 6.dp,
                    pressedElevation = 10.dp
                ),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = if (hasMiniPlayerVisible) 24.dp else 18.dp)
                    .size(48.dp)
                    .testTag("home_resume_last_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "تشغيل آخر فيديو",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun OfflineStatusSection(
    compactBanner: Boolean,
    accentBlue: Color,
    onRefresh: () -> Unit,
    onGoToLibrary: () -> Unit,
    onGoToLocalFiles: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    Surface(
        color = customTheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.8.dp, customTheme.border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (compactBanner) 10.dp else 8.dp,
                vertical = if (compactBanner) 6.dp else 12.dp
            )
            .testTag("home_offline_card")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = if (compactBanner) 14.dp else 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accentBlue.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.WifiOff,
                    contentDescription = "لا يوجد اتصال بالإنترنت",
                    tint = accentBlue,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "لا يوجد اتصال بالإنترنت",
                color = customTheme.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = onGoToLibrary,
                    colors = ButtonDefaults.buttonColors(containerColor = accentBlue),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("offline_library_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "الدخول إلى التنزيلات",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onGoToLocalFiles,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("offline_local_files_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = accentBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "الدخول إلى الملفات المحلية",
                        color = customTheme.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onRefresh,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.9.dp, customTheme.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("offline_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = accentBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "تحديث",
                        color = customTheme.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedShelfSection(
    featuredSongs: List<Song>,
    onSongClick: (Song) -> Unit,
    onToggleFeatured: (Song) -> Unit,
    onShowAllFeatured: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentBlue = if (customTheme.isDark) SkyBlueLight else SkyBlue
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp)
            .testTag("featured_songs_shelf")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentBlue.copy(alpha = 0.16f))
                        .border(0.8.dp, accentBlue, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = accentBlue,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "مقاطع مميزة (${featuredSongs.size})",
                    color = customTheme.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "عرض الكل ←",
                color = accentBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onShowAllFeatured() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("featured_show_all_button")
            )
        }

        val revealedFeaturedCount = rememberProgressiveVisibleCount(
            totalCount = featuredSongs.size,
            resetKey = featuredSongs.firstOrNull()?.id
        )
        val progressiveFeatured = remember(featuredSongs, revealedFeaturedCount) {
            featuredSongs.take(revealedFeaturedCount)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(progressiveFeatured, key = { idx, it -> "feat_${it.id}_$idx" }) { _, featSong ->
                ProgressiveRevealBox {
                    Card(
                        modifier = Modifier
                            .width(204.dp)
                            .height(142.dp)
                            .clickable { onSongClick(featSong) }
                            .testTag("featured_card_${featSong.id}"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                        border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.55f))
                    ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        RealMediaThumbnail(
                            uriString = RahmaCatalog.resolvedThumbnailUrl(featSong) ?: featSong.externalUrl,
                            localFilePath = featSong.localFilePath,
                            thumbnailLocalPath = featSong.thumbnailLocalPath.takeIf { it.isNotBlank() },
                            youtubeVideoId = featSong.youtubeVideoId,
                            mediaType = featSong.mediaType,
                            contentDescription = featSong.arabicTitle,
                            targetWidthDp = 204,
                            targetHeightDp = 142,
                            modifier = Modifier.fillMaxSize()
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0x33000000),
                                            Color(0x44000000),
                                            Color(0xDD0B090A)
                                        )
                                    )
                                )
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xCC0D1B2A))
                                .clickable { onToggleFeatured(featSong) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "إزالة من المميزة",
                                    tint = YouTubeGold,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "مميزة",
                                    color = YouTubeGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(SkyBlue.copy(alpha = 0.92f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "تشغيل",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 10.dp, bottom = 10.dp, end = 54.dp)
                        ) {
                            Text(
                                text = featSong.arabicTitle,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val featRelDate = RahmaCatalog.formatRelativePublishTime(
                                rawDate = featSong.publishDate,
                                fallbackYear = featSong.releaseYear
                            )
                            Text(
                                text = listOfNotNull(
                                    RahmaCatalog.displayChannelName(featSong),
                                    featRelDate.takeIf { it.isNotBlank() }
                                ).joinToString(" • "),
                                color = SkyBlueLight,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (featSong.isCountdownPremierePending) {
                            com.example.ui.components.PremiereCardBadge(
                                premiereStartTimeMs = featSong.premiereStartTimeMs,
                                compact = true,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            )
                        } else {
                            val featDur = com.example.ui.components.rememberResolvedVideoDuration(
                                uriString = featSong.resolvedStreamUrl ?: featSong.externalUrl,
                                localFilePath = featSong.localFilePath,
                                initialDurationMs = featSong.durationSeconds.toLong() * 1000L,
                                initialFormatted = featSong.durationFormatted
                            )
                            val featBadgeAge = RahmaCatalog.formatRelativePublishTime(
                                rawDate = featSong.publishDate,
                                fallbackYear = featSong.releaseYear
                            )
                            com.example.ui.components.VideoDurationAndAgeBadge(
                                durationLabel = featDur,
                                publishAgeLabel = featBadgeAge,
                                compact = true,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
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
private fun ReelsShelfSection(
    reels: List<RahmaReel>,
    artistMode: ArtistMode = ArtistMode.NEUTRAL,
    onOpenShorts: () -> Unit,
    onOpenReel: (RahmaReel) -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentBlue = if (customTheme.isDark) SkyBlueLight else SkyBlue
    val headerLabel = if (artistMode == ArtistMode.NEUTRAL) {
        "شورتس الرائجة"
    } else {
        "شورتس الرائجة • ${artistMode.titleArabic}"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp)
            .testTag("home_reels_shelf")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = headerLabel,
                    color = customTheme.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("home_reels_header_text")
                )
            }
            Text(
                text = "فتح المشغل ←",
                color = accentBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onOpenShorts() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }

        val revealedReelsCount = rememberProgressiveVisibleCount(
            totalCount = reels.size,
            resetKey = artistMode
        )
        val progressiveReels = remember(reels, revealedReelsCount) {
            reels.take(revealedReelsCount)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(progressiveReels, key = { idx, it -> "reel_${it.id}_$idx" }) { _, reel ->
                ProgressiveRevealBox {
                    Card(
                        modifier = Modifier
                            .width(135.dp)
                            .height(210.dp)
                            .clickable { onOpenReel(reel) }
                            .testTag("home_reel_card_${reel.id}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                        border = BorderStroke(0.6.dp, customTheme.border)
                    ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val reelThumb = reel.thumbnailUrl?.trim()?.takeIf {
                            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
                        }
                        RealMediaThumbnail(
                            uriString = reelThumb ?: reel.sourceUrl,
                            youtubeVideoId = reel.youtubeVideoId,
                            mediaType = "VIDEO",
                            contentDescription = reel.title,
                            targetWidthDp = 135,
                            targetHeightDp = 210,
                            modifier = Modifier.fillMaxSize()
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0x22000000),
                                            Color.Transparent,
                                            Color(0xDD0F0F0F)
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = reel.title,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 15.sp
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
private fun LoadMoreFooter(
    isLoadingMoreChannel: Boolean,
    onLoadMoreChannel: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentBlue = if (customTheme.isDark) SkyBlueLight else SkyBlue
    AutoLoadMoreMisterFooter(
        testTag = "load_more_channel_button",
        isLoading = isLoadingMoreChannel,
        accentColor = accentBlue,
        onLoadMore = onLoadMoreChannel
    )
}

@Composable
private fun SearchResultsTopHeader(
    query: String,
    resultCount: Int,
    onClear: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentBlue = if (customTheme.isDark) SkyBlueLight else SkyBlue
    Card(
        colors = CardDefaults.cardColors(containerColor = customTheme.surfaceVariant),
        border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("search_results_header")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = accentBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "نتائج البحث ($resultCount)",
                        color = customTheme.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "«$query»",
                        color = accentBlue,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(customTheme.surface)
                    .clickable(onClick = onClear)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("clear_search_results_button")
            ) {
                Text(
                    text = "مسح",
                    color = YouTubeRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
