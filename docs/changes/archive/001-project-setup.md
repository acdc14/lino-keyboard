# 001 Project setup · project · M

Goal: A pinned, containerized Android toolchain and an empty Lino IME that builds, registers on the emulator and passes the check and E2E in CI.
Depends on: none
Out of scope: keyboard drawing and typing (003, 004), theme (002), settings screen and launcher activity (008), release signing and R8 (015).
Verify: local (needs: KVM emulator)

## Requirements
ADDED project/R1 Toolchain in Docker with pinned versions: JDK, Android cmdline-tools, SDK platform, build-tools, platform-tools, emulator and system image, Gradle wrapper. Every download is verified with a pinned SHA-256 (Gradle: `distributionSha256Sum`). Containers run as the host UID; Gradle and SDK caches live in named volumes.
- AC1 Clean runner with empty volumes → `.setout/run-check.sh --e2e` builds the images and passes · test: .github/workflows/check.yml "check" and .github/workflows/e2e.yml "e2e" (on demand, `e2e` label)
- AC2 A pinned checksum that doesn't match the download → the image build fails · manual: Verify log with a deliberately wrong checksum, in Result
- AC3 Files written by the container (build outputs) → owned by the host user · manual: `ls -ln` output after a build, in Result

ADDED project/R2 Kotlin app skeleton: single `app` module, application id `io.github.acdc14.lino`, minSdk 29, compileSdk and targetSdk at Play's current requirement for new apps (API 36), Gradle version catalog, dependency locking in strict mode for every configuration. An `InputMethodService` registered with `BIND_INPUT_METHOD` and an input method XML; it shows an empty view until 003. The product name lives in one string resource (`APP_NAME`) only. Placeholder adaptive launcher icon (no brand, `decisions.md`).
- AC1 The merged manifest of debug and release → declares the IME service, protected by `android.permission.BIND_INPUT_METHOD` · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "ime service requires BIND_INPUT_METHOD"
- AC2 The merged manifest (libraries included) → requests no `INTERNET` and no `ACCESS_NETWORK_STATE` permission · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "requests no network permissions"
- AC3 Manifest → `allowBackup="false"` and data extraction rules that exclude every domain from cloud backup and device transfer · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "excludes app data from backups and device transfer"
- AC4 A dependency resolved with a version not in the lockfile → the build fails · test: tools/check.sh (Gradle `LockMode.STRICT`)
- AC5 Service created under Robolectric → `onCreateInputView` returns a view without crashing · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LinoInputMethodServiceTest.kt "creates input view"

ADDED project/R3 One check command, `tools/check.sh`, in the app container: Android Lint (warnings as errors, no baseline), ktlint format check, unit tests (JUnit + Robolectric, parallel forks), and the two gitleaks scans from the skeleton (staged changes, history). Any failure fails the check.
- AC1 Skeleton → check passes · test: tools/check.sh
- AC2 A ktlint violation, a Lint error and a failing test, each in turn → the check fails and the pre-commit hook blocks the commit · manual: Verify log of the three runs, in Result

ADDED project/R4 E2E harness: compose service `emulator` (pinned system image, `/dev/kvm` device, `group_add` kvm, headless), a debug-only test host activity with text fields per input type (text, number, phone, email, URL, password), UiAutomator tests in `androidTest`, and `tools/e2e.sh` (host, `docker compose`): boots the emulator, waits for boot with a timeout (no fixed sleeps), installs the app and test APKs, enables and selects the Lino IME, runs the tests, tears down, exits non-zero on failure. Reference AVD: x86_64, API 36, 360 dp wide (1080 px at 480 dpi).
- AC1 `tools/e2e.sh` on a host with KVM → Lino is listed by `ime list -s`, enabled and selected · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/ImeRegistrationE2ETest.kt "linoCanBeEnabledAndSelected"
- AC2 Host without `/dev/kvm` → `tools/e2e.sh` exits non-zero with a message naming `/dev/kvm` · manual: Verify log, in Result
- AC3 Test host activity → present in debug builds only, absent from the release manifest · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "release has no test host activity"

ADDED project/R5 Localization base: strings in `values/` (en, default) and `values-es/`; keys `SCREAMING_SNAKE` with an area prefix (`ui-ux.md`); Lint `MissingTranslation` as error.
- AC1 Every string key → exists in every supported language · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC2 A Kotlin string literal with a letter outside ASCII → test fails · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "no user-facing literals in code"

ADDED project/R6 `.gitignore` from the `github/gitignore` Android template plus the skeleton's lines (`.env`, `.evidence/`, keystores `*.jks` `*.keystore`).
- AC1 After a full check and E2E run → `git status --porcelain` is empty · manual: Verify log, in Result

## Security
- No `INTERNET` permission, tested on the merged manifest: a compromised library can't send keystrokes off the device.
- App data excluded from system backups and device-to-device transfer from day one (later stores inherit it).
- Dependencies: only the stack in `decisions.md` (Kotlin, AndroidX core, JUnit, Robolectric, UiAutomator, ktlint, Android Lint); exact versions and licenses listed in the PR for the user's approval; all MIT-compatible (Apache-2.0, MIT, EPL for JUnit test-only).
- Every downloaded binary verified by checksum; Gradle wrapper checksum pinned; lockfiles committed.
- Keystores and `.env` ignored; gitleaks scans staged changes and history.

## Lenses
security ✓ permissions, backups, new dependencies · ui ✗ no screens (only the IME name in system settings) · data ✗ · performance ✗ budgets measured from 003 · ops ✓ toolchain, scripts, CI · testing ✓

## Assumptions
- testing: critical flows for E2E → the four in `product.md` Quality, mapped to 003/006 (type, switch language), 007 with 011 and 013 (field layouts; password: no suggestions, no learning), 009 (emoji), 008 (settings and themes persist).
- testing: reference device → AVD x86_64 API 36 at 360 dp width; an API 29 AVD is pinned too and used in 015's release pass.
- testing: project R3 AC2, R4 AC2, R6 AC1 and R1 AC2–3 are checks on the tooling itself; they're verified once by running them (Init step 9), with the log in Result.
- security: new dependencies → the stack in `decisions.md`, approved with this spec; versions in the PR.
- ops: configuration variables → none in 001 (`.env.example` created empty for 015).
- targetSdk 36 → Play's requirement for new apps as of 2026-12; re-checked in 015.

## Plan
1. `Dockerfile`, `compose.yaml` (`app`, `emulator`), entrypoint with `setpriv`, named volumes for Gradle and SDK.
2. Gradle wrapper, `settings.gradle.kts`, `gradle/libs.versions.toml`, locking, `app/` skeleton, manifest, input method XML, backup rules, placeholder icon, strings en/es.
3. `tools/check.sh`, `tools/e2e.sh`, `app/lint.xml`, ktlint config.
4. Tests: `ManifestTest`, `LinoInputMethodServiceTest`, `StringsTest`, `ImeRegistrationE2ETest`.
- Risks: the managed CI job has a 20 min timeout and no layer cache; Docker build + Gradle + emulator boot may not fit (then a `TODO(upstream)` and an upstream PR for cache or timeout). KVM on GitHub runners needs the kvm group id passed into compose (`tools/e2e.sh` reads it from `/dev/kvm`).

## Result
- Check: `.setout/run-check.sh` → pass (local and CI `check`, 3m51s on an empty runner).
- E2E: `tools/e2e.sh` → `OK (1 test)` locally (~1 min) and in CI `e2e` (6m41s, empty volumes, AVD 559 MB on tmpfs); run once in CI via the `e2e` label (R1 AC1).
- Verify:
  - R1 AC2: KTLINT_SHA256 set to zeros → image build fails with `checksum mismatch` (`.evidence/001/r1-ac2.log`).
  - R1 AC3: `ls -ln app/build/outputs/apk/debug` → owner 1000:1001 = host uid:gid.
  - R3 AC2: ktlint `no-multi-spaces`, Lint `ShowToast` and a failing test, each in turn → `RUN-CHECK FAILED`, commit blocked (`.evidence/001/r3-ac2.log`).
  - R4 AC2: `/dev/kvm` missing → exit 1, message names `/dev/kvm`.
  - R6 AC1: after check and E2E, `git status --porcelain` empty.
- Deviations: E2E test methods are camelCase (D8 rejects spaces in method names below API 30); reference AVD uses the AOSP `default` image (no Google services needed; fits the CI disk); its data dir is a tmpfs (the emulator checks free space for a 6 GB partition but writes ~560 MB).
- Security review: 0 findings (`/security-review`); notes: lockfiles pin versions, not checksums (`verification-metadata.xml` not adopted); release minification lands in 015/016.
- Reviews:
  - security CONCERNS → fixed: wrapper jar checked against Gradle's published SHA-256 in `tools/check.sh`; entrypoint refuses a root-owned repo (verified, exit 1); buildscript locking STRICT. apt packages unversioned on the digest-pinned base: accepted (signed repos).
  - testing PASS: check and E2E pass; mutations (IME permission, backup rule, INTERNET permission, non-ASCII literal, extra es key) each fail their test.
  - ops CONCERNS → fixed: timeouts on APK build, install and instrumentation; R1 AC1 test target names `check.yml` and `e2e.yml`. apt versions: accepted, as above.
