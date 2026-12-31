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
import com.webapkbuilder.app.ai.AiClient
import com.webapkbuilder.app.ai.AiModel
import com.webapkbuilder.app.ai.AiReply
import com.webapkbuilder.app.ai.AiStore
import com.webapkbuilder.app.ai.Provider
import com.webapkbuilder.core.ApkInspector
import com.webapkbuilder.core.ApkPatcher
import com.webapkbuilder.core.ApkSigning
import com.webapkbuilder.core.Extras
import com.webapkbuilder.core.NavTab
import com.webapkbuilder.core.PasswordHash
import com.webapkbuilder.core.SiteInfo
import com.webapkbuilder.core.ProjectZip
import com.webapkbuilder.core.WebAppConfig
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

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
    var extras by mutableStateOf(Extras())
    var adminPassword by mutableStateOf("")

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
    val sizeKb: Long, val modified: Long, val icon: ImageBitmap?, val signer: String?,
    /** true when the app bundles its own web files (so its code can be edited) */
    val local: Boolean,
)

/** The app being edited: rebuilding keeps its package name and signature, so it installs as an update. */
class EditTarget(val label: String, val packageName: String, val signer: String)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val engine = BuildEngine(app)
    val store = ProjectStore(app)

    var tab by mutableIntStateOf(0)
    var message by mutableStateOf<String?>(null)
    var form by mutableStateOf(BuildForm())
    var editing by mutableStateOf<EditTarget?>(null)
    private val projectLinks = app.getSharedPreferences("app_projects", 0)

    // ---- build ----------------------------------------------------------------------------------
    var building by mutableStateOf(false)
    var showBuild by mutableStateOf(false)
    var buildStep by mutableIntStateOf(0)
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
        if (problem != null) { message = problem; buildStep = 0; return }
        if (f.adminPassword.isNotEmpty()) {
            if (f.adminPassword.length < PasswordHash.MIN_LENGTH) { message = "The admin password needs at least ${PasswordHash.MIN_LENGTH} characters"; buildStep = 0; return }
            f.extras = f.extras.copy(adminHash = PasswordHash.create(f.adminPassword))
        }
        val extraProblem = f.extras.problem()
        if (extraProblem != null) { message = extraProblem; buildStep = if (extraProblem.contains("tab", true) || extraProblem.contains("floating")) 2 else 4; return }
        val runtime = projectRuntime()
        if (runtime != null && runtime !in addons) { message = "Download the ${AddonStore.TITLES[runtime]} add-on first"; buildStep = 0; return }
        if (runtime != null && f.extras.usesAds) { message = "Ads are not available in backend apps yet"; buildStep = 4; return }
        val template = runtime?.let { addonStore.file(it) }
        showBuild = true

        building = true
        result = null
        log.clear()
        // copy everything out of the (editable) form before leaving the main thread
        val fromProject = f.fromProject
        val project = f.project
        val config = WebAppConfig(
            mode = if (runtime != null) "server" else if (fromProject) "local" else "remote",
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
            extras = f.extras,
        )
        val pkg = f.packageName.trim()
        val label = f.name.trim()
        val version = f.versionName.trim().ifEmpty { "1.0" }
        val iconUri = f.iconUri
        val signer = editing?.signer
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val files = if (fromProject) {
                    log.add("Collecting project files…")
                    store.collect(project!!)
                } else emptyMap()
                val out = engine.build(BuildInput(pkg, label, version, config, files, iconUri, signer, template)) { log.add(it) }
                if (project != null && fromProject) projectLinks.edit().putString(pkg, project).apply()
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
        val signer = try { ApkSigning.signerFingerprint(file) } catch (_: Exception) { null }
        val local = try { java.util.zip.ZipFile(file).use { it.entries().asSequence().any { e -> e.name.startsWith("assets/www/") } } } catch (_: Exception) { false }
        return ApkInfo(file, label, info.packageName, info.versionName ?: "", file.length() / 1024, file.lastModified(), icon, signer, local)
    }

    // ---- magic fill: name, colour and logo from the website ------------------------------------------
    var filling by mutableStateOf(false)

    private fun download(address: String, limit: Int): Pair<ByteArray, String>? {
        val c = java.net.URL(address).openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
        if (c.responseCode != 200) return null
        val out = java.io.ByteArrayOutputStream()
        c.inputStream.use { input ->
            val buf = ByteArray(16 * 1024)
            while (out.size() < limit) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
            }
        }
        return out.toByteArray() to c.url.toString()
    }

    fun magicFill() {
        val url = form.url.trim()
        if (!(url.startsWith("http://") || url.startsWith("https://")) || url.substringAfter("://").isBlank()) { message = "Enter the website address first"; return }
        if (filling) return
        filling = true
        val target = form
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val (bytes, finalUrl) = download(url, 1_500_000) ?: error("The website did not answer")
                val info = SiteInfo.parse(String(bytes, Charsets.UTF_8), finalUrl)
                var iconUri: Uri? = null
                for (candidate in info.icons.take(5)) {
                    val data = try { download(candidate, 4_000_000)?.first } catch (_: Exception) { null } ?: continue
                    val bmp = android.graphics.BitmapFactory.decodeByteArray(data, 0, data.size) ?: continue
                    if (bmp.width < 32) continue
                    val dir = File(getApplication<Application>().filesDir, "icons").apply { mkdirs() }
                    val f = File(dir, "site-${System.currentTimeMillis()}.png")
                    f.writeBytes(IconRenderer.png(bmp))
                    iconUri = Uri.fromFile(f)
                    break
                }
                withContext(Dispatchers.Main) {
                    info.title?.let { target.name = it; target.nameEdited = true }
                    info.themeColor?.let { target.statusBarColor = it; target.splashColor = it }
                    iconUri?.let { target.iconUri = it }
                }
                val found = listOfNotNull(info.title?.let { "name" }, iconUri?.let { "logo" }, info.themeColor?.let { "color" })
                message = if (found.isEmpty()) "The website gave no details to fill in" else "Filled in: ${found.joinToString(", ")}"
            } catch (e: Exception) {
                message = "Could not read the website: ${e.message}"
            } finally {
                filling = false
            }
        }
    }

    // ---- backend add-ons ----------------------------------------------------------------------------
    private val addonStore = AddonStore(app)
    var addons by mutableStateOf(addonStore.installed())
    var addonBusy by mutableStateOf<String?>(null)
    var addonProgress by mutableFloatStateOf(0f)

    fun projectRuntime(): String? = if (form.fromProject) form.project?.let { AddonStore.runtimeFor(store.files(it)) } else null

    fun downloadAddon(id: String) {
        if (addonBusy != null) return
        addonBusy = id
        addonProgress = 0f
        viewModelScope.launch(Dispatchers.IO) {
            try {
                addonStore.download(id) { addonProgress = it }
                addons = addonStore.installed()
            } catch (e: Exception) {
                message = e.message ?: "Download failed"
            } finally {
                addonBusy = null
            }
        }
    }

    fun removeAddon(id: String) { addonStore.delete(id); addons = addonStore.installed() }

    // ---- edit & rebuild ----------------------------------------------------------------------------

    /** Loads a built APK back into the Build tab (or its code into the Studio). */
    fun editApk(apk: ApkInfo, openCode: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val signer = apk.signer ?: error("The APK signature could not be read")
                require(engine.keyFor(signer) != null) { "This app was signed with a different key. Import that key below first." }
                val contents = ApkInspector.read(apk.file.readBytes())
                val json = JSONObject(contents.configJson ?: error("This APK was not made by WebApk Builder"))
                val local = json.optString("mode") != "remote"

                var project: String? = null
                if (local) {
                    // keep working on the original project if it still exists, otherwise restore it from the APK
                    project = projectLinks.getString(apk.packageName, null)?.takeIf { it in store.list() }
                    if (project == null) {
                        project = store.uniqueName(apk.label)
                        store.importFiles(project, contents.www)
                        projectLinks.edit().putString(apk.packageName, project).apply()
                    }
                }
                val iconUri = contents.icon?.let { bytes ->
                    val dir = File(getApplication<Application>().filesDir, "icons").apply { mkdirs() }
                    val f = File(dir, "edit-${System.currentTimeMillis()}.png")
                    f.writeBytes(bytes)
                    Uri.fromFile(f)
                }

                val next = BuildForm().apply {
                    fromProject = local
                    this.project = project
                    url = if (local) "https://" else json.optString("url")
                    name = apk.label
                    nameEdited = true
                    packageName = apk.packageName
                    packageEdited = true
                    versionName = nextVersion(apk.versionName)
                    this.iconUri = iconUri
                    javascript = json.optBoolean("javascript", true)
                    pullToRefresh = json.optBoolean("pullToRefresh", true)
                    fullscreen = json.optBoolean("fullscreen", false)
                    keepScreenOn = json.optBoolean("keepScreenOn", false)
                    zoom = json.optBoolean("zoom", false)
                    desktopMode = json.optBoolean("desktopMode", false)
                    openExternal = json.optBoolean("openExternalInBrowser", true)
                    orientation = json.optString("orientation", "auto")
                    extraHosts = json.optJSONArray("extraHosts")?.let { a -> (0 until a.length()).joinToString(", ") { a.getString(it) } } ?: ""
                    userAgent = json.optString("userAgent")
                    statusBarColor = json.optString("statusBarColor")
                    navigationBarColor = json.optString("navigationBarColor")
                    splash = json.optBoolean("splash", true)
                    splashColor = json.optString("splashColor")
                    secure = json.optBoolean("secure", false)
                    askDownload = json.optBoolean("askDownloadLocation", true)
                    injectCss = json.optString("injectCss")
                    injectJs = json.optString("injectJs")
                    notifications = json.optBoolean("notifications", true)
                    downloads = json.optBoolean("downloads", true)
                    camera = json.optBoolean("camera", true)
                    microphone = json.optBoolean("microphone", true)
                    location = json.optBoolean("location", true)
                    vibrate = json.optBoolean("vibrate", true)
                    extras = readExtras(json)
                }
                withContext(Dispatchers.Main) {
                    form = next
                    editing = EditTarget(apk.label, apk.packageName, signer)
                    result = null
                    log.clear()
                    buildStep = 0
                    refreshProjects()
                    val target = project
                    if (openCode && target != null) {
                        closeProject()
                        enterProject(target)
                        tab = 1
                    } else tab = 0
                }
            } catch (e: Exception) {
                message = e.message ?: "Could not open this app for editing"
            }
        }
    }

    private fun readExtras(j: JSONObject): Extras {
        val tabs = j.optJSONArray("tabs")
        return Extras(
            admobAppId = j.optString("admobAppId"), bannerAdId = j.optString("bannerAdId"), interstitialAdId = j.optString("interstitialAdId"),
            bannerTop = j.optBoolean("bannerTop"), interstitialEvery = j.optInt("interstitialEvery", 4), interstitialGapSeconds = j.optInt("interstitialGapSeconds", 60),
            adsenseWebView = j.optBoolean("adsenseWebView"), adConsent = j.optBoolean("adConsent", true), testAds = j.optBoolean("testAds"),
            toolbar = j.optBoolean("toolbar"),
            tabs = if (tabs == null) emptyList() else List(tabs.length()) { i -> tabs.getJSONObject(i).let { NavTab(it.optString("title"), it.optString("url"), it.optString("icon", "home")) } },
            fabType = j.optString("fabType", "none"), fabValue = j.optString("fabValue"), confirmExit = j.optBoolean("confirmExit"),
            ratePrompt = j.optBoolean("ratePrompt"), updateUrl = j.optString("updateUrl"), appLock = j.optBoolean("appLock"),
            deepLinks = j.optBoolean("deepLinks"), hideSelectors = j.optString("hideSelectors"), textZoom = j.optInt("textZoom", 100),
            offlineMessage = j.optString("offlineMessage"), sqlite = j.optBoolean("sqlite"),
            port = j.optInt("port"), lan = j.optBoolean("lan"), adminHash = j.optString("adminHash"),
            adminConsole = j.optBoolean("adminConsole", true), serverButton = j.optBoolean("serverButton", true),
            envVars = j.optString("envVars"), startPath = j.optString("startPath", "/"),
        )
    }

    private fun nextVersion(v: String): String {
        val m = Regex("(\\d+)(\\D*)$").find(v) ?: return if (v.isBlank()) "1.1" else "$v.1"
        val n = m.groupValues[1].toLongOrNull() ?: return "$v.1"
        return v.substring(0, m.range.first) + (n + 1) + m.groupValues[2]
    }

    /** Leaves edit mode and starts a new, empty app. */
    fun cancelEdit() {
        editing = null
        form = BuildForm()
        result = null
        log.clear()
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
        undoStack.clear()
        redoStack.clear()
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

    // ---- editor history and editing commands ------------------------------------------------------
    val undoStack = mutableStateListOf<TextFieldValue>()
    val redoStack = mutableStateListOf<TextFieldValue>()
    private var lastSnapshot = 0L
    var fontSize by mutableIntStateOf(13)

    /** Applies a new editor value and records an undo step (typing is grouped into short bursts). */
    fun onEdit(v: TextFieldValue, newStep: Boolean = false) {
        if (!editable) return
        if (v.text != editor.text) {
            val now = System.currentTimeMillis()
            if (newStep || now - lastSnapshot > 700 || kotlin.math.abs(v.text.length - editor.text.length) > 1) {
                undoStack.add(editor)
                if (undoStack.size > 100) undoStack.removeAt(0)
            }
            lastSnapshot = if (newStep) 0L else now
            redoStack.clear()
            dirty = true
        }
        editor = v
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.add(editor)
        editor = undoStack.removeAt(undoStack.lastIndex)
        dirty = true
        lastSnapshot = 0L
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.add(editor)
        editor = redoStack.removeAt(redoStack.lastIndex)
        dirty = true
        lastSnapshot = 0L
    }

    /** Replaces the selection (or inserts at the cursor). */
    fun insertText(text: String) {
        val a = editor.selection.min
        onEdit(editor.copy(text = editor.text.replaceRange(a, editor.selection.max, text), selection = TextRange(a + text.length)), newStep = true)
    }

    fun replaceAllText(text: String) = onEdit(TextFieldValue(text, TextRange(0)), newStep = true)

    private fun lineBounds(): Pair<Int, Int> {
        val t = editor.text
        val start = t.lastIndexOf('\n', editor.selection.min - 1) + 1
        val end = t.indexOf('\n', editor.selection.max).let { if (it < 0) t.length else it }
        return start to end
    }

    fun duplicateLine() {
        val (a, b) = lineBounds()
        val line = editor.text.substring(a, b)
        onEdit(editor.copy(text = editor.text.substring(0, b) + "\n" + line + editor.text.substring(b), selection = TextRange(b + 1 + line.length)), newStep = true)
    }

    fun deleteLine() {
        val (a, b) = lineBounds()
        val t = editor.text
        val end = if (b < t.length) b + 1 else b
        onEdit(editor.copy(text = t.removeRange(a, end), selection = TextRange(a)), newStep = true)
    }

    /** Comments or uncomments the selected lines using the syntax of the open file. */
    fun toggleComment() {
        val (a, b) = lineBounds()
        val block = editor.text.substring(a, b)
        val (open, close) = when (openPath?.substringAfterLast('.')?.lowercase()) {
            "html", "htm", "svg", "xml" -> "<!-- " to " -->"
            "css" -> "/* " to " */"
            else -> "// " to ""
        }
        val lines = block.split('\n')
        val commented = lines.all { it.isBlank() || it.trimStart().startsWith(open.trim()) }
        val result = lines.joinToString("\n") { line ->
            val indent = line.takeWhile { it == ' ' || it == '\t' }
            val body = line.drop(indent.length)
            when {
                body.isEmpty() -> line
                commented -> indent + body.removePrefix(open).removePrefix(open.trim()).removeSuffix(close).let { if (close.isEmpty()) it else it.removeSuffix(close.trim()) }
                else -> indent + open + body + close
            }
        }
        onEdit(editor.copy(text = editor.text.replaceRange(a, b, result), selection = TextRange(a, a + result.length)), newStep = true)
    }

    /** Selects the next match after the cursor (wrapping around). Returns false when there is none. */
    fun findNext(query: String): Boolean {
        if (query.isEmpty()) return false
        var i = editor.text.indexOf(query, editor.selection.max, ignoreCase = true)
        if (i < 0) i = editor.text.indexOf(query, 0, ignoreCase = true)
        if (i < 0) { message = "No match for \"$query\""; return false }
        editor = editor.copy(selection = TextRange(i, i + query.length))
        return true
    }

    fun replaceSelection(query: String, with: String) {
        val selected = editor.text.substring(editor.selection.min, editor.selection.max)
        if (selected.equals(query, ignoreCase = true)) insertText(with)
        findNext(query)
    }

    fun replaceEverywhere(query: String, with: String) {
        if (query.isEmpty()) return
        val result = editor.text.replace(query, with, ignoreCase = true)
        if (result != editor.text) onEdit(editor.copy(text = result, selection = TextRange(0)), newStep = true)
    }

    /** Creates a project from pasted code (a chat reply with a fenced block works too) and previews it. */
    fun createFromPaste(raw: String) = guard {
        val code = (AiClient.codeBlock(raw) ?: raw).trim()
        require(code.isNotEmpty()) { "The clipboard is empty" }
        val html = if (code.startsWith("<")) code else
            "<!DOCTYPE html>\n<html>\n<head>\n<meta charset=\"utf-8\">\n<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n</head>\n<body>\n<script>\n$code\n</script>\n</body>\n</html>\n"
        val name = store.uniqueName("pasted")
        store.importFiles(name, mapOf("index.html" to html.toByteArray()))
        refreshProjects()
        enterProject(name)
        previewProject = name
    }

    // ---- preview ----------------------------------------------------------------------------------
    var previewProject by mutableStateOf<String?>(null)

    fun preview(project: String) {
        save()
        previewProject = project
    }

    // ---- AI assistant -----------------------------------------------------------------------------
    private val aiStore = AiStore(app)
    var aiModels by mutableStateOf(aiStore.load())
    var aiSelected by mutableStateOf(aiStore.selectedId)
    var aiOpen by mutableStateOf(false)
    var aiPrompt by mutableStateOf("")
    var aiBusy by mutableStateOf(false)
    var aiReply by mutableStateOf<AiReply?>(null)
    var aiReplyFor by mutableStateOf<String?>(null)
    var aiError by mutableStateOf("")
    var aiFetched by mutableStateOf<List<String>>(emptyList())

    val currentModel: AiModel? get() = aiModels.firstOrNull { it.id == aiSelected } ?: aiModels.firstOrNull()

    fun selectModel(id: String) { aiSelected = id; aiStore.selectedId = id }

    fun addModel(provider: Provider, baseUrl: String, model: String, key: String) = guard {
        require(baseUrl.startsWith("https://")) { "The API address must start with https://" }
        require(model.isNotBlank()) { "Enter or pick a model" }
        require(key.isNotBlank()) { "Enter your API key" }
        val m = AiModel(java.util.UUID.randomUUID().toString(), provider, baseUrl.trim(), model.trim(), key.trim())
        aiModels = aiModels + m
        aiStore.save(aiModels)
        selectModel(m.id)
    }

    fun removeModel(id: String) = guard {
        aiModels = aiModels.filter { it.id != id }
        aiStore.save(aiModels)
    }

    fun fetchModels(provider: Provider, baseUrl: String, key: String) {
        viewModelScope.launch(Dispatchers.IO) {
            aiError = ""
            aiFetched = try { AiClient.listModels(provider, baseUrl.trim(), key.trim()) } catch (e: Exception) { aiError = e.message ?: "Could not load models"; emptyList() }
        }
    }

    fun askAi() {
        val model = currentModel ?: run { message = "Add an AI model first"; return }
        val request = aiPrompt.trim()
        if (request.isEmpty() || aiBusy) return
        val path = openPath
        val content = if (editable) editor.text else ""
        if (content.length > 200_000) { aiError = "This file is too large to send to a model"; return }
        val prompt = "Project files: ${projectFiles.take(100).joinToString(", ")}\n\nCurrent file: ${path ?: "(none)"}\n```\n$content\n```\n\nRequest: $request"
        aiBusy = true
        aiError = ""
        aiReply = null
        aiReplyFor = path
        viewModelScope.launch(Dispatchers.IO) {
            try {
                aiReply = AiClient.ask(model, prompt)
            } catch (e: Exception) {
                aiError = e.message ?: "The request failed"
            } finally {
                aiBusy = false
            }
        }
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
