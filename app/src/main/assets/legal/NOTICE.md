# Notices

**Pocket Zen** is licensed under the Mozilla Public License 2.0 (see [LICENSE](LICENSE)).

Pocket Zen is an independent community project. Its design is inspired by Zen Browser. It is not made, endorsed or supported by the Zen Browser team or by Mozilla. "Zen Browser", "Firefox" and "Mozilla" are trademarks of their respective owners and are used here only to describe what this project is inspired by and built on.

## GeckoView (the web engine)

The app bundles **GeckoView**, Mozilla's embeddable Gecko engine, licensed under the **Mozilla Public License 2.0**. The binaries come unmodified from Mozilla's Maven repository (`maven.mozilla.org`); the exact version is set in `gradle.properties`. The source code for Gecko is available from Mozilla at <https://hg.mozilla.org/mozilla-central> and <https://searchfox.org>.

Gecko itself contains further third-party components under their own licenses. Mozilla's browsers list them at `about:license`.

## Libraries used by the app

The versions are in `app/build.gradle.kts` and `gradle.properties`. Licenses are given as published by each project; check the upstream project if it matters to you.

| Library | License |
|---|---|
| AndroidX (core, appcompat, lifecycle, activity, navigation, DataStore, Room, WorkManager, Hilt extensions) | Apache-2.0 |
| Jetpack Compose, Material 3 and Material icons | Apache-2.0 |
| Material Components for Android | Apache-2.0 |
| Dagger and Hilt | Apache-2.0 |
| Kotlin standard library and kotlinx (coroutines, datetime, serialization) | Apache-2.0 |
| OkHttp | Apache-2.0 |
| Gson | Apache-2.0 |
| Coil | Apache-2.0 |
| RxJava 3 (pulled in by Compose runtime-rxjava3) | Apache-2.0 |
| Rethink Sans and Hanken Grotesk (fonts) | OFL-1.1 |
| Simple Icons (the site logos on Essentials tiles; each logo is a trademark of its owner, and showing it does not mean that owner endorses Pocket Zen) | CC0-1.0 |
| Readability.js and Readability-readerable.js, Arc90 Inc 2010 (reader mode; Apache headers at `app/src/main/assets/extensions/reader/Readability.js:1-15` and `Readability-readerable.js:9-20`) | Apache-2.0 |
| Google Play services Tasks and Basement (pulled in by kotlinx-coroutines-play-services; not used by the app's own code) | Android Software Development Kit License, not Apache-2.0: <https://developer.android.com/studio/terms.html> |

The reader's own script `reader.js` is Mozilla code under the Mozilla Public License 2.0.

GeckoView may pull in further Google Play services libraries under the same Android SDK license; check its published dependency list if it matters to you.

The full Apache License 2.0 and Mozilla Public License 2.0 texts are in the app under Settings > About > Open-source licenses, and in `app/src/main/assets/legal/`.

Used for tests only (not shipped in the app): JUnit (EPL-1.0), Robolectric (MIT), AndroidX Test (Apache-2.0).

## Design

The visual design takes ideas from Zen Browser's desktop interface. It does not contain Zen Browser's source code or its logo.

## Website

The project website in `website/` uses the **Figtree** typeface (files in `website/fonts/`), licensed under the SIL Open Font License 1.1 (<https://openfontlicense.org>).
