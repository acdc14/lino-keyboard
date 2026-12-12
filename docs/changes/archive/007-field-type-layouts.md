# 007 Field-type layouts · field-layouts · M

Goal: The keyboard adapts to the field: number and phone pads, email and URL keys, and a private mode for passwords.
Depends on: typing/R1, typing/R2, editing/R1, editing/R3, editing/R4
Out of scope: suggestion strip and learning themselves (011, 013, which obey the policy defined here), settings (008).
Verify: local (needs: KVM emulator)

## Requirements
ADDED field-layouts/R1 Field policy, computed from `EditorInfo` by pure domain code: layout kind (text, number, phone, email, URL, password, numeric password), and flags suggestions, learning, auto-caps, double-space period, emoji key, key press popup. Password variations (text, visible, web, number), email, URL and `IME_FLAG_NO_PERSONALIZED_LEARNING` turn learning off; passwords, number, phone, datetime and `TYPE_TEXT_FLAG_NO_SUGGESTIONS` turn suggestions off. Datetime fields use the number layout with `/ : -`. Unknown or malformed values → text with defaults.
- AC1 Table of input types and flags (one row per kind, plus no-suggestions and no-personalized-learning) → expected policy · test: app/src/test/kotlin/io/github/acdc14/lino/field/FieldPolicyTest.kt "policy per input type"
- AC2 Unknown class bits → text policy · test: app/src/test/kotlin/io/github/acdc14/lino/field/FieldPolicyTest.kt "unknown input type is text"

ADDED field-layouts/R2 Number pad: 1–9, 0, delete, Enter; `-` when signed; `.` when decimal; no letters.
- AC1 Number field signed decimal → pad has "-" and "."; plain number → neither · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "number pad keys follow flags"
- AC2 E2E: focus the host's number field → number pad shown; tap "4", "2" → field "42" · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/FieldLayoutsE2ETest.kt "number field shows number pad"

ADDED field-layouts/R3 Phone pad: 1–9, `*`, 0, `#`, delete, Enter; long-press 0 → `+`; a symbols key gives `( ) - , ; /`.
- AC1 Phone field → phone pad; long-press "0" → "+" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "phone pad"

ADDED field-layouts/R4 Email and URL: letters layout of the active language; email puts `@` and `.` in the bottom row, URL puts `/` and `.`; no auto-caps, no double-space period.
- AC1 Email field → bottom row has "@" and "."; shift off at start · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "email layout"
- AC2 URL field → bottom row has "/" and "." · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "url layout"

ADDED field-layouts/R5 Password: letters layout (number pad for numeric passwords), no suggestions, no learning, no auto-caps, no double-space period, no emoji key, no key press popup.
- AC1 Password field → policy suggestions off, learning off, popup off; pressing "a" shows no popup · test: app/src/test/kotlin/io/github/acdc14/lino/field/PasswordFieldTest.kt "password field is private"
- AC2 Numeric password → number pad · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "numeric password uses number pad"

ADDED field-layouts/R6 Moving focus to another field swaps the layout before the keyboard's next frame; no stale layout is drawn.
- AC1 Text field then number field → first frame after the switch is the number pad · test: app/src/test/kotlin/io/github/acdc14/lino/ime/FieldSwitchTest.kt "layout swaps on field change"
- AC2 Each field kind at 360 dp, light and dark → no clipping, keys ≥ 32 × 48 dp hit area · manual: captures in `.evidence/007/`

## Security
- `EditorInfo` is untrusted: allowlist mapping, text fallback (R1 AC2).
- Password and no-personalized-learning fields never feed suggestions or learning (policy consumed by 011 and 013; their own ACs test it end to end).
- No key press popup in password fields: shoulder-surfing.

## Lenses
security ✓ untrusted EditorInfo, password privacy · ui ✓ new pads · data ✗ · performance ✓ keyboard shown < 150 ms per field kind · ops ✗ · testing ✓

## Assumptions
- Datetime fields → number layout with `/ : -` (not in the owner's list; closest fit).
- Decimal key emits `.` (what Android's number fields accept).
- Phone pad shows no letter hints under digits.
- Password: no key press popup and no emoji key (privacy first, `decisions.md`); the popup setting (008) doesn't override it.
- Email and URL fields turn learning off (addresses aren't vocabulary).
- Pad arrangement (owner, 2026-12-11): 4-column grid with the digits always in place and a right column (delete on top, symbols, Enter at the bottom); a slot whose symbol the field doesn't accept stays empty and inactive (`spacer` key). Number: `1 2 3 ⌫` / `4 5 6 -` / `7 8 9 .` / `· 0 · ⏎`; datetime uses the slots for `/ : -`. Phone, same grid: `1 2 3 ⌫` / `4 5 6 ( )-` / `7 8 9 ·` / `* 0 # ⏎`; its symbols page keeps the grid, with a `123` key back.
- `@` only on the email layout (R4); number fields reject it (owner, 2026-12-11).

## Plan
1. `field/FieldPolicy` (pure) and its table test.
2. Number, phone layouts as data; email/URL bottom-row variants; password handling.
3. Wire the policy into the service on `onStartInputView`; E2E number field.
- Tests: as listed.

## Result
- Build: R1–R6 implemented; unit tests for every test AC pass; `.setout/run-check.sh` OK.
  - `field/FieldPolicy` (pure, `InputType`/`EditorInfo` constants only): kind + flags from `inputType` and `imeOptions`; `FieldInfo` keeps the Enter action and carries the policy (caps mode and double-space period now come from it).
  - Pads in `assets/pads/` (`number`, `datetime`, `phone`), parsed by `LayoutParser.parsePad`; `layout/FieldLayouts` picks letters, the email/URL variant (comma → `@` / `/`) or a pad, and keeps each result. New `spacer` key type: not placed, so not drawn, not touchable and not read by TalkBack (`keyAt` returns -1 in its slot).
  - Phone symbols page: `( ) - , ; /`, a `123` key back (TalkBack "Numbers", new string `KEY_DIGITS` in en and es), and `* 0 # ⏎` kept in the bottom row.
  - Password: `KeyboardView.pressPopups` off from the policy; long-press alternatives still work.
  - `onStartInputView` resets the page to the first one when the layout changes. 005's double-space test no longer types on number and phone fields (pads have no space bar); it checks the policy and the missing space bar instead.
- Verify (local, KVM reference AVD 360 dp):
  - `tools/e2e.sh`: E2E OK, 7 tests, `FieldLayoutsE2ETest` included (R2 AC2).
  - R6 AC2: every kind (text, number, number signed+decimal, datetime, phone, phone symbols, email, URL, password, numeric password), light and dark, from `KeyboardView` at 360 dp: `.evidence/007/robo-*.png`; same keyboard height (283 dp) for all, smallest hit area 36 × 54 dp on letters, 90 × 54 dp on pads. On the emulator, text/number/phone/email/URL/password fields of the test host, light and dark: `.evidence/007/emu-*.png`.
  - Performance: `dumpsys gfxinfo` over 30 field switches (text, number, phone, email, password, URL, ×5; app and keyboard, same package, software GPU swiftshader): frames p50 16 ms, p90 34 ms, p99 48 ms, all under the 150 ms budget; the GPU p95 of 4950 ms is one emulator stall, not repeated in the frame times. Layouts are built once per kind and language, then cached.
  - Security: osv-scanner (pinned, `tools/osv-scan.sh`): no issues.
- Security review: `/security-review` on the branch diff: no findings (EditorInfo allowlist with text fallback; password and no-personalized-learning policy; popup flag reset on every show; pad names are constants, no path from untrusted input; logs carry pad names and error codes only).
- Review:
  - security CONCERNS: every Security bullet met, FieldPolicyTest and PasswordFieldTest pass; the only gap was the missing `Security review:` line, added above.
  - ui PASS: captures match the owner's 4-column grid; R6 AC2 holds (283 dp everywhere, ≥ 36 × 54 dp letters, ≥ 90 × 54 dp pads); `@`/`/` on email/URL; `KEY_DIGITS` in en and es; spacers not exposed. Note: `( )-` and `123` labels render small next to the digits.
  - performance PASS: `onStartInputView` work is cached; no new allocations in draw/touch; the first use of a pad reads one small asset on the main thread, same as language layouts, no jank measured.
  - testing PASS: every test AC has its test (the E2E method is `numberFieldShowsNumberPad`); R1 AC1 break (no-personalized-learning ignored) caught by `FieldPolicyTest`, R2 AC1 break (`-` kept when unsigned) caught by `FieldLayoutsTest`.
