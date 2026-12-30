package com.webapkbuilder.app.ui

import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.webapkbuilder.app.ApkInfo
import com.webapkbuilder.app.AppViewModel
import java.io.File
import java.text.DateFormat
import java.util.Date

class ApkActions(
    val install: (File) -> Unit,
    val share: (File) -> Unit,
    val saveAs: (File) -> Unit,
    val delete: ((File) -> Unit)?,
    /** second argument: open the app's code in the Studio instead of its settings */
    val edit: ((ApkInfo, Boolean) -> Unit)? = null,
)

@Composable
fun ApkCard(apk: ApkInfo, actions: ApkActions) {
    var confirmDelete by remember { mutableStateOf(false) }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)).background(Brand.hero), contentAlignment = Alignment.Center) {
                val icon = apk.icon
                if (icon != null) Image(icon, null, Modifier.size(58.dp)) else Icon(Ico.Package, null, Modifier.size(28.dp), tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(apk.label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(apk.packageName, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                Text(
                    "v${apk.versionName} · ${apk.sizeKb} KB · ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(apk.modified))}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val signer = apk.signer
        if (signer != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Ico.Fingerprint, null, Modifier.size(15.dp), tint = Brand.Mint)
                Hint("Signature ${signer.take(16).uppercase().chunked(4).joinToString(" ")}")
            }
        }
        GradientButton("Install", { actions.install(apk.file) }, icon = Ico.Download)
        val edit = actions.edit
        if (edit != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton("Edit & rebuild", { edit(apk, false) }, Modifier.weight(1f), icon = Ico.Edit)
                if (apk.local) SoftButton("Edit code", { edit(apk, true) }, Modifier.weight(1f), icon = Ico.Code)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton("Share", { actions.share(apk.file) }, Modifier.weight(1f), icon = Ico.Share)
            SoftButton("Save as…", { actions.saveAs(apk.file) }, Modifier.weight(1f), icon = Ico.Save)
            if (actions.delete != null) SoftButton("", { confirmDelete = true }, icon = Ico.Trash)
        }
    }
    if (confirmDelete) ConfirmDialog("Delete APK?", apk.file.name, "Delete", { confirmDelete = false }) { actions.delete?.invoke(apk.file) }
}

@Composable
fun ApksScreen(vm: AppViewModel, actions: ApkActions, onExportKey: () -> Unit, onImportKey: () -> Unit) {
    LaunchedEffect(Unit) { vm.refreshApks() }
    var confirmImport by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { HeroHeader(Ico.Layers, "My APKs", "${vm.apks.size} app(s) built on this phone") }
        item { Box(Modifier.padding(horizontal = 14.dp)) { UpdateCard(vm) } }
        item { Box(Modifier.padding(horizontal = 14.dp)) { AddonsCard(vm) } }
        if (vm.apks.isEmpty()) item {
            Box(Modifier.padding(horizontal = 14.dp)) {
                GlassCard {
                    Text("Nothing here yet", style = MaterialTheme.typography.titleMedium)
                    Hint("Build your first app in the Build tab.")
                    SoftButton("Start building", { vm.tab = 0 })
                }
            }
        }
        items(vm.apks, key = { it.file.path }) { Box(Modifier.padding(horizontal = 14.dp)) { ApkCard(it, actions) } }
        item {
            Box(Modifier.padding(horizontal = 14.dp)) {
                GlassCard {
                    SectionTitle(Ico.Key, "Signing key", "Back it up to keep updating your apps")
                    Hint("Every app you build is signed with the key stored on this phone. To update an installed app it must be signed with the same key.")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton("Export key", onExportKey, Modifier.weight(1f))
                        SoftButton("Import key", { confirmImport = true }, Modifier.weight(1f))
                    }
                }
            }
        }
    }
    StatusScrim(list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 30)
    }
    if (confirmImport) ConfirmDialog(
        "Replace signing key?", "Apps you build afterwards use the imported key. Apps already installed with the old key can only be updated after uninstalling them.",
        "Choose file", { confirmImport = false }, onImportKey,
    )
}

@Composable
private fun UpdateCard(vm: AppViewModel) {
    GlassCard(accent = if (vm.updateAvailable) Brand.action else null) {
        SectionTitle(if (vm.updateAvailable) Ico.Verified else Ico.Refresh, "App updates", "Installed version ${vm.installedVersion}")
        if (vm.updateStatus.isNotEmpty()) Hint(vm.updateStatus)
        val latest = vm.latest
        if (vm.updateAvailable && latest != null && latest.notes.isNotBlank()) Hint(latest.notes.take(400))
        if (vm.updateBusy && vm.updateProgress > 0f) LinearProgressIndicator(progress = { vm.updateProgress }, modifier = Modifier.fillMaxWidth())
        if (vm.updateAvailable) GradientButton("Download & install", { vm.downloadAndInstallUpdate() }, enabled = !vm.updateBusy, loading = vm.updateBusy)
        SoftButton("Check for updates", { vm.checkForUpdates(silent = false) }, enabled = !vm.updateBusy)
    }
}
