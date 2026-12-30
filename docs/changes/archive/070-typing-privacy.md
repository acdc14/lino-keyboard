# 070 Typing privacy · field-layouts, autocorrect, learning · M

Goal: Terminals and other fields without an input type get no suggestions, corrections or learning, and a fragment of a code, a tag, an address or a hyphenated word is never corrected or learned as if it were a word.
Depends on: field-layouts/R1 (007), autocorrect/R2 (012), learning/R2, R6 (013, 026), 064, 067, 068
Out of scope: unknown input classes other than `TYPE_NULL`, which stay text; words after a period ("example.teh"), since a missing space after a sentence looks the same; suggestions for hyphenated words as a whole; words already learned; version bump and release.
Verify: local (needs: KVM emulator, for a terminal field and the captures)

Spec gap (007): `TYPE_NULL` was never told apart from "unknown → text". Escaped bug (012, 013): autocorrect/R2 and learning/R2 ask for words of letters only, and `docs/security.md` says that words with digits are never learned.

| Case on `dc77ddc` | Result | How it is known |
|---|---|---|
| autocorrect on, "5" in the field, "teh" + space | "5the " | reproduced as a JVM test |
| the same after `@ # _ / -` | the letters count as a word: corrected, or learned on Automatic | read in the code |
| `TYPE_NULL` field | text policy: suggestions and learning | read in the code; `FieldPolicyTest` asserts it |

Cause: a digit or a symbol ends the current word, and the letters after it start another, with nothing remembering what came right before.

## Requirements

MODIFIED field-layouts/R1 Field policy: adds "`TYPE_NULL` (a field without an input type, as in terminals) → text layout with suggestions, learning and double-space period off; emoji key and key popup as in text." "Unknown or malformed values → text with defaults" stays for the rest.
- AC1 unchanged, with a row for `TYPE_NULL`.
- AC2 (modified) Unknown class bits other than `TYPE_NULL` → text policy · test: app/src/test/kotlin/io/github/acdc14/lino/field/FieldPolicyTest.kt "unknown input type is text"
- AC3 `TYPE_NULL`, autocorrect, learning on Automatic, glide and double-space period on: type "teh" and two spaces → each letter committed as typed, no composing text, "teh" and two spaces in the field, nothing stored, no strip, a stroke writes no word; use an emoji → recents unchanged; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/field/FieldPolicyTest.kt "a field without a type is typed plain"
- AC4 Captures at 360 dp, light and dark: a terminal-like field in the test host → letters without the strip · manual: `.evidence/070/`

MODIFIED autocorrect/R2: "the word has only letters" becomes "the word has only letters and isn't a fragment: right before it there is no digit, none of `@ # _ / \ -` and no other letters (as when the end of a word is selected and typed over)". The strip marks no pending correction for a fragment. Rest unchanged.
- AC1 to AC10 unchanged.
- AC11 en, "teh" + space right after each of "5", "@", "#", "_", "/", "\" and "-" → unchanged and no pending mark; after a space, "(", a quote or an emoji → "the "; the digit and symbol cases fail on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "a fragment is never corrected"
- AC12 The same with the characters before it already in the field when it opens, and with a panel opened in the middle of the fragment → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "a fragment picked up is never corrected"
- AC13 en, "5ab", "#ab" or "ab" with "cd" after it selected, then "teh" + space over the selection → the letters before it and "teh ", uncorrected · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "letters over a selected end are a fragment"

MODIFIED learning/R2: adds "A fragment (autocorrect/R2) is never learned, so neither half of a hyphenated word is, when a hyphen comes right before or right after it." The word rules stay: an inner hyphen is still valid in a stored word, though typing never builds one.
- AC1 to AC4 unchanged.
- AC5 Automatic: "zorblat" three times after each of those characters, and "zorblat-krimt" + space three times → nothing stored; "zorblat" + space → stored; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "a fragment is never learned"

MODIFIED learning/R6: a fragment isn't addable: no add icon, and a long-press on the left slot adds nothing. Rest unchanged.
- AC9 "#zorblat" and "5zorblat" → no add icon, long-press stores nothing; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "a fragment can't be added"

## Security
- Terminals show commands and sometimes secrets: nothing typed there is looked up, kept as composing text or learned.
- Codes, tags, user names and paths no longer reach the learned words in pieces.
- `docs/security.md`, Controls: add `TYPE_NULL` to the fields without learning, and "nor fragments after a digit or a symbol" to the words never learned.

## Lenses
security ✓ what is learned, and terminals · ui ✓ no strip in terminals · data ✗ same store; nothing is deleted · performance ✗ one character read when a word starts or ends · ops ✗ · testing ✓

## Assumptions
- Owner decision (2026-12-28): `TYPE_NULL` gets no suggestions and no learning; other unknown classes stay as they are. A row for `decisions.md` goes with this change.
- `TYPE_NULL`: double-space period → off, two spaces are meant there. Auto caps → already off (no caps flag). Emoji key and popup → kept, harmless. Autocorrect and glide → off with suggestions. Recents → not updated, as wherever learning is off.
- `TYPE_NULL` and clipboard history → unchanged: copies made there are kept when the setting is on. Alternative: skip them, but copying from a terminal is a main use of the history.
- Owner, suggestions for a fragment → the strip still offers them: a pick is the user's choice ("#mad" → "#madrid"). Alternative: an empty strip.
- Owner, the hyphen counts → the second half of "well-knwon" isn't corrected by itself any more, only offered. Alternative: leave the hyphen out for autocorrect and keep it for learning only.
- Fragments learned before this change → stay until the user deletes them: they can't be told from real words.
- ui: copy, components → none new; the keyboard without strip is the one of a no-suggestions field.
- testing: levels → JVM unit tests and Robolectric. Failure cases → AC11, AC12.
- testing: Verify scenario → a `TYPE_NULL` field in the test host on the emulator, typing and Enter; "5teh ", "#teh " in a text field. `tools/e2e.sh` (layouts per field type are a critical flow).

## Plan
- `field/FieldPolicy`: `TYPE_NULL` gets its own policy; every other unknown class keeps the text one.
- `suggest/Words.startsFragment`: the characters that make the letters after them a fragment, pure. `ime/CurrentWord.fragment`: read when a word starts, is taken from the field or is written by a glide, and kept while it grows; the same letters taken at another place count as a new word.
- `LinoInputMethodService`: `corrects`, `learnLater` and `canAdd` leave fragments out; a pick of the typed word also looks at what comes right after it.
- Tests: `FieldPolicyTest`, `AutocorrectTest`, `LearningPolicyTest`, `SuggestionStripTest`; E2E: a field without a type in the test host (`--ez untyped true`), `FieldLayoutsE2ETest` and captures.
- Docs: `security.md` Controls, a `decisions.md` row.
- Risks: a real word wrongly taken for a fragment (AC11's other half covers it); a word whose fragment state goes stale after a cursor jump (AC12's test covers it).

## Result
- Spec recheck: 2026-12-30, still right against `field-layouts`, `autocorrect`, `learning` and `suggestions` with 068 in; nothing approved changes
- Approved: in session, 2026-12-28
- Verify: 2026-12-30, emulator API 36 · a field without an input type, as in a terminal: no strip, "teh " stays as typed, Enter runs the field's action; with autocorrect on, "teh " → "the ", "5teh " and "#teh " stay, and the strip still offers words for them; `SuggestionsE2ETest` passes; no crashes. After the fixes made in Review: unit tests, new captures and `FieldLayoutsE2ETest`, 3 of 3. The rest of `tools/e2e.sh` runs in CI (label `e2e`)
- Captures (AC4): 10, light and dark at 360 dp, in `.evidence/070/captures/`, ready to review (the red line under a word and the "0" are the test host's, not the keyboard's):
  - `terminal-open`, `terminal-typed`: a field without an input type, empty and with "teh " → the letters alone, no strip
  - `word`: "teh" in a text field → strip with "the" marked as the pending correction
  - `tag`, `digit`: "#teh" and "5teh" → the strip offers words, none marked
- Security review: 2026-12-30, the diff read by hand following the checklist of `/security-review` (the skill only sees the diff of its own folder): no findings in it, though the reviewer below found two. The change only removes what is read, corrected and stored; the extra reads are a character or two next to the word, in memory, where suggestions are allowed
- Review ui: 2026-12-30, CONCERNS: no defect found; the captures needed describing here (done)
- Review security: 2026-12-30, FAIL, both fixed, each with a test · the first half of a hyphenated word could be added by hand with the cursor before the hyphen; letters typed over the selected end of a code or a tag ("5ab[cd]") counted as a new word. Letters that start a word right after other letters are a fragment now. Kept, as approved: an app that gives no text ends up as before this change, and after the word only a hyphen counts
- Review security, second pass: 2026-12-30, CONCERNS, both fixes hold · two quotes in a row hid the digit before a word (fixed: up to 8 characters are read); that only a hyphen counts after the word is now in `docs/security.md`; "right after other letters" goes further than the wording of autocorrect/R2: added by the owner (below)
- Review testing: 2026-12-30, PASS · a digit or joiner no longer starting a fragment (autocorrect AC11) → "a fragment is never corrected" fails; a fragment allowed by hand (learning AC9) → "a fragment can't be added" fails
- Owner decision: autocorrect/R2 also says that letters right after other letters are a fragment, as the code already does (AC13) · session, 2026-12-30
