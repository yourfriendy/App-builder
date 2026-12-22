package com.webapkbuilder.app.ui

import androidx.compose.material3.Icon
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A phone mock-up that mirrors the chosen icon, name, status bar, navigation bar and splash colors. Tap to switch screens. */
@Composable
fun PhonePreview(
    name: String, host: String, icon: ImageBitmap?, statusColor: String, navColor: String, splashColor: String,
    splash: Boolean, fullscreen: Boolean, modifier: Modifier = Modifier,
) {
    var showSplash by remember { mutableStateOf(true) }
    val status = parseHex(statusColor) ?: Color(0xFF1B1B22)
    val nav = parseHex(navColor) ?: Color(0xFF1B1B22)
    val splashBg = parseHex(splashColor) ?: Color.White
    val onStatus = if (isLight(status)) Color(0xFF111111) else Color.White
    val onNav = if (isLight(nav)) Color(0xFF111111) else Color.White
    val screen = if (splash && showSplash) "splash" else "page"

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(9f / 18.5f).clip(RoundedCornerShape(30.dp)).background(Color(0xFF0E0E14)).padding(5.dp)
                .clip(RoundedCornerShape(26.dp)).clickable(enabled = splash) { showSplash = !showSplash },
        ) {
            Column(Modifier.fillMaxSize()) {
                if (!fullscreen) {
                    Row(Modifier.fillMaxWidth().background(status).padding(horizontal = 14.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("9:41", color = onStatus, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Box(Modifier.size(width = 14.dp, height = 7.dp).clip(RoundedCornerShape(2.dp)).border(1.dp, onStatus, RoundedCornerShape(2.dp)).padding(1.5.dp).background(onStatus))
                    }
                }
                Crossfade(screen, Modifier.weight(1f).fillMaxWidth(), label = "screen") { which ->
                    if (which == "splash") {
                        val fg = if (isLight(splashBg)) Color(0xFF222222) else Color.White
                        Column(Modifier.fillMaxSize().background(splashBg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            if (icon != null) Image(icon, null, Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)))
                            Text(name.ifBlank { "My App" }, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    } else {
                        Column(Modifier.fillMaxSize().background(Color(0xFFF7F7FB)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(host.ifBlank { "your-site.com" }, color = Color(0xFF222222), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Box(Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(10.dp)).background(Brand.hero))
                            repeat(4) { i -> Box(Modifier.fillMaxWidth(if (i % 2 == 0) 1f else 0.7f).height(9.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFFDADAEA))) }
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                repeat(2) { Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFE6E1FF))) }
                            }
                        }
                    }
                }
                if (!fullscreen) {
                    Row(Modifier.fillMaxWidth().background(nav).padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Ico.Back, null, Modifier.size(11.dp), tint = onNav)
                        Box(Modifier.size(9.dp).clip(CircleShape).border(1.2.dp, onNav, CircleShape))
                        Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).border(1.2.dp, onNav, RoundedCornerShape(2.dp)))
                    }
                }
            }
        }
        if (splash) Text("Tap to switch splash / app", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}
