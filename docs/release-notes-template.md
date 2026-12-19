# Release notes template

Copy this into the GitHub release body for every release, fill the `<...>` parts, and delete lines that do not apply. Keep the install and signing paragraphs as written: they are what users need to know.

---

## Zen Android (unofficial) <vX.Y.Z>

<One or two lines: what this release is.>

### What's new
- <change, in plain words>

### Fixed
- <fix, in plain words>

### Install
1. Download `zen-browser-<vX.Y.Z>.apk` (<size> MB) below.
2. Open it and allow installs from that source.

Needs Android 8.0 or newer and an arm64 phone.
SHA-256: `<64 hex characters>`

### About the signature
The APK is signed with the Android debug key of the PC that built it, not a store key. Android will warn you when you install it.
- Updating: this APK, and later releases built on the same PC, install over each other and keep your data.
- If you build the app yourself from source on another PC, your build has a different signature. It cannot be installed over this one: uninstall first, which may remove the app's local data (export what you need first).
- This is not a store release and there is no automatic update. The app checks GitHub once a day for a newer release and shows a notice; you can switch that off in Settings > About.

Unofficial community project, not affiliated with the Zen team. Report problems at <https://github.com/TheConcernedOne/zen-android-unofficial/issues>; security problems as described in [SECURITY.md](https://github.com/TheConcernedOne/zen-android-unofficial/blob/master/SECURITY.md).
