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

/** A restrained palette: one indigo accent, soft status colors, neutral surfaces. */
object Brand {
    val Accent = Color(0xFF6E74E8)
    val AccentDeep = Color(0xFF585DCE)
    val Teal = Color(0xFF58AFA8)
    val Amber = Color(0xFFD3A45C)
    val Mint = Color(0xFF6DBE95)
    val Coral = Color(0xFFDC7A80)
    val Code = Color(0xFF101217)

    val hero = Brush.linearGradient(listOf(Color(0xFF6E74E8), Color(0xFF4B50B0)))
    val action = Brush.verticalGradient(listOf(Color(0xFF7378EA), Color(0xFF5C61D2)))
}

private val Light = lightColorScheme(
    primary = Color(0xFF5258C9), onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E8FA), onPrimaryContainer = Color(0xFF23276B),
    secondary = Color(0xFF2F807A), tertiary = Color(0xFF8A6A2E),
    background = Color(0xFFF6F6F8), onBackground = Color(0xFF17181D),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF17181D),
    surfaceVariant = Color(0xFFEFF0F3), onSurfaceVariant = Color(0xFF62656F),
    outline = Color(0xFFC9CBD3), outlineVariant = Color(0xFFE4E5EA),
    surfaceContainer = Color(0xFFF1F2F5), surfaceContainerHigh = Color(0xFFFFFFFF),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF9BA0F5), onPrimary = Color(0xFF14173F),
    primaryContainer = Color(0xFF2A2D52), onPrimaryContainer = Color(0xFFE0E2FF),
    secondary = Color(0xFF7CC8C1), tertiary = Color(0xFFDDB97C),
    background = Color(0xFF0E0F12), onBackground = Color(0xFFECEDF1),
    surface = Color(0xFF16181D), onSurface = Color(0xFFECEDF1),
    surfaceVariant = Color(0xFF1F2127), onSurfaceVariant = Color(0xFF9DA0AB),
    outline = Color(0xFF3A3D47), outlineVariant = Color(0xFF262930),
    surfaceContainer = Color(0xFF1A1C22), surfaceContainerHigh = Color(0xFF1F2127),
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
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
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun WebApkTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) Dark else Light
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes) {
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
    }
}
