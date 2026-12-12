# 019 Password key privacy · typing · S

Goal: In password fields, no key press popup (whatever the popup setting) and TalkBack speaks a neutral word instead of character keys; function keys keep their names.
Depends on: typing/R8, typing/R10, field-layouts/R1, field-layouts/R5, settings/R4
Out of scope: the pressed-state highlight and long-press menus (editing/R2) in password fields; what the host app's field speaks for its own text; the field policy itself (007); a Lino setting to speak password keys.
Verify: local (needs: KVM emulator)

Spec gap found in the review of 004 (security CONCERNS): 004 met its spec, but no change defined what TalkBack says in password fields, and 007's "the popup setting doesn't override it" is only an untested assumption. Owner decision 2026-12-10.

## Requirements
MODIFIED typing/R8 Key press popup: on character keys, an enlarged label above the key while pressed (not on space or function keys); top-row popups are fully visible above the keyboard without taking touches from the app. Never shown in fields whose policy turns the popup off (field-layouts/R5, passwords); the popup setting (settings/R4) can't turn it back on.
- AC1 Press "q" → popup with "q" shown above it, hidden on lift · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popup shows while pressed"
- AC2 Top-row popup on the emulator → fully visible, app below still receives taps outside the keyboard · manual: capture in `.evidence/004/`
- AC3 Popup setting on, field of each password variation (text, visible, web, number), press a character key → no popup drawn · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "no popup in password fields even with setting on"
- AC4 Password field, then a plain text field (popup setting on) → pressing "a" shows the popup again · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PopupTest.kt "popup returns after leaving password field"

MODIFIED typing/R10 TalkBack basics: each key is an accessibility node with a localized label (letters as the letter, function keys by name, Enter by its action); with touch exploration on, a key types on lift; shift state changes are announced. In password fields (policy kind password or numeric password, field-layouts/R1), character keys (letters, digits, symbols) are labeled and announced with one neutral localized word ("Dot" / "Punto"); function keys (shift, delete, Enter, space, layer, language and emoji keys) keep their names; they are spoken as in a text field while a private audio output (wired, USB or Bluetooth headset or headphones, hearing aid) is connected; `Settings.Secure` "speak_password" is ignored (deprecated in API 26 and forced to 1); while obscured, entering a password field announces once a localized hint to connect headphones to hear the keys.
- AC1 Every key in es and en → non-empty localized label · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "every key has a label"
- AC2 Accessibility click on the "a" node → "a" committed · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "accessibility click types key"
- AC3 Caps lock on → announcement with the localized "caps lock on" text · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "shift state is announced"
- AC4 Shift on, caps lock, popup and each Enter action at 360 dp, light and dark · manual: captures in `.evidence/004/`
- AC5 Password field (each variation), en and es → every character key's node text and content description is the neutral word and contains no key character; shift, delete, Enter, space keep their localized names · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "password field obscures character keys"
- AC6 Password field, accessibility click on the "a" node → "a" committed; no accessibility event sent by the keyboard contains "a" · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "obscured key still types"
- AC7 Password field, then a plain text field → letter keys labeled as the letter again, no stale labels · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "labels restored after leaving password field"
- AC8 Neutral word and headphones hint keys exist in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC9 Password field with a fake headset audio output → character keys labeled as in a text field; speaker only → neutral word, also with "speak_password" 1 · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "password keys spoken with headset"
- AC10 Password field without headset → one announcement with the localized headphones hint on entering the field, none on each key; with a headset → no hint · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "headphones hint announced once"

## Security
- Shoulder surfing: no popup with the typed character in password fields; the 008 popup setting can't re-enable it (R8 AC3).
- Eavesdropping and other accessibility services: in password fields, key nodes and keyboard announcements carry no character, so neither the speaker nor any other installed accessibility service learns which keys were touched (R10 AC5, AC6).
- `EditorInfo` stays untrusted: password detection comes only from the allowlisted field policy (field-layouts/R1); unknown types → text (no obscuring, same as today).
- If keys are spoken anyway (override, pending clarification), the labels reach every accessibility service, not only TalkBack: record it in `docs/security.md` Accepted risks, approved by the owner.
- No new permission: audio outputs via `AudioManager.getDevices` and the secure setting are readable without one; no `INTERNET` (manifest test).

## Lenses
security ✓ password privacy in popup and accessibility output · ui ✓ accessibility labels, copy · data ✗ · performance ✗ labels chosen on show, not on touch · ops ✗ · testing ✓

## Assumptions
- Classification: spec gap (`process.md`, Escaped defects), not a bug: 004 met its ACs; 007 already turns the popup off in password fields, this change adds the setting precedence and the TalkBack rule.
- New change instead of editing 007: an edit would drop 007's approval; 019 builds after 007 and 008.
- security, input: password kinds come from field-layouts/R1 (text, visible, web, number password variations), not a second parser.
- ui, copy: one new translation key for the neutral word, en "Dot", es "Punto" (AOSP LatinIME's wording).
- ui, accessibility: the shift state announcement (R10 AC3) stays unchanged in password fields; it reveals no character.
- testing: audio outputs and the secure setting read through injected fakes in unit tests.
- Owner (2026-12-10): password keys are spoken as in a text field when a headset (wired, USB or Bluetooth) is connected; otherwise the neutral word (AOSP-style). Owner (2026-12-12, option A): "speak_password" is ignored, since Android 8+ forces it to 1 and the rule would never obscure.
- Owner (2026-12-10): while keys are obscured, announce a localized headphones hint once per password field.

## Plan
1. Accessibility helper: label source takes the field policy and an "obscure" flag computed on show (policy + override inputs).
2. Popup: honor the policy flag over the setting.
3. Strings en/es; fakes for audio outputs and secure setting.
- Tests: R8 AC3–AC4 in `PopupTest`, R10 AC5–AC9 in `KeyboardAccessibilityTest`.
- Risks: TalkBack may also speak the host field's echo; that is the host's behavior, out of scope.

## Result
- Build: `.setout/run-check.sh` OK (30d7b32).
- Verify (emulator, API 36, default settings so "speak_password" = 1): password field shows 26+ "Dot" nodes, Delete keeps its name, an obscured key types one character, a text field restores the letters; captures in `.evidence/019/`.
- Needs owner (answered 2026-12-12: A): Android 8+ forces `Settings.Secure` "speak_password" to 1 (deprecated in API 26; apps are told to ignore it), so with the approved rule password keys are never obscured on any supported device (minSdk 29; the reference emulator reads 1). · Options: (A, recommended) ignore "speak_password", obscure unless a private audio output is connected; (B) keep the rule as written (no obscuring in practice); (C) always obscure, ignoring headsets too. · Tried: built per spec (popup precedence, neutral word, headset and setting overrides, headphones hint; unit tests pass); on the emulator with the default setting no key is obscured, with "speak_password" set to 0 the password field shows 26+ "Dot" nodes, an obscured key still types, and labels return in a text field.
- Review: ui PASS — strings en/es, function keys keep names, hint once; captures intact.
- Review: security CONCERNS — (1) long-press alternatives still expose their character (out of scope; idea `password-alternatives` in the roadmap); (2) A2DP and connected-not-routed outputs unmask keys (as AOSP; added to the accepted risk); (3) `/security-review` run.
- Security review: `/security-review` no findings with confidence ≥ 8 (alternatives and A2DP are out of scope or accepted risk).
- Review: testing PASS — AC5/AC6 break caught by KeyboardAccessibilityTest; R8 AC3 break caught by PopupTest; tree restored clean.
