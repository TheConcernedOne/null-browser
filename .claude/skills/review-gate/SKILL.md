---
name: review-gate
description: Audit the full diff with a different vendor than its author (Codex, Gemini or Claude Opus) before a PR, verify the findings and turn each into a check. Use before every PR, and again for the ship audit of a real release.
---

# Review gate (cross-vendor audit)

Rules (who audits what, risky changes, fallback): `AGENTS.md` "Audit".

1. **Get the diff ready.** Everything committed, including STATE and DECISIONS edits (a later commit makes the audit stale). Run your area's tests first and keep the output.
2. **Run it:** `.\scripts\audit.ps1 -Author <claude|codex|gemini|human> -Goal "<3 lines>"`. Run it in the background; it can take several minutes per auditor.
3. **Exit 3:** spawn one `Agent` (`subagent_type: general-purpose`, `model: opus`) with the brief file the script names, then replace the `TODO` lines. If Claude wrote some of the code this is the same-vendor fallback (normal change, or second auditor of a risky one): give the reason on the `Fallback:` line.
   **Exit 2:** a risky change and no outside auditor ran. Wait and run it again.
4. **Read the findings, don't trust them.** Check each cited `file:line` yourself. A wrong one gets `declined: <why>`.
5. **Fix real findings** (high and medium always) and **add the check** that would have caught each one; put its path after `test:`. Use `no-test: <why>` only when nothing can be automated.
6. **Audit the new head** after fixing. At most 2 fix loops; then list what remains in the PR.
7. **PR body:** the script's `## Audit` block, plus the finding lines from earlier loops.
