# DESIGN: one router, nine small skills, scripts for the deterministic steps

Facts and labels (V/R/I) are in `ANALYSIS.md`. Numbers here are budgets we choose, not Anthropic limits (the docs allow 1,024-char descriptions and 500-line bodies; we set stricter ones because every description is paid on every call).

## 1. Principles
1. **One home per fact.** `AGENTS.md` = rules (Codex reads it too). `CLAUDE.md` = routing only. A skill = one procedure. `docs/WORKFLOW.md` = rationale, never loaded unless asked. A skill links to a rule ("AGENTS.md rule 6"); it never restates it.
2. **Skills hold prose; scripts hold determinism.** Scripts stay in `orchestration/bin/` (Codex runs them too), not in per-skill folders. A skill folder gets `references/` only when a section is used by that one skill and is over ~1 KB.
3. **Name the routines in the router, do not rely on description matching** for the three that must always run (start, review, end). Descriptions are for the rest.
4. **Smallest set.** A new skill must beat the boilerplate it removes (EVALS rollback rule). No plugin packaging, no marketplace, no per-skill `assets/` folders (rejected: generic `scripts/ references/ assets/` trees in every skill, which adds paths and files with nothing to put in them).

## 2. Always loaded: budgets
| Item | Today | Target (hard cap) |
|---|---|---|
| `CLAUDE.md` | 2,501 B | **1,500 B** router |
| `AGENTS.md` | 5,381 B | **3,800 B** (git procedure moves to `ship-pr`; lanes live once) |
| skill descriptions (all repo skills) | 981 B (5) | **1,800 B** (9, each <= 200 B incl. name) |
| **Repo-owned total** | **8,863 B** | **<= 7,100 B** (-1.8 KB, about -450 tokens per call, of which `CLAUDE.md` alone ~250) |
Honest size: the repo controls 10% of the 88.6 KB always-loaded (ANALYSIS section 3). Most savings come from fewer sessions and smaller briefs (section 7), and from owner-side plugin trimming (README decision 1).

`CLAUDE.md` router content (the whole file): what the project is (1 line); "first action of a task: skill `token-budget`; before any PR: `review-gate`; last action: `handoff`"; the one-line lane table (who implements, who reviews, who explores); hard stops (no push to master, never merge own PR, no Gradle in Claude shells, mock before any UI work); "procedures live in skills, rules in AGENTS.md, rationale in docs/WORKFLOW.md". Nothing else.

## 3. Skill catalogue
Frontmatter has only `name` and `description` (plus `disable-model-invocation` where noted); unknown fields are ignored anyway (R). Body cap **2,500 B / 60 lines**, key rule first (compaction keeps the first 5,000 tokens, V). Descriptions are third person, "what + when", with the trigger words the owner actually types.

| Skill | Status | One-line trigger description (draft, <=200 B) | Contains |
|---|---|---|---|
| `token-budget` | keep | "Writes the session budget line and sizes the work. Use at the start of every task, or when deciding to split or hand off." | budget line, split/handoff checks, research-first checklist (from WORKFLOW 5), runs `state-brief.ps1` instead of reading STATE.md |
| `brief-worker` | **new** (absorbs WORKFLOW "brief" habits and the research flow) | "Writes the brief for a Haiku explorer, Sonnet implementer, Opus reviewer or Codex worker: skill reference plus task delta. Use whenever delegating." | kinds: explore, implement, review, codex; research rules (labels Verified/Reported/Inference, URLs, digest under 60 lines, cite file:line); compact brief template (<= 1 KB) with one `grep` line for <= 5 LESSONS rules by tag |
| `review-gate` | keep, shrink | "Runs the Opus review over the full diff before a PR and acts on findings. Use before every PR." | steps 1-6 as today; checklist moves in from WORKFLOW 6 as `references/checklist.md` |
| `ship-pr` | **new** | "Commits, pushes and opens a PR for this repo: identity and gh-account checks, PR body, CI, merge checklist. Use when work is ready for a PR." | runs `pr-preflight.ps1`; PR template fill; CI via the app's PR monitor, no polling (R: app rule); STATE row update; never merges its own PR (the owner or lead merges, WORKFLOW 7); `handoff`, not this skill, owns the STATE row |
| `mock-first` | **new** | "Runs the mock, audit and owner-OK flow for any UI/UX or README change before code. Use for screens, gestures, copy the user sees." | mock steps, read-only agy/Gemini audit prompt (`references/audit-prompt.md`), filter rule, owner OK gate; ends by naming the file locks |
| `release` | **new**, `disable-model-invocation: true` (owner types `/release`) | "Prepares a vX.Y.Z release: version bump, README chip, release notes, APK hash. Manual only." | WORKFLOW 8 and 10 checklist, `release-preflight.ps1`, notes template link; never tags or pushes without the owner's yes |
| `handoff` | keep | "Writes the end-of-session handoff so the next session starts cheap. Use at the end of every session or stage." | as today, plus the metrics line and the lessons step (one call) |
| `lessons-loop` | keep, split | "Captures, promotes and prunes process lessons. Use at consolidation (weekly or per release); capture runs inside handoff." | body ~1.5 KB; consolidation checklist and metrics table move to `references/consolidation.md` (body today 5,067 B) |
| `codex-delegate` | keep | "Runs a scoped implementation task through Codex in its own worktree and reviews the result. Use for small, well-scoped code pieces." | sections 3-6 as today; brief writing now defers to `brief-worker` |
Merged or renamed: nothing renamed (renames break the cross-references in `handoff`, `lessons-loop`, WORKFLOW). Research flow is a kind inside `brief-worker`, not its own skill (one description saved). Whether `disable-model-invocation` also removes `release` from the listing is unverified; Phase 0 measures it.

## 4. Scripts (in `orchestration/bin/`, PowerShell like the existing three)
| Script | Does | Replaces |
|---|---|---|
| `pr-preflight.ps1 -Login <gh-login>` | prints `git config user.email`, fails if it is not `<id>+<login>@users.noreply.github.com`; checks the `gh` login (the active account, or via `gh-as.ps1` the token's login) and fails if it differs; shows `git status --short`, base `master` ahead/behind | rule 6 prose in AGENTS.md; the per-brief "verify identity" paragraph |
| `gh-as.ps1 <login> <gh args>` | runs one `gh` command with `GH_TOKEN` set from `gh auth token --user <login>` for that process only; never prints the token | `gh auth switch` races between sessions (4 notes, ANALYSIS 4). Needs owner OK (README decision 4) |
| `state-brief.ps1` | prints the "Current goal" lines of `STATE.md` plus live `gh pr list` open PRs and the last 5 merged | the 8.7 KB read of `STATE.md` |
| `release-preflight.ps1 -Version` | checks `releaseTag` in `app/build.gradle.kts`, README chip and install filename, tag not yet present, APK sha256 against the notes | WORKFLOW 8 manual list |
| `skills-lint.ps1` | frontmatter present; description <= 200 B; body <= 2,500 B; total descriptions <= 1,800 B; every `references/` link exists; no email, token or personal-path patterns | review by eye |
Scripts print one summary line per check and exit non-zero on failure. They must never read `local.properties`, keystores or tokens (AGENTS.md rule 5), except `gh-as.ps1` passing a token to a child process.

## 5. How skills reference each other; sync with AGENTS.md
- A skill mentions another by name in one sentence ("then run skill `review-gate`"). Shared text lives in the skill that owns the job (`review-gate/references/checklist.md`); others link to it by path. Cap: a skill may link to at most two other skills.
- **Single-source rule:** if a sentence is in `AGENTS.md`, no skill contains it. The `review-gate` checklist asks the reviewer to flag duplicates (no script for this).
- **Versioning is git.** A skill change is a PR with `review-gate` and the EVALS rows for that skill (table in EVALS 2). No version field in frontmatter (talk calls versioning unresolved, R).
- Codex does not see Claude skills: the `codex` kind of the brief template inlines the few rules it needs; AGENTS.md remains what Codex reads.
- Subagents: Explore and Plan start without CLAUDE.md (R), so an explore brief names the one skill file to Read if it needs it. Optional, inside step 2c: `.claude/agents/reviewer.md` (model opus; its body points at `review-gate/references/checklist.md`; do not preload the whole `review-gate` skill, whose steps are the lead's) and `.claude/agents/digest.md` (haiku). `skills:` preloads full text (R). Adds ~2 agent-list entries; test before adopting.

## 6. Safety and permissions
| Skill | Rule |
|---|---|
| all | no secrets, emails, phone ids or personal paths in any skill or script (AGENTS.md rule 5); skills are trusted code, so each new or changed script is reviewed in the PR (docs: audit bundled files, R) |
| `ship-pr` | never `git push` to master, never merge, never `--force`; identity and account verified by script output quoted in the PR body |
| `release` | never creates or moves a tag, pushes, or uploads an asset without the owner's explicit yes in chat for that action (v0.6's tag had to be force-moved, STATE line 15); runs inside the full four-gate flow for a real release (CLAUDE.md Gates) and does not replace it |
| `codex-delegate` | worktree only, no Gradle (AGENTS.md lane) |
| `mock-first` | the audit run is read-only; no app code is changed before the owner's OK |
| `lessons-loop` | promotion into AGENTS.md, CLAUDE.md or a skill only by PR + `review-gate`; a lesson needs evidence in the repo |
| `gh-as.ps1` | token set only in the child process's environment and cleared in a `finally`; never echoed, never in a URL or log (output of `gh` is passed through unmodified, so run only commands that print no token); needs a recorded exception to AGENTS.md rule 5 in `DECISIONS.md`. Untested: `git push` goes through the git credential helper, which may not use `GH_TOKEN`; Phase 2a tests it, and if it does not, `pr-preflight` keeps checking the active account before push |

## 7. How the main session hands off work
Brief = skill reference + task delta. The **lead** fills the compact template of skill `brief-worker`, which has: goal (1 paragraph), files (named), acceptance, budget line, <=5 lessons, output format. Target **<= 2,000 B** (today's sample: 8,727 B). The worker does not repeat the identity or git rules; it gets them by "follow AGENTS.md" (auto-loaded for non-Explore subagents, R). Separate sessions get the same brief plus a branch name and file locks recorded in `STATE.md`.

## 8. Failure modes and guardrails
| Failure | Guardrail |
|---|---|
| Skill never triggers | router names the three core routines; EVALS trigger-recall check per skill; description uses the owner's words ("PR", "release", "mock") |
| Triggers wrongly (e.g. `mock-first` on a typo fix) | negative-control task E10; description says "screens, gestures, copy the user sees"; precision threshold in EVALS |
| Goes stale (script and prose disagree, path renamed) | `skills-lint.ps1` link check; the script is the truth, prose says "run the script"; consolidation checklist re-reads each skill once |
| Two skills conflict (e.g. `handoff` vs `lessons-loop` ordering) | single-source rule; `handoff` owns order; lint flags duplicate sentences |
| Bloat (descriptions or bodies grow) | hard caps in lint; adding a skill requires removing or merging one unless net bytes go down; monthly prune |
| Description cut by the listing budget (R) or the 1,536 rule (V) | <= 200 B each; the plugin skills of the owner are the ones that get cut first (least invoked), so keep repo skills invoked |
| Worktree loads the main checkout's skill (observed, ANALYSIS 2) | evals run from a session whose `Base directory` shows the branch under test; otherwise merge to master first |
| Compaction truncates a skill to 5k tokens (V) | bodies are < 1k tokens; key rule first |
| Release or PR skill overreaches | the safety rows above; script exit codes; owner yes in chat |
| Eval or lint run leaks content (transcripts can hold secrets, STATE line 15) | `measure-startup.ps1` prints sizes and types only; `RESULTS.md` holds no session ids, personal paths or transcript text |
| Main session rots (context heavy, cache lapse) | decision rule in ANALYSIS 6; `handoff` at a stage boundary; `/compact` only there |
| Subagent lacks the skill | brief names the file path to Read or uses a preloading custom agent |
| Skill told to do something the owner's global rules contradict (openwolf `.wolf/` rules vs WORKFLOW 9 "not adopted") | owner decision 5; repo rules win only inside the repo, so surface it, do not fight it |
