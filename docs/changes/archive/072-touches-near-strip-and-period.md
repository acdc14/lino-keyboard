# 072 Touches near the strip and the period · editing, typing, suggestions · M

Goal: Holding a key and lifting without moving types the preselected character wherever the finger landed on the key, and suggestions can be tapped with another finger resting on the keyboard and found by touch with TalkBack.
Depends on: 065 (typing/R4), editing/R2, R9 (029, 047), typing/R10, R17 (019, 048), suggestions/R5 (011), 068 (suggestions/R13), emoji/R3 (009)
Out of scope: the popup's items, order and place; which finger wins between two keys (typing/R4); a second finger inside the emoji or clipboard panels; the strip's look; version bump and release.
Verify: local (needs: KVM emulator, for two fingers and TalkBack)

Escaped defects, found in an audit of `main`. Type: bugs (029, 048, 011, 019).

| Case on `dc77ddc` | Result | Expected | How it is known |
|---|---|---|---|
| hold "." just over the touch slop from the plate's center, lift without moving | "?" | ";", the preselected one (editing/R2, R9) | reproduced as a JVM test |
| a finger resting in the side margin, tap a suggestion | nothing | the suggestion (typing/R17: a margin touch "doesn't disturb the other fingers") | reproduced as a JVM test |
| the same with a key held, and with an emoji search result | nothing | the suggestion or the emoji | read in the code |
| TalkBack, explore over the strip | nothing is read | each slot read (suggestions/R5) | read in the code |

Causes:
- `KeyboardView.openPopup` doesn't pass the finger's position, so `LongPressPopup` measures movement from the plate's center, and `lift` takes the distance for a slide.
- `KeyboardView` overlaps the strip. It lets touches above the keys through only when they are the first finger; once it holds one, it also gets and ignores the next.
- `KeyboardAccessibility.onHover` takes every hover, also above the keys, where it has nothing.

## Requirements

MODIFIED editing/R2 Long-press alternatives: "sliding selects" becomes "sliding selects, once the finger moves past the touch slop from where it was when the popup opened". Rest unchanged.
- AC1 to AC11 unchanged.
- AC12 Hold each key with a popup at the four corners and the center of its plate, letters and symbols, es and en, and lift without moving → its hint's character; the same with a jitter under the slop; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "lifting in place takes the preselected one"
- AC13 Hold "." at a corner and slide to each item → that item · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "sliding selects from any start"

MODIFIED suggestions/R5 Strip: adds "Its slots take taps with other fingers down on the keyboard. A finger resting in the side margin changes nothing. With a key held, touching the strip types that key first, as a second key does (typing/R4), and the word tapped, the one shown when the finger went down, replaces the whole word, that letter included. During a stroke the touch only ends the stroke. The emoji search's results and bar work the same way. With touch exploration on, the strip, the results and the bar are found by touch." Rest unchanged.
- AC1 to AC6 unchanged.
- AC7 A finger in the left and in the right margin, tap a suggestion → the word replaced; the same with an emoji search result → inserted; the margin finger lifts → nothing; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "a finger in the margin doesn't block the strip"
- AC8 "canci", hold "o", tap "canción" → "canción ", and lifting "o" types nothing; hold shift or a layer key, tap → the word replaced; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "a held key gives way to the strip"
- AC9 Search "ca", hold "t", tap a result → that emoji in the field, query "cat"; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "results take a second finger"
- AC10 Second finger on the strip during a stroke → the stroke's word written, no suggestion taken; with delete repeating → the repeat stops and the suggestion for the word left is not taken by mistake · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideGestureTest.kt "the strip ends a stroke"

MODIFIED typing/R10 TalkBack basics: adds "The keys take exploration only over the keys and an open popup; above them it reaches the strip or the emoji search." Rest unchanged.
- AC15 Touch exploration on: hover over each slot, over a search result and over the search bar → each one's node gets the hover, and a double tap acts on it; back over the keys → key names again; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "suggestions are found by touch"

typing/R17 keeps its text: AC7 makes it true for the strip and the results.

## Lenses
security ✗ no new input or data · ui ✓ touch and TalkBack, nothing new to see · data ✗ · performance ✗ · ops ✗ · testing ✓

## Assumptions
- Owner, a suggestion tapped with a key held → the key is typed first and the tapped word replaces it all: fast typists lift late, and dropping the letter or doubling it would be worse. Alternative: ignore the held key.
- The word tapped is the one shown at touch down, though the strip changes when the held letter is typed.
- Delete repeating, then the strip touched → the repeat stops and that touch does nothing else, as the word was changing under the finger.
- A stroke in progress, then the strip touched → only ends the stroke: its suggestions weren't there yet.
- AC15 follows 071's AC14, whatever order the two are built in.
- ui: copy, components, motion → none. Accessibility: the slots' labels exist since 011; only reaching them changes.
- testing: levels → Robolectric with real touch and hover events through the whole frame, not on the strip alone, which is why it escaped.
- testing: Verify scenario → emulator: two-finger taps (margin and held key) and TalkBack exploration over the strip and the search. `tools/e2e.sh` (typing and emoji search are critical flows).

## Plan
- `ime/KeyboardView`: the popup opens from where the finger is; a second finger above the keys commits the held ones as a side button does and goes on as a gesture of its own (`onAbove`), which `ImeFrame` hands to the strip or the search. A stroke, a swipe, a repeat or a popup drawn there only ends.
- `ime/OneFinger`: a view that takes one finger ignores one resting in the margin and follows the next (strip and search bar).
- `suggest/SuggestionStripView`: a press keeps what the slot showed when the finger went down while the same word goes on (`Words.sameWriting`); otherwise it is dropped. That covers the item pending from 067.
- `ime/KeyboardAccessibility`: above the keys it takes exploration only over an open popup.
- Tests: `LongPressTest`, `SuggestionStripTest`, `EmojiSearchTest`, `GlideGestureTest`, `KeyboardAccessibilityTest`, through the whole frame.
- Risks: a tap taken for a word that is no longer there (dropped unless the word is the same with letters added or deleted at one place); Android's split touches, checked on the emulator with two real fingers.

- Pending from 067: the strip drops a tap when new suggestions arrive between touch down and lift (`SuggestionStripView.show` clears `pressed`; reproduced in a unit test with "canci" → "cancio" under the finger). The word tapped is the one shown at touch down, as this change already says for a held key

## Result
- Approved: in session, 2026-12-28
- Spec recheck: 2026-12-30, still right against `editing`, `typing`, `suggestions` and `emoji` with 068, 071 and 074 in; nothing approved changes. A held space or Enter ends the word, so there the strip's tap does nothing: AC8 is about keys that go on with it
- Verify: 2026-12-30, emulator API 36 · with a key held, tapping "canción" types the key and takes the suggestion; with a finger in the Large margin, it takes it; the period held at its corner types its hint; explored by touch, the strip's slots are read and lifting takes one (`SecondFingerE2ETest`, 3 of 3; every test fails on the parent commit) · typing, suggestions, glide and emoji E2E pass; no crashes. The rest of `tools/e2e.sh` runs in CI (label `e2e`)
- Review ui: 2026-12-30, CONCERNS · a third finger on the strip, with the first one there and another on the keys, took over the first one's press (fixed, with a test); a cancel and a popup open on the held key had no test (added: the popup closes without typing, as with a side button, and the strip takes the tap)
- Review testing: 2026-12-30, PASS · a held key's popup preselecting from the key's center instead of the finger (typing AC12) → "lifting in place takes the preselected one" fails; a finger in the margin taken like any other (suggestions/R5 AC7) → "a finger in the margin doesn't block the strip" fails
