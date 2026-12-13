#!/usr/bin/env bash
# Exports the Play Store icon and feature graphic from brand/src (021) with the pinned Playwright image.
set -euo pipefail
cd "$(dirname "$0")/.."

HOST_UID=$(id -u)
HOST_GID=$(id -g)
export HOST_UID HOST_GID

mkdir -p brand/store
docker compose run --rm -T playwright node tools/brand/export.mjs

for f in brand/store/icon-512.png brand/store/feature-graphic.png; do
  [ -s "$f" ] || { echo "brand-export: $f missing" >&2; exit 1; }
done
echo "brand-export: brand/store updated"
