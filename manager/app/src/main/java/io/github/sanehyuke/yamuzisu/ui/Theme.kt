package io.github.sanehyuke.yamuzisu.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val NeonCyan = Color(0xFF00F0FF)
val NeonViolet = Color(0xFFA855F7)
val NeonBlue = Color(0xFF3B82F6)
val BgDark = Color(0xFF0B0F19)
val SurfaceDark = Color(0xFF111827)
val SurfaceVariantDark = Color(0xFF1A2436)
val OnDark = Color(0xFFE6EDF7)

private val DarkScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = Color(0xFF001014),
    primaryContainer = Color(0xFF0A3D4A),
    onPrimaryContainer = Color(0xFFB8F7FF),
    secondary = NeonViolet,
    onSecondary = Color(0xFF1A002B),
    secondaryContainer = Color(0xFF3A1A5C),
    onSecondaryContainer = Color(0xFFEEDBFF),
    tertiary = NeonBlue,
    background = BgDark,
    onBackground = OnDark,
    surface = SurfaceDark,
    onSurface = OnDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = Color(0xFFB8C7DC),
    outline = Color(0xFF3A4A62)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF006B7A),
    secondary = NeonViolet,
    tertiary = NeonBlue,
    background = Color(0xFFF6FAFF),
    surface = Color(0xFFF6FAFF)
)

@Composable
fun YamuziTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        content = content
    )
}
