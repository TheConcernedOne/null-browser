---
name: review-gate
description: Run the Opus review subagent over the full diff before a PR and act on its findings. Use before every PR (lean gate), and again for the ship audit of a real release.
---

# Review gate

1. **Get the diff ready.** Everything committed on your branch; run your area's unit tests first and keep the output. Reviewer is never the author: do not review your own diff.
2. **Spawn one reviewer:** `Agent` with `subagent_type: general-purpose`, `model: opus`. Prompt: the PR goal in 3 lines, the base (`git diff master...HEAD`), the checklist from `docs/WORKFLOW.md` section 6, and "report findings as: severity (high/medium/low), `file:line`, problem, concrete fix; verify each against the code; say 'no findings' explicitly; under 80 lines; do not edit files".
3. **Read the findings, don't trust them.** Check each cited `file:line` yourself. Drop findings with no evidence or that contradict the brief.
4. **Fix real findings** (high and medium always). At most 2 fix loops; after that, list what remains in the PR under "not fixed".
5. **Re-check only what changed:** re-run the affected tests, re-read the fix diff. A second Opus call only when a fix was large or touched security.
6. **Record the verdict** in the PR template: findings count by severity, which were fixed, which were declined and why.

Cost note: one Opus call per PR is the budget. Do not use Opus for exploration, implementation or per-commit review.
