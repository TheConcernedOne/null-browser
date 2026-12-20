# MIGRATION: small steps, v1.0.0 first

Size: S = under 1 hour of work, M = a few hours, L = a day or more. Every phase is docs, scripts and skills only; no app code. Gradle is not needed (and cannot run in Claude shells); CI runs the unit tests on each PR anyway.

## Order relative to v1.0.0
**Before the v1 tag: Phase 0 only**, plus the zero-file pilot of the decision rule (ANALYSIS 6) and the owner's own global trimming (README decision 1).
**Do NOT before v1:**
- edit `CLAUDE.md`, `AGENTS.md` or any skill: every live worker session loads them at start, and changing rules mid-wave is how a wave drifts (inference; related: L-003 on parallel overlaps);
- rename skills, move `docs/WORKFLOW.md` sections, or add `.claude/agents/`;
- build the `release` skill: v1.0.0 uses the existing WORKFLOW 8 and 10 checklist, which shipped v0.6 and v0.6.1;
- merge parallel builder sessions into one main session during the release wave: separate worktrees are the throughput.
If Phase 0 slips, drop it; it must never block the tag.

## Phase 0: measure (S, before v1 allowed)
- Files: `orchestration/bin/measure-startup.ps1` (prints sizes and types only, never transcript text), `orchestration/evals/tasks.md`. No behaviour change, no sessions. The baseline runs (20 sessions) wait until after the tag so they do not compete with v1 for the 5-hour window and the 3-session cap; they land in `orchestration/evals/RESULTS.md`.
- Steps: script reads one transcript and prints start bytes by attachment type and trigger bytes by skill; write E1-E10 inputs.
- Also measure: does `disable-model-invocation: true` remove a skill from the listing (test with a throwaway skill in a scratch folder, not in the repo).
- Owner decisions: none required (README decisions 1 and 5 are independent).
- Rollback: delete the three paths. Output: a baseline table; the numbers in ANALYSIS 3 become re-checkable.

## Phase 1: slim the router (S-M, after the v1 tag)
- Files: `CLAUDE.md` only. Delete only text that is a verbatim duplicate of `AGENTS.md` or WORKFLOW (the Lanes list) and add the three named routines. Lines found only in `CLAUDE.md` (steps 1-3, "Inspired by X", the `Get-Process java` wait, the RUNS pointer) stay until their skill ships (2b `token-budget`/`brief-worker`, 2d `mock-first`); the 1,500 B target is reached after 2d.
- Do **not** touch `AGENTS.md` here: its git and PR paragraph moves only after `ship-pr` exists (Phase 2a), otherwise a rule would be deleted before its new home exists.
- `docs/WORKFLOW.md` stays as rationale; sections 6, 7, 8, 10 move into skill references only when their skill ships (one move per PR, a pointer left behind).
- Also here: `STATE.md` In-flight table is cut to live rows only; finished rows go to `archive/` (it listed merged PRs #19 and #22 as open).
- Rollback: `git revert` the PR. Verify with `measure-startup.ps1`: `CLAUDE.md` + `AGENTS.md` bytes go down at each step and reach <= 5,300 B (1,500 + 3,800) after 2d.

## Phase 2: skills, one small PR each (M each, after v1; each with its E-rows and `review-gate`)
Order by repeat count and risk:
| Step | Skill / script | Files | Why this slot | Rollback |
|---|---|---|---|---|
| 2a | `ship-pr` + `pr-preflight.ps1` (+ `gh-as.ps1` if approved) | `.claude/skills/ship-pr/`, `orchestration/bin/`, then slim `AGENTS.md` rule 6 and WORKFLOW 7 | PR hygiene is job #1 and the identity/account failures hit 4 notes | revert; AGENTS.md keeps the 2-line invariant meanwhile |
| 2b | `brief-worker` + `state-brief.ps1` | skill (with its brief template), 1 script, `TEMPLATE.md` trimmed | biggest boilerplate (about 2 KB of an 8.7 KB brief; STATE read 8.7 KB) | revert; old template stays valid |
| 2c | `review-gate` shrink + `references/checklist.md` (+ optional `.claude/agents/reviewer.md`) | skill, WORKFLOW 6 pointer | already used every PR; low risk | revert |
| 2d | `mock-first` | skill + `references/audit-prompt.md`; `CLAUDE.md` gate paragraph already points here | UI work resumes after v1 | revert |
| 2e | `release` (manual) + `release-preflight.ps1` | skill, script, WORKFLOW 8 and 10 pointer | first used for v1.1; built after v1.0.0 so it can be tested on the real v1.0.0 numbers | revert; WORKFLOW checklist remains until the skill passes E3 |
| 2f | `lessons-loop` split, `handoff` one-call lessons step | two skills | trims 5 KB body to ~1.5 KB; lower priority | revert |
| 2g | `skills-lint.ps1` (+ optional CI step) | script, maybe `.github/workflows/ci.yml` | add early if skills multiply; adding a CI step is an owner decision | remove the step |
Rule per PR: after merging each skill, **delete** the text it replaced from `AGENTS.md`/WORKFLOW in the same PR, or net bytes rise. Stop after 2c if the E-rows do not improve on baseline (EVALS 4 whole-plan stop).

## Phase 3: retire per-session boilerplate (S, after 2a-2c have run for a week)
- Lead uses the `brief-worker` template for every worker; the long hand-written brief ends. Brief <= 2,000 B.
- The lead starts tasks with `state-brief.ps1` and ends with `handoff`, which owns the STATE rows.
- First monthly prune (EVALS 5). Record the new numbers in `LESSONS.md` metrics.
- Rollback: briefs may always be written by hand; nothing depends on the script.

## Handing work to subagents or sessions when needed
Follow the decision rule (ANALYSIS 6). Brief = `brief-worker` template (DESIGN 7): delta only, never the identity, git, Gradle or lane text. Haiku explorers get the file path of one reference if they need it (they start without CLAUDE.md, R). Parallel writers get a branch name and a `STATE.md` lock row; the owner or lead merges in the order stated in the PR bodies (L-003).

## Size and cost
Phase 0 S; Phase 1 S-M; Phase 2 about 7 PRs of M (2a, 2b the largest); Phase 3 S. Total about 4-5 working sessions, none of them touching app code. Expected effect (targets, not results): repo always-loaded 8.9 -> <= 7.1 KB; lead start read 8.7 -> <= 2 KB; worker brief 8.7 -> <= 2 KB; fewer sessions per feature only if the owner approves mock+build in one session (README decision 8). The 22k always-loaded total shrinks by only about 2% from the repo side; the larger levers are fewer sessions and the owner's global load (README decision 1).
