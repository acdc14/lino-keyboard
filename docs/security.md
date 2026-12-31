# Security

## Assets
- What the user types, including passwords and private messages.
- Learned words (opt-in): reveal vocabulary, names, habits.
- Deleted words (043): learned words the user deleted, kept so typing doesn't teach them again.
- Copied texts (clipboard history, opt-in): anything the user copies in any app, sometimes passwords.
- Recent emoji and settings (low sensitivity).
- The release signing key (015): whoever has it can sign an APK that updates Lino; if it is lost, users can't update.

## Attackers
- Other apps on the device trying to read keyboard data.
- Someone with a device backup or a lost phone wanting typed history.
- A compromised dependency trying to exfiltrate keystrokes, or to take the signing key during a release build.
- Someone handing out a modified APK under Lino's name.

## Trust boundaries
- The host app's input field: `EditorInfo` (input type, flags, action) is untrusted input.
- The system clipboard: a clip from any app is untrusted input.
- Dictionaries and layout files bundled in the APK (built from third-party word lists).
- Build-time dependencies (Gradle, Maven).
- The public repo: issues and pull requests from anyone; only the owner merges and publishes.

## Controls
- No `INTERNET` permission: nothing can leave the device, even a compromised dependency.
- Only normal permissions: `VIBRATE` (008, the vibration "on" setting) and androidx's own, private to the app, for its receivers; no runtime permissions.
- Exported, exactly: the settings screen (launcher and system keyboard settings; it takes no input from intents), the keyboard service (only the system can bind it) and the profile installer's receiver from androidx (needs `DUMP`). These and the permissions are a list, `tools/release/allowed-manifest.txt`, compared in the check and with each release APK (074).
- Style screen test field (054): the unsaved style is kept in memory only and applied only to a field carrying the screen's marker whose owner is Lino's own uid, as the system reports it (`currentInputBinding.uid`), while the screen is in front; the field turns off learning, recents and extract UI, its text isn't saved with the activity's state, and the settings shortcut does nothing there.
- Typed text is never persisted or logged; only learned words, opt-in, and the learned words the user deleted.
- A glide's stroke is typed text (061): in memory until its word is looked for, then erased; never logged, stored or used to adjust the recognizer. Glide is off in password, email and URL fields.
- No learning or suggestions stored in password fields or when `IME_FLAG_NO_PERSONALIZED_LEARNING` is set; no learning in email or URL fields, nor in fields without an input type (`TYPE_NULL`, as in terminals: no suggestions there either, 070); words with digits are never learned, nor fragments after a digit or a symbol, nor letters written right after others, nor the halves of a hyphenated word (013, 070). After the word only a hyphen counts: letters right before a digit or another symbol can be learned. Text fields with `TYPE_TEXT_FLAG_NO_SUGGESTIONS` never teach words, and get suggestions only with the setting "Always show suggestions", off by default (078). Adding a word by hand from the strip follows the same field policy and word rules (026).
- Learning is Off by default; the prefs migration maps only an explicit `learn_words` "true" to Automatic, so nobody is opted in by an update (026).
- Deleted words are stored as plain text, the word and its language only (no count or date): a hash of a single word is easy to guess, so it would protect nothing (043).
- Clipboard history (059) is off by default and kept in the process's memory only: 20 texts, 1 hour each on a clock the date doesn't change, erased at once when turned off. Expired texts leave memory within a minute of the process running.
- A clip's description is checked before its content is read, and again on what was read. Skipped: marked sensitive (`android.content.extra.IS_SENSITIVE`, on every Android version), copied while a password or `IME_FLAG_NO_PERSONALIZED_LEARNING` field had the focus (by the time of the copy, keyboard open or hidden), device locked, or a time that can't be told.
- Only the first item's own text, up to 10,000 characters; never `coerceToText`, links or intents.
- The clipboard panel isn't offered in password fields or on a locked device, and no copied text is announced by itself.
- Words inserted from the panel are neither learned nor autocorrected while the field stays open: they are told apart by hash, in memory. Limit: an inserted word the user goes back to and edits after typing another, or one found in the field when it is opened again, counts as typed, so with learning on Automatic it can be learned.
- App data excluded from system and device-transfer backups.
- Release builds minified (R8), not debuggable, no debug tooling.
- Signing: keystore and passwords outside the repo, the keystore with an offline backup; `.env` only has the path of the signing file; Gradle runs in a container without the key or its passwords, and a second one only signs and checks, after making sure the build left the repo unchanged (`tools/release.sh`). Limit: Gradle can write to the repo folder, `.git` included, so a build dependency attacking this script on purpose could hide the change; dependencies are locked and verified by checksum, except against code that already ran in a build and changed Gradle's settings in the cache volume. Each release publishes the SHA-256 of the APK and of the certificate; `tools/release.sh` stops if the certificate isn't the one pinned in `tools/release/certificate.sha256` (074).

## Personal data

Privacy baseline: GDPR.

| Data | Why | Who can see it | Retention |
|---|---|---|---|
| Learned words (opt-in): word, language, use count, last use | Better suggestions | Entered by typing (Automatic) or by hand from the strip (Manual and Automatic); only the user, on the device (Room database, no backup); export only to a file the user picks | Until the user deletes them (in settings) or uninstalls; words used once are deleted after 30 days without use (daily, off the main thread, no words logged); turning learning off keeps them until deleted |
| Deleted words: word, language | So a deleted word isn't learned again | Entered by deleting a learned word; only the user, on the device (same Room database, no backup); never exported or suggested | Until the user adds the word by hand, deletes all learned words, clears the app's data or uninstalls |
| Recent emoji (last 30) | Emoji panel recents tab (009); not recorded in password, email or web address fields, in fields without a type (terminals) or in incognito; emoji searches are never stored | Only the user, on the device (prefs store, no backup) | Rolling, last 30; clearable in the panel; cleared ones stay in memory for Undo until the panel closes |
| Copied texts (opt-in) | Insert an earlier copy (059) | Only the user, in the memory of the app's process; never stored, logged, exported or backed up | 1 hour from the copy, last 20; deletable in the panel; deleted ones stay in memory for Undo until the next change, their hour or the panel closing; erased when turned off or the process ends |
| Settings | Preferences | Only the user, on the device | Until uninstall |

## Accepted risks

- Recent emoji have no export: at most 30 emoji, the newest 3 rows visible in the panel, all cleared there by holding Clear (009; spec approved by the owner, 2026-12-10; reworded in 063, approved 2026-12-27).
- Digits in password fields: with the number row off, the long-press popup of the top row shows the held key's digit, as it already showed accents; the corner hints show them too. Shoulder surfing can see which key is held (047; owner, 2026-12-20).
- Password keys are spoken while a private audio output (headset, headphones, hearing aid) is connected: their labels then reach every accessibility service, not only TalkBack. A connected output counts even if audio is routed elsewhere, and Bluetooth A2DP also covers speakers and car audio (as in AOSP) (019; owner decision, 2026-12-10).
- Clipboard history can keep a secret for up to an hour when the app it was copied from doesn't mark it as sensitive: Lino can't tell it apart. It is off by default, and the setting's hint and the privacy notice say it. The texts can also be read from memory on a rooted phone while they last (059; owner, 2026-12-24).
