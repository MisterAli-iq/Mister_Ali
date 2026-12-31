package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.RahmaCatalog
import com.example.data.cache.AppCacheManager
import com.example.model.AppNotification
import com.example.model.YouTubeChannelSummary
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.delay

@Composable
fun NotificationsPopupDialog(
    notifications: List<AppNotification>,
    unreadCount: Int,
    onNotificationClick: (AppNotification) -> Unit,
    onMarkAllRead: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentBlue = customTheme.artistAccent

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = customTheme.surface,
            border = BorderStroke(0.9.dp, customTheme.border),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(min = 240.dp, max = 560.dp)
                .testTag("notifications_popup_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(accentBlue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = null,
                                tint = accentBlue,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "الإشعارات",
                                color = customTheme.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (unreadCount > 0) {
                                Text(
                                    text = "$unreadCount إشعارات غير مقروءة",
                                    color = accentBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (unreadCount > 0) {
                            TextButton(
                                onClick = onMarkAllRead,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("notifications_mark_all_read_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DoneAll,
                                    contentDescription = null,
                                    tint = accentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "قراءة الكل",
                                    color = accentBlue,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("notifications_popup_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق الإشعارات",
                                tint = customTheme.textSecondary
                            )
                        }
                    }
                }

                HorizontalDivider(color = customTheme.border.copy(alpha = 0.7f))

                if (notifications.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = null,
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "لا توجد إشعارات جديدة",
                                color = customTheme.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "ستظهر هنا تنبيهات الفيديوهات والإصدارات الجديدة فور توفرها.",
                                color = customTheme.textSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val revealedNotificationsCount = rememberProgressiveVisibleCount(
                        totalCount = notifications.size,
                        resetKey = "notifications_popup"
                    )
                    val progressiveNotifications = remember(notifications, revealedNotificationsCount) {
                        notifications.take(revealedNotificationsCount)
                    }
                    LazyColumn(
                        flingBehavior = rememberSmoothFlingBehavior(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notifications_popup_list")
                    ) {
                        items(
                            items = progressiveNotifications,
                            key = { it.id },
                            contentType = { "popup_notification_card" }
                        ) { notif ->
                            val isUnread = !notif.isRead
                            ProgressiveRevealBox {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onNotificationClick(notif)
                                        onDismiss()
                                    }
                                    .testTag("notification_card_${notif.id}"),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isUnread) {
                                        accentBlue.copy(alpha = if (customTheme.isDark) 0.14f else 0.08f)
                                    } else {
                                        customTheme.surfaceVariant.copy(alpha = 0.55f)
                                    }
                                ),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = 0.7.dp,
                                    color = if (isUnread) accentBlue.copy(alpha = 0.5f) else customTheme.border
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 78.dp, height = 50.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF1C1C1C))
                                            .border(0.6.dp, accentBlue.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!notif.thumbnailUrl.isNullOrBlank()) {
                                            val sizedThumb = AppCacheManager.rememberSizedImageModel(
                                                rawUrl = notif.thumbnailUrl,
                                                widthDp = 84,
                                                heightDp = 54,
                                                compactCard = true
                                            )
                                            AsyncImage(
                                                model = sizedThumb ?: notif.thumbnailUrl,
                                                contentDescription = notif.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Image(
                                                painter = painterResource(id = R.drawable.mrtubi_app_icon_1795338076767),
                                                contentDescription = notif.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        if (notif.songId != null || !notif.linkedUrl.isNullOrBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xAA000000)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = notif.title,
                                                color = customTheme.textPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isUnread) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(accentBlue)
                                                )
                                            }
                                        }

                                        if (notif.message.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = notif.message,
                                                color = customTheme.textSecondary,
                                                fontSize = 11.5.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(5.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = notif.timestamp,
                                                color = accentBlue,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            if (notif.songId != null || !notif.linkedUrl.isNullOrBlank()) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = "تشغيل",
                                                        color = YouTubeRed,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Default.PlayArrow,
                                                        contentDescription = null,
                                                        tint = YouTubeRed,
                                                        modifier = Modifier.size(13.dp)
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
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsPopupDialog(
    subscribedChannels: List<YouTubeChannelSummary>,
    onOpenChannel: (YouTubeChannelSummary) -> Unit,
    onUnsubscribe: (YouTubeChannelSummary) -> Unit,
    onRefresh: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent
    val verifiedBlue = if (customTheme.isDark) SkyBlueLight else SkyBlue

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = customTheme.surface,
            border = BorderStroke(0.9.dp, customTheme.border),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(min = 240.dp, max = 560.dp)
                .testTag("subscriptions_popup_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Subscriptions,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "الاشتراكات (${subscribedChannels.size})",
                                color = customTheme.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "القنوات التي قمت بالاشتراك فيها",
                                color = customTheme.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("subscriptions_popup_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق الاشتراكات",
                            tint = customTheme.textSecondary
                        )
                    }
                }

                HorizontalDivider(color = customTheme.border.copy(alpha = 0.7f))

                val subsPullState = rememberPullToRefreshState()
                var isSubsRefreshing by remember { mutableStateOf(false) }
                LaunchedEffect(isSubsRefreshing) {
                    if (isSubsRefreshing) {
                        delay(500)
                        isSubsRefreshing = false
                    }
                }

                PullToRefreshBox(
                    isRefreshing = isSubsRefreshing,
                    onRefresh = {
                        isSubsRefreshing = true
                        onRefresh()
                    },
                    state = subsPullState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subscriptions_pull_refresh")
                ) {
                if (subscribedChannels.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 42.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Subscriptions,
                                contentDescription = null,
                                tint = customTheme.textSecondary,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "لا توجد اشتراكات حالياً",
                                color = customTheme.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "اضغط على زر «اشتراك» داخل أي قناة أو مشغل فيديو لتظهر قنواتك المفضلة هنا.",
                                color = customTheme.textSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val revealedChannelsCount = rememberProgressiveVisibleCount(
                        totalCount = subscribedChannels.size,
                        resetKey = "subscriptions_popup"
                    )
                    val progressiveChannels = remember(subscribedChannels, revealedChannelsCount) {
                        subscribedChannels.take(revealedChannelsCount)
                    }
                    LazyColumn(
                        flingBehavior = rememberSmoothFlingBehavior(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("subscriptions_popup_list")
                    ) {
                        items(
                            items = progressiveChannels,
                            key = { ch -> ch.channelId.ifBlank { ch.handle }.ifBlank { ch.title } },
                            contentType = { "subscribed_channel_row" }
                        ) { channel ->
                            val tagSuffix = channel.channelId.ifBlank { channel.handle }.ifBlank { channel.title }
                            val isOfficial = RahmaCatalog.isOfficialRahmaChannelName(channel.title, channel.handle) ||
                                RahmaCatalog.isOfficialBasimChannelName(channel.title, channel.handle)
                            val metaLine = listOfNotNull(
                                channel.handle.takeIf { it.isNotBlank() },
                                channel.subscriberCountText.takeIf { it.isNotBlank() },
                                channel.videoCountText.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")

                            ProgressiveRevealBox {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDismiss()
                                        onOpenChannel(channel)
                                    }
                                    .testTag("subscription_channel_card_$tagSuffix"),
                                colors = CardDefaults.cardColors(containerColor = customTheme.surfaceVariant.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(0.7.dp, customTheme.border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PublisherAvatar(
                                        avatarUrl = channel.avatarUrl,
                                        channelName = channel.title.ifBlank { "القناة" },
                                        size = 44.dp,
                                        borderColor = accentColor,
                                        borderWidth = 1.4.dp
                                    )

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = channel.title.ifBlank { channel.handle.ifBlank { "قناة يوتيوب" } },
                                                color = customTheme.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (isOfficial) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.Default.Verified,
                                                    contentDescription = "قناة موثقة",
                                                    tint = verifiedBlue,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                        if (metaLine.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = metaLine,
                                                color = customTheme.textSecondary,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            onDismiss()
                                            onOpenChannel(channel)
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("subscription_open_button_$tagSuffix")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "فتح القناة",
                                            tint = accentColor,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { onUnsubscribe(channel) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("subscription_unsubscribe_button_$tagSuffix")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsOff,
                                            contentDescription = "إلغاء الاشتراك",
                                            tint = customTheme.textSecondary,
                                            modifier = Modifier.size(19.dp)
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
}
