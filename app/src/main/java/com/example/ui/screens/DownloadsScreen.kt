package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.addons.AppAddonId
import com.example.addons.MediaTargetItem
import com.example.addons.VaultOpenMethod
import com.example.ui.addons.VaultOpenGestureBox
import com.example.data.RahmaCatalog
import com.example.data.local.RealMediaThumbnail
import com.example.data.remote.SearchGroundingService
import com.example.model.AppSettings
import com.example.model.DownloadProgressState
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.RecentPlayedItem
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.components.AutoLoadMoreMisterFooter
import com.example.ui.components.AutoLoadMoreOnScrollEffect
import com.example.ui.components.CollapsibleTopChrome
import com.example.ui.components.DownloadGridItemCard
import com.example.ui.components.DownloadListItemCard
import com.example.ui.components.DownloadRenameDialog
import com.example.ui.components.LibraryAccountDialog
import com.example.ui.components.LibraryDownloadSettingsDialog
import com.example.ui.components.LibraryMediaFilter
import com.example.ui.components.LibrarySortDialog
import com.example.ui.components.ProgressiveRevealBox
import com.example.ui.components.PublisherAvatar
import com.example.ui.components.SearchHistoryDropdown
import com.example.ui.components.rememberProgressiveVisibleCount
import com.example.ui.components.rememberSmoothFlingBehavior
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeRed
import com.example.ui.viewmodel.AuthUserUi
import com.example.ui.viewmodel.ScreenTab
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun DownloadStatus.dedupPriority(): Int = when (this) {
    DownloadStatus.COMPLETED -> 4
    DownloadStatus.DOWNLOADING -> 3
    DownloadStatus.PAUSED -> 2
    DownloadStatus.FAILED -> 1
}

private fun DownloadedMedia.normalizedDedupKey(): String {
    val mediaKey = youtubeVideoId.trim().lowercase().takeIf { it.isNotBlank() }
        ?: songId.trim().lowercase().takeIf { it.isNotBlank() }
        ?: id.trim().lowercase()
    return "${mediaKey}_${downloadType.name}"
}

internal fun isDownloadedReelItem(item: DownloadedMedia, allSongs: List<Song> = emptyList()): Boolean {
    if (item.downloadType == DownloadType.AUDIO_ONLY) return false
    val linked = allSongs.firstOrNull {
        it.id == item.songId || (item.youtubeVideoId.isNotBlank() && it.youtubeVideoId == item.youtubeVideoId)
    }
    val effectiveWidth = item.widthPx.takeIf { it > 0 } ?: (linked?.widthPx ?: 0)
    val effectiveHeight = item.heightPx.takeIf { it > 0 } ?: (linked?.heightPx ?: 0)
    // Any video cropped/oriented vertically (portrait) belongs in Reels for the Shorts player
    if (effectiveWidth > 0 && effectiveHeight > effectiveWidth) return true

    val dur = item.durationFormatted.trim()
    val durationSec = com.example.data.DownloadFolderManager.parseDurationToSeconds(dur)
        .takeIf { it > 0 }
        ?: (linked?.durationSeconds ?: 0).takeIf { it > 0 }
        ?: com.example.data.DownloadFolderManager.parseDurationToSeconds(linked?.durationFormatted)
    val src = item.sourceUrl.trim()
    val sid = item.songId.trim()
    val title = item.title.trim()
    return item.isShort ||
        (durationSec in 1..60) ||
        (linked != null && (linked.isShort || linked.isPortraitVideo || RahmaCatalog.isShortClipSong(linked))) ||
        src.contains("/shorts/", ignoreCase = true) ||
        src.contains("/reel/", ignoreCase = true) ||
        src.contains("/reels/", ignoreCase = true) ||
        dur == "ريلز" ||
        dur == "شورتس" ||
        sid.startsWith("yt_short_", ignoreCase = true) ||
        sid.startsWith("reel_", ignoreCase = true) ||
        title.contains("#shorts", ignoreCase = true) ||
        title.contains("#short", ignoreCase = true) ||
        title.contains("#reels", ignoreCase = true) ||
        title.contains("#ريلز") ||
        title.contains("#شورتس")
}

internal fun buildDownloadSong(item: DownloadedMedia, allSongs: List<Song>): Song {
    val isCompletedLocal = item.status == DownloadStatus.COMPLETED && !item.isCloudOnly
    val resolvedLocalUri = if (isCompletedLocal) {
        com.example.data.DownloadFolderManager.toPlayableUriString(item.localFilePath)
    } else {
        ""
    }
    val partFileFallbackUri = if (!isCompletedLocal && !item.isCloudOnly && item.localFilePath.isNotBlank() &&
        !com.example.data.DownloadFolderManager.isContentUri(item.localFilePath)
    ) {
        val partFile = java.io.File("${item.localFilePath}.part")
        if (partFile.exists() && partFile.length() > 32 * 1024L) {
            android.net.Uri.fromFile(partFile).toString()
        } else {
            null
        }
    } else {
        null
    }
    val hasOnlineSource = item.youtubeVideoId.isNotBlank() || item.sourceUrl.isNotBlank()
    val linked = allSongs.find {
        (item.songId.isNotBlank() && it.id == item.songId) ||
            (item.youtubeVideoId.isNotBlank() && it.youtubeVideoId.equals(item.youtubeVideoId, ignoreCase = true))
    }
    val isAudioOnly = item.downloadType == DownloadType.AUDIO_ONLY
    val isShortClip = isDownloadedReelItem(item, allSongs)
    val effectiveWidthPx = item.widthPx.takeIf { it > 0 } ?: (linked?.widthPx ?: 0)
    val effectiveHeightPx = item.heightPx.takeIf { it > 0 } ?: (linked?.heightPx ?: 0)
    val cleanTitle = com.example.data.DownloadFolderManager
        .cleanRecognizedVideoTitle(item.title)
        .ifBlank { item.title }
    val recognizedChannel = com.example.data.DownloadedVideoRecognizer
        .sanitizeChannelName(item.channelName)
        .ifBlank { com.example.data.DownloadedVideoRecognizer.sanitizeChannelName(linked?.composer) }
    val effectiveLocalPath = if (isCompletedLocal) item.localFilePath.ifBlank { linked?.localFilePath } else null
    val effectiveResolvedUrl = when {
        isCompletedLocal -> resolvedLocalUri.ifBlank { linked?.resolvedStreamUrl }
        hasOnlineSource -> null // Stream online seamlessly for cloud-only or in-progress downloads
        else -> partFileFallbackUri ?: resolvedLocalUri.ifBlank { linked?.resolvedStreamUrl }
    }
    val bestThumbLocal = item.thumbnailLocalPath.ifBlank { linked?.thumbnailLocalPath.orEmpty() }
    val bestThumbUrl = bestThumbLocal.ifBlank { item.thumbnailUrl }.ifBlank { linked?.thumbnailUrl }
    val resolvedDurSec = com.example.data.DownloadFolderManager.parseDurationToSeconds(item.durationFormatted)
        .takeIf { it > 0 } ?: (linked?.durationSeconds ?: 0)
    return if (linked != null) {
        linked.copy(
            title = cleanTitle.ifBlank { linked.title },
            arabicTitle = cleanTitle.ifBlank { linked.arabicTitle },
            composer = recognizedChannel.ifBlank { linked.composer },
            category = if (isShortClip) SongCategory.REELS else linked.category,
            durationSeconds = resolvedDurSec,
            youtubeVideoId = item.youtubeVideoId.ifBlank { linked.youtubeVideoId },
            thumbnailUrl = bestThumbUrl ?: linked.thumbnailUrl,
            thumbnailLocalPath = bestThumbLocal,
            externalUrl = item.sourceUrl.ifBlank { linked.externalUrl },
            localFilePath = effectiveLocalPath,
            resolvedStreamUrl = effectiveResolvedUrl,
            mediaType = if (isAudioOnly) "AUDIO" else linked.mediaType,
            isVideoAvailable = if (isAudioOnly) false else linked.isVideoAvailable,
            isShort = isShortClip,
            widthPx = effectiveWidthPx,
            heightPx = effectiveHeightPx
        )
    } else {
        Song(
            id = item.songId,
            title = cleanTitle,
            arabicTitle = cleanTitle,
            composer = recognizedChannel,
            category = if (isShortClip) SongCategory.REELS else SongCategory.ALL,
            durationSeconds = resolvedDurSec,
            durationFormatted = item.durationFormatted.ifBlank { "0:00" },
            viewsCount = when {
                item.isCloudOnly -> "محفوظ في السحابة"
                isCompletedLocal -> "تم التحميل"
                else -> "جارٍ التحميل"
            },
            sourcePlatform = if (isCompletedLocal) recognizedChannel.ifBlank { "YouTube" } else "YouTube",
            youtubeVideoId = item.youtubeVideoId,
            thumbnailUrl = bestThumbUrl,
            thumbnailLocalPath = bestThumbLocal,
            externalUrl = item.sourceUrl.ifBlank { resolvedLocalUri },
            localFilePath = effectiveLocalPath,
            resolvedStreamUrl = effectiveResolvedUrl,
            isShort = isShortClip,
            mediaType = if (isAudioOnly) "AUDIO" else "VIDEO",
            isVideoAvailable = !isAudioOnly,
            widthPx = effectiveWidthPx,
            heightPx = effectiveHeightPx
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    downloads: List<DownloadedMedia>,
    allSongs: List<Song> = emptyList(),
    selectedTopTab: Int = 0,
    onSelectTopTab: (Int) -> Unit = {},
    recentPlayed: List<RecentPlayedItem> = emptyList(),
    authUser: AuthUserUi? = null,
    onOpenYouTubeChannel: (String, String) -> Unit = { _, _ -> },
    searchHistory: List<String> = emptyList(),
    onSelectSearchHistoryQuery: (String) -> Unit = {},
    onDeleteSearchHistoryItem: (String) -> Unit = {},
    onClearSearchHistory: () -> Unit = {},
    downloadsStorageSizeFormatted: String = "0 MB",
    downloadStorageLocationTitle: String = "ذاكرة التطبيق فقط",
    activeDownloadState: DownloadProgressState? = null,
    activeDownloadsMap: Map<String, DownloadProgressState> = emptyMap(),
    onPauseDownload: () -> Unit = {},
    onResumeDownload: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onPauseDownloadId: (String) -> Unit = { _ -> onPauseDownload() },
    onResumeDownloadId: (String) -> Unit = { _ -> onResumeDownload() },
    onRetryDownloadId: (String, Boolean) -> Unit = { _, _ -> onResumeDownload() },
    onCancelDownloadId: (String) -> Unit = { _ -> onCancelDownload() },
    onRenameDownload: (DownloadedMedia, String) -> Unit = { _, _ -> },
    onOpenDownloadSettings: () -> Unit = {},
    settings: AppSettings = AppSettings(),
    onUpdateSettings: (AppSettings) -> Unit = {},
    onPickCustomDownloadFolder: (android.net.Uri) -> Unit = {},
    onClearAllDownloads: () -> Unit = {},
    onRenewCloudDownload: (DownloadedMedia) -> Unit = {},
    onRedownloadAllCloudVideos: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    onPlayOffline: (Song) -> Unit,
    onPlayOfflineWithQueue: ((Song, List<Song>) -> Unit)? = null,
    onPlaySong: (Song) -> Unit = {},
    onDeleteDownload: (DownloadedMedia) -> Unit,
    onDeleteRecentHistoryItem: (String) -> Unit = {},
    onClearRecentHistory: () -> Unit = {},
    isDownloadsGridView: Boolean = true,
    onToggleDownloadsGridView: () -> Unit = {},
    isHistoryGridView: Boolean = true,
    onToggleHistoryGridView: () -> Unit = {},
    basimMode: Boolean = false,
    isTopChromeVisible: Boolean = true,
    topHeaderCollapsePx: () -> Float = { 0f },
    onTopHeaderHeightMeasured: (Float) -> Unit = {},
    refreshSignal: Pair<ScreenTab, Long>? = null,
    downloadsListState: LazyListState = rememberLazyListState(),
    downloadsGridState: LazyGridState = rememberLazyGridState(),
    historyListState: LazyListState = rememberLazyListState(),
    historyGridState: LazyGridState = rememberLazyGridState(),
    initialMediaFilterName: String = LibraryMediaFilter.VIDEO_ONLY.name,
    onMediaFilterChange: (String) -> Unit = {},
    initialSortNewestFirst: Boolean = true,
    onSortNewestFirstChange: (Boolean) -> Unit = {},
    initialShowReels: Boolean = false,
    onShowReelsChange: (Boolean) -> Unit = {},
    onLoadMore: () -> Unit = {},
    onRefresh: () -> Unit = onLoadMore,
    onGoToHome: () -> Unit,
    onBack: () -> Unit = onGoToHome,
    highlightedLastPlayedSongId: String? = null,
    highlightedLastPlayedVideoId: String? = null,
    hasResumeLastVideo: Boolean = false,
    hasMiniPlayerVisible: Boolean = false,
    onResumeLastPlayedVideo: () -> Unit = {},
    activeAddons: Set<AppAddonId> = emptySet(),
    vaultItemsCount: Int = 0,
    vaultOpenMethod: VaultOpenMethod = VaultOpenMethod.TOP_BUTTON,
    onOpenPrivateVault: () -> Unit = {},
    onOpenMediaInfo: (MediaTargetItem) -> Unit = {},
    onShareMedia: (MediaTargetItem) -> Unit = {},
    onShareMultipleMedia: (List<MediaTargetItem>) -> Unit = {},
    onMoveMediaToFolder: (MediaTargetItem) -> Unit = {},
    onOpenAudioStudio: (MediaTargetItem) -> Unit = {},
    onOpenVideoEditor: (MediaTargetItem) -> Unit = {},
    onOpenProMontage: (MediaTargetItem) -> Unit = {},
    onHideMediaToVault: (MediaTargetItem) -> Unit = {},
    onHideMultipleToVault: (List<MediaTargetItem>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val customTheme = LocalCustomTheme.current
    val accentBlue = customTheme.artistAccent
    val focusManager = LocalFocusManager.current
    val searchFocusRequester = remember { FocusRequester() }
    var showMiniSearch by remember { mutableStateOf(false) }
    var isMiniSearchFocused by remember { mutableStateOf(false) }
    var librarySearchQuery by remember { mutableStateOf("") }
    var resolvedLibraryAliases by remember { mutableStateOf<List<String>>(emptyList()) }
    var visibleDownloadsCount by remember { mutableIntStateOf(25) }
    var renameTarget by remember { mutableStateOf<DownloadedMedia?>(null) }
    var renameInputText by remember { mutableStateOf("") }
    var selectedDownloadIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val isSelectionMode = selectedDownloadIds.isNotEmpty()
    BackHandler(enabled = isSelectionMode) { selectedDownloadIds = emptySet() }

    // Library Popups & Sort/Filter states (Default: Video Only + Newest First + Videos section)
    var showAccountDialog by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showDownloadSettingsDialog by remember { mutableStateOf(false) }
    var showWatchHistoryDialog by remember(selectedTopTab) { mutableStateOf(selectedTopTab == 1) }
    val initialMediaFilter = remember(initialMediaFilterName) {
        runCatching { LibraryMediaFilter.valueOf(initialMediaFilterName) }.getOrDefault(LibraryMediaFilter.VIDEO_ONLY)
    }
    var mediaFilter by remember(initialMediaFilter) { mutableStateOf(initialMediaFilter) }
    var sortNewestFirst by remember(initialSortNewestFirst) { mutableStateOf(initialSortNewestFirst) }
    var showReelsOnly by remember(initialShowReels) { mutableStateOf(initialShowReels) }

    val selectLibraryContentKind: (Boolean) -> Unit = { wantReels ->
        showReelsOnly = wantReels
        onShowReelsChange(wantReels)
        if (mediaFilter == LibraryMediaFilter.AUDIO_ONLY) {
            mediaFilter = LibraryMediaFilter.VIDEO_ONLY
            onMediaFilterChange(LibraryMediaFilter.VIDEO_ONLY.name)
        }
    }

    var downloadsGridLocalOverride by remember(isDownloadsGridView) { mutableStateOf<Boolean?>(null) }
    var historyGridLocalOverride by remember(isHistoryGridView) { mutableStateOf<Boolean?>(null) }
    val effectiveDownloadsGridView = downloadsGridLocalOverride ?: isDownloadsGridView
    val effectiveHistoryGridView = historyGridLocalOverride ?: isHistoryGridView

    LaunchedEffect(showMiniSearch) {
        if (showMiniSearch) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(librarySearchQuery, basimMode) {
        val clean = librarySearchQuery.trim()
        if (clean.length < 2) {
            resolvedLibraryAliases = emptyList()
        } else {
            delay(260L)
            resolvedLibraryAliases = runCatching {
                SearchGroundingService.resolveContentMatchesForQuery(
                    rawQuery = clean,
                    settings = AppSettings(basimKarbalaiModeEnabled = basimMode),
                    totalTimeoutMs = 3_500L
                ).canonicalQueries
            }.getOrDefault(emptyList())
        }
    }

    // Combine persisted & live downloads while deduplicating duplicates of the same clip/format
    val mergedDownloads = remember(downloads, activeDownloadsMap) {
        val existingIds = downloads.map { it.id }.toSet()
        val extraLive = activeDownloadsMap.entries
            .filter { (dlId, _) -> dlId.isNotBlank() && !existingIds.contains(dlId) }
            .map { (dlId, live) ->
                DownloadedMedia(
                    id = dlId,
                    songId = live.song.id,
                    title = live.song.arabicTitle.ifBlank { live.song.title },
                    downloadType = live.downloadType,
                    fileSizeFormatted = live.sizeProgressFormatted,
                    downloadedAt = System.currentTimeMillis(),
                    durationFormatted = live.song.durationFormatted,
                    localFilePath = live.song.localFilePath.orEmpty(),
                    status = live.status,
                    progressPercent = live.percent,
                    downloadedBytes = live.downloadedBytes,
                    totalBytes = live.totalBytes,
                    sourceUrl = live.song.externalUrl.orEmpty(),
                    youtubeVideoId = live.song.youtubeVideoId,
                    thumbnailUrl = live.song.thumbnailUrl.orEmpty(),
                    errorMessage = live.errorMessage,
                    isShort = live.song.isShort || live.song.isPortraitVideo || live.song.category == SongCategory.REELS,
                    widthPx = live.song.widthPx,
                    heightPx = live.song.heightPx
                )
            }
        val combined = extraLive + downloads
        val deduped = LinkedHashMap<String, DownloadedMedia>(combined.size)
        for (dl in combined) {
            val key = dl.normalizedDedupKey()
            val prev = deduped[key]
            if (prev == null) {
                deduped[key] = dl
            } else {
                val dlPri = (activeDownloadsMap[dl.id]?.status ?: dl.status).dedupPriority() + if (dl.isCloudOnly) 0 else 10
                val prevPri = (activeDownloadsMap[prev.id]?.status ?: prev.status).dedupPriority() + if (prev.isCloudOnly) 0 else 10
                if (dlPri > prevPri || (dlPri == prevPri && dl.downloadedAt > prev.downloadedAt)) {
                    deduped[key] = dl
                }
            }
        }
        deduped.values.toList()
    }

    LaunchedEffect(refreshSignal) {
        val sig = refreshSignal ?: return@LaunchedEffect
        if (sig.first == ScreenTab.DOWNLOADS) {
            if (effectiveDownloadsGridView) downloadsGridState.animateScrollToItem(0) else downloadsListState.animateScrollToItem(0)
        }
    }

    renameTarget?.let { targetMedia ->
        DownloadRenameDialog(
            target = targetMedia,
            currentName = renameInputText,
            onNameChange = { renameInputText = it },
            customTheme = customTheme,
            accentBlue = accentBlue,
            onConfirm = {
                val cleaned = renameInputText.trim()
                if (cleaned.isNotEmpty()) {
                    onRenameDownload(targetMedia, cleaned)
                }
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }

    if (showAccountDialog) {
        LibraryAccountDialog(
            authUser = authUser,
            recentCount = recentPlayed.size,
            customTheme = customTheme,
            accentColor = accentBlue,
            onOpenSettings = onOpenAppSettings,
            onOpenWatchHistory = { showWatchHistoryDialog = true },
            onOpenMyChannel = onOpenYouTubeChannel,
            onDismiss = { showAccountDialog = false }
        )
    }

    if (showSortDialog) {
        LibrarySortDialog(
            customTheme = customTheme,
            accentColor = accentBlue,
            isGridView = effectiveDownloadsGridView,
            sortNewestFirst = sortNewestFirst,
            mediaFilter = mediaFilter,
            onSelectGridView = { wantGrid ->
                if (wantGrid != effectiveDownloadsGridView) {
                    downloadsGridLocalOverride = wantGrid
                    onToggleDownloadsGridView()
                }
            },
            onSelectNewestFirst = { newest ->
                sortNewestFirst = newest
                onSortNewestFirstChange(newest)
            },
            onSelectMediaFilter = { filter ->
                mediaFilter = filter
                onMediaFilterChange(filter.name)
            },
            onDismiss = { showSortDialog = false }
        )
    }

    if (showDownloadSettingsDialog) {
        LibraryDownloadSettingsDialog(
            settings = settings,
            downloadsStorageSizeFormatted = downloadsStorageSizeFormatted,
            customTheme = customTheme,
            accentColor = accentBlue,
            onUpdateSettings = onUpdateSettings,
            onPickDownloadFolder = onPickCustomDownloadFolder,
            onClearAllDownloads = onClearAllDownloads,
            cloudPendingDownloadsCount = mergedDownloads.count { it.isCloudOnly },
            isSignedIn = authUser != null,
            onRedownloadAllCloudVideos = onRedownloadAllCloudVideos,
            onDismiss = { showDownloadSettingsDialog = false }
        )
    }

    val isMediaLastPlayedHighlighted: (String, String) -> Boolean = { songId, ytId ->
        val matchId = !highlightedLastPlayedSongId.isNullOrBlank() && songId == highlightedLastPlayedSongId
        val matchYt = !highlightedLastPlayedVideoId.isNullOrBlank() &&
            ytId.isNotBlank() &&
            ytId == highlightedLastPlayedVideoId
        matchId || matchYt
    }

    if (showWatchHistoryDialog) {
        WatchHistoryDialog(
            recentPlayed = recentPlayed,
            searchQuery = librarySearchQuery,
            resolvedAliases = resolvedLibraryAliases,
            mediaFilter = mediaFilter,
            sortNewestFirst = sortNewestFirst,
            isGridView = effectiveHistoryGridView,
            onToggleGridView = { wantGrid ->
                if (wantGrid != effectiveHistoryGridView) {
                    historyGridLocalOverride = wantGrid
                    onToggleHistoryGridView()
                }
            },
            onSelectNewestFirst = { newest ->
                sortNewestFirst = newest
                onSortNewestFirstChange(newest)
            },
            onSelectMediaFilter = { filter ->
                mediaFilter = filter
                onMediaFilterChange(filter.name)
            },
            historyListState = historyListState,
            historyGridState = historyGridState,
            onPlaySong = { song ->
                showWatchHistoryDialog = false
                if (selectedTopTab == 1) onSelectTopTab(0)
                onPlaySong(song)
            },
            onDeleteRecentHistoryItem = onDeleteRecentHistoryItem,
            onClearRecentHistory = onClearRecentHistory,
            onLoadMore = onLoadMore,
            onRefresh = onRefresh,
            highlightedLastPlayedSongId = highlightedLastPlayedSongId,
            highlightedLastPlayedVideoId = highlightedLastPlayedVideoId,
            onDismiss = {
                showWatchHistoryDialog = false
                if (selectedTopTab == 1) onSelectTopTab(0)
            }
        )
    }

    val pullRefreshState = rememberPullToRefreshState()
    var isPullRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isPullRefreshing) {
        if (isPullRefreshing) {
            delay(500)
            isPullRefreshing = false
        }
    }

    VaultOpenGestureBox(
        isVaultActive = AppAddonId.PRIVATE_VAULT in activeAddons,
        openMethod = vaultOpenMethod,
        isAtTop = {
            if (isDownloadsGridView) {
                downloadsGridState.firstVisibleItemIndex == 0 && downloadsGridState.firstVisibleItemScrollOffset == 0
            } else {
                downloadsListState.firstVisibleItemIndex == 0 && downloadsListState.firstVisibleItemScrollOffset == 0
            }
        },
        onTriggerOpenVault = onOpenPrivateVault,
        modifier = modifier.fillMaxSize()
    ) {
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
            .testTag("downloads_pull_refresh")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(customTheme.background)
                .padding(horizontal = 14.dp)
                .testTag("library_screen")
        ) {
        CollapsibleTopChrome(
            collapsePx = topHeaderCollapsePx,
            onMeasuredHeightPx = onTopHeaderHeightMeasured,
            forceHidden = !isTopChromeVisible && !showMiniSearch && !isMiniSearchFocused
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(160, easing = FastOutSlowInEasing))
            ) {
                // Library Top Bar:
                // Start (Right in RTL): Download Settings -> Sort -> Search
                // Opposite Side (Left in RTL): Account Avatar
                val libAvatar = authUser?.youtubeChannelAvatarUrl ?: authUser?.photoUrl
                val libDisplayName = authUser?.youtubeChannelTitle?.ifBlank {
                    authUser.displayName.ifBlank { "حساب Google" }
                } ?: "الحساب"

                val isSearchExpandedInline = showMiniSearch || librarySearchQuery.isNotBlank()
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val showTopButtonLabels = !isSearchExpandedInline && maxWidth >= 330.dp
                    val compactLabels = maxWidth < 360.dp
                    val rowSpacing = if (!isSearchExpandedInline && maxWidth < 360.dp) 3.dp else 6.dp
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(rowSpacing)
                    ) {
                        // 1. Compact Download Settings Button
                        Surface(
                            onClick = {
                                showDownloadSettingsDialog = true
                                onOpenDownloadSettings()
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = customTheme.surfaceVariant,
                            border = BorderStroke(0.9.dp, accentBlue.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("downloads_settings_shortcut")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(
                                    horizontal = if (showTopButtonLabels) (if (compactLabels) 7.dp else 9.dp) else 0.dp,
                                    vertical = 8.dp
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "إعدادات التنزيل",
                                    tint = accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (showTopButtonLabels) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "التنزيل",
                                        color = customTheme.textPrimary,
                                        fontSize = if (compactLabels) 11.sp else 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // 2. Sort Button right beside Download Settings
                        Surface(
                            onClick = { showSortDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            color = customTheme.surfaceVariant,
                            border = BorderStroke(0.9.dp, accentBlue.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("library_sort_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(
                                    horizontal = if (showTopButtonLabels) (if (compactLabels) 7.dp else 9.dp) else 0.dp,
                                    vertical = 8.dp
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "فرز المكتبة",
                                    tint = accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (showTopButtonLabels) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "فرز",
                                        color = customTheme.textPrimary,
                                        fontSize = if (compactLabels) 11.sp else 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // 3. Self-Expanding Inline Search Button + Segmented Videos/Reels Toggle Pill
                        if (!isSearchExpandedInline) {
                            Surface(
                                onClick = { showMiniSearch = true },
                                shape = CircleShape,
                                color = customTheme.surfaceVariant,
                                border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("library_search_toggle_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "بحث مصغر في المكتبة",
                                        tint = accentBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            LibraryVideosReelsTogglePill(
                                showReelsOnly = showReelsOnly,
                                onSelectReels = selectLibraryContentKind,
                                customTheme = customTheme,
                                accentColor = accentBlue,
                                compactText = compactLabels,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = customTheme.surface,
                                border = BorderStroke(1.1.dp, accentBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 4.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            showMiniSearch = false
                                            isMiniSearchFocused = false
                                            librarySearchQuery = ""
                                            focusManager.clearFocus()
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("library_search_toggle_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "إغلاق البحث",
                                            tint = accentBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Box(
                                        contentAlignment = Alignment.CenterStart,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (librarySearchQuery.isEmpty()) {
                                            Text(
                                                text = if (basimMode) "ابحث أو كلمات القصيدة..." else "ابحث أو كلمات المقطع...",
                                                color = customTheme.textSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = librarySearchQuery,
                                            onValueChange = { librarySearchQuery = it },
                                            singleLine = true,
                                            textStyle = TextStyle(
                                                color = customTheme.textPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            cursorBrush = SolidColor(accentBlue),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                            keyboardActions = KeyboardActions(
                                                onSearch = {
                                                    isMiniSearchFocused = false
                                                    focusManager.clearFocus()
                                                    if (librarySearchQuery.isNotBlank()) {
                                                        onSelectSearchHistoryQuery(librarySearchQuery.trim())
                                                    }
                                                }
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(searchFocusRequester)
                                                .onFocusChanged { isMiniSearchFocused = it.isFocused }
                                                .testTag("library_mini_search_input")
                                        )
                                    }

                                    if (librarySearchQuery.isNotBlank()) {
                                        IconButton(
                                            onClick = { librarySearchQuery = "" },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "مسح",
                                                tint = customTheme.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                isMiniSearchFocused = false
                                                focusManager.clearFocus()
                                                onSelectSearchHistoryQuery(librarySearchQuery.trim())
                                            },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .testTag("library_mini_search_go_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = "بحث",
                                                tint = accentBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Opposite Side (Left in RTL): Account Avatar
                        Surface(
                            onClick = { showAccountDialog = true },
                            shape = CircleShape,
                            color = customTheme.surfaceVariant,
                            border = BorderStroke(1.2.dp, accentBlue.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("library_account_avatar_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (authUser != null && !libAvatar.isNullOrBlank()) {
                                    val sizedLibAvatar = com.example.data.cache.AppCacheManager.rememberSizedImageModel(
                                        rawUrl = libAvatar,
                                        widthDp = 44,
                                        heightDp = 44,
                                        compactCard = true
                                    )
                                    AsyncImage(
                                        model = sizedLibAvatar ?: libAvatar,
                                        contentDescription = libDisplayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .testTag("library_account_avatar")
                                    )
                                } else if (authUser != null) {
                                    PublisherAvatar(
                                        avatarUrl = null,
                                        channelName = libDisplayName.ifBlank { authUser.email },
                                        size = 42.dp,
                                        modifier = Modifier.testTag("library_account_avatar")
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.AccountCircle,
                                        contentDescription = "الحساب والإعدادات",
                                        tint = accentBlue,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .testTag("library_account_avatar")
                                    )
                                }
                            }
                        }
                    }
                }

                // Keep Videos/Reels toggle accessible directly beneath when inline search is expanded
                AnimatedVisibility(
                    visible = isSearchExpandedInline,
                    enter = expandVertically(tween(150, easing = FastOutSlowInEasing)) + fadeIn(tween(120)),
                    exit = shrinkVertically(tween(130, easing = FastOutSlowInEasing)) + fadeOut(tween(100))
                ) {
                    LibraryVideosReelsTogglePill(
                        showReelsOnly = showReelsOnly,
                        onSelectReels = selectLibraryContentKind,
                        customTheme = customTheme,
                        accentColor = accentBlue,
                        compactText = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .height(44.dp)
                    )
                }

                // Search History Dropdown anchored only when inline search is focused
                AnimatedVisibility(
                    visible = isSearchExpandedInline && isMiniSearchFocused && searchHistory.isNotEmpty(),
                    enter = expandVertically(tween(150, easing = FastOutSlowInEasing)) + fadeIn(tween(120)),
                    exit = shrinkVertically(tween(130, easing = FastOutSlowInEasing)) + fadeOut(tween(100))
                ) {
                    SearchHistoryDropdown(
                        visible = true,
                        history = searchHistory,
                        currentQuery = librarySearchQuery,
                        onSelectQuery = { selectedQuery ->
                            isMiniSearchFocused = false
                            focusManager.clearFocus()
                            onSelectSearchHistoryQuery(selectedQuery)
                        },
                        onDeleteItem = onDeleteSearchHistoryItem,
                        onClearAll = onClearSearchHistory,
                        modifier = Modifier.padding(bottom = 8.dp),
                        testTagPrefix = "library_search_history"
                    )
                }
            }
        }

        val visibleSectionCount = remember(mergedDownloads, allSongs, mediaFilter, showReelsOnly) {
            when (mediaFilter) {
                LibraryMediaFilter.VIDEO_ONLY -> mergedDownloads.count {
                    it.downloadType == DownloadType.FULL_VIDEO &&
                        (isDownloadedReelItem(it, allSongs) == showReelsOnly)
                }
                LibraryMediaFilter.AUDIO_ONLY -> mergedDownloads.count {
                    it.downloadType == DownloadType.AUDIO_ONLY
                }
                LibraryMediaFilter.ALL -> mergedDownloads.count {
                    isDownloadedReelItem(it, allSongs) == showReelsOnly
                }
            }
        }

        // Storage Summary Strip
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
                        color = accentBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val activeLocationSummary = if (
                        settings.downloadStorageLocation == com.example.model.DownloadStorageLocation.CUSTOM_FOLDER &&
                        settings.customDownloadFolderName.isNotBlank()
                    ) {
                        if (showReelsOnly) {
                            "الحفظ: ${settings.customDownloadFolderName} (المقاطع القصيرة والطولية)"
                        } else {
                            "الحفظ: ${settings.customDownloadFolderName} (الفيديو / الصوت)"
                        }
                    } else {
                        if (showReelsOnly) {
                            "الحفظ: $downloadStorageLocationTitle • المقاطع القصيرة والطولية"
                        } else {
                            "الحفظ: $downloadStorageLocationTitle • المجلد: Video"
                        }
                    }
                    Text(
                        text = activeLocationSummary,
                        color = customTheme.textSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (AppAddonId.PRIVATE_VAULT in activeAddons && vaultOpenMethod == VaultOpenMethod.TOP_BUTTON) {
                    Surface(
                        onClick = onOpenPrivateVault,
                        shape = RoundedCornerShape(12.dp),
                        color = AppAddonId.PRIVATE_VAULT.accentStartColor.copy(alpha = 0.16f),
                        border = BorderStroke(0.9.dp, AppAddonId.PRIVATE_VAULT.accentStartColor.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("downloads_open_vault_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "فتح الخزنة المخفية",
                                tint = AppAddonId.PRIVATE_VAULT.accentStartColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (vaultItemsCount > 0) "الخزنة ($vaultItemsCount)" else "الخزنة",
                                color = AppAddonId.PRIVATE_VAULT.accentStartColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    text = "$visibleSectionCount",
                    color = accentBlue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("library_downloads_count")
                )
            }
        }

        // Multi-Select Batch Action Bar
        AnimatedVisibility(visible = isSelectionMode) {
            val selectedItems = mergedDownloads.filter { it.id in selectedDownloadIds }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = customTheme.surface,
                border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("downloads_multiselect_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${selectedItems.size} محدد",
                        color = customTheme.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            onShareMultipleMedia(selectedItems.map { MediaTargetItem.fromDownloadedMedia(it) })
                            selectedDownloadIds = emptySet()
                        },
                        modifier = Modifier.testTag("downloads_batch_share")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "مشاركة المحدد",
                            tint = accentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (AppAddonId.PRIVATE_VAULT in activeAddons) {
                        IconButton(
                            onClick = {
                                onHideMultipleToVault(selectedItems.map { MediaTargetItem.fromDownloadedMedia(it) })
                                selectedDownloadIds = emptySet()
                            },
                            modifier = Modifier.testTag("downloads_batch_hide")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "إخفاء المحدد في الخزنة",
                                tint = AppAddonId.PRIVATE_VAULT.accentStartColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            selectedItems.forEach { onDeleteDownload(it) }
                            selectedDownloadIds = emptySet()
                        },
                        modifier = Modifier.testTag("downloads_batch_delete")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "حذف المحدد",
                            tint = YouTubeRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { selectedDownloadIds = emptySet() },
                        modifier = Modifier.testTag("downloads_batch_cancel")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إلغاء التحديد",
                            tint = customTheme.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Active Download Live Progress Bar Card (%, speed, size, Pause/Resume, Cancel)
        if (activeDownloadState != null) {
            activeDownloadState.let { dl ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .testTag("active_download_progress_card"),
                    colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                    border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dl.song.arabicTitle,
                                    color = customTheme.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = buildList {
                                        add("${dl.percent}%")
                                        if (!dl.isPaused) add(dl.speedFormatted)
                                        if (!dl.isPaused && dl.remainingTimeFormatted.isNotBlank()) {
                                            add("متبقي: ${dl.remainingTimeFormatted}")
                                        }
                                        add(dl.sizeProgressFormatted)
                                    }.joinToString(" • "),
                                    color = accentBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("active_download_stats")
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (dl.isPaused) onResumeDownload() else onPauseDownload() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("pause_resume_download_button")
                                ) {
                                    Icon(
                                        imageVector = if (dl.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = if (dl.isPaused) "استئناف التنزيل" else "إيقاف التنزيل مؤقتاً",
                                        tint = accentBlue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onCancelDownload,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("cancel_download_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "إلغاء التنزيل",
                                        tint = YouTubeRed,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (dl.percent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = accentBlue,
                            trackColor = customTheme.surfaceVariant
                        )
                    }
                }
            }
        }

        val filteredDownloads = remember(
            mergedDownloads,
            allSongs,
            mediaFilter,
            showReelsOnly,
            sortNewestFirst,
            librarySearchQuery,
            resolvedLibraryAliases
        ) {
            val q = librarySearchQuery.trim()
            val byType = when (mediaFilter) {
                LibraryMediaFilter.VIDEO_ONLY -> mergedDownloads.filter {
                    it.downloadType == DownloadType.FULL_VIDEO &&
                        (isDownloadedReelItem(it, allSongs) == showReelsOnly)
                }
                LibraryMediaFilter.AUDIO_ONLY -> mergedDownloads.filter { it.downloadType == DownloadType.AUDIO_ONLY }
                LibraryMediaFilter.ALL -> mergedDownloads.filter {
                    isDownloadedReelItem(it, allSongs) == showReelsOnly
                }
            }
            val sorted = if (sortNewestFirst) {
                byType.sortedByDescending { it.downloadedAt }
            } else {
                byType.sortedBy { it.downloadedAt }
            }
            if (q.isBlank()) {
                sorted
            } else {
                sorted.filter { dl ->
                    val linkedSong = allSongs.firstOrNull {
                        it.id == dl.songId ||
                            (it.youtubeVideoId.isNotBlank() && dl.songId.contains(it.youtubeVideoId))
                    }
                    RahmaCatalog.matchesDeepContentQuery(
                        fields = listOfNotNull(
                            dl.title,
                            linkedSong?.arabicTitle,
                            linkedSong?.title,
                            linkedSong?.lyrics,
                            linkedSong?.description,
                            linkedSong?.composer,
                            linkedSong?.lyricist,
                            linkedSong?.sourcePlatform
                        ),
                        query = q,
                        extraAliases = resolvedLibraryAliases
                    )
                }
            }
        }

        val pagedDownloads = remember(filteredDownloads, visibleDownloadsCount) {
            filteredDownloads.take(visibleDownloadsCount)
        }
        val revealedDownloadsCount = rememberProgressiveVisibleCount(
            totalCount = pagedDownloads.size,
            resetKey = Triple(mediaFilter to showReelsOnly, sortNewestFirst, librarySearchQuery)
        )
        val visibleDownloads = remember(pagedDownloads, revealedDownloadsCount) {
            pagedDownloads.take(revealedDownloadsCount)
        }

        val orderedCompletedDownloadSongs = remember(filteredDownloads, allSongs) {
            filteredDownloads
                .filter { it.status == DownloadStatus.COMPLETED }
                .map { buildDownloadSong(it, allSongs) }
                .distinctBy { it.id }
        }
        val playDownloadWithQueue: (Song) -> Unit = { tappedSong ->
            if (onPlayOfflineWithQueue != null) {
                onPlayOfflineWithQueue(tappedSong, orderedCompletedDownloadSongs)
            } else {
                onPlayOffline(tappedSong)
            }
        }

        if (filteredDownloads.isEmpty()) {
            val hasDownloadedReels = remember(mergedDownloads, allSongs) {
                mergedDownloads.any { isDownloadedReelItem(it, allSongs) }
            }
            val hasDownloadedStandardVideos = remember(mergedDownloads, allSongs) {
                mergedDownloads.any { it.downloadType == DownloadType.FULL_VIDEO && !isDownloadedReelItem(it, allSongs) }
            }
            val hasDownloadedAudioOnly = remember(mergedDownloads) {
                mergedDownloads.any { it.downloadType == DownloadType.AUDIO_ONLY }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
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
                        text = when {
                            librarySearchQuery.isNotBlank() -> "لا توجد ملفات مطابقة لبحثك"
                            showReelsOnly -> "لا توجد مقاطع قصيرة أو طولية حالياً"
                            mediaFilter == LibraryMediaFilter.VIDEO_ONLY && !hasDownloadedStandardVideos && (hasDownloadedReels || hasDownloadedAudioOnly) -> {
                                if (hasDownloadedReels) "لا توجد فيديوهات منزّلة حالياً"
                                else "لا توجد ملفات ضمن فلتر \"${mediaFilter.titleArabic}\""
                            }
                            mergedDownloads.isNotEmpty() -> "لا توجد ملفات ضمن فلتر \"${mediaFilter.titleArabic}\""
                            else -> "لا توجد ملفات منزّلة حالياً"
                        },
                        color = customTheme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when {
                            librarySearchQuery.isNotBlank() -> "جرّب كلمة بحث أخرى أو امسح مربع البحث"
                            showReelsOnly -> "يعرض هذا القسم المقاطع القصيرة والمقصوصة بالطول المناسبة لمشغل الشورتس بدون إنترنت"
                            mediaFilter == LibraryMediaFilter.VIDEO_ONLY && !hasDownloadedStandardVideos && hasDownloadedReels ->
                                "لديك مقاطع قصيرة وطولية، يمكنك الانتقال إلى «الريلزات» في الأعلى لمشاهدتها"
                            mergedDownloads.isNotEmpty() -> "يمكنك إظهار الصوت أو الكل من زر الفرز في الأعلى"
                            basimMode -> "يمكنك تنزيل القصائد والفيديوهات للاستماع بدون إنترنت عبر زر التحميل في المشغل"
                            else -> "يمكنك تنزيل الأغاني والفيديوهات للاستماع بدون إنترنت عبر زر التحميل في المشغل"
                        },
                        color = customTheme.textSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    when {
                        showReelsOnly && hasDownloadedStandardVideos && librarySearchQuery.isBlank() -> {
                            Button(
                                onClick = { selectLibraryContentKind(false) },
                                colors = ButtonDefaults.buttonColors(containerColor = accentBlue),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text("عرض الفيديوهات المنزّلة", color = Color.White)
                            }
                        }
                        !showReelsOnly && !hasDownloadedStandardVideos && hasDownloadedReels && librarySearchQuery.isBlank() -> {
                            Button(
                                onClick = { selectLibraryContentKind(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = accentBlue),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text("عرض الريلزات المنزّلة", color = Color.White)
                            }
                        }
                        mergedDownloads.isNotEmpty() && !showReelsOnly && librarySearchQuery.isBlank() -> {
                            Button(
                                onClick = { showSortDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = accentBlue),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text("تغيير الفرز", color = Color.White)
                            }
                        }
                        else -> {
                            Button(
                                onClick = onGoToHome,
                                colors = ButtonDefaults.buttonColors(containerColor = accentBlue),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text("تصفح المقاطع للتنزيل", color = Color.White)
                            }
                        }
                    }
                }
            }
        } else if (effectiveDownloadsGridView) {
            val smoothFling = rememberSmoothFlingBehavior()
            AutoLoadMoreOnScrollEffect(
                gridState = downloadsGridState,
                itemCount = visibleDownloads.size,
                hasMore = filteredDownloads.isNotEmpty(),
                resetKey = Triple(mediaFilter to showReelsOnly, sortNewestFirst, librarySearchQuery),
                onLoadMore = {
                    visibleDownloadsCount += 25
                    onLoadMore()
                }
            )
            LazyVerticalGrid(
                state = downloadsGridState,
                columns = GridCells.Fixed(2),
                flingBehavior = smoothFling,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("downloads_grid")
            ) {
                gridItemsIndexed(visibleDownloads, key = { idx, it -> "${it.id}_$idx" }, contentType = { _, _ -> "download_grid_card" }) { _, item ->
                    val song = buildDownloadSong(item, allSongs)
                    ProgressiveRevealBox {
                        DownloadGridItemCard(
                            item = item,
                            song = song,
                            liveState = activeDownloadsMap[item.id],
                            customTheme = customTheme,
                            accentBlue = accentBlue,
                            onPlayOffline = playDownloadWithQueue,
                            onPlayInProgress = onPlaySong,
                            onPause = onPauseDownloadId,
                            onResume = onResumeDownloadId,
                            onRetry = onRetryDownloadId,
                            onCancel = onCancelDownloadId,
                            onRequestRename = { media ->
                                renameTarget = media
                                renameInputText = media.title
                            },
                            onDelete = onDeleteDownload,
                            onRenewCloudDownload = onRenewCloudDownload,
                            isHighlightedLastPlayed = isMediaLastPlayedHighlighted(
                                song.id,
                                item.youtubeVideoId.ifBlank { song.youtubeVideoId }
                            ),
                            activeAddons = activeAddons,
                            isSelectionMode = isSelectionMode,
                            isSelected = item.id in selectedDownloadIds,
                            onToggleSelect = {
                                selectedDownloadIds = if (item.id in selectedDownloadIds) {
                                    selectedDownloadIds - item.id
                                } else {
                                    selectedDownloadIds + item.id
                                }
                            },
                            onStartMultiSelect = { media ->
                                selectedDownloadIds = selectedDownloadIds + media.id
                            },
                            onShowInfo = { media -> onOpenMediaInfo(MediaTargetItem.fromDownloadedMedia(media)) },
                            onShare = { media -> onShareMedia(MediaTargetItem.fromDownloadedMedia(media)) },
                            onMoveToFolder = { media -> onMoveMediaToFolder(MediaTargetItem.fromDownloadedMedia(media)) },
                            onConvertToAudio = { media -> onOpenAudioStudio(MediaTargetItem.fromDownloadedMedia(media)) },
                            onQuickTrimVideo = { media -> onOpenVideoEditor(MediaTargetItem.fromDownloadedMedia(media)) },
                            onOpenProMontage = { media -> onOpenProMontage(MediaTargetItem.fromDownloadedMedia(media)) },
                            onHideToVault = { media -> onHideMediaToVault(MediaTargetItem.fromDownloadedMedia(media)) }
                        )
                    }
                }
                item(span = { GridItemSpan(2) }, key = "downloads_grid_load_more") {
                    LibraryLoadMoreButton(
                        accentColor = accentBlue,
                        tag = "downloads_load_more_button",
                        onClick = {
                            visibleDownloadsCount += 25
                            onLoadMore()
                        }
                    )
                }
                item(span = { GridItemSpan(2) }) { Spacer(modifier = Modifier.height(90.dp)) }
            }
        } else {
            val smoothFling = rememberSmoothFlingBehavior()
            AutoLoadMoreOnScrollEffect(
                listState = downloadsListState,
                itemCount = visibleDownloads.size,
                hasMore = filteredDownloads.isNotEmpty(),
                resetKey = Triple(mediaFilter to showReelsOnly, sortNewestFirst, librarySearchQuery),
                onLoadMore = {
                    visibleDownloadsCount += 25
                    onLoadMore()
                }
            )
            LazyColumn(
                state = downloadsListState,
                flingBehavior = smoothFling,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("downloads_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(visibleDownloads, key = { idx, it -> "${it.id}_$idx" }, contentType = { _, _ -> "download_list_card" }) { _, item ->
                    val song = buildDownloadSong(item, allSongs)
                    ProgressiveRevealBox {
                        DownloadListItemCard(
                            item = item,
                            song = song,
                            liveState = activeDownloadsMap[item.id],
                            customTheme = customTheme,
                            accentBlue = accentBlue,
                            onPlayOffline = playDownloadWithQueue,
                            onPlayInProgress = onPlaySong,
                            onPause = onPauseDownloadId,
                            onResume = onResumeDownloadId,
                            onRetry = onRetryDownloadId,
                            onCancel = onCancelDownloadId,
                            onRequestRename = { media ->
                                renameTarget = media
                                renameInputText = media.title
                            },
                            onDelete = onDeleteDownload,
                            onRenewCloudDownload = onRenewCloudDownload,
                            isHighlightedLastPlayed = isMediaLastPlayedHighlighted(
                                song.id,
                                item.youtubeVideoId.ifBlank { song.youtubeVideoId }
                            ),
                            activeAddons = activeAddons,
                            isSelectionMode = isSelectionMode,
                            isSelected = item.id in selectedDownloadIds,
                            onToggleSelect = {
                                selectedDownloadIds = if (item.id in selectedDownloadIds) {
                                    selectedDownloadIds - item.id
                                } else {
                                    selectedDownloadIds + item.id
                                }
                            },
                            onStartMultiSelect = { media ->
                                selectedDownloadIds = selectedDownloadIds + media.id
                            },
                            onShowInfo = { media -> onOpenMediaInfo(MediaTargetItem.fromDownloadedMedia(media)) },
                            onShare = { media -> onShareMedia(MediaTargetItem.fromDownloadedMedia(media)) },
                            onMoveToFolder = { media -> onMoveMediaToFolder(MediaTargetItem.fromDownloadedMedia(media)) },
                            onConvertToAudio = { media -> onOpenAudioStudio(MediaTargetItem.fromDownloadedMedia(media)) },
                            onQuickTrimVideo = { media -> onOpenVideoEditor(MediaTargetItem.fromDownloadedMedia(media)) },
                            onOpenProMontage = { media -> onOpenProMontage(MediaTargetItem.fromDownloadedMedia(media)) },
                            onHideToVault = { media -> onHideMediaToVault(MediaTargetItem.fromDownloadedMedia(media)) }
                        )
                    }
                }
                item(key = "downloads_list_load_more") {
                    LibraryLoadMoreButton(
                        accentColor = accentBlue,
                        tag = "downloads_load_more_button",
                        onClick = {
                            visibleDownloadsCount += 25
                            onLoadMore()
                        }
                    )
                }
                item { Spacer(modifier = Modifier.height(90.dp)) }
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
                    .testTag("library_resume_last_fab")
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun WatchHistoryDialog(
    recentPlayed: List<RecentPlayedItem>,
    searchQuery: String,
    resolvedAliases: List<String>,
    mediaFilter: LibraryMediaFilter,
    sortNewestFirst: Boolean,
    isGridView: Boolean,
    onToggleGridView: (Boolean) -> Unit,
    onSelectNewestFirst: (Boolean) -> Unit,
    onSelectMediaFilter: (LibraryMediaFilter) -> Unit,
    historyListState: LazyListState,
    historyGridState: LazyGridState,
    onPlaySong: (Song) -> Unit,
    onDeleteRecentHistoryItem: (String) -> Unit,
    onClearRecentHistory: () -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit = onLoadMore,
    highlightedLastPlayedSongId: String? = null,
    highlightedLastPlayedVideoId: String? = null,
    onDismiss: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentBlue = customTheme.artistAccent
    var visibleHistoryCount by remember { mutableIntStateOf(25) }
    var showHistorySortDialog by remember { mutableStateOf(false) }

    val filteredHistory = remember(
        recentPlayed,
        mediaFilter,
        sortNewestFirst,
        searchQuery,
        resolvedAliases
    ) {
        val q = searchQuery.trim()
        val byType = when (mediaFilter) {
            LibraryMediaFilter.VIDEO_ONLY -> recentPlayed.filter {
                it.song.isVideoAvailable && !it.song.mediaType.equals("AUDIO", ignoreCase = true)
            }
            LibraryMediaFilter.AUDIO_ONLY -> recentPlayed.filter {
                !it.song.isVideoAvailable || it.song.mediaType.equals("AUDIO", ignoreCase = true)
            }
            LibraryMediaFilter.ALL -> recentPlayed
        }
        val sorted = if (sortNewestFirst) {
            byType.sortedByDescending { it.playedAt }
        } else {
            byType.sortedBy { it.playedAt }
        }
        if (q.isBlank()) {
            sorted
        } else {
            sorted.filter { item ->
                RahmaCatalog.matchesDeepContentQuery(
                    fields = listOf(
                        item.song.arabicTitle,
                        item.song.title,
                        item.song.lyrics,
                        item.song.description,
                        item.song.composer,
                        item.song.lyricist,
                        item.song.sourcePlatform
                    ),
                    query = q,
                    extraAliases = resolvedAliases
                )
            }
        }
    }

    val pagedHistory = remember(filteredHistory, visibleHistoryCount) {
        filteredHistory.take(visibleHistoryCount)
    }
    val revealedHistoryCount = rememberProgressiveVisibleCount(
        totalCount = pagedHistory.size,
        resetKey = Triple(mediaFilter, sortNewestFirst, searchQuery)
    )
    val visibleHistory = remember(pagedHistory, revealedHistoryCount) {
        pagedHistory.take(revealedHistoryCount)
    }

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
                .testTag("library_watch_history_dialog")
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
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("watch_history_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق",
                                tint = customTheme.textSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = accentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "سجل المشاهدة (${recentPlayed.size})",
                            color = customTheme.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            onClick = { showHistorySortDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            color = customTheme.surfaceVariant,
                            border = BorderStroke(0.8.dp, accentBlue.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("watch_history_sort_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "فرز سجل المشاهدة",
                                    tint = accentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "فرز",
                                    color = customTheme.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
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
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.7.dp)
                Spacer(modifier = Modifier.height(10.dp))

                val historyPullState = rememberPullToRefreshState()
                var isHistoryRefreshing by remember { mutableStateOf(false) }
                LaunchedEffect(isHistoryRefreshing) {
                    if (isHistoryRefreshing) {
                        delay(500)
                        isHistoryRefreshing = false
                    }
                }

                PullToRefreshBox(
                    isRefreshing = isHistoryRefreshing,
                    onRefresh = {
                        isHistoryRefreshing = true
                        onRefresh()
                    },
                    state = historyPullState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("watch_history_pull_refresh")
                ) {
                if (filteredHistory.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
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
                                text = if (recentPlayed.isNotEmpty() && searchQuery.isBlank()) {
                                    "لا توجد عناصر ضمن فلتر \"${mediaFilter.titleArabic}\""
                                } else {
                                    "سجل المشاهدة فارغ"
                                },
                                color = customTheme.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (recentPlayed.isNotEmpty() && searchQuery.isBlank()) {
                                    "يمكنك إظهار الصوت أو الكل من زر الفرز في الأعلى"
                                } else {
                                    "سيتم حفظ كل مقطع أو فيديو تشاهده هنا بدون فقدان أو تكرار للوصول السريع!"
                                },
                                color = customTheme.textSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else if (isGridView) {
                    val smoothFling = rememberSmoothFlingBehavior()
                    AutoLoadMoreOnScrollEffect(
                        gridState = historyGridState,
                        itemCount = visibleHistory.size,
                        hasMore = filteredHistory.isNotEmpty(),
                        resetKey = Triple(mediaFilter, sortNewestFirst, searchQuery),
                        onLoadMore = {
                            visibleHistoryCount += 25
                            onLoadMore()
                        }
                    )
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val cols = if (maxWidth >= 600.dp) 3 else 2
                        LazyVerticalGrid(
                            state = historyGridState,
                            columns = GridCells.Fixed(cols),
                            flingBehavior = smoothFling,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("downloads_history_grid")
                        ) {
                            gridItemsIndexed(
                                visibleHistory,
                                key = { index, item -> "${item.song.id}_$index" },
                                contentType = { _, _ -> "history_grid_card" }
                            ) { _, item ->
                                val song = item.song
                                val publisherName = RahmaCatalog.displayChannelName(song)
                                val playedTimeText = formatPlayedAtArabic(item.playedAt)
                                var showGridOptionsMenu by remember(song.id) { mutableStateOf(false) }

                                val isHistoryHighlighted = (!highlightedLastPlayedSongId.isNullOrBlank() && song.id == highlightedLastPlayedSongId) ||
                                    (!highlightedLastPlayedVideoId.isNullOrBlank() && song.youtubeVideoId.isNotBlank() && song.youtubeVideoId == highlightedLastPlayedVideoId)

                                ProgressiveRevealBox {
                                    Box {
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .combinedClickable(
                                                    onClick = { onPlaySong(song) },
                                                    onLongClick = { showGridOptionsMenu = true }
                                                )
                                                .testTag("history_item_card_${song.id}"),
                                            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                                            shape = RoundedCornerShape(12.dp),
                                            border = if (isHistoryHighlighted) {
                                                BorderStroke(1.8.dp, accentBlue.copy(alpha = 0.85f))
                                            } else {
                                                BorderStroke(0.5.dp, customTheme.border)
                                            }
                                        ) {
                                            Column {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(16f / 9f)
                                                        .background(Color.Black)
                                                        .testTag("history_thumb_${song.id}")
                                                ) {
                                                    RealMediaThumbnail(
                                                        uriString = RahmaCatalog.resolvedThumbnailUrl(song) ?: song.externalUrl,
                                                        localFilePath = song.localFilePath,
                                                        thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                                                        contentDescription = song.arabicTitle,
                                                        youtubeVideoId = song.youtubeVideoId,
                                                        mediaType = song.mediaType,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomEnd)
                                                            .padding(4.dp)
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(Color(0xCC000000))
                                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                                    ) {
                                                        Text(
                                                            text = song.durationFormatted.ifBlank { "0:00" },
                                                            color = Color.White,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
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
                                                    Text(
                                                        text = publisherName,
                                                        color = accentBlue,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            text = playedTimeText,
                                                            color = customTheme.textSecondary,
                                                            fontSize = 10.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        IconButton(
                                                            onClick = { onDeleteRecentHistoryItem(song.id) },
                                                            modifier = Modifier
                                                                .size(36.dp)
                                                                .testTag("history_delete_${song.id}")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.DeleteOutline,
                                                                contentDescription = "حذف ${song.arabicTitle} من سجل المشاهدة",
                                                                tint = customTheme.textSecondary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        DropdownMenu(
                                            expanded = showGridOptionsMenu,
                                            onDismissRequest = { showGridOptionsMenu = false },
                                            modifier = Modifier
                                                .background(customTheme.surface)
                                                .testTag("history_grid_options_menu_${song.id}")
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("تشغيل", color = customTheme.textPrimary) },
                                                leadingIcon = {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = accentBlue)
                                                },
                                                onClick = {
                                                    showGridOptionsMenu = false
                                                    onPlaySong(song)
                                                },
                                                modifier = Modifier.testTag("history_grid_option_play_${song.id}")
                                            )
                                            DropdownMenuItem(
                                                text = { Text("حذف من السجل", color = YouTubeRed) },
                                                leadingIcon = {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = YouTubeRed)
                                                },
                                                onClick = {
                                                    showGridOptionsMenu = false
                                                    onDeleteRecentHistoryItem(song.id)
                                                },
                                                modifier = Modifier.testTag("history_grid_option_delete_${song.id}")
                                            )
                                        }
                                    }
                                }
                            }
                            item(span = { GridItemSpan(cols) }, key = "history_grid_load_more") {
                                LibraryLoadMoreButton(
                                    accentColor = accentBlue,
                                    tag = "history_load_more_button",
                                    onClick = {
                                        visibleHistoryCount += 25
                                        onLoadMore()
                                    }
                                )
                            }
                        }
                    }
                } else {
                    val smoothFling = rememberSmoothFlingBehavior()
                    AutoLoadMoreOnScrollEffect(
                        listState = historyListState,
                        itemCount = visibleHistory.size,
                        hasMore = filteredHistory.isNotEmpty(),
                        resetKey = Triple(mediaFilter, sortNewestFirst, searchQuery),
                        onLoadMore = {
                            visibleHistoryCount += 25
                            onLoadMore()
                        }
                    )
                    LazyColumn(
                        state = historyListState,
                        flingBehavior = smoothFling,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("listening_history_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            visibleHistory,
                            key = { index, item -> "${item.song.id}_$index" },
                            contentType = { _, _ -> "history_list_card" }
                        ) { index, item ->
                            val song = item.song
                            val publisherName = RahmaCatalog.displayChannelName(song)
                            val isOfficial = RahmaCatalog.isOfficialRahmaChannel(song)
                            val playedTimeText = formatPlayedAtArabic(item.playedAt)

                            val isHistoryHighlighted = (!highlightedLastPlayedSongId.isNullOrBlank() && song.id == highlightedLastPlayedSongId) ||
                                (!highlightedLastPlayedVideoId.isNullOrBlank() && song.youtubeVideoId.isNotBlank() && song.youtubeVideoId == highlightedLastPlayedVideoId)

                            ProgressiveRevealBox {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onPlaySong(song) }
                                        .testTag("history_item_card_${song.id}"),
                                    colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                                    shape = RoundedCornerShape(12.dp),
                                    border = if (isHistoryHighlighted) {
                                        BorderStroke(1.8.dp, accentBlue.copy(alpha = 0.85f))
                                    } else null
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(if (index < 3) accentBlue else customTheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${index + 1}",
                                                color = if (index < 3) Color.White else customTheme.textPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        Box(
                                            modifier = Modifier
                                                .size(84.dp, 54.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.Black)
                                                .testTag("history_thumb_${song.id}")
                                        ) {
                                            RealMediaThumbnail(
                                                uriString = RahmaCatalog.resolvedThumbnailUrl(song) ?: song.externalUrl,
                                                localFilePath = song.localFilePath,
                                                thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                                                contentDescription = song.arabicTitle,
                                                youtubeVideoId = song.youtubeVideoId,
                                                mediaType = song.mediaType,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(3.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(0xCC000000))
                                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = song.durationFormatted.ifBlank { "0:00" },
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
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
                                                        tint = accentBlue,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                }
                                                Text(
                                                    text = publisherName,
                                                    color = if (isOfficial) accentBlue else customTheme.textSecondary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = playedTimeText,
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
                                                tint = accentBlue,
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
                                                contentDescription = "حذف ${song.arabicTitle} من سجل المشاهدة",
                                                tint = customTheme.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item(key = "history_list_load_more") {
                            LibraryLoadMoreButton(
                                accentColor = accentBlue,
                                tag = "history_load_more_button",
                                onClick = {
                                    visibleHistoryCount += 25
                                    onLoadMore()
                                }
                            )
                        }
                    }
                }
                }
            }
        }
    }

    if (showHistorySortDialog) {
        LibrarySortDialog(
            customTheme = customTheme,
            accentColor = accentBlue,
            isGridView = isGridView,
            sortNewestFirst = sortNewestFirst,
            mediaFilter = mediaFilter,
            onSelectGridView = onToggleGridView,
            onSelectNewestFirst = onSelectNewestFirst,
            onSelectMediaFilter = onSelectMediaFilter,
            onDismiss = { showHistorySortDialog = false }
        )
    }
}

@Composable
private fun LibraryVideosReelsTogglePill(
    showReelsOnly: Boolean,
    onSelectReels: (Boolean) -> Unit,
    customTheme: com.example.ui.theme.CustomThemePalette,
    accentColor: Color,
    compactText: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = customTheme.surfaceVariant,
        border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.65f)),
        modifier = modifier.testTag("library_content_type_switcher")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
        ) {
            LibraryContentSegmentItem(
                label = "الفيديو",
                selected = !showReelsOnly,
                customTheme = customTheme,
                accentColor = accentColor,
                compactText = compactText,
                onClick = { onSelectReels(false) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("library_filter_videos_button")
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight(0.56f)
                    .background(customTheme.border.copy(alpha = 0.7f))
            )
            LibraryContentSegmentItem(
                label = "الريلزات",
                selected = showReelsOnly,
                customTheme = customTheme,
                accentColor = accentColor,
                compactText = compactText,
                onClick = { onSelectReels(true) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("library_filter_reels_button")
            )
        }
    }
}

@Composable
private fun LibraryContentSegmentItem(
    label: String,
    selected: Boolean,
    customTheme: com.example.ui.theme.CustomThemePalette,
    accentColor: Color,
    compactText: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = if (selected) customTheme.surface else Color.Transparent,
        border = if (selected) BorderStroke(0.8.dp, accentColor.copy(alpha = 0.5f)) else null,
        tonalElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp)
        ) {
            Text(
                text = label,
                color = if (selected) customTheme.textPrimary else customTheme.textSecondary,
                fontSize = if (compactText) 10.sp else 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun LibraryLoadMoreButton(
    accentColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    AutoLoadMoreMisterFooter(
        testTag = tag,
        accentColor = accentColor,
        onLoadMore = onClick
    )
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
