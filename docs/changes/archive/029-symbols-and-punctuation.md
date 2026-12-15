# 029 Symbols, currency and comma shortcuts · editing · M

Goal: Symbols page 1 is the same in es and en, with a currency key that follows the device region instead of a fixed `€`/`$`; the comma's long-press offers keyboard shortcuts (settings, language) instead of punctuation; the period popup stops repeating the comma.
Depends on: editing/R1, editing/R2 (005), typing/R2, typing/R10, typing/R11 (003, 004), field-layouts/R4, field-layouts/R5 (007), languages/R6 (006, 014: globe visibility), settings/R1 (008), theme/R10 (020, icon set)
Out of scope: letter rows; the pads (number, date/time, phone); currencies beyond `$ € £ ¥ ¢`; a setting to pick the currency by hand; a clipboard or emoji shortcut in the comma popup (clipboard is an idea; emoji already has its key); comma popups on the symbol pages; long-press timing and popup geometry (editing/R2's 5-per-row rule stays).
Verify: local (needs: KVM emulator for captures and the settings shortcut)

## Requirements
MODIFIED editing/R1 Symbols layer: a `?123` key in the letters bottom row opens symbols page 1 (digits row, common punctuation and the currency key, editing/R5); a `=\<` key opens page 2 (other symbols and the other currencies); `ABC` returns to letters. Both pages are the same in es and en: page 1's third row is `=\<` `*` `"` `'` `:` `;` `!` `?` ⌫, with `¡` and `¿` on long-press of `!` and `?` (no dedicated `¿` `¡` keys); page 2's third row is `?123` `_` `©` `®` `™` `✓` `[` `]` ⌫. No symbol appears on both pages. Pages are layout data per language.
- AC1 unchanged.
- AC2 es page 1 → no key outputs "¿" or "¡"; "?" long-press offers "¿" and "!" offers "¡" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "es symbols page has spanish marks"
- AC3 es and en, pages 1 and 2 → same rows key by key · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "symbol pages match across languages"
- AC4 es and en, each test region of editing/R5 → no character output on both symbol pages once currencies are resolved · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "no symbol on both symbol pages"
- AC5 es page 1 at 360 dp, light and dark; holding "?" → popup "¿" · manual: captures in `.evidence/029/`

ADDED editing/R5 Currency key: symbols page 1 has one currency key (layout key type `currency`) showing the main currency of the device region: `€` for euro-area regions, `£` for GB, `$` for every other or unknown region. Its long-press offers the other currencies of `$ € £ ¥` in that order, main one excluded. Page 2's currency row has three `currency` keys showing those same others in the same order, then `¢`, so no currency repeats across the pages. The region is the first system locale's country (not the keyboard language nor the app's UI language), read each time the keyboard is shown; the region→currency table is a bundled data file (adding a region needs no code); the locale comes through an injected provider so tests set it. Same in es and en.
- AC1 Region es-MX → page 1 key "$", long-press "€ £ ¥"; page 2 "€ £ ¥ ¢" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "mexico uses dollar"
- AC2 Region es-ES → "€", long-press "$ £ ¥"; page 2 "$ £ ¥ ¢" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "spain uses euro"
- AC3 Region en-GB → "£", long-press "$ € ¥"; page 2 "$ € ¥ ¢" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "great britain uses pound"
- AC4 Region en-US → "$" · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "united states uses dollar"
- AC5 No region, an unknown code ("ZZ") or a malformed locale → "$", no crash · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "unknown region uses dollar"
- AC6 Keyboard language es with region en-GB → "£" (region wins, not the language) · test: app/src/test/kotlin/io/github/acdc14/lino/layout/CurrencyKeyTest.kt "region not keyboard language decides"
- AC7 System locale changed from es-ES to es-MX between two shows → second show draws "$" · test: app/src/test/kotlin/io/github/acdc14/lino/ime/SettingsApplyTest.kt "currency follows region on show"
- AC8 Layout with a `currency` key on the letters page, or an invalid currency table file → layout rejected and en used / table falls back to "$ everywhere", logged · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "currency key and table are validated"
- AC9 TalkBack: the currency key reads its symbol's name (e.g. "Euro") in the UI language · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "currency key is labeled"

MODIFIED editing/R2 Long-press alternatives: holding a key for the long-press delay (default normal, 300 ms) opens a popup with the key's alternatives from the layout data, first one preselected, at most 5 items per row (more wrap into rows above, the first row next to the key); sliding selects; lift commits the selected one; lift outside the popup commits nothing. es and en share the accent sets (á à ä â, é è ë ê, í ï ì î, ó ò ö ô, ú ü ù û, ñ, ç) and the punctuation sets: period → ; : ! ? ' " - … (no comma), on the letters and symbol pages; "?" → ¿; "!" → ¡. The comma key's long-press is editing/R6; the `@` or `/` key that replaces the comma in email and URL fields (field-layouts/R4) has no alternatives.
- AC1–AC5 unchanged.
- AC6 Alternatives that don't fit one row at 360 dp (e.g. the period's) → the popup wraps into rows, each item ≥ 32 × 48 dp, fully on screen; sliding selects across rows · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "long popup wraps into rows"
- AC7 Hold "." (8 alternatives) at 360 dp → 2 rows of 5 and 3, the row of 5 next to the key, fully on screen · test: app/src/test/kotlin/io/github/acdc14/lino/ime/LongPressTest.kt "popup rows hold at most five items"
- AC8 Every "." key on the letters and symbol pages, es and en → alternatives exactly `; : ! ? ' " - …` · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutsTest.kt "period popup on every page"
- AC9 Email and URL fields → the "@" or "/" key in the comma's place has no popup · test: app/src/test/kotlin/io/github/acdc14/lino/layout/FieldLayoutsTest.kt "email and url key has no comma popup"

ADDED editing/R6 Comma shortcuts: long-press on the comma of the letters bottom row (es and en) opens a popup of shortcuts, not characters, with the long-press popup's look and interaction (editing/R2: first item preselected, slide to select, lift runs it, lift outside does nothing). Items, in order: "Lino settings" (Material Symbols `settings` icon) opens the settings activity (settings/R1) and leaves the field as it is; "Switch language" (the globe's `language` icon) switches to the next language like the globe (languages/R6), present only while the globe key is hidden by the language swipe and more than one language is enabled. Nothing is ever inserted into the field. The shortcuts are layout data (a key field listing shortcut ids, documented in `docs/layouts.md`), so a new language needs no code. Allowed in password fields; "Lino settings" is absent while the device is locked (keyguard). Each item has a TalkBack label in en and es and is reachable by the long-click action.
- AC1 Hold "," on letters, globe shown (cursor swipe on) → popup with "Lino settings" only; lift → settings activity started (explicit intent to the app's own activity), field text unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "settings shortcut opens settings"
- AC2 Language swipe on (globe hidden), es and en enabled → popup "Lino settings", "Switch language"; slide to it, lift → active language switches to the next, as the globe would · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "language shortcut only when globe hidden"
- AC3 Language swipe on, one language enabled → no "Switch language" item · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "language shortcut only when globe hidden"
- AC4 Hold ",", lift outside the popup → nothing runs, nothing inserted; short tap on "," → "," as today · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "comma tap and cancel unchanged"
- AC5 Password field → popup with "Lino settings" (and the language item when it applies); device locked (fake keyguard) → "Lino settings" absent, and with no item left the comma has no popup · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "settings shortcut hidden while locked"
- AC6 Comma on the symbol pages, email and URL replacements → no shortcut popup · test: app/src/test/kotlin/io/github/acdc14/lino/ime/CommaShortcutsTest.kt "shortcuts only on the letters comma"
- AC7 Layout with an unknown shortcut id → layout rejected, en used · test: app/src/test/kotlin/io/github/acdc14/lino/layout/LayoutRepositoryTest.kt "unknown shortcut is rejected"
- AC8 TalkBack: long-click action on the "," node → "Lino settings" (and "Switch language") as labeled nodes; clicking one runs it; labels exist in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "comma shortcuts reachable by long click"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC9 Popup with both items at 360 dp, light and dark, es and en → icons tinted `text`, items ≥ 48 × 48 dp, fully on screen near the left edge · manual: captures in `.evidence/029/`

## Security
- The settings shortcut starts only the app's own settings activity with an explicit intent; nothing from the field or `EditorInfo` goes into the intent.
- Password fields: allowed (owner, session 2026-12-14): it inserts and reveals nothing, and the keyboard hides when settings open, so the field's text is untouched.
- Locked device: "Lino settings" absent while the keyguard is locked, so the keyboard on a lock screen or lock-screen reply never opens app UI over it or leaves a dead action.
- The region is read from the system locale on the device only; no new permission, personal data or network.

## Mockup
Symbols pages, es and en (region es-ES shown; es-MX shows `$` on page 1 and `€ £ ¥ ¢` on page 2):
```
page 1                                   page 2
 1   2   3   4   5   6   7   8   9   0    ~   `   |   •   √   ÷   ×   §   <   >
 @   #  [€]  %   &   -   +   (   )   /   [$] [£] [¥]  ¢   ^   °   =   {   }   \
 =\<   *   "   '   :   ;   !¡  ?¿   ⌫    ?123  _   ©   ®   ™   ✓   [   ]    ⌫
 ABC   ,   space   .   ⏎                 ABC   ,   space   .   ⏎
```
Popups (the first row next to the key, first item preselected):
```
 hold "." →  [" - …]               hold "," (letters) → [⚙ Lino settings][🌐 Switch language*]
             [; : ! ? ']                                * only while the globe is hidden and 2+ languages
```

## Lenses
security ✓ the IME launches an activity (own, explicit) and the shortcut's behavior in password fields and on the lock screen · ui ✓ new popup content with icons, new key type, dense popups, TalkBack copy · data ✗ layout and currency files are bundled assets (format extended and validated, no user data, nothing persisted) · performance ✗ the region is read once per show; same parsing and drawing paths · ops ✗ · testing ✓

## Assumptions
- Owner decisions (session 2026-12-14), requirement changes from daily use, not escaped defects:
  - es page 1 drops the dedicated `¿` `¡` keys (long-press of `?` `!` keeps them) and matches en.
  - Currency follows the device region (AOSP LatinIME's approach; SwiftKey follows the locale too): € euro area, £ GB, $ default; others on long-press; same key in es and en; a `currency` key type resolved at runtime with an injected locale provider.
  - es page 2's third row matches en's (`_ © ® ™ ✓ [ ]`, was Q2 option a): no duplicates.
  - Comma long-press = shortcuts (AOSP and HeliBoard put settings, emoji, language and clipboard there, minus whatever has its own key): "Lino settings", plus "Switch language" only while the globe is hidden and 2+ languages are enabled; the period popup drops `,`; the email/URL replacement key gets no popup (was Q3).
  - Settings shortcut allowed in password fields.
- Page 2's currency row (recommended, confirmed by approval): the three currencies that aren't the main one, in `$ € £ ¥` order, then `¢` in the freed slot; so each currency is on exactly one page and the row keeps its width.
- Region table: euro area AT, BE, BG, CY, DE, EE, ES, FI, FR, GR, HR, IE, IT, LT, LU, LV, MT, NL, PT, SI, SK, plus AD, MC, SM, VA, ME, XK; `£`: GB, GG, IM, JE. Kept in a bundled JSON file (e.g. `assets/currency.json`), validated on load.
- "Device region" = the first system locale's country (`Configuration.getLocales()[0]`), not the per-app UI language; matches what the user set as their region.
- Comma popup preselects its first item like every long-press popup (editing/R2), so hold-and-lift opens settings, as in AOSP. Items are icon plus no text on the key popup; the names are their TalkBack labels.
- Comma shortcuts only on the letters page (the owner's scope); the symbol pages' comma has no popup.
- Locked device detected with `KeyguardManager.isKeyguardLocked`, injected for tests.
- New icon `SETTINGS` (`settings`, fill 0) copied from the pinned Material Symbols commit into the registry (design-system.md Icons); `GLOBE` reused. No dependency.
- ui: screens and states → none new. Components → long-press popup gains icon items (design-system.md). Dense surfaces → period popup AC7; comma popup at most 2 items in one row (AC9). Motion → none (popup as today). Copy → `SHORTCUT_SETTINGS` "Lino settings" / "Ajustes de Lino", `SHORTCUT_SWITCH_LANGUAGE` "Switch language" / "Cambiar idioma", currency names for TalkBack. Accessibility → common mode; items ≥ 48 dp.
- testing: unit tests over the bundled layouts and the currency table with an injected locale; Robolectric for popups, intents (shadow `startActivity`), keyguard fake and TalkBack; captures for looks.
- Size grew from S to M (owner's new scope); one change still, since all of it lives in the symbol pages and the bottom row's long-press and shares the layout-format work.

## Plan
1. `assets/layouts/es.json`, `en.json`: page 1 and 2 rows as above with `currency` keys; period alternatives; letters comma gets the shortcut list.
2. `assets/currency.json` and `layout/Currency.kt`: table, validation, resolution from an injected locale provider.
3. `layout/Layout.kt`, `LayoutParser.kt`: `currency` key type (symbol pages only), shortcut field (known ids `settings`, `language`); `FieldLayouts.kt`: the `@` / `/` replacement drops alternatives and shortcuts.
4. `ime/LongPress.kt`, `KeyboardView.kt`: icon items; `ime/LinoInputMethodService.kt`: run shortcuts (explicit intent with `FLAG_ACTIVITY_NEW_TASK`; next language), keyguard check, currency resolved on show.
5. `theme/Icons.kt` + `ic_settings.xml`; strings en/es; `KeyboardAccessibility.kt`: labels and long-click nodes.
6. Docs: `docs/layouts.md` (`currency` type, shortcut field, currency table), `docs/design-system.md` (icon row, popup icon items).
- Tests: R1 AC2–AC4, R5 AC1–AC9, R2 AC6–AC9, R6 AC1–AC8 as listed; update existing LayoutsTest and LongPressTest expectations.
- Risks: users who held "." for "," now use the comma key next to it; a device whose region is in the euro area but who prices in dollars gets `$` on long-press only (a manual currency setting is out of scope).

## Result
- Build: done (`9bf9e03`). Unit tests for every test AC added or updated; debug and release unit tests and the check pass.
  - Copy: the settings shortcut's TalkBack label is `SHORTCUT_SETTINGS` with `APP_NAME` ("Lino Keyboard settings" / "Ajustes de Lino Keyboard"), so the product name stays in one value (CLAUDE.md); the popup shows only the icon.
  - `CURRENCY_*` strings are looked up by name from `assets/currency.json`: added to `res/raw/keep.xml`.
- Check: `.setout/run-check.sh` → pass (`11e8ece`, after merging main).
- Verify: done. `SymbolsCaptureE2ETest` with `-e captures true` on the reference emulator (360 dp, en-US): OK (1 test), 10 captures in `.evidence/029/`.
  - R1 AC5: es page 1 light and dark match the spec rows (`=\<` `*` `"` `'` `:` `;` `!` `?` ⌫); holding "?" shows "¿" preselected. Page 2 has the other currencies and no symbol repeated from page 1.
  - R6 AC9: comma popup in es and en, light and dark: settings and globe icons tinted `text`, the preselected one on `accent`, items ≥ 48 dp, fully on screen next to the left edge.
- Needs owner (answered): how to verify R1 AC5 / R6 AC9 · (1, recommended) a capture instrumentation test in `androidTest` that drives the keyboard with `KeyboardDriver`, sets the service's `region` per case (ES, MX, GB) and saves screenshots, with no system locale change; (2) the owner checks on their phone, changing the region in Settings; (3) accept the unit tests for the region→currency table and capture only en-US · tried: framework restart (4 runs), `-change-locale`, `-prop`, tap-to-show with accessibility lookup.
- Owner decision: option 1, capture instrumentation test · session 2026-12-15. R1 AC5 and R6 AC9 need no region: `SymbolsCaptureE2ETest` (runs only with `-e captures true`) captures them on en-US.
- Review:
  - ui: PASS — R1 AC5 and R6 AC9 hold in all 10 captures; copy, tokens and TalkBack labels follow the design system (48 dp measured from captures).
  - security: CONCERNS — no code findings; only `/security-review` was pending (now done, below). Note: keyguard is read when the popup opens, not at lift (negligible).
  - testing: PASS — breaking R5 AC5 (Currency fallback) and R6 AC5 (settings while locked) fails their named tests; restored, tree clean, no other break.
- Security review: `/security-review` 2026-12-15, no HIGH or MEDIUM findings (explicit intent to own SettingsActivity, hidden while locked, no `showWhenLocked`; allowlisted currency and shortcut parsing; no new permissions or logging of typed text).
