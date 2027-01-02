package io.github.sanehyuke.yamuzisu.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// YamuziSU — Paleta refinada com contraste WCAG AA
val YamuziCyan = Color(0xFF22D3EE)
val YamuziViolet = Color(0xFFA78BFA)
val NeonCyan = YamuziCyan
val NeonViolet = YamuziViolet
val NeonBlue = Color(0xFF3B82F6)
val CanvasDark = Color(0xFF080C14)
val BgDark = CanvasDark
val SurfaceDark = Color(0xFF0F1623)
val SurfaceSubtleDark = Color(0xFF151E2E)
val SurfaceVariantDark = SurfaceSubtleDark
val HairlineDark = Color(0xFF1E2A3F)
val TextDark = Color(0xFFE8EFF7)
val OnDark = TextDark
val TextMutedDark = Color(0xFF94A3B8)
val OnDarkMuted = TextMutedDark

private val DarkScheme = darkColorScheme(
    primary = YamuziCyan,
    onPrimary = Color(0xFF041418),
    primaryContainer = Color(0xFF0C2B36),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = YamuziViolet,
    onSecondary = Color(0xFF1E1038),
    secondaryContainer = Color(0xFF2A1D4D),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = NeonBlue,
    background = CanvasDark,
    onBackground = TextDark,
    surface = SurfaceDark,
    onSurface = TextDark,
    surfaceVariant = SurfaceSubtleDark,
    onSurfaceVariant = TextMutedDark,
    outline = HairlineDark,
    error = Color(0xFFF87171)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0891B2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF7C3AED),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF3B0764),
    tertiary = Color(0xFF2563EB),
    background = Color(0xFFF4F7FA),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEBF0F5),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFDCE4EE),
    error = Color(0xFFDC2626)
)

private val YamuziTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun YamuziTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = YamuziTypography,
        content = content
    )
}
