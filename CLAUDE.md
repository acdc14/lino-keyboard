# Lino Keyboard

A lightweight, zero-telemetry Android keyboard (IME) for typing in Spanish and English.

Setout method (managed copy, never edit here; changes go upstream): @.setout/method/rules/core.md
Managed files (the check fails if edited): listed in `.setout/setout.lock`. Usage: `.setout/README.md`.

- Product: `docs/product.md` · status and plan: `docs/roadmap.md` · changes: `docs/changes/`
- Lenses: `.setout/method/lenses/` · formats: `.setout/method/formats/`
- Stack: Kotlin 2.5, AGP 9.5 (built-in Kotlin), Gradle 9.9 with version catalog and strict dependency locking, JDK 21; Android minSdk 29, compile/target 36. Custom Canvas keyboard view; Jetpack Compose Material 3 (settings, 008); own JSON preferences store (`prefs/PrefsStore`, decisions.md); Room. Versions pinned in `Dockerfile` and `gradle/libs.versions.toml`.
- License: Apache-2.0
- Merge: auto · method: squash (`process.md`, Merge)
- Design (UI projects): `docs/design-system.md`; visual reference `docs/design/` (images from `guide.html`, `tools/design-export.sh`)
- Check (pre-commit and CI), from the host: `.setout/run-check.sh` (runs `tools/check.sh` in the container)
- Vulnerabilities, monthly, from the host: `tools/test/osv-scan-test.sh` (the scan still finds a known one), then `tools/osv-scan.sh`
- Release: `docs/release.md` · order and rules: `.setout/method/rules/release.md`
- Run: `docker compose run --rm app <cmd>`
  - test: `./gradlew testDebugUnitTest testReleaseUnitTest` · lint: `./gradlew lint` and `ktlint "**/*.kt" "**/*.kts" "!**/build/**"` · build: `./gradlew assembleDebug`
  - E2E: `tools/e2e.sh` from the host (builds the APKs, boots the emulator service; needs `/dev/kvm`)
  - New or updated dependency: `./gradlew :app:dependencies buildEnvironment assembleDebug assembleDebugAndroidTest testDebugUnitTest testReleaseUnitTest lint --write-locks --write-verification-metadata sha256`, then the same with `-Plino.testBuildType=benchmark assembleRelease assembleBenchmark assembleBenchmarkAndroidTest`; commit the lockfiles and `gradle/verification-metadata.xml`. At a maintenance review, delete that file first, so old entries go, and run it on an empty cache volume (with a warm one Gradle leaves files out). A changed checksum for a version that didn't change is an alarm, not an update.

## Project-specific conventions
- No `INTERNET` permission, ever: the manifest test enforces it. Nothing typed is stored or logged; only opt-in learned words are persisted. Clipboard history, opt-in, is kept in memory only.
- App id `io.github.acdc14.lino`. Keep the product name in one config value and the translation files (release.md).
- UI languages: en (fallback) and es. Keyboard layouts are data: adding a language needs no code changes.
- Verify runs locally on the Docker emulator (KVM); cloud sessions build and test, then leave changes in `verify`.
