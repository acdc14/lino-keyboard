# 063 Emoji recents guard · emoji · S

Goal: The emoji recents take at most 3 rows and can't be cleared by an accidental tap: clearing takes a press and hold, and can be undone until the panel closes.
Depends on: emoji/R4, R7 (009, 032), typing/R17, R19 (048, 058), settings/R3 (long-press delay, 008), suggestions/R8 (027)
Out of scope: the number of recents stored (30) and their format; how suggestions use them; deleting a single recent; an export; the clipboard panel's "Clear", which shares the bar's code and keeps working with one tap; the other bar buttons and the tabs.
Verify: local (needs: KVM emulator for the captures)

Requirement change to emoji/R4 (owner, 2026-12-27: recents cleared by accident). Today "Clear" fills all the space between search and delete and clears on one tap, and using another emoji loses "Undo".

## Statements affected
| Where | Says today | With this change |
|---|---|---|
| `docs/security.md`, Accepted risks | "Recent emoji have no export: 30 visible emoji, clearable in the panel" | "Recent emoji have no export: at most 30 emoji, the newest 3 rows visible in the panel, all cleared there by holding Clear" (063) |
| `docs/security.md`, Personal data, Recent emoji | "Rolling, last 30; clearable in the panel" | adds "cleared ones stay in memory for Undo until the panel closes" |
| `docs/design-system.md`, Emoji | "plus "Clear"/"Undo" text on the recents tab" | the 3-row limit and the button: size, gap, pressed fill, hint |

Not affected: `PRIVACY.md` and the app's privacy texts ("the last 30 you used", "in the emoji panel, clear the recents" stay true); `docs/product.md`; `docs/design/` (its images don't show this button); emoji/R2, R5, R6, R7, R8, suggestions/R8 and clipboard/R3 keep their text and ACs. Tests that clear with a tap hold instead (`RecentsTest`, `EmojiSuggestionsTest`).

## Requirements
MODIFIED emoji/R4 Recents: the first tab, last 30 distinct emoji, newest first (re-using moves to the front), persisted in the prefs store (version, `.bak`, validated: unknown entries dropped). The panel shows the newest ones that fit in 3 rows (21 with 7 columns, 18 with 6); the store and the emoji suggestions (suggestions/R8) keep all 30. Not updated in fields where the field policy turns learning off. Empty → "Emoji you use appear here". Each use is written to the store when it happens, but the panel shows the recents as they were when it opened: while it stays open (its search included), taps never reorder, add or drop the cells on screen, and an emoji used for the first time shows only from the next open. The panel closes with ABC, back, or when the keyboard hides; the next open shows the current order.
- Clear: holding "Clear" for the long-press delay (settings/R3) empties the stored list, all 30, and the visible one at once. The clear happens while the finger is still down; "Undo" takes the button's place and that finger's lift does nothing. A tap (lifting on the button sooner) deletes nothing and changes the text to "Hold to clear" ("Mantén para borrar") for 2 s; another tap starts the 2 s again, and the hint can be held like "Clear". The hint also goes when another tab shows, the panel closes or the recents are cleared. Sliding off the button, a cancelled touch, or the panel closing or the keyboard hiding during the hold clears nothing and shows no hint.
- Undo: one tap. It replaces "Clear" until it is used or the panel closes, also after using other emoji (panel, search or strip). It restores, in the store and on screen at once, the emoji used since the clear, newest first, then the cleared ones in their order: distinct, at most 30.
- Button: starts where search ends and is as wide as its text plus 8 dp (Spacing S) on each side, at least 48 × 48 dp, always ending 8 dp or more before delete; the side padding gives way first. The rest of the bar takes no touch. The hint uses key label small, on one line or, when it doesn't fit, two, never cut; "Clear" and "Undo" keep strip text. Pressed = key pressed fill, key radius. Feedback on touch down only, like every long press (typing/R9).
- TalkBack: the button reads "Clear recent emoji" or "Undo", never the hint. Activating it clears directly, with "Undo" available. (009, 032, 063)
- AC5 (modified) Hold Clear, then tap Undo → recents restored, "Clear" back; hold Clear and close → empty, and no Undo at the next open · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "clear with undo"
- AC11 (modified) Panel open, recents 😀 🐱: tap 🍔, hold Clear → visible recents empty; Undo → visible 🍔 😀 🐱 at once · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "clear and undo refresh at once"
- AC13 30 recents stored → the newest 21 show in 3 rows at 360 dp, the newest 18 with the Large side margin and in one-handed mode, all 30 in landscape (640 dp); the store holds 30 in all of them · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "panel shows three rows of recents"
- AC14 Recents 😀 🐱, one tap on Clear → visible and stored recents unchanged, the button shows the hint; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "one tap clears nothing"
- AC15 Each long-press delay (200, 300, 500 ms): held just under it → nothing cleared; reaching it → cleared with the finger still down, and lifting then doesn't undo · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "clear follows the long-press delay"
- AC16 Slide off the button before the delay (also coming back to it), touch cancelled, keyboard hidden while holding → after the delay nothing is cleared and no hint shows · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "leaving the button cancels the clear"
- AC17 Hint: gone 2 s after the last tap; gone at once after changing tab and back, and after closing and reopening; held while it shows → cleared · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "hold hint goes away"
- AC18 Recents 😀 🐱 🍔: hold Clear, use 🐶, then 🐱 → Undo still offered and visible recents empty; Undo → 🐱 🐶 😀 🍔, visible and stored. 30 recents, clear, use a new one, Undo → the new one, then the first 29 · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "undo keeps the emoji used since the clear"
- AC19 360 dp, font scale 1.0 and 2.0, en and es, each side margin and one-handed on both sides: "Clear", the hint and "Undo" → text whole inside the button, button at least 48 × 48 dp and no wider than its text plus 16 dp (or 48 dp), 8 dp or more before delete; a tap in that gap does nothing · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "clear button fits its text away from delete"
- AC20 TalkBack: click action on the button, and lifting on it while exploring by touch → recents cleared, node reads "Undo"; click again → restored; with the hint showing the node still reads "Clear recent emoji" · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/EmojiAccessibilityTest.kt "clear recents without holding"
- AC21 The hint's key exists in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC22 Captures at 360 dp, light and dark, en and es, with 30 recents: 3 rows with "Clear", pressed, the hint, "Undo"; the hint one-handed and with the Large margin, at font scale 1.0 and 2.0 → nothing clipped, clearly apart from delete · manual: `.evidence/063/`

## Security
- Recent emoji are personal data (low sensitivity). Nothing new is collected or stored; a clear still empties the stored list at once, including the entries that aren't visible.
- Cleared emoji stay in memory only until Undo or the panel closes (as today); they are never logged.

## Lenses
security ✓ recent emoji: accepted risk reworded · ui ✓ · data ✗ same store, format and limit · performance ✗ · ops ✗ · testing ✓

## Assumptions
- Hold duration? → the user's long-press delay (default 300 ms), as for keys and the strip; no new setting. At "Short" (200 ms) a slow tap can clear; Undo covers it.
- How long the hint lasts? → 2 s, about a short system toast; not an animation, so it doesn't follow the animator scale.
- What animates? → nothing: texts change in place, like Clear and Undo today.
- Pressed fill on the button? → the one of clipboard rows and strip slots, so the hold is seen to start.
- Vibration when the hold completes? → none: no long press in Lino has it.
- Mockup? → none: same bar, one button changes.
- E2E? → none new: the critical flow (search, insert, recents) doesn't change; the hold runs on the emulator for the captures.

## Plan

## Result
