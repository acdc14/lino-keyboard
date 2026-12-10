# Lino Keyboard

A lightweight, zero-telemetry Android keyboard (IME) for typing in Spanish and English.

Setout method (managed copy, never edit here; changes go upstream): @.setout/method/rules/core.md
Managed files (the check fails if edited): listed in `.setout/setout.lock`. Usage: `.setout/README.md`.

- Product: `docs/product.md` · status and plan: `docs/roadmap.md` · changes: `docs/changes/`
- Lenses: `.setout/method/lenses/` · formats: `.setout/method/formats/`
- Stack: Kotlin, custom Canvas keyboard view, Jetpack Compose Material 3 (settings), DataStore, Room, Gradle with version catalog and dependency locking; Android minSdk 29. Exact versions pinned in `Dockerfile` and `gradle/libs.versions.toml` (001).
- License: MIT
- Design (UI projects): `docs/design-system.md`
- Check (pre-commit and CI), from the host: `.setout/run-check.sh` (runs `tools/check.sh` in the container)
- Run: `docker compose run --rm app <cmd>`
  - test: `./gradlew test` · lint: `./gradlew lint ktlintCheck` · build: `./gradlew assembleDebug` (final commands set in 001)
  - E2E: `tools/e2e.sh` (emulator service, needs `/dev/kvm`)

## Owner
- Profile: `.setout/profile.md`

## Project-specific conventions
- No `INTERNET` permission, ever: the manifest test enforces it. Nothing typed is stored or logged; only opt-in learned words are persisted.
- App id `io.github.acdc14.lino`. Keep the product name in one config value and the translation files (release.md).
- UI languages: en (fallback) and es. Keyboard layouts are data: adding a language needs no code changes.
- Verify runs locally on the Docker emulator (KVM); cloud sessions build and test, then leave changes in `verify`.
