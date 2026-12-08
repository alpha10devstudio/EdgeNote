package com.edgenote.app.ui.theme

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class EdgeNoteColors(
    val mainBackground: Color,
    val primarySurface: Color,
    val secondarySurface: Color,
    val floatingActionBar: Color,
    val primaryAccent: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val divider: Color,
    val icon: Color,
    val success: Color,
    val error: Color,
    val isDark: Boolean
)

val DarkEdgeNoteColors = EdgeNoteColors(
    mainBackground = Color(0xFF101318),
    primarySurface = Color(0xFF1B2028),
    secondarySurface = Color(0xFF232B38),
    floatingActionBar = Color(0xFF27365F),
    primaryAccent = Color(0xFFA5B4FC),
    primaryText = Color(0xFFE4E8F0),
    secondaryText = Color(0xFF8993A3),
    divider = Color(0xFF303641),
    icon = Color(0xFFFFFFFF),
    success = Color(0xFF4CAF82),
    error = Color(0xFFEF5350),
    isDark = true
)

val LightEdgeNoteColors = EdgeNoteColors(
    mainBackground = Color(0xFFF6F7FA),
    primarySurface = Color(0xFFFFFFFF),
    secondarySurface = Color(0xFFECEFF5),
    floatingActionBar = Color(0xFF27365F),
    primaryAccent = Color(0xFF4F46E5),
    primaryText = Color(0xFF111827),
    secondaryText = Color(0xFF5A6577),
    divider = Color(0xFFDDE2EC),
    icon = Color(0xFF111827),
    success = Color(0xFF2E8B57),
    error = Color(0xFFD32F2F),
    isDark = false
)

val LocalEdgeNoteColors = staticCompositionLocalOf { DarkEdgeNoteColors }

val EdgeNoteTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun EdgeNoteTheme(
    themeMode: String = "DARK",
    accentHex: Long = 0xFFA5B4FC,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }

    val base = if (useDark) DarkEdgeNoteColors else LightEdgeNoteColors
    val accent = Color(accentHex)
    val edgeColors = base.copy(primaryAccent = accent)

    val m3Scheme = if (useDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF101318),
            background = edgeColors.mainBackground,
            onBackground = edgeColors.primaryText,
            surface = edgeColors.primarySurface,
            onSurface = edgeColors.primaryText,
            surfaceVariant = edgeColors.secondarySurface,
            onSurfaceVariant = edgeColors.secondaryText,
            outline = edgeColors.divider,
            error = edgeColors.error
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            background = edgeColors.mainBackground,
            onBackground = edgeColors.primaryText,
            surface = edgeColors.primarySurface,
            onSurface = edgeColors.primaryText,
            surfaceVariant = edgeColors.secondarySurface,
            onSurfaceVariant = edgeColors.secondaryText,
            outline = edgeColors.divider,
            error = edgeColors.error
        )
    }

    val scaledTypography = EdgeNoteTypography.copy(
        bodyLarge = EdgeNoteTypography.bodyLarge.copy(fontSize = (15f * fontScale).sp, lineHeight = (22f * fontScale).sp),
        bodyMedium = EdgeNoteTypography.bodyMedium.copy(fontSize = (14f * fontScale).sp, lineHeight = (20f * fontScale).sp)
    )

    CompositionLocalProvider(LocalEdgeNoteColors provides edgeColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = scaledTypography,
            content = content
        )
    }
}
