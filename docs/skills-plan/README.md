# Skills plan: one main session, small skills (planning only)

Status 2026-12-20: plan, no skills or app code changed. Docs: `ANALYSIS.md` (numbers, sources), `DESIGN.md` (architecture), `EVALS.md` (how we measure), `MIGRATION.md` (phases). Labels: **V** verified on a primary page or measured here, **R** reported by a summary, **I** inference.

## 2-minute summary
**Goal:** less setup per session by turning repeat jobs into skills that load only when used, with one main session for sequential work and subagents or worktree sessions only where isolation pays.

**The measured fact that shapes the plan (V):** a session starts with about 88.6 KB (~22k tokens) always loaded. Only **8.9 KB (10%)** is repo-owned (`CLAUDE.md` + `AGENTS.md` + 5 skill descriptions). The rest is the owner's global setup: 88 user and plugin skill descriptions (29 KB), MCP instructions (15 KB), tool and agent lists (21 KB), hooks (8.7 KB), rules (5.8 KB). The repo cannot fix most of it; slimming `CLAUDE.md` alone saves ~250 tokens per call (~450 with `AGENTS.md` and the description caps).

**What the plan does:**
1. Router: `CLAUDE.md` <= 1.5 KB naming three routines (start, review, end); `AGENTS.md` <= 3.8 KB; all repo skill descriptions <= 1.8 KB. Repo-owned always-loaded 8.9 -> <= 7.1 KB.
2. Nine skills (4 new: `ship-pr`, `brief-worker`, `mock-first`, `release`; 5 kept: `token-budget`, `review-gate`, `handoff`, `lessons-loop`, `codex-delegate`), each body <= 2.5 KB, deterministic steps in `orchestration/bin/*.ps1`.
3. Briefs shrink to skill reference + delta (<= 2 KB vs 8.7 KB sampled); the lead reads a ~2 KB live state instead of the 8.7 KB `STATE.md` (which currently lists merged PRs #19 and #22 as in flight).
4. **Decision rule** for the main session: `ANALYSIS.md` section 6 (subagent, Haiku digest, worktree session, else stay). Pilot it today with no file changes.
5. Evals: 10 fixed tasks, two runs each, before/after bytes and trigger precision, roll-back thresholds, monthly pruning (3 unused consolidations = delete).

**v1 safety:** only Phase 0 files (a measuring script and the task list, no sessions, no baseline runs) may be written before the v1.0.0 tag. No edits to `CLAUDE.md`, `AGENTS.md` or skills until after the tag.

## Decisions for the owner
1. **Trim your global load (biggest lever, not in this repo).** 67 plugin skills = 22.6 KB and 3 SessionStart hooks = 8.7 KB load in every session. Options: disable plugins you do not use for this project, or set unneeded skills to name-only (`skillOverrides`, R: confirm in your Claude Code version). Recommended: yes, as a trial; I did not touch your settings.
2. **Approve the catalogue** (9 skills, caps 200 B description / 2.5 KB body / 1.8 KB total). Recommended: yes.
3. **Approve the order:** Phase 0 files now (no sessions), everything else after the v1.0.0 tag. Recommended: yes.
4. **`gh-as.ps1`** (runs one `gh` command with a token for that process only, replacing `gh auth switch`, which races between sessions: 4 notes). Needs your OK because it reads `gh auth token`. Recommended: yes, never printing the token.
5. **Contradiction in your global rules:** `openwolf.md` tells every session to update `.wolf/anatomy.md` after each edit, but `docs/WORKFLOW.md` section 9 says OpenWolf is not adopted and this repo has no `.wolf/`. Decide which wins and edit your rule file (I did not). Recommended: remove it for this project.
6. **CI lint step** for `skills-lint.ps1` in `.github/workflows/ci.yml` (Phase 2g). Recommended: yes, after 2a.
7. **Custom subagents** `.claude/agents/reviewer.md` and `digest.md` (preload skills; brief becomes "kind + delta"). Recommended: try inside step 2c, keep only if E1 improves.
8. **Mock and build in one session** when your OK comes within about an hour. Your rule is one session per stage (session-defaults, WORKFLOW 3); this would be an exception that saves ~22k tokens of fixed context per pair (three pairs this week). Recommended: yes for UI items; otherwise keep two sessions.

## Not verified
Talk date and raw transcript (page and a third-party transcript were read via summaries only; no video watched); the 1% skill-listing budget rule and any default character budget; whether `disable-model-invocation` hides a description from the listing; `paths` activation; worktree skill resolution (observed: this worktree session loaded the main checkout's skill path); per-PR token cost; "typical brief" size (one sample only).
