# 047 Numbers on long-press · editing, typing, theme · M

Goal: With the number row off, holding a key of the top letter row types its digit, so one or two numbers don't need the symbols page, and accents stay as easy as today.
Depends on: editing/R2 (005, 029), settings/R4 (008), typing/R10 (019), field-layouts/R1, R5 (007), theme/R1, R6 (002)
Out of scope: anything on the other letter rows (symbols on long-press); the number row itself and its default (off); the long-press delay setting; the pads and the symbols pages; which accents each key has; version bump and release.
Verify: local (needs: KVM emulator)

Today (code and `layouts/*.json`): `e u i o` open a popup with four accents, the acute one first, so hold and lift types é ú í ó; `q w r t y p` have no popup and holding them types the letter. No key shows a hint. The popup opens above the key with its first item over it, but near the right edge it shifts left to fit: for `i` and `o` the finger is then under another accent, and moving more than the touch slop selects it (`o` → ö instead of ó).

## Open questions
- Q1 [NEEDS CLARIFICATION: on the vowels, what does hold and lift type, and where is the digit? (a) recommended: the accent, as today; the digit is second, always right beside it: hold `e` and lift → é, slide one key to the right → 3; è ë ê move one place. `q w r t y p` have only the digit: hold and lift types it; (b) the accent, with the digit last: the other accents keep their place, but the digit is four cells away on `e`; (c) the digit: hold and lift types 3 on `e`, as on the other keys, and é needs a slide, worse for writing in Spanish.]
- Q2 [NEEDS CLARIFICATION: do the keys show their digit? (a) recommended: yes, a small digit in the corner of the ten keys while the number row is off, since otherwise nobody would find it; (b) no, the keys stay as clean as today and only the settings text tells it; (c) a setting to show or hide it, one more row in settings.]
- Q3 [NEEDS CLARIFICATION: does it work in password fields too? (a) recommended: yes: passwords often need a digit, and accents already work there; the popup shows the digit large while you hold, unlike a normal tap, which shows nothing in those fields; (b) no: in passwords digits come only from the number row or the symbols page.]

The requirements are written with (a) in the three.

## Requirements

ADDED editing/R8 Digits on the top letter row: while "Number row" is off (settings/R4), the keys of the first row of letters offer a digit on long-press, in order: `q w e r t y u i o p` → `1 2 3 4 5 6 7 8 9 0`. In a key with alternatives the digit goes second, right after the one that hold and lift types; in a key without them it's the only one. The digit is typed exactly as one from the number row. Works on the letters page of every language and of every field that shows letters (text, email, web, password) and in emoji search, portrait and landscape, with shift on or off. The digits come from the layout data, the first row of the symbols page, so a new language needs no code; a key beyond the last digit gets none. With the number row on: no digits on hold and no hints, as today, emoji search included.
Each of those keys shows its digit as a hint in the top right corner of its plate: digit hint size (theme/R1), secondary text color, never touching the letter (it shrinks first), not drawn while the key is pressed. The hint isn't read by TalkBack.

```
 hold e, lift → é                     hold o, lift → ó
 ┌───┬───┬───┬───┬───┐           ┌───┬───┬───┬───┬───┐
 │[é]│ 3 │ è │ ë │ ê │           │ ô │ ö │ ò │[ó]│ 9 │
 └───┴───┴───┴───┴───┘           └───┴───┴───┴───┴───┘
 ┌──3┐                                       ┌──9┐
 │ e │                                       │ o │
 └───┘                                       └───┘
```

- AC1 es and en, number row off: hold each key of the top row and lift → `1 2 é 4 5 6 ú í ó 0`; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "hold types digits and keeps accents"
- AC2 Hold `e`, `u`, `i`, `o` and slide one key to the right, lift → `3 7 8 9` · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "digit is beside the accent"
- AC3 es and en, items of each key → `e`: é 3 è ë ê; `u`: ú 7 ü ù û; `i`: í 8 ï ì î; `o`: ó 9 ò ö ô; the other six, only their digit; every other key of the page as in the layout file · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "top row gets its digits"
- AC4 Number row on → items as in the layout file, `q` has no popup and holding it types "q", no hints; turned off → digits and hints at the next show · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "digits on hold follow the number row"
- AC5 Text, email, URL and each text password variation → digits on hold; number, phone, date and numeric password pads → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "digits on every field with letters"
- AC6 A layout with 11 keys in its first row → the eleventh has no digit; one without symbols page → none, no crash · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "digits follow the layout data"
- AC7 "hola" + hold `q` → field "hola1" and an empty strip, the same as with the number row's "1"; shift on + hold `q` → "1" and the same shift state as the number row leaves; emoji search, hold `q` → the query gets "1" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "digit on hold is typed like the number row's"
- AC8 Fast typing: `q` pressed and `w` before the delay → "qw", no digit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "rollover before the delay types both keys"
- AC9 Hint at each row pitch, font scale 1.0 and 1.3, lowercase and uppercase, es and en at 360 dp → inside the plate and not touching the letter's bounds; none on the other rows nor on the symbols pages · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DigitHintTest.kt "hint fits beside the letter"
- AC10 Pressed key → hint not drawn · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DigitHintTest.kt "hint hides while pressed"
- AC11 Before and after at 360 dp, light and dark in Lino and Graphite: letters at each height, landscape low, uppercase; popups of `q e u i o p`, text and password fields → hints readable and quiet next to the letters, popups fully on screen · manual: captures in `.evidence/047/before/` (parent commit) and `.evidence/047/after/`

MODIFIED editing/R2 Long-press alternatives: after "at most 5 items per row (more wrap into rows above, the first row next to the key)", adds: "In a popup of one row, the first item is always in the cell above the key; the next ones go to its right and, when there's no more room there, to its left, nearest first. With several rows nothing changes." After the accent sets, adds: "On the top letter row the digit of editing/R8 comes second." Rest unchanged.
- AC1 to AC9 unchanged.
- AC10 Every key with a one-row popup, letters and symbols pages, es and en, number row on and off, at 360 dp → the first item's cell contains the key's center horizontally, and the popup is fully on screen; hold `o` and move past the touch slop without leaving the key → "ó"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "first alternative stays over the key"
- AC11 Five items at 360 dp → one row, each ≥ 32 × 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "accents and digit fit one row"

MODIFIED typing/R10 TalkBack basics: "character keys (letters, digits, symbols) are labeled and announced with one neutral localized word" becomes "character keys (letters, digits, symbols) and the characters of an open long-press popup are labeled and announced with one neutral localized word". Rest unchanged: they are spoken with headphones connected, and the comma's shortcuts keep their names.
- AC1 to AC8 unchanged.
- AC9 Password field (each text variation), long-click action on "e" and on "q" → every item's node and every event says the neutral word and contains neither an accent nor a digit; clicking the second item of "e" types "3"; with headphones, or in a text field → "é", "3"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "password field obscures alternatives"
- AC10 Text field, long-click action on "q" → one node, "1"; clicking it types "1"; the node of "q" is labeled "q", without the hint · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "digits reachable by long click"

MODIFIED theme/R1 Token set: the type list adds "digit hint" (10 sp, follows the font scale up to 1.3×).
- ACs unchanged.

MODIFIED theme/R6 Components: the key plate's states add "with digit hint". Its text pair, secondary text on key, is already checked (theme/R3).
- ACs unchanged; the debug gallery shows it.

MODIFIED settings/R3 Preferences: the "Number row" switch (the table's "Number row always visible") gets a hint: en "Digits above the letters. When off, hold a key of the top letter row to type its digit." · es "Dígitos encima de las letras. Si está desactivada, mantén pulsada una tecla de la primera fila de letras para escribir su dígito." Values and default unchanged.
- AC1 to AC9 unchanged.
- AC13 Hint in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC14 The row at 360 dp, en and es, light and dark → nothing clipped · manual: captures in `.evidence/047/settings/`

## Security
- Shoulder surfing: in password fields the long-press popup shows the held key's characters, as it already does for accents; now also digits (Q3). Goes to `docs/security.md`, Accepted risks, if the owner chooses (a).
- The hints show on every field alike, so they tell nothing about what is typed.
- Eavesdropping: today the alternatives of a password field are read aloud and reach every accessibility service; with digits that would matter more, so this change closes it (typing/R10 AC9). It's the idea `password-alternatives` of the roadmap.
- Nothing new is read, stored or logged.

## Lenses
security ✓ password fields · ui ✓ hint on ten keys, popup arrangement, copy · data ✗ no new setting; bundled layouts unchanged · performance ✗ hint sizes computed with the labels, nothing allocated while drawing; numbers in 016 · ops ✗ · testing ✓

## Assumptions
- No setting to turn it off: it replaces nothing on six keys that did nothing on hold, and the "Number row" setting already decides between both ways.
- Holding `q w r t y p` longer than the long-press delay typed the letter and now types the digit. Slow typists can set the delay to "long" (500 ms).
- The order and place of the popup's items change for `i` and `o` also with the number row on, so the accent is always in the same place: over the key. `u` keeps today's place without the digit. The period's popup (two rows) doesn't change.
- settings/R3 AC10 to AC12 are left to 048, whose spec uses those ids.
- The hint takes the top right corner, the usual place in other keyboards.
- Emoji search: today long-press alternatives reach the app's field instead of the query (read in the code, 049); R8 AC7 needs that fixed here, and 049 keeps the regression test.
- Autocorrect and learning: a digit ends the word as one from the number row does.
- The roadmap idea `password-alternatives` is done here: its line leaves `## Ideas` when this spec's row is added.
- ui: screens, forms, navigation → none new. Dense surfaces → at most 5 items in one row (188 dp of 360). Motion → none, as today. Accessibility → common mode; the hint isn't the only way to learn it: the settings text says it too.
- testing: Robolectric for items, placement, hints and nodes; emulator for the captures.

## Plan
1. Capture the before set on the parent commit.
2. `layout/FieldLayouts.kt`: with the number row off, the first letters row gets the digits of the symbols page's first row as second alternative and as the key's hint (`Key` gets a `hint`); cached per variant like the number row.
3. `ime/LongPress.kt`: one-row popups place the first item over the key.
4. `theme/Tokens.kt`, `PaintSet.kt`, `KeyboardPainter.kt`, `ime/KeyboardView.kt`: the hint's size, paint and drawing; the debug gallery.
5. `ime/KeyboardAccessibility.kt`: alternatives obscured as the keys are.
6. `settings/SettingsScreen.kt`, strings in en and es.
7. Docs: `docs/layouts.md`, `docs/design-system.md` (type, key plate, long-press popup), `docs/product.md` (long-press), `docs/security.md`, `docs/decisions.md` (row with the answers to Q1–Q3).
- Tests: as listed; "lift commits preselected alternative" and the other tests that list a vowel's items are updated.
- Risks: `KeyNeighbours` and the symbols pages must keep reading the layout without digits; the hint on narrow plates (30 dp) with the font scale at 1.3×: AC9.

## Result
