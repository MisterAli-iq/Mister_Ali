package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOn
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.model.PlayerButtonLayoutConfig
import com.example.model.PlayerButtonZone
import com.example.model.PlayerCustomButton
import com.example.ui.theme.CustomThemePalette
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed
import kotlin.math.roundToInt

internal fun iconForCustomButton(button: PlayerCustomButton): ImageVector = when (button) {
    PlayerCustomButton.VOICE_EFFECT -> Icons.Default.GraphicEq
    PlayerCustomButton.EQUALIZER -> Icons.Default.Tune
    PlayerCustomButton.SHARE -> Icons.Default.Share
    PlayerCustomButton.DOWNLOAD -> Icons.Default.Download
    PlayerCustomButton.PLAYLIST -> Icons.AutoMirrored.Filled.PlaylistAdd
    PlayerCustomButton.FEATURED -> Icons.Default.StarBorder
    PlayerCustomButton.QUALITY -> Icons.Default.HighQuality
    PlayerCustomButton.PLAY_NEXT_MODE -> Icons.Default.Repeat
    PlayerCustomButton.LOCK_SCREEN -> Icons.Default.Lock
    PlayerCustomButton.VIDEO_AUDIO_MODE -> Icons.Default.Headphones
    PlayerCustomButton.EXTERNAL_LINK -> Icons.AutoMirrored.Filled.OpenInNew
    PlayerCustomButton.BLUETOOTH -> Icons.Default.Bluetooth
    PlayerCustomButton.PIP -> Icons.Default.PictureInPictureAlt
    PlayerCustomButton.AB_LOOP -> Icons.Default.RepeatOn
    PlayerCustomButton.SNAPSHOT -> Icons.Default.CameraAlt
    PlayerCustomButton.CAR_MODE -> Icons.Default.DirectionsCar
}

private fun iconForZone(zone: PlayerButtonZone): ImageVector = when (zone) {
    PlayerButtonZone.INSIDE_VIDEO -> Icons.Default.SmartDisplay
    PlayerButtonZone.BELOW_PLAYER -> Icons.Default.ViewStream
    PlayerButtonZone.OPTIONS_SHEET -> Icons.Default.MoreHoriz
}

/**
 * Modern, tactile full-screen editor for customizing video player button locations.
 * Users can smoothly drag any button across the 3 zones (Inside Video, Below Video Player,
 * Options Sheet) or tap a button for instant one-tap zone transfer and ordering, with a live
 * player mini-preview and Reset / Cancel / Save controls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerButtonLayoutCustomizerDialog(
    initialLayout: PlayerButtonLayoutConfig,
    customTheme: CustomThemePalette,
    onSave: (PlayerButtonLayoutConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var draftLayout by remember(initialLayout) { mutableStateOf(initialLayout) }
    var selectedButton by remember { mutableStateOf<PlayerCustomButton?>(null) }

    // Drag-and-drop state (root coordinates)
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var draggingButton by remember { mutableStateOf<PlayerCustomButton?>(null) }
    var dragFingerRoot by remember { mutableStateOf(Offset.Zero) }
    var hoveredZone by remember { mutableStateOf<PlayerButtonZone?>(null) }
    val zoneBounds = remember { mutableStateMapOf<PlayerButtonZone, Rect>() }

    fun findZoneAt(rootPoint: Offset): PlayerButtonZone? {
        return zoneBounds.entries.firstOrNull { (_, rect) -> rect.contains(rootPoint) }?.key
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(customTheme.background)
                    .onGloballyPositioned { coords ->
                        rootOrigin = coords.positionInRoot()
                    }
                    .testTag("player_button_customizer_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Modern Top Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(YouTubeRed, Color(0xFF9C1B58))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DashboardCustomize,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تخصيص أماكن أزرار المشغل",
                                color = customTheme.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "اسحب أي زر لنقله بين الفيديو أو الشريط السفلي أو الخيارات، أو اضغط عليه للتعديل السريع",
                                color = customTheme.textSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("customizer_close_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "إغلاق",
                                tint = customTheme.textSecondary
                            )
                        }
                    }

                    HorizontalDivider(color = customTheme.border.copy(alpha = 0.7f), thickness = 0.6.dp)

                    // Scrollable Main Editor Canvas
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Live Interactive Mini Video Player Preview
                        LivePlayerLayoutPreviewCard(
                            layout = draftLayout,
                            customTheme = customTheme,
                            highlightedZone = hoveredZone
                        )

                        // Quick Edit Bar when a button is tapped
                        AnimatedVisibility(visible = selectedButton != null) {
                            val activeBtn = selectedButton
                            if (activeBtn != null) {
                                val currentZone = draftLayout.zoneOf(activeBtn)
                                val currentList = draftLayout.buttonsIn(currentZone)
                                val currentIndex = currentList.indexOf(activeBtn)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = YouTubeRed.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, YouTubeRed.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("customizer_quick_move_bar")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = iconForCustomButton(activeBtn),
                                                    contentDescription = null,
                                                    tint = YouTubeRed,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "نقل «${activeBtn.titleArabic}» إلى:",
                                                    color = customTheme.textPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                IconButton(
                                                    onClick = {
                                                        draftLayout = draftLayout.shiftWithinZone(activeBtn, -1)
                                                    },
                                                    enabled = currentIndex > 0,
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                        .testTag("customizer_shift_prev_${activeBtn.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = "تقديم للخلف",
                                                        tint = if (currentIndex > 0) customTheme.textPrimary else customTheme.textSecondary.copy(alpha = 0.35f),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        draftLayout = draftLayout.shiftWithinZone(activeBtn, +1)
                                                    },
                                                    enabled = currentIndex in 0 until currentList.lastIndex,
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                        .testTag("customizer_shift_next_${activeBtn.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = "تأخير للأمام",
                                                        tint = if (currentIndex in 0 until currentList.lastIndex) customTheme.textPrimary else customTheme.textSecondary.copy(alpha = 0.35f),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            PlayerButtonZone.entries.forEach { targetZone ->
                                                val isHere = currentZone == targetZone
                                                Surface(
                                                    onClick = {
                                                        if (!isHere) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            draftLayout = draftLayout.moveButton(activeBtn, targetZone)
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (isHere) YouTubeRed else customTheme.surface,
                                                    border = BorderStroke(
                                                        width = if (isHere) 1.2.dp else 0.8.dp,
                                                        color = if (isHere) YouTubeRed else customTheme.border
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .defaultMinSize(minHeight = 48.dp)
                                                        .testTag("customizer_move_to_${targetZone.storageKey.lowercase()}")
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                                    ) {
                                                        Text(
                                                            text = targetZone.titleArabic,
                                                            color = if (isHere) Color.White else customTheme.textPrimary,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Three Interactive Drop Zones
                        PlayerButtonZone.entries.forEach { zone ->
                            val buttonsInZone = draftLayout.buttonsIn(zone)
                            val isDropTarget = hoveredZone == zone && draggingButton != null
                            val borderColor by animateColorAsState(
                                targetValue = when {
                                    isDropTarget -> YouTubeRed
                                    draggingButton != null -> YouTubeGold.copy(alpha = 0.45f)
                                    else -> customTheme.border
                                },
                                label = "zone_border_${zone.name}"
                            )
                            val bgColor by animateColorAsState(
                                targetValue = when {
                                    isDropTarget -> YouTubeRed.copy(alpha = 0.14f)
                                    else -> customTheme.surface
                                },
                                label = "zone_bg_${zone.name}"
                            )
                            val borderWidth by animateDpAsState(
                                targetValue = if (isDropTarget) 2.dp else 0.9.dp,
                                label = "zone_bw_${zone.name}"
                            )

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = bgColor,
                                border = BorderStroke(borderWidth, borderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { coords ->
                                        zoneBounds[zone] = coords.boundsInRoot()
                                    }
                                    .testTag("customizer_zone_${zone.storageKey.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(
                                                        if (isDropTarget) YouTubeRed.copy(alpha = 0.22f)
                                                        else customTheme.surfaceVariant
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = iconForZone(zone),
                                                    contentDescription = null,
                                                    tint = if (isDropTarget) YouTubeRed else YouTubeGold,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = zone.titleArabic,
                                                    color = customTheme.textPrimary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = zone.subtitleArabic,
                                                    color = customTheme.textSecondary,
                                                    fontSize = 10.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isDropTarget) YouTubeRed else customTheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = if (isDropTarget) "أفلت هنا" else "${buttonsInZone.size}",
                                                color = if (isDropTarget) Color.White else customTheme.textSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    if (buttonsInZone.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(customTheme.surfaceVariant.copy(alpha = 0.45f))
                                                .border(
                                                    width = 1.dp,
                                                    color = if (isDropTarget) YouTubeRed else customTheme.border.copy(alpha = 0.6f),
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .padding(vertical = 14.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "اسحب أي زر وأفلته هنا لإضافته إلى ${zone.titleArabic}",
                                                color = customTheme.textSecondary,
                                                fontSize = 11.5.sp
                                            )
                                        }
                                    } else {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            buttonsInZone.forEach { button ->
                                                val isBeingDragged = draggingButton == button
                                                val isSelected = selectedButton == button
                                                var chipRootPos by remember { mutableStateOf(Offset.Zero) }
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = when {
                                                        isBeingDragged -> YouTubeRed.copy(alpha = 0.20f)
                                                        isSelected -> YouTubeRed.copy(alpha = 0.16f)
                                                        else -> customTheme.surfaceVariant
                                                    },
                                                    border = BorderStroke(
                                                        width = if (isSelected || isBeingDragged) 1.4.dp else 0.7.dp,
                                                        color = when {
                                                            isBeingDragged -> YouTubeRed
                                                            isSelected -> YouTubeRed
                                                            else -> customTheme.border
                                                        }
                                                    ),
                                                    modifier = Modifier
                                                        .defaultMinSize(minHeight = 48.dp)
                                                        .onGloballyPositioned { c ->
                                                            chipRootPos = c.positionInRoot()
                                                        }
                                                        .pointerInput(button) {
                                                            detectDragGestures(
                                                                onDragStart = { localOffset ->
                                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    draggingButton = button
                                                                    selectedButton = button
                                                                    dragFingerRoot = chipRootPos + localOffset
                                                                    hoveredZone = findZoneAt(dragFingerRoot)
                                                                },
                                                                onDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    dragFingerRoot += dragAmount
                                                                    hoveredZone = findZoneAt(dragFingerRoot)
                                                                },
                                                                onDragEnd = {
                                                                    val dropZone = hoveredZone ?: findZoneAt(dragFingerRoot)
                                                                    if (dropZone != null && dropZone != draftLayout.zoneOf(button)) {
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        draftLayout = draftLayout.moveButton(button, dropZone)
                                                                    }
                                                                    draggingButton = null
                                                                    hoveredZone = null
                                                                },
                                                                onDragCancel = {
                                                                    draggingButton = null
                                                                    hoveredZone = null
                                                                }
                                                            )
                                                        }
                                                        .clickable {
                                                            selectedButton = if (selectedButton == button) null else button
                                                        }
                                                        .testTag("customizer_chip_${button.id}")
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.DragIndicator,
                                                            contentDescription = "سحب",
                                                            tint = customTheme.textSecondary.copy(alpha = 0.7f),
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Icon(
                                                            imageVector = iconForCustomButton(button),
                                                            contentDescription = null,
                                                            tint = if (isSelected || isBeingDragged) YouTubeRed else customTheme.textPrimary,
                                                            modifier = Modifier.size(17.dp)
                                                        )
                                                        Text(
                                                            text = button.titleArabic,
                                                            color = customTheme.textPrimary,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // Sticky Bottom Bar: Reset, Cancel, Save
                    HorizontalDivider(color = customTheme.border.copy(alpha = 0.7f), thickness = 0.6.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(customTheme.surface)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                draftLayout = PlayerButtonLayoutConfig.DEFAULT
                                selectedButton = null
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("customizer_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = null,
                                tint = YouTubeGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "إعادة ضبط",
                                color = customTheme.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, customTheme.border),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("customizer_cancel_button")
                        ) {
                            Text(
                                text = "إلغاء",
                                color = customTheme.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = { onSave(draftLayout) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = YouTubeRed,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("customizer_save_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "حفظ",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                // Floating Drag Ghost Pill following user's finger smoothly across zones
                val floatingBtn = draggingButton
                if (floatingBtn != null) {
                    val localOffset = dragFingerRoot - rootOrigin
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = YouTubeRed,
                        shadowElevation = 12.dp,
                        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .zIndex(20f)
                            .offset {
                                IntOffset(
                                    x = (localOffset.x - 90f).roundToInt(),
                                    y = (localOffset.y - 36f).roundToInt()
                                )
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = iconForCustomButton(floatingBtn),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = floatingBtn.titleArabic,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePlayerLayoutPreviewCard(
    layout: PlayerButtonLayoutConfig,
    customTheme: CustomThemePalette,
    highlightedZone: PlayerButtonZone?
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = customTheme.surface,
        border = BorderStroke(0.9.dp, customTheme.border),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customizer_live_preview")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "معاينة مباشرة لمشغل الفيديو",
                    color = customTheme.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${layout.insideVideo.size} داخل الفيديو • ${layout.belowPlayer.size} بالأسفل",
                    color = YouTubeGold,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Mini Video Frame Preview (Inside Video zone)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF151722), Color(0xFF0A0B10))
                        )
                    )
                    .border(
                        width = if (highlightedZone == PlayerButtonZone.INSIDE_VIDEO) 1.5.dp else 0.7.dp,
                        color = if (highlightedZone == PlayerButtonZone.INSIDE_VIDEO) YouTubeRed else Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(15.dp)
                        )
                        layout.insideVideo.take(6).forEach { btn ->
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(YouTubeRed.copy(alpha = 0.28f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = iconForCustomButton(btn),
                                    contentDescription = btn.titleArabic,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.22f))
                        .align(Alignment.BottomCenter)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.38f)
                            .height(3.dp)
                            .background(YouTubeRed)
                    )
                }
            }

            // Mini Below-Player Action Strip Preview
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(customTheme.surfaceVariant.copy(alpha = 0.55f))
                    .border(
                        width = if (highlightedZone == PlayerButtonZone.BELOW_PLAYER) 1.5.dp else 0.5.dp,
                        color = if (highlightedZone == PlayerButtonZone.BELOW_PLAYER) YouTubeRed else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = CircleShape, color = customTheme.surface) {
                    Icon(
                        imageVector = Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = customTheme.textSecondary,
                        modifier = Modifier
                            .padding(5.dp)
                            .size(13.dp)
                    )
                }
                layout.belowPlayer.take(6).forEach { btn ->
                    Surface(shape = CircleShape, color = customTheme.surface) {
                        Icon(
                            imageVector = iconForCustomButton(btn),
                            contentDescription = btn.titleArabic,
                            tint = customTheme.textPrimary,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(13.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = if (highlightedZone == PlayerButtonZone.OPTIONS_SHEET) YouTubeRed else customTheme.surface
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = null,
                        tint = if (highlightedZone == PlayerButtonZone.OPTIONS_SHEET) Color.White else customTheme.textPrimary,
                        modifier = Modifier
                            .padding(5.dp)
                            .size(13.dp)
                    )
                }
            }
        }
    }
}
