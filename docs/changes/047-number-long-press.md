# 047 Numbers on long-press and key hints · editing, typing, theme · M

Goal: With the number row off, holding a key of the top letter row types its digit, so one or two numbers don't need the symbols page, and accents stay as easy as today; every key with something on long-press shows in its corner what holding it types.
Depends on: editing/R2, R5, R6 (005, 029, 037), settings/R4 (008), typing/R10 (019), field-layouts/R1, R3, R5 (007), theme/R1, R6 (002)
Out of scope: new alternatives on any other key (symbols on the other letter rows); the number row itself and its default (off); the long-press delay setting; which accents each key has; version bump and release.
Verify: local (needs: KVM emulator)

Today (code and `layouts/*.json`): `e u i o` open a popup with four accents, the acute one first, so hold and lift types é ú í ó; `q w r t y p` have no popup and holding them types the letter. `a c n`, the period, the main currency, `!`, `?` and the phone pad's `0` also have alternatives, and the comma (or `@` `/` in its place) a menu of shortcuts; no key shows it, so it is found by chance. The popup opens above the key with its first item over it, but near the right edge it shifts left to fit: for `i` and `o` the finger is then under another accent, and moving more than the touch slop selects it (`o` → ö instead of ó).

## Open questions
Answered by the owner (session 2026-12-20): on the vowels hold and lift types the accent, with the digit right beside it; it works in password fields too; hints yes, and on every key with something on long-press, not only the ten digits.

Their objection to the first version: a "3" in the corner of `e` says that holding types 3, and it types é. Other keyboards (researched 2026-12-20): HeliBoard has that same mismatch by default, and an optional "…" on keys with a popup of functions; FlorisBoard's next version shows each key's default long-press; Gboard describes the corner as what holding types.

- Q1 [NEEDS CLARIFICATION: what does the corner of a key show? (a) recommended: one hint per key, always what hold and lift types: `q` → 1, `e` → é, `a` → á, `.` → ;, `$` → €, and "…" on the comma, whose hold opens a menu and types nothing; the digit of `e u i o` is seen when the popup opens, right beside the accent; (b) the same, plus the digit in the opposite corner on `e u i o` while the number row is off: all ten digits in sight, but two marks on four keys; (c) digits only, on the ten keys of the top row, as first written: the cleanest, but `e` shows 3 and types é, and the other keys stay without a hint.]

The requirements are written with (a).

## Requirements

ADDED editing/R8 Digits on the top letter row: while "Number row" is off (settings/R4), the keys of the first row of letters offer a digit on long-press, in order: `q w e r t y u i o p` → `1 2 3 4 5 6 7 8 9 0`. In a key with alternatives the digit goes second, right after the one that hold and lift types; in a key without them it's the only one. The digit is typed exactly as one from the number row. Works on the letters page of every language and of every field that shows letters (text, email, web, password) and in emoji search, portrait and landscape, with shift on or off. The digits come from the layout data, the first row of the symbols page, so a new language needs no code; a key beyond the last digit gets none. With the number row on: no digits on hold, as today, emoji search included.

- AC1 es and en, number row off: hold each key of the top row and lift → `1 2 é 4 5 6 ú í ó 0`; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "hold types digits and keeps accents"
- AC2 Hold `e`, `u`, `i`, `o` and slide one key to the right, lift → `3 7 8 9` · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "digit is beside the accent"
- AC3 es and en, items of each key → `e`: é 3 è ë ê; `u`: ú 7 ü ù û; `i`: í 8 ï ì î; `o`: ó 9 ò ö ô; the other six, only their digit; every other key of the page as in the layout file · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "top row gets its digits"
- AC4 Number row on → items as in the layout file, `q` has no popup and holding it types "q"; turned off → digits at the next show · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "digits on hold follow the number row"
- AC5 Text, email, URL and each text password variation → digits on hold; number, phone, date and numeric password pads → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "digits on every field with letters"
- AC6 A layout with 11 keys in its first row → the eleventh has no digit; one without symbols page → none, no crash · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "digits follow the layout data"
- AC7 "hola" + hold `q` → field "hola1" and an empty strip, the same as with the number row's "1"; shift on + hold `q` → "1" and the same shift state as the number row leaves; emoji search, hold `q` → the query gets "1" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "digit on hold is typed like the number row's"
- AC8 Fast typing: `q` pressed and `w` before the delay → "qw", no digit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "rollover before the delay types both keys"

ADDED editing/R9 Key hints: every key that offers something on long-press shows one hint in the top right corner of its plate, always what hold and lift does:
- With alternatives: the first one, the one preselected in the popup (editing/R2), following shift like the popup (é, É).
- With the shortcuts menu (editing/R6): "…", since nothing is typed. No hint while the menu has nothing to offer (one language and the device locked); decided when the keyboard is shown.
- Any other key: none. Space and delete, which do something when held but have no popup, show none either.
On every page and layout, pads and emoji search included, portrait and landscape, with the number row on or off; no setting.
Drawn in the key hint size (theme/R1) and the secondary text color, 2 dp inside the plate's edges, never touching the key's own label: the hint shrinks first, down to a text size of 8 dp, then the label. Not drawn while the key is pressed. Not read by TalkBack, which already announces the long-press action.

| Page | Hints |
|---|---|
| Letters, number row off | `q`1 `w`2 `e`é `r`4 `t`5 `y`6 `u`ú `i`í `o`ó `p`0 · `a`á `c`ç `n`ñ · `,`… `.`; |
| Letters, number row on | `e`é `u`ú `i`í `o`ó · `a`á `c`ç `n`ñ · `,`… `.`; |
| Email, web | the same, with "…" on `@` or `/` |
| Symbols 1 | main currency: the first of the others (`$` → €) · `!`¡ `?`¿ · `,`… `.`; |
| Symbols 2 | `,`… `.`; |
| Phone pad, both pages | `0`+ |

```
 hold e, lift → é                     hold o, lift → ó
 ┌───┬───┬───┬───┬───┐           ┌───┬───┬───┬───┬───┐
 │[é]│ 3 │ è │ ë │ ê │           │ ô │ ö │ ò │[ó]│ 9 │
 └───┴───┴───┴───┴───┘           └───┴───┴───┴───┴───┘

 ┌──1┐┌──2┐┌──é┐┌──4┐┌──5┐┌──6┐┌──ú┐┌──í┐┌──ó┐┌──0┐
 │ q ││ w ││ e ││ r ││ t ││ y ││ u ││ i ││ o ││ p │
 └───┘└───┘└───┘└───┘└───┘└───┘└───┘└───┘└───┘└───┘
   ┌──á┐┌───┐┌───┐   ...        ┌──…┐        ┌──;┐
   │ a ││ s ││ d │              │ , │        │ . │
   └───┘└───┘└───┘              └───┘        └───┘
```

- AC1 es and en, every field kind, page and pad, number row on and off → exactly the table's hints, none on any other key · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "every key with a popup shows its hint"
- AC2 Each key with a hint that is a character: hold and lift without moving → types exactly its hint, with shift off and on · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "the hint is what holding types"
- AC3 Regions es-MX, es-ES and en-GB → the currency key shows "€", "$", "$" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "currency hint follows the region"
- AC4 One language: comma shows "…"; also locked → none; unlocked at the next show → "…" again · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "menu hint follows the menu"
- AC5 Every page at each row pitch, font scale 1.0 and 1.3, shift off and on, es and en, at widths of 360 and 328 dp (plates of 30 and 26.8 dp, the narrowest with 048's margins) → the hint's bounds inside the plate and not touching the label's, text size ≥ 8 dp · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "hint fits beside the label"
- AC6 Pressed key → no hint drawn; lifted → drawn again · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "hint hides while pressed"
- AC7 TalkBack: labels of the keys with hints → the same as without them · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "hints are not read"
- AC8 Before and after at 360 dp, light and dark in Lino and Graphite, es: letters with the number row off and on, shift on, low and high, landscape; symbols 1 and 2; email, password, phone pad; popups of `q e u i o p`; and letters at 328 dp → hints readable and quieter than the letters, popups fully on screen · manual: captures in `.evidence/047/before/` (parent commit) and `.evidence/047/after/`

MODIFIED editing/R2 Long-press alternatives: after "at most 5 items per row (more wrap into rows above, the first row next to the key)", adds: "In a popup of one row, the first item is always in the cell above the key; the next ones go to its right and, when there's no more room there, to its left, nearest first. With several rows nothing changes." After the accent sets, adds: "On the top letter row the digit of editing/R8 comes second." Rest unchanged.
- AC1 to AC9 unchanged.
- AC10 Every key with a one-row popup, letters and symbols pages, es and en, number row on and off, at 360 dp → the first item's cell contains the key's center horizontally, and the popup is fully on screen; hold `o` and move past the touch slop without leaving the key → "ó"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "first alternative stays over the key"
- AC11 Five items at 360 dp → one row, each ≥ 32 × 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "accents and digit fit one row"

MODIFIED typing/R10 TalkBack basics: "character keys (letters, digits, symbols) are labeled and announced with one neutral localized word" becomes "character keys (letters, digits, symbols) and the characters of an open long-press popup are labeled and announced with one neutral localized word". Rest unchanged: they are spoken with headphones connected, and the comma's shortcuts keep their names.
- AC1 to AC8 unchanged.
- AC9 Password field (each text variation), long-click action on "e" and on "q" → every item's node and every event says the neutral word and contains neither an accent nor a digit; clicking the second item of "e" types "3"; with headphones, or in a text field → "é", "3"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "password field obscures alternatives"
- AC10 Text field, long-click action on "q" → one node, "1"; clicking it types "1"; the node of "q" is labeled "q" · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "digits reachable by long click"

MODIFIED theme/R1 Token set: the type list adds "key hint" (10 sp, follows the font scale up to 1.3×; shrinks to fit, editing/R9).
- ACs unchanged.

MODIFIED theme/R6 Components: the key plate adds "with key hint (editing/R9)". Its text pair, secondary text on key, is already checked (theme/R3).
- ACs unchanged; the debug gallery shows it.

MODIFIED settings/R3 Preferences: the "Number row" switch (the table's "Number row always visible") gets a hint: en "Digits above the letters. When off, hold a key of the top letter row for its digit; on keys with accents it's beside the accent." · es "Dígitos encima de las letras. Si está desactivada, mantén pulsada una tecla de la primera fila de letras para escribir su dígito; en las que tienen acentos está junto al acento." Values and default unchanged.
- AC1 to AC9 unchanged.
- AC10 Hint in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC11 The row at 360 dp, en and es, light and dark → nothing clipped · manual: captures in `.evidence/047/settings/`

## Security
- Shoulder surfing: in password fields the long-press popup shows the held key's characters, as it already does for accents; now also digits. Accepted by the owner (session 2026-12-20); recorded in `docs/security.md`, Accepted risks.
- The hints are the same whatever is typed. Only the pressed key's hides, and that key already shows its pressed state.
- Eavesdropping: today the alternatives of a password field are read aloud and reach every accessibility service; with digits that would matter more, so this change closes it (typing/R10 AC9). It's the idea `password-alternatives` of the roadmap.
- Nothing new is read, stored or logged.

## Lenses
security ✓ password fields · ui ✓ a hint on every key with a popup, popup arrangement, copy · data ✗ no new setting; bundled layouts unchanged · performance ✗ hint texts (both cases) and sizes computed with the labels, nothing allocated while drawing; numbers in 016 · ops ✗ · testing ✓

## Assumptions
- No setting for the digits or the hints. The digits replace nothing on six keys that did nothing on hold, and the "Number row" setting already decides between both ways.
- Holding `q w r t y p` longer than the long-press delay typed the letter and now types the digit. Slow typists can set the delay to "long" (500 ms).
- The order and place of the popup's items change for `i` and `o` also with the number row on, so the accent is always in the same place: over the key. `u` keeps today's place without the digit. The period's popup (two rows) doesn't change.
- The hint takes the top right corner, the usual place in other keyboards.
- Space (holding opens the system's keyboard picker) and delete (repeats) have no hint: the owner's list doesn't have them, space already carries the language's name, and repeating delete is expected.
- The period's hint is ";", its first alternative today; changing that order is not asked.
- Emoji search: today long-press alternatives reach the app's field instead of the query (reproduced, 049); R8 AC7 needs that fixed here, and 049 keeps the regression test.
- Autocorrect and learning: a digit ends the word as one from the number row does.
- The roadmap idea `password-alternatives` is done here: its line leaves `## Ideas` when this spec's row is added.
- ui: screens, forms, navigation → none new. Dense surfaces → at most 5 items in one row (188 dp of 360). Motion → none, as today. Accessibility → common mode; the settings text also tells where the digits are.
- testing: Robolectric for items, placement, hints and nodes; emulator for the captures.

## Plan
1. Capture the before set on the parent commit.
2. `layout/FieldLayouts.kt`: with the number row off, the first letters row gets the digits of the symbols page's first row as second alternative, or the only one; cached per variant like the number row.
3. `ime/LongPress.kt`: one-row popups place the first item over the key.
4. `theme/Tokens.kt`, `PaintSet.kt`, `KeyboardPainter.kt`, `ime/KeyboardView.kt`: the hint, derived from the key's popup (not layout data), its size, paint and drawing; the debug gallery.
5. `ime/KeyboardAccessibility.kt`: alternatives obscured as the keys are.
6. `settings/SettingsScreen.kt`, strings in en and es.
7. Docs: `docs/layouts.md`, `docs/design-system.md` (type: key hint; key plate: the hint and its rule; long-press popup: first item over the key), `docs/product.md` (long-press), `docs/security.md` (accepted risk: digits in the popup of password fields), `docs/decisions.md` (row with the owner's answers).
- Tests: as listed; "lift commits preselected alternative" and the other tests that list a vowel's items are updated.
- Risks: `KeyNeighbours` and the symbols pages must keep reading the layout without digits; the hint on narrow plates with the font scale at 1.3×, above all "É" and "Ñ" (R9 AC5); a busier keyboard than the clean look of today: the owner judges it in the captures.

## Result
