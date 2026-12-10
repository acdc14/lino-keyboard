# 005 Editing · editing · M

Goal: Symbols and numbers, accents by long-press, auto-capitalization and double space → period, so everyday Spanish and English text needs no app switching.
Depends on: typing/R2, typing/R3, typing/R4, typing/R10
Out of scope: settings toggles for these features (008; until then each uses its default), field-type layouts (007), cursor and delete gestures (014).
Verify: local (needs: KVM emulator)

## Requirements
ADDED editing/R1 Symbols layer: a `?123` key in the letters bottom row opens symbols page 1 (digits row, common punctuation and the language's currency: € for es, $ for en; es adds ¿ ¡); a `=\<` key opens page 2 (other symbols, both currencies); `ABC` returns to letters. Pages are layout data per language.
- AC1 `?123`, "1", `ABC`, "a" → "1a" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SymbolsLayerTest.kt "symbols layer round trip"
- AC2 es page 1 → contains "¿", "¡" and "€" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "es symbols page has spanish marks"

ADDED editing/R2 Long-press alternatives: holding a key for the long-press delay (default normal, 300 ms) opens a popup with the key's alternatives from the layout data, first one preselected; sliding selects; lift commits the selected one; lift outside the popup commits nothing. es and en share the accent sets (á à ä â, é è ë ê, í ï ì î, ó ò ö ô, ú ü ù û, ñ, ç) and punctuation sets (period → , ; : ! ? ' " - …; "?" → ¿; "!" → ¡).
- AC1 Hold "e", lift → "é" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "lift commits preselected alternative"
- AC2 Hold "u", slide to "ü", lift → "ü" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "slide selects alternative"
- AC3 Hold "e", slide out of the popup, lift → nothing committed · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "lift outside cancels"
- AC4 TalkBack: long-click action on the "e" node → alternatives exposed as labeled nodes; clicking "é" commits it · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "alternatives reachable by long click"
- AC5 Long-press popup at 360 dp, light and dark, a key at each screen edge → fully visible · manual: captures in `.evidence/005/`
- AC6 Alternatives that don't fit one row at 360 dp (e.g. the period's 10) → the popup wraps into rows, each item ≥ 32 × 48 dp, fully on screen; sliding selects across rows · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "long popup wraps into rows"

ADDED editing/R3 Auto-capitalization (default on): shift turns on automatically where the field's input type asks for it (`InputConnection.getCursorCapsMode` with the field's caps flags): at field start and after sentence end for sentence caps, after spaces for word caps, always for character caps. Fields without caps flags never auto-capitalize. A manual shift tap overrides it for the next letter.
- AC1 Sentence-caps field, empty → shift on; type "hola. " → shift on again · test: app/src/test/kotlin/io/github/acdc14/lino/ime/AutoCapsTest.kt "sentence caps"
- AC2 Field without caps flags → shift stays off at start · test: app/src/test/kotlin/io/github/acdc14/lino/ime/AutoCapsTest.kt "no caps flag no auto caps"
- AC3 Auto shift on, user taps shift → next letter lowercase · test: app/src/test/kotlin/io/github/acdc14/lino/ime/AutoCapsTest.kt "manual shift overrides"

ADDED editing/R4 Double space → period (default on): a second space within the system double-tap timeout, right after a letter or digit, replaces the first space with ". " and auto-capitalization re-evaluates. Never in password, email, URL, number or phone fields.
- AC1 "hola" + space + space → "hola. " and shift on (sentence-caps field) · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "double space inserts period"
- AC2 Second space after the timeout (injected clock) → "hola  " · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "slow double space does nothing"
- AC3 "hola." + space + space → no extra period · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "no period after punctuation"
- AC4 Email field → "a" + space + space → "a  " · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "off in email fields"

## Lenses
security ✗ reuses typing/R1's EditorInfo handling · ui ✓ new layer, popups · data ✗ · performance ✓ typing path · ops ✗ · testing ✓

## Assumptions
- Long-press delay: short 200 · normal 300 · long 500 ms, named constants; 008 exposes the choice.
- No hint marks on keys with alternatives (cleaner Lino look); discoverable through the popup.
- Number hints on the top row (q → 1) are not included; digits are on `?123` and the number row option (008).
- ui: motion → long-press popup appears without animation (theme/R7).
- es and en share accent and punctuation sets (users type in both).

## Plan
1. Layout format: layers (letters, symbols 1, symbols 2) and long-press lists; es/en data.
2. `ime/`: layer state, long-press controller (injected clock), auto-caps, double-space rule.
3. Accessibility for popup alternatives.
- Tests: as listed.
- Risks: long-press timing vs rollover (R4 of typing) needs care.

## Result
Pending.
