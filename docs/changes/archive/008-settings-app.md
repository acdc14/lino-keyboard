# 008 Settings app · settings · M

Goal: A small Compose settings app to set up the keyboard and choose languages, look, feedback and typing options, persisted and applied the next time the keyboard shows.
Depends on: theme/R4, theme/R5, theme/R6, editing/R2, editing/R3, editing/R4, languages/R1, languages/R4, languages/R6
Out of scope: autocorrect toggle (012), word learning section (013), gesture toggles (014: two rows in Typing; the cursor-on-space toggle also decides the space swipe and the globe, languages/R3 and R6), privacy notice text (015), in-app UI language picker on Android 10–12.
Verify: local (needs: KVM emulator)

## Requirements
ADDED settings/R1 Settings activity (Compose Material 3, `LinoTheme`), opened from the launcher (placeholder icon) and from the system keyboard settings. One scrolling screen with sections Setup, Languages, Appearance, Typing, Feedback, About; system back closes sub-screens and dialogs; state survives rotation and process death.
- AC1 Launch from launcher and from the input method's settings entry → settings screen · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsE2ETest.kt "settings opens from launcher and ime"
- AC2 Rotate with a dialog open → dialog and scroll position kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "state survives recreation"

ADDED settings/R2 Setup card: Lino not enabled → "Enable Lino Keyboard" opens the system input method settings; enabled but not current → "Choose Lino Keyboard" opens the system picker; enabled and current → card hidden. Re-evaluated on resume.
- AC1 Each of the three states → matching card or none · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SetupCardTest.kt "setup card follows ime state"

ADDED settings/R3 Preferences (one versioned store, languages/R4; unknown or invalid value → that key's default):

| Setting | Values | Default |
|---|---|---|
| Languages | es, en (at least one) | the device language if supported, else en (languages/R1) |
| Theme | system, light, dark | system |
| Palette | Lino, dynamic (API 31+), extras (theme/R2) | Lino |
| Sound | system, on, off | system |
| Vibration | system, on, off | system |
| Vibration intensity (when on) | soft, medium, strong | medium |
| Key press popup | on, off | on |
| Auto-capitalization | on, off | on |
| Double space → period | on, off | on |
| Number row always visible | on, off | off |
| Keyboard height | low, normal, high (row pitch, theme/R1) | normal |
| Long-press delay | short, normal, long (editing/R2) | normal |

- AC1 Empty store → every default above; Languages: device es → only es, device de → only en · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "defaults"
- AC2 Invalid stored value for a key → that key's default, others kept · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "invalid value falls back per key"
- AC3 Unchecking the last enabled language → not allowed, message says why · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LanguagesSettingTest.kt "last language cannot be disabled"
- AC4 Dynamic on API 30 → not listed · test: app/src/test/kotlin/io/github/acdc14/lino/settings/AppearanceSettingTest.kt "dynamic hidden below 31"
- AC5 Vibration not "on" → intensity disabled · test: app/src/test/kotlin/io/github/acdc14/lino/settings/FeedbackSettingTest.kt "intensity only when vibration on"

ADDED settings/R8 Languages sub-screen: the main screen shows one summary row (enabled languages in cycle order, truncated with "+N" when they don't fit) that opens a sub-screen with one row and checkbox per available language, scrolling, in cycle order. The main screen's height doesn't depend on how many languages exist.
- AC1 Summary row → enabled languages in order; tap → sub-screen with one row per available language · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LanguagesSettingTest.kt "summary row opens languages sub-screen"
- AC2 Fake catalog of 12 languages at 360 dp → main screen unchanged, summary truncated with "+N", sub-screen scrolls · test: app/src/test/kotlin/io/github/acdc14/lino/settings/LanguagesSettingTest.kt "many languages keep main screen compact"

ADDED settings/R9 Palette sub-screen: the main screen shows one summary row with the selected palette name and its swatch; it opens a scrolling sub-screen with one preview per available palette (keyboard colors in the current light/dark mode, selection marked with a check). The main screen's height doesn't depend on how many palettes exist.
- AC1 Summary row → selected palette; tap → sub-screen lists every palette; selecting one updates the summary · test: app/src/test/kotlin/io/github/acdc14/lino/settings/AppearanceSettingTest.kt "palette summary opens sub-screen"
- AC2 Fake catalog of 15 palettes at 360 dp → main screen unchanged, sub-screen scrolls · test: app/src/test/kotlin/io/github/acdc14/lino/settings/AppearanceSettingTest.kt "many palettes keep main screen compact"

ADDED settings/R4 The keyboard applies the settings the next time it is shown: theme and palette, languages (cycle order and active fallback), sound and vibration overrides (on plays even if the system setting is off; intensity = tick, click, heavy click effects), popup, auto-caps, double space, number row (a digits row above the letters), row pitch, long-press delay.
- AC1 Each setting changed → the keyboard's state at next show reflects it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "keyboard applies settings on show"
- AC2 Vibration on with system haptics off → vibrates with the chosen effect; sound off with system sounds on → silent · test: app/src/test/kotlin/io/github/acdc14/lino/ime/FeedbackTest.kt "overrides beat system settings"
- AC3 E2E: set dark theme and palette, restart the IME process → keyboard drawn with them · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsE2ETest.kt "settings and theme persist after restart"
- AC4 Languages changed from es and en back to only one → at next show the globe follows languages/R6 for one language (hidden, unless the system asks to offer switching) · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "single language globe follows system on show"
- AC5 Keyboard height high and number row on at 360 dp → keys still ≥ 32 × 48 dp hit area, nothing clipped · test: app/src/test/kotlin/io/github/acdc14/lino/layout/KeyGeometryTest.kt "heights and number row keep minimum size"

ADDED settings/R5 Localization: UI in en and es, device language with en fallback; on Android 13+ the system per-app language setting lists both (`locales_config`). Language names shown in their own language.
- AC1 Every new key in en and es; no literals · test: app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC2 `locales_config` → en, es · test: app/src/test/kotlin/io/github/acdc14/lino/ManifestTest.kt "locales config lists en and es"

ADDED settings/R6 About: app version, MIT license, a short privacy statement (no internet access; nothing typed leaves the device), and open-source notices for every runtime dependency and bundled data (from a notices asset).
- AC1 Every runtime dependency in the lockfile → has an entry in the notices asset · test: app/src/test/kotlin/io/github/acdc14/lino/settings/NoticesTest.kt "every dependency has a notice"

ADDED settings/R7 Accessibility and look: every control labeled, touch targets ≥ 48 dp, palette swatches show selection with a check mark, Android accessibility checks pass; screens at 360 dp in en and es, light and dark, without clipping.
- AC1 Settings screens under the accessibility test framework checks → no errors · test: app/src/androidTest/kotlin/io/github/acdc14/lino/e2e/SettingsAccessibilityTest.kt "settings pass accessibility checks"
- AC2 Captures: 360 dp, en and es, light and dark, each section and dialog · manual: captures in `.evidence/008/`

## Security
- New permission `VIBRATE` (normal, install-time) for the vibration "on" override; no runtime permissions.
- New dependencies, in the stack (`decisions.md`): Compose BOM, Material 3, Activity Compose, AndroidX test accessibility checks (test only); versions and licenses in the PR.
- Settings data: low sensitivity, already in the inventory; excluded from backups (project/R2).

## Mockup
```
 Lino Keyboard
 ┌ Setup ──────────────────────────┐
 │ Lino is not enabled yet         │
 │ [ Enable Lino Keyboard ]        │
 └─────────────────────────────────┘
 Languages        English ›              (default: device language only; sub-screen: one row per language ☐/☑)
 Appearance       Theme: System ›   Palette: ● Lino ›  (sub-screen: previews)
 Typing           Auto-capitalization      (o)
                  Double space → period    (o)
                  Key press popup          (o)
                  Number row               ( )
                  Keyboard height: Normal ›
                  Long-press delay: Normal ›
 Feedback         Sound: System ›
                  Vibration: System ›   Intensity: Medium (disabled)
 About            Version · License · Privacy · Open-source notices ›
```

## Lenses
security ✓ new permission and dependencies · ui ✓ new screens · data ✓ settings schema in the prefs store · performance ✓ reading settings must not delay keyboard show (< 150 ms) · ops ✗ · testing ✓

## Assumptions
- ui: states → the screen appears once the stored values are read (no flicker of defaults); no empty, error or offline states apply; the setup card covers "not enabled".
- ui: navigation → system back; single-choice values in dialogs (M3).
- ui: motion → M3 defaults via tokens; reduced motion respected (theme/R7).
- ui: UI language on Android 10–12 follows the device (owner: device language, fallback en); 13+ adds the system per-app picker. No in-app language picker.
- data: settings stay in the prefs store from 006 (version, `.bak`, validation); no migration needed (first schema).
- data [!] deletes or transforms existing data → no.
- Vibration intensity maps to the platform's predefined effects (tick, click, heavy click; API 29+).
- Settings are applied on next show, not live while the keyboard is open.
- The Languages key is stored only once the user changes it; until then the default follows the device language (languages/R1). Enabling a second language here is the only way to get the globe cycle and the language swipe.

## Plan
1. Settings repository over the prefs store; schema with defaults and validation.
2. Compose screens, dialogs, setup card, About and notices asset.
3. Keyboard reads settings on `onStartInputView`; feedback overrides; number row; row pitch; delay.
4. Tests and E2E; captures.
- Tests: as listed.
- Risks: Compose adds APK size; the < 10 MB budget is measured in 016 and checked by 015's `tools/release.sh`.

## Result
- Build: R1–R9 implemented; unit tests for every test AC pass; `.setout/run-check.sh` OK.
  - `settings/`: `Settings` (values and defaults, `toggleLanguage` keeps at least one), `SettingsRepository` (per-key validation over the prefs store; a key is written only when its value changes, so untouched settings keep following their defaults), `SettingsScreen` (main page, languages/palettes/notices sub-pages, single-choice dialogs, setup card), `SettingsActivity` (launcher and the input method's `settingsActivity`), `AndroidSettings` (catalogs, setup state, the repository the keyboard uses too).
  - `prefs/AppPrefs`: one prefs store per file and process, shared by the keyboard and the settings screen, so the keyboard sees a change at its next show and no copy overwrites another's keys.
  - Keyboard, on every `onStartInputView`: theme and palette, enabled languages (the active language is rebuilt when the list changes), sound and vibration overrides (`on` uses `Vibrator` predefined effects tick/click/heavy click and the volume variant of `playSoundEffect`), key popup (and still off in password fields), auto-caps, double space, number row, row pitch, long-press delay. Landscape keeps the low pitch whatever the height setting.
  - Number row: the `symbols` page's digits row above the letters (layout data, no new strings); pages with fewer rows stretch to the letters' height, so switching pages never changes the keyboard's height (`docs/layouts.md`).
  - Palettes sub-page: one row per palette with the existing swatch (keyboard background ring, accent dot, check when selected); Lino listed first, dynamic last (API 31+).
  - About: version, MIT, privacy line, open-source notices from `assets/notices.json` (every release runtime dependency, Apache-2.0, with the license text in `assets/licenses/`).
  - Dependencies: Activity Compose moved from debug to the app; Compose UI Test (unit and E2E tests); Accessibility Test Framework 4.1.1 (E2E only; Compose UI Test 1.11 has no `enableAccessibilityChecks`, so the test runs ATF's latest preset on the window's accessibility nodes). ATF's Guava, protobuf-javalite and jsoup raised within their majors past known vulnerabilities (E2E APK only).
- Verify (local, KVM reference AVD 360 dp):
  - `tools/e2e.sh`: E2E OK, 10 tests, `SettingsE2ETest` (2) and `SettingsAccessibilityTest` included. R4 AC3: the test can't kill the keyboard's process (it is the instrumented one), so it checks the saved file read afresh and a new keyboard service drawn with dark Graphite (background pixel within 12 per channel).
  - R7 AC2: captures of every section, sub-page and a dialog, en and es, light and dark, plus the setup card's states: `.evidence/008/emu-*.png`; keyboard with the number row at low/normal/high and its symbols page: `.evidence/008/robo-keyboard-*.png`.
  - Security: osv-scanner (pinned, `tools/osv-scan.sh`): no issues.
- Security review: `/security-review` on 008's diff: no findings (the only new exported component, `SettingsActivity`, reads nothing from its intent and only starts the fixed system input method settings; `VIBRATE` is normal; stored values checked against allowlists per key; notices read from a bundled asset; new dependencies test-only except Activity Compose).
- Review:
  - security CONCERNS: no code issues (exported activity takes no input, `VIBRATE` only, per-key allowlists, backups still excluded, nothing typed stored or logged); the only gap was the missing `Security review:` line, added above.
  - ui CONCERNS (non-blocking, for the owner's visual review): the palettes sub-page previews each palette with the swatch, not a keyboard mock-up; the palette row's text starts after its swatch, unlike other rows; the mockup's "Feedback" section is titled "Sound and vibration".
  - data PASS: one versioned store (atomic write, `.bak`, validation) shared per process; per-key fallback and write-only-on-change covered by `SettingsRepositoryTest`.
  - performance PASS: the read on each show is in memory (no disk IO); feedback decided at show time; number-row variants cached.
  - testing PASS: R3 AC2 break (invalid value → wrong value instead of the key's default) caught by `SettingsRepositoryTest` "invalid value falls back per key"; R3 AC3 break (last language could be unchecked) caught by `LanguagesSettingTest` "last language cannot be disabled".
