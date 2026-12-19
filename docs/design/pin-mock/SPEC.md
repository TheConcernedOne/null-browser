# Pin / unpin tab: spec (mock, nothing built)

Status: mock for QoL idea 4 in `docs/qol-research-2026-12-19.md`. Open `index.html`, `a.html`, `b.html`. Units are dp. Not run on a device. Tray chrome (top bar, bottom bar, dropdown) is drawn from the code, not from a device screenshot.

## Shared rules (A and B)

| Item | Value |
|---|---|
| Entry | Page menu bottom sheet (`ZenChrome.kt:509`, a `ModalBottomSheet`), one row **Pin tab** / **Unpin tab** directly under **New private tab**, with the pin / crossed-pin icon. Not in the top icon row (that row is page actions: forward, bookmark, share, find). |
| Hidden when | Private mode (private tabs are never persisted, `MainViewModel.kt:159`, and `setPinned` already refuses them, `:729-732`). Also hide it on a tab with no URL (blank new-tab page): nothing to come back to. |
| Feedback | Snackbar: "Tab pinned" / "Tab unpinned" from the page menu, no Undo (the menu row is the reverse). Snackbars use a 1 dp outline and shadow so a light snackbar does not melt into a white page in dark mode. 4 s default, announced politely (WCAG 4.1.3). |
| Order | Pinned tabs first, in pin order. Pinning appends to the end of the pinned section; unpinning puts the tab first among unpinned tabs. Drag reorder stays inside a section (`moveTab` already refuses cross-section moves, `:735-743`; `reorderedTabs` keeps pinned first, `:1181`). Pin order is assumption: the code sorts by `sortOrder` inside each section. |
| Groups | Pinning a grouped tab removes it from its group (snackbar: "Tab pinned and removed from \u201cReading\u201d", action **Undo** = unpin and put it back in the group). Pinned tabs cannot be added to a group (group actions skip them). Reason: today nothing forbids a pinned tab inside a group (`addToGroup` `:769` has no check), which would make the pinned section ambiguous. Chrome does the same (sources below). |
| Swipe to close | Blocked on pinned tabs: the tile nudges (card 18 dp, shelf tile 6 dp) and springs back in 160 ms, snackbar "Pinned tabs stay put" with the action **Unpin** (the way out, so the message is never a dead end). Reduce motion: no nudge, snackbar only. |
| Close all tabs | Closes unpinned tabs only. Tray menu label: **Close all unpinned tabs** when at least one tab is pinned, else the existing **Close all tabs**. Dialog title "Close all unpinned tabs?", body "9 tabs will close. 3 pinned tabs stay open. You can undo this right after." Buttons Close all / Cancel (existing). If every tab is pinned the row is disabled (greyed, not hidden). Private tray: unchanged ("Close all private tabs"). |
| Close other tabs | Does not exist in the app (no `closeOthers` in `MainViewModel.kt`). Not added here. If added later it must also skip pinned tabs. |
| Delete browsing data | `deleteAllNormalTabs` (`MainViewModel.kt:568-605`) closes every tab with no Undo. **Open decision for the owner.** Recommendation: still close pinned tabs (the user asked to erase), and say so in that dialog ("including pinned tabs"). |
| Inactive tabs | Pinned tabs are exempt from auto-close (`InactiveTabs.kt:11-15` exempts only incognito, the selected tab and playing tabs, so this is a one-line change). |
| Persistence | Survives restart: `Tab.isPinned` is stored (`model/Tab.kt:24`) and `setTabPinned` writes it (`TabDao.kt:75-76`). Pinned tabs reload from their URL after process death like all tabs (no saved page state, `MainViewModel.kt:342`). |
| Counts | The toolbar ring and the tray title count all tabs, pinned included ("12 tabs"). |
| Tablet strip | Smallest width 600 dp or more only (`TabStrip.kt:37-38`). Pinned tabs first, 1 dp divider after the last pin. A and B differ (below). |
| TalkBack | Pill and ring unchanged. Page menu rows read "Pin tab" / "Unpin tab". Tray: pinned tile content description "Calendar, pinned". Custom actions on a pinned tab: "Unpin tab", "Move earlier", "Move later"; A adds "Close tab" (opens the confirm dialog), B omits it. Normal tabs keep "Close tab". Snackbars are polite live regions. After unpinning in B, focus moves to the tab's new card. |
| Colour | No accent on the pin glyph or the Pinned label. DESIGN.md: accent only on what is pressable and live; the current-tab outline stays the only accent in the grid. The filled pin in B is ink on tile (a pressable button, but a quiet one). |
| Strings | `strings.xml:5-6` already has orphaned `pin_tab` = "Pin Tab" and `unpin_tab` = "Unpin Tab" (title case). All other labels in the page menu are hardcoded sentence case ("Pin tab"). Follow the menu: hardcode sentence case, delete or retitle the orphans in the build. |

## Direction A: Pinned shelf

- Tray: section label **Pinned** (Title Small, muted ink), then a 3-column grid of tiles, 56 dp tall, 8 dp gaps, 16 dp radius, Tile fill, 24 dp favicon (letter tile fallback) and a one-line Title Small title. Then the label **Tabs** and today's grid. Labels appear only when at least one tab is pinned. With no pins the tray is exactly today's.
- Current pinned tab: Tile Strong and the 2 dp accent outline, as today.
- Tap = open. Long-press = select (as today); drag reorders inside the shelf. No close X, no swipe.
- Close a pinned tab: select, then Close tabs. When the selection contains a pinned tab one dialog: **Close pinned tab?** "Close \u201cCalendar\u201d anyway? It is pinned. You can undo this right after." (several: "Close 2 pinned tabs anyway? \u2026"). Buttons Cancel / Close. Normal tabs only in the selection: no dialog, as today.
- Selection mode: the top bar offers **Unpin** (quiet button) and **Close tabs** (accent) whenever the selection includes a pinned tab, so sighted users can unpin from the tray.
- Large font: below 130% font scale 3 columns; from 130% 2 columns; from 200% 1 column. Tiles stay 56 dp tall at least, and grow with text.
- Many pins: the shelf wraps (3 rows at 8 pins) and scrolls with the list. No cap; revisit if owners run 10+ pins.
- All tabs pinned: Tabs section shows "No other tabs. Tap + to open one."
- Strip: pinned tabs are 48 dp wide favicon-only tabs. Title: TalkBack label, a mouse tooltip, and on touch a long-press tooltip.

## Direction B: Pinned in place

- Tray: pinned tabs are ordinary cards, first in the grid. The trailing 48 dp control on a pinned card is a **filled pin** button (content description "Unpin Calendar") instead of the X. One tap unpins and the card drops to the front of the unpinned tabs with the X back; snackbar "Calendar unpinned" with **Undo** (re-pins it). Tapping where the X used to be unpins instead of closing: harmless and undoable.
- No section labels, no new tile. When the pinned count is odd the grid breaks the row after the last pin (one empty cell) so pinned and normal cards never share a row: the only boundary cue besides the glyph.
- Selection mode: pinned cards can be selected for **Unpin**; **Close tabs** skips pinned cards and the snackbar says "2 tabs closed, 1 pinned stays". With no pins the tray is exactly today's.
- Closing is always two steps (unpin, close) and each step is reversible, so no dialog. Close keeps its Undo snackbar.
- Pinned vs normal must be readable without colour: the filled pin glyph is the marker; ordering is the second cue. A ragged row (a pinned card sharing a row with a normal one) is accepted.
- Strip: pinned tabs keep a short title (120 dp wide, ellipsis); the X becomes a filled pin that unpins; divider after the last pin.
- Weakness to accept or fix before build: 8 pins take four card rows before the first normal tab. Options: soft cap at 6 pins with a snackbar, or switch to A.

## Build risk (from the code, checked by a read-only digest)

| Item | Finding |
|---|---|
| Room migration | **None.** `isPinned` is in `app/schemas/.../1.json` to `4.json` (`4.json:46-50`, INTEGER NOT NULL). DB version stays 4. |
| ViewModel | `setPinned` exists (`MainViewModel.kt:729`), no UI caller. Needs: pinned-first order on the `tabs` flow (`:154` currently `ORDER BY sortOrder ASC, lastAccessed DESC`, `TabDao.kt:43`), a group check in `setPinned` (remove from group), `closeAllTabs` (`:564`) skipping pinned, inactive exemption. |
| Files, both | `ZenChrome.kt` (menu row, near `:552-564`), `MainActivity.kt` (callback wiring), `MainViewModel.kt`, `TabTray.kt`, `TabStrip.kt`, `InactiveTabs.kt`, `strings.xml`. Tests: `ReorderTabsTest` exists; add close-all and inactive tests. |
| Files, A extra | New shelf section and compact tile in `TabTray.kt` (select-mode confirm), a favicon-only strip tab. |
| Files, B extra | None: `TrailingControl` (`TabTray.kt:1036`) and the strip tab swap on `isPinned`. |
| Locks and overlap | `TabTray.kt`, `InactiveTabs.kt` are memory-wave locks (research doc idea 4). `ZenChrome.kt` and `MainViewModel.kt` are being edited by the tab-swipe build right now: build this after it merges, or limit the first PR to a new helper file plus a one-hunk menu row and re-check the diff at merge. |
| Not testable on JVM | Gesture nudge, snackbar timing, TalkBack order, strip on a real tablet. |

## Sources (only confirmed items are stated as fact)

- Chrome for Android: long-press a tab, "Pin tab"; pinned tabs sit far left in the strip; pinned tabs lose the close X; groups cannot be pinned and pinning removes a tab from its group (https://support.google.com/chrome/answer/95622, via the research digest). Rollout date on Android: seen in Canary reports from Nov 2025 (https://www.androidauthority.com/chrome-tab-pin-android-3619211/), stable date unconfirmed.
- Vivaldi for Android 7.8 added pinned tabs: long-press, "Pin Tab"; pinned tabs lead the tab bar and sit near the top of the tab switcher (https://vivaldi.com/blog/vivaldi-on-mobile-7-8/).
- Firefox for Android: no built-in pinned tabs found (only add-ons; https://connect.mozilla.org/t5/ideas/android-add-pin-tab-functionality/idc-p/139223). Brave Android: no pinned tabs found; its "pinned" feature is new-tab-page favourites (https://brave.com/whats-new/android-pin-website-favorites/). Samsung Internet: not found.
- Firefox desktop: pinned tabs are small, have no close button, unpin is the only removal, reopen at launch (https://www.firefox.com/features/pinned-tabs/).
- Zen desktop (search snippets only, the docs page did not load): Essentials are square tiles at the top and global across workspaces; pinned tabs are per workspace and look like normal tabs (https://github.com/zen-browser/desktop/discussions/8389). Zen has no workspaces on this app (they became tab groups), so only pinned tabs map over.
- **Not confirmed for any browser:** Close all / Close other behaviour with pinned tabs, confirm prompts, private-tab handling, persistence details on Android. Those rows above are design choices, not copied behaviour.
- WCAG 2.5.1 / 2.5.7 (a non-gesture alternative to dragging and swiping), 2.5.8 and Android's 48 dp target guidance apply to the pin button and shelf tiles.

## Gemini audit

Run: `agy` (gemini-4-neon-high class), plan mode, read-only over eight PNG sheets (A and B flow, protection, edges, strips; dark and light), prompt asked for Laws of UX, WCAG 2.2 AA and on-brand checks. Verdicts: A "ship after fixes", B "do not ship", pick A. Kept, ignored and why:

| # | Finding | Decision |
|---|---|---|
| 1 | A: sighted users cannot unpin in the tray; closing is 4 steps | **Kept in part.** Selection top bar now offers Unpin next to Close tabs. **Ignored** moving actions to a bottom bar (existing select bar location unknown; decide in build) and dropping the single-tab confirm (the confirm is what A is for). |
| 2 | A: shelf chips ~36-40 dp, truncate, break at 200% | **Part wrong:** tiles are 56 dp (the sheets are scaled to 60%). **Kept** the font-scale column rule (3, 2, 1 columns). Truncation at 100% accepted: favicon plus start of title is enough for 3-8 pins. |
| 3 | Group removal has no Undo | **Kept.** Undo action added (unpin and restore group). |
| 4 | Menu lingers under the Close-all dialog | **Kept, mock bug.** Menu closes before the dialog. |
| 5 | Dead-end swipe snackbar | **Kept.** "Pinned tabs stay put" plus Unpin action. |
| 6 | Light snackbar bleeds into white page in dark mode | **Kept.** 1 dp outline and shadow. |
| 7 | Tablet strip: favicon-only relies on hover | **Kept in part:** long-press tooltip on touch. **Ignored** the peach active indicator (accent rule: the current tab already uses the Tile Strong layer). |
| 8 | B: eight pins bury normal tabs | **Kept as a known weakness** (it is the main reason to pick A at 6+ pins). Soft cap option written down. |
| 9 | B: one-tap unpin in the X slot, teleporting card, no Undo | **Kept in part:** Undo added on the unpin snackbar. Spatial jump stays (it is the point of unpinning). |
| 10 | B: no pinned / normal boundary | **Kept.** Row break after the last pin (empty cell when the count is odd). |
| 11 | B: 48 dp pin crowds the ~34 dp header | **Ignored, wrong:** the card header is 48 dp, same slot and size as today's X. |
| 12 | B: bloated strip | **Kept.** Pinned strip tabs 120 dp instead of 150. |
| 13 | B: multi-select and TalkBack close undefined | **Kept.** Selection rules written (pinned selectable for Unpin, Close skips them); TalkBack: Unpin tab first, no Close tab. |
| 14 | B pin button should be peach (pressable) | **Ignored.** The close X is ink too; the accent stays on the current tab and primary buttons. |

Gemini's pick is A. Mine is B, for the first build, because B costs one control swap and a sort, needs no shelf or confirm, and Chrome and Vivaldi use the same "no close button on a pinned tab" model. A is the upgrade if the owner keeps many pins. This is the owner's call.
