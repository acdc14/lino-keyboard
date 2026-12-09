#!/usr/bin/env bash
# CI (approval workflow): a PR that changes anything outside docs/ needs the spec-approved
# label (process.md, Approvals). Setout update PRs (label sync) have no spec.
#   .setout/approval.sh <base commit> "<PR labels, space-separated>"
set -euo pipefail
[ $# -eq 2 ] || { echo "usage: .setout/approval.sh <base commit> \"<labels>\"" >&2; exit 2; }
base=$1
case " $2 " in
  *" spec-approved "*) echo "approval: spec approved"; exit 0 ;;
  *" sync "*) echo "approval: Setout update, no spec needed"; exit 0 ;;
esac
code=$(git diff --name-only "$base"...HEAD -- . ':(exclude)docs/')
if [ -n "$code" ]; then
  echo "approval: code changes need an approved spec (label spec-approved):" >&2
  while IFS= read -r f; do echo "  $f"; done <<< "$code" >&2
  exit 1
fi
echo "approval: docs only, no label needed yet"
