# WebApk Builder

An Android app that turns any website (or a small web project you write in the built-in IDE) into an installable, signed APK, **entirely on the phone**. A GitHub Actions workflow builds the app itself, and a second workflow builds a web-app APK for any URL in the cloud.

## What the app does

| Tab | What it does |
|---|---|
| **Build** | Enter a URL (or pick an IDE project), name, package, icon and options, press *Build APK*. Install, share or save the result. |
| **IDE** | Create web projects (HTML/CSS/JS/JSON), edit with syntax highlighting and a symbol bar, preview them live, and build them into an offline APK. |
| **My APKs** | Everything you built, with Install / Share / Save as / Delete, plus export/import of the signing key. |

Generated apps include: WebView with JavaScript and DOM storage, cookies, pull-to-refresh, offline retry page, fullscreen / orientation / keep-screen-on / desktop-site options, file uploads, camera, microphone and location requests from web pages, **downloads** (DownloadManager plus `blob:` and `data:` downloads), the **Web Notification API** mapped to real Android notifications, external-link handling, fullscreen video, custom CSS/JS injection, and an optional list of permissions (notifications, storage, camera, microphone, location, vibration) that are really removed from the manifest when switched off.

## How "compile natively on the phone" works

The repo contains a ready-made **template app** (`:template`, a WebView shell). It is built once by Gradle and embedded in the builder app as `assets/template.apk`. For every build the builder (`:core`, pure Kotlin):

1. rewrites the compiled `AndroidManifest.xml` (package name, label, version, removes unused `<uses-permission>` elements),
2. writes `assets/webapp_config.json` (URL, options) and, for IDE projects, the project files under `assets/www/`,
3. replaces the launcher icons,
4. re-zips the APK with 4-byte alignment (required for `resources.arsc` on Android 11+),
5. signs it with APK Signature Scheme v2/v3 using a key generated on the device.

No Android SDK, aapt or Gradle is needed on the phone. The IDE edits **web code**; it does not compile Java/Kotlin on the device. To change the native shell itself, edit `:template` and let GitHub Actions rebuild everything.

## Newer features

- **ZIP projects:** import a zipped website or a Vite / React / Vue / Angular `dist` build (Studio tab or Build tab). The folder holding `index.html` becomes the site root, it is served from the root URL with single-page-app fallback, and projects can be exported back to ZIP. Limit: 80 MB unpacked.
- **Save-file popup** in generated apps: rename the download, choose Downloads, Documents or any folder, optional sub-folder.
- **Appearance:** color picker for status bar, navigation bar and splash, logo cropper, live phone preview, screenshot blocking.

## Studio

- **Paste code** turns clipboard HTML (or a fenced code block from a chat) into a project and previews it.
- **Preview** in phone, tablet or desktop width with a JavaScript console.
- **Code tools:** undo/redo, copy, cut, paste, find and replace, duplicate/delete line, comment toggle, text size.
- **AI assistant:** add your own Claude, OpenAI, Gemini, OpenRouter, Groq or custom OpenAI-compatible model. Keys are encrypted with the Android Keystore; the open file and file names are sent to the chosen provider.

## Edit and rebuild

In **My APKs**, *Edit & rebuild* reads the settings, icon and bundled files back out of a built APK. The package name is locked and the APK is signed with the same key as before (older keys are kept on the phone), so it installs as an update. *Edit code* opens a bundled project in the Studio.

Icons are from [Lucide](https://lucide.dev) (ISC License).

## Monetization and native features

- **Ads:** AdMob banner and interstitial, a consent form (UMP), test-ads mode, and AdSense on your own website through Google's WebView API for Ads. Apps with ads are built from a separate template that includes the Google Mobile Ads SDK; apps without ads contain no ad code. Follow AdSense/AdMob program policies.
- **Menu:** top toolbar, up to five bottom tabs, floating WhatsApp/call/email/link button, exit confirmation.
- **Native:** `navigator.share`, `window.print`, app lock, domain deep links, rating prompt, update/announcement popups from a JSON file, hidden page elements, text size, auto-reload.
- **Magic fill:** reads the name, logo and color from a website.

The plan and its status are in [PLAN.md](PLAN.md).

## Backend apps (Python and PHP add-ons)

Put `server/app.py` (Flask/WSGI) or `server/index.php` in a project. Optional: `server/schema.sql` (creates tables; write it with `IF NOT EXISTS`) and `server/tests.json`. The database path is in `APP_DB`.

Build options: port, start page, admin password, admin console (`/__admin`: status, SQL, API tester, tests, logs, database backup), server button, Wi-Fi access, environment variables. Environment variables can be read by anyone who unpacks the APK, and Wi-Fi access is plain HTTP.

Tests: `python3 tests/backend_test.py` (desktop), and CI runs each sample's tests on an Android emulator.

## Build it with GitHub Actions

1. Push this repository to GitHub.
2. **Actions → Build WebApk Builder APK** runs on every push (tests, debug + release APK, uploaded as an artifact; pushing a tag like `v1.0.0` also creates a release).
3. Optional repository secrets for a stable release key: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Without them the release APK is signed with the debug key (still installable).
4. **Actions → Build Web App APK → Run workflow** builds a signed web-app APK for any URL in the cloud. Add a secret `WEBAPK_KEY_BASE64` (base64 of the key exported from the app's *My APKs* tab) so cloud builds update apps built on your phone.

Local build: `./gradlew :builder:assembleDebug` (needs JDK 17 and the Android SDK). Tests: `./gradlew :core:test`.

## Releases, in-app updates and the signing key

- Every push to `main` builds the app, signs the release APK with the key stored in the repository secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) and publishes a GitHub Release `v1.0.<run number>`. The build refuses to publish if the keystore secret is missing, so a debug-signed build can never reach users.
- The app version is `1.0.<run number>` (also the Android `versionCode`). **My APKs → App updates** (and a check at every start) reads the latest release, downloads the APK, verifies it has the same package and the same signing certificate as the installed app, then opens the system installer.
- Install the release APK from the Releases page once; after that updates come from inside the app. A debug build or a build signed with another key cannot be updated in place.
- Keep a private backup of the keystore: GitHub secrets cannot be read back, and a new key means everyone must uninstall once.
- `WEBAPK_KEY_BASE64` holds the key used by the *Build Web App APK* workflow. Import the same file in the app (**My APKs → Import key**) and web apps built on the phone and in the cloud update each other.

## Layout

```
core/      pure-Kotlin engine: AxmlPatcher, ApkZip, CertGen, ApkSigning, ApkPatcher (+ unit tests)
cli/       command line wrapper around core, used by the Build Web App APK workflow
template/  the WebView shell that becomes every generated app
builder/   the Compose app (Build, IDE, My APKs)
```

## Known limits

- Web notifications work while the app is running or recently in the background. There is no push service, so nothing arrives after Android kills the app.
- Sites that block embedded WebViews (for example Google sign-in) will still block the generated app.
- Generated apps are signed with *your* key. Keep an exported copy: without it, an installed app can only be updated after uninstalling it.
- The patching/signing core is tested on a JVM against `aapt`, `apksigner` and `zipalign`. The Android UI and the template were written without an Android SDK in the authoring environment, so the first CI run is the first full compile; expect to fix small build errors if any appear.
