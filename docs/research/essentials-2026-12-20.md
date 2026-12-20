# Essentials for Zen Android: research (2026-12-20)

Research only. No mock, no app code. Mods, Glance and Compact mode are out of scope (other sessions).
Branch `research-essentials`, base `77f29c1`. Gradle was not run (cannot run in Claude shells on this PC).

**Labels.** *Verified* = I read it in a primary source (Zen source code or release text via the GitHub API, official docs, the original author, a standards body, vendor docs); the URL is given. *Reported* = secondary source, community comment, a search snippet, or a primary page that was only seen through a summarising fetch tool. *Inference* = my reasoning, marked as such. *Not found* = searched, nothing. Quotes are under 15 words.
Repo claims cite `file:line` on this branch (HEAD `77f29c1`) and were read by a Haiku digest; line numbers were not all re-read by me.

---

## 0. Summary

- Desktop Zen's Essentials are **pinned tabs with one extra attribute** (`zen-essential`), shown in a compact grid above the other tabs, capped at 12 by default. They are **not** one global bucket: in the shipped config they are tied to the active workspace's container, so they are shared by workspaces that share a container. (Verified from source, section 1.)
- Zen Android has **one effective workspace** (PRODUCT.md:25: "Not shipped: workspaces/containers (tab groups instead)") and **no containers** (dropped 2026-12-14, `orchestration/DECISIONS.md:73`; the cookie policy is global, `gecko/EngineSettings.kt:57-60`, which only shows there is no per-workspace cookie setting). So the "shared vs per-workspace" question disappears: Essentials would be global by construction.
- Pinned tabs are already built (PR #19, pin-mock direction B): `Tab.isPinned`, pinned-first order, close protection. **Essentials can be a flag on a pinned tab** (2 new columns, migration 4 to 5, size M). Memory cost is nil beyond a normal tab: the existing session budget (2 live sessions on low-RAM phones, else 5, `MainViewModel.kt:408-411`) already suspends tabs.
- Recommended design: **an "Essentials" tile group that shows on the new-tab page (up to two rows) and as one row above the keyboard when the address field is focused and empty** (same data, same tile component; the focus row shows the first tiles and a visible "more" tile instead of a hidden scroll). Not a permanent row above the toolbar. See sections 4 and 5.

---

## 1. How desktop Zen's Essentials work

### 1.1 What the sources say

| # | Claim | Label | Source and quote |
|---|---|---|---|
| D1 | Essentials are tabs carrying a `zen-essential` attribute. Adding sets the attribute and pins the tab if it is not pinned yet (`gBrowser.pinTab`); removing unpins by default (`gBrowser.unpinTab` when `unpin` is true). So an Essential is a pinned tab plus a flag. | Verified (code) | `src/zen/tabs/ZenPinnedTabManager.mjs` `addToEssentials` (~628-636), `removeEssentials` (~662-726): https://github.com/zen-browser/desktop/blob/dev/src/zen/tabs/ZenPinnedTabManager.mjs |
| D2 | Essentials sit in their own container, laid out as a CSS grid: `repeat(auto-fit, minmax(max(23.7%, var(--min-essentials-width-wrap)), 1fr))`. | Verified | `src/zen/tabs/zen-tabs/vertical-tabs.css` ~1243-1260: https://github.com/zen-browser/desktop/blob/dev/src/zen/tabs/zen-tabs/vertical-tabs.css |
| D3 | The column count is tuned by JS from the child count: 6 or 9 items set `data-hack-type=1`; an even count under 8 sets `2`; exactly 5 sets `3`; otherwise unset. A test asserts "four essentials lay out two to a row" and a fifth re-grids to type 3. From the CSS: default `max(23.7%, ...)` gives 4 columns; type 1 (`max(30%, ...) auto`) gives 3; type 2 uses paired `23%` tracks (the test: four items lay out two to a row); type 3 (5 items, `max(25%, 48px)`) gives 4. Zero items also counts as even and under 8. | Verified (JS mapping, CSS, test name) | `src/zen/spaces/ZenSpaceManager.mjs` ~3216-3231; CSS `vertical-tabs.css:1252-1261`; `src/zen/tests/container_essentials/browser_essentials_grid_count.js` |
| D4 | Default maximum is **12**, pref `zen.tabs.essentials.max`, enforced in `canEssentialBeAdded` (`_numZenEssentialItems < maxEssentialTabs`). The context menu shows a "{ $num } / { $max }" badge. | Verified | `prefs/zen/zen.yaml` (`value: 12`); `ZenPinnedTabManager.mjs` ~1230; `locales/en-US/browser/browser/zen-general.ftl:18` |
| D5 | The pref itself arrived in release 1.16.4b (2025-10-08): "Added an about:config to limit the number of essentials". A 12 cap was already complained about in May 2025 ("Please restore the ability to create more than 12 Essentials"). | Verified (release); Reported (user thread) | https://github.com/zen-browser/desktop/releases/tag/1.16.4b ; https://github.com/zen-browser/desktop/discussions/8238 |
| D6 | **Add:** the tab context menu has an "Essentials" submenu (`tab-context-zen-move-to-essentials`); release 1.21.9b: "Fixed 'Add tab to essentials' context menu item being always disabled". **Drag:** release 1.18b added an "Essentials DnD Promo" card shown when dragging a tab to the top of the sidebar with no essentials (the strings "Add to Essentials" / "Keep your favorite tabs just a click away" at `zen-general.ftl:130-131` belong to that promo card, not to a menu item). | Verified | `zen-general.ftl:15-16,130-131`; https://github.com/zen-browser/desktop/releases/tag/1.21.9b ; https://github.com/zen-browser/desktop/releases/tag/1.18b |
| D7 | **Remove:** context item "Remove from Essentials"; `removeEssentials(tab, unpin = true)` defaults to also unpinning. | Verified | `zen-general.ftl:19-20`; `ZenPinnedTabManager.mjs` ~660, ~789-792 |
| D8 | **Reset and edit:** "Reset Essential Tab", "Edit Essential URL", and "Resetting the Essential returns it to this page." So an Essential has a stored home URL and a reset action. | Verified | `zen-general.ftl:11,25,38` |
| D9 | **Close behaviour** is a pref, `zen.pinned-tab-manager.close-shortcut-behavior` (default `"switch"`, `ZenPinnedTabManager.mjs:26`), with values seen in code: `close`, `reset`, `switch`, `reset-switch`, `unload-switch`, `reset-unload-switch`. The close shortcut on a pinned tab (and essentials) can reset, unload, or switch, not only close. Whether Essentials have a visible close button: *Not found* (one snippet from a Reddit thread says pinned tabs lose it; not fetched). | Verified (pref and values); close button Not found | `ZenPinnedTabManager.mjs:24-25,340-411` |
| D10 | **Unloading:** the pinned-tab code can explicitly unload tabs (`explicitUnloadTabs`), and its "all unloaded" check excludes Essentials. A general timer-based rule for Essentials: *Not found*. Docs list `zen.tab-unloader.excluded-urls` ("URLs exempt from being unloaded"). | Verified (explicit unload code, pref); keep-alive policy Not found | `ZenPinnedTabManager.mjs:405-411`; `content/docs/guides/about-config-flags.mdx` in https://github.com/zen-browser/docs |
| D11 | **Shared vs per workspace.** Pref `zen.workspaces.separate-essentials` ships `true` (`prefs/zen/workspaces.yaml:42-43`), code default `false` (`ZenSpaceManager.mjs:144-147`). When true, `canEssentialBeAdded` rejects a tab whose `usercontextid` differs from the active workspace's container, and the essentials section is looked up by the workspace's container (`getEssentialsSection(workspaceObject.containerTabId)`). When false, all essentials show everywhere. Release 1.14b (2025-06-29): "New user profiles now have container-specific essentials enabled by default." So: **Essentials are per container; workspaces that share a container share Essentials.** | Verified | files above; https://github.com/zen-browser/desktop/releases/tag/1.14b |
| D12 | **Pinned vs Essentials scope.** Community: pinned tabs are per workspace, Essentials span workspaces ("exactly the same as Essentials except only apply to the current workspace"). Dated before the container default (2025). | Reported | https://github.com/zen-browser/desktop/discussions/8389 ; https://github.com/zen-browser/desktop/discussions/6274 |
| D13 | **Order and shortcuts:** docs say "Essentials first, then pinned tabs, and lastly, regular tabs" for Ctrl+Tab wrap-around order (`shortcuts.mdx:73`); tab-number shortcuts count Essentials too (lines 74-75). Pref `zen.tabs.ctrl-tab.ignore-essential-tabs` (default false) lets Ctrl-Tab skip them. | Verified | `content/docs/user-manual/shortcuts.mdx:73-75`; `prefs/zen/zen.yaml:50-51` |
| D14 | **Theme prefs:** `zen.theme.essentials-favicon-bg` (true), `zen.theme.essentials-unread-dot` (default `"@IS_TWILIGHT@"`, a build-time switch). | Verified | `prefs/zen/theme.yaml:17-21` |
| D15 | **Split views can be added to Essentials** (1.27b). The GitHub release is dated 2026-12-18; the website says Dec 16. | Verified (GitHub release) | https://github.com/zen-browser/desktop/releases/tag/1.27b |
| D16 | **There is no Essentials page in the user docs.** `docs.zen-browser.app/user-manual/essentials` and `/user-manual/pinned-tabs` both returned 404; Essentials appear only inside other pages (shortcuts, window-sync, glance, config flags). No official design rationale found. | Verified (404s); rationale Not found | https://docs.zen-browser.app/user-manual/essentials |

### 1.2 History (from GitHub releases unless noted)

First introduction: *Not found*. Earliest release body that mentions them is 1.11.2b (2025-04-11), already as an existing feature. **Inference:** they predate it. Later: 1.11.4b (2025-04-18) "workspaces temporarily inheriting essential tabs" fix; 1.12b (2025-05-03) "fully containerized essentials" (opt-in), an Essentials layout revamp and locally bundled favicons; 1.14b (2025-06-29) container-specific default; 1.16.4b (2025-10-08) max pref; 1.18b (2026-01-23) DnD promo; 1.18.2b (2026-01-28) "essentials would disappear intermittently" fix; 1.21.10b (2026-07-30) "reordering not working at maximum capacity" fix; 1.25b (2026-11-29) and 1.27b (2026-12-18). (1.22.2b's GitHub body has no Essentials line, so the earlier "reset pinned tab" note is dropped.) https://github.com/zen-browser/desktop/releases

### 1.3 Known issues and requests (titles from GitHub; all Reported unless noted)

- #14628 "Add to Essentials" impossible in container-less workspaces when separate-essentials is on (2026-07; closed) https://github.com/zen-browser/desktop/issues/14628
- #8238 12-essentials limit complaint (2025-05) https://github.com/zen-browser/desktop/discussions/8238
- #2815 Container-specific Essentials (2024-11) https://github.com/zen-browser/desktop/discussions/2815
- #8984 Truly container-specific essentials (2025-06) https://github.com/zen-browser/desktop/discussions/8984
- #6274 Display pins like essentials OR workspace-specific essentials (2025-03) https://github.com/zen-browser/desktop/discussions/6274
- #8389 Essentials different for every space (2025-05) https://github.com/zen-browser/desktop/discussions/8389
- Pattern (Inference): users repeatedly ask for *workspace-specific* Essentials, which is the same thing as the container-scoped default; the confusion is over what "shared" means. Mobile avoids this by having no containers.

### 1.4 Not verified

Tile pixel size and exact column count per item count; whether Essentials show a close button; the full unload policy; official rationale; reviews from The Verge, XDA or 9to5 (searched, none covering Essentials). The first-introduction version.

---

## 2. Mobile and other analogues

Almost everything on phones is a **shortcut tile** (a link or bookmark), not a live tab. Pinned *tabs* exist in Chrome for Android (2025-26) and Arc Search; whether either keeps them loaded: Not found.

| Product | What it is | Add / remove / reorder | Label and source |
|---|---|---|---|
| Chrome Android | Shortcut tiles under the new-tab search box. The help page covers desktop only. Pinned tabs now exist on Android: "A pinned tab appears at the top of the tab list." | Desktop steps: Edit shortcut, Remove. Android reorder: Not found | Verified (desktop page) https://support.google.com/chrome/answer/11032183 ; Verified (press) https://9to5google.com/2025/12/02/google-chrome-pinned-tabs-android/ ; version/date Reported https://www.androidauthority.com/google-chrome-android-pinned-tabs-3640703 |
| Firefox Android | Homepage shortcuts ("Top sites"). Add from the page menu, remove by long-press. Older article says six pinned sites. | No drag reorder reported: users "remove them and add them in the order" wanted | Reported (snippets; the Mozilla pages failed to fetch) https://support.mozilla.org/en-US/kb/customize-firefox-home-screen ; https://support.mozilla.org/de/questions/1270637 |
| Samsung Internet | "Quick access" homepage option; "Tap the Settings icon to edit shortcuts". Preloaded links not removable on some carrier builds. | Count not stated | Verified (edit sentence) https://www.samsung.com/us/support/answer/ANS10012956/ ; Reported https://forums.androidcentral.com/threads/remove-preset-bookmarks-in-internet.985907 |
| Arc Search (iOS) | A pinned tab for the current page, synced to the Mac sidebar via Arc Sync; favorites shown "immediately above the keyboard". Reviewer dislikes: "you cannot rename your favorites or sort them into folders." | Count not found; Arc's help page returned 403 | Verified: pinned-tab sync from TidBITS https://tidbits.com/2024/04/29/arc-search-iphone-app-now-syncs-arc-sidebar-tabs/ ; the two quotes from MacStories https://www.macstories.net/reviews/arc-search-for-iphone/ |
| Vivaldi Android | Speed Dial = bookmarks in a start-page grid. Add button at the end of the list; long-press to remove; drag and drop when sorting is Manual; a folder by dropping one onto another; four layouts (Large, Medium, Small, Speed Dial list). | No limit stated | Verified https://help.vivaldi.com/article/android-speed-dials/ |
| iOS Safari | Favorites on the Start Page; "Add to Favorites" from the share sheet; edit to rearrange | Steps not fully fetched | Reported (snippet) https://support.apple.com/guide/iphone/bookmark-favorite-webpages-iph42ab2f3a7/ios |
| Brave Android | Favorites tiles on the new-tab page; "Tap the Add new button". Long-running user request for bookmarks on the new-tab page. | Remove/reorder not on the page | Verified https://brave.com/whats-new/android-pin-website-favorites/ ; Reported https://community.brave.app/t/i-feel-like-this-has-been-requested-by-many-people-for-years-without-attention/598044 |
| Opera Android | Speed Dial with promoted tiles; a user asked how to disable them: "Opera for Android doesn't have such option." | n/a | Verified (forum post as fetched) https://forums.opera.com/post/167693 |
| Android home-screen shortcuts / PWAs | Launchers show "up to four shortcuts at a time" (app shortcuts, a weak analogue); an installed PWA "has a separate window", i.e. a live page, not a tile | n/a | Verified https://developer.android.com/develop/ui/compose/system/shortcuts/llms.txt ; https://web.dev/learn/pwa/installation |

**What users like and dislike (cited above):** manual drag order and folders (Vivaldi); favorites right above the keyboard (Arc Search); no reorder, no rename, no folders (Firefox, Arc Search); unremovable or promoted tiles (Samsung, Opera, Chrome refills a removed slot with suggestions: Reported snippet https://www.androidheadlines.com/?p=870846). **Inference:** a phone Essentials row should be fully user-owned (no suggestions), reorderable, renameable, removable. No Reddit thread was found for any product.

Not verified: any Apple tab-group or bottom-bar claim, Samsung count and version, Firefox current limit.

---

## 3. How it fits this app

### 3.1 What exists (HEAD `77f29c1`)

- **Pinned tabs (shipped):** `Tab.isPinned` (`model/Tab.kt:24`). Logic in `MainViewModel.kt`: `setPinned` 807-835 (pinning removes the tab from its group, 823), pinned-first `tabs` flow 169-170, `closeTabs` keeps pinned 673-680, `closeAllTabs` 629-630. Helpers and tests: `ui/main/PinnedTabs.kt`, `PinnedTabsTest.kt`. Inactive auto-close exempts pinned (`InactiveTabs.kt:14`). Tray: `TabTray.kt` (pinned count 236, unpin button 1139-1150, selection-bar Unpin 516-543, TalkBack custom actions 988-1006). Strip (tablet, 600dp+): pinned tab 120dp, `TabStrip.kt:64-77`. Pin entry: page menu row, `ZenChrome.kt:627-631`. Pin is hidden in private tabs and on a blank tab (pin SPEC line 10).
- **Pin SPEC** (`origin/qol-pin-mock:docs/design/pin-mock/SPEC.md`): direction B = pinned cards stay first in the tab grid, trailing 48dp filled pin button unpins, no section labels; the author recommended B (SPEC 88-91), the owner shipped B (per task brief). Its own weakness: B degrades at about 8 pins (SPEC line 46).
- **A pinned tab has no stored "home URL".** `Tab` has only `url` (the current page). A reset-to-original action therefore needs a new column. (Verified from `Tab.kt:15-38`.)
- **Workspaces:** `Workspace` entity (`model/Tab.kt:55-56`) and `WorkspaceDao` (`TabDao.kt:168-199`) exist, but there is one workspace, id `"default"`, seeded "Personal" (`MainViewModel.kt:129,450-453`); `convertWorkspacesToGroups()` (943-961) turns extras into tab groups. Decision: dropped on purpose (docs/qol-research-2026-12-19.md:38; `orchestration/DECISIONS.md:73`; PRODUCT.md:25). **No containers, no per-workspace cookie isolation** (`EngineSettings.kt:57-60` is the global cookie mapping; the word "Container" still appears in the permission UI, `SettingsActivity.kt:723`, as a permission `contextId` label, not a feature).
- **New-tab page:** `NewTabPage` in `ui/main/BrowserViewport.kt:187-200`: ring mark plus recent tabs; "no feeds, no suggestions from the network"; private variant shows nothing. URL is `about:blank` (`MainViewModel.kt:128`).
- **Bookmarks are flat:** `Bookmark` has url (PK), title, createdAt (`model/Bookmark.kt:11-16`); no folders. Folders would need a migration (qol-research:123).
- **Toolbar:** at the bottom by default, with a top option (`ZenChrome.kt:186,197`); page menu is a `ModalBottomSheet` (`ZenChrome.kt:601`).
- **Sessions and memory:** one `GeckoSession` per tab in an access-ordered LRU map; budget `maxLiveSessions` = 2 on low RAM else 5 (`MainViewModel.kt:403-411`); `trimSessions()` suspends the least recent and saves state (1198-1210); `onTrimMemory()` suspends all but the current, playing and private-keeper sessions (~1215-1225). `Tab.isDiscarded` exists but has no caller (`TabDao.kt:90-91`).
- **Private tabs** live only in memory (`_privateTabs`, `MainViewModel.kt:174-175,560-573,738`); never in Room.
- **Room:** version 4, `exportSchema = true`, manual `Migration` objects (`ZenDatabase.kt:46-47,73,80-110`), schemas `app/schemas/app.zen.browser.db.ZenDatabase/1.json`..`4.json`. A pin feature needed no migration because `isPinned` has been there since v1.
- **Backup:** `ZenBackupAgent` stages a copy of the whole DB, then `sanitiseDatabase` deletes `logins` and vacuums (`backup/DbBackup.kt:123-169`). A new column or table is backed up automatically; nothing to add unless it holds a secret.
- **Stale lines found in repo docs (fix separately):** `docs/qol-research-2026-12-19.md:84-85` says nothing outside the ViewModel calls `setPinned`; it is now called directly from `MainActivity.kt:621,663,741`, and the UI reaches it through callbacks (`ZenChrome.kt:627`, `TabTray.kt:272`). The pin SPEC (line 24) says the pin strings are orphaned and (line 53) that `setPinned` has no UI caller; `ZenChrome.kt:628` uses the strings.

### 3.2 Three ways to model it

| Model | Shape | Migration | Pros | Cons |
|---|---|---|---|---|
| **M1. Flag on pinned tab** (recommended) | `Tab.isEssential` (+ `Tab.homeUrl`). An Essential is a pinned tab with a flag, exactly as desktop (D1). | 4 to 5: two `ALTER TABLE tabs ADD COLUMN` (a boolean default 0, a nullable text) plus `5.json` and a migration test, following `MIGRATION_3_4` and `BookmarkMigrationTest.kt`. | Reuses pinned-first order, close protection, inactive exemption, session LRU, restore. Tap resumes the live or suspended tab, keeping scroll and history. Reset = load `homeUrl`. Backup free. | The tab count and the tray include them unless filtered (decision 4). An Essential that navigated away shows the wrong site until reset, and a tap switches to a tab instead of "opening a site"; phone users know tiles, not tabs (section 2). It adds to an already heavy tray (PRODUCT.md:19: 20-40 tabs). Counter: the tile always shows the home site's favicon and Reset is one long-press. |
| M2. New `essentials` table | Launcher rows: url, title, favicon, sortOrder. Tap opens or focuses a tab. | 4 to 5: `CREATE TABLE`. | No tab-count or tray interaction. Smallest memory. Matches the phone norm (shortcut tiles, section 2). | Not a tab: no resume, no reset; two concepts next to Pinned. Duplicates tabs ("open one tab per essential?"). |
| M3. Bookmark-backed | Add `isEssential`, `sortOrder` to `bookmarks` | 4 to 5: two columns | One list of saved sites; later bookmark folders compose. | Bookmarks are flat today; a url-primary-key row cannot hold two Essentials for one URL (rare). No live state. |

**Inference on value:** on this app, cookies and logins are global, so the "state" an Essential preserves on desktop is mostly scroll position and history. The main value on a phone is **one tap to a favorite site from anywhere**. M1 gives that and also resume and reset for little extra. M2 is the cheap fallback if the owner wants no tab semantics at all.

### 3.3 Cost

- **Memory:** M1 adds no live sessions. Tiles render from the DB (favicon URL, title); only tapping an Essential creates or resumes a session, under the existing budget. Desktop's own keep-alive rule is Not found, so there is nothing to match. (Inference: "keep Essentials alive" would fight the 2-5 session budget and is not recommended.)
- **Private tabs:** Essentials are not tabs in private mode. Long-press menu offers "Open in private tab" (new in-memory private tab, no DB write). (Inference; no source needed.)
- **Backup/restore:** nothing extra for M1 or M2 (see backup above). A restored DB from schema 4 into a v5 app needs the migration to run (existing restore path: `restorePendingOnStart`, `DbBackup.kt:208-216`).
- **Size: M.** Estimate (Inference): 400-600 lines, 1 migration, tests.
- **Files touched (M1):** `model/Tab.kt`, `db/ZenDatabase.kt` (+MIGRATION_4_5), `app/schemas/.../5.json`, `db/TabDao.kt`, `ui/main/MainViewModel.kt` (setEssential, reset, filtering), `ui/main/PinnedTabs.kt` + `PinnedTabsTest.kt`, `ui/main/BrowserViewport.kt` (NewTabPage), `ui/main/ZenChrome.kt` (page-menu row, address-focus row), `ui/main/TabTray.kt` (badge, selection action, TalkBack actions), `res/values/strings.xml`, a migration test, and `docs/WORKFLOW.md` Versions if the schema version is listed there. `TabStrip.kt` is optional (tablet).
- **Risk:** when the address field is focused the toolbar already shows a surface with the address hint and live suggestion rows (`ZenChrome.kt:314-323`). The Essentials row must share that space with suggestions (for example: show it only while the field is empty, hide it once the user types). It also interacts with IME insets and the top/bottom toolbar position; needs a prototype, not a guess.

---

## 4. Mobile UX principles and three candidate designs

### 4.1 Principles (with sources)

1. **Thumb reach.** Hoober (UXmatters, 2013): one-handed use 49%, cradled 36%, two-handed 15%; portrait 90%; when one-handed, the right thumb is on the screen 67% of the time. Verified: http://www.uxmatters.com/mt/archives/2013/02/how-do-users-really-hold-mobile-devices.php. His later piece says "Tapping targets at the edges of a screen is problematic" and that "the top and bottom edges are much worse than the sides". Verified: http://www.uxmatters.com/mt/archives/2013/11/design-for-fingers-and-thumbs-instead-of-touch.php (the URL is 2013, not 2017 as the brief assumed). **Consequence for the owner's "lower third" rule:** keep primary actions in the lower third, but **not flush against the bottom edge**; a band just above the toolbar or above the keyboard is better than a row on the very edge. Inference from Hoober; the lower-third rule itself is the owner's brief for this task (it is not written in PRODUCT.md or DESIGN.md; PRODUCT.md:19 only says "One-handed phone use").
2. **Fitts's law.** NN/g: "The larger the target, the shorter the movement time to it." and closer is faster; on touchscreens edge targets take longer. Verified: https://www.nngroup.com/articles/fitts-law/. Fitts's 1954 paper not read.
3. **Target size.** Android: "at least 48dpx48dp" (https://developer.android.com/guide/topics/ui/accessibility/apps). WCAG 2.2 SC 2.5.8 AA: 24 by 24 CSS px; SC 2.5.5 AAA: 44 by 44 CSS px (https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html, https://www.w3.org/WAI/WCAG22/Understanding/target-size-enhanced.html). Hoober (2013-11 article above): spacing of "10–12 mm" between elements in the edge zones; "Placing more than four menu items on an iPhone is starting to push it". All Verified. Apple's 44pt: not verified. Repo rule: PRODUCT.md:44 (48dp, TalkBack labels, 200% font scale).
4. **Drag needs an alternative.** WCAG 2.2 SC 2.5.7 (AA): functionality "can be achieved by a single pointer without dragging"; accepted alternatives include select then use an arrow button or menu. Verified: https://www.w3.org/WAI/WCAG22/Understanding/dragging-movements.html. The tray already exposes TalkBack custom actions (`TabTray.kt:988-1006`); reuse that for "Move earlier / later".
5. **Hidden controls are found less.** NN/g (desktop-weighted): "Discoverability is cut almost in half by hiding a website's main navigation." and hidden navigation is "more likely to reduce content discoverability on desktop than on mobile". Verified: https://www.nngroup.com/articles/hamburger-menus/. Repo rules: PRODUCT.md:39 "Nothing hidden"; DESIGN.md:205 "Don't add gestures that are the only way to reach a feature."
6. **Bottom bars are an established phone choice.** Apple moved Safari's bar to the bottom in iOS 15 for one-hand reach and added a toggle to move it back (Reported: https://9to5mac.com/2021/08/23/how-safari-in-ios-15-works/ , https://techcrunch.com/2021/08/18/apple-walks-back-controversial-safari-changes-with-ios-15-beta-6-update/ ; snippets). Firefox and Chrome Android rationale: Not found.
7. **Memory.** Per-tab GeckoView memory: Not found. Mozilla bug 1583281 snippet says the app, not GeckoView, decides what to close on memory pressure (Reported). Chrome blog on Android tab discarding: Reported, not fetched.

Not verified: Material 3 bottom sheet, bottom app bar and touch-target pages (returned 404 or title only); Apple HIG body text; any Android one-handed guidance.

### 4.2 Candidates

Common data: the Essentials list (M1), at most N tiles (proposal N = 8, see 6). Common tile: 48dp minimum hit area with a 56dp visual, site favicon (or first letter on a tinted disc if none), name only in the long-press menu and for TalkBack. Everything below is words and ASCII only.

**Design 1: Permanent row above the toolbar** (closest to desktop's always-visible grid)

```
+---------------------------------+
|                                 |
|          page content           |
|                                 |
+---------------------------------+
|  (G)  (M)  (Y)  (W)  (+)        |   <- 56dp row, always shown
+---------------------------------+
| <  [ address field        ] 3 : |   <- toolbar (bottom)
+---------------------------------+
```

Always one tap. Costs about 56dp of page height on every page, against "page is the hero" (PRODUCT.md:38), and against DESIGN.md:203 ("bars bolted to the screen edge"). Row is flush above the toolbar, so it is in the lower third but near the edge. Needs a hide-on-scroll rule, which interacts with Compact mode (other session). Discoverable by being always there.

**Design 2: Quick row on the new-tab page and above the keyboard (address focus)** (recommended)

```
New-tab page                          Address field focused
+---------------------------------+   +---------------------------------+
|          ( ring mark )          |   |  page (dimmed)                  |
|                                 |   |                                 |
|  Essentials                     |   |                                 |
|  (G)  (M)  (Y)  (W)             |   +---------------------------------+
|  (D)  (N)  (+)                  |   |  (G)  (M)  (Y)  (W)  (more)      |  <- above keyboard
|                                 |   +---------------------------------+
|  Recent                         |   | [ type or paste address ]    x  |
|  [ tab ] [ tab ] [ tab ]        |   +---------------------------------+
+---------------------------------+   |          keyboard               |
| <  [ address field        ] 3 : |   +---------------------------------+
+---------------------------------+
```

Reach: the NTP grid sits mid-screen (Hoober, in a 2017 reader-comment reply on the 2013 article, Reported: "People touch the center of the screen."), and the focus row sits just above the keyboard, bottom half regardless of toolbar position (Arc Search shows favorites "immediately above the keyboard"). Always available on any page after one tap on the address field, which is already the "go somewhere" gesture. No permanent chrome. Weakness: two taps from a page (field, then tile), and not literally "always visible". The `+` tile and an Edit action in a long-press menu are the non-gesture path to add, remove and reorder.

**Design 3: Tray dock plus new-tab page**

```
Tab tray
+---------------------------------+
|  Tabs                      [+]  |
|  [pin tab ][pin tab ][tab    ]  |
|  [ tab    ][ tab    ][ tab   ]  |
|                                 |
|  ...scrolls...                  |
+---------------------------------+
|  Essentials (G) (M) (Y) (W)     |   <- fixed dock, lower third
+---------------------------------+
|  Close all      Private    Done |
+---------------------------------+
```

Lives in the place where people already manage tabs; no new chrome on the page. Reuses the TrayBottomBar zone (`TabTray.kt:553-607`). Weakness: reaching it costs a tab-button tap, then a tile tap; the tray is a mode switch, so it feels like "switching tabs" rather than "launching a site". Shares code with Design 2's NTP half.

### 4.3 Comparison

| | 1. Row above toolbar | 2. NTP + address-focus row | 3. Tray dock + NTP |
|---|---|---|---|
| Taps from a page | 1 | 2 | 2 |
| Always visible | yes | no | no |
| Thumb zone | lower third, near edge | NTP centre; focus row above keyboard | lower third |
| Page height cost | about 56dp always | 0 | 0 |
| Discoverability | high | medium (empty state with a `+` tile and a first-run hint) | lower (hidden inside the tray) |
| Fits "Nothing hidden" (PRODUCT.md:39) | yes | mostly (visible on NTP, explicit on focus; overflow shown by a "more" tile, not a hidden scroll) | weaker |
| Build cost | M, plus scroll-hide rules | M, IME inset work | S-M |
| Collides with other v1 work | Compact mode | no | no |
| Reorder / manage | edit mode on the row | long-press and Edit on both surfaces | edit mode in tray |

### 4.4 Coexisting with Pinned tabs without confusing people

Rule (all designs): a **ladder** with three levels.
- **Tab**: swipes away, closes.
- **Pinned**: stays in the tray, first in order, cannot be swiped or closed by accident (as shipped).
- **Essential**: a pinned tab that is also a one-tap site tile and has a home URL it can reset to. In the tray it keeps its pinned card with a small star mark; it is not shown twice as two different things.

Menu wording: page menu shows **Pin tab** (as shipped) and, when pinned, **Add to Essentials**; the long-press menu on a tile shows **Reset to home page**, **Move earlier / later**, **Open in private tab**, **Remove from Essentials**. Desktop's `removeEssentials` also unpins by default (D7); for phones I propose the tab stays pinned (Inference: losing close protection by accident is worse than one extra tap). Unpinning an Essential removes the flag as well. Never a separate "Essentials" screen the user must understand.

---

## 5. Recommendation

**Build Design 2 on model M1.** Reasons: it is the only candidate that costs no page height and no new chrome, works with the owner's thumb rule (NTP centre and above-keyboard band, both reachable one-handed), does not collide with Compact mode, and uses the same tile row on two surfaces. The cost is that it is not "always visible"; accept that on a phone (most analogues in section 2 put favorites on the start page, Arc Search puts them above the keyboard; Chrome Android's pinned tabs sit at the top of the tab list). Keep Design 1 as the fallback if the owner insists on always-visible.

Defaults proposed (Inference, to be confirmed in the mock): cap 8 (two rows of four at 360dp width gives 76dp tiles, comfortably above 48dp; desktop's default is 12, D4); no suggestions or auto-fill; hide the Essentials row in private tabs; Essentials ride along in the automatic DB backup (`DbBackup.stageSanitised`), no change.

### Open decisions for the owner

1. Always-visible row (Design 1) or the NTP + address-focus row (Design 2)? 
2. Are Essentials tabs that resume (M1), or plain shortcut tiles (M2)? 
3. Cap: 8, 12 (desktop), or none?
4. Do Essentials count in the toolbar tab counter and appear in the tray (star badge), or leave the tray entirely?
5. Should Essentials differ from pinned tabs on "Delete browsing data"? Current behaviour: pinned tabs survive Close all, but Delete browsing data closes them (`deleteAllNormalTabs` does not skip pinned, `MainViewModel.kt:633-640`; comment at `:674`: "Deleting browsing data is the one path that closes them"). Pin SPEC line 17 had left this open; the code settled it. Decide whether an Essential should be removed too (its URL is data) or kept.
6. Tablet strip (600dp+): show Essentials as icon-only tabs at the start of the strip, or not at all?
7. Name: "Essentials" is Zen's word; keep it, or use plain "Favorites" for phone users who have never used desktop Zen?

### What to mock next (after owner OK)

Design 2 only, plus a rejected-alternatives note for 1 and 3. States: empty (with `+` tile), 4 tiles, 8 tiles (cap), long-press menu, edit/reorder with the non-drag alternative, address-focus row with the keyboard up, private tab, 200% font scale, TalkBack order, top-toolbar position, tablet strip. Then a Gemini audit of the mock, then build (CLAUDE.md "Gates").

---

## 6. Unverified or open (collected)

Zen: tile pixel size and columns per count; close button on Essentials; full unload and keep-alive policy; design rationale; first-introduction version. (PR #14631 is merged, but it fixes #14616 "add to essentials being disabled", not #14628, which is closed.) Release-note entries were re-checked against the GitHub release bodies by the Opus reviewer; the Zen-side claims were not re-checked a third time.
Mobile: Chrome Android shortcut steps (help page is desktop-only), Firefox current help page, Apple Favorites steps and tab groups, Samsung count, Arc help page (403), whether any phone browser keeps favorite pages loaded, any Reddit thread.
UX: Apple HIG 44pt, Material 3 bottom-sheet and bottom-app-bar pages, Android one-handed guidance, Compose `customActions` API name (the tray already uses custom actions at `TabTray.kt:988-1006`), per-tab GeckoView memory.
App: nothing was built or run on a device. Line numbers from the repo digest were not all re-read. IME and toolbar-position behaviour of the address-focus row is untested.
