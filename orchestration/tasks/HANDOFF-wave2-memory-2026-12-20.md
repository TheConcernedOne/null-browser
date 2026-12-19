# Handoff: wave2-memory (2026-12-20)
Budget: wave2-memory | lead Sonnet 5.5 | plan: 4 stages, 5 subagents (haiku 3, sonnet 0, opus 1) | stop at: ~60 tool calls or the PR | actual: ~30 tool calls, 4 subagents (haiku 3, opus 1), no stage over plan
## Done
- `ThumbnailStore.save` recycles the full-size capture after making the 360 px copy; `ThumbnailStore.trimMemory()` evicts the heap cache (files stay).
- `ui/main/TrimMemory.kt` `trimResponse(level)`: UI_HIDDEN and above drop thumbnail memory; RUNNING_LOW/CRITICAL/>=BACKGROUND also close hidden sessions (the existing behaviour). `MainActivity.onTrimMemory` uses it; `MainViewModel.trimThumbnails()`.
- `HistoryDao.observeCount()` (`SELECT COUNT(*)`) replaces `observeAll()` used only for emptiness (`HistoryViewModel.hasHistory`) and a count (`SettingsViewModel.historyCount`).
- Tests: new `TrimMemoryTest`; added cases in `ThumbnailDeletionTest` and `HistoryDaoTest`.
## Verified
- Not run. Gradle cannot start in Claude shells on this PC (loopback error). Opus review read the diff: no blocking findings.
## Not done / not verified
- No unit tests, no assemble, no phone measurement (numbers are "to be measured").
- Not changed: History/Bookmarks/Logins/Downloads lists still load every row for their screens (cap would hide old entries; needs a paging decision). `ThumbnailStore.deleted` set grows by one string per deleted tab. Orphan thumbnail files after a process death are never swept (cacheDir, disk only). Tab.scrollX/scrollY/zoomLevel/isDiscarded and TabDao writers have no callers (dead columns). Inactive-tab closing runs only at start and on pref change. Recycle is skipped on the `deleted` early return.
- Reviewer noted the `pendingPagePrompts` leak idea is wrong (`destroy()` already dismisses prompts), so no change was made there.
## Next
- Lead: run the PR's test command in the owner's Terminal, mark the PR ready, run the measurement protocol on the Xiaomi.
## Open decisions for the owner
- Should UI_HIDDEN drop thumbnails (current), or only BACKGROUND? UI_HIDDEN also fires for file pickers and share sheets; cost is a WebP decode on the next tray open.
- History/Downloads paging (cap or paginate)?
## Lessons
- Verify a "leak" claim from a research digest before coding it: it was already handled by `ZenGeckoSession.destroy()`.
