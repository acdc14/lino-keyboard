# gestures

- R1 Cursor on space: while its setting is on, once a horizontal move on space passes the system touch slop, the cursor moves one character per gesture step (a token in `design-system.md`) left or right, within the text bounds; lift ends it without typing a space. While it's off, the same swipe switches language (languages/R3). (014)
  - AC1 "hola|" + swipe left 2 steps → cursor between "ho" and "la", no space typed · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "space swipe moves cursor"
  - AC2 Cursor at start, swipe left → stays at start · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "stops at text bounds"
  - AC3 Move below touch slop, lift → a space is typed · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "small move is a tap"
  - AC4 Setting off, swipe right on space → cursor unchanged, next language active · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "setting off gives swipe to language switch"
- R2 Delete words by swiping: while its setting is on, sliding left from delete selects whole words before the cursor, one more per step (the selection shows in the field); sliding back right selects fewer; lift deletes the selection; back to the start and lift deletes nothing. A step of this gesture is 18 dp of travel after the system touch slop (its own token; the cursor's stays at 12 dp). A word once selected is dropped only when the finger comes back 8 dp past the point that selected it. Until the first word is selected the touch is still a tap: lifting on the delete key does the single delete of typing/R6 (unless it was already repeating), lifting outside it does nothing, and passing the slop stops the repeat. In an address a step is one part (gestures/R4). While it's off, delete behaves as typing/R6 only. If text is already selected when the swipe starts, the first step covers just that selection and each further step adds one whole word before it; lift deletes what is covered; back to the start and lift, or a cancelled gesture, restores the original selection. (014, 036, 046)
  - AC1 Setting on, "uno dos tres|" + swipe left 2 steps, lift → "uno " · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "deletes selected words"
  - AC2 Setting on, swipe left 2 steps, back to start, lift → text unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "returning cancels"
  - AC3 Setting off (default), swipe left from delete → no word selection; at most the single delete of typing/R6 · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "off by default"
  - AC4 Setting on, "uno dos tres": all selected, 1 or 2 steps, lift → ""; "dos" selected, 1 step → "uno  tres" (both spaces stay), 2 steps → " tres"; "tres" selected, 1 step → "uno dos ", 2 steps → "uno "; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "starting selection is deleted first"
  - AC5 "tres" selected (8–12), without lifting: 1 step → selection 8–12; 2 steps → 4–12; back to 1 step → 8–12; text unchanged throughout · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "selection grows from the starting one"
  - AC6 "dos" selected (4–7), 2 steps, then back to the start and lift, or the gesture cancelled → text unchanged, selection 4–7 · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "returning restores the starting selection"
  - AC7 Setting on, "uno dos tres|" travel past the slop of 17 dp → nothing selected; 18 → "tres"; 35 → "tres"; 36 → "dos tres"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "word step is 18 dp"
  - AC8 At 36 dp (two words), back to 29 → still two; back to 28 → one; back to 11 → still one; back to 10 → none; forward to 36 → two · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "small drift back keeps the word"
  - AC9 Setting on, slide 12 dp past the slop (today, a whole word) and lift on the key → "uno dos tre"; touch near the key's left edge and lift outside it before the first word → text unchanged; hold until it repeats, then slide 12 dp and lift → nothing more deleted after the last repeat · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "short slide is a tap"
  - AC10 Cursor gesture: a step is still 12 dp · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "cursor step unchanged"
  - AC11 At 360 dp, sliding from the middle of delete to the left screen edge → at least 16 words selected · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "sixteen words fit in one slide"
- R3 Settings in the Typing section, one per gesture: "Move cursor with space" (default on) and "Delete words by swiping from delete" (default off). They don't interact: different start keys. Turning "Move cursor with space" off makes space swipes switch language. Both gestures are ignored while touch exploration (TalkBack) is on, so explore-by-touch keeps working. The hint of "Delete words by swiping from delete" says: en "Slide left from delete to select whole words; lift to delete them. Web and email addresses go part by part; keep sliding to take them whole." · es "Desliza a la izquierda desde borrar para seleccionar palabras enteras; al soltar se borran. Las direcciones web y de correo van por partes; sigue deslizando para borrarlas enteras." (014, 037, 046)
  - AC1 Empty store → cursor gesture on, delete gesture off · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "gesture defaults"
  - AC2 es and en enabled, setting off → space swipes switch language at next show; on → they move the cursor; the bottom row is the same in both · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "setting changes the swipe, not the row"
  - AC3 es and en enabled, touch exploration on → both gestures ignored · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "off with touch exploration"
  - AC5 Settings rows at 360 dp, en and es, light and dark · manual: captures in `.evidence/014/`
  - AC6 Hint in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
  - AC7 The row at 360 dp, en and es, light and dark → nothing clipped · manual: captures in `.evidence/046/settings/`
- R4 Addresses by parts: in the delete gesture, when the word before the cursor (or before the text already selected) is an address, each of the first three steps covers one part of it and the fourth covers everything left of it; the next step goes on with the word before. Sliding back undoes the steps in the same order. The selection shows in the field at every step, as with words. (046)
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
