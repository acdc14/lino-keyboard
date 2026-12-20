# 043 Deleted words not relearned · learning, release · M

Goal: A learned word the user deletes isn't learned again by typing; only adding it by hand brings it back.
Depends on: learning/R2, R4, R5, R6, R7 (013, 026), release/R6 (015), project/R2 (001). Build order: after 042
Out of scope: a screen that lists or edits the deleted words; blocking words that were never learned; hiding dictionary words; exporting the deleted words; words deleted before this version (they aren't known); version bump and release.
Verify: local (needs: KVM emulator)

Owner decision, session 2026-12-19: a deleted word isn't learned again by typing; adding it by hand from the strip lifts the block; the list stays on the phone; "Delete all" empties it too; undoing a delete doesn't leave the word blocked.

## Requirements

MODIFIED learning/R4 Storage: "Room database version 1 (table of word, language, count, last used in UTC)" becomes "Room database version 2: learned words (word, language, count, last used in UTC) and deleted words (language, word in lowercase; nothing else)". Adds "Version 1 migrates by adding the empty table; no learned word changes." Rest unchanged.
- AC1 unchanged, plus a deleted word that is still blocked after the restart · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedWordsDaoTest.kt "persists across restart"
- AC2 unchanged: the rules exclude the whole database folder, so the new table too.
- AC3 Learn, delete, type again and add "zorblat" → no captured log line contains it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "learned words never logged"
- AC4 Database file made with version 1's committed schema and three words in two languages, opened by the new version → same words, counts and dates; deleted words empty; Room accepts the schema · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedWordsMigrationTest.kt "version 1 keeps every word"

ADDED learning/R8 Deleted words: deleting a word in the Learned words screen (learning/R5) also records it as deleted, in its language, in the same transaction. While it is recorded, typing never learns it in any case form ("lino", "Lino"), in that language only; other words and languages aren't affected. It leaves the record when:
- the delete is undone: the word comes back as it was, in the same transaction;
- the user adds it by hand from the strip (learning/R6); undoing that add puts the record back;
- "Delete all" runs: it empties both lists.

The record doesn't expire, stays when learning is turned off, and is never suggested or exported. Expired words (learning/R7) and an undone manual add aren't deletions: they can be learned again.
- AC1 Automatic, "zorblat" learned, deleted in the screen, committed five times → nothing stored, "zorb" doesn't suggest it; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "deleted word is not relearned"
- AC2 "Lino" deleted, "lino" and "LINO" committed → nothing stored; "linoo" committed → stored; "lino" in the other language → stored · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "deletion covers case forms in its language"
- AC3 Delete, then Undo → word, count and last use restored, and one more use adds one · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LearnedWordsScreenTest.kt "undo lifts the block"
- AC4 Deleted word typed in Manual and in Automatic → the strip offers the add as for any unknown word; add → stored, suggested and learned by typing from then on; tap the check → removed and blocked again · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "adding a deleted word lifts the block"
- AC5 "Delete all" with deleted words recorded → both tables empty; a word deleted before is learned again by typing · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LearnedWordsScreenTest.kt "delete all forgets deleted words"
- AC6 Single-use word expired, and a word added by hand and undone → both learned again by typing · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedWordsDaoTest.kt "expiry does not block"
- AC7 Word deleted in settings while the keyboard still has it in memory, then committed → not stored · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "block is checked in the store"
- AC8 Store failure on delete, undo or learn → the row and the record change together or not at all; the keyboard keeps typing · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedWordsDaoTest.kt "delete and block are one transaction"
- AC9 E2E: Automatic, type "zorblat " three times, delete it in Learned words, type it three more times → the list stays empty and "zorb" offers no "zorblat" · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/LearningE2ETest.kt "deletedWordIsNotRelearned"

MODIFIED learning/R2: after "that the user commits (…)" adds "and hasn't deleted (learning/R8)". ACs unchanged.

MODIFIED learning/R6: adds "Adding a deleted word lifts its block (learning/R8)". ACs unchanged.

MODIFIED learning/R5 "Learned words" screen: adds "The message after a delete says the word won't be learned again by typing. While deleted words are recorded, a line says how many and what they are for, and "Delete all" stays available even with no learned words; its dialog says it forgets them too. Export shows only with learned words." Rest unchanged.
- AC1–AC4 unchanged.
- AC5 unchanged without deleted words.
- AC6 unchanged.
- AC7 Last learned word deleted → empty state plus the line "1 deleted word won't be learned again", "Delete all" shown, "Export" not; Delete all and confirm → empty state alone · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LearnedWordsScreenTest.kt "deleted words can be forgotten with an empty list"
- AC8 New and changed texts, plurals included, in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC9 Captures at 360 dp, en and es, light and dark: list with the line, message after a delete, empty list with the line, dialog → nothing clipped · manual: `.evidence/043/`

MODIFIED release/R6 Privacy notice: "(learned words, recent emoji, settings)" becomes "(learned words, deleted words, recent emoji, settings)". AC1 unchanged.
- AC2 `PRIVACY.md` has en and es sections and matches the in-app text · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "PRIVACY md matches the privacy notice in the app"; the owner's approval of this spec signs off the wording below.

Wording (en · es):
- Stored, new paragraph after learned words: "Deleted words: when you delete a learned word, Lino keeps that word and its language, only so typing doesn’t teach it again." · "Palabras borradas: cuando borras una palabra aprendida, Lino guarda esa palabra y su idioma, solo para no volver a aprenderla cuando la escribas."
- How to delete, after "one by one or all at once.": "Delete all also erases the deleted words Lino keeps. Adding one again from the suggestion bar erases it from that list." · "Borrar todo elimina también las palabras borradas que Lino guarda. Si vuelves a añadir una desde la barra de sugerencias, sale de esa lista."

## Security
- Data: deleting one word no longer erases it from the phone. What stays is the word and its language, with no count or date. The screen, the dialog and the privacy notice say so, and "Delete all" erases it.
- Stored as plain text: a hash of a single word is easy to guess, so it would protect nothing.
- Inventory (`docs/security.md`), new row: "Deleted words: word, language | So a deleted word isn't learned again | Entered by deleting a learned word; only the user, on the device (same Room database, no backup); never exported or suggested | Until the user adds the word by hand, deletes all learned words, clears the app's data or uninstalls".
- Backup: same database file, excluded from backups and device transfer (project/R2 AC3).
- Never logged: store errors log the exception type only, as today.
- Fields where learning is off never learn, so they never read or change the record.
- `/security-review` before the PR is ready.

## Mockup
```
 ←  Learned words                      ←  Learned words

 Lino                     🗑
 Español                                  No learned words yet. Choose
 zorba                    🗑              Manual or Automatic in Learn
 Español                                  new words to start.

 ┌──────────────────────────────┐      ┌──────────────────────────────┐
 │ 2 words    Export  Delete all│      │ 1 deleted word won't be      │
 │ 1 deleted word won't be      │      │ learned again      Delete all│
 │ learned again                │      └──────────────────────────────┘
 └──────────────────────────────┘
```

## Lenses
security ✓ new personal data, see Security · ui ✓ · data ✓ · performance ✗ one indexed read per learned word, off the main thread · ops ✗ · testing ✓

## Assumptions
- data: new entity → `deleted_words`, key (language, word), both required; the migration is additive and generated by Room from the committed schemas (1 and 2); nothing is deleted or transformed.
- data: growing list → one row per word the user deletes by hand; never loaded whole, only counted and looked up.
- data: case → compared in lowercase, accents kept, as the learned words themselves.
- security: retention → no expiry, since a block that ends by itself would relearn the word; the user empties it.
- security: export → not included: it is a list of words the user doesn't want, and Export writes the learned ones (learning/R5).
- ui: the delete message becomes "Deleted “%1$s”. Typing it won’t teach it again."; the dialog adds "The words you deleted before can be learned again."; components → existing ones; motion → none.
- testing: the migration test builds the version 1 file from `app/schemas/…/1.json`, so no `room-testing` dependency is added.

## Plan
1. `learning/DeletedWord.kt` entity; `LearnedWordsDatabase` version 2 with a Room auto-migration; commit `app/schemas/…/2.json`.
2. `LearnedWordsDao` and `LearnedWordsRepository`: transactions for delete, restore, delete all, learn (checks the record first) and add by hand; a count of deleted words.
3. `SuggestionEngine`: `learn` leaves its memory alone when the store refuses the word; `add` and `undoAdd` keep and restore the record.
4. `LearnedWordsModel`, `LearnedWordsPage`: the count line, "Delete all" with an empty list, texts; strings en and es.
5. `PRIVACY.md`, `docs/security.md` (assets, controls, inventory).
- Tests: as listed; `FakeLearnedWords` follows the same rules; run `tools/e2e.sh` (learning is part of a critical flow).
- Risks: the migration runs on the owner's real words: Verify installs v0.2.0 on the emulator with learned words, updates over it and compares the list.

## Result
- Check: `.setout/run-check.sh` → pass
- Verify: `tools/e2e.sh` → OK (47 tests), with `deletedWordIsNotRelearned`
- Verify, update: published v0.2.0 with four learned words in two languages, this build (minified) installed over it → same words, counts and dates; database version 1 → 2; same list on screen
- Manual: learning/R5 AC9 → list, message, empty list and dialog in en and es, light and dark: nothing clipped
- Out of scope, test only: `SettingsAccessibilityTest` failed at times on text scrolled behind Android's translucent navigation bar, now also in the longer privacy notice; it no longer judges the contrast of what that bar covers, and checks the notice at the top and at the end
- Security review: `/security-review` and the security lens → no vulnerabilities; records change in one transaction, nothing logged, private fields never touch them
- Reviews: security PASS (its two CONCERNS were missing evidence: the check on the final code and the line above) · data PASS · ui CONCERNS (the dialog's "words you deleted before" can be misread; with an empty list its title still says "learned words"; approved wording kept) · testing PASS (broke R8 AC4 and AC8, both caught)
