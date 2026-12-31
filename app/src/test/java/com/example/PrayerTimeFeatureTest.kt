package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.prayer.DuaPlaybackMode
import com.example.prayer.HijriDateInfo
import com.example.prayer.PerPrayerConfig
import com.example.prayer.PrayerCalculationMethod
import com.example.prayer.PrayerCityCatalog
import com.example.prayer.PrayerCityPreset
import com.example.prayer.PrayerDuaAudioManager
import com.example.prayer.PrayerDuaDownloadState
import com.example.prayer.PrayerDuaDownloadStatus
import com.example.prayer.PrayerDuaLibraryState
import com.example.prayer.PrayerEntryAction
import com.example.prayer.PrayerName
import com.example.prayer.PrayerOverlayBackground
import com.example.prayer.PrayerOverlayPhase
import com.example.prayer.PrayerPauseDuration
import com.example.prayer.PrayerRuntimeState
import com.example.prayer.PrayerSettings
import com.example.prayer.PrayerSettingsStore
import com.example.prayer.PrayerSupplications
import com.example.prayer.PrayerTimesCalculator
import com.example.prayer.SavedPrayerMediaSnapshot
import com.example.ui.components.PrayerRecordedDuasSection
import com.example.ui.components.PrayerSettingsSection
import com.example.ui.components.PrayerTimeOverlay
import com.example.ui.screens.PrayerCityPickerDialog
import com.example.ui.screens.PrayerTimesScreen
import com.example.ui.theme.RahmaRiadTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrayerTimeFeatureTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun calculator_producesValidOrderedOfflineTimesAndDiffersAcrossMethods() {
        val jafariSettings = PrayerSettings(
            cityName = "كربلاء المقدسة",
            latitude = 32.6160,
            longitude = 44.0249,
            timeZoneId = "Asia/Baghdad",
            calculationMethod = PrayerCalculationMethod.JAFARI
        )
        val ummSettings = jafariSettings.copy(calculationMethod = PrayerCalculationMethod.UMM_AL_QURA)

        val fixedDay = 1766275200000L // Dec 21, 2025 UTC
        val jafariSchedule = PrayerTimesCalculator.calculateDailySchedule(jafariSettings, fixedDay)
        val ummSchedule = PrayerTimesCalculator.calculateDailySchedule(ummSettings, fixedDay)

        val fajr = jafariSchedule.prayerTimesMillis[PrayerName.FAJR]!!
        val dhuhr = jafariSchedule.prayerTimesMillis[PrayerName.DHUHR]!!
        val asr = jafariSchedule.prayerTimesMillis[PrayerName.ASR]!!
        val maghrib = jafariSchedule.prayerTimesMillis[PrayerName.MAGHRIB]!!
        val isha = jafariSchedule.prayerTimesMillis[PrayerName.ISHA]!!

        assertTrue("Fajr must be before Sunrise", fajr < jafariSchedule.sunriseTimeMillis)
        assertTrue("Sunrise must be before Dhuhr", jafariSchedule.sunriseTimeMillis < dhuhr)
        assertTrue("Dhuhr must be before Asr", dhuhr < asr)
        assertTrue("Asr must be before Maghrib", asr < maghrib)
        assertTrue("Maghrib must be before Isha", maghrib < isha)

        // Jafari Maghrib uses 4° depression so it is later than Umm al-Qura sunset
        assertTrue(
            "Jafari Maghrib should be later than Umm al-Qura Maghrib",
            maghrib > ummSchedule.prayerTimesMillis[PrayerName.MAGHRIB]!!
        )
    }

    @Test
    fun calculator_qiblaBearingHijriDateAndReligiousOccasionsWorkAccurately() {
        // Karbala to Makkah is roughly South-Southwest (~199°)
        val karbalaBearing = PrayerTimesCalculator.calculateQiblaBearing(32.6160, 44.0249)
        assertTrue("Karbala Qibla bearing expected ~195-205°, got $karbalaBearing", karbalaBearing in 192f..208f)

        // London to Makkah is roughly Southeast (~119°)
        val londonBearing = PrayerTimesCalculator.calculateQiblaBearing(51.5072, -0.1276)
        assertTrue("London Qibla bearing expected ~115-125°, got $londonBearing", londonBearing in 114f..125f)

        val karbalaDist = PrayerTimesCalculator.calculateDistanceToMakkahKm(32.6160, 44.0249)
        assertTrue("Karbala distance to Makkah expected ~1250-1350 km, got $karbalaDist", karbalaDist in 1200..1400)

        val hijri = PrayerTimesCalculator.calculateHijriDate(1766275200000L, "Asia/Baghdad")
        assertTrue("Hijri year should be >= 1445", hijri.year >= 1445)
        assertTrue("Hijri month name should not be blank", hijri.monthArabicName.isNotBlank())

        val ashura = PrayerTimesCalculator.detectReligiousOccasion(
            HijriDateInfo(10, 1, 1447, "محرم", "الأحد"),
            dayOfWeek = Calendar.SUNDAY,
            hourOfDay = 10
        )
        assertNotNull(ashura)
        assertEquals("muharram_ashura", ashura!!.id)

        val ghadir = PrayerTimesCalculator.detectReligiousOccasion(
            HijriDateInfo(18, 12, 1447, "ذو الحجة", "الأربعاء"),
            dayOfWeek = Calendar.WEDNESDAY,
            hourOfDay = 10
        )
        assertNotNull(ghadir)
        assertEquals("eid_ghadir", ghadir!!.id)
    }

    @Test
    fun calculator_exemptReligiousMediaDetectionProtectsAdhanDuaAndKarbalaLive() {
        assertTrue(PrayerTimesCalculator.isExemptReligiousMedia("أذان المغرب من كربلاء"))
        assertTrue(PrayerTimesCalculator.isExemptReligiousMedia("دعاء كميل بصوت باسم الكربلائي"))
        assertTrue(PrayerTimesCalculator.isExemptReligiousMedia("البث المباشر من كربلاء - العتبة الحسينية"))
        assertTrue(PrayerTimesCalculator.isExemptReligiousMedia("أي عنوان", isPrayerLiveActive = true))
        assertFalse(PrayerTimesCalculator.isExemptReligiousMedia("أغنية رحمة رياض الجديدة 2026", "Rahma Riad"))
    }

    @Test
    fun settingsStore_persistsPerPrayerOverridesOfflineCacheAndDeduplicatesAlerts() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PrayerSettingsStore(context)
        store.clearTodayTriggeredAlertsForTesting()

        val customSettings = PrayerSettings(
            enabled = true,
            cityName = "بغداد",
            countryName = "العراق",
            latitude = 33.3152,
            longitude = 44.3661,
            timeZoneId = "Asia/Baghdad",
            calculationMethod = PrayerCalculationMethod.MWL,
            preAdhanReminderMinutes = 10,
            defaultEntryAction = PrayerEntryAction.PLAY_ADHAN_DIRECTLY,
            defaultPauseDuration = PrayerPauseDuration.MIN_20,
            perPrayerConfigs = PrayerName.entries.associateWith { p ->
                if (p == PrayerName.FAJR) {
                    PerPrayerConfig(
                        enabled = false,
                        customAction = PrayerEntryAction.PAUSE_ONLY,
                        customPauseDuration = PrayerPauseDuration.MIN_30
                    )
                } else {
                    PerPrayerConfig()
                }
            },
            overrideSilentMode = true,
            liveStreamAudioOnly = true,
            overlayBackground = PrayerOverlayBackground.CALM_COLOR,
            dimScreenDuringAdhan = true,
            deferAdhanDuringPhoneCall = true
        )

        store.saveSettings(customSettings)
        val reloaded = store.loadSettings()

        assertEquals("بغداد", reloaded.cityName)
        assertEquals(PrayerCalculationMethod.MWL, reloaded.calculationMethod)
        assertEquals(10, reloaded.preAdhanReminderMinutes)
        assertEquals(PrayerEntryAction.PLAY_ADHAN_DIRECTLY, reloaded.defaultEntryAction)
        assertEquals(PrayerPauseDuration.MIN_20, reloaded.defaultPauseDuration)
        assertFalse(reloaded.isPrayerEnabled(PrayerName.FAJR))
        assertEquals(PrayerEntryAction.PAUSE_ONLY, reloaded.effectiveActionFor(PrayerName.FAJR))
        assertEquals(PrayerPauseDuration.MIN_30, reloaded.effectivePauseDurationFor(PrayerName.FAJR))
        assertTrue(reloaded.overrideSilentMode)
        assertTrue(reloaded.liveStreamAudioOnly)
        assertEquals(PrayerOverlayBackground.CALM_COLOR, reloaded.overlayBackground)
        assertTrue(reloaded.dimScreenDuringAdhan)

        // Offline schedule cache recalculates when city changes
        val baghdadSchedule = store.loadOrComputeSchedule(reloaded)
        assertEquals("بغداد", baghdadSchedule.cityName)
        val london = PrayerCityCatalog.cities.first { it.id == "london" }
        val londonSchedule = store.loadOrComputeSchedule(
            reloaded.copy(
                cityName = london.arabicName,
                latitude = london.latitude,
                longitude = london.longitude,
                timeZoneId = london.timeZoneId
            )
        )
        assertEquals("لندن", londonSchedule.cityName)
        assertNotEquals(
            baghdadSchedule.prayerTimesMillis[PrayerName.MAGHRIB],
            londonSchedule.prayerTimesMillis[PrayerName.MAGHRIB]
        )

        // Alert deduplication across restarts
        assertFalse(store.hasAlertTriggeredFor("2026-12-21", PrayerName.MAGHRIB))
        store.markAlertTriggeredFor("2026-12-21", PrayerName.MAGHRIB)
        assertTrue(store.hasAlertTriggeredFor("2026-12-21", PrayerName.MAGHRIB))
        assertFalse(store.hasAlertTriggeredFor("2026-12-21", PrayerName.ISHA))
    }

    @Test
    fun prayerTimeOverlay_displaysThreeChoicesCountdownAndActions() {
        var karbalaClicked = false
        var adhanClicked = false
        var keepPausedClicked = false
        var snoozeClicked = false
        var dismissClicked = false
        var resumeClicked = false

        val state = PrayerRuntimeState(
            phase = PrayerOverlayPhase.PAUSED_COUNTDOWN,
            activePrayer = PrayerName.MAGHRIB,
            activePrayerTimeFormatted = "05:32 م",
            remainingPauseSeconds = 895,
            savedSnapshot = SavedPrayerMediaSnapshot(
                songId = "s1",
                songTitle = "فيديو تجريبي",
                positionSeconds = 120,
                wasPlayingVideoOrAudio = true
            )
        )

        composeRule.setContent {
            RahmaRiadTheme {
                PrayerTimeOverlay(
                    runtimeState = state,
                    settings = PrayerSettings(overlayBackground = PrayerOverlayBackground.CALM_COLOR),
                    onPlayKarbalaLive = { karbalaClicked = true },
                    onPlayAdhan = { adhanClicked = true },
                    onKeepPaused = { keepPausedClicked = true },
                    onSnoozeFiveMinutes = { snoozeClicked = true },
                    onDismissThisPrayerOnly = { dismissClicked = true },
                    onResumeNow = { resumeClicked = true },
                    onPlayPostAdhanDuaAudio = {}
                )
            }
        }

        composeRule.onNodeWithTag("prayer_overlay_title").assertIsDisplayed()
        composeRule.onNodeWithTag("prayer_countdown_timer").assertIsDisplayed()
        composeRule.onNodeWithTag("prayer_resume_now_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("prayer_option_karbala_live").performScrollTo().performClick()
        composeRule.onNodeWithTag("prayer_option_play_adhan").performScrollTo().performClick()
        composeRule.onNodeWithTag("prayer_option_keep_paused").performScrollTo().performClick()
        composeRule.onNodeWithTag("prayer_snooze_5min_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("prayer_dismiss_this_only_button").performScrollTo().performClick()

        assertTrue(resumeClicked)
        assertTrue(karbalaClicked)
        assertTrue(adhanClicked)
        assertTrue(keepPausedClicked)
        assertTrue(snoozeClicked)
        assertTrue(dismissClicked)
    }

    @Test
    fun prayerTimesScreen_andPrayerSettingsSection_renderAndHandleInteractions() {
        val settings = PrayerSettings()
        val schedule = PrayerTimesCalculator.calculateDailySchedule(settings)
        val next = PrayerTimesCalculator.resolveNextPrayer(settings, schedule)
        val hijri = PrayerTimesCalculator.calculateHijriDate()
        var testClicked = false

        composeRule.setContent {
            RahmaRiadTheme {
                PrayerTimesScreen(
                    settings = settings,
                    schedule = schedule,
                    nextPrayer = next,
                    hijriDate = hijri,
                    todayOccasion = null,
                    onSelectCity = {},
                    onDetectLocation = {},
                    onTogglePrayerEnabled = { _, _ -> },
                    onTestPrayerOverlayNow = { testClicked = true },
                    onPlayOccasionLive = {},
                    onSpeakDuaAudio = {},
                    onOpenPrayerSettings = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("prayer_times_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("prayer_hijri_date").assertIsDisplayed()
        composeRule.onNodeWithTag("prayer_next_name").assertIsDisplayed()
        composeRule.onNodeWithTag("prayer_screen_test_now_button").performClick()
        assertTrue(testClicked)
    }

    @Test
    fun prayerSettingsSection_togglesMasterSwitchAndTriggersPreview() {
        var currentSettings = PrayerSettings(enabled = true)
        var previewClicked = false

        composeRule.setContent {
            RahmaRiadTheme {
                PrayerSettingsSection(
                    settings = currentSettings,
                    onUpdateSettings = { transform -> currentSettings = transform(currentSettings) },
                    onSelectCity = {},
                    onDetectLocation = {},
                    onTestPreviewNow = { previewClicked = true },
                    onTestAdhanAudioNow = {},
                    onOpenPrayerTimesScreen = {}
                )
            }
        }

        composeRule.onNodeWithTag("prayer_master_toggle").performClick()
        assertFalse(currentSettings.enabled)

        composeRule.onNodeWithTag("prayer_settings_test_now_button").performClick()
        assertTrue(previewClicked)
    }

    @Test
    fun iraqCatalog_containsAll18GovernoratesWithAccurateAstronomicalTimes() {
        val iraq = PrayerCityCatalog.iraqGovernorates
        assertEquals("Iraq must have all 18 official governorates", 18, iraq.size)
        assertEquals(18, iraq.map { it.id }.toSet().size)
        assertTrue(iraq.all { it.timeZoneId == "Asia/Baghdad" })

        val expectedIds = setOf(
            "baghdad", "karbala", "najaf", "basra", "mosul", "erbil",
            "sulaymaniyah", "duhok", "kirkuk", "anbar", "hilla", "diyala",
            "wasit", "maysan", "nasiriyah", "samawa", "qadisiyyah", "saladin"
        )
        assertEquals(expectedIds, iraq.map { it.id }.toSet())

        // Verify equinox (March 21, 2026) and winter solstice (Dec 21, 2025) for all 18 governorates
        val equinoxCal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Baghdad")).apply {
            set(2026, Calendar.MARCH, 21, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val testDays = listOf(equinoxCal.timeInMillis, 1766275200000L)

        for (dayMs in testDays) {
            val dhuhrByGov = mutableMapOf<String, Long>()
            for (gov in iraq) {
                val settings = PrayerSettings(
                    cityName = gov.arabicName,
                    countryName = gov.countryArabic,
                    latitude = gov.latitude,
                    longitude = gov.longitude,
                    timeZoneId = gov.timeZoneId,
                    calculationMethod = PrayerCalculationMethod.JAFARI
                )
                val schedule = PrayerTimesCalculator.calculateDailySchedule(settings, dayMs)
                val fajr = schedule.prayerTimesMillis[PrayerName.FAJR]!!
                val dhuhr = schedule.prayerTimesMillis[PrayerName.DHUHR]!!
                val asr = schedule.prayerTimesMillis[PrayerName.ASR]!!
                val maghrib = schedule.prayerTimesMillis[PrayerName.MAGHRIB]!!
                val isha = schedule.prayerTimesMillis[PrayerName.ISHA]!!

                assertTrue("${gov.id}: Fajr < Sunrise", fajr < schedule.sunriseTimeMillis)
                assertTrue("${gov.id}: Sunrise < Dhuhr", schedule.sunriseTimeMillis < dhuhr)
                assertTrue("${gov.id}: Dhuhr < Asr", dhuhr < asr)
                assertTrue("${gov.id}: Asr < Maghrib", asr < maghrib)
                assertTrue("${gov.id}: Maghrib < Isha", maghrib < isha)
                dhuhrByGov[gov.id] = dhuhr
            }

            // East-to-West solar noon ordering across Iraq: Basra (East) < Baghdad < Anbar < Duhok (West)
            val basraDhuhr = dhuhrByGov["basra"]!!
            val baghdadDhuhr = dhuhrByGov["baghdad"]!!
            val anbarDhuhr = dhuhrByGov["anbar"]!!
            val duhokDhuhr = dhuhrByGov["duhok"]!!

            assertTrue("Basra Dhuhr must be earlier than Baghdad Dhuhr", basraDhuhr < baghdadDhuhr)
            assertTrue("Baghdad Dhuhr must be earlier than Anbar Dhuhr", baghdadDhuhr < anbarDhuhr)
            assertTrue("Anbar Dhuhr must be earlier than Duhok Dhuhr", anbarDhuhr < duhokDhuhr)

            val basraBaghdadDiffMin = (baghdadDhuhr - basraDhuhr) / 60_000L
            assertTrue(
                "Basra-Baghdad solar offset expected ~12-16 min, got $basraBaghdadDiffMin",
                basraBaghdadDiffMin in 12L..16L
            )
        }
    }

    @Test
    fun cityPickerDialog_groupsCountriesCollapsedByDefaultAndExpandsIraq18Governorates() {
        var selectedCity: PrayerCityPreset? = null

        composeRule.setContent {
            RahmaRiadTheme {
                PrayerCityPickerDialog(
                    selectedCityName = "كربلاء المقدسة",
                    onSelectCity = { selectedCity = it },
                    onDismiss = {}
                )
            }
        }

        // Country headers are visible while inner cities start folded/collapsed
        composeRule.onNodeWithTag("prayer_country_header_iq").assertIsDisplayed()
        composeRule.onNodeWithTag("prayer_country_header_sa").assertIsDisplayed()
        composeRule.onNodeWithTag("prayer_city_item_sulaymaniyah").assertDoesNotExist()
        composeRule.onNodeWithTag("prayer_city_item_makkah").assertDoesNotExist()

        // Tap Iraq header to unfold its 18 governorates
        composeRule.onNodeWithTag("prayer_country_header_iq").performClick()
        composeRule.onNodeWithTag("prayer_city_item_baghdad").assertIsDisplayed()
        composeRule.onNodeWithTag("prayer_city_item_sulaymaniyah").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("prayer_city_item_sulaymaniyah").performClick()

        assertEquals("sulaymaniyah", selectedCity?.id)
        assertEquals("العراق", selectedCity?.countryArabic)
    }

    @Test
    fun recordedDuas_managerDetectsOfflineDownloadsAndSectionHandlesPlayDownloadDelete() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = PrayerDuaAudioManager(
            context = context,
            scope = scope,
            streamUrlResolver = { null }
        )

        val postAdhanId = PrayerSupplications.POST_ADHAN_DUA_ID
        val localFile = manager.getLocalFile(postAdhanId)
        localFile.delete()
        manager.refreshDownloadedStates()
        assertFalse(manager.isDownloaded(postAdhanId))

        // Simulate a downloaded offline audio file (>= 4 KB)
        localFile.writeBytes(ByteArray(8192) { 0x42 })
        manager.refreshDownloadedStates()
        assertTrue(manager.isDownloaded(postAdhanId))
        assertEquals(1, manager.libraryState.value.downloadedCount)

        var playedId: String? = null
        var downloadedId: String? = null
        var deletedId: String? = null
        var ttsId: String? = null

        val uiState = PrayerDuaLibraryState(
            downloads = mapOf(
                postAdhanId to PrayerDuaDownloadState(
                    duaId = postAdhanId,
                    status = PrayerDuaDownloadStatus.DOWNLOADED,
                    progress = 1f,
                    fileSizeBytes = 2_400_000L,
                    localFilePath = localFile.absolutePath
                )
            ),
            activeDuaId = postAdhanId,
            isPlaying = true,
            playbackMode = DuaPlaybackMode.RECORDED_OFFLINE
        )

        composeRule.setContent {
            RahmaRiadTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    PrayerRecordedDuasSection(
                        duaLibraryState = uiState,
                        onPlayRecordedDua = { playedId = it.id },
                        onTogglePlayPause = {},
                        onStopAudio = {},
                        onDownloadDua = { downloadedId = it.id },
                        onCancelDownload = {},
                        onDeleteDownloadedDua = { deletedId = it },
                        onSpeakDuaText = { id, _ -> ttsId = id }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("prayer_recorded_duas_section").assertIsDisplayed()
        composeRule.onNodeWithTag("prayer_dua_now_playing_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("dua_play_recorded_$postAdhanId").performScrollTo().performClick()
        composeRule.onNodeWithTag("dua_delete_$postAdhanId").performScrollTo().performClick()
        composeRule.onNodeWithTag("dua_tts_$postAdhanId").performScrollTo().performClick()
        composeRule.onNodeWithTag("dua_download_dua_faraj").performScrollTo().performClick()

        assertEquals(postAdhanId, playedId)
        assertEquals(postAdhanId, deletedId)
        assertEquals(postAdhanId, ttsId)
        assertEquals("dua_faraj", downloadedId)

        // Cleanup via manager delete
        manager.deleteDownloadedDua(postAdhanId)
        assertFalse(manager.isDownloaded(postAdhanId))
        manager.release()
    }

    @Test
    fun backgroundAdhanToggle_persistsInStore_andTogglesInPrayerTimesScreen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PrayerSettingsStore(context)
        val saved = PrayerSettings(backgroundAdhanEnabled = false)
        store.saveSettings(saved)
        assertFalse(store.loadSettings().backgroundAdhanEnabled)

        store.saveSettings(saved.copy(backgroundAdhanEnabled = true))
        assertTrue(store.loadSettings().backgroundAdhanEnabled)

        var bgAdhanEnabled = true
        var refreshClicked = false
        val settings = PrayerSettings(backgroundAdhanEnabled = bgAdhanEnabled)
        val schedule = PrayerTimesCalculator.calculateDailySchedule(settings)
        val next = PrayerTimesCalculator.resolveNextPrayer(settings, schedule)
        val hijri = PrayerTimesCalculator.calculateHijriDate(timeZoneId = settings.timeZoneId)

        composeRule.setContent {
            RahmaRiadTheme {
                PrayerTimesScreen(
                    settings = settings,
                    schedule = schedule,
                    nextPrayer = next,
                    hijriDate = hijri,
                    todayOccasion = null,
                    onSelectCity = {},
                    onDetectLocation = {},
                    onTogglePrayerEnabled = { _, _ -> },
                    onTestPrayerOverlayNow = {},
                    onPlayOccasionLive = {},
                    onSpeakDuaAudio = {},
                    onOpenPrayerSettings = {},
                    onBack = {},
                    onToggleBackgroundAdhan = { bgAdhanEnabled = it },
                    onRefreshPrayerTimes = { refreshClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("prayer_times_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("prayer_background_adhan_toggle"))
        composeRule.onNodeWithTag("prayer_background_adhan_toggle")
            .assertIsDisplayed()
            .performClick()
        assertFalse(bgAdhanEnabled)

        composeRule.onNodeWithTag("prayer_times_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("prayer_sync_times_button"))
        composeRule.onNodeWithTag("prayer_sync_times_button")
            .assertIsDisplayed()
            .performClick()
        assertTrue(refreshClicked)
    }

    @Test
    fun onlineTimingsParser_parsesOfficialAladhanResponseAccurately() {
        val sampleJson = """
            {
              "code": 200,
              "data": {
                "timings": {
                  "Fajr": "04:52 (+03)",
                  "Sunrise": "06:18 (+03)",
                  "Dhuhr": "12:11 (+03)",
                  "Asr": "15:28 (+03)",
                  "Maghrib": "18:19 (+03)",
                  "Isha": "19:21 (+03)"
                },
                "date": {
                  "hijri": {
                    "day": "15",
                    "year": "1447",
                    "month": { "number": 8, "ar": "شعبان" },
                    "weekday": { "ar": "الأحد" }
                  }
                }
              }
            }
        """.trimIndent()
        val settings = PrayerSettings(
            cityName = "كربلاء المقدسة",
            latitude = 32.6160,
            longitude = 44.0249,
            timeZoneId = "Asia/Baghdad",
            calculationMethod = PrayerCalculationMethod.JAFARI
        )
        val parsed = com.example.prayer.PrayerOnlineTimingsService.parseAladhanTimingsJson(
            rawJson = sampleJson,
            settings = settings,
            dayMillis = 1770000000000L
        )
        assertTrue(parsed != null)
        assertTrue(parsed!!.schedule.isOnlineSynced)
        val fajr = parsed.schedule.prayerTimesMillis[PrayerName.FAJR]!!
        val dhuhr = parsed.schedule.prayerTimesMillis[PrayerName.DHUHR]!!
        val maghrib = parsed.schedule.prayerTimesMillis[PrayerName.MAGHRIB]!!
        val isha = parsed.schedule.prayerTimesMillis[PrayerName.ISHA]!!
        assertTrue(fajr < dhuhr && dhuhr < maghrib && maghrib < isha)
        assertEquals(15, parsed.hijriDate?.day)
        assertEquals("شعبان", parsed.hijriDate?.monthArabicName)
    }

    @Test
    fun duaAudioManager_fallsBackAcrossCandidatesAndSendsCustomHeaders() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val receivedUserAgents = java.util.Collections.synchronizedList(mutableListOf<String>())
        val server = java.net.ServerSocket(0)
        val port = server.localPort
        val validAudioBytes = ByteArray(12_000) { idx -> (idx % 200 + 32).toByte() }

        val serverThread = Thread {
            repeat(3) {
                runCatching {
                    server.accept().use { sock ->
                        val reader = sock.getInputStream().bufferedReader()
                        val requestLine = reader.readLine().orEmpty()
                        var ua = ""
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("User-Agent:", ignoreCase = true)) {
                                ua = line.substringAfter(":").trim()
                            }
                        }
                        receivedUserAgents.add(ua)
                        val out = sock.getOutputStream()
                        if (requestLine.contains("/bad")) {
                            val html = "<!DOCTYPE html><html><body>Forbidden</body></html>".toByteArray()
                            out.write(
                                "HTTP/1.1 403 Forbidden\r\nContent-Type: text/html\r\nContent-Length: ${html.size}\r\nConnection: close\r\n\r\n".toByteArray()
                            )
                            out.write(html)
                        } else {
                            out.write(
                                "HTTP/1.1 200 OK\r\nContent-Type: audio/mp4\r\nContent-Length: ${validAudioBytes.size}\r\nConnection: close\r\n\r\n".toByteArray()
                            )
                            out.write(validAudioBytes)
                        }
                        out.flush()
                    }
                }
            }
        }
        serverThread.isDaemon = true
        serverThread.start()

        try {
            val testTrack = PrayerSupplications.RECORDED_DUAS.first()
            val manager = PrayerDuaAudioManager(
                context = context,
                scope = scope,
                streamSourcesResolver = {
                    listOf(
                        com.example.prayer.ResolvedDuaAudioSource(
                            url = "http://127.0.0.1:$port/bad",
                            headers = mapOf("User-Agent" to "BadClient/1.0")
                        ),
                        com.example.prayer.ResolvedDuaAudioSource(
                            url = "http://127.0.0.1:$port/good.m4a",
                            headers = mapOf("User-Agent" to "AndroidInnerTubeUA/19.28")
                        )
                    )
                }
            )
            manager.getLocalFile(testTrack.id).delete()
            manager.refreshDownloadedStates()

            manager.downloadDua(testTrack)

            val deadline = System.currentTimeMillis() + 5_000L
            while (System.currentTimeMillis() < deadline && !manager.isDownloaded(testTrack.id)) {
                Thread.sleep(50L)
            }

            assertTrue("Expected Dua download to succeed via second candidate", manager.isDownloaded(testTrack.id))
            assertEquals(validAudioBytes.size.toLong(), manager.getLocalFile(testTrack.id).length())
            assertTrue(
                "Expected exact per-source User-Agent header to be sent, got: $receivedUserAgents",
                receivedUserAgents.any { it.contains("AndroidInnerTubeUA/19.28") }
            )
            manager.deleteDownloadedDua(testTrack.id)
            manager.release()
        } finally {
            runCatching { server.close() }
        }
    }
}
