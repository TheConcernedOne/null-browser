# Mods (Zen-style customisation): plan folder

**Status: ON HOLD. Not scheduled for v1.** Docs only: no code, no mocks, nothing approved. Written 2026-12-20 so collaborators can pick it up later. Glance, Essentials and Compact mode are separate v1 work and are not covered here.

## What this is
A plan for letting the owner customise how the app looks and behaves (themes, layout, reading, gestures) through settings and, later, shareable packs. It is not a port of desktop Zen Mods: those are CSS for the desktop browser's own interface (`SPEC.md`).

## Read in this order
| File | What it holds |
|---|---|
| `SPEC.md` | Meaning of "mods" for this app, goals and non-goals, safety model, architecture options A-D with a recommendation, unverified items, cited sources |
| `ideas/themes.md` | Accent presets; needs an owner decision on the fixed palette (M-L) |
| `ideas/layout.md` | Toolbar density and buttons, grouped layout settings (M) |
| `ideas/reading.md` | Reader font, spacing, width; per-site text size later (S-M) |
| `ideas/gestures.md` | Choose what the toolbar swipe does, builds on the merged tab swipe (S-M) |
| `ideas/other-candidates.md` | More ideas with desktop precedents, unranked |
| `PLAN.md` | Phases 0-3, file-ownership map, dependencies on v1, owner decision list D1-D8 |
| `HOW-TO-BUILD.md` | How to run it with this repo's lanes, gates, token rules and lessons loop |

## Recommendation in two lines
Typed settings first (no user code), then declarative JSON packs. Page CSS only if the owner asks, off by default; user JavaScript never.

## Evidence rules used
Every claim about desktop Zen is labelled **Verified** (page read through a summarising fetcher, URL given), **Reported** (snippet or secondhand) or **Inference**. Sources are in the table at the end of `SPEC.md`. Things we could not confirm are listed under "Unverified" there.

## Start here when the hold is lifted
1. Owner answers D1-D8 in `PLAN.md` and records them in `orchestration/DECISIONS.md`.
2. Phase 1 pieces (1a Reader options, 1b gesture action) start with a mock, as `CLAUDE.md` requires.
3. Follow `HOW-TO-BUILD.md`; claim file locks in `orchestration/STATE.md`.

## Open on this page
Line numbers (`file:line`) in the idea specs are from `master` at commit a12b374 and will drift; re-check before use.
Flag for the owner: `DESIGN.md` L115 says "no compact mode" while Compact mode is planned as separate v1 work; not changed here.
