# Handoff: v1-pbkdf2-thread (2026-12-20)
Budget: v1-pbkdf2-thread | lead Sonnet 5.5 | plan: 4 stages, 2 subagents (haiku 1, sonnet 0, opus 1) | stop at: ~60 tool calls | actual: ~45 tool calls, 2 subagents (haiku 1, opus 1), on plan
## Done
- `prefs/PasscodeChecker.kt`: PBKDF2 check on an injectable dispatcher (default Default), one-slot cache (stored hash + text), cached inside the worker.
- `MainViewModel`: `tryUnlockPrivate` is `suspend`, pins the hash it checked (also for the hash upgrade); `suggestAddress`/`openIncoming` use the checker.
- `ZenChrome` submit: coroutine, decides open-private vs navigate only after the answer (fail closed), text captured at Go, double Go ignored, bar reset to page URL if focus was lost mid-hash.
- `SettingsActivity` passcode dialog: hash/verify on Default, busy state ("Saving...", "Checking..."), dismiss mid-hash drops the result.
- `PasscodeCheckerTest` (injected StandardTestDispatcher).
## Verified
- CI `test` job on PR #22: pass (2m27s). Gradle not run locally (blocked in Claude shells).
- Opus review: no blockers; 2 findings fixed (blank bar on focus loss, cache in worker).
## Not done / not verified
- No phone check; Compose submit/dialog code has no UI test.
- `runBlocking` DataStore reads in the MainViewModel/SettingsViewModel constructors are still on main (out of scope).
## Next
- Owner phone check: Go with the passcode (also paste + immediate Go), Settings set/change/turn off, dismiss during "Saving...".
## Open decisions for the owner
- None.
## Lessons
- The branch name `v1-pbkdf2-thread` was taken by a stopped subagent's worktree; this PR uses `v1-pbkdf2-offthread`.
