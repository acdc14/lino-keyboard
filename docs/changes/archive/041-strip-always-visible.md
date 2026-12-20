# 041 Strip always visible · suggestions, theme, typing · M

Goal: The suggestion strip is there from the moment the keyboard opens wherever the field allows suggestions, so the keyboard's height never jumps while typing; a slimmer strip and number row give part of that height back.
Depends on: suggestions/R5 (011), suggestions/R8 (027), suggestions/R9 (028), typing/R8, R11, R15 (003, 031, 035), theme/R1, R9 (002, 025). Build order: after 040
Out of scope: what the strip offers (042, 044); filling the empty strip with anything; a setting to hide it; fields without suggestions; the letter rows' heights and the height setting; the emoji search bar (48 dp); README images (retaken with the next release); version bump and release (its notes must mention the taller keyboard at opening).
Verify: local (needs: KVM emulator)

Requirement change (owner, session 2026-12-19): reverses 028. Session 2026-12-20: strip 48 → 40 dp, number row 44 dp at every height, letters unchanged.

## Requirements

Height of keys plus strip, in fields with suggestions (without navigation bar); in brackets, today once the strip has appeared:

| Setting | Number row off | Number row on |
|---|---|---|
| low, and landscape at any setting | 240 dp (248) | 284 dp (296) |
| normal | 264 dp (272) | 308 dp (326) |
| high | 288 dp (296) | 332 dp (356) |

REMOVED suggestions/R9 Strip on demand (replaced by suggestions/R11).

ADDED suggestions/R11 Strip always visible: the strip is 40 dp tall (theme/R1), its slots, add icon and emoji slot included. Where the field policy allows suggestions, the strip shows from the keyboard's first frame, with the number row on or off, on every page and above the emoji panel; blank (background only, no dividers) when it has nothing to offer. Emoji search puts its 48 dp bar in the strip's place (emoji/R3). Typing, candidates, pages, languages and the emoji panel never change the keyboard's height or its insets; only a field with another policy, emoji search, a setting or a rotation does. Fields whose policy turns suggestions off show no strip (suggestions/R5). An empty strip has no accessibility nodes, announces nothing, and its touches do nothing and don't reach the app.
- AC1 Show the keyboard in an empty text field → strip visible and blank; content and visible top insets at the strip's top; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripVisibilityTest.kt "strip shows when the keyboard opens"
- AC2 From opening: type "zzq" (no candidates), "cancio", delete it, switch language, symbols pages, open and close the emoji panel → same height and insets at every step; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "height never changes while typing"
- AC3 Hide the keyboard window and show it again; recreate the input view (rotation) → strip visible in both · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripVisibilityTest.kt "strip shows at every opening"
- AC4 Text field → password field → no strip, insets at the keys; back to the text field → strip; a no-suggestions field and a number field opened first → no strip · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripVisibilityTest.kt "policy fields never show the strip"
- AC5 Each height, number row on and off, portrait and landscape, at 360 dp → the heights of the table; strip right above the top row; keys' geometry equal with the strip blank and full · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripVisibilityTest.kt "heights and number row keep keys in place"
- AC6 Emoji panel opened before typing → blank strip above it; emoji search → the search bar, no strip · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "strip stays above the panel"
- AC7 Blank strip: no accessibility nodes, no announcement; a tap on it does nothing and stays inside the keyboard's touchable region; with candidates → slots labeled per suggestions/R5 AC4 · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "blank strip exposes no nodes"
- AC8 Key that brings the first candidates, with the engine's results delayed (fake) → the character commits and its pressed state draws without waiting · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripVisibilityTest.kt "results never delay key feedback"
- AC9 E2E: focus the host's text field → keyboard open; type "cancio" and tap "canción" → field "canción ", and the host's visible area had the same height before and after typing · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SuggestionsE2ETest.kt "stripKeepsTheKeyboardHeight"
- AC10 Recording at 360 dp, light and dark, in the test host: open, type, switch fields, close and reopen → no height change while typing, no flicker · manual: `.evidence/041/`
- AC11 Captures at opening: each height, number row on and off, portrait; landscape with the number row on; light and dark → blank strip with the keyboard's background, host field still visible in landscape · manual: `.evidence/041/open/`
- AC12 Strip at 40 dp, font scale 1.0 and 2.0: words with accents and descenders, an emoji, the add icon and the check → each fits inside its slot · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "content fits the 40 dp strip"
- AC13 Before and after at 360 dp, each height, number row on and off, light and dark: strip with three words and an emoji, letters and symbols pages → slimmer strip and number row, letters the same size, nothing clipped · manual: `.evidence/041/before/` (parent commit) and `.evidence/041/after/`

MODIFIED suggestions/R5: adds "It is always visible there (suggestions/R11)" after "Hidden where the field policy turns suggestions off (keyboard is shorter by the strip height)". ACs unchanged.

MODIFIED suggestions/R8: "a fixed 48 dp square emoji slot" becomes "a fixed emoji slot, 48 dp wide and as tall as the strip". Rest unchanged.
- AC11 Dense surface, largest content at 360 dp: three long words (ellipsized) plus a ZWJ or flag emoji → word slots keep the same bounds with and without an emoji, the emoji slot 48 × 40 dp at the strip's right end, nothing overlaps, each target ≥ 48 dp wide and 40 dp tall · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "emoji slot keeps word slots in place"

MODIFIED theme/R1 Token set: adds "suggestion strip height 40 dp, number row pitch 44 dp at every height (plate 38 dp)". ACs unchanged.
- AC5 Tokens → strip 40 dp, number row 44 dp · test: app/src/test/kotlin/io/github/acdc14/lino/theme/RowPitchTest.kt "strip and number row heights"

MODIFIED theme/R9 Number row strip: "The row keeps the selected row pitch (theme/R1; 48 dp in landscape) and its hit areas" becomes "The row is 44 dp tall at every height setting (theme/R1), its hit areas 48 dp with the top padding", and the band ends at its bottom. Rest unchanged.
- AC5 Number row on at each pitch, portrait and landscape, at 360 dp → the number row is 44 dp tall, its hit areas at least 48 dp, and the letter rows keep the selected pitch; digit labels inside their plate area at font scale 1.0 and 2.0 · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "number row is 44 dp at every height"

MODIFIED typing/R11: text unchanged.
- AC9 es and en at 360 dp, each height, number row off and on, every page → keys' area height: low 200 / normal 224 / high 248 dp with the number row off, 244 / 268 / 292 dp with it on · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "keyboard height at each setting"

MODIFIED typing/R15: the reference "suggestions/R9 AC5" becomes "suggestions/R11"; "uses the selected row pitch for every row" adds "except the number row (theme/R9)"; the empty area on the symbols pages is as tall as the number row. ACs unchanged except:
- AC1 es and en, number row on and off, every RowPitch, each layer at 360 dp → every key below the number row has plate height = pitch − gap and hit height = pitch (inner rows), equal to the letters'; keyboard height equal to the letters' · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "every page keeps the letters' key size"
- AC2 Number row on, every RowPitch → on symbols and symbols2, each of the 4 rows' top and bottom equal the letters' rows 2–5; the area from the keyboard top to the first symbols row is as tall as the number row's · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "symbols pages line up with the letters' bottom rows"

## Lenses
security ✗ · ui ✓ · data ✗ · performance ✓ · ops ✗ · testing ✓

## Assumptions
- ui: components → the existing strip, blank as it is today above the emoji panel; mockup → none; motion → none, nothing appears or leaves.
- ui: smallest space → landscape with the number row takes 284 of 360 dp, 12 less than today once a word is typed; AC11 shows it.
- ui: touch targets → the strip's are 40 dp tall, below the 48 dp minimum: an exception the owner approved (session 2026-12-20). They are at least 48 dp wide and no other hit area gets smaller than 48 dp.
- ui: the emoji panel keeps the keyboard's height, so with the number row on its grid is up to 12 dp shorter; its cells keep their size.
- performance: critical flow (keyboard shown) → one more view with a cached background in the first frame; measured in 016 (perf/R4 AC3), no number per change (`decisions.md`, 2026-12-10).
- testing: levels → unit and E2E (typing is a critical flow); captures for the look. Error cases → fields without suggestions.

## Plan
1. `theme/Tokens.kt`: strip height and number row pitch; `SuggestionStripView`, `KeyboardGeometry` and `KeyboardView.onMeasure` use them.
2. `ImeFrame`: drop `stripShown`; the strip follows `suggestions` and the mode.
3. `LinoInputMethodService`: drop `stripShown`, `revealStrip` and the `onWindowHidden` reset.
4. `docs/design-system.md`: Suggestion strip (always visible where the field allows suggestions, blank when empty, 40 dp) and Number row strip (44 dp at every height). `docs/decisions.md`, new row: "2026-12-19 | The suggestion strip is always visible where the field allows suggestions (041, reverses 028) | No height jump while typing (owner) | Strip on demand"; `## Exceptions`, new row: "2026-12-20 | ui-ux.md: touch targets ≥ 48 dp | Suggestion strip: 40 dp tall, slots ≥ 48 dp wide | The always-visible strip felt too tall (owner)".
- Tests: `StripOnDemandTest` becomes `StripVisibilityTest`; `InsetsTest` "strip appears without moving the keys" becomes AC2's test, and "layer switch keeps height and insets" stays; `EmojiPanelTest` "panel follows strip visibility", `KeyboardAccessibilityTest` "hidden strip exposes no nodes", `SuggestionsE2ETest` "stripAppearsWhenNeeded" and `StripOnDemandCaptureE2ETest` are replaced by the ones above.
- Risks: the field policy must be applied before the first measure, or the first frame would jump (AC1, AC10); tests that set `stripShown` by hand.

## Result
- Check: `.setout/run-check.sh` → pass
- Verify: `tools/e2e.sh` → OK (43 tests), with the first keyboard show after a boot at its new height (`first-show-check.sh`: strip 0 → 40 dp)
- Manual: suggestions/R11 AC10 → recorded light and dark, the keyboard's top measured in every frame: 264 dp from opening to closing while typing, also in the other field and after reopening; it only moves in the system's open and close animation
- Manual: suggestions/R11 AC11, AC13 → captures before and after, each height, number row off and on, light and dark, plus landscape: blank strip with the keyboard's background, letters the same size, nothing clipped; in landscape the focused field stays visible
- Reviews: ui PASS · performance PASS (measured in 016) · testing PASS (broke suggestions/R11 AC2 and theme/R9 AC5: their tests failed both times)
- Owner decision: number row 48 → 44 dp, strip stays at 40 dp · session 2026-12-20, after the reviews
- Review after the 44 dp decision: ui PASS; check, E2E (43 tests), captures and recording repeated with it
