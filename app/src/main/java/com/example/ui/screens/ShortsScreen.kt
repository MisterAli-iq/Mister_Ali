package com.example.ui.screens

import android.content.Intent
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import com.example.data.cache.SessionVideoCacheManager
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil.compose.AsyncImage
import com.example.R
import com.example.data.RahmaCatalog
import com.example.data.cache.AppCacheManager
import com.example.data.remote.MediaStreamResolver
import com.example.media.PairedAudioRegistry
import com.example.media.PlaybackBandwidthMonitor
import com.example.media.PlaybackHeaderRegistry
import com.example.model.PreferredQuality
import com.example.model.RahmaReel
import com.example.model.ReelComment
import com.example.model.ReelFilter
import com.example.model.VideoAspectMode
import com.example.model.formatActionCountOnly
import com.example.ui.components.MisterModernLoadingIndicator
import com.example.ui.components.NativeMediaPlayerView
import com.example.ui.components.PublisherAvatar
import com.example.ui.components.SearchHistoryDropdown
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed
import com.example.ui.theme.YouTubeSurface
import com.example.ui.theme.YouTubeSurfaceVariant
import com.example.ui.theme.YouTubeTextPrimary
import com.example.ui.theme.YouTubeTextSecondary
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ScreenTab
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(UnstableApi::class, ExperimentalFoundationApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortsScreen(
    reels: List<RahmaReel>,
    preferredQuality: PreferredQuality = PreferredQuality.HIGH,
    preferredQualityHeightPx: Int? = if (preferredQuality == PreferredQuality.AUTO) null else preferredQuality.maxHeightPx,
    onQualitySelectionChanged: (PreferredQuality, Int?) -> Unit = { _, _ -> },
    videoAspectMode: VideoAspectMode = VideoAspectMode.CROP,
    basimMode: Boolean = false,
    artistMode: com.example.model.ArtistMode = if (basimMode) com.example.model.ArtistMode.BASIM_KARBALAI else com.example.model.ArtistMode.NEUTRAL,
    favoriteReelIds: Set<String> = emptySet(),
    targetReelId: String? = null,
    targetReelStartPositionMs: Long = 0L,
    onTargetReelConsumed: () -> Unit = {},
    searchHistory: List<String> = emptyList(),
    onSearchSubmitted: (String) -> Unit = {},
    onDeleteSearchHistoryItem: (String) -> Unit = {},
    onClearSearchHistory: () -> Unit = {},
    hideCategoriesBar: Boolean = false,
    hiddenCategories: Set<ReelFilter> = emptySet(),
    showSearchButton: Boolean = true,
    showAutoScrollButton: Boolean = true,
    showHideControlsButton: Boolean = true,
    onFavoriteReelToggle: (RahmaReel) -> Unit = {},
    onDislikeReel: (RahmaReel) -> Unit = {},
    onReelViewed: (RahmaReel) -> Unit = {},
    onOpenExternalUrl: (String) -> Unit = {},
    onPlayInInternalPlayer: (RahmaReel, Long) -> Unit = { _, _ -> },
    onDownloadReel: (RahmaReel) -> Unit = {},
    shortsDownloadQuality: PreferredQuality = PreferredQuality.HIGH,
    shortsDownloadQualityHeightPx: Int = 0,
    shortsDownloadQualityRemembered: Boolean = false,
    onDownloadReelWithQuality: (RahmaReel, PreferredQuality, Int?) -> Unit = { reel, _, _ -> onDownloadReel(reel) },
    onUpdateShortsDownloadQuality: (PreferredQuality, Int, Boolean) -> Unit = { _, _, _ -> },
    initialAutoScrollEnabled: Boolean = false,
    onAutoScrollChange: (Boolean) -> Unit = {},
    initialRepeatSameVideoEnabled: Boolean = !initialAutoScrollEnabled,
    onRepeatSameVideoChange: (Boolean) -> Unit = {},
    initialMostReplayedEnabled: Boolean = false,
    onMostReplayedModeChange: (Boolean) -> Unit = {},
    onOpenChannel: (String, String, String) -> Unit = { _, _, _ -> },
    observeComments: (String) -> Flow<List<ReelComment>>,
    onAddComment: (String, String) -> Unit = { _, _ -> },
    dislikedReelIds: Set<String> = emptySet(),
    loadingCommentsIds: Set<String> = emptySet(),
    isLoadingMoreReels: Boolean = false,
    isScopedLocalSession: Boolean = false,
    onLoadMoreReels: () -> Unit = {},
    refreshSignal: Pair<ScreenTab, Long>? = null,
    rememberPlaybackPosition: Boolean = true,
    onGetSavedReelPositionMs: (RahmaReel) -> Long = { 0L },
    onSaveReelPlaybackPosition: (RahmaReel, Long, Long) -> Unit = { _, _, _ -> },
    isPausedByPrayerTime: Boolean = false,
    onActiveShortTitleChanged: (String?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()

    var isSearchOpen by remember { mutableStateOf(false) }
    var isSearchFocused by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var controlsHidden by remember { mutableStateOf(false) }
    var controlsInteractionTick by remember { mutableIntStateOf(0) }
    var autoScrollEnabled by remember(initialAutoScrollEnabled) { mutableStateOf(initialAutoScrollEnabled) }
    var repeatSameVideoEnabled by remember(initialRepeatSameVideoEnabled, initialAutoScrollEnabled) {
        mutableStateOf(if (initialAutoScrollEnabled) false else initialRepeatSameVideoEnabled)
    }
    var mostReplayedEnabled by remember(initialMostReplayedEnabled) { mutableStateOf(initialMostReplayedEnabled) }
    var isUserPaused by remember { mutableStateOf(false) }
    var onReelEndedCallback by remember { mutableStateOf<(() -> Unit)?>(null) }

    val currentAutoScrollEnabled by rememberUpdatedState(autoScrollEnabled)
    val currentRepeatSameVideoEnabled by rememberUpdatedState(repeatSameVideoEnabled)
    val currentOnReelEnded by rememberUpdatedState(onReelEndedCallback)
    val currentRememberPlaybackPosition by rememberUpdatedState(rememberPlaybackPosition)
    val currentOnSaveReelPlaybackPosition by rememberUpdatedState(onSaveReelPlaybackPosition)

    var pendingTargetSeekMs by remember { mutableLongStateOf(0L) }
    var pendingResumeSeekForReelId by remember { mutableStateOf<String?>(null) }
    var pendingResumeSeekTargetMs by remember { mutableLongStateOf(0L) }
    var activeSettledReelRef by remember { mutableStateOf<RahmaReel?>(null) }

    LaunchedEffect(targetReelId, targetReelStartPositionMs) {
        if (targetReelId != null) {
            searchQuery = ""
            isSearchOpen = false
            controlsHidden = false
            isUserPaused = false
            if (targetReelStartPositionMs > 0L) {
                pendingTargetSeekMs = targetReelStartPositionMs
            }
        }
    }

    LaunchedEffect(showSearchButton) {
        if (!showSearchButton) {
            isSearchOpen = false
            searchQuery = ""
        }
    }

    val isBasimActive = basimMode || artistMode == com.example.model.ArtistMode.BASIM_KARBALAI
    val filteredReels = remember(
        reels,
        searchQuery,
        isBasimActive,
        targetReelId
    ) {
        if (isBasimActive && RahmaCatalog.isSongSearchQuery(searchQuery)) {
            emptyList()
        } else {
            val basimScoped = if (isBasimActive) {
                reels.filter { reel ->
                    RahmaCatalog.isAllowedInBasimMode(reel) ||
                        (targetReelId != null && reel.id == targetReelId)
                }
            } else {
                reels
            }
            RahmaCatalog.searchReels(basimScoped, searchQuery)
        }
    }

    val reelExoPlayer = remember(context) {
        AppCacheManager.initialize(context)
        val mediaSourceFactory = AppCacheManager.buildMediaSourceFactory(context)
        ExoPlayer.Builder(context, AppCacheManager.buildRenderersFactory(context))
            .setMediaSourceFactory(mediaSourceFactory)
            .setBandwidthMeter(PlaybackBandwidthMonitor.getOrCreateBandwidthMeter(context))
            .setLoadControl(AppCacheManager.buildShortsLoadControl())
            .setVideoChangeFrameRateStrategy(androidx.media3.common.C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS)
            .build().apply {
                repeatMode = Player.REPEAT_MODE_ONE
            }
    }

    var preloadExoPlayer by remember(context) { mutableStateOf<ExoPlayer?>(null) }

    fun getOrCreatePreloadPlayer(): ExoPlayer? {
        preloadExoPlayer?.let { return it }
        val allowPreloadDecoder = !com.example.data.cache.DevicePerformanceProfile.isLiteModeActive &&
            com.example.data.cache.DevicePerformanceProfile.effectiveTier(context) !=
            com.example.data.cache.DevicePerformanceProfile.PerformanceTier.LOW_END
        if (!allowPreloadDecoder) return null
        return runCatching {
            val mediaSourceFactory = AppCacheManager.buildMediaSourceFactory(context)
            ExoPlayer.Builder(context, AppCacheManager.buildRenderersFactory(context))
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(AppCacheManager.buildShortsPreloadLoadControl())
                .build().apply {
                    volume = 0f
                    playWhenReady = false
                }
        }.getOrNull()?.also { created ->
            preloadExoPlayer = created
        }
    }

    LaunchedEffect(repeatSameVideoEnabled, autoScrollEnabled) {
        reelExoPlayer.repeatMode = if (repeatSameVideoEnabled && !autoScrollEnabled) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
    }

    var isResolvingReel by remember { mutableStateOf(false) }
    var isBufferingReel by remember { mutableStateOf(false) }
    var reelError by remember { mutableStateOf<String?>(null) }
    var reelFallbackEmbedUrl by remember { mutableStateOf<String?>(null) }
    var reelSnifferTargetUrl by remember { mutableStateOf<String?>(null) }
    var useReelWebFallback by remember { mutableStateOf(false) }
    var reelQuality by remember { mutableStateOf(preferredQuality) }
    var reelSelectedHeightPx by remember {
        mutableStateOf<Int?>(
            if (preferredQuality == PreferredQuality.AUTO) null
            else (preferredQualityHeightPx?.takeIf { it >= 144 } ?: preferredQuality.maxHeightPx)
        )
    }
    var reelActualHeightPx by remember { mutableStateOf<Int?>(null) }
    var reelAvailableQualityHeights by remember { mutableStateOf<List<Int>>(emptyList()) }
    var isDiscoveringReelQualities by remember { mutableStateOf(false) }
    var autoLowestStartForReelId by remember { mutableStateOf<String?>(null) }
    var showReelQualityDialog by remember { mutableStateOf(false) }
    var reelAttempt by remember { mutableIntStateOf(0) }
    var reelSniffAttemptedId by remember { mutableStateOf<String?>(null) }
    var currentSettledReelId by remember { mutableStateOf("") }
    var currentReelSourceUrl by remember { mutableStateOf("") }
    var currentReelVideoId by remember { mutableStateOf("") }
    var retryCounter by remember { mutableIntStateOf(0) }
    var reelPositionMs by remember { mutableLongStateOf(0L) }
    var reelDurationMs by remember { mutableLongStateOf(0L) }
    var reelBufferedFraction by remember { mutableFloatStateOf(0f) }
    var isReelCachingAhead by remember { mutableStateOf(false) }
    var isSeekingReel by remember { mutableStateOf(false) }
    var seekPreviewFraction by remember { mutableFloatStateOf(0f) }
    var mostReplayedPositionMs by remember { mutableStateOf<Long?>(null) }
    var reelHeatmapIntensities by remember { mutableStateOf(MediaStreamResolver.defaultHeatmapCurve()) }
    var heatmapFetchCompletedForReelId by remember { mutableStateOf<String?>(null) }
    var mostReplayedAppliedForReelId by remember { mutableStateOf<String?>(null) }
    var viewedReportedForReelId by remember { mutableStateOf<String?>(null) }
    var isExoReadyForSettledReel by remember { mutableStateOf(false) }
    var isExoPlaying by remember { mutableStateOf(reelExoPlayer.isPlaying) }

    fun applyReelQualityTrackParameters(
        quality: PreferredQuality,
        targetHeightPx: Int?,
        startFromLowestIfAuto: Boolean = false
    ) {
        val desiredH = targetHeightPx?.takeIf { it > 0 }
            ?: if (quality == PreferredQuality.AUTO) null else quality.maxHeightPx
        val builder = TrackSelectionParameters.Builder(context)
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        val videoGroups = reelExoPlayer.currentTracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
        val supportedHeights = mutableListOf<Int>()
        val fallbackAllHeights = mutableListOf<Int>()
        videoGroups.forEach { group ->
            val mg = group.mediaTrackGroup
            for (i in 0 until mg.length) {
                val fmt = mg.getFormat(i)
                val h = MediaStreamResolver.normalizeResolutionHeight(fmt.width, fmt.height)
                if (h >= 144) {
                    fallbackAllHeights.add(h)
                    if (group.isTrackSupported(i) || group.isTrackSelected(i)) {
                        supportedHeights.add(h)
                    }
                }
            }
        }
        val allHeights = supportedHeights.ifEmpty { fallbackAllHeights }
        val effectiveDesiredH = when {
            desiredH != null -> desiredH
            startFromLowestIfAuto -> {
                MediaStreamResolver.selectLowestAvailableHeight(allHeights)
                    ?: MediaStreamResolver.selectLowestAvailableHeight(reelAvailableQualityHeights)
                    ?: 144
            }
            else -> null
        }
        if (effectiveDesiredH == null) {
            builder.clearVideoSizeConstraints()
        } else {
            val chosenH = if (allHeights.isNotEmpty()) {
                if (desiredH == null && startFromLowestIfAuto) {
                    MediaStreamResolver.selectLowestAvailableHeight(allHeights)
                } else {
                    MediaStreamResolver.selectNearestAvailableHeight(allHeights, effectiveDesiredH)
                }
            } else null

            var appliedOverride = false
            if (chosenH != null) {
                for (group in videoGroups) {
                    val mg = group.mediaTrackGroup
                    val exactIndices = (0 until mg.length).filter { idx ->
                        val fmt = mg.getFormat(idx)
                        MediaStreamResolver.normalizeResolutionHeight(fmt.width, fmt.height) == chosenH
                    }
                    val supportedIndices = exactIndices.filter { group.isTrackSupported(it) || group.isTrackSelected(it) }
                        .ifEmpty { exactIndices }
                    val nonAv1Preferred = supportedIndices.filter { idx ->
                        val codecs = mg.getFormat(idx).codecs?.lowercase().orEmpty()
                        val mime = mg.getFormat(idx).sampleMimeType?.lowercase().orEmpty()
                        !codecs.contains("av01") && !mime.contains("av01")
                    }.ifEmpty { supportedIndices }
                    if (nonAv1Preferred.isNotEmpty()) {
                        builder.addOverride(TrackSelectionOverride(mg, nonAv1Preferred))
                        appliedOverride = true
                    }
                }
            }
            if (appliedOverride) {
                builder.clearVideoSizeConstraints()
            } else {
                val sizeCapH = chosenH ?: effectiveDesiredH
                val maxLong = (sizeCapH * 3).coerceAtLeast(sizeCapH)
                builder.setMaxVideoSize(maxLong, maxLong)
            }
        }
        reelExoPlayer.trackSelectionParameters = builder.build()
    }

    val hostView = LocalView.current
    val keepScreenActive = isExoPlaying || (!isUserPaused && !useReelWebFallback && filteredReels.isNotEmpty() && reelError == null)
    DisposableEffect(hostView, keepScreenActive) {
        hostView.keepScreenOn = keepScreenActive
        onDispose {
            hostView.keepScreenOn = false
        }
    }

    LaunchedEffect(preferredQuality, preferredQualityHeightPx) {
        val defaultH = if (preferredQuality == PreferredQuality.AUTO) null
        else (preferredQualityHeightPx?.takeIf { it >= 144 } ?: preferredQuality.maxHeightPx)
        if (reelQuality != preferredQuality || reelSelectedHeightPx != defaultH) {
            reelSelectedHeightPx = defaultH
            reelQuality = preferredQuality
            applyReelQualityTrackParameters(preferredQuality, defaultH)
            retryCounter++
        }
    }

    var silentReelRetryJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun triggerSilentReelRecovery(failedUri: String = "") {
        if (AppCacheManager.isLocalMediaUri(currentReelSourceUrl)) {
            reelError = "تعذر تشغيل الفيديو المحلي حالياً، اضغط إعادة المحاولة"
            return
        }
        val savedPosMs = reelExoPlayer.currentPosition.takeIf { it > 0L && it != C.TIME_UNSET }
            ?: reelPositionMs.takeIf { it > 0L }
            ?: 0L
        if (savedPosMs > 0L) {
            pendingTargetSeekMs = savedPosMs
        }
        if (failedUri.isNotBlank()) {
            PairedAudioRegistry.register(failedUri, null)
            MediaStreamResolver.reportPlaybackFailure(
                failedStreamUrl = failedUri,
                sourceUrl = currentReelSourceUrl,
                videoIdHint = currentReelVideoId
            )
        }
        val curH = reelSelectedHeightPx ?: reelActualHeightPx ?: reelQuality.maxHeightPx
        val isAutoMode = reelQuality == PreferredQuality.AUTO && reelSelectedHeightPx == null
        val step = PlaybackBandwidthMonitor.computeNextSilentRecoveryStep(
            currentAttempt = reelAttempt,
            currentQuality = reelQuality,
            currentHeightPx = curH,
            availableQualityHeights = reelAvailableQualityHeights,
            isAutoNetworkMode = isAutoMode
        )
        if (step.clearVideoCooldownsFirst && currentReelVideoId.isNotBlank()) {
            MediaStreamResolver.clearVideoClientCooldowns(currentReelVideoId)
        }
        reelAttempt = step.nextAttempt
        if (isAutoMode) {
            reelSelectedHeightPx = null
            reelQuality = PreferredQuality.AUTO
        }
        reelError = null
        useReelWebFallback = false
        isResolvingReel = true
        val targetReelIdSnapshot = currentSettledReelId
        silentReelRetryJob?.cancel()
        silentReelRetryJob = coroutineScope.launch {
            if (step.retryDelayMs > 0L) {
                delay(step.retryDelayMs)
            }
            if (currentSettledReelId == targetReelIdSnapshot) {
                retryCounter++
            }
        }
    }

    // 10-second buffering watchdog for Reels so ExoPlayer silently recovers from saved position
    LaunchedEffect(isBufferingReel, retryCounter) {
        if (isBufferingReel && !useReelWebFallback && reelError == null && reelSnifferTargetUrl == null) {
            delay(MediaStreamResolver.MAX_RESOLUTION_TIMEOUT_MS)
            if (isBufferingReel && reelExoPlayer.playbackState == Player.STATE_BUFFERING) {
                val stalledReelUri = reelExoPlayer.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
                triggerSilentReelRecovery(failedUri = stalledReelUri)
            }
        }
    }

    DisposableEffect(reelExoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isExoPlaying = isPlaying
                if (isPlaying) {
                    AppCacheManager.endActivePlaybackBoost("shorts_active")
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val (trackHeights, selectedH) = MainViewModel.extractExoPlayerVideoTrackInfo(tracks)
                if (trackHeights.isEmpty() && selectedH == null) return
                val isLocal = AppCacheManager.isLocalMediaUri(currentReelSourceUrl)
                if (isLocal) {
                    val single = selectedH ?: trackHeights.firstOrNull()
                    if (single != null) {
                        reelAvailableQualityHeights = listOf(single)
                        reelActualHeightPx = single
                        reelSelectedHeightPx = single
                    }
                } else {
                    reelAvailableQualityHeights = (reelAvailableQualityHeights + trackHeights)
                        .filter { it >= 144 }
                        .distinct()
                        .sortedDescending()
                    if (selectedH != null) {
                        reelActualHeightPx = selectedH
                    }
                    val pinned = reelSelectedHeightPx
                    if (pinned != null && trackHeights.size > 1) {
                        val expectedH = MediaStreamResolver.selectNearestAvailableHeight(trackHeights, pinned)
                        if (expectedH != null && selectedH != expectedH) {
                            applyReelQualityTrackParameters(reelQuality, pinned)
                        }
                    } else if (reelQuality == PreferredQuality.AUTO &&
                        pinned == null &&
                        autoLowestStartForReelId == currentSettledReelId &&
                        trackHeights.size > 1
                    ) {
                        val lowestH = MediaStreamResolver.selectLowestAvailableHeight(trackHeights)
                        if (lowestH != null && selectedH != lowestH) {
                            applyReelQualityTrackParameters(PreferredQuality.AUTO, null, startFromLowestIfAuto = true)
                        }
                    }
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                val h = MediaStreamResolver.normalizeResolutionHeight(videoSize.width, videoSize.height)
                if (h < 144) return
                val isLocal = AppCacheManager.isLocalMediaUri(currentReelSourceUrl)
                if (isLocal) {
                    reelAvailableQualityHeights = listOf(h)
                    reelActualHeightPx = h
                    reelSelectedHeightPx = h
                } else {
                    if (reelActualHeightPx == null) reelActualHeightPx = h
                    if (reelAvailableQualityHeights.isEmpty()) {
                        reelAvailableQualityHeights = listOf(h)
                    }
                }
            }

            override fun onRenderedFirstFrame() {
                val activeReelKey = currentReelVideoId.ifBlank { currentReelSourceUrl }
                SessionVideoCacheManager.notifyPlaybackFirstFrameReady(activeReelKey)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBufferingReel = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    reelError = null
                    isExoReadyForSettledReel = true
                    val expectedResumeMs = if (pendingResumeSeekForReelId == currentSettledReelId) {
                        pendingResumeSeekTargetMs
                    } else 0L
                    if (expectedResumeMs > 0L) {
                        pendingResumeSeekForReelId = null
                        pendingResumeSeekTargetMs = 0L
                        val rawDur = reelExoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                        val safeTarget = if (rawDur > 2_000L) {
                            expectedResumeMs.coerceAtMost(rawDur - 1_500L).coerceAtLeast(0L)
                        } else {
                            expectedResumeMs
                        }
                        val actualPos = reelExoPlayer.currentPosition.coerceAtLeast(0L)
                        if (safeTarget > 0L && kotlin.math.abs(actualPos - safeTarget) > 1_500L) {
                            runCatching { reelExoPlayer.seekTo(safeTarget) }
                            reelPositionMs = safeTarget
                        }
                    }
                    AppCacheManager.endActivePlaybackBoost("shorts_active")
                    val activeReelKey = currentReelVideoId.ifBlank { currentReelSourceUrl }
                    SessionVideoCacheManager.notifyPlaybackFirstFrameReady(activeReelKey)
                } else if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                    AppCacheManager.endActivePlaybackBoost("shorts_active")
                    if (playbackState == Player.STATE_ENDED) {
                        pendingResumeSeekForReelId = null
                        pendingResumeSeekTargetMs = 0L
                        activeSettledReelRef?.let { endedReel ->
                            val endedDur = reelExoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET }
                                ?: (endedReel.durationSeconds.coerceAtLeast(1).toLong() * 1000L)
                            currentOnSaveReelPlaybackPosition(endedReel, endedDur, endedDur)
                        }
                        if (currentAutoScrollEnabled) {
                            currentOnReelEnded?.invoke()
                        } else if (!currentRepeatSameVideoEnabled) {
                            isUserPaused = true
                            controlsHidden = false
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                AppCacheManager.endActivePlaybackBoost("shorts_active")
                isBufferingReel = false
                val failedReelUri = reelExoPlayer.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
                triggerSilentReelRecovery(failedUri = failedReelUri)
            }
        }
        reelExoPlayer.addListener(listener)
        onDispose {
            reelExoPlayer.removeListener(listener)
            reelExoPlayer.release()
        }
    }

    var wasPlayingShortBeforePrayer by remember { mutableStateOf(false) }
    LaunchedEffect(isPausedByPrayerTime) {
        if (isPausedByPrayerTime) {
            wasPlayingShortBeforePrayer = !isUserPaused && (reelExoPlayer.isPlaying || reelExoPlayer.playWhenReady)
            if (wasPlayingShortBeforePrayer) {
                for (step in 1..6) {
                    runCatching { reelExoPlayer.volume = (1f - step / 6f).coerceIn(0f, 1f) }
                    delay(120L)
                }
            }
            runCatching {
                reelExoPlayer.playWhenReady = false
                reelExoPlayer.pause()
            }
            isUserPaused = true
        } else if (wasPlayingShortBeforePrayer) {
            wasPlayingShortBeforePrayer = false
            isUserPaused = false
            runCatching {
                reelExoPlayer.volume = 0.15f
                reelExoPlayer.playWhenReady = true
                reelExoPlayer.play()
            }
            for (step in 1..8) {
                runCatching { reelExoPlayer.volume = (0.15f + 0.85f * (step / 8f)).coerceIn(0.15f, 1f) }
                delay(120L)
            }
            runCatching { reelExoPlayer.volume = 1f }
        }
    }

    DisposableEffect(preloadExoPlayer) {
        val activePreload = preloadExoPlayer
        onDispose {
            activePreload?.let { p ->
                runCatching {
                    p.stop()
                    p.clearMediaItems()
                    p.release()
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            AppCacheManager.endActivePlaybackBoost("shorts_active")
            AppCacheManager.cancelScopeWork("shorts")
            runCatching {
                reelExoPlayer.stop()
                reelExoPlayer.clearMediaItems()
            }
        }
    }

    LaunchedEffect(filteredReels.isEmpty()) {
        if (filteredReels.isEmpty()) {
            reelExoPlayer.stop()
            reelExoPlayer.clearMediaItems()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("shorts_screen")
    ) {
        if (filteredReels.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = SkyBlueLight,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    val hasActiveFilters = searchQuery.isNotBlank()
                    val isBlockedBasimSongQuery = isBasimActive && searchQuery.isNotBlank() && RahmaCatalog.isSongSearchQuery(searchQuery)
                    Text(
                        text = when {
                            isBlockedBasimSongQuery -> "في وضع باسم الكربلائي لا تُعرض الأغاني أبداً"
                            searchQuery.isNotBlank() -> "لا توجد مقاطع مطابقة للبحث «$searchQuery»"
                            artistMode != com.example.model.ArtistMode.NEUTRAL -> "لا توجد مقاطع شورتس لـ ${artistMode.titleArabic} حالياً"
                            else -> "لا توجد مقاطع شورتس حالياً"
                        },
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when {
                            isBlockedBasimSongQuery -> "ابحث عن لطميات، قصائد، مجالس، أدعية، أناشيد، أو رواديد فقط."
                            !hasActiveFilters -> {
                                if (artistMode != com.example.model.ArtistMode.NEUTRAL) {
                                    "يتم عرض مقاطع شورتس الخاصة بـ ${artistMode.titleArabic} فقط، بينما تظهر مقاطع الرائج في الواجهة الرئيسية."
                                } else {
                                    "سيتم عرض جميع مقاطع شورتس الرائجة هنا فور إعادة التحديث."
                                }
                            }
                            else -> "يمكنك العودة لعرض جميع المقاطع القصيرة."
                        },
                        color = YouTubeTextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )
                    if (hasActiveFilters) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = { searchQuery = "" },
                            colors = ButtonDefaults.buttonColors(containerColor = SkyBlue),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.testTag("reset_reel_filter_button")
                        ) {
                            Text("عرض الكل", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            key(searchQuery) {
                val targetIndex = remember(targetReelId, filteredReels, searchQuery) {
                    if (targetReelId != null && searchQuery.isBlank()) {
                        filteredReels.indexOfFirst { it.id == targetReelId }
                    } else -1
                }
                val initialIndex = remember(targetIndex) {
                    if (targetIndex >= 0) targetIndex else 0
                }
                val hasEndlessPage = searchQuery.isBlank() && filteredReels.isNotEmpty() && !isScopedLocalSession
                val pagerState = rememberPagerState(
                    initialPage = initialIndex,
                    pageCount = { if (hasEndlessPage) filteredReels.size + 1 else filteredReels.size }
                )
                val isAwaitingTargetJump = targetReelId != null &&
                    searchQuery.isBlank() &&
                    targetIndex >= 0 &&
                    (pagerState.currentPage != targetIndex || pagerState.settledPage != targetIndex)
                var activeCommentReel by remember { mutableStateOf<RahmaReel?>(null) }
                var activeOptionsReel by remember { mutableStateOf<RahmaReel?>(null) }
                var downloadQualityPickerReel by remember { mutableStateOf<RahmaReel?>(null) }
                var currentShortsDlQuality by remember(shortsDownloadQuality) { mutableStateOf(shortsDownloadQuality) }
                var currentShortsDlHeightPx by remember(shortsDownloadQualityHeightPx) { mutableIntStateOf(shortsDownloadQualityHeightPx) }
                var currentShortsDlRemembered by remember(shortsDownloadQualityRemembered) { mutableStateOf(shortsDownloadQualityRemembered) }
                var newCommentText by remember { mutableStateOf("") }
                val bottomSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

                LaunchedEffect(refreshSignal) {
                    val sig = refreshSignal ?: return@LaunchedEffect
                    if (sig.first == ScreenTab.SHORTS && filteredReels.isNotEmpty()) {
                        controlsHidden = false
                        isUserPaused = false
                        pagerState.animateScrollToPage(0)
                    }
                }

                LaunchedEffect(pagerState.settledPage, filteredReels.size, hasEndlessPage) {
                    if (hasEndlessPage && pagerState.settledPage >= (filteredReels.size - 3).coerceAtLeast(0)) {
                        onLoadMoreReels()
                    }
                }

                LaunchedEffect(targetReelId, targetIndex, searchQuery) {
                    val targetId = targetReelId
                    if (targetId != null && searchQuery.isBlank() && targetIndex >= 0) {
                        if (pagerState.currentPage != targetIndex) {
                            reelExoPlayer.stop()
                            reelExoPlayer.clearMediaItems()
                            pagerState.scrollToPage(targetIndex)
                        }
                    }
                }

                LaunchedEffect(targetReelId, targetIndex, pagerState.settledPage, searchQuery) {
                    val targetId = targetReelId
                    if (targetId != null && searchQuery.isBlank() && targetIndex >= 0 && pagerState.settledPage == targetIndex) {
                        onTargetReelConsumed()
                    }
                }

                val settledReel = if (isAwaitingTargetJump) null else filteredReels.getOrNull(pagerState.settledPage)
                LaunchedEffect(settledReel?.id, settledReel?.title) {
                    onActiveShortTitleChanged(settledReel?.title)
                }
                DisposableEffect(pagerState, filteredReels.size, autoScrollEnabled, isScopedLocalSession, isPausedByPrayerTime) {
                    onReelEndedCallback = {
                        if (!isPausedByPrayerTime && autoScrollEnabled && filteredReels.size > 1) {
                            if (isScopedLocalSession) {
                                val nextPage = pagerState.currentPage + 1
                                if (nextPage < filteredReels.size) {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(nextPage)
                                    }
                                }
                            } else {
                                val nextPage = (pagerState.currentPage + 1) % filteredReels.size
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(nextPage)
                                }
                            }
                        }
                    }
                    onDispose {
                        onReelEndedCallback = null
                    }
                }
                LaunchedEffect(settledReel?.id, isAwaitingTargetJump) {
                    if (isAwaitingTargetJump) return@LaunchedEffect
                    isUserPaused = false
                    controlsHidden = false
                    controlsInteractionTick++
                    reelPositionMs = 0L
                    reelDurationMs = 0L
                    isSeekingReel = false
                    seekPreviewFraction = 0f
                    isExoReadyForSettledReel = false
                    mostReplayedAppliedForReelId = null
                    val configuredHeight = if (reelQuality == PreferredQuality.AUTO) null
                        else (reelSelectedHeightPx ?: preferredQualityHeightPx?.takeIf { it >= 144 } ?: reelQuality.maxHeightPx)
                    reelSelectedHeightPx = configuredHeight
                    autoLowestStartForReelId = if (reelQuality == PreferredQuality.AUTO && configuredHeight == null) settledReel?.id else null
                    reelActualHeightPx = null
                    val preSeededReelHeights = if (settledReel != null && !AppCacheManager.isLocalMediaUri(settledReel.sourceUrl)) {
                        MediaStreamResolver.getCachedAvailableQualityHeights(
                            sourceUrl = settledReel.sourceUrl,
                            videoIdHint = settledReel.youtubeVideoId
                        )
                    } else {
                        emptyList()
                    }
                    reelAvailableQualityHeights = preSeededReelHeights
                    isDiscoveringReelQualities = settledReel != null &&
                        !AppCacheManager.isLocalMediaUri(settledReel.sourceUrl) &&
                        preSeededReelHeights.size < 6
                    if (settledReel != null) {
                        // Reserve 100% internet bandwidth for the active Short until it starts playing
                        AppCacheManager.beginActivePlaybackBoost("shorts_active", maxDurationMs = 5_000L)
                        preloadExoPlayer?.stop()
                        preloadExoPlayer?.clearMediaItems()
                    } else {
                        AppCacheManager.endActivePlaybackBoost("shorts_active")
                        reelExoPlayer.stop()
                        reelExoPlayer.clearMediaItems()
                    }
                }
                // Video-first rule: ONLY load comments/likes/channel metadata AFTER the Short starts playing
                LaunchedEffect(settledReel?.id, isExoPlaying, useReelWebFallback) {
                    val reel = settledReel ?: return@LaunchedEffect
                    if (viewedReportedForReelId == reel.id) return@LaunchedEffect
                    if (!isExoPlaying && !useReelWebFallback) return@LaunchedEffect
                    delay(350L)
                    if (currentSettledReelId == reel.id && viewedReportedForReelId != reel.id) {
                        viewedReportedForReelId = reel.id
                        onReelViewed(reel)
                    }
                }
                LaunchedEffect(
                    controlsHidden,
                    isUserPaused,
                    isSeekingReel,
                    activeCommentReel,
                    activeOptionsReel,
                    isSearchOpen,
                    controlsInteractionTick,
                    settledReel?.id
                ) {
                    if (!controlsHidden && !isUserPaused && !isSeekingReel && activeCommentReel == null && activeOptionsReel == null && !isSearchOpen) {
                        delay(3000L)
                        controlsHidden = true
                    }
                }
                DisposableEffect(settledReel?.id) {
                    val activeReel = settledReel
                    activeSettledReelRef = activeReel
                    onDispose {
                        if (activeReel != null && currentRememberPlaybackPosition) {
                            val livePos = runCatching { reelExoPlayer.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
                            val bestPos = maxOf(livePos, reelPositionMs)
                            val dur = runCatching {
                                reelExoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET }
                            }.getOrNull() ?: reelDurationMs.takeIf { it > 0L }
                                ?: (activeReel.durationSeconds.coerceAtLeast(0).toLong() * 1000L)
                            val awaitingSeek = pendingResumeSeekForReelId == activeReel.id &&
                                pendingResumeSeekTargetMs > 0L &&
                                livePos + 1_500L < pendingResumeSeekTargetMs
                            if (!awaitingSeek && bestPos >= 1_500L) {
                                currentOnSaveReelPlaybackPosition(activeReel, bestPos, dur)
                            }
                        }
                    }
                }
                LaunchedEffect(settledReel?.id, useReelWebFallback, isResolvingReel) {
                    if (settledReel == null || useReelWebFallback) return@LaunchedEffect
                    var reelPersistTick = 0
                    while (isActive) {
                        if (!isSeekingReel) {
                            val dur = reelExoPlayer.duration
                                .takeIf { it > 0L && it != C.TIME_UNSET }
                                ?: (settledReel.durationSeconds.coerceAtLeast(0).toLong() * 1000L)
                            val rawPos = reelExoPlayer.currentPosition.coerceAtLeast(0L)
                            val awaitingReelSeek = pendingResumeSeekForReelId == settledReel.id &&
                                pendingResumeSeekTargetMs > 0L &&
                                rawPos + 1_500L < pendingResumeSeekTargetMs
                            val pos = if (awaitingReelSeek) pendingResumeSeekTargetMs else rawPos
                            reelDurationMs = dur
                            reelPositionMs = if (dur > 0L) pos.coerceIn(0L, dur) else pos
                            val exoBufMs = reelExoPlayer.bufferedPosition.coerceAtLeast(reelPositionMs)
                            val reelKey = settledReel.youtubeVideoId.ifBlank { settledReel.sourceUrl }
                            if (reelKey.isNotBlank()) {
                                SessionVideoCacheManager.updateRollingPlaybackPosition(
                                    mediaKey = reelKey,
                                    currentPositionMs = reelPositionMs,
                                    durationMs = dur,
                                    exoBufferedPositionMs = exoBufMs
                                )
                            }
                            if (currentRememberPlaybackPosition && reelExoPlayer.isPlaying && !awaitingReelSeek) {
                                reelPersistTick++
                                if (reelPersistTick % 10 == 0 && reelPositionMs >= 1_500L) {
                                    currentOnSaveReelPlaybackPosition(settledReel, reelPositionMs, dur)
                                }
                            }
                            val activeUriNow = reelExoPlayer.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
                            val isLocalOrCachedNow = AppCacheManager.isLocalMediaUri(activeUriNow) ||
                                AppCacheManager.isLocalMediaUri(settledReel.sourceUrl)
                            val rollingSnap = SessionVideoCacheManager.rollingCacheState.value
                            reelBufferedFraction = SessionVideoCacheManager.computeEffectiveBufferedFraction(
                                currentPositionMs = reelPositionMs,
                                durationMs = dur,
                                exoBufferedPositionMs = exoBufMs,
                                rollingState = rollingSnap,
                                expectedMediaKey = reelKey.takeIf { it.isNotBlank() },
                                isLocalOrFullyCached = isLocalOrCachedNow
                            )
                            val targetAheadMs = if (dur > 0L) {
                                (reelPositionMs + SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS).coerceAtMost(dur)
                            } else {
                                reelPositionMs + SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS
                            }
                            isReelCachingAhead = !isLocalOrCachedNow && (
                                rollingSnap?.takeIf { it.mediaKey == reelKey }?.isActivelyCaching == true ||
                                    (dur > 0L && reelBufferedFraction < 0.995f && exoBufMs + 1_500L < targetAheadMs)
                                )
                        }
                        delay(200)
                    }
                }
                // After the current Short is ready/playing, preload the NEXT 2 upcoming Shorts into SimpleCache.
                // When "Most Replayed" mode is ON, pre-buffer from each Short's Most Replayed / middle segment!
                LaunchedEffect(
                    pagerState.settledPage,
                    filteredReels,
                    isExoReadyForSettledReel,
                    isExoPlaying,
                    useReelWebFallback,
                    mostReplayedEnabled,
                    reelQuality
                ) {
                    if (!(isExoReadyForSettledReel || isExoPlaying || useReelWebFallback)) return@LaunchedEffect
                    val nextTwoReels = filteredReels
                        .drop(pagerState.settledPage + 1)
                        .take(2)
                        .filterNot { r ->
                            AppCacheManager.isLocalMediaUri(r.resolvedStreamUrl) || AppCacheManager.isLocalMediaUri(r.sourceUrl)
                        }
                    if (nextTwoReels.isEmpty()) {
                        preloadExoPlayer?.stop()
                        preloadExoPlayer?.clearMediaItems()
                        return@LaunchedEffect
                    }

                    AppCacheManager.preloadReelsStreamsAndChunks(
                        context = context,
                        reels = nextTwoReels,
                        preferredQuality = reelQuality,
                        maxResolveCount = 2,
                        maxChunkPrefetchCount = 2,
                        scope = "shorts",
                        startFromMostReplayed = mostReplayedEnabled,
                        targetHeightPx = reelSelectedHeightPx
                    )

                    val targets = AppCacheManager.resolveReelsPreloadTargets(
                        reels = nextTwoReels,
                        preferredQuality = reelQuality,
                        startFromMostReplayed = mostReplayedEnabled,
                        maxCount = 2,
                        targetHeightPx = reelSelectedHeightPx
                    )
                    for (target in targets) {
                        if (!isActive || AppCacheManager.isBoostCurrentlyActive()) break
                        val preloadReelKey = target.reel.youtubeVideoId.ifBlank { target.reel.sourceUrl }
                        val preloadQualityHeight = reelSelectedHeightPx
                            ?: if (reelQuality == PreferredQuality.AUTO) 0 else reelQuality.maxHeightPx
                        val preloadAudioUrl = PairedAudioRegistry.getAudioUrl(target.streamUrl)
                        if (preloadReelKey.isNotBlank() && SessionVideoCacheManager.isCacheableDirectStream(target.streamUrl)) {
                            SessionVideoCacheManager.registerStreamQualityKey(target.streamUrl, preloadReelKey, preloadQualityHeight, isAudio = false)
                            SessionVideoCacheManager.registerStreamQualityKey(preloadAudioUrl, preloadReelKey, preloadQualityHeight, isAudio = true)
                        }
                        val cachedTarget = if (preloadReelKey.isNotBlank()) {
                            SessionVideoCacheManager.getCachedMedia(context, preloadReelKey, preloadQualityHeight)
                        } else null
                        val preloadPlayUri = cachedTarget?.videoUri ?: target.streamUrl
                        val mediaBuilder = MediaItem.Builder().setUri(preloadPlayUri)
                        if (!AppCacheManager.isLocalMediaUri(preloadPlayUri) && MediaStreamResolver.isHlsStreamUrl(preloadPlayUri)) {
                            mediaBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                        }
                        var effectiveStartMs = if (mostReplayedEnabled) {
                            computeMostReplayedSeekMs(target.peakPositionMs, target.durationMs)
                        } else 0L
                        val preloader = getOrCreatePreloadPlayer() ?: break
                        preloader.setMediaItem(mediaBuilder.build(), effectiveStartMs)
                        preloader.playWhenReady = false
                        preloader.prepare()

                        var adjustedMiddleOnDuration = false
                        val startWaitAt = System.currentTimeMillis()
                        while (isActive && !AppCacheManager.isBoostCurrentlyActive()) {
                            val state = preloader.playbackState
                            val dur = preloader.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                            if (mostReplayedEnabled && !adjustedMiddleOnDuration && state == Player.STATE_READY && dur > 0L) {
                                adjustedMiddleOnDuration = true
                                val computedMs = computeMostReplayedSeekMs(target.peakPositionMs, dur)
                                if (computedMs > 0L && kotlin.math.abs(computedMs - effectiveStartMs) > 1_200L) {
                                    effectiveStartMs = computedMs
                                    preloader.seekTo(computedMs)
                                }
                            }
                            val bufferedAhead = preloader.bufferedPosition - effectiveStartMs
                            val elapsed = System.currentTimeMillis() - startWaitAt
                            if ((state == Player.STATE_READY && bufferedAhead >= 2_200L) || elapsed >= 2_400L) {
                                break
                            }
                            delay(100)
                        }
                    }
                    preloadExoPlayer?.stop()
                    preloadExoPlayer?.clearMediaItems()
                }

                // Video-first rule: fetch heatmap ONLY after the Short starts playing (or when Most Replayed is explicitly enabled and ready)
                LaunchedEffect(settledReel?.id, isExoPlaying, isExoReadyForSettledReel, mostReplayedEnabled) {
                    val reel = settledReel
                    if (reel == null) {
                        mostReplayedPositionMs = null
                        reelHeatmapIntensities = MediaStreamResolver.defaultHeatmapCurve()
                        heatmapFetchCompletedForReelId = null
                        return@LaunchedEffect
                    }
                    if (heatmapFetchCompletedForReelId == reel.id) return@LaunchedEffect
                    val fallbackPoints = MediaStreamResolver.defaultHeatmapCurve(
                        seedKey = reel.youtubeVideoId.takeIf { it.isNotBlank() } ?: reel.id
                    )
                    if (!isExoPlaying && !(mostReplayedEnabled && isExoReadyForSettledReel)) {
                        mostReplayedPositionMs = null
                        reelHeatmapIntensities = fallbackPoints
                        return@LaunchedEffect
                    }
                    if (!mostReplayedEnabled) {
                        delay(400L)
                    }
                    val videoId = reel.youtubeVideoId.trim()
                    if (videoId.isNotBlank()) {
                        val heatmap = runCatching {
                            MediaStreamResolver.fetchVideoHeatmapData(videoId)
                        }.getOrNull()
                        if (heatmap != null) {
                            mostReplayedPositionMs = heatmap.peakPositionMs
                            if (heatmap.normalizedIntensities.isNotEmpty()) {
                                reelHeatmapIntensities = heatmap.normalizedIntensities
                            }
                        }
                    }
                    heatmapFetchCompletedForReelId = reel.id
                }

                LaunchedEffect(
                    settledReel?.id,
                    mostReplayedEnabled,
                    mostReplayedPositionMs,
                    heatmapFetchCompletedForReelId,
                    isExoReadyForSettledReel,
                    useReelWebFallback
                ) {
                    val reel = settledReel ?: return@LaunchedEffect
                    if (!mostReplayedEnabled || useReelWebFallback) return@LaunchedEffect
                    if (mostReplayedAppliedForReelId == reel.id) return@LaunchedEffect
                    if (pendingTargetSeekMs > 0L) {
                        mostReplayedAppliedForReelId = reel.id
                        return@LaunchedEffect
                    }
                    if (!isExoReadyForSettledReel) return@LaunchedEffect
                    if (reel.youtubeVideoId.isNotBlank() && heatmapFetchCompletedForReelId != reel.id) {
                        return@LaunchedEffect
                    }
                    val durMs = reelExoPlayer.duration
                        .takeIf { it > 0L && it != C.TIME_UNSET }
                        ?: reelDurationMs
                    val targetMs = computeMostReplayedSeekMs(mostReplayedPositionMs, durMs)
                    mostReplayedAppliedForReelId = reel.id
                    if (targetMs > 0L) {
                        reelExoPlayer.seekTo(targetMs)
                        reelPositionMs = targetMs
                    }
                }

                LaunchedEffect(settledReel?.id, settledReel?.resolvedStreamUrl, isAwaitingTargetJump, retryCounter) {
                    if (settledReel == null || isAwaitingTargetJump) return@LaunchedEffect
                    val isDifferentReel = currentSettledReelId != settledReel.id
                    if (isDifferentReel) {
                        // Preserve the user's selected playback quality seamlessly across Shorts
                        applyReelQualityTrackParameters(reelQuality, reelSelectedHeightPx)
                    }
                    currentSettledReelId = settledReel.id
                    currentReelSourceUrl = settledReel.sourceUrl
                    currentReelVideoId = settledReel.youtubeVideoId
                    isUserPaused = false
                    reelError = null
                    useReelWebFallback = false
                    reelSnifferTargetUrl = null
                    if (retryCounter == 0 || isDifferentReel) {
                        reelAttempt = 0
                        reelSniffAttemptedId = null
                    }
                    reelFallbackEmbedUrl = MediaStreamResolver.buildPageSnifferUrl(
                        rawUrl = settledReel.sourceUrl,
                        videoIdHint = settledReel.youtubeVideoId
                    ) ?: if (settledReel.youtubeVideoId.isNotBlank()) {
                        MediaStreamResolver.buildMobileYouTubeWatchUrl(settledReel.youtubeVideoId)
                    } else {
                        settledReel.sourceUrl.takeIf { it.startsWith("http", ignoreCase = true) }
                    }

                    fun isValidVideoStream(candidate: String?): Boolean {
                        if (candidate.isNullOrBlank()) return false
                        if (AppCacheManager.isLocalMediaUri(candidate)) return true
                        if (MediaStreamResolver.isStreamUrlExpired(candidate)) return false
                        val lower = candidate.lowercase()
                        val audioOnly = lower.endsWith(".m4a") || lower.endsWith(".mp3") || lower.contains("mime=audio")
                        return MediaStreamResolver.isDirectMediaUri(candidate) && !audioOnly
                    }

                    val normalizedReelSource = MediaStreamResolver.normalizePlayableSourceUrl(
                        settledReel.sourceUrl,
                        settledReel.youtubeVideoId
                    )
                    val resolvedReelYtId = settledReel.youtubeVideoId.ifBlank {
                        MediaStreamResolver.extractYouTubeId(normalizedReelSource)
                    }

                    // 0. Always resolve device-local URIs directly (even on retry — never route to YouTube network resolver)
                    val localDirectUri = listOfNotNull(
                        settledReel.resolvedStreamUrl?.takeIf { AppCacheManager.isLocalMediaUri(it) },
                        settledReel.sourceUrl.takeIf { AppCacheManager.isLocalMediaUri(it) }
                    ).firstOrNull()?.let { rawLocal ->
                        com.example.data.local.LocalMediaScanner.resolvePlayableLocalUri(context, rawLocal)
                            ?: if (rawLocal.startsWith("/")) com.example.data.DownloadFolderManager.toPlayableUriString(rawLocal) else rawLocal
                    }

                    // 1. Synchronous zero-wait hit from device-local reel OR temporary session-cached Short at selected quality
                    val reelMediaKey = resolvedReelYtId.ifBlank { normalizedReelSource }
                    val requestedReelCacheHeight = reelSelectedHeightPx
                        ?: if (reelQuality == PreferredQuality.AUTO) 0 else reelQuality.maxHeightPx
                    val sessionCachedReel = if (localDirectUri == null && retryCounter == 0 && reelMediaKey.isNotBlank()) {
                        SessionVideoCacheManager.getCachedMedia(
                            context = context,
                            mediaKey = reelMediaKey,
                            qualityHeightPx = requestedReelCacheHeight
                        )
                    } else null
                    val instantPreVerified = localDirectUri ?: sessionCachedReel?.videoUri
                    if (sessionCachedReel != null) {
                        SessionVideoCacheManager.markProtectedKey(sessionCachedReel.cacheKey)
                    }
                    val syncCachedResult = if (instantPreVerified == null && retryCounter == 0) {
                        MediaStreamResolver.getCachedStream(
                            sourceUrl = normalizedReelSource,
                            videoIdHint = resolvedReelYtId,
                            preferredQuality = reelQuality,
                            targetHeightPx = reelSelectedHeightPx
                        )?.takeIf { isValidVideoStream(it.streamUrl) && !MediaStreamResolver.isResultExpired(it) }
                    } else null

                    val result = when {
                        instantPreVerified != null -> {
                            isResolvingReel = false
                            com.example.data.remote.ResolvedStreamResult(
                                streamUrl = instantPreVerified,
                                pairedAudioUrl = sessionCachedReel?.pairedAudioUri,
                                actualHeightPx = sessionCachedReel?.qualityHeightPx ?: 0,
                                fallbackEmbedUrl = reelFallbackEmbedUrl,
                                isDirectVerified = true
                            )
                        }
                        syncCachedResult != null -> {
                            isResolvingReel = false
                            syncCachedResult
                        }
                        else -> {
                            reelExoPlayer.stop()
                            reelExoPlayer.clearMediaItems()
                            isResolvingReel = true
                            val isEmulatorReel = AppCacheManager.isLikelyEmulator() || AppCacheManager.shouldAvoidHardwareGpuBuffers()
                            val selectedReelH = reelSelectedHeightPx
                            val useSafeProgressive = reelAttempt >= 2 || (isEmulatorReel && (selectedReelH == null || selectedReelH <= 720))
                            val verifyReelStream = retryCounter > 0 || reelAttempt > 0 || isEmulatorReel
                            var verifiedRes = kotlinx.coroutines.withTimeoutOrNull(if (isEmulatorReel) 9_800L else 8_500L) {
                                MediaStreamResolver.resolvePlayableStream(
                                    sourceUrl = normalizedReelSource,
                                    videoIdHint = resolvedReelYtId,
                                    preferredQuality = reelQuality,
                                    bypassCache = retryCounter > 0,
                                    verifyNetworkStream = verifyReelStream,
                                    requireVideoTrack = true,
                                    targetHeightPx = reelSelectedHeightPx,
                                    preferProgressiveSafe = useSafeProgressive
                                )
                            }
                            if (verifiedRes?.streamUrl.isNullOrBlank() && resolvedReelYtId.isNotBlank()) {
                                val altRes = kotlinx.coroutines.withTimeoutOrNull(3_200L) {
                                    MediaStreamResolver.resolvePlayableStream(
                                        sourceUrl = normalizedReelSource,
                                        videoIdHint = resolvedReelYtId,
                                        preferredQuality = reelQuality,
                                        bypassCache = true,
                                        verifyNetworkStream = true,
                                        requireVideoTrack = true,
                                        targetHeightPx = reelSelectedHeightPx,
                                        preferProgressiveSafe = true
                                    )
                                }
                                if (!altRes?.streamUrl.isNullOrBlank()) {
                                    verifiedRes = altRes
                                }
                            }
                            verifiedRes ?: com.example.data.remote.ResolvedStreamResult(
                                streamUrl = null,
                                fallbackEmbedUrl = reelFallbackEmbedUrl
                            )
                        }
                    }

                    if (result.availableQualityHeights.isNotEmpty()) {
                        reelAvailableQualityHeights = result.availableQualityHeights
                    }
                    if (result.actualHeightPx > 0) {
                        reelActualHeightPx = result.actualHeightPx
                    }

                    val fallback = result.fallbackEmbedUrl ?: reelFallbackEmbedUrl
                    reelFallbackEmbedUrl = fallback
                    val directReelUrl = result.streamUrl?.takeIf(::isValidVideoStream)

                    val snifferCandidate = result.snifferUrl
                        ?: MediaStreamResolver.buildPageSnifferUrl(settledReel.sourceUrl, settledReel.youtubeVideoId)
                        ?: fallback
                    if (!directReelUrl.isNullOrBlank()) {
                        isResolvingReel = false

                        if (directReelUrl.startsWith("http", ignoreCase = true)) {
                            PlaybackHeaderRegistry.registerHeaders(directReelUrl, result.requestHeaders)
                            result.pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                                PlaybackHeaderRegistry.registerHeaders(audioUrl, result.requestHeaders)
                            }
                        }
                        PairedAudioRegistry.register(directReelUrl, result.pairedAudioUrl)

                        var upfrontStartMs = 0L
                        val knownDurMsForReelCache = (result.durationSeconds.takeIf { it > 0 } ?: settledReel.durationSeconds.takeIf { it > 0 } ?: 0) * 1000L
                        if (pendingTargetSeekMs > 0L) {
                            upfrontStartMs = pendingTargetSeekMs
                            pendingTargetSeekMs = 0L
                        } else if (currentRememberPlaybackPosition) {
                            val savedMs = onGetSavedReelPositionMs(settledReel)
                            if (savedMs >= 2_000L) {
                                upfrontStartMs = savedMs
                                reelPositionMs = savedMs
                            }
                        }
                        if (upfrontStartMs <= 0L && mostReplayedEnabled) {
                            val cachedPeakMs = if (settledReel.youtubeVideoId.isNotBlank()) {
                                MediaStreamResolver.getCachedMostReplayedMs(settledReel.youtubeVideoId)
                            } else null
                            val peakKnown = cachedPeakMs ?: mostReplayedPositionMs
                            if (peakKnown != null || (knownDurMsForReelCache > 0L && (settledReel.youtubeVideoId.isBlank() || heatmapFetchCompletedForReelId == settledReel.id))) {
                                val computed = computeMostReplayedSeekMs(peakKnown, knownDurMsForReelCache)
                                if (computed > 0L) {
                                    upfrontStartMs = computed
                                    mostReplayedAppliedForReelId = settledReel.id
                                    reelPositionMs = computed
                                }
                            }
                        }

                        // Immediately start temporary playback caching from current playback position for 2 minutes ahead (deleted on app exit)
                        var playReelUri = directReelUrl
                        if (!AppCacheManager.isLocalMediaUri(directReelUrl) &&
                            SessionVideoCacheManager.isCacheableDirectStream(directReelUrl) &&
                            reelMediaKey.isNotBlank()
                        ) {
                            val resolvedCacheHeight = result.actualHeightPx.takeIf { it >= 144 } ?: requestedReelCacheHeight
                            val targetReelIdForSwap = settledReel.id
                            SessionVideoCacheManager.registerStreamQualityKey(directReelUrl, reelMediaKey, resolvedCacheHeight, isAudio = false)
                            SessionVideoCacheManager.registerStreamQualityKey(result.pairedAudioUrl, reelMediaKey, resolvedCacheHeight, isAudio = true)
                            val fastCachedReel = SessionVideoCacheManager.startRollingWindowSessionCache(
                                context = context,
                                mediaKey = reelMediaKey,
                                qualityHeightPx = resolvedCacheHeight,
                                streamUrl = directReelUrl,
                                pairedAudioUrl = result.pairedAudioUrl,
                                requestHeaders = result.requestHeaders,
                                startPositionMs = upfrontStartMs,
                                durationMs = knownDurMsForReelCache,
                                aheadWindowMs = SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS,
                                fastWaitMs = 0L,
                                requestedQualityHeightPx = requestedReelCacheHeight,
                                prioritizeForFastStart = true,
                                deferWriterUntilPlaybackReady = false,
                                allowHotSwapFullDownload = false
                            )
                            if (fastCachedReel != null) {
                                playReelUri = fastCachedReel.videoUri
                                PairedAudioRegistry.register(fastCachedReel.videoUri, fastCachedReel.pairedAudioUri)
                                reelBufferedFraction = 1f
                                isReelCachingAhead = false
                            }
                        } else if (AppCacheManager.isLocalMediaUri(directReelUrl)) {
                            reelBufferedFraction = 1f
                            isReelCachingAhead = false
                        }

                        if (currentSettledReelId != settledReel.id) return@LaunchedEffect

                        val mediaItemBuilder = MediaItem.Builder().setUri(playReelUri)
                        if (!AppCacheManager.isLocalMediaUri(playReelUri) && MediaStreamResolver.isHlsStreamUrl(playReelUri)) {
                            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                        }
                        val mediaItem = mediaItemBuilder.build()

                        val shouldStartReelLowestAuto = !AppCacheManager.isLocalMediaUri(playReelUri) &&
                            reelQuality == PreferredQuality.AUTO &&
                            reelSelectedHeightPx == null &&
                            autoLowestStartForReelId == settledReel.id
                        applyReelQualityTrackParameters(
                            quality = reelQuality,
                            targetHeightPx = reelSelectedHeightPx,
                            startFromLowestIfAuto = shouldStartReelLowestAuto
                        )
                        if (upfrontStartMs > 0L) {
                            pendingResumeSeekForReelId = settledReel.id
                            pendingResumeSeekTargetMs = upfrontStartMs
                            reelPositionMs = upfrontStartMs
                            reelExoPlayer.setMediaItem(mediaItem, upfrontStartMs)
                        } else {
                            pendingResumeSeekForReelId = null
                            pendingResumeSeekTargetMs = 0L
                            reelExoPlayer.setMediaItem(mediaItem)
                        }
                        reelExoPlayer.volume = 1f
                        reelExoPlayer.prepare()
                        reelExoPlayer.playWhenReady = true
                        reelExoPlayer.play()
                        if (shouldStartReelLowestAuto && !AppCacheManager.isLocalMediaUri(playReelUri) && MediaStreamResolver.isHlsStreamUrl(playReelUri)) {
                            val rampReelId = settledReel.id
                            coroutineScope.launch {
                                delay(4_500L)
                                if (currentSettledReelId == rampReelId &&
                                    reelQuality == PreferredQuality.AUTO &&
                                    reelSelectedHeightPx == null
                                ) {
                                    autoLowestStartForReelId = null
                                    applyReelQualityTrackParameters(PreferredQuality.AUTO, null, startFromLowestIfAuto = false)
                                }
                            }
                        }

                        if ((directReelUrl.startsWith("http", ignoreCase = true) || sessionCachedReel != null) && reelAvailableQualityHeights.size < 6) {
                            val enrichReelId = settledReel.id
                            isDiscoveringReelQualities = true
                            coroutineScope.launch {
                                try {
                                    // Yield to opening video frames so quality discovery never competes with startup
                                    var waitedMs = 0L
                                    while (waitedMs < 1_500L && currentSettledReelId == enrichReelId && !isExoPlaying && !showReelQualityDialog) {
                                        delay(100L)
                                        waitedMs += 100L
                                    }
                                    if (!showReelQualityDialog && currentSettledReelId == enrichReelId) {
                                        delay(300L)
                                    }
                                    if (currentSettledReelId != enrichReelId) return@launch
                                    val fullHeights = runCatching {
                                        MediaStreamResolver.fetchFullAvailableQualities(
                                            sourceUrl = normalizedReelSource,
                                            videoIdHint = resolvedReelYtId,
                                            forceRefresh = reelAvailableQualityHeights.size <= 2
                                        )
                                    }.getOrDefault(emptyList())
                                    if (currentSettledReelId == enrichReelId && fullHeights.isNotEmpty()) {
                                        reelAvailableQualityHeights = (reelAvailableQualityHeights + fullHeights)
                                            .filter { it >= 144 }
                                            .distinct()
                                            .sortedDescending()
                                    }
                                } finally {
                                    if (currentSettledReelId == enrichReelId) {
                                        isDiscoveringReelQualities = false
                                    }
                                }
                            }
                        } else {
                            isDiscoveringReelQualities = false
                        }
                    } else if (com.example.ui.components.isWebViewRendererSafeToLaunch() && !snifferCandidate.isNullOrBlank() && reelSniffAttemptedId != settledReel.id) {
                        AppCacheManager.endActivePlaybackBoost("shorts_active")
                        reelSniffAttemptedId = settledReel.id
                        reelSnifferTargetUrl = snifferCandidate
                        isResolvingReel = true
                    } else {
                        AppCacheManager.endActivePlaybackBoost("shorts_active")
                        triggerSilentReelRecovery()
                    }
                }

                VerticalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize()
                ) { pageIndex ->
                    if (pageIndex >= filteredReels.size) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF0A0A0A))
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = SkyBlueLight,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "اكتشف المزيد من المقاطع القصيرة",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "اضغط لعرض دفعة جديدة من مقاطع شورتس بدون توقف",
                                    color = YouTubeTextSecondary,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                Button(
                                    onClick = onLoadMoreReels,
                                    enabled = !isLoadingMoreReels,
                                    colors = ButtonDefaults.buttonColors(containerColor = SkyBlue),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("shorts_load_more_page_button")
                                ) {
                                    if (isLoadingMoreReels) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("جارٍ عرض المزيد...", color = Color.White, fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("عرض المزيد", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        return@VerticalPager
                    }

                    val reel = filteredReels[pageIndex]
                    // Keep the active player mounted & playing throughout vertical swipes so the video
                    // rises/slides smoothly with the user's finger instead of flashing black.
                    val isActivePlayerPage = !isAwaitingTargetJump && pagerState.settledPage == pageIndex
                    val isSettledPage = isActivePlayerPage && !pagerState.isScrollInProgress
                    val isFavorite = favoriteReelIds.contains(reel.id)
                    val currentIsFavorite by rememberUpdatedState(isFavorite)
                    var showHeartPopup by remember { mutableStateOf(false) }

                    Box(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (isActivePlayerPage) {
                            val currentReelH = reelSelectedHeightPx ?: reelActualHeightPx ?: reelQuality.maxHeightPx
                            val nextLowerReelH = if (reelAvailableQualityHeights.isNotEmpty()) {
                                reelAvailableQualityHeights.filter { it < currentReelH }.maxOrNull()
                            } else null
                            val lowerReelHandler: (() -> Unit)? = if (reelAvailableQualityHeights.isNotEmpty() && nextLowerReelH == null) {
                                null
                            } else {
                                {
                                    MediaStreamResolver.invalidateCachedStream(reel.sourceUrl, reel.youtubeVideoId)
                                    reelAttempt = 0
                                    reelSniffAttemptedId = null
                                    if (nextLowerReelH != null) {
                                        val loweredQ = MainViewModel.preferredQualityForHeight(nextLowerReelH)
                                        reelSelectedHeightPx = nextLowerReelH
                                        reelQuality = loweredQ
                                        onQualitySelectionChanged(loweredQ, nextLowerReelH)
                                    } else {
                                        val loweredQ = MainViewModel.nextLowerQuality(reelQuality)
                                        val loweredH = if (loweredQ == PreferredQuality.AUTO) null else loweredQ.maxHeightPx
                                        reelQuality = loweredQ
                                        reelSelectedHeightPx = loweredH
                                        onQualitySelectionChanged(loweredQ, loweredH)
                                    }
                                    retryCounter++
                                }
                            }
                            NativeMediaPlayerView(
                                player = reelExoPlayer,
                                isResolvingStream = isResolvingReel,
                                isBuffering = isBufferingReel,
                                errorMessage = reelError,
                                fallbackEmbedUrl = reelFallbackEmbedUrl,
                                useWebFallback = useReelWebFallback,
                                snifferTargetUrl = reelSnifferTargetUrl,
                                thumbnailUrl = null,
                                contentScale = if (videoAspectMode == VideoAspectMode.FIT) ContentScale.Fit else ContentScale.Crop,
                                onRetry = {
                                    MediaStreamResolver.invalidateCachedStream(reel.sourceUrl, reel.youtubeVideoId)
                                    reelAttempt = 0
                                    reelSniffAttemptedId = null
                                    retryCounter++
                                },
                                onLowerQuality = lowerReelHandler,
                                lowerQualityLabel = nextLowerReelH?.let { "جودة أقل (${it}p)" },
                                onStreamCaptured = { capturedUrl, headers ->
                                    reelSnifferTargetUrl = null
                                    isResolvingReel = false
                                    useReelWebFallback = false
                                    reelError = null
                                    if (MediaStreamResolver.isDirectMediaUri(capturedUrl)) {
                                        val pairedAudio = PairedAudioRegistry.getAudioUrl(capturedUrl)
                                        if (headers.isNotEmpty()) {
                                            PlaybackHeaderRegistry.registerHeaders(capturedUrl, headers)
                                            pairedAudio?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                                                PlaybackHeaderRegistry.registerHeaders(audioUrl, headers)
                                            }
                                        }
                                        val resumeMs = pendingTargetSeekMs.takeIf { it > 0L } ?: reelPositionMs.takeIf { it > 0L } ?: 0L
                                        pendingTargetSeekMs = 0L
                                        val sniffMediaKey = reel.youtubeVideoId.ifBlank { reel.sourceUrl }
                                        val sniffCacheHeight = reelSelectedHeightPx
                                            ?: reelActualHeightPx
                                            ?: if (reelQuality == PreferredQuality.AUTO) 0 else reelQuality.maxHeightPx
                                        val targetReelIdForSniffSwap = reel.id
                                        val sniffDurMs = reelDurationMs.takeIf { it > 0L } ?: (reel.durationSeconds.toLong() * 1000L)
                                        if (sniffMediaKey.isNotBlank() && SessionVideoCacheManager.isCacheableDirectStream(capturedUrl)) {
                                            SessionVideoCacheManager.registerStreamQualityKey(capturedUrl, sniffMediaKey, sniffCacheHeight, isAudio = false)
                                            SessionVideoCacheManager.registerStreamQualityKey(pairedAudio, sniffMediaKey, sniffCacheHeight, isAudio = true)
                                            coroutineScope.launch {
                                                SessionVideoCacheManager.startRollingWindowSessionCache(
                                                    context = context,
                                                    mediaKey = sniffMediaKey,
                                                    qualityHeightPx = sniffCacheHeight,
                                                    streamUrl = capturedUrl,
                                                    pairedAudioUrl = pairedAudio,
                                                    requestHeaders = headers,
                                                    startPositionMs = resumeMs,
                                                    durationMs = sniffDurMs,
                                                    aheadWindowMs = SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS,
                                                    fastWaitMs = 0L,
                                                    requestedQualityHeightPx = sniffCacheHeight,
                                                    prioritizeForFastStart = true,
                                                    deferWriterUntilPlaybackReady = false,
                                                    allowHotSwapFullDownload = false
                                                )
                                            }
                                        }
                                        val itemBuilder = MediaItem.Builder().setUri(capturedUrl)
                                        if (MediaStreamResolver.isHlsStreamUrl(capturedUrl)) {
                                            itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                                        }
                                        if (resumeMs > 0L) {
                                            reelExoPlayer.setMediaItem(itemBuilder.build(), resumeMs)
                                        } else {
                                            reelExoPlayer.setMediaItem(itemBuilder.build())
                                        }
                                        reelExoPlayer.prepare()
                                        reelExoPlayer.playWhenReady = true
                                        if (!AppCacheManager.isLocalMediaUri(reel.sourceUrl) && reelAvailableQualityHeights.size < 6) {
                                            val enrichReelId = reel.id
                                            val enrichSource = reel.sourceUrl
                                            val enrichVid = reel.youtubeVideoId.ifBlank {
                                                MediaStreamResolver.extractYouTubeId(reel.sourceUrl)
                                            }
                                            isDiscoveringReelQualities = true
                                            coroutineScope.launch {
                                                try {
                                                    var waitedMs = 0L
                                                    while (waitedMs < 1_500L && currentSettledReelId == enrichReelId && !isExoPlaying && !showReelQualityDialog) {
                                                        delay(100L)
                                                        waitedMs += 100L
                                                    }
                                                    if (!showReelQualityDialog && currentSettledReelId == enrichReelId) {
                                                        delay(300L)
                                                    }
                                                    if (currentSettledReelId != enrichReelId) return@launch
                                                    val fullHeights = runCatching {
                                                        MediaStreamResolver.fetchFullAvailableQualities(
                                                            sourceUrl = enrichSource,
                                                            videoIdHint = enrichVid,
                                                            forceRefresh = reelAvailableQualityHeights.size <= 2
                                                        )
                                                    }.getOrDefault(emptyList())
                                                    if (currentSettledReelId == enrichReelId && fullHeights.isNotEmpty()) {
                                                        reelAvailableQualityHeights = (reelAvailableQualityHeights + fullHeights)
                                                            .filter { it >= 144 }
                                                            .distinct()
                                                            .sortedDescending()
                                                    }
                                                } finally {
                                                    if (currentSettledReelId == enrichReelId) {
                                                        isDiscoveringReelQualities = false
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        triggerSilentReelRecovery()
                                    }
                                },
                                onSnifferFailed = {
                                    reelSnifferTargetUrl = null
                                    isBufferingReel = false
                                    useReelWebFallback = false
                                    triggerSilentReelRecovery()
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            // Clean dark video stage while swiping between Shorts (no thumbnail flash)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black)
                                    .testTag("shorts_swipe_surface_${reel.id}")
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Transparent,
                                            Color.Transparent,
                                            Color(0xCC000000)
                                        )
                                    )
                                )
                                .testTag("shorts_video_tap_surface_${reel.id}")
                                .then(
                                    if (reelError == null) {
                                        Modifier.pointerInput(reel.id, isSettledPage) {
                                            detectTapGestures(
                                                onTap = {
                                                    controlsHidden = !controlsHidden
                                                    controlsInteractionTick++
                                                },
                                                onDoubleTap = {
                                                    if (!currentIsFavorite) {
                                                        onFavoriteReelToggle(reel)
                                                    }
                                                    showHeartPopup = true
                                                    coroutineScope.launch {
                                                        delay(700)
                                                        showHeartPopup = false
                                                    }
                                                }
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        )

                        if (isActivePlayerPage && !useReelWebFallback && !showHeartPopup && (!controlsHidden || isUserPaused)) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .offset(y = if (!controlsHidden) (-56).dp else 0.dp)
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x99000000))
                                    .border(1.2.dp, Color(0x66FFFFFF), CircleShape)
                                    .clickable {
                                        if (!isUserPaused) {
                                            reelExoPlayer.playWhenReady = false
                                            reelExoPlayer.pause()
                                            isUserPaused = true
                                            controlsHidden = false
                                        } else {
                                            if (reelExoPlayer.playbackState == Player.STATE_ENDED) {
                                                reelExoPlayer.seekTo(0L)
                                            }
                                            reelExoPlayer.playWhenReady = true
                                            reelExoPlayer.play()
                                            isUserPaused = false
                                        }
                                        controlsInteractionTick++
                                    }
                                    .testTag("shorts_play_pause_button_${reel.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isUserPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = if (isUserPaused) "تشغيل" else "إيقاف مؤقت",
                                    tint = Color.White,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }

                        if (showHeartPopup) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .testTag("shorts_double_tap_heart_${reel.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = YouTubeRed,
                                    modifier = Modifier.size(110.dp)
                                )
                            }
                        }

                        // Clean Bottom-Only Overlay (interactive controls permanently enabled)
                        if (!controlsHidden) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 6.dp)
                            ) {
                                // Creator row + Spinning Disc
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val reelPublisherName = when {
                                        reel.channelHandle.equals("@RahmaRiad", ignoreCase = true) ||
                                            reel.channelHandle.equals("rahmariadh", ignoreCase = true) -> "رحمة رياض"
                                        reel.channelHandle.isNotBlank() -> reel.channelHandle
                                        reel.platformLabel.isNotBlank() -> reel.platformLabel
                                        else -> "✪Mr. Tubi"
                                    }
                                    val isOfficialReel = reel.channelHandle.equals("@RahmaRiad", ignoreCase = true)
                                    val reelChannelTarget = reel.channelId.ifBlank { reel.channelHandle }.ifBlank { reelPublisherName }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                controlsInteractionTick++
                                                onOpenChannel(reelChannelTarget, reelPublisherName, reel.youtubeVideoId)
                                            }
                                            .testTag("reel_publisher_${reel.id}")
                                    ) {
                                        PublisherAvatar(
                                            avatarUrl = reel.channelAvatarUrl ?: reel.thumbnailUrl,
                                            channelName = reelPublisherName,
                                            size = 32.dp,
                                            borderColor = SkyBlue,
                                            borderWidth = 1.5.dp
                                        )
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = reelPublisherName,
                                                    color = Color.White,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isOfficialReel) {
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Icon(
                                                        imageVector = Icons.Default.Verified,
                                                        contentDescription = null,
                                                        tint = SkyBlueLight,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                            val relativeReelDate = remember(reel.dateText) {
                                                RahmaCatalog.formatRelativePublishTime(reel.dateText)
                                            }
                                            if (relativeReelDate.isNotBlank()) {
                                                Text(
                                                    text = relativeReelDate,
                                                    color = SkyBlueLight,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = reel.title,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("shorts_description_${reel.id}")
                                )

                                if (pageIndex == filteredReels.lastIndex && searchQuery.isBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        onClick = { if (!isLoadingMoreReels) onLoadMoreReels() },
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color(0xBB101010),
                                        border = BorderStroke(0.8.dp, SkyBlueLight.copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("shorts_load_more_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            if (isLoadingMoreReels) {
                                                CircularProgressIndicator(
                                                    color = SkyBlueLight,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("جارٍ عرض المزيد...", color = SkyBlueLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = null,
                                                    tint = SkyBlueLight,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("عرض المزيد", color = SkyBlueLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                val progressFraction = when {
                                    isSeekingReel -> seekPreviewFraction.coerceIn(0f, 1f)
                                    isActivePlayerPage && reelDurationMs > 0L -> (reelPositionMs.toFloat() / reelDurationMs.toFloat()).coerceIn(0f, 1f)
                                    else -> 0f
                                }
                                val reelDurationSec = if (isActivePlayerPage && reelDurationMs > 0L) (reelDurationMs / 1000L).toInt() else 0
                                val reelElapsedSec = if (isActivePlayerPage && reelPositionMs > 0L) (reelPositionMs / 1000L).toInt() else 0
                                val shortsDurationText = if (reelDurationSec > 0) {
                                    String.format(
                                        "%d:%02d / %d:%02d",
                                        reelElapsedSec / 60,
                                        reelElapsedSec % 60,
                                        reelDurationSec / 60,
                                        reelDurationSec % 60
                                    )
                                } else {
                                    String.format("%d:%02d", reelElapsedSec / 60, reelElapsedSec % 60)
                                }
                                val shortsRelativePublish = remember(reel.dateText) {
                                    RahmaCatalog.formatRelativePublishTime(reel.dateText)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = shortsDurationText,
                                        color = Color.White,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("shorts_duration_badge_${reel.id}")
                                    )
                                    if (shortsRelativePublish.isNotBlank()) {
                                        Text(
                                            text = "• $shortsRelativePublish",
                                            color = SkyBlueLight,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag("shorts_publish_time_${reel.id}")
                                        )
                                    }
                                }
                                var lastShortsSeekPreviewDispatchMs by remember(reel.id) { mutableLongStateOf(0L) }
                                val dispatchShortsSeekPreview: (Float, Boolean) -> Unit = { frac, force ->
                                    if (reelDurationMs > 0L) {
                                        val now = android.os.SystemClock.elapsedRealtime()
                                        if (force || now - lastShortsSeekPreviewDispatchMs >= 150L) {
                                            lastShortsSeekPreviewDispatchMs = now
                                            val previewMs = (frac.coerceIn(0f, 1f) * reelDurationMs).toLong()
                                            val rk = reel.youtubeVideoId.ifBlank { reel.sourceUrl }
                                            if (rk.isNotBlank()) {
                                                val prevBufMs = maxOf(
                                                    reelExoPlayer.bufferedPosition.coerceAtLeast(0L),
                                                    (reelBufferedFraction * reelDurationMs).toLong()
                                                ).coerceAtMost(reelDurationMs)
                                                val retainedBufMs = if (previewMs <= prevBufMs + 1_500L) maxOf(previewMs, prevBufMs) else previewMs
                                                SessionVideoCacheManager.updateRollingPlaybackPosition(
                                                    mediaKey = rk,
                                                    currentPositionMs = previewMs,
                                                    durationMs = reelDurationMs,
                                                    exoBufferedPositionMs = if (previewMs <= prevBufMs + 1_500L) retainedBufMs else -1L
                                                )
                                                val isLocalReel = AppCacheManager.isLocalMediaUri(reel.sourceUrl) ||
                                                    AppCacheManager.isLocalMediaUri(reelExoPlayer.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty())
                                                val snap = SessionVideoCacheManager.rollingCacheState.value
                                                reelBufferedFraction = SessionVideoCacheManager.computeEffectiveBufferedFraction(
                                                    currentPositionMs = previewMs,
                                                    durationMs = reelDurationMs,
                                                    exoBufferedPositionMs = retainedBufMs,
                                                    rollingState = snap,
                                                    expectedMediaKey = rk,
                                                    isLocalOrFullyCached = isLocalReel
                                                )
                                                isReelCachingAhead = !isLocalReel && reelBufferedFraction < 0.995f
                                            }
                                        }
                                    }
                                }
                                val commitShortsSeek: (Float) -> Unit = { fraction ->
                                    if (reelDurationMs > 0L) {
                                        val targetMs = (fraction.coerceIn(0f, 1f) * reelDurationMs).toLong()
                                        val prevPosMs = reelExoPlayer.currentPosition.coerceAtLeast(0L)
                                        val prevBufMs = maxOf(
                                            reelExoPlayer.bufferedPosition.coerceAtLeast(0L),
                                            (reelBufferedFraction * reelDurationMs).toLong()
                                        ).coerceAtMost(reelDurationMs)
                                        val withinBuf = targetMs <= prevBufMs + 1_500L
                                        val retainedBufMs = if (withinBuf) maxOf(targetMs, prevBufMs) else targetMs
                                        reelExoPlayer.seekTo(targetMs)
                                        reelPositionMs = targetMs
                                        val rk = reel.youtubeVideoId.ifBlank { reel.sourceUrl }
                                        if (rk.isNotBlank()) {
                                            if (prevBufMs > prevPosMs + 500L) {
                                                SessionVideoCacheManager.updateRollingPlaybackPosition(
                                                    mediaKey = rk,
                                                    currentPositionMs = minOf(prevPosMs, targetMs),
                                                    durationMs = reelDurationMs,
                                                    exoBufferedPositionMs = prevBufMs
                                                )
                                            }
                                            SessionVideoCacheManager.updateRollingPlaybackPosition(
                                                mediaKey = rk,
                                                currentPositionMs = targetMs,
                                                durationMs = reelDurationMs,
                                                exoBufferedPositionMs = if (withinBuf) retainedBufMs else -1L
                                            )
                                            val isLocalReel = AppCacheManager.isLocalMediaUri(reel.sourceUrl) ||
                                                AppCacheManager.isLocalMediaUri(reelExoPlayer.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty())
                                            val snap = SessionVideoCacheManager.rollingCacheState.value
                                            reelBufferedFraction = SessionVideoCacheManager.computeEffectiveBufferedFraction(
                                                currentPositionMs = targetMs,
                                                durationMs = reelDurationMs,
                                                exoBufferedPositionMs = retainedBufMs,
                                                rollingState = snap,
                                                expectedMediaKey = rk,
                                                isLocalOrFullyCached = isLocalReel
                                            )
                                            isReelCachingAhead = !isLocalReel && reelBufferedFraction < 0.995f
                                        }
                                    }
                                    isSeekingReel = false
                                    controlsInteractionTick++
                                }
                                com.example.ui.components.ReplayHeatmapCurveGraph(
                                    intensities = if (isActivePlayerPage) {
                                        reelHeatmapIntensities
                                    } else {
                                        MediaStreamResolver.defaultHeatmapCurve(reel.youtubeVideoId.ifBlank { reel.id })
                                    },
                                    progressFraction = progressFraction,
                                    canSeek = isSettledPage && !useReelWebFallback && reelDurationMs > 0L,
                                    accentColor = SkyBlueLight,
                                    peakMarkerColor = Color(0xFFFFB74D),
                                    onSeekStart = { fraction ->
                                        isSeekingReel = true
                                        seekPreviewFraction = fraction
                                        dispatchShortsSeekPreview(fraction, true)
                                        controlsInteractionTick++
                                    },
                                    onSeekChange = { fraction ->
                                        seekPreviewFraction = fraction
                                        dispatchShortsSeekPreview(fraction, false)
                                    },
                                    onSeekCommit = commitShortsSeek,
                                    onSeekCancel = {
                                        isSeekingReel = false
                                        controlsInteractionTick++
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                        .testTag("shorts_heatmap_graph_${reel.id}")
                                )
                                ShortsSimpleWhiteProgressBar(
                                    progress = progressFraction,
                                    bufferedFraction = if (isActivePlayerPage) reelBufferedFraction else 0f,
                                    isCachingAhead = isActivePlayerPage && isReelCachingAhead,
                                    canSeek = isSettledPage && !useReelWebFallback && reelDurationMs > 0L,
                                    isSeeking = isSeekingReel,
                                    onSeekStart = { fraction ->
                                        isSeekingReel = true
                                        seekPreviewFraction = fraction
                                        dispatchShortsSeekPreview(fraction, true)
                                        controlsInteractionTick++
                                    },
                                    onSeekChange = { fraction ->
                                        seekPreviewFraction = fraction
                                        dispatchShortsSeekPreview(fraction, false)
                                    },
                                    onSeekCommit = commitShortsSeek,
                                    onSeekCancel = {
                                        isSeekingReel = false
                                        controlsInteractionTick++
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("shorts_progress_bar_${reel.id}")
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                // Compact Horizontal Action Bar at Bottom: Favorite, Dislike, Comments, Share, Auto-Scroll, Hide
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(Color(0x99121212))
                                        .border(0.7.dp, Color(0x33FFFFFF), RoundedCornerShape(22.dp))
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("shorts_actions_bar_${reel.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    // Favorite (numeric count only if available)
                                    val displayLikes = formatActionCountOnly(reel.likesCountText)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                controlsInteractionTick++
                                                val willFav = !isFavorite
                                                onFavoriteReelToggle(reel)
                                                if (willFav) {
                                                    showHeartPopup = true
                                                    coroutineScope.launch {
                                                        delay(700)
                                                        showHeartPopup = false
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 6.dp, vertical = 8.dp)
                                            .testTag("reel_favorite_button_${reel.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = if (isFavorite) "إزالة من المفضلة" else "إضافة للمفضلة",
                                            tint = if (isFavorite) YouTubeRed else Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        if (displayLikes.isNotEmpty()) {
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = displayLikes,
                                                color = if (isFavorite) YouTubeRed else Color.White,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    // Dislike (Broken Heart, numeric count only if available)
                                    val isDisliked = dislikedReelIds.contains(reel.id) ||
                                        (reel.youtubeVideoId.isNotBlank() && dislikedReelIds.contains(reel.youtubeVideoId))
                                    val displayDislikes = formatActionCountOnly(reel.dislikesCountText)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (isDisliked) YouTubeRed.copy(alpha = 0.24f) else Color.Transparent)
                                            .clickable {
                                                controlsInteractionTick++
                                                onDislikeReel(reel)
                                            }
                                            .padding(horizontal = 8.dp, vertical = 8.dp)
                                            .testTag("reel_dislike_button_${reel.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.HeartBroken,
                                            contentDescription = if (isDisliked) "إزالة عدم الإعجاب" else "لا يعجبني",
                                            tint = if (isDisliked) YouTubeRed else Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        if (displayDislikes.isNotEmpty()) {
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = displayDislikes,
                                                color = if (isDisliked) YouTubeRed else Color.White,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    // Comments (icon only)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 44.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                controlsInteractionTick++
                                                activeCommentReel = reel
                                            }
                                            .padding(horizontal = 8.dp, vertical = 8.dp)
                                            .testTag("reel_comments_button_${reel.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ChatBubble,
                                            contentDescription = "التعليقات",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    // Share (icon only)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 44.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                controlsInteractionTick++
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        "شاهد مقطع '${reel.title}' في مشغل ✪Mr. Tubi:\n${reel.sourceUrl}"
                                                    )
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "مشاركة المقطع"))
                                            }
                                            .padding(horizontal = 8.dp, vertical = 8.dp)
                                            .testTag("reel_share_button_${reel.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = "مشاركة",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    // Repeat Same Video on End Button (beside 3-Dots Options Button)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 44.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                if (repeatSameVideoEnabled) SkyBlue.copy(alpha = 0.28f)
                                                else Color.Transparent
                                            )
                                            .clickable {
                                                controlsInteractionTick++
                                                val nextRepeat = !repeatSameVideoEnabled
                                                repeatSameVideoEnabled = nextRepeat
                                                if (nextRepeat && autoScrollEnabled) {
                                                    autoScrollEnabled = false
                                                }
                                                onRepeatSameVideoChange(nextRepeat)
                                            }
                                            .padding(horizontal = 8.dp, vertical = 8.dp)
                                            .testTag("shorts_repeat_video_button_${reel.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (repeatSameVideoEnabled) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                            contentDescription = if (repeatSameVideoEnabled) {
                                                "تكرار نفس الفيديو عند الانتهاء: مفعّل"
                                            } else {
                                                "تكرار نفس الفيديو عند الانتهاء: متوقف"
                                            },
                                            tint = if (repeatSameVideoEnabled) SkyBlueLight else Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }


                                    // 3-Dots Options Button (contains Play, Download, Most Listened, Repeat, Auto-Scroll)
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 44.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                controlsInteractionTick++
                                                activeOptionsReel = reel
                                            }
                                            .padding(horizontal = 8.dp, vertical = 8.dp)
                                            .testTag("shorts_more_options_button_${reel.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "خيارات المقطع",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Real Persisted Comments Bottom Sheet
                activeCommentReel?.let { commentReel ->
                    val reelComments by remember(commentReel.id) {
                        observeComments(commentReel.id)
                    }.collectAsState(initial = emptyList())

                    ModalBottomSheet(
                        onDismissRequest = { activeCommentReel = null },
                        sheetState = bottomSheetState,
                        containerColor = YouTubeSurface,
                        dragHandle = {
                            Box(
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .size(36.dp, 4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.Gray)
                            )
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .navigationBarsPadding()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "التعليقات (${reelComments.size})",
                                    color = YouTubeTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(onClick = { activeCommentReel = null }) {
                                    Icon(imageVector = Icons.Default.Close, contentDescription = "إغلاق", tint = YouTubeTextSecondary)
                                }
                            }

                            HorizontalDivider(color = Color(0xFF333333), thickness = 0.5.dp)

                            if (loadingCommentsIds.contains(commentReel.id) && reelComments.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    MisterModernLoadingIndicator(
                                        size = 84.dp,
                                        accentColor = SkyBlueLight,
                                        textColor = Color.White,
                                        surfaceColor = Color(0xFF141820),
                                        testTag = "shorts_comments_loading_indicator"
                                    )
                                }
                            } else if (reelComments.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "لا توجد تعليقات بعد. كن أول من يعلّق!",
                                        color = YouTubeTextSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            } else {
                                val revealedCommentsCount = com.example.ui.components.rememberProgressiveVisibleCount(
                                    totalCount = reelComments.size,
                                    resetKey = commentReel.id
                                )
                                val progressiveComments = remember(reelComments, revealedCommentsCount) {
                                    reelComments.take(revealedCommentsCount)
                                }
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(240.dp)
                                        .padding(vertical = 8.dp)
                                ) {
                                    itemsIndexed(progressiveComments, key = { idx, it -> "${it.id}_$idx" }) { _, comment ->
                                        com.example.ui.components.ProgressiveRevealBox {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            if (!comment.authorAvatarUrl.isNullOrBlank()) {
                                                val sizedCommentAvatar = AppCacheManager.rememberSizedImageModel(
                                                    rawUrl = comment.authorAvatarUrl,
                                                    widthDp = 36,
                                                    heightDp = 36,
                                                    compactCard = true
                                                )
                                                AsyncImage(
                                                    model = sizedCommentAvatar ?: comment.authorAvatarUrl,
                                                    contentDescription = comment.authorName,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFF333333)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = comment.authorName.take(1),
                                                        color = SkyBlueLight,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                val meta = buildString {
                                                    append(comment.authorName)
                                                    append(" • ")
                                                    append(comment.timeAgo)
                                                    if (comment.likesCountText.isNotBlank()) {
                                                        append(" • ❤️ ")
                                                        append(comment.likesCountText)
                                                    }
                                                }
                                                Text(
                                                    text = meta,
                                                    color = YouTubeTextSecondary,
                                                    fontSize = 11.sp
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = comment.text,
                                                    color = Color.White,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newCommentText,
                                    onValueChange = { newCommentText = it },
                                    placeholder = { Text("أضف تعليقك...", color = YouTubeTextSecondary, fontSize = 12.sp) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(24.dp),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = SkyBlue,
                                        unfocusedBorderColor = Color(0xFF444444),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedContainerColor = Color(0xFF222222),
                                        unfocusedContainerColor = Color(0xFF1E1E1E)
                                    )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = {
                                        if (newCommentText.isNotBlank()) {
                                            onAddComment(commentReel.id, newCommentText)
                                            newCommentText = ""
                                        }
                                    },
                                    enabled = newCommentText.isNotBlank()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Send,
                                        contentDescription = "إرسال",
                                        tint = if (newCommentText.isNotBlank()) SkyBlueLight else Color.Gray,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3-Dots Shorts Options Bottom Sheet: Play, Download, Most Listened Moment, Auto-Scroll
                activeOptionsReel?.let { optReel ->
                    ModalBottomSheet(
                        onDismissRequest = { activeOptionsReel = null },
                        sheetState = bottomSheetState,
                        containerColor = YouTubeSurface,
                        dragHandle = {
                            Box(
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .size(36.dp, 4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.Gray)
                            )
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .navigationBarsPadding()
                                .testTag("shorts_options_sheet_${optReel.id}"),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "خيارات المقطع",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                            )
                            HorizontalDivider(color = Color(0xFF333333))
                            Spacer(modifier = Modifier.height(4.dp))

                            // 1. Play inside full internal video player
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        controlsInteractionTick++
                                        val resumePosMs = reelExoPlayer.currentPosition
                                            .takeIf { it > 0L }
                                            ?: reelPositionMs.coerceAtLeast(0L)
                                        isUserPaused = true
                                        reelExoPlayer.playWhenReady = false
                                        reelExoPlayer.pause()
                                        activeOptionsReel = null
                                        onPlayInInternalPlayer(optReel, resumePosMs)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .testTag("reel_play_in_player_button_${optReel.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = SkyBlueLight,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "تشغيل",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            // 2. Download (hidden for local device Reels)
                            val isLocalOptReel = optReel.id.startsWith("local_") ||
                                (optReel.youtubeVideoId.isBlank() && (
                                    AppCacheManager.isLocalMediaUri(optReel.resolvedStreamUrl) ||
                                        AppCacheManager.isLocalMediaUri(optReel.sourceUrl)
                                    ))
                            if (!isLocalOptReel) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = {
                                                controlsInteractionTick++
                                                activeOptionsReel = null
                                                if (currentShortsDlRemembered) {
                                                    val lockedH = currentShortsDlHeightPx.takeIf { it >= 144 }
                                                        ?: currentShortsDlQuality.maxHeightPx.takeIf { currentShortsDlQuality != PreferredQuality.AUTO }
                                                    onDownloadReelWithQuality(optReel, currentShortsDlQuality, lockedH)
                                                } else {
                                                    downloadQualityPickerReel = optReel
                                                }
                                            },
                                            onLongClick = {
                                                controlsInteractionTick++
                                                activeOptionsReel = null
                                                downloadQualityPickerReel = optReel
                                            }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                        .testTag("shorts_option_download_${optReel.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null,
                                            tint = if (currentShortsDlRemembered) SkyBlueLight else Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = "تنزيل",
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = if (currentShortsDlRemembered) {
                                                    "مباشرة • اضغط مطولاً لتغيير الجودة"
                                                } else {
                                                    "اضغط لاختيار جودة التنزيل"
                                                },
                                                color = Color.White.copy(alpha = 0.62f),
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }
                                    if (currentShortsDlRemembered) {
                                        val savedH = currentShortsDlHeightPx.takeIf { it >= 144 } ?: currentShortsDlQuality.maxHeightPx
                                        Text(
                                            text = MediaStreamResolver.formatShortQualityBadge(savedH),
                                            color = SkyBlueLight,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // 2b. Video Quality (only shows real existing resolutions for this Short)
                            val activeShortBadge = run {
                                val h = reelSelectedHeightPx ?: reelActualHeightPx ?: reelQuality.maxHeightPx
                                val badge = MediaStreamResolver.formatShortQualityBadge(h)
                                if (reelSelectedHeightPx == null && reelQuality == PreferredQuality.AUTO && reelAvailableQualityHeights.size > 1) {
                                    if (reelActualHeightPx != null) "تلقائي • $badge" else "تلقائي"
                                } else {
                                    badge
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        controlsInteractionTick++
                                        activeOptionsReel = null
                                        showReelQualityDialog = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .testTag("shorts_option_quality_${optReel.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.HighQuality,
                                        contentDescription = null,
                                        tint = YouTubeGold,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "جودة الفيديو",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = activeShortBadge,
                                    color = YouTubeGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // 3. Most Listened / Most Replayed Moment (ON/OFF Toggle matching Auto-Scroll)
                            val applyMostReplayedToggle: (Boolean) -> Unit = { enabled ->
                                controlsInteractionTick++
                                mostReplayedEnabled = enabled
                                onMostReplayedModeChange(enabled)
                                if (enabled) {
                                    coroutineScope.launch {
                                        val knownMs = mostReplayedPositionMs
                                            ?: optReel.youtubeVideoId.takeIf { it.isNotBlank() }?.let { vid ->
                                                runCatching { MediaStreamResolver.fetchVideoHeatmapData(vid) }.getOrNull()
                                                    ?.also { data ->
                                                        mostReplayedPositionMs = data.peakPositionMs
                                                        if (data.normalizedIntensities.isNotEmpty()) {
                                                            reelHeatmapIntensities = data.normalizedIntensities
                                                        }
                                                    }?.peakPositionMs
                                            }
                                        val durMs = reelExoPlayer.duration
                                            .takeIf { it > 0L && it != C.TIME_UNSET }
                                            ?: reelDurationMs
                                        val targetMs = computeMostReplayedSeekMs(knownMs, durMs)
                                        mostReplayedAppliedForReelId = optReel.id
                                        if (targetMs > 0L) {
                                            reelExoPlayer.seekTo(targetMs)
                                            reelPositionMs = targetMs
                                        }
                                        reelExoPlayer.playWhenReady = true
                                        reelExoPlayer.play()
                                        isUserPaused = false
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { applyMostReplayedToggle(!mostReplayedEnabled) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("shorts_most_replayed_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Whatshot,
                                        contentDescription = null,
                                        tint = if (mostReplayedEnabled) Color(0xFFFFB74D) else Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "اللحظة الأكثر استماعاً",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Switch(
                                    checked = mostReplayedEnabled,
                                    onCheckedChange = applyMostReplayedToggle,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = Color(0xFFFF9800)
                                    ),
                                    modifier = Modifier.testTag("shorts_most_replayed_switch")
                                )
                            }

                            // 4. Repeat Same Video on End
                            val applyRepeatSameVideoToggle: (Boolean) -> Unit = { enabled ->
                                controlsInteractionTick++
                                repeatSameVideoEnabled = enabled
                                if (enabled && autoScrollEnabled) {
                                    autoScrollEnabled = false
                                }
                                onRepeatSameVideoChange(enabled)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { applyRepeatSameVideoToggle(!repeatSameVideoEnabled) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("shorts_repeat_video_toggle"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (repeatSameVideoEnabled) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                        contentDescription = null,
                                        tint = if (repeatSameVideoEnabled) SkyBlueLight else Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "تكرار نفس الفيديو عند الانتهاء",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Switch(
                                    checked = repeatSameVideoEnabled,
                                    onCheckedChange = applyRepeatSameVideoToggle,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = SkyBlue
                                    ),
                                    modifier = Modifier.testTag("shorts_repeat_video_switch")
                                )
                            }

                            // 5. Auto-Scroll
                            if (showAutoScrollButton) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            controlsInteractionTick++
                                            val nextAutoScroll = !autoScrollEnabled
                                            autoScrollEnabled = nextAutoScroll
                                            if (nextAutoScroll && repeatSameVideoEnabled) {
                                                repeatSameVideoEnabled = false
                                            }
                                            onAutoScrollChange(nextAutoScroll)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("shorts_auto_scroll_toggle"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Autorenew,
                                            contentDescription = null,
                                            tint = if (autoScrollEnabled) SkyBlueLight else Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "تمرير تلقائي",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Switch(
                                        checked = autoScrollEnabled,
                                        onCheckedChange = { enabled ->
                                            controlsInteractionTick++
                                            autoScrollEnabled = enabled
                                            if (enabled && repeatSameVideoEnabled) {
                                                repeatSameVideoEnabled = false
                                            }
                                            onAutoScrollChange(enabled)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = SkyBlue
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }
                }

                LaunchedEffect(showReelQualityDialog, currentSettledReelId) {
                    if (!showReelQualityDialog) return@LaunchedEffect
                    val targetReelId = currentSettledReelId
                    val src = currentReelSourceUrl
                    val vid = currentReelVideoId.ifBlank { MediaStreamResolver.extractYouTubeId(src) }
                    if (targetReelId.isBlank() || AppCacheManager.isLocalMediaUri(src)) return@LaunchedEffect
                    if (src.isBlank() && vid.isBlank()) return@LaunchedEffect
                    if (reelAvailableQualityHeights.size >= 6) return@LaunchedEffect
                    isDiscoveringReelQualities = true
                    try {
                        val fullHeights = runCatching {
                            MediaStreamResolver.fetchFullAvailableQualities(
                                sourceUrl = src,
                                videoIdHint = vid,
                                forceRefresh = reelAvailableQualityHeights.size < 4
                            )
                        }.getOrDefault(emptyList())
                        if (currentSettledReelId == targetReelId && fullHeights.isNotEmpty()) {
                            reelAvailableQualityHeights = (reelAvailableQualityHeights + fullHeights)
                                .filter { it >= 144 }
                                .distinct()
                                .sortedDescending()
                        }
                    } finally {
                        if (currentSettledReelId == targetReelId) {
                            isDiscoveringReelQualities = false
                        }
                    }
                }

                // Dedicated Shorts Download Quality Picker (independent from Video Player quality, with one-tap "تذكّر ذلك")
                downloadQualityPickerReel?.let { dlReel ->
                    var rememberSelection by remember(dlReel.id, currentShortsDlRemembered) {
                        mutableStateOf(currentShortsDlRemembered)
                    }
                    var availableDownloadTiers by remember(dlReel.id) {
                        mutableStateOf<List<com.example.data.remote.AvailableDownloadQuality>>(emptyList())
                    }
                    var isLoadingDlTiers by remember(dlReel.id) {
                        mutableStateOf(dlReel.youtubeVideoId.isNotBlank() || dlReel.sourceUrl.isNotBlank())
                    }
                    LaunchedEffect(dlReel.id) {
                        if (dlReel.youtubeVideoId.isNotBlank() || dlReel.sourceUrl.isNotBlank()) {
                            isLoadingDlTiers = true
                            val probed = runCatching {
                                MediaStreamResolver.fetchAvailableDownloadQualities(
                                    sourceUrl = dlReel.sourceUrl,
                                    videoIdHint = dlReel.youtubeVideoId
                                )
                            }.getOrDefault(emptyList())
                            availableDownloadTiers = probed
                            isLoadingDlTiers = false
                        }
                    }
                    val displayTiers = remember(availableDownloadTiers) {
                        if (availableDownloadTiers.isNotEmpty()) {
                            availableDownloadTiers
                        } else {
                            PreferredQuality.downloadTiersDescending.map { q ->
                                com.example.data.remote.AvailableDownloadQuality(
                                    heightPx = q.maxHeightPx,
                                    maxFps = 0,
                                    quality = q
                                )
                            }
                        }
                    }
                    val activeSelectedH = currentShortsDlHeightPx.takeIf { it >= 144 } ?: currentShortsDlQuality.maxHeightPx

                    ModalBottomSheet(
                        onDismissRequest = { downloadQualityPickerReel = null },
                        sheetState = bottomSheetState,
                        containerColor = YouTubeSurface,
                        dragHandle = {
                            Box(
                                modifier = Modifier
                                    .padding(vertical = 8.dp)
                                    .size(36.dp, 4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.Gray)
                            )
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .navigationBarsPadding()
                                .verticalScroll(rememberScrollState())
                                .testTag("shorts_download_quality_sheet"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "جودة تنزيل الشورتز",
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "مستقلة عن جودة مشغل الفيديو • أعلى إطارات متاحة تلقائياً",
                                        color = Color.White.copy(alpha = 0.65f),
                                        fontSize = 11.sp
                                    )
                                }
                                if (isLoadingDlTiers) {
                                    CircularProgressIndicator(
                                        color = SkyBlueLight,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // One-tap "تذكّر ذلك" button (saves immediately and applies on tap)
                            Surface(
                                onClick = {
                                    val nextRemember = !rememberSelection
                                    rememberSelection = nextRemember
                                    currentShortsDlRemembered = nextRemember
                                    onUpdateShortsDownloadQuality(
                                        currentShortsDlQuality,
                                        currentShortsDlHeightPx,
                                        nextRemember
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (rememberSelection) SkyBlue.copy(alpha = 0.22f) else Color(0xFF222222),
                                border = BorderStroke(
                                    1.dp,
                                    if (rememberSelection) SkyBlueLight else Color.White.copy(alpha = 0.20f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("shorts_download_remember_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "تذكّر ذلك",
                                            color = if (rememberSelection) SkyBlueLight else Color.White,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = if (rememberSelection) {
                                                "مفعّل — الضغط على زر التنزيل ينزّل مباشرة بهذه الجودة"
                                            } else {
                                                "اضغط لتنزيل الشورتز مباشرة بنفس الجودة في المرات القادمة"
                                            },
                                            color = Color.White.copy(alpha = 0.68f),
                                            fontSize = 10.5.sp
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(if (rememberSelection) SkyBlueLight else Color.Transparent)
                                            .border(
                                                1.5.dp,
                                                if (rememberSelection) SkyBlueLight else Color.White.copy(alpha = 0.45f),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (rememberSelection) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "مفعّل",
                                                tint = Color.Black,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = Color(0xFF333333))

                            displayTiers.forEach { tier ->
                                val isSelected = tier.heightPx == activeSelectedH
                                val tierLabel = MediaStreamResolver.formatQualityHeightLabel(tier.heightPx)
                                Surface(
                                    onClick = {
                                        currentShortsDlQuality = tier.quality
                                        currentShortsDlHeightPx = tier.heightPx
                                        currentShortsDlRemembered = rememberSelection
                                        onUpdateShortsDownloadQuality(
                                            tier.quality,
                                            tier.heightPx,
                                            rememberSelection
                                        )
                                        downloadQualityPickerReel = null
                                        onDownloadReelWithQuality(dlReel, tier.quality, tier.heightPx)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) SkyBlue.copy(alpha = 0.20f) else Color(0xFF1A1A1A),
                                    border = BorderStroke(
                                        if (isSelected) 1.2.dp else 0.7.dp,
                                        if (isSelected) SkyBlueLight else Color.White.copy(alpha = 0.12f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("shorts_download_quality_${tier.heightPx}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = tierLabel,
                                            color = if (isSelected) SkyBlueLight else Color.White,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isSelected) SkyBlueLight.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f)
                                            ) {
                                                Text(
                                                    text = tier.displayBadge,
                                                    color = if (isSelected) SkyBlueLight else Color.White.copy(alpha = 0.85f),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Default.Download,
                                                contentDescription = null,
                                                tint = if (isSelected) SkyBlueLight else Color.White.copy(alpha = 0.7f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }

                if (showReelQualityDialog) {
                    val realReelHeights = reelAvailableQualityHeights.filter { it >= 144 }.distinct().sortedDescending()
                    val isAutoShort = reelSelectedHeightPx == null && reelQuality == PreferredQuality.AUTO && realReelHeights.size > 1
                    val effectiveShortH = reelSelectedHeightPx ?: reelActualHeightPx ?: reelQuality.maxHeightPx
                    val switchShortQuality: (Int?, PreferredQuality) -> Unit = { heightPx, mappedQ ->
                        val activeUri = reelExoPlayer.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
                        val isLocal = AppCacheManager.isLocalMediaUri(activeUri) || AppCacheManager.isLocalMediaUri(currentReelSourceUrl)
                        val isHls = activeUri.isNotBlank() && MediaStreamResolver.isHlsStreamUrl(activeUri)
                        val prevH = reelActualHeightPx
                        val persistedH = if (mappedQ == PreferredQuality.AUTO) null else (heightPx ?: mappedQ.maxHeightPx)
                        reelSelectedHeightPx = persistedH
                        reelQuality = mappedQ
                        autoLowestStartForReelId = if (mappedQ == PreferredQuality.AUTO && persistedH == null) currentSettledReelId else null
                        onQualitySelectionChanged(mappedQ, persistedH)
                        showReelQualityDialog = false

                        val effectiveShortTargetH = if (mappedQ == PreferredQuality.AUTO) {
                            null
                        } else if (persistedH != null && realReelHeights.isNotEmpty()) {
                            MediaStreamResolver.selectNearestAvailableHeight(realReelHeights, persistedH) ?: persistedH
                        } else {
                            persistedH
                        }

                        val activeReelTrackHeights = MainViewModel.extractExoPlayerVideoTrackInfo(reelExoPlayer.currentTracks).first
                        val hlsContainsRequestedHeight = isHls && (
                            effectiveShortTargetH == null ||
                                activeReelTrackHeights.isEmpty() ||
                                activeReelTrackHeights.contains(effectiveShortTargetH)
                            )

                        if (isLocal) {
                            applyReelQualityTrackParameters(mappedQ, effectiveShortTargetH)
                        } else if (hlsContainsRequestedHeight) {
                            // Gradual track ramp for HLS without stopping playback
                            if (prevH != null && effectiveShortTargetH != null && prevH != effectiveShortTargetH) {
                                val sortedAsc = realReelHeights.sorted()
                                val steps = if (effectiveShortTargetH > prevH) {
                                    sortedAsc.filter { it in (prevH + 1)..effectiveShortTargetH }
                                } else {
                                    sortedAsc.filter { it in effectiveShortTargetH until prevH }.sortedDescending()
                                }
                                if (steps.size > 1) {
                                    val targetReelSnapshot = currentSettledReelId
                                    coroutineScope.launch {
                                        steps.forEachIndexed { idx, stepH ->
                                            if (currentSettledReelId != targetReelSnapshot) return@launch
                                            applyReelQualityTrackParameters(MainViewModel.preferredQualityForHeight(stepH), stepH)
                                            if (idx < steps.lastIndex) delay(700L)
                                        }
                                    }
                                } else {
                                    applyReelQualityTrackParameters(mappedQ, effectiveShortTargetH)
                                }
                            } else {
                                applyReelQualityTrackParameters(
                                    quality = mappedQ,
                                    targetHeightPx = effectiveShortTargetH,
                                    startFromLowestIfAuto = mappedQ == PreferredQuality.AUTO && persistedH == null
                                )
                            }
                        } else {
                            // Keep current Short playing continuously while resolving & verifying the new quality in background
                            applyReelQualityTrackParameters(
                                quality = mappedQ,
                                targetHeightPx = effectiveShortTargetH,
                                startFromLowestIfAuto = mappedQ == PreferredQuality.AUTO && persistedH == null
                            )
                            val targetReelSnapshot = currentSettledReelId
                            val srcSnapshot = currentReelSourceUrl
                            val vidSnapshot = currentReelVideoId
                            coroutineScope.launch {
                                val normalizedSrc = MediaStreamResolver.normalizePlayableSourceUrl(srcSnapshot, vidSnapshot)
                                var candidateResolved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    kotlinx.coroutines.withTimeoutOrNull(6_500L) {
                                        MediaStreamResolver.resolvePlayableStream(
                                            sourceUrl = normalizedSrc,
                                            videoIdHint = vidSnapshot,
                                            preferredQuality = mappedQ,
                                            bypassCache = false,
                                            verifyNetworkStream = true,
                                            requireVideoTrack = true,
                                            targetHeightPx = effectiveShortTargetH
                                        )
                                    }
                                }
                                val firstValid = candidateResolved != null &&
                                    !candidateResolved.streamUrl.isNullOrBlank() &&
                                    MediaStreamResolver.isDirectMediaUri(candidateResolved.streamUrl) &&
                                    !MediaStreamResolver.isStreamUrlExpired(candidateResolved.streamUrl)
                                val firstMatched = firstValid && (
                                    effectiveShortTargetH == null ||
                                        candidateResolved?.actualHeightPx == effectiveShortTargetH ||
                                        MediaStreamResolver.isHlsStreamUrl(candidateResolved?.streamUrl.orEmpty())
                                    )
                                if (!firstMatched) {
                                    val fresh = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        kotlinx.coroutines.withTimeoutOrNull(6_500L) {
                                            MediaStreamResolver.resolvePlayableStream(
                                                sourceUrl = normalizedSrc,
                                                videoIdHint = vidSnapshot,
                                                preferredQuality = mappedQ,
                                                bypassCache = true,
                                                verifyNetworkStream = true,
                                                requireVideoTrack = true,
                                                targetHeightPx = effectiveShortTargetH
                                            )
                                        }
                                    }
                                    if (fresh != null && !fresh.streamUrl.isNullOrBlank() &&
                                        MediaStreamResolver.isDirectMediaUri(fresh.streamUrl) &&
                                        !MediaStreamResolver.isStreamUrlExpired(fresh.streamUrl)
                                    ) {
                                        candidateResolved = fresh
                                    }
                                }
                                val resolved = candidateResolved ?: return@launch
                                val nextUrl = resolved.streamUrl?.takeIf {
                                    MediaStreamResolver.isDirectMediaUri(it) && !MediaStreamResolver.isStreamUrlExpired(it)
                                } ?: return@launch
                                if (currentSettledReelId != targetReelSnapshot) return@launch
                                if (nextUrl == activeUri) return@launch

                                val preWarmPos = reelExoPlayer.currentPosition.coerceAtLeast(0L)
                                val preWarmDur = reelExoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: reelDurationMs
                                if (currentSettledReelId != targetReelSnapshot) return@launch

                                PlaybackHeaderRegistry.registerHeaders(nextUrl, resolved.requestHeaders)
                                resolved.pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                                    PlaybackHeaderRegistry.registerHeaders(audioUrl, resolved.requestHeaders)
                                }
                                PairedAudioRegistry.register(nextUrl, resolved.pairedAudioUrl)

                                var switchedPlayUri = nextUrl
                                val switchMediaKey = vidSnapshot.ifBlank { srcSnapshot }
                                val switchCacheHeight = resolved.actualHeightPx.takeIf { it >= 144 } ?: effectiveShortTargetH ?: 0
                                if (switchMediaKey.isNotBlank() && SessionVideoCacheManager.isCacheableDirectStream(nextUrl)) {
                                    SessionVideoCacheManager.registerStreamQualityKey(nextUrl, switchMediaKey, switchCacheHeight, isAudio = false)
                                    SessionVideoCacheManager.registerStreamQualityKey(resolved.pairedAudioUrl, switchMediaKey, switchCacheHeight, isAudio = true)
                                    val fastCachedSwitch = SessionVideoCacheManager.startRollingWindowSessionCache(
                                        context = context,
                                        mediaKey = switchMediaKey,
                                        qualityHeightPx = switchCacheHeight,
                                        streamUrl = nextUrl,
                                        pairedAudioUrl = resolved.pairedAudioUrl,
                                        requestHeaders = resolved.requestHeaders,
                                        startPositionMs = preWarmPos,
                                        durationMs = preWarmDur,
                                        aheadWindowMs = SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS,
                                        fastWaitMs = 0L,
                                        requestedQualityHeightPx = persistedH ?: effectiveShortTargetH ?: switchCacheHeight,
                                        prioritizeForFastStart = true,
                                        deferWriterUntilPlaybackReady = false,
                                        allowHotSwapFullDownload = false
                                    )
                                    if (fastCachedSwitch != null) {
                                        switchedPlayUri = fastCachedSwitch.videoUri
                                        PairedAudioRegistry.register(fastCachedSwitch.videoUri, fastCachedSwitch.pairedAudioUri)
                                        reelBufferedFraction = 1f
                                        isReelCachingAhead = false
                                    }
                                }
                                if (currentSettledReelId != targetReelSnapshot) return@launch

                                val livePosMs = reelExoPlayer.currentPosition.coerceAtLeast(0L)
                                val wasPlaying = reelExoPlayer.playWhenReady || reelExoPlayer.isPlaying
                                val itemBuilder = MediaItem.Builder().setUri(switchedPlayUri)
                                if (!AppCacheManager.isLocalMediaUri(switchedPlayUri) && MediaStreamResolver.isHlsStreamUrl(switchedPlayUri)) {
                                    itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                                }
                                if (resolved.actualHeightPx >= 144) {
                                    reelActualHeightPx = resolved.actualHeightPx
                                }
                                reelExoPlayer.setMediaItem(itemBuilder.build(), livePosMs)
                                reelExoPlayer.prepare()
                                reelExoPlayer.playWhenReady = wasPlaying
                                if (wasPlaying) reelExoPlayer.play()
                            }
                        }
                    }
                    AlertDialog(
                        onDismissRequest = { showReelQualityDialog = false },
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
                                if (isDiscoveringReelQualities) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .testTag("shorts_quality_discovery_spinner"),
                                        color = YouTubeGold,
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                        },
                        text = {
                            Column(
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isDiscoveringReelQualities) {
                                    Text(
                                        text = "جارٍ فحص وإضافة الجودات المتوفرة...",
                                        color = YouTubeGold,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .padding(bottom = 2.dp)
                                            .testTag("shorts_quality_discovery_status")
                                    )
                                }
                                if (realReelHeights.isNotEmpty()) {
                                    if (realReelHeights.size > 1) {
                                        val autoLabel = if (isAutoShort && reelActualHeightPx != null) {
                                            "تلقائي حسب الشبكة (${reelActualHeightPx}p)"
                                        } else {
                                            PreferredQuality.AUTO.titleArabic
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isAutoShort) YouTubeRed.copy(alpha = 0.2f) else YouTubeSurfaceVariant)
                                                .border(
                                                    width = if (isAutoShort) 1.dp else 0.dp,
                                                    color = if (isAutoShort) YouTubeRed else Color.Transparent,
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable { switchShortQuality(null, PreferredQuality.AUTO) }
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                                .testTag("shorts_quality_option_auto"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = autoLabel,
                                                color = if (isAutoShort) Color.White else YouTubeTextSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = if (isAutoShort) FontWeight.Bold else FontWeight.Normal
                                            )
                                            if (isAutoShort) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = YouTubeRed,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    } else if (!isDiscoveringReelQualities) {
                                        Text(
                                            text = "الدقة الوحيدة المتوفرة لهذا الفيديو",
                                            color = YouTubeGold,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(bottom = 2.dp)
                                        )
                                    }

                                    realReelHeights.forEach { heightPx ->
                                        val isCurrent = if (realReelHeights.size == 1) true else !isAutoShort && effectiveShortH == heightPx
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
                                                    switchShortQuality(
                                                        heightPx,
                                                        MainViewModel.preferredQualityForHeight(heightPx)
                                                    )
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                                .testTag("shorts_quality_option_${heightPx}p"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = MediaStreamResolver.formatQualityHeightLabel(heightPx),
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
                                        val isCurrent = reelQuality == q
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
                                                    val targetH = if (q == PreferredQuality.AUTO) null else q.maxHeightPx
                                                    switchShortQuality(targetH, q)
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
                            TextButton(onClick = { showReelQualityDialog = false }) {
                                Text("إغلاق", color = YouTubeGold)
                            }
                        }
                    )
                }
            }
        }
    }
}

internal fun computeMostReplayedSeekMs(knownMs: Long?, durationMs: Long): Long {
    return when {
        knownMs != null && durationMs > 0L -> knownMs.coerceIn(0L, (durationMs - 1000L).coerceAtLeast(0L))
        knownMs != null -> knownMs.coerceAtLeast(0L)
        durationMs > 0L -> (durationMs * 0.35f).toLong().coerceIn(0L, (durationMs - 1000L).coerceAtLeast(0L))
        else -> 0L
    }
}

@Composable
private fun ShortsSimpleWhiteProgressBar(
    progress: Float,
    canSeek: Boolean,
    isSeeking: Boolean,
    onSeekStart: (Float) -> Unit,
    onSeekChange: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    onSeekCancel: () -> Unit,
    modifier: Modifier = Modifier,
    bufferedFraction: Float = 0f,
    isCachingAhead: Boolean = false
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val clampedBuffered = bufferedFraction.coerceIn(clampedProgress, 1f)
    var barWidthPx by remember { mutableIntStateOf(1) }
    var dragFraction by remember { mutableFloatStateOf(clampedProgress) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = modifier
                .height(24.dp)
                .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                .semantics {
                    contentDescription = "شريط التقدم"
                    progressBarRangeInfo = ProgressBarRangeInfo(clampedProgress, 0f..1f)
                }
                .pointerInput(canSeek, barWidthPx) {
                    if (!canSeek) return@pointerInput
                    detectTapGestures { offset ->
                        val fraction = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                        onSeekStart(fraction)
                        onSeekCommit(fraction)
                    }
                }
                .pointerInput(canSeek, barWidthPx) {
                    if (!canSeek) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragFraction = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            onSeekStart(dragFraction)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            onSeekChange(dragFraction)
                        },
                        onDragEnd = {
                            onSeekCommit(dragFraction)
                        },
                        onDragCancel = {
                            onSeekCancel()
                        }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter)
                    .semantics {
                        contentDescription = "شريط تقدم التخزين المؤقت للتشغيل"
                        progressBarRangeInfo = ProgressBarRangeInfo(clampedBuffered, 0f..1f)
                    }
                    .testTag("shorts_cache_progress_bar")
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackY = size.height / 2f + 1.5.dp.toPx()
                val strokeWidth = if (isSeeking) 4.dp.toPx() else 2.8.dp.toPx()
                val activeX = (clampedProgress * size.width).coerceIn(0f, size.width)
                val bufferedX = (clampedBuffered * size.width).coerceIn(activeX, size.width)

                // 1. Base unbuffered track
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(0f, trackY),
                    end = Offset(size.width, trackY),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )

                // 2. Temporary playback cache progress overlaid on the track
                if (bufferedX > 0f) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.56f),
                        start = Offset(0f, trackY),
                        end = Offset(bufferedX, trackY),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                }

                // 3. Dedicated sliding ahead-cache ribbon directly above the Shorts progress bar
                if (bufferedX > activeX + 1f) {
                    val ribbonY = (trackY - strokeWidth * 1.15f).coerceAtLeast(1.5.dp.toPx())
                    val ribbonStroke = if (isSeeking) 2.2.dp.toPx() else 1.8.dp.toPx()
                    drawLine(
                        color = if (isCachingAhead) SkyBlueLight else SkyBlueLight.copy(alpha = 0.82f),
                        start = Offset(activeX, ribbonY),
                        end = Offset(bufferedX, ribbonY),
                        strokeWidth = ribbonStroke,
                        cap = StrokeCap.Round
                    )
                    if (isCachingAhead) {
                        drawCircle(
                            color = Color(0xFFE1F5FE),
                            radius = 2.3.dp.toPx(),
                            center = Offset(bufferedX, ribbonY)
                        )
                    }
                }

                // 4. Played white progress segment
                if (activeX > 0f) {
                    drawLine(
                        color = Color.White,
                        start = Offset(0f, trackY),
                        end = Offset(activeX, trackY),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

