# 055 Weave off and more colors · theme, settings · S

Goal: Who doesn't like the linen texture can remove it and keep the colors, and there are four more palettes to choose from.
Depends on: 054, theme/R1, R2, R3, R5, R8, R9 (002, 025), settings/R3, R4 (008)
Out of scope: background images; editing a palette or making one's own; changing or removing the existing palettes; other textures or an intensity setting; the launcher icon and the store images, which keep the weave; version bump and release.
Verify: local (needs: KVM emulator)

Owner decisions, session 2026-12-22: a setting removes the weave and keeps the colors; four new palettes picked from captures of six candidates (Rose and Cocoa dropped): Plum, Moss, Cobalt and Ink, the last one black and white with a pure black background in dark.

## Requirements

MODIFIED theme/R2 Palettes are data: "3–4 extra palettes proposed with captures and picked by the owner" becomes "eight extra palettes picked by the owner from captures: Slate, Clay, Lavender and Graphite (002), and Plum, Moss, Cobalt and Ink (055), values in `design-system.md`". Existing ids and values don't change.

| id | Name (en / es) | Character |
|---|---|---|
| `plum` | Plum / Ciruela | warm purple |
| `moss` | Moss / Musgo | green |
| `cobalt` | Cobalt / Cobalto | intense blue |
| `ink` | Ink / Tinta | black and white, pure black background in dark |

| Role | plum light | plum dark | moss light | moss dark | cobalt light | cobalt dark | ink light | ink dark |
|---|---|---|---|---|---|---|---|---|
| `keyboardBackground` | #E2D6E2 | #231724 | #D5DDD0 | #191E16 | #D2DBEB | #131C2C | #F2F2F2 | #000000 |
| `key` | #F7F2F7 | #342735 | #F2F5F0 | #292E26 | #F1F4FB | #232D3E | #FFFFFF | #1A1A1A |
| `functionKey` | #CDC1CD | #2C1F2C | #C0C9BC | #21261E | #BDC6D6 | #1B2435 | #DEDEDE | #0F0F0F |
| `keyPressed` | #D4C8D4 | #443745 | #C7D0C3 | #383E36 | #C4CDDD | #323C4E | #DADADA | #303030 |
| `functionKeyPressed` | #BAAEBA | #3D303D | #ADB5A9 | #31372F | #AAB3C2 | #2B3546 | #C6C6C6 | #262626 |
| `text` | #2D242D | #F0DFF1 | #232A20 | #E1E8DE | #212733 | #D9E6FD | #000000 | #FFFFFF |
| `secondaryText` | #635964 | #B1A1B2 | #585F54 | #A3AAA0 | #555D6B | #9CA8BD | #4A4A4A | #B4B4B4 |
| `accent` | #852095 | #E5A1EF | #2C6427 | #90D189 | #114BCE | #83ADFE | #1A1A1A | #F2F2F2 |
| `accentPressed` | #6F157C | #F2B4FB | #21521C | #A5E09E | #093CAE | #9CBEFE | #3A3A3A | #CFCFCF |
| `onAccent` | #FFFFFF | #38163D | #FFFFFF | #092F06 | #FFFFFF | #10244D | #FFFFFF | #000000 |
| `popupSurface` | #FEF9FE | #3F313F | #F8FCF7 | #333830 | #F9FBFF | #2D3748 | #FFFFFF | #262626 |
| `appBackground` | #F5E8F5 | #1D111E | #E7F0E3 | #131811 | #E4EDFD | #0E1626 | #FFFFFF | #000000 |
| `card` | #FAF5FA | #291D2A | #F5F8F3 | #1E231C | #F3F7FE | #192232 | #F4F4F4 | #121212 |
| `numberRow` | #D6CAD6 | #2D212E | #C9D2C5 | #222820 | #C6CFDF | #1D2637 | #E6E6E6 | #0C0C0C |
| `numberRowPressed` | #BEB2BF | #403340 | #B1BAAD | #343A31 | #AEB7C7 | #2E384A | #CCCCCC | #262626 |

- AC1 to AC3 unchanged.
- AC4 The shipped palettes → nine files, none skipped: Lino and the four existing with the same values as on the parent commit, and the four new ones with the table's; each has its name in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/theme/PaletteRepositoryTest.kt "shipped palettes"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC5 Each new palette, light and dark → every listed pair and the number row tones pass (theme/R3, theme/R9) · test: app/src/test/kotlin/io/github/acdc14/lino/theme/ContrastTest.kt "all token pairs meet AA", "number row tones meet contrast and difference"
- AC6 Captures at 360 dp of each new palette, light and dark: letters with the number row and a full strip, key popup and long-press popup, emoji panel, style screen; and the palette page with its ten rows, en and es → as in the picked candidates, told apart from the existing ones (Plum from Lavender above all), nothing clipped · manual: `.evidence/055/palettes/`

MODIFIED theme/R8 Weave texture: adds "With the setting 'Linen texture' off (settings/R3), the keyboard, the strip, the emoji panel and the emoji search bar are drawn on plain keyboard background and no texture is generated; no color changes. The same on a pure black (#000000) keyboard background, whatever the setting: threads would turn it grey."
- AC1 unchanged.
- AC2 Off, each palette, light and dark → the background outside plates, slots and the number row band is exactly the keyboard background color in the four views; plates, texts and band as with it on; no texture generated · test: app/src/test/kotlin/io/github/acdc14/lino/theme/WeaveTest.kt "weave off leaves the plain color"
- AC3 On, the existing palettes → the same pixels as on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/theme/WeaveTest.kt "weave on is unchanged"
- AC4 On, Ink → threads in light; in dark the background is exactly #000000 · test: app/src/test/kotlin/io/github/acdc14/lino/theme/WeaveTest.kt "pure black has no weave"
- AC5 Captures at 360 dp, on and off, light and dark, in Lino, Graphite and Ink: letters with the strip, emoji panel, emoji search → no seams between views, nothing else changes · manual: `.evidence/055/weave/`

MODIFIED settings/R3 Preferences: new row "Linen texture | on, off (theme/R8) | on", stored as `linen_texture`; a switch on the style screen (settings/R11), right after Palette.

| Text | en | es |
|---|---|---|
| Row | Linen texture | Textura de lino |
| Its hint | A subtle weave behind the keys. The colors stay the same without it. | Una trama sutil detrás de las teclas. Sin ella, los colores no cambian. |

- Earlier ACs unchanged.
- AC20 Empty store → on; "false" → off; "garbage" → on, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "linen texture on by default"
- AC21 Row right after Palette with its hint; off, not saved → the drawing without the weave and nothing stored; Save → stored; texts in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StyleScreenTest.kt "linen texture switch"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC22 The row at 360 dp, en and es, light and dark → nothing clipped · manual: `.evidence/055/settings/`

MODIFIED settings/R4: "linen texture" joins the settings the keyboard applies, saved or temporary (settings/R12).
- AC1 to AC6 unchanged; AC1 also covers it.
- AC7 Test field open, switch the texture off without saving → the open keyboard loses it at once; another app's field → with it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TemporaryStyleTest.kt "texture off shows at once"

MODIFIED settings/R11 Style screen: "Linen texture" joins the rows, between Palette and Keyboard height.
- AC1 with nine rows; the rest unchanged.

MODIFIED theme/R14 Visual reference: `guide.html` and the three images get the new palettes, and the keyboard with and without the weave.
- AC1 also covers the new palettes · test: app/src/test/kotlin/io/github/acdc14/lino/theme/DesignReferenceTest.kt "guide matches the palettes"
- AC2 becomes: The images beside this change's captures → same look · manual: `docs/design/` and `.evidence/055/`

## Lenses
security ✗ · ui ✓ new palettes, a new row, the visual reference · data ✓ one new prefs key, no migration · performance ✗ off draws a flat color instead of a shader; nothing allocated in `onDraw` · ops ✗ · testing ✓

## Assumptions
- The default is the weave on: it is Lino's signature (`docs/design-system.md`, Direction), and an update must not change anyone's keyboard.
- One setting for every palette, dynamic color included. Ink dark never has the weave: the owner picked it for its pure black, and its capture had none. The switch says nothing about it.
- Named "Linen texture", not "weave": plainer for the user.
- The table's values already meet the contrast pairs and the number row tones (calculated 2026-12-22); if one has to change in the build, the owner sees the adjusted value first (theme/R3).
- ui: option set that grows → ten rows on Android 12+, counting Lino and dynamic color; under the 15 where a list needs search. The new ones take their place in the current order (Lino first, then by id, dynamic last).
- ui: motion, dense surfaces, forms, navigation → none new.
- data: an older version shows Lino for a palette it doesn't know and ignores `linen_texture`.
- testing: unit for pixels, contrast and settings; captures for the look.

## Plan
1. Four files in `app/src/main/assets/palettes/` and their names in en and es.
2. `theme/ThemeResolver.kt` (`LinoTheme` says whether it has the weave, so the caches follow it), `theme/Weave.kt`, `theme/KeyboardPainter.kt`, and the four views that draw it.
3. `settings/Settings.kt`, `SettingsRepository.kt`, `StyleScreen.kt`, strings; `ime/LinoInputMethodService.kt`.
4. `docs/design/` (`guide.html` first, then the three images), `docs/design-system.md` (Direction, Palettes, Linen weave), `docs/decisions.md` (palettes picked and dropped, texture setting).
- Tests: as listed.
- Risks: in Ink, plates, popups and selected states have little or no color to tell them apart, light popups above all (popup surface = key = white): AC6; `LinoTheme` is compared to decide rebuilds, so the new field must take part in it.
- Build: `ThemeChoice.weave` and `LinoTheme.weave` carry the setting (part of equality); `LinoTheme.hasWeave` is false off or on #000000, so the views generate no tile and `KeyboardPainter.background` draws the plain color; `Style.linenTexture` rides the temporary style; `StyleDrawing`, the IME and the debug gallery pass it. `WeaveTest` "weave on is unchanged" pins the tile of the five existing palettes, taken from the parent commit. The design export window grows to fit eighteen blocks.

## Result
- Approved: in session, 2026-12-22
- Spec recheck: still right. 054 merged since approval: the style screen has eight rows, so the switch makes nine, right after Palette; the palette page lists the files as they are, so it shows the new ones with no change; `docs/design/` exists and `DesignReferenceTest` covers it. No decision changed.
- Build: unit tests and `.setout/run-check.sh` pass; the weave tests compare the four views pixel by pixel, on and off, in every palette, light and dark.
- Verify: `tools/e2e.sh` OK (67 tests) on the emulator; `SettingsDriver.openPalettes` now waits for Clay, the page's second row, since Slate moved below the open keyboard. Captures generated in `.evidence/055/` (`WeavePalettesCaptureE2ETest`): `palettes/` (40: each new palette light and dark, letters with the number row and the strip, key popup, long-press popup, emoji panel; palette page and its end, en and es), `weave/` (36: Lino, Graphite and Ink, light and dark, on and off, letters with the strip, emoji panel, emoji search), `settings/` (28: the style screen in Lino and each new palette, light and dark, en and es; the row at 360 × 640 dp on and off). One capture, `weave/letters-lino-light-on`, caught the strip before it showed "hol"'s completions; the weave is what it shows. The light captures at 360 × 640 dp keep light system bars in dark, the known `settings-bars-display-size` idea.
- Review ui: PASS — palette page ten rows in en and es, none clipped; Plum told apart from Lavender; Ink popups readable in light and dark; weave off flat with no seams, Ink dark pure black; Linen texture row after Palette, not clipped at 360 × 640; foundations image matches the captures. Noted: in the es light 360 × 640 capture the Number row hint is cut by the scroll viewport, not by the new row.
- Review data: PASS — `linen_texture` is additive, on by default, garbage falls back to on, no migration; existing palette files untouched and pinned; no personal data.
- Review testing: PASS — breaking theme/R8 AC2 (`hasWeave` forced on) failed `WeaveTest`, breaking settings/R3 AC20 (default off) failed "linen texture on by default"; files restored.
