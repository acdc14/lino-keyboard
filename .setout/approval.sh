#!/usr/bin/env bash
# CI (approval workflow): a PR that changes anything outside docs/ needs an approved spec
# (process.md, Approvals): the spec-approved label on the PR, or its change (branch <NNN>-...)
# approved in docs/roadmap.md on the base branch, as Init's roadmap PR and specs PRs leave theirs,
# or done there (its spec archived, with no row).
# Setout update PRs (label sync) have no spec.
# First, whatever the labels: a change number already used by another change (a change file on
# the base with another name, or another open PR's branch) fails, so numbers stay unique.
#   .setout/approval.sh <base commit> "<PR labels, space-separated>" <PR branch> ["<other open PR branches>"]
set -euo pipefail
[ $# -eq 3 ] || [ $# -eq 4 ] || { echo "usage: .setout/approval.sh <base commit> \"<labels>\" <branch> [\"<other branches>\"]" >&2; exit 2; }
base=$1 branch=$3 others=${4:-}
change='^(0[0-9]{2}|[1-9][0-9]{2,})-' # <NNN>-: 3 digits with leading zeros, 4 or more from 1000
if [[ $branch =~ $change ]]; then
  nnn=${BASH_REMATCH[1]} used=""
  while IFS= read -r f; do
    name=${f##*/}
    [ "${name%.md}" = "$branch" ] || used="$used $f"
  done < <(git ls-tree --name-only "$base" docs/changes/ docs/changes/archive/ 2>/dev/null | grep -E "/$nnn-[^/]*\.md$" || true)
  for o in $others; do
    if [[ $o == "$nnn"-* && $o != "$branch" ]]; then used="$used branch:$o"; fi
  done
  if [ -n "$used" ]; then
    echo "approval: change number $nnn is already used by:$used" >&2
    echo "  renumber this change to the next free NNN (branch = change file name)" >&2
    exit 1
  fi
fi
case " $2 " in
  *" spec-approved "*) echo "approval: spec approved"; exit 0 ;;
  *" sync "*) echo "approval: Setout update, no spec needed"; exit 0 ;;
esac
status=""
if [[ $branch =~ $change ]]; then
  nnn=${BASH_REMATCH[1]}
  status=$(git show "$base:docs/roadmap.md" 2>/dev/null | awk -F'|' -v n="$nnn" '
    { gsub(/^ +| +$/, "", $2); gsub(/^ +| +$/, "", $6) } $2 == n { print $6; exit }') || true
  if [ -z "$status" ] && git cat-file -e "$base:docs/changes/archive/$branch.md" 2>/dev/null; then status="done"; fi
  case $status in
    approved|building|verify|review|done) echo "approval: spec already approved ($nnn: $status)"; exit 0 ;;
  esac
fi
code=$(git diff --name-only "$base"...HEAD -- . ':(exclude)docs/')
if [ -n "$code" ]; then
  echo "approval: code changes need an approved spec (label spec-approved, or the change approved in docs/roadmap.md${status:+; it is \"$status\"}):" >&2
  while IFS= read -r f; do echo "  $f"; done <<< "$code" >&2
  exit 1
fi
echo "approval: docs only, no label needed yet"
