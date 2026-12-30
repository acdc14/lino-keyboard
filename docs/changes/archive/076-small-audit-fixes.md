# 076 Small audit fixes · languages, emoji, suggestions · M

Goal: Six small defects go: a cleared or turned-off choice never comes back from the backup, preferences survive a power cut, delete works in a full field, the default language follows the phone's, the emoji search tells "loading" and "failed" from "not found", and ℹ️ enters the recents.
Depends on: languages/R1, R4 (006), emoji/R3, R4, R6 (009, 032), suggestions/R7 (064, 067, 068), learning/R2 (026)
Out of scope: how Clear and its Undo work (063); the learned words' database; telling the user that a preference couldn't be saved; the emoji panel's own look after a failed load; version bump and release.
Verify: local (needs: KVM emulator)

Escaped defects, found in an audit of `main`. All read in the code, none reproduced.

| # | Today | Type | Cause |
|---|---|---|---|
| 1 | After Clear, the old recent emoji stay in the preferences' `.bak` until the next write, and come back if the main file is corrupt. A setting just turned off (clipboard history, learning) comes back on the same way. `PRIVACY.md` gives Clear as the way to delete the recents | gap (006, 009) | `PrefsStore.write` makes the previous file the backup |
| 2 | A power cut just after a change can leave the main file empty, depending on the phone's file system; the `.bak` from before the change is then used | gap (006) | the temporary file is renamed without being synced to disk |
| 3 | In a field at its maximum length, letters it drops stay in the current word: the first deletes change nothing and the strip shows a word that isn't there | bug (011) | `CurrentWord` never checks what the field took, and no report comes when nothing changed |
| 4 | With no language list stored, a change of the phone's language isn't followed until the keyboard's process restarts. On Android 13+ the default follows Lino's own per-app language instead of the phone's | bug (006) | `AndroidSettings.repository` takes the language once; it is read from the app's resources |
| 5 | The emoji search says "No emoji found" while the emoji load and after a failed load | bug (009) | `showsNoResults` only looks at the query and the results |
| 6 | ℹ️ never enters the recents | bug (009) | `plausible` rejects letters, and U+2139 counts as one. It is the only such emoji in the bundled data |

## Requirements

MODIFIED languages/R4: "(atomic write, `.bak`, validated on load)" becomes "(each change is written whole and synced to disk before it replaces the file; then the `.bak` gets the same values, the same way; validated on load)". Adds "A write that fails leaves the files that were there, and the next change writes everything again. When the store opens, a `.bak` that differs from a valid main file is brought up to date, off the main thread." Rest unchanged.
- AC1, AC2 and AC4 unchanged.
- AC3 (modified) Two changes, then a corrupt main file with a valid `.bak` → the values of the last change; both corrupt → defaults; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/prefs/PrefsStoreTest.kt "corrupt store recovers from bak"
- AC5 Clipboard history on, learning Automatic and recents 😀 🐱 stored; turn both off and clear the recents; main file corrupted → both off and recents empty, and neither file has 😀; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/prefs/PrefsStoreTest.kt "the backup never brings back what was turned off"
- AC6 A `.bak` with older values next to a valid main file (an update from an earlier version) → after opening, both have the main file's; main file invalid → the `.bak` isn't touched on opening · test: app/src/test/kotlin/io/github/acdc14/lino/prefs/PrefsStoreTest.kt "an old backup is brought up to date"
- AC7 Fake file access: for each file, in order, write, sync, replace, the main one first; a failure at each step → main or `.bak` still valid, one log line without values, and the next change stores all of them; the order part fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/prefs/PrefsStoreTest.kt "a failed write keeps a valid file"

MODIFIED emoji/R4 Recents: adds "Clear takes them out of the store and its `.bak` at once; Undo works from memory and stores them again. Every emoji of the bundled data can enter." Rest unchanged.
- AC1 to AC15 unchanged (AC13 to AC15 are 063's).
- AC16 Recents 😀 🐱, clear with the panel open → neither file has them; Undo → stored again; clear, and the process ends before the panel closes → still empty at the next start, whichever file is read; the first part fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "clear leaves nothing in the backup"
- AC17 Each emoji of the bundled data, ℹ️ included → enters the recents and is there after a restart; "abc", "12" and "x" stored → dropped; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "every bundled emoji can be a recent"

MODIFIED suggestions/R7 Current-word tracking (text as left by 064, 067 and 068): adds "The current word is what the field has: letters the field drops, as when it is full, leave the word before the next delete, pick or separator acts on it, and leave the strip without delaying the key. A word the field cut short is neither corrected nor learned." Rest unchanged.
- AC1 to AC12 unchanged.
- AC13 Field with a maximum of 4, "holamu" typed → current word and strip "hola"; one delete → "hol", another → "ho"; the same with a maximum of 5, "hola " and "xy" → no current word, one delete → "hola"; with and without reports; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/CurrentWordTest.kt "a full field keeps only what fits"
- AC14 Full field, autocorrect on and learning on Automatic, a word cut short, then a space, also after deleting text elsewhere to make room → neither corrected nor stored; field that doesn't give its text (null) → typing and delete as today · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/CurrentWordTest.kt "a cut word is not corrected or learned"

MODIFIED languages/R1: adds "The device language is the phone's, not the one chosen for Lino in the system's per-app language setting, and it is read again each time the keyboard shows or settings open." Rest unchanged.
- AC1 and AC2 unchanged.
- AC3 Nothing stored, phone in es, keyboard shown → es; the phone changes to en, same service, shown again → en, layout and dictionary included; a list stored → unchanged; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "the default follows the phone's language"
- AC4 API 33+, phone in en and Lino's per-app language es, nothing stored → en enabled, settings texts in es; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "the app's language doesn't choose the keyboard's"

MODIFIED emoji/R3 Search: "No results → "No emoji found"" becomes "No results → "No emoji found", only once the emoji are loaded. While they load the results row is empty, and it fills by itself when they arrive. After a failed load, with or without a query, it says "Couldn’t load the emoji" ("No se pudieron cargar los emoji"); opening the panel again tries again (emoji/R6)." Rest unchanged.
- AC1 to AC15 unchanged.
- AC16 Loader held, search "gato" → no text in the row and no such TalkBack node; released → 🐱 without another key; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "loading is not an empty result"
- AC17 Loader fails before the search opens, and while it is open → the failure text, read by TalkBack, not "No emoji found"; panel opened again with a good loader, search "gato" → 🐱, and "zzzz" → "No emoji found"; the text exists in en and es; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "a failed load says so"
- AC18 Captures at 360 dp, light and dark, en and es, font scale 1.0 and 2.0: the failure text, next to "No emoji found" → nothing clipped · manual: `.evidence/076/`

## Security
- Clearing the recents and turning off learning or clipboard history no longer leave the earlier state on disk, which makes `PRIVACY.md` true as written. Copied texts were never on disk.
- Logs of failed writes: the kind of error only, never values.
- The field's text is read once more per word, only where suggestions are allowed; in memory, never logged.

## Lenses
security ✓ deleting personal data, privacy choices · ui ✓ one new text · data ✓ how preferences are written; same format and version, no migration · performance ✗ the writes stay off the main thread; the field check doesn't hold the key back, and typing is measured in 016 · ops ✗ · testing ✓

## Assumptions
- One rule for the whole store, instead of a list of private keys → simpler, and no future setting can be forgotten. Cost: the `.bak` no longer holds the values before the last change, only a second copy of the current ones; it protects from a damaged file, as before, not from an unwanted change.
- Power cut between the two files → the main one is already right; the next opening updates the `.bak` (AC6).
- Failed write (disk full) → logged and written with the next change, as today; the user isn't told. A Clear that couldn't be written can come back after a restart.
- A power cut can't be reproduced in a test: AC7 checks the order of the steps.
- Owner, per-app language → it chooses the language of Lino's texts (settings/R5), not the one typed. Someone with nothing stored whose per-app language differs from the phone's sees the keyboard change after the update, and can choose it in settings. Alternative: keep following the per-app language, and only fix the refresh.
- Android 10 to 12 have no per-app language → the resources' language is the phone's.
- Owner, failure text → shown only in the search. Alternative: an empty row, which hides the failure.
- Loading → no text: it takes moments, and a flash of text would be worse.
- Dropped letters are found by reading the text before the cursor, which Android answers after applying the edits before it. A field that gives no text keeps today's behavior.
- 063 → independent, in any order: AC5 and AC16 clear with the gesture there is when it's built.
- 064, 067 and 068 → built before: they change the same tracking.
- testing: levels → JVM tests with injected file access, and Robolectric. Failure cases → AC6, AC7, AC14, AC17.
- testing: Verify scenario → emulator: a field with a maximum length in the test host; the phone's language changed with the keyboard's process alive, and the per-app language (Android 13+); clear the recents and look at both files in a debug build. `tools/e2e.sh` (typing, emoji search and settings are critical flows).

## Plan
- `PrefsStore`: each change is written, synced and put in place, first the file and then its `.bak`, through `Disk` (tests give a failing one); opening brings an older `.bak` up to date on the writer.
- `EmojiRecents.plausible` lets ℹ in. `EmojiSearchBar.Source`: loading, ready or failed, and one `message` for the row and TalkBack.
- `AndroidSettings.phoneLocales`: `LocaleManager.getSystemLocales` from API 33, the resources before; `SettingsRepository` asks at each load.
- `CurrentWord.settle`: keeps only what the field took. Asked 100 ms after the last letter, unless a report already confirmed the word, and before a delete, pick or separator; words cut short are remembered while the field lasts, neither corrected nor learned.
- Test host: `--ei max_length N`. Tests: the ones the ACs name.
- Risks: a field that answers with text older than the last letter would lose it (Assumptions); a corrupt file overwriting a good `.bak` (AC6, AC7).

## Result
- Approved: in session, 2026-12-28
- Spec recheck: 2026-12-30, still right against `languages`, `emoji`, `suggestions` and `learning` with 063, 068, 070 and 078 in; nothing approved changes
- Verify: 2026-12-30, emulator API 36 · a field with room for 4 letters and 6 typed: one delete leaves 3, another 2; an emoji used is in `prefs.json` and its `.bak`, and after Clear in neither, with Undo offered; nothing stored, phone in en and Lino in es → English keyboard; `EmojiE2ETest`, `TypingE2ETest`, `SuggestionsE2ETest` and `SettingsE2ETest` pass; no crashes. The rest of `tools/e2e.sh` runs in CI (label `e2e`). Only in unit tests: the phone's language changed with the keyboard running, the settings' texts with Lino in es, a power cut
- Captures (emoji/R3 AC18): 16, en and es, light and dark, font scale 1.0 and 2.0 at 360 dp, in `.evidence/076/captures/`, ready to review: `search-failed` (a build without the emoji list) and `search-none`; nothing clipped. The two sets have different palettes, left by the tests run before
- Security review: 2026-12-30, the diff read by hand following the checklist of `/security-review` (the skill only sees the diff of its own folder): no findings. A cleared or turned-off value leaves both files at once; the field's text is read only where suggestions are allowed
- Review security: 2026-12-30, CONCERNS, nothing blocking · fixed, each with a test: a cut word made shorter could be learned; a field that answers with empty text lost the word; letters dropped after a dropped space stayed in the word; a failed write left its temporary file · known limit: the folder isn't synced, so a power cut right after a Clear can bring back the state before it, whole
- Review data: 2026-12-30, PASS · order of writes, failures at each step, an old `.bak` at opening, versions and validation. Known limit, inside the failed-write Assumption: if only the `.bak` can't be written, it keeps the values before until the next change or opening
- Review ui: 2026-12-30, CONCERNS · the new text, its TalkBack node, tokens and captures are right; `docs/design-system.md` didn't name the new text (fixed)
- Review testing: 2026-12-30, PASS · the `.bak` as a copy of the previous file (languages/R4 AC5) → "the backup never brings back what was turned off" and two more of `PrefsStoreTest` fail; nothing asked to the field (suggestions/R7 AC13) → "a full field keeps only what fits" and "a cut word is not corrected or learned" fail
