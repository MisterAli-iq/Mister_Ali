package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserFavorite(
    @DocumentId val id: String = "",
    val userId: String = "",
    val songId: String = "",
    val songTitle: String = "",
    @ServerTimestamp val addedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSubscription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val channelKey: String = "",
    val channelId: String = "",
    val channelTitle: String = "",
    val channelHandle: String = "",
    val avatarUrl: String? = null,
    val subscriberCountText: String = "",
    @ServerTimestamp val subscribedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserCloudDownload(
    @DocumentId val id: String = "",
    val userId: String = "",
    val downloadKey: String = "",
    val songId: String = "",
    val title: String = "",
    val downloadType: String = "FULL_VIDEO",
    val youtubeVideoId: String = "",
    val sourceUrl: String = "",
    val thumbnailUrl: String = "",
    val channelName: String = "",
    val durationFormatted: String = "",
    val fileSizeFormatted: String = "",
    val downloadQuality: String = "HIGH",
    val shortClip: Boolean = false,
    @ServerTimestamp val downloadedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserWatchHistory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val historyKey: String = "",
    val songId: String = "",
    val title: String = "",
    val youtubeVideoId: String = "",
    val externalUrl: String = "",
    val thumbnailUrl: String = "",
    val durationFormatted: String = "",
    val viewsCount: String = "",
    val channelName: String = "",
    val channelHandle: String = "",
    val mediaType: String = "VIDEO",
    val shortClip: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val playedAt: Timestamp? = null
)
