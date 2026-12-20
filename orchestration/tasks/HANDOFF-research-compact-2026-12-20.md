# Handoff: research-compact (2026-12-20)
Budget: research-compact | lead sonnet | plan: 4 stages, 6 subagents (haiku 5, sonnet 0, opus 1) | stop at: ~60 tool calls or the PR | actual: ~30 lead tool calls; 8 haiku (5 digests + 2 gap-fills + 1 inside web-fetch use), 1 opus; stages as planned; no overrun (digests came back long because of web fetching)

## Done
- `docs/research/compact-mode-2026-12-20.md`: desktop Zen Compact mode (docs + `ZenCompactMode.mjs` + issues + release notes), mobile analogues, what this app already has (file:line), GeckoView API check, UX principles, 3 candidate designs with ASCII wireframes, recommendation (Design C), open decisions, what to mock next.
- Opus review: repo cites all confirmed; ~15 wording/attribution findings fixed (loop 1 only).

## Verified
- Repo lines spot-checked by me and re-read by the Opus reviewer. No build, no tests, no device (docs only; Gradle cannot run in Claude shells).

## Not done / not verified
- Desktop: introduction release of Compact mode; pref YAML defaults (404); current toggle shortcut (Zen docs contradict each other).
- Firefox Android / Safari / Chrome menu paths, Kiwi, Arc Search toolbar behaviour: no source read.
- GeckoView 162 docs (read 164-central). 200 dp gesture-exclusion cap. Hoober 2017 article.
- The finger-up swipe reveal vs reading scroll behaviour is code-reading only; test on a phone before the mock.

## Next
- Owner answers the open decisions in section 10, then a mock session (3 states x top/bottom x IME x TalkBack), filtered `agy` review, owner OK, then build (size M).

## Open decisions for the owner
- See section 10 of the doc (10 questions; the main ones: default for new installs, naming, reveal gesture direction, peek handle, TalkBack fallback).

## Lessons
- Candidate, evidence is in this PR's review: the repo had a "Hide toolbar while scrolling" switch that is inert under the default "Full-screen browsing"; a user-visible setting pair needs one owner of the state. Not written to LESSONS.md (single incident, product not process).
- metrics: budget actual/plan ~1.0x | review findings 0 high / 2 med (wrong: contradiction, missed existing reduce-motion; wrong quote/date) / ~13 low | interventions 1 (lessons-loop message) | overlaps 0
