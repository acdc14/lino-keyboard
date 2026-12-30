# Roadmap

| # | Change | Depends on | Size | Status |
|---|---|---|---|---|
| 063 | Guarded clear in the emoji and clipboard panels | – | M | approved |
| 068 | Suggestions for a tapped word | 064, 067 | M | approved |
| 069 | A field restart keeps the panel | 063, 064, 065, 067 | M | approved |
| 070 | Typing privacy | 064, 067, 068 | M | approved |
| 072 | Touches near the strip and the period | 065, 068 | M | approved |
| 073 | Dictionary attribution in the app | 008, 015 | S | approved |
| 075 | Gradle dependency checksums | 001, 017 | S | approved |
| 016 | Performance pass | 003–014, 015 | M | approved |

## Ideas
- f-droid: publish on F-Droid
- more-languages: layouts and dictionaries beyond es and en
- voice-input: dictation
- play-open-beta: Google Play: AAB, Play App Signing with the project key (so Play and GitHub builds update each other), data safety form, store listing, privacy URL on GitHub Pages, open beta track
- emoji-variants: skin-tone and gender variant picker (from 009)
- accessibility-pass: scroll actions in both panels, stable node ids, no "Not selected" on rows that open something, choice dialogs that scroll in landscape, key names after a language switch (from the 2026-12 audit)
- autocorrect-learning-polish: offer "utilizó" for "utilizo" instead of applying it, a learned word without the capitals of its first use, "ñ" when ranking completions, A–Z order of learned words (from the 2026-12 audit)
- glide-emoji-polish: glided words in all-caps fields, space after punctuation, emoji names for a language enabled after they load, a second finger in the panels (from the 2026-12 audit)
- tests-docs-cleanup: performance criteria tested on unused classes, `onDraw` allocations, outdated texts, repeated ids in typing/R10, dead code (from the 2026-12 audit)
- split-ime-service: `LinoInputMethodService` in smaller parts, after 016 and 063 (from the 2026-12 audit)
- back-in-panels-leftovers: check Back in the panels with TalkBack on, on Android 13 to 15, and with an edge swipe that starts over the keyboard on a real phone (077), before the next release
- headphones-leftovers: check with TalkBack and a real headset that password keys go neutral when it is unplugged (071), before the next release
