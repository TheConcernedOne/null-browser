---
name: performance
description: Measure Zen's cold/warm start, memory and APK size on the phone against a measured baseline and report pass/fail with numbers. Use before a release or after a change that may cost speed, RAM or size.
---

# Performance

Uses the build, device and never-uninstall rules of `test-on-device`; read it first. Frame smoothness and jank are `ux-laws`, not here. Measure the same build type each time: release by default (`verify-build.ps1 -Tasks ':app:assembleGeckoviewRelease' -Fast` in the owner's Terminal panel, up to about 40 min), installed with `install-phone.ps1 -Apk app\build\outputs\apk\geckoview\release\app-geckoview-release.apk` (it speed-compiles and prints the dexopt status: expect `speed`, BUG-023). Debug numbers are "indicative only" and never compared with release. Quiet phone: charged above 50%, no battery saver, nothing else running. No serial, model, IP or port in any file.

## 0. Baseline first (no day-one failures)
Limits come from `orchestration/PERF-BASELINE.md`. If it is missing or lacks a metric, measure now and report "baseline set, no pass/fail". The file holds per metric: median, min to max, runs, build type, date, commit; and once, a non-identifying device class (Android version, RAM in GB) and the fixed public URL list. A different device class means re-baseline. Write the file only as a PR the lead reviews. Never loosen a limit to pass; re-baseline only when the owner agrees the cost is intended.
Limits: start = max(median x 1.15, baseline max); loaded memory = median x 1.25 (live pages vary); idle memory = median x 1.15; APK = baseline + 2 MB or 3%, whichever is larger. Compare the new run's median, never one run; on FAIL rerun the metric once before calling it a regression. A baseline that already misses `DECISIONS.md` (cold start 2 s or less; 30 tabs without OOM) is an existing gap, not a regression.

## 1. Start time (5 runs, report all)
Launch: `adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n app.zen.browser/.ui.main.MainActivity | Select-String 'LaunchState|TotalTime'`.
- Cold: `adb shell am force-stop app.zen.browser`, wait 2 s, launch. Discard the first run after an install. Keep only `LaunchState: COLD`.
- Warm: with the app running, `adb shell input keyevent KEYCODE_BACK` until the home screen (activity finished, process alive), wait 3 s, launch. Keep only WARM.
- Hot: `KEYCODE_HOME` instead of back, wait 3 s, launch. Keep only HOT.
Say which states you measured.

## 2. Memory
Reach one blank tab first (or record the restored tab count; cold launch restores the owner's tabs). After each scenario, `adb shell dumpsys meminfo --package app.zen.browser` prints one block per process (main and the `:tab` content processes), each with its own `TOTAL PSS`. Sum them for the total in MB and name the largest process.
- Idle: cold launch, wait 10 s.
- Loaded: the same 5 public URLs from the baseline file, opened with `adb shell am start -a android.intent.action.VIEW -d <url> app.zen.browser`, wait 15 s. Say how many sessions were live (`maxLiveSessions` is 5, or 2 on low-RAM).
- Trim: then `adb shell am send-trim-memory app.zen.browser RUNNING_CRITICAL`, wait 5 s, measure again. Report the drop in MB as information only (`TrimMemory.kt`).
- 30 tabs (once per release): note the tab count, `adb logcat -c`, open 30 tabs by the same intent 2 s apart. Pass only if the main process is alive after (`pidof`) and `adb logcat -d -b main,system,crash | Select-String 'FATAL EXCEPTION|OutOfMemoryError'` finds nothing; a killed `:tab` process is allowed. Close the test tabs one by one and check the tab count is back.

## 3. APK size
Release APK bytes: `(Get-Item app\build\outputs\apk\geckoview\release\*.apk).Length`. Breakdown: `Add-Type -AssemblyName System.IO.Compression.FileSystem`, open it with `[IO.Compression.ZipFile]::OpenRead` and list the 10 largest entries by `CompressedLength` (expect `lib/arm64-v8a`, GeckoView assets, `classes*.dex`, `res`). Compare with the baseline and, if useful, the latest GitHub release asset size.

## Report
Open with the verdict. Then at most 12 lines: `metric | scenario | runs (median, min to max) | baseline | limit | PASS/FAIL/baseline set`. Then the largest size contributors, "Not measured", and questions for the owner. Real regressions go in `orchestration/BUGLOG.md`.
