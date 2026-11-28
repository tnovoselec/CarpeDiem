package com.carpediem.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class CarpeDiemExtendedColors(
    val overdueAccent: Color,
    val overdueContainer: Color,
    val overdueOnContainer: Color,
    val overdueBorder: Color,
    val missedChipContainer: Color,
    val missedChipContent: Color,
    val completedCheck: Color,
    val subtleDivider: Color,
)

private val LightExtendedColors = CarpeDiemExtendedColors(
    overdueAccent = Color(0xFFB8523B),
    overdueContainer = Color(0xFFFFF3EF),
    overdueOnContainer = Color(0xFF5A2114),
    overdueBorder = Color(0xFFEFC5B8),
    missedChipContainer = Color(0xFFFFF1DB),
    missedChipContent = Color(0xFF7A4B00),
    completedCheck = Color(0xFF3A6B54),
    subtleDivider = Color(0xFFE7E1D8),
)

private val DarkExtendedColors = CarpeDiemExtendedColors(
    overdueAccent = Color(0xFFF29F8B),
    overdueContainer = Color(0xFF2D1B17),
    overdueOnContainer = Color(0xFFFFDAD1),
    overdueBorder = Color(0xFF5D3128),
    missedChipContainer = Color(0xFF3A2B12),
    missedChipContent = Color(0xFFFFD699),
    completedCheck = Color(0xFF8CC6A9),
    subtleDivider = Color(0xFF2A332E),
)

val LocalCarpeDiemColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF3A6B54),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6ECE0),
    onPrimaryContainer = Color(0xFF0E2B1E),
    secondary = Color(0xFF53635B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6EDE8),
    onSecondaryContainer = Color(0xFF1A2821),
    tertiary = Color(0xFFB8523B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE5DD),
    onTertiaryContainer = Color(0xFF47150B),
    background = Color(0xFFFAF8F5),
    onBackground = Color(0xFF1E2421),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1E2421),
    surfaceVariant = Color(0xFFF1EDE6),
    onSurfaceVariant = Color(0xFF57605B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F4EE),
    surfaceContainer = Color(0xFFF1EDE6),
    surfaceContainerHigh = Color(0xFFEAE5DC),
    outline = Color(0xFFC8C1B6),
    outlineVariant = Color(0xFFE4DED4),
    error = Color(0xFFBA3C2C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE8E5),
    onErrorContainer = Color(0xFF581209),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8CC6A9),
    onPrimary = Color(0xFF0C2E1F),
    primaryContainer = Color(0xFF244838),
    onPrimaryContainer = Color(0xFFD6ECE0),
    secondary = Color(0xFFB2C4BA),
    onSecondary = Color(0xFF1F2D26),
    secondaryContainer = Color(0xFF293831),
    onSecondaryContainer = Color(0xFFDCE7E1),
    tertiary = Color(0xFFF29F8B),
    onTertiary = Color(0xFF47150B),
    tertiaryContainer = Color(0xFF4E241B),
    onTertiaryContainer = Color(0xFFFFDAD1),
    background = Color(0xFF121614),
    onBackground = Color(0xFFE8ECE9),
    surface = Color(0xFF1A201D),
    onSurface = Color(0xFFE8ECE9),
    surfaceVariant = Color(0xFF232B27),
    onSurfaceVariant = Color(0xFFA6B1AB),
    surfaceContainerLowest = Color(0xFF141917),
    surfaceContainerLow = Color(0xFF1A201D),
    surfaceContainer = Color(0xFF212824),
    surfaceContainerHigh = Color(0xFF29312D),
    outline = Color(0xFF4B5650),
    outlineVariant = Color(0xFF2F3833),
    error = Color(0xFFF28B82),
    onError = Color(0xFF4D110C),
    errorContainer = Color(0xFF5B1B15),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val CarpeDiemTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
)

object CarpeDiemTheme {
    val extendedColors: CarpeDiemExtendedColors
        @Composable get() = LocalCarpeDiemColors.current
}

@Composable
fun CarpeDiemTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalCarpeDiemColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CarpeDiemTypography,
            content = content,
        )
    }
}
