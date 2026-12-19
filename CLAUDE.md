@AGENTS.md

# Claude Code: how to run a session

1. Read `orchestration/STATE.md` (about 10 KB) first. Do not read `orchestration/archive/`, `docs/archive/` or `app/build/`; grep them.
2. Research first, every session: Haiku `Explore` subagents read and return digests (under 60 lines). You do not read widely yourself.
3. Put a budget line at the top of your first message or handoff (`docs/WORKFLOW.md`, skill `token-budget`).
4. Implement with Sonnet 5.5, run only your area's unit tests, then run the `review-gate` skill (Opus review subagent over the full diff) before every PR.
5. End with the `handoff` skill, update `STATE.md`, and report what was skipped or not verified.

## Lanes
- **Lead / implementer: Sonnet 5.5.** Plans, edits, integrates, runs checks. Haiku 5.5 only for small mechanical edits.
- **Explore / research: Haiku subagents.** Read-only. Digests, not file dumps.
- **Review: Opus subagent** (`Agent` with `model: opus`), once per PR over the full diff, by a different agent than the author. Opus never implements.
- **Codex:** small, well-scoped pieces only, in its own worktree (`-Worktree`), reviewed by a different agent. Procedure: `codex-delegate` skill, briefs from `orchestration/tasks/TEMPLATE.md`. Codex does not run Gradle.
- **NVIDIA NIM is off.** Never use it.
- **At most 3 live sessions.** One writer per file set; record file locks in `STATE.md`.

## Gates
Lean (default): research, implement, Opus review, PR. Full four-gate flow (design, code review, QA by eye, ship audit) only for a real release. Cap automatic fix loops at 2, then report to the owner.

## Tests
Each session runs only its area's unit tests. The lead runs one serialized debug assemble per wave (`orchestration/bin/verify-build.ps1`). Do not run a Gradle build in parallel with another one.

Bugs go in `orchestration/BUGLOG.md`, decisions in `orchestration/DECISIONS.md`, Codex runs in `orchestration/RUNS.md` (written by the wrapper).
