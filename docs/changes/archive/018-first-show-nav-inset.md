# 018 First-show navigation bar inset · typing · S

Goal: The keyboard sits above the navigation bar on every show, including the first one after a device boot (escaped defect from 003).
Depends on: typing/R11
Out of scope: key behaviors and popup placement (004, which doesn't wait on this change); other insets (display cutout, landscape, floating or split windows); performance numbers (016); changes to the layout, row pitch or key sizes.
Verify: local (needs: KVM emulator, cold boots)

## Escaped defect
- Classification: bug. typing/R11 already says "the keyboard sits above the navigation bar inset"; the code breaks it on the first show after a cold boot. It touches visible UI, so it needs the owner's approval (`process.md`, Escaped defects). Owner decided 2026-12-10 that it gets its own change.
- Observed (reference emulator, API 36, 1080x2400 at 480 dpi, 3-button navigation, `main`): on the first show after a cold boot the keys are drawn ~145 px (the 48 dp nav bar) too low, the bottom row is under the nav bar and touches land on the wrong row; later shows are right. 2/2 on `main`, one earlier run looked fine (timing-dependent). `dumpsys window`: IME window frame correct ([0,1409][1080,2400]), surface still under an `insets_animation` leash, so the show animation ends offset by the nav bar height.
- Why it escaped: R11 AC3 was checked with manual captures of warm shows; the 003 fix (inset read on attach) was verified the same way. No check covered the first show after a boot.
- Already tried in 004, no effect: seeding the nav inset from `WindowManager.currentWindowMetrics` on attach; changing `onComputeInsets` (with or without custom insets).
- Escape line proposed upstream (ui lens, Escapes): `2026-12-10 · 003 · IME drawn under the nav bar only on the first show after a cold boot (show animation leash) · Verify: captures and E2E include the first show after a cold boot, not only warm shows`.

## Requirements
MODIFIED typing/R11 Size and layout: at 360 dp width, every key's hit area ≥ 32 dp wide and ≥ 48 dp tall (normal row pitch 54 dp); key labels follow the system font scale up to a cap that keeps them inside the plate; the keyboard sits above the navigation bar inset on every show, the first one after a device boot included, both where it is drawn and where it takes touches; no fullscreen extract mode; landscape uses the same layout at the low row pitch.
- AC1 es and en at 360 dp → min hit area ≥ 32 × 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "hit areas meet minimum size"
- AC2 Font scale 2.0 → every label's bounds inside its plate · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "labels capped inside keys"
- AC3 Keyboard on the emulator, light and dark, es and en, gesture and 3-button navigation → nothing under the nav bar, no clipping · manual: captures in `.evidence/003/`
- AC4 Reference emulator cold-booted (`-wipe-data -no-snapshot`), 3-button navigation, Lino selected; the first keyboard show after the boot, once the show animation has settled (waited on a condition with a timeout, no fixed sleep) → a screenshot of the keyboard area matches the second show's within a small pixel tolerance, and no key plate is drawn inside the nav bar inset (bottom 48 dp); fails on the parent commit · test: tools/docker/first-show-check.sh (AC4, run by `tools/e2e.sh` after a reboot); app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "a transient zero inset never shrinks the keyboard"
- AC5 Same first show after a cold boot → tapping the drawn center of "," in the bottom row (taken from the screenshot, not from the view bounds) commits "," · test: tools/docker/first-show-check.sh (AC5)
- AC6 First show after a cold boot with gesture navigation, light and dark → bottom row fully above the gesture pill area · manual: captures `.evidence/018/first-show-{gestural,threebutton}-{light,dark}.png`

## Lenses
security ✗ no input, permissions, data or network change · ui ✓ keyboard position on screen · data ✗ · performance ✓ touches the IME show path; R12 constraints unchanged · ops ✗ (the E2E script is local tooling) · testing ✓ bug fix: regression E2E on a cold boot

## Assumptions
- ui: screens and states → no new screen or state; no mockup (position fix only).
- ui: motion → the system IME show animation, unchanged; it must end with the keys at their final position. Any visible jump a fix adds is the open question below.
- ui: layout → safe areas: the nav bar inset from the window, on every show; accessibility and copy unchanged.
- testing: level → E2E for AC4 and AC5 (typing is a critical flow), manual capture for gesture navigation (AC6) since switching navigation mode on a cold-booted AVD is not reliable to automate.
- testing: the regression E2E must be the first IME show after the boot, so `tools/docker/e2e-device.sh` runs `FirstShowInsetsE2ETest` alone before the other instrumentation tests (no reliance on test order).
- testing: the defect is timing-dependent → Verify runs `tools/e2e.sh` 3 times on the fix (3 cold boots, all pass) and records AC4 failing on the parent commit; E2E stays on demand in CI (`decisions.md`).
- performance: critical flow → no work added to the touch path, `onDraw` still allocates nothing (typing/R12); "keyboard shown < 150 ms" is measured in 016.

## Open questions
- Owner (2026-12-10): first check the owner's phone. If it doesn't show the defect, record it as a known emulator-only issue in `decisions.md` and close with AC4 marked as such; if it does, a fix is required.
- Owner (2026-12-10): 015 First release depends on 018, and 018 joins the v1.0 list.

## Plan
1. `ime/KeyboardView.kt`: the nav bar inset never drops below the window metrics' value, so a transient 0 on the first show can't shrink the keyboard.
2. `tools/docker/first-show-check.sh`: AC4, AC5 from the shell (screencap, `input tap`, `uiautomator dump`); `am instrument` force-stops the keyboard's package, which hides the defect, so this can't be an instrumentation test.
3. `tools/docker/e2e-device.sh`: reboot with Lino selected, run the check, then the instrumentation tests; `e2e/Ime.kt` re-selects Lino before a test shows the keyboard.
- Tests: AC4, AC5 E2E; AC6 captures; AC1–AC3 unchanged.
- Risks: timing-dependent reproduction (a pass can be luck: hence 3 cold boots plus the parent-commit failure); the accessibility bounds used by `TypingE2ETest` follow the window frame, not the drawn surface, so they can't detect this.

## Result
- Needs owner (answered 2026-12-10): does the first show after a reboot put the bottom row under the nav bar on the owner's phone? Install the debug APK from `main`, enable Lino, reboot, open a text field, check the bottom row and tap ",". · Yes → fix in the app (Plan); no → record emulator-only in `decisions.md` and close (Assumptions, owner 2026-12-10). · Nothing tried yet on the phone; no adb on this host.
- Owner phone check: gesture navigation OK (no bar); 3-button navigation: bottom row under the nav bar once, then on every show in a second run (persistent, worse than the emulator). Fix in the app is required.
- Cause: on the first show after a boot the IME view gets navigation bar insets of 0, measures without them (672 px), then gets 144 px 5 ms later; the view re-measures to 816 but the IME window keeps 672 px, so the bottom row sits under the nav bar. Fix: the inset never drops below `currentWindowMetrics`' navigation bar inset (also seeded on attach). Same root cause as rkkr/simple-keyboard#471 (fixed there by keeping the last known nav bar height).
- Build: `.setout/run-check.sh` OK.
- E2E (`tools/e2e.sh`, local emulator, cold boot + reboot): parent commit fails AC4 (keys drawn from y=1728, expected 1584) and AC5 (tap on the drawn "," typed nothing); with the fix 3/3 runs pass AC4, AC5 and the instrumentation tests. AC4 compares the drawn keyboard top with the expected one (nav bar top − keyboard height) and with the second show's, instead of a full-area pixel diff.
- Verify: captures in `.evidence/018/` (first show after reboot: 3-button and gesture navigation, light and dark; rotation to landscape and back) look right.
- Review:
  - ui: PASS — captures show the keyboard above the nav bar and gesture pill on the first show, light and dark; rotation regression-free.
  - performance: PASS — no work on `onDraw` or the touch path; script waits are bounded condition waits.
  - testing: FAIL → fixed — with the window-metrics floor removed, one E2E run passed: the defect is timing-dependent, so a green E2E isn't proof. Added a deterministic unit test (`InsetsTest` "a transient zero inset never shrinks the keyboard", via an injectable `windowNavBottom`), which fails with the floor removed. The E2E stays as the on-device check (it failed on the parent commit in the run recorded above).
  - testing (re-review): PASS — the unit test fails with the floor removed and passes restored, deterministically.
- Merged `main` (004): `KeyboardDriver.open` re-selects Lino and opens the host through the instrumentation; check OK; E2E OK (first show at y=1584, 5 instrumentation tests).
