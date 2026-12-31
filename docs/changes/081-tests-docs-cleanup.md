# 081 Tests and docs cleanup · typing, theme, settings, suggestions, project · M

Goal: Every criterion the 2026-12 audit found weak has a test that fails when the code it names is broken, and specs, docs and unused code say what the app really does.
Depends on: typing/R10, R11, R12 (003, 018, 071), theme/R5, R7, R8 (002, 055), settings/R1, R3, R4, R7 (008, 036), suggestions/R11, R12 (041, 044), editing/R6 (029), project/R7, R8 (017), release/R6 (015)
Out of scope: allocations in `onDraw` (082); splitting the service (083 to 085); new motion; any change to how the keyboard looks or types; the other audit ideas in the roadmap; version bump and release.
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
| 12 | theme/R7 promises motion on popup exits and panel swaps that the code never had |
| 13 | typing/R10 has two AC9 and two AC10 |
| 14 | Outdated texts and unused code, listed below |

## Requirements

Every new or changed test below is shown to fail with the code it names broken on purpose; each break is one line in Result.

MODIFIED theme/R5: unchanged text; `PaintSetCache` goes.
- AC1 unchanged.
- AC2 Keyboard shown twice with an equal theme → the keyboard, the strip, both panels and the search bar keep the same paint set; another palette → a new one in each · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaintSetTest.kt "paints rebuilt only on theme change"

MODIFIED theme/R8: unchanged text; `WeaveCache` goes.
- AC1 The same shows → each of the same views keeps its weave; another palette → a new one · test: app/src/test/kotlin/io/github/acdc14/lino/theme/WeaveTest.kt "weave generated once per theme"
- AC2 to AC5 unchanged.

MODIFIED theme/R7 Motion: popups, panel swaps and popup exits are instant; the glide trail fades with the short token (glide/R5); with system animations off (`ANIMATOR_DURATION_SCALE` 0) every transition is instant. [NEEDS CLARIFICATION: panel swaps and popup exits have always been instant, against theme/R7. (a) recommended: the spec says instant, as here, and the unused values go; (b) the spec stays and the animations become a change of their own, with this requirement left out of 081]
- AC1 Animator scale 0 → resolved durations are 0 · test: app/src/test/kotlin/io/github/acdc14/lino/theme/MotionTest.kt "reduced motion disables transitions"
- AC2 Key released, long-press popup closed, emoji panel opened and left → the very next frame drawn shows the final state, with no time advanced · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popups and panels change at once"

MODIFIED typing/R10: unchanged text; its repeated ids are renumbered. AC1 to AC8, AC11 and AC12 unchanged, and AC9 and AC10 stay for the headset and the headphones hint.
- AC13 (was the second AC9, 047) password field, alternatives of "e" and "q" · test: unchanged, "password field obscures alternatives"
- AC14 (was the second AC10, 047) text field, "q" and "e" by long click · test: unchanged, "digits reachable by long click"

MODIFIED typing/R11: unchanged text; only AC4's test changes.
- AC4 First show after a cold boot, settled → its keyboard area matches the second show's within a small pixel tolerance, contents included, and no key plate is inside the nav bar inset · test: tools/docker/first-show-check.sh (AC4); app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "a transient zero inset never shrinks the keyboard"

MODIFIED typing/R12: unchanged text. AC1 unchanged (082).
- AC4 The service shows the keyboard 5 times, es and en enabled, switching language in between → each layout file read once · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LinoInputMethodServiceTest.kt "layouts parsed once"
- AC5 Through the service, with the layout store, the emoji, suggestion and glide loaders and the preferences' writer blocked: tap a letter, space and delete → pressed state drawn and text changed without waiting on any of them · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "touch path never waits on background work"

MODIFIED settings/R1: "placeholder icon" becomes "Lino's icon" (021), and the sections are Setup, Languages, Appearance, Typing, Sound and vibration, Privacy, About. ACs unchanged.

MODIFIED settings/R3: unchanged text; AC1 to AC28 unchanged.
- AC29 Every setting changed from its default, saved and loaded by a new repository on the same file → the same settings. A setting left at its default in the test fails it, so a new one can't be forgotten · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "every setting survives a save and reload"

MODIFIED settings/R4: unchanged text; AC2 to AC7 unchanged.
- AC1 Each setting that changes the open keyboard, key hints, linen texture, side margins, first on long-press, glide typing and both gestures included → what the keyboard draws or does at the next show reflects it, read from the keyboard and not from the stored settings · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "keyboard applies settings on show", "offensive words apply on show"

MODIFIED settings/R7: unchanged text; the other ACs unchanged.
- AC1 Settings screens and dialogs under the accessibility checks, each once its own content is on screen and with picture and nodes of the same moment → no errors, and no text contrast errors or warnings; in Verify, 20 runs in a row with the emulator's animation scales at 1 and 5 with them at 10, counted in Result · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAccessibilityTest.kt "settingsPassAccessibilityChecks"

MODIFIED suggestions/R11: unchanged text; the other ACs unchanged.
- AC9 E2E: text field focused → keyboard open; type "cancio" and tap "canción" → field "canción ", and the keyboard's own top edge and height on screen are the same before typing, with suggestions and after the tap · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SuggestionsE2ETest.kt "stripKeepsTheKeyboardHeight"

MODIFIED suggestions/R12: unchanged text; the other ACs unchanged.
- AC13 The search runs off the main thread; searches are counted: none for a word of 2 letters, none for a learned one, none for a lookup a newer key replaced, one for an unknown word of 4 · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "corrections never delay typing"

MODIFIED editing/R6: AC7's test becomes app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "invalid layout is rejected", which has the case. The rest unchanged.

MODIFIED project/R8: "Reviewed monthly with `tools/osv-scan.sh`" becomes "Reviewed monthly with `tools/test/osv-scan-test.sh`, which proves the scan still finds a known vulnerability, and then `tools/osv-scan.sh`". The rest unchanged, and `CLAUDE.md` names the script beside the check.
- AC6 `tools/test/osv-scan-test.sh` run in this change → its four cases pass · test: tools/test/osv-scan-test.sh

MODIFIED release/R6: unchanged text; the notice's paragraph on recent emoji changes. AC1 to AC3 unchanged; AC4 (the owner signs off the wording) is met by the answer here. [NEEDS CLARIFICATION: the notice says recent emoji are skipped "in password fields and private typing"; the code also skips email and web address fields and fields without a type, as in terminals. (a) recommended: en "Recent emoji: the last 30 you used, except in password, email or web address fields, in terminals and in private typing." · es "Emojis recientes: los últimos 30 que has usado, salvo en campos de contraseña, correo o dirección web, en terminales y en escritura privada."; (b) leave it: the app keeps less than the notice says]

### Texts and unused code
- `docs/layouts.md`: the number pad shows `,` and `.` in every number field except numeric passwords (field-layouts/R2).
- `docs/decisions.md`, utility gestures (2026-12-09): glide typing is no longer sent to Ideas nor "in v1" rejected; it shipped on by default (061). The replaced wording goes to `docs/decisions-archive.md`.
- `docs/security.md`, data inventory: recent emoji, with the fields of release/R6.
- `docs/design-system.md`, Patterns: as theme/R7.
- Deleted: `PaintSetCache`, `WeaveCache`, `LayoutRepository.forLocale` (its tests use `find` and `fallback`), `easing()` in `ComposeTheme.kt`, `PaletteSwatch` (the gallery uses `Swatch`, as the settings do) and, with theme/R7 (a), `Motion.popupEnter`, `popupExit` and `panelSwap`.
- Kept: the easings, the medium and long durations and `Spacing.XXL`, which are tokens of `design-system.md`.

## Lenses
security ✗ no data, permission or input changes; the notice only describes what the code already does · ui ✓ one sentence of the privacy notice, only with release/R6 (a) · data ✗ stored formats unchanged · performance ✗ the criteria are tested better, the code they cover stays · ops ✗ · testing ✓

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

## Result
