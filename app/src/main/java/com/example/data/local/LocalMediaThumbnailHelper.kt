package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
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
import com.example.ui.theme.YouTubeGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object LocalMediaThumbnailHelper {

    private val thumbnailCache = object : LruCache<String, Bitmap>(50 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    suspend fun getRealVideoFrame(
        context: Context,
        uriString: String,
        localFilePath: String? = null
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "vid_${localFilePath ?: uriString}"
        thumbnailCache.get(cacheKey)?.let { return@withContext it }

        var bitmap: Bitmap? = null

        // 1. Try local file path first
        if (!localFilePath.isNullOrBlank()) {
            val file = File(localFilePath)
            if (file.exists() && file.canRead()) {
                bitmap = extractFrameFromFile(file.absolutePath)
            }
        }

        // 2. Try ContentResolver.loadThumbnail on API 29+
        if (bitmap == null && uriString.startsWith("content://") && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            bitmap = runCatching {
                context.contentResolver.loadThumbnail(Uri.parse(uriString), Size(480, 270), null)
            }.getOrNull()
        }

        // 3. Fallback to MediaMetadataRetriever using URI
        if (bitmap == null) {
            bitmap = extractFrameFromUri(context, uriString)
        }

        if (bitmap != null) {
            val scaled = if (bitmap.width > 640 || bitmap.height > 640) {
                val scale = 480f / maxOf(bitmap.width, bitmap.height)
                Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
            } else {
                bitmap
            }
            thumbnailCache.put(cacheKey, scaled)
            return@withContext scaled
        }

        null
    }

    suspend fun getRealAudioCover(
        context: Context,
        uriString: String,
        localFilePath: String? = null
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "aud_${localFilePath ?: uriString}"
        thumbnailCache.get(cacheKey)?.let { return@withContext it }

        var rawPicture: ByteArray? = null
        val retriever = MediaMetadataRetriever()
        try {
            if (!localFilePath.isNullOrBlank() && File(localFilePath).exists()) {
                retriever.setDataSource(localFilePath)
                rawPicture = retriever.embeddedPicture
            } else if (uriString.startsWith("content://") || uriString.startsWith("file://")) {
                retriever.setDataSource(context, Uri.parse(uriString))
                rawPicture = retriever.embeddedPicture
            }
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        if (rawPicture != null && rawPicture.isNotEmpty()) {
            val decoded = BitmapFactory.decodeByteArray(rawPicture, 0, rawPicture.size)
            if (decoded != null) {
                thumbnailCache.put(cacheKey, decoded)
                return@withContext decoded
            }
        }

        null
    }

    private fun extractFrameFromFile(filePath: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            // Try 1.5 seconds in, or closest frame
            retriever.getFrameAtTime(1_500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractFrameFromUri(context: Context, uriString: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val parsed = Uri.parse(uriString)
            if (uriString.startsWith("file://")) {
                retriever.setDataSource(parsed.path)
            } else {
                retriever.setDataSource(context, parsed)
            }
            retriever.getFrameAtTime(1_500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}

/**
 * Clean Authentic Real Media Thumbnail
 * Strictly NO AI GENERATED IMAGES.
 * - For YouTube/Web: Official video thumbnail or official channel thumbnail
 * - For Local Video / Download: Actual video frame extracted directly from the video file
 * - For Audio: Embedded ID3 Album Cover Art, or clean dark waveform badge
 * - For Image: Actual photo from device
 */
@Composable
fun RealMediaThumbnail(
    uriString: String?,
    localFilePath: String? = null,
    youtubeVideoId: String = "",
    mediaType: String = "VIDEO", // VIDEO, AUDIO, IMAGE
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isVideo = mediaType.equals("VIDEO", ignoreCase = true)
    val isAudio = mediaType.equals("AUDIO", ignoreCase = true)
    val isImage = mediaType.equals("IMAGE", ignoreCase = true)

    // Check if we have an official YouTube video ID or web thumbnail
    val webThumbUrl = if (youtubeVideoId.isNotBlank()) {
        "https://i.ytimg.com/vi/$youtubeVideoId/hqdefault.jpg"
    } else if (!uriString.isNullOrBlank() && uriString.startsWith("http", ignoreCase = true)) {
        uriString
    } else null

    if (isImage && !uriString.isNullOrBlank()) {
        AsyncImage(
            model = uriString,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        return
    }

    if (webThumbUrl != null) {
        AsyncImage(
            model = webThumbUrl,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        return
    }

    // Local Video Frame or Local Audio Embedded Cover
    var extractedBitmap by remember(uriString, localFilePath) { mutableStateOf<Bitmap?>(null) }
    var extractionDone by remember(uriString, localFilePath) { mutableStateOf(false) }

    LaunchedEffect(uriString, localFilePath, mediaType) {
        if (!uriString.isNullOrBlank() || !localFilePath.isNullOrBlank()) {
            if (isVideo) {
                extractedBitmap = LocalMediaThumbnailHelper.getRealVideoFrame(
                    context = context,
                    uriString = uriString.orEmpty(),
                    localFilePath = localFilePath
                )
            } else if (isAudio) {
                extractedBitmap = LocalMediaThumbnailHelper.getRealAudioCover(
                    context = context,
                    uriString = uriString.orEmpty(),
                    localFilePath = localFilePath
                )
            }
        }
        extractionDone = true
    }

    if (extractedBitmap != null) {
        Image(
            bitmap = extractedBitmap!!.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        // Pure Real Default: Elegant dark badge with video/audio icon — ABSOLUTELY NO AI ARTWORK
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
