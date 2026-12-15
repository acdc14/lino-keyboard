# 027 Emoji suggestions · suggestions · M

Goal: When the current or just-typed word is an emoji keyword, the suggestion strip offers that emoji; a tap inserts it.
Depends on: suggestions/R5, suggestions/R6, suggestions/R7 (011), emoji/R1, emoji/R3, emoji/R4, emoji/R6 (009), field-layouts/R1 (007), learning/R6 (026, the center slot's add icon)
Out of scope: skin-tone and gender variants (idea emoji-variants); more than one emoji per word; phrases of several words; emoji predicted without a keyword match (next-word, sentiment); a setting to turn emoji suggestions off; emoji in the emoji search bar's results row (emoji/R3, unchanged); when the strip appears or hides (028).
Verify: local (needs: KVM emulator for captures)

## Requirements
ADDED suggestions/R8 Emoji suggestions: where the field policy allows both suggestions and the emoji key (field-layouts/R1), the strip shows one emoji in its own slot when the word matches an emoji. The word is the current word (suggestions/R7) or, right after a space ends a word, that word as committed (after autocorrect), until the next key or cursor move. It matches when, folded like emoji search (case- and accent-insensitive, emoji/R3), it is at least 2 letters and equals a whole CLDR name or a whole keyword (not a prefix) in the active keyboard language or in English. Several matches → the best one: a name match before a keyword match, then panel order. Emoji the device can't render are never offered (emoji/R1). Layout: a fixed 48 dp square emoji slot at the strip's right end wherever the field allows emoji suggestions; the three word slots share the rest of the width (104 dp each at 360 dp) whether or not an emoji matches, so their bounds never shift; fields without the emoji key keep three equal slots. Tap: the typed word is kept and the emoji added after it: while composing, the word is committed as typed (no autocorrect; it counts as committed for learning/R2), then a space, the emoji and a space ("pizza" → "pizza 🍕 "); after a space, the emoji and a space. An emoji inserted from the strip updates recents like the panel (emoji/R4: not in fields where the policy turns learning off). Matching runs off the main thread with the word lookup, never delays key feedback, and drops results for an older word (suggestions/R6); before the emoji catalog has loaded, no emoji is offered. TalkBack: the slot reads "Emoji: <CLDR name in the UI language>". The typed word is never logged or stored by the matching. (028 adds suggestions/R9 in parallel; ids don't collide.)
- AC1 es active, word "gato", "GATO" and "gató" → "🐱" offered; es active, "cat" → "🐱" (English); en active, "cat" → "🐱" · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "matches keywords in keyboard language and english"
- AC2 "gat" (prefix only), "a" (one letter), "zorblat" (no keyword) → no emoji · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "whole names and keywords only"
- AC3 Word whose name matches one emoji and keyword matches others (fixture catalog) → the name match offered, only one emoji · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "offers the best match only"
- AC4 Type "pizza" + space → "🍕" still offered; next letter typed or cursor moved → the emoji for the new word, or none · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "just typed word keeps its emoji until the next key"
- AC5 Autocorrect on, "gatp" + space corrected to "gato" → "🐱" offered for the committed word · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "matches the word as committed"
- AC6 Tap the emoji while composing "pizza" → field "pizza 🍕 "; tap it after "pizza " → field "pizza 🍕 " · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "tap inserts the emoji after the word"
- AC7 Insert from the strip in a text field → emoji first in recents; in email, URL and `IME_FLAG_NO_PERSONALIZED_LEARNING` fields → inserted, recents unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/RecentsTest.kt "strip insert follows learning policy"
- AC8 Password and no-suggestions fields → no strip (suggestions/R5 AC3 still passes); a field whose policy hides the emoji key → strip without the emoji slot, word slots as before 027 · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "no emoji slot where policy hides emoji"
- AC9 Emoji without a glyph (fake glyph checker) matching the word → not offered · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "unrenderable emoji not offered"
- AC10 Catalog loader blocked (fake slow loader), type "gato" → characters committed and pressed state drawn without waiting, no emoji slot content; loader released → "🐱" offered; a match for "ga" arriving after "gato" was requested → dropped · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/EmojiSuggestionsTest.kt "matching never blocks typing"
- AC11 Dense surface, largest content at 360 dp: three long words (ellipsized) plus a ZWJ or flag emoji → word slots keep the same bounds with and without an emoji, the emoji slot 48 × 48 dp at the strip's right end, nothing overlaps, each target ≥ 48 dp · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionStripTest.kt "emoji slot keeps word slots in place"
- AC12 UI in es, "🐱" offered → slot label "Emoji: cara de gato" (es CLDR name); the label key exists in en and es · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "emoji suggestion is labeled"; app/src/test/kotlin/io/github/acdc14/lino/i18n/StringsTest.kt "every key exists in every language"
- AC13 Type "gato" → no captured log line contains it · test: app/src/test/kotlin/io/github/acdc14/lino/ime/PrivacyTest.kt "emoji matching never logs typed text"
- AC14 Captures at 360 dp, light and dark, es and en: short word with emoji, three long words with emoji, flag emoji, add icon (026) with an emoji, field without emoji key · manual: `.evidence/027/`

MODIFIED emoji/R6 Look and speed: the emoji catalog loads off the main thread once, at the first panel open or the first word typed where emoji suggestions apply (suggestions/R8), whichever comes first; the panel shows the recents tab while it loads; the grid draws only visible rows; captures at 360 dp, light and dark, es and en, each tab, search and both empty states. Open time and scroll smoothness are measured in 016 (perf/R4).
- AC2, AC3, AC4 unchanged.
- AC5 Type a word in a text field (panel never opened), then open the panel → the catalog loaded once, off the main thread; the panel doesn't load it again · test: app/src/test/kotlin/io/github/acdc14/lino/emoji/EmojiPanelTest.kt "catalog loads once for strip and panel"

## Mockup
Layout (owner, session 2026-12-14), 360 dp, a field that allows emoji; slots 104 · 104 · 104 · 48 dp:
```
 | gato         |   gatos      |   gatito     | 🐱 |
 | extraordinar…| extraordinar…| extraordinar…| 🏳️‍🌈 |
 | zorblat      |     (+)      |              |    |   ← no match: emoji slot empty; 026 add icon unaffected
```
Field without the emoji key: three equal slots as today (120 dp each).

## Lenses
security ✗ no new personal data, permission, network or dependency; the typed word is matched in memory only (AC13) and recents keep their existing rules (AC7) · ui ✓ new strip slot, a dense surface laid out for its largest content, new TalkBack copy · data ✗ recents' schema and store unchanged; no new persisted data · performance ✓ typing is a critical flow: the catalog may now load while typing and matching runs per word · ops ✗ · testing ✓

## Assumptions
- Requirement change from the owner's daily use (2026-12-14), not an escaped defect.
- Placement (owner, session 2026-12-14; was Q1, option a): a fixed 48 dp square emoji slot at the right end wherever the field allows emoji; the three word slots share the rest and never shift. Rejected: a slot that appears only on a match (word slots jump while typing); the emoji in place of the second candidate (loses a word); the emoji inside the right slot (two targets in one slot). The design system gets a "Suggestion strip" update in Build.
- Tap behavior (owner, session 2026-12-14; was Q2, option a): keep the typed word and add the emoji after it ("pizza" → "pizza 🍕 "). Rejected: the emoji replaces the word; no trailing space.
- Matching scope (owner, 2026-12-14): active keyboard language and English, as emoji/R3. Whole names and keywords only, so prefixes don't flood the slot; plurals and inflections ("gatos") match only if CLDR lists them.
- Best match: name before keyword, then panel order; recents don't rank it (keeps it predictable and testable).
- No setting to turn emoji suggestions off (owner asked for the feature, not a toggle); a later change can add one.
- Field policy: the slot follows the existing emoji key flag; email and URL fields allow emoji, so the slot shows there, without updating recents (learning off).
- The strip shows the just-typed word's emoji after a space, a moment when today it is empty; nothing else changes there.
- ui: screens and states → none new; slot states normal, pressed (key pressed fill), empty. Components → suggestion item gains the emoji slot; the emoji is drawn like an emoji cell's glyph. Motion → none: appears with the word's results, same frame (design system, Patterns). Copy → one key (e.g. `SUGGESTION_EMOJI` "Emoji: %s" / "Emoji: %s") in en and es. Layout → 360 dp, fixed emoji slot (above). Accessibility → common mode; targets ≥ 48 dp; label per AC12.
- performance: matching uses an exact-match index (folded name or keyword → emoji) per language, built off the main thread once with the catalog; nothing new in `onDraw` allocations; key feedback stays in the same frame (typing/R12). Numbers stay in 016's pass.
- testing: unit and Robolectric tests with a fixture catalog and a fake glyph checker; injected loader for the slow-load case; no E2E (not a listed critical flow); look in captures.

## Plan
1. `emoji/EmojiSearch.kt` (or a small `emoji/EmojiMatcher.kt`): exact-match index per language (active + en), best-match rule; built off the main thread.
2. `emoji/EmojiCatalog.kt` loader: start on the first panel open or the first word in an emoji-allowed field; shared by panel and strip.
3. `suggest/SuggestionEngine.kt`: return the emoji with the word's candidates (same dispatcher, stale results dropped); keep the just-typed word's emoji until the next key.
4. `suggest/SuggestionStripView.kt`: fixed emoji slot, pressed state, accessibility target; `ime/LinoInputMethodService.kt`: tap adds the emoji after the word through `commitEmoji` (recents by policy).
5. `values/strings.xml`, `values-es/strings.xml`: slot label. `docs/design-system.md`: suggestion strip component.
- Tests: R8 AC1–AC13, emoji/R6 AC5 as listed.
- Risks: CLDR keywords shared by many emoji (e.g. "cara") always offer the same first emoji; English keywords while typing es ("pie") may offer unexpected emoji. Both accepted by the owner's scope; revisit after daily use.

## Result
- Build: done. Tests for every `test:` AC added; debug and release unit tests and the check pass.
  - `emoji/EmojiMatcher.kt`: exact index per language (folded names and keywords), built on the emoji loader thread with the catalog; the suggestion thread matches with the word lookup and drops stale results.
  - With the bundled CLDR data, "gato" matches 🐈 (its es name is "gato") before 🐱 (keyword), by R8's best-match rule; AC1, AC3 use a fixture catalog and AC12 types "kitty" (🐱, "cara de gato"). AC10 and AC13 use the real data (🐈).
  - Hiding an emoji the font can't draw can surface the next match: with 🍕 hidden, "pizza" offers 🍄‍🟫 (keyword "pizza" in en); AC9 uses "kitty", which matches 🐱 only.
- Verify: done. `EmojiSuggestionsCaptureE2ETest` with `-e captures true` on the reference emulator (360 dp): OK (1 test), 12 captures in `.evidence/027/`, light and dark: "pizza" in es and en (🍕), "congratulations" (typed word ellipsized, 👏), "plunder" (three words and 🏴‍☠️, a ZWJ flag), "kitty" with manual learning (add icon and 🐱 side by side), password field (no strip). Word slots keep their place; the emoji sits in the 48 dp slot at the right end. "lgbtq" offers 🌈 (keyword, earlier in panel order than 🏳️‍🌈), per R8's rule.
  - The capture helpers moved to `e2e/Captures.kt`, shared with 029's `SymbolsCaptureE2ETest` (second use).
- Review:
  - ui: CONCERNS — AC14 has no capture of a field with suggestions but no emoji key; no field policy has that combination today (password: no strip; pads: no suggestions), so it is covered by SuggestionStripTest "no emoji slot where policy hides emoji" only. Everything else passes (AC11 layout, ZWJ flag, add icon with emoji, 48 dp targets, tokens, `SUGGESTION_EMOJI` en/es, design system).
  - performance: CONCERNS — nothing on the main thread; fixed after review: the strip's slot range is cached (no allocation in `onDraw` or per touch) and the emoji index for a new language is built when the language loads, not on its first word. `onUpdateSelection` reads text before the cursor only while a just-typed word's emoji is offered (one call per word), accepted.
  - testing: PASS — breaking AC3 (keywords ranked as names) fails "offers the best match only" (and 3 other matcher tests, same mutation); breaking AC6 (word not kept) fails "tap inserts the emoji after the word"; restored, tree clean; every `test:` AC maps to a test; capture tests sound.
- Check: `.setout/run-check.sh` → pass (`1ce57b0`).
