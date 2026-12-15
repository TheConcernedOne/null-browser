---
version: 1
slug: "a-app-zen-browser-ui-main-mainactivity-kt-82ac8ae6"
primary_target: "app/src/main/java/app/zen/browser/ui/main/MainActivity.kt"
related_targets: ["app/src/main/java/app/zen/browser/ui/theme/ZenTheme.kt"]
---

# Surface brief: Zen-android app shell (whole app)

Scope: whole app (browser chrome, page frame, new-tab page, menu, tab manager + groups, tab strip, Settings, History, error page, splash/launcher). Mode: Operate. Audience: the single daily user, phone, mostly dark theme. Constraints: keep every flow; light layout changes allowed; fixed Zen palette (no wallpaper colour); no clone of Zen desktop; no hidden gestures; no speed regression.

## Direction contract
- THESIS: The phone browser that frames the page like Zen desktop does: the web page floats as a rounded card on a calm tinted gradient ground. It refuses the category default of a flat toolbar bolted to an edge-to-edge page.
- OWN-WORLD: Graphite gradient ground (#1C1A1F to #262024 dark; warm stone #EEE8E4 to #E4DCD8 light); page card radius 16dp inset 6dp; controls are translucent white/ink layers on the ground (8% rest, 12% selected); one peach accent #F4B48A (dark) / #9A4F28 (light) only on live or pressable things; private = the same grammar in deep plum with a doubled ring. Zen ring mark (two concentric rings) as the brand mark and tab counter.
- STORY: The user sees the page first, recognises Zen in the floating card and ring, reads host and load state at a glance, taps the ring to manage tabs, and everything they used before is where they expect.
- FIRST VIEWPORT: Status bar on ground; page card filling the space between status bar and a 64dp bottom bar (or top bar when the pref is top); bar on the ground: back, translucent 42dp address pill (lock + host), ring tab counter whose outer ring draws a peach loading arc, overflow menu.
- FORM: candidate 7 of 7 grounded (Zen ring mark as the signature move); seed:366ee4e0a10626dd.
- FINISH: "unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance"

Raises: state by ring form (emission rail); accent only on actionable/live (warm consumer); only current tab/group in full colour (catalog sleeve); one motion grammar, 300 ms emphasized (guide map).
