# Contributing

Thanks for your interest. This is a small, one-maintainer project, so replies may be slow. Null Browser is an **independent community project**; it is not affiliated with the Zen Browser team or Mozilla.

## Before you start

- For a bug, open an issue with: what you did, what you expected, what happened, your phone and Android version, and the app version (Settings > About). Please leave personal data out of screenshots and logs.
- For a new feature or a big change, open an issue first so we can agree on the idea before you spend time on it.
- Security problems go through [SECURITY.md](SECURITY.md), not a public issue.

## Building and testing

See the "Build from source" section of [README.md](README.md). Before sending a pull request, make sure both of these pass:

```powershell
.\gradlew.bat :app:assembleGeckoviewDebug
.\gradlew.bat :app:testGeckoviewDebugUnitTest
```

A full debug build is slow the first time (GeckoView is large).

## Pull requests

- Keep them small and focused on one thing. Don't mix refactors with behaviour changes.
- Add or update unit tests for logic you change. Rules that can be written as pure functions (see the `*Test.kt` files next to the code) are easier to test and review.
- Follow the existing Kotlin and Compose style. Don't reformat files you aren't changing.
- Don't add dependencies, or change Kotlin, AGP, Gradle or GeckoView versions, without discussing it first.
- Use short conventional commit messages (`feat:`, `fix:`, `docs:`, `chore:`).
- Say how you checked the change (device, Android version, what you tapped).

## License of your contribution

This project is licensed under the [Mozilla Public License 2.0](LICENSE). By submitting a contribution you agree that it is licensed under the same terms.

New Kotlin and Java files should start with the MPL header:

```kotlin
/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */
```

## AI-assisted work

The maintainer uses AI coding assistants; the rules they follow are in `AGENTS.md`. You are welcome to use whatever tools you like, but you are responsible for what you submit: read it, build it and test it yourself.
