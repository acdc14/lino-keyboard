#!/usr/bin/env bash
# Builds the signed release APK and, with --publish, tags HEAD and creates the GitHub release
# (release/R2-R5). Host; build and checks run in the app container.
# Usage: tools/release.sh <tag> [--publish]   e.g. tools/release.sh v0.1.0
# Output: build/release/<tag>/ (APK, .sha256, R8 mapping, notes).
set -euo pipefail
cd "$(dirname "$0")/.."

die() { echo "release: $*" >&2; exit 1; }

TAG=${1:-}
PUBLISH=0
case "${2:-}" in
  "") ;;
  --publish) PUBLISH=1 ;;
  *) die "unknown option: $2" ;;
esac
[ $# -ge 1 ] && [ $# -le 2 ] || die "usage: tools/release.sh <tag> [--publish]"

# Version (R4)
[[ "$TAG" =~ ^v(0|[1-9][0-9]*)\.(0|[1-9][0-9]?)\.(0|[1-9][0-9]?)$ ]] || die "malformed tag \"$TAG\": expected vMAJOR.MINOR.PATCH, MINOR and PATCH at most 99"
MAJOR=${BASH_REMATCH[1]}
VERSION=$(sed -n 's/^version=//p' version.properties)
[ "$TAG" = "v$VERSION" ] || die "tag $TAG doesn't match version.properties (version=$VERSION)"
[ -z "$(git status --porcelain)" ] || die "the working tree isn't clean: commit or stash first"
if [ $PUBLISH = 1 ]; then
  git fetch --quiet --tags origin main
  [ "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)" ] || die "HEAD isn't origin/main: publish only from an up-to-date main"
fi
HIGHEST=$(git tag -l 'v*' | sort -V | tail -1)
# An earlier --publish that tagged this commit but didn't create the release can be run again.
RESUME=0
if [ $PUBLISH = 1 ] && [ "$HIGHEST" = "$TAG" ] && [ "$(git rev-parse "$TAG^{commit}")" = "$(git rev-parse HEAD)" ]; then
  ! gh release view "$TAG" >/dev/null 2>&1 || die "$TAG is already published"
  RESUME=1
fi
[ $RESUME = 1 ] || [ -z "$HIGHEST" ] || { [ "$HIGHEST" != "$TAG" ] && [ "$(printf '%s\n' "$HIGHEST" "$TAG" | sort -V | tail -1)" = "$TAG" ]; } ||
  die "version must increase: $TAG isn't greater than the highest tag $HIGHEST"

NOTES=docs/release-notes/$TAG.md
[ -s "$NOTES" ] || die "missing release notes: $NOTES"

# Signing (R3). .env only says where the signing file is: Compose loads .env too, and can print values with
# "$" or quotes. Both are read as plain KEY=value lines, not executed.
outside_repo() { [[ "$(realpath "$1")" != "$(pwd -P)"/* ]]; }
[ -f .env ] || die "missing .env with LINO_SIGNING_FILE (see .env.example)"
! grep -q '^[^#]*LINO_\(STORE\|KEY\)_PASSWORD' .env || die "passwords in .env: move them to the signing file (see .env.example)"
SIGNING_FILE=$(sed -n 's/^LINO_SIGNING_FILE=//p' .env | tail -1)
[ -n "$SIGNING_FILE" ] || die "missing LINO_SIGNING_FILE in .env (see .env.example)"
[ -f "$SIGNING_FILE" ] || die "LINO_SIGNING_FILE doesn't point to a file: $SIGNING_FILE"
outside_repo "$SIGNING_FILE" || die "LINO_SIGNING_FILE is inside the repo: keep the signing file outside"
for name in LINO_KEYSTORE LINO_KEY_ALIAS LINO_STORE_PASSWORD LINO_KEY_PASSWORD; do
  value=$(sed -n "s/^$name=//p" "$SIGNING_FILE" | tail -1)
  [ -n "$value" ] || die "missing signing variable $name in $SIGNING_FILE (see .env.example)"
  export "$name=$value"
done
[ -f "$LINO_KEYSTORE" ] || die "LINO_KEYSTORE doesn't point to a file: $LINO_KEYSTORE"
outside_repo "$LINO_KEYSTORE" || die "LINO_KEYSTORE is inside the repo: keep the keystore outside"

# The release certificate, also in the README: an APK signed with another key doesn't install over the previous one.
PINNED_CERT=$(cat tools/release/certificate.sha256 2>/dev/null || true)
[[ "$PINNED_CERT" =~ ^[0-9a-f]{64}$ ]] || die "tools/release/certificate.sha256 must hold the certificate's SHA-256: 64 lowercase hex digits"

OUT=build/release/$TAG
APK=lino-keyboard-$TAG.apk
BUILD_TIMEOUT=30m
SIGN_TIMEOUT=5m
rm -rf "$OUT"
mkdir -p "$OUT"
# Two containers: Gradle and the dependencies it runs never see the keystore or the passwords.
(
  unset LINO_KEYSTORE LINO_KEY_ALIAS LINO_STORE_PASSWORD LINO_KEY_PASSWORD
  timeout "$BUILD_TIMEOUT" docker compose run --build --rm -T app tools/release/build-apk.sh "$OUT"
)
# The next container runs repo scripts with the key: the build must not have touched them.
[ -z "$(git status --porcelain)" ] || die "the build changed files in the repo: not signing"
timeout "$SIGN_TIMEOUT" docker compose run --rm -T \
  -v "$LINO_KEYSTORE:/run/lino/release.keystore:ro" \
  -e LINO_KEY_ALIAS -e LINO_STORE_PASSWORD -e LINO_KEY_PASSWORD \
  app tools/release/sign-apk.sh "$OUT" "$APK"
unset LINO_STORE_PASSWORD LINO_KEY_PASSWORD # git, its hooks and gh don't need them
for f in "$APK" "$APK.sha256" mapping.txt checks.txt; do [ -s "$OUT/$f" ] || die "missing output $OUT/$f"; done

value_of() { sed -n "s/^$1=//p" "$OUT/checks.txt"; }
[ "$(value_of cert_sha256)" = "$PINNED_CERT" ] ||
  die "the APK is signed with another certificate: $(value_of cert_sha256), expected $PINNED_CERT"
sed -e "s/{{APK_SHA256}}/$(value_of apk_sha256)/" -e "s/{{CERT_SHA256}}/$(value_of cert_sha256)/" "$NOTES" > "$OUT/notes.md"
echo "release: $OUT/$APK ready"
[ $PUBLISH = 1 ] || exit 0

# Distribution (R5): 0.x versions are betas.
FLAGS=(--title "$TAG" --notes-file "$OUT/notes.md" --verify-tag)
[ "$MAJOR" != 0 ] || FLAGS+=(--prerelease)
[ $RESUME = 1 ] || git tag "$TAG"
git push --quiet origin "refs/tags/$TAG"
gh release create "$TAG" "${FLAGS[@]}" "$OUT/$APK" "$OUT/$APK.sha256" "$OUT/mapping.txt"
