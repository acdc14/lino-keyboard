# 067 Resume the current word · suggestions · S

Goal: A half-typed word goes on as one word: after the emoji panel, the emoji search or the clipboard panel, or when a field opens with the cursor at its end, suggestions and autocorrect work on the whole word, not on the letters typed since.
Depends on: 064 (suggestions/R7), typing/R18 (051), emoji/R3 (009), clipboard/R3 (059)
Out of scope: the cursor inside a word (068); a panel closed because the app restarts the field (069); any new control; version bump and release.
Verify: local (needs: KVM emulator, to see it with real apps' reports)

Escaped defect, reported by the owner on 0.4.0 (2026-12-28: a word left half-typed gets suggestions and corrections only from the new letter on). Type: bug (011, 009, 059). suggestions/R7 says that the word before the cursor is tracked.

| Case on `dc77ddc` | Current word | Expected | How it is known |
|---|---|---|---|
| "ho", emoji panel, back to the letters, "la" | "la" | "hola" | reproduced as a JVM test |
| the same with the emoji search or the clipboard panel | "la" | "hola" | read in the code |
| a field opens with "hol", cursor at its end, and the app sends no report; "a" | "a" | "hola" | read in the code |

Cause: opening a panel finishes the word, and `showLetters()` never looks for it again. The word is only looked for when a selection report arrives, and none comes if the cursor doesn't move.

064 covers the same field shown again; 068, a tap inside a word. Together the three cover the owner's report.

## Requirements

MODIFIED suggestions/R7 Current-word tracking (text as left by 064): "In the same field (…), the word at the cursor is then the current one again" becomes "Each time the keyboard starts in a field, the same or another, and each time it returns to the letters from the emoji panel, the emoji search or the clipboard panel, the word ending at the cursor is the current one", with the same condition on the cursor's position. Only where the field policy allows suggestions. Rest unchanged.
- AC1 to AC7 unchanged.
- AC8 "ho", then each of: emoji panel and ABC, emoji panel and back, emoji search and out, clipboard panel and ABC; with no report from the app → current word "ho" and its suggestions in the strip; "la" → field "hola", current word "hola"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/CurrentWordTest.kt "a panel keeps the word"
- AC9 Another field opens with "uno hol", cursor at the end, no report → current word "hol"; "a" → "uno hola", current word "hola"; the same with the initial position unknown (-1) → none until the first report; the first part fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/CurrentWordTest.kt "a field opened at a word takes it"
- AC10 Autocorrect on, en: "te", emoji panel, back, "h" + space → "the "; learning on Automatic: "zorb", panel, back, "lat" + space → only "zorblat" stored; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "a word split by a panel is corrected whole"
- AC11 "ho", panel, tap an emoji, back → no current word; "hola", then the clipboard panel inserts "teh", space with autocorrect on → "teh" neither corrected nor learned · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/CurrentWordTest.kt "inserted content isn't taken as typed"
- AC12 A password field and a no-suggestions field opened with text, and back from the emoji panel in the second → no text read for a word, no composing region, no lookup · test: app/src/test/kotlin/io/github/acdc14/lino/field/PasswordFieldTest.kt "opening never tracks a password"

## Security
- A field's text is read for a word (up to 48 characters before the cursor and 1 after) as soon as the field opens, not only after its first report. Only where suggestions are allowed; in memory only, never logged (typing/R13).

## Lenses
security ✓ field text read at one more moment · ui ✗ no new element; the strip shows what it already shows after a tap · data ✗ · performance ✗ one short read per show or return; the show time is measured in 016 · ops ✗ · testing ✓

## Assumptions
- A different field opened at the end of a word: picked up at once. This replaces 064's assumption (from the first report), which 064 needs for the same field only.
- A picked-up word counts as typed: the next space can correct it (autocorrect on) or learn it (Automatic), as when the user taps at its end today. The limit for clipboard words in `security.md` is unchanged.
- The app may underline the word when the field opens, as it does today after a tap at its end.
- testing: levels → Robolectric with the fake field. Failure cases → unknown position (AC9), inserted content (AC11), private fields (AC12).
- testing: Verify scenario → API 36 emulator: "ho", emoji panel, back, "la"; the same with the clipboard panel; open a note at the end of a half word and go on. `tools/e2e.sh` (typing is a critical flow).

## Plan
1. `LinoInputMethodService.leavePanel`: shows the letters and takes the word at the cursor. Every way out of a panel or the search uses it: ABC, back, an inserted copy, the clipboard history turned off. Hiding the keyboard still only shows the letters.
2. `onStartInputView` takes the word in any field, not only the same one.
- Tests: AC8, AC9 and AC11 `CurrentWordTest`; AC10 `AutocorrectTest`; AC12 `PasswordFieldTest`, with a field that counts reads.
- Risks: an inserted word taken as typed (AC11; `InsertedWords` covers it); a wrong initial position (`CurrentWord.resume` compares it with the text).

## Result
- Approved: in session, 2026-12-28
- Spec recheck: 2026-12-29 · still right
- Regression: with the parent's service AC8, AC9 and AC10 fail, and so does the control case of AC12's test; AC11 passes on both. With the change, every test of the touched areas passes
- Verify: API 36 emulator, autocorrect on, "te", then "h" and a space; both builds correct "teh" typed at once. Back from the emoji panel with ABC (4 runs), from the clipboard panel (2) and from another field (2): the parent leaves "teh" in all 8, the change writes "the" in all 8. E2E suite: in CI on this PR (label `e2e`)
- Found in Verify, out of scope: on API 36 Back in the emoji panel or its search hides the keyboard instead of going back to the letters (emoji/R2, R3), on the parent too; it has its own change, 077. So "and back" of AC8 is only covered by its JVM test
- Security review: 2026-12-29 · the whole diff, following `/security-review` · no findings
- Review: security PASS · every new read waits for the field's policy; an inserted word is marked before its first lookup
- Review: testing PASS · broke AC8 (leaving a panel doesn't take the word) and AC12 (the word is taken whatever the field's policy): their tests fail
