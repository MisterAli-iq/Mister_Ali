package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.addons.AddonState
import com.example.addons.AppAddonId
import com.example.model.ArtistMode
import com.example.model.SearchSuggestionItem
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.YouTubeRed

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YouTubeTopBar(
    unreadNotificationsCount: Int,
    subscriptionsCount: Int = 0,
    favoritesCount: Int = 0,
    playlistsCount: Int = 0,
    artistMode: ArtistMode = ArtistMode.NEUTRAL,
    isBluetoothConnected: Boolean = false,
    isSearchExpanded: Boolean = false,
    searchQuery: String = "",
    searchSuggestions: List<SearchSuggestionItem> = emptyList(),
    onSearchToggleClick: () -> Unit = {},
    onCloseSearch: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onSearchSubmit: (String) -> Unit = {},
    onVoiceSearchClick: () -> Unit = {},
    onDeleteSearchHistoryItem: (String) -> Unit = {},
    onClearSearchHistory: () -> Unit = {},
    onNotificationClick: () -> Unit,
    onSubscriptionsClick: () -> Unit = {},
    onFavoritesClick: () -> Unit = {},
    onPlaylistsClick: () -> Unit = {},
    onBluetoothClick: () -> Unit = {},
    onPrayerTimesClick: () -> Unit = {},
    enabledActions: List<TopBarActionId>? = null,
    addonStates: Map<AppAddonId, AddonState> = emptyMap(),
    onUpdateEnabledActions: ((List<TopBarActionId>) -> Unit)? = null,
    onAddonsStoreClick: () -> Unit = {},
    onAddonClick: (AppAddonId) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    val activeAccent = customTheme.artistAccent
    val secondaryAccent = customTheme.secondaryAccent
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val searchFocusRequester = remember { FocusRequester() }
    var showCustomizeDialog by remember { mutableStateOf(false) }
    var localEnabledActions by remember { mutableStateOf(TopBarActionId.defaultActions) }
    val activeActions = enabledActions ?: localEnabledActions

    fun updateActions(next: List<TopBarActionId>) {
        localEnabledActions = next
        onUpdateEnabledActions?.invoke(next)
    }

    val openCustomizeMenu: () -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        showCustomizeDialog = true
    }

    BackHandler(enabled = isSearchExpanded) {
        onCloseSearch()
    }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(customTheme.background)
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .animateContentSize(animationSpec = tween(200, easing = FastOutSlowInEasing))
            .testTag("youtube_top_bar")
    ) {
        if (!isSearchExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Brand Logo & App Name + Compact Mode Label directly below
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("app_logo_header")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp, 22.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(activeAccent, secondaryAccent)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "✪Mr. Tubi",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Column(verticalArrangement = Arrangement.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "✪Mr. ",
                                color = customTheme.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                                maxLines = 1
                            )
                            Text(
                                text = "Tubi",
                                color = activeAccent,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.4).sp,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.height(1.dp))
                        val modeColor = if (artistMode == ArtistMode.NEUTRAL) {
                            customTheme.textSecondary
                        } else {
                            activeAccent
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(modeColor.copy(alpha = 0.10f))
                                .border(0.5.dp, modeColor.copy(alpha = 0.30f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                .testTag("top_bar_artist_badge")
                        ) {
                            Text(
                                text = artistMode.titleArabic,
                                color = modeColor,
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Compact Top Bar Buttons (Left -> Right):
                // Search FIRST (pinned) + customizable actions beside it (long-press any button to customize)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        // 1. Search Button FIRST (far-left outer edge; long-press also opens customization menu)
                        TopBarLongPressSlot(
                            onClick = onSearchToggleClick,
                            onLongClick = openCustomizeMenu,
                            modifier = Modifier.testTag("top_bar_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "بحث",
                                tint = customTheme.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Vertical separator "|" to visually separate Search from the customizable tools
                        if (activeActions.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .width(1.5.dp)
                                    .height(18.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(customTheme.textSecondary.copy(alpha = 0.45f))
                                    .testTag("top_bar_search_divider")
                            )
                        }

                        // 2. Customizable Action Buttons beside Search (scrollable horizontally if > 6 actions)
                        val actionsRowModifier = if (activeActions.size > 6) {
                            Modifier
                                .widthIn(max = 194.dp)
                                .horizontalScroll(rememberScrollState())
                                .testTag("top_bar_actions_row")
                        } else {
                            Modifier.testTag("top_bar_actions_row")
                        }

                        Row(
                            modifier = actionsRowModifier,
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            activeActions.forEach { action ->
                                when (action) {
                                    TopBarActionId.PRAYER_TIMES -> {
                                        TopBarLongPressSlot(
                                            onClick = onPrayerTimesClick,
                                            onLongClick = openCustomizeMenu,
                                            modifier = Modifier.testTag(action.testTag)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Mosque,
                                                contentDescription = "مواقيت الصلاة والقبلة",
                                                tint = Color(0xFFE5C07B),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    TopBarActionId.FAVORITES -> {
                                        TopBarLongPressSlot(
                                            onClick = onFavoritesClick,
                                            onLongClick = openCustomizeMenu,
                                            modifier = Modifier.testTag(action.testTag)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Favorite,
                                                contentDescription = "المفضلة",
                                                tint = if (favoritesCount > 0) YouTubeRed else customTheme.textPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    TopBarActionId.BLUETOOTH -> {
                                        TopBarLongPressSlot(
                                            onClick = onBluetoothClick,
                                            onLongClick = openCustomizeMenu,
                                            modifier = Modifier.testTag(action.testTag)
                                        ) {
                                            Icon(
                                                imageVector = if (isBluetoothConnected) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth,
                                                contentDescription = "البلوتوث",
                                                tint = if (isBluetoothConnected) SkyBlue else customTheme.textPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    TopBarActionId.SUBSCRIPTIONS -> {
                                        TopBarLongPressSlot(
                                            onClick = onSubscriptionsClick,
                                            onLongClick = openCustomizeMenu,
                                            modifier = Modifier.testTag(action.testTag)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Subscriptions,
                                                contentDescription = "الاشتراكات",
                                                tint = if (subscriptionsCount > 0) activeAccent else customTheme.textPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    TopBarActionId.NOTIFICATIONS -> {
                                        TopBarLongPressSlot(
                                            onClick = onNotificationClick,
                                            onLongClick = openCustomizeMenu,
                                            modifier = Modifier.testTag(action.testTag)
                                        ) {
                                            BadgedBox(
                                                badge = {
                                                    if (unreadNotificationsCount > 0) {
                                                        Badge(
                                                            containerColor = YouTubeRed,
                                                            contentColor = Color.White
                                                        ) {
                                                            Text(
                                                                text = if (unreadNotificationsCount > 9) "9+" else unreadNotificationsCount.toString(),
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Notifications,
                                                    contentDescription = "الإشعارات",
                                                    tint = customTheme.textPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    TopBarActionId.PLAYLISTS -> {
                                        TopBarLongPressSlot(
                                            onClick = onPlaylistsClick,
                                            onLongClick = openCustomizeMenu,
                                            modifier = Modifier.testTag(action.testTag)
                                        ) {
                                            BadgedBox(
                                                badge = {
                                                    if (playlistsCount > 0) {
                                                        Badge(
                                                            containerColor = activeAccent,
                                                            contentColor = Color.White
                                                        ) {
                                                            Text(
                                                                text = if (playlistsCount > 99) "99+" else playlistsCount.toString(),
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                                    contentDescription = "قوائم التشغيل",
                                                    tint = activeAccent,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }

                                    TopBarActionId.ADDONS_STORE -> {
                                        TopBarLongPressSlot(
                                            onClick = onAddonsStoreClick,
                                            onLongClick = openCustomizeMenu,
                                            modifier = Modifier.testTag(action.testTag)
                                        ) {
                                            Icon(
                                                imageVector = action.iconVector(),
                                                contentDescription = action.titleArabic,
                                                tint = action.accentTint(activeAccent),
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }

                                    TopBarActionId.ADDON_PRO_MONTAGE,
                                    TopBarActionId.ADDON_EQUALIZER,
                                    TopBarActionId.ADDON_PRIVATE_VAULT,
                                    TopBarActionId.ADDON_STORAGE_CLEANER -> {
                                        val targetAddon = action.addonId
                                        if (targetAddon != null && !targetAddon.isComingSoon) {
                                        val isActive = addonStates[targetAddon]?.isActive == true
                                        val iconTint = action.accentTint(activeAccent)
                                        TopBarLongPressSlot(
                                            onClick = { onAddonClick(targetAddon) },
                                            onLongClick = openCustomizeMenu,
                                            modifier = Modifier.testTag(action.testTag)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = action.iconVector(),
                                                    contentDescription = action.titleArabic,
                                                    tint = if (isActive) iconTint else iconTint.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                if (isActive) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xFF10B981))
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
        } else {
            // Expanded inline inside the exact same top row (no second row below)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("top_expanded_search_container"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .focusRequester(searchFocusRequester)
                        .testTag("top_search_input"),
                    placeholder = {
                        Text(
                            text = if (artistMode == ArtistMode.BASIM_KARBALAI) {
                                "ابحث عن أي شيء أو كلمات داخل المحتوى (لطميات/قصائد)..."
                            } else {
                                "ابحث عن أي شيء أو كلمات داخل المحتوى..."
                            },
                            color = customTheme.textSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        IconButton(
                            onClick = {
                                focusManager.clearFocus()
                                onSearchSubmit(searchQuery)
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("top_search_submit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "تنفيذ البحث",
                                tint = activeAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    },
                    trailingIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 2.dp)
                        ) {
                            if (searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("top_search_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "مسح النص",
                                        tint = customTheme.textSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onVoiceSearchClick,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("voice_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "بحث صوتي",
                                    tint = activeAccent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            onSearchSubmit(searchQuery)
                        }
                    ),
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = activeAccent,
                        unfocusedBorderColor = customTheme.border,
                        focusedContainerColor = customTheme.surface,
                        unfocusedContainerColor = customTheme.surfaceVariant,
                        cursorColor = activeAccent,
                        focusedTextColor = customTheme.textPrimary,
                        unfocusedTextColor = customTheme.textPrimary
                    )
                )

                IconButton(
                    onClick = {
                        focusManager.clearFocus()
                        onCloseSearch()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_search_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق شريط البحث",
                        tint = customTheme.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = searchSuggestions.isNotEmpty(),
                enter = expandVertically(tween(160, easing = FastOutSlowInEasing)) + fadeIn(tween(130)),
                exit = shrinkVertically(tween(140, easing = FastOutSlowInEasing)) + fadeOut(tween(110))
            ) {
                Box(modifier = Modifier.padding(top = 6.dp)) {
                    TopSearchSuggestionsDropdown(
                        suggestions = searchSuggestions,
                        onSelectSuggestion = { query ->
                            focusManager.clearFocus()
                            onSearchSubmit(query)
                        },
                        onDeleteHistoryItem = onDeleteSearchHistoryItem,
                        onClearHistory = onClearSearchHistory
                    )
                }
            }
        }
    }

    if (showCustomizeDialog) {
        TopBarCustomizeDialog(
            enabledActions = activeActions,
            addonStates = addonStates,
            onUpdateActions = { next -> updateActions(next) },
            onResetDefault = { updateActions(TopBarActionId.defaultActions) },
            onDismiss = { showCustomizeDialog = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopBarLongPressSlot(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(34.dp, 48.dp)
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = "تخصيص أزرار الشريط العلوي",
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun TopSearchSuggestionsDropdown(
    suggestions: List<SearchSuggestionItem>,
    onSelectSuggestion: (String) -> Unit,
    onDeleteHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    val accentColor = customTheme.artistAccent
    val hasHistoryItems = suggestions.any { it.isFromHistory }

    Surface(
        color = customTheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
        shadowElevation = 6.dp,
        tonalElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("top_search_suggestions_dropdown")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val revealedSuggestionsCount = rememberProgressiveVisibleCount(
                totalCount = suggestions.size,
                resetKey = suggestions.firstOrNull()?.query
            )
            val progressiveSuggestions = remember(suggestions, revealedSuggestionsCount) {
                suggestions.take(revealedSuggestionsCount)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                progressiveSuggestions.forEachIndexed { index, item ->
                    ProgressiveRevealBox {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onSelectSuggestion(item.query) }
                            .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                            .testTag("search_suggestion_item_$index"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                item.isFromHistory -> Icons.Default.History
                                item.isTrending -> Icons.AutoMirrored.Filled.TrendingUp
                                else -> Icons.Default.Search
                            },
                            contentDescription = null,
                            tint = if (item.isTrending) YouTubeRed else accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = item.query,
                            color = customTheme.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (item.isTrending && !item.isFromHistory) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(YouTubeRed.copy(alpha = 0.12f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "رائج",
                                    color = YouTubeRed,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (item.isFromHistory) {
                            IconButton(
                                onClick = { onDeleteHistoryItem(item.query) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("search_suggestion_delete_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "حذف من سجل البحث",
                                    tint = customTheme.textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                    if (index < progressiveSuggestions.lastIndex) {
                        HorizontalDivider(
                            color = customTheme.border.copy(alpha = 0.45f),
                            thickness = 0.5.dp
                        )
                    }
                    }
                    }
                }
            }

            if (hasHistoryItems) {
                HorizontalDivider(color = customTheme.border, thickness = 0.7.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(onClick = onClearHistory)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("clear_search_history_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "مسح سجل البحث",
                        tint = YouTubeRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "مسح سجل البحث",
                        color = YouTubeRed,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
