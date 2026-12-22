package com.webapkbuilder.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.webapkbuilder.core.ApkPatcher
import com.webapkbuilder.core.ProjectZip
import com.webapkbuilder.core.WebAppConfig
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Every option of the Build tab. */
class BuildForm {
    var fromProject by mutableStateOf(false)
    var url by mutableStateOf("https://")
    var project by mutableStateOf<String?>(null)
    var name by mutableStateOf("")
    var nameEdited = false
    var packageName by mutableStateOf("")
    var packageEdited = false
    var versionName by mutableStateOf("1.0")
    var iconUri by mutableStateOf<Uri?>(null)

    var javascript by mutableStateOf(true)
    var pullToRefresh by mutableStateOf(true)
    var fullscreen by mutableStateOf(false)
    var keepScreenOn by mutableStateOf(false)
    var zoom by mutableStateOf(false)
    var desktopMode by mutableStateOf(false)
    var openExternal by mutableStateOf(true)
    var orientation by mutableStateOf("auto")
    var extraHosts by mutableStateOf("")
    var userAgent by mutableStateOf("")
    var statusBarColor by mutableStateOf("")
    var navigationBarColor by mutableStateOf("")
    var splash by mutableStateOf(true)
    var splashColor by mutableStateOf("")
    var secure by mutableStateOf(false)
    var askDownload by mutableStateOf(true)
    var injectCss by mutableStateOf("")
    var injectJs by mutableStateOf("")

    var notifications by mutableStateOf(true)
    var downloads by mutableStateOf(true)
    var camera by mutableStateOf(true)
    var microphone by mutableStateOf(true)
    var location by mutableStateOf(true)
    var vibrate by mutableStateOf(true)

    val allPermissions get() = notifications && downloads && camera && microphone && location && vibrate
    fun setAllPermissions(on: Boolean) {
        notifications = on; downloads = on; camera = on; microphone = on; location = on; vibrate = on
    }
}

class ApkInfo(
    val file: File, val label: String, val packageName: String, val versionName: String,
    val sizeKb: Long, val modified: Long, val icon: ImageBitmap?,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val engine = BuildEngine(app)
    val store = ProjectStore(app)

    var tab by mutableIntStateOf(0)
    var message by mutableStateOf<String?>(null)
    val form = BuildForm()

    // ---- build ----------------------------------------------------------------------------------
    var building by mutableStateOf(false)
    val log = mutableStateListOf<String>()
    var result by mutableStateOf<ApkInfo?>(null)

    fun onUrlChange(v: String) {
        form.url = v
        if (!form.nameEdited) form.name = guessName(v)
        if (!form.packageEdited) form.packageName = ApkPatcher.suggestPackage(v)
    }

    fun onNameChange(v: String) {
        form.name = v; form.nameEdited = true
        if (form.fromProject && !form.packageEdited) form.packageName = ApkPatcher.suggestPackage(v)
    }

    fun onPackageChange(v: String) { form.packageName = v; form.packageEdited = true }

    fun useUrlSource() { form.fromProject = false; onUrlChange(form.url) }

    fun useProject(project: String) {
        form.fromProject = true
        form.project = project
        if (!form.nameEdited) form.name = project
        if (!form.packageEdited) form.packageName = ApkPatcher.suggestPackage(project)
    }

    private fun guessName(url: String): String {
        val host = url.substringAfter("://").substringBefore('/').removePrefix("www.")
        val parts = host.split('.').filter { it.isNotEmpty() }
        val core = if (parts.size >= 2) parts[parts.size - 2] else parts.firstOrNull() ?: ""
        return core.replaceFirstChar { it.uppercase() }
    }

    fun build() {
        if (building) return
        val f = form
        val problem = when {
            f.fromProject && f.project == null -> "Pick a project first"
            !f.fromProject && !(f.url.startsWith("http://") || f.url.startsWith("https://")) -> "The URL must start with http:// or https://"
            !f.fromProject && f.url.substringAfter("://").isBlank() -> "Enter a URL"
            f.name.isBlank() -> "Enter an app name"
            !ApkPatcher.isValidPackage(f.packageName) -> "Package name must look like com.example.app"
            else -> null
        }
        if (problem != null) { message = problem; return }

        building = true
        result = null
        log.clear()
        // copy everything out of the (editable) form before leaving the main thread
        val fromProject = f.fromProject
        val project = f.project
        val config = WebAppConfig(
            mode = if (fromProject) "local" else "remote",
            url = if (fromProject) "" else f.url.trim(),
            name = f.name.trim(),
            javascript = f.javascript,
            pullToRefresh = f.pullToRefresh,
            fullscreen = f.fullscreen,
            keepScreenOn = f.keepScreenOn,
            zoom = f.zoom,
            desktopMode = f.desktopMode,
            openExternalInBrowser = f.openExternal,
            extraHosts = f.extraHosts.split(',', ' ', '\n').map { it.trim() }.filter { it.isNotEmpty() },
            orientation = f.orientation,
            statusBarColor = f.statusBarColor.trim(),
            navigationBarColor = f.navigationBarColor.trim(),
            splash = f.splash,
            splashColor = f.splashColor.trim(),
            secure = f.secure,
            askDownloadLocation = f.askDownload,
            userAgent = f.userAgent.trim(),
            injectCss = f.injectCss,
            injectJs = f.injectJs,
            notifications = f.notifications, downloads = f.downloads, camera = f.camera,
            microphone = f.microphone, location = f.location, vibrate = f.vibrate,
        )
        val pkg = f.packageName.trim()
        val label = f.name.trim()
        val version = f.versionName.trim().ifEmpty { "1.0" }
        val iconUri = f.iconUri
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val files = if (fromProject) {
                    log.add("Collecting project files…")
                    store.collect(project!!)
                } else emptyMap()
                val out = engine.build(BuildInput(pkg, label, version, config, files, iconUri)) { log.add(it) }
                result = readApk(out)
                refreshApks()
            } catch (e: Throwable) {
                log.add("Build failed: ${e.message ?: e.javaClass.simpleName}")
                message = "Build failed: ${e.message}"
            } finally {
                building = false
            }
        }
    }

    // ---- built APKs and signing key -------------------------------------------------------------
    var apks by mutableStateOf<List<ApkInfo>>(emptyList())

    fun refreshApks() {
        viewModelScope.launch(Dispatchers.IO) {
            val list = engine.apkDir.listFiles { f -> f.extension == "apk" }.orEmpty()
                .sortedByDescending { it.lastModified() }.mapNotNull { readApk(it) }
            withContext(Dispatchers.Main) { apks = list }
        }
    }

    private fun readApk(file: File): ApkInfo? {
        val pm = getApplication<Application>().packageManager
        val info = pm.getPackageArchiveInfo(file.path, 0) ?: return null
        val appInfo = info.applicationInfo
        var label = file.nameWithoutExtension
        var icon: ImageBitmap? = null
        if (appInfo != null) {
            appInfo.sourceDir = file.path
            appInfo.publicSourceDir = file.path
            label = appInfo.loadLabel(pm).toString()
            icon = try { (appInfo.loadIcon(pm) as Drawable).toBitmap(96, 96).asImageBitmap() } catch (_: Throwable) { null }
        }
        return ApkInfo(file, label, info.packageName, info.versionName ?: "", file.length() / 1024, file.lastModified(), icon)
    }

    fun deleteApk(file: File) { file.delete(); refreshApks() }

    fun copyApkTo(file: File, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { o -> file.inputStream().use { it.copyTo(o) } }
                message = "Saved"
            } catch (e: Exception) { message = "Could not save: ${e.message}" }
        }
    }

    fun exportKey(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(engine.exportKey()) }
                message = "Signing key exported. Keep it private: anyone with it can sign updates of your apps."
            } catch (e: Exception) { message = "Export failed: ${e.message}" }
        }
    }

    fun importKey(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val bytes = getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("empty")
                engine.importKey(bytes)
                message = "Signing key imported"
            } catch (e: Exception) { message = "Import failed: ${e.message}" }
        }
    }

    // ---- in-app updates -------------------------------------------------------------------------
    var latest by mutableStateOf<Updater.Release?>(null)
    var updateAvailable by mutableStateOf(false)
    var updateBusy by mutableStateOf(false)
    var updateProgress by mutableFloatStateOf(0f)
    var updateStatus by mutableStateOf("")
    val installedVersion: String get() = Updater.installedName(getApplication())

    init { checkForUpdates(silent = true) }

    fun checkForUpdates(silent: Boolean) {
        if (updateBusy) return
        updateBusy = true
        updateStatus = "Checking for updates…"
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val r = Updater.fetchLatest()
                latest = r
                updateAvailable = r != null && Updater.isNewer(getApplication(), r)
                updateStatus = when {
                    r == null -> "No release published yet"
                    updateAvailable -> "Update available: ${r.tag}"
                    else -> "You have the latest version"
                }
                if (updateAvailable && silent) message = "Update available: ${r!!.tag} (My APKs tab)"
            } catch (e: Exception) {
                updateStatus = if (silent) "" else "Could not check for updates: ${e.message}"
            } finally {
                updateBusy = false
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val r = latest ?: return
        if (updateBusy) return
        updateBusy = true
        updateProgress = 0f
        updateStatus = "Downloading ${r.tag}…"
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val app = getApplication<Application>()
                val apk = Updater.download(app, r) { updateProgress = it }
                val problem = Updater.check(app, apk)
                if (problem != null) {
                    updateStatus = problem
                    message = problem
                } else {
                    updateStatus = "Download finished. Confirm the install."
                    withContext(Dispatchers.Main) { Installer.install(app, apk) }
                }
            } catch (e: Exception) {
                updateStatus = "Update failed: ${e.message}"
            } finally {
                updateBusy = false
            }
        }
    }

    // ---- IDE ------------------------------------------------------------------------------------
    var projects by mutableStateOf<List<String>>(emptyList())
    var openProject by mutableStateOf<String?>(null)
    var projectFiles by mutableStateOf<List<String>>(emptyList())
    var openPath by mutableStateOf<String?>(null)
    var editor by mutableStateOf(TextFieldValue(""))
    var dirty by mutableStateOf(false)
    var editable by mutableStateOf(true)
    var fileNote by mutableStateOf("")

    fun refreshProjects() { projects = store.list() }

    private fun guard(block: () -> Unit) {
        try { block() } catch (e: Exception) { message = e.message ?: "Something went wrong" }
    }

    fun createProject(name: String, template: ProjectTemplate) = guard {
        enterProject(store.create(name, template))
    }

    fun deleteProject(name: String) {
        if (openProject == name) closeProject()
        store.deleteProject(name)
        if (form.project == name) { form.project = null; form.fromProject = false }
        refreshProjects()
    }

    fun enterProject(name: String) = guard {
        openProject = name
        projectFiles = store.files(name)
        openPath = null
        openFile(projectFiles.firstOrNull { it == "index.html" } ?: projectFiles.firstOrNull())
    }

    fun closeProject() {
        save()
        openProject = null; openPath = null; dirty = false; editor = TextFieldValue("")
        refreshProjects()
    }

    fun openFile(path: String?) = guard {
        save()
        val p = openProject ?: return@guard
        openPath = path
        editable = true
        fileNote = ""
        if (path != null && (!store.isText(path) || store.size(p, path) > 1_000_000)) {
            editable = false
            fileNote = "${path.substringAfterLast('/')} · ${store.size(p, path) / 1024} KB. This file is not editable as text here, but it is included in the app."
            editor = TextFieldValue("")
        } else {
            editor = TextFieldValue(if (path == null) "" else store.read(p, path), TextRange(0))
        }
        dirty = false
    }

    fun onEdit(v: TextFieldValue) {
        if (v.text != editor.text) dirty = true
        editor = v
    }

    fun save() = guard {
        val p = openProject; val path = openPath
        if (p != null && path != null && dirty) { store.write(p, path, editor.text); dirty = false }
    }

    fun newFile(path: String) = guard {
        val p = openProject ?: return@guard
        val clean = path.trim().trimStart('/')
        require(clean.isNotEmpty()) { "Enter a file name" }
        save()
        if (clean !in store.files(p)) store.write(p, clean, "")
        projectFiles = store.files(p)
        openFile(clean)
    }

    fun deleteCurrentFile() = guard {
        val p = openProject ?: return@guard
        val path = openPath ?: return@guard
        store.deleteFile(p, path)
        dirty = false
        projectFiles = store.files(p)
        openPath = null
        openFile(projectFiles.firstOrNull())
    }

    fun renameCurrentFile(to: String) = guard {
        val p = openProject ?: return@guard
        val path = openPath ?: return@guard
        save()
        store.rename(p, path, to.trim().trimStart('/'))
        projectFiles = store.files(p)
        openFile(to.trim().trimStart('/'))
    }

    // ---- ZIP import / export ---------------------------------------------------------------------
    var zipBusy by mutableStateOf(false)

    private fun displayName(uri: Uri): String? = try {
        getApplication<Application>().contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (_: Exception) { null }

    /** Unpacks a web project ZIP into a new IDE project and selects it as the build source. */
    fun importZip(uri: Uri, openInIde: Boolean = false) {
        if (zipBusy) return
        zipBusy = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val input = getApplication<Application>().contentResolver.openInputStream(uri) ?: error("Could not open the file")
                val result = input.use { ProjectZip.read(it) }
                val name = store.uniqueName((displayName(uri) ?: "project").removeSuffix(".zip").removeSuffix(".ZIP"))
                store.importFiles(name, result.files)
                withContext(Dispatchers.Main) {
                    refreshProjects()
                    useProject(name)
                    if (openInIde) { tab = 1; enterProject(name) }
                }
                message = "Imported ${result.files.size} files as \"$name\"" + (result.warnings.firstOrNull()?.let { ". $it" } ?: "")
            } catch (e: Exception) {
                message = "Import failed: ${e.message}"
            } finally {
                zipBusy = false
            }
        }
    }

    fun exportZip(project: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                save()
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { ProjectZip.write(store.collect(project), it) }
                message = "Exported \"$project\" as ZIP"
            } catch (e: Exception) {
                message = "Export failed: ${e.message}"
            }
        }
    }

    // ---- logo crop ------------------------------------------------------------------------------
    var cropSource by mutableStateOf<Bitmap?>(null)

    fun startCrop(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = IconRenderer.decode(getApplication(), uri, 2048)
            if (bmp == null) message = "Could not read that image" else cropSource = bmp
        }
    }

    fun editCurrentIcon() {
        form.iconUri?.let { startCrop(it) }
    }

    fun setIconBitmap(bmp: Bitmap) {
        viewModelScope.launch(Dispatchers.IO) {
            val dir = File(getApplication<Application>().filesDir, "icons").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            val f = File(dir, "icon-${System.currentTimeMillis()}.png")
            f.writeBytes(IconRenderer.png(bmp))
            withContext(Dispatchers.Main) { form.iconUri = Uri.fromFile(f); cropSource = null }
        }
    }

    /** Dominant color of the current icon (or the generated one), for "take the color from my icon". */
    fun iconColor(): Color? = try {
        val src = form.iconUri?.let { IconRenderer.decode(getApplication(), it, 256) } ?: IconRenderer.render(128, form.name.ifBlank { "W" }, null)
        Color(IconRenderer.dominant(src))
    } catch (_: Exception) { null }

    /** Saves the editor and opens the Build tab with this project as the source. */
    fun buildCurrentProject() {
        save()
        val p = openProject ?: return
        useProject(p)
        tab = 0
    }
}
