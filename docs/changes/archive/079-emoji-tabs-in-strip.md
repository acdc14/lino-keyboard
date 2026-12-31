# 079 Emoji tabs in the strip's place · emoji, suggestions · M

Goal: With the emoji panel open, the category tabs take the suggestion strip's place, so the grid shows one more row and the keyboard keeps its height.
Depends on: 063 (emoji/R4, 3 rows of recents), 069 (field-layouts/R8), 070 (field-layouts/R1), 072 (suggestions/R5), 078 (suggestions/R14), emoji/R2, R7, R8 (009, 032, 035, 077), suggestions/R7, R11 (041, 067), typing/R17, R19 (048, 058)
Out of scope: the clipboard panel and the strip above it; the emoji search; fields without the strip, whose panel stays as it is; the tabs' order, icons and width; how many recents show (063); a second finger inside the panel (roadmap, glide-emoji-polish); version bump and release.
Verify: local (needs: KVM emulator, for TalkBack and the captures)

Requirement change (owner, 2026-12-30): the strip above the open panel is blank, 40 dp that nothing uses. It is blank with a word half typed too: opening the panel already ends the composing word, which goes on with the letters (suggestions/R7).

Room for the grid, without navigation bar, in fields with the strip. A row is 48 dp and the recents separator 8 dp, so 3 rows of recents and their separator need 152 dp:

| Height | Keyboard (same as today) | Grid today | Grid with this change |
|---|---|---|---|
| low, and landscape at any setting | 240 dp | 104 dp | 152 dp |
| normal | 264 dp | 128 dp | 176 dp |
| high | 288 dp | 152 dp | 200 dp |

With the number row on, 44 dp more in every column.

## Statements affected
| Where | With this change |
|---|---|
| `docs/decisions.md`, Exceptions | new row: emoji tabs 40 dp tall in the strip's place, widths as they are (079, owner). The two rows on tab widths stay; "48 dp tall" holds only in fields without the strip |
| `docs/design-system.md`, Suggestion strip, Panel tab and Emoji | "blank above the emoji panel" goes; the tab row's two places and heights |
| `docs/design/` (`guide.html`, `screens.png`) | the emoji panel with 40 dp tabs and the keyboard's real height |
| `docs/images/` (README), emoji panel | nothing here: retaken at the next release (`docs/release.md`) |

Not affected: emoji/R3 (the search already takes the strip's place), emoji/R5 to R9, clipboard/R3, theme/R1 and theme/R8, the tables of typing/R17 and R19.

## Requirements
ADDED emoji/R10 Tabs in the strip's place: where the field shows the suggestion strip (suggestions/R5, R14), the open emoji panel has its category tabs in the strip's row, 40 dp tall, right above the grid, and the grid takes the room the tabs leave. Elsewhere the tabs are inside the panel, 48 dp tall, in the keys' place.
- Height: the keyboard's height and insets are the same with the letters and with the panel, in both cases.
- Look: tabs, grid and bar are one surface, with the weave going on from one to the next and no line or gap. States and icon size as today (emoji/R8); in 40 dp the icon is never cut nor touches the accent underline, at any font scale: it shrinks if it has to.
- Touch: the whole 40 dp of each tab takes the tap, and nothing above it: a touch over the row's top edge goes to the app. In the row, the side margins and the room beside the docked keys behave as in the rest of the panel (typing/R17, R19). A drag that starts on a tab doesn't scroll the grid.
- Suggestions: none show, are read by TalkBack or can be tapped while the panel is open, also with a word half typed (as today). A finger already down on a suggestion when the panel opens picks and adds nothing when it lifts or holds. With ABC or Back the strip returns, with the suggestions of the word at the cursor (suggestions/R7).
- TalkBack: tabs first, then the grid and the bar, with today's labels; exploring by touch finds the tabs in their row.
- A field restarted with the panel open (field-layouts/R8) that gains or loses the strip moves the tabs to their place; the panel stays open on the same tab. (079)
- AC1 Field with suggestions, 360 dp, each height, number row on and off, portrait and landscape: letters → panel → letters → same height and insets; tabs 40 dp tall from the keyboard's top, the grid right under them with the height of the table; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "emoji tabs take the strip's place"
- AC2 30 recents stored, 360 dp, normal and low height, no margin, Large margin and one-handed; landscape (640 dp) → every recents row whole without scrolling; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "recents are seen whole"
- AC3 No-suggestions field with suggestions/R14 off, and a field of `TYPE_NULL` → tabs 48 dp tall inside the panel, the same bounds of tabs, grid and bar and the same height as on the parent commit; R14 on, the no-suggestions field shown again → tabs in the strip's place · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "tabs follow the strip"
- AC4 "canci" typed, then the panel → no suggestion drawn, no node for one, and a tap where "canción" was goes to the tab there; ABC, and separately Back → "canción" offered again, "o" → field "cancio", current word "cancio" · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "suggestions wait behind the panel"
- AC5 A finger down on a suggestion, and separately on an addable typed word, another taps the emoji key; the first one stays past the long-press delay and lifts → field unchanged, no word added, the panel on the tab it opened with · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "opening the panel ends a press on the strip"
- AC6 Real touches through the whole frame: each tab tapped at its center, 1 dp under its top edge and 1 dp over its bottom edge → its group at the grid's top; 1 dp above the row → outside the touchable region; in the side margin and beside the docked keys → nothing, and not to the app; a vertical drag from a tab → no scroll · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "tabs take taps in the strip's row"
- AC7 Panel → search → the emoji key on `?123` → tabs again in the strip's place, same tab and recents order; clipboard panel open → no tabs, the strip above it as before · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "tabs return after the search"
- AC8 Nodes with the panel open: tabs, cells, bar, in that order, nothing from the strip; hover over the row with touch exploration on → each tab's node, and activating it jumps to its group; catalog still loading → only the recents tab · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/EmojiAccessibilityTest.kt "tabs in the strip's row are read first"
- AC9 40 dp tab, font scale 1.0, 1.3 and 2.0, each of the 9 icons, selected or not → its measured bounds are inside the tab's height and above the underline · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "tab icons fit the strip's height"
- AC10 Weave on, light and dark → the background's pixels are the same as one weave drawn over tabs, grid and bar at once; weave off → plain color with no line between them · test: app/src/test/kotlin/io/github/acdc14/lino/theme/WeaveTest.kt "no seam under the emoji tabs"
- AC11 Panel open on the animals tab, field restarted without suggestions but with the emoji key, then with them again → panel open on that tab each time, tabs inside the panel, then in the strip's place · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "a restart moves the tabs"
- AC12 E2E: "ho" typed, emoji panel, a category tab, Back → "la" → field "hola"; panel again, a tab and one of its emoji → that emoji in the field; the host's visible area keeps its height at every step · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/EmojiE2ETest.kt "tabsInTheStripsPlace"
- AC13 Captures before and after at 360 dp, light and dark, en and es: recents (3 rows, and empty), another tab, a field without the strip; low, normal and high; Large margin; one-handed on both sides; font scale 2.0; landscape; clipboard panel → one surface, icons whole, selected tab clear · manual: `.evidence/079/before/` (parent commit) and `.evidence/079/after/`

MODIFIED emoji/R2 Panel: "opens a panel of the same height as the keyboard" becomes "opens a panel that keeps the keyboard's height", and "48 dp tall:" becomes "48 dp tall, or 40 dp in the strip's place (emoji/R10):". Rest unchanged.
- AC1 to AC11 unchanged.

MODIFIED suggestions/R11 Strip always visible: "on every page and above the emoji panel" becomes "on every page and above the clipboard panel", and "Emoji search takes the strip's place (emoji/R3)." becomes "The emoji panel's tabs (emoji/R10) and the emoji search (emoji/R3) take the strip's place while open." Rest unchanged.
- AC1 to AC5 and AC7 to AC13 unchanged.
- AC6 (modified) Emoji panel opened before typing → the tabs in the strip's place, no strip; emoji search → the search bar, no strip; ABC → blank strip · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "tabs and search take the strip's place"

## Mockup
360 dp, normal height, 30 recents:
```
        today                          with this change
| (blank strip)        | 40    | 🕘 😀 🐻 🍔 ⚽ 🚗 💡 🔣 🏁 | 40
| 🕘 😀 🐻 🍔 ⚽ 🚗 💡 🔣 🏁 | 48    | recents, row 1       | 48
| recents, row 1       | 48    | recents, row 2       | 48
| recents, row 2       | 48    | recents, row 3       | 48
| recents, row 3 (cut) | 32    | separator, smileys   | 32
| ABC  search  Clear  ⌫| 48    | ABC  search  Clear  ⌫| 48
```

## Lenses
security ✗ no new input or data; which fields get the strip doesn't change · ui ✓ · data ✗ · performance ✗ one more grid row drawn; opening and scrolling are measured in 016 · ops ✗ · testing ✓

## Assumptions
- Owner, 2026-12-30, accepted in session after a mockup: tabs 40 dp tall; no suggestions above the panel, back with ABC or Back; tabs inside the panel in fields without the strip; the clipboard panel as it is. The table is measured from the tokens; "2.5 rows to 3.5" at normal height is the grid less the separator.
- What is lost → nothing: read in the code, the strip never offers words or emoji while the panel is open. So "strip" in emoji/R4's Undo (063) can't happen today either; its text stays.
- Tabs at 40 dp in fields without the strip too, for one size only? → no: nothing is gained in room for a row there, and they'd lose the 48 dp target.
- What decides the place → whether the field shows the strip, never the kind of field, so suggestions/R14 and any later rule are followed.
- A second finger → as in the panel today: the first one rules. The strip's rules for a held key (072) don't apply, as there are no keys under the panel.
- Taps near the top edge → no correction towards the tabs: the app starts there, as above the strip.
- Landscape → the same rule: its height is that of low, and the 3 rows fit.
- ui: components → the panel tab, with a second height. Motion → none: the tabs are in place from the panel's first frame. Copy → none.
- ui: accessibility → the 48 dp target is waived for the height only, as for the strip and the search bar.
- testing: levels → Robolectric with touches through the whole frame; one E2E, as emoji is a critical flow. Failure cases → AC3, AC5, AC6, AC11. What must not change → AC3, AC7.
- testing: Verify scenario → `tools/e2e.sh`; emulator: tabs, search and back, and TalkBack over the row, in a text field and in a no-suggestions one.

## Plan
- `EmojiPanelView.tabsInStrip`: tabs 40 dp tall instead of 48; the rest of the panel follows from `gridTop`. The panel stays one view, so weave, touches, nodes and scroll have no seam.
- `ImeFrame`: the panel starts at the strip's top wherever the field shows it (`suggestions`), and the strip goes while the panel is open. The row's height comes from the strip measured, shown or not: the frame's height and `contentTop` don't change.
- `KeyboardPainter.tabPaint`: a smaller icon only if one of the nine would be cut or reach the underline; worked out with the tabs' layout, never while drawing.
- A press on the strip (AC5): nothing to add, opening the panel empties the strip, which already drops the press and its long press.
- Docs: design-system, decisions (Exceptions), `guide.html` and its image.
- Tests: the ones the ACs name; "strip stays above the panel" becomes suggestions/R11 AC6. Captures: `EmojiTabsCaptureE2ETest`, on the parent commit too.
- Risks: a field that gains or loses the strip with the panel open (AC11); 48 dp fields must stay as they were (AC3).

## Result
- Approved: in session, 2026-12-30
- Spec recheck: 2026-12-30, still right with 069, 070, 072, 078 and 080 in. AC8 reads the nodes by the ids of emoji/R11 (080), which came after: nothing approved changes
- Build: AC1 and AC2 fail on `main`'s code and pass with the change
- Verify: 2026-12-30, emulator API 36 · AC13: 88 captures of `main` and the same 88 with the change → one more row, recents whole at every height and margin, one surface, fields without the strip and the clipboard panel as they were; ready to review in `.evidence/079/before/` and `.evidence/079/after/`; only tests changed since · `tools/e2e.sh`: 98 of 98, AC12 in it · TalkBack itself wasn't run: the emulator's image doesn't have it; order, exploration and taps on the nodes are read in AC8's test through the system's own interface
- Found: `SuggestionsE2ETest` "stripKeepsTheKeyboardHeight" can't fail, as the test host's views no longer shrink with the keyboard; in the roadmap's Ideas (tests-docs-cleanup)
- Review: ui PASS · tabs, grid and bar are one surface, icons whole and clear of the underline, docs agree with the code; two wordings of the design system made clearer. Not checked: touches and TalkBack on a device (AC6 and AC8 cover them)
- Review: testing FAIL, fixed · AC5's test passed with `SuggestionStripView.setVisibility` broken: that code was redundant and is gone (`show` drops the press as the panel opens). The test now also counts what the strip asks for, lifting at once and past the long press, and fails when `show` keeps the press
- Review again: testing CONCERNS, nothing blocking · breaks: AC5 `SuggestionStripView.show` → its test fails; AC11 `ImeFrame` → its test and AC3's fail · AC4 now checks that the strip has no nodes behind the panel. AC6's "outside" is read from the touchable region, not from another app's touch, and AC3 compares with the parent's numbers, not with its build
- Pending: TalkBack over the tabs on a real phone, before the next release → Ideas (back-in-panels-leftovers)
- CI: the first E2E run on the ready PR failed only in `SettingsAccessibilityTest` (sound dialog's contrast), which this change doesn't touch and which passed locally; in Ideas (tests-docs-cleanup), run again
