# Release

## Versions

- Every project tags its versions with SemVer: `vX.Y.Z`.
- Android: `versionCode` goes up on every build that leaves the machine.
- Release notes go in the GitHub release and in the release change's Result.

## Releasing a version

The project's own steps (commands, files, signing, store) are in its `docs/release.md` (`../formats/release.md`): follow it, not the previous release. The order for any project:

1. **Change:** a release is a change of its own, capability `release` (`# NNN <title> · release · S`), whose Depends on names the changes it ships. No product code: a defect found on the way gets its own change.
2. **Prepare:** raise the version (kept in one place), write the notes (what changed for the user, what may surprise, how to update), fix the README and docs that fell behind, build what will be published and try it, also as an update over the previous version when users keep data.
3. **E2E, required:** it passes on the PR's last commit before the merge. In CI, add the label `e2e` last, with the PR otherwise ready: from then on every push runs it again. With `SETOUT_E2E` `local`, run it on that commit and record it in Result. A project with no E2E has nothing to run. Only the owner can skip it: they merge the PR themselves and it's recorded in Result.
4. **Merge** as any change (`process.md`). Publishing comes after it, and is the only step that does.
5. **Publish** only with the owner's explicit OK for that version, also with auto-merge: approving the spec or merging isn't that OK. First check that the E2E really ran (`gh pr checks <PR>`: `e2e` is `pass`, not `skipping`); if it didn't, run it on `main` (`gh workflow run setout-e2e.yml`) and don't publish until it passes. Then tag `main`, build from the tag and create the GitHub release.
6. **Check what was published:** download it as a user would and confirm it's what was built. The results go in the archived release change's Result, in a docs-only PR from a branch with the change's name.

A published version is never replaced and its tag never moves: a problem is fixed in a new version.

### The project's `docs/release.md`

- Written in the project's first release change. Later releases follow it, and correct it in the same PR when a step changed.
- A project that already published versions without it: draft it from how they were made (tags, GitHub releases, CI, scripts, earlier release changes), show the owner what the order above has and theirs doesn't, and ask: add what's missing (recommended), keep their way as it is, or use the order above.
- What belongs to one version (its notes, sizes, checksums) goes in its release change, never in `docs/release.md` or the living specs.

## First release

Before a project's first public release (store, registry, public domain):

- Name and brand checks are done for the name the product ships with (trademark search, domain registered). App/bundle IDs and code packages use the project's app id (`<prefix>.<app>`, prefix from the owner profile), recorded at Init in `docs/decisions.md`.
- Until then, keep the name in as few places as possible (one ID/config value, translation files) so a rename stays a find-and-replace. Published IDs can't be renamed.
- Android: AAB for Google Play with Play App Signing; a password-protected release keystore outside the repo, backed up; signatures checked with `apksigner verify`.
