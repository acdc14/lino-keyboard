# 037 Bottom row · languages, editing, typing · M

Goal: The bottom row is the same on letters and symbols (emoji key always there, no language key), so the space bar never moves; the language is switched from the comma's menu, where "Switch language" comes first.
Depends on: languages/R2, R3, R5, R6 (006), editing/R6 (029), emoji/R2 (009), gestures/R3 (014), typing/R15 (031); changes 035 and 036 merged first
Out of scope: going back to letters from symbols automatically, strip always visible, strip emoji replacing the word, number long-press, side margins, emoji search in the freed row; the number, date/time and phone pads (they have no comma menu, emoji or space key today); a language list in the menu; key sizes and glyph sizes (035).
Verify: local (needs: KVM emulator)

## Open questions
None. Answered by the owner (2026-12-19), the recommended option in each:
- Q1 The menu opens from the comma on every page, and from the `@` or `/` key that takes its place in email and URL fields.
- Q2 With "Move cursor with space" off, swiping on space still switches the language, as today.
- Q3 Holding space opens the system keyboard picker with any number of languages. A finger that rests on space before sliding gets the picker instead of the cursor.

## Requirements

ADDED typing/R16 Same bottom row on every page: letters, symbols and symbols2 have the same bottom row, `?123` (`ABC` on the symbols pages), `,`, emoji, space, `.`, Enter, with the same widths, so no key of the row moves or changes size when the page changes. Where the field hides the emoji key (passwords), the space takes its width on every page. In email and URL fields only the letters page swaps the comma for `@` or `/` (field-layouts/R4), in the same place. Same in landscape, with the number row and in emoji search.
- AC1 es and en × text, password, email and URL × number row on and off × every row pitch, at 360 dp and at a landscape width → each bottom-row key has the same hit area and plate on the three pages; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "bottom row keeps its place on every page"
- AC2 Same cases at 360 dp → space is the widest key, hit areas ≥ 32 × 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "bottom row order with emoji key"
- AC3 Before and after at 360 dp, Lino light and dark, es and en enabled, cursor gesture on: letters, symbols, symbols2, email letters and symbols, password symbols, landscape letters and symbols → space and emoji don't move between pages, nothing clipped · manual: captures in `.evidence/037/before/` (parent commit) and `.evidence/037/after/`

MODIFIED typing/R3: "Keys from later changes (`?123`, emoji, globe)" becomes "(`?123`, emoji)"; the rest and AC1 unchanged.

MODIFIED typing/R10 TalkBack basics: "layer, language and emoji keys" becomes "layer and emoji keys"; the rest and its ACs unchanged.

MODIFIED languages/R2 Switching and space label: the keyboard has no language key. The language is switched from the comma's menu (editing/R6), by the swipe on space while it's on (R3), or with TalkBack's action on space (R5); each goes to the next enabled language, cycling (the swipe also to the previous). The space bar shows the active language name (`LANGUAGE_NAME`); a name that doesn't fit the space bar's width is drawn with its short form (`LANGUAGE_SHORT_NAME`, e.g. "Português (BR)") or ellipsized.
- AC1 es and en enabled, active es, "Switch language" in the menu → en layout, space shows "English"; again → es · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "comma menu cycles languages"
- AC2 es and en × one and two languages × cursor gesture on and off × touch exploration on and off → no key switches language or opens the picker on tap; same bottom row in every case · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "no language key in any case"
- AC3 A fixture language with a long name, bottom row with emoji at 360 dp → label fits the space bar on every page (short form or ellipsis), never overlaps · test: app/src/test/kotlin/io/github/acdc14/lino/language/SpaceLabelTest.kt "long language name fits space bar"
- AC4 Layout file with a key of type `language` → rejected as an unknown type, en used · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "invalid layout is rejected"
- AC5 E2E, es and en enabled, cursor gesture on (default): type "hola", hold the comma and lift → en layout; type "hi" → field "holahi" · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/LanguageSwitchE2ETest.kt "switchLanguageFromCommaMenu"

MODIFIED languages/R5 TalkBack: switching announces the new language name. With two or more languages enabled, the space node has a custom action, "Next language: <name>", that switches without a long press, on every page and field with a space bar; with one language it doesn't. The node's long click is labeled "Choose keyboard" (R6).
- AC1 es and en enabled, switch to en → announcement "English" · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "language switch is announced"
- AC2 Touch exploration on, es active; text, email and password fields, letters and symbols → the action reads "Next language: English" with the UI in en; running it → en active, nothing typed · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "space offers the next language action"
- AC3 One language → no such action; long click labeled "Choose keyboard" in both cases · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "space offers the next language action"

MODIFIED languages/R6 System keyboard picker: long-press on space opens the system input method picker, always: any number of languages, cursor gesture on or off, every page with a space bar, and whether or not the system asks the keyboard to offer switching. Nothing is typed. A swipe that starts before the long-press delay is a swipe, not a hold.
- AC1 One and two languages × cursor gesture on and off × letters and symbols → hold space → `showInputMethodPicker` called once, no space typed · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "long press space opens ime picker"
- AC2 Cursor gesture on, swipe on space starting before the delay and lasting longer than it → cursor moves, no picker · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "swipe longer than the hold opens no picker"

MODIFIED gestures/R3: "and hides the globe (languages/R6)" is removed; the rest unchanged.
- AC1, AC5 unchanged.
- AC2 es and en enabled, setting off → space swipes switch language at next show; on → they move the cursor; the bottom row is the same in both · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "setting changes the swipe, not the row"
- AC3 es and en enabled, touch exploration on → both gestures ignored · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "off with touch exploration"

MODIFIED settings/R4 AC4 Languages changed from es and en back to only one → at next show the comma menu has no "Switch language" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "single language drops the switch item on show"

MODIFIED editing/R1: adds "the bottom row of both pages is typing/R16"; the rest and its ACs unchanged.

MODIFIED editing/R2: the last sentence becomes "The long-press of the comma, and of the `@` or `/` key that replaces it in email and URL fields (field-layouts/R4), is editing/R6."
- AC1–AC8 unchanged.
- AC9 Email and URL fields → the "@" or "/" key in the comma's place offers no characters on hold, only the shortcuts of R6 · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "email and url key offers the shortcuts"

MODIFIED editing/R6 Comma shortcuts: long-press on the bottom row's comma, on letters and both symbols pages, or on the `@` or `/` key in its place (Q1), opens a popup of shortcuts, not characters, with the long-press popup's look and interaction (editing/R2: first item preselected, slide to select, lift runs it, lift outside does nothing). Items, in order: "Switch language" (the `language` icon) switches to the next language, present whenever more than one language is enabled; "Lino settings" (the `settings` icon) opens the settings activity (settings/R1) and leaves the field as it is, absent while the device is locked (keyguard). Nothing is ever inserted into the field. Switching keeps the page shown. The shortcuts are layout data, so a new language needs no code. Allowed in password fields. Each item has a TalkBack label in en and es and is reachable by the long-click action.
- AC1 es and en enabled, cursor gesture on and off: hold "," → popup "Switch language", "Lino settings"; lift without moving → next language, field text unchanged, no activity started · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "switch language comes first"
- AC2 Slide to "Lino settings", lift → settings activity started (explicit intent to the app's own activity), field text and language unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "settings shortcut opens settings"
- AC3 One language enabled → popup with "Lino settings" only · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "single language has no switch item"
- AC4 Hold ",", lift outside the popup → nothing runs, nothing inserted; short tap on "," → "," as today · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "comma tap and cancel unchanged"
- AC5 Password field → same items; device locked → "Switch language" only, and with one language the key has no popup and a hold types its character · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "settings shortcut hidden while locked"
- AC6 Comma on symbols and symbols2, "@" in email, "/" in URL → same popup; switching from symbols stays on symbols; tap still types "," "@" "/" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "same menu on every page and field"
- AC7 Unchanged.
- AC8 TalkBack: long-click action on the comma's node → items as labeled nodes, in that order; clicking one runs it; labels exist in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "comma shortcuts reachable by long click"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC9 Before and after: popup open at 360 dp, light and dark, es and en, on letters, plus symbols and email in one theme → items ≥ 48 × 48 dp, fully on screen, "Switch language" first and preselected · manual: captures in `.evidence/037/before/` and `.evidence/037/after/`
- AC10 Autocorrect has just replaced a word, switch from the menu, delete → one character deleted, the correction is not undone (as the language key did); fails on the parent commit with the cursor gesture off · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "switching from the menu ends the pending undo"

MODIFIED field-layouts/R4: adds "the swapped key keeps the comma's shortcuts (editing/R6)"; AC1 and AC2 unchanged.

MODIFIED emoji/R2 Panel: "an emoji key in the letters bottom row, which ends up as …" becomes "an emoji key in the bottom row of the letters and symbols pages (typing/R16; absent where the field policy hides it)". Adds: ABC and back leave the panel on the letters page, also when it was opened from symbols.
- AC1, AC2 unchanged.
- AC3 Password field → no emoji key on any page · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "no emoji key in password fields"
- AC4 es and en bottom row at 360 dp, letters and symbols → order `?123` or `ABC`, `,`, emoji, space, `.`, Enter, space widest, hit areas ≥ 32 × 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "bottom row order with emoji key"
- AC5 Open the panel from symbols, then ABC, and separately back → letters page · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "panel opened from symbols returns to letters"
- AC6 Emoji search, `?123`, then the emoji key → back to the panel; the host field and the query get nothing · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiSearchTest.kt "emoji key on symbols returns to the panel"

MODIFIED theme/R11, theme/R12: "globe" and "globe key" become the comma menu's "switch language" item (same `language` icon, `text`, `onAccent` when selected). theme/R11 AC1 and theme/R12 AC1 drop the globe key; their tests keep their names.

## Mockup
Two languages, "Move cursor with space" on (widths in key units, 10 per row):
```
before  letters   [?123 1.5][, 1][emoji 1][globe 1][  space 3  ][. 1][enter 1.5]
        symbols   [ABC  1.5][, 1][        space 5         ][. 1][enter 1.5]
after   letters   [?123 1.5][, 1][emoji 1][     space 4     ][. 1][enter 1.5]
        symbols   [ABC  1.5][, 1][emoji 1][     space 4     ][. 1][enter 1.5]

hold ","  ->  [*Switch language*][Lino settings]      icons only; * preselected, above the comma
```

## Lenses
security ✗ same shortcuts on more keys; the lock screen rule and the explicit intent don't change (editing/R6 AC2, AC5) · ui ✓ · data ✗ bundled layout format loses a key type, nothing stored changes · performance ✗ · ops ✗ · testing ✓

## Assumptions
- Settled by the owner's request (2026-12-18):
  - No language key in any case: also with TalkBack on, and with one language when the system asks to offer switching. This replaces the rule of 2026-12-09 in `decisions.md`. TalkBack gets the action on space instead: in password fields without headphones the comma is read as "Dot", so its menu alone would be hard to find.
  - "Switch language" is first, so it's preselected: hold and lift switches language (today it opens settings); settings take a slide.
- Settled by existing rules:
  - One language → no "Switch language" (029).
  - "ABC" in the emoji panel means letters.
- In email and URL fields the symbols page keeps the comma: it's the only way to type it there.
- Emoji search: same row and menu; after switching language there, results follow the new language from the next key, as today.
- Settings and strings: no setting becomes unused. `KEY_NEXT_LANGUAGE` and `KEY_LANGUAGE_PICKER`, now the language key's labels, move to the space node. No new strings.
- Classified: editing/R6 AC10 is a bug of 029 (the menu had to switch "as the globe would"); fixed here because the menu becomes the main way.
- ui: screens, forms, navigation → none new. Components → existing long-press popup and icons. Dense surfaces → at most 2 items in one row. Motion → none, as today. Accessibility → common mode.
- testing: Robolectric for layout, menu and TalkBack nodes; emulator for the switch flow and captures. Test data → the bundled layouts and the existing fixtures.

## Plan
0. Start from `main` with 035 and 036 merged (key heights, `Captures.kt`, gestures/R2 and shared docs change there).
1. Capture the before set on the parent commit (a `BottomRowCaptureE2ETest` with `-e captures true`, cursor gesture on, es and en enabled).
2. `assets/layouts/es.json`, `en.json`: drop the `language` key, letters space 4; symbols pages get `emoji` and space 4, and their comma the shortcuts; order `["language", "settings"]`.
3. `layout/Layout.kt`, `LayoutParser.kt`, `KeyboardGeometry.kt`, `theme/Icons.kt`: remove the `language` key type and the globe parameter; `FieldLayouts.kt`: the swapped key keeps its shortcuts.
4. `ime/KeyboardView.kt`, `LinoInputMethodService.kt`: remove globe state and `offerSwitching`; space always holds for the picker; "Switch language" offered with 2+ languages, ending the pending undo and learning like the swipe; leaving the panel shows letters.
5. `ime/KeyboardAccessibility.kt`: space's custom action and long-click label.
6. Docs: `docs/layouts.md`, `docs/design-system.md` (GLOBE row, emoji key, shortcut order), `docs/product.md` (language switch, gestures), `docs/decisions.md` (new row that supersedes the two globe rows of 2026-12-09, with the answers to Q1–Q3).
- Tests: as listed; `GlobeVisibilityTest` is removed, its picker cases move to `LanguageSwitchTest`; globe cases in `IconSetTest`, `KeyGeometryTest`, `SettingsApplyTest` and `SpaceSwipeTest` are updated.
- Risks: a finger that rests on space past the long-press delay before sliding now gets the picker instead of the cursor (two languages; already so with one); people used to hold and lift for settings will switch language instead.

## Result
- Owner decision: option (a) in Q1, Q2 and Q3; spec approved · session 2026-12-19, PR #6 comment
- Build: as planned. Every switch (comma menu, space swipe, TalkBack's action) goes through one function, which ends the pending undo and learning: that fixes the 029 bug (editing/R6 AC10). The emoji panel also returns to letters when reached from the symbols page of emoji search.
- Tests proven by breaking the code: switching as 029 did fails "switching from the menu ends the pending undo"; the parent's symbols row fails "bottom row keeps its place on every page".
- Verify: `tools/e2e.sh` → E2E OK (34 tests, `switchLanguageFromCommaMenu` included).
- Manual: typing/R16 AC3 and editing/R6 AC9 → 24 captures each in `.evidence/037/before/` (parent's app code) and `.evidence/037/after/`, side by side in `sheets/`: the row stays in place on letters and symbols in text, email, password and landscape; the menu is fully on screen with "Switch language" first and preselected.
- Reviews: ui PASS · all 24 before/after pairs seen.
- Reviews: testing PASS · leaving the page as it was fails emoji/R2 AC5; always offering the switch fails editing/R6 AC3 and AC5; every AC has its test; tree clean.
