# 048 Side margins · typing, settings, theme, suggestions, emoji · M

Goal: On screens with curved edges, a setting moves the keys away from the left and right edges, so none of them sits where touches are unreliable.
Depends on: typing/R4, R8, R11, R15, R16 (003, 040, 033, 041, 037), settings/R3, R4 (008), theme/R1, R9 (002, 041), suggestions/R8, R11 (027, 041), emoji/R2, R3, R8 (009, 035), editing/R2 (029)
Build order: after 047 (its popups and key hints)
Out of scope: landscape; a different margin per side; detecting curved screens or turning the setting on by itself; a margin under the keyboard; one-handed mode (`one-handed-mode` idea); a slider with any value (later, with the style screen's live preview); widening the emoji tabs; version bump and release.
Verify: local (needs: KVM emulator)

Owner decision, session 2026-12-20: fixed options None (default), 8, 12 and 16 dp; a touch in the margin does nothing; the emoji tabs' row could ignore the margin only if its tabs stayed inside it, and they don't (Assumptions).

## Requirements

At 360 dp, 10 keys per row (the widest row of every layout; plate = key − 6 dp gap):

| Margin per side | Key, drawn and touched | Plate | Word slot in the strip | Emoji columns | Emoji tab |
|---|---|---|---|---|---|
| None, 0 dp (today) | 36 dp | 30 dp | 104 dp | 7 | 40 dp |
| Small, 4 dp | 35.2 dp | 29.2 dp | 101.3 dp | 7 | 39.1 dp |
| Medium, 8 dp | 34.4 dp | 28.4 dp | 98.7 dp | 7 (cells 48 dp) | 38.2 dp |
| Large, 12 dp | 33.6 dp | 27.6 dp | 96 dp | 6 | 37.3 dp |

ADDED typing/R17 Side margins: in portrait, the margin chosen in settings/R3 is left free on both sides. Everything the user aims at is drawn and touched in the width between the margins: the keys of every page, the number row's digits, the pads, the suggestion strip's slots, the emoji panel (tabs, grid, bar) and the emoji search bar with its results. Backgrounds (weave, number row band) still reach the screen edges. Press and long-press popups stay inside the margins. The margin is the same in every field, page and mode, so nothing moves sideways between them.
- Touches in the margin: one that starts there does nothing, as if it hadn't happened, and doesn't reach the app. No key, slot, tab or button takes it, there is no feedback, and it doesn't disturb the other fingers: it doesn't commit the key being held (typing/R4), close a popup or stop a repeat. A finger that starts on a key and slides into the margin has left the key (typing/R4); a gesture already under way goes on.
- Narrow screens: the margin is at most (width − 320 dp) / 2 and never below 0, so 10 keys keep 32 dp each. From 352 dp wide every option is whole; at 340 dp Medium and Large leave 10 dp; at 320 dp there is none.
- System insets: the margin is measured from the edges of the keyboard's own window and adds nothing to the system's; the space for the navigation bar is as today. The keyboard's height never changes.
- Landscape: no margin whatever the setting; there the left and right edges are the phone's top and bottom, which aren't curved.
- AC1 es and en, 360 dp, number row on and off, each page, email, URL, password and the pads × every option → plates and hit areas between the margins, the outer hit areas ending exactly at them, key widths as in the table, every hit area ≥ 32 × 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "side margins keep the minimum key size"
- AC2 Width 320, 340, 352 and 411 dp with Large → margin 0, 10, 12 and 12 dp; 340 dp with Small → 4 dp; 330 dp with Medium → 5 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "margin shrinks on narrow screens"
- AC3 None → frames of every page identical to the parent commit's · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "no margin changes nothing"
- AC4 Each option, every row of every page and pad: 1 dp outside each margin → no key (index −1); 1 dp inside → the outer key, or nothing on a pad's empty slot · test: app/src/test/kotlin/io/github/acdc14/lino/layout/HitTestTest.kt "margins take no touch"
- AC5 Large, portrait: the bottom row has the same bounds on letters, symbols and symbols2; height and insets equal to None's in letters, symbols, panel and search, the margins inside the touchable region · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "side margins keep height and insets"
- AC6 Landscape with Large → same frame as None · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "no side margins in landscape"
- AC7 Large: hold "a", "p", "." and "," → popup fully between the margins, its first item still over the key where editing/R2 says so (047), items ≥ 32 × 48 dp, shortcut items 48 × 48 dp; sliding selects each one · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "popup stays inside the side margins"
- AC8 Large, every page: no press popup covers a neighbouring plate or enters the margins · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popups with side margins"
- AC9 Large: tap in the margin beside "q", "a", "p" and delete → nothing typed, no pressed state, sound or vibration. With a finger resting in the margin: "hola" types as usual and holding delete repeats; "h" held when the finger lands there → not committed until its own lift; a popup open then → stays open and commits on lift · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "finger in the margin changes nothing"
- AC10 Each option: strip with and without the emoji slot → slots between the margins with the table's widths, emoji slot 48 dp; a tap in the margin beside a filled slot picks nothing · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "slots keep inside the side margins"
- AC11 Each option: tabs, grid cells (≥ 48 × 48 dp, columns as in the table) and the bar's buttons between the margins, "Clear" and "Undo" whole in en and es; a tap or a drag that starts in the margin does nothing · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "panel keeps inside the side margins"
- AC12 Large, emoji search: ABC, query box and results between the margins; scrolled to the end, the last result is fully visible; a tap in the margin does nothing · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "search keeps inside the side margins"
- AC13 TalkBack with Large: every node of keys, strip, panel and search lies between the margins; exploring the margin finds none · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "no nodes in the side margins"
- AC14 Font scale 2.0, low height, Large → every label, icon and key hint (editing/R9, 047) inside its plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "labels fit with side margins"
- AC15 Captures at 360 dp, light and dark: None and Large in letters with the number row and a full strip, symbols, number pad, emoji panel, emoji search, popups of "q" and "p"; Small and Medium in letters; landscape with Large → margins even, backgrounds to the edge, nothing clipped · manual: `.evidence/048/`

MODIFIED typing/R4 Touch: "Hit areas tile the keyboard (a touch in a gap goes to the nearest key)" becomes "Hit areas tile the keyboard between the side margins (typing/R17; a touch in a gap goes to the nearest key)". ACs unchanged.

MODIFIED settings/R3: new row "Side margins | none 0, small 4, medium 8, large 12 dp per side (theme/R1) | none". Rest unchanged.
- AC12 Empty store → none; "small", "medium" and "large" → themselves; "garbage" → none, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "side margins default to none"
- AC13 Row in Typing, right after "Keyboard height", with the current value; tap → dialog with the four options; choose → stored; labels in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "side margins choice"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC14 Row and dialog at 360 dp, en and es, light and dark → nothing clipped · manual: `.evidence/048/settings/`

MODIFIED settings/R4: "side margins" joins the settings applied at the next show (portrait only, typing/R17). ACs unchanged except AC1, which covers it.

MODIFIED theme/R1 Token set: adds "side margin none 0 · small 4 · medium 8 · large 12 dp per side". ACs unchanged.

MODIFIED suggestions/R8: "(104 dp each at 360 dp)" becomes "(104 dp each at 360 dp without side margins, typing/R17)". ACs unchanged.

MODIFIED emoji/R8: "7 columns at 360 dp (cells about 50 × 48 dp)" adds "without side margins; typing/R17 with them". ACs unchanged.

MODIFIED emoji/R2 Panel: after the category tabs, adds "(9 tabs sharing the width between the side margins, 48 dp tall: 40 dp wide each at 360 dp without margins, 37.3 dp with the largest, an exception to the 48 dp minimum)". ACs unchanged.

## Lenses
security ✗ · ui ✓ · data ✓ one new prefs key, no migration · performance ✗ geometry is computed on size or setting changes, as today · ops ✗ · testing ✓

## Assumptions
- ui: copy → "Side margins": "None", "Small", "Medium", "Large" / "Márgenes laterales": "Ninguno", "Pequeño", "Mediano", "Grande".
- ui: option set → fixed, 4 options, in the single-choice dialog "Keyboard height" uses; mockup → none, no new screen.
- ui: motion → none; it applies at the next show like the height.
- ui: narrower keys → same limits as today (≥ 32 × 48 dp, with a press popup); on a 411 dp wide phone Large leaves keys of 37.9 dp.
- ui: emoji tabs → they can't ignore the margin: 9 tabs of 40 dp fill the 360 dp, so 4 to 12 dp of the first and the last would sit in the margin, where touches do nothing. They go inside like the rest. They are under the 48 dp minimum today too, with no exception recorded; the new one covers both.
- ui: TalkBack → nodes keep matching the hit areas, so there are none in the margins.
- ui: more misses at the edges → a thumb that lands outside "q" or "p" types nothing, while today the edge still counts; the owner chose it (session 2026-12-20).
- Pads use the same margin, though their keys are far wider than 32 dp: one rule for every field.
- Gestures measure finger travel, not position: unchanged.
- The setting has no effect on a 320 dp wide screen and the larger options less on one under 352 dp; settings doesn't say so (rare: a phone at its largest display size).
- data: stored by name, so the dp values can change later without a migration; an older version ignores the key.
- testing: levels → unit for geometry and settings, captures for the look; error cases → invalid stored value, narrow screen, empty pad slot, finger resting in the margin. How it feels on a curved screen is for the owner's phone test of the next beta: an emulator can't show it.

## Plan
1. `theme/Tokens.kt`: `SideMargin` enum with its dp and the cap for a width.
2. `layout/KeyboardGeometry.kt`: `place` lays the rows out and ends the outer hit areas at the margins; `keyAt` no longer gives the last key up to the width.
3. `ime/KeyboardView.kt` and `ime/LongPress.kt`: margin property; pointers that go down in it are ignored until they lift; popups clamped between the margins.
4. `ime/ImeFrame.kt`: hands the margin to `SuggestionStripView`, `EmojiPanelView` and `EmojiSearchBar`.
5. `Settings`, `SettingsRepository`, `SettingsScreen`, strings en and es; `LinoInputMethodService.onStartInputView`, none in landscape.
6. `docs/design-system.md`: token and components; `docs/decisions.md`: the setting (fixed options, margin inert) and, in Exceptions, "ui-ux.md: touch targets ≥ 48 dp | Emoji category tabs: ≥ 36 dp wide, 48 dp tall | 9 tabs share the width; today 40 dp at 360 dp, less with side margins (owner)".
- Tests: in the files above.
- Risks: a pointer ignored in the margin still counts in the touch events, so the first finger on a key can arrive as a second pointer (AC9); with Small the 7 emoji columns fit exactly, so check them at several densities (AC11).

## Result
- Approved: in session, 2026-12-20
- Build: check passes (`.setout/run-check.sh`); new unit tests for every AC in KeyGeometryTest, HitTestTest, TouchTest, LongPressTest, PopupTest, InsetsTest, SettingsApplyTest, SuggestionStripTest, EmojiPanelTest, EmojiSearchTest, KeyboardAccessibilityTest, SettingsRepositoryTest, SettingsScreenTest.
- Fixed during build: emoji search results cut by a margin left their TalkBack node inside it; nodes are now clipped to what shows (AC13 caught it).
- Verify: captures on the reference emulator (360 dp), `SideMarginsCaptureE2ETest`: none and large in letters with the number row and strip, symbols, number pad, emoji panel, emoji search, popups of q and p; small and medium letters; landscape with large; settings row and dialog in en and es; light and dark. Margins even, backgrounds to the edge, nothing clipped, landscape unchanged. Ready for the owner's visual review.
- How it feels on a real curved screen is for the owner's phone test of the next beta.
- Review ui: PASS — Large captures light and dark: margins even at 16 dp (before the 4 / 8 / 12 change), keys, strip slots, emoji tabs, bar and search inside them, backgrounds to the edge, nothing clipped; landscape matches None; es settings dialog not clipped.
- Review data: PASS — `side_margins` stored by name with the existing helpers, invalid or missing → none, other settings kept, written only when changed; older stores need no migration, a downgrade ignores the key.
- Review testing: PASS — AC4 (margin accepted in `keyAt`) and AC9 (`ignoresMargin` disabled) broken on purpose: their tests fail; files restored.
- Owner decision: options 4, 8 and 12 dp instead of 8, 12 and 16 (16 dp was wider than curved edges) · session 2026-12-20, after the captures. Tests, tables and captures updated.
