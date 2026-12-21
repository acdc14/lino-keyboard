# settings

- R1 Settings activity (Compose Material 3, `LinoTheme`), opened from the launcher (placeholder icon) and from the system keyboard settings. One scrolling screen with sections Setup, Languages, Appearance, Typing, Feedback, About; system back closes sub-screens and dialogs; state survives rotation and process death. (008)
- AC1 Launch from launcher and from the input method's settings entry → settings screen · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsE2ETest.kt "settings opens from launcher and ime"
- AC2 Rotate with a dialog open → dialog and scroll position kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "state survives recreation"

- R2 Setup card: Lino not enabled → "Enable Lino Keyboard" opens the system input method settings; enabled but not current → "Choose Lino Keyboard" opens the system picker; enabled and current → card hidden. Re-evaluated on resume. (008)
- AC1 Each of the three states → matching card or none · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SetupCardTest.kt "setup card follows ime state"

- R3 Preferences (one versioned store, languages/R4; unknown or invalid value → that key's default) (008, 024, 035, 039, 040, 047, 048):

| Setting | Values | Default |
|---|---|---|
| Languages | es, en (at least one) | the device language if supported, else en (languages/R1) |
| Theme | system, light, dark | system |
| Palette | Lino, dynamic (API 31+), extras (theme/R2) | Lino |
| Sound | system, on, off | system |
| Vibration | system, on, off | system |
| Vibration intensity (when on) | soft, medium, strong | medium |
| Key press popup | on, off | on |
| Auto-capitalization | on, off | on |
| Double space → period | on, off | on |
| Return to letters after a symbol | on, off | on |
| Number row always visible | on, off | off |
| First on long-press | accents, numbers (editing/R8) | accents |
| Keyboard height | low 48, normal 54, high 60 dp (row pitch, theme/R1) | normal |
| Side margins | none 0, small 4, medium 8, large 12 dp per side (theme/R1) | none |
| Long-press delay | short, normal, long (editing/R2) | normal |
| Suggest offensive words | on, off | off |

Number row always visible has a hint: en "Digits above the letters. When off, hold a key of the top letter row for its digit." · es "Dígitos encima de las letras. Si está desactivada, mantén pulsada una tecla de la primera fila de letras para escribir su dígito."

First on long-press (editing/R8) opens the single-choice dialog, each option with its hint. While the number row is on it has no effect: the row is disabled and says why, like the vibration intensity; the choice is kept. Stored by name (`long_press_first`: `accents`, `numbers`).

| Text | en | es |
|---|---|---|
| Row and dialog title | First on long-press | Primero al mantener pulsado |
| Option | Accents | Acentos |
| Its hint | Holding e types é; the 3 is beside it | Al mantener la e se escribe é; el 3 queda al lado |
| Option | Numbers | Números |
| Its hint | Holding e types 3; the é is beside it | Al mantener la e se escribe 3; la é queda al lado |
| Row while the number row is on | Available with the number row off | Disponible con la fila de números desactivada |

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
- AC13 Row in Typing, right after "Keyboard height", with the current value; tap → dialog with the four options; choose → stored; labels in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "side margins choice"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC14 Row and dialog at 360 dp, en and es, light and dark → nothing clipped · manual: `.evidence/048/settings/`
- AC15 Empty store → accents; "numbers" → numbers; "garbage" → accents, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "accents first by default"
- AC16 Row right after "Number row"; tap → dialog with both options and their hints; choose → stored; number row on → row disabled with its text, and off again → the earlier choice · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "first on long-press choice"
- AC17 Texts in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC18 Row enabled and disabled, and the dialog, at 360 dp, en and es, light and dark → nothing clipped · manual: captures in `.evidence/047/settings/`

- R4 The keyboard applies the settings the next time it is shown: theme and palette, languages (cycle order and active fallback), sound and vibration overrides (on plays even if the system setting is off; intensity = tick, click, heavy click effects), popup, auto-caps, double space, number row (a digits row above the letters and the symbols), row pitch, side margins (portrait only, typing/R17), long-press delay, first on long-press, offensive words, back to letters; row pitch follows the height setting in portrait and is 48 dp in landscape whatever the setting. (008, 024, 035, 037, 039, 040, 047, 048, 050)
- AC1 Each setting changed → the keyboard's state at next show reflects it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "keyboard applies settings on show"
- AC2 Vibration on with system haptics off → vibrates with the chosen effect; sound off with system sounds on → silent · test: app/src/test/kotlin/io/github/acdc14/lino/ime/FeedbackTest.kt "overrides beat system settings"
- AC3 E2E: set dark theme and palette, restart the IME process → keyboard drawn with them · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsE2ETest.kt "settings and theme persist after restart"
- AC4 Languages changed from es and en back to only one → at next show the comma menu has no "Switch language" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "single language drops the switch item on show"
- AC5 Each height (low, normal, high), number row on and off, es and en at 360 dp → keys ≥ 32 dp wide and hit height ≥ 48 dp; nothing clipped · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "every height and number row keep minimum size"
- AC6 Keyboard at each height, number row off and on, portrait and landscape, light and dark, at 360 dp → plates and labels fit, each height visibly taller than the one below, landscape equal to portrait low · manual: captures in `.evidence/035/before/` (parent commit) and `.evidence/035/after/`, high with the number row on and the strip shown included, with the measured height in dp of each combination in Result

- R5 Localization: UI in en and es, device language with en fallback; on Android 13+ the system per-app language setting lists both (`locales_config`). Language names shown in their own language. (008)
- AC1 Every new key in en and es; no literals · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC2 `locales_config` → en, es · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "locales config lists en and es"

- R6 About: app version, author credit ("acdc14", with `github.com/acdc14` as plain text, not a link), Apache-2.0 license (the row opens the notice and the full text of release/R10), the privacy notice (the row shows the short statement, no internet access and nothing typed leaves the device, and opens the full notice of release/R6), and open-source notices for every runtime dependency and bundled data (from a notices asset). (008, 015)
- AC1 Every runtime dependency in the lockfile → has an entry in the notices asset · test: app/src/test/kotlin/io/github/acdc14/lino/settings/NoticesTest.kt "every dependency has a notice"
- AC2 About → shows the author row, the license row opens the notice and the Apache-2.0 text, the privacy row opens the full notice; system back returns to About · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAboutTest.kt "about shows author, license and privacy"
- AC3 About, license and privacy screens at 360 dp, en and es, light and dark, no clipping · manual: captures in `.evidence/015/`

- R7 Accessibility and look: every control labeled, touch targets ≥ 48 dp, palette swatches show selection with a check mark, Android accessibility checks pass; screens at 360 dp in en and es, light and dark, without clipping; the accessibility checks include text contrast, measured on a screen capture. (008, 036)
  - AC1 Settings screens under the accessibility test framework checks, each with its screen capture → no errors, and no text contrast errors or warnings · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAccessibilityTest.kt "settingsPassAccessibilityChecks"
  - AC2 Captures: 360 dp, en and es, light and dark, each section and dialog · manual: captures in `.evidence/008/`
  - AC3 Main screen, a choice dialog, palettes and learned words in Lino dark and Slate light, under the same checks → no errors, and no text contrast errors or warnings; fails with the old values · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAccessibilityTest.kt "linoDarkAndSlateLightPassAccessibilityChecks"

- R8 Languages sub-screen: the main screen shows one summary row (enabled languages in cycle order, truncated with "+N" when they don't fit) that opens a sub-screen with one row and checkbox per available language, scrolling, in cycle order. The main screen's height doesn't depend on how many languages exist. (008)
- AC1 Summary row → enabled languages in order; tap → sub-screen with one row per available language · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LanguagesSettingTest.kt "summary row opens languages sub-screen"
- AC2 Fake catalog of 12 languages at 360 dp → main screen unchanged, summary truncated with "+N", sub-screen scrolls · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LanguagesSettingTest.kt "many languages keep main screen compact"

- R9 Palette sub-screen: the main screen shows one summary row with the selected palette name and its swatch; it opens a scrolling sub-screen with one preview per available palette (keyboard colors in the current light/dark mode, selection marked with a check). The main screen's height doesn't depend on how many palettes exist. (008)
- AC1 Summary row → selected palette; tap → sub-screen lists every palette; selecting one updates the summary · test: app/src/test/kotlin/io/github/acdc14/lino/settings/AppearanceSettingTest.kt "palette summary opens sub-screen"
- AC2 Fake catalog of 15 palettes at 360 dp → main screen unchanged, sub-screen scrolls · test: app/src/test/kotlin/io/github/acdc14/lino/settings/AppearanceSettingTest.kt "many palettes keep main screen compact"

- R10 System bars: in settings, the status and navigation bars follow the resolved theme (theme/R4), not the system's mode: dark icons on a light theme, light icons on a dark one, and no bar background of the opposite mode. They switch at once when the theme setting changes, without reopening the screen. (036)
  - AC1 Theme system, light and dark × system in light and dark mode (6 cases) → status and navigation bar icons dark only when the resolved theme is light; fails on the parent commit for dark on light and light on dark · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsBarsTest.kt "system bars follow the resolved theme"
  - AC2 System in light mode, choose Dark, then Light, in the theme dialog → the bars switch each time, in the same activity instance · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsBarsTest.kt "system bars switch with the theme setting"
  - AC3 The four light/dark combinations of theme and system at 360 dp, with gesture and 3-button navigation, main screen and theme dialog open → icons readable and bars matching the screen; dark on light also on the parent commit · manual: captures in `.evidence/036/bars/`
