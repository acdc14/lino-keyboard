# settings

- R1 Settings activity (Compose Material 3, `LinoTheme`), opened from the launcher (Lino's icon) and from the system keyboard settings. One scrolling screen with sections Setup, Languages, Appearance, Typing, Sound and vibration, Privacy, About; system back closes sub-screens and dialogs; state survives rotation and process death, except unsaved style changes, which end with the process (settings/R12). (008, 054, 081)
- AC1 Launch from launcher and from the input method's settings entry → settings screen · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsE2ETest.kt "settings opens from launcher and ime"
- AC2 Rotate with a dialog open → dialog and scroll position kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "state survives recreation"

- R2 Setup card: Lino not enabled → "Enable Lino Keyboard" opens the system input method settings; enabled but not current → "Choose Lino Keyboard" opens the system picker; enabled and current → card hidden. Re-evaluated on resume. (008)
- AC1 Each of the three states → matching card or none · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SetupCardTest.kt "setup card follows ime state"

- R3 Preferences (one versioned store, languages/R4; unknown or invalid value → that key's default) (008, 024, 035, 039, 040, 047, 048, 054, 055, 059, 061, 066, 078, 081):

| Setting | Values | Default |
|---|---|---|
| Languages | es, en (at least one) | the device language if supported, else en (languages/R1) |
| Theme | system, light, dark | system |
| Palette | Lino, dynamic (API 31+), extras (theme/R2) | Lino |
| Linen texture | on, off (theme/R8) | on |
| Sound | system, on, off | system |
| Vibration | system, on, off | system |
| Vibration intensity (when on) | soft, medium, strong | medium |
| Key press popup | on, off | on |
| Key hints | on, off (editing/R9) | on |
| Auto-capitalization | on, off | on |
| Double space → period | on, off | on |
| Return to letters after a symbol | on, off | on |
| Glide typing | on, off | on |
| Number row always visible | on, off | off |
| First on long-press | accents, numbers (editing/R8) | accents |
| Keyboard height | low 48, normal 54, high 60 dp (row pitch, theme/R1) | normal |
| Side margins | none 0, small 4, medium 8, large 12 dp per side (theme/R1) | none |
| Long-press delay | short, normal, long (editing/R2) | normal |
| Suggest offensive words | on, off | off |
| Always show suggestions | on, off (suggestions/R14) | off |
| Clipboard history | on, off | off |

Linen texture is stored as `linen_texture`; its row sits on the style screen right after Palette, with a hint: en "A subtle weave behind the keys. The colors stay the same without it." · es "Una trama sutil detrás de las teclas. Sin ella, los colores no cambian."

Number row always visible has a hint: en "Digits above the letters. When off, hold a key of the top letter row for its digit." · es "Dígitos encima de las letras. Si está desactivada, mantén pulsada una tecla de la primera fila de letras para escribir su dígito."

The rows of settings/R11 are on the style screen; "First on long-press" keeps its place right after "Number row", now there.

First on long-press (editing/R8) opens the single-choice dialog, each option with its hint. While the number row is on it has no effect: the row is disabled and says why, like the vibration intensity; the choice is kept. Stored by name (`long_press_first`: `accents`, `numbers`).

| Text | en | es |
|---|---|---|
| Row and dialog title | First on long-press | Primero al mantener pulsado |
| Option | Accents | Acentos |
| Its hint | Holding e types é; the 3 is beside it | Al mantener la e se escribe é; el 3 queda al lado |
| Option | Numbers | Números |
| Its hint | Holding e types 3; the é is beside it | Al mantener la e se escribe 3; la é queda al lado |
| Row while the number row is on | Available with the number row off | Disponible con la fila de números desactivada |

A change writes only the setting the user changed, over what the store has then. Each time the screen comes back to the front it shows the stored values.

- AC1 Empty store → every default above; Languages: device es → only es, device de → only en · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "defaults"
- AC2 Invalid stored value for a key → that key's default, others kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "invalid value falls back per key"
- AC3 Unchecking the last enabled language → not allowed, message says why · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LanguagesSettingTest.kt "last language cannot be disabled"
- AC4 Dynamic on API 30 → not listed · test: app/src/test/kotlin/io/github/acdc14/lino/settings/AppearanceSettingTest.kt "dynamic hidden below 31"
- AC5 Vibration not "on" → intensity disabled · test: app/src/test/kotlin/io/github/acdc14/lino/settings/FeedbackSettingTest.kt "intensity only when vibration on"
- AC6 Stored height "low", "normal", "high" (written by v0.1.0) → read as 48, 54, 60 dp by name; no stored height → 54 dp; the stored value is not rewritten · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "height names map to the new scale"
- AC7 Empty store → on; "false" → off; "garbage" → on, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "back to letters on by default"
- AC8 Row in Typing, after "Double space types a period", with its hint; tap → stored; label and hint in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "back to letters switch"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC9 Typing section at 360 dp, en and es, light and dark → nothing clipped · manual: captures in `.evidence/040/settings/`
- AC10 Hint in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC11 The row at 360 dp, en and es, light and dark → nothing clipped · manual: captures in `.evidence/047/settings/`
- AC12 Empty store → none; "small", "medium" and "large" → themselves; "garbage" → none, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "side margins default to none"
- AC13 Row on the style screen, right after "Keyboard height", with the current value; tap → dialog with the four options; choose and Save → stored; labels in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "side margins choice"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC14 Row and dialog at 360 dp, en and es, light and dark → nothing clipped · manual: `.evidence/048/settings/`
- AC15 Empty store → accents; "numbers" → numbers; "garbage" → accents, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "accents first by default"
- AC16 Row on the style screen, right after "Number row"; tap → dialog with both options and their hints; choose and Save → stored; number row on, not saved yet → row disabled with its text, and off again → the earlier choice · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "first on long-press choice"
- AC17 Texts in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC18 Row enabled and disabled, and the dialog, at 360 dp, en and es, light and dark → nothing clipped · manual: captures in `.evidence/047/settings/`
- AC19 Empty store → hints on; "false" → off; "garbage" → on, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "key hints on by default"
- AC20 Empty store → on; "false" → off; "garbage" → on, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "linen texture on by default"
- AC21 Row right after Palette with its hint; off, not saved → the drawing without the weave and nothing stored; Save → stored; texts in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "linen texture switch"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC22 The row at 360 dp, en and es, light and dark → nothing clipped · manual: `.evidence/055/settings/`
- AC23 Empty store → off; "true" → on; "garbage" → off, other settings kept; an update never turns it on · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "clipboard history off by default"
- AC24 Row with its hint, tap → stored; en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "clipboard history switch"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC25 Empty store → on; "garbage" → on, others kept; "off" stored → off; row, hint and storing in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "glide typing on by default"; app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "glide typing switch"
- AC26 Screen in the background, clipboard history turned off and learning set from Automatic to Off in the store, screen resumed → its rows show both off; tap Auto-capitalization → stored, and both stay off · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StaleSettingsTest.kt "coming back shows the stored values"
- AC27 The same store changes with the screen in front, so it isn't refreshed; tap Auto-capitalization → only that key is written, both stay off · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StaleSettingsTest.kt "a change writes only its setting"
- AC28 Each setting changed alone from an old snapshot, with every other key different in the store → only its key changes · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "each change writes one key"
- AC29 Every setting changed from its default, saved and loaded by a new repository on the same file → the same settings. A setting left at its default in the test fails it, so a new one can't be forgotten · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "every setting survives a save and reload"

- R4 The keyboard applies the settings the next time it is shown, and in the style screen's test field the temporary style, at once (settings/R12): theme, palette and linen texture, languages (cycle order and active fallback), sound and vibration overrides (on plays even if the system setting is off; intensity = tick, click, heavy click effects), popup, auto-caps, double space, number row (a digits row above the letters and the symbols), row pitch, side margins (portrait only, typing/R17), long-press delay, first on long-press, offensive words, always show suggestions, back to letters, key hints; row pitch follows the height setting in portrait and is 48 dp in landscape whatever the setting. Clipboard history applies at the next show when turned on, and at once when turned off (clipboard/R2). (008, 024, 035, 037, 039, 040, 047, 048, 050, 054, 055, 059, 078, 081)
- AC1 Each setting that changes the open keyboard, key hints, linen texture, side margins, first on long-press, glide typing and both gestures included → what the keyboard draws or does at the next show reflects it, read from the keyboard and not from the stored settings · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "keyboard applies settings on show", "looks apply on show", "gestures apply on show", "offensive words apply on show"
- AC2 Vibration on with system haptics off → vibrates with the chosen effect; sound off with system sounds on → silent · test: app/src/test/kotlin/io/github/acdc14/lino/ime/FeedbackTest.kt "overrides beat system settings"
- AC3 E2E: set dark theme and palette on the style screen and Save, restart the IME process → keyboard drawn with them · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsE2ETest.kt "settings and theme persist after restart"
- AC4 Languages changed from es and en back to only one → at next show the comma menu has no "Switch language" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "single language drops the switch item on show"
- AC5 Each height (low, normal, high), number row on and off, es and en at 360 dp → keys ≥ 32 dp wide and hit height ≥ 48 dp; nothing clipped · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "every height and number row keep minimum size"
- AC6 Keyboard at each height, number row off and on, portrait and landscape, light and dark, at 360 dp → plates and labels fit, each height visibly taller than the one below, landscape equal to portrait low · manual: captures in `.evidence/035/before/` (parent commit) and `.evidence/035/after/`, high with the number row on and the strip shown included, with the measured height in dp of each combination in Result
- AC7 Test field open, switch the texture off without saving → the open keyboard loses it at once; another app's field → with it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TemporaryStyleTest.kt "texture off shows at once"

- R5 Localization: UI in en and es, device language with en fallback; on Android 13+ the system per-app language setting lists both (`locales_config`). Language names shown in their own language. (008)
- AC1 Every new key in en and es; no literals · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC2 `locales_config` → en, es · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "locales config lists en and es"

- R6 About: app version, author credit ("acdc14", with `github.com/acdc14` as plain text, not a link), Apache-2.0 license (the row opens the notice and the full text of release/R10), the privacy notice (the row shows the short statement, no internet access and nothing typed leaves the device, and opens the full notice of release/R6), and open-source notices for every runtime dependency and bundled data (from a notices asset). Each bundled dictionary's entry also shows the attribution lines of the NOTICE that came with it, word for word and in their original language. (008, 015, 073)
- AC1 Every runtime dependency in the lockfile → has an entry in the notices asset · test: app/src/test/kotlin/io/github/acdc14/lino/settings/NoticesTest.kt "every dependency has a notice"
- AC2 About → shows the author row, the license row opens the notice and the Apache-2.0 text, the privacy row opens the full notice; system back returns to About · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAboutTest.kt "about shows author, license and privacy"
- AC3 About, license and privacy screens at 360 dp, en and es, light and dark, no clipping · manual: captures in `.evidence/015/`
- AC4 Every dictionary entry of the notices asset → carries both lines, equal to those in `app/dictionary-sources/NOTICE` (runs of spaces count as one); a line changed or missing in either → the test names it; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/settings/NoticesTest.kt "dictionaries carry their attribution"
- AC5 Notices page, en and es → both lines shown under each dictionary, in English in both; an entry without attribution looks as before · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "notices show the dictionary attribution"
- AC6 Captures at 360 dp, light and dark, en and es, font scale 1.0 and 2.0 → lines whole, wrapping, nothing clipped · manual: `.evidence/073/`

- R7 Accessibility and look: every control labeled, touch targets ≥ 48 dp, palette swatches show selection with a check mark, Android accessibility checks pass; screens at 360 dp in en and es, light and dark, without clipping; the accessibility checks include text contrast, measured on a screen capture. (008, 036, 081)
  - AC1 Settings screens and dialogs under the accessibility checks, each once its own content is on screen and with picture and nodes of the same moment → no errors, and no text contrast errors or warnings; in Verify, 20 runs in a row with the emulator's animation scales at 1 and 5 with them at 10, counted in Result · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAccessibilityTest.kt "settingsPassAccessibilityChecks"
  - AC2 Captures: 360 dp, en and es, light and dark, each section and dialog · manual: captures in `.evidence/008/`
  - AC3 Main screen, a choice dialog, palettes and learned words in Lino dark and Slate light, under the same checks → no errors, and no text contrast errors or warnings; fails with the old values · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAccessibilityTest.kt "linoDarkAndSlateLightPassAccessibilityChecks"

- R8 Languages sub-screen: the main screen shows one summary row (enabled languages in cycle order, truncated with "+N" when they don't fit) that opens a sub-screen with one row and checkbox per available language, scrolling, in cycle order. The main screen's height doesn't depend on how many languages exist. (008)
- AC1 Summary row → enabled languages in order; tap → sub-screen with one row per available language · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LanguagesSettingTest.kt "summary row opens languages sub-screen"
- AC2 Fake catalog of 12 languages at 360 dp → main screen unchanged, summary truncated with "+N", sub-screen scrolls · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LanguagesSettingTest.kt "many languages keep main screen compact"

- R9 Palette sub-screen: the style screen shows one summary row with the selected palette name and its swatch; it opens a scrolling sub-screen with one preview per available palette (keyboard colors in the current light/dark mode, selection marked with a check). The style screen's height doesn't depend on how many palettes exist; selecting one changes the temporary style. (008, 054)
- AC1 Summary row on the style screen → temporary palette; tap → sub-screen lists every palette; selecting one updates the summary · test: app/src/test/kotlin/io/github/acdc14/lino/settings/AppearanceSettingTest.kt "palette summary opens sub-screen"
- AC2 Fake catalog of 15 palettes at 360 dp → style screen unchanged, sub-screen scrolls · test: app/src/test/kotlin/io/github/acdc14/lino/settings/AppearanceSettingTest.kt "many palettes keep style screen compact"

- R10 System bars: in settings, the status and navigation bars follow the resolved theme (theme/R4), not the system's mode: dark icons on a light theme, light icons on a dark one, and no bar background of the opposite mode. They switch at once when the theme setting changes, without reopening the screen. (036, 057)
  - AC1 Theme system, light and dark × system in light and dark mode (6 cases) → status and navigation bar icons dark only when the resolved theme is light; fails on the parent commit for dark on light and light on dark · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsBarsTest.kt "system bars follow the resolved theme"
  - AC2 System in light mode, choose Dark, then Light, in the theme dialog → the bars switch each time, in the same activity instance · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsBarsTest.kt "system bars switch with the theme setting"
  - AC3 The four light/dark combinations of theme and system at 360 dp, with gesture and 3-button navigation, main screen and theme dialog open → icons readable and bars matching the screen; dark on light also on the parent commit · manual: captures in `.evidence/036/bars/`
  - AC4 Main page, theme Dark on a light system and theme Light on a dark one; the screen size changes and changes back without recreating the activity → after each change the status and navigation bar icons still match the resolved theme, in the same activity instance; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsBarsTest.kt "system bars survive a configuration change"
  - AC5 Style screen with an unsaved theme, same two combinations and size changes → the bars still match the unsaved theme; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsBarsTest.kt "system bars keep the temporary theme after a configuration change"

- R11 Style screen (054, 055): the main page's Appearance section has a single row, "Keyboard style", with the saved palette's swatch and "<palette> · <theme>". It opens the screen "Style", with these rows in order: Theme, Palette, Linen texture, Keyboard height, Side margins, Number row, First on long-press, Key hints, Key press popup. None of them stays on the main page. They keep today's names, values, hints, dialogs and rules (settings/R3), and the palette keeps its own page (settings/R9).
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

- AC1 Main page → Appearance has only "Keyboard style", with the saved palette and theme; Typing no longer has the moved rows; the row opens the screen with the nine rows in order · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "style rows live on their screen"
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


- R12 Temporary style (054, 066): the changes not saved yet live only in memory, and only the test field sees them.
- **Where it applies:** the keyboard uses the temporary style only while the style screen (or its palette page) is in front and the keyboard is open for its test field. The field must belong to Lino itself, checked with what the system reports about the caller, not with what the field says of itself. In every other case, another app's field in split screen included, the keyboard uses the saved style from its first frame.
- **While typing:** each change shows on the open keyboard at once, without closing it or touching the text.
- **How long it lasts:** it survives rotation, a change of the system theme, and going to another app and coming back while the process lives. It ends with Save, Discard, leaving the screen, closing the app from the recents list, or the end of the process; the screen then opens with the saved style and no dialog. It is never written to the store, the saved instance state or a log. When the screen comes back to the front, the changes not saved are kept, and Discard goes to the style stored then. Without changes, the screen shows the style stored then.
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
- AC10 Palette changed without saving, screen in the background, another theme stored, screen resumed → the unsaved palette still there, Save and Discard enabled; Discard → the stored theme and palette · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StaleSettingsTest.kt "unsaved style survives the refresh"
- AC11 Another theme stored while the screen is in the background, on the main page and on the style screen without changes; resumed → the style screen shows that theme, buttons disabled · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StaleSettingsTest.kt "style screen starts from the stored style"


- R13 Keyboard drawing (054): when Lino isn't the active keyboard (settings/R2, checked on resume and when the window gets the focus back), the style screen and its palette page show, instead of the test field, a drawing of Lino with the temporary style and the line "Choose Lino as your keyboard to try it by typing." / "Elige Lino como teclado para probarlo escribiendo." It is the letters page of the first enabled language, full size, with the strip. It takes no touch, and TalkBack reads one label, "Keyboard drawing" / "Dibujo del teclado". In portrait it is fixed at the bottom; in landscape it scrolls with the rows, first. When Lino becomes active, the field replaces it, and the other way round; the changes are kept.
- AC1 Not enabled, enabled but not in use, in use → drawing, drawing, field; switched while the screen is open → it follows, changes kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "drawing only when Lino is not active"
- AC2 Change theme, palette, height, side margins, number row, first on long-press and key hints → the drawing's state reflects each one; the key press popup changes nothing in it · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "drawing follows the changes"
- AC3 Tap and long-press on the drawing → nothing happens; one accessibility node · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "drawing takes no input"
- AC4 Captures at 360 dp, en and es, light and dark, normal and tallest keyboard, 360 × 640 dp, landscape → same look as the real keyboard, nothing clipped · manual: `.evidence/054/drawing/`

