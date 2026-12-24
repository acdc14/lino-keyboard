# 058 One-handed mode · typing, editing, theme, emoji, suggestions · M

Goal: On a wide phone, the whole keyboard can be narrowed and docked to the left or right edge, so one thumb reaches every key.
Depends on: typing/R4, R11, R17 (003, 048), editing/R6 (029, 037), theme/R1, R10 (002, 020), emoji/R2, R3 (009, 049), suggestions/R8, R11 (027, 041)
Out of scope: landscape; a floating or split keyboard (out of scope in `product.md`); dragging to choose the width; a lower keyboard (the height setting exists); showing the app beside the keys; turning it on by itself; gestures to enter or leave.
Verify: local (needs: KVM emulator)

## Requirements
ADDED typing/R19 One-handed mode: in portrait, the keyboard is drawn and touched in a narrower area docked to the left or right edge of its window. The rest of the width is the side strip.
- Size: the docked area is 80 % of the window's width, at least 304 dp. Everything aimed at keeps to it: the keys of every page, the pads, the suggestion strip's slots, the emoji panel and the emoji search. Backgrounds (weave, number row band) still reach the screen edges, as with side margins. The keyboard's height and insets never change.
- Side strip: two buttons, one above the other, centered in the height of the keys: change side (a chevron pointing to the free side) and full size. Each is at least 48 × 48 dp. Everywhere else in the side strip a touch behaves as in a side margin (typing/R17): it does nothing, doesn't reach the app and doesn't disturb the other fingers.
- Side margins (typing/R17): only the docked edge keeps the chosen margin. It comes out of the side strip, not of the keys, and is capped so the strip keeps 48 dp (at 360 dp, at most 8 dp).
- Where: every field, page and mode, passwords included, so nothing moves between them. Not in landscape, nor in a window narrower than 360 dp: there the keyboard is full width, and the choice is kept for when it fits again.
- State: on or off, and the side, are kept in the prefs store across fields, shows and restarts. Off by default; the first time it docks to the right, afterwards to the last side used. An invalid stored value gives off and right.
- Changing: it applies at once, with the page, the field's text and the current word unchanged. A key held by another finger commits first, as in fast rollover (typing/R4); a gesture under way is cancelled.

| Window | Keyboard | Key | Side strip | Word slot (with emoji slot) | Emoji tab |
|---|---|---|---|---|---|
| 360 dp | 304 dp | 30.4 dp | 56 dp | 85.3 dp | 33.8 dp |
| 380 dp | 304 dp | 30.4 dp | 76 dp | 85.3 dp | 33.8 dp |
| 411 dp | 328.8 dp | 32.9 dp | 82.2 dp | 93.6 dp | 36.5 dp |

- AC1 es and en, 360, 380 and 411 dp, both sides, every page, email, URL, password and the pads, number row on and off → widths as in the table, every key inside the docked area, hit height ≥ 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "one-handed keeps keys in the docked area"
- AC2 Mode off → frames of every page identical to the parent commit's · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "one-handed off changes nothing"
- AC3 On and off, each page, emoji panel and search → same height and insets, side strip inside the touchable region · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "one-handed keeps height and insets"
- AC4 Tap in the side strip outside its buttons, also with a key held → nothing typed, no feedback, the held key commits on its own lift · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "side strip takes no touch"
- AC5 "hol" typed, change side, then full size → layout changes at once, "hol" still the current word, field text unchanged; same on symbols and in the emoji panel, which stay open · test: app/src/test/kotlin/io/github/acdc14/lino/ime/OneHandedTest.kt "buttons change side and size"
- AC6 A key held, then a button pressed with another finger → the held key commits as in typing/R4 before the change, nothing is typed after it; a cursor or delete gesture under way when the mode changes → cancelled · test: app/src/test/kotlin/io/github/acdc14/lino/ime/OneHandedTest.kt "changing with a finger down"
- AC7 On, docked left, new service instance → on and left; stored "garbage" → off, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/ime/OneHandedTest.kt "state survives restart"
- AC8 On, rotate to landscape → frame identical to off; back to portrait → on again; window of 340 dp → full width · test: app/src/test/kotlin/io/github/acdc14/lino/ime/OneHandedTest.kt "full width in landscape and narrow windows"
- AC9 Side margins Large at 360 dp, docked right → 8 dp free at the right edge, side strip 48 dp, keys as in the table; full size again → margins as in typing/R17 · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "one-handed with side margins"
- AC10 Hold "q", "p", "." and "," on each side → popups inside the docked area, items reachable by sliding; press popups cover no neighbouring plate · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popups stay in the docked area"
- AC11 Font scale 2.0, low height, 360 dp → every label, icon and hint inside its plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "labels fit in one-handed mode"
- AC12 Emoji panel and search at 360 dp → tabs, grid (6 columns, cells ≥ 48 × 48 dp), bar with "Clear" or "Undo", query and results inside the docked area, nothing clipped in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "panel fits in one-handed mode"; app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "search fits in one-handed mode"
- AC13 TalkBack: every node inside the docked area; the two buttons are nodes labeled "Move keyboard to the left" or "right" and "Full-size keyboard"; each change is announced · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "one-handed nodes and announcements"
- AC14 E2E: hold the comma, choose one-handed, type "hola", change side, type "hola", full size → field "holahola" · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/OneHandedE2ETest.kt "typesOnBothSides"
- AC15 Captures at 360 and 411 dp, light and dark, left and right: letters with number row and full strip, symbols, number pad, password, emoji panel, emoji search, comma menu → nothing clipped, buttons clearly apart from the keys · manual: `.evidence/058/`

MODIFIED editing/R6 Comma shortcuts: a third item, after "Lino settings": "One-handed mode" (`dock_to_right` icon), layout data id `one_handed`. It turns the mode on, or off when it is on. Absent in landscape and in a window narrower than 360 dp; present while the device is locked. The first items stay the same, so hold and lift does what it does today, except with one language on a locked device, where the menu had no item and now has this one. AC1, AC3, AC5 and AC8 list it.
- AC12 Portrait → item last, icon and label; landscape → absent; choosing it twice → on, then off, nothing inserted · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "one-handed item"

MODIFIED typing/R4 Touch: "between the side margins (typing/R17…)" adds "or in the docked area (typing/R19)". ACs unchanged.

MODIFIED typing/R11 Size and layout: "every key's hit area ≥ 32 dp wide" adds "(in one-handed mode ≥ 30.4 dp, typing/R19)". ACs unchanged.

MODIFIED typing/R17 Side margins: adds "In one-handed mode only the docked edge has it (typing/R19)". ACs unchanged.

MODIFIED theme/R1 Token set: adds "one-handed width 80 %, at least 304 dp; side strip at least 48 dp". ACs unchanged.

MODIFIED emoji/R2 Panel: tab widths add "33.8 dp in one-handed mode at 360 dp". ACs unchanged.

MODIFIED suggestions/R8: "104 dp each at 360 dp without side margins" adds "nor one-handed mode (typing/R19)". ACs unchanged.

## Mockup
```
Docked right (360 dp)                 Comma menu
┌──────┬────────────────────────────┐  ┌────┬────┬────┐
│      │  hola   │  holas  │ holan  │  │ 🌐 │ ⚙  │ ▯▌ │
│      ├────────────────────────────┤  └────┴────┴────┘
│      │ q  w  e  r  t  y  u  i  o  p│  language, settings,
│  ‹   │  a  s  d  f  g  h  j  k  l ñ│  one-handed
│  ⤢   │  ⇧  z  x  c  v  b  n  m   ⌫│
│      │ ?123  ,  ☺    español  . ↵ │
└──────┴────────────────────────────┘
```

## Lenses
security ✗ no new data beyond a layout preference; a password field shows the same keys · ui ✓ · data ✓ two prefs keys, no migration · performance ✗ geometry is computed on change, as today · ops ✗ · testing ✓

## Assumptions
- Owner, in session, 2026-12-24: 80 % of the width, never under 304 dp, with the key width exception below; turned on from the comma menu only, no settings row; usable with either hand.
- ui: copy → item "One-handed mode" / "Modo a una mano"; buttons "Move keyboard to the left" / "Mover el teclado a la izquierda", "Move keyboard to the right" / "Mover el teclado a la derecha", "Full-size keyboard" / "Teclado a tamaño completo"; announcements "Keyboard on the left" / "Teclado a la izquierda", "Keyboard on the right" / "Teclado a la derecha", "Full-size keyboard" / "Teclado a tamaño completo".
- ui: components → side strip button, new in `docs/design-system.md` and `docs/design/`: 24 dp icon in `text` on the keyboard background, pressed = key pressed fill, feedback of a plain key. Icons `chevron_left`, `chevron_right`, `open_in_full`, `dock_to_right`, all in the pinned Material Symbols commit.
- ui: motion → none: the keys must be where they are drawn from the next frame, like the height and the margins.
- ui: dense surfaces → comma menu of 3 cells of 48 dp in one row; press popup and long-press rows as today, clamped to the docked area.
- ui: Keyboard style drawing and test field → the drawing is always full width; the test field shows the mode as any field does.
- Exceptions to add to `docs/decisions.md` with the owner's approval of this spec: keys ≥ 30.4 dp wide, and emoji tabs ≥ 33.8 dp wide, in one-handed mode (today 32 and 36 dp).
- `product.md` Scope doesn't name one-handed mode in or out; Close adds it to the utility features.
- data: stored by name (`one_handed`: on or off; `one_handed_side`: left or right); an older version ignores them.
- testing: error cases → invalid value, narrow window, landscape, finger down. Real reach is for the owner's phone test of the next beta.

## Plan
1. `theme/Tokens.kt`: `DockSide`, `OneHanded` and `SideInsets` (left and right, from window, margin and side); `layout/KeyboardGeometry.kt` and every view take the insets instead of one margin.
2. `ime/ImeFrame.kt` works them out on measure and lays out the new `ime/SideStripView.kt` beside the keys; `ime/OneHandedMode.kt` keeps the two prefs.
3. `ime/KeyboardView.kt` `fingerBeside()`: a press on a side button is another finger, so held keys commit and gestures end; `ime/LongPress.kt` clamps to the docked area.
4. `layout/Layout.kt` `Shortcut.ONE_HANDED`, both layouts' comma, strings, four icons, `ime/LinoInputMethodService.kt`.
5. `docs/design-system.md`, `docs/design/`, `docs/layouts.md`, `docs/decisions.md` (exceptions).
- Tests: as listed.
- Risks: the insets replace a value every view used, so off must be pixel for pixel as before (AC2); two views share one touch stream (AC4, AC6).

## Result
- Approved: in session, 2026-12-24
- Spec recheck: still right. Only 057 merged since the specs were written, and it touches the settings bars. No decision changed.
- Build: unit tests and `.setout/run-check.sh` pass. A device locked with one language now has a comma menu (one-handed mode), as the spec says: its older tests moved to landscape. The chevrons drop `autoMirrored`: they point to a physical side.
- Verify: `OneHandedE2ETest` passes on the emulator. Captures in `.evidence/058/360/` and `.evidence/058/411/` (28 each, `OneHandedCaptureE2ETest`): letters with number row and full strip, symbols, number pad, password, comma menu, emoji panel and search, light and dark, both sides. `letters-right-dark-360` was taken just before the strip drew its emoji; the next capture shows it. At 360 dp a long third word is shortened ("gatopar…"), as the strip does with any word wider than its slot. `tools/e2e.sh`: 69 of 70; `settingsPassAccessibilityChecks` failed once on faded text in the settings, which this change doesn't touch, and passed 4 of 4 alone: a full green run is still needed.
- Review data: PASS — both keys stored by name in the atomic store and independent of each other; invalid or missing gives off and right; older versions ignore them; no migration, no personal data.
- Review ui: PASS — buttons 48 dp, 8 dp apart and clear of the keys in light and dark; every page inside the docked area; copy, TalkBack labels, design system and guide match. Noted: the buttons are centered in all the key rows, number row included; no capture shows them pressed (the guide does).
- Review testing: PASS — dropping `fingerBeside()` (AC6) failed "changing with a finger down" and "a delete gesture ends without deleting"; dropping the docked margin's cap (AC9) failed "one-handed with side margins" alone; files restored. No coverage lost in the adapted tests.
- Close: editing/R9 and its AC4 now say the menu is empty only where one-handed mode is absent (landscape), which follows from the approved editing/R6.
