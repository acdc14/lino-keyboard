# 078 Always show suggestions · suggestions, field-layouts, learning, settings, emoji · M

Goal: With a new setting, off by default, fields where the app asks for no suggestions get them, with corrections and autocorrect if it's on, and no word typed there is ever learned.
Depends on: field-layouts/R1 (007, 070), suggestions/R5, R7, R8, R11, R12 (011, 027, 041, 044, 064, 067), 068 (suggestions/R13), autocorrect/R2, R4 (012, 070), learning/R3, R6 (013, 026), glide/R3 (061), settings/R3, R4 (008)
Out of scope: password fields of any kind, a normal field an app declares as a visible password included; `TYPE_NULL` (070), number, phone and date pads; choosing per app or per field; corrections, autocorrect and glide in email and URL fields; the strip's look; version bump and release.
Verify: local (needs: KVM emulator)

Requirement change (owner): on v0.4.0 the strip is missing in normal text fields, reported by the owner in a browser's address bar, a messaging app and a search box. No suggestions, corrections or autocorrect there.

| Field, as read in the code | Emoji key | Strip today | With the setting on |
|---|---|---|---|
| text with `TYPE_TEXT_FLAG_NO_SUGGESTIONS` | yes | no, as specified (field-layouts/R1) | yes |
| visible password, which some apps use on normal fields for the same end | no | no | no: it can't be told from a real password |

**Not verified:** which of the two those fields are; their `inputType` hasn't been read. To check before Build, in each of the three: is the emoji key in the bottom row (flag) or not (visible password)? Or the field's `inputType` in `adb shell dumpsys input_method`: bit `0x80000` is the flag, `inputType & 0xff0` = `0x90` a visible password. Also `0x10`, a URL: completions only (R14). If none has the flag, this change doesn't solve the report and goes back to the owner.

## Requirements

ADDED suggestions/R14 Always show suggestions: a setting in the Typing section, right after "Suggest offensive words", off by default. Off: every field as before this change. On: a text, email or URL field with `TYPE_TEXT_FLAG_NO_SUGGESTIONS` is treated as the same field without the flag, except that no word is learned there (learning/R3).
- Text: strip, completions, corrections (R12), emoji (R8), the tapped word (R13), autocorrect and glide typing, these two if their settings are on. Email and URL: strip, completions and emoji, without corrections, autocorrect or glide, as without the flag.
- Never, whatever the setting: passwords of every kind, with or without the flag, `TYPE_NULL`, and number, phone and date pads.
- Words already learned are offered there if learning is Manual or Automatic, as in any field with suggestions.
- `IME_FLAG_NO_PERSONALIZED_LEARNING`, the emoji recents and the clipboard history work as with the setting off.
- A change applies the next time the keyboard is shown or the app restarts the field (settings/R4), without restarting the keyboard. The field's text doesn't change.
- Stored as `always_suggestions`, "true" or "false"; missing or invalid → off. An update never turns it on. (078)

| Text | en | es |
|---|---|---|
| Row | Always show suggestions | Sugerencias siempre |
| Hint | Also in fields where the app turns them off, with autocorrect if it’s on. Nothing you type there is learned. Never in passwords. | También en los campos donde la app las desactiva, con autocorrección si está activada. Lo que escribes ahí no se aprende. Nunca en contraseñas. |

- AC1 Off, text field with the flag → no strip, no composing text, "teh" + space → "teh ", no glide · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/AlwaysSuggestionsTest.kt "off changes nothing"
- AC2 On, text field with the flag → strip from the first frame, blank; "cancio" → "canción" offered, tap → "canción "; "hoka" → "hola" offered; "gato" → its emoji · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/AlwaysSuggestionsTest.kt "a flagged field gets suggestions"
- AC3 On, URL and email fields with the flag, autocorrect and glide on → same slots as without the flag; "teh" + space unchanged; a stroke writes nothing · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/AlwaysSuggestionsTest.kt "flagged addresses get completions only"
- AC4 On, the flag added to each password variation (text, visible, web, number), and to number, phone and date fields → no strip, no text read for a word, no composing text, no lookup; the same with `TYPE_NULL` · test: app/src/test/kotlin/io/github/acdc14/lino/field/PasswordFieldTest.kt "always suggestions never reaches private fields"
- AC5 On, en, text field with the flag: autocorrect on, "teh" + space → "the ", delete → "teh "; "5teh" + space → unchanged (070); autocorrect off → "teh " · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "flagged fields follow the setting"
- AC6 On, text field with the flag: glide on, stroke "hola" → "hola"; glide off → nothing · test: app/src/test/kotlin/io/github/acdc14/lino/glide/GlideGestureTest.kt "flagged fields follow the setting"
- AC7 Keyboard open in a field with the flag and "ho" typed; setting turned on in the store → nothing changes until the keyboard is shown again or the field restarts, then strip for "ho", and "la" → "hola"; turned off the same way → no strip, no composing text, "hola" still there, "s" → "holas" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "always suggestions applies on show and restart"
- AC8 On: from a field with the flag to a password field, then to a number one → no strip in either; back → strip; a restart that turns the flagged field into a password one → no strip, no text read · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripVisibilityTest.kt "always suggestions follows the field"
- AC9 Empty store → off; "true" → on; "garbage" → off, other settings kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "always suggestions off by default"
- AC10 Row between "Suggest offensive words" and "Double space types a period" with its hint, off; tap → stored; texts in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "always suggestions switch"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC11 On, type, pick and correct in a field with the flag → no captured log line contains the words · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "words in flagged fields are never logged"
- AC12 E2E, es, the host's text field with the flag: off → "cancio" typed, no suggestion; on, keyboard shown again → tap "canción" → "canción "; password field → no strip · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SuggestionsE2ETest.kt "alwaysSuggestionsInAFlaggedField"
- AC13 Captures at 360 dp, en and es, light and dark: the row off and on, whole hint, nothing clipped; the field with the flag with the setting off and on · manual: `.evidence/078/`

MODIFIED field-layouts/R1 Field policy (text as left by 070): "`TYPE_TEXT_FLAG_NO_SUGGESTIONS` turn suggestions off" gets "the flag, unless suggestions/R14 is on; then words aren't learned there". The policy is computed from `EditorInfo` and that setting. Rest unchanged.
- AC1 to AC4 unchanged, with the setting off.
- AC5 Table with the setting off and on: the flag with each kind (text, email, web email, URL, the four passwords, number, phone, date), alone and with `IME_FLAG_NO_PERSONALIZED_LEARNING`, plus `TYPE_NULL` → off: the values of the parent commit; on: only text, email and URL change, as in R14 · test: app/src/test/kotlin/io/github/acdc14/lino/field/FieldPolicyTest.kt "no-suggestions flag with every kind"

MODIFIED learning/R3: adds "and fields with `TYPE_TEXT_FLAG_NO_SUGGESTIONS`, also with suggestions/R14 on: no word is stored, no use is counted, and none can be added by hand (R6)". Rest unchanged.
- AC1, AC2 unchanged.
- AC3 R14 on, text field with the flag: Automatic, "zorblat" + space five times → nothing stored; a word stored with count 1 → count and last use unchanged; Automatic and Manual → no add icon, long-press on the left slot stores nothing; a learned word with 3 uses → offered; Off → not offered · test: app/src/test/kotlin/io/github/acdc14/lino/learning/LearningPolicyTest.kt "flagged fields never teach words"

MODIFIED emoji/R4 Recents: adds "A field where only the no-suggestions flag stops learning words (learning/R3) updates them as always." Rest unchanged.
- Existing ACs unchanged.
- Next free AC (063 and 076 also edit R4): R14 off and on, text field with the flag, emoji from the panel → recents updated; on, from the strip → updated; with `IME_FLAG_NO_PERSONALIZED_LEARNING` too → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "flagged fields keep the recents rule"

MODIFIED settings/R3: the table gets "Always show suggestions | on, off (suggestions/R14) | off". MODIFIED settings/R4: "offensive words" becomes "offensive words, always show suggestions". Their ACs unchanged; tested by suggestions/R14 AC7, AC9 and AC10.

The other ACs that name a no-suggestions field (suggestions/R5, R7, R8, R12 and R13, autocorrect/R4, glide/R3) hold as written with the setting off, its default.

## Security
- Why off by default: an app may set the flag because the field holds something sensitive or that isn't words (codes, user names, recovery phrases), and Lino can't know which. Showing words there has to be the user's choice.
- Why nothing is learned: the setting asks for help while typing, not for Lino to keep what the app marked. A learned word would stay on the device and show up in other apps.
- With the setting on, Lino reads up to 48 characters on each side of the cursor there (suggestions/R7, R13), in memory only, never logged or stored.
- Passwords don't depend on the setting: they're ruled out by the kind of field, before the flag is looked at (AC4, AC8).
- `EditorInfo` stays untrusted: the setting only lifts one known flag.
- `docs/security.md`, Controls: fields with the flag never teach words, and get suggestions only with this setting.

## Lenses
security ✓ reads text the app asked not to get suggestions for · ui ✓ one settings row; the strip in more fields · data ✗ one more key in the prefs store, no migration · performance ✗ same lookups · ops ✗ · testing ✓

## Assumptions
- Glide and emoji suggestions → follow, as in the same field without the flag: one rule, easy to explain. Alternative: only words and corrections.
- Learned words → offered there: they're already on the device and showing them stores nothing, and today they're offered under `IME_FLAG_NO_PERSONALIZED_LEARNING` too. Alternative: dictionary words only.
- Autocorrect → can change a user name or a code typed there. Accepted: only with both settings on; the hint says it, delete undoes it, and 070 leaves pieces after digits and symbols alone.
- URL with the flag → completions only. An address bar may be one, so a search typed there gets no corrections or autocorrect. Alternative: treat a flagged URL field as text, which would correct addresses.
- An app may use the flag because composing text disturbs it (its own completion in the field) → no workaround: turning the setting off is the way out. Verify looks for lost or doubled letters.
- Place → Typing, next to autocorrect and offensive words, not Privacy: it's looked for as a typing problem.
- Applied at the next show → as every other setting; opening settings hides the keyboard, so coming back is enough. In split screen, the open keyboard changes when it's shown again.
- Prefs → same store and version: a missing key is off, so there is no migration. An older version ignores the key.
- Privacy notice in the app → unchanged: what it says about storage stays true.
- ui: components → the existing switch row with hint. Mockup, motion → none.
- testing: levels → JVM unit tests and Robolectric; one E2E, as fields and suggestions are critical flows. The test host has no field with the flag: a launch option adds it to its text field, so the other captures don't move.
- testing: Verify scenario → `tools/e2e.sh`; on the emulator, the host's flagged field and a browser's address bar and search box, setting off and on: typing, a pick, autocorrect and its undo, deleting. The owner's three fields are confirmed on the owner's phone.
- A row for `decisions.md` goes with this change: the setting, why it's off and why nothing is learned.

## Plan
- `FieldPolicy.from(…, alwaysSuggestions)`: lifts the flag for text, email and URL kinds only, after the kind is known; `insisted` marks those fields and `learnsWords` leaves them out of learning, while `learning` keeps ruling the emoji recents.
- `LinoInputMethodService.onStartInputView`: loads the settings before the policy; the learning checks use `learnsWords`.
- `alwaysSuggestions` in `Settings`, `SettingsRepository` and `SettingsScreen`, with its texts.
- Test host: `--ez no_suggestions true`. Tests: the ones the ACs name; captures in `AlwaysSuggestionsCaptureE2ETest`.
- Risks: a private field reached by the setting (AC4, field-layouts AC5); a flagged field teaching words by any path (learning AC3). 069 also computes the policy in `onStartInput`: whichever merges second passes it the setting.

## Result
- Approved: in session, 2026-12-29
- Check before Build: 2026-12-29, by the owner · the emoji key is there in the three fields, so it's the flag, not a visible password; whether one of them is a URL field is still unread
- Spec recheck: 2026-12-30, still right against the living specs it touches with 068 and 070 in; nothing approved changes
- Verify: 2026-12-30, emulator API 36 · in a field that asks for no suggestions: off, "cancio" gets no strip; on, tapping "canción" writes "canción "; a password field has no strip either way (`SuggestionsE2ETest`, whole, and the new test 3 of 3); no crashes. The rest of `tools/e2e.sh` runs in CI (label `e2e`). Not tried in Edge, Instagram or Google: they aren't on the emulator
- Captures (AC13): 16, en and es, light and dark at 360 dp, in `.evidence/078/captures/`, ready to review:
  - `field-*-off`, `field-*-on`: the field that asks for no suggestions, without the strip and with it (in `field-en-off` the "f" key is still pressed)
  - `settings-*`: the new row off and on, with its whole hint
- Security review: 2026-12-30, the diff read by hand following the checklist of `/security-review` (the skill only sees the diff of its own folder): no findings. Every way to learn, count or add a word goes through `learnsWords`; the kind of field rules passwords out before the flag is looked at
- Review security: 2026-12-30, CONCERNS, nothing blocking · `docs/security.md` said "fields" where only text fields read the flag (fixed) · known limit, as before this change: an app that restarts the field without the flag can have the word under the cursor learned
- Review ui: 2026-12-30, PASS · the row, its order, texts, TalkBack node and captures in en and es; the design system needs no change
- Review testing: 2026-12-30, PASS · passwords no longer ruled out (suggestions/R14 AC4) → "always suggestions never reaches private fields" and the rest of `PasswordFieldTest` fail; words in flagged fields allowed to be learned (learning AC3) → "flagged fields never teach words" fails
