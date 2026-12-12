# Security

## Assets
- What the user types, including passwords and private messages.
- Learned words (opt-in): reveal vocabulary, names, habits.
- Recent emoji and settings (low sensitivity).

## Attackers
- Other apps on the device trying to read keyboard data.
- Someone with a device backup or a lost phone wanting typed history.
- A compromised dependency trying to exfiltrate keystrokes.

## Trust boundaries
- The host app's input field: `EditorInfo` (input type, flags, action) is untrusted input.
- Dictionaries and layout files bundled in the APK (built from third-party word lists).
- Build-time dependencies (Gradle, Maven).

## Controls
- No `INTERNET` permission: nothing can leave the device, even a compromised dependency.
- Only normal permissions: `VIBRATE` (008, the vibration "on" setting); no runtime permissions.
- The settings screen is the only exported activity (launcher and system keyboard settings); it takes no input from intents.
- Typed text is never persisted or logged; only learned words, opt-in.
- No learning or suggestions stored in password fields or when `IME_FLAG_NO_PERSONALIZED_LEARNING` is set.
- App data excluded from system and device-transfer backups.
- Release builds minified (R8), not debuggable, no debug tooling.

## Personal data

Privacy baseline: GDPR.

| Data | Why | Who can see it | Retention |
|---|---|---|---|
| Learned words (opt-in) | Better suggestions | Only the user, on the device | Until the user deletes them (in settings) or uninstalls |
| Recent emoji (last 30) | Emoji recents row | Only the user, on the device | Rolling, last 30 |
| Settings | Preferences | Only the user, on the device | Until uninstall |

## Accepted risks
