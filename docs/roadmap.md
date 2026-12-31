# Roadmap

| # | Change | Depends on | Size | Status |
|---|---|---|---|---|
| 016 | Performance pass | 003–014, 015 | M | approved |

## Ideas
- f-droid: publish on F-Droid
- more-languages: layouts and dictionaries beyond es and en
- voice-input: dictation
- play-open-beta: Google Play: AAB, Play App Signing with the project key (so Play and GitHub builds update each other), data safety form, store listing, privacy URL on GitHub Pages, open beta track
- emoji-variants: skin-tone and gender variant picker (from 009)
- accessibility-pass: an explored Undo that turns into Clear before the finger lifts, scroll actions in both panels, no "Not selected" on rows that open something, choice dialogs that scroll in landscape, key names after a language switch (from the 2026-12 audit)
- autocorrect-learning-polish: offer "utilizó" for "utilizo" instead of applying it, a learned word without the capitals of its first use, "ñ" when ranking completions, A–Z order of learned words (from the 2026-12 audit)
- glide-emoji-polish: glided words in all-caps fields, space after punctuation, emoji names for a language enabled after they load, a second finger in the panels (from the 2026-12 audit)
- tests-docs-cleanup: `SettingsAccessibilityTest` "settingsPassAccessibilityChecks" failed once in CI on the sound dialog's contrast (2.17), probably read while the dialog was still fading in (079), `SuggestionsE2ETest` "stripKeepsTheKeyboardHeight" measures the test host, which no longer shrinks with the keyboard, so it can't fail (079), performance criteria tested on unused classes, `onDraw` allocations, outdated texts, repeated ids in typing/R10, dead code (from the 2026-12 audit)
- split-ime-service: `LinoInputMethodService` in smaller parts, after 016 and 063 (from the 2026-12 audit)
- back-in-panels-leftovers: check Back in the panels with TalkBack on, on Android 13 to 15, and with an edge swipe that starts over the keyboard on a real phone (077); and TalkBack over the emoji panel while the emoji load and after a scroll (080), and over its tabs in the strip's place (079); before the next release
- keyboard-app-language: check whether the keyboard's own texts and TalkBack labels follow the app language chosen in the system (seen in the system's language on Android 16, 063); settings/R5 only covers the settings screens
- headphones-leftovers: check with TalkBack and a real headset that password keys go neutral when it is unplugged (071), before the next release
- keyboard-not-shown: once in 300 rounds on the emulator, the keyboard did not come up in a field after being disabled and enabled as the system does it; no crash; find out whether it is Lino or the emulator (from 080)
- closed-keyboard-memory: a keyboard closed by switching to another keeps its dictionary until Android lets go of it (8 MB grow to 23 after 7 quick switches, then back to 8; dozens in a few minutes ran out of memory on the emulator): free it when the service ends (from 080)
