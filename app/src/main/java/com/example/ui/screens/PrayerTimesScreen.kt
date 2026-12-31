package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.prayer.DailyPrayerSchedule
import com.example.prayer.HijriDateInfo
import com.example.prayer.NextPrayerInfo
import com.example.prayer.PrayerCityCatalog
import com.example.prayer.PrayerCityPreset
import com.example.prayer.PrayerDuaLibraryState
import com.example.prayer.PrayerDuaTrack
import com.example.prayer.PrayerLiveStreamSource
import com.example.prayer.PrayerName
import com.example.prayer.PrayerSettings
import com.example.prayer.PrayerSupplications
import com.example.prayer.PrayerTimesCalculator
import com.example.prayer.ReligiousOccasion
import com.example.ui.components.PrayerRecordedDuasSection
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

private val GoldAccent = Color(0xFFE5C07B)
private val EmeraldAccent = Color(0xFF2EA87E)

@Composable
fun PrayerTimesScreen(
    settings: PrayerSettings,
    schedule: DailyPrayerSchedule,
    nextPrayer: NextPrayerInfo,
    hijriDate: HijriDateInfo,
    todayOccasion: ReligiousOccasion?,
    onSelectCity: (PrayerCityPreset) -> Unit,
    onDetectLocation: () -> Unit,
    onTogglePrayerEnabled: (PrayerName, Boolean) -> Unit,
    onTestPrayerOverlayNow: () -> Unit,
    onPlayOccasionLive: (PrayerLiveStreamSource) -> Unit,
    onSpeakDuaAudio: (String) -> Unit,
    onOpenPrayerSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    duaLibraryState: PrayerDuaLibraryState = PrayerDuaLibraryState(),
    onPlayRecordedDua: (PrayerDuaTrack) -> Unit = {},
    onToggleDuaPlayPause: () -> Unit = {},
    onStopDuaAudio: () -> Unit = {},
    onDownloadDua: (PrayerDuaTrack) -> Unit = {},
    onCancelDuaDownload: (String) -> Unit = {},
    onDeleteDownloadedDua: (String) -> Unit = {},
    onSpeakDuaTextOnly: (String?, String) -> Unit = { _, text -> onSpeakDuaAudio(text) },
    onToggleBackgroundAdhan: (Boolean) -> Unit = {},
    onRefreshPrayerTimes: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    var showCityPicker by remember { mutableStateOf(false) }

    // Interactive Tasbih Al-Zahra counter (34 Allahu Akbar, 33 Alhamdulillah, 33 SubhanAllah)
    var tasbihCount by remember { mutableIntStateOf(0) }
    val tasbihPhrase = when {
        tasbihCount < 34 -> "الله أكبر (${tasbihCount}/34)"
        tasbihCount < 67 -> "الحمد لله (${tasbihCount - 34}/33)"
        tasbihCount < 100 -> "سبحان الله (${tasbihCount - 67}/33)"
        else -> "تقبّل الله طاعاتكم (100/100)"
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grantedMap ->
        if (grantedMap.values.any { it }) {
            onDetectLocation()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onToggleBackgroundAdhan(true)
    }

    // Real Qibla compass sensor azimuth
    val qiblaBearing = remember(settings.latitude, settings.longitude) {
        PrayerTimesCalculator.calculateQiblaBearing(settings.latitude, settings.longitude)
    }
    val distanceKm = remember(settings.latitude, settings.longitude) {
        PrayerTimesCalculator.calculateDistanceToMakkahKm(settings.latitude, settings.longitude)
    }
    var deviceAzimuth by remember { mutableFloatStateOf(0f) }
    var hasCompassSensor by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        hasCompassSensor = rotationSensor != null || (accelSensor != null && magnetSensor != null)

        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasMagnet = false
        val rotationMatrix = FloatArray(9)
        val orientation = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                        deviceAzimuth = deg
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasGravity = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                        hasMagnet = true
                    }
                }
                if (rotationSensor == null && hasGravity && hasMagnet) {
                    if (SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                        SensorManager.getOrientation(rotationMatrix, orientation)
                        val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                        deviceAzimuth = deg
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (sensorManager != null) {
            if (rotationSensor != null) {
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            } else if (accelSensor != null && magnetSensor != null) {
                sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                sensorManager.registerListener(listener, magnetSensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    val gregorianDateStr = remember {
        SimpleDateFormat("d MMMM yyyy", Locale("ar")).format(Date())
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(customTheme.background)
                .statusBarsPadding()
                .testTag("prayer_times_screen")
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("prayer_screen_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = customTheme.textPrimary
                        )
                    }
                    Column {
                        Text(
                            text = "مواقيت الصلاة والقبلة",
                            color = customTheme.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${settings.cityName} • ${settings.calculationMethod.arabicLabel}",
                            color = customTheme.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onOpenPrayerSettings,
                    modifier = Modifier.testTag("prayer_screen_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "إعدادات وقت الصلاة",
                        tint = customTheme.textPrimary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("prayer_times_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Next Prayer & Hijri Date Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_hero_card")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFF102038),
                                            Color(0xFF1A3150),
                                            Color(0xFF0E1828)
                                        )
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = hijriDate.formattedArabic,
                                            color = GoldAccent,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.testTag("prayer_hijri_date")
                                        )
                                        Text(
                                            text = gregorianDateStr,
                                            color = Color(0xFFBBD0E8),
                                            fontSize = 12.sp
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color.White.copy(alpha = 0.1f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { showCityPicker = true }
                                            .testTag("prayer_city_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.LocationOn,
                                                contentDescription = "تغيير المدينة",
                                                tint = GoldAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = settings.cityName,
                                                color = Color.White,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "الصلاة القادمة",
                                            color = Color(0xFFBBD0E8),
                                            fontSize = 12.5.sp
                                        )
                                        Text(
                                            text = "صلاة ${nextPrayer.prayer.arabicName}",
                                            color = Color.White,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.testTag("prayer_next_name")
                                        )
                                        Text(
                                            text = "المتبقي: ${nextPrayer.formattedRemaining}",
                                            color = EmeraldAccent,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.testTag("prayer_next_remaining")
                                        )
                                    }
                                    Text(
                                        text = nextPrayer.formattedTime,
                                        color = GoldAccent,
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onTestPrayerOverlayNow,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = GoldAccent,
                                            contentColor = Color(0xFF101824)
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("prayer_screen_test_now_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "تجربة الميزة الآن",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            locationPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                                    Manifest.permission.ACCESS_FINE_LOCATION
                                                )
                                            )
                                        },
                                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("prayer_detect_location_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.MyLocation,
                                            contentDescription = "تحديد الموقع تلقائياً",
                                            tint = GoldAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "موقعي",
                                            color = Color.White,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Background Adhan Outside App Toggle Card
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (settings.backgroundAdhanEnabled) {
                                EmeraldAccent.copy(alpha = 0.65f)
                            } else {
                                customTheme.border.copy(alpha = 0.6f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_background_adhan_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (settings.backgroundAdhanEnabled) {
                                    EmeraldAccent.copy(alpha = 0.16f)
                                } else {
                                    customTheme.surfaceVariant
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (settings.backgroundAdhanEnabled) {
                                            Icons.Filled.NotificationsActive
                                        } else {
                                            Icons.Filled.NotificationsOff
                                        },
                                        contentDescription = null,
                                        tint = if (settings.backgroundAdhanEnabled) EmeraldAccent else customTheme.textSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "تفعيل الأذان خارج التطبيق",
                                        color = customTheme.textPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (settings.backgroundAdhanEnabled) {
                                            EmeraldAccent.copy(alpha = 0.18f)
                                        } else {
                                            customTheme.surfaceVariant
                                        }
                                    ) {
                                        Text(
                                            text = if (settings.backgroundAdhanEnabled) "مفعّل" else "متوقف",
                                            color = if (settings.backgroundAdhanEnabled) EmeraldAccent else customTheme.textSecondary,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "تشغيل الأذان تلقائياً في وقته الدقيق حتى لو لم تدخل التطبيق أو كانت الشاشة مغلقة",
                                    color = customTheme.textSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                            }

                            Switch(
                                checked = settings.backgroundAdhanEnabled,
                                onCheckedChange = { enable ->
                                    if (enable &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onToggleBackgroundAdhan(enable)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = EmeraldAccent
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("prayer_background_adhan_toggle")
                            )
                        }
                    }
                }

                // Religious Occasion Banner (if applicable)
                if (settings.religiousOccasionsAlertEnabled && todayOccasion != null) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                            border = BorderStroke(1.dp, YouTubeGold.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("prayer_screen_occasion_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = YouTubeGold
                                    )
                                    Text(
                                        text = todayOccasion.titleArabic,
                                        color = customTheme.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = todayOccasion.subtitleArabic,
                                    color = customTheme.textSecondary,
                                    fontSize = 12.5.sp
                                )
                                Text(
                                    text = "${todayOccasion.recommendedDuaTitle}: ${todayOccasion.recommendedDuaText}",
                                    color = customTheme.textPrimary,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onPlayOccasionLive(todayOccasion.suggestedLiveSource) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = GoldAccent,
                                            contentColor = Color(0xFF101824)
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LiveTv,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "بث مباشر للمناسبة",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onSpeakDuaAudio(todayOccasion.recommendedDuaText) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "استماع للدعاء",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(text = "قراءة الدعاء", fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // Five Daily Prayers List (+ Sunrise)
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                        border = BorderStroke(1.dp, customTheme.border.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_five_times_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "مواقيت الصلوات الخمس اليوم",
                                        color = customTheme.textPrimary,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = buildString {
                                            append("الشروق: ")
                                            append(PrayerTimesCalculator.formatTimeArabic(schedule.sunriseTimeMillis, settings.timeZoneId))
                                            append(" • ")
                                            append(if (schedule.isOnlineSynced) "مواقيت رسمية متزامنة" else "حساب فلكي دقيق")
                                        },
                                        color = if (schedule.isOnlineSynced) EmeraldAccent else customTheme.textSecondary,
                                        fontSize = 11.5.sp
                                    )
                                }
                                IconButton(
                                    onClick = onRefreshPrayerTimes,
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("prayer_sync_times_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "تحديث مواقيت الصلاة بدقة",
                                        tint = GoldAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            PrayerName.entries.forEach { prayer ->
                                val timeMs = schedule.prayerTimesMillis[prayer] ?: 0L
                                val formatted = PrayerTimesCalculator.formatTimeArabic(timeMs, settings.timeZoneId)
                                val isNext = nextPrayer.prayer == prayer
                                val isEnabled = settings.isPrayerEnabled(prayer)
                                val actionSummary = settings.effectiveActionFor(prayer).arabicLabel

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isNext) {
                                        GoldAccent.copy(alpha = 0.14f)
                                    } else {
                                        customTheme.surfaceVariant.copy(alpha = 0.55f)
                                    },
                                    border = if (isNext) {
                                        BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f))
                                    } else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("prayer_row_${prayer.name.lowercase(Locale.US)}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Mosque,
                                                contentDescription = null,
                                                tint = if (isNext) GoldAccent else customTheme.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "صلاة ${prayer.arabicName}",
                                                    color = customTheme.textPrimary,
                                                    fontSize = 15.sp,
                                                    fontWeight = if (isNext) FontWeight.ExtraBold else FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = if (isEnabled) actionSummary else "الإيقاف معطّل لهذه الصلاة",
                                                    color = customTheme.textSecondary,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = formatted,
                                                color = if (isNext) GoldAccent else customTheme.textPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            IconButton(
                                                onClick = { onTogglePrayerEnabled(prayer, !isEnabled) },
                                                modifier = Modifier.testTag("prayer_toggle_${prayer.name.lowercase(Locale.US)}")
                                            ) {
                                                Icon(
                                                    imageVector = if (isEnabled) {
                                                        Icons.Filled.NotificationsActive
                                                    } else {
                                                        Icons.Filled.NotificationsOff
                                                    },
                                                    contentDescription = if (isEnabled) {
                                                        "إيقاف تنبيه ${prayer.arabicName}"
                                                    } else {
                                                        "تفعيل تنبيه ${prayer.arabicName}"
                                                    },
                                                    tint = if (isEnabled) EmeraldAccent else customTheme.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Real Qibla Compass Card
                item {
                    QiblaCompassCard(
                        qiblaBearing = qiblaBearing,
                        deviceAzimuth = deviceAzimuth,
                        hasSensor = hasCompassSensor,
                        distanceKm = distanceKm,
                        cityName = settings.cityName
                    )
                }

                // Recorded Duas & Offline Downloadable Voices Library
                item {
                    PrayerRecordedDuasSection(
                        duaLibraryState = duaLibraryState,
                        onPlayRecordedDua = onPlayRecordedDua,
                        onTogglePlayPause = onToggleDuaPlayPause,
                        onStopAudio = onStopDuaAudio,
                        onDownloadDua = onDownloadDua,
                        onCancelDownload = onCancelDuaDownload,
                        onDeleteDownloadedDua = onDeleteDownloadedDua,
                        onSpeakDuaText = { duaId, text -> onSpeakDuaTextOnly(duaId, text) }
                    )
                }

                // Interactive Tasbih Al-Zahra (AS) Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
                        border = BorderStroke(1.dp, customTheme.border.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "تسبيح الزهراء (عليها السلام)",
                                        color = customTheme.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = tasbihPhrase,
                                        color = EmeraldAccent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(onClick = { tasbihCount = 0 }) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "تصفير التسبيح",
                                            tint = customTheme.textSecondary
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            tasbihCount = if (tasbihCount >= 100) 0 else tasbihCount + 1
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = EmeraldAccent,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("prayer_tasbih_button")
                                    ) {
                                        Text(
                                            text = if (tasbihCount >= 100) "إعادة" else "سبّح (+1)",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showCityPicker) {
        PrayerCityPickerDialog(
            selectedCityName = settings.cityName,
            onSelectCity = {
                showCityPicker = false
                onSelectCity(it)
            },
            onDismiss = { showCityPicker = false }
        )
    }
}

@Composable
private fun QiblaCompassCard(
    qiblaBearing: Float,
    deviceAzimuth: Float,
    hasSensor: Boolean,
    distanceKm: Int,
    cityName: String
) {
    val customTheme = LocalCustomTheme.current
    val relativeAngle = ((qiblaBearing - deviceAzimuth) + 360f) % 360f
    val animatedAngle by animateFloatAsState(
        targetValue = if (hasSensor) relativeAngle else qiblaBearing,
        animationSpec = tween(durationMillis = 250),
        label = "qibla_needle_angle"
    )
    val isAligned = hasSensor && (abs(relativeAngle) <= 8f || abs(relativeAngle - 360f) <= 8f)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = customTheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isAligned) EmeraldAccent else customTheme.border.copy(alpha = 0.6f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("prayer_qibla_compass_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Explore,
                        contentDescription = "اتجاه القبلة",
                        tint = GoldAccent
                    )
                    Text(
                        text = "اتجاه القبلة الشريفة",
                        color = customTheme.textPrimary,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${qiblaBearing.roundToInt()}° من الشمال",
                    color = GoldAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier.size(176.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.minDimension / 2f - 12f

                    // Outer compass ring
                    drawCircle(
                        color = GoldAccent.copy(alpha = 0.25f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 4f)
                    )
                    drawCircle(
                        color = Color(0xFF132238),
                        radius = radius - 6f,
                        center = center
                    )

                    // Cardinal tick marks
                    for (deg in 0 until 360 step 30) {
                        rotate(degrees = deg.toFloat(), pivot = center) {
                            val isMajor = deg % 90 == 0
                            drawLine(
                                color = if (deg == 0) Color(0xFFE57373) else GoldAccent.copy(alpha = if (isMajor) 0.85f else 0.35f),
                                start = Offset(center.x, center.y - radius + 8f),
                                end = Offset(center.x, center.y - radius + if (isMajor) 22f else 15f),
                                strokeWidth = if (isMajor) 4f else 2f,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Qibla directional arrow
                    rotate(degrees = animatedAngle, pivot = center) {
                        val arrowPath = Path().apply {
                            moveTo(center.x, center.y - radius + 24f)
                            lineTo(center.x - 14f, center.y + 8f)
                            lineTo(center.x, center.y - 2f)
                            lineTo(center.x + 14f, center.y + 8f)
                            close()
                        }
                        drawPath(
                            path = arrowPath,
                            color = if (isAligned) EmeraldAccent else GoldAccent
                        )
                    }

                    // Center pivot
                    drawCircle(
                        color = Color.White,
                        radius = 7f,
                        center = center
                    )
                }
            }

            Text(
                text = when {
                    isAligned -> "أنت تتجه الآن نحو القبلة الشريفة"
                    hasSensor -> "حرّك الهاتف أفقياً حتى يتجه السهم للأعلى نحو الكعبة المشرفة"
                    else -> "زاوية القبلة من $cityName هي ${qiblaBearing.roundToInt()}° باتجاه الجنوب الغربي (المسافة $distanceKm كم)"
                },
                color = if (isAligned) EmeraldAccent else customTheme.textSecondary,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = "المسافة إلى مكة المكرمة: $distanceKm كم",
                color = customTheme.textSecondary,
                fontSize = 11.5.sp
            )
        }
    }
}

@Composable
fun PrayerCityPickerDialog(
    selectedCityName: String,
    onSelectCity: (PrayerCityPreset) -> Unit,
    onDismiss: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    var searchQuery by remember { mutableStateOf("") }
    // All countries start folded/collapsed so each country neatly isolates its governorates/cities inside
    var expandedCountryCodes by remember { mutableStateOf(setOf<String>()) }

    val normalizedQuery = searchQuery.trim()
    val filteredGroups = remember(normalizedQuery) {
        if (normalizedQuery.isBlank()) {
            PrayerCityCatalog.countryGroups
        } else {
            PrayerCityCatalog.countryGroups.mapNotNull { group ->
                val countryMatches = group.countryArabic.contains(normalizedQuery, ignoreCase = true)
                val matchedCities = if (countryMatches) {
                    group.cities
                } else {
                    group.cities.filter { city ->
                        city.arabicName.contains(normalizedQuery, ignoreCase = true)
                    }
                }
                if (matchedCities.isEmpty()) null else group.copy(cities = matchedCities)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = customTheme.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "اختر البلد والمحافظة أو المدينة",
                    color = customTheme.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = "اضغط على اسم البلد لعرض محافظاته أو مدنه بتوقيتها الدقيق",
                    color = customTheme.textSecondary,
                    fontSize = 11.5.sp
                )
            }
        },
        text = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "ابحث عن بلد أو محافظة (مثلاً: بغداد، البصرة، كربلاء...)",
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "بحث عن مدينة",
                                tint = GoldAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "مسح البحث",
                                        tint = customTheme.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldAccent,
                            unfocusedBorderColor = customTheme.border,
                            focusedTextColor = customTheme.textPrimary,
                            unfocusedTextColor = customTheme.textPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("prayer_city_search_input")
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                            .testTag("prayer_country_accordion_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredGroups, key = { it.countryCode }) { group ->
                            val isExpanded = normalizedQuery.isNotBlank() ||
                                expandedCountryCodes.contains(group.countryCode)
                            val selectedCityInGroup = group.cities.firstOrNull {
                                it.arabicName == selectedCityName
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = customTheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selectedCityInGroup != null || isExpanded) {
                                        GoldAccent.copy(alpha = 0.55f)
                                    } else {
                                        customTheme.border.copy(alpha = 0.5f)
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    // Collapsible Country Header
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                expandedCountryCodes = if (expandedCountryCodes.contains(group.countryCode)) {
                                                    expandedCountryCodes - group.countryCode
                                                } else {
                                                    expandedCountryCodes + group.countryCode
                                                }
                                            }
                                            .defaultMinSize(minHeight = 48.dp)
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag("prayer_country_header_${group.countryCode}"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Public,
                                                contentDescription = null,
                                                tint = if (selectedCityInGroup != null) GoldAccent else EmeraldAccent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = group.countryArabic,
                                                    color = customTheme.textPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.5.sp
                                                )
                                                val subtitle = if (selectedCityInGroup != null) {
                                                    "${group.formattedCountArabic()} • المختار: ${selectedCityInGroup.arabicName}"
                                                } else {
                                                    group.formattedCountArabic()
                                                }
                                                Text(
                                                    text = subtitle,
                                                    color = if (selectedCityInGroup != null) GoldAccent else customTheme.textSecondary,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        Icon(
                                            imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                            contentDescription = if (isExpanded) {
                                                "طي مدن ${group.countryArabic}"
                                            } else {
                                                "فتح مدن ${group.countryArabic}"
                                            },
                                            tint = GoldAccent
                                        )
                                    }

                                    // Folded / Expandable Inner Governorates & Cities
                                    AnimatedVisibility(visible = isExpanded) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            HorizontalDivider(color = customTheme.border.copy(alpha = 0.4f))
                                            group.cities.forEach { city ->
                                                val selected = city.arabicName == selectedCityName
                                                val tzLabel = remember(city.timeZoneId) {
                                                    formatUtcOffsetLabel(city.timeZoneId)
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (selected) {
                                                        GoldAccent.copy(alpha = 0.2f)
                                                    } else {
                                                        customTheme.surface.copy(alpha = 0.75f)
                                                    },
                                                    border = if (selected) BorderStroke(1.dp, GoldAccent) else null,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable { onSelectCity(city) }
                                                        .defaultMinSize(minHeight = 48.dp)
                                                        .testTag("prayer_city_item_${city.id}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            modifier = Modifier.weight(1f)
                                                        ) {
                                                            Icon(
                                                                imageVector = if (selected) Icons.Filled.Check else Icons.Filled.LocationOn,
                                                                contentDescription = null,
                                                                tint = if (selected) GoldAccent else customTheme.textSecondary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Text(
                                                                text = city.arabicName,
                                                                color = customTheme.textPrimary,
                                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                                fontSize = 13.5.sp
                                                            )
                                                        }
                                                        Text(
                                                            text = tzLabel,
                                                            color = customTheme.textSecondary,
                                                            fontSize = 11.sp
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
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(text = "إغلاق", color = GoldAccent, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private fun formatUtcOffsetLabel(timeZoneId: String): String {
    val tz = runCatching { TimeZone.getTimeZone(timeZoneId) }.getOrDefault(TimeZone.getDefault())
    val offsetMs = tz.getOffset(System.currentTimeMillis())
    val totalMins = offsetMs / 60_000
    val sign = if (totalMins >= 0) "+" else "-"
    val absMins = abs(totalMins)
    val hours = absMins / 60
    val mins = absMins % 60
    return if (mins == 0) "UTC$sign$hours" else String.format(Locale.US, "UTC%s%d:%02d", sign, hours, mins)
}
