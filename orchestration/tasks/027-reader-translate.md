# Task: reader mode and page translation

## Goal
Add two reading features to the browser menu: Reader view for articles, and on-device page translation.

## Context
- GeckoView 162 ships Firefox's reader: `omni.ja` in the AAR contains `moz-src/toolkit/components/reader/AboutReader.sys.mjs`, `ReaderMode.sys.mjs`, `readability/Readability.js`, `modules/Readerable.sys.mjs`, `chrome/toolkit/content/global/reader/aboutReader.html` (checked by the orchestrator with `unzip -l`). So `about:reader?url=<encoded>` should render in a GeckoSession. Verify how GeckoView exposes "is this page readerable" (search the AAR's classes for `Reader`/`readerable`; there may be none, in which case detect it with a small built-in WebExtension or skip detection and always offer the menu item on http(s) pages).
- Translation: verify in the AAR (`D:/.gradle/caches/modules-2/files-2.1/org.mozilla.geckoview/geckoview/162.0.20261204170453/...`) `org.mozilla.geckoview.TranslationsController` — `SessionTranslation` (`translate(from, to, options)`, `restoreOriginalPage()`, `Delegate.onTranslationStateChange`, `onExpectedTranslate`, `onOfferTranslate`) and `RuntimeTranslation` (`listSupportedLanguages()`, `manageLanguageModel`, `listModelDownloadStates`, `preferredLanguages`, `isTranslationsEngineSupported`), plus any prefs needed (`browser.translations.enable`; check `gecko/GeckoPrefs.kt`, `gecko/EngineSettings.kt`).
- Sessions/menu: `app/src/main/java/app/zen/browser/gecko/ZenGeckoSession.kt`, `ui/main/MainViewModel.kt`, `ui/main/ZenChrome.kt` (menu sheet: icon row + rows, "Desktop site" ~:547 and the uBlock row), `ui/main/AddressDisplay.kt` (what the address bar shows), `gecko/HistoryRules.kt` (history must store the original article URL, not `about:reader`), page sheet style `ui/main/PagePromptUi.kt`, `ui/main/ExtensionPopupUi.kt`.
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## Design
A. Reader view
1. Menu row "Reader view" on http(s) pages (disabled/hidden when the page is not readerable, if detection is possible). Tapping loads `about:reader?url=<encoded current URL>` in the same tab; the menu row becomes "Close reader view" (goes back to the original URL; system Back also exits).
2. Address bar shows the original article host/URL with a small reader icon, not `about:reader?...`. History records the original URL only. Reader view works in private tabs too.
3. Reader view's own toolbar (font, size, theme) is Firefox's; keep it. Zen's dark/light theme preference passed if the reader supports a URL/pref for it (optional).
B. Translate page
1. On start, if `isTranslationsEngineSupported` is false, hide everything below (log once).
2. Menu row "Translate page…": a bottom sheet with From (Detected language / list) and To (defaults to the device language), Translate button, progress, and "Show original" when translated. First use of a language pair downloads its model (show size if the API reports it, and a progress/"Downloading language" state); errors show a message.
3. When Gecko offers a translation (`onOfferTranslate`) for a page not in the user's language, show a small non-blocking chip/snackbar "Translate this page?" with Translate / Not now (at most once per site per session). Setting "Offer to translate pages" (default on).
4. Settings > General > "Translation languages": list of downloaded language models with delete (via `manageLanguageModel`), and total size.

## Out of scope
Reader view saving/offline reading, text-to-speech, translating selected text.

## Constraints
- Sandbox: workspace-write. Files you may change: `app/src/main/java/app/zen/browser/**`, `app/src/main/res/**`, `app/src/test/**`. New files allowed (MPL header).
- No dependency/version/plugin changes. No Room schema change.
- Do NOT run Gradle; the orchestrator builds and resumes you with failures. Do not commit.

## Acceptance criteria
- [ ] On a news article, menu > Reader view shows the clean article; address bar shows the article host; History lists the article URL, not about:reader; Back or "Close reader view" returns to the page.
- [ ] On a non-English page (e.g. `https://de.wikipedia.org/wiki/Browser`), Translate page translates to English after the model download; "Show original" restores it. The offer chip appears on such a page.
- [ ] Settings shows downloaded language models and can delete them.
- [ ] JVM tests for reader URL wrap/unwrap and address display, history mapping, language default choice. `:app:testGeckoviewDebugUnitTest` and `:app:assembleGeckoviewDebug` green when the orchestrator runs them.

## Output
Answer in the provided JSON schema. API evidence (from the AAR) in `findings[].evidence`. Every modified file in `files_changed`.
