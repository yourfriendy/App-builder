# AI_GUIDE.md - read this FIRST (written for AI assistants and new people)

You are working on **App-builder**. File types here: .md x8, .py x2. This file tells you where things are and how work is done here, so you do not have to explore. **Every token and every minute counts.**

## Project in 10 lines
- What it is: Android app that builds signed WebView APKs for a URL or an in-app web project, fully on the phone; CI builds the app.
- Main folders: `core/` pure-Kotlin patch+sign engine, `cli/` CLI over core, `template/` WebView shell patched into every generated app, `builder/` Compose app (Build / IDE / My APKs).
- Build/test: `./gradlew :core:test` (JVM, fast), `./gradlew :builder:assembleDebug` (builds template first, embeds it as assets/template.apk).
- Deployed by GitHub Actions: `.github/workflows/build-apk.yml` (the app) and `build-webapp.yml` (APK for any URL). Never push keystores or key.bin.
- Surprises: (1) template placeholders `com.placeholder.webapp`, `__WEBAPP_LABEL__`, `__VERSION_NAME__` are replaced inside the binary manifest by `AxmlPatcher`; (2) generated APKs are v2/v3-signed only (minSdk 24) so zip alignment survives; (3) the IDE edits web files only, no Java/Kotlin compile on device.

## 0a. WORKING METHOD - do exactly like this (the loop every AI and person follows)
1. **Plan first, in a file.** Big work gets a checklist plan in `docs/` (copy `docs/PLAN_TEMPLATE.md`). A new chat resumes from the plan: the first unchecked box is the next step. Tick it when done; add a Notes line and a log line.
2. **Be on the latest base:** `git fetch origin && git rebase origin/<main>` at the start of every task, before every commit and before every push. Never push from a stale base. Never force-push shared branches. If a push is rejected, stop and tell the owner.
3. **Research, then build.** Facts, formulas, tables, API behaviour: verify in at least two independent sources and record the links in the plan Notes. Do not invent data from memory.
4. **Definition of done for each step:** the code in its own file; a test that would fail if the feature broke; the build/syntax command passes; for UI, a screenshot at phone width that you actually LOOKED at; `STRUCTURE.md` updated; changelog line added; `python3 brain/brain.py check` passes.
5. **Wire every new feature in ALL the places it must appear** (menu/registry/router/docs/help text). List those places in section 4 so nobody forgets one.
6. **Push live after each finished backend step** (commit with attribution, rebase, push, verify with `git ls-remote`), then start the next step.
7. **Visible UI changes: show first, push after approval.** Build it, test it, send screenshots, commit locally, WAIT for the owner to say push.
8. **Decisions that belong to the owner** (tone, which events, which school/rule, pricing, wording) go in the plan under "Owner decisions pending". Do the work that does not depend on them, park the rest, say so plainly.
9. **Keep replies short:** what changed, what could not be verified, what the owner must decide. Say when you start and when a step is live.

## 0. Token-saver rules (the brain enforces most of them)
1. **Start with `python3 brain/brain.py brief "<task>"`** (~600 tokens) instead of reading this file and STRUCTURE.md whole (usually 10-50k tokens). Read one section only: `guide <section>`; one folder only: `map <DIR>`.
2. **Find by meaning:** `ctx "<task>"` -> best files, symbols, tests, lessons. **Find by name:** `find NAME`. **See a file cheaply:** `outline FILE`. **Read one symbol:** `show NAME`. Read ranges, never whole files.
3. **Before changing a symbol:** `impact NAME` (callers, importers, tests, blast radius). **After:** `tests-for FILE`, then `check --changed`.
4. **Run builds/tests through `run "<cmd>"`**: you get failures + summary only (full log is saved, grep it). Never paste a 400-line passing log into the chat.
5. Never read generated or built files (bundles, `dist/`, `build/`, minified, lockfiles).
6. Edit with exact small replacements. Do not rewrite whole files or re-paste big blocks. One build at the end, not after every edit.
7. **Terse output:** no narration ("let me check..."), no recap of what you just did, no asking permission for obvious steps, code/diff first. Final reply = what changed / what could not be verified / what the owner must decide.
8. Do not spawn sub-agents or search the web for things this file already answers. Ambiguous and cheap to redo: pick the most reasonable reading and say which; ask only for expensive or irreversible choices.
9. Whenever you add/rename/move/delete a file or add a feature, update `STRUCTURE.md` in the same change (`diff` lists new files not yet described; the pre-commit hook enforces it).
10. Something cost you time? `learn "what broke -> fix" --ref file --test testfile`. End of task? `retro` (it lists your mistakes, commands repeated 3x -> `recipe add`, find misses -> Router row / `bench add`). A saved command? `do NAME`. Work unfinished? `handoff "state"`. Done? one changelog line in section 7 + `check`.

## 1. Architecture in 10 lines
- Gradle modules: `:core` (JVM) <- `:cli`, `:builder` (Android, Compose) embeds the release APK of `:template` (Android WebView shell).
- Build flow (`BuildEngine.build`): read assets/template.apk -> `ApkPatcher.patch` (AxmlPatcher manifest edit, config json, www files, icons, `ApkZip.write` with 4-byte alignment) -> `ApkSigning.sign` (apksig v2+v3) -> `getPackageArchiveInfo` sanity check.
- Signing key: `CertGen` makes an RSA-2048 self-signed cert in pure DER; stored in filesDir/signing/key.bin (`KeyMaterial.encode`).
- Runtime config of generated apps: assets/webapp_config.json (`WebAppConfig` in core, `AppConfig` in template).
- Permissions: `Permissions.GROUPS` in core maps UI toggles to manifest permissions that stay or are removed.

## 2. Router - "if the request is about X, go to Y"
| The request is about | Start in (files) | Symbols to search |
|---|---|---|
| patching the manifest / permissions | `core/.../AxmlPatcher.kt`, `Permissions` in `WebAppConfig.kt` | `AxmlPatcher`, `Permissions` |
| zip / alignment / signing | `core/.../ApkZip.kt`, `ApkSigning.kt`, `CertGen.kt` | `ApkZip`, `CertGen`, `ApkSigning` |
| what a build does | `core/.../ApkPatcher.kt`, `builder/.../BuildEngine.kt` | `ApkPatcher`, `BuildEngine` |
| generated app behaviour (webview, downloads, notifications) | `template/.../MainActivity.kt`, `Downloads.kt`, `Notifier.kt`, `Scripts.kt` | `MainActivity`, `Bridge` |
| new build option | `BuildForm`/`AppViewModel.build` -> `WebAppConfig` -> `AppConfig` -> `MainActivity` | `BuildForm`, `WebAppConfig` |
| builder UI | `builder/.../ui/*.kt`, `MainActivity.kt` | `BuildScreen`, `IdeScreen`, `ApksScreen` |
| IDE projects | `builder/.../ProjectStore.kt`, `ui/IdeScreen.kt`, `ui/Highlight.kt` | `ProjectStore`, `Highlighter` |
| CI | `.github/workflows/*.yml` | |

## 3. Commands
| What | Command |
|---|---|
| Session start (rules + project + status + handoff [+ task context]) | `python3 brain/brain.py brief "task"` |
| Context for a task / find a symbol / outline / read a symbol | `ctx "task"` / `find NAME` / `outline FILE` / `show NAME` |
| Who uses it? Which tests? | `impact NAME` / `tests-for FILE` |
| Run something, see only failures | `run "<cmd>"` |
| What did I change? | `diff` (`--hunks`) |
| Everything (index, structure, secrets, build, syntax, tests; `--changed` = only relevant tests) | `check [--changed]` |
| Keep memory true | `learn "..." --ref x --test t` / `audit` / `handoff "note"` / `structure --draft` |
| Get better with use | `retro` / `recipe add NAME "cmd"` + `do NAME` / `bench add "words" file` + `bench` |
| One-file inventory of the whole project | `inventory` -> `docs/ALL_FEATURES.md` |
(all start with `python3 brain/brain.py`)
| Build / test the project | `./gradlew :core:test` / `./gradlew :builder:assembleDebug` |

## 4. Rules and gotchas (learned the hard way - add one line each time something cost you time)
- Generated files (never hand-edit): `builder/build/generated/templateAssets/template.apk`, `symbols.idx`.
- Places a new feature must be registered: new build option = `BuildForm`, `AppViewModel.build`, `WebAppConfig.toJson`, `AppConfig`, the UI in `BuildScreen`, README. New permission = `Permissions.GROUPS`, template `AndroidManifest.xml`, `WebAppConfig` flag.
- If the template package/placeholder strings change, update `ApkPatcher.PLACEHOLDER_*` and `template/build.gradle.kts` together.
- Run `./gradlew :core:test` after touching core; the fixture `core/src/test/resources/template-fixture.apk` was made with `aapt`.
- Naming / numbering / ordering conventions:
- Things that look wrong but are intentional:

## 5. Deliver
- How a change reaches users (branch, CI, deploy), what to verify after it is live, who approves what.

## 6. Keeping this file alive
- `python3 brain/brain.py index` rewrites the AUTO block below and `symbols.idx`. The git pre-commit hook (`python3 brain/brain.py hooks`, once per clone) does it on every commit and blocks a commit when STRUCTURE.md is stale.
- The hand-written parts change only when behaviour or workflow changes. After every task add one changelog line.

## 7. State and changelog (newest last; keep it to ~25 lines, merge old ones)
- App-builder brain installed.

## 8. Auto-generated map (do not edit)
<!-- AUTO:START (rewritten by `python3 brain/brain.py index`; keep this block small) -->
_2026-12-24: 112 files, 10,851 lines, 343 symbols. Biggest areas:_

| Area | Files | Lines |
|---|---:|---:|
| `builder` | 31 | 4,149 |
| `brain` | 7 | 2,126 |
| `template` | 35 | 1,974 |
| `core` | 13 | 1,154 |
| `(root)` | 13 | 991 |
| `.github` | 2 | 158 |
| `cli` | 2 | 131 |
| `.claude` | 3 | 97 |
| `docs` | 3 | 56 |
| `.githooks` | 1 | 8 |
| `gradle` | 2 | 7 |
<!-- AUTO:END -->
