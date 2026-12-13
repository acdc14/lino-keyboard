# 015 First release · release · M

Goal: Ship v1.0.0 to Google Play internal testing and GitHub Releases with verified signing, a minified release build, a privacy notice and a TalkBack pass.
Depends on: all requirements of project, theme, typing, editing, languages, field-layouts, settings, emoji, suggestions, autocorrect, learning, gestures (001–014); perf (016); brand (021)
Out of scope: Play production rollout (after the 2 weeks of daily use in product.md's release criteria), open beta track and F-Droid (ideas), automated Play uploads.
Verify: local (needs: KVM emulator, the owner's Play Console and keystore)
Amended: 2026-12-10 by 016 (depends on the performance pass; no performance re-measure here). Needs `spec-approved` again.

## Requirements
ADDED release/R1 Name check: trademark search for "Lino Keyboard" (EUIPO, USPTO, WIPO Global Brand Database) and a Play Store search for confusing names, before anything is published; the result goes in `decisions.md`. A conflict stops the release and goes to the owner. The name stays in `APP_NAME` and the translation files only.
- AC1 Search results and conclusion → decision row in `decisions.md` · manual: links and date in Result
- AC2 Product name outside string resources and docs → none · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "app name only in resources"

ADDED release/R2 Release build: R8 minification and resource shrinking on, not debuggable, no debug tooling (gallery, timing logs, test host absent), mapping file kept for Play. A script `tools/release.sh` (in the container, `set -euo pipefail`) builds the AAB and APK and fails unless: no `INTERNET` or `ACCESS_NETWORK_STATE` permission (`aapt2 dump`), not debuggable, APK < 10 MB, `apksigner verify` passes.
- AC1 `tools/release.sh` on a release build → all checks pass and it prints the APK size · test: tools/release.sh "release checks"
- AC2 A debuggable build or an `INTERNET` permission fed to the checks → the script fails naming the problem · manual: Verify log, in Result
- AC3 Release build on the emulator (API 36 and API 29 AVDs) → the E2E suite passes against it · test: tools/e2e.sh (release variant)

ADDED release/R3 Signing: Play App Signing for the Play build (upload key); the GitHub APK is signed with the project's own release key. Keystores are password-protected, outside the repo, backed up by the owner; paths and passwords come from `.env` (validated by the script, `.env.example` lists the names only).
- AC1 Missing keystore variable → `tools/release.sh` exits naming it · manual: Verify log, in Result
- AC2 Signed APK → `apksigner verify --print-certs` shows the release certificate · manual: output in Result

ADDED release/R4 Versions: SemVer tag `v1.0.0`; `versionName` from the tag; `versionCode` in `version.properties`, raised by `tools/release.sh` on every build that leaves the machine and checked greater than the last released one. Release notes in the GitHub release and in this change's Result.
- AC1 `versionCode` not greater than the last tag's → script fails · test: tools/release.sh "version code increases"

ADDED release/R5 Distribution: AAB uploaded to Play internal testing (manual upload by the owner in Play Console); signed APK attached to a GitHub release created with `gh release create`.
- AC1 Internal testing install on the owner's phone → Lino works as the system keyboard · manual: Play Console release page and a phone capture in `.evidence/015/`
- AC2 GitHub release `v1.0.0` → APK attached, notes present · manual: release URL in Result

ADDED release/R6 Privacy and store listing: privacy notice (GDPR baseline: what's on the device, no collection, no network, how to delete) in en and es, shown in settings' About and published on GitHub Pages under `acdc14.github.io` as the Play privacy policy URL (the repo goes public at v1.0, owner 2026-12-09); Play data safety form: no data collected or shared; content rating and target audience filled by the owner.
- AC1 Privacy notice keys in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC2 Data safety form submitted as "no data collected" · manual: Play Console capture in `.evidence/015/`
- AC3 Privacy notice reachable at its URL · manual: URL in Result

ADDED release/R7 `SECURITY.md` pointing to GitHub private vulnerability reporting (enabled on the repo) and listing supported versions.
- AC1 File in the repo root and private vulnerability reporting enabled · manual: path and repo setting capture in Result

ADDED release/R8 Public repo: the repo is made public at v1.0 (before the Play listing points to its Pages URL); then `main` gets branch protection (PRs required, CI `check` and `approval` required, no force-push), replacing the private-repo stand-in recorded in `decisions.md`; the GitHub Releases APK is downloadable by anyone.
- AC1 Repo public, branch protection on `main` with the required checks · manual: `gh api repos/acdc14/<repo>/branches/main/protection` output in Result
- AC2 Release APK downloads without signing in · manual: anonymous `curl -I` of the asset URL in Result
- AC3 `decisions.md` row on branch protection updated · manual: path in Result

ADDED release/R9 TalkBack screen-reader pass on the release build: type a sentence, switch language, open emoji and insert one, change a setting, all by TalkBack alone, in es and en; Android Accessibility Scanner on settings with no errors.
- AC1 Walkthrough notes and scanner result · manual: notes in Result, captures in `.evidence/015/`

## Security
- Release minified, not debuggable, no debug tooling (security.md, Mobile); no network permission verified on the shipped artifact.
- Keystores and passwords never in the repo, logs or CI; `.env` gitignored; gitleaks in the check.
- `SECURITY.md` before the first public release (security.md, Per project).
- Before the repo goes public: gitleaks over the full history passes and no personal or machine-specific data is in tracked files.
- Privacy notice and data safety form before the first public release; Claude flags legal questions, the owner signs off.

## Lenses
security ✓ signing, release hardening, privacy notice · ui ✓ privacy notice screen, TalkBack pass · data ✗ · performance ✓ APK budget on the shipped artifact · ops ✓ release script, versions, config variables · testing ✓

## Assumptions
- ops: deploy steps → scripted build, checks and GitHub release; the Play upload stays manual (the first upload of a new app is manual, and automating it needs a service-account secret and a new dependency).
- ops [!] new paid service → only the Play developer account (25 USD one-time, product.md); none else.
- ops: rollback → halt the Play rollout and ship a fix with a higher `versionCode`; the previous GitHub release stays available.
- Signing: Play holds the app signing key (Play App Signing) and the GitHub APK uses the project's own key, so the two channels can't update each other; stated in the release notes.
- performance: targets are measured in 016 on the benchmark build, which uses the release R8 rules; here only `tools/release.sh` checks APK < 10 MB on the shipped artifact.
- targetSdk re-checked against Play's current requirement before upload.

## Plan
1. Name check; decision row.
2. Release build config (R8 rules already proven by 016's benchmark build), `tools/release.sh`, `version.properties`, `.env.example`.
3. Privacy notice strings and About entry; `SECURITY.md`; Play listing and data safety (owner, with Claude's draft text).
4. Make the repo public, enable private vulnerability reporting, Pages and branch protection on `main`; update `decisions.md`.
5. Release E2E run, TalkBack pass; tag, GitHub release, Play internal testing.

## Result
Pending.
