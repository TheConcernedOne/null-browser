# ANALYSIS: where the tokens go, and when one main session wins

Date 2026-12-20. Labels: **V** = quoted verbatim in a second fetch pass (raw quotes saved in the notes folder, `skills-plan-research-digests.md`; the tail of the `skills` page was still a model summary there) or measured here; **R** = reported by a fetch summary or a third-party transcript, not read raw; **I** = inference. Tokens are always bytes/4 (an estimate, not a tokenizer).

## 1. What the sources say (only what we rely on)
| Claim | Source | Label |
|---|---|---|
| Talk exists: "Don't Build Agents, Build Skills Instead", Barry Zhang and Mahesh Murag, 16:22 long, AI Engineer Code Summit. Date "Nov 2025" is from the brief, not the page. | https://www.ai.engineer/talks/CEvIs9y1uog-agent-skills | V (title, length); speakers and date R |
| Talk argues: general agent plus skills (expertise), MCP supplies connections; scripts stored in a skill run as tools instead of being regenerated; skills can reference other skills; evaluation and versioning are called unfinished; no measured gains shown; security is not covered. | same page; third-party transcript https://sozai.app/transcript/build-skills-instead-agents-anthropic/ | R (summaries of both; the video was not watched) |
| Three loading levels: metadata at startup "~100 tokens per Skill"; SKILL.md body "Under 5k tokens" when triggered; bundled files only when accessed. | https://platform.claude.com/docs/en/agents-and-tools/agent-skills/overview | V |
| "the script's code never loads into the context window" (only output does). | same overview page | V (stated for the API/claude.ai code tool; Claude Code's own page only says "executed, not loaded", see 2) |
| name max 64 chars, description max 1,024 chars; write descriptions in third person with what + when + trigger terms; body under 500 lines; references one level deep; build evaluations first; test with Haiku, Sonnet, Opus; "no built-in way" to run evals. | https://platform.claude.com/docs/en/agents-and-tools/agent-skills/best-practices | V for the 500 lines; R for the rest (summary) |
| "Use Skills only from trusted sources"; audit bundled scripts and files. | overview page; https://www.anthropic.com/engineering/equipping-agents-for-the-real-world-with-agent-skills (post, dated Oct 16 2025 per summary) | R |
| The post says deterministic work belongs in code, not generated tokens. | engineering post | R |

## 2. Claude Code mechanics that decide token cost (https://code.claude.com/docs/en/)
- **V** (`skills`): description plus `when_to_use` is "truncated at 1,536 characters in the skill listing"; "Keep `SKILL.md` under 500 lines"; supporting files load "only when needed"; a script in the example tree is annotated "executed, not loaded" (that script source never enters context in Claude Code is I); `disable-model-invocation: true` "prevent[s] Claude from automatically loading this skill"; `paths` = "Glob patterns for the files that activate this skill".
- **V** (`skills`): after compaction "re-attaches the most recent invocation of each skill ... keeping the first 5,000 tokens of each"; re-attached skills "share a combined budget of 25,000 tokens". **V** (`context-window`): skill descriptions are "rebuilt" after compaction (v2.1.304+); project-root CLAUDE.md is "Reloaded from disk". Put the key rules first in every SKILL.md.
- **V** (`memory`): "target under 200 lines per CLAUDE.md file"; imports "don't reduce its context cost". So `@AGENTS.md` in CLAUDE.md costs its full size.
- **R**: the listing budget "scales at 1% of the model's context window"; names are always listed and descriptions are dropped starting with the least-invoked when over budget; `skillOverrides` can make a skill name-only; `/doctor` shows listing cost. The raw page text for the 1% rule was not found, and no default character count is documented (could not verify).
- **R**: main-conversation cache TTL is 1 hour on a Claude subscription, 5 minutes for subagents and API keys; model/effort switches, MCP changes and compaction invalidate the cache; invoking or editing a skill does not (`prompt-caching`).
- **R**: non-fork subagents inherit the CLAUDE.md hierarchy (Explore and Plan do not); a custom subagent's `skills:` field preloads full skill text; `context: fork` runs a skill body as a subagent task without the conversation.
- **Observed here (V)**: this session's skill listing says "This list is shortened to save room", so a budget is active on this PC. The `Base directory` of the `lessons-loop` skill pointed at the **main checkout** (`...\zen-android\.claude\skills\...`), not this worktree, although the worktree has the same files. Cause is inference; the effect is that a skill edit on a branch may not be what a worktree session loads (see DESIGN failure modes, EVALS protocol).

## 3. Measured startup cost today
Method: parsed the attachments of this session's transcript (`~/.claude/projects/<slug>/<id>.jsonl`: `skill_listing`, `instructions`, hooks, `mcp_instructions_delta`, `deferred_tools_delta`, `agent_listing_delta`). Raw numbers: `side-session-notes/.../skills-plan-measurements.md`. The base system prompt and built-in tool schemas were not measured.

| Always loaded (every session, every call) | Bytes | ~Tokens | Who controls it |
|---|---|---|---|
| Repo `CLAUDE.md` 2,501 + `AGENTS.md` 5,381 (via `@`) | 7,882 | 1,970 | repo |
| 5 repo skill descriptions (in listing) | 981 | 245 | repo |
| Owner rules (nim-crew 193, openwolf 1,167, session-defaults 3,923), `~/CLAUDE.md` 224, MEMORY.md 251 | 5,758 | 1,440 | owner (global) |
| 88 user + plugin skill descriptions (21 user 6,457; 67 plugin 22,605) | 29,062 | 7,270 | owner (global) |
| 3 SessionStart hooks (superpowers, ponytail, antigravity) | ~8,700 | 2,175 | owner (plugins) |
| MCP server instructions (10 blocks) | 15,255 | 3,810 | owner (connectors) |
| Deferred tool names (320) + agent list (13) | 20,920 | 5,230 | owner |
| Skill-listing header/format overhead (30,135 - 981 - 29,062) | 92 | 23 | host |
| **Total measured** | **~88,600** | **~22,200** | repo-controllable: **8,863 B (10%)** |

Whole-listing check: 93 skills, 30,135 chars, average 324, longest 1,447 (a plugin skill, cut by the 1,536 rule). Repo skills average 196 B per description.

| On demand today (read only when used) | Bytes | ~Tokens |
|---|---|---|
| SKILL.md bodies: lessons-loop 5,067; codex-delegate 2,649; handoff 1,327; review-gate 1,250; token-budget 939 | 11,232 total | 2,800 total |
| `orchestration/STATE.md` (CLAUDE.md step 1: lead reads it every session) | 8,721 | 2,180 |
| `docs/WORKFLOW.md` (read when a brief says so) | 7,966 | 1,990 |
| `LESSONS.md` 2,827; `TEMPLATE.md` 916; PR template 847 | 4,590 | 1,150 |
| BUGLOG 40,305 and DECISIONS 25,108 (grepped, not read) | 65,413 | 16,350 if ever read whole |
| This session's brief from the lead (one sample, n=1; my count by paragraph) | 8,727 | 2,180 |

Of that brief, ~2.0 KB (23%) is process boilerplate that already lives in `AGENTS.md` or a skill: hard rules about git identity, `gh` account and Gradle (~1.0 KB), the Process paragraph (review-gate, lessons-loop, handoff; ~0.5 KB), report format and notes folder (~0.5 KB). The rest is task-specific. Only one brief was available to measure; other briefs were not readable, so "typical" is unproven.

## 4. What repeated this week (13-20 Dec)
Verified from `git log --since=2026-12-13` (168 commits: docs 66, merge 35, feat 32, fix 19, chore 8, perf 4, build 2) and `gh pr list` (23 PRs, 22 merged, #4 open), 5 repo handoffs, 9 side-session handoffs, and the lead's list of 23 named sessions.
1. **PR open, CI wait, merge**: 23 PRs; every repo handoff ends there.
2. **Opus review** (`review-gate`): 5 of 5 repo handoffs and all 4 In-flight rows of `STATE.md`.
3. **Handoff with budget line**: 14 of 14 handoffs. Repo handoffs are 1.7-2.3 KB each (9.6 KB total).
4. **Local tests blocked, CI as the test run** (Gradle fails in Claude shells): 5 of 5.
5. **Mock-first then build**: three mock+build session pairs (tab swipe, pin tabs, licences); the build session re-reads the mock through a handoff file.
6. **Research digests**: Glance, Essentials, Compact, Mods and QoL sessions; 42 KB of raw tables from one research session.
7. **Git identity and `gh` account trouble**: 4 side-session notes (account flipped mid-run; the personal email leaked into agent commits; a rebase failed on a stray `gradlew.bat`). Not in BUGLOG. A workaround exists: `GH_TOKEN=$(gh auth token --user <login>)` per command (security handoff, line 12).
8. **Release prep**: none this week (v0.6, v0.6.1 shipped 19 Dec); v1.0.0 is next, so this job is about to repeat.
9. **Stale state**: `STATE.md` still lists PR #19 and #22 as in flight; `gh` shows them merged 19 Dec 20:07 and 20 Dec 00:57. A 8.7 KB file the lead must read first is wrong about the one table that matters.
CI red: none found in the notes (a failed first CI run on `qol-pin` is recorded in LESSONS).

## 5. Where the tokens go, per job (sizes are fixed context re-read each call, plus on-demand loads)
| Job | Setup paid per session | Avoidable part |
|---|---|---|
| Any session | ~22k tokens always-loaded (88.6 KB) | repo part is 2.2k; the rest is the owner's plugins, hooks, MCP |
| Lead start | STATE.md 2.2k tokens | a live table (`gh pr list`) of ~0.5k tokens would be fresh and smaller |
| Worker brief | ~2.2k tokens (n=1) | ~0.5k tokens of boilerplate removable |
| Mock to build pair | second session pays the 22k again plus a handoff read | optional: one session for mock and build when the owner's OK comes within the cache window (README decision 8; the owner's default is one session per stage) |
| Review | one Opus subagent over the diff | none; isolation is the point |
| Release | WORKFLOW.md §8 + §10 read (8 KB) for ~1 KB of steps | skill with a preflight script |

I: 23 named sessions this week x ~22k always-loaded tokens is ~0.5M tokens of fixed context, mostly cache reads after the first call. That is the pool a main-session design can shrink; the repo can only shrink 10% of each.

## 6. One main session: honest assessment
**Wins** when work is sequential, one writer, and steps reuse the same files or findings: no repeat of the 22k fixed context, no brief, no handoff file between stages, the owner talks to one place. Mock then build is the clear case.
**Loses** when: (a) writers run in parallel (separate worktrees, so separate sessions, and `STATE.md` max 3 live); (b) context grows (the repo's own §3 rule: hand off near ~60 tool calls; unmeasured starting value) and compaction fires, which invalidates the cache and truncates re-attached skill bodies to 5k tokens each; (c) the 1-hour cache TTL (R) lapses while the owner is away, so the next turn re-pays the whole context; (d) one failure or rate-limit stop stalls everything while parallel sessions share the same Pro 5-hour window anyway (the window is shared either way, so one session saves fixed overhead, not window length); (e) an author must not review itself.
**Stays outside the main session:** Opus review (Opus subagent, never the author); parallel builders on disjoint files (own worktree sessions); wide research and any read over ~300 lines or a log (Haiku subagent returns a digest); Codex pieces (own worktree).

**Decision rule** (apply in order, first match wins):
1. Needs a reviewer who is not the author, or Opus judgement? Subagent (`review-gate`).
2. Output is big and only the conclusion matters (research, log triage, wide grep)? Haiku subagent, digest under 60 lines.
3. Another writer is active on any of the same files, or the piece ends in its own PR and takes more than ~60 tool calls? Separate worktree session; brief = skill reference + delta.
4. Otherwise do it in the main session. Hand off (`handoff`) at a stage boundary or when the context feels heavy, not mid-edit.
Pilot this rule now with no file changes; it is a way of working, not a deliverable.

## 7. Could not verify
Talk date and raw transcript; the 1% listing rule and any default character budget; whether `disable-model-invocation` removes the description from the listing; how `paths` activation behaves; whether script source ever enters context in Claude Code; whether a subagent sees the parent's skill list; worktree skill resolution; the claimed enterprise page. Per-merged-PR token totals are not measurable here (`lessons-loop` says the same).
