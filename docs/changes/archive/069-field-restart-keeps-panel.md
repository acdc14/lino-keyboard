# 069 A field restart keeps the panel · field-layouts, emoji, clipboard, glide · M

Goal: When the app restarts the field the user is in, what the user was doing goes on: the open panel or search, Undo, a hold on Clear and the glide being looked for.
Depends on: 063 (emoji/R9), 064, 065, 067, emoji/R3, R4 (009), clipboard/R3 (059), glide/R3, R4 (061)
Out of scope: hiding the keyboard, a rotation or another field, which close the panel as today; which apps restart their fields; version bump and release.
Verify: any

Escaped defect, found in an audit of `main`. Type: bug (009, 059, 061). emoji/R3 says that nothing typed while searching reaches the app; emoji/R4 and clipboard/R3 list what closes a panel, and a restart isn't there.

| Case on `dc77ddc`, then `onStartInputView(sameInfo, true)` | Result | How it is known |
|---|---|---|
| emoji panel open | letters shown | reproduced as a JVM test |
| emoji search open | closed: the next letters go into the app | read in the code (same call) |
| clipboard panel after deleting an item | closed, and its Undo lost | read in the code (same call) |
| glide lifted, its word not found yet, a key tapped after it | the word and the key are lost | read in the code |

Cause: `onStartInputView` calls `showLetters()` whether or not it is a restart, and `dropGlide(sameField = true)` spares the stroke but still cancels the lookup and empties the queue behind it.

## Requirements

ADDED field-layouts/R8 Field restarted by the app: when the app restarts the field that has the focus (`restarting`), the keyboard stays as it is, and only what the new `EditorInfo` changes is applied (Enter action, layout, policy).
- Kept: the emoji panel with its tab, position and recents order; the emoji search with its query and results; the clipboard panel; Undo in both panels and a hold on Clear (emoji/R9); a glide's stroke, the word being looked for and the keys waiting for it (glide/R3).
- If the field's policy no longer allows one of them (emoji key, clipboard, suggestions), that one ends and the letters show; a glide's pending word is dropped.
- With the letters shown, the word at the cursor follows suggestions/R7 (064, 067), and a finger already down follows typing/R4 (065). (069)
- AC1 Emoji panel on another tab, field restarted → panel still open on that tab; search open with "ga", restarted, "t" → query "gat", nothing in the app; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "a restart keeps the panel and the search"
- AC2 Clipboard panel, delete one item, restart, Undo → the item back; recents cleared, restart, Undo → back; Clear held, restart before the delay → cleared at the delay; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/panel/ClearButtonTest.kt "a restart keeps undo and the hold"
- AC3 Glide "hola", lift, tap "s", restart before the word is found → "holas" written; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideGestureTest.kt "a restart keeps the word being looked for"
- AC4 Panel or search open, restarted as a password field → letters; glide pending, restarted as a password field → nothing written · test: app/src/test/kotlin/io/github/acdc14/lino/field/PasswordFieldTest.kt "a restart as password closes the panel"
- AC5 Panel or search open: another field starts, the keyboard hides and shows, or the view starts again without a restart (a rotation) → letters, as today · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "only a restart keeps the panel"
- AC6 Panel open, restarted with another Enter action → back on the letters, Enter shows the new one · test: app/src/test/kotlin/io/github/acdc14/lino/ime/EnterKeyTest.kt "a restart updates enter behind the panel"

## Security
- A restart can turn a field into a password field: the new policy is applied before anything is kept (AC4). Nothing new is stored or logged.

## Lenses
security ✓ the field's policy can change in a restart · ui ✗ no new screen or element; what closed by mistake stays · data ✗ · performance ✗ · ops ✗ · testing ✓

## Assumptions
- A restart after the app's text changed → a glide's pending word is still written at the cursor, as when it arrives without a restart.
- An app that empties the field and restarts it (a chat's send) → the panel stays open, useful to send several emoji; a pending glide word goes into the emptied field. Alternative: drop the glide when the text is empty.
- Which restart counts as the same field → Android's `restarting` flag, as in 064 and 065.
- Built after 063: its clear button and Undo are what AC2 tests.
- testing: levels → Robolectric, calling the service as Android does. Failure cases → AC4; what must not change → AC5.
- testing: Verify scenario → the E2E suite (emoji search is a critical flow), with `tools/e2e.sh` or the label `e2e`.

## Plan
- `LinoInputMethodService`: a restart goes back to the letters only when the new policy doesn't allow what is open (`allows`), and the glide being looked for, with the keys waiting for it, is dropped only for another field or where glide isn't allowed. The policy is read before deciding.
- The strip's emoji slot follows the field, not what shows when the field starts: a restart with a panel open would leave it off.
- Tests: the ones the ACs name, plus `PanelBackTest`; `ImeHarness.restart`.
- Risks: something of the old field kept in a field that became a password (AC4).

- Pending from 077: a panel kept in a restart must keep Back too (the callback stays registered once, one Back → letters; `PanelBackTest`)

## Result
- Approved: in session, 2026-12-28
- Spec recheck: 2026-12-30, still right against `field-layouts`, `emoji`, `clipboard`, `glide` and `suggestions` with 063 and 077 in; nothing approved changes
- Security review: 2026-12-30, the diff read by hand following the checklist of `/security-review` (the skill only sees the diff of its own folder): no findings. The restarted field's policy is read before anything is kept; nothing new is stored or logged
- Review security: 2026-12-30, CONCERNS, nothing of the old field reaches a password · known limit, as the Assumptions take Android's flag: an app that hosts several fields in one view may report a move between them as a restart, and a glide still being looked for (up to 500 ms) is then written in the new field, only where glide is allowed · restart into a numeric password had no test (added)
- Without the fix (063's code): AC1, AC2, AC3, AC6 and the kept Back fail; AC4 and AC5 pass, as nothing was kept
- Verify: the unit tests of the touched areas pass with the change; `tools/e2e.sh` runs in CI (label `e2e`)
- Review testing: 2026-12-30, PASS · a restart that drops the pending glide (AC3) → "a restart keeps the word being looked for" fails; a restart as a password that keeps it (AC4) → "a restart as password closes the panel" fails
- With 078 merged: `onStartInput` reads "Always show suggestions" too, or a restart of a flagged field would drop the glide it now allows · test: `GlideGestureTest` "a restarted flagged field follows the setting", fails without it. `TappedWordTest` calls `change(ime)`: with the lambdas of `EmojiPanelTest`, the Kotlin compiler rejects `ime.change()`. Reviews not repeated: one line and its test
