# 025 Number row style · theme · S

Goal: Draw the optional number row (settings/R4) as a flat strip, digits without key plates on a band of its own tone and a bit smaller than letter labels, so it reads as a row of shortcuts rather than part of the letter keyboard.
Depends on: settings/R4 (008, 024), theme/R1, theme/R6 (002, 024)
Out of scope: what the number row contains and does (same digits, tap, long-press, sound, vibration, press popup, TalkBack labels); the numeric, date/time and phone pads (field-layouts, 007); the symbol pages (?123 and more symbols), whose digits row keeps its key plates; row pitch values and hit areas (024); the settings switch and its copy; new palettes.
Verify: local (needs: KVM emulator for captures)

## Requirements
MODIFIED theme/R1 Token set: color roles (keyboard background, key, function key, key pressed, function key pressed, text, secondary text, accent, accent pressed, on accent, popup surface, app background, card, number row, number row pressed), type (key label, key label small, number row label, popup label, strip text; settings on the M3 type scale with system serif headings), spacing scale (4 dp base), radius (key 7 dp, popup, card), elevation (popup, card), row pitch (low 44 · normal 48 · high 54 dp; plate = pitch − 6 dp gap, hit area = full pitch), motion (short 150 · medium 250 · long 400 ms; standard, enter, exit easings). Recorded in `docs/design-system.md`.
- AC1 Every palette, light and dark, and the dynamic mapping → defines every color role, `numberRow` and `numberRowPressed` included · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaletteTest.kt "every palette defines every token"
- AC2, AC3 unchanged.
- AC4 Number row label token → 18 sp, smaller than key label (22 sp) and larger than strip text (16 sp), following the system font scale up to the same 1.3× cap · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaintSetTest.kt "number row label is smaller than key label"

MODIFIED theme/R6 Components with states, drawn from tokens and documented in `design-system.md`: key plate (normal, pressed, function, action/accent, shift on, caps lock), number row strip (band, digit normal, digit pressed), key press popup, long-press popup (item normal, selected), suggestion item (normal, pressed, highlighted), emoji cell (normal, pressed), panel tab (selected, unselected), linen weave background; settings: M3 list item with switch, single-choice dialog, palette swatch (selected shows a check mark), section header. Shift on and caps lock differ by shape, not color alone. A debug-only gallery activity renders every component and state for each palette and mode.
- AC1 Gallery at 360 dp, every palette, light and dark → states distinguishable (number row strip next to a letter row: band, digit normal and pressed), weave barely visible, no clipping · manual: captures in `.evidence/025/gallery/`
- AC2, AC3 unchanged.

ADDED theme/R9 Number row strip: when the number row is on (settings/R4), its row is drawn as one band across the keyboard's full width, from the keyboard's top edge to the bottom of the row's pitch, filled with the number row color and without the linen weave; its digits have no key plate and no bottom edge, use the number row label size and the text color, and are centered where the plate would be. A pressed digit shows a rounded fill (key radius) in the number row pressed color over its plate area. The band's tone differs slightly from the keyboard background (luminance ratio 1.05–1.25) and the pressed fill stands out from the band (≥ 1.2); text meets 4.5:1 on both. The row keeps the selected row pitch (theme/R1; normal in landscape) and its hit areas (settings/R4 AC5). Letter rows, the symbol pages and the pads draw as before.
- AC1 Letters with the number row on, at each pitch (low, normal, high) → the first row's keys draw no plate and the band covers x 0…width, y keyboard top…first row bottom; the second row's keys still draw plates · test: app/src/test/kotlin/io/github/acdc14/lino/ime/NumberRowStyleTest.kt "number row draws a band without plates"
- AC2 Pressing a digit → its plate area shows the number row pressed color; releasing → band color again · test: app/src/test/kotlin/io/github/acdc14/lino/ime/NumberRowStyleTest.kt "pressed digit shows pressed fill"
- AC3 Number row off; symbols page with the number row on; number pad, phone and date/time pads → no band, every key drawn on its plate as before · test: app/src/test/kotlin/io/github/acdc14/lino/ime/NumberRowStyleTest.kt "band only on the letters number row"
- AC4 Every palette, light and dark, and the dynamic mapping (Robolectric defaults and the two fixtures) → text on number row and on number row pressed ≥ 4.5:1; number row vs keyboard background 1.05–1.25; number row pressed vs number row ≥ 1.2 · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ContrastTest.kt "number row tones meet contrast and difference"
- AC5 Number row on at each pitch, portrait and landscape, at 360 dp → the number row's pitch equals the letter rows' pitch; hit height ≥ the pitch's `minHitDp`; digit labels inside their plate area at font scale 1.0 and 2.0 · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "number row keeps row pitch and minimum size"
- AC6 Tap, long-press and TalkBack on the number row, before and after this change → same committed digit, same long-press alternatives, same feedback calls and the same accessibility labels and bounds · test: app/src/test/kotlin/io/github/acdc14/lino/ime/NumberRowStyleTest.kt "number row behavior unchanged"
- AC7 Keyboard with the number row on at 360 dp, Lino light and dark, each height (low, normal, high) and landscape → the digits read as a strip apart from the letter keys, band tone subtle, nothing clipped · manual: captures in `.evidence/025/`

## Mockup
```
┌──────────────────────────────────────┐  ← band: number row color, no weave
│ 1   2   3   4   5   6   7   8   9   0│    digits 18 sp, no plates
├──────────────────────────────────────┤  ← keyboard background + weave
│[q] [w] [e] [r] [t] [y] [u] [i] [o] [p]│    letter plates as today
│  [a] [s] [d] [f] [g] [h] [j] [k] [l]  │
│ ...                                    │
```

## Lenses
security ✗ no permissions, personal data, input or network · ui ✓ new component look, two color roles and a type token in every palette · data ✗ palette JSON is a bundled asset; preferences and their schema unchanged · performance ✗ one band fill per frame with paints prebuilt in `PaintSet` (theme/R5), nothing allocated in `onDraw` · ops ✗ · testing ✓

## Assumptions
- Owner decision (2026-12-11), option A: flat strip, digits without plates, band tone slightly different from the keyboard background, smaller digits, row pitch as the other rows, behavior unchanged; only the number row above the letters. A requirement change, not an escaped defect.
- Direction of the band's tone (owner, 2026-12-11, recommended answer): slightly darker than the keyboard background in light mode (a recessed strip, away from the light key plates) and slightly lighter in dark mode (dark palettes such as Graphite, #0E0E0E, can't go perceptibly darker). Values are tuned per palette in Build within the R9 ranges and shown to the owner in the captures before merging.
- Digit size (owner, 2026-12-11, recommended answer): a new token, number row label 18 sp (key label 22, strip text 16). Alternative: reuse strip text 16 sp (no new token, but closer to suggestion text).
- Color roles: two new roles, `numberRow` and `numberRowPressed`, in every palette file, light and dark, and in the dynamic mapping (proposed shades: light neutral2 200 / pressed neutral2 300; dark neutral1 800 / pressed neutral2 700; adjusted if AC4 fails). A pressed role is needed because the existing key pressed color sits within 1.03:1 of a darker light-mode band. Palette files missing them become invalid (theme/R2); every shipped palette is updated in this change and no other palette files exist.
- The band has no linen weave: "flat strip" keeps the signature texture on the letter area only.
- ui: screens and states → none new; states are the strip's normal and pressed digits. Components → the design system gains the number row strip (design-system.md Components, Tokens, Contrast pairs). Motion → none: presses show in the same frame like key plates (theme/R7). Copy → none. Navigation, forms → n/a. Layout → 360 dp, row geometry unchanged. Accessibility → common mode; contrast per AC4; hit areas per settings/R4 AC5 and the decisions.md exceptions.
- testing: drawing ACs are Robolectric tests sampling a rendered bitmap; the look itself is manual with captures; no time or randomness involved.

## Plan
1. `theme/ColorRole.kt`, `assets/palettes/*.json`, `theme/AndroidTheme.kt` (dynamic mapping): add `numberRow`, `numberRowPressed`.
2. `theme/Tokens.kt`: `KeyType.NUMBER_ROW_LABEL = 18f`. `theme/PaintSet.kt`: `numberRow`, `numberRowPressed` fills and `numberRowLabel` text paint.
3. `layout/FieldLayouts.kt` / `layout/KeyboardGeometry.kt`: mark the number row (e.g. a `Layout.numberRow` flag set by `withNumberRow`, exposed by `KeyboardFrame` for the letters layer only).
4. `theme/KeyboardPainter.kt`: `numberRowBand` and `numberRowDigit` (normal, pressed); `ime/KeyboardView.kt`: draw the band after the weave and digits without plates; `fitLabels` uses the number row paint.
5. `theme/Contrast.kt`: add the pairs; `ContrastTest` adds the difference ranges. Debug gallery shows the strip.
6. `docs/design-system.md`: roles table, dynamic mapping, type, Components, Contrast pairs.
- Tests: R1 AC1, AC4; R9 AC1–AC6 as listed.
- Risks: dynamic shades may miss the ranges on some system palettes (fallback: pick the nearest passing shade and report it); label fit at font scale 2.0 with the smaller token.

## Result
- Build: `.setout/run-check.sh` OK (111db4a). Roles `numberRow` and `numberRowPressed` in the 5 palettes (light: about 1.12 darker than the keyboard background, pressed about 1.28 below the band; dark: the same steps lighter; text ≥ 6.8:1 on both); dynamic mapping takes each band halfway between its shade (light neutral2 200, dark neutral1 800) and the keyboard background, since no system shade lands within 1.05–1.25 of it (fixtures and Robolectric defaults: neutral2 200 alone is 1.31–1.32, neutral1 800 alone about 1.30). Type token number row label 18 sp; `Layout.numberRow` set by `withNumberRow`; `KeyboardView.numberRowKeys()` (letters page only) draws the band and plate-less digits; debug gallery shows the strip above a letter row. Tests: `NumberRowStyleTest` (4), `ContrastTest` "number row tones meet contrast and difference", `PaintSetTest` "number row label is smaller than key label", `KeyGeometryTest` "number row keeps row pitch and minimum size"; `PaletteTest` "every palette defines every token" covers the new roles.
- Verify: reference emulator (1080 × 2400, 480 dpi = 360 dp), Lino, es, number row on; 18 captures in `.evidence/025/`: keyboard at low, normal and high in portrait and at normal in landscape, light and dark; the debug gallery for the 5 palettes in light and dark. The digits read as a strip apart from the letter plates at every height; nothing clipped.
- Review:
  - ui PASS: the digits read as a strip apart from the letter plates at every height, portrait and landscape, light and dark; band subtle, pressed fill visible in every palette; tokens from the theme and design-system.md updated.
  - testing PASS: theme/R9 AC3 break (strip on every page) caught by `NumberRowStyleTest` "band only on the letters number row"; theme/R9 AC4 break (dynamic blend removed) caught by `ContrastTest` "number row tones meet contrast and difference". Tree clean afterwards.
