# README redesign mock: notes (Wave 2, v0.6.1)

Mock only. `README.md` is unchanged. Two directions, each as `a.md` / `b.md` (proposed README text) and `a.html` / `b.html` (approximate GitHub render, light and dark via `prefers-color-scheme`). Screenshots: `{a,b}-{light,dark}.png` (1000 px wide) and `{a,b}-{light,dark}-mobile.png` (390 px, 2x). `current-*.jpg` show what is on master now. Rebuild: `node build.mjs` (renders the .md with GitHub's own markdown API via `gh`, so GitHub's sanitizer decides what survives), then `python shots.py` (Playwright).

## What is wrong with the merged README
Centered banner + 5 shields badges + 4-link row before any content; a 900 px blurred "Placeholder / Coming Soon" hero; a 3-up table of 260 px placeholders with long captions; the first real fact is ~15 screen-lines down. The CuRate skeleton was copied, not just its ideas.

## Borrowed as ideas only
From CuRate: plain factual tone, a short scannable feature table, a section that states limits honestly, bold lead-ins. Left out: badge row, big banner, large images, centered header block.
From other Android apps (NewPipe, Organic Maps, Tusky, Vanadium, Fenix, IronFox; READMEs fetched 2026-12-20): say what it is in line one (Tusky's bare README fails this), state beta/fork status early, one clear install section, 2-4 badges at most, small fixed-width screenshots (NewPipe 160 px), plain prose beats marketing (Vanadium).

## Brand carried into the README
Calm, content-first, quiet chrome (PRODUCT.md / DESIGN.md). GitHub cannot be themed, so the brand is: the app icon tile (three concentric rings, peach `#F4B48A` on `#1B191D`, same geometry as `ic_launcher_foreground.xml`), sentence-case headings, no emoji, no hype words, and honest scope. No colour of our own on the page.

## GitHub constraints used
Alerts (`> [!NOTE]`), `<details>`, `<img width>`, `<p>` wrappers, SVG via `<img>`, tables with `<br>`: all rendered by the real markdown API in this mock. No inline CSS, no `<picture>` dark/light switching (the icon tile and placeholders are single files that read on both themes). Not verified on a live README: `#gh-dark-mode-only`, content-column width (mock uses 896 px box), SVG rendering through camo.

## Gemini audit (Gemini Carbon High via `agy-delegate`, text only)
agy is installed and signed in; `--tier pro` maps to a model name this plan lacks (use `--model "Gemini Carbon (High)"`). Headless agy could not open files (read permission auto-denied), so it audited the markdown pasted into the prompt plus a text description of the render, not the PNGs. I looked at the PNGs myself, including mobile.
Kept and applied: placeholder row moved below the fold and `&nbsp;` joins removed (overflowed 390 px); app icon got a hairline so the dark tile shows on a dark page; Download first in the link row, Alpha warning before it; platform needs moved into install step 1; Privacy moved up and "Less tested" made a bold lead; B's 5-column facts table became one line (it scrolled on phones); B's duplicate "What you get" / "Where it stands" merged (less-tested is a row, "Not here" is a 2-column table with reasons); B's link to zen-browser.app in the top note; credits trimmed to one trademark sentence; build command leads with `./gradlew`.
Ignored: swapping A's blue `[!NOTE]` for grey (the disclaimer should stand out; B shows the grey version so the owner can compare); wrapping A's short build section in `<details>` (A is meant to be fully visible); "ship A because B is AI-looking" (taste, B has since changed).
Dropped on purpose: "Run Gradle from a normal terminal." It reads as internal tooling advice in a public README (it is a Claude-shell quirk, see memory). Put it in CONTRIBUTING.md if wanted.

## Truth checks (v0.6.1)
Release v0.6.1 published 2026-12-19, asset `zen-browser-v0.6.1.apk` 101,062,671 B, release notes list SHA-256, arm64 only (`abiFilters`), minSdk 26 (Android 8.0), GeckoView 162, compileSdk platform 37.2, MPL-2.0. "Less tested" list from `orchestration/STATE.md` open items and the old README. Unchecked: whether the Website URL is live today.
