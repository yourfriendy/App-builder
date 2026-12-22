package com.webapkbuilder.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Whole-screen backdrop: soft color glows behind the content. */
@Composable
fun AppBackdrop(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val bg = MaterialTheme.colorScheme.background
    val dark = isSystemInDarkTheme()
    Box(
        modifier
            .background(bg)
            .drawBehind {
                val a = if (dark) 0.22f else 0.16f
                drawCircle(Brush.radialGradient(listOf(Brand.Violet.copy(alpha = a), Color.Transparent), Offset(size.width * 0.95f, size.height * 0.08f), size.minDimension * 0.9f), size.minDimension * 0.9f, Offset(size.width * 0.95f, size.height * 0.08f))
                drawCircle(Brush.radialGradient(listOf(Brand.Cyan.copy(alpha = a * 0.8f), Color.Transparent), Offset(size.width * 0.05f, size.height * 0.85f), size.minDimension * 0.8f), size.minDimension * 0.8f, Offset(size.width * 0.05f, size.height * 0.85f))
            },
    ) { content() }
}

/** Gradient banner with a slowly moving highlight. Draws behind the status bar. */
@Composable
fun HeroHeader(emoji: String, title: String, subtitle: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    val t = rememberInfiniteTransition(label = "hero")
    val shift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse), label = "shift")
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Brand.hero)
            .drawBehind {
                val c = Offset(size.width * (0.15f + 0.7f * shift), size.height * 0.2f)
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent), c, size.width * 0.5f), size.width * 0.5f, c)
            }
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Text(emoji, fontSize = 26.sp)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, accent: Brush? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = c.surface.copy(alpha = 0.86f),
        contentColor = c.onSurface,
        border = BorderStroke(1.dp, accent ?: Brush.linearGradient(listOf(c.outline.copy(alpha = 0.9f), c.outlineVariant.copy(alpha = 0.4f)))),
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun SectionTitle(emoji: String, title: String, subtitle: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 17.sp) }
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A tappable tile for a feature/permission: icon and check on top, label below so words never break. */
@Composable
fun FeatureTile(emoji: String, title: String, checked: Boolean, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier, tint: Color = Brand.Violet) {
    val c = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (checked) tint.copy(alpha = 0.16f) else c.surfaceVariant.copy(alpha = 0.55f), label = "tileBg")
    val border by animateColorAsState(if (checked) tint else Color.Transparent, label = "tileBorder")
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(bg).border(1.5.dp, border, RoundedCornerShape(22.dp))
            .clickable { onToggle(!checked) }.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(if (checked) tint.copy(alpha = 0.28f) else c.outlineVariant), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 20.sp) }
            Box(Modifier.size(22.dp).clip(CircleShape).background(if (checked) tint else Color.Transparent).border(1.5.dp, if (checked) tint else c.outline, CircleShape), contentAlignment = Alignment.Center) {
                if (checked) Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(title, style = MaterialTheme.typography.titleSmall, color = c.onSurface, maxLines = 1)
    }
}

/** 2) Keeps scrolled content from colliding with the clock and battery icons. */
@Composable
fun StatusScrim(visible: Boolean, modifier: Modifier = Modifier) {
    val color by animateColorAsState(if (visible) MaterialTheme.colorScheme.background.copy(alpha = 0.97f) else Color.Transparent, label = "scrim")
    Box(modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(color))
}

@Composable
fun SettingRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onChange(!checked) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Brand.Violet))
    }
}

@Composable
fun GradientButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, loading: Boolean = false, brush: Brush = Brand.action) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    Box(
        modifier.fillMaxWidth().height(58.dp).graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else 0.55f }
            .clip(RoundedCornerShape(20.dp)).background(brush)
            .clickable(interactionSource = source, indication = null, enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.5.dp)
            Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun SoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (enabled) 1f else 0.5f))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer) }
}

/** Pill-shaped single choice selector. */
@Composable
fun <T> PillChoice(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surfaceVariant.copy(alpha = 0.7f)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            val bg by animateColorAsState(if (on) c.primary else Color.Transparent, label = "pill")
            Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(16.dp)).background(bg).clickable { onSelect(value) }, contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) c.onPrimary else c.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun ChipRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (k, label) ->
            FilterChip(selected == k, { onSelect(k) }, { Text(label) }, shape = RoundedCornerShape(14.dp),
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer))
        }
    }
}

@Composable
fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun HGap(w: Dp) = Spacer(Modifier.width(w))
