#!/usr/bin/env bash
# E2E from the host: builds the debug and test APKs in the app container, then boots the
# reference emulator in the emulator container and runs the instrumentation tests there.
set -euo pipefail
cd "$(dirname "$0")/.."

if [ ! -e /dev/kvm ]; then
  echo "e2e: /dev/kvm not found; the emulator needs KVM (enable virtualization, or nested virtualization in WSL2/CI)" >&2
  exit 1
fi
KVM_GID=$(stat -c %g /dev/kvm)
export KVM_GID

BUILD_TIMEOUT_S=1200
timeout "$BUILD_TIMEOUT_S" docker compose run --build --rm -T app ./gradlew --no-daemon --console=plain assembleDebug assembleDebugAndroidTest
docker compose run --build --rm -T emulator tools/docker/e2e-device.sh
