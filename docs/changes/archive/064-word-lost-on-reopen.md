# 064 Word lost on reopen · suggestions, typing · S

Goal: Hiding the keyboard, or rotating the phone, in the middle of a word never deletes that word when typing goes on.
Depends on: suggestions/R7 (011, 051), typing/R18 (051), field-layouts/R1, R5 (007)
Out of scope: the word that splits after the emoji panel ("ho", panel, back, "la" → current word "la"): the keyboard stays open there, so this fix doesn't reach it; words found when a different field opens; any visible change; version bump and release.
Verify: local (needs: KVM emulator, for the real order of Android's calls)

Escaped defect, found in an audit of `main`. Type: bug (011). Data loss with the default settings. suggestions/R7 already says that composing is finished when the field loses the keyboard and that the word before the cursor is tracked.

| Reproduced as JVM tests on `dc77ddc` | Field after it | Expected |
|---|---|---|
| "hola casa", hide, the app's reports arrive, show again in the same field, space | "hola " and a space, "casa" gone | "hola casa " |
| "casa", view started again without having been finished (a rotation), "s" | "s" | "casas" |

Cause: `LinoInputMethodService.onUpdateSelection` makes the word composing text again while the keyboard is hidden (`composes()` looks only at the field's policy and the panel). Then `onStartInputView` calls `word.reset()`, which forgets the word but leaves its composing region in the field, and the next edit replaces that region.

Same gap, read in the code and not reproduced: with the keyboard hidden, the reports of a newly focused field are judged with the previous field's policy, so the end of a password can become composing text and the current word.

## Requirements

MODIFIED suggestions/R7 Current-word tracking: adds "Only while the keyboard is shown: hidden, no field's text is read for a word or made composing. Each time the keyboard starts in a field, composing text left there is finished, never replaced. In the same field (shown again after hiding or a rotation, or restarted by the app), the word at the cursor is then the current one again if the cursor's position is known (typing/R18); if not, after the next report." Rest unchanged.
- AC1 to AC4 unchanged.
- AC5 "hola casa" typed, keyboard hidden and shown again in the same field, the pending reports arriving before the show, after it or never: space → "hola casa "; "s" → "hola casas", current word "casas"; delete → "hola cas"; the case with the reports before the show fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/CurrentWordTest.kt "hiding the keyboard keeps the word"
- AC6 Field opened with "hola ", "casa" typed, view started again without being finished, as in a rotation and as when the app restarts the field: "s" → "hola casas", current word "casas"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/CurrentWordTest.kt "a restarted view keeps the word"
- AC7 Text field, keyboard hidden, then a password field with "secreto" gets the focus and its reports arrive → no composing region, current word empty, no lookup asked; keyboard shown there → the same; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/field/PasswordFieldTest.kt "a hidden keyboard never tracks a password"

MODIFIED typing/R18 Late reports: adds "The cursor position is followed with the keyboard hidden too." Rest unchanged.
- AC1 to AC9 unchanged.
- AC10 "uno dos" typed, keyboard hidden, tap at the end of "uno", its report arrives → no composing region while hidden; shown again, "a" → "unoa dos", current word "unoa"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LateReportsTest.kt "a move while hidden is followed"

## Security
- The keyboard stops reading a field's text for a word while hidden, so a password never reaches the current word or the lookup through the previous field's policy (AC7).
- Nothing new is kept, stored or logged (typing/R13).

## Lenses
security ✓ password text judged with another field's policy · ui ✗ nothing new to see · data ✗ · performance ✗ at most one short text read when the keyboard is shown again in the same field; the show time is measured in 016 · ops ✗ · testing ✓

## Assumptions
- The word at the cursor is picked up again on reopening. Without it nothing would be deleted, but "casa" + "s" would leave "s" as the current word, and suggestions, autocorrect and automatic learning would work on that fragment.
- A picked-up word counts as typed: the next space can correct it (autocorrect on) or learn it (learning on Automatic), as when the user taps at its end today. It includes the limit accepted for words inserted from the clipboard panel (`security.md`).
- A different field with text already in it → as today, its word is tracked from the first report.
- security: personal data → nothing new; logs → never.
- testing: levels → Robolectric with the fake field that holds its reports (051). Failure cases → AC7 and the late or missing reports of AC5.
- testing: Verify scenario → API 36 emulator: "hola casa", back, tap the field, space; the same and "s"; rotate in the middle of a word and go on; in a text field and in the browser's address field. `tools/e2e.sh` (typing is a critical flow).

## Plan
1. `LinoInputMethodService`: a `started` flag between `onStartInputView` and `onFinishInputView`; `onUpdateSelection` only feeds `ExpectedCursor` while it is off.
2. `onStartInputView`: always finishes the field's composing text, then resumes the word in the same field (same `EditorInfo` object, or `restarting`).
3. `CurrentWord.resume` takes the word at a known position; it does nothing if the text before the cursor doesn't match it. `ExpectedCursor.position`.
- Tests: AC5, AC6 `CurrentWordTest`; AC7 `PasswordFieldTest`; AC10 `LateReportsTest`.
- Risks: a wrong position would compose other text, so it is checked against the text; one more `finishComposingText` per start.

## Result
- Approved: in session, 2026-12-28
- Spec recheck: 2026-12-28 · still right
- Regression: the four new tests fail on the parent commit and pass with the change
- Verify (API 36), "hola casa", keyboard hidden with back, field tapped, then space or "s", twice each in a text field and in the browser's address field: parent commit 0 of 8 right ("casa" deleted), this build 8 of 8. Rotation in the middle of the word, then "s": 2 of 2 on both, so that case is only reproduced as a JVM test
- /security-review: 2026-12-29 · no findings (diff against main, read in the main session)
- security PASS no blocking findings and no CONCERNS; by reading only
- testing FAIL AC7's test, with an assertion added in Review, counted the loader's unrelated tasks as lookups when the keyboard was shown; AC5 and AC7 broken on purpose → their tests fail
- Fix after testing FAIL: the test compares a written password with an empty field, which must give the same tasks, and moves the cursor once the keyboard is shown; no production code changed, so Verify isn't repeated
- testing PASS on re-review, no CONCERNS; the password test fails with the policy check removed
- E2E: runs in CI on this PR (label `e2e`)
