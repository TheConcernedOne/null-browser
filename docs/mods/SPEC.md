# Mods: spec

Status: ON HOLD, not scheduled for v1. Docs only; nothing here is built, mocked or approved. Written 2026-12-20.
Evidence labels: **Verified** (page read through a summarising fetcher, URL given), **Reported** (snippet, forum or secondhand), **Inference** (our reasoning). Code claims cite `file:line` under `JB` = `app/src/main/java/app/zen/browser/`.

## What "mods" means here

On desktop, Zen "Mods" are community plugins and themes installed from a store [S1]. This app is an unofficial Android port with its own look, so "mods" means: **user-chosen customisations of how the app looks and behaves, kept on the device, installed without a rebuild.** It does not mean running desktop Zen mods. Desktop mods style Firefox's own interface through CSS (`userChrome.css`) [S2]; this app's interface is Jetpack Compose, not Gecko chrome, so that CSS has nothing to attach to (Inference, from `ui/` being Compose and `gecko/` only hosting the page view). Zen says it has no plans for a mobile version [S7], so there is no official Android mod format to follow.

## Goals
1. Let one person tune four areas: themes, layout, reading, gestures (`ideas/`).
2. Keep the privacy claims in `PRIVACY.md` true: no account, no telemetry, no new network calls by default.
3. Keep PRODUCT.md rules: the page is the hero, nothing hidden, every flow keeps working (`PRODUCT.md` L38-41), no gesture as the only route (`DESIGN.md` L205).
4. Smallest useful slice first; each phase ships alone.

## Non-goals
- Running desktop Zen mods or the Zen Mods store inside the app (see "Not feasible" below).
- User JavaScript anywhere, in the app UI or in pages (see safety model).
- A public mod marketplace, accounts, sync, ratings.
- Anything in Glance, Essentials or Compact mode (separate v1 work).
- Changing the fixed palette by default: `PRODUCT.md` L31 and `DESIGN.md` L115 say the palette is fixed and Material You is off. Themes are therefore an owner decision (`PLAN.md`, D1).

## Fit with current code (all Inference unless a cite is given)
| Area | What exists | Gap |
|---|---|---|
| Add-ons | GeckoView WebExtensions. One built-in, Zen Reader (`gecko/ReaderView.kt:20`). User installs are AMO-only (`gecko/ExtensionState.kt:15-20`, `gecko/Extensions.kt:305-309`). Update and optional-permission prompts are always denied (`gecko/Extensions.kt:120-132`). | No user CSS/JS facility (grep of `JB` found no `registerContentScript` or `evaluateJavascript`). |
| Scaffolding | Unused Room entities `Mod` (css, js, matches) and `Boost` (css) (`model/Tab.kt:96-122`), DAOs at `db/TabDao.kt:202,223`; MVP lists mods and boosts as "Not planned" (`orchestration/MVP.md:47`). | Unused; schema is a starting point, not a decision. Mod has a `js` field we would not use. |
| Theme | `ZenTheme.kt` with light/dark/system only (`ui/theme/ZenTheme.kt:126-135`), no accent setting; `PALETTE` key "zen"/"dynamic" declared but never read (`prefs/PrefKeys.kt:24-25`). | Accent and palette choice would be new. |
| Settings | One `SettingsActivity.kt` with a `Section` enum (:175); DataStore `zen_preferences`; every shown key must be consumed (`PrefKeys.kt:7-10`). | A "Customise" section is new. |
| Backup | Auto Backup includes DataStore prefs and the DB, minus logins and passcode (`res/xml/backup_rules.xml:4-8` for Android 11 and older, `res/xml/data_extraction_rules.xml:6-15` for 12+, `backup/DbBackup.kt:117-121`). | Mod data would be backed up to Google by default; `PRIVACY.md` must say so. |

## Safety model
Rule: **mods are data, not code.** A mod can set values the app already understands and, in the last phase, add page CSS. It cannot run JavaScript, request add-on permissions, or reach the network.
1. **Typed options only** (phases 1-2): fixed keys, validated ranges, clamped on read. Unknown keys are ignored. Same idea as Zen's `preferences.json`, whose types are checkbox, dropdown and string [S4].
2. **Page CSS** (phase 3, optional): off by default; per-site match patterns; applied through a built-in extension like Reader, with only the `<style>` text we generate. CSS cannot run script, but it can hide content, fake UI or leak via `url()` requests (Inference). Mitigations: block `url()`, `@import`, `@font-face` remote sources; size cap; show the CSS before it is saved; never apply on the private-passcode screen, settings or about: pages; off in private tabs unless the user turns it on (matches add-on gating in `gecko/Extensions.kt:233-235`).
3. **No auto-update, no remote fetch of mods.** Import is from a file the user picks (like the Firefox import, `PRIVACY.md` L29). Nothing is fetched on a schedule, so the PRIVACY "leaves the device" list does not grow (Inference; confirm per phase).
4. **Review of imported packs:** a pack shows its keys and values in plain words before it is applied; one-tap "reset all mods" always visible.
5. **Desktop comparison:** Zen requires mods to be open source with "no malicious code", checked by a bot; removal is at the dev team's discretion [S5]. The FAQ warns "By editing you could break the browser" [S7]. We found no statement about what privileges mods run with (not found, see "Unverified"). Our model is stricter by construction: no code.
6. **Licence:** store themes are CC BY-NC-SA 4.0 [S6]. Bundling or converting them into this MPL 2.0 app is a licence question for the owner (D6), not something we assume is allowed.

## Architecture options
| | Option | Size | Safety | Verdict |
|---|---|---|---|---|
| A | **First-party typed tweaks.** New "Customise" settings section; each idea is a few DataStore keys the app reads. No files, no import. | S-M | Highest: no user code or content | Phase 1-2 |
| B | **Declarative mod packs.** A JSON file (our schema, loosely modelled on Zen's preferences types [S4]) that sets Option A keys in one go. Export/import via file picker. | M | High: still only typed keys | Phase 3a |
| C | **Page CSS via built-in WebExtension.** Reader-style extension injects per-site CSS from the `Boost`/`Mod` table. | L | Medium: see safety model item 2 | Phase 3b, optional, owner call (D4) |
| D | **Run Zen store mods.** Install desktop mods as-is. | - | - | **Not feasible** (below) |

**Recommendation: A first, then B; C only if the owner wants per-site page styling.** A delivers the four liked ideas with no new attack surface. B adds sharing without code. C reuses the existing extension machinery but is the only option that needs a security review of its own.

Not feasible (D): desktop mods are CSS for Firefox's desktop chrome [S2]; this app has no such chrome (Inference). Store file layout (names like `theme.json` and `chrome.css` are Inference from memory, unverified) and JS policy are not documented on the pages we read (see below), so we could not even specify a converter.

## Unverified (could not confirm; do not rely on)
- Where Zen stores installed mods locally, and how enable/disable/update works: not in the docs pages read.
- Whether store mods may contain JavaScript: submission guidelines [S5] and preferences docs [S4] say nothing either way.
- Mod file layout (`theme.json`, `chrome.css`, `readme.md`): not on any page read. Only `preferences.json` is documented [S4].
- Any statement on mod privileges or human review: none found; the only documented review is a bot [S5].
- Mod export/import as JSON: Reported only, a bot-answered discussion [S12].
- Where store mods live now: the theme-store repo is archived [S6]; the registry page still lists mods [S1] (77 items on the day read).
- Gesture or reading mods: none found in page 1 of 7 of the registry listing; later pages and detail pages not opened.
- Fetches went through a summarising reader, so quotes are verified "by summary", not against raw HTML.

## Sources (read 2026-12-20)
| ID | URL | Used for | Status |
|---|---|---|---|
| S1 | https://zen-browser.app/mods | "community-made plugins and themes"; listing, sort, 77 items | Verified (listing page 1 only; detail pages not opened; mod descriptions are Reported) |
| S2 | https://docs.zen-browser.app/guides/live-editing | `userChrome.css` in profile `chrome` folder; needs `toolkit.legacyUserProfileCustomizations.stylesheets` | Verified |
| S3 | https://docs.zen-browser.app/themes-store/themes-marketplace | Install = click mod in registry, then Install | Verified |
| S4 | https://docs.zen-browser.app/themes-store/themes-marketplace-preferences | `preferences.json` fields (property, label, type, options, defaultValue, disabledOn, placeholder); CSS via `-moz-pref` and `var(--mod-...)` | Verified |
| S5 | https://docs.zen-browser.app/themes-store/themes-marketplace-submission-guidelines | open source, no malicious code, bot analysis, removal rule | Verified |
| S6 | https://github.com/zen-browser/theme-store | archived 2026-07-23; themes CC BY-NC-SA 4.0; repo MIT | Verified |
| S7 | https://docs.zen-browser.app/faq | "By editing you could break the browser"; no mobile plans | Verified |
| S8 | https://docs.zen-browser.app/user-manual/compact-mode | hide sidebar/toolbar/both; "Tabs on the right" | Verified |
| S9 | https://docs.zen-browser.app/user-manual/shortcuts | editable shortcuts; Reader Mode, zoom, sidebar width shortcuts | Verified |
| S10 | https://github.com/zen-browser/desktop/releases | 1.27.1b "Restoring a backup now keeps your mods, Boosts, Live Folders..."; 1.24.3b mods perf on new windows; a trackpad/mouse swipe fix (version not re-checked); 1.24.1b theme grain | Verified |
| S11 | https://github.com/zen-browser/desktop/issues/7022 , /16118 , /16674 | issue titles only (bodies not read) | Verified (titles) |
| S12 | https://github.com/zen-browser/desktop/discussions/9240 | mod export/import JSON | Reported |
| S13 | `docs/design/tabswipe-mock/SPEC.md` on `origin/qol-tabswipe-mock` | Vivaldi/Firefox/Chrome toolbar swipe notes | Reported (secondhand) |
