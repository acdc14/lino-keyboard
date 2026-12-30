# 074 Release safeguards · project, release · S

Goal: A permission or an exported component nobody approved, or an APK signed with another key, stops the check or the release by itself.
Depends on: project/R2 (001), release/R2, R3, R5, R11 (015, 038)
Out of scope: checksums of the Gradle dependencies (075); changing any permission, component or key; key rotation; a new release.
Verify: any

Gap, found in an audit of `main`. Read in the code:
- `ManifestTest` and `tools/release/check-apk.sh` reject two permissions by name, `INTERNET` and `ACCESS_NETWORK_STATE`. Any other one, or a component exported by a library, gets through.
- `tools/release.sh` prints the certificate's SHA-256 in the notes and never compares it. An APK signed with another key would be tagged and published, and wouldn't install over the previous one. Today the comparison is by hand (release/R11 AC2).

What the merged release manifest has today, which becomes the allowed list:

| Kind | Allowed |
|---|---|
| Permissions requested | `android.permission.VIBRATE`; `<app id>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (added by androidx.core, private to the app) |
| Exported components | `SettingsActivity`; `LinoInputMethodService` (needs `BIND_INPUT_METHOD`); `androidx.profileinstaller.ProfileInstallReceiver` (needs `android.permission.DUMP`) |

## Requirements

MODIFIED project/R2: adds "The merged manifest requests exactly the permissions, and exports exactly the components, each with its protecting permission, of a list in the repo. Debug builds may add only the theme gallery." Rest unchanged.
- AC1 to AC5 unchanged.
- AC6 Merged manifest of debug and release → permissions and exported components equal the list, and the failure names what is extra or missing · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "only the allowed permissions and exported components"

MODIFIED release/R2: "no `INTERNET` or `ACCESS_NETWORK_STATE` permission" becomes "exactly the permissions and exported components of project/R2's list". Rest unchanged.
- AC1 to AC4 unchanged.
- AC5 Fixture APKs: one with an extra permission (not a network one), one with an extra exported activity, one with the receiver exported without its permission → each fails naming it; one with the list → passes; the first three pass on the parent commit · test: tools/test/release-test.sh "release checks reject unlisted permissions and exports"

MODIFIED release/R3 Signing: adds "The SHA-256 of the release certificate is pinned in the repo, equal to the one in the README. `tools/release.sh` stops before writing the notes or tagging when the APK's differs, and names both." Rest unchanged.
- AC1 and AC2 unchanged.
- AC3 Fake build whose certificate isn't the pinned one, with and without `--publish` → exits naming both, no tag, no push, no `gh` call; the pinned one → goes on; fails on the parent commit · test: tools/test/release-test.sh "another certificate is never published"
- AC4 The pinned value missing or malformed → the script stops before building; README with another value → the test fails · test: tools/test/release-test.sh "the pinned certificate is valid and in the README"

release/R11 AC2 stays as the check on the two real APKs.

## Security
- A library update can add a permission or an exported component without anyone seeing it: now it is a visible edit to the list, in a PR.
- The certificate's SHA-256 is public (README, release notes); no secret is added.
- `docs/security.md`, Controls: "The settings screen is the only exported activity" gains the service and the receiver, and Signing gains the comparison.

## Lenses
security ✓ permissions, exported components, signing · ui ✗ · data ✗ · performance ✗ · ops ✓ the release script · testing ✓

## Assumptions
- An exact list, not a longer list of forbidden names → a new entry always needs a decision. Cost: an androidx update may need a one-line edit.
- One list for the test and the script, or two kept equal by a test → decided in the Plan.
- The `benchmark` build isn't distributed: its test host is allowed only there.
- If the key ever has to change, the pinned value changes in a PR of its own.
- ops: rollback → none needed: nothing is published when a check fails. Configuration → none new.
- testing: levels → JVM test and the script's own tests, with fixture APKs and a fake `gh`.
- testing: Verify scenario → `check-apk.sh` on the published v0.4.0 APK → passes with the pinned certificate; no release is made.

## Plan
1. One list, `tools/release/allowed-manifest.txt`, read by `ManifestTest` (merged manifest, debug and release) and by `check-apk.sh` (the APK's own manifest).
2. `tools/release/certificate.sha256`: `release.sh` validates it before building and compares it after signing, before the notes and the tag.
3. `docs/security.md`, Controls.
- Tests: AC6 `ManifestTest`; release/R2 AC5, R3 AC3 and AC4 `tools/test/release-test.sh`.
- Risks: an androidx update that adds an entry stops the check until the list is edited (wanted); the manifest is parsed from `aapt2 dump xmltree`, by resource id, so a stripped attribute name doesn't hide anything.

## Result
- Approved: in session, 2026-12-28
- Spec recheck: 2026-12-30 · still right
- Regression: with the scripts of before, the three new script tests fail (an unlisted permission or export is accepted; an APK with another certificate is published)
- Verify: `check-apk.sh` on the published v0.4.0 APK → accepted, its certificate is the pinned one; no release made
- Security review: 2026-12-30 · the whole diff, following the checklist of `/security-review` by hand (the skill only sees the diff of its own folder), again after the fixes below · no findings
- Review: security CONCERNS · nothing unlisted gets past both checks and the pin holds · fixed, with fixtures: a provider's read and write permissions are compared, a component exported only by its intent filter counts, a failed comparison stops the script
- Review: ops PASS · the pin is validated before the build and compared before the notes, the tag, the push and `gh`, resumed publish included
- Review: testing PASS · broke project/R2 AC6 (a debug activity exported) and release/R3 AC3 (no comparison), each caught by its test
