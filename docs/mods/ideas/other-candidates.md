# Other candidates (unranked)

The owner liked four ideas from a call; that is not a closed list. These come from desktop Zen precedents we could cite. **Unranked, not scoped, not mocked.** Sources S1-S13 are in `../SPEC.md`. Not listed on purpose: Glance, Essentials, Compact mode (separate v1 work).

| Candidate | Desktop precedent | Android note | Rough size |
|---|---|---|---|
| Per-site page style ("Boosts") | Release 1.27.1b names "Boosts" next to mods in backups [S10] (Verified text; Boost behaviour not read) | The unused `Boost` Room entity (`model/Tab.kt:113-122`) suggests it was once planned; MVP says "boosts" not planned (`orchestration/MVP.md:47`). Needs page CSS: Option C in `SPEC.md`. | L |
| Mod/settings export and import as a file | Mods exported as JSON and imported (Reported only, bot-answered discussion) [S12]; backup keeps mods [S10] (Verified) | Option B in `SPEC.md`; also a way to carry theme/gesture choices to a new phone without Google Auto Backup. | M |
| Editable shortcuts / action map | "Settings > Keyboard Shortcuts" edit [S9] (Verified) | Only if a hardware keyboard matters (Inference: unlikely for a one-phone owner). Overlaps `ideas/gestures.md`. | S-M |
| Mod options in a settings screen (per-mod preferences) | `preferences.json` renders checkbox, dropdown, string rows in settings [S4] (Verified) | Same row types already exist in `SettingsActivity.kt` (switch, radio). Pattern for phase 3 packs. | S |
| Workspace/space theme colours | Workspace "Change Theme Colors" (issue title only) [S11] (Verified title) | Workspaces are not shipped (`PRODUCT.md` L25, tab groups instead); would attach to tab groups. | M |
| Tab and sidebar text size | Registry mod "Tab Text Size" (listing text only) [S1] (Reported) | Ties to system font scale and `DESIGN.md` L154 (address text >= 16 sp); partly an accessibility setting. | S |
| Zoom and text scale per site | Zoom shortcuts [S9] (Verified) | Global text scale and zoom exist (`gecko/EngineSettings.kt:102-104,120-122`); per-site is new. Overlaps `ideas/reading.md`. | M |
| Hide or reorder toolbar buttons | Zen compact-mode hides toolbar/sidebar [S8] (Verified); community mods hide small buttons [S1] (Reported) | Part of `ideas/layout.md`. | S |
| Release-note style "what changed in my mods" | Release 1.24.3b mentions perf of mods on new windows [S10] (Verified text) | Not needed unless packs (phase 3) ship. | - |

Not carried over, with reason: userChrome.css editing [S2] (no desktop chrome on Android, Inference); a store UI [S1] (needs a server or fetch, breaks the no-network claim by default, `PRIVACY.md` L12).
