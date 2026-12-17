# Task: background media, lock-screen media controls, and picture-in-picture

## Goal
Audio and video in Zen stop when the user leaves the app and have no system controls. Make playing media behave like a real mobile browser: keep playing in the background (audio), show a media notification with lock-screen controls, and go into picture-in-picture when the user leaves while a video is playing fullscreen.

## Context
- Sessions: `app/src/main/java/app/zen/browser/gecko/ZenGeckoSession.kt` (`session.setActive(visible)` at ~:462; fullscreen handling exists, search `FullScreen`), `gecko/ZenGeckoView.kt`, `ui/main/BrowserViewport.kt`, `ui/main/MainViewModel.kt` (session suspension: LRU budget ~:310, `suspendableSessionIds` ~:1008; must never suspend the tab that is playing media), `ui/main/MainActivity.kt` (lifecycle; `viewModel.stop()` is page-stop, not lifecycle).
- Manifest: `app/src/main/AndroidManifest.xml` (has `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_DATA_SYNC`; download service at ~:99 is the pattern for a foreground service + notification channel; `service/DownloadService.kt`).
- Dependencies: there is NO `androidx.media`/`media3`. Use framework APIs only: `android.media.session.MediaSession`, `Notification.MediaStyle`, `PictureInPictureParams`. No new dependencies.
- GeckoView 162: verify in the AAR in the Gradle cache (`D:/.gradle/caches/modules-2/files-2.1/org.mozilla.geckoview/geckoview/162.0.20261204170453/...`): `MediaSession.Delegate` (`onActivated`, `onDeactivated`, `onMetadata`, `onPlay`, `onPause`, `onStop`, `onPositionState`, `onFeatures`, `onFullscreen(session, mediaSession, enabled, ElementMetadata)`), `MediaSession.play/pause/stop/nextTrack/previousTrack/seekTo`, `GeckoSession.setMediaSessionDelegate`. Note how `setActive(false)` affects playback and use `GeckoSession.setFocused`/keeping the session active while media plays, as the API allows.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Design
1. A `MediaPlaybackService` (foreground, `foregroundServiceType="mediaPlayback"`, permission `FOREGROUND_SERVICE_MEDIA_PLAYBACK`) owning one framework `MediaSession` and a `MediaStyle` notification: title/artist/artwork from Gecko metadata (artwork optional), site host as fallback, Play/Pause (+ Previous/Next when Gecko reports those features). Tapping the notification opens MainActivity on that tab. Lock-screen controls come from the framework media session. Stop the service and remove the notification when Gecko deactivates the media session, the tab is closed, or playback is stopped.
2. Background: while a tab's Gecko media session is playing, leaving the app (Home, screen off) must not pause it; don't deactivate or suspend that tab's session. When paused for more than ~5 minutes in the background, release the foreground state (notification may stay dismissible).
3. Private tabs: playback works, but the notification shows only "Private tab" as the title (no page title, no artwork) and is `VISIBILITY_PRIVATE` on the lock screen.
4. Picture-in-picture: `android:supportsPictureInPicture="true"` and the needed `configChanges` on MainActivity. When a video is fullscreen (Gecko `onFullscreen` true or element fullscreen) and playing, leaving the app enters PiP (`onUserLeaveHint` on API 26-30, `setAutoEnterEnabled(true)` params on 31+), aspect ratio from the video element metadata, clamped to Android's allowed range. In PiP, hide all browser chrome, show only the page; provide play/pause `RemoteAction`s. Leaving PiP restores the normal UI.
5. Add a Settings toggle "Play media in background" (default on) under the existing General or a Media section, read via `PreferencesRepository`.

## Out of scope
Casting, media downloads, per-site autoplay settings.

## Constraints
- Sandbox: workspace-write. Files you may change: `app/src/main/java/app/zen/browser/**`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/**` (strings, drawables for notification icons), `app/src/test/**`. New files allowed (MPL header).
- No dependency/version/plugin changes. No Room schema change.
- Do NOT run Gradle; the orchestrator builds and resumes you with failures. Do not commit.

## Acceptance criteria
- [ ] YouTube/SoundCloud audio keeps playing after Home and with the screen off; notification + lock-screen controls show title and Play/Pause, and they work.
- [ ] Closing the tab or stopping playback removes the notification; the playing tab is never suspended by the session budget.
- [ ] Fullscreen YouTube video + Home enters PiP with play/pause; returning restores the browser UI.
- [ ] Private-tab media shows no page title or artwork in the notification.
- [ ] Unit tests for pure logic (aspect-ratio clamping, notification-content mapping including private, suspension exclusion of the playing tab); `:app:testGeckoviewDebugUnitTest` and `:app:assembleGeckoviewDebug` green when the orchestrator runs them.

## Output
Answer in the provided JSON schema. API-signature evidence (from the AAR) in `findings[].evidence`. Every modified file in `files_changed`.
