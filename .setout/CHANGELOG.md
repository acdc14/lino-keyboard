# Changelog

Semver, 0.x while in beta: patch = wording and fixes · minor = additions, and may break things (with migration notes) · 1.0 once the format is stable.

## v0.1.3 (unreleased)

- When the E2E runs in CI is a project choice (testing lens, Init block E), kept in the repo variable `SETOUT_E2E`: `every-pr` (default when unset), `on-demand` (label `e2e` on a PR, Run workflow, always on the release PR) or `local`. Recommended `on-demand` when the E2E needs an emulator or hardware. It moves to its own `e2e` workflow; `check` no longer runs it. When it isn't on every PR, Verify runs `tools/e2e.sh` for changes that touch a critical flow.
- Existing projects: create the `e2e` label, set the variable (`gh variable set SETOUT_E2E --body on-demand`, for example) and record the choice in `docs/decisions.md`; without the variable the E2E keeps running on every PR.

## v0.1.2 (unreleased)

- The `approval` check accepts a change already approved in `docs/roadmap.md` on the base branch (branch `<NNN>-…`), so v1 changes approved through the roadmap PR don't need the label again on their own PRs. The workflow passes the PR branch to `.setout/approval.sh`.

## v0.1.1 (unreleased)

- The owner profile (`.setout/profile.md`) is no longer committed: the template `.gitignore` ignores it, and Init records the values a project uses in its docs (mobile app id in `decisions.md`). Existing projects: add `.setout/profile.md` to `.gitignore` and run `git rm --cached .setout/profile.md`.
- UI: controls fit how the option set can grow (fixed sets of up to 4 inline; growable sets get their own screen with a list); the ui lens asks it in every spec.
- Init tells the user that the roadmap PR's `approval` check stays red until it's labeled.
- Approving: the README says to tell the session (it labels after confirming, sets the statuses and marks the PR ready); at session start Claude also catches PRs labeled on GitHub whose statuses are still pending.
- Project `CLAUDE.md` template: no `Owner` section (core rules already point to the profile).

## v0.1.0 (2026-12-09)

First release of Setout.

- Releases ship as a new-project folder (`.zip`, `.tar.gz`): unpack, open Claude, run Init.
- Init: owner profile in `.setout/profile.md`; questionnaire in blocks A–H with lens questions; Claude proposes 2–3 stacks from the answers, the user picks; gitleaks-only skeleton before the first commit; private GitHub repo over HTTPS; label set; roadmap PR with every v1 spec; change 001 sets the project up.
- Changes as spec files (`docs/changes/NNN-*.md`) approved with the `spec-approved` label and an owner merge; phases Spec → Build → Verify → Review → Close; living specs in `docs/specs/`.
- Lenses: security, ui, data, performance, testing, ops; one reviewer per triggered lens (PASS / CONCERNS / FAIL).
- Agents `setout-spec`, `setout-reviewer`, `setout-tracker`. UI work uses Claude's `frontend-design` plugin unless the project names another design skill.
- One check for hook and CI (`.setout/run-check.sh`): managed-file hashes, the project's `tools/check.sh` in its container, and `tools/e2e.sh` in CI. `pre-push` hook rejects pushes to `main`. An `approval` workflow fails PRs that change code without `spec-approved`.
- `.setout/sync.sh`: verify, apply a release folder (update or rollback), optional release notice.
