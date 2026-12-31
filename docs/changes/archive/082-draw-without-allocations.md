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
- `ClipboardHistory`: the list is replaced, never changed, so reading it makes no copy; the clock is a `LongSupplier`, which doesn't box.
- `PanelView.bar()`: both panels lay out their bar buttons once and again only when something they depend on changes; `EmojiPanelView` does the same with its tabs. Drawing walks lists by index.
- `EmojiSearchBar`: ABC's bounds and each result go to a rectangle the view owns; what TalkBack or a press holds is still a new one.
- `SuggestionStripView`: what each slot draws of its word is kept until the word, its room or the paint changes.
- `SideStripView`, `ClearButton`: by index.
- Tests: `DrawAllocationE2ETest` (AC6, AC7), run on this branch and with the parent's code; "bounds given out never change" (AC8).
- Risks: a kept button that goes stale → every value it depends on is compared, AC8 and AC9 cover it; the emulator's counter is not stable → Assumptions.
- Order: code, unit tests, count on the emulator (parent and branch), captures of both, check.

## Result
- Approved: in session, 2026-12-30
- Spec recheck: 2026-12-31, against typing/R12, emoji/R2–R11, clipboard/R3 and suggestions/R5: still right. 081 touches three of the same views (their paints, not their drawing).
- Count (AC6, AC7; API 36, 3 runs each, the same every time): this branch, 0 objects in 100 draws in every state; the parent's code fails with: strip 700, a word too long 700, search results 2200, no results 200, no query 400, emoji panel 1000 (scrolled 900), clipboard empty 1700, with 20 texts 9000 (scrolled 9200), side strip 100; letters, popups and glide 0 on both. The view that makes one object per draw counts 100. The platform's text layout allocates nothing here, so nothing is discounted
- Captures (AC9; API 36): 276 before and 276 after, of the strip, both panels, their clear button, the search, one-handed mode and side margins, light and dark: the keyboard is equal pixel by pixel in all of them; only the test app's own cursor, underlines and counter differ. One pair (`two-en-light`) differed by up to 4 levels of 255 on every edge, unchanged keys included, and was equal when taken again. `.evidence/082/before/` and `.evidence/082/after/`
- Some capture runs stopped because the emulator's own keyboard (`com.android.inputmethod.latin`) crashed and its error dialog covered the screen; with the dialog closed they pass
- Verify: 2026-12-31, the count and the captures above
- performance: PASS with two notes, 2026-12-31: the kept bar does not compare the language of its text (the platform makes the views anew on a configuration change, so it cannot go stale); the count covers the states AC6 names, on a software canvas, and by reading the code the rest (undo, a pressed slot, tabs in the strip) creates nothing either
- testing: PASS, 2026-12-31: AC8 broken again another way (one rectangle shared by the search results) and caught; AC6 and AC7 judged by reading, their failure on the parent is above. Notes: nothing is discounted for the text layout because it creates nothing
