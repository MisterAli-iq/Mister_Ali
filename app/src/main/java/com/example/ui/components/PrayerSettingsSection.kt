package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.prayer.PerPrayerConfig
import com.example.prayer.PrayerCalculationMethod
import com.example.prayer.PrayerCityPreset
import com.example.prayer.PrayerEntryAction
import com.example.prayer.PrayerLiveStreamSource
import com.example.prayer.PrayerMuezzin
import com.example.prayer.PrayerName
import com.example.prayer.PrayerOverlayBackground
import com.example.prayer.PrayerPauseDuration
import com.example.prayer.PrayerSettings
import com.example.ui.screens.PrayerCityPickerDialog
import com.example.ui.theme.LocalCustomTheme
import java.util.Locale
import kotlin.math.roundToInt

private val SettingsGold = Color(0xFFE5C07B)
private val SettingsEmerald = Color(0xFF2EA87E)

@Composable
fun PrayerSettingsSection(
    settings: PrayerSettings,
    onUpdateSettings: ((PrayerSettings) -> PrayerSettings) -> Unit,
    onSelectCity: (PrayerCityPreset) -> Unit,
    onDetectLocation: () -> Unit,
    onTestPreviewNow: () -> Unit,
    onTestAdhanAudioNow: () -> Unit,
    onOpenPrayerTimesScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    var showCityPicker by remember { mutableStateOf(false) }
    var editingPrayer by remember { mutableStateOf<PrayerName?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            onDetectLocation()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("prayer_settings_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Master Enable Toggle
        PrayerSettingToggleRow(
            title = "تفعيل إيقاف الفيديو وقت الصلاة",
            subtitle = "إيقاف تلقائي للفيديو والشورتس والصوت في الخلفية عند دخول وقت الصلاة مع حفظ موضع التشغيل",
            checked = settings.enabled,
            testTag = "prayer_master_toggle",
            onCheckedChange = { enabled -> onUpdateSettings { it.copy(enabled = enabled) } }
        )

        // Action Row: Test Feature Now & Open Prayer/Qibla Screen
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onTestPreviewNow,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SettingsGold,
                    contentColor = Color(0xFF101824)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("prayer_settings_test_now_button")
            ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "تجربة الميزة الآن",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onOpenPrayerTimesScreen,
                border = BorderStroke(1.dp, SettingsGold.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("prayer_settings_open_screen_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Explore,
                    contentDescription = null,
                    tint = SettingsGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "المواقيت والقبلة",
                    color = customTheme.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        OutlinedButton(
            onClick = onTestAdhanAudioNow,
            border = BorderStroke(1.dp, SettingsEmerald.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("prayer_settings_test_adhan_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = null,
                tint = SettingsEmerald,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "معاينة النافذة وسماع الأذان مباشرة",
                color = customTheme.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }

        HorizontalDivider(color = customTheme.border.copy(alpha = 0.5f))

        // 1. City & Calculation Method (Offline Ready)
        Text(
            text = "المدينة وطريقة الحساب (تعمل بدون إنترنت)",
            color = SettingsGold,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showCityPicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("prayer_settings_select_city_button")
            ) {
                Icon(imageVector = Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = settings.cityName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 12.5.sp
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
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("prayer_settings_auto_location_button")
            ) {
                Icon(imageVector = Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "تحديد تلقائي",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 12.5.sp
                )
            }
        }

        PrayerChipSelectorRow(
            label = "طريقة حساب مواقيت الصلاة",
            items = PrayerCalculationMethod.entries,
            selected = settings.calculationMethod,
            labelOf = { it.arabicLabel },
            onSelect = { method -> onUpdateSettings { it.copy(calculationMethod = method) } }
        )

        HorizontalDivider(color = customTheme.border.copy(alpha = 0.5f))

        // 2. Per-Prayer Switches & Custom Overrides
        Text(
            text = "الصلوات المشمولة وتخصيص كل صلاة",
            color = SettingsGold,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold
        )
        PrayerName.entries.forEach { prayer ->
            val config = settings.perPrayerConfigs[prayer] ?: PerPrayerConfig()
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = customTheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "صلاة ${prayer.arabicName}",
                            color = customTheme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        val customSummary = buildString {
                            append(config.customAction?.arabicLabel ?: "الإجراء الافتراضي")
                            append(" • ")
                            append(config.customPauseDuration?.arabicLabel ?: "المدة الافتراضية")
                        }
                        Text(
                            text = customSummary,
                            color = customTheme.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { editingPrayer = prayer },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("prayer_customize_${prayer.name.lowercase(Locale.US)}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "تخصيص ${prayer.arabicName}",
                                tint = SettingsGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "تخصيص", color = SettingsGold, fontSize = 12.sp)
                        }
                        Switch(
                            checked = config.enabled,
                            onCheckedChange = { isOn ->
                                onUpdateSettings { current ->
                                    val map = current.perPrayerConfigs.toMutableMap()
                                    map[prayer] = (map[prayer] ?: PerPrayerConfig()).copy(enabled = isOn)
                                    current.copy(perPrayerConfigs = map)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = SettingsEmerald),
                            modifier = Modifier.testTag("prayer_settings_switch_${prayer.name.lowercase(Locale.US)}")
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = customTheme.border.copy(alpha = 0.5f))

        // 3. Pre-Adhan Reminder, Default Action, Pause Duration & Auto-Resume
        PrayerChipSelectorRow(
            label = "تنبيه قبل الأذان",
            items = listOf(0, 5, 10),
            selected = settings.preAdhanReminderMinutes,
            labelOf = { mins -> if (mins == 0) "إيقاف" else "قبل $mins دقائق" },
            onSelect = { mins -> onUpdateSettings { it.copy(preAdhanReminderMinutes = mins) } }
        )

        PrayerChipSelectorRow(
            label = "الإجراء الافتراضي عند دخول وقت الصلاة",
            items = PrayerEntryAction.entries,
            selected = settings.defaultEntryAction,
            labelOf = { it.arabicLabel },
            onSelect = { action -> onUpdateSettings { it.copy(defaultEntryAction = action) } }
        )

        PrayerChipSelectorRow(
            label = "مدة الإيقاف المؤقت",
            items = PrayerPauseDuration.entries,
            selected = settings.defaultPauseDuration,
            labelOf = { it.arabicLabel },
            onSelect = { dur -> onUpdateSettings { it.copy(defaultPauseDuration = dur) } }
        )

        PrayerSettingToggleRow(
            title = "الاستئناف التلقائي بعد الأذان أو انتهاء مدة الإيقاف",
            subtitle = "العودة للفيديو نفسه واستئناف التشغيل من نفس الموضع مع رفع الصوت تدريجياً",
            checked = settings.autoResumeAfterAdhanOrPause,
            testTag = "prayer_auto_resume_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(autoResumeAfterAdhanOrPause = v) } }
        )

        HorizontalDivider(color = customTheme.border.copy(alpha = 0.5f))

        // 4. Adhan Audio Settings
        Text(
            text = "إعدادات صوت الأذان",
            color = SettingsGold,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold
        )
        PrayerChipSelectorRow(
            label = "اختيار المؤذن",
            items = PrayerMuezzin.entries,
            selected = settings.selectedMuezzin,
            labelOf = { it.arabicName },
            onSelect = { m -> onUpdateSettings { it.copy(selectedMuezzin = m) } }
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "مستوى صوت الأذان",
                    color = customTheme.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${settings.adhanVolumePercent}%",
                    color = SettingsGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Slider(
                value = settings.adhanVolumePercent.toFloat(),
                onValueChange = { value ->
                    onUpdateSettings { it.copy(adhanVolumePercent = value.roundToInt().coerceIn(10, 100)) }
                },
                valueRange = 10f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = SettingsGold,
                    activeTrackColor = SettingsGold
                ),
                modifier = Modifier.testTag("prayer_adhan_volume_slider")
            )
        }

        PrayerChipSelectorRow(
            label = "طول الأذان",
            items = listOf(true, false),
            selected = settings.playFullAdhan,
            labelOf = { full -> if (full) "تشغيل الأذان كاملاً" else "بداية الأذان فقط" },
            onSelect = { full -> onUpdateSettings { it.copy(playFullAdhan = full) } }
        )

        PrayerSettingToggleRow(
            title = "تجاوز وضع الصامت أثناء الأذان",
            subtitle = "استخدام قناة المنبه لتشغيل الأذان حتى لو كان الهاتف صامتاً",
            checked = settings.overrideSilentMode,
            testTag = "prayer_override_silent_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(overrideSilentMode = v) } }
        )

        HorizontalDivider(color = customTheme.border.copy(alpha = 0.5f))

        // 5. Karbala Live Stream Settings
        Text(
            text = "إعدادات البث المباشر من كربلاء",
            color = SettingsGold,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold
        )
        PrayerChipSelectorRow(
            label = "البث المباشر المفضل",
            items = PrayerLiveStreamSource.entries,
            selected = settings.preferredLiveStream,
            labelOf = { it.arabicName },
            onSelect = { src -> onUpdateSettings { it.copy(preferredLiveStream = src) } }
        )

        PrayerChipSelectorRow(
            label = "وضع تشغيل البث المباشر",
            items = listOf(false, true),
            selected = settings.liveStreamAudioOnly,
            labelOf = { audioOnly -> if (audioOnly) "صوت فقط" else "فيديو مباشر" },
            onSelect = { audioOnly -> onUpdateSettings { it.copy(liveStreamAudioOnly = audioOnly) } }
        )

        PrayerChipSelectorRow(
            label = "مدة تشغيل البث المباشر قبل العودة للفيديو",
            items = listOf(5, 10, 15, 20, 30, 0),
            selected = settings.liveStreamDurationMinutes,
            labelOf = { mins -> if (mins == 0) "حتى الاستئناف اليدوي" else "$mins دقيقة" },
            onSelect = { mins -> onUpdateSettings { it.copy(liveStreamDurationMinutes = mins) } }
        )

        HorizontalDivider(color = customTheme.border.copy(alpha = 0.5f))

        // 6. Visuals, Duas, Notifications, DND, Occasions & Call Deferral
        Text(
            text = "المظهر، الأدعية، الإشعارات والحماية الذكية",
            color = SettingsGold,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold
        )

        PrayerChipSelectorRow(
            label = "خلفية نافذة الصلاة",
            items = PrayerOverlayBackground.entries,
            selected = settings.overlayBackground,
            labelOf = { it.arabicLabel },
            onSelect = { bg -> onUpdateSettings { it.copy(overlayBackground = bg) } }
        )

        PrayerSettingToggleRow(
            title = "تخفيف إضاءة الشاشة أثناء الأذان",
            subtitle = "خفض سطوع الشاشة مؤقتاً أثناء الأذان وإعادته تلقائياً بعد الانتهاء",
            checked = settings.dimScreenDuringAdhan,
            testTag = "prayer_dim_screen_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(dimScreenDuringAdhan = v) } }
        )

        PrayerSettingToggleRow(
            title = "دعاء ما بعد الأذان (مكتوب)",
            subtitle = "عرض دعاء بعد الأذان داخل نافذة الصلاة",
            checked = settings.postAdhanDuaEnabled,
            testTag = "prayer_post_dua_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(postAdhanDuaEnabled = v) } }
        )

        PrayerSettingToggleRow(
            title = "تشغيل دعاء ما بعد الأذان صوتياً تلقائياً",
            subtitle = "تشغيل الصوت المسجّل المحمّل للدعاء (أو القراءة النصية) بعد انتهاء الأذان مباشرة",
            checked = settings.postAdhanDuaAudioEnabled,
            testTag = "prayer_post_dua_audio_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(postAdhanDuaAudioEnabled = v) } }
        )

        PrayerSettingToggleRow(
            title = "تعقيبات قصيرة بعد الصلاة",
            subtitle = "إظهار تسبيح الزهراء (ع) والتعقيبات القصيرة بعد الأذان",
            checked = settings.postPrayerTaqibatEnabled,
            testTag = "prayer_taqibat_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(postPrayerTaqibatEnabled = v) } }
        )

        PrayerSettingToggleRow(
            title = "تشغيل الأذان تلقائياً حتى لو لم تدخل التطبيق",
            subtitle = "تفعيل الأذان بالوقت الدقيق في الخلفية حتى عند إغلاق التطبيق أو قفل الشاشة",
            checked = settings.backgroundAdhanEnabled,
            testTag = "prayer_settings_bg_adhan_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(backgroundAdhanEnabled = v) } }
        )

        PrayerSettingToggleRow(
            title = "إشعارات الصلاة حتى عند إغلاق التطبيق",
            subtitle = "إرسال تنبيه في الخلفية عند دخول وقت الصلاة وقبل الأذان",
            checked = settings.backgroundNotificationEnabled,
            testTag = "prayer_bg_notification_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(backgroundNotificationEnabled = v) } }
        )

        PrayerSettingToggleRow(
            title = "اهتزاز لطيف مع تنبيه الصلاة",
            subtitle = "تشغيل اهتزاز خفيف عند دخول وقت الصلاة والإشعارات",
            checked = settings.vibrateOnPrayerAlert,
            testTag = "prayer_vibrate_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(vibrateOnPrayerAlert = v) } }
        )

        PrayerSettingToggleRow(
            title = "وضع عدم الإزعاج داخل التطبيق",
            subtitle = "كتم أصوات الفيديو والتطبيق بالكامل أثناء الأذان ومدة الإيقاف المؤقت",
            checked = settings.dndMuteAppDuringPrayer,
            testTag = "prayer_dnd_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(dndMuteAppDuringPrayer = v) } }
        )

        PrayerSettingToggleRow(
            title = "تنبيه المناسبات الدينية",
            subtitle = "عرض تذكير بالمناسبات الدينية مع اقتراح دعاء أو بث مباشر مناسب",
            checked = settings.religiousOccasionsAlertEnabled,
            testTag = "prayer_occasions_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(religiousOccasionsAlertEnabled = v) } }
        )

        PrayerSettingToggleRow(
            title = "تأجيل الأذان أثناء المكالمة الجارية",
            subtitle = "إذا كانت هناك مكالمة صوتية جارية، يؤجَّل تشغيل الأذان تلقائياً حتى انتهائها",
            checked = settings.deferAdhanDuringPhoneCall,
            testTag = "prayer_defer_call_toggle",
            onCheckedChange = { v -> onUpdateSettings { it.copy(deferAdhanDuringPhoneCall = v) } }
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SettingsGold.copy(alpha = 0.1f),
            border = BorderStroke(1.dp, SettingsGold.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "ملاحظة: يمكنك إضافة ويدجت «الصلاة القادمة» على الشاشة الرئيسية لهاتفك من قائمة الويدجتس لمتابعة الوقت المتبقي والتاريخ الهجري مباشرة. تستمر التنزيلات في الخلفية دون انقطاع أثناء وقت الصلاة.",
                color = customTheme.textSecondary,
                fontSize = 11.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(12.dp)
            )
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

    val targetPrayer = editingPrayer
    if (targetPrayer != null) {
        val currentConfig = settings.perPrayerConfigs[targetPrayer] ?: PerPrayerConfig()
        PerPrayerCustomDialog(
            prayer = targetPrayer,
            config = currentConfig,
            onSave = { updatedConfig ->
                editingPrayer = null
                onUpdateSettings { current ->
                    val map = current.perPrayerConfigs.toMutableMap()
                    map[targetPrayer] = updatedConfig
                    current.copy(perPrayerConfigs = map)
                }
            },
            onDismiss = { editingPrayer = null }
        )
    }
}

@Composable
private fun PrayerSettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val customTheme = LocalCustomTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                color = customTheme.textPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = customTheme.textSecondary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SettingsEmerald
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun <T> PrayerChipSelectorRow(
    label: String,
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    val customTheme = LocalCustomTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            color = customTheme.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { item ->
                val isSelected = item == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(item) },
                    label = {
                        Text(
                            text = labelOf(item),
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SettingsGold.copy(alpha = 0.24f),
                        selectedLabelColor = SettingsGold
                    ),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }
    }
}

@Composable
private fun PerPrayerCustomDialog(
    prayer: PrayerName,
    config: PerPrayerConfig,
    onSave: (PerPrayerConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    var selectedAction by remember(prayer, config) { mutableStateOf(config.customAction) }
    var selectedDuration by remember(prayer, config) { mutableStateOf(config.customPauseDuration) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = customTheme.surface,
        title = {
            Text(
                text = "تخصيص صلاة ${prayer.arabicName}",
                color = customTheme.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PrayerChipSelectorRow(
                    label = "الإجراء عند دخول صلاة ${prayer.arabicName}",
                    items = listOf<PrayerEntryAction?>(null) + PrayerEntryAction.entries,
                    selected = selectedAction,
                    labelOf = { it?.arabicLabel ?: "حسب الإعداد الافتراضي" },
                    onSelect = { selectedAction = it }
                )
                PrayerChipSelectorRow(
                    label = "مدة الإيقاف المؤقت لصلاة ${prayer.arabicName}",
                    items = listOf<PrayerPauseDuration?>(null) + PrayerPauseDuration.entries,
                    selected = selectedDuration,
                    labelOf = { it?.arabicLabel ?: "حسب الإعداد الافتراضي" },
                    onSelect = { selectedDuration = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        config.copy(
                            customAction = selectedAction,
                            customPauseDuration = selectedDuration
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SettingsGold,
                    contentColor = Color(0xFF101824)
                )
            ) {
                Text(text = "حفظ التخصيص", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "إلغاء", color = customTheme.textSecondary)
            }
        }
    )
}
