# typing

- R1 `InputMethodService` with one custom Canvas view drawing the whole keyboard; text goes through `InputConnection`. `EditorInfo` is untrusted: unknown or malformed values fall back to plain-text behavior. (003)
  - AC1 Tap "h", "o", "l", "a" in a text field → field contains "hola" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TypingTest.kt "taps commit characters"
  - AC2 `EditorInfo` with an unknown input type and action → plain text layout, no crash · test: app/src/test/kotlin/io/github/acdc14/lino/ime/EditorInfoTest.kt "unknown editor info falls back to text"
  - AC3 Type "hola mundo" on the emulator into the host's text field → field shows "hola mundo" · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/TypingE2ETest.kt "types text into a field"
- R2 Layout data format: one JSON file per language in `assets/layouts/` (rows of keys: type, label, output, shifted output, width weight, long-press list, accessibility label key). Validated on load (known key types, non-empty rows, widths > 0, required fields); an invalid file is skipped and logged, en is the fallback. Adding a language = a layout file plus its `LANGUAGE_NAME` string, no code changes. (003)
  - AC1 A fixture layout for a test language in test assets → loads and renders without code changes · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "new layout file is discovered"
  - AC2 Layout with an unknown key type or empty row → rejected, en used · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "invalid layout is rejected"
  - AC3 Every bundled layout file → at 360 dp every key's hit area ≥ 32 × 48 dp (R11), checked by the build's tests over all files in `assets/layouts/`; a layout that needs more keys per row moves letters to long-press instead · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "every bundled layout meets minimum key size"
- R3 Layouts es and en: QWERTY letter rows; es has ñ at the end of the second row; third row shift, letters, delete; bottom row comma, space, period, Enter. Keys from later changes (`?123`, emoji, globe) are added with them; space stays the widest key. (003)
  - AC1 es layout → second row ends with "ñ"; en layout → no "ñ" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "es has enye and en does not"
- R4 Touch: pressed state drawn on touch down; the character commits on lift. Hit areas tile the keyboard (a touch in a gap goes to the nearest key). Sliding off a key before lift commits nothing. A second finger down commits the first key immediately (fast rollover). (003)
  - AC1 Touch in the gap between two keys → nearest key commits · test: app/src/test/kotlin/io/github/acdc14/lino/layout/HitTestTest.kt "gap touch goes to nearest key"
  - AC2 Second key down while the first is held → first commits before the second · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "rollover commits first key"
  - AC3 Down on a key, slide outside the keyboard, lift → nothing committed · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "slide off cancels"
- R11 Size and layout: at 360 dp width, every key's hit area ≥ 32 dp wide and ≥ 48 dp tall at the normal and high row pitch, ≥ 44 dp tall at the low pitch (owner exception, `decisions.md`); default row pitch normal (48 dp); key labels follow the system font scale up to a cap that keeps them inside the plate; the keyboard sits above the navigation bar inset on every show, the first one after a device boot included, both where it is drawn and where it takes touches; no fullscreen extract mode; landscape uses the same layout at the normal row pitch whatever the height setting. (003, 018, 024)
  - AC1 es and en at 360 dp → min hit area ≥ 32 × 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "hit areas meet minimum size"
  - AC2 Font scale 2.0 → every label's bounds inside its plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "labels capped inside keys"
  - AC3 Keyboard on the emulator, light and dark, es and en, gesture and 3-button navigation → nothing under the nav bar, no clipping · manual: captures in `.evidence/003/`
  - AC4 Reference emulator cold-booted (`-wipe-data -no-snapshot`), 3-button navigation, Lino selected; the first keyboard show after the boot, once the show animation has settled (waited on a condition with a timeout, no fixed sleep) → a screenshot of the keyboard area matches the second show's within a small pixel tolerance, and no key plate is drawn inside the nav bar inset (bottom 48 dp); fails on the parent commit · test: tools/docker/first-show-check.sh (AC4, run by `tools/e2e.sh` after a reboot); app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "a transient zero inset never shrinks the keyboard"
  - AC5 Same first show after a cold boot → tapping the drawn center of "," in the bottom row (taken from the screenshot, not from the view bounds) commits "," · test: tools/docker/first-show-check.sh (AC5)
  - AC6 First show after a cold boot with gesture navigation, light and dark → bottom row fully above the gesture pill area · manual: captures `.evidence/018/first-show-{gestural,threebutton}-{light,dark}.png`
  - AC7 Landscape with height low, normal and high → row pitch 48 dp in each · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "landscape uses normal pitch whatever the height"
  - AC8 Font scale 2.0 at the low pitch → every label's bounds inside its plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "labels capped inside keys at low pitch"
- R12 Performance design (toward product.md Quality; the numbers are measured in 016, perf/R4): layouts parsed once and cached; `onDraw` allocates nothing; the touch-down path (hit test, pressed state, feedback) does no IO and never waits on another thread. (003)
  - AC1 `onDraw` allocations → Lint `DrawAllocation` is an error and passes · test: app/lint.xml "DrawAllocation"
  - AC4 Keyboard shown 5 times → each layout file parsed once · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "layouts parsed once"
  - AC5 Tap a key while the layout store and any background work (fakes) are blocked → pressed state drawn and character committed without waiting · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "touch path never waits on background work"
- R13 Privacy: typed text is never logged or stored. (003)
  - AC1 Type "secreto" → no captured log line contains it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "typed text never logged"
- R5 Shift: tap → next letter uppercase, then back to lowercase; two taps within the system double-tap timeout → caps lock; tap in caps lock → off. Labels follow the case. States drawn per theme/R6. (004)
  - AC1 Shift, "a", "b" → "Ab" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/ShiftStateTest.kt "one-shot shift"
  - AC2 Double-tap shift, "a", "b" → "AB"; tap shift, "c" → "ABc" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/ShiftStateTest.kt "caps lock on and off"
- R6 Delete: tap deletes the selection, or one grapheme before the cursor (emoji with modifiers or ZWJ sequences as a whole); hold repeats with the system key-repeat timings. (004)
  - AC1 Text "a👍🏽" + delete → "a" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DeleteTest.kt "deletes whole grapheme"
  - AC2 Selection "bc" in "abcd" + delete → "ad" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DeleteTest.kt "deletes selection"
  - AC3 Hold delete (injected clock) → repeats after the system timeout at the system interval · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DeleteTest.kt "hold repeats"
- R7 Enter follows `EditorInfo`: actions go, search, send, next, previous, done show their icon and label and call `performEditorAction`; multi-line fields, `IME_FLAG_NO_ENTER_ACTION`, none or unknown → newline. Drawn as the action key (accent). (004)
  - AC1 Each of go, search, send, next, previous, done → matching icon, label and editor action · test: app/src/test/kotlin/io/github/acdc14/lino/ime/EnterKeyTest.kt "enter follows ime action"
  - AC2 Multi-line field with action send → newline · test: app/src/test/kotlin/io/github/acdc14/lino/ime/EnterKeyTest.kt "multi-line inserts newline"
  - AC3 Unknown action value → newline, no crash · test: app/src/test/kotlin/io/github/acdc14/lino/ime/EnterKeyTest.kt "unknown action inserts newline"
- R8 Key press popup: on character keys, an enlarged label above the key while pressed (not on space or function keys); top-row popups are fully visible above the keyboard without taking touches from the app. (004)
  - AC1 Press "q" → popup with "q" shown above it, hidden on lift · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popup shows while pressed"
  - AC2 Top-row popup on the emulator → fully visible, app below still receives taps outside the keyboard · manual: capture in `.evidence/004/`
- R9 Feedback follows the system: haptic tap when the system's touch feedback is on, key click when the system's touch sounds are on; none when off. Emitted on touch down, in the same frame as the pressed state. (004)
  - AC1 System haptics off / sounds off → no vibration / no sound; on → both · test: app/src/test/kotlin/io/github/acdc14/lino/ime/FeedbackTest.kt "feedback follows system settings"
- R10 TalkBack basics: each key is an accessibility node with a localized label (letters as the letter, function keys by name, Enter by its action); with touch exploration on, a key types on lift; shift state changes are announced. (004)
  - AC1 Every key in es and en → non-empty localized label · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "every key has a label"
  - AC2 Accessibility click on the "a" node → "a" committed · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "accessibility click types key"
  - AC3 Caps lock on → announcement with the localized "caps lock on" text · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "shift state is announced"
  - AC4 Shift on, caps lock, popup and each Enter action at 360 dp, light and dark · manual: captures in `.evidence/004/`
- R14 First show after a boot: with Lino as the selected input method, after a device boot (also the first boot after a system language change) the first text field the user taps shows Lino within 5 s of the tap on the reference emulator, drawn and taking touches per R11; a show the app requests at window focus is not lost either. (022)
  - AC1 Reference emulator rebooted with Lino selected, home screen up (no wait for the IME binding), test host started, text field tapped at its bounds' center → `mInputShown=true` and Lino's window visible within 5 s of the tap; fails on the parent commit · test: tools/docker/first-show-check.sh (R14 AC1, run by `tools/e2e.sh` after a reboot)
  - AC2 Same, after `persist.sys.locale` set to es-ES and a reboot → Lino shown within 5 s of the tap, with the es layout (ñ in the second row) · test: tools/docker/first-show-check.sh (R14 AC2, run by `tools/e2e.sh` after a reboot with the es-ES locale)
  - AC3 Same reboot, no tap: the host's own `showSoftInput` at window focus → Lino shown within 5 s · test: tools/docker/first-show-check.sh (R14 AC3)
  - AC4 First show not within 5 s → the check keeps waiting up to 60 s and fails with `shown late after <n>s` or `never shown in 60s`, plus the IME state (`dumpsys input_method`: selected id, bound client, `mInputShown`); the parent commit's failure output is recorded in Result · test: tools/docker/first-show-check.sh (R14 AC4)
  - AC5 Owner's phone, Lino selected, reboot, unlock, tap a text field in any app → the keyboard appears · manual: owner's answer recorded in Result (device behavior, not automatable from this host)

<!--
Living truth for one capability, in docs/specs/<capability>/spec.md.
The tracker applies each done change's delta here. Ids never change or get reused;
(NNN) is the change that introduced or last modified the requirement.
-->
