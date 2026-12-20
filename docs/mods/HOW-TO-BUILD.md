# Mods: how to build it with this repo's workflow

Applies once the owner lifts the hold (`README.md`) and answers the phase 0 decisions in `PLAN.md`. This page links to the rules; it does not copy them. If a rule here disagrees with `CLAUDE.md`, `AGENTS.md` or `docs/WORKFLOW.md`, those win.

## Who does what (lanes)
Per `CLAUDE.md` "Lanes" and `docs/WORKFLOW.md` section 2:
- **Lead and implementer: Sonnet 5.5.** Plans, edits, integrates, runs the area's checks.
- **Explore and research: Haiku subagents** (`model: haiku`, read-only, digest under 60 lines). The lead does not read widely.
- **Review: one Opus subagent** (`Agent` with `model: opus`) over the full diff before every PR, by a different agent than the author. Opus never implements. Skill: `review-gate`.
- Codex only for small, well-scoped pieces in its own worktree (skill `codex-delegate`); NVIDIA NIM is off. At most 3 live sessions; one writer per file set; record locks in `orchestration/STATE.md`.

## Steps for one piece (for example "1a Reader options")
1. **Claim it.** Add a row to `orchestration/STATE.md` with the files from the ownership map in `PLAN.md`. If a "shared" file is locked by another row, wait.
2. **Budget line** as the first message (skill `token-budget`; format in `docs/WORKFLOW.md` section 4). Example:
   `Budget: mods-1a-reader | lead sonnet 5.5 | plan: 2 stages, 3 subagents (haiku 2, sonnet 0, opus 1) | stop at: ~60 tool calls or a stage | actual:`
3. **Research first** (`docs/WORKFLOW.md` section 5): Haiku digests of the files named in the idea spec, `BUGLOG.md` and `DECISIONS.md` for the area. Re-check any `file:line` in the idea spec against the current code; line numbers in `docs/mods/` were true on 2026-12-20 and will drift.
4. **UI work: mock first.** Mock, filtered mock review (Gemini via `agy`, read-only), owner OK, then build. No design passes after the build except real bugs (`CLAUDE.md`).
5. **Brief** each worker from `orchestration/tasks/TEMPLATE.md` (headings: Goal, Context, Constraints, Acceptance criteria, Output). Copy the acceptance criteria from the idea spec; list the exact files the worker may change; say "do not run Gradle".
6. **Implement** with Sonnet 5.5 (Haiku only for small mechanical edits). Keep to the idea spec's safety rules: typed values, no user JS, no new network use.
7. **Checks.** Gradle cannot run in Claude shells on the owner's PC (`AGENTS.md` "Windows quirks"). The lead opens a **draft PR**; CI (`.github/workflows/ci.yml`) is the unit-test run. For local tests, the owner runs `orchestration/bin/verify-build.ps1` from the Terminal panel, one Gradle at a time. A build is "verified" only with quoted output.
8. **Review gate**: Opus subagent over the full diff; fix findings, at most 2 loops, then report to the owner. Security-touching pieces (3b page CSS) get a separate Opus read of the validator and the extension.
9. **PR** as the GitHub account the brief names (`gh auth switch --user <it>` right before pushing; set `git config user.email` to its noreply address and verify before committing; never a token in a URL; no attribution lines). Branch `<area>-<slug>`; use `.github/pull_request_template.md`. State merge order in the body when two PRs share a file. The owner merges after CI is green and the phone check (`docs/WORKFLOW.md` section 7); nobody merges their own PR.
10. **Handoff** (skill `handoff`), update `STATE.md` (release your locks), then the lessons step below.

## Token minimisation
Rules live in `docs/WORKFLOW.md` section 1 (cost = calls x context), section 3 (sizing) and section 4 (budget line); skill `token-budget`. Do not paste them into briefs. What this project adds:
- One piece per session; two pieces never share a session (owned files in the `PLAN.md` map are disjoint; shared files are edited one PR at a time).
- Subagents return digests (under 60 lines) with `file:line`; the lead never reads a file over ~300 lines or any log.
- Put the idea spec's path in the brief and let the worker read it; do not retype it.
- Stage boundary (research done, implementation done): write the handoff and end the session; `/compact` only if you must stay.
- Fill `actual:` in the handoff; over 1.5x the plan means one line saying what grew.
- Batch checks into one command that prints one summary line each.

## Lessons loop (recursive self-improvement, RSI)
The skill `.claude/skills/lessons-loop` and `orchestration/LESSONS.md` are on `master` (PR #23, checked 2026-12-20 with `git ls-remote origin` and `git log origin/master`). The skill is authoritative for formats, status values, caps and metrics; read it instead of this summary. If your checkout lacks it, the same steps work with a plain notes file:
1. **Capture** at the end of every session, inside `handoff`: only after a review or QA finding that forced a fix, a check that took more than one attempt (CI red after a local "green" counts), an owner correction, or the lead's answer to "what cost the most tokens and why". At most 2 lessons per session. Each is one imperative rule plus a check and evidence (a PR, `file:line` or command output). No evidence, no lesson: list it in the handoff as "unverified". The lead writes it; a worker never approves a lesson about its own mistake. No secrets, emails or personal paths.
2. **Use**: when briefing a worker, grep `LESSONS.md` for the tags of the task's files and paste at most 5 rules. Never load it at session start.
3. **Promote at 2 hits**: move the rule into `AGENTS.md`, `CLAUDE.md` or a skill (or a script or test) through a normal PR with `review-gate`, then mark it promoted. A hit counts only when the same kind of incident recurs or a reviewer cites the rule, not when it was merely loaded.
4. **Prune**: no hit across 3 consolidations, or contradicted by code, tests, CI, `AGENTS.md` or an owner rule (priority: code and CI, then owner rules, then lessons). A `candidate` with no confirmation by someone other than its author (Opus review, CI or the owner) is deleted after 14 days. Cap: 25 active lessons, about 6 KB; merge or delete before adding.
5. **Consolidate** once per release or week: add one metrics row with these columns: budget actual/plan, review findings per PR (high/med/low), CI first-pass, lead interventions, merge overlaps (`n/a` rather than an estimate). Each handoff also carries one `metrics:` line under its `Lessons` heading.

## What not to do
- Do not start before the hold is lifted; this folder is a plan, not an approval.
- Do not add dependencies, plugins or version changes (`AGENTS.md` rule 3).
- Do not edit Glance, Essentials or Compact mode files, or `PRODUCT.md` / `DESIGN.md` / `PRIVACY.md` without the owner's decision recorded in `DECISIONS.md` (a phase may require a `PRIVACY.md` line; that goes in the same PR and is flagged for the owner).
