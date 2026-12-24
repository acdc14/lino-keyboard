# 056 Fifth beta (v0.5.0) · release · S

Goal: Publish `v0.5.0` with what is merged since v0.4.0 (053–055), as an update that installs over v0.4.0 and keeps the user's data.
Depends on: release/R2–R5, R8, R9, R11 (015, 038, 045, 052); changes 053–055 (merged)
Out of scope: any product code (a defect found here gets its own change, like the known `settings-bars-display-size` idea); `tools/release.sh`; `docs/release.md` (followed as it is); new requirements for the keyboard; 016 and v1.0.0; Google Play and F-Droid; privacy notice and `SECURITY.md` (checked, nothing stale: 053–055 store no new kind of data, only two settings, and `PRIVACY.md` already lists "Settings"; 054's test field control is already in `docs/security.md`).
Verify: local (needs: KVM emulator, the owner's release key, the owner's phone)

Owner constraints (earlier sessions): release notes on GitHub in English only; the owner tries the signed APK on their phone over v0.4.0, and it's published only with their explicit OK after that; the CI E2E runs on this PR (label `e2e`, added last).

## Requirements
Version: new features, so `v0.5.0`, `versionCode` 500 (release/R4, unchanged).

MODIFIED release/R11 Update in place: text unchanged; its per-release ACs, for this one:
- AC1 Emulator (API 36): the published v0.4.0 APK, with theme Dark, palette Graphite, height High, side margins Small, learning Automatic, learned words in es and en, one learned word deleted and one emoji used; then `adb install -r` of the signed v0.5.0 → installs; `dumpsys package` shows 0.5.0 and 500; those settings and the recent emoji are still there, and the style screen shows them ("Keyboard style" reads "Graphite · Dark"); the database stays at version 2 with the same words, languages, counts and dates, and the same deleted word; the preferences file stays at version 2; the new settings have their defaults ("Key hints" on, "Linen texture" on); Lino is still the selected keyboard and types; the deleted word typed again five times → not relearned · manual: commands and output in Result, captures in `.evidence/056/update/`
- AC2 unchanged (both APKs: v0.4.0 and v0.5.0).
- AC3 Owner's phone, signed v0.5.0 opened over the installed v0.4.0, before the merge → updates, keeps settings and learned words, works in daily apps · manual: the owner's word in Result

MODIFIED release/R5 Distribution: text unchanged; its per-release ACs, for this one:
- AC1–AC4 unchanged.
- AC5 `docs/release-notes/v0.5.0.md` → covers every point under Notes content, in English, in the format of v0.4.0's · manual: path in Result
- AC6 README images retaken (same content, width and framing as v0.4.0's: es light with "pizza" suggestions, en dark with the same, emoji panel en light without the strip; palette Lino, linen texture on, key hints on, side margins None) → the comma's "…" hint shows bold and larger (053), strip 720 × 528 px, emoji panel 720 × 448 px; README feature text matches the app (nine palettes, the linen texture, trying the style before saving it) · manual: paths in Result

Repeated for this release, text unchanged: release/R2 AC1 and AC3, R3 AC2, R5 AC3 and AC4, R8 AC2, R9 AC1 (its "change a setting" now goes through the style screen: change one, Save, and leave; and the keyboard drawing is read as one label when Lino isn't the active keyboard).

### Notes content
What may surprise:
- The settings for how the keyboard looks moved to one screen: "Keyboard style", in Appearance. Theme, Palette, Keyboard height, Side margins, Number row, First on long-press and Key press popup are there now, no longer on the main page or in Typing.
- Changes on that screen are tried, not saved: tap the field at the bottom to type with them, then Save or Discard. Leaving with unsaved changes asks. Other apps keep the saved style meanwhile.
- The "…", ";", "+", "¡" and "¿" hints in the key corners are larger and bold, easier to see.

Also new:
- Four more palettes: Plum, Moss, Cobalt and Ink. Ink is black and white, with a pure black background in dark and no texture there.
- Setting "Linen texture", on the style screen: off removes the weave behind the keys and keeps the colors.
- Setting "Key hints", on the style screen: off hides the corner hints; holding keys works the same.
- When Lino isn't the active keyboard, the style screen shows a drawing of it with your changes.

Fixed:
- If the emoji can't load, the keyboard keeps working, the recent emoji are kept, and they load again the next time the panel opens.
- The "Delete all" dialog in Learned words says what it deletes: the learned words, the list of deleted words, or both.

Update and links:
- Open the APK over v0.4.0 (or an earlier one): settings, learned words, deleted words and recent emoji stay; the two new settings start on, so the keyboard looks as before. Going back means uninstalling, which deletes them. Only debug builds must be uninstalled first.
- Checksums, Issues, privacy (unchanged) and security links as in v0.4.0.

## Lenses
security ✗ no code; same signing flow and key, its values never read or printed · ui ✓ README images and text, the TalkBack pass; no app UI changes · data ✓ update in place keeps the database and preferences, R11 AC1; no migration · performance ✗ the APK budget is in `tools/release.sh` · ops ✓ release · testing ✓

## Assumptions
- data: migration → none: the database and the preferences file stay at version 2, as since v0.3.0; `key_hints` and `linen_texture` are read with their defaults (on) until changed. Nothing is deleted or transformed.
- data: R11 AC1 adds palette Graphite and side margins Small to the settings set before the update: they moved to the style screen, so the test checks they are still read there. Only v0.4.0 is tested as base; the notes say earlier versions also update (same key, same data versions).
- ops: configuration, jobs, cost → none new.
- ops: deploy → `docs/release.md`, as written in 052: `tools/release.sh v0.5.0 --publish` on `main` after the merge, by the main session, only with the owner's explicit OK for publishing, after checking the E2E ran on the PR. Approving this spec isn't that OK, nor is the phone test by itself.
- ops: rollback → a fixed `v0.5.1`. Android refuses the lower `versionCode` of v0.4.0, so going back means uninstalling, which deletes the data.
- The published APK is rebuilt on `main`, so its SHA-256 may differ from the one tried on the phone; same code, and R5 AC4 checks the published one.
- TalkBack: the owner does the full pass on their phone, with R11 AC3's APK.
- ui: README images → retaken: the default look (Lino, texture on, hints on) is otherwise unchanged by 054 and 055, but 053's bold "…" on the comma shows on both keyboard images. The emoji panel image may come out identical, as in 052.
- ui: README text → the bullet "Light and dark themes, several palettes, and your wallpaper's colors on Android 12+" fell behind: it names the nine palettes, the optional linen texture, and trying the style while typing before saving it. The Spanish section lists no features: unchanged. The `apksigner` example → `lino-keyboard-v0.5.0.apk`.
- ui: notes → the known `settings-bars-display-size` bug isn't listed: it predates v0.4.0, shows only after a display size change, and has its own idea.
- ui: screens, navigation, copy, motion → none in the app. README and notes are checked on GitHub, in the PR.
- testing: why R11 is manual → it needs the release key, which the check and CI never have. One API level is enough: nothing stored depends on it.
- testing: test data → invented words ("zorblat"), no test host: the signed APK is driven with `adb` in a system app's text field.
- E2E in CI → label `e2e` added last, with the PR otherwise ready (`docs/release.md`; `SETOUT_E2E` is `on-demand`); the minified build is tested locally.

## Plan
1. `version.properties`: `version=0.5.0`.
2. `docs/release-notes/v0.5.0.md`, in the format of v0.4.0's, with the `{{APK_SHA256}}` and `{{CERT_SHA256}}` placeholders.
3. `README.md`: the palettes bullet (nine palettes, the linen texture, trying the style before saving); the `apksigner` example → `lino-keyboard-v0.5.0.apk`; the three images retaken with `EmojiSuggestionsCaptureE2ETest` and `EmojiPanelCaptureE2ETest`, cropped as in 052.
4. Check, `tools/e2e.sh --benchmark` (API 36 and 29), then `tools/release.sh v0.5.0` from a clean tree; R11 AC1 and AC2 with that APK over the published v0.4.0.
5. PR with `needs-owner`: the owner updates their phone (R11 AC3) and does the TalkBack pass (R9). Reviews (ui, data, ops, then testing), Close; then `e2e` last, and the merge once it passes.
6. With the owner's OK to publish: check the E2E ran on the PR (`gh pr checks`); `tools/release.sh v0.5.0 --publish` on `main`; R5 AC3, R8 AC2, R5 AC4; results in a docs-only PR from branch `056-fifth-beta`.
- Tests: no new ones; `VersionTest` checks the current version, `tools/test/release-test.sh` the script, the E2E suite the app.
- Risks: the owner's phone runs a build other than the published v0.4.0 → it can't update in place: export the learned words before uninstalling.

## Result
- Approved: in session, 2026-12-23
- Spec recheck: OK · nothing merged since approval; the style screen rows, `key_hints` and `linen_texture` match the settings spec and the code
- R5 AC5: `docs/release-notes/v0.5.0.md`; AC6: `docs/images/` retaken from `EmojiSuggestionsCaptureE2ETest` and `EmojiPanelCaptureE2ETest`, cropped as v0.4.0's (720 × 528 and 720 × 448 px); the "…" and ";" hints show bold; README palettes bullet and `apksigner` example updated
- Progress (2026-12-23): steps 1–3 of the Plan done; `tools/e2e.sh --benchmark` built the minified APKs and was stopped before its tests at the owner's request
- R2 AC3 not met yet: `tools/e2e.sh --benchmark` (2026-12-23) failed, with another emulator loading the machine for part of the run; cause not known, and the rerun was stopped before any result
  - API 36: `first-show-check.sh tap es` → keyboard never shown in 60 s, after a system "not responding" dialog; the instrumentation tests didn't run
  - API 29: 3 of 67 failed: `settingsPassAccessibilityChecks` ("main, bottom", text contrast 2.17), `keyboardReturnsAfterEachChoice` ("keyboard not shown"), `temporaryStyleStaysInTheTestField` ("no Discard")
- Paused (2026-12-23): the owner will build the version on another computer, with the release key; the PR stays a draft. Next: Plan step 4 from the start: `tools/e2e.sh --benchmark` with no other emulator running (if API 29 fails again, find the cause: a product defect gets its own change), `.env` with `LINO_SIGNING_FILE`, `tools/release.sh v0.5.0`, R11 AC1 and AC2; then step 5
