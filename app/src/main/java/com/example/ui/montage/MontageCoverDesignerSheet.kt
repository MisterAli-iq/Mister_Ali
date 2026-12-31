package com.example.ui.montage

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.montage.CoverDesignState
import com.example.montage.CoverTemplatePreset
import com.example.montage.MontageArabicFont
import com.example.montage.MontageBitmapAndExportEngine
import com.example.montage.StudioAspectRatio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val COVER_SWATCHES = listOf(
    0xFFFFFFFF, 0xFFFACC15, 0xFFEC4899, 0xFF38BDF8, 0xFF10B981, 0xFFEF4444
)

private val COVER_STICKERS = listOf("", "🔥", "⭐", "🎬", "🕌", "👑", "✨", "⚡", "🎵")

/**
 * Dedicated Cover / Thumbnail Designer (`تصميم صورة واجهة الفيديو`):
 * - Pick image from Android Photo Picker or capture frame from current video
 * - Add Arabic headline & subtitle with bundled Arabic fonts
 * - Apply ready thumbnail templates, stickers, and aspect dimensions (16:9, 9:16, 1:1, 4:5)
 * - Toggle real on-device Background Removal (`إزالة خلفية الصورة`)
 * - Renders high-resolution PNG and attaches to the project + optionally saves to Gallery
 */
@Composable
fun MontageCoverDesignerDialog(
    initialCover: CoverDesignState,
    fallbackVideoPath: String,
    onSaveCover: (CoverDesignState) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cover by remember(initialCover) { mutableStateOf(initialCover) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    // Play Policy compliant Android Photo Picker
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            cover = cover.copy(imageUriString = uri.toString(), localImagePath = "")
            feedback = "تم تحميل الصورة بنجاح"
        }
    }

    // Load & optionally remove background for live cover preview
    LaunchedEffect(cover.imageUriString, cover.localImagePath, cover.removeImageBackground, fallbackVideoPath) {
        val loaded = withContext(Dispatchers.IO) {
            val raw = MontageBitmapAndExportEngine.loadBitmapSafely(
                context = context,
                uriOrPath = cover.localImagePath.ifBlank { cover.imageUriString },
                fallbackVideoPath = fallbackVideoPath
            ) ?: return@withContext null
            if (cover.removeImageBackground) {
                val cut = MontageBitmapAndExportEngine.removeImageBackground(raw)
                if (cut !== raw) raw.recycle()
                cut
            } else {
                raw
            }
        }
        previewBitmap = loaded
    }

    val accentPink = Color(0xFFEC4899)
    val accentGold = Color(0xFFE5C07B)
    val surfaceDark = Color(0xFF141726)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0B14))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag("montage_cover_designer_dialog")
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
                        }
                        Text(
                            text = "تصميم صورة واجهة الفيديو",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Button(
                        onClick = {
                            if (isRendering) return@Button
                            isRendering = true
                            scope.launch {
                                val rendered = MontageBitmapAndExportEngine.renderCoverImageToFile(
                                    context = context,
                                    cover = cover,
                                    fallbackVideoPath = fallbackVideoPath
                                )
                                isRendering = false
                                rendered.onSuccess { file ->
                                    onSaveCover(cover.copy(renderedCoverPath = file.absolutePath))
                                }.onFailure { err ->
                                    feedback = err.localizedMessage ?: "تعذر حفظ صورة الواجهة"
                                }
                            }
                        },
                        enabled = !isRendering,
                        colors = ButtonDefaults.buttonColors(containerColor = accentPink),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("montage_cover_save_button")
                    ) {
                        if (isRendering) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("حفظ الواجهة", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Live Cover Canvas Preview
                    val previewAspect = when (cover.aspectRatio) {
                        StudioAspectRatio.RATIO_9_16 -> 0.65f
                        StudioAspectRatio.RATIO_1_1 -> 1.0f
                        StudioAspectRatio.RATIO_4_5 -> 0.8f
                        else -> 16f / 9f
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(225.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .aspectRatio(previewAspect)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(cover.template.bgTopHex), Color(cover.template.bgBottomHex))
                                    )
                                )
                                .border(1.2.dp, Color(cover.template.accentHex).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                                .testTag("montage_cover_preview_canvas")
                        ) {
                            val bmp = previewBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "معاينة صورة الواجهة",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color(0xCC050812))
                                            )
                                        )
                                )
                            }

                            if (cover.template.badgeText.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(cover.template.accentHex),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = cover.template.badgeText,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            if (cover.stickerEmoji.isNotBlank()) {
                                Text(
                                    text = cover.stickerEmoji,
                                    fontSize = 30.sp,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (cover.headlineText.isNotBlank()) {
                                    Text(
                                        text = cover.headlineText,
                                        color = Color(cover.headlineColorHex),
                                        fontFamily = cover.font.toComposeFontFamily(),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center,
                                        style = TextStyle(
                                            shadow = Shadow(
                                                color = Color.Black,
                                                offset = Offset(0f, 3f),
                                                blurRadius = 8f
                                            )
                                        )
                                    )
                                }
                                if (cover.subtitleText.isNotBlank()) {
                                    Text(
                                        text = cover.subtitleText,
                                        color = Color(cover.template.accentHex),
                                        fontFamily = cover.font.toComposeFontFamily(),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    feedback?.let { msg ->
                        Text(text = msg, color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }

                    // Image Pick + Capture From Video + Background Removal
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("montage_cover_pick_image_button")
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("اختيار صورة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                cover = cover.copy(imageUriString = "", localImagePath = "")
                                feedback = "تم التقاط إطار من الفيديو الحالي كخلفية للواجهة"
                            },
                            border = BorderStroke(1.dp, accentGold),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.MovieFilter, contentDescription = null, tint = accentGold, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إطار من الفيديو", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = surfaceDark,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = accentPink, modifier = Modifier.size(20.dp))
                                Text("إزالة خلفية الصورة تلقائياً", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Switch(
                                checked = cover.removeImageBackground,
                                onCheckedChange = { v -> cover = cover.copy(removeImageBackground = v) },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentPink),
                                modifier = Modifier.testTag("montage_cover_remove_bg_switch")
                            )
                        }
                    }

                    // Headline & Subtitle Inputs
                    OutlinedTextField(
                        value = cover.headlineText,
                        onValueChange = { v -> cover = cover.copy(headlineText = v) },
                        label = { Text("النص الرئيسي على صورة الواجهة") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = accentPink,
                            unfocusedBorderColor = Color(0xFF334155)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("montage_cover_headline_input")
                    )
                    OutlinedTextField(
                        value = cover.subtitleText,
                        onValueChange = { v -> cover = cover.copy(subtitleText = v) },
                        label = { Text("نص فرعي اختياري") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = accentGold,
                            unfocusedBorderColor = Color(0xFF334155)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Cover Dimensions
                    Text("أبعاد صورة الواجهة", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            StudioAspectRatio.RATIO_16_9,
                            StudioAspectRatio.RATIO_9_16,
                            StudioAspectRatio.RATIO_1_1,
                            StudioAspectRatio.RATIO_4_5
                        ).forEach { ar ->
                            val selected = cover.aspectRatio == ar
                            Surface(
                                onClick = { cover = cover.copy(aspectRatio = ar) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) accentPink.copy(alpha = 0.25f) else surfaceDark,
                                border = BorderStroke(1.dp, if (selected) accentPink else Color(0xFF2B304D)),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(ar.labelArabic, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Ready Cover Templates
                    Text("قوالب جاهزة للغلاف", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CoverTemplatePreset.entries.forEach { tpl ->
                            val selected = cover.template == tpl
                            Surface(
                                onClick = { cover = cover.copy(template = tpl) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) Color(tpl.accentHex).copy(alpha = 0.25f) else surfaceDark,
                                border = BorderStroke(1.dp, if (selected) Color(tpl.accentHex) else Color(0xFF2B304D)),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(tpl.labelArabic, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Arabic Fonts
                    Text("الخط العربي للغلاف", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MontageArabicFont.entries.forEach { font ->
                            val selected = cover.font == font
                            Surface(
                                onClick = { cover = cover.copy(font = font) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) accentPink.copy(alpha = 0.25f) else surfaceDark,
                                border = BorderStroke(1.dp, if (selected) accentPink else Color(0xFF2B304D)),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(font.arabicLabel, color = Color.White, fontFamily = font.toComposeFontFamily(), fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Colors & Stickers
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        COVER_SWATCHES.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { cover = cover.copy(headlineColorHex = hex) },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(
                                            if (cover.headlineColorHex == hex) 2.5.dp else 1.dp,
                                            if (cover.headlineColorHex == hex) accentPink else Color.White.copy(alpha = 0.3f),
                                            CircleShape
                                        )
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        COVER_STICKERS.forEach { em ->
                            val selected = cover.stickerEmoji == em
                            Surface(
                                onClick = { cover = cover.copy(stickerEmoji = em) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) accentPink.copy(alpha = 0.28f) else surfaceDark,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(em.ifBlank { "بدون" }, color = Color.White, fontSize = if (em.isBlank()) 10.sp else 20.sp)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}
