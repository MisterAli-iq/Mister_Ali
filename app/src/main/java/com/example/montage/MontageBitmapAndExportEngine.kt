package com.example.montage

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.R
import com.example.addons.AddonIsolationRuntime
import com.example.addons.AppAddonId
import com.example.addons.MediaProcessingEngine
import com.example.addons.MediaProcessingResult
import com.example.addons.MediaSourceOrigin
import com.example.addons.MediaTargetItem
import com.example.addons.activities.MontageStudioAddonActivity
import com.example.data.DownloadFolderManager
import com.example.data.local.LocalMediaScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.sqrt

object MontageBitmapAndExportEngine {

    const val ACTION_OPEN_MONTAGE_STUDIO = "com.example.action.OPEN_MONTAGE_STUDIO"
    const val EXTRA_OPEN_MONTAGE_STUDIO = "extra_open_montage_studio"

    /**
     * Requests the Android launcher to pin a Home Screen Shortcut directly to the Pro Montage Studio.
     */
    fun pinMontageStudioShortcut(context: Context): Pair<Boolean, String> {
        return runCatching {
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
                return false to "المشغّل الحالي لا يدعم إضافة الاختصارات التلقائية إلى الشاشة الرئيسية"
            }
            val launchIntent = Intent(context, MontageStudioAddonActivity::class.java).apply {
                action = ACTION_OPEN_MONTAGE_STUDIO
                putExtra(EXTRA_OPEN_MONTAGE_STUDIO, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val shortcut = ShortcutInfoCompat.Builder(context, "shortcut_pro_montage_studio")
                .setShortLabel("استوديو المونتاج")
                .setLongLabel("استوديو التصميم والمونتاج الاحترافي")
                .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                .setIntent(launchIntent)
                .build()
            val requested = ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
            if (requested) {
                true to "تم إرسال طلب إضافة اختصار استوديو المونتاج إلى الشاشة الرئيسية"
            } else {
                false to "تعذر إضافة الاختصار إلى الشاشة الرئيسية"
            }
        }.getOrElse {
            false to "تعذر إنشاء الاختصار: ${it.localizedMessage.orEmpty()}"
        }
    }

    /**
     * Real on-device background removal via border-color sampling and smooth alpha feathering.
     */
    fun removeImageBackground(source: Bitmap, threshold: Int = 54): Bitmap {
        val w = source.width.coerceAtMost(960)
        val h = source.height.coerceAtMost(960)
        val scaled = if (source.width != w || source.height != h) {
            Bitmap.createScaledBitmap(source, w, h, true)
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)

        // Sample average color of the 4 corners as the dominant background reference
        val cornerIndices = listOf(0, w - 1, (h - 1) * w, h * w - 1)
        var rSum = 0
        var gSum = 0
        var bSum = 0
        cornerIndices.forEach { idx ->
            val c = pixels[idx]
            rSum += AndroidColor.red(c)
            gSum += AndroidColor.green(c)
            bSum += AndroidColor.blue(c)
        }
        val bgR = rSum / 4
        val bgG = gSum / 4
        val bgB = bSum / 4
        val softEdge = threshold + 28

        for (i in pixels.indices) {
            val c = pixels[i]
            val dr = AndroidColor.red(c) - bgR
            val dg = AndroidColor.green(c) - bgG
            val db = AndroidColor.blue(c) - bgB
            val dist = sqrt((dr * dr + dg * dg + db * db).toDouble()).toInt()
            if (dist < threshold) {
                pixels[i] = AndroidColor.TRANSPARENT
            } else if (dist < softEdge) {
                val alpha = (((dist - threshold).toFloat() / (softEdge - threshold)) * 255f).toInt().coerceIn(0, 255)
                pixels[i] = AndroidColor.argb(alpha, AndroidColor.red(c), AndroidColor.green(c), AndroidColor.blue(c))
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== source) scaled.recycle()
        return out
    }

    /**
     * Loads a Bitmap safely from a content URI, file path, or video frame fallback.
     */
    fun loadBitmapSafely(context: Context, uriOrPath: String, fallbackVideoPath: String = ""): Bitmap? {
        if (uriOrPath.isNotBlank()) {
            val fromUri = runCatching {
                if (DownloadFolderManager.isContentUri(uriOrPath)) {
                    context.contentResolver.openInputStream(Uri.parse(uriOrPath))?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                } else {
                    val f = File(uriOrPath.removePrefix("file://"))
                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                }
            }.getOrNull()
            if (fromUri != null) return fromUri
        }
        if (fallbackVideoPath.isNotBlank()) {
            return extractVideoFrame(context, fallbackVideoPath, 1_000_000L)
        }
        return null
    }

    fun extractVideoFrame(context: Context, uriOrPath: String, timeUs: Long = 1_000_000L): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            if (DownloadFolderManager.isContentUri(uriOrPath)) {
                retriever.setDataSource(context, Uri.parse(uriOrPath))
            } else {
                val f = File(uriOrPath.removePrefix("file://"))
                if (f.exists()) retriever.setDataSource(f.absolutePath) else return null
            }
            retriever.getFrameAtTime(timeUs.coerceAtLeast(0L), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun loadArabicTypeface(context: Context, font: MontageArabicFont): Typeface {
        val resId = font.fontResId ?: return Typeface.DEFAULT_BOLD
        return runCatching {
            ResourcesCompat.getFont(context, resId) ?: Typeface.DEFAULT_BOLD
        }.getOrDefault(Typeface.DEFAULT_BOLD)
    }

    /**
     * Renders the Cover / Thumbnail Designer state into a high-resolution PNG file.
     */
    suspend fun renderCoverImageToFile(
        context: Context,
        cover: CoverDesignState,
        fallbackVideoPath: String = ""
    ): Result<File> = withContext(AddonIsolationRuntime.dispatcherFor(AppAddonId.PRO_MONTAGE_STUDIO)) {
        runCatching {
            val (width, height) = when (cover.aspectRatio) {
                StudioAspectRatio.RATIO_9_16 -> 1080 to 1920
                StudioAspectRatio.RATIO_1_1 -> 1080 to 1080
                StudioAspectRatio.RATIO_4_5 -> 1080 to 1350
                else -> 1280 to 720
            }
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            // 1. Template gradient background
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    cover.template.bgTopHex.toInt(),
                    cover.template.bgBottomHex.toInt(),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

            // 2. Optional image or video frame with optional background removal
            val rawPhoto = loadBitmapSafely(
                context = context,
                uriOrPath = cover.localImagePath.ifBlank { cover.imageUriString },
                fallbackVideoPath = fallbackVideoPath
            )
            if (rawPhoto != null) {
                val processed = if (cover.removeImageBackground) {
                    removeImageBackground(rawPhoto)
                } else {
                    rawPhoto
                }
                val dstRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
                canvas.drawBitmap(processed, null, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                if (processed !== rawPhoto) processed.recycle()
                rawPhoto.recycle()

                // Scrim for crisp Arabic headline readability
                val scrimPaint = Paint().apply {
                    shader = LinearGradient(
                        0f, height * 0.35f, 0f, height.toFloat(),
                        AndroidColor.TRANSPARENT,
                        0xD9050812.toInt(),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, height * 0.35f, width.toFloat(), height.toFloat(), scrimPaint)
            }

            // 3. Accent badge pill
            val typeface = MontageFontManager.resolveAndroidTypeface(context, cover.font, cover.customFontPath)
            if (cover.template.badgeText.isNotBlank()) {
                val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cover.template.accentHex.toInt()
                }
                val badgeRect = RectF(width - 260f, 44f, width - 44f, 114f)
                canvas.drawRoundRect(badgeRect, 35f, 35f, badgePaint)
                val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.WHITE
                    textSize = 36f
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(cover.template.badgeText, badgeRect.centerX(), badgeRect.centerY() + 12f, badgeTextPaint)
            }

            // 4. Sticker Emoji
            if (cover.stickerEmoji.isNotBlank()) {
                val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 110f
                    textAlign = Paint.Align.LEFT
                }
                canvas.drawText(cover.stickerEmoji, 56f, 150f, stickerPaint)
            }

            // 5. Headline & Subtitle with stroke + shadow
            if (cover.headlineText.isNotBlank()) {
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.BLACK
                    style = Paint.Style.STROKE
                    strokeWidth = 12f
                    textSize = if (height > width) 86f else 78f
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                }
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cover.headlineColorHex.toInt()
                    textSize = strokePaint.textSize
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                    setShadowLayer(10f, 0f, 4f, 0xCC000000.toInt())
                }
                val yPos = height * 0.78f
                canvas.drawText(cover.headlineText.trim(), width / 2f, yPos, strokePaint)
                canvas.drawText(cover.headlineText.trim(), width / 2f, yPos, fillPaint)
            }

            if (cover.subtitleText.isNotBlank()) {
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cover.template.accentHex.toInt()
                    textSize = 44f
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(cover.subtitleText.trim(), width / 2f, height * 0.89f, subPaint)
            }

            val coversDir = File(context.filesDir, "MontageCovers").apply { if (!exists()) mkdirs() }
            val outFile = File(coversDir, "cover_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bmp.recycle()
            outFile
        }
    }

    /**
     * Full Pro Montage Export (720p / 1080p / 4K, custom FPS, Zero Watermark, Video or Audio-only,
     * saves to Downloads + optionally Gallery via Scoped MediaStore).
     */
    @OptIn(UnstableApi::class)
    suspend fun exportMontageProject(
        context: Context,
        project: MontageProject,
        audioOnly: Boolean,
        saveToGallery: Boolean,
        onProgress: (Int) -> Unit
    ): MediaProcessingResult = withContext(AddonIsolationRuntime.dispatcherFor(AppAddonId.PRO_MONTAGE_STUDIO)) {
        val primaryClip = project.clips.firstOrNull()
            ?: return@withContext MediaProcessingResult(
                success = false,
                errorMessage = "يرجى إضافة فيديو واحد على الأقل قبل التصدير"
            )

        val targetItem = MediaTargetItem(
            id = primaryClip.id,
            title = project.title,
            uriString = primaryClip.uriString,
            localFilePath = primaryClip.localFilePath,
            mediaType = "VIDEO",
            durationMs = primaryClip.sourceDurationMs,
            durationFormatted = MediaProcessingEngine.formatDurationMs(primaryClip.sourceDurationMs),
            fileSizeBytes = 0L,
            fileSizeFormatted = "",
            channelName = "استوديو المونتاج",
            folderName = "Montage",
            thumbnailPath = primaryClip.thumbnailPath,
            thumbnailUrl = "",
            youtubeVideoId = primaryClip.youtubeVideoId,
            sourceOrigin = MediaSourceOrigin.LOCAL_FILES,
            dateModifiedMs = System.currentTimeMillis()
        )

        // Audio-Only Export (MP3 / M4A)
        if (audioOnly) {
            val audioResult = MediaProcessingEngine.extractOrTrimAudio(
                context = context,
                item = targetItem,
                startMs = primaryClip.trimStartMs,
                endMs = primaryClip.trimEndMs,
                outputTitle = "${project.title} (صوت)",
                preferMp3Extension = true,
                onProgress = onProgress
            )
            if (audioResult.success && saveToGallery) {
                copyFileToMediaStoreGallery(
                    context = context,
                    file = File(audioResult.outputFilePath),
                    displayName = "${sanitizeFileName(project.title)}.m4a",
                    isAudio = true
                )
            }
            return@withContext audioResult
        }

        onProgress(5)
        val sourceUri = resolvePlayableUri(primaryClip.localFilePath, primaryClip.uriString)
            ?: return@withContext MediaProcessingResult(
                success = false,
                errorMessage = "مصدر الفيديو غير متاح على الجهاز بعد — تأكد من اكتمال تنزيله"
            )

        val outDir = File(context.filesDir, "Video").apply { if (!exists()) mkdirs() }
        val cleanName = sanitizeFileName(project.title.ifBlank { "مونتاج" })
        val outFile = File(outDir, "${cleanName}_${System.currentTimeMillis()}.mp4")

        val transformerError = runProTransformerExport(
            context = context,
            sourceUri = sourceUri,
            outFile = outFile,
            project = project,
            primaryClip = primaryClip,
            onProgress = onProgress
        )

        if (transformerError != null || !outFile.exists() || outFile.length() <= 0L) {
            runCatching { outFile.delete() }
            // Lossless fast trim fallback so export succeeds reliably across all Android devices/emulators
            val fallback = MediaProcessingEngine.trimVideoFast(
                context = context,
                item = targetItem,
                startMs = primaryClip.trimStartMs,
                endMs = primaryClip.trimEndMs,
                muteAudio = project.muteOriginalVideo || primaryClip.isMuted,
                outputTitle = cleanName,
                onProgress = onProgress
            )
            if (!fallback.success) {
                return@withContext MediaProcessingResult(
                    success = false,
                    errorMessage = transformerError ?: fallback.errorMessage
                )
            }
            if (saveToGallery) {
                copyFileToMediaStoreGallery(
                    context = context,
                    file = File(fallback.outputFilePath),
                    displayName = "${cleanName}.mp4",
                    isAudio = false
                )
            }
            return@withContext fallback.copy(
                thumbnailPath = project.coverDesign.renderedCoverPath.ifBlank { fallback.thumbnailPath }
            )
        }

        if (saveToGallery) {
            copyFileToMediaStoreGallery(
                context = context,
                file = outFile,
                displayName = "${cleanName}.mp4",
                isAudio = false
            )
        }

        val sizeBytes = outFile.length()
        val finalDuration = MediaProcessingEngine.formatDurationMs(project.totalDurationMs)
        onProgress(100)
        MediaProcessingResult(
            success = true,
            outputFilePath = outFile.absolutePath,
            outputTitle = cleanName,
            outputMediaType = "VIDEO",
            durationFormatted = finalDuration,
            fileSizeFormatted = LocalMediaScanner.formatFileSize(sizeBytes),
            fileSizeBytes = sizeBytes,
            thumbnailPath = project.coverDesign.renderedCoverPath.ifBlank { primaryClip.thumbnailPath }
        )
    }

    @OptIn(UnstableApi::class)
    private suspend fun runProTransformerExport(
        context: Context,
        sourceUri: Uri,
        outFile: File,
        project: MontageProject,
        primaryClip: TimelineVideoClip,
        onProgress: (Int) -> Unit
    ): String? = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val mediaItemBuilder = MediaItem.Builder().setUri(sourceUri)
            if (primaryClip.trimStartMs > 0L || primaryClip.trimEndMs > primaryClip.trimStartMs) {
                val clipBuilder = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(primaryClip.trimStartMs.coerceAtLeast(0L))
                if (primaryClip.trimEndMs > primaryClip.trimStartMs) {
                    clipBuilder.setEndPositionMs(primaryClip.trimEndMs)
                }
                mediaItemBuilder.setClippingConfiguration(clipBuilder.build())
            }

            val videoEffects = ArrayList<Effect>()
            val audioProcessors = ArrayList<androidx.media3.common.audio.AudioProcessor>()

            // 1. Resolution & Aspect Ratio (720p / 1080p / 4K + 9:16, 16:9, 1:1, 4:5)
            val aspectRatio = project.transform.aspectRatio.ratio
            val presentation = if (aspectRatio != null) {
                Presentation.createForAspectRatio(
                    aspectRatio,
                    if (project.transform.backgroundStyle == CanvasBackgroundStyle.FILL_SCREEN) {
                        Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                    } else {
                        Presentation.LAYOUT_SCALE_TO_FIT
                    }
                )
            } else {
                Presentation.createForHeight(project.exportQuality.targetHeightPx)
            }
            videoEffects.add(presentation)

            // 2. Rotation, Flip H/V & Crop Zoom
            val scaleX = (if (project.transform.flipHorizontal) -1f else 1f) * project.transform.cropZoom.coerceIn(1f, 2.5f)
            val scaleY = (if (project.transform.flipVertical) -1f else 1f) * project.transform.cropZoom.coerceIn(1f, 2.5f)
            if (project.transform.rotationDegrees != 0 || project.transform.flipHorizontal || project.transform.flipVertical || project.transform.cropZoom > 1.02f) {
                videoEffects.add(
                    ScaleAndRotateTransformation.Builder()
                        .setRotationDegrees(project.transform.rotationDegrees.toFloat())
                        .setScale(scaleX, scaleY)
                        .build()
                )
            }

            // 3. Filters & Color Grading (Brightness, Contrast, Saturation, Warmth)
            val cg = project.colorGrading
            when (cg.filterKey) {
                "noir_bw" -> videoEffects.add(RgbFilter.createGrayscaleFilter())
                "cinematic" -> {
                    videoEffects.add(Contrast(0.18f))
                    videoEffects.add(RgbAdjustment.Builder().setRedScale(0.95f).setBlueScale(1.12f).build())
                }
                "warm_gold" -> videoEffects.add(RgbAdjustment.Builder().setRedScale(1.16f).setBlueScale(0.86f).build())
                "cool_teal" -> videoEffects.add(RgbAdjustment.Builder().setRedScale(0.86f).setBlueScale(1.18f).build())
                "vintage" -> {
                    videoEffects.add(RgbAdjustment.Builder().setRedScale(1.12f).setBlueScale(0.78f).build())
                    videoEffects.add(Contrast(-0.08f))
                }
                "vivid_pop" -> {
                    videoEffects.add(HslAdjustment.Builder().adjustSaturation(38f).build())
                    videoEffects.add(Contrast(0.14f))
                }
            }
            if (abs(cg.contrast) > 0.02f) {
                videoEffects.add(Contrast(cg.contrast.coerceIn(-0.6f, 0.8f)))
            }
            if (abs(cg.brightness) > 0.02f || abs(cg.warmth) > 0.02f) {
                val base = (1f + cg.brightness).coerceIn(0.55f, 1.5f)
                val r = (base + cg.warmth * 0.25f).coerceIn(0.5f, 1.6f)
                val b = (base - cg.warmth * 0.25f).coerceIn(0.5f, 1.6f)
                videoEffects.add(RgbAdjustment.Builder().setRedScale(r).setGreenScale(base).setBlueScale(b).build())
            }
            if (abs(cg.saturation) > 0.02f) {
                videoEffects.add(HslAdjustment.Builder().adjustSaturation((cg.saturation * 100f).coerceIn(-100f, 100f)).build())
            }

            // 4. Playback Speed (0.25x .. 4.0x)
            val muted = project.muteOriginalVideo || primaryClip.isMuted
            if (abs(primaryClip.speed - 1.0f) > 0.02f) {
                val sp = primaryClip.speed.coerceIn(0.25f, 4.0f)
                videoEffects.add(SpeedChangeEffect(sp))
                if (!muted) {
                    audioProcessors.add(SonicAudioProcessor().apply {
                        setSpeed(sp)
                        setPitch(1.0f)
                    })
                }
            }

            // 5. Burn-in Text Overlays, Captions, Stickers & Drawing (Zero Watermark!)
            if (project.textOverlays.isNotEmpty() || project.visualOverlays.isNotEmpty() || project.drawingStrokes.isNotEmpty()) {
                val overlayBmp = renderCompositeOverlayBitmap(context, project)
                val settings = StaticOverlaySettings.Builder()
                    .setBackgroundFrameAnchor(0f, 0f)
                    .setScale(1f, 1f)
                    .build()
                videoEffects.add(
                    OverlayEffect(listOf(BitmapOverlay.createStaticBitmapOverlay(overlayBmp, settings)))
                )
            }

            val editedItem = EditedMediaItem.Builder(mediaItemBuilder.build())
                .setRemoveAudio(muted)
                .setEffects(Effects(audioProcessors, videoEffects))
                .build()

            val handler = Handler(Looper.getMainLooper())
            val progressHolder = ProgressHolder()
            var finished = false

            val transformer = Transformer.Builder(context)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        if (!finished) {
                            finished = true
                            handler.removeCallbacksAndMessages(null)
                            onProgress(100)
                            if (cont.isActive) cont.resume(null)
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        if (!finished) {
                            finished = true
                            handler.removeCallbacksAndMessages(null)
                            if (cont.isActive) cont.resume(exportException.localizedMessage ?: "تعذر تصدير المشروع")
                        }
                    }
                })
                .build()

            val poll = object : Runnable {
                override fun run() {
                    if (finished) return
                    val state = transformer.getProgress(progressHolder)
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED && progressHolder.progress in 0..100) {
                        onProgress(progressHolder.progress.coerceIn(2, 98))
                    }
                    handler.postDelayed(this, 180L)
                }
            }

            runCatching {
                transformer.start(editedItem, outFile.absolutePath)
                handler.postDelayed(poll, 160L)
            }.onFailure { err ->
                if (!finished) {
                    finished = true
                    handler.removeCallbacksAndMessages(null)
                    if (cont.isActive) cont.resume(err.localizedMessage ?: "تعذر بدء التصدير")
                }
            }

            cont.invokeOnCancellation {
                finished = true
                handler.removeCallbacksAndMessages(null)
                runCatching { transformer.cancel() }
            }
        }
    }

    private fun renderCompositeOverlayBitmap(context: Context, project: MontageProject): Bitmap {
        val w = 1080
        val h = if (project.transform.aspectRatio == StudioAspectRatio.RATIO_9_16) 1920 else 1080
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Draw freehand strokes
        project.drawingStrokes.forEach { stroke ->
            if (stroke.points.size >= 2) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = stroke.colorHex.toInt()
                    strokeWidth = stroke.strokeWidthDp * 3f
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                }
                for (i in 0 until stroke.points.lastIndex) {
                    val a = stroke.points[i]
                    val b = stroke.points[i + 1]
                    canvas.drawLine(a.first * w, a.second * h, b.first * w, b.second * h, p)
                }
            }
        }

        // Draw stickers/shapes/arrows
        project.visualOverlays.forEach { vis ->
            val cx = vis.xFraction * w
            val cy = vis.yFraction * h
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 92f * vis.scale
                alpha = (vis.opacity * 255f).toInt().coerceIn(0, 255)
                textAlign = Paint.Align.CENTER
            }
            if (vis.stickerEmoji.isNotBlank()) {
                canvas.drawText(vis.stickerEmoji, cx, cy, p)
            }
        }

        // Draw Arabic text overlays using bundled, downloaded, or device-imported fonts
        project.textOverlays.forEach { txt ->
            if (txt.text.isBlank()) return@forEach
            val tf = MontageFontManager.resolveAndroidTypeface(context, txt.font, txt.customFontPath)
            val cx = txt.xFraction * w
            val cy = txt.yFraction * h
            val sizePx = (txt.fontSizeSp * 2.6f).coerceIn(32f, 130f)

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = txt.textColorHex.toInt()
                textSize = sizePx
                typeface = tf
                textAlign = when (txt.alignment) {
                    TextAlignmentMode.LEFT -> Paint.Align.LEFT
                    TextAlignmentMode.RIGHT -> Paint.Align.RIGHT
                    TextAlignmentMode.CENTER -> Paint.Align.CENTER
                }
                if (txt.hasShadow) {
                    setShadowLayer(8f, 0f, 4f, 0xCC000000.toInt())
                }
            }
            val bounds = Rect()
            fillPaint.getTextBounds(txt.text, 0, txt.text.length, bounds)

            if (txt.hasBackgroundBox) {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = txt.backgroundColorHex.toInt()
                }
                val padX = 28f
                val padY = 18f
                val rect = RectF(
                    cx - bounds.width() / 2f - padX,
                    cy - bounds.height() - padY,
                    cx + bounds.width() / 2f + padX,
                    cy + padY
                )
                canvas.drawRoundRect(rect, 20f, 20f, bgPaint)
            }
            if (txt.hasStroke) {
                val strokePaint = Paint(fillPaint).apply {
                    color = txt.strokeColorHex.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 7f
                }
                canvas.drawText(txt.text, cx, cy, strokePaint)
            }
            canvas.drawText(txt.text, cx, cy, fillPaint)
        }
        return bmp
    }

    /**
     * Play Policy compliant Scoped MediaStore copy so exported videos/audio appear in the Device Gallery & Downloads.
     */
    fun copyFileToMediaStoreGallery(
        context: Context,
        file: File,
        displayName: String,
        isAudio: Boolean
    ): Uri? {
        if (!file.exists()) return null
        return runCatching {
            val resolver = context.contentResolver
            val collection = if (isAudio) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, if (isAudio) "audio/mp4" else "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        if (isAudio) Environment.DIRECTORY_MUSIC + "/MrTubiMontage"
                        else Environment.DIRECTORY_MOVIES + "/MrTubiMontage"
                    )
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(collection, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.getOrNull()
    }

    fun shareExportedFile(context: Context, filePath: String, title: String, isAudio: Boolean): Boolean {
        return runCatching {
            val file = File(filePath.removePrefix("file://"))
            if (!file.exists()) return false
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = if (isAudio) "audio/*" else "video/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "مشاركة مشروع المونتاج").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun playSoundEffectPreview(sfx: StudioSoundEffect) {
        runCatching {
            val toneType = when (sfx) {
                StudioSoundEffect.WHOOSH -> ToneGenerator.TONE_PROP_PROMPT
                StudioSoundEffect.POP -> ToneGenerator.TONE_PROP_ACK
                StudioSoundEffect.BELL -> ToneGenerator.TONE_PROP_BEEP2
                StudioSoundEffect.CINEMA_BOOM -> ToneGenerator.TONE_CDMA_ABBR_ALERT
                StudioSoundEffect.APPLAUSE -> ToneGenerator.TONE_PROP_BEEP
            }
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
            tone.startTone(toneType, sfx.durationMs.toInt().coerceIn(250, 900))
            Handler(Looper.getMainLooper()).postDelayed({ runCatching { tone.release() } }, 1100L)
        }
    }

    private fun resolvePlayableUri(localFilePath: String, uriString: String): Uri? {
        val raw = localFilePath.trim().ifBlank { uriString.trim() }
        if (raw.isBlank()) return null
        if (DownloadFolderManager.isContentUri(raw)) return Uri.parse(raw)
        val file = File(raw.removePrefix("file://"))
        return if (file.exists()) Uri.fromFile(file) else null
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF\\s_-]"), "").trim()
        return cleaned.ifBlank { "montage_project" }.take(48)
    }
}

/**
 * Lightweight on-device voiceover recorder for the Montage Audio Track.
 */
class MontageVoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L

    fun startRecording(): File? {
        stopRecording()
        return runCatching {
            val dir = File(context.filesDir, "MontageVoiceovers").apply { if (!exists()) mkdirs() }
            val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(128_000)
            mr.setAudioSamplingRate(44_100)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            currentFile = file
            startedAtMs = System.currentTimeMillis()
            file
        }.getOrNull()
    }

    fun stopRecording(): Pair<File, Long>? {
        val mr = recorder ?: return null
        val file = currentFile
        val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1_000L)
        recorder = null
        currentFile = null
        runCatching { mr.stop() }
        runCatching { mr.release() }
        return if (file != null && file.exists() && file.length() > 0L) {
            file to elapsed
        } else {
            null
        }
    }
}
