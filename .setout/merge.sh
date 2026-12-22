#!/usr/bin/env bash
# Auto-merge (process.md, Merge), only in projects that chose it at Init: merges a change's PR once
# nothing waits on the owner. Refuses unless the PR is open and ready, is a change (branch <NNN>-...,
# not the roadmap, a specs PR or a Setout update), has no needs-owner, has visual-ok when it has visual-review,
# every check passed and GitHub reports it mergeable. Merges only the commit it checked.
# A check counts by its last run that wasn't skipped, and check and approval must have run
# (they skip drafts). With the label e2e, or in a release change
# (capability release in its spec's title), the E2E must have run and passed, unless the project's is local.
#   .setout/merge.sh <PR number> <merge|squash|rebase>
set -euo pipefail
die() { echo "merge: $*" >&2; exit 1; }
[ $# -eq 2 ] || { echo "usage: .setout/merge.sh <PR number> <merge|squash|rebase>" >&2; exit 2; }
pr=$1 method=$2
case $method in merge|squash|rebase) ;; *) die "unknown method $method" ;; esac

info=$(gh pr view "$pr" --json state,isDraft,headRefName,headRefOid,baseRefName,mergeStateStatus,labels,statusCheckRollup --jq '
  "state=\(.state)", "draft=\(.isDraft)", "branch=\(.headRefName)", "head=\(.headRefOid)", "base=\(.baseRefName)",
  "mergeable=\(.mergeStateStatus)", "labels= \(.labels | map(.name) | join(" ")) ",
  "checks=\(.statusCheckRollup | length)",
  "passed= \([.statusCheckRollup[] | select(.workflowName == .name and .conclusion == "SUCCESS") | .name] | unique | join(" ")) ",
  "failed=\([.statusCheckRollup[] | select((.workflowName == "e2e" and .name == "e2e") | not)
    | {check: [.workflowName, .name // .context], at: .startedAt,
       result: (if .status and .status != "COMPLETED" then "PENDING" else .conclusion // .state end)}]
    | group_by(.check)
    | map(if any(.result == "PENDING") then "PENDING"
        else (map(select(.result != "SKIPPED")) | sort_by(.at) | last | .result) // "SKIPPED" end)
    | map(select(. != "SUCCESS" and . != "SKIPPED" and . != "NEUTRAL")) | length)"')
val() { sed -n "s/^$1=//p" <<< "$info"; }
labels=$(val labels)

[ "$(val state)" = OPEN ] || die "PR #$pr is not open"
[ "$(val draft)" = false ] || die "PR #$pr is a draft"
branch=$(val branch)
[[ $branch =~ ^(0[0-9]{2}|[1-9][0-9]{2,})- ]] && [[ $branch != 000-* ]] \
  || die "$branch is not a change's branch: the roadmap, specs PRs and Setout updates are merged by the owner"
[[ $labels != *" needs-owner "* ]] || die "PR #$pr waits on the owner (needs-owner)"
[[ $labels != *" visual-review "* || $labels == *" visual-ok "* ]] \
  || die "PR #$pr needs the owner's visual-ok after checking the captures"
[ "$(val checks)" -gt 0 ] && [ "$(val failed)" -eq 0 ] || die "PR #$pr has checks not passed (or none)"
for c in check approval; do
  [[ $(val passed) == *" $c "* ]] || die "$c hasn't run on PR #$pr since it was marked ready: wait for it"
done

spec_title() { # <ref>: first line of the change's spec there, archived or not
  local folder text
  for folder in archive/ ""; do
    text=$(gh api -H "Accept: application/vnd.github.raw+json" \
      "repos/{owner}/{repo}/contents/docs/changes/$folder$branch.md?ref=$1" 2>/dev/null) || continue
    head -n 1 <<< "$text"
    return
  done
  return 1
}
needs_e2e=""
[[ $labels != *" e2e "* ]] || needs_e2e="has the label e2e"
if [ -z "$needs_e2e" ] && [ -f "$(dirname "$0")/../tools/e2e.sh" ]; then
  title=$(spec_title "$(val head)") || die "can't read the spec of PR #$pr (docs/changes/$branch.md, or in archive/)"
  # Already archived on the base: the release is merged, this PR only adds its results.
  if [[ $title == *" · release · "* ]] && ! gh api "repos/{owner}/{repo}/contents/docs/changes/archive/$branch.md?ref=$(val base)" >/dev/null 2>&1; then
    needs_e2e="is a release"
  fi
fi
# From the commit: the PR's own list leaves out an E2E started by hand (Run workflow).
e2e=$(gh api "repos/{owner}/{repo}/commits/$(val head)/check-runs?check_name=e2e&filter=all&per_page=100" --jq '
  [.check_runs[] | select(.app.slug == "github-actions" and .conclusion != "skipped")]
  | if any(.status != "completed") then "pending" else max_by(.id).conclusion // "none" end') \
  || die "can't read the E2E runs of PR #$pr"
case $e2e in
  success) ;;
  none)
    if [ -n "$needs_e2e" ]; then
      mode=$(gh api "repos/{owner}/{repo}/actions/variables/SETOUT_E2E" --jq .value 2>/dev/null || true)
      [ "$mode" = local ] || die "PR #$pr $needs_e2e but its E2E didn't run: add the label e2e, or start it (gh workflow run setout-e2e.yml --ref $branch)"
    fi ;;
  *) die "the last E2E of PR #$pr didn't pass ($e2e)" ;;
esac
# UNSTABLE: mergeable, with some run not passed. The checks above already decided on those.
case $(val mergeable) in CLEAN|HAS_HOOKS|UNSTABLE) ;; *) die "PR #$pr is not mergeable ($(val mergeable))" ;; esac

gh pr merge "$pr" "--$method" --match-head-commit "$(val head)" --delete-branch
echo "merge: PR #$pr merged ($method)"
