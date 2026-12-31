package com.webapkbuilder.cli

import com.webapkbuilder.core.*
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.system.exitProcess

/**
 * Command line build, used by the "Build Web App APK" GitHub Actions workflow.
 *   --template T.apk --url https://example.com --name "My App" --package com.webapp.example --out app.apk
 * See usage() for the optional flags.
 */
fun main(args: Array<String>) {
    val a = HashMap<String, String>()
    var i = 0
    while (i < args.size) {
        if (!args[i].startsWith("--")) { System.err.println("unexpected argument ${args[i]}"); usage() }
        val key = args[i].removePrefix("--")
        val value = if (i + 1 < args.size && !args[i + 1].startsWith("--")) args[++i] else "true"
        a[key] = value; i++
    }
    if (a.containsKey("help") || (a["url"] == null && a["local-dir"] == null) || a["template"] == null) usage()

    val local = a["local-dir"]?.let { File(it) }
    val name = a["name"] ?: (a["url"]?.substringAfter("://")?.substringBefore('/') ?: "Web App")
    val perms = (a["permissions"] ?: "all").let { p ->
        when (p) { "all" -> Permissions.GROUPS.keys; "none" -> emptySet(); else -> p.split(',').map { it.trim() }.toSet() }
    }
    val config = WebAppConfig(
        mode = if (a["runtime"] != null) "server" else if (local != null) "local" else "remote",
        url = a["url"] ?: "",
        name = name,
        fullscreen = a["fullscreen"] == "true",
        desktopMode = a["desktop"] == "true",
        keepScreenOn = a["keep-screen-on"] == "true",
        pullToRefresh = a["pull-to-refresh"] != "false",
        openExternalInBrowser = a["external"] != "inapp",
        orientation = a["orientation"] ?: "auto",
        statusBarColor = a["status-bar-color"] ?: "",
        navigationBarColor = a["nav-bar-color"] ?: "",
        splash = a["splash"] != "false",
        splashColor = a["splash-color"] ?: "",
        secure = a["secure"] == "true",
        askDownloadLocation = a["ask-download-location"] != "false",
        extras = Extras(
            port = a["port"]?.toInt() ?: 0,
            lan = a["lan"] == "true",
            adminHash = a["admin-password"]?.let { PasswordHash.create(it) } ?: "",
            envVars = a["env-file"]?.let { File(it).readText() } ?: "",
        ),
        injectCss = a["css-file"]?.let { File(it).readText() } ?: "",
        injectJs = a["js-file"]?.let { File(it).readText() } ?: "",
        notifications = "notifications" in perms, downloads = "downloads" in perms, camera = "camera" in perms,
        microphone = "microphone" in perms, location = "location" in perms, vibrate = "vibrate" in perms,
    )
    val files = local?.let { dir ->
        dir.walkTopDown().filter { it.isFile }.associate { it.relativeTo(dir).path.replace('\\', '/') to it.readBytes() }
    } ?: emptyMap()
    val iconFile = a["icon"]?.let { File(it) }
    val req = BuildRequest(
        packageName = a["package"] ?: ApkPatcher.suggestPackage(a["url"] ?: name),
        label = name,
        versionName = a["version-name"] ?: "1.0",
        versionCode = a["version-code"]?.toInt() ?: 1,
        config = config,
        localFiles = files,
        icon = { size -> renderIcon(size, name, iconFile) },
    )
    val key = a["key"]?.let { File(it) }?.takeIf { it.exists() }?.let { KeyMaterial.decode(it.readBytes()) }
        ?: CertGen.generate().also { k -> a["key"]?.let { File(it).writeBytes(k.encode()) } }

    val unsigned = ApkPatcher.patch(File(a["template"]!!).readBytes(), req)
    val tmp = File.createTempFile("unsigned", ".apk").apply { writeBytes(unsigned); deleteOnExit() }
    val out = File(a["out"] ?: "webapp.apk")
    ApkSigning.sign(tmp, out, key)
    println("Built ${out.absolutePath}  package=${req.packageName}  label=$name")
}

private fun usage(): Nothing {
    System.err.println(
        """
        usage: --template template.apk (--url URL | --local-dir DIR) [--name N] [--package P] [--out FILE]
               [--icon icon.png] [--version-name 1.0] [--version-code 1] [--key keyfile]
               [--permissions all|none|notifications,downloads,camera,microphone,location,vibrate]
               [--fullscreen] [--desktop] [--keep-screen-on] [--pull-to-refresh false] [--external inapp]
               [--orientation auto|portrait|landscape] [--status-bar-color #RRGGBB] [--nav-bar-color #RRGGBB]
               [--splash false] [--splash-color #RRGGBB] [--secure] [--ask-download-location false] [--css-file F] [--js-file F]
        """.trimIndent()
    )
    exitProcess(2)
}

private fun renderIcon(size: Int, name: String, file: File?): ByteArray {
    val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
    val src = file?.let { ImageIO.read(it) }
    if (src != null) {
        g.drawImage(src, 0, 0, size, size, null)
    } else {
        val hue = (name.hashCode() and 0x7FFFFFFF) % 360 / 360f
        g.color = Color.getHSBColor(hue, 0.55f, 0.85f)
        g.fillRoundRect(0, 0, size, size, size / 4, size / 4)
        g.color = Color.WHITE
        g.font = Font(Font.SANS_SERIF, Font.BOLD, size / 2)
        val letter = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"
        val fm = g.fontMetrics
        g.drawString(letter, (size - fm.stringWidth(letter)) / 2, (size - fm.height) / 2 + fm.ascent)
    }
    g.dispose()
    return ByteArrayOutputStream().also { ImageIO.write(img, "png", it) }.toByteArray()
}
