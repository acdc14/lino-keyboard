#!/usr/bin/env bash
# Skeleton check: secrets only. 001 adds lint, format, typecheck and tests.
set -euo pipefail
cd "$(dirname "$0")/.."

echo "== gitleaks (staged changes)"
gitleaks git . --staged --no-banner --redact -v

if git rev-parse --verify -q HEAD >/dev/null; then
  echo "== gitleaks (history)"
  gitleaks git . --no-banner --redact -v
fi
