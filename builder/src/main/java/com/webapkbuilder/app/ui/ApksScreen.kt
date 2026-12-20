package com.webapkbuilder.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
)

@Composable
fun ApkCard(apk: ApkInfo, actions: ApkActions) {
    var confirmDelete by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                apk.icon?.let { Image(it, null, Modifier.size(48.dp)) }
                Column(Modifier.weight(1f)) {
                    Text(apk.label, style = MaterialTheme.typography.titleMedium)
                    Text(apk.packageName, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "v${apk.versionName} · ${apk.sizeKb} KB · ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(apk.modified))}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { actions.install(apk.file) }) { Text("Install") }
                OutlinedButton(onClick = { actions.share(apk.file) }) { Text("Share") }
                OutlinedButton(onClick = { actions.saveAs(apk.file) }) { Text("Save as…") }
                if (actions.delete != null) TextButton(onClick = { confirmDelete = true }) { Text("Delete") }
            }
        }
    }
    if (confirmDelete) ConfirmDialog("Delete APK?", apk.file.name, "Delete", { confirmDelete = false }) { actions.delete?.invoke(apk.file) }
}

@Composable
fun ApksScreen(vm: AppViewModel, actions: ApkActions, onExportKey: () -> Unit, onImportKey: () -> Unit) {
    LaunchedEffect(Unit) { vm.refreshApks() }
    var confirmImport by remember { mutableStateOf(false) }
    LazyColumn(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (vm.apks.isEmpty()) item {
            Text("No APKs yet. Build one in the Build tab.", style = MaterialTheme.typography.bodyMedium)
        }
        item { UpdateCard(vm) }
        items(vm.apks, key = { it.file.path }) { ApkCard(it, actions) }
        item {
            Section("Signing key") {
                Text(
                    "Every app is signed with the key stored on this phone. To update an app you built earlier, it must be signed with the same key, " +
                        "so export it as a backup (it also works with the GitHub Actions workflow).",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onExportKey) { Text("Export key") }
                    OutlinedButton(onClick = { confirmImport = true }) { Text("Import key") }
                }
            }
        }
    }
    if (confirmImport) ConfirmDialog(
        "Replace signing key?", "Apps you build afterwards use the imported key. Apps already installed with the old key can only be updated after uninstalling them.",
        "Choose file", { confirmImport = false }, onImportKey,
    )
}

@Composable
private fun UpdateCard(vm: AppViewModel) {
    Section("App updates") {
        Text("Installed version ${vm.installedVersion}", style = MaterialTheme.typography.bodyMedium)
        if (vm.updateStatus.isNotEmpty()) Text(vm.updateStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val latest = vm.latest
        if (vm.updateAvailable && latest != null && latest.notes.isNotBlank()) {
            Text(latest.notes.take(400), style = MaterialTheme.typography.bodySmall)
        }
        if (vm.updateBusy && vm.updateProgress > 0f) LinearProgressIndicator(progress = { vm.updateProgress }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.checkForUpdates(silent = false) }, enabled = !vm.updateBusy) { Text("Check for updates") }
            if (vm.updateAvailable) Button(onClick = { vm.downloadAndInstallUpdate() }, enabled = !vm.updateBusy) { Text("Download & install") }
        }
    }
}
