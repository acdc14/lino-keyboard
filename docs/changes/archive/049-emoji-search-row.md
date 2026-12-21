# 049 Emoji search in the number row's place · emoji, suggestions, typing, theme, gestures · M

Goal: With the number row on, emoji search opens in the space the strip and the number row already take, so the keyboard doesn't grow or jump; and what is typed while searching never reaches the app.
Depends on: emoji/R2, R3 (009), suggestions/R11 (041), theme/R1, R9 (041), typing/R8, R15, R16 (033, 041, 037), editing/R2 (029), gestures/R1–R3 (014, 037). Build order: after 046, 047 (delete gesture, digits on hold) and 048 (its margins apply to the search bar)
Out of scope: the empty area on the symbols pages outside search, which stays empty; the emoji panel; what search finds and its order; a cursor inside the search box; refreshing the results when the language changes mid-search; the number row in any other mode; version bump and release.
Verify: local (needs: KVM emulator)

Owner decision, session 2026-12-20: while searching, the search takes the number row's place on every page, with a 40 dp query bar.

Today (read in the code, heights without the navigation bar, at low / normal / high; landscape = low):

| State, field with suggestions | Number row off | Number row on |
|---|---|---|
| Letters, strip 40 dp included | 240 / 264 / 288 dp | 284 / 308 / 332 dp, digits in the 44 dp row |
| Symbols pages | same | same, the 44 dp row empty |
| Emoji panel, blank strip above | same | same |
| Emoji search: 96 dp (query 48 + results 48) instead of the strip | 296 / 320 / 344 dp | 340 / 364 / 388 dp |

So opening search makes the keyboard 56 dp taller, also with the number row on (340 of 360 dp in landscape). The empty row exists only on the symbols pages, while search opens on the letters, where the digits fill that row.

## Requirements

MODIFIED emoji/R3 Search: "the search key shows a query bar above the letters keyboard" becomes "the search key shows a query bar and, under it, the results row, right above the letters". Adds: "While searching there is no number row, whatever the setting: the letters and both symbols pages have the same rows as with it off, so the digits are the first row of `?123`. The query bar is 40 dp tall, as the strip, and the results row 48 dp: together the strip's 40 dp, the number row's 44 dp and the 4 dp of padding above it. With the number row on, the keyboard keeps its height and insets when search opens, changes page and closes, and the letters don't move. With it off, the keyboard grows 44 dp while searching (56 before). Everything typed on the keys goes to the query and never to the app: taps, long-press alternatives (editing/R2) and their TalkBack nodes. The top row's popups draw over the results." Rest unchanged.

Heights while searching, the same with the number row on or off and in every field with the emoji key:

| Setting | Search | Change from the letters: row on | row off |
|---|---|---|---|
| low, and landscape at any setting | 284 dp | 0 | +44 dp |
| normal | 308 dp | 0 | +44 dp |
| high | 332 dp | 0 | +44 dp |

- AC5 Query "cara" (many matches) at 360 dp → one scrolling results row, keyboard height unchanged by typing; query bar 40 dp, results row 48 dp, the letters' first row right under it · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "many results scroll in one row"
- AC6 Number row on, each height, portrait and landscape: letters → panel → search → `?123` → `=\<` → `ABC` key → leave search → same height and insets at every step, and the letters' and bottom row's keys at the same place whenever shown; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "search keeps the height with the number row"
- AC7 Number row off, each height, portrait and landscape → the table's heights; a no-suggestions field, number row on and off → the same search heights · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "search height at each setting"
- AC8 Number row on, searching → letters, symbols and symbols2 have the same keys and rows as with it off: no number row band, no empty area and no extra rows above the keys, no TalkBack nodes for them; `?123`, "1" → the query gets "1"; search closed → the number row is back · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "number row gives its place to the search"
- AC9 Searching, hold "a" and lift; hold "u" and slide to "ü"; TalkBack's long click on "e", then "é"; hold "?" on symbols → the query is "áüé¿", the host field and its selection untouched, the symbols page kept; fails without the fix · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "accents go to the query"
- AC10 Searching with a one-shot shift, hold "e" → "É" in the query, then lowercase; after it, "niño" typed with "ñ" held from "n" in en → results for "niño" · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "accents follow shift and update the results"
- AC11 Searching, press "e" and hold it → its popups draw over the results row; a tap on a result and on ABC still works · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "top row popups draw over the results"
- AC12 Font scale 2.0 → "ABC", the hint and a query with accents and descenders fit in the 40 dp bar · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "query fits the bar"
- AC13 E2E, number row on: open search, hold "a", type "rbol" → the host field stays empty; tap a result → only that emoji in the field · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/EmojiE2ETest.kt "searchKeepsAccentsInTheQuery"
- AC14 Recording at 360 dp, number row on: letters → panel → search → symbols → back → nothing jumps · manual: `.evidence/049/`
- AC15 Captures before and after at 360 dp, light and dark, es and en, number row on and off: search empty, with results, without results, the popup of "e" over the results, symbols; landscape with the number row on → nothing clipped · manual: `.evidence/049/before/` (parent commit) and `.evidence/049/after/`

MODIFIED suggestions/R11: "Emoji search puts its 48 dp bar in the strip's place (emoji/R3)" becomes "Emoji search takes the strip's place (emoji/R3)"; "only a field with another policy, emoji search, a setting or a rotation does" becomes "only a field with another policy, emoji search with the number row off or in a field without the strip, a setting or a rotation does". ACs unchanged.

MODIFIED typing/R15: adds "While searching emoji every page is as with the number row off, and the search takes its place (emoji/R3)". ACs unchanged.

MODIFIED theme/R1 Token set: adds "emoji search query bar height 40 dp, results row 48 dp". ACs unchanged.

MODIFIED theme/R9: "when the number row is on (settings/R4)" adds "and emoji search isn't open (emoji/R3)". ACs unchanged.

MODIFIED gestures/R3: "Both gestures are ignored while touch exploration (TalkBack) is on, so explore-by-touch keeps working" adds "and while searching emoji, where they would act on the app's field behind the search". Rest unchanged.
- AC8 Both gestures on (stored explicitly), "uno dos" in the host field, searching "gato": swipe left on space and from delete → the host's text, cursor and selection unchanged; the query loses at most one character from delete and gains at most a space; search closed → both gestures work again; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "gestures leave the field alone while searching"

## Mockup
Normal height, number row on, 308 dp in both:

```
Letters                           Emoji search
┌───────────────────────────────┐ ┌───────────────────────────────┐
│ hola │ holas │ holanda │  👋   │ │[ABC] [ gato|                 ]│ 40
├───────────────────────────────┤ ├───────────────────────────────┤
│ 1  2  3  4  5  6  7  8  9  0  │ │ 🐱  😺  😸  😹  😻  😼  😽  │ 48
│ q  w  e  r  t  y  u  i  o  p  │ │ q  w  e  r  t  y  u  i  o  p  │
│ …                             │ │ …                             │
└───────────────────────────────┘ └───────────────────────────────┘
```

## Lenses
security ✗ nothing stored or sent; it stops query text from reaching the app · ui ✓ · data ✗ · performance ✗ same views, one layout when search opens · ops ✗ · testing ✓

## Assumptions
- Number row off → search still needs 44 dp more than the strip gives. Squeezing the query and the results into one 40 dp row would avoid it, but leaves room for about four results; the note was about the number row.
- The defects are included, all in the published v0.3.0 and classified as bugs against emoji/R3 ("query stays inside the keyboard"):
  - Long-press alternatives go to the app. Reproduced 2026-12-20 with a temporary test: es, field "uno dos tres", query "gato", hold "a" → field "uno dos tresá", query unchanged.
  - The delete gesture (its setting on; off by default) deletes the app's text. Reproduced in the same test: 2 steps → field "uno ".
  - The cursor gesture moves the app's cursor (its setting on, the default). Reproduced the same way (2026-12-20, `ImeHarness(cursorGesture = true)`): swipe left 3 steps on space → the host's cursor goes from 12 to 9, query unchanged. gestures/R3 AC8 turns the setting on.
  - AC9 and gestures/R3 AC8 must fail without the fix. If 047 is built first, its editing/R8 AC7 (a digit on hold goes to the query) already needs the first one: it's fixed there and AC9 stays here as the regression test.
- The top row's popups are hidden behind the results today with the number row off (the search is drawn over the keys), and would always be with this change: fixed here (AC11).
- Space with the cursor gesture ignored → a swipe that lifts on the space key types a space, a tap as today; with the cursor gesture off, the swipe still switches language.
- ui: components → the existing bar and results row, 8 dp less in the bar; states (empty, results, "No emoji found") unchanged; motion → none, as mode changes today.
- ui: dense surface → the results row keeps its 48 × 48 dp cells, 7 whole ones at 360 dp without side margins, scrolling sideways.
- With the number row on, the hidden digits don't move to long-press while searching (editing/R8, 047, applies with the number row off only).
- Password fields and pads have no emoji key, so no search.
- testing: levels → unit, plus E2E (emoji search is a critical flow) and captures for the look; error cases → number row off, no-suggestions field, no results.

## Plan
1. `theme/Tokens.kt`: query bar height; `EmojiSearchBar` uses it (bar 40, results 48).
2. `ime/ImeFrame.kt`: the search goes under the keyboard view, like the strip, so popups draw over it; heights of the table.
3. `layout/KeyboardGeometry.kt`, `ime/KeyboardView.kt`: while searching, the letters' rows without the number row, the freed area and the top padding.
4. `LinoInputMethodService`: `onAlternative` appends to the query while searching, sharing `searchKey`'s path; `updateGestures` follows the mode, also when it changes.
5. `docs/design-system.md` (Emoji, Number row strip) and `docs/decisions.md` (Exceptions: the strip's row also covers the emoji search query bar, 40 dp tall, its ABC 72 dp wide); `docs/layouts.md` (Number row).
- Tests: `EmojiSearchTest` "many results scroll in one row" changes its 96 dp; the rest in the files above; run `tools/e2e.sh`.
- Risks: the layout changes on entering and leaving search: no frame with both the digits and the search, and no touch carried from one to the other; with no top padding the first row's hit area is exactly the pitch (48 dp at low).

## Result
- Approved: in session, 2026-12-20
- Build: unit tests for AC5–AC12 and the gestures AC (`EmojiSearchTest`, `InsetsTest`, `SpaceSwipeTest`) pass; full check OK.
- Fixes during build: leaving search now shows the letters page (a search left on symbols kept the page); the search's height counts from the touchable top, so it stays the same with the number row.
- Verify: `tools/e2e.sh` OK (54 tests, `searchKeepsAccentsInTheQuery` included). Captures before/after at 360 dp, light and dark, es and en, number row on and off, landscape: 60 + 60. AC14 is covered by the capture frames `steps-1..5` (letters → panel → search → symbols → back), not a video: nothing moves between them.
- Capture test: a repeated letter ("qqq") tapped the query box, which reads as the query; the capture types "zxq".
- Review ui: PASS — captures match the spec and mockup in both languages, themes and number-row settings; popups over the results, nothing clipped in landscape; exceptions recorded in decisions.md.
- Review testing: PASS — AC8 broken (`Digits.HIDDEN` → `ROW`) → "number row gives its place to the search" failed; AC9 broken (alternatives to the host field) → "accents go to the query" failed, and "accents follow shift…" (AC10, same path) too. Files restored.
