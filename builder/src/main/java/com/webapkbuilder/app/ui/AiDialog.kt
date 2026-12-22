package com.webapkbuilder.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.webapkbuilder.app.AppViewModel
import com.webapkbuilder.app.ai.AiClient
import com.webapkbuilder.app.ai.Provider

private val quickPrompts = listOf(
    "Make the design beautiful and modern", "Fix any bugs in this file", "Make it responsive for phones",
    "Add a dark mode", "Explain what this file does",
)

/** AI assistant for the file that is open in the editor. Uses the user's own API keys. */
@Composable
fun AiDialog(vm: AppViewModel, onCopy: (String) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = { vm.aiOpen = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("AI assistant", style = MaterialTheme.typography.titleLarge)
                        Hint("Working on ${vm.openPath ?: "no file"}")
                    }
                    TextButton(onClick = { vm.aiOpen = false }) { Text("Done") }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassCard {
                        SectionTitle(Ico.Brain, "Model", if (vm.aiModels.isEmpty()) "Add Claude, OpenAI, Gemini, OpenRouter, Groq or your own" else "Tap to choose")
                        vm.aiModels.forEach { m ->
                            val on = vm.currentModel?.id == m.id
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .background(if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .clickable { vm.selectModel(m.id) }.padding(start = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(m.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                TextButton(onClick = { vm.removeModel(m.id) }) { Text("Remove") }
                            }
                        }
                        SoftButton("Add model", { vm.aiFetched = emptyList(); vm.aiError = ""; adding = true }, Modifier.fillMaxWidth(), icon = Ico.Plus)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickPrompts.forEach { q -> SoftButton(q, { vm.aiPrompt = q }) }
                    }
                    OutlinedTextField(
                        vm.aiPrompt, { vm.aiPrompt = it }, label = { Text("What should the AI do?") }, minLines = 3,
                        shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth(),
                    )
                    Hint("The open file and the list of file names are sent to the provider you choose, using your API key.")
                    GradientButton(if (vm.aiBusy) "Thinking…" else "Send", { vm.askAi() }, icon = Ico.Sparkles, enabled = !vm.aiBusy && vm.currentModel != null && vm.aiPrompt.isNotBlank(), loading = vm.aiBusy)
                    if (vm.aiBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (vm.aiError.isNotEmpty()) Text(vm.aiError, color = Brand.Coral, style = MaterialTheme.typography.bodyMedium)

                    val reply = vm.aiReply
                    if (reply != null) {
                        val code = AiClient.codeBlock(reply.text)
                        val sameFile = vm.aiReplyFor == vm.openPath && vm.editable && vm.openPath != null
                        GlassCard(accent = Brand.action) {
                            SectionTitle(Ico.Chat, "Reply")
                            if (reply.truncated) Text("The reply was cut off, so it cannot replace your file. Ask for a smaller change.", color = Brand.Amber, style = MaterialTheme.typography.bodySmall)
                            SelectionContainer {
                                Text(
                                    reply.text, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color(0xFFE6E4FF),
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brand.Code).padding(12.dp).heightIn(max = 2000.dp),
                                )
                            }
                            if (code != null) {
                                if (sameFile && !reply.truncated) GradientButton("Replace file with this code", { vm.replaceAllText(code + "\n"); vm.save(); vm.aiOpen = false })
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SoftButton("Insert at cursor", { vm.insertText(code); vm.aiOpen = false }, Modifier.weight(1f), enabled = sameFile)
                                    SoftButton("Copy code", { onCopy(code) }, Modifier.weight(1f))
                                }
                                Hint("Undo in the editor brings your previous version back.")
                            } else {
                                SoftButton("Copy reply", { onCopy(reply.text) }, Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
        }
    }
    if (adding) AddModelDialog(vm) { adding = false }
}

@Composable
private fun AddModelDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var provider by remember { mutableStateOf(Provider.ANTHROPIC) }
    var baseUrl by remember { mutableStateOf(Provider.ANTHROPIC.baseUrl) }
    var key by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add AI model") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipRow(Provider.values().map { it.name to it.title }, provider.name) { name ->
                        provider = Provider.valueOf(name); baseUrl = provider.baseUrl; model = ""; vm.aiFetched = emptyList(); vm.aiError = ""
                    }
                }
                OutlinedTextField(baseUrl, { baseUrl = it }, label = { Text("API address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(key, { key = it }, label = { Text("API key") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(model, { model = it }, label = { Text("Model id") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                SoftButton("Load models from provider", { vm.fetchModels(provider, baseUrl, key) }, enabled = key.isNotBlank() && baseUrl.isNotBlank())
                if (vm.aiError.isNotEmpty()) Text(vm.aiError, color = Brand.Coral, style = MaterialTheme.typography.bodySmall)
                if (vm.aiFetched.isNotEmpty()) {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 180.dp)) {
                        items(vm.aiFetched) { id -> Text(id, Modifier.fillMaxWidth().clickable { model = id; vm.aiFetched = emptyList() }.padding(10.dp)) }
                    }
                }
                Hint("The key is encrypted on this phone.")
            }
        },
        confirmButton = { TextButton(onClick = { vm.addModel(provider, baseUrl, model, key); onDismiss() }, enabled = model.isNotBlank() && key.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
