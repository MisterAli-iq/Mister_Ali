package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.view.accessibility.CaptioningManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOn
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.example.R
import com.example.data.RahmaCatalog
import com.example.data.local.PlaylistEntity
import com.example.data.local.RealMediaThumbnail
import com.example.data.remote.CaptionTrackInfo
import com.example.data.remote.SubtitleCue
import com.example.data.remote.YouTubeCaptionsRepository
import com.example.model.AudioDownloadQuality
import com.example.model.AudioVoiceEffect
import com.example.model.DownloadType
import com.example.model.PlayerButtonLayoutConfig
import com.example.model.PlayerCustomButton
import com.example.model.PreferredQuality
import com.example.model.ReelComment
import com.example.model.Song
import com.example.model.VideoAspectMode
import com.example.model.VolumeBoostScope
import com.example.model.formatActionCountOnly
import com.example.ui.theme.DarkChipBg
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeBlack
import com.example.ui.theme.YouTubeBorder
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed
import com.example.ui.theme.YouTubeSurface
import com.example.ui.theme.YouTubeSurfaceVariant
import com.example.ui.theme.YouTubeTextPrimary
import com.example.ui.theme.YouTubeTextSecondary
import com.example.ui.viewmodel.PlaybackProgressUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun YouTubePlayer(
    song: Song,
    exoPlayer: Player? = null,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    isResolvingStream: Boolean = false,
    playbackError: String? = null,
    recoveryStatusMessage: String? = null,
    fallbackEmbedUrl: String? = null,
    useWebFallback: Boolean = false,
    snifferTargetUrl: String? = null,
    isFullscreen: Boolean = false,
    activeQuality: PreferredQuality = PreferredQuality.HIGH,
    availableQualityHeights: List<Int> = emptyList(),
    isDiscoveringQualities: Boolean = false,
    activeQualityHeightPx: Int? = null,
    actualPlayingHeightPx: Int? = null,
    isVideoMode: Boolean = true,
    currentPositionSeconds: Int,
    durationSeconds: Int,
    bufferedFraction: Float = 0f,
    isCachingPlaybackAhead: Boolean = false,
    playbackProgressFlow: StateFlow<PlaybackProgressUiState>? = null,
    playbackSpeed: Float,
    voiceEffect: AudioVoiceEffect = AudioVoiceEffect.NORMAL,
    voiceToneSlider: Float = AudioVoiceEffect.DEFAULT_TONE_SLIDER,
    echoStrengthPercent: Int = AudioVoiceEffect.DEFAULT_ECHO_STRENGTH,
    echoSpacePercent: Int = AudioVoiceEffect.DEFAULT_ECHO_SPACE,
    basimMode: Boolean = false,
    isLooping: Boolean,
    isShuffle: Boolean = false,
    isAutoPlayNext: Boolean = true,
    defaultDownloadType: String = "ASK",
    isLyricsExpanded: Boolean,
    isFavorite: Boolean,
    videoAspectMode: VideoAspectMode = VideoAspectMode.FIT,
    playlists: List<PlaylistEntity> = emptyList(),
    upNextSongs: List<Song> = emptyList(),
    allCatalogSongs: List<Song> = emptyList(),
    downloadedSongs: List<Song> = emptyList(),
    favoriteIds: Set<String> = emptySet(),
    likedIds: Set<String> = emptySet(),
    dislikedIds: Set<String> = emptySet(),
    subscribedChannelKeys: Set<String> = emptySet(),
    recentPlayedChannelKeys: Set<String> = emptySet(),
    recentPlayedSongIds: Set<String> = emptySet(),
    sameChannelFetchedSongs: List<Song> = emptyList(),
    isLoadingSameChannelSongs: Boolean = false,
    onRequestSameChannelSongs: (Song) -> Unit = {},
    selectedSuggestionFilter: PlayerSuggestionFilter? = null,
    onSelectSuggestionFilter: (PlayerSuggestionFilter) -> Unit = {},
    onSyncFilteredQueue: (List<Song>) -> Unit = {},
    activeQueueSongs: List<Song>? = null,
    commentsFlow: Flow<List<ReelComment>>? = null,
    onClose: () -> Unit,
    onToggleFullscreen: () -> Unit = {},
    onRetryPlayback: () -> Unit = {},
    onChangeQuality: (PreferredQuality) -> Unit = {},
    onSelectQualityHeight: ((Int?) -> Unit)? = null,
    onOpenQualityMenu: () -> Unit = {},
    onLowerQuality: () -> Unit = {},
    onStreamCaptured: (String, Map<String, String>) -> Unit = { _, _ -> },
    onSnifferFailed: () -> Unit = {},
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Int) -> Unit,
    onSeekPreview: ((Int) -> Unit)? = null,
    onPlayNext: () -> Unit,
    onPlayPrevious: () -> Unit,
    onToggleVideoAudio: () -> Unit = {},
    onCycleSpeed: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit = {},
    onSelectVoiceEffect: (AudioVoiceEffect) -> Unit = {},
    onUpdateVoiceToneSlider: (Float) -> Unit = {},
    onResetVoiceToneSlider: () -> Unit = {},
    onUpdateEchoSettings: (Int, Int) -> Unit = { _, _ -> },
    onResetEchoSettings: () -> Unit = {},
    onToggleLoop: () -> Unit,
    onToggleShuffle: () -> Unit = {},
    onSelectPlayNextMode: () -> Unit = {},
    onDisableRepeatAndAutoNext: () -> Unit = {},
    onToggleLyrics: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onDislike: () -> Unit = {},
    onAddComment: (String, String) -> Unit = { _, _ -> },
    onOpenExternalUrl: (String) -> Unit = {},
    onToggleFeatured: () -> Unit = {},
    onDownloadClick: () -> Unit,
    activeDownloadState: com.example.model.DownloadProgressState? = null,
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onDeleteDownloadedSong: () -> Unit = {},
    onChangeDefaultDownloadType: (String) -> Unit = {},
    downloadQuality: PreferredQuality = PreferredQuality.HIGH,
    audioDownloadQuality: AudioDownloadQuality = AudioDownloadQuality.HIGH,
    onChangeDownloadQuality: (PreferredQuality) -> Unit = {},
    onChangeAudioDownloadQuality: (AudioDownloadQuality) -> Unit = {},
    onConfirmDownloadWithOptions: ((DownloadType, PreferredQuality, AudioDownloadQuality, Boolean) -> Unit)? = null,
    onAddToPlaylist: (playlistId: String, songId: String) -> Unit = { _, _ -> },
    onCreatePlaylist: (name: String) -> Unit = {},
    onSelectUpNextSong: (Song) -> Unit,
    onReorderQueue: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    isDisliked: Boolean = false,
    isChannelSubscribed: Boolean = true,
    isLoadingComments: Boolean = false,
    onToggleSubscribe: () -> Unit = {},
    onOpenChannel: (String, String) -> Unit = { _, _ -> },
    onOpenChannelWithVideo: ((String, String, String) -> Unit)? = null,
    externalExpandFraction: Float = 1f,
    isInteractiveDockTransition: Boolean = false,
    isDragTransitionActive: Boolean = false,
    onMinimizeDragDelta: ((Float) -> Unit)? = null,
    onMinimizeDragEnd: ((Boolean) -> Unit)? = null,
    showUsageHint: Boolean = false,
    onDismissUsageHint: () -> Unit = {},
    showOverflowHint: Boolean = false,
    onDismissOverflowHint: () -> Unit = {},
    showQueueHint: Boolean = false,
    onDismissQueueHint: () -> Unit = {},
    isDownloaded: Boolean = false,
    rememberPlaybackPosition: Boolean = true,
    onToggleRememberPlaybackPosition: (Boolean) -> Unit = {},
    isUpNextGridView: Boolean = false,
    onToggleUpNextGridView: (Boolean) -> Unit = {},
    gestureControlsEnabled: Boolean = false,
    onToggleGestureControls: (Boolean) -> Unit = {},
    initialShowInVideoCaptions: Boolean = false,
    onToggleInVideoCaptions: (Boolean) -> Unit = {},
    subtitleCues: List<SubtitleCue> = emptyList(),
    availableCaptionTracks: List<CaptionTrackInfo> = emptyList(),
    selectedCaptionTrack: CaptionTrackInfo? = null,
    isLoadingCaptions: Boolean = false,
    onSelectCaptionTrack: (CaptionTrackInfo?) -> Unit = {},
    equalizerSummary: String = "إيقاف",
    onOpenEqualizer: () -> Unit = {},
    volumeBoostEnabled: Boolean = false,
    volumeBoostPercent: Int = 0,
    audioFrequencyPercent: Int = 0,
    volumeBoostScope: VolumeBoostScope = VolumeBoostScope.APP_ONLY,
    onUpdateVolumeBoost: (Boolean, Int, Int, VolumeBoostScope) -> Unit = { _, _, _, _ -> },
    onResetVolumeBoost: () -> Unit = {},
    isUpcomingPremiere: Boolean = false,
    premiereStartTimeMs: Long = 0L,
    premiereStatusMessage: String? = null,
    onRefreshPremiere: () -> Unit = {},
    onRemindPremiere: () -> Unit = {},
    playerButtonLayout: PlayerButtonLayoutConfig = PlayerButtonLayoutConfig.DEFAULT,
    onUpdatePlayerButtonLayout: (PlayerButtonLayoutConfig) -> Unit = {},
    isBluetoothEnabled: Boolean = false,
    bluetoothConnectedName: String? = null,
    onOpenBluetooth: () -> Unit = {},
    onEnterPip: () -> Unit = {},
    abLoopStartMs: Long? = null,
    abLoopEndMs: Long? = null,
    onToggleAbLoop: () -> Unit = {},
    onClearAbLoop: () -> Unit = {},
    onCaptureSnapshot: () -> Unit = {},
    onEnterCarMode: () -> Unit = {},
    onEditAndDesignVideo: (() -> Unit)? = null,
    onConvertVideoToMp3: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val hapticFeedback = LocalHapticFeedback.current
    val customTheme = LocalCustomTheme.current

    val normalizedAvailableHeights = remember(availableQualityHeights) {
        availableQualityHeights.filter { it >= 144 }.distinct().sortedDescending()
    }
    val effectiveCurrentHeightPx = remember(
        activeQualityHeightPx,
        actualPlayingHeightPx,
        normalizedAvailableHeights,
        activeQuality
    ) {
        when {
            activeQualityHeightPx != null && activeQualityHeightPx > 0 -> activeQualityHeightPx
            actualPlayingHeightPx != null && actualPlayingHeightPx > 0 -> actualPlayingHeightPx
            normalizedAvailableHeights.isNotEmpty() -> {
                if (activeQuality == PreferredQuality.AUTO) {
                    normalizedAvailableHeights.first()
                } else {
                    normalizedAvailableHeights.filter { it <= activeQuality.maxHeightPx }.maxOrNull()
                        ?: normalizedAvailableHeights.minOrNull()
                }
            }
            else -> null
        }
    }
    val isAutoQualityMode = activeQuality == PreferredQuality.AUTO &&
        activeQualityHeightPx == null &&
        normalizedAvailableHeights.size > 1
    val qualityShortBadge = remember(effectiveCurrentHeightPx, isAutoQualityMode, activeQuality) {
        val h = effectiveCurrentHeightPx ?: activeQuality.maxHeightPx
        val badge = com.example.data.remote.MediaStreamResolver.formatShortQualityBadge(h)
        if (isAutoQualityMode && effectiveCurrentHeightPx != null) {
            "تلقائي • $badge"
        } else if (isAutoQualityMode) {
            "تلقائي"
        } else {
            badge
        }
    }
    val nextLowerAvailableHeight = remember(normalizedAvailableHeights, effectiveCurrentHeightPx, activeQuality) {
        if (normalizedAvailableHeights.isEmpty()) {
            null
        } else {
            val curH = effectiveCurrentHeightPx ?: activeQuality.maxHeightPx
            normalizedAvailableHeights.filter { it < curH }.maxOrNull()
        }
    }
    val effectiveOnLowerQuality: (() -> Unit)? = if (normalizedAvailableHeights.isNotEmpty()) {
        if (nextLowerAvailableHeight != null) onLowerQuality else null
    } else {
        onLowerQuality
    }
    val lowerQualityLabelText = nextLowerAvailableHeight?.let { "جودة أقل (${it}p)" }

    DisposableEffect(hostView, isPlaying) {
        hostView.keepScreenOn = isPlaying
        onDispose {
            hostView.keepScreenOn = false
        }
    }

    var showLyricsSheet by remember { mutableStateOf(false) }
    var showInVideoCaptions by remember(initialShowInVideoCaptions) { mutableStateOf(initialShowInVideoCaptions) }
    var showVideoOverlayControls by remember { mutableStateOf(true) }
    var overlayInteractionTick by remember { mutableIntStateOf(0) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showDownloadFormatSheet by remember { mutableStateOf(false) }
    var showRedownloadConfirmDialog by remember { mutableStateOf(false) }
    var pendingCancelDownloadId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(activeDownloadState?.downloadId) {
        if (activeDownloadState == null) {
            pendingCancelDownloadId = null
        }
    }
    var showPlayNextSheet by remember { mutableStateOf(false) }
    var showSpeedVoiceSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showOverflowSheet by remember { mutableStateOf(false) }
    var showCustomizeButtonsDialog by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showDescriptionSheet by remember { mutableStateOf(false) }
    var isCommentsExpanded by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var isCreatingNewPlaylistInDialog by remember { mutableStateOf(false) }
    var newCommentText by remember { mutableStateOf("") }
    val songComments by remember(song.id, commentsFlow) {
        commentsFlow ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val playerListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    val fullscreenProgress = remember { Animatable(if (isFullscreen) 1f else 0f) }
    var isInteractiveFullscreenDrag by remember { mutableStateOf(false) }
    var activeGestureHud by remember { mutableStateOf<GestureHudState?>(null) }
    var gestureHudReleaseTick by remember { mutableIntStateOf(0) }
    var isGestureHudDragging by remember { mutableStateOf(false) }
    val currentIsFullscreen by rememberUpdatedState(isFullscreen)
    val hasModalOverlayOpen = showQualityDialog ||
        showSettingsSheet ||
        showOverflowSheet ||
        showQueueSheet ||
        showDownloadFormatSheet ||
        showRedownloadConfirmDialog ||
        pendingCancelDownloadId != null ||
        showPlayNextSheet ||
        showSpeedVoiceSheet ||
        showPlaylistDialog ||
        showDescriptionSheet

    val defaultHeatmapPoints = remember(song.id) {
        com.example.data.remote.MediaStreamResolver.defaultHeatmapCurve(
            seedKey = song.youtubeVideoId.ifBlank { song.id }
        )
    }
    var heatmapIntensities by remember(song.id) { mutableStateOf(defaultHeatmapPoints) }

    LaunchedEffect(song.id, song.youtubeVideoId, isPlaying) {
        if (!isPlaying) {
            heatmapIntensities = defaultHeatmapPoints
            return@LaunchedEffect
        }
        val vid = song.youtubeVideoId.trim()
        if (vid.isNotBlank() && !RahmaCatalog.isLocalMediaSong(song)) {
            delay(400L)
            val fetched = runCatching {
                com.example.data.remote.MediaStreamResolver.fetchVideoHeatmapData(vid)
            }.getOrNull()
            if (fetched != null && fetched.normalizedIntensities.isNotEmpty()) {
                heatmapIntensities = fetched.normalizedIntensities
            }
        }
    }

    LaunchedEffect(song.id, isFullscreen) {
        dragOffsetY.snapTo(0f)
        isScreenLocked = false
        showVideoOverlayControls = true
        overlayInteractionTick++
        if (!isInteractiveFullscreenDrag) {
            fullscreenProgress.animateTo(
                targetValue = if (isFullscreen) 1f else 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 3000f
                )
            )
        }
    }

    LaunchedEffect(
        showVideoOverlayControls,
        isPlaying,
        isVideoMode,
        isScreenLocked,
        hasModalOverlayOpen,
        overlayInteractionTick,
        song.id,
        isFullscreen
    ) {
        if (showVideoOverlayControls && isVideoMode && isPlaying && !isScreenLocked && !hasModalOverlayOpen) {
            delay(3000L)
            showVideoOverlayControls = false
        }
    }

    LaunchedEffect(gestureHudReleaseTick, isGestureHudDragging) {
        if (!isGestureHudDragging && activeGestureHud != null) {
            delay(1100L)
            activeGestureHud = null
        }
    }

    // Back handler: exits fullscreen if active, else collapses player
    BackHandler {
        if (isFullscreen) onToggleFullscreen() else onClose()
    }

    val backdropAlpha = if (isInteractiveDockTransition) {
        0f
    } else if (isFullscreen) {
        (0.18f + 0.82f * fullscreenProgress.value.coerceIn(0f, 1f)).coerceIn(0.18f, 1f)
    } else {
        // Keep the video completely bright and clear (never fade to black) while dragging down to minimize
        1f
    }
    val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val effectiveStatusBarTopDp = if (isFullscreen) {
        statusBarTopDp * (1f - fullscreenProgress.value.coerceIn(0f, 1f))
    } else {
        statusBarTopDp * externalExpandFraction.coerceIn(0f, 1f) * (1f - fullscreenProgress.value.coerceIn(0f, 1f))
    }

    val handleFullscreenDragDelta: (Float, Float) -> Unit = { deltaY, dragRangePx ->
        isInteractiveFullscreenDrag = true
        coroutineScope.launch {
            val next = computeInteractiveFullscreenProgress(
                currentProgress = fullscreenProgress.value,
                deltaY = deltaY,
                rangePx = dragRangePx
            )
            fullscreenProgress.snapTo(next)
        }
    }

    val handleFullscreenDragEnd: (Boolean) -> Unit = { shouldToggle ->
        isInteractiveFullscreenDrag = false
        val fp = fullscreenProgress.value
        val trigger = if (currentIsFullscreen) {
            shouldToggle || fp <= 0.74f
        } else {
            shouldToggle || fp >= 0.26f
        }
        if (trigger) {
            val targetAfterToggle = if (currentIsFullscreen) 0f else 1f
            coroutineScope.launch {
                fullscreenProgress.animateTo(
                    targetValue = targetAfterToggle,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
                onToggleFullscreen()
            }
        } else {
            coroutineScope.launch {
                fullscreenProgress.animateTo(
                    targetValue = if (currentIsFullscreen) 1f else 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
        }
    }

    var interactiveFullscreenRangePx by remember { mutableStateOf(320f) }

    val interactiveGestureModifier = Modifier.playerInteractiveGestures(
        context = context,
        enabled = !isScreenLocked,
        isFullscreen = isFullscreen,
        isVideoMode = isVideoMode,
        gestureControlsEnabled = gestureControlsEnabled,
        onFullscreenDragDelta = { deltaY, viewHeightPx ->
            val range = maxOf(interactiveFullscreenRangePx, viewHeightPx * 0.48f, 220f)
            handleFullscreenDragDelta(deltaY, range)
        },
        onFullscreenDragEnd = handleFullscreenDragEnd,
        onMinimizeDragDelta = { deltaY ->
            if (onMinimizeDragDelta != null) {
                onMinimizeDragDelta(deltaY)
            } else {
                coroutineScope.launch {
                    dragOffsetY.snapTo((dragOffsetY.value + deltaY).coerceAtLeast(0f))
                }
            }
        },
        onMinimizeDragEnd = { shouldMinimize ->
            if (shouldMinimize) {
                onDismissUsageHint()
            }
            if (onMinimizeDragEnd != null) {
                onMinimizeDragEnd(shouldMinimize)
            } else if (shouldMinimize) {
                onClose()
                coroutineScope.launch { dragOffsetY.snapTo(0f) }
            } else {
                coroutineScope.launch {
                    dragOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = 480,
                            easing = FastOutSlowInEasing
                        )
                    )
                }
            }
        },
        onGestureHudUpdate = { hud ->
            isGestureHudDragging = true
            activeGestureHud = hud
        },
        onGestureHudRelease = {
            isGestureHudDragging = false
            gestureHudReleaseTick++
        }
    )

    val isDockMidTransition = isInteractiveDockTransition &&
        externalExpandFraction > 0.005f &&
        externalExpandFraction < 0.995f
    val isVideoFrozenForDrag = isDragTransitionActive || isDockMidTransition || dragOffsetY.value > 1f
    val isFullscreenFrozenForDrag = isDragTransitionActive ||
        isInteractiveFullscreenDrag ||
        (isFullscreen && fullscreenProgress.value < 0.985f)

    Surface(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isInteractiveDockTransition && !isFullscreen) Modifier
                else Modifier.background(Color.Black.copy(alpha = backdropAlpha))
            )
            .padding(top = effectiveStatusBarTopDp),
        color = Color.Transparent
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val containerHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val dockedVideoHeightPx = (containerWidthPx * 9f / 16f).coerceAtMost(containerHeightPx * 0.52f)
            val centeredDropPx = ((containerHeightPx - dockedVideoHeightPx) / 2f).coerceAtLeast(120f)
            SideEffect {
                interactiveFullscreenRangePx = centeredDropPx.coerceAtLeast(220f)
            }

            if (isFullscreen) {
                val fp = fullscreenProgress.value.coerceIn(0f, 1f)
                val liftFraction = (1f - fp).coerceIn(0f, 1f)
                // Subtle watch-surface reveal behind the rising video during interactive swipe-up restore
                if (liftFraction > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(customTheme.background.copy(alpha = (liftFraction * 0.94f).coerceIn(0f, 0.94f)))
                    )
                }
                // Fullscreen Built-in Video Player with interactive gradual swipe-up restore to docked top
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = -(liftFraction * centeredDropPx)
                            alpha = 1f
                        }
                        .clip(RoundedCornerShape((liftFraction * 14f).dp))
                        .background(Color.Black.copy(alpha = (1f - liftFraction * 0.45f).coerceIn(0.55f, 1f)))
                        .then(interactiveGestureModifier)
                        .clickable {
                            showVideoOverlayControls = !showVideoOverlayControls
                            overlayInteractionTick++
                        }
                        .testTag("player_fullscreen_container")
                ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (isUpcomingPremiere) {
                        PremiereCountdownPlayerOverlay(
                            title = song.arabicTitle,
                            thumbnailUrl = RahmaCatalog.resolvedThumbnailUrl(song),
                            premiereStartTimeMs = premiereStartTimeMs.takeIf { it > 0L } ?: song.premiereStartTimeMs,
                            statusMessage = premiereStatusMessage,
                            onRefreshNow = onRefreshPremiere,
                            onRemindMe = onRemindPremiere,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        NativeMediaPlayerView(
                            player = exoPlayer,
                            isResolvingStream = isResolvingStream,
                            isBuffering = isBuffering,
                            errorMessage = playbackError,
                            recoveryStatusMessage = recoveryStatusMessage,
                            fallbackEmbedUrl = fallbackEmbedUrl,
                            useWebFallback = useWebFallback,
                            snifferTargetUrl = snifferTargetUrl,
                            thumbnailUrl = song.thumbnailUrl,
                            contentScale = if (videoAspectMode == VideoAspectMode.CROP) ContentScale.Crop else ContentScale.Fit,
                            onRetry = onRetryPlayback,
                            onLowerQuality = effectiveOnLowerQuality,
                            lowerQualityLabel = lowerQualityLabelText,
                            onStreamCaptured = onStreamCaptured,
                            onSnifferFailed = onSnifferFailed,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (!isUpcomingPremiere && !useWebFallback && !isFullscreenFrozenForDrag && (!isVideoMode || showVideoOverlayControls) && !isResolvingStream && !isBuffering && playbackError == null) {
                    // Top bar in Fullscreen: Title + Quality + Exit Fullscreen
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = song.arabicTitle,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x99000000))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xBB0A0A0A))
                                    .border(0.8.dp, YouTubeGold.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                                    .clickable { showQualityDialog = true }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("player_overlay_quality_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.HighQuality,
                                        contentDescription = "تغيير الجودة",
                                        tint = YouTubeGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = qualityShortBadge,
                                        color = YouTubeGold,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (isFullscreen) onToggleFullscreen()
                                },
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xBB0A0A0A))
                                    .testTag("player_fullscreen_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FullscreenExit,
                                    contentDescription = "خروج من ملء الشاشة",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    // Center Previous, Play/Pause, Next controls
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    overlayInteractionTick++
                                    onPlayPrevious()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x88000000))
                                    .testTag("player_previous_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SkipPrevious,
                                    contentDescription = "السابق",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (isPlaying) {
                                        showVideoOverlayControls = true
                                    }
                                    overlayInteractionTick++
                                    onTogglePlayPause()
                                },
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(YouTubeRed)
                                    .testTag("player_center_play_pause")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    overlayInteractionTick++
                                    onPlayNext()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x88000000))
                                    .testTag("player_next_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SkipNext,
                                    contentDescription = "التالي",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    // Bottom Seekbar + Always-visible Curved Heatmap in Fullscreen (isolated from root player recomposition)
                    PlayerFullscreenProgressSection(
                        song = song,
                        heatmapIntensities = heatmapIntensities,
                        fallbackPositionSeconds = currentPositionSeconds,
                        fallbackDurationSeconds = durationSeconds,
                        fallbackBufferedFraction = bufferedFraction,
                        fallbackCachingAhead = isCachingPlaybackAhead,
                        playbackProgressFlow = playbackProgressFlow,
                        onInteraction = { overlayInteractionTick++ },
                        onSeekPreview = onSeekPreview,
                        onSeekTo = {
                            overlayInteractionTick++
                            onSeekTo(it)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                    )
                }

                PlayerGestureHudPill(
                    hud = activeGestureHud,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        } else {
            val minimizeDragModifier = Modifier.dragDownToMinimize(
                enabled = !isFullscreen,
                onDragDelta = { deltaY ->
                    if (onMinimizeDragDelta != null) {
                        onMinimizeDragDelta(deltaY)
                    } else {
                        coroutineScope.launch {
                            dragOffsetY.snapTo((dragOffsetY.value + deltaY).coerceAtLeast(0f))
                        }
                    }
                },
                onDragEnd = { shouldMinimize ->
                    if (shouldMinimize) {
                        onDismissUsageHint()
                    }
                    if (onMinimizeDragEnd != null) {
                        onMinimizeDragEnd(shouldMinimize)
                    } else if (shouldMinimize) {
                        onClose()
                        coroutineScope.launch { dragOffsetY.snapTo(0f) }
                    } else {
                        coroutineScope.launch {
                            dragOffsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = 480,
                                    easing = FastOutSlowInEasing
                                )
                            )
                        }
                    }
                }
            )

            val standaloneCornerDp = if (isInteractiveDockTransition) {
                0.dp
            } else {
                (dragOffsetY.value / 24f).coerceIn(0f, 12f).dp
            }
            val topStripHeightDp = 14.dp * externalExpandFraction.coerceIn(0f, 1f)
            val enterFullscreenProgress = fullscreenProgress.value.coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (!isInteractiveDockTransition) {
                            translationY = dragOffsetY.value
                        }
                        alpha = 1f
                    }
                    .clip(RoundedCornerShape(topStart = standaloneCornerDp, topEnd = standaloneCornerDp))
                    .background(customTheme.background)
            ) {
                // Progressive black immersive backdrop that fades in as user swipes down toward fullscreen
                if (enterFullscreenProgress > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                            .background(Color.Black.copy(alpha = (enterFullscreenProgress * 0.98f).coerceIn(0f, 0.98f)))
                    )
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Slim draggable handle strip right above the 16:9 edge-to-edge player
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(topStripHeightDp)
                            .graphicsLayer {
                                alpha = (1f - enterFullscreenProgress * 2.2f).coerceIn(0f, 1f)
                            }
                            .background(Color.Black)
                            .then(minimizeDragModifier)
                            .testTag("player_top_bar"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (topStripHeightDp >= 6.dp) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.35f))
                                    .testTag("player_drag_handle")
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .zIndex(2f)
                            .graphicsLayer {
                                if (enterFullscreenProgress > 0f) {
                                    translationY = enterFullscreenProgress * centeredDropPx
                                }
                                alpha = 1f
                            }
                            .background(Color.Black)
                            .then(interactiveGestureModifier)
                            .clickable {
                                showVideoOverlayControls = !showVideoOverlayControls
                                overlayInteractionTick++
                            }
                            .testTag("player_video_box")
                    ) {
                    if (isUpcomingPremiere) {
                        PremiereCountdownPlayerOverlay(
                            title = song.arabicTitle,
                            thumbnailUrl = RahmaCatalog.resolvedThumbnailUrl(song),
                            premiereStartTimeMs = premiereStartTimeMs.takeIf { it > 0L } ?: song.premiereStartTimeMs,
                            statusMessage = premiereStatusMessage,
                            onRefreshNow = onRefreshPremiere,
                            onRemindMe = onRemindPremiere,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (isVideoMode) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            NativeMediaPlayerView(
                                player = exoPlayer,
                                isResolvingStream = isResolvingStream,
                                isBuffering = isBuffering,
                                errorMessage = playbackError,
                                recoveryStatusMessage = recoveryStatusMessage,
                                fallbackEmbedUrl = fallbackEmbedUrl,
                                useWebFallback = useWebFallback,
                                snifferTargetUrl = snifferTargetUrl,
                                thumbnailUrl = song.thumbnailUrl,
                                contentScale = if (videoAspectMode == VideoAspectMode.CROP) ContentScale.Crop else ContentScale.Fit,
                                onRetry = onRetryPlayback,
                                onLowerQuality = effectiveOnLowerQuality,
                                lowerQualityLabel = lowerQualityLabelText,
                                onStreamCaptured = onStreamCaptured,
                                onSnifferFailed = onSnifferFailed,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color(song.gradientStartHex),
                                            Color(0xFF140509),
                                            Color.Black
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(140.dp)
                                    .clip(CircleShape)
                                    .border(4.dp, Color(0xFF333333), CircleShape)
                                    .background(Color.Black),
                                contentAlignment = Alignment.Center
                            ) {
                                val vinylThumb = RahmaCatalog.resolvedThumbnailUrl(song)
                                    ?: RahmaCatalog.resolvedAvatarUrl(song)
                                if (RahmaCatalog.isLocalMediaSong(song) || !song.localFilePath.isNullOrBlank() || song.thumbnailLocalPath.isNotBlank()) {
                                    RealMediaThumbnail(
                                        uriString = vinylThumb ?: song.externalUrl,
                                        localFilePath = song.localFilePath,
                                        thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                                        youtubeVideoId = song.youtubeVideoId,
                                        mediaType = song.mediaType,
                                        contentDescription = song.arabicTitle,
                                        targetWidthDp = 84,
                                        targetHeightDp = 84,
                                        modifier = Modifier
                                            .size(80.dp)
                                            .clip(CircleShape)
                                    )
                                } else if (vinylThumb != null) {
                                    val sizedVinyl = com.example.data.cache.AppCacheManager.rememberSizedImageModel(
                                        rawUrl = vinylThumb,
                                        widthDp = 84,
                                        heightDp = 84,
                                        compactCard = true
                                    )
                                    AsyncImage(
                                        model = sizedVinyl ?: vinylThumb,
                                        contentDescription = song.arabicTitle,
                                        contentScale = ContentScale.Crop,
                                        placeholder = painterResource(id = R.drawable.mrtubi_app_icon_1795338076767),
                                        error = painterResource(id = R.drawable.mrtubi_app_icon_1795338076767),
                                        modifier = Modifier
                                            .size(80.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.mrtubi_app_icon_1795338076767),
                                        contentDescription = song.arabicTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(80.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }

                    // Screen-Lock Minimal Unlock Pill
                    if (isScreenLocked) {
                        if (showVideoOverlayControls) {
                            Surface(
                                onClick = { isScreenLocked = false },
                                color = Color(0xCC111111),
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 14.dp)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("player_unlock_screen_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LockOpen,
                                        contentDescription = "فتح القفل",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "الشاشة مقفلة • اضغط لفتح القفل",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else if (!useWebFallback && !isVideoFrozenForDrag && (!isVideoMode || showVideoOverlayControls)) {
                        // Subtle top & bottom gradient scrims inside 16:9 player
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xAA000000), Color.Transparent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0x99000000))
                                    )
                                )
                        )

                        // Top Overlay Row inside Video: Settings gear + customizable Inside-Video buttons (default: Voice Type & Equalizer) + Minimize chevron
                        val isLocalMediaVideoTop = song.id.startsWith("local_") ||
                            song.category == com.example.model.SongCategory.LOCAL_MEDIA ||
                            (song.youtubeVideoId.isBlank() && (
                                com.example.data.cache.AppCacheManager.isLocalMediaUri(song.externalUrl) ||
                                    com.example.data.cache.AppCacheManager.isLocalMediaUri(song.localFilePath) ||
                                    com.example.data.cache.AppCacheManager.isLocalMediaUri(song.resolvedStreamUrl)
                                ))
                        val topOverflowUrl = song.externalUrl?.takeIf { it.isNotBlank() }
                            ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                IconButton(
                                    onClick = {
                                        overlayInteractionTick++
                                        showSettingsSheet = true
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("player_video_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "إعدادات التشغيل",
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                playerButtonLayout.insideVideo.forEach { customBtn ->
                                    when (customBtn) {
                                        PlayerCustomButton.VOICE_EFFECT -> {
                                            val isVoiceActive = voiceEffect != AudioVoiceEffect.NORMAL ||
                                                kotlin.math.abs(playbackSpeed - 1.0f) >= 0.03f ||
                                                volumeBoostEnabled
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    showSpeedVoiceSheet = true
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_voice_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.GraphicEq,
                                                    contentDescription = "نوع الصوت",
                                                    tint = if (isVoiceActive) YouTubeGold else Color.White,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.EQUALIZER -> {
                                            val isEqActive = equalizerSummary.isNotBlank() && equalizerSummary != "إيقاف"
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    onOpenEqualizer()
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_equalizer_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Tune,
                                                    contentDescription = "المعادل الصوتي",
                                                    tint = if (isEqActive) YouTubeGold else Color.White,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.QUALITY -> {
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    showQualityDialog = true
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_quality_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.HighQuality,
                                                    contentDescription = "الجودة",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.PLAY_NEXT_MODE -> {
                                            val modeIcon = when {
                                                isLooping -> Icons.Default.RepeatOne
                                                isShuffle -> Icons.Default.Shuffle
                                                else -> Icons.Default.Repeat
                                            }
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    showPlayNextSheet = true
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_play_next_button")
                                            ) {
                                                Icon(
                                                    imageVector = modeIcon,
                                                    contentDescription = "التشغيل التالي والتكرار",
                                                    tint = if (isLooping || isShuffle) YouTubeGold else Color.White,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.LOCK_SCREEN -> {
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    isScreenLocked = true
                                                    showVideoOverlayControls = true
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_lock_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = "قفل الشاشة",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.VIDEO_AUDIO_MODE -> {
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    onToggleVideoAudio()
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_audio_mode_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Headphones,
                                                    contentDescription = "صوت / فيديو",
                                                    tint = if (!isVideoMode) YouTubeGold else Color.White,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.SHARE -> {
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    ShareHelper.shareSong(context, song)
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_share_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Share,
                                                    contentDescription = "مشاركة",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.DOWNLOAD -> {
                                            if (!isLocalMediaVideoTop) {
                                                IconButton(
                                                    onClick = {
                                                        overlayInteractionTick++
                                                        if (isDownloaded) {
                                                            showRedownloadConfirmDialog = true
                                                        } else if (defaultDownloadType == "FULL_VIDEO" || defaultDownloadType == "AUDIO_ONLY") {
                                                            onDownloadClick()
                                                        } else {
                                                            showDownloadFormatSheet = true
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                        .testTag("player_video_download_button")
                                                ) {
                                                    Icon(
                                                        imageVector = if (isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                                                        contentDescription = "تنزيل",
                                                        tint = if (isDownloaded) YouTubeGold else Color.White,
                                                        modifier = Modifier.size(21.dp)
                                                    )
                                                }
                                            }
                                        }
                                        PlayerCustomButton.PLAYLIST -> {
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    showPlaylistDialog = true
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_playlist_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                                    contentDescription = "حفظ في قائمة",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.FEATURED -> {
                                            if (!basimMode) {
                                                IconButton(
                                                    onClick = {
                                                        overlayInteractionTick++
                                                        onToggleFeatured()
                                                    },
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                        .testTag("player_video_featured_button")
                                                ) {
                                                    Icon(
                                                        imageVector = if (song.isFeatured) Icons.Default.Star else Icons.Default.StarBorder,
                                                        contentDescription = "تمييز الفيديو",
                                                        tint = if (song.isFeatured) YouTubeGold else Color.White,
                                                        modifier = Modifier.size(21.dp)
                                                    )
                                                }
                                            }
                                        }
                                        PlayerCustomButton.EXTERNAL_LINK -> {
                                            if (!topOverflowUrl.isNullOrBlank()) {
                                                IconButton(
                                                    onClick = {
                                                        overlayInteractionTick++
                                                        onOpenExternalUrl(topOverflowUrl)
                                                    },
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                        .testTag("player_video_external_link_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                        contentDescription = "فتح الرابط الأصلي",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                        PlayerCustomButton.BLUETOOTH -> {
                                            val btIcon = when {
                                                !isBluetoothEnabled -> Icons.Default.BluetoothDisabled
                                                bluetoothConnectedName != null -> Icons.Default.BluetoothConnected
                                                else -> Icons.Default.Bluetooth
                                            }
                                            val btTint = when {
                                                bluetoothConnectedName != null -> Color(0xFF34D399)
                                                isBluetoothEnabled -> Color(0xFF60A5FA)
                                                else -> Color.White.copy(alpha = 0.85f)
                                            }
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    onOpenBluetooth()
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_bluetooth_button")
                                            ) {
                                                Icon(
                                                    imageVector = btIcon,
                                                    contentDescription = bluetoothConnectedName?.let { "بلوتوث متصل: $it" } ?: "أجهزة البلوتوث",
                                                    tint = btTint,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.PIP -> {
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    onEnterPip()
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_pip_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PictureInPictureAlt,
                                                    contentDescription = "النافذة العائمة",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.AB_LOOP -> {
                                            val isAbActive = abLoopStartMs != null
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    onToggleAbLoop()
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_ab_loop_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.RepeatOn,
                                                    contentDescription = "تكرار مقطع A-B",
                                                    tint = if (isAbActive) YouTubeGold else Color.White,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.SNAPSHOT -> {
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    onCaptureSnapshot()
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_snapshot_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CameraAlt,
                                                    contentDescription = "التقاط صورة",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        PlayerCustomButton.CAR_MODE -> {
                                            IconButton(
                                                onClick = {
                                                    overlayInteractionTick++
                                                    onEnterCarMode()
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("player_video_car_mode_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DirectionsCar,
                                                    contentDescription = "وضع القيادة",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            IconButton(
                                onClick = {
                                    overlayInteractionTick++
                                    onClose()
                                },
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("player_minimize_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "تصغير المشغل",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        // Active A-B Loop floating status chip inside video
                        if (abLoopStartMs != null) {
                            val aSec = (abLoopStartMs / 1000L).toInt()
                            val bSec = abLoopEndMs?.let { (it / 1000L).toInt() }
                            val badgeText = if (bSec != null) {
                                "A ${String.format("%02d:%02d", aSec / 60, aSec % 60)} ⇄ B ${String.format("%02d:%02d", bSec / 60, bSec % 60)}"
                            } else {
                                "A ${String.format("%02d:%02d", aSec / 60, aSec % 60)} • حدّد B"
                            }
                            Surface(
                                onClick = onClearAbLoop,
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xCC111827),
                                border = BorderStroke(1.dp, YouTubeGold),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 52.dp)
                                    .testTag("player_ab_loop_active_chip")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.RepeatOn, contentDescription = null, tint = YouTubeGold, modifier = Modifier.size(16.dp))
                                    Text(badgeText, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Icon(Icons.Default.Close, contentDescription = "إيقاف تكرار A-B", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        // Center Previous / Pause-Play / Next circular controls
                        if (!isResolvingStream && !isBuffering && playbackError == null) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            overlayInteractionTick++
                                            onPlayPrevious()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x88000000))
                                            .testTag("player_previous_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SkipPrevious,
                                            contentDescription = "السابق",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            if (isPlaying) {
                                                showVideoOverlayControls = true
                                            }
                                            overlayInteractionTick++
                                            onTogglePlayPause()
                                        },
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x99000000))
                                            .testTag("player_center_play_pause")
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                                            tint = Color.White,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            overlayInteractionTick++
                                            onPlayNext()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x88000000))
                                            .testTag("player_next_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SkipNext,
                                            contentDescription = "التالي",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom Overlay inside Video: Timestamp Pill + Quality Pill + Fullscreen Button
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter)
                                    .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 22.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val overlayPublishTime = remember(song.publishDate, song.releaseYear) {
                                    RahmaCatalog.formatRelativePublishTime(
                                        rawDate = song.publishDate,
                                        fallbackYear = song.releaseYear
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PlayerPortraitTimestampPill(
                                        song = song,
                                        fallbackPositionSeconds = currentPositionSeconds,
                                        fallbackDurationSeconds = durationSeconds,
                                        playbackProgressFlow = playbackProgressFlow
                                    )
                                    if (overlayPublishTime.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0x88000000))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = overlayPublishTime,
                                                color = Color(0xFFE0E0E0),
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                modifier = Modifier.testTag("player_publish_time_badge")
                                            )
                                        }
                                    }
                                }

                                if (isVideoMode && !isResolvingStream && playbackError == null) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(Color(0x88000000))
                                                .clickable { showQualityDialog = true }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                                .testTag("player_overlay_quality_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = qualityShortBadge,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        IconButton(
                                            onClick = onToggleFullscreen,
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x88000000))
                                                .testTag("player_fullscreen_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Fullscreen,
                                                contentDescription = "ملء الشاشة",
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    PlayerGestureHudPill(
                        hud = activeGestureHud,
                        modifier = Modifier.align(Alignment.Center)
                    )

                    // Always-visible curved replay heatmap along the bottom edge of the 16:9 player (isolated from root player recomposition)
                    PlayerPortraitHeatmapHost(
                        song = song,
                        heatmapIntensities = heatmapIntensities,
                        fallbackPositionSeconds = currentPositionSeconds,
                        fallbackDurationSeconds = durationSeconds,
                        playbackProgressFlow = playbackProgressFlow,
                        onInteraction = { overlayInteractionTick++ },
                        onSeekTo = onSeekTo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .align(Alignment.BottomCenter)
                    )
                }

                // Flush red progress bar with overlaid temporary playback cache progress bar (isolated leaf composable)
                PlayerPortraitSeekBarHost(
                    song = song,
                    fallbackPositionSeconds = currentPositionSeconds,
                    fallbackDurationSeconds = durationSeconds,
                    fallbackBufferedFraction = bufferedFraction,
                    fallbackCachingAhead = isCachingPlaybackAhead,
                    playbackProgressFlow = playbackProgressFlow,
                    onInteraction = { overlayInteractionTick++ },
                    onSeekPreview = onSeekPreview,
                    onSeekTo = onSeekTo,
                    modifier = Modifier.fillMaxWidth()
                )

                val realChannelDisplay = RahmaCatalog.displayChannelName(song)
                val playerAvatarUrl = RahmaCatalog.resolvedAvatarUrl(song)
                val sourceLabel = RahmaCatalog.displayMediaSourceLabel(song)
                val resolvedSourceLink = song.externalUrl?.takeIf { it.isNotBlank() }
                    ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else null
                val canOpenChannel = realChannelDisplay.isNotBlank() || song.channelId.isNotBlank() || song.youtubeVideoId.isNotBlank()
                val openPublisherChannel: () -> Unit = {
                    val target = if (RahmaCatalog.isLocalMediaSong(song)) {
                        song.channelId.ifBlank { "local_folder_$realChannelDisplay" }
                    } else {
                        song.channelId.ifBlank { song.channelHandle }.ifBlank { realChannelDisplay }
                    }
                    if (onOpenChannelWithVideo != null) {
                        onOpenChannelWithVideo(target, realChannelDisplay, song.youtubeVideoId)
                    } else {
                        onOpenChannel(target, realChannelDisplay)
                    }
                }
                val isOfficialSong = RahmaCatalog.isOfficialRahmaChannel(song)
                var internalSuggestionFilter by remember {
                    mutableStateOf(PlayerSuggestionFilter.ALL)
                }
                val activeSuggestionFilter = selectedSuggestionFilter ?: internalSuggestionFilter
                val selectSuggestionFilter: (PlayerSuggestionFilter) -> Unit = { chosen ->
                    internalSuggestionFilter = chosen
                    onSelectSuggestionFilter(chosen)
                }
                val filteredUpNext = remember(
                    activeSuggestionFilter,
                    song.id,
                    song.channelId,
                    song.channelHandle,
                    upNextSongs,
                    allCatalogSongs,
                    sameChannelFetchedSongs,
                    downloadedSongs,
                    favoriteIds,
                    likedIds,
                    dislikedIds,
                    subscribedChannelKeys,
                    recentPlayedChannelKeys,
                    recentPlayedSongIds,
                    basimMode
                ) {
                    filterPlayerSuggestions(
                        filter = activeSuggestionFilter,
                        currentSong = song,
                        baseUpNextSongs = upNextSongs,
                        allCatalogSongs = allCatalogSongs,
                        sameChannelExtraSongs = sameChannelFetchedSongs,
                        downloadedSongs = downloadedSongs,
                        favoriteIds = favoriteIds,
                        likedIds = likedIds,
                        dislikedIds = dislikedIds,
                        subscribedChannelKeys = subscribedChannelKeys,
                        recentPlayedChannelKeys = recentPlayedChannelKeys,
                        recentPlayedSongIds = recentPlayedSongIds,
                        basimMode = basimMode
                    )
                }
                val activeFilteredQueue = remember(song, filteredUpNext) {
                    listOf(song) + filteredUpNext
                }
                LaunchedEffect(activeSuggestionFilter, song.id, filteredUpNext) {
                    onSyncFilteredQueue(activeFilteredQueue)
                }
                LaunchedEffect(activeSuggestionFilter, song.id, filteredUpNext.size) {
                    if (activeSuggestionFilter == PlayerSuggestionFilter.SAME_CHANNEL &&
                        !RahmaCatalog.isLocalMediaSong(song) &&
                        filteredUpNext.size < 6
                    ) {
                        onRequestSameChannelSongs(song)
                    }
                }
                val revealedUpNextCount = rememberProgressiveVisibleCount(
                    totalCount = filteredUpNext.size,
                    resetKey = song.id to activeSuggestionFilter
                )
                val progressiveUpNext = remember(filteredUpNext, revealedUpNextCount) {
                    filteredUpNext.take(revealedUpNextCount)
                }

                // Scrollable Watch Content Below Video + Floating Queue Button
                val contentLiftAlpha = (1f - enterFullscreenProgress * 1.45f).coerceIn(0f, 1f)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .graphicsLayer {
                            alpha = contentLiftAlpha
                            translationY = enterFullscreenProgress * (containerHeightPx * 0.14f)
                        }
                        .background(customTheme.background)
                ) {
                    val upNextGridColumns = if (maxWidth >= 600.dp) 3 else 2
                LazyColumn(
                    state = playerListState,
                    flingBehavior = rememberSmoothFlingBehavior(),
                    modifier = Modifier
                        .fillMaxSize()
                        .background(customTheme.background)
                        .swipeDownToFullscreen(
                            enabled = isVideoMode && !isFullscreen && !isScreenLocked,
                            canSwipeNow = {
                                isVideoMode &&
                                    !isFullscreen &&
                                    playerListState.firstVisibleItemIndex == 0 &&
                                    playerListState.firstVisibleItemScrollOffset == 0
                            },
                            canStartAtOffset = { offset, size ->
                                val commentsItem = playerListState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.key == "player_comments_card_item" || it.index == 2 }
                                val maxStartY = commentsItem?.let { (it.offset + it.size).toFloat() }
                                    ?: (size.height * 0.56f)
                                offset.y <= maxStartY
                            },
                            onDragDelta = { deltaY ->
                                handleFullscreenDragDelta(deltaY, centeredDropPx.coerceAtLeast(220f))
                            },
                            onDragEnd = handleFullscreenDragEnd
                        )
                        .testTag("player_content_list")
                ) {
                    // 1. Title, Meta Line (...المزيد), and Channel + Subscribe Row
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                        ) {
                            Spacer(modifier = Modifier.height(8.dp))
                            FeatureHintBanner(
                                hint = UsageHintType.PLAYER_SWIPE_AND_TOOLS,
                                visible = showUsageHint && externalExpandFraction >= 0.85f && !isScreenLocked,
                                customTheme = customTheme,
                                onDismiss = onDismissUsageHint,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            val displayTitle = if (song.title.isNotBlank() && song.title != song.arabicTitle) {
                                "${song.arabicTitle} (${song.title})"
                            } else {
                                song.arabicTitle
                            }
                            Text(
                                text = displayTitle,
                                color = customTheme.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 24.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            val handleOrChannel = song.channelHandle.takeIf { it.isNotBlank() } ?: realChannelDisplay
                            val metaRelativePublishTime = remember(song.publishDate, song.releaseYear) {
                                RahmaCatalog.formatRelativePublishTime(
                                    rawDate = song.publishDate,
                                    fallbackYear = song.releaseYear
                                )
                            }
                            val metaSummary = listOfNotNull(
                                handleOrChannel,
                                song.likesCount.takeIf { it.isNotBlank() }?.let { "$it معجب" },
                                song.viewsCount.takeIf {
                                    !RahmaCatalog.isGenericPlaceholderStat(it, realChannelDisplay, sourceLabel) &&
                                        !it.equals(song.sourcePlatform, ignoreCase = true)
                                },
                                metaRelativePublishTime.takeIf {
                                    it.isNotBlank() &&
                                        !RahmaCatalog.isGenericPlaceholderStat(it, realChannelDisplay, sourceLabel) &&
                                        !it.equals(song.sourcePlatform, ignoreCase = true)
                                }
                            ).distinct().joinToString("  •  ")

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { showDescriptionSheet = true }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = metaSummary,
                                    color = customTheme.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "...المزيد",
                                    color = customTheme.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Channel Avatar + Name + Subscribe Pill Row (matches YouTube Watch UI)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .pointerInput(canOpenChannel, song.id, realChannelDisplay) {
                                            detectTapGestures(onTap = { if (canOpenChannel) openPublisherChannel() })
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable(enabled = canOpenChannel) { openPublisherChannel() }
                                            .testTag("player_publisher_card_button")
                                    ) {
                                        if (RahmaCatalog.isLocalMediaSong(song)) {
                                            RealMediaThumbnail(
                                                uriString = playerAvatarUrl ?: song.externalUrl,
                                                localFilePath = song.localFilePath,
                                                youtubeVideoId = "",
                                                mediaType = song.mediaType,
                                                contentDescription = realChannelDisplay,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            PublisherAvatar(
                                                avatarUrl = playerAvatarUrl,
                                                channelName = realChannelDisplay,
                                                size = 38.dp
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = realChannelDisplay,
                                                color = customTheme.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f, fill = false)
                                                    .testTag("player_real_publisher_name")
                                            )
                                            if (isOfficialSong) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Default.Verified,
                                                    contentDescription = "قناة موثقة",
                                                    tint = Color(0xFF64B5F6),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                        val subLine = song.channelSubscribersCount.takeIf { it.isNotBlank() }
                                            ?: song.channelHandle.takeIf { it.isNotBlank() }
                                        if (!subLine.isNullOrBlank()) {
                                            Text(
                                                text = subLine,
                                                color = customTheme.textSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                val isLocalMediaChannel = RahmaCatalog.isLocalMediaSong(song) ||
                                    song.channelId.startsWith("local_folder_") ||
                                    song.id.startsWith("local_")
                                if (!isLocalMediaChannel) {
                                    Spacer(modifier = Modifier.width(8.dp))

                                    val subscribeBg = if (isChannelSubscribed) {
                                        customTheme.surfaceVariant
                                    } else if (customTheme.isDark) {
                                        Color.White
                                    } else {
                                        Color(0xFF0F0F0F)
                                    }
                                    val subscribeContentColor = if (isChannelSubscribed) {
                                        customTheme.textPrimary
                                    } else if (customTheme.isDark) {
                                        Color(0xFF0F0F0F)
                                    } else {
                                        Color.White
                                    }

                                    Surface(
                                        onClick = onToggleSubscribe,
                                        color = subscribeBg,
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .testTag("player_subscribe_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (isChannelSubscribed) {
                                                Icon(
                                                    imageVector = Icons.Default.NotificationsActive,
                                                    contentDescription = null,
                                                    tint = subscribeContentColor,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                            }
                                            Text(
                                                text = if (isChannelSubscribed) "مشترك ✓" else "اشتراك",
                                                color = subscribeContentColor,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (isChannelSubscribed) {
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Icon(
                                                    imageVector = Icons.Default.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = subscribeContentColor,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // 2. Rounded YouTube Pill Action Strip
                    item {
                        val actionScrollState = rememberScrollState()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(actionScrollState)
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .testTag("player_actions_row"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Combined Like + Dislike Pill
                            val displayLikes = formatActionCountOnly(song.likesCount)
                            val displayDislikes = formatActionCountOnly(song.dislikesCount)
                            Surface(
                                color = customTheme.surfaceVariant,
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clickable { onFavoriteToggle() }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("player_favorite_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = "إعجاب",
                                            tint = if (isFavorite) YouTubeRed else customTheme.textPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        if (displayLikes.isNotEmpty()) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = displayLikes,
                                                color = if (isFavorite) YouTubeRed else customTheme.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(20.dp)
                                            .background(customTheme.border)
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clickable { onDislike() }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .testTag("player_dislike_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.HeartBroken,
                                            contentDescription = if (isDisliked) "إزالة عدم الإعجاب" else "لا يعجبني",
                                            tint = if (isDisliked) YouTubeRed else customTheme.textPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        if (displayDislikes.isNotEmpty()) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = displayDislikes,
                                                color = if (isDisliked) YouTubeRed else customTheme.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }

                            // Customizable Below-Player Action Pills (ordered and placed by PlayerButtonLayoutConfig)
                            val isLocalMediaVideo = song.id.startsWith("local_") ||
                                song.category == com.example.model.SongCategory.LOCAL_MEDIA ||
                                (song.youtubeVideoId.isBlank() && (
                                    com.example.data.cache.AppCacheManager.isLocalMediaUri(song.externalUrl) ||
                                        com.example.data.cache.AppCacheManager.isLocalMediaUri(song.localFilePath) ||
                                        com.example.data.cache.AppCacheManager.isLocalMediaUri(song.resolvedStreamUrl)
                                    ))
                            val belowOverflowUrl = song.externalUrl?.takeIf { it.isNotBlank() }
                                ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else null

                            playerButtonLayout.belowPlayer.forEach { customBtn ->
                                when (customBtn) {
                                    PlayerCustomButton.SHARE -> {
                                        Surface(
                                            onClick = { ShareHelper.shareSong(context, song) },
                                            color = customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_share_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = "مشاركة", tint = customTheme.textPrimary, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                    PlayerCustomButton.DOWNLOAD -> {
                                        if (!isLocalMediaVideo) {
                                            LiquidDownloadActionButton(
                                                activeDownload = activeDownloadState,
                                                isDownloaded = isDownloaded,
                                                customTheme = customTheme,
                                                onIdleClick = {
                                                    if (defaultDownloadType == "FULL_VIDEO" || defaultDownloadType == "AUDIO_ONLY") {
                                                        onDownloadClick()
                                                    } else {
                                                        showDownloadFormatSheet = true
                                                    }
                                                },
                                                onRequestDeleteDownloaded = {
                                                    showRedownloadConfirmDialog = true
                                                },
                                                onLongClickOptions = {
                                                    showDownloadFormatSheet = true
                                                },
                                                onPauseDownload = onPauseDownload,
                                                onResumeDownload = onResumeDownload,
                                                onRequestCancelActiveDownload = { downloadId ->
                                                    pendingCancelDownloadId = downloadId
                                                }
                                            )
                                        }
                                    }
                                    PlayerCustomButton.PLAYLIST -> {
                                        Surface(
                                            onClick = { showPlaylistDialog = true },
                                            color = customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_add_playlist_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "حفظ في قائمة", tint = customTheme.textPrimary, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                    PlayerCustomButton.FEATURED -> {
                                        if (!basimMode) {
                                            Surface(
                                                onClick = onToggleFeatured,
                                                color = if (song.isFeatured) YouTubeGold.copy(alpha = 0.16f) else customTheme.surfaceVariant,
                                                shape = RoundedCornerShape(20.dp),
                                                modifier = Modifier.testTag("player_toggle_featured_button")
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center,
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (song.isFeatured) Icons.Default.Star else Icons.Default.StarBorder,
                                                        contentDescription = if (song.isFeatured) "مميزة" else "تمييز",
                                                        tint = if (song.isFeatured) YouTubeGold else customTheme.textPrimary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    PlayerCustomButton.VOICE_EFFECT -> {
                                        val isVoiceActive = voiceEffect != AudioVoiceEffect.NORMAL ||
                                            kotlin.math.abs(playbackSpeed - 1.0f) >= 0.03f ||
                                            volumeBoostEnabled
                                        Surface(
                                            onClick = { showSpeedVoiceSheet = true },
                                            color = if (isVoiceActive) YouTubeRed.copy(alpha = 0.16f) else customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_below_voice_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.GraphicEq,
                                                    contentDescription = "نوع الصوت",
                                                    tint = if (isVoiceActive) YouTubeRed else customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    PlayerCustomButton.EQUALIZER -> {
                                        val isEqActive = equalizerSummary.isNotBlank() && equalizerSummary != "إيقاف"
                                        Surface(
                                            onClick = onOpenEqualizer,
                                            color = if (isEqActive) YouTubeRed.copy(alpha = 0.16f) else customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_below_equalizer_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Tune,
                                                    contentDescription = "المعادل الصوتي",
                                                    tint = if (isEqActive) YouTubeRed else customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    PlayerCustomButton.QUALITY -> {
                                        Surface(
                                            onClick = { showQualityDialog = true },
                                            color = customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_below_quality_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.HighQuality,
                                                    contentDescription = "الجودة",
                                                    tint = customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = qualityShortBadge,
                                                    color = customTheme.textPrimary,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    PlayerCustomButton.PLAY_NEXT_MODE -> {
                                        val modeIcon = when {
                                            isLooping -> Icons.Default.RepeatOne
                                            isShuffle -> Icons.Default.Shuffle
                                            else -> Icons.Default.Repeat
                                        }
                                        Surface(
                                            onClick = { showPlayNextSheet = true },
                                            color = if (isLooping || isShuffle) YouTubeRed.copy(alpha = 0.16f) else customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_below_play_next_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = modeIcon,
                                                    contentDescription = "التشغيل التالي والتكرار",
                                                    tint = if (isLooping || isShuffle) YouTubeRed else customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    PlayerCustomButton.LOCK_SCREEN -> {
                                        Surface(
                                            onClick = {
                                                isScreenLocked = true
                                                showVideoOverlayControls = true
                                            },
                                            color = customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_below_lock_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = "قفل الشاشة",
                                                    tint = customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    PlayerCustomButton.VIDEO_AUDIO_MODE -> {
                                        Surface(
                                            onClick = onToggleVideoAudio,
                                            color = if (!isVideoMode) YouTubeRed.copy(alpha = 0.16f) else customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_below_video_audio_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Headphones,
                                                    contentDescription = "صوت / فيديو",
                                                    tint = if (!isVideoMode) YouTubeRed else customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    PlayerCustomButton.EXTERNAL_LINK -> {
                                        if (!belowOverflowUrl.isNullOrBlank()) {
                                            Surface(
                                                onClick = { onOpenExternalUrl(belowOverflowUrl) },
                                                color = customTheme.surfaceVariant,
                                                shape = RoundedCornerShape(20.dp),
                                                modifier = Modifier.testTag("player_below_external_link_button")
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center,
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                        contentDescription = "فتح الرابط الأصلي",
                                                        tint = customTheme.textPrimary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    PlayerCustomButton.BLUETOOTH -> {
                                        val isBtConnected = bluetoothConnectedName != null
                                        Surface(
                                            onClick = onOpenBluetooth,
                                            color = if (isBtConnected) Color(0xFF10B981).copy(alpha = 0.16f) else customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_below_bluetooth_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = when {
                                                        !isBluetoothEnabled -> Icons.Default.BluetoothDisabled
                                                        isBtConnected -> Icons.Default.BluetoothConnected
                                                        else -> Icons.Default.Bluetooth
                                                    },
                                                    contentDescription = "البلوتوث",
                                                    tint = if (isBtConnected) Color(0xFF10B981) else customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                if (isBtConnected) {
                                                    Text(
                                                        text = bluetoothConnectedName.take(10),
                                                        color = Color(0xFF10B981),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    PlayerCustomButton.PIP -> {
                                        Surface(
                                            onClick = onEnterPip,
                                            color = customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_below_pip_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PictureInPictureAlt,
                                                    contentDescription = "النافذة العائمة",
                                                    tint = customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    PlayerCustomButton.AB_LOOP -> {
                                        val isAbActive = abLoopStartMs != null
                                        val abLabel = when {
                                            abLoopStartMs != null && abLoopEndMs != null -> "A⇄B"
                                            abLoopStartMs != null -> "A→?"
                                            else -> "A-B"
                                        }
                                        Surface(
                                            onClick = onToggleAbLoop,
                                            color = if (isAbActive) YouTubeGold.copy(alpha = 0.2f) else customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_below_ab_loop_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.RepeatOn,
                                                    contentDescription = "تكرار مقطع A-B",
                                                    tint = if (isAbActive) YouTubeGold else customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = abLabel,
                                                    color = if (isAbActive) YouTubeGold else customTheme.textPrimary,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    PlayerCustomButton.SNAPSHOT -> {
                                        Surface(
                                            onClick = onCaptureSnapshot,
                                            color = customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_below_snapshot_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CameraAlt,
                                                    contentDescription = "التقاط صورة",
                                                    tint = customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    PlayerCustomButton.CAR_MODE -> {
                                        Surface(
                                            onClick = onEnterCarMode,
                                            color = customTheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.testTag("player_below_car_mode_button")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DirectionsCar,
                                                    contentDescription = "وضع القيادة",
                                                    tint = customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Extra Tools `•••` Pill (contains separated Download, Voice Type/Speed, Play Next/Repeat, Save, Share)
                            val hasActiveExtraTool = defaultDownloadType != "ASK" ||
                                voiceEffect != AudioVoiceEffect.NORMAL ||
                                isLooping ||
                                isShuffle ||
                                !isAutoPlayNext ||
                                kotlin.math.abs(playbackSpeed - 1.0f) >= 0.03f
                            Surface(
                                onClick = { showOverflowSheet = true },
                                color = if (hasActiveExtraTool) YouTubeRed.copy(alpha = 0.14f) else customTheme.surfaceVariant,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.testTag("player_more_options_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .padding(horizontal = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreHoriz,
                                        contentDescription = "الأدوات الإضافية",
                                        tint = if (hasActiveExtraTool) YouTubeRed else customTheme.textPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    if (hasActiveExtraTool) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(YouTubeRed)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Rounded Comments Preview / Expandable Card (matches Reference Screenshots 2 & 3)
                    item(key = "player_comments_card_item") {
                        Card(
                            onClick = { isCommentsExpanded = !isCommentsExpanded },
                            colors = CardDefaults.cardColors(containerColor = customTheme.surfaceVariant),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("player_comments_card")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "التعليقات",
                                            color = customTheme.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${songComments.size}",
                                            color = customTheme.textSecondary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isCommentsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = if (isCommentsExpanded) "طي التعليقات" else "عرض التعليقات",
                                        tint = customTheme.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                if (!isCommentsExpanded) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    val previewComment = songComments.firstOrNull()
                                    if (previewComment != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (!previewComment.authorAvatarUrl.isNullOrBlank()) {
                                                val sizedAvatar = com.example.data.cache.AppCacheManager.rememberSizedImageModel(
                                                    rawUrl = previewComment.authorAvatarUrl,
                                                    widthDp = 28,
                                                    heightDp = 28,
                                                    compactCard = true
                                                )
                                                AsyncImage(
                                                    model = sizedAvatar ?: previewComment.authorAvatarUrl,
                                                    contentDescription = previewComment.authorName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .clip(CircleShape)
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .clip(CircleShape)
                                                        .background(customTheme.artistAccent.copy(alpha = 0.2f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = previewComment.authorName.take(1),
                                                        color = customTheme.artistAccent,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = previewComment.text,
                                                color = customTheme.textPrimary,
                                                fontSize = 12.5.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    } else if (isLoadingComments) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            MisterModernLoadingIndicator(
                                                size = 64.dp,
                                                accentColor = customTheme.artistAccent,
                                                testTag = "comments_preview_loading_indicator"
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "أضف تعليقك الأول...",
                                            color = customTheme.textSecondary,
                                            fontSize = 12.sp
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = newCommentText,
                                            onValueChange = { newCommentText = it },
                                            placeholder = {
                                                Text("أضف تعليقك...", color = customTheme.textSecondary, fontSize = 12.sp)
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(20.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = customTheme.artistAccent,
                                                unfocusedBorderColor = customTheme.border,
                                                focusedTextColor = customTheme.textPrimary,
                                                unfocusedTextColor = customTheme.textPrimary,
                                                focusedContainerColor = customTheme.surface,
                                                unfocusedContainerColor = customTheme.surface
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        IconButton(
                                            onClick = {
                                                if (newCommentText.isNotBlank()) {
                                                    onAddComment(song.id, newCommentText)
                                                    newCommentText = ""
                                                }
                                            },
                                            enabled = newCommentText.isNotBlank(),
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Send,
                                                contentDescription = "إرسال التعليق",
                                                tint = if (newCommentText.isNotBlank()) YouTubeRed else customTheme.textSecondary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    if (isLoadingComments && songComments.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            MisterModernLoadingIndicator(
                                                size = 80.dp,
                                                accentColor = customTheme.artistAccent,
                                                testTag = "comments_loading_indicator"
                                            )
                                        }
                                    } else if (songComments.isEmpty()) {
                                        Text(
                                            text = "لا توجد تعليقات بعد. كن أول من يعلّق!",
                                            color = customTheme.textSecondary,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(vertical = 6.dp)
                                        )
                                    } else {
                                        val revealedCommentsCount = rememberProgressiveVisibleCount(
                                            totalCount = songComments.size,
                                            resetKey = song.id
                                        )
                                        val progressiveComments = remember(songComments, revealedCommentsCount) {
                                            songComments.take(revealedCommentsCount)
                                        }
                                        progressiveComments.forEach { comment ->
                                            ProgressiveRevealBox {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 6.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                if (!comment.authorAvatarUrl.isNullOrBlank()) {
                                                    val sizedCommentAvatar = com.example.data.cache.AppCacheManager.rememberSizedImageModel(
                                                        rawUrl = comment.authorAvatarUrl,
                                                        widthDp = 32,
                                                        heightDp = 32,
                                                        compactCard = true
                                                    )
                                                    AsyncImage(
                                                        model = sizedCommentAvatar ?: comment.authorAvatarUrl,
                                                        contentDescription = comment.authorName,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(30.dp)
                                                            .clip(CircleShape)
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(30.dp)
                                                            .clip(CircleShape)
                                                            .background(customTheme.artistAccent.copy(alpha = 0.2f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = comment.authorName.take(1),
                                                            color = customTheme.artistAccent,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    val metaLine = buildString {
                                                        append(comment.authorName)
                                                        append(" • ")
                                                        append(comment.timeAgo)
                                                        if (comment.likesCountText.isNotBlank()) {
                                                            append(" • ❤️ ")
                                                            append(comment.likesCountText)
                                                        }
                                                    }
                                                    Text(
                                                        text = metaLine,
                                                        color = customTheme.textSecondary,
                                                        fontSize = 10.sp
                                                    )
                                                    Text(
                                                        text = comment.text,
                                                        color = customTheme.textPrimary,
                                                        fontSize = 12.5.sp,
                                                        lineHeight = 17.sp
                                                    )
                                                }
                                            }
                                            HorizontalDivider(color = customTheme.border, thickness = 0.5.dp)
                                            }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Suggestions Filter Bar + Up-Next Videos directly below Comments (Grid or List mode)
                    item(key = "player_suggestions_filter_bar") {
                        PlayerSuggestionsFilterBar(
                            selectedFilter = activeSuggestionFilter,
                            onSelectFilter = selectSuggestionFilter,
                            currentChannelName = realChannelDisplay,
                            downloadedCount = downloadedSongs.size,
                            customTheme = customTheme,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }

                    if (progressiveUpNext.isEmpty()) {
                        item(key = "player_suggestions_empty_state") {
                            PlayerSuggestionsEmptyState(
                                selectedFilter = activeSuggestionFilter,
                                isLoading = activeSuggestionFilter == PlayerSuggestionFilter.SAME_CHANNEL && isLoadingSameChannelSongs,
                                channelName = realChannelDisplay,
                                customTheme = customTheme,
                                onResetToAll = { selectSuggestionFilter(PlayerSuggestionFilter.ALL) }
                            )
                        }
                    } else if (isUpNextGridView) {
                        val upNextRows = progressiveUpNext.chunked(upNextGridColumns)
                        itemsIndexed(
                            items = upNextRows,
                            key = { idx, row -> "upnext_grid_row_${activeSuggestionFilter.key}_${row.first().id}_$idx" }
                        ) { _, rowItems ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { nextSong ->
                                    val nextChannelName = RahmaCatalog.displayChannelName(nextSong)
                                    val nextTarget = if (RahmaCatalog.isLocalMediaSong(nextSong)) {
                                        nextSong.channelId.ifBlank { "local_folder_$nextChannelName" }
                                    } else {
                                        nextSong.channelId.ifBlank { nextSong.channelHandle }.ifBlank { nextChannelName }
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        ProgressiveRevealBox {
                                            PlayerUpNextGridCard(
                                                nextSong = nextSong,
                                                customTheme = customTheme,
                                                onSelect = { onSelectUpNextSong(nextSong) },
                                                onAddToPlaylist = { showPlaylistDialog = true },
                                                onDownload = onDownloadClick,
                                                onShare = { ShareHelper.shareSong(context, nextSong) },
                                                onOpenChannel = {
                                                    if (onOpenChannelWithVideo != null) {
                                                        onOpenChannelWithVideo(nextTarget, nextChannelName, nextSong.youtubeVideoId)
                                                    } else {
                                                        onOpenChannel(nextTarget, nextChannelName)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                                repeat(upNextGridColumns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = progressiveUpNext,
                            key = { idx, it -> "upnext_${activeSuggestionFilter.key}_${it.id}_$idx" }
                        ) { _, nextSong ->
                            val nextChannelName = RahmaCatalog.displayChannelName(nextSong)
                            val nextTarget = if (RahmaCatalog.isLocalMediaSong(nextSong)) {
                                nextSong.channelId.ifBlank { "local_folder_$nextChannelName" }
                            } else {
                                nextSong.channelId.ifBlank { nextSong.channelHandle }.ifBlank { nextChannelName }
                            }
                            ProgressiveRevealBox {
                                PlayerUpNextLargeCard(
                                    nextSong = nextSong,
                                    customTheme = customTheme,
                                    onSelect = { onSelectUpNextSong(nextSong) },
                                    onAddToPlaylist = { showPlaylistDialog = true },
                                    onDownload = onDownloadClick,
                                    onShare = { ShareHelper.shareSong(context, nextSong) },
                                    onOpenChannel = {
                                        if (onOpenChannelWithVideo != null) {
                                            onOpenChannelWithVideo(nextTarget, nextChannelName, nextSong.youtubeVideoId)
                                        } else {
                                            onOpenChannel(nextTarget, nextChannelName)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(84.dp))
                    }
                }

                    ExtendedFloatingActionButton(
                        onClick = { showQueueSheet = true },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.PlaylistPlay,
                                contentDescription = "قائمة الانتظار",
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        text = {
                            Text(
                                text = "قائمة الانتظار",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        containerColor = if (customTheme.isDark) Color(0xFF212121) else Color(0xFF0F0F0F),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(24.dp),
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .height(48.dp)
                            .testTag("player_queue_button")
                    )
                }
                }
            }
        }
        }

        // Playlist Selection / Creation Dialog
        if (showPlaylistDialog) {
            AlertDialog(
                onDismissRequest = {
                    showPlaylistDialog = false
                    isCreatingNewPlaylistInDialog = false
                },
                containerColor = YouTubeSurface,
                title = {
                    Text(
                        text = "إضافة «${song.arabicTitle}» إلى قائمة تشغيل",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (isCreatingNewPlaylistInDialog) {
                            OutlinedTextField(
                                value = newPlaylistName,
                                onValueChange = { newPlaylistName = it },
                                label = { Text("اسم القائمة الجديدة", color = YouTubeTextSecondary) },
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
                            Button(
                                onClick = {
                                    if (newPlaylistName.isNotBlank()) {
                                        onCreatePlaylist(newPlaylistName.trim())
                                        newPlaylistName = ""
                                        isCreatingNewPlaylistInDialog = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("إنشاء القائمة", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = { isCreatingNewPlaylistInDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF242424)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = YouTubeGold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("+ إنشاء قائمة جديدة", color = YouTubeGold, fontWeight = FontWeight.Bold)
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            if (playlists.isEmpty()) {
                                Text(
                                    text = "لا توجد قوائم تشغيل مخصصة حالياً. أنشئ قائمتك الأولى لتنظيم أغانيك المفضلة.",
                                    color = YouTubeTextSecondary,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            } else {
                                LazyColumn(modifier = Modifier.height(180.dp)) {
                                    items(playlists) { pl ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    onAddToPlaylist(pl.id, song.id)
                                                    showPlaylistDialog = false
                                                }
                                                .padding(vertical = 8.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(YouTubeGold)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = pl.name,
                                                    color = Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            Text(
                                                text = "+ إضافة",
                                                color = YouTubeRed,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showPlaylistDialog = false
                        isCreatingNewPlaylistInDialog = false
                    }) {
                        Text("إغلاق", color = Color.White)
                    }
                }
            )
        }

        // Quality Selector Dialog available in both Standard & Fullscreen modes
        LaunchedEffect(showQualityDialog, song.id) {
            if (showQualityDialog) {
                onOpenQualityMenu()
            }
        }
        if (showQualityDialog) {
            AlertDialog(
                onDismissRequest = { showQualityDialog = false },
                containerColor = YouTubeSurface,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "اختر جودة التشغيل",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (isDiscoveringQualities) {
                            CircularProgressIndicator(
                                color = YouTubeGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier
                                    .size(14.dp)
                                    .testTag("quality_discovery_spinner")
                            )
                        }
                    }
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isDiscoveringQualities) {
                            Text(
                                text = "جارٍ فحص وإضافة الجودات المتوفرة...",
                                color = YouTubeGold,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .padding(bottom = 2.dp)
                                    .testTag("quality_discovery_status")
                            )
                        }
                        if (normalizedAvailableHeights.isNotEmpty()) {
                            if (normalizedAvailableHeights.size > 1) {
                                val autoLabel = if (isAutoQualityMode && effectiveCurrentHeightPx != null) {
                                    "تلقائي حسب الشبكة (${effectiveCurrentHeightPx}p)"
                                } else {
                                    PreferredQuality.AUTO.titleArabic
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isAutoQualityMode) YouTubeRed.copy(alpha = 0.2f) else YouTubeSurfaceVariant)
                                        .border(
                                            width = if (isAutoQualityMode) 1.dp else 0.dp,
                                            color = if (isAutoQualityMode) YouTubeRed else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            if (onSelectQualityHeight != null) {
                                                onSelectQualityHeight(null)
                                            } else {
                                                onChangeQuality(PreferredQuality.AUTO)
                                            }
                                            showQualityDialog = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("quality_option_auto"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = autoLabel,
                                        color = if (isAutoQualityMode) Color.White else YouTubeTextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (isAutoQualityMode) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (isAutoQualityMode) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = YouTubeRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else if (!isDiscoveringQualities) {
                                Text(
                                    text = "الدقة الوحيدة المتوفرة لهذا الفيديو",
                                    color = YouTubeGold,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }

                            normalizedAvailableHeights.forEach { heightPx ->
                                val isCurrent = when {
                                    normalizedAvailableHeights.size == 1 -> true
                                    isAutoQualityMode -> false
                                    else -> effectiveCurrentHeightPx == heightPx
                                }
                                val optionLabel = com.example.data.remote.MediaStreamResolver.formatQualityHeightLabel(heightPx)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isCurrent) YouTubeRed.copy(alpha = 0.2f) else YouTubeSurfaceVariant)
                                        .border(
                                            width = if (isCurrent) 1.dp else 0.dp,
                                            color = if (isCurrent) YouTubeRed else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            if (onSelectQualityHeight != null) {
                                                onSelectQualityHeight(heightPx)
                                            } else {
                                                onChangeQuality(
                                                    com.example.ui.viewmodel.MainViewModel.preferredQualityForHeight(heightPx)
                                                )
                                            }
                                            showQualityDialog = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("quality_option_${heightPx}p"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = optionLabel,
                                        color = if (isCurrent) Color.White else YouTubeTextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (isCurrent) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = YouTubeRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            PreferredQuality.entries.forEach { q ->
                                val isCurrent = activeQuality == q
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isCurrent) YouTubeRed.copy(alpha = 0.2f) else YouTubeSurfaceVariant)
                                        .border(
                                            width = if (isCurrent) 1.dp else 0.dp,
                                            color = if (isCurrent) YouTubeRed else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            onChangeQuality(q)
                                            showQualityDialog = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = q.titleArabic,
                                        color = if (isCurrent) Color.White else YouTubeTextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (isCurrent) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = YouTubeRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showQualityDialog = false }) {
                        Text("إغلاق", color = YouTubeGold)
                    }
                }
            )
        }

        // Delete download confirmation dialog when tapping the checkmark Download button on an already-downloaded item
        if (showRedownloadConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showRedownloadConfirmDialog = false },
                containerColor = customTheme.surface,
                title = {
                    Text(
                        text = "حذف التنزيل",
                        color = customTheme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "هل تريد حذف هذا الفيديو من التنزيلات؟",
                        color = customTheme.textSecondary,
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showRedownloadConfirmDialog = false
                            onDeleteDownloadedSong()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                        modifier = Modifier.testTag("delete_download_confirm_yes")
                    ) {
                        Text("حذف التنزيل", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showRedownloadConfirmDialog = false },
                        modifier = Modifier.testTag("delete_download_confirm_cancel")
                    ) {
                        Text("إلغاء", color = customTheme.textSecondary, fontWeight = FontWeight.Bold)
                    }
                },
                modifier = Modifier.testTag("delete_download_confirm_dialog")
            )
        }

        // Cancel active download confirmation dialog triggered by long-pressing the download button while downloading/paused
        val cancelTargetId = pendingCancelDownloadId
        if (cancelTargetId != null) {
            AlertDialog(
                onDismissRequest = { pendingCancelDownloadId = null },
                containerColor = customTheme.surface,
                title = {
                    Text(
                        text = "إلغاء التنزيل",
                        color = customTheme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "هل تريد إلغاء التنزيل الجاري وحذف الجزء الذي تم تحميله؟",
                        color = customTheme.textSecondary,
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            pendingCancelDownloadId = null
                            onCancelDownload(cancelTargetId)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                        modifier = Modifier.testTag("cancel_download_confirm_yes")
                    ) {
                        Text("إلغاء التنزيل", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { pendingCancelDownloadId = null },
                        modifier = Modifier.testTag("cancel_download_confirm_no")
                    ) {
                        Text("متابعة التنزيل", color = customTheme.textSecondary, fontWeight = FontWeight.Bold)
                    }
                },
                modifier = Modifier.testTag("cancel_download_confirm_dialog")
            )
        }

        // Dedicated Download Format & Quality Options Sheet
        if (showDownloadFormatSheet) {
            PlayerDownloadFormatSheet(
                customTheme = customTheme,
                defaultDownloadType = defaultDownloadType,
                downloadQuality = downloadQuality,
                audioDownloadQuality = audioDownloadQuality,
                availableQualityHeights = normalizedAvailableHeights,
                onDismiss = { showDownloadFormatSheet = false },
                onDownloadNow = onDownloadClick,
                onConfirmDownloadWithOptions = onConfirmDownloadWithOptions,
                onChangeDefaultDownloadType = onChangeDefaultDownloadType,
                onChangeVideoQuality = onChangeDownloadQuality,
                onChangeAudioQuality = onChangeAudioDownloadQuality
            )
        }

        // Dedicated Play Next / Shuffle / Repeat One / Off Sheet (opened from `•••` Extra Tools)
        if (showPlayNextSheet) {
            PlayerPlayNextSheet(
                customTheme = customTheme,
                isLooping = isLooping,
                isShuffle = isShuffle,
                isAutoPlayNext = isAutoPlayNext,
                onDismiss = { showPlayNextSheet = false },
                onToggleLoop = onToggleLoop,
                onToggleShuffle = onToggleShuffle,
                onSelectPlayNextMode = onSelectPlayNextMode,
                onDisableRepeatAndAutoNext = onDisableRepeatAndAutoNext
            )
        }

        // Dedicated Voice Type, Playback Speed, Volume Boost & Frequency Sheet
        if (showSpeedVoiceSheet) {
            PlayerSpeedVoiceSheet(
                customTheme = customTheme,
                playbackSpeed = playbackSpeed,
                voiceEffect = voiceEffect,
                onDismiss = { showSpeedVoiceSheet = false },
                onSetPlaybackSpeed = onSetPlaybackSpeed,
                onSelectVoiceEffect = onSelectVoiceEffect,
                voiceToneSlider = voiceToneSlider,
                echoStrengthPercent = echoStrengthPercent,
                echoSpacePercent = echoSpacePercent,
                onUpdateVoiceToneSlider = onUpdateVoiceToneSlider,
                onResetVoiceToneSlider = onResetVoiceToneSlider,
                onUpdateEchoSettings = onUpdateEchoSettings,
                onResetEchoSettings = onResetEchoSettings,
                volumeBoostEnabled = volumeBoostEnabled,
                volumeBoostPercent = volumeBoostPercent,
                audioFrequencyPercent = audioFrequencyPercent,
                volumeBoostScope = volumeBoostScope,
                onUpdateVolumeBoost = onUpdateVolumeBoost,
                onResetVolumeBoost = onResetVolumeBoost
            )
        }

        // Video Settings Bottom Sheet (⚙ gear icon)
        if (showSettingsSheet) {
            PlayerSettingsBottomSheet(
                customTheme = customTheme,
                activeQuality = activeQuality,
                qualityDisplayLabel = qualityShortBadge,
                playbackSpeed = playbackSpeed,
                isVideoMode = isVideoMode,
                voiceEffect = voiceEffect,
                equalizerSummary = equalizerSummary,
                onDismiss = { showSettingsSheet = false },
                onOpenQuality = { showQualityDialog = true },
                onOpenSpeedVoice = { showSpeedVoiceSheet = true },
                onOpenEqualizer = onOpenEqualizer,
                onOpenCustomizeButtons = { showCustomizeButtonsDialog = true },
                onLockScreen = {
                    isScreenLocked = true
                    showVideoOverlayControls = true
                },
                onToggleVideoAudio = onToggleVideoAudio,
                onEditAndDesignVideo = if (!song.mediaType.equals("AUDIO", ignoreCase = true)) onEditAndDesignVideo else null,
                onConvertVideoToMp3 = onConvertVideoToMp3
            )
        }

        // Overflow / Extra Tools Bottom Sheet (`•••` button under Subscribe)
        if (showOverflowSheet) {
            val overflowUrl = song.externalUrl?.takeIf { it.isNotBlank() }
                ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else null
            val isLocalVideoSheet = song.id.startsWith("local_") ||
                song.category == com.example.model.SongCategory.LOCAL_MEDIA ||
                (song.youtubeVideoId.isBlank() && (
                    com.example.data.cache.AppCacheManager.isLocalMediaUri(song.externalUrl) ||
                        com.example.data.cache.AppCacheManager.isLocalMediaUri(song.localFilePath) ||
                        com.example.data.cache.AppCacheManager.isLocalMediaUri(song.resolvedStreamUrl)
                    ))
            PlayerOverflowBottomSheet(
                customTheme = customTheme,
                defaultDownloadType = defaultDownloadType,
                playbackSpeed = playbackSpeed,
                voiceEffect = voiceEffect,
                isLooping = isLooping,
                isShuffle = isShuffle,
                isAutoPlayNext = isAutoPlayNext,
                externalUrl = overflowUrl,
                onDismiss = { showOverflowSheet = false },
                onOpenDownloadFormat = { showDownloadFormatSheet = true },
                onOpenPlayNextMode = { showPlayNextSheet = true },
                onOpenSpeedVoice = { showSpeedVoiceSheet = true },
                onSaveToPlaylist = { showPlaylistDialog = true },
                onShare = { ShareHelper.shareSong(context, song) },
                onOpenExternal = onOpenExternalUrl,
                isDownloaded = isDownloaded,
                isFeatured = song.isFeatured,
                isVideoMode = isVideoMode,
                isLocalMediaVideo = isLocalVideoSheet,
                basimMode = basimMode,
                qualityDisplayLabel = qualityShortBadge,
                onOpenQuality = { showQualityDialog = true },
                onLockScreen = {
                    isScreenLocked = true
                    showVideoOverlayControls = true
                },
                onToggleVideoAudio = onToggleVideoAudio,
                onToggleFeatured = onToggleFeatured,
                buttonLayout = playerButtonLayout,
                onOpenCustomizeButtons = { showCustomizeButtonsDialog = true },
                rememberPlaybackPosition = rememberPlaybackPosition,
                onToggleRememberPlaybackPosition = onToggleRememberPlaybackPosition,
                isUpNextGridView = isUpNextGridView,
                onToggleUpNextGridView = onToggleUpNextGridView,
                showUsageHint = showOverflowHint,
                onDismissUsageHint = onDismissOverflowHint,
                gestureControlsEnabled = gestureControlsEnabled,
                onToggleGestureControls = onToggleGestureControls,
                equalizerSummary = equalizerSummary,
                onOpenEqualizer = onOpenEqualizer,
                isBluetoothEnabled = isBluetoothEnabled,
                bluetoothConnectedName = bluetoothConnectedName,
                onOpenBluetooth = onOpenBluetooth,
                onEnterPip = onEnterPip,
                abLoopSummary = when {
                    abLoopStartMs != null && abLoopEndMs != null -> "مفعّل (A⇄B)"
                    abLoopStartMs != null -> "بانتظار B"
                    else -> null
                },
                onToggleAbLoop = onToggleAbLoop,
                onCaptureSnapshot = onCaptureSnapshot,
                onEnterCarMode = onEnterCarMode,
                onEditAndDesignVideo = if (!song.mediaType.equals("AUDIO", ignoreCase = true)) onEditAndDesignVideo else null,
                onConvertVideoToMp3 = onConvertVideoToMp3
            )
        }

        // Modern Interactive Button Layout Customizer Dialog
        if (showCustomizeButtonsDialog) {
            PlayerButtonLayoutCustomizerDialog(
                initialLayout = playerButtonLayout,
                customTheme = customTheme,
                onSave = { updatedLayout ->
                    onUpdatePlayerButtonLayout(updatedLayout)
                    showCustomizeButtonsDialog = false
                },
                onDismiss = { showCustomizeButtonsDialog = false }
            )
        }

        // Up-Next / Playlist Queue Bottom Sheet with blue current border & drag reorder
        if (showQueueSheet) {
            val queueSongs = remember(
                activeQueueSongs,
                selectedSuggestionFilter,
                upNextSongs,
                allCatalogSongs,
                sameChannelFetchedSongs,
                downloadedSongs,
                favoriteIds,
                likedIds,
                dislikedIds,
                subscribedChannelKeys,
                recentPlayedChannelKeys,
                recentPlayedSongIds,
                song,
                basimMode
            ) {
                val synced = activeQueueSongs?.takeIf { it.isNotEmpty() }
                if (synced != null) {
                    if (synced.any { it.id == song.id }) synced else listOf(song) + synced
                } else {
                    val activeFilter = selectedSuggestionFilter ?: PlayerSuggestionFilter.ALL
                    val filtered = filterPlayerSuggestions(
                        filter = activeFilter,
                        currentSong = song,
                        baseUpNextSongs = upNextSongs,
                        allCatalogSongs = allCatalogSongs,
                        sameChannelExtraSongs = sameChannelFetchedSongs,
                        downloadedSongs = downloadedSongs,
                        favoriteIds = favoriteIds,
                        likedIds = likedIds,
                        dislikedIds = dislikedIds,
                        subscribedChannelKeys = subscribedChannelKeys,
                        recentPlayedChannelKeys = recentPlayedChannelKeys,
                        recentPlayedSongIds = recentPlayedSongIds,
                        basimMode = basimMode
                    )
                    listOf(song) + filtered
                }
            }
            PlayerQueueBottomSheet(
                currentSong = song,
                upNextSongs = queueSongs,
                isLooping = isLooping,
                isShuffle = isShuffle,
                customTheme = customTheme,
                onDismiss = { showQueueSheet = false },
                onToggleLoop = onToggleLoop,
                onToggleShuffle = onToggleShuffle,
                onReorderQueue = onReorderQueue,
                onSelectSong = onSelectUpNextSong,
                showUsageHint = showQueueHint,
                onDismissUsageHint = onDismissQueueHint
            )
        }

        // Description / More Info Bottom Sheet (`...المزيد`)
        if (showDescriptionSheet) {
            val descLink = song.externalUrl?.takeIf { it.isNotBlank() }
                ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else null
            PlayerDescriptionBottomSheet(
                song = song,
                resolvedSourceLink = descLink,
                customTheme = customTheme,
                onDismiss = { showDescriptionSheet = false },
                onOpenExternalUrl = onOpenExternalUrl
            )
        }
    }
}

private enum class PlayerDragAxisMode {
    UNDETERMINED,
    MINIMIZE_DOWN,
    FULLSCREEN_ENTER_DOWN,
    FULLSCREEN_EXIT_UP,
    GESTURE_VOLUME,
    GESTURE_BRIGHTNESS
}

internal fun computeInteractiveFullscreenProgress(
    currentProgress: Float,
    deltaY: Float,
    rangePx: Float
): Float {
    val safeRange = rangePx.coerceAtLeast(180f)
    return (currentProgress + (deltaY / safeRange)).coerceIn(0f, 1f)
}

internal enum class GestureHudType {
    VOLUME,
    BRIGHTNESS
}

internal data class GestureHudState(
    val type: GestureHudType,
    val percent: Int
)

@Composable
private fun PlayerGestureHudPill(
    hud: GestureHudState?,
    modifier: Modifier = Modifier
) {
    val current = hud ?: return
    Box(modifier = modifier) {
        val isVolume = current.type == GestureHudType.VOLUME
        val icon = when {
            isVolume && current.percent <= 0 -> Icons.AutoMirrored.Filled.VolumeOff
            isVolume -> Icons.AutoMirrored.Filled.VolumeUp
            current.percent < 30 -> Icons.Default.BrightnessLow
            current.percent < 70 -> Icons.Default.BrightnessMedium
            else -> Icons.Default.BrightnessHigh
        }
        val label = if (isVolume) "الصوت ${current.percent}%" else "السطوع ${current.percent}%"
        val tag = if (isVolume) "player_gesture_hud_volume" else "player_gesture_hud_brightness"
        val accent = if (isVolume) YouTubeRed else YouTubeGold

        Surface(
            color = Color(0xD9101010),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
            modifier = Modifier
                .widthIn(min = 164.dp, max = 220.dp)
                .semantics(mergeDescendants = true) {}
                .testTag(tag)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = label,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { (current.percent / 100f).coerceIn(0f, 1f) },
                    color = accent,
                    trackColor = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}

@Composable
private fun PlayerInVideoCaptionOverlay(
    song: Song,
    currentPositionSeconds: Int,
    durationSeconds: Int,
    isFullscreen: Boolean,
    subtitleCues: List<SubtitleCue> = emptyList(),
    exoPlayer: Player? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val captioningManager = remember(context) {
        runCatching {
            context.getSystemService(Context.CAPTIONING_SERVICE) as? CaptioningManager
        }.getOrNull()
    }
    var systemFontScale by remember {
        mutableFloatStateOf(runCatching { captioningManager?.fontScale ?: 1f }.getOrDefault(1f))
    }
    var systemFgColor by remember {
        mutableIntStateOf(
            runCatching {
                val style = captioningManager?.userStyle
                if (style != null && style.hasForegroundColor()) style.foregroundColor else android.graphics.Color.WHITE
            }.getOrDefault(android.graphics.Color.WHITE)
        )
    }
    var systemBgColor by remember {
        mutableIntStateOf(
            runCatching {
                val style = captioningManager?.userStyle
                if (style != null && style.hasBackgroundColor()) style.backgroundColor else android.graphics.Color.argb(190, 0, 0, 0)
            }.getOrDefault(android.graphics.Color.argb(190, 0, 0, 0))
        )
    }

    DisposableEffect(captioningManager) {
        val listener = object : CaptioningManager.CaptioningChangeListener() {
            override fun onFontScaleChanged(fontScale: Float) {
                systemFontScale = fontScale
            }

            override fun onUserStyleChanged(userStyle: CaptioningManager.CaptionStyle) {
                systemFgColor = if (userStyle.hasForegroundColor()) userStyle.foregroundColor else android.graphics.Color.WHITE
                systemBgColor = if (userStyle.hasBackgroundColor()) userStyle.backgroundColor else android.graphics.Color.argb(190, 0, 0, 0)
            }
        }
        runCatching { captioningManager?.addCaptioningChangeListener(listener) }
        onDispose {
            runCatching { captioningManager?.removeCaptioningChangeListener(listener) }
        }
    }

    var highPrecisionPositionMs by remember(song.id, currentPositionSeconds) {
        mutableLongStateOf(currentPositionSeconds.coerceAtLeast(0) * 1000L)
    }
    LaunchedEffect(exoPlayer, subtitleCues.isNotEmpty(), song.id) {
        if (exoPlayer != null && subtitleCues.isNotEmpty()) {
            while (true) {
                val playerPos = runCatching { exoPlayer.currentPosition }.getOrDefault(-1L)
                if (playerPos >= 0L) {
                    highPrecisionPositionMs = playerPos
                }
                delay(220L)
            }
        }
    }

    val lyricLines = remember(song.id, song.lyrics) {
        song.lyrics.lines().filter { it.isNotBlank() }
    }
    val activeCaptionText = if (subtitleCues.isNotEmpty()) {
        val posMs = if (exoPlayer != null) highPrecisionPositionMs else currentPositionSeconds.coerceAtLeast(0) * 1000L
        YouTubeCaptionsRepository.findActiveCueText(subtitleCues, posMs).orEmpty()
    } else if (lyricLines.isNotEmpty()) {
        val activeIndex = if (durationSeconds > 0) {
            val lineDuration = (durationSeconds.toFloat() / lyricLines.size).coerceAtLeast(4f)
            (currentPositionSeconds / lineDuration.toInt()).coerceIn(0, lyricLines.size - 1)
        } else {
            0
        }
        lyricLines[activeIndex]
    } else {
        song.arabicTitle.ifBlank { song.title }
    }

    if (activeCaptionText.isNotBlank()) {
        val scaledFontSize = ((if (isFullscreen) 15f else 12.5f) * systemFontScale.coerceIn(0.6f, 2.2f)).sp
        val resolvedBgColor = Color(systemBgColor).let { c ->
            if (c.alpha <= 0.05f) Color(0xB8000000) else c
        }
        val resolvedFgColor = Color(systemFgColor).let { c ->
            if (c.alpha <= 0.05f) Color.White else c
        }
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(6.dp))
                .background(resolvedBgColor)
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag("player_in_video_captions")
        ) {
            Text(
                text = activeCaptionText,
                color = resolvedFgColor,
                fontSize = scaledFontSize,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun readCurrentBrightnessFraction(context: Context): Float {
    val windowBrightness = context.findActivity()?.window?.attributes?.screenBrightness
    if (windowBrightness != null && windowBrightness >= 0f) {
        return windowBrightness.coerceIn(0.02f, 1f)
    }
    val systemBrightness = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
    }.getOrDefault(128)
    return (systemBrightness / 255f).coerceIn(0.02f, 1f)
}

private fun applyScreenBrightness(context: Context, fraction: Float) {
    val clamped = fraction.coerceIn(0.02f, 1f)
    val window = context.findActivity()?.window ?: return
    val params = window.attributes
    params.screenBrightness = clamped
    window.attributes = params
}

@Composable
private fun Modifier.playerInteractiveGestures(
    context: Context,
    enabled: Boolean,
    isFullscreen: Boolean,
    isVideoMode: Boolean,
    gestureControlsEnabled: Boolean,
    thresholdPx: Float = 84f,
    onFullscreenDragDelta: (deltaY: Float, viewHeightPx: Float) -> Unit,
    onFullscreenDragEnd: (shouldToggle: Boolean) -> Unit,
    onMinimizeDragDelta: (Float) -> Unit,
    onMinimizeDragEnd: (Boolean) -> Unit,
    onGestureHudUpdate: (GestureHudState) -> Unit,
    onGestureHudRelease: () -> Unit
): Modifier {
    val latestEnabled by rememberUpdatedState(enabled)
    val latestIsFullscreen by rememberUpdatedState(isFullscreen)
    val latestIsVideoMode by rememberUpdatedState(isVideoMode)
    val latestGestureEnabled by rememberUpdatedState(gestureControlsEnabled)
    val latestOnFullscreenDelta by rememberUpdatedState(onFullscreenDragDelta)
    val latestOnFullscreenEnd by rememberUpdatedState(onFullscreenDragEnd)
    val latestOnMinimizeDelta by rememberUpdatedState(onMinimizeDragDelta)
    val latestOnMinimizeEnd by rememberUpdatedState(onMinimizeDragEnd)
    val latestOnHudUpdate by rememberUpdatedState(onGestureHudUpdate)
    val latestOnHudRelease by rememberUpdatedState(onGestureHudRelease)

    return this.pointerInput(context) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!latestEnabled) return@awaitEachGesture
            val fullscreenNow = latestIsFullscreen
            if (fullscreenNow && down.position.y >= size.height * 0.84f) {
                return@awaitEachGesture
            }

            var mode = PlayerDragAxisMode.UNDETERMINED
            var totalDy = 0f
            var totalDx = 0f
            var lastDeltaY = 0f
            var reportedEnd = false

            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val maxVolume = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
            var gestureFraction = 0.5f
            var lastAppliedVolumeStep = -1

            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val delta = change.position - change.previousPosition
                    totalDy += delta.y
                    totalDx += delta.x

                    var justLockedMode = false
                    if (mode == PlayerDragAxisMode.UNDETERMINED) {
                        if (abs(totalDx) > touchSlop + abs(totalDy)) {
                            break
                        }
                        if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx) * 1.15f) {
                            val inSideGestureBand = latestGestureEnabled &&
                                fullscreenNow &&
                                down.position.y >= size.height * 0.16f &&
                                (down.position.x < size.width * 0.22f || down.position.x > size.width * 0.78f)
                            mode = when {
                                inSideGestureBand -> {
                                    if (down.position.x < size.width * 0.22f) {
                                        gestureFraction = readCurrentBrightnessFraction(context)
                                        PlayerDragAxisMode.GESTURE_BRIGHTNESS
                                    } else {
                                        val curVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVolume / 2)
                                        gestureFraction = (curVol.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                                        lastAppliedVolumeStep = curVol
                                        PlayerDragAxisMode.GESTURE_VOLUME
                                    }
                                }
                                fullscreenNow && totalDy < 0f -> PlayerDragAxisMode.FULLSCREEN_EXIT_UP
                                !fullscreenNow && totalDy > 0f -> PlayerDragAxisMode.MINIMIZE_DOWN
                                else -> PlayerDragAxisMode.UNDETERMINED
                            }
                            if (mode == PlayerDragAxisMode.UNDETERMINED) {
                                break
                            }
                            justLockedMode = true
                        }
                    }

                    if (mode != PlayerDragAxisMode.UNDETERMINED) {
                        val effectiveDeltaY = if (justLockedMode) totalDy else delta.y
                        if (effectiveDeltaY != 0f) {
                            lastDeltaY = delta.y
                            when (mode) {
                                PlayerDragAxisMode.MINIMIZE_DOWN -> {
                                    latestOnMinimizeDelta(effectiveDeltaY)
                                }
                                PlayerDragAxisMode.FULLSCREEN_ENTER_DOWN,
                                PlayerDragAxisMode.FULLSCREEN_EXIT_UP -> {
                                    latestOnFullscreenDelta(effectiveDeltaY, size.height.toFloat())
                                }
                                PlayerDragAxisMode.GESTURE_BRIGHTNESS -> {
                                    val sensitivityPx = (size.height * 0.72f).coerceAtLeast(180f)
                                    gestureFraction = (gestureFraction - (delta.y / sensitivityPx)).coerceIn(0.02f, 1f)
                                    applyScreenBrightness(context, gestureFraction)
                                    latestOnHudUpdate(
                                        GestureHudState(
                                            type = GestureHudType.BRIGHTNESS,
                                            percent = (gestureFraction * 100f).roundToInt().coerceIn(2, 100)
                                        )
                                    )
                                }
                                PlayerDragAxisMode.GESTURE_VOLUME -> {
                                    val sensitivityPx = (size.height * 0.72f).coerceAtLeast(180f)
                                    gestureFraction = (gestureFraction - (delta.y / sensitivityPx)).coerceIn(0f, 1f)
                                    val targetStep = (gestureFraction * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                    if (targetStep != lastAppliedVolumeStep) {
                                        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                                        lastAppliedVolumeStep = targetStep
                                    }
                                    latestOnHudUpdate(
                                        GestureHudState(
                                            type = GestureHudType.VOLUME,
                                            percent = (gestureFraction * 100f).roundToInt().coerceIn(0, 100)
                                        )
                                    )
                                }
                                PlayerDragAxisMode.UNDETERMINED -> Unit
                            }
                        }
                        change.consume()
                    }
                }

                reportedEnd = true
                when (mode) {
                    PlayerDragAxisMode.MINIMIZE_DOWN -> {
                        latestOnMinimizeEnd(
                            shouldMinimizeOnDragRelease(
                                totalDy = totalDy,
                                lastDeltaY = lastDeltaY,
                                thresholdPx = thresholdPx
                            )
                        )
                    }
                    PlayerDragAxisMode.FULLSCREEN_ENTER_DOWN -> {
                        latestOnFullscreenEnd(totalDy >= thresholdPx || (totalDy >= thresholdPx * 0.60f && lastDeltaY > 10f))
                    }
                    PlayerDragAxisMode.FULLSCREEN_EXIT_UP -> {
                        val absDy = -totalDy
                        latestOnFullscreenEnd(absDy >= thresholdPx || (absDy >= thresholdPx * 0.60f && lastDeltaY < -10f))
                    }
                    PlayerDragAxisMode.GESTURE_VOLUME,
                    PlayerDragAxisMode.GESTURE_BRIGHTNESS -> {
                        latestOnHudRelease()
                    }
                    PlayerDragAxisMode.UNDETERMINED -> Unit
                }
            } finally {
                if (!reportedEnd) {
                    when (mode) {
                        PlayerDragAxisMode.MINIMIZE_DOWN -> latestOnMinimizeEnd(false)
                        PlayerDragAxisMode.FULLSCREEN_ENTER_DOWN,
                        PlayerDragAxisMode.FULLSCREEN_EXIT_UP -> latestOnFullscreenEnd(false)
                        PlayerDragAxisMode.GESTURE_VOLUME,
                        PlayerDragAxisMode.GESTURE_BRIGHTNESS -> latestOnHudRelease()
                        PlayerDragAxisMode.UNDETERMINED -> Unit
                    }
                }
            }
        }
    }
}

internal fun shouldMinimizeOnDragRelease(
    totalDy: Float,
    lastDeltaY: Float,
    thresholdPx: Float
): Boolean {
    if (lastDeltaY < -3f) return false
    return totalDy >= thresholdPx || (totalDy >= thresholdPx * 0.65f && lastDeltaY > 10f)
}

private fun Modifier.dragDownToMinimize(
    enabled: Boolean,
    thresholdPx: Float = 88f,
    onDragDelta: (Float) -> Unit,
    onDragEnd: (Boolean) -> Unit
): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var totalDy = 0f
        var totalDx = 0f
        var isDraggingDown = false
        var lastDeltaY = 0f
        var reportedEnd = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val delta = change.position - change.previousPosition
                totalDy += delta.y
                totalDx += delta.x
                var justStartedDrag = false
                if (!isDraggingDown) {
                    if (totalDy < -touchSlop || abs(totalDx) > touchSlop + abs(totalDy)) {
                        break
                    }
                    if (totalDy > touchSlop && totalDy > abs(totalDx) * 1.15f) {
                        isDraggingDown = true
                        justStartedDrag = true
                    }
                }
                if (isDraggingDown) {
                    val effectiveDeltaY = if (justStartedDrag) totalDy else delta.y
                    if (effectiveDeltaY != 0f) {
                        lastDeltaY = delta.y
                        onDragDelta(effectiveDeltaY)
                    }
                    change.consume()
                }
            }
            if (isDraggingDown) {
                reportedEnd = true
                onDragEnd(
                    shouldMinimizeOnDragRelease(
                        totalDy = totalDy,
                        lastDeltaY = lastDeltaY,
                        thresholdPx = thresholdPx
                    )
                )
            }
        } finally {
            if (isDraggingDown && !reportedEnd) {
                onDragEnd(false)
            }
        }
    }
}

private fun Modifier.swipeDownToFullscreen(
    enabled: Boolean,
    canSwipeNow: () -> Boolean,
    canStartAtOffset: (androidx.compose.ui.geometry.Offset, androidx.compose.ui.unit.IntSize) -> Boolean = { _, _ -> true },
    thresholdPx: Float = 88f,
    onDragDelta: (Float) -> Unit,
    onDragEnd: (Boolean) -> Unit
): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!canSwipeNow() || !canStartAtOffset(down.position, size)) return@awaitEachGesture
        var totalDy = 0f
        var totalDx = 0f
        var isDraggingDown = false
        var lastDeltaY = 0f
        var reportedEnd = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val delta = change.position - change.previousPosition
                totalDy += delta.y
                totalDx += delta.x
                var justStarted = false
                if (!isDraggingDown) {
                    if (totalDy < -touchSlop || abs(totalDx) > touchSlop + abs(totalDy)) {
                        break
                    }
                    if (totalDy > touchSlop && totalDy > abs(totalDx) * 1.15f && canSwipeNow()) {
                        isDraggingDown = true
                        justStarted = true
                    }
                }
                if (isDraggingDown) {
                    val effectiveDelta = if (justStarted) totalDy else delta.y
                    if (effectiveDelta != 0f) {
                        lastDeltaY = delta.y
                        onDragDelta(effectiveDelta)
                    }
                    change.consume()
                }
            }
            if (isDraggingDown) {
                reportedEnd = true
                onDragEnd(totalDy >= thresholdPx || (totalDy >= thresholdPx * 0.60f && lastDeltaY > 10f))
            }
        } finally {
            if (isDraggingDown && !reportedEnd) {
                onDragEnd(false)
            }
        }
    }
}

@Composable
private fun PlayerFullscreenProgressSection(
    song: Song,
    heatmapIntensities: List<Float>,
    fallbackPositionSeconds: Int,
    fallbackDurationSeconds: Int,
    fallbackBufferedFraction: Float,
    fallbackCachingAhead: Boolean,
    playbackProgressFlow: StateFlow<PlaybackProgressUiState>?,
    onInteraction: () -> Unit,
    onSeekPreview: ((Int) -> Unit)?,
    onSeekTo: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val live = playbackProgressFlow?.collectAsState()?.value
    val posSec = live?.currentPositionSeconds ?: fallbackPositionSeconds
    val durSec = (live?.durationSeconds ?: fallbackDurationSeconds).coerceAtLeast(song.durationSeconds)
    val buffered = live?.bufferedFraction ?: fallbackBufferedFraction
    val cachingAhead = live?.isCachingPlaybackAhead ?: fallbackCachingAhead

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .background(Color(0x99000000))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        val safeFsDuration = durSec.coerceAtLeast(1)
        val fsProgressFraction = (posSec.toFloat() / safeFsDuration.toFloat()).coerceIn(0f, 1f)
        ReplayHeatmapCurveGraph(
            intensities = heatmapIntensities,
            progressFraction = fsProgressFraction,
            canSeek = true,
            accentColor = YouTubeRed,
            peakMarkerColor = YouTubeGold,
            onSeekStart = { onInteraction() },
            onSeekCommit = { fraction ->
                onInteraction()
                onSeekTo((fraction * safeFsDuration).toInt().coerceIn(0, safeFsDuration))
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .testTag("player_fullscreen_heatmap_graph")
        )
        YouTubeFlushSeekBar(
            currentPositionSeconds = posSec,
            durationSeconds = durSec,
            bufferedFraction = buffered,
            isCachingAhead = cachingAhead,
            onInteraction = onInteraction,
            onSeekPreview = onSeekPreview,
            onSeekTo = onSeekTo,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("player_fullscreen_seek_slider")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val totalText = if (durSec > 0) {
                String.format("%d:%02d", durSec / 60, durSec % 60)
            } else song.durationFormatted
            val fsPublishTime = remember(song.publishDate, song.releaseYear) {
                RahmaCatalog.formatRelativePublishTime(
                    rawDate = song.publishDate,
                    fallbackYear = song.releaseYear
                )
            }
            Text(
                text = String.format("%d:%02d", posSec / 60, posSec % 60),
                color = Color.White,
                fontSize = 11.sp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = totalText,
                    color = Color.White,
                    fontSize = 11.sp
                )
                if (fsPublishTime.isNotBlank()) {
                    Text(
                        text = "• $fsPublishTime",
                        color = Color(0xFFCCCCCC),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.testTag("player_fullscreen_publish_time_badge")
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerPortraitTimestampPill(
    song: Song,
    fallbackPositionSeconds: Int,
    fallbackDurationSeconds: Int,
    playbackProgressFlow: StateFlow<PlaybackProgressUiState>?
) {
    val live = playbackProgressFlow?.collectAsState()?.value
    val posSec = live?.currentPositionSeconds ?: fallbackPositionSeconds
    val durSec = (live?.durationSeconds ?: fallbackDurationSeconds).coerceAtLeast(song.durationSeconds)
    val currentFormatted = String.format("%d:%02d", posSec / 60, posSec % 60)
    val totalText = if (durSec > 0) {
        String.format("%d:%02d", durSec / 60, durSec % 60)
    } else {
        song.durationFormatted.ifBlank { "0:00" }
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x88000000))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = "$currentFormatted / $totalText",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("player_duration_badge")
        )
    }
}

@Composable
private fun PlayerPortraitHeatmapHost(
    song: Song,
    heatmapIntensities: List<Float>,
    fallbackPositionSeconds: Int,
    fallbackDurationSeconds: Int,
    playbackProgressFlow: StateFlow<PlaybackProgressUiState>?,
    onInteraction: () -> Unit,
    onSeekTo: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val live = playbackProgressFlow?.collectAsState()?.value
    val posSec = live?.currentPositionSeconds ?: fallbackPositionSeconds
    val durSec = (live?.durationSeconds ?: fallbackDurationSeconds).coerceAtLeast(song.durationSeconds)
    val safeInlineDuration = durSec.coerceAtLeast(1)
    val inlineProgressFraction = (posSec.toFloat() / safeInlineDuration.toFloat()).coerceIn(0f, 1f)
    ReplayHeatmapCurveGraph(
        intensities = heatmapIntensities,
        progressFraction = inlineProgressFraction,
        canSeek = true,
        accentColor = YouTubeRed,
        peakMarkerColor = YouTubeGold,
        onSeekStart = { onInteraction() },
        onSeekCommit = { fraction ->
            onInteraction()
            onSeekTo((fraction * safeInlineDuration).toInt().coerceIn(0, safeInlineDuration))
        },
        modifier = modifier.testTag("player_heatmap_graph")
    )
}

@Composable
private fun PlayerPortraitSeekBarHost(
    song: Song,
    fallbackPositionSeconds: Int,
    fallbackDurationSeconds: Int,
    fallbackBufferedFraction: Float,
    fallbackCachingAhead: Boolean,
    playbackProgressFlow: StateFlow<PlaybackProgressUiState>?,
    onInteraction: () -> Unit,
    onSeekPreview: ((Int) -> Unit)?,
    onSeekTo: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val live = playbackProgressFlow?.collectAsState()?.value
    val posSec = live?.currentPositionSeconds ?: fallbackPositionSeconds
    val durSec = (live?.durationSeconds ?: fallbackDurationSeconds).coerceAtLeast(song.durationSeconds)
    val buffered = live?.bufferedFraction ?: fallbackBufferedFraction
    val cachingAhead = live?.isCachingPlaybackAhead ?: fallbackCachingAhead
    YouTubeFlushSeekBar(
        currentPositionSeconds = posSec,
        durationSeconds = durSec,
        bufferedFraction = buffered,
        isCachingAhead = cachingAhead,
        onInteraction = onInteraction,
        onSeekPreview = onSeekPreview,
        onSeekTo = onSeekTo,
        modifier = modifier.testTag("player_seek_slider")
    )
}


