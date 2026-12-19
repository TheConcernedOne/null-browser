---
name: token-budget
description: Write the session budget line at the start and check it at handoff. Use at the start of every session and when deciding whether to split or hand off.
---

# Token budget

Cost = calls x context size (`docs/WORKFLOW.md` section 1). Start every session with one line:

```
Budget: <name> | lead <model> | plan: <n> stages, <n> subagents (haiku <n>, sonnet <n>, opus <n, max 1; 2 only if a fix was large or touched security>) | stop at: <~60 tool calls or a stage> | actual: <fill at handoff>
```

Checks, during the session:
- Reading a file over ~300 lines or any log? Send a Haiku subagent for a digest, or `grep`/`head`.
- Running several checks? One command that prints one summary line each.
- Stage finished (research done, implementation done)? Write the handoff and end the session, or `/compact` if you must stay.
- About 60 tool calls used, or you pasted long output into the chat? Hand off now.
- More than 3 live sessions? Do not start another.

At handoff, fill `actual:`. If it was over 1.5x the plan, add one line in the handoff saying what grew (so the next wave sizes better).
