# 002 Design system · theme · M

Goal: One theme model (tokens, palettes, light/dark/system, dynamic color) that both the Canvas keyboard and the Compose settings consume, with AA contrast enforced by tests.
Depends on: project/R2, project/R3
Out of scope: the keyboard view and layouts (003), the theme and palette pickers (008), any screen beyond a debug-only gallery.
Verify: local (needs: KVM emulator)

## Requirements
ADDED theme/R1 Token set: color roles (keyboard background, key, function key, key pressed, function key pressed, text, secondary text, accent, accent pressed, on accent, popup surface, app background, card), type (key label, key label small, popup label, strip text; settings on the M3 type scale with system serif headings), spacing scale (4 dp base), radius (key 7 dp, popup, card), elevation (popup, card), row pitch (low 48 · normal 54 · high 60 dp), motion (short 150 · medium 250 · long 400 ms; standard, enter, exit easings). Recorded in `docs/design-system.md`.
- AC1 Every palette, light and dark → defines every color role · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaletteTest.kt "every palette defines every token"
- AC2 Components read duration and easing from motion tokens → no literal durations in theme or view code · test: app/src/test/kotlin/io/github/acdc14/lino/theme/MotionTest.kt "components read motion from tokens"

ADDED theme/R2 Palettes are data: one JSON file per palette in `assets/palettes/` (id, name key, light and dark values as hex). Lino is the default (values in `design-system.md`); 3–4 extra palettes proposed with captures and picked by the owner. Adding a palette = adding one file and its name key, no code changes. A file that fails validation (missing role, bad hex, duplicate id) is skipped and logged; Lino always loads.
- AC1 A fixture palette file added to the test assets → listed and resolvable without code changes · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaletteRepositoryTest.kt "new palette file is discovered"
- AC2 A palette file missing a role or with a bad hex → skipped, the others load · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaletteRepositoryTest.kt "invalid palette is skipped"
- AC3 Owner picks the extra palettes from captures of the gallery → names and hex values recorded in `design-system.md` · manual: captures in `.evidence/002/` and the owner's pick in the PR

ADDED theme/R3 Contrast: the used text/surface pairs (listed in `design-system.md`) meet WCAG AA (4.5:1) and accent indicators meet 3:1 against their surface, in every palette and mode. A recorded Lino value that fails is reported to the owner with an adjusted value before it changes.
- AC1 Every palette, light and dark → every listed pair passes · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ContrastTest.kt "all token pairs meet AA"
- AC2 Dynamic color mapped from sample system palettes (Robolectric defaults and two fixtures) → every listed pair passes · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ContrastTest.kt "dynamic mapping meets AA"

ADDED theme/R4 Theme resolution: mode (system, light, dark; default system) × palette (default Lino) → one resolved `LinoTheme`. System mode follows the configuration's night flag. Dynamic color (API 31+) is read from the system color resources by a recorded tone mapping, re-read each time the keyboard is shown; below API 31 dynamic is not offered and a stored dynamic choice resolves to Lino.
- AC1 Mode system with night on/off → dark/light values · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ThemeResolverTest.kt "system mode follows night flag"
- AC2 Dynamic on API 30 → Lino · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ThemeResolverTest.kt "dynamic falls back to lino below 31"
- AC3 Dynamic on API 31 with changed system colors between two shows → the second show uses the new colors · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ThemeResolverTest.kt "dynamic is re-read on show"

ADDED theme/R5 One model, two renderers: a Canvas paint set built from `LinoTheme` (rebuilt only when the theme changes, never in `onDraw`), and a Compose `LinoTheme` that maps tokens to M3 color scheme, typography and shapes (dynamic: Compose's dynamic schemes, per `decisions.md`).
- AC1 Compose mapping → M3 `surface`, `primary`, `onPrimary`, `background` equal the token values for each palette · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ComposeThemeTest.kt "m3 scheme maps tokens"
- AC2 Same theme shown twice → paint set not rebuilt · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaintSetTest.kt "paints rebuilt only on theme change"

ADDED theme/R6 Components with states, drawn from tokens and documented in `design-system.md`: key plate (normal, pressed, function, action/accent, shift on, caps lock), key press popup, long-press popup (item normal, selected), suggestion item (normal, pressed, highlighted), emoji cell (normal, pressed), panel tab (selected, unselected), linen weave background; settings: M3 list item with switch, single-choice dialog, palette swatch (selected shows a check mark), section header. Shift on and caps lock differ by shape, not color alone. A debug-only gallery activity renders every component and state for each palette and mode.
- AC1 Gallery at 360 dp, every palette, light and dark → states distinguishable, weave barely visible, no clipping · manual: captures in `.evidence/002/`
- AC2 Caps lock vs shift on → different icon glyphs, not only color · test: app/src/test/kotlin/io/github/acdc14/lino/theme/KeyStateTest.kt "caps lock differs from shift by glyph"
- AC3 Release manifest → no gallery activity · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "release has no gallery activity"

ADDED theme/R7 Motion: popups appear in the same frame with no enter animation (typing feedback); panel swaps and popup exits use the short token; with system animations off (`ANIMATOR_DURATION_SCALE` 0) every transition is instant.
- AC1 Animator scale 0 → resolved durations are 0 · test: app/src/test/kotlin/io/github/acdc14/lino/theme/MotionTest.kt "reduced motion disables transitions"

ADDED theme/R8 Weave texture: generated once per resolved theme and cached as a shader; drawing it allocates nothing per frame.
- AC1 Two draws with the same theme → one texture generation · test: app/src/test/kotlin/io/github/acdc14/lino/theme/WeaveTest.kt "weave generated once per theme"

## Mockup
Gallery (debug only), one screen per palette, scrolling:
```
[Lino ▾] [Light|Dark]
 keys:    [ q ] [ q* ] [⇧] [⇪] [⌫] [ ⏎ ]
 popups:  ( Q )   [ é | è | ê ]
 strip:   hola | Hola | holas*
 emoji:   😀 😀*   tabs: [🕘] [😀]
 settings: Title ........ (o)  Palette: ● Lino ›
```

## Lenses
security ✗ · ui ✓ tokens, palettes, components · data ✗ · performance ✓ paint cache, weave, dynamic re-read on show · ops ✗ · testing ✓

## Assumptions
- ui: palettes as data files in assets (ui-ux.md, Themes: "adding a theme means adding one token set (file)").
- ui: row pitch low 48 / normal 54 / high 60 dp. Normal = the recorded key height 48 dp plus the 6 dp gap. Hit areas include the gap share, so every height keeps the ≥ 48 dp touch target (`decisions.md` Exceptions); low draws a 42 dp plate.
- ui: animations → popups appear without animation, because key feedback must land in the same frame (product.md Quality); exits and panel swaps use the short token.
- ui: contrast pairs → only the pairs the components use (key plates identified by their labels, so plate vs background has no 3:1 requirement).
- ui: copy → palette names are translation keys (`PALETTE_*`) in en and es.

## Plan
1. `theme/` domain: tokens, palette model, JSON parser and validator, resolver, contrast math, tone mapping for dynamic.
2. Canvas paint set and weave; Compose `LinoTheme`.
3. Debug gallery activity; candidate palettes via the design skill; captures; owner picks.
4. Update `docs/design-system.md` (tokens, pairs, components, patterns).
- Tests: R1–R8 as listed, Robolectric for API 30/31.
- Risks: a recorded Lino pair may fail AA (secondary text on keyboard background is close); fix is a value change the owner approves.

## Result
- Build: theme domain (`theme/`), palettes as JSON (`assets/palettes/`), Canvas renderer (`PaintSet`, `Weave`, `KeyboardPainter`), Compose `LinoComposeTheme` + settings components, debug `ThemeGalleryActivity`. Compose BOM 2026.06.01 (material3 1.4.0): 2026.12.00 needs compileSdk 37, left for a later change.
- Tests: 30 unit tests pass in debug and release; check OK (`.setout/run-check.sh` via the pre-commit hook).
- R3: recorded Lino light secondary text #5A6660 failed AA on the keyboard background (4.29:1); changed to #56625C (4.56:1), owner-approved 2026-12-09.
- Verify (reference emulator, 360 dp, `.evidence/002/`, 30 captures, retaken after the owner decisions): en × {lino, slate, clay, lavender, graphite, dynamic} × {light, dark}, es × lino × {light, dark}, en lino light at font scale 1.3; `-top` = controls + keyboard components + first settings rows, `-bottom` = swatches + single-choice list. All states visible, weave subtle, no clipping at 360 dp or 1.3×, es names translated. Verify found and fixed: weave painted over the whole window (now clipped to its view) and M3 containers using default lilac (now mapped to tokens, regression assert in `ComposeThemeTest`).
- Review:
  - performance PASS: paints cached per theme, weave generated once, no allocation in draw paths, dynamic re-read on every resolve.
  - ui CONCERNS: dark press popup weakly separated from key plates (owner decision pending); key plates vs background low contrast by design (documented); palette list order to settle in 008; touch sizes moved to tokens (fixed).
  - testing PASS: 15 test-backed ACs have real tests; 4 mutations (motion scale, weave cache, caps glyph, dynamic below 31) each caught.
- Owner decisions 2026-12-09: R2 AC3 extra palettes slate, clay, lavender, graphite (sage dropped to stay within 4); dark popups get a 1 dp outline (ui concern resolved, `PaintSetTest` "popups have an outline only in dark"); keep the key plate bottom edge (compared with a flat variant, `.evidence/002/no-edge/`).
- Manual checks: owner visual review of `.evidence/002/` captures.
