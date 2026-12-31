package com.example.ui.montage

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.addons.MediaProcessingEngine
import com.example.data.local.RealMediaThumbnail
import com.example.montage.MontageBitmapAndExportEngine
import com.example.montage.MontageBookmarkItem
import com.example.montage.MontageExportRecord
import com.example.montage.MontageProject
import com.example.montage.MontageStudioSettings
import com.example.montage.StudioExportQuality
import com.example.montage.StudioTemplatePreset

/**
 * MR Tubi Pro Montage & Design Studio Hub Screen (Light Icy-White & Sky-Blue Theme):
 * - Opens immediately from Add-ons Store or Home Screen Shortcut
 * - Prominent "إضافة فيديو للمونتاج" hero card
 * - Integrated Quick Trim & Audio MP3 cards
 * - Edited / Exported videos in a clean 2-column Grid
 * - Auto-saved Projects & Drafts + Ready Templates
 * - Settings button with "إضافة اختصار المونتاج إلى الشاشة الرئيسية"
 */
@Composable
fun MontageStudioHubScreen(
    projects: List<MontageProject>,
    exportedVideos: List<MontageExportRecord>,
    bookmarks: List<MontageBookmarkItem>,
    studioSettings: MontageStudioSettings,
    onAddVideoClick: () -> Unit,
    onOpenProject: (MontageProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onStartWithTemplate: (StudioTemplatePreset) -> Unit,
    onPlayExportedVideo: (MontageExportRecord) -> Unit,
    onShareExportedVideo: (MontageExportRecord) -> Unit,
    onDeleteExportedRecord: (String) -> Unit,
    onUpdateStudioSettings: ((MontageStudioSettings) -> MontageStudioSettings) -> Unit,
    onPinShortcutFeedback: (String) -> Unit,
    onBack: () -> Unit,
    onQuickTrimVideoClick: () -> Unit = {},
    onAudioMp3StudioClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showSettingsDialog by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MrTubiPalette.Background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("montage_studio_hub_screen")
        ) {
            // Top MR Tubi Studio Header with Settings Button
            Surface(
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("montage_hub_back_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MrTubiPalette.SoftSky),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = MrTubiPalette.SkyDeep, modifier = Modifier.size(19.dp))
                            }
                        }
                        MrTubiStudioLogoBadge(size = 38.dp)
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("MR ", color = MrTubiPalette.InkPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Black)
                                Text("Tubi", color = MrTubiPalette.SkyPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Black)
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MrTubiPalette.SoftSky
                                ) {
                                    Text(
                                        text = "إضافة احترافية",
                                        color = MrTubiPalette.SkyDeep,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "استوديو التصميم المتكامل • قص سريع • MP3 • 4K",
                                color = MrTubiPalette.InkMuted,
                                fontSize = 10.5.sp
                            )
                        }
                    }

                    IconButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier.testTag("montage_hub_settings_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MrTubiPalette.SoftSky),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "إعدادات الاستوديو",
                                tint = MrTubiPalette.InkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Main Scrollable Grid Body
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("montage_hub_grid"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Prominent Add Video Hero Interface
                item(span = { GridItemSpan(2) }) {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.2.dp, MrTubiPalette.SkyPrimary.copy(alpha = 0.4f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("montage_hub_add_video_card")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFFFFFFFF),
                                            MrTubiPalette.SoftSky,
                                            Color(0xFFE0F2FE)
                                        )
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MrTubiPalette.BadgeGradient),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VideoCall,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Text(
                                    text = "ابدأ مشروع مونتاج وتصميم جديد",
                                    color = MrTubiPalette.InkPrimary,
                                    fontSize = 17.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "اختر فيديو من الرئيسية أو الملفات المحلية أو التنزيلات أو البحث أو المحفوظات",
                                    color = MrTubiPalette.InkMuted,
                                    fontSize = 11.5.sp,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onAddVideoClick,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MrTubiPalette.SkyPrimary,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("montage_hub_add_video_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "إضافة فيديو للمونتاج",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                // 1B. Integrated Quick Tools Strip (Fast Video Cut + Audio Studio & MP3 Converter)
                item(span = { GridItemSpan(2) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("montage_hub_integrated_tools_row"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = onQuickTrimVideoClick,
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MrTubiPalette.Border),
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 96.dp)
                                .testTag("montage_hub_quick_trim_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MrTubiPalette.Emerald.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCut,
                                        contentDescription = "قص الفيديو السريع",
                                        tint = MrTubiPalette.Emerald,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = "محرر وقص الفيديو",
                                    color = MrTubiPalette.InkPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "قص سريع بدون فقدان جودة مع كتم الصوت",
                                    color = MrTubiPalette.InkMuted,
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            onClick = onAudioMp3StudioClick,
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MrTubiPalette.Border),
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 96.dp)
                                .testTag("montage_hub_audio_mp3_button")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MrTubiPalette.SoftSky),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.GraphicEq,
                                        contentDescription = "استوديو الصوت وتحويل MP3",
                                        tint = MrTubiPalette.SkyPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = "استوديو الصوت و MP3",
                                    color = MrTubiPalette.InkPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "تحويل أي فيديو إلى MP3 وقص الصوت بدقة",
                                    color = MrTubiPalette.InkMuted,
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 2. Ready Templates for Shorts & Videos
                item(span = { GridItemSpan(2) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MrTubiPalette.SkyPrimary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "قوالب جاهزة للشورتس والفيديوهات",
                                color = MrTubiPalette.InkPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudioTemplatePreset.entries.forEach { preset ->
                                Surface(
                                    onClick = { onStartWithTemplate(preset) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, MrTubiPalette.Border),
                                    modifier = Modifier
                                        .width(196.dp)
                                        .defaultMinSize(minHeight = 68.dp)
                                        .testTag("montage_template_${preset.key}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = preset.titleArabic,
                                            color = MrTubiPalette.SkyDeep,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = preset.subtitleArabic,
                                            color = MrTubiPalette.InkMuted,
                                            fontSize = 10.5.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Saved Projects & Drafts
                if (projects.isNotEmpty()) {
                    item(span = { GridItemSpan(2) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MrTubiPalette.SkyPrimary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "المشاريع والمسودات المحفوظة (${projects.size})",
                                    color = MrTubiPalette.InkPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                projects.forEach { proj ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, MrTubiPalette.BorderStrong),
                                        modifier = Modifier
                                            .width(190.dp)
                                            .clickable { onOpenProject(proj) }
                                            .testTag("montage_draft_card_${proj.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(16f / 9f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color(0xFF0F172A)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (proj.primaryUriString.isNotBlank() || proj.primaryThumbnailPath.isNotBlank()) {
                                                    RealMediaThumbnail(
                                                        uriString = proj.primaryUriString,
                                                        localFilePath = proj.clips.firstOrNull()?.localFilePath?.takeIf { it.isNotBlank() },
                                                        thumbnailLocalPath = proj.primaryThumbnailPath.takeIf { it.isNotBlank() },
                                                        youtubeVideoId = proj.primaryYoutubeId,
                                                        mediaType = "VIDEO",
                                                        contentDescription = proj.title,
                                                        targetWidthDp = 180,
                                                        targetHeightDp = 100,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Icon(Icons.Default.MovieCreation, contentDescription = null, tint = MrTubiPalette.SkyLight, modifier = Modifier.size(30.dp))
                                                }
                                                Text(
                                                    text = MediaProcessingEngine.formatDurationMs(proj.totalDurationMs),
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(4.dp)
                                                        .background(Color(0xCC0F172A), RoundedCornerShape(5.dp))
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            Text(
                                                text = proj.title,
                                                color = MrTubiPalette.InkPrimary,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${proj.clips.size} مقطع • ${proj.transform.aspectRatio.labelArabic}",
                                                    color = MrTubiPalette.InkMuted,
                                                    fontSize = 10.sp
                                                )
                                                IconButton(
                                                    onClick = { onDeleteProject(proj.id) },
                                                    modifier = Modifier.testTag("montage_delete_draft_${proj.id}")
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "حذف المسودة", tint = MrTubiPalette.InkMuted, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Edited Videos Grid Section Header
                item(span = { GridItemSpan(2) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الفيديوهات المعدّلة (${exportedVideos.size})",
                            color = MrTubiPalette.InkPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (bookmarks.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MrTubiPalette.SoftSky
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Bookmark, contentDescription = null, tint = MrTubiPalette.SkyDeep, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "${bookmarks.size} في المحفوظات",
                                        color = MrTubiPalette.SkyDeep,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                if (exportedVideos.isEmpty()) {
                    item(span = { GridItemSpan(2) }) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MrTubiPalette.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("montage_hub_empty_grid")
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = MrTubiPalette.SkyPrimary, modifier = Modifier.size(30.dp))
                                Text(
                                    text = "ستظهر الفيديوهات المعدّلة هنا بشكل شبكة",
                                    color = MrTubiPalette.InkPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "اضغط «إضافة فيديو للمونتاج» للبدء بتصميم أول فيديو احترافي بدون علامة مائية.",
                                    color = MrTubiPalette.InkMuted,
                                    fontSize = 11.5.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(exportedVideos, key = { it.id }) { record ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, MrTubiPalette.Border),
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlayExportedVideo(record) }
                                .testTag("montage_exported_grid_item_${record.id}")
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .background(Color(0xFF0F172A)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    RealMediaThumbnail(
                                        uriString = record.outputPath,
                                        localFilePath = record.outputPath,
                                        thumbnailLocalPath = record.coverPath.takeIf { it.isNotBlank() },
                                        youtubeVideoId = "",
                                        mediaType = if (record.isAudioOnly) "AUDIO" else "VIDEO",
                                        contentDescription = record.title,
                                        targetWidthDp = 220,
                                        targetHeightDp = 140,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(MrTubiPalette.SkyPrimary.copy(alpha = 0.9f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "تشغيل", tint = Color.White, modifier = Modifier.size(22.dp))
                                    }
                                    Text(
                                        text = record.qualityLabel,
                                        color = Color.White,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .background(MrTubiPalette.SkyDeep, RoundedCornerShape(5.dp))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                    if (record.durationFormatted.isNotBlank()) {
                                        Text(
                                            text = record.durationFormatted,
                                            color = Color.White,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(6.dp)
                                                .background(Color(0xCC0F172A), RoundedCornerShape(5.dp))
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = record.title,
                                        color = MrTubiPalette.InkPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${record.fileSizeFormatted} • ${record.aspectLabel}",
                                        color = MrTubiPalette.InkMuted,
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        IconButton(onClick = { onShareExportedVideo(record) }) {
                                            Icon(Icons.Default.Share, contentDescription = "مشاركة", tint = MrTubiPalette.SkyPrimary, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDeleteExportedRecord(record.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "حذف من القائمة", tint = MrTubiPalette.InkMuted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(2) }) { Spacer(modifier = Modifier.height(32.dp)) }
            }
        }
    }

    if (showSettingsDialog) {
        MontageStudioSettingsDialog(
            settings = studioSettings,
            onUpdateSettings = onUpdateStudioSettings,
            onPinShortcutToHomeScreen = {
                val (_, message) = MontageBitmapAndExportEngine.pinMontageStudioShortcut(context)
                onPinShortcutFeedback(message)
            },
            onDismiss = { showSettingsDialog = false }
        )
    }
}

@Composable
fun MontageStudioSettingsDialog(
    settings: MontageStudioSettings,
    onUpdateSettings: ((MontageStudioSettings) -> MontageStudioSettings) -> Unit,
    onPinShortcutToHomeScreen: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = "إعدادات استوديو MR Tubi",
                color = MrTubiPalette.InkPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.testTag("montage_settings_dialog_body")
            ) {
                // Dedicated Home Screen Shortcut Pinning Button!
                Button(
                    onClick = onPinShortcutToHomeScreen,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MrTubiPalette.SkyPrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("montage_settings_pin_shortcut_button")
                ) {
                    Icon(Icons.Default.AddToHomeScreen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "إضافة اختصار المونتاج إلى الشاشة الرئيسية",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                HorizontalDivider(color = MrTubiPalette.Border)

                StudioToggleLine(
                    title = "الحفظ التلقائي للمشاريع والمسودات",
                    checked = settings.autoSaveEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoSaveEnabled = v) } }
                )
                StudioToggleLine(
                    title = "إظهار حدود أزرار الشورتس الآمنة تلقائياً",
                    checked = settings.showShortsSafeZoneByDefault,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showShortsSafeZoneByDefault = v) } }
                )
                StudioToggleLine(
                    title = "حفظ نسخة في المعرض والتنزيلات معاً",
                    checked = settings.saveCopyToGalleryByDefault,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(saveCopyToGalleryByDefault = v) } }
                )

                Text(
                    text = "جودة التصدير الافتراضية (بدون علامة مائية)",
                    color = MrTubiPalette.SkyDeep,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioExportQuality.entries.forEach { q ->
                        val selected = settings.defaultExportQuality == q
                        OutlinedButton(
                            onClick = { onUpdateSettings { it.copy(defaultExportQuality = q) } },
                            border = BorderStroke(1.2.dp, if (selected) MrTubiPalette.SkyPrimary else MrTubiPalette.Border),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = q.key.uppercase(),
                                color = if (selected) MrTubiPalette.SkyDeep else MrTubiPalette.InkPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("تم", color = MrTubiPalette.SkyDeep, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun StudioToggleLine(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = MrTubiPalette.InkPrimary,
            fontSize = 12.5.sp,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MrTubiPalette.SkyPrimary
            )
        )
    }
}
