package com.example.ui.screens

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaScanner
import com.example.model.AppSettings
import com.example.model.ArtistMode
import com.example.model.DefaultDownloadFormat
import com.example.prayer.PrayerCityPreset
import com.example.prayer.PrayerSettings
import com.example.ui.components.CollapsibleTopChrome
import com.example.ui.components.PrayerSettingsSection
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.viewmodel.AuthUserUi

private enum class SettingsAccordionSection {
    DISPLAY_CATEGORIES,
    LOCAL_FILES,
    DOWNLOADS_CACHE,
    PRAYER_TIME,
    NOTIFICATIONS_ABOUT,
    SECURITY_PIP,
    PRO_PERFORMANCE,
    APP_UPDATES,
    SYSTEM_INFO
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    localFiles: List<LocalFileEntity>,
    downloadsStorageSizeFormatted: String = "0 MB",
    authUser: AuthUserUi? = null,
    onAuthSuccess: () -> Unit = {},
    onYouTubeAuthorized: (String) -> Unit = {},
    onOpenYouTubeChannel: (String, String) -> Unit = { _, _ -> },
    onSignOut: () -> Unit = {},
    onToggleRahmaRiadMode: ((Boolean) -> Unit)? = null,
    onToggleBasimKarbalaiMode: ((Boolean) -> Unit)? = null,
    onSelectGeneralMode: (() -> Unit)? = null,
    onSaveAllSettings: (AppSettings) -> Unit = {},
    onResetAllSettings: () -> Unit = {},
    onDeleteLocalFile: (String) -> Unit = {},
    onClearAllLocalFiles: () -> Unit = {},
    onPlayLocalFile: (LocalFileEntity) -> Unit = {},
    onOpenLocalMediaHub: () -> Unit = {},
    onImportLocalMediaUris: (List<Uri>) -> Unit = {},
    onLocalFolderGranted: (Uri) -> Unit = {},
    onDownloadFolderSelected: (Uri) -> Unit = {},
    onClearAllDownloads: () -> Unit = {},
    cloudPendingDownloadsCount: Int = 0,
    isSignedIn: Boolean = false,
    onRedownloadAllCloudVideos: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onResetUsageHints: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    activeAddonsCount: Int = 0,
    installedAddonsCount: Int = 0,
    totalAddonsCount: Int = com.example.addons.AppAddonId.storeEntries.size,
    onOpenAddonsStore: () -> Unit = {},
    hasAppLockPin: Boolean = false,
    onConfigureAppLockPin: (String) -> Unit = {},
    onToggleAppLock: (Boolean) -> Unit = {},
    onToggleAppLockBiometric: (Boolean) -> Unit = {},
    onTogglePipAutoEnter: (Boolean) -> Unit = {},
    onOpenSmartCleaner: () -> Unit = {},
    onYouTubeSessionChanged: (Boolean) -> Unit = {},
    prayerSettings: PrayerSettings = PrayerSettings(),
    onUpdatePrayerSettings: ((PrayerSettings) -> PrayerSettings) -> Unit = {},
    onSelectPrayerCity: (PrayerCityPreset) -> Unit = {},
    onDetectPrayerLocation: () -> Unit = {},
    onTestPrayerPreviewNow: () -> Unit = {},
    onTestPrayerAdhanNow: () -> Unit = {},
    onOpenPrayerTimesScreen: () -> Unit = {},
    onBack: () -> Unit,
    isTopChromeVisible: Boolean = true,
    topHeaderCollapsePx: () -> Float = { 0f },
    onTopHeaderHeightMeasured: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isSigningIn by remember { mutableStateOf(false) }
    var isLinkingYouTube by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }

    val youTubeAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        isLinkingYouTube = false
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            authErrorMessage = null
            handleYouTubeAuthorizationResult(
                context = context,
                resultData = result.data,
                onAccessToken = { token ->
                    authErrorMessage = null
                    onYouTubeAuthorized(token)
                },
                onError = { err -> authErrorMessage = err }
            )
        } else if (result.resultCode == Activity.RESULT_CANCELED) {
            authErrorMessage = "تم إلغاء ربط حساب يوتيوب"
        }
    }

    val pickDownloadFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onDownloadFolderSelected(uri)
        }
    }

    val basimMode = settings.basimKarbalaiModeEnabled
    val isGeneralMode = settings.activeArtistMode == ArtistMode.NEUTRAL
    val updateSettings: (AppSettings) -> Unit = { updated -> onSaveAllSettings(updated) }

    BackHandler(enabled = true) { onBack() }

    var expandedSection by remember { mutableStateOf<SettingsAccordionSection?>(null) }
    var selectedQuickFilter by remember { mutableStateOf(SettingsQuickFilter.ALL) }
    var settingsQuery by remember { mutableStateOf("") }
    var showDefaultHomeContentDialog by remember { mutableStateOf(false) }
    var showAppLockPinSetup by remember { mutableStateOf(false) }
    var customHomeQueryDraft by remember(settings.customHomeContentQuery) {
        mutableStateOf(settings.customHomeContentQuery)
    }
    var pendingHomeContentSelection by remember(settings.defaultHomeContent) {
        mutableStateOf(settings.defaultHomeContent)
    }

    val accentHex = Color(settings.accentColor.hex)
    val normalizedQuery = settingsQuery.trim().lowercase()
    fun matchesFilter(vararg keywords: String): Boolean =
        normalizedQuery.isBlank() || keywords.any { it.lowercase().contains(normalizedQuery) }
    fun matchesCategory(vararg filters: SettingsQuickFilter): Boolean =
        normalizedQuery.isNotBlank() || selectedQuickFilter == SettingsQuickFilter.ALL || selectedQuickFilter in filters

    val playableLocalFiles = remember(localFiles) {
        localFiles.filter { LocalMediaScanner.resolveEntityMediaType(it) == "VIDEO" }
    }

    // Visibility rules for the new 6-tier clean classification
    val showAccountSection =
        (normalizedQuery.isBlank() && selectedQuickFilter == SettingsQuickFilter.ALL) ||
            (normalizedQuery.isNotBlank() && matchesFilter(
                "حساب", "جوجل", "غوغل", "يوتيوب", "قناة", "قناتي", "مزامنة", "دخول", "خروج",
                "account", "google", "youtube", "sync", "channel"
            ))

    val showAppearanceSection = matchesCategory(SettingsQuickFilter.APPEARANCE) && matchesFilter(
        "العرض", "المظهر", "الواجهة", "الفئات", "ثيم", "اللون", "ألوان", "الوضع", "الشبكة",
        "الشريط", "سفلي", "محتوى", "الرئيسية", "ريلز", "جديد", "افتراضي",
        "theme", "display", "home", "content", "appearance"
    )

    val showLocalCard = matchesCategory(SettingsQuickFilter.DOWNLOADS) && matchesFilter(
        "محلي", "ملفات", "الهاتف", "فيديو", "رئيسية", "الرئيسية", "بحث", "البحث", "وسائط",
        "local", "files", "media"
    )

    val showDownloadsAccordion = matchesCategory(SettingsQuickFilter.DOWNLOADS) && matchesFilter(
        "تنزيل", "تنزيلات", "سحابة", "إعادة تنزيل", "استعادة", "ذاكرة", "مساحة", "مجلد",
        "حفظ", "جودة", "صيغة", "صوت", "واي فاي", "متزامن", "منظف", "المنظف", "تنظيف", "كاش",
        "download", "storage", "cleaner", "cache", "wifi"
    )

    val showPrayerSection = matchesCategory(SettingsQuickFilter.NOTIFICATIONS) && matchesFilter(
        "صلاة", "الصلاة", "أذان", "اذان", "الاذان", "الأذان", "كربلاء", "القبلة", "قبلة",
        "هجري", "مواقيت", "مؤذن", "دعاء", "تعقيبات", "مناسبات",
        "prayer", "adhan", "qibla", "karbala"
    )

    val showNotificationsSection = matchesCategory(SettingsQuickFilter.NOTIFICATIONS) && matchesFilter(
        "إشعار", "إشعارات", "تنبيه", "تنبيهات", "اهتزاز", "الاهتزاز",
        "notification", "vibrate", "alerts"
    )

    val showSecuritySection = matchesCategory(SettingsQuickFilter.SECURITY) && matchesFilter(
        "أمان", "الأمان", "خصوصية", "الخصوصية", "قفل", "رمز", "سري", "بصمة", "البصمة",
        "عائمة", "النافذة", "مصغرة", "صورة داخل صورة",
        "pip", "lock", "pin", "biometric", "security", "privacy"
    )

    val showProPerformanceSection = matchesCategory(SettingsQuickFilter.PRO) && matchesFilter(
        "احترافي", "احترافية", "متقدمة", "أداء", "الأداء", "خفيف", "سريع", "تقطيع", "بطء", "رام",
        "توفير", "فريمات", "إطارات", "تردد", "شاشة", "120", "90", "60",
        "pro", "advanced", "lite", "performance", "speed", "ram", "fps", "hz", "refresh"
    )

    val showAddonsSection = matchesCategory(SettingsQuickFilter.PRO, SettingsQuickFilter.ADDONS) && matchesFilter(
        "احترافي", "احترافية", "الإضافات", "إضافات", "اضافات", "أدوات", "مونتاج", "تصميم", "قص",
        "صوت", "mp3", "خزنة", "إخفاء", "معادل", "المعادل", "بيس", "منظف", "تنظيف",
        "equalizer", "addons", "plugins", "montage", "cleaner", "pro"
    )

    val showSystemSection = matchesCategory(SettingsQuickFilter.NOTIFICATIONS) && matchesFilter(
        "حول", "التطبيق", "المطور", "تلميحات", "مساعدة", "نظام", "إعادة", "تعيين", "ضبط", "المصنع",
        "تحديث", "تحديثات", "التحديث", "التحديثات", "إصدار", "اصدار", "نسخة", "جيتهب",
        "about", "hints", "reset", "system", "developer", "update", "updates", "version", "release", "github"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(customTheme.background)
            .statusBarsPadding()
            .testTag("settings_screen")
    ) {
        CollapsibleTopChrome(
            collapsePx = topHeaderCollapsePx,
            onMeasuredHeightPx = onTopHeaderHeightMeasured,
            forceHidden = !isTopChromeVisible
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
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
                        text = "الإعدادات",
                        color = customTheme.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "فرز مرتّب ومبسّط للوصول السريع",
                        color = customTheme.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = accentHex.copy(alpha = 0.13f),
                    border = BorderStroke(0.75.dp, accentHex.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = settings.themeMode.titleArabic,
                        color = accentHex,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("settings_active_theme_badge")
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(
                    state = scrollState,
                    flingBehavior = com.example.ui.components.rememberSmoothFlingBehavior()
                )
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Summary Strip (compact 1-tap live metrics)
            if (normalizedQuery.isBlank()) {
                SettingsHeroShowcaseBanner(
                    downloadsSizeLabel = downloadsStorageSizeFormatted,
                    localVideosCount = playableLocalFiles.size,
                    activeAddonsCount = activeAddonsCount,
                    totalAddonsCount = totalAddonsCount,
                    accentColor = accentHex,
                    statusPillText = if (settings.appLockEnabled) "محمي بالقفل" else null,
                    customTheme = customTheme,
                    onClickDownloadsMetric = {
                        selectedQuickFilter = SettingsQuickFilter.DOWNLOADS
                        expandedSection = SettingsAccordionSection.DOWNLOADS_CACHE
                    },
                    onClickLocalMetric = onOpenLocalMediaHub,
                    onClickAddonsMetric = onOpenAddonsStore
                )
            }

            // TIER 1: Account & Cloud Sync (top-level like modern OS settings)
            if (showAccountSection) {
                SettingsAccountSectionCard(
                    authUser = authUser,
                    isSigningIn = isSigningIn,
                    isLinkingYouTube = isLinkingYouTube,
                    authErrorMessage = authErrorMessage,
                    accentHex = accentHex,
                    customTheme = customTheme,
                    onSignInClick = {
                        isSigningIn = true
                        authErrorMessage = null
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isSigningIn = false
                                authErrorMessage = null
                                onAuthSuccess()
                                requestYouTubeOAuthAuthorization(
                                    context = context,
                                    silentOnly = false,
                                    onAccessToken = onYouTubeAuthorized,
                                    onResolutionNeeded = { req -> youTubeAuthLauncher.launch(req) },
                                    onError = {}
                                )
                            },
                            onAuthError = { err ->
                                isSigningIn = false
                                authErrorMessage = err
                            },
                            scope = coroutineScope,
                            onAuthCancelled = { isSigningIn = false }
                        )
                    },
                    onSignOutClick = {
                        authErrorMessage = null
                        signOutGoogleAccount(
                            credentialManager = credentialManager,
                            scope = coroutineScope,
                            onSignedOut = onSignOut
                        )
                    },
                    onYouTubeSyncClick = {
                        val user = authUser ?: return@SettingsAccountSectionCard
                        if (isLinkingYouTube || user.isSyncingYouTubeAccount) return@SettingsAccountSectionCard
                        isLinkingYouTube = true
                        authErrorMessage = null
                        requestYouTubeOAuthAuthorization(
                            context = context,
                            silentOnly = false,
                            accountEmail = user.email,
                            onAccessToken = { token ->
                                isLinkingYouTube = false
                                authErrorMessage = null
                                onYouTubeAuthorized(token)
                            },
                            onResolutionNeeded = { req ->
                                runCatching { youTubeAuthLauncher.launch(req) }.onFailure {
                                    isLinkingYouTube = false
                                    authErrorMessage = "تعذر فتح نافذة صلاحيات Google، يرجى المحاولة مجدداً"
                                }
                            },
                            onError = { err ->
                                isLinkingYouTube = false
                                authErrorMessage = err
                            },
                            onCancelled = { isLinkingYouTube = false }
                        )
                    },
                    onOpenYouTubeChannel = onOpenYouTubeChannel
                )
            }

            // Instant Search + Clean Category Filter Strip
            OutlinedTextField(
                value = settingsQuery,
                onValueChange = { settingsQuery = it },
                placeholder = {
                    Text(
                        text = "ابحث عن أي إعداد (المظهر، التنزيل، الفريمات، الصلاة، القفل...)",
                        color = customTheme.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "بحث في الإعدادات",
                        tint = accentHex,
                        modifier = Modifier.size(19.dp)
                    )
                },
                trailingIcon = {
                    if (settingsQuery.isNotBlank()) {
                        IconButton(onClick = { settingsQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "مسح البحث",
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentHex,
                    unfocusedBorderColor = customTheme.border.copy(alpha = 0.72f),
                    focusedContainerColor = customTheme.surface,
                    unfocusedContainerColor = customTheme.surface,
                    focusedTextColor = customTheme.textPrimary,
                    unfocusedTextColor = customTheme.textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_input")
            )

            SettingsQuickCategoryStrip(
                selectedFilter = selectedQuickFilter,
                customTheme = customTheme,
                onSelectFilter = { chosen ->
                    if (chosen == SettingsQuickFilter.ADDONS) {
                        onOpenAddonsStore()
                    } else {
                        selectedQuickFilter = chosen
                        expandedSection = null
                    }
                }
            )

            // TIER 2: Appearance & Interface (Clean, Pure Visual & Home Settings)
            if (showAppearanceSection) {
                val displaySectionTitle = if (isGeneralMode) "العرض والمظهر" else "العرض والمظهر والفئات"
                SettingsSectionEyebrow(
                    title = "المظهر وتخصيص الواجهة",
                    icon = Icons.Default.Palette,
                    accentColor = Color(0xFF0EA5E9),
                    badgeText = settings.themeMode.titleArabic,
                    customTheme = customTheme
                )
                AccordionSettingsCard(
                    title = displaySectionTitle,
                    subtitle = "الثيم، لون التمييز، الصفحة الرئيسية وشريط التنقل",
                    icon = Icons.Default.Brightness4,
                    accentHex = accentHex,
                    accentStart = Color(0xFF0EA5E9),
                    accentEnd = Color(0xFF6366F1),
                    summaryChips = listOf(
                        settings.themeMode.titleArabic to accentHex,
                        (if (settings.isGridView) "عرض شبكي" else "عرض قائمة") to Color(0xFF0EA5E9),
                        settings.effectiveDefaultHomeContentLabel to Color(0xFF6366F1)
                    ),
                    customTheme = customTheme,
                    isExpanded = expandedSection == SettingsAccordionSection.DISPLAY_CATEGORIES || normalizedQuery.isNotBlank(),
                    onToggle = {
                        expandedSection = if (expandedSection == SettingsAccordionSection.DISPLAY_CATEGORIES) {
                            null
                        } else {
                            SettingsAccordionSection.DISPLAY_CATEGORIES
                        }
                    },
                    tag = "accordion_display_categories"
                ) {
                    SettingsAppearanceAccordionContent(
                        settings = settings,
                        isGeneralMode = isGeneralMode,
                        basimMode = basimMode,
                        accentHex = accentHex,
                        customTheme = customTheme,
                        onUpdateSettings = updateSettings,
                        onOpenHomeContentPicker = {
                            pendingHomeContentSelection = settings.defaultHomeContent
                            customHomeQueryDraft = settings.customHomeContentQuery
                            showDefaultHomeContentDialog = true
                        }
                    )
                }
            }

            // TIER 3: Media, Local Files & Downloads
            if (showLocalCard || showDownloadsAccordion) {
                SettingsSectionEyebrow(
                    title = "الوسائط والتنزيلات والتخزين",
                    icon = Icons.Default.FileDownload,
                    accentColor = Color(0xFF10B981),
                    badgeText = downloadsStorageSizeFormatted,
                    customTheme = customTheme
                )
            }

            if (showLocalCard) {
                AccordionSettingsCard(
                    title = "ملفات الهاتف المحلية",
                    subtitle = "تحكّم بظهور فيديوهات جهازك في الرئيسية والبحث",
                    icon = Icons.Default.FolderOpen,
                    accentHex = Color(0xFF14B8A6),
                    accentStart = Color(0xFF14B8A6),
                    accentEnd = Color(0xFF0EA5E9),
                    badgeText = if (settings.showLocalDeviceFiles) "${playableLocalFiles.size} فيديو" else "متوقف",
                    summaryChips = listOf(
                        (if (settings.showLocalDeviceFiles) "مفعّل" else "معطّل") to Color(0xFF14B8A6),
                        (if (settings.showLocalMediaInHomeFeed && settings.showLocalDeviceFiles) "بالرئيسية" else "مخفي بالرئيسية") to Color(0xFF0EA5E9),
                        (if (settings.showLocalMediaInSearch && settings.showLocalDeviceFiles) "بالبحث" else "مخفي بالبحث") to accentHex
                    ),
                    customTheme = customTheme,
                    isExpanded = expandedSection == SettingsAccordionSection.LOCAL_FILES || normalizedQuery.isNotBlank(),
                    onToggle = {
                        expandedSection = if (expandedSection == SettingsAccordionSection.LOCAL_FILES) {
                            null
                        } else {
                            SettingsAccordionSection.LOCAL_FILES
                        }
                    },
                    tag = "settings_local_files_toggle_card"
                ) {
                    SettingsLocalFilesAccordionContent(
                        settings = settings,
                        localVideosCount = playableLocalFiles.size,
                        customTheme = customTheme,
                        onUpdateSettings = updateSettings,
                        onOpenLocalMediaHub = onOpenLocalMediaHub
                    )
                }
            }

            if (showDownloadsAccordion) {
                val activeDownloadFormatLabel = DefaultDownloadFormat.entries
                    .firstOrNull { it.key == settings.defaultDownloadType }?.titleArabic ?: "اسأل دائماً"
                val activeConcurrentCount = AppSettings.normalizeMaxConcurrentDownloads(settings.maxConcurrentDownloads)
                AccordionSettingsCard(
                    title = "التنزيلات وإدارة المساحة",
                    subtitle = "الجودة، مجلد الحفظ، الشبكة، السحابة والمنظّف",
                    icon = Icons.Default.FileDownload,
                    accentHex = accentHex,
                    accentStart = Color(0xFF10B981),
                    accentEnd = Color(0xFF0EA5E9),
                    badgeText = downloadsStorageSizeFormatted,
                    summaryChips = listOf(
                        activeDownloadFormatLabel to Color(0xFF10B981),
                        settings.downloadQuality.titleArabic to Color(0xFF0EA5E9),
                        "متزامن $activeConcurrentCount" to Color(0xFF6366F1)
                    ),
                    customTheme = customTheme,
                    isExpanded = expandedSection == SettingsAccordionSection.DOWNLOADS_CACHE || normalizedQuery.isNotBlank(),
                    onToggle = {
                        expandedSection = if (expandedSection == SettingsAccordionSection.DOWNLOADS_CACHE) {
                            null
                        } else {
                            SettingsAccordionSection.DOWNLOADS_CACHE
                        }
                    },
                    tag = "accordion_downloads_cache"
                ) {
                    SettingsDownloadsAccordionContent(
                        settings = settings,
                        downloadsStorageSizeFormatted = downloadsStorageSizeFormatted,
                        cloudPendingDownloadsCount = cloudPendingDownloadsCount,
                        isSignedIn = isSignedIn,
                        accentHex = accentHex,
                        customTheme = customTheme,
                        onUpdateSettings = updateSettings,
                        onPickDownloadFolder = { pickDownloadFolderLauncher.launch(null) },
                        onOpenSmartCleaner = onOpenSmartCleaner,
                        onRedownloadAllCloudVideos = onRedownloadAllCloudVideos,
                        onClearAllDownloads = onClearAllDownloads
                    )
                }
            }

            // TIER 4: Alerts, Notifications & Prayer Times (Unified Alerts Group)
            if (showPrayerSection || showNotificationsSection) {
                SettingsSectionEyebrow(
                    title = "التنبيهات ومواقيت الصلاة",
                    icon = Icons.Default.Notifications,
                    accentColor = Color(0xFFF59E0B),
                    badgeText = if (prayerSettings.enabled) prayerSettings.cityName else null,
                    customTheme = customTheme
                )
            }

            if (showPrayerSection) {
                AccordionSettingsCard(
                    title = "مواقيت الصلاة والأذان",
                    subtitle = "إيقاف تلقائي وقت الصلاة، الأذان خارج التطبيق، القبلة والتاريخ الهجري",
                    icon = Icons.Default.Mosque,
                    accentHex = Color(0xFFD97706),
                    accentStart = Color(0xFFD97706),
                    accentEnd = Color(0xFF10B981),
                    badgeText = if (prayerSettings.enabled) "مفعّل" else "متوقف",
                    summaryChips = listOf(
                        prayerSettings.cityName to Color(0xFFD97706),
                        prayerSettings.defaultEntryAction.arabicLabel to Color(0xFF10B981),
                        prayerSettings.defaultPauseDuration.arabicLabel to accentHex
                    ),
                    customTheme = customTheme,
                    isExpanded = expandedSection == SettingsAccordionSection.PRAYER_TIME || normalizedQuery.isNotBlank(),
                    onToggle = {
                        expandedSection = if (expandedSection == SettingsAccordionSection.PRAYER_TIME) {
                            null
                        } else {
                            SettingsAccordionSection.PRAYER_TIME
                        }
                    },
                    tag = "accordion_prayer_time"
                ) {
                    PrayerSettingsSection(
                        settings = prayerSettings,
                        onUpdateSettings = onUpdatePrayerSettings,
                        onSelectCity = onSelectPrayerCity,
                        onDetectLocation = onDetectPrayerLocation,
                        onTestPreviewNow = onTestPrayerPreviewNow,
                        onTestAdhanAudioNow = onTestPrayerAdhanNow,
                        onOpenPrayerTimesScreen = onOpenPrayerTimesScreen
                    )
                }
            }

            if (showNotificationsSection) {
                AccordionSettingsCard(
                    title = "إشعارات التطبيق",
                    subtitle = "تنبيهات الإصدارات الجديدة وضبط الاهتزاز",
                    icon = Icons.Default.NotificationsActive,
                    accentHex = accentHex,
                    accentStart = Color(0xFFF59E0B),
                    accentEnd = Color(0xFFEC4899),
                    badgeText = if (settings.newReleasesNotification) "مفعّل" else "صامت",
                    summaryChips = listOf(
                        (if (settings.newReleasesNotification) "إشعارات الإصدارات" else "التنبيهات متوقفة") to Color(0xFFF59E0B),
                        (if (settings.vibrateOnNotification) "الاهتزاز مفعّل" else "بدون اهتزاز") to Color(0xFFEC4899)
                    ),
                    customTheme = customTheme,
                    isExpanded = expandedSection == SettingsAccordionSection.NOTIFICATIONS_ABOUT || normalizedQuery.isNotBlank(),
                    onToggle = {
                        expandedSection = if (expandedSection == SettingsAccordionSection.NOTIFICATIONS_ABOUT) {
                            null
                        } else {
                            SettingsAccordionSection.NOTIFICATIONS_ABOUT
                        }
                    },
                    tag = "accordion_notifications_about"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LuxurySettingsToggleTile(
                            title = "تنبيهات الإصدارات الجديدة",
                            subtitle = "إشعار فوري مع مهلة 6 ثوان قبل التشغيل",
                            icon = Icons.Default.NotificationsActive,
                            iconTint = Color(0xFFF59E0B),
                            checked = settings.newReleasesNotification,
                            onCheckedChange = { updateSettings(settings.copy(newReleasesNotification = it)) },
                            accentColor = accentHex,
                            customTheme = customTheme
                        )
                        LuxurySettingsToggleTile(
                            title = "الاهتزاز مع التنبيه",
                            subtitle = "تفعيل الاهتزاز عند وصول إشعارات التطبيق",
                            icon = Icons.Default.Vibration,
                            iconTint = Color(0xFFEC4899),
                            checked = settings.vibrateOnNotification,
                            onCheckedChange = { updateSettings(settings.copy(vibrateOnNotification = it)) },
                            accentColor = accentHex,
                            customTheme = customTheme
                        )
                    }
                }
            }

            // TIER 5: Security, Privacy & Floating Player (PiP)
            if (showSecuritySection) {
                SettingsSectionEyebrow(
                    title = "الأمان والخصوصية",
                    icon = Icons.Default.VerifiedUser,
                    accentColor = Color(0xFF059669),
                    badgeText = if (settings.appLockEnabled) "محمي" else null,
                    customTheme = customTheme
                )
                AccordionSettingsCard(
                    title = "القفل والخصوصية والنافذة العائمة",
                    subtitle = "قفل التطبيق بالرمز والبصمة وإعداد النافذة العائمة",
                    icon = Icons.Default.VerifiedUser,
                    accentHex = accentHex,
                    accentStart = Color(0xFF059669),
                    accentEnd = Color(0xFF0EA5E9),
                    badgeText = if (settings.appLockEnabled) "محمي" else "جاهز",
                    summaryChips = buildList {
                        add((if (settings.appLockEnabled) "قفل PIN مفعّل" else "بدون قفل") to Color(0xFF059669))
                        if (settings.appLockEnabled) {
                            add((if (settings.appLockBiometricEnabled) "البصمة مفعّلة" else "رمز فقط") to Color(0xFF8B5CF6))
                        }
                        add("PiP يدوي" to Color(0xFF0EA5E9))
                    },
                    customTheme = customTheme,
                    isExpanded = expandedSection == SettingsAccordionSection.SECURITY_PIP || normalizedQuery.isNotBlank(),
                    onToggle = {
                        expandedSection = if (expandedSection == SettingsAccordionSection.SECURITY_PIP) {
                            null
                        } else {
                            SettingsAccordionSection.SECURITY_PIP
                        }
                    },
                    tag = "accordion_security_pip"
                ) {
                    SettingsSecurityAccordionContent(
                        settings = settings,
                        hasAppLockPin = hasAppLockPin,
                        accentHex = accentHex,
                        customTheme = customTheme,
                        onToggleAppLock = onToggleAppLock,
                        onToggleAppLockBiometric = onToggleAppLockBiometric,
                        onRequestPinSetup = { showAppLockPinSetup = true }
                    )
                }
            }

            // TIER 6: Dedicated Professional & Advanced Settings Hub (Collapsed by default)
            if (showProPerformanceSection || showAddonsSection) {
                SettingsSectionEyebrow(
                    title = "إعدادات احترافية والأداء",
                    icon = Icons.Default.AutoAwesome,
                    accentColor = Color(0xFF8B5CF6),
                    badgeText = "PRO",
                    customTheme = customTheme,
                    modifier = Modifier.testTag("settings_pro_section_header")
                )
                if (showProPerformanceSection) {
                    AccordionSettingsCard(
                        title = "الأداء وسلاسة العرض (FPS / Hz)",
                        subtitle = "الأداء الخفيف، معدل إطارات الفيديو، تردد الشاشة والمنظّف الذكي",
                        icon = Icons.Default.Speed,
                        accentHex = Color(0xFF8B5CF6),
                        accentStart = Color(0xFF8B5CF6),
                        accentEnd = Color(0xFF0EA5E9),
                        badgeText = if (settings.litePerformanceMode) "وضع خفيف" else settings.videoFrameRatePreference.labelArabic,
                        summaryChips = listOf(
                            (if (settings.litePerformanceMode) "أداء خفيف" else "أداء قياسي") to Color(0xFF10B981),
                            settings.videoFrameRatePreference.labelArabic to Color(0xFF0EA5E9),
                            (if (settings.highRefreshRateUiEnabled) "90/120/144Hz" else "60Hz") to Color(0xFF8B5CF6)
                        ),
                        customTheme = customTheme,
                        isExpanded = expandedSection == SettingsAccordionSection.PRO_PERFORMANCE || normalizedQuery.isNotBlank(),
                        onToggle = {
                            expandedSection = if (expandedSection == SettingsAccordionSection.PRO_PERFORMANCE) {
                                null
                            } else {
                                SettingsAccordionSection.PRO_PERFORMANCE
                            }
                        },
                        tag = "settings_lite_performance_card"
                    ) {
                        SettingsPerformanceAccordionContent(
                            settings = settings,
                            downloadsStorageSizeFormatted = downloadsStorageSizeFormatted,
                            customTheme = customTheme,
                            onUpdateSettings = updateSettings,
                            onOpenSmartCleaner = onOpenSmartCleaner
                        )
                    }
                }
                if (showAddonsSection) {
                    SettingsProAddonsLauncherCard(
                        activeAddonsCount = activeAddonsCount,
                        installedAddonsCount = installedAddonsCount,
                        totalAddonsCount = totalAddonsCount,
                        customTheme = customTheme,
                        onOpenAddonsStore = onOpenAddonsStore
                    )
                }
            }

            // TIER 7: Updates, System, About & Reset (Collapsed Accordions by default)
            if (showSystemSection) {
                SettingsSectionEyebrow(
                    title = "النظام والتحديثات",
                    icon = Icons.Default.Tune,
                    accentColor = customTheme.textSecondary,
                    customTheme = customTheme
                )
                SettingsAppUpdatesAccordionCard(
                    accentHex = accentHex,
                    customTheme = customTheme,
                    isExpanded = expandedSection == SettingsAccordionSection.APP_UPDATES || normalizedQuery.isNotBlank(),
                    onToggle = {
                        expandedSection = if (expandedSection == SettingsAccordionSection.APP_UPDATES) {
                            null
                        } else {
                            SettingsAccordionSection.APP_UPDATES
                        }
                    }
                )
                AccordionSettingsCard(
                    title = "حول التطبيق وإعادة الضبط",
                    subtitle = "معلومات المطور، تلميحات الاستخدام، وإعادة تعيين الإعدادات",
                    icon = Icons.Default.Info,
                    accentHex = accentHex,
                    accentStart = Color(0xFF6366F1),
                    accentEnd = Color(0xFF8B5CF6),
                    summaryChips = listOf(
                        "✪Mr. Tubi" to Color(0xFF6366F1),
                        "التلميحات" to Color(0xFF8B5CF6),
                        "إعادة الضبط" to Color(0xFFEF4444)
                    ),
                    customTheme = customTheme,
                    isExpanded = expandedSection == SettingsAccordionSection.SYSTEM_INFO || normalizedQuery.isNotBlank(),
                    onToggle = {
                        expandedSection = if (expandedSection == SettingsAccordionSection.SYSTEM_INFO) {
                            null
                        } else {
                            SettingsAccordionSection.SYSTEM_INFO
                        }
                    },
                    tag = "settings_system_card"
                ) {
                    SettingsGroupedCard(customTheme = customTheme) {
                        SettingsFlatActionRow(
                            title = "حول التطبيق والمطور ✪Mister Ali",
                            subtitle = "الإصدار، وضع الفنان، والمعلومات التقنية",
                            icon = Icons.Default.Info,
                            iconTint = Color(0xFF6366F1),
                            customTheme = customTheme,
                            rowTag = "open_about_from_settings_button",
                            onClick = onOpenAbout
                        )
                        HorizontalDivider(
                            color = customTheme.border.copy(alpha = 0.45f),
                            thickness = 0.65.dp,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        SettingsFlatActionRow(
                            title = "إعادة عرض تلميحات الاستخدام",
                            subtitle = "إظهار الإرشادات الذكية داخل التطبيق من جديد",
                            icon = Icons.Default.TipsAndUpdates,
                            iconTint = Color(0xFF8B5CF6),
                            customTheme = customTheme,
                            rowTag = "reset_usage_hints_button",
                            onClick = onResetUsageHints
                        )
                        HorizontalDivider(
                            color = customTheme.border.copy(alpha = 0.45f),
                            thickness = 0.65.dp,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        SettingsFlatActionRow(
                            title = "إعادة تعيين الإعدادات",
                            subtitle = "إرجاع جميع الخيارات إلى الوضع الافتراضي",
                            icon = Icons.Default.RestartAlt,
                            iconTint = Color(0xFFEF4444),
                            isDanger = true,
                            customTheme = customTheme,
                            rowTag = "reset_settings_button",
                            onClick = onResetAllSettings
                        )
                    }
                }
            }

            // Empty Search Fallback
            val hasAnyMatchedSection = showAccountSection || showAppearanceSection ||
                showLocalCard || showDownloadsAccordion || showPrayerSection ||
                showNotificationsSection || showSecuritySection ||
                showProPerformanceSection || showAddonsSection || showSystemSection
            if (normalizedQuery.isNotBlank() && !hasAnyMatchedSection) {
                SettingsGroupedCard(
                    customTheme = customTheme,
                    modifier = Modifier.testTag("settings_empty_search_state")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = accentHex,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "لا توجد إعدادات مطابقة لـ «$settingsQuery»",
                            color = customTheme.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "جرّب البحث بـ: المظهر، التنزيلات، الفريمات، الصلاة، القفل، أو الإشعارات",
                            color = customTheme.textSecondary,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center
                        )
                        OutlinedButton(
                            onClick = { settingsQuery = "" },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accentHex),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("مسح البحث", color = accentHex, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Subtle Footer Signature
            if (normalizedQuery.isBlank() && selectedQuickFilter == SettingsQuickFilter.ALL) {
                Text(
                    text = "✪Mr. Tubi • برمجة وتطوير ✪Mister Ali",
                    color = customTheme.textSecondary.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 14.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (showAppLockPinSetup) {
        com.example.ui.components.AppLockPinSetupDialog(
            onPinConfirmed = { pin ->
                showAppLockPinSetup = false
                onConfigureAppLockPin(pin)
            },
            onDismiss = { showAppLockPinSetup = false }
        )
    }

    if (showDefaultHomeContentDialog) {
        SettingsDefaultHomeContentDialog(
            settings = settings,
            pendingSelection = pendingHomeContentSelection,
            customQueryDraft = customHomeQueryDraft,
            accentHex = accentHex,
            customTheme = customTheme,
            onSelectionChange = { pendingHomeContentSelection = it },
            onCustomQueryChange = { customHomeQueryDraft = it },
            onUpdateSettings = updateSettings,
            onDismiss = { showDefaultHomeContentDialog = false }
        )
    }
}
