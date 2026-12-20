# 039 Offensive words · suggestions, autocorrect, settings · S

Goal: Suggest the everyday words the AOSP lists flag as offensive ("perro", "serie", "screw"), and add a setting, off by default, to suggest the words that stay flagged.
Depends on: suggestions/R2, R4 (010), autocorrect/R2 (012), learning/R2 (026), settings/R3, R4 (008). Build order: first of 039–044
Out of scope: suggested corrections (044); word frequencies, including the English words the source lists at 0; editing the vendored lists; hiding or masking flagged words the user types; emoji; a word list the user can edit; version bump and release.
Verify: local (needs: KVM emulator)

Spec gap of 010 (its sources flag far more than offensive words) plus a new setting. Owner decisions, session 2026-12-19: unblock everyday words through a reviewed list applied when the dictionaries are built; sexual words, slurs and insults stay flagged; setting "Suggest offensive words" in Typing, off by default; autocorrect never applies a flagged word by itself.

## Open questions
None. Answered by the owner (session 2026-12-19): only the clear words are unblocked. The doubtful ones stay flagged, since the setting is there for whoever wants them, and no flagged word is ever applied by autocorrect.

## Word lists
From the real assets: es 191 flagged, en 1348. Rule: a word is unblocked when its usual meaning is everyday, or medical without naming genitals, and it isn't a slur or an insult. Sorted by frequency. Every flagged word not listed here stays flagged.

**es, unblock (71):** serie, amarillo, chino, perro, caliente, polvo, escolar, huevo, trío, expuesto, flauta, conejo, bruja, maldición, paja, madura, supremacía, inútil, corridas, maduro, mango, mástil, pasivo, corrida, gallina, corrido, lactancia, clímax, faciales, empalme, melón, carnal, despreciable, gorila, calvo, ostras, rabo, perra, castración, pilón, polvos, esvástica, introducciones, insultado, melones, escatología, esfínter, estrangulamiento, naturista, escote, bestial, afeitado, chupar, lamer, semental, judas, chulo, supremacismo, naturismo, apestoso, castrar, infantilismo, necrófago, nenas, afeitadas, tapaculos, pipí, cuchitril, lactar, sopladura, palote

**en, unblock (169):** kW, seminal, urine, screw, supremacy, virgin, serials, stud, fetus, circumcision, cleavage, morphine, baton, stripping, urinary, screws, uterus, nasty, virginity, feces, menstrual, urea, uterine, mace, swastika, dung, STD, penthouse, placenta, fecal, studs, menstruation, circumcised, supremacist, cocked, fetuses, placental, castration, codeine, virgins, batons, naughty, castrated, uric, urination, mammary, damning, lactation, sphincter, venereal, insertions, urinate, urinating, diazepam, flatulence, hustler, uridine, utero, cocking, faeces, watersports, naturist, Gooch, vasectomy, virginal, estrus, urology, castrato, jerking, preteen, defecate, lactating, supremacists, urinal, urogenital, gonorrhea, naturism, teats, urinals, defecating, faecal, menstruating, playmates, ureter, babes, blowhole, menarche, std, teat, ureters, urinalysis, menses, belladonna, urologist, circumcisions, Dungy, castrati, urinates, infantilism, uremia, silverback, tasers, uremic, castrate, placentals, placentation, preteens, spermaceti, urological, circumcise, defecated, polyuria, flatus, estriol, invagination, defecates, teeny, mammoplasty, seminoma, spermidine, urologic, fetus's, ureteral, ureteric, urobilinogen, urokinase, urologists, uteruses, vasectomies, dysuria, gonorrhoea, placentas, uteri, Fallopian, flatulent, gossypol, mariposa, neurosyphilis, proctitis, coprostanol, virgin's, phalloidin, snowballing, uricosuric, gravidarum, suprapubic, transurethral, anorectal, endocervical, dunghill, skat, cajon, codpieces, Tampax, config, puff, puffs, harem, harems, fez, nib, gynaecology, gynaecologists, oestrogen, syphilis, rectum, coprolite, catsuit, prophylactics

Doubtful, reviewed and kept flagged:
- es (40): homosexual, violación, penetración, desnudo, violaciones, desnuda, violar, lesbiana, violado, bisexual, transexuales, violada, desnudez, impotente, perverso, capullo, fecal, capullos, perversa, nudismo, nudista, gemidos, mariquita, mirón, sexual, sexo, erección, vagina, moro, tonto, maldito, zorra, nalgas, fetiche, travesti, entrepierna, negrito, polla, verga, nalga
- en (61): hardcore, naked, nude, penetration, nudity, suck, Fanny, sucking, booty, transsexual, condoms, screwed, playboy, condom, sucks, fingering, hermaphrodite, scat, transsexuals, nudist, intersex, pee, poop, screwing, poo, nudism, spook, nudists, transsexuality, spooks, intersexual, asexuals, butch, sex, sexual, rape, sexually, sexuality, raped, erection, sexy, butt, dong, damn, cock, damned, topless, Hooker, rapist, hooker, dyke, butts, hoe, prick, fart, hoes, homo, blacks, negro, sperm, genital

"ano" also stays flagged, so a missing tilde in "año" never offers it. So do the short English names and abbreviations at frequency 0 (AI, Ed, MB…): unblocking them would change nothing visible.

## Requirements

MODIFIED suggestions/R2 Build pipeline: adds "A reviewed list per language, `app/dictionary-sources/unblock-<language>.txt` (one word per line, exact spelling, `#` comments), clears the offensive flag of its words when the asset is built; the vendored sources are never edited. A listed word the source doesn't have or doesn't flag fails the build's tests, so a source update can't leave the list stale." Rest unchanged.
- AC1, AC2 unchanged.
- AC3 Fixture list with a flagged word in the unblock list, one not in it and an ordinary word → only the first loses its flag; words, order and frequencies unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "unblock list clears the flag"
- AC4 Fixture unblock list with a word missing from the source, and one the source doesn't flag → each rejected, naming the word · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "stale unblock entry is rejected"
- AC5 Bundled es and en assets → match the pinned sources plus the unblock lists, and their flagged words are exactly the source's minus the list · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "bundled assets match pinned sources"
- AC6 Real es and en assets → "perr" offers "perro" first and "seri" offers "serie" first; "screw" offers "screw" and "screws"; "sexo", "puta" and "fuck" still flagged; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "everyday words are suggested"

MODIFIED suggestions/R4 Ranking: adds "Words flagged as offensive are candidates only with suggestions/R10 on." Rest and ACs unchanged.

ADDED suggestions/R10 Offensive words: setting "Suggest offensive words" in the Typing section, after Autocorrect, off by default, with the hint "They appear in the suggestion bar. Autocorrect never uses them." Off: flagged words are never offered. On: they are candidates like any other word, ranked by frequency (suggestions/R4), from the next show. In both cases they are known words: never learned, never addable by hand and never autocorrected away. An invalid stored value gives off.
- AC1 Empty store → off; "true" → on; "garbage" → off, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "offensive words off by default"
- AC2 Fixture with a flagged word of the highest frequency for its prefix: off → not among the candidates; on → first · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "offensive words follow the setting"
- AC3 Setting changed → applied at the next show, not before · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "offensive words apply on show"
- AC4 Automatic learning, setting on and off: commit a flagged word five times → nothing stored, no add icon · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "offensive words are never learned"
- AC5 Row shown after Autocorrect, tap → stored; label and hint in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "offensive words switch"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC6 Typing section at 360 dp, en and es, light and dark → nothing clipped · manual: captures in `.evidence/039/settings/`
- AC7 Strip after "perr" in es, light and dark, before and after → "perro" offered · manual: captures in `.evidence/039/before/` (parent commit) and `.evidence/039/after/`

MODIFIED autocorrect/R2: adds "A word flagged as offensive is never the correction, whatever suggestions/R10 says." Rest and AC1–AC5 unchanged.
- AC6 Autocorrect on, fixture with a flagged word as the only near one, setting on and off: its typo + space → unchanged; a typed word that only lacks the accent of a flagged one → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "never corrects to an offensive word"
- AC7 Autocorrect on, real es asset: "amarilo" + space → "amarillo "; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "unblocked words are corrections"

MODIFIED settings/R3: new row "Suggest offensive words | on, off | off". AC1 also covers it (the rest and the other ACs unchanged).

MODIFIED settings/R4: "offensive words" joins the settings applied at the next show; ACs unchanged (suggestions/R10 AC3 covers it).

## Lenses
security ✗ no new input, data or permission; the lists are reviewed files in the repo · ui ✓ · data ✓ · performance ✗ same lookup · ops ✗ · testing ✓

## Assumptions
- ui: components → the existing switch row with a hint; no new screen, so no mockup; motion → none.
- ui: copy → es "Sugerir palabras ofensivas", "Aparecen en la barra de sugerencias. El autocorrector nunca las usa."
- data: the setting is one new key in the prefs store (`offensive_words`); no version change or migration.
- data: the asset format keeps version 1; only flag bytes change.
- The setting is one for every language.
- Unblocked words also count as common words for learning/R2: a learned word one edit from "perro" now needs 5 uses instead of 3.
- testing: levels → unit; AC6 of suggestions/R2 and AC7 of autocorrect/R2 read the real assets. Error cases → stale list entries, invalid stored value.

## Plan
1. `app/dictionary-sources/unblock-es.txt`, `unblock-en.txt` (the approved lists); `README.md` there: what they are and that the sources stay unmodified.
2. `DictionaryBuilder` (test source set): read and apply the list; regenerate both assets with `LINO_WRITE_DICTIONARIES=1`.
3. `SuggestionEngine`: an offensive-words switch used by `best` only; `Autocorrect` untouched. `LinoInputMethodService.onStartInputView` passes the setting.
4. `Settings`, `SettingsRepository`, `SettingsScreen`, strings en and es.
5. `docs/decisions.md`, new row: "2026-12-19 | Everyday words AOSP flags as offensive are unblocked with a reviewed list at build time (`unblock-<language>.txt`); sexual words, slurs and insults stay flagged; a setting, off by default, suggests them; autocorrect never applies one (amends the dictionaries decision of 2026-12-12, 039)", and a note on the 2026-12-12 row.
- Tests: new `BundledWordsTest` for the real assets; the rest in the files above; run `tools/e2e.sh` (settings is a critical flow).
- Risks: unblocked words are new autocorrect targets, which can tie with the current one (the 10-point lead then leaves the word alone); run `AutocorrectTest` "thresholds table".

## Result
- Check: `.setout/run-check.sh` → pass
- Dictionaries: es 191 → 120 flagged, en 1348 → 1179; only flag bytes changed
- Verify: `tools/e2e.sh` on the emulator (API 36) → OK (36 tests, the capture ones skipped); captures taken on the real keyboard
- Manual: suggestions/R10 AC6 → settings in en and es, light and dark: row after Autocorrect, hint on two lines, nothing clipped · AC7 → "perr" in es: before "perros, perrito", after "perro, perros", light and dark
- Reviews: ui PASS (its 360 dp concern doesn't hold: the captures are 1080 px at 480 dpi; capture folders renamed as the spec says) · data PASS · testing PASS (suggestions/R10 AC2 and autocorrect/R2 AC6 broken on purpose, their tests failed, restored)
