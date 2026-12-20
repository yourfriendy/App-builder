# STRUCTURE.md - every file and what it does

One line per file: ``- `path` — what it does``. `python3 brain/brain.py structure` fails if a file is missing here.
Rule: add/rename/move/delete a file => update this file in the same change. Do not read it whole: `brain.py map DIR`.

### Added 2026-12-20
- `.gitignore` — ignores Gradle/Android build output, local.properties and keystores
- `README.md` — App-builder
- `docs/AI_START_HERE.md` — AI start here (App-builder)
- `docs/PLAN_TEMPLATE.md` — PLAN: <name of the work>   (copy this file to docs/<NAME>_PLAN.md)

### Added 2026-12-20
- `.github/workflows/build-apk.yml` — CI: runs core tests, builds debug+release builder APKs, uploads artifacts, publishes releases on v* tags
- `.github/workflows/build-webapp.yml` — Turns any website into a signed APK in the cloud (same engine as the on-device builder).
- `build.gradle.kts` — root Gradle file: plugin versions (AGP 8.5.2, Kotlin 2.0.20)
- `builder/build.gradle.kts` — The generated apps are built from the :template module. Its release APK is embedded into this app
- `builder/src/main/AndroidManifest.xml` — Needed to hand the APK that was just built to the system package installer.
- `builder/src/main/java/com/webapkbuilder/app/AppViewModel.kt` — Every option of the Build tab.
- `builder/src/main/java/com/webapkbuilder/app/BuildEngine.kt` — Everything needed for one build (a snapshot of the form, safe to use on a background thread).
- `builder/src/main/java/com/webapkbuilder/app/Installer.kt` — opens the system installer / share sheet for a built APK via FileProvider
- `builder/src/main/java/com/webapkbuilder/app/MainActivity.kt` — Compose host: bottom navigation, snackbar, file pickers (save as, key export/import)
- `builder/src/main/java/com/webapkbuilder/app/ProjectStore.kt` — Web projects edited in the in-app IDE. Each project is a folder of plain files in the app's private storage.
- `builder/src/main/java/com/webapkbuilder/app/ui/ApksScreen.kt` — My APKs tab: list of built APKs with install/share/save/delete and signing-key export/import
- `builder/src/main/java/com/webapkbuilder/app/ui/BuildScreen.kt` — Build tab: source, app identity, icon, permissions, behavior, advanced options, build log and result
- `builder/src/main/java/com/webapkbuilder/app/ui/CodeEditor.kt` — monospace editor with syntax highlighting and a symbol insert bar
- `builder/src/main/java/com/webapkbuilder/app/ui/Common.kt` — shared Compose widgets: Section card, SettingSwitch, prompt/confirm dialogs
- `builder/src/main/java/com/webapkbuilder/app/ui/Highlight.kt` — Small regex based syntax highlighter for HTML, CSS, JavaScript and JSON.
- `builder/src/main/java/com/webapkbuilder/app/ui/IdeScreen.kt` — IDE tab: project list, file menu, editor, live preview dialog, build shortcut
- `builder/src/main/java/com/webapkbuilder/app/ui/Theme.kt` — Material 3 theme with dynamic colors
- `builder/src/main/res/drawable/ic_launcher_foreground.xml` — builder app icon foreground (globe)
- `builder/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` — builder adaptive launcher icon
- `builder/src/main/res/values/colors.xml` — builder launcher icon background color
- `builder/src/main/res/values/themes.xml` — builder base theme
- `builder/src/main/res/xml/file_paths.xml` — FileProvider paths: private apks/ folder
- `cli/build.gradle.kts` — JVM application module wrapping core as a command line tool
- `cli/src/main/kotlin/com/webapkbuilder/cli/Cli.kt` — command line entry point: patch + sign a web-app APK from flags (used by CI)
- `core/build.gradle.kts` — JVM library module with apksig dependency and JUnit
- `core/src/main/kotlin/com/webapkbuilder/core/ApkPatcher.kt` — local mode: relative path (e.g. "index.html", "css/app.css") -> bytes, stored under assets/www
- `core/src/main/kotlin/com/webapkbuilder/core/ApkSigning.kt` — Signs with APK Signature Scheme v2+v3 (minSdk 24, so no v1 JAR signature, which keeps alignment intact).
- `core/src/main/kotlin/com/webapkbuilder/core/ApkZip.kt` — APK zip reader and writer with 4-byte alignment of stored entries
- `core/src/main/kotlin/com/webapkbuilder/core/AxmlPatcher.kt` — edits compiled binary AndroidManifest.xml: string pool, permission removal, versionCode
- `core/src/main/kotlin/com/webapkbuilder/core/CertGen.kt` — A signing identity: RSA private key + self-signed certificate. Pure JDK, works on Android too.
- `core/src/main/kotlin/com/webapkbuilder/core/WebAppConfig.kt` — Everything the generated app reads at runtime from assets/webapp_config.json.
- `core/src/test/kotlin/com/webapkbuilder/core/CoreTest.kt` — unit tests: manifest patching, permissions, alignment, icons, signing, key round trip
- `core/src/test/resources/template-fixture.apk` — aapt-built stand-in template APK used by the unit tests
- `gradle.properties` — Gradle JVM args and AndroidX flags
- `gradle/wrapper/gradle-wrapper.jar` — Gradle wrapper launcher
- `gradle/wrapper/gradle-wrapper.properties` — pins Gradle 8.9
- `gradlew` — Copyright © 2015-2021 the original authors.
- `gradlew.bat` — Gradle wrapper script for Windows
- `settings.gradle.kts` — declares modules core, cli, template, builder and repositories
- `template/build.gradle.kts` — These three values are placeholders: the builder patches them inside the compiled APK.
- `template/src/main/AndroidManifest.xml` — Always kept
- `template/src/main/java/app/webshell/runtime/AppConfig.kt` — Reads assets/webapp_config.json, which the builder rewrites for every generated app.
- `template/src/main/java/app/webshell/runtime/Downloads.kt` — Regular http(s) download through the system DownloadManager (shows its own progress notification).
- `template/src/main/java/app/webshell/runtime/MainActivity.kt` — the generated app: WebView, permissions, downloads, file chooser, JS bridge, offline page
- `template/src/main/java/app/webshell/runtime/Notifier.kt` — shows Android notifications for the Web Notification polyfill
- `template/src/main/java/app/webshell/runtime/Scripts.kt` — JavaScript injected into the page.
- `template/src/main/res/drawable/ic_stat.xml` — notification small icon
- `template/src/main/res/values/themes.xml` — template theme (no action bar)
