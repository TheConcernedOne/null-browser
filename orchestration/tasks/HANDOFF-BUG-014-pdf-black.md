# Handoff: BUG-014, a PDF page turns black after a prompt

_Written 2026-12-14 by the session that finished MVP 1.5 downloads (master `fd042a2`). Read `CLAUDE.md`, `AGENTS.md`, `orchestration/STATE.md` and `orchestration/BUGLOG.md` (BUG-014) first._

## The bug
- **Seen:** 2026-12-14 on the Xiaomi (Android SDK 37), 1 occurrence.
- **Steps:**
  1. Open `https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf`. GeckoView 162 shows it in its built-in pdf.js viewer, with a "Download" bar at the top.
  2. Tap Download. Zen shows its "Download file?" dialog. Tap Download in it.
  3. Android's "Allow Zen Browser to send you notifications?" prompt appears. Already while that prompt was up, the PDF page area was black; only the pdf.js "Download" bar was still drawn.
- **After:** the page stayed black after the download finished and after returning from the PDF reader app. It is not known whether a reload fixes it; that was not tried.
- **Not known:**
  - whether Zen's own dialog alone (no system prompt) causes it;
  - whether ordinary HTML pages go black too after a system dialog or app switch;
  - whether it happens on every try.

## What the code does today (verified 2026-12-14)
- One `GeckoView` lives for the whole screen. Sessions are swapped into it, and the view is covered with the theme colour until the first paint (`ui/main/BrowserViewport.kt:55-78`).
- `ZenGeckoSession.setVisible()` calls `session.setActive(visible)` and sets a priority hint (`gecko/ZenGeckoSession.kt:273-278`). It is only called on tab switches (`ui/main/MainViewModel.kt:201, 238-239`).
- **Nothing reacts to the activity lifecycle.** No code in `app/src/main` calls `setActive`/`setFocused` on pause/stop/resume or listens for `ON_START`/`ON_STOP` (grep for `setActive|setFocused|ON_STOP|ON_RESUME`: only the hits above). Firefox for Android sets the session inactive on stop and active again on start.

## Hypotheses (rank them by evidence before fixing; none is confirmed)
1. **Compositor or surface not restored.** A system prompt or another activity pauses or stops MainActivity. The SurfaceView surface is destroyed or paused, and when it comes back the content is not repainted. pdf.js draws pages into `<canvas>`, which may not redraw if Gecko keeps the session "active" through the stop and never gets a resume signal. A likely fix is lifecycle-driven `setActive(false)` on `ON_STOP` and `setActive(true)` + `setFocused(true)` on `ON_START` for the visible session.
2. **pdf.js specific.** The viewer frees its canvases when the page goes into the background (memory) and fails to re-render. If HTML pages are fine after the same steps, check `about:` / pdf.js behaviour in GeckoView 162, and whether `setActive` toggling makes it re-render.
3. **Compose dialog over a SurfaceView.** The Compose `AlertDialog` is a separate window. Check whether the dialog alone, with notifications already granted so the system prompt never shows, blackens the page.

## How to reproduce and narrow down (phone)
- Device `<device-serial>`. If only the wireless entry `adb-<device-serial>-<id>._adb-tls-connect._tcp` is listed, use that serial.
- In Git Bash, set `MSYS_NO_PATHCONV=1`.
- Every install wipes the app's data (BUG-013); the user must accept the install prompt on the phone.
- **Getting the system prompt back:** after an install, notifications are not granted, so the system prompt shows again. `adb shell pm revoke app.zen.browser android.permission.POST_NOTIFICATIONS` also works, but it changes an app permission on the phone, so ask the user first.
- Screenshots: `adb exec-out screencap -p > file.png`. Logcat: grep `GeckoViewPdfJsParent|Compositor|Surface|Isolated Web Content`.
- **Experiments, one at a time:**
  - (a) PDF + Zen's dialog only (notifications granted), tap Cancel;
  - (b) PDF + Home button, then back to Zen;
  - (c) an ordinary page (e.g. `https://example.com`) + Home, then back;
  - (d) PDF + the system notification prompt.
  - Record black or not for each, and whether a scroll or a reload brings the page back.

## Constraints
- Scope: `gecko/ZenGeckoSession.kt`, `ui/main/BrowserViewport.kt`, `ui/main/MainActivity.kt` and/or `ui/main/MainViewModel.kt`, plus a unit test if any pure logic appears (e.g. a lifecycle → active/focused mapping).
- No dependency or version changes (AGENTS.md rule 3).
- Don't read the root `*.txt`/`*.log` dumps or `app/build/`.
- Before fixing, search BUGLOG. After fixing, update BUG-014 with the confirmed root cause, the fix, and what did not work.
- **Hooks:** a Fact-Forcing Gate blocks the first Bash command and the first Write/Edit of each file. Answer what it asks (callers with file:line, that no duplicate exists, the user's verbatim instruction). Run a separate Grep/Glob whose path contains the target file, then retry.

## Workflow (user's standing rules)
- **Branch:** `fix/pdf-black` from `master`.
- **Commits:** short Conventional Commits (e.g. `fix: repaint the page after returning to the app`), each ending with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Docs go in their own `docs:` commit.
- **Merge:** into `master` with `--no-ff`, then a brief, non-technical PR summary in chat.
- **Build + tests:** run `.\orchestration\bin\verify-build.ps1 -Tasks ':app:assembleGeckoviewDebug',':app:testGeckoviewDebugUnitTest'` in the background (about 9 min). The baseline is 96 tests, 0 failures (`build-20261214-144513.log`). Quote the result.
- **Phone:** act, don't recommend. Install and check on the phone yourself. Stop only for the user's on-phone install approval or a decision.

## Done when
- [ ] Root cause confirmed by experiment (which of a–d go black, before vs after).
- [ ] Fix in place; experiments a–d no longer go black on the phone. Tab switching, the cold-start cover and crash recovery still work.
- [ ] Build + all tests green, result quoted.
- [ ] BUG-014 updated (root cause, fix, what failed), STATE.md updated.
- [ ] Merged with `--no-ff`, PR summary given.

---

## Future features and open follow-ups (for planning after this fix)
Source: `orchestration/MVP.md` (roadmap) and `orchestration/STATE.md` (Next steps / Known gaps), as of 2026-12-14. Phase 1 basics are complete.

### Needs a user decision first
- **2.5 Containers (F4):** workspaces are gone and Firefox for Android has no containers. Decide whether tab groups get their own Gecko `contextId` (logging in to a site in group A leaves it logged out in group B), or drop F4.

### Phase 3: privacy and history
- **3.1** Private-tab toggle and indicator. Private tabs are never saved and are gone after the app is killed (F6).
- **3.2** Clear-data screen: cookies, cache and history, through `StorageController` (F6). The roadmap still says "global and per workspace"; re-scope to global, or per group if 2.5 goes ahead.
- **3.3** Record history through `HistoryDelegate` into Room, with a migration. Private tabs record nothing (F5). Note: `ZenDatabase` still uses `fallbackToDestructiveMigration` (STATE, 0.5), so write a real migration first.
- **3.4** History screen: newest first, search, open, delete entry (F5).

### Phase 4: v0.1 hardening
- **4.1** Suspend inactive GeckoSessions (keep N live) to reach the 30-tab target without running out of memory.
- **4.2** Measure cold start (target ≤ 2 s), run the full smoke checklist, tag `v0.1` locally.

### Downloads follow-ups (from 1.5)
- A download link opened in a new tab leaves an empty tab behind; Firefox closes such a tab.
- A downloads list screen (not in the MVP; files are in the system Downloads folder today).
- Not yet checked on the phone:
  - a download that needs the site's login/cookies;
  - a `data:`/`blob:` download from a page;
  - the path where notifications are refused (snackbar only);
  - Cancel from the progress notification;
  - the progress bar on a slow, large download;
  - Android 8–9 (no device).

### Other known gaps and unchecked items
- Site permission prompts (camera, microphone, location, notifications) are not implemented; all requests are declined.
- Split view, glance, folders, mods, extensions and sync UIs are out of reach. Their activities and DAOs are still in the tree, waiting for a keep-or-delete decision.
- Two deprecation warnings: value-based `BasicTextField` (`ZenChrome.kt:214`) and `Slider` (`SettingsActivity.kt:362`).
- **Tablet tab strip:** not device-checked. Checking it needs `adb shell wm density 190`, then `wm density reset`; that changes a system setting, so it needs the user's OK each time.
- **TalkBack custom actions** on tab and group cards are unchecked. Option the user declined so far: add `ui-test-junit4` for Robolectric semantics tests, which needs approval.
- **V1 overhaul device checklist (STATE):** still listed as not fully device-verified, e.g. font scale 200%, rotation, the keyboard over page inputs, HTTPS-Only error page.
