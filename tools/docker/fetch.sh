#!/usr/bin/env bash
# Usage: fetch <url> <sha256>. Downloads to /tmp/dl and fails if the checksum doesn't match.
set -euo pipefail
curl -fsSL --retry 3 -o /tmp/dl "$1"
echo "$2  /tmp/dl" | sha256sum -c --quiet - || { echo "checksum mismatch: $1" >&2; exit 1; }
