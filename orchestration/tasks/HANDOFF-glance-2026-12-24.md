# Handoff: Glance (feat/glance)

State: built and unit-tested; PR open. Reload version of "Open in tab" (createNewTab with the card's current URL); no phone was connected, so the live-session handoff was not attempted.

Files: `ui/main/GlanceLogic.kt` (pure rules, tested), `GlanceCard.kt` (card UI), `MainViewModel.kt` (openGlance, closeGlance, glanceBack, glanceToTab), `BackNavigation.kt` (BackAction.GLANCE first), `LinkContextMenu.kt` (first row), `ZenGeckoSession.kt` (`allowExtensionInstall`, `onKilled`).

Phone checks still to do: long-press > Glance; Back order; swipe-down on the handle; private card is purple and writes no history; Close/Open in tab sizes; TalkBack labels; light mode; low-RAM device; page behind restored after close (extension actions).

Left for later: a download link opened in Glance shows a blank card (no message); "Open in tab" session handoff; the "took too long to answer" line from the mock is not shown (no helper text rule).
