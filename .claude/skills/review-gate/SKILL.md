---
name: review-gate
description: Audit the full diff of a sensitive change with a different vendor than its author (Codex, Gemini or Claude Opus), verify the findings and turn each into a check. Use only when a PR touches sensitive data or security, or for the ship audit of a real release; not for docs, UI or ordinary features.
---

# Review gate (cross-vendor audit)

Rules (what needs an audit, who audits, fallback): `AGENTS.md` "Audit".

1. **Get the diff ready.** Everything committed, including STATE and DECISIONS edits (a later commit makes the audit stale). Run your area's tests first and keep the output.
2. **Run it:** `.\scripts\audit.ps1 -Author <claude|codex|gemini|human> -Goal "<3 lines>"` (add `-ForceRisky` when the change is outside the rules list but handles private data or security). Run it in the background; it can take several minutes per auditor.
3. **Exit 3:** spawn one `Agent` (`subagent_type: general-purpose`, `model: opus`) with the brief file the script names, then replace the `TODO` lines. If Claude wrote some of the code this is the same-vendor fallback (normal change, or second auditor of a risky one): give the reason on the `Fallback:` line.
   **Exit 2:** a risky change and no outside auditor ran. Wait and run it again.
4. **Read the findings, don't trust them.** Check each cited `file:line` yourself. A wrong one gets `declined: <why>`.
5. **Fix the serious findings** and **add the check** that would have caught each one; put its path after `test:`. Use `no-test: <why>` only when nothing can be automated.
6. **One round.** Only a serious finding (crash, data loss, privacy, security) is fixed in the same PR and audited once more. List the rest in the PR for the next change; fixing them now makes the block stale.
7. **PR body:** the script's `## Audit` block, plus the finding lines from earlier loops.
