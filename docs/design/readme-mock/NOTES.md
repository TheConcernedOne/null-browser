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

## Direction C (owner feedback round, built on A)
Brief: centered header with the real app mark, one-line unofficial/Alpha notice, more visuals and fewer words, no "not here" section, about two screens. Files: `c.md`, `c.html`, `c-{light,dark}.png` (1000 px), `c-{light,dark}-mobile.png` (390 px), `gen-assets.mjs` (regenerates `assets/tile-*` and `assets/phone-*`, light and dark), `assets/app-icon.svg` and `assets/app-icon-512.png`.
- Mark: the launcher icon (`ic_launcher_foreground.xml` rings on the `#1B191D` icon ground), redrawn as SVG with a hairline so it shows on a dark page. No earlier logo exists in git history (the old README had none). For the final README copy `app-icon.svg` / `app-icon-512.png` to `docs/readme/`.
- Eight 152 px icon tiles (2-3 word captions, drawn in the app palette: peach accent, lilac only for Private tabs; no emoji) and three dashed "Coming soon" phone wireframes (160 px). Both come as light and dark SVGs switched with `<picture>` `prefers-color-scheme`; each file is a self-contained card, so a mismatch (GitHub follows the OS, not its own theme override) still reads.
- Page is about 1.5 screens on desktop; no sentence longer than one line except the footer. Dropped on purpose (owner): "what is not here", Less tested list, long feature copy. Kept: privacy line (now in the footer), AI-assistants sentence (flag: owner may cut), trademark sentence (shortened).
- Review: agy accepted images this time (session-only `--settings` allow-rule for `read_file` on the mock folder; `agy --print=...`; a first try died on an MCP call, rerun with "use only read_file"). Round 1 findings applied: fixed-width phones and bigger labels, dashed placeholders, light-theme variants via `<picture>`, horizontal 4x2 / 2x4 tiles, privacy line to the footer, floating page card in the Browse wireframe, `<br>` after tile 4. Round 2 (verification) applied: stronger tile/frame borders, 152 px tiles so two fit a 360 px phone, off-toggle contrast, 160 px phones.
- Ignored: wrapping tiles in links (an image-only link to the raw SVG is GitHub's default and harmless); dropping "Releases" from the link row (owner asked for it); adding "(unofficial)" to the H1; further DESIGN.md fidelity in the Settings wireframe (it is a placeholder). Known: on a 390 px phone the third phone wraps alone under the first two; the H1 underline splits name and tagline (GitHub styles every h1).
