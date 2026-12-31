package com.example.prayer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume

interface PrayerPlaybackBridge {
    fun captureCurrentPlaybackSnapshot(): SavedPrayerMediaSnapshot
    fun isCurrentlyPlayingExemptMedia(): Boolean
    fun getCurrentPlayerVolume(): Float
    fun setPlayerVolume(volume: Float)
    fun pauseCurrentPlaybackForPrayer()
    fun resumePlaybackFromPrayer(snapshot: SavedPrayerMediaSnapshot)
    fun launchKarbalaLiveStream(source: PrayerLiveStreamSource, audioOnly: Boolean)
    fun stopKarbalaLiveStreamIfNeeded()
    fun showToastMessage(message: String)
    suspend fun resolveRecordedDuaAudioUrl(track: PrayerDuaTrack): String? = null
    suspend fun resolveRecordedDuaAudioSources(track: PrayerDuaTrack): List<ResolvedDuaAudioSource> {
        val single = resolveRecordedDuaAudioUrl(track)?.takeIf { it.isNotBlank() } ?: return emptyList()
        return listOf(ResolvedDuaAudioSource(url = single))
    }
}

class PrayerFeatureCoordinator(
    context: Context,
    private val scope: CoroutineScope,
    private val bridge: PrayerPlaybackBridge
) {
    private val appContext = context.applicationContext
    val store = PrayerSettingsStore(appContext)
    val audioController = PrayerAudioAndAlarmController(appContext)
    val duaAudioManager = PrayerDuaAudioManager(
        context = appContext,
        scope = scope,
        streamUrlResolver = { track -> bridge.resolveRecordedDuaAudioUrl(track) },
        streamSourcesResolver = { track -> bridge.resolveRecordedDuaAudioSources(track) },
        onStatusMessage = { msg -> bridge.showToastMessage(msg) }
    )
    val duaLibraryState: StateFlow<PrayerDuaLibraryState>
        get() = duaAudioManager.libraryState

    private val _settings = MutableStateFlow(store.loadSettings())
    val settings: StateFlow<PrayerSettings> = _settings.asStateFlow()

    private val _schedule = MutableStateFlow(store.loadOrComputeSchedule(_settings.value))
    val schedule: StateFlow<DailyPrayerSchedule> = _schedule.asStateFlow()

    private val _nextPrayer = MutableStateFlow(
        PrayerTimesCalculator.resolveNextPrayer(_settings.value, _schedule.value)
    )
    val nextPrayer: StateFlow<NextPrayerInfo> = _nextPrayer.asStateFlow()

    private val _hijriDate = MutableStateFlow(
        PrayerTimesCalculator.calculateHijriDate(timeZoneId = _settings.value.timeZoneId)
    )
    val hijriDate: StateFlow<HijriDateInfo> = _hijriDate.asStateFlow()

    private val _todayOccasion = MutableStateFlow(
        resolveTodayOccasion(_settings.value, _hijriDate.value)
    )
    val todayOccasion: StateFlow<ReligiousOccasion?> = _todayOccasion.asStateFlow()

    private val _runtimeState = MutableStateFlow(PrayerRuntimeState())
    val runtimeState: StateFlow<PrayerRuntimeState> = _runtimeState.asStateFlow()

    private var tickerJob: Job? = null
    private var onlineSyncJob: Job? = null
    private var volumeFadeJob: Job? = null
    private var preMuteVolume: Float = 1f
    private var pendingDeferredPrayer: PrayerName? = null
    private var pendingDeferredPreview: Boolean = false

    init {
        PrayerAudioAndAlarmController.scheduleNextPrayerAlarms(
            appContext,
            _settings.value,
            _schedule.value
        )
        startTicker()
        if (!_schedule.value.isOnlineSynced) {
            syncOnlinePrayerTimingsAsync(showToastOnResult = false)
        }
    }

    fun refreshPrayerTimesNow() {
        syncOnlinePrayerTimingsAsync(showToastOnResult = true)
    }

    private fun syncOnlinePrayerTimingsAsync(showToastOnResult: Boolean = false) {
        onlineSyncJob?.cancel()
        val snapshotSettings = _settings.value
        onlineSyncJob = scope.launch {
            val result = withContext(Dispatchers.IO) {
                PrayerOnlineTimingsService.fetchOfficialTimings(appContext, snapshotSettings)
            }
            if (result != null) {
                // Only apply if city/method haven't changed while request was in flight
                val latest = _settings.value
                if (latest.cityName == snapshotSettings.cityName &&
                    latest.calculationMethod == snapshotSettings.calculationMethod &&
                    latest.timeZoneId == snapshotSettings.timeZoneId
                ) {
                    store.saveSyncedSchedule(result.schedule)
                    _schedule.value = result.schedule
                    _nextPrayer.value = PrayerTimesCalculator.resolveNextPrayer(latest, result.schedule)
                    if (result.hijriDate != null) {
                        _hijriDate.value = result.hijriDate
                        _todayOccasion.value = resolveTodayOccasion(latest, result.hijriDate)
                    }
                    PrayerAudioAndAlarmController.scheduleNextPrayerAlarms(appContext, latest, result.schedule)
                    if (showToastOnResult) {
                        bridge.showToastMessage("تم تحديث مواقيت الصلاة بدقة لمدينة ${latest.cityName}")
                    }
                }
            } else if (showToastOnResult) {
                val recomputed = store.loadOrComputeSchedule(_settings.value, forceRecompute = true)
                _schedule.value = recomputed
                _nextPrayer.value = PrayerTimesCalculator.resolveNextPrayer(_settings.value, recomputed)
                PrayerAudioAndAlarmController.scheduleNextPrayerAlarms(appContext, _settings.value, recomputed)
                bridge.showToastMessage("تم تحديث المواقيت بالحساب الفلكي المحلي لمدينة ${_settings.value.cityName}")
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                onTick()
            }
        }
    }

    private fun onTick() {
        val now = System.currentTimeMillis()
        val currentSettings = _settings.value
        val todayKey = PrayerTimesCalculator.formatDateKey(now, currentSettings.timeZoneId)

        if (_schedule.value.dateKey != todayKey) {
            val fresh = store.loadOrComputeSchedule(currentSettings, now, forceRecompute = true)
            _schedule.value = fresh
            val hijri = PrayerTimesCalculator.calculateHijriDate(now, currentSettings.timeZoneId)
            _hijriDate.value = hijri
            _todayOccasion.value = resolveTodayOccasion(currentSettings, hijri)
            PrayerAudioAndAlarmController.scheduleNextPrayerAlarms(appContext, currentSettings, fresh)
            syncOnlinePrayerTimingsAsync(showToastOnResult = false)
        }

        val currentSchedule = _schedule.value
        _nextPrayer.value = PrayerTimesCalculator.resolveNextPrayer(currentSettings, currentSchedule, now)

        val state = _runtimeState.value

        // 1. Handle active phone call deferral
        if (state.phase == PrayerOverlayPhase.DEFERRED_CALL_WAITING) {
            if (!audioController.isPhoneCallActive()) {
                val prayer = pendingDeferredPrayer ?: state.activePrayer ?: PrayerName.MAGHRIB
                val preview = pendingDeferredPreview
                pendingDeferredPrayer = null
                pendingDeferredPreview = false
                proceedAfterCallCheck(prayer, preview)
            }
            return
        }

        // 2. Handle active pause or Karbala live countdown
        if ((state.phase == PrayerOverlayPhase.PAUSED_COUNTDOWN ||
                state.phase == PrayerOverlayPhase.PLAYING_KARBALA_LIVE) &&
            !state.isManualResumeOnly &&
            state.remainingPauseSeconds > 0
        ) {
            val nextRemaining = (state.remainingPauseSeconds - 1).coerceAtLeast(0)
            _runtimeState.update { it.copy(remainingPauseSeconds = nextRemaining) }
            if (nextRemaining == 0) {
                onCountdownFinished()
            }
        }

        // 3. Handle 5-minute snooze timer expiry
        if (state.phase == PrayerOverlayPhase.IDLE &&
            state.snoozedPrayer != null &&
            state.snoozedUntilMillis > 0L &&
            now >= state.snoozedUntilMillis
        ) {
            val snoozed = state.snoozedPrayer
            _runtimeState.update { it.copy(snoozedPrayer = null, snoozedUntilMillis = 0L) }
            triggerPrayerEvent(snoozed, isPreview = false, skipDuplicateCheck = true)
            return
        }

        // 4. Automatic prayer time & pre-Adhan reminder checks
        if (!currentSettings.enabled) return

        for (prayer in PrayerName.entries) {
            if (!currentSettings.isPrayerEnabled(prayer)) continue
            val prayerTimeMs = currentSchedule.prayerTimesMillis[prayer] ?: continue

            // Pre-Adhan reminder (5 or 10 minutes before)
            if (currentSettings.preAdhanReminderMinutes > 0) {
                val preWindowStart = prayerTimeMs - currentSettings.preAdhanReminderMinutes * 60_000L
                if (now in preWindowStart until prayerTimeMs &&
                    !store.hasPreReminderShownFor(todayKey, prayer)
                ) {
                    store.markPreReminderShownFor(todayKey, prayer)
                    val formattedTime = PrayerTimesCalculator.formatTimeArabic(prayerTimeMs, currentSettings.timeZoneId)
                    val msg = "متبقي ${currentSettings.preAdhanReminderMinutes} دقائق على صلاة ${prayer.arabicName} ($formattedTime)"
                    _runtimeState.update { it.copy(preReminderBannerText = msg) }
                    bridge.showToastMessage(msg)
                    if (currentSettings.backgroundNotificationEnabled) {
                        PrayerAudioAndAlarmController.postPrayerNotification(
                            context = appContext,
                            title = "اقترب وقت صلاة ${prayer.arabicName}",
                            body = msg,
                            vibrate = currentSettings.vibrateOnPrayerAlert
                        )
                    }
                }
            }

            // Exact prayer time entry (within 2-minute trigger window, strictly once per prayer per day)
            val deltaMs = now - prayerTimeMs
            if (deltaMs in 0L..120_000L && !store.hasAlertTriggeredFor(todayKey, prayer)) {
                store.markAlertTriggeredFor(todayKey, prayer)
                if (_runtimeState.value.phase == PrayerOverlayPhase.IDLE) {
                    triggerPrayerEvent(prayer, isPreview = false, skipDuplicateCheck = true)
                }
                break
            }
        }
    }

    fun updateSettings(transform: (PrayerSettings) -> PrayerSettings) {
        val old = _settings.value
        val updated = transform(old)
        _settings.value = updated
        store.saveSettings(updated)

        val locationOrMethodChanged =
            old.cityName != updated.cityName ||
                old.latitude != updated.latitude ||
                old.longitude != updated.longitude ||
                old.timeZoneId != updated.timeZoneId ||
                old.calculationMethod != updated.calculationMethod

        val schedule = store.loadOrComputeSchedule(
            settings = updated,
            forceRecompute = locationOrMethodChanged
        )
        _schedule.value = schedule
        _nextPrayer.value = PrayerTimesCalculator.resolveNextPrayer(updated, schedule)
        val hijri = PrayerTimesCalculator.calculateHijriDate(timeZoneId = updated.timeZoneId)
        _hijriDate.value = hijri
        _todayOccasion.value = resolveTodayOccasion(updated, hijri)
        PrayerAudioAndAlarmController.scheduleNextPrayerAlarms(appContext, updated, schedule)
        if (locationOrMethodChanged) {
            syncOnlinePrayerTimingsAsync(showToastOnResult = false)
        }
    }

    fun selectCityPreset(city: PrayerCityPreset) {
        updateSettings {
            it.copy(
                autoDetectLocation = false,
                cityName = city.arabicName,
                countryName = city.countryArabic,
                latitude = city.latitude,
                longitude = city.longitude,
                timeZoneId = city.timeZoneId
            )
        }
        bridge.showToastMessage("تم تحديث مواقيت الصلاة لمدينة ${city.arabicName} وحفظها للعمل بدون إنترنت")
    }

    @SuppressLint("MissingPermission")
    fun detectCityFromDeviceLocation(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        val hasCoarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasFine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasCoarse && !hasFine) {
            onResult(false, "يرجى منح صلاحية الموقع لتحديد المدينة تلقائياً")
            return
        }

        scope.launch {
            val resolved = withContext(Dispatchers.IO) {
                runCatching {
                    val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                        ?: return@runCatching null
                    val providers = buildList {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            add(LocationManager.FUSED_PROVIDER)
                        }
                        add(LocationManager.NETWORK_PROVIDER)
                        add(LocationManager.GPS_PROVIDER)
                        add(LocationManager.PASSIVE_PROVIDER)
                    }
                    var best: Location? = null
                    for (provider in providers) {
                        val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
                        if (loc != null && (best == null || loc.time > best.time)) {
                            best = loc
                        }
                    }
                    val isStale = best == null || (System.currentTimeMillis() - best.time) > 15 * 60_000L
                    if (isStale && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val fresh = fetchCurrentLocationApi30(lm, providers)
                        if (fresh != null) {
                            best = fresh
                        }
                    }
                    best
                }.getOrNull()
            }

            if (resolved == null) {
                onResult(false, "تعذر الحصول على الموقع حالياً، يمكنك اختيار مدينتك يدوياً")
                return@launch
            }

            val nearest = PrayerCityCatalog.findNearestCity(resolved.latitude, resolved.longitude)
            val geocodedName = withContext(Dispatchers.IO) {
                resolveCityNameViaGeocoder(resolved.latitude, resolved.longitude)
            }
            val cityLabel = geocodedName?.first ?: nearest.arabicName
            val countryLabel = geocodedName?.second ?: nearest.countryArabic
            val tzId = TimeZone.getDefault().id.ifBlank { nearest.timeZoneId }

            updateSettings {
                it.copy(
                    autoDetectLocation = true,
                    cityName = cityLabel,
                    countryName = countryLabel,
                    latitude = resolved.latitude,
                    longitude = resolved.longitude,
                    timeZoneId = tzId
                )
            }
            val msg = "تم تحديد الموقع تلقائياً: $cityLabel وتحديث المواقيت"
            bridge.showToastMessage(msg)
            onResult(true, msg)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchCurrentLocationApi30(
        lm: LocationManager,
        providers: List<String>
    ): Location? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val enabledProvider = providers.firstOrNull { provider ->
            runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false)
        } ?: return null

        return withTimeoutOrNull(4500L) {
            suspendCancellableCoroutine { cont ->
                val cancellationSignal = android.os.CancellationSignal()
                cont.invokeOnCancellation { cancellationSignal.cancel() }
                runCatching {
                    lm.getCurrentLocation(
                        enabledProvider,
                        cancellationSignal,
                        appContext.mainExecutor
                    ) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveCityNameViaGeocoder(lat: Double, lng: Double): Pair<String, String>? {
        return runCatching {
            if (!Geocoder.isPresent()) return null
            val geocoder = Geocoder(appContext, Locale("ar"))
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(3500L) {
                    suspendCancellableCoroutine { cont ->
                        runCatching {
                            geocoder.getFromLocation(lat, lng, 1) { list ->
                                if (cont.isActive) cont.resume(list)
                            }
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
            } else {
                geocoder.getFromLocation(lat, lng, 1)
            }
            val first = addresses?.firstOrNull() ?: return null
            val locality = first.locality ?: first.subAdminArea ?: first.adminArea ?: return null
            val country = first.countryName ?: ""
            locality to country
        }.getOrNull()
    }

    fun triggerPreviewNow(playAdhanImmediately: Boolean = false) {
        val next = _nextPrayer.value.prayer
        triggerPrayerEvent(
            prayer = next,
            isPreview = true,
            skipDuplicateCheck = true,
            forcePlayAdhanInPreview = playAdhanImmediately
        )
    }

    fun triggerPrayerEvent(
        prayer: PrayerName,
        isPreview: Boolean = false,
        skipDuplicateCheck: Boolean = false,
        forcePlayAdhanInPreview: Boolean = false
    ) {
        val currentSettings = _settings.value
        val currentSchedule = _schedule.value

        if (!isPreview && !skipDuplicateCheck) {
            if (store.hasAlertTriggeredFor(currentSchedule.dateKey, prayer)) return
            store.markAlertTriggeredFor(currentSchedule.dateKey, prayer)
        }

        // Do NOT interrupt if already playing Adhan, Dua, or Karbala live stream (unless manual preview)
        if (!isPreview && bridge.isCurrentlyPlayingExemptMedia()) {
            Log.d(TAG, "Skipping prayer auto-pause because exempt religious media is already playing")
            return
        }

        val prayerTimeMs = currentSchedule.prayerTimesMillis[prayer] ?: System.currentTimeMillis()
        val formattedTime = PrayerTimesCalculator.formatTimeArabic(prayerTimeMs, currentSettings.timeZoneId)
        val snapshot = bridge.captureCurrentPlaybackSnapshot()
        val occasion = if (currentSettings.religiousOccasionsAlertEnabled) _todayOccasion.value else null

        // Check active phone call deferral
        if (currentSettings.deferAdhanDuringPhoneCall && audioController.isPhoneCallActive()) {
            pendingDeferredPrayer = prayer
            pendingDeferredPreview = isPreview
            _runtimeState.update {
                it.copy(
                    phase = PrayerOverlayPhase.DEFERRED_CALL_WAITING,
                    activePrayer = prayer,
                    activePrayerTimeFormatted = formattedTime,
                    isPreviewMode = isPreview,
                    savedSnapshot = snapshot,
                    preReminderBannerText = null,
                    activeOccasion = occasion
                )
            }
            bridge.showToastMessage("تم تأجيل الأذان لحين انتهاء المكالمة الجارية")
            return
        }

        // Smoothly fade out audio then pause media
        fadeOutAndPauseForPrayer(snapshot) {
            val action = when {
                isPreview && forcePlayAdhanInPreview -> PrayerEntryAction.PLAY_ADHAN_DIRECTLY
                isPreview -> PrayerEntryAction.SHOW_SUGGESTIONS
                else -> currentSettings.effectiveActionFor(prayer)
            }
            val pauseDuration = currentSettings.effectivePauseDurationFor(prayer)
            val pauseSeconds = if (pauseDuration == PrayerPauseDuration.MANUAL_RESUME) 0 else pauseDuration.minutes * 60

            _runtimeState.update {
                it.copy(
                    activePrayer = prayer,
                    activePrayerTimeFormatted = formattedTime,
                    isPreviewMode = isPreview,
                    savedSnapshot = snapshot,
                    remainingPauseSeconds = pauseSeconds,
                    isManualResumeOnly = pauseDuration == PrayerPauseDuration.MANUAL_RESUME,
                    preReminderBannerText = null,
                    activeOccasion = occasion
                )
            }

            when (action) {
                PrayerEntryAction.SHOW_SUGGESTIONS -> {
                    _runtimeState.update { it.copy(phase = PrayerOverlayPhase.SUGGESTION_PROMPT) }
                    if (currentSettings.vibrateOnPrayerAlert) {
                        PrayerAudioAndAlarmController.triggerGentleVibration(appContext)
                    }
                }
                PrayerEntryAction.PLAY_ADHAN_DIRECTLY -> {
                    choosePlayAdhan()
                }
                PrayerEntryAction.PLAY_KARBALA_DIRECTLY -> {
                    choosePlayKarbalaLive()
                }
                PrayerEntryAction.PAUSE_ONLY -> {
                    chooseKeepPaused()
                }
            }
        }
    }

    private fun proceedAfterCallCheck(prayer: PrayerName, isPreview: Boolean) {
        triggerPrayerEvent(prayer, isPreview = isPreview, skipDuplicateCheck = true)
    }

    private fun fadeOutAndPauseForPrayer(
        snapshot: SavedPrayerMediaSnapshot,
        onPaused: () -> Unit
    ) {
        volumeFadeJob?.cancel()
        preMuteVolume = bridge.getCurrentPlayerVolume().coerceIn(0.15f, 1f)
        if (!snapshot.wasPlayingVideoOrAudio) {
            bridge.pauseCurrentPlaybackForPrayer()
            onPaused()
            return
        }
        volumeFadeJob = scope.launch {
            val steps = 8
            for (i in 1..steps) {
                val fraction = 1f - (i.toFloat() / steps.toFloat())
                bridge.setPlayerVolume((preMuteVolume * fraction).coerceIn(0f, 1f))
                delay(140L)
            }
            bridge.pauseCurrentPlaybackForPrayer()
            if (_settings.value.dndMuteAppDuringPrayer) {
                bridge.setPlayerVolume(0f)
            } else {
                bridge.setPlayerVolume(preMuteVolume)
            }
            onPaused()
        }
    }

    private fun fadeInPlayerVolume() {
        volumeFadeJob?.cancel()
        val target = preMuteVolume.coerceIn(0.3f, 1f)
        volumeFadeJob = scope.launch {
            val steps = 10
            bridge.setPlayerVolume(0.1f)
            for (i in 1..steps) {
                val fraction = i.toFloat() / steps.toFloat()
                bridge.setPlayerVolume((0.1f + (target - 0.1f) * fraction).coerceIn(0.1f, 1f))
                delay(150L)
            }
            bridge.setPlayerVolume(target)
        }
    }

    fun choosePlayAdhan() {
        val currentSettings = _settings.value
        val prayer = _runtimeState.value.activePrayer ?: _nextPrayer.value.prayer
        duaAudioManager.stopPlayback()
        _runtimeState.update {
            it.copy(
                phase = PrayerOverlayPhase.PLAYING_ADHAN,
                isAdhanPlayingAudio = true,
                isPostAdhanDuaSpeaking = false
            )
        }
        audioController.playAdhan(currentSettings, prayer) {
            onAdhanFinished()
        }
    }

    private fun onAdhanFinished() {
        val currentSettings = _settings.value
        val state = _runtimeState.value
        if (state.phase != PrayerOverlayPhase.PLAYING_ADHAN) return

        _runtimeState.update { it.copy(isAdhanPlayingAudio = false) }

        if (currentSettings.postAdhanDuaEnabled) {
            _runtimeState.update {
                it.copy(
                    phase = PrayerOverlayPhase.POST_ADHAN_DUA,
                    isPostAdhanDuaSpeaking = currentSettings.postAdhanDuaAudioEnabled
                )
            }
            if (currentSettings.postAdhanDuaAudioEnabled) {
                val postAdhanTrack = PrayerSupplications.findTrackById(PrayerSupplications.POST_ADHAN_DUA_ID)
                val finishHandler = {
                    _runtimeState.update { it.copy(isPostAdhanDuaSpeaking = false) }
                    if (currentSettings.autoResumeAfterAdhanOrPause) {
                        resumeMediaAndCloseOverlay()
                    }
                }
                if (postAdhanTrack != null && duaAudioManager.isDownloaded(postAdhanTrack.id)) {
                    audioController.stopAllAudio()
                    duaAudioManager.playRecordedDua(postAdhanTrack, currentSettings, onCompleted = finishHandler)
                } else {
                    audioController.playPostAdhanDua(currentSettings, onCompleted = finishHandler)
                }
            }
        } else if (currentSettings.autoResumeAfterAdhanOrPause) {
            resumeMediaAndCloseOverlay()
        } else {
            chooseKeepPaused()
        }
    }

    fun choosePlayKarbalaLive(customSource: PrayerLiveStreamSource? = null) {
        val currentSettings = _settings.value
        val source = customSource ?: currentSettings.preferredLiveStream
        audioController.stopAllAudio()
        duaAudioManager.stopPlayback()
        // Restore player volume so Karbala live stream is audible
        bridge.setPlayerVolume(preMuteVolume.coerceIn(0.5f, 1f))

        val durationMin = currentSettings.liveStreamDurationMinutes
        val durationSec = if (durationMin <= 0) 0 else durationMin * 60
        _runtimeState.update {
            it.copy(
                phase = PrayerOverlayPhase.PLAYING_KARBALA_LIVE,
                isAdhanPlayingAudio = false,
                isKarbalaLiveActive = true,
                isManualResumeOnly = durationMin <= 0,
                remainingPauseSeconds = durationSec,
                karbalaLiveStatusMessage = "جاري تشغيل ${source.arabicName}" +
                    if (currentSettings.liveStreamAudioOnly) " (صوت فقط)" else " (فيديو مباشر)"
            )
        }
        bridge.launchKarbalaLiveStream(source, currentSettings.liveStreamAudioOnly)
    }

    fun chooseKeepPaused() {
        audioController.stopAllAudio()
        duaAudioManager.stopPlayback()
        val prayer = _runtimeState.value.activePrayer ?: _nextPrayer.value.prayer
        val pauseDuration = _settings.value.effectivePauseDurationFor(prayer)
        val pauseSeconds = if (pauseDuration == PrayerPauseDuration.MANUAL_RESUME) 0 else pauseDuration.minutes * 60
        _runtimeState.update {
            it.copy(
                phase = PrayerOverlayPhase.PAUSED_COUNTDOWN,
                isAdhanPlayingAudio = false,
                isPostAdhanDuaSpeaking = false,
                isManualResumeOnly = pauseDuration == PrayerPauseDuration.MANUAL_RESUME,
                remainingPauseSeconds = if (it.remainingPauseSeconds > 0) it.remainingPauseSeconds else pauseSeconds
            )
        }
    }

    fun playPostAdhanDuaAudioNow(customDuaText: String = PrayerSupplications.POST_ADHAN_DUA_TEXT) {
        val postAdhanTrack = if (customDuaText == PrayerSupplications.POST_ADHAN_DUA_TEXT) {
            PrayerSupplications.findTrackById(PrayerSupplications.POST_ADHAN_DUA_ID)
        } else {
            PrayerSupplications.RECORDED_DUAS.firstOrNull { it.duaText == customDuaText }
        }
        if (postAdhanTrack != null && duaAudioManager.isDownloaded(postAdhanTrack.id)) {
            audioController.stopAllAudio()
            _runtimeState.update { it.copy(isPostAdhanDuaSpeaking = true) }
            duaAudioManager.playRecordedDua(postAdhanTrack, _settings.value) {
                _runtimeState.update { it.copy(isPostAdhanDuaSpeaking = false) }
            }
            return
        }
        speakDuaTextOnly(duaId = postAdhanTrack?.id, duaText = customDuaText)
    }

    fun speakDuaTextOnly(duaId: String? = null, duaText: String) {
        duaAudioManager.stopPlayback()
        _runtimeState.update { it.copy(isPostAdhanDuaSpeaking = true) }
        if (duaId != null) {
            duaAudioManager.markTtsVoiceActive(duaId)
        }
        audioController.playPostAdhanDua(_settings.value, duaText) {
            _runtimeState.update { it.copy(isPostAdhanDuaSpeaking = false) }
            if (duaId != null && duaAudioManager.libraryState.value.playbackMode == DuaPlaybackMode.TTS_VOICE) {
                duaAudioManager.markTtsVoiceActive(null)
            }
        }
    }

    fun playRecordedDua(track: PrayerDuaTrack) {
        audioController.stopAllAudio()
        _runtimeState.update { it.copy(isPostAdhanDuaSpeaking = true) }
        duaAudioManager.playRecordedDua(track, _settings.value) {
            _runtimeState.update { it.copy(isPostAdhanDuaSpeaking = false) }
        }
    }

    fun toggleRecordedDuaPlayPause() {
        if (duaAudioManager.libraryState.value.playbackMode == DuaPlaybackMode.TTS_VOICE) {
            stopAllDuaAudio()
            return
        }
        duaAudioManager.togglePlayPause()
    }

    fun stopAllDuaAudio() {
        duaAudioManager.stopPlayback()
        audioController.stopAllAudio()
        _runtimeState.update { it.copy(isPostAdhanDuaSpeaking = false) }
    }

    fun downloadRecordedDua(track: PrayerDuaTrack) {
        duaAudioManager.downloadDua(track)
    }

    fun cancelDuaDownload(duaId: String) {
        duaAudioManager.cancelDownload(duaId)
    }

    fun deleteDownloadedDua(duaId: String) {
        duaAudioManager.deleteDownloadedDua(duaId)
    }

    fun snoozeFiveMinutes() {
        val prayer = _runtimeState.value.activePrayer ?: _nextPrayer.value.prayer
        val snapshot = _runtimeState.value.savedSnapshot
        audioController.stopAllAudio()
        duaAudioManager.stopPlayback()
        if (_runtimeState.value.isKarbalaLiveActive) {
            bridge.stopKarbalaLiveStreamIfNeeded()
        }
        val resumeAt = System.currentTimeMillis() + 5 * 60_000L
        _runtimeState.update {
            PrayerRuntimeState(
                phase = PrayerOverlayPhase.IDLE,
                snoozedPrayer = prayer,
                snoozedUntilMillis = resumeAt
            )
        }
        if (snapshot != null && (snapshot.wasPlayingVideoOrAudio || snapshot.wasPlayingShorts)) {
            bridge.resumePlaybackFromPrayer(snapshot)
            fadeInPlayerVolume()
        } else {
            bridge.setPlayerVolume(preMuteVolume)
        }
        bridge.showToastMessage("سيتم تذكيرك بصلاة ${prayer.arabicName} بعد 5 دقائق")
    }

    fun dismissCurrentPrayerOnly() {
        val prayer = _runtimeState.value.activePrayer
        if (prayer != null && !_runtimeState.value.isPreviewMode) {
            store.markAlertTriggeredFor(_schedule.value.dateKey, prayer)
        }
        resumeMediaAndCloseOverlay(showResumedToast = false)
    }

    fun resumeMediaAndCloseOverlay(showResumedToast: Boolean = true) {
        val current = _runtimeState.value
        val snapshot = current.savedSnapshot
        audioController.stopAllAudio()
        duaAudioManager.stopPlayback()
        if (current.isKarbalaLiveActive) {
            bridge.stopKarbalaLiveStreamIfNeeded()
        }
        _runtimeState.update {
            PrayerRuntimeState(phase = PrayerOverlayPhase.IDLE)
        }
        if (snapshot != null && (snapshot.wasPlayingVideoOrAudio || snapshot.wasPlayingShorts)) {
            bridge.resumePlaybackFromPrayer(snapshot)
            fadeInPlayerVolume()
            if (showResumedToast) {
                bridge.showToastMessage("تم استئناف التشغيل من نفس الموضع")
            }
        } else {
            bridge.setPlayerVolume(preMuteVolume)
        }
    }

    private fun onCountdownFinished() {
        if (_settings.value.autoResumeAfterAdhanOrPause) {
            resumeMediaAndCloseOverlay(showResumedToast = true)
        } else {
            _runtimeState.update { it.copy(isManualResumeOnly = true, remainingPauseSeconds = 0) }
        }
    }

    fun dismissPreReminderBanner() {
        _runtimeState.update { it.copy(preReminderBannerText = null) }
    }

    fun release() {
        tickerJob?.cancel()
        volumeFadeJob?.cancel()
        duaAudioManager.release()
        audioController.release()
    }

    private fun resolveTodayOccasion(
        settings: PrayerSettings,
        hijri: HijriDateInfo
    ): ReligiousOccasion? {
        if (!settings.religiousOccasionsAlertEnabled) return null
        val cal = Calendar.getInstance(
            runCatching { TimeZone.getTimeZone(settings.timeZoneId) }.getOrDefault(TimeZone.getDefault())
        )
        return PrayerTimesCalculator.detectReligiousOccasion(
            hijri = hijri,
            dayOfWeek = cal.get(Calendar.DAY_OF_WEEK),
            hourOfDay = cal.get(Calendar.HOUR_OF_DAY)
        )
    }

    companion object {
        private const val TAG = "PrayerCoordinator"
    }
}
