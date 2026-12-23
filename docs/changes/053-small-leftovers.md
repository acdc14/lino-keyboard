# 053 Small leftovers · emoji, field-layouts, editing, theme, learning · S

Goal: Close four small notes left by earlier reviews: a failed emoji load recovers, a wrong digits row leaves a log line, the "…", ";" and "+" key hints are easier to see, and the "Delete all" dialog of the learned words says what it really does.
Depends on: emoji/R4, R6 (009, 034), editing/R8, R9 (047), theme/R1 (002), learning/R5, R8 (043)
Out of scope: a setting to hide the hints (054); the look of the other hints; what "Delete all" deletes; an error screen in the emoji panel.
Verify: local (needs: KVM emulator)

Today (code, 2026-12-22):
- `loadEmoji()` handles no failure: an exception in the loader ends the app's process, keyboard included. If it were only caught, `emojiLoading` would stay true and emoji would never load again.
- If the emoji list can't be read, the loader returns an empty catalog. It is kept as good, and `recents.keepOnly` then deletes every stored recent emoji.
- `withNumberRow` and `withHeldDigits` skip the digits without a log when the symbols page's first row has a key that isn't a character.
- Every hint is 10 sp, so "…", ";" and "+" cover few pixels.
- The dialog's title always says "learned words"; "The words you deleted before can be learned again" can be read as if they were being recovered.

## Requirements

MODIFIED emoji/R6: adds "A load that fails (an exception, or a list that is missing, unreadable or empty) never stops the keyboard and changes nothing stored, recents included. It logs the exception type at most, and the panel stays as while loading. It is tried again at the next panel open, or at the first word typed after the keyboard is shown again, not at every word."
- AC2 to AC7 unchanged.
- AC8 The loader throws → no crash, typing goes on, one log line; panel opened again with a good loader → tabs and grid show; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "failed load is tried again"
- AC9 Recents 😀 🐱 stored, the emoji list missing or empty → the store still has both, and the next good load shows them; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "failed load keeps the recents"
- AC10 The loader throws, then ten words typed in the same field → no new load; keyboard shown again and one word typed → one load · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "failed load is not repeated at every word"

ADDED field-layouts/R7 Digits row check: when the first row of a language's symbols page has a key that isn't a character, the letters show without number row and without digits on hold, as today, and a log line names the language, once per language. A layout without a symbols page is valid and logs nothing.
- AC1 Symbols page whose first row has a delete key, number row on and off, shown three times → letters as in the layout file, one log line with the language · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "wrong digits row is logged once"
- AC2 No symbols page; and es and en as shipped → no log line · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "valid layouts log nothing"

MODIFIED editing/R9 Key hints: after "Drawn in the key hint size (theme/R1) and the secondary text color", adds: "A hint that is neither a letter, a digit nor a currency sign ('…', ';', '+', '¡', '¿') is drawn in bold at 1.4 times that size, on the same baseline. When a hint would touch a label, these give up their extra size first; then the rule below applies."
- AC1 to AC8 unchanged; AC5 also covers the larger hints.
- AC9 360 dp, font scale 1.0 → "…", ";" and "+" at 14 sp in bold; "é", "1" and "€" at 10 sp, regular; one baseline per page · test: app/src/test/kotlin/io/github/acdc14/lino/ime/KeyHintTest.kt "punctuation hints are larger"
- AC10 Before and after at 360 dp, light and dark, in Lino and Graphite: letters, symbols 1, phone pad → the three hints readable at a glance and still quieter than the labels · manual: captures in `.evidence/053/before/` (parent commit) and `.evidence/053/after/`

MODIFIED theme/R1 Token set: key hint adds "punctuation hints × 1.4, bold (editing/R9)". ACs unchanged.

MODIFIED learning/R5: "its dialog says it forgets them too" becomes "its dialog follows what there is to delete:"

| There are | Text | en | es |
|---|---|---|---|
| Learned words only | Title | Delete all learned words? | ¿Borrar todas las palabras aprendidas? |
| | Body | They are erased at once and can't be recovered. | Se borran al momento y no se pueden recuperar. |
| Both | Title | Delete all learned words? | ¿Borrar todas las palabras aprendidas? |
| | Body | They are erased at once and can't be recovered. The list of words you had deleted is erased too, so Lino can learn those again if you type them. | Se borran al momento y no se pueden recuperar. También se borra la lista de palabras que ya habías borrado, así que Lino podrá volver a aprenderlas si las escribes. |
| Deleted words only | Title | Delete the list of deleted words? | ¿Borrar la lista de palabras borradas? |
| | Body | Lino will no longer remember which words you deleted and can learn them again if you type them. This can't be undone. | Lino dejará de recordar qué palabras borraste y podrá volver a aprenderlas si las escribes. No se puede deshacer. |

- AC1 to AC9 unchanged.
- AC10 Each of the three cases → its title and body; confirm → both tables empty · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LearnedWordsScreenTest.kt "delete all says what it deletes"
- AC11 Texts in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC12 The three dialogs at 360 dp, en and es, light and dark → nothing clipped · manual: captures in `.evidence/053/dialog/`

## Security
- Personal data: nothing new. "Delete all" still empties both lists; a failed emoji load no longer deletes the recents.
- Logs: the exception type and the language code only, never typed text, words or emoji.

## Lenses
security ✓ learned words copy, logs · ui ✓ hint size, dialog copy · data ✓ stored recents survive a failed load; no format change · performance ✗ sizes computed with the labels, nothing in `onDraw` · ops ✗ · testing ✓

## Assumptions
- Hints: size and weight, not color. Secondary text already meets AA on the key plate. "¡" and "¿" follow the same rule, so it needs no list of keys.
- ui: panel after a failed load → as while loading, no error message. The files are inside the APK, so this is a safety net; opening the panel again is the retry.
- ui: motion, navigation, screens → none new.
- data: deletes or transforms data → no; it stops an accidental deletion.
- `docs/design/` doesn't exist yet: this change updates only the text of `docs/design-system.md`; 054 creates the images, with these hints in them.
- testing: unit for the logic, captures for the look; error cases → loader exception, missing and empty list, wrong digits row.

## Plan
1. `emoji/EmojiCatalog.kt`, `ime/LinoInputMethodService.kt`: an empty list is a failed load; the loader reports success or failure to the main thread, which resets `emojiLoading` and holds retries until the next panel open or show.
2. `layout/FieldLayouts.kt`: both digit helpers share one check that logs.
3. `theme/Tokens.kt`, `theme/PaintSet.kt`, `ime/KeyHints.kt`: size and weight of punctuation hints.
4. `settings/LearnedWordsPage.kt`, strings in en and es (`LEARNED_DELETE_ALL_FORGETS` replaced).
5. `docs/design-system.md` (type, key plate); `docs/decisions.md`, only the reason of the on-demand E2E (the repo is public now).
6. `KeyHintsCaptureE2ETest`, `DeletedWordsCaptureE2ETest`: the captures of editing/R9 AC10 and learning/R5 AC12.
- Tests: as listed.
- Risks: "¿" at the larger size beside "?" on the narrowest plates (editing/R9 AC5).

## Result
- Approved: in session, 2026-12-22
- Spec recheck: 2026-12-22 · still right: nothing merged since the approval touches this code
- Owner decision: correct the reason of the on-demand E2E in `docs/decisions.md` here · session 2026-12-22
- Check: `.setout/run-check.sh` OK (2026-12-23).
- Security review: 2026-12-23 · no findings (logs hold only the exception type and the language code).
- E2E (`tools/e2e.sh`, local emulator): OK, 59 tests and first show after boot in es and en. Two earlier runs failed in the boot checks only, unrelated to this change: a System UI "not responding" dialog took the first tap (es), then `nav_height` read no nav bar inset right after the en reboot.
- Verify editing/R9 AC10: 60 captures in `.evidence/053/before/` (parent's app code) and `.evidence/053/after/`, sheets in `sheets/`: "…", ";", "+", "¡", "¿" bold and larger in Lino and Graphite, light and dark, on letters, symbols 1 and phone pad; one baseline, no hint touches a label; "€" and digits unchanged.
- Verify learning/R5 AC12: the three dialogs in en and es, light and dark (`.evidence/053/dialog/`, 12 captures): each case shows its title and body, nothing clipped.
- Review security: PASS · logs hold the exception type and the language code only; "Delete all" still empties both tables in the three cases; a failed load touches nothing stored.
- Review ui: PASS · punctuation hints bold ×1.4 on one baseline, quieter than labels, "¿" clear of "?"; "€" and digits unchanged; the three dialogs show their own copy in en and es, nothing clipped.
- Review data: PASS · a failed load never reaches `recents.keepOnly`; stored format unchanged; `deleteAll` still clears both tables in one transaction.
- Review testing: PASS · AC8 `LinoInputMethodService.kt:558` (no reset on panel open) → test fails; AC9 `LinoInputMethodService.kt:680` (no empty-list check) → test fails. Out of scope: the AC8 break also fails RecentsTest "failed load keeps the recents" (its next good load goes through a panel open).
