#!/usr/bin/env bash
# Scans the Gradle lockfiles for known vulnerabilities with the official osv-scanner image
# (pinned by digest; needs network for its database). Host only, not part of the check.
# Usage: tools/osv-scan.sh [lockfile ...]   (default: every tracked gradle.lockfile outside tools/test/)
set -euo pipefail
cd "$(dirname "$0")/.."

OSV_IMAGE=ghcr.io/google/osv-scanner:v2.7.1@sha256:a70ffffc2bfd33482953e5d6b64c6fcdb30239717a07b0f0d3ab2859ce3e4cde

if [ $# -gt 0 ]; then
  lockfiles=("$@")
else
  mapfile -t lockfiles < <(git ls-files '*gradle.lockfile' | grep -v '^tools/test/')
fi
[ ${#lockfiles[@]} -gt 0 ] || { echo "osv-scan: no lockfiles found" >&2; exit 1; }

args=()
for f in "${lockfiles[@]}"; do
  [ -f "$f" ] || { echo "osv-scan: lockfile not found: $f" >&2; exit 1; }
  echo "osv-scan: $f"
  args+=(--lockfile "gradle.lockfile:/src/$f")
done

docker run --rm --user "$(id -u):$(id -g)" -e HOME=/tmp -v "$PWD:/src:ro" "$OSV_IMAGE" scan "${args[@]}"
