# 062 Everyday words · suggestions, autocorrect, glide · S

Goal: Everyday chat words that the AOSP lists rank as rare ("hola") or lack ("dime", "jaja") get the frequency of a common word, so the strip, autocorrect and glide find them.
Depends on: suggestions/R2, R4 (010, 039), R12 (044), autocorrect/R2 (012), learning/R2 (013), glide/R1 (060). Build order: before 061 finishes
Out of scope: pairs that differ only in accents or case (si/sí, estas/estás, papa/papá, ok/OK); lowering a frequency; removing words; changing any threshold, cost or ranking rule; editing the vendored lists; new data sources or dependencies; a list the user can edit; settings or screens; version bump and release.
Verify: local (needs: KVM emulator)

Spec gap of 010: its frequencies come from old web text. Owner decision, session 2026-12-24: raise these words in a change of their own, before 061.

## Word lists
One fixed level, **119** (0–255), for every listed word. Why 119:
- "hol" offers "hola" first: it ties with "holandés" (119) and goes before it alphabetically.
- It is under autocorrect's minimum for two edits (120), so a raised word is only ever applied one edit away.
- A word of 129 or more keeps every autocorrection it gets today, since a raised word can't come within the lead of 10. "hoja" (124) stays above "hola".

What goes in:
- Everyday words of chat between people, under 119 in the source or missing from it, spelled as people write them. Informal words count (porfa, gonna).
- The everyday words one letter away from a listed one go in too (tengo with vengo, llevas with llegas), so neither displaces the other.
- Not: names, brands, places, contractions or anything that isn't only letters, flagged words, misspellings, and words whose accent or case twin is also everyday (papá/papa, llego/llegó, espero/esperó, ok/OK in English).
- At most 200 words per language.

**es, raise (124):** hola, adiós, vale, venga, perdona, perdón, guay, genial, oye, oiga, mamá, tía, cariño, guapa, guapo, guapos, guapas, peque, abuela, beso, besos, abrazo, abrazos, felicidades, cumpleaños, puedes, quieres, tienes, vienes, llegas, llevas, haces, dices, sabes, vas, crees, piensas, necesitas, comes, cenas, duermes, trabajas, sales, vuelves, quedas, llamas, miras, gustas, entiendes, recuerdas, acuerdas, conoces, ves, pones, traes, dejas, eres, puedo, quiero, tengo, vengo, hago, digo, voy, estoy, salgo, vuelvo, pienso, entiendo, duermo, veo, pongo, traigo, siento, queremos, venimos, vamos, quedamos, hablamos, vemos, comemos, cenamos, salimos, tomamos, dame, dímelo, dámelo, llámame, mándame, haz, pon, contigo, conmigo, enseguida, ayer, cena, cenar, desayuno, desayunar, merienda, siesta, cansado, cansada, enfadado, enfadada, enfermo, enferma, aburrido, aburrida, contento, contenta, encanta, tranquila, tranquilo, listo, deberes, cervezas, cerveza, pizza, bocadillo, deberías, podrías, carro, platicar

**es, add (23):** porfa, jaja, jajaja, jeje, jejeje, ok, okey, finde, wasap, selfie, chao, dime, dile, avísame, espérame, déjame, cuéntame, escríbeme, ayúdame, perdóname, cole, ahorita, chido

**en, raise (58):** hi, thank, haha, yep, yup, nope, goodbye, mom, dad, mum, mommy, daddy, grandma, grandpa, awesome, cool, cute, miss, honey, babe, sweetie, guys, hungry, tired, sleepy, pics, congrats, congratulations, pls, yay, wow, oops, hug, hugs, kiss, kisses, excited, lovely, gorgeous, delicious, tasty, yummy, breakfast, snack, groceries, laundry, homework, babysitter, dentist, pizza, beers, texted, texting, glad, worry, worries, happens, anytime

**en, add (12):** lol, hahaha, gonna, wanna, gotta, gimme, kinda, selfie, omg, idk, thx, tbh

"gonna", "wanna", "gotta", "gimme" and "kinda" are in the source marked as non-words, which the builder drops: they count as missing.

## Requirements

MODIFIED suggestions/R2 Build pipeline: adds "A second reviewed list per language, `app/dictionary-sources/raise-<language>.txt`, gives everyday words the frequency 119 when the asset is built, after the unblock list and before the budget. One word per line, exact spelling, `#` comments; `+word` adds a word the source lacks or drops as a non-word, unflagged. It never lowers a frequency. The build's tests fail, naming the word, on an entry that is repeated, isn't only letters or is flagged; on a plain entry the source lacks or already has at 119 or more; and on a `+` entry the source has. Added words count towards the 2 MB, so the rarest words may drop out. A third list, `app/dictionary-sources/flag-<language>.txt`, in the format of the unblock list, sets the offensive flag of words the source leaves unflagged; an entry the source lacks or already flags fails the tests. Offensive words are written only in the lists, never in specs, tests, commits or PRs." Rest and AC1–AC4 unchanged; AC6 no longer names the vulgar words it checks (AC14 checks them all).
- AC5 (modified) Bundled es and en assets → match the pinned sources plus the unblock, flag and raise lists, and their flagged words are exactly the source's minus the unblock list plus the flag list, except those the budget leaves out · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "bundled assets match pinned sources"
- AC7 Fixture with a raised word, an added one, a comment and a blank line → those two at 119 and unflagged; every other word, frequency and flag unchanged; same input, same bytes · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "raise list sets the frequency"
- AC8 Fixture lists with a plain entry the source lacks, one at exactly 119, one above it, a `+` entry the source has, a repeated entry, a flagged one and "abc1" → each rejected, naming the word; a `+` entry the source marks as a non-word → added · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "stale raise entry is rejected"
- AC9 Fixture at its budget plus an added word → within the budget; only the least frequent words drop out · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "added words respect the budget"
- AC10 Real lists → at most 200 words each; every listed word in its asset at 119 · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "raise lists are applied"
- AC11 Real assets → "hol" offers "hola" first and "Hol" offers "Hola"; "jaj" offers "jaja"; en "gon" offers "gonna"; "hoja" typed with autocorrect off and on → "hola" not offered; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "chat words are suggested"
- AC12 Learned "jaja" with 3 uses and "jaja" in the dictionary → offered once by the strip and by glide; one more use → its count stays · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "a learned word the dictionary gains"
- AC13 Fixture flag list with an ordinary word → only its flag changes; a word the source lacks and one it already flags → each rejected, naming the word · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "flag list sets the flag"
- AC14 Real es and en assets, suggestions/R10 off → every word flagged by the source or the flag list, minus the unblock list, stays flagged, and none is offered when typed whole · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "offensive words stay hidden"

MODIFIED autocorrect/R2: text unchanged; AC1–AC7 unchanged. New ACs, on the real assets with autocorrect on:
- AC8 es "holq" → "hola", "vienrs" → "vienes", "dimr" → "dime"; en "gonns" → "gonna"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "chat words are corrections"
- AC9 Known words → never become a raised one: "hoja", "hora", "mama", "papa", "llego" and "tenias" + space unchanged; and every word that differs only in accents or case from a listed one gets the same correction as with the asset built without the raise list · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "raised words never replace known words"
- AC10 2,000 seeded one-edit typos per language of unlisted words of frequency 80 or more, that the asset built without the raise list corrects to their word → the same correction in ≥ 99 %, and in all of them when the word is at 129 or more · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "raised words keep other corrections"

MODIFIED glide/R1 Recognition: text and AC1–AC6 unchanged, their targets included, on the new assets. New AC:
- AC7 Perfect paths on the real assets: es "hola" → "hola" first, "hoja" → "hoja" first; every listed word, es and en → among the 3 results in ≥ 95 %; the "hola" case fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "chat words are found"

## Lenses
security ✗ no input, data or permission; the lists are reviewed files in the repo · ui ✗ no screen or component changes, only which words the strip offers · data ✗ the asset format and the learned words stay as they are · performance ✗ same lookups, assets within the same budget · ops ✗ · testing ✓

## Assumptions
- One fixed level instead of one per word → simpler to review, and no word needs its own number. The level is a constant of the builder, not of the lists.
- Two marks (plain and `+`) → a source update that gains or loses a word can't leave the list stale.
- Lists hand-written for this project; no third-party frequency data, so no new license or notice.
- Measured with a script that follows today's rules, on these lists (Build confirms it with the ACs): about 31,000 sampled one-edit typos per language of unlisted words that autocorrect gets right today; es loses 14 (left as typed) and changes 3 to a raised word, en 2 and 4; none for words at 129 or more.
- "mamá" is listed although "mama" exists: they tie today (103) and the second is rare in chat. "papá" isn't: "papa" (129) would still go first.
- A typo as close to two listed words is left as typed, as today for two common words: "xengo" gave "tengo" and now gives nothing, since "vengo" is as likely.
- A known word at 79 or less may now show a raised one among the suggested corrections, by suggestions/R12's rule of 40 more. The strip only offers it.
- Listed words count as common for learning/R2: a learned word one edit from "hola" (78 before) now needs 5 uses instead of 3.
- Learned words the dictionary now has stay in the user's list; nothing is migrated.
- Size: es is already at its 2 MB, so its 23 added words push out 15 of the rarest (frequency 27, e.g. "fanfarroneo"), none flagged; en has room.
- 061: glide/R4 AC6 (glide "hola" and "mundo") stays as approved thanks to this change. 061 is on `main` only as a spec; its branch merges `main` once this is done.
- testing: levels → unit, on fixtures and the real assets; the asset without the raise list is built in the test from the pinned source. Error cases → AC8. Verify → `tools/e2e.sh` (typing is a critical flow) and "hol" typed on the emulator.

## Plan
1. `app/dictionary-sources/raise-es.txt`, `raise-en.txt`: the lists above, one word per line; `README.md` explains them.
2. Test `DictionaryBuilder`: `RAISED_FREQUENCY`, `parseRaise` and `raise`, which rejects stale entries; `DictionarySources` (new) builds an asset from the pinned sources with or without the raise list.
3. Regenerate `es.dict` and `en.dict`. No app code changes.
- Tests: suggestions AC5, AC7–AC10 in `DictionaryBuilderTest`; suggestions AC11 and autocorrect AC8–AC10 in `BundledWordsTest`; AC12 in `LearningPolicyTest`; glide AC7 in `GlideRecognizerTest`.
- Risks: other tests or E2E that rely on today's frequencies; time of the 2,000-typo test.

## Result
- Approved: in session, 2026-12-25
- Spec recheck: 2026-12-25 · still right
- Check: `.setout/run-check.sh` → pass
- Tests: before regenerating the assets, "chat words are suggested", "are corrections" and "are found" failed. Typos that lose their correction: es 0 of 2,000, en 1; glide finds all 147 es and 70 en words among the three.
- Note: a learned word the dictionary gains counts as near itself, so at 3 or 4 uses only the dictionary offers it; from 5 both do, shown once.
- Verify: `tools/e2e.sh` → pass (30 tests, 45 skipped by their own conditions, API 36; two of them temporary: "hol" offers "hola" and a tap writes it; "holq" + space writes "hola" with autocorrect on)
- Reviews: testing PASS (broke suggestions AC7 and AC8 in `DictionaryBuilder.raise`; both caught by their tests)
- Owner decision: Latin American words in the es list: "carro", "platicar", "ahorita" and "chido" in, two words out ("celular" is already frequent, 125) · in session, 2026-12-25
- Sources checked for a Latin American list, none usable: ACTIV-ES (film dialogue, GPL-2.0); AOSP has a single es list; HeliBoard's es list (from Leipzig, CC BY 4.0) has "hola" at 78 too and lacks "jaja" and "chido"; Leipzig's Mexican web corpus couldn't be opened to measure it.
- After that decision: assets regenerated, dictionary, glide and learning tests and the check repeated. The E2E wasn't: only list data changed, and the tests read the same assets.
- Owner decision: 12 forms of two vulgar words the source leaves unflagged get the offensive flag in this change, through `flag-es.txt`, and offensive words stay out of specs, tests, commits and PRs; existing mentions in docs and tests removed · in session, 2026-12-25
- Reviews (after the owner decisions): testing PASS (broke AC13 in `DictionaryBuilder.flag` and AC14 in the es asset; both caught by their tests)
