# Open-source licenses and Privacy rows: spec (mock, nothing built)

Status: mock for audit item B8 (`docs/hygiene-audit-2026-12-20.md:60-63`). Open `index.html`, `a.html`, `b.html`. Units are dp. Not run on a device. Chrome (top bar, NavRow, notes) is drawn from `SettingsActivity.kt`, not from a device screenshot. Version, engine number and copyright holders in the mock are placeholders.

## What changes in Settings > About (same in A and B)

Today (`SettingsActivity.kt:852-895`): Zen Android / version, Web engine, Check for updates (switch), button, update row, **Website** NavRow, two notes, divider, For developers.

| Item | Value |
|---|---|
| New rows | Two `NavRow`s directly after **Website** (`:884`), before the two notes. Order follows Firefox for Android, where the privacy notice sits above the licence rows. The new rows keep the existing chevron, like Website; an external-link glyph on Website and Privacy notice together is an owner decision (below). |
| Privacy notice | Title **Privacy notice** (Firefox's wording; plain "Privacy" reads like a settings screen), summary **What Zen stores and what it sends**. Tap opens `PRIVACY.md` on GitHub (`.../blob/master/PRIVACY.md`) as a new browser tab through the existing `openSettingsTab` (`:1007-1015`), the way **Website** does. No new Activity. The row ships in the same PR as `PRIVACY.md` (audit B5); until the file exists the row must not ship. |
| Open-source licenses | Title **Open-source licenses**, summary **Libraries Zen is built with**. Opens the new screen. |
| Spelling | The app uses US spelling ("Version, engine and license", `:184`), so UI copy says **licenses**. Folder and branch say "licences" as briefed. |
| Notes | The existing MPL line (`:886`, plain text) stays. It is not a link. |
| Chrome | Same as every Settings sub-screen: top bar on the ground with back arrow and Title Large, content in the 16 dp card inset 6 dp with a 1 dp hairline. Rows are the existing NavRow: min 64 dp, 16 dp / 12 dp padding, title Body Large, summary Body Medium in muted ink, chevron. No accent on titles or labels. |
| Navigation | New `Section.LICENSES` in the existing `section` state (`:197`). Not listed in the Settings home (the list is enum-driven; hide it or give the enum a flag). The `BackHandler` (`:204-210`) must send LICENSES back to ABOUT, not to the Settings home. Deep link: none. |
| TalkBack | Privacy notice: "Privacy notice. What Zen stores and what it sends. Button." plus `onClickLabel = "Open privacy page in a browser tab"` so the action is announced. Open-source licenses: "Open-source licenses. Libraries Zen is built with. Button." The back arrow is "Back" (`:244`). Screen title is a pane/heading. |
| Offline | The Licenses screen reads bundled assets and needs no network. Privacy needs the network (like Website); if the tab fails to load, the browser's error page shows. Acceptable, flagged in open decisions. |

## Shared copy (both directions)

- Intro: "Zen is open source under the Mozilla Public License 2.0. It is built on the engine and libraries below, each under its own license."
- Tests note: "Libraries used only for tests are not part of the app and are not listed."
- Text is body style, reflowing, never monospace, never horizontal scroll (no monospace exists in the app, no `FontFamily` in code). Wrapping at 200% font scale is by construction; unverified on a device.
- Coverage the page must show (audit B8 fix list): everything in `NOTICE.md` plus **Readability** (Apache-2.0, Arc90, `assets/extensions/reader/Readability.js:1-5`) and **RxJava 3** (`app/build.gradle.kts:188`, pulled by `compose runtime-rxjava3`). Readability-readerable.js and reader.js carry MPL-2.0 headers (`:1-2`, `:1-3`): they are Mozilla code covered by the project's own MPL.
- Audit correction: the audit places the Apache header at `Readability-readerable.js:7-9`; it is at `Readability.js:1-5` (code digest, this session).
- Open question for the build, not the mock: `kotlinx-coroutines-play-services` (`app/build.gradle.kts:146`) pulls Google Play services Tasks, whose licence is not Apache-2.0. Check what ships; if nothing uses it, dropping it (audit S8) removes the question.

## Direction A: one page from NOTICE.md

- Screen: top bar "Open-source licenses". One scrolling page: intro; **GeckoView, the web engine** with a **Gecko source code** link (48 dp target); **Libraries** as a two-column list (name left, license right, optional one-line note under the name, 48 dp rows, hairline dividers); tests note; **License texts** with two rows (**Apache License 2.0**, **Mozilla Public License 2.0**, chevron); **Design** note. Section titles are Title Medium ink, `heading()` semantics.
- Large font: from font scale 1.15 the license id drops under the name (one column) so nothing collides (`LocalDensity.current.fontScale`, no new layout dependency). Shown in the 130% frame.
- Long text: a license-text row opens a page of its own (same screen as B's), titled with the license name, "Used by N libraries in Zen.", then the text as **one text block** so TalkBack reads it by line or paragraph, not as dozens of stops. Page scrolls, no inner scroller. Back returns to the same scroll position. (First version had inline expanders; the audit pointed at scroll fatigue and TalkBack traversal, so they became rows.)
- Source of truth: `NOTICE.md` at the repo root (README links it, `README.md:79`). The app asset `app/src/main/assets/legal/NOTICE.md` is a copy; a unit test asserts the two files are byte-equal. The two long license texts are separate assets (`legal/Apache-2.0.txt`, `legal/MPL-2.0.txt`), not appended to NOTICE.md, so the GitHub file stays short; `LICENSE` already has the MPL text.
- Rendering: a minimal markdown subset (headings, paragraphs, pipe table rows to two-column rows, autolinks `<https://...>`, relative links to files as plain text). About 80 lines in one composable file. No dependency.
- Keeping it in sync: edit NOTICE.md only. A second unit test reads `app/build.gradle.kts` and fails if an `implementation(` group is missing from an allow-list mapped to NOTICE rows (so adding a library without a NOTICE row fails the area test).
- TalkBack: each library row is one stop ("OkHttp. Apache-2.0"); license rows are buttons ("Apache License 2.0. Button."); section titles are heading stops, so headings navigation jumps GeckoView / Libraries / License texts / Design.
- Cost: lowest. Files: `SettingsActivity.kt` (two rows, one section, back handling), new `ui/settings/LicensesScreen.kt`, `assets/legal/NOTICE.md` (copy), `assets/legal/Apache-2.0.txt` and `MPL-2.0.txt`, `NOTICE.md` (two rows), one test file. The text page is a second level (`LICENSE_TEXT`) shared with B.

## Direction B: list, tap to expand

- Screen: top bar "Open-source licenses". Intro note, then an alphabetical list of 11 rows (AndroidX, Coil, Dagger and Hilt, GeckoView, Gson, Jetpack Compose and Material 3, Kotlin and kotlinx, Material Components for Android, OkHttp, Readability, RxJava 3). Row: title Body Large, summary "License id . holder" Body Medium muted, chevron that turns 180 degrees. Row min 64 dp.
- Expand: tap opens one row at a time (accordion; opening another closes it). Open row sits on the 6% ink layer (accent 5.1:1, muted ink 6.5:1 on it, computed). Content: copyright line in muted ink, optional note, **Project page** (link, opens a browser tab, accent ink with external icon; TalkBack label "OkHttp project page"), **<License> text** (button, chevron). Both are 48 dp targets.
- License text page: its own screen titled with the license name, "Used by N libraries in Zen.", then the text. Back returns to the list with the row still open and focus on it. A footer repeats the tests note and the Design note. One page per license id, shared.
- Source of truth: `app/src/main/assets/legal/licenses.json` (`id, name, license, holder, copyright, url, note`) and `legal/Apache-2.0.txt`, `legal/MPL-2.0.txt`. Parsed with Gson (already a dependency). `NOTICE.md` still has to list the same libraries for GitHub readers, so there are two lists to keep in step unless NOTICE.md is generated from the JSON (a Gradle task: more build risk).
- Keeping it in sync: the build.gradle coverage test as in A, plus a test that every NOTICE.md library name appears in the JSON.
- TalkBack: row = one stop with expanded state ("OkHttp. Apache-2.0, Square, Inc. Expanded. Button."); project page is a link, license text is a button.
- Cost: medium. New back-stack level inside the section (`LICENSE_TEXT`), expand state, JSON model and parse, two more assets. Files: as A plus `licenses.json` and two text files.

## Recommendation

**A.** The legal duty is "ship the license text and notices with the binary". A does that from one file the repo already has, adds the fewest moving parts, shows every library in one glance (11 rows is one and a half screens), and reaches the Apache text in two taps. B gives a nicer per-library detail, but only to show a copyright line and a link; that detail is not worth a second data file for 11 entries. If the library list grows past about 25, revisit B (or add search).

## Research (Haiku digests, cited)

- Firefox for Android (Fenix): About rows in code order are What's new, Support, Crashes, **Privacy notice**, Know your rights, **Licensing information** (opens `about:license` in a browser tab), **Other open source libraries** (in-app list). The in-app list is one sorted `ListView`; tapping a name opens a dialog with the licence text; no search, no expand, no link-out. Data is generated with Google's oss-licenses-plugin (`R.raw.third_party_licenses`, `..._metadata`). Sources: `firefox-android` `AboutFragment.kt`, `AboutLibrariesFragment.kt`, `nav_graph.xml` (raw.githubusercontent.com).
- Brave, Signal, Chrome Android: menu path, label and list format **not confirmed** (searches found no primary source). Signal's `app/build.gradle.kts` applies a custom `licenses` plugin; its output UI is unconfirmed. Chromium `about_credits_entry.tmpl` has a per-entry toggle and homepage link, but whether Chrome Android uses it is unconfirmed. These apps were therefore not used as evidence.
- Pattern taken from the one confirmed source: Privacy above licences; an in-app list or page for third-party code; licence text reached by a tap; no search for a short list.
- Not taken: a generator plugin (oss-licenses-plugin, AboutLibraries). Both would change the Gradle plugin set, which `AGENTS.md` rule 3 forbids without approval.

## Build risk

| Risk | A | B |
|---|---|---|
| New dependency or plugin | None | None |
| Gradle change | None (asset is a committed copy, equality test) | None (JSON committed) |
| Parser bug on NOTICE.md (links, tables) | Real: the renderer must handle the table and `<https://...>` forms; tested with the real file | None (JSON) |
| Drift between GitHub list and in-app list | Impossible (same file) | Possible; two tests mitigate |
| Back-stack depth | One level | Two levels |
| Test needs | Robolectric not needed; two plain JVM tests | Same |
| Gradle runs | Area tests only, from the owner's Terminal panel (Gradle fails in Claude shells) | Same |
| APK size | About +20 KB | About +20 KB |

## Open decisions for the owner

1. A or B (recommend A).
2. The Privacy row opens a GitHub page in a browser tab. Alternative: bundle PRIVACY.md and render it in-app (works offline; same renderer as A, so cheap to add later).
3. Keep **License texts** (Apache, MPL) at the end of the page (A) or link out to apache.org / mozilla.org only. In-app text is safer for offline and for the Apache redistribution clause.
4. Whether to drop `kotlinx-coroutines-play-services` and `runtime-rxjava3` first (audit S8) so fewer entries need notices.

## Audit notes (Gemini via `agy`, one pass, six PNGs; filtered)

Model: agy default (Gemini). It read `A-flow-{dark,light}`, `B-flow-{dark,light}`, `A-ctx-dark`, `B-ctx-light`. 11 findings; its recommendation was **B**. Mine stays **A**, after changing A to answer its main objection (below).

| # | Finding | Decision |
|---|---|---|
| 1 | B expanded links cramped, need 48 dp | Ignored as stated: links were already 48 dp (`min-height:48`). Kept as a rule in the spec. |
| 2 | Privacy / Website use a chevron but open a browser tab; bare "Privacy" reads like settings | **Kept in part.** Renamed to **Privacy notice**. Chevron kept (matches existing Website row); external glyph on both rows is an owner decision. Bundling PRIVACY.md in-app stays open decision 2. |
| 3 | Two "Check for updates" labels, cramped text button | Pre-existing, out of scope. Follow-up for the owner (small, separate PR). |
| 4 | A: inline full license text, scroll fatigue, TalkBack traversal | **Kept.** A's expanders became rows that open a shared text page (one text block). This removes A's weak point and makes A and B differ only in the library list. |
| 5 | Bottom fade scrim hides text, no scroll cue | **Kept.** Fade removed from all frames; it is not in DESIGN.md. |
| 6 | A two-column rows collide at 150-200% font | **Kept.** License id stacks under the name from font scale 1.15; 130% frame added (both directions). |
| 7 | Parity: B lacks Design note; copyright too loud; A lacks per-library copyright | **Kept in part.** Design note added to B footer, copyright in muted ink. A keeps NOTICE.md's own columns (name, license); per-library copyright lines can be added to NOTICE.md rows later. Not decided here. |
| 8 | B TalkBack: link context, raw URL on GeckoView, focus on Back | **Kept in part.** "OkHttp project page" label, GeckoView raw URL dropped, focus restored on Back. Ignored: "Double tap to collapse" hint text (TalkBack adds it from expanded state) and heading semantics on every license section number (one text block is better). |
| 9 | Dark card barely separates; light expanded fill contrast | Ignored for the card (the shared ground/card tokens are DESIGN.md's). Contrast computed: accent on expanded row 5.1:1 (light), 7.3:1 (dark); muted ink 6.5:1 / 6.1:1. Gemini's #E3DCD8 fill is not what the mock uses. |
| 10 | About card under-chunked, `For developers` ambiguous | Pre-existing, out of scope. |
| 11 | A headings flat, Gecko link target | Ignored: section titles are Title Medium per DESIGN.md; link is 48 dp. |

Gemini's own argument for B (font scaling, long text) was answered in A by items 4 and 6. What still favours B: per-library copyright and project links in the app. What still favours A: one file, no drift, no JSON, about 40 fewer lines.

## Not verified

- Nothing on a device: real 360 dp width (the owner's phone), 200% font scale, TalkBack speech, scroll feel, GeckoView tab opening for the Privacy row.
- Copyright holders and project URLs in the mock list are best-effort, not copied from each project's NOTICE. Confirm at build.
- Only one Gemini pass; fixes made after it were not re-audited. Frames were checked by eye.
- agy's last answer was cut off in its middle section (findings 8 to 11 were read; its recommendation paragraph was read in full).
