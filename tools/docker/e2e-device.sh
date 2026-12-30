#!/usr/bin/env bash
# Inside the emulator container: boots the reference AVD, installs the APKs, enables and
# selects Lino, runs the instrumentation tests and shuts the emulator down.
# E2E_BUILD: debug (default) or benchmark. E2E_API: 36 (default) or 29.
set -euo pipefail
cd /app

BUILD=${E2E_BUILD:-debug}
API=${E2E_API:-36}
APP_APK=app/build/outputs/apk/$BUILD/app-$BUILD.apk
TEST_APK=app/build/outputs/apk/androidTest/$BUILD/app-$BUILD-androidTest.apk
PACKAGE=io.github.acdc14.lino
IME_ID=$PACKAGE/.ime.LinoInputMethodService
BOOT_TIMEOUT_S=300
STEP_TIMEOUT_S=120
TESTS_TIMEOUT_S=900
for f in "$APP_APK" "$TEST_APK"; do [ -f "$f" ] || { echo "e2e: missing $f" >&2; exit 1; }; done

# Reference AVD: x86_64, API 36 (29 for minSdk), 1080 px at 480 dpi = 360 dp wide.
AVD_HOME=/avd
mkdir -p "$AVD_HOME/ref.avd"
printf 'avd.ini.encoding=UTF-8\npath=%s/ref.avd\ntarget=android-%s\n' "$AVD_HOME" "$API" > "$AVD_HOME/ref.ini"
cat > "$AVD_HOME/ref.avd/config.ini" <<CONFIG
abi.type=x86_64
hw.cpu.arch=x86_64
hw.cpu.ncore=2
hw.ramSize=2048
hw.lcd.width=1080
hw.lcd.height=2400
hw.lcd.density=480
hw.keyboard=no
hw.mainKeys=no
image.sysdir.1=system-images/android-$API/default/x86_64/
tag.id=default
CONFIG

# Own home: emulators running side by side would share their registration directory in the cache volume.
HOME=$(mktemp -d)
export HOME ANDROID_SDK_ROOT=$ANDROID_HOME ANDROID_AVD_HOME=$AVD_HOME
emulator -avd ref -no-window -no-audio -no-boot-anim -no-snapshot -wipe-data -gpu swiftshader_indirect -accel on > /tmp/emulator.log 2>&1 &
EMULATOR_PID=$!
trap 'adb emu kill >/dev/null 2>&1 || true; wait $EMULATOR_PID 2>/dev/null || true' EXIT

echo "== waiting for boot (max ${BOOT_TIMEOUT_S}s)"
if ! timeout "$BOOT_TIMEOUT_S" bash -c 'until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d "\r")" = 1 ]; do kill -0 "$1" || exit 1; sleep 2; done' _ "$EMULATOR_PID"; then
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
  # Here-string: with pipefail, grep -q closing a pipe early would turn a pass into a failure.
  if ! grep -q "^OK (" <<<"$out"; then
    echo "$out" | grep -E -A8 '^[0-9]+\) |shortMsg=' >&2 || true # each failure and where it comes from
    adb shell dumpsys window | grep "mCurrentFocus=" >&2 || true
    adb logcat -d -b crash | tail -40 >&2
    echo "e2e: instrumentation tests failed" >&2
    return 1
  fi
}
# Reboots and waits for the home screen; the emulator's System UI "not responding" dialog, which can
# appear after a boot and hold the focus, is closed (022).
reboot_to_home() {
  adb reboot
  if ! timeout "$BOOT_TIMEOUT_S" bash -c 'adb wait-for-device; until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d "\r")" = 1 ]; do sleep 2; done'; then
    echo "e2e: emulator didn't reboot in ${BOOT_TIMEOUT_S}s" >&2
    exit 1
  fi
  adb shell input keyevent KEYCODE_WAKEUP
  adb shell wm dismiss-keyguard
  local deadline=$((SECONDS + STEP_TIMEOUT_S)) focus
  while focus=$(adb shell dumpsys window | grep "mCurrentFocus=") && ! echo "$focus" | grep -q Launcher; do
    if ((SECONDS >= deadline)); then
      echo "e2e: home screen not ready after reboot in ${STEP_TIMEOUT_S}s:$focus" >&2
      exit 1
    fi
    if echo "$focus" | grep -q "Not Responding"; then
      echo "== closing a system \"not responding\" dialog"
      adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null
    fi
    sleep 2
  done
}

# The first keyboard show after a boot with Lino selected (018, 022) can only be checked before any
# instrumentation runs: `am instrument` force-stops the keyboard's package. The es-ES boot comes
# first, so the en-US one leaves the locale as the instrumentation tests expect.
# adb root drops the connection while adbd restarts; retry until the shell runs as root.
for _ in 1 2 3 4 5 6; do
  adb root >/dev/null 2>&1 || true
  timeout 60 adb wait-for-device || true
  [ "$(adb shell id -u | tr -d '\r')" = 0 ] && break
  sleep 2
done
[ "$(adb shell id -u | tr -d '\r')" = 0 ] || { echo "e2e: adb root failed" >&2; exit 1; }
echo "== reboot in es-ES with Lino selected"
adb shell setprop persist.sys.locale es-ES
reboot_to_home
echo "== first keyboard show after boot, on a tap (es)"
timeout "$STEP_TIMEOUT_S" tools/docker/first-show-check.sh tap es
adb shell setprop persist.sys.locale en-US
echo "== reboot in en-US with Lino selected"
reboot_to_home
echo "== first keyboard show after boot, host's own show (en)"
timeout "$STEP_TIMEOUT_S" tools/docker/first-show-check.sh auto
echo "== instrumentation tests"
instrument
echo "E2E OK"
