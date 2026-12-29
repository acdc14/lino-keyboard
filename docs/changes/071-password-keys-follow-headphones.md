# 071 Password keys follow the headphones · typing · S

Goal: In a password field, unplugging the headphones stops the keys' names from being spoken through the speaker at once, and plugging them in lets them be heard without entering the field again.
Depends on: typing/R10 (019, 037), field-layouts/R1 (007)
Out of scope: which outputs count as private; the accepted risks about them in `security.md`; a name already being spoken when the output changes; version bump and release.
Verify: any

Escaped defect, found in an audit of `main`. Type: bug (019). typing/R10 says that the names are spoken "while a private audio output … is connected". Read in the code, not reproduced: `obscured()` asks for the outputs only in `applyLook`, when a field starts, so the labels keep the state of that moment.
- Headphones unplugged in the field → the real key names go on, now through the speaker.
- Headphones plugged in there → the keys go on saying "Dot" until the field is entered again.

## Requirements

MODIFIED typing/R10 TalkBack basics: adds "While the password field is open the labels follow the outputs: with the last private one gone, every label, node and event is neutral from then on, open long-press popup included; with one connected, the names come back. The hint is announced at most once per password field: on entering it obscured or, if it was entered with headphones, when they are disconnected." Rest unchanged.
- AC1 to AC10 unchanged.
- AC11 Password field entered with headphones: they disconnect → every character key's node and the next events say the neutral word, function keys keep their names; they connect again → the names are back; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "password labels follow the headphones"
- AC12 Popup of "e" open and a finger exploring when they disconnect → the popup's nodes and the next event are neutral; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "an open popup is obscured too"
- AC13 Entered without headphones → hint once; connect and disconnect twice → no more hints. Entered with them → no hint; the first disconnection → hint once · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "headphones hint is said once"
- AC14 Text field, or keyboard hidden, or the service destroyed: the outputs change → labels as they were, nothing announced, nothing left listening · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "outputs matter only in password fields"

## Security
- Closes a way for a password to be heard by people nearby. In doubt (the outputs can't be read) → neutral.
- No new permission, and nothing about the outputs is stored or logged.

## Lenses
security ✓ password privacy · ui ✓ TalkBack only, nothing to see · data ✗ · performance ✗ it listens only while a password field is open · ops ✗ · testing ✓

## Assumptions
- The hint when headphones are unplugged → announced then if the field hasn't had it; it keeps the owner's rule of once per password field (019).
- Android tells of the disconnection with a short delay → a key touched in that moment can still be named; accepted. The build may also ask for the outputs when each label is read, if it is cheap.
- typing/R10 has two AC9 and two AC10 in the living spec; new ones start at AC11. Renumbering them is in the roadmap's Ideas.
- ui: copy → the existing neutral word and hint.
- testing: levels → Robolectric with the injected output state; a real headset can't be plugged into the emulator. Failure case → AC14.
- testing: Verify scenario → the E2E suite (password fields are a critical flow), with `tools/e2e.sh` or the label `e2e`. Optional: the owner's phone with TalkBack and a headset.

## Plan

## Result
- Approved: in session, 2026-12-28
