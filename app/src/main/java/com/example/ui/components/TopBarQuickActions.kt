package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.addons.AddonState
import com.example.addons.AppAddonId
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.YouTubeRed

/**
 * All customizable action buttons that can appear beside the Search button in [YouTubeTopBar].
 * Includes built-in header shortcuts, the Add-ons Store shortcut, and a dedicated button for every store add-on.
 */
enum class TopBarActionId(
    val key: String,
    val titleArabic: String,
    val subtitleArabic: String,
    val testTag: String,
    val addonId: AppAddonId? = null,
    val isAddonSection: Boolean = false
) {
    PRAYER_TIMES(
        key = "prayer_times",
        titleArabic = "مواقيت الصلاة والقبلة",
        subtitleArabic = "عرض أوقات الصلاة واتجاه القبلة والأدعية",
        testTag = "top_bar_prayer_times_button"
    ),
    FAVORITES(
        key = "favorites",
        titleArabic = "المفضلة",
        subtitleArabic = "الوصول السريع إلى المقاطع المفضلة",
        testTag = "top_bar_favorites_button"
    ),
    BLUETOOTH(
        key = "bluetooth",
        titleArabic = "البلوتوث",
        subtitleArabic = "إدارة أجهزة الصوت المتصلة بالبلوتوث",
        testTag = "top_bar_bluetooth_button"
    ),
    SUBSCRIPTIONS(
        key = "subscriptions",
        titleArabic = "الاشتراكات",
        subtitleArabic = "القنوات التي اشتركت بها",
        testTag = "top_bar_subscriptions_button"
    ),
    NOTIFICATIONS(
        key = "notifications",
        titleArabic = "الإشعارات",
        subtitleArabic = "التنبيهات والتحديثات الأخيرة",
        testTag = "notifications_bell_button"
    ),
    PLAYLISTS(
        key = "playlists",
        titleArabic = "قوائم التشغيل",
        subtitleArabic = "تصفح قوائم التشغيل المحفوظة",
        testTag = "top_bar_playlists_button"
    ),
    ADDONS_STORE(
        key = "addons_store",
        titleArabic = "متجر الإضافات",
        subtitleArabic = "فتح متجر الإضافات الاحترافية مباشرة",
        testTag = "top_bar_addons_store_button",
        isAddonSection = true
    ),
    ADDON_PRO_MONTAGE(
        key = "addon_pro_montage_studio",
        titleArabic = "المونتاج والتصميم",
        subtitleArabic = "استوديو المونتاج والقص وتحويل MP3",
        testTag = "top_bar_addon_pro_montage_studio_button",
        addonId = AppAddonId.PRO_MONTAGE_STUDIO,
        isAddonSection = true
    ),
    ADDON_EQUALIZER(
        key = "addon_audio_equalizer",
        titleArabic = "المعادل الصوتي",
        subtitleArabic = "معادل 5 ترددات وتعزيز البيس",
        testTag = "top_bar_addon_audio_equalizer_button",
        addonId = AppAddonId.AUDIO_EQUALIZER,
        isAddonSection = true
    ),
    ADDON_PRIVATE_VAULT(
        key = "addon_private_vault",
        titleArabic = "الخزنة المخفية",
        subtitleArabic = "فتح الخزنة الآمنة المحمية برمز PIN",
        testTag = "top_bar_addon_private_vault_button",
        addonId = AppAddonId.PRIVATE_VAULT,
        isAddonSection = true
    ),
    ADDON_STORAGE_CLEANER(
        key = "addon_smart_storage_cleaner",
        titleArabic = "المنظّف الذكي",
        subtitleArabic = "تنظيف الكاش والملفات المكررة بسرعة",
        testTag = "top_bar_addon_smart_storage_cleaner_button",
        addonId = AppAddonId.SMART_STORAGE_CLEANER,
        isAddonSection = true
    );

    fun iconVector(): ImageVector = when (this) {
        PRAYER_TIMES -> Icons.Default.Mosque
        FAVORITES -> Icons.Default.Favorite
        BLUETOOTH -> Icons.Default.Bluetooth
        SUBSCRIPTIONS -> Icons.Default.Subscriptions
        NOTIFICATIONS -> Icons.Default.Notifications
        PLAYLISTS -> Icons.AutoMirrored.Filled.QueueMusic
        ADDONS_STORE -> Icons.Default.Extension
        ADDON_PRO_MONTAGE -> Icons.Default.AutoFixHigh
        ADDON_EQUALIZER -> Icons.Default.GraphicEq
        ADDON_PRIVATE_VAULT -> Icons.Default.Lock
        ADDON_STORAGE_CLEANER -> Icons.Default.CleaningServices
    }

    fun accentTint(defaultAccent: Color): Color = when (this) {
        PRAYER_TIMES -> Color(0xFFE5C07B)
        FAVORITES -> YouTubeRed
        BLUETOOTH -> SkyBlue
        SUBSCRIPTIONS -> defaultAccent
        NOTIFICATIONS -> defaultAccent
        PLAYLISTS -> defaultAccent
        ADDONS_STORE -> SkyBlue
        ADDON_PRO_MONTAGE -> AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor
        ADDON_EQUALIZER -> AppAddonId.AUDIO_EQUALIZER.accentStartColor
        ADDON_PRIVATE_VAULT -> AppAddonId.PRIVATE_VAULT.accentStartColor
        ADDON_STORAGE_CLEANER -> AppAddonId.SMART_STORAGE_CLEANER.accentStartColor
    }

    companion object {
        val defaultActions: List<TopBarActionId> = listOf(
            FAVORITES,
            BLUETOOTH,
            SUBSCRIPTIONS,
            NOTIFICATIONS,
            PLAYLISTS
        )

        val builtInCatalog: List<TopBarActionId> = entries.filter { !it.isAddonSection }

        val addonCatalog: List<TopBarActionId> = entries.filter { it.isAddonSection && it.addonId?.isComingSoon != true }

        fun fromKey(key: String?): TopBarActionId? =
            entries.firstOrNull { it.key == key }
    }
}

/**
 * Persists user-selected and ordered top bar actions locally in SharedPreferences.
 */
object TopBarActionPreferences {
    private const val PREFS_NAME = "mr_tubi_top_bar_actions_prefs"
    private const val KEY_ORDERED_ACTIONS = "ordered_action_keys_v1"

    fun load(context: Context): List<TopBarActionId> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_ORDERED_ACTIONS)) {
            return TopBarActionId.defaultActions
        }
        val raw = prefs.getString(KEY_ORDERED_ACTIONS, null) ?: return TopBarActionId.defaultActions
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
            .mapNotNull { TopBarActionId.fromKey(it.trim()) }
            .filterNot { it.addonId?.isComingSoon == true }
            .distinct()
    }

    fun save(context: Context, actions: List<TopBarActionId>) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val serialized = actions.distinct().joinToString(",") { it.key }
        prefs.edit().putString(KEY_ORDERED_ACTIONS, serialized).apply()
    }

    fun reset(context: Context): List<TopBarActionId> {
        save(context, TopBarActionId.defaultActions)
        return TopBarActionId.defaultActions
    }
}

/**
 * Interactive Customization Dialog opened by long-pressing any action button next to Search
 * (or Search itself) in [YouTubeTopBar]. Allows adding, hiding, reordering, and resetting buttons,
 * including the Add-ons Store shortcut and a dedicated shortcut for every Add-on.
 */
@Composable
fun TopBarCustomizeDialog(
    enabledActions: List<TopBarActionId>,
    addonStates: Map<AppAddonId, AddonState> = emptyMap(),
    onUpdateActions: (List<TopBarActionId>) -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accent = customTheme.artistAccent

    fun toggleAction(action: TopBarActionId, enabled: Boolean) {
        val updated = if (enabled) {
            if (action in enabledActions) enabledActions else enabledActions + action
        } else {
            enabledActions.filterNot { it == action }
        }
        onUpdateActions(updated)
    }

    fun moveAction(action: TopBarActionId, delta: Int) {
        val idx = enabledActions.indexOf(action)
        val target = idx + delta
        if (idx < 0 || target !in enabledActions.indices) return
        val mutable = enabledActions.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        onUpdateActions(mutable)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = customTheme.surface,
                border = BorderStroke(1.2.dp, customTheme.border),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("top_bar_customize_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "تخصيص أزرار الشريط العلوي",
                                    color = customTheme.textPrimary,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "أضف أو أخفِ أو رتّب الأزرار بجانب زر البحث (${enabledActions.size} مفعّل)",
                                    color = customTheme.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("top_bar_customize_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق قائمة التخصيص",
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = customTheme.border)

                    // Scrollable Sections (uses weight(1f, fill = false) so Header & Footer stay pinned on all screen heights)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Active order preview / quick reorder section
                        if (enabledActions.isNotEmpty()) {
                            Text(
                                text = "الأزرار المعروضة حالياً (اضغط ↑ ↓ للترتيب)",
                                color = accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                enabledActions.forEachIndexed { index, action ->
                                    CustomizeActionRow(
                                        action = action,
                                        isEnabled = true,
                                        orderIndex = index,
                                        totalEnabled = enabledActions.size,
                                        addonState = action.addonId?.let { addonStates[it] },
                                        accent = accent,
                                        onToggle = { checked -> toggleAction(action, checked) },
                                        onMoveUp = { moveAction(action, -1) },
                                        onMoveDown = { moveAction(action, +1) }
                                    )
                                }
                            }
                        }

                        // Remaining available Add-ons Store & Add-ons not yet added
                        val availableAddons = TopBarActionId.addonCatalog.filterNot { it in enabledActions }
                        if (availableAddons.isNotEmpty()) {
                            HorizontalDivider(color = customTheme.border.copy(alpha = 0.6f))
                            Text(
                                text = "متجر الإضافات والإضافات المتاحة للإضافة",
                                color = accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableAddons.forEach { action ->
                                    CustomizeActionRow(
                                        action = action,
                                        isEnabled = false,
                                        orderIndex = -1,
                                        totalEnabled = enabledActions.size,
                                        addonState = action.addonId?.let { addonStates[it] },
                                        accent = accent,
                                        onToggle = { checked -> toggleAction(action, checked) },
                                        onMoveUp = {},
                                        onMoveDown = {}
                                    )
                                }
                            }
                        }

                        // Remaining hidden Built-in buttons
                        val hiddenBuiltIn = TopBarActionId.builtInCatalog.filterNot { it in enabledActions }
                        if (hiddenBuiltIn.isNotEmpty()) {
                            HorizontalDivider(color = customTheme.border.copy(alpha = 0.6f))
                            Text(
                                text = "أزرار أساسية مخفية",
                                color = customTheme.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                hiddenBuiltIn.forEach { action ->
                                    CustomizeActionRow(
                                        action = action,
                                        isEnabled = false,
                                        orderIndex = -1,
                                        totalEnabled = enabledActions.size,
                                        addonState = null,
                                        accent = accent,
                                        onToggle = { checked -> toggleAction(action, checked) },
                                        onMoveUp = {},
                                        onMoveDown = {}
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = customTheme.border)

                    // Footer Buttons: Reset Default + Done
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onResetDefault,
                            border = BorderStroke(1.dp, customTheme.border),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("top_bar_customize_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = null,
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "الافتراضي",
                                color = customTheme.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("top_bar_customize_done_button")
                        ) {
                            Text(
                                text = "تم",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomizeActionRow(
    action: TopBarActionId,
    isEnabled: Boolean,
    orderIndex: Int,
    totalEnabled: Int,
    addonState: AddonState?,
    accent: Color,
    onToggle: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val tint = action.accentTint(accent)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isEnabled) accent.copy(alpha = 0.08f) else customTheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isEnabled) accent.copy(alpha = 0.35f) else customTheme.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable { onToggle(!isEnabled) }
            .testTag("top_bar_custom_row_${action.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = action.iconVector(),
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = action.titleArabic,
                        color = customTheme.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (action.addonId != null) {
                        val isActive = addonState?.isActive == true
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isActive) Color(0xFF10B981).copy(alpha = 0.16f) else customTheme.surface,
                            border = BorderStroke(
                                0.6.dp,
                                if (isActive) Color(0xFF10B981) else customTheme.border
                            )
                        ) {
                            Text(
                                text = if (isActive) "مفعّلة" else "بالمتجر",
                                color = if (isActive) Color(0xFF059669) else customTheme.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = action.subtitleArabic,
                    color = customTheme.textSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isEnabled && totalEnabled > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = orderIndex > 0,
                        modifier = Modifier.testTag("top_bar_custom_move_up_${action.key}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "تحريك لأعلى",
                            tint = if (orderIndex > 0) accent else customTheme.textSecondary.copy(alpha = 0.3f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = orderIndex < totalEnabled - 1,
                        modifier = Modifier.testTag("top_bar_custom_move_down_${action.key}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "تحريك لأسفل",
                            tint = if (orderIndex < totalEnabled - 1) accent else customTheme.textSecondary.copy(alpha = 0.3f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Switch(
                checked = isEnabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accent
                ),
                modifier = Modifier.testTag("top_bar_custom_toggle_${action.key}")
            )
        }
    }
}
