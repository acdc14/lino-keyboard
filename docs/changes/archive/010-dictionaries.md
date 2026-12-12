# 010 Dictionaries and suggestion engine · suggestions · M

Goal: Bundled Spanish and English dictionaries from license-checked sources and an engine that ranks completions fast, off the main thread.
Depends on: languages/R1, field-layouts/R1, typing/R1
Out of scope: the suggestion strip and current-word tracking (011), autocorrect (012), learned words (013), next-word prediction, simultaneous bilingual suggestions (`decisions.md`).
Verify: local (needs: KVM emulator)
Amended: 2026-12-10 by 016 (performance numbers measured once on the owner's phone in 016; only automatable design constraints stay here). Needs `spec-approved` again.

## Requirements
ADDED suggestions/R1 Dictionary sources: before any dictionary is added, the es and en word-frequency sources are checked (maintenance, license, size) and proposed to the user. Acceptable licenses allow commercial redistribution inside an MIT app (e.g. Apache-2.0, MIT, BSD, CC0, CC-BY); share-alike only if the user accepts it for the data file. The chosen sources go in `decisions.md` with their license; attribution goes in the notices asset (settings/R6) and a `NOTICE`/license file in the repo. Closes product.md `## Open`.
- AC1 Every bundled dictionary → has a notices entry and a license file in the repo · test: app/src/test/kotlin/io/github/acdc14/lino/settings/NoticesTest.kt "every dictionary has a notice"
- AC2 Source choice approved by the user → recorded in `decisions.md` · manual: decision row and the user's approval in the PR

ADDED suggestions/R2 Build pipeline: a Gradle task converts each pinned source (checksum-verified) into a compact binary dictionary asset (header: magic, format version, language; words with frequency), keeping the most frequent words within a budget of 2 MB per language in the APK. Deterministic output.
- AC1 Fixture word list → asset round-trips to the same words and ranks · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "round trip"
- AC2 Built assets → each ≤ 2 MB · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "assets within size budget"

ADDED suggestions/R3 Loading: the active language's dictionary loads off the main thread when the language becomes active; the previous one is released. A corrupt or wrong-version asset → no suggestions for that language, error logged without text, no crash. The dictionary follows language switches (languages/R1).
- AC1 Truncated asset → loader returns an error, keyboard keeps typing · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryLoaderTest.kt "corrupt asset is rejected"
- AC2 Switch es → en → en dictionary used, es released · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "dictionary follows active language"

ADDED suggestions/R4 Ranking: for a word, up to 3 candidates by frequency, matching prefix case- and accent-insensitively; output keeps the typed case pattern (Capitalized, ALL CAPS).
- AC1 es "cancio" → first candidate "canción" · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "accent insensitive prefix"
- AC2 "Hol" → candidates capitalized ("Hola") · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "keeps typed case"
- AC3 Word with no match → no candidates · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "no match no candidates"

ADDED suggestions/R6 Speed: lookups run off the main thread and never delay key feedback; results for an older word are dropped. Lookup p95 < 10 ms and APK < 10 MB are measured in 016 (perf/R4).
- AC1 Result for "ca" arriving after "cas" was requested → discarded · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "stale results dropped"
- AC3 Lookup requested from the main thread → runs on the engine's background dispatcher; the call returns without waiting for it · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "lookup runs off main thread"

## Security
- Dictionaries are third-party data inside the APK (trust boundary in `security.md`): checksum-pinned sources, validated header on load.
- Words looked up live in memory only; never logged or stored.
- New data dependency (dictionary sources) approved by the user before it's added (R1).

## Lenses
security ✓ third-party data · ui ✗ no visible change (strip in 011) · data ✓ asset format, version · performance ✓ off-main-thread lookups, dictionary size budget (numbers in 016) · ops ✗ · testing ✓

## Assumptions
- security [!] new dependency → the dictionary sources are proposed in this change's first step and approved by the user before they're added (code.md, Dependencies; product.md Open).
- Size budget 2 MB per language, so the APK stays < 10 MB with Compose and emoji data.
- Lookup p95 < 10 ms is the internal budget toward the same-frame target, measured on the owner's phone in 016 (owner, 2026-12-10).
- data: asset has a format version; no user data, no migration; [!] deletes or transforms existing data → no.

## Plan
1. Research sources; propose to the user; record decision and notices.
2. Builder task, binary format, loader.
3. Engine (prefix index, ranking, case), background execution with stale-result dropping.
- Risks: source licenses may force a smaller or different list.

## Result
- Sources (R1 AC2): owner chose AOSP LatinIME (2026-12-12) over Leipzig Wortschatz (CC BY 4.0) and FrequencyWords (CC BY-SA 4.0); `decisions.md` row. Pinned at LatinIME `127336e`, Apache-2.0 per its `NOTICE` (vendored with the lists in `app/dictionary-sources/`).
- Build: `.setout/run-check.sh` OK. Assets: en 1.91 MB (whole list, 165k words), es 2.00 MB (most frequent words within budget). Generated like 009's emoji data: the builder lives in test sources and `DictionaryBuilderTest` regenerates and checks the committed assets (same open wording question as emoji/R1, "Gradle task"). Non-words dropped; offensive words kept as known but never suggested.
- Quality note for 011/013/016: the AOSP es list is encyclopedia-weighted ("hola" f=78 below "holandés" f=119), so "hol" doesn't offer "Hola"; en was tuned by hand upstream.
- Verify (emulator, API 36): `tools/e2e.sh` E2E OK (11 instrumented tests; first show after boot in es and en, keys right above the nav bar) with the dictionary loading at keyboard start.
- Escaped defect (bug, 024): `tools/docker/first-show-check.sh` still assumed the old normal row pitch (54 dp; 024 made it 48), so the E2E failed on main too (keys 72 px below the expected top). Fixed here, since 010's Verify needs it. Escape line for the testing lens: E2E geometry constants come from the tokens, or a token change runs the E2E.
- Review security: CONCERNS — only the missing `/security-review` line (added below). License, pinned sums, typed parse errors with bounded reads, no words logged or stored, no permission or dependency change, notices tied to every asset.
- Review data: CONCERNS — format, version check and writer/reader order agree. Addressed: a repeated source word now keeps its highest frequency whatever the input order (test added); the language tag length is written in UTF-8 bytes. Open: the reader ignores trailing bytes and doesn't recheck order (bundled assets only, bytes pinned by the builder test).
- Review performance: CONCERNS — loading and lookups off the main thread, compact memory (one char buffer, no per-word objects), nothing on the key-press path. Addressed: a superseded lookup now skips its scan. Open: es fills the 2 MB budget by design (the builder trims to it); a lookup during loading returns nothing and isn't retried (the 011 strip asks again on each key); p95 measured in 016.
- Review testing: PASS — both breaks caught: no accent folding (R4 AC1, "accent insensitive prefix") and every result delivered (R6 AC1, "stale results dropped"); files restored.
- Security review (`/security-review`): no findings — bounded reads in the asset parser (count capped by remaining bytes, words ≤ 255 bytes, short file → TRUNCATED), malformed UTF-8 replaced, no words logged or stored, no permission, network or dependency change.
