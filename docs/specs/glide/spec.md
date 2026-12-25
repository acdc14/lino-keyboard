# glide

- R1 Recognition: pure code with no Android UI. From a stroke (points with time), the letter keys' real positions and the active dictionary, it returns up to 3 words, best first, by how well the stroke fits the word's path and by the word's frequency.
  - Letters: read from the layout data, so a new language needs no code. An accented letter counts as its base letter (á → a); a letter with its own key counts as that key (es ñ is not n). A doubled letter needs no loop: "llama" and "lama" share a path.
  - Words: those of the dictionary with 2 letters or more whose letters are all on the page, and the learned words already being suggested (learning/R2). Flagged words only with suggestions/R10 on. Of words that share a path, the more frequent goes first.
  - No word fits → no result. (060, 062)
  - AC1 The perfect path of each of the 2,000 most frequent words, en and es → the word among the 3 results in ≥ 95 % · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "perfect strokes find the word"
  - AC2 The same with seeded noise (spread of a quarter of a key, corners rounded) → among the 3 in ≥ 85 %, first in ≥ 65 % · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "noisy strokes find the word"
  - AC3 AC2 with the geometry of low and high rows, number row, landscape, side margins and one-handed mode → each within 5 points of the default · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "every geometry works"
  - AC4 es: "año" over ñ → "año", never "ano" first; "ano" over n → not "año" first; "cancion" path → "canción" · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "accents and own keys"
  - AC5 A flagged word's path, setting off → never returned; on → returned; a suggested learned word → returned, one under its threshold → not · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "which words are candidates"
  - AC6 A scribble over the keys, 1 point, 0 points, 10,000 points → no crash; no result or a bounded one · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "strange strokes are safe"
  - AC7 Perfect paths on the real assets: es "hola" → "hola" first, "hoja" → "hoja" first; every listed word, es and en → among the 3 results in ≥ 95 %; the "hola" case fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "chat words are found"
- R2 Speed and size: recognition runs off the main thread; touch and drawing never wait for it. No new dependency, asset or permission. A result for an older stroke is dropped. (060)
  - AC1 A result that arrives after the next key or a field change → dropped · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideEngineTest.kt "stale results dropped"
  - AC2 Strokes across the whole dictionary compare at most 5 % of its words in full · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideRecognizerTest.kt "most words are discarded early"
