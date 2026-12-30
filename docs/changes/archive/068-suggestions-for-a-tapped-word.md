# 068 Suggestions for a tapped word · suggestions, typing · M

Goal: Tapping anywhere in a word already written shows completions and corrections for the whole word, and picking one replaces the whole word.
Depends on: 064, 067 (suggestions/R7), suggestions/R4, R5, R12 (011, 044), learning/R6 (026), autocorrect/R2 (012), typing/R18 (051)
Out of scope: spell checking or marking words nobody tapped; the menu Android shows on its own misspelled words; correcting or learning by itself after an edit inside a word; the strip's look; version bump and release.
Verify: local (needs: KVM emulator)

Requirement change (owner, 2026-12-28: tapping a misspelled word suggests nothing). Today only a cursor at the word's end gives suggestions. Inside, the strip stays empty on purpose: `Words.endingAt` returns nothing and `CurrentWordTest` "follows cursor" asserts it, although suggestions/R7 AC1 reads "move the cursor into another word". This change replaces that behavior.

Read in the code, not reproduced:
- A letter typed inside a word ("ho|la", "x") starts a word of its own, "x", which autocorrect can change and learning can store.
- Picking at a word's end always adds a space, also when one follows: "teh| cat" → "the  cat" with two.

| Cursor | Strip | Current word |
|---|---|---|
| at the word's end | the word, as today | the word |
| inside the word | the whole word, new | none |
| at the word's start, or a selection | empty, as today | none |

## Requirements

ADDED suggestions/R13 Word under the cursor: with the cursor inside a word (word characters on both sides) and suggestions allowed by the field policy, the strip shows the whole word on the left and its completions (R4) and corrections (R12) after it, as for a word being typed in that field.
- The word isn't composing text and isn't the current word: nothing in the field changes until a pick.
- Typing or deleting there edits the text at the cursor, and the strip follows the whole word as it is then. Nothing typed inside a word is corrected or learned, also when a separator splits it.
- A pick replaces the whole word if the field still has it around the cursor; otherwise it does nothing. The left slot leaves the word as it is. No pending correction, add icon or emoji is offered there.
- What counts as a word, and its 48-character limit on each side of the cursor: as R7. Kept in memory only.
- After a pick, here and with the current word (R5), emoji included (R8): at the end of the text a space is added; before a space, none is added and the cursor goes past it; before anything else, none is added and the cursor stays at the word's end. (068)
- AC1 "uno wrold dos", cursor at each position inside "wrold" → left slot "wrold", "world" offered; no composing region, current word empty; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/TappedWordTest.kt "the whole word gets suggestions"
- AC2 Same, tap "world" → "uno world dos", one space, cursor after it; "wrold" alone → "world "; "(wrold)" → "(world)", cursor before ")"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/TappedWordTest.kt "a pick replaces the whole word"
- AC3 Cursor inside "hoa" ("ho|a"), "l" → "hola", strip for "hola", no composing region; delete → "hoa" again; delete until the word's start → strip empty · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/TappedWordTest.kt "editing inside follows the word"
- AC4 Autocorrect on, learning on Automatic: inside a word type "teh" and "zorblat", then a space, a period and Enter → text as typed, nothing corrected or stored, no pending mark; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/TappedWordTest.kt "nothing is corrected or learned inside a word"
- AC5 Cursor at a word's start, and a selection over part of a word → strip empty; a letter typed at the start is a new current word, as today · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/TappedWordTest.kt "start and selection offer nothing"
- AC6 The app changes the word, or the cursor leaves it, before a tap on the strip → the field stays as it is · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/TappedWordTest.kt "a stale pick changes nothing"
- AC7 Cursor at the end of "teh" in "teh cat", tap "the" → "the cat", one space; before ",": "teh, cat" → "the, cat"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "a pick never doubles the space"
- AC8 Password, number and no-suggestions fields, cursor inside a word → no text read for it, no strip; email and URL → completions, no corrections · test: app/src/test/kotlin/io/github/acdc14/lino/field/PasswordFieldTest.kt "a tap inside reads no private text"
- AC9 Cursor inside a word, late reports of the keyboard's own edits → strip unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LateReportsTest.kt "late reports keep the tapped word"
- AC10 Cursor inside "gato" and inside an unknown word → no emoji slot content and no add icon; long-press on the left slot adds nothing · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/TappedWordTest.kt "no emoji or add inside a word"
- AC11 Tap inside a word, lookups and picks → no captured log line contains it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "a tapped word is never logged"
- AC12 E2E: type "wrold cat" in the test host, tap inside "wrold", tap "world" → "world cat" · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SuggestionsE2ETest.kt "tappedWordIsReplaced"
- AC13 Captures at 360 dp, light and dark, es and en: cursor inside a misspelled word, before and after the pick · manual: `.evidence/068/`

MODIFIED suggestions/R5 Strip: "Tap replaces the current word with the candidate plus a space" becomes "Tap replaces the word with the candidate, with the space and cursor of suggestions/R13". ACs unchanged.

MODIFIED suggestions/R7 Current-word tracking: adds "With the cursor inside a word there is no current word: suggestions/R13." AC1 names the case it tests; the rest unchanged.
- AC1 (modified) Move the cursor to the end of another word → strip shows that word's candidates and it is the current word; inside it → suggestions/R13, no composing region · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/CurrentWordTest.kt "follows cursor"

## Security
- Reads up to 48 characters after the cursor, besides the 48 before it read today, only where suggestions are allowed. In memory while the cursor is there; never stored or logged.
- Less is learned than today: fragments typed inside a word no longer count as words.

## Lenses
security ✓ more field text read · ui ✓ · data ✗ · performance ✗ one lookup per cursor move, off the main thread like any other; the last one wins · ops ✗ · testing ✓

## Assumptions
- Owner, no autocorrect or learning from an edit inside a word → recommended: the user is fixing one letter, and a change by itself there surprises. Alternative: treat the whole word as typed at the next space.
- Owner, cursor after a pick before a space → past it, ready for the next word, as after any pick today. Alternative: stay at the word's end.
- Owner, cursor at a word's start → nothing, as today: a tap there usually means typing a new word before it. Alternative: count it as inside.
- No composing region inside a word → an edit of composing text would send the cursor to the word's end; it also avoids an underline on every tap.
- Long-press on the left slot → adds nothing here; the add icon needs the cursor at the word's end.
- ui: new elements, copy, motion → none; same strip and slots, same TalkBack labels. No mockup.
- ui: the strip fills while the user only moves the cursor, cursor swipes included → accepted: it already does at word ends.
- testing: levels → Robolectric with the fake field; one E2E, as it extends a critical flow.
- testing: Verify scenario → emulator, test host and browser: tap inside a misspelled word, pick; type and delete inside; cursor swipe across words. `tools/e2e.sh`.

## Plan
1. `Words.around`: the word on both sides of the cursor, or none (pure text).
2. `LinoInputMethodService.lookInside`: after a report, the keyboard's own edits there, a show or a return from a panel, the strip gets that word's lookup. `CurrentWord` stays empty, so nothing composes and typing there goes in as plain text.
3. `pickInside`: reads the field again, and replaces the word only if it is the one the strip shows.
4. `Editing.spaceAfterPick`: the space rule of every pick, `CurrentWord.replace` included.
- Tests: AC1 to AC6 and AC10 in the new `TappedWordTest`; AC7 `SuggestionStripTest`; AC8 `PasswordFieldTest`; AC9 `LateReportsTest`; AC11 `PrivacyTest`; AC12 `SuggestionsE2ETest`; AC13 `TappedWordCaptureE2ETest`.
- Risks: a result or a tap that belongs to the word before (compared by text); a word cut by the 48 characters read, so it isn't offered; a delete that joins two words before the app reports it (read again after each delete).

## Result
- Approved: in session, 2026-12-28
- Spec recheck: 2026-12-29 · still right
- Security review: 2026-12-30 · the whole diff, following the checklist of `/security-review` by hand (the skill only sees the diff of its own folder), again after the two fixes below · no findings
- Regression: with the service of before, 10 of the new tests fail, those of AC1, AC2, AC4 and AC7 among them
- Verify: emulator API 36, before and after this change · AC12: before 2 of 2 fail (no "world" in the strip), after 2 of 2 pass; `suggestionsAndPasswordField` 2 of 2 and `tapsASuggestedCorrection` pass · a page in a browser: "Wrold cat", tap inside, pick → "World cat"; before, nothing offered · AC13 captures taken, 8 · typing, deleting and swiping the cursor inside a word: unit tests only
- Found in Verify: where the device's spell checker underlines the word, a tap on it also opens the system's list, and the first touch outside only closes it, on the keyboard too; the second one picks. Not Lino's to change; the E2E runs with that checker off
- Review: security CONCERNS · no leak: text read only where suggestions are allowed, in memory only, never logged · two gaps, both fixed with a test that fails without the fix: the strip of the word left could be tapped into the next one until its lookup came; typing over a selected part of a word still corrected and learned the fragment
- Review: ui PASS · same strip, slots and labels; captures in both themes and languages match the spec
- Review: testing PASS · broke AC2 ("a pick replaces the whole word") and AC6 ("a stale pick changes nothing"), each caught by its test; the device setting the E2E changes is restored
- Out of scope, fixed here: this PR's first E2E run in CI passed its 80 tests and was reported as failed; `e2e-device.sh` looked for "OK" through a pipe that `grep -q` closes early (`pipefail`)
