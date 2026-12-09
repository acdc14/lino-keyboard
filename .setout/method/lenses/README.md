# Lenses

A lens is a concern (security, UI…) applied at two moments: when a change is specified and when it's reviewed. Not a phase, not an agent.

Every lens file has the same sections:

- **Applies when:** triggers. None apply → `✗` in the change and the lens doesn't run.
- **Init:** decided once per project.
- **Spec:** questions per change, `[default]` in brackets. `[!]` = required, no default; blocks the spec with `[NEEDS CLARIFICATION]`.
- **AC patterns:** reusable acceptance criteria.
- **Review:** the reviewer's checklist. Result: PASS · CONCERNS (listed in the PR, never block) · FAIL (blocks merge) · WAIVED (the user accepts a FAIL, with a reason).
- **Verify:** what gets executed for real.
- **Escapes:** one line per escaped defect: date · change · what escaped · question/check added.

Unanswered questions take their default and go under the change's Assumptions; the user's approval confirms them.
