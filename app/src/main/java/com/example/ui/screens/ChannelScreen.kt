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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.cache.AppCacheManager
import com.example.data.local.RealMediaThumbnail
import com.example.model.ChannelPlaylist
import com.example.model.ChannelVideoLayoutMode
import com.example.model.ChannelVideoSortMode
import com.example.model.Song
import com.example.ui.components.CollapsibleTopChrome
import com.example.ui.components.GridVideoCard
import com.example.ui.components.AutoLoadMoreMisterFooter
import com.example.ui.components.AutoLoadMoreOnScrollEffect
import com.example.ui.components.MisterModernLoadingIndicator
import com.example.ui.components.ProgressiveRevealBox
import com.example.ui.components.PublisherAvatar
import com.example.ui.components.VideoCard
import com.example.ui.components.VideoDurationAndAgeBadge
import com.example.ui.components.rememberProgressiveVisibleCount
import com.example.ui.components.rememberResolvedVideoDuration
import com.example.ui.components.rememberSmoothFlingBehavior
import java.util.Locale
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import com.example.ui.theme.YouTubeRed
import com.example.ui.viewmodel.ChannelUiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelScreen(
    channelState: ChannelUiState,
    savedPlaylistIds: Set<String>,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    dislikedIds: Set<String> = emptySet(),
    isSubscribed: Boolean = false,
    basimMode: Boolean = false,
    isTopChromeVisible: Boolean = true,
    topHeaderCollapsePx: () -> Float = { 0f },
    onTopHeaderHeightMeasured: (Float) -> Unit = {},
    onSelectTab: (Int) -> Unit,
    onToggleSubscribe: () -> Unit,
    onSongClick: (Song) -> Unit,
    onOpenShort: (Song) -> Unit = onSongClick,
    onFavoriteToggle: (Song) -> Unit,
    onDislikeSong: (Song) -> Unit = {},
    onDownloadClick: (Song) -> Unit,
    onEditVideo: ((Song) -> Unit)? = null,
    onConvertToMp3: ((Song) -> Unit)? = null,
    onToggleFeatured: (Song) -> Unit = {},
    onOpenExternalUrl: (String) -> Unit = {},
    onLoadMoreVideos: () -> Unit = {},
    onLoadMoreReels: () -> Unit = {},
    onLoadMorePlaylists: () -> Unit = {},
    onLoadMorePlaylistVideos: () -> Unit = {},
    onChangeVideoSortMode: (ChannelVideoSortMode) -> Unit = {},
    onChangeVideoLayoutMode: (ChannelVideoLayoutMode) -> Unit = {},
    onChangePlaylistSortMode: (ChannelVideoSortMode) -> Unit = {},
    onChangePlaylistLayoutMode: (ChannelVideoLayoutMode) -> Unit = {},
    onRetryLoadChannel: () -> Unit = {},
    onRetryPlaylist: () -> Unit = {},
    onOpenPlaylist: (ChannelPlaylist) -> Unit,
    onClosePlaylistDetail: () -> Unit,
    onPlayPlaylist: (ChannelPlaylist) -> Unit,
    onSavePlaylistToMyPlaylists: (ChannelPlaylist) -> Unit,
    onDownloadPlaylist: (String, List<Song>) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent
    val verifiedBlue = if (customTheme.isDark) SkyBlueLight else SkyBlue

    val activePlaylist = channelState.selectedPlaylist
    if (activePlaylist != null) {
        BackHandler(onBack = onClosePlaylistDetail)
    } else {
        BackHandler(onBack = onBack)
    }

    val channelExternalUrl = if (channelState.isLocalFolderChannel) {
        ""
    } else {
        when {
            channelState.channelId.isNotBlank() -> "https://www.youtube.com/channel/${channelState.channelId}"
            channelState.channelHandle.startsWith("@") -> "https://www.youtube.com/${channelState.channelHandle}"
            else -> ""
        }
    }

    val openMediaItem: (Song) -> Unit = { clickedSong ->
        if (clickedSong.isShort) {
            onOpenShort(clickedSong)
        } else {
            onSongClick(clickedSong)
        }
    }

    val pullRefreshState = rememberPullToRefreshState()
    var isPullRefreshing by remember { mutableStateOf(false) }
    val isActiveLoading = if (activePlaylist != null) {
        channelState.isLoadingPlaylistVideos
    } else {
        channelState.isLoadingChannel
    }

    LaunchedEffect(isPullRefreshing, isActiveLoading) {
        if (isPullRefreshing && !isActiveLoading) {
            delay(350)
            isPullRefreshing = false
        }
    }

    PullToRefreshBox(
        isRefreshing = isPullRefreshing,
        onRefresh = {
            isPullRefreshing = true
            if (activePlaylist != null) {
                onRetryPlaylist()
            } else {
                onRetryLoadChannel()
            }
        },
        state = pullRefreshState,
        modifier = modifier
            .fillMaxSize()
            .background(customTheme.background)
            .testTag("channel_pull_refresh")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(customTheme.background)
                .testTag("channel_screen")
        ) {
        // Top App Channel Navigation Row
        CollapsibleTopChrome(
            collapsePx = topHeaderCollapsePx,
            onMeasuredHeightPx = onTopHeaderHeightMeasured,
            forceHidden = !isTopChromeVisible
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = {
                            if (activePlaylist != null) onClosePlaylistDetail() else onBack()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("channel_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = customTheme.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = activePlaylist?.title ?: channelState.channelTitle.ifBlank { "قناة الناشر" },
                        color = customTheme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (activePlaylist == null && channelState.isOfficial) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "قناة موثقة",
                            tint = verifiedBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (channelExternalUrl.isNotBlank()) {
                    IconButton(
                        onClick = { onOpenExternalUrl(channelExternalUrl) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("channel_external_link_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "فتح القناة في يوتيوب",
                            tint = verifiedBlue
                        )
                    }
                }
            }
        }

        if (activePlaylist != null) {
            ChannelPlaylistDetailContent(
                playlist = activePlaylist,
                videos = channelState.selectedPlaylistVideos,
                isLoading = channelState.isLoadingPlaylistVideos,
                isLoadingMore = channelState.isLoadingMorePlaylistVideos,
                hasMore = !channelState.playlistContinuationToken.isNullOrBlank() &&
                    !channelState.playlistContinuationToken.startsWith("ENDLESS_PL:"),
                sortMode = channelState.playlistSortMode,
                layoutMode = channelState.playlistLayoutMode,
                isSaved = savedPlaylistIds.contains("yt_pl_${activePlaylist.id}"),
                isSaving = channelState.savingPlaylistIds.contains(activePlaylist.id),
                favoriteIds = favoriteIds,
                downloadedIds = downloadedIds,
                dislikedIds = dislikedIds,
                basimMode = basimMode,
                onClosePlaylistDetail = onClosePlaylistDetail,
                onPlayAll = { onPlayPlaylist(activePlaylist) },
                onSaveToggle = { onSavePlaylistToMyPlaylists(activePlaylist) },
                onDownloadAll = {
                    if (channelState.selectedPlaylistVideos.isNotEmpty()) {
                        onDownloadPlaylist(activePlaylist.title, channelState.selectedPlaylistVideos)
                    }
                },
                onSongClick = openMediaItem,
                onFavoriteToggle = onFavoriteToggle,
                onDislikeSong = onDislikeSong,
                onDownloadClick = onDownloadClick,
                onEditVideo = onEditVideo,
                onConvertToMp3 = onConvertToMp3,
                onToggleFeatured = onToggleFeatured,
                onOpenExternalUrl = onOpenExternalUrl,
                onChangeSortMode = onChangePlaylistSortMode,
                onChangeLayoutMode = onChangePlaylistLayoutMode,
                onLoadMore = onLoadMorePlaylistVideos,
                onRetryPlaylist = onRetryPlaylist
            )
            return@Column
        }

        val maxTabIndex = if (channelState.isLocalFolderChannel) 1 else 2
        val currentTabIndex = channelState.selectedChannelTab.coerceIn(0, maxTabIndex)
        val activeListTag = when (currentTabIndex) {
            0 -> "channel_videos_list"
            1 -> "channel_reels_grid"
            else -> "channel_playlists_list"
        }
        val channelListState = rememberLazyListState()
        var hasInitializedChannelSortScroll by remember { mutableStateOf(false) }
        LaunchedEffect(channelState.videoSortMode, channelState.videoLayoutMode) {
            if (!hasInitializedChannelSortScroll) {
                hasInitializedChannelSortScroll = true
                return@LaunchedEffect
            }
            if (currentTabIndex == 0) {
                channelListState.scrollToItem(0)
            }
        }

        val revealedVideosCount = rememberProgressiveVisibleCount(
            totalCount = channelState.videos.size,
            resetKey = Triple(channelState.channelId, channelState.videoSortMode, channelState.videoLayoutMode)
        )
        val progressiveVideos = remember(channelState.videos, revealedVideosCount) {
            channelState.videos.take(revealedVideosCount)
        }
        val revealedReelsCount = rememberProgressiveVisibleCount(
            totalCount = channelState.reels.size,
            resetKey = channelState.channelId
        )
        val progressiveReels = remember(channelState.reels, revealedReelsCount) {
            channelState.reels.take(revealedReelsCount)
        }
        val revealedPlaylistsCount = rememberProgressiveVisibleCount(
            totalCount = channelState.playlists.size,
            resetKey = channelState.channelId
        )
        val progressivePlaylists = remember(channelState.playlists, revealedPlaylistsCount) {
            channelState.playlists.take(revealedPlaylistsCount)
        }

        val activeChannelTabCount = when (currentTabIndex) {
            0 -> channelState.videos.size
            1 -> channelState.reels.size
            else -> channelState.playlists.size
        }
        val activeChannelTabLoading = when (currentTabIndex) {
            0 -> channelState.isLoadingMoreVideos
            1 -> channelState.isLoadingMoreReels
            else -> channelState.isLoadingMorePlaylists
        }
        val activeChannelTabHasMore = when (currentTabIndex) {
            0 -> channelState.videos.isNotEmpty() && !channelState.isLocalFolderChannel
            1 -> channelState.reels.isNotEmpty() && !channelState.isLocalFolderChannel
            else -> channelState.playlists.isNotEmpty()
        }
        AutoLoadMoreOnScrollEffect(
            listState = channelListState,
            itemCount = activeChannelTabCount,
            isLoading = activeChannelTabLoading,
            hasMore = activeChannelTabHasMore,
            resetKey = Triple(channelState.channelId, currentTabIndex, channelState.videoSortMode),
            onLoadMore = {
                when (currentTabIndex) {
                    0 -> onLoadMoreVideos()
                    1 -> onLoadMoreReels()
                    else -> onLoadMorePlaylists()
                }
            }
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val gridColumns = if (maxWidth >= 600.dp) 3 else 2
            val reelsColumns = if (maxWidth >= 600.dp) 4 else 3

            LazyColumn(
                state = channelListState,
                flingBehavior = rememberSmoothFlingBehavior(),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(activeListTag),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
            // Channel Hero Header
            item(key = "channel_hero_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.8.dp, customTheme.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Optional Banner or Rich Accent Strip
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (!channelState.bannerUrl.isNullOrBlank()) 82.dp else 36.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                accentColor.copy(alpha = 0.45f),
                                                customTheme.surfaceVariant,
                                                verifiedBlue.copy(alpha = 0.25f)
                                            )
                                        )
                                    )
                            ) {
                                val bannerUrl = channelState.bannerUrl
                                if (!bannerUrl.isNullOrBlank()) {
                                    val sizedBanner = AppCacheManager.rememberSizedImageModel(
                                        rawUrl = bannerUrl,
                                        widthDp = 420,
                                        heightDp = 120
                                    )
                                    AsyncImage(
                                        model = sizedBanner ?: bannerUrl,
                                        contentDescription = "غلاف القناة",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PublisherAvatar(
                                    avatarUrl = channelState.avatarUrl,
                                    channelName = channelState.channelTitle.ifBlank { "القناة" },
                                    size = 60.dp,
                                    borderColor = accentColor,
                                    borderWidth = 1.8.dp
                                )

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = channelState.channelTitle.ifBlank { "قناة الناشر" },
                                            color = customTheme.textPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (channelState.isOfficial) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Default.Verified,
                                                contentDescription = "قناة موثقة",
                                                tint = verifiedBlue,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    val combinedCount = maxOf(
                                        channelState.totalVideosCount ?: 0,
                                        channelState.videos.size
                                    ) + maxOf(
                                        channelState.totalReelsCount ?: 0,
                                        channelState.reels.size
                                    )
                                    val resolvedHeaderVideoCount = channelState.videosCountText.trim().ifBlank {
                                        if (combinedCount > 0) "${formatCompactArabicNumber(combinedCount)} فيديو" else ""
                                    }

                                    val metaSummary = listOfNotNull(
                                        channelState.channelHandle.takeIf { it.isNotBlank() },
                                        channelState.subscriberCountText.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ")

                                    if (metaSummary.isNotBlank() || (channelState.description.isBlank() && resolvedHeaderVideoCount.isNotBlank())) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (metaSummary.isNotBlank()) {
                                                Text(
                                                    text = metaSummary,
                                                    color = customTheme.textSecondary,
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                            }
                                            if (channelState.description.isBlank() && resolvedHeaderVideoCount.isNotBlank()) {
                                                Text(
                                                    text = "• $resolvedHeaderVideoCount",
                                                    color = accentColor,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.testTag("channel_header_videos_count")
                                                )
                                            }
                                        }
                                    }

                                    if (channelState.description.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (resolvedHeaderVideoCount.isNotBlank()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(accentColor.copy(alpha = 0.14f))
                                                        .border(
                                                            width = 0.6.dp,
                                                            color = accentColor.copy(alpha = 0.4f),
                                                            shape = RoundedCornerShape(8.dp)
                                                        )
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.VideoLibrary,
                                                        contentDescription = null,
                                                        tint = accentColor,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                    Text(
                                                        text = resolvedHeaderVideoCount,
                                                        color = accentColor,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.testTag("channel_header_videos_count")
                                                    )
                                                }
                                            }
                                            Text(
                                                text = channelState.description,
                                                color = customTheme.textSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                if (!channelState.isLocalFolderChannel) {
                                    Spacer(modifier = Modifier.width(8.dp))

                                    Button(
                                        onClick = onToggleSubscribe,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSubscribed) customTheme.surfaceVariant else YouTubeRed
                                        ),
                                        shape = RoundedCornerShape(20.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("channel_subscribe_button")
                                    ) {
                                        Text(
                                            text = if (isSubscribed) "مشترك ✓" else "اشتراك",
                                            color = if (isSubscribed) customTheme.textPrimary else Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Channel Content Tabs: Videos | Reels | Playlists
            item(key = "channel_tabs_row") {
                TabRow(
                    selectedTabIndex = currentTabIndex,
                    containerColor = customTheme.background,
                    contentColor = customTheme.textPrimary,
                    indicator = { tabPositions ->
                        val safeIdx = currentTabIndex.coerceIn(0, (tabPositions.size - 1).coerceAtLeast(0))
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[safeIdx]),
                            color = accentColor
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    val resolvedVideosTabCount = maxOf(channelState.totalVideosCount ?: 0, channelState.videos.size)
                    val resolvedReelsTabCount = maxOf(channelState.totalReelsCount ?: 0, channelState.reels.size)
                    val resolvedPlaylistsTabCount = maxOf(channelState.totalPlaylistsCount ?: 0, channelState.playlists.size)

                    Tab(
                        selected = currentTabIndex == 0,
                        onClick = { onSelectTab(0) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("channel_tab_videos"),
                        text = {
                            ChannelTabLabelWithCount(
                                icon = Icons.Default.VideoLibrary,
                                label = "الفيديوهات",
                                count = resolvedVideosTabCount,
                                selected = currentTabIndex == 0,
                                accentColor = accentColor,
                                secondaryColor = customTheme.textSecondary,
                                countTestTag = "channel_tab_videos_count"
                            )
                        }
                    )

                    Tab(
                        selected = currentTabIndex == 1,
                        onClick = { onSelectTab(1) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("channel_tab_reels"),
                        text = {
                            ChannelTabLabelWithCount(
                                icon = Icons.Default.Whatshot,
                                label = if (channelState.isLocalFolderChannel) "المقاطع القصيرة" else "الريلز",
                                count = resolvedReelsTabCount,
                                selected = currentTabIndex == 1,
                                accentColor = accentColor,
                                secondaryColor = customTheme.textSecondary,
                                countTestTag = "channel_tab_reels_count"
                            )
                        }
                    )

                    if (!channelState.isLocalFolderChannel) {
                        Tab(
                            selected = currentTabIndex == 2,
                            onClick = { onSelectTab(2) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("channel_tab_playlists"),
                            text = {
                                ChannelTabLabelWithCount(
                                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                                    label = "قوائم التشغيل",
                                    count = resolvedPlaylistsTabCount,
                                    selected = currentTabIndex == 2,
                                    accentColor = accentColor,
                                    secondaryColor = customTheme.textSecondary,
                                    countTestTag = "channel_tab_playlists_count"
                                )
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            when (currentTabIndex) {
                0 -> {
                    // TAB 0: PUBLISHER VIDEOS + COMPACT SORT & VIEW MENU
                    item(key = "channel_videos_sort_toolbar") {
                        ChannelSortAndLayoutToolbar(
                            sortMode = channelState.videoSortMode,
                            layoutMode = channelState.videoLayoutMode,
                            accentColor = accentColor,
                            buttonTag = "channel_videos_sort_button",
                            menuTag = "channel_videos_sort_menu",
                            tagPrefix = "channel",
                            onChangeSortMode = onChangeVideoSortMode,
                            onChangeLayoutMode = onChangeVideoLayoutMode
                        )
                    }

                    if (channelState.isLoadingChannel && channelState.videos.isEmpty()) {
                        item(key = "channel_videos_loading") {
                            ChannelLoadingState(text = "جارٍ تحميل فيديوهات القناة...")
                        }
                    } else if (channelState.videos.isEmpty()) {
                        item(key = "channel_videos_empty") {
                            ChannelEmptyState(
                                title = channelState.errorMessage ?: "لا توجد فيديوهات متاحة لهذه القناة",
                                actionLabel = "إعادة المحاولة",
                                onAction = onRetryLoadChannel
                            )
                        }
                    } else if (channelState.videoLayoutMode == ChannelVideoLayoutMode.GRID) {
                        val gridRows = progressiveVideos.chunked(gridColumns)
                        itemsIndexed(
                            items = gridRows,
                            key = { idx, row -> "ch_vid_grid_${row.first().id}_$idx" },
                            contentType = { _, _ -> "channel_video_grid_row" }
                        ) { _, rowItems ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { song ->
                                    Box(modifier = Modifier.weight(1f)) {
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
                                                onEditVideo = onEditVideo,
                                                onConvertToMp3 = onConvertToMp3
                                            )
                                        }
                                    }
                                }
                                repeat(gridColumns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = progressiveVideos,
                            key = { idx, it -> "ch_vid_${it.id}_$idx" },
                            contentType = { _, _ -> "channel_video_card" }
                        ) { _, song ->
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
                                    onEditVideo = onEditVideo,
                                    onConvertToMp3 = onConvertToMp3
                                )
                            }
                        }
                    }

                    if (channelState.videos.isNotEmpty() && !channelState.isLocalFolderChannel) {
                        item(key = "channel_videos_load_more") {
                            ChannelLoadMoreButton(
                                text = "عرض المزيد",
                                isLoading = channelState.isLoadingMoreVideos,
                                accentColor = accentColor,
                                textColor = customTheme.textPrimary,
                                tag = "channel_load_more_videos_button",
                                onClick = onLoadMoreVideos
                            )
                        }
                    }
                }

                1 -> {
                    // TAB 1: ISOLATED CHANNEL REELS / SHORTS IN GRID VIEW
                    if (channelState.isLoadingChannel && channelState.reels.isEmpty()) {
                        item(key = "channel_reels_loading") {
                            ChannelLoadingState(text = "جارٍ تحميل مقاطع الريلز...")
                        }
                    } else if (channelState.reels.isEmpty()) {
                        item(key = "channel_reels_empty") {
                            ChannelEmptyState(
                                title = "لا توجد مقاطع ريلز متاحة لهذه القناة",
                                actionLabel = "تحديث",
                                onAction = onRetryLoadChannel
                            )
                        }
                    } else {
                        val reelRows = progressiveReels.chunked(reelsColumns)
                        itemsIndexed(
                            items = reelRows,
                            key = { idx, row -> "ch_reel_row_${row.first().id}_$idx" },
                            contentType = { _, _ -> "channel_reel_grid_row" }
                        ) { _, rowItems ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { reel ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        ProgressiveRevealBox {
                                            ChannelReelGridCard(
                                                reel = reel,
                                                accentColor = accentColor,
                                                onClick = { onOpenShort(reel) }
                                            )
                                        }
                                    }
                                }
                                repeat(reelsColumns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        if (!channelState.isLocalFolderChannel) {
                            item(key = "channel_reels_load_more") {
                                ChannelLoadMoreButton(
                                    text = "عرض المزيد",
                                    isLoading = channelState.isLoadingMoreReels,
                                    accentColor = accentColor,
                                    textColor = customTheme.textPrimary,
                                    tag = "channel_load_more_reels_button",
                                    onClick = onLoadMoreReels
                                )
                            }
                        }
                    }
                }

                else -> {
                    // TAB 2: PUBLISHER PLAYLISTS
                    if (channelState.isLoadingChannel && channelState.playlists.isEmpty()) {
                        item(key = "channel_playlists_loading") {
                            ChannelLoadingState(text = "جارٍ تحميل قوائم تشغيل القناة...")
                        }
                    } else if (channelState.playlists.isEmpty()) {
                        item(key = "channel_playlists_empty") {
                            ChannelEmptyState(
                                title = "لا توجد قوائم تشغيل متاحة لهذه القناة",
                                actionLabel = "تحديث",
                                onAction = onRetryLoadChannel
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = progressivePlaylists,
                            key = { idx, it -> "ch_pl_${it.id}_$idx" },
                            contentType = { _, _ -> "channel_playlist_card" }
                        ) { _, playlist ->
                            val localPlId = "yt_pl_${playlist.id}"
                            ProgressiveRevealBox {
                                ChannelPlaylistCard(
                                    playlist = playlist,
                                    isSaved = savedPlaylistIds.contains(localPlId),
                                    isSaving = channelState.savingPlaylistIds.contains(playlist.id),
                                    onOpenPlaylist = { onOpenPlaylist(playlist) },
                                    onPlayPlaylist = { onPlayPlaylist(playlist) },
                                    onSaveToggle = { onSavePlaylistToMyPlaylists(playlist) },
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }

                        item(key = "channel_playlists_load_more") {
                            ChannelLoadMoreButton(
                                text = "عرض المزيد",
                                isLoading = channelState.isLoadingMorePlaylists,
                                accentColor = accentColor,
                                textColor = customTheme.textPrimary,
                                tag = "channel_load_more_playlists_button",
                                onClick = onLoadMorePlaylists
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

@Composable
private fun ChannelSortAndLayoutToolbar(
    sortMode: ChannelVideoSortMode,
    layoutMode: ChannelVideoLayoutMode,
    accentColor: Color,
    buttonTag: String,
    menuTag: String,
    tagPrefix: String,
    onChangeSortMode: (ChannelVideoSortMode) -> Unit,
    onChangeLayoutMode: (ChannelVideoLayoutMode) -> Unit
) {
    val customTheme = LocalCustomTheme.current
    var sortMenuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "${sortMode.titleArabic} • ${layoutMode.titleArabic}",
            color = customTheme.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Box {
            OutlinedButton(
                onClick = { sortMenuExpanded = true },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag(buttonTag)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = "فرز الفيديوهات",
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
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
                    .testTag(menuTag)
            ) {
                ChannelVideoSortMode.entries.forEach { mode ->
                    val isSelected = sortMode == mode
                    val tag = when (mode) {
                        ChannelVideoSortMode.NEWEST -> "${tagPrefix}_sort_newest"
                        ChannelVideoSortMode.OLDEST -> "${tagPrefix}_sort_oldest"
                        ChannelVideoSortMode.POPULAR -> "${tagPrefix}_sort_popular"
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
                            onChangeSortMode(mode)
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
                        onChangeLayoutMode(ChannelVideoLayoutMode.LIST)
                    },
                    modifier = Modifier.testTag("${tagPrefix}_layout_list")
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
                        onChangeLayoutMode(ChannelVideoLayoutMode.GRID)
                    },
                    modifier = Modifier.testTag("${tagPrefix}_layout_grid")
                )
            }
        }
    }
}

@Composable
private fun ChannelLoadMoreButton(
    text: String,
    isLoading: Boolean,
    accentColor: Color,
    textColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    AutoLoadMoreMisterFooter(
        testTag = tag,
        isLoading = isLoading,
        accentColor = accentColor,
        onLoadMore = onClick
    )
}

@Composable
private fun ChannelReelGridCard(
    reel: Song,
    accentColor: Color,
    onClick: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val resolvedThumb = com.example.data.RahmaCatalog.resolvedThumbnailUrl(reel)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 15f)
            .clickable { onClick() }
            .testTag("channel_reel_card_${reel.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = customTheme.surfaceVariant),
        border = BorderStroke(0.6.dp, customTheme.border)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            RealMediaThumbnail(
                uriString = resolvedThumb ?: reel.externalUrl,
                localFilePath = reel.localFilePath,
                youtubeVideoId = reel.youtubeVideoId,
                mediaType = "VIDEO",
                contentDescription = reel.arabicTitle,
                targetWidthDp = 180,
                targetHeightDp = 300,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x22000000), Color.Transparent, Color(0xCC000000))
                        )
                    )
            )
            val resolvedReelDuration = rememberResolvedVideoDuration(
                uriString = reel.resolvedStreamUrl ?: reel.externalUrl,
                localFilePath = reel.localFilePath,
                initialDurationMs = reel.durationSeconds * 1000L,
                initialFormatted = reel.durationFormatted
            )
            val reelBadgePublishAge = remember(reel.publishDate, reel.releaseYear) {
                com.example.data.RahmaCatalog.formatRelativePublishTime(
                    rawDate = reel.publishDate,
                    fallbackYear = reel.releaseYear
                )
            }
            VideoDurationAndAgeBadge(
                durationLabel = resolvedReelDuration,
                publishAgeLabel = reelBadgePublishAge,
                compact = true,
                durationTestTag = "channel_reel_duration_${reel.id}",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(YouTubeRed.copy(alpha = 0.88f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "ريلز",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Text(
                    text = reel.arabicTitle,
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 15.sp
                )
                val reelRelDate = com.example.data.RahmaCatalog.formatRelativePublishTime(
                    rawDate = reel.publishDate,
                    fallbackYear = reel.releaseYear
                )
                val reelMetaText = listOfNotNull(
                    reel.viewsCount.takeIf { it.isNotBlank() },
                    reelRelDate.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (reelMetaText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = reelMetaText,
                            color = Color(0xFFE0E0E0),
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelPlaylistCard(
    playlist: ChannelPlaylist,
    isSaved: Boolean,
    isSaving: Boolean,
    onOpenPlaylist: () -> Unit,
    onPlayPlaylist: () -> Unit,
    onSaveToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent
    val countLabel = playlist.videoCountText.ifBlank {
        if (playlist.videoCount > 0) "${playlist.videoCount} فيديو" else "قائمة تشغيل"
    }
    val fallbackThumb = playlist.thumbnailUrl?.takeIf { it.startsWith("http", true) }
        ?: if (playlist.firstVideoId.isNotBlank()) "https://i.ytimg.com/vi/${playlist.firstVideoId}/hqdefault.jpg" else null

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onOpenPlaylist() }
            .testTag("channel_playlist_card_${playlist.id}"),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.7.dp, customTheme.border)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(132.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(customTheme.surfaceVariant)
                ) {
                    if (fallbackThumb != null) {
                        RealMediaThumbnail(
                            uriString = fallbackThumb,
                            localFilePath = null,
                            youtubeVideoId = playlist.firstVideoId,
                            mediaType = "VIDEO",
                            contentDescription = playlist.title,
                            targetWidthDp = 160,
                            targetHeightDp = 90,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color(0xCC000000))
                                )
                            )
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = countLabel,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.title,
                        color = customTheme.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = playlist.channelTitle.ifBlank { countLabel },
                        color = customTheme.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "اضغط لعرض الفيديوهات",
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onSaveToggle,
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSaved) Color(0xFF2E7D32) else accentColor
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("channel_save_playlist_button_${playlist.id}")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("جارٍ الحفظ...", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = if (isSaved) Icons.Default.PlaylistAddCheck else Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSaved) "محفوظة في قوائمي ✓" else "حفظ في قوائمي",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onPlayPlaylist,
                    border = BorderStroke(1.dp, customTheme.border),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("channel_play_playlist_button_${playlist.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "تشغيل القائمة",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تشغيل", color = customTheme.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ChannelPlaylistDetailContent(
    playlist: ChannelPlaylist,
    videos: List<Song>,
    isLoading: Boolean,
    isLoadingMore: Boolean = false,
    hasMore: Boolean = false,
    sortMode: ChannelVideoSortMode = ChannelVideoSortMode.NEWEST,
    layoutMode: ChannelVideoLayoutMode = ChannelVideoLayoutMode.LIST,
    isSaved: Boolean,
    isSaving: Boolean,
    favoriteIds: Set<String>,
    downloadedIds: Set<String>,
    dislikedIds: Set<String>,
    basimMode: Boolean,
    onClosePlaylistDetail: () -> Unit,
    onPlayAll: () -> Unit,
    onSaveToggle: () -> Unit,
    onDownloadAll: () -> Unit = {},
    onSongClick: (Song) -> Unit,
    onFavoriteToggle: (Song) -> Unit,
    onDislikeSong: (Song) -> Unit,
    onDownloadClick: (Song) -> Unit,
    onEditVideo: ((Song) -> Unit)? = null,
    onConvertToMp3: ((Song) -> Unit)? = null,
    onToggleFeatured: (Song) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onChangeSortMode: (ChannelVideoSortMode) -> Unit = {},
    onChangeLayoutMode: (ChannelVideoLayoutMode) -> Unit = {},
    onLoadMore: () -> Unit = {},
    onRetryPlaylist: () -> Unit = {}
) {
    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent
    val playlistDetailListState = rememberLazyListState()
    var hasInitializedPlaylistSortScroll by remember { mutableStateOf(false) }
    LaunchedEffect(sortMode, layoutMode) {
        if (!hasInitializedPlaylistSortScroll) {
            hasInitializedPlaylistSortScroll = true
            return@LaunchedEffect
        }
        playlistDetailListState.scrollToItem(0)
    }

    val revealedPlaylistVideosCount = rememberProgressiveVisibleCount(
        totalCount = videos.size,
        resetKey = Triple(playlist.id, sortMode, layoutMode)
    )
    val progressivePlaylistVideos = remember(videos, revealedPlaylistVideosCount) {
        videos.take(revealedPlaylistVideosCount)
    }

    AutoLoadMoreOnScrollEffect(
        listState = playlistDetailListState,
        itemCount = videos.size,
        isLoading = isLoadingMore,
        hasMore = hasMore && videos.isNotEmpty(),
        resetKey = Triple(playlist.id, sortMode, layoutMode),
        onLoadMore = onLoadMore
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val gridColumns = if (maxWidth >= 600.dp) 3 else 2

        LazyColumn(
            state = playlistDetailListState,
            flingBehavior = rememberSmoothFlingBehavior(),
            modifier = Modifier
                .fillMaxSize()
                .testTag("channel_playlist_detail"),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item(key = "playlist_detail_header") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.8.dp, customTheme.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onClosePlaylistDetail() }
                                .padding(vertical = 4.dp, horizontal = 4.dp)
                                .testTag("channel_playlist_detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "العودة لقوائم التشغيل",
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "العودة لقوائم تشغيل القناة",
                                color = accentColor,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = playlist.title,
                            color = customTheme.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val countSummary = if (videos.isNotEmpty()) {
                            "${videos.size} فيديو"
                        } else {
                            playlist.videoCountText.ifBlank { "قائمة تشغيل" }
                        }
                        Text(
                            text = listOfNotNull(
                                playlist.channelTitle.takeIf { it.isNotBlank() },
                                countSummary
                            ).joinToString(" • "),
                            color = customTheme.textSecondary,
                            fontSize = 12.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onPlayAll,
                                enabled = videos.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("channel_playlist_play_all_button")
                            ) {
                                Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تشغيل الكل", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = onSaveToggle,
                                enabled = !isSaving,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSaved) Color(0xFF2E7D32) else customTheme.surfaceVariant
                                ),
                                shape = RoundedCornerShape(12.dp),
                                border = if (isSaved) null else BorderStroke(1.dp, accentColor),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("channel_playlist_detail_save_button")
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        color = if (isSaved) Color.White else accentColor,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Default.BookmarkAdded else Icons.AutoMirrored.Filled.PlaylistAdd,
                                        contentDescription = null,
                                        tint = if (isSaved) Color.White else accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isSaved) "محفوظة ✓" else "حفظ في قوائمي",
                                    color = if (isSaved) Color.White else customTheme.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (videos.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onDownloadAll,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.75f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("channel_playlist_download_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "تنزيل القائمة بالكامل",
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "تنزيل القائمة بالكامل (${videos.size} مقطع)",
                                    color = accentColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            item(key = "channel_playlist_sort_toolbar") {
                ChannelSortAndLayoutToolbar(
                    sortMode = sortMode,
                    layoutMode = layoutMode,
                    accentColor = accentColor,
                    buttonTag = "channel_playlist_sort_button",
                    menuTag = "channel_playlist_sort_menu",
                    tagPrefix = "channel_playlist",
                    onChangeSortMode = onChangeSortMode,
                    onChangeLayoutMode = onChangeLayoutMode
                )
            }

            if (isLoading && videos.isEmpty()) {
                item(key = "playlist_detail_loading") {
                    ChannelLoadingState(text = "جارٍ تحميل فيديوهات القائمة...")
                }
            } else if (videos.isEmpty()) {
                item(key = "playlist_detail_empty") {
                    ChannelEmptyState(
                        title = "لا توجد مقاطع متاحة في هذه القائمة حالياً",
                        actionLabel = "إعادة المحاولة",
                        onAction = onRetryPlaylist
                    )
                }
            } else {
                if (layoutMode == ChannelVideoLayoutMode.GRID) {
                    val gridRows = progressivePlaylistVideos.chunked(gridColumns)
                    itemsIndexed(
                        items = gridRows,
                        key = { idx, row -> "pl_vid_grid_${row.first().id}_$idx" },
                        contentType = { _, _ -> "playlist_video_grid_row" }
                    ) { _, rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { song ->
                                Box(modifier = Modifier.weight(1f)) {
                                    ProgressiveRevealBox {
                                        GridVideoCard(
                                            song = song,
                                            isFavorite = favoriteIds.contains(song.id),
                                            isDownloaded = downloadedIds.contains(song.id),
                                            basimMode = basimMode,
                                            onSongClick = onSongClick,
                                            onFavoriteToggle = onFavoriteToggle,
                                            isDisliked = dislikedIds.contains(song.id) ||
                                                (song.youtubeVideoId.isNotBlank() && dislikedIds.contains(song.youtubeVideoId)),
                                            onDislike = onDislikeSong,
                                            onDownloadClick = onDownloadClick,
                                            onToggleFeatured = onToggleFeatured,
                                            showLinkBadge = false,
                                            onOpenExternalUrl = onOpenExternalUrl,
                                            onEditVideo = onEditVideo,
                                            onConvertToMp3 = onConvertToMp3
                                        )
                                    }
                                }
                            }
                            repeat(gridColumns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = progressivePlaylistVideos,
                        key = { idx, it -> "pl_vid_${it.id}_$idx" },
                        contentType = { _, _ -> "playlist_video_card" }
                    ) { _, song ->
                        ProgressiveRevealBox {
                            VideoCard(
                                song = song,
                                isFavorite = favoriteIds.contains(song.id),
                                isDownloaded = downloadedIds.contains(song.id),
                                basimMode = basimMode,
                                onSongClick = onSongClick,
                                onFavoriteToggle = onFavoriteToggle,
                                isDisliked = dislikedIds.contains(song.id) ||
                                    (song.youtubeVideoId.isNotBlank() && dislikedIds.contains(song.youtubeVideoId)),
                                onDislike = onDislikeSong,
                                onDownloadClick = onDownloadClick,
                                onToggleFeatured = onToggleFeatured,
                                showLinkBadge = false,
                                onOpenExternalUrl = onOpenExternalUrl,
                                onEditVideo = onEditVideo,
                                onConvertToMp3 = onConvertToMp3
                            )
                        }
                    }
                }

                if (hasMore) {
                    item(key = "channel_playlist_load_more") {
                        ChannelLoadMoreButton(
                            text = "عرض المزيد",
                            isLoading = isLoadingMore,
                            accentColor = accentColor,
                            textColor = customTheme.textPrimary,
                            tag = "channel_playlist_load_more_button",
                            onClick = onLoadMore
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelLoadingState(text: String) {
    val customTheme = LocalCustomTheme.current
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        com.example.ui.components.ChannelContentShimmerSkeleton(
            accentColor = customTheme.artistAccent,
            modifier = Modifier.fillMaxWidth()
        )
        com.example.ui.components.FloatingMisterLoaderOverlay(
            accentColor = customTheme.artistAccent,
            testTag = "channel_loading_indicator",
            indicatorSize = 88.dp
        )
    }
}

@Composable
private fun ChannelEmptyState(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .padding(vertical = 36.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
            contentDescription = null,
            tint = customTheme.textSecondary,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            color = customTheme.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedButton(
            onClick = onAction,
            border = BorderStroke(1.dp, customTheme.artistAccent),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                tint = customTheme.artistAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(actionLabel, color = customTheme.artistAccent, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Formats large counts compactly in Arabic without parentheses (e.g. "155", "1.22 ألف", "1.5 مليون").
 */
fun formatCompactArabicNumber(count: Int): String {
    val safe = count.coerceAtLeast(0)
    return when {
        safe >= 1_000_000 -> {
            val formatted = String.format(Locale.US, "%.2f", safe / 1_000_000.0)
                .trimEnd('0')
                .trimEnd('.')
            "$formatted مليون"
        }
        safe >= 1_000 -> {
            val formatted = String.format(Locale.US, "%.2f", safe / 1_000.0)
                .trimEnd('0')
                .trimEnd('.')
            "$formatted ألف"
        }
        else -> "$safe"
    }
}

/**
 * Formats channel item counts compactly inside parentheses so numbers stay legible underneath tab
 * labels (e.g. "(155)", "(1.22 ألف)", "(1.5 مليون)").
 */
fun formatChannelTabCount(count: Int): String = "(${formatCompactArabicNumber(count)})"

@Composable
private fun ChannelTabLabelWithCount(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    count: Int,
    selected: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    countTestTag: String
) {
    val contentColor = if (selected) accentColor else secondaryColor
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(vertical = 1.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = formatChannelTabCount(count),
            color = contentColor.copy(alpha = if (selected) 0.95f else 0.85f),
            fontSize = 10.5.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.testTag(countTestTag)
        )
    }
}
