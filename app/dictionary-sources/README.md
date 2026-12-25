# Dictionary sources (010)

Pinned inputs of the bundled dictionaries (`app/src/main/assets/dictionaries/`), Apache License 2.0 (`NOTICE`, from the same commit):

- `en_wordlist.combined.gz`, `es_wordlist.combined.gz`: AOSP LatinIME `dictionaries/`, commit `127336e9f29d69607eab55982324b210279ae8c5` of https://android.googlesource.com/platform/packages/inputmethods/LatinIME (lists dated 2014-10-31, version 54).

The files are unmodified. The assets are derived from them: non-words and shortcut lines dropped, offensive words flagged (known, suggested only with the setting "Suggest offensive words"), the most frequent words kept within 2 MB per language.

`unblock-<language>.txt` are this project's: reviewed everyday words ("perro", "screw") whose offensive flag is cleared when the asset is built (039), one per line, exact spelling, `#` comments. An entry the source lacks or doesn't flag fails the test.

`flag-<language>.txt` are the opposite: words the source leaves unflagged that get the offensive flag (062), in the same format. An entry the source lacks or already flags fails the test. These words are written only in these lists, never in specs, tests, commits or PRs.

`raise-<language>.txt` are this project's too: everyday chat words ("hola", "dime") the source ranks as rare or lacks, given the frequency 119 when the asset is built (062). One per line, exact spelling, only letters, `#` comments; `+word` adds one the source lacks or drops as a non-word. At most 200 per language. The test fails on an entry that is repeated, flagged, already at 119 or more, or whose `+` doesn't match the source.

`SHA256SUMS` pins the sources. `DictionaryBuilderTest` checks the sums and that the assets match what the builder makes from these files. To regenerate after updating a source and its sum:

`docker compose run --rm -e LINO_WRITE_DICTIONARIES=1 app ./gradlew testDebugUnitTest --tests '*DictionaryBuilderTest*'`

A new keyboard language adds its word list and its `unblock-<language>.txt`, `flag-<language>.txt` and `raise-<language>.txt` here, and itself to the test's language list.
