# 059 Clipboard history · clipboard, editing, settings, typing, release · M

Goal: Whoever turns it on can insert any of the texts copied recently, not only the last one, without Lino keeping passwords or writing copied text to storage.
Depends on: typing/R13 (003), editing/R6 (029, 037), field-layouts/R1, R5 (007), settings/R3, R4 (008), release/R6 (015, 043), 058 (order of the comma menu)
Out of scope: images, files and rich text; pinned items; editing an item; search; syncing; export; suggesting a copied item in the strip; reading what was copied before the setting was on or while another keyboard was in use; clearing or changing the system's own clipboard.
Verify: local (needs: KVM emulator)

## Statements affected
| Where | Says today | With this change |
|---|---|---|
| `CLAUDE.md`, conventions | "Nothing typed is stored or logged; only opt-in learned words are persisted." | still true; add "clipboard history, opt-in, is kept in memory only" |
| `docs/product.md`, Scope | "Out of scope for v1: … clipboard history" | moved to In v1 |
| `docs/product.md`, Data and security | "typed text is never stored or sent"; list of personal data | still true; add copied texts to the list |
| `docs/security.md`, Controls | "Typed text is never persisted or logged; only learned words, opt-in…" | still true; add the controls of this change |
| `docs/security.md`, Assets, Personal data, Accepted risks | no clipboard | new asset, new row, the limit above |
| typing/R13 | "typed text is never logged or stored" | names the exception in memory |
| release/R6 | what the privacy notice lists | adds clipboard history |
| App (`PRIVACY_TYPED`, `PRIVACY_STORED`, `PRIVACY_DELETE`, en and es) and `PRIVACY.md` | "Lino doesn't log it or store it, except the words you choose to let it learn." and the lists of what is kept and how to delete it | new text below |

Not affected: `ABOUT_PRIVACY_TEXT` ("nothing you type leaves your device"), `PRIVACY_SUMMARY`, no `INTERNET` permission, the backup rules, README.

## Requirements
ADDED clipboard/R1 Capture: with "Clipboard history" on and Lino as the chosen keyboard, each text copied in any app joins the history, newest first. The metadata is checked before the content is read:
- Never kept: a clip marked `ClipDescription.EXTRA_IS_SENSITIVE` (its key, `android.content.extra.IS_SENSITIVE`, is checked on every Android version, not only from 13); one copied while a password field (text, visible, web or numeric) or a field with `IME_FLAG_NO_PERSONALIZED_LEARNING` was focused, with the keyboard open or hidden, even if the notice of the copy arrives after the focus moved; one that arrives while the device is locked. When it can't be told, it isn't kept.
- Text only: the clip's first item, as plain text. Images, files, links to content and empty or blank text are skipped, and nothing is asked of the app that copied. Over 10,000 characters it is skipped, not cut.
- Copying again a text already there moves it to the top and restarts its hour.
- Nothing copied before the setting was on, or before the keyboard's process started, is added: Lino can't know where it was copied.
- AC1 On, copy "uno", then "dos" → history "dos", "uno"; off → nothing is read · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardCaptureTest.kt "keeps copied text newest first"
- AC2 Clip with the sensitive extra, on API 29 and 36 → not kept, and its content never read · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardCaptureTest.kt "sensitive clips are never read"
- AC3 Each password kind and the private flag focused, keyboard open and hidden → not kept; then focus a normal field and copy → kept · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardCaptureTest.kt "nothing kept from password or private fields"
- AC4 Copied in a password field, the notice arrives with a normal field already focused → not kept · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardCaptureTest.kt "late notice from a password field"
- AC5 URI, intent, blank, 10,001 characters → skipped, no content provider opened; 10,000 characters → kept whole · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardCaptureTest.kt "only plain text within the limit"
- AC6 "uno", "dos", "uno" → "uno", "dos" · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardHistoryTest.kt "repeated text moves to the top"
- AC7 A clip already on the clipboard when the setting is turned on or the service starts → not added · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardCaptureTest.kt "earlier clip is not imported"

ADDED clipboard/R2 Retention: at most 20 items, each for 1 hour from its copy, in the memory of the app's process only: never in a file, database, preference, saved state, log or backup. An expired item is never shown or inserted, and is dropped from memory as soon as the process runs after its hour. Changing the device's clock doesn't lengthen it. Turning the setting off erases everything at once.
- AC1 Item at 59 min 59 s → listed; at 1 h → gone, also with the panel open; clock set back a day → still gone at 1 h · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardHistoryTest.kt "items expire after an hour"
- AC2 21 texts → the oldest is dropped · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardHistoryTest.kt "keeps the last twenty"
- AC3 Setting turned off, without showing the keyboard again → history empty; turned on again → still empty · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardCaptureTest.kt "turning off erases at once"
- AC4 Copy, list, insert and delete "secreto" → no file under the app's data folder contains it, no log line either · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "copied text never stored or logged"

ADDED clipboard/R3 Panel: "Clipboard" in the comma's menu (editing/R6) opens a panel in the place of the keys, at their height, between the side margins and in the docked area of one-handed mode, like the emoji panel.
- List: one row per item, newest first, up to 2 lines with an ellipsis and line breaks shown as spaces, at least 48 dp tall, with a delete button of 48 × 48 dp; it scrolls. Tapping a row inserts the whole text at the cursor, replacing any selection, exactly as copied, and goes back to the letters. The word being typed is ended first; the inserted text isn't autocorrected or learned.
- Bar: ABC, "Clear" and delete backward, as in the emoji panel. Deleting an item or clearing shows "Undo" in the place of "Clear" until the next change or the panel closes. Undo never brings back an expired item.
- Empty: "Texts you copy appear here for an hour".
- It closes with ABC, back, a change of field or when the keyboard hides.
- AC1 "hola |" and an item "uno\ndos" → "hola uno\ndos|", letters shown · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardPanelTest.kt "tap inserts the whole text"
- AC2 Current word "hol" with a pending correction, insert "x" → "holx", nothing corrected or learned · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardPanelTest.kt "insert ends the word as typed"
- AC3 Delete one, Undo → back in its place; Clear, Undo → all back; Clear, close, open → empty, no Undo; expired meanwhile → not back · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardPanelTest.kt "delete and clear can be undone"
- AC4 Empty history → the empty text, no Clear · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardPanelTest.kt "empty state"
- AC5 Panel open → same height and insets as the letters, with side margins and one-handed mode too; back → letters, keyboard still open · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "clipboard panel keeps height and insets"
- AC6 TalkBack: each row reads its text, its button "Delete <text>"; the panel's name, deletes and undo are announced · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "clipboard panel nodes"
- AC7 E2E: setting on, copy two texts in the test host, open the panel, tap the second → inserted; focus the password field → no Clipboard item in the menu · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/ClipboardE2ETest.kt "insertsAnEarlierCopy"
- AC8 Captures at 360 dp, light and dark, en and es: full list with short, long and multi-line items, empty, after a delete, comma menu; one-handed in one theme → nothing clipped · manual: `.evidence/059/`

MODIFIED editing/R6 Comma shortcuts: a last item, "Clipboard" (`content_paste` icon), layout data id `clipboard`, on letters and symbols. Present only with the setting on; absent in password fields and while the device is locked. With 058, the order is language, settings, one-handed mode, clipboard: 4 cells of 48 dp in one row.
- AC13 Setting off, password field, device locked → no item; otherwise last, and it opens the panel with nothing inserted · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "clipboard item"

MODIFIED settings/R3 Preferences: new row "Clipboard history | on, off | off", in Privacy after "Learned words", stored as `clipboard_history`, with a hint (Assumptions).
- AC23 Empty store → off; "true" → on; "garbage" → off, other settings kept; an update never turns it on · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "clipboard history off by default"
- AC24 Row with its hint, tap → stored; en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "clipboard history switch"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"

MODIFIED settings/R4: turning "Clipboard history" on applies at the next show; turning it off, at once (clipboard/R2). ACs unchanged.

MODIFIED typing/R13 Privacy: "typed text is never logged or stored. Texts the user copies are kept only with clipboard history on, in memory (clipboard/R1, R2)." AC1 unchanged.

MODIFIED release/R6 Privacy notice: the list of what is kept adds clipboard history. The notice changes as follows, in the app and in `PRIVACY.md`:

| Text | en | es |
|---|---|---|
| What you type, second sentence | Lino doesn’t log it or store it, except the words you choose to let it learn. If you turn on clipboard history, it also remembers the texts you copy, for an hour. | Lino no lo registra ni lo guarda, salvo las palabras que decidas dejarle aprender. Si activas el historial del portapapeles, también recuerda durante una hora los textos que copies. |
| What is stored, after Recent emoji | Clipboard history: only if you turn it on (it is off by default). Lino remembers the last 20 texts you copied in any app, for an hour, in memory only: they are never written to storage. It skips what you copy in password fields or private typing, and what an app marks as sensitive. An app may not mark a password you copy from it; Lino can’t tell then, and remembers it like any other text. | Historial del portapapeles: solo si lo activas (viene desactivado). Lino recuerda durante una hora los últimos 20 textos que hayas copiado en cualquier app, solo en memoria: nunca se escriben en el almacenamiento. Se salta lo que copias en campos de contraseña o en escritura privada, y lo que una app marca como sensible. Puede que una app no marque una contraseña que copies de ella; en ese caso Lino no puede saberlo y la recuerda como cualquier otro texto. |
| How to delete it, after Recent emoji | Clipboard history: in its panel, one by one or all at once. Turning it off erases it, and so does restarting the phone. Your phone keeps its own copy of the last text, which Lino doesn’t erase. | Historial del portapapeles: en su panel, uno a uno o todo a la vez. Al desactivarlo se borra, y al reiniciar el teléfono también. El teléfono guarda su propia copia del último texto, que Lino no borra. |

- AC3 App text and `PRIVACY.md` equal, en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "PRIVACY md matches the privacy notice in the app"
- AC4 Wording signed off by the owner · manual: approval in Result

## Security
- New personal data: copied texts, in memory, opt-in, 1 hour, 20 items; row in `security.md`'s inventory. Never exported, logged or backed up.
- The clip is untrusted input: text only, size limit, no `coerceToText` (it can open another app's content provider), no intents or links followed.
- Password and private fields: decided from the field that has the focus even with the keyboard hidden, and by the time of the copy, not only by when its notice arrives.
- Shown only on an unlocked device; panel contents are never put in accessibility events except as the user explores them.
- Remaining risk: unmarked secrets (accepted by the owner, Assumptions); memory can be read on a rooted phone while an item lives.
- No new permission: the default keyboard may read the clipboard (Android 10+).

## Mockup
```
┌──────────────────────────────────┐
│ (suggestion strip, blank)        │
├──────────────────────────────────┤
│ Calle Mayor 12, 3.º B            │ 🗑
│ https://example.com/a/very/long… │ 🗑
│ Primera línea Segunda línea y un │ 🗑
│ texto que sigue hasta cortar…    │
├──────────────────────────────────┤
│ ABC          Clear            ⌫  │
└──────────────────────────────────┘
```

## Lenses
security ✓ personal data, untrusted input · ui ✓ new panel, setting, copy · data ✓ one prefs key; the history has no storage · performance ✗ 20 short rows; the clip is read once per copy · ops ✗ · testing ✓

## Assumptions
- Owner, in session, 2026-12-24: off by default and in memory only; 1 hour and 20 items; the risk of secrets their app doesn't mark is accepted, stated in the hint and the notice, and recorded in `security.md`, Accepted risks; it enters v1, and v1.0 waits for it.
- ui: copy → setting "Clipboard history" / "Historial del portapapeles"; hint "Hold the comma to insert texts you copied in the last hour. Kept in memory only. Passwords are skipped when the app marks them." / "Mantén pulsada la coma para insertar textos copiados en la última hora. Solo se guardan en memoria. Las contraseñas se omiten cuando la app las marca."; item and panel "Clipboard" / "Portapapeles"; empty "Texts you copy appear here for an hour" / "Los textos que copies aparecen aquí durante una hora"; "Delete %1$s" and "Undo" reuse the existing keys.
- ui: access → the comma's menu, as the other shortcuts; the strip stays blank when it has nothing to offer (suggestions/R11).
- ui: states → no loading or error: memory only. Motion → the emoji panel's swap (short token).
- ui: components → the clipboard row is new in `docs/design-system.md` and `docs/design/`; the bar is the emoji panel's.
- Private fields (incognito): nothing is kept from them, but the history can be used in them; in password fields it isn't offered, to keep its texts off the screen there. The system's paste still works.
- Android 12+ shows "pasted from your clipboard" when an app reads the clipboard; AOSP exempts the default keyboard. A phone maker could behave otherwise.
- Lino knows the focused field only while it is the chosen keyboard; that is also the only time it captures.
- testing: injected clock and clipboard; invented texts. Captures use invented texts too.

## Plan
1. `clipboard/`: `ClipboardHistory` (memory only, clock injected, one per process, erased from the prefs listener), `FocusLog` (which field had the focus when), `ClipboardCapture` (metadata, content, metadata again), `ClipboardPanelView`.
2. `panel/PanelView.kt`: the scrolling, touch and bar the emoji panel already had, now shared by both panels.
3. `ime/ImeFrame.kt` mode `CLIPBOARD`; `ime/LinoInputMethodService.kt`: `onStartInput` and `onFinishInput` report the focus with the keyboard hidden too; `prefs/PrefsStore.kt` `listen`, so turning it off acts at once.
4. `Shortcut.CLIPBOARD`, both layouts' comma, setting, strings, icon, privacy notice.
5. Docs in "Statements affected", `docs/design-system.md`, `docs/design/`, `docs/layouts.md`, `docs/decisions.md`.
- Tests: as listed.
- Risks: a late notice or a late focus report must fail closed (clipboard/R1 AC4); the shared panel must leave the emoji panel as it was (its tests unchanged).

## Result
- Approved: in session, 2026-12-24
- Spec recheck: still right. Only 058 merged since, and the spec already counts on it (menu order, docked area). No decision changed.
- Manual: release/R6 AC4 → wording in en and es signed off by the owner in session, 2026-12-24
- Build: unit tests and `.setout/run-check.sh` pass. The history listens to the setting only while it captures. clipboard/R1 AC2 on API 29 is checked with the version number faked in Robolectric: its runtime for API 29 would be a new pinned dependency. `ClipboardE2ETest` also checks it on a real API 29.
- Verify: `ClipboardE2ETest` passes on the emulators for API 36 and API 29: earlier copy inserted, a sensitive one not listed, no item in the password field's menu. Captures in `.evidence/059/` (20, `ClipboardCaptureE2ETest`): menu, empty, full list, after a delete, light and dark, en and es; one-handed on both sides in light. Nothing clipped.
- Security review: `/security-review` on the diff: nothing high or medium; one low, fixed: once the app reported the cursor, the last word of an inserted copy became the word being typed, so a space could autocorrect it or, with learning on Automatic, store it. `InsertedWords` keeps the words of what was inserted in the field out of both, by hash and until the field changes. Also closed: the undo outliving a recreated view, and inserting once the device is locked. And, against clipboard/R2, an expired row staying drawn up to a minute when the device slept with the panel open: the panel now drops expired texts each time it draws, and draws on waking ("an expired text is not drawn after the device sleeps").
- Review security: CONCERNS — clipboard/R1, R2 and the Security list hold, each AC with its test; no new permission or dependency. An inserted word edited after typing another one counts as typed and can be learned or corrected; `docs/security.md` claimed more and now states that limit.
- Review ui: PASS — panel, menu, setting, copy, design system and guide match the spec; the reviewer opened 6 of the 20 captures and the main session checked all of them: nothing clipped.
- Review data: PASS — the history has no storage; one key in the atomic store, missing or invalid gives off; no migration.
- Review testing: PASS — judging the focus by the current time (clipboard/R1 AC4) failed "late notice from a password field"; `InsertedWords` matching nothing (clipboard/R3 AC2) failed "an inserted word is never learned or corrected later"; files restored, tests pass again.
- Verify after the last fix: `ClipboardE2ETest` and the 20 captures repeated on API 36, all pass; not repeated on API 29, as the fix only redraws the panel.
- Close: editing/R6 and its AC12 said one-handed mode is the last item; they now follow the approved order, with the clipboard after it.
