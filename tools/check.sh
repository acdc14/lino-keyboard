#!/usr/bin/env bash
# The project check, run in the app container: secrets, format, Android Lint, unit tests.
set -euo pipefail
cd "$(dirname "$0")/.."

echo "== gitleaks (staged changes)"
gitleaks git . --staged --no-banner --redact -v

if git rev-parse --verify -q HEAD >/dev/null; then
  echo "== gitleaks (history)"
  gitleaks git . --no-banner --redact -v
fi

echo "== gradle wrapper jar (official checksum for the pinned Gradle version)"
GRADLE_WRAPPER_JAR_SHA256=621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8
echo "$GRADLE_WRAPPER_JAR_SHA256  gradle/wrapper/gradle-wrapper.jar" | sha256sum -c --quiet - \
  || { echo "gradle-wrapper.jar doesn't match Gradle's published checksum" >&2; exit 1; }

echo "== ktlint"
ktlint --relative "**/*.kt" "**/*.kts" "!**/build/**"

echo "== dependency verification is strict"
tools/test/dependency-verification-test.sh

echo "== release script tests"
tools/test/release-test.sh

echo "== lint and unit tests"
./gradlew --no-daemon --console=plain lint testDebugUnitTest testReleaseUnitTest
