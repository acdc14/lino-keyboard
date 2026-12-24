# 060 Glide typing · glide, typing, settings, suggestions, theme · L (to split)

Goal: Whoever turns it on can type a word by sliding a finger across its letters, in Spanish and English, offline and with the dictionaries Lino already has.
Depends on: typing/R4, R12, R13 (003), suggestions/R2, R4, R5, R7, R10 (010, 011, 039), learning/R2 (013), editing/R2, R3 (005), gestures/R1, R2, R3 (014), 058 (narrow keys)
Out of scope: several words in one stroke; gliding across the space bar; gliding symbols, digits or emoji; predicting the next word; mixing languages in one word; training on the user's strokes; bigger dictionaries; downloading models.
Verify: local (needs: KVM emulator; the owner's phone for feel)

## Open questions
- [NEEDS CLARIFICATION: This is an L (several days), and the method splits those. (a) Recommended: two changes. 060 keeps Part A, the recognizer alone, measured by tests and with nothing visible; a new change (next free number) takes Part B, the gesture, trail, strip and setting. If A misses its accuracy targets, it stops there, before touching the keyboard. (b) Three: A, B, and a later one to tune with real use. (c) One change with everything: one review of a very large diff.]
- [NEEDS CLARIFICATION: Which recognizer? (a) Recommended: our own in Kotlin, comparing the stroke's shape with the path of each dictionary word over the real key positions; no dependency, small, offline. The cost is accuracy: expect it to be below Gboard's. Glide typing has a history of patents (one from Swype, US 7,098,896, was filed in 2003; later ones exist) and their status is not checked: the owner decides if that needs advice before publishing. (b) Google's closed library, as HeliBoard loads it: proprietary, can't be shipped in an Apache-2.0 app and the user would have to find it. (c) Code from a GPL-3.0 keyboard: incompatible with Lino's license. (d) Don't build it.]
- [NEEDS CLARIFICATION: On or off by default? Today sliding off a letter types nothing, so a wrong touch is cancelled by sliding away; with glide on, a long slide writes a word. (a) Recommended: off, like the delete gesture; reconsider after a beta. (b) On, easier to discover, changes what sliding does for everyone on update.]
- [NEEDS CLARIFICATION: product.md lists glide typing as out of scope for v1 (decision 2026-12-09: "glide needs a recognizer and bigger dictionaries"). (a) Recommended: ship it in the betas, off, and don't make v1.0 wait for it. (b) Bring it into v1; v1.0 waits. (c) Build it after v1.0. Note that the dictionaries can't grow: each is at its 2 MB budget.]

The requirements below are written for the recommended answers.

## Requirements

### Part A: recognizer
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

### Part B: the gesture
ADDED glide/R3 Starting: with the setting on, a finger that goes down on a letter and moves off that key by more than one key width starts a glide; the first letter's press popup and long-press timer end. Shorter slides keep today's rule: off the key, nothing is typed (typing/R4).
- Where: letters pages where the field allows suggestions, except email and URL fields. Not in passwords, pads, symbols pages or emoji search, nor while touch exploration (TalkBack) is on.
- Other gestures: space and delete keep theirs, which start on those keys (gestures/R1, R2). Once the long-press popup is open, sliding selects in it (editing/R2). A stroke passing over space, delete, the digits, the strip or a margin goes on; those points don't count as letters.
- Second finger: it ends the glide, writes its word and then presses its key, as in fast rollover. A cancelled touch writes nothing.
- AC1 "h" to "a" through "o", "l" → "hola"; a slide of half a key off "h" → nothing, as today · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideGestureTest.kt "stroke writes a word"
- AC2 Setting off → every touch as in the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideGestureTest.kt "off changes nothing"
- AC3 Password, email, URL, no-suggestions, number, symbols, emoji search, TalkBack → no glide · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideGestureTest.kt "where glide is off"
- AC4 Popup of "e" open, then slide → selects an accent, no glide; moved before the delay → glide, no popup · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideGestureTest.kt "long press and glide"
- AC5 Swipes on space and delete → as in gestures/R1 and R2; a stroke crossing them → one word, no cursor move or deletion · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideGestureTest.kt "other gestures unchanged"
- AC6 Second finger on "a" during a stroke → word, then "a"; cancel → nothing · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideGestureTest.kt "second finger ends the stroke"

ADDED glide/R4 Writing: on lift, the best word is written as the current word, without a space after it. No result writes nothing.
- Spaces: when a glide starts right after a word just glided, a space goes in first. A tapped letter goes on with the word, and a space or punctuation ends it as usual.
- Case: shift gives a first capital and turns off as after a letter; caps lock gives all capitals.
- Strip: the word on the left, the next two in the center and on the right; tapping one replaces the word and adds a space. Autocorrect never changes a glided word.
- Delete right after a glide removes the whole word and the space it added, once; then it works as always.
- Learning: an ended word counts as if it had been typed (learning/R2).
- AC1 Glide "hola", glide "mundo", "." → "hola mundo." · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideWritingTest.kt "spaces between glided words"
- AC2 Shift, caps lock, start of sentence → "Hola", "HOLA", "Hola" · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideWritingTest.kt "case follows shift"
- AC3 Tap the center slot → replaced and a space; the next glide adds no second space · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideWritingTest.kt "alternatives replace the word"
- AC4 "hola " + glide "mundo" + delete → "hola "; delete again → "hola" · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideWritingTest.kt "delete removes the glided word"
- AC5 No result → field unchanged, strip blank · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideWritingTest.kt "no result writes nothing"
- AC6 E2E: setting on, glide "hola" and "mundo" in the test field → "hola mundo" · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/GlideE2ETest.kt "glidesTwoWords"

ADDED glide/R5 Trail: while gliding, a line follows the finger, in accent, over the keys and under no popup; on lift it fades with the short motion token, or disappears at once with animations off. Drawing it allocates nothing (typing/R12).
- AC1 Trail only during a glide; animations off → gone on lift · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideTrailTest.kt "trail follows motion settings"
- AC2 Captures at 360 dp, light and dark, in Lino, Ink and one-handed, plus a video of a word · manual: `.evidence/060/`

ADDED glide/R6 Privacy: a stroke lives in memory until its word is written; strokes and words are never logged, stored or used to adjust the recognizer.
- AC1 Glide "secreto" → in no log line and no file · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "glided words never logged"

MODIFIED typing/R4 Touch: "Sliding off a key before lift commits nothing" adds ", unless it becomes a glide (glide/R3)". ACs unchanged.

MODIFIED settings/R3 Preferences: new row "Glide typing | on, off | off", in Typing before "Move cursor with space", stored as `glide_typing`, with a hint. Applies at the next show (settings/R4).
- AC25 Empty store → off; "garbage" → off, others kept; row, hint and storing in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "glide typing off by default"; app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "glide typing switch"

MODIFIED suggestions/R5 Strip: after a glide, the center and right slots show the stroke's other words instead of completions, until the word changes (glide/R4). ACs unchanged.

MODIFIED theme/R1 Token set: adds "glide trail 4 dp, accent". ACs unchanged.

## Security
- Strokes are typed text: memory only, never logged (glide/R6). No glide in password fields.
- No new dependency, permission or data.

## Lenses
security ✓ typed text · ui ✓ trail, setting, strip · data ✓ one prefs key, no migration · performance ✓ typing is a critical flow · ops ✗ · testing ✓

## Assumptions
- **The accuracy numbers in glide/R1 are targets set without a prototype.** Part A shows whether they are reachable; changing them goes to the owner. Synthetic strokes don't prove how it feels: with Part B the owner tries it on the phone.
- `Fold` turns ñ into n for suggestions, so the recognizer needs its own letter-to-key mapping.
- ui: copy → "Glide typing" / "Escritura deslizando"; hint "Slide across the letters to write a word. Not in passwords, email or web addresses." / "Desliza el dedo por las letras para escribir una palabra. No funciona en contraseñas, correos ni direcciones web."
- ui: feedback → the first key's vibration and sound, none during the stroke. The trail is a new visual element: the owner sees its captures (`visual-review`).
- ui: accessibility → optional; every word can still be tapped. TalkBack announces nothing new because glide is off with it.
- performance: no number in this change (`decisions.md`, 2026-12-10). At Close, 016 gets "Pending from 060: time from lift to the word, and janky frames while gliding"; its target is the owner's. If 016 runs first, that measurement needs its own change.
- performance: memory → the loaded dictionary is reused (about 160,000 words per language); per-word paths are computed when needed, not stored.
- data: an older version ignores the key.
- testing: strokes are generated from the layouts with a fixed seed, never recorded from real people.

## Plan

## Result
