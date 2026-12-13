# 026 Learning modes · learning · M

Goal: "Learn new words" becomes Off / Manual / Automatic, words can be added by hand from the suggestion strip, and automatic learning resists typos (more uses, stricter near common words, single-use words expire).
Depends on: learning/R1–R5 (013), suggestions/R5, autocorrect/R2, settings/R3, field-layouts/R1
Out of scope: adding words from the settings screen (typing them in a field); editing a learned word; a learned-words index or Room schema change; learning frequencies of dictionary words; next-word learning.
Verify: local (needs: KVM emulator)

## Requirements
MODIFIED learning/R1 Setting "Learn new words" in the Privacy section, a choice of Off (default), Manual or Automatic, shown as a value row that opens a single-choice dialog (like Theme). Off: nothing is learned or added and learned words aren't suggested. Manual: only words the user adds by hand (learning/R6) are stored; typing changes nothing in the store. Automatic: typing learns (learning/R2) and manual add works too. In Manual and Automatic every stored word that meets its threshold is suggested. The stored list is kept in every mode until the user deletes it. Each option's hint says what it does.
- AC1 Empty store → Off; type a new word three times → nothing stored · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "off by default learns nothing"
- AC2 Manual, commit "zorblat" three times → nothing stored; a stored word with count 3 is suggested · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "manual mode learns only by hand"
- AC3 Prefs file version 1 with `learn_words` "true" / "false" / missing / "garbage" → version 2 with mode Automatic / Off / Off / Off, `learn_words` removed, other keys unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/prefs/PrefsStoreTest.kt "migrates learn words to learning mode"
- AC4 Invalid stored mode → Off, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "invalid value falls back per key"
- AC5 Choose each mode in the dialog → row shows it and the keyboard applies it at next show · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "learning mode choice"

MODIFIED learning/R2 In Automatic, a word not in the dictionary that the user commits (followed by a separator, not undone, not replaced by a suggestion) is stored with a use count and last use. Words of 2–48 letters only (letters plus inner apostrophe or hyphen; no digits). A word joins suggestions, ranked with the dictionary, at 3 uses; at 5 uses when it is one edit (autocorrect's folded optimal string alignment distance, ≥ 3 letters) from a dictionary word of frequency ≥ autocorrect's one-edit threshold (80). Autocorrect never changes a word that is suggested.
- AC1 Commit "Lino" twice → count 2, "Li" doesn't suggest it; third time → count 3, "Li" suggests "Lino" · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "learned word joins suggestions"
- AC2 Commit "abc123", "a", or a 49-letter word → nothing stored · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "rejects non-words"
- AC3 Suggested "Lino" with autocorrect on, "Lino" + space → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "learned words are not corrected"
- AC4 en "thw" (one edit from "the") committed 4 times → not suggested; 5th → suggested; "zorblat" (no near word) suggested at 3 · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "near typos need more uses"

ADDED learning/R6 Manual add from the suggestion strip, in Manual and Automatic, where the field policy allows learning (learning/R3). The current word is addable when it passes the word rules of R2, isn't in the dictionary (case- and accent-insensitive, as autocorrect/R2), and isn't already suggested. Then: with no candidates the center slot shows an add icon; in any case a long-press on the left (typed-word) slot adds it. Adding stores the word in the active language at once with the count its threshold needs (3 or 5; a higher count is kept), so it is suggested right away. While it stays the current word the center slot shows a check; tapping it (or long-pressing the left slot again) undoes the add, restoring the previous count or removing the word. Later it is removed from the Learned words screen. TalkBack: the icon reads "Add <word> to learned words", the check "Remove <word> from learned words", and adding or removing is announced.
- AC1 Manual, type "zorblat" (no candidates) → add icon in the center; tap → stored, count 3; delete the word, type "zorb" → "zorblat" suggested · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "add icon stores word"
- AC2 Type "Linu" with candidates ("Linux") → no icon; long-press left slot → "Linu" stored and suggested · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "long press typed word adds it"
- AC3 After adding, tap the check → word removed (or previous count restored); no icon after the word ends · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "undo manual add"
- AC4 Off mode; email, URL and `IME_FLAG_NO_PERSONALIZED_LEARNING` fields; a dictionary word ("casa"); "abc123"; a word already suggested → no icon, long-press stores nothing · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "manual add follows field policy and word rules"
- AC5 Icon and check labels localized; add and remove announced · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "manual add is labeled and announced"
- AC6 E2E: Manual mode, type "zorblat" in the text field, tap the add icon, clear, type "zorb" → strip suggests "zorblat"; Learned words lists it · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/LearningE2ETest.kt "manual add from strip"
- AC7 Captures at 360 dp, light and dark, en and es: add icon, check after adding, long word with icon · manual: `.evidence/026/`

ADDED learning/R7 Retention: words with count 1 not used for 30 days are deleted. The deletion runs off the main thread when the keyboard is shown, at most once a day, in every mode; it is idempotent and logs no words. Manually added words never expire (their count is ≥ 3).
- AC1 Clock at day 31: "zorb" count 1 last used day 0 → deleted; count 1 used day 2 and count 2 used day 0 → kept · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedWordsDaoTest.kt "expires single use words"
- AC2 Expiry run twice the same day → second run doesn't query; run requested from the main thread → executes on the engine's background dispatcher · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "expiry runs off main thread once a day"

MODIFIED learning/R5 "Learned words" screen in settings: count, list sorted A–Z and paged (50 per page, no repeats or skips), delete one with Undo, "Delete all" with a confirmation dialog (immediate and irreversible), and "Export" to a text file chosen with the system file picker (one word per line, no other data). Empty → "No learned words yet. Choose Manual or Automatic in Learn new words to start." Error reading → message with retry.
- AC1 120 words → three pages, every word once · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedWordsDaoTest.kt "pages without repeat or skip"
- AC2 Delete one, Undo → restored; delete one, dismiss → gone · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LearnedWordsScreenTest.kt "delete with undo"
- AC3 Delete all, confirm → table empty · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LearnedWordsScreenTest.kt "delete all"
- AC4 Export → file contains exactly the words, one per line · test: app/src/test/kotlin/io/github/acdc14/lino/learning/ExportTest.kt "export writes words only"
- AC5 Empty list and read error → empty state with the new text; error with retry, retry loads · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LearnedWordsScreenTest.kt "empty and error states"
- AC6 Captures: 360 dp, en and es, light and dark, list, empty, dialog · manual: `.evidence/013/` (empty state again in `.evidence/026/`)

## Security
- Personal data unchanged in kind (learned words: word, language, count, last use). Inventory row in `docs/security.md` updated: entered by typing (Automatic) or by hand (Manual and Automatic); retention adds "words used once are deleted after 30 days without use".
- Manual add obeys the same field policy as automatic learning (R6 AC4): never in password, `IME_FLAG_NO_PERSONALIZED_LEARNING`, email or URL fields; no digits, so no PINs, codes or numbers.
- The expiry job logs no words (learning/R4 AC3 still holds); counts only.
- Default stays Off; migration maps only an explicit `true` to Automatic, so nobody is opted in by the change.
- No new dependency or permission; the add icon is a Material Symbols vector (decisions.md, icons).

## Mockup
Strip, Manual or Automatic, addable word with no candidates:
```
 | zorblat          |        (+)        |                  |
```
After tapping (+), while "zorblat" is still the current word:
```
 | zorblat          |        (✓)        |                  |
```
With candidates: no icon; long-press "Linu" adds it, then the center shows (✓) until the word ends.
```
 | Linu             |       Linux       |      Linuxes     |
```
Settings, Privacy:
```
 Learn new words                          Off
 Learned words            See, export or delete them

 ┌ Learn new words ─────────────────────────┐
 │ ( ) Off                                  │
 │     Nothing is learned or suggested.     │
 │ ( ) Manual                               │
 │     Only words you add from the          │
 │     suggestion bar.                      │
 │ (•) Automatic                            │
 │     Words you use 3 times, plus words    │
 │     you add. Words used once are         │
 │     forgotten after 30 days.             │
 └──────────────────────────────────────────┘
```

## Lenses
security ✓ personal data, retention · ui ✓ strip affordance, settings choice · data ✓ prefs migration, expiry deletes rows · performance ✓ typing path (threshold per word, strip state), background job · ops ✗ · testing ✓

## Assumptions
- Strip affordance (owner leaned to an icon when there are no suggestions): add icon in the empty center slot when there are no candidates, plus long-press on the typed-word slot that works always (also with candidates, and through TalkBack's long-press). Alternatives: icon only (no way to add when the typed word has prefix candidates); long-press only (invisible, hard to discover); "+" appended inside the left slot (crowds long words at 360 dp).
- Undo: the check in the center slot while the word is current, plus the Learned words screen afterwards. A snackbar-style undo isn't possible inside the keyboard.
- The icon uses existing tokens: strip text color, 24 dp icon, whole slot as the hit area (≥ 48 dp tall band); no new color or motion.
- Manual add stores the threshold count (3 or 5), so no schema change (no "manual" column) and manual words never expire.
- Manual mode doesn't count typed words, also for words already stored; their ranking stays as it was.
- Near-typo threshold 5 uses; "near" = distance 1 to a dictionary word of frequency ≥ 80, words ≥ 3 letters (reusing autocorrect's constants and distance code).
- Retention 30 days for count-1 words only, as decided; count-2 words stay until used again or deleted (they show in the list).
- Existing words with count 2 stop being suggested until used once more; no data transform.
- data [!] transforms existing data → yes, the prefs value `learn_words` is migrated (decided by the owner, 2026-12-13); the expiry deletes rows by policy, disclosed in the hint and in `security.md`.
- data: migration → `PrefsStore` version 1 → 2 (code.md: versioned local saves), tested on v1 fixtures; Room stays version 1.
- data: dates → `last_used` already UTC epoch ms; cutoff computed from the injected clock.
- performance: expiry `DELETE … WHERE count = 1 AND last_used < :cutoff` without an index; the table is small (thousands of rows) and the run is daily and off the main thread. Per-word threshold computed when the learned index is built (off the main thread) and for the one word on each learn, never per keystroke.
- ui: copy keys in en and es; Spanish written in Build. The mode dialog reuses the single-choice dialog of Theme.
- testing: clock injected for expiry; fake learned store in unit tests, Room in-memory for the DAO.

## Plan
1. `prefs/PrefsStore`: version 2, migration `learn_words` → `learning` (`off`, `manual`, `automatic`).
2. `settings/Settings`, `SettingsRepository`, `SettingsScreen`: `LearningMode` enum, value row + choice dialog with per-option hints; strings en/es; empty-state text of the Learned words screen.
3. `learning/LearningPolicy`: `MIN_COUNT` 3, `NEAR_TYPO_COUNT` 5, `threshold(word, dictionary)`, `canAdd(...)`; `autocorrect/Autocorrect`: expose the one-edit nearness check it already computes.
4. `learning/LearnedIndex` and `suggest/SuggestionEngine`: per-word threshold; `add`/`undoAdd` on the engine thread; mode replaces the on/off flag; daily expiry with injected clock.
5. `learning/LearnedWordsDao` / `LearnedWords`: `setCount`, `expire(cutoff)`.
6. `suggest/Words`, `SuggestionStripView`: add/check state in the center slot, long-press on the left slot (long-press delay setting), accessibility targets and announcements; `ic_add` vector (Material Symbols Rounded `add`).
7. `ime/LinoInputMethodService`: learn only in Automatic; wire manual add through the field policy.
8. `docs/security.md`: inventory row and retention.
- Tests: R1 AC1–AC5, R2 AC1–AC4, R5 AC5, R6 AC1–AC5, R7 AC1–AC2 unit/Robolectric; R6 AC6 E2E; R6 AC7 and R5 AC6 captures.
- Risks: long-press on the strip vs. a tap that commits the typed word (cancel the tap once the long-press fires); strip state going stale when the word changes (reset on every current-word change); prefs v2 file read by an older build (not released yet, so only the owner's device).

## Result
- Check: `.setout/run-check.sh` → pass (38cbe8f)
- Verify: `tools/e2e.sh` → OK (14 tests), incl. `LearningE2ETest.manualAddFromStrip` (Manual: add icon stores "zorblat", "zorb" suggests it, Learned words lists it) and the password field case at 3 uses; first run failed once at the boot-time first-show check (system "not responding" dialog on the emulator), rerun passed
- Manual: R6 AC7 and R5 AC6 → `.evidence/026/` (en/es × light/dark: mode dialog, learned words empty state, strip add icon, check after adding, long word with icon)
- Security review: 0 findings (`/security-review`); no new dependency, so no osv rescan
- Reviews: security CONCERNS (privacy test didn't assert the hand-added word "blorf" stays out of the logs; added, with add/undo asserted) · ui PASS · data PASS · performance CONCERNS (reload on each show recomputed nearness for every count 3–4 word; now cached per word and language in the engine) · testing FAIL → PASS (R2 AC4's test passed with nearness ignored: "thw" never reached the top two behind "the" and "then"; now "beautifol"/"beautifo", which has no dictionary completions, fails when broken; R7 AC1 broken on purpose, its test failed; both restored)
