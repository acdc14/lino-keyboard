---
name: setout-queue
description: Builds approved Setout changes one after another without the user present. Use when the user says "run the queue" or asks to build the approved or pending changes in a row, interactive or headless.
---
# Unattended queue

Each change goes through the normal phases, approvals and hand-offs of `.setout/method/rules/process.md`; this only says how to chain them.

- Started with "run the queue", interactive or headless (`claude -p "run the queue"`). Per-run cap: 3 changes, unless the project's `CLAUDE.md` sets another.
- Takes the next `approved` change, in the order of the roadmap table, whose dependencies are done (`.setout/status.sh`, Ready to build). One change at a time.
- A change that hits the fix cap is left with `needs-owner` and the queue takes the next one.
- Stops on: no unblocked approved change, broken check on `main`, per-run cap. Leaves a summary: what's done, what waits on the user, next steps in order.
- Headless runs (`claude -p`) ignore the project's `permissions.allow` until the folder is trusted: open it once in an interactive session and accept the trust prompt.
