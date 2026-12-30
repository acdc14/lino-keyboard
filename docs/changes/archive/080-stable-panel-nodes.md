# 080 Stable nodes in the panels · emoji, clipboard, suggestions · S

Goal: A button of the panels, the emoji search or the strip keeps its accessibility node while others come and go, so TalkBack and the E2E tests always act on the button they found.
Depends on: emoji/R3, R5, R6 (009, 076), clipboard/R3 (059), suggestions/R5, R8 (041), 063 (emoji/R9)
Out of scope: the nodes of the keys (typing/R10); the rest of the roadmap's accessibility-pass; what is seen, touched or read, which stays as it is; the memory of a keyboard already closed (roadmap, closed-keyboard-memory); version bump and release.
Verify: local (needs: KVM emulator)

Bug, found while looking for the cause of an intermittent E2E failure (`EmojiE2ETest` "searchKeepsAccentsInTheQuery", "key q not shown"). Each node's number is its position in the list of buttons. When the emoji finish loading, the category tabs come before Search in that list, and Search's number becomes the Animals tab's. Seen on the emulator, once in about 230 rounds: the test found "Search emoji", the emoji loaded, the bounds it read were the Animals tab's, and the tap opened that tab. A screen reader that acts on a node it read before the change does the same. A finger isn't affected: it goes by position on the screen.

## Requirements
ADDED emoji/R11 Stable nodes: in the emoji and clipboard panels, the emoji search bar and the suggestion strip, a node stands for the same button for as long as the view lives, whatever is added, removed, loaded or scrolled around it. A button that is gone has no node, and an action on it does nothing; its number is never given to another. The same button is: a tab, its category; a bar button, its function (Clear and the Undo that takes its place are one, as today); an emoji cell, its emoji in its section; a clipboard entry, that entry; a result, its emoji; a slot of the strip, its place. Reading order, labels and actions stay as they are. With touch exploration, lifting the finger activates a button only if it is the one last read. (080)
- AC1 Emoji panel open with the loader held: take the node of Search; the emoji load → that node still reads "Search emoji", with Search's bounds, and a click on it opens the search; the same for ABC and Delete; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/EmojiAccessibilityTest.kt "nodes keep their button when the emoji load"
- AC2 Grid scrolled by one row and by several, and a tab jump: a cell still shown keeps its node; the node of one that left gives nothing, and a click on it types nothing; an emoji shown both in the recents and in its category has two nodes; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/EmojiAccessibilityTest.kt "nodes keep their button when the grid scrolls"
- AC3 Clipboard panel with three entries, the first one deleted → the nodes of the other two still paste their own text, and the deleted one's pastes nothing; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/ClipboardAccessibilityTest.kt "nodes keep their entry"
- AC4 Search results that change with another letter, and a strip that gains a word at its left → each node still on screen acts on its own emoji or slot; the node of a result that is gone types nothing; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/EmojiAccessibilityTest.kt "results and slots keep their node"
- AC5 Touch exploration on, a finger resting on a place whose button changes under it (the emoji load) → lifting without moving activates nothing; resting on one that stays → it activates · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/EmojiAccessibilityTest.kt "lifting activates only what was read"
- AC6 The screen reader's focus on Search, the emoji load → the focus is still on Search, and no other node says it has it; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/EmojiAccessibilityTest.kt "focus stays on its button"
- AC7 Emulator: the end of the rotation test followed by emoji panel and Search, 300 rounds, with nothing else changed in the test → no round fails for a tap on another button · manual: the count of rounds in Result

## Lenses
security ✗ no new input or data; a clipboard entry is known by its number in the history, never by its text, and nothing is logged · ui ✓ TalkBack only, nothing visible · data ✗ · performance ✗ the numbers are given when a screen reader asks, not when drawing · ops ✗ · testing ✓

## Assumptions
- Why not only fix the test → the same mix-up reaches a screen reader; and the test would go on hiding it.
- Order of building → before 079, which moves the tabs and the nodes' order.
- One rule for the four views → they share the class that makes the nodes; the buttons beside the docked keys (typing/R19) are always the same two or three, so they already comply.
- Clear and Undo as one button → as today: the reader's focus stays in place after clearing. The Undo that turns into Clear stays in accessibility-pass.
- testing: levels → Robolectric with the node provider; no new E2E test, AC7 repeats what failed. What must not change → the existing accessibility tests, unedited except for numbers written as positions.
- Verify scenario → AC7, `tools/e2e.sh`, and TalkBack over the panel while the emoji load.

## Plan
- `emoji/TargetAccessibility`: `A11yTarget` gets a `key`; the class maps each key to an id, given on first use and never reused, and finds, focuses and hovers by id. The system taking the focus from a node that is gone is obeyed, or it would claim it on coming back.
- Keys: `PanelTarget.key` (`EmojiPanelView`: kind, group and emoji; `ClipboardPanelView`: kind and entry id), `EmojiSearchBar` (part, or the emoji), `SuggestionStripView` (slot), `SideStripView` (button).
- Tests: `a11y/Nodes.kt` finds the nodes by the ids of their root, as a screen reader; the ones the ACs name; positions used as ids in the existing tests go through it.
- Risks: two targets with one key would share a node (AC2 counts them); the map grows with the emoji seen, at most two entries each.

## Result
- Approved: in session, 2026-12-30
- Spec recheck: 2026-12-30, still right against `emoji`, `clipboard`, `suggestions` and `typing`; nothing merged since it was written
- Tests against the old numbering (an id by position in the list): the six new ones fail; with keys all pass
- Verify: 2026-12-30, emulator API 36 · AC7: 300 rounds of rotation, emoji panel and Search, in 10 passes of 30 → 299 pass and none taps another button. One stopped before touching anything: the keyboard didn't come up after being disabled and enabled ("keyboard not shown", no crash of Lino); not this bug, cause unknown, in Ideas. Before the fix it failed once in about 230, so the rounds alone prove little: AC1 to AC6 reproduce the cause each time · `tools/e2e.sh` passes whole · TalkBack itself wasn't run: the emulator's image doesn't have it; the nodes, focus and exploration are read in the tests through the system's own interface
- Review ui: 2026-12-30, CONCERNS, nothing blocking · one key per button in each view, focus and exploration by id, order, labels and actions unchanged · known limit: a node that is gone drops the focus when the system says so; if it never did, the node could claim it on coming back, until another takes it
- Review testing: 2026-12-30, PASS · an emoji's key without its section (AC2) → "nodes keep their button when the grid scrolls" and four more fail; lifting activates whatever is under the finger (AC5) → only "lifting activates only what was read" fails; the edits to existing tests change no assertion
- Pending: TalkBack over the emoji panel on a real phone → roadmap Ideas, back-in-panels-leftovers; the keyboard that didn't come up once → Ideas, keyboard-not-shown
