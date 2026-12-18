#!/usr/bin/env bash
# Auto-merge (process.md, Merge), only in projects that chose it at Init: merges a change's PR once
# nothing waits on the owner. Refuses unless the PR is open and ready, is a change (branch <NNN>-...,
# not the roadmap or a Setout update), has no needs-owner, has visual-ok when it has visual-review,
# every check passed and GitHub reports it mergeable. Merges only the commit it checked.
#   .setout/merge.sh <PR number> <merge|squash|rebase>
set -euo pipefail
die() { echo "merge: $*" >&2; exit 1; }
[ $# -eq 2 ] || { echo "usage: .setout/merge.sh <PR number> <merge|squash|rebase>" >&2; exit 2; }
pr=$1 method=$2
case $method in merge|squash|rebase) ;; *) die "unknown method $method" ;; esac

info=$(gh pr view "$pr" --json state,isDraft,headRefName,headRefOid,mergeStateStatus,labels,statusCheckRollup --jq '
  "state=\(.state)", "draft=\(.isDraft)", "branch=\(.headRefName)", "head=\(.headRefOid)",
  "mergeable=\(.mergeStateStatus)", "labels= \(.labels | map(.name) | join(" ")) ",
  "checks=\(.statusCheckRollup | length)",
  "failed=\([.statusCheckRollup[] | (.conclusion // .state) | select(. != "SUCCESS" and . != "SKIPPED" and . != "NEUTRAL")] | length)"')
val() { sed -n "s/^$1=//p" <<< "$info"; }
labels=$(val labels)

[ "$(val state)" = OPEN ] || die "PR #$pr is not open"
[ "$(val draft)" = false ] || die "PR #$pr is a draft"
branch=$(val branch)
[[ $branch =~ ^(0[0-9]{2}|[1-9][0-9]{2,})- ]] && [[ $branch != 000-* ]] \
  || die "$branch is not a change's branch: the roadmap and Setout updates are merged by the owner"
[[ $labels != *" needs-owner "* ]] || die "PR #$pr waits on the owner (needs-owner)"
[[ $labels != *" visual-review "* || $labels == *" visual-ok "* ]] \
  || die "PR #$pr needs the owner's visual-ok after checking the captures"
[ "$(val checks)" -gt 0 ] && [ "$(val failed)" -eq 0 ] || die "PR #$pr has checks not passed (or none)"
case $(val mergeable) in CLEAN|HAS_HOOKS) ;; *) die "PR #$pr is not mergeable ($(val mergeable))" ;; esac

gh pr merge "$pr" "--$method" --match-head-commit "$(val head)" --delete-branch
echo "merge: PR #$pr merged ($method)"
