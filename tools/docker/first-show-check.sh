#!/usr/bin/env bash
# Inside the emulator container, right after a reboot with Lino selected and before any
# instrumentation (which force-stops the keyboard's package): the first keyboard show after the
# boot must draw the keys right above the nav bar and take taps where they are drawn
# (018, typing/R11 AC4–AC5). Reference AVD, en layout: 4 rows, comma first in the bottom row.
set -euo pipefail
PACKAGE=io.github.acdc14.lino
HOST=$PACKAGE/.debug.TestHostActivity
TIMEOUT_S=20
TOLERANCE_PX=2
ROWS=4
SPACING_XS_DP=4
ROW_PITCH_DP=54
SHOT=$(mktemp)
trap 'rm -f "$SHOT"' EXIT

fail() {
  echo "first-show: $*" >&2
  exit 1
}

# adb root drops the connection while adbd restarts; retry until the shell runs as root.
root() {
  for _ in 1 2 3 4 5 6; do
    adb root >/dev/null 2>&1 || true
    adb wait-for-device
    [ "$(adb shell id -u | tr -d '\r')" = 0 ] && return 0
    sleep 2
  done
  fail "adb root failed"
}

# The test host isn't exported: start it as root.
show() {
  adb shell am start -W -f 0x10008000 -n "$HOST" >/dev/null
  local deadline=$((SECONDS + TIMEOUT_S))
  until adb shell dumpsys input_method | grep -q "mInputShown=true"; do
    ((SECONDS < deadline)) || fail "keyboard not shown in ${TIMEOUT_S}s"
    sleep 0.5
  done
}

# Raw screencap: 16-byte header (width, height, format, color space), then RGBA rows.
W=0 H=0
capture() {
  adb exec-out screencap > "$SHOT"
  W=$(od -An -tu4 -j0 -N4 "$SHOT" | tr -d ' ')
  H=$(od -An -tu4 -j4 -N4 "$SHOT" | tr -d ' ')
}

# The bottom half of the screen, where the keyboard is: the field's blinking cursor is above it.
keyboard_hash() {
  tail -c $((W * H / 2 * 4)) "$SHOT" | md5sum
}

# Waits until the keyboard is on screen (some row above the nav bar changed) and two consecutive
# screenshots of the keyboard area match: the show animation ended. Sets DRAWN.
DRAWN=0
settled_capture() {
  local from=$1 deadline=$((SECONDS + TIMEOUT_S)) prev="" cur
  while ((SECONDS < deadline)); do
    capture
    cur=$(keyboard_hash)
    DRAWN=$(drawn_top "$from")
    [ "$cur" = "$prev" ] && ((DRAWN < NAV)) && return 0
    prev=$cur
  done
  fail "keyboard didn't settle on screen in ${TIMEOUT_S}s"
}

pixel() {
  od -An -tx1 -j $((16 + ($2 * W + $1) * 4)) -N3 "$SHOT" | tr -d ' '
}

# Height of the bottom navigation bar inset (3-button navigation on the reference AVD).
nav_height() {
  adb shell dumpsys window windows |
    grep -o 'type=navigationBars, source=FRAME[^}]*insetsSize=Insets{left=0, top=0, right=0, bottom=[0-9]*' |
    head -1 | grep -o '[0-9]*$' || true
}

# First row, scanning down the middle column from above the window, whose color changes.
drawn_top() {
  local from=$1 x=$((W / 2)) app y
  app=$(pixel "$x" "$from")
  for ((y = from; y < H; y++)); do
    [ "$(pixel "$x" "$y")" != "$app" ] && { echo "$y"; return; }
  done
  echo "$H"
}

# Center x of the bottom row's first key plate (","): the run of pixels with the space bar's color.
first_key_center() {
  local y=$1 key x left=-1
  key=$(pixel $((W / 2)) "$y")
  for ((x = 0; x < W / 4; x++)); do
    if [ "$(pixel "$x" "$y")" = "$key" ]; then
      ((left < 0)) && left=$x
    elif ((left >= 0)); then
      echo $(((left + x) / 2))
      return
    fi
  done
  fail "comma key not found at y=$y"
}

field_text() {
  adb shell uiautomator dump /sdcard/first-show.xml >/dev/null
  adb shell cat /sdcard/first-show.xml | grep -o "text=\"[^\"]*\" resource-id=\"$PACKAGE:id/field_text\"" | sed 's/^text="\([^"]*\)".*/\1/'
}

root
capture
nav_h=$(nav_height)
[ -n "$nav_h" ] || fail "navigation bar inset not found"
NAV=$((H - nav_h))
density=$(adb shell wm density | grep -o '[0-9]*' | tail -1)
top=$((NAV - (2 * SPACING_XS_DP + ROWS * ROW_PITCH_DP) * density / 160))

show
settled_capture $((top - 60))
drawn=$DRAWN
echo "== first show: nav bar at $NAV, keys drawn from $drawn, expected $top"
((drawn - top <= TOLERANCE_PX && top - drawn <= TOLERANCE_PX)) || fail "keys drawn from y=$drawn, expected y=$top, right above the nav bar (AC4)"

row=$((drawn + (SPACING_XS_DP + ROW_PITCH_DP * (ROWS - 1) + ROW_PITCH_DP / 2) * density / 160))
adb shell input tap "$(first_key_center "$row")" "$row"
deadline=$((SECONDS + TIMEOUT_S))
until [ "$(field_text)" = "," ]; do
  ((SECONDS < deadline)) || fail "tap on the drawn \",\" typed \"$(field_text)\" (AC5)"
  sleep 0.5
done

show
settled_capture $((top - 60))
echo "== second show: keys drawn from $DRAWN"
((drawn - DRAWN <= TOLERANCE_PX && DRAWN - drawn <= TOLERANCE_PX)) || fail "first show drawn at y=$drawn, second at y=$DRAWN (AC4)"
echo "first-show OK"
