# 004 Key behaviors · typing · M

Goal: Shift, delete, Enter, key press popup, system-following feedback and basic TalkBack on the Canvas keyboard.
Depends on: typing/R1, typing/R2, typing/R3, typing/R4, theme/R6, theme/R7
Out of scope: symbols layer, long-press, auto-capitalization, double space (005); settings overrides for popup and feedback (008); gestures (014).
Verify: local (needs: KVM emulator)

## Requirements
ADDED typing/R5 Shift: tap → next letter uppercase, then back to lowercase; two taps within the system double-tap timeout → caps lock; tap in caps lock → off. Labels follow the case. States drawn per theme/R6.
- AC1 Shift, "a", "b" → "Ab" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/ShiftStateTest.kt "one-shot shift"
- AC2 Double-tap shift, "a", "b" → "AB"; tap shift, "c" → "ABc" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/ShiftStateTest.kt "caps lock on and off"

ADDED typing/R6 Delete: tap deletes the selection, or one grapheme before the cursor (emoji with modifiers or ZWJ sequences as a whole); hold repeats with the system key-repeat timings.
- AC1 Text "a👍🏽" + delete → "a" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DeleteTest.kt "deletes whole grapheme"
- AC2 Selection "bc" in "abcd" + delete → "ad" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DeleteTest.kt "deletes selection"
- AC3 Hold delete (injected clock) → repeats after the system timeout at the system interval · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DeleteTest.kt "hold repeats"

ADDED typing/R7 Enter follows `EditorInfo`: actions go, search, send, next, previous, done show their icon and label and call `performEditorAction`; multi-line fields, `IME_FLAG_NO_ENTER_ACTION`, none or unknown → newline. Drawn as the action key (accent).
- AC1 Each of go, search, send, next, previous, done → matching icon, label and editor action · test: app/src/test/kotlin/io/github/acdc14/lino/ime/EnterKeyTest.kt "enter follows ime action"
- AC2 Multi-line field with action send → newline · test: app/src/test/kotlin/io/github/acdc14/lino/ime/EnterKeyTest.kt "multi-line inserts newline"
- AC3 Unknown action value → newline, no crash · test: app/src/test/kotlin/io/github/acdc14/lino/ime/EnterKeyTest.kt "unknown action inserts newline"

ADDED typing/R8 Key press popup: on character keys, an enlarged label above the key while pressed (not on space or function keys); top-row popups are fully visible above the keyboard without taking touches from the app.
- AC1 Press "q" → popup with "q" shown above it, hidden on lift · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popup shows while pressed"
- AC2 Top-row popup on the emulator → fully visible, app below still receives taps outside the keyboard · manual: capture in `.evidence/004/`

ADDED typing/R9 Feedback follows the system: haptic tap when the system's touch feedback is on, key click when the system's touch sounds are on; none when off. Emitted on touch down, in the same frame as the pressed state.
- AC1 System haptics off / sounds off → no vibration / no sound; on → both · test: app/src/test/kotlin/io/github/acdc14/lino/ime/FeedbackTest.kt "feedback follows system settings"

ADDED typing/R10 TalkBack basics: each key is an accessibility node with a localized label (letters as the letter, function keys by name, Enter by its action); with touch exploration on, a key types on lift; shift state changes are announced.
- AC1 Every key in es and en → non-empty localized label · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "every key has a label"
- AC2 Accessibility click on the "a" node → "a" committed · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "accessibility click types key"
- AC3 Caps lock on → announcement with the localized "caps lock on" text · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "shift state is announced"
- AC4 Shift on, caps lock, popup and each Enter action at 360 dp, light and dark · manual: captures in `.evidence/004/`

## Security
- `EditorInfo` action values are untrusted: allowlist, unknown → newline (R7 AC3).

## Lenses
security ✓ untrusted EditorInfo action · ui ✓ key states, popup, accessibility · data ✗ · performance ✓ feedback in the same frame · ops ✗ · testing ✓

## Assumptions
- Double-tap and key-repeat timings come from the system (`ViewConfiguration`), not new constants.
- ui: motion → popups without enter animation (theme/R7).
- ui: copy → key labels and announcements are translation keys in en and es.

## Plan
1. Shift state machine, delete (grapheme-aware, injected clock), Enter action mapping.
2. Popup window and touchable region; feedback.
3. Accessibility helper (virtual nodes, announcements).
- Tests: as listed.
- Risks: top-row popup above the IME window (touchable region).

## Result
- Build: R5–R10 implemented; unit tests for every AC pass; `.setout/run-check.sh` OK.
- E2E (`tools/e2e.sh`, local emulator): 5/5 OK, incl. shift + delete, Enter → `performEditorAction`, and a tap in the popup strip reaching the app (R8 AC2).
- Verify: captures in `.evidence/004/` (light/dark, en/es: shift, caps lock, q/p popups, every Enter icon) look right, except the escaped defect below.
- Escaped defect (003): on the first keyboard show after a device boot, the keys are drawn ~145 px (the nav bar height) too low, partly under the nav bar, until the next show. `main` shows it too (2/2 cold boots), so 004 doesn't cause it; a correction change tracks it.
- Needs owner (answered 2026-12-10): top-row popups stay in the transparent strip above the keys (same frame as the press); a separate popup window was built and dropped. The 003 defect gets its own correction change.
- Review:
  - security: CONCERNS — no defects; EditorInfo allowlisted, typed text never logged, stored or put in accessibility events. Open: press popup and TalkBack key names in password fields (decision for 008).
  - ui: CONCERNS — states, tokens, copy and TalkBack labels fine. Enter shows its icon only; the action name is its TalkBack label, not visible text (R7 "icon and label"). Popup edge margin fixed (XS token).
  - performance: PASS — touch-down path and `onDraw` meet typing/R12; settings read on show, not on touch.
  - testing: PASS — R5 AC2 and R7 AC3 broken on purpose, both caught by their tests; tree restored.
- Security review: `/security-review` on the diff, no findings.
