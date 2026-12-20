# 046 Better deleting · gestures · M

Goal: Sliding left from delete selects the words you mean without aiming, and web and email addresses go part by part, with the whole address still one longer slide away.
Depends on: gestures/R2, R3 (014, 036), typing/R6 (004), field-layouts/R1 (007)
Out of scope: holding delete (typing/R6: one character per repeat, system timings); the cursor gesture and its step (gestures/R1); whether the delete gesture is on by default (it stays off); the case of text already selected (fixed in 036, kept); splitting anything but addresses (paths in text, hyphenated words); version bump and release.
Verify: local (needs: KVM emulator)

Today (code, `GestureStep.DP` = 12, system touch slop 8 dp on most phones): the first word is taken 20 dp after touching delete and each further one every 12 dp, less than half a key width (36 dp), so a small drift, or the finger rolling on lift, adds or drops a word. A word is everything up to the previous space, so an address goes whole.

## Open questions
- Q1 [NEEDS CLARIFICATION: how is the whole address deleted, when you'd rather type it again? (a) recommended: by sliding further: the first three steps take one part each and the fourth takes all that is left of the address, so any address is gone in at most four steps (about a third of the screen's width) and no setting is needed; (b) always part by part, as many steps as parts, so a long address may need most of the screen or a second slide; (c) a setting, "Delete addresses by parts" on or off: whole in one step when off, one more row in settings.]
- Q2 [NEEDS CLARIFICATION: where are addresses deleted by parts? (a) recommended: in web and email address fields, and also in normal text when the word is an address by the rule of gestures/R4; (b) only in web and email address fields; in a chat or a note one step still deletes the whole address.]
- Q3 [NEEDS CLARIFICATION: how far must the finger travel per word? (a) recommended: 24 dp, twice today's: first word 32 dp from where you touch, about one key, and up to 13 words in one slide; (b) 18 dp: first word at 26 dp, quicker and a bit less forgiving; (c) 32 dp: first word at 40 dp, the steadiest, up to 10 words. One value in the code: the owner tries it on the phone before merging.]

The requirements are written with (a) in the three.

## Requirements

MODIFIED gestures/R2 Delete words by swiping: after "sliding left from delete selects whole words before the cursor, one more per step", adds:
"A step of this gesture is 24 dp of travel after the system touch slop (its own token; the cursor's stays at 12 dp). A word once selected is dropped only when the finger comes back 8 dp past the point that selected it. Until the first word is selected the touch is still a tap: lifting on the delete key does the single delete of typing/R6 (unless it was already repeating), lifting outside it does nothing, and passing the slop stops the repeat. In an address a step is one part (gestures/R4)."
Rest unchanged: sliding back right selects fewer, lift deletes, back to the start deletes nothing, and the rules for text already selected.
- AC1 to AC6 unchanged; their steps follow the new token.
- AC7 Setting on, "uno dos tres|", travel past the slop of 23 dp → nothing selected; 24 → "tres"; 47 → "tres"; 48 → "dos tres"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "word step is twice the cursor step"
- AC8 At 48 dp (two words), back to 41 → still two; back to 40 → one; forward to 48 → two · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "small drift back keeps the word"
- AC9 Setting on, slide 12 dp past the slop (today, a whole word) and lift on the key → "uno dos tre"; lift outside the key before the first word → text unchanged; hold until it repeats, then slide 12 dp and lift → nothing more deleted after the last repeat · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "short slide is a tap"
- AC10 Cursor gesture: a step is still 12 dp · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "cursor step unchanged"
- AC11 At 360 dp, sliding from the middle of delete to the left screen edge → at least 12 words selected · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "twelve words fit in one slide"

ADDED gestures/R4 Addresses by parts: in the delete gesture, when the word before the cursor (or before the text already selected) is an address, each of the first three steps covers one part of it and the fourth covers everything left of it; the next step goes on with the word before. Sliding back undoes the steps in the same order. The selection shows in the field at every step, as with words.
- Word: the characters back to the previous white space, as today.
- Part: the separators at the end, if any, plus the characters before them back to the previous separator, which stays. Separators: `/ . ? & = - @`, plus `: # _`.
- Address, in web and email fields (field-layouts/R1 kinds URL and email): every word.
- Address, in text fields: a word that, without opening marks at its start (`( [ { < " ' « “ ¿ ¡`) and closing punctuation at its end (`. , ; : ! ? ) ] } > " ' » ” …`), has one of these forms:
  - a scheme, `://` and something after it (`https://localhost`);
  - something, `@` and a domain;
  - a domain, alone or followed by `/`, `?`, `#` or `:`.
- Domain: two or more names of letters, digits and hyphens joined by dots, the last one at least two letters long and only letters.
- Every other field (passwords, number, phone, date) and every other word: whole words, as today.
- Whether it is an address is decided once, when the gesture starts covering that word. Only the text before the cursor is read, up to 2048 characters (today 512, less than many links); a longer address goes up to that limit. Nothing read is kept or logged.

| Step | `ejemplo.com/blog/post` | `ana.lopez@gmail.com` | `https://ejemplo.com/a/b/c?id=3` |
|---|---|---|---|
| 1 | `ejemplo.com/blog/` | `ana.lopez@gmail.` | `https://ejemplo.com/a/b/c?id=` |
| 2 | `ejemplo.com/` | `ana.lopez@` | `https://ejemplo.com/a/b/c?` |
| 3 | `ejemplo.` | `ana.` | `https://ejemplo.com/a/b/` |
| 4 | empty | empty | empty |

- AC1 Each address of the table, in a URL field, an email field and a text field, 1 to 4 steps and lift → the table's text; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "addresses go part by part"
- AC2 Text field, "mira https://ejemplo.com/a/b/c?id=3 ya": steps 1 to 6 without lifting → "ya", then the spaces before it with each part as in the table, and "mira" last; back to 2 steps → what step 2 covered; text unchanged until the lift · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "words and addresses in one slide"
- AC3 Addresses in text: `www.ejemplo.com`, `ejemplo.com`, `(ejemplo.com/blog).`, `ejemplo.com:8080`, `españa.es`, `http://localhost:3000`, `ana@mail.ejemplo.com,`; not addresses: `bien-estar`, `y/o`, `24/7`, `3.50`, `p.m.`, `...`, `@ana`, `#tema`, `a=b`, `://`, the empty text · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/AddressPartsTest.kt "what counts as an address"
- AC4 Same words in a URL field → by parts; "mejores cines" there → whole words · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "address fields split every word"
- AC5 Password field of each variation with "ana@casa.com" → one step covers it all, as today · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "passwords are never split"
- AC6 Text "ejemplo.com/blog/post" with "post" selected: 1 step → just the selection; 2 → "blog/" too; back to the start → "post" selected, text unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "selection first, then parts"
- AC7 An address of 1500 characters, 4 steps → deleted whole; one of 3000 → no crash, 2048 characters deleted · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "long addresses"
- AC8 Slide over an address and lift → no captured log line contains it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "delete gesture never logs the text"
- AC9 Recording at 360 dp, light: in the browser's address field and in a text field, words, then an address by parts and whole → the selection follows the finger without flicker · manual: `.evidence/046/`

MODIFIED gestures/R3 Settings: the hint of "Delete words by swiping from delete" says it: en "Slide left from delete to select whole words; lift to delete them. Web and email addresses go part by part; keep sliding to take them whole." · es "Desliza a la izquierda desde borrar para seleccionar palabras enteras; al soltar se borran. Las direcciones web y de correo van por partes; sigue deslizando para borrarlas enteras." Rest unchanged; the setting's key, value and default too.
- AC1 to AC3 and AC5 unchanged.
- AC7 Hint in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC8 The row at 360 dp, en and es, light and dark → nothing clipped · manual: captures in `.evidence/046/settings/`

## Lenses
security ✗ no new data: the text before the cursor, already read by the gesture, stays in memory until the lift; passwords are never split (R4 AC5) and nothing is logged (R4 AC8) · ui ✓ gesture feel, one hint · data ✗ · performance ✗ pure text work over at most 2048 characters, only when a step changes · ops ✗ · testing ✓

## Assumptions
- Holding delete doesn't change: it deletes one character at a time at the system's speed. It serves those who want precision or have the gesture off; speeding it up to whole words would surprise them, and can be its own change if the owner asks.
- The delete gesture stays off by default (decisions.md 2026-12-09).
- The 8 dp back margin isn't asked: it only prevents a word from being dropped or added by the finger rolling. Same for "a short slide is a tap": with the longer first step, a sloppy tap on delete would otherwise do nothing.
- `:`, `#` and `_` join the proposed separators: they divide addresses the same way (port, section, user name).
- "hola.Adios" or "foto.jpg" look like a domain and go in two steps: harmless, and better than losing both words.
- After lifting in the middle, what is left in a text field may no longer look like an address ("ana.lopez@"): the next slide takes it as a word.
- gestures/R3 AC6 is left to 049, whose spec uses that id.
- A step still covers the spaces after the word or part, as today.
- TalkBack: the gesture stays off with touch exploration (gestures/R3).
- ui: screens, forms, navigation, components, motion → none new. Copy → one hint, en and es. Accessibility → common mode; the gesture has the delete key as its alternative.
- testing: Robolectric with the existing harness for the gesture; plain unit tests for the address rules; emulator for the recording.

## Plan
1. `theme/Tokens.kt`: the word step (24 dp) and the back margin (8 dp) next to `GestureStep.DP`.
2. `gestures/AddressParts.kt` (new, pure): is it an address, and the length of N steps; `gestures/Gestures.kt`: `wordsLength` takes whether the field is an address field, a text field or neither; lookbehind 2048.
3. `ime/KeyboardView.kt`: the delete gesture's own step with the back margin; the key press is dropped when the first word is selected, not at the slop (the repeat stops at the slop).
4. `ime/LinoInputMethodService.kt`: `deleteStart` passes the field's kind.
5. `values/strings.xml`, `values-es/strings.xml`: the hint.
6. Docs: `docs/design-system.md` (Gesture step), `docs/product.md` (gestures), `docs/decisions.md` (row with the answers to Q1–Q3).
- Tests: as listed; `GestureDrag.kt` gets the delete step; the cases of "word lengths" stay for plain words.
- Risks: an editor that changes its text while the selection is shown (as today, the gesture works on the text read at the start); browsers that complete the address while typing: check in Verify with the emulator's browser.

## Result
