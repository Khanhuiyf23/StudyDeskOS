package com.studydesk.os.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object MacOsColors {
    val TrafficRed = Color(0xFFFF5F56)
    val TrafficYellow = Color(0xFFFFBD2E)
    val TrafficGreen = Color(0xFF27C93F)

    val DarkWallpaperStart = Color(0xFF0B1120)
    val DarkWallpaperMid = Color(0xFF172554)
    val DarkWallpaperEnd = Color(0xFF0F172A)

    val LightWallpaperStart = Color(0xFFDBEAFE)
    val LightWallpaperMid = Color(0xFFE0E7FF)
    val LightWallpaperEnd = Color(0xFFF1F5F9)

    val DarkMenuBar = Color(0xD9111827)
    val LightMenuBar = Color(0xE6F8FAFC)

    val DarkWindowBg = Color(0xFF161B22)
    val DarkWindowHeader = Color(0xFF1F242D)
    val DarkWindowBorder = Color(0xFF334155)

    val LightWindowBg = Color(0xFFFFFFFF)
    val LightWindowHeader = Color(0xFFF1F5F9)
    val LightWindowBorder = Color(0xFFCBD5E1)

    val DarkDockBg = Color(0xCC1E293B)
    val LightDockBg = Color(0xD9FFFFFF)
}

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color.White,
    secondary = Color(0xFF818CF8),
    background = Color(0xFF0F172A),
    surface = Color(0xFF161B22),
    surfaceVariant = Color(0xFF1F2937),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    secondary = Color(0xFF4F46E5),
    background = Color(0xFFF1F5F9),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE2E8F0),
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFFCBD5E1)
)

@Composable
fun StudyDeskTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        content = content
    )
}
