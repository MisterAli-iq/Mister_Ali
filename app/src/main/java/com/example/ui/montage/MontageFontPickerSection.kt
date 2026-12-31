package com.example.ui.montage

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.LocalMediaScanner
import com.example.montage.FontDownloadProgress
import com.example.montage.MontageArabicFont
import com.example.montage.MontageFontManager
import com.example.montage.StudioFontEntry
import com.example.montage.StudioFontSource
import kotlinx.coroutines.launch

/**
 * Rich Font Type Selector ("نوع الخط") inside the Montage Text/Subtitles inspector:
 * - Displays all ready fonts (Bundled + Downloaded + Imported from Device) rendered in their real typeface.
 * - Includes direct buttons to:
 *   1) Open the Downloadable Arabic/Display Fonts Library ("تنزيل خطوط") with real live byte downloads.
 *   2) Import custom `.ttf` / `.otf` fonts from device files ("إضافة خط من الجهاز") via SAF OpenDocument.
 */
@Composable
fun MontageFontPickerSection(
    selectedBuiltInFont: MontageArabicFont,
    selectedCustomFontPath: String,
    onSelectBuiltInFont: (MontageArabicFont) -> Unit,
    onSelectCustomFont: (filePath: String, displayName: String) -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshTick by remember { mutableIntStateOf(0) }
    var showFontStoreDialog by remember { mutableStateOf(false) }
    val activeDownloads = remember { mutableStateMapOf<String, FontDownloadProgress>() }

    val allFonts = remember(refreshTick) { MontageFontManager.getAllFonts(context) }
    val readyFonts = remember(allFonts) { allFonts.filter { it.isReady } }

    // Play-Policy compliant SAF document picker for .ttf / .otf fonts from device files
    val deviceFontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = MontageFontManager.importFontFromUri(context, uri)
                res.onSuccess { imported ->
                    refreshTick++
                    onSelectCustomFont(imported.localFilePath, imported.arabicName)
                    onStatusMessage("تمت إضافة وتطبيق الخط «${imported.arabicName}» من ملفات الجهاز")
                }.onFailure { err ->
                    onStatusMessage(err.localizedMessage ?: "تعذر إضافة الخط — اختر ملف TTF أو OTF صالح")
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mrtubi_font_picker_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Section Title + Quick Actions ("تنزيل خطوط" & "من ملفات الجهاز")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "نوع الخط (${readyFonts.size} متاح)",
                color = MrTubiPalette.InkPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showFontStoreDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    color = MrTubiPalette.SkyPrimary,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("mrtubi_open_font_store_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = "تنزيل خطوط",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "تنزيل خطوط",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Surface(
                    onClick = {
                        deviceFontPicker.launch(
                            arrayOf(
                                "font/ttf",
                                "font/otf",
                                "application/x-font-ttf",
                                "application/x-font-otf",
                                "application/octet-stream",
                                "*/*"
                            )
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MrTubiPalette.SoftSky,
                    border = BorderStroke(1.dp, MrTubiPalette.SkyPrimary),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("mrtubi_import_device_font_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "إضافة خط من ملفات الجهاز",
                            tint = MrTubiPalette.SkyDeep,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "من الجهاز",
                            color = MrTubiPalette.SkyDeep,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // Scrollable Row of All Ready Fonts (Bundled + Downloaded + Imported from Device)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            readyFonts.forEach { entry ->
                val isSelected = if (entry.builtInFont != null) {
                    selectedCustomFontPath.isBlank() && selectedBuiltInFont == entry.builtInFont
                } else {
                    selectedCustomFontPath.isNotBlank() && selectedCustomFontPath == entry.localFilePath
                }
                val previewFamily = remember(entry.id, entry.localFilePath) {
                    if (entry.builtInFont != null) {
                        entry.builtInFont.toComposeFontFamily()
                    } else {
                        MontageFontManager.resolveComposeFontFamily(MontageArabicFont.CAIRO, entry.localFilePath)
                    }
                }
                Surface(
                    onClick = {
                        if (entry.builtInFont != null) {
                            onSelectBuiltInFont(entry.builtInFont)
                        } else {
                            onSelectCustomFont(entry.localFilePath, entry.arabicName)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MrTubiPalette.SkyPrimary else MrTubiPalette.SoftSky,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MrTubiPalette.SkyDeep else MrTubiPalette.Border
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("mrtubi_font_chip_${entry.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = entry.arabicName,
                            color = if (isSelected) Color.White else MrTubiPalette.InkPrimary,
                            fontSize = 12.sp,
                            fontFamily = previewFamily,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = entry.styleTagArabic,
                            color = if (isSelected) Color.White.copy(alpha = 0.85f) else MrTubiPalette.InkMuted,
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    // Downloadable Fonts Library & Device Font Manager Dialog
    if (showFontStoreDialog) {
        Dialog(
            onDismissRequest = { showFontStoreDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.2.dp, MrTubiPalette.BorderStrong),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .heightIn(max = 560.dp)
                    .testTag("mrtubi_font_store_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MrTubiPalette.SoftSky),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FontDownload,
                                    contentDescription = null,
                                    tint = MrTubiPalette.SkyPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "مكتبة الخطوط وتنزيل خطوط جديدة",
                                    color = MrTubiPalette.InkPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "نزّل خطوطاً عربية احترافية أو أضف ملف خط من جهازك",
                                    color = MrTubiPalette.InkMuted,
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                        IconButton(
                            onClick = { showFontStoreDialog = false },
                            modifier = Modifier.testTag("mrtubi_font_store_close")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = MrTubiPalette.InkMuted)
                        }
                    }

                    // Prominent Import Font from Device Files CTA
                    OutlinedButton(
                        onClick = {
                            deviceFontPicker.launch(
                                arrayOf(
                                    "font/ttf",
                                    "font/otf",
                                    "application/x-font-ttf",
                                    "application/x-font-otf",
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        },
                        border = BorderStroke(1.2.dp, MrTubiPalette.SkyPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mrtubi_font_store_import_device_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = MrTubiPalette.SkyPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "إضافة خط من ملفات الجهاز (TTF / OTF)",
                            color = MrTubiPalette.SkyDeep,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    HorizontalDivider(color = MrTubiPalette.Border)

                    // Scrollable List of Downloadable & Imported Fonts
                    val catalogFonts = remember(allFonts) {
                        allFonts.filter { it.source != StudioFontSource.BUNDLED }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(catalogFonts, key = { it.id }) { fontEntry ->
                            val dlProgress = activeDownloads[fontEntry.id]
                            val isSelected = selectedCustomFontPath.isNotBlank() &&
                                selectedCustomFontPath == fontEntry.localFilePath

                            FontStoreRowCard(
                                entry = fontEntry,
                                isSelected = isSelected,
                                downloadProgress = dlProgress,
                                onDownload = {
                                    if (activeDownloads.containsKey(fontEntry.id)) return@FontStoreRowCard
                                    activeDownloads[fontEntry.id] = FontDownloadProgress(fontEntry.id, 0L, 0L)
                                    scope.launch {
                                        val result = MontageFontManager.downloadFontAsync(
                                            context = context,
                                            fontId = fontEntry.id,
                                            onProgress = { prog -> activeDownloads[fontEntry.id] = prog }
                                        )
                                        activeDownloads.remove(fontEntry.id)
                                        result.onSuccess { saved ->
                                            refreshTick++
                                            onSelectCustomFont(saved.localFilePath, saved.arabicName)
                                            onStatusMessage("تم تنزيل وتطبيق خط «${saved.arabicName}» (${LocalMediaScanner.formatFileSize(saved.sizeBytes)})")
                                        }.onFailure { err ->
                                            onStatusMessage("تعذر تنزيل خط «${fontEntry.arabicName}»: ${err.localizedMessage.orEmpty()}")
                                        }
                                    }
                                },
                                onApply = {
                                    onSelectCustomFont(fontEntry.localFilePath, fontEntry.arabicName)
                                    onStatusMessage("تم تطبيق خط «${fontEntry.arabicName}»")
                                    showFontStoreDialog = false
                                },
                                onDelete = {
                                    MontageFontManager.deleteFont(context, fontEntry)
                                    if (isSelected) onSelectBuiltInFont(MontageArabicFont.CAIRO)
                                    refreshTick++
                                    onStatusMessage("تم حذف خط «${fontEntry.arabicName}»")
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FontStoreRowCard(
    entry: StudioFontEntry,
    isSelected: Boolean,
    downloadProgress: FontDownloadProgress?,
    onDownload: () -> Unit,
    onApply: () -> Unit,
    onDelete: () -> Unit
) {
    val previewFamily = remember(entry.id, entry.localFilePath, entry.isReady) {
        if (entry.isReady && entry.localFilePath.isNotBlank()) {
            MontageFontManager.resolveComposeFontFamily(MontageArabicFont.CAIRO, entry.localFilePath)
        } else {
            MontageArabicFont.CAIRO.toComposeFontFamily()
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) MrTubiPalette.SoftSkyStrong else MrTubiPalette.SurfaceSoft,
        border = BorderStroke(
            1.dp,
            if (isSelected) MrTubiPalette.SkyPrimary else MrTubiPalette.Border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mrtubi_font_store_item_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.arabicName,
                        color = MrTubiPalette.InkPrimary,
                        fontSize = 13.5.sp,
                        fontFamily = previewFamily,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(entry.styleTagArabic)
                            if (entry.isReady && entry.sizeBytes > 0L) {
                                append(" • ")
                                append(LocalMediaScanner.formatFileSize(entry.sizeBytes))
                            }
                        },
                        color = MrTubiPalette.InkMuted,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (downloadProgress != null) {
                    Text(
                        text = if (downloadProgress.totalBytes > 0L) "${downloadProgress.percent}%" else "جاري…",
                        color = MrTubiPalette.SkyDeep,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                } else if (entry.isReady) {
                    Button(
                        onClick = onApply,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) MrTubiPalette.Emerald else MrTubiPalette.SkyPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mrtubi_font_apply_${entry.id}")
                    ) {
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (isSelected) "مستخدم" else "تطبيق",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("mrtubi_font_delete_${entry.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف الخط",
                            tint = MrTubiPalette.Danger,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = onDownload,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MrTubiPalette.SkyPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mrtubi_font_download_${entry.id}")
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("تنزيل", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (downloadProgress != null) {
                if (downloadProgress.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { downloadProgress.fraction },
                        color = MrTubiPalette.SkyPrimary,
                        trackColor = MrTubiPalette.Border,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                } else {
                    LinearProgressIndicator(
                        color = MrTubiPalette.SkyPrimary,
                        trackColor = MrTubiPalette.Border,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }
    }
}
