# 051 Late cursor updates · typing, suggestions, gestures · M

Goal: Typing fast in an app that reports the cursor late puts every letter where it belongs.
Depends on: suggestions/R7, R8 (011, 027, 042), autocorrect/R2, R3 (012), editing/R3, R4 (005), gestures/R1, R2 (014, 036, 046)
Out of scope: emoji search defects (049); making slow apps report sooner; which words the strip offers; any setting or visual change; version bump and release.
Verify: local (needs: KVM emulator)

Escaped defect, found while verifying 046 and also in v0.3.0. Type: bug (011). suggestions/R7 looks for the word again "when the cursor moves"; the code also does it when the app only reports an older position of our own typing.

| API 36 emulator, "uno dos tres" typed with key taps | No pause | 0.4 s between taps |
|---|---|---|
| Browser address field (`org.chromium.webview_shell`), 046 build | 3 of 3 wrong: "uno dostresr", "unodos treso" and similar | 2 of 2 right |
| Same field, v0.3.0 | 2 of 3 wrong: "unodos tresd", "uno dotrestr" | 2 of 2 right |
| Text field of the debug test host, 046 build | 3 of 3 right | not run |

The samples are small: they show the defect in both builds, not a difference between them.

Likely cause, from reading the code, confirmed by a test (Result): `CurrentWord.selectionChanged` takes any report whose cursor isn't at the end of a composing region as a move by the user or the app. With "uno d" typed, the report for "uno " (cursor 4, no region) arrives late: the word "d" is found in the real text, but its region is set at 3–4, over the space, and the next letter replaces that. Worked out by hand, this gives exactly the two wrong v0.3.0 texts; the others aren't explained letter by letter. `LinoInputMethodService.onUpdateSelection` also copies the old position into `selStart`/`selEnd`, where the gestures start, and re-evaluates `justTyped` and auto-caps.

Reference: AOSP LatinIME (Apache-2.0), `RichInputConnection.isBelatedExpectedUpdate` and `InputLogic.onUpdateSelection`. It tracks the position it expects after its own edits. A report is late when the new selection is the expected one, or is a plain cursor between the report's old position and the expected one; it is a real move when the old selection is the expected one and the new one differs. Only the idea is used; the code is ours.

## Requirements

ADDED typing/R18 Late reports: the keyboard knows where the cursor should be after each of its own edits and selection changes. A report from the app that only shows an earlier step of them is late and changes nothing: not the text, the current word, the cursor position the gestures start from, the emoji of the word just typed, or shift. Reports may come late, several at once, or with steps missing. A report of any other position is a real move by the user or the app, and is followed as today. If the field no longer has the word being typed before the cursor, the report is not late, whatever its position. Where the app gives no initial position (-1), today's behavior stays until its first report. Positions are kept in memory only, until the field changes; nothing typed is logged or stored (typing/R13).
- AC1 "uno dos tres" typed in a text field and in a URL field, each report arriving 1 to 12 edits late, one by one or only the last of each group → "uno dos tres"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LateReportsTest.kt "fast typing keeps the order"
- AC2 Going back and forth with late reports: "ab", delete, "c" → "ac"; "uno", space, delete, "s" → "unos"; the same letters typed and deleted twice → the same text as with reports on time · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LateReportsTest.kt "deleting and retyping keeps the order"
- AC3 With late reports: autocorrect on, "teh" + space → "the ", delete → "teh "; "hola" + two quick spaces, then a letter → "hola. " and the letter, capitalized in a sentence-caps field · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LateReportsTest.kt "corrections and double space with late reports"
- AC4 Real moves: after "uno dos" with every report in, a tap inside "uno" or at its end, then a letter → the letter goes there; the same tap right after typing, with the last typing reports still missing → also there · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LateReportsTest.kt "a real move is followed"
- AC5 The app clears the field after "hola" (a chat after Send), with the typing reports in, late, or never sent (the only report is cursor 0, no region) → the next letter is typed alone and "hola" doesn't come back · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LateReportsTest.kt "cleared field stays cleared"
- AC6 The app replaces "hola" with another text of the same length → its word is the current one; a field that drops letters over its maximum length, then a tap one character further on → the tap is followed · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LateReportsTest.kt "the app changing the text is followed"
- AC7 Initial selection -1 in a field that has "hola " with the cursor at its end, then "dos" → "hola dos", current word "dos", reports on time or late · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LateReportsTest.kt "unknown initial position"
- AC8 In a sentence-caps field, a late report after a tap on shift → shift stays as tapped; after "hola. " → shift on · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LateReportsTest.kt "late reports leave shift alone"
- AC9 Late reports and real moves with a known text → no captured log line contains it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "late reports never log typed text"

MODIFIED suggestions/R7 Current-word tracking: after "recomputed when the cursor moves or the field changes outside the keyboard", adds "(a late report is neither, typing/R18)". Rest unchanged.
- AC1 and AC2 unchanged.
- AC3 "uno d" typed, then the report for "uno " arrives → current word "d", its composing region over the "d" (4–5), strip unchanged; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/CurrentWordTest.kt "late report keeps the word"
- AC4 "pizza" + space, then the reports for "pizz" and "pizza" arrive → "🍕" still offered; tap it → "🍕 " · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "late report keeps the emoji"

MODIFIED gestures/R1 Cursor on space: adds "The cursor starts from where the typing left it, even when the app reports late (typing/R18)." Rest unchanged.
- AC1 to AC4 unchanged.
- AC5 "hola" typed, only the report for "ho" in, swipe left 1 step → cursor between "hol" and "a"; late reports between two steps don't take the cursor back; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "starts from the typed position"

MODIFIED gestures/R2 Delete words by swiping: adds the same sentence for the selection. Rest unchanged.
- AC1 to AC11 unchanged.
- AC12 "uno dos tres" typed, only the report for "uno dos" in, 1 step and lift → "uno dos "; a letter typed before the gesture's own reports arrive → "uno dos " and the letter; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "deletes from the typed position"

## Lenses
security ✗ no new personal data: only cursor positions, in memory; nothing logged (typing/R18 AC9) · ui ✗ nothing new to see · data ✗ · performance ✗ a few number comparisons per report; the text is read only when a report may be a move, as today · ops ✗ · testing ✓

## Assumptions
- Known limit, as in the reference: if the user taps between the last reported position and the end of the typing while reports are still missing, and the app skips the steps in between, the tap can't be told from a late report and is ignored. A second tap works.
- testing: levels → Robolectric with a fake field that holds, merges and delivers its reports when the test says; no waits. Error cases → AC4 to AC7.
- testing: the browser case is a Verify step, not an E2E: the failure depends on the emulator's speed, so a pass there proves less than AC1.

## Plan
1. `ImeHarness.kt`: `FakeField` can queue one report per edit or selection change (old and new selection, region) and deliver them late or merged. Write typing/R18 AC1 and suggestions/R7 AC3 and run them on the current code: **they must fail with misplaced letters like the observed ones. If they pass or show another cause, stop and revise this plan (and the spec, if the behavior changes) before touching the app code.**
2. `ime/ExpectedCursor.kt` (new, pure): the expected selection, the own positions not yet reported, and the verdict for a report: late, caught up or real move.
3. `ime/CurrentWord.kt`, `ime/Editing.kt`, `LinoInputMethodService.kt`: every own edit and `setSelection` updates the expected selection (typing, delete, space and period, Enter, correction and undo, strip, emoji, both gestures). After an edit of unknown effect (delete sent as a key event) the position is unknown until the next report.
4. `LinoInputMethodService.onUpdateSelection`: late → return before touching `selStart`/`selEnd`, word, `justTyped` or auto-caps; otherwise as today.
- A caught-up report is still processed as today: after deleting a space, it is what makes the previous word current again ("our own edits keep the word").
- Comparing only with the expected position isn't enough: after "ab", delete, "c" it passes through 2 twice, and the report 1→2 would make 2→1 look like a real move (AC2). Hence the list of own positions.
- Text check: with a word being typed and a report whose cursor isn't at the end of the region, read the text before the cursor; without the word there, it is a real move (AC5, AC6).
- Tests: as listed; every existing test of the word, emoji, autocorrect, double space, auto-caps and gestures passes with its expectations unchanged.
- Risks: taking a real move for a late report (worse than today if it lasts: AC4 to AC6 cover it); apps that rewrite the text while typing (phone or card formats): the next report that fits no own step resets the position.
- Verify: `.evidence/046/order.sh` adapted, same emulator and address field, no pause: 10 runs on the parent commit and 10 on this build, against 3 of 3 wrong above → all 10 right on this build, with the text of any failure; 5 more with 0.4 s between taps and 5 in the test host, all right. Then by hand in the address field: type fast and tap inside an earlier word, type there; type fast and swipe on space and from delete. Also one fast run in a text field inside a web page. `tools/e2e.sh` passes (typing is a critical flow).

## Result
- Approved: in session, 2026-12-20
- Cause confirmed on the parent commit: with each report one key late, "uno dos tres" → "unodos tresd", the same text as v0.3.0 in the browser
- Plan detail: every edit already goes through one connection, so `ime/TrackedConnection.kt` follows them there; `Editing.kt` needed no change
- Delete in an empty field is sent as a key but moves nothing, so the position stays known (own test)
- The new tests fail on the parent commit (typing AC1, AC2, AC5; suggestions/R7 AC3; gestures/R1 AC5, R2 AC12); the whole unit suite passes with the expectations of the older tests unchanged. The `field()` test helper now delivers the reports still waiting before it sets a new text, as a real editor does
- Verify (API 36), "uno dos tres" with no pause in the browser's address field: parent commit 3 of 10 right, this build 10 of 10; with 0.4 s between taps 5 of 5; test host 5 of 5; text field in a web page 3 of 3 (with the E2E emulator running at the same time)
- By hand there, 3 times each right after fast typing: tap inside "uno" and "a" → "uano dos tres"; one step left on space and "a" → "uno dos treas"; one word from delete and "a" → "uno dos a"; no crashes
- Review testing: CONCERNS · broke typing/R18 AC1 (6 tests failed) and AC5 (2 failed), restored; AC6's test didn't need the text check → extended with an app that doesn't report the composing region, and it fails without the check
- Check: `.setout/run-check.sh` OK; `tools/e2e.sh` → 47 tests OK (API 36)
