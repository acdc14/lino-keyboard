#!/usr/bin/env bash
# In the app container: checks an APK is fit to ship (release/R2, R3). Usage: check-apk.sh <apk>
# Reports every failed check by name; prints size, APK SHA-256 and certificate SHA-256.
set -euo pipefail
APK=${1:?usage: check-apk.sh <apk>}
[ -f "$APK" ] || { echo "check-apk: no such file: $APK" >&2; exit 1; }
BUILD_TOOLS=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 | sort -V | tail -1)
MAX_BYTES=10000000
MIN_RSA_BITS=2048

failures=0
fail() { echo "check-apk: FAIL $*" >&2; failures=$((failures + 1)); }

badging=$("$BUILD_TOOLS/aapt2" dump badging "$APK")
manifest=$("$BUILD_TOOLS/aapt2" dump xmltree --file AndroidManifest.xml "$APK")
# What the manifest requests and exports, in the form of allowed-manifest.txt. Attributes are found by resource id.
# Before Android 12 an intent filter alone exports its component.
declared=$(awk '
  function flush() {
    if (tag ~ /^uses-permission/) print "permission " name
    else if (tag == "provider" && exported == "yes") print "exported " name guard("read=", reads) guard("write=", writes)
    else if (tag != "" && exported == "yes") print "exported " name guard("", all)
    tag = name = all = reads = writes = exported = ""
  }
  function guard(label, own) { own = own == "" ? all : own; return own == "" ? "" : " " label own }
  function value(line) { sub(/^[^=]*=/, "", line); sub(/ \(Raw: .*/, "", line); gsub(/"/, "", line); return line }
  $1 == "E:" {
    element = $2
    if (element ~ /^(uses-permission.*|activity|activity-alias|service|receiver|provider)$/) { flush(); tag = element }
    if (element == "intent-filter" && tag != "" && exported == "") exported = "yes"
  }
  element != tag { next }
  /\(0x01010003\)=/ { name = value($0) }
  /\(0x01010006\)=/ { all = value($0) }
  /\(0x01010007\)=/ { reads = value($0) }
  /\(0x01010008\)=/ { writes = value($0) }
  /\(0x01010010\)=/ { exported = value($0) == "false" ? "no" : "yes" }
  END { flush() }' <<<"$manifest" | sort -u)
allowed=$(grep -v '^#' "$(dirname "$0")/allowed-manifest.txt" | sort -u)
extra=$(comm -23 <(echo "$declared") <(echo "$allowed"))
missing=$(comm -13 <(echo "$declared") <(echo "$allowed"))
[ -z "$extra" ] || while read -r entry; do fail "manifest: not allowed: $entry"; done <<<"$extra"
[ -z "$missing" ] || while read -r entry; do fail "manifest: missing: $entry"; done <<<"$missing"
! grep -q "^application-debuggable" <<<"$badging" || fail "debuggable: the APK is debuggable"
for tool in TestHostActivity ThemeGalleryActivity; do
  ! grep -q "$tool" <<<"$manifest" || fail "debug tooling: contains $tool"
done

size=$(stat -c %s "$APK")
((size < MAX_BYTES)) || fail "size: $size bytes, limit $MAX_BYTES"

cert=""
# minSdk 29 only needs v3; asking from 24 also verifies v2.
if signature=$("$BUILD_TOOLS/apksigner" verify --verbose --print-certs --min-sdk-version 24 "$APK" 2>&1); then
  for scheme in v2 v3; do
    grep -q "^Verified using $scheme scheme .*: true" <<<"$signature" || fail "signature: no $scheme signature"
  done
  bits=$(sed -n 's/^.*key size (bits): //p' <<<"$signature" | head -1)
  ((${bits:-0} >= MIN_RSA_BITS)) || fail "signature: ${bits:-unknown}-bit key, at least $MIN_RSA_BITS needed"
  ! grep -q "CN=Android Debug" <<<"$signature" || fail "signature: signed with the debug key"
  cert=$(sed -n 's/^.*certificate SHA-256 digest: //p' <<<"$signature" | head -1)
  [ -n "$cert" ] || fail "signature: no certificate SHA-256 in apksigner's output"
else
  fail "signature: apksigner verify failed: $(head -3 <<<"$signature")"
fi

((failures == 0)) || exit 1
echo "apk_bytes=$size"
echo "apk_sha256=$(sha256sum "$APK" | cut -d' ' -f1)"
echo "cert_sha256=$cert"
