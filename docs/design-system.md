# Design system

Visual reference (theme/R14): [`design/`](design/) holds the current style as images captured from `design/guide.html` (`tools/design-export.sh`), every shipped palette, light and dark. This document wins over them.

## Direction
"Lino" (chosen at Init, 2026-12-09): undyed linen surfaces with the blue of the flax flower as the only accent. Matte key plates with a soft bottom edge; a barely visible linen weave on the keyboard background is the one signature move, on by default; the "Linen texture" setting (055) leaves the plain color. Surface mode: operate. Keyboard and settings use the system font (no bundled fonts); settings headings use the system serif.

## Tokens
Code: `app/src/main/kotlin/io/github/acdc14/lino/theme/` (`Tokens.kt`, `Motion.kt`, `ColorRole.kt`). Sizes in dp/sp. Image: [foundations](design/foundations.png).

- Color roles (JSON key): keyboard background (`keyboardBackground`), key (`key`), function key (`functionKey`), key pressed (`keyPressed`), function key pressed (`functionKeyPressed`), text (`text`), secondary text (`secondaryText`), accent (`accent`; Enter, toggles, cursor, indicators), accent pressed (`accentPressed`), on accent (`onAccent`), popup surface (`popupSurface`), app background (`appBackground`), card (`card`), number row (`numberRow`; the number row band, 1.05–1.25 from keyboard background), number row pressed (`numberRowPressed`; ≥ 1.2 from number row).
- Lino palette:

| Role | Light | Dark |
|---|---|---|
| keyboard background | #D8DBD7 | #1B2124 |
| key | #F1F2EE | #2B3236 |
| function key | #C5CAC6 | #232A2D |
| key pressed | #CBD0CB | #3A4347 |
| function key pressed | #B3BAB5 | #333B3F |
| text | #22302A | #E4E8E3 |
| secondary text | #56625C (owner-approved 2026-12-09; was #5A6660, 4.29:1 on keyboard background) | #9FAAA5 (036; was #9AA5A0, 4.29:1 on popup surface) |
| accent | #3F63A8 | #8EA9E3 |
| accent pressed | #34558F | #A6BCEB |
| on accent | #FFFFFF | #10203F |
| popup surface | #FBFBF9 | #363E42 |
| app background | #ECEDE9 | #14191B |
| card | #F7F8F5 | #1F2629 |
| number row | #CCCFCB | #252A2D |
| number row pressed | #B3B8B4 | #373C3E |

- Type: system font. Keyboard (sp): key label 22, key label small 14, number row label 18, popup label 30, strip text 16, emoji glyph 24 (035), key hint 10 (047; 14 in bold for punctuation, 053); they follow the system font scale up to 1.3×. Settings: M3 type scale; display, headline and title large in the system serif.
- Spacing: 4 dp base: XS 4 · S 8 · M 12 · L 16 · XL 24 · XXL 32.
- Radius: key 7 · popup 10 · card 16.
- Elevation: popup 6 (drawn as an offset shadow band) · card 1.
- Popup outline (dark only): 1 dp.
- Keys: row pitch low 48 · normal 54 (default) · high 60 dp, landscape always 48 dp (035) (plate = pitch − 6 dp gap; hit areas cover the full pitch); number row pitch 44 dp at every height (041); width ≥ 32 dp (≥ 30.4 dp in one-handed mode); hit height ≥ 48 dp; plate bottom edge 1.5 dp. Suggestion strip height 40 dp (041). Emoji search: query bar 40 dp, results row 48 dp (049). Side margins (048): none 0 · small 4 · medium 8 · large 12 dp per side, portrait only, at most (width − 320 dp) / 2. Same pitch on every page; with the number row on, the symbols pages show it too (050); a page with fewer rows than the letters (a layout without a second symbols page) leaves the top rows as plain keyboard background, no touches (031). With side margins (048), keys, strip slots, popups, the emoji panel and search sit between the margins; backgrounds (weave, number row band) reach the screen edges, and the margins take no touch. One-handed mode (058), portrait only and from 360 dp: docked width 80 %, at least 304 dp; side strip at least 48 dp; only the docked edge keeps its side margin, taken out of the side strip.
- Gesture step, after the system touch slop: 12 dp of finger travel per cursor move on space (014); 18 dp per selected word on delete, dropped again 8 dp back from where it was selected (046). In a web or email address a step is one part, and the fourth takes the rest (046). Delete with text already selected: the first step covers that selection, each further one a word before it (036).
- Glide trail (061): 4 dp line with round ends and joins, `accent`.
- Motion: short 150 · medium 250 · long 400 ms; easings standard (0.2, 0, 0, 1), enter (0, 0, 0, 1), exit (0.3, 0, 1, 1). Durations scale with `ANIMATOR_DURATION_SCALE`; 0 makes every transition instant.

## Palettes
One JSON file per palette in `app/src/main/assets/palettes/` (`id`, `name` = string key `PALETTE_*`, `light` and `dark` with every role as `#RRGGBB`). Adding a palette = one file + its name key in `values/` and `values-es/`. Invalid files are skipped and logged; Lino must be valid (packaging error otherwise).

Extra palettes (owner picks: 2026-12-09 from 002's captures, Sage dropped to stay within 4; 2026-12-22 from 055's six candidates, Rose and Cocoa dropped). Full values: the JSON files and [foundations](design/foundations.png).

| id | Name (en / es) | Light accent | Dark accent | Character |
|---|---|---|---|---|
| slate | Slate / Pizarra | #1D757B | #6FC7CC | cool blue-grey, teal accent |
| clay | Clay / Arcilla | #A4492A | #F0A07F | warm sand, terracotta accent |
| lavender | Lavender / Lavanda | #6A4FA3 | #C5B0F0 | grey-violet, violet accent |
| graphite | Graphite / Grafito | #8A5A00 | #FFB74D | neutral grey, amber accent, highest contrast |
| plum | Plum / Ciruela | #852095 | #E5A1EF | mauve, deep plum accent (told apart from Lavender's grey-violet) |
| moss | Moss / Musgo | #2C6427 | #90D189 | grey-green, leaf accent |
| cobalt | Cobalt / Cobalto | #114BCE | #83ADFE | cool blue, saturated cobalt accent |
| ink | Ink / Tinta | #1A1A1A | #F2F2F2 | black and white, no hue; pure black background in dark (never woven); plates and popups barely differ in light |

055 palettes, every role (light / dark):

| Role | Plum | Moss | Cobalt | Ink |
|---|---|---|---|---|
| keyboard background | #E2D6E2 / #231724 | #D5DDD0 / #191E16 | #D2DBEB / #131C2C | #F2F2F2 / #000000 |
| key | #F7F2F7 / #342735 | #F2F5F0 / #292E26 | #F1F4FB / #232D3E | #FFFFFF / #1A1A1A |
| function key | #CDC1CD / #2C1F2C | #C0C9BC / #21261E | #BDC6D6 / #1B2435 | #DEDEDE / #0F0F0F |
| key pressed | #D4C8D4 / #443745 | #C7D0C3 / #383E36 | #C4CDDD / #323C4E | #DADADA / #303030 |
| function key pressed | #BAAEBA / #3D303D | #ADB5A9 / #31372F | #AAB3C2 / #2B3546 | #C6C6C6 / #262626 |
| text | #2D242D / #F0DFF1 | #232A20 / #E1E8DE | #212733 / #D9E6FD | #000000 / #FFFFFF |
| secondary text | #635964 / #B1A1B2 | #585F54 / #A3AAA0 | #555D6B / #9CA8BD | #4A4A4A / #B4B4B4 |
| accent | #852095 / #E5A1EF | #2C6427 / #90D189 | #114BCE / #83ADFE | #1A1A1A / #F2F2F2 |
| accent pressed | #6F157C / #F2B4FB | #21521C / #A5E09E | #093CAE / #9CBEFE | #3A3A3A / #CFCFCF |
| on accent | #FFFFFF / #38163D | #FFFFFF / #092F06 | #FFFFFF / #10244D | #FFFFFF / #000000 |
| popup surface | #FEF9FE / #3F313F | #F8FCF7 / #333830 | #F9FBFF / #2D3748 | #FFFFFF / #262626 |
| app background | #F5E8F5 / #1D111E | #E7F0E3 / #131811 | #E4EDFD / #0E1626 | #FFFFFF / #000000 |
| card | #FAF5FA / #291D2A | #F5F8F3 / #1E231C | #F3F7FE / #192232 | #F4F4F4 / #121212 |
| number row | #D6CAD6 / #2D212E | #C9D2C5 / #222820 | #C6CFDF / #1D2637 | #E6E6E6 / #0C0C0C |
| number row pressed | #BEB2BF / #403340 | #B1BAAD / #343A31 | #AEB7C7 / #2E384A | #CCCCCC / #262626 |

### Dynamic color (Android 12+)
Keyboard: system tonal palettes (`system_accent1_*`, `system_neutral1_*`, `system_neutral2_*`) read on each show and mapped by shade:

| Role | Light | Dark |
|---|---|---|
| keyboard background | neutral2 100 | neutral1 900 |
| key | neutral1 10 | neutral2 800 |
| function key | neutral2 200 | neutral1 800 |
| key pressed | neutral2 200 | neutral2 700 |
| function key pressed | neutral2 300 | neutral2 700 |
| text | neutral1 900 | neutral1 50 |
| secondary text | neutral2 700 | neutral2 200 |
| accent | accent1 600 | accent1 200 |
| accent pressed | accent1 700 | accent1 300 |
| on accent | accent1 0 | accent1 800 |
| popup surface | neutral1 10 | neutral2 700 |
| app background | neutral1 50 | neutral1 900 |
| card | neutral1 10 | neutral1 800 |
| number row | halfway neutral2 200 → keyboard background | halfway neutral1 800 → keyboard background |
| number row pressed | neutral2 300 | neutral2 700 |

Settings use Compose's `dynamicLight/DarkColorScheme`. Below API 31 dynamic isn't offered; a stored dynamic choice resolves to Lino.

### Contrast pairs
Checked in every palette, mode and the dynamic mapping (`ContrastTest`).
- Text 4.5:1: text on key, key pressed, function key, function key pressed, popup surface, keyboard background, app background, card, number row, number row pressed; secondary text on key, keyboard background, app background, card, popup surface; accent on app background, card, popup surface (settings section titles and text buttons, 036); on accent on accent and accent pressed.
- Indicators 3:1: accent on keyboard background.
- Key plates vs keyboard background: no requirement (keys are identified by their labels).

## Components
Image: [components](design/components.png); whole screens: [screens](design/screens.png).

Keyboard (Canvas, `KeyboardPainter` + `PaintSet`; paints rebuilt only when the theme changes):
- Key plate: character (key / key pressed), function (function key / function key pressed), action (accent / accent pressed, label on accent). Matte plate, radius 7, darker 1.5 dp bottom edge. Key hint (047): a key with something on long-press shows, 2 dp inside its plate's top-right corner in secondary text, the popup's first alternative cased like the popup, or "…" when it offers shortcuts; one size and baseline per page (key hint size, shrinking to 8 dp when it would touch a label, then the label shrinks); a hint that is neither a letter, a digit nor a currency sign ("…", ";", "+", "¡", "¿") is bold and 1.4 times as large, an extra it gives up first (053); hidden while the key is pressed; not read by TalkBack.
- Shift: `shift` outline (off), `shift` filled (on), `shift_lock` filled (caps lock): three icons of the set (Icons), shape, not color.
- Key press popup: popup surface above the key, 1.25× key width clamped at the middle of the gap to each neighbouring key (the screen inset at the edges), never shifted (033), popup label; appears in the same frame, no enter animation; on lift it fades out in place in the short duration (086), at once with another finger on the keys, when its key changes the page and at the next finger down. Dark mode adds a 1 dp outline (secondary text at 45 % alpha) so popups stand apart from key plates of a similar shade; the long-press popup too.
- Long-press popup: row of alternatives on popup surface; in one row the first item sits over the key, the next ones to its right and, without room, to its left, nearest first (047); selected item = accent fill with on-accent label. Shortcut items (029, 037; the bottom row's comma on every page, or the `@` or `/` in its place: switch language, settings, one-handed mode, clipboard: up to 4 in one row) are 48 × 48 dp cells with a 24 dp icon, `text`, and `onAccent` when selected; their names are TalkBack labels only. It leaves like the key press popup, the chosen item still marked, and at once when a shortcut is chosen or in password fields (086).
- Glide trail (061, `glide/GlideTrail.kt`): the line a finger draws across the letters, `accent`, over the keys and the popups. It starts once the finger is off its first key; on lift it fades in the short duration, or is gone at once with animations off. No key shows pressed during the stroke.
- Suggestion item: normal (text), pressed (key pressed fill), highlighted (bold + accent underline, from 012: the word autocorrect would apply); dividers in secondary text.
- Suggestion strip (011): 40 dp band right above the keys (041), keyboard background with weave; always visible where the field allows suggestions, blank (no dividers) when it has nothing to offer, so the keyboard's height never changes while typing (041); three equal slots (typed word, best, second; suggested corrections fill the ones completions leave, unmarked, and take the right one when much more common, 044), centered strip text ending in an ellipsis when long; the two dividers show whenever a slot has a word. Hidden in fields without suggestions (the keyboard is shorter); replaced by the emoji panel's tabs while it is open (079) and by the search bar while searching emoji. The top row's press popups draw over it. Manual add (026): an addable typed word with no completions shows the add icon (24 dp, `text`) in the center slot, the whole slot its target, with its best suggested correction on the right (044); long-pressing the typed word's slot (long-press delay setting) adds it as well; once added, the center slot shows the check until the word ends, and tapping it (or long-pressing again) undoes the add. Emoji slot (027): where the field shows the emoji key, a fixed slot at the right end, 48 dp wide and as tall as the strip, holds the word's emoji (drawn like an emoji cell, pressed = key pressed fill) or stays empty; tapping it replaces the word with the emoji and a space (042); the three word slots share the rest (104 dp each at 360 dp without side margins nor one-handed mode) and never move; a divider separates it like the others. Fields without the emoji key keep three equal slots.
- Number row strip (025): the digits above the letters on one full-width band (number row color, no weave) from the keyboard's top to the row's bottom; digits have no plate, number row label in text color; pressed = rounded fill (key radius) in number row pressed. 44 dp tall at every height setting (plate area 38 dp; 041), hit areas 48 dp with the top padding; on the letters and both symbols pages (050), never on the pads, and not while searching emoji (049).
- Side strip (058): the room beside the docked keys in one-handed mode, on the keyboard background. Two buttons of 48 × 48 dp, 8 dp apart, centered in the height of the keys: change side (a chevron to the free side) and full size, 24 dp icon in `text`; pressed = key pressed fill, key radius. No plates, so they stand apart from the keys; the rest takes no touch. Changing side or size has no motion: the keys are where they are drawn from the next frame.
- Emoji cell: glyph at emoji glyph 24 sp (panel grid, search results, strip emoji slot; 035); normal, pressed (key pressed fill). Recents separator (032): 1 dp line in the strip divider paint, inset 16 dp each side, centered in an 8 dp band after the recents section; scrolls with the grid, takes no touch.
- Panel tab: selected (text + accent underline), unselected (secondary text). 40 dp tall in the strip's place, 48 dp inside the panel (079); the icon is key label size, smaller only where 40 dp would cut it or bring it to the underline.
- Linen weave: 2 dp crossing threads at 2–4 % alpha over keyboard background, one tile per theme, drawn as a repeating shader. Off (the "Linen texture" setting, 055) or on a pure black (#000000) background (Ink dark): the plain keyboard background in the keyboard, the strip, the emoji panel and the emoji search bar, no tile generated. Image: [foundations](design/foundations.png), "Linen weave".

Emoji (009, `emoji/`): the emoji key in the bottom row of the letters and symbols pages (`mood` icon, function key). The panel takes the keys' place and, where the field shows the suggestion strip, the strip's, so the keyboard keeps its height: a tab row, 40 dp tall in the strip's place, or 48 dp tall at the top of the keys' in fields without the strip (079) (one emoji per category, panel tab states; 9 tabs share the width, 40 dp wide each at 360 dp, 33.8 dp in one-handed mode, decisions.md Exceptions), a grid of emoji cells at least 48 dp wide and 48 dp tall (7 columns at 360 dp without side margins or with small and medium, 6 with large or in one-handed mode) scrolling through every group, and a 48 dp bar with ABC, search and delete icons on function plates, plus the clear button (below) on the recents tab. The recents take at most 3 rows, the newest ones (063). Empty recents show hint text. Search (049): a 40 dp query bar with ABC (72 dp wide) and a query field (key plate, hint or text, accent caret), then one sideways-scrolling row of 48 dp results or "No emoji found", or "Couldn’t load the emoji" after a failed load, right above the letters' first row; it takes the strip's, the number row's and the top padding's place, so with the number row on the keyboard keeps its height; while searching there is no number row on any page. The top row's popups draw over it.

Clipboard panel (059, `clipboard/`): in the keys' place, at their height, on the keyboard background with weave. A scrolling list, newest first, over the emoji panel's 48 dp bar (ABC, the clear button, delete; shared in `panel/PanelView.kt`).
- Clipboard row: strip text in `text`, up to 2 lines with an ellipsis and line breaks as spaces, 12 dp from the start and 8 dp above and below, at least 48 dp tall; at the end a 48 × 48 dp delete button (24 dp `delete` icon, `text`). No plates or dividers; pressed row or button = key pressed fill, key radius.
- Empty: key label small in secondary text, centered; no clear button.

Clear button (063, `panel/ClearButton.kt`), the same in both panels: right after the button before it (search, or ABC in the clipboard panel), as wide as its text plus 8 dp each side, at least 48 × 48 dp, always 8 dp or more before delete; the rest of the bar takes no touch.
- States: "Clear" and "Undo" in strip text; after a tap, "Hold to clear" in key label small for 2 s, in two lines where one doesn't fit, shrunk with a large font if it would touch the fill's edges. "Clear" pressed and the hint: accent fill (accent pressed under the finger), text on accent; "Undo" pressed: key pressed fill. Fills have the key radius and are as tall as the bar's keys. "Clear" takes a hold (long-press delay setting), "Undo" a tap. Texts change in place, without animation.
- Image: [components](design/components.png).

Settings (Compose M3, `SettingsComponents.kt`): section header (title small, accent), list item with switch (whole row toggles), value list item (summary row opening a picker; disabled rows dimmed to 38 % and not tappable), single-choice dialog (radio rows ≥ 48 dp; an option can carry a hint line in body medium, on surface variant), palette swatch (keyboard-background ring + accent dot; selected shows a check mark; 48 dp target; the drawing alone, `Swatch`, leads rows that carry the name and the target).

Settings screens (008, `settings/SettingsScreen.kt`): one scrolling main page with sections Setup (card, only when Lino isn't enabled or in use), Languages, Appearance, Typing, Sound and vibration, Privacy, About; sub-pages (languages, style, learned words, open-source notices) with a top app bar and a back arrow; single choices in dialogs. Option sets that grow (languages, palettes) show one summary row on their page.

Style screen (054, `settings/StyleScreen.kt`): Appearance holds one row, "Keyboard style" (swatch, summary "palette · theme"), opening the style screen: theme, palette (its own page), linen texture (055; switch with a hint, on by default), height, side margins, number row, first on long-press, key hints, key press popup.
- Top bar actions: Discard and Save, text buttons in accent, enabled (else dimmed to 38 %) only with unsaved changes. Save shows the snackbar "Style saved"; Discard shows "Changes discarded" with Undo. Snackbars use M3's inverse surface.
- Bottom bar, above the system keyboard and the navigation bar, on card: with Lino active, the test field (single underlined text field, up to 3 lines, accent underline when focused); otherwise a line of text and the keyboard drawing, the real keyboard view at the screen's width with the unsaved style, read by TalkBack as one image, taking no touches. In landscape the drawing moves to the top of the scrolling list. The palette page shows the same bar.
- Leave dialog: M3 alert dialog, title and text, three stacked text buttons aligned to the end: Save, Discard, Keep editing; outside tap and back = Keep editing.
- The screen itself (settings theme, bars) follows the unsaved theme and palette while it's open.

Debug gallery: `ThemeGalleryActivity` (debug builds only) renders every component and state; `--es palette <id> --es mode light|dark`.

## Icons
- Source: Material Symbols Rounded (Apache-2.0), `google/material-design-icons` at `10ecc14`; provenance in `third_party/material-symbols/`.
- Style: rounded, weight 400, grade 0, opsz 24, 24 dp grid with the symbol's own padding; paths unmodified.
- Fill: outline by default; filled only for an on or selected state, never the only difference between two states that must differ.
- Size: key icon 24 dp (`IconSize.KEY`), scaled down only if the plate is smaller, not following font scale; settings icon 24 dp (`IconSize.SETTINGS`).
- Color: keys and panel buttons `text`, Enter `onAccent`, swatch check `onAccent`; settings top bar through M3 (`onSurface`). Tinted on theme change, never in `onDraw`.
- Registry: `theme/Icons.kt`; keyboard and settings resolve icons only through it.

| Id | Symbol | Fill | File | Used by |
|---|---|---|---|---|
| SHIFT | `shift` | 0 | `ic_shift.xml` | shift off |
| SHIFT_ON | `shift` | 1 | `ic_shift_fill.xml` | shift on |
| CAPS_LOCK | `shift_lock` | 1 | `ic_shift_lock_fill.xml` | caps lock |
| DELETE | `backspace` | 0 | `ic_backspace.xml` | delete key, emoji and clipboard panel delete |
| RETURN | `keyboard_return` | 0 | `ic_keyboard_return.xml` | Enter newline |
| GO | `arrow_forward` | 0 | `ic_arrow_forward.xml` | Enter go |
| SEARCH | `search` | 0 | `ic_search.xml` | Enter search |
| SEND | `send` | 0 | `ic_send.xml` | Enter send |
| NEXT | `keyboard_tab` | 0 | `ic_keyboard_tab.xml` | Enter next |
| PREVIOUS | `keyboard_tab_rtl` | 0 | `ic_keyboard_tab_rtl.xml` | Enter previous |
| DONE | `check` | 0 | `ic_check.xml` | Enter done |
| GLOBE | `language` | 0 | `ic_language.xml` | comma long-press: switch language |
| EMOJI | `mood` | 0 | `ic_mood.xml` | emoji key |
| EMOJI_SEARCH | `search` | 0 | `ic_search.xml` | emoji panel search (`text`, unlike Enter search) |
| BACK | `arrow_back` | 0 | `ic_arrow_back.xml` | settings top bar back |
| CHECK | `check` | 0 | `ic_check.xml` | palette swatch selected |
| DELETE_ITEM | `delete` | 0 | `ic_delete.xml` | learned words row delete, clipboard row delete |
| ADD_WORD | `add` | 0 | `ic_add.xml` | strip: add the typed word to learned words |
| WORD_ADDED | `check` | 0 | `ic_check.xml` | strip: typed word just added (tap undoes) |
| SETTINGS | `settings` | 0 | `ic_settings.xml` | comma long-press: Lino settings |
| ONE_HANDED | `dock_to_right` | 0 | `ic_dock_to_right.xml` | comma long-press: one-handed mode |
| CLIPBOARD | `content_paste` | 0 | `ic_content_paste.xml` | comma long-press: clipboard |
| MOVE_LEFT | `chevron_left` | 0 | `ic_chevron_left.xml` | side strip: keyboard to the left |
| MOVE_RIGHT | `chevron_right` | 0 | `ic_chevron_right.xml` | side strip: keyboard to the right |
| FULL_SIZE | `open_in_full` | 0 | `ic_open_in_full.xml` | side strip: full-size keyboard |

## Brand
Logo (021, `decisions.md` 2026-12-13): a flax flower, five interlocking petals with rounded tips and three veins each, a centre dot. No wordmark.
- Colors: petals and centre accent, veins accent pressed (light: accent #3F63A8, veins #34558F; dark: accent #8EA9E3, veins #A6BCEB); launcher background app background #ECEDE9 with the weave in key #F1F2EE; monochrome text #22302A (themed icons use its alpha only).
- Grid: adaptive icon 108 dp, artwork inside the centered 66 dp safe zone (petal tips reach 32.5 dp from the centre).
- Sources: `brand/src/` hand-written SVGs: `logo-light.svg` (light surfaces), `logo-dark.svg` (dark surfaces), `logo-mono.svg`, and the launcher layers `launcher-{background,foreground,monochrome}.svg`. The launcher vector drawables `ic_launcher_{background,foreground,monochrome}` copy their path data (`LauncherIconTest`).
- Store: `tools/brand-export.sh` renders `brand/store/icon-512.png` and `feature-graphic.png` (logo on linen, no text).

## Patterns
- Typing feedback is immediate: popups appear without animation. What leaves fades out over the final state, already in use, with the short token and the exit easing: popups, and the letters and the emoji or clipboard panel when one takes the other's place (086). A finger down ends it. Emoji search, pages, language, one-handed mode and the strip change at once.
- Selection and modifier states never rely on color alone (shift glyphs, swatch check, tab and suggestion underline).
- Option sets that can grow (palettes) use a summary row that opens a list.
