# 003 Keyboard view and layouts · typing · M

Goal: A fast Canvas keyboard that types Spanish and English letters from layouts defined as data files.
Depends on: theme/R1, theme/R4, theme/R5, theme/R6, project/R4
Out of scope: shift, delete, Enter actions, key press popup, haptic and sound feedback and TalkBack (004; in 003 the shift, delete and Enter keys are drawn but inactive); symbols layer, long-press, auto-capitalization, double space (005); globe key and language switch (006, the active layout comes from the device language: es if Spanish, else en); field-type layouts (007); settings (008); emoji (009); suggestions (010, 011).
Verify: local (needs: KVM emulator)
Amended: 2026-12-10 by 016 (performance numbers measured once on the owner's phone in 016; only automatable design constraints stay here). Needs `spec-approved` again.

## Requirements
ADDED typing/R1 `InputMethodService` with one custom Canvas view drawing the whole keyboard; text goes through `InputConnection`. `EditorInfo` is untrusted: unknown or malformed values fall back to plain-text behavior.
- AC1 Tap "h", "o", "l", "a" in a text field → field contains "hola" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TypingTest.kt "taps commit characters"
- AC2 `EditorInfo` with an unknown input type and action → plain text layout, no crash · test: app/src/test/kotlin/io/github/acdc14/lino/ime/EditorInfoTest.kt "unknown editor info falls back to text"
- AC3 Type "hola mundo" on the emulator into the host's text field → field shows "hola mundo" · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/TypingE2ETest.kt "types text into a field"

ADDED typing/R2 Layout data format: one JSON file per language in `assets/layouts/` (rows of keys: type, label, output, shifted output, width weight, long-press list, accessibility label key). Validated on load (known key types, non-empty rows, widths > 0, required fields); an invalid file is skipped and logged, en is the fallback. Adding a language = a layout file plus its `LANGUAGE_NAME` string, no code changes.
- AC1 A fixture layout for a test language in test assets → loads and renders without code changes · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "new layout file is discovered"
- AC2 Layout with an unknown key type or empty row → rejected, en used · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "invalid layout is rejected"
- AC3 Every bundled layout file → at 360 dp every key's hit area ≥ 32 × 48 dp (R11), checked by the build's tests over all files in `assets/layouts/`; a layout that needs more keys per row moves letters to long-press instead · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "every bundled layout meets minimum key size"

ADDED typing/R3 Layouts es and en: QWERTY letter rows; es has ñ at the end of the second row; third row shift, letters, delete; bottom row comma, space, period, Enter. Keys from later changes (`?123`, emoji, globe) are added with them; space stays the widest key.
- AC1 es layout → second row ends with "ñ"; en layout → no "ñ" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "es has enye and en does not"

ADDED typing/R4 Touch: pressed state drawn on touch down; the character commits on lift. Hit areas tile the keyboard (a touch in a gap goes to the nearest key). Sliding off a key before lift commits nothing. A second finger down commits the first key immediately (fast rollover).
- AC1 Touch in the gap between two keys → nearest key commits · test: app/src/test/kotlin/io/github/acdc14/lino/layout/HitTestTest.kt "gap touch goes to nearest key"
- AC2 Second key down while the first is held → first commits before the second · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "rollover commits first key"
- AC3 Down on a key, slide outside the keyboard, lift → nothing committed · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "slide off cancels"

ADDED typing/R11 Size and layout: at 360 dp width, every key's hit area ≥ 32 dp wide and ≥ 48 dp tall (normal row pitch 54 dp); key labels follow the system font scale up to a cap that keeps them inside the plate; the keyboard sits above the navigation bar inset; no fullscreen extract mode; landscape uses the same layout at the low row pitch.
- AC1 es and en at 360 dp → min hit area ≥ 32 × 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "hit areas meet minimum size"
- AC2 Font scale 2.0 → every label's bounds inside its plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "labels capped inside keys"
- AC3 Keyboard on the emulator, light and dark, es and en, gesture and 3-button navigation → nothing under the nav bar, no clipping · manual: captures in `.evidence/003/`

ADDED typing/R12 Performance design (toward product.md Quality; the numbers are measured in 016, perf/R4): layouts parsed once and cached; `onDraw` allocates nothing; the touch-down path (hit test, pressed state, feedback) does no IO and never waits on another thread.
- AC1 `onDraw` allocations → Lint `DrawAllocation` is an error and passes · test: app/lint.xml "DrawAllocation"
- AC4 Keyboard shown 5 times → each layout file parsed once · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "layouts parsed once"
- AC5 Tap a key while the layout store and any background work (fakes) are blocked → pressed state drawn and character committed without waiting · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "touch path never waits on background work"

ADDED typing/R13 Privacy: typed text is never logged or stored.
- AC1 Type "secreto" → no captured log line contains it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "typed text never logged"

## Security
- `EditorInfo` (input type, flags, action) is untrusted: allowlist of known values, fallback to text (R1 AC2).
- Typed text never written to logs or storage (R13).
- Layout files are bundled assets, validated on load (R2).

## Mockup
es, 360 dp, normal height (final bottom row after 005, 006, 009: `?123` `,` emoji globe space `.` Enter):
```
 q  w  e  r  t  y  u  i  o  p
 a  s  d  f  g  h  j  k  l  ñ
 ⇧   z  x  c  v  b  n  m   ⌫
 ,   [        space      ]  .  ⏎
```

## Lenses
security ✓ untrusted EditorInfo, no logging of typed text · ui ✓ keyboard view · data ✗ · performance ✓ typing path design constraints (numbers in 016) · ops ✗ · testing ✓

## Assumptions
- ui: states → the keyboard has no loading or error state the user sees; an invalid layout falls back to en.
- ui: accessibility → common mode with the key-size exception (`decisions.md`); hit area includes the gap share. TalkBack lands in 004 (split approved by the owner).
- performance: frame, timing and size targets are measured on the owner's phone in 016 (owner, 2026-12-10); this change keeps the design constraints that make them reachable.
- Landscape uses the low row pitch; no extract mode.

## Plan
1. `layout/`: JSON schema, parser, validator, repository, geometry and hit testing.
2. `ime/`: service, keyboard view, touch handling, rollover.
3. Layout files es/en.
4. E2E typing test.
- Tests: as listed; Robolectric for service and view; E2E for R1 AC3.

## Result
- Built: `layout/` (format in `docs/layouts.md`, parser with allowlist validation, repository parsing each file once, geometry with tiling hit areas), `ime/` (`KeyboardView` on Canvas, `TouchTracker` with rollover and slide-off cancel, `FieldInfo` allowlist), layouts `es`/`en`; Lint `DrawAllocation` set to error.
- Check: `.setout/run-check.sh` OK (ktlint, Lint, unit tests debug and release; 54 tests).
- E2E: `tools/e2e.sh` OK (2 tests; `TypingE2ETest` types "hola mundo" into the host field on the reference AVD). The Docker emulator reports a hardware QWERTY keyboard, so `tools/docker/e2e-device.sh` now sets `show_ime_with_hard_keyboard`; `TestHostActivity` focuses its text field and shows the keyboard on start.
- R11 AC3 captures (reference AVD, 360 dp): `.evidence/003/{en,es}-{light,dark}-{gestural,threebutton}.png` and `es-light-threebutton-landscape.png`; keys sit above the navigation bar in both modes, nothing clipped.
- Shift, delete and Enter are drawn but inactive (004); the space key has no label until 006.
- Fix after review (47af5f3): the view reads the navigation-bar inset on attach too (first show had the gesture pill over the bottom row), and redraws only when a touch changes the pressed keys. `InsetsTest` added; captures retaken after it.
- Review security: CONCERNS (PrivacyTest checked only whole strings → now asserts no log at all while typing; fixed)
- Review performance: CONCERNS (invalidate on every touch event → fixed; first-show layout parse on the main thread, ~1 ms per file, left for 016's warm-up)
- Review ui: FAIL → PASS (gesture pill over the bottom row on first show → fixed in 47af5f3; polish left: the dark theme's Enter glyph reads muted though it meets 4.5:1, and comma/period look small)
- Review testing: CONCERNS (8/10 mutations caught; shrink-to-fit path untested → `wide labels shrink to fit their key` added; the attach-time inset read has no unit test because Robolectric doesn't simulate root window insets, covered by the captures)
- Security review: `/security-review` on the 003 diff, no findings.
