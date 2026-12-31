# 088 Autocorrect favours neighbour keys · autocorrect · S

Goal: Autocorrect treats a letter next to the intended one as a likelier slip than a far one: it picks the better word, and holds back when the letter is far and the word not common.
Depends on: 087 (autocorrect/R2 as it leaves it), autocorrect/R2, R3, R4 (012, 062, 070), suggestions/R12 (044)
Out of scope: any stored data about how the user types; new dictionary data; what the strip offers and its order (suggestions/R12); accents (087); the uses a word near a common one needs to be learned (learning/R2); glide typing; version bump and release.
Verify: local (needs: KVM emulator)

Today autocorrect chooses by number of edits and then by frequency. The strip already gives 20 points to a letter changed for a neighbour, so for "casq" it puts "casa" first while autocorrect finds the choice unclear and does nothing.

[NEEDS CLARIFICATION: how far does it go? (a) recommended: only which keys are neighbours; S, no new data anywhere · (b) also where each tap fell between the keys: it could tell apart two neighbours of the same key, but the position of every tap would travel with the current word through deletes, cursor moves and panels (M or L, and it overlaps 085). In memory only, never stored or logged; still, tap positions reveal what is typed, so the security lens would need them never collected in password fields, dropped with the word, and added to the threat model. It can come later as its own change on top of (a)]

## Measured

Simulated on the bundled dictionaries, 1,000 typos of each kind per language, common words more often; right / wrong word applied, in %:

| Typo | es today | es 088 | en today | en 088 |
|---|---|---|---|---|
| Neighbour letter | 85 / 6 | 92 / 2 | 85 / 5 | 92 / 3 |
| Far letter | 85 / 6 | 68 / 6 | 83 / 7 | 70 / 8 |
| Letters swapped | 90 / 4 | 89 / 4 | 85 / 7 | 85 / 8 |
| Letter missing | 68 / 15 | 67 / 16 | 68 / 16 | 66 / 17 |
| Letter extra | 96 / 2 | 95 / 2 | 95 / 2 | 94 / 2 |

A correct word the dictionary lacks, 400 per language, is changed less often: es 38 → 28 %, en 31 → 28 %. The losses are the cost: far slips on less common words stay as typed, with the correction still in the strip, and a few other typos change when a neighbour word comes close.

## Requirements

ADDED autocorrect/R6 Neighbour keys: among the words with the fewest edits, autocorrect chooses by frequency plus 20 for each letter changed for one on a neighbour key, the same points and the same neighbours as the strip (suggestions/R12).
- The chosen word must lead the next one by 10, points included. The minimum frequency is checked without them: 80 for one edit and 120 for two, except one letter changed for a far one, which needs 100. [NEEDS CLARIFICATION: should a far letter need a more common word? (a) recommended: yes, 100: names and words the dictionary lacks are changed less often (es 38 → 28 %), but fewer real far slips are corrected (es 85 → 68 %) · (b) no, 80 as today: far slips keep being corrected, and those unknown words keep being changed about as often; neighbours only decide between candidates]
- Fewer edits always come first: points never put a word with two edits before one with one.
- Points only for a changed letter. A missing or extra letter and two swapped ones get none, and keep their minimum. With two edits, only when both words have the same length: each changed letter counts on its own.
- Neighbours come from the layout data of the active language's letters page, so a new language needs no code. The number row, side margins and one-handed mode change nothing: distances are in key widths.
- Accents and "ñ": letters are compared without accents, as in the strip. An accent typed or missing is not an edit. The neighbours of "ñ" and "n" are those of both keys, so in es "l" and "p" are neighbours of "n"; in en, without that key, they aren't.
- Without a letters layout to ask, no letter is near or far and everything stays as before.
- What isn't corrected at all doesn't change: known words, learned words, fragments, flagged words, undone words, and fields without autocorrect (autocorrect/R2–R4).
- AC1 Real assets, each typo with its language's layout; the first group fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "neighbour keys decide the correction"

| | es | en |
|---|---|---|
| Now corrected | casq → casa, amte → ante, haxer → hacer, nuevp → nuevo, problems → problema | housr → house, dayw → days, sqme → same, bis → his |
| Same as before | holq → hola, vienrs → vienes, dimr → dime, trabajp → trabajo, luegp → luego, ahpra → ahora, niñp → niño, mañsna → mañana, españpl → español, cancoin → canción, amarilo → amarillo | teh → the, gonns → gonna, tge → the, wprk → work, frirnd → friend, tomorow → tomorrow, werld → world |
| Now left as typed | aitana, hulk, asustjda, agrarnos | fwaw, nabls, friiz, sisky |

- AC2 Fixture, two words one edit away: equal frequency and one a neighbour → it is applied; neighbour 10 less frequent → applied; 11 less, and up to 29 less → neither; 30 less → the far one, if it is at 100 or more · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "neighbour points and lead"
- AC3 Fixture: a far letter with the word at 99 and 100 → left, corrected; a neighbour at 79 and 80 → left, corrected; a missing, an extra and a swapped letter at 80 → corrected; two edits at 119 and 120 → left, corrected · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "minimum by kind of typo"
- AC4 Fixture: a word one edit away and another two neighbour letters away, more frequent → the first; two words two edits away, of equal frequency, one with a neighbour letter and one with none → the first · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "fewer edits first"
- AC5 A fixture layout with other neighbours → the choice follows it; "l" for "n" → a neighbour with the es layout, far with the en one · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "neighbours come from the layout"
- AC6 Through the service, es: "casq" + space → "casa "; the same in one-handed mode; delete → "casq ", not corrected again; after switching to en, the en neighbours are used · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "neighbour corrections in the keyboard"
- AC7 Strip and autocorrect agree: 2,000 seeded one-letter changes per language on the real assets, learning off → when autocorrect applies a word, it is the first correction of the strip or one of its completions; a word it holds back for being far is still offered as suggestions/R12 says · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "strip and autocorrect agree"
- AC8 Seeded typos, 2,000 of each kind per language, 088 against the rules before it → neighbour letters: at least 5 points more right and no more wrong; swapped, missing and extra: at most 3 points fewer right · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "neighbour keys help more than they cost"
- AC9 Every other case of `AutocorrectTest`, `SuggestedCorrectionsTest` and `BundledWordsTest` passes with its expected results unchanged; those with real assets also with the layout's neighbours. The seeded check of autocorrect/R2 AC10 keeps its 99 %, and its "all of them" starts at 149 with neighbours (119 plus the points and the lead) · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "raised words keep other corrections"
- AC10 500 seeded typos per language, with neighbours and without → the same words visited, one search each, and no more than 5 % more memory allocated in total: letters are compared in place, with no text made per word · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "neighbours cost no second search"
- AC11 The lookup with autocorrect on runs off the main thread, and a replaced one delivers nothing · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "corrections never delay typing"

MODIFIED autocorrect/R2: "the best candidate" becomes "the best candidate (autocorrect/R6)", and "above the confidence threshold" becomes "above the minimum of autocorrect/R6". The rest unchanged.

## Lenses
security ✗ with option (a): no new data, input, storage or log; (b) triggers it · ui ✗ nothing looks different, only which word is applied; marks and announcements as in autocorrect/R2 and R5 · data ✗ · performance ✓ runs in the lookup of every key · ops ✗ · testing ✓

## Assumptions
- 20 points → the strip's, one shared value; 30 gained 2 points on neighbour letters and lost 1–2 on missing ones.
- 100 for a far letter → 110 and 120 lost 8–20 more points of real far slips to leave fewer unknown words changed.
- performance: lookup under 10 ms (p95) on the phone → perf/R4 AC6, in 016, which comes after; if 016 is done first, its lookup measure is repeated here.
- performance: data volume → the bundled dictionaries, 150,000–160,000 words.
- testing: the numbers above come from a quick simulation of the algorithm, not from the app: AC8 is the measure that counts. If the app doesn't reach it, the change goes back to the owner.

## Plan (the main session, at the start of Build)

## Result
