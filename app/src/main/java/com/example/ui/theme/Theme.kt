package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.AppAccentColor
import com.example.model.AppThemeMode
import com.example.model.ArtistMode

data class CustomThemePalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val isDark: Boolean,
    val artistMode: ArtistMode = ArtistMode.NEUTRAL,
    val artistAccent: Color = SkyBlue,
    val secondaryAccent: Color = SkyBlueLight
)

val LocalCustomTheme = staticCompositionLocalOf {
    CustomThemePalette(
        background = LightBackground,
        surface = LightSurface,
        surfaceVariant = LightSurfaceVariant,
        textPrimary = Color(0xFF111827),
        textSecondary = Color(0xFF546274),
        border = LightBorder,
        isDark = false,
        artistMode = ArtistMode.NEUTRAL,
        artistAccent = SkyBlue,
        secondaryAccent = SkyBlueLight
    )
}

@Composable
fun RahmaRiadTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    accentColor: AppAccentColor = AppAccentColor.BLUE,
    artistMode: ArtistMode = ArtistMode.NEUTRAL,
    content: @Composable () -> Unit
) {
    val artistAccentColor = when (artistMode) {
        ArtistMode.RAHMA_RIAD -> Color(0xFFE11D48) // Royal Crimson Rose
        ArtistMode.BASIM_KARBALAI -> Color(0xFF059669) // Deep Emerald Green
        ArtistMode.NEUTRAL -> Color(accentColor.hex)
    }
    val artistSecondaryColor = when (artistMode) {
        ArtistMode.RAHMA_RIAD -> YouTubeGold
        ArtistMode.BASIM_KARBALAI -> Color(0xFFD97706) // Warm Antique Amber Gold
        ArtistMode.NEUTRAL -> SkyBlueLight
    }
    val primaryColor = if (artistMode == ArtistMode.NEUTRAL) {
        Color(accentColor.hex)
    } else {
        artistAccentColor
    }

    val (colorScheme, customPalette) = when (themeMode) {
        AppThemeMode.YOUTUBE_DARK -> {
            val palette = CustomThemePalette(
                background = when (artistMode) {
                    ArtistMode.BASIM_KARBALAI -> Color(0xFF07130E)
                    ArtistMode.RAHMA_RIAD -> Color(0xFF120A0D)
                    ArtistMode.NEUTRAL -> YouTubeBlack
                },
                surface = when (artistMode) {
                    ArtistMode.BASIM_KARBALAI -> Color(0xFF10221B)
                    ArtistMode.RAHMA_RIAD -> Color(0xFF1E1216)
                    ArtistMode.NEUTRAL -> YouTubeSurface
                },
                surfaceVariant = when (artistMode) {
                    ArtistMode.BASIM_KARBALAI -> Color(0xFF173126)
                    ArtistMode.RAHMA_RIAD -> Color(0xFF2B181E)
                    ArtistMode.NEUTRAL -> YouTubeSurfaceVariant
                },
                textPrimary = Color.White,
                textSecondary = Color(0xFFB8C0CC),
                border = when (artistMode) {
                    ArtistMode.BASIM_KARBALAI -> Color(0xFF234B3A)
                    ArtistMode.RAHMA_RIAD -> Color(0xFF472530)
                    ArtistMode.NEUTRAL -> Color(0xFF383838)
                },
                isDark = true,
                artistMode = artistMode,
                artistAccent = artistAccentColor,
                secondaryAccent = artistSecondaryColor
            )
            darkColorScheme(
                primary = primaryColor,
                onPrimary = Color.White,
                secondary = artistSecondaryColor,
                onSecondary = Color.White,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceVariant,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.border
            ) to palette
        }
        AppThemeMode.AMOLED_BLACK -> {
            val palette = CustomThemePalette(
                background = Color(0xFF000000),
                surface = when (artistMode) {
                    ArtistMode.BASIM_KARBALAI -> Color(0xFF08140F)
                    ArtistMode.RAHMA_RIAD -> Color(0xFF14090D)
                    ArtistMode.NEUTRAL -> Color(0xFF101010)
                },
                surfaceVariant = when (artistMode) {
                    ArtistMode.BASIM_KARBALAI -> Color(0xFF0F241B)
                    ArtistMode.RAHMA_RIAD -> Color(0xFF210F15)
                    ArtistMode.NEUTRAL -> Color(0xFF181818)
                },
                textPrimary = Color.White,
                textSecondary = Color(0xFFAAAAAA),
                border = Color(0xFF282828),
                isDark = true,
                artistMode = artistMode,
                artistAccent = artistAccentColor,
                secondaryAccent = artistSecondaryColor
            )
            darkColorScheme(
                primary = primaryColor,
                onPrimary = Color.White,
                secondary = artistSecondaryColor,
                onSecondary = Color.White,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceVariant,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.border
            ) to palette
        }
        AppThemeMode.LIGHT -> {
            val palette = CustomThemePalette(
                background = when (artistMode) {
                    ArtistMode.BASIM_KARBALAI -> Color(0xFFF2F8F5)
                    ArtistMode.RAHMA_RIAD -> Color(0xFFFFF6F8)
                    ArtistMode.NEUTRAL -> LightBackground
                },
                surface = LightSurface,
                surfaceVariant = when (artistMode) {
                    ArtistMode.BASIM_KARBALAI -> Color(0xFFE3F2EB)
                    ArtistMode.RAHMA_RIAD -> Color(0xFFFDEBEF)
                    ArtistMode.NEUTRAL -> LightSurfaceVariant
                },
                textPrimary = Color(0xFF111827),
                textSecondary = Color(0xFF546274),
                border = when (artistMode) {
                    ArtistMode.BASIM_KARBALAI -> Color(0xFFC5E3D5)
                    ArtistMode.RAHMA_RIAD -> Color(0xFFF4CFD8)
                    ArtistMode.NEUTRAL -> LightBorder
                },
                isDark = false,
                artistMode = artistMode,
                artistAccent = artistAccentColor,
                secondaryAccent = artistSecondaryColor
            )
            lightColorScheme(
                primary = primaryColor,
                onPrimary = Color.White,
                secondary = artistSecondaryColor,
                onSecondary = Color.White,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceVariant,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.border
            ) to palette
        }
        AppThemeMode.ROYAL_GOLD -> {
            val palette = CustomThemePalette(
                background = Color(0xFF120E05),
                surface = Color(0xFF201908),
                surfaceVariant = Color(0xFF2D230C),
                textPrimary = Color(0xFFFFF8E7),
                textSecondary = Color(0xFFD4AF37),
                border = Color(0xFF4A3B14),
                isDark = true,
                artistMode = artistMode,
                artistAccent = artistAccentColor,
                secondaryAccent = artistSecondaryColor
            )
            darkColorScheme(
                primary = primaryColor,
                onPrimary = Color.Black,
                secondary = artistSecondaryColor,
                onSecondary = Color.White,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceVariant,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.border
            ) to palette
        }
    }

    CompositionLocalProvider(LocalCustomTheme provides customPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
