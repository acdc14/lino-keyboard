# 006 Language switch · languages · S

Goal: Switch between Spanish and English explicitly, with the layout (and later the dictionary) following and the choice remembered.
Depends on: typing/R2, typing/R3, typing/R4, typing/R10
Out of scope: choosing which languages are enabled (008; until then only the default from R1), dictionaries (010, which consumes the active language), system IME subtypes.
Verify: local (needs: KVM emulator)

## Requirements
ADDED languages/R1 One active language among the enabled ones. Default enabled (while no enabled list is stored): only the device language if Lino has a layout for it, else en; other languages are enabled by hand (008). The first time, active = the device language if enabled, else the first enabled. The layout follows the active language; other components (010) observe the same state.
- AC1 Nothing stored: device es (or es-MX) → enabled [es], es active; device en → [en], en active; device de → [en], en active · test: app/src/test/kotlin/io/github/acdc14/lino/language/ActiveLanguageTest.kt "default enabled language from device"
- AC2 Enabled es and en, device en, first start → en active; device de → es (first enabled) · test: app/src/test/kotlin/io/github/acdc14/lino/language/ActiveLanguageTest.kt "initial language from device"

ADDED languages/R2 Globe key in the letters bottom row, while visible (R6): tap → next enabled language in order, cycling; long-press → system input method picker. The space bar shows the active language name (`LANGUAGE_NAME`); a name that doesn't fit the space bar's width is drawn with its short form (`LANGUAGE_SHORT_NAME`, e.g. "Português (BR)") or ellipsized.
- AC1 es and en enabled, active es, tap globe → en layout, space shows "English"; tap again → es · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "globe cycles languages"
- AC2 Long-press globe → `showInputMethodPicker` called · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "long press opens ime picker"
- AC3 A fixture language with a long name, bottom row with emoji and globe at 360 dp → label fits the space bar (short form or ellipsis), never overlaps · test: app/src/test/kotlin/io/github/acdc14/lino/language/SpaceLabelTest.kt "long language name fits space bar"

ADDED languages/R3 Language swipe on space: while the cursor-on-space gesture is off (gestures/R3; until 014 lands, always), a horizontal swipe on space past the system touch slop switches language: right → next enabled language, left → previous, one switch per swipe; no space is typed. While the cursor gesture is on, the swipe belongs to it (gestures/R1). Ignored while touch exploration is on.
- AC1 es and en enabled, cursor gesture off, active es, swipe right on space → en, no space typed · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "space swipe switches language"
- AC2 es and en enabled, cursor gesture off, swipe left from en → es · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "space swipe left goes back"
- AC3 Cursor gesture on, swipe on space → language unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "space swipe yields to cursor gesture"
- AC4 Move below touch slop and lift → a space, language unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/language/LanguageSwitchTest.kt "small move on space types space"

ADDED languages/R4 The active language persists across keyboard and device restarts. A stored language that is no longer enabled or unknown → first enabled. Stored in a versioned local preferences store (atomic write, `.bak`, validated on load) that 008 and 009 reuse.
- AC1 es and en enabled, switch to en, restart the service → en active · test: app/src/test/kotlin/io/github/acdc14/lino/language/ActiveLanguageTest.kt "active language persists"
- AC2 Stored value "xx" → first enabled language, no crash · test: app/src/test/kotlin/io/github/acdc14/lino/language/ActiveLanguageTest.kt "unknown stored language falls back"
- AC3 Corrupt store file with a valid `.bak` → values restored from `.bak`; both corrupt → defaults · test: app/src/test/kotlin/io/github/acdc14/lino/prefs/PrefsStoreTest.kt "corrupt store recovers from bak"
- AC4 E2E (the test enables es and en in the prefs store first): type "hola" in es, switch to en, type "hi", restart the IME process → field "holahi", en layout shown · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/LanguageSwitchE2ETest.kt "type and switch language persists"

ADDED languages/R5 TalkBack: switching announces the new language name; the globe key's label names the next language (with one language, the input method picker it opens).
- AC1 es and en enabled, switch to en → announcement "English" · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "language switch is announced"

ADDED languages/R6 Globe visibility, decided at each keyboard show. One enabled language: the globe shows only while the system asks the keyboard to offer switching to another input method (`InputMethodService.shouldOfferSwitchingToNextInputMethod()` true), and then a tap opens the system input method picker; otherwise it is hidden, whatever the cursor gesture or touch exploration. Two or more enabled languages: hidden while the language swipe is active (R3); visible while the cursor gesture is on or touch exploration is on (swipes aren't a usable single-pointer alternative for screen-reader users). A hidden globe gives its width to the space bar, and long-press on space then opens the system input method picker.
- AC1 Cursor gesture off, es and en enabled, touch exploration off → no globe; space wider by the globe's width · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "globe hidden when language swipe active"
- AC2 Cursor gesture on, es and en enabled → globe visible · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "globe visible with cursor gesture"
- AC3 Cursor gesture off, es and en enabled, touch exploration on → globe visible and labeled · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "globe visible with touch exploration"
- AC4 One enabled language (the default, R1), system doesn't ask to offer switching → no globe, space wider by the globe's width; long-press space → `showInputMethodPicker` called · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "single language hides globe"
- AC5 Globe hidden, long-press space → `showInputMethodPicker` called; globe visible, long-press space → nothing special (space) · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "long press space opens picker when globe hidden"
- AC6 Bottom row at 360 dp, es and en, light and dark, in three cases: one language with the system not asking (no globe), one language with the system asking (globe), es and en enabled (no globe) → space widest, keys ≥ 32 × 48 dp hit area · manual: captures in `.evidence/006/`
- AC7 One enabled language, system asks to offer switching → globe visible; tap → `showInputMethodPicker` called, language unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "single language globe shows when system asks"
- AC8 One enabled language, touch exploration on (and, separately, cursor gesture on), system doesn't ask → no globe · test: app/src/test/kotlin/io/github/acdc14/lino/language/GlobeVisibilityTest.kt "single language hides globe with touch exploration"

## Lenses
security ✗ no personal data (language choice) · ui ✓ globe key, space label · data ✓ new preferences store · performance ✓ switch must not delay key feedback · ops ✗ · testing ✓

## Assumptions
- data: local saves → our own JSON preferences store with a `version` key, a `.bak` copy and validation on load (code.md, Local saves; decisions.md 2026-12-11); no migration (new store).
- data [!] deletes or transforms existing data → no (new store).
- Languages live inside the keyboard, not as system IME subtypes (simpler, one switch path).
- Swipe direction: right → next language, left → previous.
- Until 014 adds the cursor gesture, the language swipe is always active, so with several languages the globe shows only with touch exploration; with one language it shows only when the system asks to offer switching (R6).
- Default enabled = one language (owner, 2026-12-11, after approval; decisions.md): cycling through every supported language would be impractical as more are added. Until 008 ships there is no UI to enable a second language, so users get one language, no globe unless the system asks to offer switching (R6; then it opens the system picker), long-press on space for the picker, and no language swipe effect; tests and the E2E enable es and en explicitly in the prefs store.
- Globe with one language (owner, 2026-12-11, requirement change after re-approval): hidden unless the system asks to offer switching, as AOSP LatinIME does; one language is the common default, and the globe would only open the picker while taking the space bar's width.
- One language with touch exploration on follows the same rule (no globe unless the system asks): the globe's only action would be the picker, which TalkBack users reach with a long click on space (R6 AC5). With several languages, touch exploration still keeps the globe visible. (Owner confirmed 2026-12-11.)
- The system's answer is read at each keyboard show (`onStartInputView`), since it can change with the window and the enabled input methods; no listener between shows.
- Device language = the first locale of the system locale list, language part only (es-MX → es). Later locales in the list are ignored.
- The default is computed on each load while no enabled list is stored (008 stores it when the user changes languages), so it follows a device language change until then.
- An existing stored active language that is not enabled any more (e.g. en stored, device es) → first enabled (R4); the store is not rewritten until the next switch.
- The `.bak` keeps the previous good state; a user notice on recovery is not shown in the keyboard (settings are low sensitivity), only logged.

## Plan
1. `prefs/PrefsStore` (JSON file, version, `.bak`, validation).
2. `language/` active-language state and switching; default enabled list from the device locale (R1, amended 2026-12-11); globe key and visibility rules; space swipe and long-press; space label.
3. Accessibility announcement; E2E.
- Tests: as listed.

## Result
- Build: R1–R6 implemented; unit tests for every test AC pass; `.setout/run-check.sh` OK.
  - Preferences: own JSON store `prefs/PrefsStore` (owner's choice, decisions.md 2026-12-11), file `prefs.json` in app files: read synchronously when the keyboard starts, writes on one background thread (temp + atomic rename); only a file that validates becomes `.bak`. Key `active_language`. 008 and 009 reuse it; 008's settings app writes from another component, so it must make the keyboard re-read the store when it shows (or share one instance).
  - Globe: new `language` key type in the letters bottom row of es/en (`?123`, comma, globe 1, space 4, period, Enter); hidden → the space takes its width (5). Layouts gain an optional `shortName` (docs/layouts.md).
  - Space label drawn in the secondary text style; long names fall back to `shortName`, then an ellipsis.
  - Hold actions (globe; space while the globe is hidden) reuse the long-press timer and are TalkBack long clicks too.
  - Until 014, the cursor gesture is off, so the globe shows only with touch exploration or one enabled language (superseded by the R6 amendment below).
- Verify (local, KVM reference AVD 360 dp):
  - `tools/e2e.sh`: run 1 failed before the instrumentation, in the first-show-after-boot step (en): "navigation bar inset not found" (dumpsys parsing; that step doesn't touch 006's code). Run 2: E2E OK, 6 tests, `LanguageSwitchE2ETest` included (R4 AC4). The test restarts the keyboard by unbinding and selecting it again (`ime disable` / `ime set`): the IME runs in the instrumented process, which the test can't kill.
  - R6 AC6: bottom row with and without globe, es and en, light and dark, rendered from `KeyboardView` at 360 dp (Robolectric native graphics): `.evidence/006/robo-*.png`. Space widest (144 dp with globe, 180 dp without), every bottom key ≥ 36 × 58 dp hit area; space shows "Español" / "English".
- Review:
  - ui PASS: globe and space label match the spec in the captures (es/en, light/dark, 360 dp); theme paints only; new strings in en and es; globe labeled and kept with touch exploration; hold actions are TalkBack long clicks.
  - data PASS: temp + atomic rename, a valid `.bak` never overwritten by a corrupt file, `version` checked with a migration hook, values validated by `ActiveLanguage`, nothing sensitive, no backups. Notes: a crash between the two renames leaves only `.bak`, which load restores; `putString` is main-thread only.
  - performance CONCERNS: draw and touch paths allocate nothing; prefs writes run off the main thread. Concern: the first switch to a language parses its layout on the main thread. Not the case: the enabled list is built by loading each layout when the keyboard first shows, so a switch only reads the cache. Name lookups (`getIdentifier`) run per layout or size change and per TalkBack describe, never per frame.
  - testing PASS: R3 AC1 break (swipe commits the space) and R4 AC3 break (load skips `.bak`) both caught. `tracker.drop` in the swipe branch is redundant when the switch changes the layout (the layout change cancels all touches); kept for the case where no switch happens.

- Amended 2026-12-11 (owner, after Review): one language enabled by default (R1: the device language if supported, else en); 008 settings/R3 default to match. Re-approved by the owner in session the same day, with both defaults: the default follows the device language until languages are chosen in 008, and only the first system locale counts.
- Build (amendment): enabled list = stored key `enabled_languages` (comma-separated, 008 writes it), unknown entries dropped; nothing stored → only the device language if it has a layout, else en (`ActiveLanguage.enabled`). Unit tests enable es and en through the store (`ImeHarness` default; `languages = null` = nothing stored); new test R1 AC1. The E2E writes both to the prefs store with the keyboard unbound before opening it. `.setout/run-check.sh` OK.
- Verify (amendment): `tools/e2e.sh` run 1 failed in first-show: with one language the globe is visible, the space bar shifts, and the key-color sample at the screen's middle hit the space label's text. `tools/docker/first-show-check.sh` now samples at 2/5 of the width. Run 2: E2E OK, 6 tests, both first-show steps OK. Captures redone (`.evidence/006/robo-{es,en}-{light,dark}-{default,both}.png`): default = one language, globe visible, space 144 dp; both = no globe, space 180 dp; every bottom key ≥ 36 × 58 dp.
- Review (amendment):
  - ui PASS: default captures show one language with the globe between "," and space (space 144 dp), es+en shows no globe (space 180 dp); every bottom key ≥ 36 × 58 dp; globe labeled "Choose keyboard" with one language; R1 default matches the spec.
  - testing PASS: R1 AC1 breaks (es+en when nothing stored; device language without a layout) both caught by `ActiveLanguageTest` and `GlobeVisibilityTest`.
- Amended 2026-12-11 (owner, requirement change after re-approval): languages/R6, one enabled language → globe hidden unless the system asks to offer switching (`shouldOfferSwitchingToNextInputMethod()`); then a tap opens the picker. AC4 replaced, AC6 cases updated, AC7–AC8 added; 008 settings/R4 AC4 aligned. Spec back to `needs-approval`. Build, Verify (captures, `tools/e2e.sh` first-show sampling) and Review must be redone for R6.
- Re-approved by the owner in session 2026-12-11 (006 and 008), incl. one language + touch exploration → no globe; 014 gestures/R3 AC2–AC3 gained the "es and en enabled" precondition, approved by the owner the same day.
- Build (R6 amendment): `updateLanguageKeys` shows the globe with one language only while `shouldOfferSwitchingToNextInputMethod()` is true (read at each show; test hook `offerSwitching`, false in `ImeHarness`); several languages unchanged. Tests for AC4, AC7, AC8 in `GlobeVisibilityTest`. `.setout/run-check.sh` OK.
- Verify (R6 amendment): `tools/e2e.sh` OK, 6 tests, both first-show steps OK. Captures `.evidence/006/robo-{es,en}-{light,dark}-{one,one-asked,both}.png`: one = no globe, space 180 dp; one-asked = globe, space 144 dp; both = no globe, space 180 dp; every bottom key ≥ 36 × 58 dp.
- Review (R6 amendment):
  - ui PASS: captures match R6 (one / es+en: no globe, space 180 dp; one-asked: globe, space 144 dp); every bottom key ≥ 36 × 58 dp; theme only; picker label in en and es.
  - testing PASS: R6 AC4 break (one language always shows the globe) and AC7 break (ignores the system ask) both caught by `GlobeVisibilityTest`.
