# Handoff: MVP 1.5 — Downloads (F2)

_Written 2026-12-14 by the orchestrator session that finished the tabs track (batches 1–4). Read `CLAUDE.md`, `AGENTS.md` and `orchestration/STATE.md` first._

## Goal
Tapping a download link saves the file to the phone's **Downloads** folder, shows progress and a completion notification, and the file opens from that notification (MVP F2, smoke step 5: "Download a PDF, then open it from the notification").

## Where things are today (verified 2026-12-14)
- Gecko hands every download to `ZenGeckoSession.onExternalResponse(session, response: WebResponse)` → `downloadListener?.onDownloadRequest(response)` (`app/src/main/java/app/zen/browser/gecko/ZenGeckoSession.kt:199-210`, interface at `:400`).
- `MainViewModel` sets that listener per session and **drops the download**: closes `request.body` and emits `BrowserEvent.Message("Downloads aren't supported yet")` (`ui/main/MainViewModel.kt:458-465`).
- `service/DownloadService.kt` (58 lines, never started by anything) re-requests the URL through Android's `DownloadManager` into `setDestinationInExternalFilesDir` (app-private, not the Downloads folder). Re-fetching loses the page's cookies/session and cannot work for `blob:`/`data:` URLs or POST results, so **don't build on it as is**; replace or rewrite it.
- Manifest: `DownloadService` declared with `foregroundServiceType="dataSync"`; `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` and `POST_NOTIFICATIONS` are declared (`AndroidManifest.xml:8-17, 101-104`). A comment at `:12-13` says storage permissions were removed because downloads weren't implemented. `ZenFileProvider` exists (`provider/ZenFileProvider`, authority `${applicationId}.fileprovider`, `AndroidManifest.xml:124-132`).
- `POST_NOTIFICATIONS` is **not granted** on the test phone (`dumpsys package app.zen.browser` showed `granted=false`); nothing in the app asks for it yet.
- Test phone: Xiaomi/MIUI, arm64; the app targets SDK 37. Check the Android version with `adb shell getprop ro.build.version.sdk` if it matters. MVP device floor is Android 13+, `minSdk` 26.

## Recommended approach (Firefox for Android does the same: it streams the response Gecko already has)
1. **Stream `WebResponse.body`** (an `InputStream`) to a file instead of re-downloading. Do the I/O off the main thread in a foreground service (`dataSync`) so it survives leaving the app; show a progress notification, then a completion notification ("Download complete · Tap to open") whose tap opens the file with `ACTION_VIEW` + `FLAG_GRANT_READ_URI_PERMISSION`, plus a failure notification.
2. **Destination:** API 29+: `MediaStore.Downloads` (`IS_PENDING=1` while writing, then 0) — no storage permission needed and the file shows in Files/Downloads. API 26–28: decide (app-specific `getExternalFilesDir(DIRECTORY_DOWNLOADS)` + FileProvider is the no-permission option); record the choice in DECISIONS.md.
3. **Filename / type:** from `Content-Disposition` (`filename*=` RFC 5987 first, then `filename=`), else the URL's last path segment, else "download"; MIME from `Content-Type`; add an extension from the MIME type when missing; strip path separators/control chars; let MediaStore de-duplicate names. Put this in a small pure Kotlin file with **unit tests** (quoted names, UTF-8 `filename*`, no header, query strings, `blob:`/`data:` URLs, missing extension).
4. **Notification permission:** on Android 13+, ask for `POST_NOTIFICATIONS` the first time a download starts (from the Activity, e.g. via a `BrowserEvent`). If refused, still download and show an in-app snackbar "Saved to Downloads" with an Open action.
5. **In-app feedback:** snackbar "Downloading <name>…" when it starts. Private tabs (`isIncognito`) download too but keep no record. No downloads list screen in this task.
6. Remove the "Downloads aren't supported yet" message and the matching line in STATE.md "Known gaps"; update the manifest comment.

Open questions for the user (ask with AskUserQuestion before building if they matter to the design): confirm-before-download dialog (Firefox shows a "Download <name> (size)?" prompt) vs start immediately; behaviour for very large files on mobile data.

## Constraints
- Scope: `gecko/ZenGeckoSession.kt` (only if the listener needs more data), `ui/main/MainViewModel.kt`, `ui/main/MainActivity.kt` (permission request + snackbar), `service/DownloadService.kt` (rewrite), a new pure helper + its test under `app/src/test/java/app/zen/browser/`, `AndroidManifest.xml`. No new dependencies or version changes without the user's approval (AGENTS.md rule 3).
- Don't read the root `*.txt`/`*.log` dumps or `app/build/`. Never touch `local.properties`, keystores or tokens.
- Hooks: a Fact-Forcing Gate blocks the first Write/Edit of each file (and the first Bash). Answer what it asks (callers with file:line, no duplicate exists, data touched, the user's verbatim instruction) and run a separate Grep/Glob whose path contains the target file, then retry.

## Workflow (user's standing rules)
- Git: new branch `feat/downloads` from `master`; short Conventional Commit titles (e.g. `feat: save downloads to the Downloads folder`); end every commit message with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`; merge into `master` with `--no-ff`; no remote, so give a brief, non-technical PR summary in chat. Docs (BUGLOG/DECISIONS/STATE) in their own `docs:` commit.
- Build + tests: `.\orchestration\bin\verify-build.ps1 -Tasks ':app:assembleGeckoviewDebug',':app:testGeckoviewDebugUnitTest'` (8–11 min; run in the background). Baseline: 83 tests, 0 failures (`build-20261214-134009.log`). Quote the result.
- Act, don't recommend: install and check on the phone yourself; stop only for the user's on-phone install acceptance or a decision.

## Phone check (adb)
- Device `JRWKZ9IZ956DO7PJ`; a second wireless entry often appears, so always `adb -s JRWKZ9IZ956DO7PJ`. In Git Bash set `MSYS_NO_PATHCONV=1`; install with the Windows path `adb -s JRWKZ9IZ956DO7PJ install -r D:/Zen-android/app/build/outputs/apk/geckoview/debug/app-geckoview-debug.apk` in the background (the user must accept a prompt on the phone; `INSTALL_FAILED_USER_RESTRICTED` = not accepted).
- **Every install wipes the app's data** (MIUI does a fresh install, BUG-013); that's expected.
- Steps: open a small PDF link (e.g. `https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf`) → permission prompt → progress then completion notification → tap opens a PDF viewer; the file is in Downloads (`adb shell ls /sdcard/Download`); a second download of the same file gets a distinct name; a download from a page that needs cookies still works; a `data:`/`blob:` download if you can find one. Screenshot with `adb exec-out screencap -p`; avoid `uiautomator dump` while a snackbar Undo is pending.
- Don't change phone system settings (density, accessibility, etc.) without the user's OK.

## Done when
- [ ] Downloads land in Downloads, with progress/complete/failed notifications; tap opens the file.
- [ ] Filename/MIME helper unit-tested; full build + all tests green, result quoted.
- [ ] Phone check done (or what was skipped stated plainly).
- [ ] STATE.md (In flight → Done, Known gaps), DECISIONS.md (destination + prompt choices), BUGLOG.md (any bug hit), MVP.md 1.5 marked DONE.
- [ ] Branch merged with `--no-ff`, PR summary given to the user.
