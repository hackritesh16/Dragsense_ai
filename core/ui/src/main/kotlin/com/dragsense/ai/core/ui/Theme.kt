package com.dragsense.ai.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

object Aurora {
    val Night = Color(0xFF050914)
    val Deep = Color(0xFF0A1222)
    val Cyan = Color(0xFF22E4FF)
    val Teal = Color(0xFF12C9A8)
    val Violet = Color(0xFF7B61FF)
    val Good = Color(0xFF4DFF9E)
    val Warn = Color(0xFFFFC857)
    val Bad = Color(0xFFFF5C7A)
    val Text = Color(0xFFEAF6FF)
    val Muted = Color(0xFF93A7C1)
    val GlassTop = Color(0x24FFFFFF)
    val GlassBottom = Color(0x0AFFFFFF)
}

private val Colors = darkColorScheme(
    primary = Aurora.Cyan,
    onPrimary = Aurora.Night,
    secondary = Aurora.Teal,
    tertiary = Aurora.Violet,
    background = Aurora.Night,
    onBackground = Aurora.Text,
    surface = Aurora.Deep,
    onSurface = Aurora.Text,
    surfaceVariant = Color(0xFF16233A),
    onSurfaceVariant = Aurora.Muted,
    error = Aurora.Bad,
)

private val Type = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun DragSenseTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
}
