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

## Plan
1. `field/FieldPolicy` (pure) and its table test.
2. Number, phone layouts as data; email/URL bottom-row variants; password handling.
3. Wire the policy into the service on `onStartInputView`; E2E number field.
- Tests: as listed.

## Result
Pending.
