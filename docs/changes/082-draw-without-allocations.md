# 082 Drawing without allocations · typing · S

Goal: No view of the keyboard creates objects while it draws, and a test on the emulator proves it.
Depends on: typing/R12 (003), glide/R5 (061), emoji/R2, R3, R10, R11 (009, 049, 079, 080), clipboard/R3 (059), suggestions/R5 (011), typing/R19 (058)
Out of scope: frame times on a phone (016 measures them); allocations while touching, typing or laying out; the settings screens; any change to what is drawn, the motion of 086 included; version bump and release.
Verify: local (needs: KVM emulator)

Gap, found in an audit of `main` and checked again after 080. typing/R12 says that `onDraw` allocates nothing, but its only check is Lint's `DrawAllocation`, which passes with all of this:
- Emoji search bar: ABC's rectangle, and a list with a pair and a rectangle per result, on every frame.
- Clipboard panel: its whole list of buttons with their rectangles, and before that the refresh, which copies the history and compares ids through new lists.
- Suggestion strip: an iterator per loop over the slots, and a new string for each word that doesn't fit.
- Emoji panel: the numbers compared to reuse its buttons are boxed, and each row is walked with an iterator.

The user sees nothing wrong today; it is garbage while scrolling, the moment when a dropped frame shows.

## Requirements

MODIFIED typing/R12: "`onDraw` allocates nothing" becomes "drawing allocates nothing in any view of the keyboard: keys, strip, side strip, emoji panel, clipboard panel and emoji search, what they call while drawing included". The rest unchanged; AC4 and AC5 unchanged.
- AC1 Lint `DrawAllocation` is an error and passes: a first filter, which sees only the body of `onDraw` · test: app/lint.xml "DrawAllocation"
- AC6 On the emulator, each view drawn 100 times after one warm-up draw → no object allocated on the drawing thread. States: letters with number row and hints, a key and a long-press popup held, a glide's trail; strip with three words, one too long, and an emoji; side strip; emoji panel on recents, scrolled and with "Hold to clear"; clipboard panel with 20 texts and the service's refresh, scrolled, and empty; emoji search with a full row, scrolled, with no results and with no query. The panels and the results move by a few pixels between draws. What the platform's own text layout allocates is measured apart, drawing the same layouts alone, and discounted. Fails on the parent commit for the strip, both panels and the search · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/DrawAllocationE2ETest.kt "drawingAllocatesNothing"
- AC7 The same measure on a view that creates one object per draw → reports 100: a counter that stops counting can't pass AC6 · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/DrawAllocationE2ETest.kt "theCounterCounts"
- AC8 The buttons of each panel, the strip and the search, taken before a scroll or a change of content → they keep their own bounds and labels after it: what drawing reuses is never what TalkBack or a press holds · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/EmojiAccessibilityTest.kt "bounds given out never change"
- AC9 The existing captures of the strip, both panels, the search, one-handed mode and side margins, light and dark, before and after → equal pixel by pixel · manual: `.evidence/082/before/` and `.evidence/082/after/`, with the comparison's count in Result

## Lenses
security ✗ · ui ✗ nothing drawn changes (AC9) · data ✗ · performance ✓ the drawing of every keyboard view · ops ✗ · testing ✓

## Assumptions
- Zero, not "few" → a limit above zero would hide the next allocation.
- The count comes from the platform's allocation counter for the thread, which needs a real runtime: a JVM test would count Robolectric's own objects. If the emulator's images don't give a stable count, the Plan finds another measure and the change goes back to the owner only if AC6 can't hold as written.
- It is measured on the debug build, which optimizes less than the released one: what passes there passes in both.
- Before 016 → its janky-frame numbers then measure the finished drawing code. 016 doesn't depend on it.
- performance: critical flow → typing and scrolling; targets → product.md, measured in 016; volume → 20 copied texts, a full row of results; long lists → only visible rows are drawn, as today; heavy work → none; APK size → unchanged.
- testing: levels → the count on the emulator, the bounds in a JVM test; error case → AC7.
- testing: Verify scenario → `tools/e2e.sh`, plus the capture classes on both commits.

## Plan

## Result
- Approved: in session, 2026-12-30
