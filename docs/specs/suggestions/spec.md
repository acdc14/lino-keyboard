# suggestions

- R1 Dictionary sources: before any dictionary is added, the es and en word-frequency sources are checked (maintenance, license, size) and proposed to the user. Acceptable licenses allow commercial redistribution inside an MIT app (e.g. Apache-2.0, MIT, BSD, CC0, CC-BY); share-alike only if the user accepts it for the data file. The chosen sources go in `decisions.md` with their license; attribution goes in the notices asset (settings/R6) and a `NOTICE`/license file in the repo. Closes product.md `## Open`. (010)
  - AC1 Every bundled dictionary → has a notices entry and a license file in the repo · test: app/src/test/kotlin/io/github/acdc14/lino/settings/NoticesTest.kt "every dictionary has a notice"
  - AC2 Source choice approved by the user → recorded in `decisions.md` · manual: decision row and the user's approval in the PR
- R2 Build pipeline: a Gradle task converts each pinned source (checksum-verified) into a compact binary dictionary asset (header: magic, format version, language; words with frequency), keeping the most frequent words within a budget of 2 MB per language in the APK. Deterministic output. (010)
  - AC1 Fixture word list → asset round-trips to the same words and ranks · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "round trip"
  - AC2 Built assets → each ≤ 2 MB · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryBuilderTest.kt "assets within size budget"
- R3 Loading: the active language's dictionary loads off the main thread when the language becomes active; the previous one is released. A corrupt or wrong-version asset → no suggestions for that language, error logged without text, no crash. The dictionary follows language switches (languages/R1). (010)
  - AC1 Truncated asset → loader returns an error, keyboard keeps typing · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/DictionaryLoaderTest.kt "corrupt asset is rejected"
  - AC2 Switch es → en → en dictionary used, es released · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "dictionary follows active language"
- R4 Ranking: for a word, up to 3 candidates by frequency, matching prefix case- and accent-insensitively; output keeps the typed case pattern (Capitalized, ALL CAPS). (010)
  - AC1 es "cancio" → first candidate "canción" · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "accent insensitive prefix"
  - AC2 "Hol" → candidates capitalized ("Hola") · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "keeps typed case"
  - AC3 Word with no match → no candidates · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "no match no candidates"
- R6 Speed: lookups run off the main thread and never delay key feedback; results for an older word are dropped. Lookup p95 < 10 ms and APK < 10 MB are measured in 016 (perf/R4). (010)
  - AC1 Result for "ca" arriving after "cas" was requested → discarded · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "stale results dropped"
  - AC3 Lookup requested from the main thread → runs on the engine's background dispatcher; the call returns without waiting for it · test: app/src/test/kotlin/io/github/acdc14/lino/suggest/SuggestionEngineTest.kt "lookup runs off main thread"
