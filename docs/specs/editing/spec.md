# editing

- R1 Symbols layer: a `?123` key in the letters bottom row opens symbols page 1 (digits row, common punctuation and the currency key, editing/R5); a `=\<` key opens page 2 (other symbols and the other currencies); `ABC` returns to letters, and so does typing as editing/R7 says. Both pages are the same in es and en: page 1's third row is `=\<` `*` `"` `'` `:` `;` `!` `?` ⌫, with `¡` and `¿` on long-press of `!` and `?` (no dedicated `¿` `¡` keys); page 2's third row is `?123` `_` `©` `®` `™` `✓` `[` `]` ⌫. No symbol appears on both pages, except that with the number row on page 1 also shows page 2's first row (typing/R15). Pages are layout data per language. The bottom row of both pages is typing/R16. (029, 037, 040, 050)
  - AC1 `?123`, "1", `ABC`, "a" → "1a" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SymbolsLayerTest.kt "symbols layer round trip"
  - AC2 es page 1 → no key outputs "¿" or "¡"; "?" long-press offers "¿" and "!" offers "¡" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "es symbols page has spanish marks"
  - AC3 es and en, pages 1 and 2 → same rows key by key · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "symbol pages match across languages"
  - AC4 es and en, each test region of editing/R5 → no character output on both symbol pages once currencies are resolved · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "no symbol on both symbol pages"
  - AC5 es page 1 at 360 dp, light and dark; holding "?" → popup "¿" · manual: captures in `.evidence/029/`
  - AC6 Number row on: `?123`, "~", "×", "7" → "~×7" without opening page 2; `=\<`, "1", "=" → "1=" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SymbolsLayerTest.kt "symbols with the number row"
- R2 Long-press alternatives: holding a key for the long-press delay (default normal, 300 ms) opens a popup with the key's alternatives from the layout data, first one preselected, at most 5 items per row (more wrap into rows above, the first row next to the key); in a popup of one row the first item is always in the cell above the key, the next ones to its right and, when there's no more room there, to its left, nearest first; with several rows nothing changes; sliding selects; lift commits the selected one; lift outside the popup commits nothing. es and en share the accent sets (á à ä â, é è ë ê, í ï ì î, ó ò ö ô, ú ü ù û, ñ, ç); on the top letter row the digit of editing/R8 joins them, second or first as its setting says; and the punctuation sets: period → ; : ! ? ' " - … (no comma), on the letters and symbol pages; "?" → ¿; "!" → ¡. The long-press of the comma, and of the `@` or `/` key that replaces it in email and URL fields (field-layouts/R4), is editing/R6. (029, 037, 047)
  - AC1 Hold "e", lift → "é" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "lift commits preselected alternative"
  - AC2 Hold "u", slide to "ü", lift → "ü" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "slide selects alternative"
  - AC3 Hold "e", slide out of the popup, lift → nothing committed · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "lift outside cancels"
  - AC4 TalkBack: long-click action on the "e" node → alternatives exposed as labeled nodes; clicking "é" commits it · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "alternatives reachable by long click"
  - AC5 Long-press popup at 360 dp, light and dark, a key at each screen edge → fully visible · manual: captures in `.evidence/005/`
  - AC6 Alternatives that don't fit one row at 360 dp (e.g. the period's) → the popup wraps into rows, each item ≥ 32 × 48 dp, fully on screen; sliding selects across rows · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "long popup wraps into rows"
  - AC7 Hold "." (8 alternatives) at 360 dp → 2 rows of 5 and 3, the row of 5 next to the key, fully on screen · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "popup rows hold at most five items"
  - AC8 Every "." key on the letters and symbol pages, es and en → alternatives exactly `; : ! ? ' " - …` · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "period popup on every page"
  - AC9 Email and URL fields → the "@" or "/" key in the comma's place offers no characters on hold, only the shortcuts of R6 · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "email and url key offers the shortcuts"
  - AC10 Every key with a one-row popup, letters and symbols pages, es and en, number row on and off, at 360 dp → the first item's cell contains the key's center horizontally, and the popup is fully on screen; hold `o` and move past the touch slop without leaving the key → "ó"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "first alternative stays over the key"
  - AC11 Five items at 360 dp → one row, each ≥ 32 × 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "accents and digit fit one row"
- R3 Auto-capitalization (default on): shift turns on automatically where the field's input type asks for it (`InputConnection.getCursorCapsMode` with the field's caps flags): at field start and after sentence end for sentence caps, after spaces for word caps, always for character caps. Fields without caps flags never auto-capitalize. A manual shift tap overrides it for the next letter. (005)
  - AC1 Sentence-caps field, empty → shift on; type "hola. " → shift on again · test: app/src/test/kotlin/io/github/acdc14/lino/ime/AutoCapsTest.kt "sentence caps"
  - AC2 Field without caps flags → shift stays off at start · test: app/src/test/kotlin/io/github/acdc14/lino/ime/AutoCapsTest.kt "no caps flag no auto caps"
  - AC3 Auto shift on, user taps shift → next letter lowercase · test: app/src/test/kotlin/io/github/acdc14/lino/ime/AutoCapsTest.kt "manual shift overrides"
- R4 Double space → period (default on): a second space within the system double-tap timeout, right after a letter or digit, replaces the first space with ". " and auto-capitalization re-evaluates. Never in password, email, URL, number or phone fields. (005)
  - AC1 "hola" + space + space → "hola. " and shift on (sentence-caps field) · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "double space inserts period"
  - AC2 Second space after the timeout (injected clock) → "hola  " · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "slow double space does nothing"
  - AC3 "hola." + space + space → no extra period · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "no period after punctuation"
  - AC4 Email field → "a" + space + space → "a  " · test: app/src/test/kotlin/io/github/acdc14/lino/ime/DoubleSpaceTest.kt "off in email fields"
- R5 Currency key: symbols page 1 has one currency key (layout key type `currency`) showing the main currency of the device region: `€` for euro-area regions, `£` for GB, `$` for every other or unknown region. Its long-press offers the other currencies of `$ € £ ¥` in that order, main one excluded. Page 2's currency row has three `currency` keys showing those same others in the same order, then `¢`, so no currency repeats across the pages. The region is the first system locale's country (not the keyboard language nor the app's UI language), read each time the keyboard is shown; the region→currency table is a bundled data file (adding a region needs no code); the locale comes through an injected provider so tests set it. Same in es and en. (029)
  - AC1 Region es-MX → page 1 key "$", long-press "€ £ ¥"; page 2 "€ £ ¥ ¢" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "mexico uses dollar"
  - AC2 Region es-ES → "€", long-press "$ £ ¥"; page 2 "$ £ ¥ ¢" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "spain uses euro"
  - AC3 Region en-GB → "£", long-press "$ € ¥"; page 2 "$ € ¥ ¢" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "great britain uses pound"
  - AC4 Region en-US → "$" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "united states uses dollar"
  - AC5 No region, an unknown code ("ZZ") or a malformed locale → "$", no crash · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "unknown region uses dollar"
  - AC6 Keyboard language es with region en-GB → "£" (region wins, not the language) · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "region not keyboard language decides"
  - AC7 System locale changed from es-ES to es-MX between two shows → second show draws "$" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "currency follows region on show"
  - AC8 Layout with a `currency` key on the letters page, or an invalid currency table file → layout rejected and en used / table falls back to "$ everywhere", logged · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "currency key and table are validated"
  - AC9 TalkBack: the currency key reads its symbol's name (e.g. "Euro") in the UI language · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "currency key is labeled"
- R6 Comma shortcuts: long-press on the bottom row's comma, on letters and both symbols pages, or on the `@` or `/` key in its place, opens a popup of shortcuts, not characters, with the long-press popup's look and interaction (editing/R2: first item preselected, slide to select, lift runs it, lift outside does nothing). Items, in order: "Switch language" (the `language` icon) switches to the next language, present whenever more than one language is enabled; "Lino settings" (the `settings` icon) opens the settings activity (settings/R1) and leaves the field as it is, absent while the device is locked (keyguard). Nothing is ever inserted into the field. Switching keeps the page shown. The shortcuts are layout data, so a new language needs no code. Allowed in password fields. Each item has a TalkBack label in en and es and is reachable by the long-click action. In the style screen's test field, "Lino settings" is offered as anywhere else, but choosing it stays on that screen and opens nothing. (029, 037, 054)
  - AC1 es and en enabled, cursor gesture on and off: hold "," → popup "Switch language", "Lino settings"; lift without moving → next language, field text unchanged, no activity started · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "switch language comes first"
  - AC2 Slide to "Lino settings", lift → settings activity started (explicit intent to the app's own activity), field text and language unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "settings shortcut opens settings"
  - AC3 One language enabled → popup with "Lino settings" only · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "single language has no switch item"
  - AC4 Hold ",", lift outside the popup → nothing runs, nothing inserted; short tap on "," → "," as today · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "comma tap and cancel unchanged"
  - AC5 Password field → same items; device locked → "Switch language" only, and with one language the key has no popup and a hold types its character · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "settings shortcut hidden while locked"
  - AC6 Comma on symbols and symbols2, "@" in email, "/" in URL → same popup; switching from symbols stays on symbols; tap still types "," "@" "/" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "same menu on every page and field"
  - AC7 Layout with an unknown shortcut id → layout rejected, en used · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "unknown shortcut is rejected"
  - AC8 TalkBack: long-click action on the comma's node → items as labeled nodes, in that order; clicking one runs it; labels exist in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "comma shortcuts reachable by long click"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
  - AC9 Popup open at 360 dp, light and dark, es and en, on letters, plus symbols and email in one theme → items ≥ 48 × 48 dp, fully on screen, "Switch language" first and preselected · manual: captures in `.evidence/037/before/` and `.evidence/037/after/`
  - AC10 Autocorrect has just replaced a word, switch from the menu, delete → one character deleted, the correction is not undone (as the language key did); fails on the parent commit with the cursor gesture off · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "switching from the menu ends the pending undo"
  - AC11 Test field with unsaved changes, hold the comma, choose "Lino settings" → same screen, same changes, no activity started; in another app's field → settings open · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TemporaryStyleTest.kt "settings shortcut stays on the style screen"
- R7 Back to letters: with the setting "Return to letters after a symbol" on (Typing section, on by default), both symbols pages go back to the letters page:

| Last character typed on a symbols page | Returns |
|---|---|
| `¿`, `¡`, `'` | at once |
| a digit | never by itself: a space stays on the page |
| an operator (`+` `-` `×` `÷` `*` `/` `=`) after a digit, with or without spaces between them | never by itself, like a digit |
| any other character | when the next space is typed |

Typing from a key or from a long-press popup counts the same. Moving between the two symbols pages keeps the last character; deleting forgets it, and so does a space, except that a digit still counts for the operator after it ("5 + "): a space with nothing typed before it on the page stays. Only what is typed on the symbols pages counts, their number row included; digits typed on the letters page don't. Enter changes nothing. The space is typed as always, double space included. Applies in every field with letters and symbols pages (text, email, URL, password); the pads and emoji search keep their page. The keyboard's height and the bottom row don't move (typing/R15, R16). With touch exploration on, the automatic return is announced as "Letters". Off: only `ABC`, the emoji panel and a new field return, as before. (040, 050)
  - AC1 Setting on, each of the two symbols pages where the character exists: hold "?" and lift ("¿"), hold "!" ("¡"), tap "'", and "'" from the period's popup → typed, and letters shown at once; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "opening marks and apostrophe return at once"
  - AC2 Typed alone, every other non-digit character of both pages and their popups, currencies included → page kept; then space → typed, letters shown · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "other symbols return on space"
  - AC3 "5" + space → stays; then "€" + space → letters, field "5 € "; "3.5" + space → stays; "10%" + space → letters; "5 + 3 = " and "5+3 " → stays at every step; "- " alone and "5 € - " → letters · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "digits stay on symbols"
  - AC4 Open symbols and tap space → stays; "?", delete, space → stays; "€" on page 2, `?123`, space → letters; "?" + Enter → stays · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "only the last symbol counts"
  - AC5 "don", symbols, "'", "t" → "don't" as one word: the strip's typed word is "don't" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "apostrophe continues the word"
  - AC6 Setting off, the cases of AC1 and AC2 → page kept · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "off keeps the page"
  - AC7 Phone pad's symbols page: "/" → page kept; emoji search on the symbols page: "'" and "?" + space → page kept, the query gets them · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "pads and emoji search keep their page"
  - AC8 Touch exploration on, "¿" → "Letters" announced once; off → nothing announced · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "automatic return is announced"
  - AC9 Number row on and off, portrait and landscape: "?" + space → keyboard height and insets unchanged, space key in the same place · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "automatic return keeps height and insets"
  - AC10 Recording at 360 dp, light: "hola, ¿qué tal? 5 € y 10" typed with the pages returning by themselves → no flicker, nothing moves but the keys' labels · manual: `.evidence/040/`
  - AC11 Number row on: on page 2 "5 × 3 = " and on page 1 "5 + 3 " → page kept at every step; "5" typed on the letters, then `?123`, "+", space → letters, as today; "~" + space on page 1 → letters · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "number row digits on symbols count"

- R8 Digits on the top letter row: while "Number row" is off (settings/R4), the keys of the first row of letters offer a digit on long-press, in order: `q w e r t y u i o p` → `1 2 3 4 5 6 7 8 9 0`. In a key with alternatives, the setting "First on long-press" (settings/R3) decides: accents (default), the digit goes second, right after the first accent; numbers, the digit goes first and the accents follow in their order. In a key without alternatives the digit is the only one, whatever the setting. Keys outside that row don't change. The digit is typed exactly as one from the number row. Works on the letters page of every language and of every field that shows letters (text, email, web, password) and in emoji search, portrait and landscape, with shift on or off. The digits come from the layout data, the first row of the symbols page, so a new language needs no code; a key beyond the last digit gets none. With the number row on: no digits on hold, as today, emoji search included.
  - AC1 es and en, number row off: hold each key of the top row and lift → `1 2 é 4 5 6 ú í ó 0`; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "hold types digits and keeps accents"
  - AC2 Hold `e`, `u`, `i`, `o` and slide one key to the right, lift → `3 7 8 9` · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "digit is beside the accent"
  - AC3 es and en, items of each key → `e`: é 3 è ë ê; `u`: ú 7 ü ù û; `i`: í 8 ï ì î; `o`: ó 9 ò ö ô; the other six, only their digit; every other key of the page as in the layout file · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "top row gets its digits"
  - AC4 Number row on → items as in the layout file, `q` has no popup and holding it types "q"; turned off → digits at the next show · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "digits on hold follow the number row"
  - AC5 Text, email, URL and each text password variation → digits on hold; number, phone, date and numeric password pads → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "digits on every field with letters"
  - AC6 A layout with 11 keys in its first row → the eleventh has no digit; one without symbols page → none, no crash · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "digits follow the layout data"
  - AC7 "hola" + hold `q` → field "hola1" and an empty strip, the same as with the number row's "1"; shift on + hold `q` → "1" and the same shift state as the number row leaves; emoji search, hold `q` → the query gets "1" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "digit on hold is typed like the number row's"
  - AC8 Fast typing: `q` pressed and `w` before the delay → "qw", no digit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "rollover before the delay types both keys"
  - AC9 Numbers first: items → `e`: 3 é è ë ê; `u`: 7 ú ü ù û; `i`: 8 í ï ì î; `o`: 9 ó ò ö ô; hold and lift the ten keys → `1 2 3 4 5 6 7 8 9 0`; slide one key to the right on `e u i o` → `é ú í ó`; `a c n` and the period as with accents first · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "numbers first swaps digit and accent"
  - AC10 Number row on with numbers first → items as in the layout file, the accent first · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "numbers first only without the number row"

- R9 Key hints: every key that offers something on long-press shows one hint in the top right corner of its plate, always what hold and lift does:
- With alternatives: the first one, the one preselected in the popup (editing/R2), following shift like the popup (é, É). On the top letter row it follows "First on long-press" by itself: `e` shows é, or 3 with numbers first.
- With the shortcuts menu (editing/R6): "…", since nothing is typed. No hint while the menu has nothing to offer (one language and the device locked); decided when the keyboard is shown.
- Any other key: none. Space and delete, which do something when held but have no popup, show none either.
On every page and layout, pads and emoji search included, portrait and landscape, with the number row on or off; shown unless the setting "Key hints" is off (settings/R3); then no key shows one, labels take the size they have without hints, and holding works the same.
Drawn in the key hint size (theme/R1) and the secondary text color. A hint that is neither a letter, a digit nor a currency sign ('…', ';', '+', '¡', '¿') is drawn in bold at 1.4 times that size, on the same baseline. When a hint would touch a label, these give up their extra size first; then the rule below applies. Hints sit 2 dp inside the plate's edges, never touching the key's own label: the hint shrinks first, down to a text size of 8 dp, then the label. Not drawn while the key is pressed. Not read by TalkBack, which already announces the long-press action. (053, 054)

| Page | Hints |
|---|---|
| Letters, number row off | `q`1 `w`2 `e`é `r`4 `t`5 `y`6 `u`ú `i`í `o`ó `p`0 · `a`á `c`ç `n`ñ · `,`… `.`; |
| The same, numbers first | `e`3 `u`7 `i`8 `o`9; the rest the same |
| Letters, number row on, whatever the setting | `e`é `u`ú `i`í `o`ó · `a`á `c`ç `n`ñ · `,`… `.`; |
| Email, web | as the letters, with "…" on `@` or `/` |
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

  - AC1 es and en, every field kind, page and pad, number row on and off, accents and numbers first → exactly the table's hints, none on any other key · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "every key with a popup shows its hint"
  - AC2 Each key with a hint that is a character: hold and lift without moving → types exactly its hint, with shift off and on, accents and numbers first · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "the hint is what holding types"
  - AC3 Regions es-MX, es-ES and en-GB → the currency key shows "€", "$", "$" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "currency hint follows the region"
  - AC4 One language: comma shows "…"; also locked → none; unlocked at the next show → "…" again · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "menu hint follows the menu"
  - AC5 Every page at each row pitch, font scale 1.0 and 1.3, shift off and on, es and en, at widths of 360 and 328 dp (plates of 30 and 26.8 dp, the narrowest with 048's margins) → the hint's bounds inside the plate and not touching the label's, text size ≥ 8 dp; punctuation hints included · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "hint fits beside the label"
  - AC6 Pressed key → no hint drawn; lifted → drawn again · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "hint hides while pressed"
  - AC7 TalkBack: labels of the keys with hints → the same as without them · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "hints are not read"
  - AC8 Before and after at 360 dp, light and dark in Lino and Graphite, es: letters with the number row off and on, shift on, low and high, landscape; symbols 1 and 2; email, password, phone pad; popups of `q e u i o p`; letters at 328 dp; and, with numbers first, the letters and the popups of `e` and `o` → hints readable and quieter than the letters, popups fully on screen · manual: captures in `.evidence/047/before/` (parent commit) and `.evidence/047/after/`
  - AC9 360 dp, font scale 1.0 → "…", ";" and "+" at 14 sp in bold; "é", "1" and "€" at 10 sp, regular; one baseline per page · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "punctuation hints are larger"
  - AC10 Before and after at 360 dp, light and dark, in Lino and Graphite: letters, symbols 1, phone pad → the three hints readable at a glance and still quieter than the labels · manual: captures in `.evidence/053/before/` (parent commit) and `.evidence/053/after/`
  - AC11 Off, every page and pad → no hint drawn, label sizes as without hints, and hold and lift types the same as with it on · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "hints can be hidden"

<!--
Living truth for one capability, in docs/specs/<capability>/spec.md.
The tracker applies each done change's delta here. Ids never change or get reused;
(NNN) is the change that introduced or last modified the requirement.
-->
