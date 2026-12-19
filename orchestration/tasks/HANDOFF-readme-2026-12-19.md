# Handoff: readme (2026-12-19)
Budget: wave1-readme | lead Sonnet 5.5 | plan: 4 stages, 5 subagents (haiku 3, sonnet 0, opus 1) | stop at: ~60 tool calls or PR open | actual: ~35 tool calls, 3 subagents (haiku 2, opus 1), 1 Opus review loop, no fix loop 2
## Done
- README.md rewritten in the CuRate structure (header, honest badges, hero, 3-step table, features, not-here, install, build, layout, docs, contributing, license, credits). Stale "extensions absent" fixed; extensions, uBlock, passwords, Firefox import, translations, reader, PiP, update check added; website link in header and body.
- docs/readme/: hero.png (1200x600) and step1-3.png (390x780), blurred background with "Placeholder / Coming Soon". Generated with PIL, script not committed.
- SettingsActivity.kt: "Website" NavRow in AboutSettings, opens the site in a new tab via existing `openSettingsTab`; `private const val WEBSITE_URL`. About text in that file is hard-coded, so no strings.xml entry was added (strings.xml has no About keys, no `values-*` locale folders).
- PRODUCT.md: fixed rename line (vs DECISIONS 2026-12-16), bookmarks "not in v0.1" line, and "no store release" wording.
## Verified
- External links (site, zen-browser.app, zen desktop repo, geckoview docs, uBlock, releases page, 5 shields badges) all HTTP 200 via curl; relative paths and images exist; grep for local paths/emails in README and PRODUCT: none.
- Opus review: SHIP after one wording fix (privacy sentence), plus layout list and image size trims; all applied.
## Not done / not verified
- Kotlin change NOT compiled, unit tests NOT run: this machine has no `gradle-wrapper.jar`, no Gradle 9.8.1 distribution, no JDK 21 (only 17), no dependency cache. Compile checked by eye and by Opus (NavRow signature matches, name unused elsewhere). No test covers AboutSettings.
- Not checked on a device. Screenshots are placeholders. GitHub About homepage field not set (needs admin).
- `orchestration/STATE.md` not edited, to avoid conflicts with the two parallel Wave 1 sessions; the lead should add one line.
## Next
- Lead: run `verify-build.ps1` once for the wave (covers the About row), then merge.
- Owner: replace docs/readme/*.png with real screenshots (same file names, widths 900 and 260 in README).
## Open decisions for the owner
- Set the GitHub homepage to https://zen-android.j4515415.workers.dev/ (ask TheConcernedOne; lexxmodelo lacks admin).
## Lessons
- Fresh worktrees lack `gradle-wrapper.jar` (gitignored) and a Gradle/JDK 21 install on this PC; sessions cannot compile here.
