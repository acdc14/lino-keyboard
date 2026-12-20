# Roadmap

| # | Change | Depends on | Size | Status |
|---|---|---|---|---|
| 001 | Project setup | – | M | done |
| 002 | Design system | 001 | M | done |
| 003 | Keyboard view and layouts | 002 | M | done |
| 004 | Key behaviors | 003 | M | done |
| 005 | Editing | 004 | M | done |
| 006 | Language switch | 004 | S | done |
| 007 | Field-type layouts | 005 | M | done |
| 008 | Settings app | 002, 005, 006 | M | done |
| 009 | Emoji | 004, 006, 007 | M | done |
| 010 | Dictionaries and suggestion engine | 006, 007 | M | done |
| 011 | Suggestion strip | 010, 004 | M | done |
| 012 | Autocorrect | 011, 008 | S | done |
| 013 | Word learning | 011, 008, 012 | M | done |
| 014 | Gestures | 004, 006, 008 | S | done |
| 015 | First beta (v0.1.0) | 001–014, 018–022, 024–033 | M | done |
| 016 | Performance pass | 003–014, 015 | M | approved |
| 017 | Dependency review 2026-12 | 001 | M | done |
| 018 | First-show navigation bar inset | 003 | S | done |
| 019 | Password key privacy | 007, 008 | S | done |
| 020 | Icon set | 004, 006, 008, 009 | M | done |
| 021 | Logo and launcher icon | 002 | M | done |
| 022 | Keyboard shown on the first field after a boot | 018 | M | done |
| 024 | Keyboard heights | 008 | S | done |
| 025 | Number row style | 008, 024 | S | done |
| 026 | Learning modes | 013 | M | done |
| 027 | Emoji suggestions | 009, 011, 026 | M | done |
| 028 | Suggestion strip on demand | 011, 018, 024, 025, 026 | M | done |
| 029 | Symbols, currency and comma shortcuts | 005, 007, 008, 014, 020 | M | done |
| 030 | Number pad comma | 007 | S | done |
| 031 | Symbols key size | 008, 024, 025, 029 | S | done |
| 032 | Emoji panel UX | 009, 027 | M | done |
| 033 | Key press popup width | 019, 030 | S | done |
| 034 | Emoji panel after the view is recreated | 009, 027 | S | done |
| 035 | Key and emoji sizes | 024, 025, 031, 032 | S | done |
| 036 | Small fixes | 002, 008, 014, 015 | S | done |
| 037 | Bottom row | 006, 009, 014, 029, 031, 035, 036 | M | done |
| 038 | Second beta (v0.2.0) | 015, 035–037 | S | done |
| 039 | Offensive words | 008, 010, 012, 026 | S | done |
| 040 | Back to letters | 003, 008, 029, 037 | S | done |
| 041 | Strip always visible | 011, 027, 028, 031, 035 | M | done |
| 042 | Strip emoji | 009, 012, 026, 027, 041 | S | done |
| 043 | Deleted words not relearned | 008, 013, 026 | M | done |
| 044 | Improved corrections | 012, 026, 039 | M | done |
| 045 | Third beta (v0.3.0) | 038, 039–044 | S | needs-approval |

## v0.1.0 (first beta)
001–015, 017–022, 024–034

## v0.2.0 (second beta)
035–038

## v0.3.0 (third beta)
039–045

## v1.0 (release)
001–016, 018, 019, 020, 021, 022

## Ideas
- password-alternatives: long-press alternatives in password fields read their character in TalkBack (019 security review; out of 019 scope)
- glide-typing: swipe across letters to type words
- clipboard-history: recent copied items in the keyboard. Constraint for its spec: never keep items copied while a password field is focused or marked sensitive (`ClipDescription.EXTRA_IS_SENSITIVE`); items expire and stay out of backups.
- f-droid: publish on F-Droid
- more-languages: layouts and dictionaries beyond es and en
- voice-input: dictation
- one-handed-mode: narrower keyboard docked to one side
- play-open-beta: Google Play: AAB, Play App Signing with the project key (so Play and GitHub builds update each other), data safety form, store listing, privacy URL on GitHub Pages, open beta track
- emoji-variants: skin-tone and gender variant picker (from 009)
- theme-preview-field: test input in the theme and keyboard settings to try changes before applying them
