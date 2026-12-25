# 061 Glide typing · glide, typing, settings, suggestions, theme · M

Goal: A word can be typed by sliding a finger across its letters, with a trail, alternatives in the strip and a setting to turn it off.
Depends on: 060, typing/R4, R12, R13 (003), suggestions/R5, R7 (011), learning/R2 (013), editing/R2, R3 (005), gestures/R1, R2, R3 (014), 058 (one-handed mode)
Out of scope: several words in one stroke; gliding across the space bar; gliding symbols, digits or emoji; predicting the next word; changes to the recognizer (060).
Verify: local (needs: KVM emulator; the owner's phone for feel)

## Requirements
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
- AC2 Captures at 360 dp, light and dark, in Lino, Ink and one-handed, plus a video of a word · manual: `.evidence/061/`

ADDED glide/R6 Privacy: a stroke lives in memory until its word is written; strokes and words are never logged, stored or used to adjust the recognizer.
- AC1 Glide "secreto" → in no log line and no file · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "glided words never logged"

MODIFIED typing/R4 Touch: "Sliding off a key before lift commits nothing" adds ", unless it becomes a glide (glide/R3)". ACs unchanged.

MODIFIED settings/R3 Preferences: new row "Glide typing | on, off | on", in Typing before "Move cursor with space", stored as `glide_typing`, with a hint. Applies at the next show (settings/R4).
- AC25 Empty store → on; "garbage" → on, others kept; "off" stored → off; row, hint and storing in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "glide typing on by default"; app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "glide typing switch"

MODIFIED suggestions/R5 Strip: after a glide, the center and right slots show the stroke's other words instead of completions, until the word changes (glide/R4). ACs unchanged.

MODIFIED theme/R1 Token set: adds "glide trail 4 dp, accent". ACs unchanged.

## Security
- Strokes are typed text: memory only, never logged (glide/R6). No glide in password fields.
- No new permission or data.

## Lenses
security ✓ typed text · ui ✓ trail, setting, strip · data ✓ one prefs key, no migration · performance ✓ typing is a critical flow · ops ✗ · testing ✓

## Assumptions
- Owner, in session, 2026-12-24: on by default, as most keyboards do, also for those who update; it ships in the betas and v1.0 doesn't wait for it.
- ui: copy → "Glide typing" / "Escritura deslizando"; hint "Slide across the letters to write a word. Not in passwords, email or web addresses." / "Desliza el dedo por las letras para escribir una palabra. No funciona en contraseñas, correos ni direcciones web."
- ui: feedback → the first key's vibration and sound, none during the stroke. The trail is a new visual element: the owner sees its captures (`visual-review`).
- ui: accessibility → optional; every word can still be tapped. TalkBack announces nothing new because glide is off with it.
- performance: no number in this change (`decisions.md`, 2026-12-10). At Close, 016 gets "Pending from 061: time from lift to the word, and janky frames while gliding"; its target is the owner's. If 016 runs first, that measurement needs its own change.
- data: an older version ignores the key.

## Plan
- Pending from 060: call `GlideEngine.cancel()` on every key press, field or layout change, outside cursor move and when the service ends; `release()` on a language change, glide off and when the service ends; a single-thread `background`; clear the live `Stroke` when its word is written or cancelled; keep one `GlideKeys` per placing of the keys (a new one builds the word index again).
1. `glide/GlideTouch.kt` (the finger's points and when they become a glide), `glide/GlideTrail.kt` (the line and its fade), `glide/GlideWait.kt` (what is typed while the word is looked for keeps its order).
2. `ime/KeyboardView.kt`: feeds them from touches and draws the trail last; `theme/`: token and paint.
3. `ime/LinoInputMethodService.kt`, `ime/CurrentWord.kt`: writes the word, its alternatives, spaces, case and delete; `field/FieldPolicy.kt`: where it is allowed.
4. Setting, strings, docs (`design-system.md`, `design/`, `product.md`, `security.md`, `decisions.md`).
- Tests: as listed, plus the order of keys typed right after a glide, a word that comes too late and one meant for another field.
- Risks: keys typed right after a glide must neither go before its word nor get lost; typing by taps must stay as it was (its tests unchanged).

## Result
- Approved: in session, 2026-12-24
- Spec recheck: still right. 058, 059 and 060 merged since; the clipboard panel hides the keys, so there is no glide there. "Pending from 060" asked to cancel at every key press; instead the key waits for the word (up to 500 ms), so that a quick space after a glide doesn't lose it (glide/R3, second finger). The other points are done as written.
- Threads: the word index has its own thread. On the emulator it takes 3.4 s to build (debug build), against 4.3 s to read the dictionary, and on the suggestions' thread it held the first ones back by as much.
- Beyond the spec: a glide right after a word typed by taps also puts a space first, so the two don't join.
- Build: unit tests pass, `GlideE2ETest` passed with "casa" and "mundo" before 062; with `main` merged it glides "hola" and "mundo", as approved.
- Verify: emulator API 36, 14 captures and a video in `.evidence/061/` (`GlideCaptureE2ETest`): trail and strip in Lino, Ink and one-handed, and the setting's row, light and dark. Nothing clipped.
- Needs owner (answered 2026-12-24, in session: option 1's change of its own, 062, first, and AC6 keeps "hola"; 062 merged 2026-12-25): glide/R4 AC6 glides "hola", but the bundled dictionary ranks it as a rare word (78, "hoja" 124), so the same stroke writes "hoja" with "hola" beside it; typing "hol" doesn't suggest it either · 1) use "casa" and "mundo" in AC6, and raise everyday words the source underrates in a change of its own (recommended); 2) raise "hola" in this change; 3) leave the dictionary as it is and only change AC6 · tried: in 55 everyday Spanish words with clean strokes 37 come first, most others are accent pairs with the same stroke (si, sí); 33 of 36 in English; "hola" comes first from 95 up.
- After merging 062: `.setout/run-check.sh` pass; `tools/e2e.sh` pass on API 36 (`GlideE2ETest` writes "hola mundo"). A first run stopped at the first-show check after a boot (6 s, limit 5) with another emulator loading the machine; the second, just as loaded, took 1–2 s. Captures and video retaken on the last code commit, 40047e0.
- Security review: 0 findings (`/security-review`, read inline). Hardening from it: the copy of a stroke that is no longer looked for is erased too, as `security.md` says; it has no test of its own, the copy isn't visible from outside.
- Known limit: a glide right after the first show, a language switch or a new placing of the keys may write nothing: its word index is still being built, and what waits gives up after 500 ms.
- Reviews: data PASS · ui PASS (the setting in Spanish captured afterwards: nothing clipped) · performance CONCERNS (nothing blocking; passed to 016: the limit above, the index built again when only the placing changes, its cost at the first show, and long strokes, which have no point limit) · security CONCERNS, both fixed with a test each: a stroke still being drawn when the field changes is cancelled, and one that waited in vain is erased; the trail is erased with its field too.
- The captures and the emulator E2E are from before those two fixes, which change nothing visible; the E2E runs again on the PR (label `e2e`).
- Reviews: testing PASS (broke glide/R3 AC6, glide/R4 AC4 and the field-change fix; each caught by its test)
