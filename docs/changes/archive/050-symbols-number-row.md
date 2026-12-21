# 050 Symbols with the number row · typing, editing, theme, settings · S

Goal: With the number row on, the digits stay in their row on the symbols pages too, and the first page offers ten more symbols in the space that is empty today.
Depends on: typing/R15 (031, 041), editing/R1, R5, R7 (029, 040), theme/R9 (025, 041), settings/R4 (008), emoji/R3 (049). Build order: after 049 (search without the number row) and 048 (margins)
Out of scope: anything with the number row off; the letters page; the pads; which symbols exist or their long-press; recent or most used symbols; a symbol search; a setting for it; version bump and release.
Verify: local (needs: KVM emulator)

Today, with the number row on, both symbols pages leave its 44 dp empty at the top (typing/R15). Page 1's first row is the digits, at the height of a letters row, so they move down from where the letters show them; page 2 has no digits.

Other keyboards, read in their code (behavior only, nothing copied): HeliBoard (GPL) keeps the digits in the number row on its symbols pages and gives the freed row to more symbols; FlorisBoard keeps the keyboard's height too.

Owner's choice (session 2026-12-20): the digits stay fixed and the freed row shows more symbols. Rejected: a row of recent symbols (they would change place, and Lino would have to store them); leaving it empty.

## Requirements

Rows from top to bottom with the number row on (bottom row: typing/R16, unchanged):

| Row | Letters | Symbols page 1 | Symbols page 2 |
|---|---|---|---|
| Number row, 44 dp | 1 2 3 4 5 6 7 8 9 0 | 1 2 3 4 5 6 7 8 9 0 (today empty) | 1 2 3 4 5 6 7 8 9 0 (today empty) |
| 1 | q w e … | ~ ` \| • √ ÷ × § < > (today the digits) | ~ ` \| • √ ÷ × § < > |
| 2 | a s d … | @ # and the rest of its row | the other currencies, ¢ ^ ° = { } \ |
| 3 | shift z x c … delete | `=\<` * " ' : ; ! ? delete | `?123` _ © ® ™ ✓ [ ] delete |

MODIFIED typing/R15 Key size across pages: "A page with fewer rows than the letters (symbols pages under the number row) leaves…" becomes: "With the number row on, both symbols pages show it too, the same keys in the same place as on the letters (theme/R9). Page 1's own digits row then shows page 2's first row instead, with the same keys and long-press; its other rows and all of page 2's stay where they are. It's built from the layout data (the first row of each page), so a new language needs no code. A layout without a second symbols page keeps its first page as with the number row off and leaves the missing row's height as an empty area…", and the rest of that sentence stays for that case. With the number row off nothing changes; while searching emoji, see emoji/R3.
- AC2 Number row on, every RowPitch, es and en → on symbols and symbols2 the digits have the same hit areas and plates as on the letters, and each of the other 4 rows' top and bottom equal the letters' rows 2–5 · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "symbols pages line up with the letters' rows"
- AC3 A fixture layout with one symbols page, number row on: touches at the left edge, center and right edge of the empty area → no key (index −1), nothing committed, no press feedback; just below it → the first symbols row's key · test: app/src/test/kotlin/io/github/acdc14/lino/layout/HitTestTest.kt "missing row takes no touch"
- AC6 TalkBack, number row on: symbols and symbols2 → a node for each digit at its hit area; the fixture of AC3 → no node over its empty area · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "number row nodes on symbols"
- AC8 Replaced by AC12.
- AC9 es, en and a new-language fixture, number row on → page 1's rows: the digits, page 2's first row, page 1's rows 2 to 4; page 2's: the digits and its own four; text, email, URL and password fields alike · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "number row on the symbols pages"
- AC10 Number row off → every page's rows and frame identical to the parent commit's · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "number row off pages unchanged"
- AC11 Number row on, a first symbols row with fewer than 10 keys or with a currency key on page 2 (fixtures) → laid out and resolved as on its own page, keys ≥ 32 × 48 dp; every side margin (typing/R17) keeps the minimum too · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "moved row follows its layout data"
- AC12 Captures before and after at 360 dp, light and dark, number row on: letters, symbols, symbols2 at each height; landscape, password field, Large side margin, and emoji search on symbols in one theme → the digits don't move between pages, nothing clipped · manual: `.evidence/050/before/` (parent commit) and `.evidence/050/after/`
- AC13 Recording at 360 dp, number row on: letters → symbols → symbols2 → letters → the digits' row and the bottom row stay still · manual: `.evidence/050/`

MODIFIED editing/R1 Symbols layer: "No symbol appears on both pages" becomes "No symbol appears on both pages, except that with the number row on page 1 also shows page 2's first row (typing/R15)". ACs unchanged: they describe the layout data, the pages with the number row off.
- AC6 Number row on: `?123`, "~", "×", "7" → "~×7" without opening page 2; `=\<`, "1", "=" → "1=" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SymbolsLayerTest.kt "symbols with the number row"

MODIFIED editing/R7 Back to letters: "Only what is typed on the symbols pages counts, not the number row's digits" becomes "Only what is typed on the symbols pages counts, their number row included; digits typed on the letters page don't". Rest unchanged.
- AC11 Number row on: on page 2 "5 × 3 = " and on page 1 "5 + 3 " → page kept at every step; "5" typed on the letters, then `?123`, "+", space → letters, as today; "~" + space on page 1 → letters · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "number row digits on symbols count"

MODIFIED theme/R9 Number row strip: "Letter rows, the symbol pages and the pads draw as before" becomes "The symbols pages show the same strip (typing/R15); letter rows and the pads draw as before". Rest unchanged.
- AC3 Number row off; emoji search with the number row on; number pad, phone and date/time pads → no band, every key drawn on its plate · test: app/src/test/kotlin/io/github/acdc14/lino/ime/NumberRowStyleTest.kt "band only with the number row"
- AC8 Number row on, symbols and symbols2 → band, digits without plates and pressed fill as on the letters (AC1, AC2); the row below draws plates · test: app/src/test/kotlin/io/github/acdc14/lino/ime/NumberRowStyleTest.kt "band on the symbols pages"

MODIFIED settings/R4: "number row (a digits row above the letters)" becomes "number row (a digits row above the letters and the symbols)". ACs unchanged.

## Mockup
Page 1, number row on, es, device in Spain:

```
Today                              After
┌───────────────────────────────┐  ┌───────────────────────────────┐
│                               │  │ 1  2  3  4  5  6  7  8  9  0  │ 44
│ 1  2  3  4  5  6  7  8  9  0  │  │ ~  `  |  •  √  ÷  ×  §  <  >  │
│ @  #  €  %  &  -  +  (  )  /  │  │ @  #  €  %  &  -  +  (  )  /  │
│ =\<  *  "  '  :  ;  !  ?   ⌫  │  │ =\<  *  "  '  :  ;  !  ?   ⌫  │
│ ABC  ,  ☺      space     .  ⏎ │  │ ABC  ,  ☺      space     .  ⏎ │
└───────────────────────────────┘  └───────────────────────────────┘
```

## Lenses
security ✗ · ui ✓ · data ✗ · performance ✗ built once per layout and cached, as the number row is today · ops ✗ · testing ✓

## Assumptions
- Page 2 repeats the row that page 1 now shows: taking it away would leave that page with a hole or move its rows, and whoever learned it there keeps finding it.
- The digits on symbols are the number row's: 44 dp tall instead of a letters row's height, hit areas 48 dp with the top padding.
- ui: components → the number row strip as it is; no new color, size or icon. Motion → none. Copy → none: the setting's name and hint (settings/R3, 047) stay true.
- ui: dense surface → 10 keys per row as today; the new row is one that already fits at 360 dp and with every side margin.
- ui: accessibility → digits and symbols keep their labels; password fields obscure them as any character key (typing/R10).
- 047: digits on hold (editing/R8) belong to the letters with the number row off, not affected; key hints (editing/R9) follow each key's long-press, so the digits and the moved row have none. Keyboard height and insets don't change (typing/R11 AC9, typing/R15 AC5).
- testing: levels → unit for rows and geometry, captures for the look; error cases → layout with one symbols page, shorter row, number row off, emoji search.

## Plan
1. `layout/FieldLayouts.kt`, `withNumberRow`: also builds the symbols pages; the currency keys are resolved after it, as today.
2. `layout/KeyboardGeometry.kt`: the number row's pitch on any page that has it; the empty area only when rows are missing.
3. `ime/KeyboardView.kt`, `numberRowKeys`: every page that shows the number row, not only the letters.
4. `docs/layouts.md` (Number row), `docs/design-system.md` (Keys, Number row strip).
- Tests: the ones that expect the empty row on es and en (`KeyGeometryTest`, `HitTestTest`, `KeyboardAccessibilityTest`, `NumberRowStyleTest`) change to the above; run `tools/e2e.sh` (typing is a critical flow).
- Risks: code or tests that take the symbols page's first row as the digits (digits on hold of 047, `withNumberRow` itself) must read the layout data, not the built page; emoji search must use the layout without the number row (049).

## Result
- Approved: in session, 2026-12-20
- Build: `withNumberRow` builds both symbols pages from the layout data; the strip draws on every page with all the letters' rows; geometry unchanged (a full page already got the number row pitch). Unit tests for typing/R15 AC2, AC3, AC6, AC9, AC10, AC11, editing/R1 AC6, editing/R7 AC11, theme/R9 AC3, AC8; check OK.
- Verify: `tools/e2e.sh` OK (59 tests). Captures before/after (360 dp, light/dark, low/normal/high, landscape, password field, large side margin, emoji search) and the page recording (`SymbolsNumberRowCaptureE2ETest`): digits stay put on every page, nothing clipped; with emoji search the pages are as with the number row off (emoji/R3).
- Review ui: PASS (digits at the same place on every page, nothing clipped, band and plates per theme/R9; the recording is for the owner to watch).
- Review testing: PASS (typing/R15 AC9 and theme/R9 AC8 broken on purpose → their tests failed; the AC9 break also failed the moved-row geometry and symbols-typing tests, same behavior).
