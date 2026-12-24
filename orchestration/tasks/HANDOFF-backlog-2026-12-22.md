# Handoff: Null Browser backlog (2026-12-22)
Budget: backlog-lead | plan: interview, plan, rename, v0.6.2, Essentials mock | actual: rename waits for the owner, v0.6.2 waits for an APK, mock waits for an OK

Approved plan with all owner decisions: `~/.claude/plans/you-orchestrate-the-null-lucky-pie-of-a598275a-a206-5dae-8e12-787157c9747f.md`. Read it first.

## Done
- Merged and superseded worktrees removed. The old passcode draft is kept as commit e05eaef on local branch `v1-pbkdf2-thread`.
- PR #41 (v0.6.2), head 3edd4b6: up to date with master, every version mention fixed, `ReleaseVersionTest` added, privacy notice now covers the shared welcome record.
- Essentials mock and spec: branch `essentials-mock`, `docs/design/essentials-mock/` (`index.html`, `SPEC.md`). Gemini reviewed it; the valid points are in.
- Rename script, one level above the repo: `rename-to-null-browser.ps1`. Rehearsed on a throwaway repo.

## Verified
- CI unit tests on 3edd4b6: pass, 2m47s. PR text: `Get-AuditProblems` returned 0 problems locally.
- Codex audited 3 times, Gemini twice; Gemini then hit its quota (429, resets about 2026-12-23 14:00 local).

## Not done / not verified
- v0.6.2 APK: none exists for this head. `app/build/outputs` on master holds an old 1.0.0 build.
- Not on the phone, not merged, not tagged, not published.
- Open Codex findings are listed in PR #41 (privacy wording for a read-only picked file, CI skips Markdown-only changes, three test gaps).
- **The Audit workflow has never run.** All runs end in `startup_failure`: GitHub blocks `pull_request_target` on public repos by default. Either the repo owner allows it in an Actions policy, or `audit.yml` moves to `pull_request` with the scripts checked out from the base branch (weaker: a PR could edit the workflow file).

## Next
1. Owner runs the rename. Then check `git worktree list`, `git fetch` and memory, and delete the script.
2. Owner builds the release from the `release-v0.6.2` worktree. Then hash it, install on the phone, owner OK, merge, tag, publish.
3. One PR: audit workflow fix and the open findings. Then the folder reorganization (table in `~/.claude/plans/update-the-zen-android-humming-gadget-of-*.md`), then the backlog docs PR (include this file and the `STATE.md` edit, both uncommitted).
4. After the owner's OK on the mock: build Essentials from `SPEC.md`. Mock Glance meanwhile.

## Open decisions for the owner
- OK on the Essentials mock.
- How to fix the Audit workflow (above).

## Lessons
- A new CI gate needs one real run before it counts: its first run failed at startup and nobody saw it, because the PR still looked green.
- A PR can quote a hash for an APK that no longer exists. Check the file and `output-metadata.json`.

## Update, later on 2026-12-22
- Folder rename: deferred by the owner. Do not run the script until they ask.
- Gradle works from Claude's PowerShell tool now. Set JAVA_HOME to JDK 21 first (the shell default is 17, and Robolectric then fails).
- v0.6.2 release APK built from PR #41 (code 602, SHA-256 144da963125f61e1bf4308851f53d15f3ad3ba28e5d0e936375c9aee6e26862f). Not installed yet.
- Draft PR #43 (speed) and draft PR #44 (Essentials, contains #43; merge #43 first). Both pass the full suite. Known issues are in the PR texts; the audit fix cap is used up.
- Next: phone checks (v0.6.2 smoke test, search time before and after #43, Essentials by eye), then the owner's OK to merge. After that: real site icons for tiles, audit.yml fix, Glance mock.

## Update, phone session on 2026-12-22 (replaces the "Next" line above)
- #43 measured on a phone: first page after Enter 981 ms to 377 ms (median of 5 each). Cold start unchanged. Memory not measured.
- #44 head c1504fb: adaptive tiles, bundled site logos, tiles above the bottom toolbar. 554 tests, 0 failures. Two audit fix rounds used; what is left is declined in the PR.
- The owner's own app is 1.0.0 (code 10000), so v0.6.2 (602) cannot install over it. Never uninstall or overwrite it without the owner's OK. Test copies use a temporary `applicationId` suffix.
- Test copies still on the phone, to remove: `app.zen.browser.before`, `app.zen.browser.ess`, and the welcome file they may have made in `Documents/Null`. Keep `Documents/Zen`.
- Still to check on the phone: message above the tiles, signed-out Gmail gets its logo, memory with the address bar focused (`before` against `ess`), v0.6.2 smoke test as a side copy.
- Full tests can run out of memory when other sessions are busy: stop old Gradle daemons, use `--max-workers=1`.
- Next: the phone checks, then the owner's OK to merge #41, #43, #44 in that order.
