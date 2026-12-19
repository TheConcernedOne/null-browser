# Handoff: README redesign mock (2026-12-20)
Budget: Sonnet 5.5 lead; 3 Haiku research subagents (CuRate+current README, brand, web READMEs); 1 Gemini Carbon audit via agy (~44k tokens); no Opus. Actual: as planned, no review-gate needed (docs/design only, no app code).
## Done
- `docs/design/readme-mock/`: `a.md`/`a.html` (A: prose-led, app icon, note box, bullet lists), `b.md`/`b.html` (B: facts line, feature table, "not here" table with reasons, collapsed build), `assets/` (app-icon.svg, 3 placeholder SVGs), `NOTES.md` (research, audit kept/ignored, truth checks), `build.mjs`, `shots.py`, screenshots `{a,b}-{light,dark}[-mobile].png`, `current-*.jpg` (rejected README).
- `README.md` untouched. No app code, no Gradle.
## Verified
- `node build.mjs` renders both via GitHub's markdown API (alerts, details, img width all survive). `python shots.py` produced 8 PNGs; I looked at light/dark desktop and dark mobile for both.
- Release facts: `gh release view v0.6.1` -> `zen-browser-v0.6.1.apk` 101,062,671 B, SHA-256 in notes. Website returned HTTP 200.
## Not done / not verified
- Not rendered on a live README (only GitHub's markdown API + hand-made CSS), so width, camo'd SVGs and dark-mode details may differ slightly.
- Gemini saw text only (headless agy cannot read files); PNGs judged by me.
- Mobile placeholder row and light mobile not re-viewed after the last tweak (dark mobile A and light desktop B were).
## Next
- Owner picks A or B (or mixes); then a build session replaces `README.md` and adds real screenshots to `docs/readme/` (delete hero/step placeholder PNGs). Done = README on master matches the approved mock, rendered check on GitHub.
## Open decisions for the owner
- Blue `[!NOTE]` box (A) or grey blockquote (B) for the unofficial notice?
- Keep "Run Gradle from a normal terminal"? Left out; it reads as internal advice.
- Keep the "AI coding assistants" sentence in Contributing (carried from the old README)?
## Lessons
- `agy-delegate --tier pro` fails on this plan; use `--model "Gemini Carbon (High)"`. Headless agy auto-denies read_file: paste the content into the prompt instead of `--dangerously-skip-permissions`.
- Port 8765 on this PC is another project's server; use a high random port for local previews.
