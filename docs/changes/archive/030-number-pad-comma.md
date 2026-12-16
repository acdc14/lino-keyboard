# 030 Number pad comma · field-layouts · S

Goal: The number pad offers `,` as well as `.` in every number field (except numeric passwords), so apps that take `,` as the decimal separator (payments, banking) can get one.
Depends on: field-layouts/R1, field-layouts/R2 (007)
Out of scope: rewriting a separator the field rejects (e.g. turning `,` into `.`); thousands separators; locale-dependent pads; the phone and date/time pads; long-press digits on the letters when the number row is off, emoji recents and sizes, symbols-layer key height (other owner notes, own changes); field policy flags other than the number pad's keys.
Verify: local (needs: KVM emulator for the E2E and captures)

Escaped defect: spec gap in 007 (owner report, URGENT, 2026-12-15). field-layouts/R2 took `.` as the only decimal separator and tied it to `TYPE_NUMBER_FLAG_DECIMAL`; comma-decimal locales (es) and apps that read a plain number field themselves never got `,`.

## Requirements
MODIFIED field-layouts/R2 Number pad: 1–9, 0, delete, Enter, `,` and `.`; `-` when signed; no letters. Numeric passwords show digits, delete and Enter only. The keys come from `assets/pads/number.json` (data, no per-language code); a hidden key leaves its slot empty so the digits never move; bottom row `, 0 .`, the right column's third slot empty. (007, 030)
- AC1 Plain number, decimal, signed, and signed decimal fields → each pad has "," and "."; "-" only on the signed ones; digits keep their positions in every variant · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "number pad keys follow flags"
- AC2 Plain number field: tap "4", ",", "5", ".", "0" → the editor receives "4,5.0" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "number pad types comma and point"
- AC3 Numeric password field → digits only: no ",", "." or "-"; their slots take no touch · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "numeric password uses number pad"
- AC4 Number pad with the comma at 360 dp, every row pitch → every key ≥ 32 dp wide and ≥ the pitch's minimum hit height · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "pads meet minimum size"
- AC5 E2E: focus the host's number field (plain `TYPE_CLASS_NUMBER` EditText) → number pad with ","; tap "4", ",", "2" → field "42" (the platform filter drops the comma), keyboard still shown · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/FieldLayoutsE2ETest.kt "number field shows number pad"
- AC6 Number pad at 360 dp, light and dark, plain and signed → comma key drawn like the other character keys, nothing clipped · manual: captures in `.evidence/030/`

## Mockup
```
┌──────┬──────┬──────┬──────┐
│  1   │  2   │  3   │  ⌫   │
│  4   │  5   │  6   │  -   │  ← "-" only when signed (else empty slot)
│  7   │  8   │  9   │      │  ← empty slot ("." moved down)
│  ,   │  0   │  .   │  ⏎   │  ← separators either side of 0
└──────┴──────┴──────┴──────┘
```

## Lenses
security ✗ (EditorInfo is read as before, no new input or permission) · ui ✓ number pad keys · data ✗ · performance ✗ · ops ✗ · testing ✓

## Decisions for the owner
- [!] Which separators: (a, recommended) both `,` and `.` on every number pad; (b) one separator by keyboard language (es `,`, en `.`). (a) needs no language data and works when the app's locale differs from the keyboard's; (b) saves one key but fails in apps whose parser expects the other one. → (a), owner 2026-12-15
- [!] Which fields: (a, recommended) every number field except numeric passwords, decimal flag or not; (b) only fields with `TYPE_NUMBER_FLAG_DECIMAL`. Many amount fields declare a plain number field and parse the text themselves (e.g. Compose `KeyboardType.Number` and web `inputmode="numeric"` send no decimal flag), so (b) misses them. → (a), owner 2026-12-15
- [!] Comma position: (a, recommended) the empty slot left of 0 (layout and key sizes unchanged, `.` stays where it is); (b) bottom row `, 0 .` with `.` moved from the right column. → (b), owner 2026-12-15

## Assumptions
- Offering a character the field doesn't accept is harmless: a platform `EditText` with a number input type uses a `DigitsKeyListener`, and `TextView` adds a key listener that is an `InputFilter` to its filters, so committed text it doesn't accept is dropped (AOSP `TextView.setFilters`, `NumberKeyListener.filter`). Fields without a filter (Compose, WebView, custom views) receive the character and validate it themselves. Not confirmed against a live device yet → AC5 confirms it for the platform field; Verify also records what a decimal `EditText` accepts on the emulator in en and es locales (since API 26 `DigitsKeyListener` can be locale-aware; which separator a decimal field accepts depends on the app).
- Screens and states (ui) → none new; the pad keeps its loading and fallback behavior (missing pad → letters, 007).
- Components (ui) → existing character key; no new component or token.
- Dense surfaces (ui) → fixed 4 × 4 grid, no popup; position is the `[!]` above.
- Copy and accessibility (ui) → `,` and `.` keep the character keys' TalkBack labels from 007/029; no new translation keys. Min target from the design system (≥ 32 × 48 dp, AC4).
- Motion (ui) → none: a static key, press popup as on other pad keys.
- Test level (testing) → unit for the pad keys (AC1–AC4), E2E for the platform filter (AC5), captures for the look (AC6). Regression test: AC1 fails on the parent commit (no "," on any pad).
- `FieldPolicy.decimal` no longer selects keys; the build removes it if nothing else reads it.

## Plan
1. `app/src/main/assets/pads/number.json`: `,` in row 4's left slot.
2. `layout/FieldLayouts.kt` `numberPad`: `,` and `.` always on, `-` when signed; numeric password hides all three. Update the KDoc (field-layouts/R2).
3. `field/FieldPolicy.kt`: drop or keep `decimal` per Assumptions; KDoc.
4. Tests: `FieldLayoutsTest` AC1–AC4; `FieldLayoutsE2ETest` AC5.
5. Verify on the emulator: E2E, captures for AC6, and a note in Result on what a decimal `EditText` accepts in en and es.
- Risks: an E2E or capture test that counts the pad's keys or expects the left slot empty.

## Result
- Owner decision: separators (a) both `,` and `.`; fields (a) every number field except numeric passwords; position (b) bottom row `, 0 .` · session 2026-12-15, PR #41 `spec-approved`
- Build: `,` `0` `.` bottom row in `pads/number.json`; `numberPad` shows `,` `.` on every number pad, hides them on numeric passwords; `FieldPolicy.decimal` removed (unused); debug host gained `field_decimal` (signed decimal) for Verify. Check: OK.
- Verify: full E2E on the reference emulator (API 36, 360 dp, en-US): 18/19, `FieldLayoutsE2ETest` OK (AC5: "4,2" → "42"); the one failure is `LearningE2ETest.manualAddFromStrip`, known flaky on `main` (028 Result), unrelated. `NumberPadCaptureE2ETest` (`-e captures true`): OK, 4 captures in `.evidence/030/` (AC6).
- Verify, platform filter (en-US): plain number field keeps "12" from "1,2.5"; signed decimal field keeps "12.5" (comma dropped). es-ES system locale not checked: which separator a decimal `EditText` accepts there depends on the app's key listener; apps that parse themselves get both.
- Review ui: PASS · captures at 360 dp light/dark show `, 0 .`, `-` only signed, separators styled like other character keys, nothing clipped.
- Review testing: PASS · breaking AC1 failed `FieldLayoutsTest` (AC1, AC2, AC3 lookups) and `FieldSwitchTest`'s pad key set (same AC); breaking AC3 failed only "numeric password uses number pad"; tree restored clean.

## Escape proposal (upstream, ui lens Escapes)
- 2026-12 · a number pad · the decimal separator was assumed to be `.` and gated on the field's decimal flag; comma-decimal locales and self-parsing fields got none · Spec question: locale-dependent characters (decimal and thousands separators, currency, date order) for every supported language.
