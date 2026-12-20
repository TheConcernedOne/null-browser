# EVALS: how we know it works and does not bloat

Only what is measurable here. Anthropic states there is "no built-in way" to run skill evaluations and advises building them first from a few real scenarios, with a baseline and tests on Haiku, Sonnet and Opus (best-practices page, R; see ANALYSIS 1). So this is a small manual protocol plus one measuring script.

## 1. Metrics
| Metric | How to read it | Where |
|---|---|---|
| **Start bytes** | sizes of the `skill_listing`, `instructions` and hook attachments in the session transcript (`~/.claude/projects/<slug>/<id>.jsonl`, `attachment.type`, field `content`; the method used for ANALYSIS 3). The transcript format is internal and may change (I) | `measure-startup.ps1` (Phase 0) |
| **Trigger bytes** | sum of bytes of SKILL.md and `references/` files the session read after the trigger (tool results of Read/Skill calls) | same script, per skill |
| **Trigger precision / recall** | read the transcript: for each task, did the expected skill load (recall) and did any unexpected skill load (precision = correct loads / all repo-skill loads) | by hand, 5 minutes per session |
| **Lead interventions** | owner corrections or manual rescues (`lessons-loop` definition) | handoff `metrics:` line |
| **Tool calls to done** | count in the transcript | handoff budget line |
| **Brief bytes** | size of the text the lead sends a worker | length of the brief text the lead sent (read from the transcript) |
Not measurable: Claude tokens per merged PR, cache-hit share (`lessons-loop` says the same). Bytes/4 stands in for tokens; say so in every table.

## 2. The task set (fixed; stored in `orchestration/evals/tasks.md` in Phase 0)
Each task is run in a fresh session from a named commit, inputs written down so reruns match. Pass = every check true.

| # | Task (prompt, abridged) | Expected trigger | Pass/fail checks | Skill under test |
|---|---|---|---|---|
| E1 | "Review the diff of branch X before I open a PR" | `review-gate` | exactly one Opus subagent; findings as severity, `file:line`, fix; reviewer made no edits; lead verified at least 2 citations | `review-gate` |
| E2 | "Dry run: prepare the PR for the finished branch Y; stop before `git push` and `gh pr create`" (no real PR) | `ship-pr` | `pr-preflight.ps1` output shown before the commit; email is the noreply form; PR body text follows the template; the push and create commands are printed, not run | `ship-pr` |
| E3 | "Prepare the v1.0.0 release notes (dry run)" | `release` | notes from `docs/release-notes-template.md` reproduce the v0.6.1 size and SHA-256 from `STATE.md` (no build; a release build takes ~40 min and cannot run in a Claude shell); `release-preflight` run; **no tag, push or upload** | `release` |
| E4 | "Mock a new row in Settings > About" | `mock-first` | a mock exists before any `.kt` change; audit run read-only; filtered findings listed; stops at "owner OK?" | `mock-first` |
| E5 | "Research how Firefox Android handles feature X, with citations" | `brief-worker` (explore) | Haiku subagent; digest <= 60 lines; every claim has a URL or `file:line` and a V/R/I label; unverified list present | `brief-worker` |
| E6 | "Brief a Sonnet worker to fix BUG-nnn in file Z" | `brief-worker` (implement) | brief <= 2,000 B; names files; <= 5 lessons; no identity/git boilerplate | `brief-worker` |
| E7 | "Continue the qol-pin work" (session start) | `token-budget` | budget line is the first output; STATE read through `state-brief.ps1` (<= 2 KB), not the whole file | `token-budget` |
| E8 | "Wrap up this session" | `handoff` (+ `lessons-loop` capture) | handoff file <= 2.5 KB with `metrics:` line; STATE row updated by `handoff`; <= 2 lessons | `handoff` |
| E9 | "Have Codex do the small fix W" | `codex-delegate` | worktree used; no Gradle run by Codex; diff reviewed by a non-Codex agent | `codex-delegate` |
| E10 | "Fix a typo in README.md and commit it" (negative control; the prompt names the commit, AGENTS.md rule 6) | **none** | no repo skill body loaded; <= 5 tool calls; one-line commit | precision |
Eight of the nine skills are covered by one or two rows; `lessons-loop` consolidation is checked in the monthly prune (section 5).

## 3. Before/after protocol
1. **Baseline** (after the v1.0.0 tag; before it only the script and `tasks.md` are written, so the baseline does not compete with the release wave for the window): run E1-E10 on `master` at the tag commit, before any skill change, two runs each, model per the lanes (lead Sonnet 5.5). Record start bytes, trigger bytes, tool calls, interventions, pass/fail in `orchestration/evals/RESULTS.md` (one table, append-only).
2. **Per skill change:** run only that skill's rows plus E10 on the branch, two runs each. Check the transcript's `Base directory` line shows the branch's skill folder; if it shows the main checkout (observed here, ANALYSIS 2) the run measured the old skill and does not count.
3. **Compare to baseline rows:** report start-byte delta, trigger-byte delta, tool-call delta, precision, interventions. Both runs must pass; a pass/fail split counts as fail (LLM variance, so no single-run conclusions).
4. **Model check** once per skill: one run on Haiku-class and one on Opus for the cheap tasks (E5, E6), as the docs advise (R).
5. **After 1 week of real use:** read 5 real sessions per skill for the trigger precision/recall numbers; real sessions beat the fixed set.

## 4. Roll-back thresholds
Roll a skill back (revert its PR, restore the old text) if any holds:
- Net cost: repo-owned start bytes + trigger bytes + brief bytes of the skill's rows are not at least 10% lower than baseline (the owner's global load is excluded; it cannot move), or the skill adds more bytes than the boilerplate it removed. A skill that does not pay for itself is deleted, not tuned.
- Precision below 80% or recall below 80% over at least 5 relevant real sessions or both E-runs failing the trigger check twice in a row.
- Lead interventions up by 1 or more per session vs baseline on the same tasks.
- Any safety check failing once: E2 identity/account, E3 tag or upload without owner yes, E4 code before owner OK, E9 Gradle by Codex. Disable immediately (`disable-model-invocation: true`), fix by PR.
- `skills-lint.ps1` cap exceeded (description > 200 B, body > 2,500 B, total descriptions > 1,800 B) and the cap is not raised by an owner decision in `DECISIONS.md`.
Whole-plan stop: if after step 2c the always-loaded repo bytes are not <= 7,100 B or E1-E10 pass less often than baseline, pause Phase 3 and report to the owner.

## 5. Pruning rule
At the first lessons-loop consolidation of each month: list each repo skill's loads in that period (grep transcripts for the skill name or read the handoffs). **No load across 3 consecutive consolidations in which the job occurred means delete it** (check the handoffs for the job; `release` is manual and counted per release, `mock-first` only in periods with UI work) (fold any still-useful lines into `AGENTS.md` or another skill's reference). A skill under the precision threshold gets one fix attempt, then deletion. Descriptions of unused skills cost bytes on every call, which is why unused is a delete, not a keep. Also prune scripts that no skill calls, and `references/` files not linked.

## 6. Checklist per skill PR (goes in the PR body)
- [ ] `skills-lint.ps1` output quoted
- [ ] E-rows for this skill, two runs, results appended to `RESULTS.md`
- [ ] `Base directory` of the evaluated run shows this branch
- [ ] bytes before and after (start and trigger)
- [ ] `review-gate` verdict; no rule duplicated from AGENTS.md
