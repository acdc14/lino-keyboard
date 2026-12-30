# 077 Back in the panels · emoji, clipboard · S

Goal: Back, by key or gesture, leaves the emoji panel, its search or the clipboard panel for the letters with the keyboard still open, on Android 16 too.
Depends on: 067 (`leavePanel`, suggestions/R7), emoji/R2, R3 (009, 049), clipboard/R3 (059)
Out of scope: Back with the letters or symbols shown, an open popup or the comma's menu, which stays the system's; an animation of our own for the gesture; a restart keeping the panel (069); Back in settings; version bump and release.
Verify: local (needs: KVM emulator, API 36 and API 29)

Escaped defect, found while verifying 067. Type: bug (009, 049, 059). emoji/R2, emoji/R3 and clipboard/R3 say that Back leaves the panel or the search; clipboard/R3 AC5 adds "keyboard still open".

| Case on `fbd45d0`, Back as a key (`input keyevent 4`) | Result | How it is known |
|---|---|---|
| emoji panel or search, API 36 | the whole keyboard hides; the field keeps the focus | reproduced on the emulator, 2 of 2 each |
| clipboard panel, API 36 | the same expected | read in the code (same path), not tried |
| the back gesture; API 29 | unknown | not tried |

Cause, read in the `android16-release` sources, not confirmed on a device: the service handles Back only in `onKeyDown`. In an app with predictive back on (the default when it targets 36, on Android 16), Back goes to callbacks, not to the keyboard as a key. The keyboard's default callback is registered as the system's when Lino has predictive back on too, and the app's window then hides the keyboard itself, without calling `onKeyDown`. The JVM tests call `onKeyDown` directly, so they pass, and no E2E test presses Back there.

## Requirements

MODIFIED emoji/R2 Panel: after "ABC and back leave the panel on the letters page, also when it was opened from symbols" adds "Back, by key or gesture, does the same in the panel, its search (to the letters, not to the panel) and the clipboard panel, on every supported Android version and whether or not the app uses predictive back: the keyboard stays open, nothing is typed or deleted, and the word at the cursor goes on (suggestions/R7). One Back is one step: the next one hides the keyboard. The keyboard takes Back only while one of the three is open; with the letters, Back and its animation are the system's." Rest unchanged. emoji/R3 and clipboard/R3 keep their text.
- AC1 to AC6 unchanged.
- AC7 E2E, API 36: "ho", emoji panel, Back → letters shown, field "ho"; "la" → "hola"; search open with "ga" in the query, Back → letters, not the panel, field still "hola"; Back again → keyboard hidden; fails on the parent commit · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/EmojiE2ETest.kt "backLeavesThePanelAndTheSearch"
- AC8 Fake dispatcher, "ho", then each of panel, search (its `?123` page too) and clipboard panel: one callback registered while open, still one from panel to search and back; invoked → letters, field "ho", current word "ho", none registered; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PanelBackTest.kt "back is taken only while a panel is open"
- AC9 Each of the three open, then each way out it has: ABC, a copy inserted, clipboard history turned off, another field, keyboard hidden, view created again, service destroyed → none registered; opened again → exactly one. Letters and symbols, never opened → none · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PanelBackTest.kt "every way out gives back to the system"
- AC10 One Back that arrives twice, key then callback and callback then key release, or a callback that arrives with the letters already shown → one step: letters, keyboard not hidden, field unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PanelBackTest.kt "one back is one step"
- AC11 Android without the callback (SDK 29 to 32, injected) → none registered, no error; the Back key leaves each of the three for the letters, and with the letters it goes to the system · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PanelBackTest.kt "older versions use the key"

MODIFIED clipboard/R3 Panel: text unchanged, one more test.
- AC1 to AC10 unchanged (AC9 and AC10 are 063's).
- AC11 E2E, API 36: "ho", clipboard panel with one copy, Back → letters shown, field "ho"; Back again → keyboard hidden; fails on the parent commit · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/ClipboardE2ETest.kt "backLeavesThePanel"

## Lenses
security ✗ no input, data or permission; nothing logged · ui ✓ system back; no new element, copy or motion · data ✗ · performance ✗ one registration per panel opened · ops ✗ · testing ✓

## Assumptions
- Fix → while one of the three is open, an own `OnBackInvokedCallback` on the keyboard window's dispatcher (API 33+), removed on every way out; `onKeyDown` stays, for API 29 to 32 and for apps without predictive back, where the key still arrives.
- API 33 to 35 → predictive back is off by default for Lino there, so the system refuses our callback (a warning in its log) and Back should arrive through `onKeyDown`. Read in the sources; there is no emulator image for them in the project, so not verified.
- Priority → `PRIORITY_OVERLAY`. In the sources the system's own keyboard callback ends up at `PRIORITY_DEFAULT` in the app's window, where the last one registered wins; a higher priority doesn't depend on that order. To be proved on the emulator first thing in Build, before the rest (AC7).
- Fallback if ours isn't called first → predictive back off in the manifest (`android:enableOnBackInvokedCallback="false"`), so the system calls `onKeyDown` again. In the sources the keyboard reads only the `<application>` value, so on the `<service>` it would do nothing: it goes on `<application>`, with `SettingsActivity` set to `true`. Not recommended: the keyboard loses the system's animation when Back hides it, which this spec keeps, so it goes to the owner before being used.
- Who holds the registration → the service, not the view: a view created again starts on the letters and can't tell that one was registered.
- Two very quick Backs → the second may arrive before the system knows the panel closed; it does nothing, and the next one hides the keyboard.
- 069, built later, keeps the panel in a restart → it must keep Back too; Close leaves it as pending in 069's Plan.
- ui: navigation → system back, as already specified. Motion → none for leaving a panel, as with ABC.
- testing: levels → Robolectric with a fake dispatcher for the registration; E2E for the real Back, which is the regression test. Failure cases → AC9, AC10.
- testing: Verify scenario → `tools/e2e.sh` (API 36) and `tools/e2e.sh --benchmark` (the minified build, API 36 and 29). By hand on both, in the three: the Back key and, with gesture navigation, the edge swipe, over the app and over the keyboard, completed and cancelled (cancelled → the panel stays). On API 36 also in an app without predictive back, and Back with the letters, compared with the parent commit.

## Plan
1. First, on the API 36 emulator: `EmojiE2ETest` "backLeavesThePanelAndTheSearch" and `ClipboardE2ETest` "backLeavesThePanel", without and with the callback.
2. `PanelBack` (new): takes Back from the system once while something is open; `WindowBack` is the keyboard window's dispatcher, on Android 13 and later.
3. `LinoInputMethodService.setMode` says when something is open; a new view and `onDestroy` say it isn't. The callback calls `leavePanel`, and does nothing with the letters already there.
- Tests: emoji/R2 AC7 and clipboard/R3 AC11 on the emulator; AC8 to AC11 in the new `PanelBackTest`.
- Risks: the system calls its own callback first (step 1 tells; the fallback goes to the owner); a registration left behind (AC9).

## Result
- Approved: in session, 2026-12-29
- Spec recheck: 2026-12-29 · still right
- Build, step 1: on API 36 the system calls `PRIORITY_OVERLAY` first: Back reaches the keyboard with the key and with the gesture. The fallback isn't needed
- Regression: on API 36, with the parent's service, `EmojiE2ETest` "backLeavesThePanelAndTheSearch" and `ClipboardE2ETest` "backLeavesThePanel" fail after Back, 2 of 2 each: the letters aren't there. With the change they pass, 5 of 5 each. On API 29 both builds pass, as expected: the key arrives there
- Verify: API 36, "te", then the panel, the search and the clipboard panel. The parent hides the keyboard with the key and with the edge swipe over the app, 6 of 6; the change goes back to the letters, 6 of 6, and the next Back hides it. A cancelled swipe keeps the panel. With the letters, both builds do the same
- Verify, an app without predictive back (target SDK 24) on API 36, panel open: the key goes to the letters on both builds; the swipe hides the keyboard on the parent and goes to the letters with the change; the next Back hides it
- Verify, API 29, edge swipe over the app: letters from the search, 3 of 3 on both builds, and from the panel; cancelled → the panel stays. The clipboard panel only with the key (its E2E). Twice the emulator gave the swipe to the app as a touch, and once, right after an instrumentation run, the keyboard didn't open for 40 s; neither came back, and on API 29 the change registers nothing
- Found in Verify: on this emulator an edge swipe that starts over the keyboard isn't a Back, on either build and with the letters too. So it's the system's, and "over the keyboard" couldn't be checked
- Review: ui CONCERNS · every way out gives Back back to the system, one Back is one step; not checked: Back with TalkBack on, and API 33 to 35 (no emulator image)
- Review: testing FAIL → fixed → PASS · broke AC9 (nothing released when the service ends or a view is created again): its test fails. AC10's test didn't see a late Back hiding the keyboard; now it does, and fails with the two breaks that got through
