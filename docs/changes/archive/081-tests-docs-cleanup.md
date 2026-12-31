# 081 Tests and docs cleanup · typing, theme, settings, suggestions, project · M

Goal: Every criterion the 2026-12 audit found weak has a test that fails when the code it names is broken, and specs, docs and unused code say what the app really does.
Depends on: typing/R10, R11, R12 (003, 018, 071), theme/R5, R8 (002, 055), settings/R1, R3, R4, R7 (008, 036), suggestions/R11, R12 (041, 044), editing/R6 (029), project/R7, R8 (017), release/R6 (015)
Out of scope: allocations in `onDraw` (082); splitting the service (083 to 085); the motion theme/R7 promises (086); any change to how the keyboard looks or types; the other audit ideas in the roadmap; version bump and release.
Verify: local (needs: KVM emulator)

Gaps found in an audit of `main` and in 079, checked again after 080. None is a defect the user sees today.

| # | Today |
|---|---|
| 1 | theme/R5 AC2 and theme/R8 AC1 test `PaintSetCache` and `WeaveCache`, which only the debug gallery uses. The keyboard, the strip, the panels and the search bar build paints and weave in their `theme` setter, which no test covers |
| 2 | typing/R12 AC4 calls `LayoutRepository.forLocale`, which the app never calls, and shows no keyboard |
| 3 | typing/R12 AC5 uses a bare `KeyboardView`: blocking work in the service's own `onKey` passes |
| 4 | typing/R11 AC4 asks for two matching screenshots; the script compares only the height where drawing starts |
| 5 | suggestions/R12 AC13: nothing counts searches, and no learned word is tried |
| 6 | settings/R4 AC1 says "each setting"; its test leaves out key hints, linen texture, side margins, glide typing and both gestures, and reads "first on long-press" from the settings, not from the keyboard |
| 7 | Every setting is listed by hand in `load` and in `change`; forgetting one in `change` loses it silently, and no test saves them all |
| 8 | `tools/test/osv-scan-test.sh` (project/R7) is run by nothing and named in no step |
| 9 | editing/R6 AC7 names a test that doesn't exist; the case is inside another one |
| 10 | suggestions/R11 AC9 (`stripKeepsTheKeyboardHeight`) measures the test host, which no longer shrinks with the keyboard: it can't fail |
| 11 | settings/R7 AC1 (`settingsPassAccessibilityChecks`) failed at times in CI on the sound dialog's contrast (2.17). Suspected: the test doesn't wait for the dialog's options, and takes the picture and the nodes at different moments |
| 12 | typing/R10 has two AC9 and two AC10 |
| 13 | Outdated texts and unused code, listed below |

## Requirements

Every new or changed test below is shown to fail with the code it names broken on purpose; each break is one line in Result.

MODIFIED theme/R5: unchanged text; `PaintSetCache` goes.
- AC1 unchanged.
- AC2 Keyboard shown twice with an equal theme → the keyboard, the strip, both panels and the search bar keep the same paint set; another palette → a new one in each · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaintSetTest.kt "paints rebuilt only on theme change"

MODIFIED theme/R8: unchanged text; `WeaveCache` goes.
- AC1 The same shows → each of the same views keeps its weave; another palette → a new one · test: app/src/test/kotlin/io/github/acdc14/lino/theme/WeaveTest.kt "weave generated once per theme"
- AC2 to AC5 unchanged.

MODIFIED typing/R10: unchanged text; its repeated ids are renumbered. AC1 to AC8 and AC11 to AC15 unchanged, and AC9 and AC10 stay for the headset and the headphones hint.
- AC16 (was the second AC9, 047) password field, alternatives of "e" and "q" · test: unchanged, "password field obscures alternatives"
- AC17 (was the second AC10, 047) text field, "q" and "e" by long click · test: unchanged, "digits reachable by long click"

MODIFIED typing/R11: unchanged text; only AC4's test changes.
- AC4 First show after a cold boot, settled → its keyboard area matches the second show's within a small pixel tolerance, contents included, and no key plate is inside the nav bar inset · test: tools/docker/first-show-check.sh (AC4); app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "a transient zero inset never shrinks the keyboard"

MODIFIED typing/R12: unchanged text. AC1 unchanged (082).
- AC4 The service shows the keyboard 5 times, es and en enabled, switching language in between → each layout file read once · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LinoInputMethodServiceTest.kt "layouts parsed once"
- AC5 Through the service, with the layout store, the emoji, suggestion and glide loaders and the preferences' writer blocked: tap a letter, space and delete → pressed state drawn and text changed without waiting on any of them · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "touch path never waits on background work"

MODIFIED settings/R1: "placeholder icon" becomes "Lino's icon" (021), and the sections are Setup, Languages, Appearance, Typing, Sound and vibration, Privacy, About. ACs unchanged.

MODIFIED settings/R3: unchanged text; AC1 to AC28 unchanged.
- AC29 Every setting changed from its default, saved and loaded by a new repository on the same file → the same settings. A setting left at its default in the test fails it, so a new one can't be forgotten · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "every setting survives a save and reload"

MODIFIED settings/R4: unchanged text; AC2 to AC7 unchanged.
- AC1 Each setting that changes the open keyboard, key hints, linen texture, side margins, first on long-press, glide typing and both gestures included → what the keyboard draws or does at the next show reflects it, read from the keyboard and not from the stored settings · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "keyboard applies settings on show", "looks apply on show", "gestures apply on show", "offensive words apply on show"

MODIFIED settings/R7: unchanged text; the other ACs unchanged.
- AC1 Settings screens and dialogs under the accessibility checks, each once its own content is on screen and with picture and nodes of the same moment → no errors, and no text contrast errors or warnings; in Verify, 20 runs in a row with the emulator's animation scales at 1 and 5 with them at 10, counted in Result · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAccessibilityTest.kt "settingsPassAccessibilityChecks"

MODIFIED suggestions/R11: unchanged text; the other ACs unchanged.
- AC9 E2E: text field focused → keyboard open; type "cancio" and tap "canción" → field "canción ", and the keyboard's own top edge and height on screen are the same before typing, with suggestions and after the tap · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SuggestionsE2ETest.kt "stripKeepsTheKeyboardHeight"

MODIFIED suggestions/R12: unchanged text; the other ACs unchanged.
- AC13 The search runs off the main thread; searches are counted: none for a word of 2 letters, none for a learned one, none for a lookup a newer key replaced, one for an unknown word of 4 · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "corrections never delay typing"

MODIFIED editing/R6: AC7's test becomes app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "invalid layout is rejected", which has the case. The rest unchanged.

MODIFIED project/R8: "Reviewed monthly with `tools/osv-scan.sh`" becomes "Reviewed monthly with `tools/test/osv-scan-test.sh`, which proves the scan still finds a known vulnerability, and then `tools/osv-scan.sh`". The rest unchanged, and `CLAUDE.md` names the script beside the check.
- AC6 `tools/test/osv-scan-test.sh` run in this change → its four cases pass · test: tools/test/osv-scan-test.sh

MODIFIED release/R6: unchanged text; the notice's paragraph on recent emoji names every field the code skips, in the app and in `PRIVACY.md` (owner's decision):
  - en "Recent emoji: the last 30 you used, except in password, email or web address fields, in terminals and in private typing."
  - es "Emojis recientes: los últimos 30 que has usado, salvo en campos de contraseña, correo o dirección web, en terminales y en escritura privada."
- AC1 to AC3 unchanged.
- AC4 Wording signed off by the owner → done for this paragraph, with the text above · manual: the owner's answer, in Result

### Texts and unused code
- `docs/layouts.md`: the number pad shows `,` and `.` in every number field except numeric passwords (field-layouts/R2).
- `docs/decisions.md`, utility gestures (2026-12-09): glide typing is no longer sent to Ideas nor "in v1" rejected; it shipped on by default (061). The replaced wording goes to `docs/decisions-archive.md`.
- `docs/security.md`, data inventory: recent emoji, with the fields of release/R6.
- Deleted: `PaintSetCache`, `WeaveCache`, `LayoutRepository.forLocale` (its tests use `find` and `fallback`), `easing()` in `ComposeTheme.kt` and `PaletteSwatch` (the gallery uses `Swatch`, as the settings do).
- Kept: `Motion.popupEnter`, `popupExit` and `panelSwap`, which 086 puts to use; the easings, the medium and long durations and `Spacing.XXL`, which are tokens of `design-system.md`.

## Lenses
security ✗ no data, permission or input changes; the notice only describes what the code already does · ui ✓ one sentence of the privacy notice, the only visible change · data ✗ stored formats unchanged · performance ✗ the criteria are tested better, the code they cover stays · ops ✗ · testing ✓

## Assumptions
- A requirement whose text doesn't change is still listed as MODIFIED when a criterion or its test does.
- ids: typing/R10's first AC9 and AC10 (019) keep theirs; the later ones (047) move to the next free numbers. Archived change files aren't rewritten.
- 11 is a suspicion: if no run fails on the parent commit even with slow animations, Result says so and the fix stays, since waiting for the dialog is right anyway.
- Exact theme equality is what keeps paints and weave: the test resolves the theme again for the second show, as the keyboard does.
- The scan's test needs Docker and the network, so it isn't in the pre-commit check.
- Seams that tests need (a counting layout source, a search counter) are internal and change nothing in the app.
- ui: screens and states, components, motion, navigation, forms → none new; copy → both languages, equal in the app and `PRIVACY.md` (release/R6 AC3); layout and accessibility → the notice's page is as it was.
- testing: levels → JVM tests, two E2E tests and the script after a boot; test data → fixtures.
- testing: Verify scenario → `tools/e2e.sh`, which runs the first-show check, and `tools/test/osv-scan-test.sh`.

## Plan
1. `theme/PaintSet`, `theme/Weave`: the caches go; the gallery builds its paints in its `theme` setter, as the keyboard's views do; those views show their `paints` to the tests.
2. `ime/LinoInputMethodService`: `layoutSource`, a seam to count and block layout reads. `suggest/SuggestedCorrections` and `SuggestionEngine`: a callback each time the dictionary is searched.
3. Unused code and texts, as listed.
4. `tools/docker/first-show-check.sh`: keeps the first show's screenshot and compares its keyboard with the second's.
5. E2E: `KeyboardDriver.top()` moves from `EmojiE2ETest` for `stripKeepsTheKeyboardHeight`; the accessibility checks wait for each page's own text and take the picture before and after the nodes.
- Tests: the ones the ACs name, in place of the weak ones.
- Risks: a test that passes for another reason: each is run with its code broken; the emulator is slow with animations at 10.

## Result
- Approved: in session, 2026-12-30
- Spec recheck: 2026-12-30, right but for two details. typing/R10's AC13 to AC15 were already taken (071, 072), so the repeated ids become AC16 and AC17, the next free numbers as the assumption says. Gap 7 is narrower than written: since 066 "each change writes one key" saves every setting; AC29 adds the reload from the file and names the setting left out
- Owner decision: theme/R7 keeps its motion, built in 086 and out of this change; the privacy notice names every field where recent emoji are skipped · in session, 2026-12-30
- Tests broken on purpose, each caught by its test and the code restored: paints and weave rebuilt on every theme set in the keyboard, the panels, the strip and the search ("paints rebuilt only on theme change", "weave generated once per theme"); layout cache removed ("layouts parsed once"); clipboard setting not saved ("every setting survives a save and reload"); learned-word check, minimum length and the two superseded-lookup guards removed ("corrections never delay typing"); hints, side margin, linen and long-press-first ignored ("looks apply on show"); glide, cursor and delete gestures ignored ("gestures apply on show"); a key waiting on the suggestion loader ("touch path never waits on background work")
- Also broken on the emulator (API 36): the strip 8 dp taller with words, caught by "stripKeepsTheKeyboardHeight" (1440 against 1464); the hints missing on the first show, caught by the first-show comparison (2566 pixels, 0 with the code whole)
- Accessibility checks' intermittent failure: reproduced with the old test (contrast 2.17 read on a dialog still fading, 2 of 8 runs); the new test passed 27 of 27, 5 of them with animations at 10
- Verify: 2026-12-31, `tools/e2e.sh` on API 36: 98 tests and both first-show checks pass; `tools/test/osv-scan-test.sh` passes. On a slow, just booted emulator the first show once came after 6 s (limit 5 s) in a check this change doesn't touch; it passed in the two runs that followed
- Captures: the notice in both languages, light and dark: `.evidence/081/`
- ui: PASS, 2026-12-31: the notice says what the code does, in both languages; the cleanup leaves the look unchanged
- testing: PASS, 2026-12-31: AC13 (suggestions/R12) and AC29 (settings/R3) broken again another way, both caught
