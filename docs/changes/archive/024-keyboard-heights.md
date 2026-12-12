# 024 Keyboard heights · theme · S

Goal: Rescale the keyboard height setting to low 44 · normal 48 · high 54 dp, with normal as the default and in landscape, so the default keyboard is shorter (4 rows: 224 → 200 dp).
Depends on: settings/R3, settings/R4 (008), theme/R1, typing/R11
Out of scope: new height steps or a free slider; press and long-press popup sizes (editing/R2 AC6 still holds at every height); key widths; renaming the setting's values or labels; the decisions.md exception row and product.md Accessibility line (recorded by the main session, Plan 4).
Verify: local (needs: KVM emulator)

## Requirements
MODIFIED theme/R1 Token set: color roles (keyboard background, key, function key, key pressed, function key pressed, text, secondary text, accent, accent pressed, on accent, popup surface, app background, card), type (key label, key label small, popup label, strip text; settings on the M3 type scale with system serif headings), spacing scale (4 dp base), radius (key 7 dp, popup, card), elevation (popup, card), row pitch (low 44 · normal 48 · high 54 dp; plate = pitch − 6 dp gap, hit area = full pitch), motion (short 150 · medium 250 · long 400 ms; standard, enter, exit easings). Recorded in `docs/design-system.md`.
- AC1, AC2 unchanged.
- AC3 Row pitch tokens → low 44, normal 48, high 54 dp; plates 38, 42, 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/theme/RowPitchTest.kt "row pitch scale"

MODIFIED settings/R3 Preferences: as in 008, with the Keyboard height row:

| Setting | Values | Default |
|---|---|---|
| Keyboard height | low 44, normal 48, high 54 dp (row pitch, theme/R1) | normal |

- AC1–AC5 unchanged (AC1's default for height is now 48 dp).
- AC6 Stored height "low", "normal", "high" (written by 008) → read as 44, 48, 54 dp by name, no migration · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "height names map to the new scale"

MODIFIED settings/R4 The keyboard applies the settings the next time it is shown (as in 008); row pitch follows the height setting in portrait and is normal (48 dp) in landscape whatever the setting.
- AC1–AC4 unchanged.
- AC5 Each height (low, normal, high), number row on and off, es and en at 360 dp → keys ≥ 32 dp wide; hit height ≥ 44 dp at low, ≥ 48 dp at normal and high; nothing clipped · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "every height and number row keep minimum size"
- AC6 Keyboard at each height, number row off and on, portrait and landscape, light and dark, at 360 dp → plates and labels fit, low visibly shorter than normal, landscape equal to portrait normal · manual: captures in `.evidence/024/`

MODIFIED typing/R11 Size and layout: at 360 dp width, every key's hit area ≥ 32 dp wide and ≥ 48 dp tall at the normal and high row pitch, ≥ 44 dp tall at the low pitch (owner exception, `decisions.md`); default row pitch normal (48 dp); key labels follow the system font scale up to a cap that keeps them inside the plate; the keyboard sits above the navigation bar inset on every show, the first one after a device boot included, both where it is drawn and where it takes touches; no fullscreen extract mode; landscape uses the same layout at the normal row pitch whatever the height setting.
- AC1–AC6 unchanged.
- AC7 Landscape with height low, normal and high → row pitch 48 dp in each · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "landscape uses normal pitch whatever the height"
- AC8 Font scale 2.0 at the low pitch → every label's bounds inside its plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "labels capped inside keys at low pitch"

## Lenses
security ✗ no permissions, personal data, input or network · ui ✓ visible keyboard size, tokens and the touch-target exception · data ✗ schema and stored names unchanged; only their meaning shifts (Assumptions) · performance ✗ a constant change, no new work on the show or touch path · ops ✗ · testing ✓

## Assumptions
- Requirement change decided by the owner (2026-12-11), not an escaped defect: low 44 (new), normal 48 (was low), high 54 (was normal); 60 dp removed; default and landscape normal 48 dp.
- Stored values map by name (each name keeps its place in the scale), no migration: 008 is unreleased, so no user has a stored value yet.
- Touch target: keys' minimum hit height drops to 44 dp only at the low setting; the decisions.md Exceptions row, `docs/design-system.md` (Keys line) and product.md (Accessibility line) are updated to say so. Width minimum stays 32 dp.
- ui: screens and states → none new; the setting keeps its single-choice dialog and labels (Low, Normal, High), so no new translation keys.
- ui: mockup → skipped (no new screen or flow).
- ui: components → existing key plate and popups; popups size from the plate as today. editing/R2 AC6 (long-press items ≥ 32 × 48 dp) holds at every height; if items take their height from the pitch, they keep a 48 dp floor.
- ui: motion → none (height applies at next show, settings/R4).
- ui: layout and accessibility → 360 dp, common mode, the exception above.
- testing: levels → tokens, mapping, geometry and landscape as unit tests (Robolectric); visual fit as captures.
- testing: error case → an invalid stored height falls back to normal 48 dp (settings/R3 AC2, unchanged).
- testing: Verify → keyboard on the reference emulator at each height, portrait and landscape (adb captures); Robolectric captures acceptable for the number-row variants.
- Escape line proposed upstream for the ui lens Escapes: "Discrete size settings: the spec states each step's value against the platform minimum, which step the default and landscape use, and how stored step names map after a rescale."

## Plan
1. `theme/RowPitch`: 44 · 48 · 54; `docs/design-system.md` Keys line.
2. `LinoInputMethodService`: landscape uses `RowPitch.NORMAL`.
3. Tests: `RowPitchTest`, `SettingsRepositoryTest`, `KeyGeometryTest` (every height, number row, font scale at low), `SettingsApplyTest` (landscape).
4. Docs: `decisions.md` Exceptions row (main session), product.md Accessibility line, design-system.md.
5. Captures in `.evidence/024/`.
- Tests: theme/R1 AC3, settings/R3 AC6, settings/R4 AC5, typing/R11 AC7–AC8.
- Risks: at low the press popup and labels get smaller (plate 38 dp); label cap must still fit.

## Result
- Build: `.setout/run-check.sh` OK (178b637). Tokens 44 · 48 · 54 dp with `RowPitch.minHitDp` (44 at low, 48 otherwise); landscape at normal; decisions.md exception row, design-system.md Keys line and product.md Accessibility line updated. Tests: `RowPitchTest` "row pitch scale", `SettingsRepositoryTest` "height names map to the new scale", `KeyGeometryTest` "every height and number row keep minimum size" and "labels capped inside keys at low pitch", `SettingsApplyTest` "landscape uses normal pitch whatever the height"; `FieldLayoutsTest` pads now check each pitch's minimum.
- Verify: reference emulator (1080 × 2400, 480 dpi = 360 dp), Lino current, `es`, 24 captures in `.evidence/024/` (3 heights × number row off/on × portrait/landscape × light/dark). Measured keyboard heights: portrait low 552 px = 184 dp, high with number row 833 px ≈ 278 dp (5 × 54 + 8); landscape low 600 px = 200 dp, same as portrait normal. Plates and labels fit in every capture checked.
- Review:
  - ui PASS: plates and labels fit in every height and orientation; low (≈184 dp) visibly shorter than normal (200 dp); landscape low = portrait normal (200 dp); the 44 dp exception is recorded in decisions.md, design-system.md and product.md; setting, labels and dialog unchanged.
  - testing PASS: typing/R11 AC7 break (landscape follows the setting) caught by `SettingsApplyTest` "landscape uses normal pitch whatever the height"; theme/R1 AC3 break (low 48 dp) caught by `RowPitchTest` "row pitch scale".
