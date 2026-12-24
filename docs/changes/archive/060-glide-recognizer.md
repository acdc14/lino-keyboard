# 060 Glide recognizer · glide · M

Goal: Given a stroke across the letters, Lino finds the word it draws, in Spanish and English, offline and with the dictionaries it already has. Nothing visible yet: the gesture is 061.
Depends on: typing/R12 (003), suggestions/R2, R4, R10 (010, 039), learning/R2 (013), 058 (narrow keys)
Out of scope: the gesture, trail, strip and setting (061); several words in one stroke; symbols, digits or emoji; predicting the next word; mixing languages in one word; training on the user's strokes; bigger dictionaries; downloading models.
Verify: any

## Requirements
ADDED glide/R1 Recognition: pure code with no Android UI. From a stroke (points with time), the letter keys' real positions and the active dictionary, it returns up to 3 words, best first, by how well the stroke fits the word's path and by the word's frequency.
- Letters: read from the layout data, so a new language needs no code. An accented letter counts as its base letter (á → a); a letter with its own key counts as that key (es ñ is not n). A doubled letter needs no loop: "llama" and "lama" share a path.
- Words: those of the dictionary with 2 letters or more whose letters are all on the page, and the learned words already being suggested (learning/R2). Flagged words only with suggestions/R10 on. Of words that share a path, the more frequent goes first.
- No word fits → no result.
- AC1 The perfect path of each of the 2,000 most frequent words, en and es → the word among the 3 results in ≥ 95 % · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "perfect strokes find the word"
- AC2 The same with seeded noise (spread of a quarter of a key, corners rounded) → among the 3 in ≥ 85 %, first in ≥ 65 % · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "noisy strokes find the word"
- AC3 AC2 with the geometry of low and high rows, number row, landscape, side margins and one-handed mode → each within 5 points of the default · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "every geometry works"
- AC4 es: "año" over ñ → "año", never "ano" first; "ano" over n → not "año" first; "cancion" path → "canción" · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "accents and own keys"
- AC5 A flagged word's path, setting off → never returned; on → returned; a suggested learned word → returned, one under its threshold → not · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "which words are candidates"
- AC6 A scribble over the keys, 1 point, 0 points, 10,000 points → no crash; no result or a bounded one · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "strange strokes are safe"

ADDED glide/R2 Speed and size: recognition runs off the main thread; touch and drawing never wait for it. No new dependency, asset or permission. A result for an older stroke is dropped.
- AC1 A result that arrives after the next key or a field change → dropped · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideEngineTest.kt "stale results dropped"
- AC2 Strokes across the whole dictionary compare at most 5 % of its words in full · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "most words are discarded early"

## Security
- Strokes are typed text: in memory only, never logged or stored.
- No new permission or data.

## Lenses
security ✓ typed text · ui ✗ nothing visible · data ✗ · performance ✓ typing is a critical flow · ops ✗ · testing ✓

## Assumptions
- Owner, in session, 2026-12-24: glide typing is two changes, this one and 061; if the accuracy targets aren't met, it stops here.
- Owner, in session, 2026-12-24: our own recognizer in Kotlin, comparing the stroke's shape and position with each word's path, adapted from FlorisBoard's classifier (Apache-2.0, with its attribution) and behind an interface so another can replace it. It is tuned and measured with FUTO's recorded swipes (MIT, English only), used in development and never shipped. If it misses the targets, FUTO's neural encoder is weighed as its own change.
- **The accuracy numbers in glide/R1 are targets set without a prototype.** This change shows whether they are reachable; changing them goes to the owner. Synthetic strokes don't prove how it feels: with 061 the owner tries it on the phone.
- `Fold` turns ñ into n for suggestions, so the recognizer needs its own letter-to-key mapping.
- performance: memory → the loaded dictionary is reused (about 160,000 words per language); per-word paths are computed when needed, not stored.
- testing: strokes are generated from the layouts with a fixed seed, never recorded from real people.

## Plan
- `glide/`, new: `Stroke`, `GlideKeys` (letters to keys, all distances in keys), `GlideRecognizer` (interface), `WordPaths` (words by first and last key, with a set of their keys), `PathRecognizer`, `GlideEngine` (off the main thread, drops stale results).
- `Dictionary.char` (letters as written: ñ is not n) and `SuggestionEngine.glideWords()` (loaded dictionary, learned words, flagged words setting). The service isn't touched: 061 wires it.
- Attribution to FlorisBoard: file header and notices asset.
- Tests: strokes made from the layouts, plus `GlideRecordedStrokesTest`, which measures FUTO's swipes and is skipped without `LINO_SWIPES`.
- Risks: accuracy (measured first with a prototype); time per stroke; the check's length.

## Result
- Approved: in session, 2026-12-24
- Spec recheck: still right after 058 and 059. FUTO's dataset now has Spanish too (its fifth collection), so both languages were measured.
- Accuracy, first / among three: perfect es 97.4 / 99.95 %, en 97.7 / 99.95 % (target – / 95); noisy es 92.8 / 99.6 %, en 92.2 / 99.5 % (targets 65 / 85); every geometry within 5 points.
- FUTO's recorded swipes, of words in the dictionary and without the clearly invalid ones: es 92.8 / 97.7 % (1,648), en 89.6 / 96.2 % (23,367) and 89.6 / 95.9 % (18,602). Costs tuned with samples of half of the sessions. About 3 % (en) and 5 % (es) of the swiped words aren't in the dictionaries.
- Speed: about 1.5 ms per recorded stroke on the development computer; rare words take several times more. Not measured on a phone: nothing calls it until 061, whose Close leaves that measurement to 016.
- Memory: two numbers per word (about 1.3 MB per language) once glide is in use.
- Verify: any; pure code, nothing visible to run.
- `/security-review`: no findings.
- security: CONCERNS, fixed · the recognizer and `Stroke.clear()` kept the last stroke's points in memory; both erase them now. What 061 must wire is in its Plan.
- performance: CONCERNS · off the main thread, compared words bounded, memory modest; 061 must release the old dictionary on a language switch (in its Plan), and times come only from the development computer (016 measures on the phone). The tests add under a minute per variant to the check.
- testing: PASS · every AC has its test; ñ counted as n (R1 AC4) and a late result let through (R2 AC1) made theirs fail; files restored.
