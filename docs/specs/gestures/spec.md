# gestures

- R1 Cursor on space: while its setting is on, once a horizontal move on space passes the system touch slop, the cursor moves one character per gesture step (a token in `design-system.md`) left or right, within the text bounds; lift ends it without typing a space. While it's off, the same swipe switches language (languages/R3). (014)
  - AC1 "hola|" + swipe left 2 steps → cursor between "ho" and "la", no space typed · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "space swipe moves cursor"
  - AC2 Cursor at start, swipe left → stays at start · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "stops at text bounds"
  - AC3 Move below touch slop, lift → a space is typed · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "small move is a tap"
  - AC4 Setting off, swipe right on space → cursor unchanged, next language active · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "setting off gives swipe to language switch"
- R2 Delete words by swiping: while its setting is on, sliding left from delete selects whole words before the cursor, one more per step (the selection shows in the field); sliding back right selects fewer; lift deletes the selection; back to the start and lift deletes nothing. While it's off, delete behaves as typing/R6 only. (014)
  - AC1 Setting on, "uno dos tres|" + swipe left 2 steps, lift → "uno " · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "deletes selected words"
  - AC2 Setting on, swipe left 2 steps, back to start, lift → text unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "returning cancels"
  - AC3 Setting off (default), swipe left from delete → no word selection; at most the single delete of typing/R6 · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/DeleteSwipeTest.kt "off by default"
- R3 Settings in the Typing section, one per gesture: "Move cursor with space" (default on) and "Delete words by swiping from delete" (default off). They don't interact: different start keys. Turning "Move cursor with space" off makes space swipes switch language and hides the globe (languages/R6). Both gestures are ignored while touch exploration (TalkBack) is on, so explore-by-touch keeps working. (014)
  - AC1 Empty store → cursor gesture on, delete gesture off · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "gesture defaults"
  - AC2 es and en enabled, cursor gesture off → globe hidden at next show; on → globe visible · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "globe follows cursor gesture setting"
  - AC3 es and en enabled, touch exploration on → both gestures ignored, globe visible · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/SpaceSwipeTest.kt "off with touch exploration"
  - AC5 Settings rows at 360 dp, en and es, light and dark · manual: captures in `.evidence/014/`
