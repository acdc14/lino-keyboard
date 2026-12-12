# 011 Suggestion strip · suggestions · M

Goal: Show completions for the word being typed in a strip above the keys, hidden in private fields.
Depends on: suggestions/R3, suggestions/R4, suggestions/R6, field-layouts/R1, typing/R10, theme/R6
Out of scope: autocorrect (012), learned words (013), next-word prediction, frame measurement while typing with the strip (016, perf/R4).
Verify: local (needs: KVM emulator)
Amended: 2026-12-10 by 016 (performance numbers measured once on the owner's phone in 016; only automatable design constraints stay here). Needs `spec-approved` again.

## Requirements
ADDED suggestions/R5 Strip: a row above the keys with three slots: left = the current word as typed, center = best candidate, right = second (a candidate equal to the typed word is shown once). Tap replaces the current word with the candidate plus a space. Hidden where the field policy turns suggestions off (keyboard is shorter by the strip height). Long words ellipsize. Each slot has a TalkBack label ("Suggestion: canción").
- AC1 Type "cancio", tap center → "canción " · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "tap commits candidate"
- AC2 "hola" typed and "hola" is the best candidate → shown once · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "typed word not duplicated"
- AC3 Password and no-suggestions fields → no strip · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "hidden when policy disables suggestions"
- AC4 Slot labels → localized "Suggestion: <word>" · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "suggestions are labeled"
- AC5 E2E: type "cancio" in the text field, tap center; then password field → field "canción ", and no strip in the password field · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SuggestionsE2ETest.kt "suggestionsAndPasswordField"
- AC6 Captures: 360 dp, light and dark, es and en, long word · manual: `.evidence/011/`

ADDED suggestions/R7 Current-word tracking: the word before the cursor is tracked as composing text; recomputed when the cursor moves or the field changes outside the keyboard; composing finished when the field loses focus. Kept in memory only.
- AC1 Move the cursor into another word → strip shows that word's candidates · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/CurrentWordTest.kt "follows cursor"
- AC2 Host app replaces the text → tracking resets, no stale composing region · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/CurrentWordTest.kt "external change resets"

## Security
- The current word stays in memory only; never logged or stored (typing/R13's log check covers it).
- Strip never shown in password or no-suggestions fields.

## Mockup
```
 ┌──────────┬────────────┬──────────┐
 │ cancio   │ canción    │ canciones│
 └──────────┴────────────┴──────────┘
  q  w  e  r  t  y  u  i  o  p
```

## Lenses
security ✓ typed text in memory, private fields · ui ✓ strip · data ✗ · performance ✓ typing path (relies on suggestions/R6; numbers in 016) · ops ✗ · testing ✓

## Assumptions
- Slot layout: typed word left, best center, second right.
- The strip is hidden (not blank) in fields without suggestions.
- ui: motion → strip content changes without animation (typing feedback).

## Plan
1. Composing tracking in the service (`onUpdateSelection`).
2. Strip view, slot logic, accessibility.
3. E2E, captures.

## Result
- Build: `.setout/run-check.sh` OK. Current word = the letters ending at the cursor (apostrophe inside a word, not at its start); a cursor inside a word gives no word. Composing only on the letters page of fields that allow suggestions; an update with the cursor at the end of the composing region is our own typing, anything else finishes the word and takes the one ending at the new cursor. Strip under the keyboard view in z-order: popups draw over it, and a touch that starts above the keys falls through to it.
- Verify (reference emulator, API 36, 360 dp): `tools/e2e.sh` E2E OK (12 tests, `SuggestionsE2ETest` included; first show after boot in es and en). The first-show check and `popupStripLetsTapsThrough` now count the 48 dp strip above the keys. 12 captures in `.evidence/011/`: es and en, light and dark, short and long word (ellipsis), emoji panel (blank strip) and password field (no strip). They caught a bug, fixed with a regression test: opening the emoji panel re-derived the finished word.
- Flaky, out of scope: `SettingsE2ETest.settingsAndThemePersistAfterRestart` failed once ("Palette" not shown after the theme dialog) and passed on the next runs; unrelated to the keyboard.
- Review ui: CONCERNS — captures, labels, 48 dp target, tokens and no animation pass. Addressed: design-system.md now records the strip (blank above the emoji panel, dividers, highlighted state from 012).
- Review security: PASS — word in memory only, never logged (PrivacyTest covers the composing path), no strip or composing in password and no-suggestion fields, word reset between fields.
- Review performance: CONCERNS — nothing blocks the key path; lookups off the main thread with stale ones skipped. Addressed: no RectF allocation per draw. Open for 016: linear scan of short prefixes at dictionary scale; two IPC reads on external cursor moves (not on our own typing).
- Review testing: PASS — both breaks caught: typed word duplicated (R5 AC2, "typed word not duplicated") and external change kept as ours (R7 AC2, "external change resets"); files restored.
- Security review (`/security-review`): no findings.
- Manual check: owner confirms the captures in `.evidence/011/` (`visual-review`).
