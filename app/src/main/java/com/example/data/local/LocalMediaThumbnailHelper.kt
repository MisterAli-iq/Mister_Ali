package com.example.data.local

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Point
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.cache.AppCacheManager
import com.example.ui.theme.YouTubeGold
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

object LocalMediaThumbnailHelper {

    private const val TARGET_THUMB_MAX_PX = 360
    private const val MIN_CACHE_BYTES = 8L * 1024L * 1024L
    private const val MAX_CACHE_BYTES = 24L * 1024L * 1024L
    internal const val LOCAL_THUMB_DISK_CACHE_MAX_BYTES = 120L * 1024L * 1024L
    private const val LOCAL_THUMB_DISK_CACHE_TARGET_BYTES = 96L * 1024L * 1024L
    private val diskWritesSincePrune = AtomicInteger(0)

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif")
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "wav", "ogg", "opus", "flac", "amr", "wma")
    private val FOLDER_COVER_NAMES = listOf(
        "cover.jpg", "cover.jpeg", "cover.png", "cover.webp",
        "folder.jpg", "folder.jpeg", "folder.png",
        "album.jpg", "album.png", "front.jpg", "front.png"
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(2)

    internal val maxThumbnailCacheBytes: Int =
        ((Runtime.getRuntime().maxMemory() / 16L).coerceIn(MIN_CACHE_BYTES, MAX_CACHE_BYTES)).toInt()

    private val thumbnailCache = object : LruCache<String, Bitmap>(maxThumbnailCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            if (value.isRecycled) 1 else value.allocationByteCount.coerceAtLeast(1)
    }

    internal fun isLikelyImagePathOrUri(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty().substringBefore('?').substringBefore('#')
        if (clean.isBlank()) return false
        val ext = clean.substringAfterLast('.', "").lowercase()
        return ext in IMAGE_EXTENSIONS
    }

    internal fun isLikelyAudioPathOrUri(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty().substringBefore('?').substringBefore('#')
        if (clean.isBlank()) return false
        val ext = clean.substringAfterLast('.', "").lowercase()
        return ext in AUDIO_EXTENSIONS
    }

    internal fun resolveExistingLocalImageUri(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return null
        val candidatePath = when {
            clean.startsWith("/") -> clean
            clean.startsWith("file://", ignoreCase = true) -> runCatching { Uri.parse(clean).path }.getOrNull().orEmpty()
            else -> ""
        }
        if (candidatePath.isBlank()) return null
        if (!isLikelyImagePathOrUri(candidatePath)) return null
        val file = File(candidatePath)
        return if (file.exists() && file.isFile && file.length() > 64L) {
            Uri.fromFile(file).toString()
        } else {
            null
        }
    }

    /**
     * Sheds in-memory thumbnail bitmaps cleanly under OS memory pressure while keeping
     * all thumbnails warm in the 120 MB persistent disk cache for instant re-display.
     */
    fun trimMemory(level: Int) {
        runCatching {
            when {
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                    level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                    thumbnailCache.evictAll()
                }
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> {
                    thumbnailCache.trimToSize(maxThumbnailCacheBytes / 2)
                }
            }
        }
    }

    /**
     * Computes the exact midpoint timestamp in microseconds (duration / 2) for capturing a
     * representative video thumbnail frame, safely bounded for ultra-short or unknown durations.
     */
    fun computeMidpointFrameTimeUs(durationMs: Long): Long {
        if (durationMs <= 0L) return 1_500_000L
        val halfMs = (durationMs / 2L).coerceAtLeast(250L)
        return (halfMs * 1_000L).coerceAtMost((durationMs - 100L).coerceAtLeast(250L) * 1_000L)
    }

    fun getCachedBitmapSync(
        uriString: String?,
        localFilePath: String?,
        mediaType: String
    ): Bitmap? {
        val keyPart = localFilePath?.takeIf { it.isNotBlank() } ?: uriString?.takeIf { it.isNotBlank() } ?: return null
        val prefix = when {
            mediaType.equals("VIDEO", ignoreCase = true) -> "vid_"
            mediaType.equals("AUDIO", ignoreCase = true) -> "aud_"
            else -> return null
        }
        return thumbnailCache.get("$prefix$keyPart")?.takeUnless { it.isRecycled }
    }

    private fun thumbDiskDir(context: Context): File {
        return File(context.cacheDir, "local_media_thumbs").apply {
            if (!exists()) mkdirs()
        }
    }

    private fun thumbDiskFile(context: Context, cacheKey: String): File {
        val dir = thumbDiskDir(context)
        val hash = MessageDigest.getInstance("MD5")
            .digest(cacheKey.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(dir, "$hash.jpg")
    }

    /**
     * Enforces the persistent 120 MB LRU budget on disk-cached local video/audio thumbnails
     * by deleting only the oldest unused entries down to 96 MB.
     */
    fun pruneDiskCacheIfNeeded(
        context: Context,
        maxBytes: Long = LOCAL_THUMB_DISK_CACHE_MAX_BYTES,
        targetBytes: Long = LOCAL_THUMB_DISK_CACHE_TARGET_BYTES
    ) {
        runCatching {
            val dir = File(context.cacheDir, "local_media_thumbs")
            if (!dir.exists() || !dir.isDirectory) return
            val files = dir.listFiles()?.filter { it.isFile } ?: return
            var totalBytes = files.sumOf { it.length().coerceAtLeast(0L) }
            if (totalBytes <= maxBytes) return
            val safeTarget = targetBytes.coerceAtMost(maxBytes)
            val oldestFirst = files.sortedBy { it.lastModified() }
            for (file in oldestFirst) {
                if (totalBytes <= safeTarget) break
                val size = file.length().coerceAtLeast(0L)
                if (file.delete()) {
                    totalBytes -= size
                }
            }
        }
    }

    private fun readBitmapFromDisk(context: Context, cacheKey: String): Bitmap? {
        return try {
            val file = thumbDiskFile(context, cacheKey)
            if (!file.exists() || file.length() <= 64L) return null
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, opts)
            if (bmp != null) {
                runCatching { file.setLastModified(System.currentTimeMillis()) }
            }
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    private fun writeBitmapToDisk(context: Context, cacheKey: String, bitmap: Bitmap) {
        try {
            if (bitmap.isRecycled) return
            val file = thumbDiskFile(context, cacheKey)
            if (!file.exists()) {
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                if (diskWritesSincePrune.incrementAndGet() >= 40) {
                    diskWritesSincePrune.set(0)
                    pruneDiskCacheIfNeeded(context)
                }
            }
        } catch (_: Throwable) {
        }
    }

    suspend fun extractAndSaveMidpointThumbnail(
        context: Context,
        videoFilePath: String,
        destThumbnailFile: File
    ): String? = withContext(decodeDispatcher) {
        val playableUri = com.example.data.DownloadFolderManager.toPlayableUriString(videoFilePath)
        val bmp = if (com.example.data.DownloadFolderManager.isContentUri(videoFilePath)) {
            getRealVideoFrame(
                context = context,
                uriString = playableUri,
                localFilePath = null
            )
        } else {
            val cleanPath = videoFilePath.removePrefix("file://")
            val srcFile = File(cleanPath)
            if (!srcFile.exists() || !srcFile.canRead()) return@withContext null
            getRealVideoFrame(
                context = context,
                uriString = Uri.fromFile(srcFile).toString(),
                localFilePath = srcFile.absolutePath
            )
        } ?: return@withContext null
        runCatching {
            destThumbnailFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            FileOutputStream(destThumbnailFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (destThumbnailFile.exists() && destThumbnailFile.length() > 64L) {
                destThumbnailFile.absolutePath
            } else {
                null
            }
        }.getOrNull()
    }

    suspend fun extractAndSaveAudioCoverThumbnail(
        context: Context,
        audioFilePath: String,
        destThumbnailFile: File
    ): String? = withContext(decodeDispatcher) {
        val playableUri = com.example.data.DownloadFolderManager.toPlayableUriString(audioFilePath)
        val bmp = if (com.example.data.DownloadFolderManager.isContentUri(audioFilePath)) {
            getRealAudioCover(
                context = context,
                uriString = playableUri,
                localFilePath = null
            )
        } else {
            val cleanPath = audioFilePath.removePrefix("file://")
            val srcFile = File(cleanPath)
            if (!srcFile.exists() || !srcFile.canRead()) return@withContext null
            getRealAudioCover(
                context = context,
                uriString = Uri.fromFile(srcFile).toString(),
                localFilePath = srcFile.absolutePath
            )
        } ?: return@withContext null
        runCatching {
            destThumbnailFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            FileOutputStream(destThumbnailFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (destThumbnailFile.exists() && destThumbnailFile.length() > 64L) {
                destThumbnailFile.absolutePath
            } else {
                null
            }
        }.getOrNull()
    }

    private fun decodeBoundedBytes(rawBytes: ByteArray?): Bitmap? {
        if (rawBytes == null || rawBytes.size < 64) return null
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
            if (boundsOpts.outWidth < 16 || boundsOpts.outHeight < 16) return null
            var sampleSize = 1
            val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            if (maxDim > TARGET_THUMB_MAX_PX) {
                while ((maxDim / sampleSize) > TARGET_THUMB_MAX_PX * 2) {
                    sampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?.takeUnless { it.isRecycled }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeBoundedFile(file: File): Bitmap? {
        if (!file.exists() || !file.isFile || file.length() < 64L) return null
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            if (boundsOpts.outWidth < 16 || boundsOpts.outHeight < 16) return null
            var sampleSize = 1
            val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            if (maxDim > TARGET_THUMB_MAX_PX) {
                while ((maxDim / sampleSize) > TARGET_THUMB_MAX_PX * 2) {
                    sampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                ?.takeUnless { it.isRecycled }
        } catch (_: Throwable) {
            null
        }
    }

    private fun findExactSameNameSidecarImage(mediaFilePath: String?): Bitmap? {
        val clean = mediaFilePath?.trim()?.removePrefix("file://").orEmpty()
        if (!clean.startsWith("/")) return null
        val mediaFile = File(clean)
        val parent = mediaFile.parentFile ?: return null
        if (!parent.exists() || !parent.isDirectory) return null
        val baseName = mediaFile.nameWithoutExtension
        if (baseName.isBlank()) return null
        for (ext in listOf("jpg", "jpeg", "png", "webp")) {
            val candidate = File(parent, "$baseName.$ext")
            if (candidate.exists() && candidate.isFile && candidate.length() > 64L) {
                decodeBoundedFile(candidate)?.let { return it }
            }
        }
        return null
    }

    private fun findSiblingCoverImage(mediaFilePath: String?): Bitmap? {
        findExactSameNameSidecarImage(mediaFilePath)?.let { return it }
        val clean = mediaFilePath?.trim()?.removePrefix("file://").orEmpty()
        if (!clean.startsWith("/")) return null
        val mediaFile = File(clean)
        val parent = mediaFile.parentFile ?: return null
        if (!parent.exists() || !parent.isDirectory) return null
        for (name in FOLDER_COVER_NAMES) {
            val candidate = File(parent, name)
            if (candidate.exists() && candidate.isFile && candidate.length() > 64L) {
                decodeBoundedFile(candidate)?.let { return it }
            }
        }
        return null
    }

    /**
     * Checks whether a local video file already carries its own original embedded cover art
     * (e.g. MP4 `covr` atom / MKV cover attachment) or an exact same-basename sidecar image.
     */
    fun hasOriginalEmbeddedOrSidecarArtwork(context: Context, pathOrUri: String?): Boolean {
        val raw = pathOrUri?.trim().orEmpty()
        if (raw.isBlank()) return false
        if (findExactSameNameSidecarImage(raw) != null) return true
        val retriever = MediaMetadataRetriever()
        return try {
            val opened = when {
                raw.startsWith("content://", ignoreCase = true) ->
                    setRetrieverDataSourceFromContentUri(context, retriever, raw)
                raw.startsWith("file://", ignoreCase = true) -> {
                    val path = runCatching { Uri.parse(raw).path }.getOrNull().orEmpty()
                    path.isNotBlank() && File(path).exists() && runCatching { retriever.setDataSource(path); true }.getOrDefault(false)
                }
                raw.startsWith("/") && File(raw).exists() ->
                    runCatching { retriever.setDataSource(raw); true }.getOrDefault(false)
                else -> false
            }
            if (!opened) return false
            val pic = runCatching { retriever.embeddedPicture }.getOrNull()
            pic != null && pic.size >= 256
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun getRealVideoFrame(
        context: Context,
        uriString: String,
        localFilePath: String? = null
    ): Bitmap? = withContext(decodeDispatcher) {
        try {
            val keyPart = localFilePath?.takeIf { it.isNotBlank() } ?: uriString.takeIf { it.isNotBlank() } ?: return@withContext null
            val cacheKey = "vid_$keyPart"
            val diskKey = "vid_mid_$keyPart"
            thumbnailCache.get(cacheKey)?.takeUnless { it.isRecycled }?.let { return@withContext it }
            readBitmapFromDisk(context, diskKey)?.takeUnless { it.isRecycled }?.let { diskBmp ->
                thumbnailCache.put(cacheKey, diskBmp)
                return@withContext diskBmp
            }

            var bitmap: Bitmap? = null

            // 1. Try extracting embedded artwork or midpoint frame from direct local file path (or content URI)
            if (!localFilePath.isNullOrBlank()) {
                if (com.example.data.DownloadFolderManager.isContentUri(localFilePath)) {
                    bitmap = extractFrameFromUri(context, localFilePath)
                } else {
                    val file = File(localFilePath.removePrefix("file://"))
                    if (file.exists() && file.canRead()) {
                        bitmap = extractFrameFromFile(file.absolutePath)
                    }
                }
            }

            // 2. Try MediaMetadataRetriever (with ParcelFileDescriptor fallback) from URI
            if (bitmap == null && uriString.isNotBlank()) {
                bitmap = extractFrameFromUri(context, uriString)
            }

            // 3. Fallback to SAF DocumentsContract.getDocumentThumbnail for document tree URIs
            if (bitmap == null && uriString.startsWith("content://", ignoreCase = true)) {
                val parsed = runCatching { Uri.parse(uriString) }.getOrNull()
                if (parsed != null && runCatching { DocumentsContract.isDocumentUri(context, parsed) }.getOrDefault(false)) {
                    bitmap = try {
                        DocumentsContract.getDocumentThumbnail(
                            context.contentResolver,
                            parsed,
                            Point(TARGET_THUMB_MAX_PX, TARGET_THUMB_MAX_PX),
                            null
                        )
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        null
                    }
                }
            }

            // 4. Fallback to ContentResolver.loadThumbnail on API 29+ for MediaStore / content URIs
            if (bitmap == null && uriString.startsWith("content://", ignoreCase = true) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                bitmap = try {
                    context.contentResolver.loadThumbnail(Uri.parse(uriString), Size(TARGET_THUMB_MAX_PX, 202), null)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    null
                }
            }

            // 5. Fallback to ThumbnailUtils.createVideoThumbnail for readable filesystem videos on API 29+
            if (bitmap == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val directPath = when {
                    !localFilePath.isNullOrBlank() && !localFilePath.startsWith("content://", ignoreCase = true) ->
                        localFilePath.removePrefix("file://")
                    uriString.startsWith("file://", ignoreCase = true) -> runCatching { Uri.parse(uriString).path }.getOrNull()
                    uriString.startsWith("/") -> uriString
                    else -> null
                }
                if (!directPath.isNullOrBlank()) {
                    val directFile = File(directPath)
                    if (directFile.exists() && directFile.canRead()) {
                        bitmap = try {
                            ThumbnailUtils.createVideoThumbnail(directFile, Size(TARGET_THUMB_MAX_PX, 202), null)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                            null
                        }
                    }
                }
            }

            // 6. Exact same-stem sidecar image (<video_name>.jpg/.png) ONLY — never shared folder cover.jpg/folder.jpg
            if (bitmap == null) {
                bitmap = findExactSameNameSidecarImage(localFilePath ?: uriString)
            }

            if (bitmap != null && !bitmap.isRecycled) {
                val scaled = scaleBitmapDownCleanly(bitmap, TARGET_THUMB_MAX_PX)
                if (!scaled.isRecycled) {
                    thumbnailCache.put(cacheKey, scaled)
                    writeBitmapToDisk(context, diskKey, scaled)
                    return@withContext scaled
                }
            }

            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun getRealAudioCover(
        context: Context,
        uriString: String,
        localFilePath: String? = null
    ): Bitmap? = withContext(decodeDispatcher) {
        try {
            val keyPart = localFilePath?.takeIf { it.isNotBlank() } ?: uriString.takeIf { it.isNotBlank() } ?: return@withContext null
            val cacheKey = "aud_$keyPart"
            thumbnailCache.get(cacheKey)?.takeUnless { it.isRecycled }?.let { return@withContext it }
            readBitmapFromDisk(context, cacheKey)?.takeUnless { it.isRecycled }?.let { diskBmp ->
                thumbnailCache.put(cacheKey, diskBmp)
                return@withContext diskBmp
            }

            var rawPicture: ByteArray? = null
            val retriever = MediaMetadataRetriever()
            try {
                var opened = false
                if (!localFilePath.isNullOrBlank() && com.example.data.DownloadFolderManager.isContentUri(localFilePath)) {
                    opened = setRetrieverDataSourceFromContentUri(context, retriever, localFilePath)
                } else if (!localFilePath.isNullOrBlank()) {
                    val cleanPath = localFilePath.removePrefix("file://")
                    if (File(cleanPath).exists()) {
                        opened = runCatching { retriever.setDataSource(cleanPath); true }.getOrDefault(false)
                    }
                }
                if (!opened && uriString.isNotBlank()) {
                    opened = when {
                        uriString.startsWith("content://", ignoreCase = true) ->
                            setRetrieverDataSourceFromContentUri(context, retriever, uriString)
                        uriString.startsWith("file://", ignoreCase = true) -> {
                            val path = runCatching { Uri.parse(uriString).path }.getOrNull()
                            if (!path.isNullOrBlank() && File(path).exists()) {
                                runCatching { retriever.setDataSource(path); true }.getOrDefault(false)
                            } else false
                        }
                        uriString.startsWith("/") && File(uriString).exists() ->
                            runCatching { retriever.setDataSource(uriString); true }.getOrDefault(false)
                        else -> false
                    }
                }
                if (opened) {
                    rawPicture = retriever.embeddedPicture
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
            } finally {
                runCatching { retriever.release() }
            }

            var decoded = decodeBoundedBytes(rawPicture)

            // Fallback: MediaStore / ContentResolver album art on API 29+
            if (decoded == null && uriString.startsWith("content://", ignoreCase = true) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                decoded = try {
                    context.contentResolver.loadThumbnail(Uri.parse(uriString), Size(TARGET_THUMB_MAX_PX, TARGET_THUMB_MAX_PX), null)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    null
                }
            }

            // Fallback: sibling sidecar image or folder cover (cover.jpg / folder.jpg)
            if (decoded == null) {
                decoded = findSiblingCoverImage(localFilePath ?: uriString)
            }

            if (decoded != null && !decoded.isRecycled) {
                val scaled = scaleBitmapDownCleanly(decoded, TARGET_THUMB_MAX_PX)
                if (!scaled.isRecycled) {
                    thumbnailCache.put(cacheKey, scaled)
                    writeBitmapToDisk(context, cacheKey, scaled)
                    return@withContext scaled
                }
            }

            null
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    private fun setRetrieverDataSourceFromContentUri(
        context: Context,
        retriever: MediaMetadataRetriever,
        uriString: String
    ): Boolean {
        val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        val directOk = runCatching {
            retriever.setDataSource(context, parsed)
            true
        }.getOrDefault(false)
        if (directOk) return true
        return runCatching {
            context.contentResolver.openFileDescriptor(parsed, "r")?.use { pfd ->
                retriever.setDataSource(pfd.fileDescriptor)
                true
            } ?: false
        }.getOrDefault(false)
    }

    private fun scaleBitmapDownCleanly(source: Bitmap, maxDimPx: Int): Bitmap {
        if (source.isRecycled) return source
        val currentMax = maxOf(source.width, source.height)
        if (currentMax <= maxDimPx) return source
        val scale = maxDimPx.toFloat() / currentMax.toFloat()
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        return try {
            val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
            if (scaled != source && !source.isRecycled) {
                source.recycle()
            }
            scaled
        } catch (_: Throwable) {
            source
        }
    }

    suspend fun preloadLocalThumbnails(
        context: Context,
        files: List<LocalFileEntity>,
        maxCount: Int = 24
    ) = withContext(decodeDispatcher) {
        for (file in files.take(maxCount)) {
            val savedThumb = file.thumbnailLocalPath.takeIf { it.isNotBlank() && File(it).exists() }
            if (savedThumb != null) continue
            val type = LocalMediaScanner.resolveEntityMediaType(file)
            val filePath = file.folderPath.takeIf { it.startsWith("/") && File(it).exists() }
            if (type == "VIDEO") {
                getRealVideoFrame(context, file.uriString, filePath)
            } else if (type == "AUDIO") {
                getRealAudioCover(context, file.uriString, filePath)
            }
        }
    }

    private fun getScaledOrRawFrame(retriever: MediaMetadataRetriever, timeUs: Long): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    TARGET_THUMB_MAX_PX,
                    TARGET_THUMB_MAX_PX
                )
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Fast 16x16 grid heuristic measuring visual contrast and balanced brightness so
     * black transitions, white flashes, or flat blank screens are avoided in favor of
     * a clear, informative frame showing actual video content/details.
     */
    internal fun computeFrameVisualRichness(bitmap: Bitmap): Float {
        if (bitmap.isRecycled || bitmap.width < 8 || bitmap.height < 8) return 0f
        return try {
            val cols = 16
            val rows = 16
            val stepX = (bitmap.width / cols).coerceAtLeast(1)
            val stepY = (bitmap.height / rows).coerceAtLeast(1)
            var count = 0
            var sumLuma = 0.0
            var sumSqLuma = 0.0
            var sumSaturation = 0.0
            var y = stepY / 2
            while (y < bitmap.height) {
                var x = stepX / 2
                while (x < bitmap.width) {
                    val px = bitmap.getPixel(x, y)
                    val r = (px shr 16) and 0xFF
                    val g = (px shr 8) and 0xFF
                    val b = px and 0xFF
                    val luma = 0.299 * r + 0.587 * g + 0.114 * b
                    val maxC = maxOf(r, g, b)
                    val minC = minOf(r, g, b)
                    sumLuma += luma
                    sumSqLuma += luma * luma
                    sumSaturation += (maxC - minC)
                    count++
                    x += stepX
                }
                y += stepY
            }
            if (count <= 0) return 0f
            val meanLuma = sumLuma / count
            val variance = (sumSqLuma / count) - (meanLuma * meanLuma)
            val stdDev = kotlin.math.sqrt(variance.coerceAtLeast(0.0)).toFloat()
            val meanSat = (sumSaturation / count).toFloat()
            // Penalize near-black or completely washed-out frames
            val brightnessFactor = when {
                meanLuma < 14.0 || meanLuma > 244.0 -> 0.15f
                meanLuma < 26.0 || meanLuma > 232.0 -> 0.65f
                else -> 1.0f
            }
            (stdDev + meanSat * 0.25f) * brightnessFactor
        } catch (_: Throwable) {
            16f
        }
    }

    internal fun buildInformativeCandidateTimesUs(durationMs: Long): List<Long> {
        if (durationMs <= 0L) return listOf(1_500_000L, 500_000L, 0L)
        val safeMaxUs = ((durationMs - 150L).coerceAtLeast(200L)) * 1_000L
        val fractions = listOf(0.50, 0.35, 0.65, 0.20, 0.12)
        return fractions
            .map { frac -> ((durationMs * frac).toLong().coerceAtLeast(200L) * 1_000L).coerceAtMost(safeMaxUs) }
            .distinct()
    }

    private fun extractMidpointFrame(retriever: MediaMetadataRetriever): Bitmap? {
        // Priority 1: Original embedded cover artwork stored inside the video file itself
        val embedded = runCatching { decodeBoundedBytes(retriever.embeddedPicture) }.getOrNull()
        if (embedded != null) return embedded

        val durationMs = try {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
            0L
        }

        // Priority 2: Midpoint (50%) first — fast single decode when it already shows clear content;
        // if midpoint is pitch-black/blank/transition, sample other spots (35%, 65%, 20%, 12%) for best clarity.
        val probeTimesUs = buildInformativeCandidateTimesUs(durationMs)
        var bestBitmap: Bitmap? = null
        var bestScore = -1f
        for ((index, timeUs) in probeTimesUs.withIndex()) {
            val candidate = getScaledOrRawFrame(retriever, timeUs) ?: continue
            if (candidate.isRecycled) continue
            val richness = computeFrameVisualRichness(candidate)
            if (index == 0 && richness >= 20f) {
                return candidate
            }
            if (richness > bestScore) {
                if (bestBitmap != null && bestBitmap != candidate && !bestBitmap.isRecycled) {
                    runCatching { bestBitmap.recycle() }
                }
                bestBitmap = candidate
                bestScore = richness
                if (richness >= 26f) {
                    return bestBitmap
                }
            } else if (candidate != bestBitmap && !candidate.isRecycled) {
                runCatching { candidate.recycle() }
            }
        }
        if (bestBitmap != null && !bestBitmap.isRecycled) {
            return bestBitmap
        }

        return getScaledOrRawFrame(retriever, 1_500_000L)
            ?: try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        0L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        TARGET_THUMB_MAX_PX,
                        TARGET_THUMB_MAX_PX
                    )
                } else {
                    retriever.frameAtTime
                }
            } catch (_: Throwable) {
                null
            }
            ?: runCatching { retriever.getFrameAtTime(-1L) }.getOrNull()
    }

    private fun extractFrameFromFile(filePath: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            extractMidpointFrame(retriever)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractFrameFromUri(context: Context, uriString: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val opened = when {
                uriString.startsWith("/") -> runCatching {
                    retriever.setDataSource(uriString)
                    true
                }.getOrDefault(false)
                uriString.startsWith("file://", ignoreCase = true) -> {
                    val path = runCatching { Uri.parse(uriString).path }.getOrNull()
                    if (!path.isNullOrBlank()) {
                        runCatching { retriever.setDataSource(path); true }.getOrDefault(false)
                    } else false
                }
                uriString.startsWith("content://", ignoreCase = true) ->
                    setRetrieverDataSourceFromContentUri(context, retriever, uriString)
                else -> false
            }
            if (!opened) return null
            extractMidpointFrame(retriever)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}

/**
 * Clean Authentic Real Media Thumbnail
 * Strictly NO AI GENERATED IMAGES.
 * - Priority 1: Saved local thumbnail image file (explicit thumbnailLocalPath OR local image path in uriString)
 * - Priority 2: Remote web thumbnail with two-stage progressive loading (lightweight preview -> high quality)
 * - Priority 3: Local Video embedded artwork / midpoint frame / SAF & MediaStore thumbnail, or Audio embedded / album / folder cover
 */
@Composable
fun RealMediaThumbnail(
    uriString: String?,
    localFilePath: String? = null,
    youtubeVideoId: String = "",
    mediaType: String = "VIDEO", // VIDEO, AUDIO, IMAGE
    contentDescription: String? = null,
    targetWidthDp: Int = 320,
    targetHeightDp: Int = 180,
    thumbnailLocalPath: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val effectiveMediaType = remember(mediaType, uriString, localFilePath) {
        when {
            mediaType.equals("IMAGE", ignoreCase = true) -> "IMAGE"
            mediaType.equals("AUDIO", ignoreCase = true) -> "AUDIO"
            mediaType.equals("VIDEO", ignoreCase = true) -> "VIDEO"
            LocalMediaThumbnailHelper.isLikelyAudioPathOrUri(localFilePath ?: uriString) -> "AUDIO"
            else -> "VIDEO"
        }
    }
    val isVideo = effectiveMediaType == "VIDEO"
    val isAudio = effectiveMediaType == "AUDIO"
    val isImage = effectiveMediaType == "IMAGE"

    val savedThumbUri = remember(thumbnailLocalPath, uriString) {
        LocalMediaThumbnailHelper.resolveExistingLocalImageUri(thumbnailLocalPath)
            ?: LocalMediaThumbnailHelper.resolveExistingLocalImageUri(uriString)
    }

    var savedThumbFailed by remember(savedThumbUri) { mutableStateOf(false) }
    var webThumbFailed by remember(uriString, youtubeVideoId) { mutableStateOf(false) }

    if (savedThumbUri != null && !savedThumbFailed) {
        val sizedSavedModel = AppCacheManager.rememberSizedImageModel(
            rawUrl = savedThumbUri,
            widthDp = targetWidthDp,
            heightDp = targetHeightDp,
            compactCard = true
        )
        AsyncImage(
            model = sizedSavedModel ?: savedThumbUri,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            onError = { savedThumbFailed = true },
            modifier = modifier
        )
        return
    }

    // Check if we have an official YouTube video ID or web thumbnail (sized cleanly via mqdefault)
    val rawWebThumbUrl = if (youtubeVideoId.isNotBlank()) {
        "https://i.ytimg.com/vi/$youtubeVideoId/mqdefault.jpg"
    } else if (!uriString.isNullOrBlank() && uriString.startsWith("http", ignoreCase = true)) {
        uriString
    } else null

    if (isImage && !uriString.isNullOrBlank()) {
        val normalizedImageUri = if (uriString.startsWith("/")) {
            Uri.fromFile(File(uriString)).toString()
        } else {
            uriString
        }
        val sizedImageModel = AppCacheManager.rememberSizedImageModel(
            rawUrl = normalizedImageUri,
            widthDp = targetWidthDp,
            heightDp = targetHeightDp,
            compactCard = true
        )
        AsyncImage(
            model = sizedImageModel ?: normalizedImageUri,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        return
    }

    if (rawWebThumbUrl != null && !webThumbFailed) {
        val lowResModel = AppCacheManager.rememberLowResPreviewModel(rawWebThumbUrl)
        val sizedWebModel = AppCacheManager.rememberSizedImageModel(
            rawUrl = rawWebThumbUrl,
            widthDp = targetWidthDp,
            heightDp = targetHeightDp,
            compactCard = true
        )
        var lowResReady by remember(rawWebThumbUrl) { mutableStateOf(false) }
        var highResReady by remember(rawWebThumbUrl) { mutableStateOf(false) }
        Box(modifier = modifier) {
            if (!lowResReady && !highResReady) {
                com.example.ui.components.ThumbnailShimmerPlaceholder(
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (lowResModel != null && !highResReady) {
                AsyncImage(
                    model = lowResModel,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onSuccess = { lowResReady = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
            AsyncImage(
                model = sizedWebModel ?: rawWebThumbUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onSuccess = { highResReady = true },
                onError = { webThumbFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val mediaCandidateUri = remember(uriString) {
        uriString?.takeUnless { LocalMediaThumbnailHelper.isLikelyImagePathOrUri(it) }
    }
    val effectiveLocalPath = remember(localFilePath, mediaCandidateUri) {
        when {
            !localFilePath.isNullOrBlank() &&
                !localFilePath.startsWith("content://", ignoreCase = true) ->
                localFilePath.removePrefix("file://")
            !mediaCandidateUri.isNullOrBlank() && mediaCandidateUri.startsWith("file://", ignoreCase = true) ->
                runCatching { Uri.parse(mediaCandidateUri).path }.getOrNull()
            !mediaCandidateUri.isNullOrBlank() && mediaCandidateUri.startsWith("/") ->
                mediaCandidateUri
            else -> null
        }
    }
    val effectiveUriString = remember(mediaCandidateUri, localFilePath, effectiveLocalPath) {
        when {
            !mediaCandidateUri.isNullOrBlank() &&
                (mediaCandidateUri.startsWith("content://", ignoreCase = true) ||
                    mediaCandidateUri.startsWith("file://", ignoreCase = true)) -> mediaCandidateUri
            !localFilePath.isNullOrBlank() && localFilePath.startsWith("content://", ignoreCase = true) -> localFilePath
            !effectiveLocalPath.isNullOrBlank() -> Uri.fromFile(File(effectiveLocalPath)).toString()
            else -> null
        }
    }

    // Local Video Midpoint Frame / Embedded Cover or Local Audio Cover (instant sync hit from LruCache when cached!)
    var extractedBitmap by remember(effectiveUriString, effectiveLocalPath, effectiveMediaType) {
        mutableStateOf(
            LocalMediaThumbnailHelper.getCachedBitmapSync(effectiveUriString, effectiveLocalPath, effectiveMediaType)
        )
    }

    LaunchedEffect(effectiveUriString, effectiveLocalPath, effectiveMediaType) {
        if (extractedBitmap == null && (!effectiveUriString.isNullOrBlank() || !effectiveLocalPath.isNullOrBlank())) {
            extractedBitmap = if (isVideo) {
                LocalMediaThumbnailHelper.getRealVideoFrame(
                    context = context,
                    uriString = effectiveUriString.orEmpty(),
                    localFilePath = effectiveLocalPath
                )
            } else if (isAudio) {
                LocalMediaThumbnailHelper.getRealAudioCover(
                    context = context,
                    uriString = effectiveUriString.orEmpty(),
                    localFilePath = effectiveLocalPath
                )
            } else {
                null
            }
        }
    }

    val validBitmap = extractedBitmap?.takeUnless { it.isRecycled }
    if (validBitmap != null) {
        Image(
            bitmap = validBitmap.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        // Pure Real Default: Elegant dark badge with video/audio icon
        Box(
            modifier = modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF1E1E1E),
                            Color(0xFF121212)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isVideo) Icons.Default.Videocam else Icons.Default.MusicNote,
                contentDescription = null,
                tint = if (isVideo) Color.White.copy(alpha = 0.85f) else YouTubeGold,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
