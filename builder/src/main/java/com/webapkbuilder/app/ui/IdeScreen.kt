package com.webapkbuilder.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.webapkbuilder.app.AppViewModel
import com.webapkbuilder.app.ProjectTemplate

private fun copyToClipboard(ctx: Context, text: String, vm: AppViewModel) {
    try {
        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("code", text))
        vm.message = "Copied"
    } catch (e: RuntimeException) {
        vm.message = "Too large to copy"
    }
}

private fun clipboardText(ctx: Context): String =
    ctx.getSystemService(ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString() ?: ""

@Composable
fun IdeScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { vm.refreshProjects() }
    if (vm.openProject == null) ProjectList(vm) else EditorPane(vm)

    vm.previewProject?.let { p ->
        val path = vm.openPath
        val start = if (vm.openProject == p && path != null && path.endsWith(".html")) path else "index.html"
        PreviewDialog(vm.store.dir(p), start, { vm.previewProject = null }) { errors ->
            vm.previewProject = null
            if (vm.openProject != p) vm.enterProject(p)
            vm.aiPrompt = "Fix these errors from the browser console:\n$errors"
            vm.aiOpen = true
        }
    }
    if (vm.aiOpen && vm.openProject != null) AiDialog(vm) { copyToClipboard(ctx, it, vm) }
}

@Composable
private fun ActionTile(icon: ImageVector, title: String, subtitle: String, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconBadge(icon, tint = tint, size = 42)
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun ProjectList(vm: AppViewModel) {
    val ctx = LocalContext.current
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    val pickZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importZip(uri, openInIde = true) }
    val list = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { HeroHeader(Ico.Code, "Studio", "Code, preview and ship web apps") }
            item {
                Column(Modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActionTile(Ico.Paste, "Paste code", "Preview it instantly", Brand.Accent, Modifier.weight(1f)) { vm.createFromPaste(clipboardText(ctx)) }
                        ActionTile(Ico.Archive, if (vm.zipBusy) "Importing…" else "Import ZIP", "Full web projects", Brand.Teal, Modifier.weight(1f)) {
                            if (!vm.zipBusy) pickZip.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActionTile(Ico.Sparkles, "Build with AI", "Describe your idea", Brand.Amber, Modifier.weight(1f)) {
                            vm.createProject(vm.store.uniqueName("ai-app"), ProjectTemplate.BLANK)
                            vm.aiPrompt = "Create a beautiful, mobile friendly app in this single file: "
                            vm.aiOpen = true
                        }
                        ActionTile(Ico.Plus, "New project", "Blank or starter", Brand.Mint, Modifier.weight(1f)) { creating = true }
                    }
                }
            }
            if (vm.projects.isNotEmpty()) item { Text("Your projects", Modifier.padding(start = 18.dp, top = 4.dp), style = MaterialTheme.typography.titleMedium) }
            items(vm.projects, key = { it }) { p ->
                Box(Modifier.padding(horizontal = 14.dp)) {
                    GlassCard {
                        Row(Modifier.clickable { vm.enterProject(p) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(Brand.hero), contentAlignment = Alignment.Center) {
                                Text(p.take(1).uppercase(), color = Color.White, style = MaterialTheme.typography.titleLarge)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(p, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                Hint("Tap to edit")
                            }
                            IconButton(onClick = { deleting = p }) { Icon(Ico.Trash, "Delete project", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoftButton("Preview", { vm.preview(p) }, Modifier.weight(1f), icon = Ico.Play)
                            SoftButton("Edit", { vm.enterProject(p) }, Modifier.weight(1f), icon = Ico.Pencil)
                            SoftButton("Build", { vm.useProject(p); vm.buildStep = 0; vm.tab = 0 }, Modifier.weight(1f), icon = Ico.Hammer)
                        }
                    }
                }
            }
        }
        StatusScrim(list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 30)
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
                Row(Modifier.clickable { tpl = ProjectTemplate.PYTHON }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(tpl == ProjectTemplate.PYTHON, { tpl = ProjectTemplate.PYTHON }); Text("Python backend + database")
                }
                Row(Modifier.clickable { tpl = ProjectTemplate.PHP }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(tpl == ProjectTemplate.PHP, { tpl = ProjectTemplate.PHP }); Text("PHP backend + database")
                }
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name, tpl); onDismiss() }) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private class Tool(val icon: ImageVector, val title: String, val run: () -> Unit)

@Composable
private fun ToolsDialog(vm: AppViewModel, onFind: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    fun selected() = vm.editor.text.substring(vm.editor.selection.min, vm.editor.selection.max)
    var confirmClear by remember { mutableStateOf(false) }
    val tools = listOf(
        Tool(Ico.Copy, "Copy all") { copyToClipboard(ctx, vm.editor.text, vm) },
        Tool(Ico.Paste, "Paste") { val t = clipboardText(ctx); if (t.isEmpty()) vm.message = "The clipboard is empty" else vm.insertText(t) },
        Tool(Ico.Scissors, "Cut") { val s = selected(); if (s.isEmpty()) vm.message = "Select some text first" else { copyToClipboard(ctx, s, vm); vm.insertText("") } },
        Tool(Ico.CopyText, "Copy selection") { val s = selected(); if (s.isEmpty()) vm.message = "Select some text first" else copyToClipboard(ctx, s, vm) },
        Tool(Ico.Replace, "Paste over file") { val t = clipboardText(ctx); if (t.isEmpty()) vm.message = "The clipboard is empty" else vm.replaceAllText(t) },
        Tool(Ico.SelectAll, "Select all") { vm.onEdit(vm.editor.copy(selection = androidx.compose.ui.text.TextRange(0, vm.editor.text.length))) },
        Tool(Ico.Search, "Find & replace") { onFind() },
        Tool(Ico.Duplicate, "Duplicate line") { vm.duplicateLine() },
        Tool(Ico.DeleteLine, "Delete line") { vm.deleteLine() },
        Tool(Ico.Comment, "Comment") { vm.toggleComment() },
        Tool(Ico.ZoomIn, "Bigger text") { vm.fontSize = (vm.fontSize + 1).coerceAtMost(22) },
        Tool(Ico.ZoomOut, "Smaller text") { vm.fontSize = (vm.fontSize - 1).coerceAtLeast(9) },
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Code tools") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tools.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { t ->
                            Column(
                                Modifier.weight(1f).height(76.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { t.run(); onDismiss() }.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(t.icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(6.dp))
                                Text(t.title, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                }
                TextButton(onClick = { confirmClear = true }) { Text("Clear the whole file", color = Brand.Coral) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
    if (confirmClear) ConfirmDialog("Clear file?", "You can bring it back with Undo.", "Clear", { confirmClear = false }) { vm.replaceAllText(""); onDismiss() }
}

@Composable
private fun FindBar(vm: AppViewModel, focus: FocusRequester, onClose: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(query, { query = it }, label = { Text("Find") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(replacement, { replacement = it }, label = { Text("Replace") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SoftButton("Next", { if (vm.findNext(query)) focus.requestFocus() })
            SoftButton("Replace", { vm.replaceSelection(query, replacement) })
            SoftButton("All", { vm.replaceEverywhere(query, replacement) })
            TextButton(onClick = onClose) { Text("Close") }
        }
    }
}

@Composable
private fun ToolbarItem(icon: ImageVector, label: String, modifier: Modifier, highlight: Boolean = false, onClick: () -> Unit) {
    val tint = if (highlight) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(if (highlight) Brand.action else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)))
            .clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, null, Modifier.size(21.dp), tint = tint)
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun EditorPane(vm: AppViewModel) {
    var menu by remember { mutableStateOf(false) }
    var newFile by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var browse by remember { mutableStateOf(false) }
    var tools by remember { mutableStateOf(false) }
    var find by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val exportZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val p = vm.openProject
        if (uri != null && p != null) vm.exportZip(p, uri)
    }
    val project = vm.openProject ?: return
    val path = vm.openPath
    val canEdit = path != null && vm.editable

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.closeProject() }) { Icon(Ico.Back, "Back to projects") }
            Column(Modifier.weight(1f).clickable { browse = true }) {
                Text(project, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text((path ?: "No file") + if (vm.dirty) "  •  unsaved" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            IconButton(onClick = { vm.undo() }, enabled = vm.undoStack.isNotEmpty()) { Icon(Ico.Undo, "Undo", Modifier.size(20.dp)) }
            IconButton(onClick = { vm.redo() }, enabled = vm.redoStack.isNotEmpty()) { Icon(Ico.Redo, "Redo", Modifier.size(20.dp)) }
            TextButton(onClick = { vm.save() }, enabled = vm.dirty) { Text("Save") }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Ico.More, "More") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Browse files…") }, onClick = { menu = false; browse = true })
                    DropdownMenuItem(text = { Text("New file…") }, onClick = { menu = false; newFile = true })
                    if (path != null) {
                        DropdownMenuItem(text = { Text("Rename file…") }, onClick = { menu = false; rename = true })
                        DropdownMenuItem(text = { Text("Delete file") }, onClick = { menu = false; delete = true })
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Export project as ZIP…") }, onClick = { menu = false; vm.save(); exportZip.launch("$project.zip") })
                }
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(vm.projectFiles, key = { it }) { f ->
                val on = f == path
                Text(
                    f.substringAfterLast('/'),
                    Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { if (!on) vm.openFile(f) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (find && canEdit) FindBar(vm, focus) { find = false }
        Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface)) {
            if (path == null) Text("This project has no files. Open the menu to add one.", Modifier.padding(16.dp))
            else if (!vm.editable) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconBadge(Ico.File, size = 56)
                    Text(vm.fileNote, style = MaterialTheme.typography.bodyMedium)
                }
            } else CodeEditor(vm.editor, path.substringAfterLast('.', ""), { vm.onEdit(it) }, fontSize = vm.fontSize, focus = focus)
        }
        if (canEdit) SymbolBar(vm.editor) { vm.onEdit(it) }
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToolbarItem(Ico.Sparkles, "AI", Modifier.weight(1f)) { vm.aiOpen = true }
            ToolbarItem(Ico.Tools, "Tools", Modifier.weight(1f)) { if (canEdit) tools = true else vm.message = "Open a text file first" }
            ToolbarItem(Ico.Play, "Preview", Modifier.weight(1.4f), highlight = true) { vm.preview(project) }
            ToolbarItem(Ico.Hammer, "Build", Modifier.weight(1f)) { vm.buildCurrentProject() }
        }
    }

    if (tools) ToolsDialog(vm, { find = true }) { tools = false }
    if (browse) FileBrowserDialog(vm.projectFiles, path, { browse = false }) { vm.openFile(it) }
    if (newFile) PromptDialog("New file", "Name, e.g. about.html or js/utils.js", "", "Create", { newFile = false }) { vm.newFile(it) }
    if (rename && path != null) PromptDialog("Rename file", "New name", path, "Rename", { rename = false }) { vm.renameCurrentFile(it) }
    if (delete && path != null) ConfirmDialog("Delete file?", path, "Delete", { delete = false }) { vm.deleteCurrentFile() }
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
