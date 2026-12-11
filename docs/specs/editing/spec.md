# editing

- R1 Symbols layer: a `?123` key in the letters bottom row opens symbols page 1 (digits row, common punctuation and the language's currency: € for es, $ for en; es adds ¿ ¡); a `=\<` key opens page 2 (other symbols, both currencies); `ABC` returns to letters. Pages are layout data per language. (005)
  - AC1 `?123`, "1", `ABC`, "a" → "1a" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SymbolsLayerTest.kt "symbols layer round trip"
  - AC2 es page 1 → contains "¿", "¡" and "€" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "es symbols page has spanish marks"
- R2 Long-press alternatives: holding a key for the long-press delay (default normal, 300 ms) opens a popup with the key's alternatives from the layout data, first one preselected, at most 5 items per row (more wrap into rows above, the first row next to the key); sliding selects; lift commits the selected one; lift outside the popup commits nothing. es and en share the accent sets (á à ä â, é è ë ê, í ï ì î, ó ò ö ô, ú ü ù û, ñ, ç) and punctuation sets (period → , ; : ! ? ' " - …; "?" → ¿; "!" → ¡). (005)
  - AC1 Hold "e", lift → "é" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "lift commits preselected alternative"
  - AC2 Hold "u", slide to "ü", lift → "ü" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "slide selects alternative"
  - AC3 Hold "e", slide out of the popup, lift → nothing committed · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "lift outside cancels"
  - AC4 TalkBack: long-click action on the "e" node → alternatives exposed as labeled nodes; clicking "é" commits it · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "alternatives reachable by long click"
  - AC5 Long-press popup at 360 dp, light and dark, a key at each screen edge → fully visible · manual: captures in `.evidence/005/`
  - AC6 Alternatives that don't fit one row at 360 dp (e.g. the period's 10) → the popup wraps into rows, each item ≥ 32 × 48 dp, fully on screen; sliding selects across rows · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "long popup wraps into rows"
  - AC7 Hold "." (9 alternatives) at 360 dp → 2 rows of 5 and 4, the row of 5 next to the key, fully on screen · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "popup rows hold at most five items"
- R3 Auto-capitalization (default on): shift turns on automatically where the field's input type asks for it (`InputConnection.getCursorCapsMode` with the field's caps flags): at field start and after sentence end for sentence caps, after spaces for word caps, always for character caps. Fields without caps flags never auto-capitalize. A manual shift tap overrides it for the next letter. (005)
  - AC1 Sentence-caps field, empty → shift on; type "hola. " → shift on again · test: app/src/test/kotlin/io/github/acdc14/lino/ime/AutoCapsTest.kt "sentence caps"
  - AC2 Field without caps flags → shift stays off at start · test: app/src/test/kotlin/io/github/acdc14/lino/ime/AutoCapsTest.kt "no caps flag no auto caps"
  - AC3 Auto shift on, user taps shift → next letter lowercase · test: app/src/test/kotlin/io/github/acdc14/lino/ime/AutoCapsTest.kt "manual shift overrides"
- R4 Double space → period (default on): a second space within the system double-tap timeout, right after a letter or digit, replaces the first space with ". " and auto-capitalization re-evaluates. Never in password, email, URL, number or phone fields. (005)
  - AC1 "hola" + space + space → "hola. " and shift on (sentence-caps field) · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "double space inserts period"
  - AC2 Second space after the timeout (injected clock) → "hola  " · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "slow double space does nothing"
  - AC3 "hola." + space + space → no extra period · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "no period after punctuation"
  - AC4 Email field → "a" + space + space → "a  " · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "off in email fields"

<!--
Living truth for one capability, in docs/specs/<capability>/spec.md.
The tracker applies each done change's delta here. Ids never change or get reused;
(NNN) is the change that introduced or last modified the requirement.
-->
