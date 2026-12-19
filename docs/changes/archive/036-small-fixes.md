# 036 Small fixes · theme, settings, gestures · S

Goal: Fix three defects seen in v0.1.0: settings text below 4.5:1, settings system bars that ignore Lino's theme, and delete-by-swipe deleting the wrong text when there is a selection.
Depends on: theme/R3 (002), settings/R7 (008), gestures/R2 (014), release/R9 (015)
Out of scope: the delete gesture's sensitivity (another change); the cursor gesture; other palette values; the settings window before its first frame (follows the system); version bump and release.
Verify: local (needs: KVM emulator)

Escaped defects, all visible UI:

| | Defect | Type | Why |
|---|---|---|---|
| A | Lino dark secondary text on popup surface (dialog options) and Slate light accent on app background (section titles), both 4.29:1 | Spec gap (002, 008) | the pairs are used but were never listed, so `ContrastTest` didn't check them |
| B | Theme dark with the system in light: dark status bar icons on a dark screen, light navigation bar | Spec gap (008) | no requirement covers the bars. Cause, from the code: `enableEdgeToEdge()` defaults follow the system's night mode, not the resolved theme; to reproduce in Build |
| C | Delete swipe with text selected deletes the words before it and keeps the selection; with everything selected it deletes nothing; going back loses the selection | Spec gap (014) | gestures/R2 never covered a starting selection. Reproduced in a unit test |

## Requirements

MODIFIED theme/R3 Contrast: the used text/surface pairs (listed in `design-system.md`) meet WCAG AA (4.5:1) and accent indicators meet 3:1 against their surface, in every palette and mode. The text pairs include secondary text on popup surface, and accent on app background, card and popup surface (section titles and text buttons in settings); accent on keyboard background stays an indicator. A recorded Lino value that fails is reported to the owner with an adjusted value before it changes.

| Value | Was | Now | Contrast |
|---|---|---|---|
| Lino dark secondary text | #9AA5A0 | #9FAAA5 | popup surface 4.56 (was 4.29), key 5.44, card 6.41, keyboard background 6.80, app background 7.40 |
| Slate light accent | #1F7A80 | #1D757B | app background 4.59 (was 4.29), card 5.08, popup surface 5.22, on accent 5.41, keyboard background 3.84 (indicator, min 3) |

- AC1 Every palette, light and dark → every listed pair passes, the new ones included; fails with the old values · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ContrastTest.kt "all token pairs meet AA"
- AC2 Dynamic color mapped from sample system palettes (Robolectric defaults and two fixtures) → every listed pair passes, the new ones included · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ContrastTest.kt "dynamic mapping meets AA"
- AC3 The pair list → has the four pairs above at 4.5 · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ContrastTest.kt "settings text pairs are checked as text"
- AC4 Settings at 360 dp, before and after: Lino dark with the theme dialog open, Slate light main screen; keyboard in both → text readable, same look · manual: captures in `.evidence/036/contrast/`

MODIFIED settings/R7 Accessibility and look: text unchanged, plus "the accessibility checks include text contrast, measured on a screen capture".
- AC1 Settings screens under the accessibility test framework checks, each with its screen capture → no errors, and no text contrast errors or warnings · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAccessibilityTest.kt "settingsPassAccessibilityChecks"
- AC2 unchanged.
- AC3 Main screen, a choice dialog, palettes and learned words in Lino dark and Slate light, under the same checks → no errors, and no text contrast errors or warnings; fails with the old values · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAccessibilityTest.kt "linoDarkAndSlateLightPassAccessibilityChecks"

ADDED settings/R10 System bars: in settings, the status and navigation bars follow the resolved theme (theme/R4), not the system's mode: dark icons on a light theme, light icons on a dark one, and no bar background of the opposite mode. They switch at once when the theme setting changes, without reopening the screen.
- AC1 Theme system, light and dark × system in light and dark mode (6 cases) → status and navigation bar icons dark only when the resolved theme is light; fails on the parent commit for dark on light and light on dark · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsBarsTest.kt "system bars follow the resolved theme"
- AC2 System in light mode, choose Dark, then Light, in the theme dialog → the bars switch each time, in the same activity instance · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsBarsTest.kt "system bars switch with the theme setting"
- AC3 The four light/dark combinations of theme and system at 360 dp, with gesture and 3-button navigation, main screen and theme dialog open → icons readable and bars matching the screen; dark on light also on the parent commit · manual: captures in `.evidence/036/bars/`

MODIFIED gestures/R2 Delete words by swiping: while its setting is on, sliding left from delete selects whole words before the cursor, one more per step (the selection shows in the field); sliding back right selects fewer; lift deletes the selection; back to the start and lift deletes nothing. If text is already selected when the swipe starts, the first step covers just that selection and each further step adds one whole word before it; lift deletes what is covered; back to the start and lift, or a cancelled gesture, restores the original selection. While it's off, delete behaves as typing/R6 only.
- AC1–AC3 unchanged.
- AC4 Setting on, "uno dos tres": all selected, 1 or 2 steps, lift → ""; "dos" selected, 1 step → "uno  tres" (both spaces stay), 2 steps → " tres"; "tres" selected, 1 step → "uno dos ", 2 steps → "uno "; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "starting selection is deleted first"
- AC5 "tres" selected (8–12), without lifting: 1 step → selection 8–12; 2 steps → 4–12; back to 1 step → 8–12; text unchanged throughout · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "selection grows from the starting one"
- AC6 "dos" selected (4–7), 2 steps, then back to the start and lift, or the gesture cancelled → text unchanged, selection 4–7 · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "returning restores the starting selection"

## Lenses
security ✗ no new text is read or kept · ui ✓ · data ✗ · performance ✗ · ops ✗ · testing ✓

## Assumptions
- ui: screens, navigation, forms, copy → none new; no mockup.
- ui: components → existing; `design-system.md` gets the two values, the pair list and the starting selection.
- ui: motion → none; the bars switch with the theme, which has no transition.
- ui: accessibility → common mode. "Delete all" and the delete button keep Material's default error color: ≥ 6.08 on card and popup surface in every shipped palette.
- A: the owner's approval of this spec confirms the two new values (theme/R3).
- A: if a dynamic pair fails, its role moves to the nearest system shade that passes, noted in Result.
- A: with dynamic color, settings use Compose's own schemes (theme/R5), which AC2 doesn't measure; Material's role pairs are trusted.
- A: the screen capture is cheap: `Parameters.putScreenCapture` exists in the pinned framework (4.1.1) and the suite already takes screenshots. It only covers the theme on screen and nodes the framework sees as text, so `ContrastTest` stays the main guard. A false positive is listed in Result with its reason, not silenced for every screen.
- C: a selection starting mid-word → the next step takes the rest of that word before it.
- testing: levels → unit for A, B and C, emulator for the framework checks and captures; error cases → AC6 and the opposite-mode cases.

## Plan
1. `assets/palettes/lino.json`, `slate.json`: the two values. `theme/Contrast.kt`: secondary text on popup surface as text; accent on app background, card and popup surface from indicator to text.
2. `settings/SettingsActivity.kt`: apply the edge-to-edge bar styles from `theme.isDark` inside `setContent`, again whenever it changes.
3. `ime/LinoInputMethodService.kt` (`selectWords`, `deleteWords`): keep the starting selection's both ends; with one, step 1 covers it and `words - 1` words are added before its start; 0 restores it.
4. `SettingsAccessibilityTest.kt`: pass each screen's capture; also collect the text contrast check's warnings, since the filter keeps only errors.
5. `docs/design-system.md`: values, pairs, gesture. `docs/decisions.md`: strike the 2026-12-18 contrast and scanner exception once settings/R7 AC3 passes.
- Tests: theme/R3 in `ContrastTest`, settings/R10 in the new `SettingsBarsTest`, gestures/R2 in `DeleteSwipeTest`; run `tools/e2e.sh` (settings is a critical flow).
- Risks: B's cause is read from the code, so reproduce it first; Robolectric may not report the bar appearance, then AC1 and AC2 move to an emulator test; some editors may report a selection with its ends reversed, so order them.

## Result
- Owner decision: spec approved, with the two new color values, and the first step of the swipe covering only the starting selection · session 2026-12-18
- Build: as planned. The six new tests for settings/R10, gestures/R2 and the theme/R3 pair list fail on the parent's app code; "all token pairs meet AA" fails with the old values (both pairs at 4.29). Every dynamic pair passes, so no role moved. Robolectric reports the bar icons, so R10 AC1 and AC2 stay unit tests.
- Build: `SettingsDriver.settledScreen` waits until the screen stops changing: the accessibility tree can show a page before its first frame, and contrast was then measured on the previous screen.
- Contrast check exception: the disabled "Vibration intensity" row (2.17:1, dimmed to 38 % by design). Text in disabled rows is left out of the text contrast check only, as WCAG 1.4.3 exempts inactive components.
- Verify: `tools/e2e.sh` → E2E OK (26 tests); `SettingsAccessibilityTest` again after the settled screen change → OK, the 9 measured screens kept in `.evidence/036/a11y/`.
- Manual: theme/R3 AC4 → `contrast-*`, settings/R10 AC3 → `bars-*`, in `.evidence/036/before/` (parent's app code) and `.evidence/036/after/`: dialog options and section titles readable, same look; bars and icons match the theme in the four combinations, with buttons and gestures, dialog open too. Dark on a light system reproduced on the parent: black icons on dark, light navigation bar.
- Verify: `SettingsAccessibilityTest` also measures Lino dark and Slate light (main, dialog, palettes, learned words) → OK; on the parent's app code it fails on exactly the two texts of defect A, 4.29:1 each.
- Reviews: ui PASS · partial sample (6 captures); the main session checked the 32 bar captures, before and after.
- Reviews: testing PASS · always counting the words fails gestures/R2 AC4 and AC5; not applying the bars fails settings/R10 AC1 and AC2; tree clean. Noted: the disabled-row exception also hides an enabled child inside a disabled row (none today).
- Needs owner (answered 2026-12-19): settings/R7 AC3, the Accessibility Scanner pass on Lino dark and Slate light · (1, recommended) accept the automated checks above in its place, (2) run the scanner on the phone with a build of this branch · tried: Google's Accessibility Test Framework on the 4 screens in both themes, no errors and no text contrast warnings
- Owner decision: the automated checks in Lino dark and Slate light replace the Accessibility Scanner pass (settings/R7 AC3) · session 2026-12-19
- Owner decision: no Accessibility Scanner in any spec; removed from release/R9 · session 2026-12-19
