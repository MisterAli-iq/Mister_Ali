package com.example.data

import com.example.data.remote.LinkValidator
import com.example.model.AppSettings
import com.example.model.LinkSourceType
import com.example.model.RahmaReel
import com.example.model.ReelFilter
import com.example.model.Song
import com.example.model.SongCategory

/**
 * Pure filtering, ranking, Arabic fuzzy matching, and smart-search utilities for Rahma Riad media.
 * Prioritizes @RahmaRiad official channel items cleanly without any mock content.
 */
object RahmaCatalog {

    const val OFFICIAL_CHANNEL_AR_NAME = "رحمة رياض الرسمية"
    const val OFFICIAL_CHANNEL_HANDLE = "@RahmaRiad"
    const val OFFICIAL_INSTAGRAM_USERNAME = "rahmariadh"
    const val OFFICIAL_INSTAGRAM_HANDLE = "@rahmariadh"
    const val OFFICIAL_INSTAGRAM_URL = "https://www.instagram.com/rahmariadh/"
    const val OFFICIAL_INSTAGRAM_AR_NAME = "رحمة رياض • إنستغرام الرسمي"
    const val OFFICIAL_TIKTOK_USERNAME = "rahmariad"
    const val OFFICIAL_TIKTOK_HANDLE = "@rahmariad"
    const val OFFICIAL_TIKTOK_URL = "https://www.tiktok.com/@rahmariad?lang=ar"
    const val OFFICIAL_TIKTOK_AR_NAME = "رحمة رياض • تيك توك الرسمي"

    private val ARABIC_DIACRITICS_REGEX = Regex("""[\u064B-\u065F\u0670\u0640]""")

    private val NON_OFFICIAL_INDICATORS = listOf(
        "fan", "fans", "محبي", "عشاق", "تصميم", "حالات",
        "karaoke", "كاريوكي", "cover", "ريمكس", "remix", "تغطية"
    )

    fun normalizeArabic(text: String): String {
        return ARABIC_DIACRITICS_REGEX.replace(text, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .trim()
            .lowercase()
    }

    fun filterByCategory(songs: List<Song>, category: SongCategory): List<Song> {
        return when (category) {
            SongCategory.ALL -> songs
            SongCategory.FEATURED -> songs.filter { it.isFeatured }
            SongCategory.REELS -> songs.filter { it.isShort || it.category == SongCategory.REELS }
            SongCategory.IMPORTED -> songs.filter { it.isUserImported || it.category == SongCategory.IMPORTED }
            SongCategory.LOCAL_MEDIA -> songs.filter { it.category == SongCategory.LOCAL_MEDIA || it.id.startsWith("local_") }
            else -> songs.filter { it.category == category }
        }
    }

    fun matchesEnabledSources(song: Song, settings: AppSettings): Boolean {
        val url = song.externalUrl?.takeIf { it.isNotBlank() }
            ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
        if (song.id.startsWith("local_") || url.startsWith("content://") || url.startsWith("file://")) {
            return settings.showLocalDeviceFiles && settings.showLocalMediaInHomeFeed
        }
        if (settings.allLinkSourcesEnabled && settings.customSourceConfig.enabled) return true
        if (url.isNotBlank()) {
            val detection = LinkValidator.detectSource(url, settings.customLinkDomains)
            return LinkValidator.isSourceEnabledInSettings(detection, settings)
        }
        val inferredType = inferSourceTypeFromMetadata(song.sourcePlatform, song.channelHandle)
        return if (inferredType == LinkSourceType.OTHER) {
            settings.externalLinksConfig.enabled
        } else {
            settings.configFor(inferredType).enabled
        }
    }

    fun filterByEnabledSources(songs: List<Song>, settings: AppSettings): List<Song> {
        if (settings.allLinkSourcesEnabled && settings.customSourceConfig.enabled && settings.showLocalDeviceFiles && settings.showLocalMediaInHomeFeed) return songs
        return songs.filter { matchesEnabledSources(it, settings) }
    }

    fun filterBySourceType(
        songs: List<Song>,
        sourceType: com.example.model.LinkSourceType?,
        customDomains: List<String> = emptyList()
    ): List<Song> {
        if (sourceType == null) return songs
        return songs.filter { song ->
            val url = song.externalUrl?.takeIf { it.isNotBlank() }
                ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
            if (url.isNotBlank()) {
                LinkValidator.detectSource(url, customDomains).sourceType == sourceType
            } else {
                inferSourceTypeFromMetadata(song.sourcePlatform, song.channelHandle) == sourceType
            }
        }
    }

    fun matchesEnabledSources(reel: RahmaReel, settings: AppSettings): Boolean {
        val url = reel.sourceUrl.takeIf { it.isNotBlank() }
            ?: if (reel.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${reel.youtubeVideoId}" else ""
        if (url.startsWith("content://") || url.startsWith("file://")) {
            return settings.showLocalDeviceFiles
        }
        if (settings.allLinkSourcesEnabled && settings.customSourceConfig.enabled) return true
        if (url.isNotBlank()) {
            val detection = LinkValidator.detectSource(url, settings.customLinkDomains)
            return LinkValidator.isSourceEnabledInSettings(detection, settings)
        }
        val inferredType = inferSourceTypeFromMetadata(reel.platformLabel, reel.channelHandle)
        return if (inferredType == LinkSourceType.OTHER) {
            settings.externalLinksConfig.enabled
        } else {
            settings.configFor(inferredType).enabled
        }
    }

    fun filterReelsByEnabledSources(reels: List<RahmaReel>, settings: AppSettings): List<RahmaReel> {
        if (settings.allLinkSourcesEnabled && settings.customSourceConfig.enabled && settings.showLocalDeviceFiles) return reels
        return reels.filter { matchesEnabledSources(it, settings) }
    }

    fun displayMediaSourceLabel(song: Song, customDomains: List<String> = emptyList()): String {
        val url = song.externalUrl?.takeIf { it.isNotBlank() }
            ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
        if (song.id.startsWith("local_") || url.startsWith("content://") || url.startsWith("file://")) {
            return "الوسائط المحلية"
        }
        if (url.isNotBlank()) {
            return LinkValidator.detectSource(url, customDomains).sourceLabelArabic
        }
        return inferSourceTypeFromMetadata(song.sourcePlatform, song.channelHandle).titleArabic
    }

    fun displayReelSourceLabel(reel: RahmaReel, customDomains: List<String> = emptyList()): String {
        val url = reel.sourceUrl.takeIf { it.isNotBlank() }
            ?: if (reel.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${reel.youtubeVideoId}" else ""
        if (url.startsWith("content://") || url.startsWith("file://")) {
            return "الوسائط المحلية"
        }
        if (url.isNotBlank()) {
            return LinkValidator.detectSource(url, customDomains).sourceLabelArabic
        }
        return inferSourceTypeFromMetadata(reel.platformLabel, reel.channelHandle).titleArabic
    }

    private fun inferSourceTypeFromMetadata(platformOrChannel: String, channelHandle: String): com.example.model.LinkSourceType {
        val combined = "$platformOrChannel $channelHandle".lowercase()
        return when {
            combined.contains("instagram") || combined.contains("انستغرام") || combined.contains("إنستغرام") || combined.contains("rahmariadh") ->
                com.example.model.LinkSourceType.INSTAGRAM
            combined.contains("tiktok") || combined.contains("تيك توك") ->
                com.example.model.LinkSourceType.TIKTOK
            combined.contains("facebook") || combined.contains("فيسبوك") ->
                com.example.model.LinkSourceType.FACEBOOK
            combined.contains("spotify") || combined.contains("سبوتيفاي") ->
                com.example.model.LinkSourceType.SPOTIFY
            combined.contains("apple") || combined.contains("أبل") ->
                com.example.model.LinkSourceType.APPLE_MUSIC
            combined.contains("soundcloud") || combined.contains("ساوند") ->
                com.example.model.LinkSourceType.SOUNDCLOUD
            combined.contains("telegram") || combined.contains("تيليجرام") ->
                com.example.model.LinkSourceType.TELEGRAM
            combined.contains("whatsapp") || combined.contains("واتساب") ->
                com.example.model.LinkSourceType.WHATSAPP
            combined.contains("news.google") || combined.contains("أخبار جوجل") ->
                com.example.model.LinkSourceType.GOOGLE_NEWS
            combined.contains("chrome") || combined.contains("كروم") ->
                com.example.model.LinkSourceType.GOOGLE_CHROME
            combined.contains("google") || combined.contains("جوجل") ->
                com.example.model.LinkSourceType.GOOGLE_SEARCH
            combined.contains("dailymotion") || combined.contains("vimeo") ||
                combined.contains("موقع مخصص") || combined.contains("موقع خارجي") ->
                com.example.model.LinkSourceType.OTHER
            else -> com.example.model.LinkSourceType.YOUTUBE
        }
    }

    /**
     * Flexible Arabic + English search returning close and related matches rather than strict exact match only.
     */
    fun computeSearchRelevanceScore(song: Song, normQuery: String, tokens: List<String>): Int {
        if (normQuery.isBlank()) return 0
        val normArTitle = normalizeArabic(song.arabicTitle)
        val normEnTitle = normalizeArabic(song.title)
        val normChannel = normalizeArabic("${song.sourcePlatform} ${song.channelHandle}")
        val normDesc = normalizeArabic("${song.description} ${song.category.displayName}")

        var hasMatch = false
        var score = 0

        // 1. Exact Title Match
        if (normArTitle == normQuery || normEnTitle == normQuery) {
            score += 2500
            hasMatch = true
        }
        // 2. Title starts with query
        else if (normArTitle.startsWith(normQuery) || normEnTitle.startsWith(normQuery)) {
            score += 1500
            hasMatch = true
        }
        // 3. Title contains exact query phrase
        else if (normArTitle.contains(normQuery) || normEnTitle.contains(normQuery)) {
            score += 900
            hasMatch = true
        }

        // 4. Word-boundary exact match in title
        val titleWords = (normArTitle.split(Regex("\\s+")) + normEnTitle.split(Regex("\\s+"))).filter { it.isNotBlank() }
        if (titleWords.any { it == normQuery }) {
            score += 500
            hasMatch = true
        }

        // 5. Individual tokens match in title
        val matchedTitleTokens = tokens.count { t ->
            normArTitle.contains(t) || normEnTitle.contains(t)
        }
        if (matchedTitleTokens > 0) {
            score += matchedTitleTokens * 150
            hasMatch = true
            if (tokens.isNotEmpty() && matchedTitleTokens == tokens.size) {
                score += 400 // All search tokens found in title
            }
        }

        // 6. Channel / Artist match
        if (normChannel.contains(normQuery)) {
            score += 200
            hasMatch = true
        } else {
            val matchedChannelTokens = tokens.count { normChannel.contains(it) }
            if (matchedChannelTokens > 0) {
                score += matchedChannelTokens * 50
                hasMatch = true
            }
        }

        // 7. Description / category match
        if (normDesc.contains(normQuery)) {
            score += 80
            hasMatch = true
        } else {
            val matchedDescTokens = tokens.count { normDesc.contains(it) }
            if (matchedDescTokens > 0) {
                score += matchedDescTokens * 20
                hasMatch = true
            }
        }

        if (!hasMatch) return 0

        // Minor tie-breakers (only applied if item actually matched, never outranks title matches)
        if (isOfficialRahmaChannel(song)) score += 5
        if (song.isFeatured) score += 2

        return score
    }

    /**
     * Search songs prioritizing the most exact and relevant match first.
     */
    fun searchSongs(songs: List<Song>, query: String): List<Song> {
        if (query.isBlank()) return songs
        val normQuery = normalizeArabic(query)
        val tokens = normQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return songs

        return songs.mapNotNull { song ->
            val score = computeSearchRelevanceScore(song, normQuery, tokens)
            if (score > 0) song to score else null
        }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    fun isOfficialRahmaChannelName(
        channelName: String,
        channelHandle: String = ""
    ): Boolean {
        val handle = channelHandle.trim()
        if (handle.equals(OFFICIAL_CHANNEL_HANDLE, ignoreCase = true) ||
            handle.equals(OFFICIAL_INSTAGRAM_HANDLE, ignoreCase = true) ||
            handle.equals(OFFICIAL_TIKTOK_HANDLE, ignoreCase = true)
        ) return true

        val cleanName = channelName.trim()
        if (cleanName.isBlank()) return false
        val lowerName = cleanName.lowercase()

        if (lowerName.contains("@rahmariad") || lowerName.contains("@rahmariadh") || lowerName.contains("rahmariadh")) return true
        if (cleanName.contains(OFFICIAL_CHANNEL_AR_NAME)) return true
        if (NON_OFFICIAL_INDICATORS.any { lowerName.contains(it) }) return false

        return lowerName == "rahma riad" ||
            lowerName == "rahma riad official" ||
            lowerName == "رحمة رياض" ||
            lowerName.startsWith("rahma riad |") ||
            lowerName.startsWith("رحمة رياض |") ||
            lowerName.contains("رحمة رياض الرسم") ||
            lowerName.contains("إنستغرام الرسمي") ||
            lowerName.contains("انستغرام الرسمي") ||
            lowerName.contains("تيك توك الرسمي") ||
            lowerName.contains("القناة الرسمية")
    }

    fun isOfficialRahmaChannel(song: Song): Boolean {
        return song.channelHandle.equals(OFFICIAL_CHANNEL_HANDLE, ignoreCase = true) ||
            song.channelHandle.equals(OFFICIAL_INSTAGRAM_HANDLE, ignoreCase = true) ||
            song.channelHandle.equals(OFFICIAL_TIKTOK_HANDLE, ignoreCase = true) ||
            song.externalUrl?.contains("instagram.com/rahmariadh", ignoreCase = true) == true ||
            song.externalUrl?.contains("tiktok.com/@rahmariad", ignoreCase = true) == true ||
            isOfficialRahmaChannelName(song.sourcePlatform, song.channelHandle)
    }

    private val GENERIC_METADATA_PLACEHOLDERS = setOf(
        "ساوند كلاود", "soundcloud", "ساوند كلاود • soundcloud",
        "تيك توك", "tiktok", "يوتيوب", "youtube", "يوتيوب شورتس",
        "فيسبوك", "facebook", "فيسبوك • facebook",
        "تيليجرام", "telegram", "انستغرام", "إنستغرام",
        "إنستغرام الرسمي", "انستغرام الرسمي", "instagram",
        "dailymotion", "vimeo", "فيديو", "ريلز", "حديث",
        "مباشر", "نتائج رحمة رياض", "موقع خارجي", "الوسائط المحلية",
        "موقع مخصص", "رحمة رياض • إنستغرام الرسمي", "قناة موسيقية", "مستورد"
    )

    fun isGenericPlaceholderStat(
        value: String,
        publisherName: String = "",
        sourceLabel: String = ""
    ): Boolean {
        val trimmed = value.trim()
        if (trimmed.isBlank()) return true
        val lower = trimmed.lowercase()
        if (lower in GENERIC_METADATA_PLACEHOLDERS) return true
        if (publisherName.isNotBlank() && trimmed.equals(publisherName.trim(), ignoreCase = true)) return true
        if (sourceLabel.isNotBlank() && trimmed.equals(sourceLabel.trim(), ignoreCase = true)) return true
        if (lower.startsWith("موقع مخصص (") || lower.startsWith("موقع خارجي (")) return true
        return false
    }

    fun resolvedThumbnailUrl(song: Song): String? {
        val clean = song.thumbnailUrl?.trim()?.takeIf {
            it.startsWith("http://", ignoreCase = true) ||
                it.startsWith("https://", ignoreCase = true) ||
                it.startsWith("content://", ignoreCase = true) ||
                it.startsWith("file://", ignoreCase = true)
        }
        if (clean != null) return clean
        return if (song.youtubeVideoId.isNotBlank()) {
            "https://i.ytimg.com/vi/${song.youtubeVideoId}/hqdefault.jpg"
        } else null
    }

    fun resolvedAvatarUrl(song: Song): String? {
        val direct = song.channelAvatarUrl?.trim()?.takeIf {
            it.startsWith("http://", ignoreCase = true) ||
                it.startsWith("https://", ignoreCase = true)
        }
        if (direct != null) return direct
        if (!isOfficialRahmaChannel(song)) {
            return resolvedThumbnailUrl(song)
        }
        return null
    }

    fun formatVideoSubtitle(
        song: Song,
        customDomains: List<String> = emptyList(),
        includeHandle: Boolean = true
    ): String {
        val channelDisplay = displayChannelName(song)
        val sourceLabel = displayMediaSourceLabel(song, customDomains)
        val parts = mutableListOf<String>()
        val seenNormalized = HashSet<String>()

        fun addUnique(part: String) {
            val clean = part.trim()
            if (clean.isBlank()) return
            val key = clean.lowercase()
            if (seenNormalized.add(key)) {
                parts.add(clean)
            }
        }

        addUnique(channelDisplay)

        val handle = song.channelHandle.trim()
        if (includeHandle &&
            handle.isNotBlank() &&
            !channelDisplay.contains(handle, ignoreCase = true) &&
            !channelDisplay.contains(handle.removePrefix("@"), ignoreCase = true)
        ) {
            // Keep channel + handle concise
            if (parts.isNotEmpty()) {
                parts[0] = "${parts[0]} ($handle)"
            }
            seenNormalized.add(handle.lowercase())
        }

        val views = song.viewsCount.trim()
        if (!isGenericPlaceholderStat(views, channelDisplay, sourceLabel) &&
            !views.equals(song.sourcePlatform, ignoreCase = true)
        ) {
            addUnique(views)
        }

        val pubDate = song.publishDate.trim()
        if (!isGenericPlaceholderStat(pubDate, channelDisplay, sourceLabel) &&
            !pubDate.equals(song.sourcePlatform, ignoreCase = true)
        ) {
            addUnique(pubDate)
        }

        return parts.joinToString(" • ")
    }

    fun displayChannelName(song: Song): String {
        val lowerUrl = song.externalUrl?.lowercase().orEmpty()
        val isOfficialIg = lowerUrl.contains("instagram.com/rahmariadh") ||
            (lowerUrl.contains("instagram.com") && isOfficialRahmaChannel(song)) ||
            (lowerUrl.isBlank() && song.channelHandle.equals(OFFICIAL_INSTAGRAM_HANDLE, ignoreCase = true))
        if (isOfficialIg) {
            return OFFICIAL_INSTAGRAM_AR_NAME
        }
        val isNonYoutubePlatform = song.youtubeVideoId.isBlank() &&
            lowerUrl.startsWith("http") &&
            !lowerUrl.contains("youtube.com") &&
            !lowerUrl.contains("youtu.be")
        if (isNonYoutubePlatform) {
            val cleanedPlatform = song.sourcePlatform.trim()
            if (cleanedPlatform.equals("ساوند كلاود • SoundCloud", ignoreCase = true)) {
                return "SoundCloud"
            }
            if (cleanedPlatform.equals("فيسبوك • Facebook", ignoreCase = true)) {
                return "Facebook"
            }
            return cleanedPlatform
                .takeIf { it.isNotBlank() && it != "مباشر" && it != "نتائج رحمة رياض" }
                ?: song.composer.takeIf { it.isNotBlank() && it != "رحمة رياض" }
                ?: song.channelHandle.takeIf { it.isNotBlank() }
                ?: displayMediaSourceLabel(song)
        }
        if (isOfficialRahmaChannel(song)) {
            val raw = song.sourcePlatform.trim()
            return if (raw.isNotBlank() &&
                raw.contains("Rahma Riad", ignoreCase = true) &&
                !raw.contains(OFFICIAL_CHANNEL_AR_NAME)
            ) {
                "$OFFICIAL_CHANNEL_AR_NAME • Rahma Riad"
            } else {
                OFFICIAL_CHANNEL_AR_NAME
            }
        }
        return song.sourcePlatform
            .takeIf { it.isNotBlank() && it != "مباشر" && it != "نتائج رحمة رياض" }
            ?: song.composer.takeIf { it.isNotBlank() && it != "رحمة رياض" }
            ?: song.channelHandle.takeIf { it.isNotBlank() }
            ?: "قناة موسيقية"
    }

    /**
     * Balances feed & search results across all active websites/platforms via round-robin
     * after keeping a small leading spotlight of official releases, so videos from TikTok,
     * Instagram, Dailymotion, Facebook, SoundCloud, Telegram, and custom websites appear immediately
     * rather than being buried beneath dozens of YouTube videos.
     */
    fun interleaveByPlatform(
        songs: List<Song>,
        customDomains: List<String> = emptyList(),
        leadingOfficialLimit: Int = 2
    ): List<Song> {
        if (songs.size <= 2) return songs

        fun bucketKey(song: Song): String {
            val url = song.externalUrl?.takeIf { it.isNotBlank() }
                ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
            if (url.isBlank()) return "other"
            val detection = LinkValidator.detectSource(url, customDomains)
            return when {
                detection.isCustomDomainMatch -> "custom:${detection.matchedDomain.lowercase()}"
                detection.sourceType == com.example.model.LinkSourceType.OTHER ->
                    "ext:${detection.matchedDomain.ifBlank { "web" }.lowercase()}"
                else -> detection.sourceType.name
            }
        }

        val buckets = linkedMapOf<String, ArrayDeque<Song>>()
        for (song in songs) {
            buckets.getOrPut(bucketKey(song)) { ArrayDeque() }.addLast(song)
        }
        if (buckets.size <= 1) return songs

        val result = ArrayList<Song>(songs.size)
        val usedIds = HashSet<String>(songs.size)

        // Spotlight top 1-2 official entries first if available
        if (leadingOfficialLimit > 0) {
            var count = 0
            for (song in songs) {
                if (count >= leadingOfficialLimit) break
                if (isOfficialRahmaChannel(song) && usedIds.add(song.id)) {
                    result.add(song)
                    count++
                }
            }
        }

        // Remove already spotlighted items from the front/queues
        for (queue in buckets.values) {
            val filtered = queue.filterNot { usedIds.contains(it.id) }
            queue.clear()
            queue.addAll(filtered)
        }

        // Round-robin across distinct platforms/websites (prioritizing non-YouTube on first alternate pass)
        while (true) {
            var progressed = false
            for (queue in buckets.values) {
                if (queue.isNotEmpty()) {
                    val next = queue.removeFirst()
                    if (usedIds.add(next.id)) {
                        result.add(next)
                    }
                    progressed = true
                }
            }
            if (!progressed) break
        }
        return result
    }

    fun mergeAndRankSmartSearch(
        localSongs: List<Song>,
        remoteSongs: List<Song>,
        query: String
    ): List<Song> {
        val localMatches = searchSongs(localSongs, query)
        val combined = linkedMapOf<String, Song>()

        fun keyFor(song: Song): String {
            return song.youtubeVideoId.takeIf { it.isNotBlank() } ?: song.id
        }

        for (song in localMatches) {
            combined[keyFor(song)] = song
        }
        for (song in remoteSongs) {
            val k = keyFor(song)
            val existing = combined[k]
            if (existing == null) {
                combined[k] = song
            } else if (isOfficialRahmaChannel(song) && !isOfficialRahmaChannel(existing)) {
                combined[k] = existing.copy(
                    channelHandle = OFFICIAL_CHANNEL_HANDLE,
                    sourcePlatform = OFFICIAL_CHANNEL_AR_NAME
                )
            } else if (existing.sourcePlatform.isBlank() && song.sourcePlatform.isNotBlank()) {
                combined[k] = existing.copy(
                    sourcePlatform = song.sourcePlatform,
                    channelHandle = song.channelHandle.ifBlank { existing.channelHandle }
                )
            }
        }

        val normQuery = normalizeArabic(query)
        val tokens = normQuery.split(Regex("\\s+")).filter { it.isNotBlank() }

        return combined.values.sortedByDescending { song ->
            computeSearchRelevanceScore(song, normQuery, tokens)
        }
    }

    fun mergeCategoryTagSearch(
        categoryLocalSongs: List<Song>,
        remoteSongs: List<Song>,
        query: String
    ): List<Song> {
        val combined = linkedMapOf<String, Song>()
        fun keyFor(song: Song): String = song.youtubeVideoId.takeIf { it.isNotBlank() } ?: song.id

        for (song in categoryLocalSongs) {
            combined[keyFor(song)] = song
        }
        for (song in remoteSongs) {
            val k = keyFor(song)
            if (!combined.containsKey(k)) {
                combined[k] = song
            }
        }
        val normQuery = normalizeArabic(query)
        val tokens = normQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        return combined.values.sortedByDescending { song ->
            computeSearchRelevanceScore(song, normQuery, tokens) +
                if (isOfficialRahmaChannel(song)) 10 else 0
        }
    }

    fun filterReels(
        reels: List<RahmaReel>,
        filter: ReelFilter,
        savedIds: Set<String> = emptySet()
    ): List<RahmaReel> {
        return when (filter) {
            ReelFilter.ALL -> reels
            ReelFilter.OFFICIAL -> reels.filter { !it.isUserImported }
            ReelFilter.INSTAGRAM -> reels.filter {
                it.platformLabel.contains("انستغرام") ||
                    it.platformLabel.contains("إنستغرام") ||
                    it.sourceUrl.contains("instagram.com", ignoreCase = true)
            }
            ReelFilter.TIKTOK -> reels.filter {
                it.platformLabel.contains("تيك توك") ||
                    it.sourceUrl.contains("tiktok.com", ignoreCase = true)
            }
            ReelFilter.IMPORTED -> reels.filter { it.isUserImported }
            ReelFilter.SAVED -> reels.filter { savedIds.contains(it.id) }
        }
    }

    fun filterReelsBySource(
        reels: List<RahmaReel>,
        source: LinkSourceType?
    ): List<RahmaReel> {
        if (source == null) return reels
        return reels.filter { reel ->
            val detected = LinkValidator.detectSource(reel.sourceUrl).sourceType
            val labelLower = reel.platformLabel.lowercase()
            when (source) {
                LinkSourceType.YOUTUBE -> detected == LinkSourceType.YOUTUBE ||
                    reel.youtubeVideoId.isNotBlank() ||
                    labelLower.contains("يوتيوب") ||
                    labelLower.contains("youtube") ||
                    labelLower.contains("رحمة رياض الرسمية")
                LinkSourceType.TELEGRAM -> detected == LinkSourceType.TELEGRAM ||
                    labelLower.contains("تيليجرام") ||
                    labelLower.contains("تليجرام") ||
                    labelLower.contains("تلكرام") ||
                    labelLower.contains("telegram")
                LinkSourceType.INSTAGRAM -> detected == LinkSourceType.INSTAGRAM ||
                    labelLower.contains("انستغرام") ||
                    labelLower.contains("إنستغرام") ||
                    labelLower.contains("instagram")
                LinkSourceType.SOUNDCLOUD -> detected == LinkSourceType.SOUNDCLOUD ||
                    labelLower.contains("ساوند") ||
                    labelLower.contains("soundcloud")
                LinkSourceType.TIKTOK -> detected == LinkSourceType.TIKTOK ||
                    labelLower.contains("تيك توك") ||
                    labelLower.contains("tiktok")
                else -> detected == source
            }
        }
    }

    fun searchReels(reels: List<RahmaReel>, query: String): List<RahmaReel> {
        if (query.isBlank()) return reels
        val normQuery = normalizeArabic(query)
        val tokens = normQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return reels

        return reels.mapNotNull { reel ->
            val normTitle = normalizeArabic(reel.title)
            val normSong = normalizeArabic(reel.songTitle)
            val normMeta = normalizeArabic("${reel.platformLabel} ${reel.channelHandle} ${reel.tags.joinToString(" ")}")

            var score = 0
            if (normTitle == normQuery || normSong == normQuery) {
                score += 2000
            } else if (normTitle.startsWith(normQuery) || normSong.startsWith(normQuery)) {
                score += 1200
            } else if (normTitle.contains(normQuery) || normSong.contains(normQuery)) {
                score += 700
            }

            val matchedTitleTokens = tokens.count { t -> normTitle.contains(t) || normSong.contains(t) }
            if (matchedTitleTokens > 0) {
                score += matchedTitleTokens * 150
                if (matchedTitleTokens == tokens.size) score += 300
            }

            if (normMeta.contains(normQuery)) {
                score += 200
            } else {
                val matchedMetaTokens = tokens.count { normMeta.contains(it) }
                score += matchedMetaTokens * 50
            }

            if (score > 0) reel to score else null
        }
            .sortedByDescending { it.second }
            .map { it.first }
    }
}
