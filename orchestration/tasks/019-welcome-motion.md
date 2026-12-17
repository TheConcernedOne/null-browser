# Task: Redesign the Welcome / Welcome back screen with live, Zen-flavoured motion

## Goal
The welcome screen from brief 018 works but looks plain (title, text, button on a flat background). Rebuild its
visuals so it feels alive and clearly nods to Zen desktop: the three-ring mark, the calm tinted gradient "ground",
the peach accent, and the "page floats on the ground" grammar. Motion should look authored, not generated: eased,
staggered, layered, with a living background. Behaviour (what the buttons do, the picker, errors, back) stays the
same.

## Context
- Current screen: `app/src/main/java/app/zen/browser/ui/onboarding/WelcomeScreen.kt` (whole file, 123 lines).
  Public entry `WelcomeScreen(viewModel: OnboardingViewModel)` is called from `ui/main/MainActivity.kt:126`. Keep that
  signature. Keep `ZenMarkerOpenDocument` and the picker MIME list exactly as they are.
- State/logic (do NOT change): `app/src/main/java/app/zen/browser/onboarding/` (`OnboardingViewModel`,
  `OnboardingState.WELCOME`/`WELCOME_BACK(marker)`/`NONE`, `OnboardingError`, `uiState.busy`, `finish()`, `picked(uri)`).
- Theme tokens: `app/src/main/java/app/zen/browser/ui/theme/ZenTheme.kt`. Use `ZenTheme.chrome` (ground gradient,
  layers), `MaterialTheme.colorScheme.primary` (peach accent; dark `#F4B48A`, light `#9A4F28`), `ZenSpacing`,
  `ZenRadius`, `ZenTheme.motion` (`reduced` flag, `Emphasized`/`Standard`/`Exit` easings). Read only; do not edit.
- The ring mark geometry: `app/src/main/res/drawable/ic_launcher_foreground.xml` (108 canvas: radii 27 / 18 / 9.5,
  stroke 3.2 / 2.4 / 2.0, outer ring accent, middle onBackground at 75% alpha, inner at 45%). Redraw it in a Compose
  `Canvas` at hero size (about 168dp) with the same proportions, so the strokes can animate.
- Strings: `app/src/main/res/values/strings.xml:57-66` (`onboarding_*`). minSdk 26, Compose BOM already present.
  `Modifier.blur` only renders on API 31+; that is fine (it degrades to no blur).
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Design spec

### Layers (back to front)
1. **Ground**: `ZenTheme.chrome.groundBrush(...)` filling the screen.
2. **Living gradient ("aurora")**: 3 large soft radial blobs drawn in one `Canvas` (draw phase only, no
   recomposition per frame): peach (`primary`), lavender (`tertiary`), and a warm rose mixed from the two, each at
   low alpha (dark ~0.22–0.30, light ~0.16–0.22), radius ~0.6–0.9 of screen width. Each drifts on its own slow
   Lissajous path (periods 17s, 23s, 29s, deliberately not multiples) so the pattern never visibly repeats. Add a
   very faint static grain/noise overlay (procedural, cached once into an `ImageBitmap` or drawn with a seeded
   pattern; deterministic seed, no per-frame random) at ~3–4% alpha to kill banding.
3. **Hero ring mark**, centred in the upper part of the screen.
4. **Content column**: title, description / first-used line, error, actions, note. Max width 480dp as now.

### Entrance choreography (first appearance), all times from screen start
- 0ms: ground + aurora fade in 0 → 1 over 600ms (Standard easing).
- 120ms: hero group scales 1.18 → 1.0 with rotation 6° → 0°, 850ms, out-expo
  (`CubicBezierEasing(0.16f, 1f, 0.3f, 1f)`).
- Rings stroke-draw (sweep 0 → 360°, start at -90°, round caps): outer peach at 160ms, middle at 300ms, inner at
  420ms, each 900ms, in-out-cubic. Each ring's alpha 0 → its target alpha over the first 40% of its draw.
- 700ms: title, word by word: y +18dp → 0, blur 12dp → 0, alpha 0 → 1, 480ms out-expo, 70ms stagger. The word
  "Zen" in "Welcome to Zen" is the accent word: it lands 160ms after its neighbours and is painted with a peach
  gradient brush (`primary` → tertiary-tinted peach) that does one light sweep across it after landing (gradient
  offset animated over 900ms). Split the title by spaces at runtime from the string resource; the accent word is
  whichever word equals "Zen" (if none, no accent). "Welcome back" has no accent word; instead, its last word
  gets the peach brush.
- Description / first-used line: as a unit, y +12dp → 0, alpha, 550ms out-cubic, starts 140ms after the last
  title word starts.
- Actions panel: the primary button rises y +40dp → 0 with alpha, 600ms out-quint (`CubicBezierEasing(0.22f, 1f,
  0.36f, 1f)`), then 150ms after it lands a soft white light sweep crosses the button once (clipped to its shape).
  "I've used Zen before" and the note follow at +120ms and +220ms (fade + y +10dp).
- Stagger gaps must vary (not all equal) so it does not feel metronomic.

### Idle ("live") motion, after the entrance
- Rings breathe: each ring scale oscillates 1.0 ↔ 1.025 with sine easing, period ~5.2s, phase offsets 0 / 0.35 /
  0.7 of the period, so the breath ripples outward → inward.
- A short bright arc (~38° sweep, accent colour lightened, gradient-faded tail) orbits on top of the outer ring,
  one revolution per ~9s, linear rotation is acceptable here only because it is a continuous orbit.
- Very slow camera drift of the hero + aurora: translate up to ±6dp over ~14s (sine), applied via `graphicsLayer`
  on a wrapper.
- Tap on the ring mark: one ripple ring expands from the outer radius to ~2.2x with alpha 0.5 → 0 over 700ms
  out-cubic, plus `HapticFeedbackType.TextHandleMove` (or `LongPress` if not available). Multiple taps may overlap.
- All idle animation must read animated values in the draw phase (`drawBehind`/`Canvas`/`graphicsLayer {}` lambdas),
  not cause recomposition per frame.

### Welcome back variant
- Same layers. Rings do NOT draw in from zero: they start assembled at 60% alpha and play a "recognition" beat:
  two staggered ripples (0ms and 220ms after hero lands) and the outer ring flashes to full accent brightness
  and settles. The first-used line includes the date as today.

### Exit (on Get started / Continue)
- Disable the buttons immediately, light haptic (`HapticFeedbackType.Confirm` if available on the API, else
  `LongPress`, guard with try or SDK check as needed).
- Content fades and drops y 0 → +16dp, 260ms in-cubic, 40ms stagger, bottom-most first.
- Rings scale up through the screen (scale 1 → ~9, the inner area becomes transparent so the browser appears
  through the ring, i.e. the whole welcome surface fades to 0 while the rings expand), 520ms
  `CubicBezierEasing(0.7f, 0f, 0.84f, 0f)`-ish accelerate. Call `viewModel.finish()` when the exit finishes, exactly
  once. The welcome Surface must stop drawing an opaque background during the exit so the browser underneath shows.
- Back (`BackHandler`) keeps calling `viewModel.finish()` directly (no exit animation needed, but harmless if it
  runs the same exit).
- The picker path (`picked(uri)`) is unchanged; if it moves the state to WELCOME_BACK the screen should re-run the
  Welcome back beat for the new state (key the choreography on the state).

### Buttons and text styling
- Primary button: full-width pill (`ZenRadius.pill`), 56dp tall, filled with a horizontal gradient of `primary` →
  a slightly rose-shifted `primary`, text `onPrimary`, labelLarge. Press: scale 0.97 with a spring
  (`dampingRatio = 0.6f`, `stiffness = StiffnessMediumLow`).
- Secondary: text button, `onSurfaceVariant` colour, same press scale.
- Note: bodySmall, onSurfaceVariant, centred, as now. Optionally preceded by a tiny lock/document glyph — skip if it
  needs a new icon dependency.
- Title: displaySmall (or headlineLarge on narrow width < 360dp), SemiBold, centred, letterSpacing slightly tight.
- Error message: `AnimatedVisibility` (fade + expandVertically), error colour, as now.

### Reduced motion (`ZenTheme.motion.reduced == true`)
- No aurora drift, no breathing, no orbit, no camera drift, no blur. Everything is shown in its final state
  immediately (rings complete). Tap ripple disabled. Exit = immediate `finish()`.

### Accessibility
- Keep `paneTitle` + `isTraversalGroup` semantics. The ring Canvas is decorative except for its tap; give it no
  content description and `Modifier.clearAndSetSemantics {}` (the tap is a flourish, not a required action).
- Title words must be one text node for TalkBack: render the animated words in a container with
  `semantics(mergeDescendants = true) { contentDescription = fullTitle }` and clear child semantics, or equivalent.
- Contrast: text stays on the ground colour; aurora alpha must stay low enough that onBackground text keeps >= 4.5:1.
- Touch targets >= 48dp. Content stays scrollable (`verticalScroll`) for small screens / large font.

## Constraints
- Sandbox: workspace-write. Files you may change/create:
  - `app/src/main/java/app/zen/browser/ui/onboarding/WelcomeScreen.kt`
  - new files under `app/src/main/java/app/zen/browser/ui/onboarding/` (e.g. `ZenRings.kt`, `WelcomeAurora.kt`,
    `WelcomeMotion.kt`)
  - `app/src/main/res/values/strings.xml` only if you add a string (no existing string text changes).
- No dependency/version changes (no Lottie, no new libraries). Compose foundation/animation/material3 only.
  Follow AGENTS.md. Every new file starts with the MPL 2.0 header used in WelcomeScreen.kt.
- Do not touch `onboarding/` logic, `MainActivity.kt`, theme files or tests.
- No `Math.random()`/`Random()` without a fixed seed. No per-frame allocations in draw lambdas where avoidable
  (reuse Paths/Brushes via `remember` / `drawWithCache`).
- Gradle: do NOT run Gradle (the orchestrator builds and tests).

## Acceptance criteria
- [ ] `WelcomeScreen(viewModel)` signature unchanged; picker, error, busy-disable and back behave as before.
- [ ] Layers, entrance choreography, idle motion, Welcome back beat and exit implemented per the spec above.
- [ ] `viewModel.finish()` called exactly once per exit, after the exit animation (or immediately when reduced).
- [ ] Reduced motion shows the final static layout with no running infinite animations.
- [ ] Per-frame animation reads happen in draw/layer lambdas (state the places in findings with file:line).
- [ ] Code compiles by inspection against Compose BOM APIs present in the project (orchestrator runs
      `verify-build.ps1`).

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in
`files_changed`. In `open_questions`, list any spec item you could not do and why.
