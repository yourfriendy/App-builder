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

## Build it with GitHub Actions

1. Push this repository to GitHub.
2. **Actions → Build WebApk Builder APK** runs on every push (tests, debug + release APK, uploaded as an artifact; pushing a tag like `v1.0.0` also creates a release).
3. Optional repository secrets for a stable release key: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Without them the release APK is signed with the debug key (still installable).
4. **Actions → Build Web App APK → Run workflow** builds a signed web-app APK for any URL in the cloud. Add a secret `WEBAPK_KEY_BASE64` (base64 of the key exported from the app's *My APKs* tab) so cloud builds update apps built on your phone.

Local build: `./gradlew :builder:assembleDebug` (needs JDK 17 and the Android SDK). Tests: `./gradlew :core:test`.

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
