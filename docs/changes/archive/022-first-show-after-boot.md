# 022 Keyboard shown on the first field after a boot · typing · M

Goal: After a device boot with Lino selected, the first text field the user focuses gets the keyboard, and the E2E tells a slow first show from a missing one (escaped defect found while verifying 005).
Depends on: typing/R11
Out of scope: where the keyboard is drawn on that show (typing/R11, 018, unchanged); the "keyboard shown < 150 ms" target (016, measured on the owner's phone); SystemUI ANRs and emulator boot speed; 005's features (005 is not blocked: its Verify records the first-show step as failing under 019 and runs the instrumentation tests).
Verify: local (needs: KVM emulator, reboots; the owner's phone for one check)

## Escaped defect
- Classification: spec gap. No requirement says the keyboard must appear on the first focus after a boot: typing/R11 (018) covers where it is drawn and assumes the show happens, and 018's check relies on the debug host's own `showSoftInput` at window focus, a trigger no spec defines. Whether the cause is in Lino's service or in that trigger racing the IME binding is unknown, and it touches visible UI, so it needs the owner's approval (`process.md`, Escaped defects). Owner decided 2026-12-11 that it gets its own change, separate from 005.
- Observed (reference AVD, API 36, 1080x2400 at 480 dpi, KVM, `tools/e2e.sh`): `tools/docker/first-show-check.sh` fails "keyboard not shown in 20s" 3/3 on `005-editing` and 1/1 on `main` (729c650), with an idle host. The instrumentation tests pass (5/5) when the step is skipped. Without a reboot the keyboard shows reliably; re-selecting the IME after the boot (`ime set` LatinIME, then Lino) does not bring it back.
- Logcat after the reboot: `ImeTracker onFailed at PHASE_CLIENT_VIEW_SERVED`, `InputMethodManager: Ignoring showSoftInput() as view=EditText ... app:id/field_text is not served`; the server's `SHOW_STATE_ALWAYS_VISIBLE` request fails at `PHASE_SERVER_UPDATE_CLIENT_VISIBILITY`. The keyboard appears ~11 s later, on `onRequestShow at ORIGIN_IME reason RESET_NEW_CONFIGURATION` after a configuration/ApplicationInfo update. After `setprop persist.sys.locale es-ES` and a reboot, `mInputShown` never became true in 60 s.
- Why it escaped: 018 passed 3/3 cold boots at its merge, and nothing in the app changed between that merge (a5c2d6c) and the failing `main` (729c650 only touched `.setout/`): the failure is timing-dependent. The check started the show from the host's auto-show, which can be dropped before the field is bound, and its single 20 s timeout can't tell a late show from one that never comes.
- Escape line proposed upstream (testing lens, Escapes): `2026-12-11 · 018 · first IME show after a reboot never came; the E2E triggered it from the app's own show request, which races the IME binding · Verify: cold-boot E2E shows the keyboard the way a user does (tap on the field) and reports "late" vs "never" separately`.

## Requirements
ADDED typing/R14 First show after a boot: with Lino as the selected input method, after a device boot (also the first boot after a system language change) the first text field the user taps shows Lino within 5 s of the tap on the reference emulator, drawn and taking touches per R11; a show the app requests at window focus is not lost either, unless the investigation shows the platform drops it for any input method (Open questions).
- AC1 Reference emulator rebooted with Lino selected, home screen up (no wait for the IME binding), test host started, text field tapped at its bounds' center → `mInputShown=true` and Lino's window visible within 5 s of the tap; fails on the parent commit · test: tools/docker/first-show-check.sh (R14 AC1, run by `tools/e2e.sh` after a reboot)
- AC2 Same, after `persist.sys.locale` set to es-ES and a reboot → Lino shown within 5 s of the tap, with the es layout (ñ in the second row) · test: tools/docker/first-show-check.sh (R14 AC2, run by `tools/e2e.sh` after a reboot with the es-ES locale)
- AC3 Same reboot, no tap: the host's own `showSoftInput` at window focus → Lino shown within 5 s · test: tools/docker/first-show-check.sh (R14 AC3)
- AC4 First show not within 5 s → the check keeps waiting up to 60 s and fails with `shown late after <n>s` or `never shown in 60s`, plus the IME state (`dumpsys input_method`: selected id, bound client, `mInputShown`); the parent commit's failure output is recorded in Result · test: tools/docker/first-show-check.sh (R14 AC4)
- AC5 Owner's phone, Lino selected, reboot, unlock, tap a text field in any app → the keyboard appears · manual: owner's answer recorded in Result (device behavior, not automatable from this host)

## Lenses
security ✗ no input, permission, data or network change · ui ✓ whether the keyboard appears at all · data ✗ · performance ✓ IME startup and show path (critical flow); R12 unchanged · ops ✗ (the E2E scripts are local tooling) · testing ✓ escaped defect: E2E on reboots, failing on the parent commit

## Assumptions
- Debugging (`code.md`): research first, time-boxed ~30 min, before any fix: AOSP `InputMethodManager` "not served" / `PHASE_CLIENT_VIEW_SERVED` behavior on the first bind after boot, `InputMethodService` first-bind and `onCreateInputView` timing, and how open-source keyboards (permissive licenses first) handled "keyboard doesn't show after reboot"; sources go in Result.
- Control run first: the same reboot and steps with AOSP LatinIME selected. LatinIME shows and Lino doesn't → the cause is in Lino (fix in the service, plus a unit test where the cause allows it). Both fail the auto-show but show on tap → the auto-show is a harness race (fix the host and the check).
- ui: screens and states → no new screen or state; no mockup; motion is the system IME show animation, unchanged.
- performance: critical flow → the 5 s is a functional ceiling on the emulator for the first show after a boot, not a performance number; the < 150 ms target stays in 016 on the phone. No work added to the touch path or `onDraw` (R12).
- testing: level → E2E for AC1–AC4 (first show after a boot can't be reproduced in Robolectric); manual only for the phone (AC5).
- testing: the check waits for `sys.boot_completed` and the launcher's focus as now, never for Lino's binding: a user can tap a field as soon as the home screen is up.
- testing: the defect is timing-dependent → Verify runs `tools/e2e.sh` 3 times on the fix (3 reboots, all pass) and records AC1 failing on the parent commit.
- testing: R11 AC4–AC5 (018) keep their meaning; the check only changes how the first show is triggered (tap) and how a missing show is reported.
- E2E time: the es-ES reboot (AC2) adds one reboot to `tools/e2e.sh` (~1 min locally); E2E stays on demand in CI (`decisions.md`).

## Open questions
- Owner: AC5, after a reboot on the owner's phone, does the first tapped field show Lino? Yes and the emulator fails → emulator or harness issue, fix the check and record it; no → fix in the app is required. Asked during Build, as in 018.
- Owner, only if the control run shows LatinIME also loses the host's auto-show after boot: drop AC3 and record "an app's show request before its field is bound is dropped by the platform" as a known limit in `decisions.md` (recommended), or keep AC3 and look for an IME-side workaround.

## Plan
1. Investigation (Assumptions): research, control run with LatinIME, logcat of Lino's service lifecycle (`onCreate`, `onBindInput`, `onCreateInputView`, `onStartInputView`, `onShowInputRequested`) on the first boot and on the es-ES boot.
2. Fix where the evidence points: `ime/LinoInputMethodService.kt` (first bind, input view creation, configuration change), or `debug/TestHostActivity.kt` (show request once the field is served).
3. `tools/docker/first-show-check.sh`: tap the field first (AC1, AC3 as its own step), 5 s ceiling, late vs never report (AC4).
4. `tools/docker/e2e-device.sh`: a second reboot with `persist.sys.locale` es-ES before the instrumentation tests (AC2), locale restored afterwards.
- Tests: AC1–AC4 E2E; unit test for the cause if it is in the service; AC5 the owner's answer.
- Risks: timing-dependent (a pass can be luck: 3 reboots plus the parent-commit failure); the SystemUI ANR on the same boot points at a loaded emulator, which can hide or mimic the defect.

## Result
- Investigation: the keyboard was never lost by Lino. After each boot the emulator's System UI stops responding and its "isn't responding" dialog takes the focus, so no input method can show (AOSP LatinIME failed the same way, 3/3). With the dialog closed, Lino showed in 1–2 s after 4/4 reboots, at 2 and 4 cores, and stayed the selected IME every time (the early-boot `Default IME is uninstalled` log is harmless: no `directBootAware` change needed). The old check's 20 s wait expired while the dialog held the focus.
- Second cause, test host: drawn edge to edge (target SDK 36), its title bar covered `field_text`, so a tap at the field hit the status bar. The host now has no title bar and pads below the status bar; `--ez no_auto_show true` leaves the field alone and publishes its on-screen center for the tap (UiAutomator bounds left out the title bar).
- Build: `first-show-check.sh` `tap <lang>` (R14 AC1–AC2, es checked by typing ñ) and `auto` (AC3 plus 018's R11 checks); 5 s limit, then late vs never up to 60 s with the IME state (AC4); system "not responding" dialogs are closed and logged. `e2e-device.sh` reboots in es-ES (tap) and then en-US (auto) before the instrumentation tests.
- Parent commit (`main`): old check "keyboard not shown in 20s" (3/3 on 005, 1/1 on main); new check with the old host: "tap on the text field at 540 68 (R14 AC1): never shown in 60s (AC4)".
- Verify: `tools/e2e.sh` 3/3 on 88dfc41: tap (es) shown after 1 s with ñ typed, auto (en) after 3 s, second show 0–1 s, keys right above the nav bar, instrumentation OK (5 tests). A "not responding" dialog was closed after every boot.
- AC5 (owner, 2026-12-11): on the owner's phone, after a reboot and unlock, Lino appeared when opening Notes (tested during 018).
- Sources: Android Direct Boot (developer.android.com/training/articles/direct-boot); AOSP IMMS early-boot default IME reset (frameworks/base, via gitlab.e.foundation commit 1f9a3cbe); "Ignoring showSoftInput … not served" log (android.googlesource.com frameworks/base c211f5677ab5). They ruled Direct Boot out as the cause here, since Lino stayed selected.
- Verify on b41ae67 (after the review's script fix): `tools/e2e.sh` OK, tap (es) shown after 0 s, auto (en) after 3 s, instrumentation OK (5 tests).
- Review:
  - ui PASS: no app/src/main or user-facing change; debug host and E2E scripts only; AC evidence is text, as nothing visual changed.
  - performance PASS: no production path touched, R12 untouched; 5 s framed as functional; bounded waits (the unbounded `adb wait-for-device` in the root retries was then bounded, b41ae67).
  - testing CONCERNS: (1) scripts changed after the 3/3, so re-run once on b41ae67 (OK, above); (2) the "shown late" branch of AC4 never ran for real, only "never shown"; accepted for E2E tooling.
- Renumbered 2026-12-11 from 019 to 022: 019–021 were already taken by open PRs (#15–#17). Commits and PR #21 still say 019.
