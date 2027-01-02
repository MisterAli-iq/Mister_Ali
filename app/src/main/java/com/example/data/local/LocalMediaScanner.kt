package com.example.data.local

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import com.example.model.LocalMediaSortOption
import com.example.model.LocalMediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

data class ExtractedMediaMetadata(
    val publisherName: String = "",
    val durationMs: Long = 0L,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val frameRateFps: Float = 0f
)

data class LocalFolderNode(
    val docId: String,
    val treeUriString: String,
    val name: String,
    val path: String
)

data class LocalDirectoryListing(
    val folders: List<LocalFolderNode> = emptyList(),
    val files: List<LocalFileEntity> = emptyList()
)

data class LocalFolderSummary(
    val folderName: String,
    val files: List<LocalFileEntity>,
    val videoCount: Int,
    val audioCount: Int,
    val totalSizeBytes: Long
)

object LocalMediaScanner {

    private const val TAG = "LocalMediaScanner"
    internal const val MAX_SCAN_TOTAL_FILES = 1500
    internal const val MAX_SAF_DEPTH = 6
    internal const val MAX_FS_DEPTH = 5
    internal const val MAX_GLOBAL_METADATA_PROBES = 24
    private const val MAX_BROWSE_METADATA_PROBES = 12

    @OptIn(ExperimentalCoroutinesApi::class)
    private val durationProbeDispatcher = Dispatchers.IO.limitedParallelism(2)

    private val resolvedDurationCache = ConcurrentHashMap<String, Long>()

    internal fun stableMediaId(prefix: String, rawKey: String): String {
        val digestHex = runCatching {
            val bytes = MessageDigest.getInstance("SHA-256").digest(rawKey.toByteArray(Charsets.UTF_8))
            buildString(16) {
                for (i in 0 until 8) {
                    append("%02x".format(bytes[i]))
                }
            }
        }.getOrElse {
            rawKey.hashCode().toUInt().toString(16)
        }
        return "${prefix}_$digestHex"
    }

    fun getCachedDurationMs(uriOrPath: String?): Long {
        val key = uriOrPath?.trim().orEmpty()
        if (key.isBlank()) return 0L
        return resolvedDurationCache[key] ?: 0L
    }

    fun cacheResolvedDuration(uriOrPath: String?, durationMs: Long) {
        val key = uriOrPath?.trim().orEmpty()
        if (key.isNotBlank() && durationMs > 0L) {
            resolvedDurationCache[key] = durationMs
        }
    }

    fun isValidDurationLabel(label: String?): Boolean {
        val trimmed = label?.trim().orEmpty()
        if (trimmed.isBlank()) return false
        return trimmed != "0:00" &&
            trimmed != "00:00" &&
            trimmed != "0:00:00" &&
            trimmed != "00:00:00"
    }

    fun formatDurationOrNull(durationMs: Long): String? {
        if (durationMs <= 0L) return null
        return formatDuration(durationMs)
    }

    /**
     * Natural lag-free root folders listing from persisted SAF document tree grants.
     * Queries only root display names (O(N) granted folders), never walking all device trees.
     */
    fun listGrantedRootFolders(
        context: Context,
        grantedFolderUris: Set<String>
    ): List<LocalFolderNode> {
        return grantedFolderUris.mapNotNull { treeUriStr ->
            val treeUri = runCatching { Uri.parse(treeUriStr) }.getOrNull() ?: return@mapNotNull null
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                ?: return@mapNotNull null
            val rootName = extractFolderDisplayName(context, treeUri, rootDocId)
            LocalFolderNode(
                docId = rootDocId,
                treeUriString = treeUriStr,
                name = rootName,
                path = rootName
            )
        }.sortedBy { it.name.lowercase() }
    }

    /**
     * Fast single-level directory browser for SAF document trees without blocking MediaMetadataRetriever calls.
     * Plays smoothly on natural device folder hierarchy with zero lag.
     */
    fun browseFolderChildrenFast(
        context: Context,
        treeUriString: String,
        parentDocId: String? = null,
        currentPath: String? = null
    ): LocalDirectoryListing {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull()
            ?: return LocalDirectoryListing()
        val resolvedParentDocId = parentDocId?.takeIf { it.isNotBlank() }
            ?: runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return LocalDirectoryListing()
        val resolvedPath = currentPath?.takeIf { it.isNotBlank() }
            ?: extractFolderDisplayName(context, treeUri, resolvedParentDocId)

        val folders = mutableListOf<LocalFolderNode>()
        val files = mutableListOf<LocalFileEntity>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, resolvedParentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                val folderLabel = resolvedPath.substringAfterLast('/').ifBlank { resolvedPath }
                while (cursor.moveToNext()) {
                    val docId = if (idIdx != -1) cursor.getString(idIdx) ?: continue else continue
                    val name = if (nameIdx != -1) cursor.getString(nameIdx) ?: "ملف" else "ملف"
                    val mime = if (mimeIdx != -1) cursor.getString(mimeIdx) ?: "" else ""
                    val size = if (sizeIdx != -1) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx != -1) cursor.getLong(modIdx) else System.currentTimeMillis()

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (!name.startsWith(".")) {
                            folders.add(
                                LocalFolderNode(
                                    docId = docId,
                                    treeUriString = treeUriString,
                                    name = name,
                                    path = "$resolvedPath/$name"
                                )
                            )
                        }
                    } else {
                        val detectedType = classifyMediaType(mime, name) ?: continue
                        if (detectedType != "VIDEO") continue
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
                        val meta = if (files.size < MAX_BROWSE_METADATA_PROBES) {
                            extractEmbeddedMetadata(context, fileUri)
                        } else {
                            ExtractedMediaMetadata()
                        }
                        files.add(
                            LocalFileEntity(
                                id = stableMediaId("saf", fileUri),
                                uriString = fileUri,
                                displayName = name,
                                sizeFormatted = formatFileSize(size),
                                mimeType = mime.ifBlank { fallbackMimeForType("VIDEO") },
                                durationFormatted = formatDuration(meta.durationMs),
                                mediaType = "VIDEO",
                                folderName = folderLabel,
                                sizeBytes = size,
                                dateModified = if (modified > 0) modified else System.currentTimeMillis(),
                                addedAt = System.currentTimeMillis(),
                                publisherName = "",
                                durationMs = meta.durationMs,
                                widthPx = meta.widthPx,
                                heightPx = meta.heightPx,
                                frameRateFps = meta.frameRateFps,
                                folderPath = "$resolvedPath/$name"
                            )
                        )
                        if (files.size >= MAX_SCAN_TOTAL_FILES) break
                    }
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Fast folder browse failed ($resolvedPath): ${err.message}")
        }
        return LocalDirectoryListing(
            folders = folders.sortedBy { it.name.lowercase() },
            files = files.sortedByDescending { it.dateModified }
        )
    }

    /**
     * Play-Policy-compliant automatic device media scanner covering BOTH internal shared storage
     * and external SD/USB volumes via MediaStore volume enumeration + readable app/public storage roots.
     * Focuses strictly on VIDEO files without prompting manual file/folder pickers.
     */
    fun scanAllDeviceMedia(
        context: Context,
        grantedFolderUris: Set<String> = emptySet()
    ): List<LocalFileEntity> {
        val dedupedByUri = linkedMapOf<String, LocalFileEntity>()
        val seenNameSizeKeys = hashSetOf<String>()
        val globalProbeCount = IntArray(1)

        // 1. Query ALL MediaStore external video volumes (internal shared + external SD cards/USB)
        val videoVolumeUris = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { MediaStore.getExternalVolumeNames(context) }
                    .getOrNull()
                    ?.forEach { volumeName ->
                        add(MediaStore.Video.Media.getContentUri(volumeName))
                    }
            }
            add(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        }.distinct()

        for (volumeUri in videoVolumeUris) {
            if (dedupedByUri.size >= MAX_SCAN_TOTAL_FILES) break
            scanMediaStoreVideoUri(context, volumeUri, dedupedByUri, seenNameSizeKeys, globalProbeCount)
        }

        // 1B. Scan MediaStore.Downloads on Android 10+ (zero-permission access to app/accessible downloads)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && dedupedByUri.size < MAX_SCAN_TOTAL_FILES) {
            val downloadVolumeUris = buildList {
                runCatching { MediaStore.getExternalVolumeNames(context) }
                    .getOrNull()
                    ?.forEach { volumeName ->
                        add(MediaStore.Downloads.getContentUri(volumeName))
                    }
                add(MediaStore.Downloads.EXTERNAL_CONTENT_URI)
            }.distinct()
            for (volumeUri in downloadVolumeUris) {
                if (dedupedByUri.size >= MAX_SCAN_TOTAL_FILES) break
                scanMediaStoreDownloadsUri(context, volumeUri, dedupedByUri, seenNameSizeKeys, globalProbeCount)
            }
        }

        // 1C. Scan MediaStore.Files across all external volumes for any indexed video files
        // stored outside standard Media/Downloads tables (e.g. Telegram, WhatsApp, Documents, SD cards)
        if (dedupedByUri.size < MAX_SCAN_TOTAL_FILES) {
            val filesVolumeUris = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching { MediaStore.getExternalVolumeNames(context) }
                        .getOrNull()
                        ?.forEach { volumeName ->
                            add(MediaStore.Files.getContentUri(volumeName))
                        }
                }
                add(MediaStore.Files.getContentUri("external"))
            }.distinct()
            for (volumeUri in filesVolumeUris) {
                if (dedupedByUri.size >= MAX_SCAN_TOTAL_FILES) break
                scanMediaStoreFilesUri(context, volumeUri, dedupedByUri, seenNameSizeKeys, globalProbeCount)
            }
        }

        // 2. Scan persisted SAF document trees iteratively (closing each cursor before descending)
        for (treeUriStr in grantedFolderUris) {
            if (dedupedByUri.size >= MAX_SCAN_TOTAL_FILES) break
            val treeUri = runCatching { Uri.parse(treeUriStr) }.getOrNull() ?: continue
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                ?: continue
            val rootFolderName = extractFolderDisplayName(context, treeUri, rootDocId)
            scanDocumentTreeIterative(
                context = context,
                treeUri = treeUri,
                rootDocId = rootDocId,
                rootFolderLabel = rootFolderName,
                output = dedupedByUri,
                seenNameSizeKeys = seenNameSizeKeys,
                globalProbeCount = globalProbeCount
            )
        }

        // 3. Scan accessible internal app storage + external storage roots directly when readable
        if (dedupedByUri.size < MAX_SCAN_TOTAL_FILES) {
            scanAccessibleStorageDirectories(context, dedupedByUri, seenNameSizeKeys, globalProbeCount)
        }

        return dedupedByUri.values
            .distinctBy { it.id }
            .sortedByDescending { maxOf(it.dateModified, it.addedAt) }
    }

    private fun scanAccessibleStorageDirectories(
        context: Context,
        output: MutableMap<String, LocalFileEntity>,
        seenNameSizeKeys: MutableSet<String>,
        globalProbeCount: IntArray
    ) {
        val candidateRoots = linkedSetOf<File>()
        runCatching {
            File(context.filesDir, "Video").let { candidateRoots.add(it) }
            candidateRoots.add(context.filesDir)
        }
        runCatching {
            context.getExternalFilesDirs(null)?.filterNotNull()?.forEach { candidateRoots.add(it) }
        }
        runCatching {
            val publicDirs = mutableListOf(
                Environment.DIRECTORY_MOVIES,
                Environment.DIRECTORY_DOWNLOADS,
                Environment.DIRECTORY_DCIM,
                Environment.DIRECTORY_DOCUMENTS,
                Environment.DIRECTORY_PICTURES
            )
            publicDirs.forEach { dirType ->
                Environment.getExternalStoragePublicDirectory(dirType)?.let { candidateRoots.add(it) }
            }
        }
        runCatching {
            Environment.getExternalStorageDirectory()?.let { candidateRoots.add(it) }
        }
        runCatching {
            File("/storage").listFiles()?.forEach { volumeDir ->
                if (volumeDir.isDirectory && !volumeDir.name.equals("self", ignoreCase = true)) {
                    candidateRoots.add(volumeDir)
                }
            }
        }

        val visitedCanonicalPaths = hashSetOf<String>()
        for (root in candidateRoots) {
            if (output.size >= MAX_SCAN_TOTAL_FILES) break
            if (root.exists() && root.isDirectory && root.canRead()) {
                scanDirectoryTreeBounded(
                    context = context,
                    rootDirectory = root,
                    visitedCanonicalPaths = visitedCanonicalPaths,
                    output = output,
                    seenNameSizeKeys = seenNameSizeKeys,
                    globalProbeCount = globalProbeCount
                )
            }
        }
    }

    internal fun scanDirectoryTreeBounded(
        context: Context,
        rootDirectory: File,
        visitedCanonicalPaths: MutableSet<String> = hashSetOf(),
        output: MutableMap<String, LocalFileEntity>,
        seenNameSizeKeys: MutableSet<String> = hashSetOf(),
        globalProbeCount: IntArray = IntArray(1),
        maxDepth: Int = MAX_FS_DEPTH,
        maxFiles: Int = MAX_SCAN_TOTAL_FILES,
        maxProbes: Int = MAX_GLOBAL_METADATA_PROBES
    ) {
        val queue = ArrayDeque<Pair<File, Int>>()
        queue.addLast(rootDirectory to 0)
        val packageName = runCatching { context.packageName }.getOrDefault("")

        while (queue.isNotEmpty() && output.size < maxFiles) {
            val (directory, depth) = queue.removeFirst()
            if (depth > maxDepth) continue
            val canonical = runCatching { directory.canonicalPath }.getOrDefault(directory.absolutePath)
            if (!visitedCanonicalPaths.add(canonical)) continue

            val children = try {
                directory.listFiles()
            } catch (_: Throwable) {
                null
            } ?: continue

            for (child in children) {
                if (output.size >= maxFiles) break
                val name = child.name ?: continue
                if (name.startsWith(".")) continue
                if (child.isDirectory) {
                    if (name.equals("Android", ignoreCase = true) &&
                        (packageName.isBlank() || !canonical.contains(packageName, ignoreCase = true))
                    ) {
                        continue
                    }
                    if (depth < maxDepth && runCatching { child.canRead() }.getOrDefault(false)) {
                        queue.addLast(child to (depth + 1))
                    }
                } else if (child.isFile) {
                    val sizeBytes = runCatching { child.length() }.getOrDefault(0L)
                    if (sizeBytes <= 0L || !runCatching { child.canRead() }.getOrDefault(false)) continue
                    val detectedType = classifyMediaType("", name) ?: continue
                    if (detectedType != "VIDEO") continue
                    val dedupeKey = "${name.lowercase()}_$sizeBytes"
                    if (dedupeKey in seenNameSizeKeys) continue

                    val fileUri = Uri.fromFile(child).toString()
                    if (output.containsKey(fileUri)) continue

                    val meta = if (globalProbeCount[0] < maxProbes) {
                        globalProbeCount[0]++
                        extractEmbeddedMetadata(context, fileUri)
                    } else {
                        ExtractedMediaMetadata()
                    }
                    seenNameSizeKeys.add(dedupeKey)
                    val folderName = child.parentFile?.name?.ifBlank { "التخزين المحلي" } ?: "التخزين المحلي"
                    output[fileUri] = LocalFileEntity(
                        id = stableMediaId("file", fileUri),
                        uriString = fileUri,
                        displayName = name,
                        sizeFormatted = formatFileSize(sizeBytes),
                        mimeType = fallbackMimeForType("VIDEO"),
                        durationFormatted = formatDuration(meta.durationMs),
                        mediaType = "VIDEO",
                        folderName = folderName,
                        sizeBytes = sizeBytes,
                        dateModified = child.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis(),
                        addedAt = System.currentTimeMillis(),
                        publisherName = meta.publisherName,
                        durationMs = meta.durationMs,
                        widthPx = meta.widthPx,
                        heightPx = meta.heightPx,
                        frameRateFps = meta.frameRateFps,
                        folderPath = child.absolutePath
                    )
                }
            }
        }
    }

    private fun extractDurationWithMediaExtractor(
        context: Context,
        uriString: String,
        fallbackFilePath: String? = null
    ): Long {
        val extractor = MediaExtractor()
        return try {
            var opened = false
            val clean = uriString.trim()
            if (clean.startsWith("/")) {
                val f = File(clean)
                if (f.exists() && f.canRead()) {
                    extractor.setDataSource(clean)
                    opened = true
                }
            } else if (clean.startsWith("file://", ignoreCase = true)) {
                val path = runCatching { Uri.parse(clean).path }.getOrNull()
                if (!path.isNullOrBlank() && File(path).exists()) {
                    extractor.setDataSource(path)
                    opened = true
                }
            } else if (clean.startsWith("content://", ignoreCase = true)) {
                val parsed = Uri.parse(clean)
                opened = runCatching {
                    extractor.setDataSource(context, parsed, null)
                    true
                }.getOrDefault(false)
                if (!opened) {
                    opened = runCatching {
                        context.contentResolver.openFileDescriptor(parsed, "r")?.use { pfd ->
                            extractor.setDataSource(pfd.fileDescriptor)
                            true
                        } ?: false
                    }.getOrDefault(false)
                }
            }
            if (!opened && !fallbackFilePath.isNullOrBlank()) {
                val cleanPath = fallbackFilePath.trim().removePrefix("file://")
                if (cleanPath.startsWith("/") && File(cleanPath).exists()) {
                    extractor.setDataSource(cleanPath)
                    opened = true
                }
            }
            if (!opened) return 0L
            var maxDurationUs = 0L
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    val us = runCatching { format.getLong(MediaFormat.KEY_DURATION) }.getOrDefault(0L)
                    if (us > maxDurationUs) maxDurationUs = us
                }
            }
            (maxDurationUs / 1000L).coerceAtLeast(0L)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            0L
        } finally {
            runCatching { extractor.release() }
        }
    }

    fun extractEmbeddedMetadata(
        context: Context,
        uriString: String,
        fallbackFilePath: String? = null
    ): ExtractedMediaMetadata {
        val clean = uriString.trim()
        val fallbackClean = fallbackFilePath?.trim().orEmpty()
        if (clean.isBlank() && fallbackClean.isBlank()) return ExtractedMediaMetadata()
        val retriever = MediaMetadataRetriever()
        return try {
            var sourceSet = false
            val resolvedUri = resolvePlayableLocalUri(context, clean, fallbackClean) ?: clean
            if (resolvedUri.startsWith("/")) {
                val f = File(resolvedUri)
                if (f.exists() && f.canRead()) {
                    sourceSet = runCatching { retriever.setDataSource(resolvedUri); true }.getOrDefault(false)
                }
            } else if (resolvedUri.startsWith("file://", ignoreCase = true)) {
                val path = runCatching { Uri.parse(resolvedUri).path }.getOrNull()
                if (!path.isNullOrBlank()) {
                    sourceSet = runCatching { retriever.setDataSource(path); true }.getOrDefault(false)
                }
            } else if (resolvedUri.startsWith("content://", ignoreCase = true)) {
                val parsed = Uri.parse(resolvedUri)
                sourceSet = runCatching { retriever.setDataSource(context, parsed); true }.getOrDefault(false)
                if (!sourceSet) {
                    sourceSet = runCatching {
                        context.contentResolver.openFileDescriptor(parsed, "r")?.use { pfd ->
                            retriever.setDataSource(pfd.fileDescriptor)
                            true
                        } ?: false
                    }.getOrDefault(false)
                }
            }
            if (!sourceSet && fallbackClean.isNotBlank()) {
                val path = fallbackClean.removePrefix("file://")
                if (path.startsWith("/") && File(path).exists()) {
                    sourceSet = runCatching { retriever.setDataSource(path); true }.getOrDefault(false)
                }
            }

            if (!sourceSet) {
                val extractorMs = extractDurationWithMediaExtractor(context, resolvedUri, fallbackClean)
                if (extractorMs > 0L) {
                    cacheResolvedDuration(clean, extractorMs)
                    cacheResolvedDuration(resolvedUri, extractorMs)
                    cacheResolvedDuration(fallbackClean, extractorMs)
                }
                return ExtractedMediaMetadata(durationMs = extractorMs)
            }

            val rawAuthor = listOf(
                MediaMetadataRetriever.METADATA_KEY_AUTHOR,
                MediaMetadataRetriever.METADATA_KEY_ARTIST,
                MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST,
                MediaMetadataRetriever.METADATA_KEY_WRITER,
                MediaMetadataRetriever.METADATA_KEY_COMPOSER
            ).firstNotNullOfOrNull { key ->
                retriever.extractMetadata(key)
                    ?.trim()
                    ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
            }.orEmpty()

            var durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L) ?: 0L
            if (durationMs <= 0L) {
                durationMs = extractDurationWithMediaExtractor(context, resolvedUri, fallbackClean)
            }
            if (durationMs > 0L) {
                cacheResolvedDuration(clean, durationMs)
                cacheResolvedDuration(resolvedUri, durationMs)
                cacheResolvedDuration(fallbackClean, durationMs)
            }

            var rawWidthPx = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
                ?.coerceAtLeast(0) ?: 0
            var rawHeightPx = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
                ?.coerceAtLeast(0) ?: 0
            var rotationDeg = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            var frameRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                    ?.toFloatOrNull()
                    ?.takeIf { it > 0f && it <= 240f } ?: 0f
            } else {
                0f
            }
            if (frameRate <= 0f && durationMs > 0L && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val frameCount = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                    ?.toLongOrNull() ?: 0L
                if (frameCount > 0L) {
                    val computed = (frameCount.toDouble() / (durationMs.toDouble() / 1000.0)).toFloat()
                    if (computed in 1f..240f) {
                        frameRate = snapStandardFrameRate(computed)
                    }
                }
            }
            if (rawWidthPx <= 0 || rawHeightPx <= 0 || frameRate <= 0f) {
                val extracted = extractVideoTrackInfoWithMediaExtractor(context, resolvedUri, fallbackClean)
                if (extracted != null) {
                    if (rawWidthPx <= 0 && extracted.widthPx > 0) rawWidthPx = extracted.widthPx
                    if (rawHeightPx <= 0 && extracted.heightPx > 0) rawHeightPx = extracted.heightPx
                    if (rotationDeg == 0 && extracted.rotationDeg != 0) rotationDeg = extracted.rotationDeg
                    if (frameRate <= 0f && extracted.frameRateFps > 0f) frameRate = extracted.frameRateFps
                }
            }
            val (widthPx, heightPx) = resolveDisplayDimensions(rawWidthPx, rawHeightPx, rotationDeg)

            ExtractedMediaMetadata(
                publisherName = rawAuthor,
                durationMs = durationMs,
                widthPx = widthPx,
                heightPx = heightPx,
                frameRateFps = frameRate
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val extractorMs = if (t is OutOfMemoryError) 0L else extractDurationWithMediaExtractor(context, clean, fallbackClean)
            if (extractorMs > 0L) {
                cacheResolvedDuration(clean, extractorMs)
                cacheResolvedDuration(fallbackClean, extractorMs)
            }
            ExtractedMediaMetadata(durationMs = extractorMs)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private data class ExtractorVideoTrackInfo(
        val widthPx: Int = 0,
        val heightPx: Int = 0,
        val rotationDeg: Int = 0,
        val frameRateFps: Float = 0f
    )

    internal fun snapStandardFrameRate(rawFps: Float): Float {
        if (rawFps <= 0f) return 0f
        val standards = floatArrayOf(23.976f, 24f, 25f, 29.97f, 30f, 48f, 50f, 59.94f, 60f, 90f, 120f)
        val closest = standards.minByOrNull { kotlin.math.abs(rawFps - it) }
        if (closest != null && kotlin.math.abs(rawFps - closest) <= (closest * 0.03f)) {
            return closest
        }
        return kotlin.math.round(rawFps * 100f) / 100f
    }

    internal fun estimateFrameRateFromPtsSamplesUs(timestampsUs: List<Long>): Float {
        if (timestampsUs.size < 3) return 0f
        val sorted = timestampsUs.filter { it >= 0L }.sorted()
        if (sorted.size < 3) return 0f
        val deltas = ArrayList<Long>(sorted.size - 1)
        for (i in 1 until sorted.size) {
            val d = sorted[i] - sorted[i - 1]
            if (d in 4_000L..125_000L) { // 8fps .. 250fps
                deltas.add(d)
            }
        }
        if (deltas.isEmpty()) return 0f
        deltas.sort()
        val medianDeltaUs = deltas[deltas.size / 2]
        if (medianDeltaUs <= 0L) return 0f
        val rawFps = (1_000_000.0 / medianDeltaUs.toDouble()).toFloat()
        if (rawFps !in 1f..240f) return 0f
        return snapStandardFrameRate(rawFps)
    }

    private fun extractVideoTrackInfoWithMediaExtractor(
        context: Context,
        uriString: String,
        fallbackFilePath: String = ""
    ): ExtractorVideoTrackInfo? {
        val extractor = android.media.MediaExtractor()
        return try {
            var sourceSet = false
            val resolvedUri = resolvePlayableLocalUri(context, uriString, fallbackFilePath) ?: uriString
            if (resolvedUri.startsWith("/")) {
                val f = File(resolvedUri)
                if (f.exists() && f.canRead()) {
                    sourceSet = runCatching { extractor.setDataSource(resolvedUri); true }.getOrDefault(false)
                }
            } else if (resolvedUri.startsWith("file://", ignoreCase = true)) {
                val path = runCatching { Uri.parse(resolvedUri).path }.getOrNull()
                if (!path.isNullOrBlank()) {
                    sourceSet = runCatching { extractor.setDataSource(path); true }.getOrDefault(false)
                }
            } else if (resolvedUri.startsWith("content://", ignoreCase = true)) {
                val parsed = Uri.parse(resolvedUri)
                sourceSet = runCatching { extractor.setDataSource(context, parsed, null); true }.getOrDefault(false)
                if (!sourceSet) {
                    sourceSet = runCatching {
                        context.contentResolver.openFileDescriptor(parsed, "r")?.use { pfd ->
                            extractor.setDataSource(pfd.fileDescriptor)
                            true
                        } ?: false
                    }.getOrDefault(false)
                }
            }
            if (!sourceSet && fallbackFilePath.isNotBlank()) {
                val path = fallbackFilePath.removePrefix("file://")
                if (path.startsWith("/") && File(path).exists()) {
                    sourceSet = runCatching { extractor.setDataSource(path); true }.getOrDefault(false)
                }
            }
            if (!sourceSet) return null

            for (i in 0 until extractor.trackCount) {
                val fmt = runCatching { extractor.getTrackFormat(i) }.getOrNull() ?: continue
                val mime = fmt.getString(android.media.MediaFormat.KEY_MIME).orEmpty()
                if (!mime.startsWith("video/", ignoreCase = true)) continue

                val widthPx = if (fmt.containsKey(android.media.MediaFormat.KEY_WIDTH)) {
                    runCatching { fmt.getInteger(android.media.MediaFormat.KEY_WIDTH) }.getOrDefault(0).coerceAtLeast(0)
                } else 0
                val heightPx = if (fmt.containsKey(android.media.MediaFormat.KEY_HEIGHT)) {
                    runCatching { fmt.getInteger(android.media.MediaFormat.KEY_HEIGHT) }.getOrDefault(0).coerceAtLeast(0)
                } else 0
                val rotationDeg = if (fmt.containsKey(android.media.MediaFormat.KEY_ROTATION)) {
                    runCatching { fmt.getInteger(android.media.MediaFormat.KEY_ROTATION) }.getOrDefault(0)
                } else 0
                var fps = if (fmt.containsKey(android.media.MediaFormat.KEY_FRAME_RATE)) {
                    runCatching { fmt.getFloat(android.media.MediaFormat.KEY_FRAME_RATE) }
                        .getOrElse {
                            runCatching { fmt.getInteger(android.media.MediaFormat.KEY_FRAME_RATE).toFloat() }.getOrDefault(0f)
                        }
                        .takeIf { it in 1f..240f } ?: 0f
                } else 0f

                if (fps <= 0f) {
                    extractor.selectTrack(i)
                    val ptsList = ArrayList<Long>(120)
                    var count = 0
                    while (count < 120) {
                        val pts = extractor.sampleTime
                        if (pts < 0L) break
                        ptsList.add(pts)
                        if (!extractor.advance()) break
                        count++
                    }
                    fps = estimateFrameRateFromPtsSamplesUs(ptsList)
                }
                return ExtractorVideoTrackInfo(
                    widthPx = widthPx,
                    heightPx = heightPx,
                    rotationDeg = rotationDeg,
                    frameRateFps = fps
                )
            }
            null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    /**
     * Resolves and caches the real duration in milliseconds for any local video URI or file path,
     * fixing `0:00` / `00:00` badges on local files when MediaStore reported 0.
     */
    fun resolveAndCacheLocalDurationMs(
        context: Context,
        uriString: String?,
        fallbackFilePath: String? = null
    ): Long {
        val clean = uriString?.trim().orEmpty()
        val fallbackClean = fallbackFilePath?.trim().orEmpty()
        val cached = getCachedDurationMs(clean).takeIf { it > 0L }
            ?: getCachedDurationMs(fallbackClean).takeIf { it > 0L }
        if (cached != null) return cached
        val extracted = extractEmbeddedMetadata(context, clean, fallbackClean).durationMs
        if (extracted > 0L) {
            cacheResolvedDuration(clean, extracted)
            cacheResolvedDuration(fallbackClean, extracted)
        }
        return extracted
    }

    suspend fun resolveAndCacheLocalDurationMsSuspended(
        context: Context,
        uriString: String?,
        fallbackFilePath: String? = null
    ): Long = withContext(durationProbeDispatcher) {
        try {
            resolveAndCacheLocalDurationMs(context, uriString, fallbackFilePath)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            0L
        }
    }

    internal fun resolveDisplayDimensions(
        rawWidthPx: Int,
        rawHeightPx: Int,
        rotationDegrees: Int
    ): Pair<Int, Int> {
        val w = rawWidthPx.coerceAtLeast(0)
        val h = rawHeightPx.coerceAtLeast(0)
        val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
        val isRotated = normalizedRotation == 90 || normalizedRotation == 270
        return if (isRotated && w > 0 && h > 0) {
            h to w
        } else {
            w to h
        }
    }

    private fun extractFolderDisplayName(context: Context, treeUri: Uri, docId: String): String {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        runCatching {
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return docId.substringAfterLast(':').substringAfterLast('/').ifBlank { "مجلد وسائط" }
    }

    private data class SafFolderWorkItem(
        val parentDocId: String,
        val folderLabel: String,
        val folderPathPrefix: String,
        val depth: Int
    )

    private fun scanDocumentTreeIterative(
        context: Context,
        treeUri: Uri,
        rootDocId: String,
        rootFolderLabel: String,
        output: MutableMap<String, LocalFileEntity>,
        seenNameSizeKeys: MutableSet<String>,
        globalProbeCount: IntArray
    ) {
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        val visitedDocIds = hashSetOf<String>()
        val queue = ArrayDeque<SafFolderWorkItem>()
        queue.addLast(
            SafFolderWorkItem(
                parentDocId = rootDocId,
                folderLabel = rootFolderLabel,
                folderPathPrefix = rootFolderLabel,
                depth = 0
            )
        )

        while (queue.isNotEmpty() && output.size < MAX_SCAN_TOTAL_FILES) {
            val current = queue.removeFirst()
            if (current.depth > MAX_SAF_DEPTH) continue
            if (!visitedDocIds.add(current.parentDocId)) continue

            val childrenUri = try {
                DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, current.parentDocId)
            } catch (_: Throwable) {
                continue
            }

            // Collect child folders first and close the Cursor IMMEDIATELY so at most 1 SAF cursor is open.
            val pendingSubfolders = mutableListOf<SafFolderWorkItem>()
            try {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext() && output.size < MAX_SCAN_TOTAL_FILES) {
                        val docId = if (idIdx != -1) cursor.getString(idIdx) ?: continue else continue
                        val name = if (nameIdx != -1) cursor.getString(nameIdx) ?: "ملف" else "ملف"
                        val mime = if (mimeIdx != -1) cursor.getString(mimeIdx) ?: "" else ""
                        val size = if (sizeIdx != -1 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                        val modified = if (modIdx != -1 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else System.currentTimeMillis()

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (!name.startsWith(".") &&
                                !name.equals("Android", ignoreCase = true) &&
                                current.depth < MAX_SAF_DEPTH
                            ) {
                                pendingSubfolders.add(
                                    SafFolderWorkItem(
                                        parentDocId = docId,
                                        folderLabel = name,
                                        folderPathPrefix = "${current.folderPathPrefix}/$name",
                                        depth = current.depth + 1
                                    )
                                )
                            }
                        } else {
                            val detectedType = classifyMediaType(mime, name) ?: continue
                            if (detectedType != "VIDEO") continue
                            val dedupeKey = "${name.lowercase()}_$size"
                            if (size > 0L && dedupeKey in seenNameSizeKeys) continue

                            val fileUri = try {
                                DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
                            } catch (_: Throwable) {
                                continue
                            }
                            if (output.containsKey(fileUri)) continue

                            val meta = if (globalProbeCount[0] < MAX_GLOBAL_METADATA_PROBES) {
                                globalProbeCount[0]++
                                extractEmbeddedMetadata(context, fileUri)
                            } else {
                                ExtractedMediaMetadata()
                            }
                            if (size > 0L) seenNameSizeKeys.add(dedupeKey)
                            output[fileUri] = LocalFileEntity(
                                id = stableMediaId("saf", fileUri),
                                uriString = fileUri,
                                displayName = name,
                                sizeFormatted = formatFileSize(size),
                                mimeType = mime.ifBlank { fallbackMimeForType("VIDEO") },
                                durationFormatted = formatDuration(meta.durationMs),
                                mediaType = "VIDEO",
                                folderName = current.folderLabel,
                                sizeBytes = size,
                                dateModified = if (modified > 0) modified else System.currentTimeMillis(),
                                addedAt = System.currentTimeMillis(),
                                publisherName = meta.publisherName,
                                durationMs = meta.durationMs,
                                widthPx = meta.widthPx,
                                heightPx = meta.heightPx,
                                frameRateFps = meta.frameRateFps,
                                folderPath = "${current.folderPathPrefix}/$name"
                            )
                        }
                    }
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                Log.w(TAG, "SAF tree scan skipped (${current.folderLabel}): ${t.message}")
            }

            for (sub in pendingSubfolders) {
                if (queue.size < 256) {
                    queue.addLast(sub)
                }
            }
        }
    }

    private fun scanMediaStoreVideoUri(
        context: Context,
        uri: Uri,
        output: MutableMap<String, LocalFileEntity>,
        seenNameSizeKeys: MutableSet<String>,
        globalProbeCount: IntArray
    ) {
        try {
            val cols = mutableListOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.DATE_MODIFIED,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Video.Media.ARTIST,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.ORIENTATION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cols.add(MediaStore.Video.Media.RELATIVE_PATH)
            }
            context.contentResolver.query(
                uri,
                cols.toTypedArray(),
                null,
                null,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val dateCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val artistCol = cursor.getColumnIndex(MediaStore.Video.Media.ARTIST)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val orientationCol = cursor.getColumnIndex(MediaStore.Video.Media.ORIENTATION)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext() && output.size < MAX_SCAN_TOTAL_FILES) {
                    if (idCol == -1) continue
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(uri, id).toString()
                    val name = if (nameCol != -1) cursor.getString(nameCol) ?: "مقطع فيديو" else "مقطع فيديو"
                    if (name.startsWith(".")) continue
                    val size = if (sizeCol != -1 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    val mime = if (mimeCol != -1) cursor.getString(mimeCol) ?: "video/mp4" else "video/mp4"
                    val durationMs = if (durCol != -1) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                    val dateSec = if (dateCol != -1) cursor.getLong(dateCol) else 0L
                    val folder = if (bucketCol != -1) cursor.getString(bucketCol).orEmpty().ifBlank { "الفيديوهات" } else "الفيديوهات"
                    val artist = if (artistCol != -1) {
                        cursor.getString(artistCol)?.trim()?.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }.orEmpty()
                    } else ""
                    val rawWidthPx = if (widthCol != -1) cursor.getInt(widthCol).coerceAtLeast(0) else 0
                    val rawHeightPx = if (heightCol != -1) cursor.getInt(heightCol).coerceAtLeast(0) else 0
                    val orientationDeg = if (orientationCol != -1 && !cursor.isNull(orientationCol)) cursor.getInt(orientationCol) else 0
                    val (rotatedWidthPx, rotatedHeightPx) = resolveDisplayDimensions(rawWidthPx, rawHeightPx, orientationDeg)
                    val relPath = if (relPathCol != -1) cursor.getString(relPathCol).orEmpty() else ""

                    val needsMetaProbe = durationMs <= 0L || rotatedWidthPx <= 0 || rotatedHeightPx <= 0
                    val resolvedMeta = if (needsMetaProbe && globalProbeCount[0] < MAX_GLOBAL_METADATA_PROBES) {
                        globalProbeCount[0]++
                        extractEmbeddedMetadata(context, contentUri)
                    } else {
                        ExtractedMediaMetadata()
                    }
                    val finalDurationMs = if (durationMs > 0L) durationMs else resolvedMeta.durationMs
                    val finalWidthPx = if (rotatedWidthPx > 0) rotatedWidthPx else resolvedMeta.widthPx
                    val finalHeightPx = if (rotatedHeightPx > 0) rotatedHeightPx else resolvedMeta.heightPx

                    seenNameSizeKeys.add("${name.lowercase()}_$size")
                    output.putIfAbsent(
                        contentUri,
                        LocalFileEntity(
                            id = "video_${uri.lastPathSegment ?: "ext"}_$id",
                            uriString = contentUri,
                            displayName = name,
                            sizeFormatted = formatFileSize(size),
                            mimeType = mime,
                            durationFormatted = formatDuration(finalDurationMs),
                            mediaType = "VIDEO",
                            folderName = folder,
                            sizeBytes = size,
                            dateModified = if (dateSec > 0) dateSec * 1000L else System.currentTimeMillis(),
                            addedAt = System.currentTimeMillis(),
                            publisherName = artist.ifBlank { resolvedMeta.publisherName },
                            durationMs = finalDurationMs,
                            widthPx = finalWidthPx,
                            heightPx = finalHeightPx,
                            frameRateFps = resolvedMeta.frameRateFps,
                            folderPath = if (relPath.isNotBlank()) "$relPath$name" else "$folder/$name"
                        )
                    )
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            Log.w(TAG, "Video MediaStore query note ($uri): ${t.message}")
        }
    }

    private fun scanMediaStoreDownloadsUri(
        context: Context,
        uri: Uri,
        output: MutableMap<String, LocalFileEntity>,
        seenNameSizeKeys: MutableSet<String>,
        globalProbeCount: IntArray
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        try {
            val cols = arrayOf(
                MediaStore.Downloads._ID,
                MediaStore.Downloads.DISPLAY_NAME,
                MediaStore.Downloads.SIZE,
                MediaStore.Downloads.MIME_TYPE,
                MediaStore.Downloads.DATE_MODIFIED,
                MediaStore.Downloads.RELATIVE_PATH
            )
            context.contentResolver.query(
                uri,
                cols,
                null,
                null,
                "${MediaStore.Downloads.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Downloads._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.Downloads.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Downloads.MIME_TYPE)
                val dateCol = cursor.getColumnIndex(MediaStore.Downloads.DATE_MODIFIED)
                val relPathCol = cursor.getColumnIndex(MediaStore.Downloads.RELATIVE_PATH)

                while (cursor.moveToNext() && output.size < MAX_SCAN_TOTAL_FILES) {
                    if (idCol == -1) continue
                    val id = cursor.getLong(idCol)
                    val name = if (nameCol != -1) cursor.getString(nameCol) ?: "ملف محمّل" else "ملف محمّل"
                    if (name.startsWith(".")) continue
                    val size = if (sizeCol != -1 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    val mime = if (mimeCol != -1) cursor.getString(mimeCol) ?: "" else ""
                    val detectedType = classifyMediaType(mime, name) ?: continue
                    if (detectedType != "VIDEO") continue

                    val dedupeKey = "${name.lowercase()}_$size"
                    if (dedupeKey in seenNameSizeKeys) continue

                    val contentUri = ContentUris.withAppendedId(uri, id).toString()
                    val dateSec = if (dateCol != -1) cursor.getLong(dateCol) else 0L
                    val relPath = if (relPathCol != -1) cursor.getString(relPathCol).orEmpty() else ""

                    val meta = if (globalProbeCount[0] < MAX_GLOBAL_METADATA_PROBES) {
                        globalProbeCount[0]++
                        extractEmbeddedMetadata(context, contentUri)
                    } else {
                        ExtractedMediaMetadata()
                    }
                    seenNameSizeKeys.add(dedupeKey)
                    output.putIfAbsent(
                        contentUri,
                        LocalFileEntity(
                            id = "dl_${uri.lastPathSegment ?: "ext"}_$id",
                            uriString = contentUri,
                            displayName = name,
                            sizeFormatted = formatFileSize(size),
                            mimeType = mime.ifBlank { fallbackMimeForType("VIDEO") },
                            durationFormatted = formatDuration(meta.durationMs),
                            mediaType = "VIDEO",
                            folderName = "التنزيلات",
                            sizeBytes = size,
                            dateModified = if (dateSec > 0) dateSec * 1000L else System.currentTimeMillis(),
                            addedAt = System.currentTimeMillis(),
                            publisherName = meta.publisherName,
                            durationMs = meta.durationMs,
                            widthPx = meta.widthPx,
                            heightPx = meta.heightPx,
                            frameRateFps = meta.frameRateFps,
                            folderPath = if (relPath.isNotBlank()) "$relPath$name" else "Downloads/$name"
                        )
                    )
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            Log.w(TAG, "Downloads MediaStore query note ($uri): ${t.message}")
        }
    }

    private fun scanMediaStoreFilesUri(
        context: Context,
        uri: Uri,
        output: MutableMap<String, LocalFileEntity>,
        seenNameSizeKeys: MutableSet<String>,
        globalProbeCount: IntArray
    ) {
        try {
            val cols = mutableListOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.MIME_TYPE,
                MediaStore.Files.FileColumns.MEDIA_TYPE,
                MediaStore.Files.FileColumns.DATE_MODIFIED
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cols.add(MediaStore.Files.FileColumns.RELATIVE_PATH)
                cols.add(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
            }
            val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?)"
            val selectionArgs = arrayOf(
                MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString(),
                MediaStore.Files.FileColumns.MEDIA_TYPE_NONE.toString()
            )
            context.contentResolver.query(
                uri,
                cols.toTypedArray(),
                selection,
                selectionArgs,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                val mediaTypeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val dateCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                } else -1
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
                } else -1

                while (cursor.moveToNext() && output.size < MAX_SCAN_TOTAL_FILES) {
                    if (idCol == -1) continue
                    val id = cursor.getLong(idCol)
                    val name = if (nameCol != -1) cursor.getString(nameCol) ?: "ملف فيديو" else "ملف فيديو"
                    if (name.startsWith(".")) continue
                    val size = if (sizeCol != -1 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    val mime = if (mimeCol != -1) cursor.getString(mimeCol) ?: "" else ""
                    val mediaTypeFlag = if (mediaTypeCol != -1) cursor.getInt(mediaTypeCol) else 0
                    val detectedType = when (mediaTypeFlag) {
                        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> "VIDEO"
                        else -> classifyMediaType(mime, name)
                    } ?: continue
                    if (detectedType != "VIDEO") continue

                    val dedupeKey = "${name.lowercase()}_$size"
                    if (size > 0L && dedupeKey in seenNameSizeKeys) continue

                    val contentUri = if (mediaTypeFlag == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) {
                        val volumeName = uri.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() && it != "file" }
                        val videoBaseUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !volumeName.isNullOrBlank()) {
                            runCatching { MediaStore.Video.Media.getContentUri(volumeName) }
                                .getOrDefault(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                        } else {
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        }
                        ContentUris.withAppendedId(videoBaseUri, id).toString()
                    } else {
                        ContentUris.withAppendedId(uri, id).toString()
                    }
                    val dateSec = if (dateCol != -1) cursor.getLong(dateCol) else 0L
                    val relPath = if (relPathCol != -1) cursor.getString(relPathCol).orEmpty() else ""
                    val bucket = if (bucketCol != -1) cursor.getString(bucketCol).orEmpty() else ""
                    val derivedFolder = bucket.ifBlank {
                        relPath.trim('/').substringAfterLast('/').ifBlank { "الفيديوهات" }
                    }

                    val meta = if (globalProbeCount[0] < MAX_GLOBAL_METADATA_PROBES) {
                        globalProbeCount[0]++
                        extractEmbeddedMetadata(context, contentUri)
                    } else {
                        ExtractedMediaMetadata()
                    }
                    if (size > 0L) seenNameSizeKeys.add(dedupeKey)
                    output.putIfAbsent(
                        contentUri,
                        LocalFileEntity(
                            id = "msfile_${uri.lastPathSegment ?: "ext"}_$id",
                            uriString = contentUri,
                            displayName = name,
                            sizeFormatted = if (size > 0L) formatFileSize(size) else "",
                            mimeType = mime.ifBlank { fallbackMimeForType("VIDEO") },
                            durationFormatted = formatDuration(meta.durationMs),
                            mediaType = "VIDEO",
                            folderName = derivedFolder,
                            sizeBytes = size,
                            dateModified = if (dateSec > 0) dateSec * 1000L else System.currentTimeMillis(),
                            addedAt = System.currentTimeMillis(),
                            publisherName = meta.publisherName,
                            durationMs = meta.durationMs,
                            widthPx = meta.widthPx,
                            heightPx = meta.heightPx,
                            frameRateFps = meta.frameRateFps,
                            folderPath = if (relPath.isNotBlank()) "$relPath$name" else "$derivedFolder/$name"
                        )
                    )
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            Log.w(TAG, "Files MediaStore query note ($uri): ${t.message}")
        }
    }

    /**
     * Converts URIs selected through Android's zero-permission Photo Picker or Document Picker
     * into persisted [LocalFileEntity] entries, retaining long-lived read grants when supported.
     */
    fun buildEntitiesFromPickedUris(context: Context, uris: List<Uri>): List<LocalFileEntity> {
        if (uris.isEmpty()) return emptyList()
        val resolver = context.contentResolver
        val result = mutableListOf<LocalFileEntity>()
        val now = System.currentTimeMillis()
        uris.forEachIndexed { idx, uri ->
            runCatching {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val uriStr = uri.toString()
            var displayName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "ملف وسائط"
            var sizeBytes = 0L
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx != -1) {
                                cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                            }
                            if (sizeIdx != -1 && !cursor.isNull(sizeIdx)) {
                                sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                            }
                        }
                    }
            }
            val mimeType = runCatching { resolver.getType(uri) }.getOrNull().orEmpty()
            val classified = classifyMediaType(mimeType, displayName)
            val detectedType = when {
                classified == "VIDEO" -> "VIDEO"
                classified == "AUDIO" -> return@forEachIndexed
                mimeType.startsWith("audio/", ignoreCase = true) -> return@forEachIndexed
                uriStr.contains("audio", ignoreCase = true) -> return@forEachIndexed
                mimeType.startsWith("video/", ignoreCase = true) || uriStr.contains("video", ignoreCase = true) -> "VIDEO"
                mimeType.isBlank() -> "VIDEO"
                else -> return@forEachIndexed
            }

            val meta = if (idx < 100) extractEmbeddedMetadata(context, uriStr) else ExtractedMediaMetadata()
            result.add(
                LocalFileEntity(
                    id = "picked_${uriStr.hashCode()}",
                    uriString = uriStr,
                    displayName = displayName,
                    sizeFormatted = if (sizeBytes > 0L) formatFileSize(sizeBytes) else "",
                    mimeType = mimeType.ifBlank { fallbackMimeForType(detectedType) },
                    durationFormatted = formatDuration(meta.durationMs),
                    mediaType = detectedType,
                    folderName = "ملف مضاف",
                    sizeBytes = sizeBytes,
                    dateModified = now - idx,
                    addedAt = now - idx,
                    publisherName = meta.publisherName,
                    durationMs = meta.durationMs,
                    widthPx = meta.widthPx,
                    heightPx = meta.heightPx,
                    frameRateFps = meta.frameRateFps,
                    folderPath = displayName
                )
            )
        }
        return result
    }

    fun isUriReadable(context: Context, uriString: String): Boolean {
        if (uriString.isBlank()) return false
        val trimmed = uriString.trim()
        if (trimmed.startsWith("/")) {
            val f = File(trimmed)
            return f.exists() && f.length() > 0L && f.canRead()
        }
        if (trimmed.startsWith("file://", ignoreCase = true)) {
            val path = Uri.parse(trimmed).path ?: return false
            val f = File(path)
            return f.exists() && f.length() > 0L && f.canRead()
        }
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val opened = runCatching {
            context.contentResolver.openAssetFileDescriptor(parsed, "r")?.use { true } ?: false
        }.getOrDefault(false)
        if (opened) return true
        return runCatching {
            context.contentResolver.query(
                parsed,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor -> cursor.moveToFirst() } ?: false
        }.getOrDefault(false)
    }

    /**
     * Resolves the most reliably playable local URI (`content://` or `file://`) for a device video,
     * normalizing raw absolute paths, upgrading legacy `MediaStore.Files` URIs to `MediaStore.Video`,
     * and falling back to readable filesystem paths when a content grant has expired.
     */
    fun resolvePlayableLocalUri(
        context: Context,
        rawUri: String?,
        fallbackFilePath: String? = null
    ): String? {
        val clean = rawUri?.trim().orEmpty()
        val fallbackClean = fallbackFilePath?.trim().orEmpty()
        val candidates = linkedSetOf<String>()

        fun addNormalized(raw: String) {
            if (raw.isBlank()) return
            when {
                raw.startsWith("content://", ignoreCase = true) ||
                    raw.startsWith("file://", ignoreCase = true) ||
                    raw.startsWith("android.resource://", ignoreCase = true) -> {
                    candidates.add(raw)
                }
                raw.startsWith("/") -> {
                    candidates.add(Uri.fromFile(File(raw)).toString())
                }
            }
        }

        // If rawUri is a MediaStore.Files URI (content://media/<vol>/file/<id>), also try the Video table URI
        val mediaFileRegex = Regex("""^content://media/([^/]+)/file/(\d+)$""", RegexOption.IGNORE_CASE)
        mediaFileRegex.matchEntire(clean)?.let { match ->
            val vol = match.groupValues[1]
            val id = match.groupValues[2]
            candidates.add("content://media/$vol/video/media/$id")
        }

        addNormalized(clean)
        addNormalized(fallbackClean)

        if (candidates.isEmpty()) return null

        // Prefer first candidate that can actually be opened for reading
        for (candidate in candidates) {
            if (candidate.startsWith("file://", ignoreCase = true)) {
                val path = runCatching { Uri.parse(candidate).path }.getOrNull()
                if (!path.isNullOrBlank()) {
                    val f = File(path)
                    if (f.exists() && f.length() > 0L && f.canRead()) return candidate
                }
            } else if (candidate.startsWith("content://", ignoreCase = true)) {
                val openable = runCatching {
                    context.contentResolver.openAssetFileDescriptor(Uri.parse(candidate), "r")?.use { true } ?: false
                }.getOrDefault(false)
                if (openable) return candidate
            } else {
                return candidate
            }
        }

        // Fall back to the first normalized candidate (e.g., virtual/mock content URIs in tests)
        return candidates.firstOrNull()
    }

    private fun resolveDurationMs(item: LocalFileEntity): Long {
        if (item.durationMs > 0L) return item.durationMs
        val raw = item.durationFormatted.trim()
        if (raw.isBlank()) return 0L
        val parts = raw.split(":").mapNotNull { it.trim().toLongOrNull() }
        val seconds = when (parts.size) {
            2 -> (parts[0] * 60L) + parts[1]
            3 -> (parts[0] * 3600L) + (parts[1] * 60L) + parts[2]
            else -> 0L
        }
        return (seconds * 1000L).coerceAtLeast(0L)
    }

    fun filterAndSortLocalMedia(
        items: List<LocalFileEntity>,
        query: String,
        typeFilter: LocalMediaType,
        sortOption: LocalMediaSortOption,
        sortAscending: Boolean = false,
        hideUnderOneMinute: Boolean = false,
        recentPlayedMap: Map<String, Long> = emptyMap(),
        extraMatchPhrases: List<String> = emptyList()
    ): List<LocalFileEntity> {
        val trimmed = query.trim()
        val filtered = items.filter { item ->
            val resolvedType = resolveEntityMediaType(item)
            if (resolvedType != "VIDEO") return@filter false
            val matchesType = when (typeFilter) {
                LocalMediaType.ALL, LocalMediaType.VIDEO -> true
                LocalMediaType.AUDIO, LocalMediaType.IMAGE -> false
            }
            val matchesDuration = if (hideUnderOneMinute) {
                val ms = resolveDurationMs(item)
                ms <= 0L || ms >= 60_000L
            } else {
                true
            }
            val matchesQuery = trimmed.isBlank() ||
                com.example.data.RahmaCatalog.matchesDeepContentQuery(
                    fields = listOf(
                        item.displayName,
                        item.folderName,
                        item.mimeType,
                        item.publisherName,
                        item.folderPath
                    ),
                    query = trimmed,
                    extraAliases = extraMatchPhrases
                )
            matchesType && matchesDuration && matchesQuery
        }

        val comparator: Comparator<LocalFileEntity> = when (sortOption) {
            LocalMediaSortOption.MODIFIED_DATE -> if (sortAscending) {
                compareBy<LocalFileEntity> {
                    (it.dateModified.takeIf { d -> d > 0L } ?: it.addedAt.takeIf { d -> d > 0L }) ?: Long.MAX_VALUE
                }
            } else {
                compareByDescending<LocalFileEntity> {
                    it.dateModified.takeIf { d -> d > 0L } ?: it.addedAt
                }
            }

            LocalMediaSortOption.DATE -> if (sortAscending) {
                compareBy<LocalFileEntity> {
                    (it.addedAt.takeIf { d -> d > 0L } ?: it.dateModified.takeIf { d -> d > 0L }) ?: Long.MAX_VALUE
                }
            } else {
                compareByDescending<LocalFileEntity> {
                    it.addedAt.takeIf { d -> d > 0L } ?: it.dateModified
                }
            }

            LocalMediaSortOption.DATE_DESC -> if (sortAscending) {
                compareBy<LocalFileEntity> {
                    (it.dateModified.takeIf { d -> d > 0L } ?: it.addedAt.takeIf { d -> d > 0L }) ?: Long.MAX_VALUE
                }
            } else {
                compareByDescending<LocalFileEntity> {
                    it.dateModified.takeIf { d -> d > 0L } ?: it.addedAt
                }
            }

            LocalMediaSortOption.DATE_ASC -> compareBy<LocalFileEntity> {
                (it.dateModified.takeIf { d -> d > 0L } ?: it.addedAt.takeIf { d -> d > 0L }) ?: Long.MAX_VALUE
            }

            LocalMediaSortOption.NAME_ASC -> compareBy<LocalFileEntity> {
                it.displayName.lowercase()
            }.thenByDescending { maxOf(it.dateModified, it.addedAt) }
                .let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.FOLDER -> compareBy<LocalFileEntity> {
                it.folderName.lowercase()
            }.thenByDescending { maxOf(it.dateModified, it.addedAt) }
                .let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.SIZE_DESC -> compareByDescending<LocalFileEntity> {
                it.sizeBytes
            }.thenByDescending { maxOf(it.dateModified, it.addedAt) }
                .let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.DURATION -> compareByDescending<LocalFileEntity> {
                resolveDurationMs(it)
            }.thenByDescending { maxOf(it.dateModified, it.addedAt) }
                .let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.STATUS -> compareByDescending<LocalFileEntity> { file ->
                val playedAt = recentPlayedMap["local_${file.id}"] ?: recentPlayedMap[file.id] ?: 0L
                if (playedAt > 0L) 1 else 0
            }.thenByDescending { file ->
                maxOf(file.dateModified, file.addedAt)
            }.let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.WATCH_TIME -> compareByDescending<LocalFileEntity> { file ->
                recentPlayedMap["local_${file.id}"] ?: recentPlayedMap[file.id] ?: 0L
            }.thenByDescending { maxOf(it.dateModified, it.addedAt) }
                .let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.TYPE -> compareBy<LocalFileEntity> {
                resolveEntityMediaType(it)
            }.thenBy { it.mimeType.lowercase() }
                .thenBy { it.displayName.lowercase() }
                .let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.FRAME_RATE -> compareByDescending<LocalFileEntity> {
                it.frameRateFps
            }.thenByDescending { it.widthPx * it.heightPx }
                .let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.PATH -> compareBy<LocalFileEntity> {
                it.folderPath.ifBlank { "${it.folderName}/${it.displayName}" }.lowercase()
            }.let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.RESOLUTION -> compareByDescending<LocalFileEntity> {
                it.widthPx.toLong() * it.heightPx.toLong()
            }.thenByDescending { it.sizeBytes }
                .let { if (sortAscending) it.reversed() else it }
        }

        return filtered.sortedWith(comparator)
    }

    fun groupFilesByFolder(
        files: List<LocalFileEntity>,
        sortOption: LocalMediaSortOption = LocalMediaSortOption.DATE_DESC,
        sortAscending: Boolean = false
    ): List<LocalFolderSummary> {
        if (files.isEmpty()) return emptyList()
        val summaries = files
            .groupBy { it.folderName.trim().ifBlank { "التخزين المحلي" } }
            .map { (folderName, folderFiles) ->
                LocalFolderSummary(
                    folderName = folderName,
                    files = folderFiles,
                    videoCount = folderFiles.count { resolveEntityMediaType(it) == "VIDEO" },
                    audioCount = 0,
                    totalSizeBytes = folderFiles.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                )
            }
        val comparator: Comparator<LocalFolderSummary> = when (sortOption) {
            LocalMediaSortOption.DATE_ASC -> compareBy<LocalFolderSummary> { s ->
                s.files.minOfOrNull { f -> f.dateModified.takeIf { d -> d > 0L } ?: f.addedAt } ?: 0L
            }.thenBy { it.folderName.lowercase() }

            LocalMediaSortOption.DATE -> compareByDescending<LocalFolderSummary> { s ->
                s.files.maxOfOrNull { f -> f.addedAt.takeIf { d -> d > 0L } ?: f.dateModified } ?: 0L
            }.thenBy { it.folderName.lowercase() }
                .let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.NAME_ASC -> compareBy<LocalFolderSummary> {
                it.folderName.lowercase()
            }.let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.SIZE_DESC -> compareByDescending<LocalFolderSummary> {
                it.totalSizeBytes
            }.thenBy { it.folderName.lowercase() }
                .let { if (sortAscending) it.reversed() else it }

            LocalMediaSortOption.DURATION -> compareByDescending<LocalFolderSummary> { s ->
                s.files.maxOfOrNull { resolveDurationMs(it) } ?: 0L
            }.thenBy { it.folderName.lowercase() }
                .let { if (sortAscending) it.reversed() else it }

            else -> compareByDescending<LocalFolderSummary> { s ->
                s.files.maxOfOrNull { f -> f.dateModified.takeIf { d -> d > 0L } ?: f.addedAt } ?: 0L
            }.thenBy { it.folderName.lowercase() }
                .let { if (sortAscending) it.reversed() else it }
        }
        return summaries.sortedWith(comparator)
    }

    fun resolveEntityMediaType(item: LocalFileEntity): String {
        if (com.example.data.DownloadFolderManager.hasFullVideoSuffix(item.displayName) ||
            com.example.data.DownloadFolderManager.hasFullVideoSuffix(item.folderPath)
        ) {
            return "VIDEO"
        }
        if (item.mediaType == "VIDEO" || item.mediaType == "AUDIO") return item.mediaType
        return classifyMediaType(item.mimeType, item.displayName) ?: "OTHER"
    }

    /**
     * Classifies whether a local video file belongs in the Reels / Shorts section:
     * - Portrait / vertically cropped (`heightPx > widthPx`) -> true
     * - Short video clip (`1..60s`) -> true
     * - Longer non-portrait videos and audio files -> false
     */
    fun isShortOrPortraitLocalFile(item: LocalFileEntity): Boolean {
        if (resolveEntityMediaType(item) != "VIDEO") return false
        if (item.widthPx > 0 && item.heightPx > item.widthPx) return true
        val effectiveDurationMs = when {
            item.durationMs > 0L -> item.durationMs
            else -> getCachedDurationMs(item.uriString).takeIf { it > 0L }
                ?: getCachedDurationMs(item.folderPath).takeIf { it > 0L }
                ?: 0L
        }
        val durationSec = if (effectiveDurationMs > 0L) {
            (effectiveDurationMs / 1000L).toInt()
        } else {
            com.example.data.RahmaCatalog.parseDurationSecondsForShorts(item.durationFormatted)
        }
        return durationSec in 1..60
    }

    fun classifyMediaType(mimeType: String, fileName: String): String? {
        if (com.example.data.DownloadFolderManager.hasFullVideoSuffix(fileName)) return "VIDEO"
        val lowerMime = mimeType.lowercase()
        val lowerName = fileName.lowercase()
        return when {
            lowerMime.startsWith("video/") || lowerName.endsWith(".mp4") || lowerName.endsWith(".mkv") ||
                lowerName.endsWith(".webm") || lowerName.endsWith(".mov") || lowerName.endsWith(".avi") ||
                lowerName.endsWith(".3gp") || lowerName.endsWith(".flv") || lowerName.endsWith(".m4v") ||
                lowerName.endsWith(".ts") || lowerName.endsWith(".mts") || lowerName.endsWith(".wmv") ||
                lowerName.endsWith(".mpg") || lowerName.endsWith(".mpeg") || lowerName.endsWith(".vob") -> "VIDEO"
            lowerMime.startsWith("audio/") || lowerName.endsWith(".mp3") || lowerName.endsWith(".m4a") ||
                lowerName.endsWith(".wav") || lowerName.endsWith(".aac") || lowerName.endsWith(".ogg") ||
                lowerName.endsWith(".flac") || lowerName.endsWith(".opus") || lowerName.endsWith(".amr") ||
                lowerName.endsWith(".wma") || lowerName.endsWith(".m4b") || lowerName.endsWith(".aiff") ||
                lowerName.endsWith(".mid") -> "AUDIO"
            else -> null
        }
    }

    fun formatResolutionBadge(widthPx: Int, heightPx: Int): String? {
        if (widthPx <= 0 || heightPx <= 0) return null
        val shortEdge = minOf(widthPx, heightPx)
        return when {
            shortEdge >= 2160 -> "4K"
            shortEdge >= 1440 -> "2K"
            shortEdge >= 1080 -> "1080p"
            shortEdge >= 720 -> "720p"
            shortEdge >= 480 -> "480p"
            shortEdge >= 360 -> "360p"
            else -> "${widthPx}×${heightPx}"
        }
    }

    fun resolvePublisherLabel(file: LocalFileEntity): String {
        return file.publisherName.trim()
            .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) && it != "ملف محلي" }
            ?: file.folderName.trim().takeIf { it.isNotBlank() && it != "ملف محلي" && it != "المجلد المحلي" }
            ?: ""
    }

    private fun fallbackMimeForType(mediaType: String): String = when (mediaType) {
        "VIDEO" -> "video/mp4"
        "IMAGE" -> "image/jpeg"
        else -> "audio/mpeg"
    }

    fun formatFileSize(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format("%.2f GB", gb)
            mb >= 1.0 -> String.format("%.1f MB", mb)
            kb >= 1.0 -> String.format("%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0) return "0:00"
        val totalSecs = durationMs / 1000
        val hours = totalSecs / 3600
        val mins = (totalSecs % 3600) / 60
        val secs = totalSecs % 60
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format("%d:%02d", mins, secs)
        }
    }
}
