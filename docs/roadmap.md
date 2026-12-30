# Roadmap

| # | Change | Depends on | Size | Status |
|---|---|---|---|---|
| 069 | A field restart keeps the panel | 063, 064, 065, 067 | M | approved |
| 072 | Touches near the strip and the period | 065, 068 | M | approved |
| 073 | Dictionary attribution in the app | 008, 015 | S | approved |
| 076 | Small audit fixes | 006, 009, 064, 067, 068 | M | approved |
| 016 | Performance pass | 003–014, 015 | M | approved |

## Ideas
- f-droid: publish on F-Droid
- more-languages: layouts and dictionaries beyond es and en
- voice-input: dictation
- play-open-beta: Google Play: AAB, Play App Signing with the project key (so Play and GitHub builds update each other), data safety form, store listing, privacy URL on GitHub Pages, open beta track
- emoji-variants: skin-tone and gender variant picker (from 009)
- accessibility-pass: an explored Undo that turns into Clear before the finger lifts, scroll actions in both panels, stable node ids, no "Not selected" on rows that open something, choice dialogs that scroll in landscape, key names after a language switch (from the 2026-12 audit)
- autocorrect-learning-polish: offer "utilizó" for "utilizo" instead of applying it, a learned word without the capitals of its first use, "ñ" when ranking completions, A–Z order of learned words (from the 2026-12 audit)
- glide-emoji-polish: glided words in all-caps fields, space after punctuation, emoji names for a language enabled after they load, a second finger in the panels (from the 2026-12 audit)
- tests-docs-cleanup: performance criteria tested on unused classes, `onDraw` allocations, outdated texts, repeated ids in typing/R10, dead code (from the 2026-12 audit)
- split-ime-service: `LinoInputMethodService` in smaller parts, after 016 and 063 (from the 2026-12 audit)
- back-in-panels-leftovers: check Back in the panels with TalkBack on, on Android 13 to 15, and with an edge swipe that starts over the keyboard on a real phone (077), before the next release
- keyboard-app-language: check whether the keyboard's own texts and TalkBack labels follow the app language chosen in the system (seen in the system's language on Android 16, 063); settings/R5 only covers the settings screens
- headphones-leftovers: check with TalkBack and a real headset that password keys go neutral when it is unplugged (071), before the next release
- fragment-after-letters: autocorrect/R2 could also say a fragment starts "right after other letters", as the code already does; for the owner to add or not (from 070)
