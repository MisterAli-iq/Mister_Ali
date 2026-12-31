package com.example.ui.montage

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.addons.MediaProcessingEngine
import com.example.data.DownloadFolderManager
import com.example.data.local.LocalFileEntity
import com.example.data.local.RealMediaThumbnail
import com.example.data.remote.MediaStreamResolver
import com.example.model.DownloadStatus
import com.example.model.DownloadedMedia
import com.example.model.PreferredQuality
import com.example.model.Song
import com.example.montage.MontageBookmarkItem
import com.example.montage.MontagePickerPurpose
import com.example.ui.components.NativeMediaPlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MontagePickerSourceTab(val titleArabic: String) {
    HOME("الرئيسية"),
    LOCAL("الملفات المحلية"),
    DOWNLOADS("التنزيلات"),
    SEARCH("البحث"),
    SAVED("المحفوظات")
}

data class MontagePickableCandidate(
    val id: String,
    val title: String,
    val channelName: String,
    val durationFormatted: String,
    val durationMs: Long,
    val thumbnailUrl: String,
    val thumbnailLocalPath: String,
    val uriString: String,
    val localFilePath: String,
    val youtubeVideoId: String,
    val isRemote: Boolean,
    val sourceLabel: String
) {
    fun toBookmark(): MontageBookmarkItem = MontageBookmarkItem(
        id = id,
        title = title,
        channelName = channelName,
        durationFormatted = durationFormatted,
        durationMs = durationMs,
        thumbnailUrl = thumbnailUrl,
        thumbnailLocalPath = thumbnailLocalPath,
        uriString = uriString,
        localFilePath = localFilePath,
        youtubeVideoId = youtubeVideoId,
        isRemote = isRemote
    )
}

/**
 * Unified smart picker for BOTH "إضافة فيديو" and "اختيار الموسيقى" (audio from any video).
 * Features:
 * - 5 Sources: Home, Local Files, Downloads, Search, Quick-Pick Saved Bookmarks ("المحفوظات")
 * - Inline preview right inside the picker without opening the full player
 * - Mini action box beside every video with "اختيار" (downloads only after selecting) & "حفظ" (saves to quick-pick bookmarks)
 */
@OptIn(UnstableApi::class)
@Composable
fun MontageMediaPickerDialog(
    purpose: MontagePickerPurpose,
    homeSongs: List<Song>,
    localFiles: List<LocalFileEntity>,
    downloads: List<DownloadedMedia>,
    bookmarks: List<MontageBookmarkItem>,
    onSearchRemote: suspend (String) -> List<Song>,
    onToggleBookmark: (MontageBookmarkItem) -> Unit,
    onSelectCandidate: (MontagePickableCandidate) -> Unit,
    onDismiss: () -> Unit,
    isPreparingSelection: Boolean = false,
    preparingStatusText: String = ""
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val studioBg = Color(0xFF0A0B14)
    val studioSurface = Color(0xFF141726)
    val studioBorder = Color(0xFF2B304D)
    val accentPrimary = Color(0xFF7C3AED)
    val accentSecondary = Color(0xFFEC4899)
    val accentGold = Color(0xFFE5C07B)

    var activeTab by remember { mutableStateOf(MontagePickerSourceTab.HOME) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var remoteSearchResults by remember { mutableStateOf<List<Song>>(emptyList()) }

    // Inline preview state (plays right inside this dialog without opening the full player)
    var previewingItem by remember { mutableStateOf<MontagePickableCandidate?>(null) }
    var isResolvingPreview by remember { mutableStateOf(false) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var previewError by remember { mutableStateOf<String?>(null) }

    val previewExoPlayer = remember {
        runCatching {
            ExoPlayer.Builder(context)
                .setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, false)
                .build()
                .apply {
                    repeatMode = Player.REPEAT_MODE_ONE
                }
        }.getOrNull()
    }

    DisposableEffect(previewExoPlayer) {
        val player = previewExoPlayer
        if (player == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    isPreviewPlaying = isPlaying
                }
            }
            player.addListener(listener)
            onDispose {
                player.removeListener(listener)
                runCatching { player.release() }
            }
        }
    }

    // Start inline preview ONLY when user taps a video (never downloads the file!)
    LaunchedEffect(previewingItem?.id) {
        val target = previewingItem
        val player = previewExoPlayer
        previewError = null
        if (target == null) {
            runCatching {
                player?.pause()
                player?.clearMediaItems()
            }
            return@LaunchedEffect
        }
        isResolvingPreview = true
        val playableUrl = withContext(Dispatchers.IO) {
            val local = target.localFilePath.trim()
            if (local.isNotBlank() && (local.startsWith("/") || DownloadFolderManager.isContentUri(local))) {
                DownloadFolderManager.toPlayableUriString(local)
            } else if (!target.isRemote && target.uriString.isNotBlank()) {
                target.uriString
            } else if (target.youtubeVideoId.isNotBlank() || target.uriString.startsWith("http")) {
                runCatching {
                    val resolved = MediaStreamResolver.resolvePlayableStream(
                        sourceUrl = target.uriString.ifBlank { "https://www.youtube.com/watch?v=${target.youtubeVideoId}" },
                        preferredQuality = PreferredQuality.MEDIUM,
                        videoIdHint = target.youtubeVideoId
                    )
                    resolved.streamUrl
                }.getOrNull()
            } else {
                target.uriString
            }
        }
        isResolvingPreview = false
        if (!playableUrl.isNullOrBlank() && player != null) {
            runCatching {
                player.setMediaItem(MediaItem.fromUri(playableUrl))
                player.prepare()
                player.playWhenReady = true
            }.onFailure {
                previewError = "تعذر تشغيل المعاينة لهذا المقطع"
            }
        } else if (playableUrl.isNullOrBlank()) {
            previewError = "المعاينة الفورية غير متوفرة حالياً، يمكنك اختياره مباشرة"
        }
    }

    val bookmarkedIds = remember(bookmarks) { bookmarks.map { it.id }.toSet() }

    val homeCandidates = remember(homeSongs) {
        homeSongs.map { song ->
            val hasLocal = !song.localFilePath.isNullOrBlank()
            MontagePickableCandidate(
                id = song.id,
                title = song.arabicTitle.ifBlank { song.title },
                channelName = song.composer.ifBlank { song.sourcePlatform },
                durationFormatted = song.durationFormatted.ifBlank {
                    MediaProcessingEngine.formatDurationMs(song.durationSeconds * 1000L)
                },
                durationMs = (song.durationSeconds * 1000L).coerceAtLeast(10_000L),
                thumbnailUrl = song.thumbnailUrl.orEmpty(),
                thumbnailLocalPath = song.thumbnailLocalPath,
                uriString = song.externalUrl.orEmpty().ifBlank {
                    if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
                },
                localFilePath = song.localFilePath.orEmpty(),
                youtubeVideoId = song.youtubeVideoId,
                isRemote = !hasLocal,
                sourceLabel = "الرئيسية"
            )
        }
    }

    val localCandidates = remember(localFiles) {
        localFiles.map { file ->
            MontagePickableCandidate(
                id = file.id,
                title = file.displayName,
                channelName = file.folderName.ifBlank { "ملف محلي" },
                durationFormatted = file.durationFormatted.ifBlank { MediaProcessingEngine.formatDurationMs(file.durationMs) },
                durationMs = file.durationMs.coerceAtLeast(5_000L),
                thumbnailUrl = "",
                thumbnailLocalPath = file.thumbnailLocalPath,
                uriString = file.uriString,
                localFilePath = file.folderPath.takeIf { it.startsWith("/") } ?: file.uriString,
                youtubeVideoId = "",
                isRemote = false,
                sourceLabel = "محلي"
            )
        }
    }

    val downloadCandidates = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED && !it.isCloudOnly }.map { dl ->
            val durMs = DownloadFolderManager.parseDurationToSeconds(dl.durationFormatted) * 1000L
            MontagePickableCandidate(
                id = dl.id,
                title = dl.title,
                channelName = dl.channelName.ifBlank { "التنزيلات" },
                durationFormatted = dl.durationFormatted,
                durationMs = durMs.coerceAtLeast(10_000L),
                thumbnailUrl = dl.thumbnailUrl,
                thumbnailLocalPath = dl.thumbnailLocalPath,
                uriString = DownloadFolderManager.toPlayableUriString(dl.localFilePath).ifBlank { dl.sourceUrl },
                localFilePath = dl.localFilePath,
                youtubeVideoId = dl.youtubeVideoId,
                isRemote = false,
                sourceLabel = "التنزيلات"
            )
        }
    }

    val bookmarkCandidates = remember(bookmarks) {
        bookmarks.map { b ->
            MontagePickableCandidate(
                id = b.id,
                title = b.title,
                channelName = b.channelName,
                durationFormatted = b.durationFormatted,
                durationMs = b.durationMs.coerceAtLeast(10_000L),
                thumbnailUrl = b.thumbnailUrl,
                thumbnailLocalPath = b.thumbnailLocalPath,
                uriString = b.uriString,
                localFilePath = b.localFilePath,
                youtubeVideoId = b.youtubeVideoId,
                isRemote = b.isRemote,
                sourceLabel = "المحفوظات"
            )
        }
    }

    val searchCandidates = remember(remoteSearchResults, homeCandidates, localCandidates, downloadCandidates, searchQuery) {
        val q = searchQuery.trim().lowercase()
        val remoteMapped = remoteSearchResults.map { song ->
            MontagePickableCandidate(
                id = song.id,
                title = song.arabicTitle.ifBlank { song.title },
                channelName = song.composer.ifBlank { "يوتيوب" },
                durationFormatted = song.durationFormatted,
                durationMs = (song.durationSeconds * 1000L).coerceAtLeast(10_000L),
                thumbnailUrl = song.thumbnailUrl.orEmpty(),
                thumbnailLocalPath = song.thumbnailLocalPath,
                uriString = song.externalUrl.orEmpty().ifBlank {
                    if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
                },
                localFilePath = song.localFilePath.orEmpty(),
                youtubeVideoId = song.youtubeVideoId,
                isRemote = song.localFilePath.isNullOrBlank(),
                sourceLabel = "نتيجة بحث"
            )
        }
        val localMatches = if (q.isBlank()) {
            emptyList()
        } else {
            (downloadCandidates + localCandidates + homeCandidates)
                .filter { it.title.lowercase().contains(q) || it.channelName.lowercase().contains(q) }
        }
        (remoteMapped + localMatches).distinctBy { it.youtubeVideoId.ifBlank { it.id } }
    }

    val visibleItems = when (activeTab) {
        MontagePickerSourceTab.HOME -> homeCandidates
        MontagePickerSourceTab.LOCAL -> localCandidates
        MontagePickerSourceTab.DOWNLOADS -> downloadCandidates
        MontagePickerSourceTab.SEARCH -> searchCandidates
        MontagePickerSourceTab.SAVED -> bookmarkCandidates
    }

    val executeSearch: () -> Unit = {
        val q = searchQuery.trim()
        if (q.isNotEmpty()) {
            isSearching = true
            scope.launch {
                val results = runCatching { onSearchRemote(q) }.getOrDefault(emptyList())
                remoteSearchResults = results
                isSearching = false
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isPreparingSelection) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler(enabled = !isPreparingSelection) { onDismiss() }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(studioBg)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag("montage_media_picker_dialog")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { if (!isPreparingSelection) onDismiss() },
                            modifier = Modifier.testTag("montage_picker_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (purpose == MontagePickerPurpose.PICK_MUSIC) {
                                        Icons.Default.MusicNote
                                    } else {
                                        Icons.Default.VideoLibrary
                                    },
                                    contentDescription = null,
                                    tint = accentSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = purpose.titleArabic,
                                    color = Color.White,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text(
                                text = if (purpose == MontagePickerPurpose.PICK_MUSIC) {
                                    "اختر أي فيديو لأخذ صوته أو موسيقاه • لا يُنزّل إلا بعد اختياره"
                                } else {
                                    "اضغط للمعاينة داخل الواجهة • لا يُنزّل إلا بعد اختياره"
                                },
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Inline Embedded Preview Stage (plays video directly inside the picker without opening it!)
                    val activePreview = previewingItem
                    if (activePreview != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black,
                            border = BorderStroke(1.dp, accentPrimary.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .testTag("montage_picker_inline_preview")
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(175.dp)
                                        .background(Color.Black),
                                    contentAlignment = Alignment.Center
                                ) {
                                    NativeMediaPlayerView(
                                        player = previewExoPlayer,
                                        isResolvingStream = isResolvingPreview,
                                        isBuffering = false,
                                        errorMessage = previewError,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isResolvingPreview) {
                                        CircularProgressIndicator(color = accentSecondary, modifier = Modifier.size(34.dp))
                                    }
                                    previewError?.let { err ->
                                        Text(
                                            text = err,
                                            color = accentGold,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .background(Color(0xB3000000), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { previewingItem = null },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .testTag("montage_picker_close_preview")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "إغلاق المعاينة", tint = Color.White)
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(studioSurface)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            previewExoPlayer?.let { p ->
                                                if (p.isPlaying) p.pause() else p.play()
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isPreviewPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (isPreviewPlaying) "إيقاف مؤقت" else "تشغيل",
                                            tint = Color.White
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activePreview.title,
                                            color = Color.White,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "معاينة فورية بدون تنزيل • ${activePreview.durationFormatted}",
                                            color = accentGold,
                                            fontSize = 10.5.sp
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            previewExoPlayer?.pause()
                                            onSelectCandidate(activePreview)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = accentPrimary, contentColor = Color.White),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(purpose.confirmLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // 5 Source Tabs: Home, Local Files, Downloads, Search, Saved Bookmarks
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MontagePickerSourceTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val countSuffix = when (tab) {
                                MontagePickerSourceTab.SAVED -> if (bookmarks.isNotEmpty()) " (${bookmarks.size})" else ""
                                else -> ""
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { activeTab = tab },
                                leadingIcon = {
                                    Icon(
                                        imageVector = when (tab) {
                                            MontagePickerSourceTab.HOME -> Icons.Default.Home
                                            MontagePickerSourceTab.LOCAL -> Icons.Default.Folder
                                            MontagePickerSourceTab.DOWNLOADS -> Icons.Default.Download
                                            MontagePickerSourceTab.SEARCH -> Icons.Default.Search
                                            MontagePickerSourceTab.SAVED -> Icons.Default.Bookmark
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "${tab.titleArabic}$countSuffix",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accentPrimary,
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White,
                                    containerColor = studioSurface,
                                    labelColor = Color(0xFFCBD5E1),
                                    iconColor = Color(0xFF94A3B8)
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("montage_picker_tab_${tab.name.lowercase()}")
                            )
                        }
                    }

                    // Search Bar when Search tab is active
                    if (activeTab == MontagePickerSourceTab.SEARCH) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        text = if (purpose == MontagePickerPurpose.PICK_MUSIC) {
                                            "ابحث عن موسيقى أو فيديو لأخذ صوته..."
                                        } else {
                                            "ابحث عن فيديو في يوتيوب أو الملفات..."
                                        },
                                        color = Color(0xFF94A3B8),
                                        fontSize = 12.sp
                                    )
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { executeSearch() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accentSecondary,
                                    unfocusedBorderColor = studioBorder,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("montage_picker_search_input")
                            )
                            Button(
                                onClick = executeSearch,
                                colors = ButtonDefaults.buttonColors(containerColor = accentPrimary, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("montage_picker_search_button")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "بحث")
                            }
                        }
                    }

                    // Video List with Inline Tap Preview + Mini Action Box (Select + Save) beside every item
                    if (isSearching) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = accentSecondary)
                        }
                    } else if (visibleItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (activeTab) {
                                    MontagePickerSourceTab.SAVED -> "لا توجد مقاطع محفوظة بعد — اضغط «حفظ» بجانب أي فيديو لإضافته لقائمة الاختيار السريع"
                                    MontagePickerSourceTab.SEARCH -> "اكتب كلمة البحث واضغط على أيقونة البحث"
                                    else -> "لا توجد مقاطع متاحة في هذا القسم حالياً"
                                },
                                color = Color(0xFF94A3B8),
                                fontSize = 13.5.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(visibleItems, key = { "${activeTab.name}_${it.id}" }) { candidate ->
                                val isSaved = bookmarkedIds.contains(candidate.id)
                                val isCurrentlyPreviewed = previewingItem?.id == candidate.id

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isCurrentlyPreviewed) Color(0xFF1D213B) else studioSurface,
                                    border = BorderStroke(
                                        width = if (isCurrentlyPreviewed) 1.3.dp else 0.8.dp,
                                        color = if (isCurrentlyPreviewed) accentSecondary else studioBorder
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("montage_picker_item_${candidate.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        // Thumbnail — tap to preview inline inside picker without opening full player!
                                        Box(
                                            modifier = Modifier
                                                .width(106.dp)
                                                .aspectRatio(16f / 10f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFF0E101D))
                                                .clickable { previewingItem = candidate }
                                                .testTag("montage_picker_preview_thumb_${candidate.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (candidate.thumbnailLocalPath.isNotBlank() || candidate.localFilePath.isNotBlank()) {
                                                RealMediaThumbnail(
                                                    uriString = candidate.uriString,
                                                    localFilePath = candidate.localFilePath.takeIf { it.isNotBlank() },
                                                    thumbnailLocalPath = candidate.thumbnailLocalPath.takeIf { it.isNotBlank() },
                                                    youtubeVideoId = candidate.youtubeVideoId,
                                                    mediaType = "VIDEO",
                                                    contentDescription = candidate.title,
                                                    targetWidthDp = 120,
                                                    targetHeightDp = 76,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else if (candidate.thumbnailUrl.isNotBlank()) {
                                                AsyncImage(
                                                    model = candidate.thumbnailUrl,
                                                    contentDescription = candidate.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xAA000000)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (isCurrentlyPreviewed && isPreviewPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    contentDescription = "معاينة الفيديو",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            if (candidate.durationFormatted.isNotBlank()) {
                                                Text(
                                                    text = candidate.durationFormatted,
                                                    color = Color.White,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(4.dp)
                                                        .background(Color(0xCC000000), RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }

                                        // Title & Channel — also taps to preview inline
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { previewingItem = candidate },
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = candidate.title,
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${candidate.channelName} • ${candidate.sourceLabel}",
                                                color = Color(0xFF94A3B8),
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (candidate.isRemote) {
                                                Text(
                                                    text = "يُنزّل عند الاختيار فقط",
                                                    color = accentGold,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }

                                        // Mini Action Box beside EVERY video: "اختيار" + "حفظ"
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFF1C2038),
                                            border = BorderStroke(0.8.dp, studioBorder),
                                            modifier = Modifier.testTag("montage_picker_mini_actions_${candidate.id}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(4.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Button(
                                                    onClick = {
                                                        previewExoPlayer?.pause()
                                                        onSelectCandidate(candidate)
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = accentPrimary,
                                                        contentColor = Color.White
                                                    ),
                                                    shape = RoundedCornerShape(9.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 74.dp, minHeight = 48.dp)
                                                        .testTag("montage_picker_select_${candidate.id}")
                                                ) {
                                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text("اختيار", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                                                }

                                                Surface(
                                                    onClick = { onToggleBookmark(candidate.toBookmark()) },
                                                    shape = RoundedCornerShape(9.dp),
                                                    color = if (isSaved) accentGold.copy(alpha = 0.22f) else Color(0xFF252A45),
                                                    border = BorderStroke(
                                                        0.8.dp,
                                                        if (isSaved) accentGold else studioBorder
                                                    ),
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 74.dp, minHeight = 48.dp)
                                                        .testTag("montage_picker_save_${candidate.id}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                            contentDescription = if (isSaved) "محفوظ" else "حفظ",
                                                            tint = if (isSaved) accentGold else Color(0xFFCBD5E1),
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text(
                                                            text = if (isSaved) "محفوظ" else "حفظ",
                                                            color = if (isSaved) accentGold else Color(0xFFCBD5E1),
                                                            fontSize = 11.sp,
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

                // Download-on-Selection Overlay (ONLY triggers after user taps "اختيار" on a remote video!)
                if (isPreparingSelection) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xD9070812)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = studioSurface,
                            border = BorderStroke(1.dp, accentSecondary),
                            modifier = Modifier.padding(28.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = accentSecondary)
                                Text(
                                    text = preparingStatusText.ifBlank { "جاري تنزيل وتجهيز المقطع المختار..." },
                                    color = Color.White,
                                    fontSize = 14.sp,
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
