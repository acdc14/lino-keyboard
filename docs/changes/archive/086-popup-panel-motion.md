# 086 Popup and panel motion · theme, typing · M

Goal: Key popups and the emoji and clipboard panels leave with the short motion theme/R7 promises since 002, and typing never sees or waits for it.
Depends on: 082 (typing/R12), theme/R7 (002), typing/R8 (019), editing/R2, R6 (005, 029), emoji/R2, R10, R11 (009, 079, 080), clipboard/R3 (059), field-layouts/R5, R8 (007, 069)
Out of scope: any enter animation of a popup; the emoji search, page changes (letters, symbols), language, one-handed mode, the strip and the settings, which stay instant; the glide trail (glide/R5); new durations or easings; a setting for it; version bump and release.
Verify: local (needs: KVM emulator)

Gap (002): theme/R7 says that panel swaps and popup exits use the short token. Both have always been instant: `Motion.popupExit` and `panelSwap` are read only by a test. The owner chose to build them (2026-12-30). Popups already appear in the same frame as the touch, which stays.

## Requirements

MODIFIED theme/R7 Motion: popups appear in the same frame with no enter animation (typing feedback). What leaves fades over what is already there, whole and in use from the first frame:
  - Popup exit: the key press popup and the long-press popup, shortcuts included, fade out in place, as they were on lift.
  - Panel swap: from the letters to the emoji or clipboard panel and back, what leaves fades out over what comes, as it was when it left. Nothing moves, so the keys are where they look from the first frame.

  Both last the short token with the exit easing, and follow the system's animation scale; at 0 everything is instant.

  Only looks fade: touches, TalkBack, height and insets are those of the final state from the first frame. The fade ends at once, showing the final state, when a finger goes down anywhere on the keyboard, the keyboard hides, another field starts, or the keys, theme or size change under it. A popup leaves without a fade while another finger is on the keys, when its key opens something else or changes the page, and always in password fields.
- AC1 unchanged.
- AC2 Tap "q" and wait → its popup whole on lift, fainter halfway, gone after the short token; hold "e" and lift → the same, with the chosen item still marked; "é" is in the field from the lift · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TransitionsTest.kt "popups fade on lift"
- AC3 Letters to each panel and back, by ABC, by back and by inserting a copy → the first frame has the new view whole underneath and the old one over it; after the short token, only the new one, pixel by pixel as with animations off · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TransitionsTest.kt "panels fade when they swap"
- AC4 In the first frame of each of those fades: tap a key, an emoji, a tab, a row, ABC → it acts at once and only on the new view, and the next frame drawn is the final state with the press on it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TransitionsTest.kt "a touch ends the fade and acts"
- AC5 "hola" typed with each key down before the last one lifts, and again with 20 ms between keys → the field has "hola", never more than one popup leaving, none while a finger is down · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TransitionsTest.kt "fast typing piles up nothing"
- AC6 Animation scale 0 → no fade in AC2 and AC3: the first frame is the final one; scale 2 → twice the time · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TransitionsTest.kt "fades follow the system's scale"
- AC7 Every frame of each swap, at each height, with and without the strip, side margins and one-handed mode → same height, content top and touchable area as with animations off · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "a swap never moves the keyboard"
- AC8 In the middle of each fade: hide the keyboard and show it again, go to a password field, rotate, change theme → the first frame has nothing of the old popup or panel. In a password field, hold "e" and lift → gone in the next frame · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TransitionsTest.kt "nothing is left behind"
- AC9 TalkBack nodes and events in the first frame of each fade → those of the final state, none of the popup or panel that is leaving · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "a fade has no nodes"
- AC10 A popup whose lift changes the keys: "¿" on the symbols page (back to the letters), and the comma's "Switch language", "One-handed mode" and "Clipboard" → the popup leaves without a fade; only the clipboard panel's swap is seen · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TransitionsTest.kt "one motion at a time"
- AC11 Clipboard panel leaving → once the fade ends neither the view nor the fade holds a copied text; at once if the keyboard hides, the device locks or the history is turned off · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardPanelTest.kt "the fade keeps no text"
- AC12 Recording of a tap, a slow word, a fast word, a long press and each swap, and three stills of each fade, at 360 dp, light and dark, Lino and Ink, with the normal scale → soft, no flash of the background, no jump; typing looks as immediate as before · manual: `.evidence/086/`

MODIFIED typing/R12: unchanged text; the other ACs unchanged.
- AC6 As it was, with two states more: a popup and a panel in the middle of their fade → no object allocated per draw. What a fade needs is made ready before or once at its start, never on a key's lift · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/DrawAllocationE2ETest.kt "drawingAllocatesNothing"

MODIFIED typing/R8: "hidden on lift" (AC1) becomes "leaves on lift (theme/R7)": from the lift it isn't shown as pressed, and only its fade is drawn. The rest unchanged.
- AC1 Press "q" → popup with "q" shown above it; on lift it is no longer shown · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popup shows while pressed"

### Texts
- `docs/design-system.md`: Patterns, key press popup, long-press popup and the panels say how each leaves, and what stays instant.

## Security
- Shoulder surfing: a popup's character stays up to a moment longer on screen, so in password fields nothing fades (AC8); press popups are never shown there (field-layouts/R5).
- Copied texts: today they leave the view as the panel closes; now they last until its fade ends, in memory only, and not at all when the keyboard hides, the device locks or the history is turned off (AC11).
- No picture of the keyboard outlives its fade, is stored or is logged.

## Lenses
security ✓ copied texts and typed characters on screen a moment longer · ui ✓ motion of popups and panels · data ✗ · performance ✓ frames while typing and opening the emoji panel · ops ✗ · testing ✓

## Assumptions
- Before 016 and after 082 → 016 measures the keyboard with its motion, and drawing is clean before frames are added; 083 to 085 then move finished code. 016's "emoji panel open" ends at its first frame, which is already the final panel, so the fade doesn't count in it.
- If 016 finds dropped frames while typing because of the popup's fade, the fade is what gives way, by 016's own rules (perf/R5).
- What leaves is drawn over what comes, not the other way round → the new view is never see-through and a press on it is never dimmed.
- A finger down ends it → at a normal typing pace the fade is hardly seen; it shows on the last letter and on slow taps. That is wanted.
- The emoji search stays instant, from the panel too: it changes the keyboard's height without the number row, and the user types in it right away.
- A restart of the same field that keeps the panel open (field-layouts/R8) changes nothing on screen, so there is nothing to end.
- Touch exploration on → the same fades; TalkBack never notices (AC9).
- ui: components → the ones there are, no new one; dense surfaces → unchanged; copy → none; navigation → back acts at once (emoji/R2); accessibility → system animations off respected.
- performance: critical flow → key feedback stays in the frame of the touch (typing/R12 AC5); heavy work → none on a key's lift; volume → a panel full of emoji or 20 copied texts leaving; APK size → no dependency added.
- testing: levels → JVM tests with the injected clock and scale, the count on the emulator, a recording for the feel; error case → a fade cut short (AC8).
- testing: capture tests that look right after a swap wait for the final state, not a fixed time.
- testing: Verify scenario → `tools/e2e.sh` with the emulator's animations on, and the recording.

## Plan
- `theme/FadeOut.kt`: the short token with the exit easing, its time from the first frame drawn; no object per frame.
- Popup exit: `KeyboardView` keeps the one popup that leaves (`PopupExit`) and draws it again, whole, in a layer that fades. A lift copies two rectangles and a label, or swaps two long-press popups: nothing is created.
- Panel swap: `ImeFrame` records what leaves once into a `Picture`, and `SwapFade`, a view over the panels that takes no touch and has no node, draws it fading. The picture is dropped when the fade ends; the clipboard view gives up its texts on the swap, as today.
- Ends at once: `ImeFrame.endFades()` on any finger down, hide, new field, theme, size, side margin or docked side; new keys end them too. The service calls it when the device is locked or the history is turned off.
- The animation scale is read on each show, not on a lift.
- The service changes the page and empties the panel after the swap, so what fades is what was there. The strip, which empties when the word ends, is recorded before (`keepStrip`).
- Tests: as in the ACs; the two new states of `DrawAllocationE2ETest`; recording on the emulator.
- Risks: a panel's first frame plus the picture on a slow phone → 016 measures it; layers cost graphics memory for the short token.
- Order: after 082 merges; popups, panels, tests, count, recording, docs.

## Result
- Approved: in session, 2026-12-30
- Spec recheck: 2026-12-31, right: nothing that merged since touches it; its count states go in the test 082 brings
- Owner decision: theme/R7 stays and its motion is built · in session, 2026-12-30
- Owner decision: panels come and go with a plain fade, no slide · in session, 2026-12-30
- Found in the recording and fixed: the strip's words went at once when a panel opened, instead of leaving with the letters; "the strip's words leave with the letters" (`TransitionsTest`) fails without the fix
- Deliberate breaks: 13, one or more per AC with a unit test. All caught but one at first (AC5: a popup leaving with another finger down); its case was added to "fast typing piles up nothing"
- Tests only: the process-wide preferences and clipboard history kept every keyboard of finished tests alive, already on main, and the new tests filled the memory; `ImeHarness` now lets them go. Animations are off in it unless a test asks
- Verify: emulator, API 36, 360 dp, animations at the normal scale, 2026-12-31. Recordings with Lino and Ink, light and dark, looked at frame by frame: every fade soft, no flash of the background, no jump, the letters typed from the first frame · `.evidence/086/`
- Verify: `DrawAllocationE2ETest` finds 0 objects in the middle of the three fades (key popup, long-press popup, panel swap). A hundred draws inside one frame first made Android's own list of pending redraws grow; the test lets it empty between a round that isn't counted and the one that is
- /security-review: no findings, 2026-12-31. What fades (`SwapFade`, `PopupExit`, the strip kept by `ImeFrame.keepStrip`) is in memory only and goes on hide, new field, lock, history off and detach; password fields never fade; no log, file, permission or IPC added
- ui: PASS, 2026-12-31. Notes: "a shortcut is chosen" in the design system includes Settings, which is one; the strip shows the new letter a moment after the lift, as before, since it looks words up apart
- security: CONCERNS, both fixed, 2026-12-31: with the device locked, closing the clipboard panel by ABC or back still faded the copied texts; the strip kept for a swap stayed in memory if the panel was already open. Each has its case in "the fade keeps no text"
- performance: CONCERNS, 2026-12-31: no allocation or read on a lift, invalidations stop with the fade. The swap records the leaving view in the frame that draws the new one: its cost on a real phone is 016's to measure. The kept strip is the same one fixed above; the count draws in software and `ImeHarness` reaches private fields by name: accepted, tests only
- testing: CONCERNS, 2026-12-31: AC4 and AC7 broken again another way and caught. Notes, accepted: `ImeHarness` reaches two private fields by name, and a rename fails loudly; keyboards of the same test share their files, so freeing the old ones never touches them
- After the reviews: only the two security fixes changed code. The recording wasn't repeated: neither changes what it shows (device unlocked, panel opened once)
