#!/usr/bin/env bash
# Tests for tools/release.sh and tools/release/check-apk.sh, in the app container (tools/check.sh runs it).
# Usage: tools/test/release-test.sh [--built]   --built: also checks the benchmark and release APKs already built.
set -uo pipefail
cd "$(dirname "$0")/../.." || exit 1
REPO=$PWD
BUILD_TOOLS=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 | sort -V | tail -1)
PLATFORM=$ANDROID_HOME/platforms/android-36/android.jar
CHECK=$REPO/tools/release/check-apk.sh
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
export KEY_PASS=fixture

failures=0
check() { # name, condition result (0 = pass)
  if [ "$2" -eq 0 ]; then echo "PASS $1"; else echo "FAIL $1"; echo "${out:-}" | tail -15; failures=$((failures + 1)); fi
}
# Runs a command that must fail with [1] in its output.
rejects() {
  local expected=$1
  shift
  out=$("$@" 2>&1) && return 1
  grep -q -- "$expected" <<<"$out"
}

if [ "${1:-}" = --built ]; then
  release=app/build/outputs/apk/release/app-release-unsigned.apk
  benchmark=app/build/outputs/apk/benchmark/app-benchmark.apk
  # Here-strings: with pipefail, grep -q closing a pipe early would fail the match.
  host() { grep -q TestHostActivity <<<"$("$BUILD_TOOLS/aapt2" dump xmltree --file AndroidManifest.xml "$1")"; }
  debuggable() { grep -q '^application-debuggable' <<<"$("$BUILD_TOOLS/aapt2" dump badging "$1")"; }
  minified() { [ "$(unzip -l "$1" | grep -c '\.dex$')" = 1 ] && [ -s "app/build/outputs/mapping/$2/mapping.txt" ]; }
  out="" ok=1
  [ -s $release ] && [ -s $benchmark ] && host $benchmark && ! host $release && ! debuggable $benchmark &&
    ! debuggable $release && minified $benchmark benchmark && minified $release release && ok=0
  check "benchmark has test host, release has none" $ok
  [ $failures -eq 0 ] || exit 1
  exit 0
fi

# --- check-apk.sh, on tiny APKs
keytool -genkeypair -keystore "$WORK/ok.jks" -storepass "$KEY_PASS" -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Fixture >/dev/null 2>&1
apk() { # output, manifest attributes of <application>, extra manifest, extra file size in bytes
  local dir=$WORK/apk
  rm -rf "$dir" && mkdir -p "$dir/assets"
  cat > "$dir/AndroidManifest.xml" <<XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="io.github.acdc14.fixture">
  <uses-sdk android:minSdkVersion="29" android:targetSdkVersion="36" />
  $3
  <application android:hasCode="false" $2 />
</manifest>
XML
  head -c "${4:-10}" /dev/urandom > "$dir/assets/blob"
  "$BUILD_TOOLS/aapt2" link -I "$PLATFORM" --manifest "$dir/AndroidManifest.xml" -A "$dir/assets" -o "$dir/out.apk" &&
    "$BUILD_TOOLS/zipalign" -f 4 "$dir/out.apk" "$1" &&
    "$BUILD_TOOLS/apksigner" sign --ks "$WORK/ok.jks" --ks-pass env:KEY_PASS --v2-signing-enabled true --v3-signing-enabled true "$1"
}
apk "$WORK/good.apk" "" ""
apk "$WORK/debuggable.apk" 'android:debuggable="true"' ""
apk "$WORK/internet.apk" "" '<uses-permission android:name="android.permission.INTERNET" />'
apk "$WORK/big.apk" "" "" 10500000

out=$("$CHECK" "$WORK/good.apk" 2>&1) && grep -Eq '^cert_sha256=[0-9a-f]{64}$' <<<"$out"; check "release checks accept a good apk" $?
rejects "FAIL debuggable" "$CHECK" "$WORK/debuggable.apk" && rejects "FAIL permission: requests INTERNET" "$CHECK" "$WORK/internet.apk" &&
  rejects "FAIL size" "$CHECK" "$WORK/big.apk"; check "release checks reject bad apks" $?

# --- release.sh, in a throwaway repo with a fake docker and gh
export GIT_CONFIG_GLOBAL=$WORK/gitconfig GIT_CONFIG_SYSTEM=/dev/null
git config --global user.name fixture && git config --global user.email fixture@example.invalid && git config --global init.defaultBranch main
mkdir -p "$WORK/bin"
cat > "$WORK/bin/docker" <<'SH'
#!/usr/bin/env bash
# The real containers build, then sign and check; here the outputs are stand-ins. sign-apk.sh's arguments: dir, APK name.
echo "docker $*" >> "$CALLS"
if [[ "$*" != *sign-apk.sh* ]]; then
  [ -z "${LINO_STORE_PASSWORD:-}${LINO_KEY_PASSWORD:-}" ] || echo "passwords reach the build" >> "$CALLS"
  [ -z "${TAMPER:-}" ] || echo "# changed" >> tools/release.sh
  exit 0
fi
dir=${*: -2:1} name=${*: -1}
echo apk > "$dir/$name"; echo sum > "$dir/$name.sha256"; echo map > "$dir/mapping.txt"
printf 'apk_bytes=1\napk_sha256=aaa\ncert_sha256=ccc\n' > "$dir/checks.txt"
SH
cat > "$WORK/bin/gh" <<'SH'
#!/usr/bin/env bash
# A release exists once created; GH_DOWN makes creating it fail.
echo "gh $*" >> "$CALLS"
[ -z "${LINO_STORE_PASSWORD:-}${LINO_KEY_PASSWORD:-}" ] || echo "passwords reach gh" >> "$CALLS"
case "$2" in
  view) grep -q '^created$' "$CALLS" ;;
  create) [ -z "${GH_DOWN:-}" ] && echo created >> "$CALLS" ;;
esac
SH
chmod +x "$WORK/bin/docker" "$WORK/bin/gh"
SIGNING=$WORK/signing.env
export CALLS=$WORK/calls PATH=$WORK/bin:$PATH

# A repo at version [1], pushed to a bare origin, with notes and signing variables.
project() {
  local version=$1
  rm -rf "$WORK/repo" "$WORK/origin.git" "$CALLS"
  : > "$CALLS"
  git init -q --bare "$WORK/origin.git"
  git init -q "$WORK/repo"
  cd "$WORK/repo" || exit 1
  mkdir -p tools docs/release-notes
  cp "$REPO/tools/release.sh" tools/
  echo "version=$version" > version.properties
  echo "APK {{APK_SHA256}} cert {{CERT_SHA256}}" > "docs/release-notes/v$version.md"
  printf '.env\nbuild/\n' > .gitignore
  touch "$WORK/key.jks"
  printf 'LINO_KEYSTORE=%s\nLINO_KEY_ALIAS=k\nLINO_STORE_PASSWORD=hunter2\nLINO_KEY_PASSWORD=hunter2\n' "$WORK/key.jks" > "$SIGNING"
  echo "LINO_SIGNING_FILE=$SIGNING" > .env
  git add -A && git commit -qm init && git remote add origin "$WORK/origin.git" && git push -q origin main
}
untouched() { [ ! -s "$CALLS" ] && [ -z "$(git tag)" ]; }

project 0.1.0
ok=0
for name in LINO_KEYSTORE LINO_KEY_ALIAS LINO_STORE_PASSWORD LINO_KEY_PASSWORD; do
  cp "$SIGNING" "$WORK/env"
  sed -i "s|^$name=.*|$name=|" "$SIGNING"
  rejects "$name" tools/release.sh v0.1.0 || ok=1
  sed -i "/^$name=/d" "$SIGNING"
  rejects "$name" tools/release.sh v0.1.0 || ok=1
  cp "$WORK/env" "$SIGNING"
done
sed -i 's|^LINO_KEYSTORE=.*|LINO_KEYSTORE=/nowhere/key.jks|' "$SIGNING"
rejects "/nowhere/key.jks" tools/release.sh v0.1.0 || ok=1
mkdir -p build && touch build-key.jks && echo '*.jks' >> .git/info/exclude
sed -i "s|^LINO_KEYSTORE=.*|LINO_KEYSTORE=$PWD/build-key.jks|" "$SIGNING"
rejects "LINO_KEYSTORE is inside the repo" tools/release.sh v0.1.0 || ok=1
cp "$SIGNING" build/signing.env
for case in "LINO_SIGNING_FILE= missing LINO_SIGNING_FILE" "LINO_SIGNING_FILE=/nowhere/s.env /nowhere/s.env" \
  "LINO_SIGNING_FILE=$PWD/build/signing.env LINO_SIGNING_FILE is inside the repo" "LINO_STORE_PASSWORD=x passwords in .env" "export~LINO_KEY_PASSWORD=x passwords in .env"; do
  line=${case%% *}
  echo "${line/\~/ }" > .env
  rejects "${case#* }" tools/release.sh v0.1.0 || ok=1
done
rm .env
rejects "missing .env" tools/release.sh v0.1.0 || ok=1
untouched || ok=1
check "missing signing variable is named" $ok

project 0.1.0
ok=0
rejects "v0.2.0 doesn't match version.properties" tools/release.sh v0.2.0 || ok=1
for tag in 0.1 0.1.0 v0.1.0-rc v0.100.0 v0.1 v01.1.0; do rejects "malformed tag \"$tag\"" tools/release.sh "$tag" || ok=1; done
untouched || ok=1
check "tag must match version" $ok

project 0.1.0
ok=0
for existing in v0.1.0 v0.2.0 v0.10.0; do
  git tag "$existing"
  rejects "version must increase" tools/release.sh v0.1.0 || ok=1
  git tag -d "$existing" >/dev/null
done
git tag v0.0.9
out=$(tools/release.sh v0.1.0 2>&1) || ok=1
check "version must increase" $ok

project 0.1.0
ok=0
echo dirt > untracked
rejects "working tree isn't clean" tools/release.sh v0.1.0 --publish || ok=1
rm untracked
git commit -q --allow-empty -m ahead
rejects "HEAD isn't origin/main" tools/release.sh v0.1.0 --publish || ok=1
untouched || ok=1
check "publish only from clean main" $ok

project 0.1.0
git rm -q docs/release-notes/v0.1.0.md && git commit -qm "no notes" && git push -q origin main
ok=0
rejects "missing release notes: docs/release-notes/v0.1.0.md" tools/release.sh v0.1.0 --publish || ok=1
untouched || ok=1
check "notes required" $ok

ok=0
project 0.1.0
out=$(tools/release.sh v0.1.0 --publish 2>&1) || ok=1
call=$(grep '^gh release create v0.1.0 ' "$CALLS") || ok=1
for part in --prerelease --notes-file lino-keyboard-v0.1.0.apk lino-keyboard-v0.1.0.apk.sha256 mapping.txt; do
  grep -q -- " [^ ]*$part\( \|\$\)" <<<"$call" || ok=1
done
[ "$(cat build/release/v0.1.0/notes.md)" = "APK aaa cert ccc" ] || ok=1
[ -n "$(git ls-remote --tags origin v0.1.0)" ] || ok=1
! grep -q "hunter2\|passwords reach" "$CALLS" || ok=1
! grep -q hunter2 <<<"$out" || ok=1
project 1.0.0
out=$(tools/release.sh v1.0.0 --publish 2>&1) || ok=1
grep -q '^gh release create v1.0.0 ' "$CALLS" || ok=1
! grep -q -- --prerelease "$CALLS" || ok=1
check "betas are pre-releases" $ok

project 0.1.0
ok=0
TAMPER=1 rejects "the build changed files" tools/release.sh v0.1.0 --publish || ok=1
! grep -q "sign-apk.sh\|^gh " "$CALLS" || ok=1
check "a build that changes the repo isn't signed" $ok

project 0.1.0
ok=0
out=$(GH_DOWN=1 tools/release.sh v0.1.0 --publish 2>&1) && ok=1
[ -n "$(git ls-remote --tags origin v0.1.0)" ] || ok=1
out=$(tools/release.sh v0.1.0 --publish 2>&1) || ok=1
grep -q '^created$' "$CALLS" || ok=1
rejects "already published" tools/release.sh v0.1.0 --publish || ok=1
git commit -q --allow-empty -m next && git push -q origin main
rejects "version must increase" tools/release.sh v0.1.0 --publish || ok=1
check "a failed publish can be run again" $ok

if [ $failures -eq 0 ]; then echo "release tests OK"; else echo "$failures failed" >&2; exit 1; fi
