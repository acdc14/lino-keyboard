#!/usr/bin/env bash
# Inside the emulator container: boots the reference AVD, installs the APKs, enables and
# selects Lino, runs the instrumentation tests and shuts the emulator down.
set -euo pipefail
cd /app

APP_APK=app/build/outputs/apk/debug/app-debug.apk
TEST_APK=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
PACKAGE=io.github.acdc14.lino
IME_ID=$PACKAGE/.ime.LinoInputMethodService
BOOT_TIMEOUT_S=300
STEP_TIMEOUT_S=120
TESTS_TIMEOUT_S=900
for f in "$APP_APK" "$TEST_APK"; do [ -f "$f" ] || { echo "e2e: missing $f" >&2; exit 1; }; done

# Reference AVD: x86_64, API 36, 1080 px at 480 dpi = 360 dp wide.
AVD_HOME=/avd
mkdir -p "$AVD_HOME/ref.avd"
printf 'avd.ini.encoding=UTF-8\npath=%s/ref.avd\ntarget=android-36\n' "$AVD_HOME" > "$AVD_HOME/ref.ini"
cat > "$AVD_HOME/ref.avd/config.ini" <<CONFIG
abi.type=x86_64
hw.cpu.arch=x86_64
hw.cpu.ncore=2
hw.ramSize=2048
hw.lcd.width=1080
hw.lcd.height=2400
hw.lcd.density=480
hw.keyboard=no
image.sysdir.1=system-images/android-36/default/x86_64/
tag.id=default
CONFIG

export ANDROID_SDK_ROOT=$ANDROID_HOME ANDROID_AVD_HOME=$AVD_HOME
emulator -avd ref -no-window -no-audio -no-boot-anim -no-snapshot -wipe-data -gpu swiftshader_indirect -accel on > /tmp/emulator.log 2>&1 &
EMULATOR_PID=$!
trap 'adb emu kill >/dev/null 2>&1 || true; wait $EMULATOR_PID 2>/dev/null || true' EXIT

echo "== waiting for boot (max ${BOOT_TIMEOUT_S}s)"
if ! timeout "$BOOT_TIMEOUT_S" bash -c 'adb wait-for-device; until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d "\r")" = 1 ]; do sleep 2; done'; then
  echo "e2e: emulator didn't boot in ${BOOT_TIMEOUT_S}s" >&2
  tail -40 /tmp/emulator.log >&2
  exit 1
fi

echo "== AVD disk use: $(du -sh "$AVD_HOME/ref.avd" | cut -f1)"
echo "== install and select Lino"
timeout "$STEP_TIMEOUT_S" adb install -r -t "$APP_APK"
timeout "$STEP_TIMEOUT_S" adb install -r -t "$TEST_APK"
adb shell ime enable "$IME_ID"
adb shell ime set "$IME_ID"
# The emulator reports a hardware QWERTY keyboard; without this the on-screen keyboard stays hidden.
adb shell settings put secure show_ime_with_hard_keyboard 1

# Runs one instrumentation pass; extra args select the tests.
instrument() {
  local out
  out=$(timeout "$TESTS_TIMEOUT_S" adb shell am instrument -w -r "$@" "$PACKAGE.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r') || {
    echo "e2e: instrumentation tests didn't finish in ${TESTS_TIMEOUT_S}s" >&2
    return 1
  }
  echo "$out" | grep -E "INSTRUMENTATION_STATUS: (class|test)=|INSTRUMENTATION_STATUS_CODE|OK \(|FAILURES|Tests run" || true
  if ! echo "$out" | grep -q "^OK ("; then
    echo "$out" | tail -40 >&2
    echo "e2e: instrumentation tests failed" >&2
    return 1
  fi
}
# The first keyboard show after a boot with Lino selected (018) can only be checked before any
# instrumentation runs: `am instrument` force-stops the keyboard's package.
echo "== reboot with Lino selected"
adb reboot
if ! timeout "$BOOT_TIMEOUT_S" bash -c 'adb wait-for-device; until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d "\r")" = 1 ]; do sleep 2; done'; then
  echo "e2e: emulator didn't reboot in ${BOOT_TIMEOUT_S}s" >&2
  exit 1
fi
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
if ! timeout "$STEP_TIMEOUT_S" bash -c 'until adb shell dumpsys window | grep -q "mCurrentFocus=.*Launcher"; do sleep 2; done'; then
  echo "e2e: home screen not ready after reboot in ${STEP_TIMEOUT_S}s" >&2
  exit 1
fi
echo "== first keyboard show after boot"
timeout "$STEP_TIMEOUT_S" tools/docker/first-show-check.sh
echo "== instrumentation tests"
instrument
echo "E2E OK"
