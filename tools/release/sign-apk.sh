#!/usr/bin/env bash
# In the app container, called by tools/release.sh: signs and checks the APK built by build-apk.sh.
# Usage: sign-apk.sh <output dir> <apk name>. The keystore is mounted read-only at $KEYSTORE;
# alias and passwords come from the environment and never appear in arguments or output.
set -euo pipefail
OUT=${1:?output dir} NAME=${2:?apk name}
KEYSTORE=/run/lino/release.keystore
: "${LINO_KEY_ALIAS:?}" "${LINO_STORE_PASSWORD:?}" "${LINO_KEY_PASSWORD:?}"
BUILD_TOOLS=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 | sort -V | tail -1)

"$BUILD_TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-key-alias "$LINO_KEY_ALIAS" \
  --ks-pass env:LINO_STORE_PASSWORD --key-pass env:LINO_KEY_PASSWORD \
  --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
  --out "$OUT/$NAME" "$OUT/unsigned.apk"
rm "$OUT/unsigned.apk"
tools/release/check-apk.sh "$OUT/$NAME" | tee "$OUT/checks.txt"
(cd "$OUT" && sha256sum "$NAME" > "$NAME.sha256")
