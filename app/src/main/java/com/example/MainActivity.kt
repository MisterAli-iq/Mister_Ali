package com.example

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.bluetooth.BluetoothAdapter
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import com.example.data.DownloadEngineManager
import com.example.data.firebase.configureAppCheck
import com.example.media.RahmaPlaybackService
import com.example.model.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.example.model.ArtistMode
import com.example.addons.AddonLauncher
import com.example.addons.AppAddonId
import com.example.addons.MediaTargetItem
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import com.example.model.PreferredQuality
import com.example.model.RahmaReel
import com.example.model.Song
import com.example.model.SongCategory
import com.example.ui.addons.AddonsStoreScreen
import com.example.ui.addons.MediaInfoDetailDialog
import com.example.ui.addons.MoveFolderDialog
import com.example.montage.MontageBitmapAndExportEngine
import com.example.ui.components.AppLockOverlay
import com.example.ui.components.BatchPlaylistDownloadDialog
import com.example.ui.components.BluetoothAudioDialog
import com.example.ui.components.CarModeOverlay
import com.example.ui.components.CollapsibleBottomChrome
import com.example.ui.components.CollapsibleTopChrome
import com.example.ui.components.DownloadDialog
import com.example.ui.components.FeatureHintBanner
import com.example.ui.components.LocalMediaHub
import com.example.data.cache.AppCacheManager
import com.example.data.cache.SessionCacheCleanupService
import com.example.data.cache.SessionVideoCacheManager
import com.example.ui.components.MiniPlayer
import com.example.ui.components.NativeMediaPlayerView
import com.example.ui.components.NotificationsPopupDialog
import com.example.ui.components.PublisherAvatar
import com.example.ui.components.SubscriptionsPopupDialog
import com.example.ui.components.TopBarActionPreferences
import com.example.ui.components.UsageHintType
import com.example.ui.components.YouTubePlayer
import com.example.ui.components.YouTubeTopBar
import com.example.ui.components.rememberSmoothScrollChromeNestedConnection
import com.example.ui.components.rememberSmoothScrollChromeState
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.ChannelScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.FavoritesPopupDialog
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PlaylistsPopupDialog
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.viewmodel.PortraitVideoSource
import com.example.ui.screens.SearchResultsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.screens.requestYouTubeOAuthAuthorization
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.RahmaRiadTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed
import com.example.prayer.PrayerAudioAndAlarmController
import com.example.ui.components.PrayerTimeOverlay
import com.example.ui.screens.PrayerTimesScreen
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ScreenTab
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val isInPipModeState = mutableStateOf(false)
    private var pipReceiverRegistered = false

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_PLAY_PAUSE -> viewModel.togglePlayPause()
                ACTION_PIP_PREV -> viewModel.playPreviousSong()
                ACTION_PIP_NEXT -> viewModel.playNextSong()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appCheckIntentSnapshot = intent?.let { Intent(it) }
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { configureAppCheck(applicationContext, appCheckIntentSnapshot) }
        }
        registerPipReceiverSafely()
        enableEdgeToEdge()
        runCatching { handleIncomingShareIntent(intent) }
        setContent {
            val isInPipMode by isInPipModeState
            val themeConfig by remember(viewModel) {
                viewModel.uiState
                    .map { Triple(it.settings.themeMode, it.settings.accentColor, it.settings.activeArtistMode) }
                    .distinctUntilChanged()
            }.collectAsState(
                initial = Triple(
                    viewModel.uiState.value.settings.themeMode,
                    viewModel.uiState.value.settings.accentColor,
                    viewModel.uiState.value.settings.activeArtistMode
                )
            )

            // Keep PiP RemoteActions synced for manual PiP entry while keeping auto-PiP strictly disabled
            LaunchedEffect(viewModel) {
                var hasConfiguredPipOnce = false
                viewModel.playerState
                    .map { ps -> ps.isPlaying || ps.playWhenReady }
                    .distinctUntilChanged()
                    .collect { isPlaying ->
                        // Skip unnecessary WMS setPictureInPictureParams IPC during cold-launch
                        // SurfaceSyncGroup setup when no video is playing yet.
                        if (!hasConfiguredPipOnce && !isPlaying) {
                            return@collect
                        }
                        hasConfiguredPipOnce = true
                        updatePipParamsSafely(
                            isPlaying = isPlaying,
                            canAutoEnter = false
                        )
                    }
            }

            // Apply high display refresh rate (90/120/144Hz) for ultra-smooth scrolling & animations
            LaunchedEffect(viewModel) {
                viewModel.uiState
                    .map { it.settings.highRefreshRateUiEnabled to it.settings.videoFrameRatePreference }
                    .distinctUntilChanged()
                    .collect { (enabled, fpsPref) ->
                        applyPreferredDisplayRefreshRate(enabled, fpsPref.maxFps)
                    }
            }

            RahmaRiadTheme(
                themeMode = themeConfig.first,
                accentColor = themeConfig.second,
                artistMode = themeConfig.third
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    RahmaRiadApp(
                        viewModel = viewModel,
                        isInPipMode = isInPipMode,
                        onRequestEnterPip = { enterPlayerPipMode(manualTrigger = true) }
                    )
                }
            }
        }
        // Start cleanup sentinel service right after the first frame commits so onCreate stays instant
        window?.decorView?.post {
            if (!isFinishing && !isDestroyed) {
                runCatching { startService(Intent(this, SessionCacheCleanupService::class.java)) }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // PiP is strictly manual-only: never enter Picture-in-Picture automatically on app exit.
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
    }

    fun enterPlayerPipMode(manualTrigger: Boolean) {
        if (!manualTrigger) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            viewModel.showSnackbar("النافذة العائمة تتطلب Android 8.0 أو أحدث")
            return
        }
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            viewModel.showSnackbar("هذا الجهاز لا يدعم وضع النافذة العائمة (PiP)")
            return
        }
        val ps = viewModel.playerState.value
        if (ps.currentSong == null) {
            viewModel.showSnackbar("شغّل فيديو أولاً لتفعيل النافذة العائمة")
            return
        }
        val params = buildPipParams(
            isPlaying = ps.isPlaying || ps.playWhenReady,
            canAutoEnter = false
        ) ?: return
        runCatching {
            enterPictureInPictureMode(params)
        }.onFailure {
            viewModel.showSnackbar("تعذر تفعيل النافذة العائمة حالياً")
        }
    }

    private fun updatePipParamsSafely(isPlaying: Boolean, canAutoEnter: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        val params = buildPipParams(isPlaying = isPlaying, canAutoEnter = false) ?: return
        runCatching { setPictureInPictureParams(params) }
    }

    private fun applyPreferredDisplayRefreshRate(enabled: Boolean, targetFps: Int = 0) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        runCatching {
            val w = window ?: return
            val attrs = w.attributes ?: return
            val targetModeId = if (!enabled) {
                0
            } else {
                val dm = getSystemService(android.hardware.display.DisplayManager::class.java)
                val display = dm?.getDisplay(android.view.Display.DEFAULT_DISPLAY)
                val currentMode = display?.mode
                val modes = display?.supportedModes
                if (currentMode != null && modes != null && modes.isNotEmpty()) {
                    val sameResModes = modes.filter {
                        it.physicalWidth == currentMode.physicalWidth &&
                            it.physicalHeight == currentMode.physicalHeight
                    }
                    val chosen = if (targetFps > 0) {
                        sameResModes
                            .filter { it.refreshRate >= targetFps - 2f }
                            .minByOrNull { it.refreshRate }
                            ?: sameResModes.maxByOrNull { it.refreshRate }
                    } else {
                        sameResModes.maxByOrNull { it.refreshRate }
                    }
                    chosen?.modeId ?: 0
                } else {
                    0
                }
            }
            if (attrs.preferredDisplayModeId != targetModeId) {
                attrs.preferredDisplayModeId = targetModeId
                w.attributes = attrs
            }
        }
    }

    private fun buildPipParams(isPlaying: Boolean, canAutoEnter: Boolean): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val prevIntent = PendingIntent.getBroadcast(
            this,
            101,
            Intent(ACTION_PIP_PREV).setPackage(packageName),
            piFlags
        )
        val playPauseIntent = PendingIntent.getBroadcast(
            this,
            102,
            Intent(ACTION_PIP_PLAY_PAUSE).setPackage(packageName),
            piFlags
        )
        val nextIntent = PendingIntent.getBroadcast(
            this,
            103,
            Intent(ACTION_PIP_NEXT).setPackage(packageName),
            piFlags
        )
        val actions = listOf(
            RemoteAction(
                AndroidIcon.createWithResource(this, android.R.drawable.ic_media_previous),
                "السابق",
                "السابق",
                prevIntent
            ),
            RemoteAction(
                AndroidIcon.createWithResource(
                    this,
                    if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
                ),
                if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                if (isPlaying) "إيقاف مؤقت" else "تشغيل",
                playPauseIntent
            ),
            RemoteAction(
                AndroidIcon.createWithResource(this, android.R.drawable.ic_media_next),
                "التالي",
                "التالي",
                nextIntent
            )
        )
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(actions)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(canAutoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun registerPipReceiverSafely() {
        if (pipReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_PREV)
            addAction(ACTION_PIP_NEXT)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                pipActionReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            pipReceiverRegistered = true
        }
    }

    override fun onPause() {
        runCatching { viewModel.persistPlaybackSessionOnAppBackground() }
        super.onPause()
    }

    override fun onStop() {
        runCatching { viewModel.persistPlaybackSessionOnAppBackground() }
        super.onStop()
        if (isFinishing && !isChangingConfigurations) {
            runCatching { SessionVideoCacheManager.clearAllSessionCache(applicationContext) }
            runCatching { AppCacheManager.clearSessionMediaCache(applicationContext) }
        }
    }

    override fun onDestroy() {
        if (pipReceiverRegistered) {
            runCatching { unregisterReceiver(pipActionReceiver) }
            pipReceiverRegistered = false
        }
        runCatching { viewModel.persistPlaybackSessionOnAppBackground() }
        if (!isChangingConfigurations) {
            runCatching { SessionVideoCacheManager.clearAllSessionCache(applicationContext) }
            runCatching { AppCacheManager.clearSessionMediaCache(applicationContext) }
            runCatching { stopService(Intent(this, SessionCacheCleanupService::class.java)) }
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runCatching { handleIncomingShareIntent(intent) }
    }

    companion object {
        private const val ACTION_PIP_PLAY_PAUSE = "com.example.action.PIP_PLAY_PAUSE"
        private const val ACTION_PIP_PREV = "com.example.action.PIP_PREV"
        private const val ACTION_PIP_NEXT = "com.example.action.PIP_NEXT"
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        val openNowPlaying = intent?.action == RahmaPlaybackService.ACTION_OPEN_NOW_PLAYING_PLAYER ||
            intent?.getBooleanExtra(RahmaPlaybackService.EXTRA_OPEN_NOW_PLAYING_PLAYER, false) == true
        if (openNowPlaying) {
            intent?.removeExtra(RahmaPlaybackService.EXTRA_OPEN_NOW_PLAYING_PLAYER)
            if (intent?.action == RahmaPlaybackService.ACTION_OPEN_NOW_PLAYING_PLAYER) {
                intent.action = null
            }
            viewModel.openCurrentlyPlayingInPlayer()
        }
        val openDownloads = intent?.getBooleanExtra(DownloadEngineManager.EXTRA_OPEN_DOWNLOADS_TAB, false) == true
        if (openDownloads) {
            intent?.removeExtra(DownloadEngineManager.EXTRA_OPEN_DOWNLOADS_TAB)
            viewModel.setLibraryTab(0)
            viewModel.selectTab(ScreenTab.DOWNLOADS)
        }
        val openPlaylists = intent?.getBooleanExtra(ShareReceiverActivity.EXTRA_OPEN_PLAYLISTS_TAB, false) == true
        if (openPlaylists) {
            intent?.removeExtra(ShareReceiverActivity.EXTRA_OPEN_PLAYLISTS_TAB)
            viewModel.selectTab(ScreenTab.PLAYLISTS)
        }
        val openPrayerTimes = intent?.getBooleanExtra(PrayerAudioAndAlarmController.EXTRA_OPEN_PRAYER_TIMES_TAB, false) == true
        if (openPrayerTimes) {
            intent?.removeExtra(PrayerAudioAndAlarmController.EXTRA_OPEN_PRAYER_TIMES_TAB)
            viewModel.selectTab(ScreenTab.PRAYER_TIMES)
        }
        val openMontageStudio = intent?.action == MontageBitmapAndExportEngine.ACTION_OPEN_MONTAGE_STUDIO ||
            intent?.getBooleanExtra(MontageBitmapAndExportEngine.EXTRA_OPEN_MONTAGE_STUDIO, false) == true
        if (openMontageStudio) {
            intent?.removeExtra(MontageBitmapAndExportEngine.EXTRA_OPEN_MONTAGE_STUDIO)
            if (intent?.action == MontageBitmapAndExportEngine.ACTION_OPEN_MONTAGE_STUDIO) {
                intent.action = null
            }
            if (com.example.addons.AppAddonId.PRO_MONTAGE_STUDIO.isComingSoon) {
                viewModel.showSnackbar("ميزة استوديو المونتاج والتصميم قريباً وغير متاحة حالياً")
            } else {
                AddonLauncher.launchMontageStudio(this)
            }
        }
        val shortcutAddonKey = intent?.getStringExtra(AddonLauncher.EXTRA_SHORTCUT_ADDON_KEY)
        if (!shortcutAddonKey.isNullOrBlank()) {
            intent.removeExtra(AddonLauncher.EXTRA_SHORTCUT_ADDON_KEY)
            if (intent.action == AddonLauncher.ACTION_OPEN_ADDON_SHORTCUT) {
                intent.action = null
            }
            com.example.addons.AppAddonId.fromKey(shortcutAddonKey)?.let { targetAddon ->
                if (targetAddon.isComingSoon) {
                    viewModel.showSnackbar("ميزة «${targetAddon.shortTitleArabic}» قريباً وغير متاحة حالياً")
                } else {
                    AddonLauncher.launchAddon(this, targetAddon)
                }
            }
        }
        val playUrl = intent?.getStringExtra(ShareReceiverActivity.EXTRA_PLAY_YOUTUBE_URL)
        if (!playUrl.isNullOrBlank()) {
            val qualityName = intent.getStringExtra(ShareReceiverActivity.EXTRA_SELECTED_QUALITY)
            val quality = PreferredQuality.entries.firstOrNull { it.name == qualityName }
            intent.removeExtra(ShareReceiverActivity.EXTRA_PLAY_YOUTUBE_URL)
            intent.removeExtra(ShareReceiverActivity.EXTRA_SELECTED_QUALITY)
            viewModel.handleIncomingSharedYouTube(playUrl, quality)
        }
    }
}

@Composable
fun RahmaRiadApp(
    viewModel: MainViewModel,
    isInPipMode: Boolean = false,
    onRequestEnterPip: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val activePlayer by viewModel.activePlayer.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // App Lock state: locks on cold launch and when returning from background after >15s (never during PiP)
    var isAppLocked by remember {
        mutableStateOf(uiState.settings.appLockEnabled && uiState.hasAppLockPin)
    }
    var lastBackgroundedAtMs by remember { mutableStateOf(0L) }
    var topBarActions by remember { mutableStateOf(TopBarActionPreferences.load(context)) }

    // Automatic local media rescan on every app entry / resume + App Lock re-lock check
    DisposableEffect(lifecycleOwner, uiState.settings.appLockEnabled, uiState.hasAppLockPin, isInPipMode) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (!isInPipMode) {
                        lastBackgroundedAtMs = System.currentTimeMillis()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onAppResumed()
                    if (uiState.settings.appLockEnabled &&
                        uiState.hasAppLockPin &&
                        !isInPipMode &&
                        lastBackgroundedAtMs > 0L &&
                        System.currentTimeMillis() - lastBackgroundedAtMs > 15_000L
                    ) {
                        isAppLocked = true
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Clean full-bleed Picture-in-Picture floating window UI
    if (isInPipMode) {
        val pipSong = playerState.currentSong
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("pip_floating_video_container"),
            contentAlignment = Alignment.Center
        ) {
            if (pipSong != null) {
                NativeMediaPlayerView(
                    player = activePlayer,
                    isResolvingStream = playerState.isResolvingStream,
                    isBuffering = playerState.isBuffering,
                    errorMessage = playerState.playbackError,
                    recoveryStatusMessage = playerState.recoveryStatusMessage,
                    fallbackEmbedUrl = playerState.fallbackEmbedUrl,
                    useWebFallback = playerState.useWebFallback,
                    snifferTargetUrl = playerState.snifferTargetUrl,
                    thumbnailUrl = pipSong.thumbnailUrl,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        return
    }

    var showBluetoothDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showSubscriptionsDialog by remember { mutableStateOf(false) }
    var showFavoritesDialog by remember { mutableStateOf(false) }
    var showPlaylistsDialog by remember { mutableStateOf(false) }
    var pendingBatchPlaylist by remember { mutableStateOf<Pair<String, List<Song>>?>(null) }
    var mediaInfoTarget by remember { mutableStateOf<MediaTargetItem?>(null) }
    var moveFolderTarget by remember { mutableStateOf<MediaTargetItem?>(null) }
    val resolveMediaTargetForSong: (Song) -> MediaTargetItem? = remember(uiState.downloads, uiState.localFiles) {
        { song ->
            val matchedDownload = uiState.downloads.firstOrNull { dl ->
                dl.status == com.example.model.DownloadStatus.COMPLETED &&
                    !dl.isCloudOnly &&
                    dl.localFilePath.isNotBlank() &&
                    (dl.songId == song.id ||
                        (song.youtubeVideoId.isNotBlank() && dl.youtubeVideoId == song.youtubeVideoId) ||
                        (!song.localFilePath.isNullOrBlank() && dl.localFilePath == song.localFilePath))
            }
            val matchedLocal = if (matchedDownload == null) {
                uiState.localFiles.firstOrNull { lf ->
                    "local_${lf.id}" == song.id ||
                        lf.id == song.id ||
                        (!song.localFilePath.isNullOrBlank() && (lf.folderPath == song.localFilePath || lf.uriString == song.localFilePath)) ||
                        (!song.externalUrl.isNullOrBlank() && lf.uriString == song.externalUrl)
                }
            } else null
            when {
                matchedDownload != null -> MediaTargetItem.fromDownloadedMedia(matchedDownload)
                matchedLocal != null -> MediaTargetItem.fromLocalFile(matchedLocal)
                else -> MediaTargetItem.fromSong(song)
            }
        }
    }
    val activeAddons = remember(uiState.addonStates) {
        uiState.addonStates.filter { (id, st) -> st.isActive && !id.isComingSoon }.keys
    }
    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshBluetoothDevices()
        showBluetoothDialog = true
    }
    val openBluetoothManager: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            viewModel.refreshBluetoothDevices()
            showBluetoothDialog = true
        }
    }
    val bluetoothActionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshBluetoothDevices()
    }
    val localFileDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onSystemLocalDeleteResult(result.resultCode == Activity.RESULT_OK)
    }

    var hasRequestedNotificationPermission by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Permission handled gracefully */ }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spokenText.isNotBlank()) {
                viewModel.triggerSmartSearch(spokenText)
            }
        }
    }

    LaunchedEffect(playerState.currentSong?.id, uiState.settings.newReleasesNotification) {
        if (playerState.currentSong != null &&
            uiState.settings.newReleasesNotification &&
            !hasRequestedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            hasRequestedNotificationPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissSnackbar()
        }
    }

    // Silently restore YouTube account access when Google account is already signed in and authorized
    LaunchedEffect(uiState.authUser?.uid) {
        val currentAuth = uiState.authUser
        if (currentAuth != null && !currentAuth.youtubeAuthorized) {
            requestYouTubeOAuthAuthorization(
                context = context,
                silentOnly = true,
                onAccessToken = { token -> viewModel.onYouTubeAuthorized(token, silent = true) }
            )
        }
    }

    // Continuous smooth pixel-for-pixel scroll chrome across all screens
    // Top bars scroll naturally upward out of the screen; bottom bar glides continuously unless pinned visible, and auto-restores after configured delay.
    val smoothScrollChrome = rememberSmoothScrollChromeState(
        keepBottomBarVisible = uiState.settings.keepBottomBarVisible,
        bottomBarAutoRestoreDelayMs = uiState.settings.effectiveBottomBarAutoRestoreDelayMs
    )

    LaunchedEffect(uiState.isTopSearchExpanded, uiState.isSearchResultsVisible) {
        smoothScrollChrome.isTopPinned = uiState.isTopSearchExpanded || uiState.isSearchResultsVisible
        if (smoothScrollChrome.isTopPinned) {
            smoothScrollChrome.restoreAllSmoothly()
        }
    }

    LaunchedEffect(uiState.currentTab, uiState.selectedLibraryTab, playerState.isExpanded) {
        smoothScrollChrome.resetImmediate()
        if (uiState.currentTab == ScreenTab.DOWNLOADS || uiState.currentTab == ScreenTab.SHORTS) {
            smoothScrollChrome.updateTopBarMaxPx(0f)
        }
        if (uiState.currentTab == ScreenTab.SHORTS) {
            smoothScrollChrome.updateScreenHeaderMaxPx(0f)
            smoothScrollChrome.updateBottomBarMaxPx(0f)
        }
    }

    val immersiveScrollConnection = rememberSmoothScrollChromeNestedConnection(smoothScrollChrome)

    // Back handler on all secondary screens when player is minimized
    BackHandler(enabled = !playerState.isExpanded && uiState.currentTab != ScreenTab.HOME) {
        viewModel.navigateBack()
    }

    val downloadedSongIds = remember(uiState.downloads) {
        uiState.downloads
            .filter { it.status == DownloadStatus.COMPLETED }
            .map { it.songId }
            .toSet()
    }

    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent

    // Persist scroll positions & child state across tab navigation so returning to a page resumes without reloading
    val tabSaveableStateHolder = rememberSaveableStateHolder()
    val homeListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val homeGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val localListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val localGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val downloadsListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val downloadsGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val historyListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val historyGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()

    LaunchedEffect(uiState.tabRefreshSignal) {
        val sig = uiState.tabRefreshSignal ?: return@LaunchedEffect
        com.example.ui.components.MisterLoaderReplayController.triggerReplay()
        smoothScrollChrome.restoreAllSmoothly()
        when (sig.first) {
            ScreenTab.HOME -> {
                runCatching {
                    if (uiState.settings.isGridView) {
                        if (homeGridState.layoutInfo.totalItemsCount > 0) homeGridState.animateScrollToItem(0)
                    } else {
                        if (homeListState.layoutInfo.totalItemsCount > 0) homeListState.animateScrollToItem(0)
                    }
                }
            }
            ScreenTab.LOCAL_FILES -> {
                runCatching {
                    if (localGridState.layoutInfo.totalItemsCount > 0) {
                        localGridState.animateScrollToItem(0)
                    }
                    if (localListState.layoutInfo.totalItemsCount > 0) {
                        localListState.animateScrollToItem(0)
                    }
                }
            }
            else -> {}
        }
    }

    val playerExpandScope = rememberCoroutineScope()
    val density = LocalDensity.current
    var rootHeightPx by remember { mutableFloatStateOf(0f) }
    var miniPlayerTopY by remember { mutableFloatStateOf(0f) }
    var miniPlayerHeightPx by remember { mutableFloatStateOf(0f) }
    val playerExpandProgress = remember { Animatable(if (playerState.isExpanded) 1f else 0f) }
    var interactiveDragProgress by remember { mutableFloatStateOf(-1f) }
    var isInteractivePlayerDrag by remember { mutableStateOf(false) }
    var lastPlayerDragDeltaY by remember { mutableFloatStateOf(0f) }
    val readExpandFraction: () -> Float = {
        (if (interactiveDragProgress >= 0f) interactiveDragProgress else playerExpandProgress.value)
            .coerceIn(0f, 1f)
    }
    val isPlayerOverlayMounted by remember(playerState.currentSong?.id, playerState.isExpanded) {
        derivedStateOf {
            playerState.currentSong != null && (
                playerState.isExpanded ||
                    isInteractivePlayerDrag ||
                    interactiveDragProgress > 0.002f ||
                    playerExpandProgress.value > 0.002f
                )
        }
    }
    val isMiniPlayerHintVisible by remember(uiState.settings.seenUsageHints) {
        derivedStateOf {
            readExpandFraction() < 0.05f &&
                !uiState.settings.seenUsageHints.contains(UsageHintType.MINI_PLAYER_SWIPE_UP.id)
        }
    }

    LaunchedEffect(playerState.isExpanded, playerState.currentSong?.id, uiState.currentTab) {
        if (playerState.currentSong == null) {
            isInteractivePlayerDrag = false
            interactiveDragProgress = -1f
            playerExpandProgress.snapTo(0f)
        } else {
            // Clear any interrupted drag state so MiniPlayer NEVER gets stuck at alpha = 0f while audio plays
            if (!playerState.isExpanded && isInteractivePlayerDrag) {
                isInteractivePlayerDrag = false
                interactiveDragProgress = -1f
            }
            if (!isInteractivePlayerDrag) {
                playerExpandProgress.animateTo(
                    targetValue = if (playerState.isExpanded) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = 480,
                        easing = FastOutSlowInEasing
                    )
                )
            }
        }
    }

    val navBottomInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val fullNavBarHeightPx = smoothScrollChrome.bottomBarMaxPx.takeIf { it > 0f } ?: with(density) { 80.dp.toPx() }
    val expectedNavBarHeightPx = if (uiState.currentTab != ScreenTab.SHORTS) {
        (fullNavBarHeightPx - smoothScrollChrome.effectiveBottomCollapsePx).coerceAtLeast(0f)
    } else {
        0f
    }
    val fallbackMiniHeightPx = with(density) { 62.dp.toPx() }
    val dockedHeightPx = if (miniPlayerHeightPx > 0f) miniPlayerHeightPx else fallbackMiniHeightPx
    val fallbackDockedTopY = (rootHeightPx - navBottomInsetPx - expectedNavBarHeightPx - dockedHeightPx).coerceAtLeast(0f)
    val dockedTopY = if (miniPlayerTopY > 0f) miniPlayerTopY else fallbackDockedTopY
    val dockTravelPx = dockedTopY.coerceAtLeast(with(density) { 260.dp.toPx() })

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size -> rootHeightPx = size.height.toFloat() }
            .background(customTheme.background)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = if (uiState.currentTab == ScreenTab.SHORTS) Color.Black else customTheme.background,
            topBar = {
                if (uiState.currentTab != ScreenTab.SHORTS &&
                    uiState.currentTab != ScreenTab.DOWNLOADS &&
                    uiState.currentTab != ScreenTab.ADDONS &&
                    uiState.currentTab != ScreenTab.SETTINGS &&
                    uiState.currentTab != ScreenTab.PRAYER_TIMES &&
                    !playerState.isExpanded
                ) {
                    CollapsibleTopChrome(
                        collapsePx = { smoothScrollChrome.effectiveTopBarCollapsePx },
                        onMeasuredHeightPx = smoothScrollChrome::updateTopBarMaxPx
                    ) {
                        YouTubeTopBar(
                            unreadNotificationsCount = uiState.unreadNotificationsCount,
                            subscriptionsCount = uiState.subscribedChannels.size,
                            favoritesCount = uiState.favoriteIds.size,
                            playlistsCount = uiState.playlists.size,
                            artistMode = uiState.settings.activeArtistMode,
                            isBluetoothConnected = uiState.bluetoothConnectedName != null,
                            isSearchExpanded = uiState.isTopSearchExpanded,
                            searchQuery = uiState.searchQuery,
                            searchSuggestions = uiState.searchSuggestions,
                            onSearchToggleClick = {
                                if (uiState.isTopSearchExpanded) {
                                    viewModel.closeTopSearch()
                                } else {
                                    viewModel.openTopSearch()
                                }
                            },
                            onCloseSearch = viewModel::closeTopSearch,
                            onSearchQueryChange = viewModel::onSearchQueryChanged,
                            onSearchSubmit = viewModel::triggerSmartSearch,
                            onVoiceSearchClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث للبحث...")
                                }
                                try {
                                    voiceSearchLauncher.launch(intent)
                                } catch (_: ActivityNotFoundException) {
                                    viewModel.showSnackbar("ميزة البحث الصوتي غير متوفرة على هذا الجهاز")
                                } catch (_: Exception) {
                                    viewModel.showSnackbar("تعذر فتح البحث الصوتي")
                                }
                            },
                            onDeleteSearchHistoryItem = viewModel::removeSearchHistoryItem,
                            onClearSearchHistory = viewModel::clearSearchHistory,
                            onNotificationClick = { showNotificationsDialog = true },
                            onSubscriptionsClick = { showSubscriptionsDialog = true },
                            onFavoritesClick = { showFavoritesDialog = true },
                            onPlaylistsClick = { showPlaylistsDialog = true },
                            onBluetoothClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                } else {
                                    viewModel.refreshBluetoothDevices()
                                    showBluetoothDialog = true
                                }
                            },
                            onPrayerTimesClick = { viewModel.selectTab(ScreenTab.PRAYER_TIMES) },
                            enabledActions = topBarActions,
                            addonStates = uiState.addonStates,
                            onUpdateEnabledActions = { updated ->
                                topBarActions = updated
                                TopBarActionPreferences.save(context, updated)
                            },
                            onAddonsStoreClick = { viewModel.selectTab(ScreenTab.ADDONS) },
                            onAddonClick = { addonId ->
                                if (uiState.addonStates[addonId]?.isActive == true) {
                                    AddonLauncher.launchAddon(context, addonId)
                                } else {
                                    viewModel.selectTab(ScreenTab.ADDONS)
                                    viewModel.showSnackbar("يرجى تثبيت وتفعيل إضافة «${addonId.shortTitleArabic}» من متجر الإضافات أولاً")
                                }
                            }
                        )
                    }
                }
            },
            bottomBar = {
                if (!playerState.isExpanded && uiState.currentTab != ScreenTab.SHORTS) {
                    Column(
                        modifier = Modifier
                            .background(customTheme.background)
                            .navigationBarsPadding()
                    ) {
                        val miniSong = playerState.currentSong
                        if (miniSong != null) {
                            FeatureHintBanner(
                                hint = UsageHintType.MINI_PLAYER_SWIPE_UP,
                                visible = isMiniPlayerHintVisible,
                                customTheme = customTheme,
                                onDismiss = { viewModel.markUsageHintSeen(UsageHintType.MINI_PLAYER_SWIPE_UP) },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                            MiniPlayer(
                                song = miniSong,
                                isPlaying = playerState.isPlaying || playerState.playWhenReady,
                                currentPositionSeconds = 0,
                                durationSeconds = miniSong.durationSeconds,
                                bufferedFraction = 0f,
                                exoPlayer = activePlayer,
                                showLiveVideoSurface = !isPlayerOverlayMounted &&
                                    com.example.data.cache.DevicePerformanceProfile.shouldRenderLiveMiniPlayerVideo(
                                        uiState.settings.litePerformanceMode
                                    ),
                                onExpand = {
                                    viewModel.markUsageHintSeen(UsageHintType.MINI_PLAYER_SWIPE_UP)
                                    viewModel.setExpanded(true)
                                },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onClose = viewModel::closePlayer,
                                onDragExpandDelta = { deltaY ->
                                    if (!isInteractivePlayerDrag) {
                                        isInteractivePlayerDrag = true
                                        lastPlayerDragDeltaY = 0f
                                        AppCacheManager.cancelAllBackgroundPrefetches()
                                    }
                                    if (deltaY != 0f) lastPlayerDragDeltaY = deltaY
                                    val base = if (interactiveDragProgress >= 0f) interactiveDragProgress else playerExpandProgress.value
                                    interactiveDragProgress = (base - (deltaY / dockTravelPx)).coerceIn(0f, 1f)
                                },
                                onDragExpandEnd = { shouldExpand ->
                                    val releaseP = readExpandFraction()
                                    val expandNow = when {
                                        lastPlayerDragDeltaY > 4f -> false
                                        lastPlayerDragDeltaY < -4f -> true
                                        else -> shouldExpand || releaseP >= 0.22f
                                    }
                                    lastPlayerDragDeltaY = 0f
                                    playerExpandScope.launch {
                                        playerExpandProgress.snapTo(releaseP)
                                        interactiveDragProgress = -1f
                                        isInteractivePlayerDrag = false
                                        if (expandNow) {
                                            viewModel.markUsageHintSeen(UsageHintType.MINI_PLAYER_SWIPE_UP)
                                            viewModel.setExpanded(true)
                                        }
                                        playerExpandProgress.animateTo(
                                            targetValue = if (expandNow) 1f else 0f,
                                            animationSpec = tween(
                                                durationMillis = 480,
                                                easing = FastOutSlowInEasing
                                            )
                                        )
                                    }
                                },
                                playbackProgressFlow = viewModel.playbackProgressState,
                                modifier = Modifier
                                    .graphicsLayer {
                                        alpha = (1f - readExpandFraction() * 6f).coerceIn(0f, 1f)
                                    }
                                    .onGloballyPositioned { coords ->
                                        miniPlayerTopY = coords.positionInRoot().y
                                        miniPlayerHeightPx = coords.size.height.toFloat()
                                    }
                            )
                            }

                            CollapsibleBottomChrome(
                                collapsePx = { smoothScrollChrome.effectiveBottomCollapsePx },
                                onMeasuredHeightPx = smoothScrollChrome::updateBottomBarMaxPx
                            ) {
                                // Clean Bottom Navigation Bar: Home, Shorts, Local Files, Library
                                NavigationBar(
                                    containerColor = customTheme.background,
                            contentColor = customTheme.textPrimary,
                            tonalElevation = 0.dp,
                            modifier = Modifier.testTag("bottom_nav_bar")
                        ) {
                            NavigationBarItem(
                                selected = uiState.currentTab == ScreenTab.HOME,
                                onClick = { viewModel.onBottomNavTabSelected(ScreenTab.HOME) },
                                icon = {
                                    Icon(
                                        imageVector = if (uiState.currentTab == ScreenTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                                        contentDescription = "الرئيسية"
                                    )
                                },
                                label = { Text("الرئيسية", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = accentColor,
                                    indicatorColor = accentColor,
                                    unselectedIconColor = customTheme.textSecondary,
                                    unselectedTextColor = customTheme.textSecondary
                                ),
                                modifier = Modifier.testTag("nav_item_home")
                            )

                            NavigationBarItem(
                                selected = uiState.currentTab == ScreenTab.SHORTS,
                                onClick = { viewModel.onBottomNavTabSelected(ScreenTab.SHORTS) },
                                icon = {
                                    Icon(
                                        imageVector = if (uiState.currentTab == ScreenTab.SHORTS) Icons.Filled.PlayArrow else Icons.Outlined.PlayArrow,
                                        contentDescription = "شورتس"
                                    )
                                },
                                label = { Text("شورتس", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = accentColor,
                                    indicatorColor = accentColor,
                                    unselectedIconColor = customTheme.textSecondary,
                                    unselectedTextColor = customTheme.textSecondary
                                ),
                                modifier = Modifier.testTag("nav_item_shorts")
                            )

                            NavigationBarItem(
                                selected = uiState.currentTab == ScreenTab.LOCAL_FILES,
                                onClick = { viewModel.onBottomNavTabSelected(ScreenTab.LOCAL_FILES) },
                                icon = {
                                    Icon(
                                        imageVector = if (uiState.currentTab == ScreenTab.LOCAL_FILES) Icons.Filled.Folder else Icons.Outlined.FolderOpen,
                                        contentDescription = "الملفات المحلية"
                                    )
                                },
                                label = { Text("الملفات", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = accentColor,
                                    indicatorColor = accentColor,
                                    unselectedIconColor = customTheme.textSecondary,
                                    unselectedTextColor = customTheme.textSecondary
                                ),
                                modifier = Modifier.testTag("nav_item_local_files")
                            )

                            val isLibraryOrSettings = uiState.currentTab == ScreenTab.DOWNLOADS ||
                                uiState.currentTab == ScreenTab.SETTINGS ||
                                uiState.currentTab == ScreenTab.ABOUT ||
                                uiState.currentTab == ScreenTab.ADDONS
                            val authUser = uiState.authUser
                            NavigationBarItem(
                                selected = isLibraryOrSettings,
                                onClick = { viewModel.onBottomNavTabSelected(ScreenTab.DOWNLOADS) },
                                icon = {
                                    if (authUser != null) {
                                        if (!authUser.photoUrl.isNullOrBlank()) {
                                            val sizedNavAvatar = com.example.data.cache.AppCacheManager.rememberSizedImageModel(
                                                rawUrl = authUser.photoUrl,
                                                widthDp = 28,
                                                heightDp = 28,
                                                compactCard = true
                                            )
                                            AsyncImage(
                                                model = sizedNavAvatar ?: authUser.photoUrl,
                                                contentDescription = "المكتبة - ${authUser.displayName}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .testTag("library_nav_profile_avatar")
                                            )
                                        } else {
                                            PublisherAvatar(
                                                avatarUrl = null,
                                                channelName = authUser.displayName.ifBlank { authUser.email },
                                                size = 24.dp,
                                                modifier = Modifier.testTag("library_nav_profile_avatar")
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (isLibraryOrSettings) Icons.Filled.OfflinePin else Icons.Outlined.OfflinePin,
                                            contentDescription = "المكتبة"
                                        )
                                    }
                                },
                                label = { Text("المكتبة", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = accentColor,
                                    indicatorColor = accentColor,
                                    unselectedIconColor = customTheme.textSecondary,
                                    unselectedTextColor = customTheme.textSecondary
                                ),
                                modifier = Modifier.testTag("nav_item_downloads")
                            )
                        }
                    }
                }
            }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .nestedScroll(immersiveScrollConnection)
            ) {
                if (uiState.isSearchResultsVisible) {
                    val savedPlaylistIds = remember(uiState.playlists) {
                        uiState.playlists.map { it.id }.toSet()
                    }
                    SearchResultsScreen(
                        searchQuery = uiState.searchQuery,
                        targetType = uiState.searchTargetType,
                        sortMode = uiState.searchSortMode,
                        isGridView = uiState.searchIsGridView,
                        isSearching = uiState.isSearchingOnline,
                        isLoadingMore = uiState.isLoadingMoreSearchResults,
                        hasMore = !uiState.searchContinuationToken.isNullOrBlank(),
                        videos = uiState.searchVideoResults,
                        channels = uiState.searchChannelResults,
                        playlists = uiState.searchPlaylistResults,
                        favoriteIds = uiState.favoriteIds,
                        downloadedIds = downloadedSongIds,
                        dislikedIds = uiState.dislikedIds,
                        savedPlaylistIds = savedPlaylistIds,
                        basimMode = uiState.settings.basimKarbalaiModeEnabled,
                        onSelectTargetType = viewModel::setSearchTargetType,
                        onSelectSortMode = viewModel::setSearchSortMode,
                        onSetGridView = viewModel::setSearchLayoutGrid,
                        onLoadMore = viewModel::loadMoreSearchResults,
                        onClose = viewModel::dismissSearchResults,
                        onSongClick = { song ->
                            viewModel.playSongOrPortraitShorts(
                                song = song,
                                source = PortraitVideoSource.HOME,
                                expandPlayer = true
                            )
                        },
                        onOpenShort = viewModel::openShortInVerticalPlayer,
                        onFavoriteToggle = viewModel::toggleFavorite,
                        onDislikeSong = viewModel::dislikeSong,
                        onDownloadClick = viewModel::promptDownload,
                        onToggleFeatured = viewModel::toggleFeatured,
                        onOpenExternalUrl = viewModel::openUrlInExternalBrowser,
                        onOpenChannel = viewModel::openYouTubeChannelFeed,
                        onOpenPlaylist = viewModel::openExternalPlaylistDetail,
                        onPlayPlaylist = viewModel::playChannelPlaylist,
                        onSavePlaylist = viewModel::saveChannelPlaylistToMyPlaylists,
                        searchRefreshTick = uiState.searchRefreshTick,
                        onRefreshSearch = viewModel::refreshCurrentSearchResults,
                        onEditVideo = { song ->
                            resolveMediaTargetForSong(song)?.let { AddonLauncher.launchVideoEditor(context, it) }
                        },
                        onConvertToMp3 = { song ->
                            resolveMediaTargetForSong(song)?.let { AddonLauncher.launchAudioStudio(context, it) }
                        }
                    )
                } else {
                    tabSaveableStateHolder.SaveableStateProvider(key = "tab_${uiState.currentTab.name}") {
                        when (uiState.currentTab) {
                            ScreenTab.HOME -> {
                        HomeScreen(
                            allSongs = uiState.allSongs,
                            featuredSongs = uiState.featuredSongs,
                            songs = uiState.songs,
                            reels = uiState.homeReels,
                            isLoadingFeed = uiState.isLoadingFeed,
                            selectedCategory = uiState.selectedCategory,
                            favoriteIds = uiState.favoriteIds,
                            downloadedIds = downloadedSongIds,
                            activeDownloadSongId = uiState.activeDownloadSongId,
                            activeDownloadTitle = uiState.activeDownloadTitle,
                            activeDownloadProgress = uiState.activeDownloadProgress,
                            searchQuery = uiState.searchQuery,
                            searchHistory = uiState.searchHistory,
                            isSearchingOnline = uiState.isSearchingOnline,
                            isLoadingMoreChannel = uiState.isLoadingMoreChannel,
                            hasMoreChannelMedia = uiState.hasMoreChannelMedia,
                            isGridView = uiState.settings.isGridView,
                            onToggleGridView = viewModel::toggleGridView,
                            hideCategoriesBar = uiState.settings.hideCategoriesBar,
                            hiddenCategories = uiState.settings.hiddenCategories,
                            artistMode = uiState.settings.activeArtistMode,
                            onSearchQueryChange = viewModel::onSearchQueryChanged,
                            onTriggerSmartSearch = viewModel::triggerSmartSearch,
                            onSelectSearchHistoryQuery = viewModel::triggerSmartSearch,
                            onDeleteSearchHistoryItem = viewModel::removeSearchHistoryItem,
                            onClearSearchHistory = viewModel::clearSearchHistory,
                            onCategorySelected = viewModel::selectCategory,
                            selectedBasimTopic = uiState.selectedBasimTopic,
                            onBasimTopicSelected = viewModel::selectBasimTopic,
                            onSongClick = { song ->
                                viewModel.playSongOrPortraitShorts(
                                    song = song,
                                    source = PortraitVideoSource.HOME,
                                    expandPlayer = true
                                )
                            },
                            onOpenShort = viewModel::openShortInVerticalPlayer,
                            onFavoriteToggle = viewModel::toggleFavorite,
                            dislikedIds = uiState.dislikedIds,
                            onDislikeSong = viewModel::dislikeSong,
                            onToggleFeatured = viewModel::toggleFeatured,
                            onDownloadClick = viewModel::promptDownload,
                            onEditVideo = { song ->
                                resolveMediaTargetForSong(song)?.let { AddonLauncher.launchVideoEditor(context, it) }
                            },
                            onConvertToMp3 = { song ->
                                resolveMediaTargetForSong(song)?.let { AddonLauncher.launchAudioStudio(context, it) }
                            },
                            onOpenExternalUrl = viewModel::openUrlInExternalBrowser,
                            onOpenChannel = viewModel::openYouTubeChannelFeed,
                            onRefreshFeed = viewModel::refreshChannelFeed,
                            onLoadMoreChannel = viewModel::loadMoreChannelMedia,
                            onOpenShorts = { viewModel.selectTab(ScreenTab.SHORTS) },
                            onOpenReel = viewModel::openReelInVerticalPlayer,
                            sortOption = uiState.sortOption,
                            onSortOptionSelected = viewModel::setSortOption,
                            showShortClipsInHome = uiState.showShortClipsInHome,
                            onToggleShowShortClipsInHome = viewModel::toggleShowShortClipsInHome,
                            showReelsInHome = uiState.settings.showReelsInHome,
                            isTopChromeVisible = true,
                            topHeaderCollapsePx = { smoothScrollChrome.effectiveScreenHeaderCollapsePx },
                            onTopHeaderHeightMeasured = smoothScrollChrome::updateScreenHeaderMaxPx,
                            onReachTop = { smoothScrollChrome.restoreAllSmoothly() },
                            listState = homeListState,
                            gridState = homeGridState,
                            showUsageHint = !uiState.settings.seenUsageHints.contains(UsageHintType.HOME_MODES_AND_SHORTCUTS.id),
                            onDismissUsageHint = { viewModel.markUsageHintSeen(UsageHintType.HOME_MODES_AND_SHORTCUTS) },
                            isOffline = uiState.isOffline,
                            onGoToLibrary = { viewModel.selectTab(ScreenTab.DOWNLOADS) },
                            onGoToLocalFiles = { viewModel.selectTab(ScreenTab.LOCAL_FILES) },
                            highlightedLastPlayedSongId = uiState.highlightedLastPlayedSongId,
                            highlightedLastPlayedVideoId = uiState.highlightedLastPlayedVideoId,
                            hasResumeLastVideo = uiState.lastPlayedSong != null ||
                                playerState.currentSong != null ||
                                uiState.recentPlayed.isNotEmpty() ||
                                uiState.songs.isNotEmpty(),
                            hasMiniPlayerVisible = playerState.currentSong != null && !playerState.isExpanded,
                            onResumeLastPlayedVideo = { viewModel.resumeLastPlayedVideo(preferLibraryDownloads = false) }
                        )
                    }

                    ScreenTab.SHORTS -> {
                        val shortsPrayerRuntimeState by viewModel.prayerRuntimeState.collectAsState()
                        ShortsScreen(
                            reels = uiState.reels,
                            preferredQuality = uiState.settings.preferredQuality,
                            preferredQualityHeightPx = uiState.settings.effectiveFixedQualityHeightPx,
                            onQualitySelectionChanged = viewModel::updatePlaybackQualityFromShorts,
                            videoAspectMode = uiState.settings.videoAspectMode,
                            basimMode = uiState.settings.basimKarbalaiModeEnabled,
                            artistMode = uiState.settings.activeArtistMode,
                            favoriteReelIds = uiState.favoriteIds,
                            targetReelId = uiState.targetReelId,
                            targetReelStartPositionMs = uiState.targetReelStartPositionMs,
                            onTargetReelConsumed = viewModel::clearTargetReelId,
                            searchHistory = uiState.searchHistory,
                            onSearchSubmitted = viewModel::triggerSmartSearch,
                            onDeleteSearchHistoryItem = viewModel::removeSearchHistoryItem,
                            onClearSearchHistory = viewModel::clearSearchHistory,
                            hideCategoriesBar = uiState.settings.hideShortsCategoriesBar,
                            hiddenCategories = uiState.settings.hiddenShortsCategories,
                            showSearchButton = true,
                            showAutoScrollButton = true,
                            showHideControlsButton = true,
                            onFavoriteReelToggle = viewModel::toggleFavoriteReel,
                            onDislikeReel = viewModel::dislikeReel,
                            onReelViewed = viewModel::recordReelWatched,
                            onOpenExternalUrl = viewModel::openUrlInExternalBrowser,
                            onPlayInInternalPlayer = { reel, positionMs ->
                                val songFromReel = Song(
                                    id = reel.id,
                                    title = reel.title,
                                    arabicTitle = reel.title,
                                    category = SongCategory.REELS,
                                    viewsCount = reel.viewsCount,
                                    likesCount = reel.likesCountText,
                                    description = reel.caption,
                                    youtubeVideoId = reel.youtubeVideoId,
                                    thumbnailUrl = reel.thumbnailUrl ?: if (reel.youtubeVideoId.isNotBlank()) {
                                        "https://i.ytimg.com/vi/${reel.youtubeVideoId}/hqdefault.jpg"
                                    } else {
                                        null
                                    },
                                    channelAvatarUrl = reel.channelAvatarUrl,
                                    sourcePlatform = reel.platformLabel.ifBlank { "يوتيوب" },
                                    publishDate = reel.dateText,
                                    externalUrl = reel.sourceUrl,
                                    resolvedStreamUrl = reel.resolvedStreamUrl,
                                    isShort = true,
                                    isUserImported = reel.isUserImported,
                                    channelHandle = reel.channelHandle,
                                    mediaType = "VIDEO",
                                    gradientStartHex = reel.gradientStartHex,
                                    gradientEndHex = reel.gradientEndHex,
                                    channelId = reel.channelId,
                                    channelSubscribersCount = reel.channelSubscribersCount,
                                    dislikesCount = reel.dislikesCountText
                                )
                                viewModel.playSong(
                                    song = songFromReel,
                                    expandPlayer = true,
                                    startPositionMs = positionMs,
                                    forceStandardPlayer = true
                                )
                            },
                            onDownloadReel = viewModel::promptDownloadReel,
                            shortsDownloadQuality = uiState.settings.shortsDownloadQuality,
                            shortsDownloadQualityHeightPx = uiState.settings.shortsDownloadQualityHeightPx,
                            shortsDownloadQualityRemembered = uiState.settings.shortsDownloadQualityRemembered,
                            onDownloadReelWithQuality = viewModel::downloadReelWithQuality,
                            onUpdateShortsDownloadQuality = viewModel::updateShortsDownloadQuality,
                            initialAutoScrollEnabled = uiState.settings.shortsAutoScrollEnabled,
                            onAutoScrollChange = viewModel::updateShortsAutoScrollEnabled,
                            initialRepeatSameVideoEnabled = uiState.settings.shortsRepeatSameVideoEnabled,
                            onRepeatSameVideoChange = viewModel::updateShortsRepeatSameVideoEnabled,
                            initialMostReplayedEnabled = uiState.settings.shortsMostReplayedEnabled,
                            onMostReplayedModeChange = viewModel::updateShortsMostReplayedEnabled,
                            onOpenChannel = viewModel::openYouTubeChannelFeed,
                            observeComments = viewModel::observeReelComments,
                            onAddComment = viewModel::addReelComment,
                            dislikedReelIds = uiState.dislikedIds,
                            loadingCommentsIds = uiState.loadingCommentsIds,
                            isLoadingMoreReels = uiState.isLoadingMoreShorts,
                            isScopedLocalSession = uiState.scopedLocalShortsFolderName != null,
                            onLoadMoreReels = viewModel::loadMoreShorts,
                            refreshSignal = uiState.tabRefreshSignal,
                            rememberPlaybackPosition = uiState.settings.rememberPlaybackPosition,
                            onGetSavedReelPositionMs = { reel ->
                                viewModel.getSavedPlaybackPositionMs(
                                    songId = reel.id,
                                    videoId = reel.youtubeVideoId,
                                    mediaUri = reel.sourceUrl,
                                    durationSeconds = reel.durationSeconds
                                )
                            },
                            onSaveReelPlaybackPosition = viewModel::saveReelPlaybackPosition,
                            isPausedByPrayerTime = shortsPrayerRuntimeState.isPausingShorts,
                            onActiveShortTitleChanged = viewModel::updateActiveShortTitleForPrayer
                        )
                    }

                    ScreenTab.LOCAL_FILES -> {
                        val recentPlayedMap = remember(uiState.recentPlayed) {
                            uiState.recentPlayed.associate { it.song.id to it.playedAt }
                        }
                        LocalMediaHub(
                            localFiles = uiState.localFiles,
                            isScanning = uiState.isScanningLocalFiles,
                            customTheme = customTheme,
                            displayMode = uiState.settings.localMediaDisplayMode,
                            onDisplayModeChange = viewModel::setLocalMediaDisplayMode,
                            layoutMode = uiState.settings.localMediaLayoutMode,
                            onLayoutModeChange = viewModel::updateLocalMediaLayoutMode,
                            sortOption = uiState.settings.localMediaSortOption,
                            onSortOptionChange = viewModel::updateLocalMediaSortOption,
                            sortAscending = uiState.settings.localMediaSortAscending,
                            onSortAscendingChange = viewModel::updateLocalMediaSortAscending,
                            hideUnderOneMinute = uiState.settings.hideLocalVideosUnderOneMinute,
                            onHideUnderOneMinuteChange = viewModel::updateHideLocalVideosUnderOneMinute,
                            recentPlayedMap = recentPlayedMap,
                            onPlayMediaFile = { file ->
                                viewModel.playLocalFile(file, source = PortraitVideoSource.LOCAL_FILES)
                            },
                            onPlayMediaFileFromContext = { file, orderedFiles, folderScope ->
                                viewModel.playLocalFile(
                                    file = file,
                                    source = PortraitVideoSource.LOCAL_FILES,
                                    folderChannelScope = folderScope,
                                    orderedContextFiles = orderedFiles
                                )
                            },
                            onResumeLastPlayedLocalFile = viewModel::resumeLastPlayedLocalFile,
                            onOpenFolderAsChannel = viewModel::openLocalFolderChannel,
                            onDeleteLocalFile = { id ->
                                viewModel.deleteLocalFile(id) { req ->
                                    runCatching { localFileDeleteLauncher.launch(req) }
                                }
                            },
                            onImportPickedMediaUris = viewModel::importPickedMediaUris,
                            onLocalFolderGranted = viewModel::onLocalFolderGranted,
                            grantedFolderUris = uiState.settings.grantedLocalFolderUris,
                            onRemoveGrantedFolder = viewModel::removeGrantedLocalFolder,
                            onClearAllGrantedFolders = viewModel::clearAllGrantedLocalFolders,
                            onLoadMore = { viewModel.scanDeviceMedia(silent = true, force = false) },
                            onRefresh = { viewModel.scanDeviceMedia(silent = false, force = true) },
                            hasMiniPlayerVisible = playerState.currentSong != null && !playerState.isExpanded,
                            onBack = viewModel::navigateBack,
                            isTopChromeVisible = true,
                            topHeaderCollapsePx = { smoothScrollChrome.effectiveScreenHeaderCollapsePx },
                            onTopHeaderHeightMeasured = smoothScrollChrome::updateScreenHeaderMaxPx,
                            listState = localListState,
                            gridState = localGridState,
                            showUsageHint = !uiState.settings.seenUsageHints.contains(UsageHintType.LOCAL_VIDEOS_ONLY.id),
                            onDismissUsageHint = { viewModel.markUsageHintSeen(UsageHintType.LOCAL_VIDEOS_ONLY) },
                            highlightedLastPlayedSongId = uiState.highlightedLastPlayedSongId,
                            activeAddons = activeAddons,
                            vaultItemsCount = uiState.vaultItems.size,
                            vaultOpenMethod = uiState.vaultOpenMethod,
                            onOpenPrivateVault = { AddonLauncher.launchPrivateVault(context) },
                            onRenameLocalFile = viewModel::renameLocalFile,
                            onOpenMediaInfo = { mediaInfoTarget = it },
                            onShareMedia = viewModel::shareMediaTarget,
                            onShareMultipleMedia = viewModel::shareMediaTargets,
                            onMoveMediaToFolder = { moveFolderTarget = it },
                            onOpenAudioStudio = { AddonLauncher.launchAudioStudio(context, it) },
                            onOpenVideoEditor = { AddonLauncher.launchVideoEditor(context, it) },
                            onOpenProMontage = { AddonLauncher.launchMontageStudio(context, it) },
                            onHideMediaToVault = viewModel::hideMediaToVault,
                            onHideMultipleToVault = viewModel::hideMediaTargetsToVault
                        )
                    }

                    ScreenTab.CHANNEL -> {
                        val savedPlaylistIds = remember(uiState.playlists) {
                            uiState.playlists.map { it.id }.toSet()
                        }
                        ChannelScreen(
                            channelState = uiState.channelState,
                            savedPlaylistIds = savedPlaylistIds,
                            favoriteIds = uiState.favoriteIds,
                            downloadedIds = downloadedSongIds,
                            dislikedIds = uiState.dislikedIds,
                            isSubscribed = viewModel.isChannelSubscribed(
                                channelId = uiState.channelState.channelId,
                                channelHandle = uiState.channelState.channelHandle,
                                channelTitle = uiState.channelState.channelTitle
                            ),
                            basimMode = uiState.settings.basimKarbalaiModeEnabled,
                            isTopChromeVisible = true,
                            topHeaderCollapsePx = { smoothScrollChrome.effectiveScreenHeaderCollapsePx },
                            onTopHeaderHeightMeasured = smoothScrollChrome::updateScreenHeaderMaxPx,
                            onSelectTab = viewModel::selectChannelTab,
                            onToggleSubscribe = {
                                viewModel.toggleChannelSubscription(
                                    channelIdInput = uiState.channelState.channelId,
                                    channelHandleInput = uiState.channelState.channelHandle,
                                    channelTitleInput = uiState.channelState.channelTitle
                                )
                            },
                            onSongClick = { song ->
                                viewModel.playSongFromChannel(
                                    song = song,
                                    source = PortraitVideoSource.HOME
                                )
                            },
                            onOpenShort = { song ->
                                val chState = uiState.channelState
                                viewModel.openShortInVerticalPlayer(
                                    song = song,
                                    localFolderScope = if (chState.isLocalFolderChannel) chState.channelTitle else null,
                                    scopedShortsList = if (chState.isLocalFolderChannel && chState.reels.isNotEmpty()) chState.reels else null
                                )
                            },
                            onFavoriteToggle = viewModel::toggleFavorite,
                            onDislikeSong = viewModel::dislikeSong,
                            onDownloadClick = viewModel::promptDownload,
                            onEditVideo = { song ->
                                resolveMediaTargetForSong(song)?.let { AddonLauncher.launchVideoEditor(context, it) }
                            },
                            onConvertToMp3 = { song ->
                                resolveMediaTargetForSong(song)?.let { AddonLauncher.launchAudioStudio(context, it) }
                            },
                            onToggleFeatured = viewModel::toggleFeatured,
                            onOpenExternalUrl = viewModel::openUrlInExternalBrowser,
                            onLoadMoreVideos = viewModel::loadMoreChannelVideos,
                            onLoadMoreReels = viewModel::loadMoreChannelReels,
                            onLoadMorePlaylists = viewModel::loadMoreChannelPlaylists,
                            onLoadMorePlaylistVideos = viewModel::loadMoreChannelPlaylistVideos,
                            onChangeVideoSortMode = viewModel::setChannelVideoSortMode,
                            onChangeVideoLayoutMode = viewModel::setChannelVideoLayoutMode,
                            onChangePlaylistSortMode = viewModel::setChannelPlaylistSortMode,
                            onChangePlaylistLayoutMode = viewModel::setChannelPlaylistLayoutMode,
                            onRetryLoadChannel = viewModel::retryLoadChannel,
                            onRetryPlaylist = viewModel::retryOpenChannelPlaylist,
                            onOpenPlaylist = viewModel::openChannelPlaylist,
                            onClosePlaylistDetail = viewModel::closeChannelPlaylistDetail,
                            onPlayPlaylist = viewModel::playChannelPlaylist,
                            onSavePlaylistToMyPlaylists = viewModel::saveChannelPlaylistToMyPlaylists,
                            onDownloadPlaylist = { title, songs ->
                                pendingBatchPlaylist = title to songs
                            },
                            onBack = viewModel::navigateBack
                        )
                    }

                    ScreenTab.PLAYLISTS -> {
                        val playlistSongPool = remember(
                            uiState.allSongs,
                            uiState.cachedChannelSongs,
                            uiState.favoriteSongs,
                            uiState.recentPlayed,
                            uiState.channelState.videos,
                            uiState.channelState.playlistVideosCache
                        ) {
                            (uiState.allSongs +
                                uiState.cachedChannelSongs +
                                uiState.favoriteSongs +
                                uiState.recentPlayed.map { it.song } +
                                uiState.channelState.videos +
                                uiState.channelState.playlistVideosCache.values.flatten()).distinctBy { it.id }
                        }
                        PlaylistsScreen(
                            playlists = uiState.playlists,
                            playlistItems = uiState.playlistItems,
                            allSongs = playlistSongPool,
                            basimMode = uiState.settings.basimKarbalaiModeEnabled,
                            isTopChromeVisible = true,
                            topHeaderCollapsePx = { smoothScrollChrome.effectiveScreenHeaderCollapsePx },
                            onTopHeaderHeightMeasured = smoothScrollChrome::updateScreenHeaderMaxPx,
                            onCreatePlaylist = viewModel::createPlaylist,
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onRemoveSongFromPlaylist = viewModel::removeSongFromPlaylist,
                            onPlayPlaylist = viewModel::playPlaylist,
                            onPlaySong = { song ->
                                viewModel.playSongOrPortraitShorts(
                                    song = song,
                                    source = PortraitVideoSource.LIBRARY,
                                    expandPlayer = true
                                )
                            },
                            onPlaySongInPlaylist = viewModel::playSongFromPlaylist,
                            onDownloadPlaylist = { title, songs ->
                                pendingBatchPlaylist = title to songs
                            },
                            onLoadMore = {},
                            onRefresh = viewModel::refreshLibraryTab,
                            initialSortMode = uiState.settings.playlistsSortMode,
                            onSortModeChange = viewModel::updatePlaylistsSortMode,
                            initialLayoutMode = uiState.settings.playlistsLayoutMode,
                            onLayoutModeChange = viewModel::updatePlaylistsLayoutMode,
                            onBack = viewModel::navigateBack
                        )
                    }

                    ScreenTab.FAVORITES -> {
                        FavoritesScreen(
                            allSongs = uiState.allSongs,
                            favoriteIds = uiState.favoriteIds,
                            favoriteSongs = uiState.favoriteSongs,
                            dislikedSongs = uiState.dislikedSongs,
                            basimMode = uiState.settings.basimKarbalaiModeEnabled,
                            isTopChromeVisible = true,
                            topHeaderCollapsePx = { smoothScrollChrome.effectiveScreenHeaderCollapsePx },
                            onTopHeaderHeightMeasured = smoothScrollChrome::updateScreenHeaderMaxPx,
                            onSongClick = { song ->
                                viewModel.playSongOrPortraitShorts(
                                    song = song,
                                    source = PortraitVideoSource.LIBRARY,
                                    expandPlayer = true
                                )
                            },
                            onRemoveFavorite = viewModel::toggleFavorite,
                            onDownloadClick = viewModel::promptDownload,
                            onUndoDislike = viewModel::undoDislikeSong,
                            onExploreSongs = { viewModel.selectTab(ScreenTab.HOME) },
                            onLoadMore = viewModel::loadMoreChannelMedia,
                            onRefresh = viewModel::refreshLibraryTab,
                            initialIsGridView = uiState.settings.isFavoritesGridView,
                            onToggleGridView = viewModel::updateFavoritesGridView,
                            initialSortNewestFirst = uiState.settings.favoritesSortNewestFirst,
                            onSortOrderChange = viewModel::updateFavoritesSortNewestFirst,
                            onBack = viewModel::navigateBack
                        )
                    }

                    ScreenTab.DOWNLOADS -> {
                        DownloadsScreen(
                            downloads = uiState.downloads,
                            allSongs = uiState.allSongs,
                            selectedTopTab = uiState.selectedLibraryTab,
                            onSelectTopTab = viewModel::setLibraryTab,
                            recentPlayed = uiState.recentPlayed,
                            authUser = uiState.authUser,
                            onOpenYouTubeChannel = viewModel::openYouTubeChannelFeed,
                            searchHistory = uiState.searchHistory,
                            onSelectSearchHistoryQuery = { query ->
                                viewModel.selectTab(ScreenTab.HOME)
                                viewModel.triggerSmartSearch(query)
                            },
                            onDeleteSearchHistoryItem = viewModel::removeSearchHistoryItem,
                            onClearSearchHistory = viewModel::clearSearchHistory,
                            downloadsStorageSizeFormatted = uiState.downloadsStorageSizeFormatted,
                            downloadStorageLocationTitle = uiState.settings.downloadStorageLocation.titleArabic,
                            activeDownloadState = uiState.activeDownloadState,
                            activeDownloadsMap = uiState.activeDownloadsMap,
                            onPauseDownload = viewModel::pauseActiveDownload,
                            onResumeDownload = viewModel::resumeActiveDownload,
                            onCancelDownload = viewModel::cancelActiveDownload,
                            onPauseDownloadId = viewModel::pauseDownload,
                            onResumeDownloadId = viewModel::resumeDownload,
                            onRetryDownloadId = viewModel::retryDownload,
                            onCancelDownloadId = viewModel::cancelDownload,
                            onRenameDownload = viewModel::renameDownload,
                            settings = uiState.settings,
                            onUpdateSettings = viewModel::applyAllSettings,
                            onPickCustomDownloadFolder = viewModel::selectCustomDownloadFolder,
                            onClearAllDownloads = viewModel::clearAllDownloads,
                            onRenewCloudDownload = viewModel::renewCloudDownload,
                            onRedownloadAllCloudVideos = viewModel::redownloadAllCloudVideos,
                            onOpenAppSettings = { viewModel.selectTab(ScreenTab.SETTINGS) },
                            onPlayOffline = { song ->
                                viewModel.playDownloadedSong(
                                    song = song,
                                    source = PortraitVideoSource.LIBRARY
                                )
                            },
                            onPlayOfflineWithQueue = { song, orderedQueue ->
                                viewModel.playDownloadedSong(
                                    song = song,
                                    orderedDownloadsQueue = orderedQueue,
                                    source = PortraitVideoSource.LIBRARY
                                )
                            },
                            onPlaySong = { song ->
                                viewModel.playSongOrPortraitShorts(
                                    song = song,
                                    source = PortraitVideoSource.LIBRARY,
                                    expandPlayer = true
                                )
                            },
                            onDeleteDownload = viewModel::deleteDownload,
                            onDeleteRecentHistoryItem = viewModel::deleteRecentHistoryItem,
                            onClearRecentHistory = viewModel::clearRecentHistory,
                            isDownloadsGridView = uiState.settings.isDownloadsGridView,
                            onToggleDownloadsGridView = viewModel::toggleDownloadsGridView,
                            isHistoryGridView = uiState.settings.isHistoryGridView,
                            onToggleHistoryGridView = viewModel::toggleHistoryGridView,
                            basimMode = uiState.settings.basimKarbalaiModeEnabled,
                            isTopChromeVisible = true,
                            topHeaderCollapsePx = { smoothScrollChrome.effectiveScreenHeaderCollapsePx },
                            onTopHeaderHeightMeasured = smoothScrollChrome::updateScreenHeaderMaxPx,
                            refreshSignal = uiState.tabRefreshSignal,
                            downloadsListState = downloadsListState,
                            downloadsGridState = downloadsGridState,
                            historyListState = historyListState,
                            historyGridState = historyGridState,
                            initialMediaFilterName = uiState.settings.libraryMediaFilterName,
                            onMediaFilterChange = viewModel::updateLibraryMediaFilterName,
                            initialSortNewestFirst = uiState.settings.librarySortNewestFirst,
                            onSortNewestFirstChange = viewModel::updateLibrarySortNewestFirst,
                            initialShowReels = uiState.settings.libraryShowReels,
                            onShowReelsChange = viewModel::updateLibraryShowReels,
                            onLoadMore = viewModel::refreshLibraryTab,
                            onRefresh = viewModel::refreshLibraryTab,
                            onGoToHome = { viewModel.selectTab(ScreenTab.HOME) },
                            onBack = viewModel::navigateBack,
                            highlightedLastPlayedSongId = uiState.highlightedLastPlayedSongId,
                            highlightedLastPlayedVideoId = uiState.highlightedLastPlayedVideoId,
                            hasResumeLastVideo = uiState.lastPlayedSong != null ||
                                playerState.currentSong != null ||
                                uiState.recentPlayed.isNotEmpty() ||
                                uiState.downloads.any { it.status == DownloadStatus.COMPLETED },
                            hasMiniPlayerVisible = playerState.currentSong != null && !playerState.isExpanded,
                            onResumeLastPlayedVideo = { viewModel.resumeLastPlayedVideo(preferLibraryDownloads = true) },
                            activeAddons = activeAddons,
                            vaultItemsCount = uiState.vaultItems.size,
                            vaultOpenMethod = uiState.vaultOpenMethod,
                            onOpenPrivateVault = { AddonLauncher.launchPrivateVault(context) },
                            onOpenMediaInfo = { mediaInfoTarget = it },
                            onShareMedia = viewModel::shareMediaTarget,
                            onShareMultipleMedia = viewModel::shareMediaTargets,
                            onMoveMediaToFolder = { moveFolderTarget = it },
                            onOpenAudioStudio = { AddonLauncher.launchAudioStudio(context, it) },
                            onOpenVideoEditor = { AddonLauncher.launchVideoEditor(context, it) },
                            onOpenProMontage = { AddonLauncher.launchMontageStudio(context, it) },
                            onHideMediaToVault = viewModel::hideMediaToVault,
                            onHideMultipleToVault = viewModel::hideMediaTargetsToVault
                        )
                    }

                    ScreenTab.NOTIFICATIONS -> {
                        NotificationsScreen(
                            notifications = uiState.notifications,
                            onNotificationClick = viewModel::markNotificationAsRead,
                            isTopChromeVisible = true,
                            topHeaderCollapsePx = { smoothScrollChrome.effectiveScreenHeaderCollapsePx },
                            onTopHeaderHeightMeasured = smoothScrollChrome::updateScreenHeaderMaxPx,
                            onBack = viewModel::navigateBack
                        )
                    }

                    ScreenTab.ABOUT -> {
                        AboutScreen(
                            currentUser = Firebase.auth.currentUser,
                            settings = uiState.settings,
                            onToggleRahmaRiadMode = { enabled ->
                                val prevMode = uiState.settings.activeArtistMode
                                viewModel.updateRahmaRiadModeEnabled(enabled)
                                val nextMode = when {
                                    enabled -> ArtistMode.RAHMA_RIAD
                                    prevMode == ArtistMode.BASIM_KARBALAI -> ArtistMode.BASIM_KARBALAI
                                    else -> ArtistMode.NEUTRAL
                                }
                                if (prevMode != nextMode) {
                                    restartAppForArtistSwitch(activity, viewModel)
                                }
                            },
                            onToggleBasimKarbalaiMode = { enabled ->
                                val prevMode = uiState.settings.activeArtistMode
                                viewModel.updateBasimKarbalaiModeEnabled(enabled)
                                val nextMode = when {
                                    enabled -> ArtistMode.BASIM_KARBALAI
                                    prevMode == ArtistMode.RAHMA_RIAD -> ArtistMode.RAHMA_RIAD
                                    else -> ArtistMode.NEUTRAL
                                }
                                if (prevMode != nextMode) {
                                    restartAppForArtistSwitch(activity, viewModel)
                                }
                            },
                            onSelectGeneralMode = {
                                val prevMode = uiState.settings.activeArtistMode
                                if (prevMode != ArtistMode.NEUTRAL) {
                                    viewModel.selectGeneralArtistMode()
                                    restartAppForArtistSwitch(activity, viewModel)
                                }
                            },
                            onUpdateSettings = { updated -> viewModel.applyAllSettings(updated) },
                            onSignOut = viewModel::signOutUserAccount,
                            onPromptSignIn = { viewModel.selectTab(ScreenTab.SETTINGS) },
                            onNavigateToSettings = { viewModel.selectTab(ScreenTab.SETTINGS) },
                            onBack = viewModel::navigateBack
                        )
                    }

                    ScreenTab.SETTINGS -> {
                        val settingsPrayerConfig by viewModel.prayerSettings.collectAsState()
                        SettingsScreen(
                            settings = uiState.settings,
                            localFiles = uiState.localFiles,
                            downloadsStorageSizeFormatted = uiState.downloadsStorageSizeFormatted,
                            authUser = uiState.authUser,
                            onAuthSuccess = viewModel::onUserSignedIn,
                            onYouTubeAuthorized = viewModel::onYouTubeAuthorized,
                            onOpenYouTubeChannel = viewModel::openYouTubeChannelFeed,
                            onSignOut = viewModel::signOutUserAccount,
                            onToggleRahmaRiadMode = { enabled ->
                                val prevMode = uiState.settings.activeArtistMode
                                viewModel.updateRahmaRiadModeEnabled(enabled)
                                val nextMode = when {
                                    enabled -> ArtistMode.RAHMA_RIAD
                                    prevMode == ArtistMode.BASIM_KARBALAI -> ArtistMode.BASIM_KARBALAI
                                    else -> ArtistMode.NEUTRAL
                                }
                                if (prevMode != nextMode) {
                                    restartAppForArtistSwitch(activity, viewModel)
                                }
                            },
                            onToggleBasimKarbalaiMode = { enabled ->
                                val prevMode = uiState.settings.activeArtistMode
                                viewModel.updateBasimKarbalaiModeEnabled(enabled)
                                val nextMode = when {
                                    enabled -> ArtistMode.BASIM_KARBALAI
                                    prevMode == ArtistMode.RAHMA_RIAD -> ArtistMode.RAHMA_RIAD
                                    else -> ArtistMode.NEUTRAL
                                }
                                if (prevMode != nextMode) {
                                    restartAppForArtistSwitch(activity, viewModel)
                                }
                            },
                            onSelectGeneralMode = {
                                val prevMode = uiState.settings.activeArtistMode
                                if (prevMode != ArtistMode.NEUTRAL) {
                                    viewModel.selectGeneralArtistMode()
                                    restartAppForArtistSwitch(activity, viewModel)
                                }
                            },
                            onSaveAllSettings = { updated ->
                                val prevMode = uiState.settings.activeArtistMode
                                viewModel.applyAllSettings(updated)
                                if (prevMode != updated.activeArtistMode) {
                                    restartAppForArtistSwitch(activity, viewModel)
                                }
                            },
                            onResetAllSettings = {
                                val prevMode = uiState.settings.activeArtistMode
                                viewModel.resetAllSettings()
                                if (prevMode != AppSettings().activeArtistMode) {
                                    restartAppForArtistSwitch(activity, viewModel)
                                }
                            },
                            onDeleteLocalFile = { id ->
                                viewModel.deleteLocalFile(id) { req ->
                                    runCatching { localFileDeleteLauncher.launch(req) }
                                }
                            },
                            onClearAllLocalFiles = viewModel::clearAllLocalFiles,
                            onPlayLocalFile = viewModel::playLocalFile,
                            onOpenLocalMediaHub = viewModel::openLocalMediaTab,
                            onImportLocalMediaUris = viewModel::importPickedMediaUris,
                            onLocalFolderGranted = viewModel::onLocalFolderGranted,
                            onDownloadFolderSelected = viewModel::selectCustomDownloadFolder,
                            onClearAllDownloads = viewModel::clearAllDownloads,
                            cloudPendingDownloadsCount = uiState.downloads.count { it.isCloudOnly },
                            isSignedIn = uiState.authUser != null,
                            onRedownloadAllCloudVideos = viewModel::redownloadAllCloudVideos,
                            onOpenAbout = { viewModel.selectTab(ScreenTab.ABOUT) },
                            onResetUsageHints = viewModel::resetUsageHints,
                            onOpenEqualizer = { AddonLauncher.launchAudioEqualizer(context) },
                            activeAddonsCount = AppAddonId.availableStoreEntries.count { uiState.addonStates[it]?.isActive == true },
                            installedAddonsCount = AppAddonId.availableStoreEntries.count { uiState.addonStates[it]?.isInstalled == true },
                            totalAddonsCount = AppAddonId.availableStoreEntries.size,
                            onOpenAddonsStore = { viewModel.selectTab(ScreenTab.ADDONS) },
                            hasAppLockPin = uiState.hasAppLockPin,
                            onConfigureAppLockPin = { pin -> viewModel.configureAppLockPinAndEnable(pin) },
                            onToggleAppLock = viewModel::updateAppLockEnabled,
                            onToggleAppLockBiometric = viewModel::updateAppLockBiometricEnabled,
                            onTogglePipAutoEnter = viewModel::updatePipAutoEnterEnabled,
                            onOpenSmartCleaner = { AddonLauncher.launchSmartCleaner(context) },
                            onYouTubeSessionChanged = viewModel::onYouTubeSessionStatusChanged,
                            prayerSettings = settingsPrayerConfig,
                            onUpdatePrayerSettings = viewModel::updatePrayerSettings,
                            onSelectPrayerCity = viewModel::selectPrayerCity,
                            onDetectPrayerLocation = viewModel::detectPrayerCityFromLocation,
                            onTestPrayerPreviewNow = { viewModel.triggerPrayerPreviewNow(playAdhanImmediately = false) },
                            onTestPrayerAdhanNow = { viewModel.triggerPrayerPreviewNow(playAdhanImmediately = true) },
                            onOpenPrayerTimesScreen = { viewModel.selectTab(ScreenTab.PRAYER_TIMES) },
                            isTopChromeVisible = true,
                            topHeaderCollapsePx = { smoothScrollChrome.effectiveScreenHeaderCollapsePx },
                            onTopHeaderHeightMeasured = smoothScrollChrome::updateScreenHeaderMaxPx,
                            onBack = viewModel::navigateBack
                        )
                    }

                    ScreenTab.PRAYER_TIMES -> {
                        val prayerSettings by viewModel.prayerSettings.collectAsState()
                        val prayerSchedule by viewModel.prayerSchedule.collectAsState()
                        val nextPrayerInfo by viewModel.nextPrayerInfo.collectAsState()
                        val prayerHijriDate by viewModel.prayerHijriDate.collectAsState()
                        val prayerTodayOccasion by viewModel.prayerTodayOccasion.collectAsState()
                        val prayerDuaLibraryState by viewModel.prayerDuaLibraryState.collectAsState()
                        PrayerTimesScreen(
                            settings = prayerSettings,
                            schedule = prayerSchedule,
                            nextPrayer = nextPrayerInfo,
                            hijriDate = prayerHijriDate,
                            todayOccasion = prayerTodayOccasion,
                            onSelectCity = viewModel::selectPrayerCity,
                            onDetectLocation = viewModel::detectPrayerCityFromLocation,
                            onTogglePrayerEnabled = viewModel::toggleSinglePrayerEnabled,
                            onTestPrayerOverlayNow = { viewModel.triggerPrayerPreviewNow(playAdhanImmediately = false) },
                            onPlayOccasionLive = { src -> viewModel.choosePrayerKarbalaLive(src) },
                            onSpeakDuaAudio = viewModel::speakPrayerDuaAudio,
                            onOpenPrayerSettings = { viewModel.selectTab(ScreenTab.SETTINGS) },
                            onBack = viewModel::navigateBack,
                            duaLibraryState = prayerDuaLibraryState,
                            onPlayRecordedDua = viewModel::playRecordedPrayerDua,
                            onToggleDuaPlayPause = viewModel::toggleRecordedPrayerDuaPlayPause,
                            onStopDuaAudio = viewModel::stopPrayerDuaAudio,
                            onDownloadDua = viewModel::downloadRecordedPrayerDua,
                            onCancelDuaDownload = viewModel::cancelPrayerDuaDownload,
                            onDeleteDownloadedDua = viewModel::deleteDownloadedPrayerDua,
                            onSpeakDuaTextOnly = viewModel::speakPrayerDuaTextOnly,
                            onToggleBackgroundAdhan = { enabled ->
                                viewModel.updatePrayerSettings { it.copy(backgroundAdhanEnabled = enabled) }
                            },
                            onRefreshPrayerTimes = viewModel::refreshPrayerTimesNow
                        )
                    }

                    ScreenTab.ADDONS -> {
                        val addonProgress by viewModel.addonInstallProgress.collectAsState()
                        AddonsStoreScreen(
                            addonStates = uiState.addonStates,
                            installProgressMap = addonProgress,
                            payloadBytesByAddon = viewModel.addonPayloadBytes,
                            vaultItemsCount = uiState.vaultItems.size,
                            vaultOpenMethod = uiState.vaultOpenMethod,
                            onSelectVaultOpenMethod = viewModel::setVaultOpenMethod,
                            onInstallAddon = viewModel::installAddon,
                            onToggleAddon = viewModel::setAddonEnabled,
                            onUninstallAddon = viewModel::uninstallAddon,
                            onLaunchAddon = { addonId ->
                                AddonLauncher.launchAddon(context, addonId)
                            },
                            onRefreshStorageMetrics = viewModel::refreshAddonStorageMetrics,
                            onShortcutFeedback = { msg ->
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                            },
                            onBack = viewModel::navigateBack
                        )
                    }
                    }
                    }
                }
            }
        }

        mediaInfoTarget?.let { target ->
            MediaInfoDetailDialog(
                target = target,
                onShare = {
                    mediaInfoTarget = null
                    viewModel.shareMediaTarget(target)
                },
                onDismiss = { mediaInfoTarget = null }
            )
        }

        moveFolderTarget?.let { target ->
            MoveFolderDialog(
                target = target,
                onConfirmMove = { folderName ->
                    moveFolderTarget = null
                    viewModel.moveMediaTargetToFolder(target, folderName)
                },
                onDismiss = { moveFolderTarget = null }
            )
        }

        // All 6 Add-ons now run inside their own dedicated isolated Activities via AddonLauncher!

        if (showBluetoothDialog) {
            BluetoothAudioDialog(
                devices = uiState.bluetoothDevices,
                connectedDeviceName = uiState.bluetoothConnectedName,
                isBluetoothEnabled = uiState.isBluetoothEnabled,
                connectingDeviceId = uiState.connectingBluetoothDeviceId,
                onToggleBluetooth = {
                    viewModel.toggleBluetoothPower(
                        onLaunchSystemEnable = {
                            runCatching {
                                bluetoothActionLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                            }.onFailure {
                                runCatching {
                                    bluetoothActionLauncher.launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                }
                            }
                        },
                        onOpenSystemBluetoothSettings = {
                            runCatching {
                                bluetoothActionLauncher.launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            }.onFailure {
                                viewModel.openSystemBluetoothSettings()
                            }
                        }
                    )
                },
                onConnectDevice = { device ->
                    viewModel.connectBluetoothDevice(
                        device = device,
                        onOpenSystemBluetoothSettings = {
                            runCatching {
                                bluetoothActionLauncher.launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            }.onFailure {
                                viewModel.openSystemBluetoothSettings()
                            }
                        }
                    )
                },
                onRenameDevice = viewModel::renameBluetoothDevice,
                onRefresh = viewModel::refreshBluetoothDevices,
                onOpenSystemBluetoothSettings = {
                    showBluetoothDialog = false
                    viewModel.openSystemBluetoothSettings()
                },
                onDismiss = { showBluetoothDialog = false },
                showUsageHint = !uiState.settings.seenUsageHints.contains(UsageHintType.BLUETOOTH_MANAGER.id),
                onDismissUsageHint = { viewModel.markUsageHintSeen(UsageHintType.BLUETOOTH_MANAGER) }
            )
        }

        if (showNotificationsDialog && !playerState.isExpanded) {
            NotificationsPopupDialog(
                notifications = uiState.notifications,
                unreadCount = uiState.unreadNotificationsCount,
                onNotificationClick = viewModel::markNotificationAsRead,
                onMarkAllRead = viewModel::markAllNotificationsAsRead,
                onDismiss = { showNotificationsDialog = false }
            )
        }

        if (showSubscriptionsDialog && !playerState.isExpanded) {
            SubscriptionsPopupDialog(
                subscribedChannels = uiState.subscribedChannels,
                onOpenChannel = { channel ->
                    val target = channel.channelId.ifBlank { channel.handle }.ifBlank { channel.title }
                    viewModel.openYouTubeChannelFeed(target, channel.title)
                },
                onUnsubscribe = viewModel::unsubscribeFromChannelSummary,
                onRefresh = viewModel::refreshLibraryTab,
                onDismiss = { showSubscriptionsDialog = false }
            )
        }

        if (showFavoritesDialog && !playerState.isExpanded) {
            FavoritesPopupDialog(
                allSongs = uiState.allSongs,
                favoriteIds = uiState.favoriteIds,
                favoriteSongs = uiState.favoriteSongs,
                dislikedSongs = uiState.dislikedSongs,
                basimMode = uiState.settings.basimKarbalaiModeEnabled,
                onSongClick = { song ->
                    viewModel.playSongOrPortraitShorts(
                        song = song,
                        source = PortraitVideoSource.LIBRARY,
                        expandPlayer = true
                    )
                },
                onRemoveFavorite = viewModel::toggleFavorite,
                onDownloadClick = viewModel::promptDownload,
                onUndoDislike = viewModel::undoDislikeSong,
                onExploreSongs = { viewModel.selectTab(ScreenTab.HOME) },
                onLoadMore = viewModel::loadMoreChannelMedia,
                onRefresh = viewModel::refreshLibraryTab,
                initialIsGridView = uiState.settings.isFavoritesGridView,
                onToggleGridView = viewModel::updateFavoritesGridView,
                initialSortNewestFirst = uiState.settings.favoritesSortNewestFirst,
                onSortOrderChange = viewModel::updateFavoritesSortNewestFirst,
                onDismiss = { showFavoritesDialog = false }
            )
        }

        if (showPlaylistsDialog && !playerState.isExpanded) {
            val playlistSongPool = remember(
                uiState.allSongs,
                uiState.cachedChannelSongs,
                uiState.favoriteSongs,
                uiState.recentPlayed,
                uiState.channelState.videos,
                uiState.channelState.playlistVideosCache
            ) {
                (uiState.allSongs +
                    uiState.cachedChannelSongs +
                    uiState.favoriteSongs +
                    uiState.recentPlayed.map { it.song } +
                    uiState.channelState.videos +
                    uiState.channelState.playlistVideosCache.values.flatten()).distinctBy { it.id }
            }
            PlaylistsPopupDialog(
                playlists = uiState.playlists,
                playlistItems = uiState.playlistItems,
                allSongs = playlistSongPool,
                basimMode = uiState.settings.basimKarbalaiModeEnabled,
                onCreatePlaylist = viewModel::createPlaylist,
                onDeletePlaylist = viewModel::deletePlaylist,
                onRemoveSongFromPlaylist = viewModel::removeSongFromPlaylist,
                onPlayPlaylist = viewModel::playPlaylist,
                onPlaySong = { song ->
                    viewModel.playSongOrPortraitShorts(
                        song = song,
                        source = PortraitVideoSource.LIBRARY,
                        expandPlayer = true
                    )
                },
                onPlaySongInPlaylist = viewModel::playSongFromPlaylist,
                onDownloadPlaylist = { title, songs ->
                    showPlaylistsDialog = false
                    pendingBatchPlaylist = title to songs
                },
                onLoadMore = {},
                onRefresh = viewModel::refreshLibraryTab,
                initialSortMode = uiState.settings.playlistsSortMode,
                onSortModeChange = viewModel::updatePlaylistsSortMode,
                initialLayoutMode = uiState.settings.playlistsLayoutMode,
                onLayoutModeChange = viewModel::updatePlaylistsLayoutMode,
                onDismiss = { showPlaylistsDialog = false }
            )
        }

        // Download Choice Dialog
        val pendingDownloadSong = uiState.songToDownload
        if (pendingDownloadSong != null) {
            DownloadDialog(
                song = pendingDownloadSong,
                settings = uiState.settings,
                onDismiss = viewModel::dismissDownloadPrompt,
                onRememberDefaultType = viewModel::updateDefaultDownloadType,
                onSavePreferences = viewModel::updateDownloadPreferences,
                onConfirmDownload = { song, type, videoQ, audioQ ->
                    viewModel.startDownload(song, type, videoQ, audioQ)
                },
                onConfirmDownloadWithHeight = { song, type, videoQ, targetHeightPx, audioQ ->
                    viewModel.startDownload(
                        song = song,
                        type = type,
                        videoQuality = videoQ,
                        audioQuality = audioQ,
                        targetHeightPx = targetHeightPx
                    )
                }
            )
        }

        // Duplicate Video Download Confirmation Dialog
        val duplicatePrompt = uiState.duplicateDownloadPrompt
        if (duplicatePrompt != null) {
            AlertDialog(
                onDismissRequest = viewModel::dismissDuplicateDownloadPrompt,
                containerColor = customTheme.surface,
                titleContentColor = customTheme.textPrimary,
                textContentColor = customTheme.textSecondary,
                modifier = Modifier.testTag("duplicate_download_dialog"),
                title = {
                    Text(
                        text = "يوجد هذا الفيديو مسبقاً",
                        fontWeight = FontWeight.Bold,
                        color = customTheme.textPrimary
                    )
                },
                text = {
                    Text(
                        text = "يوجد هذا الفيديو مسبقاً في مجلد «${duplicatePrompt.existingFolderName}»:\n\n«${duplicatePrompt.existingTitle}»\n\nهل تريد تشغيل الفيديو الموجود أم الإلغاء؟",
                        color = customTheme.textSecondary,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = viewModel::playExistingDuplicateVideo,
                        colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("duplicate_download_play_video_button")
                    ) {
                        Text(
                            text = "تشغيل الفيديو",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = viewModel::dismissDuplicateDownloadPrompt,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("duplicate_download_cancel_button")
                    ) {
                        Text(
                            text = "إلغاء",
                            color = customTheme.textPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            )
        }

        // Continuous GPU-Accelerated Draggable Player Overlay (tracks finger seamlessly without pausing playback or showing static thumbnails)
        val overlayActiveSong = playerState.currentSong
        if (isPlayerOverlayMounted && overlayActiveSong != null) {
            val activeSong = overlayActiveSong
            val activeSongDownloadState = remember(
                activeSong.id,
                activeSong.youtubeVideoId,
                uiState.activeDownloadsMap,
                uiState.downloads
            ) {
                val ytId = activeSong.youtubeVideoId.trim()
                val liveMatch = uiState.activeDownloadsMap.values.firstOrNull { dl ->
                    (dl.status == com.example.model.DownloadStatus.DOWNLOADING ||
                        dl.status == com.example.model.DownloadStatus.PAUSED) &&
                        (dl.song.id == activeSong.id ||
                            (ytId.isNotBlank() && dl.song.youtubeVideoId.equals(ytId, ignoreCase = true)))
                }
                liveMatch ?: uiState.downloads.firstOrNull { dl ->
                    (dl.status == com.example.model.DownloadStatus.DOWNLOADING ||
                        dl.status == com.example.model.DownloadStatus.PAUSED) &&
                        (dl.songId == activeSong.id ||
                            (ytId.isNotBlank() && dl.youtubeVideoId.equals(ytId, ignoreCase = true)))
                }?.let { pausedRow ->
                    com.example.model.DownloadProgressState(
                        song = activeSong,
                        downloadType = pausedRow.downloadType,
                        percent = pausedRow.progressPercent,
                        downloadedBytes = pausedRow.downloadedBytes,
                        totalBytes = pausedRow.totalBytes,
                        speedBytesPerSec = 0L,
                        isPaused = pausedRow.status == com.example.model.DownloadStatus.PAUSED,
                        downloadId = pausedRow.id,
                        status = pausedRow.status
                    )
                }
            }
            val playerSameChannelMap by viewModel.playerSameChannelSuggestions.collectAsState()
            val isLoadingPlayerSameChannel by viewModel.isLoadingPlayerSameChannel.collectAsState()
            val basePlayerSuggestionQueue by viewModel.basePlayerSuggestionQueue.collectAsState()
            val activePlayerSuggestionFilter = remember(uiState.settings.playerSuggestionFilterKey) {
                com.example.ui.components.PlayerSuggestionFilter.fromKey(uiState.settings.playerSuggestionFilterKey)
            }
            val memoizedUpNextSongs = remember(
                basePlayerSuggestionQueue,
                playerState.queueSongs,
                uiState.allSongs,
                uiState.settings.basimKarbalaiModeEnabled
            ) {
                (basePlayerSuggestionQueue.ifEmpty { playerState.queueSongs }.ifEmpty { uiState.allSongs }).let { list ->
                    if (uiState.settings.basimKarbalaiModeEnabled) {
                        com.example.data.RahmaCatalog.filterForBasimMode(list)
                    } else {
                        list
                    }
                }
            }
            val memoizedPlayerCatalogSongs = remember(
                uiState.allSongs,
                uiState.cachedChannelSongs
            ) {
                (uiState.allSongs + uiState.cachedChannelSongs).distinctBy { it.id }
            }
            val memoizedCompletedDownloadedSongs = remember(
                uiState.downloads,
                uiState.allSongs
            ) {
                viewModel.buildAllCompletedDownloadedSongs(
                    downloads = uiState.downloads,
                    allSongs = uiState.allSongs
                )
            }
            val memoizedSubscribedChannelKeys = remember(uiState.subscribedChannels) {
                buildSet {
                    uiState.subscribedChannels.forEach { ch ->
                        if (ch.channelId.isNotBlank()) add(ch.channelId)
                        if (ch.title.isNotBlank()) add(ch.title)
                    }
                }
            }
            val memoizedRecentChannelKeys = remember(uiState.recentPlayed) {
                uiState.recentPlayed
                    .mapNotNull { com.example.data.RahmaCatalog.displayChannelName(it.song).takeIf(String::isNotBlank) }
                    .toSet()
            }
            val memoizedRecentSongIds = remember(uiState.recentPlayed) {
                uiState.recentPlayed.map { it.song.id }.toSet()
            }
            val activeSameChannelFetchedSongs = remember(
                activeSong.id,
                activeSong.channelId,
                activeSong.channelHandle,
                playerSameChannelMap
            ) {
                val key = viewModel.resolvePlayerChannelSuggestionKey(activeSong)
                playerSameChannelMap[key].orEmpty()
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val p = readExpandFraction()
                        if (p > 0.01f) {
                            drawRect(Color.Black.copy(alpha = (p * 0.25f).coerceIn(0f, 0.25f)))
                        }
                    }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = readExpandFraction()
                        translationY = (1f - p) * dockedTopY
                        val scale = 0.86f + (0.14f * p)
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        alpha = 1f
                        clip = p < 0.999f
                        shape = if (p < 0.999f) {
                            RoundedCornerShape(topStart = ((1f - p) * 16f).dp, topEnd = ((1f - p) * 16f).dp)
                        } else {
                            RectangleShape
                        }
                    }
            ) {
                val activeSongCommentsFlow = remember(activeSong.id) {
                    viewModel.observeReelComments(activeSong.id)
                }
                YouTubePlayer(
                    song = activeSong,
                    exoPlayer = activePlayer,
                    isPlaying = playerState.isPlaying || playerState.playWhenReady,
                    isBuffering = playerState.isBuffering,
                    isResolvingStream = playerState.isResolvingStream,
                    playbackError = playerState.playbackError,
                    recoveryStatusMessage = playerState.recoveryStatusMessage,
                    fallbackEmbedUrl = playerState.fallbackEmbedUrl,
                    useWebFallback = playerState.useWebFallback,
                    snifferTargetUrl = playerState.snifferTargetUrl,
                    isFullscreen = playerState.isFullscreen,
                    activeQuality = playerState.activeQualityOverride ?: uiState.settings.preferredQuality,
                    availableQualityHeights = playerState.availableQualityHeights,
                    isDiscoveringQualities = playerState.isDiscoveringQualities,
                    activeQualityHeightPx = playerState.activeQualityHeightPx,
                    actualPlayingHeightPx = playerState.actualPlayingHeightPx,
                    isVideoMode = playerState.isVideoMode,
                    currentPositionSeconds = 0,
                    durationSeconds = activeSong.durationSeconds,
                    bufferedFraction = 0f,
                    isCachingPlaybackAhead = false,
                    playbackProgressFlow = viewModel.playbackProgressState,
                        playbackSpeed = playerState.playbackSpeed,
                        voiceEffect = playerState.voiceEffect,
                        voiceToneSlider = playerState.voiceToneSlider,
                        echoStrengthPercent = playerState.echoStrengthPercent,
                        echoSpacePercent = playerState.echoSpacePercent,
                        basimMode = uiState.settings.basimKarbalaiModeEnabled,
                        isLooping = playerState.isLooping,
                        isShuffle = playerState.isShuffle,
                        isAutoPlayNext = uiState.settings.autoPlayNext,
                        defaultDownloadType = uiState.settings.defaultDownloadType,
                        isLyricsExpanded = playerState.isLyricsExpanded,
                        isFavorite = uiState.favoriteIds.contains(activeSong.id),
                        videoAspectMode = uiState.settings.videoAspectMode,
                        playlists = uiState.playlists,
                        upNextSongs = memoizedUpNextSongs,
                        allCatalogSongs = memoizedPlayerCatalogSongs,
                        downloadedSongs = memoizedCompletedDownloadedSongs,
                        favoriteIds = uiState.favoriteIds,
                        likedIds = uiState.likedIds,
                        dislikedIds = uiState.dislikedIds,
                        subscribedChannelKeys = memoizedSubscribedChannelKeys,
                        recentPlayedChannelKeys = memoizedRecentChannelKeys,
                        recentPlayedSongIds = memoizedRecentSongIds,
                        sameChannelFetchedSongs = activeSameChannelFetchedSongs,
                        isLoadingSameChannelSongs = isLoadingPlayerSameChannel,
                        onRequestSameChannelSongs = viewModel::loadSameChannelSuggestionsForPlayer,
                        selectedSuggestionFilter = activePlayerSuggestionFilter,
                        onSelectSuggestionFilter = { filter -> viewModel.updatePlayerSuggestionFilter(filter.key) },
                        onSyncFilteredQueue = { queue -> viewModel.syncPlayerQueueFromSuggestionFilter(activeSong, queue) },
                        activeQueueSongs = playerState.queueSongs,
                        commentsFlow = activeSongCommentsFlow,
                    onClose = { viewModel.setExpanded(false) },
                    onToggleFullscreen = viewModel::toggleFullscreen,
                    onRetryPlayback = viewModel::retryCurrentPlayback,
                    onChangeQuality = { quality ->
                        viewModel.changeActivePlaybackQuality(quality, persistToSettings = true)
                    },
                    onSelectQualityHeight = { heightPx ->
                        viewModel.changeActivePlaybackQualityHeight(heightPx, persistToSettings = true)
                    },
                    onOpenQualityMenu = viewModel::refreshAvailableQualitiesForCurrentSong,
                    onLowerQuality = viewModel::lowerPlaybackQualityOneStep,
                    onStreamCaptured = viewModel::onSniffedStreamCaptured,
                    onSnifferFailed = viewModel::onSnifferFailed,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSeekTo = viewModel::seekTo,
                    onSeekPreview = viewModel::previewSeekPositionForRollingCache,
                    onPlayNext = viewModel::playNextSong,
                    onPlayPrevious = viewModel::playPreviousSong,
                    onToggleVideoAudio = viewModel::toggleVideoAudioMode,
                    onCycleSpeed = viewModel::cyclePlaybackSpeed,
                    onSetPlaybackSpeed = viewModel::setPlaybackSpeed,
                    onSelectVoiceEffect = viewModel::setAudioVoiceEffect,
                    onUpdateVoiceToneSlider = viewModel::updateVoiceToneSlider,
                    onResetVoiceToneSlider = viewModel::resetVoiceToneSlider,
                    onUpdateEchoSettings = viewModel::updateEchoSettings,
                    onResetEchoSettings = viewModel::resetEchoSettings,
                    volumeBoostEnabled = uiState.settings.volumeBoostEnabled,
                    volumeBoostPercent = uiState.settings.volumeBoostPercent,
                    audioFrequencyPercent = uiState.settings.audioFrequencyPercent,
                    volumeBoostScope = uiState.settings.volumeBoostScope,
                    onUpdateVolumeBoost = viewModel::updateVolumeBoostSettings,
                    onResetVolumeBoost = viewModel::resetVolumeBoostSettings,
                    isUpcomingPremiere = playerState.isUpcomingPremiere,
                    premiereStartTimeMs = playerState.premiereStartTimeMs,
                    premiereStatusMessage = playerState.premiereStatusMessage,
                    onRefreshPremiere = viewModel::refreshUpcomingPremiereNow,
                    onRemindPremiere = { viewModel.savePremiereReminder(activeSong) },
                    onToggleLoop = viewModel::toggleLoop,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onSelectPlayNextMode = viewModel::selectPlayNextMode,
                    onDisableRepeatAndAutoNext = viewModel::disableRepeatAndAutoNext,
                    onToggleLyrics = viewModel::toggleLyricsExpanded,
                    onFavoriteToggle = { viewModel.toggleFavorite(activeSong) },
                    onDislike = { viewModel.dislikeSong(activeSong) },
                    onAddComment = viewModel::addReelComment,
                    onOpenExternalUrl = viewModel::openUrlInExternalBrowser,
                    onToggleFeatured = { viewModel.toggleFeatured(activeSong) },
                    onDownloadClick = { viewModel.promptDownload(activeSong) },
                    activeDownloadState = activeSongDownloadState,
                    onPauseDownload = viewModel::pauseDownload,
                    onResumeDownload = viewModel::resumeDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onDeleteDownloadedSong = { viewModel.deleteDownloadedSong(activeSong) },
                    onChangeDefaultDownloadType = viewModel::updateDefaultDownloadType,
                    downloadQuality = uiState.settings.downloadQuality,
                    audioDownloadQuality = uiState.settings.audioDownloadQuality,
                    onChangeDownloadQuality = viewModel::updateDownloadQuality,
                    onChangeAudioDownloadQuality = viewModel::updateAudioDownloadQuality,
                    onConfirmDownloadWithOptions = { type, videoQ, audioQ, rememberChoice ->
                        val storedType = if (rememberChoice) {
                            if (type == com.example.model.DownloadType.AUDIO_ONLY) "AUDIO_ONLY" else "FULL_VIDEO"
                        } else {
                            "ASK"
                        }
                        viewModel.updateDownloadPreferences(storedType, videoQ, audioQ)
                        viewModel.startDownload(activeSong, type, videoQ, audioQ)
                    },
                    onAddToPlaylist = viewModel::addSongToPlaylist,
                    onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                    onSelectUpNextSong = { nextSong -> viewModel.playSong(nextSong, expandPlayer = true) },
                    onReorderQueue = viewModel::reorderQueue,
                    isDisliked = uiState.dislikedIds.contains(activeSong.id) ||
                        (activeSong.youtubeVideoId.isNotBlank() && uiState.dislikedIds.contains(activeSong.youtubeVideoId)),
                    isChannelSubscribed = viewModel.isChannelSubscribed(activeSong),
                    isLoadingComments = uiState.loadingCommentsIds.contains(activeSong.id),
                    onToggleSubscribe = { viewModel.toggleChannelSubscription(activeSong) },
                    onOpenChannel = { chId, chName ->
                        viewModel.setExpanded(false)
                        viewModel.openYouTubeChannelFeed(chId, chName)
                    },
                    onOpenChannelWithVideo = { chId, chName, vid ->
                        viewModel.setExpanded(false)
                        viewModel.openYouTubeChannelFeed(chId, chName, vid)
                    },
                    externalExpandFraction = 1f,
                    isInteractiveDockTransition = true,
                    isDragTransitionActive = isInteractivePlayerDrag,
                    onMinimizeDragDelta = { deltaY ->
                        if (!isInteractivePlayerDrag) {
                            isInteractivePlayerDrag = true
                            lastPlayerDragDeltaY = 0f
                            AppCacheManager.cancelAllBackgroundPrefetches()
                        }
                        if (deltaY != 0f) lastPlayerDragDeltaY = deltaY
                        val base = if (interactiveDragProgress >= 0f) interactiveDragProgress else playerExpandProgress.value
                        interactiveDragProgress = (base - (deltaY / dockTravelPx)).coerceIn(0f, 1f)
                    },
                    onMinimizeDragEnd = { shouldMinimize ->
                        val releaseP = readExpandFraction()
                        val minimizeNow = when {
                            lastPlayerDragDeltaY < -3f -> false
                            lastPlayerDragDeltaY > 4f && releaseP < 0.90f -> true
                            else -> shouldMinimize || releaseP < 0.72f
                        }
                        lastPlayerDragDeltaY = 0f
                        playerExpandScope.launch {
                            playerExpandProgress.snapTo(releaseP)
                            interactiveDragProgress = -1f
                            isInteractivePlayerDrag = false
                            if (minimizeNow) {
                                viewModel.setExpanded(false)
                            }
                            playerExpandProgress.animateTo(
                                targetValue = if (minimizeNow) 0f else 1f,
                                animationSpec = tween(
                                    durationMillis = 480,
                                    easing = FastOutSlowInEasing
                                )
                            )
                        }
                    },
                    showUsageHint = !uiState.settings.seenUsageHints.contains(UsageHintType.PLAYER_SWIPE_AND_TOOLS.id),
                    onDismissUsageHint = { viewModel.markUsageHintSeen(UsageHintType.PLAYER_SWIPE_AND_TOOLS) },
                    showOverflowHint = !uiState.settings.seenUsageHints.contains(UsageHintType.PLAYER_OVERFLOW_TOOLS.id),
                    onDismissOverflowHint = { viewModel.markUsageHintSeen(UsageHintType.PLAYER_OVERFLOW_TOOLS) },
                    showQueueHint = !uiState.settings.seenUsageHints.contains(UsageHintType.QUEUE_REORDER_AND_NEXT.id),
                    onDismissQueueHint = { viewModel.markUsageHintSeen(UsageHintType.QUEUE_REORDER_AND_NEXT) },
                    isDownloaded = downloadedSongIds.contains(activeSong.id) ||
                        (activeSong.youtubeVideoId.isNotBlank() && downloadedSongIds.contains(activeSong.youtubeVideoId)),
                    rememberPlaybackPosition = uiState.settings.rememberPlaybackPosition,
                    onToggleRememberPlaybackPosition = { enabled ->
                        viewModel.updateRememberPosition(enabled)
                    },
                    isUpNextGridView = uiState.settings.isPlayerUpNextGridView,
                    onToggleUpNextGridView = { viewModel.togglePlayerUpNextGridView() },
                    gestureControlsEnabled = uiState.settings.playerGestureControlsEnabled,
                    onToggleGestureControls = viewModel::setPlayerGestureControlsEnabled,
                    initialShowInVideoCaptions = uiState.settings.playerCaptionsEnabled,
                    onToggleInVideoCaptions = viewModel::updatePlayerCaptionsEnabled,
                    subtitleCues = playerState.subtitleCues,
                    availableCaptionTracks = playerState.availableCaptionTracks,
                    selectedCaptionTrack = playerState.selectedCaptionTrack,
                    isLoadingCaptions = playerState.isLoadingCaptions,
                    onSelectCaptionTrack = viewModel::selectCaptionTrack,
                    equalizerSummary = if (uiState.settings.equalizerEnabled) {
                        uiState.settings.equalizerPreset.titleArabic
                    } else {
                        "إيقاف"
                    },
                    onOpenEqualizer = {
                        if (AppAddonId.AUDIO_EQUALIZER in activeAddons) {
                            AddonLauncher.launchAudioEqualizer(context)
                        } else {
                            viewModel.showSnackbar("ثبّت أو فعّل إضافة «المعادل الصوتي» من قسم الإضافات أولاً")
                        }
                    },
                    playerButtonLayout = uiState.settings.playerButtonLayout,
                    onUpdatePlayerButtonLayout = viewModel::updatePlayerButtonLayout,
                    isBluetoothEnabled = uiState.isBluetoothEnabled,
                    bluetoothConnectedName = uiState.bluetoothConnectedName,
                    onOpenBluetooth = openBluetoothManager,
                    onEnterPip = onRequestEnterPip,
                    abLoopStartMs = playerState.abLoopStartMs,
                    abLoopEndMs = playerState.abLoopEndMs,
                    onToggleAbLoop = viewModel::toggleAbLoopPoint,
                    onClearAbLoop = { viewModel.clearAbLoop(showFeedback = true) },
                    onCaptureSnapshot = viewModel::captureCurrentVideoSnapshot,
                    onEnterCarMode = { viewModel.setCarMode(true) },
                    onEditAndDesignVideo = {
                        resolveMediaTargetForSong(activeSong)?.let {
                            AddonLauncher.launchMontageStudio(context, it)
                        }
                    },
                    onConvertVideoToMp3 = {
                        resolveMediaTargetForSong(activeSong)?.let {
                            AddonLauncher.launchAudioStudio(context, it)
                        }
                    }
                )
            }
        }

        // High-contrast, large-button Car / Driving Mode overlay
        val carModeSong = playerState.currentSong
        if (playerState.isCarMode && carModeSong != null) {
            WithPlaybackProgress(viewModel.playbackProgressState) { progress ->
                CarModeOverlay(
                    song = carModeSong,
                    isPlaying = playerState.isPlaying || playerState.playWhenReady,
                    currentPositionSeconds = progress.currentPositionSeconds,
                    durationSeconds = progress.durationSeconds.coerceAtLeast(carModeSong.durationSeconds),
                    isFavorite = uiState.favoriteIds.contains(carModeSong.id),
                    isLooping = playerState.isLooping,
                    isBluetoothEnabled = uiState.isBluetoothEnabled,
                    bluetoothConnectedName = uiState.bluetoothConnectedName,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onPlayNext = viewModel::playNextSong,
                    onPlayPrevious = viewModel::playPreviousSong,
                    onSeekBySeconds = viewModel::seekByDeltaSeconds,
                    onSeekToSeconds = viewModel::seekTo,
                    onToggleFavorite = { viewModel.toggleFavorite(carModeSong) },
                    onToggleLoop = viewModel::toggleLoop,
                    onOpenBluetooth = openBluetoothManager,
                    onExitCarMode = { viewModel.setCarMode(false) }
                )
            }
        }

        // Audio Equalizer now runs in its own isolated AudioEqualizerAddonActivity!

        val batchTarget = pendingBatchPlaylist
        if (batchTarget != null) {
            BatchPlaylistDownloadDialog(
                playlistTitle = batchTarget.first,
                trackCount = batchTarget.second.size,
                initialVideoQuality = uiState.settings.downloadQuality,
                initialAudioQuality = uiState.settings.audioDownloadQuality,
                onConfirm = { type, videoQ, audioQ ->
                    pendingBatchPlaylist = null
                    viewModel.downloadPlaylistBatch(
                        playlistTitle = batchTarget.first,
                        songs = batchTarget.second,
                        type = type,
                        videoQuality = videoQ,
                        audioQuality = audioQ
                    )
                },
                onDismiss = { pendingBatchPlaylist = null }
            )
        }

        // Prayer Time Auto-Pause & Adhan / Karbala Live Companion Overlay (isolated from root recomposition)
        PrayerOverlayHost(viewModel = viewModel)

        // Optional full-screen App Lock (PIN + Biometric)
        if (isAppLocked && uiState.settings.appLockEnabled && uiState.hasAppLockPin) {
            AppLockOverlay(
                biometricEnabled = uiState.settings.appLockBiometricEnabled,
                onVerifyPin = viewModel::verifyAppLockPin,
                onUnlocked = { isAppLocked = false }
            )
        }
    }
}

@Composable
private fun PrayerOverlayHost(viewModel: MainViewModel) {
    val prayerRuntimeState by viewModel.prayerRuntimeState.collectAsState()
    if (!prayerRuntimeState.isOverlayVisible) return
    val prayerSettings by viewModel.prayerSettings.collectAsState()
    val prayerDuaLibraryState by viewModel.prayerDuaLibraryState.collectAsState()
    PrayerTimeOverlay(
        runtimeState = prayerRuntimeState,
        settings = prayerSettings,
        onPlayKarbalaLive = viewModel::choosePrayerKarbalaLive,
        onPlayAdhan = viewModel::choosePrayerPlayAdhan,
        onKeepPaused = viewModel::choosePrayerKeepPaused,
        onSnoozeFiveMinutes = viewModel::snoozePrayerFiveMinutes,
        onDismissThisPrayerOnly = viewModel::dismissCurrentPrayerOnly,
        onResumeNow = viewModel::resumeFromPrayerNow,
        onPlayPostAdhanDuaAudio = viewModel::speakPrayerDuaAudio,
        isPostAdhanDuaDownloaded = prayerDuaLibraryState
            .downloads[com.example.prayer.PrayerSupplications.POST_ADHAN_DUA_ID]
            ?.isDownloaded == true,
        onPlayRecordedPostAdhanDua = {
            com.example.prayer.PrayerSupplications.findTrackById(
                com.example.prayer.PrayerSupplications.POST_ADHAN_DUA_ID
            )?.let { track -> viewModel.playRecordedPrayerDua(track) }
        }
    )
}

internal const val BOTTOM_BAR_AUTO_RESTORE_DELAY_MS = 2000L

@Composable
internal fun AutoRestoreBottomBarEffect(
    bottomBarVisible: Boolean,
    restoreDelayMs: Long = BOTTOM_BAR_AUTO_RESTORE_DELAY_MS,
    onRestoreBottomBar: () -> Unit
) {
    LaunchedEffect(bottomBarVisible) {
        if (!bottomBarVisible) {
            delay(restoreDelayMs)
            onRestoreBottomBar()
        }
    }
}

internal data class ScrollChromeVisibility(
    val topBarsVisible: Boolean = true,
    val bottomBarVisible: Boolean = true
)

internal fun reduceScrollChromeOnPostScroll(
    current: ScrollChromeVisibility,
    consumedY: Float,
    availableY: Float,
    accumulatedDelta: Float
): Pair<ScrollChromeVisibility, Float> {
    if (kotlin.math.abs(consumedY) < 1.5f) {
        return if (availableY > 48f && !current.topBarsVisible) {
            current.copy(topBarsVisible = true) to 0f
        } else {
            current to accumulatedDelta
        }
    }
    var nextAccumulated = accumulatedDelta
    if (consumedY < 0f && nextAccumulated > 0f) nextAccumulated = 0f
    if (consumedY > 0f && nextAccumulated < 0f) nextAccumulated = 0f
    nextAccumulated += consumedY
    return when {
        // Swiping up (reading downward): gentler threshold before hiding top chrome, bottom bar stays visible
        nextAccumulated < -120f -> {
            ScrollChromeVisibility(topBarsVisible = false, bottomBarVisible = true) to 0f
        }
        // Swiping down (scrolling back toward top): gentler threshold before showing top chrome & hiding bottom bar
        nextAccumulated > 96f -> {
            ScrollChromeVisibility(topBarsVisible = true, bottomBarVisible = false) to 0f
        }
        else -> current to nextAccumulated
    }
}

internal fun restartAppForArtistSwitch(
    activity: Activity?,
    viewModel: MainViewModel
) {
    viewModel.prepareForAppRestart()
    if (activity == null) return
    val restartIntent = Intent(activity, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
    activity.startActivity(restartIntent)
    @Suppress("DEPRECATION")
    activity.overridePendingTransition(0, 0)
    activity.finish()
}

/**
 * Non-inline Composable boundary that collects high-frequency [PlaybackProgressUiState] ticks
 * so continuous player progress updates recompose ONLY the active player controls and never the app root.
 */
@Composable
private fun WithPlaybackProgress(
    progressFlow: kotlinx.coroutines.flow.StateFlow<com.example.ui.viewmodel.PlaybackProgressUiState>,
    content: @Composable (com.example.ui.viewmodel.PlaybackProgressUiState) -> Unit
) {
    val progress by progressFlow.collectAsState()
    content(progress)
}
