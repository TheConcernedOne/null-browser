# Essentials: design spec (draft, waiting for the owner's OK)

Open `index.html`. Research: `docs/research/essentials-2026-12-20.md`.

## Decided by the owner (2026-12-22)
- Tiles on the new-tab page, and by the address bar when it is tapped.
- A tile resumes its live tab and can go back to its home page. At most 8.
- Own section at the top of the tray; not in the tab counter.
- Delete browsing data removes Essentials; the dialog says so.
- The name "Essentials" stays.

## Proposed here
- **One tile grid, same order, on all three surfaces.** Every row is full: 1 site is one wide button, 2 split the row, then 3, 4, 3+2, 3+3, 4+3, 4+4 (owner, 2026-12-22; replaces the fixed 4 x 2). The bigger tiles are nearest the thumb. No sideways scroll.
- **Thumb reach:** with the toolbar at the bottom, the new-tab page shows Essentials directly above it; with the toolbar at the top they stay at the top. In the tab manager they stay at the top.
- **Address bar:** tapping it on a page selects the full address, it does not empty it. So the tiles show until the text is edited, then suggestions take over. On the new-tab page they are already visible, so they are not repeated.
- **Logos for common sites** (about 60, bundled, single colour, from Simple Icons), only on the site's real address. **Other sites get a letter disc.** The app does not fetch favicons. The disc reuses `TabAvatar`'s colours; the label is the site's name, or its address without `www.` and its ending. TalkBack reads the page title and full address.
- **Add:** page menu, or the + beside Edit (lists open tabs); with no sites yet, one wide "Add your first site" button. The tab moves into Essentials; it is not copied. Its current page becomes the home page. At 8, the menu row is disabled and says "8 of 8 used". A Google sign-in page is saved as the site it leads to, so a signed-out Gmail is still Gmail.
- **Go to home page** is in the page menu while an Essential is open.
- **Change:** Edit, then tap a tile: Go to home page, Move earlier, Move later, Remove. Long press opens the same menu.
- **Remove:** the tab moves back to the normal tabs, with Undo.
- **Private tabs:** no Essentials on the page or by the address bar, and no menu row.
- **Kept open** by Close all tabs and by the inactive-tab cleanup, like pinned tabs.
- **Pinning:** an Essential shows no Pin row. It has no close button anywhere.
- **Tablet:** icons at the start of the tab strip.
- **Large text:** 3 columns from 130%, 2 columns at 200%; the address-bar panel then scrolls.
- **Motion:** the existing suggestion-panel expand and fade; none with reduced motion.

## Behaviour the build must follow
- **Loading:** no tile starts a page on launch. A tile loads when tapped, under the same live-page limit as other tabs.
- **Tile identity:** disc and label come from the home page, even if the tab has moved to another site. "Go to home page" loads it in the same tab, so Back still works.
- **What can be added:** http and https pages in normal tabs. The menu row is hidden elsewhere, and the picker skips other tabs.
- **Adding a pinned or grouped tab** takes it out of the pins or the group. Undo puts it back; a later Remove makes it a normal tab.
- **Adding the last tab** leaves the counter at 0 and shows the tray's normal empty state under Essentials.
- **Removing the open Essential** keeps its page open as a normal tab.
- **Current tile:** 2dp accent outline, announced as selected.
- **Tray:** Essentials scroll with the tabs, look the same in grid and list view, are found by tray search, and cannot be picked in multi-select. None in the Private section.
- **Toolbar swipe** moves between normal tabs only and is off on an Essential.
- **System Back** leaves Edit before it leaves the screen.
- **TalkBack:** "Edit Essentials", and "Moved to 2 of 6" after a move.
- **Sound:** the existing media notification controls an Essential that is playing.
- **Tablet strip:** long press opens the tile menu; Essentials scroll with the strip.
- **Backup:** stored in the tab database, so existing backup and restore include them.

## Gemini review (2026-12-22)
Used: home action in the page menu, no repeated tiles, accent outline, 360dp fit, empty and long Add list, disabled-row contrast, large-text panel, states above. Declined: two-letter discs, tooltips and a filter in the Add list (extra features; the list is newest first). Disc contrast for a few hues comes from the existing `TabAvatar` (4.2:1); fix it there during the build.

## Not included
Custom tile names, favicons, folders, suggested sites, drag to reorder.
