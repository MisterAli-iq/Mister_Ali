package com.example.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.example.R
import java.io.File
import java.io.FileInputStream

data class CustomDownloadFolderSetup(
    val treeUri: String,
    val appFolderName: String,
    val displayLabel: String,
    val appFolderDocId: String,
    val videoFolderDocId: String,
    val audioFolderDocId: String
)

data class CustomFolderVideoEntry(
    val documentId: String,
    val documentUri: String,
    val displayName: String,
    val title: String,
    val sizeBytes: Long,
    val sizeFormatted: String,
    val lastModifiedMs: Long,
    val mimeType: String,
    val folderName: String = "",
    val isAudio: Boolean = false
)

/**
 * Manages user-selected unified download storage via Android Storage Access Framework (SAF)
 * with zero broad storage permissions. Automatically creates:
 *   <Selected Folder>/<App Name>/الفيديو
 *   <Selected Folder>/<App Name>/الصوت
 */
object DownloadFolderManager {

    private const val TAG = "DownloadFolderManager"
    const val VIDEO_SUBFOLDER_NAME = "الفيديو"
    const val AUDIO_SUBFOLDER_NAME = "الصوت"
    const val CUSTOM_FOLDER_DOWNLOAD_ID_PREFIX = "custom_dl_folder_"
    private const val FALLBACK_APP_FOLDER_NAME = "Mr. Tubi"
    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "webm", "mov", "m4v", "avi", "3gp", "ts", "flv", "wmv", "mpeg", "mpg"
    )
    private val AUDIO_EXTENSIONS = setOf(
        "mp3", "m4a", "aac", "ogg", "opus", "wav", "flac", "wma", "amr", "webm"
    )

    fun candidateAppFolderNames(context: Context): Set<String> {
        val resolved = resolveAppFolderName(context)
        return linkedSetOf(
            resolved,
            FALLBACK_APP_FOLDER_NAME,
            "✪Mr. Tubi",
            "Mr. Tubi"
        ).map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }

    fun isAppFolderName(name: String?, appFolderNames: Set<String>): Boolean {
        val clean = name?.trim().orEmpty()
        if (clean.isBlank()) return false
        return appFolderNames.any { it.equals(clean, ignoreCase = true) }
    }

    fun isVideoSubfolderName(name: String?): Boolean {
        val clean = name?.trim().orEmpty()
        return clean.equals(VIDEO_SUBFOLDER_NAME, ignoreCase = true) ||
            clean.equals("Video", ignoreCase = true) ||
            clean.equals("فيديو", ignoreCase = true)
    }

    fun isAudioSubfolderName(name: String?): Boolean {
        val clean = name?.trim().orEmpty()
        return clean.equals(AUDIO_SUBFOLDER_NAME, ignoreCase = true) ||
            clean.equals("Audio", ignoreCase = true) ||
            clean.equals("صوت", ignoreCase = true)
    }

    /**
     * Checks whether a file path or SAF/file URI resides strictly inside the app's Video folder
     * (`<AppName>/الفيديو`, `<AppName>/Video`, internal `filesDir/Video`, or legacy `Download/Video`).
     * Files in the parent Download root or any unrelated phone folder (DCIM, WhatsApp, Movies, etc.)
     * strictly return false.
     */
    fun isPathInAppVideoSubfolder(
        context: Context,
        pathOrUri: String?,
        folderNameHint: String = ""
    ): Boolean {
        val raw = pathOrUri?.trim().orEmpty()
        if (raw.isBlank()) return false
        val decoded = decodePathSegments(raw, includeLastSegment = false)
        if (isInternalAppSubdir(context, raw, "Video")) return true
        val appNames = candidateAppFolderNames(context)
        if (hasAppSubfolderChain(decoded, appNames, ::isVideoSubfolderName)) return true
        // Also support legacy public Downloads/Video exports (e.g. /Download/Video/foo_full_video.mp4)
        if (hasDownloadsSubfolderChain(decoded, ::isVideoSubfolderName)) return true
        // Fallback when only a composite folder label like "<AppName> / الفيديو" is stored with opaque content URI
        if (folderNameHint.isNotBlank() && isContentUri(raw) && !raw.contains("%2F", ignoreCase = true)) {
            val hintParts = folderNameHint.split('/', '\\').map { it.trim() }.filter { it.isNotBlank() }
            if (hasAppSubfolderChain(hintParts, appNames, ::isVideoSubfolderName)) return true
        }
        return false
    }

    /**
     * Strict gate for the Downloads section:
     * - Completed local videos (FULL_VIDEO) are displayed ONLY when they reside strictly inside the Video folder.
     * - Audio downloads (AUDIO_ONLY), cloud-only sync entries, and active/in-progress downloads remain unaffected.
     */
    fun isDownloadVideoAllowedInDownloads(
        context: Context,
        downloadType: String,
        status: String,
        localFilePath: String,
        folderName: String,
        isCloudOnly: Boolean = false
    ): Boolean {
        if (isCloudOnly) return true
        if (downloadType.equals("AUDIO_ONLY", ignoreCase = true)) return true
        if (status.isNotBlank() && !status.equals("COMPLETED", ignoreCase = true)) return true
        return isPathInAppVideoSubfolder(context, localFilePath, folderName)
    }

    /**
     * Checks whether a directory path (such as MediaStore `RELATIVE_PATH`, e.g. `Download/✪Mr. Tubi/الفيديو/`)
     * represents the app's Video folder.
     */
    fun isDirectoryPathInAppVideoSubfolder(
        context: Context,
        dirPath: String?
    ): Boolean {
        val raw = dirPath?.trim().orEmpty()
        if (raw.isBlank()) return false
        val segments = decodePathSegments(raw, includeLastSegment = true)
        val appNames = candidateAppFolderNames(context)
        return hasAppSubfolderChain(segments, appNames, ::isVideoSubfolderName) ||
            hasDownloadsSubfolderChain(segments, ::isVideoSubfolderName)
    }

    /**
     * Checks whether a file path or SAF/file URI resides strictly inside the app's Audio folder
     * (`<AppName>/الصوت`, `<AppName>/Audio`, internal `filesDir/Audio`, or legacy `Download/Audio`).
     */
    fun isPathInAppAudioSubfolder(
        context: Context,
        pathOrUri: String?,
        folderNameHint: String = ""
    ): Boolean {
        val raw = pathOrUri?.trim().orEmpty()
        if (raw.isBlank()) return false
        val decoded = decodePathSegments(raw, includeLastSegment = false)
        if (isInternalAppSubdir(context, raw, "Audio")) return true
        val appNames = candidateAppFolderNames(context)
        if (hasAppSubfolderChain(decoded, appNames, ::isAudioSubfolderName)) return true
        if (hasDownloadsSubfolderChain(decoded, ::isAudioSubfolderName)) return true
        if (folderNameHint.isNotBlank() && isContentUri(raw) && !raw.contains("%2F", ignoreCase = true)) {
            val hintParts = folderNameHint.split('/', '\\').map { it.trim() }.filter { it.isNotBlank() }
            if (hasAppSubfolderChain(hintParts, appNames, ::isAudioSubfolderName)) return true
        }
        return false
    }

    private fun isInternalAppSubdir(context: Context, rawPath: String, subDirName: String): Boolean {
        val normalized = rawPath.removePrefix("file://").replace('\\', '/')
        val internalTarget = File(context.applicationContext.filesDir, subDirName).absolutePath.replace('\\', '/')
        if (normalized.startsWith("$internalTarget/", ignoreCase = true)) return true
        val extTarget = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
            ?.let { File(it, subDirName).absolutePath.replace('\\', '/') }
        if (!extTarget.isNullOrBlank() && normalized.startsWith("$extTarget/", ignoreCase = true)) return true
        return false
    }

    private fun decodePathSegments(rawPath: String, includeLastSegment: Boolean): List<String> {
        val decodedOnce = runCatching { Uri.decode(rawPath) }.getOrDefault(rawPath)
        val decoded = runCatching { Uri.decode(decodedOnce) }.getOrDefault(decodedOnce)
        val withoutScheme = decoded
            .removePrefix("file://")
            .substringAfter("/document/", decoded.removePrefix("file://"))
        val rawParts = withoutScheme
            .replace('\\', '/')
            .split('/')
            .flatMap { part ->
                // Split SAF primary:Download/foo into ["primary", "Download", "foo"]
                if (part.contains(':')) part.split(':') else listOf(part)
            }
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return if (includeLastSegment || rawParts.size <= 1) {
            rawParts
        } else {
            rawParts.dropLast(1)
        }
    }

    private fun hasAppSubfolderChain(
        dirSegments: List<String>,
        appNames: Set<String>,
        subMatcher: (String) -> Boolean
    ): Boolean {
        for (i in 0 until dirSegments.size - 1) {
            if (isAppFolderName(dirSegments[i], appNames) && subMatcher(dirSegments[i + 1])) {
                return true
            }
        }
        return false
    }

    private fun hasDownloadsSubfolderChain(
        dirSegments: List<String>,
        subMatcher: (String) -> Boolean
    ): Boolean {
        for (i in 0 until dirSegments.size - 1) {
            val parent = dirSegments[i]
            val isDownloadRoot = parent.equals("Download", ignoreCase = true) ||
                parent.equals("Downloads", ignoreCase = true)
            if (isDownloadRoot && subMatcher(dirSegments[i + 1])) {
                return true
            }
        }
        return false
    }

    fun isCustomFolderSyncedDownloadId(downloadId: String?): Boolean =
        !downloadId.isNullOrBlank() && downloadId.startsWith(CUSTOM_FOLDER_DOWNLOAD_ID_PREFIX)

    fun buildStableFolderDownloadId(uriOrPath: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-1")
            .digest(uriOrPath.trim().toByteArray(Charsets.UTF_8))
        val hex = digest.take(10).joinToString("") { "%02x".format(it) }
        return "$CUSTOM_FOLDER_DOWNLOAD_ID_PREFIX$hex"
    }

    fun resolveAppFolderName(context: Context): String {
        val raw = runCatching { context.getString(R.string.app_name) }.getOrNull().orEmpty()
        val sanitized = raw
            .replace(Regex("[\\\\/:*?\"<>|]"), "")
            .trim()
        return sanitized.ifBlank { FALLBACK_APP_FOLDER_NAME }
    }

    fun isContentUri(path: String?): Boolean =
        !path.isNullOrBlank() && path.trim().startsWith("content://", ignoreCase = true)

    fun toPlayableUriString(path: String?): String {
        val clean = path?.trim().orEmpty()
        if (clean.isBlank()) return ""
        return when {
            clean.startsWith("content://", ignoreCase = true) -> clean
            clean.startsWith("file://", ignoreCase = true) -> clean
            clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true) -> clean
            else -> Uri.fromFile(File(clean)).toString()
        }
    }

    fun mediaExistsAndNonEmpty(context: Context, path: String?): Boolean {
        val clean = path?.trim().orEmpty()
        if (clean.isBlank()) return false
        if (isContentUri(clean)) {
            return runCatching {
                val uri = Uri.parse(clean)
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    afd.length != 0L
                } ?: context.contentResolver.query(
                    uri,
                    arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    cursor.moveToFirst()
                } ?: false
            }.getOrDefault(false)
        }
        val file = File(clean.removePrefix("file://"))
        return file.exists() && file.length() > 0L
    }

    fun deleteMediaAtPath(context: Context, path: String?): Boolean {
        val clean = path?.trim().orEmpty()
        if (clean.isBlank()) return false
        if (isContentUri(clean)) {
            return runCatching {
                DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(clean))
            }.getOrDefault(false)
        }
        return runCatching {
            val f = File(clean.removePrefix("file://"))
            if (f.exists()) f.delete() else false
        }.getOrDefault(false)
    }

    fun renameMediaAtPath(context: Context, path: String, newDisplayName: String): String? {
        val clean = path.trim()
        if (clean.isBlank() || newDisplayName.isBlank()) return null
        if (isContentUri(clean)) {
            return runCatching {
                DocumentsContract.renameDocument(
                    context.contentResolver,
                    Uri.parse(clean),
                    newDisplayName
                )?.toString()
            }.getOrNull()
        }
        val oldFile = File(clean)
        if (!oldFile.exists()) return null
        val parent = oldFile.parentFile ?: return null
        val destFile = File(parent, newDisplayName)
        if (destFile.absolutePath == oldFile.absolutePath) return oldFile.absolutePath
        if (destFile.exists()) destFile.delete()
        return if (oldFile.renameTo(destFile)) destFile.absolutePath else null
    }

    /**
     * Local filesystem helper mirroring the exact app-name + Video/Audio subfolder hierarchy.
     */
    fun ensureFolderStructureOnFileSystem(
        rootDir: File,
        appFolderName: String = FALLBACK_APP_FOLDER_NAME
    ): Triple<File, File, File> {
        val safeAppName = appFolderName
            .replace(Regex("[\\\\/:*?\"<>|]"), "")
            .trim()
            .ifBlank { FALLBACK_APP_FOLDER_NAME }
        val appDir = File(rootDir, safeAppName).apply { if (!exists()) mkdirs() }
        val videoDir = File(appDir, VIDEO_SUBFOLDER_NAME).apply { if (!exists()) mkdirs() }
        val audioDir = File(appDir, AUDIO_SUBFOLDER_NAME).apply { if (!exists()) mkdirs() }
        return Triple(appDir, videoDir, audioDir)
    }

    /**
     * Persists SAF READ/WRITE permissions on [treeUri] and immediately creates:
     *   <Picked Folder>/<App Name>/الفيديو
     *   <Picked Folder>/<App Name>/الصوت
     */
    fun prepareCustomDownloadLocation(context: Context, treeUri: Uri): CustomDownloadFolderSetup? {
        val resolver = context.contentResolver
        val rwFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { resolver.takePersistableUriPermission(treeUri, rwFlags) }
            .onFailure {
                runCatching {
                    resolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }

        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return null
        val preferredAppName = resolveAppFolderName(context)
        val appFolder = findOrCreateSubfolder(
            resolver = resolver,
            treeUri = treeUri,
            parentDocId = rootDocId,
            desiredName = preferredAppName,
            fallbackName = FALLBACK_APP_FOLDER_NAME
        ) ?: return null

        val (appDocId, actualAppFolderName) = appFolder
        val videoDocId = findOrCreateSubfolder(
            resolver = resolver,
            treeUri = treeUri,
            parentDocId = appDocId,
            desiredName = VIDEO_SUBFOLDER_NAME,
            fallbackName = "Video"
        )?.first ?: return null

        val audioDocId = findOrCreateSubfolder(
            resolver = resolver,
            treeUri = treeUri,
            parentDocId = appDocId,
            desiredName = AUDIO_SUBFOLDER_NAME,
            fallbackName = "Audio"
        )?.first ?: return null

        val pickedFolderLabel = extractFolderDisplayName(resolver, treeUri, rootDocId)
        val displayLabel = if (pickedFolderLabel.equals(actualAppFolderName, ignoreCase = true)) {
            actualAppFolderName
        } else {
            "$pickedFolderLabel / $actualAppFolderName"
        }

        return CustomDownloadFolderSetup(
            treeUri = treeUri.toString(),
            appFolderName = actualAppFolderName,
            displayLabel = displayLabel,
            appFolderDocId = appDocId,
            videoFolderDocId = videoDocId,
            audioFolderDocId = audioDocId
        )
    }

    fun saveFileToCustomDownloadFolder(
        context: Context,
        treeUriString: String,
        sourceFile: File,
        displayFileName: String,
        mimeType: String,
        isAudio: Boolean
    ): Uri? {
        if (treeUriString.isBlank() || !sourceFile.exists() || sourceFile.length() <= 0L) return null
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return null
        val setup = prepareCustomDownloadLocation(context, treeUri) ?: return null
        val targetFolderDocId = if (isAudio) setup.audioFolderDocId else setup.videoFolderDocId
        val targetFolderUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, targetFolderDocId)
        val resolver = context.contentResolver

        // Remove any prior copy with the exact same display name in that folder
        findExistingDocumentId(resolver, treeUri, targetFolderDocId, displayFileName)?.let { oldDocId ->
            runCatching {
                DocumentsContract.deleteDocument(
                    resolver,
                    DocumentsContract.buildDocumentUriUsingTree(treeUri, oldDocId)
                )
            }
        }

        val createdUri = runCatching {
            DocumentsContract.createDocument(
                resolver,
                targetFolderUri,
                mimeType.ifBlank { if (isAudio) "audio/mp4" else "video/mp4" },
                displayFileName
            )
        }.onFailure { e ->
            Log.w(TAG, "createDocument failed in SAF folder: ${e.message}")
        }.getOrNull() ?: return null

        return try {
            val outStream = resolver.openOutputStream(createdUri, "wt")
                ?: resolver.openOutputStream(createdUri)
                ?: throw IllegalStateException("Unable to open SAF output stream")
            outStream.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out)
                }
                out.flush()
            }
            createdUri
        } catch (e: Exception) {
            Log.w(TAG, "Failed writing file to custom download folder: ${e.message}")
            runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
            null
        }
    }

    private fun findOrCreateSubfolder(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String,
        desiredName: String,
        fallbackName: String? = null
    ): Pair<String, String>? {
        findExistingSubfolder(resolver, treeUri, parentDocId, desiredName)?.let { return it }
        if (!fallbackName.isNullOrBlank() && !fallbackName.equals(desiredName, ignoreCase = true)) {
            findExistingSubfolder(resolver, treeUri, parentDocId, fallbackName)?.let { return it }
        }

        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val createdPrimary = runCatching {
            DocumentsContract.createDocument(
                resolver,
                parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                desiredName
            )
        }.getOrNull()
        if (createdPrimary != null) {
            val docId = runCatching { DocumentsContract.getDocumentId(createdPrimary) }.getOrNull()
            if (!docId.isNullOrBlank()) return docId to desiredName
        }

        if (!fallbackName.isNullOrBlank() && !fallbackName.equals(desiredName, ignoreCase = true)) {
            val createdFallback = runCatching {
                DocumentsContract.createDocument(
                    resolver,
                    parentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    fallbackName
                )
            }.getOrNull()
            if (createdFallback != null) {
                val docId = runCatching { DocumentsContract.getDocumentId(createdFallback) }.getOrNull()
                if (!docId.isNullOrBlank()) return docId to fallbackName
            }
        }
        return null
    }

    private fun findExistingSubfolder(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String,
        folderName: String
    ): Pair<String, String>? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        return runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                    if (!docId.isNullOrBlank() &&
                        mime == DocumentsContract.Document.MIME_TYPE_DIR &&
                        name != null &&
                        name.trim().equals(folderName.trim(), ignoreCase = true)
                    ) {
                        return docId to name.trim()
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun findExistingDocumentId(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String,
        displayName: String
    ): String? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        return runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    if (!docId.isNullOrBlank() && name != null && name.equals(displayName, ignoreCase = true)) {
                        return docId
                    }
                }
                null
            }
        }.getOrNull()
    }

    fun extractFolderDisplayName(resolver: ContentResolver, treeUri: Uri, docId: String): String {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        runCatching {
            resolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) return name.trim()
                }
            }
        }
        return docId.substringAfterLast(':').substringAfterLast('/').ifBlank { "التخزين المحدد" }
    }

    /**
     * Scans ONLY the app's dedicated Video and Audio subfolders inside the user-selected custom
     * download folder (`<App Name>/الفيديو` for videos, `<App Name>/الصوت` for audio) using SAF
     * with zero broad storage permissions. Files outside these two app subfolders are never included.
     */
    fun scanVideosInCustomDownloadFolder(
        context: Context,
        treeUriString: String,
        maxDepth: Int = 4,
        maxVideos: Int = 400
    ): List<CustomFolderVideoEntry> {
        val cleanTree = treeUriString.trim()
        if (cleanTree.isBlank()) return emptyList()
        val appNames = candidateAppFolderNames(context)

        // Support local filesystem paths too (e.g., unit/Robolectric tests or direct folder URIs)
        if (!isContentUri(cleanTree)) {
            val dir = File(cleanTree.removePrefix("file://"))
            return if (dir.exists() && dir.isDirectory) {
                scanVideosInDirectory(
                    rootDir = dir,
                    maxDepth = maxDepth,
                    maxVideos = maxVideos,
                    appFolderNames = appNames
                )
            } else {
                emptyList()
            }
        }

        val treeUri = runCatching { Uri.parse(cleanTree) }.getOrNull() ?: return emptyList()
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return emptyList()
        val resolver = context.contentResolver
        val rootFolderLabel = extractFolderDisplayName(resolver, treeUri, rootDocId)

        // Locate strictly the app folder (<App Name> or Mr. Tubi) or a directly picked Video subfolder; never scan parent or sibling folders
        val pickedVideoDirectly = isVideoSubfolderName(rootFolderLabel)
        val appPair: Pair<String, String>? = when {
            pickedVideoDirectly -> null
            isAppFolderName(rootFolderLabel, appNames) -> rootDocId to rootFolderLabel
            else -> {
                val foundApp = appNames.firstNotNullOfOrNull { candidate ->
                    findExistingSubfolder(resolver, treeUri, rootDocId, candidate)
                } ?: return emptyList()
                val label = if (rootFolderLabel.isBlank()) foundApp.second else "$rootFolderLabel / ${foundApp.second}"
                foundApp.first to label
            }
        }

        val results = mutableListOf<CustomFolderVideoEntry>()
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        // Helper that scans a single dedicated media subfolder (Video-only OR Audio-only)
        fun scanTypedSubfolder(startDocId: String, startLabel: String, scanAudio: Boolean) {
            val visitedDirs = HashSet<String>()
            val queue = ArrayDeque<Triple<String, Int, String>>()
            queue.add(Triple(startDocId, 0, startLabel))
            visitedDirs.add(startDocId)

            while (queue.isNotEmpty() && results.size < maxVideos) {
                val (dirDocId, depth, currentFolderLabel) = queue.removeFirst()
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirDocId)
                runCatching {
                    resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                        val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                        val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                        while (cursor.moveToNext() && results.size < maxVideos) {
                            val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                            if (docId.isNullOrBlank()) continue
                            val displayName = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)?.trim().orEmpty()
                            if (displayName.isBlank() || displayName.startsWith(".")) continue
                            val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null)?.trim().orEmpty()

                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                val skipOpposite = if (scanAudio) isVideoSubfolderName(displayName) else isAudioSubfolderName(displayName)
                                if (depth < maxDepth &&
                                    !displayName.equals("thumbnails", ignoreCase = true) &&
                                    !skipOpposite &&
                                    visitedDirs.add(docId)
                                ) {
                                    val nextFolderLabel = if (currentFolderLabel.isBlank()) displayName else "$currentFolderLabel / $displayName"
                                    queue.add(Triple(docId, depth + 1, nextFolderLabel))
                                }
                                continue
                            }

                            val matchesType = if (scanAudio) {
                                isAudioDocument(displayName, mime)
                            } else {
                                isVideoDocument(displayName, mime)
                            }
                            if (!matchesType) continue

                            val sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                            if (sizeBytes == 0L) continue
                            val modifiedMs = (if (modIdx >= 0) cursor.getLong(modIdx) else 0L)
                                .takeIf { it > 0L } ?: System.currentTimeMillis()
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
                            results.add(
                                CustomFolderVideoEntry(
                                    documentId = docId,
                                    documentUri = docUri,
                                    displayName = displayName,
                                    title = cleanRecognizedVideoTitle(displayName),
                                    sizeBytes = sizeBytes,
                                    sizeFormatted = formatFileSize(sizeBytes),
                                    lastModifiedMs = modifiedMs,
                                    mimeType = mime.ifBlank { if (scanAudio) "audio/mp4" else "video/mp4" },
                                    folderName = currentFolderLabel,
                                    isAudio = scanAudio
                                )
                            )
                        }
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Failed scanning app download subfolder ($dirDocId): ${err.message}")
                }
            }
        }

        if (pickedVideoDirectly) {
            val appNameLabel = resolveAppFolderName(context)
            scanTypedSubfolder(rootDocId, "$appNameLabel / $rootFolderLabel", scanAudio = false)
            return results.sortedByDescending { it.lastModifiedMs }
        }

        val (appDocId, appFolderLabel) = appPair ?: return emptyList()

        // 1. Scan videos strictly from <App Name>/الفيديو (or Video)
        val videoFolderCandidates = listOf(VIDEO_SUBFOLDER_NAME, "Video", "فيديو")
        val seenSubDocIds = HashSet<String>()
        for (candidateName in videoFolderCandidates) {
            val sub = findExistingSubfolder(resolver, treeUri, appDocId, candidateName) ?: continue
            if (seenSubDocIds.add(sub.first)) {
                scanTypedSubfolder(sub.first, "$appFolderLabel / ${sub.second}", scanAudio = false)
            }
        }

        // 2. Scan audio strictly from <App Name>/الصوت (or Audio)
        val audioFolderCandidates = listOf(AUDIO_SUBFOLDER_NAME, "Audio", "صوت")
        for (candidateName in audioFolderCandidates) {
            val sub = findExistingSubfolder(resolver, treeUri, appDocId, candidateName) ?: continue
            if (seenSubDocIds.add(sub.first)) {
                scanTypedSubfolder(sub.first, "$appFolderLabel / ${sub.second}", scanAudio = true)
            }
        }

        return results.sortedByDescending { it.lastModifiedMs }
    }

    /**
     * Scans ONLY videos from `<App Name>/الفيديو` (or `Video`) and audio from `<App Name>/الصوت`
     * (or `Audio`) inside [rootDir]. Media in [rootDir] root or any unrelated folders is ignored.
     */
    fun scanVideosInDirectory(
        rootDir: File,
        maxDepth: Int = 4,
        maxVideos: Int = 400,
        appFolderNames: Set<String> = setOf(FALLBACK_APP_FOLDER_NAME, "✪Mr. Tubi", "Mr. Tubi")
    ): List<CustomFolderVideoEntry> {
        if (!rootDir.exists() || !rootDir.isDirectory) return emptyList()

        // Locate strictly the app folder (<App Name> or Mr. Tubi)
        val appDir: File = if (isAppFolderName(rootDir.name, appFolderNames)) {
            rootDir
        } else {
            rootDir.listFiles()
                ?.firstOrNull { it.isDirectory && isAppFolderName(it.name, appFolderNames) }
                ?: return emptyList()
        }

        val appLabel = if (appDir.absolutePath == rootDir.absolutePath) {
            appDir.name.ifBlank { FALLBACK_APP_FOLDER_NAME }
        } else {
            "${rootDir.name.ifBlank { "التنزيلات" }} / ${appDir.name}"
        }

        val results = mutableListOf<CustomFolderVideoEntry>()

        fun scanTypedDir(startDir: File, startLabel: String, scanAudio: Boolean) {
            val queue = ArrayDeque<Triple<File, Int, String>>()
            queue.add(Triple(startDir, 0, startLabel))

            while (queue.isNotEmpty() && results.size < maxVideos) {
                val (dir, depth, currentFolderLabel) = queue.removeFirst()
                val children = dir.listFiles() ?: continue
                for (child in children) {
                    if (results.size >= maxVideos) break
                    val name = child.name.trim()
                    if (name.isBlank() || name.startsWith(".")) continue
                    if (child.isDirectory) {
                        val skipOpposite = if (scanAudio) isVideoSubfolderName(name) else isAudioSubfolderName(name)
                        if (depth < maxDepth &&
                            !name.equals("thumbnails", ignoreCase = true) &&
                            !skipOpposite
                        ) {
                            val nextLabel = if (currentFolderLabel.isBlank()) name else "$currentFolderLabel / $name"
                            queue.add(Triple(child, depth + 1, nextLabel))
                        }
                    } else if (child.isFile && child.length() > 0L) {
                        val matchesType = if (scanAudio) {
                            isAudioDocument(name, "")
                        } else {
                            isVideoDocument(name, "")
                        }
                        if (!matchesType) continue
                        val uriStr = Uri.fromFile(child).toString()
                        val sizeBytes = child.length()
                        val modifiedMs = child.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                        results.add(
                            CustomFolderVideoEntry(
                                documentId = child.absolutePath,
                                documentUri = uriStr,
                                displayName = name,
                                title = cleanRecognizedVideoTitle(name),
                                sizeBytes = sizeBytes,
                                sizeFormatted = formatFileSize(sizeBytes),
                                lastModifiedMs = modifiedMs,
                                mimeType = if (scanAudio) "audio/mp4" else "video/mp4",
                                folderName = currentFolderLabel,
                                isAudio = scanAudio
                            )
                        )
                    }
                }
            }
        }

        val appChildren = appDir.listFiles()?.filter { it.isDirectory }.orEmpty()
        appChildren.filter { isVideoSubfolderName(it.name) }.forEach { videoSubDir ->
            scanTypedDir(videoSubDir, "$appLabel / ${videoSubDir.name}", scanAudio = false)
        }
        appChildren.filter { isAudioSubfolderName(it.name) }.forEach { audioSubDir ->
            scanTypedDir(audioSubDir, "$appLabel / ${audioSubDir.name}", scanAudio = true)
        }

        return results.sortedByDescending { it.lastModifiedMs }
    }

    const val RECOGNIZED_FULL_VIDEO_DOWNLOAD_ID_PREFIX = "recognized_full_vid_"

    fun isRecognizedFullVideoDownloadId(downloadId: String?): Boolean =
        downloadId?.startsWith(RECOGNIZED_FULL_VIDEO_DOWNLOAD_ID_PREFIX) == true

    fun buildRecognizedFullVideoDownloadId(uriOrPath: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(uriOrPath.trim().toByteArray(Charsets.UTF_8))
        val hex = digest.take(10).joinToString("") { "%02x".format(it) }
        return "$RECOGNIZED_FULL_VIDEO_DOWNLOAD_ID_PREFIX$hex"
    }

    private val FULL_VIDEO_SUFFIX_REGEX = Regex(
        "(?i)(?:[\\s_\\-]+full[\\s_\\-]*video)(?:\\s*(?:\\(\\d+\\)|_\\d+|-\\d+))?$"
    )

    fun hasFullVideoSuffix(rawName: String?): Boolean {
        val trimmed = rawName?.trim().orEmpty()
        if (trimmed.isBlank()) return false
        val leaf = trimmed.substringAfterLast('/').substringAfterLast('\\')
        val withoutExt = stripVideoExtension(leaf).trim()
        return FULL_VIDEO_SUFFIX_REGEX.containsMatchIn(withoutExt) ||
            FULL_VIDEO_SUFFIX_REGEX.containsMatchIn(leaf)
    }

    internal fun isVideoDocument(displayName: String, mimeType: String): Boolean {
        val lowerName = displayName.lowercase()
        if (lowerName.endsWith(".part") || lowerName.endsWith(".tmp") || lowerName.endsWith(".crdownload")) {
            return false
        }
        if (hasFullVideoSuffix(displayName)) return true
        val lowerMime = mimeType.lowercase()
        if (lowerMime.startsWith("video/")) return true
        if (lowerMime.startsWith("audio/") || lowerMime.startsWith("image/")) return false
        val ext = lowerName.substringAfterLast('.', "")
        return ext in VIDEO_EXTENSIONS
    }

    internal fun isAudioDocument(displayName: String, mimeType: String): Boolean {
        val lowerName = displayName.lowercase()
        if (lowerName.endsWith(".part") || lowerName.endsWith(".tmp") || lowerName.endsWith(".crdownload")) {
            return false
        }
        val lowerMime = mimeType.lowercase()
        if (lowerMime.startsWith("audio/")) return true
        if (lowerMime.startsWith("video/") || lowerMime.startsWith("image/")) return false
        val ext = lowerName.substringAfterLast('.', "")
        return ext in AUDIO_EXTENSIONS
    }

    internal fun stripVideoExtension(displayName: String): String {
        val clean = displayName.trim()
        val dotIdx = clean.lastIndexOf('.')
        if (dotIdx <= 0) return clean.ifBlank { "فيديو" }
        val ext = clean.substring(dotIdx + 1).lowercase()
        return if (ext in VIDEO_EXTENSIONS || ext in AUDIO_EXTENSIONS) {
            clean.substring(0, dotIdx).trim().ifBlank { clean }
        } else {
            clean
        }
    }

    /**
     * Produces a clean, human-readable video/audio title by removing file extensions, `_full_video`,
     * quality suffixes, and embedded `[videoId]` markers while preserving the original title text.
     */
    fun cleanRecognizedVideoTitle(rawName: String?): String {
        val trimmed = rawName?.trim().orEmpty()
        if (trimmed.isBlank()) return "فيديو"
        var cleaned = stripVideoExtension(trimmed)
        repeat(4) {
            val next = FULL_VIDEO_SUFFIX_REGEX.replace(cleaned, "").trim()
            val next2 = FILE_SUFFIX_NOISE_REGEX.replace(next, "").trim()
            if (next2 == cleaned) return@repeat
            cleaned = next2
        }
        cleaned = cleaned.trimEnd('_', '-', ' ')
        if (cleaned.contains('_') && !cleaned.contains(' ')) {
            cleaned = cleaned.replace('_', ' ').replace(Regex("\\s+"), " ").trim()
        }
        return cleaned.ifBlank { stripVideoExtension(trimmed).ifBlank { "فيديو" } }
    }

    internal fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        val mb = bytes / (1024.0 * 1024.0)
        return when {
            gb >= 1.0 -> String.format(java.util.Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(java.util.Locale.US, "%.1f MB", mb)
            bytes >= 1024L -> "${bytes / 1024L} KB"
            else -> "$bytes B"
        }
    }

    private val ARABIC_DIACRITICS_REGEX = Regex("[\u064B-\u065F\u0670\u0640]")
    private val FILE_SUFFIX_NOISE_REGEX = Regex(
        "(?i)(?:[\\s_\\-]+(?:full_video|full-video|audio_only|video|audio|hd|4k|2k|1080p|720p|480p|360p|240p|144p)(?:\\s*\\(\\d+\\))?|\\[[A-Za-z0-9_-]{11}\\]|\\([A-Za-z0-9_-]{11}\\))$"
    )
    private val EMBEDDED_YT_ID_REGEX = Regex("[\\[\\(]([A-Za-z0-9_-]{11})[\\]\\)]")

    fun extractYouTubeIdFromFilename(name: String?): String? {
        if (name.isNullOrBlank()) return null
        return EMBEDDED_YT_ID_REGEX.find(name)?.groupValues?.getOrNull(1)
    }

    fun normalizeTitleForMatch(rawTitle: String?): String {
        if (rawTitle.isNullOrBlank()) return ""
        var cleaned = stripVideoExtension(rawTitle.trim())
        // Strip repeated trailing export/quality tags (e.g. `_full_video`, `_720p`)
        repeat(4) {
            cleaned = FULL_VIDEO_SUFFIX_REGEX.replace(cleaned, "").trim()
            cleaned = FILE_SUFFIX_NOISE_REGEX.replace(cleaned, "").trim()
        }
        cleaned = ARABIC_DIACRITICS_REGEX.replace(cleaned, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
        return cleaned
    }

    fun parseDurationToSeconds(formatted: String?): Int {
        val clean = formatted?.trim().orEmpty()
        if (clean.isBlank() || !clean.contains(':')) return 0
        val parts = clean.split(':').mapNotNull { it.trim().toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }.coerceAtLeast(0)
    }

    /**
     * Checks whether two videos match by title AND duration (within [toleranceSeconds]).
     * If one side has unknown duration (0), falls back to strict exact normalized title match.
     */
    fun isMatchingTitleAndDuration(
        titleA: String?,
        durationSecA: Int,
        titleB: String?,
        durationSecB: Int,
        toleranceSeconds: Int = 5
    ): Boolean {
        val normA = normalizeTitleForMatch(titleA)
        val normB = normalizeTitleForMatch(titleB)
        if (normA.isBlank() || normB.isBlank()) return false

        val exactTitleMatch = normA == normB
        val prefixOrContainedMatch = !exactTitleMatch &&
            minOf(normA.length, normB.length) >= 10 &&
            (normA.startsWith(normB) || normB.startsWith(normA))

        if (!exactTitleMatch && !prefixOrContainedMatch) return false

        return if (durationSecA > 0 && durationSecB > 0) {
            kotlin.math.abs(durationSecA - durationSecB) <= toleranceSeconds
        } else {
            exactTitleMatch
        }
    }
}
