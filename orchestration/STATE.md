# Orchestration state

_Owner: the lead session. Update at the end of every task. Keep this file under ~10 KB: finished work goes to `orchestration/archive/` (full pre-trim copy: `archive/STATE-history-2026-12-19.md`, grep it, do not read it whole)._

## Current goal
Personal daily driver on a public community repo. **Latest release: v1.0.0** (2026-12-22, first Pocket Zen release; tag `v1.0.0` at 71d5c7f, APK 101,458,825 B, SHA-256 `e768c05c…968dbfce6`). It uses a new signing key, so it does not install over v0.6.1 or older (BUG-030). Roadmap: `orchestration/MVP.md`. Workflow rules: `AGENTS.md`, `docs/WORKFLOW.md`.
Repo: https://github.com/oauracle/pocket-zen (public, MPL 2.0, branch `master`). Renamed 2026-12-20 and again 2026-12-22 (Pocket Zen); the older names `null-browser`, `zen-android-unofficial` and `Zen-android` redirect here; ignore any older URL.
Version source of truth: `docs/WORKFLOW.md` > "Versions". The code is at `releaseTag = "v1.0.0"`, which is published (v0.6.2 was skipped; PR #41 content is in it).

## In flight
| Task | Lane | Files locked | Status |
|------|------|--------------|--------|
| (none) | | | |

Add one row per live session (max 3 live sessions). Remove the row when the PR merges; put one line in "Recently released/merged".

## Recently released / merged (one line each)
- **Rebrand to Null Browser** (#38, a0fa579) 2026-12-20: name, empty-set launcher mark, release APK `null-browser-<tag>.apk`, marker `Documents/Null/null-identity.json` (old `zen-android` markers still accepted). Merged on top of master's README redesign, v1.0.0 version source and legal screens; the conflict fixes were checked by CI only, not by an Opus review. Not checked yet: a release build, the launcher icon by eye. Builds up to v0.6.1 will not show the update notice for the next release (old release-page path only).
- **Welcome tour + accent colour** (#4, merge 40703a2) 2026-12-20: 4-step tour, accent swatches in Settings > Appearance. Tour not checked by eye on the phone.
- **ENABLED_MODS pref key** (#39, b6d66b3) 2026-12-20: BUG-026, key renamed to `zen.mods.enabled_ids`, new duplicate-key test.
- **Passcode PBKDF2 off the main thread** (#22, dbd7a56), **pin tabs** (305e5ba), **toolbar tab swipe** (ad47b34), **memory trim** (d4a5660), **wave 0 workflow** (4a492ff): merged 2026-12-19/20; phone checks for pin tabs, tab swipe and the passcode change still pending.
- **v0.6 foundations** (merge 4671713) 2026-12-19: compressed native libs (APK 101 MB), GeckoView 162, CI unit tests; release signing dropped again. Details: `archive/STATE-history-2026-12-19.md`, DECISIONS 2026-12-19.
- **v0.6.1** 2026-12-19: BUG-025 fix, settings reads fall back to defaults instead of crashing on launch (fix 9267396, tag at 166224d). On the Xiaomi (fresh install, speed-compiled): cold starts 1424/840/693 ms, no FATAL/ANR.
- **v0.5.2** 2026-12-18: full-screen browsing, swipe up to show the address bar (394cc5a, merge aae1558).
- **v0.5.1** 2026-12-18: Import from Firefox (brief 025), built-in reader view (`assets/extensions/reader/`; about:reader is not registered in GeckoView 162), AMO extensions, Site settings, update notice. Firefox Sync dropped for now: it needs a Mozilla-registered FxA client ID with Sync scope; the draft request was never merged and its branch no longer exists.
- **v0.5** 2026-12-18: settings in backup/restore, uBlock popup from the menu, media + PiP, saved passwords (DB v4, MIGRATION_3_4; `fallbackToDestructiveMigration` removed).
- **Search speed** 2026-12-17 (BUG-023): slow searches came from an uncompiled debug install, not app code. Use `orchestration/bin/install-phone.ps1`. Fission off (DECISIONS 2026-12-17).
- **uBlock Origin / WebExtensions** (brief 021) merged 2026-12-17.
- **v0.4.2** welcome-flash fix; **v0.4.1** private-tabs passcode; **v0.4** UX batches 2-4; **v0.3** high UX fixes; **v0.2** page prompts; **v0.1** 2026-12-15: all in the archive file with phone evidence.
- Public release prep 2026-12-16: MPL 2.0, rename to zen-android (unofficial), history rewritten (old commit hashes in older notes are stale), CI workflow removed on purpose (no CI); re-added for v0.6 on 2026-12-19.

## Phone and build procedure (release build, Xiaomi)
- Build: `.\orchestration\bin\verify-build.ps1` (debug assemble); release: `-Tasks ':app:assembleGeckoviewRelease' -Fast` (10-25 min, R8). Logs in `orchestration/runs/` (gitignored).
- Install: `.\orchestration\bin\install-phone.ps1` (does `adb install -r` then `cmd package compile -m speed -f`; an uncompiled build makes new-tab searches ~4 s). The Xiaomi shows an "Install via USB" prompt: tap it, retry once on `INSTALL_FAILED_USER_RESTRICTED`. A fresh install wipes app data (BUG-013); back up first.
- DB backup/restore on a release build: export with `am broadcast -n app.zen.browser/.backup.DbBackupReceiver -a app.zen.browser.action.EXPORT_DB`, `adb pull` from `/sdcard/Android/data/app.zen.browser/files/backup/`; restore = `sqlite3 <copy> "pragma wal_checkpoint(TRUNCATE)"`, push the .db to `.../files/restore/`, force-stop, start. Wireless adb: `adb connect` to the tls-connect port from `adb mdns services`.
- Cold start reference (release, compiled): 585-780 ms; first launch after install ~1-2 s.

## Open items
- Leftovers from the dropped release key (owner to clean up): four `ZEN_*` Actions secrets and four Actions variables holding the key and password in plain text, `<user folder>\zen-release.jks`, root `keystore.properties` (unused). A failed signing run leaves the Gradle daemon holding the .jks: `gradlew --stop`.
- DB backup/restore does not include preferences (DataStore): a reinstall loses the private-tabs passcode and settings (note 2026-12-16).
- Not device-checked: tablet tab strip (`ui/main/TabStrip.kt`; needs `wm density 190`, user OK each time), TalkBack custom actions on tab groups/tabs, light theme in places, Welcome-back flight, Always/Never app links, inactive-tab closing on real old tabs.
- L4 "default view for new tabs" from the UX audit (`docs/ux-audit-2026-12-15/REPORT.md`) is not done; containers (F4) deferred.
- Known deprecation warnings: value-based `BasicTextField` (`ZenChrome.kt`), `Slider` (`SettingsActivity.kt`).
- Accepted for v1.0.0, fix in the next release (audits of PR #48): low contrast of the selected option in segmented controls (light) and of a checked switch's thumb (dark); keyboard focus in Settings can land behind the frosted bar; light status icons over a bright private page on phones; welcome button highlight spills out; private title cut off in very short windows; glass content recorded when no glass is drawn; cookie line in the design mock; trailing space in `OFL-1.1.txt`.
- Seen on the phone 2026-12-22: a key pressed at the instant the address bar auto-completes can get lost (only at machine speed so far); an Essential keeps the full address it was added from, with one-time tokens (Reddit).
- Bugs seen, not fixed: after a download, a link opened in a new tab leaves an empty tab behind; select-all on focus is racy and the address field once focused itself on a cold launch; the "vertical tabs" pref only hides the rail; downloads list with real files (open/share/delete) never phone-checked. Details in the archive (grep `empty tab`, `racy`).
- Handoff files: `orchestration/tasks/HANDOFF-*.md` (older phases); new sessions write theirs with the `handoff` skill.

## Notes
- Releases: tag a commit on master with an annotated `vX.Y.Z`, bump `releaseTag` in `app/build.gradle.kts` first (it also names the APK), attach `pocket-zen-vX.Y.Z.apk` (release build signed with the debug key), record size and sha256 in the release notes.
- Wave 0 research summary: `docs/WORKFLOW.md` sections 1 and 9.
- 2026-12-12: orchestration set up (baseline `bbfecf9`); MVP direction in `MVP.md` and `DECISIONS.md`.
