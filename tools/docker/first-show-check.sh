#!/usr/bin/env bash
# Inside the emulator container, right after a reboot with Lino selected and before any
# instrumentation (which force-stops the keyboard's package).
#   auto: the test host shows the keyboard at window focus (typing/R14 AC3); the first show draws the
#         keys right above the nav bar, the same as the second show pixel by pixel, and takes taps where
#         they are drawn (018, 081, typing/R11 AC4–AC5).
#   tap <lang>: the host leaves the field alone and the check taps it, as a user would (R14 AC1–AC2);
#         a key only <lang>'s layout has proves which layout is shown.
# Each show must come within SHOW_S; otherwise the check waits up to LATE_S and reports
# "shown late" or "never shown" with the input method state (R14 AC4).
# Reference AVD: 4 rows; en has the comma first in the bottom row, es has ñ last in row 2.
set -euo pipefail
PACKAGE=io.github.acdc14.lino
IME_ID=$PACKAGE/.ime.LinoInputMethodService
HOST=$PACKAGE/.debug.TestHostActivity
TIMEOUT_S=20
SHOW_S=5
LATE_S=60
MODE=${1:-auto}
LANG_CODE=${2:-en}
TOLERANCE_PX=2
DIFFERENT_PX=100 # of the whole keyboard, between the first show and the second
ROWS=4
SPACING_XS_DP=4
ROW_PITCH_DP=54  # RowPitch.NORMAL (035)
STRIP_DP=40      # the suggestion strip, blank at opening (041)
SHOT=$(mktemp)
FIRST=$(mktemp)
trap 'rm -f "$SHOT" "$FIRST"' EXIT

fail() {
  echo "first-show: $*" >&2
  exit 1
}

# adb root drops the connection while adbd restarts; retry until the shell runs as root.
root() {
  for _ in 1 2 3 4 5 6; do
    adb root >/dev/null 2>&1 || true
    timeout 60 adb wait-for-device || true
    [ "$(adb shell id -u | tr -d '\r')" = 0 ] && return 0
    sleep 2
  done
  fail "adb root failed"
}

state() {
  adb shell dumpsys input_method | grep -E "mCurId=|mCurClient=|mInputShown=" | sed 's/^ */  /' >&2 || true
}

shown() { adb shell dumpsys input_method | grep -q "mInputShown=true"; }

# The emulator's System UI can stop responding after a boot; its dialog takes the focus from every
# app, so no input method can show. It isn't Lino's: close it and say so.
close_anr() {
  if adb shell dumpsys window | grep -q "mCurrentFocus=.*Not Responding"; then
    echo "== closing a system \"not responding\" dialog"
    adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null
  fi
}

# Waits for the keyboard after [1] (what triggered the show): SHOW_S passes, LATE_S reports late.
wait_shown() {
  local start=$SECONDS
  until shown; do
    if ((SECONDS - start >= LATE_S)); then
      state
      fail "$1: never shown in ${LATE_S}s (AC4)"
    fi
    close_anr
    sleep 0.5
  done
  local took=$((SECONDS - start))
  if ((took > SHOW_S)); then
    state
    fail "$1: shown late after ${took}s, limit ${SHOW_S}s (AC4)"
  fi
  echo "== $1: shown after ${took}s"
}

selected() {
  local ime
  ime=$(adb shell settings get secure default_input_method | tr -d '\r')
  [ "$ime" = "$IME_ID" ] || fail "Lino isn't the selected input method after the boot: $ime"
}

# The test host isn't exported: start it as root.
show() {
  adb shell am start -W -f 0x10008000 -n "$HOST" >/dev/null
  wait_shown "host's own show at focus (R14 AC3)"
}

# Center of the text field on screen, as the host publishes it in no_auto_show mode.
field_center() {
  local at
  adb shell uiautomator dump /sdcard/first-show.xml >/dev/null
  at=$(adb shell cat /sdcard/first-show.xml | grep -o "content-desc=\"[0-9]*,[0-9]*\" [^>]*resource-id=\"$PACKAGE:id/field_text\"" |
    head -1 | grep -o '"[0-9]*,[0-9]*"' | tr -d '"' | tr ',' ' ' || true)
  if [ -z "$at" ]; then
    at=$(adb shell cat /sdcard/first-show.xml | grep -o "resource-id=\"$PACKAGE:id/field_text\"[^>]*content-desc=\"[0-9]*,[0-9]*\"" |
      head -1 | grep -o '"[0-9]*,[0-9]*"' | tr -d '"' | tr ',' ' ' || true)
  fi
  [ -n "$at" ] || fail "text field position not published by the host"
  echo "$at"
}

tap_show() {
  adb shell am start -W -f 0x10008000 -n "$HOST" --ez no_auto_show true >/dev/null
  local deadline=$((SECONDS + TIMEOUT_S))
  until adb shell dumpsys window | grep -q "mCurrentFocus=.*TestHostActivity"; do
    ((SECONDS < deadline)) || fail "test host not focused in ${TIMEOUT_S}s"
    close_anr
    sleep 0.5
  done
  shown && fail "the host showed the keyboard by itself; the tap can't be measured"
  local xy
  xy=$(field_center)
  echo "== text field center at $xy"
  # shellcheck disable=SC2086 # two coordinates
  adb shell input tap $xy
  wait_shown "tap on the text field at $xy (R14 AC1)"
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

# The keyboard's rows of screenshot [1], [3] of them from y=[2].
keyboard_area() { tail -c +$((17 + $2 * W * 4)) "$1" | head -c $(($3 * W * 4)); }

# Pixels that differ between the keyboard of the first show, drawn from [1], and that of the last screenshot, from [2].
different_pixels() {
  local rows=$((NAV - ($1 > $2 ? $1 : $2)))
  cmp -l <(keyboard_area "$FIRST" "$1" "$rows") <(keyboard_area "$SHOT" "$2" "$rows") |
    awk '{ p = int(($1 - 1) / 4); if (p != last || NR == 1) n++; last = p } END { print n + 0 }' || true
}

# Height of the bottom navigation bar inset (3-button navigation on the reference AVD).
nav_height() {
  if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = 29 ]; then
    # API 29 prints the bar's frame, [left,top][right,bottom], not an inset.
    adb shell dumpsys window displays | sed -nE 's/.*type=TYPE_SIDE_BAR_1 frame=\[0,([0-9]+)\]\[[0-9]+,([0-9]+)\].*/\1 \2/p' |
      head -1 | { read -r from to && echo $((to - from)); } || true
    return
  fi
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

# Center x of the bottom row's first character key plate (","): the run of pixels with a letter
# key's color, sampled at the left edge of "q" (first of ten keys in the top row), off its label.
first_key_center() {
  local y=$1 key x left=-1
  key=$(pixel $((W * 3 / 200)) "$(row_y 0 "$DRAWN")")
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
top=$((NAV - (STRIP_DP + 2 * SPACING_XS_DP + ROWS * ROW_PITCH_DP) * density / 160))

selected

# Row [1]'s center y, counted from 0 at the top row of keys, for a keyboard (strip, then keys) drawn from [2].
row_y() { echo $(($2 + (STRIP_DP + SPACING_XS_DP + ROW_PITCH_DP * $1 + ROW_PITCH_DP / 2) * density / 160)); }

typed() { # [1] expected field text, [2] what the tap was
  local deadline=$((SECONDS + TIMEOUT_S))
  until [ "$(field_text)" = "$1" ]; do
    ((SECONDS < deadline)) || fail "$2 typed \"$(field_text)\""
    sleep 0.5
  done
}

check_drawn() { # [1] which show
  echo "== $1: nav bar at $NAV, keyboard drawn from $DRAWN, expected $top"
  ((DRAWN - top <= TOLERANCE_PX && top - DRAWN <= TOLERANCE_PX)) || fail "$1: keyboard drawn from y=$DRAWN, expected y=$top, right above the nav bar (R11 AC4)"
}

if [ "$MODE" = tap ]; then
  tap_show
  settled_capture $((top - 60))
  check_drawn "first show on tap"
  case "$LANG_CODE" in
    es)
      # ñ, last of ten keys in row 2: only the es layout has it (R14 AC2).
      adb shell input tap $((W * 19 / 20)) "$(row_y 1 "$DRAWN")"
      typed "ñ" "tap on the es layout's ñ (R14 AC2)"
      ;;
    *) ;;
  esac
  echo "first-show ($MODE $LANG_CODE) OK"
  exit 0
fi

show
settled_capture $((top - 60))
drawn=$DRAWN
check_drawn "first show"
cp "$SHOT" "$FIRST"

row=$(row_y $((ROWS - 1)) "$drawn")
adb shell input tap "$(first_key_center "$row")" "$row"
typed "," "tap on the drawn \",\" (R11 AC5)"

show
settled_capture $((top - 60))
echo "== second show: keys drawn from $DRAWN"
((drawn - DRAWN <= TOLERANCE_PX && DRAWN - drawn <= TOLERANCE_PX)) || fail "first show drawn at y=$drawn, second at y=$DRAWN (R11 AC4)"
different=$(different_pixels "$drawn" "$DRAWN")
echo "== $different pixels differ between both shows"
((different <= DIFFERENT_PX)) || fail "the first show's keyboard differs from the second's in $different pixels (R11 AC4)"
echo "first-show ($MODE) OK"
