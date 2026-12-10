#!/usr/bin/env bash
# Tests for tools/osv-scan.sh (host; needs Docker and network). Usage: tools/test/osv-scan-test.sh
set -uo pipefail
cd "$(dirname "$0")/../.."

failures=0
check() { # name, condition result (0 = pass)
  if [ "$2" -eq 0 ]; then echo "PASS $1"; else echo "FAIL $1"; failures=$((failures + 1)); fi
}

out=$(tools/osv-scan.sh 2>&1); code=$?
listed=0
for f in $(git ls-files '*gradle.lockfile' | grep -v '^tools/test/'); do grep -q "osv-scan: $f" <<<"$out" || listed=1; done
[ $code -eq 0 ] && [ $listed -eq 0 ]; check "clean lockfiles pass" $?
[ $code -eq 0 ] || echo "$out" | tail -30

out=$(tools/osv-scan.sh tools/test/osv/gradle.lockfile 2>&1); code=$?
[ $code -ne 0 ] && grep -q "GHSA-jfh8-c2jp-5v3q" <<<"$out"; check "known vulnerability fails" $?

out=$(tools/osv-scan.sh does/not/exist.lockfile 2>&1); code=$?
[ $code -ne 0 ] && grep -q "does/not/exist.lockfile" <<<"$out"; check "missing lockfile fails" $?

grep -Eq '^OSV_IMAGE=[^ ]+@sha256:[0-9a-f]{64}$' tools/osv-scan.sh; check "image pinned by digest" $?

[ $failures -eq 0 ] && echo "osv-scan tests OK" || { echo "$failures failed" >&2; exit 1; }
