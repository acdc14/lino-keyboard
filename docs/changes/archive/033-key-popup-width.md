# 033 Key press popup width · typing · S

Goal: The key press popup stops covering neighbouring keys: 1.25× the pressed key's width, clamped on each side at the middle of the gap to the next key.
Depends on: typing/R8 (019), field-layouts/R2 (030)
Out of scope: popup height, rise and vertical placement; the label size; when the popup shows (space, function keys, password policy, popup setting); the long-press alternatives popup (editing/R2, sized on its own in `LongPress.kt`); the emoji and strip popups.
Verify: local (needs: KVM emulator for the captures)

Requirement change (owner decision, 2026-12-15, in session): the 1.25× popup, centered and shifted inward at the screen edges, overlaps the neighbouring plates, most visibly on the number pad, whose wide keys overhang their gaps by several dp.

## Requirements
MODIFIED typing/R8 Key press popup: on character keys, an enlarged label above the key while pressed (not on space or function keys); its width is 1.25× the key plate's width, centered on the key, but each side stops at the middle of the gap to the neighbouring key (the key's hit-area edge, R4); a side with no neighbouring key stops at the screen edge minus the XS inset; the popup is clamped, never shifted toward a neighbour. Same rule on every layout and page (letters, symbols, number and phone pads). Top-row popups are fully visible above the keyboard without taking touches from the app. Never shown in fields whose policy turns the popup off (field-layouts/R5, passwords); the popup setting (settings/R4) can't turn it back on. (019, 033)
- AC1 Press "q" → popup with "q" shown above it, hidden on lift · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popup shows while pressed"
- AC2 Top-row popup on the emulator → fully visible, app below still receives taps outside the keyboard · manual: capture in `.evidence/004/`
- AC3 Popup setting on, field of each password variation (text, visible, web, number), press a character key → no popup drawn · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "no popup in password fields even with setting on"
- AC4 Password field, then a plain text field (popup setting on) → pressing "a" shows the popup again · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popup returns after leaving password field"
- AC5 Interior key, plate 30 dp, gaps 6 dp (hit 36 dp) → popup 36 dp wide, left and right exactly at the hit edges; plate 30 dp, gaps 2 dp (hit 32 dp) → popup 32 dp at the hit edges; plate 30 dp with a 20 dp hit margin on each side → popup exactly 37.5 dp, centered on the plate; top and bottom equal the pre-change values in every case · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popup width is clamped at the mid gap"
- AC6 Left edge key (hit from 0) and right edge key (hit to the view width), at 360 dp → the outer side is at least the XS inset from the screen edge, the inner side never past the hit edge, and the popup is not shifted toward the neighbour (its inner side ≤ the hit edge even when the outer side is clamped) · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "edge key popup is clamped, not shifted"
- AC7 Every bundled layout and page at 360 dp (es and en letters, both symbol pages, number pad in each variant, phone pad and its symbols) → no character key's press popup overlaps the plate of another key in its row; regression: fails on the parent commit (number pad) · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "no popup covers a neighbouring key"
- AC8 Popup on "q", "g", "p" (letters) and "1", "5", "." (number pad) at 360 dp, light and dark → no neighbouring plate covered, label centered, outline (dark) intact · manual: captures `.evidence/033/{letters,numpad}-{q,g,p,1,5,dot}-{light,dark}.png`

## Lenses
security ✗ · ui ✓ popup geometry on every layout · data ✗ · performance ✗ the bounds math stays allocation-free in `onDraw` (typing/R12, Lint) · ops ✗ · testing ✓

## Assumptions
- ui: screens and states → none new; the popup's states (shown, hidden, policy off) are unchanged.
- ui: mockup → skipped (small change to an existing component).
- ui: components → the existing press popup; `docs/design-system.md` (Components, key press popup) gets the clamp rule.
- ui: dense or overflowing surfaces, behavior at the screen edges → a side without a neighbour uses the key's hit area, which reaches the screen edge, then the existing XS inset; at 360 dp that matches mirroring the inner half-gap within 1 dp, so no new visual decision. A side next to an empty slot (number pad spacer, field-layouts/R2) stops at the slot boundary like a key's.
- ui: motion → unchanged (no enter animation, short exit).
- ui: copy, navigation, forms → none.
- ui: accessibility → unchanged; TalkBack doesn't read the popup.
- testing: levels → geometry as unit tests on `pressPopupBounds` (synthetic rects) plus one over the real frames of every bundled layout; visual check as captures.
- testing: error cases → a key whose hit is narrower than its plate can't occur (the geometry builds hit ⊇ plate); not tested separately.
- testing: Verify → captures on the Docker emulator.

## Plan
1. `theme/KeyboardPainter.kt`: `pressPopupBounds(plate, hit, width, out)`: width `plate.width() * POPUP_WIDTH` centered on the plate, left `max(centerX - w/2, hit.left, inset)`, right `min(centerX + w/2, hit.right, width - inset)`; vertical math unchanged; no shifting. `pressPopup` takes the hit rect too.
2. `ime/KeyboardView.kt`: pass `keys[i].plate` and `keys[i].hit` to `pressPopup` (line ~505).
3. Long-press popup: not shared. `ime/LongPress.kt` sizes its own bounds (items ≥ the hit width, own edge clamp), so editing/R2 is untouched.
4. `docs/design-system.md`: key press popup line gets the clamp rule.
- Tests: AC5–AC7 in `PopupTest.kt` (the existing top-row test switches to the new signature); AC1–AC4 unchanged.
- Risks: on the letters the popup shrinks from 37.5 to 36 dp at 360 dp (owner's rule); the popup label (30 sp, capped font scale) still fits a 32 dp-wide key's popup, covered by the captures.

## Result
- Build: `pressPopupBounds(plate, hit, width, out)` clamps each side at the key's hit edge and the XS screen inset, no shift; `KeyboardView` and the debug gallery pass the hit rect; design-system line updated. Check: OK.
- Tests: AC5–AC7 in `PopupTest.kt`; with the old formula restored all three fail (AC7: "en LETTERS: q covers w", the edge shift), with the fix they pass.
- Verify: `PopupWidthCaptureE2ETest` (`-e captures true`) on the reference emulator (API 36, 360 dp): OK, 12 captures in `.evidence/033/` (AC8: letters q g p, number pad 1 5 ., light and dark); no neighbouring plate covered, dark outline intact.
- Review ui: PASS · popups stay inside their own key's hit span ("q", "p" don't cover "w", "o"; "." only its own wide key), labels centered, dark outline intact; R8 and design-system line match the code.
- Review testing: PASS · dropping the hit-edge clamps failed AC5, AC6 and AC7 tests; shifting inward at the edge failed AC6 and AC7; only `KeyboardPainter.kt` touched, restored, tree clean.
