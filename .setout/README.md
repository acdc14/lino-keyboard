<h1>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/acdc14/setout/main/identity/logo-dark.svg">
    <img alt="Setout" src="https://raw.githubusercontent.com/acdc14/setout/main/identity/logo-light.svg" height="56">
  </picture>
</h1>

> Mark out the work before you build it.

[![CI](https://github.com/acdc14/setout/actions/workflows/test.yml/badge.svg)](https://github.com/acdc14/setout/actions/workflows/test.yml)
[![Release](https://img.shields.io/github/v/release/acdc14/setout)](https://github.com/acdc14/setout/releases)
[![License: Apache 2.0](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

Setout is a spec-driven development method for Claude Code. Every change starts as a spec you approve; agents build it, verify it against the spec and review it through lenses (security, UI, data, performance, testing, ops). Stack-agnostic: Claude proposes stacks from your answers and you pick. Beta (0.x): expect changes between minor versions.

## How it works

Each change goes through the same phases; ✋ marks where you decide:

1. **Spec ✋**: an agent writes the change spec (goal, scope, acceptance criteria) in a draft PR. You approve it with the `spec-approved` label.
2. **Build and verify**: Claude builds it on the branch, then runs the real product (browser, API, emulator) against the spec.
3. **Review**: one reviewer per lens the change touches; a FAIL blocks the PR.
4. **Merge ✋**: the PR is closed out with the spec updated, and you merge.

CI enforces the approvals: a PR that changes code without an approved spec fails.

## Requirements

- Claude Code, git, the GitHub CLI (`gh`, logged in with the `workflow` scope) and Docker with Compose v2.13 or later. Nothing else is installed on the host: every project command runs in its container.
- A GitHub account: approvals are PR labels and owner merges (or an opt-in auto-merge once nothing waits on the owner).
- Linux, or Windows with WSL2. No other system is supported.

## Start a project

1. Download `setout-vX.Y.Z.zip` (or `.tar.gz`) from the Releases page (not "Source code": those archives can't be installed) and unpack it; rename the folder to your project.
2. Optional: copy a filled `.setout/profile.md` from another project to skip the profile questions.
3. Open Claude Code in the folder and say "run Init". Init asks about the product in short rounds, sets up git and the GitHub repo, and opens a roadmap PR with every v1 change spec.
4. Review the roadmap PR and tell the session you approve it (or label it `spec-approved` on GitHub and tell the session); it marks the changes approved and the PR ready, then you merge it. Then build changes one by one, or say "run the queue" (also headless: `claude -p "run the queue"`) to build up to 3 approved changes in a row.

To see where the changes stand: `.setout/status.sh` (or `.setout/status.sh <NNN>` for one).

## What's in a project

| Path | Owner |
|---|---|
| `.setout/` (method, hooks, `sync.sh`, `run-check.sh`, `status.sh`, `setout.lock`, `templates/`) | Setout: never edit, the check fails |
| `.setout/profile.md` | you |
| `.claude/agents/setout-*.md`, `.claude/skills/setout-*/`, `.github/workflows/setout-*.yml` | Setout |
| `CLAUDE.md`, `.claude/settings.json`, `docs/`, `Dockerfile`, `compose.yaml`, `tools/` | the project |

`.setout/setout.lock` lists every Setout file with its hash.

## Update or roll back

1. Unpack the release you want anywhere (outside the project).
2. On a branch `sync-vX.Y.Z`: `.setout/sync.sh apply <unpacked folder>`. It replaces Setout's files, removes the ones the release dropped, and prints the release notes and the changes to seed files for you to adopt by hand.
3. Commit as `chore: update Setout vX.Y.Z` and open a PR.

A release notice is optional (Init asks): `.setout/sync.sh updates on|off`. When on, `.setout/sync.sh check` looks for a newer release on GitHub every 14 days.

## Change a rule

Rules, lenses and agents are a shared copy. A generic improvement goes upstream as a PR to the Setout repo; if a project needs it now, note it in its `CLAUDE.md` as `TODO(upstream #N)`. A project can waive a rule in `docs/decisions.md` `## Exceptions`.

## Remove Setout from a project

Delete every file listed in `.setout/setout.lock`, then `.setout/`; run `git config --unset core.hooksPath`; remove the Setout lines from `CLAUDE.md`. The project's own files and `docs/` stay.

## FAQ

- **Other coding agents?** Not yet: Setout works with Claude Code only (its subagents, settings and commands). Other agents are on the Roadmap.
- **No GitHub?** Not yet: approvals are GitHub PR labels and merges, CI is GitHub Actions, and Init uses `gh`. Other hosts are on the Roadmap.
- **Private repo without branch protection?** The `pre-push` hook rejects pushes to `main`; Init records the substitute in `docs/decisions.md`.
- **What do the lenses block?** A reviewer's FAIL blocks the PR (a failed checklist item, or an acceptance criterion with no real test). CONCERNS are noted and never block. Only you can waive a FAIL.
- **Out of GitHub Actions minutes?** When the jobs can't even start, Claude runs the same checks locally on a clean copy and you merge the PR yourself. Auto-merge waits for CI.
- **No Docker (e.g. a cloud session)?** Claude installs the versions pinned in the `Dockerfile` in that disposable environment; never on a machine you keep.

## Roadmap

- Git hosts other than GitHub.
- Adopting an existing project.
- Coding agents other than Claude Code.
- Toward 1.0: Setout downloads and verifies releases itself.

## Contributing

Issues and pull requests are welcome. Improvements to the method should be generic, not tied to one project; CI (`tools/test.sh`, shellcheck) must pass.

Report a vulnerability [privately](https://github.com/acdc14/setout/security/advisories/new), not in an issue.

## License

Apache-2.0 (`LICENSE`, `NOTICE`); releases up to v0.2.5 are MIT.

It covers Setout, not your project: what you build with it is yours, under the license you choose. That includes the files Setout starts for you (the seed files, and the `docs/` written from its formats): use them under any terms, with no attribution. The managed files listed in `.setout/setout.lock` stay under Apache-2.0.
