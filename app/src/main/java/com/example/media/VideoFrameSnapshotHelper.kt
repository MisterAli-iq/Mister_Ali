package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.DownloadFolderManager
import com.example.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SnapshotResult(
    val success: Boolean,
    val savedDisplayPath: String = "",
    val errorMessage: String = ""
)

/**
 * Captures a crisp video frame at the exact playback timestamp and saves it directly to
 * Pictures/MrTubi using zero-permission MediaStore on Android 10+ (Play Policy compliant).
 */
object VideoFrameSnapshotHelper {

    suspend fun captureAndSaveFrame(
        context: Context,
        song: Song,
        positionMs: Long,
        fallbackBitmap: Bitmap? = null
    ): SnapshotResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        var extractedBitmap: Bitmap? = null
        try {
            val bitmap = fallbackBitmap?.takeUnless { it.isRecycled }
                ?: extractFrameFromSong(appContext, song, positionMs).also { extractedBitmap = it }

            if (bitmap == null || bitmap.isRecycled) {
                return@withContext SnapshotResult(
                    success = false,
                    errorMessage = "تعذر التقاط إطار من هذا الفيديو حالياً"
                )
            }

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safeTitle = song.title
                .replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_-]"), "_")
                .replace(Regex("_+"), "_")
                .trim('_')
                .take(28)
                .ifBlank { "MrTubi_Frame" }
            val fileName = "${safeTitle}_${timestamp}.jpg"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/MrTubi"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext SnapshotResult(
                        success = false,
                        errorMessage = "تعذر إنشاء ملف الصورة في المعرض"
                    )
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                    out.flush()
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                SnapshotResult(
                    success = true,
                    savedDisplayPath = "Pictures/MrTubi/$fileName"
                )
            } else {
                val picturesDir = File(
                    appContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: appContext.filesDir,
                    "MrTubi"
                ).apply { if (!exists()) mkdirs() }
                val outFile = File(picturesDir, fileName)
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                    out.flush()
                }
                runCatching {
                    MediaScannerConnection.scanFile(
                        appContext,
                        arrayOf(outFile.absolutePath),
                        arrayOf("image/jpeg"),
                        null
                    )
                }
                SnapshotResult(
                    success = true,
                    savedDisplayPath = outFile.name
                )
            }
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            SnapshotResult(
                success = false,
                errorMessage = "تعذر حفظ اللقطة: ${t.localizedMessage ?: "خطأ غير متوقع"}"
            )
        } finally {
            extractedBitmap?.let { bmp ->
                if (!bmp.isRecycled) runCatching { bmp.recycle() }
            }
        }
    }

    private fun extractFrameFromSong(context: Context, song: Song, positionMs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val candidates = listOfNotNull(
                song.localFilePath?.takeIf { it.isNotBlank() },
                song.resolvedStreamUrl?.takeIf { it.isNotBlank() },
                song.externalUrl?.takeIf { DownloadFolderManager.isContentUri(it) || it.startsWith("/") || it.startsWith("file://") }
            )
            var sourceSet = false
            for (candidate in candidates) {
                if (sourceSet) break
                sourceSet = runCatching {
                    when {
                        DownloadFolderManager.isContentUri(candidate) -> {
                            retriever.setDataSource(context, Uri.parse(candidate))
                            true
                        }
                        candidate.startsWith("http://") || candidate.startsWith("https://") -> {
                            retriever.setDataSource(candidate, emptyMap())
                            true
                        }
                        else -> {
                            val cleanPath = candidate.removePrefix("file://")
                            val f = File(cleanPath)
                            if (f.exists() && f.canRead()) {
                                retriever.setDataSource(cleanPath)
                                true
                            } else {
                                false
                            }
                        }
                    }
                }.getOrDefault(false)
            }
            if (!sourceSet) return null
            val timeUs = (positionMs.coerceAtLeast(0L)) * 1000L
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
