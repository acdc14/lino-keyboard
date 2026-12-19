#!/bin/sh
# Runs the project's own git hook, if it has one, after Setout's: git takes a single hooks folder
# (core.hooksPath), and Setout's is it. The project's folder is the hooks line of setout.lock
# (.setout/sync.sh hooks <folder>); without one, nothing runs.
#   .setout/project-hook.sh <hook> [<git's arguments>]   (stdin: git's)
hook=$1
shift
dir=$(sed -n 's/^hooks //p' .setout/setout.lock 2>/dev/null | head -n 1)
[ -n "$dir" ] || exit 0
[ "$dir" != .git/hooks ] || dir=$(git rev-parse --git-common-dir)/hooks # also right in a worktree
[ -x "$dir/$hook" ] || exit 0 # as git does
case $dir in /*) ;; *) dir=./$dir ;; esac
exec "$dir/$hook" "$@"
