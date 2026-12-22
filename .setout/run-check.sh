#!/usr/bin/env bash
# The check, as the pre-commit hook and CI run it: managed-file hashes, the roadmap against the
# specs (.setout/status.sh check) and the project's tools/check.sh in its container: the service check of compose.check.yaml when the
# project has that file (its own compose.yaml isn't made for the check), else the service app.
# With --e2e (a full local run), also the project's tools/e2e.sh from the host, if it exists.
# With --base <commit> (CI on a PR), when every file changed since <commit> is under docs/,
# gitleaks replaces tools/check.sh.
# Runs every step so one run shows all failures.
# At the end it removes the Compose network it leaves behind, unless the project has containers:
# there is one per folder (each worktree too), and Docker runs out of them at about 30.
set -uo pipefail
cd "$(git rev-parse --show-toplevel)" || exit 1
failed="" e2e="" base=""
compose=(docker compose) service=app
[ ! -f compose.check.yaml ] || { compose=(docker compose -f compose.check.yaml); service=check; }
run=("${compose[@]}" run --build --rm -T "$service")
while [ $# -gt 0 ]; do
  case $1 in
    --e2e) e2e=1 ;;
    --base) base=${2:-}; shift ;;
    *) echo "usage: .setout/run-check.sh [--e2e] [--base <commit>]" >&2; exit 2 ;;
  esac
  shift
done

docs_only=""
if [ -n "$base" ]; then
  if ! git rev-parse -q --verify "$base^{commit}" >/dev/null; then
    echo "warning: base $base not found; running the full check"
  elif [ -n "$(git diff --name-only "$base"...HEAD)" ] \
    && [ -z "$(git diff --name-only "$base"...HEAD -- . ':(exclude)docs/')" ]; then
    docs_only=1
  fi
fi

hooks_dir=$(cd "$(git rev-parse --git-path hooks)" 2>/dev/null && pwd -P)
if [ -z "${CI:-}" ] && [ "$hooks_dir" != "$(pwd -P)/.setout/hooks" ]; then
  echo "warning: git hooks are off here; run: git config core.hooksPath .setout/hooks"
fi

echo "== managed files"
.setout/sync.sh verify || failed="$failed managed-files"

echo "== roadmap and specs"
.setout/status.sh check || failed="$failed roadmap"

if [ -n "$docs_only" ]; then
  echo "== gitleaks (only docs/ changed since $base: tools/check.sh skipped)"
  "${run[@]}" gitleaks git . --no-banner --redact -v || failed="$failed gitleaks"
else
  echo "== tools/check.sh"
  "${run[@]}" tools/check.sh || failed="$failed check.sh"
fi

if [ -n "$e2e" ]; then
  if [ -f tools/e2e.sh ]; then
    echo "== tools/e2e.sh"
    bash tools/e2e.sh || failed="$failed e2e.sh"
  else
    echo "== tools/e2e.sh: none in this project"
  fi
fi

# Best effort: it never changes the result.
name=$("${compose[@]}" config 2>/dev/null | sed -n 's/^name: //p')
if [ -n "$name" ] && containers=$(docker ps -aq --filter "label=com.docker.compose.project=$name" 2>/dev/null) \
  && [ -z "$containers" ]; then
  docker network ls -q --filter "label=com.docker.compose.project=$name" 2>/dev/null \
    | xargs -r docker network rm >/dev/null 2>&1 || true
fi

if [ -n "$failed" ]; then
  echo "RUN-CHECK FAILED:$failed"
  exit 1
fi
echo "RUN-CHECK OK"
