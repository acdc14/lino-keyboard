#!/usr/bin/env bash
# Keeps this project's copy of the Setout method in step with a release.
#   verify              managed files match .setout/setout.lock (run by .setout/run-check.sh)
#   apply <release>     switch to an unpacked release folder or its .tar.gz (an older one rolls back)
#   updates on|off      turn the release notice on or off
#   check [--now]       release notice: with updates on and 14+ days since the last check,
#                       report a newer release on GitHub (needs gh); otherwise silent.
#                       --now checks at once, with updates on or off (Maintenance review).
#                       The last check is kept per clone, untracked, in .git/setout-checked.
# Needs git and sha256sum or shasum. Seed files are never touched; apply prints their upstream changes.
set -euo pipefail

cd "$(dirname "$0")/.."
lock=.setout/setout.lock

die() { echo "setout: $*" >&2; exit 1; }

field() { # <lock> <name>: value of a "<name> <value>" line, empty if absent
  sed -n "s/^$2 //p" "$1" | head -n 1
}

sha256() { # <file>: its SHA-256 (sha256sum on Linux, shasum on macOS)
  if command -v sha256sum >/dev/null; then sha256sum -- "$1"; else shasum -a 256 -- "$1"; fi | cut -d' ' -f1
}

checked_file() { # where the last check is kept; empty before git init
  [ -e .git ] && git rev-parse --git-path setout-checked
}

files() { # <lock>: "<sha256> <path>" per managed file
  sed -n 's/^file //p' "$1"
}

set_field() { # <name> <value>, in the project lock (temp + rename)
  local tmp="$lock.tmp"
  if grep -q "^$1 " "$lock"; then
    sed "s/^$1 .*/$1 $2/" "$lock" > "$tmp"
  else
    { cat "$lock"; echo "$1 $2"; } > "$tmp"
  fi
  mv "$tmp" "$lock"
}

hashes_match() { # <lock> <root>
  local bad=0 sum path
  while read -r sum path; do
    if [ ! -f "$2/$path" ]; then
      echo "missing managed file: $path" >&2; bad=1
    elif [ "$(sha256 "$2/$path")" != "$sum" ]; then
      echo "managed file edited: $path (changes go upstream to Setout; see .setout/README.md)" >&2; bad=1
    fi
  done < <(files "$1")
  return "$bad"
}

remove_managed() { # <path>: delete it and any folders it leaves empty
  rm -f -- "$1"
  local dir
  dir=$(dirname "$1")
  while [ "$dir" != . ] && rmdir -- "$dir" 2>/dev/null; do dir=$(dirname "$dir"); done
  echo "removed $1"
}

verify() {
  [ -f "$lock" ] || die "no $lock"
  local bad=0 _sum path
  hashes_match "$lock" . || bad=1
  while read -r _sum path; do
    git ls-files --error-unmatch -- "$path" >/dev/null 2>&1 \
      || { echo "managed file not tracked by git (check .gitignore): $path" >&2; bad=1; }
  done < <(files "$lock")
  [ "$bad" -eq 0 ] || die "managed files differ from $lock"
  echo "setout: managed files OK ($(field "$lock" version))"
}

apply() {
  [ $# -eq 1 ] || die "usage: apply <release folder or .tar.gz>"
  [ -f "$lock" ] || die "no $lock"
  local rel=$1
  [ "$(git branch --show-current)" != main ] || die "run apply on a branch (sync-vX.Y.Z), not on main"
  work=$(mktemp -d) # global: the EXIT trap runs after this function returns
  trap 'rm -rf "${work:-}"' EXIT
  if [ -f "$rel" ]; then
    case $rel in
      *.tar.gz|*.tgz) tar -xzf "$rel" -C "$work/" ;;
      *) die "unpack $rel first: apply takes a folder or a .tar.gz" ;;
    esac
    rel=$(find "$work" -mindepth 1 -maxdepth 1 -type d | head -n 1)
  fi
  local new="$rel/.setout/setout.lock"
  [ -f "$new" ] || die "$rel is not a Setout release (no .setout/setout.lock)"
  hashes_match "$new" "$rel" || die "$rel doesn't match its own lock; get the release again"

  local old_version new_version
  old_version=$(field "$lock" version)
  new_version=$(field "$new" version)

  # Refuse to overwrite files the project owns.
  local want="$work/want" old_paths="$work/old" new_paths="$work/new" sum path clash=""
  files "$new" > "$want"
  files "$lock" | cut -d' ' -f2- > "$old_paths"
  cut -d' ' -f2- "$want" > "$new_paths"
  while read -r path; do
    if [ -e "$path" ] && ! grep -qxF -- "$path" "$old_paths"; then clash="$clash $path"; fi
  done < "$new_paths"
  [ -z "$clash" ] || die "project files in the way of managed files (rename or move them first):$clash"

  # For the sync PR: release notes and upstream changes to seed files.
  echo "== $old_version -> $new_version"
  local sign=+ title=CHANGELOG
  if [ "$(printf '%s\n%s\n' "$old_version" "$new_version" | sort -V | tail -n 1)" = "$old_version" ]; then
    sign=- title="CHANGELOG (rolled back)"
  fi
  echo "== $title"
  git --no-pager diff --no-index --no-color -U0 -- .setout/CHANGELOG.md "$rel/.setout/CHANGELOG.md" \
    | sed -n -e '/^--- /d' -e '/^+++ /d' -e "s/^$sign//p" || true
  echo "== Seed suggestions (project-owned files; adopt by hand where they fit)"
  git --no-pager diff --no-index --no-color -- .setout/templates "$rel/.setout/templates" || true

  while read -r path; do
    grep -qxF -- "$path" "$new_paths" && continue
    if [ -e "$rel/$path" ]; then echo "now project-owned (seed), kept: $path"; else remove_managed "$path"; fi
  done < "$old_paths"
  while read -r sum path; do
    mkdir -p "$(dirname "$path")"
    rm -f -- "$path"
    cp -- "$rel/$path" "$path"
    case $path in .setout/templates/*) ;; .setout/hooks/*|*.sh) chmod +x "$path" ;; esac
  done < "$want"

  {
    echo "# Setout managed files and their hashes. Written by .setout/sync.sh; never edit by hand."
    echo "version $new_version"
    echo "source $(field "$new" source)"
    echo "updates $(field "$lock" updates)"
    sed 's/^/file /' "$want"
  } > "$lock.tmp"
  mv "$lock.tmp" "$lock"
  echo "setout: applied $new_version ($(wc -l < "$want") managed files)"
}

updates() {
  case ${1:-} in
    on) set_field updates on; f=$(checked_file) && date +%s > "$f" ;;
    off) set_field updates off ;;
    *) die "usage: updates on|off" ;;
  esac
  echo "setout: release notice $1"
}

check() {
  [ "$(field "$lock" updates)" = on ] || [ "${1:-}" = --now ] || return 0
  local file last source current latest
  file=$(checked_file) || return 0
  last=$(cat "$file" 2>/dev/null || true)
  if [ "${1:-}" != --now ] && [[ $last =~ ^[0-9]+$ ]]; then
    [ $(( ($(date +%s) - last) / 86400 )) -ge 14 ] || return 0
  fi
  source=$(field "$lock" source)
  current=$(field "$lock" version)
  command -v gh >/dev/null || { echo "setout: release notice skipped (no gh)"; return 0; }
  latest=$(gh api "repos/$source/releases/latest" --jq .tag_name 2>/dev/null) \
    || { echo "setout: release notice skipped (can't reach $source)"; return 0; }
  date +%s > "$file"
  if [ "$(printf '%s\n%s\n' "$current" "$latest" | sort -V | tail -n 1)" != "$current" ]; then
    echo "setout: $latest available (project has $current): get it from https://github.com/$source/releases, unpack it and run .setout/sync.sh apply <folder>"
  fi
}

cmd=${1:-}
[ $# -gt 0 ] && shift
case $cmd in
  verify) verify ;;
  apply) apply "$@" ;;
  updates) updates "$@" ;;
  check) check "$@" ;;
  *) sed -n '2,9s/^# \{0,1\}//p' "$0"; exit 2 ;;
esac
