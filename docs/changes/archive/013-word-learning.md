# 013 Word learning · learning · M

Goal: Optionally learn new words on the device to improve suggestions, with a list the user can see, export and delete.
Depends on: suggestions/R4, suggestions/R5, settings/R1, settings/R3, field-layouts/R1, autocorrect/R2
Out of scope: learning frequencies of dictionary words, next-word learning, sync or cloud backup of learned words.
Verify: local (needs: KVM emulator)

## Requirements
ADDED learning/R1 Setting "Learn new words" in a Privacy section, off by default. Off: nothing is learned and learned words aren't used; the stored list is kept until the user deletes it.
- AC1 Empty store → off; type a new word twice → nothing stored · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "off by default learns nothing"

ADDED learning/R2 When on, a word not in the dictionary that the user commits (followed by a separator, not undone, not replaced by a suggestion) is stored with a use count. Words of 2–48 letters only (letters plus inner apostrophe or hyphen; no digits). Words with count ≥ 2 join suggestions, ranked with the dictionary, and autocorrect never changes them.
- AC1 Commit "Lino" twice → stored with count 2; "Li" suggests "Lino" · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "learned word joins suggestions"
- AC2 Commit "abc123", "a", or a 49-letter word → nothing stored · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "rejects non-words"
- AC3 Learned "Lino" with autocorrect on, "Lino" + space → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "learned words are not corrected"

ADDED learning/R3 Never learns where the field policy turns learning off: password fields, `IME_FLAG_NO_PERSONALIZED_LEARNING`, email and URL fields.
- AC1 Each of those fields, learning on, commit a new word twice → nothing stored · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "never learns in private fields"
- AC2 E2E (critical flow): learning on, type "zorblat " twice in the password field → no strip, learned words list empty · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/LearningE2ETest.kt "password field no suggestions no learning"

ADDED learning/R4 Storage: Room database version 1 (table of word, language, count, last used in UTC), schema exported and committed; queries off the main thread; covered by the backup and device-transfer exclusion (project/R2).
- AC1 Insert, restart, read → same words and counts · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedWordsDaoTest.kt "persists across restart"
- AC2 Backup rules → exclude the database · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "excludes app data from backups and device transfer"
- AC3 Learn and suggest "zorblat" → no captured log line contains it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "learned words never logged"

ADDED learning/R5 "Learned words" screen in settings: count, list sorted A–Z and paged (50 per page, no repeats or skips), delete one with Undo, "Delete all" with a confirmation dialog (immediate and irreversible), and "Export" to a text file chosen with the system file picker (one word per line, no other data). Empty → "No learned words yet. Turn on Learn new words to start." Error reading → message with retry.
- AC1 120 words → three pages, every word once · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedWordsDaoTest.kt "pages without repeat or skip"
- AC2 Delete one, Undo → restored; delete one, dismiss → gone · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LearnedWordsScreenTest.kt "delete with undo"
- AC3 Delete all, confirm → table empty · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LearnedWordsScreenTest.kt "delete all"
- AC4 Export → file contains exactly the words, one per line · test: app/src/test/kotlin/io/github/acdc14/lino/learning/ExportTest.kt "export writes words only"
- AC5 Empty list and read error → empty state; error with retry, retry loads · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LearnedWordsScreenTest.kt "empty and error states"
- AC6 Captures: 360 dp, en and es, light and dark, list, empty, dialog · manual: `.evidence/013/`

## Security
- Learned words are personal data (in the inventory: on device, until the user deletes them or uninstalls). Purpose: better suggestions.
- Opt-in; never in password, incognito, email or URL fields; digits never stored (no PINs, codes or phone numbers).
- Excluded from system backups and device transfer; never logged (R4 AC3).
- Export only through the system file picker, user-initiated; no network.
- New dependency in the stack: Room (with KSP); version and license in the PR.

## Mockup
```
 ← Learned words
   Lino                              🗑
   zorblat                           🗑
   ...
 ───────────────────────────────────────
   3 words          [Export] [Delete all]   (fixed bar)
```

## Lenses
security ✓ personal data · ui ✓ new screen · data ✓ new Room schema · performance ✓ suggestion merge in the typing path, DB off main thread · ops ✗ · testing ✓

## Assumptions
- data [!] deletes or transforms existing data → no; new database. User-initiated deletion is the feature.
- data: migration → none (v1); schema JSON committed for future migrations.
- data: growing list → paged, 50 per page.
- Learned after 2 commits (fewer typos learned); the list shows every stored word, including count 1, for transparency.
- Delete all uses a confirmation, not undo: undo would keep the words around after the user asked to erase them.
- Export is added because the privacy rules require users can export their data (security.md rule, Privacy).
- Turning learning off keeps the list; the screen offers Delete all.

## Plan
1. Room entity, DAO, database; schema export.
2. Learning policy (pure) and hook on word commit; merge into the suggestion engine; autocorrect exception.
3. Settings Privacy section, learned words screen, export.
4. Tests, E2E, captures.

## Result
- Check: `.setout/run-check.sh` → pass (8b82d54)
- Security review: 0 findings (`/security-review`); osv-scanner: Room's KSP processor brought Guava 33.2.1-jre (GHSA-xxph-c9ww-hj94, build time only) → pinned to 33.8.0-jre with the tooling pins; rescan clean
- Reviews: security CONCERNS (Result lacked the security review and osv lines; added) · ui PASS (es title wraps to two lines at 360 dp, non-blocking) · data CONCERNS (A–Z queries sort by `word COLLATE NOCASE` with no index; fine at expected sizes) · performance CONCERNS (store reads/writes share the suggestion thread; the in-memory index is rebuilt on each learn and reloaded on each show; to measure in 016) · testing PASS (R2 AC1 and R3 AC1 broken on purpose, their tests failed, restored)
- Verify: `tools/e2e.sh` → OK (13 tests), incl. `LearningE2ETest` (text field learns and suggests "zorblat"; password field shows no strip, stores nothing) and `SettingsAccessibilityTest` now also on the learned words page
- Manual: R5 AC6 → `.evidence/013/` (en/es × light/dark: list, dialog, empty; main page Privacy section)
- Owner fix (2026-12-13): title alone, total + Export + Delete all in a fixed bottom bar; ui re-review CONCERNS only on timing (captures 07:08 from the same tree committed as a15ec03 at 07:11, minus the temporary capture test), otherwise PASS
- Out of scope: settings status bar icons stay dark in dark theme (since 008)
