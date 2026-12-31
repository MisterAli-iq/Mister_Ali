package com.example.data.firebase

import com.example.data.RahmaCatalog
import com.example.model.YouTubeChannelSummary
import java.security.MessageDigest

/**
 * Ensures a channel is only represented and subscribed ONCE across YouTube ID, @handle, and normalized title.
 */
object ChannelSubscriptionDeduplicator {

    private val GENERIC_TITLES = setOf(
        "يوتيوب",
        "youtube",
        "القناة",
        "قناة",
        "قناة يوتيوب",
        "غير معروف"
    )

    fun normalizeChannelId(raw: String?): String {
        val clean = raw.orEmpty().trim()
        return clean
    }

    fun normalizeHandle(raw: String?): String {
        val stripped = raw.orEmpty().trim().replace(" ", "").trimStart('@').lowercase()
        return if (stripped.isBlank()) "" else "@$stripped"
    }

    fun normalizeTitle(raw: String?): String {
        val norm = RahmaCatalog.normalizeArabic(raw.orEmpty())
            .replace(Regex("[\\p{Punct}•|/]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()
        return if (norm in GENERIC_TITLES) "" else norm
    }

    fun canonicalChannelKey(
        channelId: String,
        channelHandle: String,
        channelTitle: String
    ): String {
        val cleanId = normalizeChannelId(channelId)
        if (cleanId.isNotBlank()) {
            val asciiId = cleanId.replace(Regex("[^a-zA-Z0-9_\\-]"), "")
            if (asciiId.length >= 6) {
                return "id_${asciiId.take(115)}"
            }
        }
        val cleanHandle = normalizeHandle(channelHandle).removePrefix("@")
        if (cleanHandle.isNotBlank()) {
            val asciiHandle = cleanHandle.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .trim('_')
            if (asciiHandle.any { it.isLetterOrDigit() }) {
                return "h_${asciiHandle.take(115)}"
            }
        }
        val seed = normalizeTitle(channelTitle)
            .ifBlank { channelTitle.trim().lowercase() }
            .ifBlank { "channel_default" }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(seed.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(32)
        return "t_$digest"
    }

    fun isSameChannel(
        aId: String,
        aHandle: String,
        aTitle: String,
        bId: String,
        bHandle: String,
        bTitle: String
    ): Boolean {
        val idA = normalizeChannelId(aId)
        val idB = normalizeChannelId(bId)
        if (idA.isNotBlank() && idB.isNotBlank()) {
            return idA == idB
        }

        val handleA = normalizeHandle(aHandle)
        val handleB = normalizeHandle(bHandle)
        if (handleA.isNotBlank() && handleB.isNotBlank()) {
            return handleA == handleB
        }

        val titleA = normalizeTitle(aTitle)
        val titleB = normalizeTitle(bTitle)
        if (titleA.isNotBlank() && titleB.isNotBlank()) {
            return titleA == titleB
        }

        return canonicalChannelKey(aId, aHandle, aTitle) == canonicalChannelKey(bId, bHandle, bTitle)
    }

    fun isSameChannel(a: YouTubeChannelSummary, b: YouTubeChannelSummary): Boolean {
        return isSameChannel(
            aId = a.channelId,
            aHandle = a.handle,
            aTitle = a.title,
            bId = b.channelId,
            bHandle = b.handle,
            bTitle = b.title
        )
    }

    fun mergeSummary(existing: YouTubeChannelSummary, incoming: YouTubeChannelSummary): YouTubeChannelSummary {
        val mergedTitle = when {
            existing.title.isBlank() || normalizeTitle(existing.title).isBlank() ->
                incoming.title.ifBlank { existing.title }
            else -> existing.title
        }
        return YouTubeChannelSummary(
            channelId = existing.channelId.ifBlank { incoming.channelId },
            title = mergedTitle,
            handle = existing.handle.ifBlank { incoming.handle },
            avatarUrl = existing.avatarUrl?.takeIf { it.isNotBlank() } ?: incoming.avatarUrl,
            subscriberCountText = existing.subscriberCountText.ifBlank { incoming.subscriberCountText },
            videoCountText = existing.videoCountText.ifBlank { incoming.videoCountText },
            viewCountText = existing.viewCountText.ifBlank { incoming.viewCountText },
            subscriptionId = existing.subscriptionId.ifBlank { incoming.subscriptionId },
            uploadsPlaylistId = existing.uploadsPlaylistId.ifBlank { incoming.uploadsPlaylistId }
        )
    }

    fun deduplicateSummaries(items: List<YouTubeChannelSummary>): List<YouTubeChannelSummary> {
        val result = mutableListOf<YouTubeChannelSummary>()
        for (item in items) {
            val cleanTitle = item.title.trim()
            val cleanId = item.channelId.trim()
            val cleanHandle = item.handle.trim()
            if (cleanTitle.isBlank() && cleanId.isBlank() && cleanHandle.isBlank()) continue
            val existingIndex = result.indexOfFirst { cur -> isSameChannel(cur, item) }
            if (existingIndex >= 0) {
                result[existingIndex] = mergeSummary(result[existingIndex], item)
            } else {
                result.add(item)
            }
        }
        return result
    }
}
