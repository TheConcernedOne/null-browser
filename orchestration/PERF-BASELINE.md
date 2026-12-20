# Performance baseline

First baseline for the `performance` skill (skill PR #32). Limits in that skill's section 0 are computed from this file. Written 2026-12-20; commit `110e428` (master); release APK, installed with `install-phone.ps1` (dexopt `speed`).

Device class: Android 16, 8 GB RAM (7.8 GB reported), arm64, charged and plugged in at 42% (the skill asks for above 50%), no battery saver. A different class means re-baseline.

Public URLs (loaded-memory scenario, opened in this order by `am start -a VIEW`): `https://en.wikipedia.org/wiki/Android_(operating_system)`, `https://example.com`, `https://news.ycombinator.com`, `https://developer.android.com`, `https://www.mozilla.org`. The 30-tab run opens `https://en.wikipedia.org/wiki/<title>` for 31 titles (Mars to Photon), 2 s apart.

## Start time (ms, `am start -W` TotalTime)
| Scenario | Runs | Median | Min to max | Note |
|---|---|---|---|---|
| Cold | 5 | 559 | 547 to 589 | first run after install (775) discarded; every kept run `LaunchState: COLD` |
| Warm | 5 | 153 | 136 to 168 | see caveat |
| Hot | 5 | 88 | 84 to 97 | HOME, 3 s, launch |

Caveat: the "warm" runs pressed BACK 4 times, but `am` still printed "intent has been delivered to currently running top-most instance" for them, so the activity was not finished and they are close to hot. A real warm start (activity finished, process alive) is not yet measured; BACK on the one-tab empty page apparently does not finish the activity.

## Memory (PSS, MB, `dumpsys meminfo --package`, summed over processes; 1 run each)
| Scenario | Total | Largest process | Note |
|---|---|---|---|
| Idle, cold launch + 10 s | 222.7 | main 202.4 | blank tab |
| Loaded, 5 URLs + 15 s | 677.7 | gpu 199.8 | 5 tabs open; 2 `sandboxed_tab` processes live |
| After `send-trim-memory RUNNING_CRITICAL` + 5 s | 608.7 | main 206.9 | drop 69.0 MB (information only) |
| 36 tabs open (5 earlier + 31 new) | 953.2 | tab 245.7 | main 236.2, gpu 225.2, 2 tab processes |
| After "Close all tabs", no restart | 849.2 | n/a | memory is not returned right away |
| Idle after Close all + force-stop + cold launch + 10 s | 227.4 | n/a | back to idle |

Memory has one run per scenario because live pages vary; the loaded and 36-tab limits (median x 1.25) are weak until more runs exist.

## 36 tabs without OOM (DECISIONS: 30 tabs)
PASS. Main process pid unchanged before and after (it did not die), 0 lines of `FATAL EXCEPTION|OutOfMemoryError` in main, system and crash logs. Tab count shown in the tray: 36. "Close all tabs" (tray menu, then confirm) returned it to 1. Closing one by one was not done.

## APK size
101,147,811 bytes (`app-geckoview-release.apk`). Largest compressed entries: `lib/arm64-v8a/libxul.so` 62.9 MB, `assets/omni.ja` 14.4 MB, `classes.dex` 4.0 MB, `classes2.dex` 2.6 MB, `libcrashtools.so` 2.4 MB, `libgkcodecs.so` 2.2 MB.

## Known gaps
- Cold start 559 ms median is inside the `DECISIONS.md:38` target (2 s or less). v0.6.1 runs in STATE.md were 693 to 1424 ms; this build is faster in these 5 runs.
- Battery was 42% (below the skill's 50%); numbers may be slightly off. Redo at the next baseline.
