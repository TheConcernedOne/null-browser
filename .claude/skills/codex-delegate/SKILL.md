---
name: codex-delegate
description: Delegate an implementation task to the Codex CLI (codex exec) and review its result. Use when a scoped code change or fix is ready to build in this project; exploration stays with Claude subagents; Codex audits only code it did not write (skill review-gate).
---

# Delegating to Codex

## 1. Decide
Codex is for implementation: writing or fixing code against a precise brief. By default Codex does not run Gradle (its sandbox starts with a cold cache, see BUG-003); the orchestrator runs `verify-build.ps1` and feeds failures back via `-Resume`. A brief may allow one named compile-only task. Scouting, research and investigation go to Claude subagents instead. Use it for well-scoped pieces, in its own worktree (`-Worktree`); the audit of that code must not be Codex (`AGENTS.md` "Audit"). Don't use Codex for quick reads or small edits. Gemini takes the same kind of piece through `antigravity:delegate` in its own worktree, and then Gemini must not audit it. Max 3 live sessions in total.
Check `orchestration/STATE.md` first: no other writer may hold the files involved.

## 2. Write the brief
Copy `orchestration/tasks/TEMPLATE.md` to `orchestration/tasks/NNN-<slug>.md` and fill it in.
- Name files and lines. Don't paste their contents.
- State the sandbox, the files Codex may change, and testable acceptance criteria.

## 3. Run (PowerShell, from the project root)
```powershell
# implementation, always in an isolated worktree
.\orchestration\bin\codex-task.ps1 -Brief ... -Name slug -Sandbox workspace-write -Worktree
# follow-up in the same Codex thread
.\orchestration\bin\codex-task.ps1 -Resume <thread_id> -Prompt "..." -Name slug-2
```
- Use a Bash/PowerShell `timeout` of up to 600000 ms. For long tasks, run it in the background.
- Record the lock in `STATE.md` before a write run.

Exit codes:
- 0: ok
- 1: bad arguments
- 2: not ChatGPT auth (the user must fix this, not you)
- 3: no codex binary
- 4: codex failed or bad result
- 5: a read-only run changed the tree (investigate it before anything else)

## 4. Read the result
The script prints `meta.json`: `thread_id`, `usage`, `result_status`, `tree_integrity`, `errors`, `run_dir`.
Read `<run_dir>/result.json` (schema fields: status, summary, findings, files_changed, tests_run, open_questions, recommendations).
`events.jsonl` holds the full trace. Grep it; don't read it whole.

## 5. Review before accepting
- Spot-check at least two `findings[].evidence` references against the source.
- For writes, read `git diff` (for a worktree run, the branch Codex created) and check it against the acceptance criteria. Then run `.\orchestration\bin\verify-build.ps1` or the relevant tests yourself.
- Disagreement: resume the thread with your counter-evidence, or settle it with a test. Don't merge on trust.
- `needs_input`: answer it through `-Resume`, or ask the user.

## 6. Close out
Update `orchestration/STATE.md`: release the locks and record the outcome. Add any decision to `DECISIONS.md`.
