# Handoff: UX audit fixes, batch 2 onward (2026-12-16)

Read `orchestration/STATE.md` first (In flight + Next steps), then this file.

## Where things stand
- **Released:** v0.2 (Zen rings + page prompts, BUG-018) and v0.3 (link long-press menu, address suggestions, find in page, permission notices; UX audit H1-H4) are on GitHub, `master` is pushed (`0f0b0de`), tags `v0.1`-`v0.3`. The phone runs the v0.3 release build.
- **In progress:** batch 2 = brief `orchestration/tasks/014-bookmarks-quickwins.md` on branch `feat/bookmarks-quickwins`: H5 bookmarks + Add to home screen, M1 new-tab page (tab count 0, duplicate search box, focus without keyboard), M2 progress line on the card, M8 longer Undo + Recently closed, M9 no empty tab after a download, L1 hide Back like Forward. A Codex run (`-Name bookmarks-quickwins`) was started 2026-12-16 ~14:50 in the previous session.

## Next session: do this
1. Check the Codex run: newest `orchestration/runs/*-bookmarks-quickwins/` -> `meta.json` (`result_status`, `thread_id`) and `result.json` (summary, `files_changed`, open questions). If it never finished (no `result.json`), rerun the brief: `.\orchestration\bin\codex-task.ps1 -Brief orchestration\tasks\014-bookmarks-quickwins.md -Name bookmarks-quickwins -Sandbox workspace-write`. Follow-ups: `-Resume <thread_id>`.
2. Review `git diff` against the brief's acceptance criteria. **Check the DB migration carefully**: `ZenDatabase` has `fallbackToDestructiveMigration()`, so a wrong `MIGRATION_2_3` wipes the user's tabs and history. Compare the migration SQL with the exported `app/schemas/app.zen.browser.db.ZenDatabase/3.json` after the build (table, columns, NOT NULL, primary key, index names must match exactly).
3. Build and test: `.\orchestration\bin\verify-build.ps1 -Tasks ':app:assembleGeckoviewDebug',':app:testGeckoviewDebugUnitTest'` (baseline 195 tests, 0 failures).
4. Phone test (see below), then commit on the branch, merge `--no-ff` into master locally, update STATE (release the lock), BUGLOG only for real bugs, DECISIONS for design choices (e.g. bookmarks model, tab-count rule).
5. Ask the user before releasing (they chose to release v0.2 and v0.3 each time; a release = release build, install, check, `v0.4` tag, push, `gh release create` with the APK named `zen-browser-v0.4.apk` and notes in the same style as v0.3).

## Phone procedure (Xiaomi, important)
- `adb install` over an installed Zen is refused on this phone, so **the user uninstalls Zen themselves before every install**. That wipes its data. It is not a bug (BUGLOG BUG-013, update 2026-12-16).
- So: **back up first, then ask the user** to get ready ("Ready, install"), tell them to uninstall only after the backup. Backup: `adb shell am broadcast -n app.zen.browser/.backup.DbBackupReceiver -a app.zen.browser.action.EXPORT_DB`, then `adb pull /sdcard/Android/data/app.zen.browser/files/backup/` (use `export MSYS_NO_PATHCONV=1` in Git Bash). Restore after install: launch once, force-stop, `sqlite3 <copy> "pragma wal_checkpoint(TRUNCATE)"`, push the `.db` to `/sdcard/Android/data/app.zen.browser/files/restore/zen_browser.db`, start; logcat shows `DbBackup: Restored`. Release builds: `adb shell cmd package compile -m speed -f app.zen.browser` after install.
- Possible improvement to try (ask the user): `adb shell pm uninstall -k app.zen.browser` keeps the data dir.
- The phone was on wireless adb only at the end (serial `adb-JRWKZ9IZ956DO7PJ-OD5hm8._adb-tls-connect._tcp`); USB serial is `JRWKZ9IZ956DO7PJ`. Check `adb devices`.
- Latest data copy on the PC: `C:\Users\lexxe\AppData\Local\Temp\claude\s\756229617421\scratchpad\restore3\zen_browser.db` (1 tab, 3 history rows; the scratchpad may be cleared, take a fresh backup).
- Test site used: `the-internet.herokuapp.com` (dropdown, javascript_alerts, upload, geolocation pages). Never type credentials into third-party sites; never answer Android permission dialogs for the user.

## Still to do after batch 2 (audit `docs/ux-audit-2026-12-15/REPORT.md`)
- **Batch 3 (layout):** M3 menu as a bottom sheet (icon row Forward/Reload/Share/Find; drop the duplicate Reload and Site information; add Downloads), M4 tab manager (title first, switch in the bottom row, tab search), M5 dynamic toolbar (hide on scroll via GeckoView `setDynamicToolbarMaxHeight` + `setVerticalClipping`) and pull-to-refresh, M6 Downloads screen (MediaStore query of Zen's files).
- **Batch 4:** M7 history long-press menu, L2 "Search" in the text-selection bar, L3 fold Settings > Permissions into Privacy (now that notices exist, consider a per-site permissions list), L4 settings (open links in apps, auto-close inactive tabs, default view for new tabs).
- **Cleanup:** about 1.7k lines of dead features still compiled (`ModMarketplace*`, `ExtensionStore*`, `SyncSignInActivity`, `ImportProfile*`, `DesktopImportService`, `LiveFolderRefreshWorker`); check the manifest. Removing their Room entities (`Mod`, `Boost`, `SpaceRoutingRule`, `LiveFolderSource`, `Extension`) needs a migration; keep tables or migrate carefully.
- **Unverified on a phone from v0.2/v0.3:** HTTP auth with real credentials, date/time/colour pickers, before-unload, repost, share prompt; long-press image items, Download link, camera/mic/notification notices, private-tab variants.

## Working rules (from CLAUDE.md / AGENTS.md / memory)
- Codex implements from briefs; Claude reviews, builds, tests, integrates. Record locks in STATE before a Codex write run.
- Act, don't recommend: install APKs and apply in-scope fixes directly; stop only for the user's help or verdict.
- Git in batches: branch per batch, short conventional commits with the `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>` line, local `--no-ff` merges, push master when releasing.
- No dependency/version changes without approval. Never read `local.properties`, keystores or tokens.
