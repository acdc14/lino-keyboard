#!/usr/bin/env bash
# In the app container, called by tools/release.sh: builds the unsigned release APK and its R8 mapping.
# Usage: build-apk.sh <output dir>. Runs without the keystore or its passwords (sign-apk.sh has them).
set -euo pipefail
OUT=${1:?output dir}
UNSIGNED=app/build/outputs/apk/release/app-release-unsigned.apk
MAPPING=app/build/outputs/mapping/release/mapping.txt

rm -f "$UNSIGNED" "$MAPPING"
./gradlew --no-daemon --console=plain :app:assembleRelease
for f in "$UNSIGNED" "$MAPPING"; do [ -s "$f" ] || { echo "release: missing build output $f" >&2; exit 1; }; done
cp "$UNSIGNED" "$OUT/unsigned.apk"
cp "$MAPPING" "$OUT/mapping.txt"
