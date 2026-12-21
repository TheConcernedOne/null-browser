# Task: <one-line title>

## Goal
<What to find out or change, and why. One paragraph.>

## Context
- Relevant files: `<path>`, `<path>:<line>`
- Known facts / prior findings: <bullets with evidence>
- Do NOT read: `app/build/`, `orchestration/runs/`, `orchestration/archive/`, `docs/archive/`, `archive/` (unless listed above); grep them

## Constraints
- Author of this piece: codex | gemini | claude (so it is audited by another vendor)
- Sandbox: read-only | workspace-write (files you may change: `<paths>`)
- No dependency/version changes unless stated. Follow AGENTS.md.
- Gradle: do NOT run Gradle (the orchestrator builds and tests) | allowed: one compile-only task `<task>`.

## Acceptance criteria
- [ ] <observable outcome, e.g. "root cause identified with file:line evidence">
- [ ] <validation command and expected result, if any>

## Output
Answer in the provided JSON schema. Put evidence in `findings[].evidence`. List every file you modified in `files_changed`.
