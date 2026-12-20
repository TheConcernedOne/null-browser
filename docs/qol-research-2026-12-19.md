# QoL research for the next build wave (2026-12-19)

Report only, no code changed. Repo state when written: v0.5.2 (v0.6.1 shipped later the same day), GeckoView `162.0.20261204170453` (`gradle.properties:29`), minSdk 26, targetSdk 37.
Author: Sonnet 5.5 lead from four Haiku research digests plus the lead's own greps; reviewed by an Opus subagent (see the last section).

## How to read this

- **Recommended Wave 2 build** = ideas 1, 2 and 3. Briefs are in "Build briefs".
- Paths are relative to `app/src/main/java/app/zen/browser/` unless they start with `app/`, `docs/` or `orchestration/`.
- "Shipped" means a code path exists (static read). Nothing here was run on a phone.
- Wave 2 file locks. **Search:** `ui/main/AddressInput.kt`, `AddressSuggestions.kt`, `AddressDisplay.kt`, `SelectionSearch.kt`, `gecko/SearchSelectionActionDelegate.kt`. **Memory:** `gecko/ZenGeckoSession.kt`, `ZenGeckoView.kt`, `EngineSettings.kt`, `ui/main/InactiveTabs.kt`, `ThumbnailStore.kt`, `TabTray.kt`, `db/TabDao.kt`, `prefs/TabAndLinkSettings.kt`.
- Sources are cited as URLs or `file:line`. Items marked "(general knowledge)" come from the author's background knowledge of other browsers and were not looked up; the reviewer should treat them as unsourced.

## Already shipped (do not propose again)

| Area | Evidence |
|---|---|
| Tab groups, tray grid/list, tab search, swipe-close, Undo snackbar, recently closed, drag reorder, multi-select | `ui/main/TabGroups.kt:52`, `TabTray.kt:152,304`, `MainActivity.kt:512-535` |
| Wide-screen tab strip (not tablet-verified) | `ui/main/TabStrip.kt:62` |
| Inactive tab auto-close, private tabs with passcode | `ui/main/InactiveTabs.kt:11`, `PrivateTabs.kt:10` |
| Address bar: search, suggestions (open tabs, bookmarks, history), inline host completion | `AddressInput.kt:34`, `AddressSuggestions.kt:37,62` |
| Hide toolbar on scroll, full-screen browsing, page edge swipe, system Back | `gecko/ZenGeckoView.kt:16`, `FullscreenBrowsing.kt:11`, `gecko/PageSwipe.kt:11` |
| **Pull to refresh** | `gecko/ZenGeckoView.kt:29` (`shouldRefresh`), `MainActivity.kt:747` |
| Find in page | `ui/main/FindInPage.kt:41`, `ZenGeckoSession.kt:511-526` |
| Reader view (own extension, in the page menu) | `ZenChrome.kt:363,572`, `gecko/ReaderView.kt:14` |
| **Share page**, copy link, link long-press menu, add to home screen, desktop-site toggle | `MainActivity.kt:603` (`onShare`), `LinkContextMenu.kt:38`, `MainActivity.kt:417-433`, `ZenChrome.kt:565` |
| Open links in other apps | `gecko/ExternalLinks.kt:16-49`, `ui/main/LinkInApps.kt:26` |
| Downloads list and service | `service/DownloadService.kt`, `ui/downloads/DownloadsActivity.kt` |
| Translate | `gecko/Translations.kt:22`, `ui/main/TranslationUi.kt:54` |
| Per-site permissions, Site settings | `gecko/StoredSitePermissions.kt:28`, `SettingsActivity.kt:458` |
| Theme, website text size, force-zoom | `ui/theme/ZenTheme.kt:246`, `SettingsActivity.kt:797-826`, `EngineSettings.kt:50,79` |
| Passwords/autofill, save and select sheets | `gecko/LoginStorage.kt:25`, `ui/main/PagePromptUi.kt:202,232` |
| Bookmarks (flat), history (copy, delete, open in new tab) | `ui/bookmarks/`, `ui/history/HistoryActivity.kt:195-208` |
| Extensions, uBlock, AMO install | `gecko/Extensions.kt:45`, `ui/main/ExtensionPromptUi.kt:39` |
| Firefox import, clear browsing data, HTTPS-only, GPC, update check | `ui/settings/ImportFirefoxActivity.kt:48`, `SettingsViewModel.kt:277`, `SettingsActivity.kt:450-486`, `updates/ReleaseUpdates.kt` |
| Media session, PiP | `gecko/GeckoMediaSession.kt:15`, `ZenGeckoSession.kt:590-601` (not device-verified) |

Deferred or dropped on purpose: split view, glance, mods, boosts, live folders, sync, foldable layouts ("Not planned", `orchestration/MVP.md:45-47`); workspaces and containers (dropped 2026-12-14, `orchestration/DECISIONS.md:73`, `MVP.md:116`).

## What the research found

**Zen desktop mapping** (docs.zen-browser.app/user-manual names Workspaces, Split View, Compact Mode, Glance; zen-browser.app/welcome adds Zen Mods; `https://docs.zen-browser.app/user-manual`). The user manual does not name essentials, folders, boosts or tab unloading, so those are unverified. Phone fit: compact mode already shipped (hide on scroll, full-screen); workspaces became tab groups; split view is only useful with Android multi-window and Firefox for Android lacks it (https://www.notebookcheck.net/Firefox-still-sucks-on-Android-tablets-despite-making-progress-on-the-desktop.1008084.0.html). Little new to take from Zen desktop.

**Android norms** (sourced): swiping the address bar to change tabs exists in Chrome (https://www.androidpit.com/how-to-switch-tabs-chrome), Vivaldi 5.3 (https://www.androidcentral.com/apps-software/vivaldi-on-android-gets-better-tab-management-features-and-search-engine-syncing) and Samsung Internet (https://developer.samsung.com/internet/android/overview.html). Firefox has pull to refresh, reader mode and an Undo snackbar (https://support.mozilla.org/en-US/kb/get-familiar-firefox-android). DuckDuckGo has one-tap data erase and HTTPS upgrade (https://www.androidauthority.com/duckduckgo-vs-chrome-incognito-mode-3590389). The web digest's feature matrix was mostly unconfirmed ("?"), so no ranking leans on it. Recurring complaints about Gecko Android: tab switching takes an extra step, and the address-bar swipe is the one convenient shortcut (Notebookcheck, same URL as above); data management (tabs export, bookmark import/sort) is weak (https://connect.mozilla.org/t5/discussions/the-mobile-version-of-firefox-version-133-0-lacks-many-features/m-p/103451).

**GeckoView 162** (javadoc at https://mozilla.github.io/geckoview/javadoc/mozilla-central/ is newer than 162; its CHANGELOG lists up to v164, so every "yes" must be confirmed by compiling against 162): `GeckoSession.saveAsPdf()` returns `GeckoResult<InputStream>`; `GeckoSession.reload(int flags)`; `ContentBlocking.Settings.setSafeBrowsing(int)` and `setBounceTrackingProtectionMode(int)`; `GeckoRuntimeSettings.setFontInflationEnabled(boolean)`. Not found in the docs read: a force-dark API, a cookie-banner setting, per-site zoom, `printPage`, a QR-scan API, passkey docs. The repo already uses the finder, translations, autofill storage, selection actions, media session and PiP (see the table above).

**Known UX problems** (`docs/ux-audit-2026-12-15/REPORT.md`, a v0.1 audit): almost all critical, high and medium items are fixed. Still open and QoL-relevant: L4 "default view for new tabs" (`orchestration/STATE.md:35`), saved per-site permission prompts, flat bookmarks. Open bugs, not QoL: BUG-021 backup (`orchestration/BUGLOG.md:217`), empty tab after a download (STATE.md:38 vs DECISIONS.md:88 conflict; needs a phone check).

## Ranked ideas (impact per effort)

Impact H/M/L, effort S/M/L. Ranking: H/S first, then H/M, then M/S, and so on; ties go to the lower-risk idea.

### 1. Receive shared links/text and "Search with Zen" from other apps. H / S. **Recommended Wave 2 build**
- **User sees:** "Zen" appears in the Android Share sheet for text and links, and in the text-selection menu of other apps ("Search with Zen"). A shared URL opens in a new tab; shared plain text becomes a search.
- **Why:** today Zen can only be launched by `ACTION_VIEW` of http/https links. The manifest has no `SEND` or `PROCESS_TEXT` filter (the only `MainActivity` filter is VIEW at `app/src/main/AndroidManifest.xml:69-75`; lines 27-32 are `<queries>`) and `MainActivity.openFromIntent` (`MainActivity.kt:254`, check at :266) returns unless the action is `ACTION_VIEW`. Sharing a link from a messenger into your browser is the most basic daily action (general knowledge: Firefox, Chrome, Brave all register `ACTION_SEND text/plain`).
- **Evidence:** the two code lines above. No source confirms competing browsers' exact filters; unsourced.
- **GeckoView:** none needed. Pure Android intents plus the existing `createNewTab`.
- **Risk:** low. No data loss. Privacy: shared text is searched with the user's engine, so it goes to that engine; same as typing it. Only http(s) may open as a URL: `classifyAddressInput` also treats `moz-extension://` text as navigable (`AddressInput.kt:62-67`), so the router must check the scheme itself and send everything else to search.
- **Files:** `app/src/main/AndroidManifest.xml` (the `MainActivity` intent-filter block, lines ~60-76), `ui/main/MainActivity.kt` (`openFromIntent`, ~254-275), new `ui/main/IncomingIntent.kt`, new test. Search-wave check: call `resolveAddressInput` (`AddressInput.kt:72`) or `classifyAddressInput` (`:87`) read-only, never edit them; Wave 2 search work may change its signature, so re-check at merge time. **Overlap:** the manifest is also touched by idea 3, and `MainActivity.kt` by idea 2 (see "Recommended Wave 2 build: file disjointness"). Free add-on: also accept `ACTION_WEB_SEARCH` (assistants, other apps) in the same classifier.
- **Tests:** pure function `incomingIntentTarget(action, type, text, dataString) -> Open(url) | Search(text) | Ignore`. Reads `EXTRA_TEXT` / `EXTRA_PROCESS_TEXT`, not `dataString`. Table-driven JVM test: SEND with URL, SEND with plain words, SEND with `javascript:` or `moz-extension://` text (both become a search, never an open), PROCESS_TEXT, WEB_SEARCH, empty, multiple URLs in text (first http(s) wins), VIEW unchanged.
- **Phone:** share from another app; select text in another app; app cold and warm start (`onNewIntent` at `MainActivity.kt:174`); first-run onboarding gate (`onboardingViewModel.awaitDecision()`).

### 2. Swipe the toolbar left/right to switch tabs. H / M. **Recommended Wave 2 build**
- **User sees:** drag sideways across the address bar (when it is not being edited) to go to the previous or next tab, as in Chrome, Vivaldi and Samsung Internet.
- **Why:** the tray is the only way to switch tabs today (no swipe code exists: `grep -i swipe ui/main/*.kt` only finds the page edge swipe `PageSwipe`). Tab switching is the most-cited friction on small Gecko browsers (Notebookcheck URL above).
- **GeckoView:** none. Compose `pointerInput` on the toolbar; switch with the existing `MainViewModel.selectTab` (`MainViewModel.kt:510`). `BrowserToolbar` has no ViewModel and no tab list (its only tab hook is `onSwitchTab`, wired at `MainActivity.kt:658`), so the call site in `MainActivity.kt` (~645-660, `ToolbarActions` built at ~590-612) needs a new callback or a tab list.
- **Risk:** the unfocused address bar is a single-line `BasicTextField` inside the toolbar `Row` (`ZenChrome.kt:284-309`; `AddressDisplay.kt` has no composable, only `displayHost`/`isSecureUrl`). It scrolls sideways for long URLs and claims taps, so a parent drag detector will fight it; winning needs `PointerEventPass.Initial` interception, which costs horizontal URL scrolling when unfocused. Accept that trade or restrict the swipe to drags that start outside the text (decide in the build and record it in the PR). Also conflicts with hide-on-scroll; disabled while the field is focused. Tab order: `tabs` (`MainViewModel.kt:154`) and `privateTabs` (`:158`) are separate lists and the tray groups tabs, so "adjacent" means adjacent within the current mode (normal or private), in the order the tray shows, never crossing into hidden private tabs (`privateHidden`). No data risk. Battery: none.
- **Files:** `ui/main/ZenChrome.kt` (`BrowserToolbar`, line 174; modifier on the container), `ui/main/MainActivity.kt` (the `BrowserToolbar(` call, ~645-660), `ui/main/MainViewModel.kt` only if a helper is needed there, new `ui/main/TabSwipe.kt` + test. None is in either Wave 2 lock list. **Do not edit `AddressDisplay.kt`** (search wave; it has no composable anyway).
- **Tests:** pure `adjacentTab(orderedVisibleTabIds, currentId, direction) -> tabId?` (the caller passes the current mode's tabs in tray order, so no `privateHidden` argument) and a `swipeDirection(dx, threshold)` helper: no wrap (stop at the ends), first/last tab, current tab missing, single tab, drag below threshold.
- **Phone:** gesture feel and threshold; conflict with cursor placement and with the dynamic toolbar; RTL layouts; the tablet strip (does not show the toolbar bar the same way, `TabStrip.kt`).

### 3. Make Android backup actually save the tabs DB and settings (BUG-021). H / M. **Recommended Wave 2 build**
- **User sees:** after a reinstall or phone change, tabs, groups, bookmarks, history, passwords and settings (including the private-tabs passcode) come back via Google backup / device transfer.
- **Why:** `orchestration/BUGLOG.md:217-222` (BUG-021) says Android backup saves neither the DB nor the preferences; its root cause is labelled inference, unverified on a device, and is partly stale. Code facts, checked here and by the Opus review: `AndroidManifest.xml:38-41` declares `backupAgent` without `fullBackupOnly`; `ZenBackupAgent.kt:16` uses `FileBackupHelper("databases/zen_browser.db")`, which resolves relative to `filesDir`, so the DB is missed; the preferences helper (`ZenBackupAgent.kt:20`, `datastore/zen_preferences.preferences_pb`) already has a correct filesDir-relative path; `res/xml/backup_rules.xml` and `data_extraction_rules.xml` put the DataStore file under domain `sharedpref`, but it lives in `files/datastore/`, which is domain `file`. (`STATE.md:33` is about the manual export lacking prefs, which `DbBackup.export` now includes, `DbBackup.kt:42-50`; it is not evidence for BUG-021.) The manual export/restore receiver is not affected.
- **GeckoView:** none.
- **Risk (two found by the Opus review):** (a) WAL: Room runs in WAL mode and `DbBackup` does NOT checkpoint (it copies `.db`, `-wal`, `-shm` as they are, `DbBackup.kt:25-40`; no checkpoint code exists in the repo). A backup of `zen_browser.db` alone with `-wal`/`-shm` excluded drops recent writes, and Auto Backup runs the app in restricted mode with Room closed. The brief must include `-wal` and `-shm` in the rules (SQLite recovers them on open) or checkpoint in `onFullBackup`. (b) Passwords: logins live in the DB (`ZenDatabase.kt:43`) and are encrypted with an AndroidKeyStore key (`passwords/PasswordCipher.kt:16,45`); keystore keys are not backed up, so restored logins cannot be decrypted after a reinstall or on a new phone. The build must make undecryptable logins fail gracefully (skip or delete, no crash), and the owner must know saved passwords will not survive a reinstall. The Auto Backup quota (25 MB) also matters as history grows (from memory, not checked). Privacy: cloud backup uploads browsing history. None of this is provable on a JVM.
- **Files:** `backup/ZenBackupAgent.kt`, `backup/DbBackup.kt`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml`, `app/src/main/AndroidManifest.xml` (one attribute on `<application>`, around lines 38-41), and `passwords/LoginRepository.kt` only if decrypt failure is not already handled. All outside both Wave 2 lock lists. **Overlap with idea 1 on the manifest**: different elements about 30 lines apart, so a textual merge is clean; merge this one first.
- **Tests:** JVM test that parses both XML rule files from `app/src/main/res/xml` and asserts the DB, its `-wal`/`-shm` and the datastore path are included with the right domains; extend `DbBackupTest` for any new checkpoint helper. A JVM test cannot prove Android actually restores.
- **Phone:** `adb shell bmgr backupnow app.zen.browser` then uninstall/reinstall and restore (`bmgr restore`), or a device transfer. Needs a throw-away device state: a fresh install wipes data (STATE.md:28), so back up first.

### 4. Pin / unpin tab from the page menu. M / M. Next wave
- **User sees:** "Pin tab" in the page menu; pinned tabs stay at the top of the tray.
- **Why:** `MainViewModel.setPinned` (`MainViewModel.kt:711`) and pinned-first reordering exist and are unit-tested (`ReorderTabsTest`), but nothing outside the ViewModel calls `setPinned` (grep: no UI caller). So users cannot pin. Zen's pinned tabs and essentials map directly to this.
- **Checked by the Opus review:** the tray and strip never read `isPinned`, and `InactiveTabs.kt` has no pinned exemption (only playing tabs are exempt, `MainViewModel.kt:401`). So this is really M/M.
- **Files:** `ui/main/ZenChrome.kt` (menu item), `ui/main/MainActivity.kt` wiring, plus `TabTray.kt`/`TabStrip.kt` for the pinned marker and `InactiveTabs.kt` for the exemption (**both memory-wave locks**). **Overlaps idea 2 on `ZenChrome.kt`**, so schedule after Wave 2 and the memory wave.
- **Tests:** menu label/state helper; `ReorderTabsTest` already covers ordering. **Phone:** pin, restart, tray order.
- **Risk:** low once pinned tabs are exempt from inactive auto-close.

### 5. Launcher shortcuts: New tab, New private tab. M / S. Next wave
- **User sees:** long-press the app icon for "New tab" and "New private tab" (general knowledge: Chrome and Firefox ship these).
- **Files:** `app/src/main/AndroidManifest.xml`, new `res/xml/shortcuts.xml`, `MainActivity.kt` intent routing. Same files as idea 1, so build it right after idea 1 merges, or fold it into idea 1's PR if the owner accepts a larger diff.
- **Tests:** extend the idea-1 intent classifier with shortcut actions. **Phone:** icon long-press, private-tab passcode gate.
- **Risk:** private tab shortcut must respect the passcode (`PrivateTabs.kt`).

### 6. Save page as PDF. M / M. After the memory wave
- **User sees:** "Save as PDF" in the page menu, written through the Android file picker.
- **GeckoView:** `GeckoSession.saveAsPdf()` -> `GeckoResult<InputStream>` and `SessionPdfFileSaver` (added v162 per the CHANGELOG at https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/doc-files/CHANGELOG). Not used in the repo. Exact 162 signatures are unverified until compiled.
- **Files:** `ui/main/ZenChrome.kt` (menu), `ZenGeckoSession.kt` (**memory lock**), new SAF writer. Hold until memory work merges.
- **Tests:** file name sanitising helper; stream copy with a fake stream. **Phone:** large pages, cancel mid-save, out-of-space.
- **Risk:** large pages in memory (memory pressure); the pdf.js CPU-canvas workaround (`gecko/GeckoPrefs.kt:15-25`, BUG-014) is for viewing, not this.

### 7. Clear data on exit (opt-in). M / M
- **User sees:** a setting that clears chosen data (history, cookies, cache) when the last tab is closed or the app exits; DuckDuckGo's fire button is the nearest model (https://www.androidauthority.com/duckduckgo-vs-chrome-incognito-mode-3590389).
- **Files:** `ui/settings/SettingsViewModel.kt:277`, `SettingsActivity.kt:730`. Half scaffolded: `CLEAR_ON_EXIT` and `CLEAR_ON_EXIT_DATA` already exist (`prefs/PreferenceKeys.java:91-92`, aliased at `prefs/ZenPrefs.kt:164`) with no UI or logic; reuse them, not `TabAndLinkSettings.kt`. Android gives no reliable "app exit" callback, so trigger points need design.
- **Risk:** intentional data deletion; a bug here destroys user data. Default off, confirm on enabling. Not a first pick.

### 8. Default view for new tabs (UX audit L4). M / S-M
- **User sees:** choose what a new tab shows (empty search, recent tabs, bookmarks). Open since the audit (`orchestration/STATE.md:35`).
- **Files:** `ui/main/BrowserViewport.kt`, a new pref key; avoid `prefs/TabAndLinkSettings.kt` (memory lock). Needs a mock first per the owner's design-first rule, which is why it is not in the auto-build set.

### 9. Per-site desktop-site memory. M / M
- **User sees:** "Desktop site" stays on for a site after the first toggle (toggle exists: `ZenChrome.kt:565`; `session.settings.userAgentMode`, `ZenGeckoSession.kt:691-704`).
- **Why not top:** per-site storage and a reload hook inside `ZenGeckoSession.kt` (memory lock); GeckoView has no per-site zoom API (not found), so only the user-agent part is possible.

### 10. Hard reload (bypass cache) on long-press of reload. L / S
- `GeckoSession.reload(int flags)` exists in the javadoc; the repo only calls `reload()` (`ZenGeckoSession.kt:485,701`). The `LOAD_FLAGS_*` constant names were not confirmed. Lock conflict with `ZenGeckoSession.kt`. Useful for developers, low for most users.

### 11. Safe Browsing and bounce-tracking toggles. L / S
- `ContentBlocking.Settings.setSafeBrowsing(int)` and `setBounceTrackingProtectionMode(int)` exist per the javadoc; the repo sets only cookie, ETP and anti-tracking (`EngineSettings.kt:53-90`, **memory lock**). Defaults are unverified: GeckoView may already enable Safe Browsing, in which case nothing is gained. Check the default before building.

### 12. Bookmark folders and a bookmark star state. M / L
- Bookmarks are flat (`orchestration/DECISIONS.md:88`). Folders need a DB migration (current DB v4; `fallbackToDestructiveMigration` was removed on purpose), UI and import mapping. Data-loss risk if the migration is wrong. Needs a design pass. Not a QoL quick win.

## Recommended Wave 2 build: file disjointness

| Idea | Files written |
|---|---|
| 1 Share/Process text | `AndroidManifest.xml` (activity block), `ui/main/MainActivity.kt`, new `ui/main/IncomingIntent.kt`, new test |
| 2 Toolbar tab swipe | `ui/main/ZenChrome.kt`, `ui/main/MainViewModel.kt`, new `ui/main/TabSwipe.kt`, new test |
| 3 Backup fix | `backup/ZenBackupAgent.kt`, `backup/DbBackup.kt`, `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`, `AndroidManifest.xml` (one attribute), `DbBackupTest.kt` |

- **Not strictly disjoint: two shared files, both far-apart hunks.** `AndroidManifest.xml` (idea 1 edits the `MainActivity` intent-filter block ~60-76, idea 3 one `<application>` attribute ~38-41) and `ui/main/MainActivity.kt` (idea 1 `openFromIntent` ~254-275, idea 2 the `BrowserToolbar(` call ~645-660). Unavoidable: `fullBackupOnly` and intent filters are manifest edits, and `BrowserToolbar` gets its tab hooks from `MainActivity`. Recommended merge order: 3, then 1, then 2. The builds can still run in parallel; a textual merge should be clean.
- Search wave: none of the three edits `AddressInput.kt`, `AddressSuggestions.kt`, `AddressDisplay.kt`, `SelectionSearch.kt` or `SearchSelectionActionDelegate.kt`. Idea 1 only calls `classifyAddressInput`; idea 2 must keep its gesture on the toolbar container in `ZenChrome.kt`.
- Memory wave: none edits `ZenGeckoSession.kt`, `ZenGeckoView.kt`, `EngineSettings.kt`, `InactiveTabs.kt`, `ThumbnailStore.kt`, `TabTray.kt`, `TabDao.kt` or `TabAndLinkSettings.kt`. Idea 2 reads tab lists from the ViewModel only.
- `MainViewModel.kt` is edited by idea 2 at most (memory work may touch it for tab state; the memory lock list does not include it, but a rebase check is advised).
- Why these three beat the alternatives: ideas 4 to 11 each touch a locked file or need a design pass or are low impact. 1 is H/S; 2 and 3 are H/M (2 is the most-cited friction, 3 protects user data).

## Build briefs

### Brief 1: incoming share and process-text
- **Scope:** register `ACTION_SEND` (`text/plain`) and `ACTION_PROCESS_TEXT` (`text/plain`) on `MainActivity`; route in `openFromIntent` (`MainActivity.kt` ~254-275) through a new pure `incomingIntentTarget(...)` in `ui/main/IncomingIntent.kt`.
- **Behavior:** shared text containing an http(s) URL opens it in a new tab (first URL); any other text (including `javascript:`, `file:` and `moz-extension://` strings) opens a search in a new tab using the user's engine via `resolveAddressInput` (`AddressInput.kt:72`, read-only use); empty text is ignored; read `EXTRA_TEXT`/`EXTRA_PROCESS_TEXT`; also accept `ACTION_WEB_SEARCH`; wait for onboarding (`awaitDecision`) as `ACTION_VIEW` does.
- **Do not:** edit `AddressInput.kt` or any search-wave file; add a dependency; change `ACTION_VIEW` behavior.
- **Acceptance:** the sheet and the selection menu list Zen; a link shared from another app opens a new tab; `javascript:`, `file:` and `moz-extension://` text is only ever searched, never opened; `ACTION_VIEW` still works; cold and warm start both work.
- **Tests (JVM):** `IncomingIntentTest` table: URL only, text with URL, plain words, `javascript:alert(1)`, whitespace, multiple URLs, null text, VIEW passthrough. Run `.\orchestration\bin\verify-build.ps1 -Tasks ':app:testGeckoviewDebugUnitTest' -ExtraArgs '--tests','app.zen.browser.ui.main.IncomingIntentTest'`.
- **Owner phone check:** share from two apps, process-text from one app, cold and warm launch.

### Brief 2: toolbar tab swipe
- **Scope:** horizontal drag on the `BrowserToolbar` container (the `ZenChrome.kt:284` Row), only when the address field is not focused and the page is showing; left = next tab, right = previous (swap for RTL). A new `onSwipeTab(direction)` callback is wired in `MainActivity.kt` (~645-660).
- **Behavior:** pure `adjacentTab(orderedVisibleTabIds, currentId, direction)` in `ui/main/TabSwipe.kt`; the caller passes the current mode's tabs in tray order (normal and private are separate lists); no wrap at the ends; call `MainViewModel.selectTab`. Threshold about 48 dp; light haptic on switch. Always on in this first version. Decide how the drag coexists with horizontal scrolling of a long URL in the unfocused text field (see risk) and write the decision in the PR.
- **Do not:** touch `AddressDisplay.kt`, `TabTray.kt` or `ZenGeckoSession.kt`; change taps or long-press on the bar.
- **Acceptance:** swipe changes tab; tapping the bar still focuses the address; text cursor drag when focused is unchanged; hidden private tabs are never selected; single tab does nothing.
- **Tests (JVM):** `TabSwipeTest`: first/last tab, current missing, single tab, empty list, below-threshold drag, direction mapping.
- **Owner phone check:** feel and threshold, conflict with the hide-on-scroll toolbar, with the keyboard open, and with the tablet strip.

### Brief 3: Android backup fix (BUG-021)
- **Scope:** make Auto Backup / device transfer include `zen_browser.db` (with its WAL, see Approach), the DataStore preferences file (`files/datastore/zen_preferences.preferences_pb`, domain `file`) and `zen_identity.json`.
- **Approach (verify against the Android docs first):** set `android:fullBackupOnly="true"` on `<application>` so Auto Backup applies the XML rules (the key/value helpers are then ignored on API 23+) and delete the `FileBackupHelper` set from `ZenBackupAgent`. Rules: `zen_browser.db` with its `-wal` and `-shm` INCLUDED (or checkpoint in `onFullBackup` and keep them excluded), the datastore file as `<include domain="file" path="datastore/zen_preferences.preferences_pb"/>`, and `zen_identity.json`. Fix both rules files. Update BUG-021 with what was tried.
- **Decision for the owner before build:** saved passwords will not survive a restore because their AndroidKeyStore key is not backed up (`PasswordCipher.kt:16`). Default recommendation: a restore must not crash; undecryptable logins are skipped or deleted; say so in the release notes. Private-tab data excluded if stored.
- **Do not:** change the DB schema or version; touch `TabDao.kt` or `TabAndLinkSettings.kt`; change the manual export/restore receiver.
- **Acceptance:** rules files list the DB, WAL/SHM and the datastore path with the right domains; manual export/restore still passes its tests; opening the app on a restored DB with undecryptable logins does not crash.
- **Tests (JVM):** `BackupRulesTest` parses both XML files and asserts paths and domains; a `LoginRepository` test for an undecryptable login if `LoginRepositoryTest` does not already cover it.
- **Owner phone check:** `bmgr backupnow` and restore on a spare state; back up first.

## Rejected, with reasons

- **Workspaces, containers:** dropped on purpose (DECISIONS 2026-12-14); tab groups replaced them.
- **Split view, glance, mods, boosts:** "Not planned" (`MVP.md:45-47`). Split view has weak support on Android Gecko; boosts and mods are desktop CSS or JS injection.
- **Custom Tabs provider:** needs a bound service and a separate UI shell; low value until the app is widely the default browser. Large effort.
- **QR code scanner:** no GeckoView API found; would need a camera/ML dependency, which `AGENTS.md` rule 3 forbids without approval.
- **Force dark mode for web pages:** no GeckoView API found in the docs read (`forceDark` and `darkMode` not present); the dark site theme can be had through an AMO extension the app already installs.
- **Cookie-banner blocking setting:** `cookieBannerMode` not found in `ContentBlocking.Settings`; uBlock filter lists can cover it with no code.
- **Firefox Sync:** dropped for now (needs a Mozilla client ID).
- **Passkeys/WebAuthn:** not verified in any GeckoView doc read; likely hard.
- **Reading list, tab unloading UI:** tab unloading belongs to the memory work; a reading list is a small share of users.
- **Already shipped, removed from the list:** pull to refresh, reader mode, share page, find in page, translate, tab search, undo close, desktop-site toggle, downloads, per-site permissions.

## Could not verify

- No feature was run on a phone or emulator; "shipped" means code exists.
- GeckoView API existence in 162: the javadoc read is the mozilla-central version (newer). Verify by compiling against 162.0.20261204170453.
- The reload flag constants, `SessionPdfFileSaver` signature and the Safe Browsing default.
- Whether the tray renders pinned tabs distinctly; whether the Android backup agent really uses key/value mode on API 31+ (BUG-021 is inference).
- The web digest could not confirm most cells of the Android competitor feature matrix, and Reddit, Play Store and Mozilla Connect reviews were not read beyond snippets; competitor claims marked "(general knowledge)" are unsourced.
- The audit, `docs/ux-audit-2026-12-15/REPORT.md`, is from v0.1; Haiku's "no pull-to-refresh code" and "no share page" claims were wrong and are corrected above (checked with grep).
- Conflicting notes in the repo: bookmarks "not in v0.1" in `PRODUCT.md:24` and `MVP.md:46` versus working code and `README.md:13`; the empty-tab-after-download bug is fixed in DECISIONS but listed open in STATE.

## Review log

Opus review (subagent, read-only, 14 claims spot-checked, 12 ideas checked for prior shipping). Confirmed: manifest has no SEND/PROCESS_TEXT filter, pull to refresh and share page are shipped, `setPinned` has no UI caller, DB is v4, the `sharedpref` domain error and the missing `fullBackupOnly`, `selectTab` and `BrowserToolbar` locations. None of the 12 ideas was already shipped.

Wrong in the first draft, fixed above (each re-checked by the lead with grep):
- Blocker: "DbBackup already checkpoints the WAL" was false; brief 3 now includes `-wal`/`-shm` or checkpoints.
- Blocker: restored passwords are undecryptable (keystore key not backed up); brief 3 now carries a graceful-failure requirement and an owner decision. Idea 3 re-rated H/M.
- Ideas 1 and 2 shared `MainActivity.kt`, not disjoint; the disjointness section now says so and gives a merge order.
- Idea 2 gesture cost (the unfocused address bar is a scrolling text field) and tab-order definition added; `AddressDisplay.kt` has no composable, `classifyAddressInput` is at `AddressInput.kt:87`, the intent function is `openFromIntent`.
- Brief 1 contradiction (`javascript:` ignored vs searched) resolved: non-http(s) text is only searched.
- Idea 4 is M/M (pinned never rendered, no inactive exemption); clear-on-exit keys already exist; `ACTION_WEB_SEARCH` added as a free add-on.

Not checked by the reviewer: GeckoView API presence in the 162 jar, the audit and DECISIONS citations, and Android backup docs (from memory).
