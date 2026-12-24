#!/usr/bin/env bash
# Captures the visual reference docs/design/guide.html to its PNGs (theme/R14) with the pinned Playwright image.
set -euo pipefail
cd "$(dirname "$0")/.."

HOST_UID=$(id -u)
HOST_GID=$(id -g)
export HOST_UID HOST_GID

docker compose run --rm -T playwright node tools/design/export.mjs

for part in foundations components screens; do
  f="docs/design/$part.png"
  [ -s "$f" ] || { echo "design-export: $f missing" >&2; exit 1; }
done
echo "design-export: docs/design updated"
