# 034 Emoji panel after the view is recreated · emoji · S

Goal: The emoji panel keeps its categories after the system recreates the keyboard's view (rotation, system theme change).
Depends on: emoji/R2, emoji/R6 (009, 027)
Out of scope: error handling when the catalog load itself fails; emoji search layout; any visual change.
Verify: local (needs: KVM emulator)

Bug (escaped defect, reported by the owner 2026-12-14 with a capture on 2026-12-18): the panel shows only the recents tab; no categories until the keyboard's process restarts. `onCreateInputView()` builds a new panel, but only the load's completion handed it the catalog, and the load runs once (emoji/R6 AC5).

## Requirements
MODIFIED emoji/R6 Look and speed: the emoji catalog loads off the main thread once, at the first panel open or the first word typed where emoji suggestions apply (suggestions/R8), whichever comes first; the panel shows the recents tab while it loads; a view recreated after the load (rotation, system theme change) gets the loaded catalog at once; the grid draws only visible rows; captures at 360 dp, light and dark, es and en, each tab, search and both empty states. Open time and scroll smoothness are measured in 016 (perf/R4). (027, 034)
- AC6 Catalog loaded, then the input view is recreated → the new panel has the same catalog without loading again; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "new input view keeps the loaded catalog"
- AC7 E2E: open the panel, rotate, open it again → the category tabs show · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/EmojiE2ETest.kt "panelKeepsItsCategoriesAfterRotation"

## Lenses
security ✗ · ui ✗ restores the specified panel, no new visuals · data ✗ · performance ✗ no extra load · ops ✗ · testing ✓

## Plan
1. `LinoInputMethodService.onCreateInputView()`: hand `emojiCatalog` to the new panel.
- Tests: AC6 in `EmojiPanelTest`, AC7 in `EmojiE2ETest`.
- Risks: none known; while the catalog is still loading the value is null, as before.

## Result
- Owner decision: fix approved for v0.1.0 · session 2026-12-18
- Build: the new panel gets `emojiCatalog` in `onCreateInputView()`.
- Tests: AC6 fails without the fix and passes with it.
- Verify: `EmojiE2ETest` on the reference emulator (API 36), same test APK: without the fix AC7 fails ("Food and drink" not shown after rotating), with it 2 of 2 pass.
- E2E: full suite 23 of 23 (API 36), run with 015's fix to the flaky settings driver in the test APK only; without it, `manualAddFromStrip` and the settings tests fail in a chain (known test bug, fixed in 015).
- Review testing: PASS · removing the line fails AC6 (catalog null in the new panel), 12 other panel tests pass; AC7 reviewed by reading; tree restored and clean.
