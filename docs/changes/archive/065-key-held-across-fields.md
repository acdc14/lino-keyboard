# 065 Key held across fields · typing · S

Goal: A finger that is down when the field or the page changes under it never types a key other than the one it pressed, and never crashes the keyboard.
Depends on: typing/R4 (003, 040), typing/R6 (004), editing/R1, R7 (029, 040), field-layouts/R6 (007), glide/R3 (061)
Out of scope: the rollover that changes the page itself (typing/R4 AC4, unchanged); which page a new field opens with; any visible change; version bump and release.
Verify: any

Escaped defect, found in an audit of `main`. Type: bug (003, 040).

| Reproduced as JVM tests on `dc77ddc` | Result |
|---|---|
| en, `?123`, finger down on Enter, another text field starts, lift | crash: `ArrayIndexOutOfBoundsException: Index 34 out of bounds for length 34` |
| es, `?123`, finger down on "?", another text field starts, lift | "m" typed in the new field |

Cause: `TouchTracker` keeps the index of the pressed key. `KeyboardView`'s `layer` setter places other keys without `cancelTouches()`, unlike the setters of `keyboardLayout`, `insets` and `topPadding`, and `typeKey` then uses the old index on the new page. When both fields use the same layout, nothing else drops the touch.

Read in the code, not reproduced:
- Both fields on the letters with the same layout: the page doesn't change either, so a held delete goes on deleting in the new field, and an open popup types there. Fixing the setter alone doesn't cover this.
- `?123` tapped while a glide's word is looked for waits for it (glide/R3), so the page can change under a finger that went down later.
- Touch exploration keeps an index too: a lift can type the new page's key.

## Requirements

MODIFIED typing/R4 Touch: adds "When another field starts, popups and gestures under way are cancelled and a held delete stops; a held character key still types on lift only if the layout and the page stay the same, otherwise the finger types nothing. The same field restarted by the app cancels nothing by itself. If the page changes under a finger in any other way than the rollover above, that finger types nothing." Rest unchanged.
- AC1 to AC4 unchanged.
- AC5 `?123`, finger down on Enter (en) and on "?" (es), another text field starts, lift → no crash, nothing typed, no Enter action, letters shown, and the next tap types its key; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "a key held across fields types nothing"
- AC6 Letters in both fields, same layout, another field starts with "m" held → lift types "m" there, as today; with the popup of "e" open → lift types nothing; with delete held and repeating → the new field's text stays whole after more repeat times and the lift; the popup and delete cases fail on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "same layout keeps only the held character"
- AC7 The same field restarted with "m" held → lift types "m"; with delete repeating → it goes on · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "a restarted field keeps the finger"
- AC8 Glide "hola", tap `?123` before its word arrives, finger down on "m", the word arrives → "hola" written, symbols shown, lift types nothing; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideGestureTest.kt "a late page change drops the finger"
- AC9 Touch exploration on, a finger over a symbols key, another field starts, lift without moving → nothing typed; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "a field change drops the explored key"

## Lenses
security ✗ no new data or input · ui ✗ nothing new to see · data ✗ · performance ✗ the cancel runs only when a field starts or the page changes · ops ✗ · testing ✓

## Assumptions
- A field that moves on by itself (one-digit code boxes): the finger already down for the next digit types it in the next box, as today, because the key under it is the same. Alternative: a finger that was down types nothing in any new field, which would lose digits typed fast.
- The page change that waited for a glide (at most 500 ms) → the finger types nothing, instead of taking the key now under it: it was aimed at the page then shown. This includes a rollover from `?123` in that wait.
- editing/R1, R7 and field-layouts/R6 need no new text: they say which page is shown, not what a finger does.
- testing: levels → Robolectric with real touch events, as TouchTest. Failure cases → AC5, AC6; what must not change → AC4, AC7.
- testing: Verify scenario → the E2E suite (typing is a critical flow), with `tools/e2e.sh` or the label `e2e`. The exact moment of a field change can't be timed reliably on an emulator, so the ACs are JVM tests.

## Plan
1. `KeyboardView`: the `layer` setter cancels the touches, as the other setters that place the keys do; the rollover presses its key again after it. `typeKey` ignores an index the page doesn't have.
2. `KeyboardView.fieldChanged`, called by `onStartInputView` for another field: ends gestures, popups and repeats, and releases every held key that isn't a character. `TouchTracker.cancel` takes the condition.
3. `KeyboardAccessibility.dropHover`: the explored key follows the same rule, so only a character on the same page still types.
- Tests: AC5 to AC7 `TouchTest`; AC8 `GlideGestureTest`; AC9 `KeyboardAccessibilityTest`.
- Risks: cancelling inside a rollover's own page change (AC4 covers it); a cursor or delete gesture restoring the old field's cursor in the new one, so it is cancelled after the service forgets the gesture's anchor.

## Result
- Approved: in session, 2026-12-28
- Spec recheck: 2026-12-28 · still right
- Regression: on the parent commit AC5 (index out of bounds, the crash), AC6, AC8 and AC9 fail; AC7 passes on both, as it must. With the change, 310 tests of the touched areas pass
- Verify: the E2E suite, in CI on this PR (label `e2e`)
- Review: testing PASS · broke AC6 (a held delete keeps repeating in the new field) and AC8 (the late page change keeps the finger): their tests fail. The popup case of AC6 wasn't broken separately
