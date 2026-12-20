---
name: frame-check
description: Catch visual glitches in Zen's animations (white flash, blank or wrong frame) by recording the phone and measuring frames, or by stepping the Compose clock in a test. Use after an animation change.
---

# Frame check

Finds glitches you can see frame by frame; frame rate and jank numbers are `ux-laws` (gfxinfo), not here. Setup, install and device rules: `test-on-device`. Output in `orchestration/runs/frames-<yyyyMMdd-HHmmss>/` (gitignored, local: frames can show personal pages). Every flagged frame is evidence: time, numbers, PNG.

## A. On the phone (needs `ffmpeg`; covers screen and window changes)
1. Baseline first: record one known-good animation the same way and note its normal luma range; thresholds below are proposals, tune them on that.
2. Record: `$j = Start-Job { adb shell screenrecord --time-limit 6 /sdcard/fc.mp4 }`, trigger the animation with `adb shell input tap/swipe`, `Wait-Job $j` (screenrecord exits at the limit, so the file is finished), `adb pull`, then `adb shell rm`. Screenrecord is variable frame rate (frames only when the screen changes) and private or secure windows record black: skip those screens, and say so.
3. Per-frame numbers: `ffmpeg -i fc.mp4 -vf "signalstats,metadata=print:file=luma.txt" -f null -` (keys `YAVG`, `YMIN`, `YMAX`, `UAVG`, `VAVG`, with `pts_time`). Frames: `ffmpeg -i fc.mp4 -fps_mode passthrough f%04d.png` (older ffmpeg: `-vsync 0`). Video is usually limited range (Y 16 to 235): keep thresholds inside it.
4. Flag (proposed): **flash** = a run of 1 to 3 frames whose `YAVG` is more than 25 (0 to 255) above the frames before and after and then returns (Zen is dark by default, so a bright spike is the usual white flash); **blank** = `YMAX - YMIN` under 8 where the neighbours are not flat; **wrong** = `UAVG` or `VAVG` shifts by more than 15 for a frame (colour cast). Print the `pts_time` gap to the neighbours (variable frame rate). Real start and end of a transition are not flags.
5. For each flag keep the frame before, at and after as PNGs, plus a line `t=<s> Y=<a>/<b>/<c> kind`. Only the owner judges "wrong": show the frames as a question.

## B. In a test (Compose clock; Zen's own Compose UI only)
Not the window or activity background and not GeckoView page content, so a white flash between screens is found by A, not here. Use an instrumented Compose test: `createComposeRule()`, `mainClock.autoAdvance = false`, then in steps of 16 ms `mainClock.advanceTimeBy(16)` and `onRoot().captureToImage()`, computing mean luma per step and asserting no spike beyond the proposed limit; save PNGs of failing steps.
This is new infrastructure, so ask the owner first. `ui-test-junit4` is declared but `app/src/androidTest` does not exist and the Compose BOM is only on `implementation` (resolution untested; adding it is a dependency change, AGENTS.md rule 3). `:app:connectedGeckoviewDebugAndroidTest` installs a test APK and by default uninstalls the app afterwards, which would wipe the owner's tabs and data: state that in the ask, back up first, and use a spare device or `android.injected.androidTest.leaveApksInstalledAfterRun=true` (untested). Gradle runs in the Terminal panel.

## Report
Open with the verdict. List each flagged frame: screen, animation, time, numbers, PNG files. Then "Questions for the owner" (wrong frames) and "Not covered" (private screens, web content). Real glitches go in `orchestration/BUGLOG.md`.
