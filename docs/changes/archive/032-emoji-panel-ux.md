# 032 Emoji panel UX · emoji · M

Goal: In the emoji panel, recents keep their visible order while the panel is open, a separator ends the recents section, and emoji glyphs are slightly bigger.
Depends on: emoji/R2, emoji/R4 (009), emoji/R6 (027, recents shown while the catalog loads), suggestions/R8 (027, strip emoji slot drawn like an emoji cell)
Out of scope: ranking emoji suggestions by recents (separate idea); skin-tone and gender variants (idea `emoji-variants`); category headers for every group; the tab row and its icons; the recents limit (30) and storage format; the long-press popup's item size. Not folded in: the owner once saw the panel with only recents and no tabs or grid (suspected `LinoInputMethodService.loadEmoji()` losing a catalog load error); it is a separate escaped defect, classified once the owner's screenshot arrives.
Verify: local (needs: KVM emulator for the captures)

Requirement change (owner notes, session 2026-12-15): visible UI, needs approval.

## Requirements
MODIFIED emoji/R4 Recents: the first tab, last 30 distinct emoji, newest first (re-using moves to the front), persisted in the prefs store (version, `.bak`, validated: unknown entries dropped). Not updated in fields where the field policy turns learning off. Empty → "Emoji you use appear here". A "Clear" action empties them; "Undo" replaces it until the panel closes. Each use is written to the store when it happens, but the panel shows the recents as they were when it opened: while it stays open (its search included), taps never reorder, add or drop the cells on screen, and an emoji used for the first time shows only from the next open. Clear and Undo change the visible list at once (Undo shows the stored list, this opening's uses included). The panel closes with ABC, back, or when the keyboard hides; the next open shows the current order. (009, 032)
- AC1 Insert 31 different emoji → recents hold the last 30, newest first · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "keeps last thirty"
- AC2 Re-insert an older one → moves to front, no duplicate · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "reuse moves to front"
- AC3 Restart the service → recents unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "recents persist"
- AC4 Insert in a no-personalized-learning field → recents unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "incognito does not record"
- AC5 Clear, then Undo → recents restored; clear and close → empty · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "clear with undo"
- AC6 E2E: search "cat", insert, reopen panel → "🐱" in the host field and first in recents · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/EmojiE2ETest.kt "emoji search insert and recents"
- AC7 Recents 😀 🐱 🍔 (newest first), panel open: tap 🍔 three times → "🍔🍔🍔" in the field; after each tap the visible recents stay 😀 🐱 🍔 and every recents cell keeps its bounds; the stored list is 🍔 😀 🐱 after the first tap; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "order stays while the panel is open"
- AC8 Same taps, then ABC and reopen → visible 🍔 😀 🐱; same taps, then the keyboard hides (input view finished) and shows again, open the panel → 🍔 😀 🐱 · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "new order applies at the next open"
- AC9 Panel open with recents 😀 🐱: tap 🐶 (not in recents) → not shown in the recents section, and the first smileys row keeps its y; empty recents: tap 😀 → the hint row stays; reopen → 🐶 (or 😀) first · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "first use shows at the next open"
- AC10 Panel open: tap 🐶, panel not closed, then a new service over the same files (process death) → its recents start with 🐶 · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "use persisted before the panel closes"
- AC11 Panel open, recents 😀 🐱: tap 🍔, Clear → visible recents empty; Undo → visible 🍔 😀 🐱 at once · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "clear and undo refresh at once"
- AC12 Panel open, recents 😀: search "cat", tap 🐱, emoji key back to the panel → visible recents still 😀; ABC, reopen → 🐱 😀 · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "search keeps the panel's order"

ADDED emoji/R7 Recents separator: once the catalog has loaded, the grid ends the recents section (its cells, or the empty-state hint) with a separator before the first group's first row: a horizontal 1 dp line in the strip divider style (secondary text at the divider alpha), inset 16 dp (Spacing L) from each side, centered in an 8 dp (Spacing S) band that scrolls with the grid. The band takes no touch and has no TalkBack node; tab jumps still put the group's first row at the grid top; while the catalog loads there is no next section and no separator. (032)
- AC1 Recents 😀 🐱, catalog loaded, 360 dp → exactly one separator, below the recents row and above the first smileys row; the smileys row's top = the recents row's bottom + 8 dp; the line is 1 dp tall with the strip divider paint · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "separator after recents"
- AC2 Empty recents → the separator follows the hint row; catalog still loading (fake slow loader) → no separator · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "separator with empty recents and while loading"
- AC3 Tap in the separator band → nothing inserted, no press feedback; TalkBack nodes don't cover it; tap the smileys tab → its first row at the grid top; full catalog scrolled to the middle → only visible rows drawn (emoji/R6 AC4 still passes) · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "separator takes no touch and keeps tab jumps"

ADDED emoji/R8 Emoji glyph size: emoji cells (panel grid, search results, strip emoji slot) draw their glyph at a new keyboard type token, emoji glyph 26 sp (was key label 22 sp), following the system font scale up to 1.3× like the other keyboard sizes. Cells keep their size: at least 48 × 48 dp, 7 columns at 360 dp (cells about 50 × 48 dp). Tab icons and long-press popup items keep 22 sp. (032)
- AC1 Emoji cell paint at font scale 1.0 and 2.0 → text size 26 sp and 26 × 1.3 sp (× density); long-press popup item paint still 22 sp · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaintSetTest.kt "emoji glyph size"
- AC2 360 dp, font scale 1.0 and 2.0 → panel grid 7 columns, every cell ≥ 48 × 48 dp; the measured bounds of "😀" fit inside its cell in the grid, a search result and the strip emoji slot · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "bigger glyphs keep seven columns"
- AC3 360 dp, Lino light and dark, es and en: panel on recents with a few used emoji, panel with empty recents, panel scrolled to the separator, search results, strip emoji slot → separator visible but quiet, glyphs slightly bigger without crowding the cells, recents section reads apart from the smileys · manual: captures in `.evidence/032/`, plus a before capture from the parent commit for the glyph size

## Mockup
Recommended (a), 360 dp, 7 columns:
```
│ 🕘  😀  🐶  🍔  ⚽  🚗  💡  🔣  🏁 │  tab row 48 dp
│ 😀  🐱  🍔                         │  recents (order frozen while open)
│     ───────────────────────────    │  8 dp band, 1 dp line, 16 dp insets
│ 😀  😃  😄  😁  😆  😅  🤣         │  smileys and people
│ ...                                │
│ ABC        🔍      Clear       ⌫   │  bar 48 dp
```

## Lenses
security ✗ (no new data, permission or network; recents already in the inventory) · ui ✓ separator, glyph token, recents behavior · data ✓ recents still written on each use; no format or schema change · performance ✗ (one band in the row layout; the visible list refreshes on open, as now) · ops ✗ · testing ✓

## Assumptions
- Moment the new order applies (ui) → the next panel open: the panel snapshots the recents on open; closing (ABC, back, keyboard hidden) leaves nothing to redraw, so "on close" and "next open" look the same. Search inside the panel counts as the same opening (AC12).
- First use while open (ui) → not shown until the next open; appending it would shift the groups below by a row whenever a new row starts, the same mis-tap problem.
- Clear and Undo (ui) → explicit actions on the list, so they refresh it at once, as today (AC11).
- Catalog load while open (ui, emoji/R6) → entries the catalog lacks are dropped from the visible list once, order kept; they couldn't be drawn anyway.
- Glyph size (ui) → 26 sp: the owner asked for "slightly"; 24 sp barely shows, 28 sp at 1.3× (36 dp) crowds a 48 dp cell. One token for every emoji cell keeps the strip slot "drawn like an emoji cell" (design system). Adjustable at the capture review.
- Columns (ui) → unchanged: 7 at 360 dp, min cell 48 dp (CELL_MIN_WIDTH); the glyph grows inside the cell.
- Components and tokens (ui) → existing strip divider paint and spacing tokens; one new type token (emoji glyph 26 sp) added to `docs/design-system.md` and `KeyType`.
- Motion (ui) → none: recents don't animate today and now don't move while open.
- Copy (ui) → none new.
- Accessibility (ui, common mode) → targets unchanged (≥ 48 dp); the separator has no node; cell labels unchanged (emoji/R5).
- Persistence (data) → each use still goes through `EmojiRecents.add` and the prefs store's atomic write at tap time; no new entity, field or migration; nothing transformed or deleted.
- Test level (testing) → recents and layout as Robolectric tests on the service harness; paint sizes as unit tests; the look as captures.
- Error cases (testing) → AC4 (no learning), AC9 (first use), AC2 of R7 (loading, empty).
- Verify scenario (testing) → reference emulator: open the panel, tap one recent several times (no jump), close and reopen (new order), kill the process with the panel open and reopen (use kept), captures per R8 AC3.

## Escape line (upstream, ui lens Escapes)
- 2026-12 · emoji recents reordered under the finger on each tap · the spec set the stored order but not when the list on screen may change · Spec question: lists reordered by the user's own action (recents, most used) keep their visible order while shown.

## Plan
1. `emoji/EmojiPanelView.kt`: rows carry a separator band after recents when the catalog is loaded; scroll, tab jumps, visible rows and targets use row offsets instead of a uniform row height.
2. `ime/LinoInputMethodService.kt`: `commitEmoji` and `pickEmoji` keep writing recents but update the panel's list only when the panel isn't showing; `openPanel` syncs; Clear and Undo sync as now.
3. `theme/Tokens.kt` (`KeyType.EMOJI_GLYPH`), `theme/PaintSet.kt` (emoji glyph paint), `theme/KeyboardPainter.kt` (`emojiCell` uses it).
4. `docs/design-system.md`: type token, emoji cell, panel separator.
- Tests: R4 AC7–AC12 in `RecentsTest.kt`; R7 AC1–AC3 and R8 AC2 in `EmojiPanelTest.kt`; R8 AC1 in `PaintSetTest.kt`.
- Risks: row offset math breaking tab jumps or `cellOf` (covered by R7 AC3 and emoji/R2 AC2); tests that read `panel.recents` right after a tap now see the old order.

## Result
- Owner decision: separator (a) thin line in the strip divider style; glyph 26 sp; the strip emoji slot grows too · session 2026-12-16
- Build: `recordEmoji` stores each use at once and refreshes the panel only while it's closed (`hasRecents` keeps Clear offered for uses not shown yet); `openPanel`, Clear and Undo sync as before; catalog load while open only drops unknown entries. `EmojiPanelView` adds an 8 dp band after recents (`rowTop`/`rowAt` offsets, `separatorBounds`); cells fully below the grid are no longer targets. `KeyType.EMOJI_GLYPH` 26 sp, `PaintSet.emojiGlyph`, used by `emojiCell`. Design system updated. Check: OK.
- Tests: R4 AC7–AC12, R7 AC1–AC3, R8 AC1–AC2 added; with the old service R4 AC7, AC9 and AC12 fail.
- Fix during Verify: the first device captures had no line: inside `canvas.withClip { }` `density` resolved to `Canvas.density` (0 on hardware canvases), so the line was 0 px tall on device. The line math moved to `separatorBounds`, and R7 AC1 checks its bounds (1 dp, centered, 16 dp insets).
- Verify: `EmojiPanelCaptureE2ETest` (`-e captures true`) on the reference emulator (API 36, 360 dp), after: OK with `EmojiE2ETest` (emoji/R4 AC6) passing; 16 captures in `.evidence/032/after/` and the same 16 from `main` in `.evidence/032/before/` (panel with recents, empty recents, search, strip emoji; es and en; light and dark). Separator visible as a quiet line; glyphs bigger, 7 columns kept.
- Review ui: PASS · quiet 1 dp inset separator after recents and after the empty hint; glyphs visibly bigger, 7 columns, no crowding; strip slot intact; R7/R8 match the code and design system.
- Review data: PASS · each use still written at once through the atomic prefs store; no format change or migration; learning policy, Clear/Undo and process death covered. Note (by design): after Clear with the panel open, a new use shows Clear again while the visible row is empty, so that stored use can be cleared.
- Review testing: PASS · always syncing on tap failed R4 AC7, AC9, AC12; giving the band to the recents row failed R7 AC1 and AC3; only the named ACs broken, tree clean.
