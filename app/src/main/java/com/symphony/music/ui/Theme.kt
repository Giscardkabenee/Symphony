package com.symphony.music.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.symphony.music.R

/** SF Pro Display (user-supplied, private build). */
val AppFont = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.Normal),
    Font(R.font.sf_pro_display_medium, FontWeight.Medium),
    Font(R.font.sf_pro_display_semibold, FontWeight.SemiBold),
    Font(R.font.sf_pro_display_bold, FontWeight.Bold),
    Font(R.font.sf_pro_display_heavy, FontWeight.ExtraBold),
)

private val base = Typography()

private val AppTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = AppFont),
    displayMedium = base.displayMedium.copy(fontFamily = AppFont),
    displaySmall = base.displaySmall.copy(fontFamily = AppFont),
    headlineLarge = base.headlineLarge.copy(fontFamily = AppFont, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontFamily = AppFont, letterSpacing = (-0.3).sp),
    headlineSmall = base.headlineSmall.copy(fontFamily = AppFont, letterSpacing = (-0.2).sp),
    titleLarge = base.titleLarge.copy(fontFamily = AppFont, letterSpacing = (-0.2).sp),
    titleMedium = base.titleMedium.copy(fontFamily = AppFont),
    titleSmall = base.titleSmall.copy(fontFamily = AppFont),
    bodyLarge = base.bodyLarge.copy(fontFamily = AppFont, letterSpacing = 0.sp),
    bodyMedium = base.bodyMedium.copy(fontFamily = AppFont, letterSpacing = 0.sp),
    bodySmall = base.bodySmall.copy(fontFamily = AppFont, letterSpacing = 0.sp),
    labelLarge = base.labelLarge.copy(fontFamily = AppFont),
    labelMedium = base.labelMedium.copy(fontFamily = AppFont),
    labelSmall = base.labelSmall.copy(fontFamily = AppFont),
)

private val Ink = Color(0xFF0A0A0C)
private val Card = Color(0xFF1C1C1F)
private val Line = Color(0xFF2A2A2E)
private val Muted = Color(0xFFA0A0A8)
/** True black for dark mode: on an OLED screen those pixels are switched off. */
private val Oled = Color.Black

private val DarkColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Ink,
    primaryContainer = Color(0xFF2E2E33),
    onPrimaryContainer = Color.White,
    secondary = Color.White,
    onSecondary = Ink,
    secondaryContainer = Color(0xFF2E2E33),
    onSecondaryContainer = Color.White,
    background = Oled,
    onBackground = Color.White,
    surface = Oled,
    onSurface = Color.White,
    surfaceVariant = Card,
    onSurfaceVariant = Muted,
    surfaceContainerLowest = Oled,
    surfaceContainerLow = Card,
    surfaceContainer = Card,
    surfaceContainerHigh = Color(0xFF242428),
    surfaceContainerHighest = Color(0xFF2E2E33),
    outline = Color(0xFF5A5A62),
    outlineVariant = Line,
)

private val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E4E9),
    onPrimaryContainer = Ink,
    secondary = Ink,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E4E9),
    onSecondaryContainer = Ink,
    background = Color(0xFFF5F5F7),
    onBackground = Ink,
    surface = Color(0xFFF5F5F7),
    onSurface = Ink,
    surfaceVariant = Color.White,
    onSurfaceVariant = Color(0xFF5A5A62),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEDEDF1),
    surfaceContainerHighest = Color(0xFFE4E4E9),
    outline = Color(0xFF8A8A92),
    outlineVariant = Color(0xFFD8D8DE),
)

/** themeMode: 0 = follow the system, 1 = light, 2 = dark. */
@Composable
fun isDark(themeMode: Int): Boolean = when (themeMode) {
    1 -> false
    2 -> true
    else -> isSystemInDarkTheme()
}

/** The dark palette, as the base of pages that are always dark. */
internal val DarkScheme: androidx.compose.material3.ColorScheme get() = DarkColors

/** Dark colours whatever the theme, for things drawn over the dark immersive pages (album, artist, playlist). */
@Composable
fun AlwaysDark(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, typography = MaterialTheme.typography) {
        // Text and icons take light colours too, not only the backgrounds.
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides DarkColors.onSurface,
            content = content,
        )
    }
}

@Composable
fun SymphonyTheme(themeMode: Int, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isDark(themeMode)) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
