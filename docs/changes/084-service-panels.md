# 084 Service split: emoji and clipboard · project · M

Goal: What the emoji panel, its search and the clipboard panel need leaves `LinoInputMethodService` for two controllers, with no change in behavior.
Depends on: 083 (project/R9), emoji/R2, R3, R4, R6 (009, 076), clipboard/R1, R2, R3 (059), suggestions/R8 (027), field-layouts/R8 (069), theme/R7 (086)
Out of scope: the typing state (085); which panel is open and what leaving it does to the word, which stay in the service; the views of the panels and their motion (086); the leftovers of the audit's architecture section; new features and fixes; version bump and release.
Verify: local (needs: KVM emulator)

Second of three. A defect found on the way is reported and classified, never fixed here.

## Requirements
MODIFIED project/R9: the list of jobs with a class of their own adds:
  - emoji: loading the catalog, its search and the strip's matcher, a failed load and when it is tried again, the search's query and results, the recents and what the panel shows of them (emoji/R3, R4, R6);
  - clipboard: when copies are captured and when it stops, the focus log, what the panel lists, deleting, clearing and undoing (clipboard/R1, R2, R3).

  The service keeps writing the chosen emoji or text into the field. AC2 to AC5 unchanged.
- AC1 As it was, and the service's source names none of `EmojiCatalog`, `EmojiSearch`, `EmojiMatcher`, `ClipboardCapture`, `ClipboardHistory` and `FocusLog` · test: app/src/test/kotlin/io/github/acdc14/lino/ime/ServiceStructureTest.kt "each job lives in its class"
- AC6 Emoji controller alone, with a loader held by the test: asked twice while loading → one load; it fails → the search says so, the stored recents are untouched, and a new field or opening the panel tries again; it loads with the panel open → the panel's recents keep their order · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiControllerTest.kt "load, failure and retry"
- AC7 Emoji controller alone: letters, space and delete on the query, a delete on an emoji of several code points included → the query and its results; nothing goes to the field, and leaving forgets the query · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiControllerTest.kt "the query stays in the keyboard"
- AC8 Clipboard controller alone, with a fake system clipboard: history off → the clipboard is never asked for; on → captures; turned off with the panel open → history erased and the panel closed; the panel closes → its texts leave the view when its fade ends, or at once when the keyboard hides (theme/R7) · test: app/src/test/kotlin/io/github/acdc14/lino/clipboard/ClipboardControllerTest.kt "capture follows the setting"
- AC9 AC4 and AC5 hold for this change too: existing tests pass with no assertion touched · test: tools/check.sh, tools/e2e.sh

## Security
- Copied texts and the emoji query stay in memory only, never in a log: the existing privacy tests pass as they are (`PrivacyTest`, `ClipboardCaptureTest`).
- The panel's list is emptied when it closes, its fade included (086), and nothing is captured with the setting off (AC8).
- No text shown while the device is locked: the check before inserting stays (clipboard/R3).

## Lenses
security ✓ copied texts move to another class · ui ✗ · data ✗ the stored recents keep their format and key · performance ✓ opening the emoji panel · ops ✗ · testing ✓

## Assumptions
- Two controllers, not one per panel and one for the search: the search and the panel share the catalog and the recents.
- As in 083: no line count as a criterion, names are the Plan's, after 016.
- security: new personal data → none; same data, places and retention as `docs/security.md`; external input → the system clipboard, read by the same class as today; dependencies → none.
- performance: critical flow → the emoji panel; the catalog still loads off the main thread, once, at the same moments; measured in 085.
- testing: levels → JVM tests for each controller and the existing ones through the service; error cases → a failed load, an empty list, a copy that expires with the panel open.
- testing: Verify scenario → `tools/e2e.sh`; on the emulator, emoji panel, search and clipboard panel opened, used and left, with a rotation in between.

## Plan

## Result
- Approved: in session, 2026-12-30
