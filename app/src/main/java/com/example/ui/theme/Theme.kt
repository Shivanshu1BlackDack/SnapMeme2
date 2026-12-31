package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class StickerExtras(
    val borderColor: Color,
    val shadowColor: Color,
    val badgeYellow: Color,
    val badgeMint: Color,
    val badgePink: Color,
    val badgeCyan: Color,
    val isDark: Boolean
)

val LocalStickerExtras = staticCompositionLocalOf {
    StickerExtras(
        borderColor = InkBlack,
        shadowColor = InkBlack,
        badgeYellow = PopYellow,
        badgeMint = PopMint,
        badgePink = PopPink,
        badgeCyan = PopCyan,
        isDark = false
    )
}

private val LightColors = lightColorScheme(
    primary = PopCoral,
    onPrimary = Color.White,
    primaryContainer = PopCoralSoft,
    onPrimaryContainer = InkBlack,
    secondary = PopIndigo,
    onSecondary = Color.White,
    secondaryContainer = PopIndigoSoft,
    onSecondaryContainer = InkBlack,
    tertiary = PopYellow,
    onTertiary = InkBlack,
    tertiaryContainer = PopYellowSoft,
    onTertiaryContainer = InkBlack,
    background = CreamCanvas,
    onBackground = InkBlack,
    surface = StickerWhite,
    onSurface = InkBlack,
    surfaceVariant = CreamSurfaceHigh,
    onSurfaceVariant = InkMuted,
    outline = InkBlack,
    outlineVariant = InkOutlineSoft,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorSoft,
    onErrorContainer = InkBlack
)

private val DarkColors = darkColorScheme(
    primary = PopCoral,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A1F18),
    onPrimaryContainer = Color(0xFFFFDBD3),
    secondary = Color(0xFF7B7BFF),
    onSecondary = InkBlack,
    secondaryContainer = Color(0xFF28285C),
    onSecondaryContainer = Color(0xFFE1E1FF),
    tertiary = PopYellow,
    onTertiary = InkBlack,
    tertiaryContainer = Color(0xFF473A00),
    onTertiaryContainer = PopYellowSoft,
    background = ComicInkCanvas,
    onBackground = ComicTextLight,
    surface = ComicInkSurface,
    onSurface = ComicTextLight,
    surfaceVariant = ComicInkSurfaceHigh,
    onSurfaceVariant = ComicTextMuted,
    outline = ComicInkBorder,
    outlineVariant = Color(0xFF332F46),
    error = Color(0xFFFF6B7B),
    onError = InkBlack,
    errorContainer = Color(0xFF4D151D),
    onErrorContainer = Color(0xFFFFD8DC)
)

val SnapMemeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SnapMemeTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val extras = StickerExtras(
        borderColor = if (darkTheme) Color(0xFFEBE6FF) else InkBlack,
        shadowColor = if (darkTheme) Color(0xFF07060C) else InkBlack,
        badgeYellow = PopYellow,
        badgeMint = PopMint,
        badgePink = PopPink,
        badgeCyan = PopCyan,
        isDark = darkTheme
    )

    CompositionLocalProvider(LocalStickerExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SnapMemeTypography,
            shapes = SnapMemeShapes,
            content = content
        )
    }
}
