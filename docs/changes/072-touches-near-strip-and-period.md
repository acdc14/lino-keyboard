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

- Pending from 067: the strip drops a tap when new suggestions arrive between touch down and lift (`SuggestionStripView.show` clears `pressed`; reproduced in a unit test with "canci" → "cancio" under the finger). The word tapped is the one shown at touch down, as this change already says for a held key

## Result
- Approved: in session, 2026-12-28
