# SPEC: small wins (four items)

Mock: `parts/small-wins.html` (7 phones). Paths are under `app/src/main/java/app/zen/browser/` unless stated. GeckoView is 162 (`gradle.properties:29`). Line numbers are from master at 81b19bb. Nothing here was run on a device.

Sensitive files (AGENTS.md "Audit", rules in `scripts/audit-rules.ps1`) are marked **[S]**; a PR that touches one needs the audit block. Split PRs per item so only items 1, 3 and 4 need it.

---

## 1. Launcher shortcuts

**Behaviour.** Long-press the app icon shows four static shortcuts, in this order: New tab, New private tab, Bookmarks, Downloads. Android shows at most 4 per activity (static plus dynamic together, `ShortcutManager.getMaxShortcutCountPerActivity`, 4 on most launchers), so no dynamic shortcuts are added. Static means no runtime code to keep in sync.

**Wiring.**
- New `app/src/main/res/xml/shortcuts.xml` **[S]** (`/res/xml/` rule) with four `<shortcut>` entries, `android:enabled="true"`, `shortcutShortLabel` from strings.
  - New tab: `app.zen.browser.action.NEW_TAB`, target `.ui.main.MainActivity`.
  - New private tab: `app.zen.browser.action.NEW_PRIVATE_TAB`, same target.
  - Bookmarks and Downloads: explicit intents to `.ui.bookmarks.BookmarksActivity` and `.ui.downloads.DownloadsActivity`. A launcher shortcut may start an `exported=false` activity (`AndroidManifest.xml:91-101`); verify on the phone, else route through MainActivity with an action.
- `AndroidManifest.xml:66-69` **[S]**: add `<meta-data android:name="android.app.shortcuts" android:resource="@xml/shortcuts"/>` inside the MAIN/LAUNCHER activity. Do not add the actions as exported intent-filters: a custom action in the shortcut intent is delivered by explicit component, so no new exported surface.
- `ui/main/MainActivity.kt:255` `openFromIntent` **[S]**: handle the two actions before the `ACTION_VIEW` check. Copy the guard at `:284` (`FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` returns): reopening from Recents replays the launch intent and must not open another tab each time.
  - NEW_TAB: `viewModel.createNewTab()` after `onboardingViewModel.awaitDecision()` (same as the VIEW branch, `:274-277`).
  - NEW_PRIVATE_TAB: `viewModel.createNewTab(isPrivate = true)`. `MainViewModel.kt:569` already returns when `privateHidden` is true (passcode set and locked), so with a passcode the user lands on the lock screen and no tab is made; confirm that after unlock the tab is not created silently (it must not be: the request is dropped, which is the safe default).
- Strings: three labels, plus long labels for launchers that show them.

**Private shortcut and leaks.**
- Label "New private tab" is visible to anyone looking at the home screen. That is the same as other browsers; it is the user's choice to leave the shortcut. The icon is a neutral mask outline (`res/drawable`, one vector, monochrome-safe), not the purple private colour.
- The shortcut intent carries no URL and no extra, so nothing about page content is in the launcher or in the task's root intent.
- Recents: the task thumbnail is the existing behaviour (`FLAG_SECURE` only while a passcode is set and private is unlocked, `MainActivity.kt:152-157`). The shortcut does not change that. State this in the PR and do not claim more.
- Users can disable shortcuts in the launcher; nothing to do.

**Edge cases.** Shortcut pressed while the app is running: `onNewIntent` (`:176`) goes through the same function. Fresh install before onboarding: waits for `awaitDecision`. Android 7.1 and older: static shortcuts need API 25; `minSdk` check before relying on it (the manifest meta-data is ignored below 25, harmless).

**Tests.** Unit: a small pure function `shortcutAction(action): NewTab | NewPrivateTab | None` in a new `ui/main/LauncherShortcuts.kt`, tested for the two actions, an unknown action, null, and "launched from history ignored". Instrumented checks are out of scope; verify on the phone: long-press, each of the four, then Recents re-open does not add a tab.

---

## 2. Save page as PDF

**Behaviour.** Main menu row "Save as PDF" between "Copy link" and "Desktop site" (`ui/main/ZenChrome.kt:728-737`). Tap: a snackbar "Saving PDF…" with Cancel, then "Saved to Downloads" with Open, or "Couldn't save the PDF" with Retry. The file is also announced by the existing download notification.

**API.** `GeckoSession.saveAsPdf(): GeckoResult<InputStream>` is in GeckoView since about 1xx and is part of 162; **verify in the 162 AAR** (`javap` on `GeckoSession`) before building, and fall back to disabling the row if it is missing. The page's own `window.print()` calls `GeckoSession.PrintDelegate`; do not wire that now (skipped).
- `gecko/ZenGeckoSession.kt` **[S]** (private-tab and engine file): add `fun saveAsPdf(): GeckoResult<InputStream> = session.saveAsPdf()`, next to `setDesktopMode` (`:690`).
- `ui/main/MainViewModel.kt` near `toggleDesktopMode` (`:1112`): `fun savePdf()` takes the current session, calls it, then hands the stream to the existing download pipeline: `DownloadService.start(context, DownloadOffer(id = ..., fileName = pdfName(title), mimeType = "application/pdf", size = null, body = stream))` (`service/DownloadService.kt:50-56, 90`). That gives MediaStore Downloads on Android 10+ and the file path on older Android (`:307-319`), the notification, de-duplication of names, and the entry in the Downloads screen. No new storage code.
- File name: reuse `service/DownloadNaming.kt` (sanitising) with the page title, else the host, plus `.pdf`.
- Result: the existing `DownloadResult` flow (`:105`) already reports done and failed; reuse its snackbar. Cancel calls `GeckoResult.cancel()` on the pending result and `body.close()`.
- `ui/main/ZenChrome.kt:179-190` add `onSavePdf` to the actions class; `MainActivity.kt:691-701` wire it.

**Rules.**
- **Private tabs: the row is hidden** (like "Add to home screen", `ZenChrome.kt:719`, `MainActivity.kt:463`), so a private page never gets a file on disk or a Downloads entry. My call; the alternative (allow it with a warning) is simple to add later.
- Disabled when there is no page, on an error page or a crashed tab (`hasPage`, `runtime.crashed`, as the other rows do), and on a PDF already open (a PDF page is already a file).
- Time limit 60 s, then fail. Large pages are streamed, not read into memory.
- Failure causes to cover: Gecko result error, stream I/O error, disk full, service not startable in the background (`start` already reports `Failed`).

**Tests.** Unit: `pdfFileName(title, host)` (empty title, slashes, very long title, emoji, null) and the "row visible" rule `canSavePdf(hasPage, isPrivate, crashed, isPdf)`. Phone: a long page, a private tab (row absent), airplane mode, full storage if possible.

---

## 3. Clear data on exit **(sensitive)**

**What "exit" means on Android.** There is no real exit. Zen defines it as: **Zen's last window is gone.** The clear runs in these cases, with two safety nets:
1. **Quit.** A new menu row "Quit" appears only while Clear on exit is on. It clears, then `finishAndRemoveTask()`. This is the one reliable, immediate path.
2. **Back out of the last screen** (`BackAction.EXIT`, `ui/main/BackNavigation.kt:8`): `MainActivity.onDestroy` with `isFinishing` clears in the running process (best effort, the process may be killed first).
3. **Swiped from Recents, killed by Android, crash, reboot:** no callback is guaranteed (the process can die with no code run). So the clear is **also done at the next start**: `ZenBrowserApp.onCreate` (main process only, `isMainProcess()`, `:70-95`) sets a persisted flag `clear_pending = true` whenever the process starts and the feature is on, and the first Gecko use waits for the clear (see below) before restoring tabs. In practice: every cold start clears what the previous run left. A warm start (activity re-created, process alive) does not clear.
- **Going to another app or the home screen is not exit.** Nothing is cleared.
- The user is told this in the (i) and in the confirmation dialog (one line: clears when Zen closes).

**Defined data (user picks from this list; checklist sheet in the mock).**

| Item | Default when first enabled | How |
|---|---|---|
| Browsing history | on | `database.historyDao().deleteAll()` (as `SettingsViewModel.kt:215-218`) |
| Cookies and site data | on | `StorageController.ClearFlags.SITE_DATA` |
| Cached images and files | on | `ClearFlags.ALL_CACHES` |
| Open tabs | off | normal tabs only (see below) |

**Not offered, by rule:** saved passwords (never, not even as an option), bookmarks (never), site permissions, Essentials and pinned tabs, downloaded files, extensions. The password and bookmark line is printed in the chooser sheet.
- **"Downloads list (not files)" is dropped.** The Downloads screen lists the real files from MediaStore (`service/DownloadList.kt:38-69`); Zen keeps no list of its own, so a list-only clear is impossible without deleting files. State this to the owner.
- **Open tabs:** closes normal tabs only and keeps Essentials and pinned tabs. This differs from the existing "Open tabs and Essentials" target (`SettingsViewModel.kt:262`), so it needs its own path. If that is too much, drop this row for v1; it is the only optional one. My call: keep, off by default.
- **Private tabs:** they live in memory only (`MainViewModel.kt:187, 588`), so a killed process already loses them, and private browsing writes no history. On an in-process exit the private tabs are closed too. The clear never reads or logs private-tab URLs.

**Settings and confirmation.**
- Settings > Privacy, new group "Close and clear": switch "Clear on exit" with an (i) ("Deletes the data you pick each time Zen closes. Passwords and bookmarks are never deleted."), and, while on, a row "What to clear" showing the selection (opens the sheet). Default **off**.
- Turning it **on** shows a confirmation dialog first, naming what will be deleted (from the current selection) and that sites will sign out; Cancel leaves it off. Turning it off needs no dialog. An empty selection turns the switch off.
- Keys already exist, unused: `PreferenceKeys.java:91-92` (`CLEAR_ON_EXIT`, `CLEAR_ON_EXIT_DATA` as a string set), `ZenPrefs.kt:164-166`. Reuse them and add `PrefKeys.kt` constants (`PrefKeys.kt:51` shows the style). They are in the sanitised backup (`backup_rules.xml`), so a restore keeps the setting but **not** `clear_pending` (store that flag in a non-backed-up place, `noBackupFilesDir`).

**Next-start sequence (`ZenBrowserApp`, `gecko/`).**
1. `isMainProcess()` and feature on and `clear_pending`.
2. Before the first tab restore, run the selected clears: engine clear needs `geckoRuntime`, so the splash shows the ring with "Clearing browsing data…" (phone 5) while it runs. Cap the wait at 3 s; after that, continue loading with the clear still running, but **no page loads until it finishes** so that no new cookie is erased and no old one used. If it cannot finish in 3 s, show the page card empty with the same line.
3. Success: remove `clear_pending`, brief "Browsing data cleared". Any failure: keep `clear_pending`, say "Couldn't clear everything. Will retry"; it runs again next start. Never block the app forever.
4. The new code lives in a new `privacy/ClearOnExit.kt` (not on the sensitive list by name, but it deletes data: **audit it anyway**, AGENTS.md "If a change handles private data or security in a file outside the list, audit it too").

**Existing "Delete browsing data" code.** Do not copy it. Extract the body of `SettingsViewModel.clearData` (`:201-247`) and `clearEngineData` into `ClearOnExit`'s shared function `clearBrowsingData(targets): ClearResult`, used by both the manual button and exit. `browsingDataFlags` (`:290`) is reused as is. Behaviour of the manual button must not change; its tests (`SettingsViewModel` clear tests, find with grep) stay green.

**Files (sensitive marked).**
- `ZenBrowserApp.kt` **[S]**, `ui/main/MainActivity.kt` **[S]** (onDestroy, Quit), `ui/settings/SettingsActivity.kt` **[S]** (`PrivacySettings` at `:473`, dialog and sheet), `ui/settings/SettingsViewModel.kt` (audit the extraction, AGENTS.md note), `ui/main/MainViewModel.kt` (private/normal tabs close), `ui/main/ZenChrome.kt` (Quit row), `prefs/PrefKeys.kt`, new `privacy/ClearOnExit.kt`.
- `AndroidManifest.xml` not needed.

**Tests.** Unit (pure logic, no Gecko): `clearTargetsFor(prefSet)` maps stored strings to targets and **drops unknown or "passwords"/"bookmarks" entries even if present in a hand-edited or restored set** (the "never" rule must be enforced in code, not only by the UI); `shouldClearOnStart(enabled, pending, isMainProcess)`; default selection; empty selection means off; flags union. Instrumented/phone: Quit, Back-out, swipe from Recents then relaunch, kill via `adb shell am kill`, airplane (no effect), failure then retry, private tab open during the clear, a password and a bookmark still present afterwards (the key acceptance check).

**Audit.** Required (database/history and private-tab code, clearing data, `MainActivity`/`ZenBrowserApp`). The audit block must list a test for "never passwords or bookmarks".

---

## 4. Desktop mode remembered per site

**Today.** Per tab only: `MainViewModel.toggleDesktopMode` (`:1112`) flips `session.setDesktopMode` (`gecko/ZenGeckoSession.kt:690`) and the runtime flag; a new page in the same tab or a new tab loads mobile again.

**Where site data lives.** "Site settings" is a Gecko permissions list: `SettingsViewModel.sites` and `refreshSitePermissions` (`:103-120`), `gecko/StoredSitePermissions.kt`, the screen at `SettingsActivity.kt:190, 312, 482`. Gecko's permission store has no desktop-mode entry, and Room has no per-site table (`db/ZenDatabase.kt:31-47`, version 5). So the choice is stored in **DataStore** as a string set of hosts, not Room: no migration, no schema file, no `db/` change. (A Room table would be correct only if per-site data grows; not now.)
- Keys (`prefs/PrefKeys.kt`, `PreferenceKeys.java`): `DESKTOP_SITES` (`Set<String>`) and `DESKTOP_ALL_SITES` (Boolean, default false).
- Host key: lowercase, leading `www.` removed, from the committed top-level URL; only http/https. IDN stored as punycode.
- No migration is needed: new keys, defaults empty and false, existing users see no change until they pick. Per-tab choices made before the update are not remembered (they never were).
- Backup: the preferences file is backed up (sanitised); the host list goes with it. Acceptable; say so in the PR. Cap the set at 500 hosts, oldest dropped.

**Behaviour.**
- Menu "Desktop site" row (`ZenChrome.kt:731-737`) keeps its switch. When on, a segmented choice appears under it: **This site** (default) / **All sites**, with an (i): "This site remembers it for next time. All sites uses the desktop layout everywhere." (one line, no helper text under the row).
- Switch on + This site: add host to `DESKTOP_SITES`. Switch on + All sites: set `DESKTOP_ALL_SITES`. Switch off: remove the current host; if All sites was on, turn it off (my call: no "all except this one"; keep one level of choice).
- Applying: when a top-level navigation starts on a host, desired = `ALL || host in SITES`. If it differs from the session, set the mode first. Hook in `gecko/ZenGeckoSession.kt` **[S]** at the navigation start (`onLoadRequest`), so the first load already uses the right mode. If changing the setting mid-request does not take effect on Gecko 162, fall back to set then `loadUri` once and avoid a loop (one retry per navigation). **Unverified: confirm on the phone.**
- Any "on" is remembered (This site or All sites); the old "this tab only" mode goes away. My call, noted for the owner.
- **Private tabs:** read yes, write never. The saved list applies to a private tab (a host the user saved), but toggling in a private tab changes that tab only, the "This site / All sites" choice is hidden, and nothing is added to `DESKTOP_SITES`. The Site settings screen never gains a row from private browsing.
- **Clearing:** Settings > Privacy > Site settings gets a switch "Desktop site for all sites" at the top and per-site rows tagged "Desktop site"; X forgets that site (and its other permissions stay). "Clear all site settings" (renamed from "Clear all site permissions", `SettingsActivity.kt:748`) also empties `DESKTOP_SITES` and turns the global off. "Delete browsing data > Site permissions" (`ClearTarget.PERMISSIONS`, `SettingsViewModel.kt:274`) also clears the list. Clear on exit never touches it.
- The row list merges Gecko permission hosts and desktop hosts (`groupStoredPermissions`, `StoredSitePermissions.kt:28`), with a subtitle that lists the parts.

**Files.** `ui/main/ZenChrome.kt`, `ui/main/MainActivity.kt` **[S]** (wiring), `ui/main/MainViewModel.kt` (state, private rule; touches private tabs, audit that part), `gecko/ZenGeckoSession.kt` **[S]**, `ui/settings/SettingsActivity.kt` **[S]**, `ui/settings/SettingsViewModel.kt`, `gecko/StoredSitePermissions.kt`, `prefs/PrefKeys.kt`, `prefs/PreferenceKeys.java`. No `db/`, no `app/schemas`.

**Tests.** Unit: `siteKey(url)` (www, case, port, IDN, non-http, null), `desiredDesktop(all, sites, host, isPrivate)`, set cap and eviction, private never writes (a test on the pure "save choice" function), clear-all empties both. Phone: toggle on a site, close and reopen the tab, restart the app, private tab on the same site, Forget.

---

## My calls (list for the owner)
- Shortcuts: New tab, New private tab, Bookmarks, Downloads; static only.
- PDF: row hidden in private tabs; PDF goes through the existing download pipeline.
- Clear on exit: next-start clear is the real guarantee; Quit row only while the feature is on; Downloads-list type dropped; open tabs optional and off.
- Desktop: DataStore not Room; "This tab only" dropped; "All sites" is a single global switch.

## Not verified
- GeckoView 162 has `saveAsPdf`, and a navigation-time mode change works without a second load: unchecked, needs the AAR and a phone.
- Launcher shortcut can target the non-exported Bookmarks and Downloads activities.
- Nothing here was built or run. The mock was clicked through in a desktop browser only (phone 4 steps, chips, light mode); Gemini review is left to the lead.
