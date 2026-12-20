---
name: test-on-device
description: Build the debug APK, install it on the owner's phone, launch it, smoke check it, and on failure capture logcat and a screenshot. Use to see a change on the phone.
---

# Test on device

Gradle fails in Claude's shells (loopback blocked, AGENTS.md): run build steps in the user's Terminal panel (`mcp__terminal__run_in_terminal`); if `adb` fails in your shell, use the panel too. Package `app.zen.browser`, launcher `app.zen.browser/.ui.main.MainActivity`. Never uninstall (wipes data, BUG-013). Never write a device serial, IP or port into a file, commit or PR.

## 1. Build
`.\orchestration\bin\verify-build.ps1` (debug assemble, log in gitignored `orchestration/runs/`). Only a `BUILD SUCCESSFUL` line counts; on failure stop and report the key lines.

## 2. Device
`adb devices` must list one device in state `device`, else stop. Wireless: `adb pair` once if the PC is unpaired, then `adb mdns services` and `adb connect` to the tls-connect entry. With several devices add `-Serial` / `adb -s`, value from the owner at run time.

## 3. Install, cold launch
`.\orchestration\bin\install-phone.ps1` (`install -r`, then `compile -m speed -f`; uncompiled debug is ~4x slower, BUG-023). Xiaomi: the owner taps "Install via USB"; retry once on `INSTALL_FAILED_USER_RESTRICTED`. On `INSTALL_FAILED_UPDATE_INCOMPATIBLE` (signature) stop and ask the owner.
Then `adb shell am force-stop app.zen.browser; adb logcat -c; adb shell am start -W -n app.zen.browser/.ui.main.MainActivity` and note `TotalTime`.

## 4. Smoke check (wait ~5 s; all must hold)
- `adb shell pidof app.zen.browser` prints a pid; `adb shell ps -A | Select-String app.zen.browser` also shows the `:tab` content process.
- `adb shell dumpsys activity activities | Select-String ResumedActivity` names `app.zen.browser/.ui.main.MainActivity`.
- `adb logcat -d -b crash,main,system,events | Select-String 'FATAL EXCEPTION|AndroidRuntime|ANR in app.zen.browser|am_anr|app.zen.browser.*has died'` finds nothing for the app.
Report pass or fail per line. This proves launch only; feature checks are the owner's by eye.

## 5. On failure capture
`New-Item -ItemType Directory -Force orchestration\runs\device-<yyyyMMdd-HHmmss>`; there:
- `adb logcat -d -b crash,main,system,events | Select-String 'app.zen.browser|AndroidRuntime|FATAL|Gecko.*crash'` to `logcat.txt`.
- `cmd /c "adb exec-out screencap -p > orchestration\runs\device-<ts>\screen.png"` (PowerShell 5.1 corrupts binary `>`).
Summarise in at most 5 lines: failed step, first exception and top app frame, screenshot path, likely cause marked as inference. Both files can show personal pages or private tabs: keep local, never commit or paste. Log real bugs in `orchestration/BUGLOG.md`.
