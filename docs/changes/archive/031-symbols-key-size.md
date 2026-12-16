# 031 Symbols key size · typing · S

Goal: With the number row on, the symbols pages keep the letters' key size instead of stretching their four rows to the letters' five-row height.
Depends on: settings/R4 (008, number row), theme/R1 (024, row pitch), theme/R9 (025, number row band), 029 (symbols page content, unchanged here)
Out of scope: symbols page content and key order; the number row on pads (they never get it, `docs/layouts.md`); pad heights versus the letters with the number row on; the emoji panel's height (it opens from the letters, emoji/R2); the strip (suggestions/R9); landscape rules beyond using its normal pitch.
Verify: local (needs: KVM emulator for the captures)

Escaped defect: spec gap in 008 (owner report, confirmed 2026-12-15). No requirement ever set key size across pages with different row counts; 008's Plan chose "pages with fewer rows stretch to the letters' height" (`docs/layouts.md`, Number row) and `KeyboardGeometry.place` multiplies the pitch by letters rows / page rows. With the number row on, letters have 5 rows and both symbols pages 4, so symbols keys are 25 % taller (60 dp at normal). `KeyGeometryTest` "every height and number row keep minimum size" asserts only the equal keyboard height. The code matches its plan: not a bug. Visible UI → needs approval.

## Requirements
ADDED typing/R15 Key size across pages: every page of a layout (letters, symbols, symbols2) uses the selected row pitch (theme/R1; normal in landscape) for every row, whatever its row count. The keyboard keeps the letters' height on every page, so switching pages never changes the keyboard height or the insets (`docs/layouts.md`, suggestions/R9 AC5). A page with fewer rows than the letters (symbols pages under the number row) leaves the missing rows' height as an empty area: at the top of the keyboard, where the number row sits on the letters, drawn as plain keyboard background (weave, no band, no plates), taking no touches and exposing no accessibility node; the page's rows below it line up with the letters' bottom rows. (031)
- AC1 es and en, number row on and off, every RowPitch, each layer at 360 dp → every key's plate height = pitch − gap and every inner row's hit height = pitch, equal to the letters'; keyboard height equal to the letters'; fails on the parent commit (symbols 1.25 × pitch) · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "every page keeps the letters' key size"
- AC2 Number row on, every RowPitch → on symbols and symbols2, each of the 4 rows' top and bottom equal the letters' rows 2–5 (ABC, space and Enter at the same y as `?123`, space and Enter); the area from the keyboard top to the first symbols row is one pitch tall · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "symbols pages line up with the letters' bottom rows"
- AC3 Number row on, symbols page: touches at the left edge, center and right edge of the freed area → no key (index −1), nothing committed, no press feedback; a touch just below it → the first symbols row's key · test: app/src/test/kotlin/io/github/acdc14/lino/layout/HitTestTest.kt "freed row under the number row takes no touch"
- AC4 Number row off → every page's frame (hit areas, plates, height) identical to before this change · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "number row off pages unchanged"
- AC5 Number row on, strip shown: letters → symbols → symbols2 → letters → view measured height, content and visible insets unchanged at each step · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "layer switch keeps height and insets"
- AC6 TalkBack, number row on, symbols page → no node covers the freed area; each symbols key's node bounds equal its new hit area · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "freed row exposes no node"
- AC7 Number row on, symbols and symbols2, font scale 2.0, every RowPitch → every label's bounds inside its plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "symbols labels capped inside keys with the number row"
- AC8 Number row on at 360 dp, Lino light and dark, es, each height (low, normal, high) and landscape: letters, symbols, symbols2 → symbols keys look the same size as the letters, bottom rows don't move between pages, the freed area reads as calm background; plus symbols with the number row off (unchanged) · manual: captures in `.evidence/031/`

## Mockup
Normal pitch, number row on (recommended (b)):
```
letters                         symbols
┌───────────────────────────┐   ┌───────────────────────────┐
│ 1 2 3 4 5 6 7 8 9 0 (band)│   │      (background, empty)  │  ← freed row, no touches
│ q w e r t y u i o p       │   │ 1 2 3 4 5 6 7 8 9 0       │
│ a s d f g h j k l ñ       │   │ @ # € % & - + ( ) /       │
│ ⇧ z x c v b n m ⌫         │   │ =\< * " ' : ; ! ? ⌫       │
│ ?123 , ☺ 🌐  space  . ⏎   │   │ ABC ,     space    . ⏎   │
└───────────────────────────┘   └───────────────────────────┘
 every row 48 dp                  every row 48 dp, same total height
```

## Lenses
security ✗ (no input, permission or data change) · ui ✓ key geometry on the symbols pages · data ✗ · performance ✗ (geometry computed once per size change, as before) · ops ✗ · testing ✓

## Decisions for the owner
- Freed row: (b-top), at the top where the number row sits on the letters; the suggestion strip stays as it is (owner asked about hiding it instead, then chose b-top). Look: plain keyboard background with weave. · Owner decision, session 2026-12-16.

## Assumptions
- Touch in the freed area (ui) → no key, like a spacer's slot (field-layouts/R2), rather than the nearest key (typing/R4 tiling): a 48 dp extension of the first symbols row would type symbols where the user aims at nothing.
- Screens and states (ui) → none new; same keyboard view and pages.
- Components (ui) → existing key plates and keyboard background; no new token or component.
- Motion (ui) → none: page switches are instant today and the height doesn't change.
- Copy (ui) → none; no new strings.
- Accessibility (ui, common mode) → key targets unchanged from the letters (≥ 32 dp wide, pitch's `minHitDp` tall); the freed area has no node (AC6).
- Test level (testing) → geometry and hit testing as unit tests; insets and accessibility as Robolectric tests; the look as manual captures.
- Error case (testing) → AC3 (touch in the freed area) and AC4 (number row off unchanged).
- Verify scenario (testing) → reference emulator, number row on, switch pages at each height and in landscape, captures per AC8.

## Plan
1. `layout/KeyboardGeometry.kt`: row pitch is always the selected pitch; a page with fewer rows than the letters starts its rows lower by the missing rows' height (per the owner's answer); `KeyboardFrame.keyAt` returns −1 in the freed area.
2. `docs/layouts.md` (Number row): replace "Pages with fewer rows … stretch" with the new rule.
3. `docs/design-system.md` (Keys): one line on pages with fewer rows.
- Tests: AC1, AC2, AC4, AC7 in `KeyGeometryTest` (the old equal-height assert in "every height and number row keep minimum size" stays); AC3 in `HitTestTest`; AC5 in `InsetsTest`; AC6 in `KeyboardAccessibilityTest`.
- Risks: `KeyboardView` draws the background and number row band from the frame; check the freed area gets the weave and no band (theme/R9 AC3). Press popups of the first symbols row now draw over the freed area: unchanged behavior above the top row.

## Result
- Owner decision: freed row at the top (b-top), plain keyboard background, strip unchanged · session 2026-12-16
- Build: `KeyboardGeometry.place` always uses the selected pitch; a page with fewer rows than the letters starts lower by the missing rows (`freed`), first row's hit starts below it, `keyAt` returns −1 there; keyboard height unchanged. `docs/layouts.md` and the design-system Keys line updated. Check: OK.
- Tests: AC1–AC7 added; with the old geometry AC1, AC2, AC3 and AC6 fail (AC4, AC5 are invariants that hold before and after).
- Verify: `SymbolsKeySizeCaptureE2ETest` (`-e captures true`) on the reference emulator (API 36, 360 dp): OK, 26 captures in `.evidence/031/` (AC8: number row on at low, normal, high and landscape, letters/symbols/symbols2, light and dark; number row off symbols). Symbols keys match the letters, bottom rows don't move, freed row is plain weave.
- Review ui: PASS · symbols keys match the letters' size, bottom rows at the same y, freed row plain weave with no band or plates; R15 matches `KeyboardGeometry`; docs updated, no new token or copy.
- Review testing: PASS · freed row moved to the bottom failed AC2, AC3, AC5 and AC6 tests; `keyAt` giving the freed area to the first row failed AC3; only `KeyboardGeometry.kt` touched, restored, tree clean.
