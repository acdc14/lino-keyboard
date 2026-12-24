# release

- R1 Name check: trademark search for "Lino Keyboard" (EUIPO, USPTO, WIPO Global Brand Database) and a search of Google Play, F-Droid and GitHub for confusing keyboard names, before anything is published; the result goes in `decisions.md`. A conflict stops the release and goes to the owner. The name stays in `APP_NAME` and the translation files only. (015)
  - AC1 Search results and conclusion → decision row in `decisions.md` · manual: links and date in Result
  - AC2 Product name outside string resources and docs → none · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "app name only in resources"

- R2 Release build: R8 minification and resource shrinking on, not debuggable, no debug tooling (gallery, timing logs, test host absent). A `benchmark` build type, initialized from `release` with the same R8 and resource-shrinking rules, not debuggable, signed with the debug key, never distributed, adds only the test host activity (project/R4), so the E2E runs on what ships; 016 extends it for measurement. `tools/release.sh <tag>` (from the host, `set -euo pipefail`; build and checks in the app container) builds the signed APK and fails, naming the problem, unless: no `INTERNET` or `ACCESS_NETWORK_STATE` permission (`aapt2 dump`), not debuggable, APK < 10 MB, `apksigner verify` passes. It writes the APK, its SHA-256 and the R8 mapping file to `build/release/<tag>/`. (015)
  - AC1 Release build of the current version → every check passes; prints the APK size, the APK SHA-256 and the certificate SHA-256 · manual: Verify log, in Result
  - AC2 A debuggable APK, an APK with `INTERNET`, an APK over 10 MB → each fails naming the check · test: tools/test/release-test.sh "release checks reject bad apks"
  - AC3 `benchmark` build on the emulator (API 36 and API 29 AVDs) → the E2E suite passes against it · test: tools/e2e.sh (benchmark build type)
  - AC4 Benchmark APK → minified, not debuggable, test host present; release APK → no test host · test: tools/test/release-test.sh "benchmark has test host, release has none"

- R3 Signing: the APK is signed with the project's own release key (RSA ≥ 2048, validity ≥ 25 years, APK signature scheme v2 and v3). The keystore is password-protected, outside the repo, backed up by the owner; its path, alias and passwords come from a signing file, also outside the repo, whose path is in `.env` (`LINO_SIGNING_FILE`); the script validates both and refuses passwords in `.env` (Docker Compose loads it and can print them); `.env.example` lists the names only. (015)
  - AC1 Missing or empty keystore variable, a keystore or signing file that doesn't exist or is inside the repo, or passwords in `.env` → `tools/release.sh` exits naming it, before building · test: tools/test/release-test.sh "missing signing variable is named"
  - AC2 Signed APK → `apksigner verify --print-certs` shows the release certificate, not the debug one · manual: output in Result

- R4 Versions: SemVer tags `vMAJOR.MINOR.PATCH`. While MAJOR is 0 every release is a beta: `v0.N.0` when it adds features, `v0.N.M` (M > 0) for fix-only releases; `v1.0.0` only when product.md's v1.0 release criteria are met. The version lives in one place, `version.properties` (`version=0.1.0`), raised in the release change's PR; Gradle sets `versionName` to it and derives `versionCode = MAJOR·10000 + MINOR·100 + PATCH` (MINOR and PATCH ≤ 99), so every released version has a higher code. `tools/release.sh <tag>` fails unless: the tag is well-formed and equals `v` + `version.properties`; the version is greater than the highest existing `v*` tag; the working tree is clean; with `--publish`, HEAD is `origin/main`. (015)
  - AC1 `version=0.1.0`, `0.2.3`, `1.0.0` → `versionName` as given, `versionCode` 100, 203, 10000 · test: app/src/test/kotlin/io/github/acdc14/lino/VersionTest.kt "version code follows version name"
  - AC2 Tag differs from `version.properties`, or is malformed (`0.1`, `v0.1.0-rc`, minor 100) → script fails naming it · test: tools/test/release-test.sh "tag must match version"
  - AC3 Version not greater than the highest `v*` tag → script fails · test: tools/test/release-test.sh "version must increase"
  - AC4 `--publish` with a dirty tree or HEAD not `origin/main` → script fails, nothing tagged · test: tools/test/release-test.sh "publish only from clean main"

- R5 Distribution: GitHub Releases only. `tools/release.sh <tag> --publish` tags HEAD and runs `gh release create` with the APK, its `.sha256` file and the mapping file attached, and the notes from `docs/release-notes/<tag>.md` (what's new, how to install, APK and certificate SHA-256, "uninstall any earlier debug build first: a different signature can't update it"). MAJOR 0 → marked as pre-release; MAJOR ≥ 1 → not. Notes also go in the release change's Result. The notes say what changed for the user and what may surprise after updating, and how to update, in English only. The release change also refreshes the README's text and images (`docs/images/`) that no longer match the app. (038, 045, 052)
  - AC1 Publish of a `0.x` tag → `gh release create` called with `--prerelease` and the three assets; a `1.x` tag → without `--prerelease` (fake `gh` on `PATH`) · test: tools/test/release-test.sh "betas are pre-releases"
  - AC2 Missing notes file for the tag → script fails before tagging · test: tools/test/release-test.sh "notes required"
  - AC3 GitHub release of each tag → pre-release while MAJOR is 0, the three assets attached, notes present with both SHA-256 filled in · manual: release URL in Result
  - AC4 Each release's APK, downloaded from GitHub and installed on the owner's phone → Lino works as the system keyboard · manual: the owner's word in Result
  - AC5 `docs/release-notes/v0.4.0.md` → covers every point under Notes content, in English, in the format of v0.3.0's · manual: path in Result
  - AC6 README images retaken (same content, width and framing as v0.3.0's: es light with "pizza" suggestions, en dark with the same, emoji panel en light without the strip; side margins None) → show the key hints of 047, strip 720 × 528 px, emoji panel 720 × 448 px; text matches the app · manual: paths in Result

- R6 Privacy notice (GDPR baseline: everything stays on the device, nothing collected or sent, no network permission, what is stored locally (learned words, deleted words, recent emoji, clipboard history (in memory only, opt-in), settings) and how to delete it, contact through GitHub) in en and es: in the app (settings/R6) and as `PRIVACY.md` in the repo root, linked from the README and the release notes. No hosted URL: without a Play listing nothing requires one; GitHub Pages comes with Play (`play-open-beta`). (015, 043, 059)
  - AC1 Privacy notice keys in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
  - AC2 `PRIVACY.md` has en and es sections and matches the in-app text · manual: path in Result; the owner signs off the wording (Claude flags legal questions, never signs off)
  - AC3 App text and `PRIVACY.md` equal, en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "PRIVACY md matches the privacy notice in the app"
  - AC4 Wording signed off by the owner · manual: approval in Result

- R7 `SECURITY.md` pointing to GitHub private vulnerability reporting (enabled on the repo) and listing supported versions (the latest beta only, while MAJOR is 0). (015)
  - AC1 File in the repo root and private vulnerability reporting enabled · manual: path and `gh api repos/acdc14/lino-keyboard/private-vulnerability-reporting` output in Result

- R8 Public repo with the first beta: before going public, gitleaks over the full history passes and no tracked file or commit holds personal data or machine-specific paths; a `README.md` (what Lino is, download from Releases, beta status, certificate SHA-256 to check the APK, links to `LICENSE`, `PRIVACY.md`, `SECURITY.md`); then the repo is made public and `main` gets branch protection (PRs required, CI `check` and `approval` required, no force-push, no deletion), replacing the private-repo stand-in in `decisions.md`; the release APK downloads without signing in. (015)
  - AC1 Repo public, branch protection on `main` with the required checks · manual: `gh api repos/acdc14/lino-keyboard/branches/main/protection` output in Result
  - AC2 Release APK downloads without signing in · manual: anonymous `curl -sIL` of the asset URL (200) in Result
  - AC3 `decisions.md` row on branch protection updated · manual: path in Result
  - AC4 Full-history gitleaks and a history search for home paths and personal data → none, or listed for the owner · manual: commands and output in Result

- R9 TalkBack screen-reader pass on the release build, before each release: type a sentence, switch language (from the comma's menu, and with the space bar's action), open emoji and insert one, change a setting, open About and the privacy notice, all by TalkBack alone, in es and en. (038)
  - AC1 Walkthrough notes · manual: notes in Result

- R10 License: `LICENSE` in the repo root with the standard Apache License 2.0 text and `NOTICE` with the product name, `Copyright 2026 acdc14` and the repo URL; both ship in the app so every APK carries them. (015)
  - AC1 `LICENSE` is Apache-2.0 and `NOTICE` names `acdc14`; the app's assets have the same texts · test: app/src/test/kotlin/io/github/acdc14/lino/settings/NoticesTest.kt "app license matches LICENSE"

- R11 Update in place: each release installs over the previous published one without uninstalling (same app id and certificate, higher `versionCode`) and keeps settings, learned words (also when the update migrates the database), recent emoji and Lino as the chosen keyboard. (038, 045, 052)
  - AC1 Emulator (API 36): the published v0.3.0 APK, with theme Dark, height High, learning Automatic, learned words in es and en, one learned word deleted and one emoji used; then `adb install -r` of the signed v0.4.0 → installs; `dumpsys package` shows 0.4.0 and 400; the three settings and the recent emoji are still there; the database stays at version 2 with the same words, languages, counts and dates, and the same deleted word; the new settings have their defaults ("First on long-press" Accents, "Side margins" None); Lino is still the selected keyboard and types; the deleted word typed again five times → not relearned · manual: commands and output in Result, captures in `.evidence/052/update/`
  - AC2 `apksigner verify --print-certs` on both APKs → same certificate SHA-256, the one in the README · manual: output in Result
  - AC3 Owner's phone, signed v0.4.0 opened over the installed v0.3.0, before the merge → updates, keeps settings and learned words, works in daily apps · manual: the owner's word in Result
