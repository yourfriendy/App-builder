# Feature plan

One place for the plan. Items are ticked only after the code is written; "verified" notes say how far each was checked.

## Phase 0 · Foundation
- [x] Config model for the new options (core) + validation + unit tests
- [x] Two templates: `plain` (no ad SDK) and `ads` (Google Mobile Ads + consent)
- [x] Toolchain bump needed by the ad SDK (Kotlin 2.1, AGP 8.7)

## Phase 1 · Earn money
- [x] AdMob banner (top or bottom)
- [x] AdMob full-screen (interstitial) ads with a page interval and minimum gap
- [x] AdSense on your own website (Google WebView API for Ads)
- [x] EU/UK consent form (Google UMP)
- [x] Test-ads switch (Google test IDs)

## Phase 2 · Native navigation
- [x] Top toolbar: back, title, refresh, share
- [x] Bottom tab bar (up to 5 tabs)
- [x] Floating contact button (WhatsApp, call, email, link)
- [x] Confirm before exit

## Phase 3 · Native features for web pages
- [x] `navigator.share` opens the Android share sheet
- [x] `window.print()` prints or saves as PDF
- [x] "Rate this app" prompt
- [x] Update popup and announcements from a JSON file you host

## Phase 4 · Security and links
- [x] App lock with the phone's screen lock / fingerprint
- [x] Open links to your domain in the app (deep links)

## Phase 5 · Content and reliability
- [x] Hide page elements by CSS selector
- [x] Text size
- [x] Reload automatically when the internet returns, custom offline message

## Phase 6 · Builder
- [x] "Magic fill": name, logo and colour read from the website
- [x] New Menu and Earn tabs; Edit & rebuild keeps all new options

## Phase 7 · Ship
- [x] Core tests pass
- [x] CI builds both templates and the app
- [x] Release published

## Verification
- Core: 21 unit tests pass.
- CI run 9: both templates and the app compiled; released as v1.0.9.
- Released templates patched and checked with apksigner, zipalign and aapt (test ads, AdSense-only, no ads).
- **Not yet tried on a phone:** ads loading, consent form, toolbar/tabs/button, app lock, share/print, popups, magic fill, new builder tabs.

## Round 2 · Backends and add-ons (downloaded only when wanted)
- [x] SQL database (SQLite) for any app: `AppDB.query(sql, params)`
- [x] Add-on manager in the builder: download, verify, delete
- [x] Python backend add-on (Flask/WSGI, SQLite)
- [x] PHP backend add-on (SQLite)
- [x] Projects with `server/` files detected, imported and editable
- [x] Emulator test in CI that starts each backend app and calls it
- [ ] Extra Python packages from PyPI (pure-Python)
- [ ] Public link (ngrok) for backend apps
- [ ] Node.js backend add-on

## Not in this round (and why)
- Push notifications: needs your own Firebase project and a server to send from.
- In-app purchases, Play Store `.aab` upload: need Play Console setup; APKs built here are for direct install.
- iOS: different platform, needs a Mac build.

## Round 2 status
- Emulator (x86_64, Android 11): Python and PHP sample apps start their server and answer with HTTP 200.
- Compiled but **not tried on a device**: SQL bridge, add-on download screen, Studio import of server projects.
- Remaining: PyPI packages, ngrok link, Node.js.

## Round 3 · Backend setup and testing
- [x] Port, start page, Wi-Fi access, environment variables
- [x] Admin password (preset or first-run), admin console with SQL, API tester, logs, backup
- [x] Schema file, tests.json runner, desktop test suite, CI emulator tests
- [x] Python and PHP starter projects in Studio
