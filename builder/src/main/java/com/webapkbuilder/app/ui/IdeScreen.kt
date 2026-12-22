package com.webapkbuilder.app.ui

import android.annotation.SuppressLint
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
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
    val pickZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importZip(uri, openInIde = true) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { HeroHeader("🧑‍💻", "Studio", "Write, import and preview web projects") }
        item {
            Column(Modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientButton("＋  New project", { creating = true })
                GradientButton(
                    if (vm.zipBusy) "Importing…" else "📦  Import ZIP project",
                    { pickZip.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
                    enabled = !vm.zipBusy, loading = vm.zipBusy, brush = Brand.hero,
                )
                Hint("HTML sites, Vite, React, Vue and Angular builds all work. Everything stays on this phone.")
            }
        }
        items(vm.projects, key = { it }) { p ->
            Box(Modifier.padding(horizontal = 14.dp)) {
                GlassCard(Modifier.clip(RoundedCornerShape(26.dp)).clickable { vm.enterProject(p) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Brand.hero), contentAlignment = Alignment.Center) { Text("🌍", fontSize = 22.sp) }
                        Column(Modifier.weight(1f)) {
                            Text(p, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Hint("Tap to edit")
                        }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New project") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Project name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
    var browse by remember { mutableStateOf(false) }
    val exportZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val p = vm.openProject
        if (uri != null && p != null) vm.exportZip(p, uri)
    }
    val project = vm.openProject ?: return
    val path = vm.openPath

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.closeProject() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to projects") }
            Column(Modifier.weight(1f).clickable { browse = true }) {
                Text(project, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text((path ?: "No file") + if (vm.dirty) " •" else "", style = MaterialTheme.typography.titleSmall)
            }
            IconButton(onClick = { filesMenu = true }) { Icon(Icons.Default.Menu, "Files") }
            IconButton(onClick = { vm.save() }, enabled = vm.dirty) { Icon(Icons.Default.Done, "Save") }
            IconButton(onClick = { vm.save(); preview = true }) { Icon(Icons.Default.PlayArrow, "Preview") }
            IconButton(onClick = { vm.buildCurrentProject() }) { Icon(Icons.Default.Build, "Build APK") }
            DropdownMenu(expanded = filesMenu, onDismissRequest = { filesMenu = false }) {
                DropdownMenuItem(text = { Text("Browse files…") }, onClick = { filesMenu = false; browse = true })
                DropdownMenuItem(text = { Text("Export project as ZIP…") }, onClick = { filesMenu = false; vm.save(); exportZip.launch("$project.zip") })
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
        } else if (!vm.editable) {
            Column(Modifier.padding(20.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🗂", fontSize = 40.sp)
                Text(vm.fileNote, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            CodeEditor(vm.editor, path.substringAfterLast('.', ""), { vm.onEdit(it) }, Modifier.weight(1f))
            SymbolBar(vm.editor) { vm.onEdit(it) }
        }
    }

    if (browse) FileBrowserDialog(vm.projectFiles, path, { browse = false }) { vm.openFile(it) }
    if (newFile) PromptDialog("New file", "Name, e.g. about.html or js/utils.js", "", "Create", { newFile = false }) { vm.newFile(it) }
    if (rename && path != null) PromptDialog("Rename file", "New name", path, "Rename", { rename = false }) { vm.renameCurrentFile(it) }
    if (delete && path != null) ConfirmDialog("Delete file?", path, "Delete", { delete = false }) { vm.deleteCurrentFile() }
    if (preview) PreviewDialog(vm.store.dir(project), if (path != null && path.endsWith(".html")) path else "index.html") { preview = false }
}

@Composable
private fun FileBrowserDialog(files: List<String>, current: String?, onDismiss: () -> Unit, onOpen: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = files.filter { it.contains(query, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Files (${files.size})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(query, { query = it }, label = { Text("Search") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(shown, key = { it }) { f ->
                        val dir = f.substringBeforeLast('/', "")
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(if (f == current) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable { onOpen(f); onDismiss() }.padding(10.dp),
                        ) {
                            Text(f.substringAfterLast('/'), style = MaterialTheme.typography.bodyLarge)
                            if (dir.isNotEmpty()) Hint(dir)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** Same behaviour as the generated app: the project is served at the site root, unknown routes fall back to index.html. */
private class ProjectPathHandler(private val dir: File) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse? {
        var p = path.trimStart('/').substringBefore('?').substringBefore('#')
        if (p.split('/').any { it == ".." }) return null
        if (p.isEmpty() || p.endsWith("/")) p += "index.html"
        var f = File(dir, p)
        if (f.isDirectory) f = File(f, "index.html")
        if (!f.isFile && !p.substringAfterLast('/').contains('.')) f = File(dir, "index.html")
        if (!f.isFile) return WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), "Not found".byteInputStream())
        val mime = when (f.extension.lowercase()) {
            "html", "htm" -> "text/html"
            "js", "mjs" -> "application/javascript"
            "css" -> "text/css"
            "json" -> "application/json"
            "svg" -> "image/svg+xml"
            "wasm" -> "application/wasm"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "application/octet-stream"
        }
        return WebResourceResponse(mime, "utf-8", f.inputStream())
    }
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
                        val loader = WebViewAssetLoader.Builder().addPathHandler("/", ProjectPathHandler(dir)).build()
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
                                    request?.let { loader.shouldInterceptRequest(it.url) }
                            }
                            loadUrl("https://appassets.androidplatform.net/$start")
                        }
                    },
                    onRelease = { it.destroy() },
                )
            }
        }
    }
}
