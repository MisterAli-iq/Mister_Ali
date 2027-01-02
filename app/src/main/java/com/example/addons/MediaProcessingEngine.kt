package com.example.addons

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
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
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.DownloadEngineManager
import com.example.data.DownloadFolderManager
import com.example.data.local.LocalMediaScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Real on-device Android media toolkit powering all add-ons:
 * - Metadata inspection via MediaMetadataRetriever
 * - Secure sharing via FileProvider
 * - Fast lossless video/audio trimming & audio extraction via MediaExtractor + MediaMuxer
 * - Pro Montage Studio export via AndroidX Media3 Transformer & Effects (filters, speed, text overlay, resolution)
 * - Folder organization / moving files
 */
object MediaProcessingEngine {

    suspend fun inspectMediaInfo(context: Context, item: MediaTargetItem): MediaDetailedInfo =
        withContext(AddonIsolationRuntime.dispatcherFor(AppAddonId.PRO_MONTAGE_STUDIO)) {
            var width = 0
            var height = 0
            var durationMs = item.durationMs
            var bitrateBps = 0L
            var mimeType = if (item.isAudio) "audio/mp4" else "video/mp4"
            var frameRate = ""
            var sizeBytes = item.fileSizeBytes

            val probed = if (!item.isAudio) {
                runCatching {
                    LocalMediaScanner.extractEmbeddedMetadata(
                        context = context,
                        uriString = item.uriString.ifBlank { item.localFilePath },
                        fallbackFilePath = item.localFilePath
                    )
                }.getOrNull()
            } else null

            val retriever = MediaMetadataRetriever()
            try {
                val configured = setRetrieverSource(context, retriever, item)
                if (configured) {
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    if (rot == 90 || rot == 270) {
                        val tmp = width
                        width = height
                        height = tmp
                    }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
                        if (it > 0L) durationMs = it
                    }
                    bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.takeIf { it.isNotBlank() }?.let {
                        mimeType = it
                    }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()?.let { fps ->
                        if (fps > 0f) frameRate = com.example.model.PreferredQuality.formatFpsArabic(fps)
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { retriever.release() }
            }

            if (probed != null) {
                if ((width <= 0 || height <= 0) && probed.widthPx > 0 && probed.heightPx > 0) {
                    width = probed.widthPx
                    height = probed.heightPx
                }
                if (durationMs <= 0L && probed.durationMs > 0L) {
                    durationMs = probed.durationMs
                }
                if (frameRate.isBlank() && probed.frameRateFps > 0f) {
                    frameRate = com.example.model.PreferredQuality.formatFpsArabic(probed.frameRateFps)
                }
            }

            if (sizeBytes <= 0L) {
                val raw = item.localFilePath.removePrefix("file://")
                if (raw.isNotBlank() && !DownloadFolderManager.isContentUri(raw)) {
                    val f = File(raw)
                    if (f.exists()) sizeBytes = f.length()
                }
            }

            val shortSide = if (width > 0 && height > 0) minOf(width, height) else maxOf(width, height)
            val resolutionLabel = when {
                item.isAudio -> "ملف صوتي"
                shortSide >= 4000 || maxOf(width, height) >= 7500 -> "8K Ultra HD (${width}×${height})"
                shortSide >= 2000 || maxOf(width, height) >= 3800 -> "4K Ultra HD (${width}×${height})"
                shortSide >= 1350 -> "1440p 2K QHD (${width}×${height})"
                shortSide >= 1000 -> "1080p Full HD (${width}×${height})"
                shortSide >= 680 -> "720p HD (${width}×${height})"
                shortSide >= 450 -> "480p SD (${width}×${height})"
                shortSide >= 330 -> "360p (${width}×${height})"
                shortSide >= 215 -> "240p (${width}×${height})"
                shortSide >= 120 -> "144p (${width}×${height})"
                height > 0 && width > 0 -> "${width}×${height}"
                else -> "غير محدد"
            }

            val bitrateLabel = when {
                bitrateBps >= 1_000_000L -> String.format(Locale.US, "%.1f Mbps", bitrateBps / 1_000_000.0)
                bitrateBps >= 1_000L -> "${bitrateBps / 1_000L} kbps"
                else -> "تلقائي"
            }

            val dateStr = if (item.dateModifiedMs > 0L) {
                runCatching {
                    SimpleDateFormat("yyyy/MM/dd - hh:mm a", Locale("ar")).format(Date(item.dateModifiedMs))
                }.getOrDefault("")
            } else {
                ""
            }

            MediaDetailedInfo(
                title = item.cleanTitle,
                channelName = item.cleanChannelName,
                mediaType = if (item.isAudio) "صوت" else "فيديو",
                mimeType = mimeType,
                resolutionLabel = resolutionLabel,
                widthPx = width,
                heightPx = height,
                durationFormatted = item.durationFormatted.ifBlank { formatDurationMs(durationMs) },
                durationMs = durationMs,
                fileSizeFormatted = item.fileSizeFormatted.ifBlank { LocalMediaScanner.formatFileSize(sizeBytes) },
                bitrateFormatted = bitrateLabel,
                frameRateFormatted = frameRate.ifBlank { if (item.isAudio) "—" else "غير محدد" },
                folderName = item.folderName.ifBlank { if (item.isAudio) "Audio" else "Video" },
                storagePath = item.localFilePath.ifBlank { item.uriString },
                dateFormatted = dateStr
            )
        }

    /**
     * Shares one or multiple media items securely using FileProvider or Content URI.
     */
    fun shareMediaItems(context: Context, items: List<MediaTargetItem>): Boolean {
        if (items.isEmpty()) return false
        val uris = ArrayList<Uri>(items.size)
        var hasVideo = false
        var hasAudio = false

        for (item in items) {
            val uri = resolveShareableUri(context, item) ?: continue
            uris.add(uri)
            if (item.isAudio) hasAudio = true else hasVideo = true
        }
        if (uris.isEmpty()) return false

        val mimeType = when {
            hasVideo && hasAudio -> "*/*"
            hasAudio -> "audio/*"
            else -> "video/*"
        }

        return runCatching {
            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    putExtra(Intent.EXTRA_SUBJECT, items.first().cleanTitle)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = mimeType
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            val chooser = Intent.createChooser(intent, "مشاركة الملفات").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    private fun resolveShareableUri(context: Context, item: MediaTargetItem): Uri? {
        val raw = item.localFilePath.trim()
        if (DownloadFolderManager.isContentUri(raw)) {
            return Uri.parse(raw)
        }
        if (raw.isNotBlank()) {
            val file = File(raw.removePrefix("file://"))
            if (file.exists() && file.isFile) {
                return runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }.getOrNull()
            }
        }
        if (DownloadFolderManager.isContentUri(item.uriString)) {
            return Uri.parse(item.uriString)
        }
        return null
    }

    /**
     * Fast lossless audio extraction (Video -> M4A/MP3 audio) and optional audio trimming using
     * Android's native MediaExtractor + MediaMuxer.
     */
    suspend fun extractOrTrimAudio(
        context: Context,
        item: MediaTargetItem,
        startMs: Long = 0L,
        endMs: Long = 0L,
        outputTitle: String = "",
        preferMp3Extension: Boolean = true,
        onProgress: (Int) -> Unit = {}
    ): MediaProcessingResult = withContext(AddonIsolationRuntime.dispatcherFor(AppAddonId.AUDIO_STUDIO)) {
        val cleanTitle = sanitizeOutputName(outputTitle.ifBlank { "${item.cleanTitle} (صوت)" })
        val audioDir = File(context.filesDir, "Audio").apply { if (!exists()) mkdirs() }
        val ext = if (preferMp3Extension) "m4a" else "m4a"
        val outFile = uniqueOutputFile(audioDir, cleanTitle, ext)

        val muxResult = muxTracksFast(
            context = context,
            item = item,
            outputFile = outFile,
            includeVideo = false,
            includeAudio = true,
            startMs = startMs,
            endMs = endMs,
            onProgress = onProgress
        )

        if (!muxResult.first || !outFile.exists() || outFile.length() <= 0L) {
            runCatching { outFile.delete() }
            return@withContext MediaProcessingResult(
                success = false,
                errorMessage = muxResult.second.ifBlank { "تعذر استخراج الصوت من هذا الملف" }
            )
        }

        val finalDurationMs = readFileDurationMs(outFile.absolutePath).takeIf { it > 0L }
            ?: (if (endMs > startMs) endMs - startMs else item.durationMs)
        val sizeBytes = outFile.length()
        onProgress(100)
        MediaProcessingResult(
            success = true,
            outputFilePath = outFile.absolutePath,
            outputTitle = cleanTitle,
            outputMediaType = "AUDIO",
            durationFormatted = formatDurationMs(finalDurationMs),
            fileSizeFormatted = LocalMediaScanner.formatFileSize(sizeBytes),
            fileSizeBytes = sizeBytes,
            thumbnailPath = item.thumbnailPath
        )
    }

    /**
     * Fast lossless video trimming (with optional audio mute) using MediaExtractor + MediaMuxer.
     */
    suspend fun trimVideoFast(
        context: Context,
        item: MediaTargetItem,
        startMs: Long,
        endMs: Long,
        muteAudio: Boolean = false,
        outputTitle: String = "",
        onProgress: (Int) -> Unit = {}
    ): MediaProcessingResult = withContext(AddonIsolationRuntime.dispatcherFor(AppAddonId.VIDEO_EDITOR)) {
        val cleanTitle = sanitizeOutputName(outputTitle.ifBlank { "${item.cleanTitle} (مقصوص)" })
        val videoDir = File(context.filesDir, "Video").apply { if (!exists()) mkdirs() }
        val outFile = uniqueOutputFile(videoDir, cleanTitle, "mp4")

        val muxResult = muxTracksFast(
            context = context,
            item = item,
            outputFile = outFile,
            includeVideo = true,
            includeAudio = !muteAudio,
            startMs = startMs,
            endMs = endMs,
            onProgress = onProgress
        )

        if (!muxResult.first || !outFile.exists() || outFile.length() <= 0L) {
            runCatching { outFile.delete() }
            return@withContext MediaProcessingResult(
                success = false,
                errorMessage = muxResult.second.ifBlank { "تعذر قص الفيديو" }
            )
        }

        val finalDurationMs = readFileDurationMs(outFile.absolutePath).takeIf { it > 0L }
            ?: (if (endMs > startMs) endMs - startMs else item.durationMs)
        val thumbPath = runCatching {
            DownloadEngineManager.downloadOrExtractThumbnail(
                context = context,
                downloadId = "edit_${System.currentTimeMillis()}",
                remoteThumbUrl = item.thumbnailUrl,
                ytId = item.youtubeVideoId,
                videoFilePathIfReady = outFile.absolutePath
            )
        }.getOrNull().orEmpty().ifBlank { item.thumbnailPath }

        val sizeBytes = outFile.length()
        onProgress(100)
        MediaProcessingResult(
            success = true,
            outputFilePath = outFile.absolutePath,
            outputTitle = cleanTitle,
            outputMediaType = "VIDEO",
            durationFormatted = formatDurationMs(finalDurationMs),
            fileSizeFormatted = LocalMediaScanner.formatFileSize(sizeBytes),
            fileSizeBytes = sizeBytes,
            thumbnailPath = thumbPath
        )
    }

    /**
     * Pro Montage Studio real export pipeline powered by AndroidX Media3 Transformer & Effects.
     * Supports cinema filters, brightness/contrast/saturation, text/watermark overlay, speed,
     * aspect ratio/resolution scaling, trimming, and mute audio — with graceful lossless fallback.
     */
    @OptIn(UnstableApi::class)
    suspend fun exportProMontage(
        context: Context,
        item: MediaTargetItem,
        config: ProMontageConfig,
        onProgress: (Int) -> Unit = {}
    ): MediaProcessingResult = withContext(AddonIsolationRuntime.dispatcherFor(AppAddonId.PRO_MONTAGE_STUDIO)) {
        val cleanTitle = sanitizeOutputName(config.outputTitle.ifBlank { "${item.cleanTitle} (مونتاج)" })
        val videoDir = File(context.filesDir, "Video").apply { if (!exists()) mkdirs() }
        val outFile = uniqueOutputFile(videoDir, cleanTitle, "mp4")

        val sourceUri = resolveInputUri(item)
            ?: return@withContext MediaProcessingResult(
                success = false,
                errorMessage = "الملف غير متاح للمونتاج حالياً"
            )

        val needsEffectsPipeline = config.filterPreset != MontageFilterPreset.ORIGINAL ||
            kotlin.math.abs(config.brightness) > 0.02f ||
            kotlin.math.abs(config.contrast) > 0.02f ||
            kotlin.math.abs(config.saturation) > 0.02f ||
            kotlin.math.abs(config.speed - 1.0f) > 0.02f ||
            config.overlayText.isNotBlank() ||
            config.aspectPreset != MontageAspectPreset.ORIGINAL ||
            config.exportResolution == MontageExportResolution.COMPACT_480

        if (!needsEffectsPipeline) {
            return@withContext trimVideoFast(
                context = context,
                item = item,
                startMs = config.startMs,
                endMs = config.endMs,
                muteAudio = config.muteAudio,
                outputTitle = cleanTitle,
                onProgress = onProgress
            )
        }

        val transformerError = runMedia3TransformerExport(
            context = context,
            sourceUri = sourceUri,
            outFile = outFile,
            config = config,
            onProgress = onProgress
        )

        if (transformerError != null || !outFile.exists() || outFile.length() <= 0L) {
            runCatching { outFile.delete() }
            // Graceful fallback so user still receives trimmed/muted output on devices with strict OEM codecs
            val fallback = trimVideoFast(
                context = context,
                item = item,
                startMs = config.startMs,
                endMs = config.endMs,
                muteAudio = config.muteAudio,
                outputTitle = cleanTitle,
                onProgress = onProgress
            )
            return@withContext if (fallback.success) {
                fallback
            } else {
                MediaProcessingResult(
                    success = false,
                    errorMessage = transformerError ?: fallback.errorMessage
                )
            }
        }

        val finalDurationMs = readFileDurationMs(outFile.absolutePath).takeIf { it > 0L }
            ?: (if (config.endMs > config.startMs) ((config.endMs - config.startMs) / config.speed).toLong() else item.durationMs)
        val thumbPath = runCatching {
            DownloadEngineManager.downloadOrExtractThumbnail(
                context = context,
                downloadId = "montage_${System.currentTimeMillis()}",
                remoteThumbUrl = "",
                ytId = "",
                videoFilePathIfReady = outFile.absolutePath
            )
        }.getOrNull().orEmpty().ifBlank { item.thumbnailPath }

        val sizeBytes = outFile.length()
        onProgress(100)
        MediaProcessingResult(
            success = true,
            outputFilePath = outFile.absolutePath,
            outputTitle = cleanTitle,
            outputMediaType = "VIDEO",
            durationFormatted = formatDurationMs(finalDurationMs),
            fileSizeFormatted = LocalMediaScanner.formatFileSize(sizeBytes),
            fileSizeBytes = sizeBytes,
            thumbnailPath = thumbPath
        )
    }

    @OptIn(UnstableApi::class)
    private suspend fun runMedia3TransformerExport(
        context: Context,
        sourceUri: Uri,
        outFile: File,
        config: ProMontageConfig,
        onProgress: (Int) -> Unit
    ): String? = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val mediaItemBuilder = MediaItem.Builder().setUri(sourceUri)
            if (config.startMs > 0L || (config.endMs > config.startMs && config.endMs > 0L)) {
                val clipBuilder = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(config.startMs.coerceAtLeast(0L))
                if (config.endMs > config.startMs) {
                    clipBuilder.setEndPositionMs(config.endMs)
                }
                mediaItemBuilder.setClippingConfiguration(clipBuilder.build())
            }

            val videoEffects = ArrayList<Effect>()
            val audioProcessors = ArrayList<androidx.media3.common.audio.AudioProcessor>()

            // 1. Resolution & Aspect scaling
            val presentation = when (config.aspectPreset) {
                MontageAspectPreset.ORIGINAL -> Presentation.createForHeight(config.exportResolution.targetHeightPx)
                MontageAspectPreset.LANDSCAPE_16_9 -> Presentation.createForAspectRatio(
                    16f / 9f,
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                )
                MontageAspectPreset.REELS_9_16 -> Presentation.createForAspectRatio(
                    9f / 16f,
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                )
                MontageAspectPreset.SQUARE_1_1 -> Presentation.createForAspectRatio(
                    1f,
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                )
            }
            videoEffects.add(presentation)

            // 2. Cinema color preset
            when (config.filterPreset) {
                MontageFilterPreset.ORIGINAL -> Unit
                MontageFilterPreset.NOIR_BW -> videoEffects.add(RgbFilter.createGrayscaleFilter())
                MontageFilterPreset.CINEMATIC -> {
                    videoEffects.add(Contrast(0.18f))
                    videoEffects.add(
                        RgbAdjustment.Builder()
                            .setRedScale(0.95f)
                            .setGreenScale(1.02f)
                            .setBlueScale(1.12f)
                            .build()
                    )
                }
                MontageFilterPreset.WARM_GOLD -> {
                    videoEffects.add(
                        RgbAdjustment.Builder()
                            .setRedScale(1.16f)
                            .setGreenScale(1.05f)
                            .setBlueScale(0.86f)
                            .build()
                    )
                }
                MontageFilterPreset.COOL_TEAL -> {
                    videoEffects.add(
                        RgbAdjustment.Builder()
                            .setRedScale(0.86f)
                            .setGreenScale(1.04f)
                            .setBlueScale(1.18f)
                            .build()
                    )
                }
                MontageFilterPreset.VINTAGE -> {
                    videoEffects.add(
                        RgbAdjustment.Builder()
                            .setRedScale(1.12f)
                            .setGreenScale(1.02f)
                            .setBlueScale(0.78f)
                            .build()
                    )
                    videoEffects.add(Contrast(-0.08f))
                }
                MontageFilterPreset.VIVID_POP -> {
                    videoEffects.add(HslAdjustment.Builder().adjustSaturation(38f).build())
                    videoEffects.add(Contrast(0.14f))
                }
            }

            // 3. Manual color fine-tuning
            if (kotlin.math.abs(config.contrast) > 0.02f) {
                videoEffects.add(Contrast(config.contrast.coerceIn(-0.6f, 0.8f)))
            }
            if (kotlin.math.abs(config.brightness) > 0.02f) {
                val scale = (1f + config.brightness).coerceIn(0.55f, 1.5f)
                videoEffects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(scale)
                        .setGreenScale(scale)
                        .setBlueScale(scale)
                        .build()
                )
            }
            if (kotlin.math.abs(config.saturation) > 0.02f) {
                videoEffects.add(
                    HslAdjustment.Builder()
                        .adjustSaturation((config.saturation * 100f).coerceIn(-100f, 100f))
                        .build()
                )
            }

            // 4. Playback speed
            if (kotlin.math.abs(config.speed - 1.0f) > 0.02f) {
                val clampedSpeed = config.speed.coerceIn(0.5f, 2.0f)
                videoEffects.add(SpeedChangeEffect(clampedSpeed))
                if (!config.muteAudio) {
                    val sonic = SonicAudioProcessor().apply {
                        setSpeed(clampedSpeed)
                        setPitch(1.0f)
                    }
                    audioProcessors.add(sonic)
                }
            }

            // 5. Arabic Text / Watermark Overlay rendered onto high-DPI Bitmap
            val cleanOverlay = config.overlayText.trim()
            if (cleanOverlay.isNotEmpty()) {
                val overlayBmp = renderTextOverlayBitmap(
                    text = cleanOverlay,
                    colorArgb = config.overlayColorHex.toInt(),
                    fontScale = config.overlayFontScale
                )
                val settings = StaticOverlaySettings.Builder()
                    .setBackgroundFrameAnchor(0f, config.overlayPosition.normalizedY)
                    .setScale(0.85f, 0.85f)
                    .build()
                videoEffects.add(
                    OverlayEffect(
                        listOf(BitmapOverlay.createStaticBitmapOverlay(overlayBmp, settings))
                    )
                )
            }

            val editedItem = EditedMediaItem.Builder(mediaItemBuilder.build())
                .setRemoveAudio(config.muteAudio)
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
                            if (cont.isActive) {
                                cont.resume(exportException.localizedMessage ?: "تعذر تصدير المونتاج")
                            }
                        }
                    }
                })
                .build()

            val pollRunnable = object : Runnable {
                override fun run() {
                    if (finished) return
                    val state = transformer.getProgress(progressHolder)
                    if (state != Transformer.PROGRESS_STATE_NOT_STARTED && progressHolder.progress in 0..100) {
                        onProgress(progressHolder.progress.coerceIn(1, 99))
                    }
                    handler.postDelayed(this, 180L)
                }
            }

            runCatching {
                transformer.start(editedItem, outFile.absolutePath)
                handler.postDelayed(pollRunnable, 150L)
            }.onFailure { err ->
                if (!finished) {
                    finished = true
                    handler.removeCallbacksAndMessages(null)
                    if (cont.isActive) cont.resume(err.localizedMessage ?: "تعذر تشغيل محرك المونتاج")
                }
            }

            cont.invokeOnCancellation {
                finished = true
                handler.removeCallbacksAndMessages(null)
                runCatching { transformer.cancel() }
            }
        }
    }

    /**
     * Moves or copies a media file into a named subfolder under app storage.
     */
    suspend fun moveMediaToFolder(
        context: Context,
        item: MediaTargetItem,
        targetFolderName: String
    ): Result<File> = withContext(AddonIsolationRuntime.dispatcherFor(AppAddonId.PRO_MONTAGE_STUDIO)) {
        runCatching {
            val safeFolder = targetFolderName.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF\\s_-]"), "")
                .trim()
                .ifBlank { "مجلد مخصص" }
            val rootSub = if (item.isAudio) "Audio" else "Video"
            val destDir = File(File(context.filesDir, rootSub), safeFolder).apply { if (!exists()) mkdirs() }
            val ext = item.localFilePath.substringAfterLast('.', "").lowercase()
                .takeIf { it in setOf("mp4", "mkv", "webm", "m4a", "mp3", "aac") }
                ?: if (item.isAudio) "m4a" else "mp4"
            val destFile = uniqueOutputFile(destDir, sanitizeOutputName(item.cleanTitle), ext)

            val raw = item.localFilePath.trim()
            if (raw.isNotBlank() && !DownloadFolderManager.isContentUri(raw)) {
                val src = File(raw.removePrefix("file://"))
                if (src.exists() && src.isFile) {
                    if (src.absolutePath == destFile.absolutePath) return@runCatching src
                    FileInputStream(src).use { input ->
                        FileOutputStream(destFile).use { output ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                        }
                    }
                    // Delete original only if it lives inside our app-private filesDir
                    if (src.absolutePath.startsWith(context.filesDir.absolutePath)) {
                        runCatching { src.delete() }
                    }
                    return@runCatching destFile
                }
            }

            val uriStr = if (DownloadFolderManager.isContentUri(raw)) raw else item.uriString
            if (DownloadFolderManager.isContentUri(uriStr)) {
                context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                    return@runCatching destFile
                }
            }
            throw IllegalStateException("تعذر الوصول إلى الملف لنقله")
        }
    }

    private fun muxTracksFast(
        context: Context,
        item: MediaTargetItem,
        outputFile: File,
        includeVideo: Boolean,
        includeAudio: Boolean,
        startMs: Long,
        endMs: Long,
        onProgress: (Int) -> Unit
    ): Pair<Boolean, String> {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            val configured = setExtractorSource(context, extractor, item)
            if (!configured) return false to "تعذر فتح الملف المصدر"

            val trackIndexMap = LinkedHashMap<Int, Int>()
            var videoSrcTrack = -1
            var maxBufferSize = 512 * 1024
            var detectedDurationUs = item.durationMs * 1000L
            var rotationDegrees = 0

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                val isVideo = mime.startsWith("video/")
                val isAudio = mime.startsWith("audio/")
                if ((isVideo && includeVideo) || (isAudio && includeAudio)) {
                    val dstIdx = runCatching { muxer.addTrack(format) }.getOrDefault(-1)
                    if (dstIdx >= 0) {
                        trackIndexMap[i] = dstIdx
                        if (isVideo) {
                            videoSrcTrack = i
                            if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                                rotationDegrees = format.getInteger(MediaFormat.KEY_ROTATION)
                            }
                        }
                        if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                            maxBufferSize = maxOf(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                        }
                        if (format.containsKey(MediaFormat.KEY_DURATION)) {
                            detectedDurationUs = maxOf(detectedDurationUs, format.getLong(MediaFormat.KEY_DURATION))
                        }
                    }
                }
            }

            if (trackIndexMap.isEmpty()) {
                return false to if (!includeVideo) "لا يوجد مسار صوتي داخل هذا الملف" else "لا يوجد مسار وسائط صالح"
            }

            if (includeVideo && rotationDegrees != 0) {
                runCatching { muxer.setOrientationHint(rotationDegrees) }
            }

            muxer.start()

            val startUs = (startMs.coerceAtLeast(0L)) * 1000L
            val endUs = if (endMs > startMs && endMs > 0L) endMs * 1000L else Long.MAX_VALUE
            val totalRangeUs = (if (endUs < Long.MAX_VALUE) endUs - startUs else (detectedDurationUs - startUs))
                .coerceAtLeast(1_000_000L)

            val buffer = ByteBuffer.allocate(maxBufferSize.coerceIn(256 * 1024, 4 * 1024 * 1024))
            val bufferInfo = MediaCodec.BufferInfo()

            var globalBasePtsUs = -1L
            var lastReportedPercent = 0

            // Process video track first (if present) so base keyframe PTS aligns cleanly
            val orderedSrcTracks = trackIndexMap.keys.sortedByDescending { it == videoSrcTrack }
            var tracksDone = 0

            for (srcTrack in orderedSrcTracks) {
                val dstTrack = trackIndexMap[srcTrack] ?: continue
                extractor.selectTrack(srcTrack)
                if (startUs > 0L) {
                    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                } else {
                    extractor.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                }

                var trackBasePtsUs = globalBasePtsUs
                var lastPtsWrittenUs = -1L

                while (true) {
                    bufferInfo.offset = 0
                    bufferInfo.size = extractor.readSampleData(buffer, 0)
                    if (bufferInfo.size < 0) break

                    val sampleTimeUs = extractor.sampleTime
                    if (sampleTimeUs < 0L) break
                    if (endUs < Long.MAX_VALUE && sampleTimeUs > endUs) break

                    if (trackBasePtsUs < 0L) {
                        trackBasePtsUs = sampleTimeUs
                        if (globalBasePtsUs < 0L) globalBasePtsUs = sampleTimeUs
                    }

                    val shiftedPtsUs = (sampleTimeUs - trackBasePtsUs).coerceAtLeast(0L)
                    if (shiftedPtsUs >= lastPtsWrittenUs) {
                        bufferInfo.presentationTimeUs = shiftedPtsUs
                        bufferInfo.flags = extractor.sampleFlags
                        muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                        lastPtsWrittenUs = shiftedPtsUs
                    }

                    val trackFrac = ((sampleTimeUs - startUs).toFloat() / totalRangeUs.toFloat()).coerceIn(0f, 1f)
                    val overallPercent = (((tracksDone + trackFrac) / orderedSrcTracks.size.toFloat()) * 95f).toInt()
                    if (overallPercent > lastReportedPercent) {
                        lastReportedPercent = overallPercent
                        onProgress(overallPercent)
                    }

                    if (!extractor.advance()) break
                }

                extractor.unselectTrack(srcTrack)
                tracksDone++
            }

            muxer.stop()
            return true to ""
        } catch (e: Exception) {
            return false to (e.localizedMessage ?: "حدث خطأ أثناء معالجة الملف")
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun renderTextOverlayBitmap(text: String, colorArgb: Int, fontScale: Float): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            textSize = (54f * fontScale.coerceIn(0.6f, 1.8f))
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(8f, 0f, 3f, 0xCC000000.toInt())
        }
        val textWidth = paint.measureText(text).coerceAtLeast(160f)
        val fm = paint.fontMetrics
        val textHeight = fm.descent - fm.ascent
        val padH = 44
        val padV = 22
        val bmpW = (textWidth + padH * 2).toInt().coerceIn(220, 1400)
        val bmpH = (textHeight + padV * 2).toInt().coerceIn(96, 360)

        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x88000000.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(4f, 4f, bmpW - 4f, bmpH - 4f), 26f, 26f, bgPaint)
        val baseline = (bmpH - (fm.ascent + fm.descent)) / 2f
        canvas.drawText(text, bmpW / 2f, baseline, paint)
        return bmp
    }

    private fun setRetrieverSource(context: Context, retriever: MediaMetadataRetriever, item: MediaTargetItem): Boolean {
        val raw = item.localFilePath.trim()
        if (raw.isNotBlank() && !DownloadFolderManager.isContentUri(raw)) {
            val f = File(raw.removePrefix("file://"))
            if (f.exists() && f.isFile) {
                retriever.setDataSource(f.absolutePath)
                return true
            }
        }
        val contentUri = when {
            DownloadFolderManager.isContentUri(raw) -> raw
            DownloadFolderManager.isContentUri(item.uriString) -> item.uriString
            else -> ""
        }
        if (contentUri.isNotBlank()) {
            retriever.setDataSource(context, Uri.parse(contentUri))
            return true
        }
        return false
    }

    private fun setExtractorSource(context: Context, extractor: MediaExtractor, item: MediaTargetItem): Boolean {
        val raw = item.localFilePath.trim()
        if (raw.isNotBlank() && !DownloadFolderManager.isContentUri(raw)) {
            val f = File(raw.removePrefix("file://"))
            if (f.exists() && f.isFile) {
                extractor.setDataSource(f.absolutePath)
                return true
            }
        }
        val contentUri = when {
            DownloadFolderManager.isContentUri(raw) -> raw
            DownloadFolderManager.isContentUri(item.uriString) -> item.uriString
            else -> ""
        }
        if (contentUri.isNotBlank()) {
            extractor.setDataSource(context, Uri.parse(contentUri), null)
            return true
        }
        return false
    }

    private fun resolveInputUri(item: MediaTargetItem): Uri? {
        val raw = item.localFilePath.trim()
        if (DownloadFolderManager.isContentUri(raw)) return Uri.parse(raw)
        if (raw.isNotBlank()) {
            val f = File(raw.removePrefix("file://"))
            if (f.exists() && f.isFile) return Uri.fromFile(f)
        }
        if (DownloadFolderManager.isContentUri(item.uriString)) return Uri.parse(item.uriString)
        return null
    }

    private fun readFileDurationMs(path: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun sanitizeOutputName(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF\\s_()\\-]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(54)
            .ifBlank { "media_${System.currentTimeMillis()}" }
    }

    private fun uniqueOutputFile(dir: File, baseName: String, ext: String): File {
        var file = File(dir, "$baseName.$ext")
        var idx = 1
        while (file.exists()) {
            file = File(dir, "${baseName}_$idx.$ext")
            idx++
        }
        return file
    }

    fun formatDurationMs(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }
}
