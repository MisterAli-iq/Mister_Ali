package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.addons.AppAddonId
import com.example.data.RahmaCatalog
import com.example.data.cache.AppCacheManager
import com.example.data.local.LocalMediaScanner
import com.example.data.local.RealMediaThumbnail
import com.example.model.Song
import com.example.ui.theme.LocalCustomTheme
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import com.example.ui.theme.YouTubeBlack
import com.example.ui.theme.YouTubeGold
import com.example.ui.theme.YouTubeRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolves a valid video duration label, automatically extracting and caching the true duration
 * on [Dispatchers.IO] for local/downloaded files whose stored duration was missing or `0:00`/`00:00`.
 */
@Composable
fun rememberResolvedVideoDuration(
    uriString: String?,
    localFilePath: String? = null,
    initialDurationMs: Long = 0L,
    initialFormatted: String = ""
): String? {
    val context = LocalContext.current
    val initialValid = remember(initialDurationMs, initialFormatted, uriString, localFilePath) {
        when {
            initialDurationMs > 0L -> LocalMediaScanner.formatDuration(initialDurationMs)
            LocalMediaScanner.isValidDurationLabel(initialFormatted) -> initialFormatted.trim()
            else -> {
                val cached = LocalMediaScanner.getCachedDurationMs(uriString).takeIf { it > 0L }
                    ?: LocalMediaScanner.getCachedDurationMs(localFilePath).takeIf { it > 0L }
                cached?.let { LocalMediaScanner.formatDuration(it) }
            }
        }
    }
    var resolved by remember(uriString, localFilePath, initialValid) { mutableStateOf(initialValid) }

    LaunchedEffect(uriString, localFilePath, initialValid) {
        if (initialValid != null) {
            resolved = initialValid
            return@LaunchedEffect
        }
        val canProbeLocal = AppCacheManager.isLocalMediaUri(uriString) ||
            AppCacheManager.isLocalMediaUri(localFilePath)
        if (!canProbeLocal) return@LaunchedEffect

        // Wait for fast list scrolling to settle before invoking native MediaMetadataRetriever I/O
        kotlinx.coroutines.delay(260L)
        val extractedMs = LocalMediaScanner.resolveAndCacheLocalDurationMsSuspended(
            context = context,
            uriString = uriString,
            fallbackFilePath = localFilePath
        )
        if (extractedMs > 0L) {
            resolved = LocalMediaScanner.formatDuration(extractedMs)
        }
    }
    return resolved
}

/**
 * Overlay badge rendered inside video thumbnails showing publish age ("قبل ...") directly beside
 * the video duration badge.
 */
@Composable
fun VideoDurationAndAgeBadge(
    durationLabel: String?,
    publishAgeLabel: String?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    durationTestTag: String? = null
) {
    val cleanDuration = durationLabel?.trim()?.takeIf { LocalMediaScanner.isValidDurationLabel(it) }
    val cleanAge = publishAgeLabel?.trim()?.takeIf { it.isNotBlank() }
    if (cleanDuration == null && cleanAge == null) return

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (cleanAge != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xCC000000))
                    .padding(
                        horizontal = if (compact) 4.dp else 6.dp,
                        vertical = if (compact) 1.dp else 2.dp
                    )
                    .testTag("video_publish_age_badge")
            ) {
                Text(
                    text = cleanAge,
                    color = Color(0xFFF2F2F2),
                    fontSize = if (compact) 8.5.sp else 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (cleanDuration != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xDD000000))
                    .padding(
                        horizontal = if (compact) 4.dp else 6.dp,
                        vertical = if (compact) 1.dp else 2.dp
                    )
                    .let { base -> if (durationTestTag != null) base.testTag(durationTestTag) else base }
            ) {
                Text(
                    text = cleanDuration,
                    color = Color.White,
                    fontSize = if (compact) 9.5.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun VideoCard(
    song: Song,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    onSongClick: (Song) -> Unit,
    onFavoriteToggle: (Song) -> Unit,
    isDisliked: Boolean = false,
    onDislike: ((Song) -> Unit)? = null,
    onDownloadClick: (Song) -> Unit,
    onToggleFeatured: (Song) -> Unit = {},
    basimMode: Boolean = false,
    showLinkBadge: Boolean = false,
    onOpenExternalUrl: (String) -> Unit = {},
    onOpenChannel: ((String, String, String) -> Unit)? = null,
    onEditVideo: ((Song) -> Unit)? = null,
    onConvertToMp3: ((Song) -> Unit)? = null,
    customLinkDomains: List<String> = emptyList(),
    isHighlightedLastPlayed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    var showMenu by remember { mutableStateOf(false) }

    val resolvedThumb = RahmaCatalog.resolvedThumbnailUrl(song)
    val resolvedAvatar = RahmaCatalog.resolvedAvatarUrl(song)
    val resolvedLink = song.externalUrl?.takeIf { it.isNotBlank() }
        ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else null

    val highlightShape = RoundedCornerShape(14.dp)
    val highlightModifier = if (isHighlightedLastPlayed) {
        Modifier
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clip(highlightShape)
            .border(1.6.dp, customTheme.artistAccent.copy(alpha = 0.82f), highlightShape)
            .background(customTheme.artistAccent.copy(alpha = 0.05f))
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(highlightModifier)
            .clickable { onSongClick(song) }
            .padding(bottom = if (isHighlightedLastPlayed) 10.dp else 16.dp)
            .testTag("video_card_${song.id}")
    ) {
        // Thumbnail Box (16:9 ratio)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color(0xFF1E1E1E))
        ) {
            val startColor = Color(song.gradientStartHex)
            val endColor = Color(song.gradientEndHex)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(startColor, endColor, YouTubeBlack)
                        )
                    )
            ) {
                RealMediaThumbnail(
                    uriString = resolvedThumb ?: song.externalUrl,
                    localFilePath = song.localFilePath,
                    thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                    youtubeVideoId = song.youtubeVideoId,
                    mediaType = song.mediaType,
                    contentDescription = song.arabicTitle,
                    targetWidthDp = 360,
                    targetHeightDp = 202,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xCC0F0F0F))
                            )
                        )
                )

                // Center play icon indicator
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x99000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "تشغيل",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Badges: New release / Featured / Downloaded
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (song.isCountdownPremierePending) {
                        PremiereCardBadge(
                            premiereStartTimeMs = song.premiereStartTimeMs,
                            compact = false
                        )
                    } else if (song.isNewRelease) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(YouTubeRed)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "جديد",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (song.isFeatured && !basimMode) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xDD2E2000))
                                .border(0.8.dp, YouTubeGold, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "مميزة ⭐",
                                color = YouTubeGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (isDownloaded) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF2E7D32))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "محمّل ✓",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Publish Age + Duration Badge
                val cardResolvedDuration = rememberResolvedVideoDuration(
                    uriString = song.resolvedStreamUrl ?: song.externalUrl,
                    localFilePath = song.localFilePath,
                    initialDurationMs = song.durationSeconds.toLong() * 1000L,
                    initialFormatted = song.durationFormatted
                )
                val cardPublishAge = remember(song.publishDate, song.releaseYear) {
                    RahmaCatalog.formatRelativePublishTime(
                        rawDate = song.publishDate,
                        fallbackYear = song.releaseYear
                    )
                }
                if (!song.isCountdownPremierePending) {
                    VideoDurationAndAgeBadge(
                        durationLabel = cardResolvedDuration,
                        publishAgeLabel = cardPublishAge,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    )
                }
            }
        }

        // Details Row (YouTube style: Publisher Photo + Title + Publisher Name + Clickable Link)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            val channelDisplay = RahmaCatalog.displayChannelName(song)
            val isLocalMedia = RahmaCatalog.isLocalMediaSong(song)
            val channelTarget = song.channelId.ifBlank { song.channelHandle }.ifBlank { channelDisplay }
            val canOpenPublisher = onOpenChannel != null &&
                (channelTarget.isNotBlank() || song.youtubeVideoId.isNotBlank())
            val avatarModifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .border(1.dp, YouTubeRed.copy(alpha = 0.5f), CircleShape)
            if (isLocalMedia) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = canOpenPublisher) {
                            onOpenChannel?.invoke(channelTarget, channelDisplay, song.youtubeVideoId)
                        }
                        .testTag("video_publisher_avatar_${song.id}")
                ) {
                    RealMediaThumbnail(
                        uriString = resolvedThumb ?: song.externalUrl,
                        localFilePath = song.localFilePath,
                        thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                        youtubeVideoId = "",
                        mediaType = song.mediaType,
                        contentDescription = channelDisplay,
                        targetWidthDp = 44,
                        targetHeightDp = 44,
                        modifier = avatarModifier.testTag("local_publisher_avatar_${song.id}")
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = canOpenPublisher) {
                            onOpenChannel?.invoke(channelTarget, channelDisplay, song.youtubeVideoId)
                        }
                        .testTag("video_publisher_avatar_${song.id}")
                ) {
                    PublisherAvatar(
                        avatarUrl = resolvedAvatar,
                        channelName = channelDisplay,
                        size = 38.dp,
                        borderColor = YouTubeRed.copy(alpha = 0.5f),
                        borderWidth = 1.dp
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.arabicTitle,
                    color = customTheme.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )

                Spacer(modifier = Modifier.height(3.dp))

                val isOfficial = RahmaCatalog.isOfficialRahmaChannel(song)
                val subtitleText = RahmaCatalog.formatVideoSubtitle(song, customLinkDomains)
                val accentBlue = if (customTheme.isDark) SkyBlueLight else SkyBlue
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = canOpenPublisher) {
                            onOpenChannel?.invoke(channelTarget, channelDisplay, song.youtubeVideoId)
                        }
                        .padding(top = 2.dp, bottom = 2.dp, end = 4.dp)
                        .testTag("video_publisher_${song.id}")
                ) {
                    if (isOfficial) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "القناة الرسمية",
                            tint = accentBlue,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = subtitleText,
                        color = if (isOfficial) accentBlue else customTheme.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (isOfficial) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("video_subtitle_${song.id}")
                    )
                }

                // Search Result / Direct Link Badge opening in Chrome / Default Browser
                if (showLinkBadge && !resolvedLink.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(customTheme.surfaceVariant)
                            .border(0.6.dp, YouTubeGold.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .clickable { onOpenExternalUrl(resolvedLink) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("video_card_link_badge_${song.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Link,
                            contentDescription = "فتح الرابط في المتصفح",
                            tint = YouTubeGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = resolvedLink,
                            color = Color(0xFF64B5F6),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Chrome",
                            tint = Color(0xFF64B5F6),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            // Quick Favorite + Broken Heart Dislike + More Options (3 Dots)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onFavoriteToggle(song) },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("video_favorite_button_${song.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "المفضلة",
                        tint = if (isFavorite) YouTubeRed else customTheme.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (onDislike != null) {
                    IconButton(
                        onClick = { onDislike(song) },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isDisliked) YouTubeRed.copy(alpha = 0.14f) else Color.Transparent)
                            .testTag("video_dislike_button_${song.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HeartBroken,
                            contentDescription = if (isDisliked) "إزالة عدم الإعجاب" else "لا يعجبني",
                            tint = if (isDisliked) YouTubeRed else customTheme.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("video_options_${song.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "خيارات إضافية",
                            tint = customTheme.textSecondary
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(customTheme.surface)
                    ) {
                        if (!basimMode) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (song.isFeatured) "إزالة من المميزة" else "تثبيت في المميزة ⭐",
                                        color = customTheme.textPrimary
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (song.isFeatured) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = null,
                                        tint = YouTubeGold
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onToggleFeatured(song)
                                }
                            )
                        }

                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (isFavorite) "إزالة من المفضلة" else "إضافة للمفضلة",
                                    color = customTheme.textPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (isFavorite) YouTubeRed else customTheme.textSecondary
                                )
                            },
                            onClick = {
                                showMenu = false
                                onFavoriteToggle(song)
                            }
                        )

                        if (onDislike != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isDisliked) "إزالة عدم الإعجاب 💔" else "لا يعجبني (تقليل المشابه) 💔",
                                        color = customTheme.textPrimary
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.HeartBroken,
                                        contentDescription = null,
                                        tint = if (isDisliked) YouTubeRed else customTheme.textSecondary
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onDislike(song)
                                }
                            )
                        }

                        val isVideoItem = !song.mediaType.equals("AUDIO", ignoreCase = true)

                        if (isVideoItem && onEditVideo != null && !AppAddonId.PRO_MONTAGE_STUDIO.isComingSoon) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "تعديل وتصميم الفيديو",
                                        color = AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.MovieCreation,
                                        contentDescription = null,
                                        tint = AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onEditVideo(song)
                                },
                                modifier = Modifier.testTag("video_option_edit_${song.id}")
                            )
                        }

                        if (onConvertToMp3 != null && !AppAddonId.AUDIO_STUDIO.isComingSoon) {
                            DropdownMenuItem(
                                text = { Text("تحويل إلى MP3", color = customTheme.textPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.AudioFile,
                                        contentDescription = null,
                                        tint = AppAddonId.PRO_MONTAGE_STUDIO.accentEndColor
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onConvertToMp3(song)
                                },
                                modifier = Modifier.testTag("video_option_mp3_${song.id}")
                            )
                        }

                        DropdownMenuItem(
                            text = { Text("تحميل بدون إنترنت", color = customTheme.textPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = null,
                                    tint = customTheme.textSecondary
                                )
                            },
                            onClick = {
                                showMenu = false
                                onDownloadClick(song)
                            }
                        )

                        if (canOpenPublisher) {
                            DropdownMenuItem(
                                text = { Text("عرض قناة الناشر", color = customTheme.textPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.VideoLibrary,
                                        contentDescription = null,
                                        tint = customTheme.artistAccent
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onOpenChannel?.invoke(channelTarget, channelDisplay, song.youtubeVideoId)
                                }
                            )
                        }

                        if (!resolvedLink.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text("فتح الرابط في Chrome", color = SkyBlue) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = SkyBlue
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onOpenExternalUrl(resolvedLink)
                                }
                            )
                        }

                        DropdownMenuItem(
                            text = { Text("مشاركة عبر وسائل التواصل", color = customTheme.textPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = customTheme.textSecondary
                                )
                            },
                            onClick = {
                                showMenu = false
                                ShareHelper.shareSong(context, song)
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GridVideoCard(
    song: Song,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    onSongClick: (Song) -> Unit,
    onFavoriteToggle: (Song) -> Unit,
    isDisliked: Boolean = false,
    onDislike: ((Song) -> Unit)? = null,
    onDownloadClick: (Song) -> Unit = {},
    onToggleFeatured: (Song) -> Unit = {},
    basimMode: Boolean = false,
    showLinkBadge: Boolean = false,
    onOpenExternalUrl: (String) -> Unit = {},
    onOpenChannel: ((String, String, String) -> Unit)? = null,
    onEditVideo: ((Song) -> Unit)? = null,
    onConvertToMp3: ((Song) -> Unit)? = null,
    customLinkDomains: List<String> = emptyList(),
    isHighlightedLastPlayed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val customTheme = LocalCustomTheme.current
    val resolvedThumb = RahmaCatalog.resolvedThumbnailUrl(song)
    val resolvedAvatar = RahmaCatalog.resolvedAvatarUrl(song)
    val resolvedLink = song.externalUrl?.takeIf { it.isNotBlank() }
        ?: if (song.youtubeVideoId.isNotBlank()) "https://www.youtube.com/watch?v=${song.youtubeVideoId}" else null
    val channelDisplay = RahmaCatalog.displayChannelName(song)
    val isOfficial = RahmaCatalog.isOfficialRahmaChannel(song)
    var showMenu by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = { onSongClick(song) },
                    onLongClick = { showMenu = true }
                )
                .testTag("grid_video_card_${song.id}"),
            colors = CardDefaults.cardColors(containerColor = customTheme.surface),
            shape = RoundedCornerShape(12.dp),
            border = if (isHighlightedLastPlayed) {
                androidx.compose.foundation.BorderStroke(1.8.dp, customTheme.artistAccent.copy(alpha = 0.85f))
            } else {
                androidx.compose.foundation.BorderStroke(0.6.dp, customTheme.border)
            }
        ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF1A1A1A))
            ) {
                RealMediaThumbnail(
                    uriString = resolvedThumb ?: song.externalUrl,
                    localFilePath = song.localFilePath,
                    thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                    youtubeVideoId = song.youtubeVideoId,
                    mediaType = song.mediaType,
                    contentDescription = song.arabicTitle,
                    targetWidthDp = 220,
                    targetHeightDp = 124,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0x88000000))
                            )
                        )
                )

                // Play indicator
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x99000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "تشغيل",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Publish Age + Duration badge
                val gridResolvedDuration = rememberResolvedVideoDuration(
                    uriString = song.resolvedStreamUrl ?: song.externalUrl,
                    localFilePath = song.localFilePath,
                    initialDurationMs = song.durationSeconds.toLong() * 1000L,
                    initialFormatted = song.durationFormatted
                )
                val gridPublishAge = remember(song.publishDate, song.releaseYear) {
                    RahmaCatalog.formatRelativePublishTime(
                        rawDate = song.publishDate,
                        fallbackYear = song.releaseYear
                    )
                }
                if (song.isCountdownPremierePending) {
                    PremiereCardBadge(
                        premiereStartTimeMs = song.premiereStartTimeMs,
                        compact = true,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    )
                } else {
                    VideoDurationAndAgeBadge(
                        durationLabel = gridResolvedDuration,
                        publishAgeLabel = gridPublishAge,
                        compact = true,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                    )
                }

                if (isDownloaded) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF2E7D32))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "محمّل",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("grid_options_${song.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0x99000000)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "خيارات إضافية",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = song.arabicTitle,
                    color = customTheme.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val gridChannelTarget = song.channelId.ifBlank { song.channelHandle }.ifBlank { channelDisplay }
                    val gridCanOpenChannel = onOpenChannel != null &&
                        (gridChannelTarget.isNotBlank() || song.youtubeVideoId.isNotBlank())
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = gridCanOpenChannel) {
                                onOpenChannel?.invoke(gridChannelTarget, channelDisplay, song.youtubeVideoId)
                            }
                            .padding(vertical = 2.dp)
                            .testTag("grid_publisher_${song.id}")
                    ) {
                        if (RahmaCatalog.isLocalMediaSong(song)) {
                            RealMediaThumbnail(
                                uriString = resolvedThumb ?: song.externalUrl,
                                localFilePath = song.localFilePath,
                                thumbnailLocalPath = song.thumbnailLocalPath.takeIf { it.isNotBlank() },
                                youtubeVideoId = "",
                                mediaType = song.mediaType,
                                contentDescription = channelDisplay,
                                targetWidthDp = 28,
                                targetHeightDp = 28,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .testTag("local_grid_publisher_avatar_${song.id}")
                            )
                        } else {
                            PublisherAvatar(
                                avatarUrl = resolvedAvatar,
                                channelName = channelDisplay,
                                size = 20.dp
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        if (isOfficial) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = Color(0xFF64B5F6),
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                        }
                        val gridRelativeDate = remember(song.publishDate, song.releaseYear) {
                            RahmaCatalog.formatRelativePublishTime(
                                rawDate = song.publishDate,
                                fallbackYear = song.releaseYear
                            )
                        }
                        val gridPublisherLine = listOfNotNull(
                            channelDisplay.takeIf { it.isNotBlank() },
                            gridRelativeDate.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        Text(
                            text = gridPublisherLine,
                            color = if (isOfficial) (if (customTheme.isDark) SkyBlueLight else SkyBlue) else customTheme.textSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onFavoriteToggle(song) },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("grid_favorite_button_${song.id}")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "المفضلة",
                                tint = if (isFavorite) YouTubeRed else customTheme.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (onDislike != null) {
                            IconButton(
                                onClick = { onDislike(song) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (isDisliked) YouTubeRed.copy(alpha = 0.14f) else Color.Transparent)
                                    .testTag("grid_dislike_button_${song.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.HeartBroken,
                                    contentDescription = if (isDisliked) "إزالة عدم الإعجاب" else "لا يعجبني",
                                    tint = if (isDisliked) YouTubeRed else customTheme.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                if (showLinkBadge && !resolvedLink.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(customTheme.surfaceVariant)
                            .clickable { onOpenExternalUrl(resolvedLink) }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "فتح الرابط",
                            tint = Color(0xFF64B5F6),
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = resolvedLink,
                            color = Color(0xFF64B5F6),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            modifier = Modifier
                .background(customTheme.surface)
                .testTag("grid_video_options_menu_${song.id}")
        ) {
            if (!basimMode) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (song.isFeatured) "إزالة من المفضلة المميزة" else "إضافة للمفضلة المميزة ⭐",
                            color = customTheme.textPrimary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (song.isFeatured) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = null,
                            tint = YouTubeGold
                        )
                    },
                    onClick = {
                        showMenu = false
                        onToggleFeatured(song)
                    },
                    modifier = Modifier.testTag("grid_option_featured_${song.id}")
                )
            }

            DropdownMenuItem(
                text = {
                    Text(
                        text = if (isFavorite) "إزالة من المفضلة" else "إضافة إلى المفضلة",
                        color = customTheme.textPrimary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = if (isFavorite) YouTubeRed else customTheme.textSecondary
                    )
                },
                onClick = {
                    showMenu = false
                    onFavoriteToggle(song)
                },
                modifier = Modifier.testTag("grid_option_favorite_${song.id}")
            )

            if (onDislike != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isDisliked) "إزالة علامة لا يعجبني" else "لا يعجبني 💔",
                            color = if (isDisliked) YouTubeRed else customTheme.textPrimary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.HeartBroken,
                            contentDescription = null,
                            tint = if (isDisliked) YouTubeRed else customTheme.textSecondary
                        )
                    },
                    onClick = {
                        showMenu = false
                        onDislike(song)
                    },
                    modifier = Modifier.testTag("grid_option_dislike_${song.id}")
                )
            }

            val isVideoItemGrid = !song.mediaType.equals("AUDIO", ignoreCase = true)

            if (isVideoItemGrid && onEditVideo != null && !AppAddonId.PRO_MONTAGE_STUDIO.isComingSoon) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "تعديل وتصميم الفيديو",
                            color = AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.MovieCreation,
                            contentDescription = null,
                            tint = AppAddonId.PRO_MONTAGE_STUDIO.accentStartColor
                        )
                    },
                    onClick = {
                        showMenu = false
                        onEditVideo(song)
                    },
                    modifier = Modifier.testTag("grid_option_edit_${song.id}")
                )
            }

            if (onConvertToMp3 != null && !AppAddonId.AUDIO_STUDIO.isComingSoon) {
                DropdownMenuItem(
                    text = { Text("تحويل إلى MP3", color = customTheme.textPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AudioFile,
                            contentDescription = null,
                            tint = AppAddonId.PRO_MONTAGE_STUDIO.accentEndColor
                        )
                    },
                    onClick = {
                        showMenu = false
                        onConvertToMp3(song)
                    },
                    modifier = Modifier.testTag("grid_option_mp3_${song.id}")
                )
            }

            DropdownMenuItem(
                text = { Text("تنزيل المقطع", color = customTheme.textPrimary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        tint = customTheme.artistAccent
                    )
                },
                onClick = {
                    showMenu = false
                    onDownloadClick(song)
                },
                modifier = Modifier.testTag("grid_option_download_${song.id}")
            )

            val menuChannelTarget = song.channelId.ifBlank { song.channelHandle }.ifBlank { channelDisplay }
            if (onOpenChannel != null && (menuChannelTarget.isNotBlank() || song.youtubeVideoId.isNotBlank())) {
                DropdownMenuItem(
                    text = { Text("الانتقال إلى قناة الناشر", color = customTheme.textPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.VideoLibrary,
                            contentDescription = null,
                            tint = customTheme.artistAccent
                        )
                    },
                    onClick = {
                        showMenu = false
                        onOpenChannel(menuChannelTarget, channelDisplay, song.youtubeVideoId)
                    },
                    modifier = Modifier.testTag("grid_option_channel_${song.id}")
                )
            }

            if (resolvedLink != null) {
                DropdownMenuItem(
                    text = { Text("مشاهدة عبر الرابط الأصلي", color = customTheme.textPrimary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = customTheme.artistAccent
                        )
                    },
                    onClick = {
                        showMenu = false
                        onOpenExternalUrl(resolvedLink)
                    },
                    modifier = Modifier.testTag("grid_option_external_${song.id}")
                )
            }

            DropdownMenuItem(
                text = { Text("مشاركة عبر وسائل التواصل", color = customTheme.textPrimary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        tint = customTheme.textSecondary
                    )
                },
                onClick = {
                    showMenu = false
                    ShareHelper.shareSong(context, song)
                },
                modifier = Modifier.testTag("grid_option_share_${song.id}")
            )
        }
    }
}
