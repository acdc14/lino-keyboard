# 044 Improved corrections · suggestions, learning · M

Goal: The strip suggests the right word after a typo, finished ("werld" → "world") or still being typed ("xertif" → "certificado"), with autocorrect on or off; nothing changes in the text until one is tapped.
Depends on: suggestions/R4, R5, R6 (010, 011), suggestions/R10 (039: "werro" → "perro" needs its unblocked words), suggestions/R9 (028), autocorrect/R2 (012), learning/R2, R6 (026). Build order: after 039, before 040 (owner, session 2026-12-20: corrections go first)
Out of scope: what autocorrect applies, its thresholds and its mark; two typos in a word (except autocorrect's own pending one); 2-letter words; correcting words already typed; using the previous word or the exact point touched (Research, later); splitting or joining words; a setting to turn it off; performance numbers on the phone (016); version bump and release.
Verify: local (needs: KVM emulator)

Owner decision, session 2026-12-19: corrections in the strip with autocorrect on or off; completions first, corrections in the free slots; learned words and key proximity count; autocorrect itself unchanged. The reserved slot is this spec's proposal.

Owner decision, session 2026-12-20: with the add icon in the center, the correction goes on the right; research how other keyboards do it before building. Same session, after the research: whole words from 3 letters, plus completing a word whose start has a typo when nothing continues what was typed. Discarded: whole words only, from 4 letters (misses typos until the word is finished); one ranking for completions and corrections, as AOSP does (changes the strip on half of the keystrokes while typing well).

## Research
How others do it (read 2026-12-20):
- AOSP LatinIME (Apache-2.0), and HeliBoard (GPL-3.0), which carries its engine: one search walks the dictionary allowing typos at any position, the first letter included, and goes on to complete the word. Each typo has a cost: a neighbour key is the cheapest, then another letter, a missing letter, two swapped, an extra letter; the first letter costs about the same as the rest. Typing cost and word frequency add up in one score. It also uses the point touched inside the key.
- Gboard: the same idea as a decoder, with a model of where fingers land and a language model that uses the previous words ([Google](https://research.google/blog/the-machine-intelligence-behind-gboard/), [paper](https://arxiv.org/pdf/1704.03987.pdf); only summaries read).
- FUTO Keyboard (own license, modifying it is non-commercial only): mixes the AOSP engine with a small language model.
- FlorisBoard (Apache-2.0): its Latin suggestions return nothing today.
- Errors on phones: wrong letters are the most common, then missing and extra ones (55.6 %, 33.3 %, 11.1 % in a [37,000-person study](https://www.slideshare.net/kimsunjun5/how-do-people-type-on-mobile-devices-observations-from-a-study-with-37000-volunteers-mobilehci-2019), seen in slides only). No figures found by position in the word.

Lino already searches typos at any position, for autocorrect, but only over whole words and only with autocorrect on. What it lacks is completing after a typo, and corrections with autocorrect off. No code is copied; the costs below start from AOSP's proportions.

Simulation over the real dictionaries with 039's words: words picked by frequency, 400 per language and length, one random typo.

| Right word in the strip (es / en) | Today, autocorrect off | Whole words only, from 4 letters | This spec |
|---|---|---|---|
| 3-letter words, finished | – | 15 / 19 % | 82 / 90 % |
| 4–5 letters, finished | – | 91 / 90 % | 97 / 97 % |
| 6 or more letters, finished | – | 99 % | 99 % |
| 6–8 letters, two letters before the end | – | 1 % | 46 / 43 % |
| 9 or more letters, two letters before the end | – | 0 % | 82 / 89 % |
| correct typing: keystrokes that show a word that doesn't continue the typed one | 0 % | 0–4 % | 0–6 % |
| correct typing: keystrokes where the wanted completion is lost | 0 % | 0–0.1 % | 0–0.5 % |

"–" was not measured in this run; a separate one, with a typo in the first three letters of words of 6 or more, gave 0 %. One ranking, in that same run: 57–65 % two letters before the end, but 52–54 % of the correct keystrokes show a word that doesn't continue the typed one and 10–13 % lose the wanted completion. The typos are simulated, so the real gain is smaller.

Search size: a 4-letter start has 700–1,300 words within one typo (5 % of them over 2,000–9,000), a 5-letter one 100–230, of 154,000–160,000.

Later, each its own idea: the exact point touched (nothing new is stored, but it changes the key path), the previous word (needs data the dictionaries don't have), two typos in a word.

## Requirements

ADDED suggestions/R12 Suggested corrections: for a current word of 3 or more letters, and only letters, the strip also offers words one typo away at any position: a letter missing, extra or changed, or two neighbours swapped, compared without case or accents like autocorrect/R2. From 4 letters, when no dictionary word continues or equals the typed word, it also offers completions of the starts one typo away.
- Which words: dictionary words of frequency 40 or more, and learned words that are already suggested (learning/R2), with their frequency there. Flagged words only with suggestions/R10 on. A word already offered as a completion isn't repeated, and of the words that differ only in case or accents only the most frequent is offered.
- When: wherever the strip shows, except email and URL fields. A learned word gets none. A word the dictionary knows gets only corrections at least 40 more frequent than itself, and none if it has 3 letters.
- Order: corrections of the whole word before completions of a corrected start. The first by frequency, plus 20 when the edit changes a letter for one on a neighbour key of the active language's letters page (same or next row, key centers at most one key width apart, read from the layout data). The second by frequency minus the cost of the typo: neighbour key 50; another letter 100; missing letter 106 (first letter 120, one that repeats the next 78); swapped 127; extra letter 164 (125 if it repeats the one before). Ties: frequency, then alphabetical.
- Slots: completions first, as in suggestions/R5; corrections take the center and right slots that are left. With a pending autocorrection, it keeps the center slot and its mark, then completions, then corrections.
- Reserved slot: with both slots taken by completions, the best correction of the whole word takes the right one when its frequency is at least 40 above the first completion's. The center slot never changes.
- A correction keeps the typed case, has no mark and is read "Suggestion: <word>". Tapping it replaces the word and adds a space; the typed word isn't learned. Until then, the field's text never changes.
- AC1 Autocorrect off and on; real dictionaries: en "werld" → "world" offered, es "werro" → "cerro" and "perro"; the field keeps the typed word; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "typos get their word"
- AC2 Fixture, one typo of each kind (missing, extra, changed, swapped letter; first, middle and last position) → the word offered; two edits → not offered; "abc1", "don't" → none; 2 letters → none · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestedCorrectionsTest.kt "one edit away"
- AC3 Word with two completions and no much more common correction → same slots as before; one completion → it stays in the center, correction on the right; none → two corrections · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestedCorrectionsTest.kt "completions go first"
- AC4 Two rare completions and a correction 40 above the first → center unchanged, correction on the right; 39 above → both completions · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestedCorrectionsTest.kt "reserved slot for a much more common word"
- AC5 en "jello" (59 in the dictionary) → "hello" (120) offered; es "jueces" (118) → "jueves" (113) not offered · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "known words only get much more common corrections"
- AC6 Two candidates of equal frequency, one on a neighbour key → it goes first; 21 less frequent → it goes second; a fixture layout with other neighbours → the order follows it; es "ñ" counts as a key beside "l" · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestedCorrectionsTest.kt "neighbour keys rank higher"
- AC7 Learned and suggested "zorblat": "zorblst" → offered; learned with 2 uses, or learning Off → not offered; the typed word itself learned → no corrections · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestedCorrectionsTest.kt "learned words are corrections"
- AC8 Flagged fixture word one edit away: suggestions/R10 off → not offered; on → offered, and autocorrect on still doesn't apply it · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestedCorrectionsTest.kt "offensive corrections follow the setting"
- AC9 "werld" + space with autocorrect off → "werld "; with it on → what it gave before this change; every case of `AutocorrectTest` passes unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "suggested corrections change nothing by themselves"
- AC10 Autocorrect on with a pending correction → center, marked; a suggested correction never takes the mark nor repeats it · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "pending correction keeps the center"
- AC11 "Werld" and "WERLD" → "World" and "WORLD"; tap → "World ", and with Automatic learning "Werld" isn't stored · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "tap commits a correction"
- AC12 Email and URL fields → completions only; password and no-suggestions fields → no strip · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestedCorrectionsTest.kt "no corrections in addresses"
- AC13 The search runs off the main thread, not at all for a word of 2 letters or a learned one, and not for a lookup a newer key replaced; key feedback doesn't wait for it · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "corrections never delay typing"
- AC14 Type "werld" with corrections offered → no captured log line contains it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "corrections never log typed text"
- AC15 UI in en and es: slot with the correction "canción" → "Suggestion: canción" and "Sugerencia: canción", nothing announced when it appears · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "suggestions are labeled"
- AC16 E2E: autocorrect off, es, type "cancoin" and tap "canción" → field "canción " · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SuggestionsE2ETest.kt "tapsASuggestedCorrection"
- AC17 Captures at 360 dp, light and dark, es and en: two corrections; completions after a typo at the start; completion plus correction; add icon plus correction; pending autocorrection plus correction; long words → nothing clipped · manual: `.evidence/044/`
- AC18 Real dictionaries, autocorrect off and on: es "xertif" → "certificado", "wertif" → "certificado"; en "yomorr" → "tomorrow"; "certif" → completions only, as before; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "a typo at the start still completes"
- AC19 Fixture: a start with one completion of its own → no completion of a corrected start; with none → up to two, after the corrections of the whole word; 3 letters → none; a start two typos away → none; neighbour key before another letter at the same frequency · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestedCorrectionsTest.kt "completes a corrected start"
- AC20 Real dictionaries, 3 letters: es "qeu" → "que"; en "teh" → "the", "hte" → "the"; es "con" → completions only · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "short words get their correction"
- AC21 The word with the most words within one typo of its 4-letter start, in each bundled dictionary → same result as a plain reference search, and no more words visited than those under its starts · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestedCorrectionsTest.kt "corrected starts stay bounded"
- AC22 Tap "certificado" after "xertif" → field "certificado ", "xertif" not stored in Automatic · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "tap completes a corrected start"

MODIFIED suggestions/R5: "center = best candidate, right = second" adds "the candidates are completions (R4), then corrections (R12)". ACs unchanged.

MODIFIED learning/R6: "with no candidates the center slot shows an add icon" becomes "with no completions and no pending autocorrection the center slot shows an add icon; the best suggested correction, if any, takes the right slot". Rest and AC1–AC7 unchanged.
- AC8 Manual, "zorblst" with "zorblat" learned → add icon in the center, "zorblat" on the right; tap the icon → stored, check shown, no correction; tap "zorblat" instead → "zorblat ", nothing stored · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "add icon leaves room for a correction"

## Lenses
security ✓ reads the learned words it already uses; nothing new is stored, logged or sent · ui ✓ · data ✗ · performance ✓ · ops ✗ · testing ✓

## Security
- Corrections are computed in memory from the word being typed, with the same limits as completions (suggestions/R6, typing/R13).
- Learned words are offered only while learning is on, as today; a deleted word is no longer learned, so never offered.

## Assumptions
- ui: components and labels → the existing slots; no mark, since the mark means "will be applied" (autocorrect/R2); mockup and motion → none.
- ui: a correct word with no completions may show corrections while it is being typed; see Research. While the strip still appears on demand (suggestions/R9, until 041), a correction makes it appear like any candidate.
- Email and URL fields → no corrections, like autocorrect (autocorrect/R4): an address isn't prose.
- The numbers (40, 20, 40 and the typo costs) are named constants, chosen with the simulation; "frequency" is the dictionary's 0–255 scale, where 40 means hundreds of times more common.
- performance: critical flow → the one-edit search reuses autocorrect's walk (1–5 ms on the JVM for up to two edits, not measured on a phone); the corrected starts add the search in Research; all of it runs on the suggestion thread. The budget, p95 < 10 ms, is measured in 016 (perf/R4 AC6) with this included; a miss is handled there (perf/R5).
- testing: levels → unit for the rules, the real dictionaries for AC1 and AC5, E2E for the tap; error cases → AC2, AC7, AC12, AC19.

## Plan
1. `autocorrect/Autocorrect.kt`: make the `within` walk reusable; `correction` and its constants stay as they are.
2. New `suggest/SuggestedCorrections.kt`, pure: candidates, known-word rule, ranking, reserved slot, completions of a corrected start. New `layout/KeyNeighbours.kt`: neighbours from a layout's letters rows, accents folded.
3. `SuggestionEngine.lookup`: corrections after completions, using `LearnedIndex`; results carry completions and corrections apart.
4. `Words.slots`, `SuggestionStripView.show`: the slot order; the add icon follows completions, not corrections.
5. `LinoInputMethodService`: pass the active letters layout and whether the field takes corrections.
6. `docs/design-system.md`, Suggestion strip: corrections and the add icon beside one.
- Tests: new `SuggestedCorrectionsTest`; `AutocorrectTest` unchanged except its new case; run `tools/e2e.sh`.
- Risks: noise while typing names and rare words (the frequency floor and the known-word rule limit it; the owner tries it on the phone before the release); tests that expect empty slots for unknown words.

## Result
- Build: three older assertions expected an empty slot where a correction now goes, as Plan's risks foresaw: `AutocorrectTest` "fixes transposition" ("teh" now also shows "ten") and `SuggestionStripTest` "typed word not duplicated" ("holan" also shows "hola"), `LearningPolicyTest` "near typos need more uses" ("beautifo" also shows "beautiful"). Only the expected right slot changed; what autocorrect applies is the same (AC9)
- Time of the whole search on the JVM, real dictionaries, 3000 mistyped words and 2000 learned ones: p50 0.7 ms, p95 0.8 ms, worst about 3.5 ms once warm; the phone is measured in 016
- Verify: `tools/e2e.sh` on the emulator (API 36) → OK (38 tests, the capture ones skipped). A first run failed only in `SettingsAccessibilityTest` (contrast read on the open-source notices screen, which this change doesn't touch; the test was already known as unstable on `main`)
- Manual: suggestions/R12 AC17 → `.evidence/044/sheet-light.png` and `sheet-dark.png` (strip before and after) and the full screens: all six cases in es and en, nothing clipped, long words end in an ellipsis
- Security review: `/security-review` → no findings
- Reviews: security PASS (its one concern was this missing line) · performance CONCERNS, not blocking (learned words are folded again on every lookup; off the main thread and inside the time above) · ui CONCERNS, not blocking ("qeu" also offers the acronym "CEU": dictionary quality, for the owner's try-out) · testing CONCERNS, fixed: AC1 and AC18 now run with autocorrect off and on; the flagged words of AC8 and the mark of AC10 are also covered by `AutocorrectTest` (suggestions/R12 AC4 and AC6 broken on purpose, their tests failed, restored)
