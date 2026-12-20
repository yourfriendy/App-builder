package com.webapkbuilder.app.ui

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.webkit.WebViewAssetLoader
import com.webapkbuilder.app.AppViewModel
import com.webapkbuilder.app.ProjectTemplate
import java.io.File

@Composable
fun IdeScreen(vm: AppViewModel) {
    LaunchedEffect(Unit) { vm.refreshProjects() }
    if (vm.openProject == null) ProjectList(vm) else EditorPane(vm)
}

@Composable
private fun ProjectList(vm: AppViewModel) {
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Write a website or web app in HTML, CSS and JavaScript, preview it, and build it into an APK entirely on this phone.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, null); Text("  New project")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.projects, key = { it }) { p ->
                Card(Modifier.fillMaxWidth().clickable { vm.enterProject(p) }) {
                    Row(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { deleting = p }) { Icon(Icons.Default.Delete, "Delete project") }
                    }
                }
            }
        }
    }
    if (creating) NewProjectDialog({ creating = false }) { name, tpl -> vm.createProject(name, tpl) }
    deleting?.let { p -> ConfirmDialog("Delete project?", "\"$p\" and all of its files will be deleted.", "Delete", { deleting = null }) { vm.deleteProject(p) } }
}

@Composable
private fun NewProjectDialog(onDismiss: () -> Unit, onCreate: (String, ProjectTemplate) -> Unit) {
    var name by remember { mutableStateOf("") }
    var tpl by remember { mutableStateOf(ProjectTemplate.STARTER) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New project") },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(name, { name = it }, label = { Text("Project name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.clickable { tpl = ProjectTemplate.STARTER }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(tpl == ProjectTemplate.STARTER, { tpl = ProjectTemplate.STARTER }); Text("Starter (HTML, CSS, JS demo)")
                }
                Row(Modifier.clickable { tpl = ProjectTemplate.BLANK }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(tpl == ProjectTemplate.BLANK, { tpl = ProjectTemplate.BLANK }); Text("Blank page")
                }
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name, tpl); onDismiss() }) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun EditorPane(vm: AppViewModel) {
    var filesMenu by remember { mutableStateOf(false) }
    var newFile by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    val project = vm.openProject ?: return
    val path = vm.openPath

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.closeProject() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to projects") }
            Column(Modifier.weight(1f).clickable { filesMenu = true }) {
                Text(project, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text((path ?: "No file") + if (vm.dirty) " •" else "", style = MaterialTheme.typography.titleSmall)
            }
            IconButton(onClick = { filesMenu = true }) { Icon(Icons.Default.Menu, "Files") }
            IconButton(onClick = { vm.save() }, enabled = vm.dirty) { Icon(Icons.Default.Done, "Save") }
            IconButton(onClick = { vm.save(); preview = true }) { Icon(Icons.Default.PlayArrow, "Preview") }
            IconButton(onClick = { vm.buildCurrentProject() }) { Icon(Icons.Default.Build, "Build APK") }
            DropdownMenu(expanded = filesMenu, onDismissRequest = { filesMenu = false }) {
                vm.projectFiles.forEach { f ->
                    DropdownMenuItem(text = { Text(f + if (f == path) "  ✓" else "") }, onClick = { filesMenu = false; vm.openFile(f) })
                }
                HorizontalDivider()
                DropdownMenuItem(text = { Text("New file…") }, onClick = { filesMenu = false; newFile = true })
                if (path != null) {
                    DropdownMenuItem(text = { Text("Rename current file…") }, onClick = { filesMenu = false; rename = true })
                    DropdownMenuItem(text = { Text("Delete current file") }, onClick = { filesMenu = false; delete = true })
                }
            }
        }
        HorizontalDivider()
        if (path == null) {
            Text("This project has no files. Open the file menu to add one.", Modifier.padding(16.dp))
        } else {
            CodeEditor(vm.editor, path.substringAfterLast('.', ""), { vm.onEdit(it) }, Modifier.weight(1f))
            SymbolBar(vm.editor) { vm.onEdit(it) }
        }
    }

    if (newFile) PromptDialog("New file", "Name, e.g. about.html or js/utils.js", "", "Create", { newFile = false }) { vm.newFile(it) }
    if (rename && path != null) PromptDialog("Rename file", "New name", path, "Rename", { rename = false }) { vm.renameCurrentFile(it) }
    if (delete && path != null) ConfirmDialog("Delete file?", path, "Delete", { delete = false }) { vm.deleteCurrentFile() }
    if (preview) PreviewDialog(vm.store.dir(project), if (path != null && path.endsWith(".html")) path else "index.html") { preview = false }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PreviewDialog(dir: File, start: String, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("  Preview", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Close preview") }
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val loader = WebViewAssetLoader.Builder()
                            .addPathHandler("/www/", WebViewAssetLoader.InternalStoragePathHandler(ctx, dir))
                            .build()
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
                                    request?.let { loader.shouldInterceptRequest(it.url) }
                            }
                            loadUrl("https://appassets.androidplatform.net/www/$start")
                        }
                    },
                    onRelease = { it.destroy() },
                )
            }
        }
    }
}
