package com.example.ui.viewmodel

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import androidx.activity.result.IntentSenderRequest
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.roundToInt
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.data.DownloadEngineManager
import com.example.model.DownloadStatus
import com.example.data.RahmaCatalog
import com.example.data.RahmaRepository
import com.example.data.SettingsManager
import com.example.data.cache.AppCacheManager
import com.example.data.cache.SessionVideoCacheManager
import com.example.media.AudioEqualizerManager
import com.example.media.MediaSessionMetadataFactory
import com.example.media.PairedAudioRegistry
import com.example.media.PlaybackBandwidthMonitor
import com.example.media.PlaybackHeaderRegistry
import com.example.media.VolumeBoostManager
import com.example.model.VolumeBoostScope
import com.example.media.RahmaPlaybackService
import com.google.common.util.concurrent.ListenableFuture
import com.example.data.cache.DevicePerformanceProfile
import com.example.data.firebase.ChannelSubscriptionDeduplicator
import com.example.data.firebase.FirebaseRepository
import com.example.data.local.AppDatabase
import com.example.data.local.ImportedMediaEntity
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaScanner
import com.example.data.local.LocalMediaThumbnailHelper
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.remote.CaptionTrackInfo
import com.example.data.remote.GroundedSearchUiState
import com.example.data.remote.LinkCheckStatus
import com.example.data.remote.LinkDiagnosticResult
import com.example.data.remote.LinkSourceDetection
import com.example.data.remote.LinkValidator
import com.example.data.remote.MediaStreamResolver
import com.example.data.remote.OfficialChannelFeedService
import com.example.data.remote.SearchGroundingService
import com.example.data.remote.SubtitleCue
import com.example.data.remote.YouTubeCaptionsRepository
import com.example.data.remote.YouTubeSocialAndAccountService
import com.example.data.remote.YouTubeVideoSocialResult
import com.example.model.AppAccentColor
import com.example.model.AppNotification
import com.example.model.AppSettings
import com.example.model.ChannelPlaylist
import com.example.model.ChannelVideoLayoutMode
import com.example.model.ChannelVideoSortMode
import com.example.model.EqualizerPreset
import com.example.model.YouTubeChannelSummary
import com.example.model.BasimSuggestionTopic
import com.example.model.AppThemeMode
import com.example.model.AudioDownloadQuality
import com.example.model.AudioVoiceEffect
import com.example.model.DownloadProgressState
import com.example.model.DownloadStorageLocation
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.LinkSourceConfig
import com.example.model.LinkSourceType
import com.example.model.LocalMediaDisplayMode
import com.example.model.LocalMediaLayoutMode
import com.example.model.LocalMediaSortOption
import com.example.model.LocalMediaType
import com.example.model.PlayerEngineMode
import com.example.model.PreferredQuality
import com.example.model.RahmaReel
import com.example.model.RecentPlayedItem
import com.example.model.ReelComment
import com.example.model.SearchResultSortMode
import com.example.model.SearchSuggestionItem
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.SongSortOption
import com.example.model.VideoAspectMode
import com.example.model.YouTubeSearchTargetType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.example.prayer.DailyPrayerSchedule
import com.example.prayer.HijriDateInfo
import com.example.prayer.NextPrayerInfo
import com.example.prayer.PerPrayerConfig
import com.example.prayer.PrayerCityPreset
import com.example.prayer.PrayerDuaLibraryState
import com.example.prayer.PrayerDuaTrack
import com.example.prayer.PrayerFeatureCoordinator
import com.example.prayer.PrayerLiveStreamSource
import com.example.prayer.PrayerName
import com.example.prayer.PrayerPlaybackBridge
import com.example.prayer.PrayerRuntimeState
import com.example.prayer.PrayerSettings
import com.example.prayer.PrayerTimesCalculator
import com.example.prayer.ReligiousOccasion
import com.example.prayer.SavedPrayerMediaSnapshot
import java.io.File
import java.util.UUID

enum class ScreenTab {
    HOME,
    SHORTS,
    LOCAL_FILES,
    CHANNEL,
    FAVORITES,
    DOWNLOADS,
    PLAYLISTS,
    NOTIFICATIONS,
    ABOUT,
    SETTINGS,
    ADDONS,
    PRAYER_TIMES
}

enum class PortraitVideoSource {
    LOCAL_FILES,
    HOME,
    LIBRARY
}

@androidx.compose.runtime.Immutable
data class ChannelUiState(
    val channelId: String = "",
    val channelHandle: String = "",
    val channelTitle: String = "",
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val subscriberCountText: String = "",
    val videosCountText: String = "",
    val totalVideosCount: Int? = null,
    val totalReelsCount: Int? = null,
    val totalPlaylistsCount: Int? = null,
    val description: String = "",
    val isOfficial: Boolean = false,
    val isLocalFolderChannel: Boolean = false,
    val selectedChannelTab: Int = 0, // 0 = الفيديوهات, 1 = الريلز, 2 = قوائم التشغيل
    val isLoadingChannel: Boolean = false,
    val isLoadingMoreVideos: Boolean = false,
    val isLoadingMoreReels: Boolean = false,
    val isLoadingMorePlaylists: Boolean = false,
    val videos: List<Song> = emptyList(),
    val videosContinuationToken: String? = null,
    val reels: List<Song> = emptyList(),
    val reelsContinuationToken: String? = null,
    val playlistsContinuationToken: String? = null,
    val videoSortMode: ChannelVideoSortMode = ChannelVideoSortMode.NEWEST,
    val videoLayoutMode: ChannelVideoLayoutMode = ChannelVideoLayoutMode.LIST,
    val newestVideosContinuationToken: String? = null,
    val popularVideosContinuationToken: String? = null,
    val oldestVideosContinuationToken: String? = null,
    val newestReelsContinuationToken: String? = null,
    val popularReelsContinuationToken: String? = null,
    val oldestReelsContinuationToken: String? = null,
    val playlists: List<ChannelPlaylist> = emptyList(),
    val selectedPlaylist: ChannelPlaylist? = null,
    val selectedPlaylistVideos: List<Song> = emptyList(),
    val isLoadingPlaylistVideos: Boolean = false,
    val isLoadingMorePlaylistVideos: Boolean = false,
    val playlistContinuationToken: String? = null,
    val playlistSortMode: ChannelVideoSortMode = ChannelVideoSortMode.NEWEST,
    val playlistLayoutMode: ChannelVideoLayoutMode = ChannelVideoLayoutMode.LIST,
    val playlistVideosCache: Map<String, List<Song>> = emptyMap(),
    val savingPlaylistIds: Set<String> = emptySet(),
    val errorMessage: String? = null
)

@androidx.compose.runtime.Immutable
data class PlayerUiState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val isBuffering: Boolean = false,
    val isResolvingStream: Boolean = false,
    val playbackError: String? = null,
    val recoveryStatusMessage: String? = null,
    val fallbackEmbedUrl: String? = null,
    val snifferTargetUrl: String? = null,
    val useWebFallback: Boolean = false,
    val activeEngineMode: PlayerEngineMode = PlayerEngineMode.EXOPLAYER,
    val activeQualityOverride: PreferredQuality? = null,
    val activeQualityHeightPx: Int? = null,
    val actualPlayingHeightPx: Int? = null,
    val availableQualityHeights: List<Int> = emptyList(),
    val isDiscoveringQualities: Boolean = false,
    val retryAttempt: Int = 0,
    val isVideoMode: Boolean = true,
    val isFullscreen: Boolean = false,
    val currentPositionSeconds: Int = 0,
    val durationSeconds: Int = 0,
    val bufferedPositionSeconds: Int = 0,
    val bufferedFraction: Float = 0f,
    val isCachingPlaybackAhead: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val voiceEffect: AudioVoiceEffect = AudioVoiceEffect.NORMAL,
    val voiceToneSlider: Float = AudioVoiceEffect.DEFAULT_TONE_SLIDER,
    val echoStrengthPercent: Int = AudioVoiceEffect.DEFAULT_ECHO_STRENGTH,
    val echoSpacePercent: Int = AudioVoiceEffect.DEFAULT_ECHO_SPACE,
    val isLooping: Boolean = false,
    val isShuffle: Boolean = false,
    val isExpanded: Boolean = false,
    val isLyricsExpanded: Boolean = false,
    val queueSongs: List<Song> = emptyList(),
    val availableCaptionTracks: List<CaptionTrackInfo> = emptyList(),
    val selectedCaptionTrack: CaptionTrackInfo? = null,
    val subtitleCues: List<SubtitleCue> = emptyList(),
    val isLoadingCaptions: Boolean = false,
    val isUpcomingPremiere: Boolean = false,
    val premiereStartTimeMs: Long = 0L,
    val premiereStatusMessage: String? = null,
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null,
    val isCarMode: Boolean = false
)

/**
 * Isolated high-frequency playback progress state collected ONLY by active player progress bars/timers
 * (MiniPlayer, YouTubePlayer, CarModeOverlay) so continuous playback ticks never recompose the app root.
 */
@androidx.compose.runtime.Immutable
data class PlaybackProgressUiState(
    val currentPositionSeconds: Int = 0,
    val durationSeconds: Int = 0,
    val bufferedPositionSeconds: Int = 0,
    val bufferedFraction: Float = 0f,
    val isCachingPlaybackAhead: Boolean = false
)

sealed interface LinkPreviewState {
    data object Idle : LinkPreviewState
    data class Loading(val url: String) : LinkPreviewState
    data class Ready(
        val correctedUrl: String,
        val title: String,
        val thumbnailUrl: String?,
        val platformLabel: String,
        val channelName: String,
        val suggestedCategory: SongCategory,
        val suggestedMediaType: LocalMediaType,
        val isWebOnly: Boolean,
        val isDuplicate: Boolean
    ) : LinkPreviewState

    data class Error(val message: String) : LinkPreviewState
}

@androidx.compose.runtime.Immutable
data class AuthUserUi(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?,
    val youtubeChannelId: String = "",
    val youtubeChannelTitle: String = "",
    val youtubeChannelHandle: String = "",
    val youtubeChannelAvatarUrl: String? = null,
    val youtubeSubscribersCount: String = "",
    val youtubeVideosCount: String = "",
    val youtubeViewsCount: String = "",
    val youtubeSubscriptions: List<YouTubeChannelSummary> = emptyList(),
    val youtubePlaylistsCount: Int = 0,
    val youtubeLikedCount: Int = 0,
    val youtubeHistoryCount: Int = 0,
    val youtubeAuthorized: Boolean = false,
    val isSyncingYouTubeAccount: Boolean = false
)

@androidx.compose.runtime.Immutable
data class BluetoothAudioDeviceUi(
    val id: String,
    val name: String,
    val isConnected: Boolean,
    val typeLabel: String,
    val address: String = "",
    val connectionCount: Int = 0,
    val systemName: String = "",
    val deviceKey: String = ""
)

@androidx.compose.runtime.Immutable
data class UiState(
    val currentTab: ScreenTab = ScreenTab.HOME,
    val tabBackStack: List<ScreenTab> = emptyList(),
    val selectedLibraryTab: Int = 0,
    val selectedCategory: SongCategory = SongCategory.ALL,
    val selectedBasimTopic: BasimSuggestionTopic? = null,
    val selectedHomeSourceFilter: LinkSourceType? = null,
    val sortOption: SongSortOption = SongSortOption.DEFAULT,
    val showShortClipsInHome: Boolean = false,
    val searchQuery: String = "",
    val searchHistory: List<String> = emptyList(),
    val isSearchActive: Boolean = false,
    val isTopSearchExpanded: Boolean = false,
    val isSearchResultsVisible: Boolean = false,
    val searchSuggestions: List<SearchSuggestionItem> = emptyList(),
    val searchTargetType: YouTubeSearchTargetType = YouTubeSearchTargetType.VIDEOS,
    val searchSortMode: SearchResultSortMode = SearchResultSortMode.MOST_RELEVANT,
    val searchIsGridView: Boolean = false,
    val searchVideoResults: List<Song> = emptyList(),
    val searchChannelResults: List<YouTubeChannelSummary> = emptyList(),
    val searchPlaylistResults: List<ChannelPlaylist> = emptyList(),
    val searchContinuationToken: String? = null,
    val isLoadingMoreSearchResults: Boolean = false,
    val isSearchingOnline: Boolean = false,
    val searchRefreshTick: Long = 0L,
    val groundedSearchState: GroundedSearchUiState = GroundedSearchUiState.Idle,
    val allSongs: List<Song> = emptyList(),
    val featuredSongs: List<Song> = emptyList(),
    val smartSearchResults: List<Song> = emptyList(),
    val songs: List<Song> = emptyList(),
    val allRawReels: List<RahmaReel> = emptyList(),
    val reels: List<RahmaReel> = emptyList(),
    val homeReels: List<RahmaReel> = emptyList(),
    val injectedShortReels: List<RahmaReel> = emptyList(),
    val scopedLocalShortsFolderName: String? = null,
    val scopedLocalShortsReels: List<RahmaReel> = emptyList(),
    val targetReelId: String? = null,
    val targetReelStartPositionMs: Long = 0L,
    val isLoadingFeed: Boolean = true,
    val isLoadingMoreChannel: Boolean = false,
    val isLoadingMoreShorts: Boolean = false,
    val hasMoreChannelMedia: Boolean = true,
    val tabRefreshSignal: Pair<ScreenTab, Long>? = null,
    val isImportingLink: Boolean = false,
    val linkCheckState: LinkDiagnosticResult = LinkDiagnosticResult(),
    val linkPreviewState: LinkPreviewState = LinkPreviewState.Idle,
    val favoriteIds: Set<String> = emptySet(),
    val favoriteSongs: List<Song> = emptyList(),
    val likedIds: Set<String> = emptySet(),
    val dislikedIds: Set<String> = emptySet(),
    val dislikedSongs: List<Song> = emptyList(),
    val downloads: List<DownloadedMedia> = emptyList(),
    val downloadsStorageSizeFormatted: String = "0 MB",
    val localFiles: List<LocalFileEntity> = emptyList(),
    val isScanningLocalFiles: Boolean = false,
    val showLocalAccessPrompt: Boolean = false,
    val playlists: List<PlaylistEntity> = emptyList(),
    val playlistItems: List<PlaylistItemEntity> = emptyList(),
    val cachedChannelSongs: List<Song> = emptyList(),
    val recentPlayed: List<RecentPlayedItem> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val notifications: List<AppNotification> = emptyList(),
    val unreadNotificationsCount: Int = 0,
    val subscribedChannels: List<YouTubeChannelSummary> = emptyList(),
    val activeDownloadSongId: String? = null,
    val activeDownloadTitle: String? = null,
    val activeDownloadProgress: Int = 0,
    val activeDownloadState: DownloadProgressState? = null,
    val activeDownloadsMap: Map<String, DownloadProgressState> = emptyMap(),
    val songToDownload: Song? = null,
    val duplicateDownloadPrompt: DuplicateDownloadPrompt? = null,
    val authUser: AuthUserUi? = null,
    val bluetoothDevices: List<BluetoothAudioDeviceUi> = emptyList(),
    val bluetoothConnectedName: String? = null,
    val isBluetoothEnabled: Boolean = false,
    val connectingBluetoothDeviceId: String? = null,
    val loadingCommentsIds: Set<String> = emptySet(),
    val channelState: ChannelUiState = ChannelUiState(),
    val lastPlayedSong: Song? = null,
    val highlightedLastPlayedSongId: String? = null,
    val highlightedLastPlayedVideoId: String? = null,
    val isOffline: Boolean = false,
    val addonStates: Map<com.example.addons.AppAddonId, com.example.addons.AddonState> = emptyMap(),
    val vaultItems: List<com.example.addons.VaultMediaItem> = emptyList(),
    val hasVaultPin: Boolean = false,
    val vaultOpenMethod: com.example.addons.VaultOpenMethod = com.example.addons.VaultOpenMethod.TOP_BUTTON,
    val vaultBiometricEnabled: Boolean = true,
    val hasAppLockPin: Boolean = false,
    val snackbarMessage: String? = null
)

data class DuplicateDownloadPrompt(
    val song: Song,
    val downloadType: DownloadType,
    val videoQuality: PreferredQuality,
    val audioQuality: AudioDownloadQuality,
    val existingTitle: String,
    val existingFolderName: String,
    val existingDownloadedMedia: DownloadedMedia? = null,
    val existingLocalFile: LocalFileEntity? = null
)

internal data class DuplicateDownloadMatch(
    val existingTitle: String,
    val existingFolderName: String,
    val existingDownloadedMedia: DownloadedMedia? = null,
    val existingLocalFile: LocalFileEntity? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: RahmaRepository
    private val firebaseRepository: FirebaseRepository by lazy { FirebaseRepository(application) }
    private val settingsManager: SettingsManager = SettingsManager(application)
    private val addonManager: com.example.addons.AddonManager = com.example.addons.AddonManager(application)
    private var unregisterAddonIpcReceiver: (() -> Unit)? = null
    private val _addonInstallProgress = MutableStateFlow<Map<com.example.addons.AppAddonId, com.example.addons.AddonInstallProgress>>(emptyMap())
    val addonInstallProgress: StateFlow<Map<com.example.addons.AppAddonId, com.example.addons.AddonInstallProgress>> = _addonInstallProgress.asStateFlow()
    val addonPayloadBytes: Map<com.example.addons.AppAddonId, Long> by lazy {
        com.example.addons.AppAddonId.storeEntries.associateWith { addonManager.estimatePayloadBytes(it) }
    }
    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    private val _playbackProgressState = MutableStateFlow(PlaybackProgressUiState())
    val playbackProgressState: StateFlow<PlaybackProgressUiState> = _playbackProgressState.asStateFlow()

    private val _activePlayer = MutableStateFlow<Player?>(null)
    val activePlayer: StateFlow<Player?> = _activePlayer.asStateFlow()

    private var savedSongBeforeKarbalaLive: Song? = null
    @Volatile
    private var activeShortTitleForPrayer: String? = null
    @Volatile
    private var bluetoothObserversRegistered: Boolean = false
    @Volatile
    private var localMediaObserversInitialized: Boolean = false
    @Volatile
    private var pendingHomeRecompute: Boolean = false
    @Volatile
    private var pendingShortsRecompute: Boolean = false

    val prayerCoordinator: PrayerFeatureCoordinator by lazy {
        PrayerFeatureCoordinator(
            context = getApplication(),
            scope = viewModelScope,
            bridge = object : PrayerPlaybackBridge {
                override fun captureCurrentPlaybackSnapshot(): SavedPrayerMediaSnapshot {
                    val ps = _playerState.value
                    val livePos = ((_activePlayer.value?.currentPosition?.coerceAtLeast(0L) ?: 0L) / 1000L).toInt()
                    val posSec = maxOf(livePos, _playbackProgressState.value.currentPositionSeconds, ps.currentPositionSeconds)
                    val isShortsTab = _uiState.value.currentTab == ScreenTab.SHORTS && !ps.isExpanded
                    val activeTitle = if (isShortsTab) {
                        activeShortTitleForPrayer ?: "مقطع شورتس"
                    } else {
                        ps.currentSong?.arabicTitle?.ifBlank { ps.currentSong.title } ?: ""
                    }
                    val playerActive = _activePlayer.value?.let { p ->
                        p.isPlaying || (p.playWhenReady && p.playbackState != Player.STATE_IDLE && p.playbackState != Player.STATE_ENDED)
                    } == true
                    val wasPlayingVideo = ps.currentSong != null && (ps.isPlaying || ps.playWhenReady || playerActive)
                    if (ps.currentSong != null) {
                        savedSongBeforeKarbalaLive = ps.currentSong
                    }
                    return SavedPrayerMediaSnapshot(
                        songId = ps.currentSong?.id,
                        songTitle = activeTitle,
                        positionSeconds = posSec,
                        wasPlayingVideoOrAudio = wasPlayingVideo,
                        wasPlayingShorts = isShortsTab,
                        wasExpanded = ps.isExpanded
                    )
                }

                override fun isCurrentlyPlayingExemptMedia(): Boolean {
                    if (prayerCoordinator.runtimeState.value.isKarbalaLiveActive) return true
                    val isShortsTab = _uiState.value.currentTab == ScreenTab.SHORTS && !_playerState.value.isExpanded
                    if (isShortsTab) {
                        return PrayerTimesCalculator.isExemptReligiousMedia(
                            title = activeShortTitleForPrayer,
                            isPrayerLiveActive = false
                        )
                    }
                    val song = _playerState.value.currentSong ?: return false
                    return PrayerTimesCalculator.isExemptReligiousMedia(
                        title = "${song.arabicTitle} ${song.title}",
                        channelName = song.channelHandle.ifBlank { song.sourcePlatform },
                        url = song.externalUrl,
                        isPrayerLiveActive = false
                    )
                }

                override fun getCurrentPlayerVolume(): Float {
                    return runCatching { _activePlayer.value?.volume ?: 1f }.getOrDefault(1f)
                }

                override fun setPlayerVolume(volume: Float) {
                    runCatching { _activePlayer.value?.volume = volume.coerceIn(0f, 1f) }
                }

                override fun pauseCurrentPlaybackForPrayer() {
                    val current = _playerState.value
                    val player = _activePlayer.value
                    if (current.currentSong != null) {
                        val posSec = maxOf(
                            ((player?.currentPosition?.coerceAtLeast(0L) ?: 0L) / 1000L).toInt(),
                            _playbackProgressState.value.currentPositionSeconds,
                            current.currentPositionSeconds
                        )
                        val durSec = maxOf(_playbackProgressState.value.durationSeconds, current.durationSeconds, current.currentSong.durationSeconds)
                        _playbackProgressState.update {
                            it.copy(currentPositionSeconds = posSec, durationSeconds = durSec)
                        }
                        _playerState.update {
                            it.copy(
                                isPlaying = false,
                                playWhenReady = false,
                                isBuffering = false,
                                currentPositionSeconds = posSec,
                                durationSeconds = durSec
                            )
                        }
                        runCatching {
                            player?.playWhenReady = false
                            player?.pause()
                        }
                        persistPlaybackPositionForSong(
                            song = current.currentSong,
                            positionSeconds = posSec,
                            durationSeconds = durSec
                        )
                    }
                }

                override fun resumePlaybackFromPrayer(snapshot: SavedPrayerMediaSnapshot) {
                    val savedSong = savedSongBeforeKarbalaLive
                    val currentSong = _playerState.value.currentSong
                    if (snapshot.wasPlayingVideoOrAudio && savedSong != null) {
                        if (currentSong == null || currentSong.id != savedSong.id) {
                            playSong(
                                song = savedSong,
                                expandPlayer = snapshot.wasExpanded,
                                startPositionMs = snapshot.positionSeconds.toLong() * 1000L,
                                forceStandardPlayer = true
                            )
                        } else {
                            val player = _activePlayer.value
                            if (player != null) {
                                runCatching {
                                    player.seekTo(snapshot.positionSeconds.toLong() * 1000L)
                                    player.playWhenReady = true
                                    player.play()
                                }
                                _playerState.update {
                                    it.copy(
                                        isPlaying = true,
                                        playWhenReady = true,
                                        isExpanded = snapshot.wasExpanded
                                    )
                                }
                            } else {
                                playSong(
                                    song = savedSong,
                                    expandPlayer = snapshot.wasExpanded,
                                    startPositionMs = snapshot.positionSeconds.toLong() * 1000L,
                                    forceStandardPlayer = true
                                )
                            }
                        }
                    }
                }

                override fun launchKarbalaLiveStream(source: PrayerLiveStreamSource, audioOnly: Boolean) {
                    viewModelScope.launch {
                        val liveSong = withContext(Dispatchers.IO) {
                            runCatching {
                                val page = repository.searchYouTubeTypedPage(
                                    query = source.searchQuery,
                                    targetType = YouTubeSearchTargetType.VIDEOS,
                                    sortMode = SearchResultSortMode.MOST_RELEVANT,
                                    continuationToken = null,
                                    settings = _uiState.value.settings
                                )
                                page.videos.firstOrNull { video ->
                                    val t = "${video.arabicTitle} ${video.title} ${video.durationFormatted}".lowercase()
                                    t.contains("مباشر") || t.contains("live") || t.contains("كربلاء") || t.contains("العتبة")
                                } ?: page.videos.firstOrNull()
                            }.getOrNull()
                        }
                        if (liveSong != null) {
                            val taggedLive = liveSong.copy(
                                arabicTitle = "${source.arabicName} • بث مباشر",
                                title = "${source.arabicName} • بث مباشر",
                                mediaType = if (audioOnly) "AUDIO" else "VIDEO"
                            )
                            playSong(
                                song = taggedLive,
                                expandPlayer = !audioOnly,
                                startPositionMs = 0L,
                                forceStandardPlayer = true
                            )
                        } else {
                            showSnackbar("تعذر الاتصال ببث ${source.arabicName} حالياً؛ يمكنك تشغيل الأذان أو المحاولة لاحقاً")
                            prayerCoordinator.choosePlayAdhan()
                        }
                    }
                }

                override fun stopKarbalaLiveStreamIfNeeded() {
                    val player = _activePlayer.value
                    runCatching {
                        player?.playWhenReady = false
                        player?.pause()
                    }
                }

                override fun showToastMessage(message: String) {
                    showSnackbar(message)
                }

                override suspend fun resolveRecordedDuaAudioUrl(track: PrayerDuaTrack): String? {
                    return resolveRecordedDuaAudioSources(track).firstOrNull()?.url
                }

                override suspend fun resolveRecordedDuaAudioSources(track: PrayerDuaTrack): List<com.example.prayer.ResolvedDuaAudioSource> {
                    return withContext(Dispatchers.IO) {
                        val collected = LinkedHashMap<String, com.example.prayer.ResolvedDuaAudioSource>()
                        fun addSource(url: String?, headers: Map<String, String>) {
                            val clean = url?.trim().orEmpty()
                            if (clean.isBlank()) return
                            if (MediaStreamResolver.isHlsStreamUrl(clean)) return
                            if (!collected.containsKey(clean)) {
                                collected[clean] = com.example.prayer.ResolvedDuaAudioSource(
                                    url = clean,
                                    headers = headers
                                )
                            }
                        }

                        runCatching {
                            val primaryPage = repository.searchYouTubeTypedPage(
                                query = track.youtubeSearchQuery,
                                targetType = YouTubeSearchTargetType.VIDEOS,
                                sortMode = SearchResultSortMode.MOST_RELEVANT,
                                continuationToken = null,
                                settings = _uiState.value.settings
                            )
                            val candidateVideos = LinkedHashMap<String, Song>()
                            primaryPage.videos.forEach { v ->
                                val id = v.youtubeVideoId.trim()
                                val looksLive = v.durationFormatted.equals("LIVE", ignoreCase = true) ||
                                    v.durationFormatted.contains("مباشر")
                                if (id.isNotBlank() && !looksLive) {
                                    candidateVideos.putIfAbsent(id, v)
                                }
                            }
                            if (candidateVideos.size < 3) {
                                val fallbackPage = runCatching {
                                    repository.searchYouTubeTypedPage(
                                        query = "${track.titleArabic} صوت",
                                        targetType = YouTubeSearchTargetType.VIDEOS,
                                        sortMode = SearchResultSortMode.MOST_RELEVANT,
                                        continuationToken = null,
                                        settings = _uiState.value.settings
                                    )
                                }.getOrNull()
                                fallbackPage?.videos?.forEach { v ->
                                    val id = v.youtubeVideoId.trim()
                                    val looksLive = v.durationFormatted.equals("LIVE", ignoreCase = true) ||
                                        v.durationFormatted.contains("مباشر")
                                    if (id.isNotBlank() && !looksLive) {
                                        candidateVideos.putIfAbsent(id, v)
                                    }
                                }
                            }

                            for ((ytId, video) in candidateVideos.entries.take(6)) {
                                if (collected.size >= 4) break
                                val watchUrl = "https://www.youtube.com/watch?v=$ytId"
                                val beforeCount = collected.size

                                val downloadResolved = runCatching {
                                    MediaStreamResolver.resolveDownloadStream(
                                        sourceUrl = watchUrl,
                                        videoIdHint = video.youtubeVideoId,
                                        isAudioOnly = true,
                                        audioDownloadQuality = AudioDownloadQuality.MEDIUM
                                    )
                                }.getOrNull()

                                if (downloadResolved != null) {
                                    addSource(downloadResolved.downloadAudioUrl, downloadResolved.requestHeaders)
                                    addSource(downloadResolved.pairedAudioUrl, downloadResolved.requestHeaders)
                                    addSource(downloadResolved.streamUrl, downloadResolved.requestHeaders)
                                }

                                if (collected.size == beforeCount) {
                                    val playableResolved = runCatching {
                                        MediaStreamResolver.resolvePlayableStream(
                                            sourceUrl = watchUrl,
                                            videoIdHint = video.youtubeVideoId,
                                            requireVideoTrack = false,
                                            audioDownloadQuality = AudioDownloadQuality.MEDIUM,
                                            targetHeightPx = 360
                                        )
                                    }.getOrNull()
                                    if (playableResolved != null) {
                                        addSource(playableResolved.pairedAudioUrl, playableResolved.requestHeaders)
                                        addSource(playableResolved.downloadAudioUrl, playableResolved.requestHeaders)
                                        addSource(playableResolved.streamUrl, playableResolved.requestHeaders)
                                    }
                                }
                            }
                        }

                        addSource(track.fallbackAudioUrl, emptyMap())
                        track.fallbackAudioUrls.forEach { addSource(it, emptyMap()) }
                        collected.values.toList()
                    }
                }
            }
        )
    }

    val prayerSettings: StateFlow<PrayerSettings>
        get() = prayerCoordinator.settings
    val prayerSchedule: StateFlow<DailyPrayerSchedule>
        get() = prayerCoordinator.schedule
    val nextPrayerInfo: StateFlow<NextPrayerInfo>
        get() = prayerCoordinator.nextPrayer
    val prayerHijriDate: StateFlow<HijriDateInfo>
        get() = prayerCoordinator.hijriDate
    val prayerTodayOccasion: StateFlow<ReligiousOccasion?>
        get() = prayerCoordinator.todayOccasion
    val prayerRuntimeState: StateFlow<PrayerRuntimeState>
        get() = prayerCoordinator.runtimeState
    val prayerDuaLibraryState: StateFlow<PrayerDuaLibraryState>
        get() = prayerCoordinator.duaLibraryState

    fun updateActiveShortTitleForPrayer(title: String?) {
        activeShortTitleForPrayer = title
    }

    fun updatePrayerSettings(transform: (PrayerSettings) -> PrayerSettings) {
        prayerCoordinator.updateSettings(transform)
    }

    fun toggleSinglePrayerEnabled(prayer: PrayerName, enabled: Boolean) {
        prayerCoordinator.updateSettings { current ->
            val map = current.perPrayerConfigs.toMutableMap()
            map[prayer] = (map[prayer] ?: PerPrayerConfig()).copy(enabled = enabled)
            current.copy(perPrayerConfigs = map)
        }
    }

    fun selectPrayerCity(city: PrayerCityPreset) {
        prayerCoordinator.selectCityPreset(city)
    }

    fun detectPrayerCityFromLocation() {
        prayerCoordinator.detectCityFromDeviceLocation()
    }

    fun refreshPrayerTimesNow() {
        prayerCoordinator.refreshPrayerTimesNow()
    }

    fun triggerPrayerPreviewNow(playAdhanImmediately: Boolean = false) {
        prayerCoordinator.triggerPreviewNow(playAdhanImmediately = playAdhanImmediately)
    }

    fun choosePrayerKarbalaLive(customSource: PrayerLiveStreamSource? = null) {
        prayerCoordinator.choosePlayKarbalaLive(customSource)
    }

    fun choosePrayerPlayAdhan() {
        prayerCoordinator.choosePlayAdhan()
    }

    fun choosePrayerKeepPaused() {
        prayerCoordinator.chooseKeepPaused()
    }

    fun snoozePrayerFiveMinutes() {
        prayerCoordinator.snoozeFiveMinutes()
    }

    fun dismissCurrentPrayerOnly() {
        prayerCoordinator.dismissCurrentPrayerOnly()
    }

    fun resumeFromPrayerNow() {
        prayerCoordinator.resumeMediaAndCloseOverlay(showResumedToast = true)
    }

    fun speakPrayerDuaAudio(duaText: String) {
        prayerCoordinator.playPostAdhanDuaAudioNow(duaText)
    }

    fun speakPrayerDuaTextOnly(duaId: String?, duaText: String) {
        prayerCoordinator.speakDuaTextOnly(duaId = duaId, duaText = duaText)
    }

    fun playRecordedPrayerDua(track: PrayerDuaTrack) {
        prayerCoordinator.playRecordedDua(track)
    }

    fun toggleRecordedPrayerDuaPlayPause() {
        prayerCoordinator.toggleRecordedDuaPlayPause()
    }

    fun stopPrayerDuaAudio() {
        prayerCoordinator.stopAllDuaAudio()
    }

    fun downloadRecordedPrayerDua(track: PrayerDuaTrack) {
        prayerCoordinator.downloadRecordedDua(track)
    }

    fun cancelPrayerDuaDownload(duaId: String) {
        prayerCoordinator.cancelDuaDownload(duaId)
    }

    fun deleteDownloadedPrayerDua(duaId: String) {
        prayerCoordinator.deleteDownloadedDua(duaId)
    }

    fun dismissPrayerPreReminderBanner() {
        prayerCoordinator.dismissPreReminderBanner()
    }

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var fallbackExoPlayer: ExoPlayer? = null
    private var userExplicitlyClosedPlayer: Boolean = false
    private var attemptedLocalFallbackForSongId: String? = null
    private var sessionPlayerListener: Player.Listener? = null
    private val fallbackArtworkBytes: ByteArray? by lazy {
        MediaSessionMetadataFactory.loadFallbackArtworkBytes(application)
    }

    private var positionSyncJob: Job? = null
    private var streamResolutionJob: Job? = null
    private var bufferingWatchdogJob: Job? = null
    private var preExpiryRefreshJob: Job? = null
    private var adaptiveQualityMonitorJob: Job? = null
    private var silentRecoveryRetryJob: Job? = null
    private var qualityCatalogEnrichmentJob: Job? = null
    private var resumeRefreshJob: Job? = null
    @Volatile
    private var lastKnownPlaybackPositionMs: Long = 0L
    private var pendingAutoResumeGuardSongId: String? = null
    @Volatile
    private var pendingResumeSeekSongId: String? = null
    @Volatile
    private var pendingResumeSeekTargetMs: Long = 0L
    @Volatile
    private var adaptiveUserCeilingHeightPx: Int = PreferredQuality.HIGH.maxHeightPx
    @Volatile
    private var autoLowestStartPendingForSongId: String? = null
    @Volatile
    private var lastAdaptiveQualitySwitchMs: Long = 0L
    @Volatile
    private var playbackStableSinceMs: Long = 0L
    @Volatile
    private var bufferingStartedAtMs: Long = 0L
    private val recentBufferingStallTimestamps = ArrayDeque<Long>()
    private var qualitySwitchJob: Job? = null
    @Volatile
    private var isSilentQualityTransitionActive: Boolean = false
    @Volatile
    private var silentQualityTransitionUntilMs: Long = 0L
    private var sleepTimerJob: Job? = null
    private var smartSearchJob: Job? = null
    private var groundedSearchJob: Job? = null
    private var localRefreshJob: Job? = null
    private var localScanJob: Job? = null
    private var localObserverJob: Job? = null
    private var downloadJob: Job? = null
    private var activeDownloadSong: Song? = null
    private var activeDownloadType: DownloadType? = null
    @Volatile
    private var mediaContentObserver: ContentObserver? = null
    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    @Volatile
    private var activeSyncedUserId: String? = null
    private var cloudProfileSyncJob: Job? = null
    private var cloudFavoritesJob: Job? = null
    private var cloudSubscriptionsJob: Job? = null
    private var cloudDownloadsJob: Job? = null
    private var cloudDownloadPushJob: Job? = null
    private var cloudWatchHistoryJob: Job? = null
    private var cloudWatchHistoryPushJob: Job? = null
    private var videoRecognitionJob: Job? = null
    private val cloudDownloadsFlow = MutableStateFlow<List<com.example.data.firebase.UserCloudDownload>>(emptyList())
    private val syncedCloudDownloadSignatures = java.util.concurrent.ConcurrentHashMap<String, String>()
    @Volatile
    private var lastEnrichedCloudDownloadsSignature: String = ""
    @Volatile
    private var lastPreloadedHomeIds: List<String> = emptyList()
    @Volatile
    private var lastPreloadedReelIds: List<String> = emptyList()
    @Volatile
    private var lastYouTubeSyncToken: String = ""
    @Volatile
    private var lastYouTubeSyncCompletedAtMs: Long = 0L
    private val cloudFavSafeIdRegex = Regex("""[^a-zA-Z0-9_\-]""")
    private var pendingOpenNowPlayingFromNotification: Boolean = false
    private var youtubeAccountSyncJob: Job? = null
    private var prefetchNextPageJob: Job? = null
    private var localThumbPreloadJob: Job? = null
    private var feedSyncJob: Job? = null
    private var loadMoreChannelJob: Job? = null
    private var loadMoreShortsJob: Job? = null
    private var upNextPreloadJob: Job? = null
    private var playerSocialFetchJob: Job? = null
    private var shortsSocialFetchJob: Job? = null
    private var channelFetchJob: Job? = null
    private var channelPlaylistJob: Job? = null
    private var channelPlaylistsLoadMoreJob: Job? = null
    private var channelPlaylistLoadMoreJob: Job? = null
    private var channelSortJob: Job? = null
    private var channelNewestVideosSnapshot: Pair<String, Pair<List<Song>, String?>>? = null
    private var channelNewestReelsSnapshot: Pair<String, Pair<List<Song>, String?>>? = null
    private var searchSuggestionsJob: Job? = null
    private var typedSearchJob: Job? = null
    private var searchLoadMoreJob: Job? = null
    private var reopenSearchOnChannelBack: Boolean = false
    private var lastRequestedChannelTarget: Triple<String, String, String>? = null
    @Volatile
    private var lastFeedFetchAtMs: Long = 0L
    @Volatile
    private var lastFeedSettingsSignature: String = ""
    @Volatile
    private var lastLocalScanAtMs: Long = 0L
    private var nextChannelContinuationToken: String? = null
    private var endlessCategoryPageIndex: Int = 0
    private var endlessShortsPageIndex: Int = 0
    private var snifferAttemptedForSongId: String? = null
    private var pendingPostReadySong: Song? = null
    private var pendingPostReadyQuality: PreferredQuality = PreferredQuality.HIGH
    private var postReadyTriggeredForSongId: String? = null
    private var forceStandardVideoPlayerForSongId: String? = null
    private val offlineStatusFlow = MutableStateFlow(!isInternetAvailable())
    @Volatile
    private var pinnedHomeOrderIds: List<String>? = null
    @Volatile
    private var pinnedHomeSignature: String = ""

    @Volatile
    private var youtubeAccessToken: String? = null
    private val remoteYouTubeComments = MutableStateFlow<Map<String, List<ReelComment>>>(emptyMap())
    private val remoteVideoSocialStats = MutableStateFlow<Map<String, YouTubeVideoSocialResult>>(emptyMap())
    private val fetchedSocialVideoIds = java.util.Collections.synchronizedSet(HashSet<String>())
    private val localChannelSubscriptions = MutableStateFlow<Set<String>>(emptySet())
    private val localSubscribedChannelSummaries = MutableStateFlow<Map<String, YouTubeChannelSummary>>(emptyMap())
    private val cloudSubscribedChannelSummaries = MutableStateFlow<List<YouTubeChannelSummary>>(emptyList())
    private val inFlightSubscriptionKeys = java.util.Collections.synchronizedSet(HashSet<String>())
    private val derivedRecomputeTrigger = MutableStateFlow(0L)
    private val sessionRetainedDislikedIds = java.util.Collections.synchronizedSet(HashSet<String>())
    private val activeSessionConnectedBtKeys = java.util.Collections.synchronizedSet(HashSet<String>())
    private var audioDeviceCallback: AudioDeviceCallback? = null
    private var bluetoothStateReceiver: BroadcastReceiver? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var lastObservedLocalFolders: Set<String>? = null
    private var probeDownloadDimensionsJob: Job? = null
    private var playerSameChannelJob: Job? = null
    private val _playerSameChannelSuggestions = MutableStateFlow<Map<String, List<Song>>>(emptyMap())
    val playerSameChannelSuggestions: StateFlow<Map<String, List<Song>>> = _playerSameChannelSuggestions.asStateFlow()
    private val _isLoadingPlayerSameChannel = MutableStateFlow(false)
    val isLoadingPlayerSameChannel: StateFlow<Boolean> = _isLoadingPlayerSameChannel.asStateFlow()
    private val _basePlayerSuggestionQueue = MutableStateFlow<List<Song>>(emptyList())
    val basePlayerSuggestionQueue: StateFlow<List<Song>> = _basePlayerSuggestionQueue.asStateFlow()

    private fun homeFeedSignature(
        category: SongCategory,
        query: String,
        sortOption: SongSortOption,
        sourceFilter: LinkSourceType?,
        showShortClipsInHome: Boolean,
        settings: AppSettings
    ): String {
        return "${category.name}|${query.trim()}|${sortOption.name}|${sourceFilter?.name}|$showShortClipsInHome|${settings.activeArtistMode.name}"
    }

    private fun clearPinnedHomeOrder() {
        pinnedHomeOrderIds = null
        pinnedHomeSignature = ""
    }

    private fun applyPinnedHomeOrderIfMatching(
        candidateSongs: List<Song>,
        signature: String
    ): List<Song> {
        val pinnedIds = pinnedHomeOrderIds ?: return candidateSongs
        if (pinnedHomeSignature != signature || pinnedIds.isEmpty()) return candidateSongs
        val byId = candidateSongs.associateBy { it.id }
        val ordered = ArrayList<Song>(candidateSongs.size)
        val used = HashSet<String>(candidateSongs.size)
        for (id in pinnedIds) {
            val match = byId[id]
            if (match != null && used.add(id)) {
                ordered.add(match)
            }
        }
        for (song in candidateSongs) {
            if (used.add(song.id)) {
                ordered.add(song)
            }
        }
        return ordered
    }

    private fun effectiveExcludedDislikedIds(dislikedIds: Set<String>): Set<String> =
        synchronized(sessionRetainedDislikedIds) {
            if (sessionRetainedDislikedIds.isEmpty()) dislikedIds else dislikedIds - sessionRetainedDislikedIds
        }

    private val vmExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        android.util.Log.e("MainViewModel", "Handled coroutine error: ${throwable.message}", throwable)
    }

    init {
        runCatching { AppCacheManager.initialize(application) }
        val database = AppDatabase.getDatabase(application)
        repository = RahmaRepository(application, database.appDao())
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            runCatching { DownloadEngineManager.normalizeOrphanedDownloadsOnStartup(application) }
        }
        val initialSettings = settingsManager.settings.value
        val initialLoop = initialSettings.autoRepeat
        val initialShuffle = if (initialLoop) false else initialSettings.autoShuffle
        val restoredPrimaryTab = runCatching {
            ScreenTab.valueOf(initialSettings.lastSelectedTabName)
        }.getOrNull()?.takeIf {
            it == ScreenTab.HOME || it == ScreenTab.DOWNLOADS || it == ScreenTab.LOCAL_FILES
        } ?: ScreenTab.HOME
        _uiState.update { current ->
            current.copy(
                currentTab = restoredPrimaryTab,
                selectedCategory = initialSettings.selectedHomeCategory,
                selectedLibraryTab = initialSettings.selectedLibraryTab.coerceIn(0, 1),
                settings = initialSettings,
                sortOption = initialSettings.homeSortOption,
                showShortClipsInHome = initialSettings.homeShowShortClips,
                searchIsGridView = initialSettings.searchIsGridView,
                isLoadingFeed = restoredPrimaryTab == ScreenTab.HOME && isInternetAvailable(),
                isOffline = !isInternetAvailable(),
                addonStates = addonManager.addonStates.value,
                vaultItems = addonManager.vaultItems.value,
                hasVaultPin = addonManager.hasVaultPinFlow.value,
                vaultOpenMethod = addonManager.vaultOpenMethod.value,
                vaultBiometricEnabled = addonManager.vaultBiometricEnabled.value,
                hasAppLockPin = settingsManager.hasAppLockPin(),
                channelState = current.channelState.copy(
                    videoSortMode = initialSettings.channelVideoSortMode,
                    videoLayoutMode = initialSettings.channelVideoLayoutMode,
                    playlistSortMode = initialSettings.channelPlaylistSortMode,
                    playlistLayoutMode = initialSettings.channelPlaylistLayoutMode
                )
            )
        }
        viewModelScope.launch {
            addonManager.addonStates.collect { states ->
                _uiState.update { if (it.addonStates == states) it else it.copy(addonStates = states) }
            }
        }
        viewModelScope.launch {
            addonManager.vaultItems.collect { items ->
                _uiState.update { if (it.vaultItems == items) it else it.copy(vaultItems = items) }
            }
        }
        viewModelScope.launch {
            addonManager.hasVaultPinFlow.collect { hasPin ->
                _uiState.update { if (it.hasVaultPin == hasPin) it else it.copy(hasVaultPin = hasPin) }
            }
        }
        viewModelScope.launch {
            addonManager.vaultOpenMethod.collect { method ->
                _uiState.update { if (it.vaultOpenMethod == method) it else it.copy(vaultOpenMethod = method) }
            }
        }
        viewModelScope.launch {
            addonManager.vaultBiometricEnabled.collect { enabled ->
                _uiState.update { if (it.vaultBiometricEnabled == enabled) it else it.copy(vaultBiometricEnabled = enabled) }
            }
        }
        // Register lock-free isolated Add-on Runtime bridge (read-only snapshots on demand + discrete events)
        com.example.addons.AddonIsolationRuntime.registerHostBridge(
            provider = {
                val state = _uiState.value
                com.example.addons.AddonHostSnapshot(
                    themeMode = state.settings.themeMode,
                    accentColor = state.settings.accentColor,
                    artistMode = state.settings.activeArtistMode,
                    homeSongs = state.songs,
                    localFiles = state.localFiles,
                    downloads = state.downloads,
                    equalizerEnabled = state.settings.equalizerEnabled,
                    equalizerPreset = state.settings.equalizerPreset,
                    equalizerBandLevelsMb = state.settings.equalizerBandLevelsMb,
                    bassBoostPercent = state.settings.bassBoostPercent
                )
            },
            remoteSearch = { query -> searchMontageRemoteVideos(query) }
        )
        unregisterAddonIpcReceiver = com.example.addons.AddonIsolationRuntime.registerCrossProcessEventReceiver(application)
        viewModelScope.launch(vmExceptionHandler) {
            com.example.addons.AddonIsolationRuntime.events.collect { event ->
                when (event) {
                    is com.example.addons.AddonHostEvent.MediaProcessed -> {
                        onMediaProcessingOutputReady(event.source, event.result)
                    }
                    is com.example.addons.AddonHostEvent.PlayMediaFile -> {
                        playMontageExportedFile(event.filePath, event.title, event.isAudio)
                    }
                    is com.example.addons.AddonHostEvent.PlayVaultItem -> {
                        playVaultItem(event.vaultItem)
                    }
                    is com.example.addons.AddonHostEvent.VaultItemRestored -> {
                        addonManager.reloadVaultStateFromDisk()
                        repository.restoreVaultItemToDownloads(event.vaultItem, event.restoredFile)
                        val updatedSize = repository.calculateDownloadsStorageFormatted()
                        _uiState.update { it.copy(downloadsStorageSizeFormatted = updatedSize) }
                    }
                    is com.example.addons.AddonHostEvent.VaultStateChanged -> {
                        addonManager.reloadVaultStateFromDisk()
                    }
                    is com.example.addons.AddonHostEvent.DeleteCleanerCandidates -> {
                        deleteCleanerCandidates(event.candidates)
                    }
                    is com.example.addons.AddonHostEvent.UpdateEqualizer -> {
                        updateEqualizerSettings(
                            enabled = event.enabled,
                            preset = event.preset,
                            bandLevelsMb = event.bandLevelsMb,
                            bassBoostPercent = event.bassBoostPercent
                        )
                    }
                    is com.example.addons.AddonHostEvent.ShowMessage -> {
                        showSnackbar(event.message)
                    }
                }
            }
        }
        // Mirror discrete _playerState progress changes into _playbackProgressState
        viewModelScope.launch {
            _playerState
                .map { st ->
                    PlaybackProgressUiState(
                        currentPositionSeconds = st.currentPositionSeconds,
                        durationSeconds = st.durationSeconds,
                        bufferedPositionSeconds = st.bufferedPositionSeconds,
                        bufferedFraction = st.bufferedFraction,
                        isCachingPlaybackAhead = st.isCachingPlaybackAhead
                    )
                }
                .distinctUntilChanged()
                .collect { discreteProgress ->
                    _playbackProgressState.value = discreteProgress
                }
        }
        _playerState.update {
            it.copy(
                playbackSpeed = initialSettings.defaultPlaybackSpeed,
                voiceEffect = initialSettings.defaultVoiceEffect,
                voiceToneSlider = initialSettings.voiceToneSlider,
                echoStrengthPercent = initialSettings.echoStrengthPercent,
                echoSpacePercent = initialSettings.echoSpacePercent,
                isVideoMode = initialSettings.defaultVideoMode,
                isLyricsExpanded = initialSettings.playerLyricsExpanded,
                activeQualityOverride = initialSettings.preferredQuality,
                activeQualityHeightPx = initialSettings.effectiveFixedQualityHeightPx,
                isLooping = initialLoop,
                isShuffle = initialShuffle
            )
        }
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            runCatching { VolumeBoostManager.syncFromSettings(application, initialSettings) }
        }
        viewModelScope.launch(vmExceptionHandler) {
            VolumeBoostManager.state.collectLatest { boostState ->
                val cur = settingsManager.settings.value
                if (cur.volumeBoostEnabled != boostState.enabled ||
                    cur.volumeBoostPercent != boostState.boostPercent ||
                    cur.audioFrequencyPercent != boostState.frequencyPercent ||
                    cur.volumeBoostScope != boostState.scope
                ) {
                    settingsManager.updateVolumeBoostSettings(
                        enabled = boostState.enabled,
                        boostPercent = boostState.boostPercent,
                        frequencyPercent = boostState.frequencyPercent,
                        scope = boostState.scope
                    )
                }
            }
        }
        val persistedLocalFolders = runCatching { settingsManager.loadSubscribedLocalFolders() }.getOrDefault(emptyList())
        if (persistedLocalFolders.isNotEmpty()) {
            localSubscribedChannelSummaries.value = persistedLocalFolders.associateBy { summary ->
                ChannelSubscriptionDeduplicator.canonicalChannelKey(
                    summary.channelId,
                    summary.handle,
                    summary.title
                )
            }
            localChannelSubscriptions.value = localSubscribedChannelSummaries.value.keys
            refreshSubscribedChannelsState()
        }

        // Observe unified live downloads with throttling so high-frequency byte/speed ticks never flood Compose
        viewModelScope.launch(vmExceptionHandler) {
            var lastEmittedAtMs = 0L
            var lastStatusSignature = ""
            var lastPrimaryPercent = -1
            DownloadEngineManager.liveProgressMap.collectLatest { progressMap ->
                val statusSignature = progressMap.entries
                    .sortedBy { it.key }
                    .joinToString("|") { (k, v) -> "$k:${v.status.name}" }
                val primaryActive = progressMap.values.firstOrNull {
                    it.status == com.example.model.DownloadStatus.DOWNLOADING
                } ?: progressMap.values.firstOrNull {
                    it.status == com.example.model.DownloadStatus.PAUSED
                }
                val primaryPercent = primaryActive?.percent ?: 0
                val now = System.currentTimeMillis()
                val statusChanged = statusSignature != lastStatusSignature
                if (!statusChanged && progressMap.isNotEmpty()) {
                    val elapsed = now - lastEmittedAtMs
                    val waitMs = if (primaryPercent != lastPrimaryPercent) {
                        (250L - elapsed).coerceAtLeast(0L)
                    } else {
                        (450L - elapsed).coerceAtLeast(0L)
                    }
                    if (waitMs > 0L) {
                        delay(waitMs)
                    }
                }
                lastEmittedAtMs = System.currentTimeMillis()
                lastStatusSignature = statusSignature
                lastPrimaryPercent = primaryPercent
                _uiState.update { current ->
                    current.copy(
                        activeDownloadsMap = progressMap,
                        activeDownloadState = primaryActive,
                        activeDownloadSongId = primaryActive?.song?.id,
                        activeDownloadTitle = primaryActive?.song?.arabicTitle,
                        activeDownloadProgress = primaryPercent
                    )
                }
            }
        }

        // Restore last-played video state (minimized & paused if left running, or highlighted card if stopped before exit)
        restoreLastPlayedSessionOnStartup()

        // Connect MediaController immediately ONLY if RahmaPlaybackService is already running in this process
        // (prevents ghost playback without spinning up MediaSessionService needlessly on cold start)
        if (RahmaPlaybackService.isServiceRunning) {
            connectMediaController()
        }
        startPositionSyncLoop()

        // Always enable automatic zero-permission local media availability without any permission prompt dialog
        settingsManager.setLocalAccessPromptSeen()
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            runCatching { registerNetworkObserver() }
        }

        // Strict lazy tab-scoped startup: ONLY load data belonging to the initially visible tab.
        // Hidden tabs (Home, Local Files, Downloads, Shorts, Bluetooth) stay completely idle until opened.
        when (restoredPrimaryTab) {
            ScreenTab.HOME -> {
                refreshChannelFeed(force = false)
            }
            ScreenTab.LOCAL_FILES -> {
                if (initialSettings.showLocalDeviceFiles) {
                    viewModelScope.launch(vmExceptionHandler) {
                        delay(350L)
                        if (_uiState.value.currentTab == ScreenTab.LOCAL_FILES) {
                            localMediaObserversInitialized = true
                            registerLocalMediaObservers(initialSettings.grantedLocalFolderUris.toSet())
                            scanDeviceMedia(silent = true, force = false)
                        }
                    }
                }
            }
            ScreenTab.DOWNLOADS -> {
                viewModelScope.launch(vmExceptionHandler) {
                    delay(450L)
                    if (_uiState.value.currentTab == ScreenTab.DOWNLOADS) {
                        if (initialSettings.downloadStorageLocation == DownloadStorageLocation.CUSTOM_FOLDER &&
                            initialSettings.customDownloadTreeUri.isNotBlank()
                        ) {
                            repository.syncCustomDownloadFolderVideos(initialSettings.customDownloadTreeUri)
                        }
                        triggerDownloadedVideoRecognition(allowOnline = isInternetAvailable())
                    }
                }
            }
            else -> {
                refreshChannelFeed(force = false)
            }
        }

        // Observe live YouTube channel media + local device VIDEO files + featured prefs + settings
        val localSongsFlow = combine(
            repository.getAllLocalFiles(),
            settingsManager.settings.map {
                it.showLocalDeviceFiles && (it.showLocalMediaInHomeFeed || it.showLocalMediaInSearch)
            }.distinctUntilChanged()
        ) { local, showLocalInHomeOrSearch ->
            if (showLocalInHomeOrSearch) {
                local.filter {
                    LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO"
                }.map(RahmaCatalog::localFileEntityToSong)
            } else {
                emptyList()
            }
        }.distinctUntilChanged()

        val offlineFeedInputsFlow = combine(
            repository.getAllDownloads().distinctUntilChanged(),
            repository.getAllLocalFiles().distinctUntilChanged(),
            offlineStatusFlow
        ) { downloadsList, rawLocalFiles, offlineNow ->
            if (offlineNow) {
                Triple(downloadsList, rawLocalFiles, true)
            } else {
                Triple(emptyList(), emptyList(), false)
            }
        }.distinctUntilChanged()

        viewModelScope.launch(vmExceptionHandler) {
            combine(
                repository.getCachedChannelMedia(),
                localSongsFlow,
                repository.getFeaturedPreferences(),
                settingsManager.settings,
                offlineFeedInputsFlow
            ) { channelSongs, localMediaSongs, featuredPrefs, activeSettings, offlineInputs ->
                val (downloadsList, rawLocalFiles, isOfflineNow) = offlineInputs
                var autoFeaturedCount = 0
                val rawFeedBase = if (isOfflineNow) {
                    RahmaCatalog.buildOfflineOnlySongs(
                        downloads = downloadsList,
                        channelSongs = channelSongs,
                        localFiles = rawLocalFiles,
                        settings = activeSettings,
                        includeSearchLocalFallback = true
                    )
                } else {
                    channelSongs + localMediaSongs
                }
                val rawCombined = rawFeedBase
                    .let { list ->
                        if (activeSettings.basimKarbalaiModeEnabled) {
                            RahmaCatalog.filterForBasimMode(list)
                        } else {
                            list
                        }
                    }
                    .sortedByDescending { song ->
                        when {
                            activeSettings.basimKarbalaiModeEnabled && RahmaCatalog.isOfficialBasimChannel(song) -> 2
                            activeSettings.basimKarbalaiModeEnabled && RahmaCatalog.isBasimRelatedSong(song) -> 1
                            activeSettings.rahmaRiadModeEnabled && RahmaCatalog.isOfficialRahmaChannel(song) -> 2
                            activeSettings.rahmaRiadModeEnabled && RahmaCatalog.isRahmaRelatedSong(song) -> 1
                            else -> 0
                        }
                    }
                val combinedSongs = rawCombined.map { song ->
                    if (activeSettings.basimKarbalaiModeEnabled) {
                        song.copy(isFeatured = false)
                    } else {
                        val explicitPref = featuredPrefs[song.id]
                        val autoHighlightEligible = if (activeSettings.rahmaRiadModeEnabled) {
                            RahmaCatalog.isOfficialRahmaChannel(song)
                        } else {
                            true
                        }
                        val isFeat = explicitPref ?: if (!isOfflineNow && !song.isShort && !song.isUserImported && autoHighlightEligible && autoFeaturedCount < 6) {
                            autoFeaturedCount++
                            true
                        } else {
                            false
                        }
                        song.copy(isFeatured = isFeat)
                    }
                }
                val featuredOnly = if (activeSettings.basimKarbalaiModeEnabled) {
                    emptyList()
                } else {
                    RahmaCatalog.filterByEnabledSources(
                        combinedSongs.filter { it.isFeatured },
                        activeSettings
                    )
                }
                val combinedReels = if (isOfflineNow) {
                    combinedSongs
                        .filter { RahmaCatalog.isShortClipSong(it) }
                        .map { s ->
                            RahmaReel(
                                id = s.id,
                                title = s.arabicTitle.ifBlank { s.title },
                                caption = s.description.ifBlank { s.arabicTitle },
                                sourceUrl = s.externalUrl?.takeIf { it.isNotBlank() } ?: s.resolvedStreamUrl.orEmpty(),
                                youtubeVideoId = s.youtubeVideoId,
                                thumbnailUrl = s.thumbnailUrl,
                                channelAvatarUrl = s.channelAvatarUrl,
                                resolvedStreamUrl = s.resolvedStreamUrl,
                                platformLabel = s.sourcePlatform.ifBlank { "أوفلاين" },
                                songTitle = s.arabicTitle.ifBlank { s.title },
                                dateText = s.publishDate,
                                viewsCount = s.viewsCount,
                                isUserImported = s.isUserImported,
                                tags = if (s.isUserImported) listOf("محلي", "شورتس") else listOf("أوفلاين", "شورتس"),
                                channelHandle = s.channelHandle,
                                likesCountText = s.likesCount,
                                dislikesCountText = s.dislikesCount
                            )
                        }
                } else {
                    val channelShortsAsReels = channelSongs
                        .filter { RahmaCatalog.isShortClipSong(it) && RahmaCatalog.isYouTubeOnlineSong(it) }
                        .map { s ->
                            val isTrending = RahmaCatalog.parseViewsMetric(s.viewsCount) >= 100_000L
                            RahmaReel(
                                id = s.id,
                                title = s.arabicTitle,
                                caption = s.description.ifBlank { s.arabicTitle },
                                sourceUrl = s.externalUrl?.takeIf { it.isNotBlank() }
                                    ?: if (s.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${s.youtubeVideoId}" else "",
                                youtubeVideoId = s.youtubeVideoId,
                                thumbnailUrl = s.thumbnailUrl,
                                channelAvatarUrl = s.channelAvatarUrl,
                                platformLabel = s.sourcePlatform.ifBlank { "يوتيوب" },
                                songTitle = s.arabicTitle,
                                dateText = s.publishDate,
                                viewsCount = s.viewsCount,
                                isUserImported = false,
                                tags = if (isTrending) listOf("يوتيوب", "شورتس", "رائج") else listOf("يوتيوب", "شورتس"),
                                channelHandle = s.channelHandle,
                                likesCountText = s.likesCount,
                                dislikesCountText = s.dislikesCount
                            )
                        }
                    val localShortReels = if (activeSettings.showLocalMediaInHomeFeed) {
                        combinedSongs
                            .filter { RahmaCatalog.isLocalMediaSong(it) && RahmaCatalog.isShortClipSong(it) }
                            .map { s ->
                                RahmaReel(
                                    id = s.id,
                                    title = s.arabicTitle.ifBlank { s.title },
                                    caption = s.description.ifBlank { s.arabicTitle },
                                    sourceUrl = s.externalUrl?.takeIf { it.isNotBlank() } ?: s.resolvedStreamUrl.orEmpty(),
                                    youtubeVideoId = s.youtubeVideoId,
                                    thumbnailUrl = s.thumbnailUrl,
                                    channelAvatarUrl = s.channelAvatarUrl,
                                    resolvedStreamUrl = s.resolvedStreamUrl,
                                    platformLabel = s.sourcePlatform.ifBlank { "محلي" },
                                    songTitle = s.arabicTitle.ifBlank { s.title },
                                    dateText = s.publishDate,
                                    viewsCount = s.viewsCount,
                                    isUserImported = s.isUserImported,
                                    tags = listOf("محلي", "شورتس"),
                                    channelHandle = s.channelHandle,
                                    likesCountText = s.likesCount,
                                    dislikesCountText = s.dislikesCount
                                )
                            }
                    } else {
                        emptyList()
                    }
                    RahmaCatalog.filterReelsByEnabledSources(
                        (channelShortsAsReels + localShortReels).distinctBy { it.youtubeVideoId.ifBlank { it.id } },
                        activeSettings
                    )
                }
                Triple(combinedSongs, featuredOnly, combinedReels) to (activeSettings to isOfflineNow)
            }.combine(remoteVideoSocialStats) { (feeds, settingsAndOffline), socialStatsMap ->
                val (activeSettings, isOfflineNow) = settingsAndOffline
                val (combinedSongs, featuredOnly, combinedReels) = feeds
                fun enrichSong(song: Song): Song {
                    val stat = socialStatsMap[song.youtubeVideoId] ?: return song
                    return song.copy(
                        likesCount = stat.likesCountText.takeIf { it.isNotBlank() } ?: song.likesCount,
                        dislikesCount = stat.dislikesCountText.takeIf { it.isNotBlank() } ?: song.dislikesCount,
                        viewsCount = stat.viewsCountText.takeIf { it.isNotBlank() } ?: song.viewsCount,
                        channelId = stat.channelId.takeIf { it.isNotBlank() } ?: song.channelId,
                        channelSubscribersCount = stat.channelSubscribersText.takeIf { it.isNotBlank() } ?: song.channelSubscribersCount,
                        channelAvatarUrl = stat.channelAvatarUrl.takeIf { it.startsWith("http", true) } ?: song.channelAvatarUrl,
                        channelHandle = stat.channelHandle.takeIf { it.isNotBlank() } ?: song.channelHandle,
                        description = stat.description.takeIf { it.length > song.description.length } ?: song.description
                    )
                }
                val enrichedSongs = combinedSongs.map(::enrichSong)
                val enrichedFeatured = featuredOnly.map(::enrichSong)
                val enrichedReels = combinedReels.map { reel ->
                    val stat = socialStatsMap[reel.youtubeVideoId] ?: return@map reel
                    reel.copy(
                        likesCountText = stat.likesCountText.takeIf { it.isNotBlank() } ?: reel.likesCountText,
                        dislikesCountText = stat.dislikesCountText.takeIf { it.isNotBlank() } ?: reel.dislikesCountText,
                        viewsCount = stat.viewsCountText.takeIf { it.isNotBlank() } ?: reel.viewsCount,
                        channelId = stat.channelId.takeIf { it.isNotBlank() } ?: reel.channelId,
                        channelSubscribersCount = stat.channelSubscribersText.takeIf { it.isNotBlank() } ?: reel.channelSubscribersCount,
                        channelAvatarUrl = stat.channelAvatarUrl.takeIf { it.startsWith("http", true) } ?: reel.channelAvatarUrl,
                        channelHandle = stat.channelHandle.takeIf { it.isNotBlank() } ?: reel.channelHandle
                    )
                }
                Triple(enrichedSongs, enrichedFeatured, enrichedReels) to (activeSettings to isOfflineNow)
            }
                .flowOn(Dispatchers.Default)
                .collectLatest { (feeds, settingsAndOffline) ->
                    val (activeSettings, isOfflineNow) = settingsAndOffline
                    val (combinedSongs, featuredOnly, combinedReels) = feeds
                    val dislikedKw = settingsManager.dislikedKeywords.value
                    val snapshot = _uiState.value
                    val activeTab = snapshot.currentTab
                    val isSearchVisible = snapshot.isSearchResultsVisible
                    val needsHomeFeed = activeTab == ScreenTab.HOME || isSearchVisible
                    val needsShortsFeed = activeTab == ScreenTab.SHORTS || (activeTab == ScreenTab.HOME && activeSettings.showReelsInHome)
                    if (!needsHomeFeed) {
                        pendingHomeRecompute = true
                    }
                    if (!needsShortsFeed) {
                        pendingShortsRecompute = true
                    }
                    val (shortsReels, homeShelfReels, sortedSongs, featuredFiltered, offlineSearchVideos) = withContext(Dispatchers.Default) {
                        val current = _uiState.value
                        val scoped = if (needsShortsFeed) {
                            pendingShortsRecompute = false
                            buildScopedReels(
                                rawReels = combinedReels,
                                injectedReels = current.injectedShortReels,
                                settings = activeSettings,
                                dislikedIds = current.dislikedIds,
                                dislikedKeywords = dislikedKw,
                                isOffline = isOfflineNow
                            )
                        } else {
                            current.reels to current.homeReels
                        }
                        val stabilizedSongs = if (needsHomeFeed) {
                            pendingHomeRecompute = false
                            val sorted = applyFilterAndSearch(
                                allSongs = combinedSongs,
                                smartRemoteSongs = if (isOfflineNow) emptyList() else current.smartSearchResults,
                                category = current.selectedCategory,
                                query = current.searchQuery,
                                settings = activeSettings,
                                sortOption = current.sortOption,
                                likedIds = current.likedIds,
                                sourceFilter = current.selectedHomeSourceFilter,
                                favoriteSongs = current.favoriteSongs,
                                recentPlayed = current.recentPlayed,
                                searchHistory = current.searchHistory,
                                dislikedIds = current.dislikedIds,
                                dislikedKeywords = dislikedKw,
                                showShortClipsInHome = current.showShortClipsInHome
                            )
                            val sig = homeFeedSignature(
                                category = current.selectedCategory,
                                query = current.searchQuery,
                                sortOption = current.sortOption,
                                sourceFilter = current.selectedHomeSourceFilter,
                                showShortClipsInHome = current.showShortClipsInHome,
                                settings = activeSettings
                            )
                            applyPinnedHomeOrderIfMatching(sorted, sig)
                        } else {
                            current.songs
                        }
                        val feat = if (needsHomeFeed) {
                            RahmaCatalog.filterHomeShortClips(featuredOnly, current.showShortClipsInHome)
                        } else {
                            current.featuredSongs
                        }
                        val offlineSearch = if (isOfflineNow &&
                            current.isSearchResultsVisible &&
                            current.searchQuery.isNotBlank() &&
                            current.searchTargetType == YouTubeSearchTargetType.VIDEOS
                        ) {
                            applyFilterAndSearch(
                                allSongs = combinedSongs,
                                smartRemoteSongs = emptyList(),
                                category = SongCategory.ALL,
                                query = current.searchQuery.trim(),
                                settings = activeSettings,
                                dislikedIds = current.dislikedIds,
                                dislikedKeywords = dislikedKw,
                                showShortClipsInHome = current.showShortClipsInHome,
                                forSearch = true
                            )
                        } else {
                            null
                        }
                        listOf(scoped.first, scoped.second, stabilizedSongs, feat, offlineSearch)
                    }
                    @Suppress("UNCHECKED_CAST")
                    _uiState.update { current ->
                        current.copy(
                            isOffline = isOfflineNow,
                            allSongs = combinedSongs,
                            featuredSongs = if (needsHomeFeed) featuredFiltered as List<Song> else current.featuredSongs,
                            songs = if (needsHomeFeed) sortedSongs as List<Song> else current.songs,
                            allRawReels = combinedReels,
                            reels = if (!needsShortsFeed) {
                                current.reels
                            } else if (current.scopedLocalShortsFolderName != null && current.scopedLocalShortsReels.isNotEmpty()) {
                                current.scopedLocalShortsReels
                            } else {
                                shortsReels as List<RahmaReel>
                            },
                            homeReels = if (needsShortsFeed) homeShelfReels as List<RahmaReel> else current.homeReels,
                            smartSearchResults = if (isOfflineNow) emptyList() else current.smartSearchResults,
                            searchVideoResults = (offlineSearchVideos as? List<Song>) ?: current.searchVideoResults,
                            searchChannelResults = if (isOfflineNow) emptyList() else current.searchChannelResults,
                            searchPlaylistResults = if (isOfflineNow) emptyList() else current.searchPlaylistResults
                        )
                    }
                }
        }

        // Single coalesced background recomputation loop scoped strictly to the active visible tab
        viewModelScope.launch(Dispatchers.Default + vmExceptionHandler) {
            derivedRecomputeTrigger.collectLatest { tick ->
                if (tick == 0L) return@collectLatest
                delay(120)
                val current = _uiState.value
                val activeTab = current.currentTab
                val isSearchVisible = current.isSearchResultsVisible
                val needsHomeFeed = activeTab == ScreenTab.HOME || isSearchVisible
                val needsShortsFeed = activeTab == ScreenTab.SHORTS || (activeTab == ScreenTab.HOME && current.settings.showReelsInHome)
                if (!needsHomeFeed) {
                    pendingHomeRecompute = true
                }
                if (!needsShortsFeed) {
                    pendingShortsRecompute = true
                }
                if (!needsHomeFeed && !needsShortsFeed) {
                    return@collectLatest
                }

                val dislikedKw = settingsManager.dislikedKeywords.value
                val isOfflineNow = offlineStatusFlow.value || current.isOffline
                val (shortsReels, homeShelfReels) = if (needsShortsFeed) {
                    pendingShortsRecompute = false
                    buildScopedReels(
                        rawReels = current.allRawReels.ifEmpty { current.reels },
                        injectedReels = current.injectedShortReels,
                        settings = current.settings,
                        dislikedIds = current.dislikedIds,
                        dislikedKeywords = dislikedKw,
                        isOffline = isOfflineNow
                    )
                } else {
                    current.reels to current.homeReels
                }
                val stabilizedSongs = if (needsHomeFeed) {
                    pendingHomeRecompute = false
                    val sortedSongs = applyFilterAndSearch(
                        allSongs = current.allSongs,
                        smartRemoteSongs = if (isOfflineNow) emptyList() else current.smartSearchResults,
                        category = current.selectedCategory,
                        query = current.searchQuery,
                        settings = current.settings,
                        sortOption = current.sortOption,
                        likedIds = current.likedIds,
                        sourceFilter = current.selectedHomeSourceFilter,
                        favoriteSongs = current.favoriteSongs,
                        recentPlayed = current.recentPlayed,
                        searchHistory = current.searchHistory,
                        dislikedIds = current.dislikedIds,
                        dislikedKeywords = dislikedKw,
                        showShortClipsInHome = current.showShortClipsInHome
                    )
                    val sig = homeFeedSignature(
                        category = current.selectedCategory,
                        query = current.searchQuery,
                        sortOption = current.sortOption,
                        sourceFilter = current.selectedHomeSourceFilter,
                        showShortClipsInHome = current.showShortClipsInHome,
                        settings = current.settings
                    )
                    applyPinnedHomeOrderIfMatching(sortedSongs, sig)
                } else {
                    current.songs
                }
                val updatedSearchVideoResults = if (isSearchVisible &&
                    current.searchQuery.isNotBlank() &&
                    current.searchTargetType == YouTubeSearchTargetType.VIDEOS
                ) {
                    val trimmedQuery = current.searchQuery.trim()
                    val matchingCatalog = applyFilterAndSearch(
                        allSongs = current.allSongs,
                        smartRemoteSongs = emptyList(),
                        category = SongCategory.ALL,
                        query = trimmedQuery,
                        settings = current.settings,
                        dislikedIds = current.dislikedIds,
                        dislikedKeywords = dislikedKw,
                        showShortClipsInHome = current.showShortClipsInHome,
                        forSearch = true
                    )
                    val remoteOnly = if (isOfflineNow) {
                        emptyList()
                    } else {
                        (current.searchVideoResults + current.smartSearchResults)
                            .filter { RahmaCatalog.isYouTubeOnlineSong(it) && !it.isUserImported }
                            .distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                    }
                    when (current.searchSortMode) {
                        SearchResultSortMode.MOST_RELEVANT -> RahmaCatalog.mergeAndRankSmartSearch(
                            localSongs = matchingCatalog,
                            remoteSongs = remoteOnly,
                            query = trimmedQuery,
                            prioritizeRahmaRiad = current.settings.rahmaRiadModeEnabled
                        )
                        SearchResultSortMode.NEWEST -> RahmaCatalog.sortChannelVideos(
                            (remoteOnly + matchingCatalog).distinctBy { it.youtubeVideoId.ifBlank { it.id } },
                            ChannelVideoSortMode.NEWEST
                        )
                        SearchResultSortMode.OLDEST -> RahmaCatalog.sortChannelVideos(
                            (remoteOnly + matchingCatalog).distinctBy { it.youtubeVideoId.ifBlank { it.id } },
                            ChannelVideoSortMode.OLDEST
                        )
                        SearchResultSortMode.MOST_VIEWED -> RahmaCatalog.sortChannelVideos(
                            (remoteOnly + matchingCatalog).distinctBy { it.youtubeVideoId.ifBlank { it.id } },
                            ChannelVideoSortMode.POPULAR
                        )
                    }
                } else {
                    current.searchVideoResults
                }
                _uiState.update { latest ->
                    latest.copy(
                        songs = if (needsHomeFeed) stabilizedSongs else latest.songs,
                        reels = if (!needsShortsFeed) {
                            latest.reels
                        } else if (latest.scopedLocalShortsFolderName != null && latest.scopedLocalShortsReels.isNotEmpty()) {
                            latest.scopedLocalShortsReels
                        } else {
                            shortsReels
                        },
                        homeReels = if (needsShortsFeed) homeShelfReels else latest.homeReels,
                        searchVideoResults = updatedSearchVideoResults
                    )
                }
                // Warm top 2 Shorts streams ONLY while the user is actually inside the Shorts tab
                if (activeTab == ScreenTab.SHORTS &&
                    shortsReels.isNotEmpty() &&
                    !isOfflineNow &&
                    !AppCacheManager.isBoostCurrentlyActive()
                ) {
                    val topReels = shortsReels.take(2)
                    val topReelIds = topReels.map { it.id }
                    if (topReelIds != lastPreloadedReelIds) {
                        lastPreloadedReelIds = topReelIds
                        AppCacheManager.preloadReelsStreamsAndChunks(
                            context = getApplication(),
                            reels = topReels,
                            preferredQuality = current.settings.preferredQuality,
                            maxResolveCount = 2,
                            maxChunkPrefetchCount = if (DevicePerformanceProfile.effectiveTier(getApplication<Application>()) == DevicePerformanceProfile.PerformanceTier.LOW_END) 1 else 2,
                            scope = "shorts_warm",
                            startFromMostReplayed = current.settings.shortsMostReplayedEnabled,
                            targetHeightPx = current.settings.effectiveFixedQualityHeightPx
                        )
                    }
                }
                // Lightweight lookahead ONLY while the user is actively viewing the Home tab (never from hidden tabs)
                if (activeTab == ScreenTab.HOME &&
                    !isSearchVisible &&
                    stabilizedSongs.isNotEmpty() &&
                    !isOfflineNow &&
                    !AppCacheManager.isBoostCurrentlyActive()
                ) {
                    val topOnlineSongs = stabilizedSongs
                        .filterNot { it.id.startsWith("local_") }
                        .take(2)
                    val topSongIds = topOnlineSongs.map { it.id }
                    if (topOnlineSongs.isNotEmpty() && topSongIds != lastPreloadedHomeIds) {
                        lastPreloadedHomeIds = topSongIds
                        val chunkPrefetch = if (DevicePerformanceProfile.effectiveTier(getApplication<Application>()) == DevicePerformanceProfile.PerformanceTier.HIGH_END) 1 else 0
                        AppCacheManager.preloadSongsStreamsAndChunks(
                            context = getApplication(),
                            songs = topOnlineSongs,
                            preferredQuality = current.settings.preferredQuality,
                            maxResolveCount = 1,
                            maxChunkPrefetchCount = chunkPrefetch,
                            scope = "home_stream",
                            targetHeightPx = current.settings.effectiveFixedQualityHeightPx
                        )
                    }
                }
            }
        }

        // Collect favorites entities from Room + hydrate full Song list cleanly on Default dispatcher
        viewModelScope.launch(vmExceptionHandler) {
            combine(
                repository.getFavoriteEntities(),
                _uiState.map { Triple(it.allSongs, it.smartSearchResults, it.downloads) }.distinctUntilChanged()
            ) { favEntities, (allSongs, smartResults, downloads) ->
                val lookupPool = (allSongs + smartResults).associateBy { it.id }
                val favIds = favEntities.map { it.songId }.toSet()
                val hydratedSongs = favEntities.mapNotNull { entity ->
                    val matched = lookupPool[entity.songId]
                    if (matched != null) {
                        matched
                    } else {
                        val downloadedMatch = downloads.find { it.songId == entity.songId }
                        val resolvedTitle = entity.titleSnapshot.ifBlank {
                            downloadedMatch?.title ?: ""
                        }
                        if (resolvedTitle.isBlank() && entity.youtubeVideoId.isBlank() && entity.externalUrl.isBlank()) {
                            null
                        } else {
                            Song(
                                id = entity.songId,
                                title = resolvedTitle.ifBlank { "مقطع مفضل" },
                                arabicTitle = resolvedTitle.ifBlank { "مقطع مفضل" },
                                category = if (entity.isShort) SongCategory.REELS else SongCategory.LATEST,
                                durationFormatted = entity.durationFormatted.ifBlank {
                                    downloadedMatch?.durationFormatted ?: if (entity.isShort) "شورتس" else "0:00"
                                },
                                viewsCount = entity.viewsCount,
                                composer = entity.channelName.ifBlank { "يوتيوب" },
                                lyricist = entity.channelHandle,
                                isVideoAvailable = entity.mediaType != "AUDIO",
                                youtubeVideoId = entity.youtubeVideoId,
                                thumbnailUrl = entity.thumbnailUrl.ifBlank {
                                    if (entity.youtubeVideoId.isNotBlank()) "https://i.ytimg.com/vi/${entity.youtubeVideoId}/hqdefault.jpg" else null
                                },
                                sourcePlatform = entity.channelName.ifBlank { "يوتيوب" },
                                externalUrl = entity.externalUrl.ifBlank {
                                    downloadedMatch?.let { com.example.data.DownloadFolderManager.toPlayableUriString(it.localFilePath) }
                                        ?: if (entity.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${entity.youtubeVideoId}" else null
                                },
                                localFilePath = downloadedMatch?.localFilePath,
                                isShort = entity.isShort,
                                channelHandle = entity.channelHandle,
                                mediaType = entity.mediaType.ifBlank { "VIDEO" }
                            )
                        }
                    }
                }
                favIds to hydratedSongs
            }
                .flowOn(Dispatchers.Default)
                .collectLatest { (ids, songsList) ->
                    val prev = _uiState.value
                    if (prev.favoriteIds == ids && prev.favoriteSongs == songsList) return@collectLatest
                    _uiState.update { current ->
                        current.copy(
                            favoriteIds = ids,
                            favoriteSongs = songsList
                        )
                    }
                    derivedRecomputeTrigger.value = derivedRecomputeTrigger.value + 1L
                }
        }

        // Collect persistent dislikes and re-rank suggestions + reels on background dispatcher
        viewModelScope.launch(vmExceptionHandler) {
            combine(
                settingsManager.dislikedIds,
                settingsManager.dislikedKeywords,
                settingsManager.dislikedSnapshots,
                _uiState.map {
                    Triple(it.allSongs, it.smartSearchResults, it.channelState.videos)
                }.distinctUntilChanged()
            ) { ids, _, snapshots, (allSongs, smartResults, channelVideos) ->
                val snapshotById = snapshots.associateBy { it.id }
                val snapshotByYt = snapshots.filter { it.youtubeVideoId.isNotBlank() }.associateBy { it.youtubeVideoId }
                val catalogPool = (allSongs + smartResults + channelVideos)
                val catalogById = catalogPool.associateBy { it.id }
                val catalogByYt = catalogPool.filter { it.youtubeVideoId.isNotBlank() }.associateBy { it.youtubeVideoId }

                val hydrated = buildList {
                    snapshots.forEach { snap ->
                        if (ids.contains(snap.id) || (snap.youtubeVideoId.isNotBlank() && ids.contains(snap.youtubeVideoId))) {
                            val enriched = catalogById[snap.id]
                                ?: snap.youtubeVideoId.takeIf { it.isNotBlank() }?.let { catalogByYt[it] }
                                ?: snap
                            add(enriched)
                        }
                    }
                    ids.forEach { rawId ->
                        if (snapshotById[rawId] == null && snapshotByYt[rawId] == null) {
                            val fallbackSong = catalogById[rawId] ?: catalogByYt[rawId]
                            if (fallbackSong != null) {
                                add(fallbackSong)
                            }
                        }
                    }
                }.distinctBy { it.youtubeVideoId.ifBlank { it.id } }

                ids to hydrated
            }
                .flowOn(Dispatchers.Default)
                .collectLatest { (ids, dislikedList) ->
                    val prev = _uiState.value
                    if (prev.dislikedIds == ids && prev.dislikedSongs == dislikedList) return@collectLatest
                    _uiState.update { current ->
                        current.copy(
                            dislikedIds = ids,
                            dislikedSongs = dislikedList
                        )
                    }
                    derivedRecomputeTrigger.value = derivedRecomputeTrigger.value + 1L
                }
        }

        // Collect persistent likes for Reels and Player
        viewModelScope.launch(vmExceptionHandler) {
            repository.getLikedReelIds().collectLatest { ids ->
                if (_uiState.value.likedIds == ids) return@collectLatest
                _uiState.update { current -> current.copy(likedIds = ids) }
                derivedRecomputeTrigger.value = derivedRecomputeTrigger.value + 1L
            }
        }

        // Sync & observe Firebase Auth state off the critical first-frame render path so cold start
        // never blocks ViewRootImpl SurfaceSyncGroup on synchronous Firebase/Firestore init.
        viewModelScope.launch(vmExceptionHandler) {
            delay(250L)
            val auth = withContext(Dispatchers.IO) {
                runCatching { Firebase.auth }.getOrNull()
            } ?: return@launch
            runCatching {
                val initialUser = auth.currentUser
                if (initialUser != null) {
                    syncSignedInUser(initialUser)
                }
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    val user = firebaseAuth.currentUser
                    if (user != null) {
                        syncSignedInUser(user)
                    } else {
                        activeSyncedUserId = null
                        cloudProfileSyncJob?.cancel()
                        cloudFavoritesJob?.cancel()
                        cloudSubscriptionsJob?.cancel()
                        cloudDownloadsJob?.cancel()
                        cloudDownloadPushJob?.cancel()
                        cloudWatchHistoryJob?.cancel()
                        cloudWatchHistoryPushJob?.cancel()
                        youtubeAccountSyncJob?.cancel()
                        subscribedNotifSyncJob?.cancel()
                        lastEnrichedCloudDownloadsSignature = ""
                        lastYouTubeSyncToken = ""
                        lastYouTubeSyncCompletedAtMs = 0L
                        cloudDownloadsFlow.value = emptyList()
                        syncedCloudDownloadSignatures.clear()
                        cloudSubscribedChannelSummaries.value = emptyList()
                        _uiState.update { it.copy(authUser = null) }
                        refreshSubscribedChannelsState()
                    }
                }
                authStateListener = listener
                auth.addAuthStateListener(listener)
            }
        }

        // Collect local downloads merged with account cloud downloads & storage stats
        var isFirstDownloadsEmission = true
        viewModelScope.launch(vmExceptionHandler) {
            combine(
                repository.getAllDownloads(),
                cloudDownloadsFlow
            ) { localDownloads, cloudList ->
                localDownloads to cloudList
            }.collectLatest { (localDownloads, cloudList) ->
                if (isFirstDownloadsEmission) {
                    isFirstDownloadsEmission = false
                } else {
                    delay(180)
                }
                val storageSize = runCatching { repository.calculateDownloadsStorageFormatted() }
                    .getOrDefault(_uiState.value.downloadsStorageSizeFormatted)
                val mergedList = withContext(Dispatchers.Default) {
                    runCatching { mergeLocalAndCloudDownloads(localDownloads, cloudList) }
                        .getOrDefault(localDownloads)
                }
                _uiState.update {
                    it.copy(
                        downloads = mergedList,
                        downloadsStorageSizeFormatted = storageSize
                    )
                }
                if (localDownloads.any { dl ->
                        !dl.isCloudOnly &&
                            dl.downloadType == DownloadType.FULL_VIDEO &&
                            dl.status == DownloadStatus.COMPLETED &&
                            (dl.widthPx <= 0 || dl.heightPx <= 0) &&
                            dl.localFilePath.isNotBlank()
                    }
                ) {
                    if (probeDownloadDimensionsJob?.isActive != true) {
                        probeDownloadDimensionsJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
                            runCatching { repository.probeMissingDownloadVideoDimensions(localDownloads) }
                        }
                    }
                }
                val signedInUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
                if (!signedInUid.isNullOrBlank() && activeSyncedUserId == signedInUid) {
                    runCatching { syncCompletedLocalDownloadsToCloud(signedInUid, localDownloads) }
                }
            }
        }

        // Collect notifications
        viewModelScope.launch(vmExceptionHandler) {
            repository.getNotifications().collectLatest { list ->
                _uiState.update { it.copy(notifications = list) }
            }
        }

        // Collect unread count
        viewModelScope.launch(vmExceptionHandler) {
            repository.getUnreadCount().collectLatest { count ->
                _uiState.update { it.copy(unreadNotificationsCount = count) }
            }
        }

        // Collect search history
        viewModelScope.launch(vmExceptionHandler) {
            settingsManager.searchHistory.collectLatest { history ->
                if (_uiState.value.searchHistory == history) return@collectLatest
                _uiState.update { current -> current.copy(searchHistory = history) }
                derivedRecomputeTrigger.value = derivedRecomputeTrigger.value + 1L
            }
        }

        // Collect settings and sync with ExoPlayer, feed source config, artist mode, default Home content, and local media observers
        var previousSourceSignature: List<Any>? = null
        var previousHomeContentKey: Pair<com.example.model.DefaultHomeContent, String>? = null
        viewModelScope.launch(vmExceptionHandler) {
            settingsManager.settings.collectLatest { s ->
                _uiState.update { current ->
                    val artistChanged = s.activeArtistMode != current.settings.activeArtistMode
                    val nextInjected = if (artistChanged) emptyList() else current.injectedShortReels
                    val nextSourceFilter = current.selectedHomeSourceFilter?.takeIf { s.configFor(it).enabled }
                    val nextCategory = if (s.basimKarbalaiModeEnabled &&
                        (current.selectedCategory == SongCategory.CONCERTS || current.selectedCategory == SongCategory.FEATURED)
                    ) {
                        SongCategory.ALL
                    } else {
                        current.selectedCategory
                    }
                    val nextBasimTopic = if (s.basimKarbalaiModeEnabled) current.selectedBasimTopic else null
                    val nextQuery = if (s.basimKarbalaiModeEnabled && RahmaCatalog.isSongSearchQuery(current.searchQuery)) {
                        ""
                    } else {
                        current.searchQuery
                    }
                    val nextSmartResults = if (s.basimKarbalaiModeEnabled) {
                        if (nextQuery.isBlank()) emptyList() else RahmaCatalog.filterForBasimMode(current.smartSearchResults)
                    } else {
                        current.smartSearchResults
                    }
                    current.copy(
                        settings = s,
                        selectedCategory = nextCategory,
                        selectedBasimTopic = nextBasimTopic,
                        selectedHomeSourceFilter = nextSourceFilter,
                        searchQuery = nextQuery,
                        smartSearchResults = nextSmartResults,
                        injectedShortReels = nextInjected
                    )
                }
                derivedRecomputeTrigger.value = derivedRecomputeTrigger.value + 1L
                applyExoPlayerSettings(s)
                if (previousSourceSignature != null || s.equalizerEnabled) {
                    AudioEqualizerManager.syncFromSettings(s)
                }
                if (previousSourceSignature != null && (localMediaObserversInitialized || _uiState.value.currentTab == ScreenTab.LOCAL_FILES)) {
                    registerLocalMediaObservers(s.grantedLocalFolderUris.toSet())
                }

                val homeContentKey = s.defaultHomeContent to s.customHomeContentQuery.trim()
                val prevHomeContent = previousHomeContentKey
                previousHomeContentKey = homeContentKey
                val homeContentChanged = prevHomeContent != null && prevHomeContent != homeContentKey

                val sourceSignature = listOf<Any>(
                    s.rahmaRiadModeEnabled,
                    s.basimKarbalaiModeEnabled,
                    s.configFor(LinkSourceType.YOUTUBE).enabled,
                    s.configFor(LinkSourceType.YOUTUBE).customUrl,
                    s.customLinkDomains,
                    s.defaultHomeContent,
                    s.customHomeContentQuery.trim()
                )
                val prev = previousSourceSignature
                previousSourceSignature = sourceSignature
                if (prev != null && prev != sourceSignature) {
                    if (homeContentChanged) {
                        showSnackbar("تم تحديث محتوى الصفحة الرئيسية الافتراضي إلى: ${s.effectiveDefaultHomeContentLabel} ✨")
                    }
                    refreshChannelFeedWithSettings(s, force = true, replaceCache = homeContentChanged)
                }
            }
        }

        // Collect cached local video files only
        viewModelScope.launch(vmExceptionHandler) {
            repository.getAllLocalFiles().collectLatest { files ->
                _uiState.update {
                    it.copy(
                        localFiles = files.filter { file ->
                            LocalMediaScanner.resolveEntityMediaType(file) == "VIDEO"
                        }
                    )
                }
            }
        }

        // Collect custom playlists
        viewModelScope.launch(vmExceptionHandler) {
            repository.getAllPlaylists().collectLatest { playlistsList ->
                _uiState.update { it.copy(playlists = playlistsList) }
            }
        }

        // Collect playlist items
        viewModelScope.launch(vmExceptionHandler) {
            repository.getAllPlaylistItems().collectLatest { itemsList ->
                _uiState.update { it.copy(playlistItems = itemsList) }
            }
        }

        // Keep unfiltered cached YouTube/playlist songs available so saved playlists always resolve all tracks
        viewModelScope.launch(vmExceptionHandler) {
            repository.getCachedChannelMedia().collectLatest { cachedSongs ->
                _uiState.update { it.copy(cachedChannelSongs = cachedSongs) }
            }
        }

        // Collect recent played songs/reels/local files with full metadata snapshot fallback (no loss or duplication)
        viewModelScope.launch(vmExceptionHandler) {
            combine(
                repository.getRecentPlayed(),
                _uiState.map { Triple(it.allSongs, it.smartSearchResults, it.favoriteSongs) }.distinctUntilChanged()
            ) { recentList, (allSongs, smartResults, favSongs) ->
                val lookupPool = (allSongs + smartResults + favSongs).associateBy { it.id }
                val byYtId = (allSongs + smartResults + favSongs)
                    .filter { it.youtubeVideoId.isNotBlank() }
                    .associateBy { it.youtubeVideoId }
                val seenKeys = HashSet<String>()
                recentList.mapNotNull { recentEntity ->
                    val matched = lookupPool[recentEntity.songId]
                        ?: recentEntity.youtubeVideoId.takeIf { it.isNotBlank() }?.let { byYtId[it] }
                        ?: run {
                            val title = recentEntity.titleSnapshot.ifBlank { "" }
                            val ext = recentEntity.externalUrl
                            val ytId = recentEntity.youtubeVideoId
                            if (title.isBlank() && ext.isBlank() && ytId.isBlank()) {
                                null
                            } else {
                                Song(
                                    id = recentEntity.songId,
                                    title = title.ifBlank { "مقطع مشاهد" },
                                    arabicTitle = title.ifBlank { "مقطع مشاهد" },
                                    category = when {
                                        recentEntity.isShort -> SongCategory.REELS
                                        recentEntity.songId.startsWith("local_") -> SongCategory.LOCAL_MEDIA
                                        else -> SongCategory.LATEST
                                    },
                                    durationFormatted = recentEntity.durationFormatted.ifBlank { if (recentEntity.isShort) "شورتس" else "0:00" },
                                    viewsCount = recentEntity.viewsCount,
                                    composer = recentEntity.channelName.ifBlank { "يوتيوب" },
                                    lyricist = recentEntity.channelHandle,
                                    isVideoAvailable = recentEntity.mediaType != "AUDIO",
                                    youtubeVideoId = ytId,
                                    thumbnailUrl = recentEntity.thumbnailUrl.ifBlank {
                                        if (ytId.isNotBlank()) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else null
                                    },
                                    sourcePlatform = recentEntity.channelName.ifBlank { "يوتيوب" },
                                    externalUrl = ext.ifBlank {
                                        if (ytId.isNotBlank()) "https://www.youtube.com/watch?v=$ytId" else null
                                    },
                                    isShort = recentEntity.isShort,
                                    channelHandle = recentEntity.channelHandle,
                                    mediaType = recentEntity.mediaType.ifBlank { "VIDEO" }
                                )
                            }
                        }
                    matched?.let { song ->
                        val dedupeKey = song.youtubeVideoId.takeIf { it.isNotBlank() } ?: song.id
                        if (seenKeys.add(dedupeKey)) {
                            RecentPlayedItem(song = song, playedAt = recentEntity.playedAt)
                        } else null
                    }
                }
            }
                .flowOn(Dispatchers.Default)
                .collectLatest { mappedItems ->
                    if (_uiState.value.recentPlayed != mappedItems) {
                        _uiState.update { current -> current.copy(recentPlayed = mappedItems) }
                        derivedRecomputeTrigger.value = derivedRecomputeTrigger.value + 1L
                    }
                    if (pendingOpenNowPlayingFromNotification && !(RahmaPlaybackService.isServiceRunning && _activePlayer.value == null)) {
                        val hasActiveOrRecent = _playerState.value.currentSong != null || mappedItems.isNotEmpty()
                        if (hasActiveOrRecent) {
                            pendingOpenNowPlayingFromNotification = false
                            openCurrentlyPlayingInPlayer()
                        }
                    }
                }
        }
    }

    private fun syncSignedInUser(user: com.google.firebase.auth.FirebaseUser) {
        val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "مستخدم ✪Mr. Tubi"
        val email = user.email.orEmpty()
        val photoUrl = user.photoUrl?.toString()
        _uiState.update { current ->
            val prev = current.authUser
            current.copy(
                authUser = AuthUserUi(
                    uid = user.uid,
                    displayName = displayName,
                    email = email,
                    photoUrl = photoUrl,
                    youtubeChannelId = prev?.youtubeChannelId.orEmpty(),
                    youtubeChannelTitle = prev?.youtubeChannelTitle.orEmpty(),
                    youtubeChannelHandle = prev?.youtubeChannelHandle.orEmpty(),
                    youtubeChannelAvatarUrl = prev?.youtubeChannelAvatarUrl,
                    youtubeSubscribersCount = prev?.youtubeSubscribersCount.orEmpty(),
                    youtubeVideosCount = prev?.youtubeVideosCount.orEmpty(),
                    youtubeViewsCount = prev?.youtubeViewsCount.orEmpty(),
                    youtubeSubscriptions = prev?.youtubeSubscriptions.orEmpty(),
                    youtubePlaylistsCount = prev?.youtubePlaylistsCount ?: 0,
                    youtubeLikedCount = prev?.youtubeLikedCount ?: 0,
                    youtubeHistoryCount = prev?.youtubeHistoryCount ?: 0,
                    youtubeAuthorized = youtubeAccessToken != null || (prev?.youtubeAuthorized == true),
                    isSyncingYouTubeAccount = prev?.isSyncingYouTubeAccount == true
                )
            )
        }
        // Prevent duplicate listener churn when both AuthStateListener and onUserSignedIn fire for the same user
        if (activeSyncedUserId == user.uid &&
            cloudFavoritesJob?.isActive == true &&
            cloudSubscriptionsJob?.isActive == true &&
            cloudDownloadsJob?.isActive == true &&
            cloudWatchHistoryJob?.isActive == true
        ) {
            return
        }
        activeSyncedUserId = user.uid
        lastEnrichedCloudDownloadsSignature = ""
        refreshSubscribedChannelsState()

        cloudProfileSyncJob?.cancel()
        cloudProfileSyncJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            try {
                firebaseRepository.syncUserProfile(
                    userId = user.uid,
                    displayName = displayName,
                    email = email,
                    photoUrl = photoUrl
                )
            } catch (e: Exception) {
                Log.w("MainViewModel", "Failed to sync user profile: ${e.message}")
            }
        }

        cloudFavoritesJob?.cancel()
        cloudFavoritesJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            firebaseRepository.observeFavorites(user.uid)
                .catch { error ->
                    Log.w("MainViewModel", "Failed observing cloud favorites: ${error.message}")
                }
                .collectLatest { cloudFavorites ->
                    if (cloudFavorites.isEmpty()) return@collectLatest
                    val currentFavIds = _uiState.value.favoriteIds
                    val normalizedLocalIds = HashSet<String>(currentFavIds.size * 2)
                    currentFavIds.forEach { localId ->
                        normalizedLocalIds.add(localId)
                        normalizedLocalIds.add(localId.replace(cloudFavSafeIdRegex, "_").take(100))
                    }
                    val missing = cloudFavorites
                        .filter { fav -> fav.songId.isNotBlank() && fav.songId !in normalizedLocalIds }
                        .map { fav -> fav.songId to fav.songTitle }
                    if (missing.isNotEmpty()) {
                        runCatching { repository.upsertFavoritesFromCloudBatch(missing) }
                    }
                }
        }

        cloudSubscriptionsJob?.cancel()
        cloudSubscriptionsJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            var didPushPendingLocals = false
            firebaseRepository.observeSubscriptions(user.uid)
                .catch { error ->
                    Log.w("MainViewModel", "Failed observing cloud subscriptions: ${error.message}")
                }
                .collectLatest { cloudSubs ->
                    val mapped = cloudSubs.map { sub ->
                        YouTubeChannelSummary(
                            channelId = sub.channelId,
                            title = sub.channelTitle,
                            handle = sub.channelHandle,
                            avatarUrl = sub.avatarUrl,
                            subscriberCountText = sub.subscriberCountText
                        )
                    }
                    val dedupedCloud = ChannelSubscriptionDeduplicator.deduplicateSummaries(mapped)
                    if (cloudSubscribedChannelSummaries.value != dedupedCloud) {
                        cloudSubscribedChannelSummaries.value = dedupedCloud
                        refreshSubscribedChannelsState()
                    }

                    if (!didPushPendingLocals) {
                        didPushPendingLocals = true
                        val localPending = localSubscribedChannelSummaries.value.values.toList()
                        for (localCh in localPending) {
                            val existsInCloud = mapped.any { cloudCh ->
                                ChannelSubscriptionDeduplicator.isSameChannel(cloudCh, localCh)
                            }
                            if (!existsInCloud) {
                                runCatching {
                                    firebaseRepository.upsertSubscription(
                                        userId = user.uid,
                                        channelId = localCh.channelId,
                                        channelHandle = localCh.handle,
                                        channelTitle = localCh.title,
                                        avatarUrl = localCh.avatarUrl,
                                        subscriberCountText = localCh.subscriberCountText
                                    )
                                }
                            }
                        }
                    }
                }
        }

        cloudDownloadsJob?.cancel()
        cloudDownloadsJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            var didPushPendingLocalDownloads = false
            firebaseRepository.observeCloudDownloads(user.uid)
                .catch { error ->
                    Log.w("MainViewModel", "Failed observing cloud downloads: ${error.message}")
                }
                .collectLatest { cloudDownloads ->
                    cloudDownloadsFlow.value = cloudDownloads
                    if (cloudDownloads.isNotEmpty()) {
                        val snapshotSig = cloudDownloads.joinToString("|") {
                            "${it.downloadKey}:${it.youtubeVideoId}:${it.title}:${it.thumbnailUrl}"
                        }
                        if (snapshotSig != lastEnrichedCloudDownloadsSignature) {
                            lastEnrichedCloudDownloadsSignature = snapshotSig
                            runCatching {
                                repository.enrichLocalDownloadsFromCloud(cloudDownloads)
                            }
                        }
                    }
                    if (!didPushPendingLocalDownloads) {
                        didPushPendingLocalDownloads = true
                        val localCompleted = _uiState.value.downloads.filter {
                            !it.isCloudOnly && it.status == DownloadStatus.COMPLETED
                        }
                        syncCompletedLocalDownloadsToCloud(user.uid, localCompleted)
                    }
                }
        }

        cloudWatchHistoryJob?.cancel()
        cloudWatchHistoryJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            var didPushPendingHistory = false
            firebaseRepository.observeWatchHistory(user.uid)
                .catch { error ->
                    Log.w("MainViewModel", "Failed observing cloud watch history: ${error.message}")
                }
                .collectLatest { cloudHistory ->
                    if (cloudHistory.isNotEmpty()) {
                        runCatching { repository.upsertWatchHistoryFromCloudBatch(cloudHistory) }
                    }
                    if (!didPushPendingHistory) {
                        didPushPendingHistory = true
                        val localRecents = _uiState.value.recentPlayed.take(15)
                        val missingInCloud = localRecents.filter { rec ->
                            cloudHistory.none { c ->
                                c.songId == rec.song.id ||
                                    (rec.song.youtubeVideoId.isNotBlank() &&
                                        c.youtubeVideoId.equals(rec.song.youtubeVideoId, ignoreCase = true))
                            }
                        }
                        if (missingInCloud.isNotEmpty()) {
                            cloudWatchHistoryPushJob?.cancel()
                            cloudWatchHistoryPushJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
                                for (rec in missingInCloud) {
                                    if (activeSyncedUserId != user.uid) break
                                    val song = rec.song
                                    val ytId = song.youtubeVideoId.trim().ifBlank {
                                        MediaStreamResolver.extractYouTubeId(song.externalUrl.orEmpty())
                                    }
                                    val isHttpSource = song.externalUrl?.startsWith("http", ignoreCase = true) == true
                                    if (ytId.isBlank() && !isHttpSource) continue
                                    runCatching {
                                        firebaseRepository.upsertWatchHistory(
                                            userId = user.uid,
                                            songId = song.id,
                                            title = song.arabicTitle.ifBlank { song.title },
                                            youtubeVideoId = ytId,
                                            externalUrl = song.externalUrl.orEmpty(),
                                            thumbnailUrl = song.thumbnailUrl.orEmpty(),
                                            durationFormatted = song.durationFormatted,
                                            viewsCount = song.viewsCount,
                                            channelName = com.example.data.DownloadedVideoRecognizer.sanitizeChannelName(song.composer),
                                            channelHandle = song.channelHandle,
                                            mediaType = song.mediaType,
                                            shortClip = song.isShort
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
        }
    }

    private fun mergeLocalAndCloudDownloads(
        localDownloads: List<DownloadedMedia>,
        cloudDownloads: List<com.example.data.firebase.UserCloudDownload>
    ): List<DownloadedMedia> {
        if (cloudDownloads.isEmpty()) return localDownloads
        val result = ArrayList<DownloadedMedia>(localDownloads.size + cloudDownloads.size)
        result.addAll(localDownloads)

        for (cloud in cloudDownloads) {
            val cloudType = if (cloud.downloadType.equals("AUDIO_ONLY", ignoreCase = true)) {
                DownloadType.AUDIO_ONLY
            } else {
                DownloadType.FULL_VIDEO
            }
            val cleanCloudYt = cloud.youtubeVideoId.trim()
            val normCloudTitle = com.example.data.DownloadFolderManager.normalizeTitleForMatch(cloud.title)

            val matchedLocally = localDownloads.any { local ->
                val sameType = local.downloadType == cloudType
                if (!sameType) return@any false
                if (cleanCloudYt.isNotBlank() && local.youtubeVideoId.equals(cleanCloudYt, ignoreCase = true)) {
                    return@any true
                }
                if (cloud.songId.isNotBlank() && local.songId == cloud.songId) {
                    return@any true
                }
                val normLocalTitle = com.example.data.DownloadFolderManager.normalizeTitleForMatch(local.title)
                normCloudTitle.length >= 6 && normLocalTitle.length >= 6 &&
                    (normLocalTitle == normCloudTitle ||
                        normCloudTitle.startsWith(normLocalTitle) ||
                        normLocalTitle.startsWith(normCloudTitle))
            }

            if (!matchedLocally) {
                val cleanTitle = com.example.data.DownloadFolderManager.cleanRecognizedVideoTitle(cloud.title)
                val resolvedSourceUrl = cloud.sourceUrl.ifBlank {
                    if (cleanCloudYt.isNotBlank()) "https://www.youtube.com/watch?v=$cleanCloudYt" else ""
                }
                val resolvedThumb = cloud.thumbnailUrl.ifBlank {
                    if (cleanCloudYt.isNotBlank()) "https://i.ytimg.com/vi/$cleanCloudYt/hqdefault.jpg" else ""
                }
                result.add(
                    DownloadedMedia(
                        id = "cloud_dl_${cloud.downloadKey}",
                        songId = cloud.songId.ifBlank { "yt_$cleanCloudYt" },
                        title = cleanTitle,
                        downloadType = cloudType,
                        fileSizeFormatted = cloud.fileSizeFormatted,
                        downloadedAt = cloud.downloadedAt?.toDate()?.time ?: System.currentTimeMillis(),
                        durationFormatted = cloud.durationFormatted,
                        localFilePath = "",
                        status = DownloadStatus.COMPLETED,
                        progressPercent = 100,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        sourceUrl = resolvedSourceUrl,
                        youtubeVideoId = cleanCloudYt,
                        thumbnailUrl = resolvedThumb,
                        thumbnailLocalPath = "",
                        downloadQuality = cloud.downloadQuality.ifBlank { "HIGH" },
                        errorMessage = "",
                        isShort = cloud.shortClip,
                        channelName = com.example.data.DownloadedVideoRecognizer.sanitizeChannelName(cloud.channelName),
                        folderName = "السحابة",
                        isCloudOnly = true,
                        cloudDownloadKey = cloud.downloadKey
                    )
                )
            }
        }
        return result.sortedByDescending { it.downloadedAt }
    }

    private fun syncCompletedLocalDownloadsToCloud(
        userId: String,
        localDownloads: List<DownloadedMedia>
    ) {
        val syncable = localDownloads.filter { dl ->
            !dl.isCloudOnly &&
                dl.status == DownloadStatus.COMPLETED &&
                (dl.youtubeVideoId.isNotBlank() || dl.sourceUrl.startsWith("http", ignoreCase = true))
        }
        if (syncable.isEmpty()) return
        cloudDownloadPushJob?.cancel()
        cloudDownloadPushJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            for (dl in syncable) {
                if (activeSyncedUserId != userId) break
                val cleanTitle = com.example.data.DownloadFolderManager.cleanRecognizedVideoTitle(dl.title)
                val cleanChannel = com.example.data.DownloadedVideoRecognizer.sanitizeChannelName(dl.channelName)
                val key = firebaseRepository.buildCanonicalDownloadKey(
                    youtubeVideoId = dl.youtubeVideoId,
                    songId = dl.songId,
                    title = cleanTitle,
                    downloadType = dl.downloadType.name
                )
                val signature = "$cleanTitle|$cleanChannel|${dl.youtubeVideoId}|${dl.thumbnailUrl}|${dl.durationFormatted}|${dl.fileSizeFormatted}"
                if (syncedCloudDownloadSignatures[key] == signature) continue
                val res = runCatching {
                    firebaseRepository.upsertCloudDownload(
                        userId = userId,
                        songId = dl.songId,
                        title = cleanTitle,
                        downloadType = dl.downloadType.name,
                        youtubeVideoId = dl.youtubeVideoId,
                        sourceUrl = dl.sourceUrl,
                        thumbnailUrl = dl.thumbnailUrl,
                        channelName = cleanChannel,
                        durationFormatted = dl.durationFormatted,
                        fileSizeFormatted = dl.fileSizeFormatted,
                        downloadQuality = dl.downloadQuality,
                        shortClip = dl.isShort
                    )
                }.getOrElse { Result.failure(it) }
                if (res.isSuccess) {
                    syncedCloudDownloadSignatures[key] = signature
                }
            }
        }
    }

    private fun syncPlayedSongToCloud(song: Song, explicitUserId: String? = null) {
        val uid = explicitUserId ?: runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
        val ytId = song.youtubeVideoId.trim().ifBlank {
            MediaStreamResolver.extractYouTubeId(song.externalUrl.orEmpty())
        }
        val isHttpSource = song.externalUrl?.startsWith("http", ignoreCase = true) == true
        if (ytId.isBlank() && !isHttpSource) return
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            runCatching {
                firebaseRepository.upsertWatchHistory(
                    userId = uid,
                    songId = song.id,
                    title = song.arabicTitle.ifBlank { song.title },
                    youtubeVideoId = ytId,
                    externalUrl = song.externalUrl.orEmpty(),
                    thumbnailUrl = song.thumbnailUrl.orEmpty(),
                    durationFormatted = song.durationFormatted,
                    viewsCount = song.viewsCount,
                    channelName = com.example.data.DownloadedVideoRecognizer.sanitizeChannelName(song.composer),
                    channelHandle = song.channelHandle,
                    mediaType = song.mediaType,
                    shortClip = song.isShort
                )
            }
        }
    }

    private fun triggerDownloadedVideoRecognition(allowOnline: Boolean = isInternetAvailable()) {
        videoRecognitionJob?.cancel()
        videoRecognitionJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            try {
                val changed = runCatching {
                    repository.recognizeAndEnrichDownloadedVideos(allowOnlineLookup = allowOnline)
                }.getOrDefault(0)
                val cloudList = cloudDownloadsFlow.value
                if (cloudList.isNotEmpty()) {
                    runCatching { repository.enrichLocalDownloadsFromCloud(cloudList) }
                }
                if (changed > 0) {
                    val updatedSize = runCatching { repository.calculateDownloadsStorageFormatted() }.getOrNull()
                    if (!updatedSize.isNullOrBlank()) {
                        _uiState.update { it.copy(downloadsStorageSizeFormatted = updatedSize) }
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                android.util.Log.w("MainViewModel", "Downloaded video recognition skipped: ${t.message}")
            }
        }
    }

    fun onUserSignedIn() {
        runCatching {
            Firebase.auth.currentUser?.let { syncSignedInUser(it) }
        }
        showSnackbar("تم تسجيل الدخول بحساب Google بنجاح ✅")
    }

    fun onYouTubeAuthorized(accessToken: String, silent: Boolean = false) {
        if (accessToken.isBlank()) return
        val now = System.currentTimeMillis()
        // Deduplicate back-to-back silent + interactive OAuth callbacks for the same token
        if (accessToken == lastYouTubeSyncToken &&
            (youtubeAccountSyncJob?.isActive == true || (now - lastYouTubeSyncCompletedAtMs) < 15_000L)
        ) {
            return
        }
        youtubeAccessToken = accessToken
        syncYouTubeAccountData(accessToken, showToast = !silent)
    }

    fun syncYouTubeAccountData(accessToken: String? = youtubeAccessToken, showToast: Boolean = true) {
        val token = accessToken?.takeIf { it.isNotBlank() } ?: return
        lastYouTubeSyncToken = token
        youtubeAccountSyncJob?.cancel()
        youtubeAccountSyncJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            _uiState.update { current ->
                current.copy(
                    authUser = current.authUser?.copy(
                        isSyncingYouTubeAccount = true
                    )
                )
            }
            try {
                val bundle = YouTubeSocialAndAccountService.fetchMyYouTubeAccountBundle(token)
                val hasRealYouTubePayload = bundle.myChannel != null ||
                    bundle.subscriptions.isNotEmpty() ||
                    bundle.playlists.isNotEmpty() ||
                    bundle.likedVideos.isNotEmpty() ||
                    bundle.watchHistoryVideos.isNotEmpty()

                if (!hasRealYouTubePayload) {
                    _uiState.update { current ->
                        current.copy(
                            authUser = current.authUser?.copy(
                                isSyncingYouTubeAccount = false
                            )
                        )
                    }
                    if (showToast) {
                        showSnackbar("لم يتم العثور على قناة يوتيوب مفعّلة لهذا الحساب أو انتهت صلاحية التفويض — أعد المحاولة")
                    }
                    return@launch
                }

                // Hydrate likes stats for current home feed videos
                val feedVideoIds = _uiState.value.allSongs
                    .map { it.youtubeVideoId }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(40)
                if (feedVideoIds.isNotEmpty()) {
                    val statsMap = YouTubeSocialAndAccountService.batchFetchVideoStats(feedVideoIds, token)
                    if (statsMap.isNotEmpty()) {
                        remoteVideoSocialStats.update { prev ->
                            val next = prev.toMutableMap()
                            statsMap.forEach { (vid, snap) ->
                                val existing = next[vid] ?: YouTubeVideoSocialResult(videoId = vid)
                                next[vid] = existing.copy(
                                    likesCountText = snap.likesCountText.ifBlank { existing.likesCountText },
                                    dislikesCountText = snap.dislikesCountText.ifBlank { existing.dislikesCountText },
                                    viewsCountText = snap.viewsCountText.ifBlank { existing.viewsCountText },
                                    commentsCountText = snap.commentsCountText.ifBlank { existing.commentsCountText }
                                )
                            }
                            next
                        }
                    }
                }

                // Batch-sync YouTube Watch History, Liked Videos & Playlists into local Room in 4 single writes
                runCatching {
                    repository.syncYouTubeAccountBundleBatch(
                        watchHistorySongs = bundle.watchHistoryVideos,
                        likedSongs = bundle.likedVideos,
                        playlists = bundle.playlists,
                        playlistVideoMap = bundle.playlistVideoMap,
                        dislikedIds = _uiState.value.dislikedIds
                    )
                }

                lastYouTubeSyncCompletedAtMs = System.currentTimeMillis()
                val myCh = bundle.myChannel
                _uiState.update { current ->
                    val curAuth = current.authUser
                    current.copy(
                        authUser = curAuth?.copy(
                            youtubeChannelId = myCh?.channelId.orEmpty(),
                            youtubeChannelTitle = myCh?.title.orEmpty(),
                            youtubeChannelHandle = myCh?.handle.orEmpty(),
                            youtubeChannelAvatarUrl = myCh?.avatarUrl ?: curAuth.photoUrl,
                            youtubeSubscribersCount = myCh?.subscriberCountText.orEmpty(),
                            youtubeVideosCount = myCh?.videoCountText.orEmpty(),
                            youtubeViewsCount = myCh?.viewCountText.orEmpty(),
                            youtubeSubscriptions = bundle.subscriptions,
                            youtubePlaylistsCount = bundle.playlists.size,
                            youtubeLikedCount = bundle.likedVideos.size,
                            youtubeHistoryCount = bundle.watchHistoryVideos.size,
                            youtubeAuthorized = true,
                            isSyncingYouTubeAccount = false
                        )
                    )
                }
                refreshSubscribedChannelsState()
                if (showToast) {
                    val chName = myCh?.title?.takeIf { it.isNotBlank() } ?: "يوتيوب"
                    showSnackbar("تمت مزامنة حساب «$chName» والاشتراكات والسجل ✅")
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w("MainViewModel", "YouTube account sync failed: ${e.message}")
                _uiState.update { current ->
                    current.copy(
                        authUser = current.authUser?.copy(isSyncingYouTubeAccount = false)
                    )
                }
                if (showToast) {
                    showSnackbar("تعذر مزامنة حساب يوتيوب حالياً، تحقق من الاتصال وأعد المحاولة")
                }
            }
        }
    }

    fun openYouTubeChannelFeed(channelIdOrHandle: String, channelDisplayTitle: String) {
        openYouTubeChannelFeed(channelIdOrHandle, channelDisplayTitle, fallbackVideoId = "")
    }

    fun openYouTubeChannelFeed(
        channelIdOrHandle: String,
        channelDisplayTitle: String,
        fallbackVideoId: String
    ) {
        val cleanTarget = channelIdOrHandle.trim()
        val cleanTitle = channelDisplayTitle.trim()
        val cleanVideoId = fallbackVideoId.trim()
        if (cleanTarget.isBlank() && cleanTitle.isBlank() && cleanVideoId.isBlank()) return

        if (cleanTarget.startsWith("local_folder_")) {
            val folderName = cleanTarget.removePrefix("local_folder_").ifBlank { cleanTitle }
            openLocalFolderChannel(folderName)
            return
        }

        lastRequestedChannelTarget = Triple(cleanTarget, cleanTitle, cleanVideoId)
        channelFetchJob?.cancel()
        channelPlaylistJob?.cancel()
        channelSortJob?.cancel()

        val handleHint = when {
            cleanTarget.startsWith("@") -> cleanTarget
            cleanTarget.contains("/@") -> "@" + cleanTarget.substringAfter("/@").substringBefore("/").substringBefore("?")
            else -> ""
        }
        val channelIdHint = if (cleanTarget.startsWith("UC") && cleanTarget.length >= 20) cleanTarget else ""
        val headerLabel = cleanTitle.ifBlank { handleHint.ifBlank { cleanTarget.ifBlank { "قناة الناشر" } } }
        val normalizedTargetName = RahmaCatalog.normalizeArabic(headerLabel)

        val currentSongsPool = (_uiState.value.allSongs + _uiState.value.smartSearchResults)
            .distinctBy { it.youtubeVideoId.ifBlank { it.id } }
        val seededMatching = currentSongsPool.filter { song ->
            if (RahmaCatalog.isLocalMediaSong(song)) return@filter false
            (channelIdHint.isNotBlank() && song.channelId == channelIdHint) ||
                (handleHint.isNotBlank() && song.channelHandle.equals(handleHint, ignoreCase = true)) ||
                (normalizedTargetName.isNotBlank() &&
                    RahmaCatalog.normalizeArabic(RahmaCatalog.displayChannelName(song)) == normalizedTargetName)
        }
        val (seededReels, seededVideos) = seededMatching.partition { it.isShort }
        val seedAvatar = seededMatching.firstNotNullOfOrNull { RahmaCatalog.resolvedAvatarUrl(it) }
        val isOfficialHint = RahmaCatalog.isOfficialRahmaChannelName(headerLabel, handleHint) ||
            RahmaCatalog.isOfficialBasimChannelName(headerLabel, handleHint)
        val savedSettings = settingsManager.settings.value
        val preservedSortMode = savedSettings.channelVideoSortMode
        val preservedLayoutMode = savedSettings.channelVideoLayoutMode
        val preservedPlaylistSortMode = savedSettings.channelPlaylistSortMode
        val preservedPlaylistLayoutMode = savedSettings.channelPlaylistLayoutMode
        val wasInSearchResults = _uiState.value.isSearchResultsVisible
        reopenSearchOnChannelBack = wasInSearchResults

        selectTab(ScreenTab.CHANNEL)
        _uiState.update { current ->
            current.copy(
                isSearchResultsVisible = false,
                isTopSearchExpanded = false,
                channelState = ChannelUiState(
                    channelId = channelIdHint,
                    channelHandle = handleHint,
                    channelTitle = headerLabel,
                    avatarUrl = seedAvatar,
                    isOfficial = isOfficialHint,
                    selectedChannelTab = 0,
                    isLoadingChannel = true,
                    videos = sortChannelVideos(seededVideos, preservedSortMode),
                    reels = seededReels,
                    videoSortMode = preservedSortMode,
                    videoLayoutMode = preservedLayoutMode,
                    playlistSortMode = preservedPlaylistSortMode,
                    playlistLayoutMode = preservedPlaylistLayoutMode,
                    playlists = emptyList()
                )
            )
        }

        channelFetchJob = viewModelScope.launch {
            try {
                val activeSettings = _uiState.value.settings
                val pageData = OfficialChannelFeedService.fetchPublisherChannelPage(
                    channelIdOrHandle = cleanTarget,
                    channelDisplayTitle = cleanTitle,
                    fallbackVideoId = cleanVideoId,
                    basimMode = activeSettings.basimKarbalaiModeEnabled
                )
                val reelKeySet = pageData.reels
                    .mapNotNull { it.youtubeVideoId.takeIf { id -> id.isNotBlank() } ?: it.id.takeIf { id -> id.isNotBlank() } }
                    .toHashSet()
                val (shortClipsFromVideos, regularChannelVideos) = (pageData.videos + seededVideos)
                    .distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                    .partition { RahmaCatalog.isShortClipSong(it) || reelKeySet.contains(it.youtubeVideoId) }
                val mergedVideos = regularChannelVideos
                val videoKeySet = mergedVideos
                    .mapNotNull { it.youtubeVideoId.takeIf { id -> id.isNotBlank() } ?: it.id.takeIf { id -> id.isNotBlank() } }
                    .toHashSet()
                val promotedShortReels = shortClipsFromVideos.map { clip ->
                    clip.copy(isShort = true, category = SongCategory.REELS)
                }
                val mergedReels = (pageData.reels + seededReels + promotedShortReels)
                    .filter { !videoKeySet.contains(it.youtubeVideoId) }
                    .distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                val activeSortMode = _uiState.value.channelState.videoSortMode
                val resolvedChId = pageData.channelId.ifBlank { _uiState.value.channelState.channelId }
                val resolvedChTitle = pageData.title.ifBlank { _uiState.value.channelState.channelTitle }
                val resolvedChHandle = pageData.handle.ifBlank { _uiState.value.channelState.channelHandle }

                // Cache default newest videos & reels snapshots so switching modes is fast and lossless
                if (resolvedChId.isNotBlank()) {
                    channelNewestVideosSnapshot = resolvedChId to (mergedVideos to pageData.videosContinuationToken)
                    channelNewestReelsSnapshot = resolvedChId to (mergedReels to pageData.reelsContinuationToken)
                }

                // If channel opens directly in OLDEST or POPULAR mode, fetch true server-ordered videos (first published video at index 0)
                var finalVideos = sortChannelVideos(mergedVideos, activeSortMode)
                var finalVideosToken = pageData.videosContinuationToken
                var finalReels = sortChannelVideos(mergedReels, activeSortMode)
                var finalReelsToken = pageData.reelsContinuationToken
                if (activeSortMode != ChannelVideoSortMode.NEWEST && resolvedChId.isNotBlank()) {
                    val sortToken = when (activeSortMode) {
                        ChannelVideoSortMode.OLDEST -> pageData.oldestVideosContinuationToken
                        ChannelVideoSortMode.POPULAR -> pageData.popularVideosContinuationToken
                        ChannelVideoSortMode.NEWEST -> null
                    }
                    val (serverSorted, nextServerTok) = runCatching {
                        OfficialChannelFeedService.fetchChannelSortedVideosPage(
                            channelId = resolvedChId,
                            channelTitle = resolvedChTitle,
                            channelHandle = resolvedChHandle,
                            sortMode = activeSortMode,
                            sortContinuationToken = sortToken,
                            isShortsTab = false,
                            basimMode = activeSettings.basimKarbalaiModeEnabled
                        )
                    }.getOrDefault(emptyList<Song>() to null)
                    if (serverSorted.isNotEmpty()) {
                        val (serverShortClips, serverRegularVideos) = serverSorted
                            .distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                            .partition { RahmaCatalog.isShortClipSong(it) || reelKeySet.contains(it.youtubeVideoId) }
                        if (serverShortClips.isNotEmpty()) {
                            finalReels = (finalReels + serverShortClips.map { it.copy(isShort = true, category = SongCategory.REELS) })
                                .distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                        }
                        if (serverRegularVideos.isNotEmpty()) {
                            finalVideos = if (activeSortMode == ChannelVideoSortMode.OLDEST) {
                                RahmaCatalog.sortChannelVideos(serverRegularVideos, ChannelVideoSortMode.OLDEST, preserveOrderOnTie = true)
                            } else {
                                serverRegularVideos
                            }
                            finalVideosToken = nextServerTok ?: pageData.videosContinuationToken
                        }
                    }

                    val reelSortToken = when (activeSortMode) {
                        ChannelVideoSortMode.OLDEST -> pageData.oldestReelsContinuationToken
                        ChannelVideoSortMode.POPULAR -> pageData.popularReelsContinuationToken
                        ChannelVideoSortMode.NEWEST -> null
                    }
                    if (!reelSortToken.isNullOrBlank()) {
                        val (serverReels, nextReelTok) = runCatching {
                            OfficialChannelFeedService.fetchChannelSortedVideosPage(
                                channelId = resolvedChId,
                                channelTitle = resolvedChTitle,
                                channelHandle = resolvedChHandle,
                                sortMode = activeSortMode,
                                sortContinuationToken = reelSortToken,
                                isShortsTab = true,
                                basimMode = activeSettings.basimKarbalaiModeEnabled
                            )
                        }.getOrDefault(emptyList<Song>() to null)
                        if (serverReels.isNotEmpty()) {
                            finalReels = if (activeSortMode == ChannelVideoSortMode.OLDEST) {
                                RahmaCatalog.sortChannelVideos(serverReels, ChannelVideoSortMode.OLDEST, preserveOrderOnTie = true)
                            } else {
                                serverReels
                            }
                            finalReelsToken = nextReelTok ?: pageData.reelsContinuationToken
                        }
                    }
                }

                _uiState.update { current ->
                    current.copy(
                        channelState = current.channelState.copy(
                            channelId = resolvedChId,
                            channelHandle = resolvedChHandle,
                            channelTitle = resolvedChTitle,
                            avatarUrl = pageData.avatarUrl ?: current.channelState.avatarUrl,
                            bannerUrl = pageData.bannerUrl,
                            subscriberCountText = pageData.subscriberCountText,
                            videosCountText = pageData.videosCountText,
                            totalVideosCount = pageData.totalVideosCount,
                            totalReelsCount = pageData.totalReelsCount,
                            totalPlaylistsCount = pageData.totalPlaylistsCount,
                            description = pageData.description,
                            isOfficial = pageData.isOfficial || current.channelState.isOfficial,
                            isLoadingChannel = false,
                            videos = finalVideos,
                            videosContinuationToken = finalVideosToken,
                            reels = finalReels,
                            reelsContinuationToken = finalReelsToken,
                            playlistsContinuationToken = pageData.playlistsContinuationToken,
                            newestVideosContinuationToken = pageData.newestVideosContinuationToken,
                            popularVideosContinuationToken = pageData.popularVideosContinuationToken,
                            oldestVideosContinuationToken = pageData.oldestVideosContinuationToken,
                            newestReelsContinuationToken = pageData.newestReelsContinuationToken,
                            popularReelsContinuationToken = pageData.popularReelsContinuationToken,
                            oldestReelsContinuationToken = pageData.oldestReelsContinuationToken,
                            playlists = pageData.playlists,
                            errorMessage = if (finalVideos.isEmpty() && finalReels.isEmpty() && pageData.playlists.isEmpty()) {
                                "تعذر تحميل محتوى هذه القناة حالياً"
                            } else null
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w("MainViewModel", "Channel page load failed: ${e.message}")
                _uiState.update { current ->
                    current.copy(
                        channelState = current.channelState.copy(
                            isLoadingChannel = false,
                            errorMessage = if (current.channelState.videos.isEmpty() &&
                                current.channelState.reels.isEmpty() &&
                                current.channelState.playlists.isEmpty()
                            ) {
                                "تعذر الاتصال بالقناة، حاول مرة أخرى"
                            } else null
                        )
                    )
                }
            }
        }
    }

    fun openLocalFolderChannel(folderNameInput: String) {
        val cleanFolder = folderNameInput.trim().ifBlank { "المجلد المحلي" }
        channelFetchJob?.cancel()
        channelPlaylistJob?.cancel()
        channelSortJob?.cancel()
        lastRequestedChannelTarget = Triple("local_folder_$cleanFolder", cleanFolder, "")
        reopenSearchOnChannelBack = _uiState.value.isSearchResultsVisible

        val stateSnap = _uiState.value
        val recentPlayedMap = stateSnap.recentPlayed.associate { it.song.id to it.playedAt }
        val matchingFiles = LocalMediaScanner.filterAndSortLocalMedia(
            items = stateSnap.localFiles.filter { file ->
                LocalMediaScanner.resolveEntityMediaType(file) == "VIDEO" &&
                    file.folderName.trim().equals(cleanFolder, ignoreCase = true)
            },
            query = "",
            typeFilter = LocalMediaType.ALL,
            sortOption = stateSnap.settings.localMediaSortOption,
            sortAscending = stateSnap.settings.localMediaSortAscending,
            hideUnderOneMinute = stateSnap.settings.hideLocalVideosUnderOneMinute,
            recentPlayedMap = recentPlayedMap
        )
        val savedSettings = settingsManager.settings.value
        val preservedSortMode = savedSettings.channelVideoSortMode
        val preservedLayoutMode = savedSettings.channelVideoLayoutMode
        val preservedPlaylistSortMode = savedSettings.channelPlaylistSortMode
        val preservedPlaylistLayoutMode = savedSettings.channelPlaylistLayoutMode
        val sortedLocalFiles = when (preservedSortMode) {
            ChannelVideoSortMode.OLDEST -> matchingFiles.sortedBy { file ->
                (file.dateModified.takeIf { d -> d > 0L } ?: file.addedAt.takeIf { d -> d > 0L }) ?: Long.MAX_VALUE
            }
            ChannelVideoSortMode.NEWEST -> matchingFiles.sortedByDescending { file ->
                file.dateModified.takeIf { d -> d > 0L } ?: file.addedAt
            }
            ChannelVideoSortMode.POPULAR -> matchingFiles
        }
        val mappedSongs = sortedLocalFiles.map { file -> localFileToSong(file) }
        val (portraitShorts, regularVideos) = mappedSongs.partition { RahmaCatalog.isShortClipSong(it) }

        selectTab(ScreenTab.CHANNEL)
        _uiState.update { current ->
            current.copy(
                isSearchResultsVisible = false,
                isTopSearchExpanded = false,
                channelState = ChannelUiState(
                    channelId = "local_folder_$cleanFolder",
                    channelHandle = cleanFolder,
                    channelTitle = cleanFolder,
                    avatarUrl = sortedLocalFiles.firstOrNull()?.uriString,
                    bannerUrl = null,
                    subscriberCountText = "${sortedLocalFiles.size} مقطع فيديو في المجلد",
                    videosCountText = "${sortedLocalFiles.size} فيديو",
                    totalVideosCount = regularVideos.size,
                    totalReelsCount = portraitShorts.size,
                    description = "مجلد محلي • $cleanFolder",
                    isOfficial = false,
                    isLocalFolderChannel = true,
                    selectedChannelTab = 0,
                    isLoadingChannel = false,
                    videos = regularVideos,
                    reels = portraitShorts,
                    playlists = emptyList(),
                    videoSortMode = preservedSortMode,
                    videoLayoutMode = preservedLayoutMode,
                    playlistSortMode = preservedPlaylistSortMode,
                    playlistLayoutMode = preservedPlaylistLayoutMode,
                    errorMessage = if (mappedSongs.isEmpty()) "لا توجد فيديوهات في هذا المجلد حالياً" else null
                )
            )
        }
    }

    fun retryLoadChannel() {
        val last = lastRequestedChannelTarget ?: return
        openYouTubeChannelFeed(last.first, last.second, last.third)
    }

    fun selectChannelTab(index: Int) {
        _uiState.update { current ->
            val maxTab = if (current.channelState.isLocalFolderChannel) 1 else 2
            current.copy(
                channelState = current.channelState.copy(
                    selectedChannelTab = index.coerceIn(0, maxTab)
                )
            )
        }
    }

    fun setChannelVideoSortMode(mode: ChannelVideoSortMode) {
        settingsManager.updateChannelVideoSortMode(mode)
        val curCh = _uiState.value.channelState
        channelSortJob?.cancel()

        if (curCh.isLocalFolderChannel) {
            val folderName = curCh.channelTitle
            val localFileMap = _uiState.value.localFiles
                .filter { it.folderName.trim().equals(folderName, ignoreCase = true) }
                .associateBy { "local_${it.id}" }
            fun sortLocalSongs(items: List<Song>): List<Song> {
                if (localFileMap.isEmpty()) return sortChannelVideos(items, mode)
                return when (mode) {
                    ChannelVideoSortMode.OLDEST -> items.sortedBy { s ->
                        val f = localFileMap[s.id]
                        val ts = f?.dateModified?.takeIf { it > 0L } ?: f?.addedAt?.takeIf { it > 0L }
                        ts ?: RahmaCatalog.parsePublishEpochSeconds(s.publishDate, s.releaseYear) ?: Long.MAX_VALUE
                    }
                    ChannelVideoSortMode.NEWEST -> items.sortedByDescending { s ->
                        val f = localFileMap[s.id]
                        val ts = f?.dateModified?.takeIf { it > 0L } ?: f?.addedAt?.takeIf { it > 0L }
                        ts ?: RahmaCatalog.parsePublishEpochSeconds(s.publishDate, s.releaseYear) ?: Long.MIN_VALUE
                    }
                    ChannelVideoSortMode.POPULAR -> sortChannelVideos(items, mode)
                }
            }
            _uiState.update { current ->
                current.copy(
                    channelState = current.channelState.copy(
                        videoSortMode = mode,
                        videos = sortLocalSongs(current.channelState.videos),
                        reels = sortLocalSongs(current.channelState.reels)
                    )
                )
            }
            return
        }

        // Snapshot newest list before switching away from NEWEST so switching back is instant
        if (curCh.videoSortMode == ChannelVideoSortMode.NEWEST && curCh.channelId.isNotBlank() && curCh.videos.isNotEmpty()) {
            channelNewestVideosSnapshot = curCh.channelId to (curCh.videos to curCh.videosContinuationToken)
            channelNewestReelsSnapshot = curCh.channelId to (curCh.reels to curCh.reelsContinuationToken)
        }

        // If switching back to NEWEST and we have a snapshot for this channel, restore it immediately
        val cachedNewestVideos = channelNewestVideosSnapshot?.takeIf { it.first == curCh.channelId }?.second
        val cachedNewestReels = channelNewestReelsSnapshot?.takeIf { it.first == curCh.channelId }?.second
        if (mode == ChannelVideoSortMode.NEWEST && cachedNewestVideos != null && cachedNewestVideos.first.isNotEmpty()) {
            _uiState.update { current ->
                current.copy(
                    channelState = current.channelState.copy(
                        videoSortMode = mode,
                        videos = sortChannelVideos(cachedNewestVideos.first, ChannelVideoSortMode.NEWEST),
                        videosContinuationToken = cachedNewestVideos.second,
                        reels = cachedNewestReels?.first?.let { sortChannelVideos(it, ChannelVideoSortMode.NEWEST) }
                            ?: sortChannelVideos(current.channelState.reels, ChannelVideoSortMode.NEWEST),
                        reelsContinuationToken = cachedNewestReels?.second ?: current.channelState.reelsContinuationToken
                    )
                )
            }
            return
        }

        val immediateSortedVideos = sortChannelVideos(curCh.videos, mode)
        val immediateSortedReels = sortChannelVideos(curCh.reels, mode)
        _uiState.update { current ->
            current.copy(
                channelState = current.channelState.copy(
                    videoSortMode = mode,
                    videos = immediateSortedVideos,
                    reels = immediateSortedReels
                )
            )
        }

        if (curCh.channelId.isNotBlank()) {
            val remoteSortToken = when (mode) {
                ChannelVideoSortMode.POPULAR -> curCh.popularVideosContinuationToken
                ChannelVideoSortMode.OLDEST -> curCh.oldestVideosContinuationToken
                ChannelVideoSortMode.NEWEST -> curCh.newestVideosContinuationToken
            }
            val remoteReelSortToken = when (mode) {
                ChannelVideoSortMode.POPULAR -> curCh.popularReelsContinuationToken
                ChannelVideoSortMode.OLDEST -> curCh.oldestReelsContinuationToken
                ChannelVideoSortMode.NEWEST -> curCh.newestReelsContinuationToken
            }
            channelSortJob = viewModelScope.launch {
                try {
                    val (sortedFromServer, nextServerTok) = OfficialChannelFeedService.fetchChannelSortedVideosPage(
                        channelId = curCh.channelId,
                        channelTitle = curCh.channelTitle,
                        channelHandle = curCh.channelHandle,
                        sortMode = mode,
                        sortContinuationToken = remoteSortToken,
                        isShortsTab = false,
                        basimMode = _uiState.value.settings.basimKarbalaiModeEnabled
                    )
                    if (sortedFromServer.isNotEmpty()) {
                        _uiState.update { latest ->
                            if (latest.channelState.channelId != curCh.channelId ||
                                latest.channelState.videoSortMode != mode
                            ) {
                                latest
                            } else {
                                val reelKeys = latest.channelState.reels
                                    .mapNotNull { it.youtubeVideoId.takeIf { id -> id.isNotBlank() } }
                                    .toHashSet()
                                val cleaned = sortedFromServer
                                    .filter { !it.isShort && !reelKeys.contains(it.youtubeVideoId) }
                                    .distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                                val orderedVideos = if (mode == ChannelVideoSortMode.OLDEST) {
                                    // Server returned the channel's exact oldest-first list starting with the very first video published!
                                    RahmaCatalog.sortChannelVideos(cleaned, ChannelVideoSortMode.OLDEST, preserveOrderOnTie = true)
                                } else if (mode == ChannelVideoSortMode.POPULAR) {
                                    cleaned
                                } else {
                                    RahmaCatalog.sortChannelVideos(cleaned, ChannelVideoSortMode.NEWEST, preserveOrderOnTie = true)
                                }
                                latest.copy(
                                    channelState = latest.channelState.copy(
                                        videos = orderedVideos.ifEmpty { latest.channelState.videos },
                                        videosContinuationToken = nextServerTok ?: latest.channelState.videosContinuationToken
                                    )
                                )
                            }
                        }
                    }

                    // Also fetch server-sorted Reels when available
                    if (!remoteReelSortToken.isNullOrBlank()) {
                        val (sortedReelsFromServer, nextReelTok) = OfficialChannelFeedService.fetchChannelSortedVideosPage(
                            channelId = curCh.channelId,
                            channelTitle = curCh.channelTitle,
                            channelHandle = curCh.channelHandle,
                            sortMode = mode,
                            sortContinuationToken = remoteReelSortToken,
                            isShortsTab = true,
                            basimMode = _uiState.value.settings.basimKarbalaiModeEnabled
                        )
                        if (sortedReelsFromServer.isNotEmpty()) {
                            _uiState.update { latest ->
                                if (latest.channelState.channelId != curCh.channelId ||
                                    latest.channelState.videoSortMode != mode
                                ) {
                                    latest
                                } else {
                                    val orderedReels = if (mode == ChannelVideoSortMode.OLDEST) {
                                        RahmaCatalog.sortChannelVideos(sortedReelsFromServer, ChannelVideoSortMode.OLDEST, preserveOrderOnTie = true)
                                    } else {
                                        sortedReelsFromServer
                                    }
                                    latest.copy(
                                        channelState = latest.channelState.copy(
                                            reels = orderedReels,
                                            reelsContinuationToken = nextReelTok ?: latest.channelState.reelsContinuationToken
                                        )
                                    )
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w("MainViewModel", "Remote channel sort fetch skipped: ${e.message}")
                }
            }
        }
    }

    fun setChannelVideoLayoutMode(mode: ChannelVideoLayoutMode) {
        settingsManager.updateChannelVideoLayoutMode(mode)
        _uiState.update { current ->
            current.copy(
                channelState = current.channelState.copy(videoLayoutMode = mode)
            )
        }
    }

    fun loadMoreChannelVideos() {
        val chState = _uiState.value.channelState
        if (chState.isLocalFolderChannel) return
        var token = chState.videosContinuationToken?.takeIf { it.isNotBlank() } ?: "ENDLESS_CH_VID:0"
        if (chState.isLoadingMoreVideos) return
        _uiState.update { it.copy(channelState = it.channelState.copy(isLoadingMoreVideos = true)) }
        viewModelScope.launch {
            try {
                val existingSnapshot = _uiState.value.channelState.videos
                val existingKeys = existingSnapshot
                    .flatMap { listOfNotNull(it.youtubeVideoId.takeIf(String::isNotBlank), it.id.takeIf(String::isNotBlank)) }
                    .toHashSet()
                val reelKeys = _uiState.value.channelState.reels
                    .flatMap { listOfNotNull(it.youtubeVideoId.takeIf(String::isNotBlank), it.id.takeIf(String::isNotBlank)) }
                    .toHashSet()
                var collectedNew = emptyList<Song>()
                var collectedNewReels = emptyList<Song>()
                var latestToken = token
                for (attempt in 0..1) {
                    val (moreSongs, nextToken) = OfficialChannelFeedService.fetchChannelVideosContinuation(
                        continuationToken = latestToken,
                        channelId = chState.channelId,
                        channelTitle = chState.channelTitle,
                        channelHandle = chState.channelHandle,
                        isShortsTab = false,
                        basimMode = _uiState.value.settings.basimKarbalaiModeEnabled
                    )
                    latestToken = nextToken ?: "ENDLESS_CH_VID:${attempt + 1}"
                    val (newShortClips, regularFreshCandidates) = moreSongs
                        .distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                        .partition { RahmaCatalog.isShortClipSong(it) }
                    if (newShortClips.isNotEmpty()) {
                        collectedNewReels = (collectedNewReels + newShortClips.map {
                            it.copy(isShort = true, category = SongCategory.REELS)
                        }).distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                    }
                    val fresh = regularFreshCandidates.filter { s ->
                        val vidKey = s.youtubeVideoId.ifBlank { s.id }
                        vidKey.isNotBlank() &&
                            !existingKeys.contains(s.id) &&
                            (s.youtubeVideoId.isBlank() || !existingKeys.contains(s.youtubeVideoId)) &&
                            !reelKeys.contains(vidKey)
                    }
                    if (fresh.isNotEmpty()) {
                        collectedNew = fresh
                        break
                    }
                    if (!latestToken.startsWith("ENDLESS_CH_VID:")) {
                        latestToken = "ENDLESS_CH_VID:$attempt"
                    }
                }
                _uiState.update { current ->
                    val existing = current.channelState.videos
                    val curKeys = existing
                        .flatMap { listOfNotNull(it.youtubeVideoId.takeIf(String::isNotBlank), it.id.takeIf(String::isNotBlank)) }
                        .toHashSet()
                    val filteredNew = collectedNew.filter { s ->
                        !curKeys.contains(s.id) &&
                            (s.youtubeVideoId.isBlank() || !curKeys.contains(s.youtubeVideoId))
                    }
                    val activeMode = current.channelState.videoSortMode
                    val orderedNew = if (activeMode == ChannelVideoSortMode.OLDEST && !token.startsWith("ENDLESS_CH_VID:")) {
                        RahmaCatalog.sortChannelVideos(filteredNew, ChannelVideoSortMode.OLDEST, preserveOrderOnTie = true)
                    } else {
                        sortChannelVideos(filteredNew, activeMode)
                    }
                    val combinedVideos = existing + orderedNew
                    val combinedReels = if (collectedNewReels.isNotEmpty()) {
                        (current.channelState.reels + collectedNewReels).distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                    } else {
                        current.channelState.reels
                    }
                    current.copy(
                        channelState = current.channelState.copy(
                            videos = combinedVideos,
                            reels = combinedReels,
                            totalVideosCount = current.channelState.totalVideosCount?.let { maxOf(it, combinedVideos.size) },
                            totalReelsCount = current.channelState.totalReelsCount?.let { maxOf(it, combinedReels.size) },
                            videosContinuationToken = latestToken,
                            isLoadingMoreVideos = false
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w("MainViewModel", "Load more channel videos failed: ${e.message}")
                _uiState.update { it.copy(channelState = it.channelState.copy(isLoadingMoreVideos = false)) }
            }
        }
    }

    fun loadMoreChannelReels() {
        val chState = _uiState.value.channelState
        if (chState.isLocalFolderChannel) return
        val token = chState.reelsContinuationToken?.takeIf { it.isNotBlank() } ?: "ENDLESS_CH_REEL:0"
        if (chState.isLoadingMoreReels) return
        _uiState.update { it.copy(channelState = it.channelState.copy(isLoadingMoreReels = true)) }
        viewModelScope.launch {
            try {
                val (moreReels, nextToken) = OfficialChannelFeedService.fetchChannelVideosContinuation(
                    continuationToken = token,
                    channelId = chState.channelId,
                    channelTitle = chState.channelTitle,
                    channelHandle = chState.channelHandle,
                    isShortsTab = true,
                    basimMode = _uiState.value.settings.basimKarbalaiModeEnabled
                )
                _uiState.update { current ->
                    val existing = current.channelState.reels
                    val curKeys = existing
                        .flatMap { listOfNotNull(it.youtubeVideoId.takeIf(String::isNotBlank), it.id.takeIf(String::isNotBlank)) }
                        .toHashSet()
                    val newReels = moreReels
                        .map { it.copy(isShort = true) }
                        .filter { s ->
                            !curKeys.contains(s.id) &&
                                (s.youtubeVideoId.isBlank() || !curKeys.contains(s.youtubeVideoId))
                        }
                        .distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                    current.copy(
                        channelState = current.channelState.copy(
                            reels = existing + newReels,
                            reelsContinuationToken = nextToken ?: "ENDLESS_CH_REEL:0",
                            isLoadingMoreReels = false
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w("MainViewModel", "Load more channel reels failed: ${e.message}")
                _uiState.update { it.copy(channelState = it.channelState.copy(isLoadingMoreReels = false)) }
            }
        }
    }

    fun loadMoreChannelPlaylists() {
        val chState = _uiState.value.channelState
        if (chState.isLoadingMorePlaylists) return
        val token = chState.playlistsContinuationToken?.takeIf { it.isNotBlank() } ?: "ENDLESS_CH_PL:0"
        _uiState.update { it.copy(channelState = it.channelState.copy(isLoadingMorePlaylists = true)) }
        channelPlaylistsLoadMoreJob?.cancel()
        channelPlaylistsLoadMoreJob = viewModelScope.launch {
            try {
                val (morePlaylists, nextToken) = OfficialChannelFeedService.fetchChannelPlaylistsContinuation(
                    continuationToken = token,
                    channelId = chState.channelId,
                    channelTitle = chState.channelTitle,
                    channelHandle = chState.channelHandle
                )
                _uiState.update { current ->
                    val existing = current.channelState.playlists
                    val curIds = existing.map { it.id }.toHashSet()
                    val newPls = morePlaylists.filter { !curIds.contains(it.id) }.distinctBy { it.id }
                    current.copy(
                        channelState = current.channelState.copy(
                            playlists = existing + newPls,
                            playlistsContinuationToken = nextToken ?: "ENDLESS_CH_PL:0",
                            isLoadingMorePlaylists = false
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w("MainViewModel", "Load more channel playlists failed: ${e.message}")
                _uiState.update { it.copy(channelState = it.channelState.copy(isLoadingMorePlaylists = false)) }
            }
        }
    }

    fun openExternalPlaylistDetail(playlist: ChannelPlaylist) {
        val wasInSearchResults = _uiState.value.isSearchResultsVisible
        reopenSearchOnChannelBack = wasInSearchResults
        val savedSettings = settingsManager.settings.value
        val preservedSortMode = savedSettings.channelPlaylistSortMode
        val preservedLayoutMode = savedSettings.channelPlaylistLayoutMode
        selectTab(ScreenTab.CHANNEL)
        _uiState.update { current ->
            current.copy(
                isSearchResultsVisible = false,
                isTopSearchExpanded = false,
                channelState = ChannelUiState(
                    channelId = playlist.channelId,
                    channelHandle = playlist.channelHandle,
                    channelTitle = playlist.channelTitle.ifBlank { playlist.title },
                    selectedChannelTab = 2,
                    isLoadingChannel = false,
                    playlistSortMode = preservedSortMode,
                    playlistLayoutMode = preservedLayoutMode,
                    playlists = listOf(playlist)
                )
            )
        }
        openChannelPlaylist(playlist, forceRefresh = true)
    }

    fun openChannelPlaylist(playlist: ChannelPlaylist, forceRefresh: Boolean = false) {
        val currentSortMode = _uiState.value.channelState.playlistSortMode
        val cached = if (!forceRefresh) _uiState.value.channelState.playlistVideosCache[playlist.id]?.takeIf { it.isNotEmpty() } else null
        _uiState.update { current ->
            val existingRealToken = current.channelState.playlistContinuationToken
                ?.takeIf { it.isNotBlank() && !it.startsWith("ENDLESS_PL:") }
            current.copy(
                channelState = current.channelState.copy(
                    selectedPlaylist = playlist,
                    selectedPlaylistVideos = cached?.let { sortChannelVideos(it, currentSortMode) }.orEmpty(),
                    isLoadingPlaylistVideos = cached == null,
                    isLoadingMorePlaylistVideos = false,
                    playlistContinuationToken = if (cached != null && current.channelState.selectedPlaylist?.id == playlist.id) {
                        existingRealToken
                    } else null
                )
            )
        }
        if (cached != null) return

        channelPlaylistJob?.cancel()
        channelPlaylistJob = viewModelScope.launch {
            try {
                val chState = _uiState.value.channelState
                val (fetched, nextToken) = OfficialChannelFeedService.fetchPlaylistSongsPage(
                    playlistId = playlist.id,
                    fallbackChannelName = playlist.channelTitle.ifBlank { chState.channelTitle },
                    fallbackChannelHandle = playlist.channelHandle.ifBlank { chState.channelHandle },
                    fallbackChannelId = playlist.channelId.ifBlank { chState.channelId },
                    firstVideoId = playlist.firstVideoId,
                    basimMode = _uiState.value.settings.basimKarbalaiModeEnabled
                )
                val realNextToken = nextToken?.takeIf { it.isNotBlank() && !it.startsWith("ENDLESS_PL:") }
                _uiState.update { current ->
                    val updatedCache = if (fetched.isNotEmpty()) {
                        current.channelState.playlistVideosCache + (playlist.id to fetched)
                    } else {
                        current.channelState.playlistVideosCache
                    }
                    val isStillSelected = current.channelState.selectedPlaylist?.id == playlist.id
                    current.copy(
                        channelState = current.channelState.copy(
                            playlistVideosCache = updatedCache,
                            selectedPlaylistVideos = if (isStillSelected) {
                                sortChannelVideos(fetched, current.channelState.playlistSortMode)
                            } else current.channelState.selectedPlaylistVideos,
                            isLoadingPlaylistVideos = if (isStillSelected) false else current.channelState.isLoadingPlaylistVideos,
                            playlistContinuationToken = if (isStillSelected) realNextToken else current.channelState.playlistContinuationToken
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w("MainViewModel", "Open channel playlist failed: ${e.message}")
                _uiState.update { current ->
                    current.copy(
                        channelState = current.channelState.copy(isLoadingPlaylistVideos = false)
                    )
                }
            }
        }
    }

    fun loadMoreChannelPlaylistVideos() {
        val chState = _uiState.value.channelState
        val selectedPl = chState.selectedPlaylist ?: return
        if (chState.isLoadingMorePlaylistVideos) return
        val token = chState.playlistContinuationToken
            ?.takeIf { it.isNotBlank() && !it.startsWith("ENDLESS_PL:") }
            ?: return
        _uiState.update { it.copy(channelState = it.channelState.copy(isLoadingMorePlaylistVideos = true)) }
        channelPlaylistLoadMoreJob?.cancel()
        channelPlaylistLoadMoreJob = viewModelScope.launch {
            try {
                val (moreSongs, nextToken) = OfficialChannelFeedService.fetchPlaylistContinuation(
                    continuationToken = token,
                    playlistId = selectedPl.id,
                    playlistTitle = selectedPl.title,
                    fallbackChannelName = selectedPl.channelTitle.ifBlank { chState.channelTitle },
                    fallbackChannelHandle = selectedPl.channelHandle.ifBlank { chState.channelHandle },
                    fallbackChannelId = selectedPl.channelId.ifBlank { chState.channelId },
                    basimMode = _uiState.value.settings.basimKarbalaiModeEnabled
                )
                val realNextToken = nextToken?.takeIf { it.isNotBlank() && !it.startsWith("ENDLESS_PL:") }
                _uiState.update { current ->
                    val isSamePlaylist = current.channelState.selectedPlaylist?.id == selectedPl.id
                    val existing = current.channelState.selectedPlaylistVideos
                    val curKeys = existing
                        .flatMap { listOfNotNull(it.youtubeVideoId.takeIf(String::isNotBlank), it.id.takeIf(String::isNotBlank)) }
                        .toHashSet()
                    val trulyNew = moreSongs.filter { s ->
                        !curKeys.contains(s.id) &&
                            (s.youtubeVideoId.isBlank() || !curKeys.contains(s.youtubeVideoId))
                    }.distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                    val orderedNew = sortChannelVideos(trulyNew, current.channelState.playlistSortMode)
                    val appended = existing + orderedNew
                    current.copy(
                        channelState = current.channelState.copy(
                            playlistVideosCache = current.channelState.playlistVideosCache + (selectedPl.id to appended),
                            selectedPlaylistVideos = if (isSamePlaylist) appended else current.channelState.selectedPlaylistVideos,
                            playlistContinuationToken = if (isSamePlaylist) realNextToken else current.channelState.playlistContinuationToken,
                            isLoadingMorePlaylistVideos = false
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w("MainViewModel", "Load more channel playlist videos failed: ${e.message}")
                _uiState.update { it.copy(channelState = it.channelState.copy(isLoadingMorePlaylistVideos = false)) }
            }
        }
    }

    fun setChannelPlaylistSortMode(mode: ChannelVideoSortMode) {
        settingsManager.updateChannelPlaylistSortMode(mode)
        _uiState.update { current ->
            val sorted = sortChannelVideos(current.channelState.selectedPlaylistVideos, mode)
            current.copy(
                channelState = current.channelState.copy(
                    playlistSortMode = mode,
                    selectedPlaylistVideos = sorted
                )
            )
        }
    }

    fun setChannelPlaylistLayoutMode(mode: ChannelVideoLayoutMode) {
        settingsManager.updateChannelPlaylistLayoutMode(mode)
        _uiState.update { current ->
            current.copy(
                channelState = current.channelState.copy(playlistLayoutMode = mode)
            )
        }
    }

    fun retryOpenChannelPlaylist() {
        val selected = _uiState.value.channelState.selectedPlaylist ?: return
        openChannelPlaylist(selected, forceRefresh = true)
    }

    fun closeChannelPlaylistDetail() {
        channelPlaylistJob?.cancel()
        channelPlaylistLoadMoreJob?.cancel()
        _uiState.update { current ->
            current.copy(
                channelState = current.channelState.copy(
                    selectedPlaylist = null,
                    selectedPlaylistVideos = emptyList(),
                    isLoadingPlaylistVideos = false,
                    isLoadingMorePlaylistVideos = false,
                    playlistContinuationToken = null
                )
            )
        }
    }

    fun playChannelPlaylist(playlist: ChannelPlaylist) {
        val chState = _uiState.value.channelState
        val cached = chState.playlistVideosCache[playlist.id]?.takeIf { it.isNotEmpty() }
            ?: chState.selectedPlaylistVideos.takeIf { chState.selectedPlaylist?.id == playlist.id && it.isNotEmpty() }
        if (!cached.isNullOrEmpty()) {
            viewModelScope.launch {
                repository.upsertChannelMedia(cached.map { OfficialChannelFeedService.songToCachedChannelEntity(it) })
            }
            playSong(cached.first(), expandPlayer = true, explicitQueue = cached)
            return
        }
        viewModelScope.launch {
            val fetched = OfficialChannelFeedService.fetchPlaylistSongs(
                playlistId = playlist.id,
                fallbackChannelName = playlist.channelTitle.ifBlank { chState.channelTitle },
                fallbackChannelHandle = playlist.channelHandle.ifBlank { chState.channelHandle },
                fallbackChannelId = playlist.channelId.ifBlank { chState.channelId },
                firstVideoId = playlist.firstVideoId,
                basimMode = _uiState.value.settings.basimKarbalaiModeEnabled
            )
            if (fetched.isNotEmpty()) {
                repository.upsertChannelMedia(fetched.map { OfficialChannelFeedService.songToCachedChannelEntity(it) })
                _uiState.update { current ->
                    current.copy(
                        channelState = current.channelState.copy(
                            playlistVideosCache = current.channelState.playlistVideosCache + (playlist.id to fetched),
                            selectedPlaylistVideos = if (current.channelState.selectedPlaylist?.id == playlist.id) fetched else current.channelState.selectedPlaylistVideos
                        )
                    )
                }
                playSong(fetched.first(), expandPlayer = true, explicitQueue = fetched)
            } else {
                showSnackbar("تعذر تشغيل قائمة التشغيل حالياً")
            }
        }
    }

    fun saveChannelPlaylistToMyPlaylists(playlist: ChannelPlaylist) {
        val localPlaylistId = "yt_pl_${playlist.id}"
        val alreadySaved = _uiState.value.playlists.any { it.id == localPlaylistId }
        if (alreadySaved) {
            viewModelScope.launch {
                repository.deletePlaylist(localPlaylistId)
                showSnackbar("تمت إزالة «${playlist.title}» من قوائم التشغيل")
            }
            return
        }

        if (_uiState.value.channelState.savingPlaylistIds.contains(playlist.id)) return
        _uiState.update { current ->
            current.copy(
                channelState = current.channelState.copy(
                    savingPlaylistIds = current.channelState.savingPlaylistIds + playlist.id
                )
            )
        }

        viewModelScope.launch {
            try {
                val chState = _uiState.value.channelState
                val cached = chState.playlistVideosCache[playlist.id]?.takeIf { it.isNotEmpty() }
                    ?: chState.selectedPlaylistVideos.takeIf { chState.selectedPlaylist?.id == playlist.id && it.isNotEmpty() }
                val songs = cached ?: OfficialChannelFeedService.fetchPlaylistSongs(
                    playlistId = playlist.id,
                    fallbackChannelName = playlist.channelTitle.ifBlank { chState.channelTitle },
                    fallbackChannelHandle = playlist.channelHandle.ifBlank { chState.channelHandle },
                    fallbackChannelId = playlist.channelId.ifBlank { chState.channelId },
                    firstVideoId = playlist.firstVideoId,
                    basimMode = _uiState.value.settings.basimKarbalaiModeEnabled
                ).ifEmpty {
                    chState.videos.filter { it.youtubeVideoId.isNotBlank() && it.youtubeVideoId == playlist.firstVideoId }
                }

                if (songs.isNotEmpty()) {
                    val entities = songs.map { OfficialChannelFeedService.songToCachedChannelEntity(it) }
                    repository.upsertChannelMedia(entities)
                }

                val publisherLabel = playlist.channelTitle.ifBlank { chState.channelTitle }.ifBlank { "يوتيوب" }
                repository.upsertPlaylistWithId(
                    id = localPlaylistId,
                    name = playlist.title,
                    description = "من قناة: $publisherLabel"
                )
                songs.forEach { song ->
                    repository.addSongToPlaylist(localPlaylistId, song.id)
                }

                _uiState.update { current ->
                    current.copy(
                        channelState = current.channelState.copy(
                            playlistVideosCache = if (songs.isNotEmpty()) {
                                current.channelState.playlistVideosCache + (playlist.id to songs)
                            } else current.channelState.playlistVideosCache,
                            savingPlaylistIds = current.channelState.savingPlaylistIds - playlist.id
                        )
                    )
                }
                val countNote = if (songs.isNotEmpty()) " (${songs.size} مقطع)" else ""
                showSnackbar("تم حفظ «${playlist.title}»$countNote في قوائم التشغيل الخاصة بك ✅")
            } catch (e: Exception) {
                Log.w("MainViewModel", "Save channel playlist failed: ${e.message}")
                _uiState.update { current ->
                    current.copy(
                        channelState = current.channelState.copy(
                            savingPlaylistIds = current.channelState.savingPlaylistIds - playlist.id
                        )
                    )
                }
                showSnackbar("تعذر حفظ قائمة التشغيل حالياً")
            }
        }
    }

    fun signOutUserAccount() {
        activeSyncedUserId = null
        cloudProfileSyncJob?.cancel()
        cloudFavoritesJob?.cancel()
        cloudSubscriptionsJob?.cancel()
        cloudDownloadsJob?.cancel()
        cloudDownloadPushJob?.cancel()
        cloudWatchHistoryJob?.cancel()
        cloudWatchHistoryPushJob?.cancel()
        youtubeAccountSyncJob?.cancel()
        subscribedNotifSyncJob?.cancel()
        youtubeAccessToken = null
        lastEnrichedCloudDownloadsSignature = ""
        lastYouTubeSyncToken = ""
        lastYouTubeSyncCompletedAtMs = 0L
        cloudDownloadsFlow.value = emptyList()
        syncedCloudDownloadSignatures.clear()
        cloudSubscribedChannelSummaries.value = emptyList()
        localChannelSubscriptions.value = emptySet()
        localSubscribedChannelSummaries.value = emptyMap()
        runCatching { Firebase.auth.signOut() }
        _uiState.update { it.copy(authUser = null, subscribedChannels = emptyList()) }
        showSnackbar("تم تسجيل الخروج من الحساب")
    }

    private fun connectMediaController() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(context, ComponentName(context, RahmaPlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val controller = future.get()
                // Release any temporary fallbackExoPlayer so two players can NEVER play audio simultaneously
                val staleFallback = fallbackExoPlayer
                if (staleFallback != null && staleFallback !== controller) {
                    val fallbackWasActive = staleFallback.isPlaying || staleFallback.playWhenReady
                    val fallbackItem = staleFallback.currentMediaItem
                    val fallbackPos = staleFallback.currentPosition.coerceAtLeast(0L)
                    runCatching {
                        staleFallback.playWhenReady = false
                        staleFallback.pause()
                        staleFallback.stop()
                        staleFallback.clearMediaItems()
                        staleFallback.release()
                    }
                    fallbackExoPlayer = null
                    if (fallbackWasActive && fallbackItem != null && _playerState.value.currentSong != null && controller.currentMediaItem == null) {
                        controller.setMediaItem(fallbackItem, fallbackPos)
                        controller.prepare()
                        controller.playWhenReady = true
                        controller.play()
                    }
                }
                reconcileControllerWithUiState(controller)
                _activePlayer.value = controller
                attachPlayerListener(controller)
                val alreadyHasLiveMedia = controller.currentMediaItem != null || controller.isPlaying || controller.playWhenReady
                if (!alreadyHasLiveMedia) {
                    applyExoPlayerSettings(_uiState.value.settings)
                    sendVoiceAndSpeedCommand(_playerState.value.playbackSpeed, _playerState.value.voiceEffect)
                }
            }.onFailure { err ->
                Log.w("MainViewModel", "Failed connecting MediaController to RahmaPlaybackService: ${err.message}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun resolveSongForActiveController(controller: Player): Song? {
        val mediaItem = controller.currentMediaItem
        val mediaId = mediaItem?.mediaId.orEmpty()
        val snapshotSong = settingsManager.loadLastPlayedSession()?.song
        val candidatePool = buildList {
            _playerState.value.currentSong?.let { add(it) }
            _uiState.value.lastPlayedSong?.let { add(it) }
            snapshotSong?.let { add(it) }
            addAll(_uiState.value.recentPlayed.map { it.song })
            addAll(_uiState.value.allSongs)
            addAll(_uiState.value.smartSearchResults)
            addAll(_uiState.value.favoriteSongs)
        }
        val matched = mediaId.takeIf { it.isNotBlank() }?.let { id ->
            candidatePool.firstOrNull { it.id == id || it.youtubeVideoId == id }
        } ?: snapshotSong ?: _uiState.value.recentPlayed.firstOrNull()?.song
        if (matched != null) return matched

        val meta = mediaItem?.mediaMetadata ?: return null
        val fallbackTitle = meta.title?.toString()?.trim().orEmpty().ifBlank { "فيديو قيد التشغيل" }
        val fallbackArtist = meta.artist?.toString()?.trim().orEmpty()
        val fallbackUri = mediaItem.localConfiguration?.uri?.toString()
        val fallbackThumb = meta.artworkUri?.toString()
        val fallbackId = mediaId.ifBlank { fallbackUri ?: "active_session_media" }
        return Song(
            id = fallbackId,
            title = fallbackTitle,
            arabicTitle = fallbackTitle,
            durationSeconds = if (controller.duration > 0L && controller.duration != C.TIME_UNSET) {
                (controller.duration / 1000L).toInt().coerceAtLeast(0)
            } else 0,
            composer = fallbackArtist,
            sourcePlatform = fallbackArtist.ifBlank { "YouTube" },
            thumbnailUrl = fallbackThumb,
            externalUrl = fallbackUri
        )
    }

    private fun reconcileControllerWithUiState(controller: Player) {
        val currentState = _playerState.value
        val hasControllerMedia = controller.currentMediaItem != null
        val isControllerActive = controller.isPlaying || controller.playWhenReady
        val shouldExpandFromNotification = pendingOpenNowPlayingFromNotification

        if (currentState.currentSong == null) {
            if ((isControllerActive || (shouldExpandFromNotification && hasControllerMedia)) && !userExplicitlyClosedPlayer) {
                val matched = resolveSongForActiveController(controller)
                if (matched != null) {
                    if (shouldExpandFromNotification) {
                        pendingOpenNowPlayingFromNotification = false
                    }
                    val posSec = (controller.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
                    val durSec = if (controller.duration > 0L && controller.duration != C.TIME_UNSET) {
                        (controller.duration / 1000L).toInt()
                    } else {
                        matched.durationSeconds.coerceAtLeast(posSec)
                    }
                    _playerState.update {
                        it.copy(
                            currentSong = matched,
                            isPlaying = controller.isPlaying,
                            playWhenReady = controller.playWhenReady,
                            isExpanded = shouldExpandFromNotification,
                            currentPositionSeconds = posSec,
                            durationSeconds = durSec
                        )
                    }
                    _uiState.update {
                        it.copy(
                            lastPlayedSong = matched,
                            highlightedLastPlayedSongId = null,
                            highlightedLastPlayedVideoId = null,
                            isSearchResultsVisible = if (shouldExpandFromNotification) false else it.isSearchResultsVisible,
                            isTopSearchExpanded = if (shouldExpandFromNotification) false else it.isTopSearchExpanded
                        )
                    }
                    return
                }
            }
            // No song should be playing without a visible MiniPlayer/Player — eliminate any orphan session immediately
            if (isControllerActive || hasControllerMedia) {
                runCatching {
                    controller.playWhenReady = false
                    controller.pause()
                    controller.stop()
                    controller.clearMediaItems()
                }
            }
        } else if (hasControllerMedia && !currentState.isResolvingStream) {
            // Live background service is already holding our song — sync read-only state without altering playback or progress bar
            if (shouldExpandFromNotification) {
                pendingOpenNowPlayingFromNotification = false
            }
            val posSec = (controller.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
            val durSec = if (controller.duration > 0L && controller.duration != C.TIME_UNSET) {
                (controller.duration / 1000L).toInt()
            } else {
                currentState.durationSeconds.coerceAtLeast(posSec)
            }
            _playerState.update {
                it.copy(
                    isPlaying = controller.isPlaying,
                    playWhenReady = controller.playWhenReady,
                    isExpanded = if (shouldExpandFromNotification) true else it.isExpanded,
                    currentPositionSeconds = posSec,
                    durationSeconds = durSec
                )
            }
            if (shouldExpandFromNotification) {
                _uiState.update {
                    it.copy(
                        isSearchResultsVisible = false,
                        isTopSearchExpanded = false
                    )
                }
            }
        }
    }

    private fun stopDetachedPlayers() {
        val active = _activePlayer.value
        val fallback = fallbackExoPlayer
        if (fallback != null && fallback !== active) {
            runCatching {
                fallback.playWhenReady = false
                fallback.pause()
                fallback.stop()
                fallback.clearMediaItems()
                fallback.release()
            }
            fallbackExoPlayer = null
        }
    }

    private fun pauseMainPlayerForShorts() {
        streamResolutionJob?.cancel()
        bufferingWatchdogJob?.cancel()
        _activePlayer.value?.let { player ->
            runCatching {
                player.playWhenReady = false
                player.pause()
            }
        }
        fallbackExoPlayer?.let { fallback ->
            runCatching {
                fallback.playWhenReady = false
                fallback.pause()
            }
        }
        if (_playerState.value.currentSong != null) {
            setExpanded(false)
            _playerState.update {
                it.copy(
                    isPlaying = false,
                    playWhenReady = false,
                    isBuffering = false,
                    isResolvingStream = false,
                    isExpanded = false,
                    isFullscreen = false
                )
            }
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun awaitActivePlayer(): Player? {
        _activePlayer.value?.let { return it }
        withContext(Dispatchers.Main.immediate) {
            if (controllerFuture == null || (controllerFuture?.isDone == true && _activePlayer.value == null)) {
                connectMediaController()
            }
        }
        val connected = withTimeoutOrNull(3_500L) {
            while (_activePlayer.value == null) {
                delay(25)
            }
            _activePlayer.value
        }
        if (connected != null) return connected

        // Safe in-process ExoPlayer fallback so local & online videos never fail if MediaController binding stalls
        return withContext(Dispatchers.Main.immediate) {
            _activePlayer.value?.let { return@withContext it }
            val existing = fallbackExoPlayer
            if (existing != null) {
                _activePlayer.value = existing
                return@withContext existing
            }
            runCatching {
                val appCtx = getApplication<Application>()
                val bandwidthMeter = PlaybackBandwidthMonitor.getOrCreateBandwidthMeter(appCtx)
                val player = ExoPlayer.Builder(appCtx, AppCacheManager.buildRenderersFactory(appCtx))
                    .setMediaSourceFactory(AppCacheManager.buildMediaSourceFactory(appCtx))
                    .setLoadControl(AppCacheManager.buildMainPlayerLoadControl())
                    .setBandwidthMeter(bandwidthMeter)
                    .setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS)
                    .build()
                fallbackExoPlayer = player
                _activePlayer.value = player
                attachPlayerListener(player)
                AudioEqualizerManager.syncFromSettings(_uiState.value.settings)
                runCatching { AudioEqualizerManager.attachToAudioSession(player.audioSessionId) }
                applyExoPlayerSettings(_uiState.value.settings)
                player
            }.getOrNull()
        }
    }

    private inline fun withActivePlayer(action: Player.() -> Unit) {
        _activePlayer.value?.action()
    }

    private fun applyExoPlayerSettings(settings: AppSettings) {
        withActivePlayer {
            repeatMode = if (settings.autoRepeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        }
        AudioEqualizerManager.syncFromSettings(settings)
        val state = _playerState.value
        val effectiveQuality = state.activeQualityOverride ?: settings.preferredQuality
        applyQualityTrackParameters(effectiveQuality, state.activeQualityHeightPx)
        _playerState.update {
            it.copy(
                isLooping = settings.autoRepeat,
                isShuffle = if (settings.autoRepeat) false else settings.autoShuffle
            )
        }
    }

    @OptIn(UnstableApi::class)
    private fun applyQualityTrackParameters(
        quality: PreferredQuality,
        targetHeightPx: Int? = _playerState.value.activeQualityHeightPx,
        startFromLowestIfAuto: Boolean = false
    ) {
        val state = _playerState.value
        val desiredH = targetHeightPx?.takeIf { it > 0 }
            ?: if (quality == PreferredQuality.AUTO) null else quality.maxHeightPx
        val currentSong = state.currentSong
        withActivePlayer {
            val builder = TrackSelectionParameters.Builder(getApplication())
                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            val videoGroups = currentTracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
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
                        ?: MediaStreamResolver.selectLowestAvailableHeight(state.availableQualityHeights)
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

                // Lock exact supported track resolution override when tracks are already loaded
                var appliedExplicitOverride = false
                if (chosenH != null) {
                    for (group in videoGroups) {
                        val mg = group.mediaTrackGroup
                        val exactIndices = (0 until mg.length).filter { idx ->
                            val fmt = mg.getFormat(idx)
                            MediaStreamResolver.normalizeResolutionHeight(fmt.width, fmt.height) == chosenH
                        }
                        val supportedExact = exactIndices.filter { group.isTrackSupported(it) || group.isTrackSelected(it) }
                            .ifEmpty { exactIndices }
                        val nonAv1Preferred = supportedExact.filter { idx ->
                            val codecs = mg.getFormat(idx).codecs?.lowercase().orEmpty()
                            val mime = mg.getFormat(idx).sampleMimeType?.lowercase().orEmpty()
                            !codecs.contains("av01") && !mime.contains("av01")
                        }.ifEmpty { supportedExact }
                        if (nonAv1Preferred.isNotEmpty()) {
                            builder.addOverride(TrackSelectionOverride(mg, nonAv1Preferred))
                            appliedExplicitOverride = true
                        }
                    }
                }

                if (appliedExplicitOverride) {
                    // Explicit TrackSelectionOverride pins the exact resolution; clear size caps so 21:9/9:20 aspect ratios never get rejected
                    builder.clearVideoSizeConstraints()
                } else {
                    val sizeCapH = chosenH ?: effectiveDesiredH
                    val maxLong = (sizeCapH * 3).coerceAtLeast(sizeCapH)
                    val isPortrait = currentSong != null && (
                        currentSong.isShort ||
                            currentSong.isPortraitVideo ||
                            (currentSong.heightPx > currentSong.widthPx && currentSong.widthPx > 0)
                        )
                    val isLandscape = currentSong != null &&
                        currentSong.widthPx > currentSong.heightPx &&
                        currentSong.heightPx > 0
                    when {
                        isPortrait -> builder.setMaxVideoSize(sizeCapH, maxLong)
                        isLandscape -> builder.setMaxVideoSize(maxLong, sizeCapH)
                        else -> builder.setMaxVideoSize(maxLong, maxLong)
                    }
                }
            }
            val effectiveMaxFps = com.example.data.cache.DevicePerformanceProfile.resolveEffectiveMaxVideoFps(
                pref = _uiState.value.settings.videoFrameRatePreference,
                liteMode = _uiState.value.settings.litePerformanceMode
            )
            builder.setMaxVideoFrameRate(effectiveMaxFps.coerceAtLeast(30) + 2)
            trackSelectionParameters = builder.build()
        }
    }

    private fun isInternetAvailable(): Boolean {
        return try {
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    internal fun updateOfflineStatus(offline: Boolean) {
        offlineStatusFlow.value = offline
        _uiState.update { it.copy(isOffline = offline) }
        derivedRecomputeTrigger.value = derivedRecomputeTrigger.value + 1L
    }

    private fun handleConnectivityUpdate(onlineNow: Boolean) {
        val wasOffline = _uiState.value.isOffline
        updateOfflineStatus(!onlineNow)
        if (onlineNow && !_uiState.value.isLoadingFeed &&
            (wasOffline || _uiState.value.allSongs.none { !RahmaCatalog.isLocalMediaSong(it) })
        ) {
            refreshChannelFeed(force = true)
        }
        if (onlineNow && wasOffline) {
            triggerDownloadedVideoRecognition(allowOnline = true)
        }
    }

    private fun registerNetworkObserver() {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                handleConnectivityUpdate(isInternetAvailable())
            }

            override fun onLost(network: Network) {
                updateOfflineStatus(!isInternetAvailable())
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                handleConnectivityUpdate(hasInternet)
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        }
    }

    private fun isWeakNetwork(): Boolean {
        return try {
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return true
            val caps = cm.getNetworkCapabilities(network) ?: return true
            val downKbps = caps.linkDownstreamBandwidthKbps
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) || (downKbps in 1..1499)
        } catch (_: Exception) {
            false
        }
    }

    private fun updateCachedSongDimensions(song: Song, widthPx: Int, heightPx: Int) {
        if (widthPx <= 0 || heightPx <= 0) return
        _uiState.update { state ->
            fun Song.withDims(): Song = if (id == song.id || (song.youtubeVideoId.isNotBlank() && youtubeVideoId == song.youtubeVideoId)) {
                copy(widthPx = widthPx, heightPx = heightPx)
            } else {
                this
            }
            state.copy(
                allSongs = state.allSongs.map { it.withDims() },
                songs = state.songs.map { it.withDims() },
                searchVideoResults = state.searchVideoResults.map { it.withDims() }
            )
        }
    }

    internal fun handleDetectedVideoSize(
        widthPx: Int,
        heightPx: Int,
        unappliedRotationDegrees: Int = 0,
        currentPositionMs: Long = 0L
    ) {
        val (effectiveW, effectiveH) = LocalMediaScanner.resolveDisplayDimensions(
            rawWidthPx = widthPx,
            rawHeightPx = heightPx,
            rotationDegrees = unappliedRotationDegrees
        )
        if (effectiveW <= 0 || effectiveH <= 0) return
        val currentSong = _playerState.value.currentSong ?: return

        val detectedH = MediaStreamResolver.normalizeResolutionHeight(
            widthPx = effectiveW,
            heightPx = effectiveH
        ).takeIf { it >= 144 }
        val isLocal = currentSong.id.startsWith("local_") ||
            RahmaCatalog.isLocalMediaSong(currentSong) ||
            AppCacheManager.isLocalMediaUri(currentSong.resolvedStreamUrl) ||
            AppCacheManager.isLocalMediaUri(currentSong.externalUrl) ||
            AppCacheManager.isLocalMediaUri(currentSong.localFilePath)

        val updatedSong = if (currentSong.widthPx != effectiveW || currentSong.heightPx != effectiveH) {
            currentSong.copy(widthPx = effectiveW, heightPx = effectiveH)
        } else {
            currentSong
        }
        _playerState.update { state ->
            if (state.currentSong?.id != updatedSong.id) return@update state
            val nextHeights = when {
                isLocal && detectedH != null -> listOf(detectedH)
                state.availableQualityHeights.isEmpty() && detectedH != null -> listOf(detectedH)
                else -> state.availableQualityHeights
            }
            val nextActual = when {
                isLocal && detectedH != null -> detectedH
                state.actualPlayingHeightPx == null && detectedH != null -> detectedH
                else -> state.actualPlayingHeightPx
            }
            val nextActiveH = if (isLocal && detectedH != null) detectedH else state.activeQualityHeightPx
            state.copy(
                currentSong = updatedSong,
                availableQualityHeights = nextHeights,
                actualPlayingHeightPx = nextActual,
                activeQualityHeightPx = nextActiveH
            )
        }
        if (updatedSong !== currentSong) {
            updateCachedSongDimensions(updatedSong, effectiveW, effectiveH)
        }

        val isPortrait = effectiveH > effectiveW
        val explicitlyForcedStandard = forceStandardVideoPlayerForSongId == currentSong.id
        if (isPortrait &&
            !explicitlyForcedStandard &&
            !currentSong.mediaType.equals("AUDIO", ignoreCase = true) &&
            _uiState.value.settings.openPortraitVideosInShorts
        ) {
            openShortInVerticalPlayer(updatedSong, startPositionMs = currentPositionMs.coerceAtLeast(0L))
        }
    }

    private fun triggerPostPlaybackReadyTasks() {
        val readySong = pendingPostReadySong ?: return
        if (postReadyTriggeredForSongId == readySong.id) return
        postReadyTriggeredForSongId = readySong.id
        val quality = pendingPostReadyQuality
        val isLocal = readySong.id.startsWith("local_") ||
            RahmaCatalog.isLocalMediaSong(readySong) ||
            AppCacheManager.isLocalMediaUri(readySong.externalUrl) ||
            AppCacheManager.isLocalMediaUri(readySong.localFilePath)
        val ytId = readySong.youtubeVideoId.ifBlank {
            MediaStreamResolver.extractYouTubeId(readySong.externalUrl.orEmpty())
        }
        viewModelScope.launch {
            // Let video opening frames & temporary playback cache take 100% priority first
            if (!isLocal) {
                delay(350L)
                if (_playerState.value.currentSong?.id != readySong.id) return@launch
            }
            runCatching { repository.recordSongPlay(readySong) }
            syncPlayedSongToCloud(readySong)
            if (!isLocal) {
                if (ytId.isNotBlank()) {
                    loadCaptionsForVideo(ytId)
                    ensureVideoSocialDataLoaded(readySong.id, ytId)
                }
                if (_playerState.value.availableQualityHeights.size < 6) {
                    enrichAvailableQualitiesInBackground(readySong)
                }
                preloadUpNextQueue(readySong, quality)
            }
        }
    }

    private fun attachPlayerListener(player: Player) {
        sessionPlayerListener?.let { old -> player.removeListener(old) }
        val listener = object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                AudioEqualizerManager.attachToAudioSession(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val activeSong = _playerState.value.currentSong
                if (isPlaying && (activeSong == null || userExplicitlyClosedPlayer)) {
                    // Safety invariant: NEVER allow audio/video playback when no MiniPlayer/Player song is mounted
                    runCatching {
                        player.playWhenReady = false
                        player.pause()
                        player.stop()
                        player.clearMediaItems()
                    }
                    return
                }
                _playerState.update { st ->
                    st.copy(
                        isPlaying = isPlaying,
                        playWhenReady = if (isPlaying) true else st.playWhenReady
                    )
                }
                if (activeSong != null) {
                    val livePlayerSec = (player.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
                    val posSec = maxOf(livePlayerSec, _playerState.value.currentPositionSeconds)
                    val awaitingResumeSeek = pendingResumeSeekSongId == activeSong.id &&
                        pendingResumeSeekTargetMs > 0L &&
                        player.currentPosition.coerceAtLeast(0L) + 1_500L < pendingResumeSeekTargetMs
                    if (!awaitingResumeSeek && posSec > 0) {
                        val effectiveDur = _playerState.value.durationSeconds.coerceAtLeast(activeSong.durationSeconds)
                        persistPlaybackPositionForSong(activeSong, posSec, effectiveDur)
                        settingsManager.saveLastPlayedSession(
                            song = activeSong,
                            positionSeconds = if (settingsManager.isPlaybackNearCompletion(posSec, effectiveDur)) 0 else posSec,
                            wasRunningBeforeExit = isPlaying
                        )
                    } else {
                        settingsManager.saveLastPlayedSession(
                            song = activeSong,
                            positionSeconds = posSec,
                            wasRunningBeforeExit = isPlaying
                        )
                    }
                }
                if (isPlaying) {
                    AppCacheManager.endActivePlaybackBoost("main_player")
                    triggerPostPlaybackReadyTasks()
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playWhenReady && (_playerState.value.currentSong == null || userExplicitlyClosedPlayer)) {
                    runCatching {
                        player.playWhenReady = false
                        player.pause()
                        player.stop()
                        player.clearMediaItems()
                    }
                    return
                }
                _playerState.update { st ->
                    if (st.isResolvingStream) st else st.copy(playWhenReady = playWhenReady)
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                @Suppress("DEPRECATION")
                val rotDeg = videoSize.unappliedRotationDegrees
                handleDetectedVideoSize(
                    widthPx = videoSize.width,
                    heightPx = videoSize.height,
                    unappliedRotationDegrees = rotDeg,
                    currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                )
            }

            @OptIn(UnstableApi::class)
            override fun onTracksChanged(tracks: Tracks) {
                val (trackHeights, selectedTrackHeight) = extractExoPlayerVideoTrackInfo(tracks)
                if (trackHeights.isEmpty() && selectedTrackHeight == null) return
                val state = _playerState.value
                val currentSong = state.currentSong
                val isLocal = currentSong != null && (
                    currentSong.id.startsWith("local_") ||
                        RahmaCatalog.isLocalMediaSong(currentSong) ||
                        AppCacheManager.isLocalMediaUri(currentSong.resolvedStreamUrl) ||
                        AppCacheManager.isLocalMediaUri(currentSong.externalUrl) ||
                        AppCacheManager.isLocalMediaUri(currentSong.localFilePath)
                    )
                _playerState.update { st ->
                    val mergedHeights = if (isLocal) {
                        val single = selectedTrackHeight
                            ?: trackHeights.firstOrNull()
                            ?: MediaStreamResolver.normalizeResolutionHeight(
                                widthPx = currentSong?.widthPx ?: 0,
                                heightPx = currentSong?.heightPx ?: 0
                            ).takeIf { it >= 144 }
                        listOfNotNull(single)
                    } else {
                        (st.availableQualityHeights + trackHeights)
                            .filter { it >= 144 }
                            .distinct()
                            .sortedDescending()
                    }
                    st.copy(
                        availableQualityHeights = mergedHeights,
                        actualPlayingHeightPx = selectedTrackHeight ?: st.actualPlayingHeightPx,
                        activeQualityHeightPx = if (isLocal && mergedHeights.isNotEmpty()) mergedHeights.first() else st.activeQualityHeightPx
                    )
                }
                val pinnedTarget = state.activeQualityHeightPx
                if (pinnedTarget != null && trackHeights.size > 1) {
                    val expectedH = MediaStreamResolver.selectNearestAvailableHeight(trackHeights, pinnedTarget)
                    if (expectedH != null && selectedTrackHeight != expectedH) {
                        val activeQ = state.activeQualityOverride ?: _uiState.value.settings.preferredQuality
                        applyQualityTrackParameters(activeQ, pinnedTarget)
                    }
                } else if (!isLocal &&
                    isAutoNetworkQualityActive(state) &&
                    autoLowestStartPendingForSongId == currentSong?.id &&
                    trackHeights.size > 1
                ) {
                    val lowestH = MediaStreamResolver.selectLowestAvailableHeight(trackHeights)
                    if (lowestH != null && selectedTrackHeight != lowestH) {
                        applyQualityTrackParameters(PreferredQuality.AUTO, null, startFromLowestIfAuto = true)
                    }
                }
            }

            override fun onRenderedFirstFrame() {
                val activeSong = _playerState.value.currentSong
                val activeKey = activeSong?.youtubeVideoId?.takeIf { it.isNotBlank() }
                    ?: activeSong?.externalUrl?.takeIf { it.isNotBlank() }
                    ?: activeSong?.id
                SessionVideoCacheManager.notifyPlaybackFirstFrameReady(activeKey)
                triggerPostPlaybackReadyTasks()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val rawDurMs = player.duration.takeIf { it > 0L } ?: 0L
                val durSec = if (rawDurMs > 0L) (rawDurMs / 1000L).toInt() else 0
                if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                    bufferingWatchdogJob?.cancel()
                    AppCacheManager.endActivePlaybackBoost("main_player")
                }
                if (playbackState == Player.STATE_READY) {
                    bufferingStartedAtMs = 0L
                    playbackStableSinceMs = System.currentTimeMillis()
                    val activeSong = _playerState.value.currentSong
                    if (activeSong != null) {
                        val targetResumeMs = if (pendingResumeSeekSongId == activeSong.id) {
                            pendingResumeSeekTargetMs
                        } else 0L
                        if (targetResumeMs > 0L) {
                            pendingResumeSeekSongId = null
                            pendingResumeSeekTargetMs = 0L
                            pendingAutoResumeGuardSongId = null
                            val targetSec = (targetResumeMs / 1000L).toInt()
                            if (durSec > 10 && settingsManager.isPlaybackNearCompletion(targetSec, durSec)) {
                                player.seekTo(0L)
                                lastKnownPlaybackPositionMs = 0L
                                clearSavedPlaybackPositionForSong(activeSong)
                                _playerState.update { it.copy(currentPositionSeconds = 0) }
                            } else {
                                val safeTargetMs = if (rawDurMs > 2_000L) {
                                    targetResumeMs.coerceAtMost(rawDurMs - 1_500L).coerceAtLeast(0L)
                                } else {
                                    targetResumeMs
                                }
                                val actualPosMs = player.currentPosition.coerceAtLeast(0L)
                                if (safeTargetMs > 0L && kotlin.math.abs(actualPosMs - safeTargetMs) > 1_500L) {
                                    runCatching { player.seekTo(safeTargetMs) }
                                    lastKnownPlaybackPositionMs = safeTargetMs
                                    _playerState.update { it.copy(currentPositionSeconds = (safeTargetMs / 1000L).toInt()) }
                                }
                            }
                        } else if (pendingAutoResumeGuardSongId == activeSong.id && durSec > 10) {
                            pendingAutoResumeGuardSongId = null
                            val curPosSec = (player.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
                            if (settingsManager.isPlaybackNearCompletion(curPosSec, durSec)) {
                                player.seekTo(0L)
                                lastKnownPlaybackPositionMs = 0L
                                clearSavedPlaybackPositionForSong(activeSong)
                                _playerState.update { it.copy(currentPositionSeconds = 0) }
                            }
                        }
                        val activeMediaKey = activeSong.youtubeVideoId.ifBlank {
                            activeSong.externalUrl?.takeIf { it.isNotBlank() } ?: activeSong.id
                        }
                        SessionVideoCacheManager.notifyPlaybackFirstFrameReady(activeMediaKey)
                        val isLocal = activeSong.id.startsWith("local_") ||
                            RahmaCatalog.isLocalMediaSong(activeSong) ||
                            AppCacheManager.isLocalMediaUri(activeSong.externalUrl) ||
                            AppCacheManager.isLocalMediaUri(activeSong.localFilePath)
                        if (isLocal || !player.playWhenReady) {
                            triggerPostPlaybackReadyTasks()
                        }
                        if (!isLocal) {
                            startAdaptiveQualityMonitor()
                        }
                        if (rawDurMs > 0L) {
                            val formattedRealDur = LocalMediaScanner.formatDuration(rawDurMs)
                            if (isLocal) {
                                LocalMediaScanner.cacheResolvedDuration(activeSong.externalUrl, rawDurMs)
                                LocalMediaScanner.cacheResolvedDuration(activeSong.localFilePath, rawDurMs)
                                if (activeSong.durationSeconds <= 0 || !LocalMediaScanner.isValidDurationLabel(activeSong.durationFormatted)) {
                                    val rawLocalId = activeSong.id.removePrefix("local_")
                                    val localUri = activeSong.externalUrl.orEmpty()
                                    viewModelScope.launch {
                                        runCatching {
                                            repository.updateLocalFileDuration(
                                                id = rawLocalId,
                                                uriString = localUri,
                                                durationMs = rawDurMs,
                                                durationFormatted = formattedRealDur
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (playbackState == Player.STATE_BUFFERING &&
                    _playerState.value.playWhenReady &&
                    !_playerState.value.useWebFallback &&
                    !_playerState.value.isResolvingStream &&
                    _playerState.value.snifferTargetUrl == null
                ) {
                    if (bufferingStartedAtMs == 0L) {
                        bufferingStartedAtMs = System.currentTimeMillis()
                    }
                    startBufferingWatchdog()
                }
                _playerState.update { state ->
                    val updatedSong = if (durSec > 0 && state.currentSong != null &&
                        (state.currentSong.durationSeconds <= 0 || !LocalMediaScanner.isValidDurationLabel(state.currentSong.durationFormatted))
                    ) {
                        state.currentSong.copy(
                            durationSeconds = durSec,
                            durationFormatted = LocalMediaScanner.formatDuration(rawDurMs)
                        )
                    } else {
                        state.currentSong
                    }
                    val nowMs = System.currentTimeMillis()
                    if (playbackState == Player.STATE_READY) {
                        isSilentQualityTransitionActive = false
                    }
                    val suppressBufferingSpinner = isSilentQualityTransitionActive && nowMs < silentQualityTransitionUntilMs
                    state.copy(
                        currentSong = updatedSong,
                        isBuffering = (playbackState == Player.STATE_BUFFERING) && state.playWhenReady && !suppressBufferingSpinner,
                        playWhenReady = if (playbackState == Player.STATE_ENDED) false else state.playWhenReady,
                        currentPositionSeconds = if (playbackState == Player.STATE_ENDED) 0 else state.currentPositionSeconds,
                        durationSeconds = if (durSec > 0) durSec else state.durationSeconds,
                        recoveryStatusMessage = if (playbackState == Player.STATE_READY) null else state.recoveryStatusMessage,
                        retryAttempt = if (playbackState == Player.STATE_READY) 0 else state.retryAttempt,
                        playbackError = if (playbackState == Player.STATE_READY) null else state.playbackError
                    )
                }
                if (playbackState == Player.STATE_ENDED) {
                    lastKnownPlaybackPositionMs = 0L
                    pendingAutoResumeGuardSongId = null
                    pendingResumeSeekSongId = null
                    pendingResumeSeekTargetMs = 0L
                    _playerState.value.currentSong?.let { song ->
                        clearSavedPlaybackPositionForSong(song)
                    }
                    val queuePool = _playerState.value.queueSongs.ifEmpty {
                        _uiState.value.songs.ifEmpty { _uiState.value.allSongs }
                    }
                    if (!_playerState.value.isLooping &&
                        !prayerCoordinator.runtimeState.value.isBlockingAutoPlayNext &&
                        (_uiState.value.settings.autoPlayNext || _playerState.value.isShuffle) &&
                        queuePool.size > 1
                    ) {
                        playNextSong()
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                AppCacheManager.endActivePlaybackBoost("main_player")
                bufferingWatchdogJob?.cancel()
                Log.w("MainViewModel", "ExoPlayer playback error: ${error.errorCodeName} - ${error.message}")
                val state = _playerState.value
                val song = state.currentSong
                val isLocalSong = song != null && (
                    song.id.startsWith("local_") ||
                        RahmaCatalog.isLocalMediaSong(song) ||
                        AppCacheManager.isLocalMediaUri(song.resolvedStreamUrl) ||
                        AppCacheManager.isLocalMediaUri(song.externalUrl) ||
                        AppCacheManager.isLocalMediaUri(song.localFilePath)
                    )
                if (isLocalSong && song != null) {
                    val failedUri = _activePlayer.value?.currentMediaItem?.localConfiguration?.uri?.toString()
                        ?: song.resolvedStreamUrl
                    if (attemptedLocalFallbackForSongId != song.id) {
                        val altLocalUri = resolveLocalPlayableUriForSong(song, excludeUri = failedUri)
                        if (!altLocalUri.isNullOrBlank() && altLocalUri != failedUri) {
                            attemptedLocalFallbackForSongId = song.id
                            viewModelScope.launch {
                                startExoPlayerWithUri(
                                    uriString = altLocalUri,
                                    song = song.copy(resolvedStreamUrl = altLocalUri),
                                    resumePositionSeconds = state.currentPositionSeconds
                                )
                            }
                            return
                        }
                    }
                    _playerState.update {
                        it.copy(
                            isBuffering = false,
                            isResolvingStream = false,
                            isPlaying = false,
                            snifferTargetUrl = null,
                            useWebFallback = false,
                            recoveryStatusMessage = null,
                            playbackError = "تعذر تشغيل الفيديو المحلي، تأكد من وجود الملف أو أعد المحاولة"
                        )
                    }
                    return
                }
                val failedRemoteUri = _activePlayer.value?.currentMediaItem?.localConfiguration?.uri?.toString()
                    ?: song?.resolvedStreamUrl.orEmpty()
                if (failedRemoteUri.isNotBlank()) {
                    PairedAudioRegistry.register(failedRemoteUri, null)
                }
                if (song != null) {
                    val src = song.externalUrl ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
                    MediaStreamResolver.reportPlaybackFailure(
                        failedStreamUrl = failedRemoteUri,
                        sourceUrl = src,
                        videoIdHint = song.youtubeVideoId
                    )
                }
                val currentQuality = state.activeQualityOverride ?: _uiState.value.settings.preferredQuality
                val currentH = state.activeQualityHeightPx ?: state.actualPlayingHeightPx ?: currentQuality.maxHeightPx
                val savedPositionMs = captureCurrentPlaybackPositionMs(state)
                if (song != null && !state.useWebFallback && !song.id.startsWith("local_")) {
                    // Never stop playback or display a Playback Error message to the user:
                    // Save exact playback position and execute the 4-step silent recovery ladder automatically:
                    // 1. Refresh stream URL fresh at same quality & resume from saved position
                    // 2. Drop directly to lower quality & resume from saved position
                    // 3. Switch to alternative link / mirror & resume from saved position
                    // 4. Continue silent alternate retries with bounded backoff
                    triggerSilentPlaybackRecovery(
                        song = song,
                        currentAttempt = state.retryAttempt,
                        currentQuality = currentQuality,
                        currentHeightPx = currentH,
                        availableQualityHeights = state.availableQualityHeights,
                        savedPositionMs = savedPositionMs
                    )
                    return
                }
            }
        }
        sessionPlayerListener = listener
        player.addListener(listener)
    }

    private fun resolvePlaybackPositionKeys(song: Song): Pair<String, String> {
        val effectiveVid = song.youtubeVideoId.trim().ifBlank {
            MediaStreamResolver.extractYouTubeId(song.externalUrl.orEmpty()).trim()
        }
        val effectiveUri = song.localFilePath?.trim()?.takeIf { it.isNotBlank() }
            ?: song.externalUrl?.trim()?.takeIf { it.isNotBlank() }
            ?: ""
        return effectiveVid to effectiveUri
    }

    private fun persistPlaybackPositionForSong(
        song: Song,
        positionSeconds: Int,
        durationSeconds: Int
    ) {
        val (vid, uri) = resolvePlaybackPositionKeys(song)
        settingsManager.savePlaybackPosition(
            songId = song.id,
            positionSeconds = positionSeconds,
            durationSeconds = durationSeconds.coerceAtLeast(song.durationSeconds),
            videoId = vid,
            mediaUri = uri
        )
    }

    private fun getSavedPlaybackPositionSecondsForSong(song: Song): Int {
        val (vid, uri) = resolvePlaybackPositionKeys(song)
        return settingsManager.getPlaybackPosition(
            songId = song.id,
            durationSeconds = song.durationSeconds,
            videoId = vid,
            mediaUri = uri
        )
    }

    private fun clearSavedPlaybackPositionForSong(song: Song) {
        val (vid, uri) = resolvePlaybackPositionKeys(song)
        settingsManager.clearPlaybackPosition(
            songId = song.id,
            videoId = vid,
            mediaUri = uri
        )
    }

    fun getSavedPlaybackPositionMs(
        songId: String,
        videoId: String = "",
        mediaUri: String = "",
        durationSeconds: Int = 0
    ): Long {
        if (!_uiState.value.settings.rememberPlaybackPosition) return 0L
        val effectiveVid = videoId.trim().ifBlank {
            MediaStreamResolver.extractYouTubeId(mediaUri).trim()
        }
        val sec = settingsManager.getPlaybackPosition(
            songId = songId,
            durationSeconds = durationSeconds,
            videoId = effectiveVid,
            mediaUri = mediaUri
        )
        return if (sec >= 2) sec.toLong() * 1000L else 0L
    }

    fun saveReelPlaybackPosition(
        reel: RahmaReel,
        positionMs: Long,
        durationMs: Long
    ) {
        val posSec = (positionMs.coerceAtLeast(0L) / 1000L).toInt()
        val durSec = (durationMs.coerceAtLeast(0L) / 1000L).toInt().coerceAtLeast(reel.durationSeconds)
        val effectiveVid = reel.youtubeVideoId.trim().ifBlank {
            MediaStreamResolver.extractYouTubeId(reel.sourceUrl).trim()
        }
        val effectiveUri = reel.sourceUrl.trim()
        if (posSec <= 0 || settingsManager.isPlaybackNearCompletion(posSec, durSec)) {
            if (durSec > 0 && settingsManager.isPlaybackNearCompletion(posSec, durSec)) {
                settingsManager.clearPlaybackPosition(
                    songId = reel.id,
                    videoId = effectiveVid,
                    mediaUri = effectiveUri
                )
            }
            return
        }
        settingsManager.savePlaybackPosition(
            songId = reel.id,
            positionSeconds = posSec,
            durationSeconds = durSec,
            videoId = effectiveVid,
            mediaUri = effectiveUri
        )
    }

    private fun captureCurrentPlaybackPositionMs(state: PlayerUiState): Long {
        val livePlayerPos = _activePlayer.value?.currentPosition?.takeIf { it > 0L } ?: 0L
        val progressState = _playbackProgressState.value
        val progressPosMs = (progressState.currentPositionSeconds.coerceAtLeast(0) * 1000L)
        val statePosMs = (state.currentPositionSeconds.coerceAtLeast(0) * 1000L)
        val bestPosMs = maxOf(livePlayerPos, lastKnownPlaybackPositionMs, progressPosMs, statePosMs).coerceAtLeast(0L)
        if (bestPosMs > 0L) {
            lastKnownPlaybackPositionMs = bestPosMs
            state.currentSong?.let { song ->
                val durSec = maxOf(progressState.durationSeconds, state.durationSeconds, song.durationSeconds)
                persistPlaybackPositionForSong(
                    song = song,
                    positionSeconds = (bestPosMs / 1000L).toInt(),
                    durationSeconds = durSec
                )
            }
        }
        return bestPosMs
    }

    private fun triggerSilentPlaybackRecovery(
        song: Song,
        currentAttempt: Int,
        currentQuality: PreferredQuality,
        currentHeightPx: Int?,
        availableQualityHeights: List<Int>,
        savedPositionMs: Long
    ) {
        silentRecoveryRetryJob?.cancel()
        preExpiryRefreshJob?.cancel()
        adaptiveQualityMonitorJob?.cancel()
        if (savedPositionMs > 0L) {
            lastKnownPlaybackPositionMs = savedPositionMs
            val durSec = _playerState.value.durationSeconds.coerceAtLeast(song.durationSeconds)
            persistPlaybackPositionForSong(
                song = song,
                positionSeconds = (savedPositionMs / 1000L).toInt(),
                durationSeconds = durSec
            )
        }

        val autoNetworkMode = isAutoNetworkQualityActive(_playerState.value)
        val step = PlaybackBandwidthMonitor.computeNextSilentRecoveryStep(
            currentAttempt = currentAttempt,
            currentQuality = currentQuality,
            currentHeightPx = currentHeightPx,
            availableQualityHeights = availableQualityHeights,
            isAutoNetworkMode = autoNetworkMode
        )
        if (step.clearVideoCooldownsFirst && song.youtubeVideoId.isNotBlank()) {
            MediaStreamResolver.clearVideoClientCooldowns(song.youtubeVideoId)
        }
        val src = song.externalUrl
            ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
        MediaStreamResolver.invalidateCachedStream(src, song.youtubeVideoId)

        // Keep ExoPlayer active in seamless buffering state — NEVER display a Playback Error to the user
        // Preserve fixed quality strictly when auto-network mode is OFF
        _playerState.update {
            it.copy(
                isBuffering = true,
                isResolvingStream = true,
                playbackError = null,
                recoveryStatusMessage = null,
                snifferTargetUrl = null,
                useWebFallback = false,
                activeEngineMode = PlayerEngineMode.EXOPLAYER,
                retryAttempt = step.nextAttempt,
                activeQualityOverride = if (autoNetworkMode) PreferredQuality.AUTO else currentQuality,
                activeQualityHeightPx = if (autoNetworkMode) null else currentHeightPx,
                currentPositionSeconds = (savedPositionMs / 1000L).toInt().coerceAtLeast(it.currentPositionSeconds)
            )
        }

        silentRecoveryRetryJob = viewModelScope.launch {
            delay(step.retryDelayMs)
            if (_playerState.value.currentSong?.id != song.id) return@launch
            playSongInternal(
                song = song.copy(resolvedStreamUrl = null),
                expandPlayer = _playerState.value.isExpanded,
                qualityOverride = step.targetQuality,
                retryAttempt = step.nextAttempt,
                engineModeOverride = PlayerEngineMode.EXOPLAYER,
                bypassCache = true,
                startPositionMs = savedPositionMs,
                targetHeightPxOverride = step.targetHeightPx,
                preferProgressiveSafe = step.preferProgressiveSafe
            )
        }
    }

    private fun startBufferingWatchdog() {
        bufferingWatchdogJob?.cancel()
        bufferingWatchdogJob = viewModelScope.launch {
            delay(8_500L)
            val state = _playerState.value
            val song = state.currentSong ?: return@launch
            val player = _activePlayer.value
            if (player?.playbackState == Player.STATE_BUFFERING && !state.useWebFallback && !song.id.startsWith("local_")) {
                val now = System.currentTimeMillis()
                recentBufferingStallTimestamps.addLast(now)
                val stalledUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
                    ?: song.resolvedStreamUrl.orEmpty()
                val src = song.externalUrl ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
                MediaStreamResolver.reportPlaybackFailure(
                    failedStreamUrl = stalledUri,
                    sourceUrl = src,
                    videoIdHint = song.youtubeVideoId
                )
                val currentQuality = state.activeQualityOverride ?: _uiState.value.settings.preferredQuality
                val currentH = state.activeQualityHeightPx ?: state.actualPlayingHeightPx ?: currentQuality.maxHeightPx
                val savedPositionMs = captureCurrentPlaybackPositionMs(state)
                triggerSilentPlaybackRecovery(
                    song = song,
                    currentAttempt = state.retryAttempt,
                    currentQuality = currentQuality,
                    currentHeightPx = currentH,
                    availableQualityHeights = state.availableQualityHeights,
                    savedPositionMs = savedPositionMs
                )
            }
        }
    }

    /**
     * Proactively refreshes signed YouTube / remote stream URLs BEFORE their `expire=` timestamp lapses,
     * swapping the fresh stream seamlessly into ExoPlayer at the exact current millisecond without
     * cutting playback or showing any error.
     */
    private fun scheduleProactiveStreamRefresh(
        song: Song,
        activeStreamUrl: String,
        pairedAudioUrl: String?
    ) {
        preExpiryRefreshJob?.cancel()
        if (song.id.startsWith("local_") || AppCacheManager.isLocalMediaUri(activeStreamUrl)) return
        val expiryEpochMs = MediaStreamResolver.getEarliestExpiryEpochMs(activeStreamUrl, pairedAudioUrl)
            ?: return
        val delayMs = PlaybackBandwidthMonitor.computePreExpiryRefreshDelayMs(expiryEpochMs) ?: return

        preExpiryRefreshJob = viewModelScope.launch {
            delay(delayMs)
            val state = _playerState.value
            val activeSong = state.currentSong ?: return@launch
            if (activeSong.id != song.id) return@launch

            val sourceUrl = activeSong.externalUrl
                ?: if (activeSong.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${activeSong.youtubeVideoId}" else ""
            if (sourceUrl.isBlank() && activeSong.youtubeVideoId.isBlank()) return@launch

            val activeQuality = state.activeQualityOverride ?: _uiState.value.settings.preferredQuality
            val targetH = state.activeQualityHeightPx ?: state.actualPlayingHeightPx
            val refreshed = withContext(Dispatchers.IO) {
                MediaStreamResolver.invalidateCachedStream(sourceUrl, activeSong.youtubeVideoId)
                withTimeoutOrNull(8_500L) {
                    MediaStreamResolver.resolvePlayableStream(
                        sourceUrl = sourceUrl,
                        videoIdHint = activeSong.youtubeVideoId,
                        preferredQuality = activeQuality,
                        bypassCache = true,
                        verifyNetworkStream = true,
                        requireVideoTrack = activeSong.isShort || state.isVideoMode,
                        targetHeightPx = targetH
                    )
                }
            }
            val freshUrl = refreshed?.streamUrl?.takeIf {
                MediaStreamResolver.isDirectMediaUri(it) && !MediaStreamResolver.isStreamUrlExpired(it)
            } ?: return@launch

            if (_playerState.value.currentSong?.id != song.id) return@launch
            val player = _activePlayer.value ?: return@launch
            val exactPosMs = captureCurrentPlaybackPositionMs(_playerState.value)
            val wasPlaying = player.playWhenReady || player.isPlaying

            PlaybackHeaderRegistry.registerHeaders(freshUrl, refreshed.requestHeaders)
            refreshed.pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                PlaybackHeaderRegistry.registerHeaders(audioUrl, refreshed.requestHeaders)
            }
            PairedAudioRegistry.register(freshUrl, refreshed.pairedAudioUrl)

            val updatedSong = activeSong.copy(resolvedStreamUrl = freshUrl)
            val mediaItem = MediaSessionMetadataFactory.buildMediaItem(
                song = updatedSong,
                streamUri = freshUrl,
                isHls = MediaStreamResolver.isHlsStreamUrl(freshUrl),
                context = getApplication(),
                fallbackArtworkBytes = fallbackArtworkBytes
            )
            _playerState.update { it.copy(currentSong = updatedSong, playbackError = null) }
            player.setMediaItem(mediaItem, exactPosMs)
            player.prepare()
            player.playWhenReady = wasPlaying
            if (wasPlaying) player.play()

            // Chain the next proactive refresh for the newly minted stream URL
            scheduleProactiveStreamRefresh(updatedSong, freshUrl, refreshed.pairedAudioUrl)
        }
    }

    /**
     * Background quality catalog enrichment: automatically discovers all real available qualities
     * (144p - 240p - 360p - 480p - 720p - 1080p - 1440p - 2160p) as soon as a video starts playing
     * and adds them directly into the player's quality list without delaying playback startup.
     */
    private fun enrichAvailableQualitiesInBackground(song: Song, forceRefresh: Boolean = false) {
        val ytId = song.youtubeVideoId.trim().ifBlank {
            MediaStreamResolver.extractYouTubeId(song.externalUrl.orEmpty())
        }
        if (ytId.isBlank() || song.id.startsWith("local_") || RahmaCatalog.isLocalMediaSong(song)) return
        if (!forceRefresh && qualityCatalogEnrichmentJob?.isActive == true && _playerState.value.currentSong?.id == song.id) {
            return
        }
        qualityCatalogEnrichmentJob?.cancel()
        qualityCatalogEnrichmentJob = viewModelScope.launch {
            if (_playerState.value.currentSong?.id == song.id) {
                _playerState.update { it.copy(isDiscoveringQualities = true) }
            }
            try {
                val sourceUrl = song.externalUrl?.takeIf { it.isNotBlank() }
                    ?: "https://www.youtube.com/watch?v=$ytId"
                val fullHeights = withContext(Dispatchers.IO) {
                    MediaStreamResolver.fetchFullAvailableQualities(
                        sourceUrl = sourceUrl,
                        videoIdHint = ytId,
                        forceRefresh = forceRefresh
                    )
                }
                if (fullHeights.isNotEmpty() && _playerState.value.currentSong?.id == song.id) {
                    _playerState.update { st ->
                        val merged = (st.availableQualityHeights + fullHeights)
                            .filter { it >= 144 }
                            .distinct()
                            .sortedDescending()
                        st.copy(
                            availableQualityHeights = merged,
                            isDiscoveringQualities = false
                        )
                    }
                }
            } finally {
                if (_playerState.value.currentSong?.id == song.id) {
                    _playerState.update { it.copy(isDiscoveringQualities = false) }
                }
            }
        }
    }

    /**
     * Triggered when the user opens the Quality selector while playing a video: ensures all real
     * available qualities for the active video are discovered and populated in the quality list.
     */
    fun refreshAvailableQualitiesForCurrentSong() {
        val state = _playerState.value
        val activeSong = state.currentSong ?: return
        val isLocal = activeSong.id.startsWith("local_") ||
            RahmaCatalog.isLocalMediaSong(activeSong) ||
            AppCacheManager.isLocalMediaUri(activeSong.localFilePath)
        if (isLocal) return
        if (state.availableQualityHeights.size < 6) {
            enrichAvailableQualitiesInBackground(
                song = activeSong,
                forceRefresh = state.availableQualityHeights.size < 4
            )
        }
    }

    private fun isAutoNetworkQualityActive(state: PlayerUiState = _playerState.value): Boolean {
        val effectiveQuality = state.activeQualityOverride ?: _uiState.value.settings.preferredQuality
        return effectiveQuality == PreferredQuality.AUTO && state.activeQualityHeightPx == null
    }

    /**
     * Monitors real-time ExoPlayer bandwidth + rebuffering stalls ONLY when "تلقائي حسب الشبكة" is active.
     * Fixed qualities (144p..1080p) stay strictly locked and never auto-change.
     */
    private fun startAdaptiveQualityMonitor() {
        adaptiveQualityMonitorJob?.cancel()
        adaptiveQualityMonitorJob = viewModelScope.launch {
            while (isActive) {
                delay(3_000L)
                val state = _playerState.value
                val song = state.currentSong ?: break
                if (song.id.startsWith("local_") || RahmaCatalog.isLocalMediaSong(song)) break
                if (!isAutoNetworkQualityActive(state)) continue
                val player = _activePlayer.value ?: continue
                if (!player.playWhenReady && !player.isPlaying) continue

                val now = System.currentTimeMillis()
                // Detect prolonged buffering stall (> 3.2s) and record it
                if (player.playbackState == Player.STATE_BUFFERING && bufferingStartedAtMs > 0L) {
                    if (now - bufferingStartedAtMs >= 3_200L) {
                        recentBufferingStallTimestamps.addLast(now)
                        bufferingStartedAtMs = now
                        playbackStableSinceMs = now
                    }
                }
                while (recentBufferingStallTimestamps.isNotEmpty() &&
                    now - recentBufferingStallTimestamps.first() > 30_000L
                ) {
                    recentBufferingStallTimestamps.removeFirst()
                }

                val available = state.availableQualityHeights
                if (available.size < 2) continue

                val currentH = state.actualPlayingHeightPx
                    ?: state.activeQualityHeightPx
                    ?: MediaStreamResolver.selectLowestAvailableHeight(available)
                    ?: (state.activeQualityOverride ?: _uiState.value.settings.preferredQuality).maxHeightPx
                val estimatedBps = PlaybackBandwidthMonitor.getCurrentEstimatedBitrateBps(getApplication())
                val stableMs = if (playbackStableSinceMs > 0L && player.playbackState == Player.STATE_READY) {
                    (now - playbackStableSinceMs).coerceAtLeast(0L)
                } else 0L
                val fastInitialRamp = currentH <= 360
                val nextTargetH = PlaybackBandwidthMonitor.evaluateAdaptiveQualityTarget(
                    currentHeightPx = currentH,
                    preferredCeilingHeightPx = adaptiveUserCeilingHeightPx,
                    availableHeights = available,
                    estimatedBitrateBps = estimatedBps,
                    recentStallCount = recentBufferingStallTimestamps.size,
                    stableDurationMs = stableMs,
                    currentTimeMs = now,
                    lastSwitchTimeMs = lastAdaptiveQualitySwitchMs,
                    upscaleCooldownMs = if (fastInitialRamp) 5_000L else 15_000L,
                    minStableBeforeUpscaleMs = if (fastInitialRamp) 4_500L else 15_000L,
                    isAutoNetworkMode = true
                )
                if (nextTargetH != null && nextTargetH != currentH) {
                    lastAdaptiveQualitySwitchMs = now
                    if (nextTargetH < currentH) {
                        recentBufferingStallTimestamps.clear()
                    }
                    applySeamlessAdaptiveQualitySwitch(song, nextTargetH)
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun applySeamlessAdaptiveQualitySwitch(song: Song, targetHeightPx: Int) {
        if (!isAutoNetworkQualityActive(_playerState.value)) return
        val player = _activePlayer.value ?: return
        if (_playerState.value.currentSong?.id != song.id) return
        autoLowestStartPendingForSongId = null
        val mappedQuality = preferredQualityForHeight(targetHeightPx)
        val activeUri = player.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
        val isHlsActive = activeUri.isNotBlank() && MediaStreamResolver.isHlsStreamUrl(activeUri)

        _playerState.update {
            it.copy(
                activeQualityOverride = PreferredQuality.AUTO,
                activeQualityHeightPx = null,
                actualPlayingHeightPx = targetHeightPx,
                playbackError = null
            )
        }
        applyQualityTrackParameters(mappedQuality, targetHeightPx)
        if (isHlsActive) {
            playbackStableSinceMs = System.currentTimeMillis()
            return
        }

        val sourceUrl = song.externalUrl
            ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
        if (sourceUrl.isBlank() && song.youtubeVideoId.isBlank()) return

        val resolved = withContext(Dispatchers.IO) {
            withTimeoutOrNull(4_500L) {
                MediaStreamResolver.resolvePlayableStream(
                    sourceUrl = sourceUrl,
                    videoIdHint = song.youtubeVideoId,
                    preferredQuality = mappedQuality,
                    bypassCache = false,
                    verifyNetworkStream = false,
                    requireVideoTrack = song.isShort || _playerState.value.isVideoMode,
                    targetHeightPx = targetHeightPx
                )
            }
        } ?: return

        val nextUrl = resolved.streamUrl?.takeIf {
            MediaStreamResolver.isDirectMediaUri(it) && !MediaStreamResolver.isStreamUrlExpired(it)
        } ?: return
        if (_playerState.value.currentSong?.id != song.id) return
        if (nextUrl == _playerState.value.currentSong?.resolvedStreamUrl) return

        val livePosBeforeWarm = captureCurrentPlaybackPositionMs(_playerState.value)
        val liveDurMs = player.duration.takeIf { it > 0L && it != C.TIME_UNSET }
            ?: (_playerState.value.durationSeconds.toLong() * 1000L)
        PlaybackHeaderRegistry.registerHeaders(nextUrl, resolved.requestHeaders)
        resolved.pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
            PlaybackHeaderRegistry.registerHeaders(audioUrl, resolved.requestHeaders)
        }
        PairedAudioRegistry.register(nextUrl, resolved.pairedAudioUrl)

        var adaptivePlayUri = nextUrl
        val adaptiveMediaKey = song.youtubeVideoId.ifBlank { sourceUrl.ifBlank { song.id } }
        val adaptiveCacheHeight = resolved.actualHeightPx.takeIf { it >= 144 } ?: targetHeightPx
        if (SessionVideoCacheManager.isCacheableDirectStream(nextUrl)) {
            SessionVideoCacheManager.registerStreamQualityKey(nextUrl, adaptiveMediaKey, adaptiveCacheHeight, isAudio = false)
            SessionVideoCacheManager.registerStreamQualityKey(resolved.pairedAudioUrl, adaptiveMediaKey, adaptiveCacheHeight, isAudio = true)
            val fastCached = SessionVideoCacheManager.startRollingWindowSessionCache(
                context = getApplication(),
                mediaKey = adaptiveMediaKey,
                qualityHeightPx = adaptiveCacheHeight,
                streamUrl = nextUrl,
                pairedAudioUrl = resolved.pairedAudioUrl,
                requestHeaders = resolved.requestHeaders,
                startPositionMs = livePosBeforeWarm,
                durationMs = liveDurMs,
                aheadWindowMs = SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS,
                fastWaitMs = 0L,
                requestedQualityHeightPx = targetHeightPx,
                prioritizeForFastStart = true,
                deferWriterUntilPlaybackReady = false,
                allowHotSwapFullDownload = false
            )
            if (fastCached != null) {
                adaptivePlayUri = fastCached.videoUri
                PairedAudioRegistry.register(fastCached.videoUri, fastCached.pairedAudioUri)
            }
        }
        if (_playerState.value.currentSong?.id != song.id) return

        val exactPosMs = captureCurrentPlaybackPositionMs(_playerState.value)
        val wasPlaying = player.playWhenReady || player.isPlaying
        val updatedSong = song.copy(resolvedStreamUrl = adaptivePlayUri)
        val mediaItem = MediaSessionMetadataFactory.buildMediaItem(
            song = updatedSong,
            streamUri = adaptivePlayUri,
            isHls = !AppCacheManager.isLocalMediaUri(adaptivePlayUri) && MediaStreamResolver.isHlsStreamUrl(adaptivePlayUri),
            context = getApplication(),
            fallbackArtworkBytes = fallbackArtworkBytes
        )
        isSilentQualityTransitionActive = true
        silentQualityTransitionUntilMs = System.currentTimeMillis() + 2_200L
        _playerState.update {
            it.copy(
                currentSong = updatedSong,
                actualPlayingHeightPx = adaptiveCacheHeight,
                isBuffering = false,
                playbackError = null
            )
        }
        player.setMediaItem(mediaItem, exactPosMs)
        player.prepare()
        player.playWhenReady = wasPlaying
        if (wasPlaying) player.play()
        playbackStableSinceMs = System.currentTimeMillis()
        if (!AppCacheManager.isLocalMediaUri(adaptivePlayUri)) {
            scheduleProactiveStreamRefresh(updatedSong, adaptivePlayUri, resolved.pairedAudioUrl)
        }
    }

    private fun startPositionSyncLoop() {
        positionSyncJob?.cancel()
        var persistTick = 0
        var lastTickSongId: String? = null
        positionSyncJob = viewModelScope.launch {
            while (isActive) {
                val player = _activePlayer.value
                val activeNow = player != null && (
                    player.isPlaying ||
                        player.playbackState == Player.STATE_BUFFERING ||
                        player.playbackState == Player.STATE_READY
                    )
                delay(if (activeNow) 350L else 1_000L)
                val currentPlayer = _activePlayer.value
                stopDetachedPlayers()
                if (_playerState.value.currentSong == null &&
                    !pendingOpenNowPlayingFromNotification &&
                    currentPlayer != null &&
                    (currentPlayer.isPlaying || currentPlayer.playWhenReady)
                ) {
                    // Hard safety invariant: stop any orphan playback when no player UI is mounted
                    runCatching {
                        currentPlayer.playWhenReady = false
                        currentPlayer.pause()
                        currentPlayer.stop()
                        currentPlayer.clearMediaItems()
                    }
                    continue
                }
                if (currentPlayer != null && (
                        currentPlayer.isPlaying ||
                            currentPlayer.playbackState == Player.STATE_READY ||
                            currentPlayer.playbackState == Player.STATE_BUFFERING
                        )
                ) {
                    val curState = _playerState.value
                    val curProgress = _playbackProgressState.value
                    val activeSong = curState.currentSong
                    if (activeSong?.id != lastTickSongId) {
                        persistTick = 0
                        lastTickSongId = activeSong?.id
                    }
                    val rawPosMs = currentPlayer.currentPosition.coerceAtLeast(0L)
                    val awaitingPendingResumeSeek = activeSong != null &&
                        pendingResumeSeekSongId == activeSong.id &&
                        pendingResumeSeekTargetMs > 0L &&
                        rawPosMs + 1_500L < pendingResumeSeekTargetMs
                    val effectiveRawPosMs = if (awaitingPendingResumeSeek) {
                        pendingResumeSeekTargetMs
                    } else {
                        rawPosMs
                    }
                    if (effectiveRawPosMs > 0L) {
                        lastKnownPlaybackPositionMs = effectiveRawPosMs
                    }
                    val posSec = (effectiveRawPosMs / 1000L).toInt().coerceAtLeast(0)
                    val baseDurSec = maxOf(
                        curProgress.durationSeconds,
                        curState.durationSeconds,
                        curState.currentSong?.durationSeconds ?: 0
                    )
                    val durMs = if (currentPlayer.duration > 0L && currentPlayer.duration != C.TIME_UNSET) {
                        currentPlayer.duration
                    } else {
                        baseDurSec.toLong() * 1000L
                    }
                    val durSec = (durMs / 1000L).toInt().coerceAtLeast(baseDurSec)
                    val activeMediaKey = activeSong?.let { s ->
                        s.youtubeVideoId.ifBlank { s.externalUrl?.takeIf { it.isNotBlank() } ?: s.id }
                    }.orEmpty()
                    val exoBufferedMs = currentPlayer.bufferedPosition.coerceAtLeast(rawPosMs)
                    if (activeMediaKey.isNotBlank()) {
                        SessionVideoCacheManager.updateRollingPlaybackPosition(
                            mediaKey = activeMediaKey,
                            currentPositionMs = rawPosMs,
                            durationMs = durMs,
                            exoBufferedPositionMs = exoBufferedMs
                        )
                    }
                    val activeUriNow = currentPlayer.currentMediaItem?.localConfiguration?.uri?.toString()
                        ?: activeSong?.resolvedStreamUrl.orEmpty()
                    val isLocalOrCachedNow = AppCacheManager.isLocalMediaUri(activeUriNow) ||
                        (activeSong != null && RahmaCatalog.isLocalMediaSong(activeSong))
                    val rollingSnapshot = SessionVideoCacheManager.rollingCacheState.value
                    val effectiveBufferedFraction = SessionVideoCacheManager.computeEffectiveBufferedFraction(
                        currentPositionMs = rawPosMs,
                        durationMs = durMs,
                        exoBufferedPositionMs = exoBufferedMs,
                        rollingState = rollingSnapshot,
                        expectedMediaKey = activeMediaKey.takeIf { it.isNotBlank() },
                        isLocalOrFullyCached = isLocalOrCachedNow
                    )
                    val bufferedPosSec = if (durSec > 0) {
                        (effectiveBufferedFraction * durSec).toInt().coerceIn(posSec, durSec)
                    } else {
                        (exoBufferedMs / 1000L).toInt().coerceAtLeast(posSec)
                    }
                    val targetAheadMs = if (durMs > 0L) {
                        (rawPosMs + SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS).coerceAtMost(durMs)
                    } else {
                        rawPosMs + SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS
                    }
                    val cachingAheadNow = !isLocalOrCachedNow && (
                        rollingSnapshot?.takeIf { it.mediaKey == activeMediaKey }?.isActivelyCaching == true ||
                            (durMs > 0L && effectiveBufferedFraction < 0.995f && exoBufferedMs + 1_500L < targetAheadMs)
                        )

                    // Enforce active A-B segment repeat cleanly across normal, PiP, Car Mode, and background playback
                    val abStart = curState.abLoopStartMs
                    val abEnd = curState.abLoopEndMs
                    if (abStart != null && abEnd != null && abEnd > abStart && rawPosMs >= abEnd) {
                        runCatching { currentPlayer.seekTo(abStart) }
                    }

                    // Update ONLY the isolated progress flow so continuous ticks never recompose the entire app tree
                    val fractionChanged = kotlin.math.abs(effectiveBufferedFraction - curProgress.bufferedFraction) >= 0.01f
                    if (posSec != curProgress.currentPositionSeconds ||
                        durSec != curProgress.durationSeconds ||
                        bufferedPosSec != curProgress.bufferedPositionSeconds ||
                        fractionChanged ||
                        cachingAheadNow != curProgress.isCachingPlaybackAhead
                    ) {
                        _playbackProgressState.value = PlaybackProgressUiState(
                            currentPositionSeconds = posSec,
                            durationSeconds = durSec,
                            bufferedPositionSeconds = bufferedPosSec,
                            bufferedFraction = effectiveBufferedFraction,
                            isCachingPlaybackAhead = cachingAheadNow
                        )
                    }
                    if (currentPlayer.isPlaying && !awaitingPendingResumeSeek) {
                        persistTick++
                        if (persistTick % 6 == 0 && posSec > 1) {
                            curState.currentSong?.let { song ->
                                val effectiveDur = durSec.coerceAtLeast(song.durationSeconds)
                                persistPlaybackPositionForSong(
                                    song = song,
                                    positionSeconds = posSec,
                                    durationSeconds = effectiveDur
                                )
                                settingsManager.saveLastPlayedSession(
                                    song = song,
                                    positionSeconds = if (settingsManager.isPlaybackNearCompletion(posSec, effectiveDur)) 0 else posSec,
                                    wasRunningBeforeExit = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun refreshChannelFeed(force: Boolean = true) = refreshChannelFeedWithSettings(overrideSettings = null, force = force)

    private fun refreshChannelFeedWithSettings(
        overrideSettings: AppSettings?,
        force: Boolean = true,
        replaceCache: Boolean = false
    ) {
        val onlineNow = isInternetAvailable()
        updateOfflineStatus(!onlineNow)
        if (!onlineNow) {
            _uiState.update { it.copy(isLoadingFeed = false) }
            if (force) {
                showSnackbar("لا يوجد اتصال بالإنترنت حالياً")
            }
            return
        }
        val activeSettings = overrideSettings ?: settingsManager.settings.value
        val signature = "${activeSettings.activeArtistMode.name}|${activeSettings.rahmaRiadModeEnabled}|${activeSettings.basimKarbalaiModeEnabled}|${activeSettings.defaultHomeContent.name}|${activeSettings.customHomeContentQuery.trim()}|${activeSettings.configFor(LinkSourceType.YOUTUBE).customUrl}"
        val now = System.currentTimeMillis()
        if (!force &&
            lastFeedFetchAtMs > 0L &&
            (now - lastFeedFetchAtMs) < 5 * 60_000L &&
            lastFeedSettingsSignature == signature &&
            _uiState.value.allSongs.isNotEmpty()
        ) {
            _uiState.update { it.copy(isLoadingFeed = false) }
            return
        }

        if (force) {
            sessionRetainedDislikedIds.clear()
            clearPinnedHomeOrder()
        }
        endlessCategoryPageIndex = 0
        prefetchNextPageJob?.cancel()
        feedSyncJob?.cancel()
        feedSyncJob = viewModelScope.launch {
            val startedAtMs = System.currentTimeMillis()
            _uiState.update { it.copy(isLoadingFeed = true) }
            try {
                val page = repository.syncOfficialChannelPage(
                    continuationToken = null,
                    settings = activeSettings,
                    replaceCache = replaceCache
                )
                nextChannelContinuationToken = page.nextContinuationToken ?: "ENDLESS_HOME:0"
                lastFeedFetchAtMs = System.currentTimeMillis()
                lastFeedSettingsSignature = signature
                _uiState.update {
                    it.copy(hasMoreChannelMedia = true)
                }
            } catch (e: Exception) {
                Log.w("MainViewModel", "Feed sync error: ${e.message}")
            } finally {
                if (_uiState.value.allSongs.isEmpty() && isInternetAvailable()) {
                    val elapsedMs = System.currentTimeMillis() - startedAtMs
                    val minHoldMs = 2_500L
                    if (elapsedMs < minHoldMs) {
                        delay(minHoldMs - elapsedMs)
                    }
                }
                _uiState.update { it.copy(isLoadingFeed = false) }
            }
        }
    }

    fun loadMoreChannelMedia() {
        val currentState = _uiState.value
        if (currentState.isLoadingMoreChannel) return
        loadMoreChannelJob?.cancel()
        loadMoreChannelJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreChannel = true) }
            try {
                val previousSongs = currentState.songs
                val existingKeys = previousSongs
                    .flatMap { listOfNotNull(it.youtubeVideoId.takeIf(String::isNotBlank), it.id.takeIf(String::isNotBlank)) }
                    .toHashSet()
                val excludedDislikedIds = effectiveExcludedDislikedIds(currentState.dislikedIds)
                val sig = homeFeedSignature(
                    category = currentState.selectedCategory,
                    query = currentState.searchQuery,
                    sortOption = currentState.sortOption,
                    sourceFilter = currentState.selectedHomeSourceFilter,
                    showShortClipsInHome = currentState.showShortClipsInHome,
                    settings = currentState.settings
                )

                if (currentState.searchQuery.isNotBlank() || currentState.selectedCategory != SongCategory.ALL) {
                    var freshAppended = emptyList<Song>()
                    val allFetchedRemote = mutableListOf<Song>()
                    for (attempt in 0..1) {
                        val pageIdx = endlessCategoryPageIndex
                        endlessCategoryPageIndex = pageIdx + 1
                        val extraSongs = repository.fetchEndlessCategoryOrSearchPage(
                            query = currentState.searchQuery,
                            category = currentState.selectedCategory,
                            pageIndex = pageIdx,
                            settings = currentState.settings
                        )
                        allFetchedRemote += extraSongs
                        val scopedExtra = RahmaCatalog.filterHomeShortClips(
                            songs = RahmaCatalog.filterByEnabledSources(extraSongs, currentState.settings),
                            includeShortClips = currentState.showShortClipsInHome || currentState.selectedCategory == SongCategory.REELS
                        )
                            .filterNot { s ->
                                excludedDislikedIds.contains(s.id) ||
                                    (s.youtubeVideoId.isNotBlank() && excludedDislikedIds.contains(s.youtubeVideoId))
                            }
                            .let { list ->
                                if (currentState.settings.basimKarbalaiModeEnabled) RahmaCatalog.filterForBasimMode(list) else list
                            }
                            .let { list ->
                                RahmaCatalog.filterBySourceType(list, currentState.selectedHomeSourceFilter, currentState.settings.customLinkDomains)
                            }
                        val nonDuplicates = scopedExtra.filter { s ->
                            !existingKeys.contains(s.id) &&
                                (s.youtubeVideoId.isBlank() || !existingKeys.contains(s.youtubeVideoId))
                        }.distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                        if (nonDuplicates.isNotEmpty()) {
                            freshAppended = nonDuplicates
                            break
                        }
                    }

                    val rankedNew = sortSongs(
                        songs = freshAppended,
                        sortOption = currentState.sortOption,
                        likedIds = currentState.likedIds,
                        prioritizeRahma = currentState.settings.rahmaRiadModeEnabled,
                        prioritizeBasim = currentState.settings.basimKarbalaiModeEnabled,
                        watchHistory = currentState.recentPlayed.map { it.song },
                        favoriteSongs = currentState.favoriteSongs,
                        dislikedKeywords = settingsManager.dislikedKeywords.value
                    )
                    _uiState.update { latest ->
                        val baseSongs = latest.songs
                        val curKeys = baseSongs
                            .flatMap { listOfNotNull(it.youtubeVideoId.takeIf(String::isNotBlank), it.id.takeIf(String::isNotBlank)) }
                            .toHashSet()
                        val appendTail = rankedNew.filter { s ->
                            !curKeys.contains(s.id) &&
                                (s.youtubeVideoId.isBlank() || !curKeys.contains(s.youtubeVideoId))
                        }
                        val combinedList = baseSongs + appendTail
                        pinnedHomeOrderIds = combinedList.map { it.id }
                        pinnedHomeSignature = sig
                        val mergedSmart = (latest.smartSearchResults + allFetchedRemote)
                            .distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                        latest.copy(
                            smartSearchResults = mergedSmart,
                            hasMoreChannelMedia = true,
                            songs = combinedList
                        )
                    }
                    if (freshAppended.isNotEmpty()) {
                        showSnackbar("تم عرض ${freshAppended.size} مقطع إضافي ✨")
                    }
                } else {
                    val includeShorts = currentState.showShortClipsInHome
                    var freshAppended = emptyList<Song>()
                    var token = nextChannelContinuationToken?.takeIf { it.isNotBlank() } ?: "ENDLESS_HOME:0"
                    for (attempt in 0..1) {
                        val page = repository.syncOfficialChannelPage(token, currentState.settings)
                        token = page.nextContinuationToken ?: "ENDLESS_HOME:${attempt + 1}"
                        val mappedSongs = page.items.map { OfficialChannelFeedService.cachedEntityToSong(it) }
                        val scopedPage = RahmaCatalog.filterHomeShortClips(
                            songs = RahmaCatalog.filterByEnabledSources(mappedSongs, currentState.settings),
                            includeShortClips = includeShorts
                        )
                            .filterNot { s ->
                                excludedDislikedIds.contains(s.id) ||
                                    (s.youtubeVideoId.isNotBlank() && excludedDislikedIds.contains(s.youtubeVideoId))
                            }
                            .let { list ->
                                if (currentState.settings.basimKarbalaiModeEnabled) RahmaCatalog.filterForBasimMode(list) else list
                            }
                            .let { list ->
                                RahmaCatalog.filterBySourceType(list, currentState.selectedHomeSourceFilter, currentState.settings.customLinkDomains)
                            }
                        val nonDuplicates = scopedPage.filter { s ->
                            !existingKeys.contains(s.id) &&
                                (s.youtubeVideoId.isBlank() || !existingKeys.contains(s.youtubeVideoId))
                        }.distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                        if (nonDuplicates.isNotEmpty()) {
                            freshAppended = nonDuplicates
                            break
                        }
                        if (!token.startsWith("ENDLESS_HOME:")) {
                            token = "ENDLESS_HOME:$attempt"
                        }
                    }
                    nextChannelContinuationToken = token
                    val rankedNew = sortSongs(
                        songs = freshAppended,
                        sortOption = currentState.sortOption,
                        likedIds = currentState.likedIds,
                        prioritizeRahma = currentState.settings.rahmaRiadModeEnabled,
                        prioritizeBasim = currentState.settings.basimKarbalaiModeEnabled,
                        watchHistory = currentState.recentPlayed.map { it.song },
                        favoriteSongs = currentState.favoriteSongs,
                        dislikedKeywords = settingsManager.dislikedKeywords.value
                    )
                    _uiState.update { latest ->
                        val baseSongs = latest.songs
                        val curKeys = baseSongs
                            .flatMap { listOfNotNull(it.youtubeVideoId.takeIf(String::isNotBlank), it.id.takeIf(String::isNotBlank)) }
                            .toHashSet()
                        val appendTail = rankedNew.filter { s ->
                            !curKeys.contains(s.id) &&
                                (s.youtubeVideoId.isBlank() || !curKeys.contains(s.youtubeVideoId))
                        }
                        val combinedList = baseSongs + appendTail
                        pinnedHomeOrderIds = combinedList.map { it.id }
                        pinnedHomeSignature = sig
                        latest.copy(
                            songs = combinedList,
                            hasMoreChannelMedia = true
                        )
                    }
                    if (freshAppended.isNotEmpty()) {
                        showSnackbar("تم تحميل ${freshAppended.size} مقطع إضافي في الأسفل ✨")
                    }
                }
            } catch (e: Exception) {
                Log.w("MainViewModel", "Load more error: ${e.message}")
            } finally {
                _uiState.update { it.copy(isLoadingMoreChannel = false) }
            }
        }
    }

    fun loadMoreShorts() {
        if (_uiState.value.isLoadingMoreShorts) return
        loadMoreShortsJob?.cancel()
        loadMoreShortsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreShorts = true) }
            try {
                val pageIdx = endlessShortsPageIndex
                endlessShortsPageIndex = pageIdx + 1
                repository.fetchEndlessShortsPage(pageIdx, _uiState.value.settings)
            } catch (e: Exception) {
                Log.w("MainViewModel", "Load more shorts error: ${e.message}")
            } finally {
                _uiState.update { it.copy(isLoadingMoreShorts = false) }
            }
        }
    }

    fun refreshShortsFeed(force: Boolean = true) {
        if (force) {
            endlessShortsPageIndex = 0
        }
        loadMoreShortsJob?.cancel()
        loadMoreShortsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreShorts = true) }
            try {
                repository.fetchEndlessShortsPage(0, _uiState.value.settings)
            } catch (e: Exception) {
                Log.w("MainViewModel", "Refresh shorts error: ${e.message}")
            } finally {
                _uiState.update { it.copy(isLoadingMoreShorts = false) }
            }
        }
        refreshChannelFeed(force = force)
    }

    fun setSortOption(option: SongSortOption) {
        clearPinnedHomeOrder()
        settingsManager.updateHomeSortOption(option)
        _uiState.update { current ->
            current.copy(
                sortOption = option,
                songs = applyFilterAndSearch(
                    allSongs = current.allSongs,
                    smartRemoteSongs = current.smartSearchResults,
                    category = current.selectedCategory,
                    query = current.searchQuery,
                    settings = current.settings,
                    sortOption = option,
                    showShortClipsInHome = current.showShortClipsInHome
                )
            )
        }
    }

    fun toggleShowShortClipsInHome() {
        clearPinnedHomeOrder()
        val nextShow = !_uiState.value.showShortClipsInHome
        settingsManager.updateHomeShowShortClips(nextShow)
        _uiState.update { current ->
            val nextFeatured = if (current.settings.basimKarbalaiModeEnabled) {
                emptyList()
            } else {
                RahmaCatalog.filterHomeShortClips(
                    RahmaCatalog.filterByEnabledSources(
                        current.allSongs.filter { it.isFeatured },
                        current.settings
                    ),
                    nextShow
                )
            }
            current.copy(
                showShortClipsInHome = nextShow,
                featuredSongs = nextFeatured,
                songs = applyFilterAndSearch(
                    allSongs = current.allSongs,
                    smartRemoteSongs = current.smartSearchResults,
                    category = current.selectedCategory,
                    query = current.searchQuery,
                    settings = current.settings,
                    sortOption = current.sortOption,
                    likedIds = current.likedIds,
                    sourceFilter = current.selectedHomeSourceFilter,
                    favoriteSongs = current.favoriteSongs,
                    recentPlayed = current.recentPlayed,
                    searchHistory = current.searchHistory,
                    dislikedIds = current.dislikedIds,
                    dislikedKeywords = settingsManager.dislikedKeywords.value,
                    showShortClipsInHome = nextShow
                )
            )
        }
    }

    fun selectHomeSourceFilter(sourceType: LinkSourceType?) {
        clearPinnedHomeOrder()
        _uiState.update { current ->
            current.copy(
                selectedHomeSourceFilter = sourceType,
                songs = applyFilterAndSearch(
                    allSongs = current.allSongs,
                    smartRemoteSongs = current.smartSearchResults,
                    category = current.selectedCategory,
                    query = current.searchQuery,
                    settings = current.settings,
                    sortOption = current.sortOption,
                    likedIds = current.likedIds,
                    sourceFilter = sourceType,
                    showShortClipsInHome = current.showShortClipsInHome
                )
            )
        }
    }

    fun toggleDownloadsGridView() {
        settingsManager.updateDownloadsGridView(!_uiState.value.settings.isDownloadsGridView)
    }

    fun toggleHistoryGridView() {
        settingsManager.updateHistoryGridView(!_uiState.value.settings.isHistoryGridView)
    }

    private fun applyFilterAndSearch(
        allSongs: List<Song>,
        smartRemoteSongs: List<Song>,
        category: SongCategory,
        query: String,
        settings: AppSettings = _uiState.value.settings,
        sortOption: SongSortOption = _uiState.value.sortOption,
        likedIds: Set<String> = _uiState.value.likedIds,
        sourceFilter: LinkSourceType? = _uiState.value.selectedHomeSourceFilter,
        favoriteSongs: List<Song> = _uiState.value.favoriteSongs,
        recentPlayed: List<RecentPlayedItem> = _uiState.value.recentPlayed,
        searchHistory: List<String> = _uiState.value.searchHistory,
        dislikedIds: Set<String> = _uiState.value.dislikedIds,
        dislikedKeywords: List<String> = settingsManager.dislikedKeywords.value,
        showShortClipsInHome: Boolean = _uiState.value.showShortClipsInHome,
        forSearch: Boolean = false
    ): List<Song> {
        if (settings.basimKarbalaiModeEnabled && RahmaCatalog.isSongSearchQuery(query)) {
            return emptyList()
        }
        val includeShorts = showShortClipsInHome || category == SongCategory.REELS
        val excludedDislikedIds = effectiveExcludedDislikedIds(dislikedIds)
        val catFiltered = RahmaCatalog.filterByCategory(allSongs, category)
        val scopedLocal = RahmaCatalog.filterHomeShortClips(
            songs = RahmaCatalog.filterByEnabledSources(catFiltered, settings, forSearch = forSearch),
            includeShortClips = includeShorts
        )
            .filterNot { s -> excludedDislikedIds.contains(s.id) || (s.youtubeVideoId.isNotBlank() && excludedDislikedIds.contains(s.youtubeVideoId)) }
            .let { list ->
                if (settings.basimKarbalaiModeEnabled) {
                    RahmaCatalog.filterForBasimMode(list)
                } else {
                    list
                }
            }
        val watchHistorySongs = recentPlayed.map { it.song }
        val isCategorySearchTag = query.isNotBlank() && (
            query.trim() == category.searchTagQuery(false, false) ||
                query.trim() == category.searchTagQuery(true, false) ||
                query.trim() == category.searchTagQuery(false, true) ||
                BasimSuggestionTopic.entries.any { it.searchQuery == query.trim() }
            )
        val searched = when {
            query.isBlank() -> RahmaCatalog.applyPersonalizedRanking(
                songs = scopedLocal,
                watchHistory = watchHistorySongs,
                favoriteSongs = favoriteSongs,
                searchHistory = searchHistory,
                dislikedIds = excludedDislikedIds,
                dislikedKeywords = dislikedKeywords,
                prioritizeRahmaRiad = settings.rahmaRiadModeEnabled,
                prioritizeBasim = settings.basimKarbalaiModeEnabled
            )
            isCategorySearchTag -> {
                val remoteFiltered = RahmaCatalog.filterHomeShortClips(
                    songs = RahmaCatalog.filterByEnabledSources(smartRemoteSongs, settings, forSearch = forSearch),
                    includeShortClips = includeShorts
                )
                    .filterNot { excludedDislikedIds.contains(it.id) || (it.youtubeVideoId.isNotBlank() && excludedDislikedIds.contains(it.youtubeVideoId)) }
                    .let { if (settings.basimKarbalaiModeEnabled) RahmaCatalog.filterForBasimMode(it) else it }
                RahmaCatalog.mergeCategoryTagSearch(
                    categoryLocalSongs = scopedLocal,
                    remoteSongs = remoteFiltered,
                    query = query,
                    prioritizeRahmaRiad = settings.rahmaRiadModeEnabled
                )
            }
            else -> {
                val remoteFiltered = if (category == SongCategory.ALL) {
                    RahmaCatalog.filterHomeShortClips(
                        songs = RahmaCatalog.filterByEnabledSources(smartRemoteSongs, settings, forSearch = forSearch),
                        includeShortClips = includeShorts
                    )
                        .filterNot { excludedDislikedIds.contains(it.id) || (it.youtubeVideoId.isNotBlank() && excludedDislikedIds.contains(it.youtubeVideoId)) }
                        .let { if (settings.basimKarbalaiModeEnabled) RahmaCatalog.filterForBasimMode(it) else it }
                } else {
                    emptyList()
                }
                RahmaCatalog.mergeAndRankSmartSearch(
                    localSongs = scopedLocal,
                    remoteSongs = remoteFiltered,
                    query = query,
                    prioritizeRahmaRiad = settings.rahmaRiadModeEnabled
                )
            }
        }
        val sourceScoped = RahmaCatalog.filterBySourceType(searched, sourceFilter, settings.customLinkDomains)
            .let { if (settings.basimKarbalaiModeEnabled) RahmaCatalog.filterForBasimMode(it) else it }
        return sortSongs(
            songs = sourceScoped,
            sortOption = sortOption,
            likedIds = likedIds,
            prioritizeRahma = settings.rahmaRiadModeEnabled,
            prioritizeBasim = settings.basimKarbalaiModeEnabled,
            watchHistory = watchHistorySongs,
            favoriteSongs = favoriteSongs,
            dislikedKeywords = dislikedKeywords
        )
    }

    private fun sortSongs(
        songs: List<Song>,
        sortOption: SongSortOption,
        likedIds: Set<String>,
        prioritizeRahma: Boolean = false,
        prioritizeBasim: Boolean = false,
        watchHistory: List<Song> = emptyList(),
        favoriteSongs: List<Song> = emptyList(),
        dislikedKeywords: List<String> = emptyList()
    ): List<Song> {
        if (songs.size <= 1) return songs
        val positiveKw = (favoriteSongs.take(40) + watchHistory.take(25))
            .flatMap { RahmaCatalog.extractTopicKeywords(it.arabicTitle, it.title, it.sourcePlatform) }
            .groupingBy { it }.eachCount()
        val badKw = dislikedKeywords.map { RahmaCatalog.normalizeArabic(it) }.filter { it.length >= 3 }.toSet()
        val recentPlayedIds = watchHistory.take(8).mapTo(HashSet()) { it.id }
        val favoriteIdSet = favoriteSongs.mapTo(HashSet()) { it.id }

        fun personalAdjustment(song: Song): Long {
            val kws = RahmaCatalog.extractTopicKeywords(song.arabicTitle, song.title, song.sourcePlatform)
            var bonus = 0L
            if (prioritizeBasim) {
                bonus += when {
                    RahmaCatalog.isOfficialBasimChannel(song) -> 2_000_000L
                    RahmaCatalog.isBasimRelatedSong(song) -> 900_000L
                    else -> 0L
                }
            } else if (prioritizeRahma) {
                bonus += when {
                    RahmaCatalog.isOfficialRahmaChannel(song) -> 1_000_000L
                    RahmaCatalog.isRahmaRelatedSong(song) -> 300_000L
                    else -> 0L
                }
            }
            kws.forEach { kw ->
                val hit = positiveKw[kw] ?: 0
                if (hit > 0) bonus += (hit * 150_000L).coerceAtMost(600_000L)
                if (kw in badKw) bonus -= 5_000_000L
            }
            return bonus
        }

        val subscribedChannelIds = _uiState.value.subscribedChannels.map { it.channelId }.filter { it.isNotBlank() }.toSet()
        val subscribedHandles = _uiState.value.subscribedChannels.map { it.handle.trim().lowercase() }.filter { it.isNotBlank() }.toSet()

        fun generalTrendingAndInterestScore(song: Song): Long {
            val viewsScore = parseMetric(song.viewsCount).coerceAtMost(50_000_000L)
            val likesScore = (parseMetric(song.likesCount) * 18L).coerceAtMost(20_000_000L)
            val subBonus = if (
                (song.channelId.isNotBlank() && song.channelId in subscribedChannelIds) ||
                (song.channelHandle.isNotBlank() && song.channelHandle.trim().lowercase() in subscribedHandles)
            ) 3_500_000L else 0L
            val recencyBonus = when {
                song.isNewRelease -> 900_000L
                song.publishDate.contains("ساعة") || song.publishDate.contains("دقيقة") -> 750_000L
                song.publishDate.contains("يوم") || song.publishDate.contains("أيام") -> 450_000L
                else -> 0L
            }
            val kws = RahmaCatalog.extractTopicKeywords(song.arabicTitle, song.title, song.sourcePlatform, song.description)
            var interestBonus = 0L
            kws.forEach { kw ->
                val hit = positiveKw[kw] ?: 0
                if (hit > 0) interestBonus += (hit * 2_200_000L).coerceAtMost(12_000_000L)
                if (kw in badKw) interestBonus -= 25_000_000L
            }
            val playedPenalty = if (song.id in recentPlayedIds) -1_200_000L else 0L
            val favBonus = if (song.id in favoriteIdSet) 800_000L else 0L
            return viewsScore + likesScore + subBonus + recencyBonus + interestBonus + favBonus + playedPenalty
        }

        return when (sortOption) {
            SongSortOption.DEFAULT -> if (!prioritizeRahma && !prioritizeBasim) {
                songs.map { it to generalTrendingAndInterestScore(it) }
                    .sortedByDescending { it.second }
                    .map { it.first }
            } else {
                songs
            }
            SongSortOption.LATEST -> RahmaCatalog.sortChannelVideos(songs, ChannelVideoSortMode.NEWEST)
            SongSortOption.OLDEST -> RahmaCatalog.sortChannelVideos(songs, ChannelVideoSortMode.OLDEST)
            SongSortOption.MOST_VIEWED -> songs.map { song ->
                song to (parseMetric(song.viewsCount) + personalAdjustment(song))
            }.sortedByDescending { it.second }.map { it.first }
            SongSortOption.MOST_LIKED -> songs.map { song ->
                song to ((if (likedIds.contains(song.id)) 10_000L else 0L) + parseMetric(song.likesCount) + personalAdjustment(song))
            }.sortedByDescending { it.second }.map { it.first }
        }
    }

    private fun sortChannelVideos(
        videos: List<Song>,
        mode: ChannelVideoSortMode
    ): List<Song> = RahmaCatalog.sortChannelVideos(videos, mode)

    private fun parseMetric(value: String): Long = RahmaCatalog.parseViewsMetric(value)

    private fun cancelBackgroundWorkForTab(departedTab: ScreenTab) {
        when (departedTab) {
            ScreenTab.HOME -> {
                feedSyncJob?.cancel()
                loadMoreChannelJob?.cancel()
                prefetchNextPageJob?.cancel()
                smartSearchJob?.cancel()
                groundedSearchJob?.cancel()
                AppCacheManager.cancelScopeWork("home")
                AppCacheManager.cancelScopeWork("home_stream")
                AppCacheManager.cancelScopeWork("home_thumbs")
                _uiState.update {
                    it.copy(
                        isLoadingFeed = false,
                        isLoadingMoreChannel = false,
                        isSearchingOnline = false
                    )
                }
            }
            ScreenTab.SHORTS -> {
                shortsSocialFetchJob?.cancel()
                loadMoreShortsJob?.cancel()
                AppCacheManager.cancelScopeWork("shorts")
                AppCacheManager.cancelScopeWork("shorts_warm")
                _uiState.update { it.copy(isLoadingMoreShorts = false) }
            }
            ScreenTab.LOCAL_FILES -> {
                localScanJob?.cancel()
                localThumbPreloadJob?.cancel()
                localRefreshJob?.cancel()
                AppCacheManager.cancelScopeWork("local")
                _uiState.update { it.copy(isScanningLocalFiles = false) }
            }
            ScreenTab.CHANNEL -> {
                channelFetchJob?.cancel()
                channelPlaylistJob?.cancel()
                channelPlaylistsLoadMoreJob?.cancel()
                channelPlaylistLoadMoreJob?.cancel()
                channelSortJob?.cancel()
                _uiState.update {
                    it.copy(
                        channelState = it.channelState.copy(
                            isLoadingChannel = false,
                            isLoadingMoreVideos = false,
                            isLoadingMoreReels = false,
                            isLoadingMorePlaylists = false,
                            isLoadingPlaylistVideos = false,
                            isLoadingMorePlaylistVideos = false
                        )
                    )
                }
            }
            else -> {}
        }
    }

    /**
     * Bottom navigation click handler:
     * - First press on an unselected tab switches cleanly without forcing a reload.
     * - Second press (re-tap on the already-active tab) refreshes that screen and scrolls to top.
     */
    fun onBottomNavTabSelected(targetTab: ScreenTab) {
        val ui = _uiState.value
        val hasActiveSearch = ui.isSearchResultsVisible || ui.isTopSearchExpanded || ui.searchQuery.isNotBlank()
        if (hasActiveSearch) {
            dismissSearchResults()
            if (targetTab == ScreenTab.HOME) {
                if (ui.currentTab != ScreenTab.HOME) {
                    selectTab(ScreenTab.HOME)
                }
                return
            }
            if (ui.currentTab != targetTab) {
                if (targetTab == ScreenTab.LOCAL_FILES) {
                    prepareLocalMediaTabAccess()
                }
                selectTab(targetTab)
            }
            return
        }
        val currentTab = ui.currentTab
        val isReTap = currentTab == targetTab
        if (targetTab == ScreenTab.SHORTS && ui.scopedLocalShortsFolderName != null) {
            clearScopedLocalShortsSession()
        }
        if (!isReTap) {
            if (targetTab == ScreenTab.LOCAL_FILES) {
                prepareLocalMediaTabAccess()
            }
            selectTab(targetTab)
            return
        }

        val nextSignalTick = maxOf(
            System.currentTimeMillis(),
            (_uiState.value.tabRefreshSignal?.second ?: 0L) + 1L
        )
        _uiState.update { it.copy(tabRefreshSignal = targetTab to nextSignalTick) }
        when (targetTab) {
            ScreenTab.HOME -> refreshChannelFeed(force = true)
            ScreenTab.SHORTS -> refreshShortsFeed(force = true)
            ScreenTab.LOCAL_FILES -> {
                prepareLocalMediaTabAccess()
                scanDeviceMedia(silent = false, force = true)
            }
            ScreenTab.DOWNLOADS -> refreshLibraryTab()
            else -> {}
        }
    }

    fun refreshLibraryTab() {
        viewModelScope.launch {
            val activeSettings = _uiState.value.settings
            if (activeSettings.downloadStorageLocation == DownloadStorageLocation.CUSTOM_FOLDER &&
                activeSettings.customDownloadTreeUri.isNotBlank()
            ) {
                repository.syncCustomDownloadFolderVideos(activeSettings.customDownloadTreeUri)
            }
            triggerDownloadedVideoRecognition(allowOnline = isInternetAvailable())
            val updatedSize = withContext(Dispatchers.IO) { repository.calculateDownloadsStorageFormatted() }
            _uiState.update { it.copy(downloadsStorageSizeFormatted = updatedSize) }
            derivedRecomputeTrigger.value = derivedRecomputeTrigger.value + 1L
            if (!youtubeAccessToken.isNullOrBlank()) {
                syncYouTubeAccountData(showToast = false)
            }
        }
    }

    fun selectTab(tab: ScreenTab) {
        val previousTab = _uiState.value.currentTab
        if (previousTab != tab) {
            cancelBackgroundWorkForTab(previousTab)
        }
        if (tab == ScreenTab.SHORTS) {
            // Keep main video player minimized and cleanly paused (also cancel pending stream starts so audio never leaks behind Shorts)
            pauseMainPlayerForShorts()
        }
        if (tab == ScreenTab.HOME || tab == ScreenTab.DOWNLOADS || tab == ScreenTab.LOCAL_FILES) {
            settingsManager.updateLastSelectedTabName(tab.name)
        }
        _uiState.update { current ->
            val nextStack = when {
                tab == ScreenTab.HOME -> emptyList()
                tab == current.currentTab -> current.tabBackStack
                else -> (current.tabBackStack + current.currentTab).takeLast(12)
            }
            current.copy(
                currentTab = tab,
                tabBackStack = nextStack,
                isSearchResultsVisible = false,
                isTopSearchExpanded = false,
                selectedLibraryTab = if (tab == ScreenTab.DOWNLOADS) current.selectedLibraryTab.coerceIn(0, 1) else current.selectedLibraryTab
            )
        }
        when (tab) {
            ScreenTab.HOME -> {
                if (pendingHomeRecompute) {
                    pendingHomeRecompute = false
                    derivedRecomputeTrigger.value = derivedRecomputeTrigger.value + 1L
                }
                if (lastFeedFetchAtMs == 0L && !_uiState.value.isOffline) {
                    refreshChannelFeed(force = false)
                }
            }
            ScreenTab.LOCAL_FILES -> {
                if (_uiState.value.settings.showLocalDeviceFiles) {
                    if (!localMediaObserversInitialized) {
                        localMediaObserversInitialized = true
                        registerLocalMediaObservers(_uiState.value.settings.grantedLocalFolderUris.toSet())
                    }
                    scanDeviceMedia(silent = true, force = false)
                }
            }
            ScreenTab.DOWNLOADS -> {
                val activeSettings = _uiState.value.settings
                if (activeSettings.downloadStorageLocation == DownloadStorageLocation.CUSTOM_FOLDER &&
                    activeSettings.customDownloadTreeUri.isNotBlank()
                ) {
                    viewModelScope.launch(vmExceptionHandler) {
                        repository.syncCustomDownloadFolderVideos(activeSettings.customDownloadTreeUri)
                        triggerDownloadedVideoRecognition(allowOnline = isInternetAvailable())
                    }
                } else {
                    triggerDownloadedVideoRecognition(allowOnline = isInternetAvailable())
                }
            }
            ScreenTab.SHORTS -> {
                if (pendingShortsRecompute) {
                    pendingShortsRecompute = false
                    derivedRecomputeTrigger.value = derivedRecomputeTrigger.value + 1L
                }
                if (_uiState.value.reels.isEmpty() && !_uiState.value.isOffline) {
                    refreshShortsFeed(force = false)
                }
            }
            else -> {}
        }
    }

    fun navigateBack() {
        if (_playerState.value.isExpanded) {
            setExpanded(false)
            return
        }
        val previousTab = _uiState.value.currentTab
        val restoreSearch = previousTab == ScreenTab.CHANNEL && reopenSearchOnChannelBack
        if (restoreSearch) {
            reopenSearchOnChannelBack = false
        }
        val nextTab = if (_uiState.value.tabBackStack.isNotEmpty()) {
            _uiState.value.tabBackStack.last()
        } else {
            if (previousTab == ScreenTab.ABOUT || previousTab == ScreenTab.ADDONS) ScreenTab.SETTINGS else ScreenTab.HOME
        }
        if (previousTab != nextTab) {
            cancelBackgroundWorkForTab(previousTab)
        }
        _uiState.update { current ->
            if (current.tabBackStack.isNotEmpty()) {
                val prev = current.tabBackStack.last()
                val rest = current.tabBackStack.dropLast(1)
                current.copy(
                    currentTab = prev,
                    tabBackStack = rest,
                    isSearchResultsVisible = restoreSearch
                )
            } else {
                val fallback = if (current.currentTab == ScreenTab.ABOUT || current.currentTab == ScreenTab.ADDONS) ScreenTab.SETTINGS else ScreenTab.HOME
                current.copy(
                    currentTab = fallback,
                    tabBackStack = emptyList(),
                    isSearchResultsVisible = restoreSearch
                )
            }
        }
    }

    fun setLibraryTab(tabIndex: Int) {
        val clamped = tabIndex.coerceIn(0, 1)
        settingsManager.updateSelectedLibraryTab(clamped)
        _uiState.update { it.copy(selectedLibraryTab = clamped) }
    }

    fun shouldOpenPortraitVideoInShorts(song: Song, source: PortraitVideoSource): Boolean {
        if (!song.isPortraitVideo && !RahmaCatalog.isShortClipSong(song)) return false
        val s = _uiState.value.settings
        if (!s.openPortraitVideosInShorts) return false
        return when (source) {
            PortraitVideoSource.LOCAL_FILES -> s.openPortraitInShortsLocalFiles
            PortraitVideoSource.HOME -> s.openPortraitInShortsHome
            PortraitVideoSource.LIBRARY -> s.openPortraitInShortsLibrary
        }
    }

    private fun clearScopedLocalShortsSession() {
        val current = _uiState.value
        if (current.scopedLocalShortsFolderName == null && current.scopedLocalShortsReels.isEmpty()) return
        val dislikedKw = settingsManager.dislikedKeywords.value
        val (restoredShorts, restoredHome) = buildScopedReels(
            rawReels = current.allRawReels,
            injectedReels = current.injectedShortReels,
            settings = current.settings,
            dislikedIds = current.dislikedIds,
            dislikedKeywords = dislikedKw,
            isOffline = current.isOffline,
            ignoreScopedLocalSession = true
        )
        _uiState.update {
            it.copy(
                scopedLocalShortsFolderName = null,
                scopedLocalShortsReels = emptyList(),
                reels = restoredShorts,
                homeReels = restoredHome
            )
        }
    }

    fun playSongOrPortraitShorts(
        song: Song,
        source: PortraitVideoSource,
        expandPlayer: Boolean = true,
        explicitQueue: List<Song>? = null,
        localFolderShortsScope: String? = null,
        scopedShortsList: List<Song>? = null,
        startPositionMs: Long = 0L
    ) {
        if (shouldOpenPortraitVideoInShorts(song, source)) {
            openShortInVerticalPlayer(
                song = song,
                startPositionMs = startPositionMs,
                localFolderScope = localFolderShortsScope,
                scopedShortsList = scopedShortsList
            )
        } else {
            val bypassPortrait = song.isPortraitVideo || RahmaCatalog.isShortClipSong(song)
            playSong(
                song = song,
                expandPlayer = expandPlayer,
                startPositionMs = startPositionMs,
                forceStandardPlayer = bypassPortrait,
                explicitQueue = explicitQueue
            )
        }
    }

    fun openShortInVerticalPlayer(
        song: Song,
        startPositionMs: Long = 0L,
        localFolderScope: String? = null,
        scopedShortsList: List<Song>? = null
    ) {
        pauseMainPlayerForShorts()
        val effectiveStartPositionMs = if (startPositionMs > 0L) {
            startPositionMs
        } else if (_uiState.value.settings.rememberPlaybackPosition) {
            val savedSec = getSavedPlaybackPositionSecondsForSong(song)
            if (savedSec >= 2) savedSec.toLong() * 1000L else 0L
        } else {
            0L
        }
        val appCtx = getApplication<Application>()
        val resolvedLocalDirect = resolveLocalPlayableUriForSong(song)
        val directUrl = resolvedLocalDirect
            ?: song.resolvedStreamUrl?.takeIf {
                MediaStreamResolver.isDirectMediaUri(it) || AppCacheManager.isLocalMediaUri(it)
            }
            ?: song.externalUrl?.takeIf {
                MediaStreamResolver.isDirectMediaUri(it) || AppCacheManager.isLocalMediaUri(it)
            }
            ?: song.localFilePath?.takeIf { it.isNotBlank() }?.let {
                com.example.data.DownloadFolderManager.toPlayableUriString(it)
            }
        val ytUrl = song.externalUrl?.takeIf { it.isNotBlank() }
            ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/shorts/${song.youtubeVideoId}" else directUrl.orEmpty()
        val isLocalDirectUrl = AppCacheManager.isLocalMediaUri(directUrl)
        val isLocalShortSong = song.id.startsWith("local_") ||
            song.channelId.startsWith("local_folder_") ||
            RahmaCatalog.isLocalMediaSong(song) ||
            (isLocalDirectUrl && song.youtubeVideoId.isBlank())

        fun songToReel(target: Song): RahmaReel {
            val targetLocalUri = resolveLocalPlayableUriForSong(target)
            val targetDirect = targetLocalUri
                ?: target.resolvedStreamUrl?.takeIf { MediaStreamResolver.isDirectMediaUri(it) || AppCacheManager.isLocalMediaUri(it) }
                ?: target.externalUrl?.takeIf { MediaStreamResolver.isDirectMediaUri(it) || AppCacheManager.isLocalMediaUri(it) }
            val targetSource = targetDirect ?: target.externalUrl?.takeIf { it.isNotBlank() }
                ?: if (target.youtubeVideoId.isNotBlank()) "https://www.youtube.com/shorts/${target.youtubeVideoId}" else ""
            return RahmaReel(
                id = target.id,
                title = target.arabicTitle.ifBlank { target.title },
                caption = target.description.ifBlank { target.arabicTitle },
                sourceUrl = targetSource,
                youtubeVideoId = target.youtubeVideoId,
                thumbnailUrl = RahmaCatalog.resolvedThumbnailUrl(target),
                channelAvatarUrl = target.channelAvatarUrl,
                resolvedStreamUrl = targetDirect,
                platformLabel = RahmaCatalog.displayChannelName(target),
                songTitle = target.arabicTitle.ifBlank { target.title },
                durationSeconds = target.durationSeconds,
                dateText = target.publishDate,
                isUserImported = target.isUserImported,
                tags = if (RahmaCatalog.isLocalMediaSong(target)) listOf("محلي", "شورتس") else listOf("يوتيوب", "شورتس"),
                channelHandle = target.channelHandle,
                channelId = target.channelId
            )
        }

        // Scoped local folder/channel Shorts or downloaded Reels session:
        // Show all short clips in that same folder/channel in exact sort order through to the end.
        if (isLocalShortSong || !scopedShortsList.isNullOrEmpty()) {
            val matchedLocalEntity = _uiState.value.localFiles.firstOrNull { file ->
                "local_${file.id}" == song.id ||
                    (directUrl != null && file.uriString == directUrl) ||
                    (!song.externalUrl.isNullOrBlank() && file.uriString == song.externalUrl)
            }
            val resolvedFolderName = localFolderScope?.trim()?.takeIf { it.isNotBlank() }
                ?: matchedLocalEntity?.folderName?.trim()?.takeIf { it.isNotBlank() }
                ?: song.channelId.removePrefix("local_folder_").trim().takeIf { it.isNotBlank() && it != song.channelId }
                ?: song.channelHandle.trim().takeIf { it.isNotBlank() }
                ?: song.sourcePlatform.trim().takeIf { it.isNotBlank() }
                ?: "المجلد المحلي"

            val orderedScopedReels: List<RahmaReel> = when {
                !scopedShortsList.isNullOrEmpty() -> {
                    val mapped = scopedShortsList.map(::songToReel).distinctBy { it.id }
                    if (mapped.any { it.id == song.id }) mapped else listOf(songToReel(song)) + mapped
                }
                else -> {
                    val stateSnap = _uiState.value
                    val recentPlayedMap = stateSnap.recentPlayed.associate { it.song.id to it.playedAt }
                    val sortedFolderFiles = LocalMediaScanner.filterAndSortLocalMedia(
                        items = stateSnap.localFiles.filter { file ->
                            LocalMediaScanner.resolveEntityMediaType(file) == "VIDEO" &&
                                file.folderName.trim().equals(resolvedFolderName, ignoreCase = true)
                        },
                        query = "",
                        typeFilter = LocalMediaType.ALL,
                        sortOption = stateSnap.settings.localMediaSortOption,
                        sortAscending = stateSnap.settings.localMediaSortAscending,
                        hideUnderOneMinute = stateSnap.settings.hideLocalVideosUnderOneMinute,
                        recentPlayedMap = recentPlayedMap
                    )
                    val portraitFolderFiles = sortedFolderFiles.filter { file ->
                        val isPortrait = file.heightPx > file.widthPx && file.widthPx > 0
                        isPortrait || "local_${file.id}" == song.id
                    }
                    val mappedReels = portraitFolderFiles.map { file ->
                        val localSong = localFileToSong(file)
                        songToReel(localSong)
                    }.distinctBy { it.id }
                    if (mappedReels.any { it.id == song.id }) {
                        mappedReels
                    } else {
                        listOf(songToReel(song)) + mappedReels
                    }
                }
            }

            _uiState.update { current ->
                val nextStack = if (current.currentTab == ScreenTab.SHORTS) current.tabBackStack else (current.tabBackStack + current.currentTab).takeLast(12)
                current.copy(
                    scopedLocalShortsFolderName = resolvedFolderName,
                    scopedLocalShortsReels = orderedScopedReels,
                    reels = orderedScopedReels,
                    targetReelId = song.id,
                    targetReelStartPositionMs = effectiveStartPositionMs.coerceAtLeast(0L),
                    currentTab = ScreenTab.SHORTS,
                    tabBackStack = nextStack,
                    isSearchResultsVisible = false,
                    isTopSearchExpanded = false
                )
            }
            return
        }

        val existingReel = _uiState.value.reels.find {
            it.id == song.id || (song.youtubeVideoId.isNotBlank() && it.youtubeVideoId == song.youtubeVideoId)
        }
        val reel = if (existingReel != null) {
            when {
                isLocalDirectUrl && !directUrl.isNullOrBlank() -> existingReel.copy(
                    resolvedStreamUrl = directUrl,
                    sourceUrl = directUrl
                )
                existingReel.resolvedStreamUrl.isNullOrBlank() && !directUrl.isNullOrBlank() -> {
                    existingReel.copy(resolvedStreamUrl = directUrl)
                }
                else -> existingReel
            }
        } else {
            RahmaReel(
                id = song.id,
                title = song.arabicTitle.ifBlank { song.title },
                caption = song.description.ifBlank { song.arabicTitle },
                sourceUrl = ytUrl,
                youtubeVideoId = song.youtubeVideoId,
                thumbnailUrl = RahmaCatalog.resolvedThumbnailUrl(song),
                channelAvatarUrl = song.channelAvatarUrl,
                resolvedStreamUrl = directUrl,
                platformLabel = RahmaCatalog.displayChannelName(song),
                songTitle = song.arabicTitle.ifBlank { song.title },
                durationSeconds = song.durationSeconds,
                dateText = song.publishDate,
                isUserImported = song.isUserImported,
                tags = listOf("يوتيوب", "شورتس"),
                channelHandle = song.channelHandle,
                channelId = song.channelId
            )
        }
        fun sameReel(a: RahmaReel, b: RahmaReel): Boolean =
            a.id == b.id || (b.youtubeVideoId.isNotBlank() && a.youtubeVideoId == b.youtubeVideoId)
        _uiState.update { current ->
            val updatedInjected = (listOf(reel) + current.injectedShortReels.filterNot { sameReel(it, reel) }).take(30)
            val baseReels = if (current.scopedLocalShortsFolderName != null) current.allRawReels else current.reels
            val updatedReels = listOf(reel) + baseReels.filterNot { sameReel(it, reel) }
            val nextStack = if (current.currentTab == ScreenTab.SHORTS) current.tabBackStack else (current.tabBackStack + current.currentTab).takeLast(12)
            current.copy(
                scopedLocalShortsFolderName = null,
                scopedLocalShortsReels = emptyList(),
                injectedShortReels = updatedInjected,
                reels = updatedReels,
                targetReelId = reel.id,
                targetReelStartPositionMs = effectiveStartPositionMs.coerceAtLeast(0L),
                currentTab = ScreenTab.SHORTS,
                tabBackStack = nextStack,
                isSearchResultsVisible = false,
                isTopSearchExpanded = false
            )
        }
    }

    fun openReelInVerticalPlayer(reel: RahmaReel) {
        pauseMainPlayerForShorts()
        fun sameReel(a: RahmaReel, b: RahmaReel): Boolean =
            a.id == b.id || (b.youtubeVideoId.isNotBlank() && a.youtubeVideoId == b.youtubeVideoId)
        _uiState.update { current ->
            val updatedInjected = (listOf(reel) + current.injectedShortReels.filterNot { sameReel(it, reel) }).take(30)
            val baseReels = if (current.scopedLocalShortsFolderName != null) current.allRawReels else current.reels
            val updatedReels = listOf(reel) + baseReels.filterNot { sameReel(it, reel) }
            val nextStack = if (current.currentTab == ScreenTab.SHORTS) current.tabBackStack else (current.tabBackStack + current.currentTab).takeLast(12)
            current.copy(
                scopedLocalShortsFolderName = null,
                scopedLocalShortsReels = emptyList(),
                injectedShortReels = updatedInjected,
                reels = updatedReels,
                targetReelId = reel.id,
                targetReelStartPositionMs = 0L,
                currentTab = ScreenTab.SHORTS,
                tabBackStack = nextStack,
                isSearchResultsVisible = false,
                isTopSearchExpanded = false
            )
        }
    }

    private fun buildScopedReels(
        rawReels: List<RahmaReel>,
        injectedReels: List<RahmaReel>,
        settings: AppSettings,
        dislikedIds: Set<String>,
        dislikedKeywords: List<String>,
        isOffline: Boolean = _uiState.value.isOffline,
        ignoreScopedLocalSession: Boolean = false
    ): Pair<List<RahmaReel>, List<RahmaReel>> {
        val excludedDislikedIds = effectiveExcludedDislikedIds(dislikedIds)
        val homeShelfReels = RahmaCatalog.filterReelsForHomeShelf(
            reels = rawReels,
            settings = settings,
            dislikedIds = excludedDislikedIds,
            dislikedKeywords = dislikedKeywords
        )
        if (!ignoreScopedLocalSession) {
            val activeScopedReels = _uiState.value.scopedLocalShortsReels
            if (_uiState.value.scopedLocalShortsFolderName != null && activeScopedReels.isNotEmpty()) {
                return activeScopedReels to homeShelfReels
            }
        }
        val shortsTabFiltered = RahmaCatalog.filterReelsForShortsTab(
            reels = rawReels,
            settings = settings,
            dislikedIds = excludedDislikedIds,
            dislikedKeywords = dislikedKeywords
        )
        val activeInjected = injectedReels.filter { reel ->
            val offlinePlayable = !isOffline ||
                reel.resolvedStreamUrl?.let { it.startsWith("file://") || it.startsWith("content://") } == true ||
                reel.sourceUrl.startsWith("file://") ||
                reel.sourceUrl.startsWith("content://")
            offlinePlayable && !excludedDislikedIds.contains(reel.id)
        }
        val injectedIds = activeInjected.mapTo(HashSet()) { it.id }
        val injectedYtIds = activeInjected.mapNotNullTo(HashSet()) { it.youtubeVideoId.takeIf(String::isNotBlank) }
        val remainingShorts = shortsTabFiltered.filterNot { reel ->
            reel.id in injectedIds || (reel.youtubeVideoId.isNotBlank() && reel.youtubeVideoId in injectedYtIds)
        }
        val shortsTabReels = activeInjected + remainingShorts
        return shortsTabReels to homeShelfReels
    }

    fun clearTargetReelId() {
        _uiState.update { it.copy(targetReelId = null, targetReelStartPositionMs = 0L) }
    }

    private fun prepareLocalMediaTabAccess() {
        settingsManager.setLocalAccessPromptSeen()
        if (!_uiState.value.settings.showLocalDeviceFiles) {
            settingsManager.updateShowLocalFiles(true)
        }
        _uiState.update { it.copy(showLocalAccessPrompt = false) }
        registerLocalMediaObservers(_uiState.value.settings.grantedLocalFolderUris.toSet())
    }

    fun openLocalMediaTab() {
        onBottomNavTabSelected(ScreenTab.LOCAL_FILES)
    }

    fun selectCategory(category: SongCategory) {
        clearPinnedHomeOrder()
        settingsManager.updateSelectedHomeCategory(category)
        val currentSettings = _uiState.value.settings
        val tagQuery = category.searchTagQuery(
            rahmaRiadPriority = currentSettings.rahmaRiadModeEnabled,
            basimKarbalaiPriority = currentSettings.basimKarbalaiModeEnabled
        )
        smartSearchJob?.cancel()
        if (tagQuery == null) {
            _uiState.update { current ->
                current.copy(
                    selectedCategory = category,
                    selectedBasimTopic = null,
                    searchQuery = "",
                    isSearchingOnline = false,
                    smartSearchResults = emptyList(),
                    songs = applyFilterAndSearch(current.allSongs, emptyList(), category, "", current.settings)
                )
            }
            return
        }

        val offlineNow = offlineStatusFlow.value || _uiState.value.isOffline
        _uiState.update { current ->
            current.copy(
                selectedCategory = category,
                selectedBasimTopic = null,
                searchQuery = tagQuery,
                isSearchingOnline = !offlineNow,
                smartSearchResults = emptyList(),
                songs = applyFilterAndSearch(current.allSongs, emptyList(), category, tagQuery, current.settings)
            )
        }
        if (!offlineNow) {
            smartSearchJob = viewModelScope.launch {
                executeSmartSearch(tagQuery)
            }
        }
    }

    fun selectBasimTopic(topic: BasimSuggestionTopic?) {
        clearPinnedHomeOrder()
        smartSearchJob?.cancel()
        if (topic == null) {
            _uiState.update { current ->
                current.copy(
                    selectedCategory = SongCategory.ALL,
                    selectedBasimTopic = null,
                    searchQuery = "",
                    isSearchingOnline = false,
                    smartSearchResults = emptyList(),
                    songs = applyFilterAndSearch(current.allSongs, emptyList(), SongCategory.ALL, "", current.settings)
                )
            }
            return
        }
        val topicQuery = topic.searchQuery
        val offlineNow = offlineStatusFlow.value || _uiState.value.isOffline
        _uiState.update { current ->
            current.copy(
                selectedCategory = SongCategory.ALL,
                selectedBasimTopic = topic,
                searchQuery = topicQuery,
                isSearchingOnline = !offlineNow,
                smartSearchResults = emptyList(),
                songs = applyFilterAndSearch(current.allSongs, emptyList(), SongCategory.ALL, topicQuery, current.settings)
            )
        }
        if (!offlineNow) {
            smartSearchJob = viewModelScope.launch {
                executeSmartSearch(topicQuery)
            }
        }
    }

    /**
     * Gives Search 100% priority over network & CPU by immediately cancelling competing background
     * prefetches, feed pagination, thumbnail warming, and social lookups.
     */
    private fun prioritizeSearchExecution() {
        prefetchNextPageJob?.cancel()
        upNextPreloadJob?.cancel()
        localThumbPreloadJob?.cancel()
        loadMoreChannelJob?.cancel()
        loadMoreShortsJob?.cancel()
        shortsSocialFetchJob?.cancel()
        groundedSearchJob?.cancel()
        AppCacheManager.cancelAllBackgroundPrefetches()
    }

    fun openTopSearch() {
        prioritizeSearchExecution()
        val currentQuery = _uiState.value.searchQuery
        _uiState.update { current ->
            current.copy(
                isTopSearchExpanded = true,
                searchSuggestions = buildInitialSearchSuggestions(
                    query = current.searchQuery,
                    history = current.searchHistory,
                    basimMode = current.settings.basimKarbalaiModeEnabled
                )
            )
        }
        refreshSearchSuggestions(currentQuery, debounceMs = 0L)
    }

    fun closeTopSearch() {
        searchSuggestionsJob?.cancel()
        _uiState.update { current ->
            current.copy(
                isTopSearchExpanded = false,
                searchSuggestions = emptyList()
            )
        }
    }

    fun dismissSearchResults() {
        clearPinnedHomeOrder()
        typedSearchJob?.cancel()
        searchLoadMoreJob?.cancel()
        searchSuggestionsJob?.cancel()
        reopenSearchOnChannelBack = false
        val snapshot = _uiState.value
        _uiState.update { current ->
            current.copy(
                isSearchResultsVisible = false,
                isTopSearchExpanded = false,
                isSearchingOnline = false,
                isLoadingMoreSearchResults = false,
                searchQuery = "",
                smartSearchResults = emptyList(),
                searchVideoResults = emptyList(),
                searchChannelResults = emptyList(),
                searchPlaylistResults = emptyList(),
                searchContinuationToken = null,
                searchSuggestions = emptyList()
            )
        }
        viewModelScope.launch(Dispatchers.Default) {
            val restored = applyFilterAndSearch(
                snapshot.allSongs,
                emptyList(),
                snapshot.selectedCategory,
                "",
                snapshot.settings
            )
            _uiState.update { latest ->
                if (latest.isSearchResultsVisible || latest.searchQuery.isNotBlank()) latest
                else latest.copy(songs = restored)
            }
        }
    }

    private fun buildInitialSearchSuggestions(
        query: String,
        history: List<String>,
        basimMode: Boolean
    ): List<SearchSuggestionItem> {
        val trimmed = query.trim()
        val safeHistory = if (basimMode) {
            history.filterNot { RahmaCatalog.isSongSearchQuery(it) }
        } else {
            history
        }
        val matchingHistory = if (trimmed.isBlank()) {
            safeHistory.take(4)
        } else {
            safeHistory.filter { it.contains(trimmed, ignoreCase = true) }.take(4)
        }
        return matchingHistory.map { SearchSuggestionItem(query = it, isFromHistory = true, isTrending = false) }
    }

    private fun refreshSearchSuggestions(query: String, debounceMs: Long = 160L) {
        searchSuggestionsJob?.cancel()
        searchSuggestionsJob = viewModelScope.launch(Dispatchers.IO) {
            if (debounceMs > 0L) delay(debounceMs)
            val currentState = _uiState.value
            if (!currentState.isTopSearchExpanded) return@launch
            val clean = query.trim()
            val basimMode = currentState.settings.basimKarbalaiModeEnabled
            val rahmaMode = currentState.settings.rahmaRiadModeEnabled
            val historyItems = buildInitialSearchSuggestions(clean, currentState.searchHistory, basimMode)
            val seen = historyItems.map { it.query.lowercase() }.toMutableSet()

            val remoteSuggestions = runCatching {
                withTimeoutOrNull(2_000L) {
                    if (clean.isBlank()) {
                        repository.fetchYouTubeTrendingSearches(basimMode = basimMode, rahmaMode = rahmaMode)
                    } else {
                        repository.fetchYouTubeAutocompleteSuggestions(clean, basimMode = basimMode)
                    }
                }.orEmpty()
            }.getOrDefault(emptyList())

            val remoteItems = remoteSuggestions
                .asSequence()
                .map { it.trim() }
                .filter { it.isNotBlank() && (!basimMode || !RahmaCatalog.isSongSearchQuery(it)) }
                .filter { seen.add(it.lowercase()) }
                .take(8)
                .map {
                    SearchSuggestionItem(
                        query = it,
                        isFromHistory = false,
                        isTrending = clean.isBlank()
                    )
                }
                .toList()

            val combined = historyItems + remoteItems
            _uiState.update { latest ->
                if (latest.searchQuery.trim() != clean || !latest.isTopSearchExpanded) latest
                else latest.copy(searchSuggestions = combined)
            }
        }
    }

    /**
     * Ultra-smooth zero-lag search input: updates text & local history suggestions immediately
     * without running heavy list filtering on the Main Thread while typing.
     */
    fun onSearchQueryChanged(query: String) {
        if (query.isBlank()) {
            clearPinnedHomeOrder()
            smartSearchJob?.cancel()
            groundedSearchJob?.cancel()
            val snapshot = _uiState.value
            val qTrim = snapshot.searchQuery.trim()
            val wasTagSearch = snapshot.selectedCategory != SongCategory.ALL &&
                (qTrim == snapshot.selectedCategory.searchTagQuery(false, false) ||
                    qTrim == snapshot.selectedCategory.searchTagQuery(true, false) ||
                    qTrim == snapshot.selectedCategory.searchTagQuery(false, true))
            val nextCategory = if (wasTagSearch) SongCategory.ALL else snapshot.selectedCategory
            _uiState.update { current ->
                current.copy(
                    selectedCategory = nextCategory,
                    selectedBasimTopic = null,
                    searchQuery = "",
                    isSearchingOnline = false,
                    smartSearchResults = emptyList(),
                    groundedSearchState = GroundedSearchUiState.Idle,
                    searchSuggestions = buildInitialSearchSuggestions("", current.searchHistory, current.settings.basimKarbalaiModeEnabled)
                )
            }
            if (!snapshot.isSearchResultsVisible) {
                viewModelScope.launch(Dispatchers.Default) {
                    val refreshed = applyFilterAndSearch(snapshot.allSongs, emptyList(), nextCategory, "", snapshot.settings)
                    _uiState.update { latest ->
                        if (latest.searchQuery.isNotBlank() || latest.isSearchResultsVisible) latest
                        else latest.copy(songs = refreshed)
                    }
                }
            }
            if (_uiState.value.isTopSearchExpanded) {
                refreshSearchSuggestions("", debounceMs = 100L)
            }
        } else {
            _uiState.update { current ->
                current.copy(
                    searchQuery = query,
                    selectedBasimTopic = if (query.trim() == current.selectedBasimTopic?.searchQuery) {
                        current.selectedBasimTopic
                    } else {
                        null
                    },
                    searchSuggestions = buildInitialSearchSuggestions(query, current.searchHistory, current.settings.basimKarbalaiModeEnabled)
                )
            }
            if (_uiState.value.isTopSearchExpanded) {
                refreshSearchSuggestions(query, debounceMs = 160L)
            }
        }
    }

    /**
     * Triggered when user submits a search query from the top bar, voice search, or suggestion dropdown.
     * Immediately prioritizes search, cancels background noise, and executes directly off the Main Thread.
     */
    fun triggerSmartSearch(query: String = _uiState.value.searchQuery) {
        clearPinnedHomeOrder()
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            val snapshot = _uiState.value
            _uiState.update { current ->
                current.copy(
                    selectedBasimTopic = null,
                    searchQuery = "",
                    isSearchingOnline = false,
                    smartSearchResults = emptyList()
                )
            }
            viewModelScope.launch(Dispatchers.Default) {
                val restored = applyFilterAndSearch(snapshot.allSongs, emptyList(), snapshot.selectedCategory, "", snapshot.settings)
                _uiState.update { latest ->
                    if (latest.searchQuery.isNotBlank()) latest else latest.copy(songs = restored)
                }
            }
            return
        }
        prioritizeSearchExecution()
        smartSearchJob?.cancel()
        typedSearchJob?.cancel()
        searchLoadMoreJob?.cancel()
        searchSuggestionsJob?.cancel()
        if (_uiState.value.settings.basimKarbalaiModeEnabled && RahmaCatalog.isSongSearchQuery(trimmed)) {
            _uiState.update {
                it.copy(
                    searchQuery = trimmed,
                    isTopSearchExpanded = false,
                    isSearchResultsVisible = true,
                    searchRefreshTick = it.searchRefreshTick + 1L,
                    selectedCategory = SongCategory.ALL,
                    selectedBasimTopic = null,
                    isSearchingOnline = false,
                    smartSearchResults = emptyList(),
                    searchVideoResults = emptyList(),
                    searchChannelResults = emptyList(),
                    searchPlaylistResults = emptyList(),
                    searchContinuationToken = null
                )
            }
            showSnackbar("في وضع باسم الكربلائي لا يُسمح بالبحث عن الأغاني أبداً")
            return
        }
        settingsManager.addSearchHistoryQuery(trimmed)
        val offlineNow = offlineStatusFlow.value || _uiState.value.isOffline
        val targetTypeNow = _uiState.value.searchTargetType
        val sortModeNow = _uiState.value.searchSortMode

        if (offlineNow) {
            val currentSnapshot = _uiState.value
            val offlineLocalMatches = if (targetTypeNow == YouTubeSearchTargetType.VIDEOS) {
                applyFilterAndSearch(
                    allSongs = currentSnapshot.allSongs,
                    smartRemoteSongs = emptyList(),
                    category = SongCategory.ALL,
                    query = trimmed,
                    settings = currentSnapshot.settings,
                    forSearch = true
                )
            } else emptyList()
            _uiState.update {
                it.copy(
                    searchQuery = trimmed,
                    isTopSearchExpanded = false,
                    isSearchResultsVisible = true,
                    searchRefreshTick = it.searchRefreshTick + 1L,
                    selectedCategory = SongCategory.ALL,
                    selectedBasimTopic = BasimSuggestionTopic.entries.find { topic -> topic.searchQuery == trimmed },
                    isSearchingOnline = false,
                    isLoadingMoreSearchResults = false,
                    searchContinuationToken = null,
                    searchSuggestions = emptyList(),
                    smartSearchResults = emptyList(),
                    searchVideoResults = offlineLocalMatches,
                    searchChannelResults = emptyList(),
                    searchPlaylistResults = emptyList()
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                searchQuery = trimmed,
                isTopSearchExpanded = false,
                isSearchResultsVisible = true,
                searchRefreshTick = it.searchRefreshTick + 1L,
                selectedCategory = SongCategory.ALL,
                selectedBasimTopic = BasimSuggestionTopic.entries.find { topic -> topic.searchQuery == trimmed },
                isSearchingOnline = true,
                isLoadingMoreSearchResults = false,
                searchContinuationToken = null,
                searchSuggestions = emptyList(),
                searchVideoResults = if (targetTypeNow == YouTubeSearchTargetType.VIDEOS) emptyList() else it.searchVideoResults,
                searchChannelResults = if (targetTypeNow == YouTubeSearchTargetType.CHANNELS) emptyList() else it.searchChannelResults,
                searchPlaylistResults = if (targetTypeNow == YouTubeSearchTargetType.PLAYLISTS) emptyList() else it.searchPlaylistResults
            )
        }
        typedSearchJob = viewModelScope.launch {
            executeTypedSearch(
                query = trimmed,
                targetType = targetTypeNow,
                sortMode = sortModeNow
            )
        }
    }

    fun setSearchTargetType(targetType: YouTubeSearchTargetType) {
        val current = _uiState.value
        if (current.searchTargetType == targetType) return
        prioritizeSearchExecution()
        typedSearchJob?.cancel()
        searchLoadMoreJob?.cancel()
        val q = current.searchQuery.trim()
        val offlineNow = offlineStatusFlow.value || current.isOffline
        if (offlineNow) {
            val offlineLocalMatches = if (q.isNotBlank() && targetType == YouTubeSearchTargetType.VIDEOS) {
                applyFilterAndSearch(
                    allSongs = current.allSongs,
                    smartRemoteSongs = emptyList(),
                    category = SongCategory.ALL,
                    query = q,
                    settings = current.settings,
                    forSearch = true
                )
            } else emptyList()
            _uiState.update {
                it.copy(
                    searchTargetType = targetType,
                    searchRefreshTick = it.searchRefreshTick + 1L,
                    searchContinuationToken = null,
                    isSearchingOnline = false,
                    isLoadingMoreSearchResults = false,
                    smartSearchResults = emptyList(),
                    searchVideoResults = offlineLocalMatches,
                    searchChannelResults = emptyList(),
                    searchPlaylistResults = emptyList()
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                searchTargetType = targetType,
                searchRefreshTick = it.searchRefreshTick + 1L,
                searchContinuationToken = null,
                isSearchingOnline = q.isNotBlank(),
                isLoadingMoreSearchResults = false
            )
        }
        if (q.isNotBlank()) {
            typedSearchJob = viewModelScope.launch {
                executeTypedSearch(q, targetType, _uiState.value.searchSortMode)
            }
        }
    }

    fun setSearchSortMode(sortMode: SearchResultSortMode) {
        val current = _uiState.value
        val query = current.searchQuery.trim()
        val offlineNow = offlineStatusFlow.value || current.isOffline
        _uiState.update { state ->
            state.copy(
                searchSortMode = sortMode,
                searchRefreshTick = state.searchRefreshTick + 1L,
                isSearchingOnline = query.isNotBlank() && !offlineNow && current.searchTargetType == YouTubeSearchTargetType.VIDEOS,
                searchContinuationToken = if (query.isNotBlank() && !offlineNow && current.searchTargetType == YouTubeSearchTargetType.VIDEOS) null else state.searchContinuationToken
            )
        }
        typedSearchJob?.cancel()
        typedSearchJob = viewModelScope.launch {
            val (resortedVideos, resortedChannels, resortedPlaylists) = withContext(Dispatchers.Default) {
                val vids = when (sortMode) {
                    SearchResultSortMode.MOST_RELEVANT -> RahmaCatalog.mergeAndRankSmartSearch(
                        localSongs = emptyList(),
                        remoteSongs = current.searchVideoResults,
                        query = query,
                        prioritizeRahmaRiad = current.settings.rahmaRiadModeEnabled
                    )
                    SearchResultSortMode.NEWEST -> RahmaCatalog.sortChannelVideos(current.searchVideoResults, ChannelVideoSortMode.NEWEST)
                    SearchResultSortMode.OLDEST -> RahmaCatalog.sortChannelVideos(current.searchVideoResults, ChannelVideoSortMode.OLDEST)
                    SearchResultSortMode.MOST_VIEWED -> RahmaCatalog.sortChannelVideos(current.searchVideoResults, ChannelVideoSortMode.POPULAR)
                }
                val chs = when (sortMode) {
                    SearchResultSortMode.MOST_RELEVANT -> RahmaCatalog.rankChannelsByRelevance(current.searchChannelResults, query)
                    SearchResultSortMode.MOST_VIEWED -> current.searchChannelResults.sortedByDescending {
                        RahmaCatalog.parseViewsMetric(it.subscriberCountText)
                    }
                    SearchResultSortMode.OLDEST -> current.searchChannelResults.reversed()
                    SearchResultSortMode.NEWEST -> RahmaCatalog.rankChannelsByRelevance(current.searchChannelResults, query)
                }
                val pls = when (sortMode) {
                    SearchResultSortMode.MOST_RELEVANT -> RahmaCatalog.rankPlaylistsByRelevance(current.searchPlaylistResults, query)
                    SearchResultSortMode.MOST_VIEWED -> current.searchPlaylistResults.sortedByDescending { it.videoCount }
                    SearchResultSortMode.OLDEST -> current.searchPlaylistResults.reversed()
                    SearchResultSortMode.NEWEST -> RahmaCatalog.rankPlaylistsByRelevance(current.searchPlaylistResults, query)
                }
                Triple(vids, chs, pls)
            }
            _uiState.update { state ->
                if (state.searchSortMode != sortMode) state
                else state.copy(
                    searchVideoResults = resortedVideos,
                    searchChannelResults = resortedChannels,
                    searchPlaylistResults = resortedPlaylists
                )
            }
            if (query.isNotBlank() && !offlineNow && current.searchTargetType == YouTubeSearchTargetType.VIDEOS) {
                executeTypedSearch(query, current.searchTargetType, sortMode)
            }
        }
    }

    fun setSearchLayoutGrid(isGrid: Boolean) {
        settingsManager.updateSearchIsGridView(isGrid)
        _uiState.update {
            it.copy(
                searchIsGridView = isGrid,
                searchRefreshTick = it.searchRefreshTick + 1L
            )
        }
    }

    fun refreshCurrentSearchResults() {
        prioritizeSearchExecution()
        val current = _uiState.value
        val query = current.searchQuery.trim()
        val offlineNow = offlineStatusFlow.value || current.isOffline
        if (offlineNow) {
            typedSearchJob?.cancel()
            val localMatches = if (current.searchTargetType == YouTubeSearchTargetType.VIDEOS) {
                applyFilterAndSearch(
                    allSongs = current.allSongs,
                    smartRemoteSongs = emptyList(),
                    category = SongCategory.ALL,
                    query = query,
                    settings = current.settings,
                    forSearch = true
                )
            } else emptyList()
            _uiState.update {
                it.copy(
                    searchRefreshTick = it.searchRefreshTick + 1L,
                    isSearchingOnline = false,
                    isLoadingMoreSearchResults = false,
                    searchContinuationToken = null,
                    smartSearchResults = emptyList(),
                    searchVideoResults = localMatches,
                    searchChannelResults = emptyList(),
                    searchPlaylistResults = emptyList()
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                searchRefreshTick = it.searchRefreshTick + 1L,
                isSearchingOnline = query.isNotBlank(),
                isLoadingMoreSearchResults = false,
                searchContinuationToken = null
            )
        }
        if (query.isBlank()) return
        if (current.settings.basimKarbalaiModeEnabled && RahmaCatalog.isSongSearchQuery(query)) {
            _uiState.update { it.copy(isSearchingOnline = false) }
            showSnackbar("في وضع باسم الكربلائي لا يُسمح بالبحث عن الأغاني أبداً")
            return
        }
        typedSearchJob?.cancel()
        searchLoadMoreJob?.cancel()
        typedSearchJob = viewModelScope.launch {
            executeTypedSearch(
                query = query,
                targetType = current.searchTargetType,
                sortMode = current.searchSortMode
            )
        }
    }

    private suspend fun executeTypedSearch(
        query: String,
        targetType: YouTubeSearchTargetType,
        sortMode: SearchResultSortMode
    ) {
        val snapshot = _uiState.value
        if (offlineStatusFlow.value || snapshot.isOffline) {
            val localMatches = withContext(Dispatchers.Default) {
                if (targetType == YouTubeSearchTargetType.VIDEOS) {
                    applyFilterAndSearch(
                        allSongs = snapshot.allSongs,
                        smartRemoteSongs = emptyList(),
                        category = SongCategory.ALL,
                        query = query,
                        settings = snapshot.settings,
                        forSearch = true
                    )
                } else emptyList()
            }
            _uiState.update { latest ->
                if (latest.searchQuery.trim() != query || latest.searchTargetType != targetType) latest
                else latest.copy(
                    isSearchingOnline = false,
                    smartSearchResults = emptyList(),
                    searchVideoResults = localMatches,
                    searchChannelResults = emptyList(),
                    searchPlaylistResults = emptyList(),
                    searchContinuationToken = null
                )
            }
            return
        }
        try {
            val currentSettings = snapshot.settings
            // Show instant local matches immediately (computed off Main Thread) while online search runs
            val localMatching = if (targetType == YouTubeSearchTargetType.VIDEOS && snapshot.allSongs.isNotEmpty()) {
                withContext(Dispatchers.Default) {
                    applyFilterAndSearch(
                        allSongs = snapshot.allSongs,
                        smartRemoteSongs = emptyList(),
                        category = SongCategory.ALL,
                        query = query,
                        settings = currentSettings,
                        forSearch = true
                    )
                }
            } else {
                emptyList()
            }
            if (localMatching.isNotEmpty()) {
                val sortedInstantLocal = when (sortMode) {
                    SearchResultSortMode.NEWEST -> RahmaCatalog.sortChannelVideos(localMatching, ChannelVideoSortMode.NEWEST)
                    SearchResultSortMode.OLDEST -> RahmaCatalog.sortChannelVideos(localMatching, ChannelVideoSortMode.OLDEST)
                    SearchResultSortMode.MOST_VIEWED -> RahmaCatalog.sortChannelVideos(localMatching, ChannelVideoSortMode.POPULAR)
                    SearchResultSortMode.MOST_RELEVANT -> localMatching
                }
                _uiState.update { latest ->
                    if (latest.searchQuery.trim() != query || latest.searchTargetType != targetType || latest.searchVideoResults.isNotEmpty()) {
                        latest
                    } else {
                        latest.copy(searchVideoResults = sortedInstantLocal)
                    }
                }
            }

            val page = repository.searchYouTubeTypedPage(
                query = query,
                targetType = targetType,
                sortMode = sortMode,
                continuationToken = null,
                settings = currentSettings
            )

            val sortedVideos = if (targetType == YouTubeSearchTargetType.VIDEOS) {
                withContext(Dispatchers.Default) {
                    val merged = (page.videos + localMatching).distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                    when (sortMode) {
                        SearchResultSortMode.MOST_RELEVANT -> RahmaCatalog.mergeAndRankSmartSearch(
                            localSongs = localMatching,
                            remoteSongs = page.videos,
                            query = query,
                            prioritizeRahmaRiad = currentSettings.rahmaRiadModeEnabled
                        )
                        SearchResultSortMode.NEWEST -> RahmaCatalog.sortChannelVideos(merged, ChannelVideoSortMode.NEWEST)
                        SearchResultSortMode.OLDEST -> RahmaCatalog.sortChannelVideos(merged, ChannelVideoSortMode.OLDEST)
                        SearchResultSortMode.MOST_VIEWED -> RahmaCatalog.sortChannelVideos(merged, ChannelVideoSortMode.POPULAR)
                    }
                }
            } else {
                emptyList()
            }

            _uiState.update { latest ->
                if (latest.searchQuery.trim() != query || latest.searchTargetType != targetType) {
                    latest.copy(isSearchingOnline = false)
                } else {
                    when (targetType) {
                        YouTubeSearchTargetType.VIDEOS -> latest.copy(
                            isSearchingOnline = false,
                            searchVideoResults = sortedVideos,
                            smartSearchResults = page.videos,
                            searchContinuationToken = page.nextContinuationToken
                        )
                        YouTubeSearchTargetType.CHANNELS -> latest.copy(
                            isSearchingOnline = false,
                            searchChannelResults = page.channels,
                            searchContinuationToken = page.nextContinuationToken
                        )
                        YouTubeSearchTargetType.PLAYLISTS -> latest.copy(
                            isSearchingOnline = false,
                            searchPlaylistResults = page.playlists,
                            searchContinuationToken = page.nextContinuationToken
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("MainViewModel", "Typed search failed: ${e.message}")
            _uiState.update { it.copy(isSearchingOnline = false) }
        }
    }

    fun loadMoreSearchResults() {
        val current = _uiState.value
        val query = current.searchQuery.trim()
        val token = current.searchContinuationToken
        if (query.isBlank() || token.isNullOrBlank() || current.isLoadingMoreSearchResults) return
        searchLoadMoreJob?.cancel()
        _uiState.update { it.copy(isLoadingMoreSearchResults = true) }
        searchLoadMoreJob = viewModelScope.launch {
            try {
                val page = repository.searchYouTubeTypedPage(
                    query = query,
                    targetType = current.searchTargetType,
                    sortMode = current.searchSortMode,
                    continuationToken = token,
                    settings = current.settings
                )
                _uiState.update { latest ->
                    if (latest.searchQuery.trim() != query || latest.searchTargetType != current.searchTargetType) {
                        latest.copy(isLoadingMoreSearchResults = false)
                    } else {
                        when (current.searchTargetType) {
                            YouTubeSearchTargetType.VIDEOS -> {
                                val existing = latest.searchVideoResults
                                val curKeys = existing
                                    .flatMap { listOfNotNull(it.youtubeVideoId.takeIf(String::isNotBlank), it.id.takeIf(String::isNotBlank)) }
                                    .toHashSet()
                                val trulyNew = page.videos.filter { s ->
                                    !curKeys.contains(s.id) &&
                                        (s.youtubeVideoId.isBlank() || !curKeys.contains(s.youtubeVideoId))
                                }.distinctBy { it.youtubeVideoId.ifBlank { it.id } }
                                val combined = existing + trulyNew
                                val orderedCombined = when (latest.searchSortMode) {
                                    SearchResultSortMode.OLDEST -> RahmaCatalog.sortChannelVideos(combined, ChannelVideoSortMode.OLDEST)
                                    SearchResultSortMode.NEWEST -> RahmaCatalog.sortChannelVideos(combined, ChannelVideoSortMode.NEWEST)
                                    SearchResultSortMode.MOST_VIEWED -> RahmaCatalog.sortChannelVideos(combined, ChannelVideoSortMode.POPULAR)
                                    SearchResultSortMode.MOST_RELEVANT -> combined
                                }
                                latest.copy(
                                    searchVideoResults = orderedCombined,
                                    searchContinuationToken = page.nextContinuationToken,
                                    isLoadingMoreSearchResults = false
                                )
                            }
                            YouTubeSearchTargetType.CHANNELS -> {
                                val existing = latest.searchChannelResults
                                val curIds = existing.map { it.channelId }.toHashSet()
                                val trulyNew = page.channels.filter { !curIds.contains(it.channelId) }.distinctBy { it.channelId }
                                latest.copy(
                                    searchChannelResults = existing + trulyNew,
                                    searchContinuationToken = page.nextContinuationToken,
                                    isLoadingMoreSearchResults = false
                                )
                            }
                            YouTubeSearchTargetType.PLAYLISTS -> {
                                val existing = latest.searchPlaylistResults
                                val curIds = existing.map { it.id }.toHashSet()
                                val trulyNew = page.playlists.filter { !curIds.contains(it.id) }.distinctBy { it.id }
                                latest.copy(
                                    searchPlaylistResults = existing + trulyNew,
                                    searchContinuationToken = page.nextContinuationToken,
                                    isLoadingMoreSearchResults = false
                                )
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("MainViewModel", "Load more search failed: ${e.message}")
                _uiState.update { it.copy(isLoadingMoreSearchResults = false) }
            }
        }
    }

    fun runGroundedSearch(query: String = _uiState.value.searchQuery) {
        val currentSettings = _uiState.value.settings
        if (!currentSettings.aiSearchEnabled) {
            dismissGroundedSearch()
            return
        }
        val cleanInput = query.trim()
        if (currentSettings.basimKarbalaiModeEnabled && RahmaCatalog.isSongSearchQuery(cleanInput)) {
            showSnackbar("في وضع باسم الكربلائي لا يُسمح بالبحث عن الأغاني أبداً")
            return
        }
        if (cleanInput.isNotBlank()) {
            settingsManager.addSearchHistoryQuery(cleanInput)
        }
        val targetQuery = cleanInput.ifBlank {
            when {
                currentSettings.basimKarbalaiModeEnabled ->
                    "أحدث لطميات وقصائد ومجالس وأدعية وأناشيد ورواديد باسم الكربلائي"
                currentSettings.rahmaRiadModeEnabled ->
                    "أحدث أغاني وحفلات وأخبار رحمة رياض @RahmaRiad"
                else ->
                    "أحدث الأغاني والفيديوهات الرائجة اليوم"
            }
        }
        val enabledTypes = LinkSourceType.entries.filter { currentSettings.configFor(it).enabled }
        groundedSearchJob?.cancel()
        groundedSearchJob = viewModelScope.launch {
            SearchGroundingService.streamGroundedSearch(
                rawQuery = targetQuery,
                enabledSources = enabledTypes,
                customDomains = currentSettings.customLinkDomains,
                settings = currentSettings
            ).collect { state ->
                _uiState.update { it.copy(groundedSearchState = state) }
            }
        }
    }

    fun removeSearchHistoryItem(query: String) {
        settingsManager.removeSearchHistoryItem(query)
    }

    fun clearSearchHistory() {
        settingsManager.clearSearchHistory()
        showSnackbar("تم مسح سجل البحث 🧹")
    }

    fun dismissGroundedSearch() {
        groundedSearchJob?.cancel()
        _uiState.update { it.copy(groundedSearchState = GroundedSearchUiState.Idle) }
    }

    private suspend fun executeSmartSearch(query: String) {
        try {
            if (offlineStatusFlow.value || _uiState.value.isOffline) {
                _uiState.update {
                    it.copy(
                        isSearchingOnline = false,
                        smartSearchResults = emptyList()
                    )
                }
                return
            }
            val currentSettings = _uiState.value.settings
            if (currentSettings.basimKarbalaiModeEnabled && RahmaCatalog.isSongSearchQuery(query)) {
                _uiState.update {
                    it.copy(
                        isSearchingOnline = false,
                        smartSearchResults = emptyList(),
                        songs = emptyList()
                    )
                }
                return
            }
            val remoteResults = repository.smartSearchOnline(query, currentSettings)
            val scopedRemote = RahmaCatalog.filterByEnabledSources(remoteResults, currentSettings)
                .let { list ->
                    if (currentSettings.basimKarbalaiModeEnabled) {
                        RahmaCatalog.filterForBasimMode(list)
                    } else {
                        list
                    }
                }
            _uiState.update { current ->
                if (current.searchQuery.trim() != query) {
                    current.copy(isSearchingOnline = false)
                } else {
                    val rankedResults = applyFilterAndSearch(
                        allSongs = current.allSongs,
                        smartRemoteSongs = scopedRemote,
                        category = current.selectedCategory,
                        query = current.searchQuery,
                        settings = current.settings,
                        forSearch = true
                    )
                    current.copy(
                        isSearchingOnline = false,
                        smartSearchResults = scopedRemote,
                        songs = rankedResults
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("MainViewModel", "Smart search failed: ${e.message}")
            _uiState.update { it.copy(isSearchingOnline = false) }
        }
    }

    fun setSearchActive(active: Boolean) {
        smartSearchJob?.cancel()
        if (!active) {
            groundedSearchJob?.cancel()
        }
        _uiState.update {
            if (!active) {
                it.copy(
                    isSearchActive = false,
                    isSearchingOnline = false,
                    searchQuery = "",
                    smartSearchResults = emptyList(),
                    groundedSearchState = GroundedSearchUiState.Idle,
                    songs = applyFilterAndSearch(it.allSongs, emptyList(), it.selectedCategory, "", it.settings)
                )
            } else {
                it.copy(isSearchActive = true)
            }
        }
    }

    // Native ExoPlayer Playback Actions + 10s Timeout + Auto Quality Step-Down + Verified Direct Streams
    fun playSong(
        song: Song,
        expandPlayer: Boolean = true,
        startPositionMs: Long = 0L,
        forceStandardPlayer: Boolean = false,
        explicitQueue: List<Song>? = null,
        preserveBaseSuggestionQueue: Boolean = false
    ) {
        if (forceStandardPlayer) {
            forceStandardVideoPlayerForSongId = song.id
        } else {
            forceStandardVideoPlayerForSongId = null
            if (song.isPortraitVideo && _uiState.value.settings.openPortraitVideosInShorts) {
                openShortInVerticalPlayer(song, startPositionMs = startPositionMs)
                return
            }
        }
        val rawUrl = MediaStreamResolver.normalizePlayableSourceUrl(song.externalUrl, song.youtubeVideoId)
        val isLocal = song.id.startsWith("local_") ||
            RahmaCatalog.isLocalMediaSong(song) ||
            AppCacheManager.isLocalMediaUri(rawUrl) ||
            AppCacheManager.isLocalMediaUri(song.localFilePath) ||
            AppCacheManager.isLocalMediaUri(song.resolvedStreamUrl)
        if (!isLocal &&
            rawUrl.startsWith("http", ignoreCase = true) &&
            song.youtubeVideoId.isBlank() &&
            MediaStreamResolver.extractYouTubeId(rawUrl).isBlank() &&
            !MediaStreamResolver.isDirectMediaUri(rawUrl) &&
            LinkValidator.isWebOnlyNonPlayableUrl(rawUrl)
        ) {
            openUrlInExternalBrowser(rawUrl)
            return
        }
        snifferAttemptedForSongId = null
        attemptedLocalFallbackForSongId = null
        playSongInternal(
            song = song,
            expandPlayer = expandPlayer,
            qualityOverride = null,
            retryAttempt = 0,
            engineModeOverride = PlayerEngineMode.EXOPLAYER,
            bypassCache = false,
            startPositionMs = startPositionMs,
            explicitQueue = explicitQueue,
            preserveBaseSuggestionQueue = preserveBaseSuggestionQueue
        )
    }

    private fun playSongInternal(
        song: Song,
        expandPlayer: Boolean,
        qualityOverride: PreferredQuality?,
        retryAttempt: Int,
        engineModeOverride: PlayerEngineMode,
        bypassCache: Boolean = false,
        startPositionMs: Long = 0L,
        explicitQueue: List<Song>? = null,
        targetHeightPxOverride: Int? = null,
        preferProgressiveSafe: Boolean = false,
        preserveBaseSuggestionQueue: Boolean = false
    ) {
        userExplicitlyClosedPlayer = false
        streamResolutionJob?.cancel()
        bufferingWatchdogJob?.cancel()
        preExpiryRefreshJob?.cancel()
        adaptiveQualityMonitorJob?.cancel()
        silentRecoveryRetryJob?.cancel()
        qualitySwitchJob?.cancel()
        qualityCatalogEnrichmentJob?.cancel()
        upNextPreloadJob?.cancel()
        playerSocialFetchJob?.cancel()
        prefetchNextPageJob?.cancel()
        stopDetachedPlayers()
        val previousState = _playerState.value
        val previousSong = previousState.currentSong
        val isSameSong = previousSong?.id == song.id
        if (!isSameSong) {
            // Always persist the outgoing video's exact playback position BEFORE stopping/clearing the player
            if (previousSong != null) {
                val outgoingPlayerPosMs = _activePlayer.value?.currentPosition?.takeIf { it > 0L } ?: 0L
                val outgoingStatePosMs = previousState.currentPositionSeconds.coerceAtLeast(0).toLong() * 1000L
                val outgoingPosMs = maxOf(outgoingPlayerPosMs, lastKnownPlaybackPositionMs, outgoingStatePosMs)
                val outgoingPosSec = (outgoingPosMs / 1000L).toInt()
                val outgoingDurSec = previousState.durationSeconds.coerceAtLeast(previousSong.durationSeconds)
                val outgoingAwaitingResume = pendingResumeSeekSongId == previousSong.id &&
                    pendingResumeSeekTargetMs > 0L &&
                    outgoingPlayerPosMs + 1_500L < pendingResumeSeekTargetMs
                if (!outgoingAwaitingResume && outgoingPosSec > 0) {
                    persistPlaybackPositionForSong(
                        song = previousSong,
                        positionSeconds = outgoingPosSec,
                        durationSeconds = outgoingDurSec
                    )
                }
            }
            pendingResumeSeekSongId = null
            pendingResumeSeekTargetMs = 0L
            lastKnownPlaybackPositionMs = startPositionMs.coerceAtLeast(0L)
            recentBufferingStallTimestamps.clear()
            bufferingStartedAtMs = 0L
            playbackStableSinceMs = 0L
            lastAdaptiveQualitySwitchMs = 0L
        } else if (startPositionMs > 0L) {
            lastKnownPlaybackPositionMs = startPositionMs
        }
        val isLocalCandidate = song.id.startsWith("local_") ||
            RahmaCatalog.isLocalMediaSong(song) ||
            AppCacheManager.isLocalMediaUri(song.localFilePath) ||
            AppCacheManager.isLocalMediaUri(song.resolvedStreamUrl) ||
            AppCacheManager.isLocalMediaUri(song.externalUrl)
        if (!isLocalCandidate) {
            // Dedicate all available internet bandwidth to the active online video until it starts playing
            AppCacheManager.beginActivePlaybackBoost("main_player", maxDurationMs = 5_500L)
        }
        withActivePlayer {
            stop()
            clearMediaItems()
        }

        val currentSettings = _uiState.value.settings
        if (retryAttempt == 0) {
            val preferredCeiling = targetHeightPxOverride?.takeIf { it >= 144 }
                ?: if ((qualityOverride ?: currentSettings.preferredQuality) == PreferredQuality.AUTO) {
                    1080
                } else {
                    (qualityOverride ?: currentSettings.preferredQuality).maxHeightPx
                }
            adaptiveUserCeilingHeightPx = preferredCeiling
        }
        val resumeSeconds = if (startPositionMs > 0L) {
            val rawSec = (startPositionMs / 1000L).toInt().coerceAtLeast(0)
            if (settingsManager.isPlaybackNearCompletion(rawSec, song.durationSeconds)) 0 else rawSec
        } else if (currentSettings.rememberPlaybackPosition) {
            getSavedPlaybackPositionSecondsForSong(song)
        } else 0
        pendingAutoResumeGuardSongId = if (resumeSeconds > 0) song.id else null
        if (resumeSeconds >= 2 || startPositionMs > 0L) {
            val targetMs = if (startPositionMs > 0L) startPositionMs else resumeSeconds.toLong() * 1000L
            pendingResumeSeekSongId = song.id
            pendingResumeSeekTargetMs = targetMs
            lastKnownPlaybackPositionMs = targetMs
        } else {
            pendingResumeSeekSongId = null
            pendingResumeSeekTargetMs = 0L
        }

        val normalizedExternal = MediaStreamResolver.normalizePlayableSourceUrl(song.externalUrl, song.youtubeVideoId)
        val extractedYtId = song.youtubeVideoId.ifBlank {
            MediaStreamResolver.extractYouTubeId(normalizedExternal)
        }
        val sourceUrl = normalizedExternal.takeIf { it.isNotBlank() }
            ?: if (extractedYtId.isNotBlank()) "https://www.youtube.com/watch?v=$extractedYtId" else ""

        // Always start at the exact configured Playback Quality from Settings;
        // when "تلقائي حسب الشبكة" (AUTO) is active, start from the lowest available resolution for instant playback.
        val baseQuality = qualityOverride ?: currentSettings.preferredQuality
        val cleanTargetHeightOverride = targetHeightPxOverride?.takeIf { it > 0 }
        val persistedFixedHeight = if (qualityOverride == null) currentSettings.effectiveFixedQualityHeightPx else null
        val isAutoMode = baseQuality == PreferredQuality.AUTO && cleanTargetHeightOverride == null && persistedFixedHeight == null
        val effectiveQuality = baseQuality
        val effectiveTargetHeightPx = cleanTargetHeightOverride
            ?: persistedFixedHeight
            ?: if (effectiveQuality == PreferredQuality.AUTO) null else effectiveQuality.maxHeightPx
        autoLowestStartPendingForSongId = if (isAutoMode && !isLocalCandidate) song.id else null
        applyQualityTrackParameters(
            quality = effectiveQuality,
            targetHeightPx = effectiveTargetHeightPx,
            startFromLowestIfAuto = isAutoMode && !isLocalCandidate
        )

        val initialFallback = if (extractedYtId.isNotBlank()) {
            MediaStreamResolver.buildMobileYouTubeWatchUrl(extractedYtId)
        } else {
            sourceUrl.takeIf { it.startsWith("http", ignoreCase = true) }
        }

        val nextVideoMode = if (isSameSong) _playerState.value.isVideoMode else currentSettings.defaultVideoMode
        val defaultSpeed = currentSettings.defaultPlaybackSpeed
        val defaultVoice = if (isSameSong) _playerState.value.voiceEffect else currentSettings.defaultVoiceEffect
        withActivePlayer { setPlaybackSpeed(defaultSpeed) }
        sendVoiceAndSpeedCommand(defaultSpeed, defaultVoice)
        // Captions, comments, and secondary metadata are strictly deferred until AFTER video playback starts!

        val weakNetworkHint: String? = null

        val baseFeedSongs = _uiState.value.songs.ifEmpty { _uiState.value.allSongs }
        val existingQueue = _playerState.value.queueSongs
        val updatedQueueSongs = when {
            !explicitQueue.isNullOrEmpty() -> {
                val list = explicitQueue.distinctBy { it.id }.toMutableList()
                if (list.none { it.id == song.id }) {
                    list.add(0, song)
                }
                list
            }
            existingQueue.any { it.id == song.id } -> existingQueue
            song.id.startsWith("local_") || RahmaCatalog.isLocalMediaSong(song) -> {
                val channelScopedFolder = if (
                    currentSettings.localMediaDisplayMode == LocalMediaDisplayMode.CHANNELS ||
                    currentSettings.localMediaSortOption == LocalMediaSortOption.FOLDER
                ) {
                    song.channelId.removePrefix("local_folder_").takeIf { it.isNotBlank() && it != song.channelId }
                        ?: song.channelHandle.takeIf { it.isNotBlank() }
                        ?: song.sourcePlatform.takeIf { it.isNotBlank() }
                } else null
                val list = buildSortedLocalVideoSongs(folderNameFilter = channelScopedFolder).toMutableList()
                if (list.none { it.id == song.id }) {
                    list.add(0, song)
                }
                list
            }
            _uiState.value.downloads.any { it.songId == song.id && it.status == DownloadStatus.COMPLETED } -> {
                val list = buildSortedDownloadedVideoSongs(includeReels = song.isShort || song.isPortraitVideo).toMutableList()
                if (list.none { it.id == song.id }) {
                    list.add(0, song)
                }
                list
            }
            else -> {
                val list = baseFeedSongs.toMutableList()
                if (list.none { it.id == song.id }) {
                    list.add(0, song)
                }
                list
            }
        }
        if (!preserveBaseSuggestionQueue && updatedQueueSongs.isNotEmpty()) {
            _basePlayerSuggestionQueue.value = updatedQueueSongs
        }

        val preSeededHeights = if (isLocalCandidate) {
            emptyList()
        } else {
            MediaStreamResolver.getCachedAvailableQualityHeights(
                sourceUrl = song.externalUrl.orEmpty(),
                videoIdHint = song.youtubeVideoId
            )
        }
        val pendingPremiereInitially = song.isCountdownPremierePending && !bypassCache
        _playerState.update {
            val initialHeights = if (isSameSong) {
                (it.availableQualityHeights + preSeededHeights).filter { h -> h >= 144 }.distinct().sortedDescending()
            } else {
                preSeededHeights
            }
            it.copy(
                currentSong = song,
                isPlaying = false,
                playWhenReady = !pendingPremiereInitially,
                isBuffering = !pendingPremiereInitially,
                isResolvingStream = !isLocalCandidate && !pendingPremiereInitially,
                playbackError = null,
                recoveryStatusMessage = weakNetworkHint,
                fallbackEmbedUrl = initialFallback,
                snifferTargetUrl = null,
                useWebFallback = false,
                activeEngineMode = PlayerEngineMode.EXOPLAYER,
                activeQualityOverride = if (isAutoMode) PreferredQuality.AUTO else effectiveQuality,
                activeQualityHeightPx = if (isAutoMode) null else effectiveTargetHeightPx,
                actualPlayingHeightPx = if (isSameSong) it.actualPlayingHeightPx else null,
                availableQualityHeights = initialHeights,
                isDiscoveringQualities = !isLocalCandidate && !pendingPremiereInitially && initialHeights.size < 6,
                retryAttempt = retryAttempt,
                isVideoMode = nextVideoMode,
                isLyricsExpanded = currentSettings.playerLyricsExpanded,
                playbackSpeed = defaultSpeed,
                voiceEffect = defaultVoice,
                voiceToneSlider = currentSettings.voiceToneSlider,
                echoStrengthPercent = currentSettings.echoStrengthPercent,
                echoSpacePercent = currentSettings.echoSpacePercent,
                isLooping = currentSettings.autoRepeat,
                isShuffle = if (currentSettings.autoRepeat) false else currentSettings.autoShuffle,
                currentPositionSeconds = resumeSeconds,
                durationSeconds = song.durationSeconds,
                bufferedPositionSeconds = if (isLocalCandidate) song.durationSeconds else resumeSeconds,
                bufferedFraction = if (isLocalCandidate) 1f else 0f,
                isCachingPlaybackAhead = !isLocalCandidate && !pendingPremiereInitially,
                isExpanded = expandPlayer,
                queueSongs = updatedQueueSongs,
                isUpcomingPremiere = pendingPremiereInitially,
                premiereStartTimeMs = if (pendingPremiereInitially) song.premiereStartTimeMs else 0L,
                premiereStatusMessage = null,
                abLoopStartMs = if (isSameSong) it.abLoopStartMs else null,
                abLoopEndMs = if (isSameSong) it.abLoopEndMs else null
            )
        }
        _playbackProgressState.value = PlaybackProgressUiState(
            currentPositionSeconds = resumeSeconds,
            durationSeconds = song.durationSeconds,
            bufferedPositionSeconds = if (isLocalCandidate) song.durationSeconds else resumeSeconds,
            bufferedFraction = if (isLocalCandidate) 1f else 0f,
            isCachingPlaybackAhead = !isLocalCandidate && !pendingPremiereInitially
        )

        if (pendingPremiereInitially) {
            withActivePlayer {
                playWhenReady = false
                pause()
                stop()
                clearMediaItems()
            }
            if (extractedYtId.isNotBlank()) {
                streamResolutionJob = viewModelScope.launch {
                    val liveStatus = runCatching {
                        MediaStreamResolver.fetchPremiereStatus(extractedYtId)
                    }.getOrNull()
                    if (_playerState.value.currentSong?.id != song.id) return@launch
                    if (liveStatus != null && !liveStatus.isPending()) {
                        // Premiere already went live — start playback immediately!
                        playSongInternal(
                            song = song.copy(isUpcomingPremiere = false, premiereStartTimeMs = 0L),
                            expandPlayer = _playerState.value.isExpanded,
                            qualityOverride = null,
                            retryAttempt = 0,
                            engineModeOverride = PlayerEngineMode.EXOPLAYER,
                            bypassCache = true
                        )
                    } else if (liveStatus != null && liveStatus.isUpcomingPremiere) {
                        val refinedStartMs = liveStatus.scheduledStartTimeMs.takeIf { it > 0L }
                            ?: song.premiereStartTimeMs
                        val refinedSong = song.copy(
                            isUpcomingPremiere = true,
                            premiereStartTimeMs = refinedStartMs
                        )
                        _playerState.update { st ->
                            if (st.currentSong?.id != song.id) st else st.copy(
                                currentSong = refinedSong,
                                isUpcomingPremiere = true,
                                premiereStartTimeMs = refinedStartMs,
                                premiereStatusMessage = liveStatus.reasonText.ifBlank { st.premiereStatusMessage }
                            )
                        }
                    }
                }
            }
            return
        }

        settingsManager.saveLastPlayedSession(
            song = song,
            positionSeconds = resumeSeconds,
            wasRunningBeforeExit = true
        )
        _uiState.update {
            it.copy(
                lastPlayedSong = song,
                highlightedLastPlayedSongId = null,
                highlightedLastPlayedVideoId = null
            )
        }

        pendingPostReadySong = song
        pendingPostReadyQuality = effectiveQuality
        postReadyTriggeredForSongId = null

        streamResolutionJob = viewModelScope.launch {
            // 1. Offline downloaded file or device-local video URI first (instant direct playback — NEVER skipped on Retry)
            val resolvedLocalUri = resolveLocalPlayableUriForSong(song)
            if (!resolvedLocalUri.isNullOrBlank()) {
                val localHeight = MediaStreamResolver.normalizeResolutionHeight(
                    widthPx = song.widthPx,
                    heightPx = song.heightPx
                ).takeIf { it >= 144 }
                _playerState.update {
                    it.copy(
                        availableQualityHeights = listOfNotNull(localHeight),
                        actualPlayingHeightPx = localHeight,
                        activeQualityHeightPx = localHeight,
                        bufferedPositionSeconds = it.durationSeconds.coerceAtLeast(song.durationSeconds),
                        bufferedFraction = 1f,
                        isCachingPlaybackAhead = false
                    )
                }
                startExoPlayerWithUri(
                    uriString = resolvedLocalUri,
                    song = song.copy(resolvedStreamUrl = resolvedLocalUri),
                    resumePositionSeconds = resumeSeconds,
                    exactStartPositionMs = startPositionMs
                )
                _playerState.update { it.copy(isResolvingStream = false, recoveryStatusMessage = null) }
                return@launch
            }
            if (isLocalCandidate) {
                _playerState.update {
                    it.copy(
                        isResolvingStream = false,
                        isBuffering = false,
                        isPlaying = false,
                        recoveryStatusMessage = null,
                        playbackError = "تعذر العثور على ملف الفيديو المحلي أو فتحه"
                    )
                }
                return@launch
            }

            // 1.5. Instant 0ms playback from temporary session cache at the requested playback quality
            val sessionMediaKey = extractedYtId.ifBlank { sourceUrl }
            val requestedSessionHeight = effectiveTargetHeightPx
                ?: if (isAutoMode) 0 else effectiveQuality.maxHeightPx
            if (!bypassCache && sessionMediaKey.isNotBlank()) {
                val cachedSession = SessionVideoCacheManager.getCachedMedia(
                    context = getApplication(),
                    mediaKey = sessionMediaKey,
                    qualityHeightPx = requestedSessionHeight
                )
                if (cachedSession != null) {
                    SessionVideoCacheManager.markProtectedKey(cachedSession.cacheKey)
                    val cachedHeight = cachedSession.qualityHeightPx.takeIf { it >= 144 }
                        ?: effectiveTargetHeightPx
                    _playerState.update {
                        it.copy(
                            isResolvingStream = false,
                            recoveryStatusMessage = null,
                            actualPlayingHeightPx = cachedHeight ?: it.actualPlayingHeightPx,
                            activeQualityHeightPx = if (isAutoMode && effectiveTargetHeightPx == null) null else (effectiveTargetHeightPx ?: cachedHeight),
                            bufferedPositionSeconds = it.durationSeconds.coerceAtLeast(song.durationSeconds),
                            bufferedFraction = 1f,
                            isCachingPlaybackAhead = false
                        )
                    }
                    startExoPlayerWithUri(
                        uriString = cachedSession.videoUri,
                        song = song.copy(
                            externalUrl = sourceUrl.ifBlank { song.externalUrl },
                            youtubeVideoId = extractedYtId,
                            resolvedStreamUrl = cachedSession.videoUri
                        ),
                        resumePositionSeconds = resumeSeconds,
                        exactStartPositionMs = startPositionMs
                    )
                    if (_playerState.value.availableQualityHeights.size < 6 && extractedYtId.isNotBlank()) {
                        enrichAvailableQualitiesInBackground(
                            song.copy(externalUrl = sourceUrl.ifBlank { song.externalUrl }, youtubeVideoId = extractedYtId)
                        )
                    }
                    return@launch
                }
            }

            // 2. Strictly verified, non-expired direct HTTP(S) media URI only (auto-renew expired links silently before playback)
            val preResolvedExpired = !song.resolvedStreamUrl.isNullOrBlank() &&
                MediaStreamResolver.isStreamUrlExpired(song.resolvedStreamUrl)
            if (preResolvedExpired) {
                MediaStreamResolver.invalidateCachedStream(sourceUrl, extractedYtId)
            }
            val effectiveBypassCache = bypassCache || preResolvedExpired

            val verifiedPreResolved = song.resolvedStreamUrl?.takeIf {
                MediaStreamResolver.isDirectMediaUri(it) &&
                    !MediaStreamResolver.isStreamUrlExpired(it) &&
                    !MediaStreamResolver.isStreamUrlFailed(it)
            }
            val directExternal = sourceUrl.takeIf {
                MediaStreamResolver.isDirectMediaUri(it) &&
                    !MediaStreamResolver.isStreamUrlExpired(it) &&
                    !MediaStreamResolver.isStreamUrlFailed(it)
            }
            val directCandidate = verifiedPreResolved ?: directExternal
            val directPairedAudio = directCandidate?.let { PairedAudioRegistry.getAudioUrl(it) }
            val directPairedExpired = !directPairedAudio.isNullOrBlank() &&
                (MediaStreamResolver.isStreamUrlExpired(directPairedAudio) || MediaStreamResolver.isStreamUrlFailed(directPairedAudio))
            val cachedMatchForDirect = if (!effectiveBypassCache && !directCandidate.isNullOrBlank() && !directPairedExpired) {
                MediaStreamResolver.getCachedStream(sourceUrl, extractedYtId, effectiveQuality, targetHeightPx = effectiveTargetHeightPx)
            } else null
            val directMatchesRequestedQuality = (extractedYtId.isBlank() && directExternal != null) ||
                (cachedMatchForDirect != null && cachedMatchForDirect.streamUrl == directCandidate)
            if (!effectiveBypassCache && !directCandidate.isNullOrBlank() && !directPairedExpired && directMatchesRequestedQuality) {
                val cachedMatch = cachedMatchForDirect
                val matchedHeaders = cachedMatch?.takeIf { it.streamUrl == directCandidate }?.requestHeaders
                    ?: PlaybackHeaderRegistry.getHeaders(directCandidate)
                cachedMatch?.takeIf { it.streamUrl == directCandidate }?.pairedAudioUrl?.takeIf {
                    it.isNotBlank() && !MediaStreamResolver.isStreamUrlExpired(it)
                }?.let { audioUrl ->
                    PlaybackHeaderRegistry.registerHeaders(audioUrl, matchedHeaders)
                    PairedAudioRegistry.register(directCandidate, audioUrl)
                }
                val directHeights = cachedMatch?.availableQualityHeights.orEmpty()
                val directActualH = cachedMatch?.actualHeightPx?.takeIf { it > 0 }
                    ?: MediaStreamResolver.normalizeResolutionHeight(song.widthPx, song.heightPx).takeIf { it >= 144 }
                _playerState.update {
                    it.copy(
                        isResolvingStream = false,
                        recoveryStatusMessage = null,
                        availableQualityHeights = directHeights.ifEmpty { listOfNotNull(directActualH) },
                        actualPlayingHeightPx = directActualH,
                        activeQualityHeightPx = if (effectiveQuality == PreferredQuality.AUTO && effectiveTargetHeightPx == null) null else (effectiveTargetHeightPx ?: directActualH)
                    )
                }
                startExoPlayerWithUri(
                    uriString = directCandidate,
                    song = song.copy(externalUrl = sourceUrl.ifBlank { song.externalUrl }, youtubeVideoId = extractedYtId),
                    requestHeaders = matchedHeaders,
                    resumePositionSeconds = resumeSeconds,
                    exactStartPositionMs = startPositionMs
                )
                return@launch
            }

            // 3. In-memory verified direct-stream cache check (< 1ms; auto-skips & refreshes any expired video/audio URL)
            val enforceVideoTrack = song.isShort || nextVideoMode
            if (!effectiveBypassCache) {
                MediaStreamResolver.getCachedStream(sourceUrl, song.youtubeVideoId, effectiveQuality, targetHeightPx = effectiveTargetHeightPx)?.let { cached ->
                    val cachedUrl = cached.streamUrl
                    val lowerCached = cachedUrl.orEmpty().lowercase()
                    val isAudioOnlyCached = lowerCached.endsWith(".m4a") || lowerCached.endsWith(".mp3") || lowerCached.contains("mime=audio")
                    if (!cachedUrl.isNullOrBlank() &&
                        MediaStreamResolver.isDirectMediaUri(cachedUrl) &&
                        !MediaStreamResolver.isResultExpired(cached) &&
                        (!enforceVideoTrack || !isAudioOnlyCached)
                    ) {
                        val cachedSong = song.copy(resolvedStreamUrl = cachedUrl)
                        pendingPostReadySong = cachedSong
                        val cachedActualH = cached.actualHeightPx.takeIf { it > 0 }
                        val cachedHeights = cached.availableQualityHeights.ifEmpty { listOfNotNull(cachedActualH) }
                        _playerState.update {
                            it.copy(
                                currentSong = cachedSong,
                                isResolvingStream = false,
                                recoveryStatusMessage = null,
                                fallbackEmbedUrl = cached.fallbackEmbedUrl ?: initialFallback,
                                snifferTargetUrl = null,
                                playbackError = null,
                                availableQualityHeights = cachedHeights,
                                actualPlayingHeightPx = cachedActualH,
                                activeQualityHeightPx = if (effectiveQuality == PreferredQuality.AUTO && effectiveTargetHeightPx == null) null else (effectiveTargetHeightPx ?: cachedActualH)
                            )
                        }
                        PlaybackHeaderRegistry.registerHeaders(cachedUrl, cached.requestHeaders)
                        cached.pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                            PlaybackHeaderRegistry.registerHeaders(audioUrl, cached.requestHeaders)
                        }
                        PairedAudioRegistry.register(cachedUrl, cached.pairedAudioUrl)
                        startExoPlayerWithUri(
                            uriString = cachedUrl,
                            song = cachedSong,
                            requestHeaders = cached.requestHeaders,
                            resumePositionSeconds = resumeSeconds,
                            exactStartPositionMs = startPositionMs
                        )
                        return@launch
                    }
                }
            }

            // 4. Direct zero-probe stream resolution on real devices; fast probe + safe single-stream preference on emulators & retries
            val isEmulatorRuntime = AppCacheManager.isLikelyEmulator() || AppCacheManager.shouldAvoidHardwareGpuBuffers()
            val shouldVerifyPlayable = retryAttempt > 0 || isEmulatorRuntime
            val shouldPreferSafeStream = preferProgressiveSafe || (
                isEmulatorRuntime && (effectiveTargetHeightPx == null || effectiveTargetHeightPx <= 720)
                )
            val primaryResolveTimeoutMs = if (isEmulatorRuntime) 9_800L else 8_500L
            var result = withTimeoutOrNull(primaryResolveTimeoutMs) {
                MediaStreamResolver.resolvePlayableStream(
                    sourceUrl = sourceUrl,
                    videoIdHint = song.youtubeVideoId,
                    preferredQuality = effectiveQuality,
                    bypassCache = effectiveBypassCache,
                    verifyNetworkStream = shouldVerifyPlayable,
                    requireVideoTrack = enforceVideoTrack,
                    targetHeightPx = effectiveTargetHeightPx,
                    preferProgressiveSafe = shouldPreferSafeStream
                )
            }

            // Automatic direct alternative-link fallback (skip if already identified as an upcoming Premiere)
            if (result?.streamUrl.isNullOrBlank() && result?.isUpcomingPremiere != true && extractedYtId.isNotBlank()) {
                val alternate = withTimeoutOrNull(3_200L) {
                    MediaStreamResolver.resolvePlayableStream(
                        sourceUrl = sourceUrl,
                        videoIdHint = song.youtubeVideoId,
                        preferredQuality = effectiveQuality,
                        bypassCache = true,
                        verifyNetworkStream = true,
                        requireVideoTrack = enforceVideoTrack,
                        targetHeightPx = effectiveTargetHeightPx,
                        preferProgressiveSafe = true
                    )
                }
                if (!alternate?.streamUrl.isNullOrBlank() || alternate?.isUpcomingPremiere == true) {
                    result = alternate
                }
            }

            // Fast unverified fallback only if the outer timeout expired before internal fallback returned
            if (result == null && extractedYtId.isNotBlank()) {
                val unverified = withTimeoutOrNull(1_800L) {
                    MediaStreamResolver.resolvePlayableStream(
                        sourceUrl = sourceUrl,
                        videoIdHint = song.youtubeVideoId,
                        preferredQuality = effectiveQuality,
                        bypassCache = true,
                        verifyNetworkStream = false,
                        requireVideoTrack = enforceVideoTrack,
                        targetHeightPx = effectiveTargetHeightPx,
                        preferProgressiveSafe = true
                    )
                }
                if (!unverified?.streamUrl.isNullOrBlank() || unverified?.isUpcomingPremiere == true) {
                    result = unverified
                }
            }

            if (result == null) {
                result = com.example.data.remote.ResolvedStreamResult(
                    streamUrl = null,
                    pageUrl = sourceUrl.ifBlank { null },
                    fallbackEmbedUrl = initialFallback
                )
            }

            val directPlayUrl = result.streamUrl?.takeIf { MediaStreamResolver.isDirectMediaUri(it) }
            val resolvedChannelName = result.channelName?.takeIf { it.isNotBlank() }
            val resolvedChannelHandle = result.channelHandle?.takeIf { it.isNotBlank() }
                ?: if (resolvedChannelName != null && !RahmaCatalog.isOfficialRahmaChannelName(resolvedChannelName, "")) {
                    ""
                } else {
                    song.channelHandle
                }
            val existingThumb = song.thumbnailUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
            val updatedSong = song.copy(
                resolvedStreamUrl = directPlayUrl,
                durationSeconds = if (result.durationSeconds > 0) result.durationSeconds else song.durationSeconds,
                arabicTitle = if (song.arabicTitle.startsWith("تشغيل مباشر") && !result.title.isNullOrBlank()) result.title else song.arabicTitle,
                thumbnailUrl = existingThumb ?: result.thumbnailUrl?.takeIf { it.startsWith("http", ignoreCase = true) },
                sourcePlatform = resolvedChannelName ?: song.sourcePlatform,
                channelHandle = resolvedChannelHandle,
                isUpcomingPremiere = result.isUpcomingPremiere && directPlayUrl == null,
                premiereStartTimeMs = if (result.isUpcomingPremiere && directPlayUrl == null) {
                    result.premiereStartTimeMs.takeIf { it > 0L } ?: song.premiereStartTimeMs
                } else 0L
            )
            pendingPostReadySong = updatedSong
            val snifferUrl = result.snifferUrl
                ?: MediaStreamResolver.buildPageSnifferUrl(sourceUrl, extractedYtId)
                ?: result.fallbackEmbedUrl
                ?: initialFallback
            val webFallbackUrl = result.fallbackEmbedUrl ?: initialFallback
            val resolvedActualH = result.actualHeightPx.takeIf { it > 0 }
            val resolvedAvailableHeights = result.availableQualityHeights.ifEmpty { listOfNotNull(resolvedActualH) }
            val resolvedActiveHeight = if (effectiveQuality == PreferredQuality.AUTO && effectiveTargetHeightPx == null) {
                null
            } else {
                effectiveTargetHeightPx ?: resolvedActualH
            }

            if (directPlayUrl != null) {
                PlaybackHeaderRegistry.registerHeaders(directPlayUrl, result.requestHeaders)
                result.pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                    PlaybackHeaderRegistry.registerHeaders(audioUrl, result.requestHeaders)
                }
                PairedAudioRegistry.register(directPlayUrl, result.pairedAudioUrl)
                _playerState.update {
                    it.copy(
                        currentSong = updatedSong,
                        isResolvingStream = false,
                        fallbackEmbedUrl = webFallbackUrl,
                        snifferTargetUrl = null,
                        useWebFallback = false,
                        recoveryStatusMessage = null,
                        playbackError = null,
                        isUpcomingPremiere = false,
                        premiereStartTimeMs = 0L,
                        premiereStatusMessage = null,
                        availableQualityHeights = resolvedAvailableHeights,
                        actualPlayingHeightPx = resolvedActualH,
                        activeQualityHeightPx = resolvedActiveHeight
                    )
                }
                startExoPlayerWithUri(
                    uriString = directPlayUrl,
                    song = updatedSong,
                    requestHeaders = result.requestHeaders,
                    resumePositionSeconds = resumeSeconds,
                    exactStartPositionMs = startPositionMs
                )
            } else if (result.isUpcomingPremiere) {
                AppCacheManager.endActivePlaybackBoost("main_player")
                withActivePlayer {
                    playWhenReady = false
                    pause()
                    stop()
                    clearMediaItems()
                }
                val startMs = result.premiereStartTimeMs.takeIf { it > 0L } ?: song.premiereStartTimeMs
                _playerState.update {
                    it.copy(
                        currentSong = updatedSong,
                        isResolvingStream = false,
                        isBuffering = false,
                        isPlaying = false,
                        playWhenReady = false,
                        isCachingPlaybackAhead = false,
                        isDiscoveringQualities = false,
                        fallbackEmbedUrl = webFallbackUrl,
                        snifferTargetUrl = null,
                        useWebFallback = false,
                        recoveryStatusMessage = null,
                        playbackError = null,
                        isUpcomingPremiere = true,
                        premiereStartTimeMs = startMs,
                        premiereStatusMessage = result.premiereMessage
                    )
                }
            } else if (com.example.ui.components.isWebViewRendererSafeToLaunch() &&
                _uiState.value.settings.silentWebFallbackEnabled &&
                !snifferUrl.isNullOrBlank() &&
                snifferAttemptedForSongId != song.id
            ) {
                AppCacheManager.endActivePlaybackBoost("main_player")
                // Hidden headless WebView stream-capture backup (captures .mp4/.m3u8/DASH back into built-in ExoPlayer)
                snifferAttemptedForSongId = song.id
                _playerState.update {
                    it.copy(
                        currentSong = updatedSong,
                        isResolvingStream = true,
                        isBuffering = false,
                        isPlaying = false,
                        fallbackEmbedUrl = webFallbackUrl,
                        snifferTargetUrl = snifferUrl,
                        useWebFallback = false,
                        activeEngineMode = PlayerEngineMode.EXOPLAYER,
                        recoveryStatusMessage = "جارٍ استخراج رابط البث المباشر...",
                        playbackError = null
                    )
                }
            } else {
                AppCacheManager.endActivePlaybackBoost("main_player")
                // Never stop or flash a Playback Error message: execute automatic silent recovery preserving position
                val savedPosMs = if (startPositionMs > 0L) startPositionMs else maxOf(lastKnownPlaybackPositionMs, resumeSeconds * 1000L)
                triggerSilentPlaybackRecovery(
                    song = updatedSong,
                    currentAttempt = retryAttempt,
                    currentQuality = effectiveQuality,
                    currentHeightPx = effectiveTargetHeightPx ?: effectiveQuality.maxHeightPx,
                    availableQualityHeights = resolvedAvailableHeights.ifEmpty { _playerState.value.availableQualityHeights },
                    savedPositionMs = savedPosMs
                )
            }
        }
        // History DB write, comments, captions, and Up-Next fetches all wait until AFTER video playback starts.
    }

    private fun preloadUpNextQueue(currentSong: Song, quality: PreferredQuality) {
        upNextPreloadJob?.cancel()
        val pool = _uiState.value.songs.ifEmpty { _uiState.value.allSongs }
        if (pool.isEmpty()) return
        val idx = pool.indexOfFirst { it.id == currentSong.id }
        val upcomingSongs = buildList {
            if (idx >= 0) {
                for (offset in 1..2) {
                    val candidate = pool.getOrNull(idx + offset)
                    if (candidate != null && candidate.id != currentSong.id) {
                        add(candidate)
                    }
                }
            }
            if (isEmpty()) {
                pool.asSequence()
                    .filter { it.id != currentSong.id }
                    .take(2)
                    .forEach { add(it) }
            }
        }
        if (upcomingSongs.isEmpty()) return
        val targetHeightPx = _playerState.value.activeQualityHeightPx
            ?: _uiState.value.settings.effectiveFixedQualityHeightPx
        upNextPreloadJob = viewModelScope.launch(Dispatchers.IO) {
            AppCacheManager.preloadSongsStreamsAndChunks(
                context = getApplication(),
                songs = upcomingSongs,
                preferredQuality = quality,
                maxResolveCount = upcomingSongs.size,
                maxChunkPrefetchCount = 1,
                scope = "player",
                targetHeightPx = targetHeightPx
            )
        }
    }

    fun recordReelWatched(reel: RahmaReel) {
        val reelSong = YouTubeSocialAndAccountService.reelToSong(reel)
        shortsSocialFetchJob?.cancel()
        shortsSocialFetchJob = viewModelScope.launch {
            repository.recordSongPlay(reelSong)
            syncPlayedSongToCloud(reelSong)
            if (reel.youtubeVideoId.isNotBlank()) {
                ensureVideoSocialDataLoaded(reel.id, reel.youtubeVideoId, fromShorts = true)
            }
        }
    }

    fun onSniffedStreamCaptured(capturedUrl: String, headers: Map<String, String>) {
        val currentState = _playerState.value
        val currentSong = currentState.currentSong ?: return
        if (!MediaStreamResolver.isDirectMediaUri(capturedUrl)) {
            onSnifferFailed()
            return
        }
        val activeQuality = currentState.activeQualityOverride ?: _uiState.value.settings.preferredQuality
        val sourceUrl = currentSong.externalUrl
            ?: if (currentSong.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${currentSong.youtubeVideoId}" else ""

        viewModelScope.launch {
            // Start playback IMMEDIATELY with captured URL — never block on HTTP verification!
            val streamToPlay = capturedUrl
            val effectiveHeaders = headers
            val pairedAudio = PairedAudioRegistry.getAudioUrl(capturedUrl)
            if (!pairedAudio.isNullOrBlank()) {
                PlaybackHeaderRegistry.registerHeaders(pairedAudio, effectiveHeaders)
                PairedAudioRegistry.register(streamToPlay, pairedAudio)
            }
            val updatedSniffedSong = currentSong.copy(resolvedStreamUrl = streamToPlay)
            val resumeSeconds = if (_uiState.value.settings.rememberPlaybackPosition) {
                getSavedPlaybackPositionSecondsForSong(currentSong)
            } else 0
            pendingAutoResumeGuardSongId = if (resumeSeconds > 0) currentSong.id else null
            _playerState.update {
                it.copy(
                    currentSong = updatedSniffedSong,
                    snifferTargetUrl = null,
                    isResolvingStream = false,
                    isBuffering = true,
                    recoveryStatusMessage = null,
                    playbackError = null,
                    useWebFallback = false,
                    activeEngineMode = PlayerEngineMode.EXOPLAYER
                )
            }
            startExoPlayerWithUri(
                uriString = streamToPlay,
                song = updatedSniffedSong,
                requestHeaders = effectiveHeaders,
                resumePositionSeconds = resumeSeconds
            )
            // Cache sniffed metadata strictly in background after playback has already started
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    MediaStreamResolver.verifyAndCacheSniffedStream(
                        originalPageUrl = sourceUrl.ifBlank { capturedUrl },
                        videoIdHint = currentSong.youtubeVideoId,
                        sniffedMediaUrl = capturedUrl,
                        requestHeaders = headers,
                        titleHint = currentSong.arabicTitle,
                        preferredQuality = activeQuality
                    )
                }
            }
        }
    }

    fun onSnifferFailed() {
        AppCacheManager.endActivePlaybackBoost("main_player")
        withActivePlayer {
            stop()
            clearMediaItems()
        }
        val currentState = _playerState.value
        val song = currentState.currentSong
        val ytId = song?.youtubeVideoId?.ifBlank {
            MediaStreamResolver.extractYouTubeId(song.externalUrl.orEmpty())
        }.orEmpty()
        val sourceUrl = song?.externalUrl?.takeIf { it.isNotBlank() }
            ?: if (ytId.isNotBlank()) "https://www.youtube.com/watch?v=$ytId" else ""

        // Clear sniffer immediately while staying strictly inside the built-in ExoPlayer (never open a web page)
        _playerState.update {
            it.copy(
                snifferTargetUrl = null,
                useWebFallback = false,
                activeEngineMode = PlayerEngineMode.EXOPLAYER
            )
        }

        if (song != null && ytId.isNotBlank()) {
            viewModelScope.launch {
                MediaStreamResolver.clearVideoClientCooldowns(ytId)
                val lastChance = withTimeoutOrNull(4_000L) {
                    MediaStreamResolver.resolvePlayableStream(
                        sourceUrl = sourceUrl,
                        videoIdHint = ytId,
                        preferredQuality = PreferredQuality.LOW_360,
                        bypassCache = true,
                        verifyNetworkStream = false,
                        requireVideoTrack = true,
                        targetHeightPx = null,
                        preferProgressiveSafe = true
                    )
                }
                val directUrl = lastChance?.streamUrl?.takeIf { MediaStreamResolver.isDirectMediaUri(it) }
                if (!directUrl.isNullOrBlank() && _playerState.value.currentSong?.id == song.id) {
                    PlaybackHeaderRegistry.registerHeaders(directUrl, lastChance.requestHeaders)
                    lastChance.pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                        PlaybackHeaderRegistry.registerHeaders(audioUrl, lastChance.requestHeaders)
                    }
                    PairedAudioRegistry.register(directUrl, lastChance.pairedAudioUrl)
                    val updatedSong = song.copy(resolvedStreamUrl = directUrl)
                    val resumeSeconds = if (_uiState.value.settings.rememberPlaybackPosition) {
                        getSavedPlaybackPositionSecondsForSong(song)
                    } else 0
                    pendingAutoResumeGuardSongId = if (resumeSeconds > 0) song.id else null
                    _playerState.update {
                        it.copy(
                            currentSong = updatedSong,
                            snifferTargetUrl = null,
                            isResolvingStream = false,
                            isBuffering = true,
                            useWebFallback = false,
                            activeEngineMode = PlayerEngineMode.EXOPLAYER,
                            recoveryStatusMessage = null,
                            playbackError = null
                        )
                    }
                    startExoPlayerWithUri(
                        uriString = directUrl,
                        song = updatedSong,
                        requestHeaders = lastChance.requestHeaders,
                        resumePositionSeconds = resumeSeconds
                    )
                    return@launch
                }
                if (_playerState.value.currentSong?.id == song.id) {
                    val st = _playerState.value
                    triggerSilentPlaybackRecovery(
                        song = song,
                        currentAttempt = st.retryAttempt,
                        currentQuality = st.activeQualityOverride ?: _uiState.value.settings.preferredQuality,
                        currentHeightPx = st.activeQualityHeightPx ?: st.actualPlayingHeightPx,
                        availableQualityHeights = st.availableQualityHeights,
                        savedPositionMs = captureCurrentPlaybackPositionMs(st)
                    )
                }
            }
            return
        }

        if (song != null && !song.id.startsWith("local_")) {
            val st = _playerState.value
            triggerSilentPlaybackRecovery(
                song = song,
                currentAttempt = st.retryAttempt,
                currentQuality = st.activeQualityOverride ?: _uiState.value.settings.preferredQuality,
                currentHeightPx = st.activeQualityHeightPx ?: st.actualPlayingHeightPx,
                availableQualityHeights = st.availableQualityHeights,
                savedPositionMs = captureCurrentPlaybackPositionMs(st)
            )
        }
    }

    fun toggleFullscreen() {
        _playerState.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    @OptIn(UnstableApi::class)
    private suspend fun startExoPlayerWithUri(
        uriString: String,
        song: Song,
        requestHeaders: Map<String, String> = emptyMap(),
        resumePositionSeconds: Int = 0,
        exactStartPositionMs: Long = 0L
    ) {
        val normalizedUri = if (uriString.trim().startsWith("/")) {
            com.example.data.DownloadFolderManager.toPlayableUriString(uriString)
        } else {
            uriString.trim()
        }
        val isLocalUri = AppCacheManager.isLocalMediaUri(normalizedUri)
        if (!isLocalUri && !MediaStreamResolver.isDirectMediaUri(normalizedUri)) {
            AppCacheManager.endActivePlaybackBoost("main_player")
            _playerState.update {
                it.copy(
                    isResolvingStream = false,
                    isBuffering = false,
                    isPlaying = false,
                    playbackError = "تعذر تشغيل الفيديو حالياً، اضغط إعادة المحاولة"
                )
            }
            return
        }

        if (!isLocalUri) {
            PlaybackHeaderRegistry.registerHeaders(normalizedUri, requestHeaders)
        }

        // Immediately start temporary playback caching from current playback position for 2 minutes ahead,
        // continuously sliding forward while watching (deleted automatically upon exiting the app).
        val seekTargetMsForCache = if (exactStartPositionMs > 0L) {
            exactStartPositionMs
        } else if (resumePositionSeconds >= 2) {
            resumePositionSeconds * 1000L
        } else 0L
        val knownDurationMsForCache = _playerState.value.durationSeconds
            .coerceAtLeast(song.durationSeconds)
            .toLong() * 1000L

        var effectiveUri = normalizedUri
        var effectiveIsLocal = isLocalUri
        if (!isLocalUri && SessionVideoCacheManager.isCacheableDirectStream(normalizedUri)) {
            val cacheMediaKey = song.youtubeVideoId.ifBlank {
                song.externalUrl?.takeIf { it.isNotBlank() } ?: song.id
            }
            val currentQualityPref = _playerState.value.activeQualityOverride ?: _uiState.value.settings.preferredQuality
            val requestedHeight = _playerState.value.activeQualityHeightPx?.takeIf { it >= 144 }
                ?: if (currentQualityPref == PreferredQuality.AUTO) 0 else currentQualityPref.maxHeightPx
            val selectedCacheHeight = _playerState.value.actualPlayingHeightPx?.takeIf { it >= 144 }
                ?: requestedHeight
            val pairedAudio = PairedAudioRegistry.getAudioUrl(normalizedUri)
            SessionVideoCacheManager.registerStreamQualityKey(normalizedUri, cacheMediaKey, selectedCacheHeight, isAudio = false)
            SessionVideoCacheManager.registerStreamQualityKey(pairedAudio, cacheMediaKey, selectedCacheHeight, isAudio = true)
            val fastCached = SessionVideoCacheManager.startRollingWindowSessionCache(
                context = getApplication(),
                mediaKey = cacheMediaKey,
                qualityHeightPx = selectedCacheHeight,
                streamUrl = normalizedUri,
                pairedAudioUrl = pairedAudio,
                requestHeaders = requestHeaders,
                startPositionMs = seekTargetMsForCache,
                durationMs = knownDurationMsForCache,
                aheadWindowMs = SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS,
                fastWaitMs = 0L,
                requestedQualityHeightPx = requestedHeight,
                prioritizeForFastStart = true,
                deferWriterUntilPlaybackReady = false,
                allowHotSwapFullDownload = false
            )
            if (fastCached != null) {
                effectiveUri = fastCached.videoUri
                effectiveIsLocal = true
                PairedAudioRegistry.register(fastCached.videoUri, fastCached.pairedAudioUri)
                _playerState.update {
                    it.copy(
                        bufferedFraction = 1f,
                        bufferedPositionSeconds = it.durationSeconds.coerceAtLeast(song.durationSeconds),
                        isCachingPlaybackAhead = false
                    )
                }
            }
        }

        val isHls = !effectiveIsLocal && MediaStreamResolver.isHlsStreamUrl(effectiveUri)
        val mediaItem = MediaSessionMetadataFactory.buildMediaItem(
            song = song.copy(resolvedStreamUrl = effectiveUri),
            streamUri = effectiveUri,
            isHls = isHls,
            context = getApplication(),
            fallbackArtworkBytes = fallbackArtworkBytes
        )

        val player = awaitActivePlayer()
        if (player == null) {
            AppCacheManager.endActivePlaybackBoost("main_player")
            _playerState.update {
                it.copy(
                    isResolvingStream = false,
                    isBuffering = false,
                    isPlaying = false,
                    playbackError = "تعذر تشغيل الفيديو حالياً، اضغط إعادة المحاولة"
                )
            }
            return
        }

        val currentQuality = _playerState.value.activeQualityOverride ?: _uiState.value.settings.preferredQuality
        val shouldStartLowestAuto = !effectiveIsLocal &&
            currentQuality == PreferredQuality.AUTO &&
            _playerState.value.activeQualityHeightPx == null &&
            autoLowestStartPendingForSongId == song.id
        applyQualityTrackParameters(
            quality = currentQuality,
            targetHeightPx = _playerState.value.activeQualityHeightPx,
            startFromLowestIfAuto = shouldStartLowestAuto
        )
        player.repeatMode = if (_uiState.value.settings.autoRepeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.setPlaybackSpeed(_playerState.value.playbackSpeed)
        sendVoiceAndSpeedCommand(_playerState.value.playbackSpeed, _playerState.value.voiceEffect)
        val seekTargetMs = if (exactStartPositionMs > 0L) {
            exactStartPositionMs
        } else if (resumePositionSeconds >= 2) {
            resumePositionSeconds * 1000L
        } else 0L
        if (seekTargetMs > 0L) {
            pendingResumeSeekSongId = song.id
            pendingResumeSeekTargetMs = seekTargetMs
            lastKnownPlaybackPositionMs = seekTargetMs
            player.setMediaItem(mediaItem, seekTargetMs)
        } else {
            pendingResumeSeekSongId = null
            pendingResumeSeekTargetMs = 0L
            player.setMediaItem(mediaItem)
        }
        player.volume = 1f
        val shouldAutoPlay = _playerState.value.playWhenReady
        player.prepare()
        player.playWhenReady = shouldAutoPlay
        if (shouldAutoPlay) {
            player.play()
        } else {
            player.pause()
            _playerState.update {
                it.copy(
                    isPlaying = false,
                    playWhenReady = false,
                    isBuffering = false
                )
            }
        }
        if (!effectiveIsLocal) {
            if (shouldAutoPlay) {
                startBufferingWatchdog()
            }
            scheduleProactiveStreamRefresh(
                song = song,
                activeStreamUrl = effectiveUri,
                pairedAudioUrl = PairedAudioRegistry.getAudioUrl(effectiveUri)
            )
            if (_playerState.value.availableQualityHeights.size < 6 && song.youtubeVideoId.isNotBlank()) {
                enrichAvailableQualitiesInBackground(song)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun hotSwapMainPlayerToSessionCache(
        songId: String,
        expectedHeightPx: Int,
        cached: SessionVideoCacheManager.CachedSessionMedia
    ) {
        viewModelScope.launch(Dispatchers.Main) {
            val st = _playerState.value
            val currentSong = st.currentSong ?: return@launch
            if (currentSong.id != songId) return@launch

            val active = _activePlayer.value ?: return@launch
            if (active.playbackState == Player.STATE_IDLE || active.playbackState == Player.STATE_ENDED) return@launch
            val currentUri = active.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
            if (currentUri == cached.videoUri) return@launch

            if (expectedHeightPx > 0) {
                val activeTarget = st.activeQualityHeightPx
                val activeActual = st.actualPlayingHeightPx
                if (activeTarget != null && activeTarget != expectedHeightPx && activeActual != expectedHeightPx) {
                    return@launch
                }
            }

            PairedAudioRegistry.register(cached.videoUri, cached.pairedAudioUri)
            SessionVideoCacheManager.markProtectedKey(cached.cacheKey)

            val livePosMs = captureCurrentPlaybackPositionMs(st)
            val wasPlaying = active.playWhenReady || active.isPlaying
            val updatedSong = currentSong.copy(resolvedStreamUrl = cached.videoUri)
            val mediaItem = MediaSessionMetadataFactory.buildMediaItem(
                song = updatedSong,
                streamUri = cached.videoUri,
                isHls = false,
                context = getApplication(),
                fallbackArtworkBytes = fallbackArtworkBytes
            )
            isSilentQualityTransitionActive = true
            silentQualityTransitionUntilMs = System.currentTimeMillis() + 1_800L
            _playerState.update { it.copy(currentSong = updatedSong, isBuffering = false) }
            active.setMediaItem(mediaItem, livePosMs)
            active.prepare()
            active.playWhenReady = wasPlaying
            if (wasPlaying) active.play()
        }
    }

    fun retryCurrentPlayback() {
        val current = _playerState.value.currentSong ?: return
        snifferAttemptedForSongId = null
        val src = current.externalUrl ?: if (current.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${current.youtubeVideoId}" else ""
        MediaStreamResolver.invalidateCachedStream(src, current.youtubeVideoId)
        playSongInternal(
            song = current.copy(resolvedStreamUrl = null),
            expandPlayer = _playerState.value.isExpanded,
            qualityOverride = _playerState.value.activeQualityOverride,
            retryAttempt = 0,
            engineModeOverride = PlayerEngineMode.EXOPLAYER,
            bypassCache = true,
            targetHeightPxOverride = _playerState.value.activeQualityHeightPx
        )
    }

    @OptIn(UnstableApi::class)
    fun changeActivePlaybackQualityHeight(
        targetHeightPx: Int?,
        persistToSettings: Boolean = true,
        explicitQualityOverride: PreferredQuality? = null
    ) {
        val cleanTarget = targetHeightPx?.takeIf { it > 0 }
        val available = _playerState.value.availableQualityHeights
        val mappedQuality = explicitQualityOverride ?: preferredQualityForHeight(cleanTarget)
        val persistedHeight = if (mappedQuality == PreferredQuality.AUTO) null else (cleanTarget ?: mappedQuality.maxHeightPx)
        if (persistToSettings) {
            settingsManager.updateQualitySelection(mappedQuality, persistedHeight)
        }
        val effectivePlayHeight = if (mappedQuality == PreferredQuality.AUTO) {
            null
        } else if (persistedHeight != null && available.isNotEmpty()) {
            MediaStreamResolver.selectNearestAvailableHeight(available, persistedHeight) ?: persistedHeight
        } else {
            persistedHeight
        }
        val current = _playerState.value.currentSong ?: return
        snifferAttemptedForSongId = null
        autoLowestStartPendingForSongId = if (mappedQuality == PreferredQuality.AUTO && persistedHeight == null) {
            current.id
        } else {
            null
        }
        adaptiveUserCeilingHeightPx = persistedHeight ?: if (mappedQuality == PreferredQuality.AUTO) 1080 else mappedQuality.maxHeightPx
        lastAdaptiveQualitySwitchMs = System.currentTimeMillis()
        _playerState.update {
            it.copy(
                activeQualityOverride = mappedQuality,
                activeQualityHeightPx = persistedHeight
            )
        }
        applyQualityTrackParameters(
            quality = mappedQuality,
            targetHeightPx = effectivePlayHeight,
            startFromLowestIfAuto = mappedQuality == PreferredQuality.AUTO && persistedHeight == null
        )
        val label = if (effectivePlayHeight != null) {
            MediaStreamResolver.formatQualityHeightLabel(effectivePlayHeight)
        } else {
            PreferredQuality.AUTO.titleArabic
        }
        showSnackbar("تم ضبط جودة التشغيل على: $label 🎬")

        val player = _activePlayer.value
        val activeUri = player?.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
        val isHlsActive = activeUri.isNotBlank() && MediaStreamResolver.isHlsStreamUrl(activeUri)
        qualitySwitchJob?.cancel()

        if (current.id.startsWith("local_") || RahmaCatalog.isLocalMediaSong(current)) {
            return
        }

        val activeTrackHeights = player?.currentTracks?.let { extractExoPlayerVideoTrackInfo(it).first }.orEmpty()
        val hlsHasRequestedTrack = isHlsActive && (
            effectivePlayHeight == null ||
                activeTrackHeights.isEmpty() ||
                activeTrackHeights.contains(effectivePlayHeight)
            )

        // For HLS streams that contain the requested resolution: step smoothly without stopping playback!
        if (hlsHasRequestedTrack) {
            val fromH = _playerState.value.actualPlayingHeightPx
            if (fromH != null && effectivePlayHeight != null && fromH != effectivePlayHeight) {
                val sortedAsc = available.filter { it >= 144 }.distinct().sorted()
                val stepPath = if (effectivePlayHeight > fromH) {
                    sortedAsc.filter { it in (fromH + 1)..effectivePlayHeight }
                } else {
                    sortedAsc.filter { it in effectivePlayHeight until fromH }.sortedDescending()
                }
                if (stepPath.size > 1) {
                    qualitySwitchJob = viewModelScope.launch {
                        stepPath.forEachIndexed { idx, stepH ->
                            if (_playerState.value.currentSong?.id != current.id) return@launch
                            if (_playerState.value.activeQualityHeightPx != persistedHeight) return@launch
                            applyQualityTrackParameters(preferredQualityForHeight(stepH), stepH)
                            if (idx < stepPath.lastIndex) {
                                delay(750L)
                            }
                        }
                    }
                }
            }
            return
        }

        val sourceUrl = current.externalUrl
            ?: if (current.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${current.youtubeVideoId}" else ""
        if (sourceUrl.isBlank() && current.youtubeVideoId.isBlank()) return

        // Keep video playing continuously while resolving & verifying the new quality in the background!
        qualitySwitchJob = viewModelScope.launch {
            val candidateHeightsToTry = buildList<Int?> {
                add(effectivePlayHeight)
                if (effectivePlayHeight != null) {
                    available
                        .filter { it != effectivePlayHeight }
                        .sortedWith(
                            compareBy<Int> { kotlin.math.abs(it - effectivePlayHeight) }
                                .thenBy { if (it <= effectivePlayHeight) 0 else 1 }
                        )
                        .forEach { add(it) }
                }
            }
            var resolvedResult: com.example.data.remote.ResolvedStreamResult? = null
            var bestFallbackResult: com.example.data.remote.ResolvedStreamResult? = null
            for (tryH in candidateHeightsToTry) {
                val qForTry = if (tryH != null) preferredQualityForHeight(tryH) else mappedQuality
                var candidateRes = withContext(Dispatchers.IO) {
                    withTimeoutOrNull(MediaStreamResolver.MAX_RESOLUTION_TIMEOUT_MS) {
                        MediaStreamResolver.resolvePlayableStream(
                            sourceUrl = sourceUrl,
                            videoIdHint = current.youtubeVideoId,
                            preferredQuality = qForTry,
                            bypassCache = false,
                            verifyNetworkStream = true,
                            requireVideoTrack = current.isShort || _playerState.value.isVideoMode,
                            targetHeightPx = tryH
                        )
                    }
                }
                val isValidFirst = candidateRes != null &&
                    !candidateRes.streamUrl.isNullOrBlank() &&
                    MediaStreamResolver.isDirectMediaUri(candidateRes.streamUrl) &&
                    !MediaStreamResolver.isResultExpired(candidateRes)
                val heightMatchedFirst = isValidFirst && (
                    tryH == null ||
                        candidateRes?.actualHeightPx == tryH ||
                        (MediaStreamResolver.isHlsStreamUrl(candidateRes?.streamUrl.orEmpty()) &&
                            (candidateRes?.availableQualityHeights.orEmpty().isEmpty() ||
                                candidateRes?.availableQualityHeights.orEmpty().contains(tryH)))
                    )
                if (isValidFirst && !heightMatchedFirst && bestFallbackResult == null) {
                    bestFallbackResult = candidateRes
                }
                if (!heightMatchedFirst) {
                    // Retry fresh bypassing cached partial catalog so another client with exact tryH can serve it
                    val freshRes = withContext(Dispatchers.IO) {
                        withTimeoutOrNull(MediaStreamResolver.MAX_RESOLUTION_TIMEOUT_MS) {
                            MediaStreamResolver.resolvePlayableStream(
                                sourceUrl = sourceUrl,
                                videoIdHint = current.youtubeVideoId,
                                preferredQuality = qForTry,
                                bypassCache = true,
                                verifyNetworkStream = true,
                                requireVideoTrack = current.isShort || _playerState.value.isVideoMode,
                                targetHeightPx = tryH
                            )
                        }
                    }
                    if (freshRes != null && !freshRes.streamUrl.isNullOrBlank() &&
                        MediaStreamResolver.isDirectMediaUri(freshRes.streamUrl) &&
                        !MediaStreamResolver.isResultExpired(freshRes)
                    ) {
                        candidateRes = freshRes
                    }
                }
                if (candidateRes != null && !candidateRes.streamUrl.isNullOrBlank() &&
                    MediaStreamResolver.isDirectMediaUri(candidateRes.streamUrl) &&
                    !MediaStreamResolver.isResultExpired(candidateRes)
                ) {
                    resolvedResult = candidateRes
                    break
                }
            }
            val result = resolvedResult ?: bestFallbackResult ?: return@launch

            val nextUrl = result.streamUrl?.takeIf { MediaStreamResolver.isDirectMediaUri(it) } ?: return@launch
            val stillSameSong = _playerState.value.currentSong?.id == current.id
            val stillSameTarget = _playerState.value.activeQualityHeightPx == persistedHeight
            if (!stillSameSong || !stillSameTarget) return@launch

            val nextPairedAudio = result.pairedAudioUrl
            val currentPairedAudio = PairedAudioRegistry.getAudioUrl(current.resolvedStreamUrl.orEmpty())
            if (nextUrl == _playerState.value.currentSong?.resolvedStreamUrl && nextPairedAudio == currentPairedAudio) {
                _playerState.update { st ->
                    st.copy(
                        actualPlayingHeightPx = result.actualHeightPx.takeIf { it > 0 } ?: st.actualPlayingHeightPx
                    )
                }
                return@launch
            }

            // Prioritize exact-quality temporary session caching BEFORE swapping so ExoPlayer reads
            // the new resolution's header & live segment straight from local temporary cache with zero double-fetch!
            val preWarmPosMs = captureCurrentPlaybackPositionMs(_playerState.value)
            val liveDurMs = _activePlayer.value?.duration?.takeIf { it > 0L && it != C.TIME_UNSET }
                ?: (_playerState.value.durationSeconds.toLong() * 1000L)

            if (_playerState.value.currentSong?.id != current.id ||
                _playerState.value.activeQualityHeightPx != persistedHeight
            ) {
                return@launch
            }

            _playerState.update { st ->
                val mergedHeights = (st.availableQualityHeights + result.availableQualityHeights)
                    .filter { it >= 144 }
                    .distinct()
                    .sortedDescending()
                st.copy(
                    availableQualityHeights = mergedHeights,
                    actualPlayingHeightPx = result.actualHeightPx.takeIf { it > 0 } ?: st.actualPlayingHeightPx
                )
            }

            val active = _activePlayer.value
            if (active != null && active.playbackState != Player.STATE_IDLE) {
                PlaybackHeaderRegistry.registerHeaders(nextUrl, result.requestHeaders)
                nextPairedAudio?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                    PlaybackHeaderRegistry.registerHeaders(audioUrl, result.requestHeaders)
                }
                PairedAudioRegistry.register(nextUrl, nextPairedAudio)

                var playUri = nextUrl
                val targetCacheHeight = result.actualHeightPx.takeIf { it >= 144 } ?: effectivePlayHeight ?: 0
                if (SessionVideoCacheManager.isCacheableDirectStream(nextUrl)) {
                    val switchMediaKey = current.youtubeVideoId.ifBlank { sourceUrl.ifBlank { current.id } }
                    SessionVideoCacheManager.registerStreamQualityKey(nextUrl, switchMediaKey, targetCacheHeight, isAudio = false)
                    SessionVideoCacheManager.registerStreamQualityKey(nextPairedAudio, switchMediaKey, targetCacheHeight, isAudio = true)
                    val fastCached = SessionVideoCacheManager.startRollingWindowSessionCache(
                        context = getApplication(),
                        mediaKey = switchMediaKey,
                        qualityHeightPx = targetCacheHeight,
                        streamUrl = nextUrl,
                        pairedAudioUrl = nextPairedAudio,
                        requestHeaders = result.requestHeaders,
                        startPositionMs = preWarmPosMs,
                        durationMs = liveDurMs,
                        aheadWindowMs = SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS,
                        fastWaitMs = 0L,
                        requestedQualityHeightPx = persistedHeight ?: effectivePlayHeight ?: targetCacheHeight,
                        prioritizeForFastStart = true,
                        deferWriterUntilPlaybackReady = false,
                        allowHotSwapFullDownload = false
                    )
                    if (fastCached != null) {
                        playUri = fastCached.videoUri
                        PairedAudioRegistry.register(fastCached.videoUri, fastCached.pairedAudioUri)
                    }
                }

                if (_playerState.value.currentSong?.id != current.id ||
                    _playerState.value.activeQualityHeightPx != persistedHeight
                ) {
                    return@launch
                }

                val resumeMs = captureCurrentPlaybackPositionMs(_playerState.value)
                val wasPlaying = active.playWhenReady || active.isPlaying
                val isHls = !AppCacheManager.isLocalMediaUri(playUri) && MediaStreamResolver.isHlsStreamUrl(playUri)
                val updatedSong = current.copy(resolvedStreamUrl = playUri)
                val mediaItem = MediaSessionMetadataFactory.buildMediaItem(
                    song = updatedSong,
                    streamUri = playUri,
                    isHls = isHls,
                    context = getApplication(),
                    fallbackArtworkBytes = fallbackArtworkBytes
                )
                isSilentQualityTransitionActive = true
                silentQualityTransitionUntilMs = System.currentTimeMillis() + 2_200L
                _playerState.update { it.copy(currentSong = updatedSong, isBuffering = false) }
                active.setMediaItem(mediaItem, resumeMs)
                active.prepare()
                active.playWhenReady = wasPlaying
                if (wasPlaying) active.play()
                if (!AppCacheManager.isLocalMediaUri(playUri)) {
                    scheduleProactiveStreamRefresh(updatedSong, playUri, nextPairedAudio)
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun changeActivePlaybackQuality(quality: PreferredQuality, persistToSettings: Boolean = true) {
        val targetH = if (quality == PreferredQuality.AUTO) null else quality.maxHeightPx
        changeActivePlaybackQualityHeight(
            targetHeightPx = targetH,
            persistToSettings = persistToSettings,
            explicitQualityOverride = quality
        )
    }

    fun updatePlaybackQualityFromShorts(quality: PreferredQuality, heightPx: Int?) {
        val persistedHeight = if (quality == PreferredQuality.AUTO) null else (heightPx?.takeIf { it >= 144 } ?: quality.maxHeightPx)
        settingsManager.updateQualitySelection(quality, persistedHeight)
        _playerState.update {
            it.copy(
                activeQualityOverride = quality,
                activeQualityHeightPx = persistedHeight
            )
        }
    }

    fun lowerPlaybackQualityOneStep() {
        val state = _playerState.value
        if (state.availableQualityHeights.isNotEmpty()) {
            val currentH = state.activeQualityHeightPx
                ?: state.actualPlayingHeightPx
                ?: (state.activeQualityOverride ?: _uiState.value.settings.preferredQuality).maxHeightPx
            val nextLowerH = state.availableQualityHeights.filter { it < currentH }.maxOrNull()
            if (nextLowerH != null) {
                changeActivePlaybackQualityHeight(nextLowerH, persistToSettings = true)
            } else {
                showSnackbar("تم الوصول إلى أقل دقة متوفرة لهذا الفيديو")
            }
            return
        }
        val currentQuality = state.activeQualityOverride ?: _uiState.value.settings.preferredQuality
        val lowered = nextLowerQuality(currentQuality)
        changeActivePlaybackQuality(lowered, persistToSettings = true)
    }

    fun togglePlayPause() {
        val current = _playerState.value
        if (current.currentSong == null) return
        val player = _activePlayer.value
        val playerActivelyPlayingOrPreparedToPlay = player != null && (
            player.isPlaying || (
                player.playWhenReady &&
                    player.playbackState != Player.STATE_IDLE &&
                    player.playbackState != Player.STATE_ENDED
                )
            )
        val currentlyIntendedToPlay = current.isPlaying || current.playWhenReady || playerActivelyPlayingOrPreparedToPlay

        if (currentlyIntendedToPlay) {
            // Pause immediately — works smoothly even when minimized before playback has started!
            bufferingWatchdogJob?.cancel()
            val liveProgress = _playbackProgressState.value
            val posSec = (player?.currentPosition?.coerceAtLeast(0L)?.div(1000L))?.toInt()
                ?: maxOf(liveProgress.currentPositionSeconds, current.currentPositionSeconds)
            val pauseDurSec = maxOf(liveProgress.durationSeconds, current.durationSeconds, current.currentSong.durationSeconds)
            _playbackProgressState.update {
                it.copy(
                    currentPositionSeconds = posSec,
                    durationSeconds = pauseDurSec
                )
            }
            _playerState.update {
                it.copy(
                    isPlaying = false,
                    playWhenReady = false,
                    isBuffering = false,
                    currentPositionSeconds = posSec,
                    durationSeconds = pauseDurSec
                )
            }
            if (player != null) {
                player.playWhenReady = false
                player.pause()
            }
            val effectivePausePos = if (settingsManager.isPlaybackNearCompletion(posSec, pauseDurSec)) 0 else posSec
            persistPlaybackPositionForSong(
                song = current.currentSong,
                positionSeconds = effectivePausePos,
                durationSeconds = pauseDurSec
            )
            settingsManager.saveLastPlayedSession(
                song = current.currentSong,
                positionSeconds = effectivePausePos,
                wasRunningBeforeExit = false,
                commitImmediately = true
            )
        } else {
            // Resume immediately — works whether restored minimized on startup, paused before start, paused while loading, ready, ended, or errored!
            val liveProgress = _playbackProgressState.value
            val resumePosSec = maxOf(liveProgress.currentPositionSeconds, current.currentPositionSeconds)
            val resumeDurSec = maxOf(liveProgress.durationSeconds, current.durationSeconds, current.currentSong.durationSeconds)
            userExplicitlyClosedPlayer = false
            _uiState.update {
                it.copy(
                    lastPlayedSong = current.currentSong,
                    highlightedLastPlayedSongId = null,
                    highlightedLastPlayedVideoId = null
                )
            }
            settingsManager.saveLastPlayedSession(
                song = current.currentSong,
                positionSeconds = resumePosSec,
                wasRunningBeforeExit = true
            )
            _playerState.update {
                it.copy(
                    playWhenReady = true,
                    playbackError = null
                )
            }
            if (current.isResolvingStream && streamResolutionJob?.isActive == true) {
                _playerState.update { it.copy(isBuffering = true) }
                return
            }
            if (player == null || current.playbackError != null || player.playbackState == Player.STATE_IDLE || player.currentMediaItem == null) {
                val restartFromBeginning = settingsManager.isPlaybackNearCompletion(
                    resumePosSec,
                    resumeDurSec
                )
                playSongInternal(
                    song = current.currentSong,
                    expandPlayer = current.isExpanded,
                    qualityOverride = current.activeQualityOverride,
                    retryAttempt = 0,
                    engineModeOverride = PlayerEngineMode.EXOPLAYER,
                    bypassCache = false,
                    startPositionMs = if (restartFromBeginning) 0L else resumePosSec.coerceAtLeast(0).toLong() * 1000L,
                    targetHeightPxOverride = current.activeQualityHeightPx
                )
            } else {
                if (player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(0L)
                }
                player.playWhenReady = true
                player.play()
            }
        }
    }

    fun seekTo(seconds: Int) {
        val maxDuration = maxOf(_playbackProgressState.value.durationSeconds, _playerState.value.durationSeconds, 1)
        val clamped = seconds.coerceIn(0, maxDuration)
        val targetMs = clamped * 1000L
        val durMs = maxDuration.toLong() * 1000L
        val activePlayerNow = _activePlayer.value
        val prevPosMs = activePlayerNow?.currentPosition?.coerceAtLeast(0L)
            ?: (_playbackProgressState.value.currentPositionSeconds * 1000L)
        val prevExoBufMs = maxOf(
            activePlayerNow?.bufferedPosition?.coerceAtLeast(0L) ?: 0L,
            _playbackProgressState.value.bufferedPositionSeconds.toLong() * 1000L
        ).coerceAtMost(durMs)
        val seekingWithinBuffered = targetMs <= prevExoBufMs + 1_500L
        val retainedExoBufMs = if (seekingWithinBuffered) maxOf(targetMs, prevExoBufMs) else targetMs

        pendingResumeSeekSongId = null
        pendingResumeSeekTargetMs = 0L
        lastKnownPlaybackPositionMs = targetMs
        withActivePlayer { seekTo(targetMs) }
        val activeSong = _playerState.value.currentSong
        val activeMediaKey = activeSong?.let { s ->
            s.youtubeVideoId.ifBlank { s.externalUrl?.takeIf { it.isNotBlank() } ?: s.id }
        }.orEmpty()
        if (activeMediaKey.isNotBlank()) {
            // Snapshot any ExoPlayer-buffered span before moving the playhead so rewinding retains it
            if (prevExoBufMs > prevPosMs + 500L) {
                SessionVideoCacheManager.updateRollingPlaybackPosition(
                    mediaKey = activeMediaKey,
                    currentPositionMs = minOf(prevPosMs, targetMs),
                    durationMs = durMs,
                    exoBufferedPositionMs = prevExoBufMs
                )
            }
            SessionVideoCacheManager.updateRollingPlaybackPosition(
                mediaKey = activeMediaKey,
                currentPositionMs = targetMs,
                durationMs = durMs,
                exoBufferedPositionMs = if (seekingWithinBuffered) retainedExoBufMs else -1L
            )
        }
        val activeUriNow = activePlayerNow?.currentMediaItem?.localConfiguration?.uri?.toString()
            ?: activeSong?.resolvedStreamUrl.orEmpty()
        val isLocalOrFully = AppCacheManager.isLocalMediaUri(activeUriNow) ||
            (activeSong != null && RahmaCatalog.isLocalMediaSong(activeSong))
        val rollingSnapshot = SessionVideoCacheManager.rollingCacheState.value
        val effectiveBuffered = SessionVideoCacheManager.computeEffectiveBufferedFraction(
            currentPositionMs = targetMs,
            durationMs = durMs,
            exoBufferedPositionMs = retainedExoBufMs,
            rollingState = rollingSnapshot,
            expectedMediaKey = activeMediaKey.takeIf { it.isNotBlank() },
            isLocalOrFullyCached = isLocalOrFully
        )
        val bufferedPosSec = if (isLocalOrFully) maxDuration else (effectiveBuffered * maxDuration).toInt().coerceIn(clamped, maxDuration)
        val targetAheadMs = (targetMs + SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS).coerceAtMost(durMs)
        val effectiveHorizonMs = (effectiveBuffered * durMs).toLong()
        val cachingNow = !isLocalOrFully && (
            rollingSnapshot?.takeIf { it.mediaKey == activeMediaKey }?.isActivelyCaching == true ||
                (effectiveBuffered < 0.995f && effectiveHorizonMs + 1_500L < targetAheadMs)
            )
        _playbackProgressState.value = PlaybackProgressUiState(
            currentPositionSeconds = clamped,
            durationSeconds = maxDuration,
            bufferedPositionSeconds = bufferedPosSec,
            bufferedFraction = effectiveBuffered,
            isCachingPlaybackAhead = cachingNow
        )
        _playerState.update { st ->
            st.copy(
                currentPositionSeconds = clamped,
                durationSeconds = maxDuration,
                bufferedFraction = effectiveBuffered,
                bufferedPositionSeconds = bufferedPosSec,
                isCachingPlaybackAhead = cachingNow
            )
        }
        activeSong?.let { song ->
            persistPlaybackPositionForSong(
                song = song,
                positionSeconds = clamped,
                durationSeconds = maxDuration
            )
        }
    }

    fun previewSeekPositionForRollingCache(seconds: Int) {
        val st = _playerState.value
        val maxDuration = maxOf(_playbackProgressState.value.durationSeconds, st.durationSeconds, 1)
        val clamped = seconds.coerceIn(0, maxDuration)
        val previewMs = clamped * 1000L
        val activeSong = st.currentSong ?: return
        val activeMediaKey = activeSong.youtubeVideoId.ifBlank {
            activeSong.externalUrl?.takeIf { it.isNotBlank() } ?: activeSong.id
        }
        if (activeMediaKey.isBlank()) return
        val durMs = maxDuration.toLong() * 1000L
        val activePlayerNow = _activePlayer.value
        val prevExoBufMs = maxOf(
            activePlayerNow?.bufferedPosition?.coerceAtLeast(0L) ?: 0L,
            _playbackProgressState.value.bufferedPositionSeconds.toLong() * 1000L
        ).coerceAtMost(durMs)
        val retainedExoBufMs = if (previewMs <= prevExoBufMs + 1_500L) maxOf(previewMs, prevExoBufMs) else previewMs
        SessionVideoCacheManager.updateRollingPlaybackPosition(
            mediaKey = activeMediaKey,
            currentPositionMs = previewMs,
            durationMs = durMs,
            exoBufferedPositionMs = if (previewMs <= prevExoBufMs + 1_500L) retainedExoBufMs else -1L
        )
        val activeUriNow = activePlayerNow?.currentMediaItem?.localConfiguration?.uri?.toString()
            ?: activeSong.resolvedStreamUrl.orEmpty()
        val isLocalOrFully = AppCacheManager.isLocalMediaUri(activeUriNow) || RahmaCatalog.isLocalMediaSong(activeSong)
        val rollingSnapshot = SessionVideoCacheManager.rollingCacheState.value
        val effectiveBuffered = SessionVideoCacheManager.computeEffectiveBufferedFraction(
            currentPositionMs = previewMs,
            durationMs = durMs,
            exoBufferedPositionMs = retainedExoBufMs,
            rollingState = rollingSnapshot,
            expectedMediaKey = activeMediaKey,
            isLocalOrFullyCached = isLocalOrFully
        )
        val bufferedPosSec = if (isLocalOrFully) maxDuration else (effectiveBuffered * maxDuration).toInt().coerceIn(clamped, maxDuration)
        val targetAheadMs = (previewMs + SessionVideoCacheManager.ROLLING_CACHE_AHEAD_MS).coerceAtMost(durMs)
        val effectiveHorizonMs = (effectiveBuffered * durMs).toLong()
        val cachingNow = !isLocalOrFully && effectiveBuffered < 0.995f && effectiveHorizonMs + 1_500L < targetAheadMs
        _playerState.update { current ->
            current.copy(
                bufferedFraction = effectiveBuffered,
                bufferedPositionSeconds = bufferedPosSec,
                isCachingPlaybackAhead = cachingNow
            )
        }
    }

    fun skipForward10() {
        seekTo(_playerState.value.currentPositionSeconds + 10)
    }

    fun skipBackward10() {
        seekTo((_playerState.value.currentPositionSeconds - 10).coerceAtLeast(0))
    }

    fun setExpanded(expanded: Boolean) {
        if (!expanded) {
            upNextPreloadJob?.cancel()
            playerSocialFetchJob?.cancel()
            AppCacheManager.cancelScopeWork("player")
        }
        _playerState.update {
            it.copy(
                isExpanded = expanded,
                isFullscreen = if (expanded) it.isFullscreen else false
            )
        }
    }

    fun openCurrentlyPlayingInPlayer() {
        // Strictly open the player UI ONLY — NEVER restart playback, re-prepare, seek, or alter the progress bar!
        val current = _playerState.value.currentSong
        if (current != null) {
            pendingOpenNowPlayingFromNotification = false
            _uiState.update {
                it.copy(
                    isSearchResultsVisible = false,
                    isTopSearchExpanded = false
                )
            }
            setExpanded(true)
            return
        }

        val activePlayer = _activePlayer.value
        if (activePlayer != null && activePlayer.currentMediaItem != null) {
            val matched = resolveSongForActiveController(activePlayer)
            if (matched != null) {
                pendingOpenNowPlayingFromNotification = false
                val livePosSec = (activePlayer.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
                val liveDurSec = if (activePlayer.duration > 0L && activePlayer.duration != C.TIME_UNSET) {
                    (activePlayer.duration / 1000L).toInt()
                } else {
                    matched.durationSeconds.coerceAtLeast(livePosSec)
                }
                _playerState.update {
                    it.copy(
                        currentSong = matched,
                        isPlaying = activePlayer.isPlaying,
                        playWhenReady = activePlayer.playWhenReady,
                        isExpanded = true,
                        isFullscreen = false,
                        currentPositionSeconds = livePosSec,
                        durationSeconds = liveDurSec
                    )
                }
                _uiState.update {
                    it.copy(
                        lastPlayedSong = matched,
                        highlightedLastPlayedSongId = null,
                        highlightedLastPlayedVideoId = null,
                        isSearchResultsVisible = false,
                        isTopSearchExpanded = false
                    )
                }
                return
            }
        }

        if (activePlayer == null && RahmaPlaybackService.isServiceRunning) {
            // Wait for MediaController binding to finish and expand into the live running session untouched
            pendingOpenNowPlayingFromNotification = true
            connectMediaController()
            return
        }

        val snapshot = settingsManager.loadLastPlayedSession()
        val state = _uiState.value
        val targetSong = state.lastPlayedSong
            ?: snapshot?.song
            ?: state.recentPlayed.firstOrNull()?.song
        if (targetSong != null) {
            pendingOpenNowPlayingFromNotification = false
            val savedPosSec = if (snapshot?.song?.id == targetSong.id) {
                snapshot.positionSeconds.coerceAtLeast(0)
            } else {
                settingsManager.getPlaybackPosition(targetSong.id).coerceAtLeast(0)
            }
            _playerState.update {
                it.copy(
                    currentSong = targetSong,
                    isPlaying = false,
                    playWhenReady = false,
                    isBuffering = false,
                    isResolvingStream = false,
                    isExpanded = true,
                    isFullscreen = false,
                    currentPositionSeconds = savedPosSec,
                    durationSeconds = targetSong.durationSeconds.coerceAtLeast(savedPosSec)
                )
            }
            _uiState.update {
                it.copy(
                    lastPlayedSong = targetSong,
                    isSearchResultsVisible = false,
                    isTopSearchExpanded = false
                )
            }
        } else {
            pendingOpenNowPlayingFromNotification = true
        }
    }

    fun toggleVideoAudioMode() {
        val next = !_playerState.value.isVideoMode
        settingsManager.setDefaultVideoMode(next)
        _playerState.update { it.copy(isVideoMode = next) }
    }

    fun toggleLyricsExpanded() {
        val next = !_playerState.value.isLyricsExpanded
        settingsManager.updatePlayerLyricsExpanded(next)
        _playerState.update { it.copy(isLyricsExpanded = next) }
    }

    private fun sendVoiceAndSpeedCommand(
        speed: Float,
        effect: AudioVoiceEffect,
        toneSlider: Float = _playerState.value.voiceToneSlider,
        echoStrength: Int = _playerState.value.echoStrengthPercent,
        echoSpace: Int = _playerState.value.echoSpacePercent
    ) {
        val controller = _activePlayer.value as? MediaController ?: return
        val args = Bundle().apply {
            putString(RahmaPlaybackService.EXTRA_VOICE_EFFECT, effect.name)
            putFloat(RahmaPlaybackService.EXTRA_PLAYBACK_SPEED, speed)
            putFloat(RahmaPlaybackService.EXTRA_VOICE_TONE_SLIDER, AudioVoiceEffect.clampToneSlider(toneSlider))
            putInt(RahmaPlaybackService.EXTRA_ECHO_STRENGTH, AudioVoiceEffect.clampEchoPercent(echoStrength))
            putInt(RahmaPlaybackService.EXTRA_ECHO_SPACE, AudioVoiceEffect.clampEchoPercent(echoSpace))
        }
        runCatching {
            controller.sendCustomCommand(
                SessionCommand(RahmaPlaybackService.CUSTOM_COMMAND_SET_VOICE_EFFECT, Bundle.EMPTY),
                args
            )
        }
    }

    fun cyclePlaybackSpeed() {
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val currentSpeed = _playerState.value.playbackSpeed
        val idx = speeds.indexOfFirst { kotlin.math.abs(it - currentSpeed) < 0.05f }
        val nextIndex = if (idx >= 0) (idx + 1) % speeds.size else speeds.indexOf(1.0f)
        setPlaybackSpeed(speeds[nextIndex])
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = ((kotlin.math.round(speed.coerceIn(0.25f, 3.0f) * 20f)) / 20f)
        withActivePlayer { setPlaybackSpeed(clamped) }
        sendVoiceAndSpeedCommand(clamped, _playerState.value.voiceEffect)
        _playerState.update { it.copy(playbackSpeed = clamped) }
        settingsManager.setDefaultPlaybackSpeed(clamped)
    }

    fun setAudioVoiceEffect(effect: AudioVoiceEffect) {
        val currentState = _playerState.value
        val savedTone = currentState.voiceToneSlider
        if (effect.isToneEffect) {
            val effectiveTone = when {
                kotlin.math.abs(savedTone) > 0.02f -> savedTone
                effect == AudioVoiceEffect.HIGH_PITCH -> 0.45f
                else -> -0.45f
            }
            val (_, linkedSpeed) = AudioVoiceEffect.computeTonePitchAndSpeed(effectiveTone)
            val snappedSpeed = ((kotlin.math.round(linkedSpeed * 100f)) / 100f).coerceIn(0.25f, 3.0f)
            val resolvedEffect = AudioVoiceEffect.toneEffectForSlider(effectiveTone)
            withActivePlayer { setPlaybackSpeed(snappedSpeed) }
            _playerState.update {
                it.copy(
                    voiceEffect = resolvedEffect,
                    voiceToneSlider = effectiveTone,
                    playbackSpeed = snappedSpeed
                )
            }
            settingsManager.updateVoiceToneSlider(effectiveTone)
            settingsManager.updateDefaultVoiceEffect(resolvedEffect)
            settingsManager.setDefaultPlaybackSpeed(snappedSpeed)
            sendVoiceAndSpeedCommand(snappedSpeed, resolvedEffect, toneSlider = effectiveTone)
            showSnackbar("تم تفعيل نوع الصوت: ${resolvedEffect.titleArabic} 🎙️")
            return
        }

        val nextSpeed = if (effect == AudioVoiceEffect.NORMAL && currentState.voiceEffect.isToneEffect) {
            1.0f
        } else {
            currentState.playbackSpeed
        }
        if (nextSpeed != currentState.playbackSpeed) {
            withActivePlayer { setPlaybackSpeed(nextSpeed) }
            settingsManager.setDefaultPlaybackSpeed(nextSpeed)
        }
        _playerState.update { it.copy(voiceEffect = effect, playbackSpeed = nextSpeed) }
        settingsManager.updateDefaultVoiceEffect(effect)
        sendVoiceAndSpeedCommand(nextSpeed, effect)
        showSnackbar("تم تفعيل نوع الصوت: ${effect.titleArabic} 🎙️")
    }

    fun updateVoiceToneSlider(rawSliderValue: Float) {
        val clamped = AudioVoiceEffect.clampToneSlider(rawSliderValue)
        val snapped = if (kotlin.math.abs(clamped) < 0.03f) 0f else clamped
        val (_, linkedSpeed) = AudioVoiceEffect.computeTonePitchAndSpeed(snapped)
        val roundedSpeed = ((kotlin.math.round(linkedSpeed * 100f)) / 100f).coerceIn(0.25f, 3.0f)
        val resolvedEffect = AudioVoiceEffect.toneEffectForSlider(snapped)

        withActivePlayer { setPlaybackSpeed(roundedSpeed) }
        _playerState.update {
            it.copy(
                voiceToneSlider = snapped,
                voiceEffect = resolvedEffect,
                playbackSpeed = roundedSpeed
            )
        }
        settingsManager.updateVoiceToneSlider(snapped)
        settingsManager.updateDefaultVoiceEffect(resolvedEffect)
        settingsManager.setDefaultPlaybackSpeed(roundedSpeed)
        sendVoiceAndSpeedCommand(
            speed = roundedSpeed,
            effect = resolvedEffect,
            toneSlider = snapped
        )
    }

    fun resetVoiceToneSlider() {
        withActivePlayer { setPlaybackSpeed(1.0f) }
        _playerState.update {
            it.copy(
                voiceToneSlider = AudioVoiceEffect.DEFAULT_TONE_SLIDER,
                voiceEffect = AudioVoiceEffect.NORMAL,
                playbackSpeed = 1.0f
            )
        }
        settingsManager.resetVoiceToneSlider()
        sendVoiceAndSpeedCommand(
            speed = 1.0f,
            effect = AudioVoiceEffect.NORMAL,
            toneSlider = AudioVoiceEffect.DEFAULT_TONE_SLIDER
        )
        showSnackbar("تمت إعادة ضبط النبرة والسرعة للمنتصف ✓")
    }

    fun updateEchoSettings(strengthPercent: Int, spacePercent: Int) {
        val clampedStrength = AudioVoiceEffect.clampEchoPercent(strengthPercent)
        val clampedSpace = AudioVoiceEffect.clampEchoPercent(spacePercent)
        val currentSpeed = _playerState.value.playbackSpeed
        _playerState.update {
            it.copy(
                voiceEffect = AudioVoiceEffect.ECHO,
                echoStrengthPercent = clampedStrength,
                echoSpacePercent = clampedSpace
            )
        }
        settingsManager.updateEchoSettings(clampedStrength, clampedSpace)
        settingsManager.updateDefaultVoiceEffect(AudioVoiceEffect.ECHO)
        sendVoiceAndSpeedCommand(
            speed = currentSpeed,
            effect = AudioVoiceEffect.ECHO,
            echoStrength = clampedStrength,
            echoSpace = clampedSpace
        )
    }

    fun resetEchoSettings() {
        val defStrength = AudioVoiceEffect.DEFAULT_ECHO_STRENGTH
        val defSpace = AudioVoiceEffect.DEFAULT_ECHO_SPACE
        val currentState = _playerState.value
        _playerState.update {
            it.copy(
                echoStrengthPercent = defStrength,
                echoSpacePercent = defSpace
            )
        }
        settingsManager.resetEchoSettings()
        if (currentState.voiceEffect == AudioVoiceEffect.ECHO) {
            sendVoiceAndSpeedCommand(
                speed = currentState.playbackSpeed,
                effect = AudioVoiceEffect.ECHO,
                echoStrength = defStrength,
                echoSpace = defSpace
            )
        }
        showSnackbar("تمت إعادة ضبط إعدادات الصدى ✓")
    }

    fun toggleLoop() {
        val nextLoop = !_playerState.value.isLooping
        withActivePlayer {
            repeatMode = if (nextLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        }
        settingsManager.updateAutoRepeat(nextLoop)
        settingsManager.updateAutoShuffle(false)
        if (!nextLoop) {
            settingsManager.updateAutoPlayNext(true)
        }
        _playerState.update {
            it.copy(
                isLooping = nextLoop,
                isShuffle = false
            )
        }
        showSnackbar(
            if (nextLoop) "تم تفعيل تكرار المقطع الحالي 🔂"
            else "تم إيقاف التكرار • سيتم تشغيل الفيديو التالي تلقائياً ⏭️"
        )
    }

    fun toggleShuffle() {
        val nextShuffle = !_playerState.value.isShuffle
        withActivePlayer {
            repeatMode = Player.REPEAT_MODE_OFF
        }
        settingsManager.updateAutoShuffle(nextShuffle)
        if (nextShuffle) {
            settingsManager.updateAutoRepeat(false)
            settingsManager.updateAutoPlayNext(true)
        }
        _playerState.update {
            it.copy(
                isShuffle = nextShuffle,
                isLooping = if (nextShuffle) false else it.isLooping
            )
        }
        showSnackbar(if (nextShuffle) "تم تفعيل التشغيل العشوائي 🔀" else "تم إيقاف التشغيل العشوائي")
    }

    fun selectPlayNextMode() {
        withActivePlayer {
            repeatMode = Player.REPEAT_MODE_OFF
        }
        settingsManager.updateAutoRepeat(false)
        settingsManager.updateAutoShuffle(false)
        settingsManager.updateAutoPlayNext(true)
        _playerState.update {
            it.copy(
                isLooping = false,
                isShuffle = false
            )
        }
        showSnackbar("تم تفعيل تشغيل التالي تلقائياً ⏭️")
    }

    fun disableRepeatAndAutoNext() {
        withActivePlayer {
            repeatMode = Player.REPEAT_MODE_OFF
        }
        settingsManager.updateAutoRepeat(false)
        settingsManager.updateAutoShuffle(false)
        settingsManager.updateAutoPlayNext(false)
        _playerState.update {
            it.copy(
                isLooping = false,
                isShuffle = false
            )
        }
        showSnackbar("تم إيقاف التكرار والتشغيل التلقائي")
    }

    fun setQueueSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        _playerState.update { it.copy(queueSongs = songs) }
    }

    fun updatePlayerSuggestionFilter(filterKey: String) {
        settingsManager.updatePlayerSuggestionFilterKey(filterKey)
        _uiState.update { it.copy(settings = settingsManager.settings.value) }
    }

    fun syncPlayerQueueFromSuggestionFilter(currentSong: Song, filteredSongs: List<Song>) {
        val syncedQueue = buildList {
            add(currentSong)
            filteredSongs.forEach { candidate ->
                if (candidate.id != currentSong.id && none { it.id == candidate.id }) {
                    add(candidate)
                }
            }
        }
        val currentQueue = _playerState.value.queueSongs
        if (currentQueue.size == syncedQueue.size &&
            currentQueue.indices.all { idx -> currentQueue[idx].id == syncedQueue[idx].id }
        ) {
            return
        }
        _playerState.update { it.copy(queueSongs = syncedQueue) }
    }

    fun reorderQueue(fromIndex: Int, toIndex: Int) {
        _playerState.update { state ->
            val baseList = state.queueSongs.ifEmpty {
                _uiState.value.songs.ifEmpty { _uiState.value.allSongs }
            }.toMutableList()
            if (fromIndex !in baseList.indices || toIndex !in baseList.indices || fromIndex == toIndex) {
                return@update state
            }
            val moved = baseList.removeAt(fromIndex)
            baseList.add(toIndex, moved)
            state.copy(queueSongs = baseList)
        }
    }

    fun playNextSong() {
        if (prayerCoordinator.runtimeState.value.isBlockingAutoPlayNext) return
        val current = _playerState.value.currentSong ?: return
        val allSongs = _playerState.value.queueSongs.ifEmpty {
            _uiState.value.songs.ifEmpty { _uiState.value.allSongs }
        }
        if (allSongs.isEmpty()) return
        if (_playerState.value.isShuffle && allSongs.size > 1) {
            val candidates = allSongs.filter { it.id != current.id }
            val randomSong = candidates.random()
            playSong(
                randomSong,
                expandPlayer = _playerState.value.isExpanded,
                explicitQueue = allSongs,
                preserveBaseSuggestionQueue = true
            )
            return
        }
        val currentIndex = allSongs.indexOfFirst { it.id == current.id }
        val nextSong = when {
            currentIndex != -1 && currentIndex + 1 < allSongs.size -> allSongs[currentIndex + 1]
            allSongs.size > 1 -> allSongs[0]
            else -> return
        }
        playSong(
            nextSong,
            expandPlayer = _playerState.value.isExpanded,
            explicitQueue = allSongs,
            preserveBaseSuggestionQueue = true
        )
    }

    fun playPreviousSong() {
        val current = _playerState.value.currentSong ?: return
        val allSongs = _playerState.value.queueSongs.ifEmpty {
            _uiState.value.songs.ifEmpty { _uiState.value.allSongs }
        }
        if (allSongs.isEmpty()) return
        val currentIndex = allSongs.indexOfFirst { it.id == current.id }
        if (currentIndex > 0) {
            playSong(
                allSongs[currentIndex - 1],
                expandPlayer = _playerState.value.isExpanded,
                explicitQueue = allSongs,
                preserveBaseSuggestionQueue = true
            )
        } else if (allSongs.size > 1) {
            playSong(
                allSongs.last(),
                expandPlayer = _playerState.value.isExpanded,
                explicitQueue = allSongs,
                preserveBaseSuggestionQueue = true
            )
        } else {
            seekTo(0)
        }
    }

    fun closePlayer() {
        userExplicitlyClosedPlayer = true
        val closingSong = _playerState.value.currentSong
        val liveProgress = _playbackProgressState.value
        val livePosSec = maxOf(
            ((_activePlayer.value?.currentPosition?.coerceAtLeast(0L) ?: 0L) / 1000L).toInt(),
            liveProgress.currentPositionSeconds,
            _playerState.value.currentPositionSeconds
        )
        if (closingSong != null) {
            val closingDurSec = maxOf(liveProgress.durationSeconds, _playerState.value.durationSeconds, closingSong.durationSeconds)
            val effectiveClosingPos = if (settingsManager.isPlaybackNearCompletion(livePosSec, closingDurSec)) 0 else livePosSec
            persistPlaybackPositionForSong(
                song = closingSong,
                positionSeconds = effectiveClosingPos,
                durationSeconds = closingDurSec
            )
            settingsManager.saveLastPlayedSession(
                song = closingSong,
                positionSeconds = effectiveClosingPos,
                wasRunningBeforeExit = false,
                commitImmediately = true
            )
            _uiState.update {
                it.copy(
                    lastPlayedSong = closingSong,
                    highlightedLastPlayedSongId = closingSong.id,
                    highlightedLastPlayedVideoId = closingSong.youtubeVideoId.takeIf { id -> id.isNotBlank() }
                )
            }
        }
        streamResolutionJob?.cancel()
        bufferingWatchdogJob?.cancel()
        preExpiryRefreshJob?.cancel()
        adaptiveQualityMonitorJob?.cancel()
        silentRecoveryRetryJob?.cancel()
        qualitySwitchJob?.cancel()
        qualityCatalogEnrichmentJob?.cancel()
        upNextPreloadJob?.cancel()
        playerSocialFetchJob?.cancel()
        SessionVideoCacheManager.stopRollingWindowCache()
        AppCacheManager.cancelScopeWork("player")
        _activePlayer.value?.let { player ->
            runCatching {
                player.playWhenReady = false
                player.pause()
                player.stop()
                player.clearMediaItems()
            }
        }
        fallbackExoPlayer?.let { fallback ->
            runCatching {
                fallback.playWhenReady = false
                fallback.pause()
                fallback.stop()
                fallback.clearMediaItems()
            }
        }
        _playbackProgressState.value = PlaybackProgressUiState()
        _playerState.update {
            PlayerUiState(currentSong = null, isPlaying = false, playWhenReady = false, isExpanded = false)
        }
    }

    private fun restoreLastPlayedSessionOnStartup() {
        val snapshot = runCatching { settingsManager.loadLastPlayedSession() }.getOrNull() ?: return
        val restoredSong = snapshot.song
        val savedPos = snapshot.positionSeconds.coerceAtLeast(0)
        if (snapshot.wasRunningBeforeExit) {
            val restoredDur = restoredSong.durationSeconds.coerceAtLeast(savedPos)
            _playbackProgressState.value = PlaybackProgressUiState(
                currentPositionSeconds = savedPos,
                durationSeconds = restoredDur
            )
            // User exited without stopping playback: keep last video remembered in MiniPlayer, minimized & paused
            _playerState.update {
                it.copy(
                    currentSong = restoredSong,
                    isPlaying = false,
                    playWhenReady = false,
                    isBuffering = false,
                    isResolvingStream = false,
                    isExpanded = false,
                    isFullscreen = false,
                    currentPositionSeconds = savedPos,
                    durationSeconds = restoredDur
                )
            }
            _uiState.update {
                it.copy(
                    lastPlayedSong = restoredSong,
                    highlightedLastPlayedSongId = null,
                    highlightedLastPlayedVideoId = null
                )
            }
        } else {
            // User stopped/paused/closed video before exiting: highlight last played video card with a subtle border
            _uiState.update {
                it.copy(
                    lastPlayedSong = restoredSong,
                    highlightedLastPlayedSongId = restoredSong.id,
                    highlightedLastPlayedVideoId = restoredSong.youtubeVideoId.takeIf { id -> id.isNotBlank() }
                )
            }
        }
    }

    fun persistPlaybackSessionOnAppBackground() {
        val state = _playerState.value
        val activeSong = state.currentSong ?: return
        val player = _activePlayer.value
        val liveProgress = _playbackProgressState.value
        val livePosSec = if (player != null && player.currentPosition > 0L) {
            (player.currentPosition / 1000L).toInt().coerceAtLeast(0)
        } else {
            maxOf(liveProgress.currentPositionSeconds, state.currentPositionSeconds).coerceAtLeast(0)
        }
        val activeDurSec = maxOf(liveProgress.durationSeconds, state.durationSeconds, activeSong.durationSeconds)
        val effectivePosSec = if (settingsManager.isPlaybackNearCompletion(livePosSec, activeDurSec)) 0 else livePosSec
        val wasRunning = (player?.isPlaying == true) || state.isPlaying || state.playWhenReady
        persistPlaybackPositionForSong(
            song = activeSong,
            positionSeconds = effectivePosSec,
            durationSeconds = activeDurSec
        )
        settingsManager.saveLastPlayedSession(
            song = activeSong,
            positionSeconds = effectivePosSec,
            wasRunningBeforeExit = wasRunning,
            commitImmediately = true
        )
    }

    fun resumeLastPlayedVideo(preferLibraryDownloads: Boolean = false) {
        val currentState = _playerState.value
        val ui = _uiState.value
        val snapshot = settingsManager.loadLastPlayedSession()
        val libraryDownloadCandidate: Song? = if (preferLibraryDownloads) {
            ui.downloads
                .filter { it.status == DownloadStatus.COMPLETED }
                .maxByOrNull { it.downloadedAt }
                ?.let { dl ->
                    ui.allSongs.firstOrNull {
                        it.id == dl.songId || (dl.youtubeVideoId.isNotBlank() && it.youtubeVideoId == dl.youtubeVideoId)
                    } ?: Song(
                        id = dl.songId,
                        title = dl.title,
                        arabicTitle = dl.title,
                        durationFormatted = dl.durationFormatted.ifBlank { "0:00" },
                        youtubeVideoId = dl.youtubeVideoId,
                        thumbnailUrl = dl.thumbnailLocalPath.ifBlank { dl.thumbnailUrl }.ifBlank { null },
                        externalUrl = dl.sourceUrl.ifBlank {
                            com.example.data.DownloadFolderManager.toPlayableUriString(dl.localFilePath)
                        },
                        localFilePath = dl.localFilePath.takeIf { it.isNotBlank() },
                        isShort = dl.isShort,
                        mediaType = if (dl.downloadType == DownloadType.AUDIO_ONLY) "AUDIO" else "VIDEO",
                        isVideoAvailable = dl.downloadType != DownloadType.AUDIO_ONLY
                    )
                }
        } else null

        val targetSong = currentState.currentSong
            ?: ui.lastPlayedSong
            ?: snapshot?.song
            ?: ui.recentPlayed.firstOrNull()?.song
            ?: libraryDownloadCandidate
            ?: ui.songs.firstOrNull()
            ?: ui.allSongs.firstOrNull()
            ?: return

        val player = _activePlayer.value
        if (currentState.currentSong?.id == targetSong.id &&
            player != null &&
            player.playbackState != Player.STATE_IDLE &&
            player.currentMediaItem != null
        ) {
            userExplicitlyClosedPlayer = false
            if (!player.isPlaying) {
                player.playWhenReady = true
                player.play()
            }
            _playerState.update { it.copy(isExpanded = true, playWhenReady = true) }
            _uiState.update {
                it.copy(
                    lastPlayedSong = targetSong,
                    highlightedLastPlayedSongId = null,
                    highlightedLastPlayedVideoId = null
                )
            }
            return
        }

        val rawSavedPosSec = when {
            currentState.currentSong?.id == targetSong.id && currentState.currentPositionSeconds > 0 ->
                currentState.currentPositionSeconds
            snapshot?.song?.id == targetSong.id && snapshot.positionSeconds > 0 ->
                snapshot.positionSeconds
            else -> getSavedPlaybackPositionSecondsForSong(targetSong).coerceAtLeast(0)
        }
        val savedPosSec = if (settingsManager.isPlaybackNearCompletion(rawSavedPosSec, targetSong.durationSeconds)) 0 else rawSavedPosSec
        playSong(
            song = targetSong,
            expandPlayer = true,
            startPositionMs = savedPosSec.toLong() * 1000L
        )
    }

    // Link Inspection, Auto-Correction & Pre-Flight Validation
    fun inspectPastedLink(rawInput: String) {
        val diag = LinkValidator.inspectLocally(rawInput, _uiState.value.settings)
        _uiState.update { it.copy(linkCheckState = diag) }
    }

    fun checkLinkBeforePlay(rawInput: String) {
        if (rawInput.isBlank()) {
            _uiState.update {
                it.copy(
                    linkCheckState = LinkDiagnosticResult(
                        status = LinkCheckStatus.INVALID,
                        exactReason = "يرجى لصق الرابط أولاً ليتم فحصه."
                    )
                )
            }
            return
        }
        val settings = _uiState.value.settings
        val local = LinkValidator.inspectLocally(rawInput, settings)
        _uiState.update {
            it.copy(
                linkCheckState = local.copy(status = LinkCheckStatus.CHECKING, exactReason = null)
            )
        }
        viewModelScope.launch {
            val checked = LinkValidator.checkLink(rawInput, _uiState.value.settings)
            _uiState.update { it.copy(linkCheckState = checked) }
        }
    }

    fun clearLinkCheckState() {
        _uiState.update { it.copy(linkCheckState = LinkDiagnosticResult()) }
    }

    fun allowCustomDomainFromLinkCheck(domain: String) {
        if (domain.isBlank()) return
        val added = settingsManager.addCustomLinkDomain(domain)
        if (added != null) {
            val currentCustom = _uiState.value.settings.customSourceConfig
            if (!currentCustom.enabled) {
                settingsManager.updateCustomSourceConfig(currentCustom.copy(enabled = true))
            }
            showSnackbar("تمت إضافة النطاق «$added» للمصادر المدعومة ✅")
            val candidate = _uiState.value.linkCheckState.correctedUrl.ifBlank {
                _uiState.value.linkCheckState.rawInput
            }
            if (candidate.isNotBlank()) {
                inspectPastedLink(candidate)
            }
        }
    }

    fun enableLinkSourceNow(detection: LinkSourceDetection) {
        when {
            detection.isCustomDomainMatch -> {
                val current = _uiState.value.settings.customSourceConfig
                settingsManager.updateCustomSourceConfig(current.copy(enabled = true))
            }
            detection.sourceType == LinkSourceType.OTHER -> {
                val current = _uiState.value.settings.externalLinksConfig
                settingsManager.updateExternalLinksConfig(current.copy(enabled = true))
            }
            else -> {
                settingsManager.setLinkSourceEnabled(detection.sourceType, true)
            }
        }
        showSnackbar("تم تفعيل مصدر «${detection.sourceLabelArabic}» ✅")
        val candidate = _uiState.value.linkCheckState.correctedUrl.ifBlank {
            _uiState.value.linkCheckState.rawInput
        }
        if (candidate.isNotBlank()) {
            checkLinkBeforePlay(candidate)
        }
    }

    // External Browser (Chrome / Default Browser) Launcher
    fun openUrlInExternalBrowser(rawUrl: String) {
        val cleanUrl = LinkValidator.unwrapRedirectWrapperUrl(rawUrl).trim().let {
            if (it.startsWith("http://", true) || it.startsWith("https://", true)) it else "https://$it"
        }
        val uri = runCatching { Uri.parse(cleanUrl) }.getOrNull() ?: return
        val context = getApplication<Application>()
        val chromeIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage("com.android.chrome")
        }
        val launchedChrome = runCatching {
            context.startActivity(chromeIntent)
            true
        }.getOrDefault(false)
        if (!launchedChrome) {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallbackIntent) }
                .onFailure { showSnackbar("تعذر العثور على متصفح لفتح الرابط") }
        }
    }

    fun openRahmaGoogleNewsInBrowser() {
        openUrlInExternalBrowser("https://news.google.com/search?q=%D8%B1%D8%AD%D9%85%D8%A9+%D8%B1%D9%8A%D8%A7%D8%B6&hl=ar")
    }

    // Admin Link Inspection, Live Preview & One-Time Import inside Settings
    fun previewImportLink(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(linkPreviewState = LinkPreviewState.Error("يرجى لصق الرابط أولاً للمعاينة")) }
            return
        }
        val settings = _uiState.value.settings
        val diagnostic = LinkValidator.inspectLocally(trimmed, settings)
        _uiState.update { it.copy(linkCheckState = diagnostic) }
        if (diagnostic.status == LinkCheckStatus.INVALID || diagnostic.status == LinkCheckStatus.UNSUPPORTED) {
            _uiState.update {
                it.copy(linkPreviewState = LinkPreviewState.Error(diagnostic.exactReason ?: "الرابط غير صالح"))
            }
            return
        }
        if (!diagnostic.isSourceEnabled) {
            _uiState.update {
                it.copy(
                    linkPreviewState = LinkPreviewState.Error(
                        "مصدر «${diagnostic.detection.sourceLabelArabic}» معطّل في الإعدادات"
                    )
                )
            }
            return
        }
        val corrected = diagnostic.correctedUrl
        _uiState.update { it.copy(linkPreviewState = LinkPreviewState.Loading(corrected)) }

        viewModelScope.launch {
            val meta = MediaStreamResolver.fetchLinkPreviewMetadata(corrected)
            val sourceConfig = LinkValidator.getSourceConfig(diagnostic.detection, settings)
            val isWebOnly = LinkValidator.isWebOnlyNonPlayableUrl(corrected) &&
                MediaStreamResolver.extractYouTubeId(corrected).isBlank() &&
                !MediaStreamResolver.isDirectMediaUri(corrected)
            val ytId = MediaStreamResolver.extractYouTubeId(corrected)
            val alreadyExists = _uiState.value.allSongs.any { existing ->
                val exUrl = existing.externalUrl?.let { LinkValidator.unwrapRedirectWrapperUrl(it) }.orEmpty()
                (ytId.isNotBlank() && existing.youtubeVideoId.equals(ytId, ignoreCase = true)) ||
                    (exUrl.isNotBlank() && exUrl.equals(corrected, ignoreCase = true))
            }
            val suggestedCategory = when {
                corrected.contains("/shorts/", ignoreCase = true) ||
                    corrected.contains("/reel/", ignoreCase = true) ||
                    diagnostic.detection.sourceType == LinkSourceType.TIKTOK -> SongCategory.REELS
                else -> sourceConfig.targetCategory
            }
            _uiState.update {
                it.copy(
                    linkPreviewState = LinkPreviewState.Ready(
                        correctedUrl = corrected,
                        title = meta.title?.takeIf { t -> t.isNotBlank() }
                            ?: "مقطع ${diagnostic.detection.sourceLabelArabic}",
                        thumbnailUrl = meta.thumbnailUrl
                            ?: if (ytId.isNotBlank()) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else null,
                        platformLabel = meta.platformLabel.ifBlank { diagnostic.detection.sourceLabelArabic },
                        channelName = meta.channelName?.takeIf { c -> c.isNotBlank() }
                            ?: diagnostic.detection.sourceLabelArabic,
                        suggestedCategory = suggestedCategory,
                        suggestedMediaType = sourceConfig.mediaType,
                        isWebOnly = isWebOnly,
                        isDuplicate = alreadyExists
                    )
                )
            }
        }
    }

    fun clearLinkPreview() {
        _uiState.update { it.copy(linkPreviewState = LinkPreviewState.Idle, linkCheckState = LinkDiagnosticResult()) }
    }

    fun importLinkAsAdmin(
        rawUrl: String,
        customTitle: String,
        targetCategory: SongCategory,
        mediaType: LocalMediaType
    ) {
        val settings = _uiState.value.settings
        val diagnostic = LinkValidator.inspectLocally(rawUrl, settings)
        if (diagnostic.status == LinkCheckStatus.INVALID || diagnostic.status == LinkCheckStatus.UNSUPPORTED) {
            showSnackbar(diagnostic.exactReason ?: "الرابط غير صالح")
            return
        }
        val normalized = diagnostic.correctedUrl
        val ytId = MediaStreamResolver.extractYouTubeId(normalized)
        val duplicate = _uiState.value.allSongs.any { existing ->
            val exUrl = existing.externalUrl?.let { LinkValidator.unwrapRedirectWrapperUrl(it) }.orEmpty()
            (ytId.isNotBlank() && existing.youtubeVideoId.equals(ytId, ignoreCase = true)) ||
                (exUrl.isNotBlank() && exUrl.equals(normalized, ignoreCase = true))
        }
        if (duplicate) {
            showSnackbar("هذا الرابط مضاف مسبقاً ولن يتم تكراره أو إعادة رفعه ✅")
            return
        }

        val readyPreview = _uiState.value.linkPreviewState as? LinkPreviewState.Ready
        val finalTitle = customTitle.trim()
            .ifBlank { readyPreview?.title?.takeIf { it.isNotBlank() } ?: "مقطع ${diagnostic.detection.sourceLabelArabic}" }
        val isShort = targetCategory == SongCategory.REELS ||
            normalized.contains("/shorts/", ignoreCase = true) ||
            normalized.contains("/reel/", ignoreCase = true)

        viewModelScope.launch {
            _uiState.update { it.copy(isImportingLink = true) }
            val meta = if (readyPreview != null && readyPreview.correctedUrl == normalized) {
                null
            } else {
                MediaStreamResolver.fetchLinkPreviewMetadata(normalized)
            }
            val thumb = readyPreview?.thumbnailUrl ?: meta?.thumbnailUrl
                ?: if (ytId.isNotBlank()) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else null
            val channel = readyPreview?.channelName ?: meta?.channelName ?: diagnostic.detection.sourceLabelArabic

            val entity = ImportedMediaEntity(
                id = "imp_${UUID.randomUUID().toString().take(8)}",
                title = finalTitle,
                sourceUrl = normalized,
                thumbnailUrl = thumb,
                platform = diagnostic.detection.sourceLabelArabic,
                videoId = ytId,
                isShort = isShort,
                description = "مستورد • $channel",
                channelName = channel,
                channelHandle = meta?.channelHandle.orEmpty(),
                categoryName = targetCategory.name,
                mediaType = mediaType.name
            )
            repository.saveImportedMedia(entity)
            _uiState.update {
                it.copy(
                    isImportingLink = false,
                    linkPreviewState = LinkPreviewState.Idle,
                    linkCheckState = LinkDiagnosticResult()
                )
            }
            showSnackbar("تمت إضافة «$finalTitle» إلى قسم ${targetCategory.displayName} بنجاح ✅")
        }
    }

    // Real External Link & Reel Import (YouTube, Instagram, TikTok, Facebook, Custom Sites, Direct Video URLs)
    fun playExternalUrl(url: String, saveAsReel: Boolean = false, playImmediately: Boolean = true) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return

        val settings = _uiState.value.settings
        val looksLikeSearchText = !trimmed.contains("://") && !trimmed.contains(".") && !trimmed.startsWith("www.")
        if (looksLikeSearchText) {
            triggerSmartSearch(trimmed)
            return
        }

        val diagnostic = LinkValidator.inspectLocally(trimmed, settings)
        _uiState.update { it.copy(linkCheckState = diagnostic) }

        if (diagnostic.status == LinkCheckStatus.INVALID || diagnostic.status == LinkCheckStatus.UNSUPPORTED) {
            showSnackbar(diagnostic.exactReason ?: "الرابط غير صالح أو غير مدعوم")
            return
        }
        if (!diagnostic.isSourceEnabled) {
            showSnackbar("مصدر «${diagnostic.detection.sourceLabelArabic}» معطّل في إعدادات مصدر الروابط")
            return
        }

        val normalized = diagnostic.correctedUrl
        val ytId = MediaStreamResolver.extractYouTubeId(normalized)
        if (ytId.isBlank() && !MediaStreamResolver.isDirectMediaUri(normalized) && LinkValidator.isWebOnlyNonPlayableUrl(normalized)) {
            openUrlInExternalBrowser(normalized)
            return
        }

        val sourceConfig = LinkValidator.getSourceConfig(diagnostic.detection, settings)
        val shouldAutoPlay = playImmediately && sourceConfig.autoPlay

        val lower = normalized.lowercase()
        val platform = diagnostic.detection.sourceLabelArabic
        val isShort = saveAsReel ||
            lower.contains("/shorts/") ||
            lower.contains("/reel/") ||
            lower.contains("tiktok.com") ||
            lower.contains("/share/r/")
        val targetCat = if (isShort) SongCategory.REELS else sourceConfig.targetCategory

        val defaultPlaybackQuality = settings.preferredQuality
        val defaultTargetHeightPx = if (defaultPlaybackQuality == PreferredQuality.AUTO) null else defaultPlaybackQuality.maxHeightPx
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingLink = true) }
            val resolved = withTimeoutOrNull(MediaStreamResolver.MAX_RESOLUTION_TIMEOUT_MS) {
                MediaStreamResolver.resolvePlayableStream(
                    sourceUrl = normalized,
                    videoIdHint = ytId,
                    preferredQuality = defaultPlaybackQuality,
                    requireVideoTrack = isShort,
                    targetHeightPx = defaultTargetHeightPx
                )
            } ?: com.example.data.remote.ResolvedStreamResult(
                pageUrl = normalized,
                fallbackEmbedUrl = if (ytId.isNotBlank()) MediaStreamResolver.buildMobileYouTubeWatchUrl(ytId) else normalized
            )
            _uiState.update { it.copy(isImportingLink = false) }

            val itemTitle = resolved.title?.takeIf { it.isNotBlank() } ?: "مقطع $platform"
            val itemId = "imp_${UUID.randomUUID().toString().take(8)}"
            val realChannel = resolved.channelName?.takeIf { it.isNotBlank() } ?: resolved.platformLabel
            val realHandle = resolved.channelHandle.orEmpty()

            val existingDuplicate = _uiState.value.allSongs.find { existing ->
                val exUrl = existing.externalUrl?.let { LinkValidator.unwrapRedirectWrapperUrl(it) }.orEmpty()
                (ytId.isNotBlank() && existing.youtubeVideoId.equals(ytId, ignoreCase = true)) ||
                    (exUrl.isNotBlank() && exUrl.equals(normalized, ignoreCase = true))
            }

            if (existingDuplicate == null) {
                val entity = ImportedMediaEntity(
                    id = itemId,
                    title = itemTitle,
                    sourceUrl = normalized,
                    thumbnailUrl = resolved.thumbnailUrl ?: if (ytId.isNotBlank()) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else null,
                    platform = resolved.platformLabel,
                    videoId = ytId,
                    isShort = isShort || resolved.isShort,
                    description = "مستورد من $realChannel",
                    channelName = realChannel,
                    channelHandle = realHandle,
                    categoryName = targetCat.name,
                    mediaType = sourceConfig.mediaType.name
                )
                repository.saveImportedMedia(entity)
            }

            if (shouldAutoPlay) {
                val directPlay = resolved.streamUrl?.takeIf {
                    MediaStreamResolver.isDirectMediaUri(it) && !MediaStreamResolver.isStreamUrlExpired(it)
                }
                if (directPlay != null) {
                    PlaybackHeaderRegistry.registerHeaders(directPlay, resolved.requestHeaders)
                    resolved.pairedAudioUrl?.takeIf { it.isNotBlank() }?.let { audioUrl ->
                        PlaybackHeaderRegistry.registerHeaders(audioUrl, resolved.requestHeaders)
                    }
                    PairedAudioRegistry.register(directPlay, resolved.pairedAudioUrl)
                }
                val song = existingDuplicate?.copy(
                    externalUrl = normalized,
                    youtubeVideoId = existingDuplicate.youtubeVideoId.ifBlank { ytId },
                    resolvedStreamUrl = directPlay ?: existingDuplicate.resolvedStreamUrl?.takeUnless { MediaStreamResolver.isStreamUrlExpired(it) }
                ) ?: Song(
                    id = itemId,
                    title = itemTitle,
                    arabicTitle = itemTitle,
                    category = targetCat,
                    durationSeconds = resolved.durationSeconds,
                    durationFormatted = if (isShort) "ريلز" else "مباشر",
                    viewsCount = resolved.platformLabel,
                    releaseYear = "مستورد",
                    description = "تشغيل مباشر من $realChannel",
                    lyrics = "القناة: $realChannel\nالرابط الأصلي:\n$normalized",
                    composer = realChannel,
                    lyricist = if (realHandle.isNotBlank()) realHandle else resolved.platformLabel,
                    isNewRelease = true,
                    youtubeVideoId = ytId,
                    thumbnailUrl = resolved.thumbnailUrl ?: if (ytId.isNotBlank()) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else null,
                    sourcePlatform = realChannel,
                    externalUrl = normalized,
                    resolvedStreamUrl = directPlay,
                    isShort = isShort || resolved.isShort,
                    isUserImported = true,
                    channelHandle = realHandle,
                    mediaType = sourceConfig.mediaType.name
                )
                snifferAttemptedForSongId = null
                forceStandardVideoPlayerForSongId = null
                if ((song.isPortraitVideo || isShort || resolved.isShort) && _uiState.value.settings.openPortraitVideosInShorts) {
                    openShortInVerticalPlayer(song)
                } else {
                    playSongInternal(
                        song = song,
                        expandPlayer = true,
                        qualityOverride = null,
                        retryAttempt = 0,
                        engineModeOverride = PlayerEngineMode.EXOPLAYER,
                        bypassCache = false
                    )
                }
                if (directPlay != null) {
                    showSnackbar("تم استخراج وتشغيل «$itemTitle» (${defaultPlaybackQuality.titleArabic}) 🎬")
                } else {
                    showSnackbar("جارٍ استخراج رابط التشغيل المباشر...")
                }
            } else if (playImmediately && !sourceConfig.autoPlay) {
                showSnackbar("تم حفظ «$itemTitle» (التشغيل التلقائي معطّل لهذا المصدر في الإعدادات) ✅")
            } else {
                showSnackbar("تمت إضافة «$itemTitle» بنجاح ✅")
            }
        }
    }

    fun deleteImportedMedia(id: String) {
        viewModelScope.launch {
            repository.deleteImportedMedia(id)
            showSnackbar("تم حذف المقطع المستورد")
        }
    }

    private fun resolveVideoIdForItem(itemId: String): String {
        _playerState.value.currentSong?.takeIf { it.id == itemId && it.youtubeVideoId.isNotBlank() }?.let {
            return it.youtubeVideoId
        }
        val state = _uiState.value
        (state.allSongs + state.smartSearchResults + state.favoriteSongs).firstOrNull { it.id == itemId && it.youtubeVideoId.isNotBlank() }?.let {
            return it.youtubeVideoId
        }
        (state.reels + state.homeReels + state.allRawReels).firstOrNull { it.id == itemId && it.youtubeVideoId.isNotBlank() }?.let {
            return it.youtubeVideoId
        }
        return when {
            itemId.startsWith("ch_") -> itemId.removePrefix("ch_")
            itemId.startsWith("yt_") && !itemId.startsWith("yt_short") -> itemId.removePrefix("yt_")
            else -> ""
        }
    }

    fun ensureVideoSocialDataLoaded(itemId: String, videoIdHint: String = "", fromShorts: Boolean = false) {
        val videoId = videoIdHint.ifBlank { resolveVideoIdForItem(itemId) }.trim()
        if (videoId.isBlank()) return
        val cacheKey = "$itemId|$videoId"
        if (!fetchedSocialVideoIds.add(cacheKey)) return
        val job = viewModelScope.launch {
            _uiState.update { it.copy(loadingCommentsIds = it.loadingCommentsIds + itemId) }
            try {
                val social = YouTubeSocialAndAccountService.fetchVideoDetailsAndComments(
                    videoId = videoId,
                    reelId = itemId,
                    oauthToken = youtubeAccessToken
                )
                if (social.comments.isNotEmpty()) {
                    remoteYouTubeComments.update { prev ->
                        prev + (itemId to social.comments)
                    }
                }
                remoteVideoSocialStats.update { prev ->
                    prev + (videoId to social)
                }
                _playerState.update { player ->
                    val cur = player.currentSong
                    if (cur != null && (cur.id == itemId || cur.youtubeVideoId == videoId)) {
                        player.copy(
                            currentSong = cur.copy(
                                likesCount = social.likesCountText.takeIf { it.isNotBlank() } ?: cur.likesCount,
                                dislikesCount = social.dislikesCountText.takeIf { it.isNotBlank() } ?: cur.dislikesCount,
                                viewsCount = social.viewsCountText.takeIf { it.isNotBlank() } ?: cur.viewsCount,
                                channelId = social.channelId.takeIf { it.isNotBlank() } ?: cur.channelId,
                                channelSubscribersCount = social.channelSubscribersText.takeIf { it.isNotBlank() } ?: cur.channelSubscribersCount,
                                channelAvatarUrl = social.channelAvatarUrl.takeIf { it.startsWith("http", true) } ?: cur.channelAvatarUrl,
                                channelHandle = social.channelHandle.takeIf { it.isNotBlank() } ?: cur.channelHandle,
                                description = social.description.takeIf { it.length > cur.description.length } ?: cur.description
                            )
                        )
                    } else player
                }
            } finally {
                _uiState.update { it.copy(loadingCommentsIds = it.loadingCommentsIds - itemId) }
            }
        }
        if (fromShorts) {
            shortsSocialFetchJob = job
        } else {
            playerSocialFetchJob = job
        }
    }

    // Real YouTube + Local Reel Comments & Persistent Likes
    fun observeReelComments(reelId: String): Flow<List<ReelComment>> {
        ensureVideoSocialDataLoaded(reelId)
        return combine(
            repository.getCommentsForReel(reelId),
            remoteYouTubeComments.map { it[reelId].orEmpty() }.distinctUntilChanged()
        ) { localComments, ytComments ->
            val merged = LinkedHashMap<String, ReelComment>()
            (localComments + ytComments).forEach { comment ->
                val dedupeKey = "${comment.authorName.trim()}|${comment.text.trim()}"
                if (!merged.containsKey(dedupeKey)) {
                    merged[dedupeKey] = comment
                }
            }
            merged.values.toList()
        }
    }

    fun addReelComment(reelId: String, text: String) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) return
        val auth = _uiState.value.authUser
        val author = auth?.youtubeChannelTitle?.ifBlank { auth.displayName }
            ?: Firebase.auth.currentUser?.displayName
            ?: "مستخدم التطبيق"
        viewModelScope.launch {
            repository.addReelComment(reelId, author, cleanText)
            val token = youtubeAccessToken
            val videoId = resolveVideoIdForItem(reelId)
            if (!token.isNullOrBlank() && videoId.isNotBlank()) {
                val posted = YouTubeSocialAndAccountService.postVideoComment(videoId, reelId, cleanText, token)
                if (posted != null) {
                    remoteYouTubeComments.update { prev ->
                        val existing = prev[reelId].orEmpty()
                        prev + (reelId to (listOf(posted) + existing))
                    }
                    showSnackbar("تم نشر تعليقك على يوتيوب ✅")
                }
            }
        }
    }

    fun toggleReelOrSongLike(id: String) {
        viewModelScope.launch {
            val isCurrentlyLiked = _uiState.value.likedIds.contains(id)
            repository.toggleReelLike(id, isCurrentlyLiked)
        }
    }

    private var subscribedNotifSyncJob: Job? = null
    private var lastSubscribedNotifSyncMs: Long = 0L

    private fun refreshSubscribedChannelsState() {
        val cloudSubs = cloudSubscribedChannelSummaries.value
        val ytSubs = _uiState.value.authUser?.youtubeSubscriptions.orEmpty()
        val localSubs = localSubscribedChannelSummaries.value.values.toList()
        val deduped = ChannelSubscriptionDeduplicator.deduplicateSummaries(
            cloudSubs + ytSubs + localSubs
        )
        _uiState.update { it.copy(subscribedChannels = deduped) }
        if (deduped.isNotEmpty()) {
            syncSubscribedChannelsNotifications(force = false)
        }
    }

    fun syncSubscribedChannelsNotifications(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSubscribedNotifSyncMs < 45_000L) return
        val subscribed = _uiState.value.subscribedChannels.filter {
            it.channelId.startsWith("UC") && it.channelId.length >= 16
        }
        if (subscribed.isEmpty() || _uiState.value.isOffline) return
        lastSubscribedNotifSyncMs = now
        subscribedNotifSyncJob?.cancel()
        subscribedNotifSyncJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            val appCtx = getApplication<Application>()
            val allowSystemNotif = _uiState.value.settings.newReleasesNotification
            for (channel in subscribed.take(15)) {
                val uploads = runCatching {
                    com.example.data.remote.OfficialChannelFeedService.fetchSubscribedChannelLatestUploads(
                        channelId = channel.channelId,
                        fallbackTitle = channel.title,
                        maxItems = 3
                    )
                }.getOrDefault(emptyList())
                val latest = uploads.firstOrNull() ?: continue
                val inserted = runCatching {
                    repository.insertSubscribedChannelNotificationIfNew(
                        videoId = latest.videoId,
                        songId = "yt_${latest.videoId}",
                        channelId = latest.channelId,
                        channelTitle = latest.channelTitle.ifBlank { channel.title },
                        videoTitle = latest.title,
                        publishedAtRaw = latest.publishedAtRaw,
                        publishedEpochMs = latest.publishedEpochMs,
                        thumbnailUrl = latest.thumbnailUrl,
                        linkedUrl = latest.watchUrl,
                        isUpcomingPremiere = latest.isUpcomingPremiere,
                        premiereStartTimeMs = latest.premiereStartTimeMs
                    )
                }.getOrDefault(false)
                if (inserted && allowSystemNotif) {
                    val accurateAgo = if (latest.isUpcomingPremiere) {
                        com.example.data.remote.PremiereMetadataParser.formatCountdownSummaryArabic(latest.premiereStartTimeMs)
                    } else {
                        RahmaRepository.formatAccuratePublishedAgoArabic(
                            rawPublishedAt = latest.publishedAtRaw,
                            publishedEpochMs = latest.publishedEpochMs
                        )
                    }
                    postSubscribedChannelUploadNotification(
                        context = appCtx,
                        videoId = latest.videoId,
                        channelTitle = latest.channelTitle.ifBlank { channel.title },
                        videoTitle = latest.title,
                        publishedAgo = accurateAgo,
                        watchUrl = latest.watchUrl,
                        isUpcomingPremiere = latest.isUpcomingPremiere,
                        premiereStartTimeMs = latest.premiereStartTimeMs
                    )
                }
            }
        }
    }

    fun refreshUpcomingPremiereNow() {
        val currentSong = _playerState.value.currentSong ?: return
        playSongInternal(
            song = currentSong.copy(isUpcomingPremiere = false, premiereStartTimeMs = 0L),
            expandPlayer = _playerState.value.isExpanded,
            qualityOverride = null,
            retryAttempt = 0,
            engineModeOverride = PlayerEngineMode.EXOPLAYER,
            bypassCache = true
        )
    }

    fun savePremiereReminder(song: Song) {
        val startMs = _playerState.value.premiereStartTimeMs.takeIf { it > 0L } ?: song.premiereStartTimeMs
        val ytId = song.youtubeVideoId.ifBlank { MediaStreamResolver.extractYouTubeId(song.externalUrl.orEmpty()) }
        val channelName = RahmaCatalog.displayChannelName(song).ifBlank { "القناة" }
        val watchUrl = song.externalUrl?.takeIf { it.isNotBlank() }
            ?: if (ytId.isNotBlank()) "https://www.youtube.com/watch?v=$ytId" else ""
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            runCatching {
                repository.insertSubscribedChannelNotificationIfNew(
                    videoId = ytId.ifBlank { song.id },
                    songId = song.id,
                    channelId = song.channelId,
                    channelTitle = channelName,
                    videoTitle = song.arabicTitle,
                    publishedAtRaw = "",
                    publishedEpochMs = startMs.takeIf { it > 0L },
                    thumbnailUrl = song.thumbnailUrl,
                    linkedUrl = watchUrl,
                    isUpcomingPremiere = true,
                    premiereStartTimeMs = startMs
                )
            }
        }
        val scheduleHint = if (startMs > 0L) {
            com.example.data.remote.PremiereMetadataParser.formatScheduledDateTimeArabic(startMs)
        } else {
            "عند بدء العرض الأول"
        }
        showSnackbar("تم تفعيل التذكير للعرض الأول ($scheduleHint) 🔔")
    }

    private fun postSubscribedChannelUploadNotification(
        context: Context,
        videoId: String,
        channelTitle: String,
        videoTitle: String,
        publishedAgo: String,
        watchUrl: String,
        isUpcomingPremiere: Boolean = false,
        premiereStartTimeMs: Long = 0L
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching {
            val channelId = "subscribed_channel_uploads_v1"
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(channelId) == null) {
                nm.createNotificationChannel(
                    android.app.NotificationChannel(
                        channelId,
                        "إشعارات القنوات المشترك بها",
                        android.app.NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "إشعار عند نشر فيديو جديد من القنوات المشترك بها"
                    }
                )
            }
            val openIntent = Intent(context, com.example.MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse(watchUrl)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPending = android.app.PendingIntent.getActivity(
                context,
                videoId.hashCode(),
                openIntent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            val isPremierePending = isUpcomingPremiere &&
                (premiereStartTimeMs <= 0L || premiereStartTimeMs > System.currentTimeMillis())
            val notifTitle = if (isPremierePending) {
                "🎬 عرض أول قادم • $channelTitle"
            } else {
                "$channelTitle: $videoTitle"
            }
            val bodyText = when {
                isPremierePending && premiereStartTimeMs > 0L -> {
                    val scheduleText = com.example.data.remote.PremiereMetadataParser.formatScheduledDateTimeArabic(premiereStartTimeMs)
                    "$videoTitle • $publishedAgo ($scheduleText)"
                }
                isPremierePending -> "$videoTitle • عرض أول مجدول بعد العد التنازلي"
                publishedAgo.isNotBlank() -> "تم النشر بواسطة $channelTitle • $publishedAgo"
                else -> "تم تحميل محتوى جديد بواسطة $channelTitle"
            }
            val notification = androidx.core.app.NotificationCompat.Builder(context, channelId)
                .setSmallIcon(com.example.R.drawable.ic_music_notification)
                .setContentTitle(notifTitle)
                .setContentText(bodyText)
                .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText("$videoTitle\n$bodyText"))
                .setAutoCancel(true)
                .setContentIntent(contentPending)
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_DEFAULT)
                .build()
            nm.notify(52000 + (videoId.hashCode() and 0x7FFF), notification)
        }
    }

    fun isChannelSubscribed(channelId: String, channelHandle: String, channelTitle: String): Boolean {
        val cleanId = channelId.trim()
        val cleanHandle = channelHandle.trim()
        val cleanTitle = channelTitle.trim()
        if (cleanId.isBlank() && cleanHandle.isBlank() && cleanTitle.isBlank()) return false

        val allKnownSubs = _uiState.value.subscribedChannels +
            cloudSubscribedChannelSummaries.value +
            _uiState.value.authUser?.youtubeSubscriptions.orEmpty() +
            localSubscribedChannelSummaries.value.values

        return allKnownSubs.any { existing ->
            ChannelSubscriptionDeduplicator.isSameChannel(
                aId = existing.channelId,
                aHandle = existing.handle,
                aTitle = existing.title,
                bId = cleanId,
                bHandle = cleanHandle,
                bTitle = cleanTitle
            )
        }
    }

    fun isChannelSubscribed(song: Song): Boolean {
        return isChannelSubscribed(
            channelId = song.channelId,
            channelHandle = song.channelHandle,
            channelTitle = RahmaCatalog.displayChannelName(song)
        )
    }

    fun toggleChannelSubscription(
        channelIdInput: String,
        channelHandleInput: String,
        channelTitleInput: String,
        avatarUrlInput: String? = null,
        subscriberCountInput: String = ""
    ) {
        val channelId = ChannelSubscriptionDeduplicator.normalizeChannelId(channelIdInput)
        val channelHandle = ChannelSubscriptionDeduplicator.normalizeHandle(channelHandleInput)
        val channelTitle = channelTitleInput.trim().ifBlank { channelHandle.ifBlank { "القناة" } }
        val canonicalKey = ChannelSubscriptionDeduplicator.canonicalChannelKey(channelId, channelHandle, channelTitle)
        val alreadyInFlight = synchronized(inFlightSubscriptionKeys) { !inFlightSubscriptionKeys.add(canonicalKey) }
        if (alreadyInFlight) return

        val resolvedAvatar = avatarUrlInput?.takeIf { it.startsWith("http", true) }
            ?: _uiState.value.channelState.takeIf {
                ChannelSubscriptionDeduplicator.isSameChannel(
                    aId = it.channelId,
                    aHandle = it.channelHandle,
                    aTitle = it.channelTitle,
                    bId = channelId,
                    bHandle = channelHandle,
                    bTitle = channelTitle
                )
            }?.avatarUrl
        val resolvedSubsText = subscriberCountInput.ifBlank {
            _uiState.value.channelState.takeIf {
                ChannelSubscriptionDeduplicator.isSameChannel(
                    aId = it.channelId,
                    aHandle = it.channelHandle,
                    aTitle = it.channelTitle,
                    bId = channelId,
                    bHandle = channelHandle,
                    bTitle = channelTitle
                )
            }?.subscriberCountText.orEmpty()
        }
        val auth = _uiState.value.authUser
        val existingYtSub = auth?.youtubeSubscriptions?.firstOrNull {
            ChannelSubscriptionDeduplicator.isSameChannel(
                aId = it.channelId,
                aHandle = it.handle,
                aTitle = it.title,
                bId = channelId,
                bHandle = channelHandle,
                bTitle = channelTitle
            )
        }
        val summary = YouTubeChannelSummary(
            channelId = channelId,
            title = channelTitle,
            handle = channelHandle,
            avatarUrl = resolvedAvatar,
            subscriberCountText = resolvedSubsText
        )
        val firebaseUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        val token = youtubeAccessToken
        val currentlySubscribed = isChannelSubscribed(channelId, channelHandle, channelTitle)

        viewModelScope.launch {
            try {
                if (currentlySubscribed) {
                    // Unsubscribe cleanly across local, YouTube OAuth, and Firestore (never leaving alias duplicates)
                    localSubscribedChannelSummaries.update { map ->
                        map.filterValues { !ChannelSubscriptionDeduplicator.isSameChannel(it, summary) }
                    }
                    localChannelSubscriptions.value = localSubscribedChannelSummaries.value.keys
                    settingsManager.saveSubscribedLocalFolders(
                        localSubscribedChannelSummaries.value.values.filter { it.channelId.startsWith("local_folder_") }
                    )
                    cloudSubscribedChannelSummaries.update { list ->
                        list.filterNot { ChannelSubscriptionDeduplicator.isSameChannel(it, summary) }
                    }
                    if (existingYtSub != null) {
                        _uiState.update { cur ->
                            cur.copy(
                                authUser = cur.authUser?.copy(
                                    youtubeSubscriptions = cur.authUser.youtubeSubscriptions.filterNot {
                                        ChannelSubscriptionDeduplicator.isSameChannel(it, summary)
                                    }
                                )
                            )
                        }
                    }
                    refreshSubscribedChannelsState()

                    if (!token.isNullOrBlank() && existingYtSub != null && existingYtSub.subscriptionId.isNotBlank()) {
                        YouTubeSocialAndAccountService.unsubscribeFromChannel(existingYtSub.subscriptionId, token)
                    }
                    if (!firebaseUid.isNullOrBlank() && !channelId.startsWith("local_folder_")) {
                        firebaseRepository.removeSubscription(
                            userId = firebaseUid,
                            channelId = channelId,
                            channelHandle = channelHandle,
                            channelTitle = channelTitle
                        )
                    }
                    showSnackbar("تم إلغاء الاشتراك من «$channelTitle»")
                } else {
                    // Subscribe once (remove any alias key first, then store single canonical entry)
                    var finalSummary = summary
                    val isLocalFolder = channelId.startsWith("local_folder_")
                    if (!isLocalFolder && !token.isNullOrBlank() && channelId.isNotBlank()) {
                        val created = YouTubeSocialAndAccountService.subscribeToChannel(channelId, token)
                        if (created != null) {
                            finalSummary = ChannelSubscriptionDeduplicator.mergeSummary(created, summary)
                            _uiState.update { cur ->
                                val filteredYt = cur.authUser?.youtubeSubscriptions.orEmpty()
                                    .filterNot { ChannelSubscriptionDeduplicator.isSameChannel(it, finalSummary) }
                                cur.copy(
                                    authUser = cur.authUser?.copy(
                                        youtubeSubscriptions = listOf(finalSummary) + filteredYt
                                    )
                                )
                            }
                        }
                    }
                    val finalKey = ChannelSubscriptionDeduplicator.canonicalChannelKey(
                        finalSummary.channelId,
                        finalSummary.handle,
                        finalSummary.title
                    )
                    localSubscribedChannelSummaries.update { map ->
                        val cleaned = map.filterValues { !ChannelSubscriptionDeduplicator.isSameChannel(it, finalSummary) }
                        cleaned + (finalKey to finalSummary)
                    }
                    localChannelSubscriptions.value = localSubscribedChannelSummaries.value.keys
                    settingsManager.saveSubscribedLocalFolders(
                        localSubscribedChannelSummaries.value.values.filter { it.channelId.startsWith("local_folder_") }
                    )
                    if (!isLocalFolder && !firebaseUid.isNullOrBlank()) {
                        cloudSubscribedChannelSummaries.update { list ->
                            ChannelSubscriptionDeduplicator.deduplicateSummaries(list + finalSummary)
                        }
                    }
                    refreshSubscribedChannelsState()

                    if (!isLocalFolder && !firebaseUid.isNullOrBlank()) {
                        firebaseRepository.upsertSubscription(
                            userId = firebaseUid,
                            channelId = finalSummary.channelId,
                            channelHandle = finalSummary.handle,
                            channelTitle = finalSummary.title,
                            avatarUrl = finalSummary.avatarUrl,
                            subscriberCountText = finalSummary.subscriberCountText
                        )
                        showSnackbar("تم حفظ الاشتراك في «${finalSummary.title}» بالسحابة 🔔")
                    } else {
                        showSnackbar("تم الاشتراك في «${finalSummary.title}» 🔔")
                    }
                }
            } finally {
                synchronized(inFlightSubscriptionKeys) { inFlightSubscriptionKeys.remove(canonicalKey) }
            }
        }
    }

    fun toggleChannelSubscription(song: Song) {
        toggleChannelSubscription(
            channelIdInput = song.channelId,
            channelHandleInput = song.channelHandle,
            channelTitleInput = RahmaCatalog.displayChannelName(song),
            avatarUrlInput = RahmaCatalog.resolvedAvatarUrl(song)
        )
    }

    fun unsubscribeFromChannelSummary(summary: YouTubeChannelSummary) {
        toggleChannelSubscription(
            channelIdInput = summary.channelId,
            channelHandleInput = summary.handle,
            channelTitleInput = summary.title,
            avatarUrlInput = summary.avatarUrl,
            subscriberCountInput = summary.subscriberCountText
        )
    }

    // Favorites & Dislikes (Heart = Like, Broken Heart = Dislike, synced with YouTube when signed in)
    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            val isFav = _uiState.value.favoriteIds.contains(song.id)
            repository.toggleFavorite(song, isFav)
            if (!isFav) {
                val keywords = RahmaCatalog.extractTopicKeywords(song.arabicTitle, song.title, song.sourcePlatform)
                sessionRetainedDislikedIds.remove(song.id)
                if (song.youtubeVideoId.isNotBlank()) sessionRetainedDislikedIds.remove(song.youtubeVideoId)
                settingsManager.removeDislikes(
                    itemIds = listOfNotNull(song.id, song.youtubeVideoId.takeIf { it.isNotBlank() }),
                    keywords = keywords
                )
            }
            val token = youtubeAccessToken
            if (!token.isNullOrBlank() && song.youtubeVideoId.isNotBlank()) {
                YouTubeSocialAndAccountService.rateVideo(
                    videoId = song.youtubeVideoId,
                    rating = if (isFav) "none" else "like",
                    oauthToken = token
                )
            }
            val currentUser = Firebase.auth.currentUser
            if (currentUser != null) {
                try {
                    if (isFav) {
                        firebaseRepository.removeFavorite(currentUser.uid, song.id)
                    } else {
                        firebaseRepository.addFavorite(currentUser.uid, song.id, song.arabicTitle)
                    }
                } catch (e: Exception) {
                    Log.w("MainViewModel", "Failed to sync favorite with Firestore: ${e.message}")
                }
            }
        }
    }

    fun toggleFavoriteReel(reel: RahmaReel) {
        val reelSong = YouTubeSocialAndAccountService.reelToSong(reel)
        toggleFavorite(reelSong)
    }

    fun dislikeSong(song: Song) {
        val currentDisliked = _uiState.value.dislikedIds
        val isAlreadyDisliked = currentDisliked.contains(song.id) ||
            (song.youtubeVideoId.isNotBlank() && currentDisliked.contains(song.youtubeVideoId))
        val keywords = RahmaCatalog.extractTopicKeywords(song.arabicTitle, song.title, song.sourcePlatform)
        val targetIds = listOfNotNull(song.id, song.youtubeVideoId.takeIf { it.isNotBlank() })

        if (isAlreadyDisliked) {
            targetIds.forEach { sessionRetainedDislikedIds.remove(it) }
            settingsManager.removeDislikes(targetIds, keywords)
            val token = youtubeAccessToken
            if (!token.isNullOrBlank() && song.youtubeVideoId.isNotBlank()) {
                viewModelScope.launch {
                    YouTubeSocialAndAccountService.rateVideo(song.youtubeVideoId, "none", token)
                }
            }
            showSnackbar("تمت إزالة عدم الإعجاب")
            return
        }

        targetIds.forEach { sessionRetainedDislikedIds.add(it) }
        settingsManager.markDislikedSongSnapshot(song, keywords)
        if (song.youtubeVideoId.isNotBlank()) {
            val token = youtubeAccessToken
            if (!token.isNullOrBlank()) {
                viewModelScope.launch {
                    YouTubeSocialAndAccountService.rateVideo(song.youtubeVideoId, "dislike", token)
                }
            }
        }
        if (_playerState.value.currentSong?.id == song.id) {
            withActivePlayer { pause() }
            _playerState.update { it.copy(isPlaying = false) }
        }
        showSnackbar("تم تقليل ظهور المحتوى المشابه 💔")
    }

    fun undoDislikeSong(song: Song) {
        val keywords = RahmaCatalog.extractTopicKeywords(song.arabicTitle, song.title, song.sourcePlatform)
        val targetIds = listOfNotNull(song.id, song.youtubeVideoId.takeIf { it.isNotBlank() })
        targetIds.forEach { sessionRetainedDislikedIds.remove(it) }
        settingsManager.removeDislikes(targetIds, keywords)
        val token = youtubeAccessToken
        if (!token.isNullOrBlank() && song.youtubeVideoId.isNotBlank()) {
            viewModelScope.launch {
                YouTubeSocialAndAccountService.rateVideo(song.youtubeVideoId, "none", token)
            }
        }
        showSnackbar("تمت إزالة «${song.arabicTitle}» من قائمة لم تعجبني ↩️")
    }

    fun dislikeReel(reel: RahmaReel) {
        val currentDisliked = _uiState.value.dislikedIds
        val isAlreadyDisliked = currentDisliked.contains(reel.id) ||
            (reel.youtubeVideoId.isNotBlank() && currentDisliked.contains(reel.youtubeVideoId))
        val keywords = RahmaCatalog.extractTopicKeywords(reel.title, reel.songTitle, reel.platformLabel)
        val targetIds = listOfNotNull(reel.id, reel.youtubeVideoId.takeIf { it.isNotBlank() })

        if (isAlreadyDisliked) {
            targetIds.forEach { sessionRetainedDislikedIds.remove(it) }
            settingsManager.removeDislikes(targetIds, keywords)
            val token = youtubeAccessToken
            if (!token.isNullOrBlank() && reel.youtubeVideoId.isNotBlank()) {
                viewModelScope.launch {
                    YouTubeSocialAndAccountService.rateVideo(reel.youtubeVideoId, "none", token)
                }
            }
            showSnackbar("تمت إزالة عدم الإعجاب")
            return
        }

        targetIds.forEach { sessionRetainedDislikedIds.add(it) }
        settingsManager.markDislikedReelSnapshot(reel, keywords)
        if (reel.youtubeVideoId.isNotBlank()) {
            val token = youtubeAccessToken
            if (!token.isNullOrBlank()) {
                viewModelScope.launch {
                    YouTubeSocialAndAccountService.rateVideo(reel.youtubeVideoId, "dislike", token)
                }
            }
        }
        showSnackbar("تم تقليل ظهور المقاطع المشابهة 💔")
    }

    // Featured Songs Pinning (Single Clean Definition)
    fun toggleFeatured(song: Song) {
        viewModelScope.launch {
            val nextFeatured = !song.isFeatured
            repository.setFeaturedPreference(song.id, nextFeatured)
            _playerState.update { current ->
                if (current.currentSong?.id == song.id) {
                    current.copy(currentSong = current.currentSong.copy(isFeatured = nextFeatured))
                } else current
            }
            val msg = if (nextFeatured) {
                "تمت إضافة «${song.arabicTitle}» إلى المفضلة المميزة ⭐"
            } else {
                "تمت إزالة «${song.arabicTitle}» من المميزة"
            }
            showSnackbar(msg)
        }
    }

    // Real In-App Downloads with Pause / Resume / Cancel + Progress (Speed, Size, Percentage)
    private fun isWifiConnected(): Boolean {
        return try {
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } catch (_: Exception) {
            true
        }
    }

    private fun isDownloadAllowedBySource(song: Song, settings: AppSettings): Boolean {
        val url = song.externalUrl ?: if (song.youtubeVideoId.isNotBlank()) {
            "https://www.youtube.com/watch?v=${song.youtubeVideoId}"
        } else null
        if (url.isNullOrBlank() || !url.startsWith("http", ignoreCase = true)) return true
        val detection = LinkValidator.detectSource(url, settings.customLinkDomains)
        val config = LinkValidator.getSourceConfig(detection, settings)
        if (!config.allowDownload) {
            showSnackbar("التحميل معطّل لمصدر «${detection.sourceLabelArabic}» من الإعدادات 🔒")
            return false
        }
        return true
    }

    fun promptDownload(song: Song, forcePrompt: Boolean = false) {
        if (song.isCountdownPremierePending) {
            val scheduleHint = if (song.premiereStartTimeMs > 0L) {
                " (${com.example.data.remote.PremiereMetadataParser.formatScheduledDateTimeArabic(song.premiereStartTimeMs)})"
            } else ""
            showSnackbar("هذا المحتوى عرض أول مجدول$scheduleHint — سيتاح للتنزيل فور انتهاء العد التنازلي ⏳")
            return
        }
        val currentSettings = _uiState.value.settings
        if (!isDownloadAllowedBySource(song, currentSettings)) return
        if (currentSettings.downloadOverWifiOnly && !isWifiConnected()) {
            showSnackbar("خيار التنزيل عبر Wi-Fi فقط مفعّل بالإعدادات 📶")
            return
        }
        if (forcePrompt) {
            _uiState.update { it.copy(songToDownload = song) }
            return
        }
        when (currentSettings.defaultDownloadType) {
            "FULL_VIDEO" -> startDownload(
                song = song,
                type = DownloadType.FULL_VIDEO,
                videoQuality = currentSettings.downloadQuality,
                audioQuality = currentSettings.audioDownloadQuality
            )
            "AUDIO_ONLY" -> startDownload(
                song = song,
                type = DownloadType.AUDIO_ONLY,
                videoQuality = currentSettings.downloadQuality,
                audioQuality = currentSettings.audioDownloadQuality
            )
            else -> _uiState.update { it.copy(songToDownload = song) }
        }
    }

    fun dismissDownloadPrompt() {
        _uiState.update { it.copy(songToDownload = null) }
    }

    fun dismissDuplicateDownloadPrompt() {
        _uiState.update { it.copy(duplicateDownloadPrompt = null) }
    }

    fun confirmDuplicateDownloadAgain() {
        val pending = _uiState.value.duplicateDownloadPrompt ?: return
        _uiState.update { it.copy(duplicateDownloadPrompt = null) }
        startDownload(
            song = pending.song,
            type = pending.downloadType,
            videoQuality = pending.videoQuality,
            audioQuality = pending.audioQuality,
            allowDuplicate = true
        )
    }

    fun playExistingDuplicateVideo() {
        val pending = _uiState.value.duplicateDownloadPrompt ?: return
        _uiState.update { it.copy(duplicateDownloadPrompt = null) }
        val existingLocal = pending.existingLocalFile
        if (existingLocal != null) {
            playLocalFile(existingLocal, source = PortraitVideoSource.LOCAL_FILES)
            return
        }
        val existingDownload = pending.existingDownloadedMedia
        if (existingDownload != null) {
            val matchedLocal = _uiState.value.localFiles.firstOrNull { local ->
                local.uriString == existingDownload.localFilePath ||
                    local.folderPath == existingDownload.localFilePath
            }
            val downloadedSong = RahmaCatalog.downloadedMediaToSong(
                dl = existingDownload,
                matchingChannelSong = pending.song,
                matchingLocalFile = matchedLocal
            )
            playDownloadedSong(
                song = downloadedSong,
                source = PortraitVideoSource.LIBRARY
            )
            return
        }
        playSongOrPortraitShorts(
            song = pending.song,
            source = PortraitVideoSource.LIBRARY,
            expandPlayer = true
        )
    }

    internal fun findExistingDuplicateForDownload(
        song: Song,
        type: DownloadType,
        downloadsSnapshot: List<DownloadedMedia> = _uiState.value.downloads,
        localFilesSnapshot: List<LocalFileEntity> = _uiState.value.localFiles,
        settingsSnapshot: AppSettings = _uiState.value.settings
    ): Pair<String, String>? {
        val match = findExistingDuplicateMatch(
            song = song,
            type = type,
            downloadsSnapshot = downloadsSnapshot,
            localFilesSnapshot = localFilesSnapshot,
            settingsSnapshot = settingsSnapshot
        ) ?: return null
        return match.existingTitle to match.existingFolderName
    }

    internal fun findExistingDuplicateMatch(
        song: Song,
        type: DownloadType,
        downloadsSnapshot: List<DownloadedMedia> = _uiState.value.downloads,
        localFilesSnapshot: List<LocalFileEntity> = _uiState.value.localFiles,
        settingsSnapshot: AppSettings = _uiState.value.settings
    ): DuplicateDownloadMatch? {
        val targetTitle = song.arabicTitle.ifBlank { song.title }.trim()
        val targetAltTitle = song.title.trim()
        val targetDurationSec = song.durationSeconds.takeIf { it > 0 }
            ?: com.example.data.DownloadFolderManager.parseDurationToSeconds(song.durationFormatted)
        val targetYtId = song.youtubeVideoId.trim()

        // 1. Check completed downloads (both app-internal downloads and custom download folder videos)
        val matchingDownload = downloadsSnapshot.firstOrNull { dl ->
            if (dl.downloadType != type) return@firstOrNull false
            if (dl.status != DownloadStatus.COMPLETED && dl.status != DownloadStatus.DOWNLOADING) return@firstOrNull false
            val dlDurSec = com.example.data.DownloadFolderManager.parseDurationToSeconds(dl.durationFormatted)
            val matchedByYtId = targetYtId.isNotBlank() && dl.youtubeVideoId.equals(targetYtId, ignoreCase = true)
            val matchedByTitleAndDuration = com.example.data.DownloadFolderManager.isMatchingTitleAndDuration(
                titleA = targetTitle,
                durationSecA = targetDurationSec,
                titleB = dl.title,
                durationSecB = dlDurSec
            ) || (targetAltTitle.isNotBlank() && targetAltTitle != targetTitle &&
                com.example.data.DownloadFolderManager.isMatchingTitleAndDuration(
                    titleA = targetAltTitle,
                    durationSecA = targetDurationSec,
                    titleB = dl.title,
                    durationSecB = dlDurSec
                ))
            matchedByTitleAndDuration || matchedByYtId
        }
        if (matchingDownload != null) {
            val folderLabel = matchingDownload.folderName.takeIf { it.isNotBlank() }
                ?: if (com.example.data.DownloadFolderManager.isContentUri(matchingDownload.localFilePath) &&
                    settingsSnapshot.customDownloadFolderName.isNotBlank()
                ) {
                    val sub = if (type == DownloadType.AUDIO_ONLY) {
                        com.example.data.DownloadFolderManager.AUDIO_SUBFOLDER_NAME
                    } else {
                        com.example.data.DownloadFolderManager.VIDEO_SUBFOLDER_NAME
                    }
                    "${settingsSnapshot.customDownloadFolderName} / $sub"
                } else {
                    "التنزيلات"
                }
            return DuplicateDownloadMatch(
                existingTitle = matchingDownload.title.ifBlank { targetTitle },
                existingFolderName = folderLabel,
                existingDownloadedMedia = matchingDownload
            )
        }

        // 2. Check local device files (matched by title and duration)
        if (type == DownloadType.FULL_VIDEO) {
            val matchingLocal = localFilesSnapshot.firstOrNull { local ->
                val localDurSec = (local.durationMs / 1000L).toInt().takeIf { it > 0 }
                    ?: com.example.data.DownloadFolderManager.parseDurationToSeconds(local.durationFormatted)
                com.example.data.DownloadFolderManager.isMatchingTitleAndDuration(
                    titleA = targetTitle,
                    durationSecA = targetDurationSec,
                    titleB = local.displayName,
                    durationSecB = localDurSec
                ) || (targetAltTitle.isNotBlank() && targetAltTitle != targetTitle &&
                    com.example.data.DownloadFolderManager.isMatchingTitleAndDuration(
                        titleA = targetAltTitle,
                        durationSecA = targetDurationSec,
                        titleB = local.displayName,
                        durationSecB = localDurSec
                    ))
            }
            if (matchingLocal != null) {
                val folderLabel = matchingLocal.folderName.takeIf { it.isNotBlank() }
                    ?: "الملفات المحلية"
                return DuplicateDownloadMatch(
                    existingTitle = com.example.data.DownloadFolderManager.stripVideoExtension(matchingLocal.displayName),
                    existingFolderName = folderLabel,
                    existingLocalFile = matchingLocal
                )
            }
        }

        return null
    }

    fun startDownload(
        song: Song,
        type: DownloadType,
        videoQuality: PreferredQuality = _uiState.value.settings.downloadQuality,
        audioQuality: AudioDownloadQuality = _uiState.value.settings.audioDownloadQuality,
        allowDuplicate: Boolean = false,
        targetHeightPx: Int? = null
    ) {
        val currentSettings = _uiState.value.settings
        if (!isDownloadAllowedBySource(song, currentSettings)) {
            _uiState.update { it.copy(songToDownload = null) }
            return
        }
        if (currentSettings.downloadOverWifiOnly && !isWifiConnected()) {
            _uiState.update { it.copy(songToDownload = null) }
            showSnackbar("خيار التنزيل عبر Wi-Fi فقط مفعّل بالإعدادات 📶")
            return
        }

        if (!allowDuplicate) {
            val duplicate = findExistingDuplicateMatch(song = song, type = type)
            if (duplicate != null) {
                _uiState.update {
                    it.copy(
                        songToDownload = null,
                        duplicateDownloadPrompt = DuplicateDownloadPrompt(
                            song = song,
                            downloadType = type,
                            videoQuality = videoQuality,
                            audioQuality = audioQuality,
                            existingTitle = duplicate.existingTitle,
                            existingFolderName = duplicate.existingFolderName,
                            existingDownloadedMedia = duplicate.existingDownloadedMedia,
                            existingLocalFile = duplicate.existingLocalFile
                        )
                    )
                }
                return
            }
        }

        _uiState.update { it.copy(songToDownload = null, duplicateDownloadPrompt = null) }
        activeDownloadSong = song
        activeDownloadType = type

        val lockedHeightPx = if (type == DownloadType.FULL_VIDEO) {
            targetHeightPx?.takeIf { it >= 144 }
                ?: if (videoQuality != PreferredQuality.AUTO) videoQuality.maxHeightPx else null
        } else {
            null
        }

        DownloadEngineManager.startOrEnqueueDownload(
            context = getApplication(),
            song = song,
            type = type,
            downloadQuality = videoQuality,
            storageLocation = currentSettings.downloadStorageLocation,
            autoRetryEnabled = currentSettings.autoRetryDownload,
            autoRetryMaxCount = currentSettings.downloadAutoRetryCount,
            audioDownloadQuality = audioQuality,
            forceNewCopy = allowDuplicate,
            targetHeightPx = lockedHeightPx
        )
        showSnackbar("تمت إضافة «${song.arabicTitle}» إلى قائمة التنزيلات ⬇️")
    }

    fun pauseActiveDownload() {
        val activeState = _uiState.value.activeDownloadState ?: return
        val dlId = activeState.downloadId.takeIf { it.isNotBlank() } ?: return
        pauseDownload(dlId)
    }

    fun resumeActiveDownload() {
        val activeState = _uiState.value.activeDownloadState ?: return
        val dlId = activeState.downloadId.takeIf { it.isNotBlank() } ?: return
        resumeDownload(dlId)
    }

    fun cancelActiveDownload() {
        val activeState = _uiState.value.activeDownloadState
        val dlId = activeState?.downloadId?.takeIf { it.isNotBlank() }
        if (dlId != null) {
            cancelDownload(dlId)
        } else {
            showSnackbar("تم إلغاء التنزيل ❌")
        }
    }

    fun pauseDownload(downloadId: String) {
        DownloadEngineManager.pauseDownload(getApplication(), downloadId)
        showSnackbar("تم إيقاف التنزيل مؤقتاً ⏸️")
    }

    fun resumeDownload(downloadId: String) {
        DownloadEngineManager.resumeDownload(getApplication(), downloadId, _uiState.value.settings)
        showSnackbar("تم استئناف التنزيل من نقطة التوقف ▶️")
    }

    fun retryDownload(downloadId: String, renewLink: Boolean) {
        val started = runCatching {
            DownloadEngineManager.retryDownload(
                context = getApplication(),
                downloadId = downloadId,
                settings = _uiState.value.settings,
                renewLink = renewLink,
                restartFromBeginning = true
            )
            true
        }.getOrDefault(false)
        showSnackbar(
            when {
                !started -> "تعذر إعادة المحاولة حالياً، حاول مرة أخرى"
                renewLink -> "جارٍ تجديد الرابط وإعادة التنزيل من البداية 🔄"
                else -> "جارٍ إعادة التحميل من البداية 🔄"
            }
        )
    }

    fun cancelDownload(downloadId: String) {
        DownloadEngineManager.cancelDownload(getApplication(), downloadId)
        showSnackbar("تم إلغاء التنزيل وحذف الملف المؤقت ❌")
    }

    fun renameDownload(media: DownloadedMedia, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isBlank()) {
            showSnackbar("يرجى إدخال اسم صالح")
            return
        }
        viewModelScope.launch {
            val renamed = DownloadEngineManager.renameDownload(getApplication(), media.id, trimmed)
            if (renamed) {
                showSnackbar("تمت إعادة التسمية إلى: $trimmed ✏️")
            } else {
                showSnackbar("تعذرت إعادة التسمية حالياً")
            }
        }
    }

    fun deleteDownload(media: DownloadedMedia) {
        val targetYtId = media.youtubeVideoId.trim()
        val targetPath = media.localFilePath.trim()
        val targetPlayableUri = if (targetPath.isNotBlank()) {
            com.example.data.DownloadFolderManager.toPlayableUriString(targetPath)
        } else {
            ""
        }
        val cleanTitle = com.example.data.DownloadFolderManager.cleanRecognizedVideoTitle(media.title)
        val normTargetTitle = com.example.data.DownloadFolderManager.normalizeTitleForMatch(cleanTitle)

        // Optimistic immediate UI + cloud list removal so the deleted card disappears right away
        cloudDownloadsFlow.update { current ->
            current.filterNot { cloud ->
                (media.cloudDownloadKey.isNotBlank() && cloud.downloadKey == media.cloudDownloadKey) ||
                    (targetYtId.isNotBlank() &&
                        cloud.youtubeVideoId.equals(targetYtId, ignoreCase = true) &&
                        cloud.downloadType.equals(media.downloadType.name, ignoreCase = true)) ||
                    (normTargetTitle.length >= 4 &&
                        cloud.downloadType.equals(media.downloadType.name, ignoreCase = true) &&
                        com.example.data.DownloadFolderManager.normalizeTitleForMatch(cloud.title) == normTargetTitle)
            }
        }
        _uiState.update { state ->
            val updatedDownloads = state.downloads.filterNot { item ->
                item.id == media.id ||
                    (targetYtId.isNotBlank() &&
                        item.youtubeVideoId.equals(targetYtId, ignoreCase = true) &&
                        item.downloadType == media.downloadType) ||
                    (targetPath.isNotBlank() && item.localFilePath == targetPath)
            }
            val updatedActiveMap = state.activeDownloadsMap.filterKeys { key ->
                key != media.id && updatedDownloads.any { it.id == key }
            }
            val updatedLocalFiles = state.localFiles.filterNot { lf ->
                lf.id == "dl_local_${media.id}" ||
                    (targetPath.isNotBlank() && lf.folderPath == targetPath) ||
                    (targetPlayableUri.isNotBlank() && lf.uriString == targetPlayableUri)
            }
            state.copy(
                downloads = updatedDownloads,
                activeDownloadsMap = updatedActiveMap,
                activeDownloadState = state.activeDownloadState?.takeUnless { it.downloadId == media.id },
                localFiles = updatedLocalFiles
            )
        }
        if (!media.isCloudOnly) {
            DownloadEngineManager.deleteDownload(
                context = getApplication(),
                downloadId = media.id,
                localFilePath = media.localFilePath,
                youtubeVideoId = media.youtubeVideoId,
                downloadType = media.downloadType.name
            )
        }
        val signedInUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (!signedInUid.isNullOrBlank()) {
            val canonicalKey = firebaseRepository.buildCanonicalDownloadKey(
                youtubeVideoId = media.youtubeVideoId,
                songId = media.songId,
                title = cleanTitle,
                downloadType = media.downloadType.name
            )
            syncedCloudDownloadSignatures.remove(canonicalKey)
            if (media.cloudDownloadKey.isNotBlank()) {
                syncedCloudDownloadSignatures.remove(media.cloudDownloadKey)
            }
            viewModelScope.launch(Dispatchers.IO) {
                firebaseRepository.removeCloudDownload(
                    userId = signedInUid,
                    youtubeVideoId = media.youtubeVideoId,
                    songId = media.songId,
                    title = cleanTitle,
                    downloadType = media.downloadType.name,
                    explicitDownloadKey = media.cloudDownloadKey
                )
            }
        }
        showSnackbar("تم حذف الملف: $cleanTitle 🗑️")
    }

    fun deleteDownloadedSong(song: Song) {
        val cleanYtId = song.youtubeVideoId.trim()
        val matchingDownloads = _uiState.value.downloads.filter { dl ->
            dl.songId == song.id ||
                (cleanYtId.isNotBlank() && dl.youtubeVideoId.equals(cleanYtId, ignoreCase = true))
        }
        val matchingIds = matchingDownloads.map { it.id }.toSet()
        val matchingPaths = matchingDownloads.mapNotNull { it.localFilePath.takeIf(String::isNotBlank) }.toSet()
        val matchingUris = matchingPaths.map { com.example.data.DownloadFolderManager.toPlayableUriString(it) }.toSet()

        cloudDownloadsFlow.update { current ->
            current.filterNot { cloud ->
                cloud.songId == song.id ||
                    (cleanYtId.isNotBlank() && cloud.youtubeVideoId.equals(cleanYtId, ignoreCase = true))
            }
        }
        _uiState.update { state ->
            state.copy(
                downloads = state.downloads.filterNot { dl ->
                    dl.id in matchingIds ||
                        dl.songId == song.id ||
                        (cleanYtId.isNotBlank() && dl.youtubeVideoId.equals(cleanYtId, ignoreCase = true))
                },
                activeDownloadsMap = state.activeDownloadsMap.filterValues { dlState ->
                    dlState.song.id != song.id &&
                        (cleanYtId.isBlank() || !dlState.song.youtubeVideoId.equals(cleanYtId, ignoreCase = true))
                },
                activeDownloadState = state.activeDownloadState?.takeUnless { dlState ->
                    dlState.song.id == song.id ||
                        (cleanYtId.isNotBlank() && dlState.song.youtubeVideoId.equals(cleanYtId, ignoreCase = true))
                },
                localFiles = state.localFiles.filterNot { lf ->
                    matchingIds.any { id -> lf.id == "dl_local_$id" } ||
                        lf.folderPath in matchingPaths ||
                        lf.uriString in matchingUris
                }
            )
        }

        DownloadEngineManager.deleteDownloadsForSong(
            context = getApplication(),
            songId = song.id,
            youtubeVideoId = cleanYtId
        )
        val signedInUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (!signedInUid.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                firebaseRepository.removeCloudDownload(
                    userId = signedInUid,
                    youtubeVideoId = cleanYtId,
                    songId = song.id,
                    title = song.arabicTitle.ifBlank { song.title },
                    downloadType = ""
                )
            }
        }
        showSnackbar("تم حذف التنزيل بنجاح 🗑️")
    }

    fun renewCloudDownload(media: DownloadedMedia) {
        runCatching {
            val song = RahmaCatalog.downloadedMediaToSong(media)
            val preferredQuality = PreferredQuality.entries.firstOrNull {
                it.name.equals(media.downloadQuality, ignoreCase = true)
            } ?: _uiState.value.settings.downloadQuality
            startDownload(
                song = song,
                type = media.downloadType,
                videoQuality = preferredQuality,
                audioQuality = _uiState.value.settings.audioDownloadQuality,
                allowDuplicate = true
            )
        }.onFailure {
            showSnackbar("تعذر تجديد التنزيل حالياً، حاول مرة أخرى")
        }
    }

    fun redownloadAllCloudVideos() {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (currentUser == null) {
            showSnackbar("يرجى تسجيل الدخول بحساب Google أولاً لإعادة تنزيل فيديوهاتك من السحابة")
            return
        }
        val currentSettings = _uiState.value.settings
        if (currentSettings.downloadOverWifiOnly && !isWifiConnected()) {
            showSnackbar("خيار التنزيل عبر Wi-Fi فقط مفعّل بالإعدادات 📶")
            return
        }
        val appCtx = getApplication<Application>()
        val pendingCloudOnly = _uiState.value.downloads.filter { it.isCloudOnly }
        val targets: List<DownloadedMedia> = if (pendingCloudOnly.isNotEmpty()) {
            pendingCloudOnly
        } else {
            // Also re-download any cloud-backed local entry whose file is no longer on disk
            _uiState.value.downloads.filter { dl ->
                !dl.isCloudOnly &&
                    (dl.youtubeVideoId.isNotBlank() || dl.sourceUrl.startsWith("http", ignoreCase = true)) &&
                    !com.example.data.DownloadFolderManager.mediaExistsAndNonEmpty(appCtx, dl.localFilePath)
            }
        }
        if (targets.isEmpty()) {
            if (cloudDownloadsFlow.value.isEmpty() && _uiState.value.downloads.isEmpty()) {
                showSnackbar("لا توجد فيديوهات محفوظة في السحابة حالياً")
            } else {
                showSnackbar("جميع الفيديوهات المحفوظة في السحابة منزّلة بالفعل على جهازك ✓")
            }
            return
        }
        targets.forEach { item ->
            val song = RahmaCatalog.downloadedMediaToSong(item)
            val preferredQuality = PreferredQuality.entries.firstOrNull {
                it.name.equals(item.downloadQuality, ignoreCase = true)
            } ?: currentSettings.downloadQuality
            DownloadEngineManager.startOrEnqueueDownload(
                context = appCtx,
                song = song,
                type = item.downloadType,
                downloadQuality = preferredQuality,
                storageLocation = currentSettings.downloadStorageLocation,
                autoRetryEnabled = currentSettings.autoRetryDownload,
                autoRetryMaxCount = currentSettings.downloadAutoRetryCount,
                audioDownloadQuality = currentSettings.audioDownloadQuality,
                forceNewCopy = true
            )
        }
        showSnackbar("بدأ إعادة تنزيل ${targets.size} فيديو من السحابة ⬇️")
    }

    fun clearAllDownloads() {
        viewModelScope.launch {
            _uiState.value.activeDownloadsMap.keys.toList().forEach { id ->
                DownloadEngineManager.cancelDownload(getApplication(), id)
            }
            cloudDownloadsFlow.value = emptyList()
            syncedCloudDownloadSignatures.clear()
            repository.clearAllDownloads()
            val signedInUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
            if (!signedInUid.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    firebaseRepository.clearAllCloudDownloads(signedInUid)
                }
            }
            showSnackbar("تم مسح جميع الملفات المنزّلة من الجهاز والسحابة 🗑️")
        }
    }

    // Notifications: open/play immediately on tap without countdown delay
    fun markNotificationAsRead(notification: AppNotification) {
        viewModelScope.launch {
            repository.markAsRead(notification.id)
        }
        executeNotificationTarget(notification)
    }

    fun markAllNotificationsAsRead() {
        val unreadIds = _uiState.value.notifications
            .filter { !it.isRead }
            .map { it.id }
        viewModelScope.launch {
            repository.markAllAsRead(unreadIds)
        }
    }

    private fun executeNotificationTarget(notification: AppNotification) {
        val matchedSong = notification.songId?.let { id ->
            _uiState.value.allSongs.find { it.id == id }
        }
        if (matchedSong != null) {
            playSong(matchedSong, expandPlayer = true)
            return
        }
        val url = notification.linkedUrl?.takeIf { it.isNotBlank() }
        if (url != null) {
            val ytId = MediaStreamResolver.extractYouTubeId(url)
            if (ytId.isBlank() && !MediaStreamResolver.isDirectMediaUri(url) && LinkValidator.isWebOnlyNonPlayableUrl(url)) {
                openUrlInExternalBrowser(url)
            } else {
                playExternalUrl(url, saveAsReel = false, playImmediately = true)
            }
        }
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun dismissSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    // Settings actions (Instant Live Apply without Confirmation)
    fun applyAllSettings(newSettings: AppSettings, showFeedback: Boolean = false) {
        val prevQuality = _uiState.value.settings.preferredQuality
        val prevHeight = _uiState.value.settings.preferredQualityHeightPx
        settingsManager.applyAllSettings(newSettings)
        val effectiveSettings = settingsManager.settings.value
        applyExoPlayerSettings(effectiveSettings)
        VolumeBoostManager.syncFromSettings(getApplication(), effectiveSettings)
        if (effectiveSettings.preferredQuality != prevQuality ||
            effectiveSettings.preferredQualityHeightPx != prevHeight
        ) {
            if (_playerState.value.currentSong != null) {
                changeActivePlaybackQualityHeight(
                    targetHeightPx = effectiveSettings.effectiveFixedQualityHeightPx,
                    persistToSettings = false,
                    explicitQualityOverride = effectiveSettings.preferredQuality
                )
            } else {
                _playerState.update {
                    it.copy(
                        activeQualityOverride = effectiveSettings.preferredQuality,
                        activeQualityHeightPx = effectiveSettings.effectiveFixedQualityHeightPx
                    )
                }
            }
        }
        if (!effectiveSettings.aiSearchEnabled) {
            dismissGroundedSearch()
        }
        if (showFeedback) {
            showSnackbar("تم تطبيق التعديلات فوراً ✅")
        }
    }

    fun resetAllSettings() {
        settingsManager.resetToDefaults()
        applyExoPlayerSettings(settingsManager.settings.value)
        showSnackbar("تمت استعادة الإعدادات الافتراضية ✅")
    }

    fun toggleGridView() {
        val next = !_uiState.value.settings.isGridView
        settingsManager.updateGridView(next)
    }

    fun updateHideCategoriesBar(hide: Boolean) = settingsManager.updateHideCategoriesBar(hide)
    fun setCategoryHidden(category: SongCategory, hidden: Boolean) = settingsManager.setCategoryHidden(category, hidden)
    fun updateThemeMode(mode: AppThemeMode) = settingsManager.updateThemeMode(mode)
    fun updateAccentColor(accent: AppAccentColor) = settingsManager.updateAccentColor(accent)

    fun updateShowLocalFiles(show: Boolean) {
        settingsManager.updateShowLocalFiles(show)
    }

    fun updateRahmaRiadModeEnabled(enabled: Boolean) {
        settingsManager.updateRahmaRiadModeEnabled(enabled)
        showSnackbar(
            if (enabled) "تم تفعيل واجهة واقتراحات رحمة رياض ⭐"
            else "تم التبديل للعرض الشامل العام"
        )
    }

    fun updateBasimKarbalaiModeEnabled(enabled: Boolean) {
        settingsManager.updateBasimKarbalaiModeEnabled(enabled)
        if (enabled && (_uiState.value.selectedCategory == SongCategory.CONCERTS ||
                _uiState.value.selectedCategory == SongCategory.FEATURED)
        ) {
            selectCategory(SongCategory.ALL)
        }
        showSnackbar(
            if (enabled) "تم تفعيل واجهة وقصائد باسم الكربلائي 🕌"
            else "تم إيقاف وضع باسم الكربلائي"
        )
    }

    fun selectGeneralArtistMode() {
        settingsManager.selectArtistMode(com.example.model.ArtistMode.NEUTRAL)
        showSnackbar("تم التبديل للعرض الشامل العام")
    }

    fun prepareForAppRestart() {
        AppCacheManager.cancelAllBackgroundPrefetches()
        feedSyncJob?.cancel()
        loadMoreChannelJob?.cancel()
        smartSearchJob?.cancel()
        groundedSearchJob?.cancel()
        prefetchNextPageJob?.cancel()
        upNextPreloadJob?.cancel()
        playerSocialFetchJob?.cancel()
        shortsSocialFetchJob?.cancel()
        localScanJob?.cancel()
        runCatching {
            _activePlayer.value?.stop()
            _activePlayer.value?.clearMediaItems()
        }
    }

    private fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun isBluetoothOutputAudioDevice(info: AudioDeviceInfo): Boolean {
        return info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            info.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (info.type == AudioDeviceInfo.TYPE_BLE_HEADSET || info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)) ||
            info.type == AudioDeviceInfo.TYPE_HEARING_AID
    }

    private fun resolveBluetoothSystemName(device: BluetoothDevice): String {
        val rawName = runCatching { device.name }.getOrNull()?.trim().orEmpty()
        val aliasName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { device.alias }.getOrNull()?.trim().orEmpty()
        } else {
            ""
        }
        return aliasName.ifBlank { rawName }
    }

    private fun registerBluetoothObservers() {
        val context = getApplication<Application>()
        if (audioDeviceCallback == null) {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager != null) {
                val callback = object : AudioDeviceCallback() {
                    override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                        if (addedDevices?.any { isBluetoothOutputAudioDevice(it) } == true) {
                            refreshBluetoothDevices()
                        }
                    }

                    override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                        if (removedDevices?.any { isBluetoothOutputAudioDevice(it) } == true) {
                            refreshBluetoothDevices()
                        }
                    }
                }
                audioDeviceCallback = callback
                runCatching {
                    audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
                }
            }
        }
        if (bluetoothStateReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED ||
                        intent?.action == BluetoothDevice.ACTION_ALIAS_CHANGED
                    ) {
                        refreshBluetoothDevices()
                    }
                }
            }
            bluetoothStateReceiver = receiver
            runCatching {
                val filter = IntentFilter().apply {
                    addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        addAction(BluetoothDevice.ACTION_ALIAS_CHANGED)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("DEPRECATION")
                    context.registerReceiver(receiver, filter)
                }
            }
        }
    }

    fun refreshBluetoothDevices() {
        val context = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            if (!bluetoothObserversRegistered) {
                bluetoothObserversRegistered = true
                runCatching { registerBluetoothObservers() }
            }
            val results = linkedMapOf<String, BluetoothAudioDeviceUi>()
            val hasBtConnect = hasBluetoothConnectPermission(context)
            val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val btAdapter: BluetoothAdapter? = btManager?.adapter
            val isBtEnabled = runCatching { btAdapter?.isEnabled == true }.getOrDefault(false)

            val bondedDevices: List<BluetoothDevice> = if (hasBtConnect && btAdapter != null) {
                runCatching { btAdapter.bondedDevices?.toList().orEmpty() }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val bondedByAddress = linkedMapOf<String, BluetoothDevice>()
            val bondedByName = linkedMapOf<String, BluetoothDevice>()
            for (device in bondedDevices) {
                val addr = runCatching { device.address }.getOrNull()?.trim().orEmpty()
                if (addr.isNotBlank()) bondedByAddress[addr.uppercase()] = device
                val rawName = runCatching { device.name }.getOrNull()?.trim().orEmpty()
                if (rawName.isNotBlank()) bondedByName[rawName.lowercase()] = device
                val sysName = resolveBluetoothSystemName(device)
                if (sysName.isNotBlank()) bondedByName[sysName.lowercase()] = device
            }

            val connectedKeysThisRefresh = linkedSetOf<String>()
            var connectedTitle: String? = null

            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager != null) {
                val outputs = runCatching { audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()
                for (info in outputs) {
                    if (isBluetoothOutputAudioDevice(info)) {
                        val productName = info.productName?.toString()?.trim().orEmpty()
                        val infoAddress = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            runCatching { info.address }.getOrNull()?.trim().orEmpty()
                        } else {
                            ""
                        }
                        val matchedBonded = infoAddress.takeIf { it.isNotBlank() }?.let { bondedByAddress[it.uppercase()] }
                            ?: productName.takeIf { it.isNotBlank() }?.let { bondedByName[it.lowercase()] }

                        val resolvedAddr = matchedBonded?.let { runCatching { it.address }.getOrNull()?.trim().orEmpty() }
                            .orEmpty()
                            .ifBlank { infoAddress }
                        val systemName = matchedBonded?.let { resolveBluetoothSystemName(it) }
                            .orEmpty()
                            .ifBlank { productName }
                            .ifBlank { "سماعة بلوتوث" }
                        val deviceKey = settingsManager.normalizeBluetoothDeviceKey(resolvedAddr, systemName)
                        val displayName = settingsManager.getBluetoothDeviceAlias(deviceKey, systemName)
                            .ifBlank { systemName }

                        val wasAlreadyActive = synchronized(activeSessionConnectedBtKeys) {
                            activeSessionConnectedBtKeys.contains(deviceKey)
                        }
                        val connectionCount = if (!wasAlreadyActive && connectedKeysThisRefresh.add(deviceKey)) {
                            settingsManager.incrementBluetoothConnectionCount(deviceKey)
                        } else {
                            connectedKeysThisRefresh.add(deviceKey)
                            settingsManager.getBluetoothConnectionCount(deviceKey)
                        }

                        val typeLabel = when (info.type) {
                            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "صوت عالي الدقة (A2DP)"
                            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "مكالمات وسماعة (SCO)"
                            else -> "صوت بلوتوث"
                        }
                        results[deviceKey] = BluetoothAudioDeviceUi(
                            id = deviceKey,
                            name = displayName,
                            isConnected = true,
                            typeLabel = typeLabel,
                            address = resolvedAddr,
                            connectionCount = connectionCount,
                            systemName = systemName,
                            deviceKey = deviceKey
                        )
                        if (connectedTitle == null) connectedTitle = displayName
                    }
                }
            }

            synchronized(activeSessionConnectedBtKeys) {
                activeSessionConnectedBtKeys.clear()
                activeSessionConnectedBtKeys.addAll(connectedKeysThisRefresh)
            }

            for (device in bondedDevices) {
                val majorClass = device.bluetoothClass?.majorDeviceClass
                val isAudioOrWearable = majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO ||
                    majorClass == BluetoothClass.Device.Major.WEARABLE ||
                    majorClass == BluetoothClass.Device.Major.UNCATEGORIZED
                if (isAudioOrWearable) {
                    val addr = runCatching { device.address }.getOrNull()?.trim().orEmpty()
                    val systemName = resolveBluetoothSystemName(device).ifBlank { "جهاز بلوتوث مقترن" }
                    val deviceKey = settingsManager.normalizeBluetoothDeviceKey(addr, systemName)
                    if (!results.containsKey(deviceKey)) {
                        val displayName = settingsManager.getBluetoothDeviceAlias(deviceKey, systemName)
                            .ifBlank { systemName }
                        val count = settingsManager.getBluetoothConnectionCount(deviceKey)
                        results[deviceKey] = BluetoothAudioDeviceUi(
                            id = deviceKey,
                            name = displayName,
                            isConnected = false,
                            typeLabel = "جهاز مقترن",
                            address = addr,
                            connectionCount = count,
                            systemName = systemName,
                            deviceKey = deviceKey
                        )
                    }
                }
            }

            val sortedDevices = results.values.sortedWith(
                compareByDescending<BluetoothAudioDeviceUi> { it.connectionCount }
                    .thenByDescending { it.isConnected }
                    .thenBy { it.name.lowercase() }
            )

            _uiState.update {
                it.copy(
                    bluetoothDevices = sortedDevices,
                    bluetoothConnectedName = connectedTitle,
                    isBluetoothEnabled = isBtEnabled
                )
            }
        }
    }

    fun renameBluetoothDevice(device: BluetoothAudioDeviceUi, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) {
            showSnackbar("يرجى إدخال اسم صالح للجهاز")
            return
        }
        val context = getApplication<Application>()
        val deviceKey = device.deviceKey.ifBlank {
            settingsManager.normalizeBluetoothDeviceKey(device.address, device.systemName.ifBlank { device.name })
        }
        val sysName = device.systemName.ifBlank { device.name }
        settingsManager.saveBluetoothDeviceAlias(deviceKey, trimmed, sysName)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasBluetoothConnectPermission(context)) {
            runCatching {
                val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                val bonded = btManager?.adapter?.bondedDevices.orEmpty()
                val match = bonded.firstOrNull { candidate ->
                    val candidateAddr = runCatching { candidate.address }.getOrNull()?.trim().orEmpty()
                    (device.address.isNotBlank() && candidateAddr.equals(device.address, ignoreCase = true)) ||
                        resolveBluetoothSystemName(candidate).equals(sysName, ignoreCase = true) ||
                        runCatching { candidate.name }.getOrNull()?.equals(device.name, ignoreCase = true) == true
                }
                match?.setAlias(trimmed)
            }
        }

        _uiState.update { state ->
            val updatedList = state.bluetoothDevices.map { item ->
                val itemKey = item.deviceKey.ifBlank {
                    settingsManager.normalizeBluetoothDeviceKey(item.address, item.systemName.ifBlank { item.name })
                }
                if (item.id == device.id || itemKey == deviceKey) {
                    item.copy(name = trimmed, deviceKey = deviceKey)
                } else {
                    item
                }
            }.sortedWith(
                compareByDescending<BluetoothAudioDeviceUi> { it.connectionCount }
                    .thenByDescending { it.isConnected }
                    .thenBy { it.name.lowercase() }
            )
            val updatedConnectedName = updatedList.firstOrNull { it.isConnected }?.name
                ?: if (device.isConnected) trimmed else state.bluetoothConnectedName
            state.copy(
                bluetoothDevices = updatedList,
                bluetoothConnectedName = updatedConnectedName
            )
        }
        showSnackbar("تم تعديل اسم الجهاز إلى: $trimmed ✅")
    }

    fun connectBluetoothDevice(
        device: BluetoothAudioDeviceUi,
        onOpenSystemBluetoothSettings: () -> Unit = {}
    ) {
        val context = getApplication<Application>()
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null) {
            showSnackbar("البلوتوث غير مدعوم على هذا الجهاز")
            return
        }
        val btEnabled = runCatching { adapter.isEnabled }.getOrDefault(_uiState.value.isBluetoothEnabled)
        if (!btEnabled) {
            showSnackbar("يرجى تشغيل البلوتوث أولاً للاتصال بـ «${device.name}»")
            onOpenSystemBluetoothSettings()
            return
        }
        if (device.isConnected) {
            showSnackbar("الجهاز «${device.name}» متصل بالفعل ✅")
            return
        }
        if (!hasBluetoothConnectPermission(context)) {
            showSnackbar("يرجى منح إذن البلوتوث أو اختيار «${device.name}» من إعدادات البلوتوث")
            onOpenSystemBluetoothSettings()
            return
        }

        _uiState.update { it.copy(connectingBluetoothDeviceId = device.id) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val sysName = device.systemName.ifBlank { device.name }
                val bonded = runCatching { adapter.bondedDevices?.toList().orEmpty() }.getOrDefault(emptyList())
                val matchedDevice = bonded.firstOrNull { candidate ->
                    val candidateAddr = runCatching { candidate.address }.getOrNull()?.trim().orEmpty()
                    (device.address.isNotBlank() && candidateAddr.equals(device.address, ignoreCase = true)) ||
                        resolveBluetoothSystemName(candidate).equals(sysName, ignoreCase = true) ||
                        runCatching { candidate.name }.getOrNull()?.equals(device.name, ignoreCase = true) == true
                }

                var initiatedProfileConnect = false
                if (matchedDevice != null) {
                    for (profileType in listOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)) {
                        val proxyDeferred = kotlinx.coroutines.CompletableDeferred<BluetoothProfile?>()
                        val registered = runCatching {
                            adapter.getProfileProxy(
                                context,
                                object : BluetoothProfile.ServiceListener {
                                    override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
                                        proxyDeferred.complete(proxy)
                                    }

                                    override fun onServiceDisconnected(profile: Int) {
                                        if (!proxyDeferred.isCompleted) proxyDeferred.complete(null)
                                    }
                                },
                                profileType
                            )
                        }.getOrDefault(false)
                        if (registered) {
                            val proxy = withTimeoutOrNull(1_500L) { proxyDeferred.await() }
                            if (proxy != null) {
                                val invoked = runCatching {
                                    val connectMethod = proxy.javaClass.getMethod("connect", BluetoothDevice::class.java)
                                    connectMethod.isAccessible = true
                                    (connectMethod.invoke(proxy, matchedDevice) as? Boolean) == true
                                }.getOrDefault(false)
                                runCatching { adapter.closeProfileProxy(profileType, proxy) }
                                if (invoked) {
                                    initiatedProfileConnect = true
                                    break
                                }
                            }
                        }
                    }
                }

                if (initiatedProfileConnect) {
                    delay(1_400L)
                    refreshBluetoothDevices()
                    delay(350L)
                    val isNowConnected = _uiState.value.bluetoothDevices.any {
                        (it.id == device.id || (device.address.isNotBlank() && it.address.equals(device.address, ignoreCase = true))) &&
                            it.isConnected
                    }
                    withContext(Dispatchers.Main) {
                        if (isNowConnected) {
                            showSnackbar("تم الاتصال بـ «${device.name}» ✅")
                        } else {
                            showSnackbar("جارٍ الاتصال بـ «${device.name}»...")
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        showSnackbar("اختر «${device.name}» من شاشة بلوتوث النظام لتأكيد الاتصال")
                        onOpenSystemBluetoothSettings()
                    }
                }
            } finally {
                _uiState.update { state ->
                    if (state.connectingBluetoothDeviceId == device.id) {
                        state.copy(connectingBluetoothDeviceId = null)
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun toggleBluetoothPower(
        onLaunchSystemEnable: () -> Unit,
        onOpenSystemBluetoothSettings: () -> Unit
    ) {
        val context = getApplication<Application>()
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null) {
            showSnackbar("البلوتوث غير مدعوم على هذا الجهاز")
            return
        }
        val currentlyEnabled = runCatching { adapter.isEnabled }.getOrDefault(_uiState.value.isBluetoothEnabled)
        val hasPerm = hasBluetoothConnectPermission(context)

        if (!currentlyEnabled) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && hasPerm) {
                val toggled = runCatching {
                    @Suppress("DEPRECATION")
                    adapter.enable()
                }.getOrDefault(false)
                if (toggled) {
                    _uiState.update { it.copy(isBluetoothEnabled = true) }
                    viewModelScope.launch {
                        delay(500)
                        refreshBluetoothDevices()
                        delay(1000)
                        refreshBluetoothDevices()
                    }
                    return
                }
            }
            onLaunchSystemEnable()
        } else {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && hasPerm) {
                val toggled = runCatching {
                    @Suppress("DEPRECATION")
                    adapter.disable()
                }.getOrDefault(false)
                if (toggled) {
                    _uiState.update { it.copy(isBluetoothEnabled = false, bluetoothConnectedName = null) }
                    viewModelScope.launch {
                        delay(450)
                        refreshBluetoothDevices()
                    }
                    return
                }
            }
            showSnackbar("يرجى إيقاف البلوتوث من نافذة إعدادات النظام")
            onOpenSystemBluetoothSettings()
        }
    }

    fun openSystemBluetoothSettings() {
        val context = getApplication<Application>()
        runCatching {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            showSnackbar("تعذر فتح إعدادات البلوتوث في النظام")
        }
    }

    // Link Sources Settings ("مصدر الروابط")
    fun setLinkSourceEnabled(source: LinkSourceType, enabled: Boolean) {
        settingsManager.setLinkSourceEnabled(source, enabled)
    }

    fun updateLinkSourceConfig(source: LinkSourceType, config: LinkSourceConfig) {
        settingsManager.updateLinkSourceConfig(source, config)
    }

    fun updateLinkSourceUsername(source: LinkSourceType, username: String) {
        settingsManager.updateLinkSourceUsername(source, username)
        val clean = username.trim()
        showSnackbar(
            if (clean.isBlank()) "تمت استعادة رابط ${source.titleArabic} الرسمي"
            else "تم حفظ قناة ${source.titleArabic}: $clean ✅"
        )
    }

    fun setAllLinkSourcesEnabled(enabled: Boolean) {
        settingsManager.setAllLinkSourcesEnabled(enabled)
        showSnackbar(if (enabled) "تم تفعيل جميع مصادر الروابط ✅" else "تم تعطيل جميع مصادر الروابط")
    }

    fun updateCustomSourceConfig(config: LinkSourceConfig) {
        settingsManager.updateCustomSourceConfig(config)
    }

    fun addCustomLinkDomain(rawDomain: String) {
        val added = settingsManager.addCustomLinkDomain(rawDomain)
        if (added != null) {
            showSnackbar("تمت إضافة النطاق المخصص: $added 🌐")
        } else {
            showSnackbar("يرجى إدخال اسم نطاق صالح مثل example.com")
        }
    }

    fun removeCustomLinkDomain(domain: String) {
        settingsManager.removeCustomLinkDomain(domain)
        showSnackbar("تم حذف النطاق: $domain")
    }

    // Automatic Local Media Access + Device Scan (Zero manual pickers)
    fun acceptLocalMediaAccess() {
        settingsManager.setLocalAccessPromptSeen()
        settingsManager.updateShowLocalFiles(true)
        _uiState.update { it.copy(showLocalAccessPrompt = false) }
        registerLocalMediaObservers(_uiState.value.settings.grantedLocalFolderUris.toSet())
        scanDeviceMedia(silent = false, force = true)
    }

    fun dismissLocalAccessPrompt(markSeen: Boolean = true) {
        if (markSeen) settingsManager.setLocalAccessPromptSeen()
        _uiState.update { it.copy(showLocalAccessPrompt = false) }
        if (settingsManager.settings.value.showLocalDeviceFiles) {
            registerLocalMediaObservers(_uiState.value.settings.grantedLocalFolderUris.toSet())
            scanDeviceMedia(silent = true, force = false)
        }
    }

    fun onAppResumed() {
        stopDetachedPlayers()
        val active = _activePlayer.value
        if (active != null) {
            reconcileControllerWithUiState(active)
        } else if (RahmaPlaybackService.isServiceRunning && (controllerFuture == null || controllerFuture?.isDone == true)) {
            connectMediaController()
        }
        resumeRefreshJob?.cancel()
        val activeTabOnResume = _uiState.value.currentTab
        val shouldRefreshBluetooth = bluetoothObserversRegistered
        val shouldScanLocalOnResume = activeTabOnResume == ScreenTab.LOCAL_FILES &&
            _uiState.value.settings.showLocalDeviceFiles
        if (shouldRefreshBluetooth || shouldScanLocalOnResume) {
            resumeRefreshJob = viewModelScope.launch(vmExceptionHandler) {
                delay(650L)
                if (shouldRefreshBluetooth) {
                    withContext(Dispatchers.IO) {
                        runCatching { refreshBluetoothDevices() }
                    }
                }
                if (shouldScanLocalOnResume && _uiState.value.currentTab == ScreenTab.LOCAL_FILES) {
                    scanDeviceMedia(silent = true, force = false)
                }
            }
        }
    }

    fun handleIncomingSharedYouTube(rawUrl: String, selectedQuality: PreferredQuality? = null) {
        val clean = LinkValidator.sanitizeAndAutoCorrect(rawUrl).ifBlank { rawUrl.trim() }
        val ytId = MediaStreamResolver.extractYouTubeId(clean)
        if (ytId.isBlank()) {
            showSnackbar("الرابط المستلم ليس رابط يوتيوب صالحاً")
            return
        }
        val isShortUrl = clean.contains("/shorts/", ignoreCase = true)
        viewModelScope.launch {
            val meta = withContext(Dispatchers.IO) {
                runCatching { MediaStreamResolver.fetchLinkPreviewMetadata(clean) }.getOrNull()
            }
            val song = Song(
                id = "yt_$ytId",
                title = meta?.title?.takeIf { it.isNotBlank() } ?: "فيديو يوتيوب",
                arabicTitle = meta?.title?.takeIf { it.isNotBlank() } ?: "فيديو يوتيوب",
                category = if (isShortUrl) SongCategory.REELS else SongCategory.LATEST,
                durationFormatted = if (isShortUrl) "شورتس" else "فيديو",
                composer = meta?.channelName?.ifBlank { "يوتيوب" } ?: "يوتيوب",
                lyricist = meta?.channelHandle.orEmpty(),
                youtubeVideoId = ytId,
                thumbnailUrl = meta?.thumbnailUrl ?: "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
                sourcePlatform = meta?.channelName?.ifBlank { "يوتيوب" } ?: "يوتيوب",
                externalUrl = clean,
                isShort = isShortUrl,
                isUserImported = false,
                channelHandle = meta?.channelHandle.orEmpty(),
                mediaType = "VIDEO"
            )
            if (isShortUrl && _uiState.value.settings.openPortraitVideosInShorts) {
                forceStandardVideoPlayerForSongId = null
                openShortInVerticalPlayer(song)
            } else {
                forceStandardVideoPlayerForSongId = null
                playSongInternal(
                    song = song,
                    expandPlayer = true,
                    qualityOverride = selectedQuality,
                    retryAttempt = 0,
                    engineModeOverride = PlayerEngineMode.EXOPLAYER,
                    bypassCache = false
                )
            }
        }
    }

    fun onLocalFolderGranted(uri: Uri) {
        val uriStr = uri.toString()
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        settingsManager.setLocalAccessPromptSeen()
        settingsManager.addGrantedLocalFolderUri(uriStr)
        val mergedGranted = (_uiState.value.settings.grantedLocalFolderUris + uriStr).toSet()
        _uiState.update { it.copy(showLocalAccessPrompt = false) }
        registerLocalMediaObservers(mergedGranted)
        scanDeviceMedia(silent = true, force = true, explicitGrantedUris = mergedGranted)
        showSnackbar("تم ربط المجلد ومزامنة ملفاته تلقائياً 📁")
    }

    fun importPickedMediaUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        settingsManager.setLocalAccessPromptSeen()
        if (!_uiState.value.settings.showLocalDeviceFiles) {
            settingsManager.updateShowLocalFiles(true)
        }
        viewModelScope.launch(vmExceptionHandler) {
            try {
                val imported = withContext(Dispatchers.IO) {
                    LocalMediaScanner.buildEntitiesFromPickedUris(getApplication(), uris)
                }
                if (imported.isNotEmpty()) {
                    repository.saveLocalFiles(imported)
                    showSnackbar("تمت إضافة ${imported.size} فيديو للوسائط المحلية ✅")
                } else {
                    showSnackbar("تعذّر قراءة الملفات المحددة؛ يرجى اختيار فيديو")
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                android.util.Log.e("MainViewModel", "Failed importing picked URIs: ${t.message}", t)
                showSnackbar("تعذّر استيراد بعض الملفات المحددة")
            }
        }
    }

    fun removeGrantedLocalFolder(uriString: String) {
        val clean = uriString.trim()
        if (clean.isBlank()) return
        runCatching {
            getApplication<Application>().contentResolver.releasePersistableUriPermission(
                Uri.parse(clean),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        settingsManager.removeGrantedLocalFolderUri(clean)
        val remaining = settingsManager.settings.value.grantedLocalFolderUris.toSet()
        registerLocalMediaObservers(remaining)
        scanDeviceMedia(silent = true, force = true, explicitGrantedUris = remaining)
        showSnackbar("تمت إزالة ربط المجلد المحدد وتحديث الملفات")
    }

    fun clearAllGrantedLocalFolders() {
        val current = settingsManager.settings.value.grantedLocalFolderUris
        if (current.isEmpty()) return
        val resolver = getApplication<Application>().contentResolver
        current.forEach { uriStr ->
            runCatching {
                resolver.releasePersistableUriPermission(
                    Uri.parse(uriStr),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            settingsManager.removeGrantedLocalFolderUri(uriStr)
        }
        registerLocalMediaObservers(emptySet())
        scanDeviceMedia(silent = true, force = true, explicitGrantedUris = emptySet())
        showSnackbar("تمت إزالة ربط جميع المجلدات المحددة")
    }

    fun scanDeviceMedia(
        silent: Boolean = false,
        force: Boolean = false,
        explicitGrantedUris: Set<String>? = null
    ) {
        if (!_uiState.value.settings.showLocalDeviceFiles) return
        val now = System.currentTimeMillis()
        if (silent &&
            !force &&
            lastLocalScanAtMs > 0L &&
            (now - lastLocalScanAtMs) < 120_000L &&
            _uiState.value.localFiles.isNotEmpty()
        ) {
            return
        }
        localScanJob?.cancel()
        localScanJob = viewModelScope.launch(vmExceptionHandler) {
            _uiState.update { it.copy(isScanningLocalFiles = true) }
            try {
                val granted = explicitGrantedUris
                    ?: (settingsManager.settings.value.grantedLocalFolderUris + _uiState.value.settings.grantedLocalFolderUris).toSet()
                val deletedKeys = loadDeletedLocalFileKeys()
                val scanned = withContext(Dispatchers.IO) {
                    LocalMediaScanner.scanAllDeviceMedia(getApplication(), granted)
                        .filterNot { file ->
                            file.id in deletedKeys ||
                                file.uriString in deletedKeys ||
                                (file.folderPath.isNotBlank() && file.folderPath in deletedKeys)
                        }
                }
                repository.replaceLocalFiles(scanned)
                lastLocalScanAtMs = System.currentTimeMillis()
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching {
                        com.example.data.local.LocalMediaThumbnailHelper.preloadLocalThumbnails(
                            context = getApplication(),
                            files = scanned,
                            maxCount = 24
                        )
                    }
                }
                triggerDownloadedVideoRecognition(allowOnline = isInternetAvailable())
                if (!silent) {
                    showSnackbar("تم فحص وتحديث الملفات المحلية (${scanned.size} ملف) 📱")
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                android.util.Log.e("MainViewModel", "Local device media scan failed safely: ${t.message}", t)
                if (!silent) {
                    showSnackbar("تعذّر إكمال فحص بعض المجلدات؛ تم الحفاظ على الملفات المتاحة")
                }
            } finally {
                _uiState.update { it.copy(isScanningLocalFiles = false) }
            }
        }
    }

    fun scanComprehensiveDeviceMedia() {
        scanDeviceMedia(silent = false, force = true)
    }

    fun setLocalMediaDisplayMode(mode: LocalMediaDisplayMode) {
        settingsManager.updateLocalMediaDisplayMode(mode)
    }

    fun updateLocalMediaLayoutMode(mode: LocalMediaLayoutMode) {
        settingsManager.updateLocalMediaLayoutMode(mode)
    }

    fun updateLocalMediaSortOption(option: LocalMediaSortOption) {
        settingsManager.updateLocalMediaSortOption(option)
    }

    fun updateLocalMediaSortAscending(ascending: Boolean) {
        settingsManager.updateLocalMediaSortAscending(ascending)
    }

    fun updateHideLocalVideosUnderOneMinute(hide: Boolean) {
        settingsManager.updateHideLocalVideosUnderOneMinute(hide)
    }

    fun updateShowLocalMediaInHomeFeed(show: Boolean) {
        settingsManager.updateShowLocalMediaInHomeFeed(show)
        showSnackbar(
            if (show) "سيتم عرض الفيديوهات المحلية في الصفحة الرئيسية 📱"
            else "تم إخفاء الفيديوهات المحلية من الصفحة الرئيسية"
        )
    }

    fun updateShowLocalMediaInSearch(show: Boolean) {
        settingsManager.updateShowLocalMediaInSearch(show)
        showSnackbar(
            if (show) "سيتم عرض الفيديوهات المحلية عند البحث 🔍"
            else "تم إخفاء الفيديوهات المحلية من البحث"
        )
    }

    fun updateShowReelsInHome(show: Boolean) {
        settingsManager.updateShowReelsInHome(show)
        showSnackbar(if (show) "سيتم عرض قسم الريلز في الصفحة الرئيسية ✨" else "تم إخفاء قسم الريلز من الصفحة الرئيسية")
    }

    fun updateShowReelsCount(show: Boolean) {
        settingsManager.updateShowReelsCount(show)
        showSnackbar(if (show) "تم تفعيل عرض عدد الريلزات 🔢" else "تم إخفاء قراءة عدد الريلزات")
    }

    fun updateAiSearchEnabled(enabled: Boolean) {
        settingsManager.updateAiSearchEnabled(enabled)
        if (!enabled) {
            dismissGroundedSearch()
        }
        showSnackbar(if (enabled) "تم تفعيل البحث بالذكاء الاصطناعي ✨" else "تم إيقاف وإخفاء البحث بالذكاء الاصطناعي")
    }

    fun markUsageHintSeen(hint: com.example.ui.components.UsageHintType) {
        settingsManager.markUsageHintSeen(hint.id)
    }

    fun resetUsageHints() {
        settingsManager.resetSeenUsageHints()
        showSnackbar("تمت إعادة تفعيل تلميحات الاستخدام لجميع الميزات ✨")
    }

    fun setPlayerGestureControlsEnabled(enabled: Boolean) {
        settingsManager.updatePlayerGestureControlsEnabled(enabled)
        showSnackbar(
            if (enabled) "تم تفعيل إيماءات الصوت (المنتصف) والسطوع (اليسار) داخل المشغل"
            else "تم إيقاف إيماءات الصوت والسطوع داخل المشغل"
        )
    }

    private fun registerLocalMediaObservers(grantedFolders: Set<String>) {
        if (lastObservedLocalFolders == grantedFolders && mediaContentObserver != null) return
        lastObservedLocalFolders = grantedFolders
        localObserverJob?.cancel()
        localObserverJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            try {
                val resolver = getApplication<Application>().contentResolver
                mediaContentObserver?.let { existing ->
                    runCatching { resolver.unregisterContentObserver(existing) }
                }
                val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) {
                        scheduleSilentLocalRescan()
                    }
                }
                mediaContentObserver = observer
                runCatching {
                    resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        resolver.registerContentObserver(MediaStore.Downloads.EXTERNAL_CONTENT_URI, true, observer)
                    }
                }
                grantedFolders.forEach { uriStr ->
                    runCatching {
                        val treeUri = Uri.parse(uriStr)
                        val docId = DocumentsContract.getTreeDocumentId(treeUri)
                        val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                        resolver.registerContentObserver(childUri, true, observer)
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                android.util.Log.w("MainViewModel", "Local media observer setup skipped: ${t.message}")
            }
        }
    }

    private fun scheduleSilentLocalRescan() {
        if (_uiState.value.isScanningLocalFiles) return
        val now = System.currentTimeMillis()
        if (lastLocalScanAtMs > 0L && (now - lastLocalScanAtMs) < 45_000L) return
        localRefreshJob?.cancel()
        localRefreshJob = viewModelScope.launch(vmExceptionHandler) {
            delay(4_000L)
            if (_uiState.value.isScanningLocalFiles) return@launch
            val afterDelay = System.currentTimeMillis()
            if (lastLocalScanAtMs > 0L && (afterDelay - lastLocalScanAtMs) < 45_000L) return@launch
            scanDeviceMedia(silent = true, force = true)
        }
    }

    fun updateAutoPlayNext(enabled: Boolean) = settingsManager.updateAutoPlayNext(enabled)
    fun updateRememberPosition(enabled: Boolean) {
        settingsManager.updateRememberPosition(enabled)
        if (enabled) {
            val st = _playerState.value
            val activeSong = st.currentSong
            if (activeSong != null) {
                val livePosSec = maxOf(
                    ((_activePlayer.value?.currentPosition?.coerceAtLeast(0L) ?: 0L) / 1000L).toInt(),
                    st.currentPositionSeconds
                )
                if (livePosSec > 0) {
                    val effectiveDur = st.durationSeconds.coerceAtLeast(activeSong.durationSeconds)
                    persistPlaybackPositionForSong(activeSong, livePosSec, effectiveDur)
                }
            }
        }
    }
    fun updateQuality(quality: PreferredQuality) {
        val prevQuality = _uiState.value.settings.preferredQuality
        val prevHeight = _uiState.value.settings.preferredQualityHeightPx
        val newHeight = if (quality == PreferredQuality.AUTO) null else quality.maxHeightPx
        settingsManager.updateQualitySelection(quality, newHeight)
        if (quality != prevQuality || newHeight != prevHeight) {
            if (_playerState.value.currentSong != null) {
                changeActivePlaybackQualityHeight(
                    targetHeightPx = newHeight,
                    persistToSettings = false,
                    explicitQualityOverride = quality
                )
            } else {
                _playerState.update {
                    it.copy(
                        activeQualityOverride = quality,
                        activeQualityHeightPx = newHeight
                    )
                }
            }
        }
    }

    fun updateAutoRepeat(enabled: Boolean) {
        settingsManager.updateAutoRepeat(enabled)
        if (enabled) {
            settingsManager.updateAutoShuffle(false)
        } else {
            settingsManager.updateAutoPlayNext(true)
        }
        withActivePlayer {
            repeatMode = if (enabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        }
        _playerState.update {
            it.copy(
                isLooping = enabled,
                isShuffle = if (enabled) false else it.isShuffle
            )
        }
    }

    fun updateLyricsSync(enabled: Boolean) = settingsManager.updateLyricsSync(enabled)
    fun updateWifiOnly(enabled: Boolean) = settingsManager.updateWifiOnly(enabled)
    fun updateDefaultDownloadType(type: String) = settingsManager.setDefaultDownloadType(type)
    fun updateDownloadQuality(quality: PreferredQuality) = settingsManager.setDownloadQuality(quality)
    fun updateShortsDownloadQuality(
        quality: PreferredQuality,
        heightPx: Int = 0,
        remembered: Boolean = _uiState.value.settings.shortsDownloadQualityRemembered
    ) = settingsManager.setShortsDownloadQuality(quality, heightPx, remembered)
    fun updateShortsDownloadQualityRemembered(remembered: Boolean) =
        settingsManager.setShortsDownloadQualityRemembered(remembered)
    fun updateAudioDownloadQuality(quality: AudioDownloadQuality) = settingsManager.setAudioDownloadQuality(quality)
    fun updateDownloadPreferences(
        defaultType: String,
        videoQuality: PreferredQuality,
        audioQuality: AudioDownloadQuality
    ) {
        settingsManager.setDefaultDownloadType(defaultType)
        settingsManager.setDownloadQuality(videoQuality)
        settingsManager.setAudioDownloadQuality(audioQuality)
    }
    fun updateDownloadStorageLocation(location: DownloadStorageLocation) {
        settingsManager.setDownloadStorageLocation(location)
        val customTreeUri = settingsManager.settings.value.customDownloadTreeUri
        if (location == DownloadStorageLocation.CUSTOM_FOLDER && customTreeUri.isNotBlank()) {
            viewModelScope.launch(vmExceptionHandler) {
                repository.syncCustomDownloadFolderVideos(customTreeUri)
                triggerDownloadedVideoRecognition(allowOnline = isInternetAvailable())
                val updatedSize = withContext(Dispatchers.IO) { repository.calculateDownloadsStorageFormatted() }
                _uiState.update { it.copy(downloadsStorageSizeFormatted = updatedSize) }
            }
        }
    }
    fun selectCustomDownloadFolder(treeUri: Uri) {
        viewModelScope.launch {
            val setup = withContext(Dispatchers.IO) {
                com.example.data.DownloadFolderManager.prepareCustomDownloadLocation(
                    context = getApplication(),
                    treeUri = treeUri
                )
            }
            if (setup != null) {
                settingsManager.setCustomDownloadFolder(
                    treeUri = setup.treeUri,
                    folderName = setup.displayLabel,
                    switchToCustom = true
                )
                val syncedCount = runCatching {
                    repository.syncCustomDownloadFolderVideos(setup.treeUri)
                }.getOrDefault(0)
                triggerDownloadedVideoRecognition(allowOnline = isInternetAvailable())
                val updatedSize = withContext(Dispatchers.IO) {
                    repository.calculateDownloadsStorageFormatted()
                }
                _uiState.update { it.copy(downloadsStorageSizeFormatted = updatedSize) }
                val message = if (syncedCount > 0) {
                    "تم تحديد مكان التنزيلات وعرض $syncedCount فيديو في قسم التنزيلات بالمكتبة ✓"
                } else {
                    "تم تحديد مكان التنزيلات وإنشاء مجلد «${setup.appFolderName}» وبداخله (${com.example.data.DownloadFolderManager.VIDEO_SUBFOLDER_NAME} و ${com.example.data.DownloadFolderManager.AUDIO_SUBFOLDER_NAME}) ✓"
                }
                showSnackbar(message)
            } else {
                showSnackbar("تعذر الوصول إلى المجلد المحدد أو إنشاء مجلدات التطبيق بداخله")
            }
        }
    }
    fun updateAutoRetryDownload(enabled: Boolean) = settingsManager.setAutoRetryDownload(enabled)
    fun updateDownloadAutoRetryCount(count: Int) = settingsManager.setDownloadAutoRetryCount(count)

    fun updateDefaultVideoMode(videoMode: Boolean) {
        settingsManager.setDefaultVideoMode(videoMode)
        _playerState.update { it.copy(isVideoMode = videoMode) }
    }

    fun updateDefaultPlaybackSpeed(speed: Float) {
        settingsManager.setDefaultPlaybackSpeed(speed)
        withActivePlayer { setPlaybackSpeed(speed) }
        _playerState.update { it.copy(playbackSpeed = speed) }
    }

    fun updateVideoAspectMode(mode: VideoAspectMode) = settingsManager.setVideoAspectMode(mode)
    fun updateSilentWebFallbackEnabled(enabled: Boolean) = settingsManager.setSilentWebFallbackEnabled(enabled)

    fun updateNotifications(enabled: Boolean) = settingsManager.updateNotifications(enabled)
    fun updateVibrate(enabled: Boolean) = settingsManager.updateVibrate(enabled)

    fun updateSleepTimer(minutes: Int) {
        settingsManager.updateSleepTimer(minutes)
        sleepTimerJob?.cancel()
        if (minutes > 0) {
            sleepTimerJob = viewModelScope.launch {
                delay(minutes * 60 * 1000L)
                withActivePlayer { pause() }
                settingsManager.updateSleepTimer(0)
                showSnackbar("انتهى مؤقت النوم، تم إيقاف التشغيل 🌙")
            }
            showSnackbar("تم ضبط مؤقت النوم على $minutes دقيقة")
        } else {
            showSnackbar("تم إيقاف مؤقت النوم")
        }
    }

    private var pendingSystemDeleteLocalFile: LocalFileEntity? = null

    private fun deletedLocalFilesPrefs() =
        getApplication<Application>().getSharedPreferences("deleted_local_files_prefs", Context.MODE_PRIVATE)

    private fun loadDeletedLocalFileKeys(): Set<String> =
        deletedLocalFilesPrefs().getStringSet("deleted_keys", emptySet())?.toSet() ?: emptySet()

    private fun recordDeletedLocalFileKeys(file: LocalFileEntity) {
        val prefs = deletedLocalFilesPrefs()
        val updated = (prefs.getStringSet("deleted_keys", emptySet()) ?: emptySet()).toMutableSet()
        updated.add(file.id)
        if (file.uriString.isNotBlank()) updated.add(file.uriString)
        if (file.folderPath.startsWith("/")) updated.add(file.folderPath)
        prefs.edit().putStringSet("deleted_keys", updated).apply()
    }

    private fun clearDeletedLocalFileKeys(files: List<LocalFileEntity>) {
        if (files.isEmpty()) return
        val prefs = deletedLocalFilesPrefs()
        val updated = (prefs.getStringSet("deleted_keys", emptySet()) ?: emptySet()).toMutableSet()
        var changed = false
        files.forEach { f ->
            if (updated.remove(f.id)) changed = true
            if (f.uriString.isNotBlank() && updated.remove(f.uriString)) changed = true
            if (f.folderPath.isNotBlank() && updated.remove(f.folderPath)) changed = true
        }
        if (changed) {
            prefs.edit().putStringSet("deleted_keys", updated).apply()
        }
    }

    // Local files actions
    fun importLocalFiles(files: List<LocalFileEntity>) {
        viewModelScope.launch {
            clearDeletedLocalFileKeys(files)
            repository.saveLocalFiles(files)
            showSnackbar("تم استيراد ${files.size} ملف للوسائط المحلية بنجاح 📁")
        }
    }

    fun deleteLocalFile(id: String) {
        deleteLocalFile(id = id, onRequireSystemDeleteConfirmation = null)
    }

    fun deleteLocalFile(
        id: String,
        onRequireSystemDeleteConfirmation: ((IntentSenderRequest) -> Unit)?
    ) {
        val appCtx = getApplication<Application>()
        val target = _uiState.value.localFiles.firstOrNull { it.id == id }

        // Immediately remove from visible list so UI reflects deletion without lag
        _uiState.update { state ->
            state.copy(localFiles = state.localFiles.filterNot { it.id == id })
        }

        viewModelScope.launch {
            if (target != null) {
                recordDeletedLocalFileKeys(target)
            }
            // If this local file came from an in-app download, delete the linked download record & files too
            if (id.startsWith("dl_local_")) {
                val dlId = id.removePrefix("dl_local_")
                DownloadEngineManager.deleteDownload(
                    context = appCtx,
                    downloadId = dlId,
                    localFilePath = target?.folderPath?.takeIf { it.startsWith("/") } ?: target?.uriString.orEmpty()
                )
            }

            var deletedFromStorage = false
            var pendingSenderRequest: IntentSenderRequest? = null

            if (target != null) {
                withContext(Dispatchers.IO) {
                    // Delete companion thumbnail if stored locally
                    if (target.thumbnailLocalPath.isNotBlank()) {
                        runCatching { java.io.File(target.thumbnailLocalPath).delete() }
                    }

                    // 1. Try direct filesystem deletion first when a real file path is known
                    val directPath = when {
                        target.folderPath.startsWith("/") -> target.folderPath
                        target.uriString.startsWith("file://") -> Uri.parse(target.uriString).path
                        else -> null
                    }
                    if (!directPath.isNullOrBlank()) {
                        val file = java.io.File(directPath)
                        if (file.exists()) {
                            deletedFromStorage = runCatching { file.delete() }.getOrDefault(false)
                            if (deletedFromStorage) {
                                runCatching {
                                    android.media.MediaScannerConnection.scanFile(
                                        appCtx,
                                        arrayOf(directPath),
                                        null,
                                        null
                                    )
                                }
                            }
                        } else {
                            deletedFromStorage = true
                        }
                    }

                    // 2. Try SAF / ContentResolver / MediaStore deletion for content:// URIs
                    if (!deletedFromStorage && target.uriString.startsWith("content://")) {
                        val parsedUri = runCatching { Uri.parse(target.uriString) }.getOrNull()
                        if (parsedUri != null) {
                            deletedFromStorage = com.example.data.DownloadFolderManager.deleteMediaAtPath(
                                appCtx,
                                target.uriString
                            )
                            if (!deletedFromStorage &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                                target.uriString.startsWith("content://media/", ignoreCase = true)
                            ) {
                                runCatching {
                                    val deletePi = MediaStore.createDeleteRequest(
                                        appCtx.contentResolver,
                                        listOf(parsedUri)
                                    )
                                    pendingSenderRequest = IntentSenderRequest.Builder(deletePi.intentSender).build()
                                }
                            }
                        }
                    }
                }
            }

            repository.deleteLocalFile(id)

            val sender = pendingSenderRequest
            if (sender != null && onRequireSystemDeleteConfirmation != null) {
                pendingSystemDeleteLocalFile = target
                onRequireSystemDeleteConfirmation(sender)
            } else if (deletedFromStorage) {
                showSnackbar("تم حذف الملف نهائياً 🗑️")
            } else {
                showSnackbar("تم حذف الملف من القائمة 🗑️")
            }
        }
    }

    fun onSystemLocalDeleteResult(approved: Boolean) {
        val pending = pendingSystemDeleteLocalFile
        pendingSystemDeleteLocalFile = null
        if (approved) {
            if (pending != null) {
                viewModelScope.launch {
                    repository.deleteLocalFile(pending.id)
                }
            }
            showSnackbar("تم حذف الملف نهائياً من الجهاز 🗑️")
        } else {
            showSnackbar("تمت إزالة الملف من قائمة التطبيق")
        }
    }

    fun clearAllLocalFiles() {
        viewModelScope.launch {
            repository.clearLocalFiles()
            showSnackbar("تم مسح جميع الملفات المحلية")
        }
    }

    private fun localFileToSong(file: LocalFileEntity): Song {
        val mediaType = LocalMediaScanner.resolveEntityMediaType(file)
        val cleanTitle = com.example.data.DownloadFolderManager.cleanRecognizedVideoTitle(file.displayName)
        val isRecognizedDownload = file.id.startsWith("dl_local_") ||
            com.example.data.DownloadFolderManager.hasFullVideoSuffix(file.displayName) ||
            com.example.data.DownloadFolderManager.hasFullVideoSuffix(file.folderPath)
        val recognizedChannel = com.example.data.DownloadedVideoRecognizer.sanitizeChannelName(file.publisherName)
        val resBadge = LocalMediaScanner.formatResolutionBadge(file.widthPx, file.heightPx)
        val infoStat = buildList {
            if (isRecognizedDownload) add("تم التحميل")
            if (!resBadge.isNullOrBlank()) add(resBadge)
            if (file.sizeFormatted.isNotBlank()) add(file.sizeFormatted)
        }.joinToString(" • ")
        val isShortOrPortrait = LocalMediaScanner.isShortOrPortraitLocalFile(file)
        val fileTs = if (file.dateModified > 0L) file.dateModified else file.addedAt
        val relativeFileDate = RahmaCatalog.formatRelativePublishTime("", timestampMs = fileTs)
        val normalizedLocalPath = file.folderPath.takeIf { it.startsWith("/") } ?: file.uriString
        val effectiveDurationMs = when {
            file.durationMs > 0L -> file.durationMs
            else -> LocalMediaScanner.getCachedDurationMs(file.uriString).takeIf { it > 0L }
                ?: LocalMediaScanner.getCachedDurationMs(file.folderPath).takeIf { it > 0L }
                ?: 0L
        }
        val effectiveDurationFormatted = when {
            effectiveDurationMs > 0L -> LocalMediaScanner.formatDuration(effectiveDurationMs)
            LocalMediaScanner.isValidDurationLabel(file.durationFormatted) -> file.durationFormatted.trim()
            else -> ""
        }
        val resolvedSavedThumb = com.example.data.local.LocalMediaThumbnailHelper.resolveExistingLocalImageUri(
            file.thumbnailLocalPath
        )
        val thumb = resolvedSavedThumb
            ?: file.thumbnailLocalPath.takeIf { it.isNotBlank() }
            ?: file.uriString
        return Song(
            id = "local_${file.id}",
            title = cleanTitle,
            arabicTitle = cleanTitle,
            category = if (isShortOrPortrait) SongCategory.REELS else SongCategory.LOCAL_MEDIA,
            durationSeconds = (effectiveDurationMs / 1000L).toInt().coerceAtLeast(0),
            durationFormatted = effectiveDurationFormatted,
            viewsCount = infoStat,
            publishDate = relativeFileDate,
            releaseYear = "",
            description = listOfNotNull(
                recognizedChannel.takeIf { it.isNotBlank() },
                infoStat.takeIf { it.isNotBlank() }
            ).joinToString(" • "),
            lyrics = buildString {
                append("الاسم:\n$cleanTitle")
                if (recognizedChannel.isNotBlank()) append("\n\nالقناة:\n$recognizedChannel")
                if (file.sizeFormatted.isNotBlank()) append("\n\nالحجم:\n${file.sizeFormatted}")
            },
            composer = recognizedChannel,
            lyricist = file.folderName,
            sourcePlatform = recognizedChannel,
            channelId = if (recognizedChannel.isNotBlank()) "channel_$recognizedChannel" else "",
            channelHandle = recognizedChannel,
            mediaType = mediaType,
            isVideoAvailable = mediaType == "VIDEO",
            isShort = isShortOrPortrait,
            isUserImported = !isRecognizedDownload,
            externalUrl = file.uriString,
            resolvedStreamUrl = file.uriString,
            localFilePath = normalizedLocalPath,
            thumbnailUrl = thumb,
            thumbnailLocalPath = file.thumbnailLocalPath,
            widthPx = file.widthPx,
            heightPx = file.heightPx
        )
    }

    private fun resolveLocalPlayableUriForSong(song: Song, excludeUri: String? = null): String? {
        val appCtx = getApplication<Application>()
        val excluded = excludeUri?.trim().orEmpty()

        // 1. Completed downloaded file
        val downloaded = _uiState.value.downloads.find { it.songId == song.id }
        if (downloaded != null && downloaded.localFilePath.isNotBlank()) {
            val dlPlayable = com.example.data.DownloadFolderManager.toPlayableUriString(downloaded.localFilePath)
            if (dlPlayable != excluded &&
                com.example.data.DownloadFolderManager.mediaExistsAndNonEmpty(appCtx, downloaded.localFilePath)
            ) {
                return dlPlayable
            }
        }

        // 2. Match LocalFileEntity for local videos (provides both content:// URI and filesystem fallback path)
        val matchedLocal = if (song.id.startsWith("local_")) {
            val rawId = song.id.removePrefix("local_")
            _uiState.value.localFiles.firstOrNull { it.id == rawId }
        } else {
            _uiState.value.localFiles.firstOrNull {
                (!song.externalUrl.isNullOrBlank() && it.uriString == song.externalUrl) ||
                    (!song.resolvedStreamUrl.isNullOrBlank() && it.uriString == song.resolvedStreamUrl)
            }
        }

        val primaryRaw = listOfNotNull(
            matchedLocal?.uriString?.takeIf { AppCacheManager.isLocalMediaUri(it) && it.trim() != excluded },
            song.resolvedStreamUrl?.takeIf { AppCacheManager.isLocalMediaUri(it) && it.trim() != excluded },
            song.externalUrl?.takeIf { AppCacheManager.isLocalMediaUri(it) && it.trim() != excluded },
            song.localFilePath?.takeIf { AppCacheManager.isLocalMediaUri(it) && it.trim() != excluded }
        ).firstOrNull()

        val fallbackPath = listOfNotNull(
            matchedLocal?.folderPath?.takeIf { it.startsWith("/") },
            song.localFilePath?.takeIf { it.startsWith("/") }
        ).firstOrNull()

        if (primaryRaw != null || fallbackPath != null) {
            val resolved = LocalMediaScanner.resolvePlayableLocalUri(
                context = appCtx,
                rawUri = primaryRaw,
                fallbackFilePath = fallbackPath
            )
            if (!resolved.isNullOrBlank() && resolved != excluded) {
                return resolved
            }
            if (fallbackPath != null) {
                val fileUri = com.example.data.DownloadFolderManager.toPlayableUriString(fallbackPath)
                if (fileUri.isNotBlank() && fileUri != excluded) {
                    return fileUri
                }
            }
        }
        return null
    }

    internal fun buildSortedLocalVideoSongs(
        folderNameFilter: String? = null,
        searchQuery: String = ""
    ): List<Song> {
        val state = _uiState.value
        val recentPlayedMap = state.recentPlayed.associate { it.song.id to it.playedAt }
        val filteredFiles = LocalMediaScanner.filterAndSortLocalMedia(
            items = state.localFiles,
            query = searchQuery,
            typeFilter = LocalMediaType.ALL,
            sortOption = state.settings.localMediaSortOption,
            sortAscending = state.settings.localMediaSortAscending,
            hideUnderOneMinute = state.settings.hideLocalVideosUnderOneMinute,
            recentPlayedMap = recentPlayedMap
        )
        val scopedFiles = if (!folderNameFilter.isNullOrBlank()) {
            filteredFiles.filter { it.folderName.trim().equals(folderNameFilter.trim(), ignoreCase = true) }
        } else {
            filteredFiles
        }
        return scopedFiles.map(::localFileToSong)
    }

    internal fun buildSortedDownloadedVideoSongs(
        preferredOrderedSongs: List<Song> = emptyList(),
        includeReels: Boolean = false
    ): List<Song> {
        if (preferredOrderedSongs.isNotEmpty()) {
            return preferredOrderedSongs.distinctBy { it.id }
        }
        val state = _uiState.value
        val completed = state.downloads.filter { dl ->
            dl.status == DownloadStatus.COMPLETED && dl.downloadType == DownloadType.FULL_VIDEO
        }
        val byKind = completed.filter { dl ->
            val isReel = com.example.ui.screens.isDownloadedReelItem(dl, state.allSongs)
            if (includeReels) isReel else !isReel
        }.ifEmpty { completed }
        val sorted = if (state.settings.librarySortNewestFirst) {
            byKind.sortedByDescending { it.downloadedAt }
        } else {
            byKind.sortedBy { it.downloadedAt }
        }
        return sorted.map { dl ->
            val linked = state.allSongs.firstOrNull {
                it.id == dl.songId || (dl.youtubeVideoId.isNotBlank() && it.youtubeVideoId == dl.youtubeVideoId)
            }
            val playableUri = com.example.data.DownloadFolderManager.toPlayableUriString(dl.localFilePath)
            val isReel = com.example.ui.screens.isDownloadedReelItem(dl, state.allSongs)
            val effectiveW = dl.widthPx.takeIf { it > 0 } ?: (linked?.widthPx ?: 0)
            val effectiveH = dl.heightPx.takeIf { it > 0 } ?: (linked?.heightPx ?: 0)
            if (linked != null) {
                linked.copy(
                    id = dl.songId.ifBlank { linked.id },
                    arabicTitle = dl.title.ifBlank { linked.arabicTitle },
                    localFilePath = dl.localFilePath,
                    resolvedStreamUrl = playableUri.ifBlank { linked.resolvedStreamUrl },
                    isShort = isReel,
                    widthPx = effectiveW,
                    heightPx = effectiveH
                )
            } else {
                Song(
                    id = dl.songId.ifBlank { dl.id },
                    title = dl.title,
                    arabicTitle = dl.title,
                    category = if (isReel) SongCategory.REELS else SongCategory.LATEST,
                    durationFormatted = dl.durationFormatted,
                    viewsCount = dl.fileSizeFormatted,
                    releaseYear = "بدون إنترنت",
                    sourcePlatform = "التنزيلات",
                    mediaType = "VIDEO",
                    isVideoAvailable = true,
                    isShort = isReel,
                    youtubeVideoId = dl.youtubeVideoId,
                    externalUrl = dl.sourceUrl.ifBlank { playableUri },
                    resolvedStreamUrl = playableUri,
                    localFilePath = dl.localFilePath,
                    thumbnailUrl = dl.thumbnailUrl.ifBlank { playableUri },
                    widthPx = effectiveW,
                    heightPx = effectiveH
                )
            }
        }.distinctBy { it.id }
    }

    fun resolvePlayerChannelSuggestionKey(song: Song): String {
        return song.channelId.trim()
            .ifBlank { song.channelHandle.trim() }
            .ifBlank { RahmaCatalog.displayChannelName(song).trim() }
    }

    fun loadSameChannelSuggestionsForPlayer(song: Song) {
        if (RahmaCatalog.isLocalMediaSong(song)) return
        val cacheKey = resolvePlayerChannelSuggestionKey(song)
        if (cacheKey.isBlank()) return
        if (_playerSameChannelSuggestions.value.containsKey(cacheKey)) return

        val queryTarget = song.channelId.trim()
            .ifBlank { song.channelHandle.trim() }
        if (queryTarget.isBlank()) return

        playerSameChannelJob?.cancel()
        playerSameChannelJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            _isLoadingPlayerSameChannel.value = true
            try {
                val basimMode = _uiState.value.settings.basimKarbalaiModeEnabled
                val fetched = runCatching {
                    OfficialChannelFeedService.fetchChannelSongsByIdOrHandle(
                        channelIdOrHandle = queryTarget,
                        basimMode = basimMode
                    )
                }.getOrDefault(emptyList())
                _playerSameChannelSuggestions.update { current ->
                    current + (cacheKey to fetched)
                }
            } finally {
                _isLoadingPlayerSameChannel.value = false
            }
        }
    }

    fun buildAllCompletedDownloadedSongs(
        downloads: List<DownloadedMedia>,
        allSongs: List<Song>
    ): List<Song> {
        val completed = downloads
            .filter { dl ->
                dl.status == DownloadStatus.COMPLETED &&
                    !dl.isCloudOnly &&
                    dl.localFilePath.isNotBlank()
            }
            .sortedByDescending { it.downloadedAt }
        if (completed.isEmpty()) return emptyList()

        val bySongId = allSongs.associateBy { it.id }
        val byYtId = allSongs
            .filter { it.youtubeVideoId.isNotBlank() }
            .associateBy { it.youtubeVideoId.trim().lowercase() }

        return completed.map { dl ->
            val linked = dl.songId.trim().takeIf { it.isNotBlank() }?.let { bySongId[it] }
                ?: dl.youtubeVideoId.trim().lowercase().takeIf { it.isNotBlank() }?.let { byYtId[it] }
            val playableUri = com.example.data.DownloadFolderManager.toPlayableUriString(dl.localFilePath)
            val isAudioOnly = dl.downloadType == DownloadType.AUDIO_ONLY
            val isReel = !isAudioOnly && com.example.ui.screens.isDownloadedReelItem(dl, allSongs)
            val effectiveW = dl.widthPx.takeIf { it > 0 } ?: (linked?.widthPx ?: 0)
            val effectiveH = dl.heightPx.takeIf { it > 0 } ?: (linked?.heightPx ?: 0)
            if (linked != null) {
                linked.copy(
                    id = dl.songId.ifBlank { linked.id },
                    arabicTitle = dl.title.ifBlank { linked.arabicTitle },
                    localFilePath = dl.localFilePath,
                    resolvedStreamUrl = playableUri.ifBlank { linked.resolvedStreamUrl },
                    mediaType = if (isAudioOnly) "AUDIO" else linked.mediaType,
                    isVideoAvailable = !isAudioOnly,
                    isShort = isReel,
                    widthPx = effectiveW,
                    heightPx = effectiveH
                )
            } else {
                Song(
                    id = dl.songId.ifBlank { dl.id },
                    title = dl.title,
                    arabicTitle = dl.title,
                    category = if (isReel) SongCategory.REELS else SongCategory.LATEST,
                    durationFormatted = dl.durationFormatted,
                    viewsCount = dl.fileSizeFormatted,
                    releaseYear = "بدون إنترنت",
                    sourcePlatform = "التنزيلات",
                    mediaType = if (isAudioOnly) "AUDIO" else "VIDEO",
                    isVideoAvailable = !isAudioOnly,
                    isShort = isReel,
                    youtubeVideoId = dl.youtubeVideoId,
                    externalUrl = dl.sourceUrl.ifBlank { playableUri },
                    resolvedStreamUrl = playableUri,
                    localFilePath = dl.localFilePath,
                    thumbnailUrl = dl.thumbnailUrl.ifBlank { playableUri },
                    widthPx = effectiveW,
                    heightPx = effectiveH
                )
            }
        }.distinctBy { it.youtubeVideoId.trim().lowercase().ifBlank { it.id } }
    }

    fun playLocalFile(
        file: LocalFileEntity,
        source: PortraitVideoSource = PortraitVideoSource.LOCAL_FILES,
        folderChannelScope: String? = null,
        orderedContextFiles: List<LocalFileEntity> = emptyList(),
        resumePositionMs: Long = 0L
    ) {
        val mediaType = LocalMediaScanner.resolveEntityMediaType(file)
        if (mediaType == "IMAGE") {
            showSnackbar("معاينة الصور متاحة مباشرة داخل تبويب الوسائط المحلية 🖼️")
            return
        }
        val localSong = localFileToSong(file)
        val settings = _uiState.value.settings
        val folderName = file.folderName.trim().ifBlank { "المجلد المحلي" }
        val effectiveFolderScope = when {
            !folderChannelScope.isNullOrBlank() -> folderChannelScope.trim()
            settings.localMediaDisplayMode == LocalMediaDisplayMode.CHANNELS ||
                settings.localMediaSortOption == LocalMediaSortOption.FOLDER -> folderName
            else -> null
        }

        val queueSongs = if (orderedContextFiles.isNotEmpty()) {
            val scoped = if (!effectiveFolderScope.isNullOrBlank()) {
                orderedContextFiles.filter {
                    LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" &&
                        it.folderName.trim().equals(effectiveFolderScope, ignoreCase = true)
                }
            } else {
                orderedContextFiles.filter { LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" }
            }
            val mapped = scoped.map(::localFileToSong).distinctBy { it.id }
            if (mapped.any { it.id == localSong.id }) mapped else listOf(localSong) + mapped
        } else {
            val mapped = buildSortedLocalVideoSongs(folderNameFilter = effectiveFolderScope)
            if (mapped.any { it.id == localSong.id }) mapped else listOf(localSong) + mapped
        }

        playSongOrPortraitShorts(
            song = localSong,
            source = source,
            expandPlayer = true,
            explicitQueue = queueSongs,
            localFolderShortsScope = folderName,
            startPositionMs = resumePositionMs
        )
    }

    fun resumeLastPlayedLocalFile(file: LocalFileEntity) {
        val localSongId = "local_${file.id}"
        val activeSong = _playerState.value.currentSong
        val activePlayer = _activePlayer.value
        if (activeSong?.id == localSongId && activePlayer != null) {
            if (!activePlayer.isPlaying) {
                activePlayer.play()
            }
            _playerState.update { it.copy(isExpanded = true, isPlaying = true) }
            return
        }
        val savedPosSec = settingsManager.getPlaybackPosition(
            songId = localSongId,
            durationSeconds = (file.durationMs / 1000L).toInt().coerceAtLeast(0),
            mediaUri = file.uriString
        ).coerceAtLeast(0)
        playLocalFile(
            file = file,
            source = PortraitVideoSource.LOCAL_FILES,
            resumePositionMs = savedPosSec * 1000L
        )
    }

    fun playDownloadedSong(
        song: Song,
        orderedDownloadsQueue: List<Song> = emptyList(),
        source: PortraitVideoSource = PortraitVideoSource.LIBRARY
    ) {
        val isReel = song.isShort || song.isPortraitVideo || song.category == SongCategory.REELS
        val dlQueue = buildSortedDownloadedVideoSongs(
            preferredOrderedSongs = orderedDownloadsQueue,
            includeReels = isReel
        ).let { list ->
            if (list.any { it.id == song.id }) list else listOf(song) + list
        }
        playSongOrPortraitShorts(
            song = song,
            source = source,
            expandPlayer = true,
            explicitQueue = dlQueue,
            localFolderShortsScope = "التنزيلات",
            scopedShortsList = if (isReel) dlQueue else null
        )
    }

    fun playSongFromChannel(
        song: Song,
        source: PortraitVideoSource = PortraitVideoSource.HOME
    ) {
        val chState = _uiState.value.channelState
        val isFromSelectedPlaylist = chState.selectedPlaylist != null &&
            chState.selectedPlaylistVideos.any { it.id == song.id }
        val channelQueue = when {
            isFromSelectedPlaylist -> chState.selectedPlaylistVideos
            chState.videos.any { it.id == song.id } -> chState.videos
            chState.isLocalFolderChannel -> buildSortedLocalVideoSongs(folderNameFilter = chState.channelTitle)
            else -> chState.videos.ifEmpty { listOf(song) }
        }
        val scopedShorts = when {
            isFromSelectedPlaylist && RahmaCatalog.isShortClipSong(song) -> {
                chState.selectedPlaylistVideos.filter(RahmaCatalog::isShortClipSong).ifEmpty { listOf(song) }
            }
            chState.isLocalFolderChannel && chState.reels.isNotEmpty() -> chState.reels
            else -> null
        }
        playSongOrPortraitShorts(
            song = song,
            source = source,
            expandPlayer = true,
            explicitQueue = channelQueue,
            localFolderShortsScope = if (chState.isLocalFolderChannel) chState.channelTitle else null,
            scopedShortsList = scopedShorts
        )
    }

    fun togglePlayerUpNextGridView() {
        val next = !_uiState.value.settings.isPlayerUpNextGridView
        settingsManager.updatePlayerUpNextGridView(next)
    }

    fun updateOpenPortraitVideosInShorts(enabled: Boolean) {
        settingsManager.updateOpenPortraitVideosInShorts(enabled)
    }

    fun updateOpenPortraitInShortsLocalFiles(enabled: Boolean) {
        settingsManager.updateOpenPortraitInShortsLocalFiles(enabled)
    }

    fun updateOpenPortraitInShortsHome(enabled: Boolean) {
        settingsManager.updateOpenPortraitInShortsHome(enabled)
    }

    fun updateFavoritesGridView(isGrid: Boolean) {
        settingsManager.updateFavoritesGridView(isGrid)
    }

    fun updateFavoritesSortNewestFirst(newestFirst: Boolean) {
        settingsManager.updateFavoritesSortNewestFirst(newestFirst)
    }

    fun updatePlaylistsLayoutMode(mode: ChannelVideoLayoutMode) {
        settingsManager.updatePlaylistsLayoutMode(mode)
    }

    fun updatePlaylistsSortMode(mode: ChannelVideoSortMode) {
        settingsManager.updatePlaylistsSortMode(mode)
    }

    fun updateLibraryMediaFilterName(filterName: String) {
        settingsManager.updateLibraryMediaFilterName(filterName)
    }

    fun updateLibrarySortNewestFirst(newestFirst: Boolean) {
        settingsManager.updateLibrarySortNewestFirst(newestFirst)
    }

    fun updateLibraryShowReels(showReels: Boolean) {
        settingsManager.updateLibraryShowReels(showReels)
    }

    private var captionLoadJob: Job? = null

    fun updatePlayerButtonLayout(layout: com.example.model.PlayerButtonLayoutConfig) {
        settingsManager.updatePlayerButtonLayout(layout)
    }

    fun updatePlayerCaptionsEnabled(enabled: Boolean) {
        settingsManager.updatePlayerCaptionsEnabled(enabled)
        if (enabled) {
            val state = _playerState.value
            if (state.selectedCaptionTrack == null && state.availableCaptionTracks.isNotEmpty()) {
                val savedLang = _uiState.value.settings.preferredCaptionLanguageCode.trim()
                val preferred = savedLang.takeIf { it.isNotBlank() }?.let { lang ->
                    state.availableCaptionTracks.firstOrNull { it.languageCode.equals(lang, ignoreCase = true) }
                } ?: YouTubeCaptionsRepository.pickPreferredDefaultTrack(state.availableCaptionTracks)
                if (preferred != null) {
                    selectCaptionTrack(preferred)
                }
            } else if (state.availableCaptionTracks.isEmpty()) {
                val ytId = state.currentSong?.let {
                    it.youtubeVideoId.ifBlank { MediaStreamResolver.extractYouTubeId(it.externalUrl.orEmpty()) }
                }.orEmpty()
                if (ytId.isNotBlank()) {
                    loadCaptionsForVideo(ytId)
                }
            }
        }
    }

    private fun loadCaptionsForVideo(videoId: String) {
        captionLoadJob?.cancel()
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) {
            _playerState.update {
                it.copy(
                    availableCaptionTracks = emptyList(),
                    selectedCaptionTrack = null,
                    subtitleCues = emptyList(),
                    isLoadingCaptions = false
                )
            }
            return
        }
        _playerState.update {
            it.copy(
                availableCaptionTracks = emptyList(),
                selectedCaptionTrack = null,
                subtitleCues = emptyList(),
                isLoadingCaptions = true
            )
        }
        captionLoadJob = viewModelScope.launch(Dispatchers.IO) {
            val tracks = YouTubeCaptionsRepository.fetchCaptionTracks(cleanId)
            val captionsEnabled = _uiState.value.settings.playerCaptionsEnabled
            val savedLang = _uiState.value.settings.preferredCaptionLanguageCode.trim()
            val preferredTrack = if (captionsEnabled) {
                savedLang.takeIf { it.isNotBlank() }?.let { lang ->
                    tracks.firstOrNull { it.languageCode.equals(lang, ignoreCase = true) }
                } ?: YouTubeCaptionsRepository.pickPreferredDefaultTrack(tracks)
            } else {
                null
            }
            val loadedCues = if (preferredTrack != null) {
                YouTubeCaptionsRepository.fetchAndParseCues(preferredTrack)
            } else {
                emptyList()
            }
            _playerState.update { st ->
                val currentYt = st.currentSong?.let {
                    it.youtubeVideoId.ifBlank { MediaStreamResolver.extractYouTubeId(it.externalUrl.orEmpty()) }
                }.orEmpty()
                if (currentYt.isNotBlank() && !currentYt.equals(cleanId, ignoreCase = true)) {
                    st
                } else {
                    st.copy(
                        availableCaptionTracks = tracks,
                        selectedCaptionTrack = if (loadedCues.isNotEmpty()) preferredTrack else null,
                        subtitleCues = loadedCues,
                        isLoadingCaptions = false
                    )
                }
            }
        }
    }

    fun selectCaptionTrack(track: CaptionTrackInfo?) {
        captionLoadJob?.cancel()
        settingsManager.updatePreferredCaptionLanguageCode(track?.languageCode.orEmpty())
        if (track == null) {
            _playerState.update {
                it.copy(
                    selectedCaptionTrack = null,
                    subtitleCues = emptyList(),
                    isLoadingCaptions = false
                )
            }
            return
        }
        _playerState.update {
            it.copy(
                selectedCaptionTrack = track,
                isLoadingCaptions = true
            )
        }
        captionLoadJob = viewModelScope.launch(Dispatchers.IO) {
            val cues = YouTubeCaptionsRepository.fetchAndParseCues(track)
            _playerState.update { st ->
                if (st.selectedCaptionTrack?.trackKey != track.trackKey) {
                    st
                } else {
                    st.copy(
                        subtitleCues = cues,
                        isLoadingCaptions = false
                    )
                }
            }
        }
    }

    fun updateVolumeBoostSettings(
        enabled: Boolean,
        boostPercent: Int,
        frequencyPercent: Int,
        scope: VolumeBoostScope
    ) {
        val cleanBoost = boostPercent.coerceIn(0, 100)
        val cleanFreq = frequencyPercent.coerceIn(-100, 100)
        settingsManager.updateVolumeBoostSettings(
            enabled = enabled,
            boostPercent = cleanBoost,
            frequencyPercent = cleanFreq,
            scope = scope
        )
        VolumeBoostManager.syncFromSettings(
            context = getApplication(),
            settings = settingsManager.settings.value
        )
    }

    fun resetVolumeBoostSettings() {
        val current = _uiState.value.settings
        updateVolumeBoostSettings(
            enabled = current.volumeBoostEnabled,
            boostPercent = 0,
            frequencyPercent = 0,
            scope = current.volumeBoostScope
        )
        showSnackbar("تمت إعادة ضبط رفع الصوت والتردد إلى الوضع الافتراضي ✓")
    }

    fun updateEqualizerSettings(
        enabled: Boolean,
        preset: EqualizerPreset,
        bandLevelsMb: List<Int>,
        bassBoostPercent: Int
    ) {
        settingsManager.updateEqualizerSettings(
            enabled = enabled,
            preset = preset,
            bandLevelsMb = bandLevelsMb,
            bassBoostPercent = bassBoostPercent
        )
        AudioEqualizerManager.syncFromSettings(settingsManager.settings.value)
    }

    fun onYouTubeSessionStatusChanged(connected: Boolean) {
        MediaStreamResolver.clearStreamCache()
        YouTubeCaptionsRepository.clearCache()
        showSnackbar(
            if (connected) {
                "تم تفعيل جلسة يوتيوب بنجاح — تم تحديث روابط التشغيل والتنزيل ✅"
            } else {
                "تم مسح جلسة يوتيوب بنجاح"
            }
        )
    }

    fun downloadPlaylistBatch(
        playlistTitle: String,
        songs: List<Song>,
        type: DownloadType,
        videoQuality: PreferredQuality,
        audioQuality: AudioDownloadQuality
    ) {
        val uniqueSongs = songs.distinctBy { it.youtubeVideoId.ifBlank { it.id } }
        if (uniqueSongs.isEmpty()) {
            showSnackbar("لا توجد مقاطع قابلة للتنزيل في هذه القائمة")
            return
        }
        val settings = _uiState.value.settings
        val queuedCount = DownloadEngineManager.enqueuePlaylistDownloads(
            context = getApplication(),
            songs = uniqueSongs,
            type = type,
            downloadQuality = videoQuality,
            storageLocation = settings.downloadStorageLocation,
            autoRetryEnabled = settings.autoRetryDownload,
            autoRetryMaxCount = settings.downloadAutoRetryCount,
            audioDownloadQuality = audioQuality
        )
        val label = if (type == DownloadType.AUDIO_ONLY) "صوت" else "فيديو"
        showSnackbar("تمت إضافة $queuedCount مقطع ($label) من '$playlistTitle' إلى طابور التنزيل ⬇️")
    }

    fun updateShortsAutoScrollEnabled(enabled: Boolean) {
        settingsManager.updateShortsAutoScrollEnabled(enabled)
    }

    fun updateShortsRepeatSameVideoEnabled(enabled: Boolean) {
        settingsManager.updateShortsRepeatSameVideoEnabled(enabled)
    }

    fun updateShortsMostReplayedEnabled(enabled: Boolean) {
        settingsManager.updateShortsMostReplayedEnabled(enabled)
    }

    fun promptDownloadReel(reel: RahmaReel) {
        promptDownload(YouTubeSocialAndAccountService.reelToSong(reel))
    }

    fun downloadReelWithQuality(
        reel: RahmaReel,
        videoQuality: PreferredQuality,
        targetHeightPx: Int? = null
    ) {
        val song = YouTubeSocialAndAccountService.reelToSong(reel)
        startDownload(
            song = song,
            type = DownloadType.FULL_VIDEO,
            videoQuality = videoQuality,
            audioQuality = _uiState.value.settings.audioDownloadQuality,
            targetHeightPx = targetHeightPx
        )
    }

    fun updateOpenPortraitInShortsLibrary(enabled: Boolean) {
        settingsManager.updateOpenPortraitInShortsLibrary(enabled)
    }

    // Playlists & Recent Actions
    fun createPlaylist(name: String, description: String = "") {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createPlaylist(name.trim(), description.trim())
            showSnackbar("تم إنشاء قائمة التشغيل: '$name' بنجاح 🎶")
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            showSnackbar("تم حذف قائمة التشغيل")
        }
    }

    fun addSongToPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, songId)
            val song = _uiState.value.allSongs.find { it.id == songId }
            showSnackbar("تمت إضافة '${song?.arabicTitle ?: "المقطع"}' إلى القائمة بنجاح ✅")
        }
    }

    fun removeSongFromPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
            showSnackbar("تمت إزالة المقطع من القائمة")
        }
    }

    fun playPlaylist(playlistId: String) {
        val songIds = _uiState.value.playlistItems
            .filter { it.playlistId == playlistId }
            .map { it.songId }
        val pool = _uiState.value.allSongs +
            _uiState.value.cachedChannelSongs +
            _uiState.value.favoriteSongs +
            _uiState.value.recentPlayed.map { it.song } +
            _uiState.value.channelState.videos +
            _uiState.value.channelState.playlistVideosCache.values.flatten()
        val playlistSongs = songIds.mapNotNull { id ->
            pool.find {
                it.id == id ||
                    (it.youtubeVideoId.isNotBlank() && (
                        "ch_${it.youtubeVideoId}" == id ||
                            "yt_${it.youtubeVideoId}" == id ||
                            it.youtubeVideoId == id
                    ))
            }
        }.distinctBy { it.id }
        if (playlistSongs.isNotEmpty()) {
            _playerState.update { it.copy(queueSongs = playlistSongs) }
            playSong(playlistSongs.first(), expandPlayer = true, explicitQueue = playlistSongs)
        } else {
            showSnackbar("قائمة التشغيل فارغة، أضف مقاطع إليها أولاً")
        }
    }

    fun playSongFromPlaylist(song: Song, playlistSongs: List<Song>) {
        val scopedQueue = playlistSongs
            .distinctBy { it.id }
            .let { list -> if (list.any { it.id == song.id }) list else listOf(song) + list }
        val scopedShorts = if (RahmaCatalog.isShortClipSong(song)) {
            scopedQueue.filter(RahmaCatalog::isShortClipSong).ifEmpty { listOf(song) }
        } else {
            null
        }
        playSongOrPortraitShorts(
            song = song,
            source = PortraitVideoSource.LIBRARY,
            expandPlayer = true,
            explicitQueue = scopedQueue,
            scopedShortsList = scopedShorts
        )
    }

    fun deleteRecentHistoryItem(songId: String) {
        val ytId = _uiState.value.recentPlayed.firstOrNull { it.song.id == songId }?.song?.youtubeVideoId.orEmpty()
        viewModelScope.launch {
            repository.deleteRecentHistoryItem(songId)
            val signedInUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
            if (!signedInUid.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    firebaseRepository.removeWatchHistoryItem(signedInUid, songId, ytId)
                }
            }
            showSnackbar("تم حذف العنصر من سجل المشاهدة")
        }
    }

    fun clearRecentHistory() {
        viewModelScope.launch {
            repository.clearRecentHistory()
            val signedInUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
            if (!signedInUid.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    firebaseRepository.clearAllWatchHistory(signedInUid)
                }
            }
            showSnackbar("تم مسح سجل المشاهدة")
        }
    }

    override fun onCleared() {
        runCatching { unregisterAddonIpcReceiver?.invoke() }
        unregisterAddonIpcReceiver = null
        runCatching { prayerCoordinator.release() }
        runCatching { persistPlaybackSessionOnAppBackground() }
        super.onCleared()
        authStateListener?.let { listener ->
            runCatching { Firebase.auth.removeAuthStateListener(listener) }
        }
        cloudFavoritesJob?.cancel()
        cloudSubscriptionsJob?.cancel()
        cloudDownloadsJob?.cancel()
        cloudWatchHistoryJob?.cancel()
        videoRecognitionJob?.cancel()
        youtubeAccountSyncJob?.cancel()
        qualitySwitchJob?.cancel()
        youtubeAccessToken = null
        downloadJob?.cancel()
        positionSyncJob?.cancel()
        streamResolutionJob?.cancel()
        bufferingWatchdogJob?.cancel()
        preExpiryRefreshJob?.cancel()
        adaptiveQualityMonitorJob?.cancel()
        silentRecoveryRetryJob?.cancel()
        qualityCatalogEnrichmentJob?.cancel()
        sleepTimerJob?.cancel()
        smartSearchJob?.cancel()
        groundedSearchJob?.cancel()
        localRefreshJob?.cancel()
        localScanJob?.cancel()
        localObserverJob?.cancel()
        localThumbPreloadJob?.cancel()
        feedSyncJob?.cancel()
        loadMoreChannelJob?.cancel()
        loadMoreShortsJob?.cancel()
        prefetchNextPageJob?.cancel()
        upNextPreloadJob?.cancel()
        playerSocialFetchJob?.cancel()
        shortsSocialFetchJob?.cancel()
        channelFetchJob?.cancel()
        channelPlaylistJob?.cancel()
        channelPlaylistsLoadMoreJob?.cancel()
        channelPlaylistLoadMoreJob?.cancel()
        channelSortJob?.cancel()
        AppCacheManager.cancelAllBackgroundPrefetches()
        SessionVideoCacheManager.clearAllSessionCache(getApplication())
        mediaContentObserver?.let { observer ->
            runCatching { getApplication<Application>().contentResolver.unregisterContentObserver(observer) }
        }
        audioDeviceCallback?.let { callback ->
            val audioManager = getApplication<Application>().getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            runCatching { audioManager?.unregisterAudioDeviceCallback(callback) }
        }
        bluetoothStateReceiver?.let { receiver ->
            runCatching { getApplication<Application>().unregisterReceiver(receiver) }
        }
        networkCallback?.let { cb ->
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            runCatching { cm?.unregisterNetworkCallback(cb) }
        }
        sessionPlayerListener?.let { listener ->
            _activePlayer.value?.removeListener(listener)
        }
        runCatching { fallbackExoPlayer?.release() }
        fallbackExoPlayer = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        _activePlayer.value = null
    }

    // ==================== MODULAR ADD-ONS, MEDIA TOOLS & PRIVATE VAULT ====================

    fun installAddon(id: com.example.addons.AppAddonId) {
        val canonical = id.canonicalAddon
        if (canonical.isComingSoon) {
            showSnackbar("ميزة «${canonical.shortTitleArabic}» قريباً وغير متاحة حالياً")
            return
        }
        if (_addonInstallProgress.value.containsKey(canonical)) return
        com.example.addons.AddonIsolationRuntime.scopeFor(canonical).launch {
            val installed = addonManager.installAddonAsync(canonical) { progress ->
                _addonInstallProgress.update { it + (canonical to progress) }
            }
            _addonInstallProgress.update { it - canonical }
            val sizeLabel = com.example.data.local.LocalMediaScanner.formatFileSize(installed.actualDiskBytes)
            showSnackbar("تم تثبيت «${canonical.shortTitleArabic}» ($sizeLabel) • SHA: ${installed.manifestSha256.take(6)}")
        }
    }

    fun refreshAddonStorageMetrics() {
        com.example.addons.AddonIsolationRuntime.scopeFor(com.example.addons.AppAddonId.SMART_STORAGE_CLEANER).launch {
            addonManager.refreshRealStorageMetricsAsync()
        }
    }

    fun setAddonEnabled(id: com.example.addons.AppAddonId, enabled: Boolean) {
        if (id.canonicalAddon.isComingSoon) {
            showSnackbar("ميزة «${id.canonicalAddon.shortTitleArabic}» قريباً وغير متاحة حالياً")
            return
        }
        addonManager.setAddonEnabled(id, enabled)
        if (id == com.example.addons.AppAddonId.AUDIO_EQUALIZER && !enabled && _uiState.value.settings.equalizerEnabled) {
            applyAllSettings(_uiState.value.settings.copy(equalizerEnabled = false))
        }
        showSnackbar(
            if (enabled) "تم تشغيل إضافة «${id.shortTitleArabic}»"
            else "تم إيقاف إضافة «${id.shortTitleArabic}»"
        )
    }

    fun uninstallAddon(id: com.example.addons.AppAddonId) {
        addonManager.uninstallAddon(id)
        if (id == com.example.addons.AppAddonId.AUDIO_EQUALIZER && _uiState.value.settings.equalizerEnabled) {
            applyAllSettings(_uiState.value.settings.copy(equalizerEnabled = false))
        }
        showSnackbar("تمت إزالة إضافة «${id.shortTitleArabic}» وتحرير بياناتها")
    }

    fun setVaultOpenMethod(method: com.example.addons.VaultOpenMethod) {
        addonManager.setVaultOpenMethod(method)
        showSnackbar("طريقة فتح الخزنة: ${method.titleArabic}")
    }

    fun setVaultBiometricEnabled(enabled: Boolean) {
        addonManager.setVaultBiometricEnabled(enabled)
        showSnackbar(if (enabled) "تم تفعيل فتح الخزنة بالبصمة" else "تم إيقاف البصمة للخزنة")
    }

    fun updatePipAutoEnterEnabled(enabled: Boolean) {
        settingsManager.updatePipAutoEnterEnabled(false)
        _uiState.update { it.copy(settings = settingsManager.settings.value) }
        showSnackbar("ميزة صورة داخل صورة تعمل يدوياً فقط من زر المشغّل")
    }

    fun updateAppLockEnabled(enabled: Boolean) {
        settingsManager.updateAppLockEnabled(enabled)
        _uiState.update {
            it.copy(
                settings = settingsManager.settings.value,
                hasAppLockPin = settingsManager.hasAppLockPin()
            )
        }
        showSnackbar(if (enabled) "تم تفعيل قفل التطبيق" else "تم إيقاف قفل التطبيق")
    }

    fun configureAppLockPinAndEnable(pin: String): Boolean {
        val ok = settingsManager.setAppLockPin(pin)
        if (ok) {
            settingsManager.updateAppLockEnabled(true)
            _uiState.update {
                it.copy(
                    settings = settingsManager.settings.value,
                    hasAppLockPin = true
                )
            }
            showSnackbar("تم حفظ الرمز وتفعيل قفل التطبيق بنجاح")
        }
        return ok
    }

    fun verifyAppLockPin(pin: String): Boolean = settingsManager.verifyAppLockPin(pin)

    fun updateAppLockBiometricEnabled(enabled: Boolean) {
        settingsManager.updateAppLockBiometricEnabled(enabled)
        _uiState.update { it.copy(settings = settingsManager.settings.value) }
        showSnackbar(if (enabled) "تم تفعيل البصمة لقفل التطبيق" else "تم إيقاف البصمة لقفل التطبيق")
    }

    fun toggleAbLoopPoint() {
        val state = _playerState.value
        val currentMs = runCatching {
            _activePlayer.value?.currentPosition?.coerceAtLeast(0L)
        }.getOrNull() ?: (state.currentPositionSeconds.coerceAtLeast(0) * 1000L)

        when {
            state.abLoopStartMs == null -> {
                _playerState.update { it.copy(abLoopStartMs = currentMs, abLoopEndMs = null) }
                showSnackbar("تم تحديد بداية التكرار A (${formatShortClockMs(currentMs)}) • اضغط مجدداً لتحديد النهاية B")
            }
            state.abLoopEndMs == null -> {
                val rawA = state.abLoopStartMs
                val (startMs, endMs) = when {
                    currentMs >= rawA + 1_000L -> rawA to currentMs
                    currentMs <= rawA - 1_000L -> currentMs to rawA
                    else -> rawA to (rawA + 3_000L)
                }
                _playerState.update { it.copy(abLoopStartMs = startMs, abLoopEndMs = endMs) }
                withActivePlayer { seekTo(startMs) }
                showSnackbar("تكرار المقطع A–B مفعّل (${formatShortClockMs(startMs)} ⇄ ${formatShortClockMs(endMs)})")
            }
            else -> {
                clearAbLoop(showFeedback = true)
            }
        }
    }

    fun clearAbLoop(showFeedback: Boolean = false) {
        _playerState.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
        if (showFeedback) {
            showSnackbar("تم إيقاف تكرار المقطع A–B")
        }
    }

    fun setCarMode(enabled: Boolean) {
        _playerState.update { it.copy(isCarMode = enabled) }
    }

    fun seekByDeltaSeconds(deltaSeconds: Int) {
        val state = _playerState.value
        val dur = state.durationSeconds.coerceAtLeast(0)
        val target = (state.currentPositionSeconds + deltaSeconds)
            .coerceIn(0, if (dur > 0) dur else Int.MAX_VALUE)
        seekTo(target)
    }

    fun captureCurrentVideoSnapshot() {
        val state = _playerState.value
        val song = state.currentSong ?: return
        val posMs = runCatching {
            _activePlayer.value?.currentPosition?.coerceAtLeast(0L)
        }.getOrNull() ?: (state.currentPositionSeconds.coerceAtLeast(0) * 1000L)

        showSnackbar("جارٍ التقاط الصورة وحفظها...")
        viewModelScope.launch(vmExceptionHandler) {
            val result = com.example.media.VideoFrameSnapshotHelper.captureAndSaveFrame(
                context = getApplication(),
                song = song,
                positionMs = posMs
            )
            if (result.success) {
                showSnackbar("تم حفظ اللقطة في المعرض (${result.savedDisplayPath})")
            } else {
                showSnackbar(result.errorMessage.ifBlank { "تعذر التقاط الصورة من هذا الفيديو" })
            }
        }
    }

    fun deleteCleanerCandidates(candidates: List<com.example.addons.CleanerMediaCandidate>) {
        if (candidates.isEmpty()) return
        val downloadsById = _uiState.value.downloads.associateBy { it.id }
        var deletedCount = 0
        candidates.forEach { candidate ->
            when (candidate.sourceOrigin) {
                com.example.addons.MediaSourceOrigin.DOWNLOADS -> {
                    downloadsById[candidate.id]?.let { dl ->
                        deleteDownload(dl)
                        deletedCount++
                    }
                }
                com.example.addons.MediaSourceOrigin.LOCAL_FILES -> {
                    deleteLocalFile(candidate.id)
                    deletedCount++
                }
            }
        }
        if (deletedCount > 0) {
            showSnackbar("تم حذف $deletedCount ملف وتوفير المساحة بنجاح")
        }
    }

    private fun formatShortClockMs(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
        val m = totalSec / 60
        val s = totalSec % 60
        return String.format("%02d:%02d", m, s)
    }

    fun shareMediaTarget(item: com.example.addons.MediaTargetItem) {
        val ok = com.example.addons.MediaProcessingEngine.shareMediaItems(getApplication(), listOf(item))
        if (!ok) {
            showSnackbar("تعذر مشاركة هذا الملف حالياً")
        }
    }

    fun shareMediaTargets(items: List<com.example.addons.MediaTargetItem>) {
        if (items.isEmpty()) return
        val ok = com.example.addons.MediaProcessingEngine.shareMediaItems(getApplication(), items)
        if (!ok) {
            showSnackbar("تعذر مشاركة الملفات المحددة")
        }
    }

    fun moveMediaTargetToFolder(item: com.example.addons.MediaTargetItem, targetFolderName: String) {
        viewModelScope.launch {
            val res = com.example.addons.MediaProcessingEngine.moveMediaToFolder(
                context = getApplication(),
                item = item,
                targetFolderName = targetFolderName
            )
            res.onSuccess { movedFile ->
                if (item.sourceOrigin == com.example.addons.MediaSourceOrigin.DOWNLOADS) {
                    repository.updateDownloadLocationAndFolder(
                        downloadId = item.id,
                        newLocalPath = movedFile.absolutePath,
                        newFolderName = targetFolderName
                    )
                } else {
                    scanDeviceMedia(force = true)
                }
                showSnackbar("تم نقل الملف إلى مجلد «$targetFolderName»")
            }.onFailure { err ->
                showSnackbar(err.localizedMessage ?: "تعذر نقل الملف")
            }
        }
    }

    fun renameLocalFile(file: LocalFileEntity, newTitle: String) {
        viewModelScope.launch {
            repository.renameLocalFileRecord(file, newTitle)
            showSnackbar("تمت إعادة التسمية بنجاح")
        }
    }

    fun onMediaProcessingOutputReady(
        source: com.example.addons.MediaTargetItem,
        result: com.example.addons.MediaProcessingResult
    ) {
        if (!result.success) {
            showSnackbar(result.errorMessage.ifBlank { "تعذر معالجة الملف" })
            return
        }
        viewModelScope.launch(vmExceptionHandler) {
            repository.registerProcessedMediaAsDownload(source, result)
            val updatedSize = repository.calculateDownloadsStorageFormatted()
            _uiState.update { it.copy(downloadsStorageSizeFormatted = updatedSize) }
            val label = if (result.outputMediaType.equals("AUDIO", ignoreCase = true)) {
                "تم حفظ الملف الصوتي في التنزيلات: ${result.outputTitle}"
            } else {
                "تم حفظ الفيديو بنجاح في التنزيلات: ${result.outputTitle}"
            }
            showSnackbar(label)
        }
    }

    fun hideMediaToVault(item: com.example.addons.MediaTargetItem) {
        viewModelScope.launch(vmExceptionHandler) {
            val res = addonManager.hideMediaIntoVault(item)
            res.onSuccess {
                if (item.sourceOrigin == com.example.addons.MediaSourceOrigin.DOWNLOADS) {
                    repository.deleteDownload(item.id, item.localFilePath)
                } else {
                    repository.deleteLocalFile(item.id)
                }
                showSnackbar("تم إخفاء «${item.cleanTitle}» في الخزنة المخفية")
            }.onFailure { err ->
                showSnackbar(err.localizedMessage ?: "تعذر إخفاء الملف في الخزنة")
            }
        }
    }

    fun hideMediaTargetsToVault(items: List<com.example.addons.MediaTargetItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch(vmExceptionHandler) {
            var hiddenCount = 0
            for (item in items) {
                val res = addonManager.hideMediaIntoVault(item)
                if (res.isSuccess) {
                    hiddenCount++
                    if (item.sourceOrigin == com.example.addons.MediaSourceOrigin.DOWNLOADS) {
                        repository.deleteDownload(item.id, item.localFilePath)
                    } else {
                        repository.deleteLocalFile(item.id)
                    }
                }
            }
            if (hiddenCount > 0) {
                showSnackbar("تم إخفاء $hiddenCount ملف في الخزنة المخفية")
            } else {
                showSnackbar("تعذر إخفاء الملفات المحددة")
            }
        }
    }

    fun verifyVaultPin(pin: String): Boolean = addonManager.verifyVaultPin(pin)

    fun createVaultPin(pin: String): Boolean = addonManager.setVaultPin(pin)

    fun restoreVaultItem(vaultItem: com.example.addons.VaultMediaItem) {
        viewModelScope.launch(vmExceptionHandler) {
            val res = addonManager.restoreFromVault(vaultItem)
            res.onSuccess { restoredFile ->
                repository.restoreVaultItemToDownloads(vaultItem, restoredFile)
                val updatedSize = repository.calculateDownloadsStorageFormatted()
                _uiState.update { it.copy(downloadsStorageSizeFormatted = updatedSize) }
                showSnackbar("تمت استعادة «${vaultItem.title}» إلى التنزيلات")
            }.onFailure { err ->
                showSnackbar(err.localizedMessage ?: "تعذر استعادة الملف")
            }
        }
    }

    fun deleteVaultItem(vaultItem: com.example.addons.VaultMediaItem) {
        viewModelScope.launch {
            addonManager.deleteFromVault(vaultItem)
            showSnackbar("تم حذف الملف نهائياً من الخزنة")
        }
    }

    fun playVaultItem(vaultItem: com.example.addons.VaultMediaItem) {
        val isAudio = vaultItem.mediaType.equals("AUDIO", ignoreCase = true)
        val playableUri = android.net.Uri.fromFile(File(vaultItem.vaultFilePath)).toString()
        val song = Song(
            id = vaultItem.id,
            title = vaultItem.title,
            arabicTitle = vaultItem.title,
            composer = vaultItem.channelName,
            category = SongCategory.ALL,
            durationFormatted = vaultItem.durationFormatted.ifBlank { "0:00" },
            durationSeconds = (vaultItem.durationMs / 1000L).toInt().coerceAtLeast(0),
            viewsCount = "الخزنة المخفية",
            sourcePlatform = vaultItem.channelName.ifBlank { "الخزنة المخفية" },
            youtubeVideoId = vaultItem.youtubeVideoId,
            thumbnailUrl = vaultItem.thumbnailPath.ifBlank { null },
            externalUrl = playableUri,
            localFilePath = vaultItem.vaultFilePath,
            resolvedStreamUrl = playableUri,
            mediaType = if (isAudio) "AUDIO" else "VIDEO",
            isVideoAvailable = !isAudio
        )
        playSong(song, expandPlayer = true)
    }

    // ─── Pro Montage & Design Studio State & Engine Wiring ───────────────────────────────────────────
    private val montageStore: com.example.montage.MontageProjectStore by lazy {
        com.example.montage.MontageProjectStore(getApplication())
    }

    val montageProjects: StateFlow<List<com.example.montage.MontageProject>>
        get() = montageStore.projects

    val montageExports: StateFlow<List<com.example.montage.MontageExportRecord>>
        get() = montageStore.exports

    val montageBookmarks: StateFlow<List<com.example.montage.MontageBookmarkItem>>
        get() = montageStore.bookmarks

    val montageStudioSettings: StateFlow<com.example.montage.MontageStudioSettings>
        get() = montageStore.studioSettings

    private val _openMontageStudioRequested = MutableStateFlow(false)
    val openMontageStudioRequested: StateFlow<Boolean> = _openMontageStudioRequested.asStateFlow()

    fun requestOpenMontageStudio() {
        _openMontageStudioRequested.value = true
    }

    fun consumeOpenMontageStudioRequest() {
        _openMontageStudioRequested.value = false
    }

    fun saveMontageProject(project: com.example.montage.MontageProject) {
        montageStore.saveProject(project)
    }

    fun deleteMontageProject(projectId: String) {
        montageStore.deleteProject(projectId)
        showSnackbar("تم حذف المسودة من الاستوديو")
    }

    fun toggleMontageBookmark(item: com.example.montage.MontageBookmarkItem) {
        val added = montageStore.toggleBookmark(item)
        showSnackbar(
            if (added) "تم الحفظ في محفوظات المونتاج للاختيار السريع"
            else "تمت الإزالة من محفوظات المونتاج"
        )
    }

    fun updateMontageStudioSettings(transform: (com.example.montage.MontageStudioSettings) -> com.example.montage.MontageStudioSettings) {
        montageStore.updateStudioSettings(transform)
    }

    fun deleteMontageExportRecord(recordId: String) {
        montageStore.deleteExportRecord(recordId)
    }

    fun showMontageToastMessage(message: String) {
        if (message.isNotBlank()) showSnackbar(message)
    }

    suspend fun searchMontageRemoteVideos(query: String): List<Song> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext emptyList()
        runCatching {
            repository.fetchEndlessCategoryOrSearchPage(
                query = q,
                category = SongCategory.ALL,
                pageIndex = 0,
                settings = _uiState.value.settings
            )
        }.getOrDefault(emptyList())
    }

    /**
     * Downloads a remote video/music item ONLY after the user taps "اختيار" inside the Montage Picker.
     * Local and already-downloaded items are returned immediately with zero network download.
     */
    suspend fun prepareMontageCandidateForEditor(
        candidate: com.example.ui.montage.MontagePickableCandidate,
        purpose: com.example.montage.MontagePickerPurpose,
        onStatus: (String) -> Unit
    ): com.example.addons.MediaTargetItem? = withContext(Dispatchers.IO) {
        val existingLocal = candidate.localFilePath.trim()
        val hasLocalFile = existingLocal.isNotBlank() && (
            com.example.data.DownloadFolderManager.isContentUri(existingLocal) ||
                File(existingLocal.removePrefix("file://")).exists()
            )
        if (!candidate.isRemote || hasLocalFile) {
            val resolvedUri = if (existingLocal.isNotBlank()) {
                com.example.data.DownloadFolderManager.toPlayableUriString(existingLocal)
            } else {
                candidate.uriString
            }
            return@withContext com.example.addons.MediaTargetItem(
                id = candidate.id,
                title = candidate.title,
                uriString = resolvedUri,
                localFilePath = existingLocal,
                mediaType = "VIDEO",
                durationMs = candidate.durationMs.coerceAtLeast(10_000L),
                durationFormatted = candidate.durationFormatted.ifBlank { "0:15" },
                fileSizeBytes = 0L,
                fileSizeFormatted = "",
                channelName = candidate.channelName,
                folderName = "Montage",
                thumbnailPath = candidate.thumbnailLocalPath,
                thumbnailUrl = candidate.thumbnailUrl,
                youtubeVideoId = candidate.youtubeVideoId,
                sourceOrigin = com.example.addons.MediaSourceOrigin.LOCAL_FILES,
                dateModifiedMs = System.currentTimeMillis()
            )
        }

        // Remote item selected -> resolve & download ONLY NOW!
        onStatus(
            if (purpose == com.example.montage.MontagePickerPurpose.PICK_MUSIC) {
                "جاري تجهيز الصوت من الفيديو المختار…"
            } else {
                "جاري تنزيل الفيديو المختار للمونتاج…"
            }
        )
        val appContext = getApplication<android.app.Application>()
        val sourceUrl = candidate.uriString.ifBlank {
            if (candidate.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${candidate.youtubeVideoId}" else ""
        }
        if (sourceUrl.isBlank()) return@withContext null

        val resolved = runCatching {
            com.example.data.remote.MediaStreamResolver.resolvePlayableStream(
                sourceUrl = sourceUrl,
                preferredQuality = PreferredQuality.MEDIUM,
                videoIdHint = candidate.youtubeVideoId
            )
        }.getOrNull() ?: return@withContext null

        val targetUrl = if (purpose == com.example.montage.MontagePickerPurpose.PICK_MUSIC) {
            resolved.downloadAudioUrl?.takeIf { it.isNotBlank() } ?: resolved.streamUrl.orEmpty()
        } else {
            resolved.downloadVideoUrl?.takeIf { it.isNotBlank() } ?: resolved.streamUrl.orEmpty()
        }
        if (targetUrl.isBlank()) return@withContext null

        val importDir = File(appContext.filesDir, "MontageImports").apply { if (!exists()) mkdirs() }
        val ext = if (purpose == com.example.montage.MontagePickerPurpose.PICK_MUSIC) "m4a" else "mp4"
        val outFile = File(importDir, "import_${System.currentTimeMillis()}.$ext")
        val downloadedOk = runCatching {
            val conn = (java.net.URL(targetUrl).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 25_000
                instanceFollowRedirects = true
                resolved.requestHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            conn.inputStream.use { input ->
                outFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                    }
                }
            }
            conn.disconnect()
            outFile.exists() && outFile.length() > 1_024L
        }.getOrDefault(false)

        if (!downloadedOk) {
            runCatching { outFile.delete() }
            return@withContext null
        }

        val probedDurationMs = runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(outFile.absolutePath)
                retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrDefault(0L)
        val durationMs = if (probedDurationMs > 0L) probedDurationMs else candidate.durationMs.coerceAtLeast(15_000L)

        com.example.addons.MediaTargetItem(
            id = candidate.id,
            title = candidate.title,
            uriString = android.net.Uri.fromFile(outFile).toString(),
            localFilePath = outFile.absolutePath,
            mediaType = if (purpose == com.example.montage.MontagePickerPurpose.PICK_MUSIC) "AUDIO" else "VIDEO",
            durationMs = durationMs,
            durationFormatted = com.example.addons.MediaProcessingEngine.formatDurationMs(durationMs),
            fileSizeBytes = outFile.length(),
            fileSizeFormatted = com.example.data.local.LocalMediaScanner.formatFileSize(outFile.length()),
            channelName = candidate.channelName,
            folderName = "MontageImports",
            thumbnailPath = candidate.thumbnailLocalPath,
            thumbnailUrl = candidate.thumbnailUrl,
            youtubeVideoId = candidate.youtubeVideoId,
            sourceOrigin = com.example.addons.MediaSourceOrigin.DOWNLOADS,
            dateModifiedMs = System.currentTimeMillis()
        )
    }

    fun onMontageProjectExported(
        project: com.example.montage.MontageProject,
        result: com.example.addons.MediaProcessingResult,
        isAudioOnly: Boolean
    ) {
        if (!result.success) {
            showSnackbar(result.errorMessage.ifBlank { "تعذر تصدير المشروع" })
            return
        }
        val record = com.example.montage.MontageExportRecord(
            projectId = project.id,
            title = result.outputTitle.ifBlank { project.title },
            outputPath = result.outputFilePath,
            coverPath = result.thumbnailPath.ifBlank { project.primaryThumbnailPath },
            durationFormatted = result.durationFormatted,
            fileSizeFormatted = result.fileSizeFormatted,
            qualityLabel = if (isAudioOnly) "MP3/M4A" else "${project.exportQuality.key.uppercase()} • ${project.exportFps}fps",
            aspectLabel = project.transform.aspectRatio.labelArabic,
            isAudioOnly = isAudioOnly
        )
        montageStore.recordExport(record)

        val clip = project.clips.firstOrNull()
        val sourceTarget = com.example.addons.MediaTargetItem(
            id = clip?.id ?: project.id,
            title = project.title,
            uriString = clip?.uriString.orEmpty(),
            localFilePath = clip?.localFilePath.orEmpty(),
            mediaType = if (isAudioOnly) "AUDIO" else "VIDEO",
            durationMs = project.totalDurationMs,
            durationFormatted = result.durationFormatted,
            fileSizeBytes = result.fileSizeBytes,
            fileSizeFormatted = result.fileSizeFormatted,
            channelName = "استوديو المونتاج",
            folderName = "Montage",
            thumbnailPath = record.coverPath,
            thumbnailUrl = "",
            youtubeVideoId = clip?.youtubeVideoId.orEmpty(),
            sourceOrigin = com.example.addons.MediaSourceOrigin.LOCAL_FILES,
            dateModifiedMs = System.currentTimeMillis()
        )
        onMediaProcessingOutputReady(sourceTarget, result)
    }

    fun playMontageExportedFile(filePath: String, title: String, isAudio: Boolean) {
        val playableUri = android.net.Uri.fromFile(File(filePath.removePrefix("file://"))).toString()
        val song = Song(
            id = "montage_export_${filePath.hashCode()}",
            title = title,
            arabicTitle = title,
            composer = "استوديو المونتاج",
            category = SongCategory.ALL,
            durationFormatted = "0:00",
            durationSeconds = 0,
            viewsCount = "استوديو المونتاج",
            sourcePlatform = "استوديو المونتاج",
            youtubeVideoId = "",
            thumbnailUrl = null,
            externalUrl = playableUri,
            localFilePath = filePath,
            resolvedStreamUrl = playableUri,
            mediaType = if (isAudio) "AUDIO" else "VIDEO",
            isVideoAvailable = !isAudio
        )
        playSong(song, expandPlayer = true)
    }

    companion object {
        fun preferredQualityForHeight(heightPx: Int?): PreferredQuality {
            return when {
                heightPx == null || heightPx <= 0 -> PreferredQuality.AUTO
                heightPx >= 4000 -> PreferredQuality.ULTRA_8K
                heightPx >= 2000 -> PreferredQuality.ULTRA_4K
                heightPx >= 1350 -> PreferredQuality.QHD_1440
                heightPx >= 1000 -> PreferredQuality.HIGH
                heightPx >= 680 -> PreferredQuality.MEDIUM
                heightPx >= 450 -> PreferredQuality.STANDARD_480
                heightPx >= 330 -> PreferredQuality.LOW_360
                heightPx >= 215 -> PreferredQuality.LOW_240
                else -> PreferredQuality.LOW_144
            }
        }

        @OptIn(UnstableApi::class)
        fun extractExoPlayerVideoTrackInfo(tracks: Tracks): Pair<List<Int>, Int?> {
            val supportedHeights = mutableListOf<Int>()
            val allHeights = mutableListOf<Int>()
            var selectedHeight: Int? = null
            for (group in tracks.groups) {
                if (group.type != C.TRACK_TYPE_VIDEO) continue
                val mediaGroup = group.mediaTrackGroup
                for (i in 0 until mediaGroup.length) {
                    val fmt = mediaGroup.getFormat(i)
                    val normalized = MediaStreamResolver.normalizeResolutionHeight(
                        widthPx = fmt.width,
                        heightPx = fmt.height
                    )
                    if (normalized >= 144) {
                        allHeights.add(normalized)
                        if (group.isTrackSupported(i) || group.isTrackSelected(i)) {
                            supportedHeights.add(normalized)
                        }
                        if (group.isTrackSelected(i)) {
                            selectedHeight = normalized
                        }
                    }
                }
            }
            val playableHeights = supportedHeights.ifEmpty { allHeights }
            return playableHeights.distinct().sortedDescending() to selectedHeight
        }

        const val MAX_SEAMLESS_RECOVERY_ATTEMPTS = 5

        data class PlaybackRecoveryPlan(
            val nextAttempt: Int,
            val targetQuality: PreferredQuality,
            val targetHeightPx: Int?,
            val preferProgressiveSafe: Boolean,
            val clearVideoCooldownsFirst: Boolean = false
        )

        fun computeNextRecoveryPlan(
            currentAttempt: Int,
            currentQuality: PreferredQuality,
            currentHeightPx: Int?,
            availableQualityHeights: List<Int>
        ): PlaybackRecoveryPlan? {
            if (currentAttempt >= MAX_SEAMLESS_RECOVERY_ATTEMPTS) return null
            val step = PlaybackBandwidthMonitor.computeNextSilentRecoveryStep(
                currentAttempt = currentAttempt,
                currentQuality = currentQuality,
                currentHeightPx = currentHeightPx,
                availableQualityHeights = availableQualityHeights
            )
            return PlaybackRecoveryPlan(
                nextAttempt = step.nextAttempt,
                targetQuality = step.targetQuality,
                targetHeightPx = step.targetHeightPx,
                preferProgressiveSafe = step.preferProgressiveSafe,
                clearVideoCooldownsFirst = step.clearVideoCooldownsFirst
            )
        }

        fun nextLowerQuality(current: PreferredQuality): PreferredQuality {
            return when (current) {
                PreferredQuality.ULTRA_8K -> PreferredQuality.ULTRA_4K
                PreferredQuality.ULTRA_4K -> PreferredQuality.QHD_1440
                PreferredQuality.QHD_1440 -> PreferredQuality.HIGH
                PreferredQuality.AUTO -> PreferredQuality.MEDIUM
                PreferredQuality.HIGH -> PreferredQuality.MEDIUM
                PreferredQuality.MEDIUM -> PreferredQuality.STANDARD_480
                PreferredQuality.STANDARD_480 -> PreferredQuality.LOW_360
                PreferredQuality.LOW_360 -> PreferredQuality.DATA_SAVER
                PreferredQuality.LOW_240 -> PreferredQuality.LOW_144
                PreferredQuality.LOW_144 -> PreferredQuality.LOW_144
                PreferredQuality.DATA_SAVER -> PreferredQuality.DATA_SAVER
            }
        }

        fun mapPlaybackErrorToArabic(error: PlaybackException): String {
            return when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                    "تعذر الاتصال بالإنترنت حالياً، تأكد من الشبكة وأعد المحاولة"
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                    "تعذر تشغيل الفيديو من المصدر حالياً، اضغط إعادة المحاولة"
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                    "تعذر قراءة هذا الفيديو، جرب خفض الجودة أو إعادة المحاولة"
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FAILED ->
                    "تعذر عرض الفيديو بهذه الجودة، جرب جودة أقل"
                else ->
                    "تعذر تشغيل الفيديو حالياً، اضغط إعادة المحاولة"
            }
        }
    }
}
