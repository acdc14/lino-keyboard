# Release

## Versions

- Every project tags its versions with SemVer: `vX.Y.Z`.
- Android: `versionCode` goes up on every build that leaves the machine.
- Release notes go in the GitHub release and in the release change's Result.
- The release PR runs the E2E in CI (label `e2e`) unless the project's E2E is `local`.

## First release

Before a project's first public release (store, registry, public domain):

- Name and brand checks are done for the name the product ships with (trademark search, domain registered). App/bundle IDs and code packages use the project's app id (`<prefix>.<app>`, prefix from the owner profile), recorded at Init in `docs/decisions.md`.
- Until then, keep the name in as few places as possible (one ID/config value, translation files) so a rename stays a find-and-replace. Published IDs can't be renamed.
- Android: AAB for Google Play with Play App Signing; a password-protected release keystore outside the repo, backed up; signatures checked with `apksigner verify`.
