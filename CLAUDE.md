@AGENTS.md

# Claude Code: orchestration

At the start of a session, read `orchestration/STATE.md` to recover in-flight work. At the end of a task, update it.

## Division of labour
- **Claude subagents (Explore / general-purpose / Plan)** handle scouting, codebase exploration, research, root-cause investigation, reviewing Codex's diffs, and comparing options. Run independent questions in parallel and keep only their conclusions in the main context.
- **Codex** handles implementation only: writing or fixing code from a precise brief. Codex does not run Gradle by default; Claude runs `verify-build.ps1` and resumes Codex with failures (BUG-003). Use `-Sandbox workspace-write` (add `-Worktree` if you are editing at the same time). Don't send Codex exploration, research or review tasks.
- **Claude itself** does small edits, planning, integration and final validation.
The procedure is in the `codex-delegate` skill. The wrapper is `orchestration/bin/codex-task.ps1`. Bugs go in `orchestration/BUGLOG.md`.

## Rules
- **Briefs:** use `orchestration/tasks/TEMPLATE.md`. Give the task, minimal context (file paths, not file dumps), constraints, and acceptance criteria.
- **Review:** treat Codex output as a claim. Spot-check its evidence against the source, review the diff (`git diff`), and run validation before integrating.
- **Concurrency:** one writer per file set. If you are editing while Codex writes, use `-Worktree`. Otherwise Codex writes only after you have stopped editing. Record file ownership in `STATE.md`.
- **Sandbox:** read-only by default. `workspace-write` only for implementation tasks. Never pass danger/bypass flags.
- **Budget:** one run per question. Use `-Resume <thread_id>` for follow-ups instead of a fresh run. No recursive delegation.
- **Records:** decisions go in `orchestration/DECISIONS.md`. The wrapper logs runs to `orchestration/RUNS.md` automatically.
