# Emoji sources (009)

Pinned inputs of the bundled emoji data (`app/src/main/assets/emoji/`), Unicode License v3 (`LICENSE`):

- `emoji-test.txt`: Unicode 18.0, https://www.unicode.org/Public/18.0.0/emoji/emoji-test.txt
- `annotations-{en,es}.xml`, `annotationsDerived-{en,es}.xml`: CLDR 49 (`release-49`), `common/annotations/` and `common/annotationsDerived/` of https://github.com/unicode-org/cldr

`SHA256SUMS` pins them. `EmojiDataGeneratorTest` checks the sums and that the assets match what the generator makes from these files. To regenerate after updating a source and its sum:

`docker compose run --rm -e LINO_WRITE_EMOJI=1 app ./gradlew testDebugUnitTest --tests '*EmojiDataGeneratorTest*'`

A new keyboard language adds its two annotation files here and to the generator's language list.
