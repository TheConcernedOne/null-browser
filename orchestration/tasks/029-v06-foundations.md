# Task: v0.6 foundations: release signing, smaller APK, GeckoView bump, GitHub Actions

## Goal
The repo and its APKs are public. Make releases trustworthy and reproducible: sign release builds with a real
key kept out of git, shrink the download, update GeckoView to the newest 162 build, and build releases on
GitHub Actions instead of the user's PC (a local release build takes ~44 min).

## Context
- `app/build.gradle.kts:56-74` build types. Release is signed with the debug key (line 71, DECISIONS 2026-12-15).
- `app/build.gradle.kts:40-48` `packaging { jniLibs { ... } }`.
- `gradle.properties:29` `geckoviewVersion=162.0.20261204170453`. Newest on maven.mozilla.org (checked
  2026-12-19 via maven-metadata.xml `<release>`): `162.0.20261214154921`.
- Release APK breakdown (unzip -lv, v0.5.2): `lib/arm64-v8a/libxul.so` 156 MB **Stored** (uncompressed),
  omni.ja 15 MB, other .so ~25 MB stored. Total APK 206 MB.
- `.gitignore` already ignores `*.jks`, `*.keystore`, `local.properties`.
- SDK: compileSdk 37.2 is required by GeckoView 162 (BUGLOG BUG-006); see `scripts/install-sdk37-v2.ps1` for how
  it is installed locally. Build needs JDK 21. Task names: `:app:assembleGeckoviewRelease`,
  `:app:testGeckoviewDebugUnitTest`. `BuildConfig.RELEASE_TAG` lives in `app/build.gradle.kts` (do not bump it).
- Releases so far: annotated tag `vX.Y.Z` on master, asset `zen-browser-vX.Y.Z.apk`, sha256 quoted in notes.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`, `local.properties`, any keystore.

## Changes
1. **Release signing.** Add a `release` signingConfig populated from, in order: environment variables
   `ZEN_KEYSTORE_FILE`, `ZEN_KEYSTORE_PASSWORD`, `ZEN_KEY_ALIAS`, `ZEN_KEY_PASSWORD`; else a root
   `keystore.properties` (keys `storeFile`, `storePassword`, `keyAlias`, `keyPassword`; path relative to the root).
   If neither is present, the release build falls back to the debug key and logs a clear Gradle warning
   ("release build signed with the DEBUG key"). Add `keystore.properties` to `.gitignore`. Add
   `keystore.properties.example` with placeholder values only. Update the comment at line 69-70.
2. **Compressed native libs.** Set `packaging.jniLibs.useLegacyPackaging = true` (release and debug alike is
   fine), keeping the existing pickFirsts. Add a one-line comment: download size over install-time extraction.
3. **GeckoView** `162.0.20261204170453` -> `162.0.20261214154921` in `gradle.properties` (approved by the user
   as part of v0.6). No other dependency changes.
4. **GitHub Actions** (new `.github/workflows/`):
   - `ci.yml`: on push to master and on pull_request: checkout, JDK 21 (temurin), install the Android SDK
     packages the build needs (incl. the 37.2 platform; mirror `scripts/install-sdk37-v2.ps1`), Gradle cache,
     run `:app:testGeckoviewDebugUnitTest`. Upload test reports on failure.
   - `release.yml`: on push of tags `v*` and `workflow_dispatch`: same setup; decode secret
     `ZEN_KEYSTORE_BASE64` to a temp file; export the four `ZEN_*` env vars from secrets; **fail** if the
     secrets are missing (never publish a debug-signed release from CI); run `:app:assembleGeckoviewRelease`;
     rename the APK to `zen-browser-${tag}.apk`; compute sha256; create the GitHub release for the tag if absent
     (or upload with `--clobber`) using `gh` and `GITHUB_TOKEN` (`permissions: contents: write`); put the
     sha256 in the release notes. Give Gradle enough heap (match `gradle.properties`).
   - Pin actions to major versions (`actions/checkout@v4`, `actions/setup-java@v4`, `gradle/actions/setup-gradle@v4`,
     `android-actions/setup-android@v3`).
5. **Docs:** add `docs/RELEASING.md`: how to create the keystore (keytool command with placeholders), fill
   `keystore.properties`, add the four GitHub secrets (incl. `base64 -w0` / PowerShell
   `[Convert]::ToBase64String` for the keystore), and cut a release by pushing a tag. Note that switching from
   the debug key means existing installs must uninstall once (signature mismatch).

## Constraints
- Sandbox: workspace-write. Files you may change: `app/build.gradle.kts`, `gradle.properties` (geckoviewVersion
  line only), `.gitignore`, `keystore.properties.example`, `.github/workflows/**`, `docs/RELEASING.md`.
- Never create, read or print a real keystore or password. Follow AGENTS.md.
- Gradle: do NOT run Gradle (the orchestrator builds and tests).

## Acceptance criteria
- [ ] With no env vars and no `keystore.properties`, `assembleGeckoviewRelease` still builds (debug-key fallback + warning).
- [ ] With the env vars set, the release APK is signed by that key (orchestrator checks with apksigner).
- [ ] libxul.so is Deflated in the release APK; APK clearly smaller than 206 MB.
- [ ] geckoviewVersion is 162.0.20261214154921; unit tests still pass.
- [ ] Both workflows are valid YAML; release.yml refuses to run without the signing secrets.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`.
