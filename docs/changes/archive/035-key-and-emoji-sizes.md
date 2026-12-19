# 035 Key and emoji sizes · theme, emoji · S

Goal: Move the keyboard height scale up one step (low 48 · normal 54 · high 60 dp, so the default keyboard is taller) and draw emoji glyphs at 24 sp instead of 26.
Depends on: theme/R1, settings/R3, settings/R4, typing/R11 (024), theme/R9 (025), typing/R15 (031), emoji/R8 (032)
Out of scope: a fourth step or a free slider; the setting's stored names and labels; key widths, gaps and label sizes; emoji cell size, columns, tab icons and long-press popup items; suggestion strip height; README screenshots (retaken with the next release); version bump and release notes (the release that ships it must mention the taller keyboard).
Verify: local (needs: KVM emulator)

Requirement change (owner, session 2026-12-18, after daily use of v0.1.0): visible UI, needs approval. It reverts the scale of 024 and the glyph size of 032.

## Requirements

Keys' area height (4 dp padding above and below; without strip and navigation bar):

| Setting | Row pitch | Number row off | Number row on |
|---|---|---|---|
| low | 48 dp (was 44) | 200 dp (was 184) | 248 dp (was 228) |
| normal, default | 54 dp (was 48) | 224 dp (was 200) | 278 dp (was 248) |
| high | 60 dp (was 54) | 248 dp (was 224) | 308 dp (was 278) |
| landscape, any setting | 48 dp (unchanged) | 200 dp | 248 dp |

MODIFIED theme/R1 Token set: the row pitch reads "low 48 · normal 54 · high 60 dp; plate = pitch − 6 dp gap, hit area = full pitch", and the type list adds "emoji glyph" (a token since 032, missing here). Rest unchanged.
- AC1, AC2, AC4 unchanged.
- AC3 Row pitch tokens → low 48, normal 54, high 60 dp; plates 42, 48, 54 dp · test: app/src/test/kotlin/io/github/acdc14/lino/theme/RowPitchTest.kt "row pitch scale"

MODIFIED theme/R9 Number row strip: "(theme/R1; normal in landscape)" becomes "(theme/R1; 48 dp in landscape)". Rest unchanged.
- AC1–AC4, AC6, AC7 unchanged.
- AC5 Number row on at each pitch, portrait and landscape, at 360 dp → the number row's pitch equals the letter rows' pitch; hit height ≥ 48 dp; digit labels inside their plate area at font scale 1.0 and 2.0 · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "number row keeps row pitch and minimum size"

MODIFIED settings/R3 Preferences: the Keyboard height row:

| Setting | Values | Default |
|---|---|---|
| Keyboard height | low 48, normal 54, high 60 dp (row pitch, theme/R1) | normal |

- AC1–AC5 unchanged (the default height is now 54 dp).
- AC6 Stored height "low", "normal", "high" (written by v0.1.0) → read as 48, 54, 60 dp by name; no stored height → 54 dp; the stored value is not rewritten · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "height names map to the new scale"

MODIFIED settings/R4 The last clause becomes "row pitch follows the height setting in portrait and is 48 dp in landscape whatever the setting". Rest unchanged.
- AC1–AC4 unchanged.
- AC5 Each height (low, normal, high), number row on and off, es and en at 360 dp → keys ≥ 32 dp wide and hit height ≥ 48 dp; nothing clipped · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "every height and number row keep minimum size"
- AC6 Keyboard at each height, number row off and on, portrait and landscape, light and dark, at 360 dp → plates and labels fit, each height visibly taller than the one below, landscape equal to portrait low · manual: captures in `.evidence/035/before/` (parent commit) and `.evidence/035/after/`, high with the number row on and the strip shown included, with the measured height in dp of each combination in Result

MODIFIED typing/R11 Size and layout: at 360 dp width, every key's hit area ≥ 32 dp wide and ≥ 48 dp tall at every row pitch; default row pitch normal (54 dp); key labels follow the system font scale up to a cap that keeps them inside the plate; the keyboard sits above the navigation bar inset on every show, the first one after a device boot included, both where it is drawn and where it takes touches; no fullscreen extract mode; landscape uses the same layout at a 48 dp row pitch whatever the height setting.
- AC1–AC6, AC8 unchanged (AC4 and AC5: `tools/docker/first-show-check.sh` expects the 54 dp default pitch).
- AC7 Landscape with height low, normal and high → row pitch 48 dp in each · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "landscape stays at 48 dp whatever the height"
- AC9 es and en at 360 dp, each height, number row off and on, every page → keys' area height as in the table: 200, 224, 248 dp and 248, 278, 308 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "keyboard height at each setting"

MODIFIED typing/R15 Key size across pages: "(theme/R1; normal in landscape)" becomes "(theme/R1; 48 dp in landscape)". Rest and AC1–AC8 unchanged.

MODIFIED field-layouts/R2 Number pad: text unchanged.
- AC1–AC3, AC5 unchanged.
- AC4 Number pad with the comma at 360 dp, every row pitch → every key ≥ 32 dp wide and ≥ 48 dp tall · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "pads meet minimum size"

MODIFIED emoji/R8 Emoji glyph size: emoji cells (panel grid, search results, strip emoji slot) draw their glyph at the keyboard type token emoji glyph, 24 sp, following the system font scale up to 1.3× like the other keyboard sizes. Cells keep their size: at least 48 × 48 dp, 7 columns at 360 dp (cells about 50 × 48 dp). Tab icons and long-press popup items keep 22 sp.
- AC1 Emoji cell paint at font scale 1.0 and 2.0 → text size 24 sp and 24 × 1.3 sp (× density); long-press popup item paint still 22 sp · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaintSetTest.kt "emoji glyph size"
- AC2 360 dp, font scale 1.0 and 2.0 → panel grid 7 columns, every cell ≥ 48 × 48 dp; the measured bounds of "😀" fit inside its cell in the grid, a search result and the strip emoji slot · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "emoji glyphs fit and keep seven columns"
- AC3 360 dp, Lino light and dark, es and en: panel with recents, panel with empty recents, search results, strip emoji slot → glyphs slightly smaller than before, still bigger than the tab icons, centered in their cells · manual: captures in `.evidence/035/before/` (parent commit) and `.evidence/035/after/`

## Lenses
security ✗ · ui ✓ default keyboard size, emoji size, tokens · data ✓ stored height names keep their place but mean a new size (Assumptions) · performance ✗ constants only · ops ✗ · testing ✓

## Assumptions
- data: existing users → no migration: the setting is stored by name, and only when changed. After updating in portrait: never changed or "normal" 48 → 54 dp; "low" 44 → 48; "high" 54 → 60. It gives everyone the new default, as the owner wants. Someone on "high" who wants to keep 54 dp picks Normal. Rejected: rewriting "high" to "normal" once, which needs a version marker to keep a size that is one tap away.
- data: nothing stored is deleted, rewritten or changes format; going back to v0.1.0 reads the same names.
- ui: touch targets → 44 dp disappears, so every height meets the 48 dp minimum and the 2026-12-11 exception is retired; the key width exception (≥ 32 dp) stays.
- ui: screens, copy, motion, mockup → none new; same dialog and labels (Low, Normal, High). The new height applies at the next show (settings/R4).
- ui: components → press popups scale with the plate; long-press items keep their 48 dp floor and grow with the plate (54 dp at high); the emoji panel takes the keys' height, so it shows more of the grid.
- ui: accessibility → common mode, 360 dp.
- testing: levels → tokens, mapping, geometry and paints as unit or Robolectric tests; the look as captures. Error case: an invalid stored height still gives normal (settings/R3 AC2).
- testing: Verify → reference emulator at 360 dp: the captures above from both commits, long-press on "." at high with and without the number row (popup fully visible, editing/R2), and `tools/e2e.sh`, because the first-show check depends on the default pitch.

## Plan
1. `theme/Tokens.kt`: `RowPitch` 48 · 54 · 60; remove `minHitDp` and `KeyGeometry.MIN_HEIGHT_LOW`; `KeyType.EMOJI_GLYPH` 24.
2. `ime/LinoInputMethodService.kt`: landscape pitch `RowPitch.LOW` (48 dp), comment updated.
3. `tools/docker/first-show-check.sh`: `ROW_PITCH_DP=54`.
4. Docs: `docs/design-system.md` (Type, Keys and Emoji cell lines: new sizes, landscape 48 dp, no 44 dp exception); `docs/product.md` Accessibility line without "(44 dp at the low height setting)"; `docs/decisions.md`: Exceptions row 2026-12-11 (024) struck through as superseded, and a Decisions row with the new scale, landscape and glyph size.
5. Captures: a keyboard height capture test (each height × number row × theme × orientation, strip shown) next to the existing ones; `SymbolsKeySizeCaptureE2ETest` landscape with height "high"; `EmojiPanelCaptureE2ETest` as is.
- Tests: `RowPitchTest`, `SettingsRepositoryTest`, `PaintSetTest` new values; `KeyGeometryTest` and `FieldLayoutsTest` use the 48 dp minimum instead of `minHitDp`, plus R11 AC9; `SettingsApplyTest` landscape test renamed; `EmojiPanelTest` "bigger glyphs keep seven columns" renamed and extended to what emoji/R8 AC2 says (today it covers only the grid at font scale 2.0).
- Risks: tests or scripts that assume the default is 48 dp (the first-show check does); less room for the app at high with the number row (measured in settings/R4 AC6); tall long-press popups at high near the top of the keyboard.

## Result
- Owner decision: spec approved with high at 60 dp (back after 024 removed it) and landscape fixed at 48 dp · session 2026-12-18
- Build: as planned (`RowPitch` 48 · 54 · 60, landscape `RowPitch.LOW`, `EMOJI_GLYPH` 24, `minHitDp` removed). New `KeyboardHeightCaptureE2ETest`; `Captures.rotate` waits for the screen to turn.
- Verify: reference emulator (API 36, 360 dp), keys' area measured on the key nodes (number row off · on, same in light and dark): portrait low 200 · 248, normal 224 · 278, high 248 · 308 dp (before: 184 · 228, 200 · 248, 224 · 278); landscape 200 · 248 dp at every setting, as before.
- Verify: `tools/e2e.sh` → E2E OK (28 tests, and the first show after a boot at the 54 dp pitch, es and en).
- Manual: settings/R4 AC6 and emoji/R8 AC3 → `.evidence/035/before/` (parent's app code) and `.evidence/035/after/`: plates and labels fit; the "." popup is whole at high with and without the number row; glyphs a bit smaller than before, still bigger than the tab icons, 7 columns; the panel shows more of the grid at the new default height.
- Reviews: ui PASS · measured heights match the spec; plates, labels and the "." popup fit at high; glyphs smaller, 7 columns, centered in panel, search and strip.
- Reviews: data PASS · names unchanged and never rewritten, same read path, rollback safe. It noted no test stored an invalid height: added to "height names map to the new scale".
- Reviews: testing PASS · landscape back to normal pitch fails R11 AC7, glyph back to 26 sp fails emoji/R8 AC1; only the named ACs broken, tree clean.
- Check: `.setout/run-check.sh` → pass
