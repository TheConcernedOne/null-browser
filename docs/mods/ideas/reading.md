# Idea: Reading

Size: **S** (reader options) to **M** (per-site text size/zoom). Status: not scheduled. Sources S1-S13 are in `../SPEC.md`.

## User story
As the owner, I want articles to read the way I like: my font size, line spacing, width and background, remembered, in Reader view and (later) on normal pages.

## Desktop-Zen precedent
- Zen has a "Toggle Reader Mode" shortcut and zoom shortcuts [S9] (Verified as text on the shortcuts page). No reader appearance settings were found in the docs pages read.
- A registry mod "Tab Text Size" changes tab, folder and workspace text size, not page reading (listing text only) [S1] (Reported). No reading-focused mod was found on page 1 of 7 of the registry.
- Zen mods can carry options of type checkbox/dropdown/string [S4] (Verified): the pattern for a "font family" dropdown and a "width" choice. Precedent for the feature itself is thin; this idea is mostly from this app's own Reader.

## Feasible on Android / GeckoView
- **Reader view (best fit).** Built-in extension `assets/extensions/reader/` (`manifest.json`, `reader.js`, `reader.css`, Readability). Launched from the menu (`ui/main/ZenChrome.kt:684`), state via `gecko/ReaderView.kt:102-111`. Today: theme auto/light/sepia/dark, font size 16-32 default 20, saved in `browser.storage.local` key `readerPreferences` (`reader.js:14-20,45`); toolbar has A-/A+ and a theme select (`reader.js:111-124`). Font family and line height are fixed (Georgia/Noto Serif, 1.65: `reader.css:45`); no width control. Adding font family, line height and width means editing `reader.js`/`reader.css` and the preferences object only (S).
- **Normal pages.** Gecko font scale exists: automatic size adjustment and `fontSizeFactor` 50-200, default 100 (`gecko/EngineSettings.kt:102-103,120-121,129-130`); zoom toggle `:104,122`. These are global; there is no per-site override today (none found). Per-site would need a Room table or Gecko site prefs (M, not verified in Gecko 162).
- **Forced reader styling on all pages:** would be page CSS injection, i.e. Option C in `SPEC.md`; not part of the first slice.

## Data / storage
Reader options stay in the extension's `browser.storage.local` (Gecko profile, not DataStore, so not in Auto Backup: Inference, `backup_rules.xml:4-8` and `data_extraction_rules.xml:6-15` list only DB, prefs and identity). Phase 1a keeps it there (`PLAN.md` D5). Moving them to DataStore (so they back up and Settings can show them) needs `PrefKeys.kt`, a settings flow and a way to pass values to the extension via `gecko/ReaderView.kt`: later, not 1a (D5). Per-site text size, if built: new Room table `site_text` (host, scale), schema export and migration required.

## UI entry points (words and ASCII; mock first)
```
Reader toolbar:   [A-] [A+]  [Aa v]  [Theme: Auto v]
Aa panel:   Font    (o) Serif ( ) Sans ( ) Mono
            Spacing ( ) Tight (o) Normal ( ) Loose
            Width   ( ) Narrow (o) Medium ( ) Wide
(optional, later) Settings > Accessibility:  Reader defaults (same rows) + "Reset"
```

## Risks
- Security: reader runs a content script on http/https pages (`manifest.json:10-16`); new options are strings from a fixed list, never CSS text from the user. Validate the stored object on read.
- Performance: negligible; Readability already runs on demand.
- Privacy: storage is on device; per-site text size would store visited hosts in the DB, so it must be excluded in private tabs and cleared by "Clear data" (`PRIVACY.md` L27). Not changed by option-only work.
- Accessibility: gains here. Font steps must respect system font scale; keep contrast of sepia and dark themes >= 4.5:1.
- Bundled fonts would need a licence entry in `NOTICE.md` and the licences screen (PR #20 area); prefer system font families.

## Acceptance criteria
1. Reader offers font family (serif/sans/mono), spacing (3 steps) and width (3 steps) next to the existing size and theme; defaults equal today's look.
2. Choices persist across restart; "Reset" restores defaults.
3. A corrupt or old `readerPreferences` object loads defaults and does not crash (unit or script test).
4. Contrast checked for every theme/option combination at 360 dp and 200% font scale; numbers recorded.
5. No new permission, no new network call, no font download; `PRIVACY.md` unchanged.
6. If per-site text size ships: nothing stored from private tabs; cleared with browsing data.
