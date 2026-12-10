# 009 Emoji · emoji · M

Goal: Insert system Unicode emoji from a panel with categories, search and recents.
Depends on: typing/R1, typing/R6, typing/R10, field-layouts/R1, languages/R4
Out of scope: skin-tone and gender variant pickers (base emoji only; idea `emoji-variants`), text emoticons, GIFs and stickers, custom emoji fonts.
Verify: local (needs: KVM emulator)
Amended: 2026-12-10 by 016 (performance numbers measured once on the owner's phone in 016; only automatable design constraints stay here). Needs `spec-approved` again.

## Requirements
ADDED emoji/R1 Emoji data: generated at build time from pinned Unicode `emoji-test.txt` (fully-qualified, base forms) and CLDR annotations (en, es) into a compact bundled asset with groups, names and keywords; source files pinned by checksum. At runtime, emoji the device font can't render are hidden (checked off the main thread, cached).
- AC1 Generator on fixture input → groups, order, names and keywords as expected; non-fully-qualified entries dropped · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiDataGeneratorTest.kt "generates asset from unicode data"
- AC2 Emoji without a glyph (fake glyph checker) → not shown · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiCatalogTest.kt "unrenderable emoji hidden"

ADDED emoji/R2 Panel: an emoji key in the letters bottom row, which ends up as `?123` `,` emoji globe space `.` Enter (globe per languages/R6; space stays the widest key; the emoji key is absent where the field policy hides it), opens a panel of the same height as the keyboard: category tabs (recents, smileys and people, animals and nature, food and drink, activities, travel and places, objects, symbols, flags), a scrolling grid that draws only visible rows, and a bottom row with ABC, search and delete. Tap inserts the emoji; delete removes one grapheme.
- AC1 Tap emoji key, tap "😀" → "😀" inserted, panel stays open · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "tap inserts emoji"
- AC2 Tap a category tab → grid scrolls to that group · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "tab jumps to category"
- AC3 Password field → no emoji key · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "no emoji key in password fields"
- AC4 es and en letters bottom row at 360 dp, with and without globe → order `?123` `,` emoji (globe) space `.` Enter, space widest, hit areas ≥ 32 × 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "bottom row order with emoji key"

ADDED emoji/R3 Search: the search key shows a query bar above the letters keyboard; typing filters by name and keyword prefix in the active keyboard language and in English, accent- and case-insensitive; results update per key and show in one horizontally scrolling row between the query bar and the letters, best matches first, without a count limit; tapping a result inserts it into the host field; ABC or back leaves search. No results → "No emoji found".
- AC1 Query "gato" (es) and "cat" (en) → "🐱" among the results · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "search by keyword in both languages"
- AC2 Query "cancion" → matches "canción" keywords · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "accent insensitive"
- AC3 Query "zzzz" → empty state text · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "no results state"
- AC4 Typing in search → nothing reaches the host field until a result is tapped · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "query stays inside the keyboard"
- AC5 Query "cara" (many matches) at 360 dp → one scrolling results row, keyboard height unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "many results scroll in one row"

ADDED emoji/R4 Recents: the first tab, last 30 distinct emoji, newest first (re-using moves to the front), persisted in the prefs store (version, `.bak`, validated: unknown entries dropped). Not updated in fields where the field policy turns learning off. Empty → "Emoji you use appear here". A "Clear" action empties them; "Undo" replaces it until the panel closes.
- AC1 Insert 31 different emoji → recents hold the last 30, newest first · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "keeps last thirty"
- AC2 Re-insert an older one → moves to front, no duplicate · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "reuse moves to front"
- AC3 Restart the service → recents unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "recents persist"
- AC4 Insert in a no-personalized-learning field → recents unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "incognito does not record"
- AC5 Clear, then Undo → recents restored; clear and close → empty · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "clear with undo"
- AC6 E2E: search "cat", insert, reopen panel → "🐱" in the host field and first in recents · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/EmojiE2ETest.kt "emoji search insert and recents"

ADDED emoji/R5 TalkBack: each emoji cell labeled with its CLDR name in the UI language (en fallback); tabs labeled by category; search results labeled.
- AC1 Cell "🐱" with UI in es → label from es annotations · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/EmojiAccessibilityTest.kt "emoji labeled in ui language"

ADDED emoji/R6 Look and speed: the emoji catalog loads off the main thread on the first panel open, and the panel shows the recents tab while it loads; the grid draws only visible rows; captures at 360 dp, light and dark, es and en, each tab, search and both empty states. Open time and scroll smoothness are measured in 016 (perf/R4).
- AC2 Captures · manual: `.evidence/009/`
- AC3 Panel opened while the catalog is still loading (fake slow loader) → recents tab drawn at once, the main thread doesn't wait for the load · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "panel opens before catalog loads"
- AC4 Full catalog, grid scrolled to the middle → only the visible rows are drawn · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "grid draws only visible rows"

## Security
- Recent emoji are personal data (already in the inventory: last 30, on device, no backup); not recorded in incognito or password fields.
- Accepted risk to add to `docs/security.md` at Close: recent emoji have no export (30 visible emoji, clearable in the panel).
- Bundled data: Unicode emoji data and CLDR annotations under the Unicode License v3 (permissive, attribution); added to the notices asset (settings/R6); the user approves this data dependency with the spec.
- Search queries stay inside the keyboard and are never stored or logged.

## Mockup
```
 [🕘][😀][🐻][🍔][⚽][🚗][💡][🔣][🏁]
  😀 😃 😄 😁 😆 😅 🤣 😂
  🙂 🙃 😉 😊 😇 🥰 😍 🤩
  ...
 [ABC] [🔍]          [ ⌫ ]
```

## Lenses
security ✓ personal data, third-party data · ui ✓ new panel · data ✓ recents store · performance ✓ lazy catalog, row virtualization (numbers in 016) · ops ✗ · testing ✓

## Assumptions
- Search matches the active keyboard language and English keywords.
- Clearing recents uses undo instead of a confirmation (ui-ux.md, destructive actions).
- Panel swap uses the short fade (theme/R7).
- data: recents in the prefs store; no migration; [!] deletes or transforms existing data → no.
- performance: open time and scroll frames measured on the owner's phone in 016 (owner, 2026-12-10).

## Plan
1. Generator (Gradle task over pinned Unicode/CLDR files) and asset format.
2. Catalog, glyph filter, search index, recents.
3. Panel view (Canvas grid with row virtualization), tabs, search mode.
4. Accessibility, E2E, captures.
- Risks: emoji count (~1900 base) vs open time; flags render poorly on some fonts (glyph filter handles missing ones).

## Result
Pending.
