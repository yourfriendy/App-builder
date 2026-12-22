package app.webshell.runtime

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.text.InputType
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView

/** Remembers the last chosen download location. */
class DlPrefs(private val ctx: Context) {
    private val p = ctx.getSharedPreferences("downloads", Context.MODE_PRIVATE)
    var ask: Boolean
        get() = p.getBoolean("ask", true)
        set(v) { p.edit().putBoolean("ask", v).apply() }
    var dest: Dest
        get() = try { Dest.valueOf(p.getString("dest", "DOWNLOADS")!!) } catch (_: Exception) { Dest.DOWNLOADS }
        set(v) { p.edit().putString("dest", v.name).apply() }
    var sub: String
        get() = p.getString("sub", "") ?: ""
        set(v) { p.edit().putString("sub", v).apply() }
    var tree: Uri?
        get() = p.getString("tree", null)?.let { Uri.parse(it) }
        set(v) { p.edit().putString("tree", v?.toString()).apply() }

    /** The saved target; falls back to Downloads if the picked folder is no longer accessible. */
    fun target(): DownloadTarget {
        val t = tree
        val ok = t != null && ctx.contentResolver.persistedUriPermissions.any { it.uri == t && it.isWritePermission }
        return if (dest == Dest.TREE && ok) DownloadTarget(Dest.TREE, sub, t) else DownloadTarget(if (dest == Dest.DOCUMENTS) Dest.DOCUMENTS else Dest.DOWNLOADS, sub, null)
    }
}

/** "Save file" popup: custom file name, destination folder and optional sub-folder. */
object DownloadDialog {
    fun folderLabel(tree: Uri?): String {
        if (tree == null) return "No folder chosen yet"
        val id = try { DocumentsContract.getTreeDocumentId(tree) } catch (_: Exception) { return tree.toString() }
        return id.substringAfter(':', id).ifEmpty { "Internal storage" }.let { if (id.startsWith("primary:")) "Internal storage/$it".trimEnd('/') else it }
    }

    fun show(
        act: Activity, fileName: String, prefs: DlPrefs,
        pickFolder: (callback: (Uri?) -> Unit) -> Unit, onConfirm: (String, DownloadTarget) -> Unit,
    ) {
        val d = act.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        fun label(t: String) = TextView(act).apply { text = t; textSize = 13f; setPadding(0, dp(14), 0, dp(2)); setTextColor(0xFF666666.toInt()) }

        var tree: Uri? = prefs.tree
        var dest = prefs.dest
        if (dest == Dest.TREE && tree == null) dest = Dest.DOWNLOADS

        val root = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(4), dp(24), dp(4)) }
        val nameEdit = EditText(act).apply {
            setText(fileName); setSingleLine(); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setSelection(0, fileName.substringBeforeLast('.', fileName).length)
        }
        val group = RadioGroup(act)
        val rbDownloads = RadioButton(act).apply { text = "Downloads"; id = View.generateViewId() }
        val rbDocuments = RadioButton(act).apply { text = "Documents"; id = View.generateViewId() }
        val rbTree = RadioButton(act).apply { text = "Choose a folder…"; id = View.generateViewId() }
        group.addView(rbDownloads); group.addView(rbDocuments); group.addView(rbTree)
        val folderInfo = TextView(act).apply { textSize = 12f; setPadding(dp(32), 0, 0, dp(4)); setTextColor(0xFF666666.toInt()); text = folderLabel(tree); visibility = if (tree != null) View.VISIBLE else View.GONE }
        val subEdit = EditText(act).apply {
            hint = "Sub-folder (optional), e.g. Invoices/2026"; setText(prefs.sub); setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        val remember = CheckBox(act).apply { text = "Don't ask again, use these settings"; setPadding(0, dp(8), 0, 0) }

        group.check(when (dest) { Dest.DOWNLOADS -> rbDownloads.id; Dest.DOCUMENTS -> rbDocuments.id; Dest.TREE -> rbTree.id })
        var previous = group.checkedRadioButtonId
        group.setOnCheckedChangeListener { _, id ->
            if (id == rbTree.id) {
                pickFolder { uri ->
                    if (uri != null) { tree = uri; folderInfo.text = folderLabel(uri); folderInfo.visibility = View.VISIBLE; previous = rbTree.id }
                    else group.check(if (tree != null && previous == rbTree.id) rbTree.id else previous.takeIf { it != rbTree.id } ?: rbDownloads.id)
                }
            } else previous = id
        }

        root.addView(label("File name")); root.addView(nameEdit)
        root.addView(label("Save to")); root.addView(group); root.addView(folderInfo)
        root.addView(label("Sub-folder")); root.addView(subEdit)
        root.addView(remember)

        AlertDialog.Builder(act)
            .setTitle("Save file")
            .setView(ScrollView(act).apply { addView(root) })
            .setPositiveButton("Download") { _, _ ->
                val chosen = when (group.checkedRadioButtonId) { rbDocuments.id -> Dest.DOCUMENTS; rbTree.id -> if (tree != null) Dest.TREE else Dest.DOWNLOADS; else -> Dest.DOWNLOADS }
                prefs.dest = chosen; prefs.sub = subEdit.text.toString(); prefs.tree = tree
                if (remember.isChecked) prefs.ask = false
                onConfirm(nameEdit.text.toString().ifBlank { fileName }, DownloadTarget(chosen, subEdit.text.toString(), if (chosen == Dest.TREE) tree else null))
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
