# 040 Back to letters · editing, typing, settings · S

Goal: After typing a symbol, the keyboard goes back to the letters by itself, so `ABC` is rarely needed.
Depends on: editing/R1, R2 (029), typing/R4 (003), typing/R16 (037), settings/R3, R4 (008). Build order: after 044
Out of scope: the number, date/time and phone pads (their pages are digits and have no space); emoji search; the long-press popups on the letters page; returning on Enter or after a time; layout changes; version bump and release.
Verify: local (needs: KVM emulator)

Owner decision, session 2026-12-19: `¿`, `¡` and `'` return at once; any other symbol returns on the space that follows; a space after a digit stays on symbols; a setting, on by default. Session 2026-12-20: a sum keeps the page, so an operator after a number stays.

## Requirements

MODIFIED editing/R1: "`ABC` returns to letters" becomes "`ABC` returns to letters, and so does typing as editing/R7 says". Rest and ACs unchanged.

ADDED editing/R7 Back to letters: with the setting "Return to letters after a symbol" on (Typing section, on by default), both symbols pages go back to the letters page:

| Last character typed on a symbols page | Returns |
|---|---|
| `¿`, `¡`, `'` | at once |
| a digit | never by itself: a space stays on the page |
| an operator (`+` `-` `×` `÷` `*` `/` `=`) after a digit, with or without spaces between them | never by itself, like a digit |
| any other character | when the next space is typed |

Typing from a key or from a long-press popup counts the same. Moving between the two symbols pages keeps the last character; deleting forgets it, and so does a space, except that a digit still counts for the operator after it ("5 + "): a space with nothing typed before it on the page stays. Only what is typed on the symbols pages counts, not the number row's digits. Enter changes nothing. The space is typed as always, double space included. Applies in every field with letters and symbols pages (text, email, URL, password); the pads and emoji search keep their page. The keyboard's height and the bottom row don't move (typing/R15, R16). With touch exploration on, the automatic return is announced as "Letters". Off: only `ABC`, the emoji panel and a new field return, as before.
- AC1 Setting on, each of the two symbols pages where the character exists: hold "?" and lift ("¿"), hold "!" ("¡"), tap "'", and "'" from the period's popup → typed, and letters shown at once; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "opening marks and apostrophe return at once"
- AC2 Typed alone, every other non-digit character of both pages and their popups, currencies included → page kept; then space → typed, letters shown · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "other symbols return on space"
- AC3 "5" + space → stays; then "€" + space → letters, field "5 € "; "3.5" + space → stays; "10%" + space → letters; "5 + 3 = " and "5+3 " → stays at every step; "- " alone and "5 € - " → letters · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "digits stay on symbols"
- AC4 Open symbols and tap space → stays; "?", delete, space → stays; "€" on page 2, `?123`, space → letters; "?" + Enter → stays · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "only the last symbol counts"
- AC5 "don", symbols, "'", "t" → "don't" as one word: the strip's typed word is "don't" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "apostrophe continues the word"
- AC6 Setting off, the cases of AC1 and AC2 → page kept · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "off keeps the page"
- AC7 Phone pad's symbols page: "/" → page kept; emoji search on the symbols page: "'" and "?" + space → page kept, the query gets them · test: app/src/test/kotlin/io/github/acdc14/lino/ime/BackToLettersTest.kt "pads and emoji search keep their page"
- AC8 Touch exploration on, "¿" → "Letters" announced once; off → nothing announced · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "automatic return is announced"
- AC9 Number row on and off, portrait and landscape: "?" + space → keyboard height and insets unchanged, space key in the same place · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "automatic return keeps height and insets"
- AC10 Recording at 360 dp, light: "hola, ¿qué tal? 5 € y 10" typed with the pages returning by themselves → no flicker, nothing moves but the keys' labels · manual: `.evidence/040/`

MODIFIED typing/R4 Touch: adds "If that commit changes the page (a layer key, editing/R7), the second finger presses the key now under it on the new page." Rest and ACs unchanged.
- AC4 On symbols, "?" typed and space still held, a second finger goes down where "h" is on the letters, both lift → "? h", letters shown; same with "'" held, then "t"; fails on the parent commit (the second key is lost) · test: app/src/test/kotlin/io/github/acdc14/lino/ime/TouchTest.kt "rollover across a page change types both keys"

MODIFIED settings/R3: new row "Return to letters after a symbol | on, off | on".
- AC7 Empty store → on; "false" → off; "garbage" → on, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "back to letters on by default"
- AC8 Row in Typing, after "Double space types a period", with its hint; tap → stored; label and hint in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "back to letters switch"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC9 Typing section at 360 dp, en and es, light and dark → nothing clipped · manual: captures in `.evidence/040/settings/`

MODIFIED settings/R4: "back to letters" joins the settings applied at the next show; ACs unchanged except AC1, which covers it.

## Lenses
security ✗ nothing read or kept; only the kind of the last character, in memory · ui ✓ · data ✓ one new prefs key, no migration · performance ✗ · ops ✗ · testing ✓

## Assumptions
- ui: copy → "Return to letters after a symbol", hint "¿, ¡ and ' return at once; other symbols, when you type a space." / "Volver a las letras tras un símbolo", "¿, ¡ y ' vuelven al momento; los demás símbolos, al escribir un espacio."
- ui: motion → none, as page switches today; mockup → none, no new screen.
- ui: accessibility → the announcement reuses the existing "Letters" label; a page that changes alone would otherwise be silent.
- `,` and `.` of the symbols pages' bottom row are symbols: "3," + space returns.
- An operator after another symbol ("(2 + 3) * ", "10% + ") returns to letters: only a digit before it marks a sum.
- Password fields behave the same: what is typed there already shows the page.
- testing: levels → unit for the rules, the recording for the feel; error cases → off, pads, emoji search, invalid value.

## Plan
1. New pure `ime/BackToLetters.kt`: last character, and whether a digit came before an operator → none, at once or on space.
2. `LinoInputMethodService`: `onKey` (character, space, delete) and `onAlternative` ask it and set `keyboard.layer`; not in emoji search nor on pads; announce with touch exploration.
3. `KeyboardView.onTouchEvent`: after a rollover commit that changed the page, look the second finger's key up in the new frame instead of dropping it.
4. `Settings`, `SettingsRepository`, `SettingsScreen`, strings en and es.
- Tests: new `BackToLettersTest`; the rest in the files above; run `tools/e2e.sh` (typing is a critical flow).
- Risks: the rollover change also applies to `ABC` and `?123`, which lose the second key today, but not to the emoji key, where the panel takes the keys' place; tests that type symbols and expect the page to stay (e.g. `CommaShortcutsTest`) may need the setting off.

## Result
- Check: `.setout/run-check.sh` → pass
- Verify: `tools/e2e.sh` → OK (40 tests)
- Manual: editing/R7 AC10 → recorded at 360 dp, light, and checked frame by frame: each return is a single frame, no blank or partial page, only the keys' labels change
- Manual: settings/R3 AC9 → captures in en and es, light and dark: nothing clipped
- The pads need no exception in the code: they have no space and none of the characters that return at once
- Reviews: ui PASS · data PASS · testing PASS (broke editing/R7 AC3 and typing/R4 AC4: their tests failed both times; "5 + 3 = " covers the operator after a digit on its own)
