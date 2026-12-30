#!/usr/bin/env bash
# Tests that Gradle verifies every dependency against a recorded SHA-256 (project/R1 AC5); tools/check.sh runs it.
set -uo pipefail
cd "$(dirname "$0")/../.." || exit 1
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT

# Reports what loosens the verification of the project in [1]; fails if anything does.
strict() {
  local root=$1 file=$1/gradle/verification-metadata.xml found=0
  report() { echo "verification: $*"; found=1; }
  [ -s "$file" ] || { report "missing gradle/verification-metadata.xml"; return 1; }
  grep -q '<verify-metadata>true</verify-metadata>' "$file" || report "verify-metadata isn't true"
  local loose
  loose=$(grep -Eo '<(trusted-artifacts|trust|trusted-keys|trusted-key|ignored-keys|also-trust|pgp|md5|sha1|sha512)\b[^>]*' "$file" | sort -u | head -5)
  [ -z "$loose" ] || report "not a plain SHA-256: $loose"
  # Each artifact element holds a sha256 of 64 hex digits.
  local bare
  bare=$(awk '
    /<artifact / { name = $0; ok = 0; count++ }
    /<sha256 value="[0-9a-f]+"/ { match($0, /value="[0-9a-f]+"/); if (RLENGTH == 64 + 8) ok = 1 }
    /<artifact [^>]*\/>/ || /<\/artifact>/ { if (!ok) print name }
    END { if (!count) print "no artifacts" }' "$file" | head -5)
  [ -z "$bare" ] || report "without a SHA-256: $bare"
  local off
  # Gradle takes the values in any case; -F and -M are the short options. A build that writes checksums enforces none.
  off=$(cd "$root" && grep -rniE 'dependency[.-]verification[ =:]+"?(off|lenient)|gradlew.* -F[ =]?(off|lenient)|disableDependencyVerification|write-verification-metadata|gradlew.* -M[ =]?sha' \
    --include='*.properties' --include='*.sh' --include='*.kts' --include='*.gradle' --include='*.yml' --include='*.yaml' --include='Dockerfile*' --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.evidence --exclude=dependency-verification-test.sh . | head -5)
  [ -z "$off" ] || report "turned off or lenient: $off"
  [ $found -eq 0 ]
}

failures=0
out=$(strict .) || { echo "$out"; failures=1; }

# The same project, loosened one way at a time: each must be named.
loosened() { # what the report must say, sed script for the metadata file, line added to [4] (gradle.properties)
  rm -rf "$WORK/p" && mkdir -p "$WORK/p/gradle"
  cp gradle.properties "$WORK/p/"
  sed -E "$2" gradle/verification-metadata.xml > "$WORK/p/gradle/verification-metadata.xml"
  [ -z "${3:-}" ] || echo "$3" >> "$WORK/p/${4:-gradle.properties}"
  if out=$(strict "$WORK/p") || ! grep -q "$1" <<<"$out"; then echo "not noticed: $1 ($2 ${3:-})"; failures=1; fi
}
if [ $failures -eq 0 ]; then
  loosened "missing gradle/verification-metadata.xml" 'd'
  loosened "verify-metadata isn't true" 's/(<verify-metadata>)true/\1false/'
  loosened "not a plain SHA-256: <trust" 's|</configuration>|<trusted-artifacts><trust group="com.example"/></trusted-artifacts></configuration>|'
  loosened "not a plain SHA-256: <sha1" '0,/<sha256 value="[0-9a-f]{64}"/s//<sha1 value="0000000000000000000000000000000000000000"/'
  loosened "without a SHA-256" '0,/<sha256 [^>]*>/s///'
  loosened "without a SHA-256" '0,/(<sha256 value="[0-9a-f]{63})[0-9a-f]/s//\1/'
  loosened "turned off or lenient" '' 'org.gradle.dependency.verification=lenient'
  loosened "turned off or lenient" '' 'org.gradle.dependency.verification=OFF'
  loosened "turned off or lenient" '' 'configurations.all { resolutionStrategy.disableDependencyVerification() }' build.gradle.kts
  loosened "turned off or lenient" '' './gradlew -Flenient assembleDebug' build.sh
  loosened "turned off or lenient" '' './gradlew assembleDebug --write-verification-metadata sha256' build.sh
fi
if [ $failures -eq 0 ]; then echo "PASS verification stays strict"; else echo "FAIL verification stays strict"; exit 1; fi
