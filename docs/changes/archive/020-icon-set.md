# 020 Icon set · theme · M

Goal: One icon set, Material Symbols Rounded copied as vector drawables, shared by the keyboard and settings; every existing hand-drawn or text-glyph icon redrawn from it.
Depends on: typing/R5, typing/R6, typing/R7, theme/R5, theme/R6 (004); languages/R2 (006, globe); emoji/R2, emoji/R3 (009, emoji key, search button, panel delete); settings/R7, settings/R8, settings/R9 (008, back arrow, palette swatch check)
Out of scope: emoji category tabs (they stay emoji glyphs, emoji/R3, not icons); the About screen and its notices asset (008, settings/R6 "bundled data"); a Gradle icon dependency (`material-icons-core`/`-extended`); icon animation; changes to the layout data format (typing/R2).
Verify: local (needs: KVM emulator, or the local Windows emulator for captures, `decisions.md`)

## Requirements
ADDED theme/R10 Icon set: Material Symbols Rounded (Apache-2.0, owner 2026-12-10) is the only icon source for keyboard and settings. Only icons in use are copied, as Android vector drawables from the upstream repo's `symbols/android/<name>/materialsymbolsrounded/` at a pinned commit: weight 400, grade 0, optical size 24, unmodified paths (viewport 960 × 960, 24 dp). Files: `app/src/main/res/drawable/ic_<symbol>.xml` (fill 0) and `ic_<symbol>_fill.xml` (fill 1). One registry (`theme/Icons.kt`) maps semantic icon ids to drawables; keyboard, emoji panel and settings resolve icons only through it. `docs/design-system.md` gets an Icons section: source and commit, style (rounded, weight 400, grade 0, opsz 24, 24 dp grid with the symbol's own padding), fill rule (outline by default; filled only for an on or selected state, never the only change between two states that must differ, see R12), size tokens (key icon 24 dp, settings icon 24 dp, M3 default), color roles (R11) and one table row per icon (id, symbol, fill, file, used by). No hand-drawn icon paths remain in code.
- AC1 Every registry id → resolves to a drawable that inflates as a vector with viewport 960 × 960 and 24 dp size · test: app/src/test/kotlin/io/github/acdc14/lino/theme/IconSetTest.kt "every icon inflates from the set"
- AC2 Every `ic_*` drawable except the launcher's → used by the registry and listed in the design-system Icons table; every table row → has its file (no unused or unlisted copies) · test: app/src/test/kotlin/io/github/acdc14/lino/theme/IconSetTest.kt "icon files, registry and table match"
- AC3 Drawable XML of the set → no hardcoded color other than the upstream fill and no theme attribute (color comes from R11) · test: app/src/test/kotlin/io/github/acdc14/lino/theme/IconSetTest.kt "icons carry no theme colors"

ADDED theme/R11 Icon rendering: on keys, icons draw at the key icon token (24 dp), centered on the plate, scaled down only if the plate is smaller (never at the current minimums: 26 × 42 dp plate at low pitch), not following font scale. Tint by color role: function keys (shift, delete, globe, emoji) and emoji panel buttons (search, delete) `text`; action key and palette swatch check `onAccent`; settings top-bar back arrow through the M3 scheme mapped from tokens (theme/R5), `onSurface`. Drawables are inflated once per keyboard or panel view and tinted when the theme changes, never in `onDraw` (typing/R12).
- AC1 Each icon key (shift in all states, delete, globe, emoji, Enter in every action) at 360 dp, low pitch and minimum key width → icon bounds inside the plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "icons fit inside plates"
- AC2 Theme change from Lino light to Graphite dark → function-key and panel-button icons tinted `text`, Enter icon tinted `onAccent` of the new theme; same theme shown twice → icons not re-inflated or re-tinted · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaintSetTest.kt "icon tints follow theme roles"

ADDED theme/R12 Keyboard and settings icons migrated from hand-drawn paths and text glyphs (004, 006, 008, 009), chosen by key type or component (the delete key's layout "⌫" `label` stays as data but is not drawn):

| Key / component / state | Symbol | Fill |
|---|---|---|
| shift off | `shift` | 0 |
| shift on | `shift` | 1 |
| caps lock | `shift_lock` | 1 |
| delete | `backspace` | 0 |
| Enter newline (none, unknown, multi-line) | `keyboard_return` | 0 |
| Enter go | `arrow_forward` | 0 |
| Enter search | `search` | 0 |
| Enter send | `send` | 0 |
| Enter next | `keyboard_tab` | 0 |
| Enter previous | `keyboard_tab_rtl` | 0 |
| Enter done | `check` | 0 |
| globe key | `language` | 0 |
| emoji key | `mood` | 0 |
| emoji panel search button | `search` | 0 |
| emoji panel delete button (replaces the "⌫" text) | `backspace` | 0 |
| settings top bar back (auto-mirrored in RTL) | `arrow_back` | 0 |
| palette swatch selected (tinted `onAccent`) | `check` | 0 |

If a symbol name doesn't exist upstream at the pinned commit, the closest Rounded symbol is proposed in the PR with a capture (new visual decision, owner).
- AC1 Each key type and state (globe and emoji keys included), each `EnterAction`, and the emoji panel search and delete buttons → the registry id of the table; character keys → no icon · test: app/src/test/kotlin/io/github/acdc14/lino/theme/IconSetTest.kt "keys map to the table's icons"
- AC2 Captures: shift off, on, caps lock, delete, globe, emoji key, each Enter action, the emoji panel bar, the settings top bar and a selected palette swatch at 360 dp, light and dark, Lino and Graphite, and the debug gallery · manual: captures in `.evidence/020/`, owner confirms the look in the PR

MODIFIED theme/R6 Components with states, drawn from tokens and documented in `design-system.md`: key plate (normal, pressed, function, action/accent, shift on, caps lock), number row strip (band, digit normal, digit pressed), key press popup, long-press popup (item normal, selected), suggestion item (normal, pressed, highlighted), emoji cell (normal, pressed), panel tab (selected, unselected), linen weave background; settings: M3 list item with switch, single-choice dialog, palette swatch (selected shows a check mark), section header. Shift off, shift on and caps lock use three different icons of the set (theme/R12: outline arrow, filled arrow, filled arrow with a bar), so they differ by shape, not color alone. A debug-only gallery activity renders every component and state for each palette and mode. (025)
- AC1 Gallery at 360 dp, every palette, light and dark → states distinguishable, weave barely visible, no clipping · manual: captures in `.evidence/002/`
- AC2 Shift off, shift on and caps lock → three different drawables with pairwise different path data · test: app/src/test/kotlin/io/github/acdc14/lino/theme/KeyStateTest.kt "caps lock differs from shift by glyph"
- AC3 Release manifest → no gallery activity · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "release has no gallery activity"

ADDED theme/R13 Third-party record: the icon set's license and provenance live in `third_party/material-symbols/` (`LICENSE`, the upstream Apache-2.0 text; `README.md`: source URL, pinned commit, style axes, changes from upstream per Apache-2.0 §4(b), or "none"). In-app attribution and license text are shown by About (008, settings/R6, which covers bundled data).
- AC1 `third_party/material-symbols/LICENSE` exists and is the Apache License 2.0; README names the pinned commit · test: app/src/test/kotlin/io/github/acdc14/lino/theme/IconSetTest.kt "icon license is in the repo"

## Lenses
security ✓ new third-party assets only (no code, no permissions, no network); license Apache-2.0, compatible with MIT, owner-approved 2026-12-10 · ui ✓ keyboard, emoji panel and settings icons restyled, design-system Icons section · data ✗ · performance ✓ icons drawn while typing: no allocation or inflation in `onDraw` · ops ✗ · testing ✓

## Assumptions
- ui: weight 400 and grade 0 → match the system font's regular weight used by key labels; opsz 24 matches the 24 dp size. Owner confirms with the R12 captures.
- ui: icon size on keys → 24 dp fixed, not following font scale (labels scale up to 1.3×; icons are already larger than labels at 1×).
- ui: Enter icons → the R12 table; next/previous keep the "arrow with bar" shape of 004, done becomes a check mark (004 drew a check too).
- ui: screens, states, mockup → none new; existing components restyled only. Motion → none.
- ui: copy → none new; TalkBack labels unchanged (typing/R10, Enter label per `decisions.md` 2026-12-10).
- security: new dependency → Material Symbols vector data, not a Gradle dependency; license and provenance in R13; attribution in the app via 008.
- performance: critical flow (typing) → drawables inflated once, tinted on theme change; Lint `DrawAllocation` (typing/R12 AC1) still passes.
- testing: AC levels → unit (Robolectric for inflation and tint); visual → captures. The design-system table is checked by AC2 of R10, so the doc can't drift from the files.
- Owner decision 2026-12-12 (option A): 006, 008 and 009 were merged before 020 with their own hand-drawn icons, so 020 migrates them (R12 rows); their specs' requirements are unchanged, only how the icons are drawn. The swatch check moves from a Compose Canvas path to the set's `check` drawable. Later changes pick from this set, add rows to the Icons table and follow R10–R11.
- ui: settings back arrow → `arrow_back` with `autoMirrored`, matching M3's own back icon in RTL.
- 008's merged notices asset has no Material Symbols entry: 020 adds it with the Apache-2.0 text and a `NoticesTest` case; settings/R6 already requires notices for bundled data, so no new requirement.
- Shipping: no build is distributed before 015, which depends on 008, so the in-app attribution exists before any release.
- Renumbered after 025 took theme/R9 (2026-12-12): R9–R12 became R10–R13; R6 rebased on 025's text. No change in meaning.

## Plan
1. Copy the 13 symbols (14 files: `shift` in both fills) from `google/material-design-icons` at a pinned commit into `app/src/main/res/drawable/`; strip only what R10 AC3 forbids, stated in the README.
2. `third_party/material-symbols/LICENSE`, `README.md`.
3. `theme/Icons.kt`: icon ids → drawables; key type / shift state / `EnterAction` → icon id. Token `IconSize.KEY`, `IconSize.SETTINGS` in `Tokens.kt`.
4. `KeyboardPainter`, `PaintSet`: draw tinted drawables; remove `ShiftGlyph` and `EnterIcon` paths, `globe`, `emojiKey`, `searchIcon` and icon stroke paints. `KeyboardView`: delete, globe and emoji keys draw their icons.
5. `EmojiPanelView`: search and delete buttons draw their icons; remove the `DELETE` "⌫" text.
6. Settings: `SettingsScreen` `BACK_ARROW` vector replaced by the registry's `arrow_back`; `SettingsComponents` swatch check path replaced by `check` tinted `onAccent`.
7. `notices.json`: Material Symbols entry (Apache-2.0).
8. `docs/design-system.md`: Icons section and table; Components shift line points to the set. `docs/decisions.md`: icon source decision (2026-12-10).
- Tests: R10 AC1–3, R11 AC2, R12 AC1, R13 AC1 in `IconSetTest`/`PaintSetTest`; R11 AC1 in `KeyGeometryTest`; theme/R6 AC2 updated in `KeyStateTest`; notices entry in `NoticesTest`.
- Risks: upstream XML may use `android:tint="?attr/colorControlNormal"`, which resolves oddly in the IME context (hence R10 AC3); a symbol name missing upstream (R12 fallback).

## Result
- Build: `.setout/run-check.sh` OK. Upstream commit `10ecc14`; 13 symbols, 14 files; `android:tint` removed (README). The emoji panel search got its own id (`EMOJI_SEARCH`, tinted `text`): sharing Enter's `SEARCH` gave it `onAccent` (caught by the tint test).
- Verify (emulator, API 36, 1080 × 2400 @ 480 dpi = 360 dp): Lino and Graphite, light and dark → real keyboard with shift off, on and caps lock, emoji panel bar, debug gallery (every Enter action, globe, emoji, panel search and delete), settings palette page (back arrow, selected swatch check); 24 captures in `.evidence/020/`.

- Review security: CONCERNS — no blockers (paths only, `@android:color/white` fill, no dependency, permission or IO change; Apache-2.0 text and notice present). Addressed: the §4(b) change notice is now also a comment in each `ic_*.xml`. Open: the license and notice tests check loosely (header text, name prefix), enough for the ACs.
- Review ui: CONCERNS — icons, tints, autoMirrored and the design-system table pass; the caps-lock captures matched shift-on (the two taps missed the double-tap timeout). Addressed: recaptured with a fast double tap.
- Review performance: PASS — drawables inflated and tinted once per theme; no allocation on the draw path (enum lookup, reused `Rect`).
- Security review (`/security-review`): no findings — static vector drawables from a pinned upstream commit; no input handling, IO, network, permission or dependency change (file reads only in tests).
- Review testing: PASS — both breaks caught: every icon tinted `text` (R11 AC2, `PaintSetTest`) and the Enter SEARCH/SEND mappings swapped (R12 AC1, `IconSetTest`); files restored.
