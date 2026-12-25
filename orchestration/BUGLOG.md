# Bug log

Both agents use this log:
- **Before fixing** a bug or build failure, search this file for the error text or the file name. The fix may already be known.
- **After fixing**, after a fix fails, or after a file takes 3 or more edits to get right, append an entry (newest at the bottom).

Keep each entry short. Evidence means a file:line, a command, or a log excerpt. Don't paste whole logs.

```
## BUG-NNN — <short title>
- first seen / last seen: YYYY-MM-DD / YYYY-MM-DD   (occurrences: N)
- symptom: <exact error message, first line>
- where: <file:line or task, e.g. :app:kaptGeckoviewDebugKotlin>
- root cause: <confirmed cause, or "unconfirmed: <hypothesis>">
- fix: <what changed + commit, or "open">
- tried and failed: <approaches that did NOT work, so nobody repeats them>
- test: <path of the check that stops it coming back, or "none: <why>">
- tags: <kapt, hilt, room, gradle, compose, geckoview, ...>
```

---

## BUG-001: Room KAPT rejects Kotlin metadata 2.1.0 (blocked the build) [FIXED / stale]
- first seen / last seen: 2026-12-08 / 2026-12-08   (occurrences: 1+; not reproduced 2026-12-12)
- symptom: `IllegalArgumentException: Provided Metadata instance has version 2.1.0, while maximum supported version is 2.0.0`
- where: `:app:kaptGeckoviewDebugKotlin`, in `androidx.room.processor.DatabaseProcessor` / `CustomConverterProcessor`. Source: `docs/archive/kapt-investigation/ZEN_MOBILE_PHASE7_HILT_FAILURE_REPORT.md:5-24`.
- root cause: the Phase 7 report was written against Room 2.6.1 / Hilt 2.51 (`:61-65`, `:135-140`). Its stack trace uses Room 2.6's shaded `androidx.room.jarjarred.kotlinx.metadata` package (`:9`). The pins have since been bumped to Room 2.7.2 (`gradle.properties:47`) and Hilt 2.55 (`gradle.properties:50`). Inference: Room 2.7's newer kotlin-metadata reads Kotlin 2.1 metadata.
- fix: already in the working tree via the Room 2.7.2 / Hilt 2.55 pins (no record of who made the bump, or when). Verified 2026-12-12:
  - `verify-build.ps1 -Tasks ':app:kaptGeckoviewDebugKotlin' -ExtraArgs '--rerun-tasks','--stacktrace'` gave "BUILD SUCCESSFUL in 3m 48s, 16 actionable tasks: 16 executed" (`orchestration/runs/build-20261212-114248.log:32`).
  - `verify-build.ps1` (`:app:assembleGeckoviewDebug`) gave "BUILD SUCCESSFUL in 1m 39s" (`build-20261212-114650.log:54`).
  - APK: `app/build/outputs/apk/geckoview/debug/app-geckoview-debug.apk` (563 MB, built 2026-12-11 22:38).
- tried and failed: see the `ZEN_MOBILE_PHASE1..7` / `*KAPT*` reports in `docs/archive/kapt-investigation/` (JDK 17, Kotlin 2.1.21 experiments, classpath forcing, source workarounds). Summarize them here as they are re-checked.
- cascades: the `cannot find symbol @HiltViewModel` errors in the KAPT stubs come after this crash (`docs/archive/kapt-investigation/ZEN_MOBILE_PHASE7_HILT_FAILURE_REPORT.md:30-53`).
- tags: kapt, room, hilt, kotlin-metadata

## BUG-002: verify-build.ps1 could not start Gradle, and gradlew.bat always exits 1
- first seen / last seen: 2026-12-12 / 2026-12-12   (occurrences: 3)
- symptom: `'gradlew.bat' is not recognized as an internal or external command`. After that was fixed, the exit code was 1 even when the log said `BUILD SUCCESSFUL`.
- where: `orchestration/bin/verify-build.ps1:26` (cmd invocation); `gradlew.bat:70-76`.
- root cause (confirmed):
  - (1) The environment sets `NoDefaultCurrentDirectoryInExePath=1`, so cmd won't run a bare `gradlew.bat` from the current folder. Also, `Push-Location` doesn't set the process cwd that cmd.exe inherits.
  - (2) `gradlew.bat` has no `goto` between `:end` and `:fail`, so every run falls through to `exit /b 1`.
- fix: `verify-build.ps1` now runs `cd /d "<root>" && "<root>\gradlew.bat"`. It takes pass/fail from Gradle's `BUILD SUCCESSFUL|FAILED` line and prints a note when it overrides the raw exit code. `gradlew.bat` was regenerated in roadmap 0.5 (2026-12-12, `gradlew wrapper --gradle-version 9.8.1`), and it now exits 0 on success. The BUILD-line override in verify-build.ps1 is kept as a harmless safety net.
- tried and failed: adding only `cd /d` (still "not recognized", because of the env var).
- tags: tooling, windows, gradle-wrapper

## BUG-003: Codex write runs time out on Gradle (sandbox has a cold cache, and approvals are rejected)
- first seen / last seen: 2026-12-12 / 2026-12-12   (occurrences: 1)
- symptom: `codex-task: timed out after 30 min`, with `result.json` empty. stderr shows 6× `exec_command failed: CreateProcess { message: "Rejected(\"approval request failed\")" }`.
- where: run `orchestration/runs/20261212-123033-unit-test-scaffold` (brief 002), during its own `verify-build.ps1` call.
- root cause (confirmed from the trace and env):
  - (1) `GRADLE_USER_HOME=D:\.gradle` lies outside the workspace, so the workspace-write sandbox can't write there. Codex pointed Gradle at a fresh `D:\Zen-android\.gradle\zen-android-verify-356a14cf82` (3.85 GB), with `GRADLE_RO_DEP_CACHE=D:\.gradle\caches`. The cold build (transforms, Robolectric android-all, Kotlin daemon) didn't finish within 30 min.
  - (2) The thread's approval policy asks a human. `codex exec` is non-interactive, so any command that needs escalation is rejected outright.
- fix: process decision 2026-12-12 (user chose option a; see DECISIONS.md). By default Codex doesn't run Gradle in write runs; the orchestrator runs builds/tests and resumes Codex with failures. The sandbox Gradle home was deleted. Original analysis: for 002, the orchestrator ran the validation itself with the warm cache: `testGeckoviewDebugUnitTest` gave BUILD SUCCESSFUL (2/2 tests); assemble gave BUILD SUCCESSFUL. Options for future briefs:
  - (a) Codex runs only fast compile tasks, and the orchestrator runs the full build/tests.
  - (b) The wrapper raises the timeout.
  - (c) Keep a persistent workspace-local Gradle home for Codex (warm after the first run, ~4 GB).

  This needs a user decision. Do NOT pass danger/bypass flags.
- tried and failed: nothing yet.
- tags: codex, sandbox, gradle, tooling

## BUG-004: Windows PowerShell read-modify-write garbles UTF-8 text (mojibake)
- first seen / last seen: 2026-12-12 / 2026-12-12   (occurrences: 2 files; BUGLOG's damage reached commit 0726a57)
- symptom: `—` became `â€”`, `–` became `â€“`, and `×` became `Ã—`. Several `.md` files also gained a UTF-8 BOM.
- where: orchestrator edits that used `Get-Content -Raw` → `.Replace()` → `Set-Content -Encoding utf8` on AGENTS.md and orchestration/BUGLOG.md.
- root cause (confirmed): Windows PowerShell 5.1 `Get-Content` reads BOM-less files with the ANSI codepage (1252), and `Set-Content -Encoding utf8` writes a BOM.
- fix: replaced the three sequences back with byte-safe IO (`[IO.File]::ReadAllText(..., UTF8)` / `WriteAllText(..., UTF8Encoding($false))`) and stripped the added BOMs. Rule: edit text files with the Edit tool, or with `[IO.File]` plus explicit UTF-8. Never round-trip through Get-Content/Set-Content.
- tried and failed: n/a
- tags: tooling, windows, encoding
## BUG-005: Hilt 2.61 rejects Kotlin 2.5 metadata (toolchain upgrade, brief 003)
- first seen / last seen: 2026-12-12 / 2026-12-12   (occurrences: 1)
- symptom: `error: [Hilt] Provided Metadata instance has version 2.5.0, while maximum supported version is 2.4.0. To support newer versions, update the kotlin-metadata-jvm library.`
- where: Hilt processing during `:app:assembleGeckoviewDebug` on Gradle 9.8.1 / AGP 9.5.3 / Kotlin 2.5.0 / Hilt 2.61 (`orchestration/runs/build-20261212-142457.log:89,314`). Earlier steps passed: `:app:kspGeckoviewDebugKotlin` (Room 2.8.5, Hilt KSP) ran (log L37), and Kotlin compiled with warnings only (L45-61).
- root cause (confirmed by the message): Dagger/Hilt 2.61's bundled kotlin-metadata-jvm supports metadata ≤2.4.0, while Kotlin 2.5.0 emits 2.5.0. Hilt 2.61 is the latest release (research, 2026-12-12).
- fix: 2026-12-12, switched Kotlin to 2.4.21 (user approved). Verified: assemble BUILD SUCCESSFUL in 23m 5s (`build-20261212-144726.log:160`); unit tests BUILD SUCCESSFUL, TabDaoTest 2/2 (`build-20261212-151106.log:65`). Originally open, because it was outside the approved version set. Recommended: Kotlin 2.4.21 (metadata 2.4, still enough for GeckoView 162's stdlib 2.4.21). Alternatives: the hidden compiler flag `-Xmetadata-version=2.4` (hack), or wait for a Dagger release.
- tried and failed: Kotlin 2.5.0 + Hilt 2.61.
- side findings: `ZenDatabase.kt:61` uses `fallbackToDestructiveMigration()` (deprecated; conflicts with the MVP's no-destructive-migration default, so handle it in Phase 2.1). `android.enableJetifier=true` is deprecated (log L17). javac warns that "source value 8 is obsolete" (L72).
- tags: hilt, dagger, kotlin-metadata, toolchain

## BUG-006: GeckoView 162 AAR metadata requires compileSdk 37.2 (brief 004)
- first seen / last seen: 2026-12-12 / 2026-12-12   (occurrences: 1)
- symptom: `Dependency 'org.mozilla.geckoview:geckoview:162.0.20261204170453' requires libraries and applications that depend on it to compile against version 37.2 or later of the Android APIs. :app is currently compiled against android-37.0.`
- where: `:app:checkGeckoviewDebugAarMetadata` (re-enabled in brief 004), `orchestration/runs/build-20261212-154030.log:25-50`.
- root cause (confirmed by the message): GeckoView 162's own AAR metadata sets minCompileSdk 37 with minor level 2. The 0.6 research only read the metadata of its dependencies (androidx.core 1.19.1 = 37.0), not of GeckoView's own AAR. Only `platforms;android-37.0` is installed locally.
- fix: 2026-12-12 (user approved the SDK download). Installed `platforms;android-37.2` with `sdkmanager --sdk_root=%LOCALAPPDATA%\Android\Sdk`; without `--sdk_root` it fails with "Could not determine SDK root", because cmdline-tools isn't under `latest\`. Set `compileSdk { version = release(37) { minorApiLevel = 2 } }` in `app/build.gradle.kts`. The DSL was confirmed by `javap` on `gradle-common-api-9.5.3.jar`: `CompileSdkSpec.release(int, Function1<CompileSdkReleaseSpec>)`, `CompileSdkReleaseSpec.setMinorApiLevel(Integer)`. Verified: assemble BUILD SUCCESSFUL, with `checkGeckoviewDebugAarMetadata` executed (`build-20261212-160446.log:27,144`).
- tried and failed: compileSdk = 37 (= 37.0).
- tags: geckoview, aar-metadata, compileSdk, sdk
## BUG-007: Black page area while the toolbar already shows the site's URL and title
- first seen / last seen: 2026-12-12 / 2026-12-13   (occurrences: every cold start, every tab switch; permanently after a content-process kill)
- symptom: the page area is black (dark theme) for several seconds after launch or a tab switch, while the address bar and title already show the page from Room. A tab whose content process died stayed blank for good.
- where: `ui/main/MainActivity.kt` `GeckoViewContainer` (pre-overhaul), `gecko/ZenGeckoSession.kt` `onCrash`/`onKill`.
- root cause (from code and GeckoView 162 bytecode; device confirmation pending): (1) `coverUntilFirstPaint` was never called, so GeckoView's SurfaceView shows its empty black surface until Gecko composites the first frame (~6s on a cold start); (2) `key(session)` recreated the GeckoView and its surface on every tab switch, restarting that wait; (3) `onCrash`/`onKill` were only logged, so a killed tab had no session and no recovery; (4) latent: a second view calling `setSession` (split view) silently left the main view without a session.
- fix: 2026-12-13. One persistent GeckoView for the screen with sessions swapped in (`ui/main/BrowserViewport.kt` `PageViewport`), covered with the theme surface colour until first paint; `ZenGeckoSession.attachView` skips no-op re-attaches; crash/kill mark the tab crashed, show `CrashedPage` with Reload, and `recover()` reopens the session and restores state; hidden tabs get `setActive(false)` and a low priority hint.
- tried and failed: n/a
- tags: geckoview, rendering, surfaceview, crash-recovery

## BUG-008: Links opened from other apps while Zen runs were ignored; new tabs didn't always open
- first seen / last seen: 2026-12-13 / 2026-12-13   (found in the overhaul audit)
- symptom: tapping a link in another app while Zen was running brought Zen to the front without opening the link; "New tab" sometimes stayed on the old tab.
- where: `MainActivity` (`singleTask`, no `onNewIntent`); `MainViewModel.createNewTab` selected the new tab only when no tab was selected.
- root cause (confirmed by code): `singleTask` delivers later VIEW intents to `onNewIntent`, which wasn't overridden; `createNewTab` only switched when `currentTabId == null`.
- fix: 2026-12-13. `onNewIntent` opens http(s) VIEW links in a new tab (and `onCreate` only for a fresh launch); `createNewTab` always selects the new tab and waits for workspace restore first, so a launch link lands in the restored workspace.
- tried and failed: n/a
- tags: intents, tabs

## BUG-009: Settings switches that changed nothing; unused dangerous permissions; fake handlers
- first seen / last seen: 2026-12-13 / 2026-12-13   (found in the overhaul audit)
- symptom: most Settings entries (homepage, glance, split view, mods, boosts, DoH, accent colour, font family, sync, extensions...) wrote prefs that nothing read; cookie/tracker/HTTPS switches were not wired to the engine. The manifest requested camera, microphone and all-files storage, and claimed `mailto:` and `zen:` links it couldn't handle.
- root cause (confirmed by grep): the settings screen mirrored desktop prefs (`PreferenceKeys.java`) without consumers.
- fix: 2026-12-13. New `prefs/PrefKeys.kt` lists only consumed keys; `gecko/EngineSettings.kt` applies privacy/accessibility prefs to the runtime at start-up and live; Settings rebuilt with nine sections that each change real behaviour (Site permissions states plainly that requests are declined). Unused permissions and the mailto/zen intent filters removed.
- tried and failed: n/a
- tags: settings, privacy, manifest, honesty

## BUG-010: Background tab shows "This tab stopped working" after Android reclaims its process
- first seen / last seen: 2026-12-13 / 2026-12-13   (occurrences: every tab left in the background for ~15-20 s on the Xiaomi)
- symptom: switching back to a tab showed the crash page although nothing crashed.
- where: `gecko/ZenGeckoSession.kt` `onKill` called `markCrashed()`.
- root cause (confirmed by logcat 12:16-12:17): MIUI kills idle Gecko content processes (`GeckoChildProcessServices$tab4 ... IDLE priority`), GeckoView reports `onKill`, which was treated like `onCrash`.
- fix: 2026-12-13, commit e1e861c. `onKill` restores at once if the tab is on screen, otherwise on its next `setVisible(true)`; only `onCrash` shows the crash page. Verified on device 12:31-12:32: `onKill ... visible=false`, switch back restored Wikipedia in ~3 s with no error page.
- tried and failed: n/a
- tags: geckoview, process-kill, miui
- follow-up fixed: the address bar briefly emptying during restore (Gecko reports `about:blank` first); `onLocationChange` ignores it while restoring (commit "fix: keep the address while a tab restores").

## BUG-011: Undo after swiping a tab closed did nothing in the tab manager
- first seen / last seen: 2026-12-13 / 2026-12-13   (3/3 trials on the Xiaomi with 2+ tabs open)
- symptom: swipe a card away, tap Undo: the tab stayed closed. Worked when the closed tab was the only one.
- where: `ui/main/TabTray.kt` `TrayItem`, `rememberSwipeToDismissBoxState()`.
- root cause (confirmed by logcat + retest): Undo did restore the tab (a new session loaded its page), but the lazy grid keeps `rememberSaveable` state per item key; the restored tab has the same id, came back in the "dismissed" swipe state and closed itself again. With no other tabs the grid left composition and its saved state went with it, which is why the single-tab case worked.
- fix: 2026-12-13. Swipe state built with plain `remember(tab.id) { SwipeToDismissBoxState(Settled, ...) }`. Verified on device: 3/3 Undo trials with 2 tabs keep "2 tabs".
- tried and failed: n/a. Note: two Close-all/Undo failures during testing were caused by running `uiautomator dump` between closing and tapping Undo; without the dump Undo restored both tabs.
- tags: compose, lazy-grid, swipe, undo

## BUG-012: Tab manager picture went blank after Undo
- first seen / last seen: 2026-12-13 / 2026-12-13
- symptom: a tab brought back by Undo showed an empty dark picture in the grid.
- where: `MainViewModel.captureThumbnail`, triggered from `onPageStop`.
- root cause (inference from logcat: restored sessions load `about:blank` and stop before their real page): the 600 ms post-load capture pictured `about:blank` and replaced the saved picture.
- fix: 2026-12-13. `captureThumbnail` skips when the session URL is empty or `about:blank`.
- tried and failed: n/a
- tags: thumbnails, geckoview, restore

## BUG-013: All tabs gone after installing a new build on the phone
- first seen / last seen: 2026-12-13 / 2026-12-14   (3 of 3 installs checked: 13:01, 12:48, 13:20; plus 20:24, see below)
- symptom: after `adb install -r`, the app opens with 0 tabs; workspaces and settings are reset too.
- where: not in the app. The phone (Xiaomi/MIUI, "Install via USB") does a fresh install.
- root cause (confirmed 2026-12-14 13:20): `dumpsys package app.zen.browser` shows `firstInstallTime=2026-12-14 13:20:40` equal to `lastUpdateTime`, and every folder in the app's data dir (`databases`, `files`, `shared_prefs`, `code_cache`) was created at 13:20:40-54. The database read just before the first start was not a database; after start it held only the default workspace with a new `createdAt` (…655570 vs …728625 before). Room schema hash unchanged (`b70f80e5…` both sides, user_version 1), so no migration ran.
- fix: none in the app (environment). For device tests that need old data: copy `databases/zen_browser.db` out with `run-as` before installing, then write it back with `adb exec-in run-as app.zen.browser sh -c "cat > databases/zen_browser.db"` after deleting the `-wal`/`-shm` files, while the app is stopped.
- tried and failed: writing back only the main file while the new empty `-wal` was still there: the stale journal won and the restore was empty.
- update 2026-12-14 evening: `install -r` DID keep data at 18:16, 20:18 and 20:41 (`lastUpdateTime` changed, `firstInstallTime` not). Data was lost at 20:24 when the on-phone install prompt was not accepted in time: `INSTALL_FAILED_USER_RESTRICTED`, then the next `install -r` printed nothing and `pm list packages` no longer listed the app (uninstalled). Restored from a copy taken before: after `sqlite3` opens the copied db on the PC it checkpoints the WAL into the main file, so pushing only `zen_browser.db` (via /data/local/tmp + `run-as cp`) into the fresh install, before first launch, brought back all 11 tabs. Take a db copy before every install. 2026-12-14 21:32: after two prompts that were not accepted, the accepted install was again a fresh install (`firstInstallTime` = `lastUpdateTime`, no `databases` folder); the same restore brought back all 19 tabs. 2026-12-15 13:10: the app was found uninstalled (`run-as: unknown package`) before any install that day; cause unknown (between 12:40 and 13:10, USB had dropped to wireless debugging). Restored from the 2026-12-14 21:33 copy; `run-as` uid changed u0_a478 -> u0_a479. Lesson: check the backup is a real database (size, `sqlite3`) before running `install` in the same command.
- update 2026-12-16 (user): the "unexplained" uninstalls (2026-12-15 13:10, 2026-12-15 21:04-21:26, 2026-12-16 before 14:00 and 14:32) were the user removing the app on purpose. On this phone an `adb install` over an installed Zen is refused, so the user uninstalls first; that wipes the app data. Not an app bug. Workflow: export the DB backup (`DbBackupReceiver`) BEFORE asking the user to uninstall, then install and restore. Worth trying next time: `adb shell pm uninstall -k app.zen.browser` keeps the data dir, which may avoid the restore.
- tags: install, miui, test-environment, data-loss

## BUG-014: PDF page turned black after the download prompts
- first seen / last seen: 2026-12-14 / 2026-12-14   (1 occurrence, Xiaomi)
- symptom: a PDF shown in Gecko's built-in pdf.js viewer went black (toolbar and "Download" bar still drawn) after the "Download file?" dialog and the system notification-permission prompt; still black after the download finished.
- where: Gecko pdf.js viewer (GPU canvases); fixed via Gecko prefs in `gecko/GeckoPrefs.kt`.
- root cause: confirmed 2026-12-14 (Xiaomi). pdf.js draws PDF pages into GPU-accelerated canvases (`pdfjs.enableHWA`, on by default in GeckoView 162). Their content is lost when the app goes to the background (any stop, e.g. Home + return; the dialogs were incidental) and pdf.js never redraws it, so the page canvas stays black, even in `capturePixels`. Proof: with `pdfjs.enableHWA: false` (debug config file, no code change) the PDF stayed visible after Home + return. "Switching tabs restores it" was a false lead: the hidden PDF tab's content process was killed in the background (`onKill`) and crash recovery reloaded the page.
- fix: 2026-12-14, branch `fix/pdf-black`. `gecko/GeckoPrefs.kt` writes `prefs: pdfjs.enableHWA: false` to `noBackupFilesDir/geckoview-config.yaml` at runtime start, and `EngineConfig.runtimeSettings(configFilePath)` passes it to `GeckoRuntimeSettings.Builder.configFilePath` (honoured in release builds too, from javap of `GeckoRuntime`). Only pdf.js canvases change; web-page canvases keep GPU drawing. Build: BUILD SUCCESSFUL, 98 tests, 0 failures (+2 `GeckoPrefsTest`). Phone (install 18:16): (b) PDF white with text at 4 s and 15 s after return, logcat `Adding debug configuration from: .../no_backup/geckoview-config.yaml`; (c) example.com black ~1 s after return, fine at 4 s (GeckoView redraw after the surface is recreated, not this bug); tab switch to the PDF works, thumbnails no longer black. Not re-run: (a) Zen's dialog alone (never reproduced), (d) system notification prompt (same app stop as Home).
- tried and failed: (1) `setActive(false)` on ON_STOP / `setActive(true)` on ON_START for the shown session: no change (duplicates GeckoView's own toggle in `GeckoView$Display.onSurfaceDestroyed/onSurfaceChanged`). (2) `setActive(false)` then `true` on the next main-loop post, 1.5 s after ON_RESUME: still black at 9 s. (3) inactive for 1 s at +1.5 s: still black. (4) `releaseSession()` + `setSession()` at +6 s: still black. All four repaint the compositor, but the lost canvas content is inside pdf.js. Side note: debug config files need `MSYS_NO_PATHCONV=1` for `adb push` from Git Bash. Also seen: hidden tabs' content processes are killed in the background on this phone (pre-existing; crash recovery reloads them).
- tags: geckoview, pdfjs, rendering

## BUG-015: Some pages never appeared in History
- first seen / last seen: 2026-12-14 / 2026-12-14   (Xiaomi, history build on `feat/history`)
- symptom: https://www.iana.org/help/example-domains loaded fine (tab, title, thumbnail) but no History row; example.com, Wikipedia, GitHub and the PDF were recorded.
- where: GeckoView 162 `HistoryDelegate.onVisited`; handled in `gecko/ZenGeckoSession.kt` (`onPageStop`) + `gecko/HistoryRules.kt` (`needsFallbackVisit`).
- root cause: confirmed 2026-12-14 with a temporary `Log.i` in `onVisited`: GeckoView reports no top-level visit for pages sent with `Cross-Origin-Opener-Policy: same-origin` (the load switches content process). iana.org (COOP) and www.mozilla.org (COOP): no top-level `onVisited` at all (mozilla.org only a sub-frame visit, `flags=0`); example.org and github.com: `flags=1`. Not a redirect (iana returns 200), and the flag constants match (javap: TOP_LEVEL=1 … UNRECOVERABLE_ERROR=32).
- fix: 2026-12-14. When a page finishes loading successfully (`onPageStop(success)`, not our error page) and Gecko has not reported a top-level visit for that URL in this tab, the session records it itself, with the title. Unit tests in `HistoryRulesTest`. Phone: iana.org and mozilla.org now recorded with titles; a repeat visit adds exactly 1.
- tried and failed: none; the `MigrationTestHelper` side problem is recorded under the history work in STATE (Room's helper cannot open databases on Windows under Robolectric: "This driver is configured to open a database named … but 'C:\…' was requested"; the test now builds the v1 database from 1.json and lets Room migrate it).
- tags: geckoview, history, coop

## BUG-016: Restored tab saved as about:blank during a cold start
- first seen / last seen: 2026-12-14 / 2026-12-15   (Xiaomi, every cold start checked)
- symptom: right after Zen starts, the screen is blank and the address bar briefly shows the search hint instead of the tab's address; the page appears after ~12-15 s.
- where: `gecko/ZenGeckoSession.kt` (`onLocationChange`, `loadUrl`, `restoreState`).
- root cause: confirmed 2026-12-15. A new GeckoSession reports about:blank before the page it was asked to load. The guard that skips it (`restoring`) was only set by `recover()` (crash recovery), not for the first load at start-up, so about:blank reached `tabDao.setTabUrl`: DB snapshots every 1.5 s after a restart showed the tab's url as about:blank at ~3-4 s. If Zen was closed in that window the tab would reopen empty.
- fix: 2026-12-15, branch `fix/address-restore`. `loadUrl` and `restoreState` set `restoring` until the session has reported its first real location; `isRestorePlaceholder` + `RestorePlaceholderTest`. Phone: 2 restarts x 8 snapshots, url stayed https://www.iana.org/...; address bar shows iana.org throughout; a new navigation still updates url and title.
- tried and failed: none. Side note: the first build of this fix hung in `testGeckoviewDebugUnitTest` for 27 min (0 CPU in Gradle and the test worker); stopping the worker and rerunning passed in 91 s.
- tags: geckoview, session-restore, data-loss


## BUG-017: Black text in dark Settings/History; plum tab manager on the normal page (Zen UI)
- first seen / last seen: 2026-12-15 / 2026-12-15   (Xiaomi, release build of `feat/zen-ui`)
- symptom: in dark mode the Settings and History list titles were black on the dark card. When the current tab was private, the tab manager's normal Tabs page was plum with dark text.
- where: `ui/settings/SettingsActivity.kt`, `ui/history/HistoryActivity.kt` (Scaffold), `ui/main/TabTray.kt` (chrome provider).
- root cause: confirmed from screenshots + code. A Scaffold with `containerColor = Color.Transparent` gets `contentColorFor(Transparent)` = unspecified, so text fell back to black. The tray read `LocalZenChrome.current`, which MainActivity sets to the private chrome whenever the current tab is private.
- fix: 2026-12-15. Scaffolds set `contentColor = onSurface`. New `LocalZenBaseChrome` (always light/dark) in `ZenTheme`; the tray uses it for the normal page and wraps the private page in `ZenPrivateColorScheme`. Phone (debug build): titles readable, normal page graphite, private page plum.
- tried and failed: none.
- tags: compose, theme, zen-ui

## BUG-018: Dropdowns, JS dialogs and file upload did nothing (no PromptDelegate)
- first seen / last seen: 2026-12-15 / 2026-12-15   (Xiaomi, v0.1 release build; UX audit C1/C2)
- symptom: tapping a `<select>` focused it but no option list opened; `confirm()` showed no dialog and the page got Cancel. File upload, HTTP auth, date/colour inputs, before-unload and repost prompts were dropped too.
- where: `gecko/ZenGeckoSession.kt` (no `session.promptDelegate`).
- root cause: confirmed. GeckoView has no default PromptDelegate, so every page prompt is dismissed.
- fix: 2026-12-15, branch `fix/page-prompts` (Codex brief 012 + Claude). `gecko/PagePrompts.kt` (prompt model, one-shot answers, pure helpers), `ui/main/PagePromptUi.kt` (dialogs, choice sheet, date/time/colour pickers, file picker, share), per-tab queue in `MainViewModel` (background-tab prompts wait; closing/crashing a tab dismisses its prompts). Build: 182 tests, 0 failures. Phone (debug build): select sheet sets Option 2, confirm dialog, prompt returns "zen", auth dialog + Cancel → "Not authorized", upload shows the picked file name.
- tried and failed: passing the picker's `content://` URI straight to `FilePrompt.confirm(Context, Uri[])` → page kept "No file selected", logcat `GeckoViewFilePickerDelegate ... NS_ERROR_FILE_UNRECOGNIZED_PATH`. Fixed by copying picked files to `cacheDir/upload/<uuid>/<name>` off the main thread and confirming with `file://` URIs (as Firefox does); copies older than a day are deleted on the next upload.
- tags: geckoview, prompts, web-compat

## BUG-019: Tab keeps the previous page's title after navigating to a page without one
- first seen / last seen: 2026-12-16 / 2026-12-16   (Xiaomi, batch 3 debug build)
- symptom: a tab that went from Wikipedia ("Android - Wikipedia") to `httpbin.org/uuid` (JSON, no `<title>`) still showed "Android - …" in the tab manager.
- where: `ui/main/MainViewModel.kt` `listenerFor(...).onTitleChange` returned early on a blank title, so the old title stayed in Room / the private tab list. Older than batch 3.
- root cause: inference from the code and the screenshot; not confirmed which callback Gecko sends for an untitled page (a blank `onTitleChange` is assumed).
- fix: 2026-12-16, branch `feat/layout-batch3`: `tabTitleFor(title, lastUrl)` falls back to the page's host (`displayHost`) when the title is blank; `TabTitleTest` (3 tests). Build + 237 unit tests passed. Phone-checked 2026-12-16 16:10 (debug, Xiaomi): example.com -> httpbin.org/ip retitled the tab "httpbin.org", and the restored tab saved as "Android - Wikipedia" became "httpbin.org" once it loaded. So Gecko does send a blank title change for untitled pages.
- tried and failed: none.
- tags: tabs, title, ui

## BUG-020: Private tabs still visible after saving a passcode; passcode lost on reinstall
- first seen / last seen: 2026-12-16 / 2026-12-16   (Xiaomi; reported right after the public-release prep)
- symptom: "the hidden private tabs feature is gone" and "even with a passcode it still shows the private tabs": the Private segment, New private tab and the open private tab stayed visible.
- where: `ui/main/MainViewModel.kt` passcode-pref collector (`init`); `backup/DbBackup.kt` (restores only `zen_browser.db`).
- root cause: confirmed on the phone. (1) The app was reinstalled at 20:54 (`firstInstallTime == lastUpdateTime`), which wiped the DataStore `zen_preferences` that holds `zen.privacy.private_tabs_passcode`; Settings > Privacy read "Off". The DB backup never covers preferences. (2) A passcode saved for the first time started UNLOCKED (`!wasEnabled ||` in the `setPrivateUnlocked` call) and only locked when the app went to the background. Not caused by the public-release commits (headers and name strings only).
- fix: 2026-12-16 (uncommitted, branch `chore/public-release` working tree): the first save now locks at once (`wasEnabled && _privateUnlocked.value`); changing an existing passcode keeps the state. Build `build-20261216-211218.log` BUILD SUCCESSFUL, 257 tests, 0 failures. Phone (debug, Xiaomi, 21:30-21:34): private tab open, passcode saved in Settings, back to the browser without leaving the app: private tab hidden, theme normal, toolbar "Tabs, 1 open", no FLAG_SECURE; the passcode typed in the address bar + Enter opened the tray on "1 private tab"; passcode turned off again afterwards (menu offers New private tab). Not fixed: preferences are still lost on an uninstall (DbBackup covers the DB only).
- tried and failed: first build attempt passed two gradle tasks as one comma-joined string from Bash (`Cannot locate tasks that match ':app:test...,:app:assemble...'`); call `verify-build.ps1 -Tasks @(...)` from PowerShell.
- tags: private-tabs, passcode, backup, datastore

## BUG-021: Android backup saves neither the tabs DB nor the preferences
- first seen / last seen: 2026-12-17 / 2026-12-17   (found while reading the code for brief 018; not seen on a device)
- symptom: none reported yet. Related to BUG-020 "passcode lost on reinstall".
- where: `backup/ZenBackupAgent.kt`; `AndroidManifest.xml` (`android:backupAgent` without `android:fullBackupOnly`, so key/value backup is used and `backup_rules.xml` / `data_extraction_rules.xml` are ignored; the docs say an app uses Auto Backup or key/value, not both: developer.android.com/identity/data/autobackup#ImplementingBackupAgent).
- root cause (code facts + docs, still not seen on a device): `FileBackupHelper(this, "databases/zen_browser.db")` resolves under `filesDir`, so the DB was never saved. The XML rules named the DataStore file under domain `sharedpref`, but it lives in `files/datastore/` (domain `file`); `zen_identity.json` was in neither rules file. The DB is WAL and nothing checkpointed it before a copy.
- fix: 2026-12-20 (branch `qol-backup-fix`): `android:fullBackupOnly="true"` so the XML rules apply; both rules files list `database/zen_browser.db`, `file/datastore/zen_preferences.preferences_pb`, `file/zen_identity.json` (an include means nothing else is saved); `ZenBackupAgent.onFullBackup` runs `PRAGMA wal_checkpoint(TRUNCATE)` (`DbBackup.checkpoint`, no-op error handler so a corrupt DB is never deleted) before `super.onFullBackup`; `onRestoreFile` deletes stale `-wal`/`-shm` when the DB is restored; the old prefs/identity key/value helpers stay for restoring sets made by older versions. Tests: `BackupRulesTest`, `DbCheckpointTest` (written, not run in Claude shells; lead runs them). Saved passwords do not survive a restore (AndroidKeyStore key is not backed up): rows stay listed as "Can't decrypt", never fill, are deletable (`LoginRepositoryTest.restoredAndCorruptRowsRemainListedAndDeletableButNeverFill`).
- tried and failed: n/a (no device test yet; owner: `bmgr backupnow app.zen.browser`, reinstall, `bmgr restore`).
- tags: backup, datastore, reinstall

## BUG-022: Welcome marker duplicated in Documents/Zen; picker opened on Recent
- first seen / last seen: 2026-12-17 / 2026-12-17   (Xiaomi, Android 17, debug build of brief 018)
- symptom: (1) Continue on Welcome back created `zen-identity (1).json` next to the existing marker. (2) "I've used Zen before" opened the picker on Recent, whose search only covers Recent, so the marker couldn't be found.
- where: `onboarding/MarkerStore.kt` (`write`), `ui/onboarding/WelcomeScreen.kt` (picker contract).
- root cause: (1) the shared URI was only kept in memory, so a new process inserted again. (2) no `EXTRA_INITIAL_URI`.
- fix: 2026-12-17, a3570f1 (query MediaStore for the app's own `Documents/Zen/zen-identity.json` before inserting) and 2943b08 (picker opens at `primary:Documents/Zen`). Phone re-check 17:01: picker opened in Documents/Zen, picked marker updated in place (firstUsedAt kept), no new file.
- tried and failed: n/a. Expected, not a bug: after a reinstall without backup restore, finishing via Get started/back writes a new copy, because the new install can't see the orphaned one.
- tags: onboarding, mediastore, saf

## BUG-023: Search in a new tab takes ~4 s on a freshly installed debug build
- first seen / last seen: 2026-12-17 / 2026-12-17   (Xiaomi 2508CRN2BE, mt6835, 3.6 GB RAM; debug build of brief 021, installed 19:48 without precompiling)
- symptom: user: "the speed when searching is pretty slow". Measured from a VIEW intent (new tab) to DuckDuckGo's first document: 4.54 / 4.01 / 3.51 / 3.96 s.
- where: not in app code. Install state of debuggable APKs (`dexopt status=run-from-apk`); every Gecko child process (`GeckoChildProcessServices$tabN`, isolated, "disable_art_image") pays it.
- root cause: confirmed on the phone. Each content process logged `bindApplication use 2398ms` / `createAppContext takes 2032ms` before Gecko ran. With Fission a new-tab search starts two in a row (the new session's initial process, then the site-isolated duckduckgo.com one), so ~4 s. Same cause as the debug cold start in DECISIONS 2026-12-15, which then covered only the main process. Address-bar suggestions and Room were ruled out (10 history rows, 0 bookmarks, query on Dispatchers.IO with a 100 ms debounce).
- fix: 2026-12-17: precompile after every install; new `orchestration/bin/install-phone.ps1` does `adb install -r` + `cmd package compile -m speed -f`. After compiling: 1.02 / 0.97 / 0.94 / 1.06 s (Fission on, DuckDuckGo needs a new process); 0.35-0.40 s when its process is already alive. After `compile --reset` (status=verify, reason=install): 1.02 / 0.93 / 1.05 s, so a vdex alone is enough. No app code change.
- tried and failed: (1) Gecko prefs `dom.ipc.processPrelaunch.enabled: true` + `dom.ipc.processPrelaunch.fission.number: 1` (uncompiled): 2.84 / 4.27 / 4.48 / 4.07 s, no gain. (2) `fission.autostart: false`: uncompiled 2.96 / 2.53 / 2.66 / 2.47 s; compiled 0.97 / 0.32 / 1.01 / 0.30 s (fast only when a content process is already alive). Adopted 2026-12-17 by the user (DECISIONS 2026-12-17); after shipping: 0.60 / 0.99 / 0.86 / 0.93 s. (3) Tapping through the UI with landscape coordinates broke when the phone rotated; measure with VIEW intents instead. uBlock Origin was not installed for any of these runs (the 20:15 install wiped data, BUG-013).
- tags: performance, search, gecko, fission, dexopt, install

## BUG-024: Google Password Manager popup shows before Zen's own password manager
- first seen / last seen: 2026-12-17 / 2026-12-17   (Xiaomi, debug build of brief 024)
- symptom: user: "google password manager shows up first before the app's manager".
- where: `gecko/ZenGeckoView.kt` init called `setAutofillEnabled(true)` + `IMPORTANT_FOR_AUTOFILL_YES`, so Android autofill services saw page fields alongside Gecko's own login fill (`gecko/LoginStorage.kt`).
- root cause: two fillers on the same field; Android's autofill dropdown is drawn by the system ahead of Gecko's prompt, and the app cannot order them.
- fix: 2026-12-17 (9f1e533): new pref `zen.passwords.android_autofill` (default off), toggle "Use other password managers (Android autofill)" in Settings > Privacy > Passwords; `ZenGeckoView.setSystemAutofill` switches `setAutofillEnabled` and `importantForAutofill` (NO_EXCLUDE_DESCENDANTS when off). User checked on the phone: "All good".
- tried and failed: none.
- tags: passwords, autofill, ui

## BUG-025: Crash on an early launch after a fresh install: DataStore preferences file not found
- first seen / last seen: 2026-12-19 / 2026-12-19   (occurrences: 1 of 6 launches, v0.6 release build, fresh install)
- symptom: `FATAL EXCEPTION: main ... java.io.FileNotFoundException: /data/user/0/app.zen.browser/files/datastore/zen_preferences.preferences_pb: open failed: ENOENT` from `androidx.datastore.core.okio.OkioReadScope.readData` (DataStoreImpl.readDataOrHandleCorruption), ~1.6 s after the 2nd cold start (`am start -W`, 17:47:01), after the page was shown. The 3rd launch was fine; no crash on the 16:23 fresh install of the same code.
- where: `prefs/PreferencesRepositoryImpl.kt:22` (`preferencesDataStore("zen_preferences")`); backup code touches the same file (`backup/DbBackup.kt:43-82`, `backup/ZenBackupAgent.kt:21`).
- root cause: unconfirmed. DataStore treats a missing file as empty, so the file most likely vanished between its exists-check and open. Hypothesis: another process opens the same DataStore (Gecko child/crashhelper processes run `ZenBrowserApp.onCreate` and Hilt injection, `ZenBrowserApp.kt:48`), or a backup/restore path replaces it. DbBackup.restorePendingOnStart is main-process only and had no pending file (fresh install).
- fix: 2026-12-19 (branch `fix/bug025-datastore`, brief 030, Codex): `PreferencesRepositoryImpl` reads fall back to defaults on IOException (logs `ZenPrefs` warning), writes catch IOException; other exceptions still throw. 5 new tests (`PreferencesRepositoryImplTest`), 365 tests 0 failures (build-20261219-175407.log). Mitigation only: the root cause (who removes the file) is still unconfirmed; Codex found no Hilt-injected class opening the DataStore at child-process startup (`ZenBrowserApp.kt:38,41,65`, `LoginStorage.kt:25`).
- tried and failed: none yet.
- tags: datastore, prefs, multiprocess, crash

## BUG-026: Two preference keys share the name `zen.mods.enabled` with different types
- first seen / last seen: 2026-12-20 / 2026-12-20   (found in a code audit; never seen at runtime)
- symptom: none yet. `PreferenceKeys.MODS_ENABLED` (Boolean) and `PreferenceKeys.ENABLED_MODS` (Set<String>) both used `"zen.mods.enabled"`. If one were written and the other read, DataStore would throw a ClassCastException.
- where: `prefs/PreferenceKeys.java:63,66`, exposed as `ZenPrefs.Mods.ENABLED` / `ENABLED_MODS` (`prefs/ZenPrefs.kt:108,114`).
- root cause (inference): copy-paste in the old desktop-mirroring key list. Neither key is read or written anywhere (`git grep -i "zen\.mods"` finds only `PreferenceKeys.java:63-66`; settings backup copies the prefs file as bytes, `backup/DbBackup.kt:80-81`), so no stored value exists and no migration is needed.
- fix: 2026-12-20 (branch `fix/mods-pref-key`): `ENABLED_MODS` is now `"zen.mods.enabled_ids"`. New `PreferenceKeysTest.everyKeyHasItsOwnName` fails on any duplicate name (failed before the fix: build-20261220-135953.log; passes after: build-20261220-140558.log).
- tried and failed: none.
- tags: datastore, prefs

## BUG-027: The letter on yellow site discs is hard to read in the dark theme
- first seen / last seen: 2026-12-22 / 2026-12-22   (found while building Essentials; calculated, not reported)
- symptom: none reported. The disc letter had 4.18:1 contrast at hue 60, under the 4.5:1 minimum.
- where: `ui/main/TabTray.kt`, `TabAvatar` (now `discColor`).
- root cause: one lightness (32%) for every hue, and yellow is the brightest hue at the same lightness.
- fix: 2026-12-22 (branch `feat/essentials`): dark discs use 30% lightness, 4.6:1 at the worst hue. `LetterDiscTest` checks all 360 hues in both themes (passes, run outside Gradle).
- tried and failed: 31% lightness still gives 4.36:1.
- tags: contrast, accessibility, theme

## BUG-028: Site letters drop out of their discs at large text sizes
- first seen / last seen: 2026-12-22 / 2026-12-22   (rendered with Robolectric native graphics; not yet seen on a phone)
- symptom: at 200% font the letter in every tab avatar sits at the bottom edge of its disc and is cut off; at 130% it is visibly low.
- where: `ui/main/TabTray.kt` `LetterDisc` (before Essentials: `TabAvatar`).
- root cause: the letter's font size is fixed in dp, but its line height was inherited from the text style and grew with the font scale.
- fix: 2026-12-22 (branch `feat/essentials`): `lineHeight = fontSize`. New `LetterDiscRenderTest` draws the disc at 100% and 200% and checks the letter's middle.
- tried and failed: none.
- tags: ui, accessibility, font-scale

## BUG-029: The Audit check never starts on GitHub
- first seen / last seen: 2026-12-22 / 2026-12-22
- symptom: every Audit run ended as `startup_failure` with no jobs (10 of 10). GitHub's message: "GitHub restricts `pull_request_target` on public repositories by default."
- where: `.github/workflows/audit.yml`, the `on:` trigger.
- root cause: the workflow used `pull_request_target`, which GitHub's default Actions policy blocks on public repositories.
- fix: 2026-12-22 (branch `workflow-audit-trigger`): use `pull_request` and check out the PR's base commit, so the script and rules still come from `master`. `audit-rules.tests.ps1` checks the trigger and the ref.
- tried and failed: none. Not chosen: allowing `pull_request_target` with an Actions policy, because the check needs no secrets.
- tags: ci, github-actions, audit

## BUG-030: v1.0.0 cannot be installed over v0.6.1 or older
- symptom: found right after publishing: the release notes promised an in-place update, but Android refuses an APK with another signing key.
- cause: v0.2 to v0.6.1 were signed with the debug key of TheConcernedOne's PC (certificate `a36d8565...`); v1.0.0 with this PC's (`6ecf6d3b...`). The update test only used the unpublished v0.6.2, built here.
- fix: release pages and README corrected. The owner keeps the new key; people on older versions start fresh.
- test: `scripts/tests/check-release-apk.tests.ps1` (CI) checks `scripts/check-release-apk.ps1`, which is run before tagging (`docs/WORKFLOW.md` section 8). On the real files it passes v1.0.0 and rejects v0.6.1.

## BUG-031: Small v1.0.0 audit leftovers (contrast, glass, saved addresses, licence text)
- first seen / last seen: 2026-12-22 / 2026-12-24 (audits of PR #48)
- symptom: the chosen option of a segmented control was hard to see by day; a checked switch's thumb was white on a pale accent track at night; glass content was recorded every frame even where no glass drew; an Essential saved sign-in codes and click trackers in its address; OFL-1.1.txt had a trailing space; the `vertical_tabs` preference key was read by nothing.
- where: `ui/theme/ZenControls.kt` (`ZenSegmented`, `ZenSwitch`), `ui/theme/ZenSurface.kt` (`glassSource`), `ui/main/Essentials.kt` (`withEssential`), `assets/legal/OFL-1.1.txt`, `prefs/PreferenceKeys.java`, `prefs/ZenPrefs.kt`.
- root cause: the raised pill is only ~1.2:1 against the well; the thumb colour ignored the track; `glassSource` recorded unconditionally; the home address was stored as the live URL.
- fix: 2026-12-24 (branch `fix/backlog-bugs`): the chosen segment is a raised tile on a darker light-mode track with a bolder label (no ring, AGENTS.md rule 9); the thumb is `onPrimary` on a lit dark track (`switchThumb`); glass content is recorded only while a `zenGlass` surface uses the source; `withoutOneTimeParams` drops well-known one-time and tracking parameters, keeping the rest; the key and the trailing space are gone. Tests: `ZenSurfaceTest`, `EssentialsTest.savedAddressDropsOneTimeParamsOnly`, `LegalAssetsTest`.
- tried and failed: none.
- not fixed here (cannot be confirmed without the phone): select-all racing the keyboard and the address field focusing itself at cold start (`ZenChrome.kt`, the focus event comes from `MainViewModel.kt`), Settings focus behind the glass bar, light status icons over a bright private page, welcome button highlight, private title in short windows.
- tags: ui, contrast, privacy, cleanup

## BUG-032: First key typed into the address bar is lost after the field gains focus
- symptom: tapping the address field and typing at once could drop or replace the first character.
- where: `ui/main/ZenChrome.kt`, `LaunchedEffect(focused)`.
- root cause: select-all ran after `withFrameNanos`, so a key typed in that frame was selected and replaced by the next key.
- fix: 2026-12-24 (branch `fix/backlog-bugs-2`): select all and set the pending flag in `onFocusChanged`; `keepSelectAll` keeps it only while the text is unchanged. Test: `AddressSelectAllTest`.
- tried and failed: none. Not run on a phone.
- tags: ui, address-bar

## BUG-033: Settings keyboard focus lands behind the frosted bar
- symptom: tabbing through Settings with a keyboard scrolled the focused row under the glass top bar.
- where: `ui/settings/SettingsActivity.kt` (the list and the scrolling pages).
- root cause: the pages scroll under the bar with content padding, and the default bring-into-view measures against the whole viewport, ignoring the bar and the bottom inset.
- fix: 2026-12-24 (branch `fix/backlog-bugs-2`): `KeepFocusClear` provides a `BringIntoViewSpec` using `bringIntoViewDistance`. Test: `BringIntoViewTest`. Not run on a phone or with a keyboard.
- tried and failed: none.
- tags: ui, settings, keyboard

## BUG-034: Light status icons over a bright private page
- symptom: in a private tab with full-screen browsing, the light status bar icons were unreadable over a white page.
- where: `ui/main/MainActivity.kt` (page area, `SystemBarIcons(isPrivate)`).
- root cause: private tabs force light icons, but the page bleeds under the status bar when the toolbar is hidden or the page is immersive, so nothing dark sat behind them.
- fix: 2026-12-24 (branch `fix/backlog-bugs-2`): a private tab always draws the plum `barStrip` over the status bar inset, above the page; the icon colour is unchanged. Test: `PrivateStatusBackingTest` (source check; not seen on a phone).
- tried and failed: none.
- tags: ui, private, status-bar

## BUG-035: Private title cut off in very short windows
- symptom: in a window about 640x200dp, or with 200% text, the "Private tab" title of the new private tab page was clipped.
- where: `ui/main/BrowserViewport.kt` (the private branch of the new-tab page). `TabTray.kt:668` (the Tabs/Private labels) already shrinks its text to one line, so it was left alone.
- root cause: the tile, gap and title sat in a fixed, centred column that could not scroll.
- fix: 2026-12-24 (branch `fix/backlog-bugs-2`): the column scrolls and is at least as tall as the window, so it stays centred when there is room. Test: `PrivatePageShortWindowTest` (source check; no render test, Gradle was not run).
- tried and failed: none.
- tags: ui, private, layout

## BUG-036: Welcome button highlight spills outside the button
- symptom: during the welcome entrance, the light sweep over the main button showed in its corners and shadow.
- where: `ui/onboarding/WelcomeContent.kt`, `welcomeLightSweep` on `WelcomePrimaryAction`.
- root cause: the sweep draws a plain rectangle over the button's full bounds, outside its rounded shape.
- fix: 2026-12-24 (branch `fix/backlog-bugs-2`): `welcomeLightSweep` takes `clipTo`; the main button passes its shape. Test: `WelcomeSweepTest` (source check; no render test, Gradle was not run).
- tried and failed: none.
- tags: ui, onboarding

## BUG-037: Undo of a bookmark folder delete could lose or overwrite bookmarks
- symptom: a bookmark added to a folder just before it was deleted with its contents did not come back with Undo; Undo replaced a page that was saved again meanwhile.
- where: `ui/bookmarks/BookmarksViewModel.kt` (`deleteFolder`), `db/BookmarkDao.kt`.
- root cause: the Undo snapshot and the delete were separate database operations, and the restore used REPLACE keyed by URL.
- fix: 2026-12-24 (branch `fix/audit-data`): both folder deletes return the rows they took, in one transaction; Undo adds only missing rows and puts back the folder of rows nobody changed. Test: `BookmarkDaoTest.deletingAFolderReturnsTheRowsItTookAndUndoKeepsNewerOnes`.
- tried and failed: none.
- tags: bookmarks, database, undo

## BUG-038: Reopening right after Quit raced the clear-on-exit job
- symptom: with Clear on exit on, reopening Zen right after Quit could restore tabs that the old job then deleted, and the new run lost its pending flag; a failed clear was not retried until the process died.
- where: `privacy/ClearOnExit.kt` (`startGate`, `clearIfPending`), `ui/main/MainActivity.kt` (`onDestroy`).
- root cause: `gateRan` only knew "first start in this process", so a second start skipped both the lock and the pending flag. Android can also destroy the old screen after the new one has started.
- fix: 2026-12-24 (branch `fix/audit-data`): the finishing screen reports `leave()` in onPause; the next start stops a running exit clear, does the whole clear itself and sets its own flag under the same lock; a late exit job does nothing once a new run has started. Test: `ExitClearTest` (not tried on a phone).
- tried and failed: none.
- tags: privacy, clear-on-exit, race, data-loss

## BUG-039: Clear on exit reported success with a page thumbnail left on disk
- symptom: when a thumbnail file could not be deleted, its tab row was deleted anyway and the clear counted as done, so nothing could find the file again.
- where: `privacy/ClearOnExit.kt` (`clear`).
- root cause: the false result of `ThumbnailStore.delete` was ignored.
- fix: 2026-12-24 (branch `fix/audit-data`): the tab row stays and the clear counts as failed, so the pending flag makes the next start retry. Test: `ExitClearTest.aThumbnailThatCannotBeDeletedKeepsItsTabForTheRetry`. The ship audit then found that pictures of tabs closed earlier also stayed; `ThumbnailStore.deleteExcept` removes every picture without a live tab. Test: `ExitClearTest.picturesOfClosedTabsGoAndThoseOfKeptTabsStay`.
- tried and failed: none.
- tags: privacy, clear-on-exit, thumbnails

## BUG-040: A page thumbnail saved during a clear stayed on disk
- symptom: none visible; a picture of a closed page could remain in the cache folder after Clear on exit (open privacy finding of v1.1.0).
- where: `ui/main/ThumbnailStore.kt`, `privacy/ClearOnExit.kt` (`clear`), `ui/main/MainViewModel.kt`.
- root cause: the browser and the clear each made their own `ThumbnailStore`, so neither saw the other's lock or deleted ids; `deleteExcept` also did not refuse a save that was already waiting.
- fix: 2026-12-25 (branch `release/v1.2.0`): one store per process, `ZenBrowserApp.thumbnails`; a sweep refuses the saves asked for before it. Test: `ThumbnailDeletionTest.saveRacingTheSweep_leavesNoFile`.
- tried and failed: none.
- tags: privacy, clear-on-exit, thumbnails, race

## BUG-041: Glance "Open in tab" reloaded the page
- symptom: the new tab loaded the address again, so scroll position, page history, a video or a form on the card were lost and the page flashed.
- where: `ui/main/MainViewModel.kt` (`glanceToTab`, `sessionFor`).
- root cause: the card's engine session was destroyed and `createNewTab` made a new one; `sessionFor` also skipped the listener wiring for any session that already existed.
- fix: 2026-12-25 (branch `feat/sessions-data`): the card is opened with the id its tab would have; `glanceToTab` keeps the live session and `sessionFor` takes it over through the same `wireSession` a new session uses (listeners, extension and permission state, runtime seeded from the session). A failed, crashed or still blank card loads the address instead (`glanceCanAdopt`). The tab lands after the tab the card came from (group and private set follow). Test: `GlanceLogicTest.openInTabKeepsThePageOnlyWhenTheCardShowsOne`. Phone check still needed.
- tried and failed: none.
- tags: glance, sessions, geckoview

## BUG-042: Save as PDF could not be cancelled
- symptom: a slow page left "Saving PDF…" with no way to stop it, and it went on after the tab was closed or left.
- where: `ui/main/MainViewModel.kt` (`savePdf`).
- root cause: the coroutine was fire-and-forget; no handle, no state.
- fix: 2026-12-25 (branch `feat/sessions-data`): the job is kept, `pdfSaving` and `cancelPdf()` expose it, and it is cancelled when its tab closes or another tab is shown (`shouldCancelPdf`). Nothing is on disk before the hand-over to the download service, which has its own Cancel that deletes a partial file. Test: `SavePdfTest.aSaveStopsWhenItsPageLeavesTheScreenOrCloses`.
- tried and failed: none.
- tags: pdf, downloads

## BUG-043: A page back from history ignored the site's remembered desktop mode
- symptom: going back to a page restored from the back/forward cache showed the wrong mode in the menu, and the next load used it.
- where: `ui/main/MainViewModel.kt` (`applyDesktopFor`, `listenerFor`).
- root cause: the remembered mode was applied only from load requests, which a cache restore never makes.
- fix: 2026-12-25 (branch `feat/sessions-data`): also applied from the location change (`desktopAfterLocation`), without a reload, so the shown page keeps its layout and no reload loop is possible. Test: `DesktopSitesTest.aRestoredPageGetsItsSitesModeWithoutAReload`.
- tried and failed: none.
- tags: desktop-mode, navigation

## BUG-044: Recently closed was lost at restart, and history clearing left it in memory
- symptom: closed tabs were gone after a restart; clearing history (Settings, History screen) left their addresses in the list, and their page pictures on disk.
- where: `ui/main/RecentlyClosedStore.kt`, `ui/main/MainViewModel.kt`, `ui/history/HistoryViewModel.kt`, `privacy/ClearOnExit.kt`.
- root cause: the list was a process-wide in-memory object (last 10) that no history deletion knew about.
- fix: 2026-12-25 (branch `feat/sessions-data`): rows in Room (last 25, at most 30 days; pruned at start and on insert), never private tabs or tabs of a locked group; wiped by Clear on exit (tabs or history), Settings Clear history, and the History screen (all, a range, or one address, also inside a saved page history). Pictures leave with their entries; a start-up sweep removes the rest. Tests: `RecentlyClosedStoreTest`, `RecentlyClosedTabsTest`.
- tried and failed: none.
- tags: privacy, history, recently-closed, room

## BUG-045: An Essential kept Reddit's one-time challenge code
- symptom: an Essential added from Reddit after its bot check reopened with `?solution=…&js_challenge=1&jsc_token=…`.
- where: `ui/main/Essentials.kt` (`withoutOneTimeParams`).
- root cause: only `token` of the challenge's parameters was on the list; `solution` is too generic to list for every site.
- fix: 2026-12-25 (branch `feat/sessions-data`): `solution`, `js_challenge`, `jsc_token`, `jsc_orig_r` and `captcha` go on reddit.com, its subdomains and redd.it only; saved addresses are cleaned on load as before. Test: `EssentialsTest.redditChallengeParamsGoOnRedditOnly`.
- tried and failed: none.
- tags: essentials, privacy, reddit

## BUG-046: A key typed while the address bar auto-completed was lost
- symptom: typing fast in the address bar sometimes dropped a letter at the moment the host completion appeared (open since v1.1.0).
- where: `ui/main/ZenChrome.kt` (`BrowserToolbar`), `ui/main/AddressField.kt`, `ui/main/AddressSuggestions.kt`.
- root cause: the field was value-based and a `LaunchedEffect` wrote the whole completed value a frame after the key, over a newer value that already held the next key.
- fix: 2026-12-25 (branch `feat/address-field`): state-based `BasicTextField`; the completion is made inside the key's own edit (`InputTransformation`) from a host list kept in memory; a late suggestion result edits the live buffer and only if it still holds the same text. Tests: `AddressSuggestionsTest` (`fastTypingKeepsEveryKeyAndCompletesTheRest`, deletion, paste, www, IDN), `AddressSelectAllTest`. Not tried on a phone.
- tried and failed: none.
- tags: address-bar, race, compose

## BUG-047: Toolbar options stacked in two columns at 360dp and 1.3x text, from a guess
- symptom: the four page buttons in the menu sheet went to 2 columns whenever screen width / font scale was under 320, whether or not the labels fit.
- where: `ui/main/ZenChrome.kt` (`menuActionColumns`).
- root cause: the column count came from screen width and font scale, not from the width available and the words to fit.
- fix: 2026-12-25 (branch `feat/address-field`): 4, 2 or 1 columns from the measured sheet width and the widest word, 12dp padding each side. Test: `MenuActionColumnsTest`.
- tried and failed: none.
- tags: menu, layout, font-scale

## BUG-048: New tab page pushed the mark under the status bar with the keyboard up
- symptom: with the keyboard open and Essentials filling the screen, the mark slid up under the status bar.
- where: `ui/main/BrowserViewport.kt` (`NewTabPage`).
- root cause (from the code, not seen on a phone): the page scrolls from the bottom (`reverseScrolling`); the keyboard shrinks the page, the content overflows, and the top (the mark) is the part that leaves the view.
- fix: 2026-12-25 (branch `feat/address-field`): while the keyboard is visible the page scrolls from the top. Phone check needed.
- tried and failed: none.
- tags: new-tab, keyboard, insets

## BUG-049: The browser could load a page and be used while Clear on exit was still deleting
- symptom: none seen; ship audit finding 1. An intent, a shortcut or a tab tap during the start clear could load a page with the old cookies, and TalkBack or a keyboard could reach the screen under the clearing ring.
- where: `ui/main/MainViewModel.kt` (`showTab`), `ui/main/MainActivity.kt` (`setContent`), `ui/main/ClearingOverlay.kt`.
- root cause: only the callers that joined `startup` waited for the clear, and the overlay covered the browser without removing it.
- fix: 2026-12-25 (branch `feat/tab-locks`): `showTab`, the one place a tab gets on screen and loads, does nothing until the start clear is over (`tabsReady`); the browser is not composed while clearing. Test: `StartClearGateTest` (source check; not tried on a phone).
- tried and failed: none.
- tags: privacy, clear-on-exit, startup, accessibility

## BUG-050: An add-on install prompt outlived the locked tab that asked for it
- symptom: none seen; ship audit finding 3. The install prompt of a page in a private tab stayed on screen, or appeared, after private tabs were locked.
- where: `gecko/Extensions.kt`, `gecko/ZenGeckoSession.kt`, `ui/main/MainViewModel.kt` (`locksChanged`).
- root cause: the install did not know which tab it came from; a lock only stopped new installs, and only of private tabs.
- fix: 2026-12-25 (branch `feat/tab-locks`): an install carries its tab (`InstallSource`); every lock change cancels the install of a tab that is hidden now, declines a prompt that comes later and shows no error. Test: `ExtensionsTest.hidingTheTabThatAskedCancelsItsInstallOnce`.
- tried and failed: none.
- tags: privacy, extensions, locks

## BUG-051: The app did not know a new tab until the database listed it
- symptom: none seen; found while building the locks. For a moment after a new tab was shown it had no current tab, so an address loaded at once could open a second tab, and nothing could tell whether the new tab was locked.
- where: `ui/main/MainViewModel.kt` (`currentTab`, `anyTab`).
- root cause: tabs are looked up in Room's list, which a new tab enters a moment after it is shown.
- fix: 2026-12-25 (branch `feat/tab-locks`): `anyTab` falls back to the tab as it was shown (`shownTab`). No test: `MainViewModel` cannot be built in a JVM test.
- tried and failed: none.
- tags: tabs, locks, race, room

## BUG-052: The download notification of a private tab named the file
- symptom: the progress, finished and failed notifications of a download from a private tab showed the file name, also on the lock screen.
- where: `service/DownloadService.kt`.
- root cause: the offer knew it was private, but nothing read that.
- fix: 2026-12-25 (branch `feat/tab-locks`): notifications, result messages and the log use "1 file" for a private or locked tab (`SecretDownloads`); locking the group while the file downloads counts too, and the stored job is deleted. Test: `DownloadNamingTest.aLockedTabsDownloadStopsNamingItsFile`.
- tried and failed: none.
- tags: privacy, downloads, notifications, locks

## BUG-053: Clearing history in Settings left pictures of closed tabs on disk
- symptom: none visible; the page pictures of closed tabs stayed in the cache folder until the next start.
- where: `privacy/ClearOnExit.kt` (`clearBrowsingData`).
- root cause: the shared clear deleted the closed-tab rows but had no thumbnail store.
- fix: 2026-12-25 (branch `feat/tab-locks`): it gets the process-wide store and deletes every picture without an open tab (`clearHistory`). Test: `ExitClearTest.clearingHistoryTakesPicturesOfClosedTabsAtOnce`.
- tried and failed: none.
- tags: privacy, history, thumbnails

## BUG-054: A Glance opened from a locked tab named its page in the media notification
- symptom: none seen; found in the code while merging. Media playing on the card, or on its page while a tab took it over, showed title and site.
- where: `ui/main/MainViewModel.kt` (the collector behind `MediaPlaybackController.setLockedTabs`).
- root cause: the locked ids came from Room's tab list, and a card or a new tab is not in it.
- fix: 2026-12-25 (branch `feat/tab-locks`): the card, a page being handed over and the tab as shown count too. No test: `MainViewModel` cannot be built in a JVM test.
- tried and failed: none.
- tags: privacy, locks, glance, media

## BUG-055: Turning the phone closed the bookmark sheet
- status: FIXED (v1.2.0).
- symptom: the "Change" bookmark sheet closed when the phone was turned; typed edits were lost.
- where: `ui/main/MainActivity.kt` (`bookmarkEditing`), `ui/main/BookmarkNewTab.kt` (`BookmarkSheet`), maybe `ui/theme/ZenControls.kt` (`ZenBottomSheet`).
- root cause: not confirmed. The manifest handles orientation, so the activity should not be recreated. Reproduce on the phone and check `adb logcat` for a recreated activity or an `onDismissRequest` during the resize.
- fix: partial, branch `feat/small-parts`: the sheet's request (`BookmarkChangedSaver`, never for a private tab), title and folder survive a recreated activity. Checked on the phone 2026-12-25: the sheet stays open turned both ways.
- tried and dropped: ignoring any dismissal within 1 s of a size change. It was a timing guess that touched every sheet.
- tags: compose, sheets, rotation

## BUG-056: "New private tab" from the launcher could do nothing at a cold start
- symptom: none seen; found while reviewing the widget. With the app closed and private tabs locked, the shortcut's request to focus the address field could be dropped, and the waiting private tab forgotten.
- where: `ui/main/MainViewModel.kt` (`requestPrivateTab`, `createNewTab`), `ui/main/MainActivity.kt` (`screenRequest`).
- root cause: focus was a one-off event, and events sent before the screen collects them are lost.
- fix: 2026-12-25 (branch `feat/small-parts`): focus requests go through `screenRequest`, which keeps the request until the screen takes it. No test: `MainViewModel` cannot be built in a JVM test. Phone check: widget and shortcut with the app closed.
- tried and failed: none.
- tags: shortcuts, widget, startup, address-bar

## BUG-057: An address typed in a locked private tab could load in an ordinary tab
- symptom: none seen; audit of v1.2.0. If the app locked while the passcode check ran, the address loaded in the tab shown next, with ordinary cookies and history.
- where: `ui/main/ZenChrome.kt` (`submit`), `ui/main/MainViewModel.kt` (`loadUrl`).
- root cause: the submission kept only its text; `loadUrl` uses whichever tab is on screen when the check ends.
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): `addressLoader` binds the submission, before the check, to the tab and its lock (`TabLocks.originOf`) and drops the address if either changed. Tests: `TabLocksTest.aSubmittedAddressIsBoundToItsTabAndLock`, `StartClearGateTest.aSubmittedAddressIsBoundBeforeThePasscodeCheck`.
- tried and failed: none.
- tags: privacy, locks, address-bar, race

## BUG-058: A group was not locked until the database said so
- symptom: none seen; audit of v1.2.0. For a moment after Lock the tabs stayed visible and recorded history; closing the app at once could cancel the write.
- where: `ui/main/TabLocks.kt`, `ui/main/MainViewModel.kt` (`lockGroup`).
- root cause: only the stored rows decided which groups are locked, and the write could be cancelled and failed silently.
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): `TabLocks.lockGroup` holds in memory at once, also against older database answers; the write cannot be cancelled, and a failed one takes the lock back with a message. Tests: `TabLocksTest.lockingAGroupHoldsBeforeTheDatabaseSaysSo`, `aLockThatCouldNotBeStoredGoesAgain`.
- tried and failed: none.
- tags: privacy, locks, tab-groups, room, race

## BUG-059: Address suggestions kept a locked tab's title and address
- symptom: none seen; audit of v1.2.0. Rows made before a relock stayed under the address field.
- where: `ui/main/ZenChrome.kt`, `ui/main/MainViewModel.kt` (`suggestAddress`).
- root cause: the rows were made from the tabs visible at the start and only a new key replaced them.
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): the rows belong to the lock state they were made under, on screen and while they are computed (`TabLocks.underSameLocks`). Tests: `TabLocksTest.anAnswerMadeUnderOtherLocksIsDropped`, `StartClearGateTest.suggestionsEndWithTheLocksTheyWereMadeUnder`.
- tried and failed: none.
- tags: privacy, locks, suggestions

## BUG-060: Clear on exit could go on deleting after the tabs were back
- symptom: none seen; audit of v1.2.0. After 20 s the start gave up waiting, but the engine did not stop: it could delete what restored pages had just written.
- where: `privacy/ClearOnExit.kt` (`startGate`, `clearEngineData`).
- root cause: a clear that Gecko has started cannot be cancelled; only the wait for it was.
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): whoever waits for the engine waits until it answers, also when cancelled, with the ring on screen. An engine silent for 60 s is ended with its process: the app restarts, skips that one clear, says so and tries again at the next start. Tests: `ExitClearTest.theGateStaysClosedUntilTheEngineHasAnswered`, `anEngineThatNeverAnswersRestartsTheApp`.
- tried and failed: none.
- tags: privacy, clear-on-exit, startup, geckoview

## BUG-061: A tab reopened from Recently closed could be lost
- symptom: none seen; audit of v1.2.0. A kill or failed write between two steps lost the entry and its page history.
- where: `ui/main/MainViewModel.kt` (`restoreClosedTab`), `ui/main/RecentlyClosedStore.kt`.
- root cause: the row was deleted first and the tab stored in a later transaction.
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): `RecentlyClosedDao.reopen` does both in one transaction. Tests: `RecentlyClosedStoreTest.aReopenedTabLeavesTheListInTheSameWrite`, `aFailedReopenKeepsTheRow`.
- tried and failed: none.
- tags: tabs, room, data-loss

## BUG-062: "Open in tab" could keep a dead Glance page
- symptom: none seen; audit of v1.2.0. If the page's process died during the hand-over, the new tab was empty and offered no reload.
- where: `ui/main/MainViewModel.kt` (`sessionFor`).
- root cause: between the card and the tab nobody listened for a crash, and the tab did not check.
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): the tab takes the page over only if its session is still open (`ZenGeckoSession.alive`, `glanceStillAdoptable`); otherwise it loads the address. Test: `GlanceLogicTest.theTabTakesOverOnlyALivePageFromItsOwnCookieJar`.
- tried and failed: none.
- tags: glance, geckoview, crash

## BUG-063: Copies of uploaded files stayed in the cache
- symptom: files chosen in an upload, also in a private tab, stayed in `cache/upload` until another upload a day later.
- where: `gecko/PagePrompts.kt`, `gecko/ZenGeckoSession.kt`.
- root cause: nothing owned the copies.
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): each session owns its copies (`UploadCopies`): they go when the prompt ends without them, when the session closes, and at process start. Test: `UploadCopiesTest`.
- tried and failed: none.
- tags: privacy, uploads, cache

## BUG-064: A late passcode check could remove a lock
- symptom: none seen; audit of v1.2.0. If the app locked while "Remove lock" checked the passcode, the lock was removed although nothing had opened.
- where: `ui/main/TabLocks.kt` (`unlock`), `ui/main/MainViewModel.kt` (`removeLock`).
- root cause: one Boolean meant both "this is the passcode" and "it opened the lock".
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): `PasscodeResult` tells them apart; only OPENED may delete a group or remove its lock. Locking one group again counts as a relock too. Test: `TabLocksTest.aCheckThatEndsAfterARelockIsNotAWrongPasscodeAndNotAGrant`.
- tried and failed: none.
- tags: privacy, locks, passcode, race

## BUG-065: Site search showed too few suggestions
- symptom: searching one site could list nothing although history had matching pages.
- where: `ui/main/AddressSuggestions.kt`, `db/HistoryDao.kt` (`suggest`), `ui/main/ZenChrome.kt`.
- root cause: the site filter ran on the finished six rows; the history query was capped before it as well.
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): the site is a condition of the history query and of the ranking. Tests: `AddressSuggestionsTest.siteSearchFiltersBeforeItLimitsAndRemovesDuplicates`, `HistorySuggestionsTest.aSiteLimitsTheRowsBeforeTheyAreCounted`.
- tried and failed: none.
- tags: suggestions, site-search

## BUG-066: The audit rules did not know the code that deletes browsing data
- symptom: a pull request that only changed `privacy/ClearOnExit.kt` passed CI without an audit.
- where: `scripts/audit-rules.ps1`.
- root cause: the `privacy` folder was added after the list was made.
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): the folder and `UploadCopies.kt` are on the list. Test: `scripts/tests/audit-rules.tests.ps1`.
- tried and failed: none.
- tags: ci, audit, privacy

## BUG-067: A blank new tab opened the keyboard
- symptom: with "Blank" chosen as the new tab page, every new tab still focused the address field.
- where: `ui/main/MainViewModel.kt` (`createNewTab`).
- root cause: the focus request did not look at the choice.
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): `newTabOpensKeyboard`: not for an ordinary blank tab, unless it comes from the home screen. Test: `NewTabKeyboardTest`.
- tried and failed: none.
- tags: tabs, new-tab-page, keyboard

## BUG-068: A cleared download was stored again
- symptom: a download still running when its history was cleared came back in the stored downloads after its next progress write.
- where: `service/DownloadService.kt` (`Downloads.forget`, `Downloads.stopped`).
- root cause: `forget` deleted the stored job, but the running download kept writing its progress and upserted the row again.
- fix: 2026-12-25 (branch `fix/logic-1.2.0`): the ids of running downloads whose history was cleared are remembered (first a `forgotten` set in `Downloads`, now `SecretDownloads.historyCleared`); `Downloads.stopped` skips them.
- tried and failed: none.
- test: `DownloadNamingTest.aRunningDownloadWithClearedHistoryIsNotStoredAgain`.
- tags: downloads, history, privacy

## BUG-069: A download kept its name after the group of its closed tab was locked
- symptom: a tab is moved into a group after its page loaded, a download starts there, the tab is closed and the group is locked. The notification, the Downloads list and the stored job still name the file.
- where: `service/DownloadService.kt` (`SecretDownloads.conceal`), `ui/main/MainViewModel.kt` (`offerDownload`).
- root cause (read in code, not seen on a phone): the download remembered the tab as it was when its session was made, without the later group.
- fix: 2026-12-25: a download is offered with the tab as it is now, and what it remembers follows the tab for as long as the tab is open.
- test: `DownloadNamingTest.aClosedTabsDownloadFollowsTheGroupItWasLastIn`.
- tags: downloads, locked-groups, privacy

## BUG-070: The restart after a stuck clear dropped running downloads
- symptom: Quit while a file downloads, reopen, the engine does not answer for 60 s, the app restarts itself: the partial file is deleted as an orphan.
- where: `privacy/ClearOnExit.kt` (`restartApp`).
- root cause (read in code): the process ended without stopping its downloads, so no job was stored for them. The restore of a backup already did stop them.
- fix: 2026-12-25: `Downloads.pauseAll()` first, for at most 3 s. A link that opened the app is still lost by such a restart (accepted: it needs an engine that hangs for a minute).
- no-test: it needs a real process restart.
- tags: downloads, clear-on-exit

## BUG-071: TalkBack did not say whether Desktop site is on
- symptom: the Desktop site row in the page menu had no on/off state for a screen reader.
- where: `ui/main/ZenChrome.kt`.
- root cause: `ZenSwitch` only draws; every other row gives the state itself, this one did not.
- fix: 2026-12-25: `toggleableState` on the row, as in the bookmark menu.
- no-test: there are no Compose UI tests in the unit suite; checked on the phone (`checkable` in the UI dump).
- tags: accessibility, menu

## BUG-072: Crafted ids in a backup were used as file names
- symptom: a backup file whose row ids hold `../` could make the restore or the thumbnail cleanup touch files outside their folder.
- where: `backup/BackupRestore.kt`, `ui/main/ThumbnailStore.kt`.
- found by: the release audit.
- root cause: ids from the file were trusted as names.
- fix: 2026-12-25: rows with ids the app never makes are dropped, and a thumbnail id that leaves its folder touches no file.
- test: `BackupRestoreTest.rowsWithIdsTheAppNeverMakesAreDropped`, `ThumbnailDeletionTest.anIdThatLeavesTheFolderTouchesNoFile`.
- tags: backup, security

## BUG-073: A restore stopped half way could not be recovered
- symptom: an error or a kill in the middle of a restore left a mix of two snapshots.
- where: `backup/DbBackup.kt` (`restorePending`).
- found by: the release audit.
- root cause: the originals were replaced file by file, with nothing to go back to.
- fix: 2026-12-25: the originals are kept until the restore is complete; the next start finishes or undoes it.
- test: `DbBackupTest.restore_killedAtAnyStep_isFinishedOrUndoneByTheNextStart` and the other `restore_*` tests.
- tags: backup, data-loss

## BUG-074: The export form could change during the passcode check
- symptom: changing the form while the passcode was checked could write locked groups into a file without a password.
- where: `ui/settings/BackupViewModel.kt` (`ExportForm`, export).
- found by: the release audit.
- root cause: the choice was read from the form after the slow check, not when Export was tapped.
- fix: 2026-12-25: the choice made when Export was tapped is the one used.
- test: `BackupExportTest.theChoiceIsTheOneMadeWhenExportWasTapped`, `anUnprotectedFileNeverTakesLockedGroups`.
- tags: backup, locks

## BUG-075: Locked groups were restored on a phone without a passcode
- symptom: a restore put locked groups on a phone that had no passcode, so nothing could lock or open them.
- where: `backup/BackupRestore.kt`, `ui/settings/BackupViewModel.kt`, `ui/settings/BackupUi.kt`.
- found by: the release audit.
- root cause: the restore did not check for a passcode.
- fix: 2026-12-25: such groups are left out and the restore says so before it starts.
- test: `BackupRestoreTest.lockedGroupsAreLeftOutWhereNothingWouldLockThem`, `lockedGroupsAreNoticedBeforeTheRestore`.
- tags: backup, locks

## BUG-076: A shorter file after HTTP 416 was published as complete
- symptom: resuming a download after the server's file got shorter ended as a finished, wrong file.
- where: `service/DownloadTransfer.kt` (`resumeStep`), `service/DownloadFiles.kt`.
- found by: the release audit.
- root cause: a 416 answer was read as "done" without comparing the length.
- fix: 2026-12-25: a file is complete only at its recorded length; a shorter one is not published.
- test: `DownloadTransferTest.aFileThatGotShorterIsNotPublished`, `aFileIsOnlyCompleteAtItsRecordedLength`.
- tags: downloads

## BUG-077: The `.zenpart` name hid and deleted a finished download on Android 8-9
- symptom: a finished file whose name ended in `.zenpart` was hidden from the list and removed by the clean-up.
- where: `service/DownloadFiles.kt`, `service/DownloadList.kt`.
- found by: the release audit.
- root cause: partial files were told apart by name, in the same folder as finished ones.
- fix: 2026-12-25: partial files live in their own `.partial` folder; the clean-up takes only unknown files there.
- test: `DownloadFilesTest.theCleanUpTakesOnlyUnknownPartialFiles`.
- tags: downloads, android-8-9

## BUG-078: A restored paused download was not hidden by a later group lock
- symptom: after a restart, a paused download from a tab in a group kept its name when the group was locked later.
- where: `service/DownloadService.kt` (`SecretDownloads`), `model/DownloadJob.kt`, `ui/main/MainViewModel.kt`.
- found by: the release audit.
- root cause: the stored job did not hold its tab or group; concealing also ran before the groups were known.
- fix: 2026-12-25: the job stores the tab id and group id (DB v7), and concealing waits until the groups are known.
- test: `DownloadNamingTest.aRestoredDownloadStillFollowsItsGroup`.
- tags: downloads, locked-groups, privacy

## BUG-079: The bookmark message and sheet of a locked page were not locked
- symptom: the bookmark message, the bookmark sheet and its saved state could show or keep a page of a locked tab.
- where: `ui/main/BookmarkNewTab.kt` (`BookmarkChangedSaver`), `ui/main/MainViewModel.kt`, `ui/main/MainActivity.kt`.
- found by: the release audit.
- root cause: they followed the private flag only, not the lock of the tab.
- fix: 2026-12-25: they follow the lock of the tab they came from, and a locked page never enters the saved state.
- test: `BookmarkChangedSaverTest.aLockedGroupsSheetIsNeverSavedOpenOrNot`, `whatIsTypedInTheSheetFollowsTheSameRule`.
- tags: locks, privacy

## BUG-080: The Desktop site host of a locked tab was stored
- symptom: a Desktop site choice in a locked tab wrote its host into the stored list.
- where: `ui/main/DesktopSites.kt` (`shouldSaveDesktopChoice`), `ui/main/MainViewModel.kt`.
- found by: the release audit.
- root cause: only private tabs were kept out of the list.
- fix: 2026-12-25: a choice in a private or locked tab stays in memory.
- test: `DesktopSitesTest.privateAndLockedNeverWrite`.
- tags: locks, privacy

## BUG-081: Turning the passcode off could stop between two writes
- symptom: leaving the screen while the passcode was turned off could leave the groups locked without a passcode.
- where: `ui/settings/SettingsViewModel.kt`.
- found by: the release audit.
- root cause: the passcode and the group locks were removed in two writes that the screen could cancel.
- fix: 2026-12-25: it finishes when the screen closes, and the groups stay locked until it does.
- test: `StorePasscodeTest.turningItOffFinishesWhenTheScreenCloses`.
- tags: locks, passcode

## BUG-082: Closing a tab and listing it in Recently closed were two writes
- symptom: a failure or kill between the two lost the tab or listed it twice.
- where: `db/RecentlyClosedDao.kt`, `ui/main/RecentlyClosedStore.kt`, `ui/main/MainViewModel.kt`.
- found by: the release audit.
- root cause: the tab row was deleted and the closed row added separately.
- fix: 2026-12-25: both happen in one transaction.
- test: `RecentlyClosedStoreTest.aClosedTabJoinsTheListInTheSameWrite`, `aCloseThatFailsHalfwayChangesNothing`.
- tags: recently-closed, data-loss

## BUG-083: Closed tabs older than 30 days were still shown while the app ran
- symptom: the 30-day limit was applied only at start.
- where: `ui/main/RecentlyClosedStore.kt`, `db/RecentlyClosedDao.kt`.
- found by: the release audit.
- root cause: the list read all rows and only `prune` at start dropped old ones.
- fix: 2026-12-25: an entry older than 30 days is neither listed nor reopened.
- test: `RecentlyClosedStoreTest.anExpiredTabIsNeitherListedNorReopened`.
- tags: recently-closed, privacy

## BUG-084: Text typed in a page's own prompt is kept in the saved instance state
- status: OPEN (low). It was in v1.1.0 too.
- symptom: text typed into a page's own prompt (for example a prompt or a login field) is written into Android's saved instance state, also for private and locked pages.
- where: `ui/main/PagePromptUi.kt` (lines 325, 415, 477).
- found by: the release audit.
- root cause: those fields use `rememberSaveable`.
- fix: none yet.
- tags: privacy, prompts, saved-state

## BUG-085: "Always allow" chosen in a locked group's tab is stored
- status: OPEN (low).
- symptom: "Always allow" for a site permission, chosen in a tab of a locked group, is stored and shows in Site settings. ("Never save" for passwords had the same problem; that button is gone since 2026-12-25.)
- where: `gecko/ZenGeckoSession.kt` (`allowSitePermission`).
- found by: the release audit.
- root cause: only private tabs are kept from storing these choices, not tabs of locked groups.
- fix: none yet.
- tags: privacy, locks, permissions

## BUG-086: the suggested strong password never appeared, and would have been saved twice
- status: FIXED (v1.2.0, before the release).
- symptom: tapping a new-password field never opened "Use a strong password", on any site.
- where: `gecko/ZenGeckoSession.kt` (`onLoginSelect`), `gecko/PagePrompts.kt`, `passwords/LoginRepository.kt` (`existing`).
- found by: the phone check on a real sign-up page.
- root cause: Gecko's generated option has an empty origin (`GeckoViewAutocomplete.sys.mjs`, `_parseSelectOptions`). The app asked `canSave("")`, which is always false, and dropped the prompt. Behind it: the saved entry had no form action, so the later submit would not have matched it and would have made a second login.
- fix: the page's own origin is used; the entry has an empty form action (any form of the site), and the submitted form completes that same login.
- test: `LoginRepositoryTest.aGeneratedPasswordIsSavedForThePageAndCompletedByTheSentForm`; the prompt itself needs a real page, so it stays a phone check.
- tags: passwords, prompts, gecko

## BUG-087: a finished download came back as paused, and Cancel deleted the file
- status: FIXED (v1.2.0, before the release).
- symptom: after the process was killed just as a resumed download finished (Android 10+), it was listed as paused; Cancel deleted the finished file.
- where: `service/DownloadFiles.kt` (`size`, `delete`), `service/DownloadService.kt` (`recoverJobs`).
- found by: the second release audit.
- root cause: the file is published before its job row is removed, and recovery and delete never looked at IS_PENDING.
- fix: 2026-12-25: a published file has no job (the row goes at start), and delete only takes pending files.
- test: `DownloadRecoveryTest.aFinishedFileIsNotAPausedDownload`, `onlyAPartialFileCanBeDeleted`.
- tags: downloads, data-loss

## BUG-088: two downloads finishing with the same name could overwrite each other (Android 8-9)
- status: FIXED (v1.2.0, before the release).
- symptom: one of two files with the same name was lost.
- where: `service/DownloadFiles.kt` (`DownloadFolder`).
- found by: the second release audit.
- root cause: the free name was picked and then used in two steps, from parallel downloads.
- fix: 2026-12-25: picking a name and creating or moving the file happen under one lock.
- test: `DownloadFilesTest.downloadsThatFinishTogetherKeepTheirOwnFile`.
- tags: downloads, data-loss, concurrency

## BUG-089: Downloads could show a file name from a locked group after a kill
- status: FIXED (v1.2.0, before the release).
- symptom: opening Downloads directly after a cold start could name a stopped download of a group locked just before the process died.
- where: `service/DownloadService.kt` (`recoverJobs`), `db/DownloadJobDao.kt` (`idsInLockedGroups`).
- found by: the second release audit.
- root cause: the lock and the removal of the job were separate writes, and recovery did not check the stored locks.
- fix: 2026-12-25: with a passcode set, recovery drops the jobs of locked groups, their partial files and notifications before anything is shown.
- test: `DownloadRecoveryTest.aGroupLockedJustBeforeTheKillHidesItsDownloads`.
- tags: downloads, locks, privacy

## BUG-090: downloads from locked private tabs offered Pause but could not go on
- status: FIXED (v1.2.0, before the release).
- symptom: Resume or Retry asked for the file without the tab's cookies, so a download behind a login failed.
- where: `service/DownloadService.kt` (`Download.canPause`).
- found by: the second release audit.
- root cause: every http(s) download counted as repeatable, also those whose cookie jar the fetch API cannot use.
- fix: 2026-12-25: such a download (anonymous fetch flag) offers Cancel only, like a blob download.
- test: `DownloadTransferTest.aDownloadWithCookiesNobodyElseHasCannotBePaused`.
- tags: downloads, private-tabs, cookies

## BUG-091: a resumed download could be saved with too many or too few bytes
- status: FIXED (v1.2.0, before the release).
- symptom: a range answer with a wrong length, or a short one with an unknown total, was published as complete.
- where: `service/DownloadTransfer.kt` (`resumeStep`, `transfer`).
- found by: the second release audit.
- root cause: the end in Content-Range was ignored and the body was read to its end.
- fix: 2026-12-25: the end is checked, the body must have exactly the announced length, and after a valid part the rest is asked for.
- test: `DownloadTransferTest.anAnswerThatIsOnlyAPartIsFollowedByTheRest`, `aRangeBodyHasExactlyTheAnnouncedLength`.
- tags: downloads, resume, data-integrity

## BUG-092: the short names "yt", "gh" and "hn" never offered site search
- status: FIXED (v1.2.0, before the release).
- symptom: typing "yt" in the address bar offered nothing.
- where: `ui/main/SiteSearch.kt` (`matchSearchSite`).
- found by: the second release audit.
- root cause: the 3-letter minimum also applied to whole short names.
- fix: 2026-12-25: a whole short name matches at any length; two letters of a name still do not.
- test: `SiteSearchTest.everyAliasFindsItsSite`.
- tags: address-bar, site-search

## BUG-093: a backup file could restore very long settings
- status: FIXED (v1.2.0, before the release).
- symptom: a crafted file could restore a Desktop site list of up to 1 MB, which is read on every page load.
- where: `backup/BackupRestore.kt` (`buildSettings`).
- found by: the second release audit.
- root cause: texts were copied without a limit.
- fix: 2026-12-25: texts are cut at 32,000 characters and the site list at the app's own 500 sites.
- test: `BackupRestoreTest.texts are restored no longer than the app writes them`.
- tags: backup, performance

## BUG-094: the export password stayed in memory when no file picker opened
- status: FIXED (v1.2.0, before the release).
- symptom: on a phone without a file picker the typed password stayed in memory until the screen closed.
- where: `ui/settings/BackupViewModel.kt` (`pickerUnavailable`).
- found by: the second release audit.
- root cause: only a picker result cleared it.
- fix: 2026-12-25: `pickerUnavailable` clears it as a cancelled picker does.
- test: none: no phone without a picker; the code path is the one a cancelled picker uses.
- tags: backup, privacy

## BUG-095: a locked private tab could start an add-on install from the link menu
- status: FIXED (v1.2.0, before the release).
- symptom: "Download link" on an add-on file there started the browser-wide install.
- where: `gecko/ZenGeckoSession.kt` (`download`).
- found by: the second release audit.
- root cause: the guard of the two other paths was missing here.
- fix: 2026-12-25: the same guard; the file is offered as a download instead.
- test: none: needs a live Gecko session.
- tags: extensions, private-tabs

## BUG-096: the build queue could block for 100 minutes
- status: FIXED (v1.2.0, before the release).
- symptom: no build started after a session ended between making the lock folder and writing its id.
- where: `orchestration/bin/gradle-lock.ps1`.
- found by: the second release audit.
- root cause: only a lock with a readable id was ever freed.
- fix: 2026-12-25: a lock without an id is freed after a minute.
- test: checked by hand on a separate lock name.
- tags: build, windows

## BUG-097: a file picker or share chooser opened from a locked tab could answer into it after the lock
- status: FIXED (v1.2.0, before the release).
- symptom: none seen. A file picked after the app had locked still reached the page of the hidden tab.
- where: `ui/main/MainViewModel.kt` (`locksChanged`, `pagePromptById`), `ui/main/PagePromptUi.kt`.
- found by: the second release audit.
- root cause: locking hid the tab but left its page prompts waiting, and picker results were looked up without asking whether the tab is hidden.
- fix: 2026-12-25: a lock cancels every prompt of the tabs it hides, and a result for a hidden tab is dropped. The launched prompt is remembered until its picker returns, so a late file cannot go to another prompt. Known effect: the system picker sends the app to the background, which locks, so uploading from a locked tab ends in a cancel.
- test: `HiddenTabPromptsTest`.
- tags: privacy, locks, prompts, upload

## BUG-098: closing the sheet could cut "Remove lock" or the first passcode short
- status: FIXED (v1.2.0, before the release).
- symptom: none seen. Closing the sheet while it was saving could store the change without applying it, or skip the lock that was asked for; a failed write was not handled.
- where: `ui/main/MainViewModel.kt` (`removeLock`, `setFirstPasscode`), `ui/main/TabLocks.kt` (`storeLockChange`).
- found by: the second release audit.
- root cause: the writes ran in the sheet's own coroutine scope, without `NonCancellable` or error handling, unlike `lockGroup`.
- fix: 2026-12-25: store and apply are one step that closing the sheet cannot cancel; a failed write changes nothing and shows a message.
- test: `TabLocksTest.aLockChangeFinishesWhenItsSheetCloses`, `aLockChangeThatCannotBeStoredIsNotApplied`.
- tags: locks, passcode, coroutines

## BUG-099: Recently closed kept showing an entry that turned 30 days old while the list was open
- status: FIXED (v1.2.0, before the release).
- symptom: the entry stayed in the open list and tapping it did nothing.
- where: `ui/main/RecentlyClosedStore.kt` (`tabs`).
- found by: the second release audit.
- root cause: the age was checked only when the database emitted, but reopening checks the current time.
- fix: 2026-12-25: the list is computed again at the next expiry, and at least every minute, because `delay()` stands still while the phone sleeps.
- test: `RecentlyClosedStoreTest.anEntryLeavesTheOpenListWhenItExpires`.
- tags: recently-closed, privacy, flow

## BUG-100: a crafted backup could freeze the app at every start
- status: FIXED (v1.2.0, before the release).
- symptom: none seen; the app would hang at start for good.
- where: `ui/main/RecentlyClosedStore.kt` (`tabs`), `backup/BackupRestore.kt` (`copyTable`).
- found by: the third release audit.
- root cause: closing time + 30 days overflowed, so `delay()` got a negative number and the loop (from BUG-099) spun on Main; restore copied numbers unchecked.
- fix: 2026-12-25: the wait is overflow-free and 1 to 60 s; restored times are kept within 0..now and other numbers within 1e9.
- test: `RecentlyClosedStoreTest.aClosingTimeInTheFutureDoesNotKeepTheListBusy`, `BackupRestoreTest.numbersOutOfRangeAreBroughtBackIntoIt`.
- tags: backup, restore, recently-closed, anr, overflow

## BUG-101: a restored Clear on exit choice could hold any text
- status: FIXED (v1.2.0, before the release).
- symptom: none seen; up to 1 MB of junk in the settings.
- where: `backup/BackupRestore.kt` (`buildSettings`).
- found by: the third release audit.
- root cause: the set was checked by key and type, not by value (as BUG-093).
- fix: 2026-12-25: only `ExitClearItem` values are kept.
- test: `BackupRestoreTest.onlyKnownItemsOfClearOnExitComeBack`.
- tags: backup, restore, settings

## BUG-102: the export password stayed in memory when the file could not be opened
- status: FIXED (v1.2.0, before the release).
- symptom: none seen.
- where: `ui/settings/BackupViewModel.kt` (`saveBackup`).
- found by: the third release audit.
- root cause: the wipe was inside the write step, which is skipped when opening the file fails (as BUG-094).
- fix: 2026-12-25: wiped when the save job ends, however it ends.
- test: `BackupExportTest.thePasswordIsWipedWhenTheFileCannotBeOpened`.
- tags: backup, password, privacy

## BUG-103: a failed restore that could not be undone opened mixed data
- status: FIXED (v1.2.0, before the release).
- symptom: none seen; half old, half restored data, and a later start could overwrite newer changes.
- where: `backup/DbBackup.kt` (`rollBack`, `restorePendingOnStart`, `undoUnfinished`).
- found by: the third release audit.
- root cause: the failed undo was only logged and the start went on; the undo trusted the marker text.
- fix: 2026-12-25: the undo is tried again before anything opens the data, else the app does not start; old copies are put back whatever the marker says; the marker is synced to disk.
- test: `BackupRestoreTest.theAppDoesNotStartOnARestoreThatCannotBeUndone`, `DbBackupTest.restore_withADamagedMarker_putsTheOriginalsBack`.
- tags: backup, restore, startup, data-loss

## BUG-104: an export could include locked groups after the passcode changed
- status: FIXED (v1.2.0, before the release).
- symptom: none seen.
- where: `ui/settings/BackupViewModel.kt` (`Export`), `backup/DbBackup.kt` (`stageSanitised`).
- found by: the third release audit.
- root cause: only a yes/no was kept from the passcode check, while the database is copied after the file picker returns.
- fix: 2026-12-25: the verified hash goes along and must equal the stored one at copy time, else the export fails.
- test: `BackupSanitiseTest.nothingIsExportedOnAPasscodeThatIsNoLongerTheOne`.
- tags: backup, export, locks, passcode

## BUG-105: a second suggested password for a site replaced the first
- status: FIXED (v1.2.0, before the release).
- symptom: none seen; a password saved without a user name was overwritten by the next suggestion on the same site.
- where: `passwords/LoginRepository.kt` (`existing`).
- found by: the third release audit.
- root cause: suggested logins have neither user name nor form action, so all of a site matched each other.
- fix: 2026-12-25: only the same password makes two of them the same login.
- test: `LoginRepositoryTest.aSecondGeneratedPasswordNeverReplacesTheFirst`.
- tags: passwords, data-loss

## BUG-106: a passcode that could not be saved was treated as saved
- status: FIXED (v1.2.0, before the release).
- symptom: none seen; with full storage a group looked locked but opened without a passcode after a restart.
- where: `prefs/PreferencesRepositoryImpl.kt` (`update`), `prefs/PasscodeLock.kt` (`savePasscode`), `ui/settings/SettingsViewModel.kt` (`storePasscode`).
- found by: the third release audit.
- root cause: `update` swallows IOException, so the callers' error handling never ran.
- fix: 2026-12-25: `savePasscode` uses the throwing `updateOrThrow`; `storePasscode` reports a failure and locks the groups again.
- test: `PreferencesRepositoryImplTest.aPasscodeThatCannotBeStoredThrows`, `StorePasscodeTest.aFailedWriteIsReportedAndKeepsTheLocks`.
- tags: locks, passcode, datastore

## BUG-107: an unlocked locked private tab could start an add-on install
- status: FIXED (v1.2.0, before the release).
- symptom: none seen.
- where: `ui/main/MainViewModel.kt` (`locksChanged`, `sessionFor`), `ui/main/TabLocks.kt`.
- found by: the third release audit.
- root cause: the guard of BUG-095 looked only at visibility, and a new session started with it on.
- fix: 2026-12-25: `LockState.mayInstallFrom` is used on every lock change and for every session before its page loads.
- test: `TabLocksTest.aLockedPrivateTabNeverStartsAnInstall`.
- tags: extensions, private-tabs, locks

## BUG-108: a stopped download could show its name after its tab moved, closed, and the new group was locked
- status: FIXED (v1.2.0, before the release).
- symptom: none seen.
- where: `db/DownloadJobDao.kt`, `db/RecentlyClosedDao.kt` (`close`), `ui/main/MainViewModel.kt`.
- found by: the third release audit.
- root cause: the download's group was written in a separate, queued update.
- fix: 2026-12-25: closing a tab first writes its group to its stored downloads, in the same transaction.
- test: `DownloadRecoveryTest.aTabMovedAndClosedJustBeforeTheKillStillHidesItsDownload`.
- tags: downloads, locks, privacy, room

## BUG-109: a download paused before it had a file disappeared at restart
- status: FIXED (v1.2.0, before the release).
- symptom: none seen.
- where: `service/DownloadService.kt` (`recoverJobs`, `launchRun`).
- found by: the third release audit.
- root cause: an empty file address was read as "the file is gone".
- fix: 2026-12-25: an empty address with 0 bytes is kept and starts from zero.
- test: `DownloadRecoveryTest.aDownloadPausedBeforeItHadAFileStartsFromZero`.
- tags: downloads, recovery

## BUG-110: "Remove lock" closed its sheet as a success when the write failed
- status: FIXED (v1.2.0, before the release).
- symptom: none seen.
- where: `ui/main/MainViewModel.kt` (`removeLock`), `ui/main/TabLocks.kt` (`removeGroupLock`), `ui/main/LockSheets.kt`.
- found by: the third release audit.
- root cause: it returned true whatever the write did, and did not check the row count.
- fix: 2026-12-25: it says what happened; on a failure the sheet stays open with the reason.
- test: `RemoveGroupLockTest.nothingChangedIsNotASuccess`, `LockedTrayTest.onlyARemovedLockClosesThePasscodeSheet`.
- tags: locks, room, sheets

## BUG-111: two waiting builds could both take a stale build lock
- status: FIXED (v1.2.0, before the release).
- symptom: none seen; two builds at once run out of memory.
- where: `orchestration/bin/gradle-lock.ps1`.
- found by: the third release audit.
- root cause: a stale lock folder was read and deleted in separate steps (also after BUG-096).
- fix: 2026-12-25: the lock is a file Windows holds open and closes when its process ends, so it is never stale.
- test: checked by hand with a killed owner.
- tags: build, windows

## BUG-112: the error page and the website still drew the old logo
- status: FIXED (v1.2.0, before the release).
- symptom: "Can't reach this page" showed the old rings (owner, 2026-12-25).
- where: `gecko/ErrorPage.kt`, `website/index.html`, `website/styles.css`.
- found by: the owner.
- root cause: the page drew its own rings in CSS, so the new logo never reached it.
- fix: 2026-12-25: it draws the same shapes as `ic_pocket_zen.xml`; the website picture uses the private tab icon. Launcher, splash, notification, widget and README pictures were checked and are the new logo.
- test: `ErrorPageTest.showsTheLogoOfTheApp`.
- tags: logo, error page, website

## BUG-113: a made-up backup could hold any number of closed tabs, or a lock value that is not 0 or 1
- status: FIXED (v1.2.0, before the release).
- symptom: none seen.
- where: `backup/BackupRestore.kt`.
- found by: the fourth release audit.
- root cause: the row limit skipped `recently_closed`, and `isLocked` was only cast to a number.
- fix: 2026-12-25: the limit covers it, and any value other than 0 is stored as 1.
- test: `BackupRestoreTest.tooManyClosedTabsAreRefused`, `BackupRestoreTest.aLockIsOneOrZero`.
- tags: backup, locks

## BUG-114: smaller findings of the last release audits
- status: OPEN (planned for v1.2.1).
- symptom: none seen.
- found by: the fourth release audit.
- open: (1) restored tabs of another workspace can end in a new group without a lock (`backup/`); (2) a damaged restore marker can leave a file that was not there before (`backup/DbBackup.kt`); (3) a download first paused after its moved tab closed keeps the old group (`service/DownloadService.kt`); (4) the export checks the passcode before, not after, it copies the database; (5) killing the holder of the build lock leaves its Gradle running (`orchestration/bin/gradle-lock.ps1`); (6) a resumed download that finishes at once, with the app killed at that moment, can come back as paused (`service/DownloadService.kt`); (7) a made-up backup with very many bookmarks or very large tab rows can use too much memory at the next start (`backup/BackupRestore.kt`); (8) the last passcode typed stays in memory after locking (`prefs/PasscodeChecker.kt`); (9) letters typed very fast into "Repeat password" of the export can get lost, seen on the phone (`ui/settings/BackupUi.kt`).
- tags: backup, downloads, locks, build

## BUG-115: a settings file pushed to the restore folder could remove the passcode
- status: FIXED (v1.2.0, before the release).
- symptom: none seen.
- where: `backup/DbBackup.kt` (`restorePendingOnStart`).
- found by: the fifth release audit.
- root cause: the adb restore (DECISIONS 2026-12-15) takes any file from `Android/data/<pkg>/files/restore/`. A computer, or another app with storage access on Android 8 and 9, can write there. Settings without a passcode opened every locked group.
- fix: 2026-12-25: that folder is ignored while a passcode is set, or when that cannot be told.
- test: `BackupRestoreTest.pushedFilesDoNotTakeAPasscodeAway`.
- tags: backup, locks, passcode

## BUG-116: files in the restore folder replace live data without a check
- status: OPEN (planned for v1.2.1, high, first in line).
- symptom: none seen. Android 8 and 9: another app with storage access can replace tabs and settings.
- where: `backup/DbBackup.kt` (`restorePendingOnStart`).
- found by: the sixth release audit.
- root cause: any file in `Android/data/<pkg>/files/restore/` is installed at start when no passcode is set. With one it waits there and is installed once the passcode is off. Same in v1.1.0; BUG-115 closed only the passcode part.
- fix idea: take adb restores through a receiver guarded by `DUMP`, like `DbBackupReceiver`, that checks the files as `BackupRestore` does and stages them privately; stop reading that folder at start and delete what is in it. Update DECISIONS 2026-12-15 and the STATE restore steps.
- tags: backup, security

## BUG-117: a made-up backup can show a tab of a locked group as an Essential
- status: OPEN (planned for v1.2.1).
- symptom: none seen.
- where: `backup/BackupRestore.kt` (`copyTable`), `ui/main/MainViewModel.kt` (`openTabs`).
- found by: the sixth release audit.
- root cause: `isEssential` and `parentId` are taken over independently, and Essentials are not filtered by the locks.
- fix idea: a tab with a group is never an Essential or pinned after a restore, and `openTabs` filters Essentials too.
- tags: backup, locks, essentials

## BUG-118: resuming a download from a submitted form can save the wrong content
- status: OPEN (planned for v1.2.1).
- symptom: none seen.
- where: `gecko/ZenGeckoSession.kt`, `service/DownloadService.kt`, `service/DownloadTransfer.kt`.
- found by: the sixth release audit.
- root cause: the request method is not known, so a restart fetches the address with GET.
- fix idea: offer Pause only when the request is known to be a plain GET.
- tags: downloads

## BUG-119: a restore that fails late has already stopped downloads
- status: OPEN (planned for v1.2.1).
- symptom: none seen.
- where: `ui/settings/BackupViewModel.kt`, `backup/BackupRestore.kt`.
- found by: the sixth release audit.
- root cause: downloads are stopped before the settings of the backup are checked, and partial files that cannot resume are deleted.
- fix idea: prepare the whole restore first and stop downloads just before the hand-over.
- tags: backup, downloads

## BUG-120: the search text of the tab tray can stay visible after the app locks
- status: OPEN (planned for v1.2.1).
- symptom: none seen.
- where: `ui/main/TabTray.kt`.
- found by: the sixth release audit.
- root cause: the search is cleared only when all private tabs are hidden.
- fix idea: clear it whenever a lock hides more than before.
- tags: locks, tab tray
