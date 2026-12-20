# Mods: plan

Status: ON HOLD. Nothing here is scheduled for v1. Phases are ordered by risk, each ships alone. Read `SPEC.md` first (architecture options A-D, safety model, source IDs S1-S13).

## Phase 0: decisions (no code; owner)
Answer D1-D8 below, then start phase 1. Phase 0 ends with one `DECISIONS.md` entry and the mock brief for phase 1. UI work starts with a mock, a filtered mock review and owner OK (`CLAUDE.md`, UI/UX gate); this folder contains none.

## Phase 1: smallest slice (Option A, S+S)
Two independent pieces, one PR each. Merge order: 1a, then 1b (both edit `SettingsActivity.kt` and `strings.xml`):
- **1a Reader options** (`ideas/reading.md`): font family, spacing, width in Reader view. Edits `assets/extensions/reader/{reader.js,reader.css}`; options stay in the extension's own storage (D5), so no `PrefKeys.kt`. Settings row optional. Size S.
- **1b Gesture action** (`ideas/gestures.md`): turn the tab-swipe on/off switch into an action choice with migration. Size S.
Exit: CI green, `PRIVACY.md` unchanged, phone check by the owner, no new permission.

## Phase 2: look and layout (Option A, M+M)
- **2a Themes** (`ideas/themes.md`): accent presets. Only if D1 allows. Mock needed; accessibility numbers recorded.
- **2b Layout** (`ideas/layout.md`): toolbar density and buttons, a grouped "Layout" screen. Waits for the live work that locks `ZenChrome.kt`, `MainViewModel.kt`, `MainActivity.kt` to merge.
Exit: as phase 1, plus 200% font scale and tablet checked by eye.

## Phase 3: sharing and page styling (optional)
- **3a Packs** (Option B): a JSON file that sets Option A keys; export/import with a file picker; preview before apply; reset. `PRIVACY.md` already says settings go to Google Auto Backup (L90); check the wording also covers imported pack files.
- **3b Page CSS** (Option C): only if D3 is "no" and D4 is "yes". Built-in extension, per-site, off by default, `url()` blocked, size cap. Needs its own security review (Opus) before merge and a `PRIVACY.md` update.
Exit: threat-model section added to `SPEC.md` and reviewed; unit tests for the validator.

## File-ownership map
Rule: one writer per file set (`CLAUDE.md`, `AGENTS.md`). "Shared" files are edited by several ideas and by other live work, so touch them last, in small separate PRs, and record the lock in `orchestration/STATE.md`.

| Work | New files (owned) | Shared files it must edit (lock) |
|---|---|---|
| 1a Reader | none | `assets/extensions/reader/{reader.js,reader.css}` (owned by this work; `manifest.json` only if a permission or storage change comes in), `ui/settings/SettingsActivity.kt` (optional row), `res/values/strings.xml` |
| 1b Gesture | none | `prefs/PrefKeys.kt`, `ui/main/TabSwipe*.kt`, `ui/main/MainViewModel.kt` (hint), `ui/settings/{SettingsActivity,SettingsViewModel}.kt`, `MainActivity.kt` (gate), `strings.xml` |
| 2a Themes | `ui/theme/ZenAccents.kt` (name suggested) | `ui/theme/ZenTheme.kt`, `PrefKeys.kt`, `SettingsActivity.kt`, `strings.xml` |
| 2b Layout | `ui/settings/LayoutSettings.kt` (suggested) | `ui/main/ZenChrome.kt`, `MainViewModel.kt`, `MainActivity.kt`, `ui/settings/SettingsActivity.kt` (new Section), `PrefKeys.kt` |
| 3a Packs | `mods/` package (schema, validator, import/export) | `SettingsActivity.kt` (entry), `strings.xml`, `PRIVACY.md` |
| 3b Page CSS | `mods/css/`, `assets/extensions/mods/` | `gecko/Extensions.kt`, `db/ZenDatabase.kt` + migration, `db/TabDao.kt`, `PRIVACY.md` |

Shared hot spots: `SettingsActivity.kt`, `PrefKeys.kt` and `strings.xml` (every idea), `ZenChrome.kt`, `MainViewModel.kt`, `MainActivity.kt` (also locked by other live rows in `orchestration/STATE.md` "In flight" at time of writing: check it again). Owned files are disjoint across pieces; shared files are not, so two writers never edit them at once and each PR body states the merge order (phase 2: 2a before 2b; phase 3: 3a before 3b, both add a `PRIVACY.md` line). Do not touch Glance, Essentials or Compact mode files.

## Dependencies on v1 work (check each is merged before starting)
- Tab swipe (merged, `TabSwipe*.kt` exists). Its mock spec is on `origin/qol-tabswipe-mock`, not on `master` when this was written.
- Pin tabs and PBKDF2 off main thread are on `master` now (`git log origin/master`); any other live row in `STATE.md` that locks `ZenChrome.kt`, `MainViewModel.kt` or `MainActivity.kt` must merge first.
- Glance, Essentials, Compact mode (separate sessions): will reshape `ZenChrome.kt` and settings; phase 2b must start after they land.
- Licences screen and `PRIVACY.md` (PRs #20, #21): any bundled font or asset needs a licence entry; any data change needs a `PRIVACY.md` line.
- Backup rules (PR #15): decide whether mod data belongs in Auto Backup (D7).
- Release version: single source `val releaseTag` in `app/build.gradle.kts` (`docs/WORKFLOW.md` "Versions"); a mods release bumps it in its own PR.

## Decision list for the owner
| # | Decision | Default if no answer |
|---|---|---|
| D1 | May the palette change at all (accent presets)? `PRODUCT.md` L31 and `DESIGN.md` L115 say fixed. | No: skip 2a |
| D2 | Which four ideas, and in what order? (spec proposes reading, gestures, layout, themes) | As proposed |
| D3 | Is "typed settings only" (Options A+B) enough? | Yes, A+B only |
| D4 | Only if D3 is no: allow Option C on these fixed terms (per-site, off by default, no JS ever)? | No |
| D5 | Reader options stay in the extension's storage or move to DataStore (backup, Settings)? | Stay for 1a; revisit in 3a |
| D6 | May we reuse or convert Zen store themes (CC BY-NC-SA 4.0 [S6]) in an MPL 2.0 app? | No, write our own |
| D7 | Prefs already go to Google Auto Backup (`PRIVACY.md` L90). Should new mod data in the DB (3b) go too? | Yes, add a `PRIVACY.md` line |
| D8 | "Mods" as a name: keep, or call it "Customise" in the UI (the app has no store)? | "Customise" in the UI |
Also: `PRODUCT.md` L25 and `orchestration/MVP.md:47` list mods as not shipped. Moving it from "Not shipped" needs an owner edit of those lines when phase 1 starts.
