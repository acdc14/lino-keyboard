# field-layouts

- R1 Field policy, computed from `EditorInfo` by pure domain code: layout kind (text, number, phone, email, URL, password, numeric password), and flags suggestions, learning, auto-caps, double-space period, emoji key, key press popup. Password variations (text, visible, web, number), email, URL and `IME_FLAG_NO_PERSONALIZED_LEARNING` turn learning off; passwords, number, phone, datetime and `TYPE_TEXT_FLAG_NO_SUGGESTIONS` turn suggestions off. Datetime fields use the number layout with `/ : -`. Unknown or malformed values → text with defaults. (007)
  - AC1 Table of input types and flags (one row per kind, plus no-suggestions and no-personalized-learning) → expected policy · test: app/src/test/kotlin/io/github/acdc14/lino/field/FieldPolicyTest.kt "policy per input type"
  - AC2 Unknown class bits → text policy · test: app/src/test/kotlin/io/github/acdc14/lino/field/FieldPolicyTest.kt "unknown input type is text"
- R2 Number pad: 1–9, 0, delete, Enter; `-` when signed; `.` when decimal; no letters. (007)
  - AC1 Number field signed decimal → pad has "-" and "."; plain number → neither · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "number pad keys follow flags"
  - AC2 E2E: focus the host's number field → number pad shown; tap "4", "2" → field "42" · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/FieldLayoutsE2ETest.kt "number field shows number pad"
- R3 Phone pad: 1–9, `*`, 0, `#`, delete, Enter; long-press 0 → `+`; a symbols key gives `( ) - , ; /`. (007)
  - AC1 Phone field → phone pad; long-press "0" → "+" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "phone pad"
- R4 Email and URL: letters layout of the active language; email puts `@` and `.` in the bottom row, URL puts `/` and `.`; no auto-caps, no double-space period. (007)
  - AC1 Email field → bottom row has "@" and "."; shift off at start · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "email layout"
  - AC2 URL field → bottom row has "/" and "." · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "url layout"
- R5 Password: letters layout (number pad for numeric passwords), no suggestions, no learning, no auto-caps, no double-space period, no emoji key, no key press popup. (007)
  - AC1 Password field → policy suggestions off, learning off, popup off; pressing "a" shows no popup · test: app/src/test/kotlin/io/github/acdc14/lino/field/PasswordFieldTest.kt "password field is private"
  - AC2 Numeric password → number pad · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "numeric password uses number pad"
- R6 Moving focus to another field swaps the layout before the keyboard's next frame; no stale layout is drawn. (007)
  - AC1 Text field then number field → first frame after the switch is the number pad · test: app/src/test/kotlin/io/github/acdc14/lino/ime/FieldSwitchTest.kt "layout swaps on field change"
  - AC2 Each field kind at 360 dp, light and dark → no clipping, keys ≥ 32 × 48 dp hit area · manual: captures in `.evidence/007/`
