---
name: ui-check
description: Check Zen's screens on the phone with evidence: screenshots in light/dark, small/large and 1.3x/2x font, a uiautomator dump for targets and labels, contrast, mocks. Use after a UI change.
---

# UI check

Builds on `test-on-device` (build, install, launch, device rules; read it first). Evidence only: every finding needs a dump node, a measurement or a screenshot. Taste calls (spacing, look, copy) go to the owner as questions, not findings. Output goes in `orchestration/runs/ui-<yyyyMMdd-HHmmss>/` (gitignored); screenshots and dumps can show personal pages, so keep them local. No serial, IP or port in any file.

## 1. Set up, and always restore
Record the owner's values first: `adb shell wm size`, `adb shell wm density`, `adb shell settings get system font_scale`, `adb shell cmd uimode night`. States:
- Dark is the app default. For light the owner sets Settings > Miscellaneous > Light colours to "Follow system" once; then toggle `adb shell cmd uimode night yes|no` (check the screenshot: some ROMs ignore it).
- Small: `adb shell "wm size 720x1280; wm density 320"`. Large: `adb shell "wm size 1600x2560; wm density 320"`. Default: the recorded values.
- Font: `adb shell settings put system font_scale 1.3`, then `2.0`.
Restore every recorded value in one `adb shell` line (`wm size reset` / `wm density reset` only if there was no override) even after an error, and tell the owner their "Light colours" choice may need setting back.

## 2. Screens and states
Main (page, toolbar, tab tray, menu), Settings, History, Bookmarks, Downloads. The last four are not exported, so `am start` is refused: reach them by `adb shell input tap x y` from node bounds, navigation entries only, never switches or radio buttons. Matrix: {dark, light} x {small, default, large} at font 1.0, then default size at 1.3 and 2.0 in both themes. Per state:
- `adb shell uiautomator dump /sdcard/ui.xml`, `adb pull` it, `adb shell rm /sdcard/ui.xml`. If it says "could not get idle state" (spinning load arc), wait for the page, retry once, else record "dump failed".
- `cmd /c "adb exec-out screencap -p > <folder>\<screen>-<state>.png"`.

## 3. Checks (parse the XML)
Use only `package="app.zen.browser"` nodes and skip GeckoView subtrees (web content is not ours). dp = px x 160 / the density active in that state. Skip nodes touching a screen or scroll edge (clipped bounds): scroll and dump again.
- **Targets:** `clickable` or `checkable` nodes under 48x48 dp (DESIGN.md: at least 48dp).
- **TalkBack:** a clickable node with no `text` and no `content-desc` on it or any descendant (Compose merges child labels into the parent).
- **Overlap or cut-off:** intersecting sibling text bounds (the tab-count ring and badges overlap on purpose: skip them). Cut-off and ellipsis are seen on screenshots only, mostly at 1.3x and 2.0.
- **Contrast:** crop each text node's bounds, take the darkest and lightest pixel clusters (not the average), compute the WCAG ratio: under 4.5:1 is a finding (3:1 when bounds height is about 24sp or more, or 19sp bold, and for icons). Over a gradient or image say "not measured".
- **Mocks:** `git fetch origin; git branch -r --list 'origin/*-mock'`, then `git ls-tree -r --name-only origin/<branch> docs/design/` (SPEC.md, a.html, b.html). Compare with the approved direction and DESIGN.md tokens and anatomy: a difference is a finding, a preference is a question. No mock for a screen: say so.

## 4. Report
At most 10 lines, worst first: `screen | state | check | evidence | screenshot file`. Then "Questions for the owner" (taste). Then the states not covered. Real bugs go in `orchestration/BUGLOG.md`.
