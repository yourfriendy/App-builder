// Generated from Lucide icons (https://lucide.dev), ISC License, Copyright (c) Lucide Icons and Contributors.
package com.webapkbuilder.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun stroke(name: String, vararg paths: String): ImageVector {
    val b = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
    for (d in paths) {
        b.addPath(
            pathData = addPathNodes(d), stroke = SolidColor(Color.Black), strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }
    return b.build()
}

object Ico {
    val Sparkles by lazy { stroke("Sparkles", "M11.017 2.814a1 1 0 0 1 1.966 0l1.051 5.558a2 2 0 0 0 1.594 1.594l5.558 1.051a1 1 0 0 1 0 1.966l-5.558 1.051a2 2 0 0 0 -1.594 1.594l-1.051 5.558a1 1 0 0 1 -1.966 0l-1.051 -5.558a2 2 0 0 0 -1.594 -1.594l-5.558 -1.051a1 1 0 0 1 0 -1.966l5.558 -1.051a2 2 0 0 0 1.594 -1.594z", "M20 2v4", "M22 4h-4", "M2 20a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z") }
    val Brain by lazy { stroke("Brain", "M12 18V5", "M15 13a4.17 4.17 0 0 1 -3 -4a4.17 4.17 0 0 1 -3 4", "M17.707 6.294A3 3 0 1 0 12 5a3 3 0 1 0 -5.707 1.294", "M17.996 5.125a4 4 0 0 1 2.526 5.77", "M18 18a4 4 0 0 0 2 -7.465", "M19.967 17.482a4 4 0 1 1 -7.967 0.517a4 4 0 1 1 -7.967 -0.517", "M6 18a4 4 0 0 1 -2 -7.465", "M6.004 5.125a4 4 0 0 0 -2.526 5.77") }
    val Plus by lazy { stroke("Plus", "M5 12h14", "M12 5v14") }
    val Chat by lazy { stroke("Chat", "M22 17a2 2 0 0 1 -2 2H6.828a2 2 0 0 0 -1.414 0.586l-2.202 2.202A0.71 0.71 0 0 1 2 21.286V5a2 2 0 0 1 2 -2h16a2 2 0 0 1 2 2z") }
    val Package by lazy { stroke("Package", "M11 21.73a2 2 0 0 0 2 0l7 -4A2 2 0 0 0 21 16V8a2 2 0 0 0 -1 -1.73l-7 -4a2 2 0 0 0 -2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73z", "M12 22V12", "M3.29 7L12 12L20.71 7", "m7.5 4.27l9 5.15") }
    val Download by lazy { stroke("Download", "M12 15V3", "M21 15v4a2 2 0 0 1 -2 2H5a2 2 0 0 1 -2 -2v-4", "m7 10l5 5l5 -5") }
    val Trash by lazy { stroke("Trash", "M10 11v6", "M14 11v6", "M19 6v14a2 2 0 0 1 -2 2H7a2 2 0 0 1 -2 -2V6", "M3 6h18", "M8 6V4a2 2 0 0 1 2 -2h4a2 2 0 0 1 2 2v2") }
    val Key by lazy { stroke("Key", "M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1 -1v-1a1 1 0 0 1 1 -1h1a1 1 0 0 0 1 -1v-1a1 1 0 0 1 1 -1h0.172a2 2 0 0 0 1.414 -0.586l0.814 -0.814a6.5 6.5 0 1 0 -4 -4z", "M16 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z") }
    val Refresh by lazy { stroke("Refresh", "M3 12a9 9 0 0 1 9 -9a9.75 9.75 0 0 1 6.74 2.74L21 8", "M21 3v5h-5", "M21 12a9 9 0 0 1 -9 9a9.75 9.75 0 0 1 -6.74 -2.74L3 16", "M8 16H3v5") }
    val Verified by lazy { stroke("Verified", "M3.85 8.62a4 4 0 0 1 4.78 -4.77a4 4 0 0 1 6.74 0a4 4 0 0 1 4.78 4.78a4 4 0 0 1 0 6.74a4 4 0 0 1 -4.77 4.78a4 4 0 0 1 -6.75 0a4 4 0 0 1 -4.78 -4.77a4 4 0 0 1 0 -6.76", "m16 9l-5.5 5.5L8 12") }
    val Rocket by lazy { stroke("Rocket", "M12 15v5s3.03 -0.55 4 -2c1.08 -1.62 0 -5 0 -5", "M4.5 16.5c-1.5 1.26 -2 5 -2 5s3.74 -0.5 5 -2c0.71 -0.84 0.7 -2.13 -0.09 -2.91a2.18 2.18 0 0 0 -2.91 -0.09", "M9 12a22 22 0 0 1 2 -3.95A12.88 12.88 0 0 1 22 2c0 2.72 -0.78 7.5 -6 11a22.4 22.4 0 0 1 -4 2z", "M9 12H4s0.55 -3.03 2 -4c1.62 -1.08 5 0.05 5 0.05") }
    val Globe by lazy { stroke("Globe", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 2a14.5 14.5 0 0 0 0 20a14.5 14.5 0 0 0 0 -20", "M2 12h20") }
    val Folder by lazy { stroke("Folder", "M20 20a2 2 0 0 0 2 -2V8a2 2 0 0 0 -2 -2h-7.9a2 2 0 0 1 -1.69 -0.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0 -2 2v13a2 2 0 0 0 2 2Z") }
    val FolderOpen by lazy { stroke("FolderOpen", "m6 14l1.5 -2.9A2 2 0 0 1 9.24 10H20a2 2 0 0 1 1.94 2.5l-1.54 6a2 2 0 0 1 -1.95 1.5H4a2 2 0 0 1 -2 -2V5a2 2 0 0 1 2 -2h3.9a2 2 0 0 1 1.69 0.9l0.81 1.2a2 2 0 0 0 1.67 0.9H18a2 2 0 0 1 2 2v2") }
    val ChevronDown by lazy { stroke("ChevronDown", "m6 9l6 6l6 -6") }
    val ChevronUp by lazy { stroke("ChevronUp", "m18 15l-6 -6l-6 6") }
    val Archive by lazy { stroke("Archive", "M13.659 22H18a2 2 0 0 0 2 -2V8a2.4 2.4 0 0 0 -0.706 -1.706l-3.588 -3.588A2.4 2.4 0 0 0 14 2H6a2 2 0 0 0 -2 2v11.5", "M14 2v5a1 1 0 0 0 1 1h5", "M8 12v-1", "M8 18v-2", "M8 7V6", "M6 20a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z") }
    val Pencil by lazy { stroke("Pencil", "M21.174 6.812a1 1 0 0 0 -3.986 -3.987L3.842 16.174a2 2 0 0 0 -0.5 0.83l-1.321 4.352a0.5 0.5 0 0 0 0.623 0.622l4.353 -1.32a2 2 0 0 0 0.83 -0.497z", "m15 5l4 4") }
    val IdCard by lazy { stroke("IdCard", "M13 19a4 4 0 0 0 -8 0", "M16 10h2", "M16 14h2", "M6 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z") }
    val Crop by lazy { stroke("Crop", "M6 2v14a2 2 0 0 0 2 2h14", "M18 22V8a2 2 0 0 0 -2 -2H2") }
    val Image by lazy { stroke("Image", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z", "M7 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0z", "m21 15l-3.086 -3.086a2 2 0 0 0 -2.828 0L6 21") }
    val Palette by lazy { stroke("Palette", "M12 22a1 1 0 0 1 0 -20a10 9 0 0 1 10 9a5 5 0 0 1 -5 5h-2.25a1.75 1.75 0 0 0 -1.4 2.8l0.3 0.4a1.75 1.75 0 0 1 -1.4 2.8z", "M13 6.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M17 10.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M6 12.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z", "M8 7.5a0.5 0.5 0 1 0 1 0a0.5 0.5 0 1 0 -1 0z") }
    val Shield by lazy { stroke("Shield", "M20 13c0 5 -3.5 7.5 -7.66 8.95a1 1 0 0 1 -0.67 -0.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1 -1c2 0 4.5 -1.2 6.24 -2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z", "m9 12l2 2l4 -4") }
    val Bell by lazy { stroke("Bell", "M10.268 21a2 2 0 0 0 3.464 0", "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 0.74 -1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499 -1.411 5.956 -2.738 7.326") }
    val Camera by lazy { stroke("Camera", "M13.997 4a2 2 0 0 1 1.76 1.05l0.486 0.9A2 2 0 0 0 18.003 7H20a2 2 0 0 1 2 2v9a2 2 0 0 1 -2 2H4a2 2 0 0 1 -2 -2V9a2 2 0 0 1 2 -2h1.997a2 2 0 0 0 1.759 -1.048l0.489 -0.904A2 2 0 0 1 10.004 4z", "M9 13a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z") }
    val Mic by lazy { stroke("Mic", "M12 19v3", "M19 10v2a7 7 0 0 1 -14 0v-2", "M12 2h0a3 3 0 0 1 3 3v7a3 3 0 0 1 -3 3h-0a3 3 0 0 1 -3 -3v-7a3 3 0 0 1 3 -3z") }
    val Pin by lazy { stroke("Pin", "M20 10c0 4.993 -5.539 10.193 -7.399 11.799a1 1 0 0 1 -1.202 0C9.539 20.193 4 14.993 4 10a8 8 0 0 1 16 0", "M9 10a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z") }
    val Vibrate by lazy { stroke("Vibrate", "m2 8l2 2l-2 2l2 2l-2 2", "m22 8l-2 2l2 2l-2 2l2 2", "M10 5h4a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-4a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z") }
    val Sliders by lazy { stroke("Sliders", "M10 5H3", "M12 19H3", "M14 3v4", "M16 17v4", "M21 12h-9", "M21 19h-5", "M21 5h-7", "M8 10v4", "M8 12H3") }
    val Flask by lazy { stroke("Flask", "M14 2v6a2 2 0 0 0 0.245 0.96l5.51 10.08A2 2 0 0 1 18 22H6a2 2 0 0 1 -1.755 -2.96l5.51 -10.08A2 2 0 0 0 10 8V2", "M6.453 15h11.094", "M8.5 2h7") }
    val Ban by lazy { stroke("Ban", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M4.929 4.929L19.07 19.071") }
    val Pipette by lazy { stroke("Pipette", "m12 9l-8.414 8.414A2 2 0 0 0 3 18.828v1.344a2 2 0 0 1 -0.586 1.414A2 2 0 0 1 3.828 21h1.344a2 2 0 0 0 1.414 -0.586L15 12", "m18 9l0.4 0.4a1 1 0 1 1 -3 3l-3.8 -3.8a1 1 0 1 1 3 -3l0.4 0.4l3.4 -3.4a1 1 0 1 1 3 3z", "m2 22l0.414 -0.414") }
    val Check by lazy { stroke("Check", "M20 6L9 17l-5 -5") }
    val Code by lazy { stroke("Code", "m18 16l4 -4l-4 -4", "m6 8l-4 4l4 4", "m14.5 4l-5 16") }
    val Paste by lazy { stroke("Paste", "M12 14h8", "M16 4h2a2 2 0 0 1 2 2v2.37", "m17 17l3 -3l-3 -3", "M8 4H6a2 2 0 0 0 -2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2 -2v-0.37", "M9 2h6a1 1 0 0 1 1 1v2a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-2a1 1 0 0 1 1 -1z") }
    val Play by lazy { stroke("Play", "M5 5a2 2 0 0 1 3.008 -1.728l11.997 6.998a2 2 0 0 1 0.003 3.458l-12 7A2 2 0 0 1 5 19z") }
    val Copy by lazy { stroke("Copy", "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z", "M4 16c-1.1 0 -2 -0.9 -2 -2V4c0 -1.1 0.9 -2 2 -2h10c1.1 0 2 0.9 2 2") }
    val Scissors by lazy { stroke("Scissors", "M3 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M8.12 8.12L12 12", "M20 4L8.12 15.88", "M3 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M14.8 14.8L20 20") }
    val CopyText by lazy { stroke("CopyText", "m15 11l-3 3l3 3", "M16 4h2a2 2 0 0 1 2 2v4", "M20 14h-8", "M8 4H6a2 2 0 0 0 -2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2 -2v-2", "M9 2h6a1 1 0 0 1 1 1v2a1 1 0 0 1 -1 1h-6a1 1 0 0 1 -1 -1v-2a1 1 0 0 1 1 -1z") }
    val Replace by lazy { stroke("Replace", "M14 4a1 1 0 0 1 1 -1", "M15 10a1 1 0 0 1 -1 -1", "M21 4a1 1 0 0 0 -1 -1", "M21 9a1 1 0 0 1 -1 1", "m3 7l3 3l3 -3", "M6 10V5a2 2 0 0 1 2 -2h2", "M4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-5a1 1 0 0 1 1 -1z") }
    val SelectAll by lazy { stroke("SelectAll", "M14 21h1", "M14 3h1", "M19 3a2 2 0 0 1 2 2", "M21 14v1", "M21 19a2 2 0 0 1 -2 2", "M21 9v1", "M3 14v1", "M3 9v1", "M5 21a2 2 0 0 1 -2 -2", "M5 3a2 2 0 0 0 -2 2", "M7 12h10", "M7 16h6", "M7 8h8", "M9 21h1", "M9 3h1") }
    val Search by lazy { stroke("Search", "m21 21l-4.34 -4.34", "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z") }
    val Duplicate by lazy { stroke("Duplicate", "M15 12L15 18", "M12 15L18 15", "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z", "M4 16c-1.1 0 -2 -0.9 -2 -2V4c0 -1.1 0.9 -2 2 -2h10c1.1 0 2 0.9 2 2") }
    val DeleteLine by lazy { stroke("DeleteLine", "M10 5a2 2 0 0 0 -1.344 0.519l-6.328 5.74a1 1 0 0 0 0 1.481l6.328 5.741A2 2 0 0 0 10 19h10a2 2 0 0 0 2 -2V7a2 2 0 0 0 -2 -2z", "m12 9l6 6", "m18 9l-6 6") }
    val Comment by lazy { stroke("Comment", "M22 17a2 2 0 0 1 -2 2H6.828a2 2 0 0 0 -1.414 0.586l-2.202 2.202A0.71 0.71 0 0 1 2 21.286V5a2 2 0 0 1 2 -2h16a2 2 0 0 1 2 2z", "m10 8l-3 3l3 3", "m14 14l3 -3l-3 -3") }
    val ZoomIn by lazy { stroke("ZoomIn", "m14 11l4 -4l4 4", "M18 16V7", "m2 16l4.039 -9.69a0.5 0.5 0 0 1 0.923 0L11 16", "M3.304 13h6.392") }
    val ZoomOut by lazy { stroke("ZoomOut", "m14 12l4 4l4 -4", "M18 16V7", "m2 16l4.039 -9.69a0.5 0.5 0 0 1 0.923 0L11 16", "M3.304 13h6.392") }
    val Undo by lazy { stroke("Undo", "M9 14L4 9l5 -5", "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5a5.5 5.5 0 0 1 -5.5 5.5H11") }
    val Redo by lazy { stroke("Redo", "m15 14l5 -5l-5 -5", "M20 9H9.5A5.5 5.5 0 0 0 4 14.5A5.5 5.5 0 0 0 9.5 20H13") }
    val File by lazy { stroke("File", "M6 22a2 2 0 0 1 -2 -2V4a2 2 0 0 1 2 -2h8a2.4 2.4 0 0 1 1.704 0.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1 -2 2z", "M14 2v5a1 1 0 0 0 1 1h5", "M10 12.5L8 15l2 2.5", "m14 12.5l2 2.5l-2 2.5") }
    val Tools by lazy { stroke("Tools", "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.106 -3.105c0.32 -0.322 0.863 -0.22 0.983 0.218a6 6 0 0 1 -8.259 7.057l-7.91 7.91a1 1 0 0 1 -2.999 -3l7.91 -7.91a6 6 0 0 1 7.057 -8.259c0.438 0.12 0.54 0.662 0.219 0.984z") }
    val Close by lazy { stroke("Close", "M18 6L6 18", "m6 6l12 12") }
    val Reload by lazy { stroke("Reload", "M21 12a9 9 0 1 1 -9 -9c2.52 0 4.93 1 6.74 2.74L21 8", "M21 3v5h-5") }
    val Share by lazy { stroke("Share", "M15 5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M3 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M15 19a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z", "M8.59 13.51L15.42 17.49", "M15.41 6.51L8.59 10.49") }
    val Save by lazy { stroke("Save", "M15.2 3a2 2 0 0 1 1.4 0.6l3.8 3.8a2 2 0 0 1 0.6 1.4V19a2 2 0 0 1 -2 2H5a2 2 0 0 1 -2 -2V5a2 2 0 0 1 2 -2z", "M17 21v-7a1 1 0 0 0 -1 -1H8a1 1 0 0 0 -1 1v7", "M7 3v4a1 1 0 0 0 1 1h7") }
    val Back by lazy { stroke("Back", "m12 19l-7 -7l7 -7", "M19 12H5") }
    val More by lazy { stroke("More", "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M11 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z", "M11 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z") }
    val Monitor by lazy { stroke("Monitor", "M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-16a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2z", "M8 21L16 21", "M12 17L12 21") }
    val Phone by lazy { stroke("Phone", "M8 2h8a2 2 0 0 1 2 2v16a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2v-16a2 2 0 0 1 2 -2z", "M12 18h0.01") }
    val Tablet by lazy { stroke("Tablet", "M6 2h12a2 2 0 0 1 2 2v16a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-16a2 2 0 0 1 2 -2z", "M12 18L12.01 18") }
    val Hammer by lazy { stroke("Hammer", "m15 12l-9.373 9.373a1 1 0 0 1 -3.001 -3L12 9", "m18 15l4 -4", "m21.5 11.5l-1.914 -1.914A2 2 0 0 1 19 8.172v-0.344a2 2 0 0 0 -0.586 -1.414l-1.657 -1.657A6 6 0 0 0 12.516 3H9l1.243 1.243A6 6 0 0 1 12 8.485V10l2 2h1.172a2 2 0 0 1 1.414 0.586L18.5 14.5") }
    val Layers by lazy { stroke("Layers", "M12.83 2.18a2 2 0 0 0 -1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58 -3.9a1 1 0 0 0 0 -1.83z", "M2 12a1 1 0 0 0 0.58 0.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58 -3.9A1 1 0 0 0 22 12", "M2 17a1 1 0 0 0 0.58 0.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58 -3.9A1 1 0 0 0 22 17") }
    val Fingerprint by lazy { stroke("Fingerprint", "M12 10a2 2 0 0 0 -2 2c0 1.02 -0.1 2.51 -0.26 4", "M14 13.12c0 2.38 0 6.38 -1 8.88", "M17.29 21.02c0.12 -0.6 0.43 -2.3 0.5 -3.02", "M2 12a10 10 0 0 1 18 -6", "M2 16h0.01", "M21.8 16c0.2 -2 0.131 -5.354 0 -6", "M5 19.5C5.5 18 6 15 6 12a6 6 0 0 1 0.34 -2", "M8.65 22c0.21 -0.66 0.45 -1.32 0.57 -2", "M9 6.8a6 6 0 0 1 9 5.2v2") }
    val Upload by lazy { stroke("Upload", "M12 3v12", "m17 8l-5 -5l-5 5", "M21 15v4a2 2 0 0 1 -2 2H5a2 2 0 0 1 -2 -2v-4") }
    val Wand by lazy { stroke("Wand", "m21.64 3.64l-1.28 -1.28a1.21 1.21 0 0 0 -1.72 0L2.36 18.64a1.21 1.21 0 0 0 0 1.72l1.28 1.28a1.2 1.2 0 0 0 1.72 0L21.64 5.36a1.2 1.2 0 0 0 0 -1.72", "m14 7l3 3", "M5 6v4", "M19 14v4", "M10 2v2", "M7 8H3", "M21 16h-4", "M11 3H9") }
    val Info by lazy { stroke("Info", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0z", "M12 16v-4", "M12 8h0.01") }
    val Edit by lazy { stroke("Edit", "M12 3H5a2 2 0 0 0 -2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2 -2v-7", "M18.375 2.625a1 1 0 0 1 3 3l-9.013 9.014a2 2 0 0 1 -0.853 0.505l-2.873 0.84a0.5 0.5 0 0 1 -0.62 -0.62l0.84 -2.873a2 2 0 0 1 0.506 -0.852z") }
}
