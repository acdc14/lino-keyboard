#!/usr/bin/env bash
# Where every change stands. docs/roadmap.md has a row per change not done yet; a change is done when
# its spec is in docs/changes/archive/.
#   status.sh           what is active, ready to build and waiting
#   status.sh <NNN>     one change: status, title and spec file
#   status.sh check     the roadmap and the specs agree (run by .setout/run-check.sh)
#   status.sh migrate   once, updating from a Setout before v0.5.0: deletes the rows of done changes
#                       whose spec is archived, and the sections that only list a version's changes
set -euo pipefail
cd "$(dirname "$0")/.."
roadmap=docs/roadmap.md

die() { echo "status: $*" >&2; exit 1; }

rows() { # "NNN|title|depends on|status" per row, in the table's order
  [ -f "$roadmap" ] || return 0
  awk -F'|' '
    !/^\|/ { next }
    { for (i = 2; i <= 6; i++) gsub(/^[ \t]+|[ \t\r]+$/, "", $i) }
    $2 ~ /^[0-9][0-9][0-9]+$/ { print $2 "|" $3 "|" $4 "|" $6 }' "$roadmap"
}

spec() { # <folder> <NNN>: its spec files there
  local f
  for f in "$1/$2"-*.md; do [ ! -e "$f" ] || echo "$f"; done
}

archived() { [ -n "$(spec docs/changes/archive "$1")" ]; }

pending() { # <depends on>: the changes in it that aren't done. In a range (001–014), unused numbers don't count
  local part from to last n out="" range='^([0-9]+)(-([0-9]+))?$'
  while IFS= read -r part; do
    [[ $part =~ $range ]] || continue
    last=${BASH_REMATCH[3]}
    from=$((10#${BASH_REMATCH[1]})) to=$((10#${last:-${BASH_REMATCH[1]}}))
    while [ "$from" -le "$to" ]; do
      n=$(printf '%03d' "$from") from=$((from + 1))
      archived "$n" && continue
      [ -z "$last" ] || grep -q "^$n|" <<< "$all" || continue
      out="$out $n"
    done
  done < <(sed 's/–/-/g; s/ *- */-/g; s/[, ][, ]*/\n/g' <<< "$1")
  echo "${out# }"
}

summary() {
  local n title deps status left ready="" active="" waiting=""
  while IFS='|' read -r n title deps status; do
    [ -n "$n" ] || continue
    left=$(pending "$deps")
    case $status in
      approved)
        if [ -z "$left" ]; then ready+="  $n $title"$'\n'; else waiting+="  $n $title · approved, after $left"$'\n'; fi ;;
      building|verify|review) active+="  $n $title · $status"$'\n' ;;
      *) waiting+="  $n $title · $status"$'\n' ;;
    esac
  done <<< "$all"
  printf 'In progress:\n%s' "${active:-  none$'\n'}"
  printf 'Ready to build, in order:\n%s' "${ready:-  none$'\n'}"
  printf 'Waiting:\n%s' "${waiting:-  none$'\n'}"
  echo "Done: $(find docs/changes/archive -name '[0-9]*.md' 2>/dev/null | wc -l)"
}

one() {
  local n row
  n=$(printf '%03d' "$((10#$1))")
  if archived "$n"; then
    echo "$n done · $(spec docs/changes/archive "$n")"
  else
    row=$(grep -m 1 "^$n|" <<< "$all") || die "no change $n here (another PR may have it)"
    echo "$n ${row##*|} · $(cut -d'|' -f2 <<< "$row") · $(spec docs/changes "$n")"
  fi
}

check() {
  local bad=0 n title deps status f seen=" "
  err() { echo "status: $*" >&2; bad=1; }
  while IFS='|' read -r n title deps status; do
    [ -n "$n" ] || continue
    [[ $seen != *" $n "* ]] || err "$n has more than one row in $roadmap"
    seen="$seen$n "
    if archived "$n"; then
      err "$n is archived (done) but still has a row in $roadmap: delete the row"
    elif [ "$status" = "done" ]; then
      err "$n is done in $roadmap but its spec isn't in docs/changes/archive/: close the change"
    elif [ -z "$(spec docs/changes "$n")" ]; then
      err "$n has a row in $roadmap but no spec in docs/changes/"
    fi
    [[ $status =~ ^(draft|needs-approval|approved|building|verify|review|done|blocked:\ .+)$ ]] \
      || err "$n has an unknown status in $roadmap: \"$status\""
  done <<< "$all"
  for f in docs/changes/[0-9]*-*.md; do
    [ -e "$f" ] || continue
    n=${f##*/} n=${n%%-*}
    [[ $seen == *" $n "* ]] || err "$f has no row in $roadmap"
  done
  while IFS= read -r n; do
    [ -z "$n" ] || err "number $n is used by more than one spec"
  done < <(find docs/changes -name '[0-9]*-*.md' 2>/dev/null | sed 's|.*/||; s|-.*||' | sort | uniq -d)
  [ "$bad" -eq 0 ] || die "the roadmap and the specs don't agree"
  echo "status: roadmap and specs OK"
}

migrate() {
  [ -f "$roadmap" ] || die "no $roadmap"
  local n title deps status gone=" " left=0 tmp="$roadmap.tmp"
  while IFS='|' read -r n title deps status; do
    [ "$status" = "done" ] || continue
    if archived "$n"; then
      gone="$gone$n "
    else
      echo "status: $n is done but its spec isn't in docs/changes/archive/: row kept" >&2; left=1
    fi
  done <<< "$all"
  awk -F'|' -v gone="$gone" '
    function flush() { if (held != "" && !(list && only)) printf "%s", held; held = ""; list = 0; only = 1 }
    /^## / || /^<!--/ { flush() }
    /^## v[0-9]/ { held = $0 "\n"; next }
    held != "" {
      held = held $0 "\n"
      if ($0 ~ /[0-9]/ && $0 !~ /[^0-9,–. \t\r-]/) list = 1
      else if ($0 !~ /^[ \t\r]*$/) only = 0
      next
    }
    { n = $2; gsub(/[ \t]/, "", n); if (/^\|/ && n != "" && index(gone, " " n " ")) next; print }
    END { flush() }' "$roadmap" > "$tmp"
  mv "$tmp" "$roadmap"
  echo "status: $(wc -w <<< "$gone") rows of done changes deleted from $roadmap"
  [ "$left" -eq 0 ] || die "archive the specs of the rows kept, then run migrate again"
}

all=$(rows)
case ${1:-} in
  "") summary ;;
  check) check ;;
  migrate) migrate ;;
  *) [[ $# -eq 1 && $1 =~ ^[0-9]+$ ]] || { echo "usage: .setout/status.sh [<NNN>|check|migrate]" >&2; exit 2; }
    one "$1" ;;
esac
