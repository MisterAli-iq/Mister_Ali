package com.example.montage

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.addons.AddonIsolationRuntime
import com.example.addons.AppAddonId
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

enum class StudioFontSource {
    BUNDLED,
    DOWNLOADABLE,
    DEVICE_IMPORTED
}

data class StudioFontEntry(
    val id: String,
    val arabicName: String,
    val styleTagArabic: String,
    val source: StudioFontSource,
    val builtInFont: MontageArabicFont? = null,
    val downloadUrl: String? = null,
    val fallbackUrl: String? = null,
    val localFilePath: String = "",
    val isReady: Boolean = false,
    val sizeBytes: Long = 0L
) {
    val isCustomOrDownloaded: Boolean
        get() = source != StudioFontSource.BUNDLED
}

data class FontDownloadProgress(
    val fontId: String,
    val bytesDownloaded: Long,
    val totalBytes: Long
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val percent: Int
        get() = (fraction * 100f).toInt().coerceIn(0, 100)
}

/**
 * Manages built-in, downloadable online Arabic/display fonts, and user-imported device fonts (.ttf/.otf)
 * for the isolated Pro Montage & Design Studio.
 *
 * - Real HTTP downloads from official open-source Google Fonts repositories (with jsDelivr mirror fallback),
 *   strictly validated for TrueType/OpenType binary headers & Android Typeface loadability.
 * - Play-Policy compliant device font import via Storage Access Framework (`OpenDocument` URI).
 * - Thread-safe FontFamily & Typeface caches for smooth live Compose preview and Bitmap/Video export.
 */
object MontageFontManager {

    private const val FONTS_ROOT_DIR = "montage_fonts"
    private const val DOWNLOADED_DIR = "downloaded"
    private const val CUSTOM_DIR = "custom"
    private const val CUSTOM_INDEX_FILE = "custom_fonts_index.json"

    private val composeFontCache = ConcurrentHashMap<String, FontFamily>()
    private val androidTypefaceCache = ConcurrentHashMap<String, Typeface>()

    private data class RemoteFontSpec(
        val id: String,
        val arabicName: String,
        val styleTagArabic: String,
        val repoPath: String
    ) {
        val primaryUrl: String
            get() = "https://raw.githubusercontent.com/google/fonts/main/$repoPath"
        val mirrorUrl: String
            get() = "https://cdn.jsdelivr.net/gh/google/fonts@main/$repoPath"
    }

    private val remoteCatalog = listOf(
        RemoteFontSpec("almarai", "المراعي", "حديث وواضح", "ofl/almarai/Almarai-Bold.ttf"),
        RemoteFontSpec("el_messiri", "المسيري", "فني أنيق", "ofl/elmessiri/static/ElMessiri-Bold.ttf"),
        RemoteFontSpec("aref_ruqaa", "عارف رقعة", "خط الرقعة", "ofl/arefruqaa/ArefRuqaa-Bold.ttf"),
        RemoteFontSpec("lalezar", "لاله زار", "عناوين عريضة", "ofl/lalezar/Lalezar-Regular.ttf"),
        RemoteFontSpec("lateef", "لطيف", "نسخ تقليدي", "ofl/lateef/Lateef-Bold.ttf"),
        RemoteFontSpec("marhey", "مرحي", "إبداعي مرح", "ofl/marhey/static/Marhey-Bold.ttf"),
        RemoteFontSpec("harmattan", "هارماتان", "مثالي للترجمة", "ofl/harmattan/Harmattan-Bold.ttf"),
        RemoteFontSpec("rakkas", "رقاص", "فني بارز", "ofl/rakkas/Rakkas-Regular.ttf"),
        RemoteFontSpec("scheherazade_new", "شهرزاد", "تراثي أصيل", "ofl/scheherazadenew/ScheherazadeNew-Bold.ttf"),
        RemoteFontSpec("ibm_plex_arabic", "IBM عربي", "احترافي عصري", "ofl/ibmplexsansarabic/IBMPlexSansArabic-Bold.ttf"),
        RemoteFontSpec("rubik", "روبيك", "هندسي جريء", "ofl/rubik/static/Rubik-Bold.ttf"),
        RemoteFontSpec("noto_kufi", "نوتو كوفي", "كوفي للعناوين", "ofl/notokufiarabic/static/NotoKufiArabic-Bold.ttf")
    )

    private fun rootDir(context: Context): File =
        File(context.applicationContext.filesDir, FONTS_ROOT_DIR).apply { if (!exists()) mkdirs() }

    private fun downloadedDir(context: Context): File =
        File(rootDir(context), DOWNLOADED_DIR).apply { if (!exists()) mkdirs() }

    private fun customDir(context: Context): File =
        File(rootDir(context), CUSTOM_DIR).apply { if (!exists()) mkdirs() }

    private fun customIndexFile(context: Context): File =
        File(rootDir(context), CUSTOM_INDEX_FILE)

    /**
     * Returns ALL fonts: Bundled + Device-Imported + Downloadable catalog (with real ready status & disk size).
     */
    fun getAllFonts(context: Context): List<StudioFontEntry> {
        val bundled = MontageArabicFont.entries.map { f ->
            StudioFontEntry(
                id = "builtin_${f.key}",
                arabicName = f.arabicLabel,
                styleTagArabic = "مدمج",
                source = StudioFontSource.BUNDLED,
                builtInFont = f,
                isReady = true
            )
        }
        val imported = loadCustomDeviceFonts(context)
        val dlDir = downloadedDir(context)
        val downloadable = remoteCatalog.map { spec ->
            val target = File(dlDir, "${spec.id}.ttf")
            val exists = target.exists() && target.length() > 1_024L
            StudioFontEntry(
                id = spec.id,
                arabicName = spec.arabicName,
                styleTagArabic = spec.styleTagArabic,
                source = StudioFontSource.DOWNLOADABLE,
                downloadUrl = spec.primaryUrl,
                fallbackUrl = spec.mirrorUrl,
                localFilePath = if (exists) target.absolutePath else "",
                isReady = exists,
                sizeBytes = if (exists) target.length() else 0L
            )
        }
        return bundled + imported + downloadable
    }

    /**
     * Returns only fonts immediately usable right now (Bundled + Already-Downloaded + Imported from Device).
     */
    fun getReadyFonts(context: Context): List<StudioFontEntry> =
        getAllFonts(context).filter { it.isReady }

    /**
     * Downloads a font from the real open-source catalog on the isolated montage dispatcher,
     * validates the TrueType/OpenType binary header, and saves it locally.
     */
    suspend fun downloadFontAsync(
        context: Context,
        fontId: String,
        onProgress: (FontDownloadProgress) -> Unit = {}
    ): Result<StudioFontEntry> = withContext(AddonIsolationRuntime.dispatcherFor(AppAddonId.PRO_MONTAGE_STUDIO)) {
        val spec = remoteCatalog.firstOrNull { it.id == fontId }
            ?: return@withContext Result.failure(IllegalArgumentException("الخط المطلوب غير موجود"))

        val destFile = File(downloadedDir(context), "${spec.id}.ttf")
        val tmpFile = File(downloadedDir(context), "${spec.id}.ttf.part")

        val urls = listOf(spec.primaryUrl, spec.mirrorUrl)
        var lastError: Throwable? = null

        for (urlString in urls) {
            try {
                if (tmpFile.exists()) tmpFile.delete()
                val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 25_000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "MR-Tubi-MontageStudio/1.0")
                }
                val code = connection.responseCode
                if (code !in 200..299) {
                    connection.disconnect()
                    lastError = IllegalStateException("HTTP $code")
                    continue
                }
                val totalBytes = connection.contentLengthLong.coerceAtLeast(0L)
                var downloaded = 0L
                val buffer = ByteArray(8192)
                connection.inputStream.use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(FontDownloadProgress(fontId, downloaded, totalBytes.coerceAtLeast(downloaded)))
                        }
                        output.flush()
                    }
                }
                connection.disconnect()

                if (!isValidFontBinary(tmpFile)) {
                    tmpFile.delete()
                    lastError = IllegalStateException("ملف الخط الذي تم تنزيله غير صالح")
                    continue
                }

                // Verify Android can parse the font cleanly
                val verified = runCatching { Typeface.createFromFile(tmpFile) }.getOrNull()
                if (verified == null) {
                    tmpFile.delete()
                    lastError = IllegalStateException("تعذر قراءة ملف الخط على الجهاز")
                    continue
                }

                if (destFile.exists()) destFile.delete()
                if (!tmpFile.renameTo(destFile)) {
                    tmpFile.copyTo(destFile, overwrite = true)
                    tmpFile.delete()
                }
                invalidateCacheFor(destFile.absolutePath)
                onProgress(FontDownloadProgress(fontId, destFile.length(), destFile.length()))

                return@withContext Result.success(
                    StudioFontEntry(
                        id = spec.id,
                        arabicName = spec.arabicName,
                        styleTagArabic = spec.styleTagArabic,
                        source = StudioFontSource.DOWNLOADABLE,
                        downloadUrl = spec.primaryUrl,
                        fallbackUrl = spec.mirrorUrl,
                        localFilePath = destFile.absolutePath,
                        isReady = true,
                        sizeBytes = destFile.length()
                    )
                )
            } catch (e: Throwable) {
                runCatching { tmpFile.delete() }
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("تعذر تنزيل الخط — تحقق من الاتصال بالإنترنت"))
    }

    /**
     * Imports a user-selected `.ttf` or `.otf` font from device storage via SAF URI (zero storage permissions).
     */
    suspend fun importFontFromUri(
        context: Context,
        uri: Uri,
        explicitDisplayName: String? = null
    ): Result<StudioFontEntry> = withContext(AddonIsolationRuntime.dispatcherFor(AppAddonId.PRO_MONTAGE_STUDIO)) {
        runCatching {
            val rawFileName = explicitDisplayName?.takeIf { it.isNotBlank() }
                ?: queryUriFileName(context, uri).ifBlank { "خط مخصص" }
            val ext = when {
                rawFileName.endsWith(".otf", ignoreCase = true) -> ".otf"
                else -> ".ttf"
            }
            val cleanDisplayName = rawFileName
                .substringBeforeLast('.')
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
                .ifBlank { "خط مخصص" }
                .take(36)

            val id = "custom_${System.currentTimeMillis()}"
            val destFile = File(customDir(context), "$id$ext")

            val inputStream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("تعذر فتح ملف الخط المختار")

            inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > 25L * 1024L * 1024L) {
                            throw IllegalStateException("حجم ملف الخط كبير جداً (الحد الأقصى 25 MB)")
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }

            if (!isValidFontBinary(destFile)) {
                destFile.delete()
                throw IllegalArgumentException("الملف المختار ليس خطاً صالحاً (يرجى اختيار ملف TTF أو OTF)")
            }

            val entry = StudioFontEntry(
                id = id,
                arabicName = cleanDisplayName,
                styleTagArabic = "من ملفات الجهاز",
                source = StudioFontSource.DEVICE_IMPORTED,
                localFilePath = destFile.absolutePath,
                isReady = true,
                sizeBytes = destFile.length()
            )
            saveCustomDeviceFontRecord(context, entry)
            invalidateCacheFor(destFile.absolutePath)
            entry
        }
    }

    /**
     * Deletes a downloaded or device-imported font from local storage.
     */
    fun deleteFont(context: Context, entry: StudioFontEntry): Boolean {
        if (entry.source == StudioFontSource.BUNDLED) return false
        val path = entry.localFilePath
        if (path.isNotBlank()) {
            runCatching { File(path).delete() }
            invalidateCacheFor(path)
        }
        if (entry.source == StudioFontSource.DEVICE_IMPORTED) {
            val remaining = loadCustomDeviceFonts(context).filterNot { it.id == entry.id }
            persistCustomFontsIndex(context, remaining)
        }
        return true
    }

    /**
     * Resolves a Jetpack Compose [FontFamily] from either a custom/downloaded TTF/OTF file or bundled fallback.
     */
    fun resolveComposeFontFamily(
        builtInFont: MontageArabicFont,
        customFontPath: String
    ): FontFamily {
        val cleanPath = customFontPath.trim()
        if (cleanPath.isNotBlank()) {
            composeFontCache[cleanPath]?.let { return it }
            val file = File(cleanPath)
            if (file.exists() && file.length() > 16L) {
                val loaded = runCatching {
                    FontFamily(Font(file = file, weight = FontWeight.Normal))
                }.getOrNull()
                if (loaded != null) {
                    composeFontCache[cleanPath] = loaded
                    return loaded
                }
            }
        }
        return builtInFont.toComposeFontFamily()
    }

    /**
     * Resolves an Android [Typeface] for Canvas/Bitmap export from either a custom/downloaded TTF/OTF file or bundled fallback.
     */
    fun resolveAndroidTypeface(
        context: Context,
        builtInFont: MontageArabicFont,
        customFontPath: String
    ): Typeface {
        val cleanPath = customFontPath.trim()
        if (cleanPath.isNotBlank()) {
            androidTypefaceCache[cleanPath]?.let { return it }
            val file = File(cleanPath)
            if (file.exists() && file.length() > 16L) {
                val loaded = runCatching { Typeface.createFromFile(file) }.getOrNull()
                if (loaded != null) {
                    androidTypefaceCache[cleanPath] = loaded
                    return loaded
                }
            }
        }
        return MontageBitmapAndExportEngine.loadArabicTypeface(context, builtInFont)
    }

    /**
     * Checks TrueType (`00 01 00 00`, `true`), OpenType (`OTTO`), or TrueType Collection (`ttcf`) magic header.
     */
    fun isValidFontBinary(file: File): Boolean {
        if (!file.exists() || file.length() < 16L) return false
        return runCatching {
            val header = ByteArray(4)
            file.inputStream().use { it.read(header) }
            val isTtf = header[0] == 0x00.toByte() && header[1] == 0x01.toByte() &&
                header[2] == 0x00.toByte() && header[3] == 0x00.toByte()
            val tag = String(header, Charsets.US_ASCII)
            isTtf || tag == "OTTO" || tag == "true" || tag == "ttcf"
        }.getOrDefault(false)
    }

    private fun invalidateCacheFor(path: String) {
        composeFontCache.remove(path)
        androidTypefaceCache.remove(path)
    }

    private fun loadCustomDeviceFonts(context: Context): List<StudioFontEntry> {
        val idxFile = customIndexFile(context)
        if (!idxFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(idxFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val path = o.optString("localFilePath")
                    val f = File(path)
                    if (path.isNotBlank() && f.exists() && f.length() > 16L) {
                        add(
                            StudioFontEntry(
                                id = o.optString("id"),
                                arabicName = o.optString("arabicName", "خط مخصص"),
                                styleTagArabic = "من ملفات الجهاز",
                                source = StudioFontSource.DEVICE_IMPORTED,
                                localFilePath = path,
                                isReady = true,
                                sizeBytes = f.length()
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveCustomDeviceFontRecord(context: Context, entry: StudioFontEntry) {
        val current = loadCustomDeviceFonts(context).filterNot { it.id == entry.id }
        persistCustomFontsIndex(context, listOf(entry) + current)
    }

    private fun persistCustomFontsIndex(context: Context, entries: List<StudioFontEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("arabicName", e.arabicName)
                put("localFilePath", e.localFilePath)
                put("sizeBytes", e.sizeBytes)
            })
        }
        runCatching {
            val target = customIndexFile(context)
            val tmp = File(target.parentFile, "${target.name}.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(arr.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    private fun queryUriFileName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: ""
    }
}
