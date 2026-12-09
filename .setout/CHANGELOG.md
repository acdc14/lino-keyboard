# Changelog

Semver, 0.x while in beta: patch = wording and fixes · minor = additions, and may break things (with migration notes) · 1.0 once the format is stable.

## v0.1.0 (2026-12-09)

First release of Setout.

- Releases ship as a new-project folder (`.zip`, `.tar.gz`): unpack, open Claude, run Init.
- Init: owner profile in `.setout/profile.md`; questionnaire in blocks A–H with lens questions; Claude proposes 2–3 stacks from the answers, the user picks; gitleaks-only skeleton before the first commit; private GitHub repo over HTTPS; label set; roadmap PR with every v1 spec; change 001 sets the project up.
- Changes as spec files (`docs/changes/NNN-*.md`) approved with the `spec-approved` label and an owner merge; phases Spec → Build → Verify → Review → Close; living specs in `docs/specs/`.
- Lenses: security, ui, data, performance, testing, ops; one reviewer per triggered lens (PASS / CONCERNS / FAIL).
- Agents `setout-spec`, `setout-reviewer`, `setout-tracker`. UI work uses Claude's `frontend-design` plugin unless the project names another design skill.
- One check for hook and CI (`.setout/run-check.sh`): managed-file hashes, the project's `tools/check.sh` in its container, and `tools/e2e.sh` in CI. `pre-push` hook rejects pushes to `main`. An `approval` workflow fails PRs that change code without `spec-approved`.
- `.setout/sync.sh`: verify, apply a release folder (update or rollback), optional release notice.
