# 083 Service split: feedback, headphones and gestures · project · S

Goal: Sound and vibration, the headphones check of password fields and the cursor and delete gestures leave `LinoInputMethodService` for classes of their own, with no change in behavior.
Depends on: 016, 086, typing/R9, R10 (004, 071), settings/R4 (008), gestures/R1, R2, R4 (014, 046)
Out of scope: the emoji and clipboard parts (084); the typing state (085); `KeyboardView` and `SettingsScreen`; the leftovers of the audit's architecture section; new features and fixes; version bump and release.
Verify: local (needs: KVM emulator)

First of three changes (083, 084, 085) that split the service, 1674 lines today, from the safest part to the riskiest. It holds the input method's lifecycle, the writing of text, and about ten other jobs that share only the file.

A defect found on the way is reported and classified, never fixed here: the behavior stays, defect included.

## Requirements
ADDED project/R9 Structure of the input method service: `LinoInputMethodService` holds the system's callbacks, the wiring of the views and the writing of text; each of these jobs has a class of its own that never refers to the service, gets what it needs from outside and can be created in a test without one:
  - sound and vibration, with the user's overrides (typing/R9, settings/R4);
  - headphones in password fields: outputs, when keys are obscured, the hint (typing/R10);
  - cursor and delete gestures on the field, with the state of the one under way (gestures/R1, R2, R4).
- AC1 The service's source → names no class of the platform's audio, vibration or haptics, nor `Gestures` or `AddressParts`; no other class of the app names the service, as today · test: app/src/test/kotlin/io/github/acdc14/lino/ime/ServiceStructureTest.kt "each job lives in its class"
- AC2 Headphones class alone, with fake outputs: password field without them → obscured and one hint; they connect and go → names back, neutral again, no second hint; field left → outputs no longer listened to · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PasswordSpeechTest.kt "labels and hint follow the outputs"
- AC3 Gesture class alone, with a fake field: select three words and lift; select and slide back to none; start with text selected; a new field in the middle of one → same text and selection as today; it asks for the pending typing state to end once per gesture on delete, and at each step on the cursor · test: app/src/test/kotlin/io/github/acdc14/lino/gestures/FieldGesturesTest.kt "gestures edit the field"
- AC4 The existing tests → pass, with no change but moved names, imports and how `ImeHarness` reaches a moved seam; no assertion touched · test: tools/check.sh
- AC5 Full E2E → passes with no test changed · test: tools/e2e.sh

## Lenses
security ✗ password labels only move, their tests stay (AC4) · ui ✗ · data ✗ · performance ✓ code on the path of every key · ops ✗ · testing ✓

## Assumptions
- After 016, as the roadmap said: 016 adds its timings to this file, has work under way on it, and gives the speed to compare with. If the owner wants the split first, three things change: 016's edits to the service have to be placed again in the new classes; a slowdown brought by the split can't be told from what was there before; and 085 AC5 has no numbers to compare with, so it moves to 016.
- The line count isn't a criterion: what counts is which jobs are gone (AC1). Result gives it as a fact.
- Names of classes and files are the Plan's; if they differ from the tests named here, only the `test:` targets change.
- The gesture class only asks for the pending state to end; what that ends stays in the service until 085.
- performance: critical flow → key feedback; same calls in the same frame, no new thread or IO (typing/R12 AC5 stays); measured once for the three changes in 085.
- testing: levels → JVM tests for each class and the existing ones through the service; error cases → a field that disappears mid-gesture, no audio service.
- testing: Verify scenario → `tools/e2e.sh`; by hand on the emulator, both gestures.

## Plan

## Result
- Approved: in session, 2026-12-30
