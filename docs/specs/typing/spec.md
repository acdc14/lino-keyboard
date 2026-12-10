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
- R11 Size and layout: at 360 dp width, every key's hit area ≥ 32 dp wide and ≥ 48 dp tall (normal row pitch 54 dp); key labels follow the system font scale up to a cap that keeps them inside the plate; the keyboard sits above the navigation bar inset; no fullscreen extract mode; landscape uses the same layout at the low row pitch. (003)
  - AC1 es and en at 360 dp → min hit area ≥ 32 × 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "hit areas meet minimum size"
  - AC2 Font scale 2.0 → every label's bounds inside its plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "labels capped inside keys"
  - AC3 Keyboard on the emulator, light and dark, es and en, gesture and 3-button navigation → nothing under the nav bar, no clipping · manual: captures in `.evidence/003/`
- R12 Performance design (toward product.md Quality; the numbers are measured in 016, perf/R4): layouts parsed once and cached; `onDraw` allocates nothing; the touch-down path (hit test, pressed state, feedback) does no IO and never waits on another thread. (003)
  - AC1 `onDraw` allocations → Lint `DrawAllocation` is an error and passes · test: app/lint.xml "DrawAllocation"
  - AC4 Keyboard shown 5 times → each layout file parsed once · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "layouts parsed once"
  - AC5 Tap a key while the layout store and any background work (fakes) are blocked → pressed state drawn and character committed without waiting · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "touch path never waits on background work"
- R13 Privacy: typed text is never logged or stored. (003)
  - AC1 Type "secreto" → no captured log line contains it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "typed text never logged"

<!--
Living truth for one capability, in docs/specs/<capability>/spec.md.
The tracker applies each done change's delta here. Ids never change or get reused;
(NNN) is the change that introduced or last modified the requirement.
-->
