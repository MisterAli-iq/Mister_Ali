package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Recommend
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RahmaCatalog
import com.example.model.Song
import com.example.ui.theme.CustomThemePalette
import kotlin.math.abs

enum class PlayerSuggestionFilter(
    val key: String,
    val labelArabic: String,
    val testTag: String,
    val icon: ImageVector
) {
    ALL(
        key = "all",
        labelArabic = "الكل",
        testTag = "player_filter_chip_all",
        icon = Icons.Default.Explore
    ),
    SAME_CHANNEL(
        key = "same_channel",
        labelArabic = "من نفس القناة",
        testTag = "player_filter_chip_same_channel",
        icon = Icons.Default.AccountCircle
    ),
    SIMILAR(
        key = "similar",
        labelArabic = "مشابهة",
        testTag = "player_filter_chip_similar",
        icon = Icons.Default.AutoAwesome
    ),
    FOR_YOU(
        key = "for_you",
        labelArabic = "اقتراحاتك",
        testTag = "player_filter_chip_for_you",
        icon = Icons.Default.Recommend
    ),
    DOWNLOADED(
        key = "downloaded",
        labelArabic = "المحتوى المنزّل",
        testTag = "player_filter_chip_downloaded",
        icon = Icons.Default.DownloadDone
    );

    companion object {
        fun fromKey(raw: String?): PlayerSuggestionFilter {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.key.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: ALL
        }
    }
}

private val SUGGESTION_STOP_WORDS = setOf(
    "في", "من", "على", "الى", "إلى", "عن", "مع", "هذا", "هذه", "التي", "الذي",
    "كان", "كانت", "بعد", "قبل", "عند", "تحت", "فوق", "حول", "كل", "ما", "لا",
    "لم", "لن", "او", "أو", "ثم", "يا", "ان", "إن", "video", "official", "audio",
    "music", "clip", "full", "new", "the", "and", "for", "with", "from", "hd", "4k", "shorts"
)

internal fun normalizeArabicTextForSuggestions(raw: String): String {
    if (raw.isBlank()) return ""
    val sb = StringBuilder(raw.length)
    for (ch in raw.lowercase()) {
        when (ch) {
            in '\u064B'..'\u065F', '\u0670', '\u0640' -> Unit // strip tashkeel & tatweel
            'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
            'ة' -> sb.append('ه')
            'ى' -> sb.append('ي')
            'ؤ' -> sb.append('و')
            'ئ' -> sb.append('ي')
            else -> {
                if (ch.isLetterOrDigit() || ch == ' ') {
                    sb.append(ch)
                } else {
                    sb.append(' ')
                }
            }
        }
    }
    return sb.toString().replace(Regex("\\s+"), " ").trim()
}

internal fun extractSuggestionKeywords(song: Song): Set<String> {
    val combined = "${song.arabicTitle} ${song.title} ${song.album}"
    val normalized = normalizeArabicTextForSuggestions(combined)
    if (normalized.isBlank()) return emptySet()
    return normalized.split(' ')
        .asSequence()
        .map { it.trim() }
        .filter { it.length >= 2 && it !in SUGGESTION_STOP_WORDS }
        .toSet()
}

internal fun extractChannelMatchKeys(song: Song): Set<String> {
    val keys = LinkedHashSet<String>(6)
    val channelId = song.channelId.trim().lowercase()
    if (channelId.isNotBlank()) {
        keys.add("id:$channelId")
    }
    val handle = song.channelHandle.trim().lowercase().removePrefix("@")
    if (handle.isNotBlank()) {
        keys.add("handle:$handle")
    }
    val displayName = normalizeArabicTextForSuggestions(RahmaCatalog.displayChannelName(song))
    if (displayName.length >= 2) {
        keys.add("name:$displayName")
    }
    val composer = normalizeArabicTextForSuggestions(song.composer)
    if (composer.length >= 2) {
        keys.add("name:$composer")
    }
    return keys
}

private fun canonicalSuggestionKey(song: Song): String {
    val ytId = song.youtubeVideoId.trim().lowercase()
    if (ytId.isNotBlank()) return "yt:$ytId"
    val localPath = song.localFilePath?.trim()?.lowercase().orEmpty()
    if (localPath.isNotBlank()) return "local:$localPath"
    return "id:${song.id.trim().lowercase()}"
}

private fun isSameSong(candidate: Song, currentSong: Song): Boolean {
    if (candidate.id == currentSong.id) return true
    val curYt = currentSong.youtubeVideoId.trim()
    if (curYt.isNotBlank() && candidate.youtubeVideoId.trim().equals(curYt, ignoreCase = true)) {
        return true
    }
    val curLocal = currentSong.localFilePath?.trim().orEmpty()
    if (curLocal.isNotBlank() && candidate.localFilePath?.trim().equals(curLocal, ignoreCase = true)) {
        return true
    }
    return false
}

private fun isDislikedSong(song: Song, dislikedIds: Set<String>): Boolean {
    if (dislikedIds.isEmpty()) return false
    if (song.id in dislikedIds) return true
    val yt = song.youtubeVideoId.trim()
    return yt.isNotBlank() && yt in dislikedIds
}

fun filterPlayerSuggestions(
    filter: PlayerSuggestionFilter,
    currentSong: Song,
    baseUpNextSongs: List<Song>,
    allCatalogSongs: List<Song> = emptyList(),
    sameChannelExtraSongs: List<Song> = emptyList(),
    downloadedSongs: List<Song> = emptyList(),
    favoriteIds: Set<String> = emptySet(),
    likedIds: Set<String> = emptySet(),
    dislikedIds: Set<String> = emptySet(),
    subscribedChannelKeys: Set<String> = emptySet(),
    recentPlayedChannelKeys: Set<String> = emptySet(),
    recentPlayedSongIds: Set<String> = emptySet(),
    basimMode: Boolean = false
): List<Song> {
    fun applyBasim(list: List<Song>): List<Song> =
        if (basimMode) RahmaCatalog.filterForBasimMode(list) else list

    val baseRotated = run {
        val scoped = applyBasim(baseUpNextSongs)
        val currentIdx = scoped.indexOfFirst { it.id == currentSong.id }
        val ordered = if (currentIdx >= 0) {
            scoped.drop(currentIdx + 1) + scoped.take(currentIdx)
        } else {
            scoped
        }
        ordered
            .filterNot { isSameSong(it, currentSong) || isDislikedSong(it, dislikedIds) }
            .distinctBy(::canonicalSuggestionKey)
    }

    if (filter == PlayerSuggestionFilter.ALL) {
        return baseRotated
    }

    if (filter == PlayerSuggestionFilter.DOWNLOADED) {
        return applyBasim(downloadedSongs)
            .filterNot { isSameSong(it, currentSong) }
            .distinctBy(::canonicalSuggestionKey)
    }

    val combinedPool = buildList {
        if (filter == PlayerSuggestionFilter.SAME_CHANNEL) {
            addAll(applyBasim(sameChannelExtraSongs))
        }
        addAll(baseRotated)
        addAll(applyBasim(allCatalogSongs))
    }
        .filterNot { isSameSong(it, currentSong) || isDislikedSong(it, dislikedIds) }
        .distinctBy(::canonicalSuggestionKey)

    return when (filter) {
        PlayerSuggestionFilter.SAME_CHANNEL -> {
            val currentKeys = extractChannelMatchKeys(currentSong)
            if (currentKeys.isEmpty()) {
                emptyList()
            } else {
                combinedPool.filter { candidate ->
                    val candidateKeys = extractChannelMatchKeys(candidate)
                    candidateKeys.any { it in currentKeys }
                }
            }
        }

        PlayerSuggestionFilter.SIMILAR -> {
            val currentKeywords = extractSuggestionKeywords(currentSong)
            val currentChannelKeys = extractChannelMatchKeys(currentSong)
            val scored = combinedPool.mapIndexed { idx, candidate ->
                var score = 0
                val candidateKeywords = extractSuggestionKeywords(candidate)
                val sharedTokens = if (currentKeywords.isNotEmpty() && candidateKeywords.isNotEmpty()) {
                    currentKeywords.count { it in candidateKeywords }
                } else {
                    0
                }
                score += (sharedTokens.coerceAtMost(5) * 4)
                if (candidate.category == currentSong.category) {
                    score += 3
                }
                if (candidate.isShort == currentSong.isShort && candidate.mediaType == currentSong.mediaType) {
                    score += 2
                }
                val candidateChannelKeys = extractChannelMatchKeys(candidate)
                if (candidateChannelKeys.any { it in currentChannelKeys }) {
                    score += 2
                }
                if (currentSong.durationSeconds > 0 && candidate.durationSeconds > 0) {
                    val diff = abs(candidate.durationSeconds - currentSong.durationSeconds)
                    if (diff <= (currentSong.durationSeconds * 0.35).toInt().coerceAtLeast(45)) {
                        score += 1
                    }
                }
                Triple(candidate, score, idx)
            }
            val strongMatches = scored.filter { it.second >= 3 }
            val effective = if (strongMatches.size >= 2) strongMatches else scored.filter { it.second > 0 }
            effective
                .sortedWith(compareByDescending<Triple<Song, Int, Int>> { it.second }.thenBy { it.third })
                .map { it.first }
        }

        PlayerSuggestionFilter.FOR_YOU -> {
            val normalizedSubscribed = subscribedChannelKeys
                .map { normalizeArabicTextForSuggestions(it.removePrefix("@")) }
                .filter { it.isNotBlank() }
                .toSet()
            val rawSubscribedIds = subscribedChannelKeys
                .map { it.trim().lowercase().removePrefix("@") }
                .filter { it.isNotBlank() }
                .toSet()
            val normalizedRecentChannels = recentPlayedChannelKeys
                .map { normalizeArabicTextForSuggestions(it) }
                .filter { it.isNotBlank() }
                .toSet()
            val likedOrFavChannelKeys = combinedPool
                .filter { it.id in favoriteIds || it.id in likedIds || (it.youtubeVideoId.isNotBlank() && it.youtubeVideoId in likedIds) }
                .flatMap { extractChannelMatchKeys(it) }
                .toSet()

            combinedPool.mapIndexed { idx, candidate ->
                var score = 0
                val candChannelId = candidate.channelId.trim().lowercase()
                val candHandle = candidate.channelHandle.trim().lowercase().removePrefix("@")
                val candNameNorm = normalizeArabicTextForSuggestions(RahmaCatalog.displayChannelName(candidate))
                val candKeys = extractChannelMatchKeys(candidate)

                if ((candChannelId.isNotBlank() && candChannelId in rawSubscribedIds) ||
                    (candHandle.isNotBlank() && candHandle in rawSubscribedIds) ||
                    (candNameNorm.isNotBlank() && candNameNorm in normalizedSubscribed)
                ) {
                    score += 6
                }
                if (likedOrFavChannelKeys.isNotEmpty() && candKeys.any { it in likedOrFavChannelKeys }) {
                    score += 5
                }
                if (candNameNorm.isNotBlank() && candNameNorm in normalizedRecentChannels) {
                    score += 4
                }
                if (candidate.id in favoriteIds || candidate.id in likedIds ||
                    (candidate.youtubeVideoId.isNotBlank() && candidate.youtubeVideoId in likedIds)
                ) {
                    score += 3
                }
                if (candidate.isFeatured) score += 2
                if (candidate.isNewRelease) score += 2
                if (candidate.id !in recentPlayedSongIds) score += 2
                Triple(candidate, score, idx)
            }
                .sortedWith(compareByDescending<Triple<Song, Int, Int>> { it.second }.thenBy { it.third })
                .map { it.first }
        }

        PlayerSuggestionFilter.ALL,
        PlayerSuggestionFilter.DOWNLOADED -> baseRotated
    }
}

@Composable
fun PlayerSuggestionsFilterBar(
    selectedFilter: PlayerSuggestionFilter,
    onSelectFilter: (PlayerSuggestionFilter) -> Unit,
    downloadedCount: Int,
    customTheme: CustomThemePalette,
    currentChannelName: String = "",
    modifier: Modifier = Modifier
) {
    val cleanChannelName = remember(currentChannelName) { currentChannelName.trim() }
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("player_suggestions_filter_bar"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(
            items = PlayerSuggestionFilter.entries,
            key = { it.key }
        ) { filter ->
            val isSelected = filter == selectedFilter
            val chipBg by animateColorAsState(
                targetValue = if (isSelected) {
                    customTheme.textPrimary
                } else {
                    customTheme.surfaceVariant
                },
                animationSpec = tween(durationMillis = 160),
                label = "player_filter_chip_bg"
            )
            val chipContent by animateColorAsState(
                targetValue = if (isSelected) {
                    customTheme.background
                } else {
                    customTheme.textPrimary
                },
                animationSpec = tween(durationMillis = 160),
                label = "player_filter_chip_content"
            )
            val borderColor = if (isSelected) {
                Color.Transparent
            } else {
                customTheme.border.copy(alpha = 0.7f)
            }
            val labelText = when {
                filter == PlayerSuggestionFilter.SAME_CHANNEL && cleanChannelName.isNotBlank() ->
                    "من $cleanChannelName"
                filter == PlayerSuggestionFilter.DOWNLOADED && downloadedCount > 0 ->
                    "${filter.labelArabic} ($downloadedCount)"
                else -> filter.labelArabic
            }
            val interactionSource = remember { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { selected = isSelected }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true, color = customTheme.artistAccent),
                        role = Role.Tab,
                        onClick = { onSelectFilter(filter) }
                    )
                    .testTag(filter.testTag),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 210.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(chipBg)
                        .border(
                            width = if (isSelected) 0.dp else 1.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = filter.icon,
                        contentDescription = null,
                        tint = if (isSelected) chipContent else customTheme.artistAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = labelText,
                        color = chipContent,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun PlayerSuggestionsEmptyState(
    selectedFilter: PlayerSuggestionFilter,
    isLoading: Boolean,
    channelName: String,
    customTheme: CustomThemePalette,
    onResetToAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("player_suggestions_empty_state"),
        shape = RoundedCornerShape(16.dp),
        color = customTheme.surface,
        border = BorderStroke(1.dp, customTheme.border.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = customTheme.artistAccent,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "جارٍ جلب مقاطع القناة...",
                    color = customTheme.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            } else {
                Icon(
                    imageVector = selectedFilter.icon,
                    contentDescription = selectedFilter.labelArabic,
                    tint = customTheme.artistAccent,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                val headline = when (selectedFilter) {
                    PlayerSuggestionFilter.SAME_CHANNEL ->
                        if (channelName.isNotBlank()) "لا توجد مقاطع أخرى حالياً من «$channelName»"
                        else "لا توجد مقاطع أخرى متوفرة من نفس القناة حالياً"
                    PlayerSuggestionFilter.SIMILAR ->
                        "لم نعثر على مقاطع مشابهة لهذا المحتوى حالياً"
                    PlayerSuggestionFilter.FOR_YOU ->
                        "شاهد أو أعجب ببعض المقاطع لنخصص لك اقتراحاتك هنا"
                    PlayerSuggestionFilter.DOWNLOADED ->
                        "لا يوجد محتوى منزّل حالياً على جهازك"
                    PlayerSuggestionFilter.ALL ->
                        "لا توجد اقتراحات إضافية حالياً"
                }
                Text(
                    text = headline,
                    color = customTheme.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                if (selectedFilter != PlayerSuggestionFilter.ALL) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onResetToAll,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, customTheme.artistAccent.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("player_suggestions_reset_filter_button")
                    ) {
                        Text(
                            text = "عرض جميع الاقتراحات",
                            color = customTheme.artistAccent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
