# Lino Keyboard

## Goal
A lightweight Android keyboard with only what's essential today, for people who type in Spanish and English and are tired of bloated stock keyboards. Zero telemetry.

## Scope
- In v1:
  - Layouts per language: es, en (adding a language is data, not code).
  - Explicit language switch (the comma's menu, or swipe on space) that changes layout and dictionary.
  - Long-press for accents, symbols and, without the number row, the top row's digits (accents or digits first, a setting; corner hints show what holding types); symbols/number layer; auto-capitalization; double space → period.
  - Layouts per field type: text, number, phone, email, URL, password.
  - Enter key follows the field's action (send, search, next…).
  - System (Unicode) emoji with search and recents; no text emoticons.
  - Suggestions; autocorrect opt-in (off by default).
  - Word learning: local only, off by default, viewable and deletable, never in password or incognito fields.
  - Themes: light, dark, system (default) plus color palettes; dynamic color on Android 12+.
  - Utility gestures, one toggle each: swipe on space moves the cursor (on by default; when off, the swipe switches language), swipe left from delete removes words, and web and email addresses by parts (off by default).
  - Glide typing, on by default: a word is written by sliding a finger across its letters. It ships in the betas; v1.0 doesn't wait for it.
  - One-handed mode, off by default: the keyboard docks to the left or right edge in portrait, toggled from the comma's menu.
  - Clipboard history, off by default: the texts copied in the last hour, in memory only, from the comma's menu.
  - Haptic and sound feedback following system settings.
  - Basic TalkBack support: labeled keys and emoji, announced on touch.
  - No `INTERNET` permission.
- Out of scope for v1: voice input, GIFs/stickers, translation/AI, floating or split keyboard, image themes, languages other than es/en, any cloud or accounts.
- v1.0 release criteria:
  - Every v1 feature works as the system IME on the reference device.
  - The APK requests no `INTERNET` permission.
  - Check, E2E and basic TalkBack pass.
  - 2 weeks of the owner's daily use without crashes.

## Platforms
Android phones only, minSdk 29 (Android 10) · design width 360 px · fully offline · UI languages en, es (device language; fallback en) · scale: n/a, dictionaries at reference size · develop: anywhere; Verify local only (needs the KVM emulator; performance on the owner's phone, captures may use a local Windows emulator, `decisions.md`).

## Data and security
No auth · single user, not multi-tenant · data only on the device, excluded from system backups · typed text is never stored or sent · personal data: learned words (opt-in), the learned words you delete, recent emoji and copied texts (opt-in, in memory only) · GDPR (details in `security.md`).

## Stack
Kotlin, custom Canvas keyboard view, Jetpack Compose Material 3 for settings, a small JSON preferences store of our own, Room, Gradle (version catalog + dependency locking), JDK + Android SDK + emulator pinned in Docker, Android Lint + ktlint, JUnit + Robolectric, UiAutomator. Exact versions pinned in 001. (Options and why in `decisions.md`.)

## Distribution
Signed APK in GitHub Releases, public repo. Betas `v0.N.M` (`v0.N.0` adds features, `v0.N.M` only fixes) until the v1.0 release criteria are met. Google Play later (idea `play-open-beta`). No server.

## Quality
- Critical flows (E2E on the emulator): type and switch language; layouts per field type (number layout; password: no suggestions, no learning); emoji search, insert and recents; settings and themes persist after restarting the keyboard.
- Performance: key feedback in the same frame (60 fps, no dropped frames while typing fast); keyboard shown < 150 ms with the host app loaded; emoji panel open < 150 ms and smooth scroll; IME cold start < 2 s; dictionary lookup p95 < 10 ms; APK < 10 MB. Measured once before v1.0 (016) on the owner's physical phone with a release-like (R8) build; the emulator is for functional tests and E2E only.
- Accessibility: common (exception, `decisions.md`). Keys: width ≥ 32 dp, height ≥ 48 dp, press popup (exception).

## Ops and license
- Environments: local (debug build on the emulator) + production (signed APK in GitHub Releases, published by `tools/release.sh`). No staging.
- Monitoring: no in-app reporting (zero telemetry, no `INTERNET`). GitHub Issues and local logs without personal data; each release attaches its R8 mapping to read stack traces.
- License: Apache-2.0 (`LICENSE`, `NOTICE`), repo public from v0.1.0.

## Open
- None.
