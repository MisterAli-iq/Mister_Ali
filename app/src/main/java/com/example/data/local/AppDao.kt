package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Favorites
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun getAllFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    suspend fun getAllFavoritesOnce(): List<FavoriteEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE songId = :songId)")
    fun isFavorite(songId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorites(favorites: List<FavoriteEntity>)

    @Query("DELETE FROM favorites WHERE songId = :songId")
    suspend fun removeFavorite(songId: String)

    // Downloads
    @Query("SELECT * FROM downloads ORDER BY downloadedAt DESC")
    fun getAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads ORDER BY downloadedAt DESC")
    suspend fun getAllDownloadsOnce(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE downloadId = :downloadId LIMIT 1")
    suspend fun getDownloadById(downloadId: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE songId = :songId ORDER BY downloadedAt DESC LIMIT 1")
    suspend fun getLatestDownloadForSong(songId: String): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDownload(download: DownloadEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDownloads(downloads: List<DownloadEntity>)

    @Query(
        "UPDATE downloads SET status = :status, progressPercent = :percent, downloadedBytes = :downloadedBytes, totalBytes = :totalBytes, fileSizeFormatted = :sizeFormatted, errorMessage = :errorMessage WHERE downloadId = :downloadId"
    )
    suspend fun updateDownloadProgress(
        downloadId: String,
        status: String,
        percent: Int,
        downloadedBytes: Long,
        totalBytes: Long,
        sizeFormatted: String,
        errorMessage: String = ""
    )

    @Query("UPDATE downloads SET status = :status, errorMessage = :errorMessage WHERE downloadId = :downloadId")
    suspend fun updateDownloadStatus(downloadId: String, status: String, errorMessage: String = "")

    @Query("UPDATE downloads SET thumbnailLocalPath = :thumbnailLocalPath WHERE downloadId = :downloadId")
    suspend fun updateDownloadThumbnailLocalPath(downloadId: String, thumbnailLocalPath: String)

    @Query("UPDATE downloads SET title = :newTitle, localFilePath = :newLocalFilePath WHERE downloadId = :downloadId")
    suspend fun updateDownloadTitleAndPath(downloadId: String, newTitle: String, newLocalFilePath: String)

    @Query("UPDATE local_files SET displayName = :newTitle, uriString = :newUriString, folderPath = :newFolderPath WHERE folderPath = :oldFolderPath OR uriString = :oldUriString")
    suspend fun updateLocalFileTitleAndPath(
        oldFolderPath: String,
        oldUriString: String,
        newTitle: String,
        newUriString: String,
        newFolderPath: String
    )

    @Query("UPDATE local_files SET thumbnailLocalPath = :thumbnailLocalPath WHERE id = :id")
    suspend fun updateLocalFileThumbnailPath(id: String, thumbnailLocalPath: String)

    @Query("UPDATE local_files SET durationMs = :durationMs, durationFormatted = :durationFormatted WHERE id = :id OR uriString = :uriString")
    suspend fun updateLocalFileDuration(
        id: String,
        uriString: String,
        durationMs: Long,
        durationFormatted: String
    )

    @Query(
        "UPDATE local_files SET displayName = :displayName, publisherName = :publisherName, thumbnailLocalPath = :thumbnailLocalPath, durationMs = :durationMs, durationFormatted = :durationFormatted WHERE id = :id"
    )
    suspend fun updateLocalFileRecognitionMetadata(
        id: String,
        displayName: String,
        publisherName: String,
        thumbnailLocalPath: String,
        durationMs: Long,
        durationFormatted: String
    )

    @Query("DELETE FROM downloads WHERE downloadId = :downloadId")
    suspend fun deleteDownload(downloadId: String)

    @Query("SELECT * FROM downloads WHERE youtubeVideoId = :youtubeVideoId AND youtubeVideoId != ''")
    suspend fun getDownloadsByYoutubeVideoId(youtubeVideoId: String): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE songId = :songId")
    suspend fun getDownloadsBySongId(songId: String): List<DownloadEntity>

    @Query("DELETE FROM downloads WHERE youtubeVideoId = :youtubeVideoId AND youtubeVideoId != '' AND downloadType = :downloadType")
    suspend fun deleteDownloadsByVideoAndType(youtubeVideoId: String, downloadType: String)

    @Query("DELETE FROM downloads WHERE songId = :songId")
    suspend fun deleteDownloadsForSong(songId: String)

    @Query("DELETE FROM downloads WHERE localFilePath = :localFilePath AND localFilePath != ''")
    suspend fun deleteDownloadsByLocalPath(localFilePath: String)

    @Query("DELETE FROM local_files WHERE folderPath = :localFilePath OR uriString = :uriString")
    suspend fun deleteLocalFilesByPathOrUri(localFilePath: String, uriString: String)

    @Query("DELETE FROM downloads")
    suspend fun clearAllDownloads()

    @Query("SELECT EXISTS(SELECT 1 FROM downloads WHERE songId = :songId AND status = 'COMPLETED')")
    fun isSongDownloaded(songId: String): Flow<Boolean>

    // Notifications
    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun getAllNotifications(): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Query("SELECT * FROM notifications WHERE id = :id LIMIT 1")
    suspend fun getNotificationById(id: String): NotificationEntity?

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationAsRead(id: String)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllNotificationsAsRead()

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun getUnreadNotificationCount(): Flow<Int>

    // Local Files
    @Query("SELECT * FROM local_files ORDER BY addedAt DESC")
    fun getAllLocalFiles(): Flow<List<LocalFileEntity>>

    @Query("SELECT * FROM local_files ORDER BY addedAt DESC")
    suspend fun getAllLocalFilesOnce(): List<LocalFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocalFile(file: LocalFileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocalFiles(files: List<LocalFileEntity>)

    @Query("DELETE FROM local_files WHERE id = :id")
    suspend fun deleteLocalFile(id: String)

    @Query("DELETE FROM local_files")
    suspend fun clearLocalFiles()

    @androidx.room.Transaction
    suspend fun replaceAllLocalFiles(files: List<LocalFileEntity>) {
        clearLocalFiles()
        if (files.isNotEmpty()) {
            files.chunked(250).forEach { batch ->
                insertLocalFiles(batch)
            }
        }
    }

    // Custom Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun getAllPlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylists(playlists: List<PlaylistEntity>)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY addedAt ASC")
    fun getItemsForPlaylist(playlistId: String): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items")
    fun getAllPlaylistItems(): Flow<List<PlaylistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSongToPlaylist(item: PlaylistItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSongsToPlaylists(items: List<PlaylistItemEntity>)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: String, songId: String)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun clearPlaylistItems(playlistId: String)

    // Recent History (up to 100 tracks, deduped cleanly)
    @Query("SELECT * FROM recent_played ORDER BY playedAt DESC LIMIT 100")
    fun getRecentPlayed(): Flow<List<RecentPlayedEntity>>

    @Query("SELECT * FROM recent_played ORDER BY playedAt DESC LIMIT 100")
    suspend fun getRecentPlayedOnce(): List<RecentPlayedEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun recordPlayedSong(recent: RecentPlayedEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun recordPlayedSongs(recents: List<RecentPlayedEntity>)

    @Query("DELETE FROM recent_played WHERE songId = :songId")
    suspend fun deleteRecentPlayed(songId: String)

    @Query("DELETE FROM recent_played WHERE youtubeVideoId != '' AND youtubeVideoId = :youtubeVideoId AND songId != :keepSongId")
    suspend fun deleteRecentByYoutubeId(youtubeVideoId: String, keepSongId: String)

    @Query("DELETE FROM recent_played WHERE externalUrl != '' AND externalUrl = :externalUrl AND songId != :keepSongId")
    suspend fun deleteRecentByExternalUrl(externalUrl: String, keepSongId: String)

    @Query("DELETE FROM recent_played")
    suspend fun clearRecentHistory()

    // Imported Real Media & Reels
    @Query("SELECT * FROM imported_media ORDER BY addedAt DESC")
    fun getAllImportedMedia(): Flow<List<ImportedMediaEntity>>

    @Query("SELECT * FROM imported_media ORDER BY addedAt DESC")
    suspend fun getAllImportedMediaOnce(): List<ImportedMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportedMedia(item: ImportedMediaEntity)

    @Query("DELETE FROM imported_media WHERE id = :id")
    suspend fun deleteImportedMedia(id: String)

    // Cached Official Channel Feed Media (prioritizes @RahmaRiad Official first)
    @Query("SELECT * FROM cached_channel_media ORDER BY isOfficialChannel DESC, publishedAt DESC")
    fun getAllCachedChannelMedia(): Flow<List<CachedChannelMediaEntity>>

    @Query("SELECT * FROM cached_channel_media")
    suspend fun getAllCachedChannelMediaOnce(): List<CachedChannelMediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCachedChannelMedia(items: List<CachedChannelMediaEntity>)

    @Query("DELETE FROM cached_channel_media WHERE id NOT IN (SELECT songId FROM playlist_items)")
    suspend fun clearCachedChannelMedia()

    // Real User Comments on Reels & Player
    @Query("SELECT * FROM reel_comments WHERE reelId = :reelId ORDER BY createdAt DESC")
    fun getCommentsForReel(reelId: String): Flow<List<ReelCommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReelComment(comment: ReelCommentEntity)

    // Real Persistent Likes for Reels & Songs
    @Query("SELECT * FROM reel_likes ORDER BY likedAt DESC")
    fun getAllReelLikes(): Flow<List<ReelLikeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReelLike(like: ReelLikeEntity)

    @Query("DELETE FROM reel_likes WHERE reelId = :reelId")
    suspend fun removeReelLike(reelId: String)

    // Featured Songs Preferences
    @Query("SELECT * FROM featured_preferences ORDER BY updatedAt DESC")
    fun getAllFeaturedPreferences(): Flow<List<FeaturedPreferenceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFeaturedPreference(pref: FeaturedPreferenceEntity)
}
