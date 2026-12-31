package com.lightpdf.offline.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BrandBlue = Color(0xFF1A4FFF)
val BrandBlueDark = Color(0xFF0E33B8)
val BrandIndigo = Color(0xFF6366F1)
val BrandCoral = Color(0xFFFF5A36)
val BrandEmerald = Color(0xFF10B981)
val SurfaceLight = Color(0xFFF6F8FC)
val CardLight = Color(0xFFFFFFFF)
val InkDark = Color(0xFF0F172A)
val InkMuted = Color(0xFF64748B)

private val LightColors = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E8FF),
    onPrimaryContainer = BrandBlueDark,
    secondary = BrandIndigo,
    onSecondary = Color.White,
    tertiary = BrandEmerald,
    background = SurfaceLight,
    onBackground = InkDark,
    surface = CardLight,
    onSurface = InkDark,
    surfaceVariant = Color(0xFFEFF3FA),
    onSurfaceVariant = InkMuted,
    outline = Color(0xFFCBD5E1)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6C92FF),
    onPrimary = Color(0xFF001A66),
    primaryContainer = Color(0xFF16328A),
    onPrimaryContainer = Color(0xFFDCE5FF),
    secondary = Color(0xFF9EA2FF),
    tertiary = BrandEmerald,
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF131C31),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8)
)

@Composable
fun LightPdfOfflineTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
