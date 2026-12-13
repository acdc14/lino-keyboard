# 012 Autocorrect · autocorrect · S

Goal: An opt-in autocorrect that fixes clear typos and missing accents when a word ends, easy to undo.
Depends on: suggestions/R4, suggestions/R5, settings/R3, field-layouts/R1
Out of scope: grammar or multi-word correction, correction against learned words (013 adds that exception), next-word prediction.
Verify: local (needs: KVM emulator)

## Requirements
ADDED autocorrect/R1 Setting "Autocorrect" in the Typing section, off by default.
- AC1 Empty store → autocorrect off · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "autocorrect off by default"

ADDED autocorrect/R2 When on, typing a separator (space, punctuation, Enter) after a word replaces it with the best candidate if: the word isn't in the dictionary (case- and accent-insensitive exact match counts as present, except a missing accent, which is corrected), the word has only letters, and the candidate is within edit distance 1 (words ≤ 4 letters) or 2 (longer) and above the confidence threshold. The strip marks the pending correction (bold and accent underline, not color alone).
- AC1 es "cancion" + space → "canción " · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "restores missing accent"
- AC2 en "teh" + space → "the " · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "fixes transposition"
- AC3 Dictionary word "casa" + space → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "known word untouched"
- AC4 "abc123" or "xqzt" (no confident candidate) + space → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "no confident candidate no change"
- AC5 Setting off → "teh" + space → "teh " · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "off does nothing"

ADDED autocorrect/R3 Undo: delete right after a correction restores the typed word (and the separator); that word isn't corrected again in this field until focus changes.
- AC1 "teh" + space → "the "; delete → "teh "; space again → "teh  " not corrected · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "delete undoes and sticks"

ADDED autocorrect/R4 Never corrects where the field policy turns suggestions off, nor in email and URL fields.
- AC1 Email field, setting on, "teh" + space → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "off in email url and no-suggestion fields"

ADDED autocorrect/R5 TalkBack announces a correction ("Corrected to the"); captures of the marked candidate in light and dark.
- AC1 Correction applied → announcement · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "correction is announced"
- AC2 Captures · manual: `.evidence/012/`

## Lenses
security ✗ no new data or boundary · ui ✓ setting, strip marking · data ✗ one new settings key in the existing store · performance ✓ runs on separator in the typing path; same-frame target · ops ✗ · testing ✓

## Assumptions
- Edit distance thresholds and the confidence threshold are named constants in the domain, tuned with the test table.
- A missing accent counts as an error even when the unaccented form exists only as a rarer word (e.g. "cancion" → "canción").
- Undo by delete only (no tap-to-revert in the strip).

## Plan
1. `autocorrect/` domain over the suggestion engine (pure, table tests).
2. Hook on separators in the service; undo state; strip marking; setting row.
- Tests: as listed.

## Result
- Build: check passes; all listed tests added.
- Correction is computed with each lookup (background thread) and applied on the separator only when the result for that exact word has arrived; a word ended before its lookup returns is left as typed.
- Verify (reference emulator, API 36, 360 dp): `tools/e2e.sh` E2E OK (12 tests). 12 captures in `.evidence/012/`: settings row, en "teh" marked and corrected, es "cancion" marked, corrected and undone by delete, light and dark. They caught a bug, fixed with test rows: one edit turned 1–2 letter words into others ("ca" → "a"); words under 3 letters now get accent fixes only.
- Known limit, for 016: right after the keyboard process starts, lookups wait behind the dictionary load (a few seconds on the emulator), so the first words typed then aren't marked or corrected.
- Timing (JVM, real dictionaries): exact or accent cases < 0.1 ms, edit-distance search 1–5 ms per word; device p95 measured in 016.
- Review ui: PASS — reuses the HIGHLIGHTED strip state (bold + accent underline, not color alone), SwitchListItem row, en/es strings, no new hardcoded values.
- Review performance: CONCERNS — nothing heavy on the main thread; stale lookups skipped. Addressed: correction and separator in one batch edit (same frame); a lookup superseded after its candidate scan skips the correction search. Open for 016: on-device cost of the search per keystroke.
- Review testing: PASS — both breaks caught: known-word path off (R2 AC3, "known word untouched", plus two accent tests on the same path) and undone word not kept (R3 AC1, "delete undoes and sticks"); files restored.
- Manual check: owner confirms the captures in `.evidence/012/` (`visual-review`).
