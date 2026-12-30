# 075 Gradle dependency checksums · project · S

Goal: A Gradle dependency or plugin whose file isn't the one recorded in the repo stops the build.
Depends on: project/R1, R2, R8 (001, 017)
Out of scope: checking the authors' signatures; new or updated dependencies; the downloads already pinned in the `Dockerfile`; reproducible builds.
Verify: any

Gap, found in an audit of `main`; 017 left it as a change of its own. Lockfiles pin the versions, not the files. There is no `gradle/verification-metadata.xml`, so a file replaced in a repository under the same version would be used. project/R1 says that every download is verified with a pinned SHA-256; its list is the toolchain, so the dependencies' case was never stated. `docs/security.md` names a compromised dependency as an attacker, and Gradle builds what is then signed.

## Requirements

MODIFIED project/R1: adds "Every file Gradle downloads for the project (libraries, plugins, their metadata, Robolectric's Android runtime) is verified against a SHA-256 recorded in the repo; one that is missing or different stops the build." Rest unchanged.
- AC1 to AC3 unchanged.
- AC4 The check from empty dependency volumes → passes with verification on · test: tools/check.sh (Gradle dependency verification, strict)
- AC5 The metadata file → verification on for metadata too, only SHA-256, no artifact or group trusted without a checksum; removed or loosened → fails naming it; fails on the parent commit · test: tools/test/dependency-verification-test.sh "verification stays strict"
- AC6 One recorded checksum changed on purpose → the build stops and names the file · manual: Verify log, in Result

MODIFIED project/R8: "Lockfiles regenerated and committed" becomes "Lockfiles and checksums regenerated and committed". ACs unchanged.

## Security
- Trust on first use: the first checksums are of what the repositories serve that day. The build writes them from empty volumes, and a sample is compared with the checksums the repositories publish.
- It doesn't stop a new version that is malicious from the start: updates stay a reviewed PR.
- `docs/security.md`, Controls: "dependencies are locked" becomes "locked and verified by checksum".

## Lenses
security ✓ supply chain · ui ✗ · data ✗ · performance ✗ build only · ops ✓ build and CI · testing ✓

## Assumptions
- Worth its upkeep? → recommended. Cost: a large generated file and one more flag (`--write-verification-metadata sha256`) in the project's command for dependency updates, about once a month. Alternative: not doing it, and saying in `security.md` that only versions are pinned.
- SHA-256 only, no signatures → many artifacts aren't signed, and keys need care of their own.
- Old entries → the file is generated again whole at each maintenance review, so it doesn't only grow.
- Files for other systems (`aapt2`) → only Linux, where the container builds. Android Studio's sources and javadoc aren't recorded and may ask for it on the host: noted for whoever hits it.
- `CLAUDE.md`'s command for dependencies gets the flag in this change.
- AC6 is by hand, like project/R1 AC2: breaking a real download in each check would be slow.
- ops: rollback → remove the file. CI → no new job.
- testing: Verify scenario → the check from empty volumes, then AC6.

## Plan
1. `gradle/verification-metadata.xml`, written by Gradle from an empty volume with every build the project makes (check, E2E, benchmark, release).
2. `tools/test/dependency-verification-test.sh`, run by `tools/check.sh`: the file stays strict, and nothing turns verification off.
3. The dependency command in `CLAUDE.md` and Controls in `docs/security.md`.
- Tests: AC4 `tools/check.sh`; AC5 the new script; AC6 by hand.
- Risks: an artifact only some build downloads would stop that build: the message names it, and the command in `CLAUDE.md` adds it.

## Result
- Approved: in session, 2026-12-28
- Spec recheck: 2026-12-30 · still right
- Sample: 14 files against what the repositories publish: 13 match (6 by SHA-256, 7 by SHA-1 of the same download), 1 couldn't be compared, as it has another name in the repository
- Verify: AC4, the whole check from an empty volume with verification on → passes · AC6, one digit of kotlin-stdlib's checksum changed → `assembleDebug` stops: "One artifact failed verification: kotlin-stdlib-2.2.0.jar (org.jetbrains.kotlin:kotlin-stdlib:2.2.0)"; put back afterwards
- Security review: 2026-12-30 · the whole diff, following the checklist of `/security-review` by hand (the skill only sees the diff of its own folder) · no findings
- security CONCERNS → fixed: the guard also notices `disableDependencyVerification()`, values in any case, the short options and builds that write checksums; the command in `CLAUDE.md` says that a changed checksum of an unchanged version is an alarm; the cache volume's limit is in `docs/security.md`
- ops CONCERNS → fixed: the command asks for an empty volume when the file is written again. Rollback also removes the guard's line from `tools/check.sh`
- testing PASS · AC5: metadata check turned off, one checksum deleted, and two of the script's own checks disabled → "verification stays strict" fails each time
- Outside the scope: `tools/docker/e2e-device.sh` read a pass as a failure now and then (seen in this PR, 78 tests OK); the same fix is in 068
