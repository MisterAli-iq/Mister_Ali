package com.example.ui.addons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.addons.CleanerMediaCandidate
import com.example.addons.SmartStorageCleanerEngine
import com.example.addons.StorageCleanupReport
import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaScanner
import com.example.data.local.RealMediaThumbnail
import com.example.model.DownloadedMedia
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.launch

@Composable
fun SmartStorageCleanerDialog(
    downloads: List<DownloadedMedia>,
    localFiles: List<LocalFileEntity>,
    onDeleteCandidates: (List<CleanerMediaCandidate>) -> Unit,
    onCacheClearedMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val scope = rememberCoroutineScope()
    val accentStart = AppAddonId.SMART_STORAGE_CLEANER.accentStartColor
    val accentEnd = AppAddonId.SMART_STORAGE_CLEANER.accentEndColor

    var isScanning by remember { mutableStateOf(true) }
    var isCleaningCache by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf(StorageCleanupReport()) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Cache, 1=Duplicates, 2=Large
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDeleteCandidates by remember { mutableStateOf<List<CleanerMediaCandidate>>(emptyList()) }

    fun rescan() {
        scope.launch {
            isScanning = true
            val result = SmartStorageCleanerEngine.analyzeStorage(context, downloads, localFiles)
            report = result
            // Pre-select non-original duplicate copies for 1-tap convenience
            selectedIds = result.duplicateGroups
                .flatMap { g -> g.items.filterNot { it.isRecommendedToKeep }.map { it.id } }
                .toSet()
            isScanning = false
        }
    }

    LaunchedEffect(downloads.size, localFiles.size) {
        rescan()
    }

    val allCandidatesById = remember(report) {
        (report.duplicateGroups.flatMap { it.items } + report.largeFiles).associateBy { it.id }
    }
    val selectedCandidates = remember(selectedIds, allCandidatesById) {
        selectedIds.mapNotNull { allCandidatesById[it] }
    }
    val selectedBytes = remember(selectedCandidates) {
        selectedCandidates.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = customTheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.2.dp, accentStart.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .testTag("smart_storage_cleaner_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(accentStart, accentEnd))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CleaningServices,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "المنظّف الذكي للمساحة",
                                color = customTheme.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "فحص الكاش والملفات المكررة والكبيرة بأمان",
                                color = customTheme.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(
                        onClick = { rescan() },
                        modifier = Modifier.testTag("cleaner_refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "إعادة الفحص", tint = accentStart)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("cleaner_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = customTheme.textSecondary)
                    }
                }

                // Summary Hero Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accentStart.copy(alpha = 0.22f),
                                    accentEnd.copy(alpha = 0.14f)
                                )
                            )
                        )
                        .testTag("cleaner_summary_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مساحة قابلة للتوفير السريع",
                                color = customTheme.textSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = LocalMediaScanner.formatFileSize(report.totalQuickReclaimableBytes),
                                color = customTheme.textPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "تم فحص ${report.totalScannedItems} ملف • ${report.duplicateGroups.size} مجموعات مكررة • ${report.largeFiles.size} ملفات كبيرة",
                                color = customTheme.textSecondary,
                                fontSize = 10.5.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(accentStart, accentEnd))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                // Tabs
                val tabs = listOf(
                    "الكاش (${LocalMediaScanner.formatFileSize(report.cacheBreakdown.totalCacheBytes)})",
                    "المكررة (${report.duplicateGroups.size})",
                    "الكبيرة (${report.largeFiles.size})"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { index, label ->
                        val active = selectedTab == index
                        Surface(
                            onClick = { selectedTab = index },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) accentStart else customTheme.surfaceVariant,
                            border = BorderStroke(
                                0.8.dp,
                                if (active) accentStart else customTheme.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("cleaner_tab_$index")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) Color.White else customTheme.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = customTheme.border, thickness = 0.6.dp)

                if (isScanning) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = accentStart)
                            Text(
                                text = "جارٍ فحص المساحة والملفات المكررة...",
                                color = customTheme.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    when (selectedTab) {
                        0 -> {
                            // Cache Tab
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                item {
                                    CacheCategoryRow(
                                        title = "كاش البث المؤقت للجلسة",
                                        subtitle = "مقاطع التخزين المؤقت المؤقتة أثناء التشغيل",
                                        sizeFormatted = LocalMediaScanner.formatFileSize(report.cacheBreakdown.sessionStreamCacheBytes),
                                        accent = accentStart
                                    )
                                }
                                item {
                                    CacheCategoryRow(
                                        title = "ذاكرة الصور المصغّرة للإنترنت",
                                        subtitle = "صور الفيديوهات والقنوات المحفوظة مؤقتاً",
                                        sizeFormatted = LocalMediaScanner.formatFileSize(report.cacheBreakdown.imageDiskCacheBytes),
                                        accent = accentEnd
                                    )
                                }
                                item {
                                    CacheCategoryRow(
                                        title = "مصغّرات الملفات المحلية",
                                        subtitle = "إطارات المعاينة المستخرجة للملفات المحلية",
                                        sizeFormatted = LocalMediaScanner.formatFileSize(report.cacheBreakdown.localThumbCacheBytes),
                                        accent = Color(0xFF8B5CF6)
                                    )
                                }
                                item {
                                    CacheCategoryRow(
                                        title = "كاش الشبكة والاستجابات",
                                        subtitle = "ملفات تسريع القوائم والبحث المؤقتة",
                                        sizeFormatted = LocalMediaScanner.formatFileSize(report.cacheBreakdown.httpDiskCacheBytes),
                                        accent = Color(0xFFF59E0B)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (!isCleaningCache) {
                                        scope.launch {
                                            isCleaningCache = true
                                            val freed = SmartStorageCleanerEngine.clearAllTemporaryCaches(context)
                                            isCleaningCache = false
                                            onCacheClearedMessage(
                                                "تم تنظيف الكاش بنجاح وتوفير ${LocalMediaScanner.formatFileSize(freed)}"
                                            )
                                            rescan()
                                        }
                                    }
                                },
                                enabled = !isCleaningCache && report.cacheBreakdown.totalCacheBytes > 0L,
                                colors = ButtonDefaults.buttonColors(containerColor = accentStart),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 50.dp)
                                    .testTag("cleaner_clear_cache_button")
                            ) {
                                if (isCleaningCache) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("جارٍ التنظيف...", color = Color.White, fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (report.cacheBreakdown.totalCacheBytes > 0L) {
                                            "تنظيف الكاش بالكامل (${LocalMediaScanner.formatFileSize(report.cacheBreakdown.totalCacheBytes)})"
                                        } else {
                                            "الذاكرة المؤقتة نظيفة تماماً"
                                        },
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }

                        1 -> {
                            // Duplicates Tab
                            if (report.duplicateGroups.isEmpty()) {
                                EmptyCleanerState(
                                    icon = Icons.Default.CheckCircle,
                                    title = "لا توجد ملفات مكررة",
                                    subtitle = "مكتبتك وملفاتك المحلية مرتّبة ولا تحتوي على نسخ مكررة.",
                                    accent = accentStart,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(report.duplicateGroups, key = { it.groupKey }) { group ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = customTheme.surfaceVariant.copy(alpha = 0.65f),
                                            border = BorderStroke(0.7.dp, customTheme.border),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.ContentCopy,
                                                            contentDescription = null,
                                                            tint = accentStart,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = group.displayTitle,
                                                            color = customTheme.textPrimary,
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = "توفير ${LocalMediaScanner.formatFileSize(group.reclaimableBytes)}",
                                                        color = accentStart,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                group.items.forEach { candidate ->
                                                    val checked = candidate.id in selectedIds
                                                    CleanerCandidateRow(
                                                        candidate = candidate,
                                                        isSelected = checked,
                                                        accent = accentStart,
                                                        onToggle = {
                                                            selectedIds = if (checked) {
                                                                selectedIds - candidate.id
                                                            } else {
                                                                selectedIds + candidate.id
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            // Large Files Tab
                            if (report.largeFiles.isEmpty()) {
                                EmptyCleanerState(
                                    icon = Icons.Default.FolderOpen,
                                    title = "لا توجد ملفات ضخمة",
                                    subtitle = "جميع ملفاتك بحجم مناسب حالياً.",
                                    accent = accentEnd,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(report.largeFiles, key = { it.id }) { candidate ->
                                        val checked = candidate.id in selectedIds
                                        CleanerCandidateRow(
                                            candidate = candidate,
                                            isSelected = checked,
                                            accent = YouTubeRed,
                                            onToggle = {
                                                selectedIds = if (checked) {
                                                    selectedIds - candidate.id
                                                } else {
                                                    selectedIds + candidate.id
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (selectedTab != 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(0.38f)
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("إغلاق", color = customTheme.textPrimary, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    if (selectedCandidates.isNotEmpty()) {
                                        pendingDeleteCandidates = selectedCandidates
                                    }
                                },
                                enabled = selectedCandidates.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(0.62f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("cleaner_delete_selected_button")
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (selectedCandidates.isNotEmpty()) {
                                        "حذف المحدد (${selectedCandidates.size} • ${LocalMediaScanner.formatFileSize(selectedBytes)})"
                                    } else {
                                        "اختر ملفات للحذف"
                                    },
                                    color = Color.White,
                                    fontSize = 12.sp,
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

    if (pendingDeleteCandidates.isNotEmpty()) {
        val count = pendingDeleteCandidates.size
        val sizeStr = LocalMediaScanner.formatFileSize(pendingDeleteCandidates.sumOf { it.sizeBytes.coerceAtLeast(0L) })
        AlertDialog(
            onDismissRequest = { pendingDeleteCandidates = emptyList() },
            containerColor = customTheme.surface,
            title = {
                Text(
                    text = "تأكيد حذف الملفات المحددة",
                    color = customTheme.textPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = "سيتم حذف $count ملف بشكل نهائي لتوفير مساحة $sizeStr. هل تريد المتابعة؟",
                    color = customTheme.textSecondary,
                    fontSize = 13.5.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = pendingDeleteCandidates
                        pendingDeleteCandidates = emptyList()
                        onDeleteCandidates(toDelete)
                        selectedIds = selectedIds - toDelete.map { it.id }.toSet()
                        rescan()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = YouTubeRed),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("حذف الآن", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteCandidates = emptyList() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("إلغاء", color = customTheme.textPrimary)
                }
            }
        )
    }
}

@Composable
private fun CacheCategoryRow(
    title: String,
    subtitle: String,
    sizeFormatted: String,
    accent: Color
) {
    val customTheme = LocalCustomTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = customTheme.surfaceVariant,
        border = BorderStroke(0.7.dp, customTheme.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Cached, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = customTheme.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = customTheme.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = sizeFormatted,
                color = accent,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun CleanerCandidateRow(
    candidate: CleanerMediaCandidate,
    isSelected: Boolean,
    accent: Color,
    onToggle: () -> Unit
) {
    val customTheme = LocalCustomTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) accent.copy(alpha = 0.12f) else customTheme.surface,
        border = BorderStroke(0.8.dp, if (isSelected) accent.copy(alpha = 0.6f) else customTheme.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(checkedColor = accent)
            )
            Box(
                modifier = Modifier
                    .size(56.dp, 38.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.Black)
            ) {
                RealMediaThumbnail(
                    uriString = candidate.uriString,
                    localFilePath = candidate.localFilePath,
                    thumbnailLocalPath = candidate.thumbnailPath.takeIf { it.isNotBlank() },
                    youtubeVideoId = candidate.youtubeVideoId,
                    mediaType = candidate.mediaType,
                    contentDescription = candidate.title,
                    targetWidthDp = 112,
                    targetHeightDp = 76,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = candidate.title,
                        color = customTheme.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (candidate.isRecommendedToKeep) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "الأصلي",
                                color = Color(0xFF10B981),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = listOfNotNull(
                        candidate.folderName.takeIf { it.isNotBlank() },
                        candidate.durationFormatted.takeIf { it.isNotBlank() },
                        candidate.sizeFormatted.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    color = customTheme.textSecondary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyCleanerState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val customTheme = LocalCustomTheme.current
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(48.dp))
            Text(
                text = title,
                color = customTheme.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = subtitle,
                color = customTheme.textSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
