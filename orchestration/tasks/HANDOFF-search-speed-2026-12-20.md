# Handoff: search speed (2026-12-20)
Budget: wave2-search-speed | lead Sonnet 5.5 | plan: 4 stages, 3 subagents (haiku 2, sonnet 0, opus 1) | actual: 4 stages, 3 subagents (haiku 2, opus 1), ~35 tool calls; within plan.
## Done
- Draft PR https://github.com/TheConcernedOne/zen-android-unofficial/pull/5 (branch `claude/wave2-search-speed-3e0ecb`, 2 commits).
- `AddressSuggestions.kt`: host-prefix key computed once per row (same ordering).
- `MainViewModel.suggestAddress`: passcode check inside the IO block (var read first on caller thread).
- `ZenChrome.kt:224`: `remember` around `classifyAddressInput`.
- Tests: `AddressSuggestionsRankingTest` (equivalence vs old comparators; opt-in timing), `HistorySuggestBenchmarkTest` (50k rows, opt-in).
## Verified
- Not run (Gradle cannot start in Claude shells). Opus review by reading: no bugs; nits fixed.
## Not done / not verified
- Nothing compiled. No phone numbers. History `instr()` scan untouched (no index can help; FTS rejected: migration + triggers + tokenizer support). `BookmarkDao.search` unbounded, rows cleared per keystroke: left as is.
- STATE.md/DECISIONS.md not edited (other sessions own them; avoids merge conflicts). Lead: add a row/line when merging.
## Next
- Lead runs in owner's Terminal: `.\gradlew.bat :app:testGeckoviewDebugUnitTest --tests 'app.zen.browser.ui.main.*' --tests 'app.zen.browser.db.HistorySuggestionsTest' --tests 'app.zen.browser.db.HistorySuggestBenchmarkTest'`, then once with `$env:ZEN_BENCH='1'` to get timings (grep `ZEN-BENCH` in the test-results XML). If `history.suggest` at 50k rows is slow (>~50 ms JVM), the next candidate is a cheaper CASE key or a min query length (owner decision), not an index.
## Open decisions for the owner
- Is a small, low-risk cleanup enough, or should a measured slow scan justify a min query length / FTS?
## Lessons
- The omnibox was already debounced + cancelled + on IO; measure before adding machinery.
