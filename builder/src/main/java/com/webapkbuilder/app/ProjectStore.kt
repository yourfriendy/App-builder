package com.webapkbuilder.app

import android.content.Context
import java.io.File

enum class ProjectTemplate { STARTER, BLANK, PYTHON, PHP }

/** Web projects edited in the in-app IDE. Each project is a folder of plain files in the app's private storage. */
class ProjectStore(private val ctx: Context) {
    val root = File(ctx.filesDir, "projects").apply { mkdirs() }

    fun list(): List<String> =
        root.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sortedBy { it.lowercase() } ?: emptyList()

    fun dir(project: String): File = File(root, project)

    fun sanitize(name: String): String = name.trim().replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('.', '_').take(48)

    fun create(rawName: String, template: ProjectTemplate): String {
        val name = sanitize(rawName)
        require(name.isNotEmpty()) { "Enter a project name" }
        val dir = dir(name)
        require(!dir.exists()) { "A project called \"$name\" already exists" }
        dir.mkdirs()
        when (template) {
            ProjectTemplate.PYTHON -> copyAssets("python", name, "")
            ProjectTemplate.PHP -> copyAssets("php", name, "")
            ProjectTemplate.BLANK -> write(name, "index.html", BLANK_HTML)
            ProjectTemplate.STARTER -> {
                write(name, "index.html", STARTER_HTML)
                write(name, "style.css", STARTER_CSS)
                write(name, "app.js", STARTER_JS)
            }
        }
        return name
    }

    fun uniqueName(base: String): String {
        val b = sanitize(base).ifEmpty { "project" }
        if (!dir(b).exists()) return b
        var i = 2
        while (dir("$b-$i").exists()) i++
        return "$b-$i"
    }

    /** Creates a project from already-validated files (ZIP import). */
    fun importFiles(name: String, files: Map<String, ByteArray>) {
        dir(name).mkdirs()
        for ((path, bytes) in files) {
            val f = resolve(name, path)
            f.parentFile?.mkdirs()
            f.writeBytes(bytes)
        }
    }

    fun isText(path: String): Boolean = path.substringAfterLast('.', "").lowercase() in TEXT_EXTENSIONS

    fun size(project: String, path: String): Long = resolve(project, path).length()

    /** Copies a starter project that ships in the app's assets (the repository's samples folder). */
    private fun copyAssets(path: String, project: String, relative: String) {
        val children = ctx.assets.list(path).orEmpty()
        if (children.isEmpty()) write(project, relative, ctx.assets.open(path).bufferedReader().use { it.readText() })
        else for (c in children) copyAssets("$path/$c", project, if (relative.isEmpty()) c else "$relative/$c")
    }

    fun deleteProject(project: String) { dir(project).deleteRecursively() }

    fun files(project: String): List<String> {
        val base = dir(project)
        return base.walkTopDown().filter { it.isFile }.map { it.relativeTo(base).path.replace('\\', '/') }.sorted().toList()
    }

    fun read(project: String, path: String): String = resolve(project, path).readText()

    fun write(project: String, path: String, text: String) {
        val f = resolve(project, path)
        f.parentFile?.mkdirs()
        f.writeText(text)
    }

    fun deleteFile(project: String, path: String) { resolve(project, path).delete() }

    fun rename(project: String, from: String, to: String) {
        val target = resolve(project, to)
        require(!target.exists()) { "$to already exists" }
        target.parentFile?.mkdirs()
        require(resolve(project, from).renameTo(target)) { "Could not rename" }
    }

    /** All files of a project, ready to be bundled into assets/www of the generated app. */
    fun collect(project: String): Map<String, ByteArray> {
        val base = dir(project)
        val total = base.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        require(total <= com.webapkbuilder.core.ProjectZip.MAX_TOTAL_BYTES) { "The project is ${total / 1024 / 1024} MB; the limit is ${com.webapkbuilder.core.ProjectZip.MAX_TOTAL_BYTES / 1024 / 1024} MB" }
        return base.walkTopDown().filter { it.isFile }.associate { it.relativeTo(base).path.replace('\\', '/') to it.readBytes() }
    }

    private fun resolve(project: String, path: String): File {
        val base = dir(project).canonicalFile
        val f = File(base, path).canonicalFile
        require(f.path.startsWith(base.path + File.separator)) { "Invalid path: $path" }
        return f
    }

    private companion object {
        val TEXT_EXTENSIONS = setOf("html", "htm", "css", "js", "mjs", "cjs", "ts", "tsx", "jsx", "json", "md", "txt", "svg", "xml", "csv", "yml", "yaml", "webmanifest", "vue", "scss", "less", "ini", "map", "py", "php")
        const val BLANK_HTML = """<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>My App</title>
</head>
<body>
  <h1>Hello!</h1>
</body>
</html>
"""
        const val STARTER_HTML = """<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>My App</title>
  <link rel="stylesheet" href="style.css">
</head>
<body>
  <main>
    <h1>Hello from my app</h1>
    <p>Edit these files in the IDE tab, then tap Build.</p>
    <button id="count">Tapped 0 times</button>
    <button id="notify">Send a notification</button>
    <button id="save">Download a file</button>
  </main>
  <script src="app.js"></script>
</body>
</html>
"""
        const val STARTER_CSS = """body {
  margin: 0;
  font-family: system-ui, sans-serif;
  background: #0f172a;
  color: #e2e8f0;
  display: grid;
  place-items: center;
  min-height: 100vh;
  text-align: center;
}
button {
  display: block;
  margin: 12px auto;
  padding: 12px 20px;
  border: 0;
  border-radius: 12px;
  background: #2563eb;
  color: white;
  font-size: 16px;
}
"""
        const val STARTER_JS = """let taps = 0;
const count = document.getElementById('count');
count.addEventListener('click', () => {
  taps++;
  count.textContent = 'Tapped ' + taps + ' times';
});

document.getElementById('notify').addEventListener('click', async () => {
  const permission = await Notification.requestPermission();
  if (permission === 'granted') new Notification('Hello', { body: 'This is a native Android notification.' });
});

document.getElementById('save').addEventListener('click', () => {
  const blob = new Blob(['Hello from my app\n'], { type: 'text/plain' });
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = 'hello.txt';
  a.click();
});
"""
    }
}
