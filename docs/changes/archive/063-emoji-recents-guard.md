# 063 Guarded clear in the emoji and clipboard panels · emoji, clipboard · M

Goal: Neither the emoji recents nor the clipboard history can be cleared by an accidental tap: clearing takes a press and hold, on a button set apart from delete. The emoji recents take at most 3 rows.
Depends on: emoji/R4, R7 (009, 032), clipboard/R2, R3 (059), typing/R17, R19 (048, 058), settings/R3 (long-press delay, 008), suggestions/R8 (027)
Out of scope: how many recents (30) or copied texts (20, 1 hour) are kept, and how; how suggestions use the recents; deleting a single recent; a recents export; deleting one copied text, which stays one tap with Undo; how long the clipboard's Undo lasts; the other bar buttons and the tabs.
Verify: local (needs: KVM emulator for the captures)

Requirement change (owner, 2026-12-27: recents cleared by accident; the same day, the clipboard's button included). Today "Clear" fills all the free space of the bar, up to delete, and clears on one tap; in the emoji panel, using another emoji also loses "Undo".

## Statements affected
| Where | Says today | With this change |
|---|---|---|
| `docs/security.md`, Accepted risks | "Recent emoji have no export: 30 visible emoji, clearable in the panel" | "Recent emoji have no export: at most 30 emoji, the newest 3 rows visible in the panel, all cleared there by holding Clear" (063) |
| `docs/security.md`, Personal data, Recent emoji | "Rolling, last 30; clearable in the panel" | adds "cleared ones stay in memory for Undo until the panel closes" |
| `docs/security.md`, Personal data, Copied texts | "deletable in the panel" | adds "deleted ones stay in memory for Undo until the next change, their hour or the panel closing" (already so since 059) |
| `docs/design-system.md`, Emoji and Clipboard panel | "Clear"/"Undo" text in the bar | the 3-row limit, and the shared button: place, size, pressed fill, hint |
| `docs/design/` (`guide.html`, `screens.png`, `components.png`) | clipboard bar with "Clear" centered in the free space | the button in its new place; its states (normal, pressed, hint, Undo) in the components |

Not affected: `PRIVACY.md` and the app's privacy texts ("in the emoji panel, clear the recents", "in its panel, one by one or all at once" stay true); the clipboard setting's hint; `docs/product.md`; emoji/R2, R5–R8, suggestions/R8 and clipboard/R1, R2 keep their text and ACs. Tests that clear with a tap hold instead (`RecentsTest`, `EmojiSuggestionsTest`, `ClipboardPanelTest`).

## Requirements
ADDED emoji/R9 Clear button, the same in the bar of the emoji panel (recents tab, emoji/R4) and of the clipboard panel (clipboard/R3). "List" is the recents or the copied texts.
- Clear: holding "Clear" for the long-press delay (settings/R3) clears the whole list at once, with the finger still down; "Undo" takes the button's place and that finger's lift does nothing. A tap (lifting on the button sooner) deletes nothing and changes the text to "Hold to clear" ("Mantén para borrar") for 2 s; another tap starts the 2 s again, and the hint can be held like "Clear". The hint also goes when the list changes, another tab shows or the panel closes.
- Cancel: sliding off the button, a cancelled touch, the list changing, or the panel closing or the keyboard hiding during the hold clears nothing and shows no hint.
- Undo: one tap. How long it lasts and what it restores is each panel's (emoji/R4, clipboard/R3).
- Place and size: it starts where the button before it ends (search, or ABC in the clipboard panel) and is as wide as its text plus 8 dp (Spacing S) on each side, at least 48 × 48 dp, always ending 8 dp or more before delete; the side padding gives way first. The rest of the bar takes no touch. The hint uses key label small, on one line or, when it doesn't fit, two, never cut: with a large font it shrinks, never under its normal size, to keep 4 dp from the fill's sides and 2 dp from its top and bottom; "Clear" and "Undo" keep strip text. While "Clear" or the hint is pressed, and while the hint shows, the button is filled with the accent (accent pressed under the finger, key radius) and its text is on accent; "Undo" pressed = key pressed fill, key radius. Feedback on touch down only, like every long press (typing/R9).
- TalkBack: the button reads what it clears ("Clear recent emoji", "Clear clipboard history") or "Undo", never the hint. Activating it clears directly, with "Undo" available. (063)
- AC1 Both panels, each long-press delay (200, 300, 500 ms): held just under it → nothing cleared; reaching it → cleared with the finger still down, and lifting then doesn't undo · test: app/src/test/kotlin/io/github/acdc14/lino/panel/ClearButtonTest.kt "clear follows the long-press delay"
- AC2 Both panels: slide off the button before the delay (also coming back to it), touch cancelled, keyboard hidden while holding → after the delay nothing is cleared and no hint shows · test: app/src/test/kotlin/io/github/acdc14/lino/panel/ClearButtonTest.kt "leaving the button cancels the clear"
- AC3 Both panels, hint: gone 2 s after the last tap; gone at once after closing and reopening and, in the emoji panel, after changing tab and back; held while it shows → cleared · test: app/src/test/kotlin/io/github/acdc14/lino/panel/ClearButtonTest.kt "hold hint goes away"
- AC4 Both panels at 360 dp, font scale 1.0 and 2.0, en and es, each side margin and one-handed on both sides: "Clear", the hint and "Undo" → text whole inside the button, 4 dp from its sides and 2 dp from the fill's top and bottom, button at least 48 × 48 dp and no wider than its text plus 16 dp (or 48 dp), 8 dp or more before delete; a tap in that gap does nothing · test: app/src/test/kotlin/io/github/acdc14/lino/panel/ClearButtonTest.kt "button fits its text away from delete"
- AC5 TalkBack, both panels: click action on the button, and lifting on it while exploring by touch → list cleared, node reads "Undo"; click again → restored; with the hint showing the node still reads what it clears · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/EmojiAccessibilityTest.kt "clear recents without holding"; app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "clear clipboard without holding"
- AC6 The hint's key exists in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC7 Captures at 360 dp, light and dark, en and es, of both panels, with 30 recents and with several copied texts: "Clear" (recents in 3 rows), pressed, the hint, "Undo"; the hint one-handed and with the Large margin, at font scale 1.0 and 2.0 → nothing clipped, clearly apart from delete · manual: `.evidence/063/`
- AC8 Both panels: "Clear" at rest → no fill; pressed → accent pressed; the hint → accent, pressed → accent pressed; "Undo" → no fill, pressed → key pressed · test: app/src/test/kotlin/io/github/acdc14/lino/panel/ClearButtonTest.kt "the button takes the accent to confirm"

MODIFIED emoji/R4 Recents: the first tab, last 30 distinct emoji, newest first (re-using moves to the front), persisted in the prefs store (version, `.bak`, validated: unknown entries dropped). The panel shows the newest ones that fit in 3 rows (21 with 7 columns, 18 with 6); the store and the emoji suggestions (suggestions/R8) keep all 30. Not updated in fields where the field policy turns learning off. Empty → "Emoji you use appear here". Each use is written to the store when it happens, but the panel shows the recents as they were when it opened: while it stays open (its search included), taps never reorder, add or drop the cells on screen, and an emoji used for the first time shows only from the next open. The panel closes with ABC, back, or when the keyboard hides; the next open shows the current order. "Clear" (emoji/R9) empties the stored list, all 30, and the visible one. "Undo" replaces it until it is used or the panel closes, also after using other emoji (panel, search or strip); it restores, stored and visible at once, the emoji used since the clear, newest first, then the cleared ones in their order: distinct, at most 30. (009, 032, 063)
- AC5 (modified) Hold Clear, then tap Undo → recents restored, "Clear" back; hold Clear and close → empty, and no Undo at the next open · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "clear with undo"
- AC11 (modified) Panel open, recents 😀 🐱: tap 🍔, hold Clear → visible recents empty; Undo → visible 🍔 😀 🐱 at once · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "clear and undo refresh at once"
- AC13 30 recents stored → the newest 21 show in 3 rows at 360 dp, the newest 18 with the Large side margin and in one-handed mode, all 30 in landscape (640 dp); the store holds 30 in all of them · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "panel shows three rows of recents"
- AC14 Recents 😀 🐱, one tap on Clear → visible and stored recents unchanged, the button shows the hint; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "one tap clears nothing"
- AC15 Recents 😀 🐱 🍔: hold Clear, use 🐶, then 🐱 → Undo still offered and visible recents empty; Undo → 🐱 🐶 😀 🍔, visible and stored. 30 recents, clear, use a new one, Undo → the new one, then the first 29 · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "undo keeps the emoji used since the clear"

MODIFIED clipboard/R3 Panel, only its Bar: ABC, "Clear" (emoji/R9) and delete backward, as in the emoji panel. "Clear" takes every item out of the history. Deleting an item, one tap on its button, or clearing shows "Undo" in the place of "Clear" until the next change or the panel closes. Undo never brings back an expired item.
- AC3 (modified) Delete one, Undo → back in its place; hold Clear, Undo → all back; hold Clear, close, open → empty, no Undo; expired meanwhile → not back · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardPanelTest.kt "delete and clear can be undone"
- AC9 Items "b", "a", one tap on Clear → both still listed and kept, the button shows the hint; delete "b", then two quick taps on the button → "b" back and nothing cleared; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardPanelTest.kt "one tap clears nothing"
- AC10 Holding Clear, a text is copied, or an item expires, before the delay → nothing is cleared: the new text and the unexpired ones are listed · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardPanelTest.kt "a change during the hold cancels the clear"

## Security
- Recent emoji (low sensitivity) and copied texts (may hold passwords) are personal data. Nothing new is collected, stored, logged or announced.
- Clearing still takes the whole list out at once: stored recents included, also those not visible.
- What was cleared stays in memory only for Undo. Recents: until Undo is used or the panel closes. Copied texts: as today, also gone with the next change, at their hour, or when the setting is turned off; the emoji's longer Undo isn't extended to them, so they leave memory sooner.

## Lenses
security ✓ recent emoji and copied texts: clearing them, an accepted risk reworded · ui ✓ · data ✗ same stores, formats and limits · performance ✗ · ops ✗ · testing ✓

## Assumptions
- Hold duration? → the user's long-press delay (default 300 ms), as for keys and the strip; no new setting. At "Short" (200 ms) a slow tap can clear; Undo covers it.
- How long the hint lasts? → 2 s, about a short system toast; not an animation, so it doesn't follow the animator scale.
- A list that changes during the hold? → the hold is cancelled, so a text copied meanwhile is never cleared unseen.
- What animates? → nothing: texts change in place, like Clear and Undo today.
- Pressed fill on the button? → the one of clipboard rows and strip slots, so the hold is seen to start.
- Vibration when the hold completes? → none: no long press in Lino has it.
- Mockup? → none: same bars, one button changes.
- E2E? → none new: the critical flows don't change; the hold runs on the emulator for the captures.

## Plan
1. `panel/ClearButton.kt`: text, lines and size. `panel/PanelView.kt`: the hold (a handler, as in the strip), the hint, and what cancels them (`listChanged`, hiding or detaching the view, leaving the button). Both panels use it; the service passes the long-press delay.
2. `EmojiRecents`: Undo outlives new emoji and puts them first. `EmojiPanelView`: 3 rows.
3. Strings; tests that clear with a tap hold instead; `ClearButtonCaptureE2ETest`; `docs/security.md`, `docs/design-system.md` and the visual guide.
- Tests: `ClearButtonTest` (AC1–AC4), `RecentsTest`, `ClipboardPanelTest`, both accessibility tests; AC7 on the emulator.
- Risks: a hold that ends after its panel is gone would clear unseen: hiding or detaching the view drops it. The hint in the narrowest bar: measured with real fonts at both scales.

## Result
- Approved: in session, 2026-12-27
- Spec recheck: 2026-12-30 · against 064–068, 071 and 077 · still right
- Owner decision: the button takes the accent color while it is held and while it asks for the hold · session, 2026-12-30, after the captures
- Tests: the tests of panel, emoji, clipboard, accessibility, strings and emoji suggestions pass
- Verify: emulator, API 36 · AC7, 96 captures of both panels (en and es, light and dark, font scale 1.0 and 2.0, one-handed, Large margin) → nothing clipped, the hint in two lines only where one doesn't fit, always apart from delete; ready to review in `.evidence/063/captures/` · E2E "ClipboardE2ETest" and "EmojiE2ETest" pass · taken before the fix of the destroyed keyboard, which changes nothing on screen
- After the owner's decision: the 96 captures taken again → the accent in every pressed and hint state, on both themes; with a large font the hint touched the edges of the new fill, so it shrinks to keep off them (emoji/R9, AC4). Tests of panel, emoji, clipboard, accessibility and strings pass. The reviews below are from before the color; they weren't repeated
- Security review: 2026-12-30 · the whole diff, following the checklist of `/security-review` by hand (the skill only sees the diff of its own folder) · one finding, from the security reviewer (below): nothing new is stored, logged or announced; Undo for copied texts lasts as before; a hold ends when its list, view or panel changes
- security CONCERNS → fixed: a keyboard destroyed with the clipboard panel open kept what was deleted in memory until its hour (already so since 059); it now goes with the panel, as `docs/security.md` says, with its test in `ClipboardPanelTest`. The accepted risk has its approval date. An explored Undo that turns into Clear before the finger lifts was there before and can be undone: roadmap, accessibility-pass
- ui PASS · place, size, pressed fill, hint and Undo in the captures, texts in en and es, TalkBack labels, tokens, design system and guide
- testing PASS · a tap that clears at once (emoji/R4 AC14, clipboard/R3 AC9) → "one tap clears nothing" fails in both, and three of `ClearButtonTest`; leaving the button without dropping the press (emoji/R9 AC2) → "leaving the button cancels the clear" fails
- Out of scope: the unit tests ran out of memory in CI, in the last class to run (`WeaveTest`); they get 1 GB now instead of the default 512 MB. Whether something in the tests keeps memory it should free is not looked into
