# 006 Language switch · languages · S

Goal: Switch between Spanish and English explicitly, with the layout (and later the dictionary) following and the choice remembered.
Depends on: typing/R2, typing/R3, typing/R4, typing/R10
Out of scope: choosing which languages are enabled (008; until then es and en), dictionaries (010, which consumes the active language), system IME subtypes.
Verify: local (needs: KVM emulator)

## Requirements
ADDED languages/R1 One active language among the enabled ones (default enabled: es, en). The first time, active = the device language if enabled, else the first enabled. The layout follows the active language; other components (010) observe the same state.
- AC1 Device in Spanish, first start → es active; device in German → es (first enabled) · test: app/src/test/kotlin/io/github/acdc14/lino/language/ActiveLanguageTest.kt "initial language from device"

ADDED languages/R2 Globe key in the letters bottom row, while visible (R6): tap → next enabled language in order, cycling; long-press → system input method picker. The space bar shows the active language name (`LANGUAGE_NAME`); a name that doesn't fit the space bar's width is drawn with its short form (`LANGUAGE_SHORT_NAME`, e.g. "Português (BR)") or ellipsized.
- AC1 Active es, tap globe → en layout, space shows "English"; tap again → es · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "globe cycles languages"
- AC2 Long-press globe → `showInputMethodPicker` called · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "long press opens ime picker"
- AC3 A fixture language with a long name, bottom row with emoji and globe at 360 dp → label fits the space bar (short form or ellipsis), never overlaps · test: app/src/test/kotlin/io/github/acdc14/lino/language/SpaceLabelTest.kt "long language name fits space bar"

ADDED languages/R3 Language swipe on space: while the cursor-on-space gesture is off (gestures/R3; until 014 lands, always), a horizontal swipe on space past the system touch slop switches language: right → next enabled language, left → previous, one switch per swipe; no space is typed. While the cursor gesture is on, the swipe belongs to it (gestures/R1). Ignored while touch exploration is on.
- AC1 Cursor gesture off, active es, swipe right on space → en, no space typed · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "space swipe switches language"
- AC2 Cursor gesture off, swipe left from en → es · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "space swipe left goes back"
- AC3 Cursor gesture on, swipe on space → language unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "space swipe yields to cursor gesture"
- AC4 Move below touch slop and lift → a space, language unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "small move on space types space"

ADDED languages/R4 The active language persists across keyboard and device restarts. A stored language that is no longer enabled or unknown → first enabled. Stored in a versioned local preferences store (atomic write, `.bak`, validated on load) that 008 and 009 reuse.
- AC1 Switch to en, restart the service → en active · test: app/src/test/kotlin/io/github/acdc14/lino/language/ActiveLanguageTest.kt "active language persists"
- AC2 Stored value "xx" → first enabled language, no crash · test: app/src/test/kotlin/io/github/acdc14/lino/language/ActiveLanguageTest.kt "unknown stored language falls back"
- AC3 Corrupt store file with a valid `.bak` → values restored from `.bak`; both corrupt → defaults · test: app/src/test/kotlin/io/github/acdc14/lino/prefs/PrefsStoreTest.kt "corrupt store recovers from bak"
- AC4 E2E: type "hola" in es, switch to en, type "hi", restart the IME process → field "holahi", en layout shown · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/LanguageSwitchE2ETest.kt "type and switch language persists"

ADDED languages/R5 TalkBack: switching announces the new language name; the globe key's label names the next language.
- AC1 Switch to en → announcement "English" · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "language switch is announced"

ADDED languages/R6 Globe visibility: hidden while the language swipe is active (R3), and the space bar takes its width; visible while the cursor gesture is on, while touch exploration is on (swipes aren't a usable single-pointer alternative for screen-reader users), and with only one enabled language (then a tap opens the system picker). While the globe is hidden, long-press on space opens the system input method picker.
- AC1 Cursor gesture off, two languages, touch exploration off → no globe; space wider by the globe's width · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "globe hidden when language swipe active"
- AC2 Cursor gesture on → globe visible · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "globe visible with cursor gesture"
- AC3 Cursor gesture off, touch exploration on → globe visible and labeled · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "globe visible with touch exploration"
- AC4 One enabled language → globe visible; tap → `showInputMethodPicker` called · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "single language globe opens picker"
- AC5 Globe hidden, long-press space → `showInputMethodPicker` called; globe visible, long-press space → nothing special (space) · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "long press space opens picker when globe hidden"
- AC6 Bottom row with and without globe at 360 dp, es and en, light and dark → space widest, keys ≥ 32 × 48 dp hit area · manual: captures in `.evidence/006/`

## Lenses
security ✗ no personal data (language choice) · ui ✓ globe key, space label · data ✓ new preferences store · performance ✓ switch must not delay key feedback · ops ✗ · testing ✓

## Assumptions
- data: local saves → DataStore Preferences with a `version` key, a `.bak` copy and validation on load (code.md, Local saves); no migration (new store).
- data [!] deletes or transforms existing data → no (new store).
- Languages live inside the keyboard, not as system IME subtypes (simpler, one switch path).
- Swipe direction: right → next language, left → previous.
- Until 014 adds the cursor gesture, the language swipe is always active, so the globe is hidden unless touch exploration is on or one language is enabled.
- The `.bak` keeps the previous good state; a user notice on recovery is not shown in the keyboard (settings are low sensitivity), only logged.

## Plan
1. `prefs/PrefsStore` (DataStore, version, `.bak`, validation).
2. `language/` active-language state and switching; globe key and visibility rules; space swipe and long-press; space label.
3. Accessibility announcement; E2E.
- Tests: as listed.

## Result
Pending.
