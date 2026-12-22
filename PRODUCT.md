# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users
One person: the developer, using Pocket Zen as a personal daily-driver browser on a modern Android phone (Xiaomi, Android 13+, 360dp wide). Public GitHub releases (sideloaded APK); no store release. A tablet tab strip exists but is unverified on hardware.

## Product Purpose
A Gecko-based (GeckoView) Android browser whose design is inspired by Zen Browser, made for the phone. Success: the user browses with it every day without switching back to another browser.

## Positioning
The calm, content-first browsing, translated to a phone: the page sits at the centre, the chrome stays quiet and recognisably its own, and tab management follows Firefox-style mobile conventions rather than desktop ones.

## Operating Context
One-handed phone use, mostly in the dark theme; frequent tab switching (often 20-40 tabs), tab groups, private tabs, history, downloads. Address bar can be at the top or bottom (user pref).

## Capabilities and Constraints
- Kotlin, Jetpack Compose, Material 3, GeckoView, Hilt, Room, DataStore; single module `:app`.
- Shipped: search/URL bar, back/forward, full-screen tab manager (grid/list, swipe close + Undo, drag reorder, select), tab groups (name + colour), tablet tab strip, private tabs (purple), history, downloads, delete browsing data, error page, release build with ~0.6 s cold start.
- Also shipped since: bookmarks, Firefox import, saved passwords, AMO extensions and uBlock Origin, translations, reader view, media and picture-in-picture, full-screen browsing, GitHub update check.
- Not shipped: workspaces/containers (tab groups instead), split view, glance, mods, sync.
- Dependency/version changes need explicit approval.

## Brand Commitments
- Name: "Pocket Zen" (repo `pocket-zen`), an independent MPL 2.0 community project with a disclaimer that its design is inspired by Zen Browser and that it is not made or endorsed by Zen Browser or Mozilla (DECISIONS 2026-12-22; earlier names Null Browser, DECISIONS 2026-12-20, and zen-android (unofficial), DECISIONS 2026-12-16; "Zen" in the name is covered by the independent-project disclaimer).
- The UI must be a noticeable nod to Zen desktop's UI (user, 2026-12-15), yet a mobile take on it, not a 1:1 clone.
- Fixed own palette; Material You wallpaper colour is off (user, 2026-12-15).
- Private browsing stays visibly purple-marked.

## Evidence on Hand
Real app on the user's phone; adb screenshots possible. No marketing material.

## Product Principles
1. The page is the hero; chrome frames it, never competes with it.
2. Nothing hidden: obvious buttons over secret gestures (user, 2026-12-15).
3. Speed is a feature: no regression in cold start or tab switching.
4. Every existing flow keeps working; redesign changes the look and light layout, not the capabilities.

## Accessibility & Inclusion
48dp touch targets, TalkBack labels on toolbar/tab controls, works at 200% font scale, system Back always works.
