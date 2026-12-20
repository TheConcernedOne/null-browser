# Idea: Themes

Size: **M** (presets only) to **L** (custom colours, import). Status: not scheduled. Sources S1-S13 are in `../SPEC.md`.

## User story
As the owner, I want to pick how the browser looks beyond light/dark, so it feels like mine, without the page or the private-tab purple losing meaning.

## Desktop-Zen precedent
- Mods store lists community themes and plugins; install is one click [S1][S3] (Verified).
- Themes are CSS for the desktop chrome, loaded from `userChrome.css` once a legacy pref is on [S2] (Verified). This part does not carry over.
- Mods can expose options (checkbox, dropdown, string) that the CSS reads [S4] (Verified). The option types carry over, as a pattern.
- Zen has theme "grain" options (release 1.24.1b) [S10] and workspace "Change Theme Colors" (issue title only) [S11] (Verified existence; behaviour not read).
- Zen says it has no plans for a mobile version [S7]; so no Android theme or mod format exists to copy (Inference).

## Feasible on Android / GeckoView
- **App chrome colours: yes, in Compose.** `ZenTheme()` picks a scheme from `ThemeMode` (`ui/theme/ZenTheme.kt:321-356`); schemes at `:223` (light), `:262` (dark), `:199` (private). An accent choice means a second set of accent tokens per scheme. `PrefKeys.kt:24-25` already declares a `PALETTE` key nobody reads (cleanup candidate).
- **Page colours: partly.** `EngineSettings.kt:81-86,99,117` maps theme to Gecko's colour scheme (light/dark/system), so sites that honour `prefers-color-scheme` follow it. No force-dark setting exists (`EngineSettings.kt`, none found). Forcing dark on arbitrary pages is a Gecko pref question (not verified).
- **Constraints from the design system:** palette is fixed, Material You is off (`DESIGN.md` L115); accent only on pressable or live things (L142); lilac/plum only on private (L144). Any accent preset must keep 4.5:1 text contrast and the Live Accent rule.

## Data / storage
DataStore keys in `prefs/PrefKeys.kt` (each needs a consumer, header rule `:7-10`): `zen.theme.accent` (enum id from a fixed list). Phase 3 packs add a pack id, no colours stored beyond the enum. Custom hex input is out of scope (contrast cannot be guaranteed). Backed up by Auto Backup with the other prefs (`backup_rules.xml:4-8`).

## UI entry points (words and ASCII; mock first)
Today "Light colours" sits under Settings > Miscellaneous (`ui/settings/SettingsActivity.kt:186,470-477`). Accent could sit beside it, or both could move to Appearance (owner choice):
```
Appearance
  Light colours        ( ) Off (o) Follow system ( ) Always
  Accent               [ swatch ] x 4-6   <- names and colours come from the mock
  Preview              (mini toolbar + tab card in chosen accent)
  Reset to Zen default
```
No gesture, no hidden entry. Private tabs ignore the accent.

## Risks
- Security: none for presets (enum only). Custom CSS themes would be Option C in SPEC.md; not proposed here.
- Performance: negligible; recomposition on change only.
- Privacy: no network, no new data; accent is a prefs value that goes to Google Auto Backup like the other prefs (`PRIVACY.md` must keep saying so).
- Product: weakens "fixed own Zen palette" (`PRODUCT.md` L31). Owner decision D1. Accessibility regressions in light mode are the likeliest bug.
- Licence: do not copy store themes (CC BY-NC-SA 4.0 [S6]) into the app without a decision (D6).

## Acceptance criteria
1. 4-6 accent presets, each passes 4.5:1 for text on its surfaces in light, dark and with 200% font scale (checked, numbers recorded).
2. Default install looks unchanged from today.
3. Private tabs and the passcode screen stay plum/lilac in every preset (`DESIGN.md` L144, L197; the passcode screen part is Inference).
4. Choice survives restart, backup restore and "Reset".
5. Unit test: every preset id maps to a scheme; unknown stored id falls back to default.
6. `PRIVACY.md` unchanged or updated in the same PR; no new `INTERNET` use.
