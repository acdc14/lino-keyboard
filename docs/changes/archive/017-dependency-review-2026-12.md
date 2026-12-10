# 017 Dependency review 2026-12 · project · M

Goal: Scan the Gradle lockfiles for known vulnerabilities with the pinned osv-scanner, then bring every pin to its latest patch or minor release within its current major.
Depends on: project/R1, project/R2, project/R3, project/R4 (001)
Out of scope: major updates (JDK 21→25, a new compileSdk/targetSdk level, Kotlin 3, AGP 10, Gradle 10, JUnit 5…): each is listed in Result and gets its own change; new dependencies; the managed CI workflows and their action pins (`.github/workflows/`, updated by Setout sync); app code changes beyond what an update forces (deprecations that break the build); libraries that 002–016 will add (they enter at their latest version when built).
Verify: local (needs: `/dev/kvm` for `tools/e2e.sh`, network for osv-scanner)

## Requirements
ADDED project/R7 Dependency audit script `tools/osv-scan.sh` (host, `set -euo pipefail`): runs the official `ghcr.io/google/osv-scanner` image pinned by digest, as the host UID, on the tracked `gradle.lockfile`s (`git ls-files`, excluding `tools/test/`), or on the lockfile paths given as arguments. Exits non-zero when a vulnerability is found or a lockfile is missing, and prints package, version and advisory id.
- AC1 Repo lockfiles with no known vulnerabilities → exits 0 and lists each scanned lockfile · test: tools/test/osv-scan-test.sh "clean lockfiles pass"
- AC2 Fixture `tools/test/osv/gradle.lockfile` pinning `org.apache.logging.log4j:log4j-core:2.14.1` → exits non-zero and names `GHSA-jfh8-c2jp-5v3q` · test: tools/test/osv-scan-test.sh "known vulnerability fails"
- AC3 A lockfile path that doesn't exist → exits non-zero naming the path · test: tools/test/osv-scan-test.sh "missing lockfile fails"
- AC4 Image reference → pinned by `@sha256:` digest, not a tag alone · test: tools/test/osv-scan-test.sh "image pinned by digest"

ADDED project/R8 Dependencies current and without known vulnerabilities: every pin (version catalog `gradle/libs.versions.toml`, Gradle wrapper with `distributionSha256Sum` and the wrapper jar checksum in `tools/check.sh`, the `Dockerfile` base image digest, gitleaks, ktlint, SDK platform, build-tools, platform-tools, emulator and system image with their SHA-256) is at its latest patch or minor release within its current major at the review date. Reviewed monthly with `tools/osv-scan.sh` (`code.md`, Dependencies). Lockfiles regenerated and committed.
- AC1 After the updates → `tools/osv-scan.sh` exits 0, or each remaining finding is in Result with its reason (no fix within the major → filed as its own change; not in a used code path → stated) · test: tools/osv-scan.sh
- AC2 Clean runner with empty volumes → image build (every pinned checksum verified) and full check pass · test: .github/workflows/check.yml "check"
- AC3 Updated libraries → the merged manifest still requests no `INTERNET` or `ACCESS_NETWORK_STATE` · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "requests no network permissions"
- AC4 Updated emulator, system image and Gradle → Lino is enabled and selected on the reference AVD · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/ImeRegistrationE2ETest.kt "linoCanBeEnabledAndSelected" (via `tools/e2e.sh`)
- AC5 Every available major update found → listed in Result with current and new version · manual: Result list "Majors"

## Security
- No new dependency; osv-scanner is method-pinned tooling (pre-approved), run in Docker by digest, only on lockfiles (no source code leaves the machine).
- Every new download keeps a publisher SHA-256 (project/R1); a checksum is never copied from a third-party mirror.
- A compromised library still can't exfiltrate: no `INTERNET` (AC3, `docs/security.md`).
- A critical vulnerability in a used code path that needs a major update is fixed right away in its own change, not deferred to next month.

## Lenses
security ✓ dependency updates, vulnerability scan · ui ✗ · data ✗ no persistence or schema touched · performance ✗ only test and build-time libraries in the APK today; APK size checked by 016 · ops ✗ no deploy, config or release · testing ✓

## Assumptions
- security: New dependency? → none; only version bumps of existing pins and the pre-approved osv-scanner image.
- security: New external call? → none in the app; osv-scanner needs network for its database (tooling, host only).
- testing: Test level per AC? → script test for R7, existing check, manifest and E2E tests for R8; only the majors list is manual.
- testing: Test data? → the R7 fixture lockfile pins a public, known-vulnerable version; no real data.
- `tools/osv-scan.sh` is not part of `tools/check.sh` (needs Docker and network, the check runs in the app container offline); it runs in Verify of each monthly review.
- Later monthly reviews verify project/R7 and R8 without a requirements delta (no new ids per month).
- "Latest within the major" for SDK packages means the latest revision of the same API level (platform 36, build-tools 36.x, system image 36).
- 002–016 are approved but unbuilt; their branches rebase on this change's lockfiles.

## Plan
1. `tools/osv-scan.sh`, `tools/test/osv-scan-test.sh`, fixture `tools/test/osv/gradle.lockfile` (R7). Run it on `main`'s lockfiles first; record the findings.
2. `gradle/libs.versions.toml`: patch/minor bumps (AGP, Kotlin, Robolectric and android-all, AndroidX Test, UiAutomator).
3. `gradle/wrapper/gradle-wrapper.properties` (+ `distributionSha256Sum`), wrapper jar and its checksum in `tools/check.sh`.
4. `Dockerfile`: temurin `21-jdk-noble` digest, gitleaks, ktlint, SDK zips and SHA-256s.
5. Regenerate locks (`--write-locks` command in `CLAUDE.md`); update the stack line in `CLAUDE.md` if a minor changed.
6. Check, `tools/e2e.sh`, `tools/osv-scan.sh` again.
- Tests: R7 AC1–AC4 in `tools/test/osv-scan-test.sh`; R8 AC2–AC4 existing tests.
- Risks: AGP/Kotlin minors can add Lint checks that fail the warnings-as-errors check (fix in scope if small, else hold that bump and list it); conflicts with 002+ branches on the catalog and lockfiles.

## Result
- R7: `tools/osv-scan.sh` (osv-scanner v2.7.1 by digest) and `tools/test/osv-scan-test.sh`: 4/4 pass (clean lockfiles, log4j fixture → GHSA-jfh8-c2jp-5v3q, missing path, digest pin).
- First scan on `main`: 13 findings in 11 packages (2 critical, 6 high, 5 medium), all build-tool transitives of AGP 9.5.3 and Lint (`classpath`, `androidLintTool`): bouncycastle 1.80.2, guava 33.4.0, commons-lang3 3.16.0, httpclient 4.5.6, jose4j 0.9.5, jdom2 2.0.6. None in the APK.
- Fix: dependency constraints within each major (root `buildscript` classpath and `androidLintTool`, list in `build.gradle.kts`): bouncycastle 1.87, guava 33.8.0-jre, commons-lang3 3.22.0, httpclient 4.5.14, jose4j 0.9.7, jdom2 2.0.6.1. Rescan: 0 findings. Drop an entry once AGP resolves that version on its own.
- Pins already latest within their major on 2026-12-09: AGP 9.5.3, Kotlin 2.5.0, JUnit 4.13.2, Robolectric 4.18.1 (android-all 16), AndroidX Test 1.7.0 / ext 1.3.0, UiAutomator 2.4.1, Gradle 9.9.3, temurin 21-jdk-noble digest (21.0.13.1), gitleaks 8.30.1, SDK platform 36 r02, build-tools 36.1.0, platform-tools 37.0.3, emulator 16970787, system image 36 r02 (newer emulator/platform-tools only on dev channel).
- Check OK (pre-commit); `tools/e2e.sh` OK (1 test); manifest test still passes (no network permissions).
- Majors (each its own change): ktlint 1.8.0 → 2.0.0; JDK 21 → 25 (temurin 25-jdk-noble); compileSdk/targetSdk 36 → 37 (platform 37 stable; Compose BOM ≥ 2026.08 and compose-ui ≥ 1.12 need compileSdk 37, see 002); JUnit 4 → 5/6 (Robolectric runs on JUnit 4). No AGP 10, Kotlin 3 or Gradle 10 release yet.
- Security review: `/security-review` on the branch diff, no findings (script uses quoted arrays, read-only mount, host UID, digest-pinned image; lockfile changes limited to `classpath` and `androidLintTool`, nothing new in the APK).
- Review:
  - security CONCERNS → resolved: missing `/security-review` line (added above). Background, not in scope: no Gradle dependency verification metadata (`gradle/verification-metadata.xml`); proposed as its own change.
  - testing PASS: R7 AC1–AC4 real tests, all pass; 2 mutations (swallowed exit code, skipped missing-file check) caught. R8 AC2–AC4 rely on CI, `ManifestTest` and `tools/e2e.sh` (run OK above).
