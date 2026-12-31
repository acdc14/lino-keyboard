# 087 Autocorrect and learning polish · autocorrect, learning, suggestions · M

Goal: Autocorrect stops changing a verb form that was right, a learned word doesn't keep a capital that only its position gave it, a typed "ñ" counts as one, and the learned words list is really A–Z.
Depends on: autocorrect/R2, R3 (012), learning/R2, R5, R6, R8 (013, 026, 043), suggestions/R4, R5 (010, 011)
Out of scope: neighbour keys in autocorrect (088); new correction signals or data; the correction thresholds for unknown words; typed accents other than "ñ" when ranking; glide typing's own ranking; version bump and release.
Verify: local (needs: KVM emulator)

From the 2026-12 audit, checked again in the code:

| Point | Today |
|---|---|
| "utilizo" | Known word (frequency 85), but "utilizó" (129) is 40 or more ahead, so space applies it. The same happens to some 370 Spanish words that differ only in the accent of the last letter ("realizo", "firmo", "aseguro"): nearly all are correct first-person verbs |
| Capitals | The first use is stored as typed and fixes the form for good: "Zorblat" at the start of a sentence is then offered with its capital in the middle of one |
| "ñ" | A typed "ñ" is compared as "n": "mañ" offers "manera", "mando" and "mano", not "mañana"; "señ" offers "sentido" first |
| A–Z | The order ignores case only for a–z: "Álvaro", "ñandú" and "época" come after "zorblat", in the list and in the export |

## Requirements

MODIFIED autocorrect/R2: a missing accent is still corrected when the typed form is unknown or at least 40 less frequent, except when the typed form is a known, unflagged word and the only difference is the accent of the last letter: then it is applied only from 80 more. Below that the strip offers the accented form in the center slot, with no mark, and the text stays as typed. The rest unchanged. [NEEDS CLARIFICATION: when is an accent offered instead of applied? (a) recommended: only on the last letter, as above; "numero", "titulo", "mas" and "jose" are still corrected, and "salio" or "sera" are only offered · (b) whenever the typed form is a fairly common known word (80 or more): simpler, but "numero", "titulo", "musica", "ultimo" and "mas" stop being corrected, and "aseguro" (74) still is]
- AC14 Real es asset, autocorrect on: "utilizo", "realizo", "firmo", "aseguro" + space → unchanged; before the space, "utilizó" and the others in the center slot, not marked; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "a last accent is offered not applied"
- AC15 Real es asset: "numero" → "número", "titulo" → "título", "mas" → "más", "anos" → "años", "cancion" → "canción", "jose" → "José" · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "other missing accents are still corrected"
- AC16 Fixture pairs that differ in the last accent, 79 and 80 apart → offered, applied; a flagged typed form → as before; "Utilizo" and "UTILIZO" → "Utilizó" and "UTILIZÓ" offered · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "last accent margin"
- AC17 Fixture, longer words more frequent than the accented form → it still takes the center slot; tap it → "utilizó " · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "an offered accent takes the center"
- AC18 "utilizo" + space, then delete → only the space goes, as after any uncorrected word; "numero" + space, delete → "numero ", not corrected again · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "nothing to undo after an offered accent"

ADDED learning/R9 Case of a learned word. The stored form follows how the user writes the word where the case is their choice; uses in any case still count together.
- Not a choice: a first capital alone ("Zorblat") at the start of the text, of a line or of a sentence, whatever the auto-capitalization setting, or put there by it; any capitals in a field that asks for them all; a first capital when what comes before the word can't be known. A new word is then stored in lowercase, and a stored one keeps its form.
- A choice: anything else. Lowercase anywhere, a first capital in the middle of a sentence ("Ramon"), capitals inside ("McZorb"). The word is stored as typed, and a stored one changes to it.
- All capitals (2 letters or more) typed by the user: a new word is stored as typed (it may be an acronym); a stored one keeps its form.
- Adding by hand (learning/R6) follows the same rules; its undo brings back the earlier form too.
- Changing the form is one transaction: count kept plus the new use, one row per word and language whatever its case. Rows that differ only in case join into one with their uses added.
- Words saved before this change stay as they are until their next use that shows a choice: which of their capitals were wanted can't be told.

[NEEDS CLARIFICATION: does a later lowercase use take a capital away? (a) recommended: yes, the last choice wins; it also repairs words already saved with a wrong capital, but a name typed whole in lowercase loses its capital until typed with it again · (b) no, a capital typed mid-sentence stays; names are safe, but wrong capitals already saved stay until the word is deleted]
- AC1 Automatic, "Zorblat" three times, each at the start of a sentence → stored "zorblat", count 3; "zorb" offers "zorblat", "Zorb" offers "Zorblat"; the same with auto-capitalization off; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedCaseTest.kt "a sentence start teaches no capital"
- AC2 "Zorblat" at a sentence start, then "Zorblat" mid-sentence → "Zorblat", count 2; at a sentence start again → still "Zorblat", count 3 · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedCaseTest.kt "a capital inside a sentence is a name"
- AC3 "Zorblat" stored with 4 uses before this change, "zorblat" typed → "zorblat", count 5, one row, suggested at once in lowercase · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedCaseTest.kt "a lowercase use lowers the form"
- AC4 "ZRB" new → "ZRB"; "ZORBLAT" with "zorblat" stored → "zorblat", one more use; new "ZORBLAT" and then "zorblat" → "zorblat"; "McZorb" at a sentence start → "McZorb" · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedCaseTest.kt "all capitals and inner capitals"
- AC5 Sentence start after ". ", "? ", "¿", a new line and an opening quote → no choice; after ", " and mid-line → a choice; a field that capitalizes every word, every letter, or gives no text before the word → no choice · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedCaseTest.kt "where a capital is no choice"
- AC6 Word begun at a sentence start and finished after opening and closing the emoji panel, or picked up in a field opened with it → same result as typed in one go · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedCaseTest.kt "a word picked up keeps its place"
- AC7 Room: form changed → one row, uses added; "Zorblat" 2 and "zorblat" 3 already stored → one row with 6 after a use; a failure halfway → rows as before · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedWordsDaoTest.kt "a new form replaces the old one whole"
- AC8 "Zorblat" stored with 1 use, "zorblat" added by hand mid-sentence → "zorblat", 3 uses; undo → "Zorblat", 1 use · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "undoing an add restores the form"
- AC9 Word deleted in the list, then typed in any case → not stored (learning/R8) · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "deletion covers case forms in its language"

MODIFIED learning/R2 AC1: "Commit "Lino"" becomes "Commit "Lino" in the middle of a sentence". The rest unchanged.
- AC1 Commit "Lino" mid-sentence twice → count 2, "Li" doesn't suggest it; third time → count 3, "Li" suggests "Lino" · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "learned word joins suggestions"

MODIFIED suggestions/R4: prefixes still match without case or accents, but words that have "ñ" wherever the user typed "ñ" go before the others, each group by frequency; learned words too. A typed "n" ranks as before, so "espan" still offers "español" first.
- AC4 Real es asset: "mañ" → "mañana" first and no "manera"; "señ" → "señal", "señor", "señales"; "añ" → "años", "año", "añade"; "Mañ" → "Mañana"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "a typed enye comes first"
- AC5 "espan", "manan" and "nin" → same candidates as before; "ñ" typed where no word has it → the words with "n", as before · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "a plain n still finds enye"
- AC6 Learned "zoñar" (3 uses) and "zonar" (9 uses): "zoñ" → "zoñar" first; "zon" → "zonar" first · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "typed enye ranks learned words"

MODIFIED learning/R5: "list sorted A–Z" becomes "list sorted A–Z without regard to case or accents, "ñ" right after "n", the same in every app language". The export follows the same order. The rest unchanged.
- AC13 "zorblat", "Álvaro", "alba", "ñandú", "nzorb", "ola", "época", "Eva" → "alba", "Álvaro", "época", "Eva", "nzorb", "ñandú", "ola", "zorblat", in the list and in the export; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedWordsDaoTest.kt "order ignores accents and places enye"
- AC14 120 words with accents, "ñ", case variants and one word in two languages → three pages, no repeats or skips, also after deleting a row between pages · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearnedWordsDaoTest.kt "pages without repeat or skip"

## Security
- No new personal data: the same word, count and date. Where the word stood is used in memory to choose its case, then dropped; never stored or logged.
- Fields that don't teach words (learning/R3) stay as they are: no text is read for this there.
- Export: same content, other order.

## Lenses
security ✓ learned words are personal data · ui ✓ no new screen or look: what the strip marks, and the list's order · data ✓ rows change form, no word or use is lost · performance ✓ lookups stay in the background; the list stays paged · ops ✗ · testing ✓

## Assumptions
- data: migration → none that rewrites words (learning/R9). If the order needs a stored key, the migration only adds it, and a test like learning/R4 AC4 shows that every word, count and date stays.
- data: list → 50 per page, as today.
- ui: captures → list with accented words, and the strip on "utilizo", at 360 dp, light and dark, es and en, in `.evidence/087/`.
- ui: "80 more" for the last accent → keeps "José", the one very common case ("podo" → "podó" is the other).
- English changes little: its few last-accent pairs ("canape", "cloisonne") are offered too.
- A sentence start is what the platform's sentence capitalization takes as one.
- "ñ" in any keyboard language, since it can also be typed with a long press.
- testing: tests of the old behavior → those that commit a capital at the start of the text or count on lowercase keeping it change with learning/R9; no other does.
- 016 → not needed first; built before it, its measures cover this. 085 → moves the word waiting to be learned to a class: it takes along what this change adds to it.

## Plan (the main session, at the start of Build)

## Result
