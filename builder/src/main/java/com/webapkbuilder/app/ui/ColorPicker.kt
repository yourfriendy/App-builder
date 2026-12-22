package com.webapkbuilder.app.ui

import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

fun parseHex(s: String): Color? {
    val h = s.trim().removePrefix("#")
    if (h.length != 6 || !h.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
    return Color(0xFF000000L or h.toLong(16))
}

fun Color.toHex(): String = "#%06X".format(toArgb() and 0xFFFFFF)

fun isLight(c: Color) = (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue) > 0.6f

private val presets = listOf(
    "#FFFFFF", "#F5F5F5", "#000000", "#1F2937", "#4F46E5", "#7C3AED", "#DB2777", "#EF4444",
    "#F97316", "#F59E0B", "#10B981", "#14B8A6", "#0EA5E9", "#2563EB", "#6B7280", "#92400E",
)

/** A labeled swatch that opens the color picker. Empty value means "app default". */
@Composable
fun ColorField(label: String, value: String, defaultLabel: String = "Default", onClick: () -> Unit) {
    val c = parseHex(value)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(c ?: Color.Transparent).border(2.dp, MaterialTheme.colorScheme.outline, CircleShape), contentAlignment = Alignment.Center) {
            if (c == null) Icon(Ico.Ban, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(if (c == null) defaultLabel else value.uppercase(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("Change", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun GradientSlider(value: Float, onChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float>, brush: Brush) {
    Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(16.dp).clip(RoundedCornerShape(8.dp)).background(brush))
        Slider(
            value, onChange, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent),
        )
    }
}

/**
 * Advanced color picker: hue / saturation / brightness sliders, hex input, presets and "from icon".
 * [onPick] receives "#RRGGBB", or "" for "use the default".
 */
@Composable
fun ColorPickerDialog(
    title: String, initial: String, onDismiss: () -> Unit, onPick: (String) -> Unit, fromIcon: (() -> Color?)? = null,
) {
    val start = parseHex(initial) ?: Color(0xFF4F46E5)
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(start.toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    var hex by remember { mutableStateOf(start.toHex()) }

    fun current() = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
    fun setFrom(c: Color) {
        val a = FloatArray(3); android.graphics.Color.colorToHSV(c.toArgb(), a)
        hue = a[0]; sat = a[1]; value = a[2]; hex = c.toHex()
    }
    val color = current()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(18.dp)).background(color), contentAlignment = Alignment.Center) {
                    Text(color.toHex(), color = if (isLight(color)) Color.Black else Color.White, style = MaterialTheme.typography.titleMedium)
                }
                GradientSlider(hue, { hue = it; hex = current().toHex() }, 0f..360f,
                    Brush.horizontalGradient((0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) }))
                GradientSlider(sat, { sat = it; hex = current().toHex() }, 0f..1f,
                    Brush.horizontalGradient(listOf(Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0f, value))), Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, value))))))
                GradientSlider(value, { value = it; hex = current().toHex() }, 0f..1f,
                    Brush.horizontalGradient(listOf(Color.Black, Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, 1f))))))
                OutlinedTextField(
                    hex, { hex = it; parseHex(it)?.let { c -> val a = FloatArray(3); android.graphics.Color.colorToHSV(c.toArgb(), a); hue = a[0]; sat = a[1]; value = a[2] } },
                    label = { Text("Hex") }, singleLine = true, isError = parseHex(hex) == null, modifier = Modifier.fillMaxWidth(),
                )
                presets.chunked(8).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEach { h ->
                            val c = parseHex(h)!!
                            Box(Modifier.size(30.dp).clip(CircleShape).background(c).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clickable { setFrom(c) })
                        }
                    }
                }
                if (fromIcon != null) TextButton(onClick = { fromIcon()?.let { setFrom(it) } }) { Text("Take the color from my icon") }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(color.toHex()); onDismiss() }) { Text("Use color") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onPick(""); onDismiss() }) { Text("Default") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
