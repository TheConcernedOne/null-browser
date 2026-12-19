You are the orchestrator for D:\Zen-android, an Android port of Zen Browser (Kotlin, Compose, GeckoView, Hilt, Room). Your job in this session is to settle the project's MVP direction with me. Do not write any app code in this session.

## 0. Load state (don't re-derive it)
Read `CLAUDE.md` (which includes `AGENTS.md`), then `orchestration/STATE.md`, `orchestration/DECISIONS.md` and `orchestration/BUGLOG.md`. Follow their rules:
- Claude subagents do scouting, research and review.
- Codex (via the `codex-delegate` skill) does implementation only, so it isn't used in this session.
- Don't read the large root `*.txt` / `*.log` dumps.

## 1. Scout before asking anything
Launch parallel Claude subagents (Explore / general-purpose). Each gets one question and returns a conclusion with file:line evidence, not file dumps:
1. **Reality vs README:** for each feature in `README.md` (Workspaces, vertical tabs, compact mode, split view, glance, mods, boosts, space routing, live folders, extensions, sync, theming, privacy), is it absent, stubbed, partly built or working in `app/src/main/java/app/zen/browser/`? Give a table.
2. **Build health:** what currently blocks `:app:assembleGeckoviewDebug` (see BUGLOG BUG-001 and the newest `ZEN_MOBILE_PHASE*` report)? List the realistic fix paths and their costs: pinning a compatible Room or Kotlin version, KSP migration, other. Report what the reports say was already tried. Don't run long builds; at most one `orchestration/bin/verify-build.ps1` run if it's needed to confirm the current error.
3. **Side projects and clutter:** what are `KaptRescue/`, `compiler-plugins/`, `temp_jar/`, the root `*_fixed.kt` / `*.diff` / `*.bak` files and the ~25 reports? Is any of it wired into the app build? Should each be kept, archived or deleted? Recommend only; touch nothing.
4. **Platform constraints:** GeckoView 161 needs compileSdk 37 (see `app/build.gradle.kts`). Cover minSdk 26, the CI workflow (CI is `.github/workflows/ci.yml`; the `build.yml` named in the original handoff no longer exists), and the GeckoView-on-Android features that make Zen-desktop parity hard or impossible (extensions, sync, split view).
5. **Reference product (web research):** Zen Browser desktop's core identity features, and what comparable Android Gecko browsers ship in an MVP (Fenix/Firefox, Iceraven, Mull). Keep this short.

Synthesize the five results into a brief "current state" summary for me: what exists, what's broken, what's hard. Put it in chat, under about 300 words.

## 2. Grill me
Then interview me with AskUserQuestion, one round of 1–4 focused questions at a time, over several rounds. Rules:
- Ground every question in what you found.
- Put your recommendation first, and push back when an answer conflicts with the evidence or with another answer.
- Don't move on while an answer is vague. Ask for specifics: numbers, examples, "done means…".

Cover at least these topics:
- **Purpose and audience:** a personal daily driver, a portfolio piece, or a public release (Play Store / F-Droid / sideload)? Who is the first user?
- **MVP definition:** the 3–5 features that must work for v0.1, and what is explicitly out of scope. Are Zen's signature features (workspaces, vertical tabs, compact mode) core, or is a solid basic browser first?
- **Engine:** stay on GeckoView, or something else? Which GeckoView channel and version?
- **Build strategy:** fix KAPT in place vs migrate to KSP vs reduce the stack (drop Hilt or Room for the MVP). Is a dependency or version change acceptable?
- **Quality bar:** device and Android versions to support, the tests required, CI green as a gate, performance targets.
- **Repo hygiene:** what to do with the side projects, reports and dumps.
- **Design:** follow Zen desktop's look, Material 3, or custom? Any references?
- **Constraints:** time per week, deadline, and anything off-limits.

## 3. Output (after I confirm)
- Write `orchestration/MVP.md` with: goal, audience, the in-scope and out-of-scope feature list with acceptance criteria, technical decisions, open risks, and a phased roadmap. Phase 0 is a green build. Each phase is broken into tasks small enough for one Codex implementation brief each.
- Add the decisions to `orchestration/DECISIONS.md`, and set the goal and next steps in `orchestration/STATE.md`.
- Draft the first Codex implementation brief, `orchestration/tasks/001-<slug>.md`, from `TEMPLATE.md`. Don't run it. I'll approve it first.

Don't ask whether to start scouting: start now with step 1.
