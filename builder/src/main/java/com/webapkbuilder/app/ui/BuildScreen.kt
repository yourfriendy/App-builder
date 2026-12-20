package com.webapkbuilder.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.webapkbuilder.app.AppViewModel
import com.webapkbuilder.app.IconRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun BuildScreen(vm: AppViewModel, actions: ApkActions) {
    val f = vm.form
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { vm.refreshProjects() }

    val pickIcon = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) f.iconUri = uri }
    val icon by produceState<ImageBitmap?>(null, f.iconUri, f.name) {
        value = withContext(Dispatchers.IO) {
            val src = f.iconUri?.let { IconRenderer.decode(ctx, it, 512) }
            IconRenderer.render(192, f.name.ifBlank { "W" }, src).asImageBitmap()
        }
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Section("Source") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !f.fromProject, onClick = { vm.useUrlSource() }, label = { Text("Website URL") })
                FilterChip(selected = f.fromProject, onClick = { vm.refreshProjects(); f.fromProject = true }, label = { Text("IDE project") })
            }
            if (!f.fromProject) {
                OutlinedTextField(
                    f.url, { vm.onUrlChange(it) }, label = { Text("Website URL") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth(),
                )
            } else {
                var open by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text(f.project ?: "Choose a project…") }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    if (vm.projects.isEmpty()) DropdownMenuItem(text = { Text("No projects yet. Create one in the IDE tab.") }, onClick = { open = false })
                    vm.projects.forEach { p -> DropdownMenuItem(text = { Text(p) }, onClick = { vm.useProject(p); open = false }) }
                }
                Text(
                    "The project's files are bundled into the app and run fully offline.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Section("App") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                icon?.let { Image(it, null, Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = { pickIcon.launch("image/*") }) { Text("Choose icon") }
                    if (f.iconUri != null) TextButton(onClick = { f.iconUri = null }) { Text("Use generated icon") }
                }
            }
            OutlinedTextField(f.name, { vm.onNameChange(it) }, label = { Text("App name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                f.packageName, { vm.onPackageChange(it) }, label = { Text("Package name") }, singleLine = true,
                supportingText = { Text("Unique id, e.g. com.webapp.example") }, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(f.versionName, { f.versionName = it }, label = { Text("Version name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }

        Section("Permissions") {
            SettingSwitch("Allow all", "Declare every permission below", f.allPermissions) { f.setAllPermissions(it) }
            HorizontalDivider()
            SettingSwitch("Notifications", "Web Notification API shown as Android notifications", f.notifications) { f.notifications = it }
            SettingSwitch("Downloads & files", "Download manager, blob/data downloads, storage access", f.downloads) { f.downloads = it }
            SettingSwitch("Camera", "Video calls, QR scanners, photo capture", f.camera) { f.camera = it }
            SettingSwitch("Microphone", "Voice and video calls, recording", f.microphone) { f.microphone = it }
            SettingSwitch("Location", "Maps and geolocation", f.location) { f.location = it }
            SettingSwitch("Vibration", null, f.vibrate) { f.vibrate = it }
            Text(
                "Permissions are declared in the app and asked for when a page needs them, like in a browser. Internet access is always included.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Section("Behavior") {
            SettingSwitch("Pull to refresh", null, f.pullToRefresh) { f.pullToRefresh = it }
            SettingSwitch("Fullscreen", "Hide status and navigation bars", f.fullscreen) { f.fullscreen = it }
            SettingSwitch("Keep screen on", null, f.keepScreenOn) { f.keepScreenOn = it }
            SettingSwitch("Allow zoom", null, f.zoom) { f.zoom = it }
            SettingSwitch("Desktop site", "Request the desktop version of pages", f.desktopMode) { f.desktopMode = it }
            SettingSwitch("Open other websites in browser", "Links outside the app's own domain leave the app", f.openExternal) { f.openExternal = it }
            SettingSwitch("JavaScript", null, f.javascript) { f.javascript = it }
            Text("Orientation", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("auto" to "Auto", "portrait" to "Portrait", "landscape" to "Landscape").forEach { (k, label) ->
                    FilterChip(selected = f.orientation == k, onClick = { f.orientation = k }, label = { Text(label) })
                }
            }
        }

        var advanced by remember { mutableStateOf(false) }
        Section("Advanced") {
            TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) "Hide advanced options" else "Show advanced options") }
            if (advanced) {
                OutlinedTextField(
                    f.extraHosts, { f.extraHosts = it }, label = { Text("Extra domains kept inside the app") }, modifier = Modifier.fillMaxWidth(),
                    supportingText = { Text("Comma separated, e.g. accounts.example.com, cdn.example.com") },
                )
                OutlinedTextField(f.userAgent, { f.userAgent = it }, label = { Text("Custom user agent") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(f.statusBarColor, { f.statusBarColor = it }, label = { Text("Status bar color (#RRGGBB)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    f.injectCss, { f.injectCss = it }, label = { Text("Custom CSS (injected into every page)") }, minLines = 3,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    f.injectJs, { f.injectJs = it }, label = { Text("Custom JavaScript (runs after each page loads)") }, minLines = 3,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Button(onClick = { vm.build() }, enabled = !vm.building, modifier = Modifier.fillMaxWidth()) {
            if (vm.building) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("  Building…")
            } else Text("Build APK")
        }

        if (vm.log.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    vm.log.forEach { Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
                }
            }
        }
        vm.result?.let { ApkCard(it, actions) }
    }
}
