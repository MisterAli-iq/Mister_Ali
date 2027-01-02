package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.addons.AppAddonId
import com.example.addons.MediaTargetItem
import com.example.addons.VaultOpenMethod
import com.example.ui.addons.VaultOpenGestureBox
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalFolderSummary
import com.example.data.local.LocalMediaScanner
import com.example.data.local.RealMediaThumbnail
import com.example.data.remote.SearchGroundingService
import com.example.model.LocalMediaDisplayMode
import com.example.model.LocalMediaLayoutMode
import com.example.model.LocalMediaSortOption
import com.example.model.LocalMediaType
import com.example.ui.theme.CustomThemePalette
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LocalMediaReelFilter {
    ALL,
    VIDEOS,
    REELS
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LocalMediaHub(
    localFiles: List<LocalFileEntity>,
    isScanning: Boolean = false,
    customTheme: CustomThemePalette,
    displayMode: LocalMediaDisplayMode = LocalMediaDisplayMode.FILES,
    onDisplayModeChange: (LocalMediaDisplayMode) -> Unit = {},
    layoutMode: LocalMediaLayoutMode = LocalMediaLayoutMode.GRID,
    onLayoutModeChange: (LocalMediaLayoutMode) -> Unit = {},
    sortOption: LocalMediaSortOption = LocalMediaSortOption.DATE_DESC,
    onSortOptionChange: (LocalMediaSortOption) -> Unit = {},
    sortAscending: Boolean = false,
    onSortAscendingChange: (Boolean) -> Unit = {},
    hideUnderOneMinute: Boolean = false,
    onHideUnderOneMinuteChange: (Boolean) -> Unit = {},
    recentPlayedMap: Map<String, Long> = emptyMap(),
    onPlayMediaFile: (LocalFileEntity) -> Unit,
    onPlayMediaFileFromContext: ((LocalFileEntity, List<LocalFileEntity>, String?) -> Unit)? = null,
    onResumeLastPlayedLocalFile: ((LocalFileEntity) -> Unit)? = null,
    onOpenFolderAsChannel: (String) -> Unit = {},
    onDeleteLocalFile: (String) -> Unit = {},
    onImportPickedMediaUris: (List<Uri>) -> Unit = {},
    onLocalFolderGranted: (Uri) -> Unit = {},
    grantedFolderUris: List<String> = emptyList(),
    onRemoveGrantedFolder: (String) -> Unit = {},
    onClearAllGrantedFolders: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onRefresh: () -> Unit = onLoadMore,
    hasMiniPlayerVisible: Boolean = false,
    onBack: () -> Unit = {},
    isTopChromeVisible: Boolean = true,
    topHeaderCollapsePx: () -> Float = { 0f },
    onTopHeaderHeightMeasured: (Float) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    gridState: LazyGridState = rememberLazyGridState(),
    showUsageHint: Boolean = false,
    onDismissUsageHint: () -> Unit = {},
    highlightedLastPlayedSongId: String? = null,
    activeAddons: Set<AppAddonId> = emptySet(),
    vaultItemsCount: Int = 0,
    vaultOpenMethod: VaultOpenMethod = VaultOpenMethod.TOP_BUTTON,
    onOpenPrivateVault: () -> Unit = {},
    onRenameLocalFile: (LocalFileEntity, String) -> Unit = { _, _ -> },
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

    val pickVideosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportPickedMediaUris(uris)
        }
    }

    val pickAudioVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportPickedMediaUris(uris)
        }
    }

    val pickFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onLocalFolderGranted(uri)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            com.example.data.cache.AppCacheManager.cancelScopeWork("local")
        }
    }

    val accentColor = customTheme.artistAccent
    val keyboardController = LocalSoftwareKeyboardController.current
    var showSortMenu by remember { mutableStateOf(false) }
    var isSearchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFolderName by remember { mutableStateOf<String?>(null) }
    var reelFilter by remember { mutableStateOf(LocalMediaReelFilter.ALL) }
    var visibleCount by remember { mutableIntStateOf(25) }
    var renameTarget by remember { mutableStateOf<LocalFileEntity?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var selectedFileIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val isSelectionMode = selectedFileIds.isNotEmpty()
    BackHandler(enabled = isSelectionMode) { selectedFileIds = emptySet() }

    val isSearching = searchQuery.isNotBlank()
    val showChannelsView = displayMode == LocalMediaDisplayMode.CHANNELS
    val showFoldersView = displayMode == LocalMediaDisplayMode.FOLDERS ||
        displayMode == LocalMediaDisplayMode.ALL_FOLDERS ||
        (layoutMode == LocalMediaLayoutMode.FOLDERS && !showChannelsView)
    val renderChannelsView = showChannelsView && !isSearching
    val renderFoldersView = showFoldersView && !isSearching
    val useGridLayout = layoutMode != LocalMediaLayoutMode.LIST

    // Video ONLY — automatic local device catalog without manual pickers
    val playableFiles = remember(localFiles) {
        localFiles
            .filter { LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" }
            .distinctBy { it.id }
    }

    val sortedFiles = remember(
        playableFiles,
        searchQuery,
        sortOption,
        sortAscending,
        hideUnderOneMinute,
        recentPlayedMap
    ) {
        LocalMediaScanner.filterAndSortLocalMedia(
            items = playableFiles,
            query = searchQuery,
            typeFilter = LocalMediaType.ALL,
            sortOption = sortOption,
            sortAscending = sortAscending,
            hideUnderOneMinute = hideUnderOneMinute,
            recentPlayedMap = recentPlayedMap
        )
    }

    val (localReelFiles, localStandardVideoFiles) = remember(sortedFiles) {
        sortedFiles.partition { LocalMediaScanner.isShortOrPortraitLocalFile(it) }
    }
    val displayedFiles = remember(sortedFiles, localReelFiles, localStandardVideoFiles, reelFilter, renderFoldersView, renderChannelsView) {
        if (renderFoldersView || renderChannelsView) {
            sortedFiles
        } else {
            when (reelFilter) {
                LocalMediaReelFilter.ALL -> sortedFiles
                LocalMediaReelFilter.VIDEOS -> localStandardVideoFiles
                LocalMediaReelFilter.REELS -> localReelFiles
            }
        }
    }

    val folderSummaries = remember(sortedFiles, sortOption, sortAscending) {
        LocalMediaScanner.groupFilesByFolder(
            files = sortedFiles,
            sortOption = sortOption,
            sortAscending = sortAscending
        )
    }
    val pagedFiles = remember(displayedFiles, visibleCount) {
        displayedFiles.take(visibleCount)
    }
    val revealedFilesCount = rememberProgressiveVisibleCount(
        totalCount = pagedFiles.size,
        resetKey = Triple(searchQuery, sortOption to sortAscending, Triple(layoutMode, displayMode, reelFilter))
    )
    val progressiveFiles = remember(pagedFiles, revealedFilesCount) {
        pagedFiles.take(revealedFilesCount)
    }
    val pagedFolderSummaries = remember(folderSummaries, visibleCount) {
        folderSummaries.take(visibleCount)
    }
    val revealedFoldersCount = rememberProgressiveVisibleCount(
        totalCount = pagedFolderSummaries.size,
        resetKey = Triple(searchQuery, sortOption to sortAscending, layoutMode)
    )
    val progressiveFolders = remember(pagedFolderSummaries, revealedFoldersCount) {
        pagedFolderSummaries.take(revealedFoldersCount)
    }

    val videoCount = displayedFiles.size
    val lastPlayedLocalFile = remember(playableFiles, recentPlayedMap) {
        if (playableFiles.isEmpty() || recentPlayedMap.isEmpty()) {
            null
        } else {
            playableFiles
                .mapNotNull { file ->
                    val ts = recentPlayedMap["local_${file.id}"] ?: recentPlayedMap[file.id]
                    if (ts != null && ts > 0L) file to ts else null
                }
                .maxByOrNull { it.second }
                ?.first
        }
    }
    val resumeTargetLocalFile = lastPlayedLocalFile ?: sortedFiles.firstOrNull() ?: playableFiles.firstOrNull()
    val pullRefreshState = rememberPullToRefreshState()
    var isPullRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(isPullRefreshing, isScanning) {
        if (isPullRefreshing && !isScanning) {
            delay(450)
            isPullRefreshing = false
        }
    }

    BackHandler(enabled = renderFoldersView && selectedFolderName != null) {
        selectedFolderName = null
    }

    VaultOpenGestureBox(
        isVaultActive = AppAddonId.PRIVATE_VAULT in activeAddons,
        openMethod = vaultOpenMethod,
        isAtTop = {
            if (layoutMode == LocalMediaLayoutMode.GRID) {
                gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
            } else {
                listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            }
        },
        onTriggerOpenVault = onOpenPrivateVault,
        modifier = modifier
            .fillMaxSize()
            .background(customTheme.background)
            .testTag("local_media_hub")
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
                .testTag("local_media_pull_refresh")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(customTheme.background)
                    .padding(horizontal = 12.dp)
            ) {
        CollapsibleTopChrome(
            collapsePx = topHeaderCollapsePx,
            onMeasuredHeightPx = onTopHeaderHeightMeasured,
            forceHidden = !isTopChromeVisible && !isSearchVisible
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header with Back button + Title
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("local_media_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = customTheme.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "الملفات المحلية",
                            color = customTheme.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isSearching) {
                                "نتائج البحث • فيديو ($videoCount)"
                            } else if (renderChannelsView) {
                                "قنوات (${folderSummaries.size}) • فيديو ($videoCount)"
                            } else {
                                "فيديو ($videoCount)"
                            },
                            color = customTheme.textSecondary,
                            fontSize = 11.sp,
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
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("local_media_open_vault_button")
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
                }

                // Dedicated Toolbar Row: Prominent Search Action + Compact Smaller Sort Pill
                val localSearchFocusRequester = remember { FocusRequester() }
                LaunchedEffect(isSearchVisible) {
                    if (isSearchVisible) {
                        runCatching { localSearchFocusRequester.requestFocus() }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .animateContentSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isSearchVisible && searchQuery.isBlank()) {
                        Surface(
                            onClick = { isSearchVisible = true },
                            shape = RoundedCornerShape(14.dp),
                            color = customTheme.surface,
                            border = BorderStroke(0.8.dp, customTheme.border),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("local_media_search_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "بحث في الملفات المحلية",
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "ابحث في الفيديوهات المحلية...",
                                    color = customTheme.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        // Expanded inline right inside the same button container (no box underneath)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = customTheme.surface,
                            border = BorderStroke(1.dp, accentColor),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        isSearchVisible = false
                                        searchQuery = ""
                                        keyboardController?.hide()
                                    },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("local_media_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "إغلاق البحث",
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "ابحث عن أي شيء أو كلمات داخل المحتوى...",
                                            color = customTheme.textSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = customTheme.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        cursorBrush = SolidColor(accentColor),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(localSearchFocusRequester)
                                            .testTag("local_media_search_input")
                                    )
                                }

                                if (searchQuery.isNotBlank()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("local_media_search_clear")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "مسح البحث",
                                            tint = customTheme.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Compact Smaller Sort Button inside 48dp accessible hit box
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Surface(
                            onClick = { showSortMenu = true },
                            shape = RoundedCornerShape(10.dp),
                            color = customTheme.surfaceVariant,
                            border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("local_media_sort_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "إعدادات الفرز والعرض",
                                    tint = accentColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "فرز",
                                    color = customTheme.textPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                FeatureHintBanner(
                    hint = UsageHintType.LOCAL_VIDEOS_ONLY,
                    visible = showUsageHint,
                    customTheme = customTheme,
                    onDismiss = onDismissUsageHint,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (!renderFoldersView && !renderChannelsView && sortedFiles.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("local_media_reel_filter_bar"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val filterItems = listOf(
                            Triple(LocalMediaReelFilter.ALL, "الكل (${sortedFiles.size})", "local_media_filter_all"),
                            Triple(LocalMediaReelFilter.VIDEOS, "الفيديوهات (${localStandardVideoFiles.size})", "local_media_filter_videos"),
                            Triple(LocalMediaReelFilter.REELS, "الريلزات (${localReelFiles.size})", "local_media_filter_reels")
                        )
                        filterItems.forEach { (filterOption, label, tag) ->
                            val selected = reelFilter == filterOption
                            Surface(
                                onClick = {
                                    reelFilter = filterOption
                                    visibleCount = 25
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) accentColor.copy(alpha = 0.18f) else customTheme.surface,
                                border = BorderStroke(
                                    width = if (selected) 1.2.dp else 0.8.dp,
                                    color = if (selected) accentColor else customTheme.border
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag(tag)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) accentColor else customTheme.textPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isSelectionMode) {
            val selectedItems = sortedFiles.filter { it.id in selectedFileIds }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = customTheme.surface,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("local_media_multiselect_bar")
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
                            onShareMultipleMedia(selectedItems.map { MediaTargetItem.fromLocalFile(it) })
                            selectedFileIds = emptySet()
                        },
                        modifier = Modifier.testTag("local_batch_share")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "مشاركة المحدد",
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (AppAddonId.PRIVATE_VAULT in activeAddons) {
                        IconButton(
                            onClick = {
                                onHideMultipleToVault(selectedItems.map { MediaTargetItem.fromLocalFile(it) })
                                selectedFileIds = emptySet()
                            },
                            modifier = Modifier.testTag("local_batch_hide")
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
                            selectedItems.forEach { onDeleteLocalFile(it.id) }
                            selectedFileIds = emptySet()
                        },
                        modifier = Modifier.testTag("local_batch_delete")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "حذف المحدد",
                            tint = YouTubeRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { selectedFileIds = emptySet() },
                        modifier = Modifier.testTag("local_batch_cancel")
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

        if (isScanning) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("local_media_scanning_indicator")
            ) {
                LinearProgressIndicator(
                    color = accentColor,
                    trackColor = customTheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }
        }

        if (displayedFiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isScanning && playableFiles.isEmpty()) {
                        MisterModernLoadingIndicator(
                            size = 104.dp,
                            accentColor = accentColor,
                            testTag = "local_media_loading_indicator"
                        )
                    } else if (searchQuery.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = customTheme.textSecondary,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "لا توجد ملفات مطابقة للبحث «$searchQuery»",
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { searchQuery = "" },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.9.dp, accentColor),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("local_media_clear_search_button")
                        ) {
                            Text("مسح البحث", color = accentColor, fontWeight = FontWeight.Bold)
                        }
                    } else if (playableFiles.isNotEmpty() && hideUnderOneMinute) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "كل الفيديوهات المتاحة تقل مدتها عن دقيقة واحدة",
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { onHideUnderOneMinuteChange(false) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.9.dp, accentColor),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("local_show_short_videos_reset_button")
                        ) {
                            Text("إظهار الفيديوهات الأقل من دقيقة", color = accentColor, fontWeight = FontWeight.Bold)
                        }
                    } else if (sortedFiles.isNotEmpty() && reelFilter != LocalMediaReelFilter.ALL) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (reelFilter == LocalMediaReelFilter.REELS) {
                                "لا توجد مقاطع قصيرة أو مقصوصة بالطول في الملفات المحلية"
                            } else {
                                "كل المقاطع المتاحة هنا هي مقاطع قصيرة أو ريلزات طولية"
                            },
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { reelFilter = LocalMediaReelFilter.ALL },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.9.dp, accentColor),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("local_media_reset_reel_filter_button")
                        ) {
                            Text("عرض الكل", color = accentColor, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Default.PermMedia,
                            contentDescription = null,
                            tint = customTheme.textSecondary,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "لا توجد فيديوهات محلية متاحة تلقائياً حالياً",
                            color = customTheme.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "استخدم زر الفرز بالأعلى لإضافة فيديو أو ربط مجلد أو فحص ملفات الجهاز تلقائياً.",
                            color = customTheme.textSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onLoadMore,
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("local_empty_auto_scan_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("فحص كل ملفات الجهاز تلقائياً", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { showSortMenu = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.9.dp, accentColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("local_empty_open_sort_options_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("إضافة فيديو أو ربط مجلد (من الفرز)", color = accentColor, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        } else if (renderChannelsView) {
            val smoothFling = rememberSmoothFlingBehavior()
            if (useGridLayout) {
                AutoLoadMoreOnScrollEffect(
                    gridState = gridState,
                    itemCount = pagedFolderSummaries.size,
                    isLoading = isScanning,
                    hasMore = visibleCount < folderSummaries.size,
                    resetKey = Triple("channels_grid", searchQuery, sortOption),
                    onLoadMore = {
                        visibleCount += 25
                    }
                )
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val cols = if (maxWidth >= 600.dp) 3 else 2
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(cols),
                        flingBehavior = smoothFling,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("local_media_channels")
                    ) {
                        gridItems(pagedFolderSummaries, key = { it.folderName }, contentType = { "local_channel_grid_item" }) { summary ->
                            LocalFolderChannelGridCard(
                                summary = summary,
                                customTheme = customTheme,
                                accentColor = accentColor,
                                onClick = { onOpenFolderAsChannel(summary.folderName) }
                            )
                        }
                        item(span = { GridItemSpan(cols) }, key = "local_channels_load_more") {
                            LocalMediaLoadMoreButton(
                                accentColor = accentColor,
                                onClick = {
                                    visibleCount += 25
                                    onLoadMore()
                                }
                            )
                        }
                    }
                }
            } else {
                AutoLoadMoreOnScrollEffect(
                    listState = listState,
                    itemCount = pagedFolderSummaries.size,
                    isLoading = isScanning,
                    hasMore = visibleCount < folderSummaries.size,
                    resetKey = Triple("channels_list", searchQuery, sortOption),
                    onLoadMore = {
                        visibleCount += 25
                    }
                )
                LazyColumn(
                    state = listState,
                    flingBehavior = smoothFling,
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("local_media_channels")
                ) {
                    items(pagedFolderSummaries, key = { it.folderName }, contentType = { "local_channel_item" }) { summary ->
                        LocalFolderChannelListCard(
                            summary = summary,
                            customTheme = customTheme,
                            accentColor = accentColor,
                            onClick = { onOpenFolderAsChannel(summary.folderName) }
                        )
                    }
                    item(key = "local_channels_load_more") {
                        LocalMediaLoadMoreButton(
                            accentColor = accentColor,
                            onClick = {
                                visibleCount += 25
                                onLoadMore()
                            }
                        )
                    }
                }
            }
        } else if (renderFoldersView) {
            val smoothFling = rememberSmoothFlingBehavior()
            val activeFolder = selectedFolderName?.let { name ->
                folderSummaries.firstOrNull { it.folderName == name }
            }
            if (activeFolder != null) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        color = customTheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.6.dp, customTheme.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("local_folder_header")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            IconButton(
                                onClick = { selectedFolderName = null },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("local_folder_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "العودة للمجلدات",
                                    tint = accentColor
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeFolder.folderName,
                                    color = customTheme.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeFolder.files.size} ملف",
                                    color = customTheme.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    val pagedFolderFiles = remember(activeFolder.files, visibleCount) {
                        activeFolder.files.take(visibleCount)
                    }
                    val revealedFolderFilesCount = rememberProgressiveVisibleCount(
                        totalCount = pagedFolderFiles.size,
                        resetKey = Triple(activeFolder.folderName, useGridLayout, searchQuery)
                    )
                    val progressiveFolderFiles = remember(pagedFolderFiles, revealedFolderFilesCount) {
                        pagedFolderFiles.take(revealedFolderFilesCount)
                    }
                    if (useGridLayout) {
                        val folderFilesGridState = rememberLazyGridState()
                        AutoLoadMoreOnScrollEffect(
                            gridState = folderFilesGridState,
                            itemCount = progressiveFolderFiles.size,
                            isLoading = isScanning,
                            hasMore = visibleCount < activeFolder.files.size,
                            resetKey = Triple(activeFolder.folderName, useGridLayout, searchQuery),
                            onLoadMore = {
                                visibleCount += 25
                            }
                        )
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val cols = if (maxWidth >= 600.dp) 3 else 2
                            LazyVerticalGrid(
                                state = folderFilesGridState,
                                columns = GridCells.Fixed(cols),
                                flingBehavior = smoothFling,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(top = 2.dp, bottom = 96.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("local_media_folder_files")
                            ) {
                                gridItemsIndexed(progressiveFolderFiles, key = { idx, it -> "${it.id}_$idx" }, contentType = { _, _ -> "local_grid_item" }) { _, file ->
                                    ProgressiveRevealBox {
                                        AutoLocalMediaGridCard(
                                            file = file,
                                            customTheme = customTheme,
                                            accentColor = accentColor,
                                            onPlay = {
                                                onPlayMediaFileFromContext?.invoke(file, activeFolder.files, activeFolder.folderName)
                                                    ?: onPlayMediaFile(file)
                                            },
                                            onDelete = { onDeleteLocalFile(file.id) },
                                            activeAddons = activeAddons,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = file.id in selectedFileIds,
                                            onToggleSelect = {
                                                selectedFileIds = if (file.id in selectedFileIds) selectedFileIds - file.id else selectedFileIds + file.id
                                            },
                                            onStartMultiSelect = { selectedFileIds = selectedFileIds + file.id },
                                            onRequestRename = {
                                                renameTarget = file
                                                renameInput = file.displayName
                                            },
                                            onShowInfo = { onOpenMediaInfo(MediaTargetItem.fromLocalFile(file)) },
                                            onShare = { onShareMedia(MediaTargetItem.fromLocalFile(file)) },
                                            onMoveToFolder = { onMoveMediaToFolder(MediaTargetItem.fromLocalFile(file)) },
                                            onConvertToAudio = { onOpenAudioStudio(MediaTargetItem.fromLocalFile(file)) },
                                            onQuickTrimVideo = { onOpenVideoEditor(MediaTargetItem.fromLocalFile(file)) },
                                            onOpenProMontage = { onOpenProMontage(MediaTargetItem.fromLocalFile(file)) },
                                            onHideToVault = { onHideMediaToVault(MediaTargetItem.fromLocalFile(file)) }
                                        )
                                    }
                                }
                                item(span = { GridItemSpan(cols) }, key = "local_folder_files_load_more") {
                                    LocalMediaLoadMoreButton(
                                        accentColor = accentColor,
                                        onClick = {
                                            visibleCount += 25
                                            onLoadMore()
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        val folderFilesListState = rememberLazyListState()
                        AutoLoadMoreOnScrollEffect(
                            listState = folderFilesListState,
                            itemCount = progressiveFolderFiles.size,
                            isLoading = isScanning,
                            hasMore = visibleCount < activeFolder.files.size,
                            resetKey = Triple(activeFolder.folderName, useGridLayout, searchQuery),
                            onLoadMore = {
                                visibleCount += 25
                            }
                        )
                        LazyColumn(
                            state = folderFilesListState,
                            flingBehavior = smoothFling,
                            contentPadding = PaddingValues(top = 2.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("local_media_folder_files")
                        ) {
                            itemsIndexed(progressiveFolderFiles, key = { idx, it -> "${it.id}_$idx" }, contentType = { _, _ -> "local_list_item" }) { _, file ->
                                ProgressiveRevealBox {
                                    AutoLocalMediaListCard(
                                        file = file,
                                        customTheme = customTheme,
                                        accentColor = accentColor,
                                        onPlay = {
                                            onPlayMediaFileFromContext?.invoke(file, activeFolder.files, activeFolder.folderName)
                                                ?: onPlayMediaFile(file)
                                        },
                                        onDelete = { onDeleteLocalFile(file.id) },
                                        activeAddons = activeAddons,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = file.id in selectedFileIds,
                                        onToggleSelect = {
                                            selectedFileIds = if (file.id in selectedFileIds) selectedFileIds - file.id else selectedFileIds + file.id
                                        },
                                        onStartMultiSelect = { selectedFileIds = selectedFileIds + file.id },
                                        onRequestRename = {
                                            renameTarget = file
                                            renameInput = file.displayName
                                        },
                                        onShowInfo = { onOpenMediaInfo(MediaTargetItem.fromLocalFile(file)) },
                                        onShare = { onShareMedia(MediaTargetItem.fromLocalFile(file)) },
                                        onMoveToFolder = { onMoveMediaToFolder(MediaTargetItem.fromLocalFile(file)) },
                                        onConvertToAudio = { onOpenAudioStudio(MediaTargetItem.fromLocalFile(file)) },
                                        onQuickTrimVideo = { onOpenVideoEditor(MediaTargetItem.fromLocalFile(file)) },
                                        onOpenProMontage = { onOpenProMontage(MediaTargetItem.fromLocalFile(file)) },
                                        onHideToVault = { onHideMediaToVault(MediaTargetItem.fromLocalFile(file)) }
                                    )
                                }
                            }
                            item(key = "local_folder_files_load_more") {
                                LocalMediaLoadMoreButton(
                                    accentColor = accentColor,
                                    onClick = {
                                        visibleCount += 25
                                        onLoadMore()
                                    }
                                )
                            }
                        }
                    }
                }
            } else if (useGridLayout) {
                AutoLoadMoreOnScrollEffect(
                    gridState = gridState,
                    itemCount = progressiveFolders.size,
                    isLoading = isScanning,
                    hasMore = visibleCount < folderSummaries.size,
                    resetKey = Triple("folders_grid", searchQuery, sortOption),
                    onLoadMore = {
                        visibleCount += 25
                    }
                )
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val cols = if (maxWidth >= 600.dp) 3 else 2
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(cols),
                        flingBehavior = smoothFling,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("local_media_folders")
                    ) {
                        gridItems(progressiveFolders, key = { it.folderName }, contentType = { "local_folder_grid_item" }) { summary ->
                            ProgressiveRevealBox {
                                LocalFolderGridCard(
                                    summary = summary,
                                    customTheme = customTheme,
                                    accentColor = accentColor,
                                    onClick = { selectedFolderName = summary.folderName }
                                )
                            }
                        }
                        item(span = { GridItemSpan(cols) }, key = "local_folders_load_more") {
                            LocalMediaLoadMoreButton(
                                accentColor = accentColor,
                                onClick = {
                                    visibleCount += 25
                                    onLoadMore()
                                }
                            )
                        }
                    }
                }
            } else {
                AutoLoadMoreOnScrollEffect(
                    listState = listState,
                    itemCount = progressiveFolders.size,
                    isLoading = isScanning,
                    hasMore = visibleCount < folderSummaries.size,
                    resetKey = Triple("folders_list", searchQuery, sortOption),
                    onLoadMore = {
                        visibleCount += 25
                    }
                )
                LazyColumn(
                    state = listState,
                    flingBehavior = smoothFling,
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("local_media_folders")
                ) {
                    items(progressiveFolders, key = { it.folderName }, contentType = { "local_folder_item" }) { summary ->
                        ProgressiveRevealBox {
                            LocalFolderSummaryCard(
                                summary = summary,
                                customTheme = customTheme,
                                accentColor = accentColor,
                                onClick = { selectedFolderName = summary.folderName }
                            )
                        }
                    }
                    item(key = "local_folders_load_more") {
                        LocalMediaLoadMoreButton(
                            accentColor = accentColor,
                            onClick = {
                                visibleCount += 25
                                onLoadMore()
                            }
                        )
                    }
                }
            }
        } else if (useGridLayout) {
            val smoothFling = rememberSmoothFlingBehavior()
            AutoLoadMoreOnScrollEffect(
                gridState = gridState,
                itemCount = progressiveFiles.size,
                isLoading = isScanning,
                hasMore = visibleCount < displayedFiles.size,
                resetKey = Triple("files_grid", searchQuery, sortOption to reelFilter),
                onLoadMore = {
                    visibleCount += 25
                }
            )
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val cols = if (maxWidth >= 600.dp) 3 else 2
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(cols),
                    flingBehavior = smoothFling,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("local_media_grid")
                ) {
                    gridItemsIndexed(progressiveFiles, key = { idx, it -> "${it.id}_$idx" }, contentType = { _, _ -> "local_grid_item" }) { _, file ->
                        ProgressiveRevealBox {
                            AutoLocalMediaGridCard(
                                file = file,
                                customTheme = customTheme,
                                accentColor = accentColor,
                                onPlay = {
                                    val scopeFolder = if (!isSearching && (displayMode == LocalMediaDisplayMode.CHANNELS || sortOption == LocalMediaSortOption.FOLDER)) {
                                        file.folderName
                                    } else null
                                    onPlayMediaFileFromContext?.invoke(file, displayedFiles, scopeFolder)
                                        ?: onPlayMediaFile(file)
                                },
                                onDelete = { onDeleteLocalFile(file.id) },
                                isHighlightedLastPlayed = !highlightedLastPlayedSongId.isNullOrBlank() &&
                                    (highlightedLastPlayedSongId == "local_${file.id}" || highlightedLastPlayedSongId == file.id),
                                activeAddons = activeAddons,
                                isSelectionMode = isSelectionMode,
                                isSelected = file.id in selectedFileIds,
                                onToggleSelect = {
                                    selectedFileIds = if (file.id in selectedFileIds) selectedFileIds - file.id else selectedFileIds + file.id
                                },
                                onStartMultiSelect = { selectedFileIds = selectedFileIds + file.id },
                                onRequestRename = {
                                    renameTarget = file
                                    renameInput = file.displayName
                                },
                                onShowInfo = { onOpenMediaInfo(MediaTargetItem.fromLocalFile(file)) },
                                onShare = { onShareMedia(MediaTargetItem.fromLocalFile(file)) },
                                onMoveToFolder = { onMoveMediaToFolder(MediaTargetItem.fromLocalFile(file)) },
                                onConvertToAudio = { onOpenAudioStudio(MediaTargetItem.fromLocalFile(file)) },
                                onQuickTrimVideo = { onOpenVideoEditor(MediaTargetItem.fromLocalFile(file)) },
                                onOpenProMontage = { onOpenProMontage(MediaTargetItem.fromLocalFile(file)) },
                                onHideToVault = { onHideMediaToVault(MediaTargetItem.fromLocalFile(file)) }
                            )
                        }
                    }
                    item(span = { GridItemSpan(cols) }, key = "local_grid_load_more") {
                        LocalMediaLoadMoreButton(
                            accentColor = accentColor,
                            onClick = {
                                visibleCount += 25
                                onLoadMore()
                            }
                        )
                    }
                    item(span = { GridItemSpan(cols) }) {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        } else {
            val smoothFling = rememberSmoothFlingBehavior()
            AutoLoadMoreOnScrollEffect(
                listState = listState,
                itemCount = progressiveFiles.size,
                isLoading = isScanning,
                hasMore = visibleCount < displayedFiles.size,
                resetKey = Triple("files_list", searchQuery, sortOption to reelFilter),
                onLoadMore = {
                    visibleCount += 25
                }
            )
            LazyColumn(
                state = listState,
                flingBehavior = smoothFling,
                contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("local_media_list")
            ) {
                itemsIndexed(progressiveFiles, key = { idx, it -> "${it.id}_$idx" }, contentType = { _, _ -> "local_list_item" }) { _, file ->
                    ProgressiveRevealBox {
                        AutoLocalMediaListCard(
                            file = file,
                            customTheme = customTheme,
                            accentColor = accentColor,
                            onPlay = {
                                val scopeFolder = if (!isSearching && (displayMode == LocalMediaDisplayMode.CHANNELS || sortOption == LocalMediaSortOption.FOLDER)) {
                                    file.folderName
                                } else null
                                onPlayMediaFileFromContext?.invoke(file, displayedFiles, scopeFolder)
                                    ?: onPlayMediaFile(file)
                            },
                            onDelete = { onDeleteLocalFile(file.id) },
                            isHighlightedLastPlayed = !highlightedLastPlayedSongId.isNullOrBlank() &&
                                (highlightedLastPlayedSongId == "local_${file.id}" || highlightedLastPlayedSongId == file.id),
                            activeAddons = activeAddons,
                            isSelectionMode = isSelectionMode,
                            isSelected = file.id in selectedFileIds,
                            onToggleSelect = {
                                selectedFileIds = if (file.id in selectedFileIds) selectedFileIds - file.id else selectedFileIds + file.id
                            },
                            onStartMultiSelect = { selectedFileIds = selectedFileIds + file.id },
                            onRequestRename = {
                                renameTarget = file
                                renameInput = file.displayName
                            },
                            onShowInfo = { onOpenMediaInfo(MediaTargetItem.fromLocalFile(file)) },
                            onShare = { onShareMedia(MediaTargetItem.fromLocalFile(file)) },
                            onMoveToFolder = { onMoveMediaToFolder(MediaTargetItem.fromLocalFile(file)) },
                            onConvertToAudio = { onOpenAudioStudio(MediaTargetItem.fromLocalFile(file)) },
                            onQuickTrimVideo = { onOpenVideoEditor(MediaTargetItem.fromLocalFile(file)) },
                            onOpenProMontage = { onOpenProMontage(MediaTargetItem.fromLocalFile(file)) },
                            onHideToVault = { onHideMediaToVault(MediaTargetItem.fromLocalFile(file)) }
                        )
                    }
                }
                item(key = "local_list_load_more") {
                    LocalMediaLoadMoreButton(
                        accentColor = accentColor,
                        onClick = {
                            visibleCount += 25
                            onLoadMore()
                        }
                    )
                }
            }
        }
        }
        }

        if (resumeTargetLocalFile != null) {
            SmallFloatingActionButton(
                onClick = {
                    onResumeLastPlayedLocalFile?.invoke(resumeTargetLocalFile)
                        ?: onPlayMediaFile(resumeTargetLocalFile)
                },
                shape = CircleShape,
                containerColor = accentColor,
                contentColor = Color.White,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 6.dp,
                    pressedElevation = 10.dp
                ),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = if (hasMiniPlayerVisible) 84.dp else 18.dp)
                    .size(48.dp)
                    .testTag("local_media_resume_last_fab")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "متابعة تشغيل آخر فيديو محلي",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = customTheme.surface,
            title = {
                Text(
                    text = "إعادة تسمية الملف المحلي",
                    color = customTheme.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text("الاسم الجديد", fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = customTheme.border,
                        focusedTextColor = customTheme.textPrimary,
                        unfocusedTextColor = customTheme.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("local_rename_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = renameInput.trim()
                        if (cleaned.isNotEmpty()) {
                            onRenameLocalFile(target, cleaned)
                        }
                        renameTarget = null
                    },
                    enabled = renameInput.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                    modifier = Modifier.testTag("local_rename_confirm")
                ) {
                    Text("حفظ", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { renameTarget = null },
                    modifier = Modifier.testTag("local_rename_cancel")
                ) {
                    Text("إلغاء", color = customTheme.textSecondary)
                }
            }
        )
    }

    if (showSortMenu) {
        LocalSortGridSettingsDialog(
            customTheme = customTheme,
            accentColor = accentColor,
            useGridLayout = useGridLayout,
            showFoldersView = showFoldersView,
            showChannelsView = showChannelsView,
            sortOption = sortOption,
            sortAscending = sortAscending,
            hideUnderOneMinute = hideUnderOneMinute,
            onSelectLayout = { targetLayout ->
                onLayoutModeChange(targetLayout)
            },
            onSelectContentMode = { targetDisplay ->
                selectedFolderName = null
                onDisplayModeChange(targetDisplay)
                if (layoutMode == LocalMediaLayoutMode.FOLDERS) {
                    onLayoutModeChange(LocalMediaLayoutMode.GRID)
                }
            },
            onSelectSortOption = { opt ->
                onSortOptionChange(opt)
            },
            onToggleAscending = {
                onSortAscendingChange(!sortAscending)
            },
            onToggleHideUnderOneMinute = { next ->
                onHideUnderOneMinuteChange(next)
            },
            onPickVideos = {
                showSortMenu = false
                pickVideosLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            onPickVideoFiles = {
                showSortMenu = false
                pickAudioVideoLauncher.launch(arrayOf("video/*"))
            },
            onPickFolder = {
                showSortMenu = false
                pickFolderLauncher.launch(null)
            },
            grantedFolderUris = grantedFolderUris,
            onRemoveGrantedFolder = onRemoveGrantedFolder,
            onClearAllGrantedFolders = onClearAllGrantedFolders,
            onAutoScanDevice = {
                showSortMenu = false
                onLoadMore()
            },
            onDismiss = { showSortMenu = false }
        )
    }
}

internal fun formatGrantedLocalFolderLabel(uriString: String): String {
    val decoded = runCatching { android.net.Uri.decode(uriString.trim()) }.getOrDefault(uriString.trim())
    val afterTree = decoded.substringAfter("/tree/", decoded).substringAfter("/document/", decoded)
    val afterVolume = afterTree.substringAfter(':', afterTree).trim('/').trim()
    if (afterVolume.isNotBlank()) {
        return afterVolume.split('/').filter { it.isNotBlank() }.joinToString(" / ")
    }
    return decoded.substringAfterLast('/').ifBlank { "مجلد مرتبط" }
}

@Composable
private fun LocalSortGridSettingsDialog(
    customTheme: CustomThemePalette,
    accentColor: Color,
    useGridLayout: Boolean,
    showFoldersView: Boolean,
    showChannelsView: Boolean,
    sortOption: LocalMediaSortOption,
    sortAscending: Boolean,
    hideUnderOneMinute: Boolean,
    onSelectLayout: (LocalMediaLayoutMode) -> Unit,
    onSelectContentMode: (LocalMediaDisplayMode) -> Unit,
    onSelectSortOption: (LocalMediaSortOption) -> Unit,
    onToggleAscending: () -> Unit,
    onToggleHideUnderOneMinute: (Boolean) -> Unit,
    onPickVideos: () -> Unit,
    onPickVideoFiles: () -> Unit,
    onPickFolder: () -> Unit,
    grantedFolderUris: List<String> = emptyList(),
    onRemoveGrantedFolder: (String) -> Unit = {},
    onClearAllGrantedFolders: () -> Unit = {},
    onAutoScanDevice: () -> Unit,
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
                .testTag("local_sort_settings_dialog")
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
                            text = "إعدادات الفرز والعرض",
                            color = customTheme.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("local_sort_settings_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = customTheme.textSecondary
                        )
                    }
                }

                // 1. نوع العرض الموحّد (عرض الشبكة / عرض القائمة)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "نوع العرض (موحّد)",
                        color = customTheme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LocalSettingsGridTile(
                            title = "عرض الشبكة",
                            icon = Icons.Default.GridView,
                            selected = useGridLayout,
                            accentColor = accentColor,
                            customTheme = customTheme,
                            onClick = { onSelectLayout(LocalMediaLayoutMode.GRID) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("local_media_layout_grid")
                        )
                        LocalSettingsGridTile(
                            title = "عرض القائمة",
                            icon = Icons.AutoMirrored.Filled.ViewList,
                            selected = !useGridLayout,
                            accentColor = accentColor,
                            customTheme = customTheme,
                            onClick = { onSelectLayout(LocalMediaLayoutMode.LIST) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("local_media_layout_list")
                        )
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

                // 2. فرز حسب المحتوى: يعرض فيديو أو مجلدات أو عرض كقنوات
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "فرز حسب العرض",
                        color = customTheme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LocalSettingsGridTile(
                            title = "فيديو",
                            icon = Icons.Default.VideoLibrary,
                            selected = !showFoldersView && !showChannelsView,
                            accentColor = accentColor,
                            customTheme = customTheme,
                            onClick = { onSelectContentMode(LocalMediaDisplayMode.FILES) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("local_display_mode_files")
                        )
                        LocalSettingsGridTile(
                            title = "مجلدات",
                            icon = Icons.Default.Folder,
                            selected = showFoldersView,
                            accentColor = accentColor,
                            customTheme = customTheme,
                            onClick = { onSelectContentMode(LocalMediaDisplayMode.FOLDERS) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("local_display_mode_folders")
                        )
                    }
                    LocalSettingsGridTile(
                        title = "عرض كقنوات",
                        icon = Icons.Default.Subscriptions,
                        selected = showChannelsView,
                        accentColor = accentColor,
                        customTheme = customTheme,
                        onClick = { onSelectContentMode(LocalMediaDisplayMode.CHANNELS) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("local_display_mode_channels")
                    )
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

                // 3. فرز يعرض أولاً (تاريخ التعديل، التاريخ، الأحدث، الأقدم، الاسم، الحجم، المدة)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "يعرض أولاً حسب",
                        color = customTheme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val sortRows = remember { LocalMediaSortOption.localFileOptions.chunked(2) }
                    sortRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { opt ->
                                LocalSettingsGridTile(
                                    title = opt.titleArabic,
                                    icon = null,
                                    selected = sortOption == opt,
                                    accentColor = accentColor,
                                    customTheme = customTheme,
                                    onClick = { onSelectSortOption(opt) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("local_sort_option_${opt.name.lowercase()}")
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Surface(
                        onClick = onToggleAscending,
                        color = customTheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.7.dp, customTheme.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("local_sort_direction_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (sortAscending) "اتجاه الفرز: تصاعدي (الأقدم/الأصغر أولاً)" else "اتجاه الفرز: تنازلي (الأحدث/الأكبر أولاً)",
                                    color = customTheme.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

                // 4. زر إخفاء الفيديوهات التي تقل مدتها عن دقيقة
                Surface(
                    onClick = { onToggleHideUnderOneMinute(!hideUnderOneMinute) },
                    color = if (hideUnderOneMinute) accentColor.copy(alpha = 0.12f) else customTheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (hideUnderOneMinute) 1.dp else 0.7.dp,
                        color = if (hideUnderOneMinute) accentColor else customTheme.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("local_hide_short_videos_toggle")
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
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "إخفاء الفيديوهات الأقل من دقيقة",
                                    color = customTheme.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "إخفاء المقاطع القصيرة التي تقل مدتها عن 60 ثانية",
                                    color = customTheme.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = hideUnderOneMinute,
                            onCheckedChange = null,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentColor
                            )
                        )
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

                // 5. خيارات إضافة الفيديو وربط مجلد وملف فيديو والفحص التلقائي
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "إضافة وفحص ملفات الجهاز",
                        color = customTheme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Surface(
                        onClick = onAutoScanDevice,
                        color = accentColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("local_auto_scan_device_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "فحص كل ملفات الجهاز تلقائياً",
                                color = accentColor,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickVideos,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("local_pick_videos_button")
                        ) {
                            Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إضافة فيديو", color = customTheme.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = onPickVideoFiles,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("local_pick_audio_video_button")
                        ) {
                            Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ربط ملف فيديو", color = customTheme.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = onPickFolder,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("local_pick_folder_button")
                    ) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = accentColor, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ربط مجلد", color = customTheme.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    if (grantedFolderUris.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("local_linked_folders_section")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "المجلدات المرتبطة (${grantedFolderUris.size})",
                                    color = customTheme.textSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (grantedFolderUris.size > 1) {
                                    TextButton(
                                        onClick = onClearAllGrantedFolders,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("local_unlink_all_folders_button")
                                    ) {
                                        Text(
                                            text = "إزالة ربط الكل",
                                            color = YouTubeRed,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            grantedFolderUris.forEachIndexed { idx, folderUri ->
                                val folderLabel = remember(folderUri) {
                                    formatGrantedLocalFolderLabel(folderUri)
                                }
                                Surface(
                                    color = customTheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(0.7.dp, customTheme.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("local_linked_folder_row_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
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
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = folderLabel,
                                                color = customTheme.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRemoveGrantedFolder(folderUri) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("local_unlink_folder_$idx")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LinkOff,
                                                contentDescription = "إزالة ربط المجلد $folderLabel",
                                                tint = YouTubeRed,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("local_sort_settings_done_button")
                ) {
                    Text("تم", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun LocalSettingsGridTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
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
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) accentColor else customTheme.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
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

@Composable
private fun LocalMediaLoadMoreButton(
    accentColor: Color,
    onClick: () -> Unit
) {
    AutoLoadMoreMisterFooter(
        testTag = "local_media_load_more_button",
        accentColor = accentColor,
        onLoadMore = onClick
    )
}

@Composable
private fun LocalFolderGridCard(
    summary: LocalFolderSummary,
    customTheme: CustomThemePalette,
    accentColor: Color,
    onClick: () -> Unit
) {
    val sizeLabel = remember(summary.totalSizeBytes) {
        if (summary.totalSizeBytes > 0L) LocalMediaScanner.formatFileSize(summary.totalSizeBytes) else ""
    }
    val breakdown = buildList {
        add("${summary.files.size} ملف")
        if (sizeLabel.isNotBlank()) add(sizeLabel)
    }.joinToString(" • ")
    val previewFile = remember(summary.files) {
        summary.files.firstOrNull {
            LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" && it.thumbnailLocalPath.isNotBlank()
        } ?: summary.files.firstOrNull { it.thumbnailLocalPath.isNotBlank() }
            ?: summary.files.firstOrNull { LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" }
            ?: summary.files.firstOrNull()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("local_folder_card_${summary.folderName}"),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.6.dp, customTheme.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (previewFile != null) {
                    RealMediaThumbnail(
                        uriString = previewFile.uriString,
                        localFilePath = previewFile.folderPath.takeIf { it.startsWith("/") },
                        thumbnailLocalPath = previewFile.thumbnailLocalPath.takeIf { it.isNotBlank() },
                        youtubeVideoId = "",
                        mediaType = LocalMediaScanner.resolveEntityMediaType(previewFile),
                        contentDescription = summary.folderName,
                        targetWidthDp = 280,
                        targetHeightDp = 158,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = summary.folderName,
                        tint = accentColor,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xBB000000))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = summary.folderName,
                    color = customTheme.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = breakdown,
                    color = customTheme.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LocalFolderSummaryCard(
    summary: LocalFolderSummary,
    customTheme: CustomThemePalette,
    accentColor: Color,
    onClick: () -> Unit
) {
    val sizeLabel = remember(summary.totalSizeBytes) {
        if (summary.totalSizeBytes > 0L) LocalMediaScanner.formatFileSize(summary.totalSizeBytes) else ""
    }
    val breakdown = buildList {
        add("${summary.files.size} فيديو")
        if (sizeLabel.isNotBlank()) add(sizeLabel)
    }.joinToString(" • ")

    val previewFile = remember(summary.files) {
        summary.files.firstOrNull {
            LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" && it.thumbnailLocalPath.isNotBlank()
        } ?: summary.files.firstOrNull { it.thumbnailLocalPath.isNotBlank() }
            ?: summary.files.firstOrNull { LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" }
            ?: summary.files.firstOrNull()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("local_folder_card_${summary.folderName}"),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.6.dp, customTheme.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp, 46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (previewFile != null) {
                    RealMediaThumbnail(
                        uriString = previewFile.uriString,
                        localFilePath = previewFile.folderPath.takeIf { it.startsWith("/") },
                        thumbnailLocalPath = previewFile.thumbnailLocalPath.takeIf { it.isNotBlank() },
                        youtubeVideoId = "",
                        mediaType = LocalMediaScanner.resolveEntityMediaType(previewFile),
                        contentDescription = summary.folderName,
                        targetWidthDp = 128,
                        targetHeightDp = 92,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(2.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xBB000000))
                            .padding(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = summary.folderName,
                        tint = accentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.folderName,
                    color = customTheme.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = breakdown,
                    color = customTheme.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "فتح المجلد",
                tint = customTheme.textSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun LocalFolderChannelGridCard(
    summary: LocalFolderSummary,
    customTheme: CustomThemePalette,
    accentColor: Color,
    onClick: () -> Unit
) {
    val shortsCount = remember(summary.files) {
        summary.files.count { it.heightPx > it.widthPx && it.widthPx > 0 }
    }
    val videosCount = (summary.files.size - shortsCount).coerceAtLeast(0)
    val breakdown = buildList {
        if (videosCount > 0) add("$videosCount فيديو")
        if (shortsCount > 0) add("$shortsCount ريلز")
        if (isEmpty()) add("${summary.files.size} فيديو")
    }.joinToString(" • ")
    val previewFile = remember(summary.files) {
        summary.files.firstOrNull {
            LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" && it.thumbnailLocalPath.isNotBlank()
        } ?: summary.files.firstOrNull { it.thumbnailLocalPath.isNotBlank() }
            ?: summary.files.firstOrNull { LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" }
            ?: summary.files.firstOrNull()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("local_channel_card_${summary.folderName}"),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.7.dp, customTheme.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(2.dp, accentColor.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (previewFile != null) {
                    RealMediaThumbnail(
                        uriString = previewFile.uriString,
                        localFilePath = previewFile.folderPath.takeIf { it.startsWith("/") },
                        thumbnailLocalPath = previewFile.thumbnailLocalPath.takeIf { it.isNotBlank() },
                        youtubeVideoId = "",
                        mediaType = LocalMediaScanner.resolveEntityMediaType(previewFile),
                        contentDescription = "قناة ${summary.folderName}",
                        targetWidthDp = 132,
                        targetHeightDp = 132,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Subscriptions,
                        contentDescription = "قناة ${summary.folderName}",
                        tint = accentColor,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = summary.folderName,
                color = customTheme.textPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = breakdown,
                color = customTheme.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun LocalFolderChannelListCard(
    summary: LocalFolderSummary,
    customTheme: CustomThemePalette,
    accentColor: Color,
    onClick: () -> Unit
) {
    val shortsCount = remember(summary.files) {
        summary.files.count { it.heightPx > it.widthPx && it.widthPx > 0 }
    }
    val videosCount = (summary.files.size - shortsCount).coerceAtLeast(0)
    val sizeLabel = remember(summary.totalSizeBytes) {
        if (summary.totalSizeBytes > 0L) LocalMediaScanner.formatFileSize(summary.totalSizeBytes) else ""
    }
    val breakdown = buildList {
        add("قناة محلية")
        if (videosCount > 0) add("$videosCount فيديو")
        if (shortsCount > 0) add("$shortsCount ريلز")
        if (videosCount == 0 && shortsCount == 0) add("${summary.files.size} فيديو")
        if (sizeLabel.isNotBlank()) add(sizeLabel)
    }.joinToString(" • ")

    val previewFile = remember(summary.files) {
        summary.files.firstOrNull {
            LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" && it.thumbnailLocalPath.isNotBlank()
        } ?: summary.files.firstOrNull { it.thumbnailLocalPath.isNotBlank() }
            ?: summary.files.firstOrNull { LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" }
            ?: summary.files.firstOrNull()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("local_channel_card_${summary.folderName}"),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.7.dp, customTheme.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.8.dp, accentColor.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (previewFile != null) {
                    RealMediaThumbnail(
                        uriString = previewFile.uriString,
                        localFilePath = previewFile.folderPath.takeIf { it.startsWith("/") },
                        thumbnailLocalPath = previewFile.thumbnailLocalPath.takeIf { it.isNotBlank() },
                        youtubeVideoId = "",
                        mediaType = LocalMediaScanner.resolveEntityMediaType(previewFile),
                        contentDescription = "قناة ${summary.folderName}",
                        targetWidthDp = 112,
                        targetHeightDp = 112,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Subscriptions,
                        contentDescription = "قناة ${summary.folderName}",
                        tint = accentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.folderName,
                    color = customTheme.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = breakdown,
                    color = customTheme.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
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
                        imageVector = Icons.Default.Subscriptions,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "قناة",
                        color = accentColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AutoLocalMediaGridCard(
    file: LocalFileEntity,
    customTheme: CustomThemePalette,
    accentColor: Color,
    onPlay: () -> Unit,
    onDelete: () -> Unit = {},
    isHighlightedLastPlayed: Boolean = false,
    activeAddons: Set<AppAddonId> = emptySet(),
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onStartMultiSelect: () -> Unit = {},
    onRequestRename: () -> Unit = {},
    onShowInfo: () -> Unit = {},
    onShare: () -> Unit = {},
    onMoveToFolder: () -> Unit = {},
    onConvertToAudio: () -> Unit = {},
    onQuickTrimVideo: () -> Unit = {},
    onOpenProMontage: () -> Unit = {},
    onHideToVault: () -> Unit = {}
) {
    val mediaType = LocalMediaScanner.resolveEntityMediaType(file)
    val displayTitle = remember(file.displayName) {
        com.example.data.DownloadFolderManager
            .cleanRecognizedVideoTitle(file.displayName)
            .ifBlank { file.displayName }
    }
    val recognizedChannelName = remember(file.publisherName) {
        com.example.data.DownloadedVideoRecognizer.sanitizeChannelName(file.publisherName)
    }
    val isRecognizedDownload = remember(file.id, file.displayName, file.uriString, file.folderPath) {
        file.id.startsWith("dl_local_") ||
            com.example.data.DownloadFolderManager.hasFullVideoSuffix(file.displayName) ||
            com.example.data.DownloadFolderManager.hasFullVideoSuffix(file.uriString) ||
            com.example.data.DownloadFolderManager.hasFullVideoSuffix(file.folderPath)
    }
    val sizeLabel = remember(file.sizeBytes, file.sizeFormatted) {
        if (file.sizeFormatted.isNotBlank()) file.sizeFormatted else LocalMediaScanner.formatFileSize(file.sizeBytes)
    }
    val durationLabel = rememberResolvedVideoDuration(
        uriString = file.uriString,
        localFilePath = file.folderPath.takeIf { it.startsWith("/") },
        initialDurationMs = file.durationMs,
        initialFormatted = file.durationFormatted
    )
    val gridFormattedDate = remember(file.dateModified, file.addedAt) {
        val ts = if (file.dateModified > 0L) file.dateModified else file.addedAt
        com.example.data.RahmaCatalog.formatRelativePublishTime("", timestampMs = ts)
    }
    var showMenu by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = { if (isSelectionMode) onToggleSelect() else onPlay() },
                    onLongClick = { if (isSelectionMode) onToggleSelect() else showMenu = true }
                )
                .testTag("local_file_card_${file.id}"),
            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
            shape = RoundedCornerShape(14.dp),
            border = when {
                isSelected -> BorderStroke(2.dp, accentColor)
                isHighlightedLastPlayed -> BorderStroke(1.8.dp, accentColor.copy(alpha = 0.85f))
                else -> BorderStroke(0.6.dp, customTheme.border)
            }
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(customTheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    RealMediaThumbnail(
                        uriString = file.uriString,
                        localFilePath = file.folderPath.takeIf { it.startsWith("/") },
                        thumbnailLocalPath = file.thumbnailLocalPath.takeIf { it.isNotBlank() },
                        youtubeVideoId = "",
                        mediaType = mediaType,
                        contentDescription = file.displayName,
                        targetWidthDp = 320,
                        targetHeightDp = 180,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .size(36.dp)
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

                    VideoDurationAndAgeBadge(
                        durationLabel = durationLabel,
                        publishAgeLabel = gridFormattedDate,
                        compact = true,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                    )

                    if (isSelectionMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) accentColor else Color(0xB3000000))
                                .testTag("local_select_badge_${file.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "محدد",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xA6000000))
                            .clickable(onClick = { showMenu = true })
                            .testTag("local_grid_options_${file.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "خيارات ${file.displayName}",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                        text = displayTitle,
                        color = customTheme.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )
                    if (recognizedChannelName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = recognizedChannelName,
                            color = accentColor,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("local_file_channel_${file.id}")
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val gridSub = buildList {
                        if (isRecognizedDownload) add("تم التحميل")
                        if (sizeLabel.isNotBlank() && sizeLabel != "0 KB") add(sizeLabel)
                        if (gridFormattedDate.isNotBlank()) add(gridFormattedDate)
                    }.joinToString(" • ")
                    if (gridSub.isNotBlank()) {
                        Text(
                            text = gridSub,
                            color = customTheme.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            modifier = Modifier
                .background(customTheme.surface)
                .testTag("local_grid_options_menu_${file.id}")
        ) {
            DropdownMenuItem(
                text = { Text("تشغيل الفيديو", color = customTheme.textPrimary) },
                leadingIcon = {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = accentColor)
                },
                onClick = {
                    showMenu = false
                    onPlay()
                },
                modifier = Modifier.testTag("local_grid_option_play_${file.id}")
            )
            DropdownMenuItem(
                text = { Text("إعادة تسمية", color = customTheme.textPrimary) },
                leadingIcon = {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = accentColor)
                },
                onClick = {
                    showMenu = false
                    onRequestRename()
                },
                modifier = Modifier.testTag("local_grid_option_rename_${file.id}")
            )
            if (mediaType == "VIDEO" && !AppAddonId.PRO_MONTAGE_STUDIO.isComingSoon) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "تعديل وتصميم الفيديو",
                            color = AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.MovieCreation,
                            contentDescription = null,
                            tint = AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor
                        )
                    },
                    onClick = {
                        showMenu = false
                        onOpenProMontage()
                    },
                    modifier = Modifier.testTag("local_grid_option_video_editor_${file.id}")
                )
            }
            if (!AppAddonId.AUDIO_STUDIO.isComingSoon) {
                DropdownMenuItem(
                    text = { Text("تحويل إلى MP3", color = customTheme.textPrimary) },
                    leadingIcon = {
                        Icon(Icons.Default.AudioFile, contentDescription = null, tint = AppAddonId.PRO_MONTAGE_STUDIO.accentEndColor)
                    },
                    onClick = {
                        showMenu = false
                        onConvertToAudio()
                    },
                    modifier = Modifier.testTag("local_grid_option_audio_studio_${file.id}")
                )
            }
            DropdownMenuItem(
                text = { Text("معلومات الفيديو", color = customTheme.textPrimary) },
                leadingIcon = {
                    Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFF0EA5E9))
                },
                onClick = {
                    showMenu = false
                    onShowInfo()
                },
                modifier = Modifier.testTag("local_grid_option_info_${file.id}")
            )
            DropdownMenuItem(
                text = { Text("مشاركة الملف", color = customTheme.textPrimary) },
                leadingIcon = {
                    Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF2563EB))
                },
                onClick = {
                    showMenu = false
                    onShare()
                },
                modifier = Modifier.testTag("local_grid_option_share_${file.id}")
            )
            DropdownMenuItem(
                text = { Text("نقل إلى مجلد", color = customTheme.textPrimary) },
                leadingIcon = {
                    Icon(Icons.Default.DriveFileMove, contentDescription = null, tint = accentColor)
                },
                onClick = {
                    showMenu = false
                    onMoveToFolder()
                },
                modifier = Modifier.testTag("local_grid_option_move_${file.id}")
            )
            DropdownMenuItem(
                text = { Text("تحديد متعدد", color = customTheme.textPrimary) },
                leadingIcon = {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = accentColor)
                },
                onClick = {
                    showMenu = false
                    onStartMultiSelect()
                },
                modifier = Modifier.testTag("local_grid_option_multiselect_${file.id}")
            )
            if (AppAddonId.PRIVATE_VAULT in activeAddons) {
                DropdownMenuItem(
                    text = { Text("إخفاء في الخزنة", color = AppAddonId.PRIVATE_VAULT.accentStartColor) },
                    leadingIcon = {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = AppAddonId.PRIVATE_VAULT.accentStartColor)
                    },
                    onClick = {
                        showMenu = false
                        onHideToVault()
                    },
                    modifier = Modifier.testTag("local_grid_option_hide_vault_${file.id}")
                )
            }
            DropdownMenuItem(
                text = { Text("حذف الملف", color = YouTubeRed) },
                leadingIcon = {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = YouTubeRed)
                },
                onClick = {
                    showMenu = false
                    onDelete()
                },
                modifier = Modifier.testTag("local_grid_option_delete_${file.id}")
            )
        }
    }
}

@Composable
private fun AutoLocalMediaListCard(
    file: LocalFileEntity,
    customTheme: CustomThemePalette,
    accentColor: Color,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    isHighlightedLastPlayed: Boolean = false,
    activeAddons: Set<AppAddonId> = emptySet(),
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onStartMultiSelect: () -> Unit = {},
    onRequestRename: () -> Unit = {},
    onShowInfo: () -> Unit = {},
    onShare: () -> Unit = {},
    onMoveToFolder: () -> Unit = {},
    onConvertToAudio: () -> Unit = {},
    onQuickTrimVideo: () -> Unit = {},
    onOpenProMontage: () -> Unit = {},
    onHideToVault: () -> Unit = {}
) {
    val mediaType = LocalMediaScanner.resolveEntityMediaType(file)
    val displayTitle = remember(file.displayName) {
        com.example.data.DownloadFolderManager
            .cleanRecognizedVideoTitle(file.displayName)
            .ifBlank { file.displayName }
    }
    val recognizedChannelName = remember(file.publisherName) {
        com.example.data.DownloadedVideoRecognizer.sanitizeChannelName(file.publisherName)
    }
    val isRecognizedDownload = remember(file.id, file.displayName, file.uriString, file.folderPath) {
        file.id.startsWith("dl_local_") ||
            com.example.data.DownloadFolderManager.hasFullVideoSuffix(file.displayName) ||
            com.example.data.DownloadFolderManager.hasFullVideoSuffix(file.uriString) ||
            com.example.data.DownloadFolderManager.hasFullVideoSuffix(file.folderPath)
    }
    val durationLabel = rememberResolvedVideoDuration(
        uriString = file.uriString,
        localFilePath = file.folderPath.takeIf { it.startsWith("/") },
        initialDurationMs = file.durationMs,
        initialFormatted = file.durationFormatted
    )
    val sizeLabel = remember(file.sizeBytes, file.sizeFormatted) {
        if (file.sizeFormatted.isNotBlank()) file.sizeFormatted else LocalMediaScanner.formatFileSize(file.sizeBytes)
    }
    val formattedDate = remember(file.dateModified, file.addedAt) {
        val ts = if (file.dateModified > 0L) file.dateModified else file.addedAt
        com.example.data.RahmaCatalog.formatRelativePublishTime("", timestampMs = ts)
    }

    var showListMenu by remember(file.id) { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (isSelectionMode) onToggleSelect() else onPlay() }
            .testTag("local_file_card_${file.id}"),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        shape = RoundedCornerShape(12.dp),
        border = when {
            isSelected -> BorderStroke(2.dp, accentColor)
            isHighlightedLastPlayed -> BorderStroke(1.8.dp, accentColor.copy(alpha = 0.85f))
            else -> BorderStroke(0.5.dp, customTheme.border)
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp, 58.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(customTheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                RealMediaThumbnail(
                    uriString = file.uriString,
                    localFilePath = file.folderPath.takeIf { it.startsWith("/") },
                    thumbnailLocalPath = file.thumbnailLocalPath.takeIf { it.isNotBlank() },
                    youtubeVideoId = "",
                    mediaType = mediaType,
                    contentDescription = file.displayName,
                    targetWidthDp = 180,
                    targetHeightDp = 108,
                    modifier = Modifier.fillMaxSize()
                )
                VideoDurationAndAgeBadge(
                    durationLabel = durationLabel,
                    publishAgeLabel = formattedDate,
                    compact = true,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    color = customTheme.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp
                )
                if (recognizedChannelName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = recognizedChannelName,
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("local_file_channel_${file.id}")
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildList {
                        if (isRecognizedDownload) add("تم التحميل")
                        if (sizeLabel.isNotBlank() && sizeLabel != "0 KB") add(sizeLabel)
                        durationLabel?.takeIf { it.isNotBlank() }?.let { add(it) }
                        if (formattedDate.isNotBlank()) add(formattedDate)
                    }.joinToString(" • "),
                    color = customTheme.textSecondary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { showListMenu = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("local_list_options_${file.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "خيارات ${file.displayName}",
                        tint = customTheme.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = showListMenu,
                    onDismissRequest = { showListMenu = false },
                    modifier = Modifier
                        .background(customTheme.surface)
                        .testTag("local_list_options_menu_${file.id}")
                ) {
                    DropdownMenuItem(
                        text = { Text("إعادة تسمية", color = customTheme.textPrimary) },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = accentColor) },
                        onClick = {
                            showListMenu = false
                            onRequestRename()
                        },
                        modifier = Modifier.testTag("local_list_option_rename_${file.id}")
                    )
                    if (mediaType == "VIDEO" && !AppAddonId.PRO_MONTAGE_STUDIO.isComingSoon) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "تعديل وتصميم الفيديو",
                                    color = AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.MovieCreation,
                                    contentDescription = null,
                                    tint = AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor
                                )
                            },
                            onClick = {
                                showListMenu = false
                                onOpenProMontage()
                            },
                            modifier = Modifier.testTag("local_list_option_video_editor_${file.id}")
                        )
                    }
                    if (!AppAddonId.AUDIO_STUDIO.isComingSoon) {
                        DropdownMenuItem(
                            text = { Text("تحويل إلى MP3", color = customTheme.textPrimary) },
                            leadingIcon = { Icon(Icons.Default.AudioFile, contentDescription = null, tint = AppAddonId.PRO_MONTAGE_STUDIO.accentEndColor) },
                            onClick = {
                                showListMenu = false
                                onConvertToAudio()
                            },
                            modifier = Modifier.testTag("local_list_option_audio_studio_${file.id}")
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("معلومات الفيديو", color = customTheme.textPrimary) },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFF0EA5E9)) },
                        onClick = {
                            showListMenu = false
                            onShowInfo()
                        },
                        modifier = Modifier.testTag("local_list_option_info_${file.id}")
                    )
                    DropdownMenuItem(
                        text = { Text("مشاركة الملف", color = customTheme.textPrimary) },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF2563EB)) },
                        onClick = {
                            showListMenu = false
                            onShare()
                        },
                        modifier = Modifier.testTag("local_list_option_share_${file.id}")
                    )
                    DropdownMenuItem(
                        text = { Text("نقل إلى مجلد", color = customTheme.textPrimary) },
                        leadingIcon = { Icon(Icons.Default.DriveFileMove, contentDescription = null, tint = accentColor) },
                        onClick = {
                            showListMenu = false
                            onMoveToFolder()
                        },
                        modifier = Modifier.testTag("local_list_option_move_${file.id}")
                    )
                    DropdownMenuItem(
                        text = { Text("تحديد متعدد", color = customTheme.textPrimary) },
                        leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = accentColor) },
                        onClick = {
                            showListMenu = false
                            onStartMultiSelect()
                        },
                        modifier = Modifier.testTag("local_list_option_multiselect_${file.id}")
                    )
                    if (AppAddonId.PRIVATE_VAULT in activeAddons) {
                        DropdownMenuItem(
                            text = { Text("إخفاء في الخزنة", color = AppAddonId.PRIVATE_VAULT.accentStartColor) },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = AppAddonId.PRIVATE_VAULT.accentStartColor) },
                            onClick = {
                                showListMenu = false
                                onHideToVault()
                            },
                            modifier = Modifier.testTag("local_list_option_hide_vault_${file.id}")
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("حذف الملف", color = YouTubeRed) },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = YouTubeRed) },
                        onClick = {
                            showListMenu = false
                            onDelete()
                        },
                        modifier = Modifier.testTag("local_list_option_delete_${file.id}")
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("local_list_delete_${file.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "حذف ${file.displayName}",
                    tint = YouTubeRed.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
