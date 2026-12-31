package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.SwipeDown
import androidx.compose.material.icons.filled.SwipeUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CustomThemePalette

enum class UsageHintType(
    val id: String,
    val titleArabic: String,
    val messageArabic: String,
    val icon: ImageVector
) {
    HOME_MODES_AND_SHORTCUTS(
        id = "home_modes_and_shortcuts",
        titleArabic = "الأوضاع والوصول السريع",
        messageArabic = "يظهر اسم الوضع الحالي أسفل اسم التطبيق، ويمكنك إظهار شريط الفئات من الإعدادات والوصول للمفضلة والاشتراكات من الأعلى.",
        icon = Icons.Default.AutoAwesome
    ),
    PLAYER_SWIPE_AND_TOOLS(
        id = "player_swipe_and_tools",
        titleArabic = "تلميحة المشغل والأدوات",
        messageArabic = "اسحب الفيديو للأسفل لتصغيره إلى مكانه مع استمرار التشغيل، واستخدم زر (•••) للتنزيل ونوع الصوت، والزر العائم لقائمة الانتظار.",
        icon = Icons.Default.SwipeDown
    ),
    MINI_PLAYER_SWIPE_UP(
        id = "mini_player_swipe_up",
        titleArabic = "إرجاع الفيديو بالسحب للأعلى",
        messageArabic = "اسحب المشغل المصغر للأعلى لإعادته إلى الشاشة الكاملة، أو اضغط عليه مباشرة.",
        icon = Icons.Default.SwipeUp
    ),
    QUEUE_REORDER_AND_NEXT(
        id = "queue_reorder_and_next",
        titleArabic = "ترتيب قائمة الانتظار",
        messageArabic = "اضغط مطولاً على أي فيديو واسحبه للأعلى أو الأسفل لتغيير ترتيبه؛ وعند إيقاف التكرار سيتم تشغيل الفيديو أسفله تلقائياً.",
        icon = Icons.Default.DragIndicator
    ),
    PLAYER_OVERFLOW_TOOLS(
        id = "player_overflow_tools",
        titleArabic = "الأدوات الإضافية المنفصلة",
        messageArabic = "تم فصل خيارات التنزيل، ونوع الصوت والسرعة، والتشغيل التالي والتكرار، وتفعيل إيماءات الصوت والسطوع لسهولة التحكم.",
        icon = Icons.Default.Tune
    ),
    BLUETOOTH_MANAGER(
        id = "bluetooth_manager",
        titleArabic = "إدارة البلوتوث والأسماء",
        messageArabic = "يمكنك تشغيل وإيقاف البلوتوث من هنا، وتعديل اسم أي جهاز مباشرةً، وتظهر الأجهزة الأكثر اتصالاً أولاً.",
        icon = Icons.Default.BluetoothAudio
    ),
    LOCAL_VIDEOS_ONLY(
        id = "local_videos_only",
        titleArabic = "الفيديوهات المحلية فقط",
        messageArabic = "يعرض هذا القسم الفيديوهات المحلية فقط، ويمكنك إظهارها أو إخفاؤها في الرئيسية والبحث من إعدادات الملفات المحلية.",
        icon = Icons.Default.VideoLibrary
    )
}

@Composable
fun FeatureHintBanner(
    hint: UsageHintType,
    visible: Boolean,
    customTheme: CustomThemePalette,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = customTheme.artistAccent
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
        exit = shrinkVertically(tween(180, easing = FastOutSlowInEasing)) + fadeOut(tween(140)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("feature_hint_${hint.id}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.14f),
                                customTheme.surfaceVariant.copy(alpha = 0.94f)
                            )
                        )
                    )
                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = hint.icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = hint.titleArabic,
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = hint.messageArabic,
                            color = customTheme.textPrimary,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = accent,
                        containerColor = accent.copy(alpha = 0.12f)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("feature_hint_dismiss_${hint.id}")
                ) {
                    Text(
                        text = "فهمت",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
