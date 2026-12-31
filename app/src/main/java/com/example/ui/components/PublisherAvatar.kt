package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlin.math.abs

private val AvatarPalettes = listOf(
    Color(0xFFB71C1C) to Color(0xFFE53935),
    Color(0xFF0D47A1) to Color(0xFF1E88E5),
    Color(0xFF1B5E20) to Color(0xFF43A047),
    Color(0xFF4A148C) to Color(0xFF8E24AA),
    Color(0xFF004D40) to Color(0xFF00897B),
    Color(0xFFBF360C) to Color(0xFFF4511E),
    Color(0xFF37474F) to Color(0xFF546E7A)
)

@Composable
fun PublisherAvatar(
    avatarUrl: String?,
    channelName: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    borderColor: Color = Color(0x33FFFFFF),
    borderWidth: Dp = 1.dp
) {
    val validUrl = avatarUrl?.trim()?.takeIf {
        it.startsWith("http://", ignoreCase = true) ||
            it.startsWith("https://", ignoreCase = true)
    }

    val shapeModifier = modifier
        .size(size)
        .clip(CircleShape)
        .border(borderWidth, borderColor, CircleShape)

    Box(modifier = shapeModifier) {
        var isImageLoaded by remember(validUrl) { mutableStateOf(false) }
        if (!isImageLoaded) {
            MonogramAvatarFallback(
                channelName = channelName,
                size = size,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (validUrl != null) {
            val avatarPx = size.value.toInt().coerceAtLeast(24)
            val sizedAvatarModel = com.example.data.cache.AppCacheManager.rememberSizedImageModel(
                rawUrl = validUrl,
                widthDp = avatarPx,
                heightDp = avatarPx,
                compactCard = true
            )
            AsyncImage(
                model = sizedAvatarModel ?: validUrl,
                contentDescription = channelName,
                contentScale = ContentScale.Crop,
                onSuccess = { isImageLoaded = true },
                onError = { isImageLoaded = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun MonogramAvatarFallback(
    channelName: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val cleanName = channelName.trim().removePrefix("@").trim()
    val paletteIndex = abs(cleanName.hashCode()) % AvatarPalettes.size
    val (startColor, endColor) = AvatarPalettes[paletteIndex]
    val initial = cleanName.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString()

    Box(
        modifier = modifier.background(Brush.linearGradient(listOf(startColor, endColor))),
        contentAlignment = Alignment.Center
    ) {
        if (initial != null) {
            Text(
                text = initial,
                color = Color.White,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Bold
            )
        } else {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = channelName.ifBlank { "الناشر" },
                tint = Color.White,
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}
