# 016 Performance pass · perf · M

Goal: Measure every product.md performance target once, on the owner's physical phone with a release-like (R8) build of the finished keyboard, and fix or file whatever misses.
Depends on: all requirements of typing, editing, languages, field-layouts, settings, emoji, suggestions, autocorrect, learning, gestures (003–014); project/R4 (test host); release/R2 (015: `benchmark` build type)
Out of scope: performance numbers on any emulator (the Docker emulator is for functional tests and E2E, `decisions.md` 2026-12-10); automated performance regression checks in CI; more than one phone; release signing, Play and GitHub release (015); fixes larger than S (filed as their own change, R5).
Verify: local (needs: the owner's physical phone)
Amended: 2026-12-16, owner decision (v0.1.0 ships before 016, option b): depends on 015 and extends its `benchmark` build type (R1); filed misses block v1.0, not 015 (R5).

## Requirements
ADDED perf/R1 Benchmark build: 015's `benchmark` build type (release/R2: same R8 and resource-shrinking rules as `release`, not debuggable, debug-signed, test host, never distributed) is made `profileable` by the shell and gets the stats collector (R2); `release` has neither and is not profileable.
- AC1 Benchmark APK → minified, not debuggable, profileable, test host present · test: tools/perf.sh "benchmark build checks"
- AC2 Release APK → no stats collector classes, no test host, not profileable · test: tools/perf.sh "release build has no perf tooling"

ADDED perf/R2 Stats collector (benchmark build only): records durations as numbers, in memory: keyboard show (field focus to the first keyboard frame drawn, per field kind), cold start (process start to the first keyboard frame), emoji panel open (tap to first panel frame, catalog cold and warm), each dictionary lookup (including learned-word merge, 013). Printed by `dumpsys activity service` for the IME service as count, p50, p95 and max per metric. Never records typed text, words or emoji.
- AC1 Fixture durations → p50, p95 and max as expected · test: app/src/test/kotlin/io/github/acdc14/lino/perf/PerfStatsTest.kt "percentiles"
- AC2 Type "secreto", then dump → the output contains no typed text · test: app/src/test/kotlin/io/github/acdc14/lino/perf/PerfStatsTest.kt "dump contains no text"

ADDED perf/R3 `tools/perf.sh` (from the host, through the app container's pinned adb, `set -euo pipefail`): checks the build (R1), installs the benchmark APK on the device in `ANDROID_SERIAL`, enables and selects Lino, runs the scenarios of R4 through the test host, prints one table (metric, value, target, PASS/MISS) with the device model, Android version and commit, and restores the previously selected keyboard on exit, also on failure. It refuses to run on an emulator (`ro.kernel.qemu` or `ro.boot.qemu` set) or with no device, naming the reason.
- AC1 Run against an emulator, then with no device → exits non-zero naming the reason · manual: Verify log, in Result
- AC2 A run interrupted halfway → the phone's previous keyboard is selected again · manual: Verify log (`settings get secure default_input_method` before and after), in Result

ADDED perf/R4 Targets (product.md Quality), measured with `tools/perf.sh` on the phone with the benchmark build, es and en, dictionaries at reference size, word learning on with its words loaded:
- AC1 Fast typing (scripted taps, 10 keys/s, 30 s) with the suggestion strip on → 0 janky frames (`dumpsys gfxinfo`), so key feedback lands in the same frame · manual: perf.sh output in Result
- AC2 Space-swipe cursor movement, fast, 10 s (014) → 0 janky frames · manual: perf.sh output in Result
- AC3 Keyboard shown, 20 shows each in a text, number and password field → p95 < 150 ms with the host app loaded · manual: perf.sh output in Result
- AC4 IME cold start (process killed, 5 runs) → every run < 2 s to the first keyboard frame · manual: perf.sh output in Result
- AC5 Emoji panel: open (catalog cold and warm) → p95 < 150 ms; fling through all categories → 0 janky frames · manual: perf.sh output in Result
- AC6 Dictionary lookup during AC1 → p95 < 10 ms · manual: perf.sh output in Result
- AC7 APK size → < 10 MB (benchmark APK; 015's `tools/release.sh` re-checks the shipped one) · test: tools/perf.sh "apk size budget"

ADDED perf/R5 Misses: every target in R4 ends as PASS, FIXED (fixed in this change and re-measured), FILED NNN (a new change in the roadmap that v1.0.0 waits on) or ACCEPTED (the owner accepts the miss; row in `decisions.md`). Only S-sized fixes are done here.
- AC1 Result has one line per R4 target with its number and outcome · manual: Result table

## Lenses
security ✗ no new data, permission or network; the stats hold no text (R2 AC2) and the benchmark build is never distributed · ui ✗ · data ✗ · performance ✓ the project's measurement pass · ops ✗ build type for measurement only, no deploy · testing ✓

## Assumptions
- performance: critical flow → every product.md target measured here, once, after v0.1.0 (015) and before v1.0 (owner, 2026-12-16, replacing "before 015" of 2026-12-10).
- performance: data volume → dictionaries at reference size (product.md); learned words → 1000 learned words generated with fake data, loaded before the run.
- performance: long lists → the emoji grid draws only visible rows (009 emoji/R2, R6); no other long list in the typing path.
- performance: heavy work → off the main thread, by design in each feature (typing/R12, emoji/R6, suggestions/R6, learning/R4); this pass shows whether it holds on a real phone.
- performance: queries → learned-word lookup measured as part of the dictionary lookup (R2).
- Percentiles: "keyboard shown" and "panel open" use p95 over the runs, cold start uses the worst of 5 runs, frames use `dumpsys gfxinfo` janky-frame count after a reset.
- Timing comes from the stats collector (R2) and `dumpsys gfxinfo`: no new dependency (no Macrobenchmark, no Perfetto trace processor).
- Phone connection: wireless debugging (Android 11+) from the app container's pinned adb, so no tool is installed on the host; USB through the Windows host's adb is the fallback if the phone or network doesn't allow it.
- testing: Verify scenario → `tools/perf.sh` on the phone; the numbers are manual evidence because they need the physical device (owner, 2026-12-10).
- testing: error cases → emulator or no device refused (R3 AC1); interrupted run restores the keyboard (R3 AC2).
- Misses: a fix larger than S becomes its own change with the next NNN and 015 waits on it, unless the owner accepts the miss.
- Reference phone: the owner's phone (owner, 2026-12-10); wireless debugging available; recorded in `decisions.md` as the performance reference device.

## Plan
- Pending from 061: measure the time from lift to the word, and janky frames while gliding, long strokes included (they have no point limit). Measure how long the glide word index takes to build on the phone: until it is there (first show, language switch, new placing of the keys) a glide may write nothing after 500 ms, and at the first show it competes with the first suggestions. If it matters: keep the index when only the placing changes, since it depends on the letters alone. Targets are the owner's.
- Pending from 086: measure the first frame of opening and closing the emoji and clipboard panels with their fade, which records the leaving view once, and janky frames while typing with the popup's fade; the fade gives way if it drops frames.
1. Extend 015's `benchmark` build type: profileable, stats collector source set.
2. Stats collector in the benchmark source set; no-op in main.
3. `tools/perf.sh`: build checks, device checks, scenarios, table, restore on exit.
4. Run on the phone; fix S misses, file the rest; record numbers in Result.
- Tests: R1 and R4 AC7 in `tools/perf.sh`; R2 in `PerfStatsTest`.
- Risks: R8 can break reflection-based code (Room, DataStore) only visible in this build; janky-frame counts on a phone include system noise, so each frame scenario runs 3 times and Result reports all three.

## Result
- Owner decision: ship v0.1.0 (015) before 016 (option b); 016 depends on 015 and reuses its `benchmark` build type · session 2026-12-16
