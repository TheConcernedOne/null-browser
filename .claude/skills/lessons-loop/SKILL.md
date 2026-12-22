---
name: lessons-loop
description: Capture, promote and prune process lessons (the self-improvement loop) and track a few loop metrics. Use at the end of every session via the handoff skill, and for the weekly or release-boundary consolidation.
---

# Lessons loop

Goal: the same mistake or token sink costs us once. One file holds lessons: `orchestration/LESSONS.md` (cap: 25 active lessons, ~6 KB). It sits beside the existing logs and does not replace them:

| Thing | Goes in |
|---|---|
| A bug (symptom, cause, fix) | `orchestration/BUGLOG.md` |
| A decision the owner made | `orchestration/DECISIONS.md` |
| A process rule learned from how we worked (briefs, git, tests, tokens, review) | `orchestration/LESSONS.md` |

If a bug also teaches a process rule, write the lesson and cite the `BUG-nnn`. Cost rules: `docs/WORKFLOW.md`, skill `token-budget` (not repeated here).

## When it runs
1. **End of every session** (inside `handoff`, 3 tool calls at most): decide capture or skip, and put one `metrics:` line under the handoff's `Lessons` (budget actual/plan, review findings, interventions, overlaps; `n/a` if unknown).
2. **Consolidation**, one short session per release or per week, whichever comes first: count hits, promote, prune, add one metrics row, run the checklist at the end.

## Capture
Only on one of four triggers: a review or QA finding that forced a fix; a check that needed more than one attempt (incl. CI red after a local "green"); an owner correction; the lead's line "what cost the most tokens and why". Max 1 lesson per incident, 2 per session. The lead writes it from evidence; a worker never approves a lesson about its own mistake.

Format (3 lines, newest at the bottom of its group):
```
L-NNN | tags | status | hits N | last yyyy-mm-dd | supersedes -
<one imperative rule, 25 words max>
Check: <how to see it fail> | ev: <BUG-nnn, PR number, file:line, or command output>
```
Status: `candidate` (needs evidence, a check that can fail, and confirmation by someone other than the author: an audit, CI or the owner; deleted if unconfirmed after 14 days), `active`, `promoted` (points to where it now lives; delete the row at the next consolidation). Pruned lessons are deleted; git history keeps them.
Tags: `build`, `git`, `gh`, `ui`, `briefs`, `review`, `tokens`, `tests`, `ci`, `merge`.

## Use
Never at session start. When briefing a worker or reviewer, grep `LESSONS.md` for the tags of the task's files and paste at most 5 matching rules into the brief. A hit counts only when the same kind of incident recurs or a reviewer cites the rule, not when it was merely loaded or when a risk was found but nothing broke.

## Promote and prune
- **Automate first** (`AGENTS.md` "Every issue becomes a check"): if a test or script can catch it, write that at the first hit and add no lesson. Otherwise **promote at 2 hits**: move the rule into `AGENTS.md`, `CLAUDE.md` or a skill, then mark it `promoted`. That edit is a normal PR with the `review-gate` skill; never edit those files straight from a lesson.
- **Prune**: no hit across 3 consolidations, or contradicted by code, tests, CI, `AGENTS.md` or an owner rule (priority: code and CI > owner and `AGENTS.md`/`CLAUDE.md` > lessons) means delete. A replacement says `supersedes L-nnn`.
- **Cap**: over 25 active or ~6 KB means merge or delete before adding.

## Guardrails
- No secrets, tokens, emails, phone identifiers or personal paths in a lesson (same as `AGENTS.md` rule 5).
- Every lesson cites evidence that exists in the repo or its PRs. No evidence: do not write it (put it in the handoff as "unverified").
- The loop proposes; the owner's rules and review-gate decide. Do not weaken a test or a rule to satisfy a lesson.

## Metrics
One row per consolidation at the bottom of `LESSONS.md`. Use only what can be read without new tooling; leave a cell `n/a` rather than estimate.

| Column | Source |
|---|---|
| Budget actual / plan | the `Budget:` line in each handoff (`token-budget`); flag sessions over 1.5x |
| Review findings per PR (high/med/low) | the `review-gate` verdict in each PR |
| CI first-pass | per PR, did the oldest CI run of its branch pass: `gh run list -R TheConcernedOne/zen-android-unofficial --event pull_request -L 200 --json headBranch,conclusion,createdAt` |
| Lead interventions | owner corrections or manual rescues, tallied by the lead in the handoff |
| Merge overlaps | PRs in a batch that touched the same file or needed a rebase (`gh pr view <n> --json files,mergeable`) |

Also readable when useful: Codex tokens (`tokens` column of `orchestration/RUNS.md`) and, in the desktop app, this session's context size (`get_usage`). Not measurable here without new tooling: Claude tokens per merged PR (the app shows plan-limit percent and a session's context size, not per-PR totals), cache-hit share, and the real context saved by Haiku digests (`docs/WORKFLOW.md` budgets are starting values, not measurements). No targets are set until three rows exist; after three rows, drop any column whose number never moved.

## Consolidation checklist
1. `git log` and the handoffs since the last row; fill the metrics row.
2. Count hits per lesson; automate what can be automated, promote the rest at 2 (PR + `review-gate`); prune per the rules.
3. Check the token sinks: handoff budget lines over 1.5x, any file over ~300 lines read by the lead, more than 3 live sessions. Fix by the `token-budget` rules; add a lesson only if a new pattern shows.
