# Release

How this project publishes a version, in order. Rules: `.setout/method/rules/release.md`. Specs: `docs/specs/release/`.

- Version: `version.properties`, the only place (release/R4); `versionCode` = major × 10000 + minor × 100 + patch. Minor for new features, patch for fixes only; 0.x are betas.
- Published to: GitHub releases, as a pre-release with the signed APK, its `.sha256` and the R8 mapping (release/R5).
- Needs: the release keystore and its signing file, both outside the repo; `.env` only names the signing file (`.env.example`). The owner's phone for the update test. Values are never read or printed.

## Before the merge
1. Raise `version` in `version.properties`.
2. Notes: `docs/release-notes/vX.Y.Z.md`, in English only, in the format of the previous one: what may surprise, also new, fixed, how to update, with the `{{APK_SHA256}}` and `{{CERT_SHA256}}` placeholders.
3. README: the `apksigner` example's file name; the three `docs/images/` retaken when the keys or panel look changed (`EmojiSuggestionsCaptureE2ETest`, `EmojiPanelCaptureE2ETest`, cropped to 720 × 528 and 720 × 448 px); any feature text or doc that fell behind.
4. Check, then `tools/e2e.sh --benchmark` (minified build, API 36 and 29).
5. Build from a clean tree: `tools/release.sh vX.Y.Z` → `build/release/vX.Y.Z/` (signed APK, `.sha256`, mapping, notes).
6. Try it on the emulator as an update over the published previous APK, with settings, learned and deleted words and a recent emoji (release/R11 AC1); both APKs' certificates match the README's (AC2).
7. Owner (PR with `needs-owner`): installs the signed APK over the previous version on their phone (R11 AC3) and does the TalkBack pass (R9).
8. E2E: label `e2e` last, with the PR otherwise ready (reviews and Close done); merge once it passes.

## After the merge, with the owner's OK
1. Check the E2E really ran on the PR: `gh pr checks <PR>` shows `e2e` `pass`, not `skipping`. If it didn't, `gh workflow run setout-e2e.yml` on `main` and wait for it to pass.
2. Publish on `main`: `tools/release.sh vX.Y.Z --publish` (tags `main`, builds from it, creates the pre-release).
3. Check what was published: the release has its three assets and both SHA-256 in the notes (R5 AC3); an anonymous download has the same SHA-256 (R8 AC2); the owner installs it (R5 AC4). Results in the archived change's Result, in a docs-only PR from the change's branch.

## If it goes wrong
Android refuses a lower `versionCode`, so going back means uninstalling, which deletes the user's data. The fix is a new patch version; a published version and its tag never change.
