# 066 Stale settings screen · settings · S

Goal: Changing one setting never brings back an older value of another one.
Depends on: settings/R1, R3 (008), settings/R11, R12 (054), clipboard/R2 (059), learning/R1 (026)
Out of scope: avoiding a second settings screen (`launchMode`); refreshing a screen that stays in front while another one changes the store; new rows, texts or settings; version bump and release.
Verify: any

Escaped defect, found in an audit of `main`. Type: bug (008).

Reproduced as a JVM test on `dc77ddc`: clipboard history on, the settings screen in the background, clipboard history turned off in the store (as a second screen would), the first screen resumed, Auto-capitalization tapped → clipboard history is stored as on again. Any setting can come back this way, word learning included.

Cause: `SettingsActivity` loads the settings once, in `onCreate`; `onResume` refreshes only the setup card. `update` hands the whole snapshot to `SettingsRepository.save`, which writes every key that differs from the store. The style screen also opens from that snapshot.

How two screens can exist: settings opened from the launcher, from the system's keyboard settings and from the comma's shortcut (`FLAG_ACTIVITY_NEW_TASK`), with no `launchMode`. This is from Android's documentation, not seen on a device.

## Requirements

MODIFIED settings/R3 Preferences: adds "A change writes only the setting the user changed, over what the store has then. Each time the screen comes back to the front it shows the stored values." Rest unchanged.
- AC1 to AC25 unchanged.
- AC26 Screen in the background, clipboard history turned off and learning set from Automatic to Off in the store, screen resumed → its rows show both off; tap Auto-capitalization → stored, and both stay off; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StaleSettingsTest.kt "coming back shows the stored values"
- AC27 The same store changes with the screen in front, so it isn't refreshed; tap Auto-capitalization → only that key is written, both stay off; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StaleSettingsTest.kt "a change writes only its setting"
- AC28 Each setting changed alone from an old snapshot, with every other key different in the store → only its key changes · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "each change writes one key"

MODIFIED settings/R12 Temporary style: adds to **How long it lasts** "When the screen comes back to the front, the changes not saved are kept, and Discard goes to the style stored then. Without changes, the screen shows the style stored then." Rest unchanged.
- AC1 to AC9 unchanged.
- AC10 Palette changed without saving, screen in the background, another theme stored, screen resumed → the unsaved palette still there, Save and Discard enabled; Discard → the stored theme and palette; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StaleSettingsTest.kt "unsaved style survives the refresh"
- AC11 Another theme stored while the screen is in the background, on the main page and on the style screen without changes; resumed → the style screen shows that theme, buttons disabled; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/settings/StaleSettingsTest.kt "style screen starts from the stored style"

## Security
- Privacy choices the user turned off (clipboard history, word learning, offensive words) can't be turned on again by touching another setting (AC26, AC27).
- No new data, input or export; the unsaved style stays in memory only (settings/R12).

## Lenses
security ✓ a stale screen can undo a privacy choice · ui ✗ same screens, rows and texts; only their values are current · data ✓ which keys a save writes; no change of format or migration · performance ✗ the store is already in memory · ops ✗ · testing ✓

## Assumptions
- A second settings screen can still open: with single-key writes and the refresh it does no harm, and a `launchMode` would change navigation and the back key.
- Two screens visible at once (split screen): the one that isn't resumed again can show an old value until it comes back to the front, but it writes only what is touched in it.
- The enabled languages are one setting: a change from a screen that isn't refreshed writes its whole list.
- Save on the style screen still writes all the style's settings as shown, as settings/R12 says.
- data: existing data → nothing deleted or converted; values already brought back by the bug can't be told apart and stay as stored. Concurrent edits → the last change of each key wins, no conflict message.
- security: personal data → nothing new.
- testing: levels → the real activity in Robolectric with its store, and the repository alone. Failure cases → every AC is one.
- testing: Verify scenario → the E2E suite (settings are a critical flow), with `tools/e2e.sh` or the label `e2e`.

## Plan
1. `SettingsRepository.change(shown, next)` writes the keys that differ between the two; `save` is that from what is stored.
2. `SettingsActivity`: each change goes with the settings it was made on; `onResume` loads the settings again.
3. `StyleEditor.refresh`: takes the stored style, and keeps the draft when it has changes.
- Tests: AC26, AC27, AC10 and AC11 in the new `StaleSettingsTest`, on the real activity; AC28 `SettingsRepositoryTest`, which also fails when a new setting isn't in its list.
- Risks: a refresh dropping an unsaved style (AC10); two fast taps before the screen redraws, so the shown settings are the ones the tapped screen was drawn with.

## Result
- Approved: in session, 2026-12-28
- Spec recheck: 2026-12-28 · still right
- Regression: with the parent's `SettingsActivity` the four tests of `StaleSettingsTest` (AC26, AC27, AC10, AC11) fail; with the change, every settings and store test passes
- Verify: the E2E suite, in CI on this PR (label `e2e`)
- Security review: 2026-12-29 · the whole diff, following `/security-review` · no findings
- Review: security PASS · no path left where touching another setting turns a privacy choice back on
- Review: data PASS · one write per field, no format change; the languages list is still written whole (Assumptions)
- Review: testing PASS · broke AC27 (the change compared with the store) and AC10 (the refresh always takes the stored style): their tests fail
