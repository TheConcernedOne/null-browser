# Notices

**Null Browser** is licensed under the Mozilla Public License 2.0 (see [LICENSE](LICENSE)).

Null Browser is an independent community project. Its design is inspired by Zen Browser. It is not made, endorsed or supported by the Zen Browser team or by Mozilla. "Zen Browser", "Firefox" and "Mozilla" are trademarks of their respective owners and are used here only to describe what this project is inspired by and built on.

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

Used for tests only (not shipped in the app): JUnit (EPL-1.0), Robolectric (MIT), AndroidX Test (Apache-2.0).

## Design

The visual design takes ideas from Zen Browser's desktop interface. It does not contain Zen Browser's source code or its logo.

## Website

The project website in `website/` uses the **Figtree** typeface (files in `website/fonts/`), licensed under the SIL Open Font License 1.1 (<https://openfontlicense.org>).
