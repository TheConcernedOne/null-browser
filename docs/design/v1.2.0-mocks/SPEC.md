# SPEC: v1.2.0 look and behaviour (approved by the owner 2026-12-25, with the corrections below)

## Corrections (these win over everything below and over the mock)

1. **Widget:** the search bar, + and private buttons share one centre line (the mock draws the buttons too low). Owner request.
2. **Site search sends nothing while typing.** No suggest endpoints, ever; suggestions with a chip come from local history and bookmarks of that site only. The chip and row use the app's own site icon (`SiteLogo.kt`), no brand logos.
3. **No 30-second wait** after wrong passcodes; the hash cost is the limit, as in the address bar.
4. **Lock model:** `ui/main/TabLocks.kt` is the source, not the data notes in sections 1 and 2. "Lock all private tabs" is on for people who already had a passcode, off for a first passcode set from v1.2.0 on. While it is on and hidden, the tray looks and works exactly as in v1.1.0 (no Private side until the passcode); the "always two sides" rule is for when it is off.
5. **Backup:** tabs of locked groups go into the file only when it has a password and the locked tabs passcode is typed in the export sheet (otherwise a password of one's own would be a way around the lock); without them the export leaves the groups out. The passcode field and one line about it show only when there are locked groups. The readable header of a protected file is authenticated (GCM associated data).
6. **Downloads and Save as PDF work in locked and private tabs as they do in v1.1.0.** Their notification shows no file name or site, and no job is written to the database.
7. **Password generator:** saving and filling go through GeckoView's own generated-password option, with the text from `PasswordGenerator`; the site may not have given a user name yet.
Mock: `index.html` (built by `build.py` from `../backlog-mocks/base.css` plus `lib.py`, `css.py`, `s*.py`). Base: master `08b85a6`. Paths under `app/src/main/java/app/zen/browser/` unless noted. Nothing here was run on a device. Everything is today's screen plus the change; tokens, surfaces and fonts come from `DESIGN.md`. All rules of `AGENTS.md` rule 9 apply: no border lines, no helper text under titles or rows, one lit accent button per screen, targets 48dp or more, text 4.5:1 or better, segmented controls at least 12dp inside each side.

Words used for sheets: **sheet** = `ZenBottomSheet` (28dp top corners, 12dp side padding, 20dp bottom, 8dp above the system bar, rises above the keyboard with `imePadding`). **Dialog** = 28dp corners, 20dp from each side, 24/20/12/20dp padding (top/sides/bottom). Buttons in a sheet or dialog: 56dp high, 16dp corners, label 16sp 600; the lit one is `ZenButton(main = true)`; a pair is two equal columns with 8dp between, the lit one on the right.

Sensitive files (see `scripts/audit-rules.ps1`) are marked **[S]**.

---

## 1. Locked tab group

**Data.** `TabFolder` gets `locked: Boolean` (default false) **[S]** (database, new schema version). The passcode is the existing one (`prefs/PrivatePasscode.kt`, same PBKDF2 hash). No second passcode.

**Tray card** (`TabTray.kt` group card, line ~1285): same 178dp tile in the 2-column grid. Header 44dp: 24dp colour disc with the first letter, name (14sp 600, one line, ellipsis), 48dp menu button. Body: a pressed-in well (`zenWell`, 12dp corners) with a 36dp lock icon (stroke 1.5dp) centred in muted ink. Nothing else: no previews, no titles, no count. The group colour disc stays (it says nothing about content).
- TalkBack: card = "Locked tab group Work" (no count). Menu button = "Menu for locked group Work".
- Counts everywhere (tray title, toolbar ring, "N tabs") leave out tabs in locked groups while locked.
- Hidden everywhere while locked: tray search matches, address-bar suggestions, history and Recently closed entries, the new-tab recent list, the Recents thumbnail and the home-screen widget. A tab in a locked group is also taken out of the "current tab" (opening the app never lands inside a locked group; it picks the next normal tab).

**Menus.** Group menu (unlocked): Edit group, **Lock group**, Ungroup, Delete group (menu rows 48dp, 16sp, 22dp icon in muted ink; Delete in the error colour). Locked card menu: **Remove lock**, Delete group only. Both ask for the passcode first (Rename and Ungroup would show contents). Lock group with no passcode: sheet "Set a passcode to lock groups", buttons Set passcode (lit, key icon) and Not now. Set passcode opens the existing `PrivatePasscodeDialog` (`SettingsActivity.kt:636`) in place; on save the group is locked.

**Unlock sheet** (tap a locked card; also after Remove lock or Delete group): title "Passcode for Work" (20sp 600), one pressed-in field 56dp (dots, 20sp, letter spacing .18em; IME action Done submits), buttons Cancel and Unlock (lit). Wrong passcode: field gets a 2dp error-colour ring (a state ring, like focus), a line "Wrong passcode" in the error colour (14sp 600, 8dp under the field, `liveRegion = Assertive`), the sheet stays, the field clears on the next key. 5 wrong tries in a row: Unlock is off for 30 s and the line reads "Try again in 30 seconds". Hash check runs off the main thread, as `onPrivatePasscode` does today.

**Opened.** The group sheet (today's) with header: 40dp disc, name (20sp), open-lock icon (24dp, muted, not a button), **Lock now** (48dp quiet button, lock icon, 14sp). Rows as today (56dp, disc 40dp, title, host, close). The group stays open until the app leaves the foreground (`onStop`), the screen turns off, or Lock now. One group at a time: opening one does not open others.

**Edge cases.** A tab in a locked group cannot be dragged out; dropping a tab on a locked card is refused with no message. Deleting a group deletes its tabs (confirm text unchanged). Restoring a backup restores `locked`.

**Tests.** `TabFolder` locked filter in counts/search/suggestions (unit); unlock after 5 failures (unit); `ZenSurfaceTest` still passes.

---

## 2. Two kinds of private tabs

**Model.** `Tab` gets `locked: Boolean` **[S]**. Private tabs: ordinary (`isPrivate && !locked`) and locked (`isPrivate && locked`). Only private tabs can be locked; normal tabs use locked groups (section 1). Today's behaviour "a passcode hides all private tabs" ends: the passcode now hides only locked private tabs. Existing users who set a passcode in v1.1.0: on first launch of v1.2.0 their open private tabs become locked (migration, no data loss), so nothing they hid becomes visible.

**Hidden state (default, and whenever the app is left).** The tray always shows Tabs and Private. The Private page lists ordinary private tabs only. Title = "N private tabs" counting ordinary ones only while hidden; while revealed it counts every tile shown (ordinary plus locked), so the number always matches the screen. Nothing differs from a phone that has no locked tabs: no gap, no empty section, no count, no icon, no setting that appears. The ring "Private tabs, N open" counts the tabs of the set that is shown. `privateHidden` in `TabTray.kt:225` is replaced by a `lockedRevealed` flag; the "Tabs" plain title (`TabTray.kt:658`) goes away because the segmented control must always be there.

**Reveal.** Type the passcode in the address bar and submit (`ZenChrome.kt:325`, unchanged). The bar clears silently, as today; nothing confirms it. Open the tray to see the Locked section.

**Revealed tray** (Private page):
- Section label "Private" over the ordinary tiles, then a row with label "Locked" and a quiet text button **Hide now** (48dp high, 14sp 600, accent text since it is pressable, TalkBack "Hide locked tabs now"), then the locked tiles. Section labels are 12sp 600 capitals as `SectionLabel`.
- Locked tile = a private tile on the deeper plum (`p1`→`p2`) with a 18dp lock icon after the name. Same 178dp tile.
- With no locked tab shown yet the Locked row still shows (so a new one can be understood), with an empty well 112dp and no text.
- **New locked tab:** tab manager menu (the ⋮ at the left of the bottom bar) gets "New locked private tab" while revealed and Private is the open side. The lit + keeps making an ordinary private tab. This keeps one lit button.
- **Lock / Unlock existing:** long-press selects (existing selection mode); the select bar (64dp, back, "N selected", select all, **lock**, close) gets a lock button, TalkBack "Lock selected tabs" (on locked tiles "Unlock selected tabs"). Mixed selection: the button locks if any selected tab is ordinary. A locked tab moves to the Locked section; if it was the current tab, the app goes to the next visible tab.
- **Locked tab page:** the Private Page with the hat-and-glasses icon replaced by the same icon with a lock under the glasses (`ic_private_locked`, 64dp) and the title "Locked private tab". The (i) in the top-right corner opens: "Only visible after you type the passcode. Hidden again when you leave the app."
- Auto-hide: on `onStop`, on the screen turning off, and on Hide now. Hiding while a locked tab is current switches to the next visible tab (or a new tab).
- While revealed, `FLAG_SECURE` stays on (existing behaviour, `MainActivity.kt:152-157`). Recents thumbnails: blank while revealed.
- Selection, drag, search in the tray never match locked tabs while hidden (see section 1 list; same rules).

**Settings.** Privacy and security (`SettingsActivity.kt:524`): the row "Hide private tabs with a passcode" is renamed **Locked tabs passcode** (value On/Off; the (i): "Type the passcode in the address bar to show locked tabs."). It covers locked groups and locked private tabs. New switch row **Lock all private tabs** appears only while the locked tabs are revealed (so a stranger sees today's page). Not shown when no passcode is set. On: dialog "Lock all private tabs?" body "2 open private tabs move to Locked. New private tabs open locked." (count = ordinary private tabs open now), buttons Cancel, Lock all (lit). New private tabs then open locked; the lit + on the Private page makes a locked tab. Off: dialog "Unlock all private tabs?" body "They will show without the passcode." Cancel, Unlock all (lit). Turning off the passcode (existing flow) asks the same question first when locked tabs or groups exist: they become ordinary / unlocked, never deleted.

**Leak check (do before ship).** Hidden state must be pixel-equal in: tray, address suggestions, widget, shortcuts, notifications (downloads from locked tabs are not allowed: Save as PDF and downloads are off in locked tabs), launcher "New private tab" (ordinary), accessibility tree, Recents. Add a unit test that the visible list functions drop locked items.

---

## 3. Backup

**Where.** Settings > General, new group with section label "Backup" (and an (i): "A backup holds tabs, bookmarks, history and settings. Saved passwords are not included."), under the Import from Firefox group. Three nav rows (60dp): **Export backup**, **Restore backup**, **Export bookmarks**.

**What is in the file.** Tabs and groups (locked groups keep `locked`; locked private tabs are not exported), bookmarks and folders, history, settings. Never: passwords, the passcode hash, private tabs. Format `.zbk`: a zip with `manifest.json` (`app`, `schema`, `appVersion`, `createdAt`, `encrypted`) and the data. Password protection: AES-256-GCM with a key from PBKDF2-HMAC-SHA256 (>= 210,000 rounds, random 16-byte salt) over the data entries; the manifest stays readable so errors can be shown. **Export bookmarks** writes a Netscape bookmarks HTML file (plain, no password).

**Export sheet.** Title "Export backup". Row "Protect with a password" (switch, off by default). On: two fields (56dp, 8dp apart): "Password" and "Repeat password", each with a 48dp eye button (TalkBack "Show password" / "Hide password"); minimum 8 characters. Fewer than 8 characters when the field loses focus: "Use at least 8 characters" (error colour). Mismatch line "Passwords do not match" (error colour, assertive). Always visible when the switch is on, with a 24dp warning icon: **"If you forget this password, the backup cannot be opened."** Buttons Cancel and Export (lit; off until valid, 50% opacity, `enabled=false`). Export opens the system file picker (`ACTION_CREATE_DOCUMENT`, name `pocket-zen-YYYY-MM-DD.zbk`). Success: snackbar "Backup saved". Failure: snackbar "Could not save the backup".

**Restore.** Row opens `ACTION_OPEN_DOCUMENT`. Then, in order, with nothing changed until the last step:
1. Not a backup (no manifest or wrong `app`): dialog **"This is not a Pocket Zen backup"**, "Choose a file made with Export backup.", OK (lit).
2. `schema` newer than the app's: dialog **"Made by a newer version"**, "This backup is from Pocket Zen 1.4.0. Update the app to restore it." (version from the manifest), OK. Older schemas are migrated.
3. Encrypted: sheet "Backup password", one field with eye button, Cancel and Open (lit). Wrong: "Wrong password" (error colour), field kept, retry without limit but each try takes the PBKDF2 time (no extra lockout).
4. Confirm dialog "Replace your data?": "Your current tabs, bookmarks, history and settings will be replaced by this backup (made 21 Dec 2026). Pocket Zen restarts." Cancel, **Restore** (lit). Date from `createdAt`, device locale.
5. Restoring screen: 72dp mark on its tile, spinner 22dp and "Restoring backup", no buttons; replace data in one transaction (rollback on failure and a snackbar "Could not restore the backup. Nothing was changed."), then restart the process into the main screen.
TalkBack: every dialog's title is read first; error lines are live regions.

**Audit.** Backup and import is on the sensitive list **[S]**.

---

## 4. Downloads: pause, resume, retry

`ui/downloads/DownloadsActivity.kt`. Today's list reads files; new in-progress rows come from the download manager. Section label "Now" above in-progress and failed rows, "Earlier" above finished ones. One group per section (20dp corners, 4/16dp padding).

Row = 40dp icon well (12dp corners, file icon), text column, actions. Rows are 72dp or more.
- **Running:** name (16sp 600, one line), 8dp-high progress bar (well track, accent fill; 8dp above and 6dp below), "6.1 of 18 MB" (12sp muted). Action: **Pause** (48dp raised square, 14dp corners, 22dp icon), TalkBack "Pause trail-map-2026.pdf". Unknown size: bar is indeterminate and the text "6.1 MB".
- **Paused:** same, bar fill in muted ink, text "Paused, 41 of 66 MB". Actions **Resume** and **Cancel** (two 48dp squares, 8dp apart). "Cancel trail-map…" deletes the partial file after a confirm dialog "Delete the partly downloaded file?" Cancel, Delete.
- **Failed:** no bar. Text "Failed, connection lost" in the error colour (12sp 600; reasons: connection lost, storage full, server refused, file changed). Action **Retry**. Retry resumes with a range request if the server allows it, else starts again.
- Finished rows are as today.
- No lit accent button on this screen.

**Notification** (system `NotificationCompat`, channel "Downloads", low importance): title = file name, text = "6.1 of 18 MB" / "Paused, 41 of 66 MB" / "Failed, connection lost", progress bar when running or paused. Actions: running **Pause** only (as in the row); paused Resume, Cancel; failed Retry. Tap opens Downloads. Not shown for downloads that start in private tabs (those are not allowed today and stay so). Pause survives the app being killed (resume from the partial file with an `If-Range` check).

**Tests.** State machine running/paused/failed/cancelled (unit); row actions per state (UI unit).

---

## 5. Site search in the address bar

`ui/main/AddressInput.kt`, `AddressSuggestions.kt`, `ZenChrome.kt`. A built-in list of sites (name, search URL template): YouTube, Wikipedia, GitHub, Reddit, Amazon, Maps, plus the user's chosen engine is not in the list. Names match case-insensitively on the typed text as a whole word start (`you`, `youtube`); a match needs at least 3 letters.

**Offer.** First suggestion row, 56dp, highlighted as a pressed-in row (`zenWell`, 14dp corners), 24dp site logo and "Search **YouTube**" (the name bold). It is the first row only while the typed text exactly or by prefix matches one site name and has no space. Other rows follow as today.

**Choose it.** Tap the row: the field gets a **chip** (32dp pill, raised, 10dp left and 6dp right padding, 16dp logo, name 14sp 600, an 16dp x) inside a 48dp tap target at the start of the field; the typed text is cleared; placeholder "Search YouTube" in muted ink. Suggestions now come from the site's own suggest endpoint when it has one (YouTube, Wikipedia), else from history only. Enter opens the site's search URL for the typed text. A typed space never makes a chip (decision, see "My calls" in the mock: people type "youtube music" as plain words).

**Remove.** Backspace with the caret at the start of an empty field, or a tap on the chip: the chip goes and the name returns as text ("youtube", caret at the end). Back closes the chip first, then the bar. The chip is dropped when the bar loses focus without a search.

TalkBack: chip "Searching YouTube. Double tap to remove". Private tabs: same behaviour; no site search history is stored.

---

## 6. Colour dial

**Where.** Settings > Appearance. Group "Colour" keeps today's five swatches as quick picks (44dp swatch in a 48dp target). Below it, a nav row (60dp) **Colour dial** with value "1 colour" / "2 colours" / "3 colours". It opens a page "Colour dial" with: group "Quick picks" (the five swatches again, with the (i) "Presets set one colour. Move the dots to change them."), group "Colours", group "Grain", and a quiet full-width button **Reset to default** (56dp).

**Colours group.** A wheel 172dp across (centred, 8dp ring of well around it), conic hue ring at fixed lightness (HSL L 52% dark, 58% light), a neutral centre fade. Angle = hue, distance from the centre = strength. **Clamp:** strength 0.10 to 0.80 of the radius; the outer 20% is drawn darker and cannot be reached. 1 to 3 dots, 28dp with a white 3dp rim (selected: extra 2dp ring in ink), each in a 48dp target (TalkBack "Colour 1 of 2", adjustable with custom actions "Hue up/down", "Stronger/weaker" in 10-degree and 5% steps). If two dot targets overlap the nearest dot to the finger wins. Under the wheel: a row of the dots as 48dp targets, then **Add** and **Remove** (48dp quiet text buttons; Add off at 3, Remove off at 1). First dot = top of the ground and the accent; the last = the bottom; three dots: top, middle, bottom.

**Live preview.** The ground of the page itself changes as the dots move (no separate preview box). Where it shows: the window-wide ground (status bar to bottom), under the toolbar, around the page card, tray, Settings. The page card, tiles, sheets, wells and web pages never change.

**How colours are computed (readability by construction, not by hoping).** For each of the three ground stops (the existing ones, `DESIGN.md`):
- dot colour = HSL(hue, 55%, L_stop + 0.07) in dark, L_stop - 0.04 in light, where L_stop is the stop's own HSL lightness; the stop moves toward it by `0.70 * (0.25 + 0.75 * strength)` in dark and `0.60 * (...)` in light. So lightness stays within a narrow band at every hue and strength.
- accent for the lit button: hue of dot 1; lightness starts at 78% (dark) / 36% (light) and steps down by 1% until its label colour passes: label = HSL(hue, 55%, 12%) on dark accent (>= 7:1), white on light accent (>= 5:1).
- On a tinted ground text uses: ink `#EDE7EC` / `#231E22` as now; muted `#C9C1C8` (dark) / `#4A4146` (light); section-label grey `#B3ABB2` / `#4F464B` (the untinted greys fall to 4.2:1 at yellow and blue, so they are replaced when any colour is set).
- **Measured, every 5 degrees of hue at maximum strength** (`lib.py`, same numbers as the swatches in the mock): worst ink/muted/label contrast against the three ground stops is **4.7:1 in dark and 5.0:1 in light**; accent labels are 8.1:1 or better (dark) and 5.0:1 or better (light). A unit test (`ZenColourDialTest`) repeats this check for 72 hues x 8 strengths and fails below 4.5:1.
- Private tabs: plum ground, lilac accent, always (`LocalZenChrome` private is not read from the dial). Web pages are never tinted.

**Grain.** Slider 0 to 100% (48dp high, 10dp well track, 28dp thumb; TalkBack "Grain, 25 percent", 5% steps). Painted as a tiled 160dp noise bitmap under the ground only, noise alpha = grain x 0.055 (so 100% is a light speckle); never on cards, tiles, sheets or text. It is static, so reduce-motion does not matter.

**Storage.** `PrefKeys.COLOUR_DOTS` ("hue:strength;hue:strength"), `COLOUR_GRAIN` (0-100). No dots = today's graphite/stone ground and the chosen quick pick. Picking a quick pick clears the dots and sets the accent as now. Reset clears both.

**Where to look.** `ui/theme/ZenTheme.kt` (ground gradient and accent), `ZenAccent.kt`, `AccentSwatches.kt`. Because it changes colours everywhere: run `ZenSurfaceTest` and add the contrast test above.

---

## 7. New tab choice

Settings > Tabs, new group "New tab page" (section label), a segmented control **Essentials | Bookmarks | Blank** (3 equal columns, 48dp high, 12dp padding inside each side, track is a well), placed under "Tab view". Default Essentials, so updating changes nothing. Pref `PrefKeys.NEW_TAB_PAGE` ("essentials", "bookmarks", "blank").
- **Essentials:** today's page (`BrowserViewport.kt` NewTabPage): 72dp mark, "Essentials" label, grid, recent tabs when there is room.
- **Bookmarks:** the mark, then a row with the label "Bookmarks" and a 48dp quiet "All" button, then up to 5 newest bookmarks (or the folder chosen in Bookmarks) as 56dp rows: 32dp letter disc, title (16sp), host (12sp, muted). With no bookmark: falls back to the Essentials page.
- **Blank:** the card with nothing, TalkBack "Blank page". The address field is not focused by itself.
- Private new tab: unchanged (Private Page).

---

## 8. Home-screen widget

`AppWidgetProvider` + RemoteViews (`res/layout/widget_search.xml`, `res/xml/widget_search_info.xml`). No custom fonts (system font, 14sp), no text field (the bar is a button). Resizable horizontally, 1 cell tall (`minHeight` 72dp so two 48dp buttons fit with the 8dp padding, `targetCellWidth` 4, `targetCellHeight` 1, `minResizeWidth` 110dp).
- **Layout:** 72dp high container, 28dp corners, 8dp padding, 8dp between items. Search bar: 48dp high, 24dp corners, search icon 20dp and "Search or enter address" (14sp, one line, ellipsis); at 3 cells wide the text is "Search". **New tab** and **New private tab**: 48dp circles, 24dp icons.
- **Narrow (< 180dp):** search icon button (48dp) and New tab only. The private button is dropped before search is.
- **Look:** light and dark follow the system (`values-night`). Dark: container gradient `#2E2A33` to `#25222A` plus a 1dp lighter top edge drawable; search well `#000` at 28%; buttons `#4A434C`→`#352F38`; private button plum `#5B4570`→`#3E2C52`, icon `#F5EDFF`. Light: `#FFFFFF`→`#F4EFEB`; well ink 9%; buttons `#FFFFFF`→`#EDE4DE`; private `#EBD9FA`→`#DCC3F2`, icon `#3D1B58`. Depth is made with gradient drawables (RemoteViews cannot do shadows or blur); no outline.
- **Taps:** search = `ACTION_FOCUS_ADDRESS` (opens the app with the address field focused and the keyboard up); New tab = `ACTION_NEW_TAB`; New private tab = `ACTION_NEW_PRIVATE_TAB` (these exist for launcher shortcuts, `LauncherShortcuts.kt`). Explicit component intents, `FLAG_IMMUTABLE`. TalkBack: "Search or enter address", "New tab", "New private tab".
- **Nothing about tabs:** no titles, counts, last page or Essentials. The private button is shown even when no private tab exists.
- With a passcode set, New private tab opens an ordinary private tab, as the shortcut does.

---

## 9. Password generator

`ui/main/PagePromptUi.kt` (page prompts). When a new-password field gets focus on a page without a saved login, offer a sheet over the page (page dimmed, no blur): title "Use a strong password" (20sp), the password in a 64dp pressed-in field in a monospace face (20sp, 500; digits and symbols 700), a 48dp **new password** button at the right of the field (TalkBack "New password"), then **Use password** (lit, 56dp) and **Not now** (quiet).
- 19 characters in groups of four with hyphens, from letters (no `I l O o`), digits (no `0 1`), no symbols other than the hyphens. About 100 bits.
- Use password: save the login for this site first (`PasswordStore`), then fill the field; if saving fails nothing is filled and the sheet shows "Could not save the password" in the error colour. Success: snackbar "Password saved to Passwords" with **View** (opens Passwords).
- TalkBack reads the password character by character (`contentDescription` with spaces and "dash") and the field is selectable text.
- Not shown in private tabs unless the user has saved logins there (they cannot: private tabs do not save logins), so it is **not offered in private tabs**. Never offered on a field that already has a saved login. **[S]** passwords.

---

## 10. Save as PDF in progress

`ui/main/SavePdf.kt`. While the PDF is produced, show a snackbar (not a dialog, the page stays usable) 64dp high, 20dp corners, 14dp from the sides, above the toolbar (84dp from the bottom): 22dp spinner, "Saving PDF", **Cancel** (48dp quiet text button, accent text). Cancel stops the print job and removes the partial file; nothing is shown afterwards. Done: today's "Saved" message. TalkBack announces "Saving PDF" once. Not offered in private tabs (unchanged).

---

## 11. README panels

`docs/readme/src/panels.py` already edited in this branch (texts only). Features is two panels of seven rows; the second row of icons must be fetched from the Material "round" set (names in the file: `preview`, `fit_screen`, `bookmarks`, `widgets`, `backup`; the others already exist). Coming soon is one panel with two steps (Boosts, Split view), so `panel-soon-2-*.png` is no longer made: delete those two files and change `README.md` lines 32 and 40 (alt text and the second `<picture>` of the soon row) when the PNGs are rendered. The script's heights are now 500 (features) and 150 (soon). The PNGs were not re-rendered in this branch (the Material icon folder is not in the repo).

---

## States and sizes at a glance
- Sheet title 20sp/28sp (Rethink Sans 600); dialog title 22sp.
- Touch targets: every button, row, chip target, slider and dot is 48dp or more (chip pill itself is 32dp inside a 48dp target).
- Error colour: `#FFB4AB` on dark and private, `#B3261E` on light; always with text, never colour alone.
- Segmented controls: track a well, 4dp inset, buttons 48dp high with 12dp inside each side.

## Review
Gemini (Neon, pro tier, via `agy-delegate --read-only`, prompt piped in because read-only mode blocks file reads) gave 16 points. The headless run read the generator sources and this SPEC, not the browser page, so some points are about code, not looks.

**Applied:** wallpaper gradient made neutral slate and sand (no purple; was copied from the older mocks); the tray's lit + is no longer lit under a sheet (one lit button per screen, a mock-only change, the real tray keeps it lit when no sheet is up); two-option sheets (Set passcode, Use password) now use the two-column pair with the lit button on the right, as the rules in this SPEC say; revealed private title counts every tile shown (4), and the ring matches; Lock all private tabs keeps its (i) and Locked tabs passcode gets today's (i); running download notification shows Pause only (Cancel stays on paused), and Resume and Cancel are 8dp apart; generated password may wrap, with bold digits and hyphens; Export needs 8 characters and says so; restore copy names settings; widget `minHeight` is 72dp; light-mode quick picks use the light accent colours; selection badge style fixed; space after the site chip.

**Rejected, with reasons:**
- Quick-pick selection ring and the README dotted timeline "are lines": the ring is `selectionRing` (what is selected, allowed by DESIGN.md "Lines that stay"); the README timeline is today's README art in `panels.py`, only its text changes.
- "Lock all private tabs is hard to find while hidden": that is the point. A visible switch would tell a stranger the feature exists. It appears while the locked tabs are shown, which is where a user turns it on.
- "Wheel too small, split the rows, drop Quick picks": the page scrolls, so the mock's cut-off bottom is only the screenshot; the nearest-dot rule and TalkBack steps cover tiny targets; Quick picks were asked for by the owner ("presets kept as quick picks").
- "Cut Grain": the owner asked for a grain control.
- "Negative margin on the tile button": the 48dp target sits in empty header space; it is the same pattern the tray already uses, and the mock measures all targets at 48dp or more.
- "Remove the open-lock mark next to Lock now": the brief asked for the mark; it is muted and not styled as a button. Flagged under "unsure".
- "Keep a Pocket Zen mark on the narrow widget": adds an element the brief did not ask for; narrow keeps its two most used actions.
- "Disabled buttons at 50% opacity hurt contrast": disabled text is exempt from 4.5:1; kept.
- "Restore button should read Replace and restart": the dialog title and body already say it replaces; Restore matches the row that opened it.
- "Empty Bookmarks page falls back to Essentials silently": that is a fallback, not a state, and the setting row still says Bookmarks; kept.
