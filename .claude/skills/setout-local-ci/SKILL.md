---
name: setout-local-ci
description: Runs a PR's checks locally when GitHub Actions can't start its jobs (no minutes left, a failed payment or the spending limit). Use when the checks of a PR or of `main` fail without having run, never for a job that ran and failed.
---
# CI that can't start

When GitHub Actions has no minutes left or a payment failed, its jobs fail without running. Only then, a local run stands in for CI:

1. Confirm it for every failed job of the PR's last commit: no steps, and an annotation saying the job was not started because of payments or the spending limit (`gh api repos/{owner}/{repo}/actions/runs/<run>/jobs`, `gh api repos/{owner}/{repo}/check-runs/<job>/annotations`). One job that did run and failed is a real failure: no exception.
2. Tell the owner, who can fix it in GitHub's billing settings.
3. With `main` merged into the branch and pushed, clone the repo into a new temporary folder, on the PR's last commit. There, with `COMPOSE_PROJECT_NAME=local-ci-<NNN>` set (its own volumes, empty like CI's), run `.setout/run-check.sh`, with `--e2e` when CI would have run the E2E, and `.setout/approval.sh` with the PR's base, labels and branch, and the other open PRs' branches. Then `docker compose down -v --rmi local` with the same variable, and delete the folder.
   A server that refuses a download (429, 5xx) isn't a failure of the check: keep the folder and its volumes, and run it again there later, so what was already downloaded isn't asked for again. After 3 tries, tell the owner and ask how to go on. Clean up only once it passes, fails for real or is given up.
4. If it all passes, record it in Result, `- Local CI: <commit> · <what ran> → pass · Actions didn't start (<reason>)`, and tell the owner. That docs-only commit doesn't need another run; any other does.
5. The owner merges, also with auto-merge: `.setout/merge.sh` still requires CI's own checks.

A check on `main` that didn't start for this reason isn't a broken check.
