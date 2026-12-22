package com.webapkbuilder.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Full-screen logo cropper: drag to move, pinch to zoom, optional rounded corners and background fill. */
@Composable
fun CropDialog(source: Bitmap, onDismiss: () -> Unit, onDone: (Bitmap) -> Unit) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var radius by remember { mutableFloatStateOf(0f) }
    var fill by remember { mutableStateOf(false) }
    var bg by remember { mutableStateOf("#FFFFFF") }
    var pickBg by remember { mutableStateOf(false) }

    val bw = source.width.toFloat()
    val bh = source.height.toFloat()
    val side = minOf(size.width, size.height) * 0.84f
    val cropLeft = (size.width - side) / 2f
    val cropTop = (size.height - side) / 2f
    val minScale = if (side > 0f) side / minOf(bw, bh) else 1f

    fun clamp(o: Offset, s: Float): Offset {
        val minX = cropLeft + side - bw * s
        val minY = cropTop + side - bh * s
        return Offset(o.x.coerceIn(minOf(minX, cropLeft), maxOf(minX, cropLeft)), o.y.coerceIn(minOf(minY, cropTop), maxOf(minY, cropTop)))
    }
    fun reset() {
        scale = minScale
        offset = clamp(Offset(cropLeft + (side - bw * scale) / 2f, cropTop + (side - bh * scale) / 2f), scale)
    }
    LaunchedEffect(size) { if (size != IntSize.Zero) reset() }

    fun render(): Bitmap {
        val out = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(out)
        if (fill) c.drawColor((parseHex(bg) ?: Color.White).let { android.graphics.Color.argb(255, (it.red * 255).toInt(), (it.green * 255).toInt(), (it.blue * 255).toInt()) })
        val k = 512f / side
        val m = Matrix().apply { postScale(scale * k, scale * k); postTranslate((offset.x - cropLeft) * k, (offset.y - cropTop) * k) }
        c.drawBitmap(source, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        if (radius <= 0f) return out
        val rounded = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val rc = AndroidCanvas(rounded)
        val r = radius * 512f
        rc.drawRoundRect(RectF(0f, 0f, 512f, 512f), r, r, Paint(Paint.ANTI_ALIAS_FLAG))
        rc.drawBitmap(out, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) })
        return rounded
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF0B0A18)) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White) }
                    Text("Crop logo", Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    TextButton(onClick = { reset() }) { Text("Reset", color = Color.White) }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Canvas(
                        Modifier.fillMaxSize()
                            .onSizeChanged { size = it }
                            .pointerInput(size) {
                                detectTransformGestures { centroid, pan, zoom, _ ->
                                    val ns = (scale * zoom).coerceIn(minScale, minScale * 8f)
                                    val f = ns / scale
                                    val o = centroid - (centroid - offset) * f + pan
                                    scale = ns
                                    offset = clamp(o, ns)
                                }
                            },
                    ) {
                        drawIntoCanvas { cv ->
                            val m = Matrix().apply { postScale(scale, scale); postTranslate(offset.x, offset.y) }
                            cv.nativeCanvas.drawBitmap(source, m, Paint(Paint.FILTER_BITMAP_FLAG))
                        }
                        val rect = Rect(Offset(cropLeft, cropTop), Size(side, side))
                        val corner = CornerRadius(radius * side)
                        val hole = Path().apply { addRoundRect(RoundRect(rect, corner)) }
                        clipPath(hole, clipOp = ClipOp.Difference) { drawRect(Color.Black.copy(alpha = 0.66f)) }
                        drawRoundRect(Color.White, rect.topLeft, rect.size, corner, style = Stroke(2.dp.toPx()))
                        for (i in 1..2) {
                            val d = side / 3f * i
                            drawLine(Color.White.copy(alpha = 0.35f), Offset(cropLeft + d, cropTop), Offset(cropLeft + d, cropTop + side), 1.dp.toPx())
                            drawLine(Color.White.copy(alpha = 0.35f), Offset(cropLeft, cropTop + d), Offset(cropLeft + side, cropTop + d), 1.dp.toPx())
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Corner roundness", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge)
                    Slider(radius, { radius = it }, valueRange = 0f..0.5f)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Switch(fill, { fill = it })
                        Text("Fill transparent areas", Modifier.weight(1f), color = Color.White)
                        if (fill) Box(Modifier.size(34.dp).clip(CircleShape).background(parseHex(bg) ?: Color.White).border(2.dp, Color.White, CircleShape).clickable { pickBg = true })
                    }
                    GradientButton("Use this logo", onClick = { onDone(render()) }, icon = Ico.Check)
                }
            }
        }
    }
    if (pickBg) ColorPickerDialog("Background color", bg, { pickBg = false }, { if (it.isNotEmpty()) bg = it })
}
