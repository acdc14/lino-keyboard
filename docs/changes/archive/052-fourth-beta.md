# 052 Fourth beta (v0.4.0) · release · S

Goal: Publish `v0.4.0` with what is merged since v0.3.0 (046–051), as an update that installs over v0.3.0 and keeps the user's data.
Depends on: release/R2–R5, R8, R9, R11 (015, 038, 045); changes 046–051 (merged)
Out of scope: any product code (a defect found here gets its own change); `tools/release.sh`; new requirements for the keyboard; 016 and v1.0.0; Google Play and F-Droid; privacy notice and `SECURITY.md` (checked, nothing stale: 046–051 store no new kind of data, only two settings; 047's accepted risk is already in `docs/security.md`).
Verify: local (needs: KVM emulator, the owner's release key, the owner's phone)

Owner constraints (earlier sessions): release notes on GitHub in English only; the owner tries the signed APK on their phone over v0.3.0, and it's published only with their explicit OK after that; the CI E2E runs on this PR (label `e2e`).

## Requirements
Version: new features, so `v0.4.0`, `versionCode` 400 (release/R4, unchanged).

MODIFIED release/R11 Update in place: text unchanged; its per-release ACs, for this one:
- AC1 Emulator (API 36): the published v0.3.0 APK, with theme Dark, height High, learning Automatic, learned words in es and en, one learned word deleted and one emoji used; then `adb install -r` of the signed v0.4.0 → installs; `dumpsys package` shows 0.4.0 and 400; the three settings and the recent emoji are still there; the database stays at version 2 with the same words, languages, counts and dates, and the same deleted word; the new settings have their defaults ("First on long-press" Accents, "Side margins" None); Lino is still the selected keyboard and types; the deleted word typed again five times → not relearned · manual: commands and output in Result, captures in `.evidence/052/update/`
- AC2 unchanged (both APKs: v0.3.0 and v0.4.0).
- AC3 Owner's phone, signed v0.4.0 opened over the installed v0.3.0, before the merge → updates, keeps settings and learned words, works in daily apps · manual: the owner's word in Result

MODIFIED release/R5 Distribution: text unchanged; its per-release ACs, for this one:
- AC1–AC4 unchanged.
- AC5 `docs/release-notes/v0.4.0.md` → covers every point under Notes content, in English, in the format of v0.3.0's · manual: path in Result
- AC6 README images retaken (same content, width and framing as v0.3.0's: es light with "pizza" suggestions, en dark with the same, emoji panel en light without the strip; side margins None) → show the key hints of 047, strip 720 × 528 px, emoji panel 720 × 448 px; text matches the app · manual: paths in Result

Repeated for this release, text unchanged: release/R2 AC1 and AC3, R3 AC2, R5 AC3 and AC4, R8 AC2, R9 AC1 (its walkthrough also holds a top-row key for a digit, as 047 now names the popup's characters).

### Notes content
What may surprise:
- Keys show a small hint in their corner with what holding them types: the accent on the vowels, the digit on the top letter row while the number row is off, "…" on the comma.
- Delete words by swiping (if turned on): each word takes a slightly longer slide, so a short slide is just a delete. Web and email addresses go part by part; keep sliding and the fourth step takes the whole address.
- With the number row on, the symbols pages keep the digits in that row, and the first page shows ten more symbols where its digits were.
- Emoji search with the number row on takes the place of the suggestion bar and the number row, so the keyboard doesn't grow; with it off, it grows less than before. While searching, sliding on space or from delete does nothing.

Also new:
- With the number row off, hold a key of the top letter row for its digit. On the vowels the accent comes first; "First on long-press", right after "Number row" in Settings, puts the digit first.
- Setting "Side margins" in Typing (None, Small, Medium, Large) keeps the keys away from curved screen edges; portrait only. A touch in the margin does nothing.

Fixed:
- Typing fast in apps that report the cursor late (some browsers' address bar) no longer mixes up letters.
- While searching emoji, holding a key, sliding from delete and sliding on space no longer change the app's text.

Update and links:
- Open the APK over v0.3.0 (or an earlier one): settings, learned words and deleted words stay. Going back means uninstalling, which deletes them. Only debug builds must be uninstalled first.
- Checksums, Issues, privacy (unchanged) and security links as in v0.3.0.

## Lenses
security ✗ no code; same signing flow and key, its values never read or printed · ui ✓ README images and the TalkBack pass; no app UI changes · data ✓ update in place keeps the database and preferences, R11 AC1; no migration · performance ✗ the APK budget is in `tools/release.sh` · ops ✓ release · testing ✓

## Assumptions
- data: migration → none: the database stays at version 2 and the preferences file at version 2 since v0.3.0; the two new settings are read with their defaults until changed. Nothing is deleted or transformed.
- ops: configuration, jobs, cost → none new.
- ops: deploy → `tools/release.sh v0.4.0 --publish` on `main` after the merge, by the main session, only with the owner's explicit OK for publishing (release.md, Publish). Approving this spec isn't that OK, nor is the phone test by itself.
- ops: rollback → a fixed `v0.4.1`. Android refuses the lower `versionCode` of v0.3.0, so going back means uninstalling, which deletes the data.
- The published APK is rebuilt on `main`, so its SHA-256 may differ from the one tried on the phone; same code, and R5 AC4 checks the published one.
- TalkBack: the owner does the full pass on their phone, with R11 AC3's APK.
- ui: the emoji image leaves out the blank strip above the panel, as in v0.3.0; it may come out identical.
- ui: README text → the feature bullets and both languages' text still match the app; only the `apksigner` example and the images change. The new features go in the notes.
- ui: screens, navigation, copy, motion → none in the app. README and notes are checked on GitHub, in the PR.
- The notes say updating from earlier versions also works: same key, and v0.4.0 opens their data; only v0.3.0 is tested as base.
- testing: why R11 is manual → it needs the release key, which the check and CI never have. One API level is enough: nothing stored depends on it.
- testing: test data → invented words ("zorblat"), no test host: the signed APK is driven with `adb` in a system app's text field.
- E2E in CI → label `e2e` added last, with the PR otherwise ready (release.md; `SETOUT_E2E` is `on-demand`); the minified build is tested locally.
- `docs/release.md` doesn't exist yet (CLAUDE.md: written with the next release), so this change writes it from how v0.1.0–v0.3.0 were made (015, 038, 045, `tools/release.sh`), in the format of `.setout/method/formats/release.md`, and follows it. Compared with the order in `release.md` (rules), those releases lack one step: before publishing, checking that the E2E really ran on the PR (`gh pr checks <PR>`: `e2e` is `pass`, not `skipping`), else running it on `main` (`gh workflow run setout-e2e.yml`) and waiting for it to pass. They also added the `e2e` label when the PR opened, where the rule adds it last (as this change does). Owner's choice (session 2026-12-20): the way of 045 plus what it lacked, both steps above. Rejected: 045 as it was; the rules' order word for word.

## Plan
1. `version.properties`: `version=0.4.0`.
2. `docs/release-notes/v0.4.0.md`, with the `{{APK_SHA256}}` and `{{CERT_SHA256}}` placeholders.
3. `README.md`: the `apksigner` example → `lino-keyboard-v0.4.0.apk`; the three images.
4. `docs/release.md`: the way of 045 plus the E2E label last and the E2E check before publishing (Assumptions); linked from `CLAUDE.md`, which already names it.
5. Check, `tools/e2e.sh --benchmark` (API 36 and 29), then `tools/release.sh v0.4.0` from a clean tree; R11 AC1 and AC2 with that APK.
6. PR with `needs-owner`: the owner updates their phone (R11 AC3) and does the TalkBack pass (R9). Reviews, Close; then `e2e` last, and the merge once it passes.
7. With the owner's OK to publish: check the E2E ran on the PR (`gh pr checks`); `tools/release.sh v0.4.0 --publish` on `main`; pre-release with its assets (R5 AC3), anonymous download with the same SHA-256 (R8 AC2), the owner installs it (R5 AC4). Those results go in a docs-only PR from branch `052-fourth-beta`, as for v0.3.0.
- Tests: no new ones; `VersionTest` already checks the current version, `tools/test/release-test.sh` the script, the E2E suite the app.
- Risks: the owner's phone has a build other than the published v0.3.0 (a debug or benchmark build) → it can't update in place: export the learned words before uninstalling.

## Result
- Approved: in session, 2026-12-20
- Owner decision: `docs/release.md` the way of 045 plus the E2E label last and the E2E check before publishing · session 2026-12-20
- R2 AC1, AC3: check OK; `tools/e2e.sh --benchmark` → 59 tests OK on API 36 and on API 29
- R3 AC2: `tools/release.sh v0.4.0` → signed APK, `versionCode` 400, 3,906,561 bytes, APK SHA-256 `9ca317bea906b77dd6da792059cb0ef2d212c9d8357328ebc2228811845ddf38`
- R11 AC1: published v0.3.0 (SHA-256 `4ab495ea…cd5e0c`, as released) with Dark, High, Automatic set in Settings, "Zorblat" learned by typing (en), "glimpor" (en), "brazuelo" and "quintaro" (es) written to its database, "quintaro" deleted, one emoji used; `adb install -r` of v0.4.0 → Success, 0.4.0 (400); `prefs.json` identical (version 2, the three settings and the recent emoji); database still version 2 with the same words, languages, counts and dates and the same deleted word; "First on long-press" Accents, "Side margins" None; Lino still selected and types ("Zorblat" 3 → 4); "quintaro" typed five times in es → not relearned. `am force-stop` of Lino makes Android choose another keyboard (platform behavior, not the update): the selection was checked on an update run without it. Captures in `.evidence/052/update/`
- R11 AC2: both APKs → certificate `93821120ca4c854e5ad34656cc0d6474b9545f9f06f291e0f177eed3469fa52b`, the README's
- R5 AC5: `docs/release-notes/v0.4.0.md`; AC6: `docs/images/` retaken, 720 × 528 and 720 × 448 px, the key hints show; the emoji panel one came out byte-identical to v0.3.0's
- Needs owner (2026-12-20): try the signed v0.4.0 over v0.3.0 on the phone (R11 AC3) and do the TalkBack pass, including holding a top-row key for its digit (R9) · report OK, or what fails · everything else before the merge is verified · answered 2026-12-20: "Funciona"
- R11 AC3: the owner installed the signed v0.4.0 over v0.3.0 on their phone: "Funciona" (owner's word) · session 2026-12-20
- R9 AC1: the owner did the TalkBack pass on their phone with that APK, including holding a top-row key for its digit: "Sí" (owner's word) · session 2026-12-20
- Review data: CONCERNS, not blocking · part of the data was seeded with SQL and `prefs.json` (as in 045); only two captures, the rest is command output; the keyboard selection was checked on a separate update run (force-stop resets it)
- Review ui: PASS
- Review ops: PASS · notes that R9 needs the owner's word on TalkBack
- Review testing: PASS · no product code, nothing to break; every AC has its evidence or is pending until the CI E2E and publishing
- R2 AC3, in CI on the PR's last commit: E2E OK (`e2e` pass, not skipping)
- Publishing: the owner's explicit OK · session 2026-12-21
- R5 AC3: https://github.com/acdc14/lino-keyboard/releases/tag/v0.4.0 → pre-release on `4028b81`, three assets, both SHA-256 in the notes · built again from `main`, so the APK SHA-256 is now `d8104e913b549ae8e31a6c3747194c096763636b97a93de8a55a61a573f9183a` (3,906,561 bytes, same certificate)
- R8 AC2: anonymous download → 200, same SHA-256 as the build
- Needs owner (2026-12-21): install the published APK from the release on the phone (R5 AC4) · report OK, or what fails · everything else is verified · answered 2026-12-21: "apk aprobada"
- R5 AC4: the owner installed the published APK on their phone: "apk aprobada" (owner's word) · session 2026-12-21
