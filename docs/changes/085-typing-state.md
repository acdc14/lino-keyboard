# 085 Service split: typing state · typing, project · M

Goal: What the last key left pending lives in one class, and every way of typing, moving or leaving ends it through one entry point, with no change in behavior.
Depends on: 084 (project/R9), 016 (perf/R4), autocorrect/R3 (012), learning/R2 (013), editing/R4, R7 (005, 040), suggestions/R7, R8, R13 (027, 068), glide/R4 (061), clipboard/R3 (059), gestures/R1, R2 (014)
Out of scope: making the paths alike: a difference between two of them stays, and is listed in Result; how words are looked up, corrected, learned or recognized; the current word itself (`CurrentWord`) and the cursor (`ExpectedCursor`); the leftovers of the audit's architecture section; new features and fixes; version bump and release.
Verify: local (needs: KVM emulator; the owner's phone for AC5)

Last of three, and the riskiest. About a dozen fields of the service remember what the last action left open: the correction and the glide that delete undoes, the time of the last space, the word to learn, the emoji offered after a space, and others. About fifteen paths clear them by hand, each its own set, so every new path can forget one.

## Requirements

ADDED typing/R20 Pending typing state: what an action leaves open for the next one lives in one class, in memory only and never logged, with no Android code in it. Only that class changes it. Each path says which one it is, once, and the class ends what that path ends, as in this table, which is what the keyboard does today:

| Path | Double space | Undo of a correction | Undo of a glide | Word to learn | Emoji after a space | Symbols page memory |
|---|---|---|---|---|---|---|
| Character, Enter, shift or page key, emoji key | ends | ends | ends | learned | ends | on the letters, ends |
| Space | starts or completes | ends | ends | learned | ends | on the letters, ends |
| Delete | ends | undoes and ends | undoes and ends | dropped | ends | ends |
| Alternative from a long press | ends | ends | ends | learned | ends | – |
| Shortcut: settings or one-handed; hold on space | ends | – | – | – | – | – |
| Language switch, any way | ends | ends | ends | learned | leaves the strip | – |
| Clipboard panel opened | ends | ends | ends | – | ends | – |
| Emoji or copied text inserted from a panel or the search | ends | ends | ends | learned | – | – |
| Word picked in the strip | ends | ends | ends | learned | ends | – |
| Emoji picked in the strip | ends | ends | ends | learned; dropped if it is the word replaced | ends | – |
| Cursor gesture | ends | ends | ends | learned | – | – |
| Delete gesture, first step | ends | ends | ends | dropped | – | ends |
| Glide written | ends | ends | starts its own | learned | ends | ends |
| Cursor moved from outside the keyboard | – | – | ends if the word changes | – | ends, unless the word and its space are still before it | – |
| Field starts, or starts again | ends | ends | ends | learned | ends | – |
| Keyboard hides | – | – | ends | learned | – | – |

  "–": the path doesn't touch it, like any path not listed. A path may then leave something new pending, as a space or a picked word do; the table is about what was there before. The words whose correction was rejected and those inserted from the clipboard last until another field starts, not when the same one starts again.
- AC1 One test per path of the table, through the service and its keys, on what the user would notice: a space after it gives a period or not, delete restores the typed word or the glide or only deletes, the word is learned or not, the emoji is still offered or not, the symbols page returns or not. The tests are written first and pass on the parent commit without the new class; where the parent does something else than the table, the parent is right, the table is corrected and Result says it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PendingStateTest.kt "each path ends what it ended"
- AC2 The class alone: every path and every kind of pending state → the table, and a path added without its row fails · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TypingStateTest.kt "the table is complete"
- AC3 Any single "ends", "learned" or "dropped" of the class changed for its opposite → AC2 fails, and AC1 too wherever it can be noticed; tried on five cells of different rows and columns, named in Result · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TypingStateTest.kt "the table is complete"
- AC4 Type a word, correct it, glide another, then dump and log everything → no line contains them · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "typed text never logged", "glided words never logged", "corrections never log typed text"
- AC5 `tools/perf.sh` on the owner's phone → typing, keyboard shown, cold start and emoji panel meet the targets of perf/R4, and none is worse than 016's numbers beyond the spread of its own runs; it covers 083, 084 and 085 together · manual: its table beside 016's, in Result

MODIFIED project/R9: the list of jobs with a class of their own adds "the pending typing state (typing/R20)". The other ACs unchanged.
- AC1 As it was, and the service has no variable of its own for any column of typing/R20's table · test: app/src/test/kotlin/io/github/acdc14/lino/ime/ServiceStructureTest.kt "each job lives in its class"
- AC10 AC4 and AC5 hold for this change too: existing tests pass with no assertion touched · test: tools/check.sh, tools/e2e.sh

## Security
- The state holds typed words: in memory only, ended with the field as today, never logged (AC4), with no text form that a log could print.
- Password fields: nothing is learned or offered there; the existing tests stay (`PasswordFieldTest`).

## Lenses
security ✓ typed words move to another class · ui ✗ · data ✗ · performance ✓ code on the path of every key · ops ✗ · testing ✓

## Assumptions
- The table was read from the code, not run; AC1 is what settles it, before anything moves. Correcting a cell to what the parent does isn't a change of behavior, so it is reported and keeps the approval.
- The differences between paths may be oversights (opening the clipboard panel doesn't learn the word just ended, say). Each one that looks so is listed in Result with what the user would see, classified, and goes to Ideas or to a change of its own.
- The current word isn't part of the table: `CurrentWord` already owns it, and each path keeps ending it, or not, as today.
- If AC5 shows a slowdown → fixed here, or back to the owner.
- As in 083: no line count as a criterion, names are the Plan's, after 016.
- security: new personal data → none; retention → as today; dependencies → none.
- performance: critical flow → each key; no allocation or thread added on it.
- testing: levels → JVM tests for the class, for each path through the service, and the full E2E; time → the injected clock.
- testing: Verify scenario → `tools/e2e.sh`; on the emulator, correct and undo, glide and undo, double space, a learned word, with a panel and a rotation in between; on the phone, `tools/perf.sh`.

## Plan

## Result
- Approved: in session, 2026-12-30
