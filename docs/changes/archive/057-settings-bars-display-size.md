# 057 Settings bars after a display size change · settings · S

Goal: Fix a bug in settings/R10 (036): the settings' system bars keep following the resolved theme after a configuration change that doesn't recreate the activity.
Depends on: settings/R10 (036), settings/R11 (054)
Out of scope: new screens, copy or settings; the keyboard's own window; the bars' look.
Verify: local (needs: KVM emulator)

Today (API 36 emulator, system in light mode, theme Dark): `wm size 1080x1920` with settings open gives the dark screen dark icons and light bars, and `wm size reset` doesn't bring them back; reopening the screen does. Rotation and `wm density 540` (Android's "Display size") are fine: there Android recreates the activity.

Cause (androidx.activity 1.13.0 sources): `enableEdgeToEdge` replays the styles of its first call on every configuration change, and the first call in `SettingsActivity.onCreate` uses the defaults, which follow the system's mode. By the code, theme Light on a dark system fails too (not run). Inferred, not tested: resizing a multi-window or free-form window, or changing the screen resolution, triggers it on a phone.

## Requirements

MODIFIED settings/R10: text and AC1 to AC3 unchanged; adds the regression tests.
- AC4 Main page, theme Dark on a light system and theme Light on a dark one; the screen size changes and changes back without recreating the activity → after each change the status and navigation bar icons still match the resolved theme, in the same activity instance; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsBarsTest.kt "system bars survive a configuration change"
- AC5 Style screen with an unsaved theme, same two combinations and size changes → the bars still match the unsaved theme; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsBarsTest.kt "system bars keep the temporary theme after a configuration change"

## Lenses
security ✗ · ui ✓ system bars only · data ✗ · performance ✗ · ops ✗ · testing ✓

## Assumptions
- Fix direction: the first `enableEdgeToEdge` call gets a style whose dark detection reads the current resolved theme, so the replay is right. No new dependency.
- ui: screens, copy, components, motion, navigation → none new; no mockup.
- testing: test level → Robolectric, as AC1 and AC2; the wrong bars are the failure case.
- testing: Verify scenario → on the emulator, `wm size 1080x1920` and `wm size reset` with settings open, on the main page and on the style screen with an unsaved theme, dark on light and light on dark; captures in `.evidence/057/`, which already has the bug's.

## Plan
1. `SettingsBarsTest.kt`: the two regression tests, seen failing first.
2. `SettingsActivity.kt`: one bar style for every `enableEdgeToEdge` call, whose dark detection reads the resolved theme once known (before the first frame, the system's mode, as today).
- Tests: AC4 and AC5 in `SettingsBarsTest`, the configuration change sent to the window's views without recreating the activity.
- Risks: Robolectric may not deliver the change as Android does → the emulator scenario in Verify covers it.

## Result
- Approved: in session, 2026-12-23
- Spec recheck: 2026-12-23 · still right; nothing merged since
- AC4, AC5: both tests fail on the old `SettingsActivity.kt` at the first resize (`expected (false, false) but was (true, true)`) and pass with the fix
- Check: `.setout/run-check.sh` (pre-commit) → pass
- Verify: API 36 emulator, debug build of `24c7750`; main page (saved theme) and style screen (unsaved theme), Dark on a light system and Light on a dark one, each before, after `wm size 1080x1920` and after `wm size reset` → 12 of 12 with both bars matching the theme (`dumpsys window` appearance flags), same activity record in each case; this also ran the Light on dark case the spec only inferred. 3-button navigation. Multi-window resize not run
- Captures, `.evidence/057/verify/`: one per step above, 12 in all; the bug before the fix in `.evidence/057/size1920.png`
- Reviews: ui PASS
- Reviews: testing PASS · AC4, AC5 broken at `SettingsActivity.kt:71` (the old first call) → both tests fail; restored → pass
