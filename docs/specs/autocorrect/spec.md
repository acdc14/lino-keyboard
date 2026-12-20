# autocorrect

- R1 Setting "Autocorrect" in the Typing section, off by default. (012)
  - AC1 Empty store → autocorrect off · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsRepositoryTest.kt "autocorrect off by default"
- R2 When on, typing a separator (space, punctuation, Enter) after a word replaces it with the best candidate if: the word isn't in the dictionary (case- and accent-insensitive exact match counts as present, except a missing accent, which is corrected), the word has only letters, and the candidate is within edit distance 1 (words ≤ 4 letters) or 2 (longer) and above the confidence threshold. The strip marks the pending correction (bold and accent underline, not color alone). A word flagged as offensive is never the correction, whatever suggestions/R10 says. (012, 039)
  - AC1 es "cancion" + space → "canción " · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "restores missing accent"
  - AC2 en "teh" + space → "the " · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "fixes transposition"
  - AC3 Dictionary word "casa" + space → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "known word untouched"
  - AC4 "abc123" or "xqzt" (no confident candidate) + space → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "no confident candidate no change"
  - AC5 Setting off → "teh" + space → "teh " · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "off does nothing"
  - AC6 Autocorrect on, fixture with a flagged word as the only near one, setting on and off: its typo + space → unchanged; a typed word that only lacks the accent of a flagged one → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "never corrects to an offensive word"
  - AC7 Autocorrect on, real es asset: "amarilo" + space → "amarillo "; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/dictionary/BundledWordsTest.kt "unblocked words are corrections"
- R3 Undo: delete right after a correction restores the typed word (and the separator); that word isn't corrected again in this field until focus changes. (012)
  - AC1 "teh" + space → "the "; delete → "teh "; space again → "teh  " not corrected · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "delete undoes and sticks"
- R4 Never corrects where the field policy turns suggestions off, nor in email and URL fields. (012)
  - AC1 Email field, setting on, "teh" + space → unchanged · test: app/src/test/kotlin/io/github/acdc14/lino/autocorrect/AutocorrectTest.kt "off in email url and no-suggestion fields"
- R5 TalkBack announces a correction ("Corrected to the"); captures of the marked candidate in light and dark. (012)
  - AC1 Correction applied → announcement · test: app/src/test/kotlin/io/github/acdc14/lino/a11y/KeyboardAccessibilityTest.kt "correction is announced"
  - AC2 Captures · manual: `.evidence/012/`
