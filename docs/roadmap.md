# Roadmap

| # | Change | Depends on | Size | Status |
|---|---|---|---|---|
| 056 | Fifth beta (v0.5.0) | 053–055, release/R2–R5, R8, R9, R11 | S | needs-approval |
| 016 | Performance pass | 003–014, 015 | M | approved |

## Ideas
- glide-typing: swipe across letters to type words
- clipboard-history: recent copied items in the keyboard. Constraint for its spec: never keep items copied while a password field is focused or marked sensitive (`ClipDescription.EXTRA_IS_SENSITIVE`); items expire and stay out of backups.
- f-droid: publish on F-Droid
- more-languages: layouts and dictionaries beyond es and en
- voice-input: dictation
- one-handed-mode: narrower keyboard docked to one side
- play-open-beta: Google Play: AAB, Play App Signing with the project key (so Play and GitHub builds update each other), data safety form, store listing, privacy URL on GitHub Pages, open beta track
- emoji-variants: skin-tone and gender variant picker (from 009)
- settings-bars-display-size: Bug (settings/R10): after a display size change (`wm size`), the settings screens keep light system bars in the dark theme, the main page too; rotation is fine. Found in 054's Verify.
