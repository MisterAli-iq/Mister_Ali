package com.example.data

import com.example.data.local.LocalFileEntity
import com.example.data.local.LocalMediaScanner
import com.example.data.remote.LinkValidator
import com.example.model.AppSettings
import com.example.model.ArtistMode
import com.example.model.ChannelPlaylist
import com.example.model.ChannelVideoSortMode
import com.example.model.DownloadStatus
import com.example.model.DownloadType
import com.example.model.DownloadedMedia
import com.example.model.LinkSourceType
import com.example.model.RahmaReel
import com.example.model.ReelFilter
import com.example.model.Song
import com.example.model.SongCategory
import com.example.model.YouTubeChannelSummary

/**
 * Pure filtering, ranking, Arabic fuzzy matching, and smart-search utilities for Rahma Riad media.
 * Prioritizes @RahmaRiad official channel items cleanly without any mock content.
 */
object RahmaCatalog {

    const val OFFICIAL_CHANNEL_AR_NAME = "رحمة رياض الرسمية"
    const val OFFICIAL_CHANNEL_HANDLE = "@RahmaRiad"
    const val OFFICIAL_BASIM_AR_NAME = "باسم الكربلائي الرسمي"
    const val OFFICIAL_BASIM_HANDLE = "@bk"
    const val OFFICIAL_INSTAGRAM_USERNAME = "rahmariadh"
    const val OFFICIAL_INSTAGRAM_HANDLE = "@rahmariadh"
    const val OFFICIAL_INSTAGRAM_URL = "https://www.instagram.com/rahmariadh/"
    const val OFFICIAL_INSTAGRAM_AR_NAME = "رحمة رياض • إنستغرام الرسمي"
    const val OFFICIAL_TIKTOK_USERNAME = "rahmariad"
    const val OFFICIAL_TIKTOK_HANDLE = "@rahmariad"
    const val OFFICIAL_TIKTOK_URL = "https://www.tiktok.com/@rahmariad?lang=ar"
    const val OFFICIAL_TIKTOK_AR_NAME = "رحمة رياض • تيك توك الرسمي"

    private val ARABIC_DIACRITICS_REGEX = Regex("""[\u064B-\u065F\u0670\u0640]""")
    private val REPEATED_CHAR_REGEX = Regex("""(.)\1{2,}""")
    private val TOPIC_SPLIT_REGEX = Regex("""[\s\p{Punct}•|/()\[\]-]+""")
    private val METRIC_NUM_REGEX = Regex("""([0-9]+(?:\.[0-9]+)?)""")
    private val METRIC_B_REGEX = Regex("""\d+(?:\.\d+)?\s*b\b""")
    private val METRIC_M_REGEX = Regex("""\d+(?:\.\d+)?\s*m\b""")
    private val METRIC_K_REGEX = Regex("""\d+(?:\.\d+)?\s*k\b""")
    private val YEAR_ONLY_REGEX = Regex("""^\d{4}$""")
    private val EPOCH_DIGITS_REGEX = Regex("""^\d{10,13}$""")

    private val NON_OFFICIAL_INDICATORS = listOf(
        "fan", "fans", "محبي", "عشاق", "تصميم", "حالات",
        "karaoke", "كاريوكي", "cover", "ريمكس", "remix", "تغطية"
    )

    private data class ContentLyricSeed(
        val workTitle: String,
        val artistHint: String,
        val insidePhrases: List<String>
    )

    private val OFFLINE_CONTENT_LYRIC_SEEDS = listOf(
        ContentLyricSeed(
            workTitle = "من تزعل",
            artistHint = "رحمة رياض",
            insidePhrases = listOf(
                "حبيتك",
                "حبيتك حب",
                "من تزعل مني",
                "يا روح الروح",
                "اراضيك",
                "ما ازعلك"
            )
        ),
        ContentLyricSeed(
            workTitle = "شي حلو",
            artistHint = "رحمة رياض",
            insidePhrases = listOf(
                "احبك حب عمري",
                "يشي حلو بحياتي",
                "شي حلو بحياتي",
                "حب عمري",
                "انت الوحيد"
            )
        ),
        ContentLyricSeed(
            workTitle = "وعد مني",
            artistHint = "رحمة رياض",
            insidePhrases = listOf(
                "وعد مني ابقى وياك",
                "ابقى وياك للموت",
                "قلبي الك",
                "تبقى حبيبي"
            )
        ),
        ContentLyricSeed(
            workTitle = "الكوكب",
            artistHint = "رحمة رياض",
            insidePhrases = listOf(
                "تخيل صرت الكوكب",
                "اريد اشوف الدنيا",
                "تخيل لو تغيب"
            )
        ),
        ContentLyricSeed(
            workTitle = "الساعة",
            artistHint = "رحمة رياض",
            insidePhrases = listOf(
                "الساعة جم من دونك",
                "الساعه جم",
                "يمر الوقت"
            )
        ),
        ContentLyricSeed(
            workTitle = "ماكو مني",
            artistHint = "رحمة رياض",
            insidePhrases = listOf(
                "ماكو مني اثنين",
                "ماكو مثلي",
                "انا ما اتكرر"
            )
        ),
        ContentLyricSeed(
            workTitle = "اصعد للكمر",
            artistHint = "رحمة رياض",
            insidePhrases = listOf(
                "اصعد للكمر لو تامر",
                "اصعد للقمر",
                "لو تامر علي"
            )
        ),
        ContentLyricSeed(
            workTitle = "اشوفك حلم",
            artistHint = "رحمة رياض",
            insidePhrases = listOf(
                "اشوفك حلم",
                "غالي عليه"
            )
        ),
        ContentLyricSeed(
            workTitle = "حنيت",
            artistHint = "رحمة رياض",
            insidePhrases = listOf(
                "حنيت الك",
                "مشتاق الك"
            )
        ),
        ContentLyricSeed(
            workTitle = "تحدي",
            artistHint = "رحمة رياض",
            insidePhrases = listOf(
                "بدل ما اتمنالك الخير",
                "انا اتحدي"
            )
        ),
        ContentLyricSeed(
            workTitle = "عشق موت",
            artistHint = "رحمة رياض",
            insidePhrases = listOf(
                "احبك عشق موت",
                "عشقتك"
            )
        )
    )

    fun normalizeArabic(text: String): String {
        val base = ARABIC_DIACRITICS_REGEX.replace(text, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ى', 'ي')
            .replace('ة', 'ه')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .replace('گ', 'ك')
            .replace('چ', 'ج')
            .replace('پ', 'ب')
            .replace('ڤ', 'ف')
            .trim()
            .lowercase()
        return REPEATED_CHAR_REGEX.replace(base, "$1")
    }

    fun filterByCategory(songs: List<Song>, category: SongCategory): List<Song> {
        return when (category) {
            SongCategory.ALL -> songs
            SongCategory.FEATURED -> songs.filter { it.isFeatured }
            SongCategory.REELS -> songs.filter(::isShortClipSong)
            SongCategory.IMPORTED -> songs.filter { it.isUserImported || it.category == SongCategory.IMPORTED }
            SongCategory.LOCAL_MEDIA -> songs.filter { it.category == SongCategory.LOCAL_MEDIA || it.id.startsWith("local_") }
            else -> songs.filter { it.category == category }
        }
    }

    internal fun parseDurationSecondsForShorts(raw: String): Int {
        val clean = raw.trim()
        if (clean.isBlank() || !clean.contains(':')) return 0
        val parts = clean.split(':').map { it.trim().toIntOrNull() ?: return 0 }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]).coerceAtLeast(0)
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]).coerceAtLeast(0)
            else -> 0
        }
    }

    fun isShortClipSong(song: Song): Boolean {
        if (song.mediaType.equals("AUDIO", ignoreCase = true)) return false
        if (song.widthPx > 0 && song.heightPx > song.widthPx) return true
        val effectiveDurationSec = song.durationSeconds.takeIf { it > 0 }
            ?: parseDurationSecondsForShorts(song.durationFormatted)
        if (effectiveDurationSec in 1..60) return true
        val url = song.externalUrl.orEmpty()
        val dur = song.durationFormatted.trim()
        return song.isShort ||
            song.category == SongCategory.REELS ||
            url.contains("/shorts/", ignoreCase = true) ||
            url.contains("/reel/", ignoreCase = true) ||
            url.contains("/reels/", ignoreCase = true) ||
            dur == "ريلز" ||
            dur == "شورتس" ||
            song.sourcePlatform.equals("يوتيوب شورتس", ignoreCase = true) ||
            song.title.contains("#shorts", ignoreCase = true) ||
            song.arabicTitle.contains("#shorts", ignoreCase = true) ||
            song.title.contains("#short", ignoreCase = true) ||
            song.arabicTitle.contains("#short", ignoreCase = true) ||
            song.title.contains("#ريلز") ||
            song.arabicTitle.contains("#ريلز") ||
            song.title.contains("#شورتس") ||
            song.arabicTitle.contains("#شورتس")
    }

    fun filterHomeShortClips(songs: List<Song>, includeShortClips: Boolean): List<Song> {
        return if (includeShortClips) songs else songs.filterNot(::isShortClipSong)
    }

    fun isYouTubeOnlineSong(song: Song): Boolean {
        val url = song.externalUrl?.takeIf { it.isNotBlank() }.orEmpty()
        return song.youtubeVideoId.isNotBlank() ||
            url.contains("youtube.com", ignoreCase = true) ||
            url.contains("youtu.be", ignoreCase = true)
    }

    fun isYouTubeOnlineReel(reel: RahmaReel): Boolean {
        val url = reel.sourceUrl
        return reel.youtubeVideoId.isNotBlank() ||
            url.contains("youtube.com", ignoreCase = true) ||
            url.contains("youtu.be", ignoreCase = true)
    }

    fun matchesEnabledSources(
        song: Song,
        settings: AppSettings,
        forSearch: Boolean = false
    ): Boolean {
        val url = song.externalUrl?.takeIf { it.isNotBlank() }
            ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else ""
        val isDownloadedVideo = (!song.localFilePath.isNullOrBlank() && !song.id.startsWith("local_")) ||
            song.id.startsWith("dl_")
        if (isDownloadedVideo) {
            return song.mediaType == "VIDEO"
        }
        if (song.id.startsWith("local_") || url.startsWith("content://") || url.startsWith("file://")) {
            val allowedForSurface = if (forSearch) {
                settings.showLocalMediaInSearch
            } else {
                settings.showLocalMediaInHomeFeed
            }
            return settings.showLocalDeviceFiles &&
                allowedForSurface &&
                song.mediaType == "VIDEO"
        }
        return isYouTubeOnlineSong(song) && !song.isUserImported
    }

    fun filterByEnabledSources(
        songs: List<Song>,
        settings: AppSettings,
        forSearch: Boolean = false
    ): List<Song> {
        return songs.filter { matchesEnabledSources(it, settings, forSearch = forSearch) }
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
        val url = reel.sourceUrl
        if (url.startsWith("content://") || url.startsWith("file://")) {
            return false
        }
        return isYouTubeOnlineReel(reel) && !reel.isUserImported
    }

    fun filterReelsByEnabledSources(reels: List<RahmaReel>, settings: AppSettings): List<RahmaReel> {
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

    fun isRahmaRelatedSong(song: Song): Boolean {
        if (isLocalMediaSong(song)) return false
        if (isOfficialRahmaChannel(song)) return true
        val combined = "${song.arabicTitle} ${song.title} ${song.sourcePlatform} ${song.channelHandle} ${song.description} ${song.externalUrl.orEmpty()}"
        return combined.contains("رحمة") ||
            combined.contains("رحمه") ||
            combined.contains("rahma", ignoreCase = true)
    }

    fun isOfficialBasimChannelName(
        channelName: String,
        channelHandle: String = ""
    ): Boolean {
        val handle = channelHandle.trim()
        if (handle.equals(OFFICIAL_BASIM_HANDLE, ignoreCase = true) ||
            handle.equals("@BasimKarbalai", ignoreCase = true) ||
            handle.equals("@bkmedia", ignoreCase = true)
        ) return true
        val lowerName = channelName.trim().lowercase()
        if (lowerName.isBlank()) return false
        return lowerName.contains("باسم الكربلائي") ||
            lowerName.contains("basim karbalai") ||
            lowerName.contains("bassem karbalaei") ||
            lowerName.contains("bk media")
    }

    fun isOfficialBasimChannel(song: Song): Boolean {
        if (isLocalMediaSong(song)) return false
        return isOfficialBasimChannelName(song.sourcePlatform, song.channelHandle)
    }

    fun isBasimRelatedSong(song: Song): Boolean {
        if (isLocalMediaSong(song)) return false
        if (isOfficialBasimChannel(song)) return true
        val combined = "${song.arabicTitle} ${song.title} ${song.sourcePlatform} ${song.channelHandle} ${song.description}"
        return combined.contains("باسم") ||
            combined.contains("الكربلائي") ||
            combined.contains("basim", ignoreCase = true) ||
            combined.contains("karbalai", ignoreCase = true) ||
            combined.contains("قصيدة") ||
            combined.contains("قصيده") ||
            combined.contains("لطمية") ||
            combined.contains("لطميه")
    }

    private val WITHOUT_MUSIC_PHRASES = listOf(
        "بدون موسيقي", "بدون ايقاع", "بلا موسيقي", "without music", "no music"
    )

    private val ARABIC_SONG_REGEX = Regex(
        """(^|[\s\p{Punct}])[وبلفك]?(ال)?(اغنيه|اغاني|اغنيات|غناء|غنائي|غنائيه|مغني|مغنيه|مطرب|مطربه|طرب|طربيات|راب|شيله|شيلات|دبكه|رقص|راقص|راقصه|مهرجان|مهرجانات|حفله|حفلات|ريمكس|كاريوكي|دي\s*جي|موسيقي|عزف|فيديو\s+كليب|كليب|البوم)($|[\s\p{Punct}])"""
    )

    private val ENGLISH_SONG_REGEX = Regex(
        """\b(song|songs|music|musical|singer|singing|remix|karaoke|concert|concerts|dj|pop|rap|hiphop|hip-hop|dance|album|rahma|rahmariad|rahmariadh)\b""",
        RegexOption.IGNORE_CASE
    )

    private val BASIM_DEVOTIONAL_KEYWORDS = listOf(
        // لطميات
        "لطميه", "لطميات", "عزاء", "حسيني", "حسينيه", "موكب", "مواكب",
        "عاشوراء", "عاشور", "محرم", "كربلاء", "كربلا", "الطف", "اربعين",
        "الحسين", "العباس", "زينب", "الزهراء", "فاطمه", "علي الاكبر", "القاسم",
        // قصائد
        "قصيده", "قصائد", "نعي", "رثاء", "مراثي", "مرثيه",
        // مجالس
        "مجلس", "مجالس", "محاضره", "محاضرات", "منبر", "خطيب", "ماتم", "تعزيه",
        // أدعية
        "دعاء", "ادعيه", "مناجاه", "زياره", "زيارات", "توسل", "كميل", "الندبه",
        "سمات", "الفرج", "قران", "تلاوه", "سوره", "اذان", "صلاه", "تسبيح", "استغفار", "صلوات",
        // أناشيد
        "نشيد", "اناشيد", "انشوده", "مديح", "مدائح", "ابتهال", "ابتهالات", "تواشيح", "اسلامي", "اسلاميه", "ديني", "دينيه",
        // رواديد وباسم الكربلائي
        "باسم", "الكربلائي", "كربلائي", "رادود", "رواديد", "ملا",
        "الحلفي", "الوائلي", "مرتضي حرب", "الدلفي", "الكناني", "حسين فيصل",
        "قحطان البديري", "سيد فاقد", "الفتلاوي", "البياتي", "نزار القطري",
        "اباذر الحلواجي", "صالح الدرازي", "مهدي العبودي", "بوجباره", "العطار"
    )

    fun isSongOrMusicText(rawText: String): Boolean {
        if (rawText.isBlank()) return false
        var norm = normalizeArabic(rawText)
        for (phrase in WITHOUT_MUSIC_PHRASES) {
            norm = norm.replace(phrase, " ")
        }
        if (norm.contains("رحمه رياض") || norm.contains("rahmariad")) return true
        return ARABIC_SONG_REGEX.containsMatchIn(norm) || ENGLISH_SONG_REGEX.containsMatchIn(rawText)
    }

    fun isSongSearchQuery(query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return false
        return isSongOrMusicText(trimmed)
    }

    fun isApprovedBasimTopicText(
        combinedText: String,
        channelName: String = "",
        channelHandle: String = ""
    ): Boolean {
        if (isOfficialBasimChannelName(channelName, channelHandle)) return true
        val norm = normalizeArabic("$combinedText $channelName $channelHandle")
        if (norm.contains("basim") || norm.contains("karbalai") || norm.contains("karbalaei")) return true
        return BASIM_DEVOTIONAL_KEYWORDS.any { norm.contains(it) }
    }

    fun isAllowedInBasimMode(song: Song): Boolean {
        val combined = "${song.arabicTitle} ${song.title} ${song.sourcePlatform} ${song.channelHandle} ${song.description}"
        if (song.category == SongCategory.CONCERTS || isRahmaRelatedSong(song)) return false
        if (isSongOrMusicText(combined)) return false
        if (isLocalMediaSong(song)) return true
        return isOfficialBasimChannel(song) || isApprovedBasimTopicText(combined, song.sourcePlatform, song.channelHandle)
    }

    fun isAllowedInBasimMode(reel: RahmaReel): Boolean {
        val combined = "${reel.title} ${reel.songTitle} ${reel.caption} ${reel.platformLabel} ${reel.channelHandle}"
        if (isRahmaRelatedReel(reel)) return false
        if (isSongOrMusicText(combined)) return false
        return isOfficialBasimChannelName(reel.platformLabel, reel.channelHandle) ||
            isApprovedBasimTopicText(combined, reel.platformLabel, reel.channelHandle)
    }

    fun filterForBasimMode(songs: List<Song>): List<Song> {
        return songs.filter { isAllowedInBasimMode(it) }
    }

    private val TOPIC_STOP_WORDS = setOf(
        "من", "في", "على", "الى", "إلى", "عن", "مع", "هذا", "هذه", "التي", "الذي",
        "فيديو", "كليب", "حصريا", "رسمي", "الرسمي", "القناه", "جديد", "مباشر",
        "video", "official", "audio", "shorts", "clip", "new", "live", "hd", "4k", "1080p"
    )

    fun extractTopicKeywords(vararg texts: String): List<String> {
        val raw = texts.joinToString(" ")
        return normalizeArabic(raw)
            .split(TOPIC_SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.length >= 3 && it !in TOPIC_STOP_WORDS && it.none { ch -> ch.isDigit() } }
            .distinct()
            .take(8)
    }

    fun applySuggestionPriority(songs: List<Song>, prioritizeRahmaRiad: Boolean): List<Song> {
        return applySuggestionPriority(songs, prioritizeRahmaRiad, prioritizeBasim = false)
    }

    fun applySuggestionPriority(
        songs: List<Song>,
        prioritizeRahmaRiad: Boolean,
        prioritizeBasim: Boolean
    ): List<Song> {
        if (songs.size <= 1) return songs
        return when {
            prioritizeBasim -> songs.map { song ->
                val rank = when {
                    isOfficialBasimChannel(song) -> 2
                    isBasimRelatedSong(song) -> 1
                    else -> 0
                }
                song to rank
            }.sortedByDescending { it.second }.map { it.first }
            prioritizeRahmaRiad -> songs.map { song ->
                val rank = when {
                    isOfficialRahmaChannel(song) -> 2
                    isRahmaRelatedSong(song) -> 1
                    else -> 0
                }
                song to rank
            }.sortedByDescending { it.second }.map { it.first }
            else -> songs
        }
    }

    fun applyPersonalizedRanking(
        songs: List<Song>,
        watchHistory: List<Song>,
        favoriteSongs: List<Song>,
        searchHistory: List<String>,
        dislikedIds: Set<String>,
        dislikedKeywords: List<String>,
        prioritizeRahmaRiad: Boolean,
        prioritizeBasim: Boolean
    ): List<Song> {
        val baseVisible = if (prioritizeBasim) filterForBasimMode(songs) else songs
        val visible = baseVisible.filterNot { song ->
            dislikedIds.contains(song.id) ||
                (song.youtubeVideoId.isNotBlank() && dislikedIds.contains(song.youtubeVideoId))
        }
        if (visible.size <= 1) return visible

        val positiveKeywordCounts = mutableMapOf<String, Int>()
        val positiveChannels = mutableSetOf<String>()

        val scopedFavorites = if (prioritizeBasim) filterForBasimMode(favoriteSongs) else favoriteSongs
        val scopedHistory = if (prioritizeBasim) filterForBasimMode(watchHistory) else watchHistory
        val scopedSearchHistory = if (prioritizeBasim) {
            searchHistory.filterNot { isSongSearchQuery(it) }
        } else {
            searchHistory
        }

        scopedFavorites.forEach { fav ->
            val ch = normalizeArabic(fav.sourcePlatform)
            if (ch.isNotBlank()) positiveChannels.add(ch)
            extractTopicKeywords(fav.arabicTitle, fav.title, fav.sourcePlatform).forEach { kw ->
                positiveKeywordCounts[kw] = (positiveKeywordCounts[kw] ?: 0) + 3
            }
        }
        scopedHistory.take(30).forEach { watched ->
            val ch = normalizeArabic(watched.sourcePlatform)
            if (ch.isNotBlank()) positiveChannels.add(ch)
            extractTopicKeywords(watched.arabicTitle, watched.title, watched.sourcePlatform).forEach { kw ->
                positiveKeywordCounts[kw] = (positiveKeywordCounts[kw] ?: 0) + 2
            }
        }
        scopedSearchHistory.take(15).forEach { query ->
            extractTopicKeywords(query).forEach { kw ->
                positiveKeywordCounts[kw] = (positiveKeywordCounts[kw] ?: 0) + 2
            }
        }

        val dislikedNormSet = dislikedKeywords.map { normalizeArabic(it) }.filter { it.length >= 3 }.toSet()

        val scored = visible.map { song ->
            var score = 0
            if (prioritizeBasim) {
                score += when {
                    isOfficialBasimChannel(song) -> 120
                    isBasimRelatedSong(song) -> 70
                    else -> 0
                }
            } else if (prioritizeRahmaRiad) {
                score += when {
                    isOfficialRahmaChannel(song) -> 120
                    isRahmaRelatedSong(song) -> 70
                    else -> 0
                }
            }

            val normTitle = normalizeArabic("${song.arabicTitle} ${song.title}")
            val normChannel = normalizeArabic(song.sourcePlatform)
            val songKeywords = extractTopicKeywords(song.arabicTitle, song.title, song.sourcePlatform)

            if (normChannel.isNotBlank() && normChannel in positiveChannels) {
                score += 65
            }
            songKeywords.forEach { kw ->
                val weight = positiveKeywordCounts[kw] ?: 0
                if (weight > 0) score += (weight * 15).coerceAtMost(90)
                if (kw in dislikedNormSet) score -= 240
            }
            dislikedNormSet.forEach { badKw ->
                if (normTitle.contains(badKw) || normChannel.contains(badKw)) {
                    score -= 180
                }
            }
            song to score
        }
        return scored.sortedByDescending { it.second }.map { it.first }
    }

    fun parseViewsMetric(value: String): Long {
        if (value.isBlank()) return 0L
        val normalizedDigits = buildString(value.length) {
            for (ch in value) {
                when (ch) {
                    in '٠'..'٩' -> append(('0'.code + (ch.code - '٠'.code)).toChar())
                    in '۰'..'۹' -> append(('0'.code + (ch.code - '۰'.code)).toChar())
                    '٫' -> append('.')
                    '٬' -> {}
                    else -> append(ch)
                }
            }
        }
        val clean = normalizedDigits.lowercase().replace(",", "").trim()
        if (clean.isBlank()) return 0L
        val num = METRIC_NUM_REGEX.find(clean)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: return 0L
        return when {
            clean.contains("مليار") || METRIC_B_REGEX.containsMatchIn(clean) -> (num * 1_000_000_000.0).toLong()
            clean.contains("مليون") || METRIC_M_REGEX.containsMatchIn(clean) || clean.endsWith("m") -> (num * 1_000_000.0).toLong()
            clean.contains("ألف") || clean.contains("الف") || METRIC_K_REGEX.containsMatchIn(clean) || clean.endsWith("k") -> (num * 1_000.0).toLong()
            else -> num.toLong()
        }
    }

    fun sortChannelVideos(
        videos: List<Song>,
        mode: ChannelVideoSortMode,
        preserveOrderOnTie: Boolean = false
    ): List<Song> {
        if (videos.size <= 1) return videos
        val nowSeconds = System.currentTimeMillis() / 1000L
        return when (mode) {
            ChannelVideoSortMode.NEWEST -> {
                videos.mapIndexed { idx, song ->
                    val epoch = parsePublishEpochSeconds(song.publishDate, song.releaseYear, nowSeconds)
                    Triple(song, epoch, idx)
                }.sortedWith(
                    compareBy<Triple<Song, Long?, Int>> { if (it.second != null) 0 else 1 }
                        .thenByDescending { it.second ?: Long.MIN_VALUE }
                        .thenBy { it.third }
                ).map { it.first }
            }
            ChannelVideoSortMode.OLDEST -> {
                videos.mapIndexed { idx, song ->
                    val epoch = parsePublishEpochSeconds(song.publishDate, song.releaseYear, nowSeconds)
                    Triple(song, epoch, idx)
                }.sortedWith(
                    compareBy<Triple<Song, Long?, Int>> { if (it.second != null) 0 else 1 }
                        .thenBy { it.second ?: Long.MAX_VALUE }
                        .thenBy { if (preserveOrderOnTie) it.third else (videos.size - 1 - it.third) }
                ).map { it.first }
            }
            ChannelVideoSortMode.POPULAR -> {
                videos.mapIndexed { idx, song ->
                    Triple(song, parseViewsMetric(song.viewsCount), idx)
                }.sortedWith(
                    compareByDescending<Triple<Song, Long, Int>> { it.second }
                        .thenBy { it.third }
                ).map { it.first }
            }
        }
    }

    fun parsePublishEpochSeconds(
        rawDate: String,
        fallbackYear: String = "",
        nowSec: Long = System.currentTimeMillis() / 1000L
    ): Long? {
        val ignoredTokens = setOf(
            "فيديو", "محلي", "أوفلاين", "بدون إنترنت", "شورتس", "ريلز", "مباشر",
            "hd", "sd", "4k", "2k", "360p", "480p", "720p", "1080p",
            "youtube", "soundcloud", "instagram", "tiktok", "facebook",
            "يوتيوب", "إنستغرام", "انستغرام", "تيك توك", "فيسبوك", "ساوند كلاود"
        )

        fun normalizeDigits(input: String): String = buildString(input.length) {
            for (ch in input) {
                when (ch) {
                    in '٠'..'٩' -> append(('0'.code + (ch.code - '٠'.code)).toChar())
                    in '۰'..'۹' -> append(('0'.code + (ch.code - '۰'.code)).toChar())
                    else -> append(ch)
                }
            }
        }.trim()

        val text = rawDate.trim()
        if (text.isNotBlank() && !ignoredTokens.contains(text.lowercase())) {
            val normalized = normalizeDigits(text)

            // 1. Pure 4-digit year (e.g., "2012")
            val yearOnly = YEAR_ONLY_REGEX.find(normalized)?.value?.toIntOrNull()
            if (yearOnly != null && yearOnly in 1990..2100) {
                return runCatching {
                    java.time.LocalDate.of(yearOnly, 1, 1)
                        .atStartOfDay(java.time.ZoneOffset.UTC)
                        .toEpochSecond()
                }.getOrNull()
            }

            // 2. Numeric epoch seconds / millis
            if (EPOCH_DIGITS_REGEX.matches(normalized)) {
                val rawEpoch = normalized.toLongOrNull()
                if (rawEpoch != null && rawEpoch > 0L) {
                    return if (normalized.length <= 10) rawEpoch else rawEpoch / 1000L
                }
            }

            // 3. ISO / calendar date formats
            parseCalendarDateMillis(normalized)?.let { millis ->
                if (millis > 0L) return millis / 1000L
            }

            // 4. Relative Arabic / English time expressions
            val lower = normalized.lowercase()
            val extractedNum = Regex("""(\d+)""").find(lower)?.groupValues?.getOrNull(1)?.toLongOrNull()
            val dualMatch = lower.contains("يومين") ||
                lower.contains("ساعتين") ||
                lower.contains("دقيقتين") ||
                lower.contains("أسبوعين") ||
                lower.contains("اسبوعين") ||
                lower.contains("شهرين") ||
                lower.contains("سنتين") ||
                lower.contains("عامين")
            val quantity = (extractedNum ?: if (dualMatch) 2L else 1L).coerceAtLeast(1L)

            val deltaSeconds: Long? = when {
                lower.contains("الآن") || lower.contains("لحظ") ||
                    lower.contains("just now") || lower.contains("today") -> 0L
                lower.contains("أمس") || lower.contains("البارحة") || lower.contains("yesterday") -> 86_400L
                lower.contains("ثاني") || lower.contains("ثوان") || lower.contains("second") -> quantity
                lower.contains("دقيق") || lower.contains("دقائق") || lower.contains("minute") ||
                    Regex("""\b\d+\s*min(s)?\b""").containsMatchIn(lower) -> quantity * 60L
                lower.contains("ساع") || lower.contains("hour") ||
                    Regex("""\b\d+\s*hr(s)?\b""").containsMatchIn(lower) -> quantity * 3_600L
                lower.contains("يوم") || lower.contains("أيام") || lower.contains("ايام") || lower.contains("day") -> quantity * 86_400L
                lower.contains("أسبوع") || lower.contains("اسبوع") || lower.contains("أسابيع") ||
                    lower.contains("اسابيع") || lower.contains("week") -> quantity * 604_800L
                lower.contains("شهر") || lower.contains("أشهر") || lower.contains("شهور") || lower.contains("month") -> quantity * 2_592_000L
                lower.contains("سن") || lower.contains("عام") || lower.contains("أعوام") || lower.contains("year") -> quantity * 31_536_000L
                else -> null
            }
            if (deltaSeconds != null) {
                return (nowSec - deltaSeconds).coerceAtLeast(1L)
            }
        }

        val cleanYear = fallbackYear.trim()
        if (cleanYear.isNotBlank() && !ignoredTokens.contains(cleanYear.lowercase())) {
            val normalizedYear = normalizeDigits(cleanYear)
            val yearInt = Regex("""\b(19\d{2}|20\d{2})\b""").find(normalizedYear)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (yearInt != null && yearInt in 1990..2100) {
                return runCatching {
                    java.time.LocalDate.of(yearInt, 1, 1)
                        .atStartOfDay(java.time.ZoneOffset.UTC)
                        .toEpochSecond()
                }.getOrNull()
            }
        }
        return null
    }

    fun parsePublishRecencyScore(rawDate: String, fallbackRank: Int): Long {
        return parsePublishEpochSeconds(rawDate) ?: fallbackRank.toLong()
    }

    fun formatRelativePublishTime(
        rawDate: String,
        timestampMs: Long = 0L,
        fallbackYear: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val ignoredTokens = setOf(
            "فيديو", "محلي", "أوفلاين", "بدون إنترنت", "شورتس", "ريلز", "مباشر",
            "hd", "sd", "4k", "2k", "360p", "480p", "720p", "1080p",
            "youtube", "soundcloud", "instagram", "tiktok", "facebook",
            "يوتيوب", "إنستغرام", "انستغرام", "تيك توك", "فيسبوك", "ساوند كلاود"
        )
        val cleanRaw = rawDate.trim()
        if (cleanRaw.isNotBlank() && !ignoredTokens.contains(cleanRaw.lowercase())) {
            val normalizedDigits = buildString(cleanRaw.length) {
                for (ch in cleanRaw) {
                    when (ch) {
                        in '٠'..'٩' -> append(('0'.code + (ch.code - '٠'.code)).toChar())
                        in '۰'..'۹' -> append(('0'.code + (ch.code - '۰'.code)).toChar())
                        else -> append(ch)
                    }
                }
            }.trim()

            // 1. Check pure 4-digit year first
            val yearOnly = Regex("""^\d{4}$""").find(normalizedDigits)?.value?.toIntOrNull()
            if (yearOnly != null && yearOnly in 1990..2100) {
                return formatRelativeFromYear(yearOnly, nowMillis)
            }

            // 2. Check numeric epoch millis/seconds
            if (Regex("""^\d{10,13}$""").matches(normalizedDigits)) {
                val rawEpoch = normalizedDigits.toLongOrNull()
                if (rawEpoch != null && rawEpoch > 0L) {
                    val millis = if (normalizedDigits.length <= 10) rawEpoch * 1000L else rawEpoch
                    return formatRelativeFromMillisDiff((nowMillis - millis).coerceAtLeast(0L))
                }
            }

            // 3. Parse ISO / calendar date strings
            val parsedMillis = parseCalendarDateMillis(normalizedDigits)
            if (parsedMillis != null && parsedMillis > 0L) {
                return formatRelativeFromMillisDiff((nowMillis - parsedMillis).coerceAtLeast(0L))
            }

            // 4. Parse Arabic / English relative date strings into canonical "قبل ..."
            val lower = normalizedDigits.lowercase()
            val num = Regex("""(\d+)""").find(lower)?.groupValues?.getOrNull(1)?.toLongOrNull()
            val isDual = lower.contains("يومين") ||
                lower.contains("ساعتين") ||
                lower.contains("دقيقتين") ||
                lower.contains("أسبوعين") ||
                lower.contains("اسبوعين") ||
                lower.contains("شهرين") ||
                lower.contains("سنتين") ||
                lower.contains("عامين")
            val qty = (num ?: if (isDual) 2L else 1L).coerceAtLeast(1L)

            return when {
                lower.contains("الآن") || lower.contains("لحظ") ||
                    lower.contains("just now") || lower.contains("today") ||
                    lower.contains("ثاني") || lower.contains("ثوان") || lower.contains("second") ->
                    "قبل لحظات"
                lower.contains("أمس") || lower.contains("البارحة") || lower.contains("yesterday") ->
                    "قبل يوم"
                lower.contains("دقيق") || lower.contains("دقائق") || lower.contains("minute") ||
                    Regex("""\b\d+\s*min(s)?\b""").containsMatchIn(lower) ->
                    formatArabicRelativeUnit(qty, "دقيقة", "دقيقتين", "دقائق", "دقيقة")
                lower.contains("ساع") || lower.contains("hour") ||
                    Regex("""\b\d+\s*hr(s)?\b""").containsMatchIn(lower) ->
                    formatArabicRelativeUnit(qty, "ساعة", "ساعتين", "ساعات", "ساعة")
                lower.contains("يوم") || lower.contains("أيام") || lower.contains("ايام") || lower.contains("day") ->
                    formatArabicRelativeUnit(qty, "يوم", "يومين", "أيام", "يوم")
                lower.contains("أسبوع") || lower.contains("اسبوع") || lower.contains("أسابيع") ||
                    lower.contains("اسابيع") || lower.contains("week") ->
                    formatArabicRelativeUnit(qty, "أسبوع", "أسبوعين", "أسابيع", "أسبوع")
                lower.contains("شهر") || lower.contains("أشهر") || lower.contains("شهور") || lower.contains("month") ->
                    formatArabicRelativeUnit(qty, "شهر", "شهرين", "أشهر", "شهر")
                lower.contains("سن") || lower.contains("عام") || lower.contains("أعوام") || lower.contains("year") ->
                    formatArabicRelativeUnit(qty, "سنة", "سنتين", "سنوات", "سنة")
                cleanRaw.startsWith("قبل ") -> cleanRaw
                cleanRaw.startsWith("منذ ") -> "قبل ${cleanRaw.removePrefix("منذ ").trim()}"
                else -> if (timestampMs > 0L) {
                    formatRelativeFromMillisDiff((nowMillis - timestampMs).coerceAtLeast(0L))
                } else {
                    ""
                }
            }
        }

        if (timestampMs > 0L) {
            return formatRelativeFromMillisDiff((nowMillis - timestampMs).coerceAtLeast(0L))
        }

        val cleanYear = fallbackYear.trim()
        if (cleanYear.isNotBlank() && !ignoredTokens.contains(cleanYear.lowercase())) {
            val yearInt = Regex("""\d{4}""").find(cleanYear)?.value?.toIntOrNull()
            if (yearInt != null && yearInt in 1990..2100) {
                return formatRelativeFromYear(yearInt, nowMillis)
            }
        }
        return ""
    }

    private fun parseCalendarDateMillis(normalizedText: String): Long? {
        runCatching { return java.time.Instant.parse(normalizedText).toEpochMilli() }
        runCatching { return java.time.OffsetDateTime.parse(normalizedText).toInstant().toEpochMilli() }
        val localDateTimePatterns = listOf(
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy/MM/dd HH:mm:ss",
            "yyyy/MM/dd HH:mm",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (pattern in localDateTimePatterns) {
            runCatching {
                val formatter = java.time.format.DateTimeFormatter.ofPattern(pattern)
                val ldt = java.time.LocalDateTime.parse(normalizedText.take(pattern.replace("'", "").length), formatter)
                return ldt.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }
        val datePrefix = normalizedText.take(10)
        val localDatePatterns = listOf("yyyy-MM-dd", "yyyy/MM/dd", "dd/MM/yyyy", "dd-MM-yyyy")
        for (pattern in localDatePatterns) {
            runCatching {
                val formatter = java.time.format.DateTimeFormatter.ofPattern(pattern)
                val ld = java.time.LocalDate.parse(datePrefix, formatter)
                return ld.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }
        val yearMonthMatch = Regex("""^(\d{4})[-/](\d{1,2})$""").find(normalizedText)
        if (yearMonthMatch != null) {
            val y = yearMonthMatch.groupValues[1].toIntOrNull()
            val m = yearMonthMatch.groupValues[2].toIntOrNull()
            if (y != null && m != null && m in 1..12) {
                runCatching {
                    val ld = java.time.LocalDate.of(y, m, 1)
                    return ld.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                }
            }
        }
        return null
    }

    private fun formatRelativeFromYear(year: Int, nowMillis: Long): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentYear = cal.get(java.util.Calendar.YEAR)
        val yearDiff = (currentYear - year).coerceAtLeast(0)
        return when {
            yearDiff == 0 -> "قبل أشهر"
            else -> formatArabicRelativeUnit(yearDiff.toLong(), "سنة", "سنتين", "سنوات", "سنة")
        }
    }

    private fun formatRelativeFromMillisDiff(diffMs: Long): String {
        val safeDiff = diffMs.coerceAtLeast(0L)
        val minutes = safeDiff / 60_000L
        val hours = safeDiff / 3_600_000L
        val days = safeDiff / 86_400_000L
        return when {
            minutes < 1L -> "قبل لحظات"
            hours < 1L -> formatArabicRelativeUnit(minutes, "دقيقة", "دقيقتين", "دقائق", "دقيقة")
            days < 1L -> formatArabicRelativeUnit(hours, "ساعة", "ساعتين", "ساعات", "ساعة")
            days < 7L -> formatArabicRelativeUnit(days, "يوم", "يومين", "أيام", "يوم")
            days < 30L -> formatArabicRelativeUnit((days / 7L).coerceAtLeast(1L), "أسبوع", "أسبوعين", "أسابيع", "أسبوع")
            days < 365L -> formatArabicRelativeUnit((days / 30L).coerceAtLeast(1L), "شهر", "شهرين", "أشهر", "شهر")
            else -> formatArabicRelativeUnit((days / 365L).coerceAtLeast(1L), "سنة", "سنتين", "سنوات", "سنة")
        }
    }

    private fun formatArabicRelativeUnit(
        count: Long,
        singular: String,
        dual: String,
        plural: String,
        singularAfterTen: String
    ): String {
        val safe = count.coerceAtLeast(1L)
        return when {
            safe == 1L -> "قبل $singular"
            safe == 2L -> "قبل $dual"
            safe in 3L..10L -> "قبل $safe $plural"
            else -> "قبل $safe $singularAfterTen"
        }
    }

    fun isRahmaRelatedReel(reel: RahmaReel): Boolean {
        if (isOfficialRahmaChannelName(reel.platformLabel, reel.channelHandle)) return true
        val combined = "${reel.title} ${reel.songTitle} ${reel.caption} ${reel.platformLabel} ${reel.channelHandle}"
        return combined.contains("رحمة") ||
            combined.contains("رحمه") ||
            combined.contains("rahma", ignoreCase = true)
    }

    fun isBasimRelatedReel(reel: RahmaReel): Boolean {
        if (isOfficialBasimChannelName(reel.platformLabel, reel.channelHandle)) return true
        val combined = "${reel.title} ${reel.songTitle} ${reel.caption} ${reel.platformLabel} ${reel.channelHandle}"
        return combined.contains("باسم") ||
            combined.contains("الكربلائي") ||
            combined.contains("basim", ignoreCase = true) ||
            combined.contains("karbalai", ignoreCase = true)
    }

    fun filterAndRankReels(
        reels: List<RahmaReel>,
        dislikedIds: Set<String>,
        dislikedKeywords: List<String>
    ): List<RahmaReel> {
        val filtered = reels.filterNot { reel ->
            dislikedIds.contains(reel.id) ||
                (reel.youtubeVideoId.isNotBlank() && dislikedIds.contains(reel.youtubeVideoId))
        }
        if (dislikedKeywords.isEmpty() || filtered.size <= 1) return filtered
        val badSet = dislikedKeywords.map { normalizeArabic(it) }.filter { it.length >= 3 }
        return filtered.sortedByDescending { reel ->
            val norm = normalizeArabic("${reel.title} ${reel.songTitle} ${reel.platformLabel}")
            val hits = badSet.count { norm.contains(it) }
            -hits * 100
        }
    }

    /**
     * Shorts Tab (شورتس): Strictly follows the artist selected in Settings (Rahma Riad OR Basim Karbalai),
     * or trending reels when neither artist is active. Never pollutes an artist's Shorts tab with unrelated trending clips.
     */
    fun filterReelsForShortsTab(
        reels: List<RahmaReel>,
        settings: AppSettings,
        dislikedIds: Set<String> = emptySet(),
        dislikedKeywords: List<String> = emptyList()
    ): List<RahmaReel> {
        val sourceFiltered = filterReelsByEnabledSources(reels, settings)
        val artistFiltered = when (settings.activeArtistMode) {
            ArtistMode.RAHMA_RIAD -> sourceFiltered.filter { isRahmaRelatedReel(it) }
            ArtistMode.BASIM_KARBALAI -> sourceFiltered.filter { isBasimRelatedReel(it) && isAllowedInBasimMode(it) }
            ArtistMode.NEUTRAL -> sourceFiltered
        }
        val ranked = filterAndRankReels(artistFiltered, dislikedIds, dislikedKeywords)
        val badSet = dislikedKeywords.map { normalizeArabic(it) }.filter { it.length >= 3 }
        return ranked.sortedByDescending { reel ->
            val norm = normalizeArabic("${reel.title} ${reel.songTitle} ${reel.platformLabel}")
            val badPenalty = if (badSet.any { norm.contains(it) }) -1_000_000_000L else 0L
            val officialBonus = when (settings.activeArtistMode) {
                ArtistMode.RAHMA_RIAD -> if (isOfficialRahmaChannelName(reel.platformLabel, reel.channelHandle)) 500_000_000L else 0L
                ArtistMode.BASIM_KARBALAI -> if (isOfficialBasimChannelName(reel.platformLabel, reel.channelHandle)) 500_000_000L else 0L
                ArtistMode.NEUTRAL -> 0L
            }
            badPenalty + officialBonus + parseViewsMetric(reel.viewsCount) + reel.initialLikes.toLong()
        }
    }

    private fun reelCreatorBucketKey(reel: RahmaReel): String {
        if (isRahmaRelatedReel(reel)) return "creator:rahma_riad"
        if (isBasimRelatedReel(reel)) return "creator:basim_karbalai"
        val channelId = reel.channelId.trim().lowercase()
        if (channelId.isNotBlank()) return "ch:$channelId"
        val handle = reel.channelHandle.trim().trimStart('@').lowercase()
        if (handle.isNotBlank()) return "handle:$handle"
        val normLabel = normalizeArabic(reel.platformLabel)
        val genericLabels = setOf("", "يوتيوب", "youtube", "يوتيوب شورتس", "شورتس", "غير محدد")
        if (normLabel !in genericLabels) return "label:$normLabel"
        return "yt:${reel.youtubeVideoId.ifBlank { reel.id }}"
    }

    /**
     * Home UI Shelf (الواجهة فقط): Diverse multi-source Shorts (selected mode + multiple trending channels).
     * Never shows reels from only a single party/creator in the Home shelf, and in Basim mode excludes songs.
     */
    fun filterReelsForHomeShelf(
        reels: List<RahmaReel>,
        settings: AppSettings,
        dislikedIds: Set<String> = emptySet(),
        dislikedKeywords: List<String> = emptyList()
    ): List<RahmaReel> {
        val sourceFiltered = filterReelsByEnabledSources(reels, settings)
        val scoped = when (settings.activeArtistMode) {
            ArtistMode.RAHMA_RIAD -> sourceFiltered.filterNot {
                (isBasimRelatedReel(it) || isApprovedBasimTopicText("${it.title} ${it.songTitle} ${it.caption}", it.platformLabel, it.channelHandle)) &&
                    !isRahmaRelatedReel(it)
            }
            ArtistMode.BASIM_KARBALAI -> sourceFiltered.filter { isAllowedInBasimMode(it) }
            ArtistMode.NEUTRAL -> sourceFiltered
        }
        val ranked = filterAndRankReels(scoped, dislikedIds, dislikedKeywords)
        if (ranked.isEmpty()) return emptyList()

        val badSet = dislikedKeywords.map { normalizeArabic(it) }.filter { it.length >= 3 }
        fun baseScore(reel: RahmaReel): Long {
            val norm = normalizeArabic("${reel.title} ${reel.songTitle} ${reel.platformLabel}")
            val badPenalty = if (badSet.any { norm.contains(it) }) -1_000_000_000L else 0L
            return badPenalty + parseViewsMetric(reel.viewsCount) + reel.initialLikes.toLong()
        }

        val bucketsByCreator = linkedMapOf<String, MutableList<RahmaReel>>()
        ranked.sortedByDescending(::baseScore).forEach { reel ->
            val key = reelCreatorBucketKey(reel)
            bucketsByCreator.getOrPut(key) { mutableListOf() }.add(reel)
        }

        // Never display reels from only a single channel/party in the Home shelf
        if (bucketsByCreator.size <= 1) return emptyList()

        fun bucketPriority(key: String, items: List<RahmaReel>): Long {
            val topScore = baseScore(items.first())
            val selectedArtistBump = when (settings.activeArtistMode) {
                ArtistMode.RAHMA_RIAD -> if (key == "creator:rahma_riad") 50_000_000L else 0L
                ArtistMode.BASIM_KARBALAI -> if (key == "creator:basim_karbalai") 50_000_000L else 0L
                ArtistMode.NEUTRAL -> 0L
            }
            return topScore + selectedArtistBump
        }

        val orderedBuckets = bucketsByCreator.entries
            .sortedByDescending { (key, items) -> bucketPriority(key, items) }
            .map { (_, items) -> items }

        // Cap any single creator when many creators exist so one channel never monopolizes the shelf
        val maxPerCreator = if (orderedBuckets.size >= 4) 3 else Int.MAX_VALUE
        val diversified = ArrayList<RahmaReel>(ranked.size)
        var round = 0
        while (round < maxPerCreator) {
            var addedInRound = false
            for (bucket in orderedBuckets) {
                if (round < bucket.size) {
                    diversified.add(bucket[round])
                    addedInRound = true
                }
            }
            if (!addedInRound) break
            round++
        }
        return diversified
    }

    private fun cleanComparableText(raw: String): String {
        return normalizeArabic(raw)
            .replace(Regex("[\\p{Punct}•|/()\\[\\]«»ـ\\-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun resolveEffectiveContentAliases(
        query: String,
        extraAliases: List<String> = emptyList(),
        settings: AppSettings? = null
    ): List<String> {
        val cleanQuery = cleanComparableText(query)
        if (cleanQuery.length < 2) return emptyList()
        val tokens = cleanQuery.split(Regex("\\s+")).filter { it.length >= 2 }
        val collected = LinkedHashSet<String>()

        extraAliases.forEach { alias ->
            val trimmed = alias.trim()
            if (trimmed.isNotBlank()) collected.add(trimmed)
        }
        runCatching {
            com.example.data.remote.SearchGroundingService
                .getCachedSearchPhrases(query, settings)
                .forEach { if (it.isNotBlank()) collected.add(it.trim()) }
        }

        if (settings?.basimKarbalaiModeEnabled != true) {
            for (seed in OFFLINE_CONTENT_LYRIC_SEEDS) {
                val seedHit = seed.insidePhrases.any { rawPhrase ->
                    val normPhrase = cleanComparableText(rawPhrase)
                    normPhrase.contains(cleanQuery) ||
                        cleanQuery.contains(normPhrase) ||
                        (tokens.size >= 2 && tokens.all { normPhrase.contains(it) })
                }
                if (seedHit) {
                    collected.add(seed.workTitle)
                    collected.add("${seed.workTitle} ${seed.artistHint}")
                }
            }
        }
        return collected.toList()
    }

    /**
     * Deep content matcher reusable across Local Media, Downloads, Watch History, Favorites, and Playlists.
     * Supports Arabic normalization, token matching, and inside-video lyric/content aliases.
     */
    fun matchesDeepContentQuery(
        fields: List<String>,
        query: String,
        extraAliases: List<String> = emptyList()
    ): Boolean {
        val cleanQuery = cleanComparableText(query)
        if (cleanQuery.isBlank()) return true
        val queryTokens = cleanQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        val combinedNorm = cleanComparableText(fields.filter { it.isNotBlank() }.joinToString(" "))
        if (combinedNorm.isBlank()) return false

        if (combinedNorm.contains(cleanQuery)) return true
        if (queryTokens.isNotEmpty() && queryTokens.all { combinedNorm.contains(it) }) return true

        val aliases = resolveEffectiveContentAliases(query, extraAliases)
        for (alias in aliases) {
            val normAlias = cleanComparableText(alias)
            if (normAlias.isBlank()) continue
            if (combinedNorm.contains(normAlias)) return true
            val aliasTokens = normAlias.split(Regex("\\s+")).filter { it.length >= 2 }
            if (aliasTokens.isNotEmpty() && aliasTokens.all { combinedNorm.contains(it) }) return true
        }
        return false
    }

    /**
     * Flexible Arabic + English search prioritizing closest/exact matches at the top first,
     * and deeply indexing inside-video lyrics, descriptions, metadata, and content aliases.
     */
    fun computeSearchRelevanceScore(
        song: Song,
        normQuery: String,
        tokens: List<String>,
        prioritizeRahmaRiad: Boolean = false,
        extraAliases: List<String> = emptyList()
    ): Int {
        val cleanQuery = cleanComparableText(normQuery)
        if (cleanQuery.isBlank()) return 0
        val cleanTokens = cleanQuery.split(Regex("\\s+")).filter { it.isNotBlank() }.ifEmpty { tokens }

        val normArTitle = cleanComparableText(song.arabicTitle)
        val normEnTitle = cleanComparableText(song.title)
        val normChannel = cleanComparableText("${song.sourcePlatform} ${song.channelHandle} ${song.composer} ${song.lyricist}")
        val normLyrics = cleanComparableText(song.lyrics)
        val normDesc = cleanComparableText("${song.description} ${song.category.displayName} ${song.releaseYear}")

        var hasMatch = false
        var score = 0

        // 1. Exact Title Match
        if (normArTitle == cleanQuery || normEnTitle == cleanQuery) {
            score += 4000
            hasMatch = true
        }
        // 2. Title starts with query
        else if (normArTitle.startsWith(cleanQuery) || normEnTitle.startsWith(cleanQuery)) {
            score += 2400
            hasMatch = true
        }
        // 3. Title contains exact query phrase
        else if (normArTitle.contains(cleanQuery) || normEnTitle.contains(cleanQuery)) {
            score += 1400
            hasMatch = true
        }

        // 4. Word-boundary exact match in title
        val arWords = normArTitle.split(Regex("\\s+")).filter { it.isNotBlank() }
        val enWords = normEnTitle.split(Regex("\\s+")).filter { it.isNotBlank() }
        val titleWords = arWords + enWords
        if (titleWords.any { it == cleanQuery }) {
            score += 650
            hasMatch = true
        }

        // 5. Individual & ordered/close tokens match in title
        val matchedTitleTokens = cleanTokens.count { t ->
            normArTitle.contains(t) || normEnTitle.contains(t)
        }
        if (matchedTitleTokens > 0) {
            score += matchedTitleTokens * 220
            hasMatch = true
            if (cleanTokens.isNotEmpty() && matchedTitleTokens == cleanTokens.size) {
                score += 600 // All search tokens found in title
                var cursorAr = 0
                var inOrderAr = true
                for (t in cleanTokens) {
                    val idx = normArTitle.indexOf(t, cursorAr)
                    if (idx < 0) {
                        inOrderAr = false
                        break
                    }
                    cursorAr = idx + t.length
                }
                if (inOrderAr) score += 320
            }
        } else {
            val closeMatches = cleanTokens.count { t ->
                t.length >= 3 && titleWords.any { w -> w.startsWith(t) || (w.length >= 3 && t.startsWith(w)) }
            }
            if (closeMatches > 0) {
                score += closeMatches * 110
                hasMatch = true
            }
        }

        // 6. Lyrics / Inside-Video Spoken Words Match
        if (normLyrics.isNotBlank()) {
            if (normLyrics.contains(cleanQuery)) {
                score += 1250
                hasMatch = true
            } else {
                val matchedLyricTokens = cleanTokens.count { normLyrics.contains(it) }
                if (matchedLyricTokens > 0) {
                    score += matchedLyricTokens * 190
                    hasMatch = true
                    if (matchedLyricTokens == cleanTokens.size) {
                        score += 520
                    }
                }
            }
        }

        // 7. Channel / Artist / Composer / Lyricist match
        if (normChannel == cleanQuery) {
            score += 900
            hasMatch = true
        } else if (normChannel.contains(cleanQuery)) {
            score += 420
            hasMatch = true
        } else {
            val matchedChannelTokens = cleanTokens.count { normChannel.contains(it) }
            if (matchedChannelTokens > 0) {
                score += matchedChannelTokens * 90
                hasMatch = true
            }
        }

        // 8. Description / Snippet / Captions / Category match
        if (normDesc.isNotBlank()) {
            if (normDesc.contains(cleanQuery)) {
                score += 520
                hasMatch = true
            } else {
                val matchedDescTokens = cleanTokens.count { normDesc.contains(it) }
                if (matchedDescTokens > 0) {
                    score += matchedDescTokens * 110
                    hasMatch = true
                    if (matchedDescTokens == cleanTokens.size) {
                        score += 260
                    }
                }
            }
        }

        // 9. AI / Offline Content-to-Title Expansion (e.g. "احبك حب عمري" -> "شي حلو")
        val aliases = resolveEffectiveContentAliases(normQuery, extraAliases)
        if (aliases.isNotEmpty()) {
            val combinedTitleAndChannel = "$normArTitle $normEnTitle $normChannel"
            var bestAliasBoost = 0
            for (alias in aliases) {
                val normAlias = cleanComparableText(alias)
                if (normAlias.length < 2) continue
                val aliasTokens = normAlias.split(Regex("\\s+")).filter { it.length >= 2 }
                val boost = when {
                    normArTitle == normAlias || normEnTitle == normAlias -> 1550
                    normArTitle.contains(normAlias) || normEnTitle.contains(normAlias) -> 1300
                    aliasTokens.isNotEmpty() && aliasTokens.all { combinedTitleAndChannel.contains(it) } -> 1050
                    else -> 0
                }
                if (boost > bestAliasBoost) bestAliasBoost = boost
            }
            if (bestAliasBoost > 0) {
                score += bestAliasBoost
                hasMatch = true
            }
        }

        if (!hasMatch) return 0

        if (prioritizeRahmaRiad) {
            if (isOfficialRahmaChannel(song)) {
                score += 35
            } else if (isRahmaRelatedSong(song)) {
                score += 20
            }
        }
        if (song.isFeatured) score += 2

        return score
    }

    fun rankChannelsByRelevance(
        channels: List<YouTubeChannelSummary>,
        query: String
    ): List<YouTubeChannelSummary> {
        val cleanQuery = cleanComparableText(query)
        if (cleanQuery.isBlank() || channels.size <= 1) return channels
        val tokens = cleanQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        return channels.withIndex().sortedWith(
            compareByDescending<IndexedValue<YouTubeChannelSummary>> { (_, ch) ->
                val titleClean = cleanComparableText(ch.title)
                val handleClean = cleanComparableText(ch.handle.removePrefix("@"))
                var score = 0
                if (titleClean == cleanQuery || handleClean == cleanQuery) score += 4000
                else if (titleClean.startsWith(cleanQuery) || handleClean.startsWith(cleanQuery)) score += 2400
                else if (titleClean.contains(cleanQuery) || handleClean.contains(cleanQuery)) score += 1400
                val tokenHits = tokens.count { t -> titleClean.contains(t) || handleClean.contains(t) }
                score += tokenHits * 250
                if (tokens.isNotEmpty() && tokenHits == tokens.size) score += 600
                score
            }.thenBy { it.index }
        ).map { it.value }
    }

    fun rankPlaylistsByRelevance(
        playlists: List<ChannelPlaylist>,
        query: String
    ): List<ChannelPlaylist> {
        val cleanQuery = cleanComparableText(query)
        if (cleanQuery.isBlank() || playlists.size <= 1) return playlists
        val tokens = cleanQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        return playlists.withIndex().sortedWith(
            compareByDescending<IndexedValue<ChannelPlaylist>> { (_, pl) ->
                val titleClean = cleanComparableText(pl.title)
                val chClean = cleanComparableText(pl.channelTitle)
                var score = 0
                if (titleClean == cleanQuery) score += 4000
                else if (titleClean.startsWith(cleanQuery)) score += 2400
                else if (titleClean.contains(cleanQuery)) score += 1400
                val tokenHits = tokens.count { t -> titleClean.contains(t) }
                score += tokenHits * 240
                if (tokens.isNotEmpty() && tokenHits == tokens.size) score += 550
                if (chClean.contains(cleanQuery)) score += 300
                else score += tokens.count { chClean.contains(it) } * 70
                score
            }.thenBy { it.index }
        ).map { it.value }
    }

    /**
     * Search songs prioritizing the most exact and relevant match first.
     */
    fun searchSongs(
        songs: List<Song>,
        query: String,
        prioritizeRahmaRiad: Boolean = false
    ): List<Song> {
        if (query.isBlank()) return applySuggestionPriority(songs, prioritizeRahmaRiad)
        val normQuery = normalizeArabic(query)
        val tokens = normQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return applySuggestionPriority(songs, prioritizeRahmaRiad)

        return songs.mapNotNull { song ->
            val score = computeSearchRelevanceScore(song, normQuery, tokens, prioritizeRahmaRiad)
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

    fun isLocalMediaSong(song: Song): Boolean {
        val url = song.externalUrl.orEmpty()
        return song.category == SongCategory.LOCAL_MEDIA ||
            url.startsWith("content://", ignoreCase = true) ||
            url.startsWith("file://", ignoreCase = true) ||
            !song.localFilePath.isNullOrBlank()
    }

    fun isOfficialRahmaChannel(song: Song): Boolean {
        if (isLocalMediaSong(song)) return false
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
        val localSaved = song.thumbnailLocalPath.trim().takeIf { it.isNotBlank() }
        if (localSaved != null) {
            val resolvedLocal = com.example.data.local.LocalMediaThumbnailHelper.resolveExistingLocalImageUri(localSaved)
            if (resolvedLocal != null) return resolvedLocal
        }
        val rawThumb = song.thumbnailUrl?.trim().orEmpty()
        if (rawThumb.isNotBlank()) {
            val existingImageUri = com.example.data.local.LocalMediaThumbnailHelper.resolveExistingLocalImageUri(rawThumb)
            if (existingImageUri != null) return existingImageUri
            if (rawThumb.startsWith("http://", ignoreCase = true) ||
                rawThumb.startsWith("https://", ignoreCase = true) ||
                rawThumb.startsWith("content://", ignoreCase = true) ||
                rawThumb.startsWith("file://", ignoreCase = true)
            ) {
                return rawThumb
            }
        }
        val ext = song.externalUrl?.trim()?.takeIf {
            it.startsWith("content://", ignoreCase = true) ||
                it.startsWith("file://", ignoreCase = true)
        }
        if (ext != null) return ext
        return if (song.youtubeVideoId.isNotBlank()) {
            "https://i.ytimg.com/vi/${song.youtubeVideoId}/hqdefault.jpg"
        } else null
    }

    fun resolvedAvatarUrl(song: Song): String? {
        if (isLocalMediaSong(song)) {
            return resolvedThumbnailUrl(song)
        }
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

        if (song.isCountdownPremierePending) {
            val scheduleLabel = if (song.premiereStartTimeMs > 0L) {
                "عرض أول • ${com.example.data.remote.PremiereMetadataParser.formatScheduledDateTimeArabic(song.premiereStartTimeMs)}"
            } else {
                "عرض أول قادم"
            }
            addUnique(scheduleLabel)
        } else {
            val pubDate = formatRelativePublishTime(
                rawDate = song.publishDate,
                fallbackYear = song.releaseYear
            )
            if (pubDate.isNotBlank() &&
                !isGenericPlaceholderStat(pubDate, channelDisplay, sourceLabel) &&
                !pubDate.equals(song.sourcePlatform, ignoreCase = true)
            ) {
                addUnique(pubDate)
            }
        }

        return parts.joinToString(" • ")
    }

    fun displayChannelName(song: Song): String {
        if (isLocalMediaSong(song)) {
            return DownloadedVideoRecognizer.sanitizeChannelName(song.composer)
                .ifBlank { DownloadedVideoRecognizer.sanitizeChannelName(song.sourcePlatform) }
                .ifBlank { DownloadedVideoRecognizer.sanitizeChannelName(song.channelHandle) }
        }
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
                ?: song.composer.takeIf { it.isNotBlank() }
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
            ?: song.composer.takeIf { it.isNotBlank() }
            ?: song.channelHandle.takeIf { it.isNotBlank() }
            ?: displayMediaSourceLabel(song).takeIf { it.isNotBlank() }
            ?: "مصدر غير محدد"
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
        query: String,
        prioritizeRahmaRiad: Boolean = false
    ): List<Song> {
        val localMatches = searchSongs(localSongs, query, prioritizeRahmaRiad)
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
            } else if (existing.sourcePlatform.isBlank() && song.sourcePlatform.isNotBlank()) {
                combined[k] = existing.copy(
                    sourcePlatform = song.sourcePlatform,
                    channelHandle = song.channelHandle.ifBlank { existing.channelHandle },
                    channelAvatarUrl = existing.channelAvatarUrl ?: song.channelAvatarUrl
                )
            }
        }

        val normQuery = normalizeArabic(query)
        val tokens = normQuery.split(Regex("\\s+")).filter { it.isNotBlank() }

        return combined.values.sortedByDescending { song ->
            computeSearchRelevanceScore(song, normQuery, tokens, prioritizeRahmaRiad)
        }
    }

    fun mergeCategoryTagSearch(
        categoryLocalSongs: List<Song>,
        remoteSongs: List<Song>,
        query: String,
        prioritizeRahmaRiad: Boolean = false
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
            val priorityBonus = if (prioritizeRahmaRiad) {
                when {
                    isOfficialRahmaChannel(song) -> 30
                    isRahmaRelatedSong(song) -> 15
                    else -> 0
                }
            } else 0
            computeSearchRelevanceScore(song, normQuery, tokens, prioritizeRahmaRiad) + priorityBonus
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
        val normQuery = cleanComparableText(query)
        val tokens = normQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return reels
        val aliases = resolveEffectiveContentAliases(query)

        return reels.mapNotNull { reel ->
            val normTitle = cleanComparableText(reel.title)
            val normSong = cleanComparableText(reel.songTitle)
            val normDesc = cleanComparableText(reel.caption)
            val normMeta = cleanComparableText("${reel.platformLabel} ${reel.channelHandle} ${reel.tags.joinToString(" ")}")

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

            if (normDesc.isNotBlank()) {
                if (normDesc.contains(normQuery)) {
                    score += 650
                } else {
                    val descHits = tokens.count { normDesc.contains(it) }
                    if (descHits > 0) {
                        score += descHits * 140
                        if (descHits == tokens.size) score += 260
                    }
                }
            }

            if (normMeta.contains(normQuery)) {
                score += 200
            } else {
                val matchedMetaTokens = tokens.count { normMeta.contains(it) }
                score += matchedMetaTokens * 50
            }

            if (aliases.isNotEmpty()) {
                val combined = "$normTitle $normSong $normDesc $normMeta"
                for (alias in aliases) {
                    val normAlias = cleanComparableText(alias)
                    if (normAlias.length < 2) continue
                    val aliasTokens = normAlias.split(Regex("\\s+")).filter { it.length >= 2 }
                    if (combined.contains(normAlias)) {
                        score += 950
                    } else if (aliasTokens.isNotEmpty() && aliasTokens.all { combined.contains(it) }) {
                        score += 720
                    }
                }
            }

            if (score > 0) reel to score else null
        }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    fun localFileEntityToSong(file: LocalFileEntity): Song {
        val cleanTitle = DownloadFolderManager.cleanRecognizedVideoTitle(file.displayName)
        val isRecognizedDownload = file.id.startsWith("dl_local_") ||
            DownloadFolderManager.hasFullVideoSuffix(file.displayName) ||
            DownloadFolderManager.hasFullVideoSuffix(file.folderPath)
        val recognizedChannel = DownloadedVideoRecognizer.sanitizeChannelName(file.publisherName)
        val resBadge = LocalMediaScanner.formatResolutionBadge(file.widthPx, file.heightPx)
        val infoStat = buildList {
            if (isRecognizedDownload) add("تم التحميل")
            if (!resBadge.isNullOrBlank()) add(resBadge)
            if (file.sizeFormatted.isNotBlank()) add(file.sizeFormatted)
        }.joinToString(" • ")
        val fileTs = if (file.dateModified > 0L) file.dateModified else file.addedAt
        val relativeFileDate = formatRelativePublishTime("", timestampMs = fileTs)
        val normalizedLocalPath = file.folderPath.takeIf { it.startsWith("/") } ?: file.uriString
        val thumb = file.thumbnailLocalPath.takeIf { it.isNotBlank() }
            ?.let { path -> com.example.data.local.LocalMediaThumbnailHelper.resolveExistingLocalImageUri(path) ?: path }
            ?: file.uriString
        val resolvedMediaType = LocalMediaScanner.resolveEntityMediaType(file)
        val isShortReel = LocalMediaScanner.isShortOrPortraitLocalFile(file)
        return Song(
            id = "local_${file.id}",
            title = cleanTitle,
            arabicTitle = cleanTitle,
            category = if (isShortReel) SongCategory.REELS else SongCategory.LOCAL_MEDIA,
            durationSeconds = (file.durationMs / 1000L).toInt().coerceAtLeast(0),
            durationFormatted = file.durationFormatted.ifBlank { LocalMediaScanner.formatDuration(file.durationMs) },
            viewsCount = infoStat,
            likesCount = "",
            publishDate = relativeFileDate,
            releaseYear = "",
            composer = recognizedChannel,
            sourcePlatform = recognizedChannel,
            channelId = if (recognizedChannel.isNotBlank()) "channel_$recognizedChannel" else "",
            channelHandle = recognizedChannel,
            mediaType = resolvedMediaType,
            isVideoAvailable = resolvedMediaType == "VIDEO",
            isShort = isShortReel,
            isUserImported = !isRecognizedDownload,
            isFeatured = false,
            externalUrl = file.uriString,
            resolvedStreamUrl = file.uriString,
            localFilePath = normalizedLocalPath,
            thumbnailUrl = thumb,
            thumbnailLocalPath = file.thumbnailLocalPath,
            widthPx = file.widthPx,
            heightPx = file.heightPx
        )
    }

    fun downloadedMediaToSong(
        dl: DownloadedMedia,
        matchingChannelSong: Song? = null,
        matchingLocalFile: LocalFileEntity? = null
    ): Song {
        val cleanTitle = DownloadFolderManager.cleanRecognizedVideoTitle(dl.title)
        val resolvedUri = DownloadFolderManager.toPlayableUriString(dl.localFilePath)
        val bestWidth = dl.widthPx.takeIf { it > 0 }
            ?: (matchingChannelSong?.widthPx ?: 0).takeIf { it > 0 }
            ?: (matchingLocalFile?.widthPx ?: 0)
        val bestHeight = dl.heightPx.takeIf { it > 0 }
            ?: (matchingChannelSong?.heightPx ?: 0).takeIf { it > 0 }
            ?: (matchingLocalFile?.heightPx ?: 0)
        val isShortClip = when {
            dl.downloadType == DownloadType.AUDIO_ONLY -> false
            bestWidth > 0 && bestHeight > bestWidth -> true
            bestWidth > 0 && bestHeight > 0 && bestWidth > bestHeight -> false
            else -> dl.isShort ||
                (matchingChannelSong?.isShort == true) ||
                dl.sourceUrl.contains("/shorts/", ignoreCase = true) ||
                dl.durationFormatted == "ريلز"
        }
        val bestThumbLocal = dl.thumbnailLocalPath.ifBlank { matchingLocalFile?.thumbnailLocalPath.orEmpty() }
            .ifBlank { matchingChannelSong?.thumbnailLocalPath.orEmpty() }
        val bestThumb = bestThumbLocal.takeIf { it.isNotBlank() }
            ?: dl.thumbnailUrl.takeIf { it.isNotBlank() }
            ?: matchingChannelSong?.thumbnailUrl
        val relativeDate = matchingChannelSong?.publishDate?.takeIf { it.isNotBlank() }
            ?: formatRelativePublishTime("", timestampMs = dl.downloadedAt)
        val fallbackDurationSec = DownloadFolderManager.parseDurationToSeconds(dl.durationFormatted)
            .takeIf { it > 0 }
            ?: (matchingLocalFile?.durationMs ?: 0L).div(1000L).toInt().coerceAtLeast(0)
        val recognizedChannel = DownloadedVideoRecognizer.sanitizeChannelName(dl.channelName)
            .ifBlank { DownloadedVideoRecognizer.sanitizeChannelName(matchingChannelSong?.composer) }
            .ifBlank { DownloadedVideoRecognizer.sanitizeChannelName(matchingLocalFile?.publisherName) }
        return if (matchingChannelSong != null) {
            matchingChannelSong.copy(
                id = dl.songId.ifBlank { matchingChannelSong.id },
                title = cleanTitle.ifBlank { matchingChannelSong.title },
                arabicTitle = cleanTitle.ifBlank { matchingChannelSong.arabicTitle },
                composer = recognizedChannel.ifBlank { matchingChannelSong.composer },
                localFilePath = dl.localFilePath.takeIf { !dl.isCloudOnly && it.isNotBlank() },
                resolvedStreamUrl = if (dl.isCloudOnly) null else resolvedUri.ifBlank { matchingChannelSong.resolvedStreamUrl },
                thumbnailUrl = bestThumb,
                thumbnailLocalPath = bestThumbLocal,
                durationFormatted = dl.durationFormatted.ifBlank { matchingChannelSong.durationFormatted },
                durationSeconds = matchingChannelSong.durationSeconds.takeIf { it > 0 } ?: fallbackDurationSec,
                isShort = isShortClip,
                widthPx = bestWidth,
                heightPx = bestHeight,
                mediaType = if (dl.downloadType == DownloadType.AUDIO_ONLY) "AUDIO" else "VIDEO",
                isVideoAvailable = dl.downloadType != DownloadType.AUDIO_ONLY,
                isUserImported = false
            )
        } else {
            Song(
                id = dl.songId.ifBlank { "dl_${dl.id}" },
                title = cleanTitle.ifBlank { "فيديو" },
                arabicTitle = cleanTitle.ifBlank { "فيديو" },
                category = SongCategory.LATEST,
                durationSeconds = fallbackDurationSec,
                durationFormatted = dl.durationFormatted.ifBlank {
                    LocalMediaScanner.formatDuration(matchingLocalFile?.durationMs ?: 0L).ifBlank { "0:00" }
                },
                viewsCount = dl.fileSizeFormatted.ifBlank { "تم التحميل" },
                publishDate = relativeDate,
                releaseYear = "",
                composer = recognizedChannel,
                sourcePlatform = recognizedChannel,
                youtubeVideoId = dl.youtubeVideoId,
                thumbnailUrl = bestThumb,
                thumbnailLocalPath = bestThumbLocal,
                externalUrl = dl.sourceUrl.ifBlank { resolvedUri },
                localFilePath = dl.localFilePath.takeIf { !dl.isCloudOnly && it.isNotBlank() },
                resolvedStreamUrl = if (dl.isCloudOnly) null else resolvedUri.ifBlank { null },
                isShort = isShortClip,
                isUserImported = false,
                mediaType = if (dl.downloadType == DownloadType.AUDIO_ONLY) "AUDIO" else "VIDEO",
                isVideoAvailable = dl.downloadType != DownloadType.AUDIO_ONLY,
                widthPx = bestWidth,
                heightPx = bestHeight
            )
        }
    }

    fun buildOfflineOnlySongs(
        downloads: List<DownloadedMedia>,
        channelSongs: List<Song>,
        localFiles: List<LocalFileEntity>,
        settings: AppSettings,
        includeSearchLocalFallback: Boolean = false
    ): List<Song> {
        val completedVideoDownloads = downloads
            .filter {
                it.status == DownloadStatus.COMPLETED &&
                    it.downloadType == DownloadType.FULL_VIDEO &&
                    it.localFilePath.isNotBlank()
            }
            .sortedByDescending { it.downloadedAt }
            .distinctBy { dl ->
                dl.youtubeVideoId.trim().lowercase().takeIf { it.isNotBlank() }
                    ?: dl.songId.trim().lowercase().takeIf { it.isNotBlank() }
                    ?: dl.id.trim().lowercase()
            }

        val downloadedLocalIds = completedVideoDownloads.mapTo(HashSet()) { "dl_local_${it.id}" }
        val downloadedPaths = completedVideoDownloads.flatMapTo(HashSet()) { dl ->
            val raw = dl.localFilePath.trim()
            val playable = DownloadFolderManager.toPlayableUriString(raw)
            listOf(raw, playable).filter { it.isNotBlank() }
        }

        val downloadedSongs = completedVideoDownloads.map { dl ->
            val matchChannel = channelSongs.firstOrNull {
                it.id == dl.songId ||
                    (dl.youtubeVideoId.isNotBlank() && it.youtubeVideoId == dl.youtubeVideoId)
            }
            val playable = DownloadFolderManager.toPlayableUriString(dl.localFilePath)
            val matchLocal = localFiles.firstOrNull { lf ->
                lf.id == "dl_local_${dl.id}" ||
                    lf.uriString == dl.localFilePath ||
                    (playable.isNotBlank() && lf.uriString == playable) ||
                    lf.folderPath == dl.localFilePath
            }
            downloadedMediaToSong(dl, matchChannel, matchLocal)
        }

        val showLocal = settings.showLocalDeviceFiles && (
            settings.showLocalMediaInHomeFeed ||
                (includeSearchLocalFallback && settings.showLocalMediaInSearch)
            )
        val localSongs = if (showLocal) {
            localFiles.filter { file ->
                LocalMediaScanner.resolveEntityMediaType(file) == "VIDEO" &&
                    file.id !in downloadedLocalIds &&
                    file.uriString !in downloadedPaths &&
                    file.folderPath !in downloadedPaths
            }.map(::localFileEntityToSong)
        } else {
            emptyList()
        }

        return downloadedSongs + localSongs
    }
}
