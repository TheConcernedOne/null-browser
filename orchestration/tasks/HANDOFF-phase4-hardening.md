# Handoff: MVP Phase 4, v0.1 hardening

_Written 2026-12-15 by the session that finished Phase 3 (master `dbb49d3`, all branches merged, working tree clean). Read `CLAUDE.md`, `AGENTS.md`, `orchestration/STATE.md`, `orchestration/MVP.md` (Phase 4, non-functional targets, smoke checklist) and the newest `orchestration/BUGLOG.md` entries (BUG-013 to BUG-016) first._

## Where v0.1 stands
- **Phases 0, 1 and 3 are done**, and Phase 2 is covered by tab groups: browsing, tabs and the tab manager, tab groups, downloads, the PDF fix, history (3.3/3.4), private tabs (3.1), and deleting browsing data (3.2).
- **Containers (F4) were dropped for v0.1** (user, 2026-12-14; DECISIONS).
- **Unit tests:** 166 pass (`build-20261215-132652.log`).
- **Phase 4 is what's left** (MVP.md):
  - **4.1** Suspend inactive GeckoSessions (keep N live) to reach the 30-tab target.
  - **4.2 [Claude]** Measure cold start, run the full smoke checklist, and tag `v0.1` locally.

## 4.1 Session suspension: mostly built already, not yet proven
**What exists (verified 2026-12-15 by reading the code):**
- `ui/main/MainViewModel.kt`:
  - `:176` `maxLiveSessions` keeps 5 live sessions (2 if `isLowRamDevice`).
  - `:664` `trimSessions()` runs on every `showTab`. It saves the oldest non-visible sessions to `savedStates` (`saveState()`) and destroys them.
  - `:678` `onTrimMemory()` keeps only the visible session.
  - `sessionFor` restores a saved state when the tab is shown again.
  - `suspendableSessionIds` (`ui/main/PrivateTabs.kt`) also keeps one private session alive, so private cookies survive while private tabs exist.
- `ui/main/MainActivity.kt:96`: `onTrimMemory(level)` forwards low-memory levels to the view model.
- Background content processes that Android kills are recovered when the tab is shown (BUG-010, `ZenGeckoSession.recover()`).

**What's missing: proof on the phone that 30 tabs work.**
- **Phone:** Xiaomi `2508CRN2BE`, Android SDK 37, `MemTotal` 3.6 GB, not low-RAM (`ro.config.low_ram` empty), so N = 5.
- **Suggested test** (Claude, no Codex needed unless a fix is required):
  1. Back up the DB (see the phone rules below).
  2. Open 30 tabs with real pages. A list of distinct `am start -a android.intent.action.VIEW -d <url> -n app.zen.browser/.ui.main.MainActivity` calls works; mix heavy pages (news sites, Wikipedia, GitHub) with light ones.
  3. Switch through all of them in the tab manager.
  4. Watch `adb logcat` for `lowmemorykiller|lmkd|has died|onKill|onCrash|OutOfMemory`, and `adb shell dumpsys meminfo app.zen.browser` (total PSS of the main and `:tab*` processes).
  5. **Pass:** no app crash, no "This tab stopped working" that doesn't recover, every tab shows its page again when selected (the back/forward history kept), and the app is still usable.
- **If it fails:** read the evidence before changing N or adding anything. A likely knob is lowering N, or trimming on `TRIM_MEMORY_RUNNING_LOW` instead of only critical levels (check which levels `MainActivity.kt:96-101` counts as "low").
- **Unit tests already cover** the pure parts (`PrivateTabsTest` `suspendableSessionIds`). Add a test for any new pure rule.

## 4.2 Cold start, smoke checklist, tag
**Cold start, measured 2026-12-15:**
- **Method:** 3 runs on the phone, `am force-stop` then `am start -W -n app.zen.browser/.ui.main.MainActivity`.
- **Results:** `TotalTime` 2641 / 3097 / 2726 ms, with 19 tabs restored and the last tab a real page.
- **Target:** ≤ 2 s to a usable address bar (MVP.md non-functional), so this **misses by about 0.6-1.1 s**.
- **Not known yet:** whether the address bar is usable before `TotalTime` (first frame), and where the time goes.
- **Suggested next steps:**
  - Measure without restoring a page (a new-tab page as the last tab) to separate app start from Gecko start.
  - Look at what runs before the first frame: `ZenBrowserApp` creating the `GeckoRuntime` (and `GeckoPrefs.writeConfig`), Hilt, the Room open, `MainViewModel.init` (`convertWorkspacesToGroups`, `deleteEmptyFolders`, `selectMostRecentTab`).
  - A system trace (Perfetto) or `adb shell am start -S -W` plus logcat timestamps.
- Ask the user whether ~2.7 s is acceptable for v0.1 or must be fixed, once you know the cause.
- **Not in the 2 s:** the restored page itself takes ~12-15 s to come back on a cold start (Gecko reloads it; BUG-016 notes). It's not part of the 2 s target, but the user noticed a blank screen there before.

**The smoke checklist is out of date** (MVP.md "Smoke checklist"). Steps 6, 7 and 10 test workspaces and containers, which v0.1 no longer has. Proposed replacement for steps 6-10; ask the user before editing MVP.md:
6. Create a tab group, add two tabs, collapse and reopen it.
7. Close a tab with a swipe, then Undo; the tab and its page come back.
8. Open a private tab, kill the app, reopen, and confirm it is gone. (Unchanged.)
9. History shows the pages from steps 2-7 but not step 8. (Unchanged.)
10. Settings > Browsing data: delete cookies and site data, then confirm a site that had set cookies is logged out; tabs and history unchanged.
(Steps 1-5 stay as they are.)

**Tag:** after the checklist passes, `git tag -a v0.1 -m "..."` on master (local only, no remote). Confirm with the user first; a tag is the release marker.

## Open items found earlier (not blocking v0.1 unless the user says so)
- **Never checked on the phone:**
  - Undo after closing a private tab;
  - private cookies really dropped after the last private tab closes;
  - the tablet tab strip (needs `wm density`, see STATE);
  - private-mode colours in the light theme;
  - "Today and yesterday" in History's delete;
  - the browsing-data failure message;
  - cache and site-permission clearing (no easy on-device evidence).
- **Known gaps** (STATE "Known gaps"):
  - no downloads list screen;
  - site permission prompts not implemented (all denied);
  - two deprecation warnings (`ZenChrome.kt:214`, `SettingsActivity.kt:362`).
- **Test entries on the phone:** the History and tabs there are mostly test data restored from backups, not real browsing.

## Phone rules (learned the hard way)
- **Device:**
  - USB serial `JRWKZ9IZ956DO7PJ`. Often only the wireless entry `adb-JRWKZ9IZ956DO7PJ-OD5hm8._adb-tls-connect._tcp` is listed; use that as `-s`.
  - Git Bash: `MSYS_NO_PATHCONV=1` for device paths.
  - The phone filters `Log.d`; use `Log.i` for temporary diagnostics.
- **Installs:**
  - Every install shows a prompt that the user must accept on the phone. If it isn't accepted, retry.
  - An accepted install is sometimes a *fresh* install that wipes all app data: `firstInstallTime` = `lastUpdateTime` (BUG-013).
  - On 2026-12-15 the app was also found uninstalled with no install running.
- **Back up before every install, and check the backup before installing:**
  - Copy `databases/zen_browser.db` + `-wal` + `-shm` with `adb exec-out run-as app.zen.browser cat databases/<f>`.
  - Run `sqlite3` on a copy and confirm the tab count. A failed copy is a 41-byte error text like `run-as: unknown package`.
  - Install only if the count is a number.
- **Restore:**
  1. `sqlite3 <copy> "pragma wal_checkpoint(TRUNCATE)"` folds the WAL into the main file.
  2. Push it to `/data/local/tmp`.
  3. With the app stopped, run `run-as app.zen.browser sh -c 'rm -f databases/zen_browser.db-wal databases/zen_browser.db-shm && cp /data/local/tmp/... databases/zen_browser.db'`.
  4. Delete the temp file.
  5. After a fresh install, also run `pm grant app.zen.browser android.permission.POST_NOTIFICATIONS`.
- **Engine profile:** cookies are in `files/mozilla/<profile>.default/cookies.sqlite` (read them the same way). Thumbnails are in `cache/thumbnails`.
- **Screen:**
  - An orange chat-head bubble from another app sits at the top left (around x 0-110, y 320-430) and covers some controls. Tap around it or ask the user to move it.
  - Take a screenshot before blind taps; menu positions shift.
- **Destructive tests:** tests that delete data on the phone (clear data, close all tabs) need the user's OK first; say what can and can't be restored.

## Build and workflow notes
- **Build:** `.\orchestration\bin\verify-build.ps1 -Tasks ':app:assembleGeckoviewDebug',':app:testGeckoviewDebugUnitTest'`, run in the background (2-11 min).
  - Once (2026-12-15) it hung in `testGeckoviewDebugUnitTest` with 0 CPU for 27 min. Check the log's last-write time and the java processes' CPU. If it's stuck, stop the task and the test worker `java` process you started, then rerun.
- **Codex:**
  - Briefs are `orchestration/tasks/NNN-*.md`; the next free number is **012**.
  - Run with `-Sandbox workspace-write` in place when you aren't editing.
  - Record the file lock in STATE "In flight" first.
- **Git:** a branch per batch (`feat/...`, `fix/...`), a `feat:`/`fix:` commit plus a separate `docs:` commit, each ending `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`, then `git checkout master && git merge --no-ff <branch>`. Local only, no remote.
- **Fact-Forcing Gate hook:** the first Bash, Write or Edit per file and every "destructive" command (anything with `rm`) asks for facts first. State them (what it modifies, rollback, the user's instruction verbatim) and retry.
- **User preference** (memory): act, don't recommend. Install and check on the phone yourself; stop only for the user's help or verdict. Give a short non-technical summary at the end.

## Suggested order
1. 4.1 30-tab test → fix if needed (branch `feat/session-limits` or `fix/...`).
2. 4.2 cold start: find where the time goes, ask the user whether to fix or accept.
3. Agree the updated smoke checklist with the user, run it on the phone.
4. Tag `v0.1` (with the user's OK), update STATE/MVP.
