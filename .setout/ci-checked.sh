#!/usr/bin/env bash
# CI (check and e2e workflows, push to main): was this push already checked on its PR?
# Yes when the pushed tree is the merged PR's head tree, the job passed on that head, and it
# passed on main's previous commit (so a broken main is never masked). Anything else, or a
# failed lookup, is no: the job runs. Prints skip=true or skip=false, for $GITHUB_OUTPUT.
#   .setout/ci-checked.sh <job name> <pushed commit> <main's previous commit>   (needs gh, GH_TOKEN, REPO)
set -uo pipefail
[ $# -eq 3 ] || { echo "usage: .setout/ci-checked.sh <job> <commit> <previous commit>" >&2; exit 2; }
job=$1 sha=$2 before=$3
# The job's last run on a commit that didn't skip itself (a label that isn't the job's
# still fires e2e, as a skipped run).
passed() {
  [ "$(gh api "repos/$REPO/commits/$1/check-runs?check_name=$job&filter=all&per_page=100" --jq \
    '[.check_runs[] | select(.app.slug == "github-actions" and .conclusion != "skipped")]
     | sort_by(.started_at) | last | .conclusion' 2>/dev/null)" = success ]
}
head=$(gh api "repos/$REPO/commits/$sha/pulls" \
  --jq "[.[] | select(.merge_commit_sha == \"$sha\")][0].head.sha // empty" 2>/dev/null)
if [ -n "$head" ] && passed "$head" && passed "$before" &&
  [ "$(gh api "repos/$REPO/commits/$head" --jq .commit.tree.sha 2>/dev/null)" = "$(git rev-parse "$sha^{tree}")" ]; then
  echo "$job: same tree as PR head $head, passed there on a passing main: skipping" >&2
  echo "skip=true"
else
  echo "$job: not checked as is on its PR: running" >&2
  echo "skip=false"
fi
