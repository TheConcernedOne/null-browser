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
    fontFamily: "Roboto, sans-serif"
    fontSize: "22sp"
    fontWeight: 600
    lineHeight: "28sp"
  title-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16sp"
    fontWeight: 600
    lineHeight: "24sp"
  title-small:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14sp"
    fontWeight: 600
    lineHeight: "20sp"
  body-large:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16sp"
    fontWeight: 400
    lineHeight: "24sp"
  address:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16sp"
    fontWeight: 400
    lineHeight: "22sp"
  label-large:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14sp"
    fontWeight: 600
    lineHeight: "20sp"
rounded:
  xs: "4dp"
  s: "8dp"
  m: "12dp"
  address: "14dp"
  l: "16dp"
  page-card: "16dp"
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
    typography: "{typography.title-small}"
---

# Design System: Zen Browser for Android

## Overview
**Creative North Star: "The Floating Page"**

The web page is the hero, and it floats. Every screen sits on one calm, softly graded ground (graphite in dark, warm stone in light, deep plum in private), and the content rests on it as a rounded card with a hairline edge. The browser's controls are not a bar bolted to the screen edge: they sit straight on the ground as faint translucent layers, so the page card is the only solid thing in view.

The nod to Zen desktop is the frame and the Zen rings: the concentric circles of the tab button, whose outer ring fills in peach while a page loads. The logo is its own mark: four nested pentagons on a dark tile. The look is a nod, not a copy: there is no sidebar, no compact mode, and no gesture the user has to discover. Material You wallpaper colour is off; the palette is fixed.

**Key Characteristics:**
- One gradient ground per mode, painted window-wide, under the status bar too.
- Content in a 16dp-radius card, inset 6dp, with a 1dp hairline edge.
- Controls as translucent layers on the ground, never opaque bars.
- One warm accent, used only on what can be pressed or is live.
- State shown by ring form: count inside, loading arc outside, doubled ring for private.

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

## Typography
**Body and UI font:** the platform sans (Roboto), Material 3's type scale with titles and labels raised to SemiBold (600). There is no separate display voice: in an Operate-mode browser the page supplies the typography.

### Hierarchy
- **Title Large** (600, 22sp/28sp): screen titles in top bars (Settings, History, "1 tab").
- **Title Medium** (600, 16sp/24sp): tab titles and list headlines that need weight.
- **Title Small** (600, 14sp/20sp): section labels and date groups, in muted ink.
- **Body Large** (400, 16sp/24sp): list text and settings descriptions.
- **Address** (400, 16sp/22sp): the address field; it does not shrink below this size.
- **Label Large** (600, 14sp/20sp): buttons and tab-row labels.

## Layout
A single column on phones. The page card fills the space between the status bar and the toolbar, inset 6dp at left, right and the side away from the toolbar, with 4dp between the card and a bottom toolbar. The toolbar sits on the ground at the bottom by default, or at the top by preference, with the same anatomy. Settings and History put their top bar on the ground and their content in the same 16dp, 6dp-inset card. In fullscreen video the card drops its frame and fills the screen. Spacing follows a 4dp grid (4, 8, 12, 16, 24, 32, 48dp); touch targets are at least 48dp.

## Elevation & Depth
**Changing before v1.0.0 (owner, 2026-12-22): no hard border lines.** Cards, tiles, buttons and sheets get depth from light, not from a 1dp outline. New work follows these rules; the hairlines described below and elsewhere in this file are the old look and go away with the overhaul.
- **Soft lit surface (default):** slightly lighter at the top, a faint light catch on the top edge, a soft wide shadow below. The logo tile is the reference.
- **Frosted glass and deep, tactile surfaces:** only in chosen places, named in the approved mock. Never blur a live web page.
- **One lit accent button per screen:** the main action, in peach with light from above. Other buttons are quiet lit graphite.
- **Lines that stay:** the ring or outline that shows selection or keyboard focus, and separators inside long lists where space alone is not enough.
- Whole app, one shared set of surface styles in `ui/theme`, light, dark and private. Contrast stays at least 4.5:1 for text and 3:1 for control states.

Flat with tonal layering. The only depth cues are the graded ground, the card's lighter fill and its 1dp hairline edge (white 8% on dark, ink 9% on light, lilac 14% in private). Menus and dialogs use Material 3's tonal containers (surfaceContainerHigh) and default elevation; there are no custom drop shadows.

### Named Rules
**The One Solid Thing Rule.** Only the content card is opaque on the ground. Controls around it are translucent layers, so the eye goes to the page.

## Shapes
Gently rounded throughout: 16dp for the page card, content cards, tab tiles and the New tab button; 14dp for the address pill; 12dp and 8dp for smaller controls; full pills only for chips. GeckoView cannot be clipped, so the page card's corners are made by painting the ground back over them with an even-odd mask, offset by the card's position so the gradient stays continuous.

## Components

### Page Card (signature)
The page floats. A Box draws the page content, then a mask of the ground outside a 16dp round rect plus a 1dp hairline. In fullscreen the mask is off.

### Ring Tab Button (signature)
The Zen rings as the tab counter: a 40dp mark in a 48dp touch target. The inner ring (ink at 45%) holds the tab count; the outer ring (ink at 16%) is a track for a 2.5dp accent arc that shows page load. It spins while progress is unknown and is static when reduce-motion is on. Private tabs draw a second, accent-coloured inner ring. TalkBack reads "Tabs, N open" or "Private tabs, N open", plus ". Page loading" while loading.

### Address Pill
A 44dp translucent layer with 14dp corners: lock or search icon, then the host. The layer is stronger when focused. Text is Address style in ink.

### Tab Tiles
Opaque tiles, so dragging doesn't show through. The current tab uses Tile Strong with a 2dp accent outline; selected tabs in selection mode use secondaryContainer. Groups use the same tile.

### New Tab Button
A 16dp-corner FAB in the accent, with ink-on-accent icon.

### Menus
Material dropdowns with 16dp corners on surfaceContainerHigh.

### Zen Mark
The logo (2026-12-22): four nested ivory (#F1EDE1) pentagons, the inner two slightly turned, on a rounded tile with a grey gradient (#3C3C3C top left to #0F0F0F). The tile looks the same in light and dark mode. It is used at 72dp on the new-tab page, in the welcome animation, on the splash screen and as the launcher icon (the themed icon is the pentagons alone). `PocketZenMark.kt` and `ic_pocket_zen.xml` hold the same traced numbers; never redraw it by eye.

## Do's and Don'ts

### Do:
- **Do** paint the mode's ground across the whole window and put content in a 16dp, 6dp-inset card, set apart by light and shadow.
- **Do** set the content colour (onSurface) on any transparent Scaffold or Surface, or text falls back to black.
- **Do** use `LocalZenBaseChrome` for screens that sit beside a private tab but aren't private.
- **Do** show state through ring form: count, loading arc, doubled ring.

### Don't:
- **Don't** outline cards, tiles, buttons or sheets with a border line (see Elevation & Depth).
- **Don't** put helper text under titles, rows or empty states. If a name is not enough, add an (i) button (48dp target) that opens one short line. Values ("Off"), errors and warnings before deleting something stay visible.
- **Don't** explain on the welcome screen: one short line under the title. Details go to Settings > About.
- **Don't** put the accent on headings, section labels or dates.
- **Don't** use plum anywhere a private page isn't.
- **Don't** add opaque toolbars or bars bolted to the screen edge around the page.
- **Don't** bring back wallpaper (dynamic) colour or copy Zen desktop's sidebar layout.
- **Don't** add gestures that are the only way to reach a feature.
