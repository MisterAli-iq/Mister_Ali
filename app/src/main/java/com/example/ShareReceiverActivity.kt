package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.DownloadEngineManager
import com.example.data.RahmaCatalog
import com.example.data.SettingsManager
import com.example.data.local.AppDatabase
import com.example.data.local.CachedChannelMediaEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.RealMediaThumbnail
import com.example.data.remote.LinkValidator
import com.example.data.remote.MediaStreamResolver
import com.example.data.remote.OfficialChannelFeedService
import com.example.model.AppSettings
import com.example.model.DownloadStatus
import com.example.model.DownloadStorageLocation
import com.example.model.DownloadType
import com.example.model.PreferredQuality
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ShareQualityOption(
    val label: String,
    val quality: PreferredQuality,
    val downloadType: DownloadType
) {
    Q1080("1080p", PreferredQuality.HIGH, DownloadType.FULL_VIDEO),
    Q720("720p", PreferredQuality.MEDIUM, DownloadType.FULL_VIDEO),
    Q480("480p", PreferredQuality.STANDARD_480, DownloadType.FULL_VIDEO),
    Q360("360p", PreferredQuality.LOW_360, DownloadType.FULL_VIDEO),
    AUDIO("صوت فقط", PreferredQuality.HIGH, DownloadType.AUDIO_ONLY)
}

class ShareReceiverActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val rawSharedText = extractIntentSharedText(intent)
        val sharedUrl = extractSharedYouTubeUrl(rawSharedText) ?: extractSharedMediaUrl(rawSharedText)
        if (sharedUrl.isNullOrBlank()) {
            finish()
            return
        }

        val settingsManager = SettingsManager(applicationContext)
        val initialSettings = settingsManager.settings.value
        val sharedPlaylistId = extractYouTubePlaylistId(sharedUrl)

        setContent {
            RahmaRiadTheme(
                themeMode = initialSettings.themeMode,
                accentColor = initialSettings.accentColor
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val launchPlayUrl: (String, PreferredQuality) -> Unit = { targetUrl, selectedQuality ->
                        runCatching {
                            val launchIntent = Intent(this@ShareReceiverActivity, MainActivity::class.java).apply {
                                addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                                )
                                putExtra(EXTRA_PLAY_YOUTUBE_URL, targetUrl)
                                putExtra(EXTRA_SELECTED_QUALITY, selectedQuality.name)
                            }
                            startActivity(launchIntent)
                        }
                        finish()
                    }
                    val launchDownloads: () -> Unit = {
                        runCatching {
                            val launchIntent = Intent(this@ShareReceiverActivity, MainActivity::class.java).apply {
                                addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                                )
                                putExtra(DownloadEngineManager.EXTRA_OPEN_DOWNLOADS_TAB, true)
                            }
                            startActivity(launchIntent)
                        }
                        finish()
                    }

                    val launchPlaylists: () -> Unit = {
                        runCatching {
                            val launchIntent = Intent(this@ShareReceiverActivity, MainActivity::class.java).apply {
                                addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                                )
                                putExtra(EXTRA_OPEN_PLAYLISTS_TAB, true)
                            }
                            startActivity(launchIntent)
                        }
                        finish()
                    }

                    if (!sharedPlaylistId.isNullOrBlank()) {
                        SharedPlaylistReceiverDialogScreen(
                            playlistUrl = sharedUrl,
                            playlistId = sharedPlaylistId,
                            settings = initialSettings,
                            onPlaySingleVideo = { songUrl, q -> launchPlayUrl(songUrl, q) },
                            onOpenDownloads = launchDownloads,
                            onOpenPlaylists = launchPlaylists,
                            onClose = { finish() }
                        )
                    } else {
                        ShareReceiverDialogScreen(
                            sharedUrl = sharedUrl,
                            settings = initialSettings,
                            onPlay = { selectedQuality -> launchPlayUrl(sharedUrl, selectedQuality) },
                            onOpenDownloads = launchDownloads,
                            onClose = { finish() }
                        )
                    }
                }
            }
        }
    }

    private fun extractIntentSharedText(intent: Intent?): String? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            Intent.ACTION_VIEW -> intent.dataString
            else -> intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
                ?: intent.dataString
        }
    }

    companion object {
        const val EXTRA_PLAY_YOUTUBE_URL = "extra_play_youtube_url"
        const val EXTRA_SELECTED_QUALITY = "extra_selected_quality"
        const val EXTRA_OPEN_PLAYLISTS_TAB = "extra_open_playlists_tab"

        private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val YOUTUBE_URL_REGEX = Regex(
            """https?://(?:www\.|m\.|music\.)?(?:youtube\.com|youtu\.be)/[^\s]+""",
            RegexOption.IGNORE_CASE
        )

        private val GENERAL_URL_REGEX = Regex(
            """https?://[^\s]+""",
            RegexOption.IGNORE_CASE
        )

        private val YOUTUBE_PLAYLIST_LIST_REGEX = Regex(
            """[?&]list=([A-Za-z0-9_-]{2,})""",
            RegexOption.IGNORE_CASE
        )

        fun extractYouTubePlaylistId(url: String?): String? {
            if (url.isNullOrBlank()) return null
            val trimmed = url.trim()
            val isYouTubeHost = trimmed.contains("youtube.com", ignoreCase = true) ||
                trimmed.contains("youtu.be", ignoreCase = true)
            if (!isYouTubeHost) return null
            val match = YOUTUBE_PLAYLIST_LIST_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.trim()
            return match?.takeIf { it.length >= 2 }
        }

        internal suspend fun saveSharedPlaylistToDatabase(
            context: android.content.Context,
            playlistId: String,
            playlistTitle: String,
            allPlaylistSongs: List<Song>,
            selectedVideoKeys: Set<String>
        ): Int = withContext(NonCancellable + Dispatchers.IO) {
            val targetSongs = if (selectedVideoKeys.isEmpty()) {
                allPlaylistSongs
            } else {
                allPlaylistSongs.filter { song ->
                    val key = song.youtubeVideoId.trim().ifBlank { song.id }
                    selectedVideoKeys.contains(key)
                }.ifEmpty { allPlaylistSongs }
            }
            if (targetSongs.isEmpty()) return@withContext 0

            val dao = AppDatabase.getDatabase(context.applicationContext).appDao()
            val savedId = "yt_pl_$playlistId"
            val now = System.currentTimeMillis()
            val cleanTitle = playlistTitle.trim().ifBlank { "قائمة تشغيل يوتيوب" }

            val cacheEntities = ArrayList<CachedChannelMediaEntity>(targetSongs.size)
            val itemEntities = ArrayList<PlaylistItemEntity>(targetSongs.size)
            val seenIds = HashSet<String>(targetSongs.size)

            targetSongs.forEachIndexed { idx, s ->
                val ytId = s.youtubeVideoId.trim().ifBlank {
                    MediaStreamResolver.extractYouTubeId(s.externalUrl.orEmpty()).trim()
                }
                val resolvedSongId = s.id.trim().ifBlank {
                    if (ytId.isNotBlank()) "yt_$ytId" else "pl_${playlistId}_$idx"
                }
                if (!seenIds.add(resolvedSongId)) return@forEachIndexed

                val safeCategory = if (s.category == SongCategory.IMPORTED) {
                    SongCategory.LATEST.name
                } else {
                    s.category.name
                }
                val safeUrl = s.externalUrl?.trim()?.takeIf { it.isNotBlank() }
                    ?: if (ytId.isNotBlank()) "https://www.youtube.com/watch?v=$ytId" else ""
                val safeThumb = s.thumbnailUrl?.trim()?.takeIf { it.isNotBlank() }
                    ?: if (ytId.isNotBlank()) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else ""

                cacheEntities.add(
                    CachedChannelMediaEntity(
                        id = resolvedSongId,
                        title = s.arabicTitle.ifBlank { s.title }.ifBlank { "فيديو يوتيوب" },
                        videoId = ytId,
                        sourceUrl = safeUrl,
                        thumbnailUrl = safeThumb,
                        publishedAt = s.publishDate,
                        viewsCount = s.viewsCount,
                        description = s.description,
                        isShort = s.isShort || RahmaCatalog.isShortClipSong(s),
                        categoryName = safeCategory,
                        channelName = s.sourcePlatform.ifBlank { s.composer }.ifBlank { "يوتيوب" },
                        channelHandle = s.channelHandle,
                        isOfficialChannel = false,
                        channelAvatarUrl = s.channelAvatarUrl.orEmpty(),
                        durationText = s.durationFormatted,
                        likesCount = s.likesCount
                    )
                )
                itemEntities.add(
                    PlaylistItemEntity(
                        playlistId = savedId,
                        songId = resolvedSongId,
                        addedAt = now + idx
                    )
                )
            }

            if (itemEntities.isEmpty()) return@withContext 0

            dao.insertPlaylist(
                PlaylistEntity(
                    id = savedId,
                    name = cleanTitle,
                    description = "تم حفظها من نافذة المشاركة (${itemEntities.size} فيديو)",
                    createdAt = now
                )
            )
            dao.clearPlaylistItems(savedId)
            dao.insertCachedChannelMedia(cacheEntities)
            dao.addSongsToPlaylists(itemEntities)
            itemEntities.size
        }

        internal fun launchPersistentSave(block: suspend () -> Unit) {
            persistenceScope.launch { block() }
        }

        fun extractSharedYouTubeUrl(text: String?): String? {
            if (text.isNullOrBlank()) return null
            val match = YOUTUBE_URL_REGEX.find(text.trim())?.value ?: return null
            val trimmed = match.trimEnd('.', ',', ';', ')', ']', '>', '"', '\'')
            val sanitized = LinkValidator.sanitizeAndAutoCorrect(trimmed).ifBlank { trimmed }
            val hasVideo = MediaStreamResolver.extractYouTubeId(sanitized).isNotBlank()
            val hasPlaylist = extractYouTubePlaylistId(sanitized) != null
            return if (hasVideo || hasPlaylist) sanitized else null
        }

        fun extractSharedMediaUrl(text: String?): String? {
            if (text.isNullOrBlank()) return null
            val match = GENERAL_URL_REGEX.find(text.trim())?.value ?: return null
            val trimmed = match.trimEnd('.', ',', ';', ')', ']', '>', '"', '\'')
            val sanitized = LinkValidator.sanitizeAndAutoCorrect(trimmed).ifBlank { trimmed }
            return sanitized.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
        }
    }
}

@Composable
private fun ShareReceiverDialogScreen(
    sharedUrl: String,
    settings: AppSettings,
    onPlay: (PreferredQuality) -> Unit,
    onOpenDownloads: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val ytId = remember(sharedUrl) { MediaStreamResolver.extractYouTubeId(sharedUrl) }
    val isShortUrl = remember(sharedUrl) { sharedUrl.contains("/shorts/", ignoreCase = true) }

    var title by remember { mutableStateOf(if (ytId.isNotBlank()) "فيديو يوتيوب" else "رابط وسائط خارجي") }
    var channelName by remember { mutableStateOf(if (ytId.isNotBlank()) "يوتيوب" else "رابط مباشر") }
    var thumbnailUrl by remember {
        mutableStateOf(
            if (ytId.isNotBlank()) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else ""
        )
    }
    var isLoadingMeta by remember { mutableStateOf(true) }
    var selectedOption by remember { mutableStateOf(ShareQualityOption.Q720) }
    var saveCopyToDeviceFolder by remember {
        mutableStateOf(settings.downloadStorageLocation == DownloadStorageLocation.APP_AND_DEVICE)
    }

    var activeDownloadId by remember { mutableStateOf<String?>(null) }
    val liveProgressMap by DownloadEngineManager.liveProgressMap.collectAsState()
    val dao = remember(context) { AppDatabase.getDatabase(context.applicationContext).appDao() }
    val persistedDownloads by dao.getAllDownloads().collectAsState(initial = emptyList())

    val activeLiveState = activeDownloadId?.let { liveProgressMap[it] }
    val persistedEntry = activeDownloadId?.let { id -> persistedDownloads.firstOrNull { it.downloadId == id } }
    val effectiveStatus: DownloadStatus? = activeLiveState?.status
        ?: persistedEntry?.let { DownloadStatus.fromStored(it.status) }
    val isDownloading = effectiveStatus == DownloadStatus.DOWNLOADING
    val isPaused = effectiveStatus == DownloadStatus.PAUSED
    val isFailed = effectiveStatus == DownloadStatus.FAILED
    val downloadComplete = effectiveStatus == DownloadStatus.COMPLETED
    val downloadProgress = activeLiveState?.percent ?: persistedEntry?.progressPercent ?: 0
    val downloadError = activeLiveState?.errorMessage?.takeIf { it.isNotBlank() }
        ?: persistedEntry?.errorMessage?.takeIf { it.isNotBlank() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Post download notification gracefully when permitted */ }

    LaunchedEffect(sharedUrl) {
        isLoadingMeta = true
        val preview = withContext(Dispatchers.IO) {
            runCatching { MediaStreamResolver.fetchLinkPreviewMetadata(sharedUrl) }.getOrNull()
        }
        if (preview != null) {
            preview.title?.takeIf { it.isNotBlank() }?.let { title = it }
            preview.channelName?.takeIf { it.isNotBlank() }?.let { channelName = it }
            preview.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { thumbnailUrl = it }
        }
        isLoadingMeta = false
    }

    fun startExternalDownload() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val song = Song(
            id = if (ytId.isNotBlank()) "yt_$ytId" else "share_${sharedUrl.hashCode()}",
            title = title,
            arabicTitle = title,
            category = if (isShortUrl) SongCategory.REELS else SongCategory.LATEST,
            durationFormatted = if (isShortUrl) "شورتس" else "فيديو",
            composer = channelName,
            youtubeVideoId = ytId,
            thumbnailUrl = thumbnailUrl.ifBlank { null },
            sourcePlatform = channelName,
            externalUrl = sharedUrl,
            isShort = isShortUrl,
            mediaType = if (selectedOption.downloadType == DownloadType.AUDIO_ONLY) "AUDIO" else "VIDEO"
        )
        val location = if (saveCopyToDeviceFolder) {
            DownloadStorageLocation.APP_AND_DEVICE
        } else {
            settings.downloadStorageLocation
        }
        val id = DownloadEngineManager.startOrEnqueueDownload(
            context = context.applicationContext,
            song = song,
            type = selectedOption.downloadType,
            downloadQuality = selectedOption.quality,
            storageLocation = location,
            autoRetryEnabled = settings.autoRetryDownload,
            autoRetryMaxCount = settings.downloadAutoRetryCount,
            existingDownloadId = activeDownloadId.takeIf { isPaused || isFailed },
            forceRenewLink = false
        )
        activeDownloadId = id
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, customTheme.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("share_receiver_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (ytId.isNotBlank()) "✪Mr. Tubi • رابط يوتيوب" else "✪Mr. Tubi • تنزيل رابط خارجي",
                        color = SkyBlue,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("share_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = customTheme.textSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(customTheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    RealMediaThumbnail(
                        uriString = thumbnailUrl.ifBlank { null },
                        youtubeVideoId = ytId,
                        mediaType = if (selectedOption.downloadType == DownloadType.AUDIO_ONLY) "AUDIO" else "VIDEO",
                        contentDescription = title,
                        targetWidthDp = 340,
                        targetHeightDp = 192,
                        thumbnailLocalPath = persistedEntry?.thumbnailLocalPath,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isLoadingMeta) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0x99000000)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = title,
                    color = customTheme.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("share_video_title")
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isShortUrl) "$channelName • شورتس" else channelName,
                    color = customTheme.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "اختر الجودة:",
                    color = customTheme.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShareQualityOption.entries.forEach { option ->
                        val selected = selectedOption == option
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) SkyBlue else customTheme.surfaceVariant)
                                .clickable(enabled = !isDownloading) { selectedOption = option }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("share_quality_${option.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                color = if (selected) Color.White else customTheme.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(customTheme.surfaceVariant.copy(alpha = 0.6f))
                        .clickable(enabled = !isDownloading) { saveCopyToDeviceFolder = !saveCopyToDeviceFolder }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("share_save_device_folder_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = if (saveCopyToDeviceFolder) SkyBlue else customTheme.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (saveCopyToDeviceFolder) {
                            "حفظ في مجلد التنزيلات + داخل التطبيق"
                        } else {
                            "حفظ داخل قائمة التنزيلات والملفات المحلية"
                        },
                        color = customTheme.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (isDownloading || isPaused) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val sizeLine = activeLiveState?.sizeProgressFormatted ?: persistedEntry?.fileSizeFormatted.orEmpty()
                    val speedLine = activeLiveState?.speedFormatted ?: "متوقف مؤقتاً"
                    val etaLine = activeLiveState?.remainingTimeFormatted ?: "متوقف مؤقتاً"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPaused) "متوقف مؤقتاً: $downloadProgress%" else "جارٍ التنزيل: $downloadProgress%",
                            color = SkyBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$sizeLine • $speedLine",
                            color = customTheme.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!isPaused) {
                        Text(
                            text = "الوقت المتبقي: $etaLine",
                            color = customTheme.textSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (downloadProgress / 100f).coerceIn(0f, 1f) },
                        color = SkyBlue,
                        trackColor = customTheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .testTag("share_download_progress")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                val id = activeDownloadId ?: return@OutlinedButton
                                if (isPaused) {
                                    DownloadEngineManager.resumeDownload(context, id, settings)
                                } else {
                                    DownloadEngineManager.pauseDownload(context, id)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("share_pause_resume_button")
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isPaused) "استئناف" else "إيقاف مؤقت", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = onOpenDownloads,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("share_open_downloads_button")
                        ) {
                            Text("قائمة التنزيلات", fontSize = 11.sp)
                        }
                    }
                }

                if (downloadComplete) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF4CAF50).copy(alpha = 0.14f))
                            .clickable(onClick = onOpenDownloads)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تم التنزيل وحفظ الملف في التنزيلات والملفات المحلية",
                            color = Color(0xFF2E7D32),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (isFailed) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = downloadError ?: "تعذر إكمال التنزيل",
                        color = YouTubeRed,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                val id = activeDownloadId ?: return@OutlinedButton
                                DownloadEngineManager.resumeDownload(context, id, settings)
                            },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 40.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("استكمال التنزيل", fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                val id = activeDownloadId ?: return@OutlinedButton
                                DownloadEngineManager.retryDownload(context, id, settings, renewLink = true)
                            },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 40.dp)
                        ) {
                            Text("تجديد الرابط", fontSize = 11.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onPlay(selectedOption.quality) },
                        colors = ButtonDefaults.buttonColors(containerColor = SkyBlue, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("share_play_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تشغيل", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            if (downloadComplete) {
                                onOpenDownloads()
                            } else {
                                startExternalDownload()
                            }
                        },
                        enabled = !isDownloading,
                        border = BorderStroke(1.dp, SkyBlue),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SkyBlue),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("share_download_button")
                    ) {
                        Icon(
                            imageVector = if (downloadComplete) Icons.Default.FolderOpen else Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when {
                                downloadComplete -> "فتح التنزيلات"
                                isPaused -> "متابعة"
                                else -> "تنزيل"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SharedPlaylistReceiverDialogScreen(
    playlistUrl: String,
    playlistId: String,
    settings: AppSettings,
    initialSongs: List<Song>? = null,
    initialPlaylistTitle: String? = null,
    onPlaySingleVideo: (String, PreferredQuality) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPlaylists: () -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current

    var playlistTitle by remember { mutableStateOf(initialPlaylistTitle ?: "قائمة تشغيل يوتيوب") }
    var playlistSongs by remember { mutableStateOf(initialSongs ?: emptyList()) }
    var remainingContinuationToken by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(initialSongs == null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedOption by remember { mutableStateOf(ShareQualityOption.Q720) }
    var selectedVideoKeys by remember { mutableStateOf(setOf<String>()) }
    var isPlaylistSaved by remember { mutableStateOf(false) }
    var isSavingPlaylist by remember { mutableStateOf(false) }
    var statusBannerText by remember { mutableStateOf<String?>(null) }
    var statusBannerOpensPlaylists by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    fun songSelectionKey(song: Song): String =
        song.youtubeVideoId.trim().ifBlank { song.id }

    LaunchedEffect(playlistId, initialSongs) {
        if (initialSongs != null) return@LaunchedEffect
        isLoading = true
        errorMessage = null
        val previewTitle = withContext(Dispatchers.IO) {
            runCatching {
                MediaStreamResolver.fetchLinkPreviewMetadata(playlistUrl)?.title
                    ?.trim()
                    ?.takeIf { it.isNotBlank() && !it.equals("YouTube", ignoreCase = true) }
            }.getOrNull()
        }
        if (!previewTitle.isNullOrBlank()) {
            playlistTitle = previewTitle
        }
        val (fetched, leftoverToken) = withContext(Dispatchers.IO) {
            val all = linkedMapOf<String, Song>()
            val firstVid = MediaStreamResolver.extractYouTubeId(playlistUrl)
            val firstPage = runCatching {
                OfficialChannelFeedService.fetchPlaylistSongsPage(
                    playlistId = playlistId,
                    firstVideoId = firstVid
                )
            }.getOrNull()
            firstPage?.first.orEmpty().forEach { s ->
                val k = songSelectionKey(s)
                if (k.isNotBlank()) all.putIfAbsent(k, s)
            }
            var nextToken = firstPage?.second
            var pageCount = 0
            while (!nextToken.isNullOrBlank() && pageCount < 8) {
                pageCount++
                val nextPage = runCatching {
                    OfficialChannelFeedService.fetchPlaylistContinuation(
                        continuationToken = nextToken,
                        playlistId = playlistId
                    )
                }.getOrNull() ?: break
                if (nextPage.first.isEmpty()) break
                nextPage.first.forEach { s ->
                    val k = songSelectionKey(s)
                    if (k.isNotBlank()) all.putIfAbsent(k, s)
                }
                nextToken = nextPage.second
            }
            all.values.toList() to nextToken
        }
        playlistSongs = fetched
        remainingContinuationToken = leftoverToken
        if (fetched.isEmpty()) {
            errorMessage = "تعذر تحميل فيديوهات قائمة التشغيل حالياً، تأكد من أن القائمة عامة وحاول مجدداً"
        }
        isLoading = false
    }

    fun toggleVideoSelection(key: String) {
        selectedVideoKeys = if (selectedVideoKeys.contains(key)) {
            selectedVideoKeys - key
        } else {
            selectedVideoKeys + key
        }
        isPlaylistSaved = false
    }

    val allVideoKeys = remember(playlistSongs) { playlistSongs.map { songSelectionKey(it) }.toSet() }
    val allSelected = allVideoKeys.isNotEmpty() && selectedVideoKeys.size >= allVideoKeys.size

    fun enqueueTargetVideos(targetSongs: List<Song>) {
        if (targetSongs.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val queuedCount = DownloadEngineManager.enqueuePlaylistDownloads(
            context = context.applicationContext,
            songs = targetSongs,
            type = selectedOption.downloadType,
            downloadQuality = selectedOption.quality,
            storageLocation = settings.downloadStorageLocation,
            autoRetryEnabled = settings.autoRetryDownload,
            autoRetryMaxCount = settings.downloadAutoRetryCount,
            audioDownloadQuality = settings.audioDownloadQuality
        )
        statusBannerOpensPlaylists = false
        statusBannerText = "تمت إضافة $queuedCount فيديو إلى قائمة التنزيلات ✓"
    }

    fun savePlaylistLocally() {
        if (playlistSongs.isEmpty() || isSavingPlaylist) return
        val appContext = context.applicationContext
        val snapshotSongs = playlistSongs
        val snapshotSelectedKeys = selectedVideoKeys
        val snapshotTitle = playlistTitle
        val snapshotRemainingToken = remainingContinuationToken
        isSavingPlaylist = true

        ShareReceiverActivity.launchPersistentSave {
            val saveResult = runCatching {
                // If user didn't select specific videos, ensure we include every remaining page of the playlist too
                val completeSongs = if (snapshotSelectedKeys.isEmpty() && !snapshotRemainingToken.isNullOrBlank()) {
                    val merged = linkedMapOf<String, Song>()
                    snapshotSongs.forEach { s ->
                        val k = songSelectionKey(s)
                        if (k.isNotBlank()) merged.putIfAbsent(k, s)
                    }
                    var token: String? = snapshotRemainingToken
                    var extraPages = 0
                    while (!token.isNullOrBlank() && extraPages < 15) {
                        val currentToken = token ?: break
                        extraPages++
                        val nextPage = runCatching {
                            OfficialChannelFeedService.fetchPlaylistContinuation(
                                continuationToken = currentToken,
                                playlistId = playlistId
                            )
                        }.getOrNull() ?: break
                        if (nextPage.first.isEmpty()) break
                        nextPage.first.forEach { s ->
                            val k = songSelectionKey(s)
                            if (k.isNotBlank()) merged.putIfAbsent(k, s)
                        }
                        token = nextPage.second
                    }
                    merged.values.toList()
                } else {
                    snapshotSongs
                }
                ShareReceiverActivity.saveSharedPlaylistToDatabase(
                    context = appContext,
                    playlistId = playlistId,
                    playlistTitle = snapshotTitle,
                    allPlaylistSongs = completeSongs,
                    selectedVideoKeys = snapshotSelectedKeys
                )
            }
            withContext(Dispatchers.Main) {
                isSavingPlaylist = false
                val savedCount = saveResult.getOrDefault(0)
                if (saveResult.isSuccess && savedCount > 0) {
                    isPlaylistSaved = true
                    statusBannerOpensPlaylists = true
                    statusBannerText = if (snapshotSelectedKeys.isEmpty()) {
                        "تم حفظ قائمة التشغيل كاملة ($savedCount فيديو) في قوائم التشغيل ✓"
                    } else {
                        "تم حفظ $savedCount فيديو محدد في قوائم التشغيل ✓"
                    }
                } else {
                    statusBannerOpensPlaylists = false
                    statusBannerText = "تعذر حفظ قائمة التشغيل حالياً، حاول مرة أخرى"
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, customTheme.border),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .widthIn(max = 520.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("share_playlist_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "✪Mr. Tubi • قائمة تشغيل يوتيوب",
                            color = SkyBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = playlistTitle,
                            color = customTheme.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("share_playlist_title")
                        )
                        if (playlistSongs.isNotEmpty()) {
                            Text(
                                text = "${playlistSongs.size} فيديو • اضغط مطوّلاً أو استخدم زر التحديد لاختيار الفيديوهات",
                                color = customTheme.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("share_playlist_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = customTheme.textSecondary
                        )
                    }
                }

                // Selection Top Bar — appears immediately once >= 1 video is selected
                if (selectedVideoKeys.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SkyBlue.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("share_playlist_selection_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "تم تحديد ${selectedVideoKeys.size} من ${playlistSongs.size}",
                            color = SkyBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    selectedVideoKeys = if (allSelected) emptySet() else allVideoKeys
                                    isPlaylistSaved = false
                                },
                                modifier = Modifier.testTag("share_playlist_select_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SelectAll,
                                    contentDescription = null,
                                    tint = SkyBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (allSelected) "إلغاء تحديد الكل" else "تحديد الكل",
                                    color = SkyBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Quality chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShareQualityOption.entries.forEach { option ->
                        val selected = selectedOption == option
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) SkyBlue else customTheme.surfaceVariant)
                                .clickable { selectedOption = option }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("share_playlist_quality_${option.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.label,
                                color = if (selected) Color.White else customTheme.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

                // Playlist videos list
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when {
                        isLoading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = SkyBlue)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "جارٍ تحميل فيديوهات قائمة التشغيل...",
                                    color = customTheme.textSecondary,
                                    fontSize = 12.5.sp
                                )
                            }
                        }
                        errorMessage != null && playlistSongs.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    color = YouTubeRed,
                                    fontSize = 12.5.sp
                                )
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("share_playlist_videos_list"),
                                contentPadding = PaddingValues(vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(
                                    items = playlistSongs,
                                    key = { index, s -> "${songSelectionKey(s)}_$index" }
                                ) { index, song ->
                                    val key = songSelectionKey(song)
                                    val isSelected = selectedVideoKeys.contains(key)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isSelected) SkyBlue.copy(alpha = 0.14f)
                                                else customTheme.surfaceVariant.copy(alpha = 0.45f)
                                            )
                                            .combinedClickable(
                                                onClick = {
                                                    if (selectedVideoKeys.isNotEmpty()) {
                                                        toggleVideoSelection(key)
                                                    } else {
                                                        val target = song.externalUrl?.takeIf { it.isNotBlank() }
                                                            ?: "https://www.youtube.com/watch?v=${song.youtubeVideoId}"
                                                        onPlaySingleVideo(target, selectedOption.quality)
                                                    }
                                                },
                                                onLongClick = {
                                                    toggleVideoSelection(key)
                                                }
                                            )
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                            .testTag("share_playlist_video_row_$key"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            color = customTheme.textSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.width(22.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(width = 78.dp, height = 46.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.Black)
                                        ) {
                                            RealMediaThumbnail(
                                                uriString = song.thumbnailUrl ?: song.externalUrl,
                                                youtubeVideoId = song.youtubeVideoId,
                                                contentDescription = song.arabicTitle,
                                                targetWidthDp = 120,
                                                targetHeightDp = 68,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            if (song.durationFormatted.isNotBlank()) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(2.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(Color(0xCC000000))
                                                        .padding(horizontal = 3.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        text = song.durationFormatted,
                                                        color = Color.White,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = song.arabicTitle.ifBlank { song.title },
                                                color = customTheme.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 15.sp
                                            )
                                            val chLabel = song.sourcePlatform.ifBlank { song.composer }
                                            if (chLabel.isNotBlank()) {
                                                Text(
                                                    text = chLabel,
                                                    color = customTheme.textSecondary,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { toggleVideoSelection(key) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = SkyBlue,
                                                uncheckedColor = customTheme.textSecondary
                                            ),
                                            modifier = Modifier.testTag("share_playlist_select_$key")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!statusBannerText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF4CAF50).copy(alpha = 0.14f))
                            .clickable(
                                onClick = {
                                    if (statusBannerOpensPlaylists) onOpenPlaylists() else onOpenDownloads()
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("share_playlist_status_banner")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = statusBannerText.orEmpty(),
                            color = Color(0xFF2E7D32),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (statusBannerOpensPlaylists) "قوائم التشغيل" else "التنزيلات",
                            color = SkyBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)
                Spacer(modifier = Modifier.height(8.dp))

                // Bottom actions: Save Playlist + Download Playlist / Download Selected Only
                if (selectedVideoKeys.isNotEmpty()) {
                    val selectedSongs = playlistSongs.filter { selectedVideoKeys.contains(songSelectionKey(it)) }
                    Button(
                        onClick = { enqueueTargetVideos(selectedSongs) },
                        enabled = selectedSongs.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = SkyBlue, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("share_playlist_download_selected_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "تنزيل المحدد (${selectedSongs.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { savePlaylistLocally() },
                        enabled = playlistSongs.isNotEmpty() && !isPlaylistSaved && !isSavingPlaylist,
                        border = BorderStroke(1.dp, SkyBlue),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SkyBlue),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("share_playlist_save_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaylistSaved) Icons.Default.BookmarkAdded else Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when {
                                isSavingPlaylist -> "جارٍ الحفظ..."
                                isPlaylistSaved -> "تم الحفظ ✓"
                                selectedVideoKeys.isNotEmpty() -> "حفظ المحدد (${selectedVideoKeys.size})"
                                else -> "حفظ قائمة التشغيل"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = { enqueueTargetVideos(playlistSongs) },
                        enabled = playlistSongs.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedVideoKeys.isEmpty()) SkyBlue else customTheme.surfaceVariant,
                            contentColor = if (selectedVideoKeys.isEmpty()) Color.White else customTheme.textPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("share_playlist_download_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "تنزيل قائمة التشغيل",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

