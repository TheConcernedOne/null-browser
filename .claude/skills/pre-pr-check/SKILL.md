---
name: pre-pr-check
description: Local CI before any Zen PR: run the build, tests and relevant skills here first and open the PR only if they pass. Doc-only PRs skip CI by path filter. Use before pushing or opening a PR.
---

# Pre-PR check (local CI)

Never push a branch to "see what CI says". Run everything you can here, push once when green, and batch related changes into one push. Gradle runs only in the owner's Terminal panel; if `Get-Process java` shows another session's Gradle, wait. Output: the checklist below, pasted into the PR body.

## 1. Classify
`git diff --name-only master...HEAD`. **Doc-only** = every path is a `*.md` file or under `.claude/skills/` (the same filter as `.github/workflows/ci.yml`, which then skips CI). Everything else is code: scripts (`.ps1`, `.sh`), Gradle and wrapper files, `.github/`, `orchestration/bin/`, assets, source. Keep skills `.md`-only: a script inside a skill would skip CI.

## 2. Always
- Not on `master`; `git status` clean; commit subjects conventional.
- `git log master..HEAD --format='%an <%ae>'`: every author is the account you push as, noreply address (AGENTS.md rule 6). New source files carry the MPL header. Never merge your own PR.
- Secrets and identifiers: `git diff -U0 master...HEAD | Select-String '^\+' | Select-String -Pattern '\b\d{1,3}(\.\d{1,3}){3}\b|adb-tls|[A-Z]:\\Users\\|gh[pousr]_\w{20,}|\b[0-9A-F]{12,16}\b'` and no `local.properties`, keystore or token file. Hand-check each hit.
- Sensitive change (`AGENTS.md` "Audit")? Then `review-gate` is done on the current head and its `## Audit` block is in the PR body. Otherwise no audit.
- Changed `scripts/audit*`: `.\scripts\tests\audit-rules.tests.ps1` passes.

## 3. Doc-only
Section 2 plus: cited paths and links exist, and each number or limit in the text comes from a file or a run. No build or tests. Unit-test CI does not run (the audit check still does): GitHub skips a workflow only when every changed file matches the filter, so a mixed PR still runs it. If the `test` check is a required status check, a skipped run could block the merge (branch protection is not visible without admin: check on the first doc PR).

## 4. Code
In the Terminal panel, stopping at the first failure; quote each result:
1. Area tests: `.\orchestration\bin\verify-build.ps1 -Tasks ':app:testGeckoviewDebugUnitTest' -ExtraArgs '--tests','app.zen.browser.<pkg>.*'` for the packages you touched (the Robolectric `user.home` setup is in AGENTS.md).
2. Debug assemble and the full suite (`verify-build.ps1`, then `-Tasks ':app:testGeckoviewDebugUnitTest'`, the command CI runs) belong to the lead once per wave (CLAUDE.md): run them when you are the lead or the brief says so.
3. Relevant skills by what the diff touches (phone connected; otherwise write "not run: no phone", never skip silently): UI, layout or resources: `test-on-device`, then `ui-check`. Animation or transition code: `frame-check`, then `ux-laws`. Startup, tabs and sessions (`gecko/`, `MainViewModel`, `db/`), a dependency or build change: `performance`. A crash fix: its failing-then-passing test (`crash-fix`).
No Gradle access in your session: push once and say in the PR that CI is the test run (docs/WORKFLOW.md).

## 5. Gate
All required steps pass: `gh auth switch --user <account>`, push once, open the PR with the checklist (command, result, date), switch gh back. Any step fails: no push and no PR; report the failing step with its output, fix, rerun from that step. A failure that shows a big issue (not a local slip) is not patched around: stop, and come back with 2 or 3 options with their tradeoffs and a recommendation; the owner chooses. After every run, capture what it taught with `lessons-loop` so the same slip is not repeated. If CI later fails after a local pass, that is a `lessons-loop` trigger (CI red after local green).

## Report
`step | command or skill | result | evidence`, doc-only or code, and what was not run.
