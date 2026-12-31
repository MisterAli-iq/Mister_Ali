package com.example.data.remote

import android.util.Log
import com.example.model.RahmaReel
import com.example.model.ReelComment
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.YouTubeChannelSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class YouTubeVideoSocialResult(
    val videoId: String,
    val likesCountText: String = "",
    val viewsCountText: String = "",
    val commentsCountText: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val channelHandle: String = "",
    val channelAvatarUrl: String = "",
    val channelSubscribersText: String = "",
    val description: String = "",
    val userRating: String = "", // "like", "dislike", "none", or ""
    val comments: List<ReelComment> = emptyList(),
    val dislikesCountText: String = ""
)

data class YouTubeVideoStatsSnapshot(
    val videoId: String,
    val likesCountText: String = "",
    val viewsCountText: String = "",
    val commentsCountText: String = "",
    val dislikesCountText: String = ""
)

data class YouTubePlaylistRemote(
    val id: String,
    val title: String,
    val description: String = "",
    val itemCount: Int = 0
)

data class YouTubeAccountBundle(
    val myChannel: YouTubeChannelSummary? = null,
    val myChannelVideos: List<Song> = emptyList(),
    val subscriptions: List<YouTubeChannelSummary> = emptyList(),
    val playlists: List<YouTubePlaylistRemote> = emptyList(),
    val playlistVideoMap: Map<String, List<Song>> = emptyMap(),
    val likedVideos: List<Song> = emptyList(),
    val watchHistoryVideos: List<Song> = emptyList()
)

object YouTubeSocialAndAccountService {

    private const val TAG = "YouTubeSocialService"
    private const val YT_DATA_API = "https://www.googleapis.com/youtube/v3"
    private const val INNERTUBE_NEXT = "https://www.youtube.com/youtubei/v1/next?prettyPrint=false"
    private const val CONSENT_COOKIE = "CONSENT=YES+cb.20210328-17-p0.en+FX+999; SOCS=CAI"
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val client get() = OfficialChannelFeedService.httpClient()

    suspend fun fetchVideoDetailsAndComments(
        videoId: String,
        reelId: String,
        oauthToken: String? = null
    ): YouTubeVideoSocialResult = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.isBlank()) return@withContext YouTubeVideoSocialResult(videoId = cleanId)

        coroutineScope {
            val innerTubeDeferred = async {
                runCatching { fetchInnerTubeNextWithComments(cleanId, reelId) }.getOrNull()
            }
            val dataApiStatsDeferred = if (!oauthToken.isNullOrBlank()) {
                async<YouTubeVideoStatsSnapshot?> {
                    runCatching { batchFetchVideoStats(listOf(cleanId), oauthToken)[cleanId] }.getOrNull()
                }
            } else null
            val dataApiCommentsDeferred = if (!oauthToken.isNullOrBlank()) {
                async<List<ReelComment>> {
                    runCatching { fetchDataApiCommentThreads(cleanId, reelId, oauthToken) }.getOrElse { emptyList() }
                }
            } else null
            val ratingDeferred = if (!oauthToken.isNullOrBlank()) {
                async<String> {
                    runCatching { fetchMyVideoRating(cleanId, oauthToken) }.getOrElse { "" }
                }
            } else null

            val inner = innerTubeDeferred.await()
            val stats = dataApiStatsDeferred?.await()
            val apiComments = dataApiCommentsDeferred?.await().orEmpty()
            val rating = ratingDeferred?.await().orEmpty()

            val mergedComments = LinkedHashMap<String, ReelComment>()
            (inner?.second.orEmpty() + apiComments).forEach { c ->
                val dedupeKey = "${c.authorName.trim()}|${c.text.trim()}"
                val existing = mergedComments[dedupeKey]
                if (existing == null || (existing.authorAvatarUrl.isNullOrBlank() && !c.authorAvatarUrl.isNullOrBlank())) {
                    mergedComments[dedupeKey] = c
                }
            }

            val base = inner?.first ?: YouTubeVideoSocialResult(videoId = cleanId)
            base.copy(
                likesCountText = stats?.likesCountText?.takeIf { it.isNotBlank() } ?: base.likesCountText,
                viewsCountText = stats?.viewsCountText?.takeIf { it.isNotBlank() } ?: base.viewsCountText,
                commentsCountText = stats?.commentsCountText?.takeIf { it.isNotBlank() } ?: base.commentsCountText,
                userRating = rating,
                comments = mergedComments.values.toList()
            )
        }
    }

    suspend fun batchFetchVideoStats(
        videoIds: List<String>,
        oauthToken: String?
    ): Map<String, YouTubeVideoStatsSnapshot> = withContext(Dispatchers.IO) {
        if (oauthToken.isNullOrBlank() || videoIds.isEmpty()) return@withContext emptyMap()
        val result = linkedMapOf<String, YouTubeVideoStatsSnapshot>()
        val chunks = videoIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().chunked(45)
        for (chunk in chunks) {
            val idsParam = URLEncoder.encode(chunk.joinToString(","), "UTF-8")
            val body = executeAuthorizedGet("$YT_DATA_API/videos?part=statistics&id=$idsParam", oauthToken) ?: continue
            result.putAll(parseDataApiVideoStats(body))
        }
        result
    }

    suspend fun fetchMyYouTubeAccountBundle(oauthToken: String): YouTubeAccountBundle = withContext(Dispatchers.IO) {
        if (oauthToken.isBlank()) return@withContext YouTubeAccountBundle()
        coroutineScope {
            val myChannelDeferred = async {
                val json = executeAuthorizedGet(
                    "$YT_DATA_API/channels?part=snippet,statistics,contentDetails&mine=true",
                    oauthToken
                )
                json?.let { parseMyChannelJson(it) }
            }
            val subscriptionsDeferred = async {
                val json = executeAuthorizedGet(
                    "$YT_DATA_API/subscriptions?part=snippet&mine=true&maxResults=50&order=alphabetical",
                    oauthToken
                )
                json?.let { parseSubscriptionsJson(it) } ?: emptyList()
            }
            val playlistsDeferred = async {
                val json = executeAuthorizedGet(
                    "$YT_DATA_API/playlists?part=snippet,contentDetails&mine=true&maxResults=25",
                    oauthToken
                )
                json?.let { parsePlaylistsJson(it) } ?: emptyList()
            }
            val likedDeferred = async {
                val json = executeAuthorizedGet(
                    "$YT_DATA_API/videos?part=snippet,contentDetails,statistics&myRating=like&maxResults=30",
                    oauthToken
                )
                json?.let { parseLikedVideosJson(it) } ?: emptyList()
            }
            val activitiesDeferred = async {
                val json = executeAuthorizedGet(
                    "$YT_DATA_API/activities?part=snippet,contentDetails&mine=true&maxResults=30",
                    oauthToken
                )
                json?.let { parseActivityHistoryJson(it) } ?: emptyList()
            }

            val myChannel = myChannelDeferred.await()
            val uploadsSongs = myChannel?.uploadsPlaylistId?.takeIf { it.isNotBlank() }?.let { uploadsId ->
                runCatching {
                    val json = executeAuthorizedGet(
                        "$YT_DATA_API/playlistItems?part=snippet,contentDetails&playlistId=${URLEncoder.encode(uploadsId, "UTF-8")}&maxResults=25",
                        oauthToken
                    )
                    json?.let { parsePlaylistItemsToSongs(it, myChannel.title, myChannel.handle, myChannel.channelId) }
                        ?: emptyList()
                }.getOrDefault(emptyList())
            }.orEmpty()

            val subscriptions = subscriptionsDeferred.await()
            val playlists = playlistsDeferred.await()
            val playlistVideos = linkedMapOf<String, List<Song>>()
            for (pl in playlists.take(8)) {
                val plJson = executeAuthorizedGet(
                    "$YT_DATA_API/playlistItems?part=snippet,contentDetails&playlistId=${URLEncoder.encode(pl.id, "UTF-8")}&maxResults=20",
                    oauthToken
                ) ?: continue
                playlistVideos[pl.id] = parsePlaylistItemsToSongs(plJson, "", "", "")
            }

            YouTubeAccountBundle(
                myChannel = myChannel,
                myChannelVideos = uploadsSongs,
                subscriptions = subscriptions,
                playlists = playlists,
                playlistVideoMap = playlistVideos,
                likedVideos = likedDeferred.await(),
                watchHistoryVideos = activitiesDeferred.await()
            )
        }
    }

    suspend fun rateVideo(
        videoId: String,
        rating: String, // "like", "dislike", "none"
        oauthToken: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (videoId.isBlank() || oauthToken.isBlank()) return@withContext false
        val encodedId = URLEncoder.encode(videoId, "UTF-8")
        val encodedRating = URLEncoder.encode(rating, "UTF-8")
        val req = Request.Builder()
            .url("$YT_DATA_API/videos/rate?id=$encodedId&rating=$encodedRating")
            .post("".toRequestBody("application/json".toMediaType()))
            .header("Authorization", "Bearer $oauthToken")
            .build()
        runCatching {
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun postVideoComment(
        videoId: String,
        reelId: String,
        text: String,
        oauthToken: String
    ): ReelComment? = withContext(Dispatchers.IO) {
        if (videoId.isBlank() || text.isBlank() || oauthToken.isBlank()) return@withContext null
        val payload = JSONObject().apply {
            put("snippet", JSONObject().apply {
                put("videoId", videoId)
                put("topLevelComment", JSONObject().apply {
                    put("snippet", JSONObject().apply {
                        put("textOriginal", text.trim())
                    })
                })
            })
        }.toString()
        val req = Request.Builder()
            .url("$YT_DATA_API/commentThreads?part=snippet")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Authorization", "Bearer $oauthToken")
            .build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val obj = JSONObject(body)
                parseSingleCommentThread(obj, reelId)
            }
        }.getOrNull()
    }

    suspend fun subscribeToChannel(
        channelId: String,
        oauthToken: String
    ): YouTubeChannelSummary? = withContext(Dispatchers.IO) {
        if (channelId.isBlank() || oauthToken.isBlank()) return@withContext null
        val payload = JSONObject().apply {
            put("snippet", JSONObject().apply {
                put("resourceId", JSONObject().apply {
                    put("kind", "youtube#channel")
                    put("channelId", channelId)
                })
            })
        }.toString()
        val req = Request.Builder()
            .url("$YT_DATA_API/subscriptions?part=snippet")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Authorization", "Bearer $oauthToken")
            .build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string() ?: return@use null)
                val subId = json.optString("id").trim()
                val snippet = json.optJSONObject("snippet") ?: return@use null
                val resChannelId = snippet.optJSONObject("resourceId")?.optString("channelId").orEmpty().ifBlank { channelId }
                val title = snippet.optString("title").trim()
                val avatar = snippet.optJSONObject("thumbnails")
                    ?.optJSONObject("high")?.optString("url")
                    ?: snippet.optJSONObject("thumbnails")?.optJSONObject("default")?.optString("url")
                YouTubeChannelSummary(
                    channelId = resChannelId,
                    title = title,
                    avatarUrl = avatar,
                    subscriptionId = subId
                )
            }
        }.getOrNull()
    }

    suspend fun unsubscribeFromChannel(
        subscriptionId: String,
        oauthToken: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (subscriptionId.isBlank() || oauthToken.isBlank()) return@withContext false
        val encoded = URLEncoder.encode(subscriptionId, "UTF-8")
        val req = Request.Builder()
            .url("$YT_DATA_API/subscriptions?id=$encoded")
            .delete()
            .header("Authorization", "Bearer $oauthToken")
            .build()
        runCatching {
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private fun fetchMyVideoRating(videoId: String, oauthToken: String): String {
        val body = executeAuthorizedGet(
            "$YT_DATA_API/videos/getRating?id=${URLEncoder.encode(videoId, "UTF-8")}",
            oauthToken
        ) ?: return ""
        return runCatching {
            JSONObject(body).optJSONArray("items")?.optJSONObject(0)?.optString("rating").orEmpty()
        }.getOrDefault("")
    }

    private fun fetchDataApiCommentThreads(
        videoId: String,
        reelId: String,
        oauthToken: String
    ): List<ReelComment> {
        val encoded = URLEncoder.encode(videoId, "UTF-8")
        val body = executeAuthorizedGet(
            "$YT_DATA_API/commentThreads?part=snippet&videoId=$encoded&order=relevance&maxResults=40",
            oauthToken
        ) ?: return emptyList()
        return parseDataApiCommentThreads(body, reelId)
    }

    private fun fetchInnerTubeNextWithComments(
        videoId: String,
        reelId: String
    ): Pair<YouTubeVideoSocialResult, List<ReelComment>>? {
        val initialPayload = JSONObject().apply {
            put("videoId", videoId)
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "WEB")
                    put("clientVersion", "2.20240726.00.00")
                    put("hl", "ar")
                    put("gl", "IQ")
                })
            })
        }.toString()

        val initialJson = executeInnerTubePost(initialPayload) ?: return null
        val (details, commentsToken) = parseInnerTubeNextDetails(initialJson, videoId)
        val comments = if (!commentsToken.isNullOrBlank()) {
            val contPayload = JSONObject().apply {
                put("continuation", commentsToken)
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20240726.00.00")
                        put("hl", "ar")
                        put("gl", "IQ")
                    })
                })
            }.toString()
            executeInnerTubePost(contPayload)?.let { contJson ->
                parseInnerTubeCommentsResponse(contJson, reelId)
            }.orEmpty()
        } else {
            emptyList()
        }
        return details.copy(comments = comments) to comments
    }

    private fun executeInnerTubePost(payload: String): String? {
        val req = Request.Builder()
            .url(INNERTUBE_NEXT)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", BROWSER_UA)
            .header("Cookie", CONSENT_COOKIE)
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
            .header("Accept-Language", "ar,en;q=0.9")
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        }.onFailure {
            Log.w(TAG, "InnerTube next failed: ${it.message}")
        }.getOrNull()
    }

    private fun executeAuthorizedGet(url: String, oauthToken: String): String? {
        val req = Request.Builder()
            .url(url)
            .get()
            .header("Authorization", "Bearer $oauthToken")
            .header("Accept-Language", "ar,en;q=0.9")
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        }.onFailure {
            Log.w(TAG, "Authorized GET failed: ${it.message}")
        }.getOrNull()
    }

    // region Pure JSON Parsers (Unit-Testable Without Network)

    internal fun parseInnerTubeNextDetails(
        jsonText: String,
        videoId: String
    ): Pair<YouTubeVideoSocialResult, String?> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull()
            ?: return YouTubeVideoSocialResult(videoId = videoId) to null

        var likesCount = ""
        var dislikesCount = ""
        var viewsCount = ""
        var channelId = ""
        var channelName = ""
        var channelHandle = ""
        var channelAvatar = ""
        var subscribersCount = ""
        var description = ""
        var commentsContinuation: String? = null

        fun inspectNode(node: Any?) {
            when (node) {
                is JSONObject -> {
                    if (node.has("videoSecondaryInfoRenderer")) {
                        val sec = node.optJSONObject("videoSecondaryInfoRenderer")
                        val owner = sec?.optJSONObject("owner")?.optJSONObject("videoOwnerRenderer")
                        if (owner != null) {
                            channelName = extractText(owner.optJSONObject("title")).ifBlank { channelName }
                            subscribersCount = extractText(owner.optJSONObject("subscriberCountText")).ifBlank { subscribersCount }
                            val ownerBrowse = owner.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
                            channelId = ownerBrowse?.optString("browseId").orEmpty().ifBlank { channelId }
                            val canonical = ownerBrowse?.optString("canonicalBaseUrl").orEmpty()
                            if (canonical.contains("@") && channelHandle.isBlank()) {
                                channelHandle = "@" + canonical.substringAfter("@").substringBefore("/")
                            }
                            channelAvatar = extractLastThumb(owner.optJSONObject("thumbnail")?.optJSONArray("thumbnails"))
                                .ifBlank { channelAvatar }
                        }
                        val attrDesc = sec?.optJSONObject("attributedDescription")?.optString("content").orEmpty()
                        val legacyDesc = extractText(sec?.optJSONObject("description"))
                        description = attrDesc.ifBlank { legacyDesc }.ifBlank { description }
                    }

                    if (node.has("videoPrimaryInfoRenderer")) {
                        val pri = node.optJSONObject("videoPrimaryInfoRenderer")
                        val vc = pri?.optJSONObject("viewCount")?.optJSONObject("videoViewCountRenderer")
                        val vText = extractText(vc?.optJSONObject("viewCount"))
                            .ifBlank { extractText(vc?.optJSONObject("shortViewCount")) }
                        if (vText.isNotBlank()) viewsCount = vText
                    }

                    if (node.has("segmentedLikeDislikeButtonViewModel")) {
                        val vm = node.optJSONObject("segmentedLikeDislikeButtonViewModel")
                        if (likesCount.isBlank()) {
                            val title = vm
                                ?.optJSONObject("likeButtonViewModel")
                                ?.optJSONObject("likeButtonViewModel")
                                ?.optJSONObject("toggleButtonViewModel")
                                ?.optJSONObject("toggleButtonViewModel")
                                ?.optJSONObject("defaultButtonViewModel")
                                ?.optJSONObject("buttonViewModel")
                                ?.optString("title")
                                .orEmpty()
                                .trim()
                            if (title.isNotBlank() && title.any { it.isDigit() }) {
                                likesCount = title
                            }
                        }
                        if (dislikesCount.isBlank()) {
                            val dislikeTitle = vm
                                ?.optJSONObject("dislikeButtonViewModel")
                                ?.optJSONObject("dislikeButtonViewModel")
                                ?.optJSONObject("toggleButtonViewModel")
                                ?.optJSONObject("toggleButtonViewModel")
                                ?.optJSONObject("defaultButtonViewModel")
                                ?.optJSONObject("buttonViewModel")
                                ?.optString("title")
                                .orEmpty()
                                .trim()
                            if (dislikeTitle.isNotBlank() && dislikeTitle.any { it.isDigit() }) {
                                dislikesCount = dislikeTitle
                            }
                        }
                    }

                    if (node.has("likeFactoid") && likesCount.isBlank()) {
                        val factoid = node.optJSONObject("likeFactoid")?.optJSONObject("factoidRenderer")
                        val valText = factoid?.optJSONObject("value")?.optString("simpleText").orEmpty().trim()
                        if (valText.isNotBlank()) likesCount = valText
                    }

                    if (node.has("toggleButtonRenderer")) {
                        val tbr = node.optJSONObject("toggleButtonRenderer")
                        val iconType = tbr?.optJSONObject("defaultIcon")?.optString("iconType").orEmpty()
                        if (likesCount.isBlank() && iconType.contains("LIKE", ignoreCase = true) && !iconType.contains("DISLIKE", ignoreCase = true)) {
                            val label = extractText(tbr?.optJSONObject("defaultText")).trim()
                            if (label.isNotBlank() && label.any { it.isDigit() }) {
                                likesCount = label
                            }
                        } else if (dislikesCount.isBlank() && iconType.contains("DISLIKE", ignoreCase = true)) {
                            val label = extractText(tbr?.optJSONObject("defaultText")).trim()
                            if (label.isNotBlank() && label.any { it.isDigit() }) {
                                dislikesCount = label
                            }
                        }
                    }

                    if (node.has("itemSectionRenderer")) {
                        val isr = node.optJSONObject("itemSectionRenderer")
                        val sectionId = isr?.optString("sectionIdentifier").orEmpty()
                        val targetId = isr?.optString("targetId").orEmpty()
                        if (sectionId.contains("comment", ignoreCase = true) ||
                            targetId.contains("comment", ignoreCase = true)
                        ) {
                            val contents = isr?.optJSONArray("contents")
                            if (contents != null) {
                                for (i in 0 until contents.length()) {
                                    val token = contents.optJSONObject(i)
                                        ?.optJSONObject("continuationItemRenderer")
                                        ?.optJSONObject("continuationEndpoint")
                                        ?.optJSONObject("continuationCommand")
                                        ?.optString("token")
                                        ?.takeIf { it.isNotBlank() }
                                    if (token != null) {
                                        commentsContinuation = token
                                        break
                                    }
                                }
                            }
                        }
                    }

                    if (commentsContinuation == null && node.has("commentsEntryPointHeaderRenderer")) {
                        val token = extractContinuationTokenAnywhere(root, preferComments = true)
                        if (token != null) commentsContinuation = token
                    }

                    val keys = node.keys()
                    while (keys.hasNext()) {
                        inspectNode(node.opt(keys.next()))
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        inspectNode(node.opt(i))
                    }
                }
            }
        }

        inspectNode(root)

        if (commentsContinuation == null) {
            commentsContinuation = extractContinuationTokenAnywhere(root, preferComments = true)
        }

        return YouTubeVideoSocialResult(
            videoId = videoId,
            likesCountText = likesCount,
            viewsCountText = viewsCount,
            channelId = channelId,
            channelName = channelName,
            channelHandle = channelHandle,
            channelAvatarUrl = channelAvatar,
            channelSubscribersText = subscribersCount,
            description = description,
            dislikesCountText = dislikesCount
        ) to commentsContinuation
    }

    internal fun parseInnerTubeCommentsResponse(
        jsonText: String,
        reelId: String
    ): List<ReelComment> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyList()
        val collected = mutableListOf<ReelComment>()
        val seen = HashSet<String>()

        // 1. Modern frameworkUpdates.entityBatchUpdate.mutations[].payload.commentEntityPayload
        val mutations = root.optJSONObject("frameworkUpdates")
            ?.optJSONObject("entityBatchUpdate")
            ?.optJSONArray("mutations")
        if (mutations != null) {
            for (i in 0 until mutations.length()) {
                val payload = mutations.optJSONObject(i)?.optJSONObject("payload") ?: continue
                val entity = payload.optJSONObject("commentEntityPayload") ?: continue
                val props = entity.optJSONObject("properties") ?: continue
                val text = props.optJSONObject("content")?.optString("content")?.trim().orEmpty()
                if (text.isBlank()) continue
                val authorObj = entity.optJSONObject("author")
                val authorName = authorObj?.optString("displayName")?.trim().orEmpty()
                    .ifBlank { "مستخدم يوتيوب" }
                val avatar = authorObj?.optString("avatarThumbnailUrl")
                    ?.takeIf { it.startsWith("http", true) }
                val timeAgo = props.optString("publishedTime").trim().ifBlank { "الآن" }
                val commentId = props.optString("commentId").trim().ifBlank { "yt_c_$i" }
                val likes = entity.optJSONObject("toolbar")?.optString("likeCountNotliked").orEmpty().trim()
                val dedupeKey = "$authorName|$text"
                if (seen.add(dedupeKey)) {
                    collected.add(
                        ReelComment(
                            id = "yt_$commentId",
                            reelId = reelId,
                            authorName = authorName,
                            text = text,
                            timeAgo = timeAgo,
                            authorAvatarUrl = avatar,
                            likesCountText = likes,
                            isFromYouTube = true
                        )
                    )
                }
            }
        }

        // 2. Legacy commentThreadRenderer / commentRenderer fallback
        fun collectLegacy(node: Any?) {
            when (node) {
                is JSONObject -> {
                    val cr = node.optJSONObject("commentRenderer")
                    if (cr != null) {
                        val text = extractText(cr.optJSONObject("contentText")).trim()
                        if (text.isNotBlank()) {
                            val authorName = extractText(cr.optJSONObject("authorText")).trim()
                                .ifBlank { "مستخدم يوتيوب" }
                            val avatar = extractLastThumb(
                                cr.optJSONObject("authorThumbnail")?.optJSONArray("thumbnails")
                            ).takeIf { it.startsWith("http", true) }
                            val timeAgo = extractText(cr.optJSONObject("publishedTimeText")).trim()
                                .ifBlank { "الآن" }
                            val commentId = cr.optString("commentId").trim().ifBlank { "yt_legacy_${collected.size}" }
                            val likes = extractText(cr.optJSONObject("voteCount")).trim()
                            val dedupeKey = "$authorName|$text"
                            if (seen.add(dedupeKey)) {
                                collected.add(
                                    ReelComment(
                                        id = "yt_$commentId",
                                        reelId = reelId,
                                        authorName = authorName,
                                        text = text,
                                        timeAgo = timeAgo,
                                        authorAvatarUrl = avatar,
                                        likesCountText = likes,
                                        isFromYouTube = true
                                    )
                                )
                            }
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        collectLegacy(node.opt(keys.next()))
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        collectLegacy(node.opt(i))
                    }
                }
            }
        }
        if (collected.isEmpty()) {
            collectLegacy(root)
        }
        return collected
    }

    internal fun parseDataApiCommentThreads(
        jsonText: String,
        reelId: String
    ): List<ReelComment> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyList()
        val items = root.optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<ReelComment>()
        for (i in 0 until items.length()) {
            val thread = items.optJSONObject(i) ?: continue
            parseSingleCommentThread(thread, reelId)?.let { out.add(it) }
        }
        return out
    }

    private fun parseSingleCommentThread(thread: JSONObject, reelId: String): ReelComment? {
        val topComment = thread.optJSONObject("snippet")
            ?.optJSONObject("topLevelComment")
            ?: return null
        val snippet = topComment.optJSONObject("snippet") ?: return null
        val text = snippet.optString("textOriginal").trim()
            .ifBlank { snippet.optString("textDisplay").trim() }
        if (text.isBlank()) return null
        val authorName = snippet.optString("authorDisplayName").trim().ifBlank { "مستخدم يوتيوب" }
        val avatar = snippet.optString("authorProfileImageUrl").takeIf { it.startsWith("http", true) }
        val published = snippet.optString("publishedAt").take(10).ifBlank { "الآن" }
        val likeCount = snippet.optLong("likeCount", 0L)
        val likesText = if (likeCount > 0L) OfficialChannelFeedService.formatArabicMetric(likeCount, "") else ""
        val id = topComment.optString("id").ifBlank { "api_${System.currentTimeMillis()}" }
        return ReelComment(
            id = "yt_$id",
            reelId = reelId,
            authorName = authorName,
            text = text,
            timeAgo = published,
            authorAvatarUrl = avatar,
            likesCountText = likesText,
            isFromYouTube = true
        )
    }

    internal fun parseDataApiVideoStats(jsonText: String): Map<String, YouTubeVideoStatsSnapshot> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyMap()
        val items = root.optJSONArray("items") ?: return emptyMap()
        val out = linkedMapOf<String, YouTubeVideoStatsSnapshot>()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank()) continue
            val stats = obj.optJSONObject("statistics") ?: continue
            val likesNum = stats.optString("likeCount").toLongOrNull() ?: 0L
            val dislikesNum = stats.optString("dislikeCount").toLongOrNull() ?: 0L
            val viewsNum = stats.optString("viewCount").toLongOrNull() ?: 0L
            val commentsNum = stats.optString("commentCount").toLongOrNull() ?: 0L
            out[id] = YouTubeVideoStatsSnapshot(
                videoId = id,
                likesCountText = if (likesNum > 0L) OfficialChannelFeedService.formatArabicMetric(likesNum, "") else "",
                viewsCountText = if (viewsNum > 0L) OfficialChannelFeedService.formatArabicMetric(viewsNum, "مشاهدة") else "",
                commentsCountText = if (commentsNum > 0L) OfficialChannelFeedService.formatArabicMetric(commentsNum, "") else "",
                dislikesCountText = if (dislikesNum > 0L) OfficialChannelFeedService.formatArabicMetric(dislikesNum, "") else ""
            )
        }
        return out
    }

    internal fun parseMyChannelJson(jsonText: String): YouTubeChannelSummary? {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        val item = root.optJSONArray("items")?.optJSONObject(0) ?: return null
        val channelId = item.optString("id").trim()
        if (channelId.isBlank()) return null
        val snippet = item.optJSONObject("snippet")
        val stats = item.optJSONObject("statistics")
        val contentDetails = item.optJSONObject("contentDetails")
        val title = snippet?.optString("title").orEmpty().trim().ifBlank { "قناتي" }
        val customUrl = snippet?.optString("customUrl").orEmpty().trim()
        val avatar = snippet?.optJSONObject("thumbnails")
            ?.optJSONObject("high")?.optString("url")
            ?: snippet?.optJSONObject("thumbnails")?.optJSONObject("medium")?.optString("url")
            ?: snippet?.optJSONObject("thumbnails")?.optJSONObject("default")?.optString("url")
        val subsNum = stats?.optString("subscriberCount")?.toLongOrNull()
        val videosNum = stats?.optString("videoCount")?.toLongOrNull()
        val viewsNum = stats?.optString("viewCount")?.toLongOrNull()
        val uploadsPlaylist = contentDetails?.optJSONObject("relatedPlaylists")?.optString("uploads").orEmpty()

        return YouTubeChannelSummary(
            channelId = channelId,
            title = title,
            handle = customUrl,
            avatarUrl = avatar,
            subscriberCountText = subsNum?.let {
                if (it == 0L) "0 مشترك" else OfficialChannelFeedService.formatArabicMetric(it, "مشترك")
            }.orEmpty(),
            videoCountText = videosNum?.let {
                OfficialChannelFeedService.formatArabicMetric(it, "فيديو")
            }.orEmpty(),
            viewCountText = viewsNum?.let {
                OfficialChannelFeedService.formatArabicMetric(it, "مشاهدة")
            }.orEmpty(),
            uploadsPlaylistId = uploadsPlaylist
        )
    }

    internal fun parseSubscriptionsJson(jsonText: String): List<YouTubeChannelSummary> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyList()
        val items = root.optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<YouTubeChannelSummary>()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val subId = obj.optString("id").trim()
            val snippet = obj.optJSONObject("snippet") ?: continue
            val channelId = snippet.optJSONObject("resourceId")?.optString("channelId")?.trim().orEmpty()
            val title = snippet.optString("title").trim()
            if (channelId.isBlank() || title.isBlank()) continue
            val avatar = snippet.optJSONObject("thumbnails")
                ?.optJSONObject("high")?.optString("url")
                ?: snippet.optJSONObject("thumbnails")?.optJSONObject("medium")?.optString("url")
                ?: snippet.optJSONObject("thumbnails")?.optJSONObject("default")?.optString("url")
            out.add(
                YouTubeChannelSummary(
                    channelId = channelId,
                    title = title,
                    avatarUrl = avatar,
                    subscriptionId = subId
                )
            )
        }
        return out
    }

    internal fun parsePlaylistsJson(jsonText: String): List<YouTubePlaylistRemote> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyList()
        val items = root.optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<YouTubePlaylistRemote>()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            val title = obj.optJSONObject("snippet")?.optString("title")?.trim().orEmpty()
            if (id.isBlank() || title.isBlank()) continue
            val desc = obj.optJSONObject("snippet")?.optString("description").orEmpty().trim()
            val count = obj.optJSONObject("contentDetails")?.optInt("itemCount", 0) ?: 0
            out.add(YouTubePlaylistRemote(id = id, title = title, description = desc, itemCount = count))
        }
        return out
    }

    internal fun parsePlaylistItemsToSongs(
        jsonText: String,
        fallbackChannelName: String,
        fallbackHandle: String,
        fallbackChannelId: String
    ): List<Song> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyList()
        val items = root.optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<Song>()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val snippet = obj.optJSONObject("snippet") ?: continue
            val contentDetails = obj.optJSONObject("contentDetails")
            val videoId = contentDetails?.optString("videoId")?.trim().orEmpty()
                .ifBlank { snippet.optJSONObject("resourceId")?.optString("videoId")?.trim().orEmpty() }
            val title = snippet.optString("title").trim()
            if (videoId.isBlank() || title.isBlank() || title == "Private video" || title == "Deleted video") continue
            val channelTitle = snippet.optString("videoOwnerChannelTitle").trim()
                .ifBlank { fallbackChannelName }
                .ifBlank { snippet.optString("channelTitle").trim() }
                .ifBlank { "يوتيوب" }
            val ownerId = snippet.optString("videoOwnerChannelId").trim().ifBlank { fallbackChannelId }
            val thumb = extractBestSnippetThumb(snippet) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            val published = snippet.optString("publishedAt").take(10)
            out.add(
                Song(
                    id = "ch_$videoId",
                    title = title,
                    arabicTitle = title,
                    category = SongCategory.LATEST,
                    durationFormatted = "فيديو",
                    releaseYear = published.take(4),
                    description = snippet.optString("description").trim(),
                    lyrics = snippet.optString("description").trim(),
                    composer = channelTitle,
                    lyricist = channelTitle,
                    youtubeVideoId = videoId,
                    thumbnailUrl = thumb,
                    sourcePlatform = channelTitle,
                    publishDate = published,
                    externalUrl = "https://www.youtube.com/watch?v=$videoId",
                    channelHandle = fallbackHandle,
                    channelId = ownerId
                )
            )
        }
        return out
    }

    internal fun parseLikedVideosJson(jsonText: String): List<Song> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyList()
        val items = root.optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<Song>()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val videoId = obj.optString("id").trim()
            val snippet = obj.optJSONObject("snippet") ?: continue
            val title = snippet.optString("title").trim()
            if (videoId.isBlank() || title.isBlank()) continue
            val stats = obj.optJSONObject("statistics")
            val views = stats?.optString("viewCount")?.toLongOrNull()
                ?.let { OfficialChannelFeedService.formatArabicMetric(it, "مشاهدة") }.orEmpty()
            val likes = stats?.optString("likeCount")?.toLongOrNull()
                ?.let { OfficialChannelFeedService.formatArabicMetric(it, "") }.orEmpty()
            val channelTitle = snippet.optString("channelTitle").trim().ifBlank { "يوتيوب" }
            val channelId = snippet.optString("channelId").trim()
            val published = snippet.optString("publishedAt").take(10)
            val thumb = extractBestSnippetThumb(snippet) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            out.add(
                Song(
                    id = "ch_$videoId",
                    title = title,
                    arabicTitle = title,
                    category = SongCategory.LATEST,
                    durationFormatted = "فيديو",
                    viewsCount = views,
                    likesCount = likes,
                    releaseYear = published.take(4),
                    description = snippet.optString("description").trim(),
                    composer = channelTitle,
                    lyricist = channelTitle,
                    youtubeVideoId = videoId,
                    thumbnailUrl = thumb,
                    sourcePlatform = channelTitle,
                    publishDate = published,
                    externalUrl = "https://www.youtube.com/watch?v=$videoId",
                    channelId = channelId
                )
            )
        }
        return out
    }

    internal fun parseActivityHistoryJson(jsonText: String): List<Song> {
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return emptyList()
        val items = root.optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<Song>()
        val seenIds = HashSet<String>()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val snippet = obj.optJSONObject("snippet") ?: continue
            val contentDetails = obj.optJSONObject("contentDetails") ?: continue
            val videoId = contentDetails.optJSONObject("upload")?.optString("videoId")?.trim().orEmpty()
                .ifBlank { contentDetails.optJSONObject("like")?.optJSONObject("resourceId")?.optString("videoId")?.trim().orEmpty() }
                .ifBlank { contentDetails.optJSONObject("playlistItem")?.optJSONObject("resourceId")?.optString("videoId")?.trim().orEmpty() }
                .ifBlank { contentDetails.optJSONObject("favorite")?.optJSONObject("resourceId")?.optString("videoId")?.trim().orEmpty() }
            if (videoId.isBlank() || !seenIds.add(videoId)) continue
            val title = snippet.optString("title").trim().ifBlank { "فيديو يوتيوب" }
            val channelTitle = snippet.optString("channelTitle").trim().ifBlank { "يوتيوب" }
            val channelId = snippet.optString("channelId").trim()
            val published = snippet.optString("publishedAt").take(10)
            val thumb = extractBestSnippetThumb(snippet) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            out.add(
                Song(
                    id = "ch_$videoId",
                    title = title,
                    arabicTitle = title,
                    category = SongCategory.LATEST,
                    durationFormatted = "فيديو",
                    releaseYear = published.take(4),
                    description = snippet.optString("description").trim(),
                    composer = channelTitle,
                    lyricist = channelTitle,
                    youtubeVideoId = videoId,
                    thumbnailUrl = thumb,
                    sourcePlatform = channelTitle,
                    publishDate = published,
                    externalUrl = "https://www.youtube.com/watch?v=$videoId",
                    channelId = channelId
                )
            )
        }
        return out
    }

    private fun extractBestSnippetThumb(snippet: JSONObject): String? {
        val thumbs = snippet.optJSONObject("thumbnails") ?: return null
        return thumbs.optJSONObject("maxres")?.optString("url")?.takeIf { it.startsWith("http", true) }
            ?: thumbs.optJSONObject("high")?.optString("url")?.takeIf { it.startsWith("http", true) }
            ?: thumbs.optJSONObject("medium")?.optString("url")?.takeIf { it.startsWith("http", true) }
            ?: thumbs.optJSONObject("default")?.optString("url")?.takeIf { it.startsWith("http", true) }
    }

    private fun extractText(obj: JSONObject?): String {
        if (obj == null) return ""
        obj.optString("simpleText").takeIf { it.isNotBlank() }?.let { return it }
        val runs = obj.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
        }
    }

    private fun extractLastThumb(arr: JSONArray?): String {
        if (arr == null || arr.length() == 0) return ""
        for (i in arr.length() - 1 downTo 0) {
            val url = arr.optJSONObject(i)?.optString("url").orEmpty()
            if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        }
        return ""
    }

    private fun extractContinuationTokenAnywhere(node: Any?, preferComments: Boolean = false): String? {
        when (node) {
            is JSONObject -> {
                if (node.has("continuationCommand")) {
                    val token = node.optJSONObject("continuationCommand")?.optString("token")?.takeIf { it.isNotBlank() }
                    if (token != null) return token
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = extractContinuationTokenAnywhere(node.opt(keys.next()), preferComments)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = extractContinuationTokenAnywhere(node.opt(i), preferComments)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    fun reelToSong(reel: RahmaReel): Song {
        return Song(
            id = reel.id,
            title = reel.title,
            arabicTitle = reel.title,
            category = SongCategory.REELS,
            durationFormatted = "شورتس",
            viewsCount = reel.viewsCount,
            likesCount = reel.likesCountText,
            composer = reel.platformLabel.ifBlank { "يوتيوب" },
            lyricist = reel.channelHandle,
            youtubeVideoId = reel.youtubeVideoId,
            thumbnailUrl = reel.thumbnailUrl ?: if (reel.youtubeVideoId.isNotBlank()) {
                "https://i.ytimg.com/vi/${reel.youtubeVideoId}/hqdefault.jpg"
            } else null,
            channelAvatarUrl = reel.channelAvatarUrl,
            sourcePlatform = reel.platformLabel.ifBlank { "يوتيوب" },
            publishDate = reel.dateText,
            externalUrl = reel.sourceUrl,
            isShort = true,
            channelHandle = reel.channelHandle,
            channelId = reel.channelId,
            channelSubscribersCount = reel.channelSubscribersCount,
            dislikesCount = reel.dislikesCountText
        )
    }

    // endregion
}
