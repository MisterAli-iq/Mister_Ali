package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import com.example.R
import com.example.data.RahmaCatalog
import com.example.model.Song
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe registry passing per-stream HTTP headers (Referer, User-Agent, cookies)
 * to [RahmaPlaybackService]'s ExoPlayer DataSource without Parcel/Binder loss.
 */
object PlaybackHeaderRegistry {
    private val headersByUri = ConcurrentHashMap<String, Map<String, String>>()
    private val headersByDomain = ConcurrentHashMap<String, Map<String, String>>()

    private fun extractDomainKey(uriString: String): String? {
        val host = runCatching { Uri.parse(uriString)?.host?.lowercase() }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: runCatching { java.net.URI(uriString).host?.lowercase() }.getOrNull()
            ?: return null
        return when {
            host.endsWith("googlevideo.com") -> "googlevideo.com"
            host.endsWith("cdninstagram.com") -> "cdninstagram.com"
            host.endsWith("fbcdn.net") -> "fbcdn.net"
            host.endsWith("tiktokcdn.com") -> "tiktokcdn.com"
            else -> host
        }
    }

    fun registerHeaders(uriString: String, headers: Map<String, String>) {
        val clean = uriString.trim()
        if (clean.isBlank()) return
        val domainKey = extractDomainKey(clean)
        if (headers.isEmpty()) {
            headersByUri.remove(clean)
            if (domainKey != null) {
                headersByDomain.remove(domainKey)
            }
        } else {
            if (headersByUri.size > 64) {
                headersByUri.clear()
            }
            val copy = headers.toMap()
            headersByUri[clean] = copy
            if (domainKey != null) {
                if (headersByDomain.size > 32) headersByDomain.clear()
                headersByDomain[domainKey] = copy
            }
        }
    }

    fun getHeaders(uriString: String): Map<String, String> {
        val clean = uriString.trim()
        headersByUri[clean]?.let { return it }
        val domainKey = extractDomainKey(clean)
        if (domainKey != null) {
            headersByDomain[domainKey]?.let { return it }
        }
        return emptyMap()
    }

    fun clear() {
        headersByUri.clear()
        headersByDomain.clear()
    }
}

/**
 * Thread-safe registry mapping adaptive video-only stream URIs to their paired adaptive audio URI
 * so both [RahmaPlaybackService] and [ShortsScreen] can seamlessly wrap them in a [MergingMediaSource].
 */
object PairedAudioRegistry {
    private val audioByVideoUri = ConcurrentHashMap<String, String>()

    fun register(videoUri: String, audioUri: String?) {
        val cleanVideo = videoUri.trim()
        if (cleanVideo.isBlank()) return
        val cleanAudio = audioUri?.trim()
        if (cleanAudio.isNullOrBlank()) {
            audioByVideoUri.remove(cleanVideo)
        } else {
            if (audioByVideoUri.size > 64) {
                audioByVideoUri.clear()
            }
            audioByVideoUri[cleanVideo] = cleanAudio
        }
    }

    fun getAudioUrl(videoUri: String): String? {
        return audioByVideoUri[videoUri.trim()]
    }

    fun clear() {
        audioByVideoUri.clear()
    }
}

/**
 * Builds rich Media3 [MediaMetadata] and [MediaItem] instances so the Android system
 * media notification, lock screen, and Bluetooth controls display song title, artist name,
 * and album art cleanly.
 */
object MediaSessionMetadataFactory {

    @Volatile
    private var cachedFallbackArtwork: ByteArray? = null

    fun resolveTrackTitle(song: Song): String {
        return song.arabicTitle.trim()
            .ifBlank { song.title.trim() }
            .ifBlank { "✪Mr. Tubi" }
    }

    fun resolveArtistName(song: Song): String {
        if (RahmaCatalog.isOfficialRahmaChannel(song)) {
            return "رحمة رياض"
        }
        val channel = RahmaCatalog.displayChannelName(song)
        return when {
            channel.isBlank() || channel == "مصدر غير محدد" ->
                song.composer.takeIf { it.isNotBlank() } ?: "✪Mr. Tubi"
            else -> channel
        }
    }

    fun resolveAlbumTitle(song: Song): String {
        return if (song.category.displayName == "الكل") {
            "✪Mr. Tubi"
        } else {
            song.category.displayName
        }
    }

    fun loadFallbackArtworkBytes(context: Context): ByteArray? {
        cachedFallbackArtwork?.let { return it }
        return runCatching {
            val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.mrtubi_app_icon_1795338076767)
                ?: return null
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                out.toByteArray()
            }.also { bytes ->
                cachedFallbackArtwork = bytes
            }
        }.getOrNull()
    }

    fun buildMediaMetadata(
        song: Song,
        context: Context? = null,
        fallbackArtworkBytes: ByteArray? = context?.let { loadFallbackArtworkBytes(it) }
    ): MediaMetadata {
        val title = resolveTrackTitle(song)
        val artist = resolveArtistName(song)
        val albumTitle = resolveAlbumTitle(song)
        val subtitle = song.releaseYear.takeIf { it.isNotBlank() }?.let { "$artist • $it" } ?: artist

        val builder = MediaMetadata.Builder()
            .setTitle(title)
            .setDisplayTitle(title)
            .setArtist(artist)
            .setAlbumArtist(artist)
            .setAlbumTitle(albumTitle)
            .setSubtitle(subtitle)
            .setIsPlayable(true)
            .setMediaType(
                if (song.isVideoAvailable) {
                    MediaMetadata.MEDIA_TYPE_VIDEO
                } else {
                    MediaMetadata.MEDIA_TYPE_MUSIC
                }
            )

        val thumb = song.thumbnailUrl?.trim()
        val hasValidRemoteOrLocalThumb = !thumb.isNullOrBlank() && (
            thumb.startsWith("http://", ignoreCase = true) ||
                thumb.startsWith("https://", ignoreCase = true) ||
                thumb.startsWith("content://", ignoreCase = true) ||
                thumb.startsWith("file://", ignoreCase = true)
            )

        if (hasValidRemoteOrLocalThumb) {
            builder.setArtworkUri(Uri.parse(thumb))
        } else if (fallbackArtworkBytes != null && fallbackArtworkBytes.isNotEmpty()) {
            builder.setArtworkData(fallbackArtworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        } else if (context != null) {
            builder.setArtworkUri(
                Uri.parse("android.resource://${context.packageName}/${R.drawable.mrtubi_app_icon_1795338076767}")
            )
        }

        return builder.build()
    }

    fun buildMediaItem(
        song: Song,
        streamUri: String,
        isHls: Boolean,
        context: Context? = null,
        fallbackArtworkBytes: ByteArray? = context?.let { loadFallbackArtworkBytes(it) }
    ): MediaItem {
        val parsedUri = runCatching { Uri.parse(streamUri) }.getOrNull()
        val builder = MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(streamUri)
            .setMediaMetadata(buildMediaMetadata(song, context, fallbackArtworkBytes))
        if (parsedUri != null) {
            builder.setRequestMetadata(
                MediaItem.RequestMetadata.Builder()
                    .setMediaUri(parsedUri)
                    .build()
            )
        }

        if (isHls) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        return builder.build()
    }
}
