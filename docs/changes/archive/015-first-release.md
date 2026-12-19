# 015 First release · release · M

Goal: Ship the first official beta, `v0.1.0`, as a signed APK in a GitHub pre-release, with a scripted version flow, a minified release build, the Apache-2.0 `LICENSE` and `NOTICE`, a privacy notice, `SECURITY.md`, author credit in About, a TalkBack pass, and the repo made public with `main` protected.
Depends on: all requirements of project, theme, typing, editing, languages, field-layouts, settings, emoji, suggestions, autocorrect, learning, gestures (001–014); 018–022, 024–034 (done)
Out of scope: `v1.0.0` (its own change, once product.md's v1.0 release criteria are met); Google Play: AAB, Play Console, Play App Signing, data safety form, store listing, content rating, privacy policy URL (idea `play-open-beta`); F-Droid (idea); automated release from CI; in-app update checks (no `INTERNET`).
Verify: local (needs: KVM emulator, the owner's release keystore, the owner's phone for the install, the owner's GitHub admin rights for visibility and branch protection)
Amended: 2026-12-10 by 016 (depends on the performance pass). 2026-12-16: owner decision, v0.1.0 ships before 016 (option b): 016 dropped from Depends on, the `benchmark` build type moves here (R2), 016 reuses it. 2026-12-16: owner changed the requirement (betas `v0.N.M` instead of v1.0.0, GitHub only, no Play, public repo, LICENSE, author credit). Needs `spec-approved` again.

## Requirements
ADDED release/R1 Name check: trademark search for "Lino Keyboard" (EUIPO, USPTO, WIPO Global Brand Database) and a search of Google Play, F-Droid and GitHub for confusing keyboard names, before anything is published; the result goes in `decisions.md`. A conflict stops the release and goes to the owner. The name stays in `APP_NAME` and the translation files only.
- AC1 Search results and conclusion → decision row in `decisions.md` · manual: links and date in Result
- AC2 Product name outside string resources and docs → none · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "app name only in resources"

ADDED release/R2 Release build: R8 minification and resource shrinking on, not debuggable, no debug tooling (gallery, timing logs, test host absent). A `benchmark` build type, initialized from `release` with the same R8 and resource-shrinking rules, not debuggable, signed with the debug key, never distributed, adds only the test host activity (project/R4), so the E2E runs on what ships; 016 extends it for measurement. `tools/release.sh <tag>` (from the host, `set -euo pipefail`; build and checks in the app container) builds the signed APK and fails, naming the problem, unless: no `INTERNET` or `ACCESS_NETWORK_STATE` permission (`aapt2 dump`), not debuggable, APK < 10 MB, `apksigner verify` passes. It writes the APK, its SHA-256 and the R8 mapping file to `build/release/<tag>/`.
- AC1 Release build of the current version → every check passes; prints the APK size, the APK SHA-256 and the certificate SHA-256 · manual: Verify log, in Result
- AC2 A debuggable APK, an APK with `INTERNET`, an APK over 10 MB → each fails naming the check · test: tools/test/release-test.sh "release checks reject bad apks"
- AC3 `benchmark` build on the emulator (API 36 and API 29 AVDs) → the E2E suite passes against it · test: tools/e2e.sh (benchmark build type)
- AC4 Benchmark APK → minified, not debuggable, test host present; release APK → no test host · test: tools/test/release-test.sh "benchmark has test host, release has none"

ADDED release/R3 Signing: the APK is signed with the project's own release key (RSA ≥ 2048, validity ≥ 25 years, APK signature scheme v2 and v3). The keystore is password-protected, outside the repo, backed up by the owner; its path, alias and passwords come from a signing file, also outside the repo, whose path is in `.env` (`LINO_SIGNING_FILE`); the script validates both and refuses passwords in `.env` (Docker Compose loads it and can print them); `.env.example` lists the names only.
- AC1 Missing or empty keystore variable, a keystore or signing file that doesn't exist or is inside the repo, or passwords in `.env` → `tools/release.sh` exits naming it, before building · test: tools/test/release-test.sh "missing signing variable is named"
- AC2 Signed APK → `apksigner verify --print-certs` shows the release certificate, not the debug one · manual: output in Result

ADDED release/R4 Versions: SemVer tags `vMAJOR.MINOR.PATCH`. While MAJOR is 0 every release is a beta: `v0.N.0` when it adds features, `v0.N.M` (M > 0) for fix-only releases; `v1.0.0` only when product.md's v1.0 release criteria are met. The version lives in one place, `version.properties` (`version=0.1.0`), raised in the release change's PR; Gradle sets `versionName` to it and derives `versionCode = MAJOR·10000 + MINOR·100 + PATCH` (MINOR and PATCH ≤ 99), so every released version has a higher code. `tools/release.sh <tag>` fails unless: the tag is well-formed and equals `v` + `version.properties`; the version is greater than the highest existing `v*` tag; the working tree is clean; with `--publish`, HEAD is `origin/main`.
- AC1 `version=0.1.0`, `0.2.3`, `1.0.0` → `versionName` as given, `versionCode` 100, 203, 10000 · test: app/src/test/kotlin/io/github/acdc14/lino/VersionTest.kt "version code follows version name"
- AC2 Tag differs from `version.properties`, or is malformed (`0.1`, `v0.1.0-rc`, minor 100) → script fails naming it · test: tools/test/release-test.sh "tag must match version"
- AC3 Version not greater than the highest `v*` tag → script fails · test: tools/test/release-test.sh "version must increase"
- AC4 `--publish` with a dirty tree or HEAD not `origin/main` → script fails, nothing tagged · test: tools/test/release-test.sh "publish only from clean main"

ADDED release/R5 Distribution: GitHub Releases only. `tools/release.sh <tag> --publish` tags HEAD and runs `gh release create` with the APK, its `.sha256` file and the mapping file attached, and the notes from `docs/release-notes/<tag>.md` (what's new, how to install, APK and certificate SHA-256, "uninstall any earlier debug build first: a different signature can't update it"). MAJOR 0 → marked as pre-release; MAJOR ≥ 1 → not. Notes also go in the release change's Result.
- AC1 Publish of a `0.x` tag → `gh release create` called with `--prerelease` and the three assets; a `1.x` tag → without `--prerelease` (fake `gh` on `PATH`) · test: tools/test/release-test.sh "betas are pre-releases"
- AC2 Missing notes file for the tag → script fails before tagging · test: tools/test/release-test.sh "notes required"
- AC3 GitHub release `v0.1.0` → pre-release, APK attached, notes present · manual: release URL in Result
- AC4 APK downloaded from the release, installed on the owner's phone → Lino works as the system keyboard · manual: phone capture in `.evidence/015/`

ADDED release/R6 Privacy notice (GDPR baseline: everything stays on the device, nothing collected or sent, no network permission, what is stored locally (learned words, recent emoji, settings) and how to delete it, contact through GitHub) in en and es: in the app (settings/R6) and as `PRIVACY.md` in the repo root, linked from the README and the release notes. No hosted URL: without a Play listing nothing requires one; GitHub Pages comes with Play (`play-open-beta`).
- AC1 Privacy notice keys in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC2 `PRIVACY.md` has en and es sections and matches the in-app text · manual: path in Result; the owner signs off the wording (Claude flags legal questions, never signs off)

ADDED release/R7 `SECURITY.md` pointing to GitHub private vulnerability reporting (enabled on the repo) and listing supported versions (the latest beta only, while MAJOR is 0).
- AC1 File in the repo root and private vulnerability reporting enabled · manual: path and `gh api repos/acdc14/lino-keyboard/private-vulnerability-reporting` output in Result

ADDED release/R8 Public repo with the first beta: before going public, gitleaks over the full history passes and no tracked file or commit holds personal data or machine-specific paths; a `README.md` (what Lino is, download from Releases, beta status, certificate SHA-256 to check the APK, links to `LICENSE`, `PRIVACY.md`, `SECURITY.md`); then the repo is made public and `main` gets branch protection (PRs required, CI `check` and `approval` required, no force-push, no deletion), replacing the private-repo stand-in in `decisions.md`; the release APK downloads without signing in.
- AC1 Repo public, branch protection on `main` with the required checks · manual: `gh api repos/acdc14/lino-keyboard/branches/main/protection` output in Result
- AC2 Release APK downloads without signing in · manual: anonymous `curl -sIL` of the asset URL (200) in Result
- AC3 `decisions.md` row on branch protection updated · manual: path in Result
- AC4 Full-history gitleaks and a history search for home paths and personal data → none, or listed for the owner · manual: commands and output in Result

ADDED release/R9 TalkBack screen-reader pass on the release build: type a sentence, switch language, open emoji and insert one, change a setting, open About and the privacy notice, all by TalkBack alone, in es and en; Android Accessibility Scanner on settings with no errors.
- AC1 Walkthrough notes and scanner result · manual: notes in Result, captures in `.evidence/015/`

ADDED release/R10 License: `LICENSE` in the repo root with the standard Apache License 2.0 text and `NOTICE` with the product name, `Copyright 2026 acdc14` and the repo URL; both ship in the app so every APK carries them.
- AC1 `LICENSE` is Apache-2.0 and `NOTICE` names `acdc14`; the app's assets have the same texts · test: app/src/test/kotlin/io/github/acdc14/lino/settings/NoticesTest.kt "app license matches LICENSE"

MODIFIED settings/R6 About: app version, author credit ("acdc14", with `github.com/acdc14` as plain text, not a link), Apache-2.0 license (the row opens the notice and the full text of R10), the privacy notice (the row shows the short statement, no internet access and nothing typed leaves the device, and opens the full notice of release/R6), and open-source notices for every runtime dependency and bundled data (from a notices asset). (008, 015)
- AC1 Every runtime dependency in the lockfile → has an entry in the notices asset · test: app/src/test/kotlin/io/github/acdc14/lino/settings/NoticesTest.kt "every dependency has a notice"
- AC2 About → shows the author row, the license row opens the notice and the Apache-2.0 text, the privacy row opens the full notice; system back returns to About · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAboutTest.kt "about shows author, license and privacy"
- AC3 About, license and privacy screens at 360 dp, en and es, light and dark, no clipping · manual: captures in `.evidence/015/`

## Security
- Release minified, not debuggable, no debug tooling (security.md, Mobile); no network permission verified on the shipped artifact.
- Keystore and passwords never in the repo, logs or CI; `.env` gitignored and without passwords; gitleaks in the check. Losing the key means users can't update: the owner keeps an offline backup.
- Public APK: its SHA-256 and the signing certificate's SHA-256 are published (README, release notes) so users can check what they install.
- `SECURITY.md` and the privacy notice before the first public release (security.md, Per project, Privacy); no Play data safety form, since there is no Play listing.
- Before the repo goes public: full-history gitleaks and a history search for personal data and machine paths. Commit authors already use the GitHub noreply email; the author name in every commit becomes public too: existing commits keep "Ramon" (already public on the owner's GitHub profile); the owner sets `user.name` to `acdc14` for new commits

## Mockup
```
About
  Version          0.1.0
  Author           acdc14 · github.com/acdc14
  License          Apache 2.0                   ›   → NOTICE and full text
  Privacy          No internet access: nothing  ›   → full privacy notice
                   you type leaves your device.
  Open-source notices                           ›
```

## Lenses
security ✓ signing, release hardening, public repo, SECURITY.md, privacy notice · ui ✓ About author row, license and privacy screens, TalkBack pass · data ✗ nothing new persisted · performance ✓ APK budget on the shipped artifact · ops ✓ release script, version flow, `.env` variables, GitHub release · testing ✓

## Assumptions
- ops: deploy steps → scripted: `tools/release.sh` builds, checks, tags and creates the GitHub release; the only manual steps are the owner's keystore, the repo visibility and branch protection (GitHub settings, once).
- ops [!] new paid service → none: GitHub Releases, branch protection and private vulnerability reporting are free on public repos; no Play account needed now.
- ops: new configuration variables → keystore path, alias, store and key passwords in the signing file that `.env` points to, validated by the script (R3 AC1), names in `.env.example`.
- ops: rollback → ship a fix-only `v0.N.M` with a higher `versionCode`; a broken release is marked as such in its notes (not deleted, so its tag stays); earlier releases stay downloadable.
- ops: logs → `tools/release.sh` never prints passwords (passed to `apksigner` through env, not arguments).
- ops: where publishing happens → after the release change's PR merges, `tools/release.sh v0.1.0 --publish` on `main` (R4 AC4), run by the owner or by the main session when the owner says so ("create releases" is ask-first, core.md); during Verify the same script runs without `--publish` on the branch. This leaves one step after the merge, which process.md (Close) doesn't foresee: Exceptions candidate, or TODO(upstream) for a post-merge publish step in release changes.
- Versioning: `versionCode` derived from the version instead of a counter file, so the tag is the only source of truth and the "increases on every build that leaves the machine" rule (release.md) holds because only tagged releases leave the machine; current code 1 < 100.
- Later betas: each is a small release change (version bump, `docs/release-notes/<tag>.md`, Result with the notes, release.md Versions) using the same script; the TalkBack pass repeats before each (ui lens, Verify).
- Pre-release flag for v0.x: on (R5 AC1), as SemVer 0.x and the owner's "betas" mean.
- Signing: one project key. If Play returns, Play App Signing can import this key, so Play and GitHub builds stay update-compatible (note for `play-open-beta`).
- Mapping file attached to the release: the source is public, so it reveals nothing new and lets crash reports in Issues be deobfuscated.
- Author credit: plain text, no tappable link (no external-intent handling, no "no browser" state); the owner can ask for a link later.
- security: new personal data → none; new dependency → none (aapt2, apksigner, keytool from the pinned SDK and JDK; `gh` and git on the host as already used).
- ui: new screens → license and privacy text screens reuse the notices screen's text layout (design system); copy as translation keys in en and es.
- performance: targets are 016's, measured after this change and before v1.0 (owner, 2026-12-16); here only `tools/release.sh` checks APK < 10 MB on the shipped artifact, and the E2E runs on the minified build (R2 AC3).
- Method conflicts, recorded in the build:
  - release.md (First release): "Android: AAB for Google Play with Play App Signing" and security.md's "Google Play data safety form" don't apply without Play → `decisions.md` `## Exceptions` row citing the owner decision of 2026-12-15, until `play-open-beta`; TODO(upstream): make both conditional on a Play listing.
  - The roadmap format names only `## v1.0 (release)`: keep it for v1.0 and add `## v0.1.0 (first beta)` with this change's set; TODO(upstream): a pre-1.0 beta section in `formats/roadmap.md`.

## Plan
1. Name check; decision row.
2. `version.properties`, Gradle `versionName`/`versionCode` from it; `VersionTest`.
3. Release build config and the `benchmark` build type with the test host; `tools/release.sh` (checks, signing from `.env`, outputs, `--publish` with `gh`); `.env.example`; `tools/test/release-test.sh` with fixture APKs and a fake `gh`.
4. `LICENSE`, license asset and `NoticesTest`; About author, license and privacy screens (settings/R6), strings en/es; `PRIVACY.md`, `SECURITY.md`, `README.md`, `docs/release-notes/v0.1.0.md`.
5. Docs: product.md (Distribution: GitHub Releases, betas `v0.N.M` until v1.0, Play later; Ops: environments local + GitHub Releases, monitoring without Android vitals: GitHub Issues and local logs; License: Apache-2.0 with `LICENSE` and `NOTICE`, public from v0.1.0; Quality: performance "measured once before the first release (016)" becomes "before v1.0 (016)"); decisions.md (supersede the 2026-12-09 rows on distribution, environments, repo public at v1.0 / Pages, license "private until", monitoring and branch protection, and the 2026-12-10 performance-pass row's "before the first release" with "before v1.0"; new rows for the version flow and for GitHub-only betas; the Exceptions row above); roadmap (via the main session: `## v0.1.0 (first beta)` section, `play-open-beta` idea widened to "Google Play: AAB, Play App Signing with the project key, data safety form, store listing, privacy URL on Pages, open beta track").
6. History checks (R8 AC4); make the repo public, enable private vulnerability reporting and branch protection on `main`; update `decisions.md`.
7. R8 E2E run, TalkBack pass, dry run of `tools/release.sh v0.1.0`; after the merge, `--publish`; install on the phone.
- Tests: R1 AC2, R6 AC1 in `StringsTest`; R4 AC1 in `VersionTest`; R10 and settings/R6 AC1 in `NoticesTest`; settings/R6 AC2 in `SettingsAboutTest`; R2 AC2, R2 AC4, R3 AC1, R4 AC2–AC4, R5 AC1–AC2 in `tools/test/release-test.sh`.
- Risks: R8 breaking reflection (Room) only in minified builds (R2 AC3); a lost keystore makes updates impossible (owner backup); making the repo public is irreversible for anything already in history.

## Result
- Owner decision: ship v0.1.0 before 016 (option b), replacing the earlier "016 before" answer · session 2026-12-16
- Owner decision: author name: accept "Ramon" on existing commits; the owner sets `user.name` to `acdc14` from now on · session 2026-12-16
- Owner decision: the publish step (`tools/release.sh v0.1.0 --publish`) runs on `main` after the merge, by the main session with the owner's OK; recorded as an Exceptions row in `decisions.md` (process.md Close) · session 2026-12-16
- Owner decision: ship official betas `v0.N.M` instead of v1.0.0 (`v0.N.0` features, `v0.N.M` fixes; `v1.0.0` once product.md's release criteria are met, its own change) · session 2026-12-15
- Owner decision: Google Play dropped for now; GitHub Releases only (no AAB, Play Console, Play App Signing, data safety form or store listing) · session 2026-12-15
- Owner decision: make the repo public with the first beta, with branch protection on `main` and the APK downloadable anonymously · session 2026-12-15
- Owner decision: keep MIT and add the `LICENSE` file; credit the author (GitHub account `acdc14`) in About · session 2026-12-15
- Owner decision: keep the name check, release build checks, own-key signing, `SECURITY.md` and the privacy notice (in About and in the repo or Pages) · session 2026-12-15
- Build (2026-12-18), local only, not pushed (owner): R2–R7, R10 and settings/R6 built; owner used the test build daily with nothing blocking
- R1 AC1 (partial, 2026-12-18): no keyboard named Lino on Google Play, GitHub or in web searches. Pending: EUIPO, USPTO and WIPO registers (owner, in a browser)
- R2 AC1: release APK 3.9 MB, every check passes, signed with a throwaway 4096-bit key; repeat with the project key
- R2 AC2, AC4, R3 AC1, R4 AC2–AC4, R5 AC1–AC2: `tools/test/release-test.sh` passes (8 cases, plus `--built`), now part of `tools/check.sh`
- R2 AC3: `tools/e2e.sh --benchmark` → 23 tests OK (capture-only tests skipped) on API 36 and on API 29; debug E2E OK too
- R2 note: `benchmark` adds keep rules for the classes the E2E uses (`app/proguard-benchmark.pro`), as R8 can't see their use from the test APK; `release` has none
- settings/R6 AC3: captures es/en, light/dark in `.evidence/015/`, no clipping; waits for the owner
- R8 AC4: full history (290 commits) has no home paths or personal emails, gitleaks passes. Two personal details listed for the owner, removed before going public
- Out of scope, fixed because R2 AC3 needs it: flaky settings E2E. The driver tapped rows while the list was still scrolling; it now waits for stable bounds and for the page to open
- Out of scope, found: with the dark theme chosen and the system in light mode, the settings' status bar icons are dark on dark (escaped defect, visible UI)
- Pending: owner's keystore and `.env`, `user.name`, trademark registers, privacy wording, visual check, TalkBack pass (R9), reviewers, going public and publishing
- Owner decision: privacy wording and the new screens' captures approved (R6 AC2, settings/R6 AC3); trademark registers checked by the owner (R1 AC1); new commits may keep `user.name` "Ramon"; README credits Setout · session 2026-12-18
- Owner decision: license Apache-2.0 instead of MIT, with a `NOTICE` (R10, settings/R6) · session 2026-12-18
- After merging `main` (034, Setout v0.3.1) and the license change: check OK; `tools/e2e.sh --benchmark` → 24 tests OK on API 36 and on API 29; `release-test.sh --built` passes
- settings/R6 AC3: captures redone with the Apache-2.0 text, es/en, light/dark, no clipping
- README: logo, keyboard captures (`docs/images/`, emulator) and a short Spanish section, at the owner's request · session 2026-12-18
- Review ui: CONCERNS · About, license and privacy follow the design system, no clipping; a 200% text capture of the privacy page is missing
- Review performance: PASS · release APK 3.9 MB, limit enforced; 016 should size against `release`, since `benchmark` keeps more classes
- Review ops: CONCERNS, fixed · a publish that failed after tagging couldn't be run again; an empty certificate SHA-256 could reach the notes
- Review security: FAIL · Docker Compose loads `.env` itself and can print parts of a password with `$` or quotes. Open: where the signing values live (owner)
- Security concerns fixed: Gradle no longer runs in the container that has the keystore; git and gh don't get the passwords; a keystore inside the repo is rejected; `.p12`/`.pfx` ignored; threat model updated
- R8 AC4, repeated over every PR ref (315 commits) and PR text: gitleaks and home paths clean; one merge commit that isn't on `main` (in PR #35's history) has the owner's personal email as its author. Open (owner), before going public
- Owner decision: captures with the Apache-2.0 text approved at 100% text size, so no 200% capture (settings/R6 AC3); README's Setout credit gets a one-line description · session 2026-12-18
- Owner decision: signing values live in a file outside the repo and `.env` has only its path (R3), because Compose also reads `.env` and can print them · session 2026-12-18
- Owner decision: v0.1.0 is published from a new repo created from `main`, so PR #35's old commit stays private; done last, right before going public, after the owner goes through it (R8) · session 2026-12-18
- Security review (second, whole diff): CONCERNS, the FAIL is fixed, no exploitable problem · fixed: the script stops if the build changed the repo, and finds passwords in `.env` however they're written; the remaining limit is in `docs/security.md`
- Signing rehearsal with a throwaway 4096-bit key and a password with `$`, quotes and spaces: APK of 3.9 MB, every check passes, nothing of the password in the log
- Review testing: PASS · breaking the version code (R4 AC1) and the HEAD = `origin/main` guard (R4 AC4) fails their tests; every `test:` target exists; tree restored and clean
- R2 AC1, R3 AC2 with the project key (2026-12-18): `tools/release.sh v0.1.0` → every check passes, APK 3.9 MB (3,865,601 bytes); `apksigner verify`: v2 and v3, one signer, `CN=acdc14`, RSA 4096, valid until 2056-12-11, certificate SHA-256 `93821120ca4c854e5ad34656cc0d6474b9545f9f06f291e0f177eed3469fa52b` (now in the README, R8). The APK SHA-256 goes in the release notes when it's built for publishing
- R9 AC1 (2026-12-18): the owner did the TalkBack pass on their phone, no problems reported. No Accessibility Scanner result
- Escaped defect, found in the owner's settings captures: two text pairs below 4.5:1, not covered by `ContrastTest`: secondary text on popup surface in Lino dark (dialog options, 4.29) and accent on app background in Slate light (section titles, 4.29)
- Owner decision: ship v0.1.0 without fixing them; the fix and the Accessibility Scanner pass (R9) go in a later beta (`decisions.md`, Exceptions) · session 2026-12-18
- Owner decision: new repo with `main`'s full history, rewritten before going public to drop personal details (`decisions.md`, Exceptions); made public by the main session with the owner's OK · session 2026-12-18
- R8 AC1, AC3, R7 AC1 (2026-12-18): repo public; protection on `main`: `check` and `approval` required, PRs only, admins included, no force-push or deletion; private vulnerability reporting `{"enabled":true}`; `decisions.md` updated
- R8 AC4, on a fresh clone of the public repo: 46 commits, only `main`, no personal email, home paths or secrets
- R5 AC3 (2026-12-18): https://github.com/acdc14/lino-keyboard/releases/tag/v0.1.0, pre-release with the APK, its `.sha256`, the mapping file and the notes; published by the main session with the owner's OK
- R8 AC2: anonymous download → 200, same bytes as the local build, SHA-256 `2e5eabada0dc986ac9e00165fa1ec96ffcec1156e8ec557bbfdc558f1469d41e`, signed with the project key
- R5 AC4: the owner installed the APK from the release on their phone, everything works (owner's word, no capture) · session 2026-12-18
