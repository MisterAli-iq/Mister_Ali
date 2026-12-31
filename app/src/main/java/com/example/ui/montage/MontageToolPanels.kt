package com.example.ui.montage

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.core.content.ContextCompat
import com.example.addons.MediaProcessingEngine
import com.example.montage.CanvasBackgroundStyle
import com.example.montage.ClipTransitionType
import com.example.montage.MontageArabicFont
import com.example.montage.MontageBitmapAndExportEngine
import com.example.montage.MontageProject
import com.example.montage.OverlayKeyframe
import com.example.montage.OverlayMaskShape
import com.example.montage.StudioAspectRatio
import com.example.montage.StudioSoundEffect
import com.example.montage.StudioTemplatePreset
import com.example.montage.TextAlignmentMode
import com.example.montage.TextAnimationType
import com.example.montage.TimelineAudioTrack
import com.example.montage.TimelineTextOverlay
import com.example.montage.TimelineVideoClip
import com.example.montage.TimelineVisualOverlay
import com.example.montage.VideoEffectType
import java.util.UUID

enum class MontageEditorToolTab(val key: String, val labelArabic: String) {
    TRIM_SPLIT("trim_split", "قص وتقسيم"),
    TRANSFORM("transform", "أبعاد وتدوير"),
    FILTERS("filters", "فلاتر ومؤثرات"),
    TEXT_CAPTIONS("text_captions", "نصوص وترجمة"),
    OVERLAYS_DRAW("overlays_draw", "ملصقات وPIP"),
    AUDIO("audio", "صوت وموسيقى"),
    TEMPLATES("templates", "قوالب جاهزة")
}

private val STUDIO_SWATCHES = listOf(
    0xFFFFFFFF, 0xFFFACC15, 0xFFEC4899, 0xFF38BDF8, 0xFF10B981,
    0xFFEF4444, 0xFF7C3AED, 0xFF0A0B14, 0xFF1E293B
)

private val STUDIO_FILTER_PRESETS = listOf(
    "original" to "أصلي",
    "cinematic" to "سينمائي",
    "warm_gold" to "ذهبي دافئ",
    "cool_teal" to "أزرق بارد",
    "vintage" to "كلاسيكي",
    "vivid_pop" to "ألوان حية",
    "noir_bw" to "أبيض وأسود"
)

private val STUDIO_STICKERS = listOf("🔥", "⭐", "❤️", "🎬", "✨", "🕌", "🎵", "👑", "💥", "🎯", "⚡", "🌙")
private val STUDIO_SHAPES = listOf("⬛" to "مربع", "⚪" to "دائرة", "⭐" to "نجمة", "🏷️" to "شارة")
private val STUDIO_ARROWS = listOf("⬅️" to "سهم يسار", "➡️" to "سهم يمين", "⬆️" to "سهم أعلى", "⬇️" to "سهم أسفل")

@Composable
fun MontageToolPanelContent(
    activeTab: MontageEditorToolTab,
    project: MontageProject,
    playheadMs: Long,
    selectedClip: TimelineVideoClip?,
    selectedText: TimelineTextOverlay?,
    selectedVisual: TimelineVisualOverlay?,
    selectedAudio: TimelineAudioTrack?,
    isDrawingMode: Boolean,
    brushColorHex: Long,
    brushWidthDp: Float,
    isRecordingVoiceover: Boolean,
    onMutateProject: (String, (MontageProject) -> MontageProject) -> Unit,
    onSplitAtPlayhead: () -> Unit,
    onFreezeFrameAtPlayhead: () -> Unit,
    onRequestAddVideo: () -> Unit,
    onRequestPickMusic: () -> Unit,
    onRequestAddPipVideo: () -> Unit,
    onExtractAudioMp3Now: () -> Unit,
    onToggleDrawingMode: (Boolean) -> Unit,
    onBrushColorChange: (Long) -> Unit,
    onBrushWidthChange: (Float) -> Unit,
    onToggleVoiceoverRecording: () -> Unit,
    onSelectTextId: (String?) -> Unit,
    onSelectVisualId: (String?) -> Unit,
    onSelectAudioId: (String?) -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accentPink = Color(0xFFEC4899)
    val accentPurple = Color(0xFF7C3AED)
    val accentGold = Color(0xFFE5C07B)
    val accentGreen = Color(0xFF10B981)
    val panelSurface = Color(0xFF14182B)

    // Android Photo Picker (Play Policy compliant — zero storage permission needed!)
    val pipImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val newOverlay = TimelineVisualOverlay(
                label = "صورة PIP",
                kind = "PIP_IMAGE",
                mediaUriString = uri.toString(),
                startMs = playheadMs,
                endMs = (playheadMs + 5_000L).coerceAtMost(project.totalDurationMs.coerceAtLeast(playheadMs + 2_000L)),
                xFraction = 0.5f,
                yFraction = 0.4f,
                scale = 1.0f,
                opacity = 1.0f
            )
            onMutateProject("إضافة صورة فوق الفيديو") { p ->
                p.copy(visualOverlays = p.visualOverlays + newOverlay)
            }
            onSelectVisualId(newOverlay.id)
            onStatusMessage("تمت إضافة الصورة فوق الفيديو — يمكنك تحريكها وإزالة خلفيتها")
        }
    }

    // Runtime RECORD_AUDIO permission request ONLY when user taps Voiceover Record
    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleVoiceoverRecording()
        } else {
            onStatusMessage("يتطلب تسجيل التعليق الصوتي السماح بإذن الميكروفون")
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0E1120))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (activeTab) {
            // 1. TRIM, SPLIT, SPEED, REVERSE, FREEZE, TRANSITIONS
            MontageEditorToolTab.TRIM_SPLIT -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSplitAtPlayhead,
                        colors = ButtonDefaults.buttonColors(containerColor = accentPink),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("montage_panel_split_button")
                    ) {
                        Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تقسيم هنا", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onRequestAddVideo,
                        border = BorderStroke(1.dp, accentPurple),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("montage_panel_add_video_button")
                    ) {
                        Icon(Icons.Default.VideoCall, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة فيديو", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (selectedClip != null) {
                    val srcMax = selectedClip.sourceDurationMs.coerceAtLeast(2_000L).toFloat()
                    Text(
                        text = "قص البداية والنهاية: ${MediaProcessingEngine.formatDurationMs(selectedClip.trimStartMs)} ← ${MediaProcessingEngine.formatDurationMs(selectedClip.trimEndMs)}",
                        color = accentGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    RangeSlider(
                        value = selectedClip.trimStartMs.toFloat().coerceIn(0f, srcMax - 500f)..selectedClip.trimEndMs.toFloat().coerceIn(500f, srcMax),
                        onValueChange = { range ->
                            val s = range.start.toLong()
                            val e = range.endInclusive.toLong().coerceAtLeast(s + 500L)
                            onMutateProject("تعديل قص الفيديو") { p ->
                                p.copy(clips = p.clips.map { if (it.id == selectedClip.id) it.copy(trimStartMs = s, trimEndMs = e) else it })
                            }
                        },
                        valueRange = 0f..srcMax,
                        colors = SliderDefaults.colors(thumbColor = accentPink, activeTrackColor = accentPink)
                    )

                    // Speed Control (Slow & Fast Motion 0.25x .. 4.0x)
                    Text(
                        text = "سرعة الفيديو: ${"%.2f".format(selectedClip.speed)}x (بطيء / سريع)",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f).forEach { sp ->
                            val active = kotlin.math.abs(selectedClip.speed - sp) < 0.05f
                            ToolChip(
                                label = "${sp}x",
                                selected = active,
                                onClick = {
                                    onMutateProject("تغيير سرعة الفيديو") { p ->
                                        p.copy(clips = p.clips.map { if (it.id == selectedClip.id) it.copy(speed = sp) else it })
                                    }
                                }
                            )
                        }
                    }

                    // Reverse, Freeze Frame, Duplicate, Delete Clip
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToolChip(
                            label = if (selectedClip.isReversed) "عكس الفيديو: مفعّل ✓" else "عكس الفيديو",
                            selected = selectedClip.isReversed,
                            onClick = {
                                onMutateProject("عكس الفيديو") { p ->
                                    p.copy(clips = p.clips.map { if (it.id == selectedClip.id) it.copy(isReversed = !it.isReversed) else it })
                                }
                            },
                            testTag = "montage_reverse_clip_button"
                        )
                        ToolChip(
                            label = "تجميد إطار (3 ث)",
                            selected = false,
                            onClick = onFreezeFrameAtPlayhead,
                            testTag = "montage_freeze_frame_button"
                        )
                        ToolChip(
                            label = "تكرار المقطع",
                            selected = false,
                            onClick = {
                                onMutateProject("تكرار المقطع") { p ->
                                    val copy = selectedClip.copy(id = UUID.randomUUID().toString(), title = "${selectedClip.title} (نسخة)")
                                    p.copy(clips = p.clips + copy)
                                }
                            }
                        )
                        if (project.clips.size > 1) {
                            ToolChip(
                                label = "حذف المقطع",
                                selected = false,
                                onClick = {
                                    onMutateProject("حذف المقطع") { p ->
                                        p.copy(clips = p.clips.filterNot { it.id == selectedClip.id })
                                    }
                                }
                            )
                        }
                    }

                    // Transitions between clips
                    Text(
                        text = "الانتقال إلى المقطع التالي",
                        color = accentGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ClipTransitionType.entries.forEach { tr ->
                            ToolChip(
                                label = tr.labelArabic,
                                selected = selectedClip.transitionToNext == tr,
                                onClick = {
                                    onMutateProject("تغيير الانتقال") { p ->
                                        p.copy(clips = p.clips.map { if (it.id == selectedClip.id) it.copy(transitionToNext = tr) else it })
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 2. ASPECT RATIO, ROTATE, FLIP, CROP ZOOM, BACKGROUND, SHORTS SAFE-ZONE
            MontageEditorToolTab.TRANSFORM -> {
                Text("أبعاد الفيديو الجاهزة", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioAspectRatio.entries.forEach { ar ->
                        ToolChip(
                            label = ar.labelArabic,
                            selected = project.transform.aspectRatio == ar,
                            onClick = {
                                onMutateProject("تغيير الأبعاد") { p ->
                                    p.copy(transform = p.transform.copy(aspectRatio = ar))
                                }
                            },
                            testTag = "montage_aspect_${ar.key}"
                        )
                    }
                }

                // Rotate & Flip H/V
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolChip(
                        label = "تدوير +90° (${project.transform.rotationDegrees}°)",
                        selected = project.transform.rotationDegrees != 0,
                        onClick = {
                            onMutateProject("تدوير الفيديو") { p ->
                                p.copy(transform = p.transform.copy(rotationDegrees = (p.transform.rotationDegrees + 90) % 360))
                            }
                        }
                    )
                    ToolChip(
                        label = "قلب أفقي",
                        selected = project.transform.flipHorizontal,
                        onClick = {
                            onMutateProject("قلب أفقي") { p ->
                                p.copy(transform = p.transform.copy(flipHorizontal = !p.transform.flipHorizontal))
                            }
                        }
                    )
                    ToolChip(
                        label = "قلب عمودي",
                        selected = project.transform.flipVertical,
                        onClick = {
                            onMutateProject("قلب عمودي") { p ->
                                p.copy(transform = p.transform.copy(flipVertical = !p.transform.flipVertical))
                            }
                        }
                    )
                }

                // Crop Zoom
                Text(
                    text = "تكبير وقص الإطار: ${"%.2f".format(project.transform.cropZoom)}x",
                    color = Color.White,
                    fontSize = 12.sp
                )
                Slider(
                    value = project.transform.cropZoom,
                    onValueChange = { z ->
                        onMutateProject("تعديل التكبير") { p ->
                            p.copy(transform = p.transform.copy(cropZoom = z))
                        }
                    },
                    valueRange = 1.0f..2.5f,
                    colors = SliderDefaults.colors(thumbColor = accentPink, activeTrackColor = accentPink)
                )

                // Fill Screen / Blurred / Colored Background
                Text("خلفية الإطار", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CanvasBackgroundStyle.entries.forEach { bg ->
                        ToolChip(
                            label = bg.labelArabic,
                            selected = project.transform.backgroundStyle == bg,
                            onClick = {
                                onMutateProject("تغيير خلفية الفيديو") { p ->
                                    p.copy(transform = p.transform.copy(backgroundStyle = bg))
                                }
                            }
                        )
                    }
                }
                if (project.transform.backgroundStyle == CanvasBackgroundStyle.SOLID_COLOR) {
                    ColorSwatchRow(
                        selectedHex = project.transform.backgroundColorHex,
                        onSelect = { hex ->
                            onMutateProject("لون الخلفية") { p ->
                                p.copy(transform = p.transform.copy(backgroundColorHex = hex))
                            }
                        }
                    )
                }

                // Shorts Safe-Zone Guides Switch
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = panelSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("حدود أزرار الشورتس الآمنة", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text("توضح أماكن أزرار الإعجاب والوصف حتى لا تتغطى النصوص", color = Color(0xFF94A3B8), fontSize = 10.5.sp)
                        }
                        Switch(
                            checked = project.showShortsSafeGuides,
                            onCheckedChange = { checked ->
                                onMutateProject("إظهار الحدود الآمنة") { p -> p.copy(showShortsSafeGuides = checked) }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentPink),
                            modifier = Modifier.testTag("montage_safe_zone_switch")
                        )
                    }
                }
            }

            // 3. FILTERS, COLOR GRADING (Brightness, Contrast, Saturation, Warmth, Sharpness) & VISUAL EFFECTS
            MontageEditorToolTab.FILTERS -> {
                Text("الفلاتر الجاهزة", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    STUDIO_FILTER_PRESETS.forEach { (key, label) ->
                        ToolChip(
                            label = label,
                            selected = project.colorGrading.filterKey == key,
                            onClick = {
                                onMutateProject("تطبيق فلتر") { p ->
                                    p.copy(colorGrading = p.colorGrading.copy(filterKey = key))
                                }
                            }
                        )
                    }
                }

                Text("المؤثرات البصرية على الفيديو", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VideoEffectType.entries.forEach { eff ->
                        ToolChip(
                            label = eff.labelArabic,
                            selected = project.colorGrading.visualEffect == eff,
                            onClick = {
                                onMutateProject("تطبيق مؤثر بصري") { p ->
                                    p.copy(colorGrading = p.colorGrading.copy(visualEffect = eff))
                                }
                            }
                        )
                    }
                }

                GradingSlider("السطوع", project.colorGrading.brightness, -0.4f..0.4f) { v ->
                    onMutateProject("تعديل السطوع") { p -> p.copy(colorGrading = p.colorGrading.copy(brightness = v)) }
                }
                GradingSlider("التباين", project.colorGrading.contrast, -0.4f..0.6f) { v ->
                    onMutateProject("تعديل التباين") { p -> p.copy(colorGrading = p.colorGrading.copy(contrast = v)) }
                }
                GradingSlider("التشبع", project.colorGrading.saturation, -1.0f..0.8f) { v ->
                    onMutateProject("تعديل التشبع") { p -> p.copy(colorGrading = p.colorGrading.copy(saturation = v)) }
                }
                GradingSlider("الحرارة اللونية", project.colorGrading.warmth, -0.5f..0.5f) { v ->
                    onMutateProject("تعديل الحرارة") { p -> p.copy(colorGrading = p.colorGrading.copy(warmth = v)) }
                }
                GradingSlider("الحدة", project.colorGrading.sharpness, 0f..1.0f) { v ->
                    onMutateProject("تعديل الحدة") { p -> p.copy(colorGrading = p.colorGrading.copy(sharpness = v)) }
                }
            }

            // 4. ARABIC TEXTS & TIMED CAPTIONS/LYRICS (Position anywhere on screen, start/end timestamp, Arabic fonts, shadow, stroke, bg, align, enter/exit anim, keyframes)
            MontageEditorToolTab.TEXT_CAPTIONS -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val newTxt = TimelineTextOverlay(
                                text = "نص جديد",
                                startMs = playheadMs,
                                endMs = (playheadMs + 4_000L).coerceAtMost(project.totalDurationMs.coerceAtLeast(playheadMs + 1_500L)),
                                xFraction = 0.5f,
                                yFraction = 0.5f
                            )
                            onMutateProject("إضافة نص") { p -> p.copy(textOverlays = p.textOverlays + newTxt) }
                            onSelectTextId(newTxt.id)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentPink),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("montage_add_text_button")
                    ) {
                        Icon(Icons.Default.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة نص", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val newCap = TimelineTextOverlay(
                                text = "ترجمة / كلمات متزامنة",
                                startMs = playheadMs,
                                endMs = (playheadMs + 3_500L).coerceAtMost(project.totalDurationMs.coerceAtLeast(playheadMs + 1_500L)),
                                xFraction = 0.5f,
                                yFraction = 0.84f,
                                fontSizeSp = 19f,
                                isCaption = true
                            )
                            onMutateProject("إضافة ترجمة زمنية") { p -> p.copy(textOverlays = p.textOverlays + newCap) }
                            onSelectTextId(newCap.id)
                        },
                        border = BorderStroke(1.dp, accentGold),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("montage_add_caption_button")
                    ) {
                        Icon(Icons.Default.Subtitles, contentDescription = null, tint = accentGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ترجمة وكلمات", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (selectedText != null) {
                    val totalMax = project.totalDurationMs.coerceAtLeast(2_000L).toFloat()
                    OutlinedTextField(
                        value = selectedText.text,
                        onValueChange = { v ->
                            onMutateProject("تعديل النص") { p ->
                                p.copy(textOverlays = p.textOverlays.map { if (it.id == selectedText.id) it.copy(text = v) else it })
                            }
                        },
                        label = { Text("محتوى النص (اسحبه على الشاشة لتحريكه)", fontSize = 11.sp) },
                        singleLine = false,
                        maxLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = accentPink,
                            unfocusedBorderColor = Color(0xFF334155)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("montage_text_input")
                    )

                    Text(
                        text = "وقت الظهور والاختفاء: ${MediaProcessingEngine.formatDurationMs(selectedText.startMs)} ← ${MediaProcessingEngine.formatDurationMs(selectedText.endMs)}",
                        color = accentGold,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    RangeSlider(
                        value = selectedText.startMs.toFloat().coerceIn(0f, totalMax - 500f)..selectedText.endMs.toFloat().coerceIn(500f, totalMax),
                        onValueChange = { r ->
                            val s = r.start.toLong()
                            val e = r.endInclusive.toLong().coerceAtLeast(s + 500L)
                            onMutateProject("توقيت النص") { p ->
                                p.copy(textOverlays = p.textOverlays.map { if (it.id == selectedText.id) it.copy(startMs = s, endMs = e) else it })
                            }
                        },
                        valueRange = 0f..totalMax,
                        colors = SliderDefaults.colors(thumbColor = accentGold, activeTrackColor = accentGold)
                    )

                    // Bundled Arabic Fonts!
                    Text("الخطوط العربية", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MontageArabicFont.entries.forEach { f ->
                            Surface(
                                onClick = {
                                    onMutateProject("تغيير الخط العربي") { p ->
                                        p.copy(textOverlays = p.textOverlays.map { if (it.id == selectedText.id) it.copy(font = f) else it })
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selectedText.font == f) accentPink.copy(alpha = 0.28f) else panelSurface,
                                border = BorderStroke(1.dp, if (selectedText.font == f) accentPink else Color(0xFF2B304D)),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("montage_font_${f.key}")
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = f.arabicLabel,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontFamily = f.toComposeFontFamily()
                                    )
                                }
                            }
                        }
                    }

                    // Text Color & Size
                    ColorSwatchRow(
                        selectedHex = selectedText.textColorHex,
                        onSelect = { hex ->
                            onMutateProject("لون النص") { p ->
                                p.copy(textOverlays = p.textOverlays.map { if (it.id == selectedText.id) it.copy(textColorHex = hex) else it })
                            }
                        }
                    )
                    GradingSlider("حجم النص (${selectedText.fontSizeSp.toInt()})", selectedText.fontSizeSp, 14f..48f) { sz ->
                        onMutateProject("حجم النص") { p ->
                            p.copy(textOverlays = p.textOverlays.map { if (it.id == selectedText.id) it.copy(fontSizeSp = sz) else it })
                        }
                    }

                    // Shadow, Stroke, Background Box, Alignment & Keyframe
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ToolChip("ظل", selectedText.hasShadow) {
                            onMutateProject("ظل النص") { p ->
                                p.copy(textOverlays = p.textOverlays.map { if (it.id == selectedText.id) it.copy(hasShadow = !it.hasShadow) else it })
                            }
                        }
                        ToolChip("حدود", selectedText.hasStroke) {
                            onMutateProject("حدود النص") { p ->
                                p.copy(textOverlays = p.textOverlays.map { if (it.id == selectedText.id) it.copy(hasStroke = !it.hasStroke) else it })
                            }
                        }
                        ToolChip("خلفية", selectedText.hasBackgroundBox) {
                            onMutateProject("خلفية النص") { p ->
                                p.copy(textOverlays = p.textOverlays.map { if (it.id == selectedText.id) it.copy(hasBackgroundBox = !it.hasBackgroundBox) else it })
                            }
                        }
                        TextAlignmentMode.entries.forEach { al ->
                            ToolChip("محاذاة: ${al.labelArabic}", selectedText.alignment == al) {
                                onMutateProject("محاذاة النص") { p ->
                                    p.copy(textOverlays = p.textOverlays.map { if (it.id == selectedText.id) it.copy(alignment = al) else it })
                                }
                            }
                        }
                    }

                    // Entrance & Exit Animations
                    Text("حركة الظهور", color = accentGold, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextAnimationType.entries.forEach { anim ->
                            ToolChip(anim.labelArabic, selectedText.enterAnimation == anim) {
                                onMutateProject("حركة ظهور النص") { p ->
                                    p.copy(textOverlays = p.textOverlays.map { if (it.id == selectedText.id) it.copy(enterAnimation = anim) else it })
                                }
                            }
                        }
                    }

                    Text("حركة الاختفاء", color = accentGold, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextAnimationType.entries.forEach { anim ->
                            ToolChip(anim.labelArabic, selectedText.exitAnimation == anim) {
                                onMutateProject("حركة اختفاء النص") { p ->
                                    p.copy(textOverlays = p.textOverlays.map { if (it.id == selectedText.id) it.copy(exitAnimation = anim) else it })
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val kf = OverlayKeyframe(
                                    timeMs = playheadMs,
                                    xFraction = selectedText.xFraction,
                                    yFraction = selectedText.yFraction,
                                    scale = 1f,
                                    opacity = 1f
                                )
                                onMutateProject("إضافة إطار مفتاحي للنص") { p ->
                                    p.copy(textOverlays = p.textOverlays.map {
                                        if (it.id == selectedText.id) it.copy(keyframes = it.keyframes + kf) else it
                                    })
                                }
                                onStatusMessage("تم حفظ إطار مفتاحي للنص عند ${MediaProcessingEngine.formatDurationMs(playheadMs)}")
                            },
                            border = BorderStroke(1.dp, accentGold),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, tint = accentGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إطار مفتاحي (${selectedText.keyframes.size})", color = accentGold, fontSize = 11.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                onMutateProject("حذف النص") { p ->
                                    p.copy(textOverlays = p.textOverlays.filterNot { it.id == selectedText.id })
                                }
                                onSelectTextId(null)
                            },
                            border = BorderStroke(1.dp, Color(0xFFEF4444)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حذف", color = Color(0xFFEF4444), fontSize = 11.5.sp)
                        }
                    }
                }
            }

            // 5. STICKERS, SHAPES, ARROWS, FREEHAND DRAWING, PIP IMAGE/VIDEO, BACKGROUND REMOVAL, MASKS, KEYFRAMES
            MontageEditorToolTab.OVERLAYS_DRAW -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            pipImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentPurple),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("montage_add_pip_image_button")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("صورة PIP", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onRequestAddPipVideo,
                        border = BorderStroke(1.dp, accentPink),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("montage_add_pip_video_button")
                    ) {
                        Icon(Icons.Default.VideoCall, contentDescription = null, tint = accentPink, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("فيديو PIP", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Freehand Drawing Mode Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolChip(
                        label = if (isDrawingMode) "وضع الرسم الحر: مفعّل ✏️" else "تفعيل الرسم على الفيديو ✏️",
                        selected = isDrawingMode,
                        onClick = { onToggleDrawingMode(!isDrawingMode) },
                        testTag = "montage_drawing_mode_toggle"
                    )
                    if (project.drawingStrokes.isNotEmpty()) {
                        ToolChip("مسح الرسم", false) {
                            onMutateProject("مسح الرسم") { p -> p.copy(drawingStrokes = emptyList()) }
                        }
                    }
                }
                if (isDrawingMode) {
                    ColorSwatchRow(selectedHex = brushColorHex, onSelect = onBrushColorChange)
                    GradingSlider("سُمك الفرشاة (${brushWidthDp.toInt()})", brushWidthDp, 2f..18f, onBrushWidthChange)
                }

                // Stickers Strip
                Text("ملصقات", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    STUDIO_STICKERS.forEach { emoji ->
                        Surface(
                            onClick = {
                                val item = TimelineVisualOverlay(
                                    label = "ملصق",
                                    kind = "STICKER",
                                    stickerEmoji = emoji,
                                    startMs = playheadMs,
                                    endMs = (playheadMs + 5_000L).coerceAtMost(project.totalDurationMs.coerceAtLeast(playheadMs + 1_500L))
                                )
                                onMutateProject("إضافة ملصق") { p -> p.copy(visualOverlays = p.visualOverlays + item) }
                                onSelectVisualId(item.id)
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = panelSurface,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }

                // Shapes & Arrows
                Text("أشكال وأسهم", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (STUDIO_SHAPES + STUDIO_ARROWS).forEach { (sym, label) ->
                        ToolChip("$sym $label", false) {
                            val item = TimelineVisualOverlay(
                                label = label,
                                kind = if (STUDIO_ARROWS.any { it.second == label }) "ARROW" else "SHAPE",
                                stickerEmoji = sym,
                                startMs = playheadMs,
                                endMs = (playheadMs + 4_500L).coerceAtMost(project.totalDurationMs.coerceAtLeast(playheadMs + 1_500L))
                            )
                            onMutateProject("إضافة $label") { p -> p.copy(visualOverlays = p.visualOverlays + item) }
                            onSelectVisualId(item.id)
                        }
                    }
                }

                // Selected PIP / Sticker Controls: Scale, Opacity, Remove Background, Mask Shape, Keyframe
                if (selectedVisual != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = panelSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("تعديل الطبقة: ${selectedVisual.label}", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            GradingSlider("الحجم (${"%.1f".format(selectedVisual.scale)}x)", selectedVisual.scale, 0.4f..2.6f) { sc ->
                                onMutateProject("تعديل حجم الطبقة") { p ->
                                    p.copy(visualOverlays = p.visualOverlays.map { if (it.id == selectedVisual.id) it.copy(scale = sc) else it })
                                }
                            }
                            GradingSlider("الشفافية (${(selectedVisual.opacity * 100).toInt()}%)", selectedVisual.opacity, 0.1f..1.0f) { op ->
                                onMutateProject("تعديل شفافية الطبقة") { p ->
                                    p.copy(visualOverlays = p.visualOverlays.map { if (it.id == selectedVisual.id) it.copy(opacity = op) else it })
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (selectedVisual.kind == "PIP_IMAGE") {
                                    ToolChip(
                                        label = if (selectedVisual.removeBackground) "إزالة الخلفية: مفعّل ✓" else "إزالة خلفية الصورة",
                                        selected = selectedVisual.removeBackground,
                                        onClick = {
                                            onMutateProject("إزالة خلفية الصورة") { p ->
                                                p.copy(visualOverlays = p.visualOverlays.map {
                                                    if (it.id == selectedVisual.id) it.copy(removeBackground = !it.removeBackground) else it
                                                })
                                            }
                                        },
                                        testTag = "montage_pip_remove_bg_button"
                                    )
                                }
                                ToolChip(
                                    label = "◆ إطار مفتاحي (${selectedVisual.keyframes.size})",
                                    selected = selectedVisual.keyframes.isNotEmpty(),
                                    onClick = {
                                        val kf = OverlayKeyframe(
                                            timeMs = playheadMs,
                                            xFraction = selectedVisual.xFraction,
                                            yFraction = selectedVisual.yFraction,
                                            scale = selectedVisual.scale,
                                            opacity = selectedVisual.opacity
                                        )
                                        onMutateProject("إضافة إطار مفتاحي للطبقة") { p ->
                                            p.copy(visualOverlays = p.visualOverlays.map {
                                                if (it.id == selectedVisual.id) it.copy(keyframes = it.keyframes + kf) else it
                                            })
                                        }
                                        onStatusMessage("تمت إضافة إطار مفتاحي للحركة والحجم والشفافية")
                                    },
                                    testTag = "montage_pip_keyframe_button"
                                )
                                ToolChip("حذف الطبقة", false) {
                                    onMutateProject("حذف الطبقة") { p ->
                                        p.copy(visualOverlays = p.visualOverlays.filterNot { it.id == selectedVisual.id })
                                    }
                                    onSelectVisualId(null)
                                }
                            }
                            Text("قناع الطبقة (Mask)", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OverlayMaskShape.entries.forEach { mask ->
                                    ToolChip(mask.labelArabic, selectedVisual.maskShape == mask) {
                                        onMutateProject("تغيير القناع") { p ->
                                            p.copy(visualOverlays = p.visualOverlays.map {
                                                if (it.id == selectedVisual.id) it.copy(maskShape = mask) else it
                                            })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. AUDIO SUITE: PICK MUSIC FROM VIDEO, VOLUME, MUTE ORIGINAL, FADE IN/OUT, EXTRACT MP3, VOICEOVER, SFX, NOISE REDUCTION
            MontageEditorToolTab.AUDIO -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRequestPickMusic,
                        colors = ButtonDefaults.buttonColors(containerColor = accentGreen, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("montage_pick_music_button")
                    ) {
                        Icon(Icons.Default.LibraryMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("اختيار الموسيقى", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            if (isRecordingVoiceover) {
                                onToggleVoiceoverRecording()
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    onToggleVoiceoverRecording()
                                } else {
                                    recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecordingVoiceover) Color(0xFFEF4444) else accentPurple
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("montage_voiceover_button")
                    ) {
                        Icon(
                            imageVector = if (isRecordingVoiceover) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRecordingVoiceover) "إيقاف التسجيل" else "تعليق صوتي",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Original Video Audio Controls
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = panelSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("صوت الفيديو الأصلي (${(project.originalVideoVolume * 100).toInt()}%)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            ToolChip(
                                label = if (project.muteOriginalVideo) "مكتوم 🔇" else "كتم الأصلي",
                                selected = project.muteOriginalVideo,
                                onClick = {
                                    onMutateProject("كتم الصوت الأصلي") { p -> p.copy(muteOriginalVideo = !p.muteOriginalVideo) }
                                },
                                testTag = "montage_mute_original_button"
                            )
                        }
                        Slider(
                            value = project.originalVideoVolume,
                            onValueChange = { v ->
                                onMutateProject("مستوى الصوت الأصلي") { p -> p.copy(originalVideoVolume = v) }
                            },
                            valueRange = 0f..1.5f,
                            enabled = !project.muteOriginalVideo,
                            colors = SliderDefaults.colors(thumbColor = accentGreen, activeTrackColor = accentGreen)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ToolChip(
                                label = if (project.originalFadeInMs > 0L) "تلاشي دخول: ${project.originalFadeInMs / 1000}ث" else "تلاشي دخول",
                                selected = project.originalFadeInMs > 0L,
                                onClick = {
                                    onMutateProject("تلاشي دخول الصوت") { p ->
                                        p.copy(originalFadeInMs = if (p.originalFadeInMs > 0L) 0L else 2_000L)
                                    }
                                }
                            )
                            ToolChip(
                                label = if (project.originalFadeOutMs > 0L) "تلاشي خروج: ${project.originalFadeOutMs / 1000}ث" else "تلاشي خروج",
                                selected = project.originalFadeOutMs > 0L,
                                onClick = {
                                    onMutateProject("تلاشي خروج الصوت") { p ->
                                        p.copy(originalFadeOutMs = if (p.originalFadeOutMs > 0L) 0L else 2_000L)
                                    }
                                }
                            )
                            ToolChip(
                                label = if (project.noiseReductionOnOriginal) "تقليل الضوضاء ✓" else "تقليل الضوضاء",
                                selected = project.noiseReductionOnOriginal,
                                onClick = {
                                    onMutateProject("تقليل الضوضاء") { p ->
                                        p.copy(noiseReductionOnOriginal = !p.noiseReductionOnOriginal)
                                    }
                                }
                            )
                            ToolChip(
                                label = "استخراج الصوت MP3",
                                selected = false,
                                onClick = onExtractAudioMp3Now,
                                testTag = "montage_extract_mp3_button"
                            )
                        }
                    }
                }

                // Sound Effects (SFX)
                Text("مؤثرات صوتية جاهزة (معاينة وإضافة)", color = accentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioSoundEffect.entries.forEach { sfx ->
                        ToolChip("⚡ ${sfx.labelArabic}", false) {
                            MontageBitmapAndExportEngine.playSoundEffectPreview(sfx)
                            val tr = TimelineAudioTrack(
                                title = sfx.labelArabic,
                                uriString = "",
                                soundEffect = sfx,
                                startAtTimelineMs = playheadMs,
                                trimStartMs = 0L,
                                trimEndMs = sfx.durationMs
                            )
                            onMutateProject("إضافة مؤثر صوتي") { p -> p.copy(audioTracks = p.audioTracks + tr) }
                            onSelectAudioId(tr.id)
                        }
                    }
                }

                // Selected Added Audio Track Controls (Trim, Volume, Fade In/Out, Noise Reduction)
                if (selectedAudio != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = panelSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "المسار المحدد: ${selectedAudio.title}",
                                    color = accentGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    onMutateProject("حذف مسار الصوت") { p ->
                                        p.copy(audioTracks = p.audioTracks.filterNot { it.id == selectedAudio.id })
                                    }
                                    onSelectAudioId(null)
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف الصوت", tint = Color(0xFFEF4444))
                                }
                            }
                            GradingSlider("مستوى الصوت (${(selectedAudio.volume * 100).toInt()}%)", selectedAudio.volume, 0f..1.5f) { v ->
                                onMutateProject("تعديل مستوى الموسيقى") { p ->
                                    p.copy(audioTracks = p.audioTracks.map { if (it.id == selectedAudio.id) it.copy(volume = v) else it })
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ToolChip("قص أول 3 ث", selectedAudio.trimStartMs > 0L) {
                                    onMutateProject("قص بداية الموسيقى") { p ->
                                        p.copy(audioTracks = p.audioTracks.map {
                                            if (it.id == selectedAudio.id) {
                                                val nextStart = if (it.trimStartMs > 0L) 0L else 3_000L.coerceAtMost((it.trimEndMs - 1_000L).coerceAtLeast(0L))
                                                it.copy(trimStartMs = nextStart)
                                            } else it
                                        })
                                    }
                                }
                                ToolChip("تلاشي دخول", selectedAudio.fadeInMs > 0L) {
                                    onMutateProject("تلاشي دخول الموسيقى") { p ->
                                        p.copy(audioTracks = p.audioTracks.map {
                                            if (it.id == selectedAudio.id) it.copy(fadeInMs = if (it.fadeInMs > 0L) 0L else 2_000L) else it
                                        })
                                    }
                                }
                                ToolChip("تلاشي خروج", selectedAudio.fadeOutMs > 0L) {
                                    onMutateProject("تلاشي خروج الموسيقى") { p ->
                                        p.copy(audioTracks = p.audioTracks.map {
                                            if (it.id == selectedAudio.id) it.copy(fadeOutMs = if (it.fadeOutMs > 0L) 0L else 2_000L) else it
                                        })
                                    }
                                }
                                ToolChip("تقليل الضوضاء", selectedAudio.noiseReductionEnabled) {
                                    onMutateProject("تقليل ضوضاء المسار") { p ->
                                        p.copy(audioTracks = p.audioTracks.map {
                                            if (it.id == selectedAudio.id) it.copy(noiseReductionEnabled = !it.noiseReductionEnabled) else it
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. READY SHORTS & VIDEO TEMPLATES
            MontageEditorToolTab.TEMPLATES -> {
                Text("طبّق قالباً احترافياً بلمسة واحدة", color = accentGold, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                StudioTemplatePreset.entries.forEach { preset ->
                    Surface(
                        onClick = {
                            onMutateProject("تطبيق قالب ${preset.titleArabic}") { p ->
                                val headlineOverlay = TimelineTextOverlay(
                                    text = preset.sampleHeadline,
                                    startMs = 0L,
                                    endMs = 4_500L.coerceAtMost(p.totalDurationMs),
                                    font = preset.font,
                                    xFraction = 0.5f,
                                    yFraction = 0.22f,
                                    enterAnimation = TextAnimationType.ZOOM_POP
                                )
                                p.copy(
                                    transform = p.transform.copy(aspectRatio = preset.aspectRatio),
                                    colorGrading = p.colorGrading.copy(filterKey = preset.filterKey, visualEffect = preset.effect),
                                    clips = p.clips.map { it.copy(transitionToNext = preset.transition) },
                                    textOverlays = p.textOverlays + headlineOverlay,
                                    showShortsSafeGuides = preset.aspectRatio == StudioAspectRatio.RATIO_9_16
                                )
                            }
                            onStatusMessage("تم تطبيق ${preset.titleArabic}")
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = panelSurface,
                        border = BorderStroke(0.9.dp, Color(0xFF2B304D)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 62.dp)
                            .testTag("montage_apply_template_${preset.key}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(preset.titleArabic, color = accentGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(preset.subtitleArabic, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolChip(
    label: String,
    selected: Boolean,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Color(0xFFEC4899).copy(alpha = 0.28f) else Color(0xFF171B2E),
        border = BorderStroke(1.dp, if (selected) Color(0xFFEC4899) else Color(0xFF2B304D)),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (selected) Color.White else Color(0xFFCBD5E1),
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ColorSwatchRow(
    selectedHex: Long,
    onSelect: (Long) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        STUDIO_SWATCHES.forEach { hex ->
            val selected = hex == selectedHex
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (selected) 34.dp else 28.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(if (selected) 2.5.dp else 1.dp, if (selected) Color(0xFFEC4899) else Color.White.copy(alpha = 0.4f), CircleShape)
                )
            }
        }
    }
}

@Composable
private fun GradingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Text(text = label, color = Color(0xFFCBD5E1), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFEC4899),
                activeTrackColor = Color(0xFF7C3AED),
                inactiveTrackColor = Color(0xFF2B304D)
            )
        )
    }
}
