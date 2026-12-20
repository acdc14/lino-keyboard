# 042 Strip emoji · suggestions · S

Goal: Tapping the strip's emoji replaces the word instead of adding the emoji after it, and the emoji offered is the one the user used last among those that match.
Depends on: suggestions/R8 (027), emoji/R4 (009, 032), autocorrect/R3 (012), learning/R2 (026), suggestions/R11 (041). Build order: after 041
Out of scope: emoji search and the emoji panel (they insert, as today); offering more than one emoji; matching rules; a setting to choose between replacing and adding; the order of search results; bringing the word back with delete; version bump and release.
Verify: local (needs: KVM emulator)

Requirement change (owner, session 2026-12-19): replaces 027's "the emoji is added after the word" and its ranking.

## Requirements

MODIFIED suggestions/R8 Emoji suggestions, two parts; the rest unchanged:
- Best match: "Several matches → the best one: the one used most recently (first in the emoji recents, emoji/R4); if none is in the recents, a name match before a keyword match, then panel order."
- Tap: "The emoji and a space replace the word: the current word, or, after a space, the word as committed together with that space. The replaced word isn't autocorrected and doesn't count as committed for learning/R2. If the text before the cursor is no longer that word and space, nothing is deleted and the emoji and a space are inserted."

- AC1, AC2, AC4, AC5, AC7–AC14 unchanged.
- AC3 No recents: word whose name matches one emoji and keyword matches others (fixture catalog) → the name match offered, only one emoji; two keyword matches → the first in panel order · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "offers the best match only"
- AC6 Tap the emoji while composing "pizza" → field "🍕 "; tap it after "pizza " → field "🍕 "; "una pizza" → "una 🍕 "; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "tap replaces the word with the emoji"
- AC15 Fixture where "gato" matches 🐈 by name and 😺 by keyword: recents 😺 → 😺; recents 🐈 😺 → 🐈; recents 😺 🐈 → 😺; recents with neither → 🐈; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "the most recent match wins"
- AC16 es active: the most recent match comes from an English keyword while the Spanish name matches another → the most recent one · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "recents win across languages"
- AC17 Pick 🐱 in the panel, back to letters, type "gato" → 🐱; clear the recents, type it again → 🐈 · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "ranking follows the recents as they change"
- AC18 Autocorrect on, "gatp" + space → "gato "; tap the emoji → only the emoji and a space; delete → one character deleted, no word comes back · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "emoji replaces a corrected word"
- AC19 Automatic learning, a word unknown to the dictionary that matches an emoji: tap while composing, and after the space → nothing stored in both; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "a word replaced by its emoji is not learned"
- AC20 After "pizza ", the host app changes the text before the cursor without a selection update, tap → nothing deleted, the emoji and a space inserted · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "emoji never deletes other text"
- AC21 Emoji search: query "pizza", tap the result with "hola " in the field → "hola 🍕", nothing replaced · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "search inserts without replacing"
- AC22 E2E: type "pizza" and tap the emoji → field "🍕 "; type "pizza", space and tap → "🍕 🍕 " · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SuggestionsE2ETest.kt "stripEmojiReplacesTheWord"
- AC23 Before and after at 360 dp, light, es: field with "pizza" composing and after the tap → word replaced, strip blank · manual: captures in `.evidence/042/before/` (parent commit) and `.evidence/042/after/`

## Lenses
security ✗ no new data: the recents already exist and are only read · ui ✓ · data ✗ · performance ✓ · ops ✗ · testing ✓

## Assumptions
- ui: components, label and layout → unchanged ("Emoji: <name>"); mockup and motion → none.
- The recents are also read in fields where learning is off; they aren't updated there (AC7).
- The order is the stored one at lookup time, not the one the open panel shows (emoji/R4).
- As with any suggestion, a word before existing text leaves the space that follows it: "pizza| ya" → "🍕  ya".
- performance: the recents list (at most 30) is handed over with the lookup; matching stays off the main thread (suggestions/R6).
- testing: levels → unit, plus E2E for the replacement; error cases → AC20, AC21.

## Plan
1. `EmojiMatcher`: each key keeps all its hits in rank order; `match` takes the recents and returns the first of them that matches, else the best hit.
2. `SuggestionEngine.lookup` and `emojiFor`: take the recents snapshot; `LinoInputMethodService` passes `recents.items`.
3. `LinoInputMethodService.pickEmoji`: replace the composing word; after a space, check the text before the cursor and delete the word and its space in the same batch edit; drop the word waiting to be learned.
4. `docs/design-system.md`, Emoji slot: tapping replaces the word.
- Tests: `SuggestionStripTest` "tap inserts the emoji after the word" is replaced by AC6's; the rest in the files above.
- Risks: `pickEmoji` learns the pending word first today, so the drop must come before it; keeping every hit makes the index bigger (about 1,900 emoji per language).

## Result
- AC17 names 🐱 instead of 😺: in the bundled data "gato" is a keyword of 🐱, not of 😺; what it checks is the same
- Check: `.setout/run-check.sh` → pass
- Verify: `tools/e2e.sh` → OK (45 tests), with `stripEmojiReplacesTheWord`
- Manual: suggestions/R8 AC23 → before: "pizza 🍕 "; after: "🍕 ", strip blank, keyboard unchanged
- Reviews: ui PASS · performance PASS · testing PASS (broke AC15 and AC20, both caught)
