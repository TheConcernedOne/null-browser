# Zen for Android: UX audit (2026-12-15, v0.1 release build)

**Verdict: Fail.** Two critical web-compat breaks, five high-impact gaps.

- **Persona** (from `PRODUCT.md`): the developer, using it as a one-handed daily driver on a 360dp Xiaomi in dark theme, with 20–40 tabs. Real sites, logins, shopping, forms.
- **Method:** I read the UI code (`ui/main/*`, `ui/settings/SettingsActivity.kt`, `gecko/ZenGeckoSession.kt`) and then ran a live walkthrough on the phone over adb, using test pages on the-internet.herokuapp.com. The screenshots are in this folder.
- **Adapted:** this skill was written for web apps. The axe-core, LCP/CLS and multi-viewport gates do not apply to a native Android app and were not run.
- **Not tested:** TalkBack, light theme, landscape, tablet strip, file upload, HTTP login.

## Top 5 (impact × ease)
1. **C1+C2 Add a `PromptDelegate`.** One delegate fixes dropdowns, alert/confirm/prompt, file upload, HTTP login, date and colour pickers, and leave-page prompts. Without it, ordinary sites are broken.
2. **H1 Long-press link/image menu.** "Open in new tab" is how a 30-tab user makes tabs.
3. **H2 Address bar suggestions** from history and open tabs. The data is already in Room.
4. **H4 Find in page.** `session.finder` is there; it only needs a bar.
5. **H3 Permission prompts.** At minimum, say when something was blocked.

---

## Critical: broken web basics
`ZenGeckoSession` sets the content-blocking and permission delegates but **no `promptDelegate`** (`gecko/ZenGeckoSession.kt:280-298`). GeckoView has no default, so every page prompt is dropped.

| ID | Observed on phone | Evidence |
|---|---|---|
| C1 | Tapping a `<select>` focuses it (green ring) but no option list opens. Every country, size or date-of-birth dropdown is unusable. | `04-dropdown.png` → `05-select-tap.png` |
| C2 | "Click for JS Confirm" shows no dialog. The page reports **"You clicked: Cancel"**, so delete confirmations, checkout confirmations and "leave page?" prompts are silently cancelled. | `07-alerts.png` → `08-confirm.png` |

The same root cause also covers file upload, HTTP auth logins, `<input type=date/time/color>` and re-POST confirmation. This is inferred from the missing delegate and was not tapped through.

**Patch:** implement `GeckoSession.PromptDelegate` in a new `gecko/Prompts.kt`. It should expose a `StateFlow<PendingPrompt?>` that `BrowserScreen` renders as Material dialogs. Map each prompt to a dialog:
- `onChoicePrompt`: radio or checkbox list in a bottom sheet
- `onAlertPrompt`, `onButtonPrompt`, `onTextPrompt`: dialogs
- `onAuthPrompt`: username and password dialog
- `onFilePrompt`: `ActivityResultContracts.GetContent` / `OpenMultipleDocuments`
- `onDateTimePrompt`: Material date and time pickers
- `onColorPrompt`: a simple palette
- `onBeforeUnloadPrompt` and `onRepostConfirmPrompt`: Leave/Stay dialogs

## High
| ID | Finding | Evidence | Patch |
|---|---|---|---|
| H1 | A long-press on a link does nothing (only the underline darkens). There is no Open in new tab, Open in private tab, Copy link, Share link, Save image or Download link. | `09-longpress.png`; no `onContextMenu` anywhere in the code | Add `ContentDelegate.onContextMenu`, shown as a bottom sheet with the link URL as its title. New tabs should open in the background with a snackbar "Opened in new tab · Switch". |
| H2 | Typing in the address bar offers only "Go to …". There are no history matches, no "Switch to tab", and no search suggestions. The history you record is never offered back to you. | `06-typing.png`; `ZenChrome.kt:197-205` | Add a suggestion list above the bar (bottom toolbar) from `HistoryDao` (prefix match on host and title, ranked by visit count) and from open tabs. Add inline host autocomplete. Network search suggestions should be off by default and opt-in. |
| H3 | Location, camera, mic and notification requests are refused with no sign on the page (`ZenGeckoSession.kt:287-297`). Maps, video calls and QR scanners just fail. Settings > Permissions admits this, but nobody reads it at the moment it matters. | code | First step: a snackbar "Blocked location for maps.google.com · Allow once". Later: a real per-site prompt and a list in Site information. |
| H4 | There is no find in page. | menu `12-menu.png` | Menu > "Find in page" opens a bar in the toolbar slot (field, n/m, up/down, close) driving `session.finder`. |
| H5 | There is no way to keep a page except leaving its tab open. No bookmarks and no Add to home screen. With 20–40 tabs, tabs end up doing the job of bookmarks. | — | Smallest step: Menu > "Add to home screen" (ShortcutManagerCompat pinned shortcut). Bookmarks are a v0.2 feature: a star in the pill, plus a list in the History screen as a second tab. |

## Medium
| ID | Finding | Evidence | Patch |
|---|---|---|---|
| M1 | On launch the new-tab page shows the tab counter as **0**. It also has **two identical search fields** stacked (the card's box only focuses the bottom bar), and one launch came up with the bar focused but no keyboard, which hid the tabs button and menu. | `01-launch.png`, `02-after-back.png` | Count the new-tab page as a tab, or show "+" in the ring. Remove the card's search box (keep the rings and Recent tabs). On a new tab, show the keyboard when focusing (`keyboard?.show()` after `requestFocus`), or don't auto-focus. |
| M2 | Load feedback is weak. On a cold load the card stayed blank for over 6 s with only a small arc on the tab ring. | `03-dropdown.png` | Add a 2dp progress line on the card's toolbar-side edge while `isLoading`, and keep the ring arc. |
| M3 | The overflow menu is a tall dropdown that grows up from the bottom bar to mid-screen. Reload and Site information repeat buttons that are already in the pill. Find in page, Downloads, Add to home screen and Translate are missing. | `12-menu.png` | Make it a bottom sheet: an icon row (Forward, Reload, Share, Find), then New tab, New private tab, History, Downloads, Desktop site, Add to home screen, Settings. Drop the duplicates. |
| M4 | In the tab manager the Tabs/Private switch sits at the very top, out of thumb reach, with the "1 tab" heading below it, so the hierarchy reads upside down. There is no search across 20–40 tabs. | `11-tray.png` | Put the "N tabs" title first and move the switch into the bottom row between ⋮ and +. Add a search icon that filters by title and host. |
| M5 | The chrome never yields. The toolbar and card insets take about 110dp on a 360dp phone, there is no hide-on-scroll and no pull-to-refresh. This clashes with "the page is the hero". | screenshots | Use GeckoView's dynamic toolbar (`setDynamicToolbarMaxHeight` + `setVerticalClipping`) so the bar slides away on scroll-down. Add an optional pull-to-refresh. |
| M6 | There is no downloads list. Once the snackbar times out, the only way back to a file is the system Downloads app. | STATE known gap | Add a Downloads screen (MediaStore query filtered to Zen's files) and link it from the menu. |
| M7 | History rows only open in the current tab: no long-press, no Open in new tab, no Copy or Share. | `HistoryActivity.kt` (no `onLongClick`) | Long-press menu: Open in new tab, Open in private tab, Copy link, Delete. |
| M8 | Undo for a closed tab is a Short snackbar that times out in a few seconds (STATE smoke notes). There is no "recently closed" list. | `MainActivity.kt:211-213` | Use `SnackbarDuration.Long`, and add "Recently closed" (the last 10) to the tab manager's ⋮ menu. |
| M9 | A download link opened in a new tab leaves an empty tab behind (STATE). | STATE | Close the tab when its only navigation became a download, as Firefox does. |

## Low
| ID | Finding | Patch |
|---|---|---|
| L1 | Back is shown disabled when unavailable (`02`, `04`), but Forward is hidden. That is inconsistent and wastes 48dp on most first pages. | Pick one rule. Suggest hiding Back too, or showing both disabled. |
| L2 | The text-selection bar has no "Search" (`10-textselect.png`). | Add a custom action in `BasicSelectionActionDelegate` that opens a new tab searching the selection. |
| L3 | Settings > Permissions is a page of notes with no controls. Advanced holds a single toggle. | Fold the Permissions note into Privacy until prompts exist, and move remote debugging under About. |
| L4 | No settings for: open links in apps (always / ask / never), closing inactive tabs after N days, default view for new tabs. | Add them under Tabs and General when those features land. Inactive-tab auto-close fits the 20–40-tab habit. |

## Remove
- **Dead features still in the tree** (STATE "known gaps"): `ModMarketplace*`, `ExtensionStore*`, `SyncSignInActivity`, `ImportProfile*`, `DesktopImportService`, `LiveFolderRefreshWorker`. That is about 1.7k lines that are unreachable but still compiled, and possibly still in the manifest.
- The duplicate search box on the new-tab page (M1).
- Reload and Site information in the overflow menu (M3).
- The Settings > Permissions page as it stands (L3).

## Working well (checked)
- **Address pill:** shows the host only, plus lock, reload/stop, and a clear "Go to / Search X for" hint (`06`, `07`).
- **Text selection:** works, using GeckoView's default bar (`10`).
- **Tab grid:** large page pictures, current tab outlined, reachable + and ⋮ at the bottom (`11`).
- **Copy:** consistently plain and specific ("Closed “X” · Undo", the Delete browsing data checklist, honest privacy notes).
- **Speed:** cold start of about 0.6 s on the release build.

## Hold this in your hands
It looks calm and finished: rings, peach accent, the floating card. But it behaves like a demo the moment a real site asks something of it. A dropdown that won't open or a confirm that quietly says "Cancel" undermines trust more than any missing feature. Fix the prompt plumbing and the long-press menu first, then make the chrome get out of the way. After that, it would earn its place on the home screen.

## Roadmap
- **Quick wins (1–2 days):** C1/C2 PromptDelegate, M1 tab count and duplicate box, M2 progress line, M8 Long undo, L1, L3.
- **Structural (1–2 weeks):** H1 context menu, H2 suggestions, H4 find, M3 menu sheet, M4 tray layout and search, M5 dynamic toolbar, M6 downloads screen, H3 permission prompts.
- **Later:** bookmarks and home-screen shortcuts (H5), recently closed tabs, inactive-tab auto-close, removing the dead code.
