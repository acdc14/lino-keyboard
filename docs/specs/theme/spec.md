# theme

- R1 Token set: color roles (keyboard background, key, function key, key pressed, function key pressed, text, secondary text, accent, accent pressed, on accent, popup surface, app background, card, number row, number row pressed), type (key label, key label small, number row label, popup label, strip text, emoji glyph, key hint (10 sp, follows the font scale up to 1.3×; punctuation hints × 1.4, bold (editing/R9); shrinks to fit, editing/R9); settings on the M3 type scale with system serif headings), spacing scale (4 dp base), radius (key 7 dp, popup, card), elevation (popup, card), row pitch (low 48 · normal 54 · high 60 dp; plate = pitch − 6 dp gap, hit area = full pitch), side margin none 0 · small 4 · medium 8 · large 12 dp per side, suggestion strip height 40 dp, emoji search query bar height 40 dp, results row 48 dp, number row pitch 44 dp at every height (plate 38 dp), motion (short 150 · medium 250 · long 400 ms; standard, enter, exit easings). Recorded in `docs/design-system.md`. (025, 035, 041, 047, 048, 049, 053)
  - AC1 Every palette, light and dark, and the dynamic mapping → defines every color role, `numberRow` and `numberRowPressed` included · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaletteTest.kt "every palette defines every token"
  - AC2 Components read duration and easing from motion tokens → no literal durations in theme or view code · test: app/src/test/kotlin/io/github/acdc14/lino/theme/MotionTest.kt "components read motion from tokens"
  - AC3 Row pitch tokens → low 48, normal 54, high 60 dp; plates 42, 48, 54 dp · test: app/src/test/kotlin/io/github/acdc14/lino/theme/RowPitchTest.kt "row pitch scale"
  - AC4 Number row label token → 18 sp, smaller than key label (22 sp) and larger than strip text (16 sp), following the system font scale up to the same 1.3× cap · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaintSetTest.kt "number row label is smaller than key label"
  - AC5 Tokens → strip 40 dp, number row 44 dp · test: app/src/test/kotlin/io/github/acdc14/lino/theme/RowPitchTest.kt "strip and number row heights"
- R2 Palettes are data: one JSON file per palette in `assets/palettes/` (id, name key, light and dark values as hex). Lino is the default (values in `design-system.md`); 3–4 extra palettes proposed with captures and picked by the owner. Adding a palette = adding one file and its name key, no code changes. A file that fails validation (missing role, bad hex, duplicate id) is skipped and logged; Lino always loads. (002)
  - AC1 A fixture palette file added to the test assets → listed and resolvable without code changes · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaletteRepositoryTest.kt "new palette file is discovered"
  - AC2 A palette file missing a role or with a bad hex → skipped, the others load · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaletteRepositoryTest.kt "invalid palette is skipped"
  - AC3 Owner picks the extra palettes from captures of the gallery → names and hex values recorded in `design-system.md` · manual: captures in `.evidence/002/` and the owner's pick in the PR
- R3 Contrast: the used text/surface pairs (listed in `design-system.md`) meet WCAG AA (4.5:1) and accent indicators meet 3:1 against their surface, in every palette and mode. The text pairs include secondary text on popup surface, and accent on app background, card and popup surface (section titles and text buttons in settings); accent on keyboard background stays an indicator. A recorded Lino value that fails is reported to the owner with an adjusted value before it changes. (002, 036)
  - AC1 Every palette, light and dark → every listed pair passes, the new ones included; fails with the old values · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ContrastTest.kt "all token pairs meet AA"
  - AC2 Dynamic color mapped from sample system palettes (Robolectric defaults and two fixtures) → every listed pair passes, the new ones included · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ContrastTest.kt "dynamic mapping meets AA"
  - AC3 The pair list → has the four pairs above at 4.5 · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ContrastTest.kt "settings text pairs are checked as text"
  - AC4 Settings at 360 dp, before and after: Lino dark with the theme dialog open, Slate light main screen; keyboard in both → text readable, same look · manual: captures in `.evidence/036/contrast/`
- R4 Theme resolution: mode (system, light, dark; default system) × palette (default Lino) → one resolved `LinoTheme`. System mode follows the configuration's night flag. Dynamic color (API 31+) is read from the system color resources by a recorded tone mapping, re-read each time the keyboard is shown; below API 31 dynamic is not offered and a stored dynamic choice resolves to Lino. (002)
  - AC1 Mode system with night on/off → dark/light values · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ThemeResolverTest.kt "system mode follows night flag"
  - AC2 Dynamic on API 30 → Lino · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ThemeResolverTest.kt "dynamic falls back to lino below 31"
  - AC3 Dynamic on API 31 with changed system colors between two shows → the second show uses the new colors · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ThemeResolverTest.kt "dynamic is re-read on show"
- R5 One model, two renderers: a Canvas paint set built from `LinoTheme` (rebuilt only when the theme changes, never in `onDraw`), and a Compose `LinoTheme` that maps tokens to M3 color scheme, typography and shapes (dynamic: Compose's dynamic schemes, per `decisions.md`). (002)
  - AC1 Compose mapping → M3 `surface`, `primary`, `onPrimary`, `background` equal the token values for each palette · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ComposeThemeTest.kt "m3 scheme maps tokens"
  - AC2 Same theme shown twice → paint set not rebuilt · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaintSetTest.kt "paints rebuilt only on theme change"
- R6 Components with states, drawn from tokens and documented in `design-system.md`: key plate (normal, pressed, function, action/accent, shift on, caps lock) with key hint (editing/R9), number row strip (band, digit normal, digit pressed), key press popup, long-press popup (item normal, selected), suggestion item (normal, pressed, highlighted), emoji cell (normal, pressed), panel tab (selected, unselected), linen weave background; settings: M3 list item with switch, single-choice dialog, palette swatch (selected shows a check mark), section header. Shift off, shift on and caps lock use three different icons of the set (theme/R12: outline arrow, filled arrow, filled arrow with a bar), so they differ by shape, not color alone. A debug-only gallery activity renders every component and state for each palette and mode. (020, 047)
  - AC1 Gallery at 360 dp, every palette, light and dark → states distinguishable, weave barely visible, no clipping · manual: captures in `.evidence/002/`
  - AC2 Shift off, shift on and caps lock → three different drawables with pairwise different path data · test: app/src/test/kotlin/io/github/acdc14/lino/theme/KeyStateTest.kt "caps lock differs from shift by glyph"
  - AC3 Release manifest → no gallery activity · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "release has no gallery activity"
  
- R7 Motion: popups appear in the same frame with no enter animation (typing feedback); panel swaps and popup exits use the short token; with system animations off (`ANIMATOR_DURATION_SCALE` 0) every transition is instant. (002)
  - AC1 Animator scale 0 → resolved durations are 0 · test: app/src/test/kotlin/io/github/acdc14/lino/theme/MotionTest.kt "reduced motion disables transitions"
- R8 Weave texture: generated once per resolved theme and cached as a shader; drawing it allocates nothing per frame. (002)
  - AC1 Two draws with the same theme → one texture generation · test: app/src/test/kotlin/io/github/acdc14/lino/theme/WeaveTest.kt "weave generated once per theme"
- R9 Number row strip: when the number row is on (settings/R4) and emoji search isn't open (emoji/R3), its row is drawn as one band across the keyboard's full width, from the keyboard's top edge to the bottom of the row, filled with the number row color and without the linen weave; its digits have no key plate and no bottom edge, use the number row label size and the text color, and are centered where the plate would be. A pressed digit shows a rounded fill (key radius) in the number row pressed color over its plate area. The band's tone differs slightly from the keyboard background (luminance ratio 1.05–1.25) and the pressed fill stands out from the band (≥ 1.2); text meets 4.5:1 on both. The row is 44 dp tall at every height setting (theme/R1), its hit areas 48 dp with the top padding (settings/R4 AC5). The symbols pages show the same strip (typing/R15); letter rows and the pads draw as before. (025, 035, 041, 049, 050)
  - AC1 Letters with the number row on, at each pitch (low, normal, high) → the first row's keys draw no plate and the band covers x 0…width, y keyboard top…first row bottom; the second row's keys still draw plates · test: app/src/test/kotlin/io/github/acdc14/lino/ime/NumberRowStyleTest.kt "number row draws a band without plates"
  - AC2 Pressing a digit → its plate area shows the number row pressed color; releasing → band color again · test: app/src/test/kotlin/io/github/acdc14/lino/ime/NumberRowStyleTest.kt "pressed digit shows pressed fill"
  - AC3 Number row off; emoji search with the number row on; number pad, phone and date/time pads → no band, every key drawn on its plate · test: app/src/test/kotlin/io/github/acdc14/lino/ime/NumberRowStyleTest.kt "band only with the number row"
  - AC4 Every palette, light and dark, and the dynamic mapping (Robolectric defaults and the two fixtures) → text on number row and on number row pressed ≥ 4.5:1; number row vs keyboard background 1.05–1.25; number row pressed vs number row ≥ 1.2 · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ContrastTest.kt "number row tones meet contrast and difference"
  - AC5 Number row on at each pitch, portrait and landscape, at 360 dp → the number row is 44 dp tall, its hit areas at least 48 dp, and the letter rows keep the selected pitch; digit labels inside their plate area at font scale 1.0 and 2.0 · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "number row is 44 dp at every height"
  - AC6 Tap, long-press and TalkBack on the number row, before and after this change → same committed digit, same long-press alternatives, same feedback calls and the same accessibility labels and bounds · test: app/src/test/kotlin/io/github/acdc14/lino/ime/NumberRowStyleTest.kt "number row behavior unchanged"
  - AC7 Keyboard with the number row on at 360 dp, Lino light and dark, each height (low, normal, high) and landscape → the digits read as a strip apart from the letter keys, band tone subtle, nothing clipped · manual: captures in `.evidence/025/`
  - AC8 Number row on, symbols and symbols2 → band, digits without plates and pressed fill as on the letters (AC1, AC2); the row below draws plates · test: app/src/test/kotlin/io/github/acdc14/lino/ime/NumberRowStyleTest.kt "band on the symbols pages"
- R10 Icon set: Material Symbols Rounded (Apache-2.0, owner 2026-12-10) is the only icon source for keyboard and settings. Only icons in use are copied, as Android vector drawables from the upstream repo's `symbols/android/<name>/materialsymbolsrounded/` at a pinned commit: weight 400, grade 0, optical size 24, unmodified paths (viewport 960 × 960, 24 dp). Files: `app/src/main/res/drawable/ic_<symbol>.xml` (fill 0) and `ic_<symbol>_fill.xml` (fill 1). One registry (`theme/Icons.kt`) maps semantic icon ids to drawables; keyboard, emoji panel and settings resolve icons only through it. `docs/design-system.md` gets an Icons section: source and commit, style (rounded, weight 400, grade 0, opsz 24, 24 dp grid with the symbol's own padding), fill rule (outline by default; filled only for an on or selected state, never the only change between two states that must differ, see R12), size tokens (key icon 24 dp, settings icon 24 dp, M3 default), color roles (R11) and one table row per icon (id, symbol, fill, file, used by). No hand-drawn icon paths remain in code. (020)
  - AC1 Every registry id → resolves to a drawable that inflates as a vector with viewport 960 × 960 and 24 dp size · test: app/src/test/kotlin/io/github/acdc14/lino/theme/IconSetTest.kt "every icon inflates from the set"
  - AC2 Every `ic_*` drawable except the launcher's → used by the registry and listed in the design-system Icons table; every table row → has its file (no unused or unlisted copies) · test: app/src/test/kotlin/io/github/acdc14/lino/theme/IconSetTest.kt "icon files, registry and table match"
  - AC3 Drawable XML of the set → no hardcoded color other than the upstream fill and no theme attribute (color comes from R11) · test: app/src/test/kotlin/io/github/acdc14/lino/theme/IconSetTest.kt "icons carry no theme colors"
  
- R11 Icon rendering: on keys, icons draw at the key icon token (24 dp), centered on the plate, scaled down only if the plate is smaller (never at the current minimums: 26 × 42 dp plate at low pitch), not following font scale. Tint by color role: function keys (shift, delete, emoji) and emoji panel buttons (search, delete) `text`; the comma menu's "switch language" item (`language` icon) `text`, `onAccent` when selected; action key and palette swatch check `onAccent`; settings top-bar back arrow through the M3 scheme mapped from tokens (theme/R5), `onSurface`. Drawables are inflated once per keyboard or panel view and tinted when the theme changes, never in `onDraw` (typing/R12). (020, 037)
  - AC1 Each icon key (shift in all states, delete, emoji, Enter in every action) at 360 dp, low pitch and minimum key width → icon bounds inside the plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "icons fit inside plates"
  - AC2 Theme change from Lino light to Graphite dark → function-key and panel-button icons tinted `text`, Enter icon tinted `onAccent` of the new theme; same theme shown twice → icons not re-inflated or re-tinted · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaintSetTest.kt "icon tints follow theme roles"
  
- R12 Keyboard and settings icons migrated from hand-drawn paths and text glyphs (004, 006, 008, 009), chosen by key type or component (the delete key's layout "⌫" `label` stays as data but is not drawn):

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
  | comma menu "switch language" item | `language` | 0 |
  | emoji key | `mood` | 0 |
  | emoji panel search button | `search` | 0 |
  | emoji panel delete button (replaces the "⌫" text) | `backspace` | 0 |
  | settings top bar back (auto-mirrored in RTL) | `arrow_back` | 0 |
  | palette swatch selected (tinted `onAccent`) | `check` | 0 |

  If a symbol name doesn't exist upstream at the pinned commit, the closest Rounded symbol is proposed in the PR with a capture (new visual decision, owner). (020, 037)
  - AC1 Each key type and state (emoji key included), each `EnterAction`, and the emoji panel search and delete buttons → the registry id of the table; character keys → no icon · test: app/src/test/kotlin/io/github/acdc14/lino/theme/IconSetTest.kt "keys map to the table's icons"
  - AC2 Captures: shift off, on, caps lock, delete, emoji key, each Enter action, the emoji panel bar, the settings top bar and a selected palette swatch at 360 dp, light and dark, Lino and Graphite, and the debug gallery · manual: captures in `.evidence/020/`, owner confirms the look in the PR
  
- R13 Third-party record: the icon set's license and provenance live in `third_party/material-symbols/` (`LICENSE`, the upstream Apache-2.0 text; `README.md`: source URL, pinned commit, style axes, changes from upstream per Apache-2.0 §4(b), or "none"). In-app attribution and license text are shown by About (008, settings/R6, which covers bundled data). (020)
  - AC1 `third_party/material-symbols/LICENSE` exists and is the Apache License 2.0; README names the pinned commit · test: app/src/test/kotlin/io/github/acdc14/lino/theme/IconSetTest.kt "icon license is in the repo"
  

<!--
Living truth for one capability, in docs/specs/<capability>/spec.md.
The tracker applies each done change's delta here. Ids never change or get reused;
(NNN) is the change that introduced or last modified the requirement.
-->
