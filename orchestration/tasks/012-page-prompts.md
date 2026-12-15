# Task: Page prompts (GeckoView PromptDelegate): dropdowns, JS dialogs, file upload, HTTP login, date/colour pickers

## Goal
`ZenGeckoSession` never sets `session.promptDelegate`, so GeckoView drops every page prompt. Phone-verified (UX audit `docs/ux-audit-2026-12-15/REPORT.md` C1/C2): tapping a `<select>` opens nothing, and `confirm()` returns Cancel without showing a dialog. Implement a `GeckoSession.PromptDelegate` and Compose UI for it, so ordinary sites work.

## Context
- Session wrapper: `app/src/main/java/app/zen/browser/gecko/ZenGeckoSession.kt` (delegates set around :240-298; listener interfaces :432-458; `contentListener` :68).
- ViewModel wiring of session listeners: `app/src/main/java/app/zen/browser/ui/main/MainViewModel.kt` (:568 `contentListener`; download-offer pattern as a model of a pending one-shot UI request: `_downloadOffer` :154, `confirmDownload`/`cancelDownload` :704-716; current session `_currentSession` :138).
- Screen: `app/src/main/java/app/zen/browser/ui/main/MainActivity.kt` `BrowserScreen` (download `AlertDialog` :437-457 and external-link dialog :459-472 are the style to follow; `BrowserModeTheme` in `ZenChrome.kt:111`).
- GeckoView version `162.0.20261204170453` (`gradle.properties:29`). Check the exact PromptDelegate API (class names, `confirm(...)` overloads, `PromptInstanceDelegate`/`setDelegate` for page-side dismissal, `FilePrompt.confirm(Context, Uri[])`) with `javap` on the GeckoView AAR in the Gradle cache (`~/.gradle/caches/modules-2/files-2.1/org.mozilla.geckoview/`). Don't guess signatures.
- Theme tokens: `ui/theme/ZenTheme.kt` (`ZenSpacing`, `ZenRadius`, `ZenSize`). Follow `DESIGN.md` (Material 3 dialogs/sheets, plain copy).
- Do NOT read: root `*.txt`/`*.log` dumps, `app/build/`.

## What to build
1. **`gecko/PagePrompts.kt`** (new, pure Kotlin where possible): a sealed `PagePrompt` UI model, one subtype per prompt kind, each holding the data the UI needs plus a way to answer (confirm/dismiss) that wraps the Gecko prompt and completes its `GeckoResult`. Pure, unit-testable helpers:
   - flatten `ChoicePrompt.Choice[]` (nested groups, separators, disabled, selected) into a display list;
   - convert between HTML input values and dates/times for `DateTimePrompt` types DATE ("yyyy-MM-dd"), TIME ("HH:mm"), DATETIME_LOCAL ("yyyy-MM-ddTHH:mm"), MONTH ("yyyy-MM"), WEEK ("yyyy-Www"), honouring min/max where given;
   - parse/format `#rrggbb` colours;
   - page origin for titles (`"example.com says"`), from the prompt's session URL / host.
2. **`ZenGeckoSession`**: set `session.promptDelegate`. Handle: `onAlertPrompt`, `onButtonPrompt` (confirm), `onTextPrompt`, `onAuthPrompt` (HTTP login; respect `ONLY_PASSWORD` flag), `onChoicePrompt` (MENU / SINGLE / MULTIPLE), `onDateTimePrompt`, `onColorPrompt`, `onFilePrompt` (single/multiple, mime types), `onBeforeUnloadPrompt` (Leave/Stay), `onRepostConfirmPrompt` (Resend/Cancel), `onSharePrompt` (navigator.share → Android share sheet; return SUCCESS/ABORT). Leave login/credit-card/address save-select and popup prompts at GeckoView defaults. Forward each as a `PagePrompt` through a new listener (e.g. `PromptListener` with `onPrompt(PagePrompt)` and `onPromptDismissed(PagePrompt)` for when the page withdraws it via the prompt-instance delegate).
3. **`MainViewModel`**: keep pending prompts per tab. Expose `pagePrompt: StateFlow<PagePrompt?>` = the oldest pending prompt of the **current** tab; prompts from background tabs wait until that tab is current. Answering removes it. Closing a tab dismisses its pending prompts. Private tabs work the same.
4. **UI (`ui/main/PagePromptUi.kt`, new) rendered from `BrowserScreen`**, inside `BrowserModeTheme(isPrivate)`:
   - Alert/confirm/text: `AlertDialog`, title "<host> says", message, OK / Cancel, text field for prompt with its default value.
   - Auth: title "Sign in to <host>", message, username (unless password-only) + password (masked, show/hide), Sign in / Cancel.
   - Choice: `ModalBottomSheet` with the list (group headers, separators, disabled rows greyed, current selection marked). Single/menu: tap answers. Multiple: checkboxes + Done.
   - Date/time: Material 3 `DatePickerDialog` / time picker (date then time for datetime-local; month/week via the date picker converted by the helpers), with Clear (empty value) and Cancel.
   - Colour: dialog with ~16 swatches + hex field, current colour preselected.
   - File: launch `ActivityResultContracts.OpenDocument` / `OpenMultipleDocuments` with the prompt's mime types (fallback `*/*`); answer with the picked URIs; cancel → dismiss.
   - Before-unload: "Leave this page?" / "Changes you made may not be saved." Leave / Stay. Repost: "Resend data?" Resend / Cancel.
   - Back or tapping outside = dismiss (Cancel semantics). Every prompt must always end in exactly one confirm or dismiss (no leaked GeckoResult).
5. **Tests** `app/src/test/java/app/zen/browser/gecko/PagePromptsTest.kt`: choice flattening (nested group, separator, disabled, preselected), every date/time type round-trip and min/max clamp, colour parse/format incl. invalid input, host title.

## Constraints
- Sandbox: workspace-write. Files you may change/create: `gecko/ZenGeckoSession.kt`, `gecko/PagePrompts.kt` (new), `ui/main/MainViewModel.kt`, `ui/main/MainActivity.kt`, `ui/main/PagePromptUi.kt` (new), `app/src/test/java/app/zen/browser/gecko/PagePromptsTest.kt` (new). All under `app/src/main/java/app/zen/browser/` unless stated.
- No dependency/version changes. Material 3 date/time pickers are already in the compose material3 artifact (opt-in `ExperimentalMaterial3Api` is fine). Follow AGENTS.md.
- Gradle: do NOT run Gradle; the orchestrator builds and tests.

## Acceptance criteria
- [ ] `promptDelegate` set on every session (normal and private), handling every prompt kind listed in 2.
- [ ] A `<select>` opens a sheet listing its options; picking one sets it on the page.
- [ ] `confirm()` shows "<host> says" with OK/Cancel and returns the user's choice; `alert()` and `prompt()` likewise.
- [ ] `<input type=file>` opens the system picker and the chosen file is submitted.
- [ ] HTTP basic auth shows a sign-in dialog; correct credentials load the page.
- [ ] date/time/color inputs open pickers and set the value.
- [ ] Prompts from a background tab don't appear over another tab; closing a tab with a pending prompt leaks nothing.
- [ ] New unit tests cover the pure helpers.

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`. Note any GeckoView API that differed from this brief.
