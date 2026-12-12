You are the orchestrator for D:\Zen-android, an Android port of Zen Browser (Kotlin, Compose, GeckoView, Hilt, Room). Your job in this session is to draft the roadmap 0.6 implementation brief and get the user's approval. Don't run it, and don't change any build or app files.

## 0. Load state (don't re-derive it)
Read `CLAUDE.md` (it includes `AGENTS.md`), then:
- `orchestration/STATE.md`
- `orchestration/MVP.md` (roadmap, Phase 0b)
- `orchestration/DECISIONS.md`
- `orchestration/BUGLOG.md` (BUG-001 to BUG-005)

Use `orchestration/tasks/003-toolchain-agp9-ksp.md` as the model for the brief's shape and level of detail. Follow the project rules:
- Claude subagents do research and review.
- Codex does implementation only, and **does not run Gradle** (BUG-003). The orchestrator builds and tests.
- Don't read the root `*.txt` / `*.log` dumps, `app/build/`, `archive/` or `docs/archive/`.
- Edit text files only with the Edit tool, or `[IO.File]` with explicit UTF-8. Never round-trip a file through PowerShell `Get-Content`/`Set-Content`; that garbles UTF-8 (BUG-004).

## 1. Where things stand (as of 2026-12-12; verify, don't trust)
- **Phase 0a is done**, and **0.5 is done** (commit `0be05d0`):
  - Versions: Gradle 9.8.1, AGP 9.5.3 with built-in Kotlin, Kotlin 2.4.21, KSP 2.3.15, Hilt 2.61, Room 2.8.5, kotlinx-serialization 1.13.0.
  - Assemble is green (`orchestration/runs/build-20261212-144726.log:160`, 23 min clean). Unit tests are green, with TabDaoTest 2/2 (`build-20261212-151106.log:65`).
- **Still open from 0.5:** the user's on-device smoke test, steps 1–2 in `MVP.md`. Ask for the result first. If the app doesn't open, that comes before 0.6.
- **Kotlin stays on 2.4.21.** Hilt 2.61 can't read Kotlin 2.5 metadata (BUG-005). Don't propose 2.5 unless a newer Dagger release supports it, and check that first.
- **Codex quota:** at the end of the last session, the user's Codex usage limit was at 3%. Before choosing between running brief 004 through Codex and doing it yourself, ask the user where the quota stands now. Their earlier rule: if a Codex run would use up the limit, the orchestrator does the work itself.

## 2. Scope of 0.6 (from MVP.md Phase 0b)
Current locations (re-check the lines):
- compileSdk/targetSdk 36: `app/build.gradle.kts:11,16`, `gradle.properties:25,27`.
- AAR metadata checks disabled: `app/build.gradle.kts:50-55` (`afterEvaluate` block). `gradle.properties:32-33` sets `android.suppressUnsupportedCompileSdk=37,36`.
- GeckoView `161.0.20261130185826`: `gradle.properties:30`, `app/build.gradle.kts:104-105,158`.
- Compose BOM `2024.08.00`: `gradle.properties:47`, `app/build.gradle.kts:169`.
- Robolectric `4.16.1`: `app/build.gradle.kts:185`. It predates SDK 37 support (4.17+ has it). Research suggested 4.18.1, which also drops SDK 23 (fine at minSdk 26).
- Repositories (`settings.gradle.kts`):
  - `maven.mozilla.org` is listed three times (`:6`, `:35`, `:38`).
  - `mavenLocal()` at `:32`. Only `scripts/download-geckoview.ps1` used it; confirm GeckoView resolves from maven.mozilla.org without it.
  - An unofficial `github.com/zen-browser/maven-repo` at `:36`. It's probably unneeded; decide with evidence.
- Deprecations seen in the 0.5 build, to decide in or out of scope with the user:
  - Java 8 source/target values are "obsolete" (`app/build.gradle.kts:46-47`).
  - `android.enableJetifier=true` is deprecated (`gradle.properties:13`).

Research facts from 2026-12-12. Re-verify them with a general-purpose subagent, since versions move:
- GeckoView release 162.0.20261204170453 (maven.mozilla.org metadata). Its POM pulls in kotlin-stdlib 2.4.21, androidx.core 1.19.1, lifecycle 2.11.0, collection 1.7.0 and media3 1.11.1. Inference: androidx.core 1.19.x forces compileSdk 37.
- AGP 9.5.3 supports API 37 natively, with Build Tools 36.0.0 minimum.
- Compose BOM 2026.12.00.

Out of scope for 0.6: ABI filters, `fallbackToDestructiveMigration` (Phase 2.1), and any app behaviour change.

## 3. Do
1. Ask for the smoke-test result and the Codex quota (one AskUserQuestion round).
2. Launch one research subagent to re-verify:
   - the latest GeckoView release and its POM dependency floors
   - Robolectric's SDK 37 support
   - the Compose BOM
   - whether Hilt has a release newer than 2.61
   - whether Build Tools 37 or anything else is needed for compileSdk 37 on AGP 9.5.3

   Conclusions only, with URLs.
3. Draft `orchestration/tasks/004-sdk37-geckoview162.md` from `TEMPLATE.md`. Include:
   - a target-version table
   - exact files and lines
   - "Gradle: do NOT run Gradle"
   - the approved changes only
   - acceptance criteria split into Codex-checkable greps and orchestrator-run builds: assemble, unit tests, AAR checks re-enabled and passing, and an on-device smoke test
4. Show the user a short summary of the brief, flag the risks (AndroidX transitive bumps from GeckoView 162; Compose BOM API deprecations), and ask for approval. Don't run it.
5. Update `STATE.md` (next step: approve and run 004) and `MVP.md` (0.6 points to brief 004). Commit locally (the orchestrator commits per task; message ends with the Co-Authored-By line from the system attribution).
