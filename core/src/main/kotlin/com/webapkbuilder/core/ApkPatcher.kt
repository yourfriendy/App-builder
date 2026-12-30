package com.webapkbuilder.core

class BuildRequest(
    val packageName: String,
    val label: String,
    val versionName: String = "1.0",
    val versionCode: Int = 1,
    val config: WebAppConfig,
    /** local mode: relative path (e.g. "index.html", "css/app.css") -> bytes, stored under assets/www/ */
    val localFiles: Map<String, ByteArray> = emptyMap(),
    /** returns PNG bytes for a square icon of the given pixel size, or null to keep the template icon */
    val icon: (Int) -> ByteArray? = { null },
)

object ApkPatcher {
    const val PLACEHOLDER_PACKAGE = "com.placeholder.webapp"
    const val PLACEHOLDER_LABEL = "__WEBAPP_LABEL__"
    const val PLACEHOLDER_VERSION = "__VERSION_NAME__"
    const val PLACEHOLDER_ADMOB = "__ADMOB_APP_ID__"
    const val PLACEHOLDER_DEEPLINK = "__DEEPLINK_HOST__"
    private val PACKAGE_RE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

    val SERVER_ENTRIES = listOf("server/app.py", "app.py", "server/main.py", "main.py", "server/index.php", "index.php")

    fun isValidPackage(p: String) = PACKAGE_RE.matches(p) && p.length <= 150

    /** Turns the template APK into an (unsigned, zip-aligned) APK for [req]. */
    fun patch(template: ByteArray, req: BuildRequest): ByteArray {
        require(isValidPackage(req.packageName)) { "Invalid package name: ${req.packageName}" }
        require(req.label.isNotBlank()) { "App name is empty" }
        if (req.config.mode == "remote") require(req.config.url.startsWith("http://") || req.config.url.startsWith("https://")) { "URL must start with http:// or https://" }
        if (req.config.mode == "server") require(SERVER_ENTRIES.any { it in req.localFiles }) { "A backend project needs server/app.py or server/index.php" }
        if (req.config.mode == "local") require(req.localFiles.containsKey("index.html")) { "Project needs an index.html" }

        val entries = ApkZip.read(template)
        entries.removeAll { it.name.startsWith("META-INF/") && SIGNATURE_FILE.matches(it.name) }

        val extras = req.config.extras.effective()
        require(extras.problem() == null) { extras.problem()!! }
        val config = req.config.copy(extras = extras)

        val manifest = entries.firstOrNull { it.name == "AndroidManifest.xml" } ?: error("template has no AndroidManifest.xml")
        manifest.data = AxmlPatcher.patch(
            manifest.data,
            AxmlPatcher.Spec(
                replacements = listOf(
                    PLACEHOLDER_PACKAGE to req.packageName,
                    PLACEHOLDER_LABEL to req.label,
                    PLACEHOLDER_VERSION to req.versionName,
                    PLACEHOLDER_ADMOB to extras.admobAppId,
                    PLACEHOLDER_DEEPLINK to (deepLinkHost(config) ?: "deeplink.invalid"),
                ),
                // with an AdMob id the SDK needs APPLICATION_ID; AdSense-only apps use the WebView integration flag
                removeMetaData = setOf(if (extras.admobAppId.isBlank()) "com.google.android.gms.ads.APPLICATION_ID" else "com.google.android.gms.ads.INTEGRATION_MANAGER"),
                removePermissions = Permissions.toRemove(req.config.enabledPermissionGroups()),
                versionCode = req.versionCode,
            ),
        )

        entries.removeAll { it.name == "assets/webapp_config.json" || it.name.startsWith("assets/www/") }
        entries.add(ApkEntry("assets/webapp_config.json", config.toJson().toByteArray(Charsets.UTF_8), false))
        for ((path, bytes) in req.localFiles) {
            val clean = path.replace('\\', '/').trimStart('/')
            require(!clean.split('/').contains("..")) { "bad path: $path" }
            entries.add(ApkEntry("assets/www/$clean", bytes, false))
        }

        val icons = entries.filter { ICON_RE.matches(it.name) }.ifEmpty { entries.filter { ICON_FALLBACK_RE.matches(it.name) } }
        check(icons.isNotEmpty()) { "Could not find the launcher icon in the template (res/mipmap*/ic_launcher.png). Resource path shortening must be off." }
        for (e in icons) {
            val size = pngSize(e.data) ?: continue
            req.icon(size)?.let { e.data = it }
        }

        entries.forEach { if (it.name == "resources.arsc" || it.name.endsWith(".png")) it.stored = true }
        return ApkZip.write(entries)
    }

    private val SIGNATURE_FILE = Regex("^META-INF/([^/]+\\.(SF|RSA|DSA|EC)|MANIFEST\\.MF)$", RegexOption.IGNORE_CASE)
    private val ICON_RE = Regex("^res/mipmap[^/]*/ic_launcher\\.png$")
    private val ICON_FALLBACK_RE = Regex("^res/.*ic_launcher.*\\.png$")

    /** The website whose links should open in the app, or null. */
    fun deepLinkHost(c: WebAppConfig): String? {
        if (!c.extras.deepLinks || c.mode != "remote") return null
        return c.url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore(':').lowercase().ifBlank { null }
    }

    fun pngSize(png: ByteArray): Int? {
        if (png.size < 24 || png[1] != 'P'.code.toByte()) return null
        return ((png[16].toInt() and 0xFF) shl 24) or ((png[17].toInt() and 0xFF) shl 16) or ((png[18].toInt() and 0xFF) shl 8) or (png[19].toInt() and 0xFF)
    }

    /** Suggests a package name like com.webapp.example from a URL or a name. */
    fun suggestPackage(urlOrName: String): String {
        val host = urlOrName.substringAfter("://").substringBefore('/').substringBefore(':').removePrefix("www.")
        val parts = host.split('.', ' ', '-', '_').filter { it.isNotBlank() }.map { p -> p.lowercase().filter { it.isLetterOrDigit() } }.filter { it.isNotEmpty() }
        val tail = parts.dropLast(if (host.contains('.')) 1 else 0).ifEmpty { parts }.reversed()
        val segs = tail.map { if (it[0].isDigit()) "a$it" else it }.ifEmpty { listOf("app") }
        return "com.webapp." + segs.joinToString(".")
    }
}
