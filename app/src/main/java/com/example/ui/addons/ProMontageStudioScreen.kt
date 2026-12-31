package com.example.ui.addons

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.addons.AppAddonId
import com.example.addons.MediaProcessingEngine
import com.example.addons.MediaProcessingResult
import com.example.addons.MediaTargetItem
import com.example.addons.MontageAspectPreset
import com.example.addons.MontageExportResolution
import com.example.addons.MontageFilterPreset
import com.example.addons.MontageTextPosition
import com.example.addons.ProMontageConfig
import com.example.data.local.RealMediaThumbnail
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.launch

private enum class ProMontageToolTab(val titleArabic: String, val icon: ImageVector) {
    TRIM("قص", Icons.Default.ContentCut),
    FILTERS("فلاتر", Icons.Default.AutoAwesome),
    TEXT("نص وتصميم", Icons.Default.TextFields),
    SPEED_ASPECT("سرعة وأبعاد", Icons.Default.Speed),
    EXPORT("تصدير", Icons.Default.HighQuality)
}

@Composable
fun ProMontageStudioScreen(
    target: MediaTargetItem,
    onExportCompleted: (MediaProcessingResult) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val studioAccentStart = AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor
    val studioAccentEnd = AppAddonId.PRO_MONTAGE_STUDIO.accentEndColor
    val studioBg = Color(0xFF0A0B14)
    val studioSurface = Color(0xFF141626)
    val studioSurfaceAlt = Color(0xFF1C1F34)
    val studioBorder = Color(0xFF2B2F4A)

    var totalDurationMs by remember(target.id) { mutableStateOf(target.durationMs.coerceAtLeast(10_000L)) }
    var trimRange by remember(target.id) { mutableStateOf(0f..totalDurationMs.toFloat()) }
    var activeTab by remember(target.id) { mutableStateOf(ProMontageToolTab.FILTERS) }

    var filterPreset by remember(target.id) { mutableStateOf(MontageFilterPreset.ORIGINAL) }
    var brightness by remember(target.id) { mutableFloatStateOf(0f) }
    var contrast by remember(target.id) { mutableFloatStateOf(0f) }
    var saturation by remember(target.id) { mutableFloatStateOf(0f) }
    var speed by remember(target.id) { mutableFloatStateOf(1.0f) }
    var aspectPreset by remember(target.id) { mutableStateOf(MontageAspectPreset.ORIGINAL) }
    var exportResolution by remember(target.id) { mutableStateOf(MontageExportResolution.HD_720) }
    var overlayText by remember(target.id) { mutableStateOf("") }
    var overlayColorHex by remember(target.id) { mutableStateOf(0xFFFFFFFFL) }
    var overlayPosition by remember(target.id) { mutableStateOf(MontageTextPosition.BOTTOM) }
    var overlayFontScale by remember(target.id) { mutableFloatStateOf(1.0f) }
    var muteAudio by remember(target.id) { mutableStateOf(false) }
    var outputTitle by remember(target.id) { mutableStateOf("${target.cleanTitle} (مونتاج)") }

    var isExporting by remember(target.id) { mutableStateOf(false) }
    var exportProgress by remember(target.id) { mutableIntStateOf(0) }
    var errorMsg by remember(target.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(target.id) {
        val info = MediaProcessingEngine.inspectMediaInfo(context, target)
        if (info.durationMs > 1_000L) {
            totalDurationMs = info.durationMs
            trimRange = 0f..info.durationMs.toFloat()
        }
    }

    val startExport: () -> Unit = {
        if (!isExporting) {
            isExporting = true
            exportProgress = 5
            errorMsg = null
            val config = ProMontageConfig(
                startMs = trimRange.start.toLong(),
                endMs = trimRange.endInclusive.toLong(),
                filterPreset = filterPreset,
                brightness = brightness,
                contrast = contrast,
                saturation = saturation,
                speed = speed,
                aspectPreset = aspectPreset,
                exportResolution = exportResolution,
                overlayText = overlayText,
                overlayColorHex = overlayColorHex,
                overlayPosition = overlayPosition,
                overlayFontScale = overlayFontScale,
                muteAudio = muteAudio,
                outputTitle = outputTitle
            )
            scope.launch {
                val result = MediaProcessingEngine.exportProMontage(
                    context = context,
                    item = target,
                    config = config,
                    onProgress = { exportProgress = it }
                )
                isExporting = false
                if (result.success) {
                    onExportCompleted(result)
                    onDismiss()
                } else {
                    errorMsg = result.errorMessage.ifBlank { "تعذر تصدير المشروع" }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler(enabled = !isExporting) { onDismiss() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(studioBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("pro_montage_studio_screen")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Studio Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (!isExporting) onDismiss() },
                        modifier = Modifier.testTag("pro_montage_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.MovieCreation, contentDescription = null, tint = studioAccentEnd, modifier = Modifier.size(16.dp))
                            Text(
                                text = "استوديو المونتاج الاحترافي",
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = target.cleanTitle,
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            filterPreset = MontageFilterPreset.ORIGINAL
                            brightness = 0f
                            contrast = 0f
                            saturation = 0f
                            speed = 1.0f
                            aspectPreset = MontageAspectPreset.ORIGINAL
                            overlayText = ""
                            muteAudio = false
                            trimRange = 0f..totalDurationMs.toFloat()
                        },
                        modifier = Modifier.testTag("pro_montage_reset_button")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "إعادة ضبط", tint = Color(0xFFCBD5E1))
                    }

                    Button(
                        onClick = startExport,
                        enabled = !isExporting,
                        colors = ButtonDefaults.buttonColors(containerColor = studioAccentStart, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("pro_montage_export_button")
                    ) {
                        Text("تصدير", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }

                // 2. Live Cinema Preview Stage (reflects selected filter, color grading, aspect, and text overlay live!)
                val previewRatio = aspectPreset.ratio ?: (16f / 9f)
                val previewColorMatrix = remember(filterPreset, brightness, contrast, saturation) {
                    buildLivePreviewColorMatrix(filterPreset, brightness, contrast, saturation)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(225.dp)
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black)
                        .border(1.dp, studioBorder, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(previewRatio, matchHeightConstraintsFirst = previewRatio < 1.1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF11131F)),
                        contentAlignment = Alignment.Center
                    ) {
                        RealMediaThumbnail(
                            uriString = target.uriString,
                            localFilePath = target.localFilePath.takeIf { it.isNotBlank() },
                            thumbnailLocalPath = target.thumbnailPath.takeIf { it.isNotBlank() },
                            youtubeVideoId = target.youtubeVideoId,
                            mediaType = "VIDEO",
                            contentDescription = target.cleanTitle,
                            targetWidthDp = 420,
                            targetHeightDp = 240,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    // subtle live color tint preview layer below
                                }
                        )

                        // Live visual filter tint overlay so preview visibly reflects chosen cinema preset & brightness
                        val tintOverlayColor = remember(filterPreset, brightness) {
                            when (filterPreset) {
                                MontageFilterPreset.ORIGINAL -> if (brightness >= 0f) {
                                    Color.White.copy(alpha = (brightness * 0.45f).coerceIn(0f, 0.35f))
                                } else {
                                    Color.Black.copy(alpha = (-brightness * 0.65f).coerceIn(0f, 0.5f))
                                }
                                MontageFilterPreset.CINEMATIC -> Color(0xFF0EA5E9).copy(alpha = 0.18f)
                                MontageFilterPreset.WARM_GOLD -> Color(0xFFF59E0B).copy(alpha = 0.22f)
                                MontageFilterPreset.COOL_TEAL -> Color(0xFF06B6D4).copy(alpha = 0.22f)
                                MontageFilterPreset.NOIR_BW -> Color(0xFF1E293B).copy(alpha = 0.42f)
                                MontageFilterPreset.VINTAGE -> Color(0xFFB45309).copy(alpha = 0.24f)
                                MontageFilterPreset.VIVID_POP -> Color(0xFFEC4899).copy(alpha = 0.16f)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(tintOverlayColor)
                        )

                        // Live Arabic Text / Watermark Overlay preview
                        if (overlayText.isNotBlank()) {
                            val align = when (overlayPosition) {
                                MontageTextPosition.TOP -> Alignment.TopCenter
                                MontageTextPosition.CENTER -> Alignment.Center
                                MontageTextPosition.BOTTOM -> Alignment.BottomCenter
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0x99000000),
                                modifier = Modifier
                                    .align(align)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = overlayText.trim(),
                                    color = Color(overlayColorHex),
                                    fontSize = (14f * overlayFontScale).sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .testTag("pro_montage_live_text_preview")
                                )
                            }
                        }
                    }

                    // Live telemetry badges on preview stage
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        StudioMiniChip("${exportResolution.key}", studioAccentStart)
                        StudioMiniChip("${speed}x", studioAccentEnd)
                        if (filterPreset != MontageFilterPreset.ORIGINAL) {
                            StudioMiniChip(filterPreset.titleArabic, Color(filterPreset.accentHex))
                        }
                    }

                    // Active duration readout
                    val effectiveClipMs = ((trimRange.endInclusive - trimRange.start) / speed).toLong().coerceAtLeast(0L)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xCC000000),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = MediaProcessingEngine.formatDurationMs(effectiveClipMs),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // 3. Studio Tool Selector Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProMontageToolTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Surface(
                            onClick = { activeTab = tab },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) studioAccentStart else studioSurface,
                            border = BorderStroke(
                                width = if (selected) 1.2.dp else 0.8.dp,
                                color = if (selected) studioAccentEnd else studioBorder
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("pro_montage_tab_${tab.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.titleArabic,
                                    tint = if (selected) Color.White else Color(0xFFCBD5E1),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = tab.titleArabic,
                                    color = if (selected) Color.White else Color(0xFFCBD5E1),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                errorMsg?.let { msg ->
                    Text(
                        text = msg,
                        color = YouTubeRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                // 4. Active Tool Control Workspace
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = studioSurface,
                    border = BorderStroke(0.9.dp, studioBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (activeTab) {
                            ProMontageToolTab.TRIM -> {
                                Text("الخط الزمني وقص المقطع", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "البداية: ${MediaProcessingEngine.formatDurationMs(trimRange.start.toLong())}",
                                        color = studioAccentEnd,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "النهاية: ${MediaProcessingEngine.formatDurationMs(trimRange.endInclusive.toLong())}",
                                        color = studioAccentEnd,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                RangeSlider(
                                    value = trimRange,
                                    onValueChange = { updated ->
                                        if (updated.endInclusive - updated.start >= 1_000f) {
                                            trimRange = updated
                                        }
                                    },
                                    valueRange = 0f..totalDurationMs.toFloat().coerceAtLeast(2_000f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = studioAccentEnd,
                                        activeTrackColor = studioAccentStart
                                    )
                                )
                            }

                            ProMontageToolTab.FILTERS -> {
                                Text("فلاتر الألوان السينمائية", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MontageFilterPreset.entries.forEach { preset ->
                                        val selected = filterPreset == preset
                                        Surface(
                                            onClick = { filterPreset = preset },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) Color(preset.accentHex) else studioSurfaceAlt,
                                            border = BorderStroke(
                                                if (selected) 1.5.dp else 0.8.dp,
                                                if (selected) Color.White else studioBorder
                                            ),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("pro_montage_filter_${preset.key}")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                            ) {
                                                Text(
                                                    text = preset.titleArabic,
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                StudioSliderRow("السطوع", brightness, -0.4f..0.4f, studioAccentStart) { brightness = it }
                                StudioSliderRow("التباين", contrast, -0.4f..0.6f, studioAccentEnd) { contrast = it }
                                StudioSliderRow("التشبع اللوني", saturation, -1.0f..0.8f, Color(0xFF38BDF8)) { saturation = it }
                            }

                            ProMontageToolTab.TEXT -> {
                                Text("إضافة عنوان أو توقيع فوق الفيديو", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = overlayText,
                                    onValueChange = { overlayText = it },
                                    singleLine = true,
                                    placeholder = { Text("اكتب النص أو التوقيع هنا...", color = Color(0xFF94A3B8), fontSize = 12.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = studioAccentEnd,
                                        unfocusedBorderColor = studioBorder,
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pro_montage_text_input")
                                )

                                Text("لون النص", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                val swatches = listOf(0xFFFFFFFFL, 0xFFFACC15L, 0xFF38BDF8L, 0xFFF472B6L, 0xFF34D399L, 0xFFFB7185L)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    swatches.forEach { hex ->
                                        val selected = overlayColorHex == hex
                                        Box(
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .clickable { overlayColorHex = hex },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(hex))
                                                    .border(
                                                        width = if (selected) 2.5.dp else 1.dp,
                                                        color = if (selected) studioAccentEnd else studioBorder,
                                                        shape = CircleShape
                                                    )
                                            )
                                        }
                                    }
                                }

                                Text("موضع النص", color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MontageTextPosition.entries.forEach { pos ->
                                        val selected = overlayPosition == pos
                                        Surface(
                                            onClick = { overlayPosition = pos },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) studioAccentStart else studioSurfaceAlt,
                                            border = BorderStroke(0.9.dp, if (selected) studioAccentEnd else studioBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                                Text(pos.titleArabic, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                StudioSliderRow("حجم الخط", overlayFontScale, 0.7f..1.6f, studioAccentEnd) { overlayFontScale = it }
                            }

                            ProMontageToolTab.SPEED_ASPECT -> {
                                Text("سرعة المقطع", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    speeds.forEach { spVal ->
                                        val selected = kotlin.math.abs(speed - spVal) < 0.01f
                                        Surface(
                                            onClick = { speed = spVal },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) studioAccentEnd else studioSurfaceAlt,
                                            border = BorderStroke(0.9.dp, if (selected) Color.White else studioBorder),
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                                Text("${spVal}x", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.AspectRatio, contentDescription = null, tint = studioAccentStart, modifier = Modifier.size(18.dp))
                                    Text("أبعاد الفيديو (لليوتيوب والريلز)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MontageAspectPreset.entries.forEach { asp ->
                                        val selected = aspectPreset == asp
                                        Surface(
                                            onClick = { aspectPreset = asp },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) studioAccentStart else studioSurfaceAlt,
                                            border = BorderStroke(0.9.dp, if (selected) studioAccentEnd else studioBorder),
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                                Text(asp.titleArabic, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = studioSurfaceAlt,
                                    border = BorderStroke(0.8.dp, studioBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.VolumeOff, contentDescription = null, tint = studioAccentEnd, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("كتم الصوت الأصلي", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Switch(
                                            checked = muteAudio,
                                            onCheckedChange = { muteAudio = it },
                                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = studioAccentEnd)
                                        )
                                    }
                                }
                            }

                            ProMontageToolTab.EXPORT -> {
                                Text("دقة وضغط التصدير", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MontageExportResolution.entries.forEach { res ->
                                        val selected = exportResolution == res
                                        Surface(
                                            onClick = { exportResolution = res },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) studioAccentStart else studioSurfaceAlt,
                                            border = BorderStroke(0.9.dp, if (selected) studioAccentEnd else studioBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                                Text(
                                                    text = res.titleArabic,
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = outputTitle,
                                    onValueChange = { outputTitle = it },
                                    singleLine = true,
                                    label = { Text("اسم الفيديو النهائي", color = Color(0xFFCBD5E1), fontSize = 12.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = studioAccentEnd,
                                        unfocusedBorderColor = studioBorder,
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = startExport,
                                    enabled = !isExporting,
                                    colors = ButtonDefaults.buttonColors(containerColor = studioAccentEnd, contentColor = Color.White),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 50.dp)
                                ) {
                                    Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(19.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تصدير وحفظ المشروع الآن", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
            }

            // Live Export Progress Overlay
            if (isExporting) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xD9070812)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = studioSurface,
                        border = BorderStroke(
                            1.2.dp,
                            Brush.linearGradient(listOf(studioAccentStart, studioAccentEnd))
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = studioAccentEnd)
                            Text(
                                text = "جاري معالجة وتصدير المونتاج...",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            LinearProgressIndicator(
                                progress = { (exportProgress / 100f).coerceIn(0f, 1f) },
                                color = studioAccentEnd,
                                trackColor = studioSurfaceAlt,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "$exportProgress%",
                                color = Color(0xFFF472B6),
                                fontSize = 14.sp,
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
private fun StudioMiniChip(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.25f),
        border = BorderStroke(0.7.dp, color.copy(alpha = 0.75f))
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = Color(0xFFCBD5E1), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "${(value * 100).toInt()}%",
                color = accent,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
    }
}

private fun buildLivePreviewColorMatrix(
    preset: MontageFilterPreset,
    brightness: Float,
    contrast: Float,
    saturation: Float
): ColorFilter {
    val matrix = ColorMatrix()
    val sat = when (preset) {
        MontageFilterPreset.NOIR_BW -> 0f
        MontageFilterPreset.VIVID_POP -> (1.45f + saturation).coerceIn(0f, 2f)
        else -> (1f + saturation).coerceIn(0f, 2f)
    }
    matrix.setToSaturation(sat)
    val c = (1f + contrast).coerceIn(0.5f, 1.8f)
    val b = brightness * 100f
    val adjust = ColorMatrix(
        floatArrayOf(
            c, 0f, 0f, 0f, b,
            0f, c, 0f, 0f, b,
            0f, 0f, c, 0f, b,
            0f, 0f, 0f, 1f, 0f
        )
    )
    matrix.timesAssign(adjust)
    return ColorFilter.colorMatrix(matrix)
}
