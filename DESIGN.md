---
name: Zen Browser for Android
description: A phone browser that floats the page as a rounded card on a calm tinted ground, marked by the Zen rings.
colors:
  graphite-ground-top: "#221E25"
  graphite-ground-mid: "#1B191D"
  graphite-ground-low: "#251F24"
  graphite-card: "#211E24"
  graphite-tile: "#2B282D"
  graphite-tile-strong: "#38353A"
  pale-ink: "#EDE7EC"
  pale-ink-muted: "#B8AFB6"
  peach-ember: "#F4B48A"
  peach-ember-ink: "#4A2612"
  stone-ground-top: "#F2ECE8"
  stone-ground-mid: "#EDE6E2"
  stone-ground-low: "#E6DDD9"
  stone-card: "#FCFAF8"
  stone-tile: "#E3DCD8"
  stone-tile-strong: "#D8D0CC"
  dark-ink: "#231E22"
  dark-ink-muted: "#5A5156"
  burnt-sienna: "#9A4F28"
  plum-ground-top: "#34204A"
  plum-ground-mid: "#261636"
  plum-card: "#21132F"
  plum-tile: "#3A2B49"
  lilac-ink: "#F5EDFF"
  lilac-accent: "#DDB8FF"
typography:
  title-large:
    fontFamily: "Rethink Sans, sans-serif"
    fontSize: "22sp"
    fontWeight: 600
    lineHeight: "28sp"
  title-medium:
    fontFamily: "Hanken Grotesk, sans-serif"
    fontSize: "16sp"
    fontWeight: 600
    lineHeight: "24sp"
  title-small:
    fontFamily: "Hanken Grotesk, sans-serif"
    fontSize: "14sp"
    fontWeight: 600
    lineHeight: "20sp"
  body-large:
    fontFamily: "Hanken Grotesk, sans-serif"
    fontSize: "16sp"
    fontWeight: 400
    lineHeight: "24sp"
  address:
    fontFamily: "Hanken Grotesk, sans-serif"
    fontSize: "16sp"
    fontWeight: 400
    lineHeight: "22sp"
  label-medium:
    fontFamily: "Hanken Grotesk, sans-serif"
    fontSize: "12sp"
    fontWeight: 600
    lineHeight: "16sp"
    letterSpacing: "0.07em"
  label-large:
    fontFamily: "Hanken Grotesk, sans-serif"
    fontSize: "14sp"
    fontWeight: 600
    lineHeight: "20sp"
rounded:
  xs: "4dp"
  s: "8dp"
  m: "12dp"
  address: "14dp"
  l: "16dp"
  page-card: "20dp"
  xl: "24dp"
  pill: "100dp"
spacing:
  xs: "4dp"
  page-inset: "6dp"
  s: "8dp"
  m: "12dp"
  l: "16dp"
  xl: "24dp"
  xxl: "32dp"
  xxxl: "48dp"
components:
  page-card:
    backgroundColor: "{colors.graphite-card}"
    rounded: "{rounded.page-card}"
    padding: "0 6dp"
  address-pill:
    textColor: "{colors.pale-ink}"
    typography: "{typography.address}"
    rounded: "{rounded.address}"
    height: "44dp"
  ring-tab-button:
    textColor: "{colors.pale-ink}"
    size: "40dp"
  tab-tile:
    backgroundColor: "{colors.graphite-tile}"
    rounded: "{rounded.l}"
  tab-tile-current:
    backgroundColor: "{colors.graphite-tile-strong}"
    rounded: "{rounded.l}"
  new-tab-button:
    backgroundColor: "{colors.peach-ember}"
    textColor: "{colors.peach-ember-ink}"
    rounded: "{rounded.l}"
  section-label:
    textColor: "{colors.pale-ink-muted}"
    typography: "{typography.label-medium}"
---

# Design System: Zen Browser for Android

## Overview
**Creative North Star: "The Floating Page"**

The web page is the hero, and it floats. Every screen sits on one calm, softly graded ground (graphite in dark, warm stone in light, deep plum in private), and the content rests on it as a rounded card set apart by light. The browser's controls are not a bar bolted to the screen edge: they sit straight on the ground as faint translucent layers, so the page card is the only solid thing in view.

The nod to Zen desktop is the frame and the Zen rings: the concentric circles of the tab button, whose outer ring fills in peach while a page loads. The logo is its own mark: four nested pentagons on a dark tile. The look is a nod, not a copy: there is no sidebar, no compact mode, and no gesture the user has to discover. Material You wallpaper colour is off; the palette is fixed.

**Key Characteristics:**
- One gradient ground per mode, painted window-wide, under the status bar too.
- Content in a 20dp-radius card, inset 6dp, with no outline.
- Depth from light above: a thin light on the top edge, a soft shadow below.
- Controls as translucent layers on the ground, never opaque bars.
- One warm accent, used only on what can be pressed or is live.
- State shown by ring form: count inside, loading arc on the rim, accent ring for private.

## Colors
A near-monochrome graded ground with a single ember accent per mode.

### Primary
- **Peach Ember** (#F4B48A): the dark-mode accent. Primary buttons (the New tab button), the loading arc, selected tabs and radio buttons. Text on it is Peach Ember Ink (#4A2612).
- **Burnt Sienna** (#9A4F28): the light-mode accent, in the same roles.
- **Lilac Accent** (#DDB8FF): the private-mode accent, in the same roles.

### Neutral
- **Graphite Ground** (#221E25 → #1B191D → #251F24): the dark ground, a vertical gradient across the window.
- **Graphite Card** (#211E24): the dark page and content card.
- **Graphite Tile / Tile Strong** (#2B282D / #38353A): opaque tab and group tiles; Tile Strong marks the current tab.
- **Pale Ink / Muted** (#EDE7EC / #B8AFB6): text and icons on dark.
- **Stone Ground** (#F2ECE8 → #EDE6E2 → #E6DDD9), **Stone Card** (#FCFAF8), **Stone Tile / Strong** (#E3DCD8 / #D8D0CC), **Dark Ink / Muted** (#231E22 / #5A5156): the light-mode equivalents.
- **Plum Ground** (#34204A → #261636 → #2E1B40), **Plum Card** (#21132F), **Plum Tile** (#3A2B49), **Lilac Ink** (#F5EDFF): private mode.
- Translucent layers: white at 8% (rest) and 15% (strong) on dark, ink at 6% and 12% on light, lilac at 10% and 19% in private. They form the address pill and the selected tablet tab.

### Named Rules
**The Live Accent Rule.** The accent colour goes only on things that can be pressed or that are changing right now. Headings, section labels and dates are muted ink, never accent.

**The Plum Means Private Rule.** Plum ground and lilac accent appear only on private surfaces: a private page, or the Private section of the tab manager. A screen that merely sits beside a private tab keeps the normal ground.

**The Ground Takes the Tint Rule.** With the colour dial (`ui/theme/ColourDial.kt`) one to three chosen colours tint the ground, and only the ground: cards, tiles, sheets and menus keep their own colours. The accent and the muted text are worked out from the ground, never picked by eye, so every text role stays at 4.5:1 or more (`ZenColourDialTest`). Private pages are never tinted. Grain is drawn on the ground only, never over text or a web page.

## Typography
**Titles:** Rethink Sans, SemiBold, letter spacing -0.02em. **Everything else:** Hanken Grotesk. Both are bundled (OFL) and set once in `ZenTheme.kt`; never name a font in a screen.

### Hierarchy
- **Title Large** (600, 22sp/28sp): screen titles in top bars (Settings, History, "1 tab").
- **Title Medium** (600, 16sp/24sp): tab titles and list headlines that need weight.
- **Title Small** (600, 14sp/20sp): small list titles.
- **Section label** (600, 12sp/16sp, capitals, +0.07em): section headings and date groups, in the muted `caption` grey (`SectionLabel`). TalkBack reads the normal spelling. This is the only text in capitals.
- **Body Large** (400, 16sp/24sp): list text and settings descriptions.
- **Address** (400, 16sp/22sp): the address field; it does not shrink below this size.
- **Label Large** (600, 14sp/20sp): buttons and tab-row labels.

## Layout
A single column on phones. The page card fills the space between the status bar and the toolbar, inset 6dp at left, right and the side away from the toolbar, with 4dp between the card and a bottom toolbar. The toolbar sits on the ground at the bottom by default, or at the top by preference, with the same anatomy. Settings and History put their top bar on the ground and their content in the same 6dp-inset space, Settings as raised groups straight on the ground. In fullscreen video the card drops its frame and fills the screen. Spacing follows a 4dp grid (4, 8, 12, 16, 24, 32, 48dp); touch targets are at least 48dp.

## Elevation & Depth
**No hard border lines (owner, 2026-12-22).** Depth comes from light above, never from an outline. The approved mock is `docs/design/surfaces-mock/index.html`; the code is `ui/theme/ZenSurface.kt` and `ZenControls.kt`. `ZenSurfaceTest` fails if a screen draws its own outline or if text on a surface drops below 4.5:1.
- **Raised** (`zenRaised`): tiles, tab cards, quiet buttons, groups of settings. Lighter at the top, a thin light on the top edge, a soft wide shadow.
- **Card** (`zenCard`) and **sheet** (`zenSheet`, `ZenBottomSheet`): full-page cards; menus, sheets and popovers.
- **Well** (`zenWell`): pressed in. Address and search fields, text fields, the track of a segmented control, an empty slot.
- **Glass** (`zenGlass`): only the Settings top bar and the tab tray's bottom bar, over the app's own content. Never over a live web page: it cannot be blurred, so sheets there are solid. Android 11 and older get the solid colour.
- **One lit accent button per screen** (`ZenButton(main = true)` or `zenAccentSurface`). Other buttons are quiet and raised.
- **Lines that stay** (`selectionRing`): what is selected, current or focused. Separators only inside long lists where space is not enough.
- No new shadow on anything that redraws on every frame while a page scrolls.

### Named Rules
**The Page First Rule.** Around a web page the controls stay quiet: a pressed-in address field and one raised tab button, so the eye goes to the page.

## Shapes
Gently rounded throughout: 28dp for the top of sheets; 20dp for the page card; 16dp for content cards, tab tiles and buttons; 14dp for the address pill; 12dp and 8dp for smaller controls; full pills only for chips. GeckoView cannot be clipped, so the page card's corners are made by painting the ground back over them with an even-odd mask, offset by the card's position so the gradient stays continuous.

## Components

### Page Card (signature)
The page floats. A Box draws the page content, then a mask of the ground outside a 20dp round rect. In fullscreen the mask is off.

### Ring Tab Button (signature)
The Zen rings as the tab counter: a 40dp mark in a 48dp touch target. A raised rim around a pressed-in middle that holds the tab count; a 2.5dp accent arc on the rim shows page load. It spins while progress is unknown and is static when reduce-motion is on. Private tabs draw an accent-coloured ring around the count. TalkBack reads "Tabs, N open" or "Private tabs, N open", plus ". Page loading" while loading.

### Address Pill
A 44dp pressed-in well with 14dp corners: lock or search icon, then the host. Text is Address style in ink.

### Tab Tiles
Opaque tiles, so dragging doesn't show through. Tiles are raised; the current tab has a 2dp accent selection ring; selected tabs in selection mode use secondaryContainer. Groups use the same tile.

### New Tab Button
The one lit accent surface in the tab tray: 16dp corners, ink-on-accent icon.

### Menus
The main menu is a solid lit sheet: quick actions as raised buttons, then rows in groups separated by space.

### Private Page
A 112dp raised tile (28dp corners) with the 64dp hat-and-glasses icon (`ic_private`) in lilac, and "Private tab" in the title font 24dp below, centred slightly above the middle. Nothing beside or under the title. The (i) sits alone in the card's top-right corner, 8dp in. The same icon marks "New private tab" and the Private side of the tab tray.

### Locked Groups and Tabs
- A hidden group shows its name, its colour and a lock, nothing else: no count, no page pictures, in TalkBack too. The card is a raised tile with a well in place of the pictures. Opening it, removing the lock and deleting it all ask for the passcode.
- An open locked group looks like any group plus an open lock, and its sheet has "Lock now".
- A locked private tab is a `zenCard` tile (deeper plum) with an 18dp lock after its title. Its section exists only after the passcode was typed; before that nothing says it is there.
- Passcodes are typed in `PasscodeField` only, held by `rememberPasscode()` (never saved, cleared when the app is left). An error is one line under the field.

### Info Button
An (i) in a 48dp target that opens one short line in a small sheet. It belongs at the end of a section label or in a corner, never beside a page title.

### Zen Mark
The logo (2026-12-22): four nested ivory (#F1EDE1) pentagons, the inner two slightly turned, on a rounded tile with a grey gradient (#3C3C3C top left to #0F0F0F). The tile looks the same in light and dark mode. It is used at 72dp on the new-tab page, in the welcome animation, on the splash screen and as the launcher icon (the themed icon is the pentagons alone). `PocketZenMark.kt` and `ic_pocket_zen.xml` hold the same traced numbers; never redraw it by eye.

## Do's and Don'ts

### Do:
- **Do** paint the mode's ground across the whole window and put content in a 6dp-inset card, set apart by light and shadow.
- **Do** set the content colour (onSurface) on any transparent Scaffold or Surface, or text falls back to black.
- **Do** use `LocalZenBaseChrome` for screens that sit beside a private tab but aren't private.
- **Do** show state through ring form: count, loading arc, accent ring.

### Don't:
- **Don't** outline cards, tiles, buttons or sheets with a border line (see Elevation & Depth).
- **Don't** put helper text under titles, rows or empty states. If a name is not enough, add an (i) button (48dp target) that opens one short line. Values ("Off"), errors and warnings before deleting something stay visible.
- **Don't** give a prompt more than two buttons: the likely choice lit, and one quiet way out (`ZenButtonPair`). Fewer decisions for the user; a rare or permanent choice goes in Settings.
- **Don't** explain on the welcome screen: one short line under the title. Details go to Settings > About.
- **Don't** put the accent on headings, section labels or dates.
- **Don't** use plum anywhere a private page isn't.
- **Don't** add opaque toolbars or bars bolted to the screen edge around the page.
- **Don't** bring back wallpaper (dynamic) colour or copy Zen desktop's sidebar layout.
- **Don't** add gestures that are the only way to reach a feature.
