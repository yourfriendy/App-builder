package com.webapkbuilder.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.webapkbuilder.app.AppViewModel
import com.webapkbuilder.app.IconRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val fieldShape = RoundedCornerShape(16.dp)

@Composable
fun BuildScreen(vm: AppViewModel, actions: ApkActions) {
    val f = vm.form
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { vm.refreshProjects() }

    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) vm.startCrop(uri) }
    val pickZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importZip(uri) }
    val icon by produceState<ImageBitmap?>(null, f.iconUri, f.name) {
        value = withContext(Dispatchers.IO) {
            val src = f.iconUri?.let { IconRenderer.decode(ctx, it, 512) }
            IconRenderer.render(192, f.name.ifBlank { "W" }, src).asImageBitmap()
        }
    }
    var colorTarget by remember { mutableStateOf<String?>(null) }
    val onZip: () -> Unit = { pickZip.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }
    val onLogo: () -> Unit = { pickLogo.launch("image/*") }
    val onColor: (String) -> Unit = { colorTarget = it }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 760.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    HeroHeader("🚀", "Build an app", "Any website or web project becomes a signed APK")
                    FormColumn(vm, icon, onZip, onLogo, onColor)
                }
                Column(
                    Modifier.width(340.dp).fillMaxHeight().statusBarsPadding().verticalScroll(rememberScrollState()).padding(top = 20.dp, end = 20.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    PreviewCard(vm, icon, Modifier.fillMaxWidth(0.62f).align(Alignment.CenterHorizontally))
                    BuildSection(vm, actions)
                }
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                HeroHeader("🚀", "Build an app", "Any website or web project becomes a signed APK")
                Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    PreviewCard(vm, icon, Modifier.fillMaxWidth(0.5f).align(Alignment.CenterHorizontally))
                }
                FormColumn(vm, icon, onZip, onLogo, onColor)
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { BuildSection(vm, actions) }
            }
        }
    }

    colorTarget?.let { target ->
        val title = when (target) { "status" -> "Status bar color"; "nav" -> "Navigation bar color"; else -> "Splash background" }
        val current = when (target) { "status" -> f.statusBarColor; "nav" -> f.navigationBarColor; else -> f.splashColor }
        ColorPickerDialog(title, current, { colorTarget = null }, { hex ->
            when (target) {
                "status" -> f.statusBarColor = hex
                "nav" -> f.navigationBarColor = hex
                else -> f.splashColor = hex
            }
        }, fromIcon = { vm.iconColor() })
    }
    vm.cropSource?.let { bmp -> CropDialog(bmp, { vm.cropSource = null }, { vm.setIconBitmap(it) }) }
}

@Composable
private fun FormColumn(vm: AppViewModel, icon: ImageBitmap?, onZip: () -> Unit, onLogo: () -> Unit, onColor: (String) -> Unit) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SourceCard(vm, onZip)
        IdentityCard(vm, icon, onLogo)
        AppearanceCard(vm, onColor)
        FeaturesCard(vm)
        BehaviorCard(vm)
        AdvancedCard(vm)
    }
}

@Composable
private fun PreviewCard(vm: AppViewModel, icon: ImageBitmap?, modifier: Modifier) {
    val f = vm.form
    val host = if (f.fromProject) (f.project ?: "local project") else f.url.substringAfter("://").substringBefore('/')
    PhonePreview(f.name, host, icon, f.statusBarColor, f.navigationBarColor, f.splashColor, f.splash, f.fullscreen, modifier)
}

@Composable
private fun SourceCard(vm: AppViewModel, onZip: () -> Unit) {
    val f = vm.form
    GlassCard {
        SectionTitle("🌐", "Source", "What should the app show?")
        PillChoice(
            listOf(false to "🌐  Website", true to "📁  Project / ZIP"), f.fromProject,
            { local -> if (local) { vm.refreshProjects(); f.fromProject = true } else vm.useUrlSource() },
        )
        if (!f.fromProject) {
            OutlinedTextField(
                f.url, { vm.onUrlChange(it) }, label = { Text("Website URL") }, singleLine = true, shape = fieldShape,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth(),
            )
        } else {
            var open by remember { mutableStateOf(false) }
            Box {
                Row(
                    Modifier.fillMaxWidth().clip(fieldShape).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)).clickable { open = true }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("📁", fontSize = 22.sp)
                    Column(Modifier.weight(1f)) {
                        Text(f.project ?: "Choose a project", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (f.project == null) "From the IDE or an imported ZIP" else "Runs fully offline inside the app",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("▾", color = MaterialTheme.colorScheme.primary)
                }
                DropdownMenu(open, { open = false }) {
                    vm.projects.forEach { p -> DropdownMenuItem(text = { Text(p) }, onClick = { vm.useProject(p); open = false }) }
                    DropdownMenuItem(text = { Text("📦  Import a ZIP…") }, onClick = { open = false; onZip() })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(if (vm.zipBusy) "Importing…" else "📦 Import ZIP", onZip, enabled = !vm.zipBusy)
                SoftButton("✏️ Open in IDE", { val p = f.project; if (p != null) { vm.tab = 1; vm.enterProject(p) } }, enabled = f.project != null)
            }
            Hint("ZIP files of static sites and Vite, React, Vue or Angular builds (dist folder) work. Up to 80 MB.")
        }
    }
}

@Composable
private fun IdentityCard(vm: AppViewModel, icon: ImageBitmap?, onLogo: () -> Unit) {
    val f = vm.form
    GlassCard {
        SectionTitle("🪪", "Identity", "Logo, name and package")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier.size(84.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onLogo),
                contentAlignment = Alignment.BottomEnd,
            ) {
                if (icon != null) Image(icon, null, Modifier.fillMaxSize())
                Box(Modifier.padding(4.dp).size(26.dp).clip(CircleShape).background(Brand.Violet), contentAlignment = Alignment.Center) {
                    Text("✂", color = Color.White, fontSize = 13.sp)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SoftButton("🖼 Choose logo", onLogo)
                if (f.iconUri != null) {
                    Row {
                        TextButton(onClick = { vm.editCurrentIcon() }) { Text("Re-crop") }
                        TextButton(onClick = { f.iconUri = null }) { Text("Reset") }
                    }
                }
            }
        }
        OutlinedTextField(f.name, { vm.onNameChange(it) }, label = { Text("App name") }, singleLine = true, shape = fieldShape, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            f.packageName, { vm.onPackageChange(it) }, label = { Text("Package name") }, singleLine = true, shape = fieldShape,
            supportingText = { Text("Unique id, e.g. com.webapp.example") }, modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(f.versionName, { f.versionName = it }, label = { Text("Version name") }, singleLine = true, shape = fieldShape, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun AppearanceCard(vm: AppViewModel, onColor: (String) -> Unit) {
    val f = vm.form
    GlassCard {
        SectionTitle("🎨", "Appearance", "System bars, splash and screen")
        ColorField("Status bar color", f.statusBarColor, "Default (system)") { onColor("status") }
        ColorField("Navigation bar color", f.navigationBarColor, "Default (system)") { onColor("nav") }
        SettingRow("Splash screen", "Show logo and name while the page loads", f.splash) { f.splash = it }
        if (f.splash) ColorField("Splash background", f.splashColor, "White") { onColor("splash") }
        Text("Orientation", style = MaterialTheme.typography.titleSmall)
        ChipRow(listOf("auto" to "Auto", "portrait" to "Portrait", "landscape" to "Landscape"), f.orientation) { f.orientation = it }
        SettingRow("Fullscreen", "Hide status and navigation bars", f.fullscreen) { f.fullscreen = it }
        SettingRow("Keep screen on", null, f.keepScreenOn) { f.keepScreenOn = it }
        SettingRow("Block screenshots", "Also hides the app in the recents screen", f.secure) { f.secure = it }
    }
}

private class Feature(val emoji: String, val title: String, val on: Boolean, val tint: Color, val set: (Boolean) -> Unit)

@Composable
private fun FeaturesCard(vm: AppViewModel) {
    val f = vm.form
    GlassCard {
        SectionTitle("🔐", "Permissions & features", "Declared in the app, asked when a page needs them")
        val tiles = listOf(
            Feature("🔔", "Notifications", f.notifications, Brand.Violet) { f.notifications = it },
            Feature("📥", "Downloads & files", f.downloads, Brand.Cyan) { f.downloads = it },
            Feature("📷", "Camera", f.camera, Brand.Pink) { f.camera = it },
            Feature("🎙️", "Microphone", f.microphone, Brand.Amber) { f.microphone = it },
            Feature("📍", "Location", f.location, Brand.Mint) { f.location = it },
            Feature("📳", "Vibration", f.vibrate, Brand.Coral) { f.vibrate = it },
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cols = if (maxWidth > 520.dp) 3 else 2
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.chunked(cols).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { t -> FeatureTile(t.emoji, t.title, t.on, t.set, Modifier.weight(1f), t.tint) }
                        repeat(cols - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton("Select all", { f.setAllPermissions(true) }, enabled = !f.allPermissions)
            SoftButton("Clear all", { f.setAllPermissions(false) })
        }
        if (f.downloads) {
            SettingRow("Ask name and folder before downloading", "A popup lets the user rename the file and pick Downloads, Documents or any folder", f.askDownload) { f.askDownload = it }
        }
        Hint("Internet access is always included.")
    }
}

@Composable
private fun BehaviorCard(vm: AppViewModel) {
    val f = vm.form
    GlassCard {
        SectionTitle("⚙️", "Behavior")
        SettingRow("Pull to refresh", null, f.pullToRefresh) { f.pullToRefresh = it }
        SettingRow("Desktop site", "Request the desktop version of pages", f.desktopMode) { f.desktopMode = it }
        SettingRow("Open other websites in browser", "Links outside the app's own domain leave the app", f.openExternal) { f.openExternal = it }
        SettingRow("Allow zoom", null, f.zoom) { f.zoom = it }
        SettingRow("JavaScript", null, f.javascript) { f.javascript = it }
    }
}

@Composable
private fun AdvancedCard(vm: AppViewModel) {
    val f = vm.form
    var open by remember { mutableStateOf(false) }
    GlassCard {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionTitle("🧪", "Advanced", "Domains, user agent, custom CSS and JavaScript") }
            Text(if (open) "▴" else "▾", color = MaterialTheme.colorScheme.primary)
        }
        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    f.extraHosts, { f.extraHosts = it }, label = { Text("Extra domains kept inside the app") }, shape = fieldShape, modifier = Modifier.fillMaxWidth(),
                    supportingText = { Text("Comma separated, e.g. accounts.example.com") },
                )
                OutlinedTextField(f.userAgent, { f.userAgent = it }, label = { Text("Custom user agent") }, shape = fieldShape, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    f.injectCss, { f.injectCss = it }, label = { Text("Custom CSS (every page)") }, minLines = 3, shape = fieldShape,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    f.injectJs, { f.injectJs = it }, label = { Text("Custom JavaScript (after load)") }, minLines = 3, shape = fieldShape,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun BuildSection(vm: AppViewModel, actions: ApkActions) {
    GradientButton(if (vm.building) "Building…" else "🚀  Build APK", { vm.build() }, enabled = !vm.building, loading = vm.building)
    if (vm.log.isNotEmpty()) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF0E0D1F)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            vm.log.forEach { Text("› $it", color = if (it.startsWith("Build failed")) Brand.Coral else Brand.Mint, fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
        }
    }
    val result = vm.result
    if (result != null) ApkCard(result, actions)
}
