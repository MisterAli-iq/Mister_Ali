package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.DownloadFolderManager
import com.example.data.DownloadedVideoRecognizer
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirebaseRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun sanitizeDocId(rawId: String): String {
        val cleaned = rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        return cleaned.ifBlank { "item_${rawId.hashCode().toUInt()}" }
    }

    fun buildCanonicalDownloadKey(
        youtubeVideoId: String,
        songId: String,
        title: String,
        downloadType: String
    ): String {
        val safeType = if (downloadType.equals("AUDIO_ONLY", ignoreCase = true)) "AUDIO_ONLY" else "FULL_VIDEO"
        val cleanYt = youtubeVideoId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "")
        if (cleanYt.isNotBlank()) {
            return "yt_${cleanYt}_$safeType".take(120)
        }
        val cleanSongId = songId.trim()
            .removePrefix("cloud_dl_")
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        if (cleanSongId.isNotBlank() &&
            !cleanSongId.startsWith("custom_dl_song_") &&
            !cleanSongId.startsWith("dl_song_")
        ) {
            return "sg_${cleanSongId}_$safeType".take(120)
        }
        val normTitle = DownloadFolderManager.normalizeTitleForMatch(title).ifBlank { title.trim() }
        val digest = java.security.MessageDigest.getInstance("SHA-1")
            .digest("$normTitle|$safeType".toByteArray(Charsets.UTF_8))
        val hex = digest.take(12).joinToString("") { "%02x".format(it) }
        return "dl_${hex}_$safeType"
    }

    fun buildCanonicalHistoryKey(youtubeVideoId: String, songId: String, title: String): String {
        val cleanYt = youtubeVideoId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "")
        if (cleanYt.isNotBlank()) {
            return "yt_$cleanYt".take(120)
        }
        val cleanSongId = songId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        if (cleanSongId.isNotBlank()) {
            return "hs_$cleanSongId".take(120)
        }
        val normTitle = DownloadFolderManager.normalizeTitleForMatch(title).ifBlank { title.trim() }
        val digest = java.security.MessageDigest.getInstance("SHA-1")
            .digest(normTitle.toByteArray(Charsets.UTF_8))
        val hex = digest.take(12).joinToString("") { "%02x".format(it) }
        return "hs_$hex"
    }

    suspend fun syncUserProfile(userId: String, displayName: String, email: String, photoUrl: String?) {
        val path = "users/$userId"
        val docRef = db.collection("users").document(userId)
        val safeName = displayName.trim().ifBlank { "مستخدم ✪Mr. Tubi" }.take(100)
        val safeEmail = email.trim().takeIf { it.length >= 3 }?.take(200) ?: "$userId@users.mrtubi"
        val safePhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() && it.length <= 1000 }
        try {
            val existingSnapshot = docRef.get().await()
            if (!existingSnapshot.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to userId,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) {
                    payload["photoUrl"] = safePhoto
                }
                docRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) {
                    updateMap["photoUrl"] = safePhoto
                }
                docRef.update(updateMap).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
    }

    fun observeFavorites(userId: String): Flow<List<UserFavorite>> = flow {
        val path = "users/$userId/favorites"
        val query = db.collection("users").document(userId).collection("favorites")
        query.snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull {
                    it.toObject(UserFavorite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun addFavorite(userId: String, songId: String, songTitle: String) {
        val safeSongId = sanitizeDocId(songId)
        val safeTitle = songTitle.trim().ifBlank { "مقطع مفضل" }.take(200)
        val path = "users/$userId/favorites/$safeSongId"
        val docRef = db.collection("users").document(userId).collection("favorites").document(safeSongId)
        val payload = mapOf(
            "userId" to userId,
            "songId" to safeSongId,
            "songTitle" to safeTitle,
            "addedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            throw e
        }
    }

    suspend fun removeFavorite(userId: String, songId: String) {
        val safeSongId = sanitizeDocId(songId)
        val path = "users/$userId/favorites/$safeSongId"
        val docRef = db.collection("users").document(userId).collection("favorites").document(safeSongId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    fun observeSubscriptions(userId: String): Flow<List<UserSubscription>> = flow {
        val path = "users/$userId/subscriptions"
        val query = db.collection("users").document(userId).collection("subscriptions")
        query.snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull {
                    it.toObject(UserSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun upsertSubscription(
        userId: String,
        channelId: String,
        channelHandle: String,
        channelTitle: String,
        avatarUrl: String?,
        subscriberCountText: String
    ): Result<String> {
        val cleanChannelId = ChannelSubscriptionDeduplicator.normalizeChannelId(channelId).take(128)
        val cleanHandle = ChannelSubscriptionDeduplicator.normalizeHandle(channelHandle).take(120)
        val safeTitle = channelTitle.trim().ifBlank { cleanHandle.ifBlank { "القناة" } }.take(200)
        val safeAvatar = avatarUrl?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) && it.length <= 1000 }
        val safeSubsText = subscriberCountText.trim().take(80)
        val canonicalKey = ChannelSubscriptionDeduplicator.canonicalChannelKey(
            channelId = cleanChannelId,
            channelHandle = cleanHandle,
            channelTitle = safeTitle
        )
        val collectionRef = db.collection("users").document(userId).collection("subscriptions")
        val targetPath = "users/$userId/subscriptions/$canonicalKey"

        return try {
            val existingDocs = collectionRef.get().await().documents.mapNotNull { doc ->
                val model = doc.toObject(UserSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (model != null) doc.id to model else null
            }
            val matchingAlias = existingDocs.filter { (_, sub) ->
                ChannelSubscriptionDeduplicator.isSameChannel(
                    aId = cleanChannelId,
                    aHandle = cleanHandle,
                    aTitle = safeTitle,
                    bId = sub.channelId,
                    bHandle = sub.channelHandle,
                    bTitle = sub.channelTitle
                )
            }
            val targetExisting = matchingAlias.firstOrNull { (docId, _) -> docId == canonicalKey }?.second

            val mergedId = cleanChannelId.ifBlank { matchingAlias.firstNotNullOfOrNull { it.second.channelId.takeIf(String::isNotBlank) }.orEmpty() }
            val mergedHandle = cleanHandle.ifBlank { matchingAlias.firstNotNullOfOrNull { it.second.channelHandle.takeIf(String::isNotBlank) }.orEmpty() }
            val mergedAvatar = safeAvatar ?: matchingAlias.firstNotNullOfOrNull { it.second.avatarUrl?.takeIf(String::isNotBlank) }
            val mergedSubs = safeSubsText.ifBlank { matchingAlias.firstNotNullOfOrNull { it.second.subscriberCountText.takeIf(String::isNotBlank) }.orEmpty() }

            val targetDocRef = collectionRef.document(canonicalKey)
            if (targetExisting != null) {
                val updateMap = mutableMapOf<String, Any?>(
                    "channelId" to mergedId,
                    "channelTitle" to safeTitle,
                    "channelHandle" to mergedHandle,
                    "avatarUrl" to mergedAvatar,
                    "subscriberCountText" to mergedSubs,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                targetDocRef.update(updateMap).await()
            } else {
                val createMap = mutableMapOf<String, Any?>(
                    "userId" to userId,
                    "channelKey" to canonicalKey,
                    "channelId" to mergedId,
                    "channelTitle" to safeTitle,
                    "channelHandle" to mergedHandle,
                    "avatarUrl" to mergedAvatar,
                    "subscriberCountText" to mergedSubs,
                    "subscribedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                targetDocRef.set(createMap).await()
            }

            matchingAlias.forEach { (aliasDocId, _) ->
                if (aliasDocId != canonicalKey) {
                    runCatching { collectionRef.document(aliasDocId).delete().await() }
                }
            }
            Result.success(canonicalKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun removeSubscription(
        userId: String,
        channelId: String,
        channelHandle: String,
        channelTitle: String
    ): Result<Unit> {
        val canonicalKey = ChannelSubscriptionDeduplicator.canonicalChannelKey(
            channelId = channelId,
            channelHandle = channelHandle,
            channelTitle = channelTitle
        )
        val collectionRef = db.collection("users").document(userId).collection("subscriptions")
        val targetPath = "users/$userId/subscriptions/$canonicalKey"
        return try {
            val existingDocs = collectionRef.get().await().documents.mapNotNull { doc ->
                val model = doc.toObject(UserSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (model != null) doc.id to model else null
            }
            val keysToDelete = existingDocs
                .filter { (docId, sub) ->
                    docId == canonicalKey || ChannelSubscriptionDeduplicator.isSameChannel(
                        aId = channelId,
                        aHandle = channelHandle,
                        aTitle = channelTitle,
                        bId = sub.channelId,
                        bHandle = sub.channelHandle,
                        bTitle = sub.channelTitle
                    )
                }
                .map { it.first }
                .ifEmpty { listOf(canonicalKey) }
                .distinct()

            for (docId in keysToDelete) {
                collectionRef.document(docId).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, targetPath)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Cloud Downloads Sync (/users/{userId}/downloads/{downloadKey})
    // -------------------------------------------------------------------------

    fun observeCloudDownloads(userId: String): Flow<List<UserCloudDownload>> = flow {
        val path = "users/$userId/downloads"
        val query = db.collection("users").document(userId).collection("downloads")
        query.snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull {
                    it.toObject(UserCloudDownload::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedByDescending { it.downloadedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun upsertCloudDownload(
        userId: String,
        songId: String,
        title: String,
        downloadType: String,
        youtubeVideoId: String,
        sourceUrl: String,
        thumbnailUrl: String,
        channelName: String,
        durationFormatted: String,
        fileSizeFormatted: String,
        downloadQuality: String,
        shortClip: Boolean
    ): Result<String> {
        val safeType = if (downloadType.equals("AUDIO_ONLY", ignoreCase = true)) "AUDIO_ONLY" else "FULL_VIDEO"
        val cleanTitle = DownloadFolderManager.cleanRecognizedVideoTitle(title).take(250).ifBlank { "فيديو" }
        val cleanYtId = youtubeVideoId.trim().take(64)
        val cleanSourceUrl = sourceUrl.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.take(1000)
            ?: if (cleanYtId.isNotBlank()) "https://www.youtube.com/watch?v=$cleanYtId" else ""
        val cleanThumb = thumbnailUrl.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.take(1000)
            ?: if (cleanYtId.isNotBlank()) "https://i.ytimg.com/vi/$cleanYtId/hqdefault.jpg" else ""
        val cleanChannel = DownloadedVideoRecognizer.sanitizeChannelName(channelName).take(200)
        val cleanDuration = durationFormatted.trim().take(32)
        val cleanSize = fileSizeFormatted.trim().take(40)
        val cleanQuality = downloadQuality.trim().takeIf { it.isNotBlank() && !it.equals("LOCAL", ignoreCase = true) }
            ?.take(40) ?: "HIGH"
        val canonicalKey = buildCanonicalDownloadKey(cleanYtId, songId, cleanTitle, safeType)
        val safeSongId = songId.trim().ifBlank { canonicalKey }.take(128)
        val docRef = db.collection("users").document(userId).collection("downloads").document(canonicalKey)
        val path = "users/$userId/downloads/$canonicalKey"

        return try {
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updateMap = mapOf<String, Any?>(
                    "songId" to safeSongId,
                    "title" to cleanTitle,
                    "downloadType" to safeType,
                    "youtubeVideoId" to cleanYtId,
                    "sourceUrl" to cleanSourceUrl,
                    "thumbnailUrl" to cleanThumb,
                    "channelName" to cleanChannel,
                    "durationFormatted" to cleanDuration,
                    "fileSizeFormatted" to cleanSize,
                    "downloadQuality" to cleanQuality,
                    "shortClip" to shortClip,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updateMap).await()
            } else {
                val createMap = mapOf<String, Any?>(
                    "userId" to userId,
                    "downloadKey" to canonicalKey,
                    "songId" to safeSongId,
                    "title" to cleanTitle,
                    "downloadType" to safeType,
                    "youtubeVideoId" to cleanYtId,
                    "sourceUrl" to cleanSourceUrl,
                    "thumbnailUrl" to cleanThumb,
                    "channelName" to cleanChannel,
                    "durationFormatted" to cleanDuration,
                    "fileSizeFormatted" to cleanSize,
                    "downloadQuality" to cleanQuality,
                    "shortClip" to shortClip,
                    "downloadedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
            }
            Result.success(canonicalKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeCloudDownload(
        userId: String,
        youtubeVideoId: String,
        songId: String,
        title: String,
        downloadType: String,
        explicitDownloadKey: String = ""
    ): Result<Unit> {
        val collectionRef = db.collection("users").document(userId).collection("downloads")
        val canonicalKey = explicitDownloadKey.trim().takeIf { it.isNotBlank() && it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
            ?: buildCanonicalDownloadKey(youtubeVideoId, songId, title, downloadType)
        val path = "users/$userId/downloads/$canonicalKey"
        val cleanYt = youtubeVideoId.trim()
        val normTitle = DownloadFolderManager.normalizeTitleForMatch(title)

        return try {
            val keysToDelete = linkedSetOf(canonicalKey)
            val existingDocs = runCatching { collectionRef.get().await().documents }.getOrDefault(emptyList())
            for (doc in existingDocs) {
                val model = doc.toObject(UserCloudDownload::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: continue
                val sameType = downloadType.isBlank() || model.downloadType.equals(downloadType, ignoreCase = true)
                val matchesById = (cleanYt.isNotBlank() && model.youtubeVideoId.equals(cleanYt, ignoreCase = true) && sameType) ||
                    (songId.isNotBlank() && model.songId == songId && sameType)
                val matchesByTitle = normTitle.length >= 4 && sameType &&
                    DownloadFolderManager.normalizeTitleForMatch(model.title) == normTitle
                if (doc.id == canonicalKey || matchesById || matchesByTitle) {
                    keysToDelete.add(doc.id)
                }
            }
            for (docId in keysToDelete) {
                collectionRef.document(docId).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllCloudDownloads(userId: String): Result<Unit> {
        val collectionRef = db.collection("users").document(userId).collection("downloads")
        val path = "users/$userId/downloads"
        return try {
            val docs = collectionRef.get().await().documents
            for (doc in docs) {
                collectionRef.document(doc.id).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Cloud Watch History Sync (/users/{userId}/watch_history/{historyKey})
    // -------------------------------------------------------------------------

    fun observeWatchHistory(userId: String): Flow<List<UserWatchHistory>> = flow {
        val path = "users/$userId/watch_history"
        val query = db.collection("users").document(userId).collection("watch_history")
        query.snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull {
                    it.toObject(UserWatchHistory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedByDescending { it.playedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun upsertWatchHistory(
        userId: String,
        songId: String,
        title: String,
        youtubeVideoId: String,
        externalUrl: String,
        thumbnailUrl: String,
        durationFormatted: String,
        viewsCount: String,
        channelName: String,
        channelHandle: String,
        mediaType: String,
        shortClip: Boolean
    ): Result<String> {
        val cleanTitle = DownloadFolderManager.cleanRecognizedVideoTitle(title).take(250).ifBlank { "فيديو" }
        val cleanYtId = youtubeVideoId.trim().take(64)
        val cleanUrl = externalUrl.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.take(1000)
            ?: if (cleanYtId.isNotBlank()) "https://www.youtube.com/watch?v=$cleanYtId" else ""
        val cleanThumb = thumbnailUrl.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.take(1000)
            ?: if (cleanYtId.isNotBlank()) "https://i.ytimg.com/vi/$cleanYtId/hqdefault.jpg" else ""
        val cleanChannel = DownloadedVideoRecognizer.sanitizeChannelName(channelName).take(200)
        val cleanHandle = channelHandle.trim().take(120)
        val safeMediaType = if (mediaType.equals("AUDIO", ignoreCase = true)) "AUDIO" else "VIDEO"
        val canonicalKey = buildCanonicalHistoryKey(cleanYtId, songId, cleanTitle)
        val safeSongId = songId.trim().ifBlank { canonicalKey }.take(128)
        val docRef = db.collection("users").document(userId).collection("watch_history").document(canonicalKey)
        val path = "users/$userId/watch_history/$canonicalKey"

        return try {
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updateMap = mapOf<String, Any?>(
                    "songId" to safeSongId,
                    "title" to cleanTitle,
                    "youtubeVideoId" to cleanYtId,
                    "externalUrl" to cleanUrl,
                    "thumbnailUrl" to cleanThumb,
                    "durationFormatted" to durationFormatted.trim().take(32),
                    "viewsCount" to viewsCount.trim().take(80),
                    "channelName" to cleanChannel,
                    "channelHandle" to cleanHandle,
                    "mediaType" to safeMediaType,
                    "shortClip" to shortClip,
                    "playedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updateMap).await()
            } else {
                val createMap = mapOf<String, Any?>(
                    "userId" to userId,
                    "historyKey" to canonicalKey,
                    "songId" to safeSongId,
                    "title" to cleanTitle,
                    "youtubeVideoId" to cleanYtId,
                    "externalUrl" to cleanUrl,
                    "thumbnailUrl" to cleanThumb,
                    "durationFormatted" to durationFormatted.trim().take(32),
                    "viewsCount" to viewsCount.trim().take(80),
                    "channelName" to cleanChannel,
                    "channelHandle" to cleanHandle,
                    "mediaType" to safeMediaType,
                    "shortClip" to shortClip,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "playedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
            }
            Result.success(canonicalKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeWatchHistoryItem(
        userId: String,
        songId: String,
        youtubeVideoId: String = ""
    ): Result<Unit> {
        val collectionRef = db.collection("users").document(userId).collection("watch_history")
        val canonicalKey = buildCanonicalHistoryKey(youtubeVideoId, songId, "")
        val path = "users/$userId/watch_history/$canonicalKey"
        return try {
            val keysToDelete = linkedSetOf(canonicalKey)
            val existingDocs = runCatching { collectionRef.get().await().documents }.getOrDefault(emptyList())
            for (doc in existingDocs) {
                val model = doc.toObject(UserWatchHistory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: continue
                if (doc.id == canonicalKey ||
                    model.songId == songId ||
                    (youtubeVideoId.isNotBlank() && model.youtubeVideoId.equals(youtubeVideoId, ignoreCase = true))
                ) {
                    keysToDelete.add(doc.id)
                }
            }
            for (docId in keysToDelete) {
                collectionRef.document(docId).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllWatchHistory(userId: String): Result<Unit> {
        val collectionRef = db.collection("users").document(userId).collection("watch_history")
        val path = "users/$userId/watch_history"
        return try {
            val docs = collectionRef.get().await().documents
            for (doc in docs) {
                collectionRef.document(doc.id).delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
