---
name: crash-fix
description: Fix a Zen crash from a stack trace or phone logcat: find the root cause, write a test that fails because of it, then the smallest fix that passes it. Use when the app crashes or ANRs.
---

# Crash fix

Cause first, test second, fix third. Touch only the bug: no refactor, rename, reformat or "while here" change. Gradle runs only in the owner's Terminal panel (AGENTS.md; Robolectric tests need the no-space `user.home` setup there). At most 2 fix attempts, then report to the owner. **Big issue** (the cause is a design flaw, spans modules, needs a refactor, or risks data loss or security): stop, do not patch around it, and come back with 2 or 3 options, each with cost, risk and what could break later, plus a recommendation; the owner chooses.

## 1. Get the trace
Given one, use it. Otherwise reproduce on the phone with `test-on-device` (launch, then its capture step: `logcat.txt` in `orchestration/runs/device-<ts>/`, gitignored, local only: logs can hold personal pages). Read only the exception line, every `Caused by`, and the top frames in `app.zen.browser`. For an ANR logcat has only the "ANR in" line and CPU usage; the thread stacks are in `/data/anr`, which an unrooted phone cannot read: use `adb bugreport <folder>` (a zip with personal data: keep local, read only the traces) .

## 2. Known already?
Search `orchestration/BUGLOG.md` for the exception text and file (AGENTS.md rule 8). A known entry: apply or extend its fix, do not start over.

## 3. Root cause (evidence, not guess)
Open the top app frame (`file:line`), follow the bad value back to where it came from, and write one sentence: "X is null/over/out of order because Y, at `file:line`". Anything not confirmed in code is labelled inference. If two causes fit, name the check that tells them apart. Device-only causes (GeckoView, permissions, process death) say so.

## 4. Failing test first
Add a JVM unit test under `app/src/test/java/app/zen/browser/<area>/` (JUnit4, `kotlinx-coroutines-test`, Robolectric when Android classes are needed) that hits the root cause, not just the symptom. Run only that area, in the Terminal panel:
`.\orchestration\bin\verify-build.ps1 -Tasks ':app:testGeckoviewDebugUnitTest' -ExtraArgs '--tests','app.zen.browser.<pkg>.*'`
Quote the failure: it must fail with the crash's exception or the assertion for the cause, not a compile error. If the cause cannot be reached from the JVM, say so and use the phone repro as the test (exact steps, expected log line absent); never fake a passing-looking test.

## 5. Smallest fix
Change the fewest lines that make the test pass; keep the test untouched. Rerun the area tests, quote the pass. A neighbouring bug you notice goes in the report, not in the diff.

## 6. Prove and record
- Phone available: rebuild, `test-on-device` install, repeat the repro steps, and quote that `FATAL EXCEPTION` no longer appears.
- Append the `orchestration/BUGLOG.md` entry (its format, include "tried and failed"). Then run the `lessons-loop` capture step: what this run taught, so it is not repeated.
- Commit test and fix as `fix(<area>): <subject>` with the cause in the body only if the brief says to commit (AGENTS.md rule 6); the PR goes through `pre-pr-check`.

## Report
Cause (file:line), test name and its before/after output, the diff size, what was not verified.
