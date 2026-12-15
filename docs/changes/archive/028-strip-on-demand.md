# 028 Suggestion strip on demand · suggestions · M

Goal: Each time the keyboard opens, the suggestion strip starts hidden so the app behind gets its room; it appears once, the first time it has something to show, and stays until the keyboard closes.
Depends on: suggestions/R5, suggestions/R7 (011), learning/R6 (026), typing/R8, typing/R11 (003, 018), settings/R4 (024 heights, 025 number row), field-layouts/R1 (007)
Out of scope: a setting to keep the strip always visible; hiding the strip again while the keyboard stays shown; a show or hide animation; the strip's height and contents; the emoji slot itself (027, which plugs into "needed" below when it lands); pads and fields without suggestions (unchanged: no strip).
Verify: local (needs: KVM emulator for E2E and a screen recording)

## Requirements
ADDED suggestions/R9 Strip on demand: each time the keyboard window is shown, the strip starts hidden: the keys keep their place, and the app gets the strip's height back (the IME's content and visible insets start at the keys, typing/R8). The strip appears the first time it is needed, in the same frame as that content: the current word (suggestions/R7, typed or reached by moving the cursor) has at least one candidate; or the add icon applies (learning/R6); or, once 027 is done, an emoji matches (suggestions/R8). A typed word alone, without candidates, add icon or emoji, doesn't show it. Once shown it stays, blank when it has nothing, until the keyboard window is hidden; moving to another field, switching language, layer or emoji panel, or rotating while the keyboard stays shown don't hide it. Fields whose policy turns suggestions off show no strip (suggestions/R5); back in a field that allows them while the keyboard stays shown, it shows again if it had appeared. While hidden, the emoji panel opens with no strip above it; once shown, the panel keeps the blank strip above it as today. Appearing moves the insets up by the strip height exactly once and never moves the keys. Nothing is announced when it appears; its slots are accessibility nodes only while it is shown. The state is kept in memory only.
- AC1 Show the keyboard in an empty text field → strip not shown; content and visible top insets at the top of the keys' area (no strip height) · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripOnDemandTest.kt "strip hidden when the keyboard opens"
- AC2 Learning Off: type "zzq" (no candidates) → still hidden; then type "cancio" → strip shown with "canción" in the frame its results arrive · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripOnDemandTest.kt "strip appears with the first candidates"
- AC3 Field with text "hola mundo", keyboard opened, cursor placed inside "mundo" → strip shown with its candidates · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripOnDemandTest.kt "strip appears when the cursor enters a word"
- AC4 Manual mode, type "zorblat" (no candidates, addable) → strip shown with the add icon · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripOnDemandTest.kt "add icon shows the strip"
- AC5 Strip shown, then: delete the word; move focus to another text field; switch language; open and close the symbols page and the emoji panel; rotate → strip still shown (blank where nothing to show), insets unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripOnDemandTest.kt "strip stays until the keyboard hides"
- AC6 Strip shown, keyboard window hidden (back, or the app hides it), then shown again → strip hidden · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripOnDemandTest.kt "strip resets when the keyboard hides"
- AC7 Strip appears → keys' top in window coordinates unchanged; content and visible top insets move up by the strip height once; touchable region includes the strip; no second inset change while typing on · test: app/src/test/kotlin/io/github/acdc14/lino/ime/InsetsTest.kt "strip appears without moving the keys"
- AC8 Strip shown in a text field, focus moves to a password field → no strip; back to the text field (keyboard still shown) → strip shown again · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripOnDemandTest.kt "policy fields never show the strip"
- AC9 Emoji panel opened before the strip appeared → no strip above the panel; opened after → blank strip above it as today · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "panel follows strip visibility"
- AC10 Each height (low, normal, high), number row on and off, portrait and landscape, at 360 dp → hidden at show; when it appears it sits right above the top row (the number row when on), keys' geometry and hit areas unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripOnDemandTest.kt "heights and number row keep keys in place"
- AC11 Key that brings the first candidates, with the engine's results delayed (fake) → the character commits and its pressed state draws without waiting; the strip appears when results arrive · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/StripOnDemandTest.kt "appearing never delays key feedback"
- AC12 TalkBack: hidden strip → no strip nodes and no announcement; after it appears → slot nodes labeled per suggestions/R5 AC4, still no announcement · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "hidden strip exposes no nodes"
- AC13 E2E: focus the host's text field → no strip; type "cancio" → strip appears with "canción"; tap it → field "canción " · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SuggestionsE2ETest.kt "stripAppearsWhenNeeded"
- AC14 Screen recording at 360 dp, light and dark, in the test host (resizing layout): open the keyboard, type until the strip appears, keep typing, switch fields, close and reopen → one height change per opening, no flicker, keys never move · manual: `.evidence/028/`

## Mockup
```
Keyboard opened                 First candidates                Until the keyboard closes
 app ...........                 app .........                   app .........
 app ...........                ┌───────────────────────────┐   ┌───────────────────────────┐
┌───────────────────────────┐   │ cancio │ canción │ cancion │   │        │         │         │  ← blank, kept
│ [q][w][e][r][t][y]...     │   │ [q][w][e][r][t][y]...     │   │ [q][w][e][r][t][y]...     │
│ ...                       │   │ ...                       │   │ ...                       │
```

## Lenses
security ✗ no permissions, personal data, input or network; state in memory only · ui ✓ the strip's visibility and the keyboard's height change, TalkBack exposure · data ✗ nothing persisted · performance ✓ typing is a critical flow: the reveal happens mid-typing and triggers one host relayout · ops ✗ · testing ✓

## Assumptions
- Owner decision (2026-12-14): hidden at each open, shown the first time needed, kept until the keyboard closes. Requirement change from daily use, not an escaped defect.
- "Needed" (recommended, confirmed by approval): any candidate, the add icon, or an emoji (027). The typed word alone is not enough: echoing it gives nothing to tap, and it would show the strip on the first letter of every message, which defeats the goal.
- "Keyboard closes" = the keyboard window is hidden (`onWindowHidden`), not a field change with the keyboard still up: the IME restarts input on every field change, so resetting there would bring back the height jumps the owner wants to avoid.
- Rotation keeps the state (it lives in the service, not the view).
- No animation when the strip appears: typing feedback is immediate (design system, Patterns), and the host app animates its own resize from the insets. ui lens "none needs a reason".
- No TalkBack announcement: the candidates are found by touch like today, and an announcement on every first word would be noise; owner may ask for one ("Suggestions available") at approval.
- No setting: the owner's rule applies to everyone; a "keep the strip visible" option can be a later change.
- 027 lands independently: if it is done first, Build includes its emoji in "needed"; if not, 027's Build does (its strip slot is part of the strip content).
- ui: screens and states → strip hidden, shown with content, shown blank. Components → suggestion strip (design-system.md text updated: hidden at open, shown when needed). Motion → none (above). Copy → none. Layout → 360 dp; heights 024 and number row 025 per AC10. Accessibility → common mode; AC12.
- performance: the reveal is driven by the engine's results on the main thread, outside the touch-down path (typing/R12); one `requestLayout` and one insets update per opening.
- testing: Robolectric for visibility, insets and accessibility with the existing IME harness and fake engine; E2E for the critical typing flow; the feel (no flicker) in a recording.

## Plan
1. `ime/LinoInputMethodService.kt`: a per-show `stripShown` flag, set by the first needed content, cleared in `onWindowHidden`; passed to `ImeFrame`.
2. `ime/ImeFrame.kt`: strip visibility = suggestions allowed ∧ shown ∧ mode ≠ search; `contentTop` and measure follow it; `onComputeInsets` re-run on change.
3. `suggest/SuggestionStripView.kt`: report whether a result has content (candidates, add icon, later emoji).
4. `docs/design-system.md`: suggestion strip component text.
- Tests: R9 AC1–AC13 as listed.
- Risks: hosts that react to insets slowly may show one frame of gap; first-show inset logic (018, 022) must stay intact (typing/R11 AC4–AC6 rerun in Verify via `tools/e2e.sh`).

## Result
- Build: done. Tests for every `test:` AC added; debug and release unit tests and the check pass.
  - "Needed" includes 027's emoji (strip slot while typing, or the just-typed word's emoji after a space) and a pending correction (it fills the center slot).
  - Existing strip tests now reveal the strip first; the test harness lays the frame out after `idle()`, as the next layout pass would.
  - The frame stays bottom-anchored: at heights where the popup band is shorter than the strip, the window grows by the difference and the keys keep their screen position (AC7 and AC10 measure from the bottom).
- Verify: `tools/e2e.sh` on the reference emulator.
  - First show (typing/R11 AC4–AC6, R14): passes, keyboard drawn right above the nav bar. `first-show-check.sh` now expects no strip at first show.
  - `stripAppearsWhenNeeded` (AC13) passes.
  - Two failures are outside 028. `LearningE2ETest.manualAddFromStrip` passes when rerun alone. `SettingsAccessibilityTest` also fails on `main`, at a different step each run ("Key sound", "Learned words" not shown). Its error report crashed with an NPE (`getMessage(null)`) and now uses `Locale.ENGLISH`. Escaped defect: flaky settings E2E, to fix in its own change.
  - AC14: screen recording plus captures in light and dark (`.evidence/028/`, `StripOnDemandCaptureE2ETest`). Hidden at open, appears above the keys with "canción" without moving them, kept on another field, hidden again after closing and reopening.
- Review:
  - ui: PASS — captures match R9; keys unmoved, strip hidden at open and after reopen, design-system text updated.
  - performance: PASS — reveal flips flags in the main-thread result callback, outside touch-down; one requestLayout per opening; no new allocation.
  - testing: PASS — AC2 break fails its test (and 7 dependents); AC6 break fails only its test; tree clean after restore.
- Check: `.setout/run-check.sh` passes (b044a0a).
