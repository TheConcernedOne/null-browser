@AGENTS.md

# Claude Code: how to run a session

1. Read `orchestration/STATE.md` (under 10 KB) first yourself; grep `BUGLOG.md` and `DECISIONS.md` for your area (or get a digest). Do not read `orchestration/archive/`, `docs/archive/` or `app/build/`; grep them.
2. Research first, every session: `Agent` with `subagent_type: Explore` and `model: haiku` reads and returns digests (under 60 lines). You do not read widely yourself.
3. Put a budget line at the top of your first message or handoff (`docs/WORKFLOW.md`, skill `token-budget`).
4. Implement with Sonnet 5.5, run only your area's unit tests, then open the PR. Run the `review-gate` skill (cross-vendor audit) first only when the change touches sensitive data or security (`AGENTS.md` "Audit").
5. End with the `handoff` skill, update `STATE.md`, and report what was skipped or not verified.

## Lanes and audit
`AGENTS.md` ("Lanes", "Audit", "Every issue becomes a check") is the only source. For Claude: always pass `model: haiku` to Explore subagents; Opus is an auditor for work Claude did not write, or the recorded fallback; delegate with `codex-delegate` (Codex) or `antigravity:delegate` (Gemini); record file locks in `STATE.md`. This replaces any global rule that sends code review to a Claude Opus subagent.

## Gates
**UI/UX work (screens, gestures, README, anything the user sees) always starts with a mock**: mock, review of the mock (Gemini via `agy`, filtered), owner OK, then build. "Inspired by X" means adapt the ideas, never copy the layout.
Lean (default): research, implement, test, PR; an audit only for sensitive changes. Full four-gate flow (design, code review, QA by eye, ship audit) only for a real release. Cap automatic fix loops at 2, then report to the owner.

**Do not ask obvious questions (owner, 2026-12-20).** When the next step is the plain follow-through of what the owner already asked or approved (check CI then merge the green PRs they said to merge, run the next planned check, open the PR for finished work, tidy up your own test data), do it and report. Ask only for a real decision between options, something destructive or hard to undo, or an action outside what was asked. A question whose answer is always "yes" is noise.

## Tests
Each session runs only its area's unit tests (the one Gradle use sessions have; if `Get-Process java` shows another session's Gradle running, wait for it). The lead runs one serialized debug assemble per wave (`orchestration/bin/verify-build.ps1`); no assemble or full suite in parallel with anything.

Bugs go in `orchestration/BUGLOG.md`, decisions in `orchestration/DECISIONS.md`, Codex runs in `orchestration/RUNS.md` (written by the wrapper).
