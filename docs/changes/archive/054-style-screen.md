# 054 Style screen · settings, editing, theme · M

Goal: One screen holds everything about how the keyboard looks, and changes are tried there with the real keyboard before saving or discarding them.
Depends on: 053, settings/R1, R2, R3, R4, R9, R10 (008, 036), editing/R6, R8, R9 (037, 047), typing/R17 (048), theme/R4, R5, R6 (002)
Out of scope: turning the weave off and new palettes (055); background images; a side margin slider or any new value for the settings that move; saved style presets; trying sound, vibration or typing settings; version bump and release.
Verify: local (needs: KVM emulator)

Owner decisions, session 2026-12-22: the screen has everything visual (theme, palette, height, side margins, number row, key popup and a new setting for the key hints), out of the main page; changes are tried with the real keyboard, or shown in a drawing when Lino isn't the active keyboard; leaving with unsaved changes asks save, discard or keep editing.

## Requirements

ADDED settings/R11 Style screen: the main page's Appearance section has a single row, "Keyboard style", with the saved palette's swatch and "<palette> · <theme>". It opens the screen "Style", with these rows in order: Theme, Palette, Keyboard height, Side margins, Number row, First on long-press, Key hints, Key press popup. None of them stays on the main page. They keep today's names, values, hints, dialogs and rules (settings/R3), and the palette keeps its own page (settings/R9).
- **Buttons:** Discard and Save, always in the top bar, enabled only while something differs from the saved style (a change put back by hand is no change). Save stores the changes, stays on the screen and says "Style saved". Discard returns every row to the saved style, stays, and says "Changes discarded" with Undo.
- **Test field:** when Lino is the active keyboard, a field fixed at the bottom, above the keyboard, also on the palette page. It doesn't open the keyboard by itself; tapping it opens Lino with the temporary style (settings/R12). After a dialog or the palette page, the keyboard shows again if it was open. Its text stays while the screen is open.
- **Leaving** (top bar arrow, or system back once the keyboard is closed): without changes, it leaves at once. With changes, a dialog offers Save (saves and leaves), Discard (drops them and leaves) and Keep editing; back or a tap outside is Keep editing. From the palette page, back returns to the style screen and asks nothing.
- **Look:** the style screen and its palette page, system bars included (settings/R10), follow the temporary theme and palette.
- **Room:** the keyboard never covers the field. In landscape, while the keyboard is open, only the field and the keyboard need to fit.

| Text | en | es |
|---|---|---|
| Row on the main page | Keyboard style | Estilo del teclado |
| Screen title | Style | Estilo |
| Buttons | Discard · Save | Descartar · Guardar |
| Field placeholder | Try the keyboard here | Prueba el teclado aquí |
| Messages | Style saved · Changes discarded | Estilo guardado · Cambios descartados |
| Dialog title | Save the changes? | ¿Guardar los cambios? |
| Dialog text | You changed the keyboard's style and haven't saved it. | Has cambiado el estilo del teclado y no lo has guardado. |
| Dialog buttons | Save · Discard · Keep editing | Guardar · Descartar · Seguir editando |
| Key hints row | Key hints | Pistas en las teclas |
| Its hint | Small characters in the corner of a key: what holding it does. | Caracteres pequeños en la esquina de la tecla: lo que hace al mantenerla pulsada. |

- AC1 Main page → Appearance has only "Keyboard style", with the saved palette and theme; Typing no longer has the moved rows; the row opens the screen with the eight rows in order · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "style rows live on their screen"
- AC2 Nothing changed → both buttons disabled; change the height → enabled; choose the first height again → disabled · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "buttons follow the changes"
- AC3 Change each setting without saving → the store is untouched; Save → every changed key stored, the rest not written, still on the screen, message shown · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "save stores the changes"
- AC4 Change three settings, Discard → the saved values again and nothing stored; Undo → the three changes back · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "discard can be undone"
- AC5 Back and the top bar arrow without changes → main page, no dialog; with changes → dialog; Save → stored and main page; Discard → not stored and main page; Keep editing, back and a tap outside → same screen, same changes · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "leaving asks only with changes"
- AC6 Choose a palette on its page, back → the style screen with that palette, no dialog, nothing stored · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "palette page keeps the changes"
- AC7 Dark chosen without saving → the screen and its bars turn dark; leave and discard → the main page in the saved theme · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "screen follows the temporary theme"
- AC8 E2E: field tapped, height and palette changed from their dialog and page → the keyboard is back with the change each time, and the typed text is still there · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/StyleScreenE2ETest.kt "keyboardReturnsAfterEachChoice"
- AC9 Every text in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC10 Style screen, palette page, leave dialog and field with the keyboard open, under the accessibility checks → no errors · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAccessibilityTest.kt "styleScreenPassesAccessibilityChecks"
- AC11 Captures at 360 dp, en and es, light and dark: main page, style screen with the keyboard closed, open, and open at its tallest (High with the number row), palette page with the keyboard, leave dialog, both messages; landscape with the keyboard open; 360 × 640 dp with the tallest keyboard → nothing clipped or covered, and in portrait at least one whole row visible above the field, the rest by scrolling · manual: `.evidence/054/`

ADDED settings/R12 Temporary style: the changes not saved yet live only in memory, and only the test field sees them.
- **Where it applies:** the keyboard uses the temporary style only while the style screen (or its palette page) is in front and the keyboard is open for its test field. The field must belong to Lino itself, checked with what the system reports about the caller, not with what the field says of itself. In every other case, another app's field in split screen included, the keyboard uses the saved style from its first frame.
- **While typing:** each change shows on the open keyboard at once, without closing it or touching the text.
- **How long it lasts:** it survives rotation, a change of the system theme, and going to another app and coming back while the process lives. It ends with Save, Discard, leaving the screen, closing the app from the recents list, or the end of the process; the screen then opens with the saved style and no dialog. It is never written to the store, the saved instance state or a log.
- **Other settings:** Save writes only the style's settings, over whatever the store has then.
- AC1 Each style setting changed without saving, test field focused → the keyboard's state reflects it; another app's field right after → the saved state · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TemporaryStyleTest.kt "only the test field sees the temporary style"
- AC2 Another app's field that copies every value of the test field's `EditorInfo` → saved style · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TemporaryStyleTest.kt "a copied field gets the saved style"
- AC3 Style screen not in front (paused, left, or another page of settings) → saved style · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TemporaryStyleTest.kt "applies only while the screen is in front"
- AC4 Keyboard open with "hol" being typed, change the palette, number row and hints → new look at once, input view not finished, "hol" still the current word · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TemporaryStyleTest.kt "changes show while typing"
- AC5 Changes, then rotation, with and without the leave dialog open → changes and dialog kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "changes survive rotation"
- AC6 Changes, then the activity restored from its saved state in a new process → saved style, buttons disabled, no dialog · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "process death drops the changes"
- AC7 Changes pending and another setting's key written meanwhile → Save keeps that key's new value · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "save leaves other settings alone"
- AC8 E2E: choose dark and Graphite without saving, type in the test field → keyboard in Graphite dark; open the test app's field → saved style; come back, Discard → saved style in the test field · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/StyleScreenE2ETest.kt "temporaryStyleStaysInTheTestField"
- AC9 Learning on Automatic, type a new word three times and an emoji in the test field → no learned word, no recent emoji; neither the saved instance state nor any log line has the text · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "test field leaves no trace"; app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "test field text is not saved"

ADDED settings/R13 Keyboard drawing: when Lino isn't the active keyboard (settings/R2, checked on resume and when the window gets the focus back), the style screen and its palette page show, instead of the test field, a drawing of Lino with the temporary style and the line "Choose Lino as your keyboard to try it by typing." / "Elige Lino como teclado para probarlo escribiendo." It is the letters page of the first enabled language, full size, with the strip. It takes no touch, and TalkBack reads one label, "Keyboard drawing" / "Dibujo del teclado". In portrait it is fixed at the bottom; in landscape it scrolls with the rows, first. When Lino becomes active, the field replaces it, and the other way round; the changes are kept.
- AC1 Not enabled, enabled but not in use, in use → drawing, drawing, field; switched while the screen is open → it follows, changes kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "drawing only when Lino is not active"
- AC2 Change theme, palette, height, side margins, number row, first on long-press and key hints → the drawing's state reflects each one; the key press popup changes nothing in it · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "drawing follows the changes"
- AC3 Tap and long-press on the drawing → nothing happens; one accessibility node · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "drawing takes no input"
- AC4 Captures at 360 dp, en and es, light and dark, normal and tallest keyboard, 360 × 640 dp, landscape → same look as the real keyboard, nothing clipped · manual: `.evidence/054/drawing/`

ADDED theme/R14 Visual reference: `docs/design/` holds the current style as images: `foundations.png` (color, type, spacing, shape), `components.png` (each keyboard and settings component with its states) and `screens.png` (keyboard, emoji panel, style screen), all captured from `guide.html` in the same folder. Each image shows every shipped palette, light and dark, with invented data only. `docs/design-system.md` links each image from the section it illustrates, cites no capture outside the repo (today `.evidence/init/1-lino.png` in Direction and `.evidence/002/` in Palettes), and wins over the images. The Design line of `CLAUDE.md` names the folder.
- AC1 `guide.html` has every color of every shipped palette, light and dark; the three images exist, `design-system.md` links them and has no `.evidence/` path · test: app/src/test/kotlin/io/github/acdc14/lino/theme/DesignReferenceTest.kt "guide matches the palettes"
- AC2 The three images beside this change's captures → same look · manual: `docs/design/` and `.evidence/054/`

MODIFIED settings/R1: "state survives rotation and process death" adds ", except unsaved style changes, which end with the process (settings/R12)".
- AC1, AC2 unchanged.

MODIFIED settings/R3 Preferences: new row "Key hints | on, off (editing/R9) | on", stored as `key_hints`. The rows of settings/R11 are on the style screen; "First on long-press" keeps its place right after "Number row", now there.
- AC1 to AC12, AC14, AC15, AC17, AC18 unchanged.
- AC13 becomes: Row on the style screen, right after "Keyboard height", with the current value; tap → dialog with the four options; choose and Save → stored; labels in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "side margins choice"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC16 becomes: Row on the style screen, right after "Number row"; tap → dialog with both options and their hints; choose and Save → stored; number row on, not saved yet → row disabled with its text, and off again → the earlier choice · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "first on long-press choice"
- AC19 Empty store → hints on; "false" → off; "garbage" → on, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "key hints on by default"

MODIFIED settings/R4: "The keyboard applies the settings the next time it is shown" adds ", and in the style screen's test field the temporary style, at once (settings/R12)". "Key hints" joins the list.
- AC1, AC2, AC4 to AC6 unchanged; AC1 also covers the key hints.
- AC3 becomes: E2E: set dark theme and palette on the style screen and Save, restart the IME process → keyboard drawn with them · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsE2ETest.kt "settings and theme persist after restart"

MODIFIED settings/R9 Palette sub-screen: "the main screen shows one summary row" becomes "the style screen shows one summary row", and "The main screen's height" becomes "The style screen's height"; selecting changes the temporary style.
- AC1 becomes: Summary row on the style screen → temporary palette; tap → sub-screen lists every palette; selecting one updates the summary · test: app/src/test/kotlin/io/github/acdc14/lino/settings/AppearanceSettingTest.kt "palette summary opens sub-screen"
- AC2 becomes: Fake catalog of 15 palettes at 360 dp → style screen unchanged, sub-screen scrolls · test: app/src/test/kotlin/io/github/acdc14/lino/settings/AppearanceSettingTest.kt "many palettes keep style screen compact"

MODIFIED editing/R6 Comma shortcuts: adds "In the style screen's test field, 'Lino settings' is offered as anywhere else, but choosing it stays on that screen and opens nothing."
- AC1 to AC10 unchanged.
- AC11 Test field with unsaved changes, hold the comma, choose "Lino settings" → same screen, same changes, no activity started; in another app's field → settings open · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TemporaryStyleTest.kt "settings shortcut stays on the style screen"

MODIFIED editing/R9 Key hints: "no setting to hide them" becomes "shown unless the setting 'Key hints' is off (settings/R3); then no key shows one, labels take the size they have without hints, and holding works the same".
- AC1 to AC10 unchanged, with the setting on.
- AC11 Off, every page and pad → no hint drawn, label sizes as without hints, and hold and lift types the same as with it on · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "hints can be hidden"

## Security
- The new trust decision is which field gets the temporary style. `EditorInfo` is untrusted (`docs/security.md`), so the field's owner is checked with the system's data (settings/R12 AC2). The worst case of a mistake is a wrong look, never data.
- The test field's text is never stored or logged. The field asks for no personalized learning (`IME_FLAG_NO_PERSONALIZED_LEARNING`), so it leaves no learned words or recent emoji (settings/R12 AC9).

## Mockup
```
Lino active, keyboard open          Lino not active
┌──────────────────────────────┐    ┌──────────────────────────────┐
│ ←  Style      Discard   Save │    │ ←  Style      Discard   Save │
├──────────────────────────────┤    ├──────────────────────────────┤
│ Theme                        │    │ Theme                        │
│ System                       │    │ System                       │
│ ◉ Palette                    │    │ ◉ Palette                    │
│   Lino                       │    │   Lino                       │
│ Keyboard height        ↕     │    │ Keyboard height        ↕     │
├──────────────────────────────┤    ├──────────────────────────────┤
│ [ Try the keyboard here    ] │    │ Choose Lino as your keyboard │
├──────────────────────────────┤    │ to try it by typing.         │
│  real keyboard, temporary    │    │  drawing, temporary style,   │
│  style                       │    │  no touch                    │
└──────────────────────────────┘    └──────────────────────────────┘

Leaving with changes
┌────────────────────────────┐
│ Save the changes?          │
│ You changed the keyboard's │
│ style and haven't saved it.│
│                       Save │
│                    Discard │
│               Keep editing │
└────────────────────────────┘
```

## Lenses
security ✓ untrusted field, text typed in the test field · ui ✓ new screen, moved rows, copy · data ✓ one new prefs key, no migration · performance ✗ the temporary style is read from memory at show, no new IO; the drawing reuses the keyboard view · ops ✗ · testing ✓

## Assumptions
- **First on long-press goes to the style screen, after Number row.** It only works with the number row off, so left in Typing its disabled text would point to another screen. The hints show its effect at once, the test field lets the user try it, and 047 left the preview of its options for this screen. Against: it changes what is typed, not only the look.
- **Side margins keep the four fixed options.** 048 left a slider for this screen as a possibility, but the owner then settled on 0, 4, 8 and 12 dp, and four steps are quick to compare live. A slider would also need a new stored format.
- Going to another app isn't leaving the screen: nothing can be asked there, so the changes wait in memory while other apps see the saved style.
- Discard doesn't ask: Undo covers a mistake (`ui-ux.md`, Destructive actions). Save stays on the screen, to go on trying.
- ui: the keyboard doesn't open by itself, so the whole list is seen first. The buttons go in the top bar: with the keyboard open there is no room for another row at the bottom.
- ui: states → no loading (settings are read before the first frame), no empty state; a failed write behaves as in any other setting today.
- ui: components → existing rows, dialogs and top bar; new ones, added to `docs/design-system.md`: test field bar, keyboard drawing, leave dialog.
- ui: motion → none new; M3's own for the message and the dialogs.
- ui: height and side margins have no effect in landscape (typing/R17, settings/R4), here either.
- **`docs/design/` is created here, not in 055:** this is the first change with a new screen and new components since the rule exists, and the UI review compares captures with those images. 055 updates them. Dynamic color isn't shown: it depends on the wallpaper.
- data: `key_hints` stored as the other switches; an older version ignores it; an update changes nothing for anyone.
- The roadmap idea `theme-preview-field` is done here: its line leaves `## Ideas`.
- testing: unit (Robolectric) for the rules, E2E for the real keyboard and the critical flow "settings and themes persist"; `tools/e2e.sh` in Verify.

## Plan
1. `settings/Settings.kt`, `SettingsRepository.kt`: `keyHints`; the style as its own group of settings that can be saved alone.
2. In-memory holder of the temporary style, published while the screen is in front; the activity keeps it across rotation in a `ViewModel`, never in `rememberSaveable`.
3. `ime/LinoInputMethodService.kt`: one function that applies the look, used on show (saved or temporary) and on each change; the owner check (uid of the `InputBinding` plus the field's marker); the settings shortcut in the test field.
4. `ime/KeyboardView.kt`, `KeyHints.kt`: hints off.
5. `settings/StyleScreen.kt` (new) and `SettingsScreen.kt`: rows moved, top bar buttons, field, dialog, drawing with the real `KeyboardView`; strings.
6. `docs/design/` (`guide.html`, images from the pinned Playwright image), `docs/design-system.md` (settings screens, components, links, old capture paths out), `CLAUDE.md` (Design line), `docs/decisions.md` (style screen, temporary style, first on long-press), `docs/security.md` (control: the test field).
- Tests: as listed; tests, `SettingsDriver` and capture tests that open the moved rows change their path. Order: 1 to 4 with their tests, then the screen, then docs.
- Risks: a dialog's window hides the keyboard, so showing it again needs care on API 29 to 36 (settings/R11 AC8); applying changes on an open keyboard must not reset the current word (settings/R12 AC4); the Playwright image lacks Android's font: the images use its Liberation fonts, no font installed (decisions.md); if the build runs long, the visual reference (theme/R14) can be split off.

## Result
- Approved: in session, 2026-12-22
- Spec recheck: still right; since approval only 053 (its dependency) and Setout updates merged; the idea it absorbs is gone from the roadmap. Settings/R12 AC9's saved-state half is tested in `StyleScreenTest` "test field text is not saved" (test target only).
- Build: unit tests and check OK (`.setout/run-check.sh`).
- Verify: `tools/e2e.sh` OK (62 tests; one earlier run stopped at the boot check's navigation bar inset, the known emulator flake, and the first full run found the test field 45 dp tall and in platform colors on dark, fixed). Captures generated in `.evidence/054/` (en, es, saved light and dark; names give the saved theme and what is tried: main page, style screen, keyboard open, open at its tallest, 360 × 640 dp, landscape, palette page with the keyboard, leave dialog, both messages) and `.evidence/054/drawing/` (Lino not active: normal, tallest, 360 × 640 dp, landscape, palette page): they found that a drag on the drawing didn't scroll the list in landscape, fixed with a regression test (`StyleScreenTest` "drawing scrolls with the list in landscape"). `docs/design/` images from `tools/design-export.sh`.
- Security review (`/security-review`): no findings.
- Review security: PASS · the temporary style needs the marker and Lino's own uid from the system, and only while the screen is in front; the test field leaves no learned words, recents, saved state or logs.
- Review data: PASS · `key_hints` defaults on, an invalid value falls back to on; `saveStyle` re-reads and writes only changed style keys; the temporary style is never persisted. Minor: no direct test that only style keys are written.
- Review ui: PASS (after a FAIL for missing captures: tallest keyboard, 360 × 640 dp, landscape with the keyboard open, palette page with the keyboard; added) · nothing clipped or covered, a whole row above the field at 360 × 640 dp.
- Review testing: PASS · broke settings/R12 AC2 (uid check removed) and settings/R11 AC3 (`saveStyle` drops the changes): their named tests failed; code restored, nothing else broken.
- Out of scope, found in Verify (settings/R10, before 054): after a display size change (`wm size`), the settings screens keep light system bars in the dark theme, the main page too; rotation is fine. A bug change of its own.
