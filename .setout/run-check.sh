#!/usr/bin/env bash
# The check, as the pre-commit hook and CI run it: managed-file hashes and
# the project's tools/check.sh in the app container. With --e2e (a full local run), also the
# project's tools/e2e.sh from the host, if it exists.
# Runs every step so one run shows all failures.
set -uo pipefail
cd "$(git rev-parse --show-toplevel)" || exit 1
failed=""

hooks_dir=$(cd "$(git rev-parse --git-path hooks)" 2>/dev/null && pwd -P)
if [ -z "${CI:-}" ] && [ "$hooks_dir" != "$(pwd -P)/.setout/hooks" ]; then
  echo "warning: git hooks are off here; run: git config core.hooksPath .setout/hooks"
fi

echo "== managed files"
.setout/sync.sh verify || failed="$failed managed-files"

echo "== tools/check.sh"
docker compose run --build --rm -T app tools/check.sh || failed="$failed check.sh"

if [ "${1:-}" = --e2e ]; then
  if [ -f tools/e2e.sh ]; then
    echo "== tools/e2e.sh"
    bash tools/e2e.sh || failed="$failed e2e.sh"
  else
    echo "== tools/e2e.sh: none in this project"
  fi
fi

if [ -n "$failed" ]; then
  echo "RUN-CHECK FAILED:$failed"
  exit 1
fi
echo "RUN-CHECK OK"
