# Workflow: Docker, Git, checks

## Reproducible environment

- Every project defines its toolchain in a container: `Dockerfile` and `compose.yaml`, with pinned versions (exact image tags; downloaded binaries verified with a checksum). It's the source of truth for versions. A project whose own `compose.yaml` isn't made for the check (no `app` service with the tools) adds `Dockerfile.check` and `compose.check.yaml` with a service `check`, on the same versions; `run-check.sh` uses it when present.
- Run every command in the container: `docker compose run --rm app <command>` (install, test, lint, build, scripts). The check and CI run there.
- The container runs as the host user's UID (e.g. an entrypoint with `setpriv`), so files it writes stay editable and CI runners work. One-off containers too (captures, scanners): `--user "$(id -u):$(id -g)"` or the same entrypoint. Dependencies (`node_modules`, caches) live in named volumes, not in the bind mount.
- Before removing a worktree, run `docker compose down` in it, unless `compose.yaml` sets a fixed `name` (then it's shared with the main folder): each folder has its own Compose network, and Docker runs out of them at about 30.
- Without Docker (e.g. a cloud sandbox): install the same pinned versions from the `Dockerfile` in that disposable environment. Never on a machine the owner keeps, unless the owner profile allows it.

## Git

- Conventional Commits: `feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `chore:`. Reference the change: `feat: add login (003)`.
- Amend and rebase only before pushing. A pushed branch catches up by merging `main` into it.
- One logical change per commit. Stage selectively, not `git add -A` by default.
- Branches: `<NNN>-<short-title>`, lowercase, the change file's name without `.md` (e.g. `003-password-policy` for `docs/changes/003-password-policy.md`; after `999` comes `1000`). One branch and one PR per change. Exceptions: Init's `000-roadmap`, specs PRs (`specs-<topic>`, `process.md`, Approvals) and Setout updates' `sync-vX.Y.Z`. Never push to `main`: the managed `pre-push` hook rejects it.
- Remote: HTTPS with gh as the repo's credential helper (Init, step 6), not SSH, whatever gh's own git protocol is.
- GitHub from scripts: labels and PR edits via `gh api` (`gh pr edit` can fail on repos without classic Projects).
- Identity: the user's own git config. Setout never sets `user.name` or `user.email`; if they're missing, the user configures them.

## Checks

- Each project has one check command, `tools/check.sh`, that runs lint, format check, typecheck/syntax and tests in the container.
- `.setout/run-check.sh` (managed) is what the `pre-commit` hook (`.setout/hooks/`, enabled via `core.hooksPath`; run-check warns when it isn't; a project's own hooks run after Setout's, `.setout/sync.sh hooks <folder>`) and CI (GitHub Actions, every PR once it's ready, not while it's a draft) run: managed-file hashes, the roadmap against the specs (`.setout/status.sh check`) and `tools/check.sh` in the app container. On a PR whose changes are all under `docs/` (a spec, the roadmap), CI runs gitleaks in the app container instead of `tools/check.sh`; every other PR runs the full check, and so does a push to `main`, unless `.setout/ci-checked.sh` finds it already checked: its tree is the merged PR's head, the check passed there and on the previous `main`. A merge onto a `main` that moved under the PR is checked again. A failure blocks the commit or the PR. In CI it has 20 minutes; a project that needs more, measured from empty volumes, sets the repo variable `SETOUT_CHECK_TIMEOUT` (`gh variable set SETOUT_CHECK_TIMEOUT --body 40`), never edits the workflow.
- E2E: `tools/e2e.sh` (project-owned) runs the critical flows from the host with `docker compose` (app + Playwright service). CI runs it in the `e2e` workflow as the project chose at Init (repo variable `SETOUT_E2E`): `on-demand` (the default: label `e2e` on a PR, or Run workflow), `every-pr` (also on a push to `main`, skipped like the check when already checked on the PR), or `local`; locally, `.setout/run-check.sh --e2e`. The hook skips it to stay fast.
- The hook checks the working tree, not the staged snapshot. For partial commits, `git stash -k -u` first.
- Never bypass hooks (`--no-verify`). Fix the cause.
- CI that can't start (no GitHub Actions minutes left, a failed payment): the `setout-local-ci` skill, a local run in its place. Never when a job did run and failed: that's a real failure.

## Waiting

- Long commands (builds, test suites, emulators) run in the background; wait for the task's completion notice or on its PID (`wait`, `tail --pid`). Never poll by process name: `pgrep -f <text>` also matches the polling command that contains `<text>`, so the wait never ends.
- Every wait has a limit sized to the job (`timeout 15m …`, or a deadline in the loop). When it expires, report what is still running instead of waiting again.
