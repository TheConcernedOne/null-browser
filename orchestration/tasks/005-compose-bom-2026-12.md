# Task: Compose BOM 2024.08.00 → 2026.12.00 (roadmap 0.6b)

> Status: DONE 2026-12-12 (Claude). The on-device smoke test passed (user): cold start, example.com, Settings and tab drag. Split out of brief 004 (user decision, DECISIONS 2026-12-12); the user said "Start 0.6b" on 2026-12-12.
> Outcome:
> - The first build (`build-20261212-164044.log`) failed in two ways.
>   - (1) `INLINE_FROM_HIGHER_PLATFORM`: Compose 1.13 is built for JVM 11, and the app targeted 1.8. The user approved Java **17**, which reverses D3.
>   - (2) `MainActivity.kt:543`: the `dragAndDropSource { detectTapGestures { startTransfer(...) } }` block no longer resolves. It now uses the `dragAndDropSource(transferData = { ... })` overload, which starts the drag on long press.
> - Verified: assemble `build-20261212-165435.log:75`; unit tests `build-20261212-170322.log:58`, TabDaoTest 2/2.
> - New warnings: only `ListItem(headlineContent=...)` deprecated, in MainActivity and SettingsActivity (not fixed). The Java 8 "obsolete" warning is gone.

## Goal
Move the Compose BOM to the current release with no change in app behaviour. Fix only the compile errors the upgrade causes. Deprecation warnings stay, unless fixing one is required to compile.

## Target versions
| Item | From → To | Note |
|---|---|---|
| Compose BOM | 2024.08.00 → **2026.12.00** | BOM POM (dl.google.com, checked 2026-12-12): ui/ui-graphics/ui-tooling(-preview)/foundation/runtime-livedata/runtime-rxjava3/ui-test-* 1.13.1; material3 and material3-window-size-class 1.5.0; material-icons-extended 1.7.8 (frozen). All 12 Compose artifacts in `app/build.gradle.kts` are managed. |
| compileSdk | unchanged 37.2 | ui/foundation 1.13.1 need 37.1 (`minCompileMinorSdk=1`); already met (BUG-006). |

Everything else stays: Kotlin 2.4.21 (Compose compiler plugin), activity-compose 1.9.3, lifecycle 2.8.2, navigation 2.8.2, hilt-navigation-compose 1.2.0 and coil-compose 2.7.0. Gradle may raise transitive versions; that is expected.

## Context
- `gradle.properties:43` `composeBomVersion=2024.08.00`. It is the only edit planned before building.
- `gradle.properties` `material3Version=1.3.0` is not referenced by any build file (`git grep material3Version`), so it is left alone.
- Known material3 1.5 source breaks (research, 2026-12-12): Slider/RangeSlider signatures; `TopAppBarDefaults.*ScrollBehavior` taking `ScrollableState`; `ExposedDropdownMenu` as a scope extension; ModalBottomSheet PartiallyExpanded behaviour. The heaviest Compose users are `ui/main/MainActivity.kt` and `ui/settings/SettingsActivity.kt`.
- Files you may change: `gradle.properties`, and Kotlin sources under `app/src/main` only for compile errors reported by the build.

## Acceptance criteria
- [ ] `git grep -n 'composeBomVersion=2026.12.00' gradle.properties` matches.
- [ ] `verify-build.ps1` (assemble) gives BUILD SUCCESSFUL, with the AAR check executed.
- [ ] `verify-build.ps1 -Tasks ':app:testGeckoviewDebugUnitTest'` gives BUILD SUCCESSFUL, TabDaoTest 2/2.
- [ ] New `w:` deprecations are listed in STATE, not fixed.
- [ ] Smoke steps 1–2 on the user's phone. Also open Settings once, the heaviest Compose screen.
