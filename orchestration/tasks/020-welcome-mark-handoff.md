# Task: Welcome ring mark flies into the new tab page ring mark on exit

## Goal
When the user leaves the Welcome / Welcome back screen (Get started / Continue), the big animated ring mark should
not just scale off-screen. It should fly and morph into the smaller ring mark on the browser's new tab page that
sits underneath, like a shared-element transition: the welcome background and text fade away, the rings travel to
the exact position and size of the new tab page mark, their stroke widths/radii/colours become that mark's, and at
the end the new tab page mark takes over seamlessly (no double image, no jump).

## Context
- Welcome screen (brief 019, already on this branch): `app/src/main/java/app/zen/browser/ui/onboarding/`
  - `WelcomeScreen.kt`: `WelcomeScene` exit logic lines ~139-160 (`finish` lambda, `motion.exit.animateTo(1f, 520ms)`
    then `viewModel.finish()`); the Surface `graphicsLayer { alpha = motion.surfaceAlpha() }` lines ~161-168 fades
    EVERYTHING including the rings — that has to change so the rings stay opaque during the flight.
  - `ZenRings.kt`: the ring Canvas (216dp box, 168dp canvas; radii 27/18/9.5 units, strokes 3.2/2.4/2.0 units,
    colours primary / onBackground@0.75 / onBackground@0.45; breathing, orbit arc, ripples, camera drift in the
    box `graphicsLayer`, `heroExpansion()` for the current exit).
  - `WelcomeMotion.kt`: `exit` Animatable, `leave()`, `surfaceAlpha()`, `heroExpansion()`, camera, breath.
- New tab page mark: `app/src/main/java/app/zen/browser/ui/main/ZenFrame.kt:232-241` `ZenMarkLarge(accent, ink,
  modifier, size = 72.dp)`: outer radius r-1.5dp stroke 2dp accent; middle r*0.68 stroke 1.5dp ink@0.40; inner
  r*0.38 stroke 1.25dp ink@0.22. Called once, from `NewTabPage` in
  `app/src/main/java/app/zen/browser/ui/main/BrowserViewport.kt:198` with `accent = colors.primary,
  ink = colors.onSurface` (colors is the private scheme when `isPrivate`).
- Composition: `app/src/main/java/app/zen/browser/ui/main/MainActivity.kt:122-129`:
  `ZenTheme { Box { BrowserScreen(viewModel); WelcomeScreen(onboardingViewModel) } }` — both in one compose root,
  so `boundsInRoot()` coordinates are comparable.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Design
1. **Anchor**: add a small shared holder, e.g. `class ZenMarkAnchor { var bounds: Rect? (mutableStateOf);
   var handoff: Boolean (mutableStateOf, true while the welcome rings are standing in for it) }` plus
   `val LocalZenMarkAnchor = staticCompositionLocalOf<ZenMarkAnchor?> { null }`. Put it in a new file
   `app/src/main/java/app/zen/browser/ui/main/ZenMarkAnchor.kt`. Provide one instance in `MainActivity`'s
   `setContent` around the Box (remember it).
2. **New tab page side**: in `NewTabPage`, only when `!isPrivate`, pass a modifier to `ZenMarkLarge` that
   reports `boundsInRoot()` to the anchor via `onGloballyPositioned`, clears it in a `DisposableEffect` on
   dispose, and draws with alpha 0 while `anchor.handoff` is true (use `graphicsLayer { alpha = ... }` reading the
   state in the layer lambda). Keep `ZenMarkLarge`'s signature backwards compatible (prefer just the modifier).
3. **Welcome side, exit**:
   - When the exit starts and not reduced motion: if `anchor?.bounds` is non-null and non-empty, run the
     **handoff exit**; otherwise run the existing scale-through exit unchanged.
   - Handoff exit (~720ms total, one Animatable 0→1; flight easing e.g. `CubicBezierEasing(0.2f, 0f, 0f, 1f)`):
     - Set `anchor.handoff = true` at the start (NTP mark invisible).
     - Text/actions leave as now (fade + drop, quick, staggered) in the first ~260ms.
     - Ground + aurora fade to 0 over ~120ms→520ms so the browser shows through. The rings must NOT be inside the
       layer whose alpha fades; restructure the layers so the ring layer is separate (e.g. ground/aurora/content
       in one faded layer and the rings drawn in an overlay sibling positioned by their measured root bounds, or
       keep the rings where they are but stop applying the surface alpha to them).
     - The rings translate from their current centre (measure the ring canvas with `onGloballyPositioned`
       `boundsInRoot()`, include the current camera offset so there is no jump) to the anchor centre along a
       slight curve (lerp x with the flight easing and y with a slightly different easing so the path arcs), and
       scale so the outer ring radius lands on the NTP outer radius (anchor width/2 - 1.5dp).
     - Simultaneously morph per ring: radius ratios 1/0.667/0.352 → 1/0.68/0.38 (relative to outer), stroke widths
       (in screen px after scale) from welcome widths → 2dp / 1.5dp / 1.25dp, middle/inner colour from
       onBackground@0.75/0.45 → onSurface@0.40/0.22, outer stays primary. Breathing amplitude, the orbit arc and
       ripples fade to 0 in the first ~300ms; camera drift lerps to 0. Draw full circles (sweep 360) throughout.
     - At the end: stop drawing the welcome rings and set `anchor.handoff = false` in the same frame, then call
       `viewModel.finish()` exactly once (existing guard logic stays). If finish fails with SAVE_FAILED the existing
       recovery restores the scene; also reset `anchor.handoff = false` and the flight state there.
   - Welcome back uses the same exit.
   - Reduced motion: unchanged (immediate finish, no handoff). Back button: unchanged.
   - `anchor.handoff` must never be left true: also reset it in a `DisposableEffect` onDispose of the scene.
4. Keep every per-frame read in draw/layer lambdas (no per-frame recomposition), as in brief 019.

## Constraints
- Sandbox: workspace-write. Files you may change/create:
  - `app/src/main/java/app/zen/browser/ui/onboarding/*.kt`
  - `app/src/main/java/app/zen/browser/ui/main/ZenMarkAnchor.kt` (new)
  - `app/src/main/java/app/zen/browser/ui/main/ZenFrame.kt` (only `ZenMarkLarge`, if needed)
  - `app/src/main/java/app/zen/browser/ui/main/BrowserViewport.kt` (only `NewTabPage`'s mark call)
  - `app/src/main/java/app/zen/browser/ui/main/MainActivity.kt` (only providing the anchor in `setContent`)
- No dependency/version changes. Do not change onboarding logic in `app/src/main/java/app/zen/browser/onboarding/`.
  New files start with the MPL 2.0 header.
- Gradle: do NOT run Gradle (the orchestrator builds and tests).

## Acceptance criteria
- [ ] With the new tab page underneath, Get started / Continue makes the rings travel and morph into the NTP mark;
      the NTP mark is hidden during the flight and visible right after, at the same spot (no flash, no double).
- [ ] Rings stay fully opaque during the flight while the welcome background and content fade out.
- [ ] Without an anchor (a web page is open underneath, or private NTP), the old scale-through exit runs.
- [ ] `viewModel.finish()` still called exactly once; reduced motion and back unchanged; `handoff` never stuck true.
- [ ] Per-frame reads stay in draw/layer lambdas (cite file:line in findings).

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in
`files_changed`. In `open_questions`, list any spec item you could not do and why.
