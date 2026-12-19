#!/usr/bin/env bash
# E2E from the host: builds the debug and test APKs in the app container, then boots the
# reference emulator in the emulator container and runs the instrumentation tests there.
# --benchmark: the same on what ships (release/R2): the minified benchmark build, on API 36 and API 29.
set -euo pipefail
cd "$(dirname "$0")/.."

if [ ! -e /dev/kvm ]; then
  echo "e2e: /dev/kvm not found; the emulator needs KVM (enable virtualization, or nested virtualization in WSL2/CI)" >&2
  exit 1
fi
KVM_GID=$(stat -c %g /dev/kvm)
export KVM_GID

BUILD_TIMEOUT_S=1200
build() { timeout "$BUILD_TIMEOUT_S" docker compose run --build --rm -T app "$@"; }
case "${1:-}" in
  "")
    build ./gradlew --no-daemon --console=plain assembleDebug assembleDebugAndroidTest
    docker compose run --build --rm -T emulator tools/docker/e2e-device.sh
    ;;
  --benchmark)
    build ./gradlew --no-daemon --console=plain -Plino.testBuildType=benchmark assembleRelease assembleBenchmark assembleBenchmarkAndroidTest
    build tools/test/release-test.sh --built
    docker compose build emulator29
    pids=()
    for service in emulator emulator29; do
      docker compose run --build --rm -T -e E2E_BUILD=benchmark "$service" tools/docker/e2e-device.sh > >(sed -u "s/^/[$service] /") 2>&1 &
      pids+=($!)
    done
    failed=0
    for pid in "${pids[@]}"; do wait "$pid" || failed=1; done
    [ $failed = 0 ] || { echo "e2e: failed on the benchmark build" >&2; exit 1; }
    ;;
  *)
    echo "usage: tools/e2e.sh [--benchmark]" >&2
    exit 2
    ;;
esac
