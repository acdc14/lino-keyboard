# Dictionary sources (010)

Pinned inputs of the bundled dictionaries (`app/src/main/assets/dictionaries/`), Apache License 2.0 (`NOTICE`, from the same commit):

- `en_wordlist.combined.gz`, `es_wordlist.combined.gz`: AOSP LatinIME `dictionaries/`, commit `127336e9f29d69607eab55982324b210279ae8c5` of https://android.googlesource.com/platform/packages/inputmethods/LatinIME (lists dated 2014-10-31, version 54).

The files are unmodified. The assets are derived from them: non-words and shortcut lines dropped, offensive words flagged (known, never suggested), the most frequent words kept within 2 MB per language.

`SHA256SUMS` pins them. `DictionaryBuilderTest` checks the sums and that the assets match what the builder makes from these files. To regenerate after updating a source and its sum:

`docker compose run --rm -e LINO_WRITE_DICTIONARIES=1 app ./gradlew testDebugUnitTest --tests '*DictionaryBuilderTest*'`

A new keyboard language adds its word list here and to the test's language list.
