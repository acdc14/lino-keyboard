# 048 Side margins · typing, settings, theme, suggestions, emoji · M

Goal: On screens with curved edges, a setting moves the keys away from the left and right edges, so none of them sits where touches are unreliable.
Depends on: typing/R4, R8, R11, R15, R16 (003, 033, 041, 037), settings/R3, R4 (008), theme/R1, R9 (002, 041), suggestions/R8, R11 (027, 041), emoji/R2, R3, R8 (009, 035), editing/R2 (029)
Build order: after 047 (its popups and digit hints)
Out of scope: landscape; a different margin per side; detecting curved screens or turning the setting on by itself; a margin under the keyboard; one-handed mode (`one-handed-mode` idea); a preview in settings (`theme-preview-field` idea); fixing the emoji tabs' width with no margin; version bump and release.
Verify: local (needs: KVM emulator)

## Requirements

Widths at 360 dp, 10 keys per row (the widest row of every layout; plate = key − 6 dp gap). The limit is 32 dp per key (`decisions.md`, Exceptions), so 20 dp per side is the most that fits:

| Margin per side | Key | Plate | Word slot in the strip | Emoji columns | Emoji tab |
|---|---|---|---|---|---|
| None, 0 dp (today) | 36 dp | 30 dp | 104 dp | 7 | 40 dp |
| Small, 12 dp | 33.6 dp | 27.6 dp | 96 dp | 6 | 37.3 dp |
| Large, 20 dp | 32 dp | 26 dp | 90.7 dp | 6 | 35.6 dp |

[NEEDS CLARIFICATION: Q1 Sizes. Recommended: None, Small 12 dp and Large 20 dp per side. Options: (a) those; (b) three steps, 8, 14 and 20 dp, finer but hard to tell apart; (c) on or off only, 16 dp (keys of 32.8 dp). More than 20 dp needs keys under 32 dp on a 360 dp screen.]

ADDED typing/R17 Side margins: in portrait, the margin chosen in settings/R3 is left free on both sides. Everything the user aims at is laid out in the width between the margins: the keys of every page, the number row's digits, the pads, the suggestion strip's slots, the emoji panel (tabs, grid, bar) and the emoji search bar with its results. Backgrounds (weave, number row band) still reach the screen edges. Long-press popups stay inside the margins, and their items are as wide as the key's hit area without the margin; press popups follow typing/R8. The margin is the same in every field, page and mode, so nothing moves sideways between them.
- Narrow screens: the margin is at most (width − 320 dp) / 2 and never below 0, so 10 keys keep 32 dp each; at 320 dp there is none.
- Touches in the margin go to the nearest key, as in any gap (typing/R4): the hit areas of the outer keys, slots, tabs, cells and buttons reach the screen edge, only the drawing moves in. An outer empty slot of a pad still takes none. [NEEDS CLARIFICATION: Q2 What does a touch in the margin do? Recommended: (a) it goes to the nearest key: a thumb that lands a little outside "q" or "p" still types, and a palm on the edge does what it does today. Options: (b) nothing, and it doesn't reach the app: fewer accidental keys when gripping the phone, more missed letters at the edges.]
- System insets: the margin is measured from the edges of the keyboard's own window and adds nothing to the system's; the space for the navigation bar is as today. The keyboard's height never changes.
- Landscape: no margin whatever the setting; there the left and right edges are the phone's top and bottom, which aren't curved.
- AC1 es and en, 360 dp, number row on and off, each page, email, URL, password and the pads × None, Small, Large → every plate between the margins, key widths as in the table, hit areas ≥ 32 × 48 dp, the outer hit areas at x 0 and at the width · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "side margins keep the minimum key size"
- AC2 Width 320 dp, 340 dp and 411 dp with Large → margin 0, 10 and 20 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "margin shrinks on narrow screens"
- AC3 None → frames of every page identical to the parent commit's · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "no margin changes nothing"
- AC4 Large, touch at x 1 dp on the rows of "q" and of "a", and 1 dp from the right edge on the row of "p" → "q", "a", "p"; on a number pad whose outer slot is empty → nothing · test: app/src/test/kotlin/io/github/acdc14/lino/layout/HitTestTest.kt "margin touch goes to the nearest key"
- AC5 Large, portrait: the bottom row has the same bounds on letters, symbols and symbols2; height and insets equal to None's in letters, symbols, panel and search · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "side margins keep height and insets"
- AC6 Landscape with Large → same frame as None · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "no side margins in landscape"
- AC7 Large: hold "a", "p", "." and "," → popup fully between the margins, items as wide as the key's hit area without the margin; shortcut items 48 × 48 dp; sliding selects each one · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "popup stays inside the side margins"
- AC8 Large, every page: no press popup covers a neighbouring plate or leaves the screen · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popups with side margins"
- AC9 Small and Large: strip with and without the emoji slot → slots between the margins with the table's widths, emoji slot 48 dp; a tap in the margin beside a filled slot picks it, beside a blank strip does nothing and doesn't reach the app · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "slots keep inside the side margins"
- AC10 Small and Large: tabs, grid cells (≥ 48 × 48 dp) and the bar's buttons between the margins, "Clear" and "Undo" whole in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "panel keeps inside the side margins"
- AC11 Large, emoji search: ABC, query box and results between the margins; scrolled to the end, the last result is fully visible · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "search keeps inside the side margins"
- AC12 Font scale 2.0, low height, Large → every label, icon and digit hint (editing/R8, 047) inside its plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "labels fit with side margins"
- AC13 Captures at 360 dp, light and dark, None, Small and Large: letters with the number row and a full strip, symbols, number pad, emoji panel, emoji search, popups of "q" and "p"; landscape with Large → margins even, backgrounds to the edge, nothing clipped · manual: `.evidence/048/`

MODIFIED settings/R3: new row "Side margins | none 0, small 12, large 20 dp per side (theme/R1) | none". Rest unchanged.
- AC12 Empty store → none; "small" and "large" → themselves; "garbage" → none, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "side margins default to none"
- AC13 Row in Typing, right after "Keyboard height", with the current value; tap → dialog with the three options; choose → stored; labels in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "side margins choice"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC14 Row and dialog at 360 dp, en and es, light and dark → nothing clipped · manual: `.evidence/048/settings/`

MODIFIED settings/R4: "side margins" joins the settings applied at the next show (portrait only, typing/R17). ACs unchanged except AC1, which covers it.

MODIFIED theme/R1 Token set: adds "side margin none 0 · small 12 · large 20 dp". ACs unchanged.

MODIFIED suggestions/R8: "(104 dp each at 360 dp)" becomes "(104 dp each at 360 dp without side margins, typing/R17)". ACs unchanged.

MODIFIED emoji/R8: "7 columns at 360 dp (cells about 50 × 48 dp)" adds "without side margins, 6 with them (typing/R17)". ACs unchanged.

Emoji tabs: the panel's 9 tabs are 40 dp wide today at 360 dp, under the 48 dp minimum and with no recorded exception; the margin makes them narrower. [NEEDS CLARIFICATION: Q3 How do the emoji tabs fit? Recommended: (a) they move inside the margins like the rest, 37.3 or 35.6 dp wide and 48 dp tall, and an exception is recorded for them, today's 40 dp included. Options: (b) the tab row alone ignores the margin: 40 dp, but the first and last tab stay at the edge; (c) the tab row scrolls sideways with 48 dp tabs: no exception, but some categories are hidden, with or without margins.]

## Lenses
security ✗ · ui ✓ · data ✓ one new prefs key, no migration · performance ✗ geometry is computed on size or setting changes, as today · ops ✗ · testing ✓

## Assumptions
- ui: copy → "Side margins": "None", "Small", "Large" / "Márgenes laterales": "Ninguno", "Pequeño", "Grande".
- ui: option set → fixed, 3 options, in the single-choice dialog "Keyboard height" uses; mockup → none, no new screen.
- ui: motion → none; it applies at the next show like the height.
- ui: narrower keys → same limits as today (≥ 32 × 48 dp, with a press popup); on a 411 dp wide phone Large leaves keys of 37.1 dp.
- ui: TalkBack → nodes keep matching the hit areas, so the outer ones reach the edge.
- Pads use the same margin, though their keys are far wider than 32 dp: one rule for every field.
- Gestures measure finger travel, not position: unchanged.
- The setting has no effect on a 320 dp wide screen and less on one between 320 and 360 dp; settings doesn't say so (rare: a phone at its largest display size).
- data: stored by name, so the dp values can change later without a migration; an older version ignores the key.
- testing: levels → unit for geometry and settings, captures for the look; error cases → invalid stored value, narrow screen, empty pad slot. How it feels on a curved screen is for the owner's phone test of the next beta: an emulator can't show it.

## Plan
1. `theme/Tokens.kt`: `SideMargin` enum with its dp and the cap for a width.
2. `layout/KeyboardGeometry.kt`: `place` lays the rows out between the margins; outer hit areas already reach 0 and the width.
3. `ime/KeyboardView.kt` and `ime/LongPress.kt`: margin property; popup clamped between the margins; item width from the hit area less the margin.
4. `ime/ImeFrame.kt`: hands the margin to `SuggestionStripView`, `EmojiPanelView` and `EmojiSearchBar`.
5. `Settings`, `SettingsRepository`, `SettingsScreen`, strings en and es; `LinoInputMethodService.onStartInputView`, none in landscape.
6. `docs/design-system.md`: token and components; `docs/decisions.md`: the setting and, after Q3, the exception.
- Tests: in the files above.
- Risks: `LongPressPopup` takes the item width from the hit area, which the margin widens for the outer keys (AC7); with None its popups must stay as today.

## Result
