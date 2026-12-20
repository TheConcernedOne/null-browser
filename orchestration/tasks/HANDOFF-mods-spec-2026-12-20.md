# Handoff: mods-spec (2026-12-20)
Budget: mods-spec | lead sonnet 5.5 | plan: 3 stages, 6 subagents (haiku 4, sonnet 0, opus 1) | stop at: ~60 tool calls or a stage | actual: ~35 lead tool calls, 6 subagents (haiku 3 + 2 web-fetch + opus 1), 1 Opus fix loop; within plan
## Done
- `docs/mods/`: README (ON HOLD index), SPEC (meaning, goals, safety model, options A-D, sources S1-S13, unverified list), PLAN (phases 0-3, ownership map, D1-D8), HOW-TO-BUILD, `ideas/{themes,layout,reading,gestures,other-candidates}.md`. Docs only, no app code, no mocks.
- Opus review: 5 high, 7 medium findings (wrong cites, "disjoint" claim, D5 vs 1a scope, merger wording); all fixed in one loop. Second loop not run (fixes were citations and wording).
## Verified
- `git ls-remote origin` / `git log origin/master`: lessons-loop skill and `LESSONS.md` merged in PR #23 (a12b374); HOW-TO-BUILD says so.
- Line counts: README 33, ideas 17-49 lines. Spot-checked cites by Opus and by grep (SettingsActivity, EngineSettings, Extensions, ZenChrome).
## Not done / not verified
- External Zen pages were read through a summarising fetcher, not raw HTML; quotes are "verified by summary". Mod file layout, JS policy, local storage and enable/update mechanics, privileges, human review: not found in docs (SPEC "Unverified").
- Registry: only page 1 of 7 of the listing; no gesture or reading mod found; detail pages not opened.
- `file:line` cites will drift. Tab swipe spec is only on `origin/qol-tabswipe-mock`, not `master`.
- STATE.md not edited (docs-only PR; avoids conflicts with other rows).
- No Gradle, no tests (docs only).
## Next
- Owner answers D1-D8 in `docs/mods/PLAN.md`; then phase 1 (1a Reader options, 1b gesture action) starts with a mock.
## Open decisions for the owner
- D1 palette change, D3/D4 typed-only vs page CSS, D5 reader storage, D6 store-theme licence (CC BY-NC-SA), D8 name ("Mods" vs "Customise"). Also: DESIGN.md L115 says "no compact mode" but Compact mode is planned.
## Lessons (optional, one line each)
- Skipped: no incident with evidence. Candidate (unverified): subagent web digests overstate "Verified"; the Opus reviewer caught label mismatches (S1). metrics: budget ~1x plan, review findings 5/7/6 (h/m/l), interventions 0, overlaps n/a.
