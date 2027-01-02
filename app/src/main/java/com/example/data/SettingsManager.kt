package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AppAccentColor
import com.example.model.AppSettings
import com.example.model.AppThemeMode
import com.example.model.AudioDownloadQuality
import com.example.model.AudioVoiceEffect
import com.example.model.ChannelVideoLayoutMode
import com.example.model.ChannelVideoSortMode
import com.example.model.DefaultHomeContent
import com.example.model.DownloadStorageLocation
import com.example.model.EqualizerPreset
import com.example.model.LinkSourceConfig
import com.example.model.LinkSourceType
import com.example.model.LocalMediaDisplayMode
import com.example.model.LocalMediaType
import com.example.model.PreferredQuality
import com.example.model.RahmaReel
import com.example.model.ReelFilter
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.SongSortOption
import com.example.model.VideoAspectMode
import com.example.model.VolumeBoostScope
import com.example.model.defaultLinkSourceConfigs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class LastPlayedSessionSnapshot(
    val song: Song,
    val positionSeconds: Int = 0,
    val wasRunningBeforeExit: Boolean = false,
    val savedAtMs: Long = System.currentTimeMillis()
)

class SettingsManager(context: Context) {

    private val appContext: Context = context.applicationContext ?: context

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _searchHistory = MutableStateFlow(loadSearchHistory())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _dislikedIds = MutableStateFlow(loadStringSet(KEY_DISLIKED_IDS))
    val dislikedIds: StateFlow<Set<String>> = _dislikedIds.asStateFlow()

    private val _dislikedKeywords = MutableStateFlow(loadStringList(KEY_DISLIKED_KEYWORDS))
    val dislikedKeywords: StateFlow<List<String>> = _dislikedKeywords.asStateFlow()

    private val _dislikedSnapshots = MutableStateFlow(loadDislikedSnapshots())
    val dislikedSnapshots: StateFlow<List<Song>> = _dislikedSnapshots.asStateFlow()

    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_ACCENT_COLOR = "accent_color"
        private const val KEY_SHOW_LOCAL = "show_local_files"
        private const val KEY_OFFICIAL_ONLY = "official_channel_only"
        private const val KEY_AUTO_PLAY = "auto_play_next"
        private const val KEY_AUTO_REPEAT = "auto_repeat"
        private const val KEY_AUTO_SHUFFLE = "auto_shuffle"
        private const val KEY_REMEMBER_POS = "remember_position"
        private const val KEY_LAST_PLAYED_SESSION = "last_played_session_snapshot_v1"
        private const val KEY_LYRICS_SYNC = "lyrics_sync_enabled"
        private const val KEY_QUALITY = "preferred_quality"
        private const val KEY_QUALITY_HEIGHT_PX = "preferred_quality_height_px"
        private const val KEY_DL_TYPE = "default_download_type"
        private const val KEY_DL_QUALITY = "download_quality"
        private const val KEY_SHORTS_DL_QUALITY = "shorts_download_quality"
        private const val KEY_SHORTS_DL_QUALITY_HEIGHT_PX = "shorts_download_quality_height_px"
        private const val KEY_SHORTS_DL_QUALITY_REMEMBERED = "shorts_download_quality_remembered"
        private const val KEY_AUDIO_DL_QUALITY = "audio_download_quality"
        private const val KEY_DL_STORAGE = "download_storage_location"
        private const val KEY_CUSTOM_DL_TREE_URI = "custom_download_tree_uri"
        private const val KEY_CUSTOM_DL_FOLDER_NAME = "custom_download_folder_name"
        private const val KEY_DL_WIFI_ONLY = "download_wifi_only"
        private const val KEY_DL_AUTO_RETRY = "download_auto_retry"
        private const val KEY_DL_AUTO_RETRY_COUNT = "download_auto_retry_count"
        private const val KEY_MAX_CONCURRENT_DOWNLOADS = "max_concurrent_downloads"
        private const val KEY_DEFAULT_VIDEO_MODE = "default_video_mode"
        private const val KEY_DEFAULT_SPEED = "default_playback_speed"
        private const val KEY_VIDEO_ASPECT = "video_aspect_mode"
        private const val KEY_SILENT_WEB_FALLBACK = "silent_web_fallback"
        private const val KEY_NOTIFICATIONS = "push_notifications"
        private const val KEY_VIBRATE_NOTIFICATION = "vibrate_notification"
        private const val KEY_AUTO_SYNC = "auto_sync_releases"
        private const val KEY_SLEEP_TIMER = "sleep_timer_minutes"
        private const val KEY_IS_GRID_VIEW = "is_grid_view"
        private const val KEY_IS_DOWNLOADS_GRID_VIEW = "is_downloads_grid_view"
        private const val KEY_IS_HISTORY_GRID_VIEW = "is_history_grid_view"
        private const val KEY_HIDE_CATEGORIES_BAR = "hide_categories_bar"
        private const val KEY_HIDDEN_CATEGORIES = "hidden_categories"
        private const val KEY_CUSTOM_LINK_DOMAINS = "custom_link_domains"
        private const val KEY_GRANTED_LOCAL_FOLDERS = "granted_local_folders"
        private const val KEY_SHOW_LOCAL_IN_HOME = "show_local_media_in_home"
        private const val KEY_SHOW_LOCAL_IN_SEARCH = "show_local_media_in_search"
        private const val KEY_LOCAL_MEDIA_DISPLAY_MODE = "local_media_display_mode"
        private const val KEY_LOCAL_MEDIA_LAYOUT_MODE = "local_media_layout_mode"
        private const val KEY_LOCAL_MEDIA_SORT_OPTION = "local_media_sort_option"
        private const val KEY_LOCAL_MEDIA_SORT_ASC = "local_media_sort_asc"
        private const val KEY_HIDE_LOCAL_UNDER_ONE_MIN = "hide_local_videos_under_one_minute"
        private const val KEY_SHOW_REELS_IN_HOME = "show_reels_in_home"
        private const val KEY_SHOW_REELS_COUNT = "show_reels_count"
        private const val KEY_AI_SEARCH_ENABLED = "ai_search_enabled"
        private const val KEY_GLOBAL_OPEN_SEARCH = "global_open_search_enabled"
        private const val KEY_RAHMA_RIAD_MODE = "rahma_riad_mode_enabled"
        private const val KEY_BASIM_KARBALAI_MODE = "basim_karbalai_mode_enabled"
        private const val KEY_VOICE_EFFECT = "default_voice_effect"
        private const val KEY_VOICE_TONE_SLIDER = "voice_tone_slider"
        private const val KEY_ECHO_STRENGTH_PERCENT = "echo_strength_percent"
        private const val KEY_ECHO_SPACE_PERCENT = "echo_space_percent"
        private const val KEY_DISLIKED_IDS = "disliked_item_ids"
        private const val KEY_DISLIKED_KEYWORDS = "disliked_keywords"
        private const val KEY_DISLIKED_SNAPSHOTS = "disliked_item_snapshots"
        private const val KEY_HIDE_SHORTS_CATEGORIES_BAR = "hide_shorts_categories_bar"
        private const val KEY_HIDDEN_SHORTS_CATEGORIES = "hidden_shorts_categories"
        private const val KEY_SHOW_SHORTS_SOURCE_FILTER = "show_shorts_source_filter_button"
        private const val KEY_SHOW_SHORTS_SEARCH = "show_shorts_search_button"
        private const val KEY_SHOW_SHORTS_AUTO_SCROLL = "show_shorts_auto_scroll_button"
        private const val KEY_SHOW_SHORTS_HIDE_CONTROLS = "show_shorts_hide_controls_button"
        private const val KEY_SHOW_SHORTS_LIKE = "show_shorts_like_button"
        private const val KEY_SHOW_SHORTS_COMMENT = "show_shorts_comment_button"
        private const val KEY_SHOW_SHORTS_SHARE = "show_shorts_share_button"
        private const val KEY_SHOW_SHORTS_SAVE = "show_shorts_save_button"
        private const val KEY_SHOW_SHORTS_EXTERNAL_LINK = "show_shorts_external_link_button"
        private const val KEY_CHANNEL_ID = "official_channel_id"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_LOGGED_IN = "user_logged_in"
        private const val KEY_WELCOME_SEEN = "welcome_seen"
        private const val KEY_LOCAL_ACCESS_PROMPT_SEEN = "local_access_prompt_seen"
        private const val KEY_LAST_SYNC_TIME = "last_sync_time"
        private const val KEY_SEARCH_HISTORY = "search_history_list"
        private const val KEY_SEEN_USAGE_HINTS = "seen_usage_hints"
        private const val KEY_PLAYER_GESTURE_CONTROLS = "player_gesture_controls_enabled"
        private const val KEY_KEEP_BOTTOM_BAR_VISIBLE = "keep_bottom_bar_visible"
        private const val KEY_BOTTOM_BAR_AUTO_RESTORE_SECONDS = "bottom_bar_auto_restore_seconds"
        private const val KEY_IS_PLAYER_UPNEXT_GRID_VIEW = "is_player_upnext_grid_view"
        private const val KEY_OPEN_PORTRAIT_IN_SHORTS = "open_portrait_videos_in_shorts"
        private const val KEY_OPEN_PORTRAIT_SHORTS_LOCAL = "open_portrait_shorts_local_files"
        private const val KEY_OPEN_PORTRAIT_SHORTS_HOME = "open_portrait_shorts_home"
        private const val PREFS_NAME = "rahma_settings_prefs"
        private const val KEY_OPEN_PORTRAIT_SHORTS_LIBRARY = "open_portrait_shorts_library"
        private const val KEY_SUBSCRIBED_LOCAL_FOLDERS = "subscribed_local_folders_json"
        private const val KEY_CHANNEL_VIDEO_LAYOUT_MODE = "channel_video_layout_mode"
        private const val KEY_CHANNEL_VIDEO_SORT_MODE = "channel_video_sort_mode"
        private const val KEY_CHANNEL_PLAYLIST_LAYOUT_MODE = "channel_playlist_layout_mode"
        private const val KEY_CHANNEL_PLAYLIST_SORT_MODE = "channel_playlist_sort_mode"
        private const val KEY_PLAYLISTS_LAYOUT_MODE = "playlists_layout_mode"
        private const val KEY_PLAYLISTS_SORT_MODE = "playlists_sort_mode"
        private const val KEY_IS_FAVORITES_GRID_VIEW = "is_favorites_grid_view"
        private const val KEY_FAVORITES_SORT_NEWEST_FIRST = "favorites_sort_newest_first"
        private const val KEY_LIBRARY_MEDIA_FILTER_NAME = "library_media_filter_name"
        private const val KEY_LIBRARY_SORT_NEWEST_FIRST = "library_sort_newest_first"
        private const val KEY_LIBRARY_SHOW_REELS = "library_show_reels"
        private const val KEY_HOME_SORT_OPTION = "home_sort_option"
        private const val KEY_HOME_SHOW_SHORT_CLIPS = "home_show_short_clips"
        private const val KEY_SEARCH_IS_GRID_VIEW = "search_is_grid_view"
        private const val KEY_PLAYER_CAPTIONS_ENABLED = "player_captions_enabled"
        private const val KEY_PREFERRED_CAPTION_LANG = "preferred_caption_language_code"
        private const val KEY_PLAYER_LYRICS_EXPANDED = "player_lyrics_expanded"
        private const val KEY_PLAYER_BUTTON_LAYOUT = "player_button_layout_v1"
        private const val KEY_SELECTED_HOME_CATEGORY = "selected_home_category"
        private const val KEY_DEFAULT_HOME_CONTENT = "default_home_content"
        private const val KEY_CUSTOM_HOME_CONTENT_QUERY = "custom_home_content_query"
        private const val KEY_SELECTED_LIBRARY_TAB = "selected_library_tab"
        private const val KEY_LAST_SELECTED_TAB = "last_selected_tab_name"
        private const val KEY_SHORTS_AUTO_SCROLL_ENABLED = "shorts_auto_scroll_enabled"
        private const val KEY_SHORTS_REPEAT_SAME_VIDEO_ENABLED = "shorts_repeat_same_video_enabled"
        private const val KEY_SHORTS_MOST_REPLAYED_ENABLED = "shorts_most_replayed_enabled"
        private const val KEY_EQUALIZER_ENABLED = "equalizer_enabled"
        private const val KEY_EQUALIZER_PRESET = "equalizer_preset"
        private const val KEY_EQUALIZER_BANDS_MB = "equalizer_bands_mb"
        private const val KEY_BASS_BOOST_PERCENT = "bass_boost_percent"
        private const val KEY_VOLUME_BOOST_ENABLED = "volume_boost_enabled"
        private const val KEY_VOLUME_BOOST_PERCENT = "volume_boost_percent"
        private const val KEY_AUDIO_FREQUENCY_PERCENT = "audio_frequency_percent"
        private const val KEY_VOLUME_BOOST_SCOPE = "volume_boost_scope"
        private const val KEY_READ_NOTIFICATION_IDS = "read_notification_ids"
        private const val KEY_PIP_AUTO_ENTER_ENABLED = "pip_auto_enter_enabled"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_APP_LOCK_BIOMETRIC_ENABLED = "app_lock_biometric_enabled"
        private const val KEY_APP_LOCK_PIN_SALT = "app_lock_pin_salt"
        private const val KEY_APP_LOCK_PIN_HASH = "app_lock_pin_hash"
        private const val KEY_LITE_PERFORMANCE_MODE = "lite_performance_mode"
        private const val KEY_VIDEO_FRAME_RATE_PREFERENCE = "video_frame_rate_preference"
        private const val KEY_HIGH_REFRESH_RATE_UI_ENABLED = "high_refresh_rate_ui_enabled"
        private const val KEY_PLAYER_SUGGESTION_FILTER_KEY = "player_suggestion_filter_key"

        fun isNotificationIdRead(context: Context, id: String): Boolean {
            val clean = id.trim()
            if (clean.isEmpty()) return false
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_READ_NOTIFICATION_IDS, "").orEmpty()
            if (raw.isBlank()) return false
            return raw.split("|").any { it.trim() == clean }
        }

        fun markNotificationIdRead(context: Context, id: String) {
            markNotificationIdsRead(context, listOf(id))
        }

        fun markNotificationIdsRead(context: Context, ids: Collection<String>) {
            val cleanIds = ids.map { it.trim() }.filter { it.isNotBlank() }
            if (cleanIds.isEmpty()) return
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_READ_NOTIFICATION_IDS, "").orEmpty()
                .split("|").map { it.trim() }.filter { it.isNotBlank() }
            val merged = (existing + cleanIds).distinct().takeLast(500)
            prefs.edit().putString(KEY_READ_NOTIFICATION_IDS, merged.joinToString("|")).commit()
        }
    }

    private fun loadSettings(): AppSettings {
        val themeStr = prefs.getString(KEY_THEME_MODE, AppThemeMode.LIGHT.name)
        val themeMode = runCatching { AppThemeMode.valueOf(themeStr ?: "") }.getOrDefault(AppThemeMode.LIGHT)

        val accentStr = prefs.getString(KEY_ACCENT_COLOR, AppAccentColor.BLUE.name)
        val accentColor = runCatching { AppAccentColor.valueOf(accentStr ?: "") }.getOrDefault(AppAccentColor.BLUE)

        val qualityStr = prefs.getString(KEY_QUALITY, PreferredQuality.HIGH.name)
        val quality = runCatching { PreferredQuality.valueOf(qualityStr ?: "") }.getOrDefault(PreferredQuality.HIGH)

        val dlQualityStr = prefs.getString(KEY_DL_QUALITY, PreferredQuality.HIGH.name)
        val dlQuality = runCatching { PreferredQuality.valueOf(dlQualityStr ?: "") }.getOrDefault(PreferredQuality.HIGH)

        val shortsDlQualityStr = prefs.getString(KEY_SHORTS_DL_QUALITY, PreferredQuality.HIGH.name)
        val shortsDlQuality = runCatching { PreferredQuality.valueOf(shortsDlQualityStr ?: "") }.getOrDefault(PreferredQuality.HIGH)
        val shortsDlHeightPx = prefs.getInt(KEY_SHORTS_DL_QUALITY_HEIGHT_PX, 0).coerceAtLeast(0)
        val shortsDlRemembered = prefs.getBoolean(KEY_SHORTS_DL_QUALITY_REMEMBERED, false)

        val audioDlQualityStr = prefs.getString(KEY_AUDIO_DL_QUALITY, AudioDownloadQuality.HIGH.name)
        val audioDlQuality = runCatching { AudioDownloadQuality.valueOf(audioDlQualityStr ?: "") }.getOrDefault(AudioDownloadQuality.HIGH)

        val dlStorageStr = prefs.getString(KEY_DL_STORAGE, DownloadStorageLocation.APP_ONLY.name)
        val dlStorage = runCatching { DownloadStorageLocation.valueOf(dlStorageStr ?: "") }.getOrDefault(DownloadStorageLocation.APP_ONLY)

        val aspectStr = prefs.getString(KEY_VIDEO_ASPECT, VideoAspectMode.FIT.name)
        val videoAspect = runCatching { VideoAspectMode.valueOf(aspectStr ?: "") }.getOrDefault(VideoAspectMode.FIT)

        val voiceEffectStr = prefs.getString(KEY_VOICE_EFFECT, AudioVoiceEffect.NORMAL.name)
        val voiceEffect = runCatching { AudioVoiceEffect.valueOf(voiceEffectStr ?: "") }.getOrDefault(AudioVoiceEffect.NORMAL)

        val hiddenCatsRaw = prefs.getString(KEY_HIDDEN_CATEGORIES, "") ?: ""
        val hiddenCategories = hiddenCatsRaw.split("|")
            .mapNotNull { token ->
                val clean = token.trim()
                if (clean.isEmpty()) null else runCatching { SongCategory.valueOf(clean) }.getOrNull()
            }
            .filter { it != SongCategory.ALL }
            .toSet()

        val displayModeStr = prefs.getString(KEY_LOCAL_MEDIA_DISPLAY_MODE, LocalMediaDisplayMode.FILES.name)
        val displayMode = runCatching { LocalMediaDisplayMode.valueOf(displayModeStr ?: "") }.getOrDefault(LocalMediaDisplayMode.FILES)

        val layoutModeStr = prefs.getString(KEY_LOCAL_MEDIA_LAYOUT_MODE, com.example.model.LocalMediaLayoutMode.GRID.name)
        val layoutMode = runCatching { com.example.model.LocalMediaLayoutMode.valueOf(layoutModeStr ?: "") }.getOrDefault(com.example.model.LocalMediaLayoutMode.GRID)

        val localSortStr = prefs.getString(KEY_LOCAL_MEDIA_SORT_OPTION, com.example.model.LocalMediaSortOption.DATE_DESC.name)
        val localSortOption = runCatching { com.example.model.LocalMediaSortOption.valueOf(localSortStr ?: "") }.getOrDefault(com.example.model.LocalMediaSortOption.DATE_DESC)

        val hiddenShortsCatsRaw = prefs.getString(KEY_HIDDEN_SHORTS_CATEGORIES, "") ?: ""
        val hiddenShortsCategories = hiddenShortsCatsRaw.split("|")
            .mapNotNull { token ->
                val clean = token.trim()
                if (clean.isEmpty()) null else runCatching { ReelFilter.valueOf(clean) }.getOrNull()
            }
            .filter { it != ReelFilter.ALL }
            .toSet()

        val rawBasim = prefs.getBoolean(KEY_BASIM_KARBALAI_MODE, false)
        val rawRahma = if (rawBasim) false else prefs.getBoolean(KEY_RAHMA_RIAD_MODE, false)
        val savedShortsAutoScroll = prefs.getBoolean(KEY_SHORTS_AUTO_SCROLL_ENABLED, false)
        val savedShortsRepeatSame = if (savedShortsAutoScroll) {
            false
        } else {
            prefs.getBoolean(KEY_SHORTS_REPEAT_SAME_VIDEO_ENABLED, true)
        }

        return AppSettings(
            themeMode = themeMode,
            accentColor = accentColor,
            showLocalDeviceFiles = prefs.getBoolean(KEY_SHOW_LOCAL, true),
            showOfficialChannelOnly = prefs.getBoolean(KEY_OFFICIAL_ONLY, false),
            autoPlayNext = prefs.getBoolean(KEY_AUTO_PLAY, true),
            autoRepeat = prefs.getBoolean(KEY_AUTO_REPEAT, false),
            autoShuffle = if (prefs.getBoolean(KEY_AUTO_REPEAT, false)) false else prefs.getBoolean(KEY_AUTO_SHUFFLE, false),
            rememberPlaybackPosition = prefs.getBoolean(KEY_REMEMBER_POS, true),
            lyricsSyncEnabled = prefs.getBoolean(KEY_LYRICS_SYNC, true),
            preferredQuality = quality,
            preferredQualityHeightPx = if (quality == PreferredQuality.AUTO) {
                null
            } else {
                prefs.getInt(KEY_QUALITY_HEIGHT_PX, 0).takeIf { it >= 144 } ?: quality.maxHeightPx
            },
            defaultDownloadType = prefs.getString(KEY_DL_TYPE, "ASK") ?: "ASK",
            downloadQuality = dlQuality,
            shortsDownloadQuality = shortsDlQuality,
            shortsDownloadQualityHeightPx = shortsDlHeightPx,
            shortsDownloadQualityRemembered = shortsDlRemembered,
            audioDownloadQuality = audioDlQuality,
            downloadStorageLocation = dlStorage,
            customDownloadTreeUri = prefs.getString(KEY_CUSTOM_DL_TREE_URI, "") ?: "",
            customDownloadFolderName = prefs.getString(KEY_CUSTOM_DL_FOLDER_NAME, "") ?: "",
            downloadOverWifiOnly = prefs.getBoolean(KEY_DL_WIFI_ONLY, false),
            autoRetryDownload = prefs.getBoolean(KEY_DL_AUTO_RETRY, true),
            downloadAutoRetryCount = AppSettings.normalizeRetryCount(
                prefs.getInt(KEY_DL_AUTO_RETRY_COUNT, 3)
            ),
            maxConcurrentDownloads = AppSettings.normalizeMaxConcurrentDownloads(
                prefs.getInt(KEY_MAX_CONCURRENT_DOWNLOADS, AppSettings.DEFAULT_MAX_CONCURRENT_DOWNLOADS)
            ).also { DownloadEngineManager.setMaxConcurrentDownloads(it) },
            defaultVideoMode = prefs.getBoolean(KEY_DEFAULT_VIDEO_MODE, true),
            defaultPlaybackSpeed = prefs.getFloat(KEY_DEFAULT_SPEED, 1.0f),
            defaultVoiceEffect = voiceEffect,
            voiceToneSlider = AudioVoiceEffect.clampToneSlider(
                prefs.getFloat(KEY_VOICE_TONE_SLIDER, AudioVoiceEffect.DEFAULT_TONE_SLIDER)
            ),
            echoStrengthPercent = AudioVoiceEffect.clampEchoPercent(
                prefs.getInt(KEY_ECHO_STRENGTH_PERCENT, AudioVoiceEffect.DEFAULT_ECHO_STRENGTH)
            ),
            echoSpacePercent = AudioVoiceEffect.clampEchoPercent(
                prefs.getInt(KEY_ECHO_SPACE_PERCENT, AudioVoiceEffect.DEFAULT_ECHO_SPACE)
            ),
            videoAspectMode = videoAspect,
            silentWebFallbackEnabled = prefs.getBoolean(KEY_SILENT_WEB_FALLBACK, true),
            newReleasesNotification = prefs.getBoolean(KEY_NOTIFICATIONS, true),
            vibrateOnNotification = prefs.getBoolean(KEY_VIBRATE_NOTIFICATION, true),
            syncReleasesAutomatically = prefs.getBoolean(KEY_AUTO_SYNC, true),
            sleepTimerMinutes = prefs.getInt(KEY_SLEEP_TIMER, 0),
            isGridView = prefs.getBoolean(KEY_IS_GRID_VIEW, true),
            isDownloadsGridView = prefs.getBoolean(KEY_IS_DOWNLOADS_GRID_VIEW, true),
            isHistoryGridView = prefs.getBoolean(KEY_IS_HISTORY_GRID_VIEW, true),
            hideCategoriesBar = prefs.getBoolean(KEY_HIDE_CATEGORIES_BAR, true),
            hiddenCategories = hiddenCategories,
            linkSources = loadLinkSourceConfigs(),
            externalLinksConfig = loadExternalLinksConfig(),
            customLinkDomains = loadStringList(KEY_CUSTOM_LINK_DOMAINS),
            grantedLocalFolderUris = loadStringList(KEY_GRANTED_LOCAL_FOLDERS),
            showLocalMediaInHomeFeed = prefs.getBoolean(
                KEY_SHOW_LOCAL_IN_HOME,
                prefs.getBoolean(KEY_SHOW_LOCAL, true)
            ),
            showLocalMediaInSearch = prefs.getBoolean(
                KEY_SHOW_LOCAL_IN_SEARCH,
                prefs.getBoolean(KEY_SHOW_LOCAL_IN_HOME, prefs.getBoolean(KEY_SHOW_LOCAL, true))
            ),
            localMediaDisplayMode = displayMode,
            localMediaLayoutMode = layoutMode,
            localMediaSortOption = localSortOption,
            localMediaSortAscending = prefs.getBoolean(KEY_LOCAL_MEDIA_SORT_ASC, false),
            hideLocalVideosUnderOneMinute = prefs.getBoolean(KEY_HIDE_LOCAL_UNDER_ONE_MIN, false),
            showReelsInHome = prefs.getBoolean(KEY_SHOW_REELS_IN_HOME, false),
            showReelsCount = false,
            aiSearchEnabled = false,
            globalOpenSearchEnabled = true,
            rahmaRiadModeEnabled = rawRahma,
            basimKarbalaiModeEnabled = rawBasim,
            hideShortsCategoriesBar = prefs.getBoolean(KEY_HIDE_SHORTS_CATEGORIES_BAR, false),
            hiddenShortsCategories = hiddenShortsCategories,
            showShortsSourceFilterButton = false,
            showShortsSearchButton = true,
            showShortsAutoScrollButton = true,
            showShortsHideControlsButton = true,
            showShortsLikeButton = true,
            showShortsCommentButton = true,
            showShortsShareButton = true,
            showShortsSaveButton = true,
            showShortsExternalLinkButton = true,
            seenUsageHints = loadStringSet(KEY_SEEN_USAGE_HINTS),
            playerGestureControlsEnabled = prefs.getBoolean(KEY_PLAYER_GESTURE_CONTROLS, false),
            keepBottomBarVisible = prefs.getBoolean(KEY_KEEP_BOTTOM_BAR_VISIBLE, false),
            bottomBarAutoRestoreSeconds = AppSettings.normalizeBottomBarRestoreSeconds(
                prefs.getInt(KEY_BOTTOM_BAR_AUTO_RESTORE_SECONDS, AppSettings.DEFAULT_BOTTOM_BAR_RESTORE_SECONDS)
            ),
            isPlayerUpNextGridView = prefs.getBoolean(KEY_IS_PLAYER_UPNEXT_GRID_VIEW, false),
            openPortraitVideosInShorts = prefs.getBoolean(KEY_OPEN_PORTRAIT_IN_SHORTS, true),
            openPortraitInShortsLocalFiles = prefs.getBoolean(KEY_OPEN_PORTRAIT_SHORTS_LOCAL, true),
            openPortraitInShortsHome = prefs.getBoolean(KEY_OPEN_PORTRAIT_SHORTS_HOME, true),
            openPortraitInShortsLibrary = prefs.getBoolean(KEY_OPEN_PORTRAIT_SHORTS_LIBRARY, true),
            channelVideoLayoutMode = runCatching {
                ChannelVideoLayoutMode.valueOf(prefs.getString(KEY_CHANNEL_VIDEO_LAYOUT_MODE, ChannelVideoLayoutMode.LIST.name).orEmpty())
            }.getOrDefault(ChannelVideoLayoutMode.LIST),
            channelVideoSortMode = runCatching {
                ChannelVideoSortMode.valueOf(prefs.getString(KEY_CHANNEL_VIDEO_SORT_MODE, ChannelVideoSortMode.NEWEST.name).orEmpty())
            }.getOrDefault(ChannelVideoSortMode.NEWEST),
            channelPlaylistLayoutMode = runCatching {
                ChannelVideoLayoutMode.valueOf(prefs.getString(KEY_CHANNEL_PLAYLIST_LAYOUT_MODE, ChannelVideoLayoutMode.LIST.name).orEmpty())
            }.getOrDefault(ChannelVideoLayoutMode.LIST),
            channelPlaylistSortMode = runCatching {
                ChannelVideoSortMode.valueOf(prefs.getString(KEY_CHANNEL_PLAYLIST_SORT_MODE, ChannelVideoSortMode.NEWEST.name).orEmpty())
            }.getOrDefault(ChannelVideoSortMode.NEWEST),
            playlistsLayoutMode = runCatching {
                ChannelVideoLayoutMode.valueOf(prefs.getString(KEY_PLAYLISTS_LAYOUT_MODE, ChannelVideoLayoutMode.LIST.name).orEmpty())
            }.getOrDefault(ChannelVideoLayoutMode.LIST),
            playlistsSortMode = runCatching {
                ChannelVideoSortMode.valueOf(prefs.getString(KEY_PLAYLISTS_SORT_MODE, ChannelVideoSortMode.NEWEST.name).orEmpty())
            }.getOrDefault(ChannelVideoSortMode.NEWEST),
            isFavoritesGridView = prefs.getBoolean(KEY_IS_FAVORITES_GRID_VIEW, false),
            favoritesSortNewestFirst = prefs.getBoolean(KEY_FAVORITES_SORT_NEWEST_FIRST, true),
            libraryMediaFilterName = prefs.getString(KEY_LIBRARY_MEDIA_FILTER_NAME, "VIDEO_ONLY")?.ifBlank { "VIDEO_ONLY" } ?: "VIDEO_ONLY",
            librarySortNewestFirst = prefs.getBoolean(KEY_LIBRARY_SORT_NEWEST_FIRST, true),
            libraryShowReels = prefs.getBoolean(KEY_LIBRARY_SHOW_REELS, false),
            homeSortOption = runCatching {
                SongSortOption.valueOf(prefs.getString(KEY_HOME_SORT_OPTION, SongSortOption.DEFAULT.name).orEmpty())
            }.getOrDefault(SongSortOption.DEFAULT),
            homeShowShortClips = prefs.getBoolean(KEY_HOME_SHOW_SHORT_CLIPS, false),
            searchIsGridView = prefs.getBoolean(KEY_SEARCH_IS_GRID_VIEW, false),
            playerCaptionsEnabled = prefs.getBoolean(KEY_PLAYER_CAPTIONS_ENABLED, false),
            preferredCaptionLanguageCode = prefs.getString(KEY_PREFERRED_CAPTION_LANG, "").orEmpty(),
            playerLyricsExpanded = prefs.getBoolean(KEY_PLAYER_LYRICS_EXPANDED, false),
            selectedHomeCategory = runCatching {
                SongCategory.fromStoredName(prefs.getString(KEY_SELECTED_HOME_CATEGORY, SongCategory.ALL.name).orEmpty())
            }.getOrDefault(SongCategory.ALL),
            defaultHomeContent = DefaultHomeContent.fromStoredName(
                prefs.getString(KEY_DEFAULT_HOME_CONTENT, DefaultHomeContent.NEW.name)
            ),
            customHomeContentQuery = prefs.getString(KEY_CUSTOM_HOME_CONTENT_QUERY, "").orEmpty().trim(),
            selectedLibraryTab = prefs.getInt(KEY_SELECTED_LIBRARY_TAB, 0).coerceIn(0, 1),
            lastSelectedTabName = prefs.getString(KEY_LAST_SELECTED_TAB, "HOME").orEmpty().ifBlank { "HOME" },
            shortsAutoScrollEnabled = savedShortsAutoScroll,
            shortsRepeatSameVideoEnabled = savedShortsRepeatSame,
            shortsMostReplayedEnabled = prefs.getBoolean(KEY_SHORTS_MOST_REPLAYED_ENABLED, false),
            equalizerEnabled = prefs.getBoolean(KEY_EQUALIZER_ENABLED, false),
            equalizerPreset = runCatching {
                EqualizerPreset.valueOf(prefs.getString(KEY_EQUALIZER_PRESET, EqualizerPreset.NORMAL.name).orEmpty())
            }.getOrDefault(EqualizerPreset.NORMAL),
            equalizerBandLevelsMb = parseEqualizerBands(prefs.getString(KEY_EQUALIZER_BANDS_MB, "")),
            bassBoostPercent = prefs.getInt(KEY_BASS_BOOST_PERCENT, 0).coerceIn(0, 100),
            volumeBoostEnabled = prefs.getBoolean(KEY_VOLUME_BOOST_ENABLED, false),
            volumeBoostPercent = prefs.getInt(KEY_VOLUME_BOOST_PERCENT, 0).coerceIn(0, 100),
            audioFrequencyPercent = prefs.getInt(KEY_AUDIO_FREQUENCY_PERCENT, 0).coerceIn(-100, 100),
            volumeBoostScope = runCatching {
                VolumeBoostScope.valueOf(prefs.getString(KEY_VOLUME_BOOST_SCOPE, VolumeBoostScope.APP_ONLY.name).orEmpty())
            }.getOrDefault(VolumeBoostScope.APP_ONLY),
            playerButtonLayoutSerialized = prefs.getString(KEY_PLAYER_BUTTON_LAYOUT, "").orEmpty(),
            pipAutoEnterEnabled = false,
            appLockEnabled = prefs.getBoolean(KEY_APP_LOCK_ENABLED, false),
            appLockBiometricEnabled = prefs.getBoolean(KEY_APP_LOCK_BIOMETRIC_ENABLED, true),
            litePerformanceMode = (if (prefs.contains(KEY_LITE_PERFORMANCE_MODE)) {
                prefs.getBoolean(KEY_LITE_PERFORMANCE_MODE, false)
            } else {
                com.example.data.cache.DevicePerformanceProfile.recommendedLiteModeDefault(appContext)
            }).also { enabled ->
                com.example.data.cache.DevicePerformanceProfile.setLiteModeEnabled(enabled)
            },
            videoFrameRatePreference = com.example.model.VideoFrameRatePreference.fromKey(
                prefs.getString(KEY_VIDEO_FRAME_RATE_PREFERENCE, com.example.model.VideoFrameRatePreference.AUTO.key)
            ).also { fpsPref ->
                com.example.data.cache.DevicePerformanceProfile.setVideoFrameRatePreference(fpsPref)
            },
            highRefreshRateUiEnabled = prefs.getBoolean(KEY_HIGH_REFRESH_RATE_UI_ENABLED, true),
            playerSuggestionFilterKey = prefs.getString(KEY_PLAYER_SUGGESTION_FILTER_KEY, "all")
                ?.trim()
                ?.ifBlank { "all" }
                ?: "all"
        )
    }

    private fun parseEqualizerBands(raw: String?): List<Int> {
        val parsed = raw.orEmpty()
            .split(",")
            .mapNotNull { it.trim().toIntOrNull()?.coerceIn(-1200, 1200) }
        return if (parsed.size == 5) parsed else listOf(0, 0, 0, 0, 0)
    }

    private fun loadExternalLinksConfig(): LinkSourceConfig {
        val def = LinkSourceConfig(
            enabled = true,
            quality = PreferredQuality.MEDIUM,
            autoPlay = true,
            allowDownload = true,
            targetCategory = SongCategory.IMPORTED,
            mediaType = LocalMediaType.ALL
        )
        val qName = prefs.getString("ext_links_quality", def.quality.name)
        val parsedQ = runCatching { PreferredQuality.valueOf(qName ?: "") }.getOrDefault(def.quality)
        val catName = prefs.getString("ext_links_category", def.targetCategory.name)
        val parsedCat = if (catName.isNullOrBlank()) def.targetCategory else SongCategory.fromStoredName(catName)
        val mediaName = prefs.getString("ext_links_mediatype", def.mediaType.name)
        val parsedMedia = runCatching { LocalMediaType.valueOf(mediaName ?: "") }.getOrDefault(def.mediaType)
        val savedUrl = prefs.getString("ext_links_url", def.customUrl) ?: def.customUrl
        return LinkSourceConfig(
            enabled = prefs.getBoolean("ext_links_enabled", def.enabled),
            quality = parsedQ,
            autoPlay = prefs.getBoolean("ext_links_autoplay", def.autoPlay),
            allowDownload = prefs.getBoolean("ext_links_download", def.allowDownload),
            targetCategory = parsedCat,
            mediaType = parsedMedia,
            customUrl = savedUrl
        )
    }

    private fun loadLinkSourceConfigs(): Map<LinkSourceType, LinkSourceConfig> {
        val defaults = defaultLinkSourceConfigs()
        return LinkSourceType.entries.associateWith { type ->
            val def = defaults[type] ?: LinkSourceConfig()
            val qName = prefs.getString("src_quality_${type.name}", def.quality.name)
            val parsedQ = runCatching { PreferredQuality.valueOf(qName ?: "") }.getOrDefault(def.quality)
            val catName = prefs.getString("src_category_${type.name}", def.targetCategory.name)
            val parsedCat = if (catName.isNullOrBlank()) def.targetCategory else SongCategory.fromStoredName(catName)
            val mediaName = prefs.getString("src_mediatype_${type.name}", def.mediaType.name)
            val parsedMedia = runCatching { LocalMediaType.valueOf(mediaName ?: "") }.getOrDefault(def.mediaType)
            val savedUrl = prefs.getString("src_url_${type.name}", def.customUrl) ?: def.customUrl
            LinkSourceConfig(
                enabled = prefs.getBoolean("src_enabled_${type.name}", def.enabled),
                quality = parsedQ,
                autoPlay = prefs.getBoolean("src_autoplay_${type.name}", def.autoPlay),
                allowDownload = prefs.getBoolean("src_download_${type.name}", def.allowDownload),
                targetCategory = parsedCat,
                mediaType = parsedMedia,
                customUrl = savedUrl
            )
        }
    }

    private fun loadStringList(key: String): List<String> {
        val raw = prefs.getString(key, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split("|").map { it.trim() }.filter { it.isNotBlank() }.distinct()
    }

    private fun loadStringSet(key: String): Set<String> = loadStringList(key).toSet()

    private fun saveStringList(key: String, list: List<String>) {
        prefs.edit().putString(key, list.distinct().joinToString("|")).apply()
    }

    fun markDisliked(itemId: String, keywords: List<String> = emptyList()) {
        val cleanId = itemId.trim()
        if (cleanId.isNotBlank()) {
            val updatedIds = _dislikedIds.value + cleanId
            saveStringList(KEY_DISLIKED_IDS, updatedIds.toList())
            _dislikedIds.value = updatedIds
        }
        val cleanKw = keywords.map { it.trim().lowercase() }.filter { it.length >= 3 }
        if (cleanKw.isNotEmpty()) {
            val updatedKw = (_dislikedKeywords.value + cleanKw).distinct().takeLast(80)
            saveStringList(KEY_DISLIKED_KEYWORDS, updatedKw)
            _dislikedKeywords.value = updatedKw
        }
    }

    fun markDislikedSongSnapshot(song: Song, keywords: List<String> = emptyList()) {
        markDisliked(song.id, keywords)
        if (song.youtubeVideoId.isNotBlank()) {
            markDisliked(song.youtubeVideoId, emptyList())
        }
        val dedupeKey = song.youtubeVideoId.ifBlank { song.id }
        val updated = listOf(song) + _dislikedSnapshots.value.filterNot { existing ->
            existing.id == song.id ||
                (dedupeKey.isNotBlank() && (existing.youtubeVideoId == dedupeKey || existing.id == dedupeKey))
        }
        persistDislikedSnapshots(updated.take(150))
    }

    fun markDislikedReelSnapshot(reel: RahmaReel, keywords: List<String> = emptyList()) {
        val asSong = Song(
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
            } else null,
            channelAvatarUrl = reel.channelAvatarUrl,
            sourcePlatform = reel.platformLabel.ifBlank { "يوتيوب" },
            composer = reel.platformLabel.ifBlank { "يوتيوب" },
            externalUrl = reel.sourceUrl,
            resolvedStreamUrl = reel.resolvedStreamUrl,
            isShort = true,
            isUserImported = reel.isUserImported,
            channelHandle = reel.channelHandle,
            mediaType = "VIDEO",
            channelId = reel.channelId,
            dislikesCount = reel.dislikesCountText
        )
        markDislikedSongSnapshot(asSong, keywords)
    }

    fun removeDislike(itemId: String) {
        removeDislikes(listOf(itemId))
    }

    fun removeDislikes(itemIds: Collection<String>, keywords: List<String> = emptyList()) {
        val cleanIds = itemIds.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (cleanIds.isNotEmpty()) {
            val updatedIds = _dislikedIds.value - cleanIds
            saveStringList(KEY_DISLIKED_IDS, updatedIds.toList())
            _dislikedIds.value = updatedIds

            val updatedSnapshots = _dislikedSnapshots.value.filterNot { snap ->
                snap.id in cleanIds || (snap.youtubeVideoId.isNotBlank() && snap.youtubeVideoId in cleanIds)
            }
            if (updatedSnapshots.size != _dislikedSnapshots.value.size) {
                persistDislikedSnapshots(updatedSnapshots)
            }
        }
        val cleanKw = keywords.map { it.trim().lowercase() }.filter { it.length >= 3 }.toSet()
        if (cleanKw.isNotEmpty()) {
            val updatedKw = _dislikedKeywords.value.filterNot { it.lowercase() in cleanKw }
            saveStringList(KEY_DISLIKED_KEYWORDS, updatedKw)
            _dislikedKeywords.value = updatedKw
        }
    }

    fun clearDislikes() {
        saveStringList(KEY_DISLIKED_IDS, emptyList())
        saveStringList(KEY_DISLIKED_KEYWORDS, emptyList())
        _dislikedIds.value = emptySet()
        _dislikedKeywords.value = emptyList()
        persistDislikedSnapshots(emptyList())
    }

    private fun loadDislikedSnapshots(): List<Song> {
        val raw = prefs.getString(KEY_DISLIKED_SNAPSHOTS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isBlank()) continue
                    val ytId = obj.optString("youtubeVideoId").trim()
                    val title = obj.optString("arabicTitle").ifBlank { obj.optString("title") }.ifBlank { "مقطع غير مرغوب" }
                    add(
                        Song(
                            id = id,
                            title = obj.optString("title").ifBlank { title },
                            arabicTitle = title,
                            category = if (obj.optBoolean("isShort", false)) SongCategory.REELS else SongCategory.LATEST,
                            durationFormatted = obj.optString("durationFormatted"),
                            viewsCount = obj.optString("viewsCount"),
                            composer = obj.optString("composer").ifBlank { obj.optString("sourcePlatform") },
                            channelHandle = obj.optString("channelHandle"),
                            channelId = obj.optString("channelId"),
                            sourcePlatform = obj.optString("sourcePlatform").ifBlank { "يوتيوب" },
                            youtubeVideoId = ytId,
                            thumbnailUrl = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() }
                                ?: if (ytId.isNotBlank()) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else null,
                            externalUrl = obj.optString("externalUrl").takeIf { it.isNotBlank() }
                                ?: if (ytId.isNotBlank()) "https://www.youtube.com/watch?v=$ytId" else null,
                            localFilePath = obj.optString("localFilePath").takeIf { it.isNotBlank() },
                            isShort = obj.optBoolean("isShort", false),
                            mediaType = obj.optString("mediaType").ifBlank { "VIDEO" }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistDislikedSnapshots(list: List<Song>) {
        val arr = JSONArray()
        list.forEach { song ->
            val obj = JSONObject().apply {
                put("id", song.id)
                put("title", song.title)
                put("arabicTitle", song.arabicTitle)
                put("durationFormatted", song.durationFormatted)
                put("viewsCount", song.viewsCount)
                put("composer", song.composer)
                put("channelHandle", song.channelHandle)
                put("channelId", song.channelId)
                put("sourcePlatform", song.sourcePlatform)
                put("youtubeVideoId", song.youtubeVideoId)
                put("thumbnailUrl", song.thumbnailUrl.orEmpty())
                put("externalUrl", song.externalUrl.orEmpty())
                put("localFilePath", song.localFilePath.orEmpty())
                put("isShort", song.isShort)
                put("mediaType", song.mediaType)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_DISLIKED_SNAPSHOTS, arr.toString()).apply()
        _dislikedSnapshots.value = list
    }

    private fun loadSearchHistory(): List<String> {
        val raw = prefs.getString(KEY_SEARCH_HISTORY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }.distinct()
        }.getOrElse {
            raw.split("\u001E").map { it.trim() }.filter { it.isNotBlank() }.distinct()
        }
    }

    private fun persistSearchHistory(items: List<String>) {
        val arr = org.json.JSONArray()
        items.forEach { arr.put(it) }
        prefs.edit().putString(KEY_SEARCH_HISTORY, arr.toString()).apply()
        _searchHistory.value = items
    }

    fun addSearchHistoryQuery(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val updated = (listOf(clean) + _searchHistory.value.filterNot {
            it.equals(clean, ignoreCase = true)
        }).take(50)
        persistSearchHistory(updated)
    }

    fun removeSearchHistoryItem(query: String) {
        val updated = _searchHistory.value.filterNot { it == query }
        persistSearchHistory(updated)
    }

    fun clearSearchHistory() {
        persistSearchHistory(emptyList())
    }

    fun applyAllSettings(newSettings: AppSettings) {
        val prev = _settings.value
        val artistNormalized = if (newSettings.rahmaRiadModeEnabled && newSettings.basimKarbalaiModeEnabled) {
            if (!prev.basimKarbalaiModeEnabled) {
                newSettings.copy(rahmaRiadModeEnabled = false, basimKarbalaiModeEnabled = true)
            } else {
                newSettings.copy(rahmaRiadModeEnabled = true, basimKarbalaiModeEnabled = false)
            }
        } else {
            newSettings
        }
        val normalizedSettings = if (artistNormalized.shortsAutoScrollEnabled && artistNormalized.shortsRepeatSameVideoEnabled) {
            if (!prev.shortsAutoScrollEnabled) {
                artistNormalized.copy(shortsAutoScrollEnabled = true, shortsRepeatSameVideoEnabled = false)
            } else {
                artistNormalized.copy(shortsAutoScrollEnabled = false, shortsRepeatSameVideoEnabled = true)
            }
        } else {
            artistNormalized
        }

        val editor = prefs.edit()
            .putString(KEY_THEME_MODE, normalizedSettings.themeMode.name)
            .putString(KEY_ACCENT_COLOR, normalizedSettings.accentColor.name)
            .putBoolean(KEY_SHOW_LOCAL, normalizedSettings.showLocalDeviceFiles)
            .putBoolean(KEY_OFFICIAL_ONLY, normalizedSettings.showOfficialChannelOnly)
            .putBoolean(KEY_AUTO_PLAY, normalizedSettings.autoPlayNext)
            .putBoolean(KEY_AUTO_REPEAT, normalizedSettings.autoRepeat)
            .putBoolean(KEY_AUTO_SHUFFLE, if (normalizedSettings.autoRepeat) false else normalizedSettings.autoShuffle)
            .putBoolean(KEY_REMEMBER_POS, normalizedSettings.rememberPlaybackPosition)
            .putBoolean(KEY_LYRICS_SYNC, normalizedSettings.lyricsSyncEnabled)
            .putString(KEY_QUALITY, normalizedSettings.preferredQuality.name)
            .putInt(
                KEY_QUALITY_HEIGHT_PX,
                if (normalizedSettings.preferredQuality == PreferredQuality.AUTO) {
                    0
                } else {
                    normalizedSettings.preferredQualityHeightPx?.takeIf { it >= 144 }
                        ?: normalizedSettings.preferredQuality.maxHeightPx
                }
            )
            .putString(KEY_DL_TYPE, normalizedSettings.defaultDownloadType)
            .putString(KEY_DL_QUALITY, normalizedSettings.downloadQuality.name)
            .putString(KEY_SHORTS_DL_QUALITY, normalizedSettings.shortsDownloadQuality.name)
            .putInt(KEY_SHORTS_DL_QUALITY_HEIGHT_PX, normalizedSettings.shortsDownloadQualityHeightPx.coerceAtLeast(0))
            .putBoolean(KEY_SHORTS_DL_QUALITY_REMEMBERED, normalizedSettings.shortsDownloadQualityRemembered)
            .putString(KEY_AUDIO_DL_QUALITY, normalizedSettings.audioDownloadQuality.name)
            .putString(KEY_DL_STORAGE, normalizedSettings.downloadStorageLocation.name)
            .putString(KEY_CUSTOM_DL_TREE_URI, normalizedSettings.customDownloadTreeUri)
            .putString(KEY_CUSTOM_DL_FOLDER_NAME, normalizedSettings.customDownloadFolderName)
            .putBoolean(KEY_DL_WIFI_ONLY, normalizedSettings.downloadOverWifiOnly)
            .putBoolean(KEY_DL_AUTO_RETRY, normalizedSettings.autoRetryDownload)
            .putInt(
                KEY_DL_AUTO_RETRY_COUNT,
                AppSettings.normalizeRetryCount(normalizedSettings.downloadAutoRetryCount)
            )
            .putInt(
                KEY_MAX_CONCURRENT_DOWNLOADS,
                AppSettings.normalizeMaxConcurrentDownloads(normalizedSettings.maxConcurrentDownloads)
                    .also { DownloadEngineManager.setMaxConcurrentDownloads(it) }
            )
            .putBoolean(KEY_DEFAULT_VIDEO_MODE, normalizedSettings.defaultVideoMode)
            .putFloat(KEY_DEFAULT_SPEED, normalizedSettings.defaultPlaybackSpeed)
            .putString(KEY_VOICE_EFFECT, normalizedSettings.defaultVoiceEffect.name)
            .putFloat(KEY_VOICE_TONE_SLIDER, AudioVoiceEffect.clampToneSlider(normalizedSettings.voiceToneSlider))
            .putInt(KEY_ECHO_STRENGTH_PERCENT, AudioVoiceEffect.clampEchoPercent(normalizedSettings.echoStrengthPercent))
            .putInt(KEY_ECHO_SPACE_PERCENT, AudioVoiceEffect.clampEchoPercent(normalizedSettings.echoSpacePercent))
            .putString(KEY_VIDEO_ASPECT, normalizedSettings.videoAspectMode.name)
            .putBoolean(KEY_SILENT_WEB_FALLBACK, normalizedSettings.silentWebFallbackEnabled)
            .putBoolean(KEY_NOTIFICATIONS, normalizedSettings.newReleasesNotification)
            .putBoolean(KEY_VIBRATE_NOTIFICATION, normalizedSettings.vibrateOnNotification)
            .putBoolean(KEY_AUTO_SYNC, normalizedSettings.syncReleasesAutomatically)
            .putInt(KEY_SLEEP_TIMER, normalizedSettings.sleepTimerMinutes)
            .putBoolean(KEY_IS_GRID_VIEW, normalizedSettings.isGridView)
            .putBoolean(KEY_IS_DOWNLOADS_GRID_VIEW, normalizedSettings.isDownloadsGridView)
            .putBoolean(KEY_IS_HISTORY_GRID_VIEW, normalizedSettings.isHistoryGridView)
            .putBoolean(KEY_HIDE_CATEGORIES_BAR, normalizedSettings.hideCategoriesBar)
            .putString(
                KEY_HIDDEN_CATEGORIES,
                normalizedSettings.hiddenCategories.filter { it != SongCategory.ALL }.joinToString("|") { it.name }
            )
            .putString(KEY_CUSTOM_LINK_DOMAINS, normalizedSettings.customLinkDomains.distinct().joinToString("|"))
            .putString(KEY_GRANTED_LOCAL_FOLDERS, normalizedSettings.grantedLocalFolderUris.distinct().joinToString("|"))
            .putBoolean(KEY_SHOW_LOCAL_IN_HOME, normalizedSettings.showLocalMediaInHomeFeed)
            .putBoolean(KEY_SHOW_LOCAL_IN_SEARCH, normalizedSettings.showLocalMediaInSearch)
            .putString(KEY_LOCAL_MEDIA_DISPLAY_MODE, normalizedSettings.localMediaDisplayMode.name)
            .putString(KEY_LOCAL_MEDIA_LAYOUT_MODE, normalizedSettings.localMediaLayoutMode.name)
            .putString(KEY_LOCAL_MEDIA_SORT_OPTION, normalizedSettings.localMediaSortOption.name)
            .putBoolean(KEY_LOCAL_MEDIA_SORT_ASC, normalizedSettings.localMediaSortAscending)
            .putBoolean(KEY_HIDE_LOCAL_UNDER_ONE_MIN, normalizedSettings.hideLocalVideosUnderOneMinute)
            .putBoolean(KEY_SHOW_REELS_IN_HOME, normalizedSettings.showReelsInHome)
            .putBoolean(KEY_SHOW_REELS_COUNT, normalizedSettings.showReelsCount)
            .putBoolean(KEY_AI_SEARCH_ENABLED, normalizedSettings.aiSearchEnabled)
            .putBoolean(KEY_GLOBAL_OPEN_SEARCH, normalizedSettings.globalOpenSearchEnabled)
            .putBoolean(KEY_RAHMA_RIAD_MODE, normalizedSettings.rahmaRiadModeEnabled)
            .putBoolean(KEY_BASIM_KARBALAI_MODE, normalizedSettings.basimKarbalaiModeEnabled)
            .putBoolean(KEY_HIDE_SHORTS_CATEGORIES_BAR, normalizedSettings.hideShortsCategoriesBar)
            .putString(
                KEY_HIDDEN_SHORTS_CATEGORIES,
                normalizedSettings.hiddenShortsCategories.filter { it != ReelFilter.ALL }.joinToString("|") { it.name }
            )
            .putBoolean(KEY_SHOW_SHORTS_SOURCE_FILTER, normalizedSettings.showShortsSourceFilterButton)
            .putBoolean(KEY_SHOW_SHORTS_SEARCH, normalizedSettings.showShortsSearchButton)
            .putBoolean(KEY_SHOW_SHORTS_AUTO_SCROLL, normalizedSettings.showShortsAutoScrollButton)
            .putBoolean(KEY_SHOW_SHORTS_HIDE_CONTROLS, normalizedSettings.showShortsHideControlsButton)
            .putBoolean(KEY_SHOW_SHORTS_LIKE, normalizedSettings.showShortsLikeButton)
            .putBoolean(KEY_SHOW_SHORTS_COMMENT, normalizedSettings.showShortsCommentButton)
            .putBoolean(KEY_SHOW_SHORTS_SHARE, normalizedSettings.showShortsShareButton)
            .putBoolean(KEY_SHOW_SHORTS_SAVE, normalizedSettings.showShortsSaveButton)
            .putBoolean(KEY_SHOW_SHORTS_EXTERNAL_LINK, normalizedSettings.showShortsExternalLinkButton)
            .putBoolean(KEY_PLAYER_GESTURE_CONTROLS, normalizedSettings.playerGestureControlsEnabled)
            .putBoolean(KEY_KEEP_BOTTOM_BAR_VISIBLE, normalizedSettings.keepBottomBarVisible)
            .putInt(
                KEY_BOTTOM_BAR_AUTO_RESTORE_SECONDS,
                AppSettings.normalizeBottomBarRestoreSeconds(normalizedSettings.bottomBarAutoRestoreSeconds)
            )
            .putBoolean(KEY_IS_PLAYER_UPNEXT_GRID_VIEW, normalizedSettings.isPlayerUpNextGridView)
            .putBoolean(KEY_OPEN_PORTRAIT_IN_SHORTS, normalizedSettings.openPortraitVideosInShorts)
            .putBoolean(KEY_OPEN_PORTRAIT_SHORTS_LOCAL, normalizedSettings.openPortraitInShortsLocalFiles)
            .putBoolean(KEY_OPEN_PORTRAIT_SHORTS_HOME, normalizedSettings.openPortraitInShortsHome)
            .putBoolean(KEY_OPEN_PORTRAIT_SHORTS_LIBRARY, normalizedSettings.openPortraitInShortsLibrary)
            .putString(KEY_CHANNEL_VIDEO_LAYOUT_MODE, normalizedSettings.channelVideoLayoutMode.name)
            .putString(KEY_CHANNEL_VIDEO_SORT_MODE, normalizedSettings.channelVideoSortMode.name)
            .putString(KEY_CHANNEL_PLAYLIST_LAYOUT_MODE, normalizedSettings.channelPlaylistLayoutMode.name)
            .putString(KEY_CHANNEL_PLAYLIST_SORT_MODE, normalizedSettings.channelPlaylistSortMode.name)
            .putString(KEY_PLAYLISTS_LAYOUT_MODE, normalizedSettings.playlistsLayoutMode.name)
            .putString(KEY_PLAYLISTS_SORT_MODE, normalizedSettings.playlistsSortMode.name)
            .putBoolean(KEY_IS_FAVORITES_GRID_VIEW, normalizedSettings.isFavoritesGridView)
            .putBoolean(KEY_FAVORITES_SORT_NEWEST_FIRST, normalizedSettings.favoritesSortNewestFirst)
            .putString(KEY_LIBRARY_MEDIA_FILTER_NAME, normalizedSettings.libraryMediaFilterName)
            .putBoolean(KEY_LIBRARY_SORT_NEWEST_FIRST, normalizedSettings.librarySortNewestFirst)
            .putBoolean(KEY_LIBRARY_SHOW_REELS, normalizedSettings.libraryShowReels)
            .putString(KEY_HOME_SORT_OPTION, normalizedSettings.homeSortOption.name)
            .putBoolean(KEY_HOME_SHOW_SHORT_CLIPS, normalizedSettings.homeShowShortClips)
            .putBoolean(KEY_SEARCH_IS_GRID_VIEW, normalizedSettings.searchIsGridView)
            .putBoolean(KEY_PLAYER_CAPTIONS_ENABLED, normalizedSettings.playerCaptionsEnabled)
            .putString(KEY_PREFERRED_CAPTION_LANG, normalizedSettings.preferredCaptionLanguageCode)
            .putBoolean(KEY_PLAYER_LYRICS_EXPANDED, normalizedSettings.playerLyricsExpanded)
            .putString(KEY_SELECTED_HOME_CATEGORY, normalizedSettings.selectedHomeCategory.name)
            .putString(KEY_DEFAULT_HOME_CONTENT, normalizedSettings.defaultHomeContent.name)
            .putString(KEY_CUSTOM_HOME_CONTENT_QUERY, normalizedSettings.customHomeContentQuery.trim())
            .putInt(KEY_SELECTED_LIBRARY_TAB, normalizedSettings.selectedLibraryTab.coerceIn(0, 1))
            .putString(KEY_LAST_SELECTED_TAB, normalizedSettings.lastSelectedTabName.ifBlank { "HOME" })
            .putBoolean(KEY_SHORTS_AUTO_SCROLL_ENABLED, normalizedSettings.shortsAutoScrollEnabled)
            .putBoolean(KEY_SHORTS_REPEAT_SAME_VIDEO_ENABLED, normalizedSettings.shortsRepeatSameVideoEnabled)
            .putBoolean(KEY_SHORTS_MOST_REPLAYED_ENABLED, normalizedSettings.shortsMostReplayedEnabled)
            .putBoolean(KEY_EQUALIZER_ENABLED, normalizedSettings.equalizerEnabled)
            .putString(KEY_EQUALIZER_PRESET, normalizedSettings.equalizerPreset.name)
            .putString(KEY_EQUALIZER_BANDS_MB, normalizedSettings.equalizerBandLevelsMb.take(5).joinToString(","))
            .putInt(KEY_BASS_BOOST_PERCENT, normalizedSettings.bassBoostPercent.coerceIn(0, 100))
            .putBoolean(KEY_VOLUME_BOOST_ENABLED, normalizedSettings.volumeBoostEnabled)
            .putInt(KEY_VOLUME_BOOST_PERCENT, normalizedSettings.volumeBoostPercent.coerceIn(0, 100))
            .putInt(KEY_AUDIO_FREQUENCY_PERCENT, normalizedSettings.audioFrequencyPercent.coerceIn(-100, 100))
            .putString(KEY_VOLUME_BOOST_SCOPE, normalizedSettings.volumeBoostScope.name)
            .putString(KEY_PLAYER_BUTTON_LAYOUT, normalizedSettings.playerButtonLayoutSerialized)
            .putBoolean(KEY_PIP_AUTO_ENTER_ENABLED, false)
            .putBoolean(KEY_APP_LOCK_ENABLED, normalizedSettings.appLockEnabled)
            .putBoolean(KEY_APP_LOCK_BIOMETRIC_ENABLED, normalizedSettings.appLockBiometricEnabled)
            .putBoolean(KEY_LITE_PERFORMANCE_MODE, normalizedSettings.litePerformanceMode)
            .putString(KEY_VIDEO_FRAME_RATE_PREFERENCE, normalizedSettings.videoFrameRatePreference.key)
            .putBoolean(KEY_HIGH_REFRESH_RATE_UI_ENABLED, normalizedSettings.highRefreshRateUiEnabled)
            .putString(KEY_PLAYER_SUGGESTION_FILTER_KEY, normalizedSettings.playerSuggestionFilterKey)
        com.example.data.cache.DevicePerformanceProfile.setLiteModeEnabled(normalizedSettings.litePerformanceMode)
        com.example.data.cache.DevicePerformanceProfile.setVideoFrameRatePreference(normalizedSettings.videoFrameRatePreference)

        LinkSourceType.entries.forEach { type ->
            val cfg = normalizedSettings.configFor(type)
            editor
                .putBoolean("src_enabled_${type.name}", cfg.enabled)
                .putString("src_quality_${type.name}", cfg.quality.name)
                .putBoolean("src_autoplay_${type.name}", cfg.autoPlay)
                .putBoolean("src_download_${type.name}", cfg.allowDownload)
                .putString("src_category_${type.name}", cfg.targetCategory.name)
                .putString("src_mediatype_${type.name}", cfg.mediaType.name)
                .putString("src_url_${type.name}", cfg.customUrl)
        }
        val extCfg = normalizedSettings.externalLinksConfig
        editor
            .putBoolean("ext_links_enabled", extCfg.enabled)
            .putString("ext_links_quality", extCfg.quality.name)
            .putBoolean("ext_links_autoplay", extCfg.autoPlay)
            .putBoolean("ext_links_download", extCfg.allowDownload)
            .putString("ext_links_category", extCfg.targetCategory.name)
            .putString("ext_links_mediatype", extCfg.mediaType.name)
            .putString("ext_links_url", extCfg.customUrl)
        editor.commit()
        _settings.value = normalizedSettings
    }

    fun resetToDefaults() {
        val preservedFolders = _settings.value.grantedLocalFolderUris
        val fresh = AppSettings(grantedLocalFolderUris = preservedFolders)
        applyAllSettings(fresh)
    }

    fun updateGridView(isGrid: Boolean) {
        prefs.edit().putBoolean(KEY_IS_GRID_VIEW, isGrid).apply()
        _settings.value = _settings.value.copy(isGridView = isGrid)
    }

    fun updateDownloadsGridView(isGrid: Boolean) {
        prefs.edit().putBoolean(KEY_IS_DOWNLOADS_GRID_VIEW, isGrid).apply()
        _settings.value = _settings.value.copy(isDownloadsGridView = isGrid)
    }

    fun updateHistoryGridView(isGrid: Boolean) {
        prefs.edit().putBoolean(KEY_IS_HISTORY_GRID_VIEW, isGrid).apply()
        _settings.value = _settings.value.copy(isHistoryGridView = isGrid)
    }

    fun updateHideCategoriesBar(hide: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_CATEGORIES_BAR, hide).apply()
        _settings.value = _settings.value.copy(hideCategoriesBar = hide)
    }

    fun setCategoryHidden(category: SongCategory, hidden: Boolean) {
        if (category == SongCategory.ALL) return
        val current = _settings.value.hiddenCategories
        val updated = if (hidden) current + category else current - category
        prefs.edit().putString(KEY_HIDDEN_CATEGORIES, updated.joinToString("|") { it.name }).apply()
        _settings.value = _settings.value.copy(hiddenCategories = updated)
    }

    fun setLinkSourceEnabled(type: LinkSourceType, enabled: Boolean) {
        val currentMap = _settings.value.linkSources.toMutableMap()
        val updated = _settings.value.configFor(type).copy(enabled = enabled)
        currentMap[type] = updated
        persistLinkSourceConfig(type, updated)
        _settings.value = _settings.value.copy(linkSources = currentMap)
    }

    fun setAllLinkSourcesEnabled(enabled: Boolean) {
        val updatedMap = _settings.value.linkSources.toMutableMap()
        LinkSourceType.supportedPlatforms.forEach { type ->
            val cfg = _settings.value.configFor(type).copy(enabled = enabled)
            persistLinkSourceConfig(type, cfg)
            updatedMap[type] = cfg
        }
        val updatedExt = _settings.value.externalLinksConfig.copy(enabled = enabled)
        persistExternalLinksConfig(updatedExt)
        _settings.value = _settings.value.copy(
            linkSources = updatedMap,
            externalLinksConfig = updatedExt
        )
    }

    fun updateLinkSourceConfig(type: LinkSourceType, config: LinkSourceConfig) {
        val currentMap = _settings.value.linkSources.toMutableMap()
        currentMap[type] = config
        persistLinkSourceConfig(type, config)
        _settings.value = _settings.value.copy(linkSources = currentMap)
    }

    fun updateLinkSourceUrl(type: LinkSourceType, rawUrl: String) {
        val cleanUrl = if (rawUrl.isBlank()) {
            ""
        } else {
            com.example.data.remote.LinkValidator.sanitizeAndAutoCorrect(rawUrl).ifBlank { rawUrl.trim() }
        }
        val currentCfg = _settings.value.configFor(type)
        updateLinkSourceConfig(type, currentCfg.copy(customUrl = cleanUrl))
    }

    fun updateLinkSourceUsername(type: LinkSourceType, rawUsername: String) {
        val cleanUser = rawUsername.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removePrefix("youtube.com/")
            .removePrefix("t.me/s/")
            .removePrefix("t.me/")
            .trim('/')
            .removePrefix("@")
            .substringBefore("?")
            .trim()
        val url = when {
            cleanUser.isBlank() -> ""
            type == LinkSourceType.YOUTUBE -> "https://www.youtube.com/@$cleanUser"
            type == LinkSourceType.TELEGRAM -> "https://t.me/$cleanUser"
            else -> ""
        }
        val currentCfg = _settings.value.configFor(type)
        updateLinkSourceConfig(type, currentCfg.copy(customUrl = url))
    }

    fun updateExternalLinksConfig(config: LinkSourceConfig) {
        persistExternalLinksConfig(config)
        _settings.value = _settings.value.copy(externalLinksConfig = config)
    }

    fun updateCustomSourceConfig(config: LinkSourceConfig) {
        updateLinkSourceConfig(LinkSourceType.OTHER, config)
    }

    private fun persistExternalLinksConfig(cfg: LinkSourceConfig) {
        prefs.edit()
            .putBoolean("ext_links_enabled", cfg.enabled)
            .putString("ext_links_quality", cfg.quality.name)
            .putBoolean("ext_links_autoplay", cfg.autoPlay)
            .putBoolean("ext_links_download", cfg.allowDownload)
            .putString("ext_links_category", cfg.targetCategory.name)
            .putString("ext_links_mediatype", cfg.mediaType.name)
            .putString("ext_links_url", cfg.customUrl)
            .apply()
    }

    private fun persistLinkSourceConfig(type: LinkSourceType, cfg: LinkSourceConfig) {
        prefs.edit()
            .putBoolean("src_enabled_${type.name}", cfg.enabled)
            .putString("src_quality_${type.name}", cfg.quality.name)
            .putBoolean("src_autoplay_${type.name}", cfg.autoPlay)
            .putBoolean("src_download_${type.name}", cfg.allowDownload)
            .putString("src_category_${type.name}", cfg.targetCategory.name)
            .putString("src_mediatype_${type.name}", cfg.mediaType.name)
            .putString("src_url_${type.name}", cfg.customUrl)
            .apply()
    }

    fun addCustomLinkDomain(domain: String): String? {
        val cleaned = cleanHost(domain) ?: return null
        val updated = (_settings.value.customLinkDomains + cleaned).distinct()
        saveStringList(KEY_CUSTOM_LINK_DOMAINS, updated)
        _settings.value = _settings.value.copy(customLinkDomains = updated)
        return cleaned
    }

    fun removeCustomLinkDomain(domain: String) {
        val updated = _settings.value.customLinkDomains.filterNot { it.equals(domain, ignoreCase = true) }
        saveStringList(KEY_CUSTOM_LINK_DOMAINS, updated)
        _settings.value = _settings.value.copy(customLinkDomains = updated)
    }

    fun addGrantedLocalFolderUri(uriString: String) {
        val clean = uriString.trim()
        if (clean.isBlank()) return
        val updated = (_settings.value.grantedLocalFolderUris + clean).distinct()
        saveStringList(KEY_GRANTED_LOCAL_FOLDERS, updated)
        _settings.value = _settings.value.copy(grantedLocalFolderUris = updated)
    }

    fun removeGrantedLocalFolderUri(uriString: String) {
        val updated = _settings.value.grantedLocalFolderUris.filterNot { it == uriString }
        saveStringList(KEY_GRANTED_LOCAL_FOLDERS, updated)
        _settings.value = _settings.value.copy(grantedLocalFolderUris = updated)
    }

    private fun cleanHost(raw: String): String? {
        val trimmed = raw.trim().lowercase()
        if (trimmed.isBlank()) return null
        val withoutScheme = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore(":")
            .removePrefix("www.")
            .removePrefix("m.")
        return if (withoutScheme.contains(".") && withoutScheme.length >= 4 && !withoutScheme.contains(" ")) {
            withoutScheme
        } else {
            null
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun updateAccentColor(color: AppAccentColor) {
        prefs.edit().putString(KEY_ACCENT_COLOR, color.name).apply()
        _settings.value = _settings.value.copy(accentColor = color)
    }

    fun updateShowLocalFiles(show: Boolean) {
        prefs.edit()
            .putBoolean(KEY_SHOW_LOCAL, show)
            .apply()
        _settings.value = _settings.value.copy(
            showLocalDeviceFiles = show
        )
    }

    fun updateShowLocalMediaInHomeFeed(show: Boolean) {
        prefs.edit()
            .putBoolean(KEY_SHOW_LOCAL_IN_HOME, show)
            .apply()
        _settings.value = _settings.value.copy(
            showLocalMediaInHomeFeed = show
        )
    }

    fun updateShowLocalMediaInSearch(show: Boolean) {
        prefs.edit()
            .putBoolean(KEY_SHOW_LOCAL_IN_SEARCH, show)
            .apply()
        _settings.value = _settings.value.copy(
            showLocalMediaInSearch = show
        )
    }

    fun updateLocalMediaDisplayMode(mode: LocalMediaDisplayMode) {
        prefs.edit().putString(KEY_LOCAL_MEDIA_DISPLAY_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(localMediaDisplayMode = mode)
    }

    fun updateLocalMediaLayoutMode(mode: com.example.model.LocalMediaLayoutMode) {
        prefs.edit().putString(KEY_LOCAL_MEDIA_LAYOUT_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(localMediaLayoutMode = mode)
    }

    fun updateLocalMediaSortOption(option: com.example.model.LocalMediaSortOption) {
        prefs.edit().putString(KEY_LOCAL_MEDIA_SORT_OPTION, option.name).apply()
        _settings.value = _settings.value.copy(localMediaSortOption = option)
    }

    fun updateLocalMediaSortAscending(ascending: Boolean) {
        prefs.edit().putBoolean(KEY_LOCAL_MEDIA_SORT_ASC, ascending).apply()
        _settings.value = _settings.value.copy(localMediaSortAscending = ascending)
    }

    fun updateHideLocalVideosUnderOneMinute(hide: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_LOCAL_UNDER_ONE_MIN, hide).apply()
        _settings.value = _settings.value.copy(hideLocalVideosUnderOneMinute = hide)
    }

    fun updateShowReelsInHome(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_REELS_IN_HOME, show).apply()
        _settings.value = _settings.value.copy(showReelsInHome = show)
    }

    fun updateShowReelsCount(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_REELS_COUNT, show).apply()
        _settings.value = _settings.value.copy(showReelsCount = show)
    }

    fun updateAiSearchEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AI_SEARCH_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(aiSearchEnabled = enabled)
    }

    fun updateGlobalOpenSearchEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GLOBAL_OPEN_SEARCH, enabled).apply()
        _settings.value = _settings.value.copy(globalOpenSearchEnabled = enabled)
    }

    fun updateRahmaRiadModeEnabled(enabled: Boolean) {
        val nextBasim = if (enabled) false else _settings.value.basimKarbalaiModeEnabled
        prefs.edit()
            .putBoolean(KEY_RAHMA_RIAD_MODE, enabled)
            .putBoolean(KEY_BASIM_KARBALAI_MODE, nextBasim)
            .commit()
        _settings.value = _settings.value.copy(
            rahmaRiadModeEnabled = enabled,
            basimKarbalaiModeEnabled = nextBasim
        )
    }

    fun updateBasimKarbalaiModeEnabled(enabled: Boolean) {
        val nextRahma = if (enabled) false else _settings.value.rahmaRiadModeEnabled
        prefs.edit()
            .putBoolean(KEY_BASIM_KARBALAI_MODE, enabled)
            .putBoolean(KEY_RAHMA_RIAD_MODE, nextRahma)
            .commit()
        _settings.value = _settings.value.copy(
            basimKarbalaiModeEnabled = enabled,
            rahmaRiadModeEnabled = nextRahma
        )
    }

    fun selectArtistMode(mode: com.example.model.ArtistMode) {
        val nextRahma = mode == com.example.model.ArtistMode.RAHMA_RIAD
        val nextBasim = mode == com.example.model.ArtistMode.BASIM_KARBALAI
        prefs.edit()
            .putBoolean(KEY_RAHMA_RIAD_MODE, nextRahma)
            .putBoolean(KEY_BASIM_KARBALAI_MODE, nextBasim)
            .commit()
        _settings.value = _settings.value.copy(
            rahmaRiadModeEnabled = nextRahma,
            basimKarbalaiModeEnabled = nextBasim
        )
    }

    fun updateDefaultVoiceEffect(effect: AudioVoiceEffect) {
        prefs.edit().putString(KEY_VOICE_EFFECT, effect.name).apply()
        _settings.value = _settings.value.copy(defaultVoiceEffect = effect)
    }

    fun updateVoiceToneSlider(value: Float) {
        val clamped = AudioVoiceEffect.clampToneSlider(value)
        prefs.edit().putFloat(KEY_VOICE_TONE_SLIDER, clamped).apply()
        _settings.value = _settings.value.copy(voiceToneSlider = clamped)
    }

    fun resetVoiceToneSlider() {
        prefs.edit()
            .putFloat(KEY_VOICE_TONE_SLIDER, AudioVoiceEffect.DEFAULT_TONE_SLIDER)
            .putString(KEY_VOICE_EFFECT, AudioVoiceEffect.NORMAL.name)
            .putFloat(KEY_DEFAULT_SPEED, 1.0f)
            .apply()
        _settings.value = _settings.value.copy(
            voiceToneSlider = AudioVoiceEffect.DEFAULT_TONE_SLIDER,
            defaultVoiceEffect = AudioVoiceEffect.NORMAL,
            defaultPlaybackSpeed = 1.0f
        )
    }

    fun updateEchoSettings(strengthPercent: Int, spacePercent: Int) {
        val clampedStrength = AudioVoiceEffect.clampEchoPercent(strengthPercent)
        val clampedSpace = AudioVoiceEffect.clampEchoPercent(spacePercent)
        prefs.edit()
            .putInt(KEY_ECHO_STRENGTH_PERCENT, clampedStrength)
            .putInt(KEY_ECHO_SPACE_PERCENT, clampedSpace)
            .apply()
        _settings.value = _settings.value.copy(
            echoStrengthPercent = clampedStrength,
            echoSpacePercent = clampedSpace
        )
    }

    fun resetEchoSettings() {
        updateEchoSettings(
            strengthPercent = AudioVoiceEffect.DEFAULT_ECHO_STRENGTH,
            spacePercent = AudioVoiceEffect.DEFAULT_ECHO_SPACE
        )
    }

    fun updateShowOfficialOnly(officialOnly: Boolean) {
        prefs.edit().putBoolean(KEY_OFFICIAL_ONLY, officialOnly).apply()
        _settings.value = _settings.value.copy(showOfficialChannelOnly = officialOnly)
    }

    fun updateAutoPlayNext(autoPlay: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_PLAY, autoPlay).apply()
        _settings.value = _settings.value.copy(autoPlayNext = autoPlay)
    }

    fun updateAutoPlay(autoPlay: Boolean) = updateAutoPlayNext(autoPlay)

    fun updateAutoRepeat(autoRepeat: Boolean) {
        val editor = prefs.edit().putBoolean(KEY_AUTO_REPEAT, autoRepeat)
        if (autoRepeat) {
            editor.putBoolean(KEY_AUTO_SHUFFLE, false)
        }
        editor.apply()
        _settings.value = _settings.value.copy(
            autoRepeat = autoRepeat,
            autoShuffle = if (autoRepeat) false else _settings.value.autoShuffle
        )
    }

    fun updateAutoShuffle(autoShuffle: Boolean) {
        val editor = prefs.edit().putBoolean(KEY_AUTO_SHUFFLE, autoShuffle)
        if (autoShuffle) {
            editor.putBoolean(KEY_AUTO_REPEAT, false)
            editor.putBoolean(KEY_AUTO_PLAY, true)
        }
        editor.apply()
        _settings.value = _settings.value.copy(
            autoShuffle = autoShuffle,
            autoRepeat = if (autoShuffle) false else _settings.value.autoRepeat,
            autoPlayNext = if (autoShuffle) true else _settings.value.autoPlayNext
        )
    }

    fun updateRememberPosition(remember: Boolean) = setRememberPlaybackPosition(remember)

    fun updateLyricsSync(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LYRICS_SYNC, enabled).apply()
        _settings.value = _settings.value.copy(lyricsSyncEnabled = enabled)
    }

    fun updateQuality(quality: PreferredQuality) {
        val nextHeight = if (quality == PreferredQuality.AUTO) null else quality.maxHeightPx
        updateQualitySelection(quality, nextHeight)
    }

    fun updateQualitySelection(quality: PreferredQuality, heightPx: Int?) {
        val storedHeight = if (quality == PreferredQuality.AUTO) {
            null
        } else {
            heightPx?.takeIf { it >= 144 } ?: quality.maxHeightPx
        }
        prefs.edit()
            .putString(KEY_QUALITY, quality.name)
            .putInt(KEY_QUALITY_HEIGHT_PX, storedHeight ?: 0)
            .commit()
        _settings.value = _settings.value.copy(
            preferredQuality = quality,
            preferredQualityHeightPx = storedHeight
        )
    }

    fun updateWifiOnly(wifiOnly: Boolean) = setDownloadOverWifiOnly(wifiOnly)

    fun updateNotifications(enabled: Boolean) = updatePushNotifications(enabled)

    fun updatePushNotifications(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
        _settings.value = _settings.value.copy(newReleasesNotification = enabled)
    }

    fun updateVibrate(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VIBRATE_NOTIFICATION, enabled).apply()
        _settings.value = _settings.value.copy(vibrateOnNotification = enabled)
    }

    fun updateAutoSync(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SYNC, enabled).apply()
        _settings.value = _settings.value.copy(syncReleasesAutomatically = enabled)
    }

    fun updateSleepTimer(minutes: Int) {
        prefs.edit().putInt(KEY_SLEEP_TIMER, minutes).apply()
        _settings.value = _settings.value.copy(sleepTimerMinutes = minutes)
    }

    fun setDefaultDownloadType(type: String) {
        prefs.edit().putString(KEY_DL_TYPE, type).apply()
        _settings.value = _settings.value.copy(defaultDownloadType = type)
    }

    fun setDownloadQuality(quality: PreferredQuality) {
        prefs.edit().putString(KEY_DL_QUALITY, quality.name).apply()
        _settings.value = _settings.value.copy(downloadQuality = quality)
    }

    fun setShortsDownloadQuality(
        quality: PreferredQuality,
        heightPx: Int = 0,
        remembered: Boolean = _settings.value.shortsDownloadQualityRemembered
    ) {
        val cleanHeight = heightPx.coerceAtLeast(0)
        prefs.edit()
            .putString(KEY_SHORTS_DL_QUALITY, quality.name)
            .putInt(KEY_SHORTS_DL_QUALITY_HEIGHT_PX, cleanHeight)
            .putBoolean(KEY_SHORTS_DL_QUALITY_REMEMBERED, remembered)
            .apply()
        _settings.value = _settings.value.copy(
            shortsDownloadQuality = quality,
            shortsDownloadQualityHeightPx = cleanHeight,
            shortsDownloadQualityRemembered = remembered
        )
    }

    fun setShortsDownloadQualityRemembered(remembered: Boolean) {
        prefs.edit().putBoolean(KEY_SHORTS_DL_QUALITY_REMEMBERED, remembered).apply()
        _settings.value = _settings.value.copy(shortsDownloadQualityRemembered = remembered)
    }

    fun setAudioDownloadQuality(quality: AudioDownloadQuality) {
        prefs.edit().putString(KEY_AUDIO_DL_QUALITY, quality.name).apply()
        _settings.value = _settings.value.copy(audioDownloadQuality = quality)
    }

    fun setDownloadStorageLocation(location: DownloadStorageLocation) {
        prefs.edit().putString(KEY_DL_STORAGE, location.name).apply()
        _settings.value = _settings.value.copy(downloadStorageLocation = location)
    }

    fun setCustomDownloadFolder(
        treeUri: String,
        folderName: String,
        switchToCustom: Boolean = true
    ) {
        val cleanUri = treeUri.trim()
        val cleanName = folderName.trim()
        val nextLocation = if (switchToCustom && cleanUri.isNotBlank()) {
            DownloadStorageLocation.CUSTOM_FOLDER
        } else {
            _settings.value.downloadStorageLocation
        }
        prefs.edit()
            .putString(KEY_CUSTOM_DL_TREE_URI, cleanUri)
            .putString(KEY_CUSTOM_DL_FOLDER_NAME, cleanName)
            .putString(KEY_DL_STORAGE, nextLocation.name)
            .apply()
        _settings.value = _settings.value.copy(
            customDownloadTreeUri = cleanUri,
            customDownloadFolderName = cleanName,
            downloadStorageLocation = nextLocation
        )
    }

    fun setDownloadOverWifiOnly(wifiOnly: Boolean) {
        prefs.edit().putBoolean(KEY_DL_WIFI_ONLY, wifiOnly).apply()
        _settings.value = _settings.value.copy(downloadOverWifiOnly = wifiOnly)
    }

    fun setAutoRetryDownload(retry: Boolean) {
        prefs.edit().putBoolean(KEY_DL_AUTO_RETRY, retry).apply()
        _settings.value = _settings.value.copy(autoRetryDownload = retry)
    }

    fun setDownloadAutoRetryCount(count: Int) {
        val normalized = AppSettings.normalizeRetryCount(count)
        prefs.edit().putInt(KEY_DL_AUTO_RETRY_COUNT, normalized).apply()
        _settings.value = _settings.value.copy(downloadAutoRetryCount = normalized)
    }

    fun setDefaultVideoMode(videoMode: Boolean) {
        prefs.edit().putBoolean(KEY_DEFAULT_VIDEO_MODE, videoMode).apply()
        _settings.value = _settings.value.copy(defaultVideoMode = videoMode)
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        prefs.edit().putFloat(KEY_DEFAULT_SPEED, speed).apply()
        _settings.value = _settings.value.copy(defaultPlaybackSpeed = speed)
    }

    fun setVideoAspectMode(mode: VideoAspectMode) {
        prefs.edit().putString(KEY_VIDEO_ASPECT, mode.name).apply()
        _settings.value = _settings.value.copy(videoAspectMode = mode)
    }

    fun setSilentWebFallbackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SILENT_WEB_FALLBACK, enabled).apply()
        _settings.value = _settings.value.copy(silentWebFallbackEnabled = enabled)
    }

    fun setRememberPlaybackPosition(remember: Boolean) {
        prefs.edit().putBoolean(KEY_REMEMBER_POS, remember).apply()
        _settings.value = _settings.value.copy(rememberPlaybackPosition = remember)
    }

    fun isPlaybackNearCompletion(positionSeconds: Int, durationSeconds: Int): Boolean {
        if (durationSeconds <= 0 || positionSeconds <= 0) return false
        val nearEndThreshold = if (durationSeconds > 20) {
            (durationSeconds - 5).coerceAtLeast(1)
        } else {
            (durationSeconds - 2).coerceAtLeast(1)
        }
        val ratio = positionSeconds.toFloat() / durationSeconds.toFloat()
        return positionSeconds >= nearEndThreshold || (durationSeconds > 10 && ratio >= 0.96f)
    }

    private fun buildPlaybackPositionUriKey(mediaUri: String): String {
        val clean = mediaUri.trim()
        if (clean.isBlank()) return ""
        val normalized = clean
            .removePrefix("file://")
            .substringBefore('#')
            .trim()
            .lowercase()
        if (normalized.isBlank()) return ""
        val digest = runCatching {
            java.security.MessageDigest.getInstance("SHA-1")
                .digest(normalized.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
                .take(20)
        }.getOrDefault(normalized.hashCode().toUInt().toString(16))
        return "pos_uri_$digest"
    }

    fun clearPlaybackPosition(songId: String, videoId: String = "", mediaUri: String = "") {
        val editor = prefs.edit()
        if (songId.isNotBlank()) {
            editor.remove("pos_$songId")
        }
        val cleanVid = videoId.trim()
        if (cleanVid.isNotBlank()) {
            editor.remove("pos_vid_$cleanVid")
            editor.remove("pos_$cleanVid")
            editor.remove("pos_ch_$cleanVid")
            editor.remove("pos_yt_$cleanVid")
        }
        val uriKey = buildPlaybackPositionUriKey(mediaUri)
        if (uriKey.isNotBlank()) {
            editor.remove(uriKey)
        }
        editor.apply()
    }

    fun savePlaybackPosition(
        songId: String,
        positionSeconds: Int,
        durationSeconds: Int = 0,
        videoId: String = "",
        mediaUri: String = ""
    ) {
        if (positionSeconds <= 0 || isPlaybackNearCompletion(positionSeconds, durationSeconds)) {
            // Video ended or reached its very end -> clear stored position so reopening starts from 0:00
            clearPlaybackPosition(songId = songId, videoId = videoId, mediaUri = mediaUri)
            return
        }
        if (!_settings.value.rememberPlaybackPosition) return
        val editor = prefs.edit()
        if (songId.isNotBlank()) {
            editor.putInt("pos_$songId", positionSeconds)
        }
        val cleanVid = videoId.trim()
        if (cleanVid.isNotBlank()) {
            editor.putInt("pos_vid_$cleanVid", positionSeconds)
        }
        val uriKey = buildPlaybackPositionUriKey(mediaUri)
        if (uriKey.isNotBlank()) {
            editor.putInt(uriKey, positionSeconds)
        }
        editor.apply()
    }

    fun getPlaybackPosition(
        songId: String,
        durationSeconds: Int = 0,
        videoId: String = "",
        mediaUri: String = ""
    ): Int {
        if (!_settings.value.rememberPlaybackPosition) return 0
        val cleanVid = videoId.trim()
        val uriKey = buildPlaybackPositionUriKey(mediaUri)
        val fromId = if (songId.isNotBlank()) prefs.getInt("pos_$songId", 0) else 0
        val fromVid = if (cleanVid.isNotBlank()) prefs.getInt("pos_vid_$cleanVid", 0) else 0
        val fromUri = if (uriKey.isNotBlank()) prefs.getInt(uriKey, 0) else 0
        val saved = when {
            fromId > 0 -> fromId
            fromVid > 0 -> fromVid
            fromUri > 0 -> fromUri
            else -> 0
        }
        if (saved <= 0) return 0
        if (isPlaybackNearCompletion(saved, durationSeconds)) {
            clearPlaybackPosition(songId = songId, videoId = cleanVid, mediaUri = mediaUri)
            return 0
        }
        return saved
    }

    fun saveLastPlayedSession(
        song: Song,
        positionSeconds: Int,
        wasRunningBeforeExit: Boolean,
        commitImmediately: Boolean = false
    ) {
        val safePos = positionSeconds.coerceAtLeast(0)
        val obj = JSONObject().apply {
            put("id", song.id)
            put("title", song.title)
            put("arabicTitle", song.arabicTitle)
            put("category", song.category.name)
            put("durationSeconds", song.durationSeconds)
            put("durationFormatted", song.durationFormatted)
            put("viewsCount", song.viewsCount)
            put("publishDate", song.publishDate)
            put("releaseYear", song.releaseYear)
            put("youtubeVideoId", song.youtubeVideoId)
            put("thumbnailUrl", song.thumbnailUrl.orEmpty())
            put("channelAvatarUrl", song.channelAvatarUrl.orEmpty())
            put("channelId", song.channelId)
            put("channelHandle", song.channelHandle)
            put("composer", song.composer)
            put("sourcePlatform", song.sourcePlatform)
            put("externalUrl", song.externalUrl.orEmpty())
            put("localFilePath", song.localFilePath.orEmpty())
            put("isShort", song.isShort)
            put("isPortraitVideo", song.isPortraitVideo)
            put("widthPx", song.widthPx)
            put("heightPx", song.heightPx)
            put("mediaType", song.mediaType)
            put("isVideoAvailable", song.isVideoAvailable)
            put("positionSeconds", safePos)
            put("wasRunningBeforeExit", wasRunningBeforeExit)
            put("savedAtMs", System.currentTimeMillis())
        }
        val editor = prefs.edit().putString(KEY_LAST_PLAYED_SESSION, obj.toString())
        val effectiveUri = song.localFilePath?.takeIf { it.isNotBlank() }
            ?: song.externalUrl?.takeIf { it.isNotBlank() }
            ?: ""
        if (safePos > 0 && _settings.value.rememberPlaybackPosition &&
            !isPlaybackNearCompletion(safePos, song.durationSeconds)
        ) {
            if (song.id.isNotBlank()) {
                editor.putInt("pos_${song.id}", safePos)
            }
            val cleanVid = song.youtubeVideoId.trim()
            if (cleanVid.isNotBlank()) {
                editor.putInt("pos_vid_$cleanVid", safePos)
            }
            val uriKey = buildPlaybackPositionUriKey(effectiveUri)
            if (uriKey.isNotBlank()) {
                editor.putInt(uriKey, safePos)
            }
        }
        if (commitImmediately) {
            editor.commit()
        } else {
            editor.apply()
        }
    }

    fun loadLastPlayedSession(): LastPlayedSessionSnapshot? {
        val raw = prefs.getString(KEY_LAST_PLAYED_SESSION, null)?.trim().orEmpty()
        if (raw.isBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val id = obj.optString("id").trim()
            if (id.isBlank()) return@runCatching null
            val catName = obj.optString("category", SongCategory.ALL.name)
            val category = runCatching { SongCategory.valueOf(catName) }.getOrDefault(SongCategory.ALL)
            val song = Song(
                id = id,
                title = obj.optString("title"),
                arabicTitle = obj.optString("arabicTitle").ifBlank { obj.optString("title") },
                category = category,
                durationSeconds = obj.optInt("durationSeconds", 0).coerceAtLeast(0),
                durationFormatted = obj.optString("durationFormatted", "0:00"),
                viewsCount = obj.optString("viewsCount"),
                publishDate = obj.optString("publishDate"),
                releaseYear = obj.optString("releaseYear", "2025"),
                youtubeVideoId = obj.optString("youtubeVideoId"),
                thumbnailUrl = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                channelAvatarUrl = obj.optString("channelAvatarUrl").takeIf { it.isNotBlank() },
                channelId = obj.optString("channelId"),
                channelHandle = obj.optString("channelHandle"),
                composer = obj.optString("composer"),
                sourcePlatform = obj.optString("sourcePlatform"),
                externalUrl = obj.optString("externalUrl").takeIf { it.isNotBlank() },
                localFilePath = obj.optString("localFilePath").takeIf { it.isNotBlank() },
                isShort = obj.optBoolean("isShort", false),
                widthPx = obj.optInt("widthPx", 0),
                heightPx = obj.optInt("heightPx", 0),
                mediaType = obj.optString("mediaType", "VIDEO").ifBlank { "VIDEO" },
                isVideoAvailable = obj.optBoolean("isVideoAvailable", true)
            )
            LastPlayedSessionSnapshot(
                song = song,
                positionSeconds = obj.optInt("positionSeconds", 0).coerceAtLeast(0),
                wasRunningBeforeExit = obj.optBoolean("wasRunningBeforeExit", false),
                savedAtMs = obj.optLong("savedAtMs", 0L)
            )
        }.getOrNull()
    }

    fun saveUserSession(name: String, email: String) {
        prefs.edit()
            .putString(KEY_USER_NAME, name)
            .putString(KEY_USER_EMAIL, email)
            .putBoolean(KEY_USER_LOGGED_IN, true)
            .apply()
    }

    fun getSavedUserSession(): Pair<String, String>? {
        val isLogged = prefs.getBoolean(KEY_USER_LOGGED_IN, false)
        return if (isLogged) {
            val name = prefs.getString(KEY_USER_NAME, "مستخدم ✪Mr. Tubi") ?: "مستخدم ✪Mr. Tubi"
            val email = prefs.getString(KEY_USER_EMAIL, "") ?: ""
            Pair(name, email)
        } else null
    }

    fun clearUserSession() {
        prefs.edit().remove(KEY_USER_NAME).remove(KEY_USER_EMAIL).putBoolean(KEY_USER_LOGGED_IN, false).apply()
    }

    fun isWelcomeSeen(): Boolean = prefs.getBoolean(KEY_WELCOME_SEEN, false)

    fun setWelcomeSeen() {
        prefs.edit().putBoolean(KEY_WELCOME_SEEN, true).apply()
    }

    fun isLocalAccessPromptSeen(): Boolean = prefs.getBoolean(KEY_LOCAL_ACCESS_PROMPT_SEEN, false)

    fun setLocalAccessPromptSeen() {
        prefs.edit().putBoolean(KEY_LOCAL_ACCESS_PROMPT_SEEN, true).apply()
    }

    fun saveOfficialChannelId(channelId: String) {
        prefs.edit().putString(KEY_CHANNEL_ID, channelId).apply()
    }

    fun getOfficialChannelId(): String? = prefs.getString(KEY_CHANNEL_ID, null)

    fun setLastSyncTime(timeMillis: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC_TIME, timeMillis).apply()
    }

    fun getLastSyncTime(): Long = prefs.getLong(KEY_LAST_SYNC_TIME, 0L)

    fun normalizeBluetoothDeviceKey(address: String, fallbackName: String): String {
        val cleanAddr = address.trim().uppercase()
        if (cleanAddr.isNotBlank()) return "mac_$cleanAddr"
        val cleanName = fallbackName.trim().lowercase().replace(Regex("\\s+"), "_")
        return "name_${cleanName.ifBlank { "unknown" }}"
    }

    fun getBluetoothDeviceAlias(deviceKey: String, currentSystemName: String): String {
        val cleanSystem = currentSystemName.trim()
        val storedAlias = prefs.getString("bt_alias_$deviceKey", null)?.trim().orEmpty()
        val lastKnownSystem = prefs.getString("bt_alias_sys_$deviceKey", null)?.trim().orEmpty()
        if (storedAlias.isBlank()) return cleanSystem
        // If user updated the name in Android system Bluetooth settings after saving an in-app alias, prefer the new system name
        if (cleanSystem.isNotBlank() &&
            lastKnownSystem.isNotBlank() &&
            cleanSystem != lastKnownSystem &&
            cleanSystem != storedAlias
        ) {
            prefs.edit()
                .remove("bt_alias_$deviceKey")
                .putString("bt_alias_sys_$deviceKey", cleanSystem)
                .apply()
            return cleanSystem
        }
        return storedAlias
    }

    fun saveBluetoothDeviceAlias(deviceKey: String, customAlias: String, currentSystemName: String) {
        val cleanAlias = customAlias.trim()
        if (cleanAlias.isBlank()) return
        val editor = prefs.edit().putString("bt_alias_$deviceKey", cleanAlias)
        val cleanSystem = currentSystemName.trim()
        if (cleanSystem.isNotBlank()) {
            editor.putString("bt_alias_sys_$deviceKey", cleanSystem)
        }
        editor.apply()
    }

    fun getBluetoothConnectionCount(deviceKey: String): Int =
        prefs.getInt("bt_conn_count_$deviceKey", 0).coerceAtLeast(0)

    fun incrementBluetoothConnectionCount(deviceKey: String): Int {
        val next = getBluetoothConnectionCount(deviceKey) + 1
        prefs.edit().putInt("bt_conn_count_$deviceKey", next).apply()
        return next
    }

    fun markUsageHintSeen(hintId: String) {
        val cleanId = hintId.trim()
        if (cleanId.isEmpty()) return
        val current = _settings.value.seenUsageHints
        if (cleanId in current) return
        val updated = current + cleanId
        saveStringList(KEY_SEEN_USAGE_HINTS, updated.toList())
        _settings.value = _settings.value.copy(seenUsageHints = updated)
    }

    fun resetSeenUsageHints() {
        prefs.edit().remove(KEY_SEEN_USAGE_HINTS).apply()
        _settings.value = _settings.value.copy(seenUsageHints = emptySet())
    }

    fun updatePlayerGestureControlsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PLAYER_GESTURE_CONTROLS, enabled).apply()
        _settings.value = _settings.value.copy(playerGestureControlsEnabled = enabled)
    }

    fun updateKeepBottomBarVisible(keepVisible: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_BOTTOM_BAR_VISIBLE, keepVisible).apply()
        _settings.value = _settings.value.copy(keepBottomBarVisible = keepVisible)
    }

    fun updateBottomBarAutoRestoreSeconds(seconds: Int) {
        val normalized = AppSettings.normalizeBottomBarRestoreSeconds(seconds)
        prefs.edit().putInt(KEY_BOTTOM_BAR_AUTO_RESTORE_SECONDS, normalized).apply()
        _settings.value = _settings.value.copy(bottomBarAutoRestoreSeconds = normalized)
    }

    fun updatePlayerUpNextGridView(isGrid: Boolean) {
        prefs.edit().putBoolean(KEY_IS_PLAYER_UPNEXT_GRID_VIEW, isGrid).apply()
        _settings.value = _settings.value.copy(isPlayerUpNextGridView = isGrid)
    }

    fun updateOpenPortraitVideosInShorts(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OPEN_PORTRAIT_IN_SHORTS, enabled).apply()
        _settings.value = _settings.value.copy(openPortraitVideosInShorts = enabled)
    }

    fun updateOpenPortraitInShortsLocalFiles(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OPEN_PORTRAIT_SHORTS_LOCAL, enabled).apply()
        _settings.value = _settings.value.copy(openPortraitInShortsLocalFiles = enabled)
    }

    fun updateOpenPortraitInShortsHome(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OPEN_PORTRAIT_SHORTS_HOME, enabled).apply()
        _settings.value = _settings.value.copy(openPortraitInShortsHome = enabled)
    }

    fun updateOpenPortraitInShortsLibrary(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OPEN_PORTRAIT_SHORTS_LIBRARY, enabled).apply()
        _settings.value = _settings.value.copy(openPortraitInShortsLibrary = enabled)
    }

    fun updateChannelVideoLayoutMode(mode: ChannelVideoLayoutMode) {
        prefs.edit().putString(KEY_CHANNEL_VIDEO_LAYOUT_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(channelVideoLayoutMode = mode)
    }

    fun updateChannelVideoSortMode(mode: ChannelVideoSortMode) {
        prefs.edit().putString(KEY_CHANNEL_VIDEO_SORT_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(channelVideoSortMode = mode)
    }

    fun updateChannelPlaylistLayoutMode(mode: ChannelVideoLayoutMode) {
        prefs.edit().putString(KEY_CHANNEL_PLAYLIST_LAYOUT_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(channelPlaylistLayoutMode = mode)
    }

    fun updateChannelPlaylistSortMode(mode: ChannelVideoSortMode) {
        prefs.edit().putString(KEY_CHANNEL_PLAYLIST_SORT_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(channelPlaylistSortMode = mode)
    }

    fun updatePlaylistsLayoutMode(mode: ChannelVideoLayoutMode) {
        prefs.edit().putString(KEY_PLAYLISTS_LAYOUT_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(playlistsLayoutMode = mode)
    }

    fun updatePlaylistsSortMode(mode: ChannelVideoSortMode) {
        prefs.edit().putString(KEY_PLAYLISTS_SORT_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(playlistsSortMode = mode)
    }

    fun updateFavoritesGridView(isGrid: Boolean) {
        prefs.edit().putBoolean(KEY_IS_FAVORITES_GRID_VIEW, isGrid).apply()
        _settings.value = _settings.value.copy(isFavoritesGridView = isGrid)
    }

    fun updateFavoritesSortNewestFirst(newestFirst: Boolean) {
        prefs.edit().putBoolean(KEY_FAVORITES_SORT_NEWEST_FIRST, newestFirst).apply()
        _settings.value = _settings.value.copy(favoritesSortNewestFirst = newestFirst)
    }

    fun updateLibraryMediaFilterName(filterName: String) {
        val normalized = filterName.trim().ifBlank { "VIDEO_ONLY" }
        prefs.edit().putString(KEY_LIBRARY_MEDIA_FILTER_NAME, normalized).apply()
        _settings.value = _settings.value.copy(libraryMediaFilterName = normalized)
    }

    fun updateLibrarySortNewestFirst(newestFirst: Boolean) {
        prefs.edit().putBoolean(KEY_LIBRARY_SORT_NEWEST_FIRST, newestFirst).apply()
        _settings.value = _settings.value.copy(librarySortNewestFirst = newestFirst)
    }

    fun updateLibraryShowReels(showReels: Boolean) {
        prefs.edit().putBoolean(KEY_LIBRARY_SHOW_REELS, showReels).commit()
        _settings.value = _settings.value.copy(libraryShowReels = showReels)
    }

    fun updateHomeSortOption(option: SongSortOption) {
        prefs.edit().putString(KEY_HOME_SORT_OPTION, option.name).apply()
        _settings.value = _settings.value.copy(homeSortOption = option)
    }

    fun updateHomeShowShortClips(show: Boolean) {
        prefs.edit().putBoolean(KEY_HOME_SHOW_SHORT_CLIPS, show).apply()
        _settings.value = _settings.value.copy(homeShowShortClips = show)
    }

    fun updateSearchIsGridView(isGrid: Boolean) {
        prefs.edit().putBoolean(KEY_SEARCH_IS_GRID_VIEW, isGrid).apply()
        _settings.value = _settings.value.copy(searchIsGridView = isGrid)
    }

    fun updatePlayerCaptionsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PLAYER_CAPTIONS_ENABLED, enabled).commit()
        _settings.value = _settings.value.copy(playerCaptionsEnabled = enabled)
    }

    fun updatePreferredCaptionLanguageCode(langCode: String) {
        val clean = langCode.trim()
        prefs.edit().putString(KEY_PREFERRED_CAPTION_LANG, clean).commit()
        _settings.value = _settings.value.copy(preferredCaptionLanguageCode = clean)
    }

    fun updatePlayerLyricsExpanded(expanded: Boolean) {
        prefs.edit().putBoolean(KEY_PLAYER_LYRICS_EXPANDED, expanded).commit()
        _settings.value = _settings.value.copy(playerLyricsExpanded = expanded)
    }

    fun updatePlayerButtonLayout(config: com.example.model.PlayerButtonLayoutConfig) {
        val serialized = config.serialize()
        prefs.edit().putString(KEY_PLAYER_BUTTON_LAYOUT, serialized).commit()
        _settings.value = _settings.value.copy(playerButtonLayoutSerialized = serialized)
    }

    fun updatePipAutoEnterEnabled(enabled: Boolean) {
        // Picture-in-Picture is strictly manual-only (activated only via the player's PiP button)
        prefs.edit().putBoolean(KEY_PIP_AUTO_ENTER_ENABLED, false).commit()
        _settings.value = _settings.value.copy(pipAutoEnterEnabled = false)
    }

    fun updatePlayerSuggestionFilterKey(filterKey: String) {
        val clean = filterKey.trim().lowercase().ifBlank { "all" }
        prefs.edit().putString(KEY_PLAYER_SUGGESTION_FILTER_KEY, clean).commit()
        _settings.value = _settings.value.copy(playerSuggestionFilterKey = clean)
    }

    fun updateVideoFrameRatePreference(preference: com.example.model.VideoFrameRatePreference) {
        prefs.edit().putString(KEY_VIDEO_FRAME_RATE_PREFERENCE, preference.key).commit()
        com.example.data.cache.DevicePerformanceProfile.setVideoFrameRatePreference(preference)
        _settings.value = _settings.value.copy(videoFrameRatePreference = preference)
    }

    fun updateHighRefreshRateUiEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIGH_REFRESH_RATE_UI_ENABLED, enabled).commit()
        _settings.value = _settings.value.copy(highRefreshRateUiEnabled = enabled)
    }

    fun updateAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, enabled).commit()
        _settings.value = _settings.value.copy(appLockEnabled = enabled)
    }

    fun updateAppLockBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK_BIOMETRIC_ENABLED, enabled).commit()
        _settings.value = _settings.value.copy(appLockBiometricEnabled = enabled)
    }

    fun hasAppLockPin(): Boolean {
        return !prefs.getString(KEY_APP_LOCK_PIN_HASH, null).isNullOrBlank()
    }

    fun setAppLockPin(pin: String): Boolean {
        val clean = pin.trim()
        if (clean.length !in 4..8 || !clean.all { it.isDigit() }) return false
        val saltBytes = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        val saltB64 = android.util.Base64.encodeToString(saltBytes, android.util.Base64.NO_WRAP)
        val hash = hashAppLockPin(clean, saltB64)
        prefs.edit()
            .putString(KEY_APP_LOCK_PIN_SALT, saltB64)
            .putString(KEY_APP_LOCK_PIN_HASH, hash)
            .commit()
        return true
    }

    fun verifyAppLockPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_APP_LOCK_PIN_SALT, null) ?: return false
        val expected = prefs.getString(KEY_APP_LOCK_PIN_HASH, null) ?: return false
        return hashAppLockPin(pin.trim(), salt) == expected
    }

    private fun hashAppLockPin(pin: String, saltB64: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        digest.update(saltB64.toByteArray(Charsets.UTF_8))
        digest.update(":app_lock:".toByteArray(Charsets.UTF_8))
        digest.update(pin.toByteArray(Charsets.UTF_8))
        return android.util.Base64.encodeToString(digest.digest(), android.util.Base64.NO_WRAP)
    }

    fun updateSelectedHomeCategory(category: SongCategory) {
        prefs.edit().putString(KEY_SELECTED_HOME_CATEGORY, category.name).commit()
        _settings.value = _settings.value.copy(selectedHomeCategory = category)
    }

    fun updateDefaultHomeContent(
        content: DefaultHomeContent,
        customQuery: String = _settings.value.customHomeContentQuery
    ) {
        val cleanCustom = customQuery.trim()
        prefs.edit()
            .putString(KEY_DEFAULT_HOME_CONTENT, content.name)
            .putString(KEY_CUSTOM_HOME_CONTENT_QUERY, cleanCustom)
            .commit()
        _settings.value = _settings.value.copy(
            defaultHomeContent = content,
            customHomeContentQuery = cleanCustom
        )
    }

    fun updateSelectedLibraryTab(tabIndex: Int) {
        val clamped = tabIndex.coerceIn(0, 1)
        prefs.edit().putInt(KEY_SELECTED_LIBRARY_TAB, clamped).commit()
        _settings.value = _settings.value.copy(selectedLibraryTab = clamped)
    }

    fun updateLastSelectedTabName(tabName: String) {
        val clean = tabName.trim().ifBlank { "HOME" }
        prefs.edit().putString(KEY_LAST_SELECTED_TAB, clean).commit()
        _settings.value = _settings.value.copy(lastSelectedTabName = clean)
    }

    fun updateShortsAutoScrollEnabled(enabled: Boolean) {
        val nextRepeat = if (enabled) false else _settings.value.shortsRepeatSameVideoEnabled
        prefs.edit()
            .putBoolean(KEY_SHORTS_AUTO_SCROLL_ENABLED, enabled)
            .putBoolean(KEY_SHORTS_REPEAT_SAME_VIDEO_ENABLED, nextRepeat)
            .commit()
        _settings.value = _settings.value.copy(
            shortsAutoScrollEnabled = enabled,
            shortsRepeatSameVideoEnabled = nextRepeat
        )
    }

    fun updateShortsRepeatSameVideoEnabled(enabled: Boolean) {
        val nextAutoScroll = if (enabled) false else _settings.value.shortsAutoScrollEnabled
        prefs.edit()
            .putBoolean(KEY_SHORTS_REPEAT_SAME_VIDEO_ENABLED, enabled)
            .putBoolean(KEY_SHORTS_AUTO_SCROLL_ENABLED, nextAutoScroll)
            .commit()
        _settings.value = _settings.value.copy(
            shortsRepeatSameVideoEnabled = enabled,
            shortsAutoScrollEnabled = nextAutoScroll
        )
    }

    fun updateShortsMostReplayedEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHORTS_MOST_REPLAYED_ENABLED, enabled).commit()
        _settings.value = _settings.value.copy(shortsMostReplayedEnabled = enabled)
    }

    fun updateEqualizerSettings(
        enabled: Boolean,
        preset: EqualizerPreset,
        bandLevelsMb: List<Int>,
        bassBoostPercent: Int
    ) {
        val clampedBands = List(5) { idx ->
            (bandLevelsMb.getOrNull(idx) ?: 0).coerceIn(-1200, 1200)
        }
        val clampedBass = bassBoostPercent.coerceIn(0, 100)
        prefs.edit()
            .putBoolean(KEY_EQUALIZER_ENABLED, enabled)
            .putString(KEY_EQUALIZER_PRESET, preset.name)
            .putString(KEY_EQUALIZER_BANDS_MB, clampedBands.joinToString(","))
            .putInt(KEY_BASS_BOOST_PERCENT, clampedBass)
            .commit()
        _settings.value = _settings.value.copy(
            equalizerEnabled = enabled,
            equalizerPreset = preset,
            equalizerBandLevelsMb = clampedBands,
            bassBoostPercent = clampedBass
        )
    }

    fun updateVolumeBoostSettings(
        enabled: Boolean,
        boostPercent: Int,
        frequencyPercent: Int,
        scope: VolumeBoostScope
    ) {
        val clampedBoost = boostPercent.coerceIn(0, 100)
        val clampedFreq = frequencyPercent.coerceIn(-100, 100)
        prefs.edit()
            .putBoolean(KEY_VOLUME_BOOST_ENABLED, enabled)
            .putInt(KEY_VOLUME_BOOST_PERCENT, clampedBoost)
            .putInt(KEY_AUDIO_FREQUENCY_PERCENT, clampedFreq)
            .putString(KEY_VOLUME_BOOST_SCOPE, scope.name)
            .commit()
        _settings.value = _settings.value.copy(
            volumeBoostEnabled = enabled,
            volumeBoostPercent = clampedBoost,
            audioFrequencyPercent = clampedFreq,
            volumeBoostScope = scope
        )
    }

    fun loadSubscribedLocalFolders(): List<com.example.model.YouTubeChannelSummary> {
        val raw = prefs.getString(KEY_SUBSCRIBED_LOCAL_FOLDERS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("channelId").trim()
                    val title = obj.optString("title").trim()
                    if (id.isBlank() && title.isBlank()) continue
                    add(
                        com.example.model.YouTubeChannelSummary(
                            channelId = id,
                            title = title.ifBlank { id.removePrefix("local_folder_") },
                            handle = obj.optString("handle").ifBlank { title },
                            avatarUrl = obj.optString("avatarUrl").takeIf { it.isNotBlank() },
                            subscriberCountText = obj.optString("subscriberCountText")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveSubscribedLocalFolders(list: List<com.example.model.YouTubeChannelSummary>) {
        val arr = JSONArray()
        list.forEach { ch ->
            arr.put(
                JSONObject().apply {
                    put("channelId", ch.channelId)
                    put("title", ch.title)
                    put("handle", ch.handle)
                    put("avatarUrl", ch.avatarUrl.orEmpty())
                    put("subscriberCountText", ch.subscriberCountText)
                }
            )
        }
        prefs.edit().putString(KEY_SUBSCRIBED_LOCAL_FOLDERS, arr.toString()).apply()
    }
}
