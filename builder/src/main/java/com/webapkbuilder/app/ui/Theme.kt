package com.webapkbuilder.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Brand {
    val Violet = Color(0xFF7C5CFF)
    val Indigo = Color(0xFF4F46E5)
    val Cyan = Color(0xFF22D3EE)
    val Pink = Color(0xFFF472B6)
    val Amber = Color(0xFFFBBF24)
    val Mint = Color(0xFF34D399)
    val Coral = Color(0xFFFB7185)

    val hero = Brush.linearGradient(listOf(Color(0xFF6D4CFF), Color(0xFF4F46E5), Color(0xFF0EA5C6)))
    val action = Brush.horizontalGradient(listOf(Color(0xFF7C5CFF), Color(0xFF4F9CF9), Color(0xFF22D3EE)))
}

private val Light = lightColorScheme(
    primary = Color(0xFF5B4BDB), onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E1FF), onPrimaryContainer = Color(0xFF1D1160),
    secondary = Color(0xFF0B8FB0), tertiary = Color(0xFFDB3F8E),
    background = Color(0xFFF5F3FF), onBackground = Color(0xFF16142B),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF16142B),
    surfaceVariant = Color(0xFFEDEAFB), onSurfaceVariant = Color(0xFF5C5878),
    outline = Color(0xFFD3CEF0), outlineVariant = Color(0xFFE5E1F8),
    surfaceContainer = Color(0xFFF0EDFF), surfaceContainerHigh = Color(0xFFEAE6FF),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFA899FF), onPrimary = Color(0xFF1B1140),
    primaryContainer = Color(0xFF3A2F8F), onPrimaryContainer = Color(0xFFE6E1FF),
    secondary = Color(0xFF4DD8F0), tertiary = Color(0xFFF58BC2),
    background = Color(0xFF0A0917), onBackground = Color(0xFFEDEBFF),
    surface = Color(0xFF14122B), onSurface = Color(0xFFEDEBFF),
    surfaceVariant = Color(0xFF211E42), onSurfaceVariant = Color(0xFFABA7CC),
    outline = Color(0xFF3B3769), outlineVariant = Color(0xFF2A2755),
    surfaceContainer = Color(0xFF1A1736), surfaceContainerHigh = Color(0xFF221F46),
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun WebApkTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) Dark else Light
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes) {
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
    }
}
