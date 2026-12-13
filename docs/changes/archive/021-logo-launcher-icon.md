# 021 Logo and launcher icon · brand · M

Goal: Replace the placeholder launcher icon with an original Lino logo picked by the owner from 2–3 concepts, delivered as an adaptive icon (with a themed-icon monochrome layer), light, dark and monochrome SVG sources, and the Play Store icon and feature graphic.
Depends on: theme/R1, theme/R2, theme/R3 (Lino palette and contrast pairs, 002)
Out of scope: in-app logo (settings, About, splash beyond the system default that shows the launcher icon), a wordmark or lockup with the name, README and GitHub Pages artwork (015 uses the sources), Play listing screenshots and text (015), animated icons, name changes (the name stays in `APP_NAME`; the trademark search is 015 release/R1).
Verify: local (needs: reference emulator for launcher captures; the owner's pick)

## Requirements
ADDED brand/R1 Logo concepts: Claude proposes 2–3 original concepts derived from the "Lino" direction (`design-system.md`), using the design skill, each rendered as a launcher icon (circle, squircle and rounded-square masks at 48 dp and 108 dp) in light, dark and monochrome, plus a 512×512 store icon preview. Candidates: (a) flax flower: five rounded petals in accent blue on linen; (b) lettermark: a lowercase "l" drawn as outlined paths (no font files) with the linen weave crossing it; (c) key plate: a matte key plate with a flax-flower glyph. The owner picks one (or a mix, which is captured again and confirmed); the pick supersedes the 2026-12-09 "Brand: none" row in `decisions.md`.
- AC1 Concept captures (each concept × light, dark, monochrome × masks, plus store preview) → in `.evidence/021/concepts/` · manual: captures listed in Result, each described
- AC2 Owner pick → new `decisions.md` row (date, concept, why, rejected concepts); the 2026-12-09 "Brand: none" row marked superseded by it; `design-system.md` gains a `## Brand` section (concept, colors as tokens, safe zone, sources) · manual: owner's pick quoted in the PR and the paths in Result
- AC3 Originality: no third-party marks, fonts, clip art or generated imagery from others' assets; the concepts were compared with the icons of the top keyboard apps in a Play Store search for "keyboard" and none reuses their shapes · manual: list of apps compared and the conclusion, in Result

ADDED brand/R2 Logo sources in `brand/src/` (SVG, hand-written, original): `logo-light.svg`, `logo-dark.svg` (dark-theme variant, `ui-ux.md` Themes), `logo-mono.svg` (single color), and the launcher layers `launcher-foreground.svg`, `launcher-background.svg`, `launcher-monochrome.svg` on the 108×108 adaptive-icon grid with the artwork inside the 66 dp safe zone. Colors are Lino palette values only: light uses the light palette, dark the dark palette.
- AC1 Every source file exists, parses as SVG and has a 108×108 viewBox (launcher layers) or a square viewBox (logos) · test: app/src/test/kotlin/io/github/acdc14/lino/brand/BrandAssetsTest.kt "svg sources exist with expected viewboxes"
- AC2 Every fill and stroke color in the light sources is a Lino light value, and in the dark source a Lino dark value; the monochrome sources use one color only · test: app/src/test/kotlin/io/github/acdc14/lino/brand/BrandAssetsTest.kt "logo colors come from the lino palette"
- AC3 Main logo shape vs its background ≥ 3:1 (non-text graphics, WCAG 1.4.11) in light and in dark · test: app/src/test/kotlin/io/github/acdc14/lino/brand/BrandAssetsTest.kt "logo contrast at least 3 to 1"
- AC4 Artwork bounds of every launcher foreground and monochrome path → inside the centered 66 dp safe zone · manual: mask captures in `.evidence/021/launcher/` (circle, squircle, rounded square, teardrop if the launcher offers it)

ADDED brand/R3 Adaptive launcher icon: `mipmap-anydpi/ic_launcher.xml` and `ic_launcher_round.xml` (adaptive icons with background, foreground and a dedicated monochrome layer for Android 13+ themed icons), vector drawables converted from the `brand/src/` launcher layers with the same path data; the manifest sets `android:icon` and `android:roundIcon`. The placeholder foreground and colors are removed. Applies to every launcher entry (the settings activity of 008 uses it unchanged).
- AC1 `ic_launcher` and `ic_launcher_round` → adaptive icons with background, foreground and monochrome layers; the monochrome layer is its own drawable, not the color foreground · test: app/src/test/kotlin/io/github/acdc14/lino/brand/LauncherIconTest.kt "adaptive icons have all three layers"
- AC2 Merged manifest of debug and release → application `icon` and `roundIcon` resolve to the adaptive icons · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "launcher icon and round icon are set"
- AC3 Path data of each launcher vector drawable → equals the path data of its `brand/src/` layer · test: app/src/test/kotlin/io/github/acdc14/lino/brand/LauncherIconTest.kt "launcher layers match svg sources"
- AC4 Placeholder resources (`ic_launcher_colors.xml`, the placeholder foreground) → gone; Lint passes with no unused resources · test: tools/check.sh (Lint `UnusedResources` as error)
- AC5 Installed on the reference emulator → home screen and app drawer show the icon in light and dark system theme, and with themed icons on (Wallpaper & style) the monochrome layer is tinted · manual: captures in `.evidence/021/launcher/`; if the emulator image has no themed-icon toggle, a capture from a device that has one, noted in Result

ADDED brand/R4 Play Store assets in `brand/store/`, exported from the SVG sources by `tools/brand-export.sh` (`set -euo pipefail`, runs the pinned Playwright image as the host UID, fails if an expected output is missing): `icon-512.png` (512×512, 32-bit PNG, full square, Play applies the mask) and `feature-graphic.png` (1024×500, 24-bit PNG without alpha, logo on linen with the weave, no text).
- AC1 Store icon → 512×512 PNG with alpha; feature graphic → 1024×500 PNG without alpha · test: app/src/test/kotlin/io/github/acdc14/lino/brand/BrandAssetsTest.kt "store assets have play sizes and formats"
- AC2 Running `tools/brand-export.sh` twice → identical files (`git status --porcelain` empty after the second run) · manual: Verify log, in Result
- AC3 Store icon and feature graphic → match the picked concept, logo centered and legible at Play listing size · manual: captures in `.evidence/021/store/`

MODIFIED project/R2 Kotlin app skeleton: single `app` module, application id `io.github.acdc14.lino`, minSdk 29, compileSdk and targetSdk at Play's current requirement for new apps (API 36), Gradle version catalog, dependency locking in strict mode for every configuration. An `InputMethodService` registered with `BIND_INPUT_METHOD` and an input method XML; it shows an empty view until 003. The product name lives in one string resource (`APP_NAME`) only. Adaptive launcher icon per brand/R3. (ACs unchanged)

## Lenses
security ✗ no permissions, data, network or app dependency; the Playwright image is method-pinned and pre-approved (`core.md`, Autonomy) · ui ✓ launcher icon, logo, store assets · data ✗ · performance ✗ vector drawables only, APK size delta negligible · ops ✗ assets only; the release itself is 015 · testing ✓

## Assumptions
- ui: screens and states → none new; the Android 12+ splash of the settings activity shows the launcher icon by default, no custom splash.
- ui: mockup → replaced by the concept captures (brand/R1), same flow as the palette pick in 002.
- ui: components → none; the brand gets its own `design-system.md` section.
- ui: motion → none; a static icon (no animated vector: nothing to explain).
- ui: copy → no new strings; the launcher label stays `APP_NAME`.
- ui: layout → adaptive-icon grid 108 dp, 66 dp safe zone; minSdk 29 ≥ 26, so no legacy raster mipmaps.
- ui: accessibility → 3:1 for the logo shape (brand/R2 AC3); the launcher reads the app label to TalkBack, no extra content description.
- Colors: Lino palette values only (no new hues); a concept that needs another color goes to the owner as a token addition.
- Feature graphic without text, so a rename (015 release/R1) doesn't force a new export and it needs no translation.
- Dark-theme variant: `logo-dark.svg` on the dark app background; used by 015's Pages and any later in-app or README use. The launcher itself has no dark variant on Android; the themed (monochrome) icon covers system theming.
- PNG export with the pinned Playwright image (headless Chromium renders the SVGs at exact sizes); no new tool in the app container.
- testing: SVG checks in a JVM unit test (XML parse, no new dependency); PNG sizes and alpha with `javax.imageio`; paths resolved from the Gradle project dir.
- Roadmap: 015 now depends on 021 (store icon and feature graphic for the listing); v1.0 includes 021. 008's launcher entry uses whatever icon exists when it ships, no change to 008.

## Plan
1. Concepts with the design skill as local SVG/HTML pages; captures to `.evidence/021/concepts/`; owner pick; `decisions.md` and `design-system.md` updates.
2. `brand/src/` SVGs of the picked concept; vector drawables and `mipmap-anydpi` adaptive icons; manifest `roundIcon`; remove placeholder resources.
3. `tools/brand-export.sh` and `brand/store/` PNGs.
4. `BrandAssetsTest`, `LauncherIconTest`, `ManifestTest` additions.
5. Verify on the reference emulator: launcher captures (light, dark, themed icons, masks).
- Tests: brand/R2 AC1–AC3, brand/R3 AC1–AC4, brand/R4 AC1 automated; the rest manual with captures.
- Risks: themed-icon toggle may be missing on the emulator image (fallback in brand/R3 AC5); SVG-to-vector conversion may need path normalization to keep AC3 exact.

## Result
- Owner pick: concept a2 (flax flower with rounded tips, veins and interlocking petals). The owner asked whether (a) could be confused with something else; a2 removes the notched tips (cherry blossom) and the straight gaps (camera aperture). Owner: "Usa a2". `decisions.md` 2026-12-13 row; the 2026-12-09 "Brand: none" row is marked superseded; `design-system.md` `## Brand`
- brand/R1 AC1 → `.evidence/021/concepts/`: `a_flax.png`, `b_lettermark.png`, `c_keyplate.png`, `a2_flax.png` (light, dark, themed monochrome × circle, squircle, rounded square at 108 and 48 px) and `*-store.png` (512 previews)
- brand/R1 AC3 → compared with Gboard (multicolour G), Microsoft SwiftKey (blue bird/S), Samsung Keyboard (keyboard glyph), Grammarly (green circle G), Typewise (hexagon), FlorisBoard (green-orange leaves over keys), HeliBoard and FUTO Keyboard (keyboard glyphs), from a "best Android keyboard apps 2026" search (the Play Store isn't reachable from here). None uses a five-petal flower or a flax motif. The geometry was computed by a throwaway script and committed as plain SVG paths: no clip art, fonts or third-party assets
- brand/R2 AC4, brand/R3 AC5 → `.evidence/021/launcher/`: `home-light.png`, `home-dark.png`, `drawer-light.png`, `drawer-dark.png`, `home-themed-light.png`, `home-themed-dark.png` (themed icons turned on through Launcher3's `grid_control/icon_themed` provider as root; the monochrome layer shows tinted). The AOSP image's Launcher3 offers only its rounded-square mask (no icon shape overlays or shape options), so `masks-shipped.png` renders the committed `brand/src` launcher layers in circle, squircle, rounded square and teardrop, colour and themed, at 216 and 96 px, with the 66 dp safe zone dashed: every petal stays inside it
- brand/R4 AC2 → `tools/brand-export.sh` run twice: identical md5 for both PNGs, `git status --porcelain` empty after the second run
- brand/R4 AC3 → `.evidence/021/store/` (copies of `brand/store/icon-512.png` (launcher visible square, full bleed) and `feature-graphic.png` (logo 380 px, centred on linen with the weave, no text))
- Lint `VectorPath` (800 characters) is an error under `warningsAsErrors`: petals are cubic Béziers at 0.1 precision, the weave is split into horizontal and vertical paths, and the monochrome layer into two paths
- Check: `.setout/run-check.sh` → pass (2973c60)
- Security review: lens not triggered (no permissions, data, network or app dependency); the Playwright image is method-pinned
- Reviews: ui CONCERNS (store evidence wasn't under the spec's `.evidence/021/store/` and only the rounded-square mask was captured on the emulator; both added: store copies and `masks-shipped.png` from the committed layers) · testing PASS (R3 AC3 broken: one pathData coordinate in `ic_launcher_foreground.xml`, "launcher layers match svg sources" failed; R2 AC2 broken: a non-palette fill in `logo-dark.svg`, "logo colors come from the lino palette" failed, and "logo contrast at least 3 to 1" too, as a side effect of the same color; both restored)
